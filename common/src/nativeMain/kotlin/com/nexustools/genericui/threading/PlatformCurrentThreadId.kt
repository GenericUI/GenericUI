@file:OptIn(kotlin.concurrent.atomics.ExperimentalAtomicApi::class)

package com.nexustools.genericui.threading

import kotlin.concurrent.atomics.AtomicLong
import kotlin.native.concurrent.ThreadLocal

private val nextNativeThreadId: AtomicLong = AtomicLong(1L)

@ThreadLocal
private object NativeThreadIdentity {
    val id: Long = nextNativeThreadId.fetchAndAdd(1L)
}

internal actual fun platformCurrentThreadId(): Long =
    NativeThreadIdentity.id
