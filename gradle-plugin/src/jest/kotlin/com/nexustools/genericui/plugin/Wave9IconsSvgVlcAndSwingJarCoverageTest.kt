package com.nexustools.genericui.plugin

import com.nexustools.genericui.plugin.spi.ExtensionIncludedBuildJvmDependency
import com.nexustools.knode.jest.dsl.JestSuite
import com.nexustools.knode.jest.dsl.JestSuiteNode
import com.nexustools.knode.jest.dsl.expect
import com.nexustools.knode.jest.dsl.jestSuite
import org.gradle.api.GradleException
import org.gradle.testfixtures.ProjectBuilder
import java.awt.image.BufferedImage
import java.io.File
import java.nio.file.Files
import java.util.jar.JarEntry
import java.util.jar.JarFile
import java.util.jar.JarOutputStream
import javax.imageio.ImageIO

private fun wave9Group5TempDir(prefix: String): File =
    Files.createTempDirectory(prefix).toFile()

private fun wave9WriteSamplePng(target: File, width: Int = 64, height: Int = 64) {
    target.parentFile?.mkdirs()
    val img = BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB)
    val g = img.createGraphics()
    g.color = java.awt.Color(0x25, 0x63, 0xEB, 0xFF)
    g.fillRect(0, 0, width, height)
    g.dispose()
    ImageIO.write(img, "PNG", target)
}

private fun wave9CreateJar(target: File, entries: Map<String, ByteArray>) {
    target.parentFile?.mkdirs()
    JarOutputStream(target.outputStream().buffered()).use { jos ->
        for ((name, bytes) in entries) {
            jos.putNextEntry(JarEntry(name))
            jos.write(bytes)
            jos.closeEntry()
        }
    }
}

@JestSuite
val wave9IconsSvgVlcAndSwingJarSuite: JestSuiteNode = jestSuite("Wave9 Icons, SVG, VLC & Swing JAR Coverage") {

    test("GenericUiDefaultIconProvider covers Apple ICNS tile wrapping, corrupt fallbacks, SVG/ICO/ICNS decoding, sizes, and path commands") {
        val dir = wave9Group5TempDir("wave9-default-icons")
        try {
            val outDir = File(dir, "out").apply { mkdirs() }

            // 1. ensureDefaultIcnsIcon with wrapInAppleTile = true
            val wrappedDefaultIcns = GenericUiDefaultIconProvider.ensureDefaultIcnsIcon(
                projectRootDir = dir,
                outputDir = outDir,
                fileName = "wrapped-default.icns",
                wrapInAppleTile = true
            )
            expect(wrappedDefaultIcns.isFile && wrappedDefaultIcns.length() > 16L).toEqual(true)

            // 2. ensureAppleIcnsFromSourceOrDefault from valid .icns (copies verbatim when wrapInAppleTile = false)
            val copiedIcns = GenericUiDefaultIconProvider.ensureAppleIcnsFromSourceOrDefault(
                sourceIconFile = wrappedDefaultIcns,
                projectRootDir = dir,
                outputDir = File(dir, "copy-out"),
                fileName = "copied.icns",
                wrapInAppleTile = false
            )
            expect(copiedIcns.readBytes().contentEquals(wrappedDefaultIcns.readBytes())).toEqual(true)

            // 3. ensureAppleIcnsFromSourceOrDefault from corrupt .icns -> falls back to default
            val corruptIcns = File(dir, "corrupt.icns").apply { writeText("not-icns-magic") }
            val recoveredIcns = GenericUiDefaultIconProvider.ensureAppleIcnsFromSourceOrDefault(
                sourceIconFile = corruptIcns,
                projectRootDir = dir,
                outputDir = File(dir, "corrupt-out"),
                fileName = "recovered.icns",
                wrapInAppleTile = false
            )
            expect(recoveredIcns.isFile && recoveredIcns.length() > 16L).toEqual(true)

            // 4. Complex SVG exercising parseColor (transparent, #rgb, #rrggbb, #aarrggbb, named red/white) and all path cmds
            val complexSvg = File(dir, "complex.svg").apply {
                writeText(
                    """
                    <svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 128 128">
                        <rect x="4" y="4" width="120" height="120" rx="12" fill="#abc" stroke="#ff112233" stroke-width="2"/>
                        <circle cx="64" cy="64" r="30" fill="red"/>
                        <path d="M10,10 l20,5 h10 v10 q5,5 10,0 t10,0 c2,2 4,4 6,6 s4,4 6,0 a8,12 15 0 1 12,4 z T30,30 S40,40 50,50 badToken" fill="#80224466" stroke="transparent"/>
                        <line x1="0" y1="0" x2="128" y2="128" stroke="white" stroke-width="1"/>
                    </svg>
                    """.trimIndent()
                )
            }
            val svgToIcns = GenericUiDefaultIconProvider.ensureAppleIcnsFromSourceOrDefault(
                sourceIconFile = complexSvg,
                projectRootDir = dir,
                outputDir = File(dir, "svg-icns-out"),
                fileName = "from-svg.icns",
                wrapInAppleTile = true
            )
            expect(svgToIcns.isFile && svgToIcns.length() > 16L).toEqual(true)

            // 5. Invalid SVG -> falls back cleanly
            val invalidSvg = File(dir, "bad.svg").apply { writeText("not-xml<<<") }
            val badSvgIcns = GenericUiDefaultIconProvider.ensureAppleIcnsFromSourceOrDefault(
                sourceIconFile = invalidSvg,
                projectRootDir = dir,
                outputDir = File(dir, "bad-svg-out"),
                fileName = "bad-svg.icns"
            )
            expect(badSvgIcns.isFile && badSvgIcns.length() > 16L).toEqual(true)

            // 6. PNG source wrapped in Apple tile + requested sizes 1024 / 192 / requestedSizeOverride + ICO/ICNS decode
            val samplePng = File(dir, "src-icon.png")
            wave9WriteSamplePng(samplePng, 64, 64)
            val pngIcns = GenericUiDefaultIconProvider.ensureAppleIcnsFromSourceOrDefault(
                sourceIconFile = samplePng,
                projectRootDir = dir,
                outputDir = File(dir, "png-icns-out"),
                fileName = "from-png.icns",
                wrapInAppleTile = true
            )
            expect(pngIcns.isFile && pngIcns.length() > 16L).toEqual(true)

            val out1024 = GenericUiDefaultIconProvider.ensurePngFromSourceOrDefault(
                sourceIconFile = samplePng,
                projectRootDir = dir,
                outputDir = outDir,
                fileName = "AppIcon-1024.png",
                wrapInAppleTile = true,
                fullBleedSquare = true
            )
            val out192 = GenericUiDefaultIconProvider.ensurePngFromSourceOrDefault(
                sourceIconFile = complexSvg,
                projectRootDir = dir,
                outputDir = outDir,
                fileName = "icon-192.png"
            )
            val icoFile = GenericUiDefaultIconProvider.ensureWindowsIcoFromSourceOrDefault(
                sourceIconFile = samplePng,
                projectRootDir = dir,
                outputDir = outDir,
                fileName = "icon.ico"
            )
            val outCustomSize = GenericUiDefaultIconProvider.ensurePngFromSourceOrDefault(
                sourceIconFile = icoFile,
                projectRootDir = dir,
                outputDir = outDir,
                fileName = "from-ico.png",
                requestedSizeOverride = 96
            )
            val outFromIcns = GenericUiDefaultIconProvider.ensurePngFromSourceOrDefault(
                sourceIconFile = wrappedDefaultIcns,
                projectRootDir = dir,
                outputDir = outDir,
                fileName = "from-icns.png",
                requestedSizeOverride = 48
            )
            expect(ImageIO.read(out1024).width).toEqual(1024)
            expect(ImageIO.read(out192).width).toEqual(192)
            expect(ImageIO.read(outCustomSize).width).toEqual(96)
            expect(ImageIO.read(outFromIcns).width).toEqual(48)
        } finally {
            dir.deleteRecursively()
        }
    }

    test("GenericUiBuiltinSvgToVectorConverter covers affine transforms, path cmds, color formats, empty paths, and XML escaping") {
        val svgText = """
            <svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 64 64">
                <defs>
                    <linearGradient id="lg" x1="0%" y1="0%" x2="100%" y2="100%">
                        <stop offset="0%" stop-color="#ff0000"/>
                        <stop offset="100%" stop-color="rgba(50%, 25%, 10%, 0.5)"/>
                    </linearGradient>
                    <radialGradient id="rg" cx="50%" cy="50%" r="50%">
                        <stop offset="0%" stop-color="rgba(300, 10, 10, 0.8)"/>
                        <stop offset="100%" stop-color="#00ff00"/>
                    </radialGradient>
                    <clipPath id="clip1"><rect x="0" y="0" width="64" height="64"/></clipPath>
                    <path id="reusable" d="M2,2 L10,10"/>
                </defs>
                <style>.cls { fill: #12345; stroke: currentColor; }</style>
                <g transform="translate(5, 6)">
                    <path d="M1,1 L10,10 z"/>
                </g>
                <g clip-path="url(#clip1)" transform="translate(4, 5) scale(1.5, 2) rotate(45, 12, 12) skewX(10) skewY(5) matrix(1,0,0,1,1,2)">
                    <path d="m0,0 l8,4 h8 v8 q4,4 8,0 t8,0 c2,2 4,4 6,6 s4,4 6,0 a5,10 30 0 1 10,5 A5,10 0 1 0 30,30 z T18,18 S22,22 26,26 badTok" fill="url(#lg)" stroke="rebeccapurple" vector-effect="non-scaling-stroke"/>
                    <path d="" fill="url(#rg)"/>
                    <use href="#reusable" class="cls"/>
                </g>
                <path d="M0,0 L5,5" fill="none" stroke="transparent"/>
                <path d="M3,3 L8,8" fill="transparent"/>
            </svg>
        """.trimIndent()

        val result = GenericUiBuiltinSvgToVectorConverter.convert(svgText, "quote'&\"<test>.svg")
        expect(result.vectorXml != null).toEqual(true)
        val xml = result.vectorXml.orEmpty()
        expect(xml.contains("<vector")).toEqual(true)
        expect(xml.contains("<clip-path")).toEqual(true)
        expect(xml.contains("android:strokeColor=\"#FF000000\"")).toEqual(true)
        expect(result.warnings.isEmpty()).toEqual(true)

        val unsupportedResult = GenericUiBuiltinSvgToVectorConverter.convert(
            "<svg xmlns=\"http://www.w3.org/2000/svg\" viewBox=\"0 0 24 24\"><text>Nope</text></svg>",
            "unsupported.svg"
        )
        expect(unsupportedResult.vectorXml == null).toEqual(true)
        expect(unsupportedResult.warnings.isNotEmpty()).toEqual(true)
    }

    test("GenericUiVlcBundler stages Windows/macOS/Linux VLC runtimes, cross-compiles Opus-fix plugins, and validates isUpToDate") {
        val root = wave9Group5TempDir("wave9-vlc-bundler")
        try {
            // Prepare fake Konan deps directory supporting MinGW gcc + LLVM clang + Mingw sysroot + Linux x64/arm64 sysroots
            val konanDeps = File(root, "konan-deps").apply { mkdirs() }
            val llvmBin = File(konanDeps, "llvm-19.0.0-test/bin").apply { mkdirs() }
            File(llvmBin, "clang").writeText("clang")
            File(llvmBin, "clang.exe").writeText("clang.exe")
            val mingwDir = File(konanDeps, "msys2-mingw-w64-x86_64-2").apply { mkdirs() }
            File(mingwDir, "bin").mkdirs()
            File(mingwDir, "bin/gcc.exe").writeText("gcc")
            File(mingwDir, "x86_64-w64-mingw32/include").mkdirs()
            File(mingwDir, "x86_64-w64-mingw32/lib").mkdirs()
            File(konanDeps, "x86_64-unknown-linux-gnu-gcc-8.3.0/x86_64-unknown-linux-gnu/sysroot/usr/include").mkdirs()
            File(konanDeps, "aarch64-unknown-linux-gnu-gcc-8.3.0/aarch64-unknown-linux-gnu/sysroot/usr/include").mkdirs()

            // Prepare fake multi-platform VLC source SDK directory pointed via GENERICUI_VLC_DIR env var
            val vlcSdk = File(root, "vlc-sdk").apply { mkdirs() }
            val winSrc = File(vlcSdk, "windows").apply { mkdirs() }
            File(winSrc, "libvlc.dll").writeBytes(byteArrayOf(1, 2, 3))
            File(winSrc, "libvlccore.dll").writeBytes(byteArrayOf(4, 5, 6))
            File(winSrc, "plugins/codec").mkdirs()
            File(winSrc, "plugins/codec/libopus_plugin.dll").writeBytes(byteArrayOf(7, 8, 9))
            File(winSrc, "plugins/video_output").mkdirs()
            File(winSrc, "plugins/video_output/libdirect3d11_plugin.dll").writeBytes(byteArrayOf(10, 11))

            val macSrc = File(vlcSdk, "macos/lib").apply { mkdirs() }
            File(macSrc, "libvlc.5.dylib").writeBytes(byteArrayOf(1, 2))
            File(macSrc, "libvlccore.9.dylib").writeBytes(byteArrayOf(3, 4))
            File(vlcSdk, "macos/plugins/codec").mkdirs()
            File(vlcSdk, "macos/plugins/codec/libopus_plugin.dylib").writeBytes(byteArrayOf(5, 6))

            val linuxSrc = File(vlcSdk, "linux").apply { mkdirs() }
            File(linuxSrc, "libvlc.so.5").writeBytes(byteArrayOf(1, 2))
            File(linuxSrc, "libvlccore.so.9").writeBytes(byteArrayOf(3, 4))
            File(linuxSrc, "vlc/plugins/codec").mkdirs()
            File(linuxSrc, "vlc/plugins/codec/libopus_plugin.so").writeBytes(byteArrayOf(5, 6))

            val recordedCommands = mutableListOf<List<String>>()
            GenericUiVlcBundler.konanDepsDirOverrideForTesting = konanDeps
            GenericUiVlcBundler.envOverrideForTesting = { key ->
                when (key) {
                    "GENERICUI_VLC_DIR" -> vlcSdk.absolutePath
                    else -> null
                }
            }

            // Stage Windows + Linux while emulating Windows host (falling back from MinGW gcc to Konan clang+sysroot)
            GenericUiVlcBundler.hostOsOverrideForTesting = "Windows 11"
            GenericUiVlcBundler.hostArchOverrideForTesting = "amd64"
            GenericUiVlcBundler.compileCProcessRunnerForTesting = { cmd, outFile ->
                recordedCommands.add(cmd)
                if (File(cmd.first()).name == "gcc.exe") {
                    false
                } else {
                    outFile.parentFile?.mkdirs()
                    outFile.writeBytes(byteArrayOf(0x7F, 0x45, 0x4C, 0x46))
                    true
                }
            }

            val outDir = File(root, "vlc-out")
            GenericUiVlcBundler.stage(
                outDir = outDir,
                bundleVlcOnDesktop = true,
                enableVlcHdrToneMapping = true,
                enableVlcHardwareDecode = true,
                explicitDir = null,
                searchSystem = false,
                targetPlatforms = setOf("windows", "linux")
            )

            val winPlugin = File(outDir, "windows/plugins/codec/${GenericUiVlcOpusFixPluginSource.PLUGIN_STEM}.dll")
            val linX64 = File(outDir, "linux/plugins/codec/libgenericui_opus_fix_x64_plugin.so")
            val linArm64 = File(outDir, "linux/plugins/codec/libgenericui_opus_fix_arm64_plugin.so")
            expect(winPlugin.isFile).toEqual(true)
            expect(linX64.isFile).toEqual(true)
            expect(linArm64.isFile).toEqual(true)
            expect(recordedCommands.any { it.contains("--target=x86_64-w64-mingw32") }).toEqual(true)

            val winUpToDate = GenericUiVlcBundler.isUpToDate(
                outDir = outDir,
                bundleVlcOnDesktop = true,
                explicitDir = null,
                searchSystem = false,
                explicitTargets = setOf("windows", "linux")
            )
            expect(winUpToDate).toEqual(true)

            // Emulate macOS host for macOS VLC + Opus-fix universal->single-arch fallback + isUpToDate
            GenericUiVlcBundler.hostOsOverrideForTesting = "Mac OS X"
            GenericUiVlcBundler.hostArchOverrideForTesting = "aarch64"
            GenericUiVlcBundler.compileCProcessRunnerForTesting = { cmd, outFile ->
                recordedCommands.add(cmd)
                val isUniversal = cmd.count { it == "-arch" } == 2
                if (isUniversal) {
                    false
                } else {
                    outFile.parentFile?.mkdirs()
                    outFile.writeBytes(byteArrayOf(0xCF.toByte(), 0xFA.toByte(), 0xED.toByte(), 0xFE.toByte()))
                    true
                }
            }

            GenericUiVlcBundler.stage(
                outDir = outDir,
                bundleVlcOnDesktop = true,
                enableVlcHdrToneMapping = false,
                enableVlcHardwareDecode = false,
                explicitDir = vlcSdk,
                searchSystem = false,
                targetPlatforms = setOf("macos")
            )
            expect(File(outDir, "macos/plugins/${GenericUiVlcOpusFixPluginSource.PLUGIN_STEM}.dylib").isFile).toEqual(true)
            expect(
                GenericUiVlcBundler.isUpToDate(
                    outDir = outDir,
                    bundleVlcOnDesktop = true,
                    explicitDir = vlcSdk,
                    searchSystem = false,
                    explicitTargets = setOf("macos")
                )
            ).toEqual(true)
        } finally {
            GenericUiVlcBundler.konanDepsDirOverrideForTesting = null
            GenericUiVlcBundler.hostOsOverrideForTesting = null
            GenericUiVlcBundler.hostArchOverrideForTesting = null
            GenericUiVlcBundler.envOverrideForTesting = null
            GenericUiVlcBundler.compileCProcessRunnerForTesting = null
            root.deleteRecursively()
        }
    }

    test("GenericUiPackageSwingJarTask covers disabled flag, included builds, runtime JAR filtering, SIG stripping, and verification") {
        val rootDir = wave9Group5TempDir("wave9-swing-jar")
        try {
            val project = ProjectBuilder.builder().withProjectDir(rootDir).build()
            val buildDir = project.layout.buildDirectory.get().asFile.apply { mkdirs() }
            val outDir = File(rootDir, "dist/swing-out").apply { mkdirs() }

            // 1. swingEnabled = false early return
            val task = project.tasks.register("packageSwingWave9", GenericUiPackageSwingJarTask::class.java).get()
            task.swingEnabled.set(false)
            task.outputDirectory.set(outDir)
            task.packageSwingJar()
            expect(outDir.isDirectory).toEqual(true)

            // 2. Class dir missing throws clear GradleException
            task.swingEnabled.set(true)
            var noClassMsg = ""
            try {
                task.packageSwingJar()
            } catch (ex: GradleException) {
                noClassMsg = ex.message.orEmpty()
            }
            expect(noClassMsg.contains("No compiled JVM .class files found")).toEqual(true)

            // 3. Populate app classes & resources (fallback via build/libs/*.jar too when classes dir empty)
            val fallbackJar = File(buildDir, "libs/app-fallback-jvm.jar")
            val stubClass = byteArrayOf(0xCA.toByte(), 0xFE.toByte(), 0xBA.toByte(), 0xBE.toByte(), 0, 0, 0, 52)
            wave9CreateJar(
                fallbackJar,
                mapOf(
                    "com/example/swing/GeneratedSwingMain.class" to stubClass,
                    "com/nexustools/genericui/swing/SwingLauncher.class" to stubClass,
                    "com/nexustools/genericui/swing/SwingNativeFactory.class" to stubClass,
                    "com/nexustools/genericui/swing/SwingApplicationImpl.class" to stubClass,
                    "com/nexustools/genericui/swing/SwingWindowImpl.class" to stubClass,
                    "com/nexustools/genericui/core/GenericUI.class" to stubClass,
                    "com/nexustools/genericui/component/fragment/Fragment.class" to stubClass,
                    "kotlin/Unit.class" to stubClass,
                    "assets/ui.txt" to "ui-asset".toByteArray(),
                    "META-INF/MANIFEST.MF" to "Manifest-Version: 1.0\r\n".toByteArray(),
                    "module-info.class" to stubClass
                )
            )

            val runtimeJar = File(rootDir, "deps/runtime-a.jar")
            wave9CreateJar(
                runtimeJar,
                mapOf(
                    "com/example/ext/CustomSwingHelper.class" to stubClass,
                    "META-INF/SIG-TEST.DSA" to byteArrayOf(1, 2),
                    "META-INF/TEST.SF" to byteArrayOf(3, 4),
                    "META-INF/services/com.example.SwingService" to "com.example.SwingServiceImpl\n".toByteArray(),
                    "META-INF/versions/17/Ignored.class" to stubClass
                )
            )
            val sourcesJar = File(rootDir, "deps/runtime-a-sources.jar").apply { parentFile?.mkdirs(); writeText("src") }
            val javadocJar = File(rootDir, "deps/runtime-a-javadoc.jar").apply { parentFile?.mkdirs(); writeText("doc") }

            val rtCfg = project.configurations.create("jvmRuntimeClasspath")
            project.dependencies.add(rtCfg.name, project.files(runtimeJar, sourcesJar, javadocJar))

            val staleSubdir = File(outDir, "old-dir").apply { mkdirs() }
            File(staleSubdir, "old.txt").writeText("old")

            val incDepJson = ExtensionIncludedBuildJvmDependency(
                buildName = "customBuild",
                mavenGroup = "com.example.ext",
                modulePaths = listOf(":modA"),
                requiredClasses = listOf("com.example.ext.CustomSwingHelper")
            ).toJsonString()

            task.projectRootPath.set(rootDir.absolutePath)
            task.baseName.set("wave9swing")
            task.appName.set("Wave9 Swing")
            task.appVersion.set("1.5.0")
            task.gitHash.set("abcd999")
            task.buildVariant.set("production")
            task.generatedLauncherPackage.set("com.example.swing")
            task.includedBuildJvmDependencySpecs.set(listOf(incDepJson))
            task.requiredSwingRuntimeClasses.set(listOf("com.example.ext.CustomSwingHelper"))
            task.outputDirectory.set(outDir)

            task.packageSwingJar()

            val fatJar = File(outDir, "wave9swing-production.jar")
            expect(fatJar.isFile).toEqual(true)
            expect(staleSubdir.exists()).toEqual(false)
            JarFile(fatJar).use { jf ->
                val names = jf.entries().asSequence().map { it.name }.toSet()
                expect("com/example/swing/GeneratedSwingMain.class" in names).toEqual(true)
                expect("com/example/ext/CustomSwingHelper.class" in names).toEqual(true)
                expect("META-INF/services/com.example.SwingService" in names).toEqual(true)
                expect("META-INF/SIG-TEST.DSA" in names).toEqual(false)
                expect("META-INF/TEST.SF" in names).toEqual(false)
                expect("module-info.class" in names).toEqual(false)
            }

            // Missing JAR triggers verifySwingFatJar error
            var missingVerifyMsg = ""
            try {
                task.verifySwingFatJar(File(outDir, "does-not-exist.jar"), "com.example.swing.GeneratedSwingMain")
            } catch (ex: GradleException) {
                missingVerifyMsg = ex.message.orEmpty()
            }
            expect(missingVerifyMsg.contains("does not exist or is empty")).toEqual(true)
        } finally {
            rootDir.deleteRecursively()
        }
    }
}
