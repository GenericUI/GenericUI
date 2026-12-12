package com.nexustools.genericui.plugin

import com.nexustools.genericui.plugin.spi.BinaryCodecCodegen
import com.nexustools.genericui.plugin.spi.ExtensionBuildContext
import com.nexustools.genericui.plugin.spi.GenericUiExtensionContributorRegistry
import com.nexustools.genericui.plugin.spi.SchemaExtensionContributor
import com.nexustools.genericui.plugin.spi.ServiceWorkerExtensionContributor
import com.nexustools.genericui.plugin.spi.ServiceWorkerMessageCodegen
import org.gradle.api.DefaultTask
import org.gradle.api.GradleException
import org.gradle.api.file.ConfigurableFileCollection
import org.gradle.api.file.DirectoryProperty
import org.gradle.api.provider.ListProperty
import org.gradle.api.provider.MapProperty
import org.gradle.api.provider.Property
import org.gradle.api.tasks.Input
import org.gradle.api.tasks.InputFiles
import org.gradle.api.tasks.Optional
import org.gradle.api.tasks.OutputDirectory
import org.gradle.api.tasks.PathSensitive
import org.gradle.api.tasks.PathSensitivity
import org.gradle.api.tasks.TaskAction
import java.io.File

/**
 * Unified contributor-driven codegen task consolidating extension source generators
 * (schema descriptors, message codecs, binary codecs) configured via
 * [com.nexustools.genericui.plugin.spi.ExtensionCodegenContribution].
 */
abstract class GenericUiCodegenTask : DefaultTask() {

    @get:Input
    abstract val codegenKind: Property<String>

    @get:Input
    abstract val codegenEnabled: Property<Boolean>

    @get:Input
    @get:Optional
    abstract val projectRootPath: Property<String>

    @get:Input
    @get:Optional
    abstract val projectNameValue: Property<String>

    @get:Input
    abstract val sourceDirectories: ListProperty<String>

    @get:InputFiles
    @get:PathSensitive(PathSensitivity.RELATIVE)
    @get:Optional
    abstract val sourceFiles: ConfigurableFileCollection

    @get:Input
    abstract val basePackageName: Property<String>

    @get:Input
    @get:Optional
    abstract val configuredRegistrarPackage: Property<String>

    @get:Input
    @get:Optional
    abstract val appId: Property<String>

    @get:Input
    @get:Optional
    abstract val appName: Property<String>

    @get:Input
    @get:Optional
    abstract val appVersion: Property<String>

    @get:Input
    @get:Optional
    abstract val baseName: Property<String>

    @get:Input
    @get:Optional
    abstract val enabledExtensionModulePaths: ListProperty<String>

    @get:Input
    @get:Optional
    abstract val extensionOptions: MapProperty<String, String>

    @get:Input
    @get:Optional
    abstract val extraAnnotationSimpleNames: ListProperty<String>

    @get:Input
    @get:Optional
    abstract val extraAnnotationQualifiedNames: ListProperty<String>

    @get:OutputDirectory
    abstract val outputDirectory: DirectoryProperty

    init {
        codegenEnabled.convention(true)
        enabledExtensionModulePaths.convention(emptyList())
        extensionOptions.convention(emptyMap())
        extraAnnotationSimpleNames.convention(emptyList())
        extraAnnotationQualifiedNames.convention(emptyList())
    }

    @TaskAction
    fun generateSources() {
        val outDir = outputDirectory.get().asFile
        if (!codegenEnabled.getOrElse(false)) {
            if (outDir.exists()) {
                outDir.deleteRecursively()
            }
            outDir.mkdirs()
            return
        }

        val rootDir = File(projectRootPath.orNull?.takeIf { it.isNotBlank() } ?: ".")
        val configuredDirs = sourceDirectories.orNull.orEmpty()
            .map { File(it) }
            .filter { it.exists() && it.isDirectory }
        val dirs = if (configuredDirs.isNotEmpty()) {
            configuredDirs
        } else {
            listOf(
                File(rootDir, "src/commonMain/kotlin"),
                File(rootDir, "src/common/kotlin"),
                File(rootDir, "src/main/kotlin")
            ).filter { it.exists() && it.isDirectory }
        }

        when (val kind = codegenKind.getOrElse("").trim()) {
            KIND_SCHEMA -> {
                val registrarPkg = SchemaExtensionContributor.resolveRegistrarPackageFromSettings(
                    explicitRegistrarPackage = configuredRegistrarPackage.orNull,
                    basePackageName = basePackageName.orNull
                )
                SchemaExtensionContributor.generateSchemaSources(
                    sourceDirectories = dirs,
                    outputDirectory = outDir,
                    registrarPackageName = registrarPkg
                )
            }
            KIND_SERVICE_WORKER_CODECS -> {
                val enabledExts = enabledExtensionModulePaths.getOrElse(emptyList())
                    .map { it.trim() }
                    .filter { it.isNotEmpty() }
                    .toSet()
                val scanSpecs = GenericUiExtensionContributorRegistry.allAnnotationScanSpecs(enabledExts, rootDir)
                val discoveredSymbols = GenericUiFragmentScanner.scanProjectSymbols(rootDir, scanSpecs, dirs)
                val discoveredFragments = (GenericUiFragmentScanner.scanProject(rootDir) +
                    GenericUiFragmentScanner.scanSourceDirectories(dirs))
                    .distinctBy { "${it.qualifiedName}:${it.isMainFragment}:${it.isApplicationClass}" }
                val registrarPkg = ServiceWorkerExtensionContributor.resolveRegistrarPackageFromSettings(
                    explicitRegistrarPackage = configuredRegistrarPackage.orNull,
                    basePackageName = basePackageName.orNull
                )
                val validationContext = ExtensionBuildContext(
                    projectRootDir = rootDir,
                    projectName = projectNameValue.orNull ?: rootDir.name,
                    appId = appId.orNull ?: "com.nexustools.genericui.app",
                    appName = appName.orNull ?: "GenericUI",
                    appVersion = appVersion.orNull ?: "1.0.0",
                    baseName = baseName.orNull ?: rootDir.name,
                    generatedPackageName = registrarPkg,
                    enabledExtensionModulePaths = enabledExts,
                    discoveredFragments = discoveredFragments,
                    discoveredSymbols = discoveredSymbols,
                    extensionOptions = extensionOptions.getOrElse(emptyMap())
                )
                GenericUiExtensionContributorRegistry.validateActiveContributors(validationContext, discoveredSymbols)
                ServiceWorkerMessageCodegen.generateCodecSources(
                    sourceDirectories = dirs,
                    outputDirectory = outDir,
                    registrarPackageName = registrarPkg
                )
            }
            KIND_BINARY_CODECS -> {
                val enabledExts = enabledExtensionModulePaths.getOrElse(emptyList())
                    .map { it.trim() }
                    .filter { it.isNotEmpty() }
                    .toSet()
                val spiSpecs = GenericUiExtensionContributorRegistry.allBinaryCodecScanSpecs(enabledExts, rootDir)
                val extraSimple = (extraAnnotationSimpleNames.getOrElse(emptyList()) +
                    spiSpecs.flatMap { it.simpleAnnotationNames }).toSet()
                val extraQualified = (extraAnnotationQualifiedNames.getOrElse(emptyList()) +
                    spiSpecs.flatMap { it.qualifiedAnnotationNames }).toSet()
                val genPkg = basePackageName.orNull?.trim()?.takeIf { it.isNotEmpty() }
                    ?: GenericUiGenerateLaunchersTask.DEFAULT_GENERATED_PACKAGE
                BinaryCodecCodegen.generateCodecSources(
                    sourceDirectories = dirs,
                    outputDirectory = outDir,
                    registrarPackageName = genPkg,
                    extraSimpleAnnotationNames = extraSimple,
                    extraQualifiedAnnotationNames = extraQualified
                )
            }
            else -> throw GradleException("Unsupported GenericUiCodegenTask kind '$kind'.")
        }
    }

    companion object {
        const val KIND_SCHEMA: String = "schema"
        const val KIND_SERVICE_WORKER_CODECS: String = "serviceWorkerCodecs"
        const val KIND_BINARY_CODECS: String = "binaryCodecs"
    }
}
