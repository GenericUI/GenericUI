@file:OptIn(kotlinx.cinterop.ExperimentalForeignApi::class)

package com.nexustools.genericui.curses.terminal

import kotlinx.cinterop.UIntVar
import kotlinx.cinterop.addressOf
import kotlinx.cinterop.alloc
import kotlinx.cinterop.allocArray
import kotlinx.cinterop.convert
import kotlinx.cinterop.get
import kotlinx.cinterop.memScoped
import kotlinx.cinterop.ptr
import kotlinx.cinterop.toKString
import kotlinx.cinterop.usePinned
import kotlinx.cinterop.value
import platform.posix.getenv
import platform.windows.CONSOLE_SCREEN_BUFFER_INFO
import platform.windows.DWORDVar
import platform.windows.ENABLE_EXTENDED_FLAGS
import platform.windows.ENABLE_MOUSE_INPUT
import platform.windows.ENABLE_PROCESSED_OUTPUT
import platform.windows.ENABLE_VIRTUAL_TERMINAL_INPUT
import platform.windows.ENABLE_VIRTUAL_TERMINAL_PROCESSING
import platform.windows.ENABLE_WINDOW_INPUT
import platform.windows.GetConsoleMode
import platform.windows.GetConsoleScreenBufferInfo
import platform.windows.GetNumberOfConsoleInputEvents
import platform.windows.GetStdHandle
import platform.windows.HANDLE
import platform.windows.INPUT_RECORD
import platform.windows.INVALID_HANDLE_VALUE
import platform.windows.KEY_EVENT
import platform.windows.LEFT_ALT_PRESSED
import platform.windows.LEFT_CTRL_PRESSED
import platform.windows.MOUSE_EVENT
import platform.windows.MOUSE_MOVED
import platform.windows.MOUSE_WHEELED
import platform.windows.RIGHT_ALT_PRESSED
import platform.windows.RIGHT_CTRL_PRESSED
import platform.windows.ReadConsoleInputW
import platform.windows.SHIFT_PRESSED
import platform.windows.STD_INPUT_HANDLE
import platform.windows.STD_OUTPUT_HANDLE
import platform.windows.SetConsoleMode
import platform.windows.VK_BACK
import platform.windows.VK_DELETE
import platform.windows.VK_DOWN
import platform.windows.VK_END
import platform.windows.VK_ESCAPE
import platform.windows.VK_F1
import platform.windows.VK_F10
import platform.windows.VK_F11
import platform.windows.VK_F12
import platform.windows.VK_F2
import platform.windows.VK_F3
import platform.windows.VK_F4
import platform.windows.VK_F5
import platform.windows.VK_F6
import platform.windows.VK_F7
import platform.windows.VK_F8
import platform.windows.VK_F9
import platform.windows.VK_HOME
import platform.windows.VK_INSERT
import platform.windows.VK_LEFT
import platform.windows.VK_NEXT
import platform.windows.VK_PRIOR
import platform.windows.VK_RETURN
import platform.windows.VK_RIGHT
import platform.windows.VK_TAB
import platform.windows.VK_UP
import platform.windows.WAIT_OBJECT_0
import platform.windows.WINDOW_BUFFER_SIZE_EVENT
import platform.windows.WaitForSingleObject
import platform.windows.WriteFile

/**
 * Windows Console API (`ENABLE_VIRTUAL_TERMINAL_PROCESSING`, `ReadConsoleInputW`,
 * `GetConsoleScreenBufferInfo`) [CursesTerminalDriver] for `mingwX64` with zero external DLLs.
 */
class WindowsConsoleCursesTerminalDriver : CursesTerminalDriver {

    private var savedInMode: UInt? = null
    private var savedOutMode: UInt? = null
    private var inRawMode = false
    private var inAltScreen = false
    private var mouseEnabled = false
    private var lastCols = 80
    private var lastRows = 24
    private val inputParser = CursesInputParser()

    override val colorDepth: CursesColorDepth = CursesColorDepth.TRUECOLOR

    private fun stdoutHandle(): HANDLE? {
        val h = GetStdHandle(STD_OUTPUT_HANDLE)
        return if (h == null || h == INVALID_HANDLE_VALUE) null else h
    }

    private fun stdinHandle(): HANDLE? {
        val h = GetStdHandle(STD_INPUT_HANDLE)
        return if (h == null || h == INVALID_HANDLE_VALUE) null else h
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
        val hIn = stdinHandle()
        val hOut = stdoutHandle()
        memScoped {
            if (hOut != null) {
                val modeOut = alloc<DWORDVar>()
                if (GetConsoleMode(hOut, modeOut.ptr) != 0) {
                    savedOutMode = modeOut.value
                    val nextOut = modeOut.value or
                        ENABLE_PROCESSED_OUTPUT.toUInt() or
                        ENABLE_VIRTUAL_TERMINAL_PROCESSING.toUInt()
                    SetConsoleMode(hOut, nextOut)
                }
            }
            if (hIn != null) {
                val modeIn = alloc<DWORDVar>()
                if (GetConsoleMode(hIn, modeIn.ptr) != 0) {
                    savedInMode = modeIn.value
                    var nextIn = ENABLE_WINDOW_INPUT.toUInt() or
                        ENABLE_EXTENDED_FLAGS.toUInt() or
                        ENABLE_VIRTUAL_TERMINAL_INPUT.toUInt()
                    if (mouseEnabled) {
                        nextIn = nextIn or ENABLE_MOUSE_INPUT.toUInt()
                    }
                    SetConsoleMode(hIn, nextIn)
                    inRawMode = true
                }
            }
        }
    }

    override fun restoreMode() {
        val hIn = stdinHandle()
        val hOut = stdoutHandle()
        savedInMode?.let { mode -> if (hIn != null) SetConsoleMode(hIn, mode) }
        savedOutMode?.let { mode -> if (hOut != null) SetConsoleMode(hOut, mode) }
        inRawMode = false
        savedInMode = null
        savedOutMode = null
    }

    override fun enableMouseTracking() {
        if (mouseEnabled) return
        mouseEnabled = true
        val hIn = stdinHandle()
        if (hIn != null) {
            memScoped {
                val mode = alloc<DWORDVar>()
                if (GetConsoleMode(hIn, mode.ptr) != 0) {
                    SetConsoleMode(hIn, mode.value or ENABLE_MOUSE_INPUT.toUInt() or ENABLE_EXTENDED_FLAGS.toUInt())
                }
            }
        }
        writeAnsi("\u001b[?1000;1002;1006h")
    }

    override fun disableMouseTracking() {
        if (!mouseEnabled) return
        mouseEnabled = false
        val hIn = stdinHandle()
        if (hIn != null) {
            memScoped {
                val mode = alloc<DWORDVar>()
                if (GetConsoleMode(hIn, mode.ptr) != 0) {
                    SetConsoleMode(hIn, mode.value and ENABLE_MOUSE_INPUT.toUInt().inv())
                }
            }
        }
        writeAnsi("\u001b[?1006;1002;1000l")
    }

    override fun terminalSize(): Pair<Int, Int> {
        val hOut = stdoutHandle()
        if (hOut != null) {
            memScoped {
                val info = alloc<CONSOLE_SCREEN_BUFFER_INFO>()
                if (GetConsoleScreenBufferInfo(hOut, info.ptr) != 0) {
                    val cols = info.srWindow.Right.toInt() - info.srWindow.Left.toInt() + 1
                    val rows = info.srWindow.Bottom.toInt() - info.srWindow.Top.toInt() + 1
                    if (cols > 0 && rows > 0) {
                        return cols to rows
                    }
                }
            }
        }
        val envCols = getenv("COLUMNS")?.toKString()?.toIntOrNull()?.takeIf { it > 0 } ?: 80
        val envRows = getenv("LINES")?.toKString()?.toIntOrNull()?.takeIf { it > 0 } ?: 24
        return envCols to envRows
    }

    override fun writeAnsi(ansi: String) {
        if (ansi.isEmpty()) return
        val hOut = stdoutHandle() ?: return
        val bytes = ansi.encodeToByteArray()
        memScoped {
            val written = alloc<UIntVar>()
            bytes.usePinned { pinned ->
                WriteFile(
                    hOut,
                    pinned.addressOf(0),
                    bytes.size.convert(),
                    written.ptr,
                    null
                )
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

        val hIn = stdinHandle() ?: return events
        val hasConsole = memScoped {
            val mode = alloc<DWORDVar>()
            GetConsoleMode(hIn, mode.ptr) != 0
        }
        if (!hasConsole) return events

        val waitResult = WaitForSingleObject(hIn, timeoutMs.coerceAtLeast(0).convert())
        if (waitResult != WAIT_OBJECT_0) {
            events.addAll(inputParser.flushPendingEscape())
            return events
        }

        memScoped {
            val pendingCount = alloc<UIntVar>()
            if (GetNumberOfConsoleInputEvents(hIn, pendingCount.ptr) == 0 || pendingCount.value == 0u) {
                return events
            }
            val batchSize = pendingCount.value.toInt().coerceIn(1, 64)
            val records = allocArray<INPUT_RECORD>(batchSize)
            val readCount = alloc<UIntVar>()
            if (ReadConsoleInputW(hIn, records, batchSize.convert(), readCount.ptr) == 0) {
                return events
            }

            val textChunk = StringBuilder()
            fun flushTextChunk() {
                if (textChunk.isNotEmpty()) {
                    events.addAll(inputParser.feedString(textChunk.toString()))
                    textChunk.setLength(0)
                }
            }

            for (i in 0 until readCount.value.toInt()) {
                val rec = records[i]
                when (rec.EventType.toInt()) {
                    KEY_EVENT -> {
                        val keyRec = rec.Event.KeyEvent
                        if (keyRec.bKeyDown == 0) continue
                        val unicodeChar = keyRec.uChar.UnicodeChar.toInt()
                        if (unicodeChar != 0) {
                            textChunk.append(unicodeChar.toChar())
                        } else {
                            flushTextChunk()
                            translateVirtualKey(
                                vk = keyRec.wVirtualKeyCode.toInt(),
                                ctrlState = keyRec.dwControlKeyState.toInt()
                            )?.let(events::add)
                        }
                    }
                    MOUSE_EVENT -> {
                        flushTextChunk()
                        val mouseRec = rec.Event.MouseEvent
                        val ctrlState = mouseRec.dwControlKeyState.toInt()
                        val flags = mouseRec.dwEventFlags.toInt()
                        val buttonState = mouseRec.dwButtonState.toInt()
                        val shift = (ctrlState and SHIFT_PRESSED) != 0
                        val alt = (ctrlState and (LEFT_ALT_PRESSED or RIGHT_ALT_PRESSED)) != 0
                        val ctrl = (ctrlState and (LEFT_CTRL_PRESSED or RIGHT_CTRL_PRESSED)) != 0

                        val action = when {
                            (flags and MOUSE_WHEELED) != 0 -> {
                                val delta = (buttonState ushr 16).toShort().toInt()
                                if (delta >= 0) {
                                    CursesInputEvent.MouseAction.WHEEL_UP
                                } else {
                                    CursesInputEvent.MouseAction.WHEEL_DOWN
                                }
                            }
                            (flags and MOUSE_MOVED) != 0 -> {
                                if (buttonState != 0) {
                                    CursesInputEvent.MouseAction.DRAG
                                } else {
                                    CursesInputEvent.MouseAction.MOVE
                                }
                            }
                            buttonState == 0 -> CursesInputEvent.MouseAction.RELEASE
                            else -> CursesInputEvent.MouseAction.PRESS
                        }
                        val button = when {
                            (buttonState and 0x1) != 0 -> 0
                            (buttonState and 0x2) != 0 -> 2
                            (buttonState and 0x4) != 0 -> 1
                            else -> 0
                        }
                        events.add(
                            CursesInputEvent.Mouse(
                                x = mouseRec.dwMousePosition.X.toInt().coerceAtLeast(0),
                                y = mouseRec.dwMousePosition.Y.toInt().coerceAtLeast(0),
                                button = button,
                                action = action,
                                shift = shift,
                                alt = alt,
                                ctrl = ctrl
                            )
                        )
                    }
                    WINDOW_BUFFER_SIZE_EVENT -> {
                        flushTextChunk()
                        val (cols, rows) = terminalSize()
                        if (cols != lastCols || rows != lastRows) {
                            lastCols = cols
                            lastRows = rows
                            events.add(CursesInputEvent.Resize(cols, rows))
                        }
                    }
                }
            }
            flushTextChunk()
            events.addAll(inputParser.flushPendingEscape())
        }
        return events
    }

    private fun translateVirtualKey(vk: Int, ctrlState: Int): CursesInputEvent.Key? {
        val name = when (vk) {
            VK_UP -> "ArrowUp"
            VK_DOWN -> "ArrowDown"
            VK_LEFT -> "ArrowLeft"
            VK_RIGHT -> "ArrowRight"
            VK_HOME -> "Home"
            VK_END -> "End"
            VK_PRIOR -> "PageUp"
            VK_NEXT -> "PageDown"
            VK_INSERT -> "Insert"
            VK_DELETE -> "Delete"
            VK_RETURN -> "Enter"
            VK_TAB -> "Tab"
            VK_BACK -> "Backspace"
            VK_ESCAPE -> "Escape"
            VK_F1 -> "F1"
            VK_F2 -> "F2"
            VK_F3 -> "F3"
            VK_F4 -> "F4"
            VK_F5 -> "F5"
            VK_F6 -> "F6"
            VK_F7 -> "F7"
            VK_F8 -> "F8"
            VK_F9 -> "F9"
            VK_F10 -> "F10"
            VK_F11 -> "F11"
            VK_F12 -> "F12"
            else -> return null
        }
        return CursesInputEvent.Key(
            key = name,
            code = name,
            shift = (ctrlState and SHIFT_PRESSED) != 0,
            alt = (ctrlState and (LEFT_ALT_PRESSED or RIGHT_ALT_PRESSED)) != 0,
            ctrl = (ctrlState and (LEFT_CTRL_PRESSED or RIGHT_CTRL_PRESSED)) != 0
        )
    }
}
