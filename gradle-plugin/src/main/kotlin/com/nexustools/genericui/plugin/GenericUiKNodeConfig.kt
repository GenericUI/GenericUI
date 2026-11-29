package com.nexustools.genericui.plugin

import com.nexustools.knode.gradle.KNodeAppConfig
import com.nexustools.knode.gradle.KNodeBackendsConfig
import com.nexustools.knode.gradle.KNodeExtension
import com.nexustools.knode.gradle.KNodeExtensionsConfig
import com.nexustools.knode.gradle.KNodeTestingConfig

/**
 * `genericui { knode { modules { ... }; extensions { ... } } }` DSL extension subclassing
 * [KNodeExtension] and sharing the enclosing GenericUI project's [app], [backends], and
 * [testing] configuration instances cleanly.
 */
open class GenericUiKNodeConfig : KNodeExtension() {

    init {
        generateBootstrap = false
        modules.lazyLoadModules = false
    }

    override val app: GenericUiAppConfig
        get() = super.app as GenericUiAppConfig

    override val backends: GenericUiBackendsConfig
        get() = super.backends as GenericUiBackendsConfig

    override val testing: GenericUiTestingConfig
        get() = super.testing as GenericUiTestingConfig

    override fun createAppConfig(): KNodeAppConfig = GenericUiAppConfig()

    override fun createBackendsConfig(): KNodeBackendsConfig = GenericUiBackendsConfig()

    override fun createTestingConfig(): KNodeTestingConfig = GenericUiTestingConfig()

    /**
     * Applies GenericUI's mandatory KNode module and extension requirements and ensures consumer
     * apps disable dynamic `lazyLoadModules` so KNode and GenericUI shared libraries link/stage cleanly.
     */
    internal fun syncGenericUiRequirements(
        includeCore: Boolean,
        isConsumerApp: Boolean,
        extensionsConfig: GenericUiExtensionsConfig
    ) {
        if (isConsumerApp) {
            modules.lazyLoadModules = false
        }
        if (includeCore) {
            extensions.requireExtension(KNodeExtensionsConfig.MODULE_BINARY_CODECS, "genericui:core")
            for (coreModule in CORE_REQUIRED_KNODE_MODULES) {
                modules.requireModule(coreModule, "genericui:core")
            }
        }
        val svgActive = extensionsConfig.svgEnabled ||
            (extensionsConfig.webViewEnabled && extensionsConfig.webViewConfig.enableSvg)
        if (svgActive) {
            extensions.requireExtension(KNodeExtensionsConfig.MODULE_HTMLPARSER, "genericui:svg")
        }
        if (extensionsConfig.serviceWorkerEnabled) {
            extensions.requireExtension(KNodeExtensionsConfig.MODULE_IPC, "genericui:serviceworker")
        }
        if (extensionsConfig.webViewEnabled) {
            extensions.requireExtension(KNodeExtensionsConfig.MODULE_IPC, "genericui:webview")
            extensions.requireExtension(KNodeExtensionsConfig.MODULE_HTMLPARSER, "genericui:webview")
            extensions.requireExtension(KNodeExtensionsConfig.MODULE_WEBSOCKETS_CLIENT, "genericui:webview")
        }
        if (extensionsConfig.ipcEnabled) {
            extensions.requireExtension(KNodeExtensionsConfig.MODULE_IPC, "genericui:ipc")
        }
        extensions.applyModuleRequirements(modules)
    }

    companion object {
        val CORE_REQUIRED_KNODE_MODULES: List<String> = listOf(
            "fs",
            "path",
            "http",
            "https",
            "dgram",
            "net",
            "tls",
            "crypto",
            "zlib",
            "dns",
            "url"
        )
    }
}
