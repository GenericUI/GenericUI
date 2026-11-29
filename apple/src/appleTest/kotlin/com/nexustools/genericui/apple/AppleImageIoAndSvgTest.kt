@file:OptIn(kotlinx.cinterop.ExperimentalForeignApi::class)

package com.nexustools.genericui.apple

import com.nexustools.genericui.image.ImageBuffer
import com.nexustools.genericui.image.ImageColorSpace
import com.nexustools.genericui.image.ImageDecodeOptions
import com.nexustools.genericui.image.ImageEncodeOptions
import com.nexustools.genericui.image.ImageFormat
import com.nexustools.genericui.image.ImageSource
import com.nexustools.genericui.image.PixelFormat
import kotlinx.cinterop.COpaquePointerVar
import kotlinx.cinterop.DoubleVar
import kotlinx.cinterop.addressOf
import kotlinx.cinterop.alloc
import kotlinx.cinterop.allocArray
import kotlinx.cinterop.memScoped
import kotlinx.cinterop.ptr
import kotlinx.cinterop.reinterpret
import kotlinx.cinterop.set
import kotlinx.cinterop.usePinned
import kotlinx.cinterop.value
import platform.CoreFoundation.CFDataCreate
import platform.CoreFoundation.CFDataCreateMutable
import platform.CoreFoundation.CFDataGetBytePtr
import platform.CoreFoundation.CFDataGetLength
import platform.CoreFoundation.CFDictionaryCreate
import platform.CoreFoundation.CFDictionaryRef
import platform.CoreFoundation.CFNumberCreate
import platform.CoreFoundation.CFRelease
import platform.CoreFoundation.CFStringCreateWithCString
import platform.CoreFoundation.kCFNumberDoubleType
import platform.CoreFoundation.kCFStringEncodingUTF8
import platform.CoreFoundation.kCFTypeDictionaryKeyCallBacks
import platform.CoreFoundation.kCFTypeDictionaryValueCallBacks
import platform.CoreGraphics.CGColorRenderingIntent
import platform.CoreGraphics.CGColorSpaceCreateDeviceRGB
import platform.CoreGraphics.CGColorSpaceRelease
import platform.CoreGraphics.CGDataProviderCreateWithCFData
import platform.CoreGraphics.CGDataProviderRelease
import platform.CoreGraphics.CGImageAlphaInfo
import platform.CoreGraphics.CGImageCreate
import platform.CoreGraphics.CGImageRelease
import platform.CoreGraphics.kCGBitmapByteOrder32Big
import platform.ImageIO.CGImageDestinationAddImage
import platform.ImageIO.CGImageDestinationCreateWithData
import platform.ImageIO.CGImageDestinationFinalize
import platform.ImageIO.kCGImagePropertyAPNGDelayTime
import platform.ImageIO.kCGImagePropertyGIFDelayTime
import platform.ImageIO.kCGImagePropertyGIFDictionary
import platform.ImageIO.kCGImagePropertyPNGDictionary
import platform.posix.memcpy
import com.nexustools.knode.jest.dsl.JestSuite
import com.nexustools.knode.jest.dsl.JestSuiteNode
import com.nexustools.knode.jest.dsl.jestSuite
import com.nexustools.knode.jest.dsl.expect

private fun solidBuffer(w: Int, h: Int, r: Int, g: Int, b: Int, a: Int = 255): ImageBuffer {
    val bytes = ByteArray(w * h * 4)
    var i = 0
    while (i + 3 < bytes.size) {
        bytes[i] = r.toByte()
        bytes[i + 1] = g.toByte()
        bytes[i + 2] = b.toByte()
        bytes[i + 3] = a.toByte()
        i += 4
    }
    return ImageBuffer(w, h, PixelFormat.RGBA_8888, ImageColorSpace.SRGB, bytes)
}
private fun buildAnimatedContainer(
    uti: String,
    dictKey: platform.CoreFoundation.CFStringRef?,
    delayKey: platform.CoreFoundation.CFStringRef?,
    frames: List<Pair<ImageBuffer, Double>>
): ByteArray {
    val mutableData = CFDataCreateMutable(null, 0L)!!
    val utiCf = CFStringCreateWithCString(null, uti, kCFStringEncodingUTF8)!!
    val dest = CGImageDestinationCreateWithData(mutableData, utiCf, frames.size.toULong(), null)!!
    CFRelease(utiCf)

    try {
        for ((buf, delaySec) in frames) {
            val cfData = buf.bytes.usePinned { pinned ->
                CFDataCreate(null, pinned.addressOf(0).reinterpret(), buf.bytes.size.toLong())
            }!!
            val provider = CGDataProviderCreateWithCFData(cfData)!!
            CFRelease(cfData)
            val cs = CGColorSpaceCreateDeviceRGB()!!
            val bitmapInfo = kCGBitmapByteOrder32Big or CGImageAlphaInfo.kCGImageAlphaPremultipliedLast.value
            val cgImg = CGImageCreate(
                buf.width.toULong(),
                buf.height.toULong(),
                8uL,
                32uL,
                (buf.width * 4).toULong(),
                cs,
                bitmapInfo,
                provider,
                null,
                true,
                CGColorRenderingIntent.kCGRenderingIntentDefault
            )!!
            CGDataProviderRelease(provider)
            CGColorSpaceRelease(cs)

            val frameProps: CFDictionaryRef? = memScoped {
                val delayVal = alloc<DoubleVar>()
                delayVal.value = delaySec
                val numRef = CFNumberCreate(null, kCFNumberDoubleType, delayVal.ptr)!!

                val innerKeys = allocArray<COpaquePointerVar>(1)
                val innerVals = allocArray<COpaquePointerVar>(1)
                innerKeys[0] = delayKey
                innerVals[0] = numRef
                val innerDict = CFDictionaryCreate(
                    null,
                    innerKeys,
                    innerVals,
                    1L,
                    kCFTypeDictionaryKeyCallBacks.ptr,
                    kCFTypeDictionaryValueCallBacks.ptr
                )!!
                CFRelease(numRef)

                val outerKeys = allocArray<COpaquePointerVar>(1)
                val outerVals = allocArray<COpaquePointerVar>(1)
                outerKeys[0] = dictKey
                outerVals[0] = innerDict
                val outerDict = CFDictionaryCreate(
                    null,
                    outerKeys,
                    outerVals,
                    1L,
                    kCFTypeDictionaryKeyCallBacks.ptr,
                    kCFTypeDictionaryValueCallBacks.ptr
                )
                CFRelease(innerDict)
                outerDict
            }

            try {
                CGImageDestinationAddImage(dest, cgImg, frameProps)
            } finally {
                if (frameProps != null) CFRelease(frameProps)
                CGImageRelease(cgImg)
            }
        }
        expect(CGImageDestinationFinalize(dest)).toBe(true)
        val len = CFDataGetLength(mutableData).toInt()
        val ptr = CFDataGetBytePtr(mutableData)!!
        val out = ByteArray(len)
        out.usePinned { pinned ->
            memcpy(pinned.addressOf(0), ptr, len.toULong())
        }
        return out
    } finally {
        CFRelease(dest)
        CFRelease(mutableData)
    }
}

@JestSuite
val appleImageIoAndSvgSuite: JestSuiteNode = jestSuite("AppleImageIoAndSvgTest") {

    it("encodeAndDecodePngJpegBmpTiffAndProbeMetadata") {

        val codec = AppleImageIoCodecNativeImpl()
        try {
            val src = ImageBuffer(16, 12, PixelFormat.RGBA_8888, ImageColorSpace.SRGB)
            for (y in 0 until 12) {
                for (x in 0 until 16) {
                    val off = (y * 16 + x) * 4
                    src.bytes[off] = if (x < 8) 220.toByte() else 30.toByte()
                    src.bytes[off + 1] = 140.toByte()
                    src.bytes[off + 2] = 60.toByte()
                    src.bytes[off + 3] = 255.toByte()
                }
            }

            val pngBytes = codec.encode(src, ImageEncodeOptions(format = ImageFormat.PNG))
            expect(pngBytes).toBeNotNull(); if (pngBytes == null) throw AssertionError("Expected pngBytes to be non-null")
            expect(pngBytes.size > 20).toBe(true)

            val pngMeta = codec.probeMetadata(ImageSource.fromBytes(pngBytes))
            expect(pngMeta).toBeNotNull(); if (pngMeta == null) throw AssertionError("Expected pngMeta to be non-null")
            expect(pngMeta.format).toEqual(ImageFormat.PNG)
            expect(pngMeta.width).toEqual(16)
            expect(pngMeta.height).toEqual(12)
            expect(pngMeta.frameCount).toEqual(1)

            val decodedPng = codec.decode(ImageSource.fromBytes(pngBytes), ImageDecodeOptions())
            expect(decodedPng).toBeNotNull(); if (decodedPng == null) throw AssertionError("Expected decodedPng to be non-null")
            expect(decodedPng.width).toEqual(16)
            expect(decodedPng.height).toEqual(12)
            val leftPx = decodedPng.getPixel(2, 2)
            expect(leftPx.r > 180).toBe(true)

            val scaledPng = codec.decode(
                ImageSource.fromBytes(pngBytes),
                ImageDecodeOptions(targetWidth = 8, targetHeight = 6, preferredPixelFormat = PixelFormat.BGRA_8888)
            )
            expect(scaledPng).toBeNotNull(); if (scaledPng == null) throw AssertionError("Expected scaledPng to be non-null")
            expect(scaledPng.width).toEqual(8)
            expect(scaledPng.height).toEqual(6)
            expect(scaledPng.pixelFormat).toEqual(PixelFormat.BGRA_8888)

            for (fmt in listOf(ImageFormat.JPEG, ImageFormat.BMP, ImageFormat.TIFF, ImageFormat.GIF)) {
                val encoded = codec.encode(src, ImageEncodeOptions(format = fmt, quality = 90))
                expect(encoded).toBeNotNull(); if (encoded == null) throw AssertionError("Expected encoded to be non-null")
                val meta = codec.probeMetadata(ImageSource.fromBytes(encoded))
                expect(meta).toBeNotNull(); if (meta == null) throw AssertionError("Expected meta to be non-null")
                expect(meta.format).toEqual(fmt)
                val dec = codec.decode(ImageSource.fromBytes(encoded), ImageDecodeOptions())
                expect(dec).toBeNotNull(); if (dec == null) throw AssertionError("Expected dec to be non-null")
                expect(dec.width).toEqual(16)
                expect(dec.height).toEqual(12)
            }
        } finally {
            codec.dispose()
        }

    }


    it("rasterizeSvgWithShapesPathsAndTargets") {

        val svg = """
            <svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 100 100" width="100" height="100">
              <rect x="0" y="0" width="100" height="100" fill="#00FF00" />
              <path d="M 10 10 L 40 10 L 40 40 L 10 40 Z" fill="rgb(255, 0, 0)" />
              <circle cx="75" cy="75" r="15" fill="#0000FF" />
            </svg>
        """.trimIndent().encodeToByteArray()

        val codec = AppleImageIoCodecNativeImpl()
        try {
            val meta = codec.probeMetadata(ImageSource.fromBytes(svg))
            expect(meta).toBeNotNull(); if (meta == null) throw AssertionError("Expected meta to be non-null")
            expect(meta.format).toEqual(ImageFormat.SVG)
            expect(meta.width).toEqual(100)
            expect(meta.height).toEqual(100)

            val rendered = codec.decode(ImageSource.fromBytes(svg), ImageDecodeOptions())
            expect(rendered).toBeNotNull(); if (rendered == null) throw AssertionError("Expected rendered to be non-null")
            expect(rendered.width).toEqual(100)
            expect(rendered.height).toEqual(100)

            // Verify red square at (20, 20), blue circle at (75, 75), green background at (80, 20)
            val redPx = rendered.getPixel(20, 20)
            expect(redPx.r > 220 && redPx.g < 30 && redPx.b < 30).toBe(true)

            val bluePx = rendered.getPixel(75, 75)
            expect(bluePx.b > 220 && bluePx.r < 30 && bluePx.g < 30).toBe(true)

            val greenPx = rendered.getPixel(80, 20)
            expect(greenPx.g > 220 && greenPx.r < 30 && greenPx.b < 30).toBe(true)

            val halfSize = codec.decode(
                ImageSource.fromBytes(svg),
                ImageDecodeOptions(targetWidth = 50, targetHeight = 50)
            )
            expect(halfSize).toBeNotNull(); if (halfSize == null) throw AssertionError("Expected halfSize to be non-null")
            expect(halfSize.width).toEqual(50)
            expect(halfSize.height).toEqual(50)
        } finally {
            codec.dispose()
        }

    }


    it("decodeAnimatedGifAndApngExtractsRealPerFrameDelays") {

        val codec = AppleImageIoCodecNativeImpl()
        try {
            val frames = listOf(
                solidBuffer(8, 8, 255, 0, 0) to 0.04,
                solidBuffer(8, 8, 0, 255, 0) to 0.12,
                solidBuffer(8, 8, 0, 0, 255) to 0.25
            )
            val animatedGifBytes = buildAnimatedContainer(
                uti = AppleUniformTypeHelper.utiForImageFormat(ImageFormat.GIF)!!,
                dictKey = kCGImagePropertyGIFDictionary,
                delayKey = kCGImagePropertyGIFDelayTime,
                frames = frames
            )

            val gifMeta = codec.probeMetadata(ImageSource.fromBytes(animatedGifBytes))
            expect(gifMeta).toBeNotNull(); if (gifMeta == null) throw AssertionError("Expected gifMeta to be non-null")
            expect(gifMeta.format).toEqual(ImageFormat.GIF)
            expect(gifMeta.isAnimated).toBe(true)
            expect(gifMeta.frameCount).toEqual(3)

            val decodedGif = codec.decodeAnimated(ImageSource.fromBytes(animatedGifBytes), ImageDecodeOptions())
            expect(decodedGif).toBeNotNull(); if (decodedGif == null) throw AssertionError("Expected decodedGif to be non-null")
            expect(decodedGif.frames.size).toEqual(3)
            expect(decodedGif.frames[0].durationMs).toEqual(40)
            expect(decodedGif.frames[1].durationMs).toEqual(120)
            expect(decodedGif.frames[2].durationMs).toEqual(250)
            expect(decodedGif.frames[0].buffer.getPixel(2, 2).r > 200).toBe(true)
            expect(decodedGif.frames[1].buffer.getPixel(2, 2).g > 200).toBe(true)
            expect(decodedGif.frames[2].buffer.getPixel(2, 2).b > 200).toBe(true)
            expect(decodedGif.frameAtTimeMs(50).frameIndex).toEqual(1)

            val animatedApngBytes = buildAnimatedContainer(
                uti = AppleUniformTypeHelper.utiForImageFormat(ImageFormat.PNG)!!,
                dictKey = kCGImagePropertyPNGDictionary,
                delayKey = kCGImagePropertyAPNGDelayTime,
                frames = listOf(
                    solidBuffer(6, 6, 255, 255, 0) to 0.06,
                    solidBuffer(6, 6, 0, 255, 255) to 0.18
                )
            )
            val decodedApng = codec.decodeAnimated(ImageSource.fromBytes(animatedApngBytes), ImageDecodeOptions())
            expect(decodedApng).toBeNotNull(); if (decodedApng == null) throw AssertionError("Expected decodedApng to be non-null")
            expect(decodedApng.frames.size).toEqual(2)
            expect(decodedApng.frames[0].durationMs).toEqual(60)
            expect(decodedApng.frames[1].durationMs).toEqual(180)
        } finally {
            codec.dispose()
        }

    }
}
