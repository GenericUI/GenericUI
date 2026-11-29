package com.nexustools.genericui.plugin.spi

import com.nexustools.genericui.plugin.GenericUiVariantScope
import com.nexustools.genericui.plugin.GenericUiWebViewDevToolsExtensionSpec

/**
 * Built-in SPI contributor for `:extensions:ui:webviewdevtools`.
 *
 * Contributes `:extensions:ui:webviewdevtools` across all targets and auto-wires
 * `webview.enableDevTools` alongside `webviewdevtools.*` configuration properties into
 * `GenericUiExtensionRegistry` whenever both `:extensions:ui:webview` and
 * `:extensions:ui:webviewdevtools` are enabled.
 */
object WebViewDevToolsExtensionContributor : GenericUiExtensionContributor {

    const val WEBVIEW_DEVTOOLS_MODULE_PATH: String = ":extensions:ui:webviewdevtools"

    override val extensionModulePath: String = WEBVIEW_DEVTOOLS_MODULE_PATH

    override val dslModulePath: String? = null

    override fun providerInstallerCalls(
        backendScope: GenericUiVariantScope,
        context: ExtensionBuildContext
    ): List<String> {
        val active = context.enabledExtensionModulePaths + context.customExtensionModulePaths
        if (WEBVIEW_DEVTOOLS_MODULE_PATH !in active) return emptyList()

        val options = context.extensionOptions
        val enabled = options[GenericUiWebViewDevToolsExtensionSpec.OPTION_ENABLED]?.toBooleanStrictOrNull() ?: true
        val dockMode = options[GenericUiWebViewDevToolsExtensionSpec.OPTION_DEFAULT_DOCK_MODE]
            ?.trim()
            ?.takeIf { it.isNotEmpty() }
            ?: "RIGHT"
        val contextMenuInspect = options[GenericUiWebViewDevToolsExtensionSpec.OPTION_ENABLE_INSPECT_CONTEXT_MENU]
            ?.toBooleanStrictOrNull()
            ?: true

        val registryFqn = "com.nexustools.genericui.core.GenericUiExtensionRegistry"
        return buildList {
            add("$registryFqn.setExtensionProperty(\"webviewdevtools.enabled\", $enabled)")
            add("$registryFqn.setExtensionProperty(\"webviewdevtools.defaultDockMode\", ${quoteKotlin(dockMode)})")
            add("$registryFqn.setExtensionProperty(\"webviewdevtools.enableInspectContextMenu\", $contextMenuInspect)")
            if (WebViewExtensionContributor.WEBVIEW_MODULE_PATH in active) {
                add("$registryFqn.setExtensionProperty(\"webview.enableDevTools\", $enabled)")
            }
        }
    }

    private fun quoteKotlin(value: String): String {
        val escaped = value
            .replace("\\", "\\\\")
            .replace("\"", "\\\"")
            .replace("\n", "\\n")
            .replace("\r", "\\r")
            .replace("$", "\\$")
        return "\"$escaped\""
    }
}
