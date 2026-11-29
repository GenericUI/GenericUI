package com.nexustools.genericui.enums.css

/**
 * W3C CSS `border-collapse` value.
 */
enum class CssBorderCollapse(val cssValue: String) {
    SEPARATE("separate"),
    COLLAPSE("collapse");

    companion object {
        fun fromCss(raw: String?): CssBorderCollapse? =
            raw?.trim()?.lowercase()?.let { cleaned -> entries.firstOrNull { it.cssValue == cleaned } }
    }
}
