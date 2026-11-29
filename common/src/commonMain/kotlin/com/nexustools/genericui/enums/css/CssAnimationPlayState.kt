package com.nexustools.genericui.enums.css

/**
 * W3C CSS `animation-play-state` value.
 */
enum class CssAnimationPlayState(val cssValue: String) {
    RUNNING("running"),
    PAUSED("paused");

    companion object {
        fun fromCss(raw: String?): CssAnimationPlayState? =
            raw?.trim()?.lowercase()?.let { cleaned -> entries.firstOrNull { it.cssValue == cleaned } }
    }
}
