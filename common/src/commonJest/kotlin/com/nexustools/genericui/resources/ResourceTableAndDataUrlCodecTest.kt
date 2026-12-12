package com.nexustools.genericui.resources

import com.nexustools.genericui.res.DataUrlCodec
import com.nexustools.genericui.res.DrawableResource
import com.nexustools.genericui.style.color.RgbaColor
import com.nexustools.genericui.style.css.CssStyleSheet
import com.nexustools.genericui.style.css.PrecompiledStyleSheet
import com.nexustools.knode.jest.dsl.JestSuite
import com.nexustools.knode.jest.dsl.JestSuiteNode
import com.nexustools.knode.jest.dsl.jestSuite
import kotlin.io.encoding.Base64
import kotlin.io.encoding.ExperimentalEncodingApi

@OptIn(ExperimentalEncodingApi::class)
@JestSuite
val resourceTableAndDataUrlCodecSuite: JestSuiteNode = jestSuite("ResourceTableAndDataUrlCodecTest") {

    it("registersResolvesAndFallsBackAcrossResourceTableEntries") {
        val table = ResourceTable()

        val coreStrId = ResourceID(0x7E010001, ResourceType.STRING, "greeting", "gui/strings/greeting.txt")
        val appStrId = ResourceID(0x7F010001, ResourceType.STRING, "greeting", "app/strings/greeting.txt")
        table.registerString(coreStrId, "Core Hello")
        table.registerString(appStrId, "App Hello")

        // App module byte takes precedence for (STRING, "greeting")
        expect(table.findResourceId(ResourceType.STRING, "greeting")).toEqual(appStrId)
        expect(table.getStringByName("greeting")).toEqual("App Hello")
        expect(table.getString(coreStrId)).toEqual("Core Hello")
        expect(table.getString(0x7E010001)).toEqual("Core Hello")
        expect(table.findResourceId("gui/strings/greeting.txt")).toEqual(coreStrId)
        expect(table.findResourceId("res://app/strings/greeting.txt")).toEqual(appStrId)
        expect(table.findResourceId("   ")).toBeNull()

        // Missing lookups gracefully fall back
        val missingStr = ResourceID(0x7E019999, ResourceType.STRING, "missing_key")
        expect(table.getStringOrNull(missingStr)).toBeNull()
        expect(table.getString(missingStr)).toEqual("missing_key")
        expect(table.getString(0x7E019998)).toEqual("")

        // Colors, dimens, integers, bools, fonts
        val colorId = ResourceID(0x7F020001, ResourceType.COLOR, "brand_accent", "app/color/brand_accent")
        table.registerColor(colorId, "#ff4400")
        expect(table.getColor(colorId)).toEqual(RgbaColor(255, 68, 0, 255))
        expect(table.getColorByName("brand_accent")).toEqual(RgbaColor(255, 68, 0, 255))
        val missingColor = ResourceID(0x7F029999, ResourceType.COLOR, "no_color")
        expect(table.getColor(missingColor)).toEqual(RgbaColor.BLACK)

        val dimenId = ResourceID(0x7F030001, ResourceType.DIMEN, "spacing_md")
        table.registerDimen(dimenId, 16.5f)
        expect(table.getDimen(dimenId)).toEqual(16.5f)
        expect(table.getDimen(ResourceID(0x7F039999, ResourceType.DIMEN, "none"))).toEqual(0f)

        val intId = ResourceID(0x7F040001, ResourceType.INTEGER, "max_cols")
        table.registerInteger(intId, 12)
        expect(table.getInteger(intId)).toEqual(12)
        expect(table.getInteger(ResourceID(0x7F049999, ResourceType.INTEGER, "none"))).toEqual(0)

        val boolId = ResourceID(0x7F050001, ResourceType.BOOL, "enable_fx")
        table.registerBool(boolId, true)
        expect(table.getBool(boolId)).toBe(true)
        expect(table.getBool(ResourceID(0x7F059999, ResourceType.BOOL, "none"))).toBe(false)

        val fontId = ResourceID(0x7F060001, ResourceType.FONT, "inter_regular", "app/font/inter.ttf")
        table.registerFont(fontId, "app/font/inter.ttf")
        expect(table.getFontPath(fontId)).toEqual("app/font/inter.ttf")
        expect(table.getUrl(fontId)).toEqual("app/font/inter.ttf")

        // Drawables store lightweight metadata only; bytes resolve via ResourceResolverNativeImpl
        val svgResId = DrawableResourceID(0x7F070001, "ic_logo", "app/drawable/ic_logo.svg")
        val svgDrawable = DrawableResource(resId = svgResId, format = "svg", viewBoxWidth = 32f, viewBoxHeight = 32f)
        table.registerDrawable(svgDrawable)
        expect(table.getDrawable(svgResId)).toEqual(svgDrawable)
        expect(table.getDrawableByName("ic_logo")).toEqual(svgDrawable)
        expect(table.allDrawables().size).toEqual(1)
        expect(svgDrawable.viewBoxWidth).toEqual(32f)
        expect(svgDrawable.viewBoxHeight).toEqual(32f)

        val rawBytesId = RawResourceID(0x7F080003, "raw_bytes", "app/raw/raw_bytes.bin")
        table.registerResourceId(rawBytesId)
        expect(table.findResourceId(rawBytesId.id)).toEqual(rawBytesId)
        expect(table.getImageBuffer(RawResourceID(0x7F089999, "missing_img"))).toBeNull()

        // Stylesheet registration and normalizeName
        val styleId = ResourceID(0x7F090001, ResourceType.STYLE, "main_css", "app/style/main.css")
        val sheet = object : PrecompiledStyleSheet {
            override val name: String = "main_css"
            override val styleSheet: CssStyleSheet = CssStyleSheet.parse(".a { opacity: 1; }")
            override val rawCss: String = ".a { opacity: 1; }"
            override val cssResourcePath: String = "app/style/main.css"
        }
        table.registerStyleSheet(styleId, sheet)
        expect(table.getStyleSheet(styleId)).toEqual(sheet)
        expect(ResourceTable.normalizeName("res://drawable/My-Icon File.svg")).toEqual("my_icon_file")
        expect(ResourceTable.normalizeName("@style/dark-theme.scss")).toEqual("dark_theme")
    }

    it("encodesDecodesAndValidatesDataUrlsAndMimeTypes") {
        val raw = byteArrayOf(0x00, 0x7F, -1, 0x41)
        val encoded = DataUrlCodec.encodeBytes(raw, "  ")
        expect(encoded.startsWith("data:application/octet-stream;base64,")).toBe(true)
        expect(DataUrlCodec.decodeBytes(encoded)?.toList()).toEqual(raw.toList())
        expect(DataUrlCodec.extractMimeType(encoded)).toEqual("application/octet-stream")

        val textUrl = DataUrlCodec.encodeUtf8Text("Hello GenericUI!", "text/plain;charset=utf-8")
        expect(DataUrlCodec.decodeUtf8Text(textUrl)).toEqual("Hello GenericUI!")
        expect(DataUrlCodec.extractMimeType(textUrl)).toEqual("text/plain")
        expect(DataUrlCodec.isDataUrl("DATA:text/plain,abc")).toBe(true)
        expect(DataUrlCodec.isDataUrl("https://example.com")).toBe(false)

        // Base64 with whitespace and URL-safe base64
        val urlSafePayload = Base64.UrlSafe.encode(byteArrayOf(-1, -2, -3, 62, 63))
        expect(DataUrlCodec.decodeBytes("data:application/octet-stream;base64,\n  $urlSafePayload  ")?.toList())
            .toEqual(listOf<Byte>(-1, -2, -3, 62, 63))

        // Non-base64 percent-encoded UTF-8 (including invalid %ZZ literal fallback)
        expect(DataUrlCodec.decodeUtf8Text("data:text/plain,Hello%20%E2%9C%93%ZZ"))
            .toEqual("Hello \u2713%ZZ")

        // Empty header defaults to text/plain
        expect(DataUrlCodec.extractMimeType("data:,plain")).toEqual("text/plain")
        expect(DataUrlCodec.extractMimeType("data:;base64,SGk=")).toEqual("text/plain")
        expect(DataUrlCodec.decodeUtf8Text("data:;base64,SGk=")).toEqual("Hi")

        // Malformed Data-URLs return null
        expect(DataUrlCodec.decodeBytes("http://example.com")).toBeNull()
        expect(DataUrlCodec.decodeBytes("data:missing-comma")).toBeNull()
        expect(DataUrlCodec.decodeBytes("data:,")!!.isEmpty()).toBe(true)
        expect(DataUrlCodec.decodeBytes("data:text/plain;base64,!!!invalid!!!")).toBeNull()
        expect(DataUrlCodec.extractMimeType("not-data:text/plain,x")).toBeNull()
        expect(DataUrlCodec.extractMimeType("data:no-comma")).toBeNull()

        // guessMimeType across extensions, query/fragment, resourceType, and URI inference
        expect(DataUrlCodec.guessMimeType("styles/app.scss?v=1#top")).toEqual("text/css")
        expect(DataUrlCodec.guessMimeType("icon.svgz")).toEqual("image/svg+xml")
        expect(DataUrlCodec.guessMimeType("font.woff2")).toEqual("font/woff2")
        expect(DataUrlCodec.guessMimeType("manifest.webmanifest")).toEqual("application/json")
        expect(DataUrlCodec.guessMimeType("module.wasm")).toEqual("application/wasm")
        expect(DataUrlCodec.guessMimeType("audio.ogg")).toEqual("audio/ogg")
        expect(DataUrlCodec.guessMimeType("clip.webm")).toEqual("video/webm")
        expect(DataUrlCodec.guessMimeType("doc.pdf")).toEqual("application/pdf")
        expect(DataUrlCodec.guessMimeType("no_extension", resourceType = "drawable")).toEqual("image/png")
        expect(DataUrlCodec.guessMimeType("res://styles/theme")).toEqual("text/css")
        expect(DataUrlCodec.guessMimeType("@font/inter")).toEqual("font/ttf")
        expect(DataUrlCodec.guessMimeType("assets/xml/layout")).toEqual("application/xml")
        expect(DataUrlCodec.guessMimeType("unknown_blob")).toEqual("application/octet-stream")
    }
}
