package com.nexustools.genericui.tools.parity

import com.nexustools.knode.jest.dsl.JestSuite
import com.nexustools.knode.jest.dsl.JestSuiteNode
import com.nexustools.knode.jest.dsl.jestSuite
import com.sun.net.httpserver.HttpServer
import java.io.File
import java.net.InetSocketAddress
import java.net.URI
import java.nio.file.Files

@JestSuite
val wave11ParityHarnessSuite: JestSuiteNode = jestSuite("Wave11ParityHarnessTest") {

    it("covers WptParityCorpus Fixture defaults, title getter, and local HTTP server response") {
        val customFixture = WptParityCorpus.Fixture(
            id = "w11-fixture",
            path = "/w11/fixture.html",
            title = "Wave11 Fixture Title",
            html = "<html><body><h1>W11</h1></body></html>"
        )
        expect(customFixture.id).toEqual("w11-fixture")
        expect(customFixture.path).toEqual("/w11/fixture.html")
        expect(customFixture.title).toEqual("Wave11 Fixture Title")
        expect(customFixture.html).toEqual("<html><body><h1>W11</h1></body></html>")
        expect(customFixture.minSsim).toBe(0.72)
        expect(customFixture.minTolerantMatchPercent).toBe(70.0)

        expect(WptParityCorpus.fixtures.all { it.title.isNotEmpty() }).toBe(true)

        val server = WptParityCorpus.startServer()
        try {
            val first = WptParityCorpus.fixtures.first()
            val bodyText = URI.create("${server.baseUrl}${first.path}").toURL().openStream().bufferedReader().use {
                it.readText()
            }
            expect(bodyText.contains("<!DOCTYPE html>")).toBe(true)
        } finally {
            server.close()
        }
    }

    it("covers AlienHeadlessRenderer default args, bridge/console callbacks, skipped tags, 250-box cap, and null body") {
        val renderer = AlienHeadlessRenderer()

        val manyBoxes = buildString {
            for (i in 0 until 260) {
                append("""<div class="cell" style="width:8px;height:8px;">c</div>""")
            }
        }
        val richHtml = """
            <!DOCTYPE html>
            <html>
            <body>
              <meta name="viewport" content="width=device-width" />
              <link rel="stylesheet" href="about:blank" />
              <title>BodyTitle</title>
              <style>.unused { color: #000000; }</style>
              <template><div id="tpl-inner" style="width:20px;height:20px;"></div></template>
              <div id="zero-width" style="width:0px;height:14px;"></div>
              $manyBoxes
              <script>
                console.log('w11-html-console');
                if (window.genericUi) {
                  window.genericUi.postMessage('w11-html-msg');
                  window.genericUi.callCommunicationFunction('w11Ping', '{}');
                }
              </script>
            </body>
            </html>
        """.trimIndent()

        // Default arguments for captureHtml(html)
        val htmlDefaultRes = renderer.captureHtml(richHtml)
        expect(htmlDefaultRes.ok).toBe(true)
        expect(htmlDefaultRes.width).toBe(1280)
        expect(htmlDefaultRes.height).toBe(800)
        expect(htmlDefaultRes.layoutBoxes.size).toBe(250)
        expect(htmlDefaultRes.layoutBoxes.none { it.tagName == "meta" || it.tagName == "link" || it.tagName == "title" || it.tagName == "template" }).toBe(true)

        // Removing document.body exercises document.body?.let null branch
        val noBodyRes = renderer.captureHtml(
            html = """
                <!DOCTYPE html>
                <html><body><script>
                  if (document.body && document.documentElement) {
                    document.documentElement.removeChild(document.body);
                  }
                </script></body></html>
            """.trimIndent(),
            width = 160,
            height = 120
        )
        expect(noBodyRes.ok).toBe(true)
        expect(noBodyRes.layoutBoxes.isEmpty()).toBe(true)

        // Default arguments + bridge callbacks for captureUrl(url)
        val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        server.createContext("/w11-alien") { ex ->
            val bytes = """
                <!DOCTYPE html>
                <html><body>
                  <div id="u" style="width:60px;height:30px;background:#3b82f6;">URL</div>
                  <script>
                    console.log('w11-url-console');
                    if (window.genericUi) {
                      window.genericUi.postMessage('w11-url-msg');
                      window.genericUi.callCommunicationFunction('w11UrlPing', '{}');
                    }
                  </script>
                </body></html>
            """.trimIndent().toByteArray(Charsets.UTF_8)
            ex.responseHeaders.add("Content-Type", "text/html; charset=utf-8")
            ex.sendResponseHeaders(200, bytes.size.toLong())
            ex.responseBody.use { it.write(bytes) }
        }
        server.start()
        try {
            val port = server.address.port
            val urlDefaultRes = renderer.captureUrl("http://127.0.0.1:$port/w11-alien")
            expect(urlDefaultRes.ok).toBe(true)
            expect(urlDefaultRes.width).toBe(1280)
            expect(urlDefaultRes.height).toBe(800)
            expect(urlDefaultRes.layoutBoxes.any { it.id == "u" }).toBe(true)
        } finally {
            server.stop(0)
        }
    }

    it("covers PixelParityMetricsCalculator default reportRootDir, short buffers, empty PNGs, small <8x8 SSIM, empty chromeBoxes, and zero-area IoU") {
        val tempRoot = Files.createTempDirectory("w11-parity-metrics-").toFile()
        val defaultReportDir = File("build/parity-reports/wave11-default-root")
        try {
            // 1. Small 4x4 viewport with empty pngBytes, short rgbaBytes, empty chrome layoutBoxes -> covers SSIM windows==0, empty PNG branches, getOrNull fallbacks, empty chromeBoxes meanIou=1.0
            val smallChrome = HeadlessChromeCdpRunner.ChromeCaptureResult(
                ok = true,
                url = "https://w11.test/small",
                finalUrl = "https://w11.test/small",
                width = 4,
                height = 4,
                pngBytes = ByteArray(0),
                rgbaBytes = ByteArray(4),
                layoutBoxes = emptyList(),
                domSnapshotCaptured = false
            )
            val smallAlien = AlienHeadlessRenderer.AlienCaptureResult(
                ok = true,
                url = "https://w11.test/small",
                finalUrl = "https://w11.test/small",
                width = 4,
                height = 4,
                rgbaBytes = ByteArray(0),
                pngBytes = ByteArray(0),
                layoutBoxes = listOf(
                    HeadlessChromeCdpRunner.LayoutBox("div", "only-alien", "", "", 0.0, 0.0, 4.0, 4.0)
                ),
                jsErrors = emptyList()
            )
            val smallReport = PixelParityMetricsCalculator.compareAndWriteReport(
                caseId = "wave11-small",
                chrome = smallChrome,
                alien = smallAlien,
                reportRootDir = tempRoot
            )
            expect(smallReport.ssim).toBe(1.0)
            expect(smallReport.domIouMean).toBe(1.0)
            expect(smallReport.unmatchedAlienBoxes).toBe(1)
            expect(File(smallReport.reportDirPath, "chrome.png").isFile).toBe(false)
            expect(File(smallReport.reportDirPath, "alien.png").isFile).toBe(false)

            // 2. Default reportRootDir overload + zero-area IoU + unmatched chrome & alien boxes + escaped JSON strings
            val rgbaC = ByteArray(16 * 16 * 4) { idx -> if (idx % 4 == 3) 255.toByte() else 100.toByte() }
            val rgbaA = rgbaC.copyOf()
            rgbaA[0] = 200.toByte() // mismatch on pixel 0

            val cBoxes = listOf(
                HeadlessChromeCdpRunner.LayoutBox("div", "zero", "", "", 0.0, 0.0, 0.0, 0.0),
                HeadlessChromeCdpRunner.LayoutBox("span", "", "c1 c2", "s", 1.0, 1.0, 8.0, 8.0),
                HeadlessChromeCdpRunner.LayoutBox("p", "", "", "p", 2.0, 2.0, 6.0, 6.0),
                HeadlessChromeCdpRunner.LayoutBox("section", "missing", "", "m", 0.0, 0.0, 5.0, 5.0)
            )
            val aBoxes = listOf(
                HeadlessChromeCdpRunner.LayoutBox("div", "zero", "", "", 0.0, 0.0, 0.0, 0.0),
                HeadlessChromeCdpRunner.LayoutBox("span", "", "c1 c2", "s", 2.0, 2.0, 8.0, 8.0),
                HeadlessChromeCdpRunner.LayoutBox("p", "", "", "p", 2.0, 2.0, 6.0, 6.0),
                HeadlessChromeCdpRunner.LayoutBox("article", "extra", "", "e", 0.0, 0.0, 5.0, 5.0)
            )
            val richChrome = HeadlessChromeCdpRunner.ChromeCaptureResult(
                ok = true,
                url = "https://w11.test/rich",
                finalUrl = "https://w11.test/\"a\"\\b\nc",
                width = 16,
                height = 16,
                pngBytes = ByteArray(0),
                rgbaBytes = rgbaC,
                layoutBoxes = cBoxes,
                domSnapshotCaptured = false
            )
            val richAlien = AlienHeadlessRenderer.AlienCaptureResult(
                ok = true,
                url = "https://w11.test/rich",
                finalUrl = "https://w11.test/rich",
                width = 16,
                height = 16,
                rgbaBytes = rgbaA,
                pngBytes = ByteArray(0),
                layoutBoxes = aBoxes,
                jsErrors = listOf("err1")
            )
            val defaultReport = PixelParityMetricsCalculator.compareAndWriteReport(
                caseId = "wave11-default-root",
                chrome = richChrome,
                alien = richAlien
            )
            expect(defaultReport.caseId).toEqual("wave11-default-root")
            expect(defaultReport.unmatchedChromeBoxes).toBe(1)
            expect(defaultReport.unmatchedAlienBoxes).toBe(1)
            val diffJson = File(defaultReport.reportDirPath, "diff-report.json").readText()
            expect(diffJson.contains("\"alien\": null")).toBe(true)
            expect(diffJson.contains("span.c1")).toBe(true)
        } finally {
            tempRoot.deleteRecursively()
            defaultReportDir.deleteRecursively()
        }
    }

    it("covers HeadlessChromeCdpRunner default constructor, ChromeCaptureResult.url, default captureUrl args, and JSON escape handling") {
        val defaultRunner = HeadlessChromeCdpRunner()
        val sampleResult = HeadlessChromeCdpRunner.ChromeCaptureResult(
            ok = false,
            url = "https://w11.example/test",
            finalUrl = "https://w11.example/test",
            width = 1280,
            height = 800,
            pngBytes = ByteArray(0),
            rgbaBytes = ByteArray(0),
            layoutBoxes = emptyList(),
            domSnapshotCaptured = false,
            errorMessage = "sample"
        )
        expect(sampleResult.url).toEqual("https://w11.example/test")

        if (defaultRunner.findBrowserExecutable() != null) {
            val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
            server.createContext("/w11-escapes") { ex ->
                val html = """
                    <!DOCTYPE html>
                    <html>
                    <head><style>#ctrl{width:140px;height:40px;background:#10b981;}</style></head>
                    <body>
                      <div id="ctrl" class="a b">init</div>
                      <script>
                        document.getElementById('ctrl').textContent = "a\bb\fc\rd\te\\f\"g/h\u0001i";
                      </script>
                    </body>
                    </html>
                """.trimIndent().toByteArray(Charsets.UTF_8)
                ex.responseHeaders.add("Content-Type", "text/html; charset=utf-8")
                ex.sendResponseHeaders(200, html.size.toLong())
                ex.responseBody.use { it.write(html) }
            }
            server.start()
            try {
                val port = server.address.port
                val targetUrl = "http://127.0.0.1:$port/w11-escapes"
                val defaultCap = defaultRunner.captureUrl(targetUrl)
                expect(defaultCap.ok).toBe(true)
                expect(defaultCap.url).toEqual(targetUrl)
                expect(defaultCap.width).toBe(1280)
                expect(defaultCap.height).toBe(800)
                expect(defaultCap.layoutBoxes.any { it.id == "ctrl" }).toBe(true)

                // Exercise escapeJson branches (\, ", \r, \t) in Page.navigate URL
                val escapedUrl = "http://127.0.0.1:$port/w11-escapes?q=\"v\"&p=\\s\t\r"
                val escCap = defaultRunner.captureUrl(
                    url = escapedUrl,
                    width = 160,
                    height = 120,
                    settleMs = 0L
                )
                expect(escCap.url).toEqual(escapedUrl)
            } finally {
                server.stop(0)
            }
        }
    }
}
