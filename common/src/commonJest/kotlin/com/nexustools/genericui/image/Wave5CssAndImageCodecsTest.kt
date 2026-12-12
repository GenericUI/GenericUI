package com.nexustools.genericui.image

import com.nexustools.genericui.component.layout.Container
import com.nexustools.genericui.image.cache.ImageCacheManager
import com.nexustools.genericui.image.codec.LibJpegCodec
import com.nexustools.genericui.image.codec.LibPngCodec
import com.nexustools.genericui.image.codec.LibWebpCodec
import com.nexustools.genericui.nativeimpl.image.ImageCodecNativeImpl
import com.nexustools.genericui.style.color.RgbaColor
import com.nexustools.genericui.style.css.CssStyleSheet
import com.nexustools.knode.jest.dsl.JestSuite
import com.nexustools.knode.jest.dsl.JestSuiteNode
import com.nexustools.knode.jest.dsl.jestSuite

private class W5NativeImageCodec : ImageCodecNativeImpl {
    override val codecBackendName: String = "W5NativeCodec"
    override var isDisposed: Boolean = false
    override fun dispose() { isDisposed = true }
    override fun probeMetadata(source: ImageSource): ImageMetadata? =
        if (source.uriOrPath == "native://w5/probed.png") ImageMetadata(22, 14, ImageFormat.PNG, hasAlpha = true) else null
    override fun decode(source: ImageSource, options: ImageDecodeOptions): ImageBuffer? =
        if (source.uriOrPath == "native://w5/native.png") ImageBuffer(16, 12, PixelFormat.RGBA_8888) else null
    override fun decodeAnimated(source: ImageSource, options: ImageDecodeOptions): AnimatedImage? = null
    override fun encode(buffer: ImageBuffer, options: ImageEncodeOptions): ByteArray? = null
}

private fun w5Le32(v: Int): ByteArray = byteArrayOf(
    (v and 0xFF).toByte(),
    ((v ushr 8) and 0xFF).toByte(),
    ((v ushr 16) and 0xFF).toByte(),
    ((v ushr 24) and 0xFF).toByte()
)

private fun w5Le24(v: Int): ByteArray = byteArrayOf(
    (v and 0xFF).toByte(),
    ((v ushr 8) and 0xFF).toByte(),
    ((v ushr 16) and 0xFF).toByte()
)

private fun w5Riff(chunks: List<Pair<String, ByteArray>>): ByteArray {
    val body = mutableListOf<Byte>()
    for (b in "WEBP".encodeToByteArray()) body.add(b)
    for ((tag, payload) in chunks) {
        for (b in tag.encodeToByteArray()) body.add(b)
        for (b in w5Le32(payload.size)) body.add(b)
        for (b in payload) body.add(b)
        if ((payload.size and 1) == 1) body.add(0)
    }
    val out = mutableListOf<Byte>()
    for (b in "RIFF".encodeToByteArray()) out.add(b)
    for (b in w5Le32(body.size)) out.add(b)
    out.addAll(body)
    return out.toByteArray()
}

@JestSuite
val wave5CssAndImageCodecsSuite: JestSuiteNode = jestSuite("Wave5CssAndImageCodecsTest") {

    test("CssStyleSheet descendant & media invalidation edge branches and selector references") {
        val sheet = CssStyleSheet.parse(
            """
            #anc-req.need-cls:not(.skip-cls):hover .target-a { color: #111111; }
            section.panel:not(#bad-id):not(article):focus .target-b { opacity: 0.5; }
            .plain-item { color: #222222; }
            @media (min-width: 800px) {
                .only-large { opacity: 0.7; }
                span { color: #333333; }
            }
            """.trimIndent()
        )
        expect(sheet.isClassReferencedInSubject("plain-item")).toBe(true)
        expect(sheet.isClassReferencedInSubject("nonexistent")).toBe(false)
        expect(sheet.isClassReferencedInAncestor("need-cls")).toBe(true)
        expect(sheet.isClassReferencedInAncestor("plain-item")).toBe(false)

        val anc = Container().apply {
            id = "anc-req"
            addClass("need-cls")
            isHovered = true
        }
        val subCls = linkedSetOf<String>()
        val subIds = linkedSetOf<String>()
        val subTags = linkedSetOf<String>()
        val mode = sheet.collectDescendantInvalidation(
            component = anc,
            changedClasses = listOf("need-cls"),
            outSubjectClasses = subCls,
            outSubjectIds = subIds,
            outSubjectTags = subTags
        )
        expect(mode).toBe(CssStyleSheet.DESCENDANT_INVALIDATION_TARGETED)
        expect("target-a" in subCls).toBe(true)

        // Unchanged viewport returns NONE
        expect(
            sheet.collectMediaInvalidation(1000, 1000, linkedSetOf(), linkedSetOf(), linkedSetOf())
        ).toBe(CssStyleSheet.DESCENDANT_INVALIDATION_NONE)

        // Same media bucket on both widths returns NONE
        expect(
            sheet.collectMediaInvalidation(900, 1100, linkedSetOf(), linkedSetOf(), linkedSetOf())
        ).toBe(CssStyleSheet.DESCENDANT_INVALIDATION_NONE)

        // Empty sheet returns NONE
        expect(
            CssStyleSheet.empty().collectDescendantInvalidation(anc, listOf("need-cls"), linkedSetOf(), linkedSetOf(), linkedSetOf())
        ).toBe(CssStyleSheet.DESCENDANT_INVALIDATION_NONE)
    }

    test("ImageLoader and ImageCacheManager memory, placeholder, native codec, platform hook, and disk cache") {
        val prevCodec = ImageLoader.activeNativeCodec
        val prevPlatformHook = ImageLoader.platformDecoderHook
        ImageCacheManager.clearCache()
        try {
            val phDark = ImageLoader.createDefaultPlaceholderBuffer(12, 10, darkTheme = true)
            val phLight = ImageLoader.createDefaultPlaceholderBuffer(12, 10, darkTheme = false)
            expect(phDark.width).toBe(12)
            expect(phLight.height).toBe(10)

            val samplePng = LibPngCodec.encode(
                ImageBuffer(4, 4, PixelFormat.RGBA_8888).apply {
                    setPixel(0, 0, RgbaColor(10, 20, 30, 255))
                }
            )
            val entry = ImageCacheManager.putInCache("local://w5/put.png", samplePng)
            expect(entry.width).toBe(4)
            expect(ImageCacheManager.getCacheEntry("local://w5/put.png") != null).toBe(true)
            expect(ImageCacheManager.isCached("local://w5/put.png")).toBe(true)

            val loadedFromCache = ImageLoader.load(ImageSource.fromUrl("local://w5/put.png"))
            expect(loadedFromCache.width).toBe(4)

            val asyncBuf = ImageCacheManager.fetchAndCacheBuffer("local://w5/put.png")
            expect(asyncBuf != null && asyncBuf.length > 0).toBe(true)

            // Native codec + probeMetadata
            val nativeCodec = W5NativeImageCodec()
            ImageLoader.activeNativeCodec = nativeCodec
            expect(ImageLoader.probeMetadata(ImageSource.fromUrl("native://w5/probed.png")).width).toBe(22)
            expect(ImageLoader.load(ImageSource.fromUrl("native://w5/native.png")).width).toBe(16)

            // platformDecoderHook fallback (non-HTTP custom scheme so sync load uses hook directly)
            ImageLoader.activeNativeCodec = null
            ImageLoader.platformDecoderHook = { _, _ -> ImageBuffer(9, 7, PixelFormat.RGBA_8888) }
            val hookBuf = ImageLoader.load(ImageSource.fromUrl("local://w5/hook.png"))
            expect(hookBuf.width).toBe(9)
            expect(ImageLoader.getCachedInMemory(ImageSource.fromUrl("local://w5/hook.png"))?.width).toBe(9)
            expect(ImageLoader.getCachedInMemory(ImageSource.fromBytes(samplePng))).toBeNull()
            expect(ImageLoader.getCachedInMemory(ImageSource.fromBuffer(ImageBuffer(3, 3, PixelFormat.RGBA_8888)))?.width).toBe(3)

            // Async load from memoryBuffer & memory://
            ImageLoader.registerMemoryBuffer("memory://w5_mem", ImageBuffer(5, 5, PixelFormat.RGBA_8888))
            expect(ImageLoader.loadAsync(ImageSource.fromUrl("memory://w5_mem")).width).toBe(5)
            expect(ImageLoader.loadAsync(ImageSource.fromBuffer(ImageBuffer(7, 7, PixelFormat.RGBA_8888))).width).toBe(7)
        } finally {
            ImageLoader.activeNativeCodec = prevCodec
            ImageLoader.platformDecoderHook = prevPlatformHook
            ImageLoader.evictFromCache("local://w5/put.png")
            ImageLoader.evictFromCache("native://w5/native.png")
            ImageLoader.evictFromCache("local://w5/hook.png")
            ImageLoader.evictFromCache("memory://w5_mem")
            ImageCacheManager.clearCache()
        }
    }

    test("LibWebpCodec error guards, ALPH vertical filter, and LibJpegCodec APP0 cm DPI & hooks") {
        val prevWebpDecode = LibWebpCodec.nativeLibWebpDecodeHook
        val prevWebpEncode = LibWebpCodec.nativeLibWebpEncodeHook
        val prevJpegDecode = LibJpegCodec.nativeLibJpegDecodeHook
        val prevJpegEncode = LibJpegCodec.nativeLibJpegEncodeHook
        try {
            // LibWebpCodec malformed streams
            for (badStream in listOf(
                "NOTWEBP!".encodeToByteArray(),
                w5Riff(listOf("VP8X" to byteArrayOf(1, 2, 3))),
                w5Riff(listOf("VP8 " to byteArrayOf(0, 0, 0, 0x9D.toByte(), 0x01, 0x2A, 2, 0, 2, 0))),
                w5Riff(emptyList()),
                w5Riff(listOf("ANMF" to ByteArray(8))),
                w5Riff(listOf("ANMF" to ByteArray(16)))
            )) {
                var threw = false
                try {
                    LibWebpCodec.decode(badStream)
                } catch (_: Throwable) {
                    threw = true
                }
                expect(threw).toBe(true)
            }

            // ALPH vertical filter (filteringMethod = 2 -> flags = 0x08): row0=[100, 120+100=220], row1=[10+100=110, 20+220=240]
            val alphVert = byteArrayOf(0x08, 100, 120, 10, 20)
            val decodedAlph = LibWebpCodec.decodeAlphaChunk(alphVert, 2, 2)
            expect(decodedAlph[2].toInt() and 0xFF).toBe(110)
            expect(decodedAlph[3].toInt() and 0xFF).toBe(240)

            var badAlphMethod = false
            try {
                LibWebpCodec.decodeAlphaChunk(byteArrayOf(0x02, 0), 1, 1)
            } catch (_: IllegalArgumentException) {
                badAlphMethod = true
            }
            expect(badAlphMethod).toBe(true)

            var truncatedAlph = false
            try {
                LibWebpCodec.decodeAlphaChunk(byteArrayOf(0x00, 1), 2, 2)
            } catch (_: IllegalArgumentException) {
                truncatedAlph = true
            }
            expect(truncatedAlph).toBe(true)

            // LibJpegCodec APP0 cm units (units=2) + decode/encode hooks
            val jpegApp0Cm = byteArrayOf(
                0xFF.toByte(), 0xD8.toByte(),
                0xFF.toByte(), 0xE0.toByte(), 0x00, 0x10, // APP0 len=16
                0x4A, 0x46, 0x49, 0x46, 0x00, 0x01, 0x01,
                0x02, // units = cm
                0x00, 0x28, // 40 px/cm -> 101.6 dpi
                0x00, 0x28,
                0x00, 0x00,
                0xFF.toByte(), 0xD9.toByte()
            )
            val jpegMeta = LibJpegCodec.probeJpegMetadata(jpegApp0Cm)
            expect(jpegMeta.dpiX > 100f).toBe(true)

            val stubBuf = ImageBuffer(2, 2, PixelFormat.RGBA_8888)
            LibJpegCodec.nativeLibJpegDecodeHook = { stubBuf }
            LibJpegCodec.nativeLibJpegEncodeHook = { _, _ -> byteArrayOf(1, 2, 3) }
            expect(LibJpegCodec.decode(jpegApp0Cm) === stubBuf).toBe(true)
            expect(LibJpegCodec.encode(stubBuf).size).toBe(3)
        } finally {
            LibWebpCodec.nativeLibWebpDecodeHook = prevWebpDecode
            LibWebpCodec.nativeLibWebpEncodeHook = prevWebpEncode
            LibJpegCodec.nativeLibJpegDecodeHook = prevJpegDecode
            LibJpegCodec.nativeLibJpegEncodeHook = prevJpegEncode
        }
    }
}
