package com.nexustools.genericui.plugin.spi

import com.nexustools.genericui.plugin.GenericUiAndroidIntentFilterSpec
import com.nexustools.genericui.plugin.GenericUiDiscoveredFragment
import com.nexustools.genericui.plugin.GenericUiVariantScope
import com.nexustools.knode.gradle.spi.KNodeExtensionBuildContext
import org.gradle.api.GradleException
import java.io.File

/**
 * First-party SPI contributor for `:extensions:system:serviceworker` (`@MainServiceWorker`,
 * `@ServiceWorkerMessage`, Desktop background secondary executable & Swing main, Android foreground
 * service & optional boot receiver, and Web Service Worker binary wiring).
 *
 * Strictly enforces:
 * - Zero-Default Footprint: emits ZERO Android services/receivers/permissions, ZERO desktop
 *   secondary binaries/autostart, and ZERO Web worker scripts when no `@MainServiceWorker`
 *   applies to the target.
 * - Compile-time validation failing with [GradleException] when >1 `@MainServiceWorker` ties
 *   for any enabled backend, doesn't extend `ServiceWorker`, or lacks a zero-arg/all-default constructor.
 * - Honest iOS/iPadOS behavior: never instantiates `@MainServiceWorker` on iOS/iPadOS.
 */
object ServiceWorkerExtensionContributor : GenericUiExtensionContributor {

    const val SERVICE_WORKER_MODULE_PATH: String = ":extensions:system:serviceworker"
    const val DEFAULT_COMPOSITE_WORKER_FQN: String =
        "com.nexustools.genericui.ext.serviceworker.DefaultCompositeServiceWorker"
    const val OPTION_AUTOSTART: String = "serviceWorker.autostart"
    const val OPTION_TRAY_ICON: String = "serviceWorker.trayIcon"
    const val OPTION_MACOS_TRAY_ICON: String = "serviceWorker.macosTrayIcon"
    const val OPTION_MAC_LOCAL_NETWORK_DESC: String = "serviceWorker.macLocalNetworkUsageDescription"
    const val OPTION_MAC_BONJOUR_SERVICES: String = "serviceWorker.macBonjourServices"
    const val OPTION_OPEN_WINDOW_ON_LAUNCH: String = "serviceWorker.openWindowOnLaunch"
    const val OPTION_ANDROID_FGS_TYPE: String = "serviceWorker.androidForegroundServiceType"
    const val OPTION_ANDROID_SPECIAL_USE_SUBTYPE: String = "serviceWorker.androidSpecialUseFgsSubtype"
    const val OPTION_ENABLED_BACKENDS: String = ExtensionBuildContext.OPTION_ENABLED_BACKENDS
    const val OPTION_RESOURCES_ENABLED: String = ExtensionBuildContext.OPTION_RESOURCES_ENABLED
    const val OPTION_RESOURCE_PACKAGE: String = ExtensionBuildContext.OPTION_RESOURCE_PACKAGE
    const val OPTION_SCHEMA_ENABLED: String = ExtensionBuildContext.OPTION_SCHEMA_ENABLED
    const val OPTION_BINARY_CODECS_ENABLED: String = ExtensionBuildContext.OPTION_BINARY_CODECS_ENABLED
    const val OPTION_REGISTRAR_PACKAGE: String = "serviceWorkerRegistrarPackage"
    const val DEFAULT_REGISTRAR_PACKAGE: String = "com.nexustools.genericui.generated"

    private val DESKTOP_SCOPES = listOf(
        GenericUiVariantScope.WINDOWS,
        GenericUiVariantScope.MACOS,
        GenericUiVariantScope.GTK,
        GenericUiVariantScope.KDE,
        GenericUiVariantScope.SWING
    )

    override val extensionModulePath: String = SERVICE_WORKER_MODULE_PATH

    override val dslAlias: String = "serviceWorker"

    override val dslModulePath: String? = null

    override val companionModules: Map<String, String> = mapOf(
        ":extensions:ui:webview" to ":extensions:system:serviceworker:webview"
    )

    override val requiredKNodeExtensions: List<String> = listOf("ipc")

    override val requiredKNodeBuiltins: List<String> = listOf("fs", "path", "os")

    override val trayIconOptionKeys: List<String> = listOf(OPTION_TRAY_ICON)

    override val macosTrayIconOptionKeys: List<String> = listOf(OPTION_MACOS_TRAY_ICON)

    override val macosLocalNetworkDescOptionKeys: List<String> = listOf(OPTION_MAC_LOCAL_NETWORK_DESC)

    override val macosBonjourServicesOptionKeys: List<String> = listOf(OPTION_MAC_BONJOUR_SERVICES)

    override val secondaryExecutableNames: List<String> = listOf("serviceworker")

    override val secondaryExecutableSuffixes: List<String> = listOf("-sw")

    override fun requiredBuiltinModules(context: KNodeExtensionBuildContext): List<String> =
        if (isEnabled(context)) {
            requiredKNodeBuiltins
        } else {
            emptyList()
        }

    override fun contributeCodegen(context: ExtensionBuildContext): List<ExtensionCodegenContribution> =
        listOf(
            ExtensionCodegenContribution(
                id = "serviceWorkerCodecs",
                taskName = "generateGenericUiServiceWorkerCodecs",
                kind = com.nexustools.genericui.plugin.GenericUiCodegenTask.KIND_SERVICE_WORKER_CODECS,
                outputRelativeDir = "generated/genericui/serviceworker/commonMain/kotlin",
                description = "Validates @MainServiceWorker declarations and generates reflection-free @ServiceWorkerMessage codecs and registrar.",
                targetSourceSets = listOf("commonMain"),
                registrarPackageOptionKey = OPTION_REGISTRAR_PACKAGE,
                annotationNames = listOf("MainServiceWorker", "ServiceWorkerMessage")
            )
        )

    override fun contributeMainLaunchHooks(
        backendScope: GenericUiVariantScope,
        context: ExtensionBuildContext
    ): List<ExtensionMainLaunchHook> {
        val hooks = mutableListOf<ExtensionMainLaunchHook>()
        if (backendScope in DESKTOP_SCOPES && hasResolvedWorkerForBackend(context, backendScope)) {
            val workerOptionsExpr = buildOptionsExpressionForBackend(context, backendScope)
            hooks.add(
                ExtensionMainLaunchHook(
                    scope = backendScope,
                    requiresDescriptorInPreLaunch = true,
                    preLaunchStatements = listOf(
                        "com.nexustools.genericui.ext.serviceworker.ServiceWorkerExtension.configure($workerOptionsExpr)",
                        "if (!com.nexustools.genericui.ext.serviceworker.ServiceWorkerExtension.prepareDesktopMainLaunch(args)) {\n    return\n}"
                    )
                )
            )
        } else if (backendScope == GenericUiVariantScope.WEB &&
            hasResolvedWorkerForBackend(context, GenericUiVariantScope.WEB)
        ) {
            hooks.add(
                ExtensionMainLaunchHook(
                    scope = GenericUiVariantScope.WEB,
                    workerBranchCondition = "com.nexustools.genericui.web.WebWorkerGlobalBridge.isWorkerGlobalScope",
                    includeDescriptorAndFragmentSetupInWorkerBranch = true,
                    workerBranchStatements = listOf(
                        "com.nexustools.genericui.ext.serviceworker.ServiceWorkerExtension.ensureStarted()"
                    )
                )
            )
        }
        return hooks
    }

    override val annotationScanSpecs: List<ExtensionAnnotationScanSpec> = listOf(
        ExtensionAnnotationScanSpec(
            extensionModulePath = SERVICE_WORKER_MODULE_PATH,
            simpleAnnotationNames = setOf("MainServiceWorker"),
            qualifiedAnnotationNames = setOf("com.nexustools.genericui.ext.serviceworker.MainServiceWorker"),
            targetKinds = setOf(ExtensionAnnotationScanSpec.SymbolTargetKind.CLASS)
        ),
        ExtensionAnnotationScanSpec(
            extensionModulePath = SERVICE_WORKER_MODULE_PATH,
            simpleAnnotationNames = setOf("ServiceWorkerMessage"),
            qualifiedAnnotationNames = setOf("com.nexustools.genericui.ext.serviceworker.ServiceWorkerMessage"),
            targetKinds = setOf(ExtensionAnnotationScanSpec.SymbolTargetKind.CLASS)
        )
    )

    fun resolveRegistrarPackage(context: ExtensionBuildContext): String {
        val explicit = context.extensionOptions[OPTION_REGISTRAR_PACKAGE]?.trim()?.takeIf { it.isNotEmpty() }
        if (explicit != null) return explicit

        val genPkg = context.generatedPackageName.trim()
        if (genPkg.isNotEmpty()) return genPkg

        val mainFragPkg = context.discoveredFragments.firstOrNull {
            it.isMainFragment && it.packageName.isNotBlank()
        }?.packageName?.trim()
        if (!mainFragPkg.isNullOrEmpty()) return mainFragPkg

        val symPkg = context.discoveredSymbols.firstOrNull {
            it.extensionModulePath == SERVICE_WORKER_MODULE_PATH && it.packageName.isNotBlank()
        }?.packageName?.trim()
        if (!symPkg.isNullOrEmpty()) return symPkg

        val appIdPkg = context.appId.trim().takeIf { it.isNotEmpty() }
        if (appIdPkg != null) return appIdPkg

        return DEFAULT_REGISTRAR_PACKAGE
    }

    fun resolveRegistrarPackageFromSettings(
        explicitRegistrarPackage: String?,
        basePackageName: String?
    ): String {
        val explicit = explicitRegistrarPackage?.trim()?.takeIf { it.isNotEmpty() }
        if (explicit != null) return explicit
        return basePackageName?.trim()?.takeIf { it.isNotEmpty() } ?: DEFAULT_REGISTRAR_PACKAGE
    }

    fun resolveWorkerBinaryBaseName(baseName: String): String =
        "${baseName.trim().ifEmpty { "app" }}-sw"

    override fun validate(
        context: ExtensionBuildContext,
        symbols: List<GenericUiDiscoveredSymbol>
    ) {
        val mainWorkers = collectMainServiceWorkers(symbols, context.discoveredSymbols)
        if (mainWorkers.isEmpty()) return

        val inheritanceIndex = buildInheritanceIndex(context.projectRootDir, mainWorkers)
        for (sym in mainWorkers) {
            if (!sym.hasNoArgConstructor) {
                throw GradleException(
                    "@MainServiceWorker class '${sym.qualifiedName}' must declare a zero-arg constructor " +
                        "(or default values for all primary constructor parameters) so GenericUI can instantiate it."
                )
            }
            verifyExtendsServiceWorker(sym, inheritanceIndex)
        }

        val enabledBackends = resolveEnabledBackends(context)
        for (backend in enabledBackends) {
            resolveMainServiceWorkerForBackend(mainWorkers, backend)
        }
    }

    override fun providerInstallerCalls(
        backendScope: GenericUiVariantScope,
        context: ExtensionBuildContext
    ): List<String> {
        val workers = collectMainServiceWorkers(context.discoveredSymbols, emptyList())
        val workerFqn = resolveEffectiveWorkerQualifiedName(workers, backendScope, context) ?: return emptyList()
        val registrarPkg = resolveRegistrarPackage(context)
        val genPkg = context.generatedPackageName.trim().ifEmpty { registrarPkg }
        val optionsExpr = buildServiceWorkerOptionsExpr(
            context = context,
            hasWorker = backendScope != GenericUiVariantScope.IOS && backendScope != GenericUiVariantScope.IPADOS,
            swingWorkerMainClass = if (backendScope == GenericUiVariantScope.SWING) {
                "$genPkg.GeneratedSwingServiceWorkerMain"
            } else {
                ""
            }
        )
        return buildList {
            add("$registrarPkg.GeneratedServiceWorkerCodecRegistrar.registerAll()")
            if (backendScope == GenericUiVariantScope.IOS || backendScope == GenericUiVariantScope.IPADOS) {
                // Honest iOS/iPadOS behavior: never register or instantiate @MainServiceWorker.
                return@buildList
            }
            add("com.nexustools.genericui.ext.serviceworker.ServiceWorkerExtension.install($optionsExpr)")
            add("com.nexustools.genericui.ext.serviceworker.ServiceWorkerExtension.registerWorkerFactory { $workerFqn() }")
        }
    }

    override fun generatedLauncherSources(
        backendScope: GenericUiVariantScope,
        context: ExtensionBuildContext
    ): List<ExtensionGeneratedSource> = emptyList()

    override fun contributeAndroid(
        context: ExtensionBuildContext,
        fragment: GenericUiDiscoveredFragment?
    ): AndroidExtensionContribution? {
        if (fragment != null) return null
        val workers = collectMainServiceWorkers(context.discoveredSymbols, emptyList())
        validateWorkerListSingle(workers, GenericUiVariantScope.ANDROID, context.projectRootDir)
        val workerFqn = resolveEffectiveWorkerQualifiedName(workers, GenericUiVariantScope.ANDROID, context) ?: return null

        val autostart = context.extensionOptions[OPTION_AUTOSTART]?.toBooleanStrictOrNull() ?: false
        val fgsType = context.extensionOptions[OPTION_ANDROID_FGS_TYPE]?.trim()?.takeIf { it.isNotEmpty() }
            ?: "specialUse"
        val specialUseSubtype = context.extensionOptions[OPTION_ANDROID_SPECIAL_USE_SUBTYPE]?.trim()
            ?.takeIf { it.isNotEmpty() }
            ?: "GenericUI background ServiceWorker execution"

        val manifestPkg = context.appId.trim()
            .ifEmpty { context.generatedPackageName.trim().removeSuffix(".generated") }
            .ifEmpty { DEFAULT_REGISTRAR_PACKAGE }
        val pkgDir = manifestPkg.replace('.', '/')

        val permissions = buildList {
            add("android.permission.FOREGROUND_SERVICE")
            add("android.permission.POST_NOTIFICATIONS")
            for (token in parseFgsTokens(fgsType)) {
                mapFgsPermission(token)?.let { add(it) }
            }
            if (autostart) {
                add("android.permission.RECEIVE_BOOT_COMPLETED")
            }
        }.distinct()

        val fgsTokens = parseFgsTokens(fgsType)
        val serviceProperties = if ("specialUse" in fgsTokens) {
            mapOf("android.app.PROPERTY_SPECIAL_USE_FGS_SUBTYPE" to specialUseSubtype)
        } else {
            emptyMap()
        }

        val serviceContribution = AndroidServiceContribution(
            className = ".GeneratedAndroidServiceWorkerService",
            exported = false,
            enabled = true,
            foregroundServiceType = fgsType,
            properties = serviceProperties
        )

        val receivers = if (autostart) {
            listOf(
                AndroidReceiverContribution(
                    className = ".GeneratedAndroidServiceWorkerBootReceiver",
                    exported = false,
                    enabled = true,
                    intentFilters = listOf(
                        GenericUiAndroidIntentFilterSpec().apply {
                            action("android.intent.action.BOOT_COMPLETED")
                            action("android.intent.action.MY_PACKAGE_REPLACED")
                        }
                    )
                )
            )
        } else {
            emptyList()
        }

        val registrarPkg = resolveRegistrarPackage(context)
        val optionsExpr = buildServiceWorkerOptionsExpr(
            context = context,
            hasWorker = true,
            swingWorkerMainClass = ""
        )
        val knodeBootstrapRaw = context.extensionOptions[com.nexustools.genericui.plugin.GenericUiKNodeConfig.OPTION_KNODE_BOOTSTRAP_CALL]
            ?.trim()
            ?.takeIf { it.isNotEmpty() }
        val androidKnodeBootstrap = knodeBootstrapRaw?.let { call ->
            if (call.endsWith("()")) "${call.removeSuffix("()")} (applicationContext)".replace(" (", "(") else call
        }
        val binaryCodecsEnabled = context.extensionOptions[OPTION_BINARY_CODECS_ENABLED]?.toBooleanStrictOrNull() ?: true
        val androidInitStmts = buildList {
            if (androidKnodeBootstrap != null) {
                add(androidKnodeBootstrap)
            }
            if (binaryCodecsEnabled) {
                val genPkg = context.generatedPackageName.trim().ifEmpty { registrarPkg }
                add("$genPkg.GeneratedBinaryCodecRegistrar.registerAll()")
            }
            addAll(resolveFragmentMetadataStatements(context, GenericUiVariantScope.ANDROID))
            addAll(resolveNotificationWorkerInitStatements(context, GenericUiVariantScope.ANDROID))
            addAll(resolveWorkerExtensionInitStatements(context, GenericUiVariantScope.ANDROID))
        }.distinct()
        val generatedFiles = mutableListOf<ExtensionGeneratedSource>()
        generatedFiles.add(
            ExtensionGeneratedSource(
                relativeFilePath = "$pkgDir/GeneratedAndroidServiceWorkerService.kt",
                sourceCode = buildAndroidServiceSource(
                    manifestPkg = manifestPkg,
                    registrarPkg = registrarPkg,
                    workerQualifiedName = workerFqn,
                    optionsExpr = optionsExpr,
                    initStatements = androidInitStmts
                )
            )
        )
        if (autostart) {
            generatedFiles.add(
                ExtensionGeneratedSource(
                    relativeFilePath = "$pkgDir/GeneratedAndroidServiceWorkerBootReceiver.kt",
                    sourceCode = buildAndroidBootReceiverSource(manifestPkg)
                )
            )
        }

        return AndroidExtensionContribution(
            manifestContribution = AndroidManifestContribution(
                permissions = permissions,
                services = listOf(serviceContribution),
                receivers = receivers
            ),
            generatedSources = generatedFiles,
            applicationOnCreateStatements = listOf(
                "com.nexustools.genericui.ext.serviceworker.AndroidServiceWorkerController.registerServiceClass($manifestPkg.GeneratedAndroidServiceWorkerService::class.java)",
                "com.nexustools.genericui.ext.serviceworker.AndroidServiceWorkerController.installLifecycleObserverIfNeeded()"
            )
        )
    }

    override fun contributeDesktop(context: ExtensionBuildContext): DesktopExtensionContribution? {
        val workers = collectMainServiceWorkers(context.discoveredSymbols, emptyList())
        val fallbackComposite = workers.isEmpty() && shouldFallbackToCompositeWorker(context)
        if (workers.isEmpty() && !fallbackComposite) return null

        val enabledDesktop = resolveEnabledBackends(context).filter { it in DESKTOP_SCOPES }
        val scopesToCheck = enabledDesktop.ifEmpty { DESKTOP_SCOPES }
        val resolvedFqnsByScope = LinkedHashMap<GenericUiVariantScope, String>()
        for (scope in scopesToCheck) {
            val w = resolveMainServiceWorkerForBackend(workers, scope)
            if (w != null) {
                verifyExtendsServiceWorker(w, buildInheritanceIndex(context.projectRootDir, listOf(w)))
                if (!w.hasNoArgConstructor) {
                    throw GradleException(
                        "@MainServiceWorker class '${w.qualifiedName}' must declare a zero-arg constructor."
                    )
                }
                resolvedFqnsByScope[scope] = w.qualifiedName
            } else if (fallbackComposite) {
                resolvedFqnsByScope[scope] = DEFAULT_COMPOSITE_WORKER_FQN
            }
        }
        if (resolvedFqnsByScope.isEmpty()) return null

        val genPkg = context.generatedPackageName.trim().ifEmpty { resolveRegistrarPackage(context) }
        val registrarPkg = resolveRegistrarPackage(context)
        val pkgDir = genPkg.replace('.', '/')
        val autostart = context.extensionOptions[OPTION_AUTOSTART]?.toBooleanStrictOrNull() ?: false

        val secondaryExes = mutableListOf<SecondaryDesktopExecutableContribution>()
        val generatedSources = mutableListOf<ExtensionGeneratedSource>()

        val nativeDesktopScopes = listOf(
            GenericUiVariantScope.WINDOWS,
            GenericUiVariantScope.MACOS,
            GenericUiVariantScope.GTK,
            GenericUiVariantScope.KDE
        )
        val workerBaseName = resolveWorkerBinaryBaseName(context.baseName)
        val desktopInitStmts = resolveDesktopInitStatements(context)
        val hasAnyNativeDesktopWorker = nativeDesktopScopes.any { it in resolvedFqnsByScope }
        if (hasAnyNativeDesktopWorker) {
            secondaryExes.add(
                SecondaryDesktopExecutableContribution(
                    binaryBaseName = workerBaseName,
                    entryPointFqn = "$genPkg.mainServiceWorker",
                    windowsSubsystem = "windows",
                    macosExtraLinkerOpts = listOf("-Wl,-rpath,@executable_path/../../../../Frameworks"),
                    macosHelperBundleSuffix = "Service Worker",
                    macosHelperBundleIdSuffix = "serviceworker",
                    macosHelperLsUiElement = true,
                    legacyBinaryBaseNames = listOf("serviceworker")
                )
            )
            for (scope in nativeDesktopScopes) {
                val workerFqn = resolvedFqnsByScope[scope] ?: continue
                val scopeInitStmts = (desktopInitStmts +
                    resolveFragmentMetadataStatements(context, scope) +
                    resolveNotificationWorkerInitStatements(context, scope) +
                    resolveWorkerExtensionInitStatements(context, scope)).distinct()
                generatedSources.add(
                    ExtensionGeneratedSource(
                        relativeFilePath = "$pkgDir/Generated${scope.id.replaceFirstChar { it.uppercaseChar() }}ServiceWorkerMain.kt",
                        sourceCode = buildNativeDesktopServiceWorkerMainSource(
                            genPkg = genPkg,
                            registrarPkg = registrarPkg,
                            scope = scope,
                            workerQualifiedName = workerFqn,
                            optionsExpr = buildServiceWorkerOptionsExpr(context, hasWorker = true, swingWorkerMainClass = ""),
                            mainBaseName = context.baseName,
                            initStatements = scopeInitStmts
                        ),
                        targetScope = scope
                    )
                )
            }
        }

        val swingWorkerFqn = resolvedFqnsByScope[GenericUiVariantScope.SWING]
        if (swingWorkerFqn != null) {
            val swingInitStmts = (desktopInitStmts +
                resolveFragmentMetadataStatements(context, GenericUiVariantScope.SWING) +
                resolveNotificationWorkerInitStatements(context, GenericUiVariantScope.SWING) +
                resolveWorkerExtensionInitStatements(context, GenericUiVariantScope.SWING)).distinct()
            generatedSources.add(
                ExtensionGeneratedSource(
                    relativeFilePath = "$pkgDir/GeneratedSwingServiceWorkerMain.kt",
                    sourceCode = buildSwingServiceWorkerMainSource(
                        genPkg = genPkg,
                        registrarPkg = registrarPkg,
                        workerQualifiedName = swingWorkerFqn,
                        optionsExpr = buildServiceWorkerOptionsExpr(
                            context = context,
                            hasWorker = true,
                            swingWorkerMainClass = "$genPkg.GeneratedSwingServiceWorkerMain"
                        ),
                        mainBaseName = context.baseName,
                        initStatements = swingInitStmts
                    ),
                    targetScope = GenericUiVariantScope.SWING
                )
            )
        }

        val autostartEntries = if (autostart) {
            listOf(
                DesktopAutostartContribution(
                    identifier = "${context.appId}.serviceworker",
                    executableName = workerBaseName,
                    displayName = context.appName,
                    runAtStartup = true,
                    macosHelperBundleSuffix = "Service Worker"
                )
            )
        } else {
            emptyList()
        }

        val macPlistEntries = buildMap<String, Any> {
            put("LSMultipleInstancesProhibited", true)
            val localNet = context.extensionOptions[OPTION_MAC_LOCAL_NETWORK_DESC]?.trim()?.takeIf { it.isNotEmpty() }
            if (localNet != null) {
                put("NSLocalNetworkUsageDescription", localNet)
            }
            val bonjour = context.extensionOptions[OPTION_MAC_BONJOUR_SERVICES]
                ?.split(',')
                ?.map { it.trim() }
                ?.filter { it.isNotEmpty() }
                ?.distinct()
                .orEmpty()
            if (bonjour.isNotEmpty()) {
                put("NSBonjourServices", bonjour)
            }
        }

        return DesktopExtensionContribution(
            secondaryExecutables = secondaryExes,
            autostartEntries = autostartEntries,
            generatedSources = generatedSources,
            macosInfoPlistEntries = macPlistEntries
        )
    }

    override fun contributeAppleMobile(context: ExtensionBuildContext): AppleMobileExtensionContribution? = null

    override fun contributeWebServiceWorker(context: ExtensionBuildContext): WebServiceWorkerContribution? {
        val workers = collectMainServiceWorkers(context.discoveredSymbols, emptyList())
        val webWorker = resolveMainServiceWorkerForBackend(workers, GenericUiVariantScope.WEB)
        if (webWorker != null) {
            verifyExtendsServiceWorker(webWorker, buildInheritanceIndex(context.projectRootDir, listOf(webWorker)))
            if (!webWorker.hasNoArgConstructor) {
                throw GradleException(
                    "@MainServiceWorker class '${webWorker.qualifiedName}' must declare a zero-arg constructor."
                )
            }
        } else if (!(workers.isEmpty() && shouldFallbackToCompositeWorker(context))) {
            return null
        }
        val genPkg = context.generatedPackageName.trim().ifEmpty { resolveRegistrarPackage(context) }
        val base = context.baseName.trim().ifEmpty { "app" }
        return WebServiceWorkerContribution(
            enableServiceWorker = true,
            workerBinaries = listOf(
                WebWorkerBinarySpec(
                    binaryBaseName = base,
                    entryPointFqn = "$genPkg.mainWebServiceWorker",
                    serviceWorker = true
                )
            )
        )
    }

    fun hasResolvedWorkerForBackend(
        context: ExtensionBuildContext,
        backendScope: GenericUiVariantScope
    ): Boolean = resolveWorkerQualifiedNameForBackend(context, backendScope) != null

    fun resolveWorkerQualifiedNameForBackend(
        context: ExtensionBuildContext,
        backendScope: GenericUiVariantScope
    ): String? {
        val workers = collectMainServiceWorkers(context.discoveredSymbols, emptyList())
        return resolveEffectiveWorkerQualifiedName(workers, backendScope, context)
    }

    private fun shouldFallbackToCompositeWorker(context: ExtensionBuildContext): Boolean {
        val active = context.enabledExtensionModulePaths + context.customExtensionModulePaths
        return ServiceNotificationsExtensionContributor.SERVICE_NOTIFICATIONS_MODULE_PATH in active
    }

    private fun resolveEffectiveWorkerQualifiedName(
        workers: List<GenericUiDiscoveredSymbol>,
        backendScope: GenericUiVariantScope,
        context: ExtensionBuildContext
    ): String? {
        resolveMainServiceWorkerForBackend(workers, backendScope)?.let { return it.qualifiedName }
        if (workers.isEmpty() &&
            shouldFallbackToCompositeWorker(context) &&
            backendScope != GenericUiVariantScope.IOS &&
            backendScope != GenericUiVariantScope.IPADOS &&
            backendScope != GenericUiVariantScope.IOS_COMMON
        ) {
            return DEFAULT_COMPOSITE_WORKER_FQN
        }
        return null
    }

    fun buildOptionsExpressionForBackend(
        context: ExtensionBuildContext,
        backendScope: GenericUiVariantScope
    ): String {
        val registrarPkg = resolveRegistrarPackage(context)
        val genPkg = context.generatedPackageName.trim().ifEmpty { registrarPkg }
        val hasWorker = backendScope != GenericUiVariantScope.IOS &&
            backendScope != GenericUiVariantScope.IPADOS &&
            hasResolvedWorkerForBackend(context, backendScope)
        return buildServiceWorkerOptionsExpr(
            context = context,
            hasWorker = hasWorker,
            swingWorkerMainClass = if (backendScope == GenericUiVariantScope.SWING && hasWorker) {
                "$genPkg.GeneratedSwingServiceWorkerMain"
            } else {
                ""
            }
        )
    }

    private fun validateWorkerListSingle(
        workers: List<GenericUiDiscoveredSymbol>,
        backend: GenericUiVariantScope,
        projectRootDir: File
    ) {
        if (workers.isEmpty()) return
        val index = buildInheritanceIndex(projectRootDir, workers)
        for (w in workers) {
            if (!w.hasNoArgConstructor) {
                throw GradleException(
                    "@MainServiceWorker class '${w.qualifiedName}' must declare a zero-arg constructor."
                )
            }
            verifyExtendsServiceWorker(w, index)
        }
        resolveMainServiceWorkerForBackend(workers, backend)
    }

    private fun collectMainServiceWorkers(
        primary: List<GenericUiDiscoveredSymbol>,
        secondary: List<GenericUiDiscoveredSymbol>
    ): List<GenericUiDiscoveredSymbol> =
        (primary + secondary)
            .filter {
                it.annotationName == "MainServiceWorker" &&
                    (it.extensionModulePath == SERVICE_WORKER_MODULE_PATH ||
                        it.qualifiedAnnotationName == "com.nexustools.genericui.ext.serviceworker.MainServiceWorker")
            }
            .distinctBy { it.qualifiedName }

    private fun resolveEnabledBackends(context: ExtensionBuildContext): List<GenericUiVariantScope> {
        val raw = context.extensionOptions[OPTION_ENABLED_BACKENDS]?.trim().orEmpty()
        if (raw.isNotEmpty()) {
            val parsed = raw.split(',').mapNotNull { GenericUiVariantScope.fromNameOrNull(it) }.distinct()
            if (parsed.isNotEmpty()) return parsed
        }
        return GenericUiVariantScope.ALL_BACKENDS
    }

    private fun resolveMainServiceWorkerForBackend(
        workers: List<GenericUiDiscoveredSymbol>,
        backend: GenericUiVariantScope
    ): GenericUiDiscoveredSymbol? {
        data class RankedWorker(val symbol: GenericUiDiscoveredSymbol, val rank: Int)
        val candidates = workers.mapNotNull { sym ->
            val scopes = sym.targetScopes.ifEmpty { listOf(GenericUiVariantScope.COMMON) }
            val matching = scopes.filter { it.matchesBackend(backend) }
            val maxRank = matching.maxOfOrNull { it.specificityRank } ?: return@mapNotNull null
            RankedWorker(sym, maxRank)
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
                "Conflicting @MainServiceWorker declarations apply to target '${backend.id}' " +
                    "at specificity rank $highestRank: $details. At most one @MainServiceWorker class may " +
                    "apply to any enabled backend."
            )
        }
        return winners.single().symbol
    }

    private fun buildInheritanceIndex(
        projectRootDir: File,
        workers: List<GenericUiDiscoveredSymbol>
    ): Map<String, List<String>> {
        val superMap = LinkedHashMap<String, List<String>>()
        val files = linkedSetOf<File>()
        if (projectRootDir.exists() && projectRootDir.isDirectory) {
            val srcDir = File(projectRootDir, "src")
            if (srcDir.exists() && srcDir.isDirectory) {
                srcDir.walkTopDown()
                    .filter { it.isFile && it.extension.equals("kt", ignoreCase = true) }
                    .forEach { files.add(it) }
            }
        }
        for (w in workers) {
            if (w.sourceFilePath.isNotBlank()) {
                val f = File(w.sourceFilePath)
                if (f.isFile) files.add(f)
            }
        }
        val classRegex = Regex("""class\s+([A-Za-z_][A-Za-z0-9_]*)(?:<[^>]*>)?(?:\s*(?:(?:public|internal|private|protected)\s+)?constructor)?(?:\s*\([^)]*\))?\s*(?::\s*([^\r\n{]+))?""")
        for (f in files) {
            val text = try {
                f.readText(Charsets.UTF_8)
            } catch (_: Throwable) {
                null
            } ?: continue
            val pkg = Regex("""(?m)^\s*package\s+([A-Za-z0-9_.]+)""").find(text)?.groupValues?.get(1)?.trim().orEmpty()
            for (m in classRegex.findAll(text)) {
                val name = m.groupValues[1]
                val rawSupers = m.groupValues.getOrNull(2).orEmpty().trim()
                val supers = if (rawSupers.isEmpty()) {
                    emptyList()
                } else {
                    rawSupers.split(',')
                        .map { it.trim().substringBefore('(').substringBefore('<').trim() }
                        .filter { it.isNotEmpty() }
                }
                val qName = if (pkg.isEmpty()) name else "$pkg.$name"
                superMap[qName] = supers
                superMap.putIfAbsent(name, supers)
            }
        }
        return superMap
    }

    private fun verifyExtendsServiceWorker(
        sym: GenericUiDiscoveredSymbol,
        inheritanceIndex: Map<String, List<String>>
    ) {
        val explicitFlag = sym.attributes["extendsServiceWorker"]?.trim()?.lowercase()
        if (explicitFlag == "false") {
            throw GradleException(
                "@MainServiceWorker class '${sym.qualifiedName}' must extend " +
                    "com.nexustools.genericui.ext.serviceworker.ServiceWorker."
            )
        }
        if (explicitFlag == "true") return

        val explicitSupers = sym.attributes["superTypes"]
            ?.split(',')
            ?.map { it.trim() }
            ?.filter { it.isNotEmpty() }
        val directSupers = explicitSupers ?: inheritanceIndex[sym.qualifiedName] ?: inheritanceIndex[sym.symbolName]
        if (directSupers == null) {
            if (sym.sourceFilePath.isBlank() && "superTypes" !in sym.attributes) {
                return
            }
            throw GradleException(
                "@MainServiceWorker class '${sym.qualifiedName}' must extend " +
                    "com.nexustools.genericui.ext.serviceworker.ServiceWorker."
            )
        }

        val visited = linkedSetOf<String>()
        val queue = ArrayDeque(directSupers)
        while (queue.isNotEmpty()) {
            val candidate = queue.removeFirst()
            if (candidate == "ServiceWorker" ||
                candidate == "com.nexustools.genericui.ext.serviceworker.ServiceWorker" ||
                candidate == "DaemonGuiServiceWorker" ||
                candidate == "com.nexustools.genericui.ext.daemongui.DaemonGuiServiceWorker"
            ) {
                return
            }
            if (visited.add(candidate)) {
                inheritanceIndex[candidate]?.forEach { queue.addLast(it) }
            }
        }
        throw GradleException(
            "@MainServiceWorker class '${sym.qualifiedName}' must extend " +
                "com.nexustools.genericui.ext.serviceworker.ServiceWorker."
        )
    }

    private fun parseFgsTokens(rawType: String): List<String> =
        rawType.split('|', ',', ';', ' ').map { it.trim() }.filter { it.isNotEmpty() }

    private fun mapFgsPermission(token: String): String? = when (token) {
        "specialUse" -> "android.permission.FOREGROUND_SERVICE_SPECIAL_USE"
        "mediaPlayback" -> "android.permission.FOREGROUND_SERVICE_MEDIA_PLAYBACK"
        "dataSync" -> "android.permission.FOREGROUND_SERVICE_DATA_SYNC"
        "microphone" -> "android.permission.FOREGROUND_SERVICE_MICROPHONE"
        "camera" -> "android.permission.FOREGROUND_SERVICE_CAMERA"
        "location" -> "android.permission.FOREGROUND_SERVICE_LOCATION"
        "connectedDevice" -> "android.permission.FOREGROUND_SERVICE_CONNECTED_DEVICE"
        "mediaProjection" -> "android.permission.FOREGROUND_SERVICE_MEDIA_PROJECTION"
        "phoneCall" -> "android.permission.FOREGROUND_SERVICE_PHONE_CALL"
        "health" -> "android.permission.FOREGROUND_SERVICE_HEALTH"
        "remoteMessaging" -> "android.permission.FOREGROUND_SERVICE_REMOTE_MESSAGING"
        "systemExempted" -> "android.permission.FOREGROUND_SERVICE_SYSTEM_EXEMPTED"
        else -> null
    }

    private fun buildServiceWorkerOptionsExpr(
        context: ExtensionBuildContext,
        hasWorker: Boolean,
        swingWorkerMainClass: String
    ): String {
        val autostart = context.extensionOptions[OPTION_AUTOSTART]?.toBooleanStrictOrNull() ?: false
        val openWindowOnLaunch = context.extensionOptions[OPTION_OPEN_WINDOW_ON_LAUNCH]?.toBooleanStrictOrNull() ?: true
        val trayIcon = context.extensionOptions[OPTION_TRAY_ICON]?.trim()?.takeIf { it.isNotEmpty() }
        val macosTrayIcon = context.extensionOptions[OPTION_MACOS_TRAY_ICON]?.trim()?.takeIf { it.isNotEmpty() }
        val fgsType = context.extensionOptions[OPTION_ANDROID_FGS_TYPE]?.trim()?.takeIf { it.isNotEmpty() } ?: "specialUse"
        val specialSubtype = context.extensionOptions[OPTION_ANDROID_SPECIAL_USE_SUBTYPE]?.trim()
            ?.takeIf { it.isNotEmpty() } ?: "GenericUI background ServiceWorker execution"
        val workerBinaryBaseName = resolveWorkerBinaryBaseName(context.baseName)
        return "com.nexustools.genericui.ext.serviceworker.ServiceWorkerOptions(" +
            "appId = ${quoteKotlin(context.appId)}, " +
            "appName = ${quoteKotlin(context.appName)}, " +
            "baseName = ${quoteKotlin(context.baseName)}, " +
            "autostart = $autostart, " +
            "trayIcon = ${trayIcon?.let { quoteKotlin(it) } ?: "null"}, " +
            "openWindowOnLaunch = $openWindowOnLaunch, " +
            "androidForegroundServiceType = ${quoteKotlin(fgsType)}, " +
            "androidSpecialUseFgsSubtype = ${quoteKotlin(specialSubtype)}, " +
            "hasWorker = $hasWorker, " +
            "swingWorkerMainClass = ${quoteKotlin(swingWorkerMainClass)}, " +
            "macosTrayIcon = ${macosTrayIcon?.let { quoteKotlin(it) } ?: "null"}, " +
            "workerBinaryBaseName = ${quoteKotlin(workerBinaryBaseName)})"
    }

    private fun buildAndroidServiceSource(
        manifestPkg: String,
        registrarPkg: String,
        workerQualifiedName: String,
        optionsExpr: String,
        initStatements: List<String> = emptyList()
    ): String {
        val initBlock = if (initStatements.isEmpty()) {
            ""
        } else {
            initStatements.joinToString("\n") { "        $it" } + "\n"
        }
        return """package $manifestPkg

import android.app.Service
import android.content.Intent
import android.os.IBinder

open class GeneratedAndroidServiceWorkerService : Service() {

    override fun onCreate() {
        super.onCreate()
        $registrarPkg.GeneratedServiceWorkerCodecRegistrar.registerAll()
${initBlock}        com.nexustools.genericui.ext.serviceworker.ServiceWorkerExtension.install($optionsExpr)
        com.nexustools.genericui.ext.serviceworker.ServiceWorkerExtension.registerWorkerFactory { $workerQualifiedName() }
        com.nexustools.genericui.ext.serviceworker.AndroidServiceWorkerController.updateOptions($optionsExpr)
        com.nexustools.genericui.ext.serviceworker.AndroidServiceWorkerController.onServiceCreated(this) { $workerQualifiedName() }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int =
        com.nexustools.genericui.ext.serviceworker.AndroidServiceWorkerController.onServiceStartCommand(this, intent, flags, startId)

    override fun onBind(intent: Intent?): IBinder =
        com.nexustools.genericui.ext.serviceworker.AndroidServiceWorkerController.onServiceBind(this, intent)

    override fun onDestroy() {
        com.nexustools.genericui.ext.serviceworker.AndroidServiceWorkerController.onServiceDestroyed(this)
        super.onDestroy()
    }
}
"""
    }

    private fun buildAndroidBootReceiverSource(manifestPkg: String): String = """package $manifestPkg

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

open class GeneratedAndroidServiceWorkerBootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context?, intent: Intent?) {
        if (context == null) return
        val action = intent?.action ?: return
        if (action == Intent.ACTION_BOOT_COMPLETED || action == Intent.ACTION_MY_PACKAGE_REPLACED) {
            com.nexustools.genericui.ext.serviceworker.AndroidServiceWorkerController.onBootCompleted(
                context,
                GeneratedAndroidServiceWorkerService::class.java
            )
        }
    }
}
"""

    private fun resolveDesktopInitStatements(context: ExtensionBuildContext): List<String> = buildList {
        val knodeBootstrap = context.extensionOptions[com.nexustools.genericui.plugin.GenericUiKNodeConfig.OPTION_KNODE_BOOTSTRAP_CALL]
            ?.trim()
            ?.takeIf { it.isNotEmpty() }
        if (knodeBootstrap != null) {
            add(knodeBootstrap)
        }
        val resourcesEnabled = context.extensionOptions[OPTION_RESOURCES_ENABLED]?.toBooleanStrictOrNull() ?: false
        val resPkg = context.extensionOptions[OPTION_RESOURCE_PACKAGE]?.trim().orEmpty()
        if (resourcesEnabled && resPkg.isNotEmpty()) {
            add("$resPkg.GeneratedResourceRegistry.ensureInitialized()")
        }
        val schemaEnabled = SchemaExtensionContributor.SCHEMA_MODULE_PATH in context.enabledExtensionModulePaths ||
            (context.extensionOptions[OPTION_SCHEMA_ENABLED]?.toBooleanStrictOrNull() == true)
        if (schemaEnabled) {
            val schemaPkg = SchemaExtensionContributor.resolveRegistrarPackage(context)
            add("com.nexustools.genericui.ext.schema.SchemaExtension.install()")
            add("$schemaPkg.GeneratedSchemaRegistrar.ensureRegistered()")
        }
        val binaryCodecsEnabled = context.extensionOptions[OPTION_BINARY_CODECS_ENABLED]?.toBooleanStrictOrNull() ?: true
        if (binaryCodecsEnabled) {
            val genPkg = context.generatedPackageName.trim().ifEmpty { resolveRegistrarPackage(context) }
            add("$genPkg.GeneratedBinaryCodecRegistrar.registerAll()")
        }
        val activeExtPaths = context.enabledExtensionModulePaths + context.customExtensionModulePaths
        if (DaemonGuiExtensionContributor.DAEMON_GUI_MODULE_PATH in activeExtPaths) {
            add(DaemonGuiExtensionContributor.buildDaemonGuiInstallerCall(context))
        }
        addAll(RemoteExtensionContributor.providerInstallerCalls(GenericUiVariantScope.DESKTOP_COMMON, context))
    }

    private fun resolveWorkerExtensionInitStatements(
        context: ExtensionBuildContext,
        scope: GenericUiVariantScope
    ): List<String> = buildList {
        val activeExtPaths = context.enabledExtensionModulePaths + context.customExtensionModulePaths
        if (DaemonGuiExtensionContributor.DAEMON_GUI_MODULE_PATH in activeExtPaths) {
            add(DaemonGuiExtensionContributor.buildDaemonGuiInstallerCall(context))
        }
        addAll(RemoteExtensionContributor.providerInstallerCalls(scope, context))
    }

    private fun resolveNotificationWorkerInitStatements(
        context: ExtensionBuildContext,
        scope: GenericUiVariantScope
    ): List<String> = buildList {
        addAll(NotificationsExtensionContributor.providerInstallerCalls(scope, context))
        addAll(ServiceNotificationsExtensionContributor.providerInstallerCalls(scope, context))
    }

    private fun resolveFragmentMetadataStatements(
        context: ExtensionBuildContext,
        scope: GenericUiVariantScope
    ): List<String> {
        val matching = context.discoveredFragments
            .filter { frag ->
                !frag.isApplicationClass &&
                    (frag.targets.isEmpty() || frag.targets.any { it.matchesBackend(scope) })
            }
            .distinctBy { it.qualifiedName }
            .sortedBy { it.qualifiedName }

        val mainCandidates = matching.filter { it.isMainFragment }
        val winningMainQName: String? = if (mainCandidates.isEmpty()) {
            null
        } else {
            val maxRank = mainCandidates.maxOf { frag ->
                val targets = frag.targets.ifEmpty { listOf(GenericUiVariantScope.COMMON) }
                targets.filter { it.matchesBackend(scope) }.maxOfOrNull { it.specificityRank } ?: -1
            }
            val winners = mainCandidates.filter { frag ->
                val targets = frag.targets.ifEmpty { listOf(GenericUiVariantScope.COMMON) }
                (targets.filter { it.matchesBackend(scope) }.maxOfOrNull { it.specificityRank } ?: -1) == maxRank
            }
            if (winners.size == 1) winners.single().qualifiedName else null
        }

        return matching.map { frag ->
            val isMain = if (winningMainQName != null) {
                frag.qualifiedName == winningMainQName
            } else {
                frag.isMainFragment
            }
            val effectiveDialog = if (isMain || frag.isMainFragment) false else frag.dialog
            "com.nexustools.genericui.component.fragment.FragmentRegistry.registerMetadata(" +
                "fragmentClass = ${frag.qualifiedName}::class, " +
                "fragmentId = ${quoteKotlin(frag.qualifiedName)}, " +
                "route = ${quoteKotlin(frag.route.trim())}, " +
                "label = ${quoteKotlin(frag.label.trim())}, " +
                "isMainFragment = $isMain, " +
                "multipleWindows = ${frag.multipleWindows}, " +
                "dialog = $effectiveDialog)"
        }
    }

    private fun buildNativeDesktopServiceWorkerMainSource(
        genPkg: String,
        registrarPkg: String,
        scope: GenericUiVariantScope,
        workerQualifiedName: String,
        optionsExpr: String,
        mainBaseName: String,
        initStatements: List<String> = emptyList()
    ): String {
        val (backendInitCode, eventLoopCode, stopLoopCode) = when (scope) {
            GenericUiVariantScope.WINDOWS -> Triple(
                """            com.nexustools.genericui.windows.WindowsApplicationNativeImpl.installWindowsThemeDetector()
            com.nexustools.genericui.windows.WindowsApplicationNativeImpl.interactiveWin32GuiEnabled = true
            com.nexustools.genericui.core.GenericUI.initialize(com.nexustools.genericui.windows.WindowsNativeFactory())
            com.nexustools.genericui.core.GenericUI.defaultThemeConfig = $genPkg.GeneratedWindowsAppDescriptor.create().themeConfig""",
                "            com.nexustools.genericui.windows.Win32NativeWindowHost.runMessageLoop()",
                "            com.nexustools.genericui.windows.WindowsHeadlessTrayLoop.requestQuit()"
            )
            GenericUiVariantScope.MACOS -> Triple(
                """            com.nexustools.genericui.macos.MacosApplicationNativeImpl.installMacosThemeDetector()
            com.nexustools.genericui.macos.MacosApplicationNativeImpl.interactiveMacosGuiEnabled = true
            com.nexustools.genericui.core.GenericUI.initialize(com.nexustools.genericui.macos.MacosNativeFactory())
            com.nexustools.genericui.core.GenericUI.defaultThemeConfig = $genPkg.GeneratedMacosAppDescriptor.create().themeConfig
            com.nexustools.genericui.macos.MacosNativeWindowHost.prepareEventLoop()""",
                "            com.nexustools.genericui.macos.MacosNativeWindowHost.runEventLoop()",
                "            com.nexustools.genericui.macos.MacosNativeWindowHost.terminateEventLoop()"
            )
            GenericUiVariantScope.GTK -> Triple(
                """            com.nexustools.genericui.gtk.GtkApplicationNativeImpl.installGtkThemeDetector()
            com.nexustools.genericui.gtk.GtkApplicationNativeImpl.interactiveGtkGuiEnabled = true
            com.nexustools.genericui.core.GenericUI.initialize(com.nexustools.genericui.gtk.GtkNativeFactory())
            com.nexustools.genericui.core.GenericUI.defaultThemeConfig = $genPkg.GeneratedGtkAppDescriptor.create().themeConfig
            com.nexustools.genericui.gtk.GtkNativeWindowHost.prepareEventLoop()""",
                "            com.nexustools.genericui.gtk.GtkNativeWindowHost.runEventLoop()",
                "            com.nexustools.genericui.gtk.GtkNativeWindowHost.terminateEventLoop()"
            )
            GenericUiVariantScope.KDE -> Triple(
                """            com.nexustools.genericui.kde.KdeApplicationNativeImpl.installKdeThemeDetector()
            com.nexustools.genericui.kde.KdeApplicationNativeImpl.interactiveKdeGuiEnabled = true
            com.nexustools.genericui.core.GenericUI.initialize(com.nexustools.genericui.kde.KdeNativeFactory())
            com.nexustools.genericui.core.GenericUI.defaultThemeConfig = $genPkg.GeneratedKdeAppDescriptor.create().themeConfig
            com.nexustools.genericui.kde.KdeNativeWindowHost.prepareEventLoop()""",
                "            com.nexustools.genericui.kde.KdeNativeWindowHost.runEventLoop()",
                "            com.nexustools.genericui.kde.KdeNativeWindowHost.terminateEventLoop()"
            )
            else -> Triple("", "", "")
        }

        val initBlock = if (initStatements.isEmpty()) {
            ""
        } else {
            initStatements.joinToString("\n") { "    $it" } + "\n"
        }
        return """package $genPkg

fun mainServiceWorker(args: Array<String>) {
${initBlock}    $registrarPkg.GeneratedServiceWorkerCodecRegistrar.registerAll()
    com.nexustools.genericui.ext.serviceworker.ServiceWorkerExtension.configure($optionsExpr)
    com.nexustools.genericui.ext.serviceworker.ServiceWorkerExtension.runDesktopWorkerMain(
        args = args,
        backendInit = {
$backendInitCode
        },
        eventLoopRunner = {
$eventLoopCode
        },
        eventLoopStopper = {
$stopLoopCode
        },
        workerFactory = { $workerQualifiedName() },
        mainBinaryBaseName = ${quoteKotlin(mainBaseName)}
    )
}
"""
    }

    private fun buildSwingServiceWorkerMainSource(
        genPkg: String,
        registrarPkg: String,
        workerQualifiedName: String,
        optionsExpr: String,
        mainBaseName: String,
        initStatements: List<String> = emptyList()
    ): String {
        val initBlock = if (initStatements.isEmpty()) {
            ""
        } else {
            initStatements.joinToString("\n") { "    $it" } + "\n"
        }
        return """@file:JvmName("GeneratedSwingServiceWorkerMain")

package $genPkg

fun main(args: Array<String>) {
${initBlock}    $registrarPkg.GeneratedServiceWorkerCodecRegistrar.registerAll()
    com.nexustools.genericui.ext.serviceworker.ServiceWorkerExtension.configure($optionsExpr)
    var swingApp: com.nexustools.genericui.nativeimpl.shell.ApplicationNativeImpl<*>? = null
    com.nexustools.genericui.ext.serviceworker.ServiceWorkerExtension.runDesktopWorkerMain(
        args = args,
        backendInit = {
            com.nexustools.genericui.swing.SwingApplicationImpl.interactiveSwingGuiEnabled = true
            com.nexustools.genericui.swing.SwingApplicationImpl.installSwingThemeDetector()
            val factory = com.nexustools.genericui.swing.SwingNativeFactory()
            com.nexustools.genericui.core.GenericUI.initialize(factory)
            com.nexustools.genericui.core.GenericUI.defaultThemeConfig = $genPkg.GeneratedSwingAppDescriptor.create().themeConfig
            swingApp = factory.createApplication()
        },
        eventLoopRunner = {
            swingApp?.runEventLoop {}
        },
        eventLoopStopper = {
            swingApp?.exitApplication(0)
        },
        workerFactory = { $workerQualifiedName() },
        mainBinaryBaseName = ${quoteKotlin(mainBaseName)}
    )
}
"""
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
