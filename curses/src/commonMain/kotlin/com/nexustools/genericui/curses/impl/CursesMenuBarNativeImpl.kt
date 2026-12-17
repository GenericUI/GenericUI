package com.nexustools.genericui.curses.impl

import com.nexustools.genericui.component.shell.MenuBar
import com.nexustools.genericui.curses.core.CursesBaseContainerNativeImpl
import com.nexustools.genericui.curses.core.CursesWidgetHandle
import com.nexustools.genericui.curses.terminal.CursesInputEvent
import com.nexustools.genericui.curses.terminal.CursesScreenBuffer
import com.nexustools.genericui.geometry.Size
import com.nexustools.genericui.nativeimpl.shell.MenuBarNativeImpl

/**
 * Pure-text horizontal [MenuBarNativeImpl] supporting keyboard navigation (`Left`/`Right`/`Enter`/`Esc`)
 * and mouse-click menu opening.
 */
internal class CursesMenuBarNativeImpl(
    val component: MenuBar = MenuBar(),
    onTriggerRelayout: () -> Unit = {}
) : CursesBaseContainerNativeImpl<CursesWidgetHandle>(
    nativeWidget = CursesWidgetHandle("genericui:menubar", "navbar-nav"),
    componentClassPrefix = "navbar-nav",
    onTriggerRelayout = onTriggerRelayout
), MenuBarNativeImpl<CursesWidgetHandle> {

    private var activeMenuIndex: Int = -1
    private var menuOpen: Boolean = false

    init {
        nativeWidget.isFocusable = true
        nativeWidget.onMeasurePreferredSize = { availCols, _ ->
            var totalW = 0
            for (child in nativeWidget.children) {
                if (!child.isVisible) continue
                val label = child.titleText.ifEmpty { child.attributes["label"].orEmpty() }
                totalW += label.length + 3
            }
            Size(totalW.coerceIn(1, availCols.coerceAtLeast(1)), 1)
        }
        nativeWidget.onPaint = { buffer, x, y, w, _, focused ->
            paintMenuBar(buffer, x, y, w, focused)
        }
        nativeWidget.onKeyEvent = { ev ->
            val visibleMenus = nativeWidget.children.filter { it.isVisible }
            if (visibleMenus.isEmpty()) {
                false
            } else when (ev.key) {
                "ArrowRight", "Right" -> {
                    activeMenuIndex = ((activeMenuIndex + 1).coerceAtLeast(0)) % visibleMenus.size
                    syncMenuOpenStates(visibleMenus)
                    nativeWidget.invalidate()
                    true
                }
                "ArrowLeft", "Left" -> {
                    activeMenuIndex = if (activeMenuIndex <= 0) visibleMenus.lastIndex else activeMenuIndex - 1
                    syncMenuOpenStates(visibleMenus)
                    nativeWidget.invalidate()
                    true
                }
                "Enter", " " -> {
                    if (activeMenuIndex !in visibleMenus.indices) activeMenuIndex = 0
                    menuOpen = !menuOpen
                    syncMenuOpenStates(visibleMenus)
                    nativeWidget.invalidate()
                    true
                }
                "Escape" -> {
                    if (menuOpen) {
                        menuOpen = false
                        syncMenuOpenStates(visibleMenus)
                        nativeWidget.invalidate()
                        true
                    } else {
                        false
                    }
                }
                else -> {
                    if (menuOpen && activeMenuIndex in visibleMenus.indices) {
                        visibleMenus[activeMenuIndex].onKeyEvent?.invoke(ev) ?: false
                    } else {
                        false
                    }
                }
            }
        }
        nativeWidget.onMouseEvent = { ev, localX, localY ->
            if (ev.action == CursesInputEvent.MouseAction.PRESS && localY == 0) {
                val visibleMenus = nativeWidget.children.filter { it.isVisible }
                var curX = 1
                var handled = false
                for ((idx, menuHandle) in visibleMenus.withIndex()) {
                    val label = menuHandle.titleText.ifEmpty { menuHandle.attributes["label"].orEmpty() }
                    val itemW = label.length + 2
                    if (localX in curX until (curX + itemW)) {
                        activeMenuIndex = idx
                        menuOpen = true
                        syncMenuOpenStates(visibleMenus)
                        nativeWidget.invalidate()
                        handled = true
                        break
                    }
                    curX += itemW + 1
                }
                handled
            } else {
                false
            }
        }
    }

    private fun syncMenuOpenStates(visibleMenus: List<CursesWidgetHandle>) {
        visibleMenus.forEachIndexed { idx, child ->
            child.runtimeAttributes["isOpen"] = menuOpen && idx == activeMenuIndex
        }
    }

    private fun paintMenuBar(buffer: CursesScreenBuffer, x: Int, y: Int, w: Int, focused: Boolean) {
        if (w <= 0) return
        val barBg = CURSES_PANEL_BG
        val barFg = CURSES_DEFAULT_FG
        buffer.fillRect(x, y, w, 1, " ", barFg, barBg)

        var curX = x + 1
        val visibleMenus = nativeWidget.children.filter { it.isVisible }
        visibleMenus.forEachIndexed { idx, menuHandle ->
            val label = menuHandle.titleText.ifEmpty { menuHandle.attributes["label"].orEmpty() }.ifEmpty { "Menu" }
            val text = " $label "
            val isSelected = idx == activeMenuIndex && (focused || menuOpen)
            val avail = (x + w - curX).coerceAtLeast(0)
            if (avail > 0) {
                buffer.drawText(
                    x = curX,
                    y = y,
                    text = truncateTextToWidth(text, avail),
                    maxWidth = avail,
                    fg = if (isSelected) CURSES_FOCUS_FG else barFg,
                    bg = if (isSelected) CURSES_SELECTED_BG else barBg,
                    bold = isSelected
                )
            }
            menuHandle.cellX = curX
            menuHandle.cellY = y + 1
            if (menuOpen && idx == activeMenuIndex) {
                menuHandle.paintTree(buffer)
            }
            curX += text.length + 1
        }
    }
}
