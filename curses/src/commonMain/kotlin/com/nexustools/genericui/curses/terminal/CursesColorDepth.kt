package com.nexustools.genericui.curses.terminal

/**
 * Supported ANSI terminal color depth modes used by [CursesDiffRenderer] and [CursesColorQuantizer].
 */
enum class CursesColorDepth {
    TRUECOLOR,
    ANSI_256,
    ANSI_16,
    MONOCHROME
}
