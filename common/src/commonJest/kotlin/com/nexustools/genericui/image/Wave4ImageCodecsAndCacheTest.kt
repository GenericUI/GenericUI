package com.nexustools.genericui.image

import com.nexustools.genericui.image.cache.ImageCacheManager
import com.nexustools.genericui.image.codec.LibJpegCodec
import com.nexustools.genericui.image.codec.LibPngCodec
import com.nexustools.genericui.nativeimpl.image.ImageCodecNativeImpl
import com.nexustools.genericui.res.DrawableResource
import com.nexustools.genericui.res.Resources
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

private class W4BitWriter {
    private val out = mutableListOf<Byte>()
    private var curByte = 0
    private var bitPos = 0

    fun writeBitsLsb(value: Int, count: Int) {
        for (i in 0 until count) {
            val bit = (value ushr i) and 1
            curByte = curByte or (bit shl bitPos)
            bitPos++
            if (bitPos == 8) {
                out.add(curByte.toByte())
                curByte = 0
                bitPos = 0
            }
        }
    }

    fun writeHuffmanMsb(code: Int, len: Int) {
        for (i in len - 1 downTo 0) {
            writeBitsLsb((code ushr i) and 1, 1)
        }
    }

    fun toByteArray(): ByteArray {
        if (bitPos > 0) {
            out.add(curByte.toByte())
            curByte = 0
            bitPos = 0
        }
        return out.toByteArray()
    }
}

private object W4PngStreamBuilder {
    private val CRC_TABLE = IntArray(256).apply {
        for (n in 0 until 256) {
            var c = n
            for (k in 0 until 8) {
                c = if ((c and 1) != 0) (0xEDB88320.toInt() xor (c ushr 1)) else (c ushr 1)
            }
            this[n] = c
        }
    }

    private fun crc32(type: ByteArray, data: ByteArray): Int {
        var c = 0xFFFFFFFF.toInt()
        for (b in type) c = CRC_TABLE[(c xor (b.toInt() and 0xFF)) and 0xFF] xor (c ushr 8)
        for (b in data) c = CRC_TABLE[(c xor (b.toInt() and 0xFF)) and 0xFF] xor (c ushr 8)
        return c xor 0xFFFFFFFF.toInt()
    }

    private fun adler32(data: ByteArray): Int {
        var s1 = 1
        var s2 = 0
        for (b in data) {
            s1 = (s1 + (b.toInt() and 0xFF)) % 65521
            s2 = (s2 + s1) % 65521
        }
        return (s2 shl 16) or s1
    }

    private fun writeBe32(list: MutableList<Byte>, v: Int) {
        list.add(((v ushr 24) and 0xFF).toByte())
        list.add(((v ushr 16) and 0xFF).toByte())
        list.add(((v ushr 8) and 0xFF).toByte())
        list.add((v and 0xFF).toByte())
    }

    private fun appendChunk(out: MutableList<Byte>, type: String, data: ByteArray) {
        val typeBytes = type.encodeToByteArray()
        writeBe32(out, data.size)
        for (b in typeBytes) out.add(b)
        for (b in data) out.add(b)
        writeBe32(out, crc32(typeBytes, data))
    }

    fun wrapZlib(deflatePayload: ByteArray, rawUncompressed: ByteArray): ByteArray {
        val res = mutableListOf<Byte>()
        res.add(0x78)
        res.add(0x9C.toByte())
        for (b in deflatePayload) res.add(b)
        writeBe32(res, adler32(rawUncompressed))
        return res.toByteArray()
    }

    fun buildPng(
        width: Int,
        height: Int,
        bitDepth: Int,
        colorType: Int,
        zlibIdat: ByteArray
    ): ByteArray {
        val out = mutableListOf<Byte>()
        val sig = byteArrayOf(0x89.toByte(), 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A)
        for (b in sig) out.add(b)

        val ihdr = ByteArray(13)
        ihdr[0] = ((width ushr 24) and 0xFF).toByte()
        ihdr[1] = ((width ushr 16) and 0xFF).toByte()
        ihdr[2] = ((width ushr 8) and 0xFF).toByte()
        ihdr[3] = (width and 0xFF).toByte()
        ihdr[4] = ((height ushr 24) and 0xFF).toByte()
        ihdr[5] = ((height ushr 16) and 0xFF).toByte()
        ihdr[6] = ((height ushr 8) and 0xFF).toByte()
        ihdr[7] = (height and 0xFF).toByte()
        ihdr[8] = bitDepth.toByte()
        ihdr[9] = colorType.toByte()
        appendChunk(out, "IHDR", ihdr)
        appendChunk(out, "IDAT", zlibIdat)
        appendChunk(out, "IEND", ByteArray(0))
        return out.toByteArray()
    }

    private fun writeFixedLitLen(w: W4BitWriter, sym: Int) {
        when (sym) {
            in 0..143 -> w.writeHuffmanMsb(0x30 + sym, 8)
            in 144..255 -> w.writeHuffmanMsb(0x190 + (sym - 144), 9)
            in 256..279 -> w.writeHuffmanMsb(sym - 256, 7)
            else -> w.writeHuffmanMsb(0xC0 + (sym - 280), 8)
        }
    }

    /**
     * Encodes raw scanline bytes using RFC 1951 Fixed Huffman (btype=1) plus an LZ77 back-reference
     * for the repeated tail of the scanlines.
     */
    fun deflateFixedHuffmanWithHistory(raw: ByteArray): ByteArray {
        val w = W4BitWriter()
        w.writeBitsLsb(1, 1) // BFINAL=1
        w.writeBitsLsb(1, 2) // BTYPE=1 (Fixed Huffman)
        // Emit first half as literals, then if >= 4 identical trailing bytes exist, use length=3/dist
        var i = 0
        while (i < raw.size) {
            if (i >= 4 && i + 3 <= raw.size &&
                raw[i] == raw[i - 4] && raw[i + 1] == raw[i - 3] && raw[i + 2] == raw[i - 2]
            ) {
                writeFixedLitLen(w, 257) // length = 3
                w.writeHuffmanMsb(3, 5) // dist code 3 -> base 4, 0 extra bits
                i += 3
            } else {
                writeFixedLitLen(w, raw[i].toInt() and 0xFF)
                i++
            }
        }
        writeFixedLitLen(w, 256) // end of block
        return wrapZlib(w.toByteArray(), raw)
    }

    /**
     * Encodes a small byte array using RFC 1951 Dynamic Huffman (btype=2) exercising code-length
     * RLE symbols 16 (repeat prev), 17 (repeat 0 short), and 18 (repeat 0 long).
     */
    fun deflateDynamicHuffman(raw: ByteArray): ByteArray {
        // Assign uniform 9-bit lengths to all 257 lit/len symbols? Wait: 257 * (1/512) < 1!
        // Specifically: sym 0..255 -> len 8 (256 * 1/256 = 1) would leave no room for 256!
        // Instead: assign len=9 to sym 0..256 (257 codes), which uses 257/512 of Kraft space.
        // Wait: HuffmanTree.build expects valid code lengths; unused codes or uniform 9-bit codes work cleanly!
        // To exercise RLE 16, 17, 18 in codeLengths (size = hlit + hdist = 257 + 1 = 258):
        // Put 256 (EOB) and all literals 0..255 with length 9? Wait: let's keep Kraft sum <= 1:
        // Only give length 8 to the unique byte values in `raw` plus sym 256, and 0 to the rest!
        // Even better: sym 0..255 -> only used bytes + sym 256 have non-zero lengths, creating long runs of 0s
        // (for RLE 17 & 18) and runs of identical non-zero lengths (for RLE 16)!
        val used = LinkedHashSet<Int>()
        for (b in raw) used.add(b.toInt() and 0xFF)
        used.add(256)
        // Assign bit length L such that 2^L >= used.size (e.g. if used.size <= 16 -> L = 4, <= 32 -> L = 5)
        var litBits = 4
        while ((1 shl litBits) < used.size) litBits++

        val hlit = 257
        val hdist = 1
        val litLengths = IntArray(hlit) { if (it in used) litBits else 0 }
        // Force at least 4 consecutive identical non-zero lengths at 0..3 so RLE 16 is exercised!
        for (k in 0..3) {
            if (litLengths[k] == 0) litLengths[k] = litBits
        }
        litLengths[10] = litBits // guarantees 6-zero gap (4..9) for RLE 17 alongside 11+ zero gap for RLE 18
        // Recompute litBits to fit total non-zero count
        val nonZeroCount = litLengths.count { it > 0 }
        litBits = 4
        while ((1 shl litBits) < nonZeroCount) litBits++
        for (k in litLengths.indices) {
            if (litLengths[k] > 0) litLengths[k] = litBits
        }

        val distLengths = intArrayOf(1) // dist sym 0 -> len 1
        val combined = IntArray(hlit + hdist) { idx ->
            if (idx < hlit) litLengths[idx] else distLengths[idx - hlit]
        }

        // Encode `combined` using RLE symbols 16, 17, 18 and literal lengths `litBits` and `1`
        val clOrder = intArrayOf(16, 17, 18, 0, 8, 7, 9, 6, 10, 5, 11, 4, 12, 3, 13, 2, 14, 1, 15)
        val rleSyms = mutableListOf<Pair<Int, Int>>() // sym to extraBitsVal
        var idx = 0
        while (idx < combined.size) {
            val v = combined[idx]
            if (v == 0) {
                var run = 1
                while (idx + run < combined.size && combined[idx + run] == 0 && run < 138) run++
                when {
                    run >= 11 -> {
                        rleSyms.add(18 to (run - 11))
                        idx += run
                    }
                    run >= 3 -> {
                        rleSyms.add(17 to (run - 3))
                        idx += run
                    }
                    else -> {
                        rleSyms.add(0 to 0)
                        idx++
                    }
                }
            } else {
                rleSyms.add(v to 0)
                idx++
                var rep = 0
                while (idx + rep < combined.size && combined[idx + rep] == v && rep < 6) rep++
                if (rep >= 3) {
                    rleSyms.add(16 to (rep - 3))
                    idx += rep
                }
            }
        }

        // Assign fixed 3-bit codes to the cl symbols we actually use: {0, 1, litBits, 16, 17, 18} (at most 6 symbols -> 3 bits fits up to 8!)
        val clCodeLengths = IntArray(19)
        for (sym in listOf(0, 1, litBits, 16, 17, 18)) {
            clCodeLengths[sym] = 3
        }
        val clCodes = buildCanonicalCodes(clCodeLengths)
        val litCodes = buildCanonicalCodes(litLengths)

        val w = W4BitWriter()
        w.writeBitsLsb(1, 1) // BFINAL=1
        w.writeBitsLsb(2, 2) // BTYPE=2 (Dynamic Huffman)
        w.writeBitsLsb(hlit - 257, 5)
        w.writeBitsLsb(hdist - 1, 5)
        w.writeBitsLsb(19 - 4, 4) // hclen = 19
        for (i in 0 until 19) {
            w.writeBitsLsb(clCodeLengths[clOrder[i]], 3)
        }
        for ((sym, extra) in rleSyms) {
            w.writeHuffmanMsb(clCodes[sym], clCodeLengths[sym])
            when (sym) {
                16 -> w.writeBitsLsb(extra, 2)
                17 -> w.writeBitsLsb(extra, 3)
                18 -> w.writeBitsLsb(extra, 7)
            }
        }
        for (b in raw) {
            val s = b.toInt() and 0xFF
            w.writeHuffmanMsb(litCodes[s], litLengths[s])
        }
        w.writeHuffmanMsb(litCodes[256], litLengths[256])
        return wrapZlib(w.toByteArray(), raw)
    }

    private fun buildCanonicalCodes(lengths: IntArray): IntArray {
        val maxBits = lengths.maxOrNull() ?: 0
        val blCount = IntArray(maxBits + 1)
        for (l in lengths) if (l > 0) blCount[l]++
        val nextCode = IntArray(maxBits + 1)
        var code = 0
        for (bits in 1..maxBits) {
            code = (code + blCount[bits - 1]) shl 1
            nextCode[bits] = code
        }
        return IntArray(lengths.size) { sym ->
            val l = lengths[sym]
            if (l > 0) nextCode[l]++ else 0
        }
    }
}

private class W4BrowserManagedNativeCodec(
    override val usesBrowserManagedImageLoading: Boolean = true,
    private val handleAsync: Boolean = true
) : ImageCodecNativeImpl {
    override val codecBackendName: String = "W4BrowserCodec"
    override var isDisposed: Boolean = false
    var decodeAsyncCalls = 0

    override fun dispose() { isDisposed = true }
    override fun probeMetadata(source: ImageSource): ImageMetadata? = ImageMetadata(12, 10, ImageFormat.PNG, PixelFormat.RGBA_8888, hasAlpha = true)
    override fun decode(source: ImageSource, options: ImageDecodeOptions): ImageBuffer? =
        ImageBuffer(12, 10, PixelFormat.RGBA_8888)

    override fun decodeAsync(
        source: ImageSource,
        options: ImageDecodeOptions,
        onLoaded: (ImageBuffer) -> Unit,
        onError: (Throwable) -> Unit
    ): Boolean {
        decodeAsyncCalls++
        if (!handleAsync) return false
        if (source.uriOrPath == "https://w4.test/fail") {
            onError(IllegalStateException("Simulated browser image error"))
        } else {
            val buf = ImageBuffer(8, 8, PixelFormat.RGBA_8888).apply {
                setPixel(0, 0, RgbaColor(10, 20, 30, 255))
            }
            onLoaded(buf)
        }
        return true
    }

    override fun decodeAnimated(source: ImageSource, options: ImageDecodeOptions): AnimatedImage? = null
    override fun encode(buffer: ImageBuffer, options: ImageEncodeOptions): ByteArray? = null
}

@JestSuite
val wave4ImageCodecsAndCacheSuite: JestSuiteNode = jestSuite("Wave4ImageCodecsAndCacheTest") {

    test("LibPngCodec inflateZlib Fixed Huffman (btype=1), Dynamic Huffman (btype=2 with RLE 16/17/18), Paeth filter, and 2-bit/4-bit sub-byte scaling") {
        // 1) Fixed Huffman (btype=1) + Paeth filter (type=4) + LZ77 copyFromHistory on 4x2 RGBA
        // Row 0: filter=0 (None), 4 pixels identical RGBA(40, 80, 120, 255) -> triggers LZ77 match!
        // Row 1: filter=4 (Paeth), delta=0 -> reconstructs identical pixels via paethPredictor(a, b, c)
        val rawRgba = ByteArray(2 * (1 + 4 * 4))
        rawRgba[0] = 0 // filter None
        for (px in 0 until 4) {
            val off = 1 + px * 4
            rawRgba[off] = 40
            rawRgba[off + 1] = 80
            rawRgba[off + 2] = 120
            rawRgba[off + 3] = 255.toByte()
        }
        val row1Start = 1 + 16
        rawRgba[row1Start] = 4 // filter Paeth, residuals = 0
        val fixedPng = W4PngStreamBuilder.buildPng(
            width = 4,
            height = 2,
            bitDepth = 8,
            colorType = 6,
            zlibIdat = W4PngStreamBuilder.deflateFixedHuffmanWithHistory(rawRgba)
        )
        val decodedFixed = LibPngCodec.decode(fixedPng)
        expect(decodedFixed.width).toBe(4)
        expect(decodedFixed.height).toBe(2)
        expect(decodedFixed.getPixel(3, 1).r).toBe(40)
        expect(decodedFixed.getPixel(3, 1).g).toBe(80)
        expect(decodedFixed.getPixel(3, 1).b).toBe(120)

        // 2) Dynamic Huffman (btype=2) + 2-bit grayscale (colorType=0, bitDepth=2)
        // Row 0: filter=0, byte = 0b00_01_10_11 = 0x1B -> samples 0, 1, 2, 3 -> scaled 0, 85, 170, 255
        // Row 1: filter=0, byte = 0b11_10_01_00 = 0xE4 -> samples 3, 2, 1, 0 -> scaled 255, 170, 85, 0
        val gray2Raw = byteArrayOf(
            0, 0x1B,
            0, 0xE4.toByte()
        )
        val dynGray2Png = W4PngStreamBuilder.buildPng(
            width = 4,
            height = 2,
            bitDepth = 2,
            colorType = 0,
            zlibIdat = W4PngStreamBuilder.deflateDynamicHuffman(gray2Raw)
        )
        val decodedGray2 = LibPngCodec.decode(dynGray2Png)
        expect(decodedGray2.width).toBe(4)
        expect(decodedGray2.height).toBe(2)
        expect(decodedGray2.getPixel(0, 0).r).toBe(0)
        expect(decodedGray2.getPixel(1, 0).r).toBe(85)
        expect(decodedGray2.getPixel(2, 0).r).toBe(170)
        expect(decodedGray2.getPixel(3, 0).r).toBe(255)

        // 3) Dynamic Huffman (btype=2) + 4-bit grayscale (colorType=0, bitDepth=4)
        // Row 0: filter=0, byte = 0x1F -> samples 1 (17), 15 (255)
        val gray4Raw = byteArrayOf(0, 0x1F)
        val dynGray4Png = W4PngStreamBuilder.buildPng(
            width = 2,
            height = 1,
            bitDepth = 4,
            colorType = 0,
            zlibIdat = W4PngStreamBuilder.deflateDynamicHuffman(gray4Raw)
        )
        val decodedGray4 = LibPngCodec.decode(dynGray4Png)
        expect(decodedGray4.getPixel(0, 0).r).toBe(17)
        expect(decodedGray4.getPixel(1, 0).r).toBe(255)

        // Regression: >= 24-byte non-PNG payload must fail PNG signature validation and return 1x1 fallback
        val fakePayload = ByteArray(32) { 0x41 } // 0x41414141 at offsets 16/20 would be > 1B px without signature check
        val nonPngMeta = LibPngCodec.probePngMetadata(fakePayload)
        expect(nonPngMeta.width).toBe(1)
        expect(nonPngMeta.height).toBe(1)
        expect(nonPngMeta.format).toEqual(ImageFormat.PNG)
        val nonPngBuf = LibPngCodec.decode(fakePayload)
        expect(nonPngBuf.width).toBe(1)
        expect(nonPngBuf.height).toBe(1)
    }

    test("LibJpegCodec truncated SOS entropy fallback and probe metadata edge cases") {
        // Construct a minimal SOF0 JPEG whose SOS scan data is abruptly truncated before completing MCUs,
        // triggering fillFallbackFromEntropy deterministically.
        val truncatedJpeg = byteArrayOf(
            0xFF.toByte(), 0xD8.toByte(), // SOI
            0xFF.toByte(), 0xC0.toByte(), 0x00, 0x11, // SOF0 len=17
            0x08, // precision
            0x00, 0x04, // height = 4
            0x00, 0x04, // width = 4
            0x03, // 3 components
            0x01, 0x11, 0x00,
            0x02, 0x11, 0x01,
            0x03, 0x11, 0x01,
            0xFF.toByte(), 0xDA.toByte(), 0x00, 0x0C, // SOS len=12
            0x03,
            0x01, 0x00,
            0x02, 0x11,
            0x03, 0x11,
            0x00, 0x3F, 0x00,
            0x12, 0x34, 0x56, 0x78, // non-Huffman entropy bytes without EOI
            0xFF.toByte(), 0xD9.toByte() // EOI
        )
        val meta = LibJpegCodec.probeJpegMetadata(truncatedJpeg)
        expect(meta.width).toBe(4)
        expect(meta.height).toBe(4)

        val decoded = LibJpegCodec.decode(truncatedJpeg)
        expect(decoded.width).toBe(4)
        expect(decoded.height).toBe(4)
    }

    test("ImageLoader getCachedInMemory, loadAsync suspend/callback, activeNativeCodec, and ImageCacheManager fetch/evict/LRU") {
        val prevCodec = ImageLoader.activeNativeCodec
        val prevLocalHook = ImageCacheManager.localResourceReaderHook
        val prevMaxMem = ImageCacheManager.maxMemoryEntries
        val prevMaxStrong = ImageCacheManager.maxStrongMemoryEntries
        val prevMaxStrongBytes = ImageCacheManager.maxStrongMemoryBytes
        ImageCacheManager.clearCache()
        try {
            val tinyPng = LibPngCodec.encode(
                ImageBuffer(4, 4, PixelFormat.RGBA_8888).apply {
                    setPixel(1, 1, RgbaColor(200, 50, 90, 255))
                }
            )
            val drawableResId = ResourceID(0x7f060044, ResourceType.DRAWABLE, "w4_cached_icon", "drawable/w4_cached_icon.png")
            val svgPoison = "<svg xmlns='http://www.w3.org/2000/svg' viewBox='0 0 8 8'><rect width='8' height='8' fill='#ff0000'/></svg>".encodeToByteArray()
            Resources.activeTable.registerDrawable(
                DrawableResource(drawableResId, format = "svg")
            )

            // Async fetch via GenericUiHttpClient enables strictly fresh sync reads afterward;
            // uncached/missing remote URLs fail fast with RemoteImageRequiresAsyncLoadException synchronously.
            val remoteUrl = "https://cdn.example.com/icons/w4_cached_icon.png"
            var fetchCount = 0
            com.nexustools.genericui.net.GenericUiHttpClient.upstream = object : com.nexustools.knode.api.KNodeFetchModule {
                override fun fetch(
                    url: String,
                    init: com.nexustools.knode.model.KNodeFetchRequestInit
                ): com.nexustools.knode.promise.KNodePromise<com.nexustools.knode.api.KNodeFetchResponse> {
                    val loop = com.nexustools.knode.loop.KNodeEventLoop.currentOrNull()
                        ?: com.nexustools.knode.loop.KNodeEventLoop.default
                    return if (url == remoteUrl || url == "https://cdn.example.com/async_pic.png") {
                        fetchCount++
                        val headers = com.nexustools.knode.modules.fetch.FetchHeaders(
                            mapOf("Cache-Control" to "max-age=60", "Content-Type" to "image/png")
                        )
                        val bodyStream = com.nexustools.knode.modules.stream.PassThrough().apply {
                            end(com.nexustools.knode.buffer.KNodeBuffer.wrap(tinyPng))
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
                                override fun arrayBuffer() = com.nexustools.knode.promise.KNodePromise.resolve(com.nexustools.knode.buffer.KNodeBuffer.wrap(tinyPng), loop)
                                override fun bytes() = com.nexustools.knode.promise.KNodePromise.resolve(com.nexustools.knode.buffer.KNodeBuffer.wrap(tinyPng), loop)
                                override fun text() = com.nexustools.knode.promise.KNodePromise.resolve("", loop)
                                override fun clone() = this
                            },
                            loop
                        )
                    } else {
                        com.nexustools.knode.promise.KNodePromise.reject(IllegalStateException("404"), loop)
                    }
                }

                override fun createHeaders(init: Map<String, String>) =
                    com.nexustools.knode.modules.fetch.FetchHeaders(init)
            }
            var threwUncachedSync = false
            try {
                ImageCacheManager.loadCachedOrFetch(remoteUrl, copyResult = true)
            } catch (_: com.nexustools.genericui.net.RemoteImageRequiresAsyncLoadException) {
                threwUncachedSync = true
            }
            expect(threwUncachedSync).toBe(true)

            val asyncPrefetched = kotlinx.coroutines.runBlocking {
                ImageCacheManager.loadCachedOrFetchAsync(remoteUrl, copyResult = true)
            }
            expect(asyncPrefetched != null).toBe(true)
            expect(asyncPrefetched?.width).toBe(4)
            expect(fetchCount).toBe(1)

            // Sized memory cache hit + getCachedInMemory unsized/sized paths
            val sizedOpts = ImageDecodeOptions(targetWidth = 8, targetHeight = 8)
            val cachedUnsized = ImageLoader.getCachedInMemory(ImageSource.fromUrl(remoteUrl))
            expect(cachedUnsized?.width).toBe(4)
            val resizedHit = ImageLoader.getCachedInMemory(ImageSource.fromUrl(remoteUrl), ImageDecodeOptions())
            expect(resizedHit?.width).toBe(4)

            // Load via async coroutine with activeNativeCodec = null
            val asyncLoaded = kotlinx.coroutines.runBlocking {
                ImageCacheManager.loadCachedOrFetchAsync("https://cdn.example.com/async_pic.png")
            }
            expect(asyncLoaded?.width).toBe(4)

            // Put sized entry into strong cache and test evict() clearing both unsized and "@..." sized entries
            val sizedBuf = ImageBuffer(8, 8, PixelFormat.RGBA_8888)
            ImageCacheManager.putInCache("$remoteUrl@8x8", sizedBuf)
            expect(ImageCacheManager.getMemoryCached("$remoteUrl@8x8") != null).toBe(true)
            expect(ImageCacheManager.evict(remoteUrl)).toBe(true)
            expect(ImageCacheManager.getMemoryCached("$remoteUrl@8x8")).toBeNull()

            // Strong memory cache LRU eviction loop
            ImageCacheManager.maxMemoryEntries = 2
            ImageCacheManager.maxStrongMemoryEntries = 2
            ImageCacheManager.maxStrongMemoryBytes = 1024
            ImageCacheManager.putInCache("mem://k1", ImageBuffer(4, 4, PixelFormat.RGBA_8888))
            ImageCacheManager.putInCache("mem://k2", ImageBuffer(4, 4, PixelFormat.RGBA_8888))
            ImageCacheManager.putInCache("mem://k3", ImageBuffer(4, 4, PixelFormat.RGBA_8888))
            expect(ImageCacheManager.getMemoryCached("mem://k1")).toBeNull()
            expect(ImageCacheManager.getMemoryCached("mem://k3") != null).toBe(true)

            // ImageLoader.loadAsync + launchLoad with usesBrowserManagedImageLoading=true (success & error & unhandled)
            val browserCodec = W4BrowserManagedNativeCodec(usesBrowserManagedImageLoading = true, handleAsync = true)
            ImageLoader.activeNativeCodec = browserCodec
            val resOk = ImageLoader.loadAsync(ImageSource.fromUrl("https://w4.test/ok"))
            expect(resOk.width).toBe(8)
            var gotBrowserErr = false
            try {
                ImageLoader.loadAsync(ImageSource.fromUrl("https://w4.test/fail"))
            } catch (_: IllegalStateException) {
                gotBrowserErr = true
            }
            expect(gotBrowserErr).toBe(true)

            val browserUnhandled = W4BrowserManagedNativeCodec(usesBrowserManagedImageLoading = true, handleAsync = false)
            ImageLoader.activeNativeCodec = browserUnhandled
            val fallbackBuf = ImageLoader.loadAsync(ImageSource.fromUrl("https://w4.test/unhandled"), ImageDecodeOptions(targetWidth = 10, targetHeight = 12))
            expect(fallbackBuf.width).toBe(10)
            expect(fallbackBuf.height).toBe(12)

            // launchLoad callback path with native decodeAsync
            ImageLoader.activeNativeCodec = browserCodec
            val cbDef = CompletableDeferred<ImageBuffer>()
            ImageLoader.launchLoad(
                source = ImageSource.fromUrl("https://w4.test/cb"),
                options = ImageDecodeOptions(targetWidth = 6, targetHeight = 6),
                onLoaded = { cbDef.complete(it) }
            )
            val cbBuf = withTimeout(2000) { cbDef.await() }
            expect(cbBuf.width).toBe(6)

            // decodeBytesInternal XML header SVG path
            ImageLoader.activeNativeCodec = null
            val xmlSvg = "<?xml version=\"1.0\"?><svg xmlns='http://www.w3.org/2000/svg' viewBox='0 0 16 16'><circle cx='8' cy='8' r='5' fill='#00ff00'/></svg>".encodeToByteArray()
            val decodedXmlSvg = ImageLoader.loadFromBytes(xmlSvg, ImageDecodeOptions(targetWidth = 14, targetHeight = 14))
            expect(decodedXmlSvg.width).toBe(14)

            // resolveResourceBytes via relative drawable filename
            val relResBuf = ImageLoader.load(ImageSource.fromUrl("assets/drawable/w4_cached_icon.png"), ImageDecodeOptions(targetWidth = 12, targetHeight = 12))
            expect(relResBuf.width).toBe(12)
        } finally {
            com.nexustools.genericui.net.GenericUiHttpClient.resetUpstream()
            ImageLoader.activeNativeCodec = prevCodec
            ImageCacheManager.localResourceReaderHook = prevLocalHook
            ImageCacheManager.maxMemoryEntries = prevMaxMem
            ImageCacheManager.maxStrongMemoryEntries = prevMaxStrong
            ImageCacheManager.maxStrongMemoryBytes = prevMaxStrongBytes
            ImageLoader.evictFromCache("https://cdn.example.com/icons/w4_cached_icon.png")
            ImageLoader.evictFromCache("https://cdn.example.com/async_pic.png")
            ImageLoader.evictFromCache("assets/drawable/w4_cached_icon.png")
            ImageCacheManager.clearCache()
        }
    }
}
