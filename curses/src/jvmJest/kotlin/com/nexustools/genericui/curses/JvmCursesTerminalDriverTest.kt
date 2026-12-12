package com.nexustools.genericui.curses

import com.nexustools.genericui.curses.terminal.CursesInputEvent
import com.nexustools.genericui.curses.terminal.JvmCursesTerminalDriver
import com.nexustools.knode.jest.dsl.JestSuite
import com.nexustools.knode.jest.dsl.JestSuiteNode
import com.nexustools.knode.jest.dsl.jestSuite
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.nio.charset.StandardCharsets

@JestSuite
val jvmCursesTerminalDriverSuite: JestSuiteNode = jestSuite("JvmCursesTerminalDriverTest") {

    it("jvmDriverEmitsVtSequencesAndParsesInputEvents") {
        val rawInput = ("abc\u001b[B\u001b[<0;5;3M").toByteArray(StandardCharsets.UTF_8)
        val input = ByteArrayInputStream(rawInput)
        val output = ByteArrayOutputStream()
        val driver = JvmCursesTerminalDriver(input = input, outputStream = output)

        expect(driver.colorDepth != null).toBe(true)

        driver.enterAlternateScreen()
        driver.enterAlternateScreen() // idempotent
        driver.enableMouseTracking()
        driver.enableMouseTracking() // idempotent
        driver.enableRawMode()
        driver.writeAnsi("")
        driver.writeAnsi("READY")
        driver.disableMouseTracking()
        driver.exitAlternateScreen()
        driver.restoreMode()

        val written = output.toString(StandardCharsets.UTF_8.name())
        expect(written.contains("\u001b[?1049h")).toBe(true)
        expect(written.contains("\u001b[?1000;1002;1006h")).toBe(true)
        expect(written.contains("READY")).toBe(true)
        expect(written.contains("\u001b[?1006;1002;1000l")).toBe(true)
        expect(written.contains("\u001b[?1049l")).toBe(true)

        val (cols, rows) = driver.terminalSize()
        expect(cols > 0 && rows > 0).toBe(true)

        val events = driver.pollInput(timeoutMs = 0)
        expect(events.any { it is CursesInputEvent.Key && it.char == "a" }).toBe(true)
        expect(events.any { it is CursesInputEvent.Key && it.key == "ArrowDown" }).toBe(true)
        expect(
            events.any {
                it is CursesInputEvent.Mouse &&
                    it.x == 4 &&
                    it.y == 2 &&
                    it.action == CursesInputEvent.MouseAction.PRESS
            }
        ).toBe(true)

        // Second poll with no bytes available returns cleanly
        val emptyPoll = driver.pollInput(timeoutMs = 0)
        expect(emptyPoll.isEmpty()).toBe(true)
    }
}
