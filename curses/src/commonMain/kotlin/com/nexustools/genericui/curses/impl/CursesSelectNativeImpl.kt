package com.nexustools.genericui.curses.impl

import com.nexustools.genericui.component.form.Select
import com.nexustools.genericui.curses.core.CursesBaseNativeImpl
import com.nexustools.genericui.curses.core.CursesWidgetHandle
import com.nexustools.genericui.curses.terminal.CursesInputEvent
import com.nexustools.genericui.curses.terminal.CursesScreenBuffer
import com.nexustools.genericui.geometry.Size
import com.nexustools.genericui.nativeimpl.form.SelectNativeImpl

/**
 * Pure-text Curses [SelectNativeImpl] rendering `[ Selected ▼ ]` with popup option list navigation.
 */
internal class CursesSelectNativeImpl(
    val component: Select = Select(),
    onTriggerRelayout: () -> Unit = {}
) : CursesBaseNativeImpl<CursesWidgetHandle>(
    nativeWidget = CursesWidgetHandle("select", "form-select"),
    componentClassPrefix = "form-select",
    onTriggerRelayout = onTriggerRelayout
), SelectNativeImpl<CursesWidgetHandle> {

    private var optionsState: List<Pair<String, String>> = component.options.map { it.value to it.label }
    private var selectedValueState: String? = component.selectedValue
    private var isOpen: Boolean = false
    private var highlightedIndex: Int = 0
    private var onSelectionChangedListener: ((String) -> Unit)? = null

    init {
        nativeWidget.isFocusable = true
        nativeWidget.onMeasurePreferredSize = { availCols, _ ->
            val maxLbl = optionsState.maxOfOrNull { it.second.length } ?: 8
            Size((maxLbl + 6).coerceIn(1, availCols.coerceAtLeast(1)), 1)
        }
        nativeWidget.onPaint = { buffer, x, y, w, _, focused ->
            paintSelect(buffer, x, y, w, focused)
        }
        nativeWidget.onKeyEvent = { ev ->
            if (!nativeWidget.isEnabled || optionsState.isEmpty()) {
                false
            } else when (ev.key) {
                "Enter", " " -> {
                    if (!isOpen) {
                        isOpen = true
                        highlightedIndex = optionsState.indexOfFirst { it.first == selectedValueState }.coerceAtLeast(0)
                    } else {
                        val chosen = optionsState.getOrNull(highlightedIndex)
                        isOpen = false
                        if (chosen != null) {
                            selectedValueState = chosen.first
                            onSelectionChangedListener?.invoke(chosen.first)
                        }
                    }
                    nativeWidget.invalidate()
                    true
                }
                "ArrowDown", "Down" -> {
                    if (isOpen) {
                        highlightedIndex = (highlightedIndex + 1) % optionsState.size
                    } else {
                        val next = (optionsState.indexOfFirst { it.first == selectedValueState } + 1).coerceAtMost(optionsState.lastIndex)
                        val chosen = optionsState[next]
                        selectedValueState = chosen.first
                        onSelectionChangedListener?.invoke(chosen.first)
                    }
                    nativeWidget.invalidate()
                    true
                }
                "ArrowUp", "Up" -> {
                    if (isOpen) {
                        highlightedIndex = if (highlightedIndex <= 0) optionsState.lastIndex else highlightedIndex - 1
                    } else {
                        val prev = (optionsState.indexOfFirst { it.first == selectedValueState } - 1).coerceAtLeast(0)
                        val chosen = optionsState[prev]
                        selectedValueState = chosen.first
                        onSelectionChangedListener?.invoke(chosen.first)
                    }
                    nativeWidget.invalidate()
                    true
                }
                "Escape" -> {
                    if (isOpen) {
                        isOpen = false
                        nativeWidget.invalidate()
                        true
                    } else {
                        false
                    }
                }
                else -> false
            }
        }
        nativeWidget.onMouseEvent = { ev, _, localY ->
            if (!nativeWidget.isEnabled || ev.action != CursesInputEvent.MouseAction.PRESS) {
                false
            } else if (localY == 0) {
                isOpen = !isOpen
                nativeWidget.invalidate()
                true
            } else if (isOpen && localY in 2..(optionsState.size + 1)) {
                val chosen = optionsState.getOrNull(localY - 2)
                isOpen = false
                if (chosen != null) {
                    selectedValueState = chosen.first
                    onSelectionChangedListener?.invoke(chosen.first)
                }
                nativeWidget.invalidate()
                true
            } else {
                false
            }
        }
    }

    private fun paintSelect(buffer: CursesScreenBuffer, x: Int, y: Int, w: Int, focused: Boolean) {
        if (w <= 0) return
        val fg = resolveWidgetForeground(nativeWidget, CURSES_DEFAULT_FG)
        val bg = if (focused) CURSES_SELECTED_BG else CURSES_PANEL_BG
        val currentLabel = optionsState.firstOrNull { it.first == selectedValueState }?.second ?: selectedValueState.orEmpty()
        val arrow = if (isOpen) "\u25B2" else "\u25BC"
        buffer.fillRect(x, y, w, 1, " ", fg, bg)
        buffer.drawText(x, y, truncateTextToWidth("[ $currentLabel $arrow ]", w), w, fg = fg, bg = bg, bold = focused)

        if (isOpen && optionsState.isNotEmpty()) {
            val popupW = maxOf(w, (optionsState.maxOfOrNull { it.second.length } ?: 6) + 4)
            buffer.drawBox(x, y + 1, popupW, optionsState.size + 2, title = null, fg = CURSES_ACCENT_FG, bg = CURSES_PANEL_BG, doubleLine = false, focused = true)
            optionsState.forEachIndexed { idx, (_, lbl) ->
                val rowFg = if (idx == highlightedIndex) CURSES_FOCUS_FG else CURSES_DEFAULT_FG
                val rowBg = if (idx == highlightedIndex) CURSES_SELECTED_BG else CURSES_PANEL_BG
                buffer.drawText(x + 1, y + 2 + idx, truncateTextToWidth(" $lbl", popupW - 2).padEnd(popupW - 2, ' '), popupW - 2, fg = rowFg, bg = rowBg, bold = idx == highlightedIndex)
            }
        }
    }

    override fun setOptions(options: List<Pair<String, String>>) {
        optionsState = options.toList()
        nativeWidget.invalidate()
    }

    override fun setSelectedValue(value: String?) {
        selectedValueState = value
        nativeWidget.invalidate()
    }

    override fun getSelectedValue(): String? = selectedValueState

    override fun setOnSelectionChanged(listener: ((String) -> Unit)?) {
        onSelectionChangedListener = listener
    }
}
