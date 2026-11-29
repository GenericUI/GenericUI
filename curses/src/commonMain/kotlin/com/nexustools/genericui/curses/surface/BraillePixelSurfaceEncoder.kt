package com.nexustools.genericui.curses.surface

import com.nexustools.genericui.curses.terminal.CursesScreenBuffer
import com.nexustools.genericui.style.color.RgbaColor
import kotlin.math.roundToInt

/**
 * 2x4 sub-pixel terminal encoder using Unicode Braille Patterns (`U+2800..U+28FF`)
 * with per-cell luminance thresholding and average foreground/background colors.
 */
class BraillePixelSurfaceEncoder : CursesPixelSurfaceEncoder {
    override val mode: CursesPixelSurfaceMode = CursesPixelSurfaceMode.BRAILLE

    override fun encode(
        buffer: CursesScreenBuffer,
        dstX: Int,
        dstY: Int,
        dstW: Int,
        dstH: Int,
        pixels: ByteArray,
        srcWidth: Int,
        srcHeight: Int,
        srcX: Int,
        srcY: Int,
        srcW: Int,
        srcH: Int,
        isBgra: Boolean,
        rowStrideBytes: Int
    ) {
        if (dstW <= 0 || dstH <= 0 || srcWidth <= 0 || srcHeight <= 0) return
        val samples = Array(8) { RgbaColor.BLACK }
        val lums = IntArray(8)
        for (row in 0 until dstH) {
            for (col in 0 until dstW) {
                sampleCellSubPixels(
                    pixels, srcWidth, srcHeight, srcX, srcY, srcW, srcH,
                    col, row, dstW, dstH, 2, 4, isBgra, rowStrideBytes, samples
                )
                var minLum = 255
                var maxLum = 0
                for (i in 0 until 8) {
                    val l = pixelLuminance(samples[i])
                    lums[i] = l
                    if (l < minLum) minLum = l
                    if (l > maxLum) maxLum = l
                }
                val threshold = (minLum + maxLum) / 2
                var brailleBits = 0
                var fgR = 0; var fgG = 0; var fgB = 0; var fgCount = 0
                var bgR = 0; var bgG = 0; var bgB = 0; var bgCount = 0
                for (i in 0 until 8) {
                    val c = samples[i]
                    val lit = if (maxLum == minLum) lums[i] >= 128 else lums[i] > threshold
                    if (lit) {
                        brailleBits = brailleBits or BRAILLE_DOT_BITS[i]
                        fgR += c.r; fgG += c.g; fgB += c.b; fgCount++
                    } else {
                        bgR += c.r; bgG += c.g; bgB += c.b; bgCount++
                    }
                }
                val fg = if (fgCount > 0) {
                    RgbaColor(
                        (fgR.toFloat() / fgCount).roundToInt(),
                        (fgG.toFloat() / fgCount).roundToInt(),
                        (fgB.toFloat() / fgCount).roundToInt(),
                        255
                    )
                } else {
                    samples[0]
                }
                val bg = if (bgCount > 0) {
                    RgbaColor(
                        (bgR.toFloat() / bgCount).roundToInt(),
                        (bgG.toFloat() / bgCount).roundToInt(),
                        (bgB.toFloat() / bgCount).roundToInt(),
                        255
                    )
                } else {
                    fg
                }
                buffer.setCell(
                    x = dstX + col,
                    y = dstY + row,
                    char = (0x2800 + brailleBits).toChar().toString(),
                    fg = fg.toCursesRgb(),
                    bg = bg.toCursesRgb()
                )
            }
        }
    }

    private companion object {
        // Sample order: (0,0),(1,0), (0,1),(1,1), (0,2),(1,2), (0,3),(1,3)
        // Braille bits: (0,0)=0x01, (0,1)=0x02, (0,2)=0x04, (1,0)=0x08, (1,1)=0x10, (1,2)=0x20, (0,3)=0x40, (1,3)=0x80
        val BRAILLE_DOT_BITS = intArrayOf(
            0x01, 0x08,
            0x02, 0x10,
            0x04, 0x20,
            0x40, 0x80
        )
    }
}
