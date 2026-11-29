package com.nexustools.genericui.curses.impl

import com.nexustools.genericui.component.layout.Container
import com.nexustools.genericui.curses.core.CursesBaseContainerNativeImpl
import com.nexustools.genericui.curses.core.CursesWidgetHandle
import com.nexustools.genericui.nativeimpl.layout.ContainerNativeImpl

/**
 * Pure-text Curses [ContainerNativeImpl].
 */
class CursesContainerNativeImpl(
    val component: Container = Container(),
    onTriggerRelayout: () -> Unit = {}
) : CursesBaseContainerNativeImpl<CursesWidgetHandle>(
    nativeWidget = CursesWidgetHandle(component.htmlTag, component.componentClassPrefix),
    componentClassPrefix = component.componentClassPrefix,
    onTriggerRelayout = onTriggerRelayout
), ContainerNativeImpl<CursesWidgetHandle> {

    constructor(classPrefix: String, tagName: String = "div", onTriggerRelayout: () -> Unit = {}) : this(
        Container(tagName, classPrefix),
        onTriggerRelayout
    )

    init {
        nativeWidget.isFocusable = false
        nativeWidget.onPaint = { buffer, x, y, w, h, _ ->
            val bg = resolveWidgetBackground(nativeWidget, -1)
            val fg = resolveWidgetForeground(nativeWidget, CURSES_DEFAULT_FG)
            if (bg >= 0) {
                buffer.fillRect(x, y, w, h, " ", fg, bg)
            }
        }
    }
}
