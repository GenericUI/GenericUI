package com.nexustools.genericui.plugin.spi

import com.nexustools.genericui.plugin.GenericUiDiscoveredFragment
import com.nexustools.genericui.plugin.GenericUiVariantScope
import com.nexustools.knode.gradle.spi.KNodeExtensionBuildContext

/**
 * [GenericUiExtensionContributor] implementation for `:extensions:system:daemongui`.
 *
 * Delegates background execution, desktop OS autostart, system tray icon assets, and Android
 * foreground service permissions/receivers to [ServiceWorkerExtensionContributor], requires local
 * KNode IPC / child-process / filesystem modules, and generates startup bootstrap registration for
 * `DaemonGuiExtension.install(...)`.
 */
object DaemonGuiExtensionContributor : GenericUiExtensionContributor {

    const val DAEMON_GUI_MODULE_PATH: String = ":extensions:system:daemongui"

    const val OPTION_ENABLED: String = "daemonGui.enabled"
    const val OPTION_DAEMON_BINARY_PROJECT: String = "daemonGui.daemonBinaryProject"
    const val OPTION_DAEMON_EXECUTABLE_NAME: String = "daemonGui.daemonExecutableName"
    const val OPTION_DAEMON_ID: String = "daemonGui.daemonId"
    const val OPTION_DAEMON_DISPLAY_NAME: String = "daemonGui.daemonDisplayName"
    const val OPTION_CO_BUNDLE_DAEMON: String = "daemonGui.coBundleDaemon"
    const val OPTION_AUTO_START_ON_LOGIN: String = "daemonGui.autoStartOnLogin"
    const val OPTION_IPC_ENDPOINT_NAME: String = "daemonGui.ipcEndpointName"
    const val OPTION_ENABLE_REMOTE_BRIDGE: String = "daemonGui.enableRemoteBridge"
    const val OPTION_ENABLE_CURSES_ATTACH: String = "daemonGui.enableCursesAttach"
    const val OPTION_TRAY_ICON: String = "daemonGui.trayIcon"
    const val OPTION_MACOS_TRAY_ICON: String = "daemonGui.macosTrayIcon"
    const val OPTION_OPEN_WINDOW_ON_LAUNCH: String = "daemonGui.openWindowOnLaunch"
    const val OPTION_DAEMON_JVM_MAIN_CLASS: String = "daemonGui.daemonJvmMainClass"
    const val OPTION_DAEMON_ASSETS: String = "daemonGui.daemonAssets"

    override val extensionModulePath: String = DAEMON_GUI_MODULE_PATH

    override val dslAlias: String = "daemonGui"

    override val dslModulePath: String? = null

    override val requiredExtensionModulePaths: List<String> = listOf(
        ":extensions:system:serviceworker",
        ":extensions:data:schema"
    )

    override val requiredKNodeExtensions: List<String> = listOf("daemon", "nulllogger")

    override val requiredKNodeBuiltins: List<String> = listOf("fs", "path", "os", "child_process")

    override val trayIconOptionKeys: List<String> = listOf(OPTION_TRAY_ICON)

    override val macosTrayIconOptionKeys: List<String> = listOf(OPTION_MACOS_TRAY_ICON)

    override val annotationScanSpecs: List<ExtensionAnnotationScanSpec> = emptyList()

    override fun contributeNativeBundles(context: ExtensionBuildContext): List<ExtensionNativeBundleSpec> =
        listOf(
            ExtensionNativeBundleSpec(
                id = "daemongui",
                taskName = "stageGenericUiDaemonBundle",
                kind = "daemongui",
                outputRelativeDir = "generated/genericui/daemongui",
                stageSubdir = "daemongui",
                description = "Compiles and co-bundles the daemon executable/JVM main class with the GUI.",
                targetScopes = listOf(GenericUiVariantScope.DESKTOP_COMMON)
            )
        )

    override fun requiredBuiltinModules(context: KNodeExtensionBuildContext): List<String> {
        if (!isEnabled(context)) return emptyList()
        val delegated = ServiceWorkerExtensionContributor.requiredBuiltinModules(
            delegatedKNodeContext(context)
        )
        return (delegated + requiredKNodeBuiltins).distinct()
    }

    override fun validate(context: ExtensionBuildContext, symbols: List<GenericUiDiscoveredSymbol>) {
        ServiceWorkerExtensionContributor.validate(delegatedExtensionContext(context), symbols)
    }

    override fun providerInstallerCalls(
        backendScope: GenericUiVariantScope,
        context: ExtensionBuildContext
    ): List<String> {
        val calls = linkedSetOf<String>()
        calls += ServiceWorkerExtensionContributor.providerInstallerCalls(
            backendScope,
            delegatedExtensionContext(context)
        )
        if (!isAppleMobileScope(backendScope)) {
            calls += buildDaemonGuiInstallerCall(context)
        }
        return calls.toList()
    }

    override fun contributeAndroid(
        context: ExtensionBuildContext,
        fragment: GenericUiDiscoveredFragment?
    ): AndroidExtensionContribution? {
        return ServiceWorkerExtensionContributor.contributeAndroid(
            delegatedExtensionContext(context),
            fragment
        )
    }

    override fun contributeDesktop(context: ExtensionBuildContext): DesktopExtensionContribution? {
        val delegated = delegatedExtensionContext(context)
        val swContribution = ServiceWorkerExtensionContributor.contributeDesktop(delegated)

        val autoStart = context.extensionOptions[OPTION_AUTO_START_ON_LOGIN]
            ?.toBooleanStrictOrNull()
            ?: false
        val daemonId = context.extensionOptions[OPTION_DAEMON_ID]?.trim()?.ifEmpty { null }
            ?: "daemon"
        val displayName = context.extensionOptions[OPTION_DAEMON_DISPLAY_NAME]?.trim()?.ifEmpty { null }
            ?: context.appName.ifBlank { "Daemon" }
        val executableName = context.extensionOptions[OPTION_DAEMON_EXECUTABLE_NAME]?.trim()?.ifEmpty { null }
            ?: daemonId
        val extraAutostart = if (autoStart && swContribution?.autostartEntries.isNullOrEmpty()) {
            listOf(
                DesktopAutostartContribution(
                    identifier = "${context.appId.ifBlank { context.baseName }}.daemongui.$daemonId",
                    executableName = executableName,
                    displayName = displayName,
                    arguments = emptyList(),
                    runAtStartup = true
                )
            )
        } else {
            emptyList()
        }

        if (swContribution == null && extraAutostart.isEmpty()) {
            return null
        }

        val base = swContribution ?: DesktopExtensionContribution()
        return base.copy(
            autostartEntries = base.autostartEntries + extraAutostart
        )
    }

    override fun contributeAppleMobile(context: ExtensionBuildContext): AppleMobileExtensionContribution? {
        return null
    }

    override fun contributeWebServiceWorker(context: ExtensionBuildContext): WebServiceWorkerContribution? {
        return ServiceWorkerExtensionContributor.contributeWebServiceWorker(
            delegatedExtensionContext(context)
        )
    }

    private fun delegatedExtensionContext(context: ExtensionBuildContext): ExtensionBuildContext {
        val mergedOptions = linkedMapOf<String, String>()
        mergedOptions.putAll(context.extensionOptions)

        context.extensionOptions[OPTION_AUTO_START_ON_LOGIN]?.let {
            mergedOptions.putIfAbsent(ServiceWorkerExtensionContributor.OPTION_AUTOSTART, it)
        }
        context.extensionOptions[OPTION_TRAY_ICON]?.let {
            mergedOptions.putIfAbsent(ServiceWorkerExtensionContributor.OPTION_TRAY_ICON, it)
        }
        context.extensionOptions[OPTION_MACOS_TRAY_ICON]?.let {
            mergedOptions.putIfAbsent(ServiceWorkerExtensionContributor.OPTION_MACOS_TRAY_ICON, it)
        }
        context.extensionOptions[OPTION_OPEN_WINDOW_ON_LAUNCH]?.let {
            mergedOptions.putIfAbsent(ServiceWorkerExtensionContributor.OPTION_OPEN_WINDOW_ON_LAUNCH, it)
        }

        return context.copy(
            enabledExtensionModulePaths = context.enabledExtensionModulePaths +
                ServiceWorkerExtensionContributor.SERVICE_WORKER_MODULE_PATH,
            extensionOptions = mergedOptions
        )
    }

    private fun delegatedKNodeContext(context: KNodeExtensionBuildContext): KNodeExtensionBuildContext {
        return KNodeExtensionBuildContext(
            projectRootDir = context.projectRootDir,
            projectName = context.projectName,
            appId = context.appId,
            appName = context.appName,
            appVersion = context.appVersion,
            baseName = context.baseName,
            generatedPackageName = context.generatedPackageName,
            enabledExtensionModulePaths = context.enabledExtensionModulePaths +
                ServiceWorkerExtensionContributor.SERVICE_WORKER_MODULE_PATH,
            customExtensionModulePaths = context.customExtensionModulePaths,
            enabledTargetScopes = context.enabledTargetScopes,
            extensionOptions = context.extensionOptions,
            discoveredSymbols = context.discoveredSymbols
        )
    }

    internal fun buildDaemonGuiInstallerCall(context: ExtensionBuildContext): String {
        val opts = context.extensionOptions
        val daemonId = opts[OPTION_DAEMON_ID]?.trim()?.ifEmpty { null } ?: "daemon"
        val displayName = opts[OPTION_DAEMON_DISPLAY_NAME]?.trim()?.ifEmpty { null }
            ?: context.appName.ifBlank { "Daemon" }
        val executableName = opts[OPTION_DAEMON_EXECUTABLE_NAME]?.trim() ?: ""
        val ipcEndpoint = opts[OPTION_IPC_ENDPOINT_NAME]?.trim() ?: ""
        val autoStartOnLogin = opts[OPTION_AUTO_START_ON_LOGIN]?.toBooleanStrictOrNull() ?: false
        val enableRemoteBridge = opts[OPTION_ENABLE_REMOTE_BRIDGE]?.toBooleanStrictOrNull() ?: false
        val enableCursesAttach = opts[OPTION_ENABLE_CURSES_ATTACH]?.toBooleanStrictOrNull() ?: true
        val trayIcon = opts[OPTION_TRAY_ICON]?.trim()?.takeIf { it.isNotEmpty() }
        val openWindowOnLaunch = opts[OPTION_OPEN_WINDOW_ON_LAUNCH]?.toBooleanStrictOrNull() ?: false

        val trayLiteral = if (trayIcon != null) "\"${escapeKotlinString(trayIcon)}\"" else "null"
        return buildString {
            append("com.nexustools.genericui.ext.daemongui.DaemonGuiExtension.install(")
            append("com.nexustools.genericui.ext.daemongui.DaemonGuiOptions(")
            append("daemonId = \"${escapeKotlinString(daemonId)}\", ")
            append("daemonDisplayName = \"${escapeKotlinString(displayName)}\", ")
            append("daemonExecutableName = \"${escapeKotlinString(executableName)}\", ")
            append("ipcEndpointName = \"${escapeKotlinString(ipcEndpoint)}\", ")
            append("autoStartOnLogin = $autoStartOnLogin, ")
            append("enableRemoteBridge = $enableRemoteBridge, ")
            append("enableCursesAttach = $enableCursesAttach, ")
            append("trayIcon = $trayLiteral, ")
            append("openWindowOnLaunch = $openWindowOnLaunch")
            append("))")
        }
    }

    private fun isAppleMobileScope(scope: GenericUiVariantScope): Boolean {
        return scope == GenericUiVariantScope.IOS ||
            scope == GenericUiVariantScope.IPADOS ||
            scope == GenericUiVariantScope.IOS_COMMON
    }

    private fun escapeKotlinString(value: String): String = buildString(value.length) {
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
    }
}
