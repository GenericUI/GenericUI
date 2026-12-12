package com.nexustools.genericui.curses.terminal

import java.io.BufferedOutputStream
import java.io.InputStream
import java.nio.charset.StandardCharsets

/**
 * Pure JVM ANSI VT [CursesTerminalDriver] with best-effort `stty` raw mode on Unix consoles,
 * non-blocking `InputStream` polling, and zero external native library dependencies.
 */
class JvmCursesTerminalDriver internal constructor(
    private val input: InputStream,
    outputStream: java.io.OutputStream,
    private val osNameProvider: () -> String = { System.getProperty("os.name").orEmpty() },
    private val envProvider: (String) -> String? = { name -> System.getenv(name) },
    private val hasConsoleProvider: () -> Boolean = { System.console() != null },
    private val processStarter: (List<String>) -> Process = { cmd ->
        ProcessBuilder(cmd)
            .redirectInput(ProcessBuilder.Redirect.INHERIT)
            .start()
    }
) : CursesTerminalDriver {

    @JvmOverloads
    constructor(
        input: InputStream = System.`in`,
        outputStream: java.io.OutputStream = System.out
    ) : this(
        input = input,
        outputStream = outputStream,
        osNameProvider = { System.getProperty("os.name").orEmpty() }
    )

    private val out = BufferedOutputStream(outputStream, 8192)
    private val parser = CursesInputParser()
    private var savedSttyState: String? = null
    private var inRawMode = false
    private var inAltScreen = false
    private var mouseEnabled = false
    private var lastCols = 80
    private var lastRows = 24

    override val colorDepth: CursesColorDepth by lazy { detectColorDepth() }

    private fun isWindowsOs(): Boolean =
        osNameProvider().lowercase().contains("win")

    private fun detectColorDepth(): CursesColorDepth {
        val colorTerm = envProvider("COLORTERM").orEmpty().lowercase()
        if (colorTerm.contains("truecolor") || colorTerm.contains("24bit") || envProvider("WT_SESSION") != null) {
            return CursesColorDepth.TRUECOLOR
        }
        val term = envProvider("TERM").orEmpty().lowercase()
        return when {
            term == "dumb" -> CursesColorDepth.MONOCHROME
            term.contains("256color") -> CursesColorDepth.ANSI_256
            term.contains("16color") -> CursesColorDepth.ANSI_16
            else -> CursesColorDepth.TRUECOLOR
        }
    }

    override fun enterAlternateScreen() {
        if (inAltScreen) return
        inAltScreen = true
        writeAnsi("\u001b[?1049h\u001b[?25l\u001b[?2004h")
    }

    override fun exitAlternateScreen() {
        if (!inAltScreen) return
        inAltScreen = false
        writeAnsi("\u001b[?2004l\u001b[?25h\u001b[?1049l")
    }

    override fun enableRawMode() {
        if (inRawMode) return
        if (!isWindowsOs() && hasConsoleProvider()) {
            savedSttyState = runStty("-g")
            runStty("raw", "-echo", "min", "0", "time", "0")
        }
        inRawMode = true
    }

    override fun restoreMode() {
        val saved = savedSttyState
        if (saved != null && !isWindowsOs()) {
            runStty(saved)
        }
        savedSttyState = null
        inRawMode = false
    }

    override fun enableMouseTracking() {
        if (mouseEnabled) return
        mouseEnabled = true
        writeAnsi("\u001b[?1000;1002;1006h")
    }

    override fun disableMouseTracking() {
        if (!mouseEnabled) return
        mouseEnabled = false
        writeAnsi("\u001b[?1006;1002;1000l")
    }

    override fun terminalSize(): Pair<Int, Int> {
        if (!isWindowsOs() && hasConsoleProvider()) {
            val sttySize = runStty("size")
            if (sttySize != null) {
                val parts = sttySize.trim().split(Regex("\\s+"))
                if (parts.size == 2) {
                    val rows = parts[0].toIntOrNull()
                    val cols = parts[1].toIntOrNull()
                    if (cols != null && cols > 0 && rows != null && rows > 0) {
                        return cols to rows
                    }
                }
            }
        }
        val cols = envProvider("COLUMNS")?.toIntOrNull()?.takeIf { it > 0 } ?: 80
        val rows = envProvider("LINES")?.toIntOrNull()?.takeIf { it > 0 } ?: 24
        return cols to rows
    }

    override fun writeAnsi(ansi: String) {
        if (ansi.isEmpty()) return
        val bytes = ansi.toByteArray(StandardCharsets.UTF_8)
        out.write(bytes)
        out.flush()
    }

    override fun pollInput(timeoutMs: Int): List<CursesInputEvent> {
        val events = mutableListOf<CursesInputEvent>()
        val (curCols, curRows) = terminalSize()
        if (curCols != lastCols || curRows != lastRows) {
            lastCols = curCols
            lastRows = curRows
            events.add(CursesInputEvent.Resize(curCols, curRows))
        }

        val deadline = System.currentTimeMillis() + timeoutMs.coerceAtLeast(0)
        while (input.available() <= 0 && System.currentTimeMillis() < deadline) {
            try {
                Thread.sleep(5L)
            } catch (_: InterruptedException) {
                break
            }
        }

        val avail = input.available()
        if (avail > 0) {
            val buf = ByteArray(avail.coerceIn(1, 4096))
            val readCount = input.read(buf, 0, buf.size)
            if (readCount > 0) {
                events.addAll(parser.feed(buf, readCount))
            }
        } else {
            events.addAll(parser.flushPendingEscape())
        }
        return events
    }

    private fun runStty(vararg args: String): String? = try {
        val process = processStarter(listOf("stty") + args)
        val output = process.inputStream.readBytes().toString(StandardCharsets.UTF_8).trim()
        val exitCode = process.waitFor()
        if (exitCode == 0) output else null
    } catch (_: Throwable) {
        null
    }
}
