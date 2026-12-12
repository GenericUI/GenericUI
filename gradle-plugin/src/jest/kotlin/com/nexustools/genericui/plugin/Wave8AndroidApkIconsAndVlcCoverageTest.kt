package com.nexustools.genericui.plugin

import com.nexustools.knode.jest.dsl.JestSuite
import com.nexustools.knode.jest.dsl.JestSuiteNode
import com.nexustools.knode.jest.dsl.expect
import com.nexustools.knode.jest.dsl.jestSuite
import org.gradle.api.GradleException
import org.gradle.testfixtures.ProjectBuilder
import java.awt.image.BufferedImage
import java.io.ByteArrayOutputStream
import java.io.File
import java.lang.reflect.InvocationTargetException
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.file.Files
import java.util.jar.JarEntry
import java.util.jar.JarOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import javax.imageio.ImageIO

private fun wave8ApkUnwrap(block: () -> Unit): Throwable? = try {
    block()
    null
} catch (ex: InvocationTargetException) {
    ex.targetException ?: ex
} catch (ex: Throwable) {
    ex
}

private fun wave8ApkPe64NoopBytes(): ByteArray {
    val buf = ByteArray(0x400)
    val bb = ByteBuffer.wrap(buf).order(ByteOrder.LITTLE_ENDIAN)
    buf[0] = 'M'.code.toByte()
    buf[1] = 'Z'.code.toByte()
    bb.putInt(0x3C, 0x80)
    buf[0x80] = 'P'.code.toByte()
    buf[0x81] = 'E'.code.toByte()
    bb.putShort(0x84, 0x8664.toShort())
    bb.putShort(0x86, 1)
    bb.putShort(0x94, 240)
    bb.putShort(0x96, 0x0022)
    val opt = 0x98
    bb.putShort(opt, 0x020B)
    buf[opt + 2] = 14
    bb.putInt(opt + 4, 0x200)
    bb.putInt(opt + 16, 0x1000)
    bb.putInt(opt + 20, 0x1000)
    bb.putLong(opt + 24, 0x140000000L)
    bb.putInt(opt + 32, 0x1000)
    bb.putInt(opt + 36, 0x200)
    bb.putShort(opt + 40, 6)
    bb.putShort(opt + 48, 6)
    bb.putInt(opt + 56, 0x2000)
    bb.putInt(opt + 60, 0x200)
    bb.putShort(opt + 68, 3)
    bb.putShort(opt + 70, 0x8160.toShort())
    bb.putLong(opt + 72, 0x100000L)
    bb.putLong(opt + 80, 0x1000L)
    bb.putLong(opt + 88, 0x100000L)
    bb.putLong(opt + 96, 0x1000L)
    bb.putInt(opt + 108, 16)
    val sec = opt + 240
    ".text".toByteArray(Charsets.US_ASCII).forEachIndexed { idx, b -> buf[sec + idx] = b }
    bb.putInt(sec + 8, 0x100)
    bb.putInt(sec + 12, 0x1000)
    bb.putInt(sec + 16, 0x200)
    bb.putInt(sec + 20, 0x200)
    bb.putInt(sec + 36, 0x60000020)
    buf[0x200] = 0x31
    buf[0x201] = 0xC0.toByte()
    buf[0x202] = 0xC3.toByte()
    return buf
}

private fun wave8WriteApkNoopTool(binDir: File, baseName: String): File {
    val isWin = System.getProperty("os.name").orEmpty().lowercase().contains("win")
    val file = File(binDir, if (isWin) "$baseName.exe" else baseName)
    file.parentFile?.mkdirs()
    if (isWin) {
        file.writeBytes(wave8ApkPe64NoopBytes())
    } else {
        file.writeText("#!/bin/sh\nexit 0\n", Charsets.UTF_8)
        file.setExecutable(true, false)
    }
    return file
}

private fun wave8BuildPngBytes(size: Int): ByteArray {
    val img = BufferedImage(size, size, BufferedImage.TYPE_INT_ARGB)
    val baos = ByteArrayOutputStream()
    ImageIO.write(img, "png", baos)
    return baos.toByteArray()
}

private fun wave8BuildIcnsBytes(pngBytes: ByteArray): ByteArray {
    val totalLen = 8 + 8 + pngBytes.size
    val out = ByteArray(totalLen)
    val bb = ByteBuffer.wrap(out).order(ByteOrder.BIG_ENDIAN)
    "icns".toByteArray(Charsets.US_ASCII).copyInto(out, 0)
    bb.putInt(4, totalLen)
    "ic07".toByteArray(Charsets.US_ASCII).copyInto(out, 8)
    bb.putInt(12, 8 + pngBytes.size)
    pngBytes.copyInto(out, 16)
    return out
}

@JestSuite
val wave8AndroidApkIconsAndVlcSuite: JestSuiteNode = jestSuite("Wave8 Android APK, Icons & VLC Coverage") {

    it("GenericUiPackageAndroidApkTask covers SDK/build-tools resolution, aapt2 compile/link, R.java compilation, and module AAR/JAR resolution", timeoutMs = 45_000L) {
        val tempDir = Files.createTempDirectory("wave8_apk_").toFile()
        try {
            val rootDir = File(tempDir, "root").apply { mkdirs() }
            val guiLibDir = File(rootDir, "lib/GenericUI").apply { mkdirs() }
            val modAndroidJar = File(
                guiLibDir,
                "common/build/intermediates/runtime_library_classes_jar/androidMain/bundleAndroidMainClassesToRuntimeJar/classes.jar"
            ).apply {
                parentFile?.mkdirs()
                JarOutputStream(outputStream().buffered()).use { jos ->
                    jos.putNextEntry(JarEntry("com/nexustools/genericui/Dummy.class"))
                    jos.write(byteArrayOf(0xCA.toByte(), 0xFE.toByte(), 0xBA.toByte(), 0xBE.toByte()))
                    jos.closeEntry()
                }
            }
            expect(modAndroidJar.isFile).toBe(true)

            val rootProj = ProjectBuilder.builder().withProjectDir(rootDir).withName("RootApp").build()
            val subDir = File(rootDir, "sub").apply { mkdirs() }
            File(subDir, "build/classes/kotlin/android/main/com/w8/Sub.class").apply {
                parentFile?.mkdirs()
                writeBytes(byteArrayOf(0xCA.toByte(), 0xFE.toByte(), 0xBA.toByte(), 0xBE.toByte()))
            }
            val subProj = ProjectBuilder.builder().withProjectDir(subDir).withName("sub").withParent(rootProj).build()
            val appDir = File(rootDir, "app").apply { mkdirs() }
            val appProj = ProjectBuilder.builder().withProjectDir(appDir).withName("app").withParent(rootProj).build()

            val sdkDir = File(tempDir, "android-sdk").apply { mkdirs() }
            val btDir = File(sdkDir, "build-tools/35.0.0").apply { mkdirs() }
            val aapt2 = wave8WriteApkNoopTool(btDir, "aapt2")
            wave8WriteApkNoopTool(btDir, "zipalign")
            File(btDir, "lib/d8.jar").apply { parentFile?.mkdirs(); writeBytes(byteArrayOf(0x50, 0x4B, 0x05, 0x06) + ByteArray(18)) }
            File(btDir, "lib/apksigner.jar").apply { parentFile?.mkdirs(); writeBytes(byteArrayOf(0x50, 0x4B, 0x05, 0x06) + ByteArray(18)) }
            val androidJar = File(sdkDir, "platforms/android-35/android.jar").apply {
                parentFile?.mkdirs()
                writeBytes(byteArrayOf(0x50, 0x4B, 0x05, 0x06) + ByteArray(18))
            }
            File(appDir, "local.properties").writeText("sdk.dir=${sdkDir.absolutePath.replace("\\", "\\\\")}\n")

            val task = appProj.tasks.register("pkgApkW8", GenericUiPackageAndroidApkTask::class.java).get().apply {
                projectRootPath.set(appDir.absolutePath)
                includedBuildRootPaths.set(listOf(guiLibDir.absolutePath))
                androidEnabled.set(true)
                buildVariant.set("development")
                appId.set("com.w8.app")
                baseName.set("W8App")
                appVersion.set("1.2.3")
                compileSdk.set(35)
                minSdk.set(24)
                targetSdk.set(35)
            }

            // resolveBuildTools & missing errors
            val cls = GenericUiPackageAndroidApkTask::class.java
            val resolveBuildTools = cls.getDeclaredMethod("resolveBuildTools", File::class.java, Int::class.javaPrimitiveType)
                .apply { isAccessible = true }
            val tools = resolveBuildTools.invoke(task, sdkDir, 35)
            expect(tools != null).toBe(true)

            val emptySdk = File(tempDir, "empty-sdk").apply { mkdirs() }
            expect(wave8ApkUnwrap { resolveBuildTools.invoke(task, emptySdk, 35) } is GradleException).toBe(true)

            val noPlatformSdk = File(tempDir, "no-plat-sdk").apply { mkdirs() }
            File(noPlatformSdk, "build-tools/35.0.0/lib").mkdirs()
            wave8WriteApkNoopTool(File(noPlatformSdk, "build-tools/35.0.0"), "aapt2")
            wave8WriteApkNoopTool(File(noPlatformSdk, "build-tools/35.0.0"), "zipalign")
            File(noPlatformSdk, "build-tools/35.0.0/lib/d8.jar").writeBytes(byteArrayOf(1))
            File(noPlatformSdk, "build-tools/35.0.0/lib/apksigner.jar").writeBytes(byteArrayOf(1))
            expect(wave8ApkUnwrap { resolveBuildTools.invoke(task, noPlatformSdk, 35) } is GradleException).toBe(true)

            // resolveRuntimeJarsAndAars & resolveModuleAndroidClassesJars
            appProj.configurations.create("androidRuntimeClasspath")
            appProj.dependencies.add("androidRuntimeClasspath", subProj)
            val resolvedModules = task.resolveModuleAndroidClassesJars(
                modulePaths = listOf(":common", ":GenericUI:common", ":sub", ""),
                rootDir = appDir,
                moduleJarsDir = File(tempDir, "mod-jars").apply { mkdirs() }
            )
            expect(resolvedModules.any { it.name == "classes.jar" }).toBe(true)
            expect(resolvedModules.any { it.name == "sub-android-classes.jar" }).toBe(true)

            val resolveRuntime = cls.getDeclaredMethod("resolveRuntimeJarsAndAars", File::class.java, File::class.java)
                .apply { isAccessible = true }
            val pair = resolveRuntime.invoke(task, File(tempDir, "rt-work").apply { mkdirs() }, appDir) as Pair<*, *>
            expect(pair.first is List<*> && pair.second is List<*>).toBe(true)

            // compileResourcesWithAapt2 + linkResourcesWithAapt2 + compileRJavaToJar
            val aarResDir = File(tempDir, "aar-res").apply { mkdirs() }
            File(aarResDir, "values/strings.xml").apply { parentFile?.mkdirs(); writeText("<resources/>") }
            val appResDir = File(tempDir, "app-res").apply { mkdirs() }
            File(appResDir, "values/app.xml").apply { parentFile?.mkdirs(); writeText("<resources/>") }
            val compiledResDir = File(tempDir, "compiled-res").apply { mkdirs() }
            File(compiledResDir, "aar-000-demo.flata").writeBytes(byteArrayOf(1, 2, 3))
            File(compiledResDir, "app-res.flata").writeBytes(byteArrayOf(4, 5, 6))

            val fakeAar = GenericUiPackageAndroidApkTask.ExtractedAar(
                name = "demo",
                packageName = "com.w8.aarlib",
                classesJars = emptyList(),
                resDir = aarResDir,
                assetsDir = null,
                jniDir = null
            )

            val compileRes = cls.getDeclaredMethod(
                "compileResourcesWithAapt2",
                File::class.java,
                List::class.java,
                File::class.java,
                File::class.java
            ).apply { isAccessible = true }
            val compiledPair = compileRes.invoke(task, aapt2, listOf(fakeAar), appResDir, compiledResDir) as Pair<*, *>
            expect((compiledPair.first as List<*>).size).toBe(1)
            expect(compiledPair.second != null).toBe(true)

            // Missing flata triggers legacy fallback and throws GradleException
            val missingCompiledDir = File(tempDir, "missing-compiled").apply { mkdirs() }
            expect(
                wave8ApkUnwrap {
                    compileRes.invoke(task, aapt2, listOf(fakeAar), appResDir, missingCompiledDir)
                } is GradleException
            ).toBe(true)

            // linkResourcesWithAapt2
            val manifestFile = File(tempDir, "AndroidManifest.xml").apply {
                writeText("""<manifest package="com.w8.manifest"><application/></manifest>""")
            }
            val rJavaDir = File(tempDir, "r-java").apply { mkdirs() }
            val linkedAp = File(tempDir, "linked.ap_").apply {
                ZipOutputStream(outputStream().buffered()).use { zos ->
                    zos.putNextEntry(ZipEntry("AndroidManifest.xml"))
                    zos.write("<manifest/>".toByteArray())
                    zos.closeEntry()
                }
            }
            val linkRes = cls.getDeclaredMethod(
                "linkResourcesWithAapt2",
                File::class.java,
                File::class.java,
                File::class.java,
                String::class.java,
                Int::class.javaPrimitiveType,
                String::class.java,
                Int::class.javaPrimitiveType,
                Int::class.javaPrimitiveType,
                List::class.java,
                List::class.java,
                File::class.java,
                File::class.java,
                File::class.java,
                File::class.java
            ).apply { isAccessible = true }
            linkRes.invoke(
                task,
                aapt2,
                androidJar,
                manifestFile,
                "com.w8.app",
                1,
                "1.2.3",
                24,
                35,
                listOf(fakeAar),
                listOf(File(compiledResDir, "aar-000-demo.flata")),
                File(compiledResDir, "app-res.flata"),
                rJavaDir,
                linkedAp,
                tempDir
            )

            // compileRJavaToJar with real R.java
            File(rJavaDir, "com/w8/app/R.java").apply {
                parentFile?.mkdirs()
                writeText("package com.w8.app; public final class R { public static final class string { public static final int app_name = 1; } }")
            }
            val rClassesDir = File(tempDir, "r-classes").apply { mkdirs() }
            val rJarFile = File(tempDir, "r-classes.jar")
            val compileRJava = cls.getDeclaredMethod(
                "compileRJavaToJar",
                File::class.java,
                File::class.java,
                File::class.java,
                File::class.java
            ).apply { isAccessible = true }
            compileRJava.invoke(task, rJavaDir, rClassesDir, rJarFile, tempDir)
            expect(rJarFile.isFile && rJarFile.length() > 0L).toBe(true)

            // compileRJavaToJar with empty dir returns early
            val emptyRJar = File(tempDir, "empty-r.jar")
            compileRJava.invoke(task, File(tempDir, "empty-rjava").apply { mkdirs() }, rClassesDir, emptyRJar, tempDir)
            expect(emptyRJar.exists()).toBe(false)
        } finally {
            tempDir.deleteRecursively()
        }
    }

    it("GenericUiDefaultIconProvider covers repo/classpath fallbacks, ICNS/ICO decoding, and full SVG path & color parser", timeoutMs = 45_000L) {
        val tempDir = Files.createTempDirectory("wave8_icons_").toFile()
        try {
            // 1. Valid repo icon files (svg, png, ico)
            val validRepo = File(tempDir, "valid-repo").apply { mkdirs() }
            File(validRepo, "icon.svg").writeText(
                """<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 64 64"><rect width="64" height="64" fill="#123"/></svg>"""
            )
            val validPng = wave8BuildPngBytes(32)
            File(validRepo, "icon.png").writeBytes(validPng)
            expect(GenericUiDefaultIconProvider.loadDefaultIconSvgText(validRepo).contains("<svg")).toBe(true)
            expect(GenericUiDefaultIconProvider.loadDefaultIconPngBytes(validRepo).size).toBe(validPng.size)

            // 2. Corrupted repo icon files fall back cleanly to classpath resources
            val corruptRepo = File(tempDir, "corrupt-repo").apply { mkdirs() }
            File(corruptRepo, "icon.svg").writeText("not-an-svg")
            File(corruptRepo, "icon.png").writeBytes(byteArrayOf(1, 2, 3))
            File(corruptRepo, "icon.ico").writeBytes(byteArrayOf(1, 2, 3))
            expect(GenericUiDefaultIconProvider.loadDefaultIconSvgText(corruptRepo).contains("<svg")).toBe(true)
            expect(GenericUiDefaultIconProvider.loadDefaultIconPngBytes(corruptRepo).size > 8).toBe(true)
            expect(GenericUiDefaultIconProvider.loadDefaultIconIcoBytes(corruptRepo).size > 22).toBe(true)

            // 3. Complex SVG exercising M/m/L/l/H/h/V/v/Q/q/T/t/C/c/S/s/A/a/Z/z, #RGB, #AARRGGBB, currentColor, polygon, polyline
            val complexSvg = """
                <svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 128 128">
                  <rect x="0" y="0" width="128" height="128" fill="#1a2" />
                  <circle cx="64" cy="64" r="40" fill="#80ff0088" stroke="currentColor" stroke-width="2" />
                  <polygon points="10,10 50,10 30,45" fill="red" />
                  <polyline points="5,5 20,20 35,5" stroke="#112233" fill="none" />
                  <path d="M 10 10 m 5 5 L 30 20 l 10 5 H 55 h 5 V 40 v 10 Q 70 20 80 50 q 5 -10 10 0 T 100 60 t 5 5 C 100 80 90 90 80 85 c -5 -5 -10 5 -15 0 S 40 90 30 80 s -5 -10 -10 -5 A 15 10 30 0 1 15 60 a 10 10 0 1 0 5 -10 Z" fill="#336699" stroke="transparent" />
                </svg>
            """.trimIndent()
            val complexSvgFile = File(tempDir, "complex.svg").apply { writeText(complexSvg) }
            val renderedComplex = GenericUiDefaultIconProvider.decodeImageFromFile(complexSvgFile)
            expect(renderedComplex != null).toBe(true)
            expect(renderedComplex!!.width).toBe(512)
            expect(renderedComplex.height).toBe(512)

            val renderedPng512 = GenericUiDefaultIconProvider.ensurePngFromSourceOrDefault(
                sourceIconFile = complexSvgFile,
                projectRootDir = null,
                outputDir = File(tempDir, "svg-png-out"),
                fileName = "icon-512.png"
            )
            expect(renderedPng512.isFile && renderedPng512.length() > 8L).toBe(true)

            // 4. decodeImageFromFile for svg, ico, icns, and non-ico fallback
            val icnsFile = File(tempDir, "test.icns").apply { writeBytes(wave8BuildIcnsBytes(validPng)) }
            val icoFile = File(tempDir, "test.ico").apply { writeBytes(GenericUiDefaultIconProvider.loadDefaultIconIcoBytes(null)) }
            val badIcoFile = File(tempDir, "bad.ico").apply { writeBytes(validPng) }

            expect(GenericUiDefaultIconProvider.decodeImageFromFile(complexSvgFile) != null).toBe(true)
            expect(GenericUiDefaultIconProvider.decodeImageFromFile(icnsFile) != null).toBe(true)
            expect(GenericUiDefaultIconProvider.decodeImageFromFile(icoFile) != null).toBe(true)
            expect(GenericUiDefaultIconProvider.decodeImageFromFile(badIcoFile) != null).toBe(true)
            expect(GenericUiDefaultIconProvider.decodeImageFromFile(File(tempDir, "missing.png")) == null).toBe(true)
        } finally {
            tempDir.deleteRecursively()
        }
    }

    it("GenericUiVlcBundler covers windows/macos/linux staging, isUpToDate checks, candidate lookups, and missing/invalid platform errors", timeoutMs = 45_000L) {
        val tempDir = Files.createTempDirectory("wave8_vlc_").toFile()
        try {
            val vlcRoot = File(tempDir, "vlc-src").apply { mkdirs() }
            // Windows layout
            val winSrc = File(vlcRoot, "windows").apply { mkdirs() }
            File(winSrc, "libvlc.dll").writeBytes(byteArrayOf(1, 2, 3))
            File(winSrc, "libvlccore.dll").writeBytes(byteArrayOf(4, 5, 6))
            File(winSrc, "plugins/codec/libopus_plugin.dll").apply { parentFile?.mkdirs(); writeBytes(byteArrayOf(7)) }
            File(winSrc, "plugins/video_output/libdirect3d11_plugin.dll").apply { parentFile?.mkdirs(); writeBytes(byteArrayOf(8)) }
            File(winSrc, "plugins/gui/libqt_plugin.dll").apply { parentFile?.mkdirs(); writeBytes(byteArrayOf(9)) }
            File(winSrc, "plugins/plugins.dat").writeBytes(byteArrayOf(10))
            File(winSrc, "lua/readme.txt").apply { parentFile?.mkdirs(); writeText("ignored") }

            // macOS layout
            val macSrc = File(vlcRoot, "macos/lib").apply { mkdirs() }
            File(macSrc, "libvlc.5.dylib").writeBytes(byteArrayOf(1, 2, 3))
            File(macSrc, "libvlccore.9.dylib").writeBytes(byteArrayOf(4, 5, 6))
            File(vlcRoot, "macos/plugins/libvout_macosx_plugin.dylib").apply { parentFile?.mkdirs(); writeBytes(byteArrayOf(7)) }

            // Linux layout
            val linuxSrc = File(vlcRoot, "linux/lib").apply { mkdirs() }
            File(linuxSrc, "libvlc.so.5").writeBytes(byteArrayOf(1, 2, 3))
            File(linuxSrc, "libvlccore.so.9").writeBytes(byteArrayOf(4, 5, 6))
            File(linuxSrc, "vlc/plugins/video_output/libgl_plugin.so").apply { parentFile?.mkdirs(); writeBytes(byteArrayOf(7)) }

            val outDir = File(tempDir, "out-vlc")
            GenericUiVlcBundler.stage(
                outDir = outDir,
                bundleVlcOnDesktop = true,
                enableVlcHdrToneMapping = true,
                enableVlcHardwareDecode = true,
                explicitDir = vlcRoot,
                searchSystem = false,
                targetPlatforms = setOf("windows", "macos", "linux")
            )
            expect(File(outDir, "vlc-runtime.properties").isFile).toBe(true)
            expect(File(outDir, "windows/libvlc.dll").isFile).toBe(true)
            expect(File(outDir, "windows/plugins/gui/libqt_plugin.dll").exists()).toBe(false)
            expect(File(outDir, "macos/libvlc.5.dylib").isFile).toBe(true)
            expect(File(outDir, "linux/libvlc.so.5").isFile).toBe(true)

            // isUpToDate checks
            expect(
                GenericUiVlcBundler.isUpToDate(
                    outDir = outDir,
                    bundleVlcOnDesktop = true,
                    explicitDir = vlcRoot,
                    searchSystem = false,
                    explicitTargets = setOf("windows")
                )
            ).toBe(true)
            expect(
                GenericUiVlcBundler.isUpToDate(
                    outDir = outDir,
                    bundleVlcOnDesktop = true,
                    explicitDir = vlcRoot,
                    searchSystem = false,
                    explicitTargets = setOf("unknown-os")
                )
            ).toBe(false)

            // Candidate lookup helpers
            expect(GenericUiVlcBundler.findWindowsVlcDirectory(vlcRoot, false) != null).toBe(true)
            expect(GenericUiVlcBundler.findMacosVlcDirectory(vlcRoot, false) != null).toBe(true)
            expect(GenericUiVlcBundler.findLinuxVlcDirectory(vlcRoot, false) != null).toBe(true)
            expect(GenericUiVlcBundler.resolveRequestedPlatforms(emptySet()).isNotEmpty()).toBe(true)

            // Invalid platform throws GradleException
            val invalidErr = wave8ApkUnwrap {
                GenericUiVlcBundler.stage(
                    outDir = File(tempDir, "out-bad"),
                    bundleVlcOnDesktop = true,
                    enableVlcHdrToneMapping = false,
                    enableVlcHardwareDecode = false,
                    explicitDir = vlcRoot,
                    searchSystem = false,
                    targetPlatforms = setOf("solaris")
                )
            }
            expect(invalidErr is GradleException).toBe(true)

            // Missing binaries on explicit target throws GradleException
            val emptyDir = File(tempDir, "empty-vlc").apply { mkdirs() }
            val missingErr = wave8ApkUnwrap {
                GenericUiVlcBundler.stage(
                    outDir = File(tempDir, "out-missing"),
                    bundleVlcOnDesktop = true,
                    enableVlcHdrToneMapping = true,
                    enableVlcHardwareDecode = true,
                    explicitDir = emptyDir,
                    searchSystem = false,
                    targetPlatforms = setOf("macos")
                )
            }
            expect(missingErr is GradleException).toBe(true)
        } finally {
            tempDir.deleteRecursively()
        }
    }
}
