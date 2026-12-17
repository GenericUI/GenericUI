package com.nexustools.genericui.curses.impl

import com.nexustools.genericui.component.tabs.TabBarStyle
import com.nexustools.genericui.component.tabs.TabContainer
import com.nexustools.genericui.component.tabs.TabPosition
import com.nexustools.genericui.core.NativeImpl
import com.nexustools.genericui.curses.core.CursesBaseContainerNativeImpl
import com.nexustools.genericui.curses.core.CursesWidgetHandle
import com.nexustools.genericui.curses.terminal.CursesInputEvent
import com.nexustools.genericui.curses.terminal.CursesScreenBuffer
import com.nexustools.genericui.nativeimpl.tabs.TabContainerNativeImpl
import com.nexustools.genericui.nativeimpl.tabs.TabNativeImpl

/**
 * Pure-text Curses [TabContainerNativeImpl] rendering `┌ Tab 1 ┐  Tab 2 ` strip (top or bottom)
 * with keyboard (`Left`/`Right`) and mouse tab switching.
 */
internal class CursesTabContainerNativeImpl(
    val component: TabContainer = TabContainer(),
    onTriggerRelayout: () -> Unit = {}
) : CursesBaseContainerNativeImpl<CursesWidgetHandle>(
    nativeWidget = CursesWidgetHandle("genericui:tabcontainer", "nav-tabs"),
    componentClassPrefix = "nav-tabs",
    onTriggerRelayout = onTriggerRelayout
), TabContainerNativeImpl<CursesWidgetHandle> {

    private data class TabSlot(
        var tabImpl: CursesTabNativeImpl?,
        var title: String,
        var contentHandle: CursesWidgetHandle?,
        val isButtonTab: Boolean = false
    )

    private val tabSlots = mutableListOf<TabSlot>()
    private var selectedIndexState: Int = component.selectedIndex
    private var tabPositionState: TabPosition = component.tabPosition
    private var tabBarStyleState: TabBarStyle = component.tabBarStyle
    private var fullWidthState: Boolean = component.fullWidthTabs
    private var onTabSelectedListener: ((Int) -> Unit)? = null
    private var onTabCloseRequestedListener: ((Int) -> Boolean)? = null

    init {
        nativeWidget.isFocusable = true
        nativeWidget.onPaint = { buffer, x, y, w, h, focused ->
            paintTabs(buffer, x, y, w, h, focused)
        }
        nativeWidget.onKeyEvent = { ev ->
            if (tabSlots.isEmpty()) {
                false
            } else when (ev.key) {
                "ArrowRight", "Right" -> {
                    selectTabFromUser((selectedIndexState + 1) % tabSlots.size)
                    true
                }
                "ArrowLeft", "Left" -> {
                    selectTabFromUser(if (selectedIndexState <= 0) tabSlots.lastIndex else selectedIndexState - 1)
                    true
                }
                else -> false
            }
        }
        nativeWidget.onMouseEvent = { ev, localX, localY ->
            if (ev.action != CursesInputEvent.MouseAction.PRESS || tabSlots.isEmpty()) {
                false
            } else {
                val barRow = if (tabPositionState == TabPosition.BOTTOM) nativeWidget.cellH - 1 else 0
                if (localY != barRow) {
                    false
                } else {
                    var curX = 1
                    var matched = false
                    for ((idx, slot) in tabSlots.withIndex()) {
                        val span = slotLabel(slot).length + 4
                        if (localX in curX until (curX + span)) {
                            selectTabFromUser(idx)
                            matched = true
                            break
                        }
                        curX += span + 1
                    }
                    matched
                }
            }
        }
    }

    private fun selectTabFromUser(index: Int) {
        if (index !in tabSlots.indices) return
        setSelectedTabIndex(index, false)
        onTabSelectedListener?.invoke(index)
    }

    private fun slotLabel(slot: TabSlot): String =
        slot.tabImpl?.formatTabHeaderLabel() ?: slot.title.ifBlank { "Tab" }

    private fun paintTabs(buffer: CursesScreenBuffer, x: Int, y: Int, w: Int, h: Int, focused: Boolean) {
        if (w < 4 || h < 3) return
        val bg = resolveWidgetBackground(nativeWidget, CURSES_DEFAULT_BG)
        val bottomTabs = tabPositionState == TabPosition.BOTTOM
        val stripY = if (bottomTabs) y + h - 1 else y
        val contentBoxY = if (bottomTabs) y else y + 1
        val contentBoxH = (h - 1).coerceAtLeast(2)

        buffer.drawBox(
            x = x,
            y = contentBoxY,
            w = w,
            h = contentBoxH,
            title = null,
            fg = if (focused) CURSES_FOCUS_FG else CURSES_ACCENT_FG,
            bg = bg,
            doubleLine = false,
            focused = focused
        )

        var curX = x + 1
        tabSlots.forEachIndexed { idx, slot ->
            val tabImpl = slot.tabImpl
            val customHandle = tabImpl?.customHeaderImpl?.nativeWidget as? CursesWidgetHandle
            val label = slotLabel(slot)
            val isActive = idx == selectedIndexState
            val avail = (x + w - 1 - curX).coerceAtLeast(0)
            if (avail > 0) {
                val activeFg = if (tabImpl != null && !tabImpl.tintImageToThemeState && tabImpl.nativeWidget.fgColorRgb >= 0) {
                    tabImpl.nativeWidget.fgColorRgb
                } else if (isActive) {
                    CURSES_FOCUS_FG
                } else {
                    CURSES_MUTED_FG
                }
                if (isActive && !bottomTabs) {
                    val tabText = "\u250C $label \u2510"
                    val drawnW = tabText.length.coerceAtMost(avail)
                    buffer.drawText(curX, stripY, truncateTextToWidth(tabText, avail), avail, fg = activeFg, bg = CURSES_PANEL_BG, bold = true)
                    customHandle?.let { ch ->
                        ch.cellX = (curX + 2).coerceAtMost(curX + drawnW)
                        ch.cellY = stripY
                        ch.cellW = (drawnW - 4).coerceAtLeast(0)
                        ch.cellH = 1
                    }
                    curX += tabText.length + 1
                } else {
                    val tabText = if (isActive) "[$label]" else " $label "
                    val drawnW = tabText.length.coerceAtMost(avail)
                    buffer.drawText(curX, stripY, truncateTextToWidth(tabText, avail), avail, fg = activeFg, bg = bg, bold = isActive)
                    customHandle?.let { ch ->
                        ch.cellX = (curX + 1).coerceAtMost(curX + drawnW)
                        ch.cellY = stripY
                        ch.cellW = (drawnW - 2).coerceAtLeast(0)
                        ch.cellH = 1
                    }
                    curX += tabText.length + 1
                }
            }
        }

        val activeContent = tabSlots.getOrNull(selectedIndexState)?.contentHandle
        if (activeContent != null && activeContent.isVisible) {
            activeContent.cellX = x + 1
            activeContent.cellY = contentBoxY + 1
            activeContent.cellW = (w - 2).coerceAtLeast(0)
            activeContent.cellH = (contentBoxH - 2).coerceAtLeast(0)
            activeContent.paintTree(buffer)
        }
    }

    override fun addTabNative(tabImpl: TabNativeImpl<*>, contentImpl: NativeImpl<*>, index: Int) {
        val cTab = tabImpl as? CursesTabNativeImpl
        val cHandle = contentImpl.nativeWidget as? CursesWidgetHandle
        val slot = TabSlot(cTab, cTab?.titleState.orEmpty(), cHandle)
        if (index in 0..tabSlots.size) tabSlots.add(index, slot) else tabSlots.add(slot)
        requestRelayoutIfNeeded()
    }

    override fun addButtonTabNative(tabImpl: TabNativeImpl<*>, index: Int) {
        val cTab = tabImpl as? CursesTabNativeImpl
        val slot = TabSlot(cTab, cTab?.titleState.orEmpty(), null, isButtonTab = true)
        if (index in 0..tabSlots.size) tabSlots.add(index, slot) else tabSlots.add(slot)
        requestRelayoutIfNeeded()
    }

    override fun addTabNative(title: String, contentImpl: NativeImpl<*>, index: Int) {
        val cHandle = contentImpl.nativeWidget as? CursesWidgetHandle
        val slot = TabSlot(null, title, cHandle)
        if (index in 0..tabSlots.size) tabSlots.add(index, slot) else tabSlots.add(slot)
        requestRelayoutIfNeeded()
    }

    override fun updateTabNative(index: Int, tabImpl: TabNativeImpl<*>) {
        val cTab = tabImpl as? CursesTabNativeImpl
        if (index in tabSlots.indices && cTab != null) {
            tabSlots[index].tabImpl = cTab
            tabSlots[index].title = cTab.titleState
            nativeWidget.invalidate()
        }
    }

    override fun removeTabNative(index: Int) {
        if (index in tabSlots.indices) {
            tabSlots.removeAt(index)
            selectedIndexState = selectedIndexState.coerceIn(0, (tabSlots.size - 1).coerceAtLeast(0))
            requestRelayoutIfNeeded()
        }
    }

    override fun setTabTitleNative(index: Int, title: String) {
        if (index in tabSlots.indices) {
            tabSlots[index].title = title
            nativeWidget.invalidate()
        }
    }

    override fun setTabPositionNative(position: TabPosition) {
        tabPositionState = position
        nativeWidget.invalidate()
    }

    override fun setTabBarStyleNative(style: TabBarStyle) {
        tabBarStyleState = style
        nativeWidget.invalidate()
    }

    override fun setFullWidthTabsNative(fullWidth: Boolean) {
        fullWidthState = fullWidth
        nativeWidget.invalidate()
    }

    override fun setSelectedTabIndex(index: Int, fadeTransition: Boolean) {
        if (tabSlots.isEmpty()) {
            selectedIndexState = 0
            return
        }
        selectedIndexState = index.coerceIn(0, tabSlots.lastIndex)
        tabSlots.forEachIndexed { idx, slot ->
            slot.tabImpl?.setSelectedNative(idx == selectedIndexState)
        }
        nativeWidget.invalidate()
    }

    override fun getSelectedTabIndex(): Int = selectedIndexState

    override fun setOnTabSelected(listener: ((Int) -> Unit)?) {
        onTabSelectedListener = listener
    }

    override fun setOnTabCloseRequested(listener: ((Int) -> Boolean)?) {
        onTabCloseRequestedListener = listener
    }
}
