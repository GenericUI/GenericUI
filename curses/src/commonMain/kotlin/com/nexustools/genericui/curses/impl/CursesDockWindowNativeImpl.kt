package com.nexustools.genericui.curses.impl

import com.nexustools.genericui.component.dock.PanelWindow
import com.nexustools.genericui.curses.core.CursesBaseContainerNativeImpl
import com.nexustools.genericui.curses.core.CursesWidgetHandle
import com.nexustools.genericui.geometry.Rect
import com.nexustools.genericui.nativeimpl.dock.DockWindowNativeImpl
import com.nexustools.genericui.nativeimpl.shell.WindowNativeImpl

/**
 * Pure-text Curses [DockWindowNativeImpl] for floating tool-modal dock panel frames (`╔═ Title ═╗`).
 */
internal class CursesDockWindowNativeImpl(
    val component: PanelWindow = PanelWindow(),
    onTriggerRelayout: () -> Unit = {}
) : CursesBaseContainerNativeImpl<CursesWidgetHandle>(
    nativeWidget = CursesWidgetHandle("genericui:panelwindow", "dock-window"),
    componentClassPrefix = "dock-window",
    onTriggerRelayout = onTriggerRelayout
), DockWindowNativeImpl<CursesWidgetHandle> {

    private var titleState: String = component.getTitle()
    private var windowBoundsState: Rect = component.initialBounds
    private var ownerWindowImpl: WindowNativeImpl<*>? = null
    private var onCloseRequestedListener: (() -> Unit)? = null

    init {
        nativeWidget.titleText = titleState
        nativeWidget.isFocusable = true
        nativeWidget.zIndex = 50
        nativeWidget.onPaint = { buffer, x, y, w, h, focused ->
            if (w >= 4 && h >= 3) {
                buffer.fillRect(x, y, w, h, " ", CURSES_DEFAULT_FG, CURSES_PANEL_BG)
                buffer.drawBox(x, y, w, h, title = titleState, fg = CURSES_FOCUS_FG, bg = CURSES_PANEL_BG, doubleLine = true, focused = focused)
            }
        }
        nativeWidget.onKeyEvent = { ev ->
            if (ev.key == "Escape") {
                onCloseRequestedListener?.invoke()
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

    override fun setWindowBounds(bounds: Rect) {
        windowBoundsState = bounds
        nativeWidget.explicitWidthPx = bounds.width
        nativeWidget.explicitHeightPx = bounds.height
        requestRelayoutIfNeeded()
    }

    override fun showDockWindow() {
        nativeWidget.isVisible = true
        requestRelayoutIfNeeded()
    }

    override fun hideDockWindow() {
        nativeWidget.isVisible = false
        requestRelayoutIfNeeded()
    }

    override fun setOnDockWindowCloseRequested(listener: (() -> Unit)?) {
        onCloseRequestedListener = listener
    }

    override fun attachToOwnerWindow(ownerWindow: WindowNativeImpl<*>?) {
        ownerWindowImpl = ownerWindow
    }

    override fun bringToFront() {
        nativeWidget.zIndex += 1
        nativeWidget.invalidate()
    }
}
