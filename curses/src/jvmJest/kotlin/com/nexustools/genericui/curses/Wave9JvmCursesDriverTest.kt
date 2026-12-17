package com.nexustools.genericui.curses

import com.nexustools.genericui.curses.terminal.CursesColorDepth
import com.nexustools.genericui.curses.terminal.CursesInputEvent
import com.nexustools.genericui.curses.terminal.JvmCursesTerminalDriver
import com.nexustools.genericui.curses.terminal.JvmNativeTerminalBridge
import com.nexustools.knode.jest.dsl.JestSuite
import com.nexustools.knode.jest.dsl.JestSuiteNode
import com.nexustools.knode.jest.dsl.expect
import com.nexustools.knode.jest.dsl.jestSuite
import com.nexustools.knode.runtime.KNodeProcess
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream

@JestSuite
val wave9JvmCursesDriverSuite: JestSuiteNode = jestSuite("Wave9JvmCursesDriverTest") {

    it("covers JvmCursesTerminalDriver color depth branches, native raw/restore, terminalSize, SIGWINCH, and interrupted pollInput", timeoutMs = 10_000L) {
        // 1. Color depth variants
        val truecolorDriver = JvmCursesTerminalDriver(
            input = ByteArrayInputStream(ByteArray(0)),
            outputStream = ByteArrayOutputStream(),
            envProvider = { if (it == "COLORTERM") "truecolor" else null }
        )
        expect(truecolorDriver.colorDepth).toEqual(CursesColorDepth.TRUECOLOR)

        val wtDriver = JvmCursesTerminalDriver(
            input = ByteArrayInputStream(ByteArray(0)),
            outputStream = ByteArrayOutputStream(),
            envProvider = { if (it == "WT_SESSION") "1" else null }
        )
        expect(wtDriver.colorDepth).toEqual(CursesColorDepth.TRUECOLOR)

        val dumbDriver = JvmCursesTerminalDriver(
            input = ByteArrayInputStream(ByteArray(0)),
            outputStream = ByteArrayOutputStream(),
            envProvider = { if (it == "TERM") "dumb" else null }
        )
        expect(dumbDriver.colorDepth).toEqual(CursesColorDepth.MONOCHROME)

        val ansi256Driver = JvmCursesTerminalDriver(
            input = ByteArrayInputStream(ByteArray(0)),
            outputStream = ByteArrayOutputStream(),
            envProvider = { if (it == "TERM") "xterm-256color" else null }
        )
        expect(ansi256Driver.colorDepth).toEqual(CursesColorDepth.ANSI_256)

        val ansi16Driver = JvmCursesTerminalDriver(
            input = ByteArrayInputStream(ByteArray(0)),
            outputStream = ByteArrayOutputStream(),
            envProvider = { if (it == "TERM") "xterm-16color" else null }
        )
        expect(ansi16Driver.colorDepth).toEqual(CursesColorDepth.ANSI_16)

        val fallbackColorDriver = JvmCursesTerminalDriver(
            input = ByteArrayInputStream(ByteArray(0)),
            outputStream = ByteArrayOutputStream(),
            envProvider = { if (it == "TERM") "xterm" else null }
        )
        expect(fallbackColorDriver.colorDepth).toEqual(CursesColorDepth.TRUECOLOR)

        // 2. Console + native bridge raw mode, restoreMode, terminalSize, SIGWINCH resize, and fallback
        var rawEnteredCount = 0
        var rawRestoredCount = 0
        var queriedSize: Pair<Int, Int>? = 110 to 36
        val linuxDriver = JvmCursesTerminalDriver(
            input = ByteArrayInputStream(ByteArray(0)),
            outputStream = ByteArrayOutputStream(),
            osNameProvider = { "Linux" },
            envProvider = { k ->
                when (k) {
                    "COLUMNS" -> "90"
                    "LINES" -> "30"
                    else -> null
                }
            },
            hasConsoleProvider = { true },
            nativeTerminalBridge = object : JvmNativeTerminalBridge {
                override fun queryTerminalSize(): Pair<Int, Int>? = queriedSize
                override fun enterRawMode(): Boolean {
                    rawEnteredCount++
                    return true
                }
                override fun restoreRawMode(): Boolean {
                    rawRestoredCount++
                    return true
                }
            }
        )
        linuxDriver.enableRawMode()
        expect(rawEnteredCount).toEqual(1)

        expect(linuxDriver.terminalSize()).toEqual(110 to 36)
        val resizeEvents = linuxDriver.pollInput(timeoutMs = 0)
        expect(resizeEvents.any { it == CursesInputEvent.Resize(110, 36) }).toBe(true)

        // SIGWINCH triggers immediate size refresh on next pollInput
        queriedSize = 132 to 44
        KNodeProcess.emit("SIGWINCH")
        val sigwinchResize = linuxDriver.pollInput(timeoutMs = 0)
        expect(sigwinchResize.any { it == CursesInputEvent.Resize(132, 44) }).toBe(true)

        // Null native size falls back cleanly to COLUMNS / LINES
        queriedSize = null
        expect(linuxDriver.terminalSize()).toEqual(90 to 30)

        // Unavailable native bridge falls back safely
        val fallbackDriver = JvmCursesTerminalDriver(
            input = ByteArrayInputStream(ByteArray(0)),
            outputStream = ByteArrayOutputStream(),
            osNameProvider = { "Linux" },
            hasConsoleProvider = { true },
            nativeTerminalBridge = object : JvmNativeTerminalBridge {
                override fun queryTerminalSize(): Pair<Int, Int>? = null
                override fun enterRawMode(): Boolean = false
                override fun restoreRawMode(): Boolean = false
            }
        )
        fallbackDriver.enableRawMode()
        expect(fallbackDriver.terminalSize()).toEqual(80 to 24)
        fallbackDriver.restoreMode()
        fallbackDriver.close()

        linuxDriver.restoreMode()
        expect(rawRestoredCount).toEqual(1)
        linuxDriver.close()

        // 3. pollInput wait + InterruptedException catch
        val interruptDriver = JvmCursesTerminalDriver(
            input = ByteArrayInputStream(ByteArray(0)),
            outputStream = ByteArrayOutputStream()
        )
        Thread.currentThread().interrupt()
        val interruptedEvents = interruptDriver.pollInput(timeoutMs = 20)
        expect(interruptedEvents.isEmpty()).toBe(true)
        Thread.interrupted()
        interruptDriver.close()
    }
}
