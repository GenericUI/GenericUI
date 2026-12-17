package com.nexustools.genericui.event

/**
 * Declarative keyboard shortcut binding registered in a [KeyShortcutRegistry].
 *
 * [enabled] is evaluated synchronously during shortcut matching to determine whether the binding
 * is currently active (for example, whether a dismissible overlay or popover is open), allowing
 * synchronous key event consumption while [action] executes cleanly on the Logic thread.
 * [action] returns `true` if the event was handled.
 */
data class KeyShortcutBinding(
    val id: String,
    val shortcuts: List<KeyShortcut>,
    val allowInTextInput: Boolean = false,
    val priority: Int = 0,
    val enabled: () -> Boolean = { true },
    val action: (KeyEvent) -> Boolean
) {
    constructor(
        id: String,
        shortcut: KeyShortcut,
        allowInTextInput: Boolean = false,
        priority: Int = 0,
        enabled: () -> Boolean = { true },
        action: (KeyEvent) -> Boolean
    ) : this(
        id = id,
        shortcuts = listOf(shortcut),
        allowInTextInput = allowInTextInput,
        priority = priority,
        enabled = enabled,
        action = action
    )
}
