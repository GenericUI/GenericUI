package com.nexustools.genericui.threading

internal actual class PlatformThreadLocalInt actual constructor() {
    private val local = ThreadLocal<Int>()

    actual fun get(): Int = local.get() ?: 0

    actual fun set(value: Int) {
        if (value == 0) {
            local.remove()
        } else {
            local.set(value)
        }
    }

    actual fun addAndGet(delta: Int): Int {
        val next = (local.get() ?: 0) + delta
        set(next)
        return next
    }
}
