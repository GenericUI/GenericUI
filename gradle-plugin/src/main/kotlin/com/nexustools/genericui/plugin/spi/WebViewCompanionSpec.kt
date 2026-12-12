package com.nexustools.genericui.plugin.spi

/**
 * Declarative descriptor for a Desktop-only `:webview` companion module bridging a compatible
 * GenericUI extension into `:extensions:ui:webview`'s `WebViewFeaturePluginRegistry`.
 */
data class WebViewCompanionSpec(
    val extensionModulePath: String,
    val companionModulePath: String,
    val pluginRegistrarFqn: String,
    val optionFlagKey: String? = null,
    val defaultEnabled: Boolean = true
)
