package com.nexustools.genericui.style.css

/**
 * Strongly-typed CSS `transition-property` target (`all`, `none`, or a [CssProperty]).
 */
sealed interface CssTransitionProperty : CssValue {
    data object All : CssTransitionProperty
    data object None : CssTransitionProperty
    data class Property(val property: CssProperty) : CssTransitionProperty

    companion object {
        fun parse(raw: String?): CssTransitionProperty? {
            val cleaned = raw?.replace("!important", "", ignoreCase = true)?.trim()?.lowercase()
                ?.takeIf { it.isNotEmpty() } ?: return null
            return when (cleaned) {
                "all" -> All
                "none" -> None
                else -> CssProperty.fromCssName(cleaned)?.let { Property(it) }
            }
        }
    }
}
