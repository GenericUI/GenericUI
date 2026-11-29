package com.nexustools.genericui.tools.parity

import com.sun.net.httpserver.HttpServer
import java.net.InetSocketAddress

/**
 * Self-contained WPT-style HTML/CSS/SVG/Flex/Grid/Shadow/Form parity corpus served over a local
 * loopback HTTP server (`127.0.0.1:0`) so Headless Chrome and Alien WebView fetch identical bytes.
 */
object WptParityCorpus {

    data class Fixture(
        val id: String,
        val path: String,
        val title: String,
        val html: String,
        val minSsim: Double = 0.72,
        val minTolerantMatchPercent: Double = 70.0
    )

    class LocalHttpServer(private val server: HttpServer, val baseUrl: String) : AutoCloseable {
        override fun close() {
            server.stop(0)
        }
    }

    val fixtures: List<Fixture> = listOf(
        Fixture(
            id = "wpt-box-flex",
            path = "/wpt/box-flex.html",
            title = "Flexbox Row Space-Between & Solid Cards",
            html = """
                <!DOCTYPE html>
                <html>
                <head>
                  <meta charset="utf-8" />
                  <style>
                    * { box-sizing: border-box; }
                    html, body { margin: 0; padding: 0; background-color: #f1f5f9; }
                    .bar {
                      display: flex;
                      flex-direction: row;
                      justify-content: space-between;
                      align-items: center;
                      width: 1200px;
                      height: 120px;
                      margin-top: 40px;
                      margin-left: 40px;
                      padding: 20px;
                      background-color: #1e293b;
                    }
                    .card {
                      width: 240px;
                      height: 80px;
                      background-color: #3b82f6;
                    }
                    .card.accent {
                      background-color: #10b981;
                    }
                    .card.warn {
                      background-color: #ef4444;
                    }
                  </style>
                </head>
                <body>
                  <div class="bar">
                    <div id="c1" class="card"></div>
                    <div id="c2" class="card accent"></div>
                    <div id="c3" class="card warn"></div>
                  </div>
                </body>
                </html>
            """.trimIndent(),
            minSsim = 0.85,
            minTolerantMatchPercent = 85.0
        ),
        Fixture(
            id = "wpt-grid-cards",
            path = "/wpt/grid-cards.html",
            title = "CSS Grid 2-Column Layout & Logical Properties",
            html = """
                <!DOCTYPE html>
                <html>
                <head>
                  <meta charset="utf-8" />
                  <style>
                    * { box-sizing: border-box; }
                    html, body { margin: 0; padding: 0; background-color: #ffffff; }
                    .grid {
                      display: grid;
                      grid-template-columns: 300px 300px;
                      gap: 20px;
                      padding-block: 30px;
                      padding-inline: 30px;
                      margin-inline: 40px;
                      margin-top: 40px;
                      width: 680px;
                      background-color: #e2e8f0;
                    }
                    .cell {
                      height: 140px;
                      background-color: #6366f1;
                    }
                    .cell.b { background-color: #ec4899; }
                    .cell.c { background-color: #f59e0b; }
                    .cell.d { background-color: #14b8a6; }
                  </style>
                </head>
                <body>
                  <div class="grid">
                    <div class="cell"></div>
                    <div class="cell b"></div>
                    <div class="cell c"></div>
                    <div class="cell d"></div>
                  </div>
                </body>
                </html>
            """.trimIndent(),
            minSsim = 0.82,
            minTolerantMatchPercent = 82.0
        ),
        Fixture(
            id = "wpt-css-l4-cascade",
            path = "/wpt/css-l4-cascade.html",
            title = "CSS L4 @layer, Nesting, Color L4 & Pseudo Elements",
            html = """
                <!DOCTYPE html>
                <html>
                <head>
                  <meta charset="utf-8" />
                  <style>
                    * { box-sizing: border-box; }
                    html, body { margin: 0; padding: 0; background-color: #0f172a; }
                    @layer base, override;
                    @layer override {
                      .panel { background-color: #1e40af; }
                    }
                    @layer base {
                      .panel { background-color: #dc2626; }
                    }
                    .panel {
                      width: 480px;
                      height: 200px;
                      margin-top: 60px;
                      margin-left: 60px;
                      padding: 24px;
                      display: flex;
                      flex-direction: row;
                      gap: 16px;
                      & .inner {
                        width: 140px;
                        height: 140px;
                        background-color: color-mix(in srgb, #22c55e 50%, #3b82f6 50%);
                      }
                    }
                    @supports (display: flex) {
                      .box-ok { width: 140px; height: 140px; background-color: rgb(234 179 8 / 1); }
                    }
                  </style>
                </head>
                <body>
                  <div class="panel">
                    <div class="inner"></div>
                    <div class="box-ok"></div>
                  </div>
                </body>
                </html>
            """.trimIndent(),
            minSsim = 0.85,
            minTolerantMatchPercent = 85.0
        ),
        Fixture(
            id = "wpt-svg-cascade",
            path = "/wpt/svg-cascade.html",
            title = "Inline SVG CSS Fill Cascade & Cross-SVG Use Symbol",
            html = """
                <!DOCTYPE html>
                <html>
                <head>
                  <meta charset="utf-8" />
                  <style>
                    html, body { margin: 0; padding: 0; background-color: #ffffff; }
                    .stage { margin: 50px; width: 200px; height: 200px; }
                    .sym-rect { fill: #2563eb; }
                  </style>
                </head>
                <body>
                  <svg style="display:none">
                    <defs>
                      <symbol id="badge-sym">
                        <rect class="sym-rect" x="0" y="0" width="160" height="160" />
                      </symbol>
                    </defs>
                  </svg>
                  <div class="stage">
                    <svg width="200" height="200" viewBox="0 0 200 200">
                      <rect x="0" y="0" width="200" height="200" fill="#e2e8f0" />
                      <use href="#badge-sym" x="20" y="20" />
                    </svg>
                  </div>
                </body>
                </html>
            """.trimIndent(),
            minSsim = 0.82,
            minTolerantMatchPercent = 82.0
        ),
        Fixture(
            id = "wpt-shadow-forms",
            path = "/wpt/shadow-forms.html",
            title = "Shadow DOM Composition & Styled Form Controls",
            html = """
                <!DOCTYPE html>
                <html>
                <head>
                  <meta charset="utf-8" />
                  <style>
                    * { box-sizing: border-box; }
                    html, body { margin: 0; padding: 0; background-color: #f8fafc; }
                    .wrap {
                      margin: 40px;
                      width: 500px;
                      padding: 20px;
                      background-color: #ffffff;
                    }
                    .clean-btn {
                      width: 180px;
                      height: 44px;
                      background-color: #0284c7;
                      color: #ffffff;
                      border: 0px solid transparent;
                      display: block;
                    }
                    .clean-input {
                      margin-top: 16px;
                      width: 300px;
                      height: 40px;
                      appearance: none;
                      background-color: #f1f5f9;
                      border: 2px solid #94a3b8;
                      display: block;
                    }
                  </style>
                </head>
                <body>
                  <div class="wrap">
                    <div id="host"><div class="slotted" style="width:180px;height:36px;background-color:#22c55e;"></div></div>
                    <button class="clean-btn"></button>
                    <input class="clean-input" value="" />
                  </div>
                  <script>
                    var sr = document.getElementById('host').attachShadow({ mode: 'open' });
                    sr.innerHTML = '<div style="margin-bottom:16px;"><slot></slot></div>';
                  </script>
                </body>
                </html>
            """.trimIndent(),
            minSsim = 0.78,
            minTolerantMatchPercent = 78.0
        )
    )

    fun startServer(): LocalHttpServer {
        val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        for (fixture in fixtures) {
            val bytes = fixture.html.toByteArray(Charsets.UTF_8)
            server.createContext(fixture.path) { ex ->
                ex.responseHeaders.add("Content-Type", "text/html; charset=utf-8")
                ex.responseHeaders.add("Cache-Control", "no-store")
                ex.sendResponseHeaders(200, bytes.size.toLong())
                ex.responseBody.use { it.write(bytes) }
            }
        }
        server.start()
        val port = server.address.port
        return LocalHttpServer(server, "http://127.0.0.1:$port")
    }
}
