package com.nexustools.genericui.curses.impl

import com.nexustools.genericui.component.form.Slider
import com.nexustools.genericui.curses.core.CursesBaseNativeImpl
import com.nexustools.genericui.curses.core.CursesWidgetHandle
import com.nexustools.genericui.curses.terminal.CursesInputEvent
import com.nexustools.genericui.curses.terminal.CursesScreenBuffer
import com.nexustools.genericui.geometry.Size
import com.nexustools.genericui.nativeimpl.form.RangeSliderNativeImpl
import kotlin.math.roundToInt

/**
 * Pure-text Curses [RangeSliderNativeImpl] rendering `[━━●───] 50` with arrow/Home/End/PgUp/PgDn
 * and mouse track click adjustments.
 */
internal class CursesRangeSliderNativeImpl(
    val component: Slider = Slider(),
    onTriggerRelayout: () -> Unit = {}
) : CursesBaseNativeImpl<CursesWidgetHandle>(
    nativeWidget = CursesWidgetHandle("slider", "form-range"),
    componentClassPrefix = "form-range",
    onTriggerRelayout = onTriggerRelayout
), RangeSliderNativeImpl<CursesWidgetHandle> {

    private var minState: Double = component.min
    private var maxState: Double = component.max
    private var stepState: Double = component.step
    private var valueState: Double = component.value
    private var onValueChangedListener: ((Double) -> Unit)? = null

    init {
        nativeWidget.isFocusable = true
        nativeWidget.onMeasurePreferredSize = { availCols, _ ->
            Size(20.coerceAtMost(availCols.coerceAtLeast(6)), 1)
        }
        nativeWidget.onPaint = { buffer, x, y, w, _, focused ->
            paintSlider(buffer, x, y, w, focused)
        }
        nativeWidget.onKeyEvent = { ev ->
            if (!nativeWidget.isEnabled) {
                false
            } else {
                val effectiveStep = if (stepState > 0.0) stepState else ((maxState - minState) / 20.0).coerceAtLeast(0.01)
                val next = when (ev.key) {
                    "ArrowRight", "Right", "ArrowUp", "Up" -> valueState + effectiveStep
                    "ArrowLeft", "Left", "ArrowDown", "Down" -> valueState - effectiveStep
                    "PageUp" -> valueState + effectiveStep * 5.0
                    "PageDown" -> valueState - effectiveStep * 5.0
                    "Home" -> minState
                    "End" -> maxState
                    else -> null
                }
                if (next != null) {
                    updateFromUser(next)
                    true
                } else {
                    false
                }
            }
        }
        nativeWidget.onMouseEvent = { ev, localX, _ ->
            if (nativeWidget.isEnabled && ev.action == CursesInputEvent.MouseAction.PRESS) {
                val suffixLen = " ${valueState.roundToInt()}".length
                val trackW = (nativeWidget.cellW - 2 - suffixLen).coerceAtLeast(1)
                val relX = (localX - 1).coerceIn(0, trackW - 1)
                val ratio = if (trackW <= 1) 0.0 else relX.toDouble() / (trackW - 1).toDouble()
                updateFromUser(minState + ratio * (maxState - minState))
                true
            } else {
                false
            }
        }
    }

    private fun updateFromUser(raw: Double) {
        val clamped = raw.coerceIn(minState, maxState)
        val stepped = if (stepState > 0.0) {
            val steps = ((clamped - minState) / stepState).roundToInt()
            (minState + steps * stepState).coerceIn(minState, maxState)
        } else {
            clamped
        }
        if (stepped != valueState) {
            valueState = stepped
            onValueChangedListener?.invoke(stepped)
            nativeWidget.invalidate()
        }
    }

    private fun paintSlider(buffer: CursesScreenBuffer, x: Int, y: Int, w: Int, focused: Boolean) {
        if (w < 4) return
        val fg = resolveWidgetForeground(nativeWidget, CURSES_ACCENT_FG)
        val bg = resolveWidgetBackground(nativeWidget, -1)
        val valueSuffix = " ${valueState.roundToInt()}"
        val trackW = (w - 2 - valueSuffix.length).coerceAtLeast(2)
        val range = (maxState - minState).takeIf { it > 0.0 } ?: 1.0
        val ratio = ((valueState - minState) / range).coerceIn(0.0, 1.0)
        val knobIdx = (ratio * (trackW - 1)).roundToInt().coerceIn(0, trackW - 1)

        val rendered = buildString {
            append('[')
            for (i in 0 until trackW) {
                when {
                    i == knobIdx -> append('\u25CF')
                    i < knobIdx -> append('\u2501')
                    else -> append('\u2500')
                }
            }
            append(']')
            append(valueSuffix)
        }
        buffer.drawText(x, y, truncateTextToWidth(rendered, w), w, fg = fg, bg = bg, bold = focused)
    }

    override fun setRange(min: Double, max: Double, step: Double) {
        minState = min
        maxState = max.coerceAtLeast(min)
        stepState = step
        valueState = valueState.coerceIn(minState, maxState)
        nativeWidget.invalidate()
    }

    override fun setValue(value: Double) {
        valueState = value.coerceIn(minState, maxState)
        nativeWidget.invalidate()
    }

    override fun getValue(): Double = valueState

    override fun setOnValueChanged(listener: ((Double) -> Unit)?) {
        onValueChangedListener = listener
    }
}
