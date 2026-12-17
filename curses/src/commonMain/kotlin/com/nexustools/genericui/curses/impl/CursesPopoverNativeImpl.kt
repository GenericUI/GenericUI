package com.nexustools.genericui.curses.impl

import com.nexustools.genericui.component.overlay.Popover
import com.nexustools.genericui.core.NativeImpl
import com.nexustools.genericui.curses.core.CursesBaseContainerNativeImpl
import com.nexustools.genericui.curses.core.CursesWidgetHandle
import com.nexustools.genericui.enums.ui.Placement
import com.nexustools.genericui.nativeimpl.overlay.PopoverNativeImpl

/**
 * Pure-text floating anchored [PopoverNativeImpl] rendered in a single-line box with optional title.
 */
internal class CursesPopoverNativeImpl(
    val component: Popover = Popover(),
    onTriggerRelayout: () -> Unit = {}
) : CursesBaseContainerNativeImpl<CursesWidgetHandle>(
    nativeWidget = CursesWidgetHandle("genericui:popover", "popover"),
    componentClassPrefix = "popover",
    onTriggerRelayout = onTriggerRelayout
), PopoverNativeImpl<CursesWidgetHandle> {

    private var titleState: String? = component.title
    private var placementState: Placement = component.placement
    private var showing: Boolean = false

    init {
        nativeWidget.isFocusable = true
        nativeWidget.isVisible = false
        nativeWidget.zIndex = 90
        nativeWidget.onPaint = { buffer, x, y, w, h, focused ->
            if (showing && w >= 4 && h >= 3) {
                buffer.fillRect(x, y, w, h, " ", CURSES_DEFAULT_FG, CURSES_PANEL_BG)
                buffer.drawBox(x, y, w, h, title = titleState, fg = CURSES_ACCENT_FG, bg = CURSES_PANEL_BG, doubleLine = false, focused = focused)
            }
        }
        nativeWidget.onKeyEvent = { ev ->
            if (ev.key == "Escape") {
                hide()
                true
            } else {
                false
            }
        }
    }

    override fun setTitle(title: String?) {
        titleState = title
        nativeWidget.titleText = title.orEmpty()
        nativeWidget.invalidate()
    }

    override fun setPlacement(placement: Placement) {
        placementState = placement
        nativeWidget.invalidate()
    }

    override fun showAnchored(anchor: NativeImpl<*>?, x: Int, y: Int) {
        val anchorHandle = anchor?.nativeWidget as? CursesWidgetHandle
        val ax = anchorHandle?.cellX ?: 0
        val ay = anchorHandle?.cellY ?: 0
        val ah = anchorHandle?.cellH ?: 1
        nativeWidget.cellX = ax + x
        nativeWidget.cellY = when (placementState) {
            Placement.TOP -> (ay - 6).coerceAtLeast(0)
            else -> ay + ah + y
        }
        if (nativeWidget.cellW <= 0) nativeWidget.cellW = 28
        if (nativeWidget.cellH <= 0) nativeWidget.cellH = 6
        showing = true
        nativeWidget.isVisible = true
        nativeWidget.invalidate()
    }

    override fun hide() {
        showing = false
        nativeWidget.isVisible = false
        nativeWidget.invalidate()
    }
}
