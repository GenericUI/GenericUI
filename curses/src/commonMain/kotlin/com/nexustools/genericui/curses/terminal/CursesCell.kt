package com.nexustools.genericui.curses.terminal

/**
 * Single terminal character cell in a [CursesScreenBuffer], storing character glyph,
 * packed 24-bit RGB foreground/background colors (`-1` for terminal default), and SGR attributes.
 */
data class CursesCell(
    var char: String = " ",
    var fg: Int = -1,
    var bg: Int = -1,
    var bold: Boolean = false,
    var underline: Boolean = false,
    var inverse: Boolean = false,
    var italic: Boolean = false,
    var dim: Boolean = false
) {
    fun copyFrom(other: CursesCell) {
        char = other.char
        fg = other.fg
        bg = other.bg
        bold = other.bold
        underline = other.underline
        inverse = other.inverse
        italic = other.italic
        dim = other.dim
    }

    fun reset(bgColor: Int = -1) {
        char = " "
        fg = -1
        bg = bgColor
        bold = false
        underline = false
        inverse = false
        italic = false
        dim = false
    }

    fun hasSameStyle(other: CursesCell): Boolean =
        fg == other.fg &&
            bg == other.bg &&
            bold == other.bold &&
            underline == other.underline &&
            inverse == other.inverse &&
            italic == other.italic &&
            dim == other.dim
}
