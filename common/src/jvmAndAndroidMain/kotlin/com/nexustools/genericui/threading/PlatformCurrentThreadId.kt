package com.nexustools.genericui.threading

@Suppress("DEPRECATION")
internal actual fun platformCurrentThreadId(): Long =
    Thread.currentThread().id
