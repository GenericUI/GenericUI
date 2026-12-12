package com.nexustools.genericui.curses.core

import com.nexustools.knode.desktop.linux.LinuxDesktopRuntime
import com.nexustools.knode.loop.KNodeEventLoop

internal actual fun installCursesHostKNodeRuntime(eventLoop: KNodeEventLoop) {
    LinuxDesktopRuntime.install(eventLoop = eventLoop, lazyDynamicLoading = false)
}
