package com.nexustools.genericui.curses.impl

import com.nexustools.genericui.component.feedback.Spinner
import com.nexustools.genericui.curses.core.CursesBaseNativeImpl
import com.nexustools.genericui.curses.core.CursesWidgetHandle
import com.nexustools.genericui.geometry.Size
import com.nexustools.genericui.nativeimpl.feedback.SpinnerNativeImpl

/**
 * Pure-text Curses [SpinnerNativeImpl] rendering Braille/pulse spinner glyphs with optional label.
 */
internal class CursesSpinnerNativeImpl(
    val component: Spinner = Spinner(),
    onTriggerRelayout: () -> Unit = {}
) : CursesBaseNativeImpl<CursesWidgetHandle>(
    nativeWidget = CursesWidgetHandle("genericui:spinner", "spinner-border"),
    componentClassPrefix = "spinner-border",
    onTriggerRelayout = onTriggerRelayout
), SpinnerNativeImpl<CursesWidgetHandle> {

    private var growStyleState: Boolean = component.growStyle
    private var labelState: String? = component.label
    private var frameIndex: Int = 0

    init {
        nativeWidget.isFocusable = false
        nativeWidget.onMeasurePreferredSize = { availCols, _ ->
            val len = 2 + (labelState?.length ?: 0)
            Size(len.coerceIn(1, availCols.coerceAtLeast(1)), 1)
        }
        nativeWidget.onPaint = { buffer, x, y, w, _, _ ->
            if (w > 0) {
                val glyphs = if (growStyleState) GROW_FRAMES else SPIN_FRAMES
                val glyph = glyphs[frameIndex % glyphs.size]
                frameIndex = (frameIndex + 1) % glyphs.size
                val text = if (!labelState.isNullOrBlank()) "$glyph $labelState" else glyph
                buffer.drawText(
                    x = x,
                    y = y,
                    text = truncateTextToWidth(text, w),
                    maxWidth = w,
                    fg = resolveWidgetForeground(nativeWidget, CURSES_ACCENT_FG),
                    bg = resolveWidgetBackground(nativeWidget, -1)
                )
            }
        }
    }

    override fun setGrowStyle(grow: Boolean) {
        growStyleState = grow
        nativeWidget.invalidate()
    }

    override fun setLabel(label: String?) {
        labelState = label
        requestRelayoutIfNeeded()
    }

    private companion object {
        val SPIN_FRAMES = arrayOf("\u280B", "\u2819", "\u2839", "\u2838", "\u283C", "\u2834", "\u2826", "\u2827", "\u2807", "\u280F")
        val GROW_FRAMES = arrayOf("\u25CB", "\u25CE", "\u25CF", "\u25CE")
    }
}
