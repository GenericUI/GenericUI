package com.nexustools.genericui.plugin.spi

import com.nexustools.genericui.plugin.GenericUiJsonParser
import com.nexustools.genericui.plugin.GenericUiJsonParser.bool
import com.nexustools.genericui.plugin.GenericUiJsonParser.obj
import com.nexustools.genericui.plugin.GenericUiJsonParser.objList
import com.nexustools.genericui.plugin.GenericUiJsonParser.str
import com.nexustools.genericui.plugin.GenericUiJsonParser.stringList
import com.nexustools.genericui.plugin.GenericUiJsonParser.stringListMap
import com.nexustools.genericui.plugin.GenericUiJsonParser.stringMap
import com.nexustools.genericui.plugin.GenericUiVariantScope

/**
 * Full declarative metadata model parsed from `META-INF/genericui/extensions/<id>.json`.
 */
data class GenericUiExtensionDescriptor(
    val id: String,
    val modulePath: String,
    val dslAlias: String? = null,
    val dslAliases: List<String> = emptyList(),
    val dslModulePath: String? = null,
    val alienModulePath: String? = null,
    val contributorClass: String? = null,
    val emitModuleDependency: Boolean = true,
    val requiredExtensionModulePaths: List<String> = emptyList(),
    val scopedRequiredExtensionModulePaths: Map<GenericUiVariantScope, List<String>> = emptyMap(),
    val targetScopes: List<GenericUiVariantScope> = emptyList(),
    val companionModules: Map<String, String> = emptyMap(),
    val companionTargetScopes: List<GenericUiVariantScope> = emptyList(),
    val providerInstallersByScope: Map<GenericUiVariantScope, List<String>> = emptyMap(),
    val requiredKNodeExtensions: List<String> = emptyList(),
    val requiredKNodeBuiltins: List<String> = emptyList(),
    val requiredSwingRuntimeClasses: List<String> = emptyList(),
    val includedBuildJvmDependencies: List<ExtensionIncludedBuildJvmDependency> = emptyList(),
    val nativeBundles: List<ExtensionNativeBundleSpec> = emptyList(),
    val mavenDependencies: List<ExtensionMavenDependencySpec> = emptyList(),
    val codegenContributions: List<ExtensionCodegenContribution> = emptyList(),
    val preLaunchStatementsByScope: Map<GenericUiVariantScope, List<String>> = emptyMap(),
    val mainLaunchHooks: List<ExtensionMainLaunchHook> = emptyList(),
    val appDelegateBridgeMethods: List<ExtensionAppDelegateBridgeMethod> = emptyList(),
    val macosInfoPlistEntries: Map<String, Any> = emptyMap(),
    val trayIconOptionKeys: List<String> = emptyList(),
    val macosTrayIconOptionKeys: List<String> = emptyList(),
    val macosLocalNetworkDescOptionKeys: List<String> = emptyList(),
    val macosBonjourServicesOptionKeys: List<String> = emptyList(),
    val secondaryExecutableNames: List<String> = emptyList(),
    val secondaryExecutableSuffixes: List<String> = emptyList(),
    val webViewCapability: ExtensionWebViewCapabilitySpec? = null,
    val optionPropertyRules: List<ExtensionOptionPropertyRule> = emptyList(),
    val annotationScanSpecs: List<ExtensionAnnotationScanSpec> = emptyList(),
    val binaryCodecScanSpecs: List<ExtensionAnnotationScanSpec> = emptyList(),
    val androidPermissions: List<String> = emptyList(),
    val androidQueryIntentActions: List<String> = emptyList(),
    val androidActivityConfigChanges: List<String> = emptyList(),
    val androidActivityAttributes: Map<String, String> = emptyMap(),
    val appleBackgroundModes: List<String> = emptyList(),
    val appleUserActivityTypes: List<String> = emptyList(),
    val enableWebServiceWorker: Boolean = false,
    val webSwPluginUrls: List<String> = emptyList(),
    val webSwBinaryBaseNames: List<String> = emptyList()
) {
    fun matchesTargetScope(targetScope: GenericUiVariantScope): Boolean {
        if (targetScopes.isEmpty()) return true
        return targetScopes.any { declared ->
            declared.matchesBackend(targetScope) ||
                (targetScope != GenericUiVariantScope.COMMON &&
                    targetScope.matchesBackend(declared) &&
                    targetScope.specificityRank >= declared.specificityRank)
        }
    }

    companion object {
        fun parse(jsonText: String, sourceLabel: String = "extension descriptor JSON"): GenericUiExtensionDescriptor? {
            val trimmed = jsonText.trim()
            if (trimmed.isEmpty()) return null
            val root = GenericUiJsonParser.parseRootObject(trimmed, sourceLabel)
            val modulePath = (root.str("modulePath") ?: root.str("extensionModulePath"))
                ?.trim()
                ?.takeIf { it.isNotEmpty() }
                ?: return null
            val canonicalId = root.str("id")?.trim()?.takeIf { it.isNotEmpty() }
                ?: modulePath.trimStart(':').replace(':', '.')

            val dslAlias = root.str("dslAlias")?.trim()?.takeIf { it.isNotEmpty() }
            val dslAliases = buildList {
                dslAlias?.let { add(it) }
                addAll(root.stringList("dslAliases").map { it.trim() }.filter { it.isNotEmpty() })
            }.distinct()
            val dslModulePath = root.str("dslModulePath")?.trim()?.takeIf { it.isNotEmpty() }
            val alienModulePath = root.str("alienModulePath")?.trim()?.takeIf { it.isNotEmpty() }
            val contributorClass = root.str("contributorClass")?.trim()?.takeIf { it.isNotEmpty() }
            val emitModuleDependency = root.bool("emitModuleDependency") ?: true

            val requiredExtensions = root.stringList("requiredExtensionModulePaths")
                .map { it.trim() }.filter { it.isNotEmpty() }.distinct()
            val scopedRequired = parseScopeListMap(root.stringListMap("scopedRequiredExtensionModulePaths"))
            val targetScopes = parseScopeList(root.stringList("targetScopes"))
            val companionModules = root.stringMap("companionModules")
            val companionTargetScopes = parseScopeList(root.stringList("companionTargetScopes"))

            val installersMap = parseScopeListMap(root.stringListMap("providerInstallersByScope")).toMutableMap()
            val flatInstallers = root.stringList("providerInstallers").map { it.trim() }.filter { it.isNotEmpty() }
            if (flatInstallers.isNotEmpty() && GenericUiVariantScope.COMMON !in installersMap) {
                installersMap[GenericUiVariantScope.COMMON] = flatInstallers
            }

            val requiredKNodeExtensions = root.stringList("requiredKNodeExtensions")
                .map { it.trim() }.filter { it.isNotEmpty() }.distinct()
            val requiredKNodeBuiltins = (
                root.stringList("requiredKNodeBuiltins") +
                    root.stringList("requiredBuiltinModules")
                ).map { it.trim() }.filter { it.isNotEmpty() }.distinct()
            val requiredSwingRuntimeClasses = root.stringList("requiredSwingRuntimeClasses")
                .map { it.trim() }.filter { it.isNotEmpty() }.distinct()

            val includedJvmDeps = root.objList("includedBuildJvmDependencies").mapNotNull { m ->
                val buildName = m.str("buildName")?.trim()?.takeIf { it.isNotEmpty() } ?: return@mapNotNull null
                val mavenGroup = m.str("mavenGroup")?.trim()?.takeIf { it.isNotEmpty() } ?: return@mapNotNull null
                ExtensionIncludedBuildJvmDependency(
                    buildName = buildName,
                    mavenGroup = mavenGroup,
                    modulePaths = m.stringList("modulePaths").map { it.trim() }.filter { it.isNotEmpty() },
                    relativeBuildSubdir = m.str("relativeBuildSubdir")?.trim()?.takeIf { it.isNotEmpty() },
                    requiredClasses = m.stringList("requiredClasses").map { it.trim() }.filter { it.isNotEmpty() }
                )
            }

            val nativeBundles = root.objList("nativeBundles").mapNotNull { m ->
                val id = m.str("id")?.trim()?.takeIf { it.isNotEmpty() } ?: return@mapNotNull null
                val taskName = m.str("taskName")?.trim()?.takeIf { it.isNotEmpty() } ?: return@mapNotNull null
                val kind = m.str("kind")?.trim()?.takeIf { it.isNotEmpty() } ?: id
                val outDir = m.str("outputRelativeDir")?.trim()?.takeIf { it.isNotEmpty() }
                    ?: "generated/genericui/$id"
                ExtensionNativeBundleSpec(
                    id = id,
                    taskName = taskName,
                    kind = kind,
                    outputRelativeDir = outDir,
                    stageSubdir = m.str("stageSubdir")?.trim()?.takeIf { it.isNotEmpty() } ?: id,
                    description = m.str("description")?.trim().orEmpty(),
                    targetScopes = parseScopeList(m.stringList("targetScopes")),
                    windowsLibraries = m.stringList("windowsLibraries"),
                    appleLibraries = m.stringList("appleLibraries"),
                    linuxLibraries = m.stringList("linuxLibraries"),
                    macosIcdRelativePath = m.str("macosIcdRelativePath")?.trim()?.takeIf { it.isNotEmpty() },
                    copyIntoMacosResourcesSubpath = m.str("copyIntoMacosResourcesSubpath")?.trim()?.takeIf { it.isNotEmpty() }
                )
            }

            val mavenDeps = root.objList("mavenDependencies").mapNotNull { m ->
                val scopeRaw = m.str("scope")?.trim() ?: "common"
                val scope = GenericUiVariantScope.fromNameOrNull(scopeRaw) ?: return@mapNotNull null
                val group = m.str("group")?.trim()?.takeIf { it.isNotEmpty() } ?: return@mapNotNull null
                val artifact = m.str("artifact")?.trim()?.takeIf { it.isNotEmpty() } ?: return@mapNotNull null
                val version = m.str("version")?.trim()?.takeIf { it.isNotEmpty() } ?: return@mapNotNull null
                ExtensionMavenDependencySpec(
                    scope = scope,
                    group = group,
                    artifact = artifact,
                    version = version,
                    configurationName = m.str("configurationName")?.trim()?.takeIf { it.isNotEmpty() },
                    classifier = m.str("classifier")?.trim()?.takeIf { it.isNotEmpty() }
                )
            }

            val codegenList = root.objList("codegenContributions").mapNotNull { m ->
                val id = m.str("id")?.trim()?.takeIf { it.isNotEmpty() } ?: return@mapNotNull null
                val taskName = m.str("taskName")?.trim()?.takeIf { it.isNotEmpty() } ?: return@mapNotNull null
                val kind = m.str("kind")?.trim()?.takeIf { it.isNotEmpty() } ?: id
                val outDir = m.str("outputRelativeDir")?.trim()?.takeIf { it.isNotEmpty() }
                    ?: "generated/genericui/$id/commonMain/kotlin"
                val srcSets = m.stringList("targetSourceSets").map { it.trim() }.filter { it.isNotEmpty() }
                    .ifEmpty { listOf("commonMain") }
                ExtensionCodegenContribution(
                    id = id,
                    taskName = taskName,
                    kind = kind,
                    outputRelativeDir = outDir,
                    description = m.str("description")?.trim().orEmpty(),
                    targetSourceSets = srcSets,
                    registrarPackageOptionKey = m.str("registrarPackageOptionKey")?.trim()?.takeIf { it.isNotEmpty() },
                    annotationNames = m.stringList("annotationNames")
                )
            }

            val preLaunchByScope = parseScopeListMap(root.stringListMap("preLaunchStatementsByScope"))
            val mainLaunchHooks = root.objList("mainLaunchHooks").mapNotNull { m ->
                val scopeRaw = m.str("scope")?.trim() ?: return@mapNotNull null
                val scope = GenericUiVariantScope.fromNameOrNull(scopeRaw) ?: return@mapNotNull null
                ExtensionMainLaunchHook(
                    scope = scope,
                    preLaunchStatements = m.stringList("preLaunchStatements"),
                    requiresDescriptorInPreLaunch = m.bool("requiresDescriptorInPreLaunch") ?: false,
                    workerBranchCondition = m.str("workerBranchCondition")?.trim()?.takeIf { it.isNotEmpty() },
                    includeDescriptorAndFragmentSetupInWorkerBranch =
                        m.bool("includeDescriptorAndFragmentSetupInWorkerBranch") ?: false,
                    workerBranchStatements = m.stringList("workerBranchStatements")
                )
            }

            val appDelegateMethods = root.objList("appDelegateBridgeMethods").mapNotNull { m ->
                val ktName = m.str("kotlinBridgeMethodName")?.trim()?.takeIf { it.isNotEmpty() } ?: return@mapNotNull null
                val ktParams = m.str("kotlinParameters") ?: ""
                val ktBody = m.str("kotlinBodyExpression")?.trim()?.takeIf { it.isNotEmpty() } ?: return@mapNotNull null
                val swiftSig = m.str("swiftDelegateSignature")?.trim()?.takeIf { it.isNotEmpty() } ?: return@mapNotNull null
                val swiftBody = m.str("swiftDelegateBody")?.trim()?.takeIf { it.isNotEmpty() } ?: return@mapNotNull null
                ExtensionAppDelegateBridgeMethod(
                    kotlinBridgeMethodName = ktName,
                    kotlinParameters = ktParams,
                    kotlinBodyExpression = ktBody,
                    swiftDelegateSignature = swiftSig,
                    swiftDelegateBody = swiftBody
                )
            }

            val macosPlistEntries = linkedMapOf<String, Any>()
            root.obj("macosInfoPlistEntries")?.forEach { (k, v) ->
                if (v != null) macosPlistEntries[k] = v
            }

            val webViewCap = root.obj("webViewCapability")?.let { m ->
                val optionKey = m.str("optionKey")?.trim()?.takeIf { it.isNotEmpty() } ?: return@let null
                val specProperty = m.str("specProperty")?.trim()?.takeIf { it.isNotEmpty() } ?: return@let null
                val companionPath = m.str("companionModulePath")?.trim()?.takeIf { it.isNotEmpty() } ?: return@let null
                ExtensionWebViewCapabilitySpec(
                    optionKey = optionKey,
                    specProperty = specProperty,
                    defaultEnabled = m.bool("defaultEnabled") ?: false,
                    companionModulePath = companionPath,
                    pluginRegistrarFqn = m.str("pluginRegistrarFqn")?.trim()?.takeIf { it.isNotEmpty() },
                    triggerModulePath = m.str("triggerModulePath")?.trim()?.takeIf { it.isNotEmpty() } ?: modulePath,
                    enableTriggerOnWebViewOptIn = m.bool("enableTriggerOnWebViewOptIn") ?: true,
                    alsoRequiresExtensionPaths = m.stringList("alsoRequiresExtensionPaths")
                        .map { it.trim() }.filter { it.isNotEmpty() }
                )
            }

            val optRules = root.objList("optionPropertyRules").mapNotNull { m ->
                val propName = m.str("propertyName")?.trim()?.takeIf { it.isNotEmpty() } ?: return@mapNotNull null
                val optKey = m.str("optionKey")?.trim()?.takeIf { it.isNotEmpty() } ?: return@mapNotNull null
                ExtensionOptionPropertyRule(
                    propertyName = propName,
                    optionKey = optKey,
                    valueType = m.str("valueType")?.trim()?.ifEmpty { "boolean" } ?: "boolean",
                    defaultValue = m.str("defaultValue") ?: (m["defaultValue"]?.toString() ?: "false"),
                    requiredActiveModulePath = m.str("requiredActiveModulePath")?.trim()?.takeIf { it.isNotEmpty() }
                )
            }

            val scanSimple = root.stringList("simpleAnnotationNames").map { it.trim() }.filter { it.isNotEmpty() }.toSet()
            val scanQualified = root.stringList("qualifiedAnnotationNames").map { it.trim() }.filter { it.isNotEmpty() }.toSet()
            val scanSpecs = if (scanSimple.isNotEmpty() || scanQualified.isNotEmpty()) {
                listOf(
                    ExtensionAnnotationScanSpec(
                        extensionModulePath = modulePath,
                        simpleAnnotationNames = scanSimple,
                        qualifiedAnnotationNames = scanQualified
                    )
                )
            } else {
                emptyList()
            }

            val binSimple = root.stringList("binaryCodecSimpleAnnotationNames").map { it.trim() }.filter { it.isNotEmpty() }.toSet()
            val binQualified = root.stringList("binaryCodecQualifiedAnnotationNames").map { it.trim() }.filter { it.isNotEmpty() }.toSet()
            val binaryScanSpecs = if (binSimple.isNotEmpty() || binQualified.isNotEmpty()) {
                listOf(
                    ExtensionAnnotationScanSpec(
                        extensionModulePath = modulePath,
                        simpleAnnotationNames = binSimple,
                        qualifiedAnnotationNames = binQualified
                    )
                )
            } else {
                emptyList()
            }

            val enableSw = root.bool("webServiceWorkerEnabled")
                ?: root.bool("enableWebServiceWorker")
                ?: false

            return GenericUiExtensionDescriptor(
                id = canonicalId,
                modulePath = modulePath,
                dslAlias = dslAlias,
                dslAliases = dslAliases,
                dslModulePath = dslModulePath,
                alienModulePath = alienModulePath,
                contributorClass = contributorClass,
                emitModuleDependency = emitModuleDependency,
                requiredExtensionModulePaths = requiredExtensions,
                scopedRequiredExtensionModulePaths = scopedRequired,
                targetScopes = targetScopes,
                companionModules = companionModules,
                companionTargetScopes = companionTargetScopes,
                providerInstallersByScope = installersMap,
                requiredKNodeExtensions = requiredKNodeExtensions,
                requiredKNodeBuiltins = requiredKNodeBuiltins,
                requiredSwingRuntimeClasses = requiredSwingRuntimeClasses,
                includedBuildJvmDependencies = includedJvmDeps,
                nativeBundles = nativeBundles,
                mavenDependencies = mavenDeps,
                codegenContributions = codegenList,
                preLaunchStatementsByScope = preLaunchByScope,
                mainLaunchHooks = mainLaunchHooks,
                appDelegateBridgeMethods = appDelegateMethods,
                macosInfoPlistEntries = macosPlistEntries,
                trayIconOptionKeys = root.stringList("trayIconOptionKeys"),
                macosTrayIconOptionKeys = root.stringList("macosTrayIconOptionKeys"),
                macosLocalNetworkDescOptionKeys = root.stringList("macosLocalNetworkDescOptionKeys"),
                macosBonjourServicesOptionKeys = root.stringList("macosBonjourServicesOptionKeys"),
                secondaryExecutableNames = root.stringList("secondaryExecutableNames"),
                secondaryExecutableSuffixes = root.stringList("secondaryExecutableSuffixes"),
                webViewCapability = webViewCap,
                optionPropertyRules = optRules,
                annotationScanSpecs = scanSpecs,
                binaryCodecScanSpecs = binaryScanSpecs,
                androidPermissions = root.stringList("androidPermissions"),
                androidQueryIntentActions = root.stringList("androidQueryIntentActions"),
                androidActivityConfigChanges = root.stringList("androidActivityConfigChanges"),
                androidActivityAttributes = root.stringMap("androidActivityAttributes"),
                appleBackgroundModes = root.stringList("appleBackgroundModes"),
                appleUserActivityTypes = root.stringList("appleUserActivityTypes"),
                enableWebServiceWorker = enableSw,
                webSwPluginUrls = root.stringList("webServiceWorkerPlugins"),
                webSwBinaryBaseNames = root.stringList("webServiceWorkerBinaries")
            )
        }

        private fun parseScopeList(rawList: List<String>): List<GenericUiVariantScope> =
            rawList.mapNotNull { GenericUiVariantScope.fromNameOrNull(it) }.distinct()

        private fun parseScopeListMap(rawMap: Map<String, List<String>>): Map<GenericUiVariantScope, List<String>> {
            val result = linkedMapOf<GenericUiVariantScope, List<String>>()
            for ((k, v) in rawMap) {
                val scope = GenericUiVariantScope.fromNameOrNull(k) ?: continue
                result[scope] = v.map { it.trim() }.filter { it.isNotEmpty() }
            }
            return result
        }
    }
}
