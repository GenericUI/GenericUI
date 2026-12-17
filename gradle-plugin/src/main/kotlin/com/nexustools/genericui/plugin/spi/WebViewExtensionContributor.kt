package com.nexustools.genericui.plugin.spi

import com.nexustools.genericui.plugin.GenericUiVariantScope
import com.nexustools.genericui.plugin.GenericUiWebViewExtensionSpec
import com.nexustools.knode.gradle.KNodeExtensionsConfig
import com.nexustools.knode.gradle.spi.KNodeExtensionBuildContext
import java.util.concurrent.CopyOnWriteArrayList

/**
 * Built-in SPI contributor for `:extensions:ui:webview` on Desktop targets:
 * - Native Desktop (`WINDOWS`, `MACOS`, `GTK`, `KDE`): contributes a dedicated
 *   `${baseName}-wv` [SecondaryDesktopExecutableContribution] whose generated entrypoint
 *   (`mainWebViewWorker`) registers binary codecs, active Alien companion extensions, and runs
 *   `com.nexustools.genericui.ext.webview.desktop.process.WebViewWorkerMain.main(args)`.
 * - Swing (`SWING`): contributes `<genPkg>.GeneratedSwingWebViewWorkerMain` (`@JvmStatic fun main`)
 *   inside the main JVM JAR (no native executable or C stub).
 * - Runtime properties: records the Swing worker main class, native worker binary base name, and
 *   WebView capability flags into `GenericUiExtensionRegistry`.
 */
object WebViewExtensionContributor : GenericUiExtensionContributor {

    const val WEBVIEW_MODULE_PATH: String = ":extensions:ui:webview"
    const val WEBVIEW_DSL_MODULE_PATH: String = ":extensions:ui:webview:dsl"
    const val DEFAULT_GENERATED_PACKAGE: String = "com.nexustools.genericui.generated"

    private const val ALIEN_MODULE_PATH: String = ":extensions:ui:alien"
    private const val KNODE_IPC_MODULE_PATH: String = KNodeExtensionsConfig.MODULE_IPC
    private const val KNODE_WEBSOCKETS_CLIENT_MODULE_PATH: String = KNodeExtensionsConfig.MODULE_WEBSOCKETS_CLIENT
    const val KNODE_WEBSOCKETS_MARKER: String = "knode:websockets:client"
    private const val MEDIA_MODULE_PATH: String = ":extensions:media:media"
    private const val MEDIA_WEBVIEW_MODULE_PATH: String = ":extensions:media:media:webview"
    private const val CANVAS3D_MODULE_PATH: String = ":extensions:graphics:canvas3d"
    private const val CANVAS3D_WEBVIEW_MODULE_PATH: String = ":extensions:graphics:canvas3d:webview"
    private const val SVG_MODULE_PATH: String = ":extensions:graphics:svg"
    private const val SVG_WEBVIEW_MODULE_PATH: String = ":extensions:graphics:svg:webview"
    private const val WEBVIEW_WEBSOCKETS_MODULE_PATH: String = ":extensions:ui:webview:websockets"
    private const val NOTIFICATIONS_MODULE_PATH: String = ":extensions:system:notifications"
    private const val NOTIFICATIONS_WEBVIEW_MODULE_PATH: String = ":extensions:system:notifications:webview"
    private const val GAMEPAD_MODULE_PATH: String = ":extensions:game:gamepad"
    private const val GAMEPAD_WEBVIEW_MODULE_PATH: String = ":extensions:game:gamepad:webview"
    private const val TEXT2SPEECH_MODULE_PATH: String = ":extensions:media:text2speech"
    private const val TEXT2SPEECH_WEBVIEW_MODULE_PATH: String = ":extensions:media:text2speech:webview"
    private const val SERVICE_WORKER_MODULE_PATH: String = ":extensions:system:serviceworker"
    private const val SERVICE_WORKER_WEBVIEW_MODULE_PATH: String = ":extensions:system:serviceworker:webview"
    private const val PUSH_NOTIFICATIONS_MODULE_PATH: String = ":extensions:system:pushnotifications"
    private const val PUSH_NOTIFICATIONS_WEBVIEW_MODULE_PATH: String = ":extensions:system:pushnotifications:webview"
    private const val KNODE_LOCATION_MODULE_PATH: String = KNodeExtensionsConfig.MODULE_LOCATION
    private const val WEBVIEW_LOCATION_MODULE_PATH: String = ":extensions:ui:webview:location"
    private const val KNODE_BLUETOOTH_MODULE_PATH: String = KNodeExtensionsConfig.MODULE_BLUETOOTH
    private const val WEBVIEW_BLUETOOTH_MODULE_PATH: String = ":extensions:ui:webview:bluetooth"
    private const val KNODE_USB_MODULE_PATH: String = KNodeExtensionsConfig.MODULE_USB
    private const val WEBVIEW_USB_MODULE_PATH: String = ":extensions:ui:webview:usb"
    private const val MEDIA_CAPTURE_MODULE_PATH: String = ":extensions:media:capture"
    private const val MEDIA_CAPTURE_WEBVIEW_MODULE_PATH: String = ":extensions:media:capture:webview"
    private const val SPEECH2TEXT_MODULE_PATH: String = ":extensions:media:speech2text"
    private const val SPEECH2TEXT_WEBVIEW_MODULE_PATH: String = ":extensions:media:speech2text:webview"
    private const val KNODE_WEBRTC_MODULE_PATH: String = KNodeExtensionsConfig.MODULE_WEBRTC
    private const val WEBVIEW_WEBRTC_MODULE_PATH: String = ":extensions:ui:webview:webrtc"
    private const val XR_MODULE_PATH: String = ":extensions:graphics:xr"
    private const val XR_WEBVIEW_MODULE_PATH: String = ":extensions:graphics:xr:webview"
    private const val KNODE_WEBAUTHN_MODULE_PATH: String = KNodeExtensionsConfig.MODULE_WEBAUTHN
    private const val WEBVIEW_WEBAUTHN_MODULE_PATH: String = ":extensions:ui:webview:webauthn"
    private const val PAYMENTS_MODULE_PATH: String = ":extensions:system:payments"
    private const val PAYMENTS_WEBVIEW_MODULE_PATH: String = ":extensions:system:payments:webview"
    private const val SVG_ALIEN_MODULE_PATH: String = ":extensions:graphics:svg:alien"
    private const val CANVAS2D_ALIEN_MODULE_PATH: String = ":extensions:graphics:canvas2d:alien"
    private const val CANVAS3D_ALIEN_MODULE_PATH: String = ":extensions:graphics:canvas3d:alien"
    private const val MEDIA_ALIEN_MODULE_PATH: String = ":extensions:media:media:alien"

    private val NATIVE_DESKTOP_SCOPES = listOf(
        GenericUiVariantScope.WINDOWS,
        GenericUiVariantScope.MACOS,
        GenericUiVariantScope.GTK,
        GenericUiVariantScope.KDE
    )

    private val ALL_DESKTOP_SCOPES = NATIVE_DESKTOP_SCOPES + GenericUiVariantScope.SWING

    private val companionRegistry = CopyOnWriteArrayList<WebViewCompanionSpec>()

    init {
        registerBuiltInCompanions()
    }

    private fun registerBuiltInCompanions() {
        registerCompanion(
            WebViewCompanionSpec(
                extensionModulePath = MEDIA_MODULE_PATH,
                companionModulePath = MEDIA_WEBVIEW_MODULE_PATH,
                pluginRegistrarFqn = "com.nexustools.genericui.ext.media.webview.MediaWebViewExtension",
                optionFlagKey = GenericUiWebViewExtensionSpec.OPTION_ENABLE_MEDIA,
                defaultEnabled = false
            )
        )
        registerCompanion(
            WebViewCompanionSpec(
                extensionModulePath = CANVAS3D_MODULE_PATH,
                companionModulePath = CANVAS3D_WEBVIEW_MODULE_PATH,
                pluginRegistrarFqn = "com.nexustools.genericui.ext.canvas3d.webview.Canvas3DWebViewExtension",
                optionFlagKey = GenericUiWebViewExtensionSpec.OPTION_ENABLE_WEBGL,
                defaultEnabled = false
            )
        )
        registerCompanion(
            WebViewCompanionSpec(
                extensionModulePath = SVG_MODULE_PATH,
                companionModulePath = SVG_WEBVIEW_MODULE_PATH,
                pluginRegistrarFqn = "com.nexustools.genericui.ext.svg.webview.SvgWebViewExtension",
                optionFlagKey = GenericUiWebViewExtensionSpec.OPTION_ENABLE_SVG,
                defaultEnabled = true
            )
        )
        registerCompanion(
            WebViewCompanionSpec(
                extensionModulePath = KNODE_WEBSOCKETS_CLIENT_MODULE_PATH,
                companionModulePath = WEBVIEW_WEBSOCKETS_MODULE_PATH,
                pluginRegistrarFqn = "com.nexustools.genericui.ext.webview.websockets.WebSocketsWebViewExtension",
                optionFlagKey = GenericUiWebViewExtensionSpec.OPTION_ENABLE_WEBSOCKETS,
                defaultEnabled = false
            )
        )
        registerCompanion(
            WebViewCompanionSpec(
                extensionModulePath = NOTIFICATIONS_MODULE_PATH,
                companionModulePath = NOTIFICATIONS_WEBVIEW_MODULE_PATH,
                pluginRegistrarFqn = "com.nexustools.genericui.ext.notifications.webview.NotificationsWebViewExtension",
                optionFlagKey = GenericUiWebViewExtensionSpec.OPTION_ENABLE_NOTIFICATIONS,
                defaultEnabled = false
            )
        )
        registerCompanion(
            WebViewCompanionSpec(
                extensionModulePath = GAMEPAD_MODULE_PATH,
                companionModulePath = GAMEPAD_WEBVIEW_MODULE_PATH,
                pluginRegistrarFqn = "com.nexustools.genericui.ext.gamepad.webview.GamepadWebViewExtension",
                optionFlagKey = GenericUiWebViewExtensionSpec.OPTION_ENABLE_GAMEPAD,
                defaultEnabled = false
            )
        )
        registerCompanion(
            WebViewCompanionSpec(
                extensionModulePath = TEXT2SPEECH_MODULE_PATH,
                companionModulePath = TEXT2SPEECH_WEBVIEW_MODULE_PATH,
                pluginRegistrarFqn = "com.nexustools.genericui.ext.text2speech.webview.Text2SpeechWebViewExtension",
                optionFlagKey = GenericUiWebViewExtensionSpec.OPTION_ENABLE_TEXT_TO_SPEECH,
                defaultEnabled = false
            )
        )
        registerCompanion(
            WebViewCompanionSpec(
                extensionModulePath = SERVICE_WORKER_MODULE_PATH,
                companionModulePath = SERVICE_WORKER_WEBVIEW_MODULE_PATH,
                pluginRegistrarFqn = "com.nexustools.genericui.ext.serviceworker.webview.ServiceWorkerWebViewExtension",
                optionFlagKey = GenericUiWebViewExtensionSpec.OPTION_ENABLE_SERVICE_WORKER,
                defaultEnabled = false
            )
        )
        registerCompanion(
            WebViewCompanionSpec(
                extensionModulePath = PUSH_NOTIFICATIONS_MODULE_PATH,
                companionModulePath = PUSH_NOTIFICATIONS_WEBVIEW_MODULE_PATH,
                pluginRegistrarFqn = "com.nexustools.genericui.ext.pushnotifications.webview.PushNotificationsWebViewExtension",
                optionFlagKey = GenericUiWebViewExtensionSpec.OPTION_ENABLE_PUSH_NOTIFICATIONS,
                defaultEnabled = false
            )
        )
        registerCompanion(
            WebViewCompanionSpec(
                extensionModulePath = KNODE_LOCATION_MODULE_PATH,
                companionModulePath = WEBVIEW_LOCATION_MODULE_PATH,
                pluginRegistrarFqn = "com.nexustools.genericui.ext.webview.location.LocationWebViewExtension",
                optionFlagKey = GenericUiWebViewExtensionSpec.OPTION_ENABLE_LOCATION,
                defaultEnabled = false
            )
        )
        registerCompanion(
            WebViewCompanionSpec(
                extensionModulePath = KNODE_BLUETOOTH_MODULE_PATH,
                companionModulePath = WEBVIEW_BLUETOOTH_MODULE_PATH,
                pluginRegistrarFqn = "com.nexustools.genericui.ext.webview.bluetooth.BluetoothWebViewExtension",
                optionFlagKey = GenericUiWebViewExtensionSpec.OPTION_ENABLE_BLUETOOTH,
                defaultEnabled = false
            )
        )
        registerCompanion(
            WebViewCompanionSpec(
                extensionModulePath = KNODE_USB_MODULE_PATH,
                companionModulePath = WEBVIEW_USB_MODULE_PATH,
                pluginRegistrarFqn = "com.nexustools.genericui.ext.webview.usb.UsbWebViewExtension",
                optionFlagKey = GenericUiWebViewExtensionSpec.OPTION_ENABLE_USB,
                defaultEnabled = false
            )
        )
        registerCompanion(
            WebViewCompanionSpec(
                extensionModulePath = MEDIA_CAPTURE_MODULE_PATH,
                companionModulePath = MEDIA_CAPTURE_WEBVIEW_MODULE_PATH,
                pluginRegistrarFqn = "com.nexustools.genericui.ext.capture.webview.MediaCaptureWebViewExtension",
                optionFlagKey = GenericUiWebViewExtensionSpec.OPTION_ENABLE_MEDIA_CAPTURE,
                defaultEnabled = false
            )
        )
        registerCompanion(
            WebViewCompanionSpec(
                extensionModulePath = SPEECH2TEXT_MODULE_PATH,
                companionModulePath = SPEECH2TEXT_WEBVIEW_MODULE_PATH,
                pluginRegistrarFqn = "com.nexustools.genericui.ext.speech2text.webview.Speech2TextWebViewExtension",
                optionFlagKey = GenericUiWebViewExtensionSpec.OPTION_ENABLE_SPEECH2TEXT,
                defaultEnabled = false
            )
        )
        registerCompanion(
            WebViewCompanionSpec(
                extensionModulePath = KNODE_WEBRTC_MODULE_PATH,
                companionModulePath = WEBVIEW_WEBRTC_MODULE_PATH,
                pluginRegistrarFqn = "com.nexustools.genericui.ext.webview.webrtc.WebRtcWebViewExtension",
                optionFlagKey = GenericUiWebViewExtensionSpec.OPTION_ENABLE_WEBRTC,
                defaultEnabled = false
            )
        )
        registerCompanion(
            WebViewCompanionSpec(
                extensionModulePath = XR_MODULE_PATH,
                companionModulePath = XR_WEBVIEW_MODULE_PATH,
                pluginRegistrarFqn = "com.nexustools.genericui.ext.xr.webview.XrWebViewExtension",
                optionFlagKey = GenericUiWebViewExtensionSpec.OPTION_ENABLE_XR,
                defaultEnabled = false
            )
        )
        registerCompanion(
            WebViewCompanionSpec(
                extensionModulePath = KNODE_WEBAUTHN_MODULE_PATH,
                companionModulePath = WEBVIEW_WEBAUTHN_MODULE_PATH,
                pluginRegistrarFqn = "com.nexustools.genericui.ext.webview.webauthn.WebAuthnWebViewExtension",
                optionFlagKey = GenericUiWebViewExtensionSpec.OPTION_ENABLE_WEBAUTHN,
                defaultEnabled = false
            )
        )
        registerCompanion(
            WebViewCompanionSpec(
                extensionModulePath = PAYMENTS_MODULE_PATH,
                companionModulePath = PAYMENTS_WEBVIEW_MODULE_PATH,
                pluginRegistrarFqn = "com.nexustools.genericui.ext.payments.webview.PaymentsWebViewExtension",
                optionFlagKey = GenericUiWebViewExtensionSpec.OPTION_ENABLE_PAYMENTS,
                defaultEnabled = false
            )
        )
    }

    override val extensionModulePath: String = WEBVIEW_MODULE_PATH

    override val dslAlias: String = "webView"

    override val dslModulePath: String? = WEBVIEW_DSL_MODULE_PATH

    override val companionModules: Map<String, String> = mapOf(
        "knode:websockets-client" to WEBVIEW_WEBSOCKETS_MODULE_PATH,
        "knode:websockets:client" to WEBVIEW_WEBSOCKETS_MODULE_PATH,
        "knode:webrtc" to WEBVIEW_WEBRTC_MODULE_PATH,
        KNODE_WEBRTC_MODULE_PATH to WEBVIEW_WEBRTC_MODULE_PATH,
        "knode:location" to WEBVIEW_LOCATION_MODULE_PATH,
        KNODE_LOCATION_MODULE_PATH to WEBVIEW_LOCATION_MODULE_PATH,
        "knode:bluetooth" to WEBVIEW_BLUETOOTH_MODULE_PATH,
        KNODE_BLUETOOTH_MODULE_PATH to WEBVIEW_BLUETOOTH_MODULE_PATH,
        "knode:usb" to WEBVIEW_USB_MODULE_PATH,
        KNODE_USB_MODULE_PATH to WEBVIEW_USB_MODULE_PATH,
        "knode:webauthn" to WEBVIEW_WEBAUTHN_MODULE_PATH,
        KNODE_WEBAUTHN_MODULE_PATH to WEBVIEW_WEBAUTHN_MODULE_PATH
    )

    override val requiredKNodeExtensions: List<String> = listOf("ipc", "htmlparser")

    override val requiredKNodeBuiltins: List<String> = listOf(
        "fs",
        "path",
        "http",
        "https",
        "fetch",
        "net",
        "tls",
        "crypto",
        "zlib",
        "url"
    )

    override val requiredSwingRuntimeClasses: List<String> = listOf(
        "com.nexustools.genericui.ext.webview.desktop.process.WebViewWorkerMain"
    )

    override val includedBuildJvmDependencies: List<ExtensionIncludedBuildJvmDependency> = listOf(
        ExtensionIncludedBuildJvmDependency(
            buildName = "NJS",
            mavenGroup = "com.nexustools.njs",
            modulePaths = listOf(":common", ":jvm"),
            relativeBuildSubdir = "lib/NJS",
            requiredClasses = listOf(
                "com.nexustools.njs.runtime.Global",
                "com.nexustools.njs.compiler.JavaTranspiler"
            )
        )
    )

    override val secondaryExecutableSuffixes: List<String> = listOf("-wv", "-webview")

    fun registerCompanion(spec: WebViewCompanionSpec) {
        val extPath = spec.extensionModulePath.trim()
        val compPath = spec.companionModulePath.trim()
        val registrar = spec.pluginRegistrarFqn.trim()
        require(extPath.isNotEmpty() && compPath.isNotEmpty() && registrar.isNotEmpty()) {
            "WebViewCompanionSpec fields must not be blank"
        }
        val normalized = spec.copy(
            extensionModulePath = extPath,
            companionModulePath = compPath,
            pluginRegistrarFqn = registrar
        )
        companionRegistry.removeAll { it.extensionModulePath == extPath || it.companionModulePath == compPath }
        companionRegistry.add(normalized)
    }

    fun unregisterCompanion(extensionModulePath: String): Boolean =
        companionRegistry.removeAll { it.extensionModulePath == extensionModulePath.trim() }

    fun registeredCompanions(): List<WebViewCompanionSpec> = companionRegistry.toList()

    fun registeredCompanionModulePaths(): Set<String> =
        companionRegistry.mapTo(LinkedHashSet()) { it.companionModulePath }

    fun companionModulePathsFor(
        enabledModulePaths: Set<String>,
        options: Map<String, String> = emptyMap()
    ): List<String> = activeCompanionsFor(enabledModulePaths, options)
        .map { it.companionModulePath }
        .distinct()

    fun companionPluginRegisterCallsFor(
        enabledModulePaths: Set<String>,
        options: Map<String, String> = emptyMap()
    ): List<String> = activeCompanionsFor(enabledModulePaths, options)
        .map { normalizeRegistrarCall(it.pluginRegistrarFqn) }
        .distinct()

    private fun activeCompanionsFor(
        enabledModulePaths: Set<String>,
        options: Map<String, String>
    ): List<WebViewCompanionSpec> {
        if (WEBVIEW_MODULE_PATH !in enabledModulePaths) return emptyList()
        return companionRegistry.filter { spec ->
            isCompanionSourceEnabled(spec, enabledModulePaths) &&
                (spec.optionFlagKey == null ||
                    optionFlag(options, spec.optionFlagKey, defaultFlagForOptionKey(spec.optionFlagKey, spec.defaultEnabled)))
        }
    }

    private fun isCompanionSourceEnabled(
        spec: WebViewCompanionSpec,
        enabledModulePaths: Set<String>
    ): Boolean {
        if (spec.extensionModulePath in enabledModulePaths || spec.companionModulePath in enabledModulePaths) {
            return true
        }
        val normalizedSpecExt = normalizePotentialKNodePath(spec.extensionModulePath)
        if (normalizedSpecExt != null && normalizedSpecExt in enabledModulePaths) {
            return true
        }
        val targetExtPath = normalizedSpecExt ?: spec.extensionModulePath
        if (targetExtPath.startsWith(":extensions:")) {
            for (enabledPath in enabledModulePaths) {
                val normalizedEnabled = normalizePotentialKNodePath(enabledPath) ?: continue
                if (normalizedEnabled == targetExtPath) {
                    return true
                }
            }
        }
        return false
    }

    private fun normalizePotentialKNodePath(rawPath: String): String? {
        val trimmed = rawPath.trim()
        if (!trimmed.startsWith("knode:", ignoreCase = true)) return null
        val token = trimmed.substringAfter(':').trim()
        if (token.isEmpty()) return null
        return KNodeExtensionsConfig.normalizeExtensionPath(
            when (token.lowercase()) {
                "websockets-client", "websockets:client" -> KNODE_WEBSOCKETS_CLIENT_MODULE_PATH
                "binary-codecs" -> KNodeExtensionsConfig.MODULE_BINARY_CODECS
                "webrtc" -> KNODE_WEBRTC_MODULE_PATH
                "location" -> KNODE_LOCATION_MODULE_PATH
                "bluetooth" -> KNODE_BLUETOOTH_MODULE_PATH
                "usb" -> KNODE_USB_MODULE_PATH
                "webauthn" -> KNODE_WEBAUTHN_MODULE_PATH
                else -> token
            }
        )
    }

    private fun normalizeRegistrarCall(rawFqn: String): String {
        val trimmed = rawFqn.trim()
        return when {
            trimmed.endsWith("()") -> trimmed
            trimmed.endsWith(".register") -> "$trimmed()"
            else -> "$trimmed.register()"
        }
    }

    override fun requiredBuiltinModules(context: KNodeExtensionBuildContext): List<String> =
        if (isEnabled(context)) {
            listOf("fs", "path", "http", "https", "fetch", "net", "tls", "crypto", "zlib", "url")
        } else {
            emptyList()
        }

    fun resolveWorkerBinaryBaseName(baseName: String): String =
        "${baseName.trim().ifEmpty { "app" }}-wv"

    fun resolveGeneratedPackage(context: ExtensionBuildContext): String {
        val explicit = context.generatedPackageName.trim()
        if (explicit.isNotEmpty()) return explicit

        val mainFragPkg = context.discoveredFragments.firstOrNull {
            it.isMainFragment && it.packageName.isNotBlank()
        }?.packageName?.trim()
        if (!mainFragPkg.isNullOrEmpty()) {
            return if (mainFragPkg.endsWith(".generated")) mainFragPkg else "$mainFragPkg.generated"
        }

        val appIdPkg = context.appId.trim().takeIf { it.isNotEmpty() }
        if (appIdPkg != null) {
            return if (appIdPkg.endsWith(".generated")) appIdPkg else "$appIdPkg.generated"
        }

        return DEFAULT_GENERATED_PACKAGE
    }

    override fun providerInstallerCalls(
        backendScope: GenericUiVariantScope,
        context: ExtensionBuildContext
    ): List<String> {
        if (WEBVIEW_MODULE_PATH !in context.enabledExtensionModulePaths) return emptyList()
        val scopedProviders = when (backendScope) {
            GenericUiVariantScope.WINDOWS,
            GenericUiVariantScope.MACOS,
            GenericUiVariantScope.GTK,
            GenericUiVariantScope.KDE,
            GenericUiVariantScope.LINUX_COMMON,
            GenericUiVariantScope.NATIVE_DESKTOP_COMMON,
            GenericUiVariantScope.DESKTOP_COMMON ->
                listOf("com.nexustools.genericui.ext.webview.desktop.DesktopWebViewExtensionProvider.install()")
            GenericUiVariantScope.SWING ->
                listOf("com.nexustools.genericui.ext.webview.swing.SwingWebViewExtensionProvider.install()")
            GenericUiVariantScope.ANDROID ->
                listOf("com.nexustools.genericui.android.AndroidWebViewExtensionProvider.install()")
            GenericUiVariantScope.IOS,
            GenericUiVariantScope.IPADOS,
            GenericUiVariantScope.IOS_COMMON ->
                listOf("com.nexustools.genericui.ios.IosWebViewExtensionProvider.install()")
            GenericUiVariantScope.WEB ->
                listOf("com.nexustools.genericui.ext.webview.web.WebWebViewExtensionProvider.install()")
            else -> emptyList()
        }
        if (!isDesktopScope(backendScope)) return scopedProviders

        val genPkg = resolveGeneratedPackage(context)
        val workerBaseName = resolveWorkerBinaryBaseName(
            context.baseName.trim().ifEmpty {
                context.projectName.trim().ifEmpty { context.appName.trim() }
            }
        )
        val activeModules = context.enabledExtensionModulePaths + context.customExtensionModulePaths
        return buildDesktopRuntimePropertyCalls(
            backendScope = backendScope,
            genPkg = genPkg,
            workerBaseName = workerBaseName,
            options = context.extensionOptions
        ) + scopedProviders + companionPluginRegisterCallsFor(activeModules, context.extensionOptions)
    }

    override fun contributeDesktop(context: ExtensionBuildContext): DesktopExtensionContribution? {
        if (WEBVIEW_MODULE_PATH !in context.enabledExtensionModulePaths) return null

        val enabledDesktop = resolveEnabledDesktopScopes(context)
        if (enabledDesktop.isEmpty()) return null

        val genPkg = resolveGeneratedPackage(context)
        val pkgDir = genPkg.replace('.', '/')
        val rawBaseName = context.baseName.trim().ifEmpty {
            context.projectName.trim().ifEmpty { context.appName.trim() }
        }.ifEmpty { "app" }
        val workerBaseName = resolveWorkerBinaryBaseName(rawBaseName)

        val secondaryExes = mutableListOf<SecondaryDesktopExecutableContribution>()
        val generatedSources = mutableListOf<ExtensionGeneratedSource>()

        val hasNativeDesktop = NATIVE_DESKTOP_SCOPES.any { it in enabledDesktop }
        if (hasNativeDesktop) {
            secondaryExes.add(
                SecondaryDesktopExecutableContribution(
                    binaryBaseName = workerBaseName,
                    entryPointFqn = "$genPkg.mainWebViewWorker",
                    windowsSubsystem = "windows",
                    macosExtraLinkerOpts = listOf("-Wl,-rpath,@executable_path/../../../../Frameworks"),
                    macosHelperBundleSuffix = "WebView",
                    macosHelperBundleIdSuffix = "webview",
                    macosHelperLsUiElement = true,
                    legacyBinaryBaseNames = listOf("${rawBaseName}-webview", "genericui-webview-process")
                )
            )
            for (scope in NATIVE_DESKTOP_SCOPES) {
                if (scope !in enabledDesktop) continue
                val scopePascal = scope.id.replaceFirstChar { it.uppercaseChar() }
                val scopeInitStatements = resolveWorkerInitStatements(
                    context = context,
                    backendScope = scope,
                    genPkg = genPkg,
                    workerBaseName = workerBaseName
                )
                generatedSources.add(
                    ExtensionGeneratedSource(
                        relativeFilePath = "$pkgDir/Generated${scopePascal}WebViewWorkerMain.kt",
                        sourceCode = buildNativeDesktopWorkerMainSource(
                            genPkg = genPkg,
                            initStatements = scopeInitStatements
                        ),
                        targetScope = scope
                    )
                )
            }
        }

        if (GenericUiVariantScope.SWING in enabledDesktop) {
            val swingInitStatements = resolveWorkerInitStatements(
                context = context,
                backendScope = GenericUiVariantScope.SWING,
                genPkg = genPkg,
                workerBaseName = workerBaseName
            )
            generatedSources.add(
                ExtensionGeneratedSource(
                    relativeFilePath = "$pkgDir/GeneratedSwingWebViewWorkerMain.kt",
                    sourceCode = buildSwingWorkerMainSource(
                        genPkg = genPkg,
                        initStatements = swingInitStatements
                    ),
                    targetScope = GenericUiVariantScope.SWING
                )
            )
        }

        return DesktopExtensionContribution(
            secondaryExecutables = secondaryExes,
            generatedSources = generatedSources
        )
    }

    override fun contributeAppleMobile(context: ExtensionBuildContext): AppleMobileExtensionContribution? {
        if (WEBVIEW_MODULE_PATH !in context.enabledExtensionModulePaths) return null
        return AppleMobileExtensionContribution(
            infoPlistEntries = mapOf(
                "NSAppTransportSecurity" to mapOf(
                    "NSAllowsArbitraryLoadsInWebContent" to true
                )
            )
        )
    }

    internal fun buildDesktopRuntimePropertyCalls(
        backendScope: GenericUiVariantScope,
        genPkg: String,
        workerBaseName: String,
        options: Map<String, String>
    ): List<String> = buildList {
        val registryFqn = "com.nexustools.genericui.core.GenericUiExtensionRegistry"
        if (backendScope != GenericUiVariantScope.SWING) {
            add("$registryFqn.setExtensionProperty(${quoteKotlin("webview.desktop.workerBinaryBaseName")}, ${quoteKotlin(workerBaseName)})")
        }
        if (backendScope == GenericUiVariantScope.SWING || backendScope == GenericUiVariantScope.DESKTOP_COMMON) {
            add("$registryFqn.setExtensionProperty(${quoteKotlin("webview.swing.workerMainClass")}, ${quoteKotlin("$genPkg.GeneratedSwingWebViewWorkerMain")})")
        }
        add("$registryFqn.setExtensionProperty(${quoteKotlin("webview.capability.canvas2d")}, ${optionFlag(options, GenericUiWebViewExtensionSpec.OPTION_ENABLE_CANVAS2D, true)})")
        add("$registryFqn.setExtensionProperty(${quoteKotlin("webview.capability.webgl")}, ${optionFlag(options, GenericUiWebViewExtensionSpec.OPTION_ENABLE_WEBGL, false)})")
        add("$registryFqn.setExtensionProperty(${quoteKotlin("webview.capability.media")}, ${optionFlag(options, GenericUiWebViewExtensionSpec.OPTION_ENABLE_MEDIA, false)})")
        add("$registryFqn.setExtensionProperty(${quoteKotlin("webview.capability.svg")}, ${optionFlag(options, GenericUiWebViewExtensionSpec.OPTION_ENABLE_SVG, true)})")
        add("$registryFqn.setExtensionProperty(${quoteKotlin("webview.capability.webSockets")}, ${optionFlag(options, GenericUiWebViewExtensionSpec.OPTION_ENABLE_WEBSOCKETS, false)})")
        add("$registryFqn.setExtensionProperty(${quoteKotlin("webview.capability.notifications")}, ${optionFlag(options, GenericUiWebViewExtensionSpec.OPTION_ENABLE_NOTIFICATIONS, false)})")
        add("$registryFqn.setExtensionProperty(${quoteKotlin("webview.capability.gamepad")}, ${optionFlag(options, GenericUiWebViewExtensionSpec.OPTION_ENABLE_GAMEPAD, false)})")
        add("$registryFqn.setExtensionProperty(${quoteKotlin("webview.capability.text2Speech")}, ${optionFlag(options, GenericUiWebViewExtensionSpec.OPTION_ENABLE_TEXT_TO_SPEECH, false)})")
        add("$registryFqn.setExtensionProperty(${quoteKotlin("webview.capability.serviceWorker")}, ${optionFlag(options, GenericUiWebViewExtensionSpec.OPTION_ENABLE_SERVICE_WORKER, false)})")
        add("$registryFqn.setExtensionProperty(${quoteKotlin("webview.capability.pushNotifications")}, ${optionFlag(options, GenericUiWebViewExtensionSpec.OPTION_ENABLE_PUSH_NOTIFICATIONS, false)})")
        add("$registryFqn.setExtensionProperty(${quoteKotlin("webview.capability.location")}, ${optionFlag(options, GenericUiWebViewExtensionSpec.OPTION_ENABLE_LOCATION, false)})")
        add("$registryFqn.setExtensionProperty(${quoteKotlin("webview.capability.bluetooth")}, ${optionFlag(options, GenericUiWebViewExtensionSpec.OPTION_ENABLE_BLUETOOTH, false)})")
        add("$registryFqn.setExtensionProperty(${quoteKotlin("webview.capability.usb")}, ${optionFlag(options, GenericUiWebViewExtensionSpec.OPTION_ENABLE_USB, false)})")
        add("$registryFqn.setExtensionProperty(${quoteKotlin("webview.capability.mediaCapture")}, ${optionFlag(options, GenericUiWebViewExtensionSpec.OPTION_ENABLE_MEDIA_CAPTURE, false)})")
        add("$registryFqn.setExtensionProperty(${quoteKotlin("webview.capability.speech2Text")}, ${optionFlag(options, GenericUiWebViewExtensionSpec.OPTION_ENABLE_SPEECH2TEXT, false)})")
        add("$registryFqn.setExtensionProperty(${quoteKotlin("webview.capability.webrtc")}, ${optionFlag(options, GenericUiWebViewExtensionSpec.OPTION_ENABLE_WEBRTC, false)})")
        add("$registryFqn.setExtensionProperty(${quoteKotlin("webview.capability.xr")}, ${optionFlag(options, GenericUiWebViewExtensionSpec.OPTION_ENABLE_XR, false)})")
        add("$registryFqn.setExtensionProperty(${quoteKotlin("webview.capability.webauthn")}, ${optionFlag(options, GenericUiWebViewExtensionSpec.OPTION_ENABLE_WEBAUTHN, false)})")
        add("$registryFqn.setExtensionProperty(${quoteKotlin("webview.capability.payments")}, ${optionFlag(options, GenericUiWebViewExtensionSpec.OPTION_ENABLE_PAYMENTS, false)})")
        add("$registryFqn.setExtensionProperty(${quoteKotlin("webview.capability.storage")}, ${optionFlag(options, GenericUiWebViewExtensionSpec.OPTION_ENABLE_STORAGE, true)})")
        add("$registryFqn.setExtensionProperty(${quoteKotlin("webview.capability.shadowDom")}, ${optionFlag(options, GenericUiWebViewExtensionSpec.OPTION_ENABLE_SHADOW_DOM, true)})")
        add("$registryFqn.setExtensionProperty(${quoteKotlin("webview.capability.iframes")}, ${optionFlag(options, GenericUiWebViewExtensionSpec.OPTION_ENABLE_IFRAMES, true)})")
        add("$registryFqn.setExtensionProperty(${quoteKotlin("webview.capability.workers")}, ${optionFlag(options, GenericUiWebViewExtensionSpec.OPTION_ENABLE_WORKERS, true)})")
        add("$registryFqn.setExtensionProperty(${quoteKotlin("webview.httpCache.enabled")}, ${optionFlag(options, GenericUiWebViewExtensionSpec.OPTION_HTTP_CACHE_ENABLED, true)})")
        val cacheSubdir = options[GenericUiWebViewExtensionSpec.OPTION_HTTP_CACHE_SUBDIRECTORY]
            ?.trim()?.takeIf { it.isNotEmpty() } ?: "webview-http"
        add("$registryFqn.setExtensionProperty(${quoteKotlin("webview.httpCache.subdirectory")}, ${quoteKotlin(cacheSubdir)})")
        val maxTotal = options[GenericUiWebViewExtensionSpec.OPTION_HTTP_CACHE_MAX_TOTAL_BYTES]?.toLongOrNull() ?: (512L * 1024L * 1024L)
        add("$registryFqn.setExtensionProperty(${quoteKotlin("webview.httpCache.maxTotalBytes")}, ${maxTotal}L)")
        val maxEntry = options[GenericUiWebViewExtensionSpec.OPTION_HTTP_CACHE_MAX_ENTRY_BYTES]?.toLongOrNull() ?: (64L * 1024L * 1024L)
        add("$registryFqn.setExtensionProperty(${quoteKotlin("webview.httpCache.maxEntryBytes")}, ${maxEntry}L)")
        val maxEntries = options[GenericUiWebViewExtensionSpec.OPTION_HTTP_CACHE_MAX_ENTRIES]?.toIntOrNull() ?: 4096
        add("$registryFqn.setExtensionProperty(${quoteKotlin("webview.httpCache.maxEntries")}, $maxEntries)")
        val heurPct = options[GenericUiWebViewExtensionSpec.OPTION_HTTP_CACHE_HEURISTIC_FRESHNESS_PERCENT]?.toIntOrNull() ?: 10
        add("$registryFqn.setExtensionProperty(${quoteKotlin("webview.httpCache.heuristicFreshnessPercent")}, $heurPct)")
        val maxHeurSecs = options[GenericUiWebViewExtensionSpec.OPTION_HTTP_CACHE_MAX_HEURISTIC_FRESHNESS_SECONDS]?.toLongOrNull() ?: 604_800L
        add("$registryFqn.setExtensionProperty(${quoteKotlin("webview.httpCache.maxHeuristicFreshnessSeconds")}, ${maxHeurSecs}L)")
        add("$registryFqn.setExtensionProperty(${quoteKotlin("webview.httpCache.staleWhileRevalidate")}, ${optionFlag(options, GenericUiWebViewExtensionSpec.OPTION_HTTP_CACHE_STALE_WHILE_REVALIDATE, true)})")
        add("$registryFqn.setExtensionProperty(${quoteKotlin("webview.httpCache.staleIfError")}, ${optionFlag(options, GenericUiWebViewExtensionSpec.OPTION_HTTP_CACHE_STALE_IF_ERROR, true)})")
    }

    private fun resolveWorkerInitStatements(
        context: ExtensionBuildContext,
        backendScope: GenericUiVariantScope,
        genPkg: String,
        workerBaseName: String
    ): List<String> = buildList {
        val knodeBootstrap = context.extensionOptions[com.nexustools.genericui.plugin.GenericUiKNodeConfig.OPTION_KNODE_BOOTSTRAP_CALL]
            ?.trim()
            ?.takeIf { it.isNotEmpty() }
        if (knodeBootstrap != null) {
            add(knodeBootstrap)
        }
        val binaryCodecsEnabled = context.extensionOptions[ServiceWorkerExtensionContributor.OPTION_BINARY_CODECS_ENABLED]
            ?.toBooleanStrictOrNull() ?: true
        if (binaryCodecsEnabled) {
            add("$genPkg.GeneratedBinaryCodecRegistrar.registerAll()")
        }

        val resourcesEnabled = context.extensionOptions[ServiceWorkerExtensionContributor.OPTION_RESOURCES_ENABLED]
            ?.toBooleanStrictOrNull() ?: false
        val resPkg = context.extensionOptions[ServiceWorkerExtensionContributor.OPTION_RESOURCE_PACKAGE]?.trim().orEmpty()
        if (resourcesEnabled && resPkg.isNotEmpty()) {
            add("$resPkg.GeneratedResourceRegistry.ensureInitialized()")
        }

        val schemaEnabled = SchemaExtensionContributor.SCHEMA_MODULE_PATH in context.enabledExtensionModulePaths ||
            (context.extensionOptions[ServiceWorkerExtensionContributor.OPTION_SCHEMA_ENABLED]?.toBooleanStrictOrNull() == true)
        if (schemaEnabled) {
            val schemaPkg = SchemaExtensionContributor.resolveRegistrarPackage(context)
            add("com.nexustools.genericui.ext.schema.SchemaExtension.install()")
            add("$schemaPkg.GeneratedSchemaRegistrar.ensureRegistered()")
        }

        val enabled = context.enabledExtensionModulePaths
        val options = context.extensionOptions
        val enableCanvas2D = optionFlag(options, GenericUiWebViewExtensionSpec.OPTION_ENABLE_CANVAS2D, true)
        val enableWebGL = optionFlag(options, GenericUiWebViewExtensionSpec.OPTION_ENABLE_WEBGL, false)
        val enableMedia = optionFlag(options, GenericUiWebViewExtensionSpec.OPTION_ENABLE_MEDIA, false)
        val enableSvg = optionFlag(options, GenericUiWebViewExtensionSpec.OPTION_ENABLE_SVG, true)

        if (KNODE_IPC_MODULE_PATH in enabled || WEBVIEW_MODULE_PATH in enabled) {
            add("com.nexustools.knode.ipc.IpcExtension.registerProviders()")
        }
        if (SVG_MODULE_PATH in enabled || enableSvg) {
            add("com.nexustools.genericui.ext.svg.system.SystemSvgProvider.install()")
        }
        if (ALIEN_MODULE_PATH in enabled || WEBVIEW_MODULE_PATH in enabled) {
            add("com.nexustools.genericui.ext.alien.system.SystemAlienBootstrap.install()")
        }
        if (SVG_ALIEN_MODULE_PATH in enabled || enableSvg) {
            add("com.nexustools.genericui.ext.svg.alien.SvgAlienExtension.register()")
        }
        if (CANVAS2D_ALIEN_MODULE_PATH in enabled || enableCanvas2D || enableWebGL) {
            add("com.nexustools.genericui.ext.canvas2d.alien.Canvas2DAlienExtension.register()")
        }
        if (CANVAS3D_ALIEN_MODULE_PATH in enabled || enableWebGL) {
            add("com.nexustools.genericui.ext.canvas3d.alien.Canvas3DAlienExtension.register()")
        }
        if (MEDIA_MODULE_PATH in enabled || MEDIA_ALIEN_MODULE_PATH in enabled || enableMedia) {
            when (backendScope) {
                GenericUiVariantScope.SWING ->
                    add("com.nexustools.genericui.ext.media.swing.SwingMediaExtensionProvider.install()")
                GenericUiVariantScope.WINDOWS,
                GenericUiVariantScope.MACOS,
                GenericUiVariantScope.GTK,
                GenericUiVariantScope.KDE,
                GenericUiVariantScope.LINUX_COMMON,
                GenericUiVariantScope.NATIVE_DESKTOP_COMMON,
                GenericUiVariantScope.DESKTOP_COMMON ->
                    add("com.nexustools.genericui.ext.media.desktop.DesktopVlcMediaExtensionProvider.install()")
                else -> Unit
            }
            add("com.nexustools.genericui.ext.media.alien.MediaAlienExtension.register()")
        }

        addAll(
            buildDesktopRuntimePropertyCalls(
                backendScope = GenericUiVariantScope.DESKTOP_COMMON,
                genPkg = genPkg,
                workerBaseName = workerBaseName,
                options = options
            )
        )
        addAll(companionPluginRegisterCallsFor(enabled + context.customExtensionModulePaths, options))
    }

    private fun buildNativeDesktopWorkerMainSource(
        genPkg: String,
        initStatements: List<String>
    ): String = buildString {
        appendLine("package $genPkg")
        appendLine()
        appendLine("fun mainWebViewWorker(args: Array<String>) {")
        for (stmt in initStatements) {
            appendLine("    $stmt")
        }
        appendLine("    com.nexustools.genericui.ext.webview.desktop.process.WebViewWorkerMain.main(args)")
        appendLine("}")
    }

    private fun buildSwingWorkerMainSource(
        genPkg: String,
        initStatements: List<String>
    ): String = buildString {
        appendLine("package $genPkg")
        appendLine()
        appendLine("object GeneratedSwingWebViewWorkerMain {")
        appendLine("    @JvmStatic")
        appendLine("    fun main(args: Array<String>) {")
        for (stmt in initStatements) {
            appendLine("        $stmt")
        }
        appendLine("        com.nexustools.genericui.ext.webview.desktop.process.WebViewWorkerMain.main(args)")
        appendLine("    }")
        appendLine("}")
    }

    private fun resolveEnabledDesktopScopes(context: ExtensionBuildContext): List<GenericUiVariantScope> {
        if (ServiceWorkerExtensionContributor.OPTION_ENABLED_BACKENDS in context.extensionOptions) {
            val raw = context.extensionOptions[ServiceWorkerExtensionContributor.OPTION_ENABLED_BACKENDS]?.trim().orEmpty()
            if (raw.isEmpty()) return emptyList()
            val parsed = raw.split(',').mapNotNull { GenericUiVariantScope.fromNameOrNull(it) }.toSet()
            return ALL_DESKTOP_SCOPES.filter { it in parsed }
        }
        return ALL_DESKTOP_SCOPES
    }

    private fun isDesktopScope(scope: GenericUiVariantScope): Boolean = when (scope) {
        GenericUiVariantScope.WINDOWS,
        GenericUiVariantScope.MACOS,
        GenericUiVariantScope.GTK,
        GenericUiVariantScope.KDE,
        GenericUiVariantScope.SWING,
        GenericUiVariantScope.LINUX_COMMON,
        GenericUiVariantScope.NATIVE_DESKTOP_COMMON,
        GenericUiVariantScope.DESKTOP_COMMON -> true
        else -> false
    }

    private fun optionFlag(options: Map<String, String>, key: String, defaultValue: Boolean): Boolean =
        options[key]?.toBooleanStrictOrNull() ?: defaultValue

    private fun defaultFlagForOptionKey(key: String, fallback: Boolean): Boolean = when (key) {
        GenericUiWebViewExtensionSpec.OPTION_ENABLE_MEDIA,
        GenericUiWebViewExtensionSpec.OPTION_ENABLE_WEBGL,
        GenericUiWebViewExtensionSpec.OPTION_ENABLE_WEBSOCKETS,
        GenericUiWebViewExtensionSpec.OPTION_ENABLE_NOTIFICATIONS,
        GenericUiWebViewExtensionSpec.OPTION_ENABLE_GAMEPAD,
        GenericUiWebViewExtensionSpec.OPTION_ENABLE_TEXT_TO_SPEECH,
        GenericUiWebViewExtensionSpec.OPTION_ENABLE_SERVICE_WORKER,
        GenericUiWebViewExtensionSpec.OPTION_ENABLE_PUSH_NOTIFICATIONS,
        GenericUiWebViewExtensionSpec.OPTION_ENABLE_LOCATION,
        GenericUiWebViewExtensionSpec.OPTION_ENABLE_BLUETOOTH,
        GenericUiWebViewExtensionSpec.OPTION_ENABLE_USB,
        GenericUiWebViewExtensionSpec.OPTION_ENABLE_MEDIA_CAPTURE,
        GenericUiWebViewExtensionSpec.OPTION_ENABLE_SPEECH2TEXT,
        GenericUiWebViewExtensionSpec.OPTION_ENABLE_WEBRTC,
        GenericUiWebViewExtensionSpec.OPTION_ENABLE_XR,
        GenericUiWebViewExtensionSpec.OPTION_ENABLE_WEBAUTHN,
        GenericUiWebViewExtensionSpec.OPTION_ENABLE_PAYMENTS,
        GenericUiWebViewExtensionSpec.OPTION_ENABLE_DEVTOOLS -> false
        GenericUiWebViewExtensionSpec.OPTION_ENABLE_CANVAS2D,
        GenericUiWebViewExtensionSpec.OPTION_ENABLE_SVG,
        GenericUiWebViewExtensionSpec.OPTION_ENABLE_GPUPROCESS,
        GenericUiWebViewExtensionSpec.OPTION_ENABLE_STORAGE,
        GenericUiWebViewExtensionSpec.OPTION_ENABLE_SHADOW_DOM,
        GenericUiWebViewExtensionSpec.OPTION_ENABLE_IFRAMES,
        GenericUiWebViewExtensionSpec.OPTION_ENABLE_WORKERS -> true
        else -> fallback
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
