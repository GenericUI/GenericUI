package com.nexustools.genericui.plugin

import org.gradle.api.GradleException
import java.io.File
import java.nio.file.Files
import java.nio.file.LinkOption
import java.nio.file.Paths

/**
 * Parameterizable LibVLC native runtime & Opus-fix C plugin compilation engine invoked by
 * [GenericUiNativeBundleTask] (`bundleKind = "vlc"`).
 */
object GenericUiVlcBundler {

    internal var konanDepsDirOverrideForTesting: File? = null
    internal var hostOsOverrideForTesting: String? = null
    internal var hostArchOverrideForTesting: String? = null
    internal var envOverrideForTesting: ((String) -> String?)? = null
    internal var compileCProcessRunnerForTesting: ((List<String>, File) -> Boolean)? = null

    private fun effectiveEnv(name: String): String? =
        envOverrideForTesting?.invoke(name) ?: System.getenv(name)

    private fun effectiveOsName(): String =
        hostOsOverrideForTesting ?: System.getProperty("os.name").orEmpty()

    private fun effectiveOsArch(): String =
        hostArchOverrideForTesting ?: System.getProperty("os.arch").orEmpty()

    private val ESSENTIAL_VLC_PLUGIN_SUBDIRS: Set<String> = setOf(
        "access",
        "audio_filter",
        "audio_mixer",
        "audio_output",
        "chroma",
        "codec",
        "d3d11",
        "d3d9",
        "demux",
        "direct3d",
        "direct3d11",
        "direct3d9",
        "gl",
        "hw",
        "logger",
        "misc",
        "opengl",
        "packetizer",
        "spu",
        "stream_extractor",
        "stream_filter",
        "text_renderer",
        "vaapi",
        "vdpau",
        "video_chroma",
        "video_filter",
        "video_output",
        "video_splitter",
        "vout",
        "vulkan",
        "win32"
    )

    private val VIDEO_OUTPUT_PLUGIN_SUBDIR_TOKENS: List<String> = listOf(
        "video_output",
        "vout",
        "d3d11",
        "d3d9",
        "direct3d",
        "opengl",
        "chroma"
    )

    private val VIDEO_OUTPUT_PLUGIN_FILE_TOKENS: List<String> = listOf(
        "vout",
        "d3d11",
        "d3d9",
        "direct3d",
        "opengl",
        "glwin32",
        "glinterop",
        "libgl_",
        "libgl.",
        "wgl",
        "wingdi",
        "vmem",
        "drawable",
        "chroma",
        "swscale",
        "yuv",
        "caopengllayer",
        "xcb_glx",
        "xcb_x11",
        "egl",
        "vulkan"
    )

    private val EXCLUDED_HEAVY_VLC_PLUGIN_STEMS: Set<String> = setOf(
        "libvnc_plugin",
        "libaccess_srt_plugin",
        "libaccess_output_srt_plugin",
        "librist_plugin",
        "libaccess_output_rist_plugin",
        "libdcp_plugin",
        "liblibbluray_plugin",
        "libx264_plugin",
        "libx26410b_plugin",
        "libx265_plugin",
        "libcaca_plugin",
        "libschroedinger_plugin",
        "libsdl_image_plugin",
        "libzvbi_plugin",
        "libmacosx_plugin",
        "libqt_plugin",
        "libskins2_plugin"
    )

    fun isUpToDate(
        outDir: File,
        bundleVlcOnDesktop: Boolean,
        explicitDir: File?,
        searchSystem: Boolean,
        explicitTargets: Set<String>
    ): Boolean {
        val basePropsValid = File(outDir, "vlc-runtime.properties").isFile
        if (!bundleVlcOnDesktop) {
            return basePropsValid
        }
        val requested = resolveRequestedPlatforms(explicitTargets)
        val winDir = if ("windows" in requested) File(outDir, "windows") else null
        val macDir = if ("macos" in requested) File(outDir, "macos") else null
        val linuxDir = if ("linux" in requested) File(outDir, "linux") else null

        val winValid = winDir == null || (
            File(winDir, "libvlc.dll").isFile &&
                File(winDir, "libvlccore.dll").isFile &&
                (!canCompileWindowsOpusFixDll() || (
                    File(winDir, "plugins/codec/${GenericUiVlcOpusFixPluginSource.PLUGIN_STEM}.dll").isFile &&
                        File(winDir, "opus_fix_plugins/${GenericUiVlcOpusFixPluginSource.PLUGIN_STEM}.dll").isFile
                    ))
            )
        val macValid = macDir == null || (
            Files.isRegularFile(File(macDir, "libvlc.5.dylib").toPath(), LinkOption.NOFOLLOW_LINKS) &&
                File(macDir, "libvlc.dylib").exists() &&
                Files.isRegularFile(File(macDir, "libvlccore.9.dylib").toPath(), LinkOption.NOFOLLOW_LINKS) &&
                File(macDir, "libvlccore.dylib").exists() &&
                (!isMacHost() || (
                    File(macDir, "plugins/${GenericUiVlcOpusFixPluginSource.PLUGIN_STEM}.dylib").isFile &&
                        File(macDir, "opus_fix_plugins/${GenericUiVlcOpusFixPluginSource.PLUGIN_STEM}.dylib").isFile
                    ))
            )
        val linuxValid = linuxDir == null || (
            File(linuxDir, "libvlc.so.5").isFile &&
                File(linuxDir, "libvlc.so").exists() &&
                File(linuxDir, "libvlccore.so.9").isFile &&
                File(linuxDir, "libvlccore.so").exists() &&
                expectedLinuxOpusFixPluginNames().all { pluginName ->
                    File(linuxDir, "plugins/codec/$pluginName").isFile &&
                        File(linuxDir, "opus_fix_plugins/$pluginName").isFile
                }
            )
        val hasAtLeastOneHostDir = requested.all { p ->
            when (p) {
                "windows" -> findWindowsVlcDirectory(explicitDir, searchSystem) != null
                "macos" -> findMacosVlcDirectory(explicitDir, searchSystem) != null
                "linux" -> findLinuxVlcDirectory(explicitDir, searchSystem) != null
                else -> false
            }
        }
        return basePropsValid && hasAtLeastOneHostDir && winValid && macValid && linuxValid
    }

    fun resolveRequestedPlatforms(explicitTargets: Set<String>): Set<String> {
        val cleaned = explicitTargets.map { it.trim().lowercase() }.filter { it.isNotEmpty() }.toSet()
        if (cleaned.isNotEmpty()) {
            return cleaned
        }
        return buildSet {
            when {
                isWindowsHost() -> add("windows")
                isMacHost() -> add("macos")
                isLinuxHost() -> add("linux")
            }
        }
    }

    fun stage(
        outDir: File,
        bundleVlcOnDesktop: Boolean,
        enableVlcHdrToneMapping: Boolean,
        enableVlcHardwareDecode: Boolean,
        explicitDir: File? = null,
        searchSystem: Boolean = true,
        targetPlatforms: Set<String> = emptySet()
    ) {
        outDir.mkdirs()

        val manifestFile = File(outDir, "vlc-runtime.properties")
        manifestFile.writeText(
            buildString {
                appendLine("# Generated by GenericUI Gradle Plugin - LibVLC Desktop Runtime")
                appendLine("vlc.desktop.enabled=$bundleVlcOnDesktop")
                appendLine("vlc.hdr.tonemapping=$enableVlcHdrToneMapping")
                appendLine("vlc.hardware.decode=$enableVlcHardwareDecode")
                appendLine("vlc.windows.libraries=libvlccore.dll,libvlc.dll")
                appendLine("vlc.macos.libraries=libvlccore.9.dylib,libvlc.5.dylib")
                appendLine("vlc.linux.libraries=libvlccore.so.9,libvlc.so.5")
            }
        )

        if (!bundleVlcOnDesktop) {
            return
        }

        val explicitTargets = targetPlatforms
            .map { it.trim().lowercase() }
            .filter { it.isNotEmpty() }
            .toSet()

        if (explicitTargets.isNotEmpty()) {
            for (platform in explicitTargets) {
                when (platform) {
                    "windows" -> stageWindowsVlc(File(outDir, "windows"), explicitDir, searchSystem)
                    "macos" -> stageMacosVlc(File(outDir, "macos"), explicitDir, searchSystem)
                    "linux" -> stageLinuxVlc(File(outDir, "linux"), explicitDir, searchSystem)
                    else -> throw GradleException(
                        "Unsupported LibVLC target platform '$platform'. Expected one of: windows, macos, linux."
                    )
                }
            }
            return
        }

        var stagedAny = false
        if (isWindowsHost() || findWindowsVlcDirectory(explicitDir, searchSystem = false) != null) {
            stageWindowsVlc(File(outDir, "windows"), explicitDir, searchSystem)
            stagedAny = true
        }
        if (isMacHost() || findMacosVlcDirectory(explicitDir, searchSystem = false) != null) {
            stageMacosVlc(File(outDir, "macos"), explicitDir, searchSystem)
            stagedAny = true
        }
        if (isLinuxHost() || findLinuxVlcDirectory(explicitDir, searchSystem = false) != null) {
            stageLinuxVlc(File(outDir, "linux"), explicitDir, searchSystem)
            stagedAny = true
        }
        if (!stagedAny) {
            throw GradleException(
                "Real LibVLC native libraries were not found for the current host OS " +
                    "('${System.getProperty("os.name").orEmpty()}'). " +
                    "Install VLC or set GENERICUI_VLC_DIR / VLC_PATH / sourceDirectory, " +
                    "or set bundleVlcOnDesktop = false."
            )
        }
    }

    internal fun stageWindowsVlc(
        winOutDir: File,
        explicitDir: File?,
        searchSystem: Boolean
    ) {
        val candidates = windowsVlcCandidates(explicitDir, searchSystem)
        val hostVlcDir = candidates.firstOrNull { dir ->
            dir.isDirectory &&
                File(dir, "libvlc.dll").isFile &&
                File(dir, "libvlccore.dll").isFile
        } ?: throw missingLibVlcException(
            platformLabel = "Windows",
            expectedFiles = "libvlc.dll and libvlccore.dll",
            searchedDirs = candidates
        )

        winOutDir.mkdirs()
        val dstLibVlc = File(winOutDir, "libvlc.dll")
        val dstLibVlcCore = File(winOutDir, "libvlccore.dll")
        val dstPluginsDir = File(winOutDir, "plugins")

        val srcLibVlc = File(hostVlcDir, "libvlc.dll")
        val srcLibVlcCore = File(hostVlcDir, "libvlccore.dll")
        copyFileIfChanged(srcLibVlc, dstLibVlc)
        copyFileIfChanged(srcLibVlcCore, dstLibVlcCore)

        val srcPluginsDir = File(hostVlcDir, "plugins")
        if (srcPluginsDir.isDirectory) {
            copyVlcPluginsFiltered(srcPluginsDir, dstPluginsDir)
        } else {
            dstPluginsDir.mkdirs()
        }
        stageWindowsOpusFixPlugin(winOutDir)
    }

    internal fun stageMacosVlc(
        macOutDir: File,
        explicitDir: File?,
        searchSystem: Boolean
    ) {
        val candidateLibDirs = macosVlcCandidates(explicitDir, searchSystem)
        val foundLibDir = candidateLibDirs.firstOrNull { dir ->
            dir.isDirectory &&
                (File(dir, "libvlc.5.dylib").isFile || File(dir, "libvlc.dylib").isFile) &&
                (File(dir, "libvlccore.9.dylib").isFile || File(dir, "libvlccore.dylib").isFile)
        } ?: throw missingLibVlcException(
            platformLabel = "macOS",
            expectedFiles = "libvlc.5.dylib (or libvlc.dylib) and libvlccore.9.dylib (or libvlccore.dylib)",
            searchedDirs = candidateLibDirs
        )

        macOutDir.mkdirs()
        val dstLibVlc = File(macOutDir, "libvlc.5.dylib")
        val dstLibVlcUnversioned = File(macOutDir, "libvlc.dylib")
        val dstLibVlcCore = File(macOutDir, "libvlccore.9.dylib")
        val dstLibVlcCoreUnversioned = File(macOutDir, "libvlccore.dylib")
        val dstPluginsDir = File(macOutDir, "plugins")

        val srcVlc = File(foundLibDir, "libvlc.5.dylib").takeIf { it.isFile } ?: File(foundLibDir, "libvlc.dylib")
        val srcCore = File(foundLibDir, "libvlccore.9.dylib").takeIf { it.isFile } ?: File(foundLibDir, "libvlccore.dylib")
        copyFileIfChanged(srcVlc, dstLibVlc)
        createOrUpdateSymlinkOrCopy(dstLibVlcUnversioned, "libvlc.5.dylib", srcVlc)
        copyFileIfChanged(srcCore, dstLibVlcCore)
        createOrUpdateSymlinkOrCopy(dstLibVlcCoreUnversioned, "libvlccore.9.dylib", srcCore)
        val srcPlugins = listOfNotNull(
            foundLibDir.parentFile?.let { File(it, "plugins") },
            File(foundLibDir, "vlc/plugins"),
            File(foundLibDir, "plugins")
        ).firstOrNull { it.isDirectory }
        if (srcPlugins != null) {
            copyVlcPluginsFiltered(srcPlugins, dstPluginsDir)
        } else {
            dstPluginsDir.mkdirs()
        }
        stageMacosOpusFixPlugin(macOutDir)
    }

    internal fun stageLinuxVlc(
        linuxOutDir: File,
        explicitDir: File?,
        searchSystem: Boolean
    ) {
        val candidateLibDirs = linuxVlcCandidates(explicitDir, searchSystem)
        val foundLibDir = candidateLibDirs.firstOrNull { dir ->
            dir.isDirectory &&
                (File(dir, "libvlc.so.5").isFile || File(dir, "libvlc.so").isFile) &&
                (File(dir, "libvlccore.so.9").isFile || File(dir, "libvlccore.so").isFile)
        } ?: throw missingLibVlcException(
            platformLabel = "Linux",
            expectedFiles = "libvlc.so.5 (or libvlc.so) and libvlccore.so.9 (or libvlccore.so)",
            searchedDirs = candidateLibDirs
        )

        linuxOutDir.mkdirs()
        val dstLibVlc = File(linuxOutDir, "libvlc.so.5")
        val dstLibVlcUnversioned = File(linuxOutDir, "libvlc.so")
        val dstLibVlcCore = File(linuxOutDir, "libvlccore.so.9")
        val dstLibVlcCoreUnversioned = File(linuxOutDir, "libvlccore.so")
        val dstPluginsDir = File(linuxOutDir, "plugins")

        val srcVlc = File(foundLibDir, "libvlc.so.5").takeIf { it.isFile } ?: File(foundLibDir, "libvlc.so")
        val srcCore = File(foundLibDir, "libvlccore.so.9").takeIf { it.isFile } ?: File(foundLibDir, "libvlccore.so")
        copyFileIfChanged(srcVlc, dstLibVlc)
        createOrUpdateSymlinkOrCopy(dstLibVlcUnversioned, "libvlc.so.5", srcVlc)
        copyFileIfChanged(srcCore, dstLibVlcCore)
        createOrUpdateSymlinkOrCopy(dstLibVlcCoreUnversioned, "libvlccore.so.9", srcCore)
        val srcPlugins = listOfNotNull(
            File(foundLibDir, "vlc/plugins"),
            File(foundLibDir, "plugins"),
            foundLibDir.parentFile?.let { File(it, "plugins") }
        ).firstOrNull { it.isDirectory }
        if (srcPlugins != null) {
            copyVlcPluginsFiltered(srcPlugins, dstPluginsDir)
        } else {
            dstPluginsDir.mkdirs()
        }
        stageLinuxOpusFixPlugins(linuxOutDir)
    }

    private fun isEssentialVlcPluginSubdir(dirName: String): Boolean {
        val lower = dirName.lowercase()
        return lower in ESSENTIAL_VLC_PLUGIN_SUBDIRS ||
            VIDEO_OUTPUT_PLUGIN_SUBDIR_TOKENS.any { token -> token in lower }
    }

    private fun isVideoOutputOrChromaPluginFile(file: File): Boolean {
        val lower = file.name.lowercase()
        return VIDEO_OUTPUT_PLUGIN_FILE_TOKENS.any { token -> token in lower }
    }

    private fun isVlcSharedLibraryFileName(fileName: String): Boolean {
        val lower = fileName.lowercase()
        return lower.endsWith(".dylib") ||
            lower.endsWith(".so") ||
            ".so." in lower ||
            lower.endsWith(".dll")
    }

    private fun isExcludedVlcPluginFile(file: File): Boolean {
        val lower = file.name.lowercase()
        if (lower.endsWith(".jar")) return true
        if (isVideoOutputOrChromaPluginFile(file)) return false
        val stem = lower.substringBefore('.')
        return stem in EXCLUDED_HEAVY_VLC_PLUGIN_STEMS
    }

    private fun windowsVlcCandidates(explicitDir: File? = null, searchSystem: Boolean = true): List<File> =
        buildList {
            explicitDir?.let {
                add(it)
                add(File(it, "windows"))
            }
            effectiveEnv("GENERICUI_VLC_DIR")?.trim()?.takeIf { it.isNotEmpty() }?.let {
                add(File(it))
                add(File(it, "windows"))
            }
            effectiveEnv("VLC_PATH")?.trim()?.takeIf { it.isNotEmpty() }?.let {
                add(File(it))
                add(File(it, "windows"))
            }
            if (searchSystem) {
                add(File("C:\\Program Files\\VideoLAN\\VLC"))
                add(File("C:\\Program Files (x86)\\VideoLAN\\VLC"))
                val pathEnv = effectiveEnv("PATH").orEmpty()
                for (entry in pathEnv.split(File.pathSeparator)) {
                    if (entry.isNotBlank()) {
                        add(File(entry.trim()))
                    }
                }
            }
        }

    private fun macosVlcCandidates(explicitDir: File? = null, searchSystem: Boolean = true): List<File> =
        buildList {
            explicitDir?.let {
                add(it)
                add(File(it, "lib"))
                add(File(it, "macos"))
                add(File(it, "macos/lib"))
            }
            effectiveEnv("GENERICUI_VLC_DIR")?.trim()?.takeIf { it.isNotEmpty() }?.let {
                add(File(it))
                add(File(it, "lib"))
                add(File(it, "macos"))
                add(File(it, "macos/lib"))
            }
            effectiveEnv("VLC_PATH")?.trim()?.takeIf { it.isNotEmpty() }?.let {
                add(File(it))
                add(File(it, "lib"))
                add(File(it, "macos"))
                add(File(it, "macos/lib"))
            }
            if (searchSystem) {
                add(File("/Applications/VLC.app/Contents/MacOS/lib"))
                add(File("/opt/homebrew/lib"))
                add(File("/usr/local/lib"))
            }
        }

    private fun linuxVlcCandidates(explicitDir: File? = null, searchSystem: Boolean = true): List<File> =
        buildList {
            explicitDir?.let {
                add(it)
                add(File(it, "lib"))
                add(File(it, "linux"))
                add(File(it, "linux/lib"))
            }
            effectiveEnv("GENERICUI_VLC_DIR")?.trim()?.takeIf { it.isNotEmpty() }?.let {
                add(File(it))
                add(File(it, "lib"))
                add(File(it, "linux"))
                add(File(it, "linux/lib"))
            }
            effectiveEnv("VLC_PATH")?.trim()?.takeIf { it.isNotEmpty() }?.let {
                add(File(it))
                add(File(it, "lib"))
                add(File(it, "linux"))
                add(File(it, "linux/lib"))
            }
            if (searchSystem) {
                add(File("/usr/lib/x86_64-linux-gnu"))
                add(File("/usr/lib/aarch64-linux-gnu"))
                add(File("/usr/lib64"))
                add(File("/usr/lib"))
            }
        }

    fun findWindowsVlcDirectory(explicitDir: File? = null, searchSystem: Boolean = true): File? =
        windowsVlcCandidates(explicitDir, searchSystem).firstOrNull { dir ->
            dir.isDirectory &&
                File(dir, "libvlc.dll").isFile &&
                File(dir, "libvlccore.dll").isFile
        }

    fun findMacosVlcDirectory(explicitDir: File? = null, searchSystem: Boolean = true): File? =
        macosVlcCandidates(explicitDir, searchSystem).firstOrNull { dir ->
            dir.isDirectory &&
                (File(dir, "libvlc.5.dylib").isFile || File(dir, "libvlc.dylib").isFile) &&
                (File(dir, "libvlccore.9.dylib").isFile || File(dir, "libvlccore.dylib").isFile)
        }

    fun findLinuxVlcDirectory(explicitDir: File? = null, searchSystem: Boolean = true): File? =
        linuxVlcCandidates(explicitDir, searchSystem).firstOrNull { dir ->
            dir.isDirectory &&
                (File(dir, "libvlc.so.5").isFile || File(dir, "libvlc.so").isFile) &&
                (File(dir, "libvlccore.so.9").isFile || File(dir, "libvlccore.so").isFile)
        }

    private fun missingLibVlcException(
        platformLabel: String,
        expectedFiles: String,
        searchedDirs: List<File>
    ): GradleException {
        val searched = if (searchedDirs.isEmpty()) {
            "<none>"
        } else {
            searchedDirs.joinToString(", ") { it.absolutePath }
        }
        return GradleException(
            "Real LibVLC native libraries for $platformLabel ($expectedFiles) were not found. " +
                "Searched: $searched. " +
                "Install VLC or supply real LibVLC binaries via GENERICUI_VLC_DIR, VLC_PATH, or " +
                "sourceDirectory, or disable desktop LibVLC bundling with bundleVlcOnDesktop = false."
        )
    }

    private fun copyFileIfChanged(src: File, dst: File) {
        if (!src.isFile) return
        if (Files.isSymbolicLink(dst.toPath())) {
            Files.deleteIfExists(dst.toPath())
        }
        if (dst.isFile && dst.length() == src.length()) return
        dst.parentFile?.mkdirs()
        src.copyTo(dst, overwrite = true)
    }

    private fun createOrUpdateSymlinkOrCopy(dstLink: File, targetFileName: String, fallbackSrc: File) {
        GenericUiSymlinkPreservingCopy.createOrUpdateSymlinkOrFallback(
            dstLink = dstLink,
            targetPath = Paths.get(targetFileName)
        ) {
            copyFileIfChanged(fallbackSrc, dstLink)
        }
    }

    internal fun copyVlcPluginsFiltered(srcPluginsDir: File, dstPluginsDir: File) {
        dstPluginsDir.mkdirs()
        val pluginsDat = File(srcPluginsDir, "plugins.dat")
        if (Files.exists(pluginsDat.toPath(), LinkOption.NOFOLLOW_LINKS)) {
            GenericUiSymlinkPreservingCopy.copyEntryPreservingSymlinks(
                src = pluginsDat,
                dst = File(dstPluginsDir, "plugins.dat"),
                sourceRoot = srcPluginsDir
            )
        }
        val sortedEntries = srcPluginsDir.listFiles()?.sortedWith(
            compareBy<File> { if (Files.isSymbolicLink(it.toPath())) 1 else 0 }
                .thenBy { it.name }
        ).orEmpty()
        sortedEntries.forEach { entry ->
            val entryPath = entry.toPath()
            val isRealDir = Files.isDirectory(entryPath, LinkOption.NOFOLLOW_LINKS)
            val isDirEntry = isRealDir || (Files.isSymbolicLink(entryPath) && entry.isDirectory)
            if (!isDirEntry && (Files.isSymbolicLink(entryPath) || entry.isFile)) {
                if (!isVlcSharedLibraryFileName(entry.name)) return@forEach
                if (isExcludedVlcPluginFile(entry)) return@forEach
                if (GenericUiMultiplatformConfigurator.isExcludedStaticCoreLibrary(entry)) return@forEach
                GenericUiSymlinkPreservingCopy.copyEntryPreservingSymlinks(
                    src = entry,
                    dst = File(dstPluginsDir, entry.name),
                    sourceRoot = srcPluginsDir
                )
            } else if (isDirEntry && isEssentialVlcPluginSubdir(entry.name)) {
                copyEssentialPluginSubdir(
                    srcSubDir = entry,
                    dstSubDir = File(dstPluginsDir, entry.name),
                    pluginsRoot = srcPluginsDir
                )
            }
        }
    }

    private fun copyEssentialPluginSubdir(
        srcSubDir: File,
        dstSubDir: File,
        pluginsRoot: File
    ) {
        dstSubDir.mkdirs()
        val sortedSubEntries = srcSubDir.listFiles()?.sortedWith(
            compareBy<File> { if (Files.isSymbolicLink(it.toPath())) 1 else 0 }
                .thenBy { it.name }
        ).orEmpty()
        sortedSubEntries.forEach { file ->
            val filePath = file.toPath()
            val isNestedDir = Files.isDirectory(filePath, LinkOption.NOFOLLOW_LINKS) ||
                (Files.isSymbolicLink(filePath) && file.isDirectory)
            if (isNestedDir) {
                copyEssentialPluginSubdir(
                    srcSubDir = file,
                    dstSubDir = File(dstSubDir, file.name),
                    pluginsRoot = pluginsRoot
                )
                return@forEach
            }
            if (!Files.isSymbolicLink(filePath) && !file.isFile) return@forEach
            if (isExcludedVlcPluginFile(file)) return@forEach
            if (GenericUiMultiplatformConfigurator.isExcludedStaticCoreLibrary(file)) return@forEach
            GenericUiSymlinkPreservingCopy.copyEntryPreservingSymlinks(
                src = file,
                dst = File(dstSubDir, file.name),
                sourceRoot = pluginsRoot
            )
        }
    }

    private fun findMinGwGccExecutable(): File? {
        val konanDeps = findKonanDependenciesDir()
        if (konanDeps != null && konanDeps.isDirectory) {
            val mingwDirs = konanDeps.listFiles { f ->
                f.isDirectory && f.name.startsWith("msys2-mingw-w64-x86_64")
            }?.sortedByDescending { it.name }.orEmpty()
            for (dir in mingwDirs) {
                val gcc = File(dir, "bin/gcc.exe")
                if (gcc.isFile) return gcc
            }
        }
        val pathEnv = effectiveEnv("PATH").orEmpty()
        for (entry in pathEnv.split(File.pathSeparator)) {
            if (entry.isBlank()) continue
            for (name in listOf("x86_64-w64-mingw32-gcc.exe", "x86_64-w64-mingw32-gcc", "gcc.exe")) {
                val candidate = File(entry.trim(), name)
                if (candidate.isFile) return candidate
            }
        }
        return null
    }

    private fun isWindowsHost(): Boolean =
        effectiveOsName().lowercase().contains("win")

    private fun isMacHost(): Boolean =
        effectiveOsName().lowercase().let {
            it.contains("mac") || it.contains("darwin")
        }

    private fun isLinuxHost(): Boolean =
        effectiveOsName().lowercase().contains("linux")

    private fun findRunnableOnPath(vararg names: String): File? {
        val pathEnv = effectiveEnv("PATH").orEmpty()
        for (entry in pathEnv.split(File.pathSeparator)) {
            val trimmed = entry.trim()
            if (trimmed.isEmpty()) continue
            for (name in names) {
                val candidate = File(trimmed, name)
                if (candidate.isFile && candidate.canExecute()) {
                    return candidate
                }
            }
        }
        return null
    }

    private fun findKonanDependenciesDir(): File? {
        konanDepsDirOverrideForTesting?.let { return it.takeIf { d -> d.isDirectory } }
        val userHome = System.getProperty("user.home").orEmpty()
        return File(userHome, ".konan/dependencies").takeIf { it.isDirectory }
    }

    private fun findKonanLlvmClangExecutable(): File? {
        val deps = findKonanDependenciesDir() ?: return null
        val exeName = if (isWindowsHost()) "clang.exe" else "clang"
        val llvmDirs = deps.listFiles { f ->
            f.isDirectory && f.name.startsWith("llvm-")
        }?.sortedByDescending { it.name }.orEmpty()
        for (dir in llvmDirs) {
            val clang = File(dir, "bin/$exeName")
            if (clang.isFile && clang.canExecute()) return clang
        }
        return null
    }

    private fun findKonanMinGwSysrootDir(): File? {
        val deps = findKonanDependenciesDir() ?: return null
        return deps.listFiles { f ->
            f.isDirectory &&
                f.name.startsWith("msys2-mingw-w64-x86_64") &&
                File(f, "x86_64-w64-mingw32/include").isDirectory &&
                File(f, "x86_64-w64-mingw32/lib").isDirectory
        }?.sortedByDescending { it.name }?.firstOrNull()
    }

    private fun findKonanLinuxGccToolchainDir(archPrefix: String): File? {
        val deps = findKonanDependenciesDir() ?: return null
        return deps.listFiles { f ->
            f.isDirectory &&
                f.name.startsWith("$archPrefix-unknown-linux-gnu-gcc") &&
                File(f, "$archPrefix-unknown-linux-gnu/sysroot/usr/include").isDirectory
        }?.sortedByDescending { it.name }?.firstOrNull()
    }

    private fun findRunnableMinGwGcc(): File? {
        if (isWindowsHost()) {
            return findMinGwGccExecutable()
        }
        return findRunnableOnPath("x86_64-w64-mingw32-gcc")
    }

    private fun findRunnableHostLinuxCompiler(): File? {
        if (!isLinuxHost()) return null
        return listOf("/usr/bin/gcc", "/usr/local/bin/gcc", "/usr/bin/clang", "/usr/local/bin/clang")
            .map(::File)
            .firstOrNull { it.isFile && it.canExecute() }
            ?: findRunnableOnPath("gcc", "clang")
    }

    internal fun canCompileWindowsOpusFixDll(): Boolean =
        findRunnableMinGwGcc() != null ||
            (findKonanLlvmClangExecutable() != null && findKonanMinGwSysrootDir() != null)

    internal fun expectedLinuxOpusFixPluginNames(): List<String> {
        val clang = findKonanLlvmClangExecutable()
        val hasX64Sysroot = clang != null && findKonanLinuxGccToolchainDir("x86_64") != null
        val hasArm64Sysroot = clang != null && findKonanLinuxGccToolchainDir("aarch64") != null
        val hostLinuxCompiler = findRunnableHostLinuxCompiler()
        val hostArch = effectiveOsArch().lowercase()
        val names = mutableListOf<String>()
        if (hasX64Sysroot || (hostLinuxCompiler != null && (hostArch.contains("amd64") || hostArch.contains("x86_64")))) {
            names.add("libgenericui_opus_fix_x64_plugin.so")
        }
        if (hasArm64Sysroot || (hostLinuxCompiler != null && (hostArch.contains("aarch64") || hostArch.contains("arm64")))) {
            names.add("libgenericui_opus_fix_arm64_plugin.so")
        }
        return names
    }

    private fun compileCWithProcess(
        command: List<String>,
        targetFile: File,
        extraPathDir: File? = null
    ): Boolean {
        targetFile.parentFile?.mkdirs()
        GenericUiSymlinkPreservingCopy.deletePathNoFollow(targetFile.toPath())
        val ok = try {
            val overrideRunner = compileCProcessRunnerForTesting
            if (overrideRunner != null) {
                overrideRunner(command, targetFile) && targetFile.isFile && targetFile.length() > 0L
            } else {
                val pb = ProcessBuilder(command).redirectErrorStream(true)
                if (extraPathDir != null) {
                    pb.environment()["PATH"] = "${extraPathDir.absolutePath}${File.pathSeparator}${System.getenv("PATH").orEmpty()}"
                }
                val proc = pb.start()
                proc.inputStream.bufferedReader(Charsets.UTF_8).readText()
                proc.waitFor() == 0 && targetFile.isFile && targetFile.length() > 0L
            }
        } catch (_: Throwable) {
            false
        }
        if (!ok) {
            try {
                targetFile.delete()
            } catch (_: Throwable) {
                // Ignore temp file cleanup error.
            }
        }
        return ok
    }

    private fun publishOpusFixPluginCopies(
        compiledSource: File,
        vararg destinationFiles: File
    ) {
        for (dest in destinationFiles) {
            dest.parentFile?.mkdirs()
            GenericUiSymlinkPreservingCopy.copyRegularFileNoFollowDst(
                src = compiledSource,
                dst = dest,
                setExecutableOnBinaries = true
            )
        }
    }

    private fun stageMacosOpusFixPlugin(macOutDir: File) {
        if (!isMacHost()) return
        val pluginFileName = "${GenericUiVlcOpusFixPluginSource.PLUGIN_STEM}.dylib"
        val dstPluginsFile = File(macOutDir, "plugins/$pluginFileName")
        val dstStandaloneFile = File(macOutDir, "opus_fix_plugins/$pluginFileName")
        val srcFile = File(macOutDir, ".genericui_opus_fix.c")
        val tmpOut = File(macOutDir, ".${pluginFileName}.tmp")
        srcFile.writeText(GenericUiVlcOpusFixPluginSource.C_SOURCE, Charsets.UTF_8)
        try {
            val clang = File("/usr/bin/xcrun").takeIf { it.isFile }?.let { "xcrun" }
            val baseArgs = if (clang != null) {
                listOf("xcrun", "clang")
            } else {
                listOfNotNull(findKonanLlvmClangExecutable()?.absolutePath ?: findRunnableOnPath("clang")?.absolutePath)
            }
            if (baseArgs.isEmpty()) return

            val universalArgs = baseArgs + listOf(
                "-arch", "arm64", "-arch", "x86_64",
                "-dynamiclib", "-O2", "-std=c11",
                "-install_name", "@rpath/$pluginFileName",
                srcFile.absolutePath, "-o", tmpOut.absolutePath
            )
            val hostArch = effectiveOsArch().lowercase().let {
                if (it.contains("aarch64") || it.contains("arm64")) "arm64" else "x86_64"
            }
            val singleArchArgs = baseArgs + listOf(
                "-arch", hostArch,
                "-dynamiclib", "-O2", "-std=c11",
                "-install_name", "@rpath/$pluginFileName",
                srcFile.absolutePath, "-o", tmpOut.absolutePath
            )
            if (compileCWithProcess(universalArgs, tmpOut) || compileCWithProcess(singleArchArgs, tmpOut)) {
                publishOpusFixPluginCopies(tmpOut, dstPluginsFile, dstStandaloneFile)
            }
        } finally {
            tmpOut.delete()
            srcFile.delete()
        }
    }

    private fun stageWindowsOpusFixPlugin(winOutDir: File) {
        val pluginFileName = "${GenericUiVlcOpusFixPluginSource.PLUGIN_STEM}.dll"
        val dstCodecFile = File(winOutDir, "plugins/codec/$pluginFileName")
        val dstStandaloneFile = File(winOutDir, "opus_fix_plugins/$pluginFileName")
        val srcFile = File(winOutDir, ".genericui_opus_fix.c")
        val tmpOut = File(winOutDir, ".${pluginFileName}.tmp")
        srcFile.writeText(GenericUiVlcOpusFixPluginSource.C_SOURCE, Charsets.UTF_8)
        try {
            var compiled = false
            val mingwGcc = findRunnableMinGwGcc()
            if (mingwGcc != null) {
                compiled = compileCWithProcess(
                    command = listOf(
                        mingwGcc.absolutePath,
                        "-shared", "-O2", "-std=c11", "-s", "-static-libgcc",
                        srcFile.absolutePath, "-o", tmpOut.absolutePath
                    ),
                    targetFile = tmpOut,
                    extraPathDir = mingwGcc.parentFile
                )
            }
            if (!compiled) {
                val clang = findKonanLlvmClangExecutable()
                val sysroot = findKonanMinGwSysrootDir()
                if (clang != null && sysroot != null) {
                    compiled = compileCWithProcess(
                        command = listOf(
                            clang.absolutePath,
                            "--target=x86_64-w64-mingw32",
                            "--sysroot=${sysroot.absolutePath}",
                            "-isystem", File(sysroot, "x86_64-w64-mingw32/include").absolutePath,
                            "-L", File(sysroot, "x86_64-w64-mingw32/lib").absolutePath,
                            "-fuse-ld=lld",
                            "-shared", "-O2", "-std=c11",
                            srcFile.absolutePath, "-o", tmpOut.absolutePath,
                            "-lkernel32"
                        ),
                        targetFile = tmpOut
                    )
                }
            }
            if (compiled) {
                publishOpusFixPluginCopies(tmpOut, dstCodecFile, dstStandaloneFile)
            }
        } finally {
            tmpOut.delete()
            srcFile.delete()
        }
    }

    private fun stageLinuxOpusFixPlugins(linuxOutDir: File) {
        val srcFile = File(linuxOutDir, ".genericui_opus_fix.c")
        srcFile.writeText(GenericUiVlcOpusFixPluginSource.C_SOURCE, Charsets.UTF_8)
        val konanClang = findKonanLlvmClangExecutable()
        val hostLinuxCompiler = findRunnableHostLinuxCompiler()
        val hostArch = effectiveOsArch().lowercase()

        val targets = listOf(
            Triple(
                "libgenericui_opus_fix_x64_plugin.so",
                "x86_64",
                hostLinuxCompiler != null && (hostArch.contains("amd64") || hostArch.contains("x86_64"))
            ),
            Triple(
                "libgenericui_opus_fix_arm64_plugin.so",
                "aarch64",
                hostLinuxCompiler != null && (hostArch.contains("aarch64") || hostArch.contains("arm64"))
            )
        )

        try {
            for ((fileName, archPrefix, allowNativeHostCompiler) in targets) {
                val tmpOut = File(linuxOutDir, ".${fileName}.tmp")
                var compiled = false
                val toolchainDir = if (konanClang != null) findKonanLinuxGccToolchainDir(archPrefix) else null
                if (konanClang != null && toolchainDir != null) {
                    val targetTriple = "$archPrefix-unknown-linux-gnu"
                    val sysrootDir = File(toolchainDir, "$targetTriple/sysroot")
                    val basePrefix = listOf(
                        konanClang.absolutePath,
                        "--target=$targetTriple",
                        "--sysroot=${sysrootDir.absolutePath}",
                        "--gcc-toolchain=${toolchainDir.absolutePath}",
                        "-fuse-ld=lld"
                    )
                    val baseSuffix = listOf(
                        "-Wl,-S",
                        "-shared", "-fPIC", "-O2", "-std=c11",
                        srcFile.absolutePath, "-o", tmpOut.absolutePath,
                        "-ldl", "-lpthread"
                    )
                    compiled = compileCWithProcess(
                        command = basePrefix + baseSuffix,
                        targetFile = tmpOut
                    )
                    if (!compiled) {
                        compiled = compileCWithProcess(
                            command = basePrefix + "-nostartfiles" + baseSuffix,
                            targetFile = tmpOut
                        )
                    }
                }
                if (!compiled && allowNativeHostCompiler && hostLinuxCompiler != null) {
                    compiled = compileCWithProcess(
                        command = listOf(
                            hostLinuxCompiler.absolutePath,
                            "-shared", "-fPIC", "-O2", "-std=c11", "-s",
                            srcFile.absolutePath, "-o", tmpOut.absolutePath,
                            "-ldl", "-lpthread"
                        ),
                        targetFile = tmpOut
                    )
                }
                if (compiled) {
                    publishOpusFixPluginCopies(
                        tmpOut,
                        File(linuxOutDir, "plugins/codec/$fileName"),
                        File(linuxOutDir, "opus_fix_plugins/$fileName")
                    )
                }
                tmpOut.delete()
            }
        } finally {
            srcFile.delete()
        }
    }
}
