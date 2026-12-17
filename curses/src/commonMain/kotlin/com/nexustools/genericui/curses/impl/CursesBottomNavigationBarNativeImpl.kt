package com.nexustools.genericui.curses.impl

import com.nexustools.genericui.component.navigation.BottomNavigationBar
import com.nexustools.genericui.curses.core.CursesBaseNativeImpl
import com.nexustools.genericui.curses.core.CursesWidgetHandle
import com.nexustools.genericui.curses.terminal.CursesInputEvent
import com.nexustools.genericui.curses.terminal.CursesScreenBuffer
import com.nexustools.genericui.geometry.Size
import com.nexustools.genericui.nativeimpl.navigation.BottomNavigationBarNativeImpl

/**
 * Pure-text Curses [BottomNavigationBarNativeImpl] rendering horizontal navigation tabs
 * (`[Home]  Search  Settings`) with `Left`/`Right`/`Enter` and mouse-click selection.
 */
internal class CursesBottomNavigationBarNativeImpl(
    val component: BottomNavigationBar = BottomNavigationBar(),
    onTriggerRelayout: () -> Unit = {}
) : CursesBaseNativeImpl<CursesWidgetHandle>(
    nativeWidget = CursesWidgetHandle("genericui:bottomnavigationbar", "bottom-navigation-bar"),
    componentClassPrefix = "bottom-navigation-bar",
    onTriggerRelayout = onTriggerRelayout
), BottomNavigationBarNativeImpl<CursesWidgetHandle> {

    private var itemsState: List<Triple<String, String, String?>> = component.items.toList()
    private var selectedIdState: String? = component.selectedItemId
    private var onItemSelectedListener: ((String) -> Unit)? = null

    init {
        nativeWidget.isFocusable = true
        nativeWidget.onMeasurePreferredSize = { availCols, _ -> Size(availCols.coerceAtLeast(1), 1) }
        nativeWidget.onPaint = { buffer, x, y, w, _, focused ->
            paintBottomNav(buffer, x, y, w, focused)
        }
        nativeWidget.onKeyEvent = { ev ->
            if (itemsState.isEmpty()) {
                false
            } else when (ev.key) {
                "ArrowRight", "Right" -> {
                    val curIdx = itemsState.indexOfFirst { it.first == selectedIdState }.coerceAtLeast(0)
                    val next = itemsState[(curIdx + 1) % itemsState.size].first
                    selectFromUser(next)
                    true
                }
                "ArrowLeft", "Left" -> {
                    val curIdx = itemsState.indexOfFirst { it.first == selectedIdState }.coerceAtLeast(0)
                    val prevIdx = if (curIdx <= 0) itemsState.lastIndex else curIdx - 1
                    selectFromUser(itemsState[prevIdx].first)
                    true
                }
                else -> false
            }
        }
        nativeWidget.onMouseEvent = { ev, localX, _ ->
            if (ev.action == CursesInputEvent.MouseAction.PRESS && itemsState.isNotEmpty()) {
                val cellWidth = (nativeWidget.cellW / itemsState.size).coerceAtLeast(1)
                val idx = (localX / cellWidth).coerceIn(0, itemsState.lastIndex)
                selectFromUser(itemsState[idx].first)
                true
            } else {
                false
            }
        }
    }

    private fun selectFromUser(id: String) {
        selectedIdState = id
        onItemSelectedListener?.invoke(id)
        nativeWidget.invalidate()
    }

    private fun paintBottomNav(buffer: CursesScreenBuffer, x: Int, y: Int, w: Int, focused: Boolean) {
        if (w <= 0) return
        val bg = CURSES_PANEL_BG
        buffer.fillRect(x, y, w, 1, " ", CURSES_DEFAULT_FG, bg)
        if (itemsState.isEmpty()) return

        val slotW = (w / itemsState.size).coerceAtLeast(1)
        itemsState.forEachIndexed { idx, (id, label, _) ->
            val isSelected = id == selectedIdState
            val text = if (isSelected) "[$label]" else " $label "
            val slotX = x + idx * slotW
            val avail = minOf(slotW, (x + w - slotX).coerceAtLeast(0))
            if (avail > 0) {
                val rendered = truncateTextToWidth(text, avail)
                val pad = ((avail - rendered.length) / 2).coerceAtLeast(0)
                buffer.drawText(
                    x = slotX + pad,
                    y = y,
                    text = rendered,
                    maxWidth = avail - pad,
                    fg = if (isSelected) CURSES_FOCUS_FG else CURSES_DEFAULT_FG,
                    bg = if (isSelected && focused) CURSES_SELECTED_BG else bg,
                    bold = isSelected
                )
            }
        }
    }

    override fun setItems(items: List<Triple<String, String, String?>>) {
        itemsState = items.toList()
        if (selectedIdState == null && itemsState.isNotEmpty()) {
            selectedIdState = itemsState.first().first
        }
        nativeWidget.invalidate()
    }

    override fun setSelectedItemId(itemId: String) {
        selectedIdState = itemId
        nativeWidget.invalidate()
    }

    override fun getSelectedItemId(): String? = selectedIdState

    override fun setOnItemSelected(listener: ((String) -> Unit)?) {
        onItemSelectedListener = listener
    }
}
