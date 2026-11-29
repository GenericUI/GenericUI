package com.nexustools.genericui.enums.css

/**
 * W3C CSS `list-style-type` value.
 */
enum class CssListStyleType(val cssValue: String) {
    DISC("disc"),
    CIRCLE("circle"),
    SQUARE("square"),
    DECIMAL("decimal"),
    DECIMAL_LEADING_ZERO("decimal-leading-zero"),
    LOWER_ROMAN("lower-roman"),
    UPPER_ROMAN("upper-roman"),
    LOWER_ALPHA("lower-alpha"),
    UPPER_ALPHA("upper-alpha"),
    NONE("none");

    companion object {
        fun fromCss(raw: String?): CssListStyleType? =
            raw?.trim()?.lowercase()?.let { cleaned -> entries.firstOrNull { it.cssValue == cleaned } }
    }
}
