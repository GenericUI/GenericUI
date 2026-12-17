package com.nexustools.genericui.event

/**
 * Keyboard event payload for key down / key up listeners.
 */
data class KeyEvent(
    val key: String,
    val code: String = key,
    val keyCode: Int = 0,
    val shiftKey: Boolean = false,
    val ctrlKey: Boolean = false,
    val altKey: Boolean = false,
    val metaKey: Boolean = false,
    val isRepeat: Boolean = false,
    val isTargetTextInput: Boolean = false,
    val fnKey: Boolean = false
) {
    private var propagationStopped: Boolean = false
    private var defaultPrevented: Boolean = false

    val isPropagationStopped: Boolean
        get() = propagationStopped

    val isDefaultPrevented: Boolean
        get() = defaultPrevented

    val isCommandOrCtrl: Boolean
        get() = ctrlKey || metaKey

    fun stopPropagation() {
        propagationStopped = true
    }

    fun preventDefault() {
        defaultPrevented = true
    }

    companion object {
        fun normalizeKeyName(raw: String): String {
            if (raw == " ") return " "
            val trimmed = raw.trim()
            if (trimmed.isEmpty()) return ""
            return when (val lower = trimmed.lowercase()) {
                "space", "spacebar" -> " "
                "left", "arrowleft" -> "ArrowLeft"
                "right", "arrowright" -> "ArrowRight"
                "up", "arrowup" -> "ArrowUp"
                "down", "arrowdown" -> "ArrowDown"
                "esc", "escape" -> "Escape"
                "return", "enter" -> "Enter"
                "backspace" -> "Backspace"
                "delete", "del" -> "Delete"
                "home" -> "Home"
                "end" -> "End"
                "pageup", "pgup" -> "PageUp"
                "pagedown", "pgdn" -> "PageDown"
                "tab" -> "Tab"
                else -> {
                    if (lower.length in 2..3 && lower[0] == 'f') {
                        val fnNumber = lower.substring(1).toIntOrNull()
                        if (fnNumber != null && fnNumber in 1..24) {
                            return "F$fnNumber"
                        }
                    }
                    trimmed
                }
            }
        }
    }
}
