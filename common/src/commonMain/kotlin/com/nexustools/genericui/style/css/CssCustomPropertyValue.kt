package com.nexustools.genericui.style.css

import com.nexustools.genericui.style.color.RgbaColor
import com.nexustools.genericui.style.gradient.Gradient.Gradient

/**
 * Strongly-typed CSS custom property (`--*`) value supporting colors, lengths/numbers,
 * gradients, font stacks, shadow lists, or fallback token streams for CSS `var(--*)` substitution.
 */
sealed interface CssCustomPropertyValue : CssValue {
    data class Color(val color: RgbaColor) : CssCustomPropertyValue
    data class Number(val length: CssLength) : CssCustomPropertyValue
    data class GradientVal(val gradient: Gradient) : CssCustomPropertyValue
    data class FontFamily(val fontFamily: CssFontFamily) : CssCustomPropertyValue
    data class Shadow(val shadow: CssShadowList) : CssCustomPropertyValue
    data class RawTokens(val raw: String) : CssCustomPropertyValue

    companion object {
        fun parse(raw: String, isDarkTheme: Boolean = false): CssCustomPropertyValue {
            val cleaned = raw.trim()
            if (cleaned.isEmpty()) return RawTokens("")
            Gradient.fromCss(cleaned)?.let { return GradientVal(it) }
            val resolvedColor = CssStyleSheet.resolveCssColorValue(cleaned, isDarkTheme)
                ?: RgbaColor.fromCss(cleaned)
            if (resolvedColor != null) return Color(resolvedColor)
            CssLength.parse(cleaned)?.let { return Number(it) }
            return RawTokens(cleaned)
        }
    }
}
