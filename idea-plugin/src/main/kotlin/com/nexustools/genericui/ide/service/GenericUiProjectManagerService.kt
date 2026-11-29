package com.nexustools.genericui.ide.service

import com.nexustools.genericui.ide.generator.GenericUiBuildFileInspector
import com.nexustools.genericui.ide.generator.GenericUiGradleScriptGenerator
import com.nexustools.genericui.ide.generator.GenericUiStarterSourceGenerator
import com.nexustools.genericui.ide.model.GenericUiExtensionModule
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
 * new `GenericUI` projects (including optional `lib/GenericUI` and `lib/knode` symlinks) and updates
 * existing projects' `build.gradle.kts` target backends, GenericUI extensions, and embedded KNode extensions.
 */
open class GenericUiProjectManagerService(
    override val scriptGenerator: GenericUiGradleScriptGenerator = GenericUiGradleScriptGenerator(),
    val sourceGenerator: GenericUiStarterSourceGenerator = GenericUiStarterSourceGenerator(),
    override val buildInspector: GenericUiBuildFileInspector = GenericUiBuildFileInspector(scriptGenerator),
    private val createSymlinkOnDisk: Boolean = false
) : KNodeProjectManagerService(
    scriptGenerator = scriptGenerator,
    buildInspector = buildInspector,
    starterGenerator = sourceGenerator
) {

    /**
     * Scaffolds a complete `GenericUI` multiplatform project at [GenericUiProjectConfig.projectRootPath].
     *
     * Creates:
     * - `settings.gradle.kts`
     * - `build.gradle.kts`
     * - `gradle.properties`
     * - `lib/` directory (plus `lib/GenericUI` and `lib/knode` symlinks when [createSymlinkOnDisk] is enabled)
     * - `src/commonMain/kotlin/<packagePath>/MainFragment.kt`
     * - `src/commonMain/kotlin/<packagePath>/AppServiceWorker.kt` (when [GenericUiExtensionModule.SERVICE_WORKER] is enabled)
     * - `src/commonMain/resources/styles/main.scss`
     * - `src/commonTest/kotlin/<packagePath>/MainFragmentTest.kt` (when [GenericUiProjectConfig.enableTesting] is `true`, using `knode:jest`)
     */
    fun createProject(config: GenericUiProjectConfig): Path {
        val rootDir = Paths.get(config.projectRootPath).toAbsolutePath().normalize()
        Files.createDirectories(rootDir)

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
            scriptGenerator.generateBuildGradleKts(config),
            StandardCharsets.UTF_8
        )
        Files.writeString(
            rootDir.resolve("gradle.properties"),
            scriptGenerator.generateGradleProperties(config),
            StandardCharsets.UTF_8
        )

        val packageRelPath = config.packageName.replace('.', '/')
        val kotlinDir = rootDir.resolve("src/commonMain/kotlin").resolve(packageRelPath)
        Files.createDirectories(kotlinDir)

        Files.writeString(
            kotlinDir.resolve("MainFragment.kt"),
            sourceGenerator.generateMainFragmentKt(config),
            StandardCharsets.UTF_8
        )

        if (GenericUiExtensionModule.SERVICE_WORKER in config.resolvedExtensions()) {
            Files.writeString(
                kotlinDir.resolve("AppServiceWorker.kt"),
                sourceGenerator.generateServiceWorkerKt(config),
                StandardCharsets.UTF_8
            )
        }

        val stylesDir = rootDir.resolve("src/commonMain/resources/styles")
        Files.createDirectories(stylesDir)
        Files.writeString(
            stylesDir.resolve("main.scss"),
            sourceGenerator.generateStyleScss(config),
            StandardCharsets.UTF_8
        )

        if (config.enableTesting) {
            val testDir = rootDir.resolve("src/commonTest/kotlin").resolve(packageRelPath)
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
    fun loadProjectConfig(projectDir: Path): GenericUiProjectConfig {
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

        return buildInspector.inspectBuildGradleKts(
            buildGradleKtsContent = buildContent,
            projectName = projectName,
            projectRootPath = normalizedDir.toString()
        )
    }

    /**
     * Updates an existing project's `build.gradle.kts` with the newly checked
     * [updatedBackends], [updatedExtensions], and optional [updatedExtraKNodeExtensions]
     * (plus window, testing, and Apple icon settings) from the Manage GenericUI Targets dialog.
     */
    fun updateProjectTargetsAndExtensions(
        projectDir: Path,
        updatedBackends: Set<GenericUiTargetBackend>,
        updatedExtensions: Set<GenericUiExtensionModule>,
        updatedExtraKNodeExtensions: Set<KNodeExtensionModule>? = null,
        swingUseLwjglGL: Boolean = true,
        swingUseVulkan: Boolean = true,
        compileSass: Boolean = true,
        enableTesting: Boolean? = null,
        windowAlwaysOnTop: Boolean? = null,
        windowAspectRatioWidth: Int? = null,
        windowAspectRatioHeight: Int? = null,
        clearWindowAspectRatio: Boolean = false,
        appleIcon: String? = null,
        macIcon: String? = null,
        iosIcon: String? = null,
        ipadosIcon: String? = null
    ): Path {
        val currentConfig = loadProjectConfig(projectDir)
        val resolvedGuiExtensions = GenericUiExtensionModule.resolveTransitive(updatedExtensions, updatedBackends)
        val autoRequiredKNode = resolvedGuiExtensions
            .flatMapTo(linkedSetOf()) { it.autoRequiredKNodeExtensions() } +
            KNodeExtensionModule.BINARY_CODECS
        val resolvedExtraKNode = (updatedExtraKNodeExtensions ?: currentConfig.selectedExtraKNodeExtensions)
            .filterTo(LinkedHashSet()) { it !in autoRequiredKNode }

        val newConfig = currentConfig.copy(
            selectedBackends = updatedBackends,
            selectedExtensions = resolvedGuiExtensions,
            selectedExtraKNodeExtensions = resolvedExtraKNode,
            swingUseLwjglGL = swingUseLwjglGL,
            swingUseVulkan = swingUseVulkan,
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

        val buildFile = projectDir.toAbsolutePath().normalize().resolve("build.gradle.kts")
        val updatedContent = if (Files.isRegularFile(buildFile)) {
            val existing = Files.readString(buildFile, StandardCharsets.UTF_8)
            buildInspector.updateBuildGradleKts(existing, newConfig)
        } else {
            scriptGenerator.generateBuildGradleKts(newConfig)
        }

        Files.writeString(buildFile, updatedContent, StandardCharsets.UTF_8)
        return buildFile
    }

    private fun tryCreateDirectoryLink(linkPath: Path, targetPath: Path) {
        if (Files.exists(linkPath, LinkOption.NOFOLLOW_LINKS) || !Files.exists(targetPath)) return
        try {
            Files.createSymbolicLink(linkPath, targetPath.toAbsolutePath().normalize())
        } catch (_: Exception) {
            // Symbolic link creation may require elevated privileges on some systems;
            // ignore gracefully so project scaffolding always succeeds.
        }
    }
}
