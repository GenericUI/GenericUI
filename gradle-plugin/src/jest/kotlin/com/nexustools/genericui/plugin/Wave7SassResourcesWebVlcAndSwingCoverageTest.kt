package com.nexustools.genericui.plugin

import com.nexustools.genericui.plugin.spi.ExtensionIncludedBuildJvmDependency
import com.nexustools.knode.jest.dsl.JestSuite
import com.nexustools.knode.jest.dsl.JestSuiteNode
import com.nexustools.knode.jest.dsl.expect
import com.nexustools.knode.jest.dsl.jestSuite
import org.gradle.api.GradleException
import org.gradle.testfixtures.ProjectBuilder
import java.io.File
import java.lang.reflect.InvocationTargetException
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.charset.StandardCharsets
import java.nio.file.Files
import java.util.jar.JarEntry
import java.util.jar.JarOutputStream

private fun wave7Unwrap4(block: () -> Unit): Throwable? = try {
    block()
    null
} catch (ex: InvocationTargetException) {
    ex.targetException ?: ex
} catch (ex: Throwable) {
    ex
}

private fun wave7WriteJar4(dest: File, entries: Map<String, ByteArray>) {
    dest.parentFile?.mkdirs()
    JarOutputStream(dest.outputStream().buffered()).use { jos ->
        for ((name, bytes) in entries) {
            jos.putNextEntry(JarEntry(name))
            jos.write(bytes)
            jos.closeEntry()
        }
    }
}

private fun wave7NoopExeBytes4(): ByteArray {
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
    buf[0x200] = 0x31; buf[0x201] = 0xC0.toByte(); buf[0x202] = 0xC3.toByte()
    return buf
}

@JestSuite
val wave7SassResourcesWebVlcAndSwingSuite: JestSuiteNode = jestSuite("Wave7 Sass, Resources, WebDist, VLC & SwingJar Coverage") {

    it("GenericUiSassCompileTask covers resource token resolution, remaining CSS enums, themed @media/@backend compilation, quoted mixins, and web dp/sp normalization", timeoutMs = 45_000L) {
        val tempDir = Files.createTempDirectory("wave7-sass").toFile()
        try {
            val project = ProjectBuilder.builder().withProjectDir(tempDir).build()
            val task = project.tasks.register("sassW7", GenericUiSassCompileTask::class.java).get()

            // 1. resolveResourceTokens (both web and native, resolved & fallback)
            val resIndex = GenericUiSassCompileTask.LocalResourceIndex(
                colors = mapOf("brand" to "#112233"),
                dimens = mapOf("pad_dp" to "12dip", "txt_sp" to "16sp", "raw_px" to "8px"),
                strings = mapOf("title" to "Say \"Hi\""),
                drawables = mapOf("logo" to "gui/logo.svg"),
                fonts = mapOf("mono" to "JetBrainsMono")
            )
            val tokenInput = """
                .box {
                  background-image: url("@drawable/logo.svg"), url("res://drawable/missing");
                  background: @drawable/logo;
                  color: @color/brand;
                  border-color: @color/missing_c;
                  padding: @dimen/pad_dp @dimen/txt_sp @dimen/raw_px @dimen/missing_d;
                  font-family: @font/mono, @font/missing_f;
                  content: @string/title;
                }
            """.trimIndent()
            val webTokens = task.resolveResourceTokens(tokenInput, forWeb = true, resources = resIndex)
            val natTokens = task.resolveResourceTokens(tokenInput, forWeb = false, resources = resIndex)
            expect(webTokens.contains("gui/logo.svg") && webTokens.contains("var(--rc-color-missing-c)")).toBe(true)
            expect(webTokens.contains("var(--rc-dimen-missing-d)") && webTokens.contains("12px")).toBe(true)
            expect(natTokens.contains("res://drawable/logo") && natTokens.contains("12dp") && natTokens.contains("res://color/missing_c")).toBe(true)

            // 2. Remaining CSS enum variants + content: counter() + quoted strings in comments & mixins
            val enumCss = """
                /* 'escaped\'comment' and "escaped\"comment" */
                ${'$'}gap: 10sp;
                @mixin quotedMix(${'$'}lbl: "a{b}") {
                  /* mixin comment */
                  content: counter(sec, upper-roman);
                }
                div[data-k='a\'b' data-m="c\"d"] > span + p ~ a {
                  @include quotedMix("x{y}");
                  display: table-row;
                  visibility: collapse;
                  position: sticky;
                  box-sizing: content-box;
                  border-style: double;
                  font-weight: lighter;
                  font-style: oblique;
                  text-align: justify;
                  text-transform: capitalize;
                  text-overflow: ellipsis;
                  text-decoration: overline;
                  white-space: pre-line;
                  flex-direction: row-reverse;
                  flex-wrap: wrap-reverse;
                  justify-content: space-between;
                  align-items: baseline;
                  align-self: baseline;
                  justify-items: flex-end;
                  justify-self: flex-start;
                  overflow: clip;
                  pointer-events: none;
                  user-select: all;
                  object-fit: scale-down;
                  list-style-type: decimal-leading-zero;
                  cursor: pointer;
                }
                .e2 {
                  display: table-cell;
                  border-style: groove;
                  font-weight: 500;
                  text-decoration: line-through;
                  white-space: break-spaces;
                  flex-direction: column-reverse;
                  justify-content: space-around;
                  justify-items: self-end;
                  justify-self: flex-end;
                  overflow: scroll;
                  list-style-type: lower-roman;
                  cursor: text;
                }
                .e3 {
                  display: grid;
                  font-weight: 600;
                  justify-content: space-evenly;
                  justify-items: left;
                  justify-self: self-start;
                  list-style-type: upper-roman;
                  cursor: wait;
                }
                .e4 {
                  display: inline-grid;
                  justify-items: right;
                  justify-self: self-end;
                  list-style-type: lower-alpha;
                  cursor: progress;
                }
                .e5 {
                  justify-items: baseline;
                  justify-self: left;
                  list-style-type: upper-alpha;
                  cursor: help;
                }
                .e6 {
                  justify-self: right;
                  cursor: crosshair;
                }
                .e7 {
                  justify-self: baseline;
                  cursor: move;
                }
                .e8 { cursor: grabbing; }
                .e9 { cursor: not-allowed; }
                .e10 { cursor: no-drop; }
                .e11 { cursor: col-resize; }
            """.trimIndent()

            val ktSrc = task.generatePrecompiledKotlinSource(
                cssText = GenericUiSassCompileTask.transformSassSourceToCssStatic(enumCss, minifyOutput = false),
                packageName = "com.w7.styles",
                objectName = "W7EnumStyles",
                stylesheetName = "enums"
            )
            expect(ktSrc.contains("CssDisplay.TABLE_ROW") && ktSrc.contains("CssCursor.COL_RESIZE")).toBe(true)
            expect(ktSrc.contains("CssContentValue.Counter") && ktSrc.contains("CssListStyleType.DECIMAL_LEADING_ZERO")).toBe(true)

            // 3. compileThemeTemplatesToCss with @media, @backend, dark mode, minifyOutput, and Web dp/sp unit normalization
            val themedScss = """
                .card {
                  background-color: ${'$'}surface;
                  color: ${'$'}text;
                  font-size: 16sp;
                  padding: 8dip;
                  content: "12dp 'keep'";
                  @media (min-width: 768px) {
                    border-color: ${'$'}primary;
                  }
                }
                @backend(linux) {
                  .lin-only {
                    background-color: ${'$'}background;
                  }
                }
                @backend(web) {
                  @keyframes pulseW7 {
                    from { opacity: 0; }
                    to { opacity: 1; }
                  }
                }
            """.trimIndent()
            val lightPalette = mapOf("primary" to "#0d6efd", "surface" to "#ffffff", "text" to "#111111", "background" to "#f0f0f0")
            val darkPalette = mapOf("primary" to "#6ea8fe", "surface" to "#1a1a1a", "text" to "#eeeeee", "background" to "#111111")

            val darkDefaultCss = GenericUiSassCompileTask.compileThemeTemplatesToCss(
                sources = listOf(themedScss),
                lightPalette = lightPalette,
                darkPalette = darkPalette,
                themeMode = "dark",
                minifyOutput = true,
                targetBackendMask = null
            )
            expect(darkDefaultCss.contains("[data-bs-theme=\"light\"]")).toBe(true)
            expect(darkDefaultCss.contains("@media (min-width:768px)")).toBe(true)

            val webCss = GenericUiSassCompileTask.compileThemeTemplatesToCss(
                sources = listOf(themedScss),
                lightPalette = lightPalette,
                darkPalette = darkPalette,
                themeMode = "light",
                minifyOutput = false,
                targetBackendMask = GenericUiBackendStyleMask.WEB
            )
            expect(webCss.contains("8px") && webCss.contains("--genericui-font-scale") && webCss.contains("\"12px 'keep'\"")).toBe(true)
            expect(GenericUiSassCompileTask.compileThemeTemplatesToCss(emptyList(), lightPalette, darkPalette)).toBe("")
        } finally {
            tempDir.deleteRecursively()
        }
    }

    it("GenericUiWebDistributionTask covers variant-ordered wasm/js/sw staging, manifest icons/shortcuts/categories, stylesheet fallback, and SHA-1 helpers", timeoutMs = 45_000L) {
        val tempDir = Files.createTempDirectory("wave7-webdist").toFile()
        try {
            val rootDir = File(tempDir, "proj").apply { mkdirs() }
            val project = ProjectBuilder.builder().withProjectDir(rootDir).build()
            val buildDir = project.layout.buildDirectory.asFile.get()
            val outDir = File(tempDir, "dist-web")

            // Populate compiled wasmJs & js artifacts for both development and production
            File(buildDir, "dist/wasmJs/developmentExecutable/W7App.wasm").apply { parentFile?.mkdirs(); writeBytes(byteArrayOf(0, 'a'.code.toByte(), 's'.code.toByte(), 'm'.code.toByte())) }
            File(buildDir, "dist/wasmJs/developmentExecutable/W7App.js").writeText("const w = \"W7App.wasm\";\n", Charsets.UTF_8)
            File(buildDir, "dist/wasmJs/developmentExecutable/bg.sw.wasm").writeBytes(byteArrayOf(0, 'a'.code.toByte(), 's'.code.toByte(), 'm'.code.toByte()))
            File(buildDir, "dist/wasmJs/developmentExecutable/bg.sw.js").writeText("const sw = \"bg.sw.wasm\";\n", Charsets.UTF_8)
            File(buildDir, "dist/js/productionExecutable/W7App.js").apply { parentFile?.mkdirs(); writeText("console.log('prod-js');\n") }

            File(rootDir, "custom-icon.png").writeBytes(byteArrayOf(0x89.toByte(), 0x50, 0x4E, 0x47, 13, 10, 26, 10))
            File(rootDir, "src/commonMain/resources/app/extra.txt").apply { parentFile?.mkdirs(); writeText("extra") }
            File(rootDir, "src/commonMain/resources/gui/meta.json").apply { parentFile?.mkdirs(); writeText("{}") }
            File(buildDir, "generated/genericui/styles/nested/theme.css").apply { parentFile?.mkdirs(); writeText(".x { color: red; }\n") }

            val task = project.tasks.register("webDistW7", GenericUiWebDistributionTask::class.java).get().apply {
                projectRootPath.set(rootDir.absolutePath)
                projectBuildPath.set(buildDir.absolutePath)
                baseName.set("W7App")
                appName.set("W7 App")
                appDescription.set("Web desc")
                buildVariant.set("development")
                manifestEnabled.set(true)
                allowInstallAsWebApp.set(true)
                manifestId.set("com.w7.web")
                manifestDisplayOverride.set(listOf("window-controls-overlay", "standalone"))
                manifestCategories.set(listOf("utilities"))
                manifestIcons.set(listOf(GenericUiWebManifestIconSpec("custom-icon.png", "192x192", "", "any")))
                manifestShortcuts.set(listOf(GenericUiWebManifestShortcutSpec("Open", "./?open=1", "Open", "Open app")))
                serviceWorkerEnabled.set(true)
                serviceWorkerBinaryBaseNames.set(listOf("bg"))
                globalStyleSheet.set("nested/theme.css")
                outputDirectory.set(outDir)
            }
            task.packageWebDistribution()
            expect(File(outDir, "wasm/W7App.wasm").isFile && File(outDir, "js/W7App.js").isFile).toBe(true)
            expect(File(outDir, "bg.sw.wasm").isFile && File(outDir, "bg.sw.js").isFile).toBe(true)
            expect(File(outDir, "manifest.webmanifest").readText().contains("window-controls-overlay")).toBe(true)
            expect(File(outDir, "manifest.webmanifest").readText().contains("shortcuts")).toBe(true)

            // Non-SVG stagedIconName & 1-arg generateServiceWorkerJs
            task.manifestIcons.set(emptyList())
            val pngManifest = task.generateWebManifestJson(rootDir, outDir, "W7 App", "app/custom-icon.png", "app", "#112233", listOf("./"))
            expect(pngManifest.contains("image/png")).toBe(true)
            expect(task.generateServiceWorkerJs(listOf("./index.html")).contains("serviceworker")).toBe(true)

            // production + unspecified variant sorting
            task.buildVariant.set("production")
            task.packageWebDistribution()
            task.buildVariant.set("")
            task.packageWebDistribution()
            expect(File(outDir, "index.html").isFile).toBe(true)
        } finally {
            tempDir.deleteRecursively()
        }
    }

    it("GenericUiVlcBundler, GenericUiResourceCompilerTask, and GenericUiPackageSwingJarTask cover multi-OS VLC staging, upstream resource types, large styles, and Swing runtime resolution", timeoutMs = 60_000L) {
        val tempDir = Files.createTempDirectory("wave7-vlc-res-swing").toFile()
        val origOsName = System.getProperty("os.name")
        val origOsArch = System.getProperty("os.arch")
        val origUserHome = System.getProperty("user.home")
        try {
            // 1. GenericUiVlcBundler across OSes & Konan clang opus-fix plugin compilation paths
            val fakeHome = File(tempDir, "fake-home").apply { mkdirs() }
            System.setProperty("user.home", fakeHome.absolutePath)
            val isWinNow = origOsName.lowercase().contains("win")
            val clangExeName = if (isWinNow) "clang.exe" else "clang"
            val kd = File(fakeHome, ".konan/dependencies").apply { mkdirs() }
            val llvmBin = File(kd, "llvm-16/bin").apply { mkdirs() }
            File(llvmBin, clangExeName).apply {
                if (isWinNow) writeBytes(wave7NoopExeBytes4()) else { writeText("#!/bin/sh\nexit 0\n"); setExecutable(true, false) }
            }
            File(kd, "msys2-mingw-w64-x86_64-1/x86_64-w64-mingw32/include").mkdirs()
            File(kd, "msys2-mingw-w64-x86_64-1/x86_64-w64-mingw32/lib").mkdirs()
            File(kd, "x86_64-unknown-linux-gnu-gcc-8/x86_64-unknown-linux-gnu/sysroot/usr/include").mkdirs()
            File(kd, "aarch64-unknown-linux-gnu-gcc-8/aarch64-unknown-linux-gnu/sysroot/usr/include").mkdirs()

            val vlcSrc = File(tempDir, "vlc-src").apply {
                File(this, "windows").apply {
                    mkdirs()
                    File(this, "libvlc.dll").writeText("w")
                    File(this, "libvlccore.dll").writeText("wc")
                }
                File(this, "macos/lib").apply {
                    mkdirs()
                    File(this, "libvlc.5.dylib").writeText("m")
                    File(this, "libvlccore.9.dylib").writeText("mc")
                }
                File(this, "linux/lib").apply {
                    mkdirs()
                    File(this, "libvlc.so.5").writeText("l")
                    File(this, "libvlccore.so.9").writeText("lc")
                }
            }
            val vlcOut = File(tempDir, "vlc-out")
            GenericUiVlcBundler.stage(vlcOut, true, true, true, explicitDir = vlcSrc, searchSystem = false, targetPlatforms = setOf("windows", "macos", "linux"))
            expect(File(vlcOut, "windows/libvlc.dll").isFile).toBe(true)
            expect(File(vlcOut, "macos/libvlc.5.dylib").isFile).toBe(true)
            expect(File(vlcOut, "linux/libvlc.so.5").isFile).toBe(true)

            expect(GenericUiVlcBundler.expectedLinuxOpusFixPluginNames().size).toBe(2)

            // Host auto-detect on Plan9 throws GradleException
            System.setProperty("os.name", "Plan9")
            expect(wave7Unwrap4 {
                GenericUiVlcBundler.stage(File(tempDir, "vlc-plan9"), true, false, false, explicitDir = null, searchSystem = false)
            } is GradleException).toBe(true)
            System.setProperty("os.name", origOsName)
            System.setProperty("os.arch", origOsArch)

            // 2. GenericUiResourceCompilerTask: upstream module manifest with all 10 resource types, favicon->icon alias, >32KB style, xhdpi & >108dp SVG
            val resProjDir = File(tempDir, "res-proj").apply { mkdirs() }
            val resProj = ProjectBuilder.builder().withProjectDir(resProjDir).build()
            val resDir = File(resProjDir, "src/commonMain/resources").apply { mkdirs() }
            File(resDir, "drawable/favicon.svg").apply {
                parentFile?.mkdirs()
                writeText("<svg viewBox='0 0 200 200'><rect width='200' height='200' fill='#112233'/></svg>")
            }
            File(resDir, "drawable-xhdpi/badge.svg").apply {
                parentFile?.mkdirs()
                writeText("<svg viewBox='0 0 200 200'><text x='10' y='20'>Hi</text></svg>")
            }
            File(resDir, "style/huge.scss").apply {
                parentFile?.mkdirs()
                writeText(".huge { content: \"${"a".repeat(35000)}\"; }\n")
            }
            val upstreamManifest = File(tempDir, "upstream-manifest.json").apply {
                writeText(
                    """
                    {
                      "modulePath": ":up:mod",
                      "moduleByte": 18,
                      "scopePrefix": "upmod",
                      "entries": [
                        {"type":"DRAWABLE","name":"up_ic","canonicalRelativePath":"upmod/drawable/up_ic.svg","moduleLocalRelativePath":"drawable/up_ic.svg","format":"svg","viewBoxWidth":24.0,"viewBoxHeight":24.0,"textContent":"<svg viewBox='0 0 24 24'><path d='M0 0 L10 10'/></svg>"},
                        {"type":"STRING","name":"up_s","canonicalRelativePath":"upmod/string/up_s","rawValue":"hi"},
                        {"type":"COLOR","name":"up_c","canonicalRelativePath":"upmod/color/up_c","rawValue":"#123456"},
                        {"type":"DIMEN","name":"up_d","canonicalRelativePath":"upmod/dimen/up_d","rawValue":"10dp"},
                        {"type":"INTEGER","name":"up_i","canonicalRelativePath":"upmod/integer/up_i","rawValue":"7"},
                        {"type":"BOOL","name":"up_b","canonicalRelativePath":"upmod/bool/up_b","rawValue":"true"},
                        {"type":"RAW","name":"up_r","canonicalRelativePath":"upmod/raw/up_r.txt","textContent":"raw"},
                        {"type":"FONT","name":"up_f","canonicalRelativePath":"upmod/font/up_f.ttf","base64Data":"AAAA"},
                        {"type":"XML","name":"up_x","canonicalRelativePath":"upmod/xml/up_x.xml","textContent":"<x/>"},
                        {"type":"STYLE","name":"up_st","canonicalRelativePath":"upmod/style/up_st.css","textContent":".u{}"}
                      ]
                    }
                    """.trimIndent(),
                    Charsets.UTF_8
                )
            }
            val resTask = resProj.tasks.register("resW7", GenericUiResourceCompilerTask::class.java).get().apply {
                resourcesEnabled.set(true)
                projectRootPath.set(resProjDir.absolutePath)
                resourcePackageName.set("com.w7.res")
                candidateSourceDirs.set(listOf("src/commonMain/resources"))
                upstreamResourceManifestPaths.set(listOf(upstreamManifest.absolutePath))
                translateForAllBackends.set(true)
                themeColor.set("#369")
                appName.set("W7Res")
                kotlinOutputDirectory.set(File(tempDir, "res-kt"))
                backendOutputDirectory.set(File(tempDir, "res-backends"))
            }
            resTask.compileResources()
            val regKt = File(tempDir, "res-kt/com/w7/res/GeneratedResourceRegistry.kt").readText()
            expect(regKt.contains("table.registerResourceId(StyleResourceID(") || regKt.contains("table.registerResourceId(RawResourceID(")).toBe(true)
            expect(regKt.contains("buildString { append(")).toBe(false)
            expect(File(tempDir, "res-backends/web/app/style/huge.scss").isFile).toBe(true)
            expect(File(tempDir, "res-backends/android/res/drawable-xhdpi/app_drawable_xhdpi_badge.png").isFile).toBe(true)
            expect(File(tempDir, "res-backends/android/res/drawable/app_drawable_favicon.xml").isFile).toBe(true)

            // 3. GenericUiPackageSwingJarTask: resolveModuleJvmClassesJars, resolveIncludedBuildJvmClassesJars, mapGenericUiMavenToModulePath
            val swProjDir = File(tempDir, "swing-root").apply { mkdirs() }
            val swRoot = ProjectBuilder.builder().withProjectDir(swProjDir).withName("GenericUI").build()
            File(swProjDir, "desktop/build.gradle.kts").apply { parentFile?.mkdirs(); writeText("//") }
            val subModDir = File(swProjDir, "custom/submod").apply {
                File(this, "build/classes/kotlin/jvm/main/com/w7/Sub.class").apply { parentFile?.mkdirs(); writeBytes(byteArrayOf(1, 2, 3)) }
                File(this, "src/jvmMain/resources/META-INF/MANIFEST.MF").apply { parentFile?.mkdirs(); writeText("Manifest-Version: 1.0\n") }
                File(this, "src/jvmMain/resources/data.txt").writeText("data")
                wave7WriteJar4(File(this, "build/libs/submod-1.0.jar"), mapOf("com/w7/Lib.class" to byteArrayOf(4, 5)))
                wave7WriteJar4(File(this, "build/libs/submod-1.0-sources.jar"), mapOf("a.kt" to byteArrayOf(1)))
            }
            val incBuildDir = File(tempDir, "inc-build/core").apply {
                File(this, "../core/build.gradle.kts").parentFile?.mkdirs()
                File(this.parentFile!!, "core/build.gradle.kts").writeText("//")
                File(this, "build/classes/java/main/com/inc/Inc.class").apply { parentFile?.mkdirs(); writeBytes(byteArrayOf(1, 2)) }
            }
            val appSwingProj = ProjectBuilder.builder().withParent(swRoot).withName("appSwing").withProjectDir(File(swProjDir, "appSwing")).build()
            val swTask = appSwingProj.tasks.register("pkgSwingW7", GenericUiPackageSwingJarTask::class.java).get().apply {
                includedBuildRootPaths.set(listOf(swProjDir.absolutePath, incBuildDir.parentFile!!.absolutePath))
            }
            val workSwing = File(tempDir, "swing-work").apply { mkdirs() }
            val modJars = swTask.resolveModuleJvmClassesJars(listOf(":GenericUI:custom:submod", "custom:submod", ":appSwing", ":"), swProjDir, workSwing)
            expect(modJars.any { it.name.contains("submod") } && modJars.none { it.name.endsWith("-sources.jar") }).toBe(true)

            val incDep = ExtensionIncludedBuildJvmDependency("IncLib", "com.inc", listOf(":core"))
            val incJars = swTask.resolveIncludedBuildJvmClassesJars(incDep, listOf(":core"), swProjDir, workSwing)
            expect(incJars.isNotEmpty()).toBe(true)

            val mapMethod = GenericUiPackageSwingJarTask::class.java.getDeclaredMethod("mapGenericUiMavenToModulePath", String::class.java, String::class.java)
                .apply { isAccessible = true }
            expect(mapMethod.invoke(swTask, "com.nexustools.genericui", "core")).toBe(":core")
            expect(mapMethod.invoke(swTask, "com.nexustools.genericui.extensions.ui", "webview")).toBe(":extensions:ui:webview")
            expect(mapMethod.invoke(swTask, "org.other", "foo")).toBeNull()
            expect(subModDir.isDirectory).toBe(true)
        } finally {
            System.setProperty("os.name", origOsName)
            System.setProperty("os.arch", origOsArch)
            System.setProperty("user.home", origUserHome)
            tempDir.deleteRecursively()
        }
    }
}
