package com.nexustools.genericui.curses.impl

import com.nexustools.genericui.component.layout.Container
import com.nexustools.genericui.curses.core.CursesBaseContainerNativeImpl
import com.nexustools.genericui.curses.core.CursesWidgetHandle
import com.nexustools.genericui.nativeimpl.layout.ContainerNativeImpl

/**
 * Pure-text Curses [ContainerNativeImpl].
 */
internal class CursesContainerNativeImpl(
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
            val semantic = resolveSemanticSurface(darkMode = true)
            val customBg = resolveWidgetBackground(nativeWidget, -1)
            val customFg = resolveWidgetForeground(nativeWidget, -1)
            val bg = if (customBg >= 0) customBg else (semantic?.backgroundColor?.toCursesColor() ?: -1)
            val fg = if (customFg >= 0) customFg else (semantic?.textColor?.toCursesColor()?.takeIf { it >= 0 } ?: CURSES_DEFAULT_FG)
            if (bg >= 0) {
                buffer.fillRect(x, y, w, h, " ", fg, bg)
            }
        }
    }
}
