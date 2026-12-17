package com.nexustools.genericui.curses.impl

import com.nexustools.genericui.component.dock.DockHeaderAction
import com.nexustools.genericui.component.dock.DockPanel
import com.nexustools.genericui.curses.core.CursesBaseContainerNativeImpl
import com.nexustools.genericui.curses.core.CursesWidgetHandle
import com.nexustools.genericui.nativeimpl.dock.DockPanelNativeImpl
import com.nexustools.genericui.window.TitleBar

/**
 * Pure-text Curses [DockPanelNativeImpl] rendering a collapsible titled panel (`┌─ Title ─┐`).
 */
internal class CursesDockPanelNativeImpl(
    val component: DockPanel = DockPanel("panel"),
    onTriggerRelayout: () -> Unit = {}
) : CursesBaseContainerNativeImpl<CursesWidgetHandle>(
    nativeWidget = CursesWidgetHandle("genericui:dockpanel", "dock-panel"),
    componentClassPrefix = "dock-panel",
    onTriggerRelayout = onTriggerRelayout
), DockPanelNativeImpl<CursesWidgetHandle> {

    private var titleState: String = component.title
    private var iconState: String? = component.iconSvgOrPath
    private var collapsedState: Boolean = component.isCollapsed
    private var floatingState: Boolean = component.isFloating
    private var headerActionsState: List<DockHeaderAction> = component.headerActions.toList()
    private var titleBarState: TitleBar? = component.getTitleBar()
    private var onCollapsedChangedListener: ((Boolean) -> Unit)? = null

    init {
        nativeWidget.titleText = titleState
        nativeWidget.isFocusable = true
        nativeWidget.onPaint = { buffer, x, y, w, h, focused ->
            if (w >= 4 && h >= 2) {
                val marker = if (collapsedState) "[+]" else "[-]"
                val header = "$marker $titleState"
                if (collapsedState) {
                    buffer.drawText(x, y, truncateTextToWidth(header, w), w, fg = CURSES_ACCENT_FG, bg = CURSES_PANEL_BG, bold = focused)
                } else {
                    buffer.drawBox(x, y, w, h, title = header, fg = if (focused) CURSES_FOCUS_FG else CURSES_ACCENT_FG, bg = CURSES_DEFAULT_BG, doubleLine = false, focused = focused)
                }
            }
        }
        nativeWidget.onKeyEvent = { ev ->
            if (ev.key == "Enter" || ev.key == " ") {
                val next = !collapsedState
                setCollapsed(next)
                onCollapsedChangedListener?.invoke(next)
                true
            } else {
                false
            }
        }
    }

    override fun setTitle(title: String) {
        titleState = title
        nativeWidget.titleText = title
        nativeWidget.invalidate()
    }

    override fun getTitle(): String = titleState

    override fun setIcon(icon: String?) {
        iconState = icon
    }

    override fun setCollapsed(collapsed: Boolean) {
        collapsedState = collapsed
        requestRelayoutIfNeeded()
    }

    override fun isCollapsed(): Boolean = collapsedState

    override fun setOnCollapsedChanged(listener: ((Boolean) -> Unit)?) {
        onCollapsedChangedListener = listener
    }

    override fun setFloating(floating: Boolean) {
        floatingState = floating
        nativeWidget.invalidate()
    }

    override fun isFloating(): Boolean = floatingState

    override fun setHeaderActions(actions: List<DockHeaderAction>) {
        headerActionsState = actions.toList()
        nativeWidget.invalidate()
    }

    override fun getHeaderActions(): List<DockHeaderAction> = headerActionsState

    override fun applyTitleBarInstructions(titleBar: TitleBar?) {
        titleBarState = titleBar
        nativeWidget.invalidate()
    }

    override fun getTitleBarInstructions(): TitleBar? = titleBarState
}
