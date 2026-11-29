package com.nexustools.genericui.style.css

import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.tan

/**
 * Composed 2D affine matrix `[a, b, c, d, tx, ty]` in CSS matrix order:
 * `x' = a * x + c * y + tx`, `y' = b * x + d * y + ty`.
 */
data class AffineMatrix2D(
    val a: Float = 1f,
    val b: Float = 0f,
    val c: Float = 0f,
    val d: Float = 1f,
    val tx: Float = 0f,
    val ty: Float = 0f
) {
    operator fun times(other: AffineMatrix2D): AffineMatrix2D = AffineMatrix2D(
        a = a * other.a + c * other.b,
        b = b * other.a + d * other.b,
        c = a * other.c + c * other.d,
        d = b * other.c + d * other.d,
        tx = a * other.tx + c * other.ty + tx,
        ty = b * other.tx + d * other.ty + ty
    )

    fun toFloatArray(): FloatArray = floatArrayOf(a, b, c, d, tx, ty)

    companion object {
        val IDENTITY = AffineMatrix2D()

        fun translate(dx: Float, dy: Float): AffineMatrix2D = AffineMatrix2D(tx = dx, ty = dy)

        fun scale(sx: Float, sy: Float): AffineMatrix2D = AffineMatrix2D(a = sx, d = sy)

        fun rotateRad(rad: Float): AffineMatrix2D {
            val cosV = cos(rad)
            val sinV = sin(rad)
            return AffineMatrix2D(a = cosV, b = sinV, c = -sinV, d = cosV)
        }

        fun skewRad(radX: Float, radY: Float): AffineMatrix2D = AffineMatrix2D(
            b = if (radY != 0f) tan(radY) else 0f,
            c = if (radX != 0f) tan(radX) else 0f
        )
    }
}
