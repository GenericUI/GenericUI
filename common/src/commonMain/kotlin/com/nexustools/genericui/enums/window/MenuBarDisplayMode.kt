package com.nexustools.genericui.enums.window

/**
 * Controls how a [com.nexustools.genericui.component.shell.Window] presents its attached
 * [com.nexustools.genericui.component.shell.MenuBar].
 */
enum class MenuBarDisplayMode {
    /** Always display the menu bar in the standard full-width slot below or integrated with the titlebar. */
    CLASSIC,

    /**
     * Compact IntelliJ IDEA-style titlebar hosting an expandable menu bar toggle button and an optional
     * centered toolbar slot (`Window.titleBarCenterContent`). Falls back to [CLASSIC] when the active
     * backend does not advertise [com.nexustools.genericui.window.TitleCapabilities.supportsTitleBarIntegration].
     */
    EXPANDABLE_IN_TITLEBAR,

    /**
     * Automatically selects [EXPANDABLE_IN_TITLEBAR] when supported by the active backend,
     * and falls back cleanly to [CLASSIC] otherwise.
     */
    AUTO
}
