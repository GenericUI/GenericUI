package com.nexustools.genericui.curses.surface

import com.nexustools.genericui.curses.terminal.CursesScreenBuffer
import com.nexustools.genericui.style.color.RgbaColor

/**
 * 2x2 sub-pixel terminal encoder using Unicode block quadrants (`U+2596..U+259F`, half/full blocks)
 * with per-cell 2-color clustering.
 */
class QuadrantPixelSurfaceEncoder : CursesPixelSurfaceEncoder {
    override val mode: CursesPixelSurfaceMode = CursesPixelSurfaceMode.QUADRANT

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
        val samples = Array(4) { RgbaColor.BLACK }
        for (row in 0 until dstH) {
            for (col in 0 until dstW) {
                sampleCellSubPixels(
                    pixels, srcWidth, srcHeight, srcX, srcY, srcW, srcH,
                    col, row, dstW, dstH, 2, 2, isBgra, rowStrideBytes, samples
                )
                val (bg, fg, mask) = quantizeTwoColors(samples, 4)
                val glyph = QUADRANT_GLYPHS[mask and 0xF]
                buffer.setCell(
                    x = dstX + col,
                    y = dstY + row,
                    char = glyph,
                    fg = fg.toCursesRgb(),
                    bg = bg.toCursesRgb()
                )
            }
        }
    }

    private companion object {
        // Bit 0=TL, 1=TR, 2=BL, 3=BR
        val QUADRANT_GLYPHS = arrayOf(
            " ",      // 0000
            "\u2598", // 0001 TL
            "\u259D", // 0010 TR
            "\u2580", // 0011 TL+TR
            "\u2596", // 0100 BL
            "\u258C", // 0101 TL+BL
            "\u259E", // 0110 TR+BL
            "\u259B", // 0111 TL+TR+BL
            "\u2597", // 1000 BR
            "\u259A", // 1001 TL+BR
            "\u2590", // 1010 TR+BR
            "\u259C", // 1011 TL+TR+BR
            "\u2584", // 1100 BL+BR
            "\u2599", // 1101 TL+BL+BR
            "\u259F", // 1110 TR+BL+BR
            "\u2588"  // 1111 ALL
        )
    }
}
