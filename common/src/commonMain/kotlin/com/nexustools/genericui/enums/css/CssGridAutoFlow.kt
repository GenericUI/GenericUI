package com.nexustools.genericui.enums.css

/**
 * W3C CSS `grid-auto-flow` value.
 */
enum class CssGridAutoFlow(val cssValue: String) {
    ROW("row"),
    COLUMN("column"),
    DENSE("dense"),
    ROW_DENSE("row dense"),
    COLUMN_DENSE("column dense");

    companion object {
        fun fromCss(raw: String?): CssGridAutoFlow? {
            val tokens = raw?.trim()?.lowercase()?.split(Regex("\\s+"))?.filter { it.isNotEmpty() } ?: return null
            return when {
                tokens == listOf("row") -> ROW
                tokens == listOf("column") -> COLUMN
                tokens == listOf("dense") -> DENSE
                tokens.toSet() == setOf("row", "dense") && tokens.size == 2 -> ROW_DENSE
                tokens.toSet() == setOf("column", "dense") && tokens.size == 2 -> COLUMN_DENSE
                else -> null
            }
        }
    }
}
