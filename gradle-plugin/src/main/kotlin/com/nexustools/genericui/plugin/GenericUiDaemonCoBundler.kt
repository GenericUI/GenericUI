package com.nexustools.genericui.plugin

import org.gradle.api.GradleException
import java.io.File
import java.util.concurrent.TimeUnit

/**
 * Companion daemon binary, asset, and metadata staging engine used for native desktop
 * co-bundling (`KNodeExternalExecutableLinkTask` output) and JVM bundle property synthesis.
 */
object GenericUiDaemonCoBundler {

    const val LAUNCH_KIND_NATIVE: String = "native"
    const val LAUNCH_KIND_JVM: String = "jvm"
    const val BUNDLE_PROPERTIES_NAME: String = "daemongui-bundle.properties"
    const val AUTOSTART_JSON_NAME: String = "daemongui-autostart.json"
    const val JVM_BUNDLE_RESOURCE_PATH: String = "META-INF/genericui/daemongui/daemongui-bundle.properties"

    internal var rpathCommandRunnerForTesting: ((List<String>) -> Pair<Int, String>)? = null

    fun stageBundle(
        outDir: File,
        execName: String,
        resolvedDaemonId: String,
        resolvedDisplayName: String,
        resolvedEndpoint: String,
        shouldCoBundle: Boolean,
        autostart: Boolean,
        remoteEnabled: Boolean,
        cursesEnabled: Boolean,
        tray: String,
        sourceProject: String,
        linkedDaemonExecutable: File? = null,
        sourceBinaryFiles: Set<File> = emptySet(),
        desktopDistDirectories: Set<File> = emptySet(),
        daemonAssets: List<Pair<File, String>> = emptyList(),
        isWindowsTarget: Boolean = false,
        isMacTarget: Boolean = false
    ) {
        outDir.mkdirs()

        val resolvedSourceExe = if (shouldCoBundle) {
            resolveLinkedExecutable(
                linkedDaemonExecutable = linkedDaemonExecutable,
                sourceBinaryFiles = sourceBinaryFiles,
                execName = execName,
                isWindowsTarget = isWindowsTarget
            )
        } else {
            null
        }

        val targetExeName = if (shouldCoBundle) {
            formatDistExecutableName(execName, isWindowsTarget)
        } else {
            ""
        }
        val executableRelativePath = if (shouldCoBundle && targetExeName.isNotEmpty()) targetExeName else ""

        val manifestProps = renderNativeBundleProperties(
            resolvedDaemonId = resolvedDaemonId,
            resolvedDisplayName = resolvedDisplayName,
            sourceProject = sourceProject,
            execName = execName,
            executableRelativePath = executableRelativePath,
            shouldCoBundle = shouldCoBundle,
            autostart = autostart,
            resolvedEndpoint = resolvedEndpoint,
            remoteEnabled = remoteEnabled,
            cursesEnabled = cursesEnabled,
            tray = tray
        )
        File(outDir, BUNDLE_PROPERTIES_NAME).writeText(manifestProps, Charsets.UTF_8)

        val autostartJson = renderAutostartJson(
            resolvedDaemonId = resolvedDaemonId,
            resolvedDisplayName = resolvedDisplayName,
            execName = execName,
            resolvedEndpoint = resolvedEndpoint,
            autostart = autostart,
            remoteEnabled = remoteEnabled,
            cursesEnabled = cursesEnabled,
            tray = tray,
            shouldCoBundle = shouldCoBundle
        )
        File(outDir, AUTOSTART_JSON_NAME).writeText(autostartJson, Charsets.UTF_8)

        for (distDir in desktopDistDirectories) {
            if (!distDir.exists() || !distDir.isDirectory) continue

            val appBundle = resolveMacAppBundleDir(distDir, isMacTarget)
            val binaryTargetDir = if (appBundle != null) {
                File(appBundle, "Contents/MacOS")
            } else {
                distDir
            }
            val metadataTargetDir = if (appBundle != null) {
                File(appBundle, "Contents/Resources")
            } else {
                distDir
            }

            if (shouldCoBundle && resolvedSourceExe != null) {
                binaryTargetDir.mkdirs()
                val dstExe = File(binaryTargetDir, targetExeName)
                resolvedSourceExe.copyTo(dstExe, overwrite = true)
                if (!isWindowsTarget) {
                    dstExe.setExecutable(true, false)
                }
                if (appBundle != null) {
                    if (isMachOBinary(dstExe)) {
                        ensureMacBinaryHasRpath(dstExe, "@executable_path/../Frameworks")
                    }
                    if (isRunningOnMacHost()) {
                        GenericUiBuildNativeSharedLibsTask.signMacBinary(dstExe)
                        GenericUiBuildNativeSharedLibsTask.signMacBinary(appBundle)
                    }
                }
            }

            metadataTargetDir.mkdirs()
            File(metadataTargetDir, BUNDLE_PROPERTIES_NAME).writeText(manifestProps, Charsets.UTF_8)
            File(metadataTargetDir, AUTOSTART_JSON_NAME).writeText(autostartJson, Charsets.UTF_8)

            if (shouldCoBundle) {
                for ((srcAssetDir, relDest) in daemonAssets) {
                    if (!srcAssetDir.exists()) {
                        throw GradleException(
                            "Configured daemonAssets source directory does not exist: '${srcAssetDir.absolutePath}'."
                        )
                    }
                    val destDir = if (relDest.isBlank()) {
                        metadataTargetDir
                    } else {
                        File(metadataTargetDir, relDest)
                    }
                    destDir.mkdirs()
                    if (srcAssetDir.isDirectory) {
                        GenericUiSymlinkPreservingCopy.copyDirectoryContentsPreservingSymlinks(
                            sourceDir = srcAssetDir,
                            targetDir = destDir,
                            sourceRoot = srcAssetDir
                        )
                    } else {
                        srcAssetDir.copyTo(File(destDir, srcAssetDir.name), overwrite = true)
                    }
                }
            }
        }
    }

    fun renderNativeBundleProperties(
        resolvedDaemonId: String,
        resolvedDisplayName: String,
        sourceProject: String,
        execName: String,
        executableRelativePath: String,
        shouldCoBundle: Boolean,
        autostart: Boolean,
        resolvedEndpoint: String,
        remoteEnabled: Boolean,
        cursesEnabled: Boolean,
        tray: String
    ): String = buildString {
        appendLine("# Generated by GenericUI GenericUiDaemonCoBundler (native)")
        appendLine("daemon.launchKind=$LAUNCH_KIND_NATIVE")
        appendLine("daemon.id=$resolvedDaemonId")
        appendLine("daemon.displayName=$resolvedDisplayName")
        appendLine("daemon.binaryProject=$sourceProject")
        appendLine("daemon.executableName=$execName")
        appendLine("daemon.executableRelativePath=${executableRelativePath.replace('\\', '/')}")
        appendLine("daemon.coBundle=$shouldCoBundle")
        appendLine("daemon.autoStartOnLogin=$autostart")
        appendLine("daemon.ipcEndpointName=$resolvedEndpoint")
        appendLine("daemon.enableRemoteBridge=$remoteEnabled")
        appendLine("daemon.enableCursesAttach=$cursesEnabled")
        appendLine("daemon.trayIcon=$tray")
    }

    fun renderJvmBundleProperties(
        resolvedDaemonId: String,
        resolvedDisplayName: String,
        sourceProject: String,
        execName: String,
        jvmMainClass: String,
        autostart: Boolean,
        resolvedEndpoint: String,
        remoteEnabled: Boolean,
        cursesEnabled: Boolean,
        tray: String
    ): String = buildString {
        appendLine("# Generated by GenericUI GenericUiDaemonCoBundler (jvm)")
        appendLine("daemon.launchKind=$LAUNCH_KIND_JVM")
        appendLine("daemon.jvmMainClass=$jvmMainClass")
        appendLine("daemon.id=$resolvedDaemonId")
        appendLine("daemon.displayName=$resolvedDisplayName")
        appendLine("daemon.binaryProject=$sourceProject")
        appendLine("daemon.executableName=$execName")
        appendLine("daemon.coBundle=true")
        appendLine("daemon.autoStartOnLogin=$autostart")
        appendLine("daemon.ipcEndpointName=$resolvedEndpoint")
        appendLine("daemon.enableRemoteBridge=$remoteEnabled")
        appendLine("daemon.enableCursesAttach=$cursesEnabled")
        appendLine("daemon.trayIcon=$tray")
    }

    fun renderAutostartJson(
        resolvedDaemonId: String,
        resolvedDisplayName: String,
        execName: String,
        resolvedEndpoint: String,
        autostart: Boolean,
        remoteEnabled: Boolean,
        cursesEnabled: Boolean,
        tray: String,
        shouldCoBundle: Boolean
    ): String = buildString {
        appendLine("{")
        appendLine("  \"daemonId\": \"${escapeJson(resolvedDaemonId)}\",")
        appendLine("  \"displayName\": \"${escapeJson(resolvedDisplayName)}\",")
        appendLine("  \"executableName\": \"${escapeJson(execName)}\",")
        appendLine("  \"ipcEndpointName\": \"${escapeJson(resolvedEndpoint)}\",")
        appendLine("  \"autoStartOnLogin\": $autostart,")
        appendLine("  \"enableRemoteBridge\": $remoteEnabled,")
        appendLine("  \"enableCursesAttach\": $cursesEnabled,")
        appendLine("  \"trayIcon\": \"${escapeJson(tray)}\",")
        appendLine("  \"coBundleDaemon\": $shouldCoBundle")
        appendLine("}")
    }

    internal fun formatDistExecutableName(execName: String, isWindowsTarget: Boolean): String {
        val clean = execName.trim().removeSuffix(".kexe").removeSuffix(".KEXE")
        return if (isWindowsTarget) {
            if (clean.endsWith(".exe", ignoreCase = true)) clean else "$clean.exe"
        } else {
            clean.removeSuffix(".exe")
        }
    }

    private fun resolveLinkedExecutable(
        linkedDaemonExecutable: File?,
        sourceBinaryFiles: Set<File>,
        execName: String,
        isWindowsTarget: Boolean
    ): File? {
        if (linkedDaemonExecutable != null) {
            if (linkedDaemonExecutable.isFile) return linkedDaemonExecutable
            if (!isWindowsTarget) {
                val kexeSibling = File(
                    linkedDaemonExecutable.parentFile,
                    "${linkedDaemonExecutable.name.removeSuffix(".kexe")}.kexe"
                )
                if (kexeSibling.isFile) return kexeSibling
            }
        }
        val allowedNames = linkedSetOf(
            execName,
            "$execName.exe",
            "$execName.kexe"
        )
        for (entry in sourceBinaryFiles) {
            if (!entry.exists()) continue
            if (entry.isFile && (entry.name in allowedNames || entry.nameWithoutExtension == execName)) {
                return entry
            }
            if (entry.isDirectory) {
                val found = entry.walkTopDown()
                    .firstOrNull { it.isFile && (it.name in allowedNames || it.nameWithoutExtension == execName) }
                if (found != null) return found
            }
        }
        return null
    }

    internal fun resolveMacAppBundleDir(distDir: File, isMacTarget: Boolean): File? {
        val existing = distDir.listFiles()?.firstOrNull { it.isDirectory && it.name.endsWith(".app") }
        if (existing != null) return existing
        return null
    }

    internal fun ensureMacBinaryHasRpath(binaryFile: File, rpath: String) {
        val runner = rpathCommandRunnerForTesting
        val existingRpaths = if (runner != null) {
            runner(listOf("otool", "-l", binaryFile.absolutePath)).second
        } else {
            try {
                val otoolProc = ProcessBuilder("otool", "-l", binaryFile.absolutePath)
                    .redirectErrorStream(true)
                    .start()
                val text = otoolProc.inputStream.bufferedReader(Charsets.UTF_8).readText()
                otoolProc.waitFor(5, TimeUnit.SECONDS)
                text
            } catch (_: Throwable) {
                ""
            }
        }
        if (existingRpaths.contains(rpath)) return

        if (runner != null) {
            runner(listOf("install_name_tool", "-add_rpath", rpath, binaryFile.absolutePath))
            return
        }
        if (!isRunningOnMacHost()) return
        val proc = ProcessBuilder("install_name_tool", "-add_rpath", rpath, binaryFile.absolutePath)
            .redirectErrorStream(true)
            .start()
        val out = proc.inputStream.bufferedReader(Charsets.UTF_8).readText()
        val exit = proc.waitFor()
        if (exit != 0) {
            throw GradleException("install_name_tool -add_rpath failed ($exit) for ${binaryFile.absolutePath}: ${out.trim()}")
        }
    }

    private fun isMachOBinary(file: File): Boolean {
        if (!file.isFile || file.length() < 4L) return false
        val magic = ByteArray(4)
        file.inputStream().use { input ->
            if (input.read(magic) != 4) return false
        }
        val b0 = magic[0].toInt() and 0xFF
        val b1 = magic[1].toInt() and 0xFF
        val b2 = magic[2].toInt() and 0xFF
        val b3 = magic[3].toInt() and 0xFF
        val be = (b0 shl 24) or (b1 shl 16) or (b2 shl 8) or b3
        val le = (b3 shl 24) or (b2 shl 16) or (b1 shl 8) or b0
        return be == 0xFEEDFACE.toInt() ||
            be == 0xFEEDFACF.toInt() ||
            be == 0xCAFEBABE.toInt() ||
            le == 0xFEEDFACE.toInt() ||
            le == 0xFEEDFACF.toInt() ||
            le == 0xCAFEBABE.toInt()
    }

    private fun isRunningOnMacHost(): Boolean {
        val os = System.getProperty("os.name").orEmpty().lowercase()
        return os.contains("mac") || os.contains("darwin")
    }

    private fun escapeJson(value: String): String = buildString(value.length) {
        for (ch in value) {
            when (ch) {
                '\\' -> append("\\\\")
                '"' -> append("\\\"")
                '\n' -> append("\\n")
                '\r' -> append("\\r")
                '\t' -> append("\\t")
                else -> append(ch)
            }
        }
    }
}
