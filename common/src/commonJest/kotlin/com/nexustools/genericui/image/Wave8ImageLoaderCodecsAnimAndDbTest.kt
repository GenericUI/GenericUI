package com.nexustools.genericui.image

import com.nexustools.genericui.animation.AnimationSpec
import com.nexustools.genericui.image.cache.ImageCacheManager
import com.nexustools.genericui.image.codec.LibJpegCodec
import com.nexustools.genericui.image.codec.LibWebpCodec
import com.nexustools.genericui.nativeimpl.image.ImageCodecNativeImpl
import com.nexustools.genericui.nativeimpl.system.DefaultAnimationNativeImpl
import com.nexustools.genericui.style.color.RgbaColor
import com.nexustools.genericui.style.transition.CssTimingFunction
import com.nexustools.genericui.util.db.DatabaseColumnType
import com.nexustools.genericui.util.db.DatabaseValue
import com.nexustools.knode.buffer.KNodeBuffer
import com.nexustools.knode.jest.dsl.JestSuite
import com.nexustools.knode.jest.dsl.JestSuiteNode
import com.nexustools.knode.jest.dsl.jestSuite

private class W8NativeCodec(
    override val usesBrowserManagedImageLoading: Boolean,
    private val decodeResult: ImageBuffer? = null,
    private val asyncMode: String = "loaded"
) : ImageCodecNativeImpl {
    override val codecBackendName: String = "W8Codec"
    override var isDisposed: Boolean = false
    override fun dispose() { isDisposed = true }
    override fun probeMetadata(source: ImageSource): ImageMetadata? =
        if (source.uriOrPath == "native://probe.png") ImageMetadata(32, 16, ImageFormat.PNG) else null
    override fun decode(source: ImageSource, options: ImageDecodeOptions): ImageBuffer? = decodeResult
    override fun decodeAsync(
        source: ImageSource,
        options: ImageDecodeOptions,
        onLoaded: (ImageBuffer) -> Unit,
        onError: (Throwable) -> Unit
    ): Boolean {
        return when (asyncMode) {
            "loaded" -> {
                onLoaded(decodeResult ?: ImageBuffer(10, 12, PixelFormat.RGBA_8888))
                true
            }
            "error" -> {
                onError(IllegalStateException("w8 async fail"))
                true
            }
            else -> false
        }
    }
    override fun decodeAnimated(source: ImageSource, options: ImageDecodeOptions): AnimatedImage? = null
    override fun encode(buffer: ImageBuffer, options: ImageEncodeOptions): ByteArray? = null
}

private class W8AnimImpl(private val useNativeDriven: Boolean = false) : DefaultAnimationNativeImpl() {
    var nativeCancelled = 0
    var activeStateChanges = mutableListOf<Boolean>()
    var cancelFrameHandles = mutableListOf<Int>()
    var nativeProgressFn: ((Float) -> Unit)? = null
    var nativeFinishFn: ((Boolean) -> Unit)? = null

    override fun onActiveVBlankWorkChanged(hasActiveWork: Boolean) {
        activeStateChanges.add(hasActiveWork)
    }

    override fun onCancelNativeFrame(handle: Int) {
        cancelFrameHandles.add(handle)
    }

    override fun startNativeTimedAnimation(
        id: Int,
        spec: AnimationSpec,
        target: com.nexustools.genericui.core.NativeImpl<*>?,
        onProgress: (easedProgress: Float) -> Unit,
        onFinished: (cancelled: Boolean) -> Unit
    ): (() -> Unit)? {
        if (!useNativeDriven) return null
        nativeProgressFn = onProgress
        nativeFinishFn = onFinished
        return { nativeCancelled++ }
    }

    fun driveTick(timestampMs: Double): Int = onNativeVBlankTick(timestampMs)
}

@JestSuite
val wave8ImageLoaderCodecsAnimAndDbSuite: JestSuiteNode = jestSuite("Wave8ImageLoaderCodecsAnimAndDbTest") {

    test("ImageLoader weak refs, memory buffers, browser-managed codec, getCachedInMemory, and loadAsync") {
        val prevCodec = ImageLoader.activeNativeCodec
        val prevDecHook = ImageLoader.platformDecoderHook
        val memUri = "memory://w8/item1"
        val customUri = "native://w8/sized_img.png"
        val unsizedUri = "https://w8.example.test/plain_img.png"
        val remoteErrUri = "https://w8.example.test/missing_img.png"
        val bmpSample = ImageLoader.encode(ImageBuffer(2, 2, PixelFormat.RGBA_8888).fill(RgbaColor(10, 20, 30)), ImageEncodeOptions(ImageFormat.BMP))

        try {
            // Blank weak ref guards
            ImageLoader.trackWeakImageReference("   ", ImageBuffer(2, 2))
            expect(ImageLoader.getWeakImageReference("  ")).toBeNull()
            expect(ImageLoader.cacheDirectory.directoryPath.isNotEmpty()).toBe(true)

            // Memory buffer & crop key resolution
            val memBuf = ImageBuffer(4, 4, PixelFormat.RGBA_8888).fill(RgbaColor(50, 60, 70))
            ImageLoader.registerMemoryBuffer(memUri, memBuf)
            expect(ImageLoader.resolveMemoryBuffer("$memUri@_crop:0,0,2,2")).toBeNotNull()
            expect(ImageLoader.probeMetadata(ImageSource.fromUrl(memUri)).width).toBe(4)
            expect(ImageLoader.load(ImageSource.fromBuffer(memBuf), ImageDecodeOptions(targetWidth = 2, targetHeight = 2)).width).toBe(2)
            expect(ImageLoader.getCachedInMemory(ImageSource.fromBuffer(memBuf))).toBeNotNull()
            expect(ImageLoader.getCachedInMemory(ImageSource.fromUrl(memUri))).toBeNotNull()
            expect(ImageLoader.loadAsync(ImageSource.fromBuffer(memBuf)).width).toBe(4)
            expect(ImageLoader.loadAsync(ImageSource.fromUrl(memUri)).width).toBe(4)

            // Non-browser native codec + sized/unsized cache hits + loadAsync
            val codecBuf = ImageBuffer(6, 5, PixelFormat.RGBA_8888).fill(RgbaColor(90, 80, 70))
            ImageLoader.activeNativeCodec = W8NativeCodec(usesBrowserManagedImageLoading = false, decodeResult = codecBuf)
            expect(ImageLoader.probeMetadata(ImageSource.fromUrl("native://probe.png")).width).toBe(32)

            val customOpts = ImageDecodeOptions(targetWidth = 3, targetHeight = 3)
            val loadedCustom = ImageLoader.load(ImageSource.fromUrl(customUri), customOpts)
            expect(loadedCustom.width).toBe(3)
            // Cache hit via weak cache key
            expect(ImageLoader.load(ImageSource.fromUrl(customUri), customOpts).width).toBe(3)
            expect(ImageLoader.getCachedInMemory(ImageSource.fromUrl(customUri), customOpts)?.width).toBe(3)

            // Strong memory cache hit on unsized & async load
            ImageCacheManager.putInCache(unsizedUri, bmpSample, codecBuf)
            expect(ImageLoader.getCachedInMemory(ImageSource.fromUrl(unsizedUri))?.width).toBe(6)
            expect(ImageLoader.loadAsync(ImageSource.fromUrl(unsizedUri)).width).toBe(6)
            ImageLoader.evictFromCache(unsizedUri)
            ImageCacheManager.putInCache(unsizedUri, bmpSample, codecBuf)
            // Clear weak ref by tracking a custom sized key and hitting strong cache directly in loadAsync
            expect(ImageLoader.load(ImageSource.fromUrl(unsizedUri)).width).toBe(6)

            // platformDecoderHook path in loadAsync with GenericUiHttpClient upstream
            ImageLoader.activeNativeCodec = null
            ImageLoader.platformDecoderHook = { _, _ -> codecBuf }
            com.nexustools.genericui.net.GenericUiHttpClient.upstream = object : com.nexustools.knode.api.KNodeFetchModule {
                override fun fetch(
                    url: String,
                    init: com.nexustools.knode.model.KNodeFetchRequestInit
                ): com.nexustools.knode.promise.KNodePromise<com.nexustools.knode.api.KNodeFetchResponse> {
                    val loop = com.nexustools.knode.loop.KNodeEventLoop.currentOrNull()
                        ?: com.nexustools.knode.loop.KNodeEventLoop.default
                    return if (url == "https://w8.example.test/hook_http.bmp") {
                        val headers = com.nexustools.knode.modules.fetch.FetchHeaders(mapOf("Cache-Control" to "max-age=60"))
                        val bodyStream = com.nexustools.knode.modules.stream.PassThrough().apply {
                            end(com.nexustools.knode.buffer.KNodeBuffer.wrap(bmpSample))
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
                                override fun arrayBuffer() = com.nexustools.knode.promise.KNodePromise.resolve(com.nexustools.knode.buffer.KNodeBuffer.wrap(bmpSample), loop)
                                override fun bytes() = com.nexustools.knode.promise.KNodePromise.resolve(com.nexustools.knode.buffer.KNodeBuffer.wrap(bmpSample), loop)
                                override fun text() = com.nexustools.knode.promise.KNodePromise.resolve("", loop)
                                override fun clone() = this
                            },
                            loop
                        )
                    } else {
                        val headers = com.nexustools.knode.modules.fetch.FetchHeaders()
                        com.nexustools.knode.promise.KNodePromise.resolve(
                            object : com.nexustools.knode.api.KNodeFetchResponse {
                                override val status: Int = 404
                                override val statusText: String = "Not Found"
                                override val ok: Boolean = false
                                override val url: String = url
                                override val redirected: Boolean = false
                                override val headers = headers
                                override val body: com.nexustools.knode.io.KNodeReadable? = null
                                override val bodyUsed: Boolean get() = false
                                override fun arrayBuffer() = com.nexustools.knode.promise.KNodePromise.resolve(com.nexustools.knode.buffer.KNodeBuffer.EMPTY, loop)
                                override fun bytes() = com.nexustools.knode.promise.KNodePromise.resolve(com.nexustools.knode.buffer.KNodeBuffer.EMPTY, loop)
                                override fun text() = com.nexustools.knode.promise.KNodePromise.resolve("", loop)
                                override fun clone() = this
                            },
                            loop
                        )
                    }
                }

                override fun createHeaders(init: Map<String, String>) =
                    com.nexustools.knode.modules.fetch.FetchHeaders(init)
            }
            val hookAsyncWithHttp = ImageLoader.loadAsync(ImageSource.fromUrl("https://w8.example.test/hook_http.bmp"))
            expect(hookAsyncWithHttp.width).toBe(6)

            // Remote missing in loadAsync throws GenericUiHttpException
            ImageLoader.platformDecoderHook = null
            var threwHttp404 = false
            try {
                ImageLoader.loadAsync(ImageSource.fromUrl(remoteErrUri), ImageDecodeOptions(targetWidth = 14, targetHeight = 10))
            } catch (_: com.nexustools.genericui.net.GenericUiHttpException) {
                threwHttp404 = true
            }
            expect(threwHttp404).toBe(true)

            // Web browser-managed mode (probeMetadata, sync decodeAsync, loadAsync handled=true / handled=false / onError)
            ImageLoader.activeNativeCodec = W8NativeCodec(usesBrowserManagedImageLoading = true, decodeResult = codecBuf, asyncMode = "loaded")
            expect(ImageLoader.isWebBrowserManaged).toBe(true)
            expect(ImageLoader.probeMetadata(ImageSource.fromUrl("https://w8.example.test/web.png")).width).toBe(64)
            expect(ImageLoader.getCachedInMemory(ImageSource.fromUrl(unsizedUri))).toBeNull()
            expect(ImageLoader.load(ImageSource.fromUrl("https://w8.example.test/web.png")).width).toBe(6)
            expect(ImageLoader.loadAsync(ImageSource.fromUrl("https://w8.example.test/web.png")).width).toBe(6)

            ImageLoader.activeNativeCodec = W8NativeCodec(usesBrowserManagedImageLoading = true, asyncMode = "unhandled")
            expect(ImageLoader.load(ImageSource.fromUrl("https://w8.example.test/web2.png"), ImageDecodeOptions(targetWidth = 18, targetHeight = 12)).width).toBe(18)
            expect(ImageLoader.loadAsync(ImageSource.fromUrl("https://w8.example.test/web2.png"), ImageDecodeOptions(targetWidth = 22, targetHeight = 12)).width).toBe(22)

            ImageLoader.activeNativeCodec = W8NativeCodec(usesBrowserManagedImageLoading = true, asyncMode = "error")
            var asyncThrew = false
            try {
                ImageLoader.loadAsync(ImageSource.fromUrl("https://w8.example.test/web_err.png"))
            } catch (_: IllegalStateException) {
                asyncThrew = true
            }
            expect(asyncThrew).toBe(true)
        } finally {
            com.nexustools.genericui.net.GenericUiHttpClient.resetUpstream()
            ImageLoader.activeNativeCodec = prevCodec
            ImageLoader.platformDecoderHook = prevDecHook
            ImageLoader.evictFromCache(memUri)
            ImageLoader.evictFromCache(customUri)
            ImageLoader.evictFromCache(unsizedUri)
            ImageLoader.evictFromCache(remoteErrUri)
        }
    }

    test("LibJpegCodec and LibWebpCodec metadata probing, error guards, and marker decoding") {
        // LibJpegCodec: invalid header
        val badJpegMeta = LibJpegCodec.probeJpegMetadata(byteArrayOf(0x00, 0x01))
        expect(badJpegMeta.width).toBe(1)

        // Synthetic JFIF units=2 (dpcm -> *2.54) + SOF0 grayscale (1 component) + DRI + 16-bit DQT + invalid scan fallback
        val jpegBytes = byteArrayOf(
            0xFF.toByte(), 0xD8.toByte(), // SOI
            0xFF.toByte(), 0xFF.toByte(), 0x01.toByte(), // padding + TEM
            0xFF.toByte(), 0xE0.toByte(), 0x00, 0x10, // APP0 len=16
            'J'.code.toByte(), 'F'.code.toByte(), 'I'.code.toByte(), 'F'.code.toByte(), 0x00,
            0x01, 0x01, 0x02, // units = 2 (dpcm)
            0x00, 0x64, 0x00, 0x64, // xDensity=100, yDensity=100
            0x00, 0x00,
            0xFF.toByte(), 0xDD.toByte(), 0x00, 0x04, 0x00, 0x01, // DRI=1
            0xFF.toByte(), 0xC0.toByte(), 0x00, 0x0B, // SOF0 len=11
            0x08, 0x00, 0x04, 0x00, 0x04, 0x01, // 4x4, 1 component
            0x01, 0x11, 0x00,
            0xFF.toByte(), 0xDA.toByte(), 0x00, 0x08, 0x01, 0x01, 0x00, 0x00, 0x3F, 0x00, // SOS
            0x12, 0x34, 0x56,
            0xFF.toByte(), 0xD9.toByte() // EOI
        )
        val jMeta = LibJpegCodec.probeJpegMetadata(jpegBytes)
        expect(jMeta.width).toBe(4)
        expect(jMeta.height).toBe(4)
        expect(jMeta.pixelFormat).toBe(PixelFormat.GRAY_8)
        expect(jMeta.dpiX > 250f).toBe(true)

        val jDecoded = LibJpegCodec.decodePureKotlin(jpegBytes)
        expect(jDecoded.width).toBe(4)
        expect(jDecoded.height).toBe(4)

        // CMYK SOF0 metadata probe
        val cmykJpeg = byteArrayOf(
            0xFF.toByte(), 0xD8.toByte(),
            0xFF.toByte(), 0xC0.toByte(), 0x00, 0x14,
            0x08, 0x00, 0x02, 0x00, 0x03, 0x04,
            0x01, 0x11, 0x00, 0x02, 0x11, 0x00, 0x03, 0x11, 0x00, 0x04, 0x11, 0x00,
            0xFF.toByte(), 0xD9.toByte()
        )
        val cmykMeta = LibJpegCodec.probeJpegMetadata(cmykJpeg)
        expect(cmykMeta.colorSpace).toBe(ImageColorSpace.CMYK)

        // LibWebpCodec: VP8 lossy throws UnsupportedOperationException on decode, probes cleanly
        val vp8Lossy = byteArrayOf(
            'R'.code.toByte(), 'I'.code.toByte(), 'F'.code.toByte(), 'F'.code.toByte(),
            30, 0, 0, 0,
            'W'.code.toByte(), 'E'.code.toByte(), 'B'.code.toByte(), 'P'.code.toByte(),
            'V'.code.toByte(), 'P'.code.toByte(), '8'.code.toByte(), ' '.code.toByte(),
            18, 0, 0, 0,
            0x00, 0x00, 0x00,
            0x9D.toByte(), 0x01, 0x2A,
            0x08, 0x00, 0x06, 0x00,
            0, 0, 0, 0, 0, 0, 0, 0
        )
        val vp8Meta = LibWebpCodec.probeWebpMetadata(vp8Lossy)
        expect(vp8Meta.width).toBe(8)
        expect(vp8Meta.height).toBe(6)
        var vp8Threw = false
        try {
            LibWebpCodec.decode(vp8Lossy)
        } catch (_: UnsupportedOperationException) {
            vp8Threw = true
        }
        expect(vp8Threw).toBe(true)

        // Truncated RIFF chunk throws IllegalArgumentException
        val truncWebp = byteArrayOf(
            'R'.code.toByte(), 'I'.code.toByte(), 'F'.code.toByte(), 'F'.code.toByte(),
            100, 0, 0, 0,
            'W'.code.toByte(), 'E'.code.toByte(), 'B'.code.toByte(), 'P'.code.toByte(),
            'V'.code.toByte(), 'P'.code.toByte(), '8'.code.toByte(), 'L'.code.toByte(),
            50, 0, 0, 0,
            0x2F, 0x00, 0x00, 0x00
        )
        var truncThrew = false
        try {
            LibWebpCodec.decode(truncWebp)
        } catch (_: IllegalArgumentException) {
            truncThrew = true
        }
        expect(truncThrew).toBe(true)

        // Bad VP8L signature byte
        val badSigWebp = byteArrayOf(
            'R'.code.toByte(), 'I'.code.toByte(), 'F'.code.toByte(), 'F'.code.toByte(),
            20, 0, 0, 0,
            'W'.code.toByte(), 'E'.code.toByte(), 'B'.code.toByte(), 'P'.code.toByte(),
            'V'.code.toByte(), 'P'.code.toByte(), '8'.code.toByte(), 'L'.code.toByte(),
            8, 0, 0, 0,
            0x11, 0x00, 0x00, 0x00, 0x00, 0x00, 0x00, 0x00
        )
        var sigThrew = false
        try {
            LibWebpCodec.decode(badSigWebp)
        } catch (_: IllegalArgumentException) {
            sigThrew = true
        }
        expect(sigThrew).toBe(true)
    }

    test("DefaultAnimationNativeImpl native-driven, VBlank ticks, zero-duration, RAF/watcher flushAll, and disposal") {
        val anim = W8AnimImpl(useNativeDriven = false)
        var zeroUpdated = false
        var zeroCompleted = false
        val zeroHandle = anim.startAnimation(
            AnimationSpec(durationMs = 0, delayMs = 0, timingFunction = CssTimingFunction.LINEAR),
            target = null,
            onUpdate = { zeroUpdated = true },
            onComplete = { zeroCompleted = true }
        )
        expect(zeroUpdated).toBe(true)
        expect(zeroCompleted).toBe(true)
        expect(zeroHandle.isRunning).toBe(false)

        var delayedUpdates = 0
        var delayedDone = false
        val delayedHandle = anim.startAnimation(
            AnimationSpec(durationMs = 40, delayMs = 20),
            target = null,
            onUpdate = { delayedUpdates++ },
            onComplete = { delayedDone = true }
        )
        expect(anim.activeAnimationCount).toBe(1)
        expect(anim.activeVBlankConsumerCount).toBe(1)
        expect(delayedHandle.isRunning).toBe(true)
        anim.driveTick(100.0)
        anim.driveTick(130.0)
        anim.driveTick(170.0)
        expect(delayedUpdates >= 2).toBe(true)
        expect(delayedDone).toBe(true)

        // Advance with no work + zero delta
        expect(anim.advanceTimeBy(0.0)).toBe(0)
        expect(anim.advanceTimeBy(25.0)).toBe(0)

        // RAF & VBlank watchers + invalid handles + flushAll
        anim.cancelAnimationFrame(-1)
        anim.unwatchVBlank(-1)
        val rafId = anim.requestAnimationFrame {}
        val watchId = anim.watchVBlank { _, _, _ -> }
        expect(anim.flushAll() > 0).toBe(true)
        anim.unwatchVBlank(watchId)
        anim.cancelAnimationFrame(rafId)

        // Native-driven animation + cancelAllAnimations
        val nativeAnim = W8AnimImpl(useNativeDriven = true)
        nativeAnim.startAnimation(AnimationSpec(durationMs = 100), target = null, onUpdate = {})
        nativeAnim.nativeProgressFn?.invoke(0.5f)
        nativeAnim.cancelAllAnimations()
        expect(nativeAnim.nativeCancelled).toBe(1)

        // Post-dispose behavior
        anim.dispose()
        expect(anim.requestAnimationFrame {}).toBe(-1)
        expect(anim.watchVBlank { _, _, _ -> }).toBe(-1)
        expect(anim.advanceTimeBy(16.0)).toBe(0)
        expect(anim.flushAll()).toBe(0)
        var postDisposeCancel = false
        anim.startAnimation(AnimationSpec(50), null, onUpdate = {}, onComplete = { postDisposeCancel = it })
        expect(postDisposeCancel).toBe(true)
        nativeAnim.dispose()
    }

    test("DatabaseValue conversions, comparisons, equality, hashCode, and toString") {
        val vNull = DatabaseValue.Null
        val vStrNum = DatabaseValue.of("42")
        val vStrBool = DatabaseValue.of("yes")
        val vStrNo = DatabaseValue.of("no")
        val vStrOther = DatabaseValue.of("abc")
        val vLong = DatabaseValue.of(42L)
        val vInt = DatabaseValue.of(7)
        val vDouble = DatabaseValue.of(42.0)
        val vFloat = DatabaseValue.of(1.5f)
        val vBoolTrue = DatabaseValue.of(true)
        val vBoolFalse = DatabaseValue.of(false)
        val vBlob1 = DatabaseValue.of(byteArrayOf(1, 2, 3))
        val vBlob2 = DatabaseValue.of(KNodeBuffer.from(byteArrayOf(1, 2, 4)))

        expect(vNull.isNull).toBe(true)
        expect(vNull.asString()).toBeNull()
        expect(vNull.asLong()).toBeNull()
        expect(vNull.asDouble()).toBeNull()
        expect(vNull.asBoolean()).toBeNull()
        expect(vNull.asBuffer()).toBeNull()

        expect(vLong.asString()).toBe("42")
        expect(vDouble.asString()).toBe((42.0).toString())
        expect(vBoolTrue.asString()).toBe("true")
        expect(vBlob1.asBytes()?.size).toBe(3)
        expect(vStrOther.asBytes()?.size).toBe(3)

        expect(vDouble.asInt()).toBe(42)
        expect(vBoolTrue.asLong()).toBe(1L)
        expect(vBoolFalse.asLong()).toBe(0L)
        expect(vStrNum.asLong()).toBe(42L)
        expect(vLong.asFloat()).toBe(42f)
        expect(vBoolTrue.asDouble()).toBe(1.0)
        expect(vStrNum.asDouble()).toBe(42.0)

        expect(vLong.asBoolean()).toBe(true)
        expect(DatabaseValue.of(0L).asBoolean()).toBe(false)
        expect(vDouble.asBoolean()).toBe(true)
        expect(DatabaseValue.of(0.0).asBoolean()).toBe(false)
        expect(vStrBool.asBoolean()).toBe(true)
        expect(vStrNo.asBoolean()).toBe(false)
        expect(vStrOther.asBoolean()).toBeNull()

        // compareTo across types
        expect(vNull.compareTo(vNull)).toBe(0)
        expect(vNull.compareTo(vInt) < 0).toBe(true)
        expect(vInt.compareTo(vNull) > 0).toBe(true)
        expect(vInt.compareTo(vLong) < 0).toBe(true)
        expect(vLong.compareTo(vDouble)).toBe(0)
        expect(vStrOther.compareTo(vStrNum) > 0).toBe(true)
        expect(vBoolFalse.compareTo(vBoolTrue) < 0).toBe(true)
        expect(vBlob1.compareTo(vBlob2) < 0).toBe(true)

        // equals, hashCode, toString, fromAny
        expect(vLong == vDouble).toBe(true)
        expect(vLong == vInt).toBe(false)
        expect(vNull == DatabaseValue.of(null as String?)).toBe(true)
        expect(vNull == vInt).toBe(false)
        expect(vInt.equals("7")).toBe(false)
        expect(vStrOther == DatabaseValue.of("abc")).toBe(true)
        expect(vBlob1 == DatabaseValue.of(byteArrayOf(1, 2, 3))).toBe(true)
        expect(vBoolTrue == DatabaseValue.of(true)).toBe(true)
        expect(vDouble == DatabaseValue.of(42.0)).toBe(true)

        expect(vNull.hashCode()).toBe(0)
        expect(vStrOther.hashCode() != 0).toBe(true)
        expect(vLong.hashCode()).toBe(42L.hashCode())
        expect(vDouble.hashCode()).toBe(42.0.hashCode())
        expect(vBoolTrue.hashCode()).toBe(true.hashCode())
        expect(vBlob1.hashCode() != 0).toBe(true)

        expect(vNull.toString()).toBe("NULL")
        expect(vStrOther.toString()).toBe("'abc'")
        expect(vLong.toString()).toBe("42")
        expect(vDouble.toString()).toBe((42.0).toString())
        expect(vBoolTrue.toString()).toBe("true")
        expect(vBlob1.toString()).toBe("BLOB(3 bytes)")

        expect(DatabaseValue.fromAny(12.toShort()).type).toBe(DatabaseColumnType.INT64)
        expect(DatabaseValue.fromAny(3.toByte()).asInt()).toBe(3)
        expect(DatabaseValue.fromAny(vFloat).asFloat()).toBe(1.5f)
    }
}
