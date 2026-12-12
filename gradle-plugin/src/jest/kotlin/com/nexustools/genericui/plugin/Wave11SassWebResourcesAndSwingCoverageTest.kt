package com.nexustools.genericui.plugin

import com.nexustools.genericui.plugin.spi.ExtensionIncludedBuildJvmDependency
import com.nexustools.genericui.plugin.spi.GenericUiExtensionContributor
import com.nexustools.genericui.plugin.spi.GenericUiExtensionContributorRegistry
import com.nexustools.knode.jest.dsl.JestSuite
import com.nexustools.knode.jest.dsl.JestSuiteNode
import com.nexustools.knode.jest.dsl.expect
import com.nexustools.knode.jest.dsl.jestSuite
import org.gradle.testfixtures.ProjectBuilder
import java.io.File
import java.nio.file.Files
import java.util.jar.JarEntry
import java.util.jar.JarOutputStream

@JestSuite
val wave11SassWebResourcesAndSwingSuite: JestSuiteNode = jestSuite("Wave11 Sass, WebDist, ResourceCompiler, DesktopRes, SwingJar & VlcBundler Coverage") {

    it("GenericUiSassCompileTask covers quoted web unit strings, skipped @keyframes, interpolation, unit-mismatch/fractional math, mix ratio, and bad color lengths", timeoutMs = 60_000L) {
        val tempDir = Files.createTempDirectory("wave11_sass_").toFile()
        try {
            // 1) transformSassSourceToCssStatic on WEB mask with single/double quoted strings containing dp/sp + skipped @keyframes
            val scssSrc = """
                @windows {
                    @keyframes winOnly {
                        from { opacity: 0; }
                        to { opacity: 1; }
                    }
                }
                .quoted-test[data-tag="12dp"], a[title='10sp'] {
                    content: "12dp 14sp 'escaped'";
                    font-family: '10dp', sans-serif;
                    width: calc(10dp + 4sp);
                }
            """.trimIndent()
            val webCss = GenericUiSassCompileTask.transformSassSourceToCssStatic(
                source = scssSrc,
                minifyOutput = false,
                targetBackendMask = GenericUiBackendStyleMask.WEB
            )
            expect(webCss.contains("winOnly")).toBe(false)
            expect(webCss.contains("10px")).toBe(true)
            expect(webCss.contains("calc(")).toBe(true)
            expect(webCss.contains("data-tag=\"12dp\"")).toBe(true)

            // 2) SCSS interpolation, fractional math (10px / 3), unit mismatch, mix ratio (0.25 & 50), invalid hex (#12345), invalid rgba(1,2,3)
            val projDir = File(tempDir, "proj").apply { mkdirs() }
            val stylesDir = File(projDir, "src/commonMain/resources/styles").apply { mkdirs() }
            File(stylesDir, "_part.sass").writeText(".part\n  color: #333\n", Charsets.UTF_8)
            File(stylesDir, "main.scss").writeText(
                """
                @import "part";
                ${'$'}w: 10px;
                ${'$'}frac: ${'$'}w / 3;
                ${'$'}bad-add: 10px + 2em;
                ${'$'}bad-sub: 10px - 2em;
                ${'$'}bad-mul: 10px * 2px;
                ${'$'}bad-div0: 10px / 0;
                ${'$'}bad-hex: mix(#12345, #000000, 0.25);
                ${'$'}mix-num: mix(#ffffff, #000000, 50);
                ${'$'}bad-rgba3: rgba(1, 2, 3);
                .box {
                    padding: #{10px + 5px};
                    width: ${'$'}frac;
                    color: ${'$'}mix-num;
                    content: "line1\nline2\r\t${'$'}ok\\end";
                }
                """.trimIndent(),
                Charsets.UTF_8
            )
            val proj = ProjectBuilder.builder().withProjectDir(projDir).withName("w11sass").build()
            val task = proj.tasks.register("w11Sass", GenericUiSassCompileTask::class.java).get().apply {
                compileSass.set(true)
                generateWebCss.set(true)
                precompileToKotlin.set(true)
                kotlinPackageName.set("com.w11.styles")
                sourceDirectory.set(stylesDir)
                outputDirectory.set(File(projDir, "build/styles-out"))
                webCssOutputDirectory.set(File(projDir, "build/web-css"))
                kotlinOutputDirectory.set(File(projDir, "build/kt-styles"))
            }
            task.compileStyles()
            val ktOut = File(projDir, "build/kt-styles/com/w11/styles/MainPrecompiledStyleSheet.kt")
            expect(ktOut.isFile).toBe(true)
            val ktText = ktOut.readText()
            expect(ktText.contains("CssContentValue.Text(")).toBe(true)
            val escMethod = GenericUiSassCompileTask::class.java
                .getDeclaredMethod("escapeKotlinString", String::class.java)
                .apply { isAccessible = true }
            val escaped = escMethod.invoke(task, "a\\b\"c\n\r\t${'$'}d") as String
            expect(escaped).toEqual("\"a\\\\b\\\"c\\n\\r\\t\\\$d\"")
        } finally {
            tempDir.deleteRecursively()
        }
    }

    it("GenericUiWebDistributionTask covers no-icon/light/dark modes, globalStyleSheet search in appDir/compiledCssDirs, duplicate resource IDs, fonts, SW plugin scripts, and offline collection", timeoutMs = 60_000L) {
        val tempDir = Files.createTempDirectory("wave11_web_").toFile()
        try {
            val projDir = File(tempDir, "proj").apply { mkdirs() }
            val buildDir = File(projDir, "build").apply { mkdirs() }
            val outDir = File(buildDir, "dist/web/production").apply { mkdirs() }

            // Create compiled CSS in build/generated/genericui/web-css/custom/app-theme.css
            File(buildDir, "generated/genericui/web-css/custom/app-theme.css").apply {
                parentFile?.mkdirs()
                writeText("body { color: #111; }\n", Charsets.UTF_8)
            }
            // Duplicate resource base name across two folders to trigger relPath.replace('/', '_')
            File(outDir, "alpha/logo.png").apply { parentFile?.mkdirs(); writeBytes(byteArrayOf(1)) }
            File(outDir, "beta/logo.png").apply { parentFile?.mkdirs(); writeBytes(byteArrayOf(2)) }
            File(outDir, "alpha/logo.png.dup").apply { parentFile?.mkdirs(); writeBytes(byteArrayOf(3)) }
            File(outDir, "customfonts/myfont.ttf").apply { parentFile?.mkdirs(); writeBytes(byteArrayOf(4)) }
            File(outDir, "foo.sw.wasm").writeBytes(byteArrayOf(5))
            File(outDir, "foo.sw.js").writeText("/* sw */", Charsets.UTF_8)

            // External SW plugin script
            val swPlugin = File(tempDir, "ext-sw-plugin.js").apply { writeText("console.log('sw');", Charsets.UTF_8) }

            val proj = ProjectBuilder.builder().withProjectDir(projDir).withName("w11web").build()
            val task = proj.tasks.register("w11Web", GenericUiWebDistributionTask::class.java).get().apply {
                projectRootPath.set(projDir.absolutePath)
                projectBuildPath.set(buildDir.absolutePath)
                baseName.set("w11web")
                appName.set("W11 Web")
                appVersion.set("1.0.0")
                themeMode.set("light")
                globalStyleSheet.set("missing-dir/app-theme.scss")
                serviceWorkerEnabled.set(true)
                serviceWorkerPluginPaths.set(listOf(swPlugin.absolutePath, "relative/missing-sw.js"))
                serviceWorkerInlinePlugins.set(mapOf("./gui/inline-sw.js" to "self.__w11=1;"))
                serviceWorkerOfflineUrls.set(listOf("https://cdn.example.com/lib.js", "./customfonts/myfont.ttf"))
                serviceWorkerBinaryBaseNames.set(listOf("foo"))
                outputDirectory.set(outDir)
            }

            val cls = GenericUiWebDistributionTask::class.java
            val resolveStyle = cls.getDeclaredMethod(
                "resolveAndStageAppStylesheet",
                File::class.java,
                File::class.java,
                File::class.java
            ).apply { isAccessible = true }
            val stagedCss = resolveStyle.invoke(task, projDir, buildDir, File(outDir, "app").apply { mkdirs() }) as String?
            expect(stagedCss != null && stagedCss.contains("app-theme.css")).toBe(true)

            val stageSw = cls.getDeclaredMethod(
                "stageServiceWorkerPluginScripts",
                File::class.java,
                File::class.java,
                File::class.java,
                List::class.java,
                Map::class.java
            ).apply { isAccessible = true }
            val swUrls = stageSw.invoke(
                task,
                outDir,
                projDir,
                buildDir,
                listOf(swPlugin.absolutePath, "relative/missing-sw.js"),
                mapOf("./gui/inline-sw.js" to "self.__w11=1;")
            ) as List<*>
            expect(swUrls.contains("./gui/inline-sw.js")).toBe(true)

            val scanRes = cls.getDeclaredMethod(
                "scanPackagedResources",
                File::class.java,
                String::class.java,
                String::class.java,
                Set::class.java
            ).apply { isAccessible = true }
            val descs = scanRes.invoke(task, outDir, "manifest.webmanifest", "w11web", emptySet<String>()) as List<*>
            expect(descs.size >= 3).toBe(true)

            val swJs4 = task.generateServiceWorkerJs(
                offlineResources = listOf("./", "index.html"),
                buildHash = "abc123",
                pluginScriptUrls = listOf("./gui/inline-sw.js"),
                wasmBaseNames = listOf("foo")
            )
            expect(swJs4.contains("importScripts")).toBe(true)
            expect(swJs4.contains("foo")).toBe(true)

            val genManifest = task.generateWebManifestJson(
                rootDir = projDir,
                outDir = outDir,
                defaultTitle = "W11 Web",
                stagedIconName = null,
                resolvedThemeColor = "#0d6efd"
            )
            expect(genManifest.contains("W11 Web")).toBe(true)
        } finally {
            tempDir.deleteRecursively()
        }
    }

    it("GenericUiPackageSwingJarTask, GenericUiResourceCompilerTask, GenericUiDesktopResourceTask, and GenericUiVlcBundler cover includedBuild JARs, Apple/Web/Android translations, and VLC discovery/Opus-fix compilation", timeoutMs = 60_000L) {
        val tempDir = Files.createTempDirectory("wave11_swing_res_vlc_").toFile()
        try {
            // 1) GenericUiPackageSwingJarTask: resolveRuntimeJars with ModuleComponentIdentifier + ProjectComponentIdentifier + includedBuilds
            val ibContrib = object : GenericUiExtensionContributor {
                override val id: String = "w11-swing-ib"
                override val extensionModulePath: String = ":ext:w11swingib"
                override val includedBuildJvmDependencies: List<ExtensionIncludedBuildJvmDependency> = listOf(
                    ExtensionIncludedBuildJvmDependency(
                        buildName = "MyExtBuild",
                        mavenGroup = "com.example.swib",
                        modulePaths = listOf(":core"),
                        relativeBuildSubdir = "extbuild"
                    )
                )
            }
            GenericUiExtensionContributorRegistry.register(ibContrib)
            try {
                val rootProj = ProjectBuilder.builder().withProjectDir(File(tempDir, "swroot").apply { mkdirs() })
                    .withName("swroot").build()
                val coreDir = File(tempDir, "swroot/extbuild/core").apply { mkdirs() }
                File(tempDir, "swroot/extbuild/core/build.gradle.kts").writeText("// core")
                File(coreDir, "build/classes/kotlin/jvm/main/com/example/Core.class").apply {
                    parentFile?.mkdirs()
                    writeBytes(byteArrayOf(0xCA.toByte(), 0xFE.toByte(), 0xBA.toByte(), 0xBE.toByte()))
                }
                val gUiRoot = File(tempDir, "GenericUI").apply { mkdirs() }
                File(gUiRoot, "desktop/build.gradle.kts").apply {
                    parentFile?.mkdirs()
                    writeText("// desktop")
                }
                File(gUiRoot, "desktop/build/classes/kotlin/jvm/main/com/nexustools/Desk.class").apply {
                    parentFile?.mkdirs()
                    writeBytes(byteArrayOf(0xCA.toByte(), 0xFE.toByte(), 0xBA.toByte(), 0xBE.toByte()))
                }

                val appProjDir = File(tempDir, "swroot/app").apply { mkdirs() }
                val appProj = ProjectBuilder.builder().withProjectDir(appProjDir).withName("swapp").withParent(rootProj).build()

                // Local maven repo with regular dependency
                val m2 = File(tempDir, "m2").apply { mkdirs() }
                val artDir = File(m2, "org/sample/dep/1.0").apply { mkdirs() }
                JarOutputStream(File(artDir, "dep-1.0.jar").outputStream().buffered()).use { jos ->
                    jos.putNextEntry(JarEntry("org/sample/Dep.class"))
                    jos.write(byteArrayOf(0xCA.toByte(), 0xFE.toByte(), 0xBA.toByte(), 0xBE.toByte()))
                    jos.closeEntry()
                }
                File(artDir, "dep-1.0.pom").writeText(
                    """
                    <project xmlns="http://maven.apache.org/POM/4.0.0">
                      <modelVersion>4.0.0</modelVersion>
                      <groupId>org.sample</groupId>
                      <artifactId>dep</artifactId>
                      <version>1.0</version>
                    </project>
                    """.trimIndent(),
                    Charsets.UTF_8
                )
                appProj.repositories.maven { url = m2.toURI() }
                val cfg = appProj.configurations.create("jvmRuntimeClasspath")
                appProj.dependencies.add(cfg.name, "org.sample:dep:1.0")

                val swingTask = appProj.tasks.register("w11Swing", GenericUiPackageSwingJarTask::class.java).get().apply {
                    projectRootPath.set(appProjDir.absolutePath)
                    includedBuildRootPaths.set(listOf(gUiRoot.absolutePath))
                }
                val modJars = swingTask.resolveModuleJvmClassesJars(
                    listOf(":GenericUI:desktop", "GenericUI:desktop", ":swapp", "", ":"),
                    appProjDir,
                    File(tempDir, "sw-mod-jars").apply { mkdirs() }
                )
                expect(modJars.isNotEmpty()).toBe(true)

                val ibJars = swingTask.resolveIncludedBuildJvmClassesJars(
                    dependency = ibContrib.includedBuildJvmDependencies.first(),
                    moduleNames = listOf(":core", ""),
                    rootDir = appProjDir,
                    moduleJarsDir = File(tempDir, "sw-ib-jars").apply { mkdirs() }
                )
                expect(ibJars.isNotEmpty()).toBe(true)

                val resolveRt = GenericUiPackageSwingJarTask::class.java
                    .getDeclaredMethod("resolveJvmRuntimeJars", File::class.java, File::class.java)
                    .apply { isAccessible = true }
                val rtJars = resolveRt.invoke(swingTask, File(tempDir, "sw-rt-work").apply { mkdirs() }, appProjDir) as List<*>
                expect(rtJars.isNotEmpty()).toBe(true)
            } finally {
                GenericUiExtensionContributorRegistry.unregister(ibContrib)
            }

            // 2) GenericUiResourceCompilerTask: emitAppleResourceTranslations (fullBleedAppIcon=true + explicit icon), emitAndroidResourceTranslations default params
            val resProjDir = File(tempDir, "resproj").apply { mkdirs() }
            val explicitIcon = File(resProjDir, "custom.png").apply {
                javax.imageio.ImageIO.write(java.awt.image.BufferedImage(32, 32, java.awt.image.BufferedImage.TYPE_INT_ARGB), "PNG", this)
            }
            val resProj = ProjectBuilder.builder().withProjectDir(resProjDir).withName("w11res").build()
            val resTask = resProj.tasks.register("w11Res", GenericUiResourceCompilerTask::class.java).get().apply {
                projectRootPath.set(resProjDir.absolutePath)
                appleIconPath.set(explicitIcon.absolutePath)
            }
            val resCls = GenericUiResourceCompilerTask::class.java
            val appleOut = File(tempDir, "apple-res-out")
            resCls.getDeclaredMethod(
                "emitAppleResourceTranslations",
                File::class.java,
                File::class.java,
                List::class.java,
                List::class.java,
                List::class.java,
                List::class.java,
                List::class.java,
                List::class.java,
                List::class.java,
                String::class.java,
                Boolean::class.javaPrimitiveType,
                Boolean::class.javaObjectType
            ).apply { isAccessible = true }.invoke(
                resTask,
                resProjDir,
                appleOut,
                emptyList<Any>(),
                emptyList<Any>(),
                emptyList<Any>(),
                emptyList<Any>(),
                emptyList<Any>(),
                emptyList<Any>(),
                emptyList<Any>(),
                explicitIcon.absolutePath,
                true,
                null
            )
            expect(File(appleOut, "Assets.xcassets/AppIcon.appiconset/Contents.json").readText().contains("1024x1024")).toBe(true)

            // 3) GenericUiVlcBundler: envOverrideForTesting (VLC_PATH, PATH), findWindows/Macos/LinuxVlcDirectory, stageLinuxOpusFixPlugins with hostLinuxCompiler & compileCProcessRunnerForTesting
            val winVlc = File(tempDir, "vlc-win").apply { mkdirs() }
            File(winVlc, "libvlc.dll").writeBytes(byteArrayOf(1))
            File(winVlc, "libvlccore.dll").writeBytes(byteArrayOf(1))
            val macVlc = File(tempDir, "vlc-mac/lib").apply { mkdirs() }
            File(macVlc, "libvlc.5.dylib").writeBytes(byteArrayOf(1))
            File(macVlc, "libvlccore.9.dylib").writeBytes(byteArrayOf(1))
            val linVlc = File(tempDir, "vlc-lin/lib").apply { mkdirs() }
            File(linVlc, "libvlc.so.5").writeBytes(byteArrayOf(1))
            File(linVlc, "libvlccore.so.9").writeBytes(byteArrayOf(1))

            GenericUiVlcBundler.envOverrideForTesting = { k ->
                when (k) {
                    "VLC_PATH" -> winVlc.absolutePath
                    "PATH" -> "${linVlc.absolutePath}${File.pathSeparator}${macVlc.absolutePath}"
                    else -> ""
                }
            }
            try {
                expect(GenericUiVlcBundler.findWindowsVlcDirectory(null, searchSystem = false)?.canonicalPath).toEqual(winVlc.canonicalPath)
                expect(GenericUiVlcBundler.findMacosVlcDirectory(macVlc.parentFile, searchSystem = false)?.canonicalPath).toEqual(macVlc.canonicalPath)
                expect(GenericUiVlcBundler.findLinuxVlcDirectory(linVlc.parentFile, searchSystem = false)?.canonicalPath).toEqual(linVlc.canonicalPath)
            } finally {
                GenericUiVlcBundler.envOverrideForTesting = null
            }

            // stageLinuxOpusFixPlugins with konan clang + linux toolchain + compileCProcessRunnerForTesting
            val fakeKonanDeps = File(tempDir, "konan-deps").apply { mkdirs() }
            val llvmBin = File(fakeKonanDeps, "llvm-16/bin").apply { mkdirs() }
            val clangExe = File(llvmBin, "clang").apply {
                writeBytes(byteArrayOf(1))
                setExecutable(true, false)
            }
            File(llvmBin, "clang.exe").apply {
                writeBytes(byteArrayOf(1))
                setExecutable(true, false)
            }
            expect(clangExe.isFile).toBe(true)
            val gccX64 = File(fakeKonanDeps, "x86_64-unknown-linux-gnu-gcc-9/x86_64-unknown-linux-gnu/sysroot/usr/include").apply {
                mkdirs()
            }
            expect(gccX64.isDirectory).toBe(true)

            GenericUiVlcBundler.konanDepsDirOverrideForTesting = fakeKonanDeps
            GenericUiVlcBundler.hostOsOverrideForTesting = "Linux"
            GenericUiVlcBundler.hostArchOverrideForTesting = "amd64"
            var compileCalls = 0
            GenericUiVlcBundler.compileCProcessRunnerForTesting = { _, outTarget ->
                compileCalls++
                outTarget.parentFile?.mkdirs()
                outTarget.writeBytes(byteArrayOf(0x7F.toByte(), 'E'.code.toByte(), 'L'.code.toByte(), 'F'.code.toByte()))
                true
            }
            try {
                val linStageOut = File(tempDir, "vlc-lin-stage").apply { mkdirs() }
                GenericUiVlcBundler::class.java
                    .getDeclaredMethod("stageLinuxOpusFixPlugins", File::class.java)
                    .apply { isAccessible = true }
                    .invoke(GenericUiVlcBundler, linStageOut)
                expect(compileCalls > 0).toBe(true)
                expect(File(linStageOut, "plugins/codec/libgenericui_opus_fix_x64_plugin.so").isFile).toBe(true)
            } finally {
                GenericUiVlcBundler.konanDepsDirOverrideForTesting = null
                GenericUiVlcBundler.hostOsOverrideForTesting = null
                GenericUiVlcBundler.hostArchOverrideForTesting = null
                GenericUiVlcBundler.compileCProcessRunnerForTesting = null
            }

            // 4) GenericUiDesktopResourceTask: findClangPreprocessorExecutable & findWindresExecutable
            val deskProj = ProjectBuilder.builder().withProjectDir(File(tempDir, "desk").apply { mkdirs() }).withName("w11desk").build()
            val deskTask = deskProj.tasks.register("w11DeskRes", GenericUiDesktopResourceTask::class.java).get()
            expect(deskTask.name).toEqual("w11DeskRes")
            // Call companion lookup methods (safe read-only OS probes)
            GenericUiDesktopResourceTask.findClangPreprocessorExecutable()
            GenericUiDesktopResourceTask.findWindresExecutable()
        } finally {
            tempDir.deleteRecursively()
        }
    }
}
