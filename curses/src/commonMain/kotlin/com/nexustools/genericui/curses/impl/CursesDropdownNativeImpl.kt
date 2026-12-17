package com.nexustools.genericui.curses.impl

import com.nexustools.genericui.component.action.DropdownButton
import com.nexustools.genericui.curses.core.CursesBaseContainerNativeImpl
import com.nexustools.genericui.curses.core.CursesWidgetHandle
import com.nexustools.genericui.curses.terminal.CursesInputEvent
import com.nexustools.genericui.curses.terminal.CursesScreenBuffer
import com.nexustools.genericui.geometry.Size
import com.nexustools.genericui.nativeimpl.action.DropdownNativeImpl

/**
 * Pure-text Curses [DropdownNativeImpl] rendering `[ Label ▼ ]` with an interactive popup item menu.
 */
internal class CursesDropdownNativeImpl(
    val component: DropdownButton = DropdownButton(),
    onTriggerRelayout: () -> Unit = {}
) : CursesBaseContainerNativeImpl<CursesWidgetHandle>(
    nativeWidget = CursesWidgetHandle("genericui:dropdownbutton", "dropdown"),
    componentClassPrefix = "dropdown",
    onTriggerRelayout = onTriggerRelayout
), DropdownNativeImpl<CursesWidgetHandle> {

    private var labelState: String = component.label
    private var itemsState: List<Pair<String, String>> = component.items.toList()
    private var isOpen: Boolean = false
    private var highlightedIndex: Int = 0
    private var onItemSelectedListener: ((String) -> Unit)? = null
    private var onPrimaryActionListener: (() -> Unit)? = null

    init {
        nativeWidget.isFocusable = true
        nativeWidget.textContent = labelState
        nativeWidget.onMeasurePreferredSize = { availCols, _ ->
            Size((labelState.length + 6).coerceIn(1, availCols.coerceAtLeast(1)), 1)
        }
        nativeWidget.onPaint = { buffer, x, y, w, _, focused ->
            paintDropdown(buffer, x, y, w, focused)
        }
        nativeWidget.onKeyEvent = { ev ->
            if (!nativeWidget.isEnabled) {
                false
            } else when (ev.key) {
                "Enter", " " -> {
                    if (!isOpen) {
                        if (itemsState.isNotEmpty()) {
                            setPopupOpen(true)
                            highlightedIndex = 0
                        } else {
                            onPrimaryActionListener?.invoke()
                        }
                    } else {
                        val selected = itemsState.getOrNull(highlightedIndex)
                        setPopupOpen(false)
                        if (selected != null) {
                            onItemSelectedListener?.invoke(selected.first)
                        }
                    }
                    nativeWidget.invalidate()
                    true
                }
                "ArrowDown", "Down" -> {
                    if (isOpen && itemsState.isNotEmpty()) {
                        highlightedIndex = (highlightedIndex + 1) % itemsState.size
                        nativeWidget.invalidate()
                        true
                    } else {
                        false
                    }
                }
                "ArrowUp", "Up" -> {
                    if (isOpen && itemsState.isNotEmpty()) {
                        highlightedIndex = if (highlightedIndex <= 0) itemsState.lastIndex else highlightedIndex - 1
                        nativeWidget.invalidate()
                        true
                    } else {
                        false
                    }
                }
                "Escape" -> {
                    if (isOpen) {
                        setPopupOpen(false)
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
                setPopupOpen(!isOpen)
                nativeWidget.invalidate()
                true
            } else if (isOpen && localY in 2..(itemsState.size + 1)) {
                val chosen = itemsState.getOrNull(localY - 2)
                setPopupOpen(false)
                if (chosen != null) {
                    onItemSelectedListener?.invoke(chosen.first)
                }
                nativeWidget.invalidate()
                true
            } else {
                false
            }
        }
    }

    private fun setPopupOpen(open: Boolean) {
        isOpen = open
        nativeWidget.clipToBoundsOnPaint = !open
    }

    private fun paintDropdown(buffer: CursesScreenBuffer, x: Int, y: Int, w: Int, focused: Boolean) {
        if (w <= 0) return
        val fg = resolveWidgetForeground(nativeWidget, CURSES_DEFAULT_FG)
        val bg = if (focused) CURSES_SELECTED_BG else CURSES_PANEL_BG
        val arrow = if (isOpen) "\u25B2" else "\u25BC"
        buffer.fillRect(x, y, w, 1, " ", fg, bg)
        buffer.drawText(x, y, truncateTextToWidth("[ $labelState $arrow ]", w), w, fg = fg, bg = bg, bold = focused)

        if (isOpen && itemsState.isNotEmpty()) {
            val popupW = maxOf(w, (itemsState.maxOfOrNull { it.second.length } ?: 8) + 4)
            val popupH = itemsState.size + 2
            buffer.drawBox(x, y + 1, popupW, popupH, title = null, fg = CURSES_ACCENT_FG, bg = CURSES_PANEL_BG, doubleLine = false, focused = true)
            itemsState.forEachIndexed { idx, (_, title) ->
                val rowFg = if (idx == highlightedIndex) CURSES_FOCUS_FG else CURSES_DEFAULT_FG
                val rowBg = if (idx == highlightedIndex) CURSES_SELECTED_BG else CURSES_PANEL_BG
                buffer.drawText(
                    x = x + 1,
                    y = y + 2 + idx,
                    text = truncateTextToWidth(" $title", popupW - 2).padEnd(popupW - 2, ' '),
                    maxWidth = popupW - 2,
                    fg = rowFg,
                    bg = rowBg,
                    bold = idx == highlightedIndex
                )
            }
        }
    }

    override fun setLabel(label: String) {
        labelState = label
        nativeWidget.textContent = label
        nativeWidget.invalidate()
    }

    override fun setItems(items: List<Pair<String, String>>) {
        itemsState = items.toList()
        highlightedIndex = highlightedIndex.coerceIn(0, (itemsState.size - 1).coerceAtLeast(0))
        nativeWidget.invalidate()
    }

    override fun setOnItemSelected(listener: ((String) -> Unit)?) {
        onItemSelectedListener = listener
    }

    override fun setOnPrimaryAction(listener: (() -> Unit)?) {
        onPrimaryActionListener = listener
    }
}
