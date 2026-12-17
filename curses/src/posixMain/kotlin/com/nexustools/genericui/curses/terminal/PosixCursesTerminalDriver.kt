@file:OptIn(kotlinx.cinterop.ExperimentalForeignApi::class)

package com.nexustools.genericui.curses.terminal

import kotlinx.cinterop.addressOf
import kotlinx.cinterop.alloc
import kotlinx.cinterop.convert
import kotlinx.cinterop.memScoped
import kotlinx.cinterop.ptr
import kotlinx.cinterop.set
import kotlinx.cinterop.toKString
import kotlinx.cinterop.usePinned
import platform.posix.ECHO
import platform.posix.ICANON
import platform.posix.ICRNL
import platform.posix.IEXTEN
import platform.posix.ISIG
import platform.posix.IXON
import platform.posix.OPOST
import platform.posix.POLLIN
import platform.posix.STDIN_FILENO
import platform.posix.STDOUT_FILENO
import platform.posix.TCSANOW
import platform.posix.TIOCGWINSZ
import platform.posix.VMIN
import platform.posix.VTIME
import platform.posix.getenv
import platform.posix.ioctl
import platform.posix.isatty
import platform.posix.memcpy
import platform.posix.poll
import platform.posix.pollfd
import platform.posix.read
import platform.posix.tcgetattr
import platform.posix.tcsetattr
import platform.posix.termios
import platform.posix.winsize
import platform.posix.write

/**
 * POSIX (`termios` + `ioctl(TIOCGWINSZ)` + `poll`/`read`) [CursesTerminalDriver] for Linux & macOS
 * with zero external `libncurses` native linking requirements.
 */
class PosixCursesTerminalDriver : CursesTerminalDriver {

    private var savedTermios: ByteArray? = null
    private var inRawMode = false
    private var inAltScreen = false
    private var mouseEnabled = false
    private var lastCols = 80
    private var lastRows = 24
    private val inputParser = CursesInputParser()

    override val colorDepth: CursesColorDepth by lazy { detectColorDepth() }

    private fun detectColorDepth(): CursesColorDepth {
        val colorTerm = getenv("COLORTERM")?.toKString()?.lowercase().orEmpty()
        if (colorTerm.contains("truecolor") || colorTerm.contains("24bit")) {
            return CursesColorDepth.TRUECOLOR
        }
        val term = getenv("TERM")?.toKString()?.lowercase().orEmpty()
        return when {
            term == "dumb" -> CursesColorDepth.MONOCHROME
            term.contains("256color") -> CursesColorDepth.ANSI_256
            term.contains("16color") || term == "linux" -> CursesColorDepth.ANSI_16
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
        if (inRawMode || isatty(STDIN_FILENO) == 0) return
        memScoped {
            val orig = alloc<termios>()
            if (tcgetattr(STDIN_FILENO, orig.ptr) != 0) return
            val structBytes = ByteArray(kotlinx.cinterop.sizeOf<termios>().toInt())
            structBytes.usePinned { pinned ->
                memcpy(pinned.addressOf(0), orig.ptr, structBytes.size.convert())
            }
            savedTermios = structBytes

            val raw = alloc<termios>()
            structBytes.usePinned { pinned ->
                memcpy(raw.ptr, pinned.addressOf(0), structBytes.size.convert())
            }
            val lMask = (ECHO.toULong() or ICANON.toULong() or ISIG.toULong() or IEXTEN.toULong()).inv()
            val iMask = (IXON.toULong() or ICRNL.toULong()).inv()
            val oMask = (OPOST.toULong()).inv()
            raw.c_lflag = (raw.c_lflag.toULong() and lMask).convert()
            raw.c_iflag = (raw.c_iflag.toULong() and iMask).convert()
            raw.c_oflag = (raw.c_oflag.toULong() and oMask).convert()
            raw.c_cc[VMIN] = 0u.convert()
            raw.c_cc[VTIME] = 0u.convert()

            if (tcsetattr(STDIN_FILENO, TCSANOW, raw.ptr) == 0) {
                inRawMode = true
            }
        }
    }

    override fun restoreMode() {
        val bytes = savedTermios ?: return
        if (isatty(STDIN_FILENO) != 0) {
            memScoped {
                val orig = alloc<termios>()
                bytes.usePinned { pinned ->
                    memcpy(orig.ptr, pinned.addressOf(0), bytes.size.convert())
                }
                tcsetattr(STDIN_FILENO, TCSANOW, orig.ptr)
            }
        }
        inRawMode = false
        savedTermios = null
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
        memScoped {
            val ws = alloc<winsize>()
            if (ioctl(STDOUT_FILENO, TIOCGWINSZ.convert(), ws.ptr) == 0) {
                val cols = ws.ws_col.toInt()
                val rows = ws.ws_row.toInt()
                if (cols > 0 && rows > 0) {
                    return cols to rows
                }
            }
        }
        val envCols = getenv("COLUMNS")?.toKString()?.toIntOrNull()?.takeIf { it > 0 } ?: 80
        val envRows = getenv("LINES")?.toKString()?.toIntOrNull()?.takeIf { it > 0 } ?: 24
        return envCols to envRows
    }

    override fun writeAnsi(ansi: String) {
        if (ansi.isEmpty()) return
        val bytes = ansi.encodeToByteArray()
        var offset = 0
        bytes.usePinned { pinned ->
            while (offset < bytes.size) {
                val written = write(STDOUT_FILENO, pinned.addressOf(offset), (bytes.size - offset).convert())
                if (written <= 0) break
                offset += written.toInt()
            }
        }
    }

    override fun pollInput(timeoutMs: Int): List<CursesInputEvent> {
        val events = mutableListOf<CursesInputEvent>()
        val (curCols, curRows) = terminalSize()
        if (curCols != lastCols || curRows != lastRows) {
            lastCols = curCols
            lastRows = curRows
            events.add(CursesInputEvent.Resize(curCols, curRows))
        }

        if (isatty(STDIN_FILENO) == 0) {
            return events
        }

        val ready = memScoped {
            val fds = alloc<pollfd>()
            fds.fd = STDIN_FILENO
            fds.events = POLLIN.convert()
            fds.revents = 0
            poll(fds.ptr, 1u.convert(), timeoutMs.coerceAtLeast(0))
        }

        if (ready > 0) {
            val buf = ByteArray(4096)
            val bytesRead = buf.usePinned { pinned ->
                read(STDIN_FILENO, pinned.addressOf(0), buf.size.convert()).toInt()
            }
            if (bytesRead > 0) {
                events.addAll(inputParser.feed(buf, bytesRead))
            }
        } else {
            events.addAll(inputParser.flushPendingEscape())
        }
        return events
    }
}
