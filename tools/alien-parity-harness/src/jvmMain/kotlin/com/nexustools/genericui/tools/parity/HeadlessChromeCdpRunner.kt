package com.nexustools.genericui.tools.parity

import java.io.ByteArrayInputStream
import java.io.File
import java.net.URI
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import java.net.http.WebSocket
import java.nio.file.Files
import java.time.Duration
import java.util.Base64
import java.util.concurrent.CompletableFuture
import java.util.concurrent.CompletionStage
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import javax.imageio.ImageIO

/**
 * Launches Headless Chrome (or Edge fallback) with `--headless=new --remote-debugging-port=0`,
 * connects over pure JDK [java.net.http.WebSocket], drives CDP (`Page`, `Emulation`, `DOMSnapshot`,
 * `Runtime`), and captures exact RGBA pixels + normalized layout bounding boxes.
 */
class HeadlessChromeCdpRunner(
    private val timeoutSeconds: Long = 20L
) {
    data class LayoutBox(
        val tagName: String,
        val id: String,
        val classes: String,
        val textSnippet: String,
        val x: Double,
        val y: Double,
        val width: Double,
        val height: Double
    )

    data class ChromeCaptureResult(
        val ok: Boolean,
        val url: String,
        val finalUrl: String,
        val width: Int,
        val height: Int,
        val pngBytes: ByteArray,
        val rgbaBytes: ByteArray,
        val layoutBoxes: List<LayoutBox>,
        val domSnapshotCaptured: Boolean,
        val errorMessage: String? = null
    )

    fun findBrowserExecutable(): File? {
        val os = System.getProperty("os.name").orEmpty().lowercase()
        val candidates = ArrayList<File>()
        System.getenv("CHROME_BIN")?.takeIf { it.isNotBlank() }?.let { candidates.add(File(it)) }
        if (os.contains("win")) {
            val localAppData = System.getenv("LOCALAPPDATA").orEmpty()
            candidates.add(File("""C:\Program Files\Google\Chrome\Application\chrome.exe"""))
            candidates.add(File("""C:\Program Files (x86)\Google\Chrome\Application\chrome.exe"""))
            if (localAppData.isNotEmpty()) {
                candidates.add(File(localAppData, """Google\Chrome\Application\chrome.exe"""))
            }
            candidates.add(File("""C:\Program Files (x86)\Microsoft\Edge\Application\msedge.exe"""))
            candidates.add(File("""C:\Program Files\Microsoft\Edge\Application\msedge.exe"""))
        } else if (os.contains("mac")) {
            candidates.add(File("/Applications/Google Chrome.app/Contents/MacOS/Google Chrome"))
            candidates.add(File("/Applications/Microsoft Edge.app/Contents/MacOS/Microsoft Edge"))
            candidates.add(File("/Applications/Chromium.app/Contents/MacOS/Chromium"))
        } else {
            candidates.add(File("/usr/bin/google-chrome"))
            candidates.add(File("/usr/bin/chromium"))
            candidates.add(File("/usr/bin/chromium-browser"))
            candidates.add(File("/usr/bin/microsoft-edge"))
        }
        return candidates.firstOrNull { it.isFile && it.canExecute() }
    }

    fun captureUrl(
        url: String,
        width: Int = 1280,
        height: Int = 800,
        settleMs: Long = 350L
    ): ChromeCaptureResult {
        val exe = findBrowserExecutable()
            ?: return ChromeCaptureResult(
                ok = false, url = url, finalUrl = url, width = width, height = height,
                pngBytes = ByteArray(0), rgbaBytes = ByteArray(0), layoutBoxes = emptyList(),
                domSnapshotCaptured = false,
                errorMessage = "No Chrome/Edge/Chromium executable found on host"
            )

        val userDataDir = Files.createTempDirectory("alien-parity-chrome-").toFile()
        var process: Process? = null
        var wsClient: CdpSession? = null
        try {
            val cmd = listOf(
                exe.absolutePath,
                "--headless=new",
                "--disable-gpu",
                "--no-first-run",
                "--no-default-browser-check",
                "--disable-background-networking",
                "--disable-extensions",
                "--disable-sync",
                "--hide-scrollbars",
                "--remote-debugging-port=0",
                "--user-data-dir=${userDataDir.absolutePath}",
                "--window-size=$width,$height",
                "about:blank"
            )
            process = ProcessBuilder(cmd)
                .redirectErrorStream(true)
                .start()

            val portFile = File(userDataDir, "DevToolsActivePort")
            val deadlineNs = System.nanoTime() + TimeUnit.SECONDS.toNanos(10)
            var debugPort: Int? = null
            while (System.nanoTime() < deadlineNs && debugPort == null) {
                if (portFile.isFile && portFile.length() > 0L) {
                    val lines = portFile.readLines().filter { it.isNotBlank() }
                    debugPort = lines.firstOrNull()?.trim()?.toIntOrNull()
                    if (debugPort != null) break
                }
                if (!process.isAlive) break
                Thread.sleep(40)
            }
            if (debugPort == null) {
                return ChromeCaptureResult(
                    ok = false, url = url, finalUrl = url, width = width, height = height,
                    pngBytes = ByteArray(0), rgbaBytes = ByteArray(0), layoutBoxes = emptyList(),
                    domSnapshotCaptured = false,
                    errorMessage = "Chrome failed to publish DevToolsActivePort"
                )
            }

            val pageWsUrl = discoverPageWebSocketUrl(debugPort)
                ?: return ChromeCaptureResult(
                    ok = false, url = url, finalUrl = url, width = width, height = height,
                    pngBytes = ByteArray(0), rgbaBytes = ByteArray(0), layoutBoxes = emptyList(),
                    domSnapshotCaptured = false,
                    errorMessage = "Failed to query /json/list page target WebSocket URL"
                )

            wsClient = CdpSession(pageWsUrl, timeoutSeconds)
            wsClient.sendCommand("Page.enable", "{}")
            wsClient.sendCommand("DOM.enable", "{}")
            wsClient.sendCommand("DOMSnapshot.enable", "{}")
            wsClient.sendCommand(
                "Emulation.setDeviceMetricsOverride",
                """{"width":$width,"height":$height,"deviceScaleFactor":1.0,"mobile":false}"""
            )

            val loadFuture = wsClient.expectEvent("Page.loadEventFired")
            val navJson = wsClient.sendCommand("Page.navigate", """{"url":"${escapeJson(url)}"}""")
            val navErr = extractJsonString(navJson, "errorText")
            if (!navErr.isNullOrEmpty()) {
                return ChromeCaptureResult(
                    ok = false, url = url, finalUrl = url, width = width, height = height,
                    pngBytes = ByteArray(0), rgbaBytes = ByteArray(0), layoutBoxes = emptyList(),
                    domSnapshotCaptured = false,
                    errorMessage = "Navigation error: $navErr"
                )
            }

            try {
                loadFuture.get(timeoutSeconds, TimeUnit.SECONDS)
            } catch (e: Exception) {
                if (e is InterruptedException) Thread.currentThread().interrupt()
                System.err.println("[HeadlessChromeCdpRunner] Page.loadEventFired wait interrupted/timed out: ${e.message}")
            }
            if (settleMs > 0) Thread.sleep(settleMs)

            val snapshotJson = try {
                wsClient.sendCommand(
                    "DOMSnapshot.captureSnapshot",
                    """{"computedStyles":["display","color","background-color"],"includeDOMRects":true}"""
                )
            } catch (e: Exception) {
                if (e is InterruptedException) Thread.currentThread().interrupt()
                System.err.println("[HeadlessChromeCdpRunner] DOMSnapshot.captureSnapshot failed: ${e.message}")
                ""
            }
            val domSnapshotOk = snapshotJson.contains("\"documents\"")

            val layoutEvalExpr = """
                (function() {
                  var out = [];
                  var all = document.querySelectorAll('body, body *');
                  for (var i = 0; i < all.length && out.length < 250; i++) {
                    var el = all[i];
                    var tag = el.tagName ? el.tagName.toLowerCase() : '';
                    if (tag === 'script' || tag === 'style' || tag === 'meta' || tag === 'link') continue;
                    var r = el.getBoundingClientRect();
                    if (!r || (r.width <= 0 && r.height <= 0)) continue;
                    var txt = '';
                    for (var c = 0; c < el.childNodes.length; c++) {
                      if (el.childNodes[c].nodeType === 3) txt += el.childNodes[c].nodeValue;
                    }
                    out.push([tag, el.id || '', typeof el.className === 'string' ? el.className : '', txt.trim().slice(0, 48), r.left, r.top, r.width, r.height]);
                  }
                  return JSON.stringify({ href: location.href, boxes: out });
                })()
            """.trimIndent()
            val evalResp = wsClient.sendCommand(
                "Runtime.evaluate",
                """{"expression":"${escapeJson(layoutEvalExpr)}","returnByValue":true}"""
            )
            val evalValStr = extractJsonString(evalResp, "value").orEmpty()
            val finalUrl = extractJsonString(evalValStr, "href") ?: url
            val boxes = parseLayoutBoxesJson(evalValStr)

            val shotJson = wsClient.sendCommand("Page.captureScreenshot", """{"format":"png"}""")
            val b64 = extractJsonString(shotJson, "data").orEmpty()
            if (b64.isEmpty()) {
                return ChromeCaptureResult(
                    ok = false, url = url, finalUrl = finalUrl, width = width, height = height,
                    pngBytes = ByteArray(0), rgbaBytes = ByteArray(0), layoutBoxes = boxes,
                    domSnapshotCaptured = domSnapshotOk,
                    errorMessage = "Page.captureScreenshot returned empty payload"
                )
            }
            val pngBytes = Base64.getDecoder().decode(b64)
            val rgbaBytes = decodePngToRgba(pngBytes, width, height)
            return ChromeCaptureResult(
                ok = true,
                url = url,
                finalUrl = finalUrl,
                width = width,
                height = height,
                pngBytes = pngBytes,
                rgbaBytes = rgbaBytes,
                layoutBoxes = boxes,
                domSnapshotCaptured = domSnapshotOk
            )
        } finally {
            try {
                wsClient?.close()
            } catch (e: Exception) {
                System.err.println("[HeadlessChromeCdpRunner] Cleanup warning (wsClient): ${e.message}")
            }
            try {
                process?.destroyForcibly()
            } catch (e: Exception) {
                System.err.println("[HeadlessChromeCdpRunner] Cleanup warning (process): ${e.message}")
            }
            try {
                userDataDir.deleteRecursively()
            } catch (e: Exception) {
                System.err.println("[HeadlessChromeCdpRunner] Cleanup warning (userDataDir): ${e.message}")
            }
        }
    }

    private fun discoverPageWebSocketUrl(port: Int): String? {
        val http = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(3))
            .build()
        val req = HttpRequest.newBuilder(URI.create("http://127.0.0.1:$port/json/list"))
            .timeout(Duration.ofSeconds(3))
            .GET()
            .build()
        val resp = http.send(req, HttpResponse.BodyHandlers.ofString())
        val body = resp.body()
        val regex = Regex(""""webSocketDebuggerUrl"\s*:\s*"(ws://[^"]+)"""")
        return regex.find(body)?.groupValues?.getOrNull(1)
    }

    private fun decodePngToRgba(pngBytes: ByteArray, expectedW: Int, expectedH: Int): ByteArray {
        val img = ImageIO.read(ByteArrayInputStream(pngBytes))
            ?: return ByteArray(expectedW * expectedH * 4)
        val out = ByteArray(expectedW * expectedH * 4)
        val w = minOf(expectedW, img.width)
        val h = minOf(expectedH, img.height)
        for (y in 0 until h) {
            for (x in 0 until w) {
                val argb = img.getRGB(x, y)
                val off = (y * expectedW + x) * 4
                out[off] = ((argb ushr 16) and 0xFF).toByte()
                out[off + 1] = ((argb ushr 8) and 0xFF).toByte()
                out[off + 2] = (argb and 0xFF).toByte()
                out[off + 3] = ((argb ushr 24) and 0xFF).toByte()
            }
        }
        return out
    }

    private fun parseLayoutBoxesJson(rawJson: String): List<LayoutBox> {
        val boxesIdx = rawJson.indexOf("\"boxes\"")
        if (boxesIdx < 0) return emptyList()
        val arrStart = rawJson.indexOf('[', boxesIdx)
        if (arrStart < 0) return emptyList()
        val out = ArrayList<LayoutBox>()
        var i = arrStart + 1
        while (i < rawJson.length) {
            while (i < rawJson.length && (rawJson[i].isWhitespace() || rawJson[i] == ',')) i++
            if (i >= rawJson.length || rawJson[i] == ']') break
            if (rawJson[i] != '[') { i++; continue }
            val endRow = findMatchingBracket(rawJson, i)
            val rowStr = rawJson.substring(i + 1, endRow)
            val fields = splitJsonArrayItems(rowStr)
            if (fields.size >= 8) {
                out.add(
                    LayoutBox(
                        tagName = unquoteJsonString(fields[0]),
                        id = unquoteJsonString(fields[1]),
                        classes = unquoteJsonString(fields[2]),
                        textSnippet = unquoteJsonString(fields[3]),
                        x = fields[4].trim().toDoubleOrNull() ?: 0.0,
                        y = fields[5].trim().toDoubleOrNull() ?: 0.0,
                        width = fields[6].trim().toDoubleOrNull() ?: 0.0,
                        height = fields[7].trim().toDoubleOrNull() ?: 0.0
                    )
                )
            }
            i = endRow + 1
        }
        return out
    }

    private fun findMatchingBracket(s: String, openIdx: Int): Int {
        var depth = 0
        var inStr = false
        var i = openIdx
        while (i < s.length) {
            val c = s[i]
            if (inStr) {
                if (c == '\\') i++ else if (c == '"') inStr = false
            } else {
                when (c) {
                    '"' -> inStr = true
                    '[' -> depth++
                    ']' -> { depth--; if (depth == 0) return i }
                }
            }
            i++
        }
        return s.length
    }

    private fun splitJsonArrayItems(inner: String): List<String> {
        val out = ArrayList<String>(8)
        var start = 0
        var inStr = false
        var i = 0
        while (i < inner.length) {
            val c = inner[i]
            if (inStr) {
                if (c == '\\') i++ else if (c == '"') inStr = false
            } else {
                if (c == '"') inStr = true
                else if (c == ',') {
                    out.add(inner.substring(start, i))
                    start = i + 1
                }
            }
            i++
        }
        out.add(inner.substring(start))
        return out
    }

    private fun extractJsonString(json: String, fieldName: String): String? {
        val needle = "\"$fieldName\""
        var pos = json.indexOf(needle)
        while (pos >= 0) {
            var c = pos + needle.length
            while (c < json.length && json[c].isWhitespace()) c++
            if (c < json.length && json[c] == ':') {
                c++
                while (c < json.length && json[c].isWhitespace()) c++
                if (c < json.length && json[c] == '"') {
                    return readJsonStringAt(json, c)
                }
            }
            pos = json.indexOf(needle, pos + needle.length)
        }
        return null
    }

    private fun readJsonStringAt(json: String, quoteIdx: Int): String {
        val sb = StringBuilder()
        var i = quoteIdx + 1
        while (i < json.length) {
            val c = json[i]
            if (c == '"') break
            if (c == '\\' && i + 1 < json.length) {
                val n = json[i + 1]
                when (n) {
                    '"' -> sb.append('"')
                    '\\' -> sb.append('\\')
                    '/' -> sb.append('/')
                    'b' -> sb.append('\b')
                    'n' -> sb.append('\n')
                    'r' -> sb.append('\r')
                    't' -> sb.append('\t')
                    'u' -> if (i + 5 < json.length) {
                        val code = json.substring(i + 2, i + 6).toIntOrNull(16) ?: 0
                        sb.append(code.toChar())
                        i += 4
                    }
                    else -> sb.append(n)
                }
                i += 2
            } else {
                sb.append(c)
                i++
            }
        }
        return sb.toString()
    }

    private fun unquoteJsonString(tok: String): String {
        val t = tok.trim()
        return if (t.startsWith("\"")) readJsonStringAt(t, 0) else t
    }

    private fun escapeJson(raw: String): String = buildString(raw.length + 16) {
        for (c in raw) {
            when (c) {
                '\\' -> append("\\\\")
                '"' -> append("\\\"")
                '\n' -> append("\\n")
                '\r' -> append("\\r")
                '\t' -> append("\\t")
                else -> append(c)
            }
        }
    }

    private class CdpSession(
        wsUrl: String,
        private val timeoutSeconds: Long
    ) : AutoCloseable {
        private val nextId = AtomicInteger(1)
        private val pending = ConcurrentHashMap<Int, CompletableFuture<String>>()
        private val eventWaiters = ConcurrentHashMap<String, CompletableFuture<String>>()
        private val textAcc = StringBuilder()
        private val ws: WebSocket

        init {
            val http = HttpClient.newHttpClient()
            ws = http.newWebSocketBuilder()
                .connectTimeout(Duration.ofSeconds(5))
                .buildAsync(URI.create(wsUrl), object : WebSocket.Listener {
                    override fun onText(webSocket: WebSocket, data: CharSequence, last: Boolean): CompletionStage<*>? {
                        synchronized(textAcc) {
                            textAcc.append(data)
                            if (last) {
                                val msg = textAcc.toString()
                                textAcc.setLength(0)
                                dispatchIncoming(msg)
                            }
                        }
                        webSocket.request(1)
                        return null
                    }
                })
                .get(5, TimeUnit.SECONDS)
        }

        private fun dispatchIncoming(msg: String) {
            val idMatch = Regex(""""id"\s*:\s*(\d+)""").find(msg)
            if (idMatch != null) {
                val id = idMatch.groupValues[1].toIntOrNull()
                if (id != null) {
                    pending.remove(id)?.complete(msg)
                }
            }
            val methodMatch = Regex(""""method"\s*:\s*"([^"]+)"""").find(msg)
            if (methodMatch != null) {
                val m = methodMatch.groupValues[1]
                eventWaiters.remove(m)?.complete(msg)
            }
        }

        fun expectEvent(method: String): CompletableFuture<String> {
            val fut = CompletableFuture<String>()
            eventWaiters[method] = fut
            return fut
        }

        fun sendCommand(method: String, paramsJson: String): String {
            val id = nextId.getAndIncrement()
            val fut = CompletableFuture<String>()
            pending[id] = fut
            val payload = """{"id":$id,"method":"$method","params":$paramsJson}"""
            ws.sendText(payload, true).get(timeoutSeconds, TimeUnit.SECONDS)
            return fut.get(timeoutSeconds, TimeUnit.SECONDS)
        }

        override fun close() {
            try {
                ws.sendClose(WebSocket.NORMAL_CLOSURE, "done").get(2, TimeUnit.SECONDS)
            } catch (e: Exception) {
                if (e is InterruptedException) Thread.currentThread().interrupt()
                ws.abort()
            }
        }
    }
}
