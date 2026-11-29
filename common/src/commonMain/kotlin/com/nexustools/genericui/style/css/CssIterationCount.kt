package com.nexustools.genericui.style.css

/**
 * Strongly-typed CSS `animation-iteration-count` value (`Finite(count)` or `Infinite`).
 */
sealed interface CssIterationCount : CssValue {
    data class Finite(val count: Float) : CssIterationCount
    data object Infinite : CssIterationCount

    companion object {
        val ONCE: CssIterationCount = Finite(1f)

        fun parse(raw: String?): CssIterationCount? {
            val cleaned = raw?.replace("!important", "", ignoreCase = true)?.trim()?.lowercase()
                ?.takeIf { it.isNotEmpty() } ?: return null
            if (cleaned == "infinite") return Infinite
            val num = cleaned.toFloatOrNull()?.takeIf { it.isFinite() && it >= 0f } ?: return null
            return Finite(num)
        }
    }
}
