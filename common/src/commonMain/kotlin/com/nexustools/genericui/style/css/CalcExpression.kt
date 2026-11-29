package com.nexustools.genericui.style.css

import com.nexustools.genericui.enums.css.CalcFunctionKind
import com.nexustools.genericui.enums.css.CalcOperator

/**
 * Immutable typed CSS math AST (`calc()`, `min()`, `max()`, `clamp()`), eliminating runtime string re-parsing.
 */
sealed interface CalcExpression {
    data class Literal(val length: CssLength) : CalcExpression

    data class BinaryOp(
        val op: CalcOperator,
        val left: CalcExpression,
        val right: CalcExpression
    ) : CalcExpression

    data class Func(
        val fn: CalcFunctionKind,
        val args: List<CalcExpression>
    ) : CalcExpression
}
