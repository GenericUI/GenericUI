package com.nexustools.genericui.enums.css

/**
 * W3C CSS `animation-direction` value.
 */
enum class CssAnimationDirection(val cssValue: String) {
    NORMAL("normal"),
    REVERSE("reverse"),
    ALTERNATE("alternate"),
    ALTERNATE_REVERSE("alternate-reverse");

    companion object {
        fun fromCss(raw: String?): CssAnimationDirection? =
            raw?.trim()?.lowercase()?.let { cleaned -> entries.firstOrNull { it.cssValue == cleaned } }
    }
}
