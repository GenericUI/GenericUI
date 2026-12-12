package com.nexustools.genericui.curses

import com.nexustools.genericui.curses.terminal.CursesColorDepth
import com.nexustools.genericui.curses.terminal.WindowsConsoleCursesTerminalDriver
import com.nexustools.knode.jest.dsl.JestSuite
import com.nexustools.knode.jest.dsl.JestSuiteNode
import com.nexustools.knode.jest.dsl.jestSuite

@JestSuite
val windowsConsoleCursesTerminalDriverSuite: JestSuiteNode = jestSuite("WindowsConsoleCursesTerminalDriverTest") {

    it("windowsConsoleDriverReportsColorDepthSizeAndLifecycleSafely") {
        val driver = WindowsConsoleCursesTerminalDriver()
        expect(driver.colorDepth).toBe(CursesColorDepth.TRUECOLOR)

        val (cols, rows) = driver.terminalSize()
        expect(cols > 0 && rows > 0).toBe(true)

        driver.enterAlternateScreen()
        driver.enterAlternateScreen()
        driver.enableRawMode()
        driver.enableMouseTracking()
        driver.writeAnsi("")
        val events = driver.pollInput(timeoutMs = 0)
        expect(events.size >= 0).toBe(true)
        driver.disableMouseTracking()
        driver.exitAlternateScreen()
        driver.restoreMode()
    }
}
