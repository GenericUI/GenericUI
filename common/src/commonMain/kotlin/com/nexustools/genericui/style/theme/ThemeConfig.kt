package com.nexustools.genericui.style.theme

import com.nexustools.genericui.enums.bootstrap.BootstrapType
import com.nexustools.genericui.enums.ui.ThemeMode
import com.nexustools.genericui.style.color.RgbaColor
import kotlin.math.roundToInt

/**
 * Cross-platform GenericUI theme configuration (`ThemeConfig`), unifying:
 * - Android Material Design theme attributes (`colorPrimary`, `colorSecondary`, `colorAccent`, `colorError`, etc.)
 * - Windows & Desktop/Mobile native control tinting (`BootstrapType` tinting over native OS controls)
 * - Web pre-generated (`gui/genericui-theme.css`) and runtime (`#genericui-runtime-theme-css`) Bootstrap 5 CSS overrides.
 */
data class ThemeConfig(
    val mode: ThemeMode = ThemeMode.AUTO,
    val colors: ThemeColorSet = ThemeColorSet.EMPTY,
    val lightColors: ThemeColorSet = ThemeColorSet.EMPTY,
    val darkColors: ThemeColorSet = ThemeColorSet.EMPTY,
    val styleSheet: String? = null
) {
    val hasColorOverrides: Boolean
        get() = !colors.isEmpty || !lightColors.isEmpty || !darkColors.isEmpty

    fun withPrimaryAccentColor(colorHex: String): ThemeConfig {
        val trimmed = colorHex.trim()
        if (trimmed.isEmpty()) return this
        val parsed = RgbaColor.fromCss(trimmed) ?: RgbaColor.fromHex(trimmed)
        return copy(colors = colors.copy(primary = parsed, accent = parsed))
    }

    fun withMode(mode: ThemeMode): ThemeConfig = copy(mode = mode)

    /**
     * Resolves the effective [ThemeColorSet] for [isDark], merging mode-specific overrides
     * ([darkColors] or [lightColors]) on top of the shared [colors] set without leaking top-level
     * light surface/text colors into dark mode.
     */
    fun resolveEffectiveColors(isDark: Boolean): ThemeColorSet {
        val modeSet = if (isDark) darkColors else lightColors
        if (!isDark || mode == ThemeMode.DARK) {
            return colors.mergeWith(modeSet)
        }
        val baseForDark = colors.copy(
            background = null,
            onBackground = null,
            surface = null,
            onSurface = null,
            statusBar = null
        )
        return baseForDark.mergeWith(modeSet)
    }

    /**
     * Resolves an explicit theme override color for [type] in the given [isDark] mode, or `null`
     * if no override was configured for [type].
     */
    fun resolveBootstrapColor(type: BootstrapType, isDark: Boolean): RgbaColor? {
        val effective = resolveEffectiveColors(isDark)
        return when (type) {
            BootstrapType.NONE -> null
            BootstrapType.PRIMARY -> effective.primary ?: effective.accent
            BootstrapType.SECONDARY -> effective.secondary
            BootstrapType.SUCCESS -> effective.success
            BootstrapType.INFO -> effective.info
            BootstrapType.WARNING -> effective.warning
            BootstrapType.DANGER -> effective.danger
            BootstrapType.LIGHT -> effective.light
            BootstrapType.DARK -> effective.dark
            BootstrapType.LINK -> effective.primary ?: effective.accent
        }
    }

    /**
     * Resolves an explicit or auto-contrasting foreground text/icon color on top of [type]
     * in the given [isDark] mode, or `null` if no override was configured for [type].
     */
    fun resolveBootstrapForeground(type: BootstrapType, isDark: Boolean): RgbaColor? {
        val effective = resolveEffectiveColors(isDark)
        val explicitOn = when (type) {
            BootstrapType.NONE -> null
            BootstrapType.PRIMARY -> effective.onPrimary
            BootstrapType.SECONDARY -> effective.onSecondary
            BootstrapType.SUCCESS -> effective.onSuccess
            BootstrapType.INFO -> effective.onInfo
            BootstrapType.WARNING -> effective.onWarning
            BootstrapType.DANGER -> effective.onDanger
            BootstrapType.LIGHT -> effective.onLight
            BootstrapType.DARK -> effective.onDark
            BootstrapType.LINK -> effective.onPrimary
        }
        if (explicitOn != null) return explicitOn
        val bg = resolveBootstrapColor(type, isDark) ?: return null
        return autoContrastForeground(bg, darkBackdrop = isDark)
    }

    /**
     * Generates a complete CSS stylesheet overriding Bootstrap 5's CSS custom properties and
     * semantic component rules (`.btn-*`, `.btn-outline-*`, `.bg-*`, `.text-*`, `.border-*`,
     * `.text-bg-*`, `.alert-*`, `.badge.bg-*`, `.progress-bar.bg-*`, `.form-check-input:checked`,
     * `.form-range::-webkit-slider-thumb`) to match this [ThemeConfig].
     */
    fun generateWebBootstrapOverrideCss(): String = buildString {
        val lightSet = resolveEffectiveColors(isDark = false)
        val darkSet = resolveEffectiveColors(isDark = true)

        appendLine("/* GenericUI ThemeConfig Bootstrap Overrides */")
        emitScopeCss(selector = ":root, [data-bs-theme=\"light\"]", colorSet = lightSet, isDark = false)
        emitScopeCss(selector = "[data-bs-theme=\"dark\"]", colorSet = darkSet, isDark = true)
    }

    private fun StringBuilder.emitScopeCss(
        selector: String,
        colorSet: ThemeColorSet,
        isDark: Boolean
    ) {
        val primary = colorSet.primary ?: colorSet.accent
        val hasAnyInScope = primary != null ||
            colorSet.secondary != null ||
            colorSet.success != null ||
            colorSet.info != null ||
            colorSet.warning != null ||
            colorSet.danger != null ||
            colorSet.light != null ||
            colorSet.dark != null ||
            colorSet.background != null ||
            colorSet.onBackground != null ||
            colorSet.surface != null ||
            colorSet.onSurface != null

        val defaultBg = if (isDark) RgbaColor(33, 37, 41) else RgbaColor(255, 255, 255)
        val defaultText = if (isDark) RgbaColor(248, 249, 250) else RgbaColor(33, 37, 41)
        val defaultSurface = if (isDark) RgbaColor(43, 48, 53) else RgbaColor(248, 249, 250)
        val defaultTextSecondary = if (isDark) RgbaColor(173, 181, 189) else RgbaColor(108, 117, 125)
        val defaultBorder = if (isDark) RgbaColor(73, 80, 87) else RgbaColor(222, 226, 230)

        val effBg = colorSet.background ?: defaultBg
        val effText = colorSet.onBackground ?: colorSet.onSurface ?: defaultText
        val effSurface = colorSet.surface ?: defaultSurface
        val effSurfaceElevated = if (isDark) deriveElevatedDarkSurface(effSurface) else RgbaColor(255, 255, 255)
        val effTextSecondary = defaultTextSecondary
        val effBorder = defaultBorder

        if (hasAnyInScope) {
            appendLine("$selector {")
            appendLine("  color-scheme: ${if (isDark) "dark" else "light"};")
            if (primary != null) {
                val hex = primary.toHexRgb()
                val rgbTuple = "${primary.r}, ${primary.g}, ${primary.b}"
                appendLine("  --bs-primary: $hex;")
                appendLine("  --bs-primary-rgb: $rgbTuple;")
                appendLine("  --bs-link-color: $hex;")
                appendLine("  --bs-link-color-rgb: $rgbTuple;")
                val hover = shiftLuminance(primary, if (isDark) 0.12f else -0.12f)
                appendLine("  --bs-link-hover-color: ${hover.toHexRgb()};")
                appendLine("  --bs-link-hover-color-rgb: ${hover.r}, ${hover.g}, ${hover.b};")
                appendLine("  --bs-focus-ring-color: rgba($rgbTuple, 0.25);")
                appendLine("  --genericui-theme-color: $hex;")
                appendLine("  --genericui-accent: $hex;")
            }
            emitRootVarPair("secondary", colorSet.secondary)
            emitRootVarPair("success", colorSet.success)
            emitRootVarPair("info", colorSet.info)
            emitRootVarPair("warning", colorSet.warning)
            emitRootVarPair("danger", colorSet.danger)
            emitRootVarPair("light", colorSet.light)
            emitRootVarPair("dark", colorSet.dark)

            appendLine("  --bs-body-bg: ${effBg.toHexRgb()};")
            appendLine("  --bs-body-bg-rgb: ${effBg.r}, ${effBg.g}, ${effBg.b};")
            appendLine("  --bs-body-color: ${effText.toHexRgb()};")
            appendLine("  --bs-body-color-rgb: ${effText.r}, ${effText.g}, ${effText.b};")
            appendLine("  --bs-secondary-bg: ${effSurface.toHexRgb()};")
            appendLine("  --bs-secondary-bg-rgb: ${effSurface.r}, ${effSurface.g}, ${effSurface.b};")
            appendLine("  --bs-tertiary-bg: ${effSurfaceElevated.toHexRgb()};")
            appendLine("  --bs-tertiary-bg-rgb: ${effSurfaceElevated.r}, ${effSurfaceElevated.g}, ${effSurfaceElevated.b};")
            appendLine("  --bs-secondary-color: ${effTextSecondary.toHexRgb()};")
            appendLine("  --bs-secondary-color-rgb: ${effTextSecondary.r}, ${effTextSecondary.g}, ${effTextSecondary.b};")
            appendLine("  --bs-tertiary-color: ${effTextSecondary.toHexRgb()};")
            appendLine("  --bs-tertiary-color-rgb: ${effTextSecondary.r}, ${effTextSecondary.g}, ${effTextSecondary.b};")
            appendLine("  --bs-emphasis-color: ${effText.toHexRgb()};")
            appendLine("  --bs-emphasis-color-rgb: ${effText.r}, ${effText.g}, ${effText.b};")
            appendLine("  --bs-border-color: ${effBorder.toHexRgb()};")
            appendLine("  --bs-border-color-translucent: rgba(${effBorder.r}, ${effBorder.g}, ${effBorder.b}, ${if (isDark) "0.65" else "0.55"});")

            val activePrimary = primary ?: RgbaColor(13, 110, 253)
            val onActivePrimary = colorSet.onPrimary ?: wcagContrastForeground(activePrimary, darkBackdrop = isDark)
            val hoverBgRgba = "rgba(${activePrimary.r}, ${activePrimary.g}, ${activePrimary.b}, 0.14)"
            appendLine("  --bs-modal-bg: ${effSurfaceElevated.toHexRgb()};")
            appendLine("  --bs-modal-color: ${effText.toHexRgb()};")
            appendLine("  --bs-modal-border-color: ${effBorder.toHexRgb()};")
            appendLine("  --bs-card-bg: ${effSurface.toHexRgb()};")
            appendLine("  --bs-card-cap-bg: ${effSurfaceElevated.toHexRgb()};")
            appendLine("  --bs-card-color: ${effText.toHexRgb()};")
            appendLine("  --bs-card-border-color: ${effBorder.toHexRgb()};")
            appendLine("  --bs-dropdown-bg: ${effSurfaceElevated.toHexRgb()};")
            appendLine("  --bs-dropdown-color: ${effText.toHexRgb()};")
            appendLine("  --bs-dropdown-border-color: ${effBorder.toHexRgb()};")
            appendLine("  --bs-dropdown-link-color: ${effText.toHexRgb()};")
            appendLine("  --bs-dropdown-link-hover-bg: $hoverBgRgba;")
            appendLine("  --bs-dropdown-link-hover-color: ${effText.toHexRgb()};")
            appendLine("  --bs-dropdown-link-active-bg: ${activePrimary.toHexRgb()};")
            appendLine("  --bs-dropdown-link-active-color: ${onActivePrimary.toHexRgb()};")
            appendLine("  --bs-popover-bg: ${effSurfaceElevated.toHexRgb()};")
            appendLine("  --bs-popover-header-bg: ${effSurface.toHexRgb()};")
            appendLine("  --bs-popover-body-color: ${effText.toHexRgb()};")
            appendLine("  --bs-popover-border-color: ${effBorder.toHexRgb()};")
            appendLine("  --bs-table-bg: transparent;")
            appendLine("  --bs-table-color: ${effText.toHexRgb()};")
            appendLine("  --bs-table-border-color: ${effBorder.toHexRgb()};")
            appendLine("  --bs-table-striped-bg: rgba(${effText.r}, ${effText.g}, ${effText.b}, 0.04);")
            appendLine("  --bs-table-hover-bg: rgba(${effText.r}, ${effText.g}, ${effText.b}, 0.08);")
            appendLine("}")
        }

        emitSemanticComponentRules(isDark, "primary", primary, colorSet.onPrimary, colorSet.primaryVariant, effSurface, effText, effTextSecondary, effBorder)
        emitSemanticComponentRules(isDark, "secondary", colorSet.secondary, colorSet.onSecondary, colorSet.secondaryVariant, effSurface, effText, effTextSecondary, effBorder)
        emitSemanticComponentRules(isDark, "success", colorSet.success, colorSet.onSuccess, null, effSurface, effText, effTextSecondary, effBorder)
        emitSemanticComponentRules(isDark, "info", colorSet.info, colorSet.onInfo, null, effSurface, effText, effTextSecondary, effBorder)
        emitSemanticComponentRules(isDark, "warning", colorSet.warning, colorSet.onWarning, null, effSurface, effText, effTextSecondary, effBorder)
        emitSemanticComponentRules(isDark, "danger", colorSet.danger, colorSet.onDanger, null, effSurface, effText, effTextSecondary, effBorder)
        emitSemanticComponentRules(isDark, "light", colorSet.light, colorSet.onLight, null, effSurface, effText, effTextSecondary, effBorder)
        emitSemanticComponentRules(isDark, "dark", colorSet.dark, colorSet.onDark, null, effSurface, effText, effTextSecondary, effBorder)

        if (primary != null) {
            val hex = primary.toHexRgb()
            val onPrimaryHex = (colorSet.onPrimary ?: wcagContrastForeground(primary, darkBackdrop = isDark)).toHexRgb()
            appendLine("${scopedRuleSelector(isDark, ".form-check-input:checked")} { background-color: $hex; border-color: $hex; }")
            appendLine("${scopedRuleSelector(isDark, ".form-range::-webkit-slider-thumb")} { background-color: $hex; }")
            appendLine("${scopedRuleSelector(isDark, ".form-range::-moz-range-thumb")} { background-color: $hex; }")
            appendLine("${scopedRuleSelector(isDark, ".nav-pills .nav-link.active")} { background-color: $hex; color: $onPrimaryHex; }")
        }
    }

    private fun scopedRuleSelector(isDark: Boolean, selector: String): String =
        if (isDark) {
            "[data-bs-theme=\"dark\"] $selector"
        } else {
            "[data-bs-theme=\"light\"] $selector, :root:not([data-bs-theme=\"dark\"]):not([data-bs-theme=\"light\"]) $selector"
        }

    private fun StringBuilder.emitRootVarPair(name: String, color: RgbaColor?) {
        if (color == null) return
        appendLine("  --bs-$name: ${color.toHexRgb()};")
        appendLine("  --bs-$name-rgb: ${color.r}, ${color.g}, ${color.b};")
    }

    private fun StringBuilder.emitSemanticComponentRules(
        isDark: Boolean,
        name: String,
        baseColor: RgbaColor?,
        explicitOnColor: RgbaColor?,
        variantColor: RgbaColor?,
        surfaceColor: RgbaColor,
        textColor: RgbaColor,
        textSecondaryColor: RgbaColor,
        borderColor: RgbaColor
    ) {
        if (baseColor == null) return
        val fg = explicitOnColor ?: wcagContrastForeground(baseColor, darkBackdrop = isDark)
        val hoverBg = variantColor ?: shiftLuminance(baseColor, -0.10f)
        val activeBg = shiftLuminance(baseColor, -0.16f)
        val alertBg = if (isDark) {
            mixWith(baseColor, surfaceColor, 0.80f)
        } else {
            mixWith(baseColor, RgbaColor(255, 255, 255), 0.82f)
        }
        val alertBorder = if (isDark) {
            mixWith(baseColor, surfaceColor, 0.45f)
        } else {
            mixWith(baseColor, RgbaColor(255, 255, 255), 0.62f)
        }
        val alertColor = if (isDark) {
            mixWith(baseColor, textColor, 0.65f)
        } else {
            shiftLuminance(baseColor, -0.35f)
        }
        val baseHex = baseColor.toHexRgb()
        val fgHex = fg.toHexRgb()
        val hoverHex = hoverBg.toHexRgb()
        val activeHex = activeBg.toHexRgb()

        appendLine("${scopedRuleSelector(isDark, ".btn-$name")} {")
        appendLine("  --bs-btn-color: $fgHex;")
        appendLine("  --bs-btn-bg: $baseHex;")
        appendLine("  --bs-btn-border-color: $baseHex;")
        appendLine("  --bs-btn-hover-color: $fgHex;")
        appendLine("  --bs-btn-hover-bg: $hoverHex;")
        appendLine("  --bs-btn-hover-border-color: $hoverHex;")
        appendLine("  --bs-btn-active-color: $fgHex;")
        appendLine("  --bs-btn-active-bg: $activeHex;")
        appendLine("  --bs-btn-active-border-color: $activeHex;")
        appendLine("  --bs-btn-disabled-color: $fgHex;")
        appendLine("  --bs-btn-disabled-bg: $baseHex;")
        appendLine("  --bs-btn-disabled-border-color: $baseHex;")
        appendLine("}")

        val outlineColorHex = if (isDark && name == "secondary") textColor.toHexRgb() else baseHex
        val outlineBorderHex = if (isDark && name == "secondary") borderColor.toHexRgb() else baseHex
        val outlineDisabledColorHex = if (isDark && name == "secondary") textSecondaryColor.toHexRgb() else baseHex
        val outlineDisabledBorderHex = if (isDark && name == "secondary") borderColor.toHexRgb() else baseHex

        appendLine("${scopedRuleSelector(isDark, ".btn-outline-$name")} {")
        appendLine("  --bs-btn-color: $outlineColorHex;")
        appendLine("  --bs-btn-border-color: $outlineBorderHex;")
        appendLine("  --bs-btn-hover-color: $fgHex;")
        appendLine("  --bs-btn-hover-bg: $baseHex;")
        appendLine("  --bs-btn-hover-border-color: $baseHex;")
        appendLine("  --bs-btn-active-color: $fgHex;")
        appendLine("  --bs-btn-active-bg: $activeHex;")
        appendLine("  --bs-btn-active-border-color: $activeHex;")
        appendLine("  --bs-btn-disabled-color: $outlineDisabledColorHex;")
        appendLine("  --bs-btn-disabled-border-color: $outlineDisabledBorderHex;")
        appendLine("}")

        appendLine("${scopedRuleSelector(isDark, ".bg-$name")} { background-color: $baseHex !important; }")
        appendLine("${scopedRuleSelector(isDark, ".text-$name")} { color: $baseHex !important; }")
        appendLine("${scopedRuleSelector(isDark, ".border-$name")} { border-color: $baseHex !important; }")
        appendLine("${scopedRuleSelector(isDark, ".text-bg-$name")} { color: $fgHex !important; background-color: $baseHex !important; }")
        appendLine("${scopedRuleSelector(isDark, ".badge.bg-$name")} { color: $fgHex; background-color: $baseHex !important; }")
        appendLine("${scopedRuleSelector(isDark, ".progress-bar.bg-$name")} { background-color: $baseHex !important; }")
        appendLine("${scopedRuleSelector(isDark, ".alert-$name")} {")
        appendLine("  --bs-alert-color: ${alertColor.toHexRgb()};")
        appendLine("  --bs-alert-bg: ${alertBg.toHexRgb()};")
        appendLine("  --bs-alert-border-color: ${alertBorder.toHexRgb()};")
        appendLine("}")
    }

    companion object {
        val DEFAULT = ThemeConfig()

        fun compositeOver(fg: RgbaColor, backdrop: RgbaColor): RgbaColor {
            val alpha = fg.a.coerceIn(0, 255) / 255f
            if (alpha >= 0.999f) return RgbaColor(fg.r, fg.g, fg.b, 255)
            if (alpha <= 0.001f) return RgbaColor(backdrop.r, backdrop.g, backdrop.b, 255)
            val inv = 1f - alpha
            return RgbaColor(
                r = (fg.r * alpha + backdrop.r * inv).roundToInt().coerceIn(0, 255),
                g = (fg.g * alpha + backdrop.g * inv).roundToInt().coerceIn(0, 255),
                b = (fg.b * alpha + backdrop.b * inv).roundToInt().coerceIn(0, 255),
                a = 255
            )
        }

        fun relativeLuminance(color: RgbaColor): Int =
            (color.r * 299 + color.g * 587 + color.b * 114) / 1000

        fun srgbRelativeLuminance(color: RgbaColor): Double {
            fun linear(channel: Int): Double {
                val c = channel.coerceIn(0, 255) / 255.0
                return if (c <= 0.03928) c / 12.92 else kotlin.math.exp(2.4 * kotlin.math.ln((c + 0.055) / 1.055))
            }
            return 0.2126 * linear(color.r) + 0.7152 * linear(color.g) + 0.0722 * linear(color.b)
        }

        fun contrastRatio(fg: RgbaColor, bg: RgbaColor): Double {
            val l1 = srgbRelativeLuminance(fg)
            val l2 = srgbRelativeLuminance(bg)
            val brighter = maxOf(l1, l2)
            val darker = minOf(l1, l2)
            return (brighter + 0.05) / (darker + 0.05)
        }

        private fun selectContrastForeground(
            bg: RgbaColor,
            darkBackdrop: Boolean,
            darkCandidate: RgbaColor
        ): RgbaColor {
            val backdrop = if (darkBackdrop) RgbaColor(18, 20, 26) else RgbaColor(255, 255, 255)
            val effectiveBg = if (bg.a < 255) compositeOver(bg, backdrop) else bg
            return if (contrastRatio(darkCandidate, effectiveBg) > contrastRatio(RgbaColor.WHITE, effectiveBg)) {
                darkCandidate
            } else {
                RgbaColor.WHITE
            }
        }

        fun wcagContrastForeground(bg: RgbaColor, darkBackdrop: Boolean = false): RgbaColor =
            selectContrastForeground(bg, darkBackdrop, RgbaColor(18, 18, 18))

        internal fun deriveElevatedDarkSurface(surface: RgbaColor): RgbaColor =
            RgbaColor(
                r = ((surface.r * 92 + 255 * 8 + 50) / 100).coerceIn(0, 255),
                g = ((surface.g * 92 + 255 * 8 + 50) / 100).coerceIn(0, 255),
                b = ((surface.b * 92 + 255 * 8 + 50) / 100).coerceIn(0, 255),
                a = surface.a
            )

        fun autoContrastForeground(bg: RgbaColor, darkBackdrop: Boolean = false): RgbaColor =
            selectContrastForeground(bg, darkBackdrop, RgbaColor(33, 37, 41))

        internal fun shiftLuminance(color: RgbaColor, delta: Float): RgbaColor {
            val factor = 1f + delta
            val r = (color.r * factor).roundToInt().coerceIn(0, 255)
            val g = (color.g * factor).roundToInt().coerceIn(0, 255)
            val b = (color.b * factor).roundToInt().coerceIn(0, 255)
            return RgbaColor(r, g, b, color.a)
        }

        internal fun mixWith(a: RgbaColor, b: RgbaColor, weightB: Float): RgbaColor {
            val wb = weightB.coerceIn(0f, 1f)
            val wa = 1f - wb
            return RgbaColor(
                r = (a.r * wa + b.r * wb).roundToInt().coerceIn(0, 255),
                g = (a.g * wa + b.g * wb).roundToInt().coerceIn(0, 255),
                b = (a.b * wa + b.b * wb).roundToInt().coerceIn(0, 255),
                a = a.a
            )
        }

        private fun RgbaColor.toHexRgb(): String {
            fun hex2(v: Int): String = v.coerceIn(0, 255).toString(16).padStart(2, '0')
            return "#${hex2(r)}${hex2(g)}${hex2(b)}"
        }
    }
}
