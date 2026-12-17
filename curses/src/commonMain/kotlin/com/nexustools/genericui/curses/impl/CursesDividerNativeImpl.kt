package com.nexustools.genericui.curses.impl

import com.nexustools.genericui.component.layout.Divider
import com.nexustools.genericui.curses.core.CursesBaseNativeImpl
import com.nexustools.genericui.curses.core.CursesWidgetHandle
import com.nexustools.genericui.geometry.Size
import com.nexustools.genericui.nativeimpl.layout.DividerNativeImpl

/**
 * Pure-text Curses [DividerNativeImpl] drawing a horizontal `─` rule (or vertical `│` when `w == 1 && h > 1`).
 */
internal class CursesDividerNativeImpl(
    val component: Divider = Divider(),
    onTriggerRelayout: () -> Unit = {}
) : CursesBaseNativeImpl<CursesWidgetHandle>(
    nativeWidget = CursesWidgetHandle("hr", "hr"),
    componentClassPrefix = "hr",
    onTriggerRelayout = onTriggerRelayout
), DividerNativeImpl<CursesWidgetHandle> {

    init {
        nativeWidget.isFocusable = false
        nativeWidget.onMeasurePreferredSize = { availCols, _ -> Size(availCols.coerceAtLeast(1), 1) }
        nativeWidget.onPaint = { buffer, x, y, w, h, _ ->
            if (w > 0 && h > 0) {
                val fg = resolveWidgetForeground(nativeWidget, CURSES_MUTED_FG)
                val bg = resolveWidgetBackground(nativeWidget, CURSES_DEFAULT_BG)
                if (w == 1 && h > 1) {
                    for (row in 0 until h) {
                        buffer.setCell(x, y + row, "\u2502", fg = fg, bg = bg)
                    }
                } else {
                    buffer.drawText(x, y, "\u2500".repeat(w), maxWidth = w, fg = fg, bg = bg)
                }
            }
        }
    }
}
