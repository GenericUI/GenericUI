package com.nexustools.genericui.curses.impl

import com.nexustools.genericui.component.shell.ContextMenu
import com.nexustools.genericui.core.NativeImpl
import com.nexustools.genericui.curses.core.CursesBaseContainerNativeImpl
import com.nexustools.genericui.curses.core.CursesWidgetHandle
import com.nexustools.genericui.curses.terminal.CursesScreenBuffer
import com.nexustools.genericui.nativeimpl.shell.ContextMenuNativeImpl

/**
 * Pure-text popup [ContextMenuNativeImpl] anchored at terminal coordinates `(x, y)`.
 */
internal class CursesContextMenuNativeImpl(
    val component: ContextMenu = ContextMenu(),
    onTriggerRelayout: () -> Unit = {}
) : CursesBaseContainerNativeImpl<CursesWidgetHandle>(
    nativeWidget = CursesWidgetHandle("genericui:contextmenu", "dropdown-menu"),
    componentClassPrefix = "dropdown-menu",
    onTriggerRelayout = onTriggerRelayout
), ContextMenuNativeImpl<CursesWidgetHandle> {

    private var showing: Boolean = false
    private var anchorX: Int = 0
    private var anchorY: Int = 0
    private var highlightedIndex: Int = 0

    init {
        nativeWidget.isFocusable = true
        nativeWidget.isVisible = false
        nativeWidget.onPaint = { buffer, _, _, _, _, _ ->
            paintContextMenu(buffer)
        }
        nativeWidget.onKeyEvent = { ev ->
            val items = nativeWidget.children.filter { it.isVisible }
            when (ev.key) {
                "Escape" -> {
                    hide()
                    true
                }
                "ArrowDown", "Down" -> {
                    if (items.isNotEmpty()) {
                        highlightedIndex = (highlightedIndex + 1) % items.size
                        nativeWidget.invalidate()
                    }
                    true
                }
                "ArrowUp", "Up" -> {
                    if (items.isNotEmpty()) {
                        highlightedIndex = if (highlightedIndex <= 0) items.lastIndex else highlightedIndex - 1
                        nativeWidget.invalidate()
                    }
                    true
                }
                "Enter", " " -> {
                    val item = items.getOrNull(highlightedIndex)
                    val handled = item?.onKeyEvent?.invoke(ev) ?: false
                    hide()
                    handled
                }
                else -> false
            }
        }
    }

    private fun paintContextMenu(buffer: CursesScreenBuffer) {
        if (!showing || !nativeWidget.isVisible) return
        val items = nativeWidget.children.filter { it.isVisible }
        val maxContentW = items.maxOfOrNull { child ->
            val lbl = child.textContent.ifEmpty { child.attributes["label"].orEmpty() }
            val sc = child.attributes["shortcut"].orEmpty()
            lbl.length + (if (sc.isNotEmpty()) sc.length + 3 else 0) + 4
        }?.coerceAtLeast(14) ?: 14

        val boxW = maxContentW + 2
        val boxH = (items.size + 2).coerceAtLeast(3)
        val x = anchorX.coerceAtLeast(0)
        val y = anchorY.coerceAtLeast(0)

        buffer.drawBox(x, y, boxW, boxH, title = null, fg = CURSES_ACCENT_FG, bg = CURSES_PANEL_BG, doubleLine = false, focused = true)
        items.forEachIndexed { idx, child ->
            child.cellX = x + 1
            child.cellY = y + 1 + idx
            child.cellW = boxW - 2
            child.cellH = 1
            child.isFocused = idx == highlightedIndex
            child.onPaint?.invoke(buffer, child.cellX, child.cellY, child.cellW, child.cellH, child.isFocused)
        }
    }

    override fun showAt(anchor: NativeImpl<*>?, x: Int, y: Int) {
        val anchorHandle = anchor?.nativeWidget as? CursesWidgetHandle
        anchorX = (anchorHandle?.cellX ?: 0) + x
        anchorY = (anchorHandle?.cellY ?: 0) + y
        showing = true
        nativeWidget.isVisible = true
        highlightedIndex = 0
        nativeWidget.invalidate()
    }

    override fun hide() {
        showing = false
        nativeWidget.isVisible = false
        nativeWidget.invalidate()
    }
}
