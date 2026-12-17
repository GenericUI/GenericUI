package com.nexustools.genericui.event

import com.nexustools.genericui.core.AbstractComponent
import com.nexustools.genericui.threading.PlatformReentrantLock
import com.nexustools.genericui.threading.withLock
import kotlin.concurrent.Volatile

/**
 * Tracks active text-input focus across components and native widgets so global or
 * container shortcut key listeners do not fire when the user is typing in a text field or text area.
 */
object InputFocusManager {
    private val lock: PlatformReentrantLock = PlatformReentrantLock()
    private val LEGACY_NATIVE_TOKEN: Any = Any()
    private val activeNativeTextInputTokens: LinkedHashSet<Any> = LinkedHashSet()

    @Volatile
    var focusedComponent: AbstractComponent? = null

    var isNativeTextInputFocused: Boolean
        get() = lock.withLock { activeNativeTextInputTokens.isNotEmpty() }
        set(value) {
            setEditableInputFocused(value, LEGACY_NATIVE_TOKEN)
        }

    val isTypingInTextInput: Boolean
        get() = lock.withLock {
            activeNativeTextInputTokens.isNotEmpty() || (focusedComponent?.isTextInputComponent == true)
        }

    fun onComponentFocusChanged(component: AbstractComponent, focused: Boolean) {
        lock.withLock {
            if (focused) {
                focusedComponent = component
            } else if (focusedComponent === component) {
                focusedComponent = null
            }
        }
    }

    fun setEditableInputFocused(focused: Boolean, token: Any = LEGACY_NATIVE_TOKEN) {
        lock.withLock {
            if (focused) {
                activeNativeTextInputTokens.add(token)
            } else {
                activeNativeTextInputTokens.remove(token)
                if (activeNativeTextInputTokens.isEmpty() && focusedComponent?.isTextInputComponent == true) {
                    focusedComponent = null
                }
            }
        }
    }

    fun shouldIgnoreShortcutKeyEvent(event: KeyEvent, listenerOwner: AbstractComponent? = null): Boolean {
        if (listenerOwner?.isTextInputComponent == true) return false
        val ignoreWhenTyping = listenerOwner?.ignoreKeyEventsWhenTypingInTextInput ?: true
        return ignoreWhenTyping && (event.isTargetTextInput || isTypingInTextInput)
    }

    fun reset() {
        lock.withLock {
            focusedComponent = null
            activeNativeTextInputTokens.clear()
        }
    }
}
