package com.nexustools.genericui.component.form.styled

import com.nexustools.genericui.component.form.ITextField
import com.nexustools.genericui.component.form.TextField
import com.nexustools.genericui.component.shell.Application
import com.nexustools.genericui.core.NativeFactory
import com.nexustools.genericui.enums.ui.ThemeMode
import com.nexustools.genericui.nativeimpl.form.StyledTextInputNativeImpl
import com.nexustools.genericui.style.css.ComputedStyle
import com.nexustools.genericui.style.css.StyledVisualSpec
import com.nexustools.genericui.style.mapper.BootstrapStyleSnapshot
import com.nexustools.genericui.style.theme.SystemThemeDetector

/**
 * Cross-platform styled single-line (or multi-line) text input extending [TextField] with consistent
 * support across all backends driven by canonical [style], [bootstrap], and stylesheet `:hover` /
 * `:focus` / `:active` / `:disabled` pseudo-state rules.
 */
open class StyledTextField(
    value: String = "",
    placeholder: String = "",
    multilineMode: Boolean = false,
    passwordMode: Boolean = false,
    label: String? = null,
    private val styledClassPrefix: String = if (multilineMode) DEFAULT_MULTILINE_CLASS_PREFIX else DEFAULT_CLASS_PREFIX
) : TextField(
    value = value,
    placeholder = placeholder,
    multilineMode = multilineMode,
    passwordMode = passwordMode,
    label = label,
    classPrefix = styledClassPrefix
), ITextField {

    override val acceptsTypographyComponentStyles: Boolean
        get() = true

    override val acceptsAestheticSkinComponentStyles: Boolean
        get() = true

    fun resolveBaseVisualSpec(): StyledVisualSpec {
        val effectiveTheme = Application.current?.getResolvedTheme() ?: SystemThemeDetector.detectSystemTheme()
        val isDark = effectiveTheme != ThemeMode.LIGHT
        val snapshot = bootstrap
            .applyToSnapshot(BootstrapStyleSnapshot(componentPrefix = componentClassPrefix))
            .copy(type = null, backgroundType = null, textColorType = null, borderType = null)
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
        if (isHovered) {
            resolved = resolved.mergeWith(resolveHoverVisualSpec())
        }
        if (isFocused) {
            resolved = resolved.mergeWith(resolveFocusVisualSpec())
        }
        if (isActivePressed) {
            resolved = resolved.mergeWith(resolveActiveVisualSpec())
        }
        return resolved
    }

    private var visualsSyncedForImpl: StyledTextInputNativeImpl<*>? = null
    private var lastSyncedBaseVisuals: StyledVisualSpec? = null
    private var lastSyncedHoverVisuals: StyledVisualSpec? = null
    private var lastSyncedFocusVisuals: StyledVisualSpec? = null
    private var lastSyncedActiveVisuals: StyledVisualSpec? = null
    private var lastSyncedDisabledVisuals: StyledVisualSpec? = null

    protected fun syncVisualsToNative() {
        val impl = typedNative<StyledTextInputNativeImpl<*>>() ?: return
        val forceAll = visualsSyncedForImpl !== impl
        val base = resolveBaseVisualSpec()
        if (forceAll || base != lastSyncedBaseVisuals) {
            lastSyncedBaseVisuals = base
            impl.setBaseVisuals(base)
        }
        val hover = resolveHoverVisualSpec()
        if (forceAll || hover != lastSyncedHoverVisuals) {
            lastSyncedHoverVisuals = hover
            impl.setHoverVisuals(hover)
        }
        val focus = resolveFocusVisualSpec()
        if (forceAll || focus != lastSyncedFocusVisuals) {
            lastSyncedFocusVisuals = focus
            impl.setFocusVisuals(focus)
        }
        val active = resolveActiveVisualSpec()
        if (forceAll || active != lastSyncedActiveVisuals) {
            lastSyncedActiveVisuals = active
            impl.setActiveVisuals(active)
        }
        val disabled = resolveDisabledVisualSpec()
        if (forceAll || disabled != lastSyncedDisabledVisuals) {
            lastSyncedDisabledVisuals = disabled
            impl.setDisabledVisuals(disabled)
        }
        visualsSyncedForImpl = impl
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

    internal override fun onComponentPaddingChanged() {
        syncVisualsToNative()
    }

    internal override fun onAfterBootstrapChanged() {
        syncVisualsToNative()
    }

    override fun onThemeChanged() {
        super.onThemeChanged()
        syncVisualsToNative()
    }

    protected override fun createNativeImpl(factory: NativeFactory): StyledTextInputNativeImpl<*> =
        factory.createStyledTextInput(multilineMode, styledClassPrefix)

    override fun syncStateToNative() {
        visualsSyncedForImpl = null
        super.syncStateToNative()
        syncVisualsToNative()
    }

    companion object {
        const val DEFAULT_CLASS_PREFIX: String = "styled-textfield"
        const val DEFAULT_MULTILINE_CLASS_PREFIX: String = "styled-textarea"
    }
}
