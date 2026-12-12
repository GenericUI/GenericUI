package com.nexustools.genericui.plugin.spi

import com.nexustools.genericui.plugin.GenericUiDiscoveredFragment
import com.nexustools.genericui.plugin.GenericUiVariantScope
import com.nexustools.knode.gradle.KNodeTargetScope
import com.nexustools.knode.gradle.spi.KNodeAndroidExtensionContribution
import com.nexustools.knode.gradle.spi.KNodeAnnotationScanSpec
import com.nexustools.knode.gradle.spi.KNodeDesktopExtensionContribution
import com.nexustools.knode.gradle.spi.KNodeExtensionBuildContext
import com.nexustools.knode.gradle.spi.KNodeExtensionContributor
import com.nexustools.knode.gradle.spi.KNodeGeneratedSource

/**
 * Extension-agnostic build SPI implemented by first-party and third-party GenericUI extension
 * plugin contributors (via `ServiceLoader` or `META-INF/genericui/extensions/<id>.json`).
 *
 * Extends [KNodeExtensionContributor] so GenericUI extension contributors participate natively in
 * KNode SPI discovery, builtin module requirements, annotation scans, and code generation while
 * preserving GenericUI-specific Android Activity, Apple Mobile, Web Service Worker, and Theme SCSS
 * hooks queried via [GenericUiExtensionContributorRegistry].
 */
interface GenericUiExtensionContributor : KNodeExtensionContributor {
    val extensionModulePath: String

    override val id: String
        get() = extensionModulePath.trimStart(':').replace(':', '.')

    override val triggerModulePaths: Set<String>
        get() = setOf(extensionModulePath)

    val dslAlias: String?
        get() = null

    val dslModulePath: String?
        get() = null

    val alienModulePath: String?
        get() = null

    val requiredExtensionModulePaths: List<String>
        get() = emptyList()

    val targetScopes: List<GenericUiVariantScope>
        get() = emptyList()

    val companionModules: Map<String, String>
        get() = emptyMap()

    val providerInstallersByScope: Map<GenericUiVariantScope, List<String>>
        get() = emptyMap()

    val requiredKNodeExtensions: List<String>
        get() = emptyList()

    val requiredKNodeBuiltins: List<String>
        get() = emptyList()

    val requiredSwingRuntimeClasses: List<String>
        get() = emptyList()

    val includedBuildJvmDependencies: List<ExtensionIncludedBuildJvmDependency>
        get() = emptyList()

    val trayIconOptionKeys: List<String>
        get() = emptyList()

    val macosTrayIconOptionKeys: List<String>
        get() = emptyList()

    val macosLocalNetworkDescOptionKeys: List<String>
        get() = emptyList()

    val macosBonjourServicesOptionKeys: List<String>
        get() = emptyList()

    val secondaryExecutableNames: List<String>
        get() = emptyList()

    val secondaryExecutableSuffixes: List<String>
        get() = emptyList()

    val annotationScanSpecs: List<ExtensionAnnotationScanSpec>
        get() = emptyList()

    val binaryCodecScanSpecs: List<ExtensionAnnotationScanSpec>
        get() = emptyList()

    override fun requiredBuiltinModules(context: KNodeExtensionBuildContext): List<String> =
        if (isEnabled(context)) requiredKNodeBuiltins else emptyList()

    override fun isEnabled(context: KNodeExtensionBuildContext): Boolean {
        val active = context.enabledExtensionModulePaths + context.customExtensionModulePaths
        return triggerModulePaths.any { it in active } || extensionModulePath in active
    }

    override fun annotationScanSpec(): KNodeAnnotationScanSpec? {
        if (annotationScanSpecs.isEmpty()) return null
        val simpleNames = linkedSetOf<String>()
        val qualifiedNames = linkedSetOf<String>()
        for (spec in annotationScanSpecs) {
            simpleNames.addAll(spec.simpleAnnotationNames)
            qualifiedNames.addAll(spec.qualifiedAnnotationNames)
        }
        if (simpleNames.isEmpty() && qualifiedNames.isEmpty()) return null
        return KNodeAnnotationScanSpec(
            annotationSimpleNames = simpleNames,
            annotationQualifiedNames = qualifiedNames
        )
    }

    override fun providerInstallerCalls(
        scope: KNodeTargetScope,
        context: KNodeExtensionBuildContext
    ): List<String> = providerInstallerCalls(
        backendScope = scope.toGenericUiScope(),
        context = context.toExtensionBuildContext()
    )

    override fun generateSources(
        scope: KNodeTargetScope,
        context: KNodeExtensionBuildContext
    ): List<KNodeGeneratedSource> = generatedLauncherSources(
        backendScope = scope.toGenericUiScope(),
        context = context.toExtensionBuildContext()
    ).map { gen ->
        KNodeGeneratedSource(
            relativePath = gen.relativeFilePath,
            content = gen.sourceCode
        )
    }

    override fun contributeAndroid(
        context: KNodeExtensionBuildContext
    ): KNodeAndroidExtensionContribution? {
        val guiContribution = contributeAndroid(
            context = context.toExtensionBuildContext(),
            fragment = null
        ) ?: return null
        return KNodeAndroidExtensionContribution(
            manifestPermissions = guiContribution.manifestContribution.permissions
        )
    }

    override fun contributeDesktop(
        scope: KNodeTargetScope,
        context: KNodeExtensionBuildContext
    ): KNodeDesktopExtensionContribution? {
        val guiContribution = contributeDesktop(context.toExtensionBuildContext()) ?: return null
        if (guiContribution.macosInfoPlistEntries.isEmpty()) return null
        return KNodeDesktopExtensionContribution(
            infoPlistEntries = guiContribution.macosInfoPlistEntries
        )
    }

    fun providerInstallerCalls(
        backendScope: GenericUiVariantScope,
        context: ExtensionBuildContext
    ): List<String> = resolveScopedInstallers(backendScope)

    fun resolveScopedInstallers(backendScope: GenericUiVariantScope): List<String> {
        val byScope = providerInstallersByScope
        if (byScope.isEmpty()) return emptyList()
        return resolveMostSpecificList(byScope, backendScope)
    }

    fun contributeNativeBundles(context: ExtensionBuildContext): List<ExtensionNativeBundleSpec> = emptyList()

    fun contributeMavenDependencies(context: ExtensionBuildContext): List<ExtensionMavenDependencySpec> = emptyList()

    fun contributeCodegen(context: ExtensionBuildContext): List<ExtensionCodegenContribution> = emptyList()

    fun contributeMainLaunchHooks(
        backendScope: GenericUiVariantScope,
        context: ExtensionBuildContext
    ): List<ExtensionMainLaunchHook> = emptyList()

    fun contributeAppDelegateBridgeMethods(
        context: ExtensionBuildContext
    ): List<ExtensionAppDelegateBridgeMethod> = emptyList()

    companion object {
        fun resolveMostSpecificList(
            byScope: Map<GenericUiVariantScope, List<String>>,
            targetScope: GenericUiVariantScope
        ): List<String> {
            if (byScope.isEmpty()) return emptyList()
            val chain = GenericUiVariantScope.chainFromCommonToTarget(targetScope)
            for (idx in chain.indices.reversed()) {
                byScope[chain[idx]]?.let { return it }
            }
            return emptyList()
        }
    }

    fun generatedLauncherSources(
        backendScope: GenericUiVariantScope,
        context: ExtensionBuildContext
    ): List<ExtensionGeneratedSource> = emptyList()

    fun contributeAndroid(
        context: ExtensionBuildContext,
        fragment: GenericUiDiscoveredFragment?
    ): AndroidExtensionContribution? = null

    fun contributeDesktop(context: ExtensionBuildContext): DesktopExtensionContribution? = null

    fun contributeAppleMobile(context: ExtensionBuildContext): AppleMobileExtensionContribution? = null

    fun contributeWebServiceWorker(context: ExtensionBuildContext): WebServiceWorkerContribution? = null

    /**
     * Optional raw consumer-theme SCSS template (`theme.scss`) contributed by this extension.
     * GenericUI library modules MUST NOT compile this template themselves; the consumer
     * application build evaluates it against `genericui { theme { ... } }` variables.
     */
    fun contributeThemeScss(context: ExtensionBuildContext): String? = null

    /**
     * Validates extension annotations, symbol constraints, and configuration options before codegen/packaging.
     * Implementations should throw `org.gradle.api.GradleException` on invalid consumer declarations.
     */
    fun validate(
        context: ExtensionBuildContext,
        symbols: List<GenericUiDiscoveredSymbol> = context.discoveredSymbols
    ) {}
}

private fun KNodeTargetScope.toGenericUiScope(): GenericUiVariantScope = when (this) {
    KNodeTargetScope.COMMON -> GenericUiVariantScope.COMMON
    KNodeTargetScope.SYSTEM_COMMON -> GenericUiVariantScope.SYSTEM_COMMON
    KNodeTargetScope.JVM_COMMON -> GenericUiVariantScope.JVM_COMMON
    KNodeTargetScope.DESKTOP_COMMON -> GenericUiVariantScope.DESKTOP_COMMON
    KNodeTargetScope.NATIVE_DESKTOP_COMMON -> GenericUiVariantScope.NATIVE_DESKTOP_COMMON
    KNodeTargetScope.APPLE_COMMON -> GenericUiVariantScope.APPLE_COMMON
    KNodeTargetScope.IOS_COMMON -> GenericUiVariantScope.IOS_COMMON
    KNodeTargetScope.MOBILE_COMMON -> GenericUiVariantScope.MOBILE_COMMON
    KNodeTargetScope.WEB_COMMON -> GenericUiVariantScope.WEB
    KNodeTargetScope.JVM -> GenericUiVariantScope.SWING
    KNodeTargetScope.ANDROID -> GenericUiVariantScope.ANDROID
    KNodeTargetScope.WINDOWS -> GenericUiVariantScope.WINDOWS
    KNodeTargetScope.MACOS -> GenericUiVariantScope.MACOS
    KNodeTargetScope.LINUX -> GenericUiVariantScope.LINUX_COMMON
    KNodeTargetScope.IOS -> GenericUiVariantScope.IOS
    KNodeTargetScope.IPADOS -> GenericUiVariantScope.IPADOS
    KNodeTargetScope.WEB -> GenericUiVariantScope.WEB
    KNodeTargetScope.NODEJS -> GenericUiVariantScope.SYSTEM_COMMON
}

private fun KNodeExtensionBuildContext.toExtensionBuildContext(): ExtensionBuildContext =
    ExtensionBuildContext(
        projectRootDir = projectRootDir,
        projectName = projectName,
        appId = appId,
        appName = appName,
        appVersion = appVersion,
        baseName = baseName,
        generatedPackageName = generatedPackageName,
        enabledExtensionModulePaths = enabledExtensionModulePaths,
        customExtensionModulePaths = customExtensionModulePaths,
        extensionOptions = extensionOptions
    )
