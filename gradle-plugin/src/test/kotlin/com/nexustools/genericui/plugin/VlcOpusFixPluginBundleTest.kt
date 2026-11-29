package com.nexustools.genericui.plugin

import org.gradle.testfixtures.ProjectBuilder
import java.io.File
import java.nio.file.Files
import com.nexustools.knode.jest.dsl.JestSuite
import com.nexustools.knode.jest.dsl.JestSuiteNode
import com.nexustools.knode.jest.dsl.jestSuite

@JestSuite
val vlcOpusFixPluginBundleSuite: JestSuiteNode = jestSuite("VlcOpusFixPluginBundleTest") {

    it("VlcNativeBundleTask compiles and stages libgenericui_opus_fix_plugin for available desktop targets") {

        val tempRoot = Files.createTempDirectory("genericui-opus-fix-bundle-test").toFile()
        try {
            val project = ProjectBuilder.builder().withProjectDir(tempRoot).build()
            val outDir = File(tempRoot, "vlc-bundle")
            val task = project.tasks.register("testBundleVlcOpusFix", VlcNativeBundleTask::class.java) {
                bundleVlcOnDesktop.set(true)
                outputDirectory.set(outDir)
            }.get()

            task.stageVlcRuntimeBinaries()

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

            if (VlcNativeBundleTask.canCompileWindowsOpusFixDll()) {
                val winPlugin = File(outDir, "windows/plugins/codec/${GenericUiVlcOpusFixPluginSource.PLUGIN_STEM}.dll")
                val winStandalone = File(outDir, "windows/opus_fix_plugins/${GenericUiVlcOpusFixPluginSource.PLUGIN_STEM}.dll")
                expect(winPlugin.isFile && winPlugin.length() > 0L).toBe(true)
                expect(winStandalone.isFile && winStandalone.length() > 0L).toBe(true)
                val bytes = winPlugin.readBytes()
                expect(bytes.size > 0x100 && bytes[0] == 'M'.code.toByte() && bytes[1] == 'Z'.code.toByte()).toBe(true)
                expect("vlc_entry__3_0_0f" in String(bytes, Charsets.ISO_8859_1)).toBe(true)
            }

            for (linuxName in VlcNativeBundleTask.expectedLinuxOpusFixPluginNames()) {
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
