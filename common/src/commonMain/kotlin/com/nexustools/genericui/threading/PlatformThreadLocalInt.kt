package com.nexustools.genericui.threading

internal expect class PlatformThreadLocalInt() {
    fun get(): Int
    fun set(value: Int)
    fun addAndGet(delta: Int): Int
}
