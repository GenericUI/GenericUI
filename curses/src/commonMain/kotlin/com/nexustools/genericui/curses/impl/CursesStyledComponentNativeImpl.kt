package com.nexustools.genericui.curses.impl

import com.nexustools.genericui.component.surface.styled.StyledComponent
import com.nexustools.genericui.curses.core.CursesBaseNativeImpl
import com.nexustools.genericui.curses.core.CursesSurfaceRenderHooks
import com.nexustools.genericui.curses.core.CursesWidgetHandle
import com.nexustools.genericui.nativeimpl.surface.StyledComponentNativeImpl
import com.nexustools.genericui.style.css.StyledVisualSpec
import com.nexustools.genericui.system.surface.SystemInteractiveSurfaceSpec

/**
 * Pure-text Curses [StyledComponentNativeImpl] supporting interactive `:hover` / `:focus` / `:active` /
 * `:disabled` [StyledVisualSpec] rendering, and delegating graphics-surface attachments
 * (`runtimeAttributes["systemInteractiveSurfaceSpec"]`) to [CursesSurfaceRenderHooks.renderInteractiveSurface].
 */
internal class CursesStyledComponentNativeImpl(
    val component: StyledComponent = StyledComponent(),
    onTriggerRelayout: () -> Unit = {}
) : CursesBaseNativeImpl<CursesWidgetHandle>(
    nativeWidget = CursesWidgetHandle(component.htmlTag, component.componentClassPrefix),
    componentClassPrefix = component.componentClassPrefix,
    onTriggerRelayout = onTriggerRelayout
), StyledComponentNativeImpl<CursesWidgetHandle> {

    constructor(classPrefix: String, tagName: String = "genericui:styled-component", onTriggerRelayout: () -> Unit = {}) : this(
        StyledComponent(classPrefix, tagName),
        onTriggerRelayout
    )

    private var baseVisuals: StyledVisualSpec = StyledVisualSpec()
    private var hoverVisuals: StyledVisualSpec? = null
    private var focusVisuals: StyledVisualSpec? = null
    private var activeVisuals: StyledVisualSpec? = null
    private var disabledVisuals: StyledVisualSpec? = null

    init {
        nativeWidget.onPaint = { buffer, x, y, w, h, focused ->
            val surfaceSpec = nativeWidget.runtimeAttributes["systemInteractiveSurfaceSpec"] as? SystemInteractiveSurfaceSpec
            val handled = if (surfaceSpec != null) {
                CursesSurfaceRenderHooks.renderInteractiveSurface?.invoke(
                    buffer, x, y, w, h, surfaceSpec, nativeWidget.onPostSurfaceRender
                ) == true
            } else {
                false
            }
            if (!handled) {
                paintStyledVisualsBox(buffer, x, y, w, h, resolveCurrentVisuals(), focused = focused)
            }
        }
    }

    override fun setStyledVisuals(visuals: StyledVisualSpec) {
        baseVisuals = visuals
        nativeWidget.invalidate()
    }

    override fun getStyledVisuals(): StyledVisualSpec = baseVisuals

    override fun setHoverVisuals(visuals: StyledVisualSpec?) {
        hoverVisuals = visuals
        nativeWidget.invalidate()
    }

    override fun getHoverVisuals(): StyledVisualSpec? = hoverVisuals

    override fun setFocusVisuals(visuals: StyledVisualSpec?) {
        focusVisuals = visuals
        nativeWidget.invalidate()
    }

    override fun getFocusVisuals(): StyledVisualSpec? = focusVisuals

    override fun setActiveVisuals(visuals: StyledVisualSpec?) {
        activeVisuals = visuals
        nativeWidget.invalidate()
    }

    override fun getActiveVisuals(): StyledVisualSpec? = activeVisuals

    override fun setDisabledVisuals(visuals: StyledVisualSpec?) {
        disabledVisuals = visuals
        nativeWidget.invalidate()
    }

    override fun getDisabledVisuals(): StyledVisualSpec? = disabledVisuals
}
