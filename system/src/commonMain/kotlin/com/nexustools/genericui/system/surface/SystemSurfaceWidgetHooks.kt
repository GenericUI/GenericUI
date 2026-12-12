package com.nexustools.genericui.system.surface

/**
 * Shared registration hooks allowing system UI backends (`:desktop`, `:curses`) to supply
 * interactive pixel-surface handles without coupling surface-providing consumers or extensions
 * directly to a single toolkit's classes.
 */
object SystemSurfaceWidgetHooks {
    var createInteractiveSurfaceHandle: ((role: String) -> SystemSurfaceHandleDescriptor)? = null
}
