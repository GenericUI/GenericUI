package com.nexustools.genericui.style.css

/**
 * Strongly-typed CSS `grid-area` value (`Named(areaName)` or 1..4 `/` separated [CssGridLine]s).
 */
sealed interface CssGridArea : CssValue {
    data class Named(val name: String) : CssGridArea
    data class Lines(
        val rowStart: CssGridLine,
        val columnStart: CssGridLine? = null,
        val rowEnd: CssGridLine? = null,
        val columnEnd: CssGridLine? = null
    ) : CssGridArea

    companion object {
        fun parse(raw: String?): CssGridArea? {
            val cleaned = raw?.replace("!important", "", ignoreCase = true)?.trim()
                ?.takeIf { it.isNotEmpty() } ?: return null
            val parts = cleaned.split('/').map { it.trim() }.filter { it.isNotEmpty() }
            if (parts.isEmpty()) return null
            if (parts.size == 1) {
                val single = CssGridLine.parse(parts[0]) ?: return null
                return if (single is CssGridLine.Named && single.index == null) {
                    Named(single.name)
                } else {
                    Lines(rowStart = single)
                }
            }
            val rStart = CssGridLine.parse(parts[0]) ?: return null
            val cStart = parts.getOrNull(1)?.let { CssGridLine.parse(it) }
            val rEnd = parts.getOrNull(2)?.let { CssGridLine.parse(it) }
            val cEnd = parts.getOrNull(3)?.let { CssGridLine.parse(it) }
            return Lines(rStart, cStart, rEnd, cEnd)
        }
    }
}
