package com.nexustools.genericui.style.css

import com.nexustools.genericui.enums.css.CssAnimationDirection
import com.nexustools.genericui.enums.css.CssAnimationFillMode
import com.nexustools.genericui.enums.css.CssAnimationPlayState
import com.nexustools.genericui.style.transition.CssTimingFunction
import com.nexustools.genericui.style.transition.CssTransitionSpec

/**
 * Strongly-typed CSS `@keyframes` animation specification resolved from `animation` shorthand
 * and/or longhand `animation-*` properties.
 */
data class CssAnimationSpec(
    val name: String,
    val duration: CssLength = CssLength.ms(0f),
    val timingFunction: CssTimingFunction = CssTimingFunction.EASE,
    val delay: CssLength = CssLength.ms(0f),
    val iterationCount: CssIterationCount = CssIterationCount.ONCE,
    val direction: CssAnimationDirection = CssAnimationDirection.NORMAL,
    val fillMode: CssAnimationFillMode = CssAnimationFillMode.NONE,
    val playState: CssAnimationPlayState = CssAnimationPlayState.RUNNING
) : CssValue {

    val durationMs: Float
        get() = (duration.resolveMillis() ?: 0f).coerceAtLeast(0f)

    val delayMs: Float
        get() = delay.resolveMillis() ?: 0f

    val isInfinite: Boolean
        get() = iterationCount is CssIterationCount.Infinite

    val isPaused: Boolean
        get() = playState == CssAnimationPlayState.PAUSED

    companion object {
        fun parseList(animationCss: String?): List<CssAnimationSpec> {
            if (animationCss.isNullOrBlank()) return emptyList()
            val cleaned = stripImportant(animationCss)
            if (cleaned.isEmpty() || cleaned.equals("none", ignoreCase = true)) return emptyList()

            val segments = CssTransitionSpec.splitTopLevelCommas(cleaned)
            val result = ArrayList<CssAnimationSpec>(segments.size)
            for (seg in segments) {
                parseSingle(seg)?.let { result.add(it) }
            }
            return result
        }

        fun resolveEffectiveSpecs(
            animations: List<CssAnimationSpec>? = null,
            animationNames: List<String>? = null,
            animationDurations: List<CssLength>? = null,
            animationTimingFunctions: List<CssTimingFunction>? = null,
            animationDelays: List<CssLength>? = null,
            animationIterationCounts: List<CssIterationCount>? = null,
            animationDirections: List<CssAnimationDirection>? = null,
            animationFillModes: List<CssAnimationFillMode>? = null,
            animationPlayStates: List<CssAnimationPlayState>? = null
        ): List<CssAnimationSpec> {
            val baseList = if (!animationNames.isNullOrEmpty()) {
                animationNames
                    .filter { it.isNotEmpty() && !it.equals("none", ignoreCase = true) }
                    .map { CssAnimationSpec(name = it) }
            } else {
                animations.orEmpty()
            }
            if (baseList.isEmpty()) return emptyList()

            val durations = animationDurations.orEmpty()
            val timings = animationTimingFunctions.orEmpty()
            val delays = animationDelays.orEmpty()
            val counts = animationIterationCounts.orEmpty()
            val directions = animationDirections.orEmpty()
            val fills = animationFillModes.orEmpty()
            val playStates = animationPlayStates.orEmpty()

            return baseList.mapIndexed { idx, base ->
                CssAnimationSpec(
                    name = base.name,
                    duration = durations.atCycled(idx) ?: base.duration,
                    timingFunction = timings.atCycled(idx) ?: base.timingFunction,
                    delay = delays.atCycled(idx) ?: base.delay,
                    iterationCount = counts.atCycled(idx) ?: base.iterationCount,
                    direction = directions.atCycled(idx) ?: base.direction,
                    fillMode = fills.atCycled(idx) ?: base.fillMode,
                    playState = playStates.atCycled(idx) ?: base.playState
                )
            }
        }

        private fun isAsciiFloatToken(s: String): Boolean {
            val len = s.length
            if (len == 0) return false
            var i = 0
            if (s[0] == '+' || s[0] == '-') {
                if (len == 1) return false
                i = 1
            }
            var digits = false
            var dot = false
            var exp = false
            while (i < len) {
                val c = s[i]
                when {
                    c in '0'..'9' -> digits = true
                    c == '.' && !dot && !exp -> dot = true
                    (c == 'e' || c == 'E') && digits && !exp -> {
                        exp = true
                        digits = false
                        if (i + 1 < len && (s[i + 1] == '+' || s[i + 1] == '-')) i++
                    }
                    else -> return false
                }
                i++
            }
            return digits
        }

        private fun parseSingle(segment: String): CssAnimationSpec? {
            val tokens = CssTransitionSpec.tokenizeTransitionSegment(segment.trim())
            if (tokens.isEmpty()) return null

            var name: String? = null
            var duration: CssLength? = null
            var delay: CssLength = CssLength.ms(0f)
            var timing = CssTimingFunction.EASE
            var timingMatched = false
            var count: CssIterationCount = CssIterationCount.ONCE
            var countMatched = false
            var direction = CssAnimationDirection.NORMAL
            var directionMatched = false
            var fillMode = CssAnimationFillMode.NONE
            var fillMatched = false
            var playState = CssAnimationPlayState.RUNNING
            var playStateMatched = false

            for (tok in tokens) {
                val lower = tok.lowercase()
                val timeVal = CssLength.parseTime(lower)
                when {
                    timeVal != null && (lower.endsWith("ms") || lower.endsWith("s")) -> {
                        if (duration == null) {
                            duration = timeVal
                        } else {
                            delay = timeVal
                        }
                    }
                    !timingMatched && isTimingFunctionToken(lower) -> {
                        timing = CssTimingFunction.parse(lower)
                        timingMatched = true
                    }
                    !countMatched && (lower == "infinite" || isAsciiFloatToken(lower)) -> {
                        count = if (lower == "infinite") {
                            CssIterationCount.Infinite
                        } else {
                            CssIterationCount.Finite(lower.toFloat().coerceAtLeast(0f))
                        }
                        countMatched = true
                    }
                    !directionMatched && CssAnimationDirection.fromCss(lower) != null -> {
                        direction = CssAnimationDirection.fromCss(lower)!!
                        directionMatched = true
                    }
                    !fillMatched && CssAnimationFillMode.fromCss(lower) != null -> {
                        fillMode = CssAnimationFillMode.fromCss(lower)!!
                        fillMatched = true
                    }
                    !playStateMatched && CssAnimationPlayState.fromCss(lower) != null -> {
                        playState = CssAnimationPlayState.fromCss(lower)!!
                        playStateMatched = true
                    }
                    lower == "none" -> {
                        if (!fillMatched) {
                            fillMode = CssAnimationFillMode.NONE
                            fillMatched = true
                        } else if (name == null) {
                            return null
                        }
                    }
                    name == null -> name = tok
                }
            }

            val resolvedName = name?.takeIf { it.isNotEmpty() && !it.equals("none", ignoreCase = true) } ?: return null
            return CssAnimationSpec(
                name = resolvedName,
                duration = duration ?: CssLength.ms(0f),
                timingFunction = timing,
                delay = delay,
                iterationCount = count,
                direction = direction,
                fillMode = fillMode,
                playState = playState
            )
        }

        private fun isTimingFunctionToken(lower: String): Boolean =
            lower == "linear" ||
                lower == "ease" ||
                lower == "ease-in" ||
                lower == "ease-out" ||
                lower == "ease-in-out" ||
                lower.startsWith("cubic-bezier(")

        internal fun splitCommaTokens(raw: String?): List<String> {
            if (raw.isNullOrBlank()) return emptyList()
            val cleaned = stripImportant(raw)
            if (cleaned.isEmpty()) return emptyList()
            return CssTransitionSpec.splitTopLevelCommas(cleaned)
        }

        private fun <T> List<T>.atCycled(index: Int): T? =
            if (isEmpty()) null else this[index % size]

        private fun stripImportant(raw: String): String =
            raw.replace("!important", "", ignoreCase = true).trim()
    }
}
