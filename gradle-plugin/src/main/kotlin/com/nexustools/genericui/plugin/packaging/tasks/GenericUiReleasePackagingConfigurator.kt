package com.nexustools.genericui.plugin.packaging.tasks

import com.nexustools.genericui.plugin.GenericUiExtension
import com.nexustools.genericui.plugin.GenericUiVariantScope
import com.nexustools.genericui.plugin.packaging.config.GenericUiPackagingConfig
import com.nexustools.genericui.plugin.packaging.model.ReleaseCpuArch
import com.nexustools.genericui.plugin.packaging.model.ReleasePackageFormat
import com.nexustools.genericui.plugin.packaging.model.ReleaseTargetPlatform
import org.gradle.api.Project
import org.gradle.api.Task
import org.gradle.api.tasks.TaskProvider
import java.io.File

/**
 * Registers per-platform, per-architecture, per-format, and aggregate Gradle release packaging tasks
 * (`packageWindowsX64Msi`, `packageMacArm64Dmg`, `packageLinuxGtkX64Deb`, `packageLinuxGtkX64Rpm`,
 * `packageLinuxGtkX64AppImage`, `packageAll`, `packageDevelopment*`, etc.) with CLI property filtering
 * (`-Pgenericui.packageArch=...`, `-Pgenericui.packageFormats=...`).
 */
object GenericUiReleasePackagingConfigurator {

    const val TASK_GROUP: String = "genericui packaging"
    const val PROP_PACKAGE_ARCH: String = "genericui.packageArch"
    const val PROP_PACKAGE_FORMATS: String = "genericui.packageFormats"

    fun resolvePackagingConfig(project: Project, extension: GenericUiExtension): GenericUiPackagingConfig {
        val viaReflection = try {
            extension.javaClass.methods
                .firstOrNull { it.name == "getPackaging" && it.parameterCount == 0 }
                ?.invoke(extension) as? GenericUiPackagingConfig
        } catch (_: Throwable) {
            null
        }
        return viaReflection
            ?: project.extensions.findByType(GenericUiPackagingConfig::class.java)
            ?: GenericUiPackagingConfig()
    }

    fun configure(
        project: Project,
        extension: GenericUiExtension,
        packagingConfig: GenericUiPackagingConfig = resolvePackagingConfig(project, extension)
    ) {
        if (!packagingConfig.enabled) return

        val cliArchFilter = parseCsvProperty(project, PROP_PACKAGE_ARCH)
            .mapNotNull { ReleaseCpuArch.fromId(it) }
            .toSet()
        val cliFormatFilterRaw = parseCsvProperty(project, PROP_PACKAGE_FORMATS)

        val variants = if (packagingConfig.includeDevelopmentTasks) {
            listOf("production", "development")
        } else {
            listOf("production")
        }

        for (variant in variants) {
            val isDev = variant == "development"
            val variantPrefix = if (isDev) "packageDevelopment" else "package"
            val distPrefix = if (isDev) "development" else "production"
            val platformAggregateTasks = mutableListOf<String>()

            // 1. Windows
            if (extension.backends.windowsEnabled) {
                val winArchTasks = mutableListOf<String>()
                val winArchs = packagingConfig.windows.archs
                    .mapNotNull { ReleaseCpuArch.fromId(it) }
                    .distinct()
                    .filter { cliArchFilter.isEmpty() || it in cliArchFilter }
                val winFormats = resolveFormats(
                    configured = packagingConfig.windows.formats,
                    cliFilter = cliFormatFilterRaw,
                    platform = ReleaseTargetPlatform.WINDOWS
                )

                for (arch in winArchs) {
                    val distTaskName = "${distPrefix}Windows${arch.gradleTaskSuffix}"
                    val distRelPath = "dist/windows/${arch.id}/$variant"
                    val perFormatTasks = mutableListOf<String>()

                    for (fmt in winFormats) {
                        val taskName = "${variantPrefix}Windows${arch.gradleTaskSuffix}${fmt.gradleTaskSuffix}"
                        registerPackageTask(
                            project = project,
                            taskName = taskName,
                            description = "Packages Windows ${arch.id} ($variant) into ${fmt.id}.",
                            distTaskName = distTaskName,
                            distRelativePath = distRelPath,
                            platform = ReleaseTargetPlatform.WINDOWS,
                            arch = arch,
                            variant = variant,
                            format = fmt,
                            extension = extension,
                            packagingConfig = packagingConfig
                        )
                        perFormatTasks.add(taskName)
                    }

                    if (perFormatTasks.isNotEmpty()) {
                        val archAgg = "${variantPrefix}Windows${arch.gradleTaskSuffix}"
                        registerAggregateTask(
                            project,
                            archAgg,
                            "Packages all enabled Windows ${arch.id} ($variant) formats.",
                            perFormatTasks
                        )
                        winArchTasks.add(archAgg)
                    }
                }

                if (winArchTasks.isNotEmpty()) {
                    val winAgg = "${variantPrefix}Windows"
                    registerAggregateTask(
                        project,
                        winAgg,
                        "Packages all enabled Windows ($variant) architectures and formats.",
                        winArchTasks
                    )
                    platformAggregateTasks.add(winAgg)
                }
            }

            // 2. macOS
            if (extension.backends.macosEnabled) {
                val macArchTasks = mutableListOf<String>()
                val macArchs = packagingConfig.mac.archs
                    .mapNotNull { ReleaseCpuArch.fromId(it) }
                    .distinct()
                    .filter { it == ReleaseCpuArch.ARM64 || it == ReleaseCpuArch.X64 }
                    .filter { cliArchFilter.isEmpty() || it in cliArchFilter }
                val macFormats = resolveFormats(
                    configured = packagingConfig.mac.formats,
                    cliFilter = cliFormatFilterRaw,
                    platform = ReleaseTargetPlatform.MACOS
                )

                for (arch in macArchs) {
                    val distTaskName = if (arch == ReleaseCpuArch.ARM64) "${distPrefix}MacArm64" else "${distPrefix}Mac"
                    val fallbackDistTask = "${distPrefix}Mac"
                    val distRelPath = "dist/mac/$variant"
                    val perFormatTasks = mutableListOf<String>()

                    for (fmt in macFormats) {
                        val taskName = "${variantPrefix}Mac${arch.gradleTaskSuffix}${fmt.gradleTaskSuffix}"
                        registerPackageTask(
                            project = project,
                            taskName = taskName,
                            description = "Packages macOS ${arch.id} ($variant) into ${fmt.id}.",
                            distTaskName = distTaskName,
                            fallbackDistTaskName = fallbackDistTask,
                            distRelativePath = distRelPath,
                            platform = ReleaseTargetPlatform.MACOS,
                            arch = arch,
                            variant = variant,
                            format = fmt,
                            extension = extension,
                            packagingConfig = packagingConfig
                        )
                        perFormatTasks.add(taskName)
                    }

                    if (perFormatTasks.isNotEmpty()) {
                        val archAgg = "${variantPrefix}Mac${arch.gradleTaskSuffix}"
                        registerAggregateTask(
                            project,
                            archAgg,
                            "Packages all enabled macOS ${arch.id} ($variant) formats.",
                            perFormatTasks
                        )
                        macArchTasks.add(archAgg)
                    }
                }

                if (macArchTasks.isNotEmpty()) {
                    val macAgg = "${variantPrefix}Mac"
                    registerAggregateTask(
                        project,
                        macAgg,
                        "Packages all enabled macOS ($variant) formats.",
                        macArchTasks
                    )
                    platformAggregateTasks.add(macAgg)
                }
            }

            // 3. Linux GTK & KDE
            val activeLinuxToolkits = buildList {
                val wanted = packagingConfig.linux.toolkits.map { it.trim().lowercase() }.toSet()
                if (extension.backends.gtkEnabled && (wanted.isEmpty() || "gtk" in wanted)) {
                    add(ReleaseTargetPlatform.LINUX_GTK to "Gtk")
                }
                if (extension.backends.kdeEnabled && (wanted.isEmpty() || "kde" in wanted)) {
                    add(ReleaseTargetPlatform.LINUX_KDE to "Kde")
                }
            }

            if (activeLinuxToolkits.isNotEmpty()) {
                val linuxToolkitAggs = mutableListOf<String>()
                val linuxArchs = packagingConfig.linux.archs
                    .mapNotNull { ReleaseCpuArch.fromId(it) }
                    .distinct()
                    .filter { cliArchFilter.isEmpty() || it in cliArchFilter }

                for ((linuxPlatform, toolkitPascal) in activeLinuxToolkits) {
                    val linuxFormats = resolveFormats(
                        configured = packagingConfig.linux.formats,
                        cliFilter = cliFormatFilterRaw,
                        platform = linuxPlatform
                    )
                    val toolkitArchTasks = mutableListOf<String>()

                    for (arch in linuxArchs) {
                        val distTaskName = "${distPrefix}Linux${toolkitPascal}${arch.gradleTaskSuffix}"
                        val distRelPath = "dist/${linuxPlatform.distDirName}/${arch.id}/$variant"
                        val perFormatTasks = mutableListOf<String>()

                        for (fmt in linuxFormats) {
                            val taskName = "${variantPrefix}Linux${toolkitPascal}${arch.gradleTaskSuffix}${fmt.gradleTaskSuffix}"
                            registerPackageTask(
                                project = project,
                                taskName = taskName,
                                description = "Packages Linux $toolkitPascal ${arch.id} ($variant) into ${fmt.id}.",
                                distTaskName = distTaskName,
                                distRelativePath = distRelPath,
                                platform = linuxPlatform,
                                arch = arch,
                                variant = variant,
                                format = fmt,
                                extension = extension,
                                packagingConfig = packagingConfig
                            )
                            perFormatTasks.add(taskName)
                        }

                        if (perFormatTasks.isNotEmpty()) {
                            val archAgg = "${variantPrefix}Linux${toolkitPascal}${arch.gradleTaskSuffix}"
                            registerAggregateTask(
                                project,
                                archAgg,
                                "Packages all enabled Linux $toolkitPascal ${arch.id} ($variant) formats.",
                                perFormatTasks
                            )
                            toolkitArchTasks.add(archAgg)
                        }
                    }

                    if (toolkitArchTasks.isNotEmpty()) {
                        val tkAgg = "${variantPrefix}Linux$toolkitPascal"
                        registerAggregateTask(
                            project,
                            tkAgg,
                            "Packages all enabled Linux $toolkitPascal ($variant) architectures and formats.",
                            toolkitArchTasks
                        )
                        linuxToolkitAggs.add(tkAgg)
                    }
                }

                if (linuxToolkitAggs.isNotEmpty()) {
                    val linuxAgg = "${variantPrefix}Linux"
                    registerAggregateTask(
                        project,
                        linuxAgg,
                        "Packages all enabled Linux ($variant) toolkits, architectures, and formats.",
                        linuxToolkitAggs
                    )
                    platformAggregateTasks.add(linuxAgg)
                }
            }

            if (platformAggregateTasks.isNotEmpty()) {
                val allTaskName = if (isDev) "packageDevelopmentAll" else "packageAll"
                registerAggregateTask(
                    project,
                    allTaskName,
                    "Packages all enabled desktop platforms, architectures, and formats ($variant).",
                    platformAggregateTasks
                )
            }
        }
    }

    private fun registerPackageTask(
        project: Project,
        taskName: String,
        description: String,
        distTaskName: String,
        fallbackDistTaskName: String? = null,
        distRelativePath: String,
        platform: ReleaseTargetPlatform,
        arch: ReleaseCpuArch,
        variant: String,
        format: ReleasePackageFormat,
        extension: GenericUiExtension,
        packagingConfig: GenericUiPackagingConfig
    ): TaskProvider<GenericUiPackageReleaseTask> {
        val configureAction: (GenericUiPackageReleaseTask) -> Unit = { task ->
            task.group = TASK_GROUP
            task.description = description
            task.platformId.set(platform.id)
            task.archId.set(arch.id)
            task.variantName.set(variant)
            task.formatIds.set(listOf(format.id))
            task.metadata.set(project.provider { GenericUiStagingCollector.resolveAppMetadata(project, extension) })
            task.secondaryExecutableNames.set(project.provider {
                val activePaths = extension.extensions
                    .enabledExtensionModulePathsForTarget(GenericUiVariantScope.DESKTOP_COMMON).toSet()
                com.nexustools.genericui.plugin.spi.GenericUiExtensionContributorRegistry
                    .collectSecondaryExecutableNames(activePaths, project.rootDir)
                    .toList()
            })
            task.secondaryExecutableSuffixes.set(project.provider {
                val activePaths = extension.extensions
                    .enabledExtensionModulePathsForTarget(GenericUiVariantScope.DESKTOP_COMMON).toSet()
                com.nexustools.genericui.plugin.spi.GenericUiExtensionContributorRegistry
                    .collectSecondaryExecutableSuffixes(activePaths, project.rootDir)
                    .toList()
            })
            task.packagingConfig.set(packagingConfig)
            task.writeChecksums.set(project.provider { packagingConfig.writeChecksums })
            task.distDirectory.set(project.layout.buildDirectory.dir(distRelativePath))
            task.outputDirectory.set(project.provider {
                val rawOut = packagingConfig.outputDir.ifBlank { "build/release" }
                val outFile = File(rawOut)
                val resolved = if (outFile.isAbsolute) outFile else File(project.projectDir, rawOut)
                project.layout.projectDirectory.dir(resolved.absolutePath)
            })
            task.dependsOn(project.provider {
                val targetTask = project.tasks.findByName(distTaskName)
                    ?: fallbackDistTaskName?.let { project.tasks.findByName(it) }
                if (targetTask != null) listOf(targetTask) else emptyList()
            })
        }

        val existing = project.tasks.findByName(taskName)
        return if (existing is GenericUiPackageReleaseTask) {
            project.tasks.named(taskName, GenericUiPackageReleaseTask::class.java, configureAction)
        } else {
            project.tasks.register(taskName, GenericUiPackageReleaseTask::class.java, configureAction)
        }
    }

    private fun registerAggregateTask(
        project: Project,
        taskName: String,
        description: String,
        childTaskNames: List<String>
    ): TaskProvider<Task> {
        val configureAction: (Task) -> Unit = { task ->
            task.group = TASK_GROUP
            task.description = description
            task.dependsOn(project.provider {
                childTaskNames.mapNotNull { project.tasks.findByName(it) }
            })
        }
        return if (project.tasks.findByName(taskName) != null) {
            project.tasks.named(taskName, configureAction)
        } else {
            project.tasks.register(taskName, configureAction)
        }
    }

    private fun resolveFormats(
        configured: List<String>,
        cliFilter: List<String>,
        platform: ReleaseTargetPlatform
    ): List<ReleasePackageFormat> {
        val base = configured.mapNotNull { ReleasePackageFormat.fromId(it, platform) }.distinct()
        if (cliFilter.isEmpty()) return base
        val allowed = cliFilter.mapNotNull { ReleasePackageFormat.fromId(it, platform) }.toSet()
        return base.filter { it in allowed }
    }

    private fun parseCsvProperty(project: Project, propName: String): List<String> {
        val raw = project.findProperty(propName)?.toString()?.trim().orEmpty()
        if (raw.isEmpty()) return emptyList()
        return raw.split(',').map { it.trim() }.filter { it.isNotEmpty() }
    }
}
