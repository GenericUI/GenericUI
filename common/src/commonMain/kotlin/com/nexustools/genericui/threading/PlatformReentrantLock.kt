package com.nexustools.genericui.threading

import com.nexustools.knode.runtime.KNodePlatformLock
import kotlin.contracts.ExperimentalContracts
import kotlin.contracts.InvocationKind
import kotlin.contracts.contract

internal class PlatformReentrantLock {
    @PublishedApi
    internal val delegate: KNodePlatformLock = KNodePlatformLock()
}

@OptIn(ExperimentalContracts::class)
internal inline fun <T> PlatformReentrantLock.withLock(block: () -> T): T {
    contract {
        callsInPlace(block, InvocationKind.EXACTLY_ONCE)
    }
    return delegate.withLock(block)
}
