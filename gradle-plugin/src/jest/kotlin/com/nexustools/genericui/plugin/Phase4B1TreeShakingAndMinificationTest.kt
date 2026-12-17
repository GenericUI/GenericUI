package com.nexustools.genericui.plugin

import com.nexustools.knode.jest.dsl.JestSuite
import com.nexustools.knode.jest.dsl.JestSuiteNode
import com.nexustools.knode.jest.dsl.expect
import com.nexustools.knode.jest.dsl.jestSuite
import org.gradle.testfixtures.ProjectBuilder
import java.io.File
import java.nio.file.Files

@JestSuite
val phase4B1TreeShakingAndMinificationSuite: JestSuiteNode = jestSuite("Phase4B1TreeShakingAndMinification") {

    it("supports treeShakableRegistry with keepResources globs and prunes mobile cross-platform assets", timeoutMs = 45_000L) {
        val tempDir = Files.createTempDirectory("genericui-4b1-treeshake").toFile()
        try {
            val projDir = File(tempDir, "proj").apply { mkdirs() }
            val resDir = File(projDir, "src/commonMain/resources").apply { mkdirs() }

            val pngBytes = byteArrayOf(
                0x89.toByte(), 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A,
                0x00, 0x00, 0x00, 0x0D, 0x49, 0x48, 0x44, 0x52,
                0x00, 0x00, 0x00, 0x01, 0x00, 0x00, 0x00, 0x01,
                0x08, 0x06, 0x00, 0x00, 0x00, 0x1F, 0x15, 0xC4.toByte(), 0x89.toByte(),
                0x00, 0x00, 0x00, 0x0A, 0x49, 0x44, 0x41, 0x54,
                0x78, 0x9C.toByte(), 0x63, 0x00, 0x01, 0x00, 0x00, 0x05, 0x00, 0x01,
                0x0D, 0x0A, 0x2D, 0xB4.toByte(),
                0x00, 0x00, 0x00, 0x00, 0x49, 0x45, 0x4E, 0x44,
                0xAE.toByte(), 0x42, 0x60, 0x82.toByte()
            )
            File(resDir, "drawable/kept_badge.png").apply { parentFile?.mkdirs(); writeBytes(pngBytes) }
            File(resDir, "drawable/nav/ic_1.png").apply { parentFile?.mkdirs(); writeBytes(pngBytes) }
            File(resDir, "drawable/unused_logo.png").apply { parentFile?.mkdirs(); writeBytes(pngBytes) }
            File(resDir, "drawable/favicon.ico").apply { parentFile?.mkdirs(); writeBytes(byteArrayOf(0, 0, 1, 0)) }
            File(resDir, "style/app.scss").apply { parentFile?.mkdirs(); writeText(".app-shell { color: #336699; }\n") }
            File(resDir, "raw/bootstrap.bundle.min.js").apply { parentFile?.mkdirs(); writeText("/* web bootstrap */") }
            File(resDir, "raw/pointer.cur").apply { parentFile?.mkdirs(); writeBytes(byteArrayOf(0, 0, 2, 0)) }
            File(resDir, "raw/app.desktop").apply { parentFile?.mkdirs(); writeText("[Desktop Entry]") }
            File(resDir, "font/bootstrap-icons.woff2").apply { parentFile?.mkdirs(); writeBytes(byteArrayOf(0x77, 0x4F, 0x46, 0x32)) }
            File(resDir, "xml/genericui-namespace.xml").apply { parentFile?.mkdirs(); writeText("<genericui/>") }
            File(resDir, "values/strings.xml").apply {
                parentFile?.mkdirs()
                writeText(
                    """
                    <resources>
                        <string name="app_name">TreeApp</string>
                        <string name="unused_label">Unused</string>
                        <color name="theme_color">#336699</color>
                    </resources>
                    """.trimIndent()
                )
            }

            val ktOut = File(tempDir, "kt-out")
            val backendOut = File(tempDir, "backends-out")
            val project = ProjectBuilder.builder().withProjectDir(projDir).build()
            val resTask = project.tasks.register("compileTreeShakeTest", GenericUiResourceCompilerTask::class.java).get().apply {
                resourcesEnabled.set(true)
                projectRootPath.set(projDir.absolutePath)
                resourcePackageName.set("com.example.tree.res")
                candidateSourceDirs.set(listOf("src/commonMain/resources"))
                translateForAllBackends.set(true)
                appName.set("TreeApp")
                treeShakableRegistry.set(true)
                keepResources.set(listOf("app/drawable/kept*", "string/app_name", "drawable/nav/ic_?"))
                kotlinOutputDirectory.set(ktOut)
                backendOutputDirectory.set(backendOut)
            }
            resTask.compileResources()

            val regKt = File(ktOut, "com/example/tree/res/GeneratedResourceRegistry.kt").readText(Charsets.UTF_8)
            val rKt = File(ktOut, "com/example/tree/res/R.kt").readText(Charsets.UTF_8)
            val rcKt = File(ktOut, "com/example/tree/res/RC.kt").readText(Charsets.UTF_8)
            val resourceKt = File(ktOut, "com/example/tree/res/Resource.kt").readText(Charsets.UTF_8)

            expect(regKt.contains("fun ensureMetadataInitialized()")).toBe(true)
            expect(regKt.contains("internal fun obtainDrawable_app_drawable_kept_badge(): DrawableResourceID")).toBe(true)
            expect(regKt.contains("internal fun obtainDrawable_app_drawable_unused_logo(): DrawableResourceID")).toBe(true)

            val ensureInitBody = regKt.substringAfter("fun ensureInitialized() {").substringBefore("\n    }")
            expect(ensureInitBody.contains("ensureMetadataInitialized()")).toBe(true)
            expect(ensureInitBody.contains("obtainDrawable_app_drawable_kept_badge()")).toBe(true)
            expect(ensureInitBody.contains("obtainDrawable_app_drawable_nav_ic_1()")).toBe(true)
            expect(ensureInitBody.contains("obtainString_app_string_app_name()")).toBe(true)
            expect(ensureInitBody.contains("obtainDrawable_app_drawable_unused_logo()")).toBe(false)
            expect(ensureInitBody.contains("obtainString_app_string_unused_label()")).toBe(false)

            expect(rKt.contains("get() = GeneratedResourceRegistry.obtainDrawable_app_drawable_kept_badge()")).toBe(true)
            expect(resourceKt.contains("get() = GeneratedResourceRegistry.obtainDrawable_app_drawable_kept_badge()")).toBe(true)
            expect(rKt.contains("GeneratedResourceRegistry.ensureMetadataInitialized()")).toBe(true)
            expect(rcKt.contains("GeneratedResourceRegistry.ensureMetadataInitialized()")).toBe(true)
            expect(resourceKt.contains("GeneratedResourceRegistry.ensureMetadataInitialized()")).toBe(true)

            val rDrawableSection = rKt.substringAfter("object drawable {").substringBefore("object string {")
            expect(rDrawableSection.contains("ensureInitialized()")).toBe(false)

            for (appleTarget in listOf("ios", "ipados")) {
                val appleDir = File(backendOut, appleTarget)
                val xcassets = File(appleDir, "Assets.xcassets")
                expect(File(appleDir, "icon.icns").exists()).toBe(false)
                expect(File(xcassets, "AppIcon.appiconset/icon.png").isFile).toBe(true)
                expect(File(xcassets, "AppIcon.appiconset/icon.icns").exists()).toBe(false)
                expect(File(xcassets, "AccentColor.colorset/Contents.json").isFile).toBe(true)
                expect(xcassets.walkTopDown().any { it.isDirectory && it.name.endsWith(".imageset") }).toBe(false)
                expect(appleDir.walkTopDown().any {
                    it.isFile && (
                        it.name == "favicon.ico" ||
                            it.extension in setOf("cur", "desktop", "rc", "scss", "sass") ||
                            it.name.startsWith("bootstrap") ||
                            it.name == "genericui-namespace.xml"
                        )
                }).toBe(false)
            }

            val androidRes = File(backendOut, "android/res")
            expect(androidRes.walkTopDown().any {
                it.isFile && (
                    it.name.contains("bootstrap") ||
                        it.name.contains("genericui_namespace") ||
                        it.extension in setOf("scss", "sass", "css")
                    )
            }).toBe(false)
            expect(File(androidRes, "drawable/app_drawable_kept_badge.png").isFile).toBe(true)
            expect(File(androidRes, "values/strings.xml").isFile).toBe(true)
        } finally {
            tempDir.deleteRecursively()
        }
    }

    it("strips debug artifacts and minifies CSS safely in WebDistribution and Sass tasks without runtime CSS parsing", timeoutMs = 45_000L) {
        val tempDir = Files.createTempDirectory("genericui-4b1-web-css").toFile()
        try {
            val projDir = File(tempDir, "proj").apply { mkdirs() }
            val buildDir = File(projDir, "build").apply { mkdirs() }
            val stylesRoot = File(projDir, "src/commonMain/resources/styles").apply { mkdirs() }
            val scssFile = File(stylesRoot, "app.scss").apply {
                writeText(
                    """
                    .card-a {
                        --custom-accent: #112233;
                        color: #ffffff;
                        width: calc(100% - 16px);
                    }
                    .card-b {
                        --custom-accent: #112233;
                        color: #ffffff;
                        width: calc(100% - 16px);
                    }
                    @web {
                        .web-only {
                            opacity: 0.5;
                        }
                    }
                    """.trimIndent()
                )
            }

            val devWebOut = File(buildDir, "generated/genericui/web-css-dev")
            val project = ProjectBuilder.builder().withProjectDir(projDir).build()
            val sassDevTask = project.tasks.register("compileSass4B1Dev", GenericUiSassCompileTask::class.java).get().apply {
                sourceDirectory.set(stylesRoot)
                compileSass.set(true)
                generateWebCss.set(true)
                precompileToKotlin.set(false)
                minify.set(false)
                minifyWebCss.set(false)
                emitSourceMaps.set(true)
                includeBootstrapVariables.set(false)
                outputDirectory.set(File(buildDir, "generated/genericui/styles-dev"))
                webCssOutputDirectory.set(devWebOut)
                kotlinOutputDirectory.set(File(buildDir, "generated/genericui/sass-kt-dev"))
            }
            sassDevTask.compileStyles()

            expect(File(devWebOut, "app.css.map").isFile).toBe(true)
            expect(File(devWebOut, "app.css").readText(Charsets.UTF_8).contains("sourceMappingURL=app.css.map")).toBe(true)

            val prodWebOut = File(buildDir, "generated/genericui/web-css")
            val prodKtOut = File(buildDir, "generated/genericui/sass-kt")
            val sassProdTask = project.tasks.register("compileSass4B1Prod", GenericUiSassCompileTask::class.java).get().apply {
                sourceDirectory.set(stylesRoot)
                compileSass.set(true)
                generateWebCss.set(true)
                precompileToKotlin.set(true)
                kotlinPackageName.set("com.example.tree.styles")
                minify.set(false)
                minifyWebCss.set(true)
                emitSourceMaps.set(false)
                allowedBackendMask.set(GenericUiBackendStyleMask.SYSTEM)
                includeBootstrapVariables.set(false)
                outputDirectory.set(File(buildDir, "generated/genericui/styles"))
                webCssOutputDirectory.set(prodWebOut)
                kotlinOutputDirectory.set(prodKtOut)
            }
            sassProdTask.compileStyles()

            val webCss = File(prodWebOut, "app.css").readText(Charsets.UTF_8)
            expect(webCss.contains("calc(100% - 16px)")).toBe(true)
            expect(webCss.contains("sourceMappingURL")).toBe(false)
            expect(File(prodWebOut, "app.css.map").exists()).toBe(false)

            val ktSources = prodKtOut.walkTopDown().filter { it.isFile && it.extension == "kt" }.toList()
            expect(ktSources.isNotEmpty()).toBe(true)
            val generatedKt = ktSources.first().readText(Charsets.UTF_8)
            expect(generatedKt.contains("CompiledSelectorSegment.parseChain")).toBe(false)
            expect(generatedKt.contains("CssDeclarationApplyUtil.fromDeclarations")).toBe(false)
            expect(generatedKt.contains("\"--custom-accent\" to \"#112233\"")).toBe(true)
            expect(generatedKt.contains("\"color\" to")).toBe(false)
            expect(generatedKt.contains("sharedStyle0")).toBe(true)
            expect(generatedKt.contains("override val ruleSet: BlinkRuleBucketMap by lazy")).toBe(true)
            expect(generatedKt.contains(".web-only")).toBe(false)

            val precompilerOut = File(tempDir, "precompiled-out")
            GenericUiModuleStylePrecompiler.precompileModuleStyleSheets(
                specs = listOf(
                    mapOf(
                        "scssFile" to scssFile,
                        "objectName" to "TestModuleBlinkStyleSheet",
                        "stylesheetName" to "app",
                        "cssResourcePath" to "app/styles/app.css",
                        "canonicalRelPath" to "app/styles/app.css",
                        "resourceId" to 0x7f0c0001,
                        "moduleGroupId" to "test-app"
                    )
                ),
                outputRootDir = precompilerOut
            )
            val modKt = File(precompilerOut, "com/nexustools/genericui/system/style/TestModuleBlinkStyleSheet.kt").readText(Charsets.UTF_8)
            expect(modKt.contains("CompiledSelectorSegment.parseChain")).toBe(false)
            expect(modKt.contains("CssDeclarationApplyUtil.fromDeclarations")).toBe(false)
            expect(modKt.contains("sharedStyle0")).toBe(true)
            expect(modKt.contains("override val ruleSet: BlinkRuleBucketMap by lazy")).toBe(true)

            val stagedWebRes = File(buildDir, "generated/genericui/resources/backends/web/app").apply { mkdirs() }
            File(stagedWebRes, "raw.scss").writeText(".raw { color: red; }")
            File(stagedWebRes, "extra.css").writeText("/* comment */\n.card { width: calc(100% - 16px); content: \"a /* keep */ b\"; }")
            File(stagedWebRes, "extra.css.map").writeText("{\"version\":3}")

            val distOut = File(tempDir, "web-dist")
            val webDist = project.tasks.register("packageWeb4B1", GenericUiWebDistributionTask::class.java).get().apply {
                projectRootPath.set(projDir.absolutePath)
                projectBuildPath.set(buildDir.absolutePath)
                appName.set("StripApp")
                baseName.set("strip-app")
                stripDebugData.set(true)
                outputDirectory.set(distOut)
            }
            webDist.packageWebDistribution()

            expect(File(distOut, "app/raw.scss").exists()).toBe(false)
            expect(File(distOut, "app/extra.css.map").exists()).toBe(false)
            val distExtraCss = File(distOut, "app/extra.css").readText(Charsets.UTF_8)
            expect(distExtraCss.contains("/* comment */")).toBe(false)
            expect(distExtraCss.contains("calc(100% - 16px)")).toBe(true)
            expect(distExtraCss.contains("\"a /* keep */ b\"")).toBe(true)
        } finally {
            tempDir.deleteRecursively()
        }
    }
}
