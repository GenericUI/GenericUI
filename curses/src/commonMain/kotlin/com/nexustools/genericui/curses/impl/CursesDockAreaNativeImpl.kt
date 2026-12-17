package com.nexustools.genericui.curses.impl

import com.nexustools.genericui.component.dock.DockArea
import com.nexustools.genericui.curses.core.CursesBaseContainerNativeImpl
import com.nexustools.genericui.curses.core.CursesWidgetHandle
import com.nexustools.genericui.enums.dock.DockPosition
import com.nexustools.genericui.nativeimpl.dock.DockAreaNativeImpl

/**
 * Pure-text Curses [DockAreaNativeImpl] managing a collapsible dock region at [DockPosition].
 */
internal class CursesDockAreaNativeImpl(
    val component: DockArea = DockArea(DockPosition.RIGHT),
    onTriggerRelayout: () -> Unit = {}
) : CursesBaseContainerNativeImpl<CursesWidgetHandle>(
    nativeWidget = CursesWidgetHandle("genericui:dockarea", "dock-area"),
    componentClassPrefix = "dock-area",
    onTriggerRelayout = onTriggerRelayout
), DockAreaNativeImpl<CursesWidgetHandle> {

    private var positionState: DockPosition = component.position
    private var collapsedState: Boolean = component.isCollapsed

    init {
        nativeWidget.isFocusable = false
        nativeWidget.onPaint = { buffer, x, y, w, h, focused ->
            if (w >= 2 && h >= 2) {
                buffer.drawBox(x, y, w, h, title = if (collapsedState) positionState.name else null, fg = CURSES_MUTED_FG, bg = CURSES_DEFAULT_BG, doubleLine = false, focused = focused)
            }
        }
    }

    override fun setPosition(position: DockPosition) {
        positionState = position
        nativeWidget.attributes["position"] = position.name
        requestRelayoutIfNeeded()
    }

    override fun setCollapsed(collapsed: Boolean) {
        collapsedState = collapsed
        nativeWidget.isVisible = !collapsed
        requestRelayoutIfNeeded()
    }

    override fun isCollapsed(): Boolean = collapsedState
}
