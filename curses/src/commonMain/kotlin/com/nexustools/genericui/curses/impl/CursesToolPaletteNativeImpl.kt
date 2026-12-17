package com.nexustools.genericui.curses.impl

import com.nexustools.genericui.component.dock.ToolPalette
import com.nexustools.genericui.component.dock.ToolPaletteItem
import com.nexustools.genericui.curses.core.CursesBaseContainerNativeImpl
import com.nexustools.genericui.curses.core.CursesWidgetHandle
import com.nexustools.genericui.curses.terminal.CursesInputEvent
import com.nexustools.genericui.curses.terminal.CursesScreenBuffer
import com.nexustools.genericui.geometry.Size
import com.nexustools.genericui.nativeimpl.dock.ToolPaletteNativeImpl
import com.nexustools.genericui.style.color.RgbaColor

/**
 * Pure-text Curses [ToolPaletteNativeImpl] rendering a multi-column tool grid + FG/BG color swatch indicator.
 */
internal class CursesToolPaletteNativeImpl(
    val component: ToolPalette = ToolPalette(),
    onTriggerRelayout: () -> Unit = {}
) : CursesBaseContainerNativeImpl<CursesWidgetHandle>(
    nativeWidget = CursesWidgetHandle("genericui:toolpalette", "tool-palette"),
    componentClassPrefix = "tool-palette",
    onTriggerRelayout = onTriggerRelayout
), ToolPaletteNativeImpl<CursesWidgetHandle> {

    private var columnsState: Int = component.columns
    private var toolsState: List<ToolPaletteItem> = component.tools.toList()
    private var activeToolIdState: String? = component.activeToolId
    private var fgColorState: RgbaColor = component.foregroundColor
    private var bgColorState: RgbaColor = component.backgroundColor
    private var onToolSelectedListener: ((String) -> Unit)? = null
    private var onColorsSwappedListener: ((RgbaColor, RgbaColor) -> Unit)? = null

    init {
        nativeWidget.isFocusable = true
        nativeWidget.onMeasurePreferredSize = { availCols, _ ->
            val rows = ((toolsState.size + columnsState - 1) / columnsState).coerceAtLeast(1) + 1
            Size((columnsState * 10).coerceIn(10, availCols.coerceAtLeast(10)), rows)
        }
        nativeWidget.onPaint = { buffer, x, y, w, h, focused ->
            paintToolPalette(buffer, x, y, w, h, focused)
        }
        nativeWidget.onKeyEvent = { ev ->
            if (toolsState.isEmpty()) {
                false
            } else {
                val curIdx = toolsState.indexOfFirst { it.id == activeToolIdState }.coerceAtLeast(0)
                when (ev.key) {
                    "ArrowRight", "Right" -> selectByIndex((curIdx + 1) % toolsState.size)
                    "ArrowLeft", "Left" -> selectByIndex(if (curIdx <= 0) toolsState.lastIndex else curIdx - 1)
                    "ArrowDown", "Down" -> selectByIndex((curIdx + columnsState).coerceAtMost(toolsState.lastIndex))
                    "ArrowUp", "Up" -> selectByIndex((curIdx - columnsState).coerceAtLeast(0))
                    "x", "X" -> {
                        val tmp = fgColorState
                        fgColorState = bgColorState
                        bgColorState = tmp
                        onColorsSwappedListener?.invoke(fgColorState, bgColorState)
                        nativeWidget.invalidate()
                        true
                    }
                    else -> false
                }
            }
        }
        nativeWidget.onMouseEvent = { ev, localX, localY ->
            if (ev.action == CursesInputEvent.MouseAction.PRESS && toolsState.isNotEmpty()) {
                val cellW = (nativeWidget.cellW / columnsState.coerceAtLeast(1)).coerceAtLeast(1)
                val col = (localX / cellW).coerceIn(0, columnsState - 1)
                val idx = localY * columnsState + col
                if (idx in toolsState.indices) {
                    selectByIndex(idx)
                } else {
                    false
                }
            } else {
                false
            }
        }
    }

    private fun selectByIndex(idx: Int): Boolean {
        val tool = toolsState.getOrNull(idx) ?: return false
        activeToolIdState = tool.id
        onToolSelectedListener?.invoke(tool.id)
        nativeWidget.invalidate()
        return true
    }

    private fun paintToolPalette(buffer: CursesScreenBuffer, x: Int, y: Int, w: Int, h: Int, focused: Boolean) {
        if (w <= 0 || h <= 0) return
        val cols = columnsState.coerceAtLeast(1)
        val cellW = (w / cols).coerceAtLeast(1)
        val rows = (h - 1).coerceAtLeast(1)
        toolsState.forEachIndexed { idx, tool ->
            val r = idx / cols
            val c = idx % cols
            if (r >= rows) return@forEachIndexed
            val isActive = tool.id == activeToolIdState
            val label = if (isActive) "[${tool.name}]" else " ${tool.name} "
            buffer.drawText(
                x = x + c * cellW,
                y = y + r,
                text = truncateTextToWidth(label, cellW),
                maxWidth = cellW,
                fg = if (isActive) CURSES_FOCUS_FG else CURSES_DEFAULT_FG,
                bg = if (isActive && focused) CURSES_SELECTED_BG else CURSES_PANEL_BG,
                bold = isActive
            )
        }
        if (h >= 2) {
            val swatchY = y + h - 1
            buffer.drawText(x, swatchY, "FG:", 3, fg = CURSES_MUTED_FG, bg = CURSES_DEFAULT_BG)
            buffer.drawText(x + 3, swatchY, "\u2588\u2588", 2, fg = fgColorState.toCursesColor(), bg = CURSES_DEFAULT_BG)
            buffer.drawText(x + 6, swatchY, "BG:", 3, fg = CURSES_MUTED_FG, bg = CURSES_DEFAULT_BG)
            buffer.drawText(x + 9, swatchY, "\u2588\u2588", 2, fg = bgColorState.toCursesColor(), bg = CURSES_DEFAULT_BG)
        }
    }

    override fun setColumns(columns: Int) {
        columnsState = columns.coerceAtLeast(1)
        requestRelayoutIfNeeded()
    }

    override fun setTools(tools: List<ToolPaletteItem>, activeToolId: String?) {
        toolsState = tools.toList()
        activeToolIdState = activeToolId ?: toolsState.firstOrNull()?.id
        requestRelayoutIfNeeded()
    }

    override fun setActiveToolId(toolId: String?) {
        activeToolIdState = toolId
        nativeWidget.invalidate()
    }

    override fun setForegroundColor(color: RgbaColor) {
        fgColorState = color
        nativeWidget.invalidate()
    }

    override fun setBackgroundColor(color: RgbaColor) {
        bgColorState = color
        nativeWidget.invalidate()
    }

    override fun setOnToolSelected(listener: ((String) -> Unit)?) {
        onToolSelectedListener = listener
    }

    override fun setOnColorsSwapped(listener: ((RgbaColor, RgbaColor) -> Unit)?) {
        onColorsSwappedListener = listener
    }
}
