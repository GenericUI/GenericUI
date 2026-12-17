package com.nexustools.genericui.threading

internal actual class PlatformThreadLocalInt actual constructor() {
    private var value: Int = 0

    actual fun get(): Int = value

    actual fun set(value: Int) {
        this.value = value
    }

    actual fun addAndGet(delta: Int): Int {
        value += delta
        return value
    }
}
