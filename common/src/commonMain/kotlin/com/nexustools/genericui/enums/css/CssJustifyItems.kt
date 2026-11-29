package com.nexustools.genericui.enums.css

/**
 * W3C CSS `justify-items` value.
 */
enum class CssJustifyItems(val cssValue: String) {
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
        fun fromCss(raw: String?): CssJustifyItems? =
            raw?.trim()?.lowercase()?.let { cleaned -> entries.firstOrNull { it.cssValue == cleaned } }
    }
}
