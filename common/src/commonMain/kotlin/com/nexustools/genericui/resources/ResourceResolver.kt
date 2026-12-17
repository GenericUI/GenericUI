package com.nexustools.genericui.resources

import com.nexustools.genericui.core.GenericUI
import com.nexustools.genericui.core.NativeFactory
import com.nexustools.genericui.image.ImageBuffer
import com.nexustools.genericui.image.ImageDecodeOptions
import com.nexustools.genericui.image.ImageLoader
import com.nexustools.genericui.res.DrawableResource
import com.nexustools.genericui.res.Resources
import com.nexustools.genericui.style.color.RgbaColor
import com.nexustools.genericui.threading.PlatformReentrantLock
import com.nexustools.genericui.threading.withLock
import com.nexustools.knode.buffer.KNodeBuffer
import com.nexustools.knode.io.KNodeReadable
import com.nexustools.knode.modules.stream.KNodeStream

/**
 * Unified cross-platform resource resolver delegating to the active backend's
 * [ResourceResolverNativeImpl] and [Resources.activeTable].
 */
object ResourceResolver {
    private val fallbackResolver: ResourceResolverNativeImpl = DefaultResourceResolverNativeImpl()
    private val moduleInitializers: LinkedHashSet<() -> Unit> = linkedSetOf()
    private val initializedModules: HashSet<() -> Unit> = hashSetOf()
    private val resolverLock = PlatformReentrantLock()
    private var cachedFactory: NativeFactory? = null
    private var cachedFactoryResolver: ResourceResolverNativeImpl? = null

    /** Optional explicit override resolver for tests or custom host environments. */
    internal var customResolver: ResourceResolverNativeImpl? = null

    fun registerModuleInitializer(initializer: () -> Unit) {
        if (moduleInitializers.add(initializer) && initializedModules.add(initializer)) {
            initializer.invoke()
        }
    }

    fun ensureAllModulesInitialized() {
        Resources.ensureBuiltInResourcesRegistered()
        for (initializer in moduleInitializers.toList()) {
            if (initializedModules.add(initializer)) {
                initializer.invoke()
            }
        }
    }

    private fun currentResolver(): ResourceResolverNativeImpl {
        customResolver?.let { return it }
        val factory = GenericUI.activeFactory ?: return fallbackResolver
        return resolverLock.withLock {
            val existing = cachedFactoryResolver
            if (cachedFactory === factory && existing != null && !existing.isDisposed) {
                existing
            } else {
                factory.createResourceResolver().also { created ->
                    cachedFactory = factory
                    cachedFactoryResolver = created
                }
            }
        }
    }

    fun getString(resId: ResourceID, vararg formatArgs: Any): String {
        val raw = currentResolver().resolveString(resId) ?: Resources.activeTable.getString(resId)
        if (formatArgs.isEmpty()) return raw
        var result = raw
        formatArgs.forEachIndexed { index, arg ->
            result = result
                .replace("%${index + 1}\$s", arg.toString())
                .replace("%${index + 1}\$d", arg.toString())
                .replaceFirst("%s", arg.toString())
                .replaceFirst("%d", arg.toString())
        }
        return result
    }

    fun getColor(resId: ResourceID): RgbaColor =
        currentResolver().resolveColor(resId) ?: Resources.activeTable.getColor(resId)

    fun getDimenPx(resId: ResourceID): Float =
        currentResolver().resolveDimenPx(resId) ?: Resources.activeTable.getDimen(resId)

    fun getInteger(resId: ResourceID): Int =
        Resources.activeTable.getInteger(resId)

    fun getBool(resId: ResourceID): Boolean =
        Resources.activeTable.getBool(resId)

    fun getUrl(resId: ResourceID): String =
        currentResolver().resolveUrl(resId)

    fun getBytes(resId: ResourceID): ByteArray? =
        currentResolver().resolveBytes(resId)

    fun getBuffer(resId: ResourceID): KNodeBuffer? =
        getBytes(resId)?.let { KNodeBuffer.wrap(it) }

    /**
     * Asynchronously opens a non-blocking [KNodeReadable] stream for [resId].
     */
    suspend fun openReadable(resId: ResourceID): KNodeReadable? {
        require(resId.type.isReadable) {
            "Resource type ${resId.type} is not Readable-compatible: $resId"
        }
        currentResolver().openReadable(resId)?.let { return it }
        fallbackResolver.openReadable(resId)?.let { return it }
        return getBytes(resId)?.let { KNodeStream.readableFromBytes(it) }
    }

    /**
     * Asynchronously opens a non-blocking [KNodeReadable] stream for [resId].
     */
    suspend fun openStream(resId: ResourceID): KNodeReadable? =
        openReadable(resId)

    fun getImageBuffer(
        resId: ResourceID,
        options: ImageDecodeOptions = ImageDecodeOptions()
    ): ImageBuffer? {
        try {
            val loaded = ImageLoader.load(resId, options)
            if (loaded.width > 0 && loaded.height > 0) {
                return loaded
            }
        } catch (ce: kotlinx.coroutines.CancellationException) {
            throw ce
        } catch (err: Error) {
            throw err
        } catch (_: Exception) {
            // Fall through to raw resource bytes decode
        }
        val bytes = getBytes(resId) ?: return null
        if (bytes.isEmpty()) return null
        return ImageLoader.loadFromBytes(bytes, options)
    }

    fun getDrawable(resId: ResourceID): DrawableResource? =
        Resources.activeTable.getDrawable(resId)

    fun getStyleSheet(resId: ResourceID): com.nexustools.genericui.style.css.PrecompiledStyleSheet? =
        Resources.activeTable.getStyleSheet(resId)
}
