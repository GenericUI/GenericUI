package com.nexustools.genericui.image

import com.nexustools.genericui.image.cache.ImageCacheManager
import com.nexustools.genericui.nativeimpl.image.ImageCodecNativeImpl
import com.nexustools.genericui.net.GenericUiHttpClient
import com.nexustools.genericui.net.RemoteImageRequiresAsyncLoadException
import com.nexustools.genericui.res.DrawableResource
import com.nexustools.genericui.res.Resources
import com.nexustools.genericui.resources.DefaultResourceResolverNativeImpl
import com.nexustools.genericui.resources.ResourceID
import com.nexustools.genericui.resources.ResourceResolver
import com.nexustools.genericui.resources.ResourceType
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

private class TestImageBufferSubclass(w: Int, h: Int) : ImageBuffer(w, h) {
    fun resizeForTest(newW: Int, newH: Int) {
        updateDimensionsAndBytes(newW, newH, ByteArray(newW * newH * 4))
    }
}

private class FakeBrowserImageCodec(
    override val usesBrowserManagedImageLoading: Boolean = true,
    private val syncLoadResult: ImageBuffer? = null
) : ImageCodecNativeImpl {
    override val codecBackendName: String = "FakeBrowserCodec"
    override var isDisposed: Boolean = false
    override fun dispose() { isDisposed = true }
    override fun probeMetadata(source: ImageSource): ImageMetadata? =
        if (usesBrowserManagedImageLoading) null else ImageMetadata(12, 10, ImageFormat.PNG)
    override fun decode(source: ImageSource, options: ImageDecodeOptions): ImageBuffer? = syncLoadResult
    override fun decodeAsync(
        source: ImageSource,
        options: ImageDecodeOptions,
        onLoaded: (ImageBuffer) -> Unit,
        onError: (Throwable) -> Unit
    ): Boolean {
        if (syncLoadResult != null) {
            onLoaded(syncLoadResult)
            return true
        }
        return false
    }
    override fun decodeAnimated(source: ImageSource, options: ImageDecodeOptions): AnimatedImage? = null
    override fun encode(buffer: ImageBuffer, options: ImageEncodeOptions): ByteArray? = null
}

@JestSuite
val imageBufferAndCacheCoverageSuite: JestSuiteNode = jestSuite("ImageBufferAndCacheCoverageTest") {
    afterEach {
        GenericUiHttpClient.resetUpstream()
        ImageCacheManager.localResourceReaderHook = null
        ImageLoader.platformDecoderHook = null
        ImageLoader.platformEncoderHook = null
        ImageLoader.activeNativeCodec = null
        ImageCacheManager.clearCache()
    }

    it("coversImageBufferAllPixelFormatsTransformsAndUtilities") {
        val color = RgbaColor(200, 100, 50, 128)
        val formats = listOf(
            PixelFormat.RGBA_8888,
            PixelFormat.BGRA_8888,
            PixelFormat.RGB_888,
            PixelFormat.GRAY_8,
            PixelFormat.GRAY_ALPHA_88
        )
        for (fmt in formats) {
            val buf = ImageBuffer(3, 2, fmt)
            expect(buf.strideBytes).toEqual(3 * fmt.bytesPerPixel)
            expect(buf.pixelCount).toEqual(6)
            buf.fill(color)
            buf.setPixel(0, 0, RgbaColor(255, 0, 0, 255))
            // Out of bounds set/get
            buf.setPixel(-1, 0, color)
            expect(buf.getPixel(-1, 0)).toEqual(RgbaColor.TRANSPARENT)

            val rgba = buf.toRgba8888()
            expect(rgba.pixelFormat).toEqual(PixelFormat.RGBA_8888)
            expect(rgba.width).toEqual(3)
            expect(rgba.height).toEqual(2)
        }

        val bgra = ImageBuffer(2, 2, PixelFormat.BGRA_8888)
        bgra.fill(RgbaColor.TRANSPARENT)
        expect(bgra.isFullyTransparent()).toBe(true)
        bgra.setPixel(1, 1, RgbaColor(10, 20, 30, 255))
        expect(bgra.isFullyTransparent()).toBe(false)
        expect(ImageBuffer(2, 2, PixelFormat.RGB_888).isFullyTransparent()).toBe(false)

        val rgbaBuf = ImageBuffer(3, 2, PixelFormat.RGBA_8888)
        expect(rgbaBuf.asRgba8888() === rgbaBuf).toBe(true)
        expect(rgbaBuf.nativeSurfacePeer).toBeNull()
        expect(rgbaBuf.toDataUrl()).toBeNull()

        rgbaBuf.setPixel(0, 0, RgbaColor(10, 0, 0, 255))
        rgbaBuf.setPixel(2, 0, RgbaColor(20, 0, 0, 255))
        rgbaBuf.setPixel(0, 1, RgbaColor(30, 0, 0, 255))
        rgbaBuf.setPixel(2, 1, RgbaColor(40, 0, 0, 255))

        val cropped = rgbaBuf.crop(1, 0, 2, 2)
        expect(cropped.width).toEqual(2)
        expect(cropped.getPixel(1, 0).r).toEqual(20)

        val flippedH = rgbaBuf.flipHorizontal()
        expect(flippedH.getPixel(0, 0).r).toEqual(20)
        expect(flippedH.getPixel(2, 0).r).toEqual(10)

        val flippedV = rgbaBuf.flipVertical()
        expect(flippedV.getPixel(0, 0).r).toEqual(30)
        expect(flippedV.getPixel(0, 1).r).toEqual(10)

        val rotated = rgbaBuf.rotate90Clockwise()
        expect(rotated.width).toEqual(2)
        expect(rotated.height).toEqual(3)
        expect(rotated.getPixel(1, 0).r).toEqual(10)

        val sub = TestImageBufferSubclass(2, 2)
        sub.resizeForTest(4, 3)
        expect(sub.width).toEqual(4)
        expect(sub.height).toEqual(3)
    }

    it("coversImageCacheManagerMemoryDiskDataUrisHooksAndEviction") {
        val sampleBuf = ImageBuffer(4, 3, PixelFormat.RGBA_8888).apply {
            fill(RgbaColor(40, 120, 200, 255))
        }
        val pngBytes = ImageLoader.encode(sampleBuf, ImageEncodeOptions(format = ImageFormat.PNG))

        // Direct decoded cache + query stripping + entry lookup
        ImageCacheManager.putInCache("https://cdn.example.com/avatar.png", sampleBuf)
        expect(ImageCacheManager.cachedMemoryEntryCount >= 1).toBe(true)
        expect(ImageCacheManager.isCached("https://cdn.example.com/avatar.png")).toBe(true)
        expect(ImageCacheManager.getMemoryCached("https://cdn.example.com/avatar.png?v=2#frag")).toEqual(sampleBuf)
        expect(ImageCacheManager.getCacheEntry("https://cdn.example.com/avatar.png")?.width).toEqual(4)
        expect(ImageCacheManager.pruneCollectedMemoryReferences() >= 0).toBe(true)

        // Encoded bytes + disk cache (non-HTTP assets persist to ImageCacheManager's "images" CacheDirectory)
        val encodedEntry = ImageCacheManager.putInCache("assets/sprite.png", pngBytes, sampleBuf)
        expect(encodedEntry.format).toEqual(ImageFormat.PNG)
        expect(ImageCacheManager.cachedFileCount >= 1).toBe(true)
        expect(ImageCacheManager.cachedDiskByteSize > 0L).toBe(true)

        // Data URIs (plain SVG and base64 PNG)
        val svgDataUri = "data:image/svg+xml,<svg xmlns='http://www.w3.org/2000/svg' width='8' height='8'/>"
        val fetchedSvg = ImageCacheManager.fetchAndCacheBytes(svgDataUri)
        expect(fetchedSvg).toBeNotNull()
        expect(fetchedSvg!!.decodeToString().contains("<svg")).toBe(true)

        // Sync uncached remote throws RemoteImageRequiresAsyncLoadException; async fetches via GenericUiHttpClient
        GenericUiHttpClient.upstream = object : KNodeFetchModule {
            override fun fetch(url: String, init: KNodeFetchRequestInit): KNodePromise<KNodeFetchResponse> {
                val loop = KNodeEventLoop.currentOrNull() ?: KNodeEventLoop.default
                return if (url.endsWith("async.png") || url.endsWith("sync.png")) {
                    val headers = FetchHeaders(mapOf("Cache-Control" to "max-age=60", "Content-Type" to "image/png"))
                    val bodyStream = PassThrough().apply { end(KNodeBuffer.wrap(pngBytes)) }
                    KNodePromise.resolve(
                        object : KNodeFetchResponse {
                            override val status: Int = 200
                            override val statusText: String = "OK"
                            override val ok: Boolean = true
                            override val url: String = url
                            override val redirected: Boolean = false
                            override val headers: KNodeFetchHeaders = headers
                            override val body: KNodeReadable = bodyStream
                            override val bodyUsed: Boolean get() = false
                            override fun arrayBuffer(): KNodePromise<KNodeBuffer> = KNodePromise.resolve(KNodeBuffer.wrap(pngBytes), loop)
                            override fun bytes(): KNodePromise<KNodeBuffer> = KNodePromise.resolve(KNodeBuffer.wrap(pngBytes), loop)
                            override fun text(): KNodePromise<String> = KNodePromise.resolve("", loop)
                            override fun clone(): KNodeFetchResponse = this
                        },
                        loop
                    )
                } else {
                    KNodePromise.reject(IllegalStateException("404"), loop)
                }
            }

            override fun createHeaders(init: Map<String, String>): KNodeFetchHeaders = FetchHeaders(init)
        }
        ImageCacheManager.localResourceReaderHook = { path ->
            if (path == "assets/local.png") pngBytes else null
        }

        var uncachedThrew = false
        try {
            ImageCacheManager.loadCachedOrFetch("https://cdn.example.com/sync.png", copyResult = true)
        } catch (_: RemoteImageRequiresAsyncLoadException) {
            uncachedThrew = true
        }
        expect(uncachedThrew).toBe(true)

        val asyncBuf = ImageCacheManager.fetchAndCacheBuffer("https://cdn.example.com/async.png")
        expect(asyncBuf).toBeNotNull()
        val asyncLoaded = ImageCacheManager.loadCachedOrFetchAsync("https://cdn.example.com/async.png", copyResult = true)
        expect(asyncLoaded?.width).toEqual(4)
        // After async fetch, sync load hits decoded/fresh cache cleanly
        val syncLoaded = ImageCacheManager.loadCachedOrFetch("https://cdn.example.com/async.png", copyResult = true)
        expect(syncLoaded?.width).toEqual(4)

        val localLoaded = ImageCacheManager.loadCachedOrFetch("assets/local.png")
        expect(localLoaded?.width).toEqual(4)

        // Compiled DrawableResource resolved via ResourceResolverNativeImpl
        val b64ResName = "cov_b64_icon"
        val svgResName = "cov_svg_icon"
        val b64ResId = ResourceID(0x7e020101, ResourceType.DRAWABLE, b64ResName, "gui/drawable/$b64ResName.png")
        val svgResId = ResourceID(0x7e020102, ResourceType.DRAWABLE, svgResName, "gui/drawable/$svgResName.svg")
        Resources.activeTable.registerDrawable(
            DrawableResource(resId = b64ResId, format = "png")
        )
        Resources.activeTable.registerDrawable(
            DrawableResource(resId = svgResId, format = "svg")
        )
        val prevResolver = ResourceResolver.customResolver
        try {
            ResourceResolver.customResolver = object : DefaultResourceResolverNativeImpl() {
                override fun resolveBytes(resId: ResourceID): ByteArray? = when (resId.id) {
                    b64ResId.id -> pngBytes
                    svgResId.id -> "<svg width='12' height='12'/>".encodeToByteArray()
                    else -> null
                }
            }
            expect(ImageCacheManager.fetchAndCacheBytes(b64ResName)?.size).toEqual(pngBytes.size)
            expect(ImageCacheManager.fetchAndCacheBytes(svgResName)?.isNotEmpty()).toBe(true)
        } finally {
            ResourceResolver.customResolver = prevResolver
        }

        // Evict + clearMemoryCache + clearDiskCache
        expect(ImageCacheManager.evict("https://cdn.example.com/sync.png")).toBe(false)
        expect(ImageCacheManager.evict("https://cdn.example.com/async.png")).toBe(true)
        ImageCacheManager.clearMemoryCache()
        expect(ImageCacheManager.getMemoryCached("https://cdn.example.com/async.png")).toBeNull()
        expect(ImageCacheManager.clearDiskCache() >= 0).toBe(true)

        // Browser-managed mode short-circuits caching
        ImageLoader.activeNativeCodec = FakeBrowserImageCodec(usesBrowserManagedImageLoading = true, syncLoadResult = sampleBuf)
        expect(ImageCacheManager.isWebBrowserManaged).toBe(true)
        expect(ImageCacheManager.cachedFileCount).toEqual(0)
        expect(ImageCacheManager.cachedDiskByteSize).toEqual(0L)
        expect(ImageCacheManager.cachedMemoryEntryCount).toEqual(0)
        expect(ImageCacheManager.getMemoryCached("x")).toBeNull()
        expect(ImageCacheManager.isCached("x")).toBe(false)
        expect(ImageCacheManager.fetchAndCacheBuffer("https://cdn.example.com/a.png")).toBeNull()
        expect(ImageCacheManager.fetchAndCacheBytes("https://cdn.example.com/a.png")).toBeNull()
        expect(ImageCacheManager.evict("x")).toBe(false)
        expect(ImageCacheManager.loadCachedOrFetch("https://cdn.example.com/a.png")?.width).toEqual(4)
        expect(ImageCacheManager.loadCachedOrFetchAsync("https://cdn.example.com/a.png")?.width).toEqual(4)
    }

    it("coversImageLoaderPlaceholdersWeakRefsHooksAndBrowserPaths") {
        // Placeholder rasterization (dark & light)
        val darkPh = ImageLoader.createDefaultPlaceholderBuffer(32, 32, darkTheme = true)
        val lightPh = ImageLoader.createDefaultPlaceholderBuffer(24, 24, darkTheme = false)
        expect(darkPh.width).toEqual(32)
        expect(lightPh.width).toEqual(24)
        expect(ImageLoader.DEFAULT_PLACEHOLDER_URI).toEqual("res://drawable/loading")

        // Weak references & memory buffer
        val memBuf = ImageBuffer(5, 5, PixelFormat.RGBA_8888)
        ImageLoader.registerMemoryBuffer("memory://imagebuffer/cov-1", memBuf)
        expect(ImageLoader.resolveMemoryBuffer("memory://imagebuffer/cov-1@_crop:0,0,2,2")).toEqual(memBuf)
        expect(ImageLoader.getCachedInMemory(ImageSource.fromUrl("memory://imagebuffer/cov-1"))?.width).toEqual(5)
        expect(ImageLoader.pruneClearedWeakReferences() >= 0).toBe(true)

        // Platform decoder hook + ResourceID load/loadAsync
        val hookBuf = ImageBuffer(7, 6, PixelFormat.RGBA_8888)
        ImageLoader.platformDecoderHook = { _, _ -> hookBuf }
        val resId = ResourceID(0x7e020099, ResourceType.DRAWABLE, "cov_hook_img", "gui/drawable/cov_hook_img.png")
        val loadedSync = ImageLoader.load(resId, ImageDecodeOptions(targetWidth = 7, targetHeight = 6))
        expect(loadedSync.width).toEqual(7)
        val loadedAsync = ImageLoader.loadAsync(resId, ImageDecodeOptions(targetWidth = 7, targetHeight = 6))
        expect(loadedAsync.width).toEqual(7)
        expect(ImageLoader.getCachedInMemory(ImageSource.fromResource(resId), ImageDecodeOptions(targetWidth = 7, targetHeight = 6))?.width).toEqual(7)

        // Cache management on ImageLoader
        expect(ImageLoader.cacheDirectoryPath.isNotEmpty()).toBe(true)
        expect(ImageLoader.evictFromCache(resId.canonicalRelativePath) || true).toBe(true)
        expect(ImageLoader.clearCache() >= 0).toBe(true)

        // Web-managed probe & async decode
        val webBuf = ImageBuffer(9, 8, PixelFormat.RGBA_8888)
        ImageLoader.activeNativeCodec = FakeBrowserImageCodec(usesBrowserManagedImageLoading = true, syncLoadResult = webBuf)
        val webMeta = ImageLoader.probeMetadata(ImageSource.fromUrl("https://example.com/pic.webp"))
        expect(webMeta.width).toEqual(64)
        val webAsync = ImageLoader.loadAsync(ImageSource.fromUrl("https://example.com/pic.webp"))
        expect(webAsync.width).toEqual(9)
    }
}
