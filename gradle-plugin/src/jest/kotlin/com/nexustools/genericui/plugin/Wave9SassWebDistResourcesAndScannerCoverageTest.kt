package com.nexustools.genericui.plugin

import com.nexustools.genericui.plugin.spi.ExtensionAnnotationScanSpec
import com.nexustools.knode.jest.dsl.JestSuite
import com.nexustools.knode.jest.dsl.JestSuiteNode
import com.nexustools.knode.jest.dsl.expect
import com.nexustools.knode.jest.dsl.jestSuite
import org.gradle.testfixtures.ProjectBuilder
import java.io.File
import java.nio.file.Files
import java.util.jar.JarEntry
import java.util.jar.JarOutputStream

private fun wave9Group4TempDir(prefix: String): File =
    Files.createTempDirectory(prefix).toFile()

@JestSuite
val wave9SassWebDistResourcesAndScannerSuite: JestSuiteNode = jestSuite("Wave9 Sass, WebDist, Resources & Scanner Coverage") {

    test("GenericUiSassCompileTask covers raw tokens, color formats, calc/math, linear-gradients, animation, grid, enums, web units, and theme SCSS") {
        val rootDir = wave9Group4TempDir("wave9-sass-full")
        try {
            val project = ProjectBuilder.builder().withProjectDir(rootDir).build()
            val srcDir = File(rootDir, "src/commonMain/resources/styles").apply { mkdirs() }
            File(srcDir, "_vars.scss").writeText("\$custom-accent: purple;\n\$raw-gap: 8px;\n")

            // Local resource dirs discovered by discoverLocalResources(srcDir)
            val valuesDir = File(srcDir, "values").apply { mkdirs() }
            File(valuesDir, "strings.xml").writeText(
                """
                <resources>
                    <color name="brand_bg">#11223344</color>
                    <dimen name="pad_small">12dp</dimen>
                    <string name="greeting">Hi</string>
                </resources>
                """.trimIndent()
            )
            val drawableDir = File(srcDir, "drawable").apply { mkdirs() }
            File(drawableDir, "ic_test.svg").writeText("<svg viewBox=\"0 0 24 24\"><path d=\"M0,0L24,24\"/></svg>")
            val fontDir = File(srcDir, "font").apply { mkdirs() }
            File(fontDir, "body_font.ttf").writeText("fontbytes")

            // Consumer theme.scss + upstream JAR containing META-INF/genericui/module-resources/common.json with themeScssText
            File(srcDir, "theme.scss").writeText(
                """
                .theme-surface {
                    background-color: mix(#ff0000, #0000ff, 25%);
                    color: rgb(10 20 30 / 0.5);
                    border-color: lighten(#224466, 10%);
                }
                """.trimIndent()
            )
            val upstreamJar = File(rootDir, "upstream-theme.jar")
            JarOutputStream(upstreamJar.outputStream().buffered()).use { jos ->
                jos.putNextEntry(JarEntry("META-INF/genericui/module-resources/common.json"))
                val manifestJson = """
                    {
                      "schemaVersion": 1,
                      "scopeId": "common",
                      "moduleByte": 1,
                      "moduleGroupId": "genericui.common",
                      "scopePrefix": "gui",
                      "packageName": "com.nexustools.genericui.common",
                      "themeScssText": ".upstream-banner { color: ${'$'}primary; border: none; }",
                      "entries": []
                    }
                """.trimIndent()
                jos.write(manifestJson.toByteArray(Charsets.UTF_8))
                jos.closeEntry()
            }

            File(srcDir, "main.scss").writeText(
                """
                @import "vars";
                @media (min-width: 600px) {
                    composite {
                        genericui:button {
                            color: ${'$'}custom-accent;
                            background: url("@drawable/ic_test.svg");
                            border-color: @drawable/ic_test;
                            outline: none;
                            border: none;
                            border-top: none;
                            gap: ${'$'}raw-gap;
                            padding: 12dp;
                            font-size: 16sp;
                            background-color: #abcd;
                            caret-color: hsl(0.5turn, 50%, 50%);
                            border-bottom-color: hsl(100grad, 60%, 40%);
                            border-left-color: hsl(1rad, 50%, 50%);
                            width: calc(10px + 2 * clamp(1px, min(pi * 2px, e * 3px), max(4px, -1px)));
                            animation: spin 250ms ease-in 0.5s 2 reverse both paused;
                            transition: opacity 0s linear 100ms;
                            grid-template-columns: repeat(2, fit-content(120px));
                            grid-area: 1 / 2 / 3 / 4;
                            content: "hello";
                        }
                    }
                }
                .grad-turns { background-image: linear-gradient(0.25turn, #ff0000, #0000ff); animation: none; }
                .grad-top { background-image: linear-gradient(to top, red, blue); }
                .grad-tr { background-image: linear-gradient(to top right, red, blue); }
                .grad-bot { background-image: linear-gradient(to bottom, red, blue); }
                .grad-bl { background-image: linear-gradient(to bottom left, red, blue); }
                .grad-left { background-image: linear-gradient(to left, red, blue); }
                .grad-tl { background-image: linear-gradient(to top left, red, blue); }
                .enums-a {
                    display: inline-grid;
                    visibility: collapse;
                    position: sticky;
                    box-sizing: border-box;
                    border-style: dashed;
                    font-weight: 700;
                    font-style: oblique 10deg;
                    text-align: justify;
                    text-transform: capitalize;
                    text-overflow: ellipsis;
                    text-decoration: line-through;
                    white-space: pre-wrap;
                }
                .enums-b {
                    display: contents;
                    visibility: hidden;
                    position: fixed;
                    box-sizing: content-box;
                    border-style: dotted;
                    font-weight: bolder;
                    font-style: italic;
                    text-align: end;
                    text-transform: uppercase;
                    text-overflow: clip;
                    text-decoration: overline;
                    white-space: nowrap;
                    flex-direction: column-reverse;
                    flex-wrap: wrap-reverse;
                    justify-content: space-evenly;
                    align-items: baseline;
                    align-self: stretch;
                    align-content: space-around;
                    overflow: overlay;
                    pointer-events: none;
                    user-select: all;
                    object-fit: scale-down;
                    list-style-type: lower-roman;
                    cursor: not-allowed;
                }
                """.trimIndent()
            )

            val outCssDir = File(rootDir, "build/compiled-sass")
            val webCssDir = File(rootDir, "build/web-css")
            val ktOutDir = File(rootDir, "build/generated-kt")

            val task = project.tasks.register("compileSassWave9", GenericUiSassCompileTask::class.java).get()
            task.sourceDirectory.set(srcDir)
            task.compileSass.set(true)
            task.generateWebCss.set(true)
            task.webCssBundleFileName.set("bundle.css")
            task.precompileToKotlin.set(true)
            task.kotlinPackageName.set("com.example.wave9.styles")
            task.minify.set(false)
            task.includeBootstrapVariables.set(true)
            task.consumerApplicationMode.set(true)
            task.themeColor.set("#2563eb")
            task.themeMode.set("dark")
            task.lightThemeColors.set(mapOf("primary" to "#1d4ed8"))
            task.darkThemeColors.set(mapOf("primary" to "#60a5fa"))
            task.upstreamResourceClasspath.from(upstreamJar)
            task.spiThemeScssChunks.set(listOf(".spi-chip { opacity: fade-out(#000000, 0.25); background: fade-in(rgba(0,0,0,0.2), 0.3); }"))
            task.themeCssFileName.set("genericui-theme.css")
            task.outputDirectory.set(outCssDir)
            task.webCssOutputDirectory.set(webCssDir)
            task.kotlinOutputDirectory.set(ktOutDir)

            task.compileStyles()

            expect(File(outCssDir, "main.css").isFile).toEqual(true)
            expect(File(webCssDir, "main.css").isFile).toEqual(true)
            expect(File(webCssDir, "bundle.css").isFile).toEqual(true)
            expect(File(webCssDir, "genericui-theme.css").isFile).toEqual(true)
            val ktFiles = ktOutDir.walkTopDown().filter { it.isFile && it.extension == "kt" }.toList()
            expect(ktFiles.isNotEmpty()).toEqual(true)
            val mainKt = ktFiles.first { it.name.contains("Main") }.readText()
            expect(mainKt.contains("PrecompiledStyleSheet")).toEqual(true)
        } finally {
            rootDir.deleteRecursively()
        }
    }

    test("GenericUiWebDistributionTask packages wasm/mjs/js fallbacks, resources, PWA manifest, icons, and service worker offline URLs") {
        val rootDir = wave9Group4TempDir("wave9-web-dist")
        try {
            val project = ProjectBuilder.builder().withProjectDir(rootDir).build()
            val buildDir = project.layout.buildDirectory.get().asFile.apply { mkdirs() }

            // Stage wasmJs dir with multiple .wasm and .mjs glue (plus ignored .uninstantiated.mjs and loader.js)
            val wasmDevDir = File(buildDir, "dist/wasmJs/developmentExecutable").apply { mkdirs() }
            File(wasmDevDir, "smaller-bin.wasm").writeBytes(byteArrayOf(0x00, 0x61, 0x73, 0x6d, 1))
            File(wasmDevDir, "larger-bin.wasm").writeBytes(ByteArray(32) { 1 })
            File(wasmDevDir, "entry-glue.mjs").writeText("export default function boot() {}")
            File(wasmDevDir, "entry.uninstantiated.mjs").writeText("ignore me")
            File(wasmDevDir, "loader.js").writeText("ignore loader")

            // Stage js dir with fallback non-matching name .js
            val jsDevDir = File(buildDir, "dist/js/developmentExecutable").apply { mkdirs() }
            File(jsDevDir, "compiled-fallback.js").writeText("console.log('js-fallback');")

            val jsTestDir = File(buildDir, "dist/js/test").apply { mkdirs() }
            File(jsTestDir, "app-test.js").writeText("console.log('test-runner');")

            // Candidate resources + web CSS stylesheet + duplicate names for ID deduplication
            val appRes = File(rootDir, "src/commonMain/resources").apply { mkdirs() }
            File(appRes, "META-INF/ignored.txt").apply { parentFile?.mkdirs() }.writeText("skip")
            File(appRes, "templates/index.html").apply { parentFile?.mkdirs() }.writeText("skip")
            File(appRes, "app/images/logo.png").apply { parentFile?.mkdirs() }.writeBytes(byteArrayOf(1, 2, 3))
            File(appRes, "app/sub/logo.png").apply { parentFile?.mkdirs() }.writeBytes(byteArrayOf(4, 5, 6))
            File(appRes, "gui/theme/app.css").apply { parentFile?.mkdirs() }.writeText("body { margin: 0; }")

            val webCssDir = File(buildDir, "generated/genericui/web-css").apply { mkdirs() }
            File(webCssDir, "genericui-app.css").writeText(".panel { color: red; }")

            val outDir = File(rootDir, "dist/web-out").apply { mkdirs() }
            // Seed legacy file removed by cleanLegacyDistributionLayout
            File(outDir, "stale-artifact.txt").writeText("stale")

            val task = project.tasks.register("packageWebDistWave9", GenericUiWebDistributionTask::class.java).get()
            task.projectRootPath.set(rootDir.absolutePath)
            task.projectBuildPath.set(buildDir.absolutePath)
            task.baseName.set("wave9web")
            task.appName.set("Wave9 Web App")
            task.appVersion.set("3.1.0")
            task.gitHash.set("c0ffee9")
            task.appDescription.set("Wave9 PWA test")
            task.themeColor.set("#f0a")
            task.themeMode.set("light")
            task.manifestEnabled.set(true)
            task.allowInstallAsWebApp.set(true)
            task.manifestFileName.set("app.webmanifest")
            task.manifestId.set("/wave9")
            task.manifestName.set("Wave9 Full Name")
            task.manifestShortName.set("Wave9")
            task.manifestDisplay.set("standalone")
            task.manifestDisplayOverride.set(listOf("window-controls-overlay", "minimal-ui"))
            task.manifestOrientation.set("portrait")
            task.manifestThemeColor.set("#80112233")
            task.manifestBackgroundColor.set("#fff")
            task.manifestAppleStatusBarStyle.set("black")
            task.manifestIcons.set(listOf(GenericUiWebManifestIconSpec(src = "gui/icon-192.png", sizes = "192x192", type = "image/png")))
            task.buildVariant.set("development")
            task.includeTestScripts.set(true)
            task.jsTestOutputDirs.from(jsTestDir)
            task.serviceWorkerEnabled.set(true)
            task.serviceWorkerOfflineUrls.set(listOf("https://cdn.example.com/fonts.css", "./app/images/logo.png"))
            task.webCssBundleFileName.set("genericui-app.css")
            task.outputDirectory.set(outDir)

            task.packageWebDistribution()

            expect(File(outDir, "stale-artifact.txt").exists()).toEqual(false)
            expect(File(outDir, "wasm/wave9web.wasm").length()).toEqual(32L)
            expect(File(outDir, "js/wave9web.js").isFile).toEqual(true)
            expect(File(outDir, "index.html").isFile).toEqual(true)
            expect(File(outDir, "test-harness.html").isFile).toEqual(true)
            expect(File(outDir, "app.webmanifest").isFile).toEqual(true)
            val indexHtml = File(outDir, "index.html").readText()
            expect(indexHtml.contains("c0ffee9")).toEqual(true)
            expect(indexHtml.contains("apple-touch-icon")).toEqual(true)
            val harnessHtml = File(outDir, "test-harness.html").readText()
            expect(harnessHtml.contains("app-test.js") || harnessHtml.contains("wave9web-test.js")).toEqual(true)
            val swFiles = outDir.walkTopDown().filter { it.isFile && it.name.endsWith("sw.js") || it.name == "serviceworker.js" }.toList()
            expect(swFiles.isNotEmpty()).toEqual(true)
            val swText = swFiles.joinToString("\n") { it.readText() }
            expect(swText.contains("https://cdn.example.com/fonts.css")).toEqual(true)
        } finally {
            rootDir.deleteRecursively()
        }
    }

    test("GenericUiResourceCompilerTask covers disabled early exit, multi-backend translations, escapes, ARGB color darkening, and upstream manifest entries") {
        val rootDir = wave9Group4TempDir("wave9-res-compiler")
        try {
            val project = ProjectBuilder.builder().withProjectDir(rootDir).build()
            val ktOut = File(rootDir, "out/kt")
            val backendOut = File(rootDir, "out/backend")

            val task = project.tasks.register("compileResWave9", GenericUiResourceCompilerTask::class.java).get()
            task.resourcesEnabled.set(false)
            task.projectRootPath.set(rootDir.absolutePath)
            task.resourcePackageName.set("com.example.res")
            task.candidateSourceDirs.set(listOf("src/commonMain/resources"))
            task.translateForAllBackends.set(true)
            task.kotlinOutputDirectory.set(ktOut)
            task.backendOutputDirectory.set(backendOut)
            task.compileResources()
            expect(ktOut.isDirectory).toEqual(true)

            val resRoot = File(rootDir, "src/commonMain/resources").apply { mkdirs() }
            val valuesDir = File(resRoot, "values").apply { mkdirs() }
            File(valuesDir, "strings.xml").writeText(
                """
                <resources>
                    <string name="escaped_msg">Line1\nLine2\t${'$'}var "quote" \\slash</string>
                    <color name="argb_eight">#ff112233</color>
                    <color name="invalid_hex">#nothex</color>
                </resources>
                """.trimIndent()
            )
            File(resRoot, "drawable").apply { mkdirs() }
            File(resRoot, "drawable/my_cursor.png").writeBytes(byteArrayOf(0x89.toByte(), 0x50, 0x4E, 0x47))
            File(resRoot, "raw").apply { mkdirs() }
            File(resRoot, "raw/config_note.txt").writeText("raw-body")
            File(resRoot, "xml").apply { mkdirs() }
            File(resRoot, "xml/rules.xml").writeText("<rules><allow/></rules>")
            File(resRoot, "font").apply { mkdirs() }
            File(resRoot, "font/ui_sans.ttf").writeBytes(byteArrayOf(0, 1, 0, 0))

            // Upstream manifest with entries omitting base64Data for font/raw/xml/style
            val upstreamManifest = File(rootDir, "upstream-manifest.json")
            upstreamManifest.writeText(
                """
                {
                  "schemaVersion": 1,
                  "scopeId": "upstream",
                  "moduleByte": 2,
                  "moduleGroupId": "com.example.up",
                  "scopePrefix": "gui",
                  "packageName": "com.example.up.res",
                  "entries": [
                    { "type": "FONT", "name": "up_font", "id": 101, "moduleLocalRelativePath": "font/up_font.ttf", "canonicalRelativePath": "gui/font/up_font.ttf", "nativeResourceKey": "font_up_font_ttf", "nativeLibraryGroupId": "up", "scopePrefix": "gui", "format": "ttf", "rawValue": "gui/font/up_font.ttf", "textContent": null, "base64Data": null, "viewBoxWidth": 24.0, "viewBoxHeight": 24.0 },
                    { "type": "RAW", "name": "up_raw", "id": 102, "moduleLocalRelativePath": "raw/up_raw.bin", "canonicalRelativePath": "gui/raw/up_raw.bin", "nativeResourceKey": "raw_up_raw_bin", "nativeLibraryGroupId": "up", "scopePrefix": "gui", "format": "bin", "rawValue": "gui/raw/up_raw.bin", "textContent": null, "base64Data": null, "viewBoxWidth": 24.0, "viewBoxHeight": 24.0 },
                    { "type": "XML", "name": "up_xml", "id": 103, "moduleLocalRelativePath": "xml/up_xml.xml", "canonicalRelativePath": "gui/xml/up_xml.xml", "nativeResourceKey": "xml_up_xml_xml", "nativeLibraryGroupId": "up", "scopePrefix": "gui", "format": "xml", "rawValue": "gui/xml/up_xml.xml", "textContent": "<root/>", "base64Data": null, "viewBoxWidth": 24.0, "viewBoxHeight": 24.0 }
                  ]
                }
                """.trimIndent()
            )

            task.resourcesEnabled.set(true)
            task.themeColor.set("#ff224466")
            task.themeMode.set("auto")
            task.upstreamResourceManifestPaths.set(listOf(upstreamManifest.absolutePath))
            // Leave appName unset so default fallback executes
            task.compileResources()

            expect(File(ktOut, "com/example/res/R.kt").isFile).toEqual(true)
            expect(File(ktOut, "com/example/res/GeneratedResourceRegistry.kt").isFile).toEqual(true)
            expect(File(backendOut, "windows/genericui_resources.rc").isFile).toEqual(true)
            expect(File(backendOut, "linux/genericui_app_resources.c").isFile).toEqual(true)
            expect(File(backendOut, "ios/en.lproj/Localizable.strings").isFile).toEqual(true)
            expect(File(backendOut, "ipados/en.lproj/Localizable.strings").isFile).toEqual(true)
            expect(File(backendOut, "web/genericui-resources.json").isFile).toEqual(true)
            expect(GenericUiResourceCompilerTask.canonicalStemOf("", "drawable", "logo")).toEqual("app/drawable/logo")
        } finally {
            rootDir.deleteRecursively()
        }
    }

    test("GenericUiFragmentScanner handles edge Kotlin syntax, malformed annotations, symbols, triple-quoted attrs, and unterminated char literals") {
        val dir = wave9Group4TempDir("wave9-scanner")
        try {
            val ktFile = File(dir, "ScannerEdges.kt")
            val tripleQuote = "\"\"\""
            ktFile.writeText(
                """
                package com.example.scan

                val unterminatedCharCommentEdge = 'x
                val emailLike = "user@domain"
                val ref = Foo::class

                @  SpacedAnn
                @123Bad
                @field:[FieldAnn]
                @field:456
                @GenericAnn<String>()
                @ExtSym(kind = Foo::class, nested = { 1, 2 })
                object Wave9ObjectSym

                @ExtSym
                fun wave9FuncSym() {}

                @MainAppFragment(
                    targets = [AppTarget.ANDROID],
                    label = ${tripleQuote}Multi
                Line Label${tripleQuote},
                    route = 42,
                    dialog = true
                )
                class `Weird Backtick Name`(val dep: String)
                """.trimIndent()
            )

            val frags = GenericUiFragmentScanner.scanSourceDirectories(listOf(dir))
            expect(frags.size).toEqual(1)
            val f = frags.single()
            expect(f.hasNoArgConstructor).toEqual(false)
            expect(f.hasIllegalMainDialogFlag).toEqual(true)
            expect(f.label.contains("Multi")).toEqual(true)

            val spec = ExtensionAnnotationScanSpec(
                extensionModulePath = ":ext:scan",
                simpleAnnotationNames = setOf("ExtSym"),
                targetKinds = setOf(
                    ExtensionAnnotationScanSpec.SymbolTargetKind.OBJECT,
                    ExtensionAnnotationScanSpec.SymbolTargetKind.FUNCTION
                )
            )
            val syms = GenericUiFragmentScanner.scanSourceDirectoriesSymbols(listOf(dir), listOf(spec))
            expect(syms.any { it.symbolName == "Wave9ObjectSym" }).toEqual(true)
            expect(syms.any { it.symbolName == "wave9FuncSym" }).toEqual(true)
        } finally {
            dir.deleteRecursively()
        }
    }
}
