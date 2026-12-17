package com.nexustools.genericui.curses.impl

import com.nexustools.genericui.component.action.styled.StyledButton
import com.nexustools.genericui.curses.core.CursesBaseNativeImpl
import com.nexustools.genericui.curses.core.CursesWidgetHandle
import com.nexustools.genericui.curses.terminal.CursesInputEvent
import com.nexustools.genericui.curses.terminal.CursesScreenBuffer
import com.nexustools.genericui.geometry.Size
import com.nexustools.genericui.nativeimpl.action.StyledButtonNativeImpl
import com.nexustools.genericui.resources.ResourceID
import com.nexustools.genericui.style.css.StyledVisualSpec

/**
 * Pure-text Curses [StyledButtonNativeImpl] resolving `:hover`, `:focus`, `:active`, and `:disabled`
 * [StyledVisualSpec] colors onto terminal cells.
 */
internal class CursesStyledButtonNativeImpl(
    val component: StyledButton = StyledButton(),
    onTriggerRelayout: () -> Unit = {}
) : CursesBaseNativeImpl<CursesWidgetHandle>(
    nativeWidget = CursesWidgetHandle("button", "styled-btn"),
    componentClassPrefix = "styled-btn",
    onTriggerRelayout = onTriggerRelayout
), StyledButtonNativeImpl<CursesWidgetHandle> {

    constructor(classPrefix: String, onTriggerRelayout: () -> Unit = {}) : this(
        StyledButton(styledClassPrefix = classPrefix),
        onTriggerRelayout
    )

    private var textState: String = component.text
    private var iconState: String? = component.icon
    private var iconResState: ResourceID? = component.iconRes
    private var baseVisuals: StyledVisualSpec = StyledVisualSpec()
    private var hoverVisuals: StyledVisualSpec? = null
    private var focusVisuals: StyledVisualSpec? = null
    private var activeVisuals: StyledVisualSpec? = null
    private var disabledVisuals: StyledVisualSpec? = null

    init {
        nativeWidget.isFocusable = true
        nativeWidget.textContent = textState
        nativeWidget.onMeasurePreferredSize = { availCols, _ ->
            val lbl = textState.ifBlank { iconState ?: "Button" }
            Size((lbl.length + 4).coerceIn(1, availCols.coerceAtLeast(1)), 1)
        }
        nativeWidget.onPaint = { buffer, x, y, w, h, focused ->
            paintStyledButton(buffer, x, y, w, h, focused)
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

    private fun paintStyledButton(buffer: CursesScreenBuffer, x: Int, y: Int, w: Int, h: Int, focused: Boolean) {
        if (w <= 0 || h <= 0) return
        val visuals = resolveCurrentVisuals()
        val fg = visuals.textColor?.toCursesColor() ?: resolveWidgetForeground(nativeWidget, CURSES_DEFAULT_FG)
        val bg = visuals.backgroundColor?.toCursesColor()
            ?: if (focused) CURSES_SELECTED_BG else CURSES_PANEL_BG
        val label = textState.ifBlank { iconResState?.name ?: iconState?.substringAfterLast('/') ?: "Button" }

        if (h >= 3 && w >= 4) {
            paintStyledVisualsBox(buffer, x, y, w, h, visuals, focused = focused)
            val txt = truncateTextToWidth(label, w - 2)
            val pad = ((w - 2 - txt.length) / 2).coerceAtLeast(0)
            buffer.drawText(x + 1 + pad, y + h / 2, txt, w - 2 - pad, fg = fg, bg = bg, bold = focused)
        } else {
            buffer.fillRect(x, y, w, h, " ", fg, bg)
            val rendered = truncateTextToWidth("[ $label ]", w)
            val pad = ((w - rendered.length) / 2).coerceAtLeast(0)
            buffer.drawText(x + pad, y, rendered, w - pad, fg = fg, bg = bg, bold = focused)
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
        nativeWidget.invalidate()
    }

    override fun setIconResource(resId: ResourceID?) {
        iconResState = resId
        iconState = resId?.name
        nativeWidget.invalidate()
    }

    override fun getIcon(): String? = iconState

    override fun setBaseVisuals(visuals: StyledVisualSpec) {
        baseVisuals = visuals
        nativeWidget.invalidate()
    }

    override fun getBaseVisuals(): StyledVisualSpec = baseVisuals

    override fun setHoverVisuals(visuals: StyledVisualSpec?) {
        hoverVisuals = visuals
        nativeWidget.invalidate()
    }

    override fun getHoverVisuals(): StyledVisualSpec? = hoverVisuals

    override fun setFocusVisuals(visuals: StyledVisualSpec?) {
        focusVisuals = visuals
        nativeWidget.invalidate()
    }

    override fun getFocusVisuals(): StyledVisualSpec? = focusVisuals

    override fun setActiveVisuals(visuals: StyledVisualSpec?) {
        activeVisuals = visuals
        nativeWidget.invalidate()
    }

    override fun getActiveVisuals(): StyledVisualSpec? = activeVisuals

    override fun setDisabledVisuals(visuals: StyledVisualSpec?) {
        disabledVisuals = visuals
        nativeWidget.invalidate()
    }

    override fun getDisabledVisuals(): StyledVisualSpec? = disabledVisuals
}
