package com.nexustools.genericui.plugin

import org.gradle.api.GradleException
import org.gradle.testfixtures.ProjectBuilder
import java.io.File
import java.nio.file.Files
import com.nexustools.knode.jest.dsl.JestSuite
import com.nexustools.knode.jest.dsl.JestSuiteNode
import com.nexustools.knode.jest.dsl.jestSuite

@JestSuite
val vlcOpusFixPluginBundleSuite: JestSuiteNode = jestSuite("VlcOpusFixPluginBundleTest") {

    it("GenericUiNativeBundleTask vlc fails fast when bundleVlcOnDesktop is true and real LibVLC binaries are missing", timeoutMs = 30_000L) {
        val tempRoot = Files.createTempDirectory("genericui-vlc-failfast-test").toFile()
        try {
            val emptyVlcDir = File(tempRoot, "empty-vlc").apply { mkdirs() }
            val project = ProjectBuilder.builder().withProjectDir(tempRoot).build()
            val outDir = File(tempRoot, "vlc-bundle")
            val task = project.tasks.register("testFailFastMissingVlc", GenericUiNativeBundleTask::class.java) {
                bundleId.set("vlc")
                bundleKind.set("vlc")
                bundleEnabled.set(true)
                options.set(mapOf(GenericUiNativeBundleTask.OPT_SEARCH_SYSTEM_PATHS to "false"))
                sourceDirectory.set(emptyVlcDir)
                targetPlatforms.set(setOf("windows", "macos", "linux"))
                outputDirectory.set(outDir)
            }.get()

            var caught: GradleException? = null
            try {
                task.stageNativeBundle()
            } catch (ex: GradleException) {
                caught = ex
            }
            expect(caught).toBeNotNull()
            val msg = caught?.message.orEmpty()
            expect(msg.contains("GENERICUI_VLC_DIR")).toBe(true)
            expect(msg.contains("bundleVlcOnDesktop = false")).toBe(true)
        } finally {
            tempRoot.deleteRecursively()
        }
    }

    it("GenericUiNativeBundleTask vlc skips binary staging when bundleEnabled is false", timeoutMs = 30_000L) {
        val tempRoot = Files.createTempDirectory("genericui-vlc-disabled-test").toFile()
        try {
            val project = ProjectBuilder.builder().withProjectDir(tempRoot).build()
            val outDir = File(tempRoot, "vlc-bundle")
            val task = project.tasks.register("testDisabledVlc", GenericUiNativeBundleTask::class.java) {
                bundleId.set("vlc")
                bundleKind.set("vlc")
                bundleEnabled.set(false)
                options.set(mapOf(GenericUiNativeBundleTask.OPT_SEARCH_SYSTEM_PATHS to "false"))
                outputDirectory.set(outDir)
            }.get()

            task.stageNativeBundle()

            val propsFile = File(outDir, "vlc-runtime.properties")
            expect(propsFile.isFile).toBe(true)
            expect(propsFile.readText().contains("vlc.desktop.enabled=false")).toBe(true)
            expect(File(outDir, "windows").exists()).toBe(false)
            expect(File(outDir, "macos").exists()).toBe(false)
            expect(File(outDir, "linux").exists()).toBe(false)
        } finally {
            tempRoot.deleteRecursively()
        }
    }

    it("GenericUiNativeBundleTask vlc stages real LibVLC binaries and compiles libgenericui_opus_fix_plugin for available desktop targets", timeoutMs = 60_000L) {
        val tempRoot = Files.createTempDirectory("genericui-opus-fix-bundle-test").toFile()
        try {
            val vlcRoot = File(tempRoot, "real-vlc").apply { mkdirs() }
            File(vlcRoot, "windows").apply {
                mkdirs()
                File(this, "libvlc.dll").writeBytes("MZ-WIN-LIBVLC".encodeToByteArray())
                File(this, "libvlccore.dll").writeBytes("MZ-WIN-LIBVLCCORE".encodeToByteArray())
                File(this, "plugins/video_output/libdirect3d11_plugin.dll").apply {
                    parentFile.mkdirs()
                    writeBytes("D3D11_PLUGIN".encodeToByteArray())
                }
            }
            File(vlcRoot, "macos/lib").apply {
                mkdirs()
                File(this, "libvlc.5.dylib").writeBytes("MAC-LIBVLC-5".encodeToByteArray())
                File(this, "libvlccore.9.dylib").writeBytes("MAC-LIBVLCCORE-9".encodeToByteArray())
                File(parentFile, "plugins/libvout_macosx_plugin.dylib").apply {
                    parentFile.mkdirs()
                    writeBytes("MAC_VOUT_PLUGIN".encodeToByteArray())
                }
            }
            File(vlcRoot, "linux/lib").apply {
                mkdirs()
                File(this, "libvlc.so.5").writeBytes("ELF-LIBVLC-5".encodeToByteArray())
                File(this, "libvlccore.so.9").writeBytes("ELF-LIBVLCCORE-9".encodeToByteArray())
                File(this, "vlc/plugins/video_output/libgl_plugin.so").apply {
                    parentFile.mkdirs()
                    writeBytes("LINUX_GL_PLUGIN".encodeToByteArray())
                }
            }

            val project = ProjectBuilder.builder().withProjectDir(tempRoot).build()
            val outDir = File(tempRoot, "vlc-bundle")
            val task = project.tasks.register("testBundleVlcOpusFix", GenericUiNativeBundleTask::class.java) {
                bundleId.set("vlc")
                bundleKind.set("vlc")
                bundleEnabled.set(true)
                options.set(mapOf(GenericUiNativeBundleTask.OPT_SEARCH_SYSTEM_PATHS to "false"))
                sourceDirectory.set(vlcRoot)
                targetPlatforms.set(setOf("windows", "macos", "linux"))
                outputDirectory.set(outDir)
            }.get()

            task.stageNativeBundle()

            expect(File(outDir, "windows/libvlc.dll").readText()).toEqual("MZ-WIN-LIBVLC")
            expect(File(outDir, "windows/libvlccore.dll").readText()).toEqual("MZ-WIN-LIBVLCCORE")
            expect(File(outDir, "windows/plugins/video_output/libdirect3d11_plugin.dll").isFile).toBe(true)

            expect(File(outDir, "macos/libvlc.5.dylib").readText()).toEqual("MAC-LIBVLC-5")
            expect(File(outDir, "macos/libvlccore.9.dylib").readText()).toEqual("MAC-LIBVLCCORE-9")
            expect(File(outDir, "macos/libvlc.dylib").exists()).toBe(true)
            expect(File(outDir, "macos/plugins/libvout_macosx_plugin.dylib").isFile).toBe(true)

            expect(File(outDir, "linux/libvlc.so.5").readText()).toEqual("ELF-LIBVLC-5")
            expect(File(outDir, "linux/libvlccore.so.9").readText()).toEqual("ELF-LIBVLCCORE-9")
            expect(File(outDir, "linux/libvlc.so").exists()).toBe(true)
            expect(File(outDir, "linux/plugins/video_output/libgl_plugin.so").isFile).toBe(true)

            val osName = System.getProperty("os.name").orEmpty().lowercase()
            if (osName.contains("mac") || osName.contains("darwin")) {
                val macPlugin = File(outDir, "macos/plugins/${GenericUiVlcOpusFixPluginSource.PLUGIN_STEM}.dylib")
                val macStandalone = File(outDir, "macos/opus_fix_plugins/${GenericUiVlcOpusFixPluginSource.PLUGIN_STEM}.dylib")
                expect(macPlugin.isFile && macPlugin.length() > 0L).toBe(true)
                expect(macStandalone.isFile && macStandalone.length() > 0L).toBe(true)

                val nmOut = ProcessBuilder("nm", "-gU", macPlugin.absolutePath)
                    .redirectErrorStream(true)
                    .start()
                    .let { proc ->
                        val text = proc.inputStream.bufferedReader(Charsets.UTF_8).readText()
                        proc.waitFor()
                        text
                    }
                expect("_vlc_entry__3_0_0f" in nmOut).toBe(true)
                expect("_vlc_entry_license__3_0_0f" in nmOut).toBe(true)
            }

            if (GenericUiVlcBundler.canCompileWindowsOpusFixDll()) {
                val winPlugin = File(outDir, "windows/plugins/codec/${GenericUiVlcOpusFixPluginSource.PLUGIN_STEM}.dll")
                val winStandalone = File(outDir, "windows/opus_fix_plugins/${GenericUiVlcOpusFixPluginSource.PLUGIN_STEM}.dll")
                expect(winPlugin.isFile && winPlugin.length() > 0L).toBe(true)
                expect(winStandalone.isFile && winStandalone.length() > 0L).toBe(true)
                val bytes = winPlugin.readBytes()
                expect(bytes.size > 0x100 && bytes[0] == 'M'.code.toByte() && bytes[1] == 'Z'.code.toByte()).toBe(true)
                expect("vlc_entry__3_0_0f" in String(bytes, Charsets.ISO_8859_1)).toBe(true)
            }

            for (linuxName in GenericUiVlcBundler.expectedLinuxOpusFixPluginNames()) {
                val linuxPlugin = File(outDir, "linux/plugins/codec/$linuxName")
                val linuxStandalone = File(outDir, "linux/opus_fix_plugins/$linuxName")
                expect(linuxPlugin.isFile && linuxPlugin.length() > 0L).toBe(true)
                expect(linuxStandalone.isFile && linuxStandalone.length() > 0L).toBe(true)
                val bytes = linuxPlugin.readBytes()
                expect(bytes.size > 64 &&
                        bytes[0] == 0x7F.toByte() &&
                        bytes[1] == 'E'.code.toByte() &&
                        bytes[2] == 'L'.code.toByte() &&
                        bytes[3] == 'F'.code.toByte()).toBe(true)
            }
        } finally {
            tempRoot.deleteRecursively()
        }
    }
}
