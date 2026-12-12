package com.nexustools.genericui.net

import com.nexustools.genericui.core.GenericUI
import com.nexustools.genericui.image.ImageBuffer
import com.nexustools.genericui.image.ImageLoader
import com.nexustools.genericui.image.ImageSource
import com.nexustools.genericui.image.PixelFormat
import com.nexustools.genericui.image.cache.ImageCacheManager
import com.nexustools.genericui.image.codec.LibPngCodec
import com.nexustools.genericui.style.color.RgbaColor
import com.nexustools.knode.api.KNodeFetchHeaders
import com.nexustools.knode.api.KNodeFetchModule
import com.nexustools.knode.api.KNodeFetchResponse
import com.nexustools.knode.buffer.KNodeBuffer
import com.nexustools.knode.io.KNodeReadable
import com.nexustools.knode.jest.dsl.JestSuite
import com.nexustools.knode.jest.dsl.JestSuiteNode
import com.nexustools.knode.jest.dsl.jestSuite
import com.nexustools.knode.loop.KNodeEventLoop
import com.nexustools.knode.model.KNodeFetchRequestInit
import com.nexustools.knode.modules.fetch.FetchHeaders
import com.nexustools.knode.modules.stream.PassThrough
import com.nexustools.knode.promise.KNodePromise

private data class MockHttpReply(
    val status: Int,
    val statusText: String,
    val headers: Map<String, String> = emptyMap(),
    val body: ByteArray = ByteArray(0)
)

private fun buildMockFetchModule(
    handler: (url: String, init: KNodeFetchRequestInit) -> MockHttpReply
): KNodeFetchModule = object : KNodeFetchModule {
    override fun fetch(url: String, init: KNodeFetchRequestInit): KNodePromise<KNodeFetchResponse> {
        val loop = KNodeEventLoop.currentOrNull() ?: KNodeEventLoop.default
        val reply = handler(url, init)
        val headersObj = FetchHeaders(reply.headers)
        val bodyStream: KNodeReadable? = if (reply.body.isEmpty() && reply.status == 304) {
            null
        } else {
            PassThrough().apply { end(KNodeBuffer.wrap(reply.body)) }
        }
        val buf = KNodeBuffer.wrap(reply.body)
        return KNodePromise.resolve(
            object : KNodeFetchResponse {
                override val status: Int = reply.status
                override val statusText: String = reply.statusText
                override val ok: Boolean = reply.status in 200..299
                override val url: String = url
                override val redirected: Boolean = false
                override val headers: KNodeFetchHeaders = headersObj
                override val body: KNodeReadable? = bodyStream
                override val bodyUsed: Boolean get() = false
                override fun arrayBuffer(): KNodePromise<KNodeBuffer> = KNodePromise.resolve(buf, loop)
                override fun bytes(): KNodePromise<KNodeBuffer> = KNodePromise.resolve(buf, loop)
                override fun text(): KNodePromise<String> = KNodePromise.resolve(reply.body.decodeToString(), loop)
                override fun clone(): KNodeFetchResponse = this
            },
            loop
        )
    }

    override fun createHeaders(init: Map<String, String>): KNodeFetchHeaders = FetchHeaders(init)
}

@JestSuite
val genericUiHttpClientSuite: JestSuiteNode = jestSuite("GenericUiHttpClientTest") {

    afterEach {
        GenericUiHttpClient.resetUpstream()
        GenericUiHttpClient.configure(HttpCacheConfig())
        ImageCacheManager.clearCacheAsync()
    }

    it("caches responses in CacheDirectory under http subdirectory, supports ETag 304 revalidation, and clears on clearCache") {
        GenericUI.applicationName = "HttpClientSuiteApp"
        GenericUiHttpClient.configure(HttpCacheConfig(enabled = true, subdirectory = "http"))
        GenericUiHttpClient.clearCache()
        ImageCacheManager.clearMemoryCache()

        expect(GenericUiHttpClient.cacheDirectory.subdirectory).toEqual("http")
        expect(GenericUiHttpClient.config.enabled).toBe(true)

        var networkHits = 0
        var serveChangedBody = false
        var sendInmSeen: String? = null
        GenericUiHttpClient.upstream = buildMockFetchModule { url, init ->
            networkHits++
            sendInmSeen = init.headers["if-none-match"] ?: init.headers["If-None-Match"]
            if (sendInmSeen == "\"etag-1\"" && !serveChangedBody) {
                MockHttpReply(
                    status = 304,
                    statusText = "Not Modified",
                    headers = mapOf(
                        "ETag" to "\"etag-1\"",
                        "Cache-Control" to "max-age=120"
                    )
                )
            } else {
                val payload = (if (serveChangedBody) "payload-v2" else "payload-v1").encodeToByteArray()
                MockHttpReply(
                    status = 200,
                    statusText = "OK",
                    headers = mapOf(
                        "ETag" to "\"etag-1\"",
                        "Cache-Control" to "max-age=30",
                        "Content-Length" to payload.size.toString()
                    ),
                    body = payload
                )
            }
        }

        val url = "https://http-test.example.org/data.txt"
        val first = GenericUiHttpClient.fetchBytes(url)
        expect(first.decodeToString()).toEqual("payload-v1")
        expect(networkHits).toEqual(1)

        // Fresh disk peek succeeds synchronously without touching network
        val peeked = GenericUiHttpClient.peekFreshBytes(url)
        expect(peeked?.decodeToString()).toEqual("payload-v1")

        // Second fetch within max-age is served from cache (0 extra network hits)
        val second = GenericUiHttpClient.fetchBytes(url)
        expect(second.decodeToString()).toEqual("payload-v1")
        expect(networkHits).toEqual(1)

        // NO_CACHE forces conditional ETag revalidation (304 Not Modified reuses stored body)
        val revalidated = GenericUiHttpClient.fetchBytes(url, cacheMode = HttpCacheMode.NO_CACHE)
        expect(revalidated.decodeToString()).toEqual("payload-v1")
        expect(sendInmSeen).toEqual("\"etag-1\"")
        expect(networkHits).toEqual(2)

        // RELOAD forces unconditional network fetch
        serveChangedBody = true
        val reloaded = GenericUiHttpClient.fetchBytes(url, cacheMode = HttpCacheMode.RELOAD)
        expect(reloaded.decodeToString()).toEqual("payload-v2")
        expect(networkHits).toEqual(3)

        // clearCache clears disk entries and peekFreshBytes returns null
        GenericUiHttpClient.clearCache()
        expect(GenericUiHttpClient.peekFreshBytes(url)).toBeNull()
    }

    it("bypasses disk cache when enabled is false and respects NO_STORE / ONLY_IF_CACHED") {
        GenericUI.applicationName = "HttpClientDisabledApp"
        var networkHits = 0
        GenericUiHttpClient.upstream = buildMockFetchModule { _, _ ->
            networkHits++
            val body = "hit-$networkHits".encodeToByteArray()
            MockHttpReply(
                status = 200,
                statusText = "OK",
                headers = mapOf("Cache-Control" to "max-age=600"),
                body = body
            )
        }

        GenericUiHttpClient.configure(HttpCacheConfig(enabled = false))
        val url = "https://http-test.example.org/bypass.txt"
        expect(GenericUiHttpClient.fetchBytes(url).decodeToString()).toEqual("hit-1")
        expect(GenericUiHttpClient.fetchBytes(url).decodeToString()).toEqual("hit-2")
        expect(GenericUiHttpClient.peekFreshBytes(url)).toBeNull()
        expect(networkHits).toEqual(2)

        GenericUiHttpClient.configure(HttpCacheConfig(enabled = true, subdirectory = "http-modes"))
        GenericUiHttpClient.clearCache()

        // NO_STORE does not persist into disk cache
        val noStoreBytes = GenericUiHttpClient.fetchBytes(url, cacheMode = HttpCacheMode.NO_STORE)
        expect(noStoreBytes.decodeToString()).toEqual("hit-3")
        expect(GenericUiHttpClient.peekFreshBytes(url)).toBeNull()

        // ONLY_IF_CACHED throws KNodeException("ERR_FETCH_ONLY_IF_CACHED") when uncached
        var gotOnlyIfCachedMiss = false
        try {
            GenericUiHttpClient.fetchBytes(url, cacheMode = HttpCacheMode.ONLY_IF_CACHED)
        } catch (err: com.nexustools.knode.exception.KNodeException) {
            gotOnlyIfCachedMiss = (err.code == "ERR_FETCH_ONLY_IF_CACHED")
        }
        expect(gotOnlyIfCachedMiss).toBe(true)
    }

    it("ImageLoader synchronous load throws RemoteImageRequiresAsyncLoadException unless fresh on disk, and honors HttpCacheMode.RELOAD") {
        GenericUI.applicationName = "HttpClientImageApp"
        GenericUiHttpClient.configure(HttpCacheConfig(enabled = true, subdirectory = "http"))
        ImageCacheManager.clearCacheAsync()

        val imgV1 = ImageBuffer(4, 4, PixelFormat.RGBA_8888).fill(RgbaColor(200, 30, 30, 255))
        val pngV1 = LibPngCodec.encode(imgV1)
        val imgV2 = ImageBuffer(4, 4, PixelFormat.RGBA_8888).fill(RgbaColor(30, 200, 30, 255))
        val pngV2 = LibPngCodec.encode(imgV2)
        var serveV2 = false
        var hits = 0

        GenericUiHttpClient.upstream = buildMockFetchModule { _, _ ->
            hits++
            val bytes = if (serveV2) pngV2 else pngV1
            MockHttpReply(
                status = 200,
                statusText = "OK",
                headers = mapOf(
                    "Cache-Control" to "max-age=600",
                    "Content-Type" to "image/png"
                ),
                body = bytes
            )
        }

        val url = "https://http-test.example.org/sprite.png"

        // Uncached sync load fails fail-fast
        var threwAsyncRequired = false
        try {
            ImageLoader.load(ImageSource.fromUrl(url))
        } catch (_: RemoteImageRequiresAsyncLoadException) {
            threwAsyncRequired = true
        }
        expect(threwAsyncRequired).toBe(true)

        // Async load populates HTTP cache + memory cache
        val asyncFirst = ImageLoader.loadAsync(ImageSource.fromUrl(url))
        expect(asyncFirst.getPixel(1, 1).r).toEqual(200)
        expect(hits).toEqual(1)

        // Memory cleared -> sync load succeeds from strictly fresh disk cache without network
        ImageCacheManager.clearMemoryCache()
        val syncFreshHit = ImageLoader.load(ImageSource.fromUrl(url))
        expect(syncFreshHit.getPixel(1, 1).r).toEqual(200)
        expect(hits).toEqual(1)

        // HttpCacheMode.RELOAD bypasses memory and disk caches to fetch v2
        serveV2 = true
        val asyncReloaded = ImageLoader.loadAsync(ImageSource.fromUrl(url, HttpCacheMode.RELOAD))
        expect(asyncReloaded.getPixel(1, 1).g).toEqual(200)
        expect(hits).toEqual(2)
    }
}
