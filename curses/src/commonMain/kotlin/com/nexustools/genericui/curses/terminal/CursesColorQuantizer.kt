package com.nexustools.genericui.curses.terminal

import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Color packing, alpha-compositing, and ANSI SGR quantization helpers for 24-bit Truecolor,
 * xterm-256, 16-color ANSI, and monochrome terminals.
 */
object CursesColorQuantizer {

    private val CUBE_LEVELS: IntArray = intArrayOf(0, 95, 135, 175, 215, 255)

    private val ANSI_16_PALETTE: IntArray = intArrayOf(
        0x000000, // 0 black
        0x800000, // 1 red
        0x008000, // 2 green
        0x808000, // 3 yellow
        0x000080, // 4 blue
        0x800080, // 5 magenta
        0x008080, // 6 cyan
        0xC0C0C0, // 7 white (light gray)
        0x808080, // 8 bright black (dark gray)
        0xFF0000, // 9 bright red
        0x00FF00, // 10 bright green
        0xFFFF00, // 11 bright yellow
        0x0000FF, // 12 bright blue
        0xFF00FF, // 13 bright magenta
        0x00FFFF, // 14 bright cyan
        0xFFFFFF  // 15 bright white
    )

    fun rgb(r: Int, g: Int, b: Int): Int =
        ((r.coerceIn(0, 255) shl 16) or
            (g.coerceIn(0, 255) shl 8) or
            b.coerceIn(0, 255)) and 0xFFFFFF

    fun red(rgb: Int): Int = (rgb ushr 16) and 0xFF

    fun green(rgb: Int): Int = (rgb ushr 8) and 0xFF

    fun blue(rgb: Int): Int = rgb and 0xFF

    fun blendOver(fgRgb: Int, alpha: Int, bgRgb: Int): Int {
        val a = alpha.coerceIn(0, 255)
        if (a >= 255) return fgRgb and 0xFFFFFF
        if (a <= 0) return bgRgb and 0xFFFFFF
        val inv = 255 - a
        val r = (red(fgRgb) * a + red(bgRgb) * inv) / 255
        val g = (green(fgRgb) * a + green(bgRgb) * inv) / 255
        val b = (blue(fgRgb) * a + blue(bgRgb) * inv) / 255
        return rgb(r, g, b)
    }

    fun nearestXterm256Index(rgbColor: Int): Int {
        val r = red(rgbColor)
        val g = green(rgbColor)
        val b = blue(rgbColor)

        val rIdx = nearestCubeIndex(r)
        val gIdx = nearestCubeIndex(g)
        val bIdx = nearestCubeIndex(b)
        val cubeRgb = rgb(CUBE_LEVELS[rIdx], CUBE_LEVELS[gIdx], CUBE_LEVELS[bIdx])
        val cubeDist = colorDistanceSq(r, g, b, red(cubeRgb), green(cubeRgb), blue(cubeRgb))
        val cubePaletteIdx = 16 + (36 * rIdx) + (6 * gIdx) + bIdx

        val avg = ((r + g + b) / 3.0f).roundToInt()
        val grayIdx = ((avg - 8) / 10.0f).roundToInt().coerceIn(0, 23)
        val grayLevel = 8 + grayIdx * 10
        val grayDist = colorDistanceSq(r, g, b, grayLevel, grayLevel, grayLevel)

        return if (grayDist < cubeDist) 232 + grayIdx else cubePaletteIdx
    }

    fun nearestAnsi16Index(rgbColor: Int): Int {
        val r = red(rgbColor)
        val g = green(rgbColor)
        val b = blue(rgbColor)
        var bestIdx = 0
        var bestDist = Int.MAX_VALUE
        for (i in ANSI_16_PALETTE.indices) {
            val pal = ANSI_16_PALETTE[i]
            val dist = colorDistanceSq(r, g, b, red(pal), green(pal), blue(pal))
            if (dist < bestDist) {
                bestDist = dist
                bestIdx = i
            }
        }
        return bestIdx
    }

    fun ansi16ForegroundSgrCode(index: Int): Int =
        if (index < 8) 30 + index.coerceIn(0, 7) else 90 + (index - 8).coerceIn(0, 7)

    fun ansi16BackgroundSgrCode(index: Int): Int =
        if (index < 8) 40 + index.coerceIn(0, 7) else 100 + (index - 8).coerceIn(0, 7)

    fun appendForegroundSgr(sb: StringBuilder, color: Int, depth: CursesColorDepth) {
        if (color < 0) {
            sb.append("39")
            return
        }
        when (depth) {
            CursesColorDepth.TRUECOLOR -> {
                sb.append("38;2;")
                    .append(red(color)).append(';')
                    .append(green(color)).append(';')
                    .append(blue(color))
            }
            CursesColorDepth.ANSI_256 -> {
                sb.append("38;5;").append(nearestXterm256Index(color))
            }
            CursesColorDepth.ANSI_16 -> {
                sb.append(ansi16ForegroundSgrCode(nearestAnsi16Index(color)))
            }
            CursesColorDepth.MONOCHROME -> {
                val luma = (red(color) * 299 + green(color) * 587 + blue(color) * 114) / 1000
                sb.append(if (luma >= 128) "97" else "30")
            }
        }
    }

    fun appendBackgroundSgr(sb: StringBuilder, color: Int, depth: CursesColorDepth) {
        if (color < 0) {
            sb.append("49")
            return
        }
        when (depth) {
            CursesColorDepth.TRUECOLOR -> {
                sb.append("48;2;")
                    .append(red(color)).append(';')
                    .append(green(color)).append(';')
                    .append(blue(color))
            }
            CursesColorDepth.ANSI_256 -> {
                sb.append("48;5;").append(nearestXterm256Index(color))
            }
            CursesColorDepth.ANSI_16 -> {
                sb.append(ansi16BackgroundSgrCode(nearestAnsi16Index(color)))
            }
            CursesColorDepth.MONOCHROME -> {
                val luma = (red(color) * 299 + green(color) * 587 + blue(color) * 114) / 1000
                sb.append(if (luma >= 128) "47" else "40")
            }
        }
    }

    private fun nearestCubeIndex(value: Int): Int {
        var bestIdx = 0
        var bestDiff = Int.MAX_VALUE
        for (i in CUBE_LEVELS.indices) {
            val diff = abs(value - CUBE_LEVELS[i])
            if (diff < bestDiff) {
                bestDiff = diff
                bestIdx = i
            }
        }
        return bestIdx
    }

    private fun colorDistanceSq(r1: Int, g1: Int, b1: Int, r2: Int, g2: Int, b2: Int): Int {
        val dr = r1 - r2
        val dg = g1 - g2
        val db = b1 - b2
        return dr * dr + dg * dg + db * db
    }
}
