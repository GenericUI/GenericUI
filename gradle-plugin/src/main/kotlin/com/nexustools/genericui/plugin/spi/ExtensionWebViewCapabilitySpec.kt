package com.nexustools.genericui.plugin.spi

/**
 * Declarative metadata linking an extension module or KNode capability to a corresponding
 * `webView { enable... }` option and Desktop `:webview` companion module.
 */
data class ExtensionWebViewCapabilitySpec(
    val optionKey: String,
    val specProperty: String,
    val defaultEnabled: Boolean = false,
    val companionModulePath: String,
    val pluginRegistrarFqn: String? = null,
    val triggerModulePath: String? = null,
    val enableTriggerOnWebViewOptIn: Boolean = true,
    val alsoRequiresExtensionPaths: List<String> = emptyList()
)
