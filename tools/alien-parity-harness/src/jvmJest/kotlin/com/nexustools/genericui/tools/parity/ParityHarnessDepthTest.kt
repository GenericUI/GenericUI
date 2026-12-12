package com.nexustools.genericui.tools.parity

import com.nexustools.knode.jest.dsl.JestSuite
import com.nexustools.knode.jest.dsl.JestSuiteNode
import com.nexustools.knode.jest.dsl.jestSuite
import com.sun.net.httpserver.HttpServer
import java.net.InetSocketAddress

@JestSuite
val parityHarnessDepthSuite: JestSuiteNode = jestSuite("ParityHarnessDepthTest") {

    it("AlienHeadlessRenderer exercises captureHtml, shadow DOM, JS errors, disabled JS, zero-viewport error fallback, and captureUrl") {
        val renderer = AlienHeadlessRenderer()

        val shadowAndErrorHtml = """
            <!DOCTYPE html>
            <html>
            <head>
              <style>
                body { margin: 0; background: #0f172a; }
                #card { width: 200px; height: 60px; background: #38bdf8; }
                #hidden { width: 0px; height: 0px; }
              </style>
            </head>
            <body>
              <div id="card" class="alpha beta">Hello Alien</div>
              <div id="hidden"></div>
              <div id="host" style="width:200px;height:40px;"></div>
              <script>
                var sr = document.getElementById('host').attachShadow({ mode: 'open' });
                var span = document.createElement('span');
                span.id = 'shadow-span';
                span.className = 'shadow-cls';
                span.textContent = 'Inside Shadow';
                span.style.display = 'block';
                span.style.width = '100px';
                span.style.height = '20px';
                sr.appendChild(span);
                throw new Error('alien-intentional-error');
              </script>
            </body>
            </html>
        """.trimIndent()

        val htmlRes = renderer.captureHtml(
            html = shadowAndErrorHtml,
            baseUrl = "https://parity-html.test/",
            width = 320,
            height = 240,
            enableJavaScript = true
        )
        expect(htmlRes.ok).toBe(true)
        expect(htmlRes.url).toBe("https://parity-html.test/")
        expect(htmlRes.finalUrl).toBe("https://parity-html.test/")
        expect(htmlRes.width).toBe(320)
        expect(htmlRes.height).toBe(240)
        expect(htmlRes.rgbaBytes.size).toBe(320 * 240 * 4)
        expect(htmlRes.pngBytes.isNotEmpty()).toBe(true)
        expect(htmlRes.errorMessage).toBeNull()
        expect(htmlRes.jsErrors.any { it.contains("alien-intentional-error") }).toBe(true)

        val cardBox = htmlRes.layoutBoxes.firstOrNull { it.id == "card" }
        expect(cardBox).toBeNotNull()
        expect(cardBox!!.tagName).toBe("div")
        expect(cardBox.classes).toBe("alpha beta")
        expect(cardBox.textSnippet).toBe("Hello Alien")
        expect(cardBox.width > 0.0).toBe(true)
        expect(htmlRes.layoutBoxes.any { it.id == "shadow-span" }).toBe(true)

        // With enableJavaScript = false, thrown script error is not executed
        val noJsRes = renderer.captureHtml(
            html = "<html><body><div id='nojs' style='width:80px;height:30px;'>Static</div><script>throw new Error('ignored');</script></body></html>",
            width = 200,
            height = 120,
            enableJavaScript = false
        )
        expect(noJsRes.ok).toBe(true)
        expect(noJsRes.jsErrors.isEmpty()).toBe(true)
        expect(noJsRes.layoutBoxes.any { it.id == "nojs" }).toBe(true)

        // Zero / negative viewport triggers clean error result without throwing
        val zeroHtmlErr = renderer.captureHtml("<html><body>hi</body></html>", width = 0, height = 0)
        expect(zeroHtmlErr.ok).toBe(false)
        expect(zeroHtmlErr.errorMessage != null).toBe(true)
        expect(zeroHtmlErr.rgbaBytes.isEmpty()).toBe(true)

        val zeroUrlErr = renderer.captureUrl("https://parity-err.test/", width = 0, height = 0)
        expect(zeroUrlErr.ok).toBe(false)
        expect(zeroUrlErr.errorMessage != null).toBe(true)

        // Unreachable URL loads Alien fallback error card cleanly
        val unreachableRes = renderer.captureUrl("http://127.0.0.1:1/unreachable", width = 320, height = 240)
        expect(unreachableRes.ok).toBe(true)
        expect(unreachableRes.layoutBoxes.isNotEmpty()).toBe(true)
    }

    it("HeadlessChromeCdpRunner covers escaped layout JSON, zero settleMs, navigation errors, and data models") {
        val box = HeadlessChromeCdpRunner.LayoutBox("div", "id1", "c1 c2", "txt", 1.0, 2.0, 30.0, 40.0)
        expect(box.tagName).toBe("div")
        expect(box.height).toBe(40.0)

        val chromeResultModel = HeadlessChromeCdpRunner.ChromeCaptureResult(
            ok = false,
            url = "https://u.test/",
            finalUrl = "https://u.test/",
            width = 100,
            height = 80,
            pngBytes = ByteArray(0),
            rgbaBytes = ByteArray(0),
            layoutBoxes = listOf(box),
            domSnapshotCaptured = false,
            errorMessage = "synthetic"
        )
        expect(chromeResultModel.errorMessage).toBe("synthetic")

        val runner = HeadlessChromeCdpRunner(timeoutSeconds = 12L)
        if (runner.findBrowserExecutable() != null) {
            val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
            server.createContext("/escaped") { ex ->
                val html = """
                    <!DOCTYPE html>
                    <html>
                    <head><style>.box{width:140px;height:50px;background:#22c55e;}</style></head>
                    <body>
                      <div id="esc" class="box primary">Line1&#10;"Quoted"&#9;\slash</div>
                      <div style="width:0px;height:0px;"></div>
                      <script>var a = 1;</script>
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
                val okRes = runner.captureUrl(
                    url = "http://127.0.0.1:$port/escaped?q=a&b=1",
                    width = 320,
                    height = 240,
                    settleMs = 0L
                )
                expect(okRes.ok).toBe(true)
                expect(okRes.rgbaBytes.size).toBe(320 * 240 * 4)
                expect(okRes.domSnapshotCaptured).toBe(true)
                val escBox = okRes.layoutBoxes.firstOrNull { it.id == "esc" }
                expect(escBox).toBeNotNull()
                expect(escBox!!.textSnippet.contains("\"Quoted\"")).toBe(true)

                // Closed-port URL exercises navigation error path
                val navErrRes = runner.captureUrl(
                    url = "http://127.0.0.1:1/closed",
                    width = 320,
                    height = 240,
                    settleMs = 0L
                )
                expect(navErrRes.ok).toBe(false)
                expect(navErrRes.errorMessage.orEmpty().contains("Navigation error")).toBe(true)
            } finally {
                server.stop(0)
            }
        }
    }
}
