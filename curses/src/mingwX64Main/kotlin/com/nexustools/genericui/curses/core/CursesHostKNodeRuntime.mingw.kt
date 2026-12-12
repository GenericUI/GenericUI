package com.nexustools.genericui.curses.core

import com.nexustools.knode.desktop.windows.Win32DesktopRuntime
import com.nexustools.knode.loop.KNodeEventLoop

internal actual fun installCursesHostKNodeRuntime(eventLoop: KNodeEventLoop) {
    Win32DesktopRuntime.install(eventLoop = eventLoop, lazyDynamicLoading = false)
}
