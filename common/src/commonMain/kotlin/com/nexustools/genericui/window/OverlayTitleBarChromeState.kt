package com.nexustools.genericui.window

/**
 * Synchronized visual state of a native overlay titlebar (e.g., macOS traffic lights or floating PiP close button).
 */
data class OverlayTitleBarChromeState(
    val visible: Boolean,
    val alpha: Float,
    val transitionDurationMs: Int = 0,
    val heightPx: Int = 28,
    val showClose: Boolean = true,
    val showMinimize: Boolean = true,
    val showMaximize: Boolean = true,
    val titleText: String = "",
    val isFullscreen: Boolean = false
)
