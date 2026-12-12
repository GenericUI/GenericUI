package com.nexustools.genericui.image

import com.nexustools.genericui.image.codec.LibPngCodec
import com.nexustools.genericui.style.color.RgbaColor
import com.nexustools.knode.jest.dsl.JestSuite
import com.nexustools.knode.jest.dsl.JestSuiteNode
import com.nexustools.knode.jest.dsl.jestSuite

private val PNG_SIG = byteArrayOf(
    0x89.toByte(), 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A
)

private val TEST_CRC_TABLE = IntArray(256).apply {
    for (n in 0 until 256) {
        var c = n
        for (k in 0 until 8) {
            c = if ((c and 1) != 0) (0xEDB88320.toInt() xor (c ushr 1)) else (c ushr 1)
        }
        this[n] = c
    }
}

private fun pngInt32BE(v: Int): ByteArray = byteArrayOf(
    ((v ushr 24) and 0xFF).toByte(),
    ((v ushr 16) and 0xFF).toByte(),
    ((v ushr 8) and 0xFF).toByte(),
    (v and 0xFF).toByte()
)

private fun pngCrc32(typeBytes: ByteArray, data: ByteArray): Int {
    var c = -1
    for (b in typeBytes) c = TEST_CRC_TABLE[(c xor (b.toInt() and 0xFF)) and 0xFF] xor (c ushr 8)
    for (b in data) c = TEST_CRC_TABLE[(c xor (b.toInt() and 0xFF)) and 0xFF] xor (c ushr 8)
    return c xor -1
}

private fun makeChunk(type: String, data: ByteArray): ByteArray {
    val typeBytes = type.encodeToByteArray()
    val crc = pngCrc32(typeBytes, data)
    return pngInt32BE(data.size) + typeBytes + data + pngInt32BE(crc)
}

private fun wrapZlibStored(raw: ByteArray): ByteArray {
    val header = byteArrayOf(0x78, 0x01)
    val len = raw.size
    val nlen = len xor 0xFFFF
    val blockHdr = byteArrayOf(
        0x01,
        (len and 0xFF).toByte(), ((len ushr 8) and 0xFF).toByte(),
        (nlen and 0xFF).toByte(), ((nlen ushr 8) and 0xFF).toByte()
    )
    var s1 = 1
    var s2 = 0
    for (b in raw) {
        s1 = (s1 + (b.toInt() and 0xFF)) % 65521
        s2 = (s2 + s1) % 65521
    }
    val adler = (s2 shl 16) or s1
    return header + blockHdr + raw + pngInt32BE(adler)
}

private fun buildPng(
    width: Int,
    height: Int,
    bitDepth: Int,
    colorType: Int,
    interlace: Int,
    rawScanlines: ByteArray,
    extraChunks: List<Pair<String, ByteArray>> = emptyList()
): ByteArray {
    val ihdr = ByteArray(13)
    pngInt32BE(width).copyInto(ihdr, 0)
    pngInt32BE(height).copyInto(ihdr, 4)
    ihdr[8] = bitDepth.toByte()
    ihdr[9] = colorType.toByte()
    ihdr[10] = 0
    ihdr[11] = 0
    ihdr[12] = interlace.toByte()

    val parts = mutableListOf<ByteArray>()
    parts.add(PNG_SIG)
    parts.add(makeChunk("IHDR", ihdr))
    for ((t, d) in extraChunks) {
        parts.add(makeChunk(t, d))
    }
    parts.add(makeChunk("IDAT", wrapZlibStored(rawScanlines)))
    parts.add(makeChunk("IEND", ByteArray(0)))

    val total = parts.sumOf { it.size }
    val out = ByteArray(total)
    var pos = 0
    for (p in parts) {
        p.copyInto(out, pos)
        pos += p.size
    }
    return out
}

@JestSuite
val libPngCodecCoverageSuite: JestSuiteNode = jestSuite("LibPngCodecCoverageTest") {
    afterEach {
        LibPngCodec.nativeLibPngDecodeHook = null
        LibPngCodec.nativeLibPngEncodeHook = null
    }

    it("coversProbeMetadataWithTrnsPhysAndActlAndInvalidInputs") {
        // Short buffer returns 1x1 fallback
        val shortMeta = LibPngCodec.probePngMetadata(byteArrayOf(1, 2, 3))
        expect(shortMeta.width).toEqual(1)

        // pHYs (3779 px/m ~= 96 dpi), tRNS, acTL (3 frames)
        val phys = pngInt32BE(3779) + pngInt32BE(3779) + byteArrayOf(1)
        val actl = pngInt32BE(3) + pngInt32BE(0)
        val trns = byteArrayOf(0, 10, 0, 20, 0, 30)
        val png = buildPng(
            width = 2,
            height = 1,
            bitDepth = 8,
            colorType = 2,
            interlace = 0,
            rawScanlines = byteArrayOf(0, 10, 20, 30, 40, 50, 60),
            extraChunks = listOf("pHYs" to phys, "tRNS" to trns, "acTL" to actl)
        )
        val meta = LibPngCodec.probePngMetadata(png)
        expect(meta.width).toEqual(2)
        expect(meta.hasAlpha).toBe(true)
        expect(meta.isAnimated).toBe(true)
        expect(meta.frameCount).toEqual(3)
        expect(meta.dpiX > 90f).toBe(true)

        // Invalid signature & bad zlib fallback
        expect(LibPngCodec.decode(ByteArray(40)).width).toEqual(1)
        val badIdat = PNG_SIG + makeChunk("IHDR", ByteArray(13).apply {
            pngInt32BE(2).copyInto(this, 0)
            pngInt32BE(2).copyInto(this, 4)
            this[8] = 8; this[9] = 6
        }) + makeChunk("IDAT", byteArrayOf(0x78, 0x01, 0xFF.toByte())) + makeChunk("IEND", ByteArray(0))
        expect(LibPngCodec.decode(badIdat).width).toEqual(2)
    }

    it("coversAllPngColorTypesBitDepthsFiltersAndAdam7Interlacing") {
        // 1. ColorType 2 (RGB 8-bit) with tRNS transparent key + Sub/Up/Average/Paeth filters (2x4)
        val trnsRgb = byteArrayOf(0, 10, 0, 20, 0, 30)
        val rgbScanlines = byteArrayOf(
            0, 10, 20, 30, 50, 60, 70,          // None: (10,20,30)->alpha 0, (50,60,70)->alpha 255
            1, 10, 10, 10, 5, 5, 5,             // Sub: px0=(10,10,10), px1=(15,15,15)
            2, 1, 2, 3, 1, 2, 3,                // Up: px0=(11,12,13), px1=(16,17,18)
            3, 2, 2, 2, 2, 2, 2                 // Average
        )
        val rgbPng = buildPng(2, 4, 8, 2, 0, rgbScanlines, listOf("tRNS" to trnsRgb))
        val rgbBuf = LibPngCodec.decode(rgbPng)
        expect(rgbBuf.getPixel(0, 0).a).toEqual(0)
        expect(rgbBuf.getPixel(1, 0)).toEqual(RgbaColor(50, 60, 70, 255))
        expect(rgbBuf.getPixel(1, 1)).toEqual(RgbaColor(15, 15, 15, 255))
        expect(rgbBuf.getPixel(0, 2)).toEqual(RgbaColor(11, 12, 13, 255))

        // 2. ColorType 2 (RGB 16-bit) + Paeth filter (filter 4)
        val rgb16Scan = byteArrayOf(
            0, 0xAA.toByte(), 0, 0xBB.toByte(), 0, 0xCC.toByte(), 0,
            4, 0, 0, 0, 0, 0, 0
        )
        val rgb16Png = buildPng(1, 2, 16, 2, 0, rgb16Scan)
        val rgb16Buf = LibPngCodec.decode(rgb16Png)
        expect(rgb16Buf.getPixel(0, 0)).toEqual(RgbaColor(0xAA, 0xBB, 0xCC, 255))
        expect(rgb16Buf.getPixel(0, 1)).toEqual(RgbaColor(0xAA, 0xBB, 0xCC, 255))

        // 3. ColorType 6 (RGBA 16-bit)
        val rgba16Scan = byteArrayOf(0, 0x11, 0, 0x22, 0, 0x33, 0, 0x80.toByte(), 0)
        val rgba16Buf = LibPngCodec.decode(buildPng(1, 1, 16, 6, 0, rgba16Scan))
        expect(rgba16Buf.getPixel(0, 0)).toEqual(RgbaColor(0x11, 0x22, 0x33, 0x80))

        // 4. ColorType 3 (Indexed PLTE + tRNS) at bitDepth 4 and bitDepth 2 and bitDepth 1
        val plte = byteArrayOf(
            255.toByte(), 0, 0,
            0, 255.toByte(), 0,
            0, 0, 255.toByte(),
            128.toByte(), 128.toByte(), 128.toByte()
        )
        val trnsPal = byteArrayOf(255.toByte(), 100)
        // 4-bit indexed 2x1: indices 0 and 1 -> byte 0x01
        val pal4 = LibPngCodec.decode(buildPng(2, 1, 4, 3, 0, byteArrayOf(0, 0x01), listOf("PLTE" to plte, "tRNS" to trnsPal)))
        expect(pal4.getPixel(0, 0)).toEqual(RgbaColor(255, 0, 0, 255))
        expect(pal4.getPixel(1, 0)).toEqual(RgbaColor(0, 255, 0, 100))

        // 2-bit indexed 4x1: indices 0,1,2,3 -> byte 0b00_01_10_11 = 0x1B
        val pal2 = LibPngCodec.decode(buildPng(4, 1, 2, 3, 0, byteArrayOf(0, 0x1B), listOf("PLTE" to plte)))
        expect(pal2.getPixel(2, 0)).toEqual(RgbaColor(0, 0, 255, 255))

        // 1-bit grayscale 2x1 with tRNS=0: bits 0,1 -> 0x40
        val gray1 = LibPngCodec.decode(buildPng(2, 1, 1, 0, 0, byteArrayOf(0, 0x40), listOf("tRNS" to byteArrayOf(0, 0))))
        expect(gray1.getPixel(0, 0).a).toEqual(0)
        expect(gray1.getPixel(1, 0)).toEqual(RgbaColor(255, 255, 255, 255))

        // 5. ColorType 4 (Gray + Alpha 8-bit and 16-bit)
        val ga8 = LibPngCodec.decode(buildPng(1, 1, 8, 4, 0, byteArrayOf(0, 90, 200.toByte())))
        expect(ga8.getPixel(0, 0)).toEqual(RgbaColor(90, 90, 90, 200))
        val ga16 = LibPngCodec.decode(buildPng(1, 1, 16, 4, 0, byteArrayOf(0, 77, 0, 150.toByte(), 0)))
        expect(ga16.getPixel(0, 0)).toEqual(RgbaColor(77, 77, 77, 150))

        // 6. Adam7 interlaced 2x2 ColorType 0 (8-bit gray)
        // Passes with subimages for 2x2:
        // pass 0 (orig 0,0 step 8,8) -> 1x1 (pixel 0,0)
        // pass 4 (orig 0,0? no: pass 5 orig 1,0 step 2,2 -> 1x1 pixel 1,0; pass 6 orig 0,1 step 1,2 -> 2x1 pixels 0,1 and 1,1)
        val adam7Raw = byteArrayOf(
            0, 10,          // pass 0: (0,0)=10
            0, 20,          // pass 5: (1,0)=20
            0, 30, 40       // pass 6: (0,1)=30, (1,1)=40
        )
        val adam7Buf = LibPngCodec.decode(buildPng(2, 2, 8, 0, 1, adam7Raw))
        expect(adam7Buf.getPixel(0, 0).r).toEqual(10)
        expect(adam7Buf.getPixel(1, 0).r).toEqual(20)
        expect(adam7Buf.getPixel(0, 1).r).toEqual(30)
        expect(adam7Buf.getPixel(1, 1).r).toEqual(40)
    }

    it("coversNativeHooksOnLibPngCodec") {
        val sentinel = ImageBuffer(3, 3, PixelFormat.RGBA_8888)
        LibPngCodec.nativeLibPngDecodeHook = { sentinel }
        LibPngCodec.nativeLibPngEncodeHook = { _, _ -> byteArrayOf(9, 8, 7) }
        expect(LibPngCodec.decode(byteArrayOf(1, 2, 3))).toEqual(sentinel)
        expect(LibPngCodec.encode(sentinel, 9).toList()).toEqual(listOf<Byte>(9, 8, 7))
    }
}
