package com.nexustools.genericui.plugin.spi

import com.nexustools.genericui.plugin.GenericUiServiceNotificationsExtensionSpec
import com.nexustools.genericui.plugin.GenericUiVariantScope
import com.nexustools.knode.gradle.spi.KNodeExtensionBuildContext
import org.gradle.api.GradleException

/**
 * First-party SPI contributor for `:extensions:system:servicenotifications`, wiring
 * `@MainNotificationPoller` discovery/validation and per-backend polling policy + poller
 * factory installation onto `ServiceNotificationsExtension` (and cleanly omitting worker
 * registration on unsupported iOS/iPadOS targets).
 */
object ServiceNotificationsExtensionContributor : GenericUiExtensionContributor {

    const val SERVICE_NOTIFICATIONS_MODULE_PATH: String = ":extensions:system:servicenotifications"
    const val MAIN_NOTIFICATION_POLLER_ANNOTATION_FQN: String =
        "com.nexustools.genericui.ext.servicenotifications.MainNotificationPoller"

    override val extensionModulePath: String = SERVICE_NOTIFICATIONS_MODULE_PATH

    override val dslModulePath: String? = null

    override fun requiredBuiltinModules(context: KNodeExtensionBuildContext): List<String> =
        if (isEnabled(context)) {
            listOf("http", "https", "url")
        } else {
            emptyList()
        }

    override val annotationScanSpecs: List<ExtensionAnnotationScanSpec> = listOf(
        ExtensionAnnotationScanSpec(
            extensionModulePath = SERVICE_NOTIFICATIONS_MODULE_PATH,
            simpleAnnotationNames = setOf("MainNotificationPoller"),
            qualifiedAnnotationNames = setOf(MAIN_NOTIFICATION_POLLER_ANNOTATION_FQN),
            targetKinds = setOf(ExtensionAnnotationScanSpec.SymbolTargetKind.CLASS)
        )
    )

    override fun validate(
        context: ExtensionBuildContext,
        symbols: List<GenericUiDiscoveredSymbol>
    ) {
        if (!isExtensionActive(context)) return
        val pollers = collectMainPollers(symbols, context.discoveredSymbols)
        for (sym in pollers) {
            if (!sym.hasNoArgConstructor) {
                throw GradleException(
                    "@MainNotificationPoller class '${sym.qualifiedName}' must declare a zero-arg constructor " +
                        "(or default values for all primary constructor parameters) so GenericUI can instantiate it."
                )
            }
        }
        val enabledBackends = resolveEnabledBackends(context)
        for (backend in enabledBackends) {
            resolveMainPollerForBackend(pollers, backend)
        }
    }

    override fun providerInstallerCalls(
        backendScope: GenericUiVariantScope,
        context: ExtensionBuildContext
    ): List<String> {
        if (!isExtensionActive(context)) return emptyList()
        if (backendScope == GenericUiVariantScope.IOS ||
            backendScope == GenericUiVariantScope.IPADOS ||
            backendScope == GenericUiVariantScope.IOS_COMMON
        ) {
            return emptyList()
        }
        val pollers = collectMainPollers(context.discoveredSymbols, emptyList())
        val poller = resolveMainPollerForBackend(pollers, backendScope)
        val pollIntervalMs = context.extensionOptions[GenericUiServiceNotificationsExtensionSpec.OPTION_POLL_INTERVAL_MS]
            ?.toLongOrNull()
            ?.coerceAtLeast(1_000L)
            ?: 300_000L
        val autoStart = context.extensionOptions[GenericUiServiceNotificationsExtensionSpec.OPTION_AUTO_START]
            ?.toBooleanStrictOrNull()
            ?: true
        val channelId = context.extensionOptions[GenericUiServiceNotificationsExtensionSpec.OPTION_DEFAULT_CHANNEL_ID]
            ?.trim()
            ?.takeIf { it.isNotEmpty() }
            ?: "genericui.notifications.default"
        val channelName = context.extensionOptions[GenericUiServiceNotificationsExtensionSpec.OPTION_DEFAULT_CHANNEL_NAME]
            ?.trim()
            ?.takeIf { it.isNotEmpty() }
            ?: "Notifications"

        val policyExpr = "com.nexustools.genericui.ext.servicenotifications.NotificationPollingPolicy(" +
            "pollIntervalMs = ${pollIntervalMs}L, " +
            "autoStart = $autoStart, " +
            "defaultChannelId = ${quoteKotlin(channelId)}, " +
            "defaultChannelName = ${quoteKotlin(channelName)})"

        return buildList {
            add("com.nexustools.genericui.ext.servicenotifications.ServiceNotificationsExtension.install($policyExpr)")
            if (poller != null) {
                add("com.nexustools.genericui.ext.servicenotifications.ServiceNotificationsExtension.registerPollerFactory { ${poller.qualifiedName}() }")
            }
        }
    }

    private fun isExtensionActive(context: ExtensionBuildContext): Boolean {
        val active = context.enabledExtensionModulePaths + context.customExtensionModulePaths
        return SERVICE_NOTIFICATIONS_MODULE_PATH in active
    }

    private fun resolveEnabledBackends(context: ExtensionBuildContext): List<GenericUiVariantScope> {
        val raw = context.extensionOptions[ServiceWorkerExtensionContributor.OPTION_ENABLED_BACKENDS]?.trim().orEmpty()
        if (raw.isNotEmpty()) {
            val parsed = raw.split(',').mapNotNull { GenericUiVariantScope.fromNameOrNull(it) }.distinct()
            if (parsed.isNotEmpty()) return parsed
        }
        return GenericUiVariantScope.ALL_BACKENDS
    }

    private fun collectMainPollers(
        primary: List<GenericUiDiscoveredSymbol>,
        secondary: List<GenericUiDiscoveredSymbol>
    ): List<GenericUiDiscoveredSymbol> =
        (primary + secondary)
            .filter {
                it.annotationName == "MainNotificationPoller" &&
                    (it.extensionModulePath == SERVICE_NOTIFICATIONS_MODULE_PATH ||
                        it.qualifiedAnnotationName == MAIN_NOTIFICATION_POLLER_ANNOTATION_FQN)
            }
            .distinctBy { it.qualifiedName }

    private fun resolveMainPollerForBackend(
        pollers: List<GenericUiDiscoveredSymbol>,
        backend: GenericUiVariantScope
    ): GenericUiDiscoveredSymbol? {
        data class RankedPoller(val symbol: GenericUiDiscoveredSymbol, val rank: Int)
        val candidates = pollers.mapNotNull { sym ->
            val scopes = sym.targetScopes.ifEmpty { listOf(GenericUiVariantScope.COMMON) }
            val matching = scopes.filter { it.matchesBackend(backend) }
            val maxRank = matching.maxOfOrNull { it.specificityRank } ?: return@mapNotNull null
            RankedPoller(sym, maxRank)
        }
        if (candidates.isEmpty()) return null
        val highestRank = candidates.maxOf { it.rank }
        val winners = candidates.filter { it.rank == highestRank }
        if (winners.size > 1) {
            val details = winners.joinToString("; ") { w ->
                val scopeStr = w.symbol.targetScopes.ifEmpty { listOf(GenericUiVariantScope.COMMON) }
                    .joinToString(", ") { it.id }
                "${w.symbol.qualifiedName} (targets = [$scopeStr])"
            }
            throw GradleException(
                "Conflicting @MainNotificationPoller declarations apply to target '${backend.id}' " +
                    "at specificity rank $highestRank: $details. At most one @MainNotificationPoller class may " +
                    "apply to any enabled backend."
            )
        }
        return winners.single().symbol
    }

    private fun quoteKotlin(value: String): String = buildString(value.length + 2) {
        append('"')
        for (ch in value) {
            when (ch) {
                '\\' -> append("\\\\")
                '"' -> append("\\\"")
                '\n' -> append("\\n")
                '\r' -> append("\\r")
                '\t' -> append("\\t")
                '$' -> append("\\$")
                else -> append(ch)
            }
        }
        append('"')
    }
}
