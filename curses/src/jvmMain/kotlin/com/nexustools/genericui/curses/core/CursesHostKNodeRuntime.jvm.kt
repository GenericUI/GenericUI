package com.nexustools.genericui.curses.core

import com.nexustools.knode.desktop.jvm.JvmDesktopRuntime
import com.nexustools.knode.jvm.KNodeJvmRuntime
import com.nexustools.knode.loop.KNodeEventLoop

internal actual fun installCursesHostKNodeRuntime(eventLoop: KNodeEventLoop) {
    KNodeJvmRuntime.install(eventLoop = eventLoop, lazyDynamicLoading = false)
    JvmDesktopRuntime.install(eventLoop = eventLoop, lazyDynamicLoading = false)
}
