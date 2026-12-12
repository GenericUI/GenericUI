package com.nexustools.genericui.plugin

import com.nexustools.knode.gradle.KNodeAppConfig
import com.nexustools.knode.gradle.KNodeBackendsConfig
import com.nexustools.knode.gradle.KNodeExtension
import com.nexustools.knode.gradle.KNodeExtensionsConfig
import com.nexustools.knode.gradle.KNodeTestingConfig
import com.nexustools.knode.gradle.spi.KNodeSchemaExtensionContributor

/**
 * `genericui { knode { modules { ... }; extensions { ... } } }` DSL extension subclassing
 * [KNodeExtension] and sharing the enclosing GenericUI project's [app], [backends], and
 * [testing] configuration instances cleanly.
 */
open class GenericUiKNodeConfig : KNodeExtension() {

    private var generateBootstrapExplicitlySet: Boolean = false

    override var generateBootstrap: Boolean
        get() = super.generateBootstrap
        set(value) {
            generateBootstrapExplicitlySet = true
            super.generateBootstrap = value
        }

    init {
        super.generateBootstrap = false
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
        if (!generateBootstrapExplicitlySet) {
            super.generateBootstrap = isConsumerApp
        }
        if (isConsumerApp) {
            modules.lazyLoadModules = false
        }
        if (includeCore) {
            extensions.requireExtension(KNodeExtensionsConfig.MODULE_BINARY_CODECS, "genericui:core")
            extensions.requireExtension(KNodeExtensionsConfig.MODULE_FETCHCACHE, "genericui:core")
            extensions.requireExtension(KNodeExtensionsConfig.MODULE_NULLLOGGER, "genericui:core")
            for (coreModule in CORE_REQUIRED_KNODE_MODULES) {
                modules.requireModule(coreModule, "genericui:core")
            }
        }
        syncActiveKNodeExtensionsTo(extensionsConfig)
        if (extensionsConfig.webViewEnabled) {
            extensionsConfig.syncWebViewExtensionOptions()
            val wvOpts = extensionsConfig.extensionOptions
            val webViewKNodeCapabilities = listOf(
                GenericUiWebViewExtensionSpec.OPTION_ENABLE_LOCATION to KNodeExtensionsConfig.MODULE_LOCATION,
                GenericUiWebViewExtensionSpec.OPTION_ENABLE_BLUETOOTH to KNodeExtensionsConfig.MODULE_BLUETOOTH,
                GenericUiWebViewExtensionSpec.OPTION_ENABLE_USB to KNodeExtensionsConfig.MODULE_USB,
                GenericUiWebViewExtensionSpec.OPTION_ENABLE_WEBRTC to KNodeExtensionsConfig.MODULE_WEBRTC,
                GenericUiWebViewExtensionSpec.OPTION_ENABLE_WEBAUTHN to KNodeExtensionsConfig.MODULE_WEBAUTHN
            )
            for ((optionKey, knodeModulePath) in webViewKNodeCapabilities) {
                if (wvOpts[optionKey]?.toBooleanStrictOrNull() == true) {
                    extensions.requireExtension(knodeModulePath, "genericui:webview")
                }
            }
        }
        if (extensionsConfig.isAnySchemaEnabled(backends)) {
            extensions.requireExtension(KNodeExtensionsConfig.MODULE_SCHEMA, "genericui:schema")
            extensions.option(OPTION_KNODE_EXTERNAL_SCHEMA_CODEGEN, "true")
            extensionsConfig.extensionOptions[OPTION_KNODE_EXTERNAL_SCHEMA_CODEGEN] = "true"
        } else {
            extensions.option(OPTION_KNODE_EXTERNAL_SCHEMA_CODEGEN, null)
            extensionsConfig.extensionOptions.remove(OPTION_KNODE_EXTERNAL_SCHEMA_CODEGEN)
        }

        val activeModules = (
            extensionsConfig.enabledExtensionModulePathsForTarget(GenericUiVariantScope.COMMON) +
                extensionsConfig.enabledExtensionModulePathsForTarget(GenericUiVariantScope.DESKTOP_COMMON) +
                extensionsConfig.activeVirtualModulePathsForTarget(GenericUiVariantScope.DESKTOP_COMMON) +
                extensionsConfig.activeVirtualModulePathsForTarget(GenericUiVariantScope.ANDROID)
            ).toSet()
        for (contributor in com.nexustools.genericui.plugin.spi.GenericUiExtensionContributorRegistry
            .activeContributors(activeModules)
        ) {
            val reasonTag = contributor.dslAlias?.lowercase()
                ?: contributor.extensionModulePath.substringAfterLast(':').lowercase()
            val reason = "genericui:$reasonTag"
            for (knodeExt in contributor.requiredKNodeExtensions) {
                extensions.requireExtension(resolveKNodeExtensionModulePath(knodeExt), reason)
            }
        }
        extensions.applyModuleRequirements(modules)
    }

    internal fun syncActiveKNodeExtensionsTo(extensionsConfig: GenericUiExtensionsConfig) {
        val previouslyActive = extensionsConfig.activeKNodeExtensionPaths.toSet()
        extensionsConfig.activeKNodeExtensionPaths.clear()
        for (extPath in extensions.enabledExtensionModulePaths()) {
            val reqs = extensions.requiredBy(extPath)
            if (reqs.isEmpty() || reqs.any { it != "genericui:webview" } || extPath in previouslyActive) {
                extensionsConfig.activeKNodeExtensionPaths.add(extPath)
            }
        }
        if (modules.webSocketEnabled ||
            extensions.websocketsServerEnabled ||
            extensions.socketIoClientEnabled ||
            extensions.socketIoServerEnabled
        ) {
            extensionsConfig.activeKNodeExtensionPaths.add(KNodeExtensionsConfig.MODULE_WEBSOCKETS_CLIENT)
        }
    }

    private fun resolveKNodeExtensionModulePath(idOrPath: String): String {
        val trimmed = idOrPath.trim()
        return KNodeExtensionsConfig.normalizeExtensionPath(
            when (trimmed.lowercase()) {
                "binary-codecs" -> KNodeExtensionsConfig.MODULE_BINARY_CODECS
                "fetchcache" -> KNodeExtensionsConfig.MODULE_FETCHCACHE
                "nulllogger" -> KNodeExtensionsConfig.MODULE_NULLLOGGER
                "aitooling" -> KNodeExtensionsConfig.MODULE_AITOOLING
                "websockets-client" -> KNodeExtensionsConfig.MODULE_WEBSOCKETS_CLIENT
                "webrtc" -> KNodeExtensionsConfig.MODULE_WEBRTC
                "location" -> KNodeExtensionsConfig.MODULE_LOCATION
                "bluetooth" -> KNodeExtensionsConfig.MODULE_BLUETOOTH
                "usb" -> KNodeExtensionsConfig.MODULE_USB
                "webauthn" -> KNodeExtensionsConfig.MODULE_WEBAUTHN
                "schema" -> KNodeExtensionsConfig.MODULE_SCHEMA
                else -> trimmed
            }
        )
    }

    companion object {
        const val OPTION_KNODE_BOOTSTRAP_CALL: String = "genericui.knodeBootstrapCall"
        const val OPTION_KNODE_EXTERNAL_SCHEMA_CODEGEN: String =
            KNodeSchemaExtensionContributor.OPTION_EXTERNAL_MANAGED

        val CORE_REQUIRED_KNODE_MODULES: List<String> = listOf(
            "fs",
            "stream",
            "os",
            "fetch"
        )
    }
}
