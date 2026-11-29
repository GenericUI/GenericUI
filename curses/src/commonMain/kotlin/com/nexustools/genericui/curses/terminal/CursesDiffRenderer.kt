package com.nexustools.genericui.curses.terminal

/**
 * Computes minimal ANSI VT escape sequences between a [CursesScreenBuffer]'s front and back
 * buffers using cursor-move elision and SGR attribute deduplication, then marks the buffer flushed.
 */
class CursesDiffRenderer(
    var colorDepth: CursesColorDepth = CursesColorDepth.TRUECOLOR
) {
    fun renderDiff(
        buffer: CursesScreenBuffer,
        fullRedraw: Boolean = false
    ): String {
        val width = buffer.width
        val height = buffer.height
        val sb = StringBuilder(width * height)

        var lastRow = -1
        var lastCol = -1
        var hasActiveStyle = false
        var activeFg = Int.MIN_VALUE
        var activeBg = Int.MIN_VALUE
        var activeBold = false
        var activeUnderline = false
        var activeInverse = false
        var activeItalic = false
        var activeDim = false

        for (row in 0 until height) {
            val rowOffset = row * width
            for (col in 0 until width) {
                val idx = rowOffset + col
                val back = buffer.getBackCellAtIndex(idx)
                val front = buffer.getFrontCellAtIndex(idx)
                if (!fullRedraw && back == front) {
                    continue
                }

                if (lastRow != row || lastCol != col) {
                    sb.append("\u001b[").append(row + 1).append(';').append(col + 1).append('H')
                }

                val styleChanged = !hasActiveStyle ||
                    activeFg != back.fg ||
                    activeBg != back.bg ||
                    activeBold != back.bold ||
                    activeUnderline != back.underline ||
                    activeInverse != back.inverse ||
                    activeItalic != back.italic ||
                    activeDim != back.dim

                if (styleChanged) {
                    appendSgrSequence(sb, back)
                    hasActiveStyle = true
                    activeFg = back.fg
                    activeBg = back.bg
                    activeBold = back.bold
                    activeUnderline = back.underline
                    activeInverse = back.inverse
                    activeItalic = back.italic
                    activeDim = back.dim
                }

                sb.append(back.char)
                lastRow = row
                lastCol = col + 1
            }
        }

        if (hasActiveStyle) {
            sb.append("\u001b[0m")
        }

        buffer.markFlushed()
        return sb.toString()
    }

    private fun appendSgrSequence(sb: StringBuilder, cell: CursesCell) {
        sb.append("\u001b[0")
        if (cell.bold) sb.append(";1")
        if (cell.dim) sb.append(";2")
        if (cell.italic) sb.append(";3")
        if (cell.underline) sb.append(";4")
        if (cell.inverse) sb.append(";7")
        if (cell.fg >= 0) {
            sb.append(';')
            CursesColorQuantizer.appendForegroundSgr(sb, cell.fg, colorDepth)
        }
        if (cell.bg >= 0) {
            sb.append(';')
            CursesColorQuantizer.appendBackgroundSgr(sb, cell.bg, colorDepth)
        }
        sb.append('m')
    }
}
