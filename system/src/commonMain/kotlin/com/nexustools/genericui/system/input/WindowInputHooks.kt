package com.nexustools.genericui.system.input

import com.nexustools.genericui.core.Disposable
import com.nexustools.genericui.event.KeyEvent
import com.nexustools.genericui.threading.PlatformReentrantLock
import com.nexustools.genericui.threading.withLock

/**
 * Shared global window input hook registry for `:system` backends and extensions.
 *
 * Allows desktop window hosts and extensions (such as global shortcut handlers or input
 * controllers) to share a single generic, thread-safe key-interception pipeline without
 * toolkit- or extension-specific global key hooks.
 */
object WindowInputHooks {

    private class KeyInterceptorEntry(
        val interceptor: (KeyEvent) -> Boolean,
        var refCount: Int = 1
    )

    private val lock = PlatformReentrantLock()
    private val globalKeyInterceptors = mutableListOf<KeyInterceptorEntry>()

    /**
     * Registers a global [interceptor] invoked in registration order for incoming window key
     * events until the returned [Disposable] is disposed. Returns `true` from [interceptor] to
     * mark the event consumed and stop propagation to subsequent interceptors.
     */
    fun addGlobalKeyInterceptor(interceptor: (KeyEvent) -> Boolean): Disposable {
        val entry = lock.withLock {
            val existing = globalKeyInterceptors.firstOrNull { it.interceptor == interceptor }
            if (existing != null) {
                existing.refCount++
                existing
            } else {
                KeyInterceptorEntry(interceptor).also { globalKeyInterceptors.add(it) }
            }
        }
        return object : Disposable {
            private var disposed = false

            override val isDisposed: Boolean
                get() = lock.withLock { disposed || entry.refCount <= 0 }

            override fun dispose() {
                lock.withLock {
                    if (disposed) return
                    disposed = true
                    if (entry.refCount > 0) {
                        entry.refCount--
                        if (entry.refCount <= 0) {
                            globalKeyInterceptors.remove(entry)
                        }
                    }
                }
            }
        }
    }

    /**
     * Dispatches [event] to currently registered global key interceptors in order, returning
     * `true` as soon as an interceptor consumes the event.
     */
    fun dispatchGlobalKeyEvent(event: KeyEvent): Boolean {
        val snapshot = lock.withLock {
            if (globalKeyInterceptors.isEmpty()) {
                emptyList()
            } else {
                globalKeyInterceptors.map { it.interceptor }
            }
        }
        for (interceptor in snapshot) {
            if (interceptor(event)) return true
        }
        return false
    }

    /**
     * Removes all registered global key interceptors. Intended for test cleanup and lifecycle reset.
     */
    fun clear() {
        lock.withLock {
            for (entry in globalKeyInterceptors) {
                entry.refCount = 0
            }
            globalKeyInterceptors.clear()
        }
    }
}
