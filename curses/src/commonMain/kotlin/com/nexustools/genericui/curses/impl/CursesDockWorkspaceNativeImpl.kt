package com.nexustools.genericui.curses.impl

import com.nexustools.genericui.component.dock.DockWorkspace
import com.nexustools.genericui.core.NativeImpl
import com.nexustools.genericui.curses.core.CursesBaseContainerNativeImpl
import com.nexustools.genericui.curses.core.CursesWidgetHandle
import com.nexustools.genericui.enums.dock.DockPosition
import com.nexustools.genericui.nativeimpl.dock.DockAreaNativeImpl
import com.nexustools.genericui.nativeimpl.dock.DockWorkspaceNativeImpl

/**
 * Pure-text Curses [DockWorkspaceNativeImpl] coordinating `LEFT`, `RIGHT`, `TOP`, `BOTTOM`,
 * and central document slots across terminal columns and rows.
 */
internal class CursesDockWorkspaceNativeImpl(
    val component: DockWorkspace = DockWorkspace(),
    onTriggerRelayout: () -> Unit = {}
) : CursesBaseContainerNativeImpl<CursesWidgetHandle>(
    nativeWidget = CursesWidgetHandle("genericui:dockworkspace", "dock-workspace"),
    componentClassPrefix = "dock-workspace",
    onTriggerRelayout = onTriggerRelayout
), DockWorkspaceNativeImpl<CursesWidgetHandle> {

    private var centralHandle: CursesWidgetHandle? = null
    private val dockAreas = linkedMapOf<DockPosition, CursesWidgetHandle>()
    private var windowModeName: String = component.windowMode.name

    init {
        nativeWidget.isFocusable = false
        nativeWidget.onPaint = { buffer, x, y, w, h, _ ->
            if (w > 0 && h > 0) {
                buffer.fillRect(x, y, w, h, " ", CURSES_DEFAULT_FG, resolveWidgetBackground(nativeWidget, CURSES_DEFAULT_BG))
            }
        }
    }

    override fun setCentralDocumentNative(centralImpl: NativeImpl<*>?) {
        centralHandle = centralImpl?.nativeWidget as? CursesWidgetHandle
        requestRelayoutIfNeeded()
    }

    override fun attachDockAreaNative(position: DockPosition, areaImpl: DockAreaNativeImpl<*>) {
        val areaHandle = areaImpl.nativeWidget as? CursesWidgetHandle ?: return
        dockAreas[position] = areaHandle
        if (areaHandle !in nativeWidget.children) {
            nativeWidget.addChild(areaHandle)
        }
        requestRelayoutIfNeeded()
    }

    override fun setWindowModeNative(modeName: String) {
        windowModeName = modeName
        nativeWidget.attributes["windowMode"] = modeName
        requestRelayoutIfNeeded()
    }
}
