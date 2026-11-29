package com.nexustools.genericui.curses.surface

import com.nexustools.genericui.curses.terminal.CursesScreenBuffer
import com.nexustools.genericui.style.color.RgbaColor

/**
 * 2x3 sub-pixel terminal encoder using Symbols for Legacy Computing block sextants
 * (`U+1FB00..U+1FB3B` plus left/right half and full blocks) with per-cell 2-color clustering.
 */
class SextantPixelSurfaceEncoder : CursesPixelSurfaceEncoder {
    override val mode: CursesPixelSurfaceMode = CursesPixelSurfaceMode.SEXTANT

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
        val samples = Array(6) { RgbaColor.BLACK }
        for (row in 0 until dstH) {
            for (col in 0 until dstW) {
                sampleCellSubPixels(
                    pixels, srcWidth, srcHeight, srcX, srcY, srcW, srcH,
                    col, row, dstW, dstH, 2, 3, isBgra, rowStrideBytes, samples
                )
                val (bg, fg, mask) = quantizeTwoColors(samples, 6)
                val glyph = SEXTANT_GLYPHS[mask and 0x3F]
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
        // Bit layout: 0=TL, 1=TR, 2=ML, 3=MR, 4=BL, 5=BR
        val SEXTANT_GLYPHS: Array<String> = Array(64) { mask ->
            val cp = when (mask) {
                0 -> 0x0020
                21 -> 0x258C // Left half block
                42 -> 0x2590 // Right half block
                63 -> 0x2588 // Full block
                in 1..20 -> 0x1FB00 + (mask - 1)
                in 22..41 -> 0x1FB00 + (mask - 2)
                else -> 0x1FB00 + (mask - 3)
            }
            codePointToCellString(cp)
        }
    }
}
