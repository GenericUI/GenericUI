package com.nexustools.genericui.image

import com.nexustools.genericui.image.cache.ImageCacheManager
import com.nexustools.genericui.resources.DefaultResourceResolverNativeImpl
import com.nexustools.genericui.resources.ResourceID
import com.nexustools.genericui.resources.ResourceResolver
import com.nexustools.genericui.resources.ResourceType
import com.nexustools.genericui.style.color.RgbaColor
import com.nexustools.knode.jest.dsl.JestSuite
import com.nexustools.knode.jest.dsl.JestSuiteNode
import com.nexustools.knode.jest.dsl.jestSuite
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.withTimeout

@JestSuite
val imageLoaderComprehensiveSuite: JestSuiteNode = jestSuite("ImageLoaderComprehensiveTest") {

    it("encodes and decodes BMP, PPM, RAW_RGBA, PNG, JPEG, and inline SVG bytes with metadata probing") {
        val src = ImageBuffer(6, 4, PixelFormat.RGBA_8888)
        for (y in 0 until 4) {
            for (x in 0 until 6) {
                src.setPixel(
                    x,
                    y,
                    RgbaColor(
                        r = (x * 40).coerceAtMost(255),
                        g = (y * 60).coerceAtMost(255),
                        b = 180,
                        a = if (x == 0 && y == 0) 0.5f else 1f
                    )
                )
            }
        }

        val bmpBytes = ImageLoader.encode(src, ImageEncodeOptions(format = ImageFormat.BMP))
        expect(ImageFormat.detectFromHeader(bmpBytes)).toEqual(ImageFormat.BMP)
        val bmpMeta = ImageLoader.probeMetadata(ImageSource.fromBytes(bmpBytes))
        expect(bmpMeta.width).toEqual(6)
        expect(bmpMeta.height).toEqual(4)
        expect(bmpMeta.format).toEqual(ImageFormat.BMP)

        val decodedBmp = ImageLoader.loadFromBytes(bmpBytes)
        expect(decodedBmp.width).toEqual(6)
        expect(decodedBmp.height).toEqual(4)
        expect(decodedBmp.getPixel(3, 2).r).toEqual(120)
        expect(decodedBmp.getPixel(3, 2).g).toEqual(120)
        expect(decodedBmp.getPixel(3, 2).b).toEqual(180)

        val ppmBytes = ImageLoader.encode(src, ImageEncodeOptions(format = ImageFormat.PPM))
        expect(ImageFormat.detectFromHeader(ppmBytes)).toEqual(ImageFormat.PPM)
        val decodedPpm = ImageLoader.loadFromBytes(ppmBytes)
        expect(decodedPpm.width).toEqual(6)
        expect(decodedPpm.height).toEqual(4)
        expect(decodedPpm.getPixel(5, 3).r).toEqual(200)
        expect(decodedPpm.getPixel(5, 3).g).toEqual(180)
        expect(decodedPpm.getPixel(5, 3).b).toEqual(180)

        val rawBytes = ImageLoader.encode(src, ImageEncodeOptions(format = ImageFormat.RAW_RGBA))
        expect(rawBytes.size).toEqual(6 * 4 * 4)

        val pngBytes = ImageLoader.encode(src, ImageEncodeOptions(format = ImageFormat.PNG, compressionLevel = 6))
        expect(ImageFormat.detectFromHeader(pngBytes)).toEqual(ImageFormat.PNG)
        val pngMeta = ImageLoader.probeMetadata(ImageSource.fromBytes(pngBytes))
        expect(pngMeta.width).toEqual(6)
        expect(pngMeta.height).toEqual(4)
        expect(pngMeta.format).toEqual(ImageFormat.PNG)
        val decodedPng = ImageLoader.loadFromBytes(pngBytes)
        expect(decodedPng.width).toEqual(6)
        expect(decodedPng.height).toEqual(4)

        val jpegBytes = ImageLoader.encode(src, ImageEncodeOptions(format = ImageFormat.JPEG, quality = 90))
        expect(ImageFormat.detectFromHeader(jpegBytes)).toEqual(ImageFormat.JPEG)
        val jpegMeta = ImageLoader.probeMetadata(ImageSource.fromBytes(jpegBytes))
        expect(jpegMeta.width).toEqual(6)
        expect(jpegMeta.height).toEqual(4)
        expect(jpegMeta.format).toEqual(ImageFormat.JPEG)

        val svgBytes = """<svg viewBox="0 0 24 24"><rect x="2" y="2" width="20" height="20" fill="#ff0000"/></svg>""".encodeToByteArray()
        val decodedSvg = ImageLoader.loadFromBytes(
            svgBytes,
            ImageDecodeOptions(targetWidth = 16, targetHeight = 16)
        )
        expect(decodedSvg.width).toEqual(16)
        expect(decodedSvg.height).toEqual(16)
        expect(decodedSvg.getPixel(8, 8).r > 200).toBe(true)

        val xmlSvgBytes = """<?xml version="1.0"?><svg viewBox="0 0 10 10"><circle cx="5" cy="5" r="4" fill="#00ff00"/></svg>""".encodeToByteArray()
        val decodedXmlSvg = ImageLoader.loadFromBytes(
            xmlSvgBytes,
            ImageDecodeOptions(targetWidth = 12, targetHeight = 12)
        )
        expect(decodedXmlSvg.width).toEqual(12)
        expect(decodedXmlSvg.height).toEqual(12)
        expect(decodedXmlSvg.getPixel(6, 6).g > 180).toBe(true)
    }

    it("probes GIF header dimensions and handles truncated or unknown headers cleanly") {
        val gifHeader = byteArrayOf(
            'G'.code.toByte(), 'I'.code.toByte(), 'F'.code.toByte(), '8'.code.toByte(),
            '9'.code.toByte(), 'a'.code.toByte(),
            0x2C, 0x01, // width = 300 LE
            0xC8.toByte(), 0x00 // height = 200 LE
        )
        val gifMeta = ImageLoader.probeMetadata(ImageSource.fromBytes(gifHeader))
        expect(gifMeta.format).toEqual(ImageFormat.GIF)
        expect(gifMeta.width).toEqual(300)
        expect(gifMeta.height).toEqual(200)
        expect(gifMeta.isAnimated).toBe(true)

        val shortBmp = byteArrayOf('B'.code.toByte(), 'M'.code.toByte(), 1, 2)
        val shortBmpMeta = ImageLoader.probeMetadata(ImageSource.fromBytes(shortBmp))
        expect(shortBmpMeta.format).toEqual(ImageFormat.BMP)
        expect(shortBmpMeta.width).toEqual(1)
        expect(shortBmpMeta.height).toEqual(1)

        val unknownMeta = ImageLoader.probeMetadata(ImageSource.fromBytes(byteArrayOf(0x01, 0x02, 0x03, 0x04)))
        expect(unknownMeta.format).toEqual(ImageFormat.UNKNOWN)
        expect(unknownMeta.width).toEqual(64)
        expect(unknownMeta.height).toEqual(64)
    }

    it("computes target dimensions and resizes via identity, antialiased downscale, bilinear upscale, and nearest-neighbor") {
        expect(ImageLoader.resolveTargetDimensions(100, 50, ImageDecodeOptions())).toEqual(100 to 50)
        expect(ImageLoader.resolveTargetDimensions(100, 50, ImageDecodeOptions(targetWidth = 50, preserveAspectRatio = true))).toEqual(50 to 25)
        expect(ImageLoader.resolveTargetDimensions(100, 50, ImageDecodeOptions(targetWidth = 50, preserveAspectRatio = false))).toEqual(50 to 50)
        expect(ImageLoader.resolveTargetDimensions(100, 50, ImageDecodeOptions(targetHeight = 100, preserveAspectRatio = true))).toEqual(200 to 100)
        expect(ImageLoader.resolveTargetDimensions(100, 50, ImageDecodeOptions(targetHeight = 100, preserveAspectRatio = false))).toEqual(100 to 100)
        expect(ImageLoader.resolveTargetDimensions(100, 50, ImageDecodeOptions(targetWidth = 40, targetHeight = 40, preserveAspectRatio = true))).toEqual(40 to 20)
        expect(ImageLoader.resolveTargetDimensions(100, 50, ImageDecodeOptions(targetWidth = 40, targetHeight = 40, preserveAspectRatio = false))).toEqual(40 to 40)

        val grid = ImageBuffer(4, 4, PixelFormat.RGBA_8888)
        for (y in 0 until 4) {
            for (x in 0 until 4) {
                grid.setPixel(x, y, if (x < 2) RgbaColor(240, 0, 0, 1f) else RgbaColor(0, 0, 240, 1f))
            }
        }

        val same = ImageLoader.resize(grid, 4, 4)
        expect(same === grid).toBe(true)

        val downAa = ImageLoader.resize(grid, 2, 2, antialiasing = true)
        expect(downAa.width).toEqual(2)
        expect(downAa.height).toEqual(2)
        expect(downAa.getPixel(0, 0).r >= 220).toBe(true)
        expect(downAa.getPixel(1, 0).b >= 220).toBe(true)

        val upAa = ImageLoader.resize(grid, 8, 8, antialiasing = true)
        expect(upAa.width).toEqual(8)
        expect(upAa.height).toEqual(8)
        // Seam between column 1 and 2 blends red and blue smoothly
        val seamPixel = upAa.getPixel(3, 2)
        expect(seamPixel.r > 20 && seamPixel.b > 20).toBe(true)

        val nearest = ImageLoader.resize(grid, 8, 8, antialiasing = false)
        expect(nearest.width).toEqual(8)
        expect(nearest.height).toEqual(8)
        expect(nearest.getPixel(0, 0)).toEqual(RgbaColor(240, 0, 0, 1f))
        expect(nearest.getPixel(7, 7)).toEqual(RgbaColor(0, 0, 240, 1f))
    }

    it("manages weak image references, memory buffers with crop suffixes, placeholders, and cache eviction") {
        val url = "https://example.test/image-loader-unit-test.bmp"
        try {
            val buf = ImageBuffer(8, 8, PixelFormat.RGBA_8888).fill(RgbaColor(10, 200, 90, 1f))
            ImageLoader.trackWeakImageReference(url, buf)
            expect(ImageLoader.getWeakImageReference(url) === buf).toBe(true)
            expect(ImageLoader.pruneClearedWeakReferences() >= 0).toBe(true)

            val memUri = "memory://test/crop_target"
            ImageLoader.registerMemoryBuffer(memUri, buf)
            expect(ImageLoader.resolveMemoryBuffer(memUri) === buf).toBe(true)
            expect(ImageLoader.resolveMemoryBuffer("${memUri}@_crop:4x4") === buf).toBe(true)
            expect(ImageLoader.resolveMemoryBuffer("  ") == null).toBe(true)

            val memMeta = ImageLoader.probeMetadata(ImageSource.fromUrl(memUri))
            expect(memMeta.width).toEqual(8)
            expect(memMeta.height).toEqual(8)
            expect(memMeta.format).toEqual(ImageFormat.RAW_RGBA)

            val lightPh = ImageLoader.createDefaultPlaceholderBuffer(width = 24, height = 24, darkTheme = false)
            expect(lightPh.width).toEqual(24)
            expect(lightPh.height).toEqual(24)
            expect(lightPh.getPixel(0, 0).r > 180).toBe(true)

            val darkPh = ImageLoader.createDefaultPlaceholderBuffer(width = 0, height = 0, darkTheme = true)
            expect(darkPh.width).toEqual(1)
            expect(darkPh.height).toEqual(1)

            val bmpBytes = ImageLoader.encode(buf, ImageEncodeOptions(format = ImageFormat.BMP))
            ImageCacheManager.putInCache(url, bmpBytes, buf)
            expect(ImageLoader.isCached(url)).toBe(true)
            expect(ImageLoader.evictFromCache(url)).toBe(true)
            expect(ImageLoader.getWeakImageReference(url)).toBeNull()
        } finally {
            ImageLoader.evictFromCache(url)
        }
    }

    it("exercises platform hooks, ResourceID loading, loadAnimated, missing-file fallback, and async loads") {
        val prevDecHook = ImageLoader.platformDecoderHook
        val prevEncHook = ImageLoader.platformEncoderHook
        val hookUri = "res://drawable/hooked_test_sprite.png"
        val remoteOkUrl = "https://example.test/async_remote_ok.bmp"
        val remoteMissingUrl = "https://example.test/async_remote_missing.png"

        try {
            val rawHookBuf = ImageBuffer(4, 2, PixelFormat.RGBA_8888).fill(RgbaColor(77, 88, 99, 1f))
            ImageLoader.platformDecoderHook = { src, _ ->
                if (src.uriOrPath == hookUri) rawHookBuf else null
            }
            ImageLoader.platformEncoderHook = { b, opt ->
                if (opt.format == ImageFormat.ICO) byteArrayOf(0, 0, 1, 0, b.width.toByte()) else null
            }

            val encodedIco = ImageLoader.encode(rawHookBuf, ImageEncodeOptions(format = ImageFormat.ICO))
            expect(encodedIco.toList()).toEqual(listOf<Byte>(0, 0, 1, 0, 4))

            val hookLoaded = ImageLoader.loadFromUrl(hookUri)
            expect(hookLoaded.width).toEqual(4)
            expect(hookLoaded.height).toEqual(2)
            expect(hookLoaded.getPixel(1, 1)).toEqual(RgbaColor(77, 88, 99, 1f))
            expect(ImageLoader.isCached(hookUri)).toBe(true)

            val resId = ResourceID(0x7f780001, ResourceType.DRAWABLE, "custom_bmp_icon", "drawable/custom_bmp_icon.bmp")
            val resBmp = ImageLoader.encode(rawHookBuf, ImageEncodeOptions(format = ImageFormat.BMP))
            val prevResolver = ResourceResolver.customResolver
            try {
                ResourceResolver.customResolver = object : DefaultResourceResolverNativeImpl() {
                    override fun resolveBytes(id: ResourceID): ByteArray? =
                        if (id == resId) resBmp else null
                }
                val fromRes = ImageLoader.load(resId)
                expect(fromRes.width).toEqual(4)
                expect(fromRes.height).toEqual(2)
                expect(fromRes.getPixel(2, 0)).toEqual(RgbaColor(77, 88, 99, 1f))
            } finally {
                ResourceResolver.customResolver = prevResolver
            }

            val animated = ImageLoader.loadAnimated(ImageSource.fromBytes(resBmp))
            expect(animated.width).toEqual(4)
            expect(animated.height).toEqual(2)
            expect(animated.frames.size).toEqual(1)
            expect(animated.frameAtTimeMs(50L).buffer.getPixel(0, 0)).toEqual(RgbaColor(77, 88, 99, 1f))

            val missingSync = ImageLoader.loadFromFile("/nonexistent/genericui/missing_image.png", ImageDecodeOptions(targetWidth = 20, targetHeight = 10))
            expect(missingSync.width).toEqual(20)
            expect(missingSync.height).toEqual(10)

            com.nexustools.genericui.net.GenericUiHttpClient.upstream = object : com.nexustools.knode.api.KNodeFetchModule {
                override fun fetch(
                    url: String,
                    init: com.nexustools.knode.model.KNodeFetchRequestInit
                ): com.nexustools.knode.promise.KNodePromise<com.nexustools.knode.api.KNodeFetchResponse> {
                    val loop = com.nexustools.knode.loop.KNodeEventLoop.currentOrNull()
                        ?: com.nexustools.knode.loop.KNodeEventLoop.default
                    return if (url == remoteOkUrl) {
                        val headers = com.nexustools.knode.modules.fetch.FetchHeaders(
                            mapOf("Cache-Control" to "max-age=60", "Content-Type" to "image/bmp")
                        )
                        val bodyStream = com.nexustools.knode.modules.stream.PassThrough().apply {
                            end(com.nexustools.knode.buffer.KNodeBuffer.wrap(resBmp))
                        }
                        com.nexustools.knode.promise.KNodePromise.resolve(
                            object : com.nexustools.knode.api.KNodeFetchResponse {
                                override val status: Int = 200
                                override val statusText: String = "OK"
                                override val ok: Boolean = true
                                override val url: String = url
                                override val redirected: Boolean = false
                                override val headers = headers
                                override val body = bodyStream
                                override val bodyUsed: Boolean get() = false
                                override fun arrayBuffer() = com.nexustools.knode.promise.KNodePromise.resolve(com.nexustools.knode.buffer.KNodeBuffer.wrap(resBmp), loop)
                                override fun bytes() = com.nexustools.knode.promise.KNodePromise.resolve(com.nexustools.knode.buffer.KNodeBuffer.wrap(resBmp), loop)
                                override fun text() = com.nexustools.knode.promise.KNodePromise.resolve("", loop)
                                override fun clone() = this
                            },
                            loop
                        )
                    } else {
                        com.nexustools.knode.promise.KNodePromise.reject(IllegalStateException("404: $url"), loop)
                    }
                }

                override fun createHeaders(init: Map<String, String>) =
                    com.nexustools.knode.modules.fetch.FetchHeaders(init)
            }

            val asyncLoaded = ImageLoader.loadAsync(ImageSource.fromUrl(remoteOkUrl))
            expect(asyncLoaded.width).toEqual(4)
            expect(asyncLoaded.height).toEqual(2)
            expect(asyncLoaded.getPixel(0, 0)).toEqual(RgbaColor(77, 88, 99, 1f))

            // Second launchLoad hits memory cache synchronously and returns null Job
            var cachedHit: ImageBuffer? = null
            val hitJob = ImageLoader.launchLoad(
                source = ImageSource.fromUrl(remoteOkUrl),
                onLoaded = { cachedHit = it }
            )
            expect(hitJob).toBeNull()
            expect(cachedHit).toBeNotNull()
            expect(cachedHit!!.getPixel(0, 0)).toEqual(RgbaColor(77, 88, 99, 1f))

            // Uncached external fetch failure invokes onError cleanly
            val errResult = CompletableDeferred<Throwable?>()
            var loadedUnexpectedly = false
            val errJob = ImageLoader.launchLoad(
                source = ImageSource.fromUrl(remoteMissingUrl),
                onLoaded = { loadedUnexpectedly = true },
                onError = { t -> errResult.complete(t) }
            )
            errJob?.join()
            val caught = withTimeout(5000L) { errResult.await() }
            expect(loadedUnexpectedly).toBe(false)
            expect(caught).toBeNotNull()
            expect(caught!!.message?.contains(remoteMissingUrl) == true).toBe(true)
        } finally {
            com.nexustools.genericui.net.GenericUiHttpClient.resetUpstream()
            ImageLoader.platformDecoderHook = prevDecHook
            ImageLoader.platformEncoderHook = prevEncHook
            ImageLoader.evictFromCache(hookUri)
            ImageLoader.evictFromCache(remoteOkUrl)
            ImageLoader.evictFromCache(remoteMissingUrl)
            ImageLoader.evictFromCache("res://drawable/custom_bmp_icon")
        }
    }
}
