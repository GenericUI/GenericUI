package com.nexustools.genericui.curses.impl

import com.nexustools.genericui.component.content.Table
import com.nexustools.genericui.curses.core.CursesBaseContainerNativeImpl
import com.nexustools.genericui.curses.core.CursesWidgetHandle
import com.nexustools.genericui.curses.terminal.CursesColorQuantizer
import com.nexustools.genericui.curses.terminal.CursesInputEvent
import com.nexustools.genericui.curses.terminal.CursesScreenBuffer
import com.nexustools.genericui.geometry.Size
import com.nexustools.genericui.nativeimpl.content.TableNativeImpl

/**
 * Pure-text box-drawn [TableNativeImpl] (`┌─┬─┐` / `├─┼─┤` / `└─┴─┘`) supporting column weights,
 * striped rows, keyboard row selection (`Up`/`Down`/`PageUp`/`PageDown`), and mouse scroll/click.
 */
internal class CursesTableNativeImpl(
    val component: Table = Table(),
    onTriggerRelayout: () -> Unit = {}
) : CursesBaseContainerNativeImpl<CursesWidgetHandle>(
    nativeWidget = CursesWidgetHandle("table", "table"),
    componentClassPrefix = "table",
    onTriggerRelayout = onTriggerRelayout
), TableNativeImpl<CursesWidgetHandle> {

    private var headersState: List<String> = component.columns.map { it.headerText }
    private var rowsState: List<List<String>> = component.rows.map { r -> r.cells.map { it.text } }
    private var stripedState: Boolean = component.isStriped
    private var hoverableState: Boolean = component.isHoverable
    private var weightsState: FloatArray = component.getColumnWeights()
    var selectedRowIndex: Int = 0
        private set
    private var scrollRowOffset: Int = 0

    init {
        nativeWidget.isFocusable = true
        nativeWidget.onMeasurePreferredSize = { availCols, _ ->
            val colCount = maxOf(headersState.size, rowsState.maxOfOrNull { it.size } ?: 0).coerceAtLeast(1)
            val prefW = (colCount * 12 + colCount + 1).coerceIn(4, availCols.coerceAtLeast(4))
            val prefH = (rowsState.size + 4).coerceAtLeast(4)
            Size(prefW, prefH)
        }
        nativeWidget.onPaint = { buffer, x, y, w, h, focused ->
            paintTable(buffer, x, y, w, h, focused)
        }
        nativeWidget.onKeyEvent = { ev ->
            if (rowsState.isEmpty()) {
                false
            } else when (ev.key) {
                "ArrowDown", "Down" -> {
                    selectedRowIndex = (selectedRowIndex + 1).coerceAtMost(rowsState.lastIndex)
                    ensureSelectedVisible()
                    nativeWidget.invalidate()
                    true
                }
                "ArrowUp", "Up" -> {
                    selectedRowIndex = (selectedRowIndex - 1).coerceAtLeast(0)
                    ensureSelectedVisible()
                    nativeWidget.invalidate()
                    true
                }
                "PageDown" -> {
                    val step = visibleDataRows().coerceAtLeast(1)
                    selectedRowIndex = (selectedRowIndex + step).coerceAtMost(rowsState.lastIndex)
                    ensureSelectedVisible()
                    nativeWidget.invalidate()
                    true
                }
                "PageUp" -> {
                    val step = visibleDataRows().coerceAtLeast(1)
                    selectedRowIndex = (selectedRowIndex - step).coerceAtLeast(0)
                    ensureSelectedVisible()
                    nativeWidget.invalidate()
                    true
                }
                else -> false
            }
        }
        nativeWidget.onMouseEvent = { ev, _, localY ->
            when (ev.action) {
                CursesInputEvent.MouseAction.PRESS -> {
                    val target = scrollRowOffset + (localY - 3)
                    if (target in rowsState.indices) {
                        selectedRowIndex = target
                        nativeWidget.invalidate()
                        true
                    } else {
                        false
                    }
                }
                CursesInputEvent.MouseAction.WHEEL_UP -> {
                    scrollRowOffset = (scrollRowOffset - 1).coerceAtLeast(0)
                    nativeWidget.invalidate()
                    true
                }
                CursesInputEvent.MouseAction.WHEEL_DOWN -> {
                    val maxOffset = (rowsState.size - visibleDataRows()).coerceAtLeast(0)
                    scrollRowOffset = (scrollRowOffset + 1).coerceAtMost(maxOffset)
                    nativeWidget.invalidate()
                    true
                }
                else -> false
            }
        }
    }

    private fun visibleDataRows(): Int = (nativeWidget.cellH - 4).coerceAtLeast(1)

    private fun ensureSelectedVisible() {
        val vis = visibleDataRows()
        if (selectedRowIndex < scrollRowOffset) {
            scrollRowOffset = selectedRowIndex
        } else if (selectedRowIndex >= scrollRowOffset + vis) {
            scrollRowOffset = (selectedRowIndex - vis + 1).coerceAtLeast(0)
        }
    }

    private fun resolveColumnWidths(innerW: Int, colCount: Int): IntArray {
        val widths = IntArray(colCount)
        if (colCount <= 0 || innerW <= 0) return widths
        val usable = (innerW - (colCount - 1)).coerceAtLeast(colCount)
        val totalWeight = (0 until colCount).sumOf { idx ->
            weightsState.getOrNull(idx)?.toDouble()?.coerceAtLeast(0.1) ?: 1.0
        }.coerceAtLeast(1.0)
        var assigned = 0
        for (i in 0 until colCount) {
            val w = weightsState.getOrNull(i)?.toDouble()?.coerceAtLeast(0.1) ?: 1.0
            val cw = if (i == colCount - 1) {
                (usable - assigned).coerceAtLeast(1)
            } else {
                ((usable * w) / totalWeight).toInt().coerceAtLeast(1)
            }
            widths[i] = cw
            assigned += cw
        }
        return widths
    }

    private fun paintTable(buffer: CursesScreenBuffer, x: Int, y: Int, w: Int, h: Int, focused: Boolean) {
        if (w < 4 || h < 4) return
        val colCount = maxOf(headersState.size, rowsState.maxOfOrNull { it.size } ?: 0).coerceAtLeast(1)
        val hasScrollbar = rowsState.size > (h - 4) && w > 6
        val tableW = if (hasScrollbar) w - 1 else w
        val colWidths = resolveColumnWidths(tableW - 2, colCount)

        val borderFg = if (focused) CURSES_FOCUS_FG else CURSES_ACCENT_FG
        val bg = resolveWidgetBackground(nativeWidget, CURSES_DEFAULT_BG)
        val stripeBg = CursesColorQuantizer.rgb(26, 30, 38)

        fun buildRule(left: String, mid: String, right: String): String = buildString {
            append(left)
            for (c in 0 until colCount) {
                append("\u2500".repeat(colWidths[c]))
                if (c < colCount - 1) append(mid)
            }
            append(right)
        }

        buffer.drawText(x, y, buildRule("\u250C", "\u252C", "\u2510"), tableW, fg = borderFg, bg = bg)

        var colX = x
        buffer.setCell(colX++, y + 1, "\u2502", fg = borderFg, bg = bg)
        for (c in 0 until colCount) {
            val cw = colWidths[c]
            val text = truncateTextToWidth(headersState.getOrNull(c).orEmpty(), cw).padEnd(cw, ' ')
            buffer.drawText(colX, y + 1, text, cw, fg = CURSES_ACCENT_FG, bg = bg, bold = true)
            colX += cw
            buffer.setCell(colX++, y + 1, "\u2502", fg = borderFg, bg = bg)
        }

        buffer.drawText(x, y + 2, buildRule("\u251C", "\u253C", "\u2524"), tableW, fg = borderFg, bg = bg)

        val dataRowsAvail = (h - 4).coerceAtLeast(0)
        for (visIdx in 0 until dataRowsAvail) {
            val rowIdx = scrollRowOffset + visIdx
            val rowY = y + 3 + visIdx
            val rowBg = when {
                rowIdx == selectedRowIndex && focused -> CURSES_SELECTED_BG
                stripedState && rowIdx % 2 == 1 -> stripeBg
                else -> bg
            }
            val rowFg = if (rowIdx == selectedRowIndex && focused) CURSES_FOCUS_FG else CURSES_DEFAULT_FG
            val rowCells = rowsState.getOrNull(rowIdx)
            var rx = x
            buffer.setCell(rx++, rowY, "\u2502", fg = borderFg, bg = bg)
            for (c in 0 until colCount) {
                val cw = colWidths[c]
                val cellText = truncateTextToWidth(rowCells?.getOrNull(c).orEmpty(), cw).padEnd(cw, ' ')
                buffer.drawText(rx, rowY, cellText, cw, fg = rowFg, bg = rowBg)
                rx += cw
                buffer.setCell(rx++, rowY, "\u2502", fg = borderFg, bg = bg)
            }
        }

        buffer.drawText(x, y + h - 1, buildRule("\u2514", "\u2534", "\u2518"), tableW, fg = borderFg, bg = bg)

        if (hasScrollbar) {
            drawVerticalScrollbar(
                buffer = buffer,
                x = x + w - 1,
                y = y + 3,
                height = (h - 4).coerceAtLeast(1),
                scrollOffset = scrollRowOffset,
                viewportExtent = dataRowsAvail,
                totalExtent = rowsState.size,
                fg = CURSES_MUTED_FG,
                bg = bg
            )
        }
    }

    override fun setHeaders(headers: List<String>) {
        headersState = headers.toList()
        nativeWidget.invalidate()
    }

    override fun setRows(rows: List<List<String>>) {
        rowsState = rows.map { it.toList() }
        selectedRowIndex = selectedRowIndex.coerceIn(0, (rowsState.size - 1).coerceAtLeast(0))
        ensureSelectedVisible()
        nativeWidget.invalidate()
    }

    override fun setStriped(striped: Boolean) {
        stripedState = striped
        nativeWidget.invalidate()
    }

    override fun setHoverable(hoverable: Boolean) {
        hoverableState = hoverable
    }

    override fun setColumnWeights(weights: FloatArray) {
        weightsState = weights.copyOf()
        nativeWidget.invalidate()
    }
}
