package com.nexustools.genericui.curses.terminal

/**
 * Normalized terminal input events emitted by [CursesInputParser] and [CursesTerminalDriver].
 */
sealed interface CursesInputEvent {

    enum class MouseAction {
        PRESS,
        RELEASE,
        MOVE,
        DRAG,
        WHEEL_UP,
        WHEEL_DOWN
    }

    data class Key(
        val key: String,
        val code: String = key,
        val char: String = "",
        val ctrl: Boolean = false,
        val alt: Boolean = false,
        val shift: Boolean = false,
        val meta: Boolean = false
    ) : CursesInputEvent

    data class Mouse(
        val x: Int,
        val y: Int,
        val button: Int,
        val action: MouseAction,
        val shift: Boolean = false,
        val alt: Boolean = false,
        val ctrl: Boolean = false
    ) : CursesInputEvent

    data class Resize(
        val cols: Int,
        val rows: Int
    ) : CursesInputEvent

    data class Paste(
        val text: String
    ) : CursesInputEvent
}
