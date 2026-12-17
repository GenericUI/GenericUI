package com.nexustools.genericui.curses.impl

import com.nexustools.genericui.component.typography.MarkdownView
import com.nexustools.genericui.curses.core.CursesBaseNativeImpl
import com.nexustools.genericui.curses.core.CursesWidgetHandle
import com.nexustools.genericui.curses.terminal.CursesScreenBuffer
import com.nexustools.genericui.geometry.Size
import com.nexustools.genericui.nativeimpl.typography.MarkdownViewNativeImpl

/**
 * Pure-text Curses [MarkdownViewNativeImpl] rendering headings, bullet lists, blockquotes,
 * and inline text cleanly in terminal cells.
 */
internal class CursesMarkdownViewNativeImpl(
    val component: MarkdownView = MarkdownView(),
    onTriggerRelayout: () -> Unit = {}
) : CursesBaseNativeImpl<CursesWidgetHandle>(
    nativeWidget = CursesWidgetHandle("genericui:markdownview"),
    componentClassPrefix = "",
    onTriggerRelayout = onTriggerRelayout
), MarkdownViewNativeImpl<CursesWidgetHandle> {

    private var markdownState: String = component.markdown

    init {
        nativeWidget.isFocusable = false
        nativeWidget.textContent = markdownState
        nativeWidget.onMeasurePreferredSize = { availCols, _ ->
            val lines = markdownState.split('\n')
            val w = (lines.maxOfOrNull { it.length } ?: 1).coerceIn(1, availCols.coerceAtLeast(1))
            Size(w, lines.size.coerceAtLeast(1))
        }
        nativeWidget.onPaint = { buffer, x, y, w, h, _ ->
            paintMarkdown(buffer, x, y, w, h)
        }
    }

    private fun paintMarkdown(buffer: CursesScreenBuffer, x: Int, y: Int, w: Int, h: Int) {
        if (w <= 0 || h <= 0) return
        val bg = resolveWidgetBackground(nativeWidget, -1)
        val lines = markdownState.split('\n')
        var row = 0
        for (raw in lines) {
            if (row >= h) break
            val trimmed = raw.trimStart()
            when {
                trimmed.startsWith("#") -> {
                    val heading = trimmed.dropWhile { it == '#' }.trim()
                    buffer.drawText(x, y + row, truncateTextToWidth(heading, w), w, fg = CURSES_ACCENT_FG, bg = bg, bold = true, underline = true)
                }
                trimmed.startsWith("- ") || trimmed.startsWith("* ") -> {
                    val item = "\u2022 " + trimmed.substring(2)
                    buffer.drawText(x, y + row, truncateTextToWidth(item, w), w, fg = CURSES_DEFAULT_FG, bg = bg)
                }
                trimmed.startsWith("> ") -> {
                    val quote = "\u2502 " + trimmed.substring(2)
                    buffer.drawText(x, y + row, truncateTextToWidth(quote, w), w, fg = CURSES_MUTED_FG, bg = bg, italic = true)
                }
                else -> {
                    buffer.drawText(x, y + row, truncateTextToWidth(raw, w), w, fg = CURSES_DEFAULT_FG, bg = bg)
                }
            }
            row++
        }
    }

    override fun setMarkdown(markdown: String) {
        markdownState = markdown
        nativeWidget.textContent = markdown
        requestRelayoutIfNeeded()
    }

    override fun getMarkdown(): String = markdownState
}
