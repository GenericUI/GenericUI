package com.nexustools.genericui.jvm

import com.nexustools.genericui.image.AnimatedImage
import com.nexustools.genericui.image.ImageBuffer
import com.nexustools.genericui.image.ImageDecodeOptions
import com.nexustools.genericui.image.ImageEncodeOptions
import com.nexustools.genericui.image.ImageFormat
import com.nexustools.genericui.image.ImageFrame
import com.nexustools.genericui.image.ImageSource
import com.nexustools.genericui.image.PixelFormat
import com.nexustools.genericui.image.cache.ImageCacheManager
import com.nexustools.genericui.image.codec.LibPngCodec
import com.nexustools.genericui.net.RemoteImageRequiresAsyncLoadException
import com.nexustools.genericui.style.color.RgbaColor
import java.io.File
import com.nexustools.knode.jest.dsl.JestSuite
import com.nexustools.knode.jest.dsl.JestSuiteNode
import com.nexustools.knode.jest.dsl.jestSuite

@JestSuite
val jvmImageSourceAndCodecSuite: JestSuiteNode = jestSuite("JvmImageSourceAndCodecTest") {
    afterEach {

        ImageCacheManager.localResourceReaderHook = null
        JvmImageSourceResolver.platformResourceReaderHook = null
        ImageCacheManager.clearCache()

    }


    it("imageSourceResolverReadsLocalFilesFileUrisAndExtraHook") {

        val tempDir = File(System.getProperty("java.io.tmpdir", "."), "gui_img_res_${System.nanoTime()}").apply {
            mkdirs()
        }
        try {
            val imgFile = File(tempDir, "sample.png")
            val buffer = ImageBuffer(2, 2, PixelFormat.RGBA_8888).apply {
                setPixel(0, 0, RgbaColor(255, 10, 20, 255))
                setPixel(1, 1, RgbaColor(10, 20, 255, 255))
            }
            val pngBytes = LibPngCodec.encode(buffer, 6)
            imgFile.writeBytes(pngBytes)

            val direct = JvmImageSourceResolver.readLocalOrResourceBytes(imgFile.absolutePath)
            expect(direct).toBeNotNull(); if (direct == null) throw AssertionError("Expected direct to be non-null")
            expect(direct).toEqual(pngBytes)

            val viaUri = JvmImageSourceResolver.readLocalOrResourceBytes(imgFile.toURI().toString() + "?cache=1#frag")
            expect(viaUri).toBeNotNull(); if (viaUri == null) throw AssertionError("Expected viaUri to be non-null")
            expect(viaUri).toEqual(pngBytes)

            val tripleSlash = "file://" + imgFile.toURI().rawPath
            val viaTripleSlash = JvmImageSourceResolver.readLocalOrResourceBytes(tripleSlash)
            expect(viaTripleSlash).toBeNotNull(); if (viaTripleSlash == null) throw AssertionError("Expected viaTripleSlash to be non-null")
            expect(viaTripleSlash).toEqual(pngBytes)

            val customPayload = byteArrayOf(7, 8, 9)
            val viaHook = JvmImageSourceResolver.readLocalOrResourceBytes(
                uriOrPath = "content://media/external/images/42",
                extraReader = { uri -> if (uri == "content://media/external/images/42") customPayload else null }
            )
            expect(viaHook).toBeNotNull(); if (viaHook == null) throw AssertionError("Expected viaHook to be non-null")
            expect(viaHook).toEqual(customPayload)
        } finally {
            tempDir.deleteRecursively()
        }

    }


    it("imageCodecBaseHandlesMemoryPngJpegRawAndBmpDeferral") {

        var platformDecodeCalled = false
        var platformEncodeCalled = false
        val codec = object : JvmImageCodecBase(installResolverHooks = true) {
            override val codecBackendName: String = "test-jvm-codec"

            override fun decodePlatform(
                bytes: ByteArray,
                detectedFormat: ImageFormat?,
                options: ImageDecodeOptions
            ): ImageBuffer? {
                platformDecodeCalled = true
                return null
            }

            override fun encodePlatform(
                buffer: ImageBuffer,
                options: ImageEncodeOptions
            ): ByteArray? {
                platformEncodeCalled = true
                return null
            }

            override fun decodeAnimatedPlatform(
                source: ImageSource,
                options: ImageDecodeOptions
            ): AnimatedImage? {
                val frame = decode(source, options) ?: return null
                return AnimatedImage(
                    width = frame.width,
                    height = frame.height,
                    frames = listOf(ImageFrame(0, frame, durationMs = 50))
                )
            }
        }

        val srcBuf = ImageBuffer(4, 3, PixelFormat.RGBA_8888).apply {
            fill(RgbaColor(40, 120, 200, 255))
        }

        // Memory buffer probe & decode
        val memSrc = ImageSource.fromBuffer(srcBuf)
        val memMeta = codec.probeMetadata(memSrc)
        expect(memMeta).toBeNotNull(); if (memMeta == null) throw AssertionError("Expected memMeta to be non-null")
        expect(memMeta.width).toEqual(4)
        expect(memMeta.height).toEqual(3)
        expect(memMeta.format).toEqual(ImageFormat.RAW_RGBA)
        expect(codec.decode(memSrc, ImageDecodeOptions())?.width).toEqual(4)

        // Encode PNG & RAW_RGBA, defer BMP/PPM
        val encodedPng = codec.encode(srcBuf, ImageEncodeOptions(format = ImageFormat.PNG))
        expect(encodedPng).toBeNotNull(); if (encodedPng == null) throw AssertionError("Expected encodedPng to be non-null")
        expect(platformEncodeCalled).toBe(true)
        expect(ImageFormat.detectFromHeader(encodedPng)).toEqual(ImageFormat.PNG)
        expect(codec.encode(srcBuf, ImageEncodeOptions(format = ImageFormat.BMP))).toBeNull()
        expect(codec.encode(srcBuf, ImageEncodeOptions(format = ImageFormat.PPM))).toBeNull()
        expect(codec.encode(srcBuf, ImageEncodeOptions(format = ImageFormat.RAW_RGBA))).toEqual(srcBuf.bytes)

        // Probe & decode PNG fallback via LibPngCodec
        val pngSrc = ImageSource.fromBytes(encodedPng)
        val pngMeta = codec.probeMetadata(pngSrc)
        expect(pngMeta).toBeNotNull(); if (pngMeta == null) throw AssertionError("Expected pngMeta to be non-null")
        expect(pngMeta.width).toEqual(4)
        expect(pngMeta.height).toEqual(3)
        expect(pngMeta.format).toEqual(ImageFormat.PNG)
        val decoded = codec.decode(pngSrc, ImageDecodeOptions())
        expect(decoded).toBeNotNull(); if (decoded == null) throw AssertionError("Expected decoded to be non-null")
        expect(platformDecodeCalled).toBe(true)
        expect(decoded.getPixel(1, 1).r).toEqual(40)
        expect(decoded.getPixel(1, 1).g).toEqual(120)
        expect(decoded.getPixel(1, 1).b).toEqual(200)

        // Animated fallback wrapper
        val anim = codec.decodeAnimated(pngSrc, ImageDecodeOptions())
        expect(anim).toBeNotNull(); if (anim == null) throw AssertionError("Expected anim to be non-null")
        expect(anim.frames.size).toEqual(1)
        expect(anim.frames[0].durationMs).toEqual(50)

        // BMP header defers decode to ImageLoader
        val bmpHeader = byteArrayOf('B'.code.toByte(), 'M'.code.toByte(), 0, 0, 0, 0)
        expect(codec.decode(ImageSource.fromBytes(bmpHeader), ImageDecodeOptions())).toBeNull()

        // JPEG encode/decode roundtrip via LibJpegCodec fallback
        val encodedJpeg = codec.encode(srcBuf, ImageEncodeOptions(format = ImageFormat.JPEG, quality = 90))
        expect(encodedJpeg).toBeNotNull(); if (encodedJpeg == null) throw AssertionError("Expected encodedJpeg to be non-null")
        expect(ImageFormat.detectFromHeader(encodedJpeg)).toEqual(ImageFormat.JPEG)
        val jpegMeta = codec.probeMetadata(ImageSource.fromBytes(encodedJpeg))
        expect(jpegMeta).toBeNotNull(); if (jpegMeta == null) throw AssertionError("Expected jpegMeta to be non-null")
        expect(jpegMeta.width).toEqual(4)
        expect(jpegMeta.height).toEqual(3)
        expect(ImageCacheManager.localResourceReaderHook).toBeNotNull()
        var syncRemoteRejected = false
        try {
            JvmImageSourceResolver.fetchUrlOrLocalBytes("https://uncached.example.test/remote.png")
        } catch (_: RemoteImageRequiresAsyncLoadException) {
            syncRemoteRejected = true
        }
        expect(syncRemoteRejected).toBe(true)

    }
}
