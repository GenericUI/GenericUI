package com.nexustools.genericui.style.css

import com.nexustools.genericui.enums.css.CssListStyleType

/**
 * Strongly-typed CSS `content` value (`normal`, `none`, string literal, `attr(...)`, or `counter(...)`).
 */
sealed interface CssContentValue : CssValue {
    data object Normal : CssContentValue
    data object None : CssContentValue
    data class Text(val text: String) : CssContentValue
    data class Attr(val attributeName: String) : CssContentValue
    data class Counter(val counterName: String, val style: CssListStyleType? = null) : CssContentValue

    companion object {
        fun parse(raw: String?): CssContentValue? {
            val trimmed = raw?.replace("!important", "", ignoreCase = true)?.trim()
                ?.takeIf { it.isNotEmpty() } ?: return null
            val lower = trimmed.lowercase()
            if (lower == "normal") return Normal
            if (lower == "none") return None
            if (lower.startsWith("attr(") && lower.endsWith(")")) {
                val attrName = trimmed.substring(5, trimmed.length - 1).trim()
                    .removeSurrounding("\"").removeSurrounding("'")
                if (attrName.isNotEmpty()) return Attr(attrName)
            }
            if (lower.startsWith("counter(") && lower.endsWith(")")) {
                val inner = trimmed.substring(8, trimmed.length - 1)
                val parts = inner.split(',').map { it.trim() }.filter { it.isNotEmpty() }
                if (parts.isNotEmpty()) {
                    val style = parts.getOrNull(1)?.let { CssListStyleType.fromCss(it) }
                    return Counter(parts[0], style)
                }
            }
            val text = if ((trimmed.startsWith("\"") && trimmed.endsWith("\"")) ||
                (trimmed.startsWith("'") && trimmed.endsWith("'"))
            ) {
                if (trimmed.length >= 2) trimmed.substring(1, trimmed.length - 1) else ""
            } else {
                trimmed
            }
            return Text(text)
        }
    }
}
