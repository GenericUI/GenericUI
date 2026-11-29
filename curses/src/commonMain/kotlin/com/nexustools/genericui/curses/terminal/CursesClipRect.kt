package com.nexustools.genericui.curses.terminal

import kotlin.math.max
import kotlin.math.min

/**
 * Integer cell-grid clip rectangle used by [CursesScreenBuffer].
 */
data class CursesClipRect(
    val x: Int,
    val y: Int,
    val w: Int,
    val h: Int
) {
    val right: Int get() = x + w
    val bottom: Int get() = y + h
    val isEmpty: Boolean get() = w <= 0 || h <= 0

    fun contains(px: Int, py: Int): Boolean =
        px >= x && px < right && py >= y && py < bottom

    fun intersect(other: CursesClipRect): CursesClipRect {
        val ix = max(x, other.x)
        val iy = max(y, other.y)
        val ir = min(right, other.right)
        val ib = min(bottom, other.bottom)
        return CursesClipRect(
            x = ix,
            y = iy,
            w = max(0, ir - ix),
            h = max(0, ib - iy)
        )
    }
}
