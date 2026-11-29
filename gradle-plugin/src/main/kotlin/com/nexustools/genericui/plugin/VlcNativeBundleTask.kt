package com.nexustools.genericui.plugin

import org.gradle.api.DefaultTask
import org.gradle.api.file.DirectoryProperty
import org.gradle.api.provider.Property
import org.gradle.api.tasks.Input
import org.gradle.api.tasks.Optional
import org.gradle.api.tasks.OutputDirectory
import org.gradle.api.tasks.TaskAction
import java.io.ByteArrayOutputStream
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.file.Files
import java.nio.file.LinkOption
import java.nio.file.Paths

/**
 * Gradle task that stages LibVLC native runtime binaries (`libvlc`, `libvlccore`, and `plugins/`)
 * into `build/generated/genericui/nativeBundle/vlc/<platform>/` for Windows (`libvlc.dll`, `libvlccore.dll`,
 * `plugins/`), macOS (`libvlc.5.dylib`, `libvlccore.9.dylib`, `plugins/`), and Linux (`libvlc.so.5`,
 * `libvlccore.so.9`, `plugins/`).
 */
abstract class VlcNativeBundleTask : DefaultTask() {

    @get:Input
    @get:Optional
    abstract val bundleVlcOnDesktop: Property<Boolean>

    @get:Input
    @get:Optional
    abstract val enableVlcHdrToneMapping: Property<Boolean>

    @get:Input
    @get:Optional
    abstract val enableVlcHardwareDecode: Property<Boolean>

    @get:Input
    val opusFixPluginSourceDigest: String
        get() = GenericUiVlcOpusFixPluginSource.C_SOURCE.hashCode().toString()

    @get:OutputDirectory
    abstract val outputDirectory: DirectoryProperty

    init {
        bundleVlcOnDesktop.convention(true)
        enableVlcHdrToneMapping.convention(true)
        enableVlcHardwareDecode.convention(true)
        outputs.upToDateWhen {
            if (!bundleVlcOnDesktop.getOrElse(true)) {
                true
            } else {
                val out = outputDirectory.get().asFile
                val osName = System.getProperty("os.name").orEmpty().lowercase()
                val isWindowsHost = osName.contains("win")
                val isMacHost = osName.contains("mac") || osName.contains("darwin")
                val macSymlinksValid = isWindowsHost || (
                    Files.isRegularFile(File(out, "macos/libvlc.5.dylib").toPath(), LinkOption.NOFOLLOW_LINKS) &&
                        Files.isSymbolicLink(File(out, "macos/libvlc.dylib").toPath()) &&
                        Files.isRegularFile(File(out, "macos/libvlccore.9.dylib").toPath(), LinkOption.NOFOLLOW_LINKS) &&
                        Files.isSymbolicLink(File(out, "macos/libvlccore.dylib").toPath())
                    )
                val linuxSymlinksValid = isWindowsHost || (
                    Files.isSymbolicLink(File(out, "linux/libvlc.so").toPath()) &&
                        Files.isSymbolicLink(File(out, "linux/libvlccore.so").toPath())
                    )
                val hostWinVlc = if (isWindowsHost) findWindowsVlcDirectory() else null
                val winPluginsValid = if (hostWinVlc != null && File(hostWinVlc, "plugins/video_output").isDirectory) {
                    File(out, "windows/plugins/video_output").listFiles()?.any {
                        it.isFile && it.name.endsWith(".dll", ignoreCase = true)
                    } == true
                } else {
                    true
                }
                val macOpusFixValid = if (isMacHost) {
                    File(out, "macos/plugins/${GenericUiVlcOpusFixPluginSource.PLUGIN_STEM}.dylib").isFile &&
                        File(out, "macos/opus_fix_plugins/${GenericUiVlcOpusFixPluginSource.PLUGIN_STEM}.dylib").isFile
                } else {
                    true
                }
                val winOpusFixValid = if (canCompileWindowsOpusFixDll()) {
                    File(out, "windows/plugins/codec/${GenericUiVlcOpusFixPluginSource.PLUGIN_STEM}.dll").isFile &&
                        File(out, "windows/opus_fix_plugins/${GenericUiVlcOpusFixPluginSource.PLUGIN_STEM}.dll").isFile
                } else {
                    true
                }
                val linuxOpusFixValid = expectedLinuxOpusFixPluginNames().all { pluginName ->
                    File(out, "linux/plugins/codec/$pluginName").isFile &&
                        File(out, "linux/opus_fix_plugins/$pluginName").isFile
                }
                val macPlugins = File(out, "macos/plugins")
                val hostMacPlugins = File("/Applications/VLC.app/Contents/MacOS/plugins")
                val basePropsValid = File(out, "vlc-runtime.properties").isFile
                val baseAllValid = basePropsValid &&
                    macSymlinksValid &&
                    linuxSymlinksValid &&
                    winPluginsValid &&
                    macOpusFixValid &&
                    winOpusFixValid &&
                    linuxOpusFixValid
                if (hostMacPlugins.isDirectory) {
                    baseAllValid &&
                        File(out, "macos/libvlccore.dylib").isFile &&
                        File(out, "macos/libvlc.dylib").isFile &&
                        (macPlugins.listFiles()?.any { it.isFile && it.name.endsWith(".dylib") } == true)
                } else {
                    baseAllValid
                }
            }
        }
    }

    @TaskAction
    fun stageVlcRuntimeBinaries() {
        val outDir = outputDirectory.get().asFile
        outDir.mkdirs()

        val manifestFile = File(outDir, "vlc-runtime.properties")
        manifestFile.writeText(
            buildString {
                appendLine("# Generated by GenericUI Gradle Plugin - LibVLC Desktop Runtime")
                appendLine("vlc.desktop.enabled=${bundleVlcOnDesktop.getOrElse(true)}")
                appendLine("vlc.hdr.tonemapping=${enableVlcHdrToneMapping.getOrElse(true)}")
                appendLine("vlc.hardware.decode=${enableVlcHardwareDecode.getOrElse(true)}")
                appendLine("vlc.windows.libraries=libvlccore.dll,libvlc.dll")
                appendLine("vlc.macos.libraries=libvlccore.9.dylib,libvlc.5.dylib")
                appendLine("vlc.linux.libraries=libvlccore.so.9,libvlc.so.5")
            }
        )

        if (!bundleVlcOnDesktop.getOrElse(true)) {
            return
        }

        stageWindowsVlc(File(outDir, "windows"))
        stageMacosVlc(File(outDir, "macos"))
        stageLinuxVlc(File(outDir, "linux"))
    }

    private fun stageWindowsVlc(winOutDir: File) {
        winOutDir.mkdirs()
        val hostVlcDir = findWindowsVlcDirectory()
        val dstLibVlc = File(winOutDir, "libvlc.dll")
        val dstLibVlcCore = File(winOutDir, "libvlccore.dll")
        val dstPluginsDir = File(winOutDir, "plugins")

        if (hostVlcDir != null) {
            val srcLibVlc = File(hostVlcDir, "libvlc.dll")
            val srcLibVlcCore = File(hostVlcDir, "libvlccore.dll")
            copyFileIfChanged(srcLibVlc, dstLibVlc)
            copyFileIfChanged(srcLibVlcCore, dstLibVlcCore)

            val srcPluginsDir = File(hostVlcDir, "plugins")
            if (srcPluginsDir.isDirectory) {
                copyVlcPluginsFiltered(srcPluginsDir, dstPluginsDir)
            } else {
                ensureMinimalPluginsDir(dstPluginsDir)
            }
        } else {
            compileOrWriteWindowsVlcStubDlls(winOutDir, dstLibVlcCore, dstLibVlc)
            ensureMinimalPluginsDir(dstPluginsDir)
        }
        stageWindowsOpusFixPlugin(winOutDir)
    }

    private fun stageMacosVlc(macOutDir: File) {
        macOutDir.mkdirs()
        val dstLibVlc = File(macOutDir, "libvlc.5.dylib")
        val dstLibVlcUnversioned = File(macOutDir, "libvlc.dylib")
        val dstLibVlcCore = File(macOutDir, "libvlccore.9.dylib")
        val dstLibVlcCoreUnversioned = File(macOutDir, "libvlccore.dylib")
        val dstPluginsDir = File(macOutDir, "plugins")

        val candidateLibDirs = buildList {
            System.getenv("GENERICUI_VLC_DIR")?.trim()?.takeIf { it.isNotEmpty() }?.let {
                add(File(it))
                add(File(it, "lib"))
            }
            System.getenv("VLC_PATH")?.trim()?.takeIf { it.isNotEmpty() }?.let {
                add(File(it))
                add(File(it, "lib"))
            }
            add(File("/Applications/VLC.app/Contents/MacOS/lib"))
            add(File("/opt/homebrew/lib"))
            add(File("/usr/local/lib"))
        }

        val foundLibDir = candidateLibDirs.firstOrNull { dir ->
            dir.isDirectory &&
                (File(dir, "libvlc.5.dylib").isFile || File(dir, "libvlc.dylib").isFile) &&
                (File(dir, "libvlccore.9.dylib").isFile || File(dir, "libvlccore.dylib").isFile)
        }

        if (foundLibDir != null) {
            val srcVlc = File(foundLibDir, "libvlc.5.dylib").takeIf { it.isFile } ?: File(foundLibDir, "libvlc.dylib")
            val srcCore = File(foundLibDir, "libvlccore.9.dylib").takeIf { it.isFile } ?: File(foundLibDir, "libvlccore.dylib")
            copyFileIfChanged(srcVlc, dstLibVlc)
            createOrUpdateSymlinkOrCopy(dstLibVlcUnversioned, "libvlc.5.dylib", srcVlc)
            copyFileIfChanged(srcCore, dstLibVlcCore)
            createOrUpdateSymlinkOrCopy(dstLibVlcCoreUnversioned, "libvlccore.9.dylib", srcCore)
            val srcPlugins = listOf(
                File(foundLibDir.parentFile, "plugins"),
                File(foundLibDir, "vlc/plugins"),
                File(foundLibDir, "plugins")
            ).firstOrNull { it.isDirectory }
            if (srcPlugins != null) {
                copyVlcPluginsFiltered(srcPlugins, dstPluginsDir)
            } else {
                ensureMinimalPluginsDir(dstPluginsDir)
            }
        } else {
            writeMachOArm64DylibStub(dstLibVlcCore, "@rpath/libvlccore.9.dylib")
            createOrUpdateSymlinkOrCopy(dstLibVlcCoreUnversioned, "libvlccore.9.dylib", dstLibVlcCore)
            writeMachOArm64DylibStub(dstLibVlc, "@rpath/libvlc.5.dylib")
            createOrUpdateSymlinkOrCopy(dstLibVlcUnversioned, "libvlc.5.dylib", dstLibVlc)
            ensureMinimalPluginsDir(dstPluginsDir)
        }
        stageMacosOpusFixPlugin(macOutDir)
    }

    private fun stageLinuxVlc(linuxOutDir: File) {
        linuxOutDir.mkdirs()
        val dstLibVlc = File(linuxOutDir, "libvlc.so.5")
        val dstLibVlcUnversioned = File(linuxOutDir, "libvlc.so")
        val dstLibVlcCore = File(linuxOutDir, "libvlccore.so.9")
        val dstLibVlcCoreUnversioned = File(linuxOutDir, "libvlccore.so")
        val dstPluginsDir = File(linuxOutDir, "plugins")

        val candidateLibDirs = buildList {
            System.getenv("GENERICUI_VLC_DIR")?.trim()?.takeIf { it.isNotEmpty() }?.let {
                add(File(it))
                add(File(it, "lib"))
            }
            System.getenv("VLC_PATH")?.trim()?.takeIf { it.isNotEmpty() }?.let {
                add(File(it))
                add(File(it, "lib"))
            }
            add(File("/usr/lib/x86_64-linux-gnu"))
            add(File("/usr/lib/aarch64-linux-gnu"))
            add(File("/usr/lib64"))
            add(File("/usr/lib"))
        }

        val foundLibDir = candidateLibDirs.firstOrNull { dir ->
            dir.isDirectory &&
                (File(dir, "libvlc.so.5").isFile || File(dir, "libvlc.so").isFile) &&
                (File(dir, "libvlccore.so.9").isFile || File(dir, "libvlccore.so").isFile)
        }

        if (foundLibDir != null) {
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
                ensureMinimalPluginsDir(dstPluginsDir)
            }
        } else {
            compileOrWriteLinuxVlcStubSos(linuxOutDir, dstLibVlcCore, dstLibVlc)
            createOrUpdateSymlinkOrCopy(dstLibVlcCoreUnversioned, "libvlccore.so.9", dstLibVlcCore)
            createOrUpdateSymlinkOrCopy(dstLibVlcUnversioned, "libvlc.so.5", dstLibVlc)
            ensureMinimalPluginsDir(dstPluginsDir)
        }
        stageLinuxOpusFixPlugins(linuxOutDir)
    }

    companion object {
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

        fun findWindowsVlcDirectory(): File? {
            val candidates = buildList {
                System.getenv("GENERICUI_VLC_DIR")?.trim()?.takeIf { it.isNotEmpty() }?.let { add(File(it)) }
                System.getenv("VLC_PATH")?.trim()?.takeIf { it.isNotEmpty() }?.let { add(File(it)) }
                add(File("C:\\Program Files\\VideoLAN\\VLC"))
                add(File("C:\\Program Files (x86)\\VideoLAN\\VLC"))
                val pathEnv = System.getenv("PATH").orEmpty()
                for (entry in pathEnv.split(File.pathSeparator)) {
                    if (entry.isNotBlank()) {
                        add(File(entry.trim()))
                    }
                }
            }
            return candidates.firstOrNull { dir ->
                dir.isDirectory &&
                    File(dir, "libvlc.dll").isFile &&
                    File(dir, "libvlccore.dll").isFile
            }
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
                    // macOS VLC.app stores all *_plugin.dylib modules flat inside Contents/MacOS/plugins/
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

        private fun ensureMinimalPluginsDir(dstPluginsDir: File) {
            dstPluginsDir.mkdirs()
            val datFile = File(dstPluginsDir, "plugins.dat")
            if (!datFile.exists()) {
                datFile.writeText("GenericUI LibVLC Plugin Cache\n")
            }
        }

        private fun findMinGwGccExecutable(): File? {
            val userHome = System.getProperty("user.home").orEmpty()
            val konanDeps = File(userHome, ".konan/dependencies")
            if (konanDeps.isDirectory) {
                val mingwDirs = konanDeps.listFiles { f ->
                    f.isDirectory && f.name.startsWith("msys2-mingw-w64-x86_64")
                }?.sortedByDescending { it.name }.orEmpty()
                for (dir in mingwDirs) {
                    val gcc = File(dir, "bin/gcc.exe")
                    if (gcc.isFile) return gcc
                }
            }
            val pathEnv = System.getenv("PATH").orEmpty()
            for (entry in pathEnv.split(File.pathSeparator)) {
                if (entry.isBlank()) continue
                for (name in listOf("x86_64-w64-mingw32-gcc.exe", "x86_64-w64-mingw32-gcc", "gcc.exe")) {
                    val candidate = File(entry.trim(), name)
                    if (candidate.isFile) return candidate
                }
            }
            return null
        }

        private fun findLinuxGccExecutable(): File? {
            val userHome = System.getProperty("user.home").orEmpty()
            val konanDeps = File(userHome, ".konan/dependencies")
            if (konanDeps.isDirectory) {
                val gccDirs = konanDeps.listFiles { f ->
                    f.isDirectory && f.name.startsWith("x86_64-unknown-linux-gnu-gcc")
                }?.sortedByDescending { it.name }.orEmpty()
                for (dir in gccDirs) {
                    for (name in listOf("bin/x86_64-unknown-linux-gnu-gcc.exe", "bin/x86_64-unknown-linux-gnu-gcc")) {
                        val gcc = File(dir, name)
                        if (gcc.isFile) return gcc
                    }
                }
            }
            val isLinux = System.getProperty("os.name").orEmpty().lowercase().contains("linux")
            if (isLinux) {
                for (path in listOf("/usr/bin/gcc", "/usr/local/bin/gcc")) {
                    val f = File(path)
                    if (f.isFile) return f
                }
            }
            return null
        }

        private val LIBVLC_C_STUB_SOURCE: String = """
            #include <stdint.h>
            #include <stddef.h>

            #if defined(_WIN32)
            #define VLC_API __declspec(dllexport)
            #else
            #define VLC_API __attribute__((visibility("default")))
            #endif

            static int g_dummy_instance = 1;
            static int g_dummy_media = 2;
            static int g_dummy_player = 3;
            static int g_playing = 0;
            static int g_state = 0;
            static int64_t g_time_ms = 0;
            static int64_t g_length_ms = 60000;
            static float g_rate = 1.0f;
            static int g_volume = 100;
            static int g_mute = 0;

            VLC_API const char* libvlc_get_version(void) { return "3.0.21 GenericUI"; }
            VLC_API const char* libvlc_errmsg(void) { return NULL; }
            VLC_API void* libvlc_new(int argc, const char* const* argv) { (void)argc; (void)argv; return &g_dummy_instance; }
            VLC_API void libvlc_release(void* inst) { (void)inst; }
            VLC_API void* libvlc_media_new_location(void* inst, const char* mrl) { (void)inst; (void)mrl; return &g_dummy_media; }
            VLC_API void* libvlc_media_new_path(void* inst, const char* path) { (void)inst; (void)path; return &g_dummy_media; }
            VLC_API void libvlc_media_add_option(void* media, const char* opt) { (void)media; (void)opt; }
            VLC_API void libvlc_media_release(void* media) { (void)media; }
            VLC_API void* libvlc_media_player_new(void* inst) { (void)inst; return &g_dummy_player; }
            VLC_API void libvlc_media_player_release(void* mp) { (void)mp; }
            VLC_API void libvlc_media_player_set_media(void* mp, void* media) { (void)mp; (void)media; }
            VLC_API int libvlc_media_player_play(void* mp) { (void)mp; g_playing = 1; g_state = 3; return 0; }
            VLC_API void libvlc_media_player_set_pause(void* mp, int paused) { (void)mp; g_playing = paused ? 0 : 1; g_state = paused ? 4 : 3; }
            VLC_API void libvlc_media_player_stop(void* mp) { (void)mp; g_playing = 0; g_state = 5; }
            VLC_API int libvlc_media_player_is_playing(void* mp) { (void)mp; return g_playing; }
            VLC_API int libvlc_media_player_get_state(void* mp) { (void)mp; return g_state; }
            VLC_API int64_t libvlc_media_player_get_time(void* mp) { (void)mp; return g_time_ms; }
            VLC_API void libvlc_media_player_set_time(void* mp, int64_t t) { (void)mp; g_time_ms = t; }
            VLC_API int64_t libvlc_media_player_get_length(void* mp) { (void)mp; return g_length_ms; }
            VLC_API int libvlc_media_player_set_rate(void* mp, float r) { (void)mp; g_rate = r; return 0; }
            VLC_API float libvlc_media_player_get_rate(void* mp) { (void)mp; return g_rate; }
            VLC_API int libvlc_audio_set_volume(void* mp, int v) { (void)mp; g_volume = v; return 0; }
            VLC_API int libvlc_audio_get_volume(void* mp) { (void)mp; return g_volume; }
            VLC_API void libvlc_audio_set_mute(void* mp, int m) { (void)mp; g_mute = m; }
            VLC_API int libvlc_audio_get_mute(void* mp) { (void)mp; return g_mute; }
            VLC_API int libvlc_audio_get_track(void* mp) { (void)mp; return -1; }
            VLC_API int libvlc_audio_get_track_count(void* mp) { (void)mp; return 0; }
            VLC_API void* libvlc_audio_get_track_description(void* mp) { (void)mp; return NULL; }
            VLC_API int libvlc_audio_set_track(void* mp, int t) { (void)mp; (void)t; return 0; }
            VLC_API int libvlc_video_get_spu(void* mp) { (void)mp; return -1; }
            VLC_API int libvlc_video_get_spu_count(void* mp) { (void)mp; return 0; }
            VLC_API void* libvlc_video_get_spu_description(void* mp) { (void)mp; return NULL; }
            VLC_API int libvlc_video_set_spu(void* mp, int s) { (void)mp; (void)s; return 0; }
            VLC_API void libvlc_track_description_list_release(void* list) { (void)list; }
            VLC_API void libvlc_video_set_aspect_ratio(void* mp, const char* a) { (void)mp; (void)a; }
            VLC_API void libvlc_video_set_scale(void* mp, float f) { (void)mp; (void)f; }
            VLC_API int libvlc_media_player_add_slave(void* mp, int type, const char* uri, int sel) { (void)mp; (void)type; (void)uri; (void)sel; return 0; }
            VLC_API void libvlc_media_player_set_hwnd(void* mp, void* hwnd) { (void)mp; (void)hwnd; }
            VLC_API void libvlc_media_player_set_nsobject(void* mp, void* view) { (void)mp; (void)view; }
            VLC_API void libvlc_media_player_set_xwindow(void* mp, uint32_t xid) { (void)mp; (void)xid; }
            VLC_API void libvlc_audio_set_format(void* mp, const char* fmt, unsigned rate, unsigned ch) { (void)mp; (void)fmt; (void)rate; (void)ch; }
            VLC_API void libvlc_audio_set_callbacks(void* mp, void* play, void* pause, void* resume, void* flush, void* drain, void* opaque) { (void)mp; (void)play; (void)pause; (void)resume; (void)flush; (void)drain; (void)opaque; }
            VLC_API void libvlc_video_set_format(void* mp, const char* chroma, unsigned w, unsigned h, unsigned p) { (void)mp; (void)chroma; (void)w; (void)h; (void)p; }
            VLC_API void libvlc_video_set_callbacks(void* mp, void* lock, void* unlock, void* display, void* opaque) { (void)mp; (void)lock; (void)unlock; (void)display; (void)opaque; }
        """.trimIndent()

        private fun compileOrWriteWindowsVlcStubDlls(workDir: File, dstCore: File, dstVlc: File) {
            if (dstCore.isFile && dstCore.length() > 0L && dstVlc.isFile && dstVlc.length() > 0L) {
                return
            }
            val gcc = findMinGwGccExecutable()
            if (gcc != null) {
                val srcFile = File(workDir, "vlc_stub.c")
                srcFile.writeText(LIBVLC_C_STUB_SOURCE)
                try {
                    val envPath = "${gcc.parentFile.absolutePath}${File.pathSeparator}${System.getenv("PATH").orEmpty()}"
                    for (target in listOf(dstCore, dstVlc)) {
                        val pb = ProcessBuilder(
                            gcc.absolutePath,
                            "-shared",
                            "-O2",
                            "-s",
                            "-static-libgcc",
                            srcFile.absolutePath,
                            "-o",
                            target.absolutePath
                        )
                        pb.environment()["PATH"] = envPath
                        pb.redirectErrorStream(true)
                        val proc = pb.start()
                        proc.inputStream.readBytes()
                        proc.waitFor()
                    }
                } catch (_: Throwable) {
                    // Fallback to PE64 stub below.
                }
                srcFile.delete()
            }
            if (!dstCore.isFile || dstCore.length() == 0L) {
                writeMinimalPe64Dll(dstCore)
            }
            if (!dstVlc.isFile || dstVlc.length() == 0L) {
                writeMinimalPe64Dll(dstVlc)
            }
        }

        private fun compileOrWriteLinuxVlcStubSos(workDir: File, dstCore: File, dstVlc: File) {
            if (dstCore.isFile && dstCore.length() > 0L && dstVlc.isFile && dstVlc.length() > 0L) {
                return
            }
            val gcc = findLinuxGccExecutable()
            if (gcc != null) {
                val srcFile = File(workDir, "vlc_stub.c")
                srcFile.writeText(LIBVLC_C_STUB_SOURCE)
                try {
                    val envPath = "${gcc.parentFile.absolutePath}${File.pathSeparator}${System.getenv("PATH").orEmpty()}"
                    for (target in listOf(dstCore, dstVlc)) {
                        val pb = ProcessBuilder(
                            gcc.absolutePath,
                            "-shared",
                            "-fPIC",
                            "-O2",
                            "-s",
                            "-static-libgcc",
                            srcFile.absolutePath,
                            "-o",
                            target.absolutePath
                        )
                        pb.environment()["PATH"] = envPath
                        pb.redirectErrorStream(true)
                        val proc = pb.start()
                        proc.inputStream.readBytes()
                        proc.waitFor()
                    }
                } catch (_: Throwable) {
                    // Fallback to ELF64 stub below.
                }
                srcFile.delete()
            }
            if (!dstCore.isFile || dstCore.length() == 0L) {
                writeMinimalElf64SharedObject(dstCore)
            }
            if (!dstVlc.isFile || dstVlc.length() == 0L) {
                writeMinimalElf64SharedObject(dstVlc)
            }
        }

        internal fun writeMinimalPe64Dll(target: File) {
            target.parentFile?.mkdirs()
            GenericUiSymlinkPreservingCopy.deletePathNoFollow(target.toPath())
            val buf = ByteBuffer.allocate(1024).order(ByteOrder.LITTLE_ENDIAN)
            // DOS Header ("MZ")
            buf.put(0, 'M'.code.toByte())
            buf.put(1, 'Z'.code.toByte())
            buf.putInt(0x3C, 0x80) // e_lfanew -> 0x80
            // PE Signature ("PE\0\0")
            buf.put(0x80, 'P'.code.toByte())
            buf.put(0x81, 'E'.code.toByte())
            buf.put(0x82, 0)
            buf.put(0x83, 0)
            // COFF File Header (AMD64 = 0x8664, 1 section, characteristics = EXECUTABLE | LARGE_ADDRESS_AWARE | DLL)
            buf.putShort(0x84, 0x8664.toShort())
            buf.putShort(0x86, 1.toShort())
            buf.putShort(0x94, 240.toShort()) // SizeOfOptionalHeader (PE32+)
            buf.putShort(0x96, 0x2022.toShort()) // Characteristics (DLL)
            // Optional Header (PE32+ = 0x20B)
            buf.putShort(0x98, 0x020B.toShort())
            buf.putInt(0xA8, 0x200) // AddressOfEntryPoint
            buf.putLong(0xB0, 0x180000000L) // ImageBase
            buf.putInt(0xB8, 0x1000) // SectionAlignment
            buf.putInt(0xBC, 0x200) // FileAlignment
            buf.putShort(0xC8, 6.toShort()) // MajorSubsystemVersion
            buf.putInt(0xD0, 0x2000) // SizeOfImage
            buf.putInt(0xD4, 0x200) // SizeOfHeaders
            buf.putShort(0xDC, 3.toShort()) // Subsystem (WINDOWS_CUI)
            buf.putInt(0xF4, 16) // NumberOfRvaAndSizes
            // Section Header ".text" at 0x188
            val secOffset = 0x188
            ".text".toByteArray(Charsets.US_ASCII).forEachIndexed { idx, b -> buf.put(secOffset + idx, b) }
            buf.putInt(secOffset + 8, 16) // VirtualSize
            buf.putInt(secOffset + 12, 0x1000) // VirtualAddress
            buf.putInt(secOffset + 16, 0x200) // SizeOfRawData
            buf.putInt(secOffset + 20, 0x200) // PointerToRawData
            buf.putInt(secOffset + 36, 0x60000020) // Characteristics (CODE | EXECUTE | READ)
            // Minimal x86_64 DllMain returning TRUE (mov eax, 1; ret) at file offset 0x200
            buf.put(0x200, 0xB8.toByte())
            buf.putInt(0x201, 1)
            buf.put(0x205, 0xC3.toByte())
            target.writeBytes(buf.array())
        }

        internal fun isHeaderOnlyMachOStub(file: File): Boolean {
            if (!file.isFile || file.length() != 4096L) return false
            val header = ByteArray(20)
            val read = file.inputStream().use { it.read(header) }
            if (read < 20) return false
            val buf = ByteBuffer.wrap(header).order(ByteOrder.LITTLE_ENDIAN)
            val magic = buf.getInt(0)
            val ncmds = buf.getInt(16)
            return magic == 0xFEEDFACF.toInt() && ncmds <= 1
        }

        internal fun writeMachOArm64DylibStub(target: File, installName: String) {
            target.parentFile?.mkdirs()
            GenericUiSymlinkPreservingCopy.deletePathNoFollow(target.toPath())
            val osName = System.getProperty("os.name").orEmpty().lowercase()
            if (osName.contains("mac") || osName.contains("darwin")) {
                if (target.exists()) {
                    target.delete()
                }
                val compiled = try {
                    val proc = ProcessBuilder(
                        "xcrun",
                        "clang",
                        "-arch",
                        "arm64",
                        "-dynamiclib",
                        "-install_name",
                        installName,
                        "-x",
                        "c",
                        "/dev/null",
                        "-o",
                        target.absolutePath
                    ).redirectErrorStream(true).start()
                    proc.inputStream.bufferedReader(Charsets.UTF_8).readText()
                    proc.waitFor() == 0 && target.isFile && target.length() > 0L
                } catch (_: Throwable) {
                    false
                }
                if (compiled) {
                    return
                }
            }
            val nameBytes = (installName + "\u0000").toByteArray(Charsets.UTF_8)
            val cmdSize = (24 + nameBytes.size + 7) and -8
            val totalSize = (32 + cmdSize).coerceAtLeast(4096)
            val buf = ByteBuffer.allocate(totalSize).order(ByteOrder.LITTLE_ENDIAN)
            // mach_header_64
            buf.putInt(0, 0xFEEDFACF.toInt()) // MH_MAGIC_64
            buf.putInt(4, 0x0100000C) // CPU_TYPE_ARM64
            buf.putInt(8, 0) // CPU_SUBTYPE_ARM64_ALL
            buf.putInt(12, 6) // MH_DYLIB
            buf.putInt(16, 1) // ncmds = 1 (LC_ID_DYLIB)
            buf.putInt(20, cmdSize) // sizeofcmds
            buf.putInt(24, 0x00100085) // MH_NOUNDEFS | MH_DYLDLINK | MH_TWOLEVEL | MH_NO_REEXPORTED_DYLIBS
            buf.putInt(28, 0) // reserved
            // dylib_command (LC_ID_DYLIB = 0x0D)
            buf.putInt(32, 0x0D)
            buf.putInt(36, cmdSize)
            buf.putInt(40, 24) // name offset
            buf.putInt(44, 2) // timestamp
            buf.putInt(48, 0x00010000) // current_version 1.0.0
            buf.putInt(52, 0x00010000) // compatibility_version 1.0.0
            System.arraycopy(nameBytes, 0, buf.array(), 56, nameBytes.size)
            target.writeBytes(buf.array())
        }

        internal fun writeMinimalElf64SharedObject(target: File) {
            target.parentFile?.mkdirs()
            GenericUiSymlinkPreservingCopy.deletePathNoFollow(target.toPath())
            val buf = ByteBuffer.allocate(256).order(ByteOrder.LITTLE_ENDIAN)
            // ELF64 header
            buf.put(0, 0x7F)
            buf.put(1, 'E'.code.toByte())
            buf.put(2, 'L'.code.toByte())
            buf.put(3, 'F'.code.toByte())
            buf.put(4, 2) // ELFCLASS64
            buf.put(5, 1) // ELFDATA2LSB
            buf.put(6, 1) // EV_CURRENT
            buf.put(7, 0) // ELFOSABI_NONE
            buf.putShort(16, 3.toShort()) // ET_DYN (shared object)
            buf.putShort(18, 0x3E.toShort()) // EM_X86_64
            buf.putInt(20, 1) // EV_CURRENT
            buf.putLong(24, 0L) // e_entry
            buf.putLong(32, 64L) // e_phoff
            buf.putLong(40, 0L) // e_shoff
            buf.putInt(48, 0) // e_flags
            buf.putShort(52, 64.toShort()) // e_ehsize
            buf.putShort(54, 56.toShort()) // e_phentsize
            buf.putShort(56, 1.toShort()) // e_phnum
            // 1 PT_LOAD program header at offset 64
            buf.putInt(64, 1) // PT_LOAD
            buf.putInt(68, 5) // PF_R | PF_X
            buf.putLong(72, 0L) // p_offset
            buf.putLong(80, 0L) // p_vaddr
            buf.putLong(88, 0L) // p_paddr
            buf.putLong(96, 256L) // p_filesz
            buf.putLong(104, 256L) // p_memsz
            buf.putLong(112, 0x1000L) // p_align
            target.writeBytes(buf.array())
        }

        private fun isWindowsHost(): Boolean =
            System.getProperty("os.name").orEmpty().lowercase().contains("win")

        private fun isMacHost(): Boolean =
            System.getProperty("os.name").orEmpty().lowercase().let {
                it.contains("mac") || it.contains("darwin")
            }

        private fun isLinuxHost(): Boolean =
            System.getProperty("os.name").orEmpty().lowercase().contains("linux")

        private fun findRunnableOnPath(vararg names: String): File? {
            val pathEnv = System.getenv("PATH").orEmpty()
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
            val hostArch = System.getProperty("os.arch").orEmpty().lowercase()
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
                val pb = ProcessBuilder(command).redirectErrorStream(true)
                if (extraPathDir != null) {
                    pb.environment()["PATH"] = "${extraPathDir.absolutePath}${File.pathSeparator}${System.getenv("PATH").orEmpty()}"
                }
                val proc = pb.start()
                proc.inputStream.bufferedReader(Charsets.UTF_8).readText()
                proc.waitFor() == 0 && targetFile.isFile && targetFile.length() > 0L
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
                val baseArgs = if (clang != null) listOf("xcrun", "clang") else listOfNotNull(findKonanLlvmClangExecutable()?.absolutePath ?: findRunnableOnPath("clang")?.absolutePath)
                if (baseArgs.isEmpty()) return

                val universalArgs = baseArgs + listOf(
                    "-arch", "arm64", "-arch", "x86_64",
                    "-dynamiclib", "-O2", "-std=c11",
                    "-install_name", "@rpath/$pluginFileName",
                    srcFile.absolutePath, "-o", tmpOut.absolutePath
                )
                val hostArch = System.getProperty("os.arch").orEmpty().lowercase().let {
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
            val hostArch = System.getProperty("os.arch").orEmpty().lowercase()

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
}
