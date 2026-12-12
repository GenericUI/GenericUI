package com.nexustools.genericui.curses

import com.nexustools.genericui.curses.terminal.CursesColorDepth
import com.nexustools.genericui.curses.terminal.CursesInputEvent
import com.nexustools.genericui.curses.terminal.JvmCursesTerminalDriver
import com.nexustools.knode.jest.dsl.JestSuite
import com.nexustools.knode.jest.dsl.JestSuiteNode
import com.nexustools.knode.jest.dsl.expect
import com.nexustools.knode.jest.dsl.jestSuite
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.io.OutputStream
import java.nio.charset.StandardCharsets

private class FakeSttyProcess(
    private val stdoutText: String,
    private val code: Int
) : Process() {
    override fun getOutputStream(): OutputStream = ByteArrayOutputStream()
    override fun getInputStream(): InputStream = ByteArrayInputStream(stdoutText.toByteArray(StandardCharsets.UTF_8))
    override fun getErrorStream(): InputStream = ByteArrayInputStream(ByteArray(0))
    override fun waitFor(): Int = code
    override fun exitValue(): Int = code
    override fun destroy() {}
}

@JestSuite
val wave9JvmCursesDriverSuite: JestSuiteNode = jestSuite("Wave9JvmCursesDriverTest") {

    it("covers JvmCursesTerminalDriver color depth branches, stty raw/restore, terminalSize, and interrupted pollInput", timeoutMs = 10_000L) {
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

        // 2. Non-Windows console + stty raw mode, restoreMode, terminalSize, and Resize event
        val sttyCalls = mutableListOf<List<String>>()
        var sttySizeReply = "36 110"
        var sttyExitCode = 0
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
            processStarter = { cmd ->
                sttyCalls.add(cmd)
                val out = if (cmd.contains("size")) sttySizeReply else "saved-stty-state"
                FakeSttyProcess(out, sttyExitCode)
            }
        )
        linuxDriver.enableRawMode()
        expect(sttyCalls.any { it.contains("-g") }).toBe(true)
        expect(sttyCalls.any { it.contains("raw") }).toBe(true)

        expect(linuxDriver.terminalSize()).toEqual(110 to 36)
        val resizeEvents = linuxDriver.pollInput(timeoutMs = 0)
        expect(resizeEvents.any { it == CursesInputEvent.Resize(110, 36) }).toBe(true)

        // Non-zero stty exit code falls back to COLUMNS / LINES
        sttyExitCode = 1
        expect(linuxDriver.terminalSize()).toEqual(90 to 30)

        // Throwing processStarter falls back safely
        val throwingDriver = JvmCursesTerminalDriver(
            input = ByteArrayInputStream(ByteArray(0)),
            outputStream = ByteArrayOutputStream(),
            osNameProvider = { "Linux" },
            hasConsoleProvider = { true },
            processStarter = { throw RuntimeException("stty missing") }
        )
        throwingDriver.enableRawMode()
        expect(throwingDriver.terminalSize()).toEqual(80 to 24)
        throwingDriver.restoreMode()

        sttyExitCode = 0
        linuxDriver.restoreMode()
        expect(sttyCalls.any { it.contains("saved-stty-state") }).toBe(true)

        // 3. pollInput sleep + InterruptedException catch
        val interruptDriver = JvmCursesTerminalDriver(
            input = ByteArrayInputStream(ByteArray(0)),
            outputStream = ByteArrayOutputStream()
        )
        Thread.currentThread().interrupt()
        val interruptedEvents = interruptDriver.pollInput(timeoutMs = 20)
        expect(interruptedEvents.isEmpty()).toBe(true)
        Thread.interrupted()
    }
}
