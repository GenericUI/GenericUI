package com.nexustools.genericui.curses.terminal

import kotlin.math.min

/**
 * Double-buffered character-cell canvas with hierarchical clip stack and drawing primitives
 * for text, boxes, and filled rectangles.
 */
class CursesScreenBuffer(
    width: Int,
    height: Int
) {
    var width: Int = width.coerceAtLeast(1)
        private set
    var height: Int = height.coerceAtLeast(1)
        private set

    private var backCells: Array<CursesCell> = Array(this.width * this.height) { CursesCell() }
    private var frontCells: Array<CursesCell> = Array(this.width * this.height) {
        CursesCell(char = "\u0000", fg = Int.MIN_VALUE, bg = Int.MIN_VALUE)
    }

    private val clipStack = mutableListOf<CursesClipRect>()

    fun resize(w: Int, h: Int) {
        val nw = w.coerceAtLeast(1)
        val nh = h.coerceAtLeast(1)
        if (nw == width && nh == height) return
        width = nw
        height = nh
        backCells = Array(nw * nh) { CursesCell() }
        frontCells = Array(nw * nh) {
            CursesCell(char = "\u0000", fg = Int.MIN_VALUE, bg = Int.MIN_VALUE)
        }
        clipStack.clear()
    }

    fun invalidateFront() {
        for (cell in frontCells) {
            cell.char = "\u0000"
            cell.fg = Int.MIN_VALUE
            cell.bg = Int.MIN_VALUE
        }
    }

    fun clear(bg: Int = -1) {
        for (cell in backCells) {
            cell.reset(bgColor = bg)
        }
    }

    fun pushClip(x: Int, y: Int, w: Int, h: Int) {
        val requested = CursesClipRect(x, y, w.coerceAtLeast(0), h.coerceAtLeast(0))
        val effective = if (clipStack.isEmpty()) {
            CursesClipRect(0, 0, width, height).intersect(requested)
        } else {
            clipStack.last().intersect(requested)
        }
        clipStack.add(effective)
    }

    fun popClip() {
        if (clipStack.isNotEmpty()) {
            clipStack.removeAt(clipStack.lastIndex)
        }
    }

    fun currentClip(): CursesClipRect =
        clipStack.lastOrNull() ?: CursesClipRect(0, 0, width, height)

    fun setCell(
        x: Int,
        y: Int,
        char: String = " ",
        fg: Int = -1,
        bg: Int = -1,
        bold: Boolean = false,
        underline: Boolean = false,
        inverse: Boolean = false,
        italic: Boolean = false,
        dim: Boolean = false
    ) {
        if (x < 0 || y < 0 || x >= width || y >= height) return
        val clip = currentClip()
        if (!clip.contains(x, y)) return
        val normalizedChar = when {
            char.isEmpty() -> " "
            char[0] < ' ' -> " "
            else -> char
        }
        val cell = backCells[y * width + x]
        cell.char = normalizedChar
        cell.fg = fg
        cell.bg = bg
        cell.bold = bold
        cell.underline = underline
        cell.inverse = inverse
        cell.italic = italic
        cell.dim = dim
    }

    fun getCell(x: Int, y: Int): CursesCell {
        if (x < 0 || y < 0 || x >= width || y >= height) return CursesCell()
        return backCells[y * width + x]
    }

    internal fun getBackCellAtIndex(index: Int): CursesCell = backCells[index]

    internal fun getFrontCellAtIndex(index: Int): CursesCell = frontCells[index]

    fun getFrontCell(x: Int, y: Int): CursesCell {
        if (x < 0 || y < 0 || x >= width || y >= height) return CursesCell()
        return frontCells[y * width + x]
    }

    fun fillRect(
        x: Int,
        y: Int,
        w: Int,
        h: Int,
        char: String = " ",
        fg: Int = -1,
        bg: Int = -1,
        bold: Boolean = false,
        inverse: Boolean = false
    ) {
        if (w <= 0 || h <= 0) return
        val clip = currentClip().intersect(CursesClipRect(x, y, w, h))
        if (clip.isEmpty) return
        for (py in clip.y until clip.bottom) {
            for (px in clip.x until clip.right) {
                setCell(
                    x = px,
                    y = py,
                    char = char,
                    fg = fg,
                    bg = bg,
                    bold = bold,
                    inverse = inverse
                )
            }
        }
    }

    fun drawText(
        x: Int,
        y: Int,
        text: String,
        maxWidth: Int = Int.MAX_VALUE,
        fg: Int = -1,
        bg: Int = -1,
        bold: Boolean = false,
        underline: Boolean = false,
        inverse: Boolean = false,
        italic: Boolean = false,
        dim: Boolean = false
    ) {
        if (maxWidth <= 0 || text.isEmpty() || y < 0 || y >= height) return
        val clip = currentClip()
        if (y < clip.y || y >= clip.bottom) return
        var col = x
        var drawnCols = 0
        var i = 0
        while (i < text.length && drawnCols < maxWidth) {
            val ch = text[i]
            if (ch == '\r' || ch == '\n') break
            val glyph = if (ch.isHighSurrogate() && i + 1 < text.length && text[i + 1].isLowSurrogate()) {
                val pair = text.substring(i, i + 2)
                i += 2
                pair
            } else {
                i += 1
                ch.toString()
            }
            if (col >= clip.right) break
            if (col >= clip.x) {
                setCell(
                    x = col,
                    y = y,
                    char = glyph,
                    fg = fg,
                    bg = bg,
                    bold = bold,
                    underline = underline,
                    inverse = inverse,
                    italic = italic,
                    dim = dim
                )
            }
            col += 1
            drawnCols += 1
        }
    }

    fun drawBox(
        x: Int,
        y: Int,
        w: Int,
        h: Int,
        title: String? = null,
        fg: Int = -1,
        bg: Int = -1,
        doubleLine: Boolean = false,
        focused: Boolean = false,
        bold: Boolean = focused
    ) {
        if (w < 2 || h < 2) return
        val tl = if (doubleLine || focused) "╔" else "┌"
        val tr = if (doubleLine || focused) "╗" else "┐"
        val bl = if (doubleLine || focused) "╚" else "└"
        val br = if (doubleLine || focused) "╝" else "┘"
        val horiz = if (doubleLine || focused) "═" else "─"
        val vert = if (doubleLine || focused) "║" else "│"

        setCell(x, y, tl, fg = fg, bg = bg, bold = bold)
        setCell(x + w - 1, y, tr, fg = fg, bg = bg, bold = bold)
        setCell(x, y + h - 1, bl, fg = fg, bg = bg, bold = bold)
        setCell(x + w - 1, y + h - 1, br, fg = fg, bg = bg, bold = bold)

        for (px in (x + 1) until (x + w - 1)) {
            setCell(px, y, horiz, fg = fg, bg = bg, bold = bold)
            setCell(px, y + h - 1, horiz, fg = fg, bg = bg, bold = bold)
        }
        for (py in (y + 1) until (y + h - 1)) {
            setCell(x, py, vert, fg = fg, bg = bg, bold = bold)
            setCell(x + w - 1, py, vert, fg = fg, bg = bg, bold = bold)
        }

        val cleanTitle = title?.trim()
        if (!cleanTitle.isNullOrEmpty() && w > 4) {
            val maxTitleLen = min(cleanTitle.length, w - 4)
            drawText(
                x = x + 2,
                y = y,
                text = " $cleanTitle ".take(maxTitleLen + 2).take(w - 3),
                maxWidth = w - 3,
                fg = fg,
                bg = bg,
                bold = true
            )
        }
    }

    fun markFlushed() {
        for (i in backCells.indices) {
            frontCells[i].copyFrom(backCells[i])
        }
    }

    fun dumpText(): String = buildString(width * height + height) {
        for (row in 0 until height) {
            if (row > 0) append('\n')
            val rowOffset = row * width
            for (col in 0 until width) {
                append(backCells[rowOffset + col].char)
            }
        }
    }
}
