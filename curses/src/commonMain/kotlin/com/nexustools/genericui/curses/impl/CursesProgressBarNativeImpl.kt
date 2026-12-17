package com.nexustools.genericui.curses.impl

import com.nexustools.genericui.component.feedback.ProgressBar
import com.nexustools.genericui.curses.core.CursesBaseNativeImpl
import com.nexustools.genericui.curses.core.CursesWidgetHandle
import com.nexustools.genericui.curses.terminal.CursesScreenBuffer
import com.nexustools.genericui.geometry.Size
import com.nexustools.genericui.nativeimpl.feedback.ProgressBarNativeImpl
import kotlin.math.roundToInt

/**
 * Pure-text Curses [ProgressBarNativeImpl] rendering `[█████░░░░░] 52%` (or indeterminate bar).
 */
internal class CursesProgressBarNativeImpl(
    val component: ProgressBar = ProgressBar(),
    onTriggerRelayout: () -> Unit = {}
) : CursesBaseNativeImpl<CursesWidgetHandle>(
    nativeWidget = CursesWidgetHandle("genericui:progressbar", "progress"),
    componentClassPrefix = "progress",
    onTriggerRelayout = onTriggerRelayout
), ProgressBarNativeImpl<CursesWidgetHandle> {

    private var progressState: Float = component.progress
    private var indeterminateState: Boolean = component.isIndeterminate
    private var busyState: Boolean = component.isBusy
    private var labelState: String? = component.label
    private var pulsePhase: Int = 0

    init {
        nativeWidget.isFocusable = false
        nativeWidget.onMeasurePreferredSize = { availCols, _ ->
            Size(20.coerceAtMost(availCols.coerceAtLeast(6)), 1)
        }
        nativeWidget.onPaint = { buffer, x, y, w, _, _ ->
            paintProgress(buffer, x, y, w)
        }
    }

    private fun paintProgress(buffer: CursesScreenBuffer, x: Int, y: Int, w: Int) {
        if (w < 4) return
        val pct = (progressState * 100f).roundToInt().coerceIn(0, 100)
        val suffix = labelState?.takeIf { it.isNotBlank() }?.let { " $it" }
            ?: if (indeterminateState || busyState) " ..." else " $pct%"
        val barW = (w - 2 - suffix.length).coerceAtLeast(2)

        val fg = resolveWidgetForeground(nativeWidget, CURSES_ACCENT_FG)
        val bg = resolveWidgetBackground(nativeWidget, -1)
        val text = buildString {
            append('[')
            if (indeterminateState || busyState) {
                val span = (barW / 3).coerceAtLeast(1)
                val pos = pulsePhase % barW
                for (i in 0 until barW) {
                    val dist = (i - pos + barW) % barW
                    append(if (dist < span) '\u2593' else '\u2591')
                }
                pulsePhase = (pulsePhase + 1) % 1000
            } else {
                val filled = ((progressState.coerceIn(0f, 1f)) * barW).roundToInt().coerceIn(0, barW)
                for (i in 0 until barW) {
                    append(if (i < filled) '\u2588' else '\u2591')
                }
            }
            append(']')
            append(suffix)
        }
        buffer.drawText(x, y, truncateTextToWidth(text, w), w, fg = fg, bg = bg)
    }

    override fun setProgress(progress: Float) {
        progressState = progress.coerceIn(0f, 1f)
        nativeWidget.invalidate()
    }

    override fun getProgress(): Float = progressState

    override fun setIndeterminate(indeterminate: Boolean) {
        indeterminateState = indeterminate
        nativeWidget.invalidate()
    }

    override fun isIndeterminate(): Boolean = indeterminateState

    override fun setBusy(busy: Boolean) {
        busyState = busy
        nativeWidget.invalidate()
    }

    override fun isBusy(): Boolean = busyState

    override fun setLabel(label: String?) {
        labelState = label
        nativeWidget.invalidate()
    }
}
