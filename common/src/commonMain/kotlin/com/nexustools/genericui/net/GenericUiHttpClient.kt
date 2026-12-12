@file:OptIn(kotlin.concurrent.atomics.ExperimentalAtomicApi::class)

package com.nexustools.genericui.net

import com.nexustools.genericui.core.GenericUI
import com.nexustools.genericui.util.CacheDirectory
import com.nexustools.knode.KNode
import com.nexustools.knode.api.KNodeFetchHeaders
import com.nexustools.knode.api.KNodeFetchModule
import com.nexustools.knode.api.KNodeFetchResponse
import com.nexustools.knode.buffer.KNodeBuffer
import com.nexustools.knode.buffer.KNodeByteOrder
import com.nexustools.knode.fetchcache.FetchCache
import com.nexustools.knode.fetchcache.FetchCacheOptions
import com.nexustools.knode.fetchcache.FetchCacheSnapshot
import com.nexustools.knode.fetchcache.FetchCacheStats
import com.nexustools.knode.fetchcache.FetchCacheStore
import com.nexustools.knode.io.KNodeDisposable
import com.nexustools.knode.io.KNodeReadable
import com.nexustools.knode.io.KNodeWritable
import com.nexustools.knode.model.KNodeFetchRequestInit
import com.nexustools.knode.modules.fetch.KNodeFetch
import com.nexustools.knode.promise.KNodePromise
import com.nexustools.knode.runtime.KNodeModuleId
import com.nexustools.knode.runtime.KNodeModuleRegistry
import kotlin.concurrent.atomics.AtomicInt

/**
 * Application-wide HTTP client backed by [FetchCache] and a persistent [CacheDirectory]
 * (`<userCacheDir>/<appName>/<subdirectory>`, default `"http"`).
 *
 * - Caching is **enabled by default** (`HttpCacheConfig.enabled == true`) and can be configured
 *   via `genericui { httpCache { ... } }` or [configure] at runtime.
 * - Setting `enabled = false` bypasses disk caching and forwards requests straight to [upstream].
 * - On `:web`, [FetchCache] delegates transparently to the browser HTTP cache (`FetchCacheStatus.BYPASS`).
 */
object GenericUiHttpClient {

    private val lockState = AtomicInt(0)

    private var currentConfig: HttpCacheConfig = HttpCacheConfig()
    private var activeAppName: String = GenericUI.applicationName
    private var backingCacheDirectory: CacheDirectory =
        CacheDirectory(appName = activeAppName, subdirectory = currentConfig.subdirectory)
    private var backingStore: CacheDirectoryFetchCacheStore? = null
    private var backingFetchCache: FetchCache? = null
    private var upstreamOverride: KNodeFetchModule? = null

    private val dynamicUpstream: KNodeFetchModule = object : KNodeFetchModule {
        override val moduleId: KNodeModuleId
            get() = resolveUpstreamModule().moduleId

        override fun fetch(url: String, init: KNodeFetchRequestInit): KNodePromise<KNodeFetchResponse> =
            resolveUpstreamModule().fetch(url, init)

        override fun createHeaders(init: Map<String, String>): KNodeFetchHeaders =
            resolveUpstreamModule().createHeaders(init)
    }

    private inline fun <T> withLock(block: () -> T): T {
        while (!lockState.compareAndSet(0, 1)) {
            // Short spin protecting configuration and cache instance swaps
        }
        try {
            return block()
        } finally {
            lockState.store(0)
        }
    }

    private fun resolveUpstreamModule(): KNodeFetchModule {
        upstreamOverride?.let { return it }
        if (KNodeModuleRegistry.isRegistered(KNodeModuleId.FETCH)) {
            return KNode.fetch
        }
        return KNodeFetch
    }

    /**
     * Current [HttpCacheConfig].
     */
    val config: HttpCacheConfig
        get() = withLock { currentConfig }

    /**
     * Upstream [KNodeFetchModule] used for network requests (defaults to `KNode.fetch` when
     * registered, or [KNodeFetch]). Primarily useful as a dependency-injection seam in tests.
     */
    var upstream: KNodeFetchModule
        get() = withLock { resolveUpstreamModule() }
        set(value) {
            withLock {
                upstreamOverride = value
            }
        }

    /**
     * Resets [upstream] back to the default KNode fetch module.
     */
    fun resetUpstream() {
        withLock {
            upstreamOverride = null
        }
    }

    /**
     * Active [CacheDirectory] backing persistent HTTP cache storage.
     */
    val cacheDirectory: CacheDirectory
        get() = withLock {
            ensureCurrentAppDirectoryLocked()
            backingCacheDirectory
        }

    /**
     * Cumulative cache statistics for the active [FetchCache], or zeroed stats when disabled.
     */
    val stats: FetchCacheStats
        get() = withLock {
            if (!currentConfig.enabled) FetchCacheStats()
            else ensureFetchCacheLocked()?.stats ?: FetchCacheStats()
        }

    /**
     * Reconfigures [GenericUiHttpClient] with [newConfig], rebuilding the backing [CacheDirectory]
     * and [FetchCache] instance.
     */
    fun configure(newConfig: HttpCacheConfig) {
        val oldCache = withLock {
            val prev = backingFetchCache
            backingFetchCache = null
            backingStore = null
            currentConfig = newConfig
            activeAppName = GenericUI.applicationName
            backingCacheDirectory = CacheDirectory(
                appName = activeAppName,
                subdirectory = newConfig.subdirectory
            )
            if (newConfig.enabled) {
                val store = CacheDirectoryFetchCacheStore(backingCacheDirectory)
                backingStore = store
                backingFetchCache = buildFetchCache(newConfig, store)
            }
            prev
        }
        oldCache?.close()
    }

    /**
     * Executes an HTTP request through [FetchCache] (when enabled) or straight to [upstream]
     * (when `config.enabled == false`), merging [HttpCacheConfig.defaultHeaders].
     */
    suspend fun fetch(
        url: String,
        init: KNodeFetchRequestInit = KNodeFetchRequestInit()
    ): KNodeFetchResponse {
        val effectiveInit = mergeDefaultHeaders(init)
        val cache = withLock {
            if (!currentConfig.enabled) null else ensureFetchCacheLocked()
        }
        if (cache == null) {
            KNodeFetchRequestInit.invalidCacheModeException(effectiveInit.cache)?.let { throw it }
            return resolveUpstreamModule().fetch(url, effectiveInit).await()
        }
        return cache.fetch(url, effectiveInit).await()
    }

    /**
     * Fetches [url] as raw [ByteArray] using [cacheMode], throwing [GenericUiHttpException]
     * for non-2xx HTTP status codes.
     */
    suspend fun fetchBytes(
        url: String,
        cacheMode: HttpCacheMode = HttpCacheMode.DEFAULT,
        headers: Map<String, String> = emptyMap()
    ): ByteArray {
        val response = fetch(
            url = url,
            init = KNodeFetchRequestInit(
                method = "GET",
                headers = headers,
                cache = cacheMode.whatwgValue
            )
        )
        if (!response.ok) {
            val finalUrl = response.url.ifBlank { url }
            try {
                response.body?.close()?.await()
            } catch (closeErr: Throwable) {
                throw GenericUiHttpException(
                    status = response.status,
                    url = finalUrl,
                    statusText = response.statusText,
                    cause = closeErr
                )
            }
            throw GenericUiHttpException(
                status = response.status,
                url = finalUrl,
                statusText = response.statusText
            )
        }
        return response.bytes().await().toByteArray()
    }

    /**
     * Synchronously returns a strictly fresh cached [FetchCacheSnapshot] for [url], or `null`
     * when caching is disabled, missing, stale, or running on a browser-managed `:web` target.
     */
    fun peekFreshSync(
        url: String,
        headers: Map<String, String> = emptyMap()
    ): FetchCacheSnapshot? {
        val cache = withLock {
            if (!currentConfig.enabled) null else ensureFetchCacheLocked()
        } ?: return null
        val mergedHeaders = mergeDefaultHeadersMap(headers)
        return cache.peekFreshSync(url, mergedHeaders)
    }

    /**
     * Synchronously returns strictly fresh cached bytes for [url], or `null` when disabled,
     * missing, stale, or running on a browser-managed `:web` target.
     */
    fun peekFreshBytes(
        url: String,
        headers: Map<String, String> = emptyMap()
    ): ByteArray? = peekFreshSync(url, headers)?.body

    /**
     * Evicts any cached responses for [url].
     */
    suspend fun evict(url: String) {
        val cache = withLock {
            if (!currentConfig.enabled) null else ensureFetchCacheLocked()
        } ?: return
        cache.evict(url)
    }

    /**
     * Invalidates all cached responses matching [urlOrPrefix].
     */
    suspend fun invalidate(urlOrPrefix: String) {
        val cache = withLock {
            if (!currentConfig.enabled) null else ensureFetchCacheLocked()
        } ?: return
        cache.invalidate(urlOrPrefix)
    }

    /**
     * Clears all persisted HTTP cache entries from the active [CacheDirectory].
     */
    suspend fun clearCache() {
        val (cache, dir) = withLock {
            ensureCurrentAppDirectoryLocked()
            backingFetchCache to backingCacheDirectory
        }
        if (cache != null) {
            cache.clear()
        } else {
            dir.clear()
        }
    }

    /**
     * Synchronously clears all persisted HTTP cache entries and resets the active [FetchCache]
     * state for callers invoked from synchronous cache-management APIs.
     */
    internal fun clearCacheSync() {
        val (oldCache, dir, activeCfg) = withLock {
            ensureCurrentAppDirectoryLocked()
            val prev = backingFetchCache
            backingFetchCache = null
            backingStore = null
            Triple(prev, backingCacheDirectory, currentConfig)
        }
        oldCache?.close()
        dir.clear()
        if (activeCfg.enabled) {
            withLock {
                if (backingFetchCache == null && currentConfig.enabled) {
                    val store = CacheDirectoryFetchCacheStore(backingCacheDirectory)
                    backingStore = store
                    backingFetchCache = buildFetchCache(currentConfig, store)
                }
            }
        }
    }

    private fun mergeDefaultHeaders(init: KNodeFetchRequestInit): KNodeFetchRequestInit {
        val defaults = withLock { currentConfig.defaultHeaders }
        if (defaults.isEmpty()) return init
        val merged = mergeDefaultHeadersMap(init.headers, defaults)
        return init.copy(headers = merged)
    }

    private fun mergeDefaultHeadersMap(
        requestHeaders: Map<String, String>,
        defaults: Map<String, String> = withLock { currentConfig.defaultHeaders }
    ): Map<String, String> {
        if (defaults.isEmpty()) return requestHeaders
        if (requestHeaders.isEmpty()) return defaults
        val merged = LinkedHashMap<String, String>(defaults.size + requestHeaders.size)
        val presentLower = HashSet<String>(requestHeaders.size)
        for (k in requestHeaders.keys) {
            presentLower.add(k.lowercase())
        }
        for ((k, v) in defaults) {
            if (k.lowercase() !in presentLower) {
                merged[k] = v
            }
        }
        merged.putAll(requestHeaders)
        return merged
    }

    private fun ensureCurrentAppDirectoryLocked() {
        val currentApp = GenericUI.applicationName
        if (currentApp != activeAppName) {
            val oldCache = backingFetchCache
            backingFetchCache = null
            backingStore = null
            activeAppName = currentApp
            backingCacheDirectory = CacheDirectory(
                appName = currentApp,
                subdirectory = currentConfig.subdirectory
            )
            oldCache?.close()
        }
    }

    private fun ensureFetchCacheLocked(): FetchCache? {
        if (!currentConfig.enabled) return null
        ensureCurrentAppDirectoryLocked()
        backingFetchCache?.let { return it }
        val store = backingStore ?: CacheDirectoryFetchCacheStore(backingCacheDirectory).also {
            backingStore = it
        }
        return buildFetchCache(currentConfig, store).also {
            backingFetchCache = it
        }
    }

    /**
     * Creates a [FetchCache] configured from [config] and [store], adapting [upstream] response
     * streams so pre-ended transform streams (such as compressed HTTP bodies that finished before
     * cache attachment) still drain buffered output chunks when subscribed.
     */
    fun createFetchCache(
        store: FetchCacheStore,
        config: HttpCacheConfig = HttpCacheConfig(),
        upstream: KNodeFetchModule = resolveUpstreamModule()
    ): FetchCache = FetchCache(
        options = FetchCacheOptions(
            store = store,
            maxTotalBytes = config.maxTotalBytes,
            maxEntryBytes = config.maxEntryBytes,
            maxEntries = config.maxEntries,
            heuristicFreshnessPercent = config.heuristicFreshnessPercent,
            maxHeuristicFreshnessSeconds = config.maxHeuristicFreshnessSeconds,
            staleWhileRevalidate = config.staleWhileRevalidate,
            staleIfError = config.staleIfError
        ),
        upstream = SafeEndedFetchModule(upstream)
    )

    private fun buildFetchCache(
        cfg: HttpCacheConfig,
        store: CacheDirectoryFetchCacheStore
    ): FetchCache = createFetchCache(
        store = store,
        config = cfg,
        upstream = dynamicUpstream
    )

    private class SafeEndedFetchModule(
        private val delegate: KNodeFetchModule
    ) : KNodeFetchModule {
        override val moduleId: KNodeModuleId
            get() = delegate.moduleId

        override fun fetch(url: String, init: KNodeFetchRequestInit): KNodePromise<KNodeFetchResponse> =
            delegate.fetch(url, init).then { resp ->
                if (resp.body == null) resp else SafeEndedFetchResponse(resp)
            }

        override fun createHeaders(init: Map<String, String>): KNodeFetchHeaders =
            delegate.createHeaders(init)
    }

    private class SafeEndedFetchResponse(
        private val delegate: KNodeFetchResponse
    ) : KNodeFetchResponse by delegate {
        private val wrappedBody: KNodeReadable? = delegate.body?.let { SafeEndedReadable(it) }

        override val body: KNodeReadable?
            get() = wrappedBody

        override fun clone(): KNodeFetchResponse = SafeEndedFetchResponse(delegate.clone())
    }

    private class SafeEndedReadable(
        private val delegate: KNodeReadable
    ) : KNodeReadable {
        private var dataListenerAttached = false

        override val isReadable: Boolean get() = delegate.isReadable
        override val isPaused: Boolean get() = delegate.isPaused
        override val isEnded: Boolean get() = dataListenerAttached && delegate.isEnded
        override val bytesRead: Long get() = delegate.bytesRead
        override var byteOrder: KNodeByteOrder
            get() = delegate.byteOrder
            set(value) {
                delegate.byteOrder = value
            }
        override val isDisposed: Boolean get() = delegate.isDisposed

        override fun read(maxBytes: Int): KNodePromise<KNodeBuffer?> = delegate.read(maxBytes)
        override fun readAll(): KNodePromise<KNodeBuffer> = delegate.readAll()
        override fun pause(): KNodeReadable = apply { delegate.pause() }
        override fun resume(): KNodeReadable = apply { delegate.resume() }
        override fun unshift(buffer: KNodeBuffer) = delegate.unshift(buffer)
        override fun pipe(destination: KNodeWritable, endDestination: Boolean): KNodePromise<Long> =
            delegate.pipe(destination, endDestination)

        override fun onData(listener: (KNodeBuffer) -> Unit): KNodeDisposable {
            dataListenerAttached = true
            return delegate.onData(listener)
        }

        override fun onEnd(listener: () -> Unit): KNodeDisposable = delegate.onEnd(listener)
        override fun onError(listener: (Throwable) -> Unit): KNodeDisposable = delegate.onError(listener)
        override fun onClose(listener: () -> Unit): KNodeDisposable = delegate.onClose(listener)
        override fun close(): KNodePromise<Unit> = delegate.close()
        override fun dispose() = delegate.dispose()
    }
}
