package com.nexustools.genericui.curses.terminal

/**
 * Incremental VT / ANSI escape sequence parser decoding CSI keys, SS3 keys, SGR mouse events,
 * bracketed paste blocks, and UTF-8 / control characters into [CursesInputEvent] instances.
 */
class CursesInputParser {

    private val pending = StringBuilder()

    fun feed(bytes: ByteArray, length: Int = bytes.size): List<CursesInputEvent> {
        if (length <= 0) return emptyList()
        val text = bytes.decodeToString(0, length.coerceAtMost(bytes.size))
        return feedString(text)
    }

    fun feedString(text: String): List<CursesInputEvent> {
        if (text.isNotEmpty()) {
            pending.append(text)
        }
        return drain(flushEscape = false)
    }

    fun flushPendingEscape(): List<CursesInputEvent> = drain(flushEscape = true)

    fun clear() {
        pending.setLength(0)
    }

    private fun drain(flushEscape: Boolean): List<CursesInputEvent> {
        val events = mutableListOf<CursesInputEvent>()
        var idx = 0
        val src = pending.toString()

        loop@ while (idx < src.length) {
            val ch = src[idx]
            if (ch == '\u001b') {
                if (idx + 1 >= src.length) {
                    if (flushEscape) {
                        events.add(CursesInputEvent.Key(key = "Escape", code = "Escape"))
                        idx += 1
                    }
                    break@loop
                }
                val next = src[idx + 1]
                when (next) {
                    '[' -> {
                        if (src.startsWith("\u001b[200~", idx)) {
                            val endIdx = src.indexOf("\u001b[201~", idx + 6)
                            if (endIdx < 0) {
                                break@loop
                            }
                            events.add(CursesInputEvent.Paste(src.substring(idx + 6, endIdx)))
                            idx = endIdx + 6
                            continue@loop
                        }
                        val csiEnd = findCsiFinalIndex(src, idx + 2)
                        if (csiEnd < 0) {
                            break@loop
                        }
                        parseCsiSequence(src.substring(idx + 2, csiEnd), src[csiEnd])?.let(events::add)
                        idx = csiEnd + 1
                    }
                    'O' -> {
                        if (idx + 2 >= src.length) {
                            break@loop
                        }
                        parseSs3Sequence(src[idx + 2])?.let(events::add)
                        idx += 3
                    }
                    '\r', '\n' -> {
                        events.add(CursesInputEvent.Key(key = "Enter", code = "Enter", alt = true))
                        idx += 2
                    }
                    '\t' -> {
                        events.add(CursesInputEvent.Key(key = "Tab", code = "Tab", alt = true))
                        idx += 2
                    }
                    '\u007f', '\b' -> {
                        events.add(CursesInputEvent.Key(key = "Backspace", code = "Backspace", alt = true))
                        idx += 2
                    }
                    else -> {
                        val consumed = readGraphemeLength(src, idx + 1)
                        val glyph = src.substring(idx + 1, idx + 1 + consumed)
                        events.add(
                            CursesInputEvent.Key(
                                key = glyph,
                                code = keyCodeForChar(glyph),
                                char = glyph,
                                alt = true,
                                shift = glyph.length == 1 && glyph[0].isUpperCase()
                            )
                        )
                        idx += 1 + consumed
                    }
                }
            } else {
                when (ch) {
                    '\r', '\n' -> {
                        events.add(CursesInputEvent.Key(key = "Enter", code = "Enter", char = "\n"))
                        idx += 1
                        if (ch == '\r' && idx < src.length && src[idx] == '\n') {
                            idx += 1
                        }
                    }
                    '\t' -> {
                        events.add(CursesInputEvent.Key(key = "Tab", code = "Tab", char = "\t"))
                        idx += 1
                    }
                    '\u007f', '\b' -> {
                        events.add(CursesInputEvent.Key(key = "Backspace", code = "Backspace"))
                        idx += 1
                    }
                    else -> {
                        val codeInt = ch.code
                        if (codeInt in 1..26) {
                            val letter = ('a'.code + (codeInt - 1)).toChar().toString()
                            events.add(
                                CursesInputEvent.Key(
                                    key = letter,
                                    code = "Key${letter.uppercase()}",
                                    char = "",
                                    ctrl = true
                                )
                            )
                            idx += 1
                        } else {
                            val consumed = readGraphemeLength(src, idx)
                            val glyph = src.substring(idx, idx + consumed)
                            events.add(
                                CursesInputEvent.Key(
                                    key = glyph,
                                    code = keyCodeForChar(glyph),
                                    char = glyph,
                                    shift = glyph.length == 1 && glyph[0].isUpperCase()
                                )
                            )
                            idx += consumed
                        }
                    }
                }
            }
        }

        pending.setLength(0)
        if (idx < src.length) {
            pending.append(src, idx, src.length)
        }
        return events
    }

    private fun readGraphemeLength(src: String, start: Int): Int {
        if (start + 1 < src.length && src[start].isHighSurrogate() && src[start + 1].isLowSurrogate()) {
            return 2
        }
        return 1
    }

    private fun findCsiFinalIndex(src: String, start: Int): Int {
        var i = start
        while (i < src.length) {
            val c = src[i].code
            if (c in 0x40..0x7E) return i
            i++
        }
        return -1
    }

    private fun parseCsiSequence(params: String, finalChar: Char): CursesInputEvent? {
        if (params.startsWith("<")) {
            return parseSgrMouse(params.substring(1), finalChar)
        }
        if (finalChar == 'Z') {
            return CursesInputEvent.Key(key = "Tab", code = "Tab", shift = true)
        }
        val parts = if (params.isEmpty()) emptyList() else params.split(';')
        val modValue = if (parts.size >= 2) (parts[1].toIntOrNull() ?: 1) else 1
        val modMask = (modValue - 1).coerceAtLeast(0)
        val shift = (modMask and 1) != 0
        val alt = (modMask and 2) != 0
        val ctrl = (modMask and 4) != 0
        val meta = (modMask and 8) != 0

        val keyName = when (finalChar) {
            'A' -> "ArrowUp"
            'B' -> "ArrowDown"
            'C' -> "ArrowRight"
            'D' -> "ArrowLeft"
            'H' -> "Home"
            'F' -> "End"
            'P' -> "F1"
            'Q' -> "F2"
            'R' -> "F3"
            'S' -> "F4"
            '~' -> {
                when (parts.firstOrNull()?.toIntOrNull()) {
                    1, 7 -> "Home"
                    2 -> "Insert"
                    3 -> "Delete"
                    4, 8 -> "End"
                    5 -> "PageUp"
                    6 -> "PageDown"
                    11 -> "F1"
                    12 -> "F2"
                    13 -> "F3"
                    14 -> "F4"
                    15 -> "F5"
                    17 -> "F6"
                    18 -> "F7"
                    19 -> "F8"
                    20 -> "F9"
                    21 -> "F10"
                    23 -> "F11"
                    24 -> "F12"
                    else -> return null
                }
            }
            else -> return null
        }

        return CursesInputEvent.Key(
            key = keyName,
            code = keyName,
            ctrl = ctrl,
            alt = alt,
            shift = shift,
            meta = meta
        )
    }

    private fun parseSs3Sequence(finalChar: Char): CursesInputEvent? {
        val keyName = when (finalChar) {
            'A' -> "ArrowUp"
            'B' -> "ArrowDown"
            'C' -> "ArrowRight"
            'D' -> "ArrowLeft"
            'H' -> "Home"
            'F' -> "End"
            'P' -> "F1"
            'Q' -> "F2"
            'R' -> "F3"
            'S' -> "F4"
            else -> return null
        }
        return CursesInputEvent.Key(key = keyName, code = keyName)
    }

    private fun parseSgrMouse(body: String, finalChar: Char): CursesInputEvent? {
        if (finalChar != 'M' && finalChar != 'm') return null
        val parts = body.split(';')
        if (parts.size < 3) return null
        val cb = parts[0].toIntOrNull() ?: return null
        val x = (parts[1].toIntOrNull() ?: 1) - 1
        val y = (parts[2].toIntOrNull() ?: 1) - 1

        val shift = (cb and 4) != 0
        val alt = (cb and 8) != 0
        val ctrl = (cb and 16) != 0
        val isMotion = (cb and 32) != 0
        val isWheel = (cb and 64) != 0
        val lowButton = cb and 3

        val action: CursesInputEvent.MouseAction
        val button: Int
        when {
            isWheel -> {
                action = if ((cb and 1) == 0) {
                    CursesInputEvent.MouseAction.WHEEL_UP
                } else {
                    CursesInputEvent.MouseAction.WHEEL_DOWN
                }
                button = lowButton
            }
            finalChar == 'm' -> {
                action = CursesInputEvent.MouseAction.RELEASE
                button = lowButton
            }
            isMotion -> {
                action = if (lowButton == 3) {
                    CursesInputEvent.MouseAction.MOVE
                } else {
                    CursesInputEvent.MouseAction.DRAG
                }
                button = if (lowButton == 3) -1 else lowButton
            }
            else -> {
                action = CursesInputEvent.MouseAction.PRESS
                button = lowButton
            }
        }

        return CursesInputEvent.Mouse(
            x = x.coerceAtLeast(0),
            y = y.coerceAtLeast(0),
            button = button,
            action = action,
            shift = shift,
            alt = alt,
            ctrl = ctrl
        )
    }

    private fun keyCodeForChar(glyph: String): String {
        if (glyph == " ") return "Space"
        if (glyph.length == 1) {
            val ch = glyph[0]
            if (ch in 'a'..'z' || ch in 'A'..'Z') return "Key${ch.uppercaseChar()}"
            if (ch in '0'..'9') return "Digit$ch"
        }
        return glyph
    }
}
