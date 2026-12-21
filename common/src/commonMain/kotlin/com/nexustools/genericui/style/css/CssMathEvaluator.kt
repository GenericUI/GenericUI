package com.nexustools.genericui.style.css

import com.nexustools.genericui.enums.css.CalcFunctionKind
import com.nexustools.genericui.enums.css.CalcOperator
import com.nexustools.genericui.enums.css.CssUnit
import kotlin.math.PI
import kotlin.math.max
import kotlin.math.min

/**
 * Recursive W3C CSS math expression parser and typed [CalcExpression] AST evaluator supporting
 * `calc(...)`, `min(...)`, `max(...)`, and `clamp(min, val, max)` with `+`, `-`, `*`, `/`,
 * parenthesized sub-expressions, and all CSS length, percentage, angle, time, and numeric units.
 */
object CssMathEvaluator {

    private val UNIT_SUFFIXES: Array<Pair<String, CssUnit>> = arrayOf(
        "vmin" to CssUnit.VMIN,
        "vmax" to CssUnit.VMAX,
        "rem" to CssUnit.REM,
        "svw" to CssUnit.SVW,
        "svh" to CssUnit.SVH,
        "dvw" to CssUnit.DVW,
        "dvh" to CssUnit.DVH,
        "lvw" to CssUnit.LVW,
        "lvh" to CssUnit.LVH,
        "grad" to CssUnit.GRAD,
        "turn" to CssUnit.TURN,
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
        "deg" to CssUnit.DEG,
        "rad" to CssUnit.RAD,
        "ms" to CssUnit.MS,
        "s" to CssUnit.S,
        "%" to CssUnit.PERCENT
    )

    fun isMathFunction(raw: String): Boolean {
        val lower = raw.trim().lowercase()
        return lower.startsWith("calc(") ||
            lower.startsWith("min(") ||
            lower.startsWith("max(") ||
            lower.startsWith("clamp(")
    }

    /**
     * Parses a CSS math expression (`calc(...)`, `min(...)`, `max(...)`, `clamp(...)`) ONCE
     * into an immutable typed [CalcExpression] AST.
     */
    fun parseToCalcExpression(
        expression: String,
        bareNumberIsPx: Boolean = true
    ): CalcExpression? {
        val cleaned = expression.trim()
        if (cleaned.isEmpty()) return null
        val parser = AstParser(cleaned, bareNumberIsPx)
        val expr = parser.parseExpression() ?: return null
        parser.skipWhitespace()
        if (!parser.isAtEnd()) return null
        return expr
    }

    /**
     * Evaluates a typed [CalcExpression] AST to pixels using [ctx].
     */
    fun evaluateLengthPx(expr: CalcExpression, ctx: CssResolveContext): Float? {
        val result = when (expr) {
            is CalcExpression.Literal -> {
                val len = expr.length
                if (len.unit == CssUnit.NUMBER) len.value else len.resolvePx(ctx)
            }
            is CalcExpression.BinaryOp -> {
                val l = evaluateLengthPx(expr.left, ctx) ?: return null
                val r = evaluateLengthPx(expr.right, ctx) ?: return null
                when (expr.op) {
                    CalcOperator.ADD -> l + r
                    CalcOperator.SUBTRACT -> l - r
                    CalcOperator.MULTIPLY -> l * r
                    CalcOperator.DIVIDE -> if (r == 0f) null else l / r
                }
            }
            is CalcExpression.Func -> evaluateFunc(expr.fn, expr.args) { evaluateLengthPx(it, ctx) }
        }
        return result?.takeIf { it.isFinite() }
    }

    /**
     * Evaluates a typed angle [CalcExpression] AST to degrees.
     */
    fun evaluateAngleDeg(expr: CalcExpression): Float? {
        val result = when (expr) {
            is CalcExpression.Literal -> {
                val len = expr.length
                if (len.unit == CssUnit.NUMBER) len.value else len.resolveDegrees()
            }
            is CalcExpression.BinaryOp -> {
                val l = evaluateAngleDeg(expr.left) ?: return null
                val r = evaluateAngleDeg(expr.right) ?: return null
                when (expr.op) {
                    CalcOperator.ADD -> l + r
                    CalcOperator.SUBTRACT -> l - r
                    CalcOperator.MULTIPLY -> l * r
                    CalcOperator.DIVIDE -> if (r == 0f) null else l / r
                }
            }
            is CalcExpression.Func -> evaluateFunc(expr.fn, expr.args) { evaluateAngleDeg(it) }
        }
        return result?.takeIf { it.isFinite() }
    }

    /**
     * Evaluates a typed duration [CalcExpression] AST to milliseconds.
     */
    fun evaluateTimeMs(expr: CalcExpression): Float? {
        val result = when (expr) {
            is CalcExpression.Literal -> {
                val len = expr.length
                if (len.unit == CssUnit.NUMBER) len.value else len.resolveMillis()
            }
            is CalcExpression.BinaryOp -> {
                val l = evaluateTimeMs(expr.left) ?: return null
                val r = evaluateTimeMs(expr.right) ?: return null
                when (expr.op) {
                    CalcOperator.ADD -> l + r
                    CalcOperator.SUBTRACT -> l - r
                    CalcOperator.MULTIPLY -> l * r
                    CalcOperator.DIVIDE -> if (r == 0f) null else l / r
                }
            }
            is CalcExpression.Func -> evaluateFunc(expr.fn, expr.args) { evaluateTimeMs(it) }
        }
        return result?.takeIf { it.isFinite() }
    }

    fun evaluateLengthPx(
        expression: String,
        referencePx: Float = 0f,
        rootFontSizePx: Float = 16f,
        parentFontSizePx: Float = 16f,
        viewportWidthPx: Float = 1280f,
        viewportHeightPx: Float = 800f
    ): Float? {
        val ast = parseToCalcExpression(expression, bareNumberIsPx = true) ?: return null
        return evaluateLengthPx(
            ast,
            CssResolveContext(
                referenceBasisPx = referencePx,
                rootFontSizePx = rootFontSizePx,
                parentFontSizePx = parentFontSizePx,
                viewportWidthPx = viewportWidthPx,
                viewportHeightPx = viewportHeightPx
            )
        )
    }

    fun evaluateScalar(expression: String): Float? {
        val ast = parseToCalcExpression(expression, bareNumberIsPx = false) ?: return null
        return evaluateLengthPx(ast, CssResolveContext())
    }

    private inline fun evaluateFunc(
        fn: CalcFunctionKind,
        args: List<CalcExpression>,
        eval: (CalcExpression) -> Float?
    ): Float? {
        if (args.isEmpty()) return null
        val values = ArrayList<Float>(args.size)
        for (arg in args) {
            values.add(eval(arg) ?: return null)
        }
        return when (fn) {
            CalcFunctionKind.MIN -> {
                var best = values[0]
                for (i in 1 until values.size) best = min(best, values[i])
                best
            }
            CalcFunctionKind.MAX -> {
                var best = values[0]
                for (i in 1 until values.size) best = max(best, values[i])
                best
            }
            CalcFunctionKind.CLAMP -> {
                if (values.size != 3) null else max(values[0], min(values[1], values[2]))
            }
        }
    }

    private class AstParser(
        private val input: String,
        private val bareNumberIsPx: Boolean
    ) {
        private var pos: Int = 0

        fun isAtEnd(): Boolean = pos >= input.length

        fun skipWhitespace() {
            while (pos < input.length && input[pos].isWhitespace()) {
                pos++
            }
        }

        fun parseExpression(): CalcExpression? {
            var left = parseTerm() ?: return null
            while (true) {
                skipWhitespace()
                if (pos >= input.length) break
                val op = when (input[pos]) {
                    '+' -> CalcOperator.ADD
                    '-' -> CalcOperator.SUBTRACT
                    else -> break
                }
                pos++
                val right = parseTerm() ?: return null
                left = CalcExpression.BinaryOp(op, left, right)
            }
            return left
        }

        private fun parseTerm(): CalcExpression? {
            var left = parseUnary() ?: return null
            while (true) {
                skipWhitespace()
                if (pos >= input.length) break
                val op = when (input[pos]) {
                    '*' -> CalcOperator.MULTIPLY
                    '/' -> CalcOperator.DIVIDE
                    else -> break
                }
                pos++
                val right = parseUnary() ?: return null
                left = CalcExpression.BinaryOp(op, left, right)
            }
            return left
        }

        private fun parseUnary(): CalcExpression? {
            skipWhitespace()
            if (pos >= input.length) return null
            return when (input[pos]) {
                '+' -> {
                    pos++
                    parseUnary()
                }
                '-' -> {
                    pos++
                    val inner = parseUnary() ?: return null
                    if (inner is CalcExpression.Literal) {
                        val len = inner.length
                        CalcExpression.Literal(CssLength(-len.value, len.unit, len.calc))
                    } else {
                        CalcExpression.BinaryOp(
                            CalcOperator.MULTIPLY,
                            CalcExpression.Literal(CssLength.number(-1f)),
                            inner
                        )
                    }
                }
                else -> parsePrimary()
            }
        }

        private fun parsePrimary(): CalcExpression? {
            skipWhitespace()
            if (pos >= input.length) return null
            val ch = input[pos]
            if (ch == '(') {
                pos++
                val inner = parseExpression() ?: return null
                skipWhitespace()
                if (pos >= input.length || input[pos] != ')') return null
                pos++
                return inner
            }
            if (ch.isLetter()) {
                val fnStart = pos
                while (pos < input.length && (input[pos].isLetterOrDigit() || input[pos] == '-' || input[pos] == '_')) {
                    pos++
                }
                val ident = input.substring(fnStart, pos).lowercase()
                skipWhitespace()
                if (pos >= input.length || input[pos] != '(') {
                    return when (ident) {
                        "pi" -> CalcExpression.Literal(CssLength.number(PI.toFloat()))
                        "e" -> CalcExpression.Literal(CssLength.number(2.7182817f))
                        else -> null
                    }
                }
                pos++ // consume '('
                val args = mutableListOf<CalcExpression>()
                while (true) {
                    val arg = parseExpression() ?: return null
                    args.add(arg)
                    skipWhitespace()
                    if (pos >= input.length) return null
                    val sep = input[pos]
                    if (sep == ',') {
                        pos++
                        continue
                    }
                    if (sep == ')') {
                        pos++
                        break
                    }
                    return null
                }
                return when (ident) {
                    "calc" -> if (args.size == 1) args[0] else null
                    "min" -> if (args.isNotEmpty()) CalcExpression.Func(CalcFunctionKind.MIN, args) else null
                    "max" -> if (args.isNotEmpty()) CalcExpression.Func(CalcFunctionKind.MAX, args) else null
                    "clamp" -> if (args.size == 3) CalcExpression.Func(CalcFunctionKind.CLAMP, args) else null
                    else -> null
                }
            }
            return parseNumberWithOptionalUnit()
        }

        private fun parseNumberWithOptionalUnit(): CalcExpression? {
            val start = pos
            var sawDigit = false
            var sawDot = false
            while (pos < input.length) {
                val c = input[pos]
                when {
                    c.isDigit() -> {
                        sawDigit = true
                        pos++
                    }
                    c == '.' && !sawDot -> {
                        sawDot = true
                        pos++
                    }
                    else -> break
                }
            }
            if (!sawDigit) return null
            if (pos < input.length && (input[pos] == 'e' || input[pos] == 'E')) {
                var expPos = pos + 1
                if (expPos < input.length && (input[expPos] == '+' || input[expPos] == '-')) {
                    expPos++
                }
                val expDigitStart = expPos
                while (expPos < input.length && input[expPos].isDigit()) {
                    expPos++
                }
                if (expPos > expDigitStart) {
                    pos = expPos
                }
            }
            val num = input.substring(start, pos).toFloatOrNull() ?: return null
            if (pos < input.length && input[pos] == '%') {
                pos++
                return CalcExpression.Literal(CssLength(num, CssUnit.PERCENT))
            }
            val unitStart = pos
            while (pos < input.length && input[pos].isLetter()) {
                pos++
            }
            val rawUnit = input.substring(unitStart, pos).lowercase()
            if (rawUnit.isEmpty()) {
                val unit = if (bareNumberIsPx && num == 0f) CssUnit.PX else CssUnit.NUMBER
                return CalcExpression.Literal(CssLength(num, unit))
            }
            val matched = UNIT_SUFFIXES.firstOrNull { it.first == rawUnit }?.second ?: return null
            return CalcExpression.Literal(CssLength(num, matched))
        }
    }
}
