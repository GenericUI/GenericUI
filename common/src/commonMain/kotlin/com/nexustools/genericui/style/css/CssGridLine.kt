package com.nexustools.genericui.style.css

/**
 * Strongly-typed CSS Grid line placement (`auto`, `<integer>`, `span <count> [name]`, or `<name> [<integer>]`).
 */
sealed interface CssGridLine : CssValue {
    data object Auto : CssGridLine
    data class Index(val line: Int) : CssGridLine
    data class Span(val count: Int = 1, val name: String? = null) : CssGridLine
    data class Named(val name: String, val index: Int? = null) : CssGridLine

    companion object {
        fun parse(raw: String?): CssGridLine? {
            val cleaned = raw?.replace("!important", "", ignoreCase = true)?.trim()
                ?.takeIf { it.isNotEmpty() } ?: return null
            if (cleaned.equals("auto", ignoreCase = true)) return Auto
            val tokens = cleaned.split(Regex("\\s+")).filter { it.isNotEmpty() }
            if (tokens.isEmpty()) return null
            if (tokens.size == 1) {
                val num = tokens[0].toIntOrNull()
                if (num != null && num != 0) return Index(num)
                if (tokens[0].equals("span", ignoreCase = true)) return Span(1, null)
                return Named(tokens[0], null)
            }
            if (tokens[0].equals("span", ignoreCase = true)) {
                var count = 1
                var name: String? = null
                for (i in 1 until tokens.size) {
                    val n = tokens[i].toIntOrNull()
                    if (n != null && n > 0) count = n else if (name == null) name = tokens[i]
                }
                return Span(count, name)
            }
            if (tokens.last().equals("span", ignoreCase = true)) {
                var count = 1
                var name: String? = null
                for (i in 0 until tokens.size - 1) {
                    val n = tokens[i].toIntOrNull()
                    if (n != null && n > 0) count = n else if (name == null) name = tokens[i]
                }
                return Span(count, name)
            }
            val maybeIdx = tokens.getOrNull(1)?.toIntOrNull()
            return if (maybeIdx != null && maybeIdx != 0) {
                Named(tokens[0], maybeIdx)
            } else {
                val firstIdx = tokens[0].toIntOrNull()
                if (firstIdx != null && firstIdx != 0) Named(tokens[1], firstIdx) else Named(tokens[0], null)
            }
        }
    }
}
