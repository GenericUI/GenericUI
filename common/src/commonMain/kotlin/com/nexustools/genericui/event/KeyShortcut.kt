package com.nexustools.genericui.event

/**
 * Cross-platform keyboard accelerator shortcut (e.g., `Ctrl+S` / `Cmd+S`, `Ctrl+Shift+Z`, `V`, `Delete`).
 */
data class KeyShortcut(
    val key: String,
    val ctrlOrCmd: Boolean = true,
    val shift: Boolean = false,
    val alt: Boolean = false,
    val displayText: String? = null,
    val ctrl: Boolean = false,
    val meta: Boolean = false,
    val fn: Boolean = false,
    val allowRepeat: Boolean = false
) {
    fun matches(event: KeyEvent, isApplePlatform: Boolean): Boolean {
        if (event.isRepeat && !allowRepeat) return false
        val expectedCtrl = ctrl || (ctrlOrCmd && !isApplePlatform)
        val expectedMeta = meta || (ctrlOrCmd && isApplePlatform)
        if (event.ctrlKey != expectedCtrl) return false
        if (event.metaKey != expectedMeta) return false
        if (event.shiftKey != shift) return false
        if (event.altKey != alt) return false
        if (event.fnKey != fn) return false
        val expectedKey = KeyEvent.normalizeKeyName(key)
        val actualKey = KeyEvent.normalizeKeyName(event.key)
        if (expectedKey.isEmpty() || actualKey.isEmpty()) return false
        if (expectedKey.length == 1 && actualKey.length == 1) {
            val c1 = expectedKey[0]
            val c2 = actualKey[0]
            if (isAsciiLetter(c1) && isAsciiLetter(c2)) {
                return c1.lowercaseChar() == c2.lowercaseChar()
            }
            return c1 == c2
        }
        return expectedKey == actualKey
    }

    fun format(isApplePlatform: Boolean): String {
        val parts = ArrayList<String>(6)
        val expectedCtrl = ctrl || (ctrlOrCmd && !isApplePlatform)
        val expectedMeta = meta || (ctrlOrCmd && isApplePlatform)
        if (fn) parts.add("Fn")
        if (expectedCtrl) parts.add("Ctrl")
        if (alt) parts.add(if (isApplePlatform) "Option" else "Alt")
        if (shift) parts.add("Shift")
        if (expectedMeta) parts.add(if (isApplePlatform) "Cmd" else "Meta")
        val normalized = KeyEvent.normalizeKeyName(key)
        val keyLabel = when {
            normalized == " " -> "Space"
            normalized.length == 1 && normalized[0] in 'a'..'z' -> normalized.uppercase()
            else -> normalized
        }
        parts.add(keyLabel)
        return parts.joinToString("+")
    }

    override fun toString(): String {
        if (!displayText.isNullOrBlank()) {
            return displayText
        }
        return format(isApplePlatform = false)
    }

    companion object {
        private fun isAsciiLetter(ch: Char): Boolean =
            ch in 'a'..'z' || ch in 'A'..'Z'

        fun bare(key: String, allowRepeat: Boolean = false): KeyShortcut =
            KeyShortcut(
                key = key,
                ctrlOrCmd = false,
                allowRepeat = allowRepeat
            )

        fun alt(key: String, shift: Boolean = false, allowRepeat: Boolean = false): KeyShortcut =
            KeyShortcut(
                key = key,
                ctrlOrCmd = false,
                shift = shift,
                alt = true,
                allowRepeat = allowRepeat
            )

        fun ctrlCmd(
            key: String,
            shift: Boolean = false,
            alt: Boolean = false,
            allowRepeat: Boolean = false
        ): KeyShortcut =
            KeyShortcut(
                key = key,
                ctrlOrCmd = true,
                shift = shift,
                alt = alt,
                allowRepeat = allowRepeat
            )

        fun fn(
            key: String,
            ctrl: Boolean = false,
            meta: Boolean = false,
            shift: Boolean = false,
            alt: Boolean = false,
            allowRepeat: Boolean = false
        ): KeyShortcut =
            KeyShortcut(
                key = key,
                ctrlOrCmd = false,
                shift = shift,
                alt = alt,
                ctrl = ctrl,
                meta = meta,
                fn = true,
                allowRepeat = allowRepeat
            )

        fun parse(raw: String?): KeyShortcut? {
            val trimmed = raw?.trim().orEmpty()
            if (trimmed.isEmpty()) return null
            if (trimmed == "+") {
                return KeyShortcut(key = "+", ctrlOrCmd = false, shift = false, alt = false, displayText = "+")
            }
            val modifierTokens: List<String>
            val rawKeyToken: String
            if (trimmed.endsWith("+")) {
                if (!trimmed.endsWith("++")) return null
                modifierTokens = trimmed.dropLast(2).split('+').map { it.trim() }.filter { it.isNotEmpty() }
                rawKeyToken = "+"
            } else {
                val tokens = trimmed.split('+').map { it.trim() }.filter { it.isNotEmpty() }
                if (tokens.isEmpty()) return null
                modifierTokens = tokens.dropLast(1)
                rawKeyToken = tokens.last()
            }
            val normalizedKey = KeyEvent.normalizeKeyName(rawKeyToken)
            if (normalizedKey.isEmpty()) return null

            var hasCtrl = false
            var hasCmdOrMeta = false
            var hasCtrlOrCmd = false
            var shift = false
            var alt = false
            var fn = false
            for (token in modifierTokens) {
                when (token.lowercase()) {
                    "ctrl", "control" -> hasCtrl = true
                    "cmd", "command", "meta", "super" -> hasCmdOrMeta = true
                    "ctrlorcmd", "cmdorctrl", "ctrlormeta", "mod" -> hasCtrlOrCmd = true
                    "shift" -> shift = true
                    "alt", "option", "opt" -> alt = true
                    "fn" -> fn = true
                }
            }
            val resolvedCtrlOrCmd: Boolean
            val resolvedCtrl: Boolean
            val resolvedMeta: Boolean
            if (hasCtrlOrCmd) {
                resolvedCtrlOrCmd = true
                resolvedCtrl = hasCtrl
                resolvedMeta = hasCmdOrMeta
            } else if (hasCtrl && hasCmdOrMeta) {
                resolvedCtrlOrCmd = false
                resolvedCtrl = true
                resolvedMeta = true
            } else if (hasCtrl || hasCmdOrMeta) {
                resolvedCtrlOrCmd = true
                resolvedCtrl = false
                resolvedMeta = false
            } else {
                resolvedCtrlOrCmd = false
                resolvedCtrl = false
                resolvedMeta = false
            }
            return KeyShortcut(
                key = normalizedKey,
                ctrlOrCmd = resolvedCtrlOrCmd,
                shift = shift,
                alt = alt,
                displayText = trimmed,
                ctrl = resolvedCtrl,
                meta = resolvedMeta,
                fn = fn
            )
        }
    }
}
