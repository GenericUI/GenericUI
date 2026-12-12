package com.nexustools.genericui.component.surface.styled

import com.nexustools.genericui.component.shell.Application
import com.nexustools.genericui.core.AbstractComponent
import com.nexustools.genericui.core.NativeFactory
import com.nexustools.genericui.enums.ui.ThemeMode
import com.nexustools.genericui.nativeimpl.surface.StyledComponentNativeImpl
import com.nexustools.genericui.style.css.ComputedStyle
import com.nexustools.genericui.style.css.StyledVisualSpec
import com.nexustools.genericui.style.mapper.BootstrapStyleSnapshot

/**
 * Non-container, non-button cross-platform CSS-styled visual leaf (`<genericui:styled-component>`),
 * driven uniformly by `style.scss` / `theme.scss` and resolved [StyledVisualSpec] state overrides
 * (`:hover`, `:focus`, `:active`, `:disabled`), supporting `opacity`, `pointer-events`, `cursor`,
 * `z-index`, and [com.nexustools.genericui.style.css.CssTransform].
 */
open class StyledComponent(
    classPrefix: String = DEFAULT_CLASS_PREFIX,
    tagName: String = DEFAULT_TAG_NAME
) : AbstractComponent(classPrefix, tagName) {

    init {
        if (classPrefix.isNotBlank() && classPrefix != DEFAULT_CLASS_PREFIX) {
            addClass(classPrefix)
        }
    }

    override val acceptsTypographyComponentStyles: Boolean
        get() = true

    override val acceptsAestheticSkinComponentStyles: Boolean
        get() = true

    internal override fun canAcceptFocusForIsFocused(): Boolean = inheritedFocusableState

    internal override fun updateInheritedFocusable(ancestorAllowsFocus: Boolean) {
        super.updateInheritedFocusable(ancestorAllowsFocus)
        if (!ancestorAllowsFocus && isFocused) {
            clearFocusedFromAncestorSuppression()
            syncVisualsToNative()
        }
    }

    fun resolveBaseVisualSpec(): StyledVisualSpec {
        val isDark = Application.current?.getResolvedTheme() != ThemeMode.LIGHT
        val snapshot = bootstrap.applyToSnapshot(BootstrapStyleSnapshot(componentPrefix = componentClassPrefix))
        return StyledVisualSpec.fromComponentAndComputed(
            componentStyle = style,
            computedStyle = computedStyle,
            snapshot = snapshot,
            darkTheme = isDark
        )
    }

    fun resolveHoverVisualSpec(): StyledVisualSpec? =
        StyledVisualSpec.fromComputedStyle(computedStyle?.hoverStyle)

    fun resolveFocusVisualSpec(): StyledVisualSpec? =
        StyledVisualSpec.fromComputedStyle(computedStyle?.focusStyle)

    fun resolveActiveVisualSpec(): StyledVisualSpec? =
        StyledVisualSpec.fromComputedStyle(computedStyle?.activeStyle)

    fun resolveDisabledVisualSpec(): StyledVisualSpec? =
        StyledVisualSpec.fromComputedStyle(computedStyle?.disabledStyle)

    /**
     * Resolves the effective [StyledVisualSpec] for the current interactive state
     * ([isHovered], [isFocused], [isActivePressed], [isEnabled]).
     */
    fun resolveCurrentVisualSpec(): StyledVisualSpec {
        var resolved = resolveBaseVisualSpec()
        if (!isEnabled) {
            return resolved.mergeWith(resolveDisabledVisualSpec())
        }
        if (isFocused) {
            resolved = resolved.mergeWith(resolveFocusVisualSpec())
        }
        if (isHovered) {
            resolved = resolved.mergeWith(resolveHoverVisualSpec())
        }
        if (isActivePressed) {
            resolved = resolved.mergeWith(resolveActiveVisualSpec())
        }
        return resolved
    }

    private var visualsSyncedForImpl: StyledComponentNativeImpl<*>? = null
    private var lastSyncedBaseVisuals: StyledVisualSpec? = null
    private var lastSyncedHoverVisuals: StyledVisualSpec? = null
    private var lastSyncedFocusVisuals: StyledVisualSpec? = null
    private var lastSyncedActiveVisuals: StyledVisualSpec? = null
    private var lastSyncedDisabledVisuals: StyledVisualSpec? = null

    protected fun syncVisualsToNative() {
        val impl = typedNative<StyledComponentNativeImpl<*>>() ?: return
        val forceAll = visualsSyncedForImpl !== impl
        val base = resolveBaseVisualSpec()
        val hover = resolveHoverVisualSpec()
        val focus = resolveFocusVisualSpec()
        val active = resolveActiveVisualSpec()
        val disabled = resolveDisabledVisualSpec()
        val updateBase = forceAll || base != lastSyncedBaseVisuals
        val updateHover = forceAll || hover != lastSyncedHoverVisuals
        val updateFocus = forceAll || focus != lastSyncedFocusVisuals
        val updateActive = forceAll || active != lastSyncedActiveVisuals
        val updateDisabled = forceAll || disabled != lastSyncedDisabledVisuals
        if (!updateBase && !updateHover && !updateFocus && !updateActive && !updateDisabled) {
            return
        }
        lastSyncedBaseVisuals = base
        lastSyncedHoverVisuals = hover
        lastSyncedFocusVisuals = focus
        lastSyncedActiveVisuals = active
        lastSyncedDisabledVisuals = disabled
        visualsSyncedForImpl = impl
        runOnNativeUi { native ->
            val styledImpl = native as? StyledComponentNativeImpl<*> ?: return@runOnNativeUi
            if (updateBase) styledImpl.setStyledVisuals(base)
            if (updateHover) styledImpl.setHoverVisuals(hover)
            if (updateFocus) styledImpl.setFocusVisuals(focus)
            if (updateActive) styledImpl.setActiveVisuals(active)
            if (updateDisabled) styledImpl.setDisabledVisuals(disabled)
        }
    }

    internal override fun onComputedStyleChanged(previous: ComputedStyle?, current: ComputedStyle) {
        syncVisualsToNative()
    }

    internal override fun onComponentOpacityChanged() {
        syncVisualsToNative()
    }

    internal override fun onComponentEnabledChanged(enabled: Boolean) {
        syncVisualsToNative()
    }

    internal override fun onAfterBootstrapChanged() {
        syncVisualsToNative()
    }

    override fun onThemeChanged() {
        super.onThemeChanged()
        syncVisualsToNative()
    }

    protected override fun createNativeImpl(factory: NativeFactory): StyledComponentNativeImpl<*> =
        factory.createStyledComponent(componentClassPrefix, htmlTag)

    override fun syncStateToNative() {
        visualsSyncedForImpl = null
        super.syncStateToNative()
        syncVisualsToNative()
    }

    companion object {
        const val DEFAULT_CLASS_PREFIX: String = "styled-component"
        const val DEFAULT_TAG_NAME: String = "genericui:styled-component"
    }
}
