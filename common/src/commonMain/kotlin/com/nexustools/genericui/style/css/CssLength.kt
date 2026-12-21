package com.nexustools.genericui.style.css

import com.nexustools.genericui.enums.css.CalcFunctionKind
import com.nexustools.genericui.enums.css.CalcOperator
import com.nexustools.genericui.enums.css.CssUnit
import com.nexustools.genericui.enums.css.UnitCategory
import com.nexustools.genericui.res.Resources
import com.nexustools.genericui.resources.ResourceID
import com.nexustools.genericui.resources.ResourceResolver
import com.nexustools.genericui.resources.ResourceType
import kotlin.math.PI
import kotlin.math.max
import kotlin.math.min

/**
 * Strongly-typed CSS measurement value supporting lengths, percentages, grid fractions, angles,
 * durations, unitless numbers, intrinsic sizing keywords, and typed [CalcExpression] ASTs.
 */
data class CssLength(
    val value: Float = 0f,
    val unit: CssUnit = CssUnit.PX,
    val calc: CalcExpression? = null
) : CssValue {

    constructor(value: Number, unit: CssUnit) : this(value.toFloat(), unit, null)

    val isAuto: Boolean
        get() = calc == null && unit == CssUnit.AUTO

    val isNone: Boolean
        get() = calc == null && unit == CssUnit.NONE

    val isNormal: Boolean
        get() = calc == null && unit == CssUnit.NORMAL

    val isPercentage: Boolean
        get() = calc == null && unit == CssUnit.PERCENT

    val isKeyword: Boolean
        get() = calc == null && unit.category == UnitCategory.KEYWORD

    val isZero: Boolean
        get() = calc == null && unit.category != UnitCategory.KEYWORD && value == 0f

    /**
     * Returns `true` if this length or any sub-expression inside its [CalcExpression] AST uses a
     * viewport-relative unit (`vw`, `vh`, `vmin`, `vmax`, `svw`, `svh`, `dvw`, `dvh`, `lvw`, `lvh`).
     */
    fun dependsOnViewport(): Boolean {
        calc?.let { return calcDependsOnViewport(it) }
        return when (unit) {
            CssUnit.VW, CssUnit.VH, CssUnit.VMIN, CssUnit.VMAX,
            CssUnit.SVW, CssUnit.SVH, CssUnit.DVW, CssUnit.DVH,
            CssUnit.LVW, CssUnit.LVH -> true
            else -> false
        }
    }

    private fun calcDependsOnViewport(expr: CalcExpression): Boolean = when (expr) {
        is CalcExpression.Literal -> expr.length.dependsOnViewport()
        is CalcExpression.BinaryOp -> calcDependsOnViewport(expr.left) || calcDependsOnViewport(expr.right)
        is CalcExpression.Func -> expr.args.any { calcDependsOnViewport(it) }
    }

    /**
     * Returns `true` if this length or any sub-expression inside its [CalcExpression] AST uses a
     * percentage unit (`%`).
     */
    fun dependsOnPercent(): Boolean {
        calc?.let { return calcDependsOnPercent(it) }
        return unit == CssUnit.PERCENT
    }

    private fun calcDependsOnPercent(expr: CalcExpression): Boolean = when (expr) {
        is CalcExpression.Literal -> expr.length.dependsOnPercent()
        is CalcExpression.BinaryOp -> calcDependsOnPercent(expr.left) || calcDependsOnPercent(expr.right)
        is CalcExpression.Func -> expr.args.any { calcDependsOnPercent(it) }
    }

    /**
     * Resolves this length or [CalcExpression] AST to pixels using [ctx], or `null` for keywords,
     * flex fractions, angles, durations, or percentages when [CssResolveContext.referenceBasisPx] is `null`.
     */
    fun resolvePx(ctx: CssResolveContext = CssResolveContext()): Float? {
        if (calc != null) {
            return CssMathEvaluator.evaluateLengthPx(calc, ctx)
        }
        return when (unit) {
            CssUnit.PX -> value
            CssUnit.DP -> value * ctx.densityScale
            CssUnit.SP -> value * ctx.densityScale * ctx.fontScale
            CssUnit.PT -> value * (96f / 72f) * ctx.densityScale
            CssUnit.IN -> value * 96f * ctx.densityScale
            CssUnit.CM -> value * (96f / 2.54f) * ctx.densityScale
            CssUnit.MM -> value * (96f / 25.4f) * ctx.densityScale
            CssUnit.PC -> value * 16f * ctx.densityScale
            CssUnit.Q -> value * (96f / 101.6f) * ctx.densityScale
            CssUnit.PERCENT -> ctx.referenceBasisPx?.let { (value / 100f) * it }
            CssUnit.EM -> value * ctx.parentFontSizePx
            CssUnit.REM -> value * ctx.rootFontSizePx
            CssUnit.VW, CssUnit.SVW, CssUnit.DVW, CssUnit.LVW -> (value / 100f) * ctx.viewportWidthPx
            CssUnit.VH, CssUnit.SVH, CssUnit.DVH, CssUnit.LVH -> (value / 100f) * ctx.viewportHeightPx
            CssUnit.VMIN -> (value / 100f) * min(ctx.viewportWidthPx, ctx.viewportHeightPx)
            CssUnit.VMAX -> (value / 100f) * max(ctx.viewportWidthPx, ctx.viewportHeightPx)
            CssUnit.CH -> value * ctx.chAdvancePx
            CssUnit.EX -> value * ctx.exHeightPx
            CssUnit.NUMBER -> value
            CssUnit.FR,
            CssUnit.AUTO, CssUnit.NONE, CssUnit.NORMAL,
            CssUnit.MIN_CONTENT, CssUnit.MAX_CONTENT, CssUnit.FIT_CONTENT,
            CssUnit.DEG, CssUnit.RAD, CssUnit.TURN, CssUnit.GRAD,
            CssUnit.MS, CssUnit.S -> null
        }
    }

    /**
     * Convenience overload resolving this length to pixels against explicit [referencePx] and context metrics.
     */
    fun resolvePx(
        referencePx: Float,
        rootFontSizePx: Float = 16f,
        parentFontSizePx: Float = 16f,
        viewportWidthPx: Float = 1280f,
        viewportHeightPx: Float = 800f,
        densityScale: Float = 1f,
        fontScale: Float = 1f
    ): Float? = resolvePx(
        CssResolveContext(
            referenceBasisPx = referencePx,
            rootFontSizePx = rootFontSizePx,
            parentFontSizePx = parentFontSizePx,
            viewportWidthPx = viewportWidthPx,
            viewportHeightPx = viewportHeightPx,
            densityScale = densityScale,
            fontScale = fontScale
        )
    )

    /**
     * Resolves a CSS `line-height` value to pixels, multiplying unitless [CssUnit.NUMBER] values by
     * [CssResolveContext.parentFontSizePx] and resolving lengths/percentages normally.
     */
    fun resolveLineHeightPx(ctx: CssResolveContext = CssResolveContext()): Float? = when {
        calc != null -> resolvePx(ctx)
        unit == CssUnit.NUMBER -> value * ctx.parentFontSizePx
        unit == CssUnit.PERCENT -> (ctx.referenceBasisPx ?: ctx.parentFontSizePx) * (value / 100f)
        else -> resolvePx(ctx)
    }

    /**
     * Resolves an angle value (`deg`, `rad`, `turn`, `grad`, or angle [CalcExpression]) to degrees.
     */
    fun resolveDegrees(): Float? {
        if (calc != null) {
            return CssMathEvaluator.evaluateAngleDeg(calc)
        }
        return when (unit) {
            CssUnit.DEG -> value
            CssUnit.RAD -> value * (180f / PI.toFloat())
            CssUnit.TURN -> value * 360f
            CssUnit.GRAD -> value * 0.9f
            CssUnit.NUMBER -> if (value == 0f) 0f else null
            else -> null
        }
    }

    /**
     * Resolves an angle value to radians.
     */
    fun resolveRadians(): Float? = resolveDegrees()?.let { it * (PI.toFloat() / 180f) }

    /**
     * Resolves a duration value (`ms`, `s`, or time [CalcExpression]) to milliseconds.
     */
    fun resolveMillis(): Float? {
        if (calc != null) {
            return CssMathEvaluator.evaluateTimeMs(calc)
        }
        return when (unit) {
            CssUnit.MS -> value
            CssUnit.S -> value * 1000f
            CssUnit.NUMBER -> if (value == 0f) 0f else null
            else -> null
        }
    }

    internal fun toCalcExpression(): CalcExpression = calc ?: CalcExpression.Literal(this)

    operator fun unaryMinus(): CssLength =
        if (calc == null) {
            CssLength(-value, unit)
        } else {
            calc(
                CalcExpression.BinaryOp(
                    CalcOperator.MULTIPLY,
                    CalcExpression.Literal(number(-1f)),
                    calc
                )
            )
        }

    operator fun plus(other: CssLength): CssLength =
        calc(CalcExpression.BinaryOp(CalcOperator.ADD, toCalcExpression(), other.toCalcExpression()))

    operator fun minus(other: CssLength): CssLength =
        calc(CalcExpression.BinaryOp(CalcOperator.SUBTRACT, toCalcExpression(), other.toCalcExpression()))

    operator fun times(scalar: Number): CssLength =
        calc(
            CalcExpression.BinaryOp(
                CalcOperator.MULTIPLY,
                toCalcExpression(),
                CalcExpression.Literal(number(scalar))
            )
        )

    operator fun times(other: CssLength): CssLength =
        calc(CalcExpression.BinaryOp(CalcOperator.MULTIPLY, toCalcExpression(), other.toCalcExpression()))

    operator fun div(scalar: Number): CssLength =
        calc(
            CalcExpression.BinaryOp(
                CalcOperator.DIVIDE,
                toCalcExpression(),
                CalcExpression.Literal(number(scalar))
            )
        )

    operator fun div(other: CssLength): CssLength =
        calc(CalcExpression.BinaryOp(CalcOperator.DIVIDE, toCalcExpression(), other.toCalcExpression()))

    companion object {
        val ZERO = CssLength(0f, CssUnit.PX)
        val AUTO = CssLength(0f, CssUnit.AUTO)
        val NONE = CssLength(0f, CssUnit.NONE)
        val NORMAL = CssLength(0f, CssUnit.NORMAL)
        val PERCENT_50 = CssLength(50f, CssUnit.PERCENT)
        val PERCENT_100 = CssLength(100f, CssUnit.PERCENT)
        val MIN_CONTENT = CssLength(0f, CssUnit.MIN_CONTENT)
        val MAX_CONTENT = CssLength(0f, CssUnit.MAX_CONTENT)
        val FIT_CONTENT = CssLength(0f, CssUnit.FIT_CONTENT)

        private val IMPORTANT_REGEX = Regex("!\\s*important", RegexOption.IGNORE_CASE)

        private val LENGTH_UNIT_SUFFIXES: Array<Pair<String, CssUnit>> = arrayOf(
            "vmin" to CssUnit.VMIN,
            "vmax" to CssUnit.VMAX,
            "rem" to CssUnit.REM,
            "svw" to CssUnit.SVW,
            "svh" to CssUnit.SVH,
            "dvw" to CssUnit.DVW,
            "dvh" to CssUnit.DVH,
            "lvw" to CssUnit.LVW,
            "lvh" to CssUnit.LVH,
            "px" to CssUnit.PX,
            "dp" to CssUnit.DP,
            "sp" to CssUnit.SP,
            "pt" to CssUnit.PT,
            "em" to CssUnit.EM,
            "vw" to CssUnit.VW,
            "vh" to CssUnit.VH,
            "ch" to CssUnit.CH,
            "ex" to CssUnit.EX,
            "cm" to CssUnit.CM,
            "mm" to CssUnit.MM,
            "in" to CssUnit.IN,
            "pc" to CssUnit.PC,
            "q" to CssUnit.Q,
            "fr" to CssUnit.FR,
            "%" to CssUnit.PERCENT
        )

        private val ANGLE_UNIT_SUFFIXES: Array<Pair<String, CssUnit>> = arrayOf(
            "grad" to CssUnit.GRAD,
            "turn" to CssUnit.TURN,
            "deg" to CssUnit.DEG,
            "rad" to CssUnit.RAD
        )

        private val TIME_UNIT_SUFFIXES: Array<Pair<String, CssUnit>> = arrayOf(
            "ms" to CssUnit.MS,
            "s" to CssUnit.S
        )

        fun px(value: Number): CssLength = CssLength(value.toFloat(), CssUnit.PX)
        fun dp(value: Number): CssLength = CssLength(value.toFloat(), CssUnit.DP)
        fun sp(value: Number): CssLength = CssLength(value.toFloat(), CssUnit.SP)
        fun pt(value: Number): CssLength = CssLength(value.toFloat(), CssUnit.PT)
        fun percent(value: Number): CssLength = CssLength(value.toFloat(), CssUnit.PERCENT)
        fun em(value: Number): CssLength = CssLength(value.toFloat(), CssUnit.EM)
        fun rem(value: Number): CssLength = CssLength(value.toFloat(), CssUnit.REM)
        fun vw(value: Number): CssLength = CssLength(value.toFloat(), CssUnit.VW)
        fun vh(value: Number): CssLength = CssLength(value.toFloat(), CssUnit.VH)
        fun vmin(value: Number): CssLength = CssLength(value.toFloat(), CssUnit.VMIN)
        fun vmax(value: Number): CssLength = CssLength(value.toFloat(), CssUnit.VMAX)
        fun svw(value: Number): CssLength = CssLength(value.toFloat(), CssUnit.SVW)
        fun svh(value: Number): CssLength = CssLength(value.toFloat(), CssUnit.SVH)
        fun dvw(value: Number): CssLength = CssLength(value.toFloat(), CssUnit.DVW)
        fun dvh(value: Number): CssLength = CssLength(value.toFloat(), CssUnit.DVH)
        fun lvw(value: Number): CssLength = CssLength(value.toFloat(), CssUnit.LVW)
        fun lvh(value: Number): CssLength = CssLength(value.toFloat(), CssUnit.LVH)
        fun ch(value: Number): CssLength = CssLength(value.toFloat(), CssUnit.CH)
        fun ex(value: Number): CssLength = CssLength(value.toFloat(), CssUnit.EX)
        fun cm(value: Number): CssLength = CssLength(value.toFloat(), CssUnit.CM)
        fun mm(value: Number): CssLength = CssLength(value.toFloat(), CssUnit.MM)
        fun inch(value: Number): CssLength = CssLength(value.toFloat(), CssUnit.IN)
        fun pc(value: Number): CssLength = CssLength(value.toFloat(), CssUnit.PC)
        fun q(value: Number): CssLength = CssLength(value.toFloat(), CssUnit.Q)
        fun fr(value: Number): CssLength = CssLength(value.toFloat(), CssUnit.FR)
        fun number(value: Number): CssLength = CssLength(value.toFloat(), CssUnit.NUMBER)
        fun deg(value: Number): CssLength = CssLength(value.toFloat(), CssUnit.DEG)
        fun rad(value: Number): CssLength = CssLength(value.toFloat(), CssUnit.RAD)
        fun turn(value: Number): CssLength = CssLength(value.toFloat(), CssUnit.TURN)
        fun grad(value: Number): CssLength = CssLength(value.toFloat(), CssUnit.GRAD)
        fun ms(value: Number): CssLength = CssLength(value.toFloat(), CssUnit.MS)
        fun s(value: Number): CssLength = CssLength(value.toFloat(), CssUnit.S)

        fun calc(expression: CalcExpression): CssLength =
            CssLength(0f, CssUnit.PX, calc = expression)

        fun min(vararg values: CssLength): CssLength =
            calc(CalcExpression.Func(CalcFunctionKind.MIN, values.map { it.toCalcExpression() }))

        fun max(vararg values: CssLength): CssLength =
            calc(CalcExpression.Func(CalcFunctionKind.MAX, values.map { it.toCalcExpression() }))

        fun clamp(minVal: CssLength, preferredVal: CssLength, maxVal: CssLength): CssLength =
            calc(
                CalcExpression.Func(
                    CalcFunctionKind.CLAMP,
                    listOf(minVal.toCalcExpression(), preferredVal.toCalcExpression(), maxVal.toCalcExpression())
                )
            )

        fun fromResource(resId: ResourceID): CssLength =
            px(ResourceResolver.getDimenPx(resId))

        /**
         * Parses a CSS `line-height` value, treating bare numeric multipliers (e.g. `"1"`, `"1.38"`)
         * as [CssUnit.NUMBER] and delegating unit-suffixed or keyword values to [parse].
         */
        fun parseLineHeight(raw: String?): CssLength? {
            if (raw == null) return null
            val stripped = if ('!' in raw) raw.replace(IMPORTANT_REGEX, "") else raw
            val cleaned = stripped.trim().lowercase().takeIf { it.isNotEmpty() } ?: return null
            if (cleaned == "normal") return NORMAL
            val bareNum = cleaned.toFloatOrNull()
            if (bareNum != null && bareNum.isFinite()) {
                return CssLength(bareNum, CssUnit.NUMBER)
            }
            return parse(raw)
        }

        /**
         * Parses a CSS angle literal or math expression (`deg`, `rad`, `turn`, `grad`, `"0"`).
         */
        fun parseAngle(raw: String?): CssLength? {
            if (raw == null) return null
            val stripped = if ('!' in raw) raw.replace(IMPORTANT_REGEX, "") else raw
            val cleaned = stripped.trim().lowercase().takeIf { it.isNotEmpty() } ?: return null
            if (CssMathEvaluator.isMathFunction(cleaned)) {
                val expr = CssMathEvaluator.parseToCalcExpression(cleaned, bareNumberIsPx = false) ?: return null
                return calc(expr)
            }
            for ((suffix, unit) in ANGLE_UNIT_SUFFIXES) {
                if (cleaned.endsWith(suffix)) {
                    val num = cleaned.removeSuffix(suffix).trim().toFloatOrNull() ?: return null
                    return if (num.isFinite()) CssLength(num, unit) else null
                }
            }
            val bare = cleaned.toFloatOrNull() ?: return null
            return if (bare == 0f) deg(0f) else null
        }

        /**
         * Parses a CSS duration literal (`ms`, `s`, `"0"`).
         */
        fun parseTime(raw: String?): CssLength? {
            if (raw == null) return null
            val stripped = if ('!' in raw) raw.replace(IMPORTANT_REGEX, "") else raw
            val cleaned = stripped.trim().lowercase().takeIf { it.isNotEmpty() } ?: return null
            for ((suffix, unit) in TIME_UNIT_SUFFIXES) {
                if (cleaned.endsWith(suffix)) {
                    val num = cleaned.removeSuffix(suffix).trim().toFloatOrNull() ?: return null
                    return if (num.isFinite()) CssLength(num, unit) else null
                }
            }
            val bare = cleaned.toFloatOrNull() ?: return null
            return if (bare == 0f) ms(0f) else null
        }

        /**
         * Parses a CSS length, percentage, flex fraction, keyword, or math function (`calc()`, `min()`,
         * `max()`, `clamp()`) into a strongly-typed [CssLength].
         */
        fun parse(raw: String?): CssLength? {
            if (raw == null) return null
            val stripped = if ('!' in raw) raw.replace(IMPORTANT_REGEX, "") else raw
            val cleaned = stripped.trim().lowercase().takeIf { it.isNotEmpty() } ?: return null

            when (cleaned) {
                "auto" -> return AUTO
                "none" -> return NONE
                "normal" -> return NORMAL
                "min-content" -> return MIN_CONTENT
                "max-content" -> return MAX_CONTENT
                "fit-content" -> return FIT_CONTENT
                "0" -> return ZERO
            }

            if (CssMathEvaluator.isMathFunction(cleaned)) {
                val expr = CssMathEvaluator.parseToCalcExpression(cleaned, bareNumberIsPx = true) ?: return null
                return calc(expr)
            }

            if (cleaned.startsWith("@dimen/") || cleaned.startsWith("res://dimen/")) {
                val name = cleaned.removePrefix("@dimen/").removePrefix("res://dimen/")
                val resId = Resources.activeTable.findResourceId(ResourceType.DIMEN, name)
                if (resId != null) {
                    return px(ResourceResolver.getDimenPx(resId))
                }
            }

            for ((suffix, unit) in LENGTH_UNIT_SUFFIXES) {
                if (cleaned.endsWith(suffix)) {
                    val num = cleaned.removeSuffix(suffix).trim().toFloatOrNull() ?: return null
                    return if (num.isFinite()) CssLength(num, unit) else null
                }
            }

            val bareNum = cleaned.toFloatOrNull() ?: return null
            return if (bareNum.isFinite()) CssLength(bareNum, CssUnit.PX) else null
        }
    }
}
