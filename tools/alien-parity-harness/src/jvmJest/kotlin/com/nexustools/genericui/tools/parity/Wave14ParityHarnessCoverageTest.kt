package com.nexustools.genericui.tools.parity

import com.nexustools.knode.jest.dsl.JestSuite
import com.nexustools.knode.jest.dsl.JestSuiteNode
import com.nexustools.knode.jest.dsl.expect
import com.nexustools.knode.jest.dsl.jestSuite
import com.sun.net.httpserver.HttpServer
import java.awt.image.BufferedImage
import java.io.ByteArrayOutputStream
import java.net.InetSocketAddress
import java.net.URI
import javax.imageio.ImageIO

@JestSuite
val wave14ParityHarnessCoverageSuite: JestSuiteNode = jestSuite("Wave14ParityHarnessCoverageTest") {

    it("covers HeadlessChromeCdpRunner offline JSON/protocol/PNG/discovery helpers and config without launching Chrome", timeoutMs = 15_000L) {
        val runner = HeadlessChromeCdpRunner(timeoutSeconds = 5L)

        // Read-only executable probe (does not launch Chrome)
        val detectedExe = runner.findBrowserExecutable()
        expect(detectedExe == null || detectedExe.isFile).toBe(true)

        // LayoutBox & ChromeCaptureResult defaults
        val box = HeadlessChromeCdpRunner.LayoutBox(
            tagName = "div",
            id = "box1",
            classes = "card",
            textSnippet = "hi",
            x = 1.0,
            y = 2.0,
            width = 30.0,
            height = 40.0
        )
        expect(box.tagName).toEqual("div")
        val cap = HeadlessChromeCdpRunner.ChromeCaptureResult(
            ok = false,
            url = "http://127.0.0.1/a",
            finalUrl = "http://127.0.0.1/a",
            width = 10,
            height = 10,
            pngBytes = ByteArray(0),
            rgbaBytes = ByteArray(0),
            layoutBoxes = listOf(box),
            domSnapshotCaptured = false
        )
        expect(cap.errorMessage).toBeNull()

        val cls = HeadlessChromeCdpRunner::class.java

        // escapeJson
        val escapeJsonM = cls.getDeclaredMethod("escapeJson", String::class.java).apply { isAccessible = true }
        val escaped = escapeJsonM.invoke(runner, "a\\b\"c\nd\re\tf") as String
        expect(escaped).toEqual("""a\\b\"c\nd\re\tf""")

        // extractJsonString (missing, non-string before string, escaped escapes)
        val extractM = cls.getDeclaredMethod("extractJsonString", String::class.java, String::class.java).apply { isAccessible = true }
        expect(extractM.invoke(runner, """{"k": 123, "k": "v\n\t\r\b\/\"\\\u0041\x"}""", "k") as String).toEqual("v\n\t\r\b/\"\\Ax")
        expect(extractM.invoke(runner, """{"other": "x"}""", "k")).toBeNull()

        // parseLayoutBoxesJson (missing boxes, missing bracket, valid + incomplete + unquoted + escapes)
        val parseBoxesM = cls.getDeclaredMethod("parseLayoutBoxesJson", String::class.java).apply { isAccessible = true }
        @Suppress("UNCHECKED_CAST")
        val empty1 = parseBoxesM.invoke(runner, """{"href":"about:blank"}""") as List<HeadlessChromeCdpRunner.LayoutBox>
        expect(empty1.isEmpty()).toBe(true)
        @Suppress("UNCHECKED_CAST")
        val empty2 = parseBoxesM.invoke(runner, """{"boxes":123}""") as List<HeadlessChromeCdpRunner.LayoutBox>
        expect(empty2.isEmpty()).toBe(true)

        val payload = """
            {"href":"http://x","boxes":[
                junk,
                ["div","id1","cls1","a\"b\\c\/d\b\n\r\t\u0042",1.5,2.5,30.0,40.0],
                [unquoted, "b", "c", "d", bad, bad, bad, bad],
                ["short","only2"]
            ]}
        """.trimIndent()
        @Suppress("UNCHECKED_CAST")
        val parsed = parseBoxesM.invoke(runner, payload) as List<HeadlessChromeCdpRunner.LayoutBox>
        expect(parsed.size).toEqual(2)
        expect(parsed[0].id).toEqual("id1")
        expect(parsed[0].x).toBe(1.5)
        expect(parsed[1].tagName).toEqual("unquoted")
        expect(parsed[1].width).toBe(0.0)

        // unclosed bracket edge in findMatchingBracket
        val findBracketM = cls.getDeclaredMethod("findMatchingBracket", String::class.java, Int::class.javaPrimitiveType).apply { isAccessible = true }
        expect(findBracketM.invoke(runner, "[\"a[b]\", 1", 0) as Int).toEqual(10)

        // decodePngToRgba (empty/corrupt PNG fallback + valid 2x2 PNG decode)
        val decodePngM = cls.getDeclaredMethod(
            "decodePngToRgba",
            ByteArray::class.java,
            Int::class.javaPrimitiveType,
            Int::class.javaPrimitiveType
        ).apply { isAccessible = true }
        val corruptRgba = decodePngM.invoke(runner, byteArrayOf(1, 2, 3), 2, 2) as ByteArray
        expect(corruptRgba.size).toEqual(16)
        expect(corruptRgba.all { it == 0.toByte() }).toBe(true)

        val bi = BufferedImage(2, 2, BufferedImage.TYPE_INT_ARGB)
        bi.setRGB(0, 0, 0xFF112233.toInt())
        val pngOut = ByteArrayOutputStream()
        ImageIO.write(bi, "png", pngOut)
        val decodedRgba = decodePngM.invoke(runner, pngOut.toByteArray(), 2, 2) as ByteArray
        expect(decodedRgba[0].toInt() and 0xFF).toEqual(0x11)
        expect(decodedRgba[1].toInt() and 0xFF).toEqual(0x22)
        expect(decodedRgba[2].toInt() and 0xFF).toEqual(0x33)
        expect(decodedRgba[3].toInt() and 0xFF).toEqual(0xFF)

        // discoverPageWebSocketUrl via local HttpServer
        val discoverWsM = cls.getDeclaredMethod("discoverPageWebSocketUrl", Int::class.javaPrimitiveType).apply { isAccessible = true }
        val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        var returnEmptyList = false
        server.createContext("/json/list") { ex ->
            val body = if (returnEmptyList) {
                "[]".toByteArray(Charsets.UTF_8)
            } else {
                """[{"type":"page","webSocketDebuggerUrl":"ws://127.0.0.1:9222/devtools/page/W14"}]""".toByteArray(Charsets.UTF_8)
            }
            ex.responseHeaders.add("Content-Type", "application/json")
            ex.sendResponseHeaders(200, body.size.toLong())
            ex.responseBody.use { it.write(body) }
        }
        server.start()
        try {
            val port = server.address.port
            val wsUrl = discoverWsM.invoke(runner, port) as String?
            expect(wsUrl).toEqual("ws://127.0.0.1:9222/devtools/page/W14")
            returnEmptyList = true
            expect(discoverWsM.invoke(runner, port)).toBeNull()
        } finally {
            server.stop(0)
        }
    }

    it("covers WptParityCorpus server fixtures and AlienHeadlessRenderer error paths", timeoutMs = 15_000L) {
        val server = WptParityCorpus.startServer()
        try {
            for (fixture in WptParityCorpus.fixtures) {
                val html = URI.create("${server.baseUrl}${fixture.path}").toURL().openStream().bufferedReader().use {
                    it.readText()
                }
                expect(html.isNotEmpty()).toBe(true)
            }
        } finally {
            server.close()
        }

        val alien = AlienHeadlessRenderer()
        val zeroUrlRes = alien.captureUrl("https://parity-w14.test/", width = 0, height = 0)
        expect(zeroUrlRes.ok).toBe(false)
        expect(zeroUrlRes.url).toEqual("https://parity-w14.test/")
        val zeroHtmlRes = alien.captureHtml("<html><body></body></html>", width = 0, height = 0)
        expect(zeroHtmlRes.ok).toBe(false)
    }
}
