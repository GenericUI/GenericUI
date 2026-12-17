package com.nexustools.genericui.curses.impl

import com.nexustools.genericui.component.layout.styled.StyledContainer
import com.nexustools.genericui.curses.core.CursesBaseContainerNativeImpl
import com.nexustools.genericui.curses.core.CursesWidgetHandle
import com.nexustools.genericui.nativeimpl.layout.StyledContainerNativeImpl
import com.nexustools.genericui.style.css.StyledVisualSpec

/**
 * Pure-text Curses [StyledContainerNativeImpl] translating [StyledVisualSpec] background and border
 * attributes into terminal cells and box-drawing borders.
 */
internal class CursesStyledContainerNativeImpl(
    val component: StyledContainer = StyledContainer(),
    onTriggerRelayout: () -> Unit = {}
) : CursesBaseContainerNativeImpl<CursesWidgetHandle>(
    nativeWidget = CursesWidgetHandle(component.htmlTag, component.componentClassPrefix),
    componentClassPrefix = component.componentClassPrefix,
    onTriggerRelayout = onTriggerRelayout
), StyledContainerNativeImpl<CursesWidgetHandle> {

    constructor(classPrefix: String, tagName: String = "genericui:styled-container", onTriggerRelayout: () -> Unit = {}) : this(
        StyledContainer(classPrefix, tagName),
        onTriggerRelayout
    )

    private var visualsState: StyledVisualSpec = StyledVisualSpec()

    init {
        nativeWidget.isFocusable = false
        nativeWidget.onPaint = { buffer, x, y, w, h, _ ->
            paintStyledVisualsBox(buffer, x, y, w, h, visualsState, focused = false)
        }
    }

    override fun setStyledVisuals(visuals: StyledVisualSpec) {
        visualsState = visuals
        nativeWidget.invalidate()
    }

    override fun getStyledVisuals(): StyledVisualSpec = visualsState
}
