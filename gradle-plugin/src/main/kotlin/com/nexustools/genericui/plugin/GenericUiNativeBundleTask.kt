package com.nexustools.genericui.plugin

import org.gradle.api.DefaultTask
import org.gradle.api.GradleException
import org.gradle.api.file.ConfigurableFileCollection
import org.gradle.api.file.DirectoryProperty
import org.gradle.api.provider.ListProperty
import org.gradle.api.provider.MapProperty
import org.gradle.api.provider.Property
import org.gradle.api.provider.SetProperty
import org.gradle.api.tasks.Input
import org.gradle.api.tasks.InputDirectory
import org.gradle.api.tasks.InputFiles
import org.gradle.api.tasks.Optional
import org.gradle.api.tasks.OutputDirectory
import org.gradle.api.tasks.PathSensitive
import org.gradle.api.tasks.PathSensitivity
import org.gradle.api.tasks.TaskAction
import java.io.File

/**
 * Unified contributor-driven native library and binary bundle staging task parameterized by
 * [com.nexustools.genericui.plugin.spi.ExtensionNativeBundleSpec] metadata.
 */
abstract class GenericUiNativeBundleTask : DefaultTask() {

    @get:Input
    abstract val bundleId: Property<String>

    @get:Input
    abstract val bundleKind: Property<String>

    @get:Input
    abstract val bundleEnabled: Property<Boolean>

    @get:Input
    @get:Optional
    abstract val options: MapProperty<String, String>

    @get:Input
    @get:Optional
    abstract val targetClassifiers: ListProperty<String>

    @get:Input
    @get:Optional
    abstract val targetPlatforms: SetProperty<String>

    @get:InputDirectory
    @get:PathSensitive(PathSensitivity.RELATIVE)
    @get:Optional
    abstract val sourceDirectory: DirectoryProperty

    @get:InputFiles
    @get:PathSensitive(PathSensitivity.RELATIVE)
    @get:Optional
    abstract val sourceFiles: ConfigurableFileCollection

    @get:InputFiles
    @get:PathSensitive(PathSensitivity.RELATIVE)
    @get:Optional
    abstract val distDirectories: ConfigurableFileCollection

    @get:OutputDirectory
    abstract val outputDirectory: DirectoryProperty

    init {
        bundleId.convention("generic")
        bundleKind.convention("generic")
        bundleEnabled.convention(true)
        options.convention(emptyMap())
        targetClassifiers.convention(emptyList())
        targetPlatforms.convention(emptySet())

        outputs.upToDateWhen {
            val outDir = outputDirectory.orNull?.asFile ?: return@upToDateWhen false
            val opts = options.getOrElse(emptyMap())
            when (bundleKind.getOrElse("generic").lowercase()) {
                "vulkan" -> File(outDir, "vulkan-runtime.properties").isFile
                "vlc" -> GenericUiVlcBundler.isUpToDate(
                    outDir = outDir,
                    bundleVlcOnDesktop = bundleEnabled.getOrElse(true),
                    explicitDir = sourceDirectory.orNull?.asFile,
                    searchSystem = opts[OPT_SEARCH_SYSTEM_PATHS]?.toBooleanStrictOrNull() ?: true,
                    explicitTargets = targetPlatforms.getOrElse(emptySet()),
                    macosExtraPlugins = sourceFiles.files.filter { it.isFile && it.name.endsWith(".dylib", ignoreCase = true) }
                )
                else -> false
            }
        }
    }

    @TaskAction
    fun stageNativeBundle() {
        val outDir = outputDirectory.get().asFile
        val opts = options.getOrElse(emptyMap())
        val enabled = bundleEnabled.getOrElse(true)
        val searchSystem = opts[OPT_SEARCH_SYSTEM_PATHS]?.toBooleanStrictOrNull() ?: true
        val explicitDir = sourceDirectory.orNull?.asFile

        when (val kind = bundleKind.getOrElse("generic").lowercase()) {
            "angle" -> GenericUiAngleBundler.stage(
                outDir = outDir,
                bundleAngleOnWindows = opts[OPT_ANGLE_WINDOWS]?.toBooleanStrictOrNull() ?: enabled,
                bundleAngleOnApple = opts[OPT_ANGLE_APPLE]?.toBooleanStrictOrNull() ?: enabled,
                bundleSoftwareFallback = opts[OPT_SOFTWARE_FALLBACK]?.toBooleanStrictOrNull() ?: false,
                compileShaders = opts[OPT_COMPILE_SHADERS]?.toBooleanStrictOrNull() ?: false,
                angleBackendRenderer = opts[OPT_ANGLE_RENDERER]?.trim()?.ifEmpty { "d3d11" } ?: "d3d11",
                preferOpenGLES31 = opts[OPT_PREFER_OPENGLES31]?.toBooleanStrictOrNull() ?: true,
                targetClassifiers = targetClassifiers.getOrElse(emptyList()),
                explicitDir = explicitDir,
                searchSystem = searchSystem
            )
            "vulkan" -> GenericUiVulkanBundler.stage(
                outDir = outDir,
                bundleMoltenVkOnApple = opts[OPT_MOLTENVK_APPLE]?.toBooleanStrictOrNull() ?: enabled,
                bundleShaderc = opts[OPT_SHADERC_ENABLED]?.toBooleanStrictOrNull() ?: enabled,
                enableValidationLayersInDebug = opts[OPT_VULKAN_VALIDATION]?.toBooleanStrictOrNull() ?: true,
                lwjglVersion = opts[OPT_LWJGL_VERSION]?.trim()?.ifEmpty { "3.4.3" } ?: "3.4.3",
                targetClassifiers = targetClassifiers.getOrElse(emptyList())
            )
            "vlc" -> GenericUiVlcBundler.stage(
                outDir = outDir,
                bundleVlcOnDesktop = enabled,
                enableVlcHdrToneMapping = opts[OPT_VLC_HDR_TONEMAPPING]?.toBooleanStrictOrNull() ?: true,
                enableVlcHardwareDecode = opts[OPT_VLC_HARDWARE_DECODE]?.toBooleanStrictOrNull() ?: true,
                explicitDir = explicitDir,
                searchSystem = searchSystem,
                targetPlatforms = targetPlatforms.getOrElse(emptySet()),
                macosExtraPlugins = sourceFiles.files.filter { it.isFile && it.name.endsWith(".dylib", ignoreCase = true) }
            )
            "daemongui" -> {
                val daemonId = opts[OPT_DAEMON_ID]?.trim()?.ifEmpty { null } ?: "daemon"
                val execName = opts[OPT_DAEMON_EXECUTABLE_NAME]?.trim()?.ifEmpty { null } ?: daemonId
                val displayName = opts[OPT_DAEMON_DISPLAY_NAME]?.trim()?.ifEmpty { null } ?: "Daemon"
                val endpoint = opts[OPT_DAEMON_IPC_ENDPOINT]?.trim()?.ifEmpty { null } ?: daemonId
                val coBundle = opts[OPT_CO_BUNDLE_DAEMON]?.toBooleanStrictOrNull() ?: true
                val autostart = opts[OPT_AUTOSTART]?.toBooleanStrictOrNull() ?: false
                val remoteEnabled = opts[OPT_ENABLE_REMOTE_BRIDGE]?.toBooleanStrictOrNull() ?: false
                val cursesEnabled = opts[OPT_ENABLE_CURSES_ATTACH]?.toBooleanStrictOrNull() ?: true
                val tray = opts[OPT_TRAY_ICON]?.trim().orEmpty()
                val sourceProj = opts[OPT_DAEMON_BINARY_PROJECT]?.trim().orEmpty()
                val assets = GenericUiDaemonGuiExtensionSpec.parseDaemonAssets(opts[OPT_DAEMON_ASSETS])
                    .map { spec ->
                        val src = File(spec.sourceRelativePath).let { f ->
                            if (f.isAbsolute) f else File(project.projectDir, f.path)
                        }
                        src to spec.distRelativePath
                    }
                val inferredWin = sourceFiles.files.any { it.name.endsWith(".exe", ignoreCase = true) } ||
                    distDirectories.files.any { it.invariantSeparatorsPath.contains("/windows/", ignoreCase = true) }
                val inferredMac = distDirectories.files.any {
                    it.invariantSeparatorsPath.contains("/mac/", ignoreCase = true) ||
                        GenericUiDaemonCoBundler.resolveMacAppBundleDir(it, true) != null
                }
                GenericUiDaemonCoBundler.stageBundle(
                    outDir = outDir,
                    execName = execName,
                    resolvedDaemonId = daemonId,
                    resolvedDisplayName = displayName,
                    resolvedEndpoint = endpoint,
                    shouldCoBundle = coBundle,
                    autostart = autostart,
                    remoteEnabled = remoteEnabled,
                    cursesEnabled = cursesEnabled,
                    tray = tray,
                    sourceProject = sourceProj,
                    sourceBinaryFiles = sourceFiles.files,
                    desktopDistDirectories = distDirectories.files,
                    daemonAssets = assets,
                    isWindowsTarget = inferredWin,
                    isMacTarget = inferredMac
                )
            }
            "generic" -> {
                outDir.mkdirs()
                if (!enabled) return
                explicitDir?.takeIf { it.isDirectory }?.let { src ->
                    GenericUiSymlinkPreservingCopy.copyDirectoryContentsPreservingSymlinks(src, outDir)
                }
                for (f in sourceFiles.files) {
                    if (f.isFile) {
                        f.copyTo(File(outDir, f.name), overwrite = true)
                    } else if (f.isDirectory) {
                        GenericUiSymlinkPreservingCopy.copyDirectoryContentsPreservingSymlinks(f, outDir)
                    }
                }
                File(outDir, "${bundleId.getOrElse("generic")}.properties").writeText(
                    opts.entries.sortedBy { it.key }.joinToString("\n") { (k, v) -> "$k=$v" } + "\n"
                )
            }
            else -> throw GradleException("Unsupported GenericUiNativeBundleTask bundleKind '$kind'.")
        }
    }

    companion object {
        const val OPT_SEARCH_SYSTEM_PATHS: String = "searchSystemPaths"
        const val OPT_ANGLE_WINDOWS: String = "angle.windows.enabled"
        const val OPT_ANGLE_APPLE: String = "angle.apple.enabled"
        const val OPT_SOFTWARE_FALLBACK: String = "angle.softwareFallback.enabled"
        const val OPT_COMPILE_SHADERS: String = "angle.compileShaders"
        const val OPT_ANGLE_RENDERER: String = "angle.backend.renderer"
        const val OPT_PREFER_OPENGLES31: String = "angle.preferOpenGLES31"
        const val OPT_MOLTENVK_APPLE: String = "vulkan.moltenvk.apple"
        const val OPT_SHADERC_ENABLED: String = "vulkan.shaderc.enabled"
        const val OPT_VULKAN_VALIDATION: String = "vulkan.validation.debug"
        const val OPT_LWJGL_VERSION: String = "vulkan.lwjgl.version"
        const val OPT_VLC_HDR_TONEMAPPING: String = "vlc.hdr.tonemapping"
        const val OPT_VLC_HARDWARE_DECODE: String = "vlc.hardware.decode"
        const val OPT_DAEMON_ID: String = "daemon.id"
        const val OPT_DAEMON_DISPLAY_NAME: String = "daemon.displayName"
        const val OPT_DAEMON_EXECUTABLE_NAME: String = "daemon.executableName"
        const val OPT_DAEMON_BINARY_PROJECT: String = "daemon.binaryProject"
        const val OPT_DAEMON_IPC_ENDPOINT: String = "daemon.ipcEndpointName"
        const val OPT_CO_BUNDLE_DAEMON: String = "daemon.coBundleDaemon"
        const val OPT_AUTOSTART: String = "daemon.autoStartOnLogin"
        const val OPT_ENABLE_REMOTE_BRIDGE: String = "daemon.enableRemoteBridge"
        const val OPT_ENABLE_CURSES_ATTACH: String = "daemon.enableCursesAttach"
        const val OPT_TRAY_ICON: String = "daemon.trayIcon"
        const val OPT_DAEMON_JVM_MAIN_CLASS: String = "daemon.jvmMainClass"
        const val OPT_DAEMON_ASSETS: String = "daemon.assets"
    }
}
