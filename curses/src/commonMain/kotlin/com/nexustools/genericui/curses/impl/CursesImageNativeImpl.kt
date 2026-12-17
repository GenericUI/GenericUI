package com.nexustools.genericui.curses.impl

import com.nexustools.genericui.component.content.ImageView
import com.nexustools.genericui.curses.core.CursesBaseNativeImpl
import com.nexustools.genericui.curses.core.CursesSurfaceRenderHooks
import com.nexustools.genericui.curses.core.CursesWidgetHandle
import com.nexustools.genericui.curses.terminal.CursesScreenBuffer
import com.nexustools.genericui.enums.ui.ObjectFit
import com.nexustools.genericui.image.ImageBuffer
import com.nexustools.genericui.image.ImageLoader
import com.nexustools.genericui.image.PixelFormat
import com.nexustools.genericui.nativeimpl.content.ImageNativeImpl
import com.nexustools.genericui.resources.ResourceID
import com.nexustools.genericui.resources.ResourceResolver
import com.nexustools.genericui.style.color.ImageTintMode
import com.nexustools.genericui.style.color.RgbaColor
import com.nexustools.genericui.style.css.CssFilter
import com.nexustools.genericui.system.surface.SystemInteractiveSurfaceSpec

/**
 * Curses [ImageNativeImpl] delegating pixel-surface rendering (`ImageBuffer` or
 * `runtimeAttributes["systemInteractiveSurfaceSpec"]`) strictly to [CursesSurfaceRenderHooks.renderInteractiveSurface],
 * with a pure-text `[Image: ...]` fallback when no pixel buffer is present.
 */
internal class CursesImageNativeImpl(
    val component: ImageView = ImageView(),
    onTriggerRelayout: () -> Unit = {}
) : CursesBaseNativeImpl<CursesWidgetHandle>(
    nativeWidget = CursesWidgetHandle("img"),
    componentClassPrefix = "",
    onTriggerRelayout = onTriggerRelayout
), ImageNativeImpl<CursesWidgetHandle> {

    private var sourceUrlState: String? = component.sourceUrl
    private var sourceResState: ResourceID? = component.resourceId
    private var placeholderUrlState: String? = component.placeholderUrl
    private var placeholderResState: ResourceID? = component.placeholderResourceId
    private var fallbackTextState: String? = component.fallbackText
    private var objectFitState: ObjectFit = component.objectFit
    private var antialiasingState: Boolean = true
    private var loadingState: Boolean = false
    private var tintColorState: RgbaColor? = null
    private var tintModeState: ImageTintMode = ImageTintMode.NONE
    private var cssFilterState: CssFilter? = null
    private var imageBufferState: ImageBuffer? = null
    private var imageSwapCounter: Long = 0L
    private var onLoadListener: (() -> Unit)? = null
    private var onErrorListener: (() -> Unit)? = null

    init {
        nativeWidget.isFocusable = false
        nativeWidget.onPaint = { buffer, x, y, w, h, _ ->
            paintImage(buffer, x, y, w, h)
        }
    }

    private fun paintImage(buffer: CursesScreenBuffer, x: Int, y: Int, w: Int, h: Int) {
        if (w <= 0 || h <= 0) return

        val attachedSpec = nativeWidget.runtimeAttributes["systemInteractiveSurfaceSpec"] as? SystemInteractiveSurfaceSpec
        if (attachedSpec != null) {
            val rendered = CursesSurfaceRenderHooks.renderInteractiveSurface?.invoke(
                buffer, x, y, w, h, attachedSpec, nativeWidget.onPostSurfaceRender
            ) == true
            if (rendered) return
        }

        val imgBuf = imageBufferState
        if (imgBuf != null) {
            val spec = buildSpecForImageBuffer(imgBuf)
            val rendered = CursesSurfaceRenderHooks.renderInteractiveSurface?.invoke(
                buffer, x, y, w, h, spec, nativeWidget.onPostSurfaceRender
            ) == true
            if (rendered) return
        }

        val label = fallbackTextState?.takeIf { it.isNotBlank() }
            ?: sourceUrlState?.substringAfterLast('/')?.takeIf { it.isNotBlank() }
            ?: "Image"
        val bg = resolveWidgetBackground(nativeWidget, CURSES_PANEL_BG)
        val fg = resolveWidgetForeground(nativeWidget, CURSES_MUTED_FG)
        if (w >= 2 && h >= 2) {
            buffer.drawBox(x, y, w, h, title = null, fg = fg, bg = bg, doubleLine = false, focused = false)
        }
        if (w > 2 && h > 2) {
            buffer.drawText(
                x = x + 1,
                y = y + h / 2,
                text = truncateTextToWidth("[$label]", w - 2),
                maxWidth = w - 2,
                fg = fg,
                bg = bg
            )
        } else {
            buffer.drawText(x, y, truncateTextToWidth("[$label]", w), w, fg = fg, bg = bg)
        }
    }

    private fun buildSpecForImageBuffer(img: ImageBuffer): SystemInteractiveSurfaceSpec {
        val rgbaBytes = when (img.pixelFormat) {
            PixelFormat.RGBA_8888 -> img.bytes
            else -> {
                val out = ByteArray(img.width * img.height * 4)
                var o = 0
                for (py in 0 until img.height) {
                    for (px in 0 until img.width) {
                        val c = img.getPixel(px, py)
                        out[o++] = c.r.toByte()
                        out[o++] = c.g.toByte()
                        out[o++] = c.b.toByte()
                        out[o++] = c.a.toByte()
                    }
                }
                out
            }
        }
        return SystemInteractiveSurfaceSpec(
            surfaceWidth = { img.width },
            surfaceHeight = { img.height },
            swapCount = { imageSwapCounter },
            captureRgba = { rgbaBytes },
            contentFitMode = { objectFitState }
        )
    }

    override fun setSourceUrl(url: String?) {
        sourceResState = null
        sourceUrlState = url
        val trimmed = url?.trim()
        if (!trimmed.isNullOrEmpty() && trimmed.startsWith("memory://", ignoreCase = true)) {
            ImageLoader.resolveMemoryBuffer(trimmed)?.let {
                setImageBuffer(it)
                return
            }
        }
        if (!url.isNullOrBlank()) {
            onLoadListener?.invoke()
        }
        nativeWidget.invalidate()
    }

    override fun setSourceResource(resId: ResourceID?) {
        sourceResState = resId
        sourceUrlState = resId?.let { ResourceResolver.getUrl(it).takeIf { u -> u.isNotBlank() } }
        if (resId == null) {
            setImageBuffer(null)
            return
        }
        val bytes = ResourceResolver.getBytes(resId)?.takeIf { it.isNotEmpty() }
        val decoded = bytes?.let { ImageLoader.loadFromBytes(it) }
        if (decoded != null) {
            setImageBuffer(decoded)
        } else {
            onLoadListener?.invoke()
            nativeWidget.invalidate()
        }
    }

    override fun getSourceUrl(): String? = sourceUrlState

    override fun setImageBuffer(buffer: ImageBuffer?) {
        imageBufferState = buffer
        imageSwapCounter++
        loadingState = false
        if (buffer != null) {
            nativeWidget.runtimeAttributes["imageBuffer"] = buffer
            nativeWidget.runtimeAttributes["systemInteractiveSurfaceSpec"] = buildSpecForImageBuffer(buffer)
            onLoadListener?.invoke()
        } else {
            nativeWidget.runtimeAttributes.remove("imageBuffer")
            nativeWidget.runtimeAttributes.remove("systemInteractiveSurfaceSpec")
        }
        nativeWidget.invalidate()
    }

    override fun setPlaceholderUrl(url: String?) {
        placeholderResState = null
        placeholderUrlState = url
    }

    override fun setPlaceholderResource(resId: ResourceID?) {
        placeholderResState = resId
        placeholderUrlState = resId?.let { ResourceResolver.getUrl(it).takeIf { u -> u.isNotBlank() } }
    }

    override fun getPlaceholderUrl(): String? = placeholderUrlState

    override fun setFallbackText(fallback: String?) {
        fallbackTextState = fallback
        nativeWidget.invalidate()
    }

    override fun setObjectFit(fit: ObjectFit) {
        objectFitState = fit
        nativeWidget.invalidate()
    }

    override fun getObjectFit(): ObjectFit = objectFitState

    override fun setAntialiasing(enabled: Boolean) {
        antialiasingState = enabled
    }

    override fun isAntialiasing(): Boolean = antialiasingState

    override fun isLoading(): Boolean = loadingState

    override fun setTintColor(color: RgbaColor?) {
        tintColorState = color
    }

    override fun getTintColor(): RgbaColor? = tintColorState

    override fun setTintMode(mode: ImageTintMode) {
        tintModeState = mode
    }

    override fun getTintMode(): ImageTintMode = tintModeState

    override fun setCssFilter(filter: CssFilter?) {
        cssFilterState = filter
    }

    override fun getCssFilter(): CssFilter? = cssFilterState

    override fun setOnLoad(listener: (() -> Unit)?) {
        onLoadListener = listener
    }

    override fun setOnError(listener: (() -> Unit)?) {
        onErrorListener = listener
    }
}
