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
val jvmCursesTerminalDriverDeepSuite: JestSuiteNode = jestSuite("JvmCursesTerminalDriverDeepTest") {

    it("covers idempotent restore, dangling escape flush, and timeout polling cleanly") {
        val output = ByteArrayOutputStream()
        // Dangling ESC character at end of stream -> pollInput reads ESC, next poll flushes Escape key
        val input = ByteArrayInputStream("\u001b".toByteArray(StandardCharsets.UTF_8))
        val driver = JvmCursesTerminalDriver(input = input, outputStream = output)

        driver.restoreMode()
        driver.exitAlternateScreen()
        driver.disableMouseTracking()

        val first = driver.pollInput(timeoutMs = 0)
        expect(first.isEmpty()).toBe(true)

        val flushed = driver.pollInput(timeoutMs = 15)
        expect(flushed.any { it is CursesInputEvent.Key && it.key == "Escape" }).toBe(true)
    }
}
