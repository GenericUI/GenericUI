package com.nexustools.genericui.enums.css

/**
 * W3C CSS `animation-fill-mode` value.
 */
enum class CssAnimationFillMode(val cssValue: String) {
    NONE("none"),
    FORWARDS("forwards"),
    BACKWARDS("backwards"),
    BOTH("both");

    companion object {
        fun fromCss(raw: String?): CssAnimationFillMode? =
            raw?.trim()?.lowercase()?.let { cleaned -> entries.firstOrNull { it.cssValue == cleaned } }
    }
}
