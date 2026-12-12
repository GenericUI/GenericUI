package com.nexustools.genericui.curses.core

import com.nexustools.knode.loop.KNodeEventLoop

/**
 * Installs the host platform's KNode runtime ([com.nexustools.knode.runtime.KNodeProcess] backend,
 * dynamic library loader, and event-loop dispatcher/hook) for `:curses`.
 */
internal expect fun installCursesHostKNodeRuntime(eventLoop: KNodeEventLoop)
