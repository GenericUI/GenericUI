package com.nexustools.genericui.curses.surface

import com.nexustools.genericui.curses.terminal.CursesScreenBuffer
import com.nexustools.genericui.style.color.RgbaColor

/**
 * 1x1 colored ASCII luminance-ramp (` .:-=+*#%@`) encoder for graphics surfaces.
 */
class AsciiColorPixelSurfaceEncoder : CursesPixelSurfaceEncoder {
    override val mode: CursesPixelSurfaceMode = CursesPixelSurfaceMode.ASCII_COLOR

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
        val samples = Array(1) { RgbaColor.BLACK }
        for (row in 0 until dstH) {
            for (col in 0 until dstW) {
                sampleCellSubPixels(
                    pixels, srcWidth, srcHeight, srcX, srcY, srcW, srcH,
                    col, row, dstW, dstH, 1, 1, isBgra, rowStrideBytes, samples
                )
                val color = samples[0]
                val lum = pixelLuminance(color).coerceIn(0, 255)
                val rampIdx = (lum * (RAMP.length - 1)) / 255
                buffer.setCell(
                    x = dstX + col,
                    y = dstY + row,
                    char = RAMP[rampIdx].toString(),
                    fg = color.toCursesRgb(),
                    bg = 0x000000
                )
            }
        }
    }

    private companion object {
        const val RAMP = " .:-=+*#%@"
    }
}
