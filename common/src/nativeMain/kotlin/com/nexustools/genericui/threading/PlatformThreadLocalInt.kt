@file:OptIn(kotlin.concurrent.atomics.ExperimentalAtomicApi::class)

package com.nexustools.genericui.threading

import kotlin.concurrent.atomics.AtomicLong
import kotlin.native.concurrent.ThreadLocal

@ThreadLocal
private object NativeThreadLocalIntStorage {
    val values: HashMap<Long, Int> = HashMap()
}

private val nextThreadLocalIntKey: AtomicLong = AtomicLong(1L)

internal actual class PlatformThreadLocalInt actual constructor() {
    private val key: Long = nextThreadLocalIntKey.fetchAndAdd(1L)

    actual fun get(): Int = NativeThreadLocalIntStorage.values[key] ?: 0

    actual fun set(value: Int) {
        if (value == 0) {
            NativeThreadLocalIntStorage.values.remove(key)
        } else {
            NativeThreadLocalIntStorage.values[key] = value
        }
    }

    actual fun addAndGet(delta: Int): Int {
        val next = get() + delta
        set(next)
        return next
    }
}
