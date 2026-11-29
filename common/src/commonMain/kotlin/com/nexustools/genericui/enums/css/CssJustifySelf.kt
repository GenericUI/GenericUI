package com.nexustools.genericui.enums.css

/**
 * W3C CSS `justify-self` value.
 */
enum class CssJustifySelf(val cssValue: String) {
    AUTO("auto"),
    NORMAL("normal"),
    STRETCH("stretch"),
    START("start"),
    END("end"),
    CENTER("center"),
    FLEX_START("flex-start"),
    FLEX_END("flex-end"),
    SELF_START("self-start"),
    SELF_END("self-end"),
    LEFT("left"),
    RIGHT("right"),
    BASELINE("baseline");

    companion object {
        fun fromCss(raw: String?): CssJustifySelf? =
            raw?.trim()?.lowercase()?.let { cleaned -> entries.firstOrNull { it.cssValue == cleaned } }
    }
}
