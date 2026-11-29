package com.nexustools.genericui.curses.terminal

/**
 * Platform terminal I/O driver abstraction managing raw mode, alternate screen buffer,
 * SGR mouse tracking, terminal size queries, ANSI frame writes, and non-blocking input polling.
 */
interface CursesTerminalDriver {
    val colorDepth: CursesColorDepth
        get() = CursesColorDepth.TRUECOLOR

    fun enterAlternateScreen()
    fun exitAlternateScreen()
    fun enableRawMode()
    fun restoreMode()
    fun enableMouseTracking()
    fun disableMouseTracking()
    fun terminalSize(): Pair<Int, Int>
    fun writeAnsi(ansi: String)
    fun pollInput(timeoutMs: Int): List<CursesInputEvent>

    fun close() {
        disableMouseTracking()
        exitAlternateScreen()
        restoreMode()
    }
}
