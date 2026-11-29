package com.nexustools.genericui.style.transition

import com.nexustools.genericui.style.css.CssLength
import com.nexustools.genericui.style.css.CssProperty
import com.nexustools.genericui.style.css.CssTransitionProperty
import com.nexustools.genericui.style.css.CssValue

/**
 * Strongly-typed CSS transition specification for a single property (e.g., `transform .5s ease`,
 * `opacity .5s ease-in`, `left 300ms cubic-bezier(0.4, 0, 0.2, 1) 50ms`).
 */
data class CssTransitionSpec(
    val property: CssTransitionProperty,
    val duration: CssLength,
    val timingFunction: CssTimingFunction = CssTimingFunction.EASE,
    val delay: CssLength = CssLength.ms(0f)
) : CssValue {

    val durationMs: Float
        get() = (duration.resolveMillis() ?: 0f).coerceAtLeast(0f)

    val delayMs: Float
        get() = delay.resolveMillis() ?: 0f

    fun matches(prop: CssProperty): Boolean = when (property) {
        is CssTransitionProperty.All -> true
        is CssTransitionProperty.None -> false
        is CssTransitionProperty.Property -> property.property == prop
    }

    fun matches(propertyName: String): Boolean = when (property) {
        is CssTransitionProperty.All -> true
        is CssTransitionProperty.None -> false
        is CssTransitionProperty.Property -> {
            val target = CssProperty.fromCssName(propertyName)
            target != null && property.property == target
        }
    }

    companion object {
        fun parseList(transitionCss: String?): List<CssTransitionSpec> {
            if (transitionCss.isNullOrBlank()) return emptyList()
            val cleaned = transitionCss.replace("!important", "", ignoreCase = true).trim()
            if (cleaned.isEmpty() || cleaned.equals("none", ignoreCase = true)) return emptyList()

            val segments = splitTopLevelCommas(cleaned)
            val result = mutableListOf<CssTransitionSpec>()
            for (seg in segments) {
                parseSingle(seg)?.let { result.add(it) }
            }
            return result
        }

        fun resolveEffectiveSpecs(
            transitions: List<CssTransitionSpec>? = null,
            transitionProperties: List<CssTransitionProperty>? = null,
            transitionDurations: List<CssLength>? = null,
            transitionTimingFunctions: List<CssTimingFunction>? = null,
            transitionDelays: List<CssLength>? = null
        ): List<CssTransitionSpec> {
            val base = transitions.orEmpty()
            if (transitionProperties == null &&
                transitionDurations == null &&
                transitionTimingFunctions == null &&
                transitionDelays == null
            ) {
                return base
            }

            val props = transitionProperties?.takeIf { it.isNotEmpty() }
                ?: base.map { it.property }.takeIf { it.isNotEmpty() }
                ?: listOf(CssTransitionProperty.All)
            if (props.size == 1 && props[0] is CssTransitionProperty.None) return emptyList()

            val durations = transitionDurations?.takeIf { it.isNotEmpty() }
                ?: base.map { it.duration }.takeIf { it.isNotEmpty() }
                ?: emptyList()

            val timings = transitionTimingFunctions?.takeIf { it.isNotEmpty() }
                ?: base.map { it.timingFunction }.takeIf { it.isNotEmpty() }
                ?: listOf(CssTimingFunction.EASE)

            val delays = transitionDelays?.takeIf { it.isNotEmpty() }
                ?: base.map { it.delay }.takeIf { it.isNotEmpty() }
                ?: listOf(CssLength.ms(0f))

            val out = ArrayList<CssTransitionSpec>(props.size)
            for (idx in props.indices) {
                val propTarget = props[idx]
                if (propTarget is CssTransitionProperty.None) continue
                val dur = if (durations.isNotEmpty()) durations[idx % durations.size] else continue
                if ((dur.resolveMillis() ?: 0f) <= 0f) continue
                val tf = timings[idx % timings.size]
                val del = delays[idx % delays.size]
                out.add(CssTransitionSpec(property = propTarget, duration = dur, timingFunction = tf, delay = del))
            }
            return out
        }

        fun findMatching(specs: List<CssTransitionSpec>, propertyName: String): CssTransitionSpec? {
            val prop = CssProperty.fromCssName(propertyName) ?: return null
            return findMatching(specs, prop)
        }

        fun findMatching(specs: List<CssTransitionSpec>, property: CssProperty): CssTransitionSpec? =
            specs.lastOrNull {
                val p = it.property
                p is CssTransitionProperty.Property && p.property == property
            } ?: specs.lastOrNull { it.property is CssTransitionProperty.All }

        private fun parseSingle(segment: String): CssTransitionSpec? {
            val tokens = tokenizeTransitionSegment(segment.trim())
            if (tokens.isEmpty()) return null

            var property: CssTransitionProperty = CssTransitionProperty.All
            var duration: CssLength? = null
            var delay: CssLength = CssLength.ms(0f)
            var timing = CssTimingFunction.EASE

            for (tok in tokens) {
                val lower = tok.lowercase()
                val timeVal = if (lower.endsWith("ms") || lower.endsWith("s")) CssLength.parseTime(lower) else null
                if (timeVal != null) {
                    if (duration == null) {
                        duration = timeVal
                    } else {
                        delay = timeVal
                    }
                } else if (
                    lower == "linear" ||
                    lower == "ease" ||
                    lower == "ease-in" ||
                    lower == "ease-out" ||
                    lower == "ease-in-out" ||
                    lower.startsWith("cubic-bezier(")
                ) {
                    timing = CssTimingFunction.parse(lower)
                } else {
                    property = CssTransitionProperty.parse(lower) ?: continue
                }
            }

            val finalDuration = duration ?: return null
            if ((finalDuration.resolveMillis() ?: 0f) <= 0f) return null
            return CssTransitionSpec(
                property = property,
                duration = finalDuration,
                timingFunction = timing,
                delay = delay
            )
        }

        internal fun splitTopLevelCommas(input: String): List<String> {
            val result = mutableListOf<String>()
            var depth = 0
            var start = 0
            for (i in input.indices) {
                when (input[i]) {
                    '(' -> depth++
                    ')' -> if (depth > 0) depth--
                    ',' -> if (depth == 0) {
                        val sub = input.substring(start, i).trim()
                        if (sub.isNotEmpty()) result.add(sub)
                        start = i + 1
                    }
                }
            }
            val tail = input.substring(start).trim()
            if (tail.isNotEmpty()) result.add(tail)
            return result
        }

        internal fun tokenizeTransitionSegment(segment: String): List<String> {
            val tokens = mutableListOf<String>()
            var depth = 0
            val current = StringBuilder()
            for (ch in segment) {
                when {
                    ch == '(' -> {
                        depth++
                        current.append(ch)
                    }
                    ch == ')' -> {
                        if (depth > 0) depth--
                        current.append(ch)
                    }
                    ch.isWhitespace() && depth == 0 -> {
                        if (current.isNotEmpty()) {
                            tokens.add(current.toString())
                            current.clear()
                        }
                    }
                    else -> current.append(ch)
                }
            }
            if (current.isNotEmpty()) {
                tokens.add(current.toString())
            }
            return tokens
        }
    }
}
