package com.nexustools.genericui.plugin.spi

import com.nexustools.genericui.plugin.GenericUiAndroidIntentFilterSpec
import com.nexustools.genericui.plugin.GenericUiAndroidMetaDataSpec
import com.nexustools.genericui.plugin.GenericUiDiscoveredFragment
import com.nexustools.genericui.plugin.GenericUiPushNotificationsExtensionSpec
import com.nexustools.genericui.plugin.GenericUiVariantScope
import com.nexustools.genericui.plugin.GoogleServicesJsonParser
import com.nexustools.knode.gradle.spi.KNodeExtensionBuildContext
import org.gradle.api.GradleException
import java.io.File

/**
 * Built-in SPI contributor for `:extensions:system:pushnotifications`, wiring `@MainPushHandler`
 * discovery/validation, Android FCM manifest & `google-services.json` XML resource synthesis,
 * iOS/iPadOS `aps-environment` entitlements & `remote-notification` background mode, and
 * per-backend extension installer calls across Android, iOS, iPadOS, macOS, and Web.
 */
object PushNotificationsExtensionContributor : GenericUiExtensionContributor {

    const val PUSH_NOTIFICATIONS_MODULE_PATH: String = ":extensions:system:pushnotifications"
    const val MAIN_PUSH_HANDLER_ANNOTATION_FQN: String =
        "com.nexustools.genericui.ext.pushnotifications.MainPushHandler"
    const val META_DATA_MAIN_HANDLER: String = "com.nexustools.genericui.push.MAIN_HANDLER"
    const val FIREBASE_MESSAGING_SERVICE_FQN: String =
        "com.nexustools.genericui.ext.pushnotifications.GenericUiFirebaseMessagingService"
    const val PUSH_ACTION_RECEIVER_FQN: String =
        "com.nexustools.genericui.ext.pushnotifications.GenericUiPushActionReceiver"
    const val ACTION_PUSH_NOTIFICATION_ACTION: String =
        "com.nexustools.genericui.ext.pushnotifications.ACTION_PUSH_NOTIFICATION_ACTION"

    override val extensionModulePath: String = PUSH_NOTIFICATIONS_MODULE_PATH

    override val dslAlias: String = "pushNotifications"

    override val dslModulePath: String? = null

    override val companionModules: Map<String, String> = mapOf(
        ":extensions:ui:webview" to ":extensions:system:pushnotifications:webview"
    )

    override val requiredKNodeBuiltins: List<String> = listOf("http", "https", "crypto", "url")

    override fun contributeAppDelegateBridgeMethods(
        context: ExtensionBuildContext
    ): List<ExtensionAppDelegateBridgeMethod> = listOf(
        ExtensionAppDelegateBridgeMethod(
            kotlinBridgeMethodName = "didRegisterForRemoteNotifications",
            kotlinParameters = "deviceToken: platform.Foundation.NSData",
            kotlinBodyExpression = "com.nexustools.genericui.ios.IosAppDelegate.didRegisterForRemoteNotifications(deviceToken)",
            swiftDelegateSignature = "func application(\n        _ application: UIApplication,\n        didRegisterForRemoteNotificationsWithDeviceToken deviceToken: Data\n    )",
            swiftDelegateBody = "GenericUiIosAppDelegateBridge.shared.didRegisterForRemoteNotifications(deviceToken: deviceToken)"
        ),
        ExtensionAppDelegateBridgeMethod(
            kotlinBridgeMethodName = "didFailToRegisterForRemoteNotifications",
            kotlinParameters = "error: platform.Foundation.NSError",
            kotlinBodyExpression = "com.nexustools.genericui.ios.IosAppDelegate.didFailToRegisterForRemoteNotifications(error)",
            swiftDelegateSignature = "func application(\n        _ application: UIApplication,\n        didFailToRegisterForRemoteNotificationsWithError error: Error\n    )",
            swiftDelegateBody = "GenericUiIosAppDelegateBridge.shared.didFailToRegisterForRemoteNotifications(error: error)"
        ),
        ExtensionAppDelegateBridgeMethod(
            kotlinBridgeMethodName = "didReceiveRemoteNotification",
            kotlinParameters = "userInfo: Map<Any?, *>,\n        completionHandler: (Boolean) -> Unit",
            kotlinBodyExpression = "com.nexustools.genericui.ios.IosAppDelegate.didReceiveRemoteNotification(userInfo, completionHandler)",
            swiftDelegateSignature = "func application(\n        _ application: UIApplication,\n        didReceiveRemoteNotification userInfo: [AnyHashable: Any],\n        fetchCompletionHandler completionHandler: @escaping (UIBackgroundFetchResult) -> Void\n    )",
            swiftDelegateBody = "GenericUiIosAppDelegateBridge.shared.didReceiveRemoteNotification(userInfo: userInfo) { hasNewData in\n            completionHandler(hasNewData.boolValue ? .newData : .noData)\n        }"
        )
    )

    override fun requiredBuiltinModules(context: KNodeExtensionBuildContext): List<String> =
        if (isEnabled(context)) {
            listOf("http", "https", "crypto", "url")
        } else {
            emptyList()
        }

    override val annotationScanSpecs: List<ExtensionAnnotationScanSpec> = listOf(
        ExtensionAnnotationScanSpec(
            extensionModulePath = PUSH_NOTIFICATIONS_MODULE_PATH,
            simpleAnnotationNames = setOf("MainPushHandler"),
            qualifiedAnnotationNames = setOf(MAIN_PUSH_HANDLER_ANNOTATION_FQN),
            targetKinds = setOf(ExtensionAnnotationScanSpec.SymbolTargetKind.CLASS)
        )
    )

    override fun validate(
        context: ExtensionBuildContext,
        symbols: List<GenericUiDiscoveredSymbol>
    ) {
        if (!isExtensionActive(context)) return

        val handlers = collectMainPushHandlers(symbols, context.discoveredSymbols)
        for (sym in handlers) {
            if (!sym.hasNoArgConstructor) {
                throw GradleException(
                    "@MainPushHandler class '${sym.qualifiedName}' must declare a zero-arg constructor " +
                        "(or default values for all primary constructor parameters) so GenericUI can instantiate it."
                )
            }
        }
        val enabledBackends = resolveEnabledBackends(context)
        for (backend in enabledBackends) {
            resolveMainPushHandlerForBackend(handlers, backend)
        }

        val googleServicesPath = resolveGoogleServicesPath(context)
        if (googleServicesPath != null && isAndroidEnabledForValidation(context)) {
            val gsFile = resolveFileAgainstProject(context.projectRootDir, googleServicesPath)
            GoogleServicesJsonParser.parseAndRenderValuesXml(
                googleServicesFile = gsFile,
                packageName = resolveAndroidPackageName(context)
            )
        }
    }

    override fun providerInstallerCalls(
        backendScope: GenericUiVariantScope,
        context: ExtensionBuildContext
    ): List<String> {
        if (!isExtensionActive(context)) return emptyList()
        val handlers = collectMainPushHandlers(context.discoveredSymbols, emptyList())
        val handler = resolveMainPushHandlerForBackend(handlers, backendScope)
        val factoryCall = handler?.let {
            "com.nexustools.genericui.ext.pushnotifications.PushNotificationsExtension.registerBackgroundHandlerFactory { ${it.qualifiedName}() }"
        }
        return when (backendScope) {
            GenericUiVariantScope.ANDROID -> buildList {
                add("com.nexustools.genericui.ext.pushnotifications.AndroidPushNotificationsExtension.install()")
                if (factoryCall != null) add(factoryCall)
            }
            GenericUiVariantScope.IOS,
            GenericUiVariantScope.IPADOS,
            GenericUiVariantScope.IOS_COMMON -> buildList {
                add("com.nexustools.genericui.ext.pushnotifications.IosPushNotificationsExtension.install()")
                if (factoryCall != null) add(factoryCall)
            }
            GenericUiVariantScope.MACOS -> buildList {
                add("com.nexustools.genericui.ext.pushnotifications.MacosPushNotificationsExtension.install()")
                if (factoryCall != null) add(factoryCall)
            }
            GenericUiVariantScope.WEB -> buildList {
                val vapidKey = context.extensionOptions[GenericUiPushNotificationsExtensionSpec.OPTION_WEB_VAPID_PUBLIC_KEY]
                    ?.trim()
                    ?.takeIf { it.isNotEmpty() }
                if (vapidKey != null) {
                    add(
                        "com.nexustools.genericui.ext.pushnotifications.WebPushNotificationsExtension.vapidPublicKey = ${quoteKotlin(vapidKey)}"
                    )
                }
                add("com.nexustools.genericui.ext.pushnotifications.WebPushNotificationsExtension.install()")
                if (factoryCall != null) add(factoryCall)
            }
            else -> emptyList()
        }
    }

    override fun contributeAndroid(
        context: ExtensionBuildContext,
        fragment: GenericUiDiscoveredFragment?
    ): AndroidExtensionContribution? {
        if (fragment != null || !isExtensionActive(context)) return null
        val handlers = collectMainPushHandlers(context.discoveredSymbols, emptyList())
        for (sym in handlers) {
            if (!sym.hasNoArgConstructor) {
                throw GradleException(
                    "@MainPushHandler class '${sym.qualifiedName}' must declare a zero-arg constructor."
                )
            }
        }
        val handler = resolveMainPushHandlerForBackend(handlers, GenericUiVariantScope.ANDROID)

        val generatedResFiles = linkedMapOf<String, String>()
        val googleServicesPath = resolveGoogleServicesPath(context)
        if (googleServicesPath != null) {
            val gsFile = resolveFileAgainstProject(context.projectRootDir, googleServicesPath)
            val xml = GoogleServicesJsonParser.parseAndRenderValuesXml(
                googleServicesFile = gsFile,
                packageName = resolveAndroidPackageName(context)
            )
            generatedResFiles["values/genericui_google_services.xml"] = xml
        }

        val appMetaData = if (handler != null) {
            listOf(
                GenericUiAndroidMetaDataSpec(
                    name = META_DATA_MAIN_HANDLER,
                    value = handler.qualifiedName
                )
            )
        } else {
            emptyList()
        }

        return AndroidExtensionContribution(
            manifestContribution = AndroidManifestContribution(
                permissions = listOf("android.permission.POST_NOTIFICATIONS"),
                services = listOf(
                    AndroidServiceContribution(
                        className = FIREBASE_MESSAGING_SERVICE_FQN,
                        exported = false,
                        enabled = true,
                        intentFilters = listOf(
                            GenericUiAndroidIntentFilterSpec().apply {
                                action("com.google.firebase.MESSAGING_EVENT")
                            }
                        )
                    )
                ),
                receivers = listOf(
                    AndroidReceiverContribution(
                        className = PUSH_ACTION_RECEIVER_FQN,
                        exported = false,
                        enabled = true,
                        intentFilters = listOf(
                            GenericUiAndroidIntentFilterSpec().apply {
                                action(ACTION_PUSH_NOTIFICATION_ACTION)
                            }
                        )
                    )
                ),
                applicationMetaData = appMetaData,
                generatedResFiles = generatedResFiles
            ),
            providerInstallerCalls = providerInstallerCalls(GenericUiVariantScope.ANDROID, context)
        )
    }

    override fun contributeAppleMobile(context: ExtensionBuildContext): AppleMobileExtensionContribution? {
        if (!isExtensionActive(context)) return null
        val apsEnvironment = context.extensionOptions[GenericUiPushNotificationsExtensionSpec.OPTION_IOS_APS_ENVIRONMENT]
            ?.trim()
            ?.takeIf { it.isNotEmpty() }
            ?: "development"
        return AppleMobileExtensionContribution(
            backgroundModes = listOf("remote-notification"),
            entitlements = mapOf("aps-environment" to apsEnvironment)
        )
    }

    private fun isExtensionActive(context: ExtensionBuildContext): Boolean {
        val active = context.enabledExtensionModulePaths + context.customExtensionModulePaths
        return PUSH_NOTIFICATIONS_MODULE_PATH in active
    }

    private fun resolveGoogleServicesPath(context: ExtensionBuildContext): String? =
        context.extensionOptions[GenericUiPushNotificationsExtensionSpec.OPTION_ANDROID_GOOGLE_SERVICES_FILE]
            ?.trim()
            ?.takeIf { it.isNotEmpty() }

    private fun resolveFileAgainstProject(projectRootDir: File, path: String): File {
        val candidate = File(path)
        return if (candidate.isAbsolute) candidate else File(projectRootDir, path)
    }

    private fun resolveAndroidPackageName(context: ExtensionBuildContext): String =
        context.appId.trim()
            .ifEmpty { context.generatedPackageName.trim().removeSuffix(".generated") }
            .ifEmpty { context.projectName.trim() }

    private fun isAndroidEnabledForValidation(context: ExtensionBuildContext): Boolean {
        val raw = context.extensionOptions[ServiceWorkerExtensionContributor.OPTION_ENABLED_BACKENDS]?.trim().orEmpty()
        if (raw.isEmpty()) return true
        val parsed = raw.split(',').mapNotNull { GenericUiVariantScope.fromNameOrNull(it) }
        if (parsed.isEmpty()) return true
        return GenericUiVariantScope.ANDROID in parsed
    }

    private fun resolveEnabledBackends(context: ExtensionBuildContext): List<GenericUiVariantScope> {
        val raw = context.extensionOptions[ServiceWorkerExtensionContributor.OPTION_ENABLED_BACKENDS]?.trim().orEmpty()
        if (raw.isNotEmpty()) {
            val parsed = raw.split(',').mapNotNull { GenericUiVariantScope.fromNameOrNull(it) }.distinct()
            if (parsed.isNotEmpty()) return parsed
        }
        return GenericUiVariantScope.ALL_BACKENDS
    }

    private fun collectMainPushHandlers(
        primary: List<GenericUiDiscoveredSymbol>,
        secondary: List<GenericUiDiscoveredSymbol>
    ): List<GenericUiDiscoveredSymbol> =
        (primary + secondary)
            .filter {
                it.annotationName == "MainPushHandler" &&
                    (it.extensionModulePath == PUSH_NOTIFICATIONS_MODULE_PATH ||
                        it.qualifiedAnnotationName == MAIN_PUSH_HANDLER_ANNOTATION_FQN)
            }
            .distinctBy { it.qualifiedName }

    private fun resolveMainPushHandlerForBackend(
        handlers: List<GenericUiDiscoveredSymbol>,
        backend: GenericUiVariantScope
    ): GenericUiDiscoveredSymbol? {
        data class RankedHandler(val symbol: GenericUiDiscoveredSymbol, val rank: Int)
        val candidates = handlers.mapNotNull { sym ->
            val scopes = sym.targetScopes.ifEmpty { listOf(GenericUiVariantScope.COMMON) }
            val matching = scopes.filter { it.matchesBackend(backend) }
            val maxRank = matching.maxOfOrNull { it.specificityRank } ?: return@mapNotNull null
            RankedHandler(sym, maxRank)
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
                "Conflicting @MainPushHandler declarations apply to target '${backend.id}' " +
                    "at specificity rank $highestRank: $details. At most one @MainPushHandler class may " +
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
