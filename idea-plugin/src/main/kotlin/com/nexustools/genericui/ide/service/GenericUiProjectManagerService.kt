package com.nexustools.genericui.ide.service

import com.nexustools.genericui.ide.generator.GenericUiBuildFileInspector
import com.nexustools.genericui.ide.generator.GenericUiGradleScriptGenerator
import com.nexustools.genericui.ide.generator.GenericUiStarterSourceGenerator
import com.nexustools.genericui.ide.model.ExtensionSelection
import com.nexustools.genericui.ide.model.GenericUiExtensionCatalog
import com.nexustools.genericui.ide.model.GenericUiProjectConfig
import com.nexustools.genericui.ide.model.GenericUiTargetBackend
import com.nexustools.knode.idea.model.KNodeExtensionModule
import com.nexustools.knode.idea.service.KNodeProjectManagerService
import java.nio.charset.StandardCharsets
import java.nio.file.Files
import java.nio.file.LinkOption
import java.nio.file.Path
import java.nio.file.Paths

/**
 * High-level IntelliJ IDEA project service extending [KNodeProjectManagerService] that scaffolds
 * new `GenericUI` projects (including optional `lib/GenericUI` and `lib/knode` symlinks, starter
 * `MainFragment.kt`, and any descriptor-contributed companion files) and updates existing projects'
 * `build.gradle.kts` target backends, GenericUI extensions, custom module paths, and embedded KNode
 * extensions non-destructively.
 */
open class GenericUiProjectManagerService(
    public override val scriptGenerator: GenericUiGradleScriptGenerator = GenericUiGradleScriptGenerator(),
    val sourceGenerator: GenericUiStarterSourceGenerator = GenericUiStarterSourceGenerator(),
    override val buildInspector: GenericUiBuildFileInspector = GenericUiBuildFileInspector(scriptGenerator),
    private val createSymlinkOnDisk: Boolean = false,
    private val defaultCatalog: GenericUiExtensionCatalog = GenericUiExtensionCatalog.discover()
) : KNodeProjectManagerService(
    scriptGenerator = scriptGenerator,
    buildInspector = buildInspector,
    starterGenerator = sourceGenerator
) {

    /**
     * Resolves the effective [GenericUiExtensionCatalog] from [genericUiLibPath], [projectDir],
     * classpath/bundled descriptors, and [defaultCatalog].
     */
    fun resolveCatalog(
        genericUiLibPath: String = GenericUiExtensionCatalog.defaultGenericUiLibPath(),
        projectDir: Path? = null
    ): GenericUiExtensionCatalog {
        val discovered = GenericUiExtensionCatalog.discover(
            genericUiLibPath = genericUiLibPath,
            projectRootDir = projectDir
        )
        if (defaultCatalog.isEmpty()) return discovered
        if (discovered.isEmpty()) return defaultCatalog
        return GenericUiExtensionCatalog.fromDescriptors(defaultCatalog.all() + discovered.all())
    }

    /**
     * Scaffolds a complete `GenericUI` multiplatform project at [GenericUiProjectConfig.projectRootPath].
     *
     * Creates:
     * - `AGENTS.md` (bundled GenericUI consumer agent guide)
     * - `settings.gradle.kts`
     * - `build.gradle.kts`
     * - `gradle.properties`
     * - `lib/` directory (plus `lib/GenericUI` and `lib/knode` links when [createSymlinkOnDisk] is enabled)
     * - `src/commonMain/kotlin/<packagePath>/MainFragment.kt`
     * - Any companion files contributed by enabled descriptors in [GenericUiExtensionCatalog]
     * - `src/commonMain/resources/styles/main.scss`
     * - `src/commonJestElectricRunner/kotlin/<packagePath>/MainFragmentTest.kt` (when [GenericUiProjectConfig.enableTesting] is `true`)
     */
    fun createProject(
        config: GenericUiProjectConfig,
        catalogOverride: GenericUiExtensionCatalog? = null
    ): Path {
        val rootDir = Paths.get(config.projectRootPath).toAbsolutePath().normalize()
        Files.createDirectories(rootDir)
        val catalog = catalogOverride ?: resolveCatalog(config.genericUiLibPath, rootDir)

        val libDir = rootDir.resolve("lib")
        Files.createDirectories(libDir)
        if (createSymlinkOnDisk) {
            if (config.genericUiLibPath.isNotBlank()) {
                tryCreateDirectoryLink(libDir.resolve("GenericUI"), Paths.get(config.genericUiLibPath))
            }
            if (config.knodeLibPath.isNotBlank()) {
                tryCreateDirectoryLink(libDir.resolve("knode"), Paths.get(config.knodeLibPath))
            }
        }

        Files.writeString(
            rootDir.resolve("settings.gradle.kts"),
            scriptGenerator.generateSettingsGradleKts(config),
            StandardCharsets.UTF_8
        )
        Files.writeString(
            rootDir.resolve("build.gradle.kts"),
            scriptGenerator.generateBuildGradleKts(config, catalog),
            StandardCharsets.UTF_8
        )
        Files.writeString(
            rootDir.resolve("gradle.properties"),
            scriptGenerator.generateGradleProperties(config),
            StandardCharsets.UTF_8
        )
        Files.writeString(
            rootDir.resolve("AGENTS.md"),
            sourceGenerator.generateAgentsMd(config),
            StandardCharsets.UTF_8
        )

        val packageRelPath = config.packageName.replace('.', '/')
        val kotlinDir = rootDir.resolve("src/commonMain/kotlin").resolve(packageRelPath)
        Files.createDirectories(kotlinDir)

        Files.writeString(
            kotlinDir.resolve("MainFragment.kt"),
            sourceGenerator.generateMainFragmentKt(config, catalog),
            StandardCharsets.UTF_8
        )

        val companionFiles = sourceGenerator.generateCompanionFiles(config, catalog)
        for ((relPath, content) in companionFiles) {
            val targetPath = rootDir.resolve(relPath).normalize()
            require(targetPath.startsWith(rootDir)) {
                "Companion file relative path '$relPath' escapes project root '$rootDir'"
            }
            targetPath.parent?.let { Files.createDirectories(it) }
            Files.writeString(targetPath, content, StandardCharsets.UTF_8)
        }

        val stylesDir = rootDir.resolve("src/commonMain/resources/styles")
        Files.createDirectories(stylesDir)
        Files.writeString(
            stylesDir.resolve("main.scss"),
            sourceGenerator.generateStyleScss(config),
            StandardCharsets.UTF_8
        )

        if (config.enableTesting) {
            val testDir = rootDir.resolve("src/commonJestElectricRunner/kotlin").resolve(packageRelPath)
            Files.createDirectories(testDir)
            Files.writeString(
                testDir.resolve("MainFragmentTest.kt"),
                sourceGenerator.generateMainFragmentTestKt(config),
                StandardCharsets.UTF_8
            )
        }

        return rootDir
    }

    /**
     * Loads the current [GenericUiProjectConfig] from an existing project directory
     * by inspecting its `build.gradle.kts` and `settings.gradle.kts`.
     */
    fun loadProjectConfig(
        projectDir: Path,
        catalogOverride: GenericUiExtensionCatalog? = null
    ): GenericUiProjectConfig {
        val normalizedDir = projectDir.toAbsolutePath().normalize()
        val buildFile = normalizedDir.resolve("build.gradle.kts")
        val settingsFile = normalizedDir.resolve("settings.gradle.kts")

        val projectName = if (Files.isRegularFile(settingsFile)) {
            val settingsContent = Files.readString(settingsFile, StandardCharsets.UTF_8)
            Regex("""rootProject\.name\s*=\s*"([^"]+)"""").find(settingsContent)?.groupValues?.get(1)
                ?: normalizedDir.fileName?.toString()
                ?: "GenericUiApp"
        } else {
            normalizedDir.fileName?.toString() ?: "GenericUiApp"
        }

        val buildContent = if (Files.isRegularFile(buildFile)) {
            Files.readString(buildFile, StandardCharsets.UTF_8)
        } else {
            ""
        }

        val catalog = catalogOverride ?: resolveCatalog(projectDir = normalizedDir)
        return buildInspector.inspectBuildGradleKts(
            buildGradleKtsContent = buildContent,
            projectName = projectName,
            projectRootPath = normalizedDir.toString(),
            catalog = catalog
        )
    }

    /**
     * Updates an existing project's `build.gradle.kts` with [updatedBackends], [updatedExtensions],
     * optional [updatedCustomExtensionPaths], [updatedExtraKNodeExtensions], graphics/Swing options,
     * and window/testing/icon settings while preserving existing configured extension blocks and
     * unknown third-party `extensions { ... }` statements verbatim.
     */
    fun updateProjectTargetsAndExtensions(
        projectDir: Path,
        updatedBackends: Set<GenericUiTargetBackend>,
        updatedExtensions: Set<ExtensionSelection>,
        updatedCustomExtensionPaths: Set<String>? = null,
        updatedExtraKNodeExtensions: Set<KNodeExtensionModule>? = null,
        swingUseLwjglGL: Boolean = true,
        swingUseVulkan: Boolean = true,
        bundleAngleOnWindows: Boolean? = null,
        bundleMoltenVkOnApple: Boolean? = null,
        bundleShaderc: Boolean? = null,
        compileSass: Boolean = true,
        enableTesting: Boolean? = null,
        windowAlwaysOnTop: Boolean? = null,
        windowAspectRatioWidth: Int? = null,
        windowAspectRatioHeight: Int? = null,
        clearWindowAspectRatio: Boolean = false,
        appleIcon: String? = null,
        macIcon: String? = null,
        iosIcon: String? = null,
        ipadosIcon: String? = null,
        catalogOverride: GenericUiExtensionCatalog? = null
    ): Path {
        val normalizedDir = projectDir.toAbsolutePath().normalize()
        val catalog = catalogOverride ?: resolveCatalog(projectDir = normalizedDir)
        val currentConfig = loadProjectConfig(normalizedDir, catalog)

        val resolvedCustomPaths = updatedCustomExtensionPaths ?: currentConfig.customExtensionPaths
        val combinedSelections = linkedSetOf<ExtensionSelection>().apply {
            addAll(updatedExtensions)
            for (path in resolvedCustomPaths) {
                val customSel = ExtensionSelection.custom(path)
                if (customSel.modulePath.isNotEmpty() && none { it.canonicalKey == customSel.canonicalKey }) {
                    add(customSel)
                }
            }
        }
        val resolvedGuiExtensions = catalog.resolveTransitive(combinedSelections, updatedBackends)
        val autoRequiredKNode = catalog.resolveDescriptors(resolvedGuiExtensions, updatedBackends)
            .flatMapTo(linkedSetOf()) { it.autoRequiredKNodeExtensions() } +
            KNodeExtensionModule.BINARY_CODECS
        val resolvedExtraKNode = (updatedExtraKNodeExtensions ?: currentConfig.selectedExtraKNodeExtensions)
            .filterTo(LinkedHashSet()) { it !in autoRequiredKNode }

        val retainedConfiguredBlocks = currentConfig.configuredExtensionBlocks.filterKeys { key ->
            val desc = catalog.find(key)
            resolvedGuiExtensions.any { sel ->
                sel.matchesIdOrPath(key) ||
                    (desc != null && desc.matchesIdentifier(sel.modulePath.ifBlank { sel.extensionId }))
            }
        }

        val graphicsActive = catalog.isGraphicsConfigActive(
            selected = resolvedGuiExtensions,
            customPaths = resolvedCustomPaths,
            backends = updatedBackends
        )
        val resolvedAngle = if (graphicsActive) {
            bundleAngleOnWindows ?: if (currentConfig.isGraphicsPipelineSelected(catalog)) currentConfig.bundleAngleOnWindows else true
        } else {
            false
        }
        val resolvedMoltenVk = if (graphicsActive) {
            bundleMoltenVkOnApple ?: if (currentConfig.isGraphicsPipelineSelected(catalog)) currentConfig.bundleMoltenVkOnApple else true
        } else {
            false
        }
        val resolvedShaderc = if (graphicsActive) {
            bundleShaderc ?: if (currentConfig.isGraphicsPipelineSelected(catalog)) currentConfig.bundleShaderc else true
        } else {
            false
        }

        val newConfig = currentConfig.copy(
            selectedBackends = updatedBackends,
            selectedExtensions = resolvedGuiExtensions,
            customExtensionPaths = resolvedCustomPaths,
            configuredExtensionBlocks = retainedConfiguredBlocks,
            preservedExtensionStatements = currentConfig.preservedExtensionStatements,
            selectedExtraKNodeExtensions = resolvedExtraKNode,
            swingUseLwjglGL = swingUseLwjglGL,
            swingUseVulkan = swingUseVulkan,
            bundleAngleOnWindows = resolvedAngle,
            bundleMoltenVkOnApple = resolvedMoltenVk,
            bundleShaderc = resolvedShaderc,
            compileSass = compileSass,
            enableTesting = enableTesting ?: currentConfig.enableTesting,
            windowAlwaysOnTop = windowAlwaysOnTop ?: currentConfig.windowAlwaysOnTop,
            windowAspectRatioWidth = if (clearWindowAspectRatio) null else (windowAspectRatioWidth ?: currentConfig.windowAspectRatioWidth),
            windowAspectRatioHeight = if (clearWindowAspectRatio) null else (windowAspectRatioHeight ?: currentConfig.windowAspectRatioHeight),
            appleIcon = appleIcon ?: currentConfig.appleIcon,
            macIcon = macIcon ?: currentConfig.macIcon,
            iosIcon = iosIcon ?: currentConfig.iosIcon,
            ipadosIcon = ipadosIcon ?: currentConfig.ipadosIcon
        )

        val buildFile = normalizedDir.resolve("build.gradle.kts")
        val updatedContent = if (Files.isRegularFile(buildFile)) {
            val existing = Files.readString(buildFile, StandardCharsets.UTF_8)
            buildInspector.updateBuildGradleKts(existing, newConfig, catalog)
        } else {
            scriptGenerator.generateBuildGradleKts(newConfig, catalog)
        }

        Files.writeString(buildFile, updatedContent, StandardCharsets.UTF_8)
        return buildFile
    }

    private fun tryCreateDirectoryLink(linkPath: Path, targetPath: Path) {
        if (Files.exists(linkPath, LinkOption.NOFOLLOW_LINKS) || !Files.exists(targetPath)) return
        val normalizedTarget = targetPath.toAbsolutePath().normalize()
        try {
            Files.createSymbolicLink(linkPath, normalizedTarget)
        } catch (symEx: Exception) {
            if (System.getProperty("os.name").orEmpty().lowercase().contains("win")) {
                val proc = ProcessBuilder(
                    "cmd",
                    "/c",
                    "mklink",
                    "/J",
                    linkPath.toAbsolutePath().toString(),
                    normalizedTarget.toString()
                ).redirectErrorStream(true).start()
                val exit = proc.waitFor()
                if (exit != 0) {
                    throw IllegalStateException(
                        "Failed to create directory link '$linkPath' -> '$normalizedTarget' (junction exit=$exit)",
                        symEx
                    )
                }
            } else {
                throw IllegalStateException(
                    "Failed to create symbolic link '$linkPath' -> '$normalizedTarget'",
                    symEx
                )
            }
        }
    }
}
