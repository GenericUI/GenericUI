package com.nexustools.genericui.image

import com.nexustools.genericui.enums.ui.ThemeMode
import com.nexustools.genericui.image.cache.ImageCacheManager
import com.nexustools.genericui.image.codec.LibJpegCodec
import com.nexustools.genericui.image.codec.LibPngCodec
import com.nexustools.genericui.image.codec.LibWebpCodec
import com.nexustools.genericui.nativeimpl.image.ImageCodecNativeImpl
import com.nexustools.genericui.res.DataUrlCodec
import com.nexustools.genericui.res.DrawableResource
import com.nexustools.genericui.res.Resources
import com.nexustools.genericui.resources.DefaultResourceResolverNativeImpl
import com.nexustools.genericui.resources.DrawableResourceID
import com.nexustools.genericui.resources.RawResourceID
import com.nexustools.genericui.resources.ResourceID
import com.nexustools.genericui.resources.ResourceResolver
import com.nexustools.genericui.resources.ResourceType
import com.nexustools.genericui.resources.StyleResourceID
import com.nexustools.genericui.style.color.ImageTintMode
import com.nexustools.genericui.style.color.RgbaColor
import com.nexustools.genericui.util.CacheDirectory
import com.nexustools.genericui.util.ConfigDirectory
import com.nexustools.genericui.util.Database
import com.nexustools.genericui.util.UserDirectory
import com.nexustools.genericui.util.db.DatabaseColumnSpec
import com.nexustools.genericui.util.db.DatabaseColumnType
import com.nexustools.genericui.util.db.DatabaseFilter
import com.nexustools.genericui.util.db.DatabaseRecord
import com.nexustools.genericui.util.db.DatabaseTableSchema
import com.nexustools.genericui.util.db.DatabaseValue
import com.nexustools.knode.buffer.KNodeBuffer
import com.nexustools.knode.buffer.KNodeBufferEncoding
import com.nexustools.knode.jest.dsl.JestSuite
import com.nexustools.knode.jest.dsl.JestSuiteNode
import com.nexustools.knode.jest.dsl.jestSuite
import com.nexustools.knode.modules.stream.KNodeStream

private class W10FakeCodec(
    private val decoded: ImageBuffer? = null,
    private val encoded: ByteArray? = null,
    override val usesBrowserManagedImageLoading: Boolean = false
) : ImageCodecNativeImpl {
    override val codecBackendName: String = "W10FakeCodec"
    override var isDisposed: Boolean = false
    override fun dispose() { isDisposed = true }
    override fun probeMetadata(source: ImageSource): ImageMetadata? = null
    override fun decode(source: ImageSource, options: ImageDecodeOptions): ImageBuffer? = decoded
    override fun decodeAnimated(source: ImageSource, options: ImageDecodeOptions): AnimatedImage? = null
    override fun encode(buffer: ImageBuffer, options: ImageEncodeOptions): ByteArray? = encoded
}

private fun w10PutInt32LE(dst: ByteArray, off: Int, v: Int) {
    dst[off] = (v and 0xFF).toByte()
    dst[off + 1] = ((v ushr 8) and 0xFF).toByte()
    dst[off + 2] = ((v ushr 16) and 0xFF).toByte()
    dst[off + 3] = ((v ushr 24) and 0xFF).toByte()
}

private fun w10PutUInt24LE(dst: ByteArray, off: Int, v: Int) {
    dst[off] = (v and 0xFF).toByte()
    dst[off + 1] = ((v ushr 8) and 0xFF).toByte()
    dst[off + 2] = ((v ushr 16) and 0xFF).toByte()
}

@JestSuite
val wave10ImageCodecsAndUtilsCoverageSuite: JestSuiteNode = jestSuite("Wave10ImageCodecsAndUtilsCoverageTest") {

    test("DatabaseFilter and Database cover all typed filter helpers, logical ops, and stream I/O") {
        val rec = DatabaseRecord("row_1")
            .withString("name", "Alpha Brush")
            .withLong("count", 42L)
            .withDouble("score", 3.5)
            .withBoolean("active", true)

        val f1 = DatabaseFilter.eq("count", 42L) and DatabaseFilter.eq("score", 3.5)
        expect(f1.isLogicalGroup).toBe(true)
        expect(f1.matches(rec)).toBe(true)

        val f2 = DatabaseFilter.neq("count", 99L)
            .and(DatabaseFilter.neq("count", 99))
            .and(DatabaseFilter.neq("score", 1.5))
            .and(DatabaseFilter.neq("active", false))
            .and(DatabaseFilter.lt("count", 100L))
            .and(DatabaseFilter.lt("score", 5.0))
            .and(DatabaseFilter.lt("name", "Zeta"))
            .and(DatabaseFilter.lte("count", 42L))
            .and(DatabaseFilter.lte("count", 42))
            .and(DatabaseFilter.lte("score", 3.5))
            .and(DatabaseFilter.lte("name", "Alpha Brush"))
            .and(DatabaseFilter.gt("count", 10L))
            .and(DatabaseFilter.gt("count", 10))
            .and(DatabaseFilter.gt("score", 1.0))
            .and(DatabaseFilter.gt("name", "AAA"))
            .and(DatabaseFilter.gte("count", 42L))
            .and(DatabaseFilter.gte("count", 42))
            .and(DatabaseFilter.gte("score", 3.5))
            .and(DatabaseFilter.gte("name", "Alpha Brush"))
            .and(DatabaseFilter.contains("name", "Brush"))
            .and(DatabaseFilter.inLongs("count", listOf(41L, 42L)))
            .and(DatabaseFilter.between("score", 3.0, 4.0))
            .and(DatabaseFilter.isNotNull("name"))
            .and(DatabaseFilter.eq("key", "row_1"))
        expect(f2.matches(rec)).toBe(true)

        val orFilter = DatabaseFilter.isNull("name") or DatabaseFilter.eq("name", "Alpha Brush")
        expect(orFilter.matches(rec)).toBe(true)
        expect(DatabaseFilter.isNull("missing_col").matches(rec)).toBe(true)
        val bufVal = DatabaseFilter.columnValue(KNodeBuffer.from("abc"))
        expect(bufVal.asBuffer()?.toString(KNodeBufferEncoding.UTF8)).toEqual("abc")

        val db = Database(databaseName = "w10_db.sqlite")
        db.defineTable(
            DatabaseTableSchema(
                tableName = "docs",
                columns = listOf(
                    DatabaseColumnSpec("name", DatabaseColumnType.STRING),
                    DatabaseColumnSpec("count", DatabaseColumnType.INT64),
                    DatabaseColumnSpec("score", DatabaseColumnType.FLOAT64),
                    DatabaseColumnSpec("active", DatabaseColumnType.BOOLEAN)
                )
            )
        )
        expect(db.putRecord("docs", rec)).toBe(true)
        expect(db.query("docs", f2).size).toBe(1)
        expect(db.count("docs", f2)).toBe(1L)

        expect(db.write("k1", KNodeBuffer.from("v1"))).toBe(true)
        expect(db.write("docs", "k2", KNodeBuffer.from("v2"))).toBe(true)
        expect(db.read("k1")?.toString(KNodeBufferEncoding.UTF8)).toEqual("v1")
        expect(db.readBytes("k1")?.decodeToString()).toEqual("v1")
        expect(db.readBytes("docs", "k2")?.decodeToString()).toEqual("v2")
        expect(db.readText("k1")).toEqual("v1")
        expect(db.readText("docs", "k2")).toEqual("v2")

        val srcReadable = KNodeStream.readableFromBytes("piped-db".encodeToByteArray())
        expect(db.write("docs", "k3", srcReadable)).toBe(true)
        val rDefault = db.openReadable("k1")
        expect(rDefault).toBeNotNull()
        expect(rDefault!!.readAll().await().toString(KNodeBufferEncoding.UTF8)).toEqual("v1")
        val wDefault = db.openWritable("k4")
        wDefault.write("w4")
        wDefault.end().await()
        expect(db.readText("k4")).toEqual("w4")
        expect(db.totalByteSize() >= 2L).toBe(true)
        expect(db.clearTable() >= 1).toBe(true)
        db.dispose()
    }

    test("UserDirectory, CacheDirectory, ResourceID, DataUrlCodec, and MonocolorImageRecolorProcessor") {
        val dir = ConfigDirectory(appName = "W10Dir", subdirectory = "sub")
        expect(dir.isDisposed).toBe(false)
        val db = dir.openDatabase("cache_db")
        expect(db.databaseName).toContain("cache_db")
        db.dispose()

        expect(dir.write("a\\b.txt", "bytes".encodeToByteArray())).toBe(true)
        val rStream = dir.openReadable("${dir.directoryPath}\\a\\b.txt")
        expect(rStream).toBeNotNull()
        expect(rStream!!.readAll().await().toString(KNodeBufferEncoding.UTF8)).toEqual("bytes")
        val pipeSrc = KNodeStream.readableFromBytes("piped-dir".encodeToByteArray())
        expect(dir.write("piped.txt", pipeSrc)).toBe(true)
        expect(dir.readText("piped.txt")).toEqual("piped-dir")

        val encodedEmoji = UserDirectory.encodePreferenceKeyToFileName("CON.txt:\uD83D\uDE00")
        val decodedEmoji = UserDirectory.decodePreferenceKeyFromFileName(encodedEmoji)
        expect(decodedEmoji).toEqual("CON.txt:\uD83D\uDE00")
        expect(UserDirectory.decodePreferenceKeyFromFileName("hello%61\uD83D\uDE00%zz")).toEqual("helloa\uD83D\uDE00%zz")
        dir.clear()
        dir.dispose()

        val cache = CacheDirectory(appName = "W10Cache")
        expect(cache.openCachedReadable("https://ex.test/missing.png")).toBeNull()
        val cw = cache.openCachedWritable("https://ex.test/clip.jpg")
        cw.write("cached-jpg")
        cw.end().await()
        val cr = cache.openCachedReadable("https://ex.test/clip.jpg")
        expect(cr).toBeNotNull()
        expect(cr!!.readAll().await().toString(KNodeBufferEncoding.UTF8)).toEqual("cached-jpg")

        for (extUrl in listOf(
            "https://ex.test/a.webp", "https://ex.test/a.gif", "https://ex.test/a.bmp",
            "https://ex.test/a.ico", "https://ex.test/a.tiff", "https://ex.test/a.svg", "https://ex.test/a.ppm"
        )) {
            cache.putCachedBytes(extUrl, byteArrayOf(1, 2, 3))
            expect(cache.hasCachedEntry(extUrl)).toBe(true)
        }
        cache.putCachedBytes("https://ex.test/by_magic_svg", "<svg></svg>".encodeToByteArray())
        cache.putCachedBytes("https://ex.test/by_magic_bmp", byteArrayOf('B'.code.toByte(), 'M'.code.toByte(), 0, 0))
        cache.putCachedBytes("https://ex.test/by_magic_gif", "GIF89a".encodeToByteArray())
        cache.clear()
        cache.dispose()

        // ResourceID helpers
        val extResId = ResourceID(0x62050007, ResourceType.DRAWABLE, "w10_ext_icon", "")
        expect(extResId.nativeResourceKey).toEqual("drawable_w10_ext_icon")
        expect(extResId.canonicalRelativePath).toEqual("gui/ext/drawable/w10_ext_icon")
        expect(extResId.win32ResourceId > 2000).toBe(true)
        expect(extResId.toString()).toEqual("ResourceID(id=0x62050007, path=gui/ext/drawable/w10_ext_icon)")
        expect(ResourceID(0x7E010001, ResourceType.STRING, "s").win32ResourceId >= 2000).toBe(true)
        expect(ResourceID(0x7F010001, ResourceType.STRING, "s").win32ResourceId >= 3600).toBe(true)
        expect(ResourceID.lookupSymbolForGroup("app")).toEqual("genericui_res_lookup_app")
        expect(ResourceID.lookupSymbolForGroup("genericui-ext-media")).toEqual("genericui_res_lookup_genericui_ext_media")
        expect(ResourceID.stripScopePrefix("gui/ext/cat/name")).toEqual("name")
        expect(ResourceID.stripScopePrefix("gui/ext/grp/mod/cat/name")).toEqual("cat/name")
        expect(ResourceID.stripScopePrefix("app/drawable/logo.png")).toEqual("drawable/logo.png")
        expect(ResourceID.sanitizeFlatIdentifier("123_abc")).toEqual("r_123_abc")

        val strId = ResourceID(0x7F010099, ResourceType.STRING, "w10_str", "strings/w10_str")
        val colId = ResourceID(0x7F020099, ResourceType.COLOR, "w10_col", "colors/w10_col")
        val dimId = ResourceID(0x7F030099, ResourceType.DIMEN, "w10_dim", "dimens/w10_dim")
        val intId = ResourceID(0x7F080099, ResourceType.INTEGER, "w10_int", "integers/w10_int")
        val boolId = ResourceID(0x7F090099, ResourceType.BOOL, "w10_bool", "bools/w10_bool")
        val rawId = RawResourceID(0x7F070098, "w10_raw2", "raw/w10_raw2.txt")
        val styleId = StyleResourceID(0x7F040098, "w10_st2", "styles/w10_st2.css")
        val drawId = DrawableResourceID(0x7F050098, "w10_drw2", "gui/drawable/w10_drw2.svg")
        Resources.activeTable.registerString(strId, "Hello %s")
        Resources.activeTable.registerColor(colId, RgbaColor.RED)
        Resources.activeTable.registerDimen(dimId, 24f)
        Resources.activeTable.registerInteger(intId, 7)
        Resources.activeTable.registerBool(boolId, true)
        Resources.activeTable.registerDrawable(DrawableResource(drawId, format = "svg"))
        val prevResResolver = ResourceResolver.customResolver
        try {
            ResourceResolver.customResolver = object : DefaultResourceResolverNativeImpl() {
                override fun resolveBytes(resId: ResourceID): ByteArray? = when (resId.id) {
                    rawId.id -> "raw-payload".encodeToByteArray()
                    drawId.id -> "<svg viewBox=\"0 0 8 8\"/>".encodeToByteArray()
                    else -> null
                }
            }
            expect(strId.getString("W10")).toEqual("Hello W10")
            expect(colId.getColor()).toEqual(RgbaColor.RED)
            expect(dimId.getDimenPx()).toBe(24f)
            expect(intId.getInteger()).toBe(7)
            expect(boolId.getBool()).toBe(true)
            expect(rawId.getUrl().isNotEmpty()).toBe(true)
            expect(rawId.getBytes()?.decodeToString()).toEqual("raw-payload")
            expect(rawId.getBuffer()?.toString(KNodeBufferEncoding.UTF8)).toEqual("raw-payload")
            expect(rawId.openReadable()).toBeNotNull()
            expect(rawId.openStream()).toBeNotNull()
            expect(drawId.getDrawable()).toBeNotNull()
            expect(styleId.getStyleSheet()).toBeNull()
            expect(drawId.getImageBuffer()).toBeNotNull()
        } finally {
            ResourceResolver.customResolver = prevResResolver
        }

        // DataUrlCodec
        val txtData = DataUrlCodec.encodeUtf8Text("hello world", "")
        expect(DataUrlCodec.decodeUtf8Text(txtData)).toEqual("hello world")
        for (pair in listOf(
            "a.png" to "image/png", "a.jpg" to "image/jpeg", "a.gif" to "image/gif",
            "a.webp" to "image/webp", "a.ico" to "image/x-icon", "a.bmp" to "image/bmp",
            "a.avif" to "image/avif", "a.woff" to "font/woff", "a.ttf" to "font/ttf",
            "a.otf" to "font/otf", "a.eot" to "application/vnd.ms-fontobject",
            "a.xml" to "application/xml", "a.txt" to "text/plain", "a.html" to "text/html",
            "a.js" to "text/javascript", "a.mp3" to "audio/mpeg", "a.wav" to "audio/wav",
            "a.mp4" to "video/mp4", "styles/theme" to "text/css"
        )) {
            expect(DataUrlCodec.guessMimeType(pair.first)).toEqual(pair.second)
        }
        expect(DataUrlCodec.guessMimeType("unknown", "string")).toEqual("text/plain")
        expect(DataUrlCodec.guessMimeType("unknown", "json")).toEqual("application/json")
        expect(DataUrlCodec.guessMimeType("unknown", "raw")).toEqual("application/octet-stream")

        // MonocolorImageRecolorProcessor
        expect(MonocolorImageRecolorProcessor.resolveTargetColor(ImageTintMode.NONE, RgbaColor.RED, false)).toBeNull()
        expect(MonocolorImageRecolorProcessor.resolveTargetColor(ImageTintMode.SRC_IN, null, false)).toBeNotNull()
        expect(MonocolorImageRecolorProcessor.resolveTargetColor(ImageTintMode.MULTIPLY, null, false)).toEqual(RgbaColor.WHITE)

        val monoBuf = ImageBuffer(2, 1, PixelFormat.RGBA_8888).apply {
            setPixel(0, 0, RgbaColor(200, 100, 50, 255))
            setPixel(1, 0, RgbaColor(200, 100, 50, 255))
        }
        val mult = MonocolorImageRecolorProcessor.processImageBuffer(
            monoBuf, ImageTintMode.MULTIPLY, RgbaColor(128, 255, 128, 0.5f), ThemeMode.DARK
        )
        expect(mult.getPixel(0, 0).a < 255).toBe(true)

        val multiColorBuf = ImageBuffer(2, 1, PixelFormat.RGBA_8888).apply {
            setPixel(0, 0, RgbaColor.RED)
            setPixel(1, 0, RgbaColor.BLUE)
        }
        val unchanged = MonocolorImageRecolorProcessor.recolorRgbaBytes(
            multiColorBuf.bytes, 2, 1, ImageTintMode.MONOCOLOR_AUTO_THEME, null, false
        )
        expect(unchanged.toList()).toEqual(multiColorBuf.bytes.toList())
        val semiSrcIn = MonocolorImageRecolorProcessor.recolorRgbaBytes(
            monoBuf.bytes, 2, 1, ImageTintMode.SRC_IN, RgbaColor(10, 20, 30, 0.5f), true
        )
        expect((semiSrcIn[3].toInt() and 0xFF) < 255).toBe(true)
    }

    test("ImageLoader async cache paths, encoders, SVG XML decoding, and LibJpeg/LibWebp edge cases") {
        val prevCodec = ImageLoader.activeNativeCodec
        val prevDecHook = ImageLoader.platformDecoderHook
        val prevEncHook = ImageLoader.platformEncoderHook
        try {
            val buf = ImageBuffer(3, 2, PixelFormat.RGBA_8888).apply {
                setPixel(0, 0, RgbaColor(240, 60, 30, 255))
                setPixel(1, 1, RgbaColor(20, 180, 220, 255))
            }
            val ppmBytes = ImageLoader.encode(buf, ImageEncodeOptions(format = ImageFormat.PPM))
            val bmpBytes = ImageLoader.encode(buf, ImageEncodeOptions(format = ImageFormat.BMP))
            expect(ImageLoader.loadFromBytes(ppmBytes).width).toBe(3)
            expect(ImageLoader.loadFromBytes(bmpBytes).width).toBe(3)
            expect(ImageLoader.loadFromBytes("""<?xml version="1.0"?><svg viewBox="0 0 8 8"><rect x="0" y="0" width="8" height="8" fill="#ff0000"/></svg>""".encodeToByteArray()).width).toBe(48)
            expect(ImageLoader.loadFromBytes(byteArrayOf(0x89.toByte(), 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A)).width).toBe(1)

            // loadFromFile / loadFromUrl fallback
            expect(ImageLoader.loadFromFile("nonexistent_w10_file.png").width).toBe(64)
            expect(ImageLoader.loadFromUrl("nonexistent_w10_url.png").width).toBe(64)

            // loadAsync cache hit paths
            val cachedUrl = "https://w10.example.test/cached_icon.png"
            ImageCacheManager.putInCache(cachedUrl, LibPngCodec.encode(buf), buf)
            val sizedHit = ImageLoader.loadAsync(ImageSource.fromUrl(cachedUrl), ImageDecodeOptions())
            expect(sizedHit.width).toBe(3)
            val sizedHit2 = ImageLoader.loadAsync(ImageSource.fromUrl(cachedUrl), ImageDecodeOptions())
            expect(sizedHit2.width).toBe(3)

            // activeNativeCodec + platformDecoderHook in loadAsync
            ImageLoader.activeNativeCodec = W10FakeCodec(decoded = buf, encoded = byteArrayOf(9, 9))
            expect(ImageLoader.loadAsync(ImageSource.fromFile("w10_codec_hit.png")).width).toBe(3)
            ImageLoader.activeNativeCodec = null
            ImageLoader.platformDecoderHook = { _, _ -> buf }
            expect(ImageLoader.loadAsync(ImageSource.fromFile("w10_hook_hit.png")).width).toBe(3)
            ImageLoader.platformDecoderHook = null

            // launchLoad error catch when onLoaded throws
            var caughtErr: Throwable? = null
            ImageLoader.launchLoad(
                ImageSource.fromBuffer(buf),
                onLoaded = { throw IllegalStateException("boom-mem") },
                onError = { caughtErr = it }
            )
            expect(caughtErr?.message).toEqual("boom-mem")

            // Resource resolution by drawable name
            val resByName = DrawableResourceID(0x7F050199, "w10_named_png", "gui/drawable/w10_named_png.png")
            Resources.activeTable.registerDrawable(DrawableResource(resByName, format = "png"))
            val encodedNamedPng = LibPngCodec.encode(buf)
            val prevResolver = ResourceResolver.customResolver
            try {
                ResourceResolver.customResolver = object : DefaultResourceResolverNativeImpl() {
                    override fun resolveBytes(resId: ResourceID): ByteArray? =
                        if (resId.id == resByName.id) encodedNamedPng else null
                }
                expect(ImageLoader.loadAsync(ImageSource.fromUrl("w10_named_png")).width).toBe(3)
            } finally {
                ResourceResolver.customResolver = prevResolver
            }

            // LibWebpCodec animated VP8X + ANMF + VP8L (frame offset inside larger canvas -> blitRgbaFrame)
            val solidVp8lChunk = byteArrayOf(
                0x56, 0x50, 0x38, 0x4C, 0x0C, 0x00, 0x00, 0x00,
                0x2F, 0x00, 0x00, 0x00, 0x10, 0xA8.toByte(), 0x48, 0x19,
                0x8A.toByte(), 0x53, 0xE4.toByte(), 0x00
            )
            val vp8xPayloadSize = 10
            val anmfPayloadSize = 16 + solidVp8lChunk.size
            val totalRiffBody = 4 + (8 + vp8xPayloadSize) + (8 + anmfPayloadSize)
            val animWebp = ByteArray(8 + totalRiffBody)
            "RIFF".encodeToByteArray().copyInto(animWebp, 0)
            w10PutInt32LE(animWebp, 4, totalRiffBody)
            "WEBP".encodeToByteArray().copyInto(animWebp, 8)
            var p = 12
            "VP8X".encodeToByteArray().copyInto(animWebp, p)
            w10PutInt32LE(animWebp, p + 4, vp8xPayloadSize)
            animWebp[p + 8] = 0x02 // animation flag
            w10PutUInt24LE(animWebp, p + 12, 3) // width = 4
            w10PutUInt24LE(animWebp, p + 15, 3) // height = 4
            p += 8 + vp8xPayloadSize
            "ANMF".encodeToByteArray().copyInto(animWebp, p)
            w10PutInt32LE(animWebp, p + 4, anmfPayloadSize)
            w10PutUInt24LE(animWebp, p + 8, 1) // frameX = 2
            w10PutUInt24LE(animWebp, p + 11, 1) // frameY = 2
            w10PutUInt24LE(animWebp, p + 14, 0) // frameW = 1
            w10PutUInt24LE(animWebp, p + 17, 0) // frameH = 1
            solidVp8lChunk.copyInto(animWebp, p + 24)

            val animMeta = LibWebpCodec.probeWebpMetadata(animWebp)
            expect(animMeta.width).toBe(4)
            expect(animMeta.height).toBe(4)
            expect(animMeta.isAnimated).toBe(true)
            val decodedAnim = LibWebpCodec.decode(animWebp)
            expect(decodedAnim.width).toBe(4)
            expect(decodedAnim.height).toBe(4)

            // ImageLoader probeMetadata for WebP
            val probed = ImageLoader.probeMetadata(ImageSource.fromBytes(animWebp))
            expect(probed.format).toEqual(ImageFormat.WEBP)

            // LibJpegCodec baseline with DRI=1, RST0 (FF D0), ZRL (0xF0), and 0xFF 0x00 stuffing
            val jpegOut = ArrayList<Byte>()
            fun emitJ(b: Int) { jpegOut.add((b and 0xFF).toByte()) }
            fun emitJ16(v: Int) { emitJ(v ushr 8); emitJ(v) }
            emitJ(0xFF); emitJ(0xD8) // SOI
            emitJ(0xFF); emitJ(0xDB); emitJ16(67); emitJ(0)
            for (i in 0 until 64) emitJ(4) // DQT
            emitJ(0xFF); emitJ(0xDD); emitJ16(4); emitJ16(1) // DRI = 1 MCU
            emitJ(0xFF); emitJ(0xC0); emitJ16(17); emitJ(8); emitJ16(8); emitJ16(16); emitJ(3)
            emitJ(1); emitJ(0x11); emitJ(0); emitJ(2); emitJ(0x11); emitJ(0); emitJ(3); emitJ(0x11); emitJ(0)
            // DC table 0: sym 0, 1, 2 at len 2 (codes 00, 01, 10)
            emitJ(0xFF); emitJ(0xC4); emitJ16(2 + 1 + 16 + 3); emitJ(0x00)
            for (len in 1..16) emitJ(if (len == 2) 3 else 0)
            emitJ(0); emitJ(1); emitJ(2)
            // AC table 0: sym 0x00 (EOB), 0xF0 (ZRL), 0x01 at len 2
            emitJ(0xFF); emitJ(0xC4); emitJ16(2 + 1 + 16 + 3); emitJ(0x10)
            for (len in 1..16) emitJ(if (len == 2) 3 else 0)
            emitJ(0x00); emitJ(0xF0); emitJ(0x01)
            // SOS
            emitJ(0xFF); emitJ(0xDA); emitJ16(12); emitJ(3)
            emitJ(1); emitJ(0x00); emitJ(2); emitJ(0x00); emitJ(3); emitJ(0x00)
            emitJ(0); emitJ(63); emitJ(0)
            // MCU 0: Y(DC=0, ZRL, EOB), Cb(DC=0, EOB), Cr(DC=0, EOB) + pad
            // codes: 00 (dc0), 01 (zrl), 00 (eob), 00, 00, 00, 00 -> 14 zero-ish bits, then FF 00 stuffing test, then FF D0 (RST0)
            emitJ(0x10); emitJ(0x00); emitJ(0xFF); emitJ(0x00)
            emitJ(0xFF); emitJ(0xD0) // RST0
            emitJ(0x00); emitJ(0x00) // MCU 1
            emitJ(0xFF); emitJ(0xD9) // EOI
            val decodedDri = LibJpegCodec.decode(jpegOut.toByteArray())
            expect(decodedDri.width).toBe(16)
            expect(decodedDri.height).toBe(8)
        } finally {
            ImageLoader.activeNativeCodec = prevCodec
            ImageLoader.platformDecoderHook = prevDecHook
            ImageLoader.platformEncoderHook = prevEncHook
        }
    }
}
