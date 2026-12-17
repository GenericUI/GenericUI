package com.nexustools.genericui.event

import com.nexustools.genericui.core.Disposable
import com.nexustools.genericui.threading.PlatformReentrantLock
import com.nexustools.genericui.threading.withLock

/**
 * Thread-safe registry of [KeyShortcutBinding] entries scoped to a component, fragment, or window.
 *
 * Matching evaluates bindings in descending [KeyShortcutBinding.priority] order and breaks ties
 * in reverse registration order (most recently registered binding wins).
 */
class KeyShortcutRegistry {
    private class RegisteredEntry(
        val binding: KeyShortcutBinding,
        val registrationOrder: Long
    )

    private val lock: PlatformReentrantLock = PlatformReentrantLock()
    private val entries: MutableList<RegisteredEntry> = mutableListOf()
    private var nextRegistrationOrder: Long = 0L
    private var sortedSnapshotCache: List<KeyShortcutBinding>? = null

    fun register(binding: KeyShortcutBinding): Disposable {
        val registeredEntry = lock.withLock {
            entries.removeAll { it.binding.id == binding.id }
            val entry = RegisteredEntry(
                binding = binding,
                registrationOrder = ++nextRegistrationOrder
            )
            entries.add(entry)
            sortedSnapshotCache = null
            entry
        }
        return object : Disposable {
            override var isDisposed: Boolean = false
                private set

            override fun dispose() {
                if (isDisposed) return
                isDisposed = true
                lock.withLock {
                    if (entries.removeAll { it === registeredEntry }) {
                        sortedSnapshotCache = null
                    }
                }
            }
        }
    }

    fun unregister(id: String): Boolean = lock.withLock {
        val removed = entries.removeAll { it.binding.id == id }
        if (removed) {
            sortedSnapshotCache = null
        }
        removed
    }

    fun clear() {
        lock.withLock {
            if (entries.isNotEmpty()) {
                entries.clear()
                sortedSnapshotCache = null
            }
        }
    }

    fun bindings(): List<KeyShortcutBinding> = sortedBindingsSnapshot()

    fun findMatch(
        event: KeyEvent,
        isApplePlatform: Boolean,
        isTextInputFocused: Boolean
    ): KeyShortcutBinding? {
        val candidates = sortedBindingsSnapshot()
        for (binding in candidates) {
            if (isTextInputFocused && !binding.allowInTextInput) continue
            if (!binding.enabled()) continue
            if (binding.shortcuts.any { it.matches(event, isApplePlatform) }) {
                return binding
            }
        }
        return null
    }

    private fun sortedBindingsSnapshot(): List<KeyShortcutBinding> = lock.withLock {
        sortedSnapshotCache?.let { return@withLock it }
        if (entries.isEmpty()) {
            emptyList<KeyShortcutBinding>().also { sortedSnapshotCache = it }
        } else {
            entries
                .sortedWith { a, b ->
                    val priorityCmp = b.binding.priority.compareTo(a.binding.priority)
                    if (priorityCmp != 0) priorityCmp else b.registrationOrder.compareTo(a.registrationOrder)
                }
                .map { it.binding }
                .also { sortedSnapshotCache = it }
        }
    }
}
