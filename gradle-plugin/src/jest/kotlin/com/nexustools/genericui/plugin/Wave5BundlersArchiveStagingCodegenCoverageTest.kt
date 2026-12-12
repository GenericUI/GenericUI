package com.nexustools.genericui.plugin

import com.nexustools.genericui.plugin.nativebuild.GenericUiArchiveExtractor
import com.nexustools.genericui.plugin.packaging.config.GenericUiPackagingConfig
import com.nexustools.genericui.plugin.packaging.model.ReleaseArchiveEntry
import com.nexustools.genericui.plugin.packaging.model.ReleaseTargetPlatform
import com.nexustools.genericui.plugin.packaging.tasks.GenericUiStagingCollector
import com.nexustools.genericui.plugin.spi.ExtensionIncludedBuildJvmDependency
import com.nexustools.genericui.plugin.spi.ServiceWorkerMessageCodegen
import com.nexustools.knode.jest.dsl.JestSuite
import com.nexustools.knode.jest.dsl.JestSuiteNode
import com.nexustools.knode.jest.dsl.expect
import com.nexustools.knode.jest.dsl.jestSuite
import org.gradle.api.GradleException
import org.gradle.testfixtures.ProjectBuilder
import java.io.ByteArrayOutputStream
import java.io.File
import java.lang.reflect.InvocationTargetException
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.charset.StandardCharsets
import java.nio.file.Files
import java.util.jar.JarEntry
import java.util.jar.JarOutputStream
import java.util.zip.GZIPOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

private fun writeTarEntry(
    out: ByteArrayOutputStream,
    name: String,
    typeFlag: Char,
    data: ByteArray = ByteArray(0),
    mode: Int = 0b110100100, // 0644
    linkName: String = "",
    useBinarySize: Boolean = false
) {
    val hdr = ByteArray(512)
    val nameBytes = name.toByteArray(StandardCharsets.UTF_8)
    System.arraycopy(nameBytes, 0, hdr, 0, minOf(nameBytes.size, 100))
    val modeStr = mode.toString(8).padStart(7, '0') + "\u0000"
    System.arraycopy(modeStr.toByteArray(StandardCharsets.US_ASCII), 0, hdr, 100, 8)
    if (useBinarySize) {
        hdr[124] = 0x80.toByte()
        var v = data.size.toLong()
        for (i in 11 downTo 1) {
            hdr[124 + i] = (v and 0xFF).toByte()
            v = v ushr 8
        }
    } else {
        val sizeStr = data.size.toLong().toString(8).padStart(11, '0') + "\u0000"
        System.arraycopy(sizeStr.toByteArray(StandardCharsets.US_ASCII), 0, hdr, 124, 12)
    }
    hdr[156] = typeFlag.code.toByte()
    if (linkName.isNotEmpty()) {
        val lnBytes = linkName.toByteArray(StandardCharsets.UTF_8)
        System.arraycopy(lnBytes, 0, hdr, 157, minOf(lnBytes.size, 100))
    }
    System.arraycopy("ustar\u0000".toByteArray(StandardCharsets.US_ASCII), 0, hdr, 257, 6)
    System.arraycopy("00".toByteArray(StandardCharsets.US_ASCII), 0, hdr, 263, 2)
    // Checksum
    for (i in 148 until 156) hdr[i] = ' '.code.toByte()
    val sum = hdr.sumOf { it.toInt() and 0xFF }
    val cksumStr = sum.toString(8).padStart(6, '0') + "\u0000 "
    System.arraycopy(cksumStr.toByteArray(StandardCharsets.US_ASCII), 0, hdr, 148, 8)
    out.write(hdr)
    if (data.isNotEmpty()) {
        out.write(data)
        val rem = data.size % 512
        if (rem != 0) out.write(ByteArray(512 - rem))
    }
}

private fun makePaxRecord(key: String, value: String): ByteArray {
    val body = " $key=$value\n"
    var len = body.toByteArray(StandardCharsets.UTF_8).size + 1
    while (true) {
        val full = "$len$body"
        val actual = full.toByteArray(StandardCharsets.UTF_8).size
        if (actual == len) return full.toByteArray(StandardCharsets.UTF_8)
        len = actual
    }
}

private fun invokePrivateHelper(target: Any, name: String, vararg args: Any?): Any? {
    var cls: Class<*>? = target.javaClass
    var m: java.lang.reflect.Method? = null
    while (cls != null && m == null) {
        m = cls.declaredMethods.firstOrNull { it.name == name && it.parameterCount == args.size }
        cls = cls.superclass
    }
    if (m == null) error("Missing $name/${args.size}")
    m.isAccessible = true
    return try {
        m.invoke(target, *args)
    } catch (ex: InvocationTargetException) {
        throw ex.targetException ?: ex
    }
}

private fun makeDummyPeExe(): ByteArray {
    val bytes = ByteArray(0x400)
    val bb = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
    bb.putShort(0, 0x5A4D)
    bb.putInt(0x3C, 0x80)
    bb.putInt(0x80, 0x00004550)
    bb.putShort(0x84, 0x8664.toShort())
    bb.putShort(0x86, 1)
    bb.putShort(0x94, 240)
    val opt = 0x98
    bb.putShort(opt, 0x020B.toShort())
    bb.putInt(opt + 32, 0x1000)
    bb.putInt(opt + 36, 0x200)
    bb.putInt(opt + 56, 0x2000)
    bb.putInt(opt + 60, 0x400)
    val sec = opt + 240
    ".text".toByteArray(Charsets.US_ASCII).forEachIndexed { idx, b -> bytes[sec + idx] = b }
    bb.putInt(sec + 8, 0x100)
    bb.putInt(sec + 12, 0x1000)
    bb.putInt(sec + 16, 0x200)
    bb.putInt(sec + 20, 0x200)
    return bytes
}

@JestSuite
val wave5BundlersArchiveStagingCodegenSuite: JestSuiteNode = jestSuite("Wave5 Bundlers, Archive, Staging & SW Codegen Coverage") {

    it("GenericUiArchiveExtractor covers file:// downloads, SHA-256 checks, TAR/TGZ/ZIP extraction, PAX/GNU long names, and traversal guards", timeoutMs = 30_000L) {
        val tempDir = Files.createTempDirectory("wave5-archive-ext").toFile()
        try {
            // 1. file:// download + SHA-256 match & mismatch & missing source
            val srcPayload = "archive-download-content".toByteArray()
            val srcFile = File(tempDir, "src.bin").apply { writeBytes(srcPayload) }
            val expectedSha = GenericUiArchiveExtractor.sha256Hex(srcPayload)
            val dlOut = File(tempDir, "dl/out.bin")
            GenericUiArchiveExtractor.downloadFile(srcFile.toURI().toString(), dlOut, expectedSha)
            expect(dlOut.readBytes().contentEquals(srcPayload)).toBe(true)

            var badShaErr: GradleException? = null
            try {
                GenericUiArchiveExtractor.downloadFile(srcFile.toURI().toString(), File(tempDir, "dl/bad.bin"), "0000")
            } catch (ex: GradleException) {
                badShaErr = ex
            }
            expect(badShaErr?.message?.contains("SHA-256 verification failed") == true).toBe(true)

            var missingSrcErr: GradleException? = null
            try {
                GenericUiArchiveExtractor.downloadFile(File(tempDir, "nope.bin").toURI().toString(), File(tempDir, "dl/nope.bin"))
            } catch (ex: GradleException) {
                missingSrcErr = ex
            }
            expect(missingSrcErr?.message?.contains("does not exist") == true).toBe(true)

            // 2. .tar with stripComponents, GNU 'L'/'K', PAX 'g'/'x', '5' dir, '0' exec, '1' hardlink, '2' symlink, binary size
            val tarBytes = ByteArrayOutputStream().apply {
                writeTarEntry(this, "root/dir/", '5')
                writeTarEntry(this, "root/dir/run.sh", '0', "#!/bin/sh\necho hi\n".toByteArray(), mode = 0b111101101, useBinarySize = true)
                val longName = "root/dir/" + "a".repeat(110) + ".txt"
                writeTarEntry(this, "././@LongLink", 'L', (longName + "\u0000").toByteArray())
                writeTarEntry(this, "truncated", '0', "long-body".toByteArray())
                writeTarEntry(this, "pax_global", 'g', makePaxRecord("comment", "global"))
                writeTarEntry(this, "pax_entry", 'x', makePaxRecord("path", "root/dir/pax_named.txt"))
                writeTarEntry(this, "ignored_name", '0', "pax-body".toByteArray())
                writeTarEntry(this, "root/dir/hard.sh", '1', linkName = "root/dir/run.sh")
                writeTarEntry(this, "root/dir/sym.sh", '2', linkName = "run.sh")
                write(ByteArray(1024))
            }.toByteArray()

            val tarFile = File(tempDir, "bundle.tar").apply { writeBytes(tarBytes) }
            val tarOut = File(tempDir, "out-tar")
            GenericUiArchiveExtractor.extractArchive(tarFile, tarOut, stripComponents = 1)
            expect(File(tarOut, "dir/run.sh").isFile).toBe(true)
            expect(File(tarOut, "dir/pax_named.txt").readText()).toBe("pax-body")
            expect(File(tarOut, "dir/hard.sh").exists()).toBe(true)

            // .tgz extraction
            val tgzFile = File(tempDir, "bundle.tgz")
            GZIPOutputStream(tgzFile.outputStream().buffered()).use { it.write(tarBytes) }
            val tgzOut = File(tempDir, "out-tgz")
            GenericUiArchiveExtractor.extractArchive(tgzFile, tgzOut, stripComponents = 1)
            expect(File(tgzOut, "dir/run.sh").isFile).toBe(true)

            // 3. Traversal guard in ZIP & unsupported format & missing file
            val evilZip = File(tempDir, "evil.zip")
            ZipOutputStream(evilZip.outputStream().buffered()).use { zos ->
                zos.putNextEntry(ZipEntry("../escape.txt"))
                zos.write("bad".toByteArray())
                zos.closeEntry()
            }
            var traversalErr: GradleException? = null
            try {
                GenericUiArchiveExtractor.extractArchive(evilZip, File(tempDir, "out-evil"))
            } catch (ex: GradleException) {
                traversalErr = ex
            }
            expect(traversalErr?.message?.contains("parent directory traversal") == true).toBe(true)

            val badExt = File(tempDir, "archive.rar").apply { writeText("x") }
            var badExtErr: GradleException? = null
            try {
                GenericUiArchiveExtractor.extractArchive(badExt, File(tempDir, "out-rar"))
            } catch (ex: GradleException) {
                badExtErr = ex
            }
            expect(badExtErr?.message?.contains("Unsupported archive format") == true).toBe(true)
        } finally {
            tempDir.deleteRecursively()
        }
    }

    it("GenericUiStagingCollector resolves metadata and stages macOS app wrappers, existing .app bundles, Windows PE patching, and Linux executables", timeoutMs = 30_000L) {
        val tempDir = Files.createTempDirectory("wave5-staging-collector").toFile()
        try {
            val projDir = File(tempDir, "proj").apply { mkdirs() }
            val iconPng = File(projDir, "assets/icon.png").apply {
                parentFile.mkdirs()
                writeBytes(GenericUiDefaultIconProvider.loadDefaultIconPngBytes(projDir))
            }
            val project = ProjectBuilder.builder().withProjectDir(projDir).build().also {
                it.group = "com.example.wave5"
                it.version = "3.4.5"
            }
            val ext = GenericUiExtension().apply {
                application {
                    baseName = "DemoApp"
                    desktop {
                        icon = "assets/icon.png"
                        linuxCategories = "Utility,Graphics"
                    }
                }
            }
            val metadata = GenericUiStagingCollector.resolveAppMetadata(project, ext)
            expect(metadata.appId).toBe("com.example.wave5.demoapp")
            expect(metadata.version).toBe("3.4.5")
            expect(metadata.iconFile?.canonicalPath).toBe(iconPng.canonicalPath)

            // 1. macOS wrapping standalone files into DemoApp.app
            val macRawDist = File(tempDir, "dist-mac-raw").apply {
                mkdirs()
                File(this, "DemoApp.kexe").writeBytes(byteArrayOf(0xCF.toByte(), 0xFA.toByte(), 0xED.toByte(), 0xFE.toByte(), 0))
            }
            val macWrapped = GenericUiStagingCollector.collectStagedEntries(
                macRawDist, ReleaseTargetPlatform.MACOS, metadata, GenericUiPackagingConfig()
            )
            expect(macWrapped.any { it.normalizedPath == "DemoApp.app/Contents/Info.plist" }).toBe(true)
            expect(macWrapped.any { it.normalizedPath == "DemoApp.app/Contents/MacOS/DemoApp.kexe" }).toBe(true)

            // 2. macOS existing .app bundle preserved with Contents/Helpers executable bits
            val macAppDist = File(tempDir, "dist-mac-app").apply {
                File(this, "DemoApp.app/Contents/Helpers/helper-sw").apply { parentFile.mkdirs(); writeText("#!/bin/sh\n") }
                File(this, "DemoApp.app/Contents/Info.plist").writeText("<plist/>")
            }
            val macPreserved = GenericUiStagingCollector.collectStagedEntries(
                macAppDist, ReleaseTargetPlatform.MACOS, metadata, GenericUiPackagingConfig()
            )
            expect(macPreserved.any { it.normalizedPath.endsWith("Contents/Helpers/helper-sw") && it.posixMode == ReleaseArchiveEntry.MODE_EXEC }).toBe(true)

            // 3. Windows PE patching with override icon path
            val winDist = File(tempDir, "dist-win").apply {
                mkdirs()
                File(this, "DemoApp.exe").writeBytes(makeDummyPeExe())
            }
            val winPkg = GenericUiPackagingConfig().apply {
                windows.patchPeResources = true
                windows.icon = "assets/icon.png"
            }
            val winEntries = GenericUiStagingCollector.collectStagedEntries(
                winDist, ReleaseTargetPlatform.WINDOWS, metadata, winPkg
            )
            expect(winEntries.single().data.size > makeDummyPeExe().size).toBe(true)

            // 4. Linux ELF / Mach-O / MZ / shebang + secondary executable name/suffix detection
            val linuxDist = File(tempDir, "dist-linux").apply {
                mkdirs()
                File(this, "elfbin").writeBytes(byteArrayOf(0x7F, 'E'.code.toByte(), 'L'.code.toByte(), 'F'.code.toByte()))
                File(this, "script").writeText("#!/usr/bin/env bash\n")
                File(this, "worker-sw").writeBytes(byteArrayOf(1, 2, 3))
                File(this, "custom_helper").writeBytes(byteArrayOf(1, 2, 3))
            }
            val linuxEntries = GenericUiStagingCollector.collectStagedEntries(
                linuxDist,
                ReleaseTargetPlatform.LINUX_GTK,
                metadata,
                GenericUiPackagingConfig(),
                secondaryExecutableNames = setOf("custom_helper"),
                secondaryExecutableSuffixes = setOf("-sw")
            )
            expect(linuxEntries.count { it.posixMode == ReleaseArchiveEntry.MODE_EXEC }).toBe(4)
        } finally {
            tempDir.deleteRecursively()
        }
    }

    it("GenericUiVlcBundler stages Windows, macOS, and Linux VLC bundles with plugin filtering and verifies isUpToDate & error paths", timeoutMs = 30_000L) {
        val tempDir = Files.createTempDirectory("wave5-vlc-bundler").toFile()
        try {
            val fakeVlc = File(tempDir, "fake-vlc").apply {
                File(this, "windows/libvlc.dll").apply { parentFile.mkdirs(); writeBytes(ByteArray(32) { 1 }) }
                File(this, "windows/libvlccore.dll").writeBytes(ByteArray(32) { 2 })
                File(this, "windows/plugins/plugins.dat").apply { parentFile.mkdirs(); writeBytes(byteArrayOf(1, 2)) }
                File(this, "windows/plugins/libdirect3d11_plugin.dll").writeBytes(byteArrayOf(3, 4))
                File(this, "windows/plugins/libqt_plugin.dll").writeBytes(byteArrayOf(5, 6))
                File(this, "windows/plugins/skip.jar").writeBytes(byteArrayOf(7))
                File(this, "windows/plugins/codec/libopus_plugin.dll").apply { parentFile.mkdirs(); writeBytes(byteArrayOf(8)) }
                File(this, "windows/plugins/gui/libqt_gui_plugin.dll").apply { parentFile.mkdirs(); writeBytes(byteArrayOf(9)) }

                File(this, "macos/lib/libvlc.5.dylib").apply { parentFile.mkdirs(); writeBytes(ByteArray(24) { 1 }) }
                File(this, "macos/lib/libvlccore.9.dylib").writeBytes(ByteArray(24) { 2 })
                File(this, "macos/plugins/video_output/libgl_plugin.dylib").apply { parentFile.mkdirs(); writeBytes(byteArrayOf(3)) }

                File(this, "linux/lib/libvlc.so.5").apply { parentFile.mkdirs(); writeBytes(ByteArray(24) { 1 }) }
                File(this, "linux/lib/libvlccore.so.9").writeBytes(ByteArray(24) { 2 })
                File(this, "linux/lib/vlc/plugins/access/libfile_plugin.so").apply { parentFile.mkdirs(); writeBytes(byteArrayOf(4)) }
            }

            // Disabled mode
            val disabledOut = File(tempDir, "out-disabled")
            GenericUiVlcBundler.stage(disabledOut, bundleVlcOnDesktop = false, enableVlcHdrToneMapping = false, enableVlcHardwareDecode = false)
            expect(GenericUiVlcBundler.isUpToDate(disabledOut, false, null, false, emptySet())).toBe(true)

            // Full explicit multi-platform stage (Windows, macOS, Linux)
            val stagedOut = File(tempDir, "out-staged")
            GenericUiVlcBundler.stage(
                outDir = stagedOut,
                bundleVlcOnDesktop = true,
                enableVlcHdrToneMapping = true,
                enableVlcHardwareDecode = true,
                explicitDir = fakeVlc,
                searchSystem = false,
                targetPlatforms = setOf("windows", "macos", "linux")
            )
            expect(File(stagedOut, "windows/libvlc.dll").isFile).toBe(true)
            expect(File(stagedOut, "windows/plugins/libdirect3d11_plugin.dll").isFile).toBe(true)
            expect(File(stagedOut, "windows/plugins/libqt_plugin.dll").exists()).toBe(false)
            expect(File(stagedOut, "windows/plugins/skip.jar").exists()).toBe(false)
            expect(File(stagedOut, "windows/plugins/codec/libopus_plugin.dll").isFile).toBe(true)
            expect(File(stagedOut, "windows/plugins/gui/libqt_gui_plugin.dll").exists()).toBe(false)
            expect(File(stagedOut, "macos/libvlc.5.dylib").isFile).toBe(true)
            expect(File(stagedOut, "macos/plugins/video_output/libgl_plugin.dylib").isFile).toBe(true)
            expect(File(stagedOut, "linux/libvlc.so.5").isFile).toBe(true)
            expect(File(stagedOut, "linux/plugins/access/libfile_plugin.so").isFile).toBe(true)

            // Unsupported platform throws GradleException
            var badPlatErr: GradleException? = null
            try {
                GenericUiVlcBundler.stage(File(tempDir, "bad"), true, false, false, fakeVlc, false, setOf("solaris"))
            } catch (ex: GradleException) {
                badPlatErr = ex
            }
            expect(badPlatErr?.message?.contains("Unsupported LibVLC target platform") == true).toBe(true)

            // Missing VLC directory throws GradleException
            var missingVlcErr: GradleException? = null
            try {
                GenericUiVlcBundler.stage(File(tempDir, "miss"), true, false, false, File(tempDir, "empty-vlc"), false, setOf("windows"))
            } catch (ex: GradleException) {
                missingVlcErr = ex
            }
            expect(missingVlcErr?.message?.contains("Real LibVLC native libraries") == true).toBe(true)
        } finally {
            tempDir.deleteRecursively()
        }
    }

    it("GenericUiWebDistributionTask packages PWA manifest, service worker plugins/binaries, resources.json, and stylesheets", timeoutMs = 30_000L) {
        val tempDir = Files.createTempDirectory("wave5-web-dist").toFile()
        try {
            val resDir = File(tempDir, "src/commonMain/resources").apply { mkdirs() }
            File(resDir, "styles/main.css").apply { parentFile.mkdirs(); writeText("body { color: #111; }") }
            File(resDir, "images/hero.jpg").apply { parentFile.mkdirs(); writeBytes(byteArrayOf(1, 2, 3)) }
            File(resDir, "font/ui.woff2").apply { parentFile.mkdirs(); writeBytes(byteArrayOf(4, 5)) }
            File(resDir, "raw/info.txt").apply { parentFile.mkdirs(); writeText("hello") }
            File(resDir, "xml/prefs.xml").apply { parentFile.mkdirs(); writeText("<p/>") }
            File(resDir, "layout/view.xml").apply { parentFile.mkdirs(); writeText("<v/>") }
            File(resDir, "menu/nav.xml").apply { parentFile.mkdirs(); writeText("<m/>") }
            File(resDir, "gui/ext/ui/video/drawable/play.svg").apply { parentFile.mkdirs(); writeText("<svg/>") }

            val swPluginFile = File(tempDir, "external-sw-plugin.js").apply { writeText("console.log('sw');") }
            val jsDistDir = File(tempDir, "js-dist").apply {
                mkdirs()
                File(this, "app.js").writeText("console.log('app');")
                File(this, "worker.sw.js").writeText("console.log('sw-bin');")
                File(this, "worker.sw.wasm").writeBytes(byteArrayOf(0, 0x61, 0x73, 0x6D))
            }
            val outDir = File(tempDir, "build/dist/web")

            val project = ProjectBuilder.builder().withProjectDir(tempDir).build()
            val task = project.tasks.register("webDistWave5", GenericUiWebDistributionTask::class.java).get().apply {
                projectRootPath.set(tempDir.absolutePath)
                projectBuildPath.set(File(tempDir, "build").absolutePath)
                baseName.set("app")
                appName.set("Wave5 Web")
                allowInstallAsWebApp.set(true)
                manifestEnabled.set(true)
                manifestIcons.set(listOf(GenericUiWebManifestIconSpec("icons/icon-192.png", "192x192", "image/png")))
                buildVariant.set("development")
                globalStyleSheet.set("styles/main.css")
                serviceWorkerEnabled.set(true)
                serviceWorkerPluginPaths.set(listOf(swPluginFile.absolutePath, "custom/rel-plugin.js"))
                serviceWorkerInlinePlugins.set(mapOf("gui/sw-plugins/inline.js" to "self.x = 1;"))
                serviceWorkerBinaryBaseNames.set(listOf("worker"))
                serviceWorkerOfflineUrls.set(listOf("offline/help.html"))
                jsOutputDirs.from(jsDistDir)
                outputDirectory.set(outDir)
            }
            task.packageWebDistribution()

            expect(File(outDir, "index.html").isFile).toBe(true)
            expect(File(outDir, "manifest.webmanifest").isFile).toBe(true)
            expect(File(outDir, "resources.json").isFile).toBe(true)
            expect(File(outDir, "serviceworker.js").isFile).toBe(true)
            expect(File(outDir, "gui/sw-plugins/external-sw-plugin.js").isFile).toBe(true)
            expect(File(outDir, "gui/sw-plugins/inline.js").isFile).toBe(true)

            val manifestJson = File(outDir, "resources.json").readText()
            expect(manifestJson.contains("image/jpeg")).toBe(true)
            expect(manifestJson.contains("font/woff2")).toBe(true)
            expect(manifestJson.contains("text/css")).toBe(true)
        } finally {
            tempDir.deleteRecursively()
        }
    }

    it("GenericUiPackageSwingJarTask covers build/libs JAR fallback, GeneratedSwingMain scan, and JVM runtime resolution", timeoutMs = 30_000L) {
        val tempDir = Files.createTempDirectory("wave5-swing-jar").toFile()
        try {
            val rootDir = File(tempDir, "app").apply { mkdirs() }
            val buildDir = File(rootDir, "build").apply { mkdirs() }
            val workDir = File(tempDir, "work").apply { mkdirs() }
            val project = ProjectBuilder.builder().withProjectDir(rootDir).build()
            val task = project.tasks.register("swingJarWave5", GenericUiPackageSwingJarTask::class.java).get()

            // 1. Missing classes throws GradleException
            var emptyErr: Throwable? = null
            try {
                invokePrivateHelper(task, "collectAppJvmClassesAndResourcesJar", buildDir, rootDir, workDir)
            } catch (ex: GradleException) {
                emptyErr = ex
            }
            expect(emptyErr?.message?.contains("No compiled JVM .class files") == true).toBe(true)

            // 2. Fallback to build/libs/*.jar + hierarchical resource staging exclusions
            val libJar = File(buildDir, "libs/app-jvm.jar").apply {
                parentFile.mkdirs()
                JarOutputStream(outputStream().buffered()).use { jos ->
                    jos.putNextEntry(JarEntry("com/example/App.class"))
                    jos.write(byteArrayOf(0xCA.toByte(), 0xFE.toByte(), 0xBA.toByte(), 0xBE.toByte()))
                    jos.closeEntry()
                    jos.putNextEntry(JarEntry("module-info.class"))
                    jos.write(byteArrayOf(0))
                    jos.closeEntry()
                }
            }
            expect(libJar.isFile).toBe(true)
            File(buildDir, "generated/genericui/resources/backends/web/assets/ignored.txt").apply { parentFile.mkdirs(); writeText("skip") }
            File(buildDir, "generated/genericui/resources/backends/web/genericui-resources.json").writeText("[]")
            File(buildDir, "generated/genericui/resources/backends/web/keep.txt").writeText("keep")

            val collectedJar = invokePrivateHelper(task, "collectAppJvmClassesAndResourcesJar", buildDir, rootDir, workDir) as File
            expect(collectedJar.isFile && collectedJar.length() > 0L).toBe(true)

            // 3. resolveEffectiveMainClass scanning buildDir/classes/kotlin/jvm/main/GeneratedSwingMain.class
            val genMainCls = File(buildDir, "classes/kotlin/jvm/main/com/example/gen/GeneratedSwingMain.class").apply {
                parentFile.mkdirs()
                writeBytes(byteArrayOf(0xCA.toByte(), 0xFE.toByte(), 0xBA.toByte(), 0xBE.toByte()))
            }
            expect(genMainCls.isFile).toBe(true)
            expect(task.resolveEffectiveMainClass(buildDir, collectedJar)).toBe("com.example.gen.GeneratedSwingMain")

            // 4. resolveJvmRuntimeJars with jvmRuntimeClasspath + includedBuildJvmDependencySpecs
            val rtJar = File(tempDir, "dep-lib.jar").apply { writeBytes(libJar.readBytes()) }
            val srcJar = File(tempDir, "dep-lib-sources.jar").apply { writeBytes(libJar.readBytes()) }
            val cfg = project.configurations.create("jvmRuntimeClasspath")
            project.dependencies.add(cfg.name, project.files(rtJar, srcJar))
            val fakeIncDir = File(rootDir, "lib/Wave5Ext").apply {
                File(this, "sub/build/classes/kotlin/jvm/main/com/wave5/Sub.class").apply {
                    parentFile.mkdirs()
                    writeBytes(byteArrayOf(0xCA.toByte(), 0xFE.toByte(), 0xBA.toByte(), 0xBE.toByte()))
                }
            }
            expect(fakeIncDir.isDirectory).toBe(true)
            task.includedBuildJvmDependencySpecs.set(
                listOf(ExtensionIncludedBuildJvmDependency("Wave5Ext", "com.wave5", listOf(":sub")).toJsonString())
            )
            @Suppress("UNCHECKED_CAST")
            val resolvedJars = invokePrivateHelper(task, "resolveJvmRuntimeJars", workDir, rootDir) as List<File>
            expect(resolvedJars.any { it.name == "dep-lib.jar" }).toBe(true)
            expect(resolvedJars.any { it.name == "dep-lib-sources.jar" }).toBe(false)
        } finally {
            tempDir.deleteRecursively()
        }
    }

    it("ServiceWorkerMessageCodegen generates codecs with comments/raw-strings/nested/enum/collections and validates invalid types", timeoutMs = 30_000L) {
        val tempDir = Files.createTempDirectory("wave5-sw-codegen").toFile()
        try {
            val srcDir = File(tempDir, "src").apply { mkdirs() }
            val outDir = File(tempDir, "out").apply { mkdirs() }
            val stale = File(outDir, "com/example/OldServiceWorkerCodec.kt").apply {
                parentFile.mkdirs()
                writeText("object OldServiceWorkerCodec")
            }

            File(srcDir, "SwModels.kt").writeText(
                """
                package com.example.sw

                import com.nexustools.genericui.ext.serviceworker.ServiceWorkerMessage

                // @ServiceWorkerMessage data class IgnoredLine(val x: Int)
                /* /* nested */ @ServiceWorkerMessage data class IgnoredBlock(val x: Int) */
                const val SAMPLE = ${"\"\"\""}@ServiceWorkerMessage data class IgnoredRaw(val x: Int)${"\"\"\""}
                const val QUOTE_CH = '\''

                enum class Priority { LOW, HIGH }

                @ServiceWorkerMessage
                data class SwHeader(val tag: String, val code: Int = 1)

                @ServiceWorkerMessage
                data class SwCommand(
                    val ok: Boolean,
                    val count: Int,
                    val ts: Long,
                    val ratio: Float,
                    val score: Double,
                    val body: String,
                    val rawBin: BinaryValue,
                    val prio: Priority,
                    val hdr: SwHeader,
                    val tags: List<String>,
                    val headers: Set<SwHeader>,
                    val props: Map<String, Int>,
                    val optNote: String? = null
                )
                """.trimIndent()
            )

            val emitted = ServiceWorkerMessageCodegen.generateCodecSources(listOf(srcDir), outDir, "com.example.sw.gen")
            expect(stale.exists()).toBe(false)
            expect(emitted.any { it.name == "SwCommandServiceWorkerCodec.kt" }).toBe(true)
            expect(emitted.any { it.name == "GeneratedServiceWorkerCodecRegistrar.kt" }).toBe(true)

            val codecFile = File(outDir, "com/example/sw/SwCommandServiceWorkerCodec.kt")
            val codecText = codecFile.readText()
            expect(codecText.contains("object SwCommandServiceWorkerCodec")).toBe(true)
            expect(codecText.contains("com.example.sw.Priority.entries.firstOrNull")).toBe(true)
            expect(codecText.contains("com.example.sw.SwHeaderServiceWorkerCodec.encode")).toBe(true)

            // Re-run preserves timestamps when content unchanged
            val mtime = codecFile.lastModified()
            ServiceWorkerMessageCodegen.generateCodecSources(listOf(srcDir), outDir, "com.example.sw.gen")
            expect(codecFile.lastModified()).toBe(mtime)

            // Unsupported property type throws IllegalArgumentException
            val badSrc = File(tempDir, "bad-src").apply {
                mkdirs()
                File(this, "Bad.kt").writeText(
                    """
                    package com.example.bad
                    import com.nexustools.genericui.ext.serviceworker.ServiceWorkerMessage
                    @ServiceWorkerMessage
                    data class BadSw(val id: java.util.UUID)
                    """.trimIndent()
                )
            }
            var badErr: IllegalArgumentException? = null
            try {
                ServiceWorkerMessageCodegen.generateCodecSources(listOf(badSrc), File(tempDir, "bad-out"), "com.example.bad")
            } catch (ex: IllegalArgumentException) {
                badErr = ex
            }
            expect(badErr).toBeNotNull()
        } finally {
            tempDir.deleteRecursively()
        }
    }
}
