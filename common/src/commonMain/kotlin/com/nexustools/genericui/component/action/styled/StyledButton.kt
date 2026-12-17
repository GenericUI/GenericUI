package com.nexustools.genericui.component.action.styled

import com.nexustools.genericui.component.action.Button
import com.nexustools.genericui.component.action.IButton
import com.nexustools.genericui.component.media.Image
import com.nexustools.genericui.component.shell.Application
import com.nexustools.genericui.core.AbstractComponent
import com.nexustools.genericui.core.NativeFactory
import com.nexustools.genericui.enums.bootstrap.BootstrapSize
import com.nexustools.genericui.enums.bootstrap.BootstrapType
import com.nexustools.genericui.enums.ui.ThemeMode
import com.nexustools.genericui.nativeimpl.action.StyledButtonNativeImpl
import com.nexustools.genericui.resources.ResourceID
import com.nexustools.genericui.resources.ResourceResolver
import com.nexustools.genericui.resources.ResourceType
import com.nexustools.genericui.style.color.RgbaColor
import com.nexustools.genericui.style.css.ComputedStyle
import com.nexustools.genericui.style.css.StyledVisualSpec
import com.nexustools.genericui.style.mapper.BootstrapStyleSnapshot
import com.nexustools.genericui.style.theme.SystemThemeDetector

/**
 * Cross-platform styled button (`<button class="styled-btn">`) extending [Button] with consistent
 * support across all backends driven by [style], [bootstrap], and stylesheet `:hover` / `:focus` /
 * `:active` / `:disabled` pseudo-state rules.
 */
open class StyledButton(
    text: String = "",
    icon: String? = null,
    type: BootstrapType? = BootstrapType.NONE,
    size: BootstrapSize = BootstrapSize.MD,
    outline: Boolean = false,
    private val styledClassPrefix: String = "styled-btn"
) : Button(
    text = text,
    icon = icon,
    type = type,
    size = size,
    outline = outline,
    classPrefix = styledClassPrefix
), IButton {

    override val acceptsTypographyComponentStyles: Boolean
        get() = true

    override val acceptsAestheticSkinComponentStyles: Boolean
        get() = true

    constructor(
        text: String,
        type: BootstrapType?,
        size: BootstrapSize = BootstrapSize.MD,
        outline: Boolean = false,
        classPrefix: String = "styled-btn"
    ) : this(
        text = text,
        icon = null,
        type = type,
        size = size,
        outline = outline,
        styledClassPrefix = classPrefix
    )

    constructor(
        image: Image,
        text: String = "",
        type: BootstrapType? = BootstrapType.NONE,
        size: BootstrapSize = BootstrapSize.MD,
        outline: Boolean = false,
        classPrefix: String = "styled-btn"
    ) : this(
        text = text,
        icon = image.sourceUrl,
        type = type,
        size = size,
        outline = outline,
        styledClassPrefix = classPrefix
    ) {
        this.iconRes = image.resourceId
        this.image = image
    }

    constructor(
        textResId: ResourceID,
        iconResId: ResourceID? = null
    ) : this(
        text = if (textResId.type == ResourceType.DRAWABLE && iconResId == null) "" else ResourceResolver.getString(textResId),
        icon = null
    ) {
        if (textResId.type == ResourceType.DRAWABLE && iconResId == null) {
            this.iconRes = textResId
        } else {
            this.textRes = textResId
            this.iconRes = iconResId
        }
    }

    constructor(
        iconRes: ResourceID,
        tooltipText: String?,
        type: BootstrapType? = null,
        size: BootstrapSize = BootstrapSize.SM,
        outline: Boolean = false
    ) : this(
        text = "",
        icon = null,
        type = type,
        size = size,
        outline = outline
    ) {
        this.iconRes = iconRes
        this.tooltipText = tooltipText
    }

    constructor(
        textRes: ResourceID,
        iconRes: ResourceID?,
        type: BootstrapType?,
        size: BootstrapSize = BootstrapSize.MD,
        outline: Boolean = false
    ) : this(
        text = ResourceResolver.getString(textRes),
        icon = null,
        type = type,
        size = size,
        outline = outline
    ) {
        this.textRes = textRes
        this.iconRes = iconRes
    }

    private fun resolveEffectiveDarkTheme(): Boolean {
        var cur: AbstractComponent? = this
        while (cur != null) {
            when (cur.getAttribute("data-bs-theme")?.trim()?.lowercase()) {
                "dark" -> return true
                "light" -> return false
            }
            when (cur.surfaceThemeOverride) {
                ThemeMode.DARK -> return true
                ThemeMode.LIGHT -> return false
                else -> {}
            }
            when (cur.getAttribute("data-surface-theme")?.trim()?.lowercase()) {
                "dark" -> return true
                "light" -> return false
            }
            if (cur.hasClass("bs-theme-dark")) return true
            if (cur.hasClass("bs-theme-light")) return false
            cur = cur.parent
        }
        val effectiveTheme = Application.current?.getResolvedTheme() ?: SystemThemeDetector.detectSystemTheme()
        return effectiveTheme != ThemeMode.LIGHT
    }

    fun resolveBaseVisualSpec(): StyledVisualSpec {
        val isDark = resolveEffectiveDarkTheme()
        val snapshot = bootstrap.applyToSnapshot(BootstrapStyleSnapshot(componentPrefix = componentClassPrefix))
        val baseSpec = StyledVisualSpec.fromComponentAndComputed(
            componentStyle = style,
            computedStyle = computedStyle,
            snapshot = snapshot,
            darkTheme = isDark
        )
        if (tintImageToTheme && image != null && style.color == null && computedStyle?.textColor == null) {
            val semantic = snapshot.type
            if (semantic == null || semantic == BootstrapType.NONE || semantic == BootstrapType.LIGHT || semantic == BootstrapType.DARK) {
                val themeIconColor = if (isDark) RgbaColor(242, 245, 250, 255) else RgbaColor(33, 37, 41, 255)
                val themeBorderColor = if (snapshot.outline) {
                    style.borderColor ?: computedStyle?.borderColor
                        ?: if (isDark) RgbaColor(222, 226, 230, 140) else RgbaColor(33, 37, 41, 120)
                } else {
                    baseSpec.borderColor
                }
                return baseSpec.copy(
                    textColor = themeIconColor,
                    borderColor = themeBorderColor
                )
            }
        }
        return baseSpec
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

    private var visualsSyncedForImpl: StyledButtonNativeImpl<*>? = null
    private var lastSyncedBaseVisuals: StyledVisualSpec? = null
    private var lastSyncedHoverVisuals: StyledVisualSpec? = null
    private var lastSyncedFocusVisuals: StyledVisualSpec? = null
    private var lastSyncedActiveVisuals: StyledVisualSpec? = null
    private var lastSyncedDisabledVisuals: StyledVisualSpec? = null

    protected fun syncVisualsToNative() {
        val impl = typedNative<StyledButtonNativeImpl<*>>() ?: return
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
        visualsSyncedForImpl = impl
        if (!updateBase && !updateHover && !updateFocus && !updateActive && !updateDisabled) {
            return
        }
        if (updateBase) lastSyncedBaseVisuals = base
        if (updateHover) lastSyncedHoverVisuals = hover
        if (updateFocus) lastSyncedFocusVisuals = focus
        if (updateActive) lastSyncedActiveVisuals = active
        if (updateDisabled) lastSyncedDisabledVisuals = disabled
        runOnNativeUi { native ->
            val target = native as? StyledButtonNativeImpl<*> ?: return@runOnNativeUi
            target.beginBatchAttach()
            try {
                if (updateBase) target.setBaseVisuals(base)
                if (updateHover) target.setHoverVisuals(hover)
                if (updateFocus) target.setFocusVisuals(focus)
                if (updateActive) target.setActiveVisuals(active)
                if (updateDisabled) target.setDisabledVisuals(disabled)
            } finally {
                target.endBatchAttach()
            }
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

    internal override fun onButtonVisualContentChanged() {
        super.onButtonVisualContentChanged()
        syncVisualsToNative()
    }

    override fun onThemeChanged() {
        super.onThemeChanged()
        syncVisualsToNative()
    }

    protected override fun createNativeImpl(factory: NativeFactory): StyledButtonNativeImpl<*> =
        factory.createStyledButton(styledClassPrefix)

    override fun syncStateToNative() {
        visualsSyncedForImpl = null
        super.syncStateToNative()
        syncVisualsToNative()
    }
}
