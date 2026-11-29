package com.nexustools.genericui.system.surface

/**
 * Shared registration hooks allowing system UI backends (`:desktop`, `:curses`) to supply
 * interactive pixel-surface handles without coupling graphics or media extensions directly to a
 * single toolkit's classes.
 */
object SystemSurfaceWidgetHooks {
    var createCanvas2DHandleAndApiName: (() -> Pair<Any, String>)? = null
    var createInteractiveSurfaceHandle: ((role: String) -> Any)? = null
}
