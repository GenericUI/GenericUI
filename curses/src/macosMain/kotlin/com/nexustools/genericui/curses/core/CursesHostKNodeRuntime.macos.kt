package com.nexustools.genericui.curses.core

import com.nexustools.knode.desktop.macos.MacosDesktopRuntime
import com.nexustools.knode.loop.KNodeEventLoop

internal actual fun installCursesHostKNodeRuntime(eventLoop: KNodeEventLoop) {
    MacosDesktopRuntime.install(eventLoop = eventLoop, lazyDynamicLoading = false)
}
