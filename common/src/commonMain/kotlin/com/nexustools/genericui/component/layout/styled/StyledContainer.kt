package com.nexustools.genericui.component.layout.styled

import com.nexustools.genericui.component.layout.Container
import com.nexustools.genericui.component.shell.Application
import com.nexustools.genericui.core.NativeFactory
import com.nexustools.genericui.enums.ui.ThemeMode
import com.nexustools.genericui.nativeimpl.layout.StyledContainerNativeImpl
import com.nexustools.genericui.style.css.ComputedStyle
import com.nexustools.genericui.style.css.StyledVisualSpec
import com.nexustools.genericui.style.mapper.BootstrapStyleSnapshot
import com.nexustools.genericui.style.policy.AestheticStylePolicy

/**
 * Cross-platform styled container (`<genericui:styled-container>`) that renders consistent
 * backgrounds, borders, padding, opacity, backdrop filters, and box shadows across all backends
 * driven by canonical [style], [bootstrap], and stylesheet cascade.
 */
open class StyledContainer(
    classPrefix: String = "styled-container",
    tagName: String = "genericui:styled-container"
) : Container(tagName, classPrefix) {

    override val acceptsTypographyComponentStyles: Boolean
        get() = true

    override val acceptsAestheticSkinComponentStyles: Boolean
        get() = true

    /**
     * Resolves the static [StyledVisualSpec] for this container (ignoring `:hover` / `:focus` pseudo-states).
     */
    fun resolveVisualSpec(): StyledVisualSpec {
        val isDark = Application.current?.getResolvedTheme() != ThemeMode.LIGHT
        val snapshot = bootstrap.applyToSnapshot(BootstrapStyleSnapshot(componentPrefix = componentClassPrefix))
        val effRaw = StyledVisualSpec.fromComponentAndComputed(
            componentStyle = style,
            computedStyle = resolveEffectiveStyle(),
            snapshot = snapshot,
            darkTheme = isDark
        )
        val raw = if (transitionController.hasActiveSoftwareTransition("opacity")) {
            effRaw.copy(opacity = transitionController.currentFrameState.opacity.coerceIn(0f, 1f))
        } else {
            effRaw
        }
        return if (AestheticStylePolicy.isStyledContainerOnly(this)) raw else raw.withoutBackdropFilter()
    }

    private var lastSyncedVisualSpec: StyledVisualSpec? = null

    protected fun syncVisualsToNative() {
        if (typedNative<StyledContainerNativeImpl<*>>() == null) return
        val spec = resolveVisualSpec()
        if (spec == lastSyncedVisualSpec) return
        lastSyncedVisualSpec = spec
        runOnNativeUi { native ->
            (native as? StyledContainerNativeImpl<*>)?.setStyledVisuals(spec)
        }
    }

    internal override fun onComputedStyleChanged(previous: ComputedStyle?, current: ComputedStyle) {
        super.onComputedStyleChanged(previous, current)
        syncVisualsToNative()
    }

    internal override fun onComponentOpacityChanged() {
        syncVisualsToNative()
    }

    internal override fun onComponentEnabledChanged(enabled: Boolean) {
        syncVisualsToNative()
    }

    internal override fun onAfterBootstrapChanged() {
        super.onAfterBootstrapChanged()
        syncVisualsToNative()
    }

    override fun onThemeChanged() {
        super.onThemeChanged()
        syncVisualsToNative()
    }

    protected override fun createNativeImpl(factory: NativeFactory): StyledContainerNativeImpl<*> =
        factory.createStyledContainer(componentClassPrefix, htmlTag)

    override fun syncStateToNative() {
        lastSyncedVisualSpec = null
        super.syncStateToNative()
        syncVisualsToNative()
    }
}
