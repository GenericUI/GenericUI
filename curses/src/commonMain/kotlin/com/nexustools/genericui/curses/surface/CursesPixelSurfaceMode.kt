package com.nexustools.genericui.curses.surface

/**
 * Sub-pixel terminal surface quantization modes for graphics-only widgets (`Image`, `VideoPlayer`,
 * `Canvas2D`, `Canvas3D`). Pure-text UI widgets NEVER use pixel surfaces.
 */
enum class CursesPixelSurfaceMode(
    val subPixelsX: Int,
    val subPixelsY: Int
) {
    /** 1x2 vertical half-blocks (`▀` U+2580). */
    HALF_BLOCK(1, 2),

    /** 2x2 Unicode block quadrants (U+2596..U+259F). */
    QUADRANT(2, 2),

    /** 2x3 Symbols for Legacy Computing block sextants (U+1FB00..U+1FB3B + half/full blocks). */
    SEXTANT(2, 3),

    /** 2x4 Unicode Braille dot matrix (U+2800..U+28FF). */
    BRAILLE(2, 4),

    /** 1x1 luminance-ramped colored ASCII (` .:-=+*#%@`). */
    ASCII_COLOR(1, 1)
}
