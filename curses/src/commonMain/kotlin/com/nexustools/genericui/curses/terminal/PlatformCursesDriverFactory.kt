package com.nexustools.genericui.curses.terminal

/**
 * Platform factory creating the native [CursesTerminalDriver] for the active target,
 * or a [CursesHeadlessTerminalDriver] when [headless] is requested.
 */
expect object PlatformCursesDriverFactory {
    fun createDriver(headless: Boolean = false): CursesTerminalDriver
}
