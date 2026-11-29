package com.nexustools.genericui.style.css

/**
 * Single ordered operation in a [CssTransform] pipeline.
 */
sealed interface CssTransformOp {
    data class Translate(val x: CssLength, val y: CssLength = CssLength.ZERO) : CssTransformOp
    data class Scale(val x: Float, val y: Float = x) : CssTransformOp
    data class Rotate(val angle: CssLength) : CssTransformOp
    data class Skew(val x: CssLength, val y: CssLength = CssLength.ZERO) : CssTransformOp
    data class Matrix(
        val a: Float,
        val b: Float,
        val c: Float,
        val d: Float,
        val e: Float,
        val f: Float
    ) : CssTransformOp
}
