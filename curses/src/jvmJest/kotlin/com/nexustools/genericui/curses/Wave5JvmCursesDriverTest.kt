package com.nexustools.genericui.curses

import com.nexustools.genericui.curses.terminal.CursesInputEvent
import com.nexustools.genericui.curses.terminal.JvmCursesTerminalDriver
import com.nexustools.knode.jest.dsl.JestSuite
import com.nexustools.knode.jest.dsl.JestSuiteNode
import com.nexustools.knode.jest.dsl.expect
import com.nexustools.knode.jest.dsl.jestSuite
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.nio.charset.StandardCharsets

@JestSuite
val wave5JvmCursesDriverSuite: JestSuiteNode = jestSuite("Wave5JvmCursesDriverTest") {

    it("covers JvmCursesTerminalDriver default ctor, colorDepth, enableRawMode, terminalSize, and VT input polling", timeoutMs = 10_000L) {
        val defaultDriver = JvmCursesTerminalDriver()
        expect(defaultDriver.colorDepth).toBeNotNull()
        val (cols, rows) = defaultDriver.terminalSize()
        expect(cols > 0 && rows > 0).toBe(true)

        val out = ByteArrayOutputStream()
        val vtBytes = "\u001b[A\u001b[<0;5;3Mabc".toByteArray(StandardCharsets.UTF_8)
        val driver = JvmCursesTerminalDriver(input = ByteArrayInputStream(vtBytes), outputStream = out)
        driver.enableRawMode()
        driver.enableRawMode() // idempotent when already inRawMode
        driver.enterAlternateScreen()
        driver.enterAlternateScreen() // idempotent
        driver.enableMouseTracking()
        driver.enableMouseTracking() // idempotent
        driver.writeAnsi("")

        val events = driver.pollInput(timeoutMs = 20)
        expect(events.any { it is CursesInputEvent.Key }).toBe(true)
        expect(events.any { it is CursesInputEvent.Mouse }).toBe(true)

        driver.disableMouseTracking()
        driver.exitAlternateScreen()
        driver.restoreMode()
    }
}
