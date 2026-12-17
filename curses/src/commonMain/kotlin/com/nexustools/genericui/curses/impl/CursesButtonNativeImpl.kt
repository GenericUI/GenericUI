package com.nexustools.genericui.curses.impl

import com.nexustools.genericui.component.action.Button
import com.nexustools.genericui.curses.core.CursesBaseNativeImpl
import com.nexustools.genericui.curses.core.CursesWidgetHandle
import com.nexustools.genericui.curses.terminal.CursesInputEvent
import com.nexustools.genericui.curses.terminal.CursesScreenBuffer
import com.nexustools.genericui.geometry.Size
import com.nexustools.genericui.nativeimpl.action.ButtonNativeImpl
import com.nexustools.genericui.resources.ResourceID
import com.nexustools.genericui.style.color.BootstrapColorPalette

/**
 * Pure-text Curses [ButtonNativeImpl] rendering `[ Label ]` (or bordered box when `h >= 3`)
 * with `Enter`/`Space` and mouse click activation.
 */
internal open class CursesButtonNativeImpl(
    val component: Button = Button(),
    onTriggerRelayout: () -> Unit = {}
) : CursesBaseNativeImpl<CursesWidgetHandle>(
    nativeWidget = CursesWidgetHandle("button", "btn"),
    componentClassPrefix = "btn",
    onTriggerRelayout = onTriggerRelayout
), ButtonNativeImpl<CursesWidgetHandle> {

    constructor(classPrefix: String, onTriggerRelayout: () -> Unit = {}) : this(
        Button(classPrefix = classPrefix),
        onTriggerRelayout
    )

    protected var textState: String = component.text
    protected var iconState: String? = component.icon
    protected var iconResState: ResourceID? = component.iconRes

    init {
        nativeWidget.isFocusable = true
        nativeWidget.textContent = textState
        nativeWidget.onMeasurePreferredSize = { availCols, _ ->
            Size((displayLabel().length + 4).coerceIn(1, availCols.coerceAtLeast(1)), 1)
        }
        nativeWidget.onPaint = { buffer, x, y, w, h, focused ->
            paintButton(buffer, x, y, w, h, focused)
        }
        nativeWidget.onKeyEvent = { ev ->
            if (nativeWidget.isEnabled && (ev.key == "Enter" || ev.key == " ")) {
                nativeWidget.onClick?.invoke()
                true
            } else {
                false
            }
        }
        nativeWidget.onMouseEvent = { ev, _, _ ->
            if (nativeWidget.isEnabled && ev.action == CursesInputEvent.MouseAction.PRESS) {
                nativeWidget.onClick?.invoke()
                true
            } else {
                false
            }
        }
    }

    protected fun displayLabel(): String {
        val t = textState.trim()
        val ic = iconState?.trim().orEmpty()
        val resName = iconResState?.name?.trim().orEmpty()
        return when {
            t.isNotEmpty() -> t
            resName.isNotEmpty() -> resName
            ic.isNotEmpty() -> ic.substringAfterLast('/')
            else -> "Button"
        }
    }

    protected open fun paintButton(buffer: CursesScreenBuffer, x: Int, y: Int, w: Int, h: Int, focused: Boolean) {
        if (w <= 0 || h <= 0) return
        val semanticType = effectiveSemanticBootstrapType()
        val semanticBg = semanticType?.let { BootstrapColorPalette.resolveTintOrNull(it, darkMode = true) }?.toCursesColor()
        val semanticFg = if (semanticBg != null && semanticBg >= 0 && semanticType != null) {
            BootstrapColorPalette.resolveForegroundOn(semanticType, darkMode = true).toCursesColor()
        } else {
            null
        }
        val fg = when {
            !nativeWidget.isEnabled -> CURSES_DISABLED_FG
            focused -> CURSES_FOCUS_FG
            allowsAestheticStyleSkinning() && nativeWidget.fgColorRgb >= 0 -> nativeWidget.fgColorRgb
            semanticFg != null && semanticFg >= 0 -> semanticFg
            else -> CURSES_DEFAULT_FG
        }
        val bg = when {
            !nativeWidget.isEnabled -> CURSES_DEFAULT_BG
            focused || isActivePressedState() -> CURSES_SELECTED_BG
            allowsAestheticStyleSkinning() && nativeWidget.bgColorRgb >= 0 -> nativeWidget.bgColorRgb
            semanticBg != null && semanticBg >= 0 -> semanticBg
            else -> CURSES_PANEL_BG
        }
        val labelText = displayLabel()
        if (h >= 3 && w >= 4) {
            buffer.drawBox(x, y, w, h, title = null, fg = fg, bg = bg, doubleLine = false, focused = focused)
            val innerW = w - 2
            val txt = truncateTextToWidth(labelText, innerW)
            val pad = ((innerW - txt.length) / 2).coerceAtLeast(0)
            buffer.drawText(x + 1 + pad, y + h / 2, txt, innerW - pad, fg = fg, bg = bg, bold = focused)
        } else {
            buffer.fillRect(x, y, w, h, " ", fg, bg)
            val txt = truncateTextToWidth("[ $labelText ]", w)
            val pad = ((w - txt.length) / 2).coerceAtLeast(0)
            buffer.drawText(x + pad, y, txt, w - pad, fg = fg, bg = bg, bold = focused)
        }
    }

    override fun setText(text: String) {
        textState = text
        nativeWidget.textContent = text
        requestRelayoutIfNeeded()
    }

    override fun getText(): String = textState

    override fun setIcon(icon: String?) {
        iconResState = null
        iconState = icon
        if (icon != null) nativeWidget.attributes["icon"] = icon else nativeWidget.attributes.remove("icon")
        nativeWidget.invalidate()
    }

    override fun setIconResource(resId: ResourceID?) {
        iconResState = resId
        iconState = resId?.name
        if (resId != null) {
            nativeWidget.attributes["iconResourceId"] = resId.flatName
            nativeWidget.attributes["icon"] = resId.name
        } else {
            nativeWidget.attributes.remove("iconResourceId")
            nativeWidget.attributes.remove("icon")
        }
        nativeWidget.invalidate()
    }

    override fun getIcon(): String? = iconState
}
