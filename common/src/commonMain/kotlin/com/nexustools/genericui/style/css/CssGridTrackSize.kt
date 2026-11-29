package com.nexustools.genericui.style.css

/**
 * Single typed CSS Grid track sizing entry (`<length-percentage>`, `<flex>`, `minmax(min, max)`,
 * `fit-content(limit)`, or `repeat(count, tracks)`).
 */
sealed interface CssGridTrackSize : CssValue {
    data class Fixed(val length: CssLength) : CssGridTrackSize
    data class MinMax(val min: CssLength, val max: CssLength) : CssGridTrackSize
    data class FitContent(val limit: CssLength) : CssGridTrackSize
    data class Repeat(val count: CssGridRepeatCount, val tracks: List<CssGridTrackSize>) : CssGridTrackSize

    companion object {
        fun parse(raw: String?): CssGridTrackSize? {
            val cleaned = raw?.trim()?.takeIf { it.isNotEmpty() } ?: return null
            val lower = cleaned.lowercase()
            if (lower.startsWith("minmax(") && lower.endsWith(")")) {
                val inner = cleaned.substring(7, cleaned.length - 1)
                val args = splitTopLevelCommas(inner)
                if (args.size != 2) return null
                val minLen = CssLength.parse(args[0]) ?: return null
                val maxLen = CssLength.parse(args[1]) ?: return null
                return MinMax(minLen, maxLen)
            }
            if (lower.startsWith("fit-content(") && lower.endsWith(")")) {
                val inner = cleaned.substring(12, cleaned.length - 1)
                val limit = CssLength.parse(inner) ?: return null
                return FitContent(limit)
            }
            if (lower.startsWith("repeat(") && lower.endsWith(")")) {
                val inner = cleaned.substring(7, cleaned.length - 1)
                val args = splitTopLevelCommas(inner)
                if (args.size != 2) return null
                val countRaw = args[0].trim().lowercase()
                val count = when (countRaw) {
                    "auto-fill" -> CssGridRepeatCount.AutoFill
                    "auto-fit" -> CssGridRepeatCount.AutoFit
                    else -> {
                        val n = countRaw.toIntOrNull()?.takeIf { it > 0 } ?: return null
                        CssGridRepeatCount.Fixed(n)
                    }
                }
                val trackTokens = tokenizeTracks(args[1])
                val tracks = trackTokens.mapNotNull { parse(it) }
                if (tracks.isEmpty()) return null
                return Repeat(count, tracks)
            }
            val len = CssLength.parse(cleaned) ?: return null
            return Fixed(len)
        }

        internal fun tokenizeTracks(input: String): List<String> {
            val result = mutableListOf<String>()
            val current = StringBuilder()
            var parenDepth = 0
            var bracketDepth = 0
            for (ch in input) {
                when {
                    ch == '(' -> {
                        parenDepth++
                        current.append(ch)
                    }
                    ch == ')' -> {
                        parenDepth = (parenDepth - 1).coerceAtLeast(0)
                        current.append(ch)
                    }
                    ch == '[' -> {
                        bracketDepth++
                        current.append(ch)
                    }
                    ch == ']' -> {
                        bracketDepth = (bracketDepth - 1).coerceAtLeast(0)
                        current.append(ch)
                        if (bracketDepth == 0 && parenDepth == 0) {
                            // Ignore grid line name annotations for track size parsing
                            current.clear()
                        }
                    }
                    ch.isWhitespace() && parenDepth == 0 && bracketDepth == 0 -> {
                        if (current.isNotEmpty()) {
                            result.add(current.toString())
                            current.clear()
                        }
                    }
                    else -> current.append(ch)
                }
            }
            if (current.isNotEmpty()) {
                result.add(current.toString())
            }
            return result
        }

        private fun splitTopLevelCommas(input: String): List<String> {
            val out = mutableListOf<String>()
            var depth = 0
            var start = 0
            for (i in input.indices) {
                when (input[i]) {
                    '(' -> depth++
                    ')' -> if (depth > 0) depth--
                    ',' -> if (depth == 0) {
                        val sub = input.substring(start, i).trim()
                        if (sub.isNotEmpty()) out.add(sub)
                        start = i + 1
                    }
                }
            }
            val tail = input.substring(start).trim()
            if (tail.isNotEmpty()) out.add(tail)
            return out
        }
    }
}
