package com.nexustools.genericui.plugin

/**
 * Configuration block for `:extensions:ui:webviewdevtools`
 * (`genericui { extensions { webViewDevTools { ... } } }`).
 */
class GenericUiWebViewDevToolsExtensionSpec {
    var enabled: Boolean = true
    var defaultDockMode: String = "RIGHT"
    var enableInspectContextMenu: Boolean = true

    fun toOptionsMap(): Map<String, String> = linkedMapOf(
        OPTION_ENABLED to enabled.toString(),
        OPTION_DEFAULT_DOCK_MODE to defaultDockMode.trim().ifEmpty { "RIGHT" },
        OPTION_ENABLE_INSPECT_CONTEXT_MENU to enableInspectContextMenu.toString()
    )

    companion object {
        const val OPTION_ENABLED: String = "webViewDevTools.enabled"
        const val OPTION_DEFAULT_DOCK_MODE: String = "webViewDevTools.defaultDockMode"
        const val OPTION_ENABLE_INSPECT_CONTEXT_MENU: String = "webViewDevTools.enableInspectContextMenu"
    }
}
