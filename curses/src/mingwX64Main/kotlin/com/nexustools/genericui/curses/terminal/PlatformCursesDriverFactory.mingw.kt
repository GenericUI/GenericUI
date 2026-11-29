package com.nexustools.genericui.curses.terminal

actual object PlatformCursesDriverFactory {
    actual fun createDriver(headless: Boolean): CursesTerminalDriver =
        if (headless) {
            CursesHeadlessTerminalDriver()
        } else {
            WindowsConsoleCursesTerminalDriver()
        }
}
