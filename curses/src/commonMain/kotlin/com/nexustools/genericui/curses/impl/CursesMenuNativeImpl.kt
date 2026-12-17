package com.nexustools.genericui.curses.impl

import com.nexustools.genericui.component.shell.Menu
import com.nexustools.genericui.curses.core.CursesBaseContainerNativeImpl
import com.nexustools.genericui.curses.core.CursesWidgetHandle
import com.nexustools.genericui.curses.terminal.CursesScreenBuffer
import com.nexustools.genericui.nativeimpl.shell.MenuNativeImpl

/**
 * Pure-text dropdown [MenuNativeImpl] rendering a bordered popup menu (`┌─┐│└─┘`)
 * with keyboard navigation (`Up`/`Down`/`Enter`).
 */
internal class CursesMenuNativeImpl(
    val component: Menu = Menu(),
    onTriggerRelayout: () -> Unit = {}
) : CursesBaseContainerNativeImpl<CursesWidgetHandle>(
    nativeWidget = CursesWidgetHandle("genericui:menu", "nav-item"),
    componentClassPrefix = "nav-item",
    onTriggerRelayout = onTriggerRelayout
), MenuNativeImpl<CursesWidgetHandle> {

    private var labelState: String = component.getLabel()
    private var iconState: String? = component.getIcon()
    private var highlightedIndex: Int = 0

    init {
        nativeWidget.titleText = labelState
        nativeWidget.attributes["label"] = labelState
        nativeWidget.isFocusable = true
        nativeWidget.onPaint = { buffer, x, y, _, _, focused ->
            paintMenuPopup(buffer, x, y, focused)
        }
        nativeWidget.onKeyEvent = { ev ->
            val items = nativeWidget.children.filter { it.isVisible }
            if (items.isEmpty()) {
                false
            } else when (ev.key) {
                "ArrowDown", "Down" -> {
                    highlightedIndex = (highlightedIndex + 1) % items.size
                    syncHighlighted(items)
                    nativeWidget.invalidate()
                    true
                }
                "ArrowUp", "Up" -> {
                    highlightedIndex = if (highlightedIndex <= 0) items.lastIndex else highlightedIndex - 1
                    syncHighlighted(items)
                    nativeWidget.invalidate()
                    true
                }
                "Enter", " " -> {
                    val target = items.getOrNull(highlightedIndex)
                    target?.onKeyEvent?.invoke(ev) ?: false
                }
                else -> false
            }
        }
    }

    private fun syncHighlighted(items: List<CursesWidgetHandle>) {
        items.forEachIndexed { idx, child ->
            child.isFocused = idx == highlightedIndex
        }
    }

    private fun paintMenuPopup(buffer: CursesScreenBuffer, x: Int, y: Int, focused: Boolean) {
        val isOpen = nativeWidget.runtimeAttributes["isOpen"] as? Boolean ?: true
        if (!isOpen) return

        val items = nativeWidget.children.filter { it.isVisible }
        val maxContentW = items.maxOfOrNull { child ->
            val lbl = child.textContent.ifEmpty { child.attributes["label"].orEmpty() }
            val sc = child.attributes["shortcut"].orEmpty()
            lbl.length + (if (sc.isNotEmpty()) sc.length + 3 else 0) + 4
        }?.coerceAtLeast(labelState.length + 4) ?: (labelState.length + 4)

        val boxW = maxContentW.coerceAtLeast(12) + 2
        val boxH = (items.size + 2).coerceAtLeast(3)

        buffer.drawBox(
            x = x,
            y = y,
            w = boxW,
            h = boxH,
            title = null,
            fg = CURSES_ACCENT_FG,
            bg = CURSES_PANEL_BG,
            doubleLine = false,
            focused = focused
        )
        items.forEachIndexed { idx, item ->
            item.cellX = x + 1
            item.cellY = y + 1 + idx
            item.cellW = boxW - 2
            item.cellH = 1
            item.isFocused = idx == highlightedIndex
            item.onPaint?.invoke(buffer, item.cellX, item.cellY, item.cellW, item.cellH, item.isFocused)
        }
    }

    override fun setLabel(label: String) {
        labelState = label
        nativeWidget.titleText = label
        nativeWidget.attributes["label"] = label
        nativeWidget.invalidate()
    }

    override fun getLabel(): String = labelState

    override fun setIcon(icon: String?) {
        iconState = icon
        if (icon != null) nativeWidget.attributes["icon"] = icon else nativeWidget.attributes.remove("icon")
    }

    override fun getIcon(): String? = iconState
}
