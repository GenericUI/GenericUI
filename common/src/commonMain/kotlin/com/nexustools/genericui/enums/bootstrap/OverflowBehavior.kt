package com.nexustools.genericui.enums.bootstrap

/**
 * Bootstrap 5 & CSS Overflow Level 3 behavior (`overflow-auto`, `overflow-hidden`,
 * `overflow-visible`, `overflow-scroll`, `overflow-clip`).
 */
enum class OverflowBehavior(val cssClass: String) {
    AUTO("overflow-auto"),
    HIDDEN("overflow-hidden"),
    VISIBLE("overflow-visible"),
    SCROLL("overflow-scroll"),
    CLIP("overflow-clip");

    companion object {
        fun fromCssClass(cssClass: String): OverflowBehavior? =
            entries.firstOrNull { it.cssClass.equals(cssClass.trim(), ignoreCase = true) }

        fun fromCss(raw: String?): OverflowBehavior? = when (raw?.trim()?.lowercase()) {
            "auto" -> AUTO
            "hidden" -> HIDDEN
            "visible" -> VISIBLE
            "scroll" -> SCROLL
            "clip" -> CLIP
            else -> null
        }
    }
}
