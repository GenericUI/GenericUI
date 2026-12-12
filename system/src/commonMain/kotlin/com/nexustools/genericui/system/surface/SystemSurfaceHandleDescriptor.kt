package com.nexustools.genericui.system.surface

/**
 * Result returned by [SystemSurfaceWidgetHooks.createInteractiveSurfaceHandle], pairing the
 * backend-created surface widget/view handle with an optional toolkit or graphics API identifier.
 */
data class SystemSurfaceHandleDescriptor(
    val handle: Any,
    val apiName: String = ""
)
