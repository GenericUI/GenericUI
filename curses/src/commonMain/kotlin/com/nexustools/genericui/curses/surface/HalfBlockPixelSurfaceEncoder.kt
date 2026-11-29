package com.nexustools.genericui.curses.surface

import com.nexustools.genericui.curses.terminal.CursesScreenBuffer
import com.nexustools.genericui.style.color.RgbaColor

/**
 * 1x2 sub-pixel terminal encoder using Unicode Upper Half Block (`▀` U+2580).
 */
class HalfBlockPixelSurfaceEncoder : CursesPixelSurfaceEncoder {
    override val mode: CursesPixelSurfaceMode = CursesPixelSurfaceMode.HALF_BLOCK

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
        val samples = Array(2) { RgbaColor.BLACK }
        for (row in 0 until dstH) {
            for (col in 0 until dstW) {
                sampleCellSubPixels(
                    pixels, srcWidth, srcHeight, srcX, srcY, srcW, srcH,
                    col, row, dstW, dstH, 1, 2, isBgra, rowStrideBytes, samples
                )
                buffer.setCell(
                    x = dstX + col,
                    y = dstY + row,
                    char = "\u2580",
                    fg = samples[0].toCursesRgb(),
                    bg = samples[1].toCursesRgb()
                )
            }
        }
    }
}
