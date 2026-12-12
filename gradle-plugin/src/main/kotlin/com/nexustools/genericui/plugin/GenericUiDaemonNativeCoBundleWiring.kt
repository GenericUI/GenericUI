package com.nexustools.genericui.plugin

import com.nexustools.knode.gradle.KNodeExtension
import com.nexustools.knode.gradle.KNodeExternalExecutableLinkTask
import com.nexustools.knode.gradle.KNodeNativeSharedLibraryCatalog
import org.gradle.api.GradleException
import org.gradle.api.Project
import org.gradle.api.tasks.TaskProvider
import org.jetbrains.kotlin.gradle.dsl.KotlinJvmProjectExtension
import org.jetbrains.kotlin.gradle.dsl.KotlinMultiplatformExtension
import org.jetbrains.kotlin.gradle.plugin.KotlinPlatformType
import org.jetbrains.kotlin.gradle.plugin.mpp.Executable
import org.jetbrains.kotlin.gradle.plugin.mpp.KotlinNativeTarget
import org.jetbrains.kotlin.gradle.plugin.mpp.NativeBuildType
import java.io.File

/**
 * Wires cross-project daemon co-bundling for both native desktop (`KNodeBuildNativeSharedLibsTask`
 * union + `KNodeExternalExecutableLinkTask` + `GenericUiVerifyDaemonCoBundleTask`) and JVM/Swing
 * single-JAR distributions (`GenericUiPackageSwingJarTask`).
 */
internal object GenericUiDaemonNativeCoBundleWiring {

    fun configure(
        project: Project,
        extension: GenericUiExtension,
        swingJarTasks: List<TaskProvider<GenericUiPackageSwingJarTask>> = emptyList()
    ) {
        val daemonCfg = extension.extensions.daemonGuiConfig
        if (!extension.extensions.daemonGuiEnabled && !daemonCfg.enabled) return
        if (!daemonCfg.coBundleDaemon) return

        val daemonPath = daemonCfg.daemonBinaryProject?.trim()?.takeIf { it.isNotEmpty() } ?: return
        val daemonProject = project.rootProject.findProject(daemonPath)
            ?: project.findProject(daemonPath)
            ?: throw GradleException(
                "Configured daemonBinaryProject '$daemonPath' was not found from project '${project.path}'."
            )

        whenProjectEvaluated(daemonProject) {
            configureNativeDesktopCoBundle(project, extension, daemonCfg, daemonProject)
            configureJvmCoBundle(project, extension, daemonCfg, daemonProject, swingJarTasks)
        }
    }

    private fun configureNativeDesktopCoBundle(
        project: Project,
        extension: GenericUiExtension,
        daemonCfg: GenericUiDaemonGuiExtensionSpec,
        daemonProject: Project
    ) {
        val guiKmp = project.extensions.findByType(KotlinMultiplatformExtension::class.java) ?: return
        val guiNativeTargets = guiKmp.targets
            .withType(KotlinNativeTarget::class.java)
            .filter { GenericUiNativeSharedLibraryCatalog.isNativeDesktopKonanTarget(it.konanTarget.name) }
        if (guiNativeTargets.isEmpty()) return

        val daemonKmp = daemonProject.extensions.findByType(KotlinMultiplatformExtension::class.java)
            ?: throw GradleException(
                "Daemon project '${daemonProject.path}' must apply Kotlin Multiplatform to co-bundle native targets for '${project.path}'."
            )
        val daemonTargetsByKonan = daemonKmp.targets
            .withType(KotlinNativeTarget::class.java)
            .associateBy { it.konanTarget.name }

        val daemonKnodeExt = daemonProject.extensions.findByType(KNodeExtension::class.java)
        val daemonModuleStems = daemonKnodeExt?.modules
            ?.resolveEffectiveModules()
            ?.map { it.sharedLibStem }
            ?.toSet()
            ?: emptySet()

        val execName = daemonCfg.daemonExecutableName.trim()
            .ifEmpty { daemonCfg.daemonId.trim().ifEmpty { "daemon" } }

        val sharedLibsTasks = project.tasks.withType(GenericUiBuildNativeSharedLibsTask::class.java).toList()

        for (guiTarget in guiNativeTargets) {
            val konanName = guiTarget.konanTarget.name
            val daemonTarget = daemonTargetsByKonan[konanName]
                ?: throw GradleException(
                    "${daemonProject.path} lacks native target '$konanName' (${guiTarget.name}) required by '${project.path}'."
                )

            val daemonExecutables = daemonTarget.binaries.withType(Executable::class.java).toList()
            for (buildType in listOf(NativeBuildType.DEBUG, NativeBuildType.RELEASE)) {
                val hasGuiExeForMode = guiTarget.binaries
                    .withType(Executable::class.java)
                    .any { it.buildType == buildType }
                if (!hasGuiExeForMode) continue

                val daemonExe = daemonExecutables.firstOrNull { it.buildType == buildType }
                    ?: throw GradleException(
                        "${daemonProject.path} lacks ${buildType.name.lowercase()} executable binary for native target '$konanName' (${guiTarget.name}) required by '${project.path}'."
                    )

                val isOptimized = buildType == NativeBuildType.RELEASE
                val modeCap = if (isOptimized) "Release" else "Debug"
                val modeLower = if (isOptimized) "release" else "debug"
                val targetCap = guiTarget.name.replaceFirstChar { it.uppercaseChar() }

                val matchingGuiSharedTasks = sharedLibsTasks.filter { task ->
                    val taskTarget = task.konanTarget.orNull.orEmpty()
                    val normTaskTarget = KNodeNativeSharedLibraryCatalog.toKonanTargetName(taskTarget)
                    normTaskTarget == konanName &&
                        task.optimized.orNull == isOptimized &&
                        !task.name.contains("Test", ignoreCase = true) &&
                        !task.name.contains("JestRunner", ignoreCase = true)
                }

                for (sharedTask in matchingGuiSharedTasks) {
                    sharedTask.additionalConsumerKlibs.from(daemonExe.compilation.compileDependencyFiles)
                    sharedTask.additionalIncludedModuleStems.addAll(daemonModuleStems)
                }

                val primarySharedTask = matchingGuiSharedTasks.firstOrNull {
                    it.name == "buildGenericUiSharedLibsForLink${modeCap}Executable${targetCap}"
                } ?: matchingGuiSharedTasks.firstOrNull {
                    it.name == "buildGenericUiSharedLibsForLinkGtk${modeCap}Executable${targetCap}"
                } ?: matchingGuiSharedTasks.firstOrNull()
                    ?: continue

                val primarySharedTaskProvider = project.tasks.named(
                    primarySharedTask.name,
                    GenericUiBuildNativeSharedLibsTask::class.java
                )

                val isWin = KNodeNativeSharedLibraryCatalog.isWindowsKonanTarget(konanName)
                val isMac = KNodeNativeSharedLibraryCatalog.isMacOsKonanTarget(konanName)
                val distExeName = GenericUiDaemonCoBundler.formatDistExecutableName(execName, isWin)
                val outputExeFile = project.layout.buildDirectory.file(
                    "genericui/daemongui/${guiTarget.name}/$modeLower/$distExeName"
                )
                val daemonLinkTask = daemonExe.linkTaskProvider.get()
                val coLinkTaskName = "linkCoBundledDaemon${modeCap}Executable${targetCap}"

                val coLinkProvider = if (project.tasks.findByName(coLinkTaskName) != null) {
                    project.tasks.named(coLinkTaskName, KNodeExternalExecutableLinkTask::class.java)
                } else {
                    project.tasks.register(coLinkTaskName, KNodeExternalExecutableLinkTask::class.java) {
                        group = GenericUiGradlePlugin.TASK_GROUP
                        description = "Links co-bundled daemon '${daemonProject.path}' ($konanName/$modeLower) against GUI shared libraries."
                        sourceLinkTaskPath.set(daemonLinkTask.path)
                        sharedLibsTask.set(primarySharedTaskProvider)
                        sourceKlibInputs.from(daemonExe.compilation.compileDependencyFiles)
                        sourceKlibInputs.from(daemonExe.compilation.output.allOutputs)
                        konanTarget.set(konanName)
                        optimized.set(isOptimized)
                        stageSharedLibraries.set(false)
                        outputExecutable.set(outputExeFile)
                        dependsOn(daemonExe.compilation.compileTaskProvider)
                        dependsOn(primarySharedTaskProvider)
                    }
                }

                val distPairs = resolveDistTasksForTargetAndMode(guiTarget.name, isOptimized)
                for ((distTaskName, distRelPath) in distPairs) {
                    val distTask = project.tasks.findByName(distTaskName) ?: continue
                    distTask.dependsOn(coLinkProvider)

                    val variantTag = when {
                        distRelPath.contains("/linux-gtk/") -> "Gtk"
                        distRelPath.contains("/linux-kde/") -> "Kde"
                        else -> ""
                    }
                    val verifyTaskName = "verifyGenericUiDaemonCoBundle${targetCap}${variantTag}${modeCap}"
                    val verifyProvider = if (project.tasks.findByName(verifyTaskName) != null) {
                        project.tasks.named(verifyTaskName, GenericUiVerifyDaemonCoBundleTask::class.java)
                    } else {
                        project.tasks.register(verifyTaskName, GenericUiVerifyDaemonCoBundleTask::class.java) {
                            distDirectory.set(project.layout.buildDirectory.dir(distRelPath))
                            daemonExecutableName.set(execName)
                            windowsTarget.set(isWin)
                            macOsTarget.set(isMac)
                            requiredSharedLibraries.set(
                                project.provider {
                                    resolveDaemonRequiredSharedLibraries(
                                        daemonCompileFiles = daemonExe.compilation.compileDependencyFiles.files,
                                        konanTargetName = konanName,
                                        backendVariant = primarySharedTask.backendVariant.orNull ?: "gtk",
                                        konanHomePath = primarySharedTask.konanHomePath.orNull
                                    )
                                }
                            )
                            mustRunAfter(distTask)
                        }
                    }
                    distTask.finalizedBy(verifyProvider)
                }
            }
        }
    }

    private fun configureJvmCoBundle(
        project: Project,
        extension: GenericUiExtension,
        daemonCfg: GenericUiDaemonGuiExtensionSpec,
        daemonProject: Project,
        swingJarTasks: List<TaskProvider<GenericUiPackageSwingJarTask>>
    ) {
        val hasGuiJvmTarget = extension.backends.swingConfig.enabled ||
            (extension.backends.cursesEnabled && extension.backends.cursesConfig.enableJvm)
        if (!hasGuiJvmTarget) return

        if (!hasJvmTarget(daemonProject)) {
            throw GradleException(
                "${daemonProject.path} must declare a JVM target to be co-bundled into JVM dists"
            )
        }

        val defaultMainClass = daemonCfg.daemonJvmMainClass?.trim()?.takeIf { it.isNotEmpty() }
            ?: resolveDefaultJvmMainClassFromDaemonProject(daemonProject)
        val execName = daemonCfg.daemonExecutableName.trim()
            .ifEmpty { daemonCfg.daemonId.trim().ifEmpty { "daemon" } }
        val resolvedDaemonId = daemonCfg.daemonId.trim().ifEmpty { "daemon" }
        val resolvedDisplayName = daemonCfg.daemonDisplayName.trim().ifEmpty { "Daemon" }
        val resolvedEndpoint = daemonCfg.ipcEndpointName.trim().ifEmpty { resolvedDaemonId }
        val serializedAssets = daemonCfg.daemonAssets.map { "${it.sourceRelativePath}=>${it.distRelativePath}" }

        val daemonCompileDeps = listOf(
            "compileKotlinJvm",
            "jvmProcessResources",
            "jvmMainClasses",
            "jvmJar",
            "compileKotlin",
            "processResources",
            "classes",
            "jar"
        ).mapNotNull { name -> daemonProject.tasks.findByName(name) }

        val jarTasks = swingJarTasks.ifEmpty {
            project.tasks.withType(GenericUiPackageSwingJarTask::class.java)
                .map { project.tasks.named(it.name, GenericUiPackageSwingJarTask::class.java) }
        }
        for (jarTaskProvider in jarTasks) {
            jarTaskProvider.configure {
                for (depTask in daemonCompileDeps) {
                    dependsOn(depTask)
                }
                daemonProjectPath.set(daemonProject.path)
                daemonProjectRootPath.set(daemonProject.projectDir.absolutePath)
                daemonId.set(resolvedDaemonId)
                daemonDisplayName.set(resolvedDisplayName)
                daemonExecutableName.set(execName)
                daemonIpcEndpointName.set(resolvedEndpoint)
                daemonJvmMainClass.set(defaultMainClass)
                daemonAutoStartOnLogin.set(daemonCfg.autoStartOnLogin)
                daemonEnableRemoteBridge.set(daemonCfg.enableRemoteBridge)
                daemonEnableCursesAttach.set(daemonCfg.enableCursesAttach)
                daemonTrayIcon.set(daemonCfg.trayIcon?.trim().orEmpty())
                daemonAssetsSpecs.set(serializedAssets)
            }
        }
    }

    internal fun hasJvmTarget(project: Project): Boolean {
        val kmp = project.extensions.findByType(KotlinMultiplatformExtension::class.java)
        if (kmp != null) {
            return kmp.targets.any { it.platformType == KotlinPlatformType.jvm }
        }
        if (project.extensions.findByType(KotlinJvmProjectExtension::class.java) != null) {
            return true
        }
        return project.plugins.hasPlugin("org.jetbrains.kotlin.jvm")
    }

    internal fun resolveDefaultJvmMainClassFromDaemonProject(daemonProject: Project): String {
        val knodeExt = daemonProject.extensions.findByType(KNodeExtension::class.java)
        if (knodeExt != null) {
            return deriveJvmMainClassFromEntryPoint(knodeExt.app.entryPoint)
        }
        val genericUiExt = daemonProject.extensions.findByType(GenericUiExtension::class.java)
        if (genericUiExt != null) {
            return deriveJvmMainClassFromEntryPoint(genericUiExt.knode.app.entryPoint)
        }
        return "MainKt"
    }

    internal fun deriveJvmMainClassFromEntryPoint(entryPoint: String): String {
        val trimmed = entryPoint.trim().ifEmpty { "main" }
        return if (trimmed.contains('.')) {
            val pkg = trimmed.substringBeforeLast('.')
            val fn = trimmed.substringAfterLast('.')
            val cls = fn.replaceFirstChar { it.uppercaseChar() }.let {
                if (it.endsWith("Kt")) it else "${it}Kt"
            }
            "$pkg.$cls"
        } else {
            val cls = trimmed.replaceFirstChar { it.uppercaseChar() }.let {
                if (it.endsWith("Kt")) it else "${it}Kt"
            }
            cls
        }
    }

    internal fun resolveDaemonRequiredSharedLibraries(
        daemonCompileFiles: Set<File>,
        konanTargetName: String,
        backendVariant: String,
        konanHomePath: String?
    ): Set<String> {
        val normTarget = KNodeNativeSharedLibraryCatalog.toKonanTargetName(konanTargetName)
        val konanHomeDir = konanHomePath?.trim()?.takeIf { it.isNotEmpty() }?.let { File(it) }
        val libFiles = buildList {
            daemonCompileFiles
                .asSequence()
                .filter { it.exists() }
                .map { it.absoluteFile.normalize() }
                .distinct()
                .forEach { add(it) }
            if (konanHomeDir != null) {
                val stdlibDir = File(konanHomeDir, "klib/common/stdlib").absoluteFile.normalize()
                if (stdlibDir.isDirectory && none { it == stdlibDir }) {
                    add(stdlibDir)
                }
            }
        }
        val platformRoot = konanHomeDir?.let { File(it, "klib/platform/$normTarget").absoluteFile.normalize() }
            ?.takeIf { it.isDirectory }
        val catalog = GenericUiNativeSharedLibraryCatalog(backendVariant)
        val plan = catalog.planSharedLibraries(
            libraryFiles = libFiles,
            konanTargetName = normTarget,
            backendVariant = backendVariant,
            platformKlibsRootDir = platformRoot
        )
        return plan.groupsOrdered.mapTo(linkedSetOf()) { it.sharedLibraryFileName }
    }

    private fun resolveDistTasksForTargetAndMode(
        targetName: String,
        isOptimized: Boolean
    ): List<Pair<String, String>> {
        val prefix = if (isOptimized) "production" else "development"
        val modeDir = if (isOptimized) "production" else "development"
        return when (targetName) {
            "mingwX64" -> listOf(
                "${prefix}Windows" to "dist/windows/x64/$modeDir",
                "${prefix}WindowsX64" to "dist/windows/x64/$modeDir"
            )
            "mingwX86", "windowsX32" -> listOf(
                "${prefix}WindowsX32" to "dist/windows/x32/$modeDir"
            )
            "mingwArm64", "windowsArm64" -> listOf(
                "${prefix}WindowsArm64" to "dist/windows/arm64/$modeDir"
            )
            "macosArm64" -> listOf(
                "${prefix}Mac" to "dist/mac/$modeDir",
                "${prefix}MacArm64" to "dist/mac/$modeDir"
            )
            "linuxX64" -> listOf(
                "${prefix}LinuxGtk" to "dist/linux-gtk/x64/$modeDir",
                "${prefix}LinuxGtkX64" to "dist/linux-gtk/x64/$modeDir",
                "${prefix}LinuxKde" to "dist/linux-kde/x64/$modeDir",
                "${prefix}LinuxKdeX64" to "dist/linux-kde/x64/$modeDir"
            )
            "linuxArm64" -> listOf(
                "${prefix}LinuxGtkArm64" to "dist/linux-gtk/arm64/$modeDir",
                "${prefix}LinuxKdeArm64" to "dist/linux-kde/arm64/$modeDir"
            )
            "linuxX86", "linuxX32" -> listOf(
                "${prefix}LinuxGtkX32" to "dist/linux-gtk/x32/$modeDir",
                "${prefix}LinuxKdeX32" to "dist/linux-kde/x32/$modeDir"
            )
            "linuxArm32Hfp", "linuxArm32" -> listOf(
                "${prefix}LinuxGtkArm32" to "dist/linux-gtk/arm32/$modeDir",
                "${prefix}LinuxKdeArm32" to "dist/linux-kde/arm32/$modeDir"
            )
            else -> emptyList()
        }
    }

    private fun whenProjectEvaluated(targetProject: Project, action: () -> Unit) {
        if (targetProject.state.executed) {
            action()
        } else {
            targetProject.afterEvaluate {
                action()
            }
        }
    }
}
