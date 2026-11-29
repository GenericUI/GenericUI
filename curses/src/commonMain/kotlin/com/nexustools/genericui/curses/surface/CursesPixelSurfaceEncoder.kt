package com.nexustools.genericui.curses.surface

import com.nexustools.genericui.curses.terminal.CursesColorQuantizer
import com.nexustools.genericui.curses.terminal.CursesScreenBuffer
import com.nexustools.genericui.style.color.RgbaColor
import kotlin.math.roundToInt

/**
 * Contract for quantizing an RGBA/BGRA pixel region into terminal character cells on a [CursesScreenBuffer].
 */
interface CursesPixelSurfaceEncoder {
    val mode: CursesPixelSurfaceMode

    fun encode(
        buffer: CursesScreenBuffer,
        dstX: Int,
        dstY: Int,
        dstW: Int,
        dstH: Int,
        pixels: ByteArray,
        srcWidth: Int,
        srcHeight: Int,
        srcX: Int = 0,
        srcY: Int = 0,
        srcW: Int = srcWidth,
        srcH: Int = srcHeight,
        isBgra: Boolean = false,
        rowStrideBytes: Int = srcWidth * 4
    )
}

internal fun RgbaColor.toCursesRgb(): Int =
    if (a <= 0) -1 else CursesColorQuantizer.rgb(r, g, b)

internal fun codePointToCellString(codePoint: Int): String {
    if (codePoint <= 0xFFFF) return codePoint.toChar().toString()
    val adjusted = codePoint - 0x10000
    val high = (0xD800 + (adjusted ushr 10)).toChar()
    val low = (0xDC00 + (adjusted and 0x3FF)).toChar()
    return charArrayOf(high, low).concatToString()
}

internal fun samplePixelRgba(
    pixels: ByteArray,
    srcWidth: Int,
    srcHeight: Int,
    px: Int,
    py: Int,
    isBgra: Boolean,
    rowStrideBytes: Int
): RgbaColor {
    if (pixels.isEmpty() || srcWidth <= 0 || srcHeight <= 0) return RgbaColor.BLACK
    val cx = px.coerceIn(0, srcWidth - 1)
    val cy = py.coerceIn(0, srcHeight - 1)
    val offset = cy * rowStrideBytes + cx * 4
    if (offset < 0 || offset + 3 >= pixels.size) return RgbaColor.BLACK
    val b0 = pixels[offset].toInt() and 0xFF
    val b1 = pixels[offset + 1].toInt() and 0xFF
    val b2 = pixels[offset + 2].toInt() and 0xFF
    val a = pixels[offset + 3].toInt() and 0xFF
    val r = if (isBgra) b2 else b0
    val g = b1
    val b = if (isBgra) b0 else b2
    if (a >= 255) return RgbaColor(r, g, b, 255)
    if (a <= 0) return RgbaColor.BLACK
    return RgbaColor(
        r = (r * a) / 255,
        g = (g * a) / 255,
        b = (b * a) / 255,
        a = 255
    )
}

internal fun sampleCellSubPixels(
    pixels: ByteArray,
    srcWidth: Int,
    srcHeight: Int,
    srcX: Int,
    srcY: Int,
    srcW: Int,
    srcH: Int,
    cellCol: Int,
    cellRow: Int,
    dstW: Int,
    dstH: Int,
    subX: Int,
    subY: Int,
    isBgra: Boolean,
    rowStrideBytes: Int,
    outColors: Array<RgbaColor>
) {
    val totalSubW = (dstW * subX).coerceAtLeast(1)
    val totalSubH = (dstH * subY).coerceAtLeast(1)
    var idx = 0
    for (sy in 0 until subY) {
        val globalSy = cellRow * subY + sy
        val py = srcY + (((globalSy + 0.5) * srcH) / totalSubH).toInt().coerceIn(0, (srcH - 1).coerceAtLeast(0))
        for (sx in 0 until subX) {
            val globalSx = cellCol * subX + sx
            val px = srcX + (((globalSx + 0.5) * srcW) / totalSubW).toInt().coerceIn(0, (srcW - 1).coerceAtLeast(0))
            outColors[idx++] = samplePixelRgba(pixels, srcWidth, srcHeight, px, py, isBgra, rowStrideBytes)
        }
    }
}

internal fun pixelLuminance(c: RgbaColor): Int = (299 * c.r + 587 * c.g + 114 * c.b) / 1000

internal fun colorDistanceSq(a: RgbaColor, b: RgbaColor): Int {
    val dr = a.r - b.r
    val dg = a.g - b.g
    val db = a.b - b.b
    return dr * dr + dg * dg + db * db
}

/**
 * Computes a fast 2-color palette `(bg, fg)` and bitmask over [samples] using farthest-pair seeding
 * and two k-means refinement passes. Bit `i` in the returned mask is 1 when `samples[i]` belongs to `fg`.
 */
internal fun quantizeTwoColors(samples: Array<RgbaColor>, count: Int): Triple<RgbaColor, RgbaColor, Int> {
    if (count <= 0) return Triple(RgbaColor.BLACK, RgbaColor.BLACK, 0)
    var seedA = samples[0]
    var seedB = samples[0]
    var maxDist = -1
    for (i in 0 until count) {
        for (j in i + 1 until count) {
            val d = colorDistanceSq(samples[i], samples[j])
            if (d > maxDist) {
                maxDist = d
                seedA = samples[i]
                seedB = samples[j]
            }
        }
    }
    if (maxDist <= 0) {
        return Triple(seedA, seedA, 0)
    }
    // Keep darker color as bg (bit 0) and brighter color as fg (bit 1) for stable glyph selection.
    var c0 = if (pixelLuminance(seedA) <= pixelLuminance(seedB)) seedA else seedB
    var c1 = if (pixelLuminance(seedA) <= pixelLuminance(seedB)) seedB else seedA

    var mask = 0
    for (iter in 0 until 2) {
        var r0 = 0; var g0 = 0; var b0 = 0; var n0 = 0
        var r1 = 0; var g1 = 0; var b1 = 0; var n1 = 0
        var nextMask = 0
        for (i in 0 until count) {
            val s = samples[i]
            if (colorDistanceSq(s, c1) < colorDistanceSq(s, c0)) {
                nextMask = nextMask or (1 shl i)
                r1 += s.r; g1 += s.g; b1 += s.b; n1++
            } else {
                r0 += s.r; g0 += s.g; b0 += s.b; n0++
            }
        }
        mask = nextMask
        if (n0 > 0) c0 = RgbaColor((r0.toFloat() / n0).roundToInt(), (g0.toFloat() / n0).roundToInt(), (b0.toFloat() / n0).roundToInt(), 255)
        if (n1 > 0) c1 = RgbaColor((r1.toFloat() / n1).roundToInt(), (g1.toFloat() / n1).roundToInt(), (b1.toFloat() / n1).roundToInt(), 255)
    }
    return Triple(c0, c1, mask)
}
