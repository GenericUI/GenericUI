package com.nexustools.genericui.curses.impl

import com.nexustools.genericui.component.dock.DockGroup
import com.nexustools.genericui.curses.core.CursesBaseContainerNativeImpl
import com.nexustools.genericui.curses.core.CursesWidgetHandle
import com.nexustools.genericui.enums.dock.DockGroupMode
import com.nexustools.genericui.nativeimpl.dock.DockGroupNativeImpl

/**
 * Pure-text Curses [DockGroupNativeImpl] displaying grouped dock panels as tabs, accordion, or splits.
 */
internal class CursesDockGroupNativeImpl(
    val component: DockGroup = DockGroup(),
    onTriggerRelayout: () -> Unit = {}
) : CursesBaseContainerNativeImpl<CursesWidgetHandle>(
    nativeWidget = CursesWidgetHandle("genericui:dockgroup", "dock-group"),
    componentClassPrefix = "dock-group",
    onTriggerRelayout = onTriggerRelayout
), DockGroupNativeImpl<CursesWidgetHandle> {

    private var groupModeState: DockGroupMode = component.mode
    private var activePanelIndexState: Int = component.activePanelIndex

    init {
        nativeWidget.isFocusable = true
        nativeWidget.onPaint = { buffer, x, y, w, h, focused ->
            if (groupModeState == DockGroupMode.TABS && w >= 4 && h >= 2 && nativeWidget.children.isNotEmpty()) {
                var curX = x + 1
                nativeWidget.children.forEachIndexed { idx, panelHandle ->
                    val title = panelHandle.titleText.ifBlank { "Panel" }
                    val isActive = idx == activePanelIndexState
                    val lbl = if (isActive) "[$title]" else " $title "
                    val avail = (x + w - curX).coerceAtLeast(0)
                    if (avail > 0) {
                        buffer.drawText(curX, y, truncateTextToWidth(lbl, avail), avail, fg = if (isActive) CURSES_FOCUS_FG else CURSES_MUTED_FG, bg = CURSES_PANEL_BG, bold = isActive && focused)
                        curX += lbl.length + 1
                    }
                    panelHandle.isVisible = isActive
                }
            }
        }
        nativeWidget.onKeyEvent = { ev ->
            val count = nativeWidget.children.size
            if (count == 0) {
                false
            } else when (ev.key) {
                "ArrowRight", "Right" -> {
                    setActivePanelIndex((activePanelIndexState + 1) % count)
                    true
                }
                "ArrowLeft", "Left" -> {
                    setActivePanelIndex(if (activePanelIndexState <= 0) count - 1 else activePanelIndexState - 1)
                    true
                }
                else -> false
            }
        }
    }

    override fun setGroupMode(mode: DockGroupMode) {
        groupModeState = mode
        requestRelayoutIfNeeded()
    }

    override fun getGroupMode(): DockGroupMode = groupModeState

    override fun setActivePanelIndex(index: Int) {
        activePanelIndexState = index.coerceAtLeast(0)
        nativeWidget.invalidate()
    }

    override fun getActivePanelIndex(): Int = activePanelIndexState
}
