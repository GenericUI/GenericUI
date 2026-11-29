package com.nexustools.genericui.style.css

/**
 * Strongly-typed CSS `grid-column` / `grid-row` shorthand (`start [/ end]`).
 */
data class CssGridPlacement(
    val start: CssGridLine,
    val end: CssGridLine? = null
) : CssValue {

    companion object {
        fun parse(raw: String?): CssGridPlacement? {
            val cleaned = raw?.replace("!important", "", ignoreCase = true)?.trim()
                ?.takeIf { it.isNotEmpty() } ?: return null
            val parts = cleaned.split('/').map { it.trim() }
            if (parts.isEmpty() || parts.size > 2) return null
            val start = CssGridLine.parse(parts[0]) ?: return null
            val end = if (parts.size == 2) CssGridLine.parse(parts[1]) else null
            return CssGridPlacement(start, end)
        }
    }
}
