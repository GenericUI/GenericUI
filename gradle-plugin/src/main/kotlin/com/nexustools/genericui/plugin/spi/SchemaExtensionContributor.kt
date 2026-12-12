package com.nexustools.genericui.plugin.spi

import com.nexustools.genericui.plugin.GenericUiDiscoveredFragment
import com.nexustools.genericui.plugin.GenericUiVariantScope
import com.nexustools.knode.gradle.spi.KNodeDiscoveredSymbol
import com.nexustools.knode.gradle.spi.KNodeExtensionBuildContext
import com.nexustools.knode.gradle.spi.KNodeSchemaCodegenEngine
import com.nexustools.knode.gradle.spi.KNodeSchemaColorTypeAdapter
import com.nexustools.knode.gradle.spi.KNodeSchemaExtensionContributor
import java.io.File

/**
 * Built-in SPI contributor for `:extensions:data:schema` delegating `@SchemaData` annotation
 * scanning and compile-time `<ClassName>SchemaDescriptor.kt` + `GeneratedSchemaRegistrar.kt`
 * code generation to [KNodeSchemaCodegenEngine] with GenericUI's [RgbaColor] adapter, and
 * registering `SchemaExtension.install()` + `GeneratedSchemaRegistrar.ensureRegistered()`.
 */
object SchemaExtensionContributor : GenericUiExtensionContributor {

    const val SCHEMA_MODULE_PATH: String = ":extensions:data:schema"
    const val SCHEMA_DSL_MODULE_PATH: String = ":extensions:data:schema:dsl"
    const val OPTION_REGISTRAR_PACKAGE: String = KNodeSchemaExtensionContributor.OPTION_REGISTRAR_PACKAGE
    const val DEFAULT_REGISTRAR_PACKAGE: String = "com.nexustools.genericui.generated"

    private val RGBA_COLOR_ADAPTER: KNodeSchemaColorTypeAdapter = KNodeSchemaColorTypeAdapter(
        simpleName = "RgbaColor",
        qualifiedName = "com.nexustools.genericui.style.color.RgbaColor",
        defaultExpr = "RgbaColor.BLACK",
        nullableExprTemplate = { rawExpr, defaultRef ->
            "$rawExpr.let { (f, v) -> if (!f) $defaultRef else when (v) { null -> null; is RgbaColor -> v; else -> RgbaColor.fromCss(v.toString()) ?: $defaultRef } }"
        },
        nonNullExprTemplate = { rawExpr, defaultRef ->
            "$rawExpr.let { (f, v) -> if (!f) $defaultRef else when (v) { is RgbaColor -> v; is String -> RgbaColor.fromCss(v.trim()) ?: $defaultRef; else -> $defaultRef } }"
        },
        defaultHexTemplate = { defaultRef, isNullable ->
            if (isNullable) {
                "($defaultRef?.toHex(includeAlpha = true) ?: \"#000000\")"
            } else {
                "$defaultRef.toHex(includeAlpha = true)"
            }
        },
        fieldSpecExtraArgs = "returnExternalColorValue = true"
    )

    override val extensionModulePath: String = SCHEMA_MODULE_PATH

    override val dslAlias: String = "schema"

    override val dslModulePath: String = SCHEMA_DSL_MODULE_PATH

    override val requiredKNodeExtensions: List<String> = listOf("schema")

    override fun contributeCodegen(context: ExtensionBuildContext): List<ExtensionCodegenContribution> =
        listOf(
            ExtensionCodegenContribution(
                id = "schema",
                taskName = "generateGenericUiSchemas",
                kind = com.nexustools.genericui.plugin.GenericUiCodegenTask.KIND_SCHEMA,
                outputRelativeDir = "generated/genericui/schema/commonMain/kotlin",
                description = "Scans @SchemaData data classes and generates KMP SchemaDescriptor implementations and GeneratedSchemaRegistrar.",
                targetSourceSets = listOf("commonMain", "desktopCommon"),
                registrarPackageOptionKey = OPTION_REGISTRAR_PACKAGE,
                annotationNames = listOf("SchemaData")
            )
        )

    override val annotationScanSpecs: List<ExtensionAnnotationScanSpec> = listOf(
        ExtensionAnnotationScanSpec(
            extensionModulePath = SCHEMA_MODULE_PATH,
            simpleAnnotationNames = setOf("SchemaData"),
            qualifiedAnnotationNames = setOf("com.nexustools.knode.schema.SchemaData"),
            targetKinds = setOf(ExtensionAnnotationScanSpec.SymbolTargetKind.CLASS)
        )
    )

    fun resolveRegistrarPackage(context: ExtensionBuildContext): String {
        val explicit = context.extensionOptions[OPTION_REGISTRAR_PACKAGE]?.trim()?.takeIf { it.isNotEmpty() }
        if (explicit != null) return explicit

        val genPkg = context.generatedPackageName.trim()
        if (genPkg.isNotEmpty()) {
            return if (genPkg.endsWith(".generated")) genPkg else "$genPkg.generated"
        }

        val mainFragmentPkg = context.discoveredFragments.firstOrNull {
            it.isMainFragment && !it.isApplicationClass && it.packageName.isNotBlank()
        }?.packageName?.trim()
        if (!mainFragmentPkg.isNullOrEmpty()) {
            return if (mainFragmentPkg.endsWith(".generated")) mainFragmentPkg else "$mainFragmentPkg.generated"
        }

        val knodeContext = KNodeExtensionBuildContext(
            projectRootDir = context.projectRootDir,
            projectName = context.projectName,
            appId = context.appId,
            appName = context.appName,
            appVersion = context.appVersion,
            baseName = context.baseName,
            generatedPackageName = context.generatedPackageName,
            enabledExtensionModulePaths = context.enabledExtensionModulePaths,
            customExtensionModulePaths = context.customExtensionModulePaths,
            discoveredSymbols = context.discoveredSymbols.map { sym ->
                KNodeDiscoveredSymbol(
                    packageName = sym.packageName,
                    simpleName = sym.symbolName,
                    qualifiedName = sym.qualifiedName,
                    annotationNames = setOf(sym.annotationName, sym.qualifiedAnnotationName)
                        .filterTo(LinkedHashSet()) { it.isNotBlank() },
                    sourceFile = sym.sourceFilePath.takeIf { it.isNotBlank() }?.let(::File)
                )
            },
            extensionOptions = context.extensionOptions
        )
        return KNodeSchemaCodegenEngine.resolveRegistrarPackage(
            context = knodeContext,
            optionKey = OPTION_REGISTRAR_PACKAGE,
            defaultPackage = DEFAULT_REGISTRAR_PACKAGE
        )
    }

    fun resolveRegistrarPackageFromSettings(
        explicitRegistrarPackage: String?,
        basePackageName: String?
    ): String = KNodeSchemaCodegenEngine.resolveRegistrarPackageFromSettings(
        explicitRegistrarPackage = explicitRegistrarPackage,
        basePackageName = basePackageName,
        defaultPackage = DEFAULT_REGISTRAR_PACKAGE
    )

    override fun providerInstallerCalls(
        backendScope: GenericUiVariantScope,
        context: ExtensionBuildContext
    ): List<String> {
        if (SCHEMA_MODULE_PATH !in context.enabledExtensionModulePaths) {
            return emptyList()
        }
        val registrarPkg = resolveRegistrarPackage(context)
        return listOf(
            "com.nexustools.genericui.ext.schema.SchemaExtension.install()",
            "$registrarPkg.GeneratedSchemaRegistrar.ensureRegistered()"
        )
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
        if (SCHEMA_MODULE_PATH !in context.enabledExtensionModulePaths) return null
        return AndroidExtensionContribution(
            providerInstallerCalls = providerInstallerCalls(GenericUiVariantScope.ANDROID, context)
        )
    }

    internal fun generateSchemaSources(
        sourceDirectories: List<File>,
        outputDirectory: File,
        registrarPackageName: String
    ): List<File> = KNodeSchemaCodegenEngine.generateSchemaSources(
        sourceDirectories = sourceDirectories,
        outputDirectory = outputDirectory,
        registrarPackageName = registrarPackageName.trim().ifEmpty { DEFAULT_REGISTRAR_PACKAGE },
        colorTypeAdapter = RGBA_COLOR_ADAPTER,
        extraSchemaPackagePrefixes = setOf("com.nexustools.genericui.ext.schema")
    )
}
