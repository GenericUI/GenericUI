package com.nexustools.genericui.tools.parity

import com.nexustools.genericui.ext.webview.desktop.dom.WebDomElement
import com.nexustools.genericui.ext.webview.desktop.dom.WebDomNode
import com.nexustools.genericui.ext.webview.desktop.ipc.WebViewResolvedCapabilities
import com.nexustools.genericui.ext.webview.desktop.njs.WebViewWorkerRuntime
import com.nexustools.genericui.image.ImageBuffer
import com.nexustools.genericui.image.ImageColorSpace
import com.nexustools.genericui.image.ImageEncodeOptions
import com.nexustools.genericui.image.ImageFormat
import com.nexustools.genericui.image.ImageLoader
import com.nexustools.genericui.image.PixelFormat

/**
 * Headless GenericUI Alien WebView renderer capturing full viewport RGBA buffers, encoded PNGs,
 * and normalized DOM layout bounding boxes using [WebViewWorkerRuntime].
 */
class AlienHeadlessRenderer {

    data class AlienCaptureResult(
        val ok: Boolean,
        val url: String,
        val finalUrl: String,
        val width: Int,
        val height: Int,
        val rgbaBytes: ByteArray,
        val pngBytes: ByteArray,
        val layoutBoxes: List<HeadlessChromeCdpRunner.LayoutBox>,
        val jsErrors: List<String>,
        val errorMessage: String? = null
    )

    fun captureUrl(
        url: String,
        width: Int = 1280,
        height: Int = 800,
        enableJavaScript: Boolean = true
    ): AlienCaptureResult {
        val jsErrors = ArrayList<String>()
        val runtime = WebViewWorkerRuntime(
            initialWidth = width,
            initialHeight = height,
            enableJavaScript = enableJavaScript,
            allowFileAccess = false,
            capabilities = WebViewResolvedCapabilities(),
            userAgentOverride = null,
            onConsoleMessage = { _, _, _, _ -> },
            onJavaScriptError = { err -> jsErrors.add(err) },
            onPageFinished = { _, _, _ -> },
            onWebMessageToHost = {},
            onHostBridgeCall = { _, _ -> "{}" }
        )
        return try {
            runtime.loadUrl(url)
            extractResult(runtime, requestedUrl = url, width = width, height = height, jsErrors = jsErrors)
        } catch (t: Throwable) {
            AlienCaptureResult(
                ok = false, url = url, finalUrl = runtime.currentUrl, width = width, height = height,
                rgbaBytes = ByteArray(0), pngBytes = ByteArray(0), layoutBoxes = emptyList(),
                jsErrors = jsErrors, errorMessage = t.message ?: t::class.simpleName
            )
        } finally {
            runtime.dispose()
        }
    }

    fun captureHtml(
        html: String,
        baseUrl: String = "http://127.0.0.1/index.html",
        width: Int = 1280,
        height: Int = 800,
        enableJavaScript: Boolean = true
    ): AlienCaptureResult {
        val jsErrors = ArrayList<String>()
        val runtime = WebViewWorkerRuntime(
            initialWidth = width,
            initialHeight = height,
            enableJavaScript = enableJavaScript,
            allowFileAccess = false,
            capabilities = WebViewResolvedCapabilities(),
            userAgentOverride = null,
            onConsoleMessage = { _, _, _, _ -> },
            onJavaScriptError = { err -> jsErrors.add(err) },
            onPageFinished = { _, _, _ -> },
            onWebMessageToHost = {},
            onHostBridgeCall = { _, _ -> "{}" }
        )
        return try {
            runtime.loadHtml(html, baseUrl)
            extractResult(runtime, requestedUrl = baseUrl, width = width, height = height, jsErrors = jsErrors)
        } catch (t: Throwable) {
            AlienCaptureResult(
                ok = false, url = baseUrl, finalUrl = runtime.currentUrl, width = width, height = height,
                rgbaBytes = ByteArray(0), pngBytes = ByteArray(0), layoutBoxes = emptyList(),
                jsErrors = jsErrors, errorMessage = t.message ?: t::class.simpleName
            )
        } finally {
            runtime.dispose()
        }
    }

    private fun extractResult(
        runtime: WebViewWorkerRuntime,
        requestedUrl: String,
        width: Int,
        height: Int,
        jsErrors: List<String>
    ): AlienCaptureResult {
        runtime.engine.ensureLayoutSynced()
        runtime.engine.renderAndConsumeDirtyTiles(fullFrame = true)
        val buf = runtime.engine.session.offscreenBuffer
        val rgba = if (buf.width == width && buf.height == height) {
            buf.readPixelsRgba(0, 0, width, height)
        } else {
            ByteArray(width * height * 4)
        }
        val imgBuf = ImageBuffer(width, height, PixelFormat.RGBA_8888, ImageColorSpace.SRGB, rgba)
        val pngBytes = ImageLoader.encode(imgBuf, ImageEncodeOptions(format = ImageFormat.PNG))

        val boxes = ArrayList<HeadlessChromeCdpRunner.LayoutBox>()
        fun walk(node: WebDomNode) {
            if (node is WebDomElement) {
                val tag = node.lowerTagName
                if (tag != "html" && tag != "head" && tag != "meta" && tag != "link" && tag != "title" &&
                    tag != "style" && tag != "script" && tag != "template" &&
                    (node.cachedLayoutWidth > 0.0 || node.cachedLayoutHeight > 0.0) && boxes.size < 250
                ) {
                    val ownText = node.childNodes
                        .filterIsInstance<com.nexustools.genericui.ext.webview.desktop.dom.WebDomText>()
                        .joinToString("") { it.data }
                        .trim()
                        .take(48)
                    boxes.add(
                        HeadlessChromeCdpRunner.LayoutBox(
                            tagName = tag,
                            id = node.id,
                            classes = node.classOrder.joinToString(" "),
                            textSnippet = ownText,
                            x = node.cachedLayoutX,
                            y = node.cachedLayoutY,
                            width = node.cachedLayoutWidth,
                            height = node.cachedLayoutHeight
                        )
                    )
                }
                node.shadowRoot?.let { walk(it) }
            }
            for (c in node.childNodes) walk(c)
        }
        runtime.engine.document.body?.let { walk(it) }
        return AlienCaptureResult(
            ok = true,
            url = requestedUrl,
            finalUrl = runtime.currentUrl,
            width = width,
            height = height,
            rgbaBytes = rgba,
            pngBytes = pngBytes,
            layoutBoxes = boxes,
            jsErrors = jsErrors
        )
    }
}
