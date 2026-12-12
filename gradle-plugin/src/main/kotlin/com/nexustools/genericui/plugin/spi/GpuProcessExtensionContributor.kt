package com.nexustools.genericui.plugin.spi

import com.nexustools.genericui.plugin.GenericUiGpuProcessExtensionSpec
import com.nexustools.genericui.plugin.GenericUiVariantScope
import com.nexustools.knode.gradle.spi.KNodeExtensionBuildContext

/**
 * Built-in SPI contributor for `:extensions:graphics:gpuprocess` on Desktop targets:
 * - Native Desktop (`WINDOWS`, `MACOS`, `GTK`, `KDE`): contributes a dedicated
 *   `${baseName}-gpu` [SecondaryDesktopExecutableContribution] whose generated entrypoint
 *   (`mainGpuProcess`) registers binary codecs, GPU providers, and `IpcExtension`, then runs
 *   `com.nexustools.genericui.ext.gpuprocess.GpuProcessMain.main(args)`.
 * - Swing (`SWING`): contributes `<genPkg>.GeneratedSwingGpuProcessMain` (`@JvmStatic fun main`)
 *   inside the main JVM fat JAR.
 * - Runtime properties: records the Swing GPU main class, native GPU binary base name, and
 *   installs `GpuProcessExtension` with configured watchdog/fallback options.
 */
object GpuProcessExtensionContributor : GenericUiExtensionContributor {

    const val GPU_PROCESS_MODULE_PATH: String = ":extensions:graphics:gpuprocess"
    const val DEFAULT_GENERATED_PACKAGE: String = "com.nexustools.genericui.generated"

    private val NATIVE_DESKTOP_SCOPES = listOf(
        GenericUiVariantScope.WINDOWS,
        GenericUiVariantScope.MACOS,
        GenericUiVariantScope.GTK,
        GenericUiVariantScope.KDE
    )

    private val ALL_DESKTOP_SCOPES = NATIVE_DESKTOP_SCOPES + GenericUiVariantScope.SWING

    override val extensionModulePath: String = GPU_PROCESS_MODULE_PATH

    override val dslAlias: String = "gpuProcess"

    override val dslModulePath: String? = null

    override val targetScopes: List<GenericUiVariantScope> = listOf(GenericUiVariantScope.DESKTOP_COMMON)

    override val requiredExtensionModulePaths: List<String> = listOf(":extensions:graphics:gpu")

    override val requiredKNodeExtensions: List<String> = listOf("ipc")

    override val requiredKNodeBuiltins: List<String> = listOf("fs", "path", "os", "child_process")

    override val secondaryExecutableSuffixes: List<String> = listOf("-gpu")

    override fun requiredBuiltinModules(context: KNodeExtensionBuildContext): List<String> =
        if (isEnabled(context)) {
            listOf("fs", "path", "os", "child_process")
        } else {
            emptyList()
        }

    fun resolveGpuBinaryBaseName(baseName: String): String =
        "${baseName.trim().ifEmpty { "app" }}-gpu"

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
        if (GPU_PROCESS_MODULE_PATH !in context.enabledExtensionModulePaths) return emptyList()
        if (!isDesktopScope(backendScope)) return emptyList()

        val genPkg = resolveGeneratedPackage(context)
        val gpuBaseName = resolveGpuBinaryBaseName(resolveRawBaseName(context))
        return buildDesktopRuntimeInstallerCalls(
            backendScope = backendScope,
            genPkg = genPkg,
            gpuBaseName = gpuBaseName,
            options = context.extensionOptions
        )
    }

    override fun contributeDesktop(context: ExtensionBuildContext): DesktopExtensionContribution? {
        if (GPU_PROCESS_MODULE_PATH !in context.enabledExtensionModulePaths) return null

        val enabledDesktop = resolveEnabledDesktopScopes(context)
        if (enabledDesktop.isEmpty()) return null

        val genPkg = resolveGeneratedPackage(context)
        val pkgDir = genPkg.replace('.', '/')
        val gpuBaseName = resolveGpuBinaryBaseName(resolveRawBaseName(context))

        val secondaryExes = mutableListOf<SecondaryDesktopExecutableContribution>()
        val generatedSources = mutableListOf<ExtensionGeneratedSource>()
        val initStatements = resolveGpuProcessInitStatements(
            context = context,
            genPkg = genPkg,
            gpuBaseName = gpuBaseName
        )

        val hasNativeDesktop = NATIVE_DESKTOP_SCOPES.any { it in enabledDesktop }
        if (hasNativeDesktop) {
            secondaryExes.add(
                SecondaryDesktopExecutableContribution(
                    binaryBaseName = gpuBaseName,
                    entryPointFqn = "$genPkg.mainGpuProcess",
                    windowsSubsystem = "windows",
                    windowsExtraLibs = listOf("d3d11", "dxgi", "ole32"),
                    macosExtraLinkerOpts = listOf(
                        "-Wl,-rpath,@executable_path/../../../../Frameworks",
                        "-framework", "IOSurface",
                        "-framework", "Metal",
                        "-framework", "CoreFoundation"
                    ),
                    linuxExtraLinkerOpts = listOf("-ldl", "-lrt", "-lpthread"),
                    macosHelperBundleSuffix = "GPU",
                    macosHelperBundleIdSuffix = "gpu",
                    macosHelperLsUiElement = true
                )
            )
            for (scope in NATIVE_DESKTOP_SCOPES) {
                if (scope !in enabledDesktop) continue
                val scopePascal = scope.id.replaceFirstChar { it.uppercaseChar() }
                generatedSources.add(
                    ExtensionGeneratedSource(
                        relativeFilePath = "$pkgDir/Generated${scopePascal}GpuProcessMain.kt",
                        sourceCode = buildNativeDesktopGpuMainSource(
                            genPkg = genPkg,
                            initStatements = initStatements + "com.nexustools.genericui.ext.gpu.desktop.DesktopGpuProvider.install()"
                        ),
                        targetScope = scope
                    )
                )
            }
        }

        if (GenericUiVariantScope.SWING in enabledDesktop) {
            generatedSources.add(
                ExtensionGeneratedSource(
                    relativeFilePath = "$pkgDir/GeneratedSwingGpuProcessMain.kt",
                    sourceCode = buildSwingGpuMainSource(
                        genPkg = genPkg,
                        initStatements = initStatements + "com.nexustools.genericui.ext.gpu.swing.SwingGpuProvider.install()"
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

    internal fun buildDesktopRuntimeInstallerCalls(
        backendScope: GenericUiVariantScope,
        genPkg: String,
        gpuBaseName: String,
        options: Map<String, String>
    ): List<String> = buildList {
        val registryFqn = "com.nexustools.genericui.core.GenericUiExtensionRegistry"
        add("com.nexustools.knode.ipc.IpcExtension.registerProviders()")
        if (backendScope != GenericUiVariantScope.SWING) {
            add("$registryFqn.setExtensionProperty(${quoteKotlin("gpuprocess.desktop.binaryBaseName")}, ${quoteKotlin(gpuBaseName)})")
        }
        if (backendScope == GenericUiVariantScope.SWING || backendScope == GenericUiVariantScope.DESKTOP_COMMON) {
            add("$registryFqn.setExtensionProperty(${quoteKotlin("gpuprocess.swing.mainClass")}, ${quoteKotlin("$genPkg.GeneratedSwingGpuProcessMain")})")
        }
        add(buildGpuProcessInstallExpression(gpuBaseName, "$genPkg.GeneratedSwingGpuProcessMain", options))
    }

    private fun resolveGpuProcessInitStatements(
        context: ExtensionBuildContext,
        genPkg: String,
        gpuBaseName: String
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
        add("com.nexustools.knode.ipc.IpcExtension.registerProviders()")
        addAll(
            buildDesktopRuntimeInstallerCalls(
                backendScope = GenericUiVariantScope.DESKTOP_COMMON,
                genPkg = genPkg,
                gpuBaseName = gpuBaseName,
                options = context.extensionOptions
            )
        )
    }

    private fun buildGpuProcessInstallExpression(
        gpuBaseName: String,
        swingMainClass: String,
        options: Map<String, String>
    ): String {
        val preferHardwareVulkan = optionBool(options, GenericUiGpuProcessExtensionSpec.OPTION_PREFER_HARDWARE_VULKAN, true)
        val allowAngleFallback = optionBool(options, GenericUiGpuProcessExtensionSpec.OPTION_ALLOW_ANGLE_FALLBACK, true)
        val allowSoftwareFallback = optionBool(options, GenericUiGpuProcessExtensionSpec.OPTION_ALLOW_SOFTWARE_FALLBACK, true)
        val swingSubprocessMode = optionBool(options, GenericUiGpuProcessExtensionSpec.OPTION_SWING_SUBPROCESS_MODE, true)
        val maxCrashRestarts = optionInt(options, GenericUiGpuProcessExtensionSpec.OPTION_MAX_CRASH_RESTARTS, 3)
        val watchdogTimeoutMs = optionLong(options, GenericUiGpuProcessExtensionSpec.OPTION_WATCHDOG_TIMEOUT_MS, 5_000L)
        val enableGpuTelemetry = optionBool(options, GenericUiGpuProcessExtensionSpec.OPTION_ENABLE_GPU_TELEMETRY, true)

        return buildString {
            append("com.nexustools.genericui.ext.gpuprocess.GpuProcessExtension.install(")
            append("com.nexustools.genericui.ext.gpuprocess.GpuProcessConfig(")
            append("preferHardwareVulkan = $preferHardwareVulkan, ")
            append("allowAngleFallback = $allowAngleFallback, ")
            append("allowSoftwareFallback = $allowSoftwareFallback, ")
            append("swingSubprocessMode = $swingSubprocessMode, ")
            append("maxCrashRestarts = $maxCrashRestarts, ")
            append("watchdogTimeoutMs = ${watchdogTimeoutMs}L, ")
            append("enableGpuTelemetry = $enableGpuTelemetry, ")
            append("desktopBinaryBaseName = ${quoteKotlin(gpuBaseName)}, ")
            append("swingMainClass = ${quoteKotlin(swingMainClass)}")
            append("))")
        }
    }

    private fun buildNativeDesktopGpuMainSource(
        genPkg: String,
        initStatements: List<String>
    ): String = buildString {
        appendLine("package $genPkg")
        appendLine()
        appendLine("fun mainGpuProcess(args: Array<String>) {")
        for (stmt in initStatements.distinct()) {
            appendLine("    $stmt")
        }
        appendLine("    com.nexustools.genericui.ext.gpuprocess.GpuProcessMain.main(args)")
        appendLine("}")
    }

    private fun buildSwingGpuMainSource(
        genPkg: String,
        initStatements: List<String>
    ): String = buildString {
        appendLine("package $genPkg")
        appendLine()
        appendLine("object GeneratedSwingGpuProcessMain {")
        appendLine("    @JvmStatic")
        appendLine("    fun main(args: Array<String>) {")
        for (stmt in initStatements.distinct()) {
            appendLine("        $stmt")
        }
        appendLine("        com.nexustools.genericui.ext.gpuprocess.GpuProcessMain.main(args)")
        appendLine("    }")
        appendLine("}")
    }

    private fun resolveRawBaseName(context: ExtensionBuildContext): String =
        context.baseName.trim().ifEmpty {
            context.projectName.trim().ifEmpty { context.appName.trim() }
        }.ifEmpty { "app" }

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

    private fun optionBool(options: Map<String, String>, key: String, default: Boolean): Boolean =
        options[key]?.toBooleanStrictOrNull() ?: default

    private fun optionInt(options: Map<String, String>, key: String, default: Int): Int =
        options[key]?.toIntOrNull() ?: default

    private fun optionLong(options: Map<String, String>, key: String, default: Long): Long =
        options[key]?.toLongOrNull() ?: default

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
