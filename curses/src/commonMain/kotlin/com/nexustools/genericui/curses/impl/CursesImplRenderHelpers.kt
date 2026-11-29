package com.nexustools.genericui.curses.impl

import com.nexustools.genericui.curses.core.CursesWidgetHandle
import com.nexustools.genericui.curses.terminal.CursesColorQuantizer
import com.nexustools.genericui.curses.terminal.CursesScreenBuffer
import com.nexustools.genericui.style.color.RgbaColor
import com.nexustools.genericui.style.css.StyledVisualSpec

internal val CURSES_DEFAULT_FG: Int = CursesColorQuantizer.rgb(230, 230, 235)
internal val CURSES_DEFAULT_BG: Int = CursesColorQuantizer.rgb(18, 20, 26)
internal val CURSES_ACCENT_FG: Int = CursesColorQuantizer.rgb(96, 175, 255)
internal val CURSES_FOCUS_FG: Int = CursesColorQuantizer.rgb(255, 215, 80)
internal val CURSES_MUTED_FG: Int = CursesColorQuantizer.rgb(140, 145, 160)
internal val CURSES_DISABLED_FG: Int = CursesColorQuantizer.rgb(95, 100, 112)
internal val CURSES_PANEL_BG: Int = CursesColorQuantizer.rgb(28, 32, 42)
internal val CURSES_SELECTED_BG: Int = CursesColorQuantizer.rgb(42, 82, 140)

internal fun RgbaColor.toCursesColor(): Int =
    if (a <= 0) -1 else CursesColorQuantizer.rgb(r, g, b)

internal fun resolveWidgetForeground(handle: CursesWidgetHandle, fallback: Int = CURSES_DEFAULT_FG): Int {
    if (!handle.isEnabled) return CURSES_DISABLED_FG
    if (handle.isFocused) {
        return if (handle.focusRingColorRgb >= 0) handle.focusRingColorRgb else CURSES_FOCUS_FG
    }
    return if (handle.fgColorRgb >= 0) handle.fgColorRgb else fallback
}

internal fun resolveWidgetBackground(handle: CursesWidgetHandle, fallback: Int = CURSES_DEFAULT_BG): Int {
    return if (handle.bgColorRgb >= 0) handle.bgColorRgb else fallback
}

internal fun drawVerticalScrollbar(
    buffer: CursesScreenBuffer,
    x: Int,
    y: Int,
    height: Int,
    scrollOffset: Int,
    viewportExtent: Int,
    totalExtent: Int,
    fg: Int = CURSES_MUTED_FG,
    bg: Int = CURSES_DEFAULT_BG
) {
    if (height <= 0 || totalExtent <= viewportExtent || totalExtent <= 0) return
    if (height == 1) {
        buffer.setCell(x, y, "\u2588", fg = fg, bg = bg)
        return
    }
    buffer.setCell(x, y, "\u25B2", fg = fg, bg = bg) // ▲
    buffer.setCell(x, y + height - 1, "\u25BC", fg = fg, bg = bg) // ▼
    val trackHeight = (height - 2).coerceAtLeast(0)
    if (trackHeight <= 0) return

    val maxScroll = (totalExtent - viewportExtent).coerceAtLeast(1)
    val thumbSize = ((viewportExtent.toFloat() / totalExtent.toFloat()) * trackHeight).toInt().coerceIn(1, trackHeight)
    val scrollableTrack = (trackHeight - thumbSize).coerceAtLeast(0)
    val thumbTop = ((scrollOffset.coerceIn(0, maxScroll).toFloat() / maxScroll.toFloat()) * scrollableTrack).toInt()
        .coerceIn(0, scrollableTrack)

    for (i in 0 until trackHeight) {
        val glyph = if (i in thumbTop until (thumbTop + thumbSize)) "\u2588" else "\u2591" // █ vs ░
        buffer.setCell(x, y + 1 + i, glyph, fg = fg, bg = bg)
    }
}

internal fun drawHorizontalScrollbar(
    buffer: CursesScreenBuffer,
    x: Int,
    y: Int,
    width: Int,
    scrollOffset: Int,
    viewportExtent: Int,
    totalExtent: Int,
    fg: Int = CURSES_MUTED_FG,
    bg: Int = CURSES_DEFAULT_BG
) {
    if (width <= 0 || totalExtent <= viewportExtent || totalExtent <= 0) return
    if (width == 1) {
        buffer.setCell(x, y, "\u2588", fg = fg, bg = bg)
        return
    }
    buffer.setCell(x, y, "\u25C4", fg = fg, bg = bg) // ◄
    buffer.setCell(x + width - 1, y, "\u25BA", fg = fg, bg = bg) // ►
    val trackWidth = (width - 2).coerceAtLeast(0)
    if (trackWidth <= 0) return

    val maxScroll = (totalExtent - viewportExtent).coerceAtLeast(1)
    val thumbSize = ((viewportExtent.toFloat() / totalExtent.toFloat()) * trackWidth).toInt().coerceIn(1, trackWidth)
    val scrollableTrack = (trackWidth - thumbSize).coerceAtLeast(0)
    val thumbLeft = ((scrollOffset.coerceIn(0, maxScroll).toFloat() / maxScroll.toFloat()) * scrollableTrack).toInt()
        .coerceIn(0, scrollableTrack)

    for (i in 0 until trackWidth) {
        val glyph = if (i in thumbLeft until (thumbLeft + thumbSize)) "\u2588" else "\u2591"
        buffer.setCell(x + 1 + i, y, glyph, fg = fg, bg = bg)
    }
}

internal fun truncateTextToWidth(text: String, maxWidth: Int): String {
    if (maxWidth <= 0) return ""
    if (text.length <= maxWidth) return text
    if (maxWidth == 1) return text.take(1)
    return text.take(maxWidth - 1) + "\u2026"
}

internal fun paintStyledVisualsBox(
    buffer: CursesScreenBuffer,
    x: Int,
    y: Int,
    w: Int,
    h: Int,
    visuals: StyledVisualSpec,
    focused: Boolean,
    title: String? = null,
    doubleLine: Boolean = false
) {
    if (w <= 0 || h <= 0) return
    val bg = visuals.backgroundColor?.toCursesColor() ?: CURSES_DEFAULT_BG
    val fg = visuals.textColor?.toCursesColor() ?: if (focused) CURSES_FOCUS_FG else CURSES_DEFAULT_FG
    val borderColor = visuals.borderColor?.toCursesColor() ?: if (focused) CURSES_FOCUS_FG else fg
    buffer.fillRect(x, y, w, h, " ", fg, bg)
    val hasBorder = (visuals.borderWidthPx ?: 0f) > 0f || focused || !title.isNullOrEmpty()
    if (hasBorder && w >= 2 && h >= 2) {
        buffer.drawBox(
            x = x,
            y = y,
            w = w,
            h = h,
            title = title,
            fg = borderColor,
            bg = bg,
            doubleLine = doubleLine,
            focused = focused
        )
    }
}
