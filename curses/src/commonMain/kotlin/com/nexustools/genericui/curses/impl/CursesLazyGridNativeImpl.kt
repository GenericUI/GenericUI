package com.nexustools.genericui.curses.impl

import com.nexustools.genericui.component.lazy.LazyGrid
import com.nexustools.genericui.core.NativeImpl
import com.nexustools.genericui.curses.core.CursesBaseContainerNativeImpl
import com.nexustools.genericui.curses.core.CursesWidgetHandle
import com.nexustools.genericui.curses.terminal.CursesInputEvent
import com.nexustools.genericui.curses.terminal.CursesScreenBuffer
import com.nexustools.genericui.nativeimpl.lazy.LazyGridNativeImpl

/**
 * Pure-text virtualized multi-column [LazyGridNativeImpl] rendering ONLY visible grid rows
 * with `▲█░▼` scrollbar and keyboard/mouse wheel navigation.
 */
internal class CursesLazyGridNativeImpl(
    val component: LazyGrid = LazyGrid(),
    onTriggerRelayout: () -> Unit = {}
) : CursesBaseContainerNativeImpl<CursesWidgetHandle>(
    nativeWidget = CursesWidgetHandle("genericui:lazygrid", "lazy-grid"),
    componentClassPrefix = "lazy-grid",
    onTriggerRelayout = onTriggerRelayout
), LazyGridNativeImpl<CursesWidgetHandle> {

    private var columnsState: Int = component.columns
    private var minColumnWidthPxState: Int = component.minColumnWidthPx
    private var totalItemCountState: Int = 0
    private var itemFactoryState: ((Int) -> NativeImpl<*>)? = null
    private var scrollRowOffset: Int = 0
    private var estimatedRowExtentPxState: Float = component.estimatedRowHeightPx
    private var onViewportScrollChangedListener: ((Float, Float) -> Unit)? = null
    private val materializedVisible = linkedMapOf<Int, CursesWidgetHandle>()

    init {
        nativeWidget.isFocusable = true
        nativeWidget.onPaint = { buffer, x, y, w, h, focused ->
            paintLazyGrid(buffer, x, y, w, h, focused)
        }
        nativeWidget.onKeyEvent = { ev ->
            val cols = columnsState.coerceAtLeast(1)
            val totalRows = (totalItemCountState + cols - 1) / cols
            val visRows = nativeWidget.cellH.coerceAtLeast(1)
            val maxRow = (totalRows - visRows).coerceAtLeast(0)
            val nextRow = when (ev.key) {
                "ArrowDown", "Down" -> (scrollRowOffset + 1).coerceAtMost(maxRow)
                "ArrowUp", "Up" -> (scrollRowOffset - 1).coerceAtLeast(0)
                "PageDown" -> (scrollRowOffset + visRows).coerceAtMost(maxRow)
                "PageUp" -> (scrollRowOffset - visRows).coerceAtLeast(0)
                else -> null
            }
            if (nextRow != null) {
                scrollRowOffset = nextRow
                onViewportScrollChangedListener?.invoke(nextRow * estimatedRowExtentPxState, visRows * estimatedRowExtentPxState)
                nativeWidget.invalidate()
                true
            } else {
                false
            }
        }
        nativeWidget.onMouseEvent = { ev, _, _ ->
            val cols = columnsState.coerceAtLeast(1)
            val totalRows = (totalItemCountState + cols - 1) / cols
            val visRows = nativeWidget.cellH.coerceAtLeast(1)
            val maxRow = (totalRows - visRows).coerceAtLeast(0)
            when (ev.action) {
                CursesInputEvent.MouseAction.WHEEL_UP -> {
                    scrollRowOffset = (scrollRowOffset - 1).coerceAtLeast(0)
                    nativeWidget.invalidate()
                    true
                }
                CursesInputEvent.MouseAction.WHEEL_DOWN -> {
                    scrollRowOffset = (scrollRowOffset + 1).coerceAtMost(maxRow)
                    nativeWidget.invalidate()
                    true
                }
                else -> false
            }
        }
    }

    private fun paintLazyGrid(buffer: CursesScreenBuffer, x: Int, y: Int, w: Int, h: Int, focused: Boolean) {
        if (w <= 0 || h <= 0) return
        val bg = resolveWidgetBackground(nativeWidget, CURSES_DEFAULT_BG)
        buffer.fillRect(x, y, w, h, " ", CURSES_DEFAULT_FG, bg)
        if (totalItemCountState <= 0) return

        val cols = columnsState.coerceAtLeast(1)
        val totalRows = (totalItemCountState + cols - 1) / cols
        val hasVBar = totalRows > h && w > 1
        val gridW = if (hasVBar) w - 1 else w
        val cellW = (gridW / cols).coerceAtLeast(1)

        if (nativeWidget.children.isNotEmpty()) {
            val maxItems = minOf(h * cols, nativeWidget.children.size)
            for (i in 0 until maxItems) {
                val r = i / cols
                val c = i % cols
                val child = nativeWidget.children[i]
                child.cellX = x + c * cellW
                child.cellY = y + r
                child.cellW = cellW
                child.cellH = 1
                child.paintTree(buffer)
            }
        } else {
            val factory = itemFactoryState ?: return
            val firstIdx = (scrollRowOffset * cols).coerceIn(0, totalItemCountState - 1)
            val lastIdx = ((scrollRowOffset + h) * cols - 1).coerceAtMost(totalItemCountState - 1)
            for (idx in firstIdx..lastIdx) {
                val handle = materializedVisible.getOrPut(idx) {
                    (factory(idx).nativeWidget as? CursesWidgetHandle) ?: CursesWidgetHandle("grid-item")
                }
                val rel = idx - firstIdx
                val r = rel / cols
                val c = rel % cols
                handle.cellX = x + c * cellW
                handle.cellY = y + r
                handle.cellW = cellW
                handle.cellH = 1
                handle.paintTree(buffer)
            }
        }

        if (hasVBar) {
            drawVerticalScrollbar(
                buffer = buffer,
                x = x + w - 1,
                y = y,
                height = h,
                scrollOffset = scrollRowOffset,
                viewportExtent = h,
                totalExtent = totalRows,
                fg = if (focused) CURSES_FOCUS_FG else CURSES_MUTED_FG,
                bg = bg
            )
        }
    }

    override fun setColumns(columns: Int) {
        columnsState = columns.coerceAtLeast(1)
        nativeWidget.invalidate()
    }

    override fun setMinColumnWidthPx(minWidthPx: Int) {
        minColumnWidthPxState = minWidthPx.coerceAtLeast(0)
        nativeWidget.invalidate()
    }

    override fun setItemCount(count: Int, itemFactory: (index: Int) -> NativeImpl<*>) {
        totalItemCountState = count.coerceAtLeast(0)
        itemFactoryState = itemFactory
        materializedVisible.clear()
        nativeWidget.invalidate()
    }

    override fun scrollToIndex(index: Int) {
        val cols = columnsState.coerceAtLeast(1)
        scrollRowOffset = (index.coerceAtLeast(0) / cols)
        nativeWidget.invalidate()
    }

    override fun setEstimatedRowExtent(rowHeightPx: Float, overscanRows: Int) {
        estimatedRowExtentPxState = rowHeightPx.coerceAtLeast(1f)
    }

    override fun updateViewportMetrics(
        scrollOffsetPx: Float,
        viewportExtentPx: Float,
        firstActiveIndex: Int,
        lastActiveIndex: Int,
        leadingSpacerPx: Float,
        trailingSpacerPx: Float,
        totalContentExtentPx: Float
    ) {
        val cols = columnsState.coerceAtLeast(1)
        scrollRowOffset = firstActiveIndex.coerceAtLeast(0) / cols
        nativeWidget.invalidate()
    }

    override fun setOnViewportScrollChanged(listener: ((scrollOffsetPx: Float, viewportExtentPx: Float) -> Unit)?) {
        onViewportScrollChangedListener = listener
    }
}
