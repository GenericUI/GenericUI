package com.nexustools.genericui.plugin.spi

import com.nexustools.genericui.plugin.GenericUiDiscoveredFragment
import com.nexustools.genericui.plugin.GenericUiVariantScope
import com.nexustools.knode.gradle.spi.KNodeExtensionBuildContext

/**
 * Pure data-driven [GenericUiExtensionContributor] backed by a parsed [GenericUiExtensionDescriptor].
 */
class JsonGenericUiExtensionContributor(
    val descriptor: GenericUiExtensionDescriptor
) : GenericUiExtensionContributor {

    override val extensionModulePath: String = descriptor.modulePath
    override val id: String = descriptor.id
    override val dslAlias: String? = descriptor.dslAlias
    override val dslModulePath: String? = descriptor.dslModulePath
    override val alienModulePath: String? = descriptor.alienModulePath
    override val requiredExtensionModulePaths: List<String> = descriptor.requiredExtensionModulePaths
    override val targetScopes: List<GenericUiVariantScope> = descriptor.targetScopes
    override val companionModules: Map<String, String> = descriptor.companionModules
    override val providerInstallersByScope: Map<GenericUiVariantScope, List<String>> = descriptor.providerInstallersByScope
    override val requiredKNodeExtensions: List<String> = descriptor.requiredKNodeExtensions
    override val requiredKNodeBuiltins: List<String> = descriptor.requiredKNodeBuiltins
    override val requiredSwingRuntimeClasses: List<String> = descriptor.requiredSwingRuntimeClasses
    override val includedBuildJvmDependencies: List<ExtensionIncludedBuildJvmDependency> = descriptor.includedBuildJvmDependencies
    override val trayIconOptionKeys: List<String> = descriptor.trayIconOptionKeys
    override val macosTrayIconOptionKeys: List<String> = descriptor.macosTrayIconOptionKeys
    override val macosLocalNetworkDescOptionKeys: List<String> = descriptor.macosLocalNetworkDescOptionKeys
    override val macosBonjourServicesOptionKeys: List<String> = descriptor.macosBonjourServicesOptionKeys
    override val secondaryExecutableNames: List<String> = descriptor.secondaryExecutableNames
    override val secondaryExecutableSuffixes: List<String> = descriptor.secondaryExecutableSuffixes
    override val annotationScanSpecs: List<ExtensionAnnotationScanSpec> = descriptor.annotationScanSpecs
    override val binaryCodecScanSpecs: List<ExtensionAnnotationScanSpec> = descriptor.binaryCodecScanSpecs

    override fun requiredBuiltinModules(context: KNodeExtensionBuildContext): List<String> =
        if (isEnabled(context)) descriptor.requiredKNodeBuiltins else emptyList()

    override fun providerInstallerCalls(
        backendScope: GenericUiVariantScope,
        context: ExtensionBuildContext
    ): List<String> {
        if (!descriptor.matchesTargetScope(backendScope)) return emptyList()
        val scopeCalls = resolveScopedInstallers(backendScope)
        val active = context.enabledExtensionModulePaths + context.customExtensionModulePaths
        val propertyCalls = buildList {
            for (rule in descriptor.optionPropertyRules) {
                if (rule.requiredActiveModulePath != null && rule.requiredActiveModulePath !in active) {
                    continue
                }
                val raw = context.extensionOptions[rule.optionKey]?.trim()
                val literal = when (rule.valueType.lowercase()) {
                    "boolean", "bool" -> {
                        val b = raw?.toBooleanStrictOrNull() ?: rule.defaultValue.toBooleanStrictOrNull() ?: false
                        b.toString()
                    }
                    "long" -> "${raw?.toLongOrNull() ?: rule.defaultValue.toLongOrNull() ?: 0L}L"
                    "int" -> (raw?.toIntOrNull() ?: rule.defaultValue.toIntOrNull() ?: 0).toString()
                    else -> quoteKotlin(raw?.takeIf { it.isNotEmpty() } ?: rule.defaultValue)
                }
                add(
                    "com.nexustools.genericui.core.GenericUiExtensionRegistry.setExtensionProperty(" +
                        "${quoteKotlin(rule.propertyName)}, $literal)"
                )
            }
        }
        return (scopeCalls + propertyCalls).distinct()
    }

    override fun contributeAndroid(
        context: ExtensionBuildContext,
        fragment: GenericUiDiscoveredFragment?
    ): AndroidExtensionContribution? {
        if (descriptor.androidPermissions.isEmpty() &&
            descriptor.androidQueryIntentActions.isEmpty() &&
            descriptor.androidActivityConfigChanges.isEmpty() &&
            descriptor.androidActivityAttributes.isEmpty()
        ) {
            return null
        }
        return AndroidExtensionContribution(
            manifestContribution = AndroidManifestContribution(
                permissions = if (fragment == null) descriptor.androidPermissions else emptyList(),
                queryIntentActions = if (fragment == null) descriptor.androidQueryIntentActions else emptyList(),
                activityConfigChanges = descriptor.androidActivityConfigChanges,
                activityAttributes = descriptor.androidActivityAttributes
            )
        )
    }

    override fun contributeDesktop(context: ExtensionBuildContext): DesktopExtensionContribution? {
        if (descriptor.macosInfoPlistEntries.isEmpty()) return null
        return DesktopExtensionContribution(macosInfoPlistEntries = descriptor.macosInfoPlistEntries)
    }

    override fun contributeAppleMobile(context: ExtensionBuildContext): AppleMobileExtensionContribution? {
        if (descriptor.appleBackgroundModes.isEmpty() && descriptor.appleUserActivityTypes.isEmpty()) {
            return null
        }
        return AppleMobileExtensionContribution(
            backgroundModes = descriptor.appleBackgroundModes,
            userActivityTypes = descriptor.appleUserActivityTypes
        )
    }

    override fun contributeWebServiceWorker(context: ExtensionBuildContext): WebServiceWorkerContribution? {
        if (!descriptor.enableWebServiceWorker &&
            descriptor.webSwPluginUrls.isEmpty() &&
            descriptor.webSwBinaryBaseNames.isEmpty()
        ) {
            return null
        }
        return WebServiceWorkerContribution(
            enableServiceWorker = descriptor.enableWebServiceWorker,
            pluginScripts = descriptor.webSwPluginUrls.map { WebSwPluginScript(relativeUrlPath = it) },
            workerBinaries = descriptor.webSwBinaryBaseNames.map { WebWorkerBinarySpec(binaryBaseName = it) }
        )
    }

    override fun contributeNativeBundles(context: ExtensionBuildContext): List<ExtensionNativeBundleSpec> =
        descriptor.nativeBundles

    override fun contributeMavenDependencies(context: ExtensionBuildContext): List<ExtensionMavenDependencySpec> =
        descriptor.mavenDependencies

    override fun contributeCodegen(context: ExtensionBuildContext): List<ExtensionCodegenContribution> =
        descriptor.codegenContributions

    override fun contributeMainLaunchHooks(
        backendScope: GenericUiVariantScope,
        context: ExtensionBuildContext
    ): List<ExtensionMainLaunchHook> {
        val fromHooks = descriptor.mainLaunchHooks.filter { it.scope.matchesBackend(backendScope) }
        val preStmts = GenericUiExtensionContributor.resolveMostSpecificList(
            descriptor.preLaunchStatementsByScope,
            backendScope
        )
        if (preStmts.isEmpty()) return fromHooks
        return fromHooks + ExtensionMainLaunchHook(scope = backendScope, preLaunchStatements = preStmts)
    }

    override fun contributeAppDelegateBridgeMethods(
        context: ExtensionBuildContext
    ): List<ExtensionAppDelegateBridgeMethod> = descriptor.appDelegateBridgeMethods

    override fun equals(other: Any?): Boolean =
        other is JsonGenericUiExtensionContributor && other.descriptor == descriptor

    override fun hashCode(): Int = descriptor.hashCode()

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
