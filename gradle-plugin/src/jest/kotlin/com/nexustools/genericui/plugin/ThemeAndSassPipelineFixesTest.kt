package com.nexustools.genericui.plugin

import com.nexustools.knode.jest.dsl.JestSuite
import com.nexustools.knode.jest.dsl.JestSuiteNode
import com.nexustools.knode.jest.dsl.expect
import com.nexustools.knode.jest.dsl.jestSuite
import org.gradle.testfixtures.ProjectBuilder
import java.io.File
import java.nio.file.Files

@JestSuite
val themeAndSassPipelineFixesSuite: JestSuiteNode = jestSuite("ThemeAndSassPipelineFixesTest") {

    it("GenericUiThemeConfig prevents top-level light surface leakage into dark mode in auto mode") {
        val cfg = GenericUiThemeConfig().apply {
            mode = "auto"
            primaryColor = "#E85D78"
            backgroundColor = "#FFFFFF"
            surfaceColor = "#F8F9FA"
            surfaceElevatedColor = "#FFFFFF"
            textPrimaryColor = "#212529"
            textSecondaryColor = "#6C757D"
            borderColor = "#DEE2E6"
            dark {
                primaryColor = "#FF7E96"
            }
        }
        val light = cfg.resolveLightColors()
        val dark = cfg.resolveDarkColors()

        expect(light[GenericUiThemeConfig.KEY_BACKGROUND]).toEqual("#FFFFFF")
        expect(light[GenericUiThemeConfig.KEY_SURFACE]).toEqual("#F8F9FA")
        expect(light[GenericUiThemeConfig.KEY_SURFACE_ELEVATED]).toEqual("#FFFFFF")

        expect(dark[GenericUiThemeConfig.KEY_PRIMARY]).toEqual("#FF7E96")
        expect(dark[GenericUiThemeConfig.KEY_BACKGROUND]).toEqual(GenericUiThemeConfig.DEFAULT_DARK_BACKGROUND)
        expect(dark[GenericUiThemeConfig.KEY_SURFACE]).toEqual(GenericUiThemeConfig.DEFAULT_DARK_SURFACE)
        expect(dark[GenericUiThemeConfig.KEY_SURFACE_ELEVATED]).not.toEqual("#FFFFFF")
        expect(dark[GenericUiThemeConfig.KEY_TEXT_PRIMARY]).toEqual(GenericUiThemeConfig.DEFAULT_DARK_TEXT_PRIMARY)
        expect(dark[GenericUiThemeConfig.KEY_TEXT_SECONDARY]).toEqual(GenericUiThemeConfig.DEFAULT_DARK_TEXT_SECONDARY)
        expect(dark[GenericUiThemeConfig.KEY_BORDER]).toEqual(GenericUiThemeConfig.DEFAULT_DARK_BORDER)
    }

    it("GenericUiSassCompileTask omits default #0d6efd preamble, computes WCAG on-* colors, and fixes delta CSS rules", timeoutMs = 30_000L) {
        val tempRoot = Files.createTempDirectory("genericui_sass_fixes_").toFile()
        try {
            val srcDir = File(tempRoot, "src/commonMain/resources/styles").apply { mkdirs() }
            val outDir = File(tempRoot, "build/compiled")
            val webCssDir = File(tempRoot, "build/web-css")
            val ktDir = File(tempRoot, "build/generated-kt")

            File(srcDir, "app.scss").writeText(
                """
                .consumer-card {
                  background-color: ${'$'}surface;
                  color: ${'$'}on-primary;
                }
                """.trimIndent(),
                Charsets.UTF_8
            )

            val project = ProjectBuilder.builder().withProjectDir(tempRoot).build()
            val task = project.tasks.register("compileAppSass", GenericUiSassCompileTask::class.java).get().apply {
                sourceDirectory.set(srcDir)
                compileSass.set(true)
                generateWebCss.set(true)
                precompileToKotlin.set(true)
                kotlinPackageName.set("com.example.sassfix")
                minify.set(false)
                includeBootstrapVariables.set(true)
                consumerApplicationMode.set(true)
                themeColor.set("#E85D78")
                themeMode.set("auto")
                lightThemeColors.set(
                    mapOf(
                        GenericUiThemeConfig.KEY_PRIMARY to "#E85D78",
                        GenericUiThemeConfig.KEY_SUCCESS to "#1F9D6B",
                        GenericUiThemeConfig.KEY_DANGER to "#D62851",
                        GenericUiThemeConfig.KEY_INFO to "#3B82F6",
                        GenericUiThemeConfig.KEY_SURFACE to "#F8F9FA"
                    )
                )
                darkThemeColors.set(
                    mapOf(
                        GenericUiThemeConfig.KEY_PRIMARY to "#FF7E96",
                        GenericUiThemeConfig.KEY_SUCCESS to "#38C990",
                        GenericUiThemeConfig.KEY_WARNING to "#FFC135",
                        GenericUiThemeConfig.KEY_INFO to "#BEDAFF",
                        GenericUiThemeConfig.KEY_SURFACE to "#1B202B"
                    )
                )
                outputDirectory.set(outDir)
                webCssOutputDirectory.set(webCssDir)
                kotlinOutputDirectory.set(ktDir)
            }
            task.compileStyles()

            val webAppCss = File(webCssDir, "app.css").readText(Charsets.UTF_8)
            expect(webAppCss.contains("--bs-primary: #0d6efd")).toBe(false)
            expect(webAppCss.contains(":root")).toBe(false)
            expect(webAppCss.contains(".consumer-card")).toBe(true)

            val lightPalette = mapOf(
                GenericUiThemeConfig.KEY_PRIMARY to "#E85D78",
                GenericUiThemeConfig.KEY_SUCCESS to "#1F9D6B",
                GenericUiThemeConfig.KEY_DANGER to "#D62851",
                GenericUiThemeConfig.KEY_INFO to "#3B82F6"
            )
            val darkPalette = mapOf(
                GenericUiThemeConfig.KEY_PRIMARY to "#FF7E96",
                GenericUiThemeConfig.KEY_SUCCESS to "#38C990",
                GenericUiThemeConfig.KEY_WARNING to "#FFC135",
                GenericUiThemeConfig.KEY_INFO to "#BEDAFF",
                GenericUiThemeConfig.KEY_SURFACE to "#1B202B"
            )
            val lightVars = GenericUiSassCompileTask.buildThemeScssVariables(lightPalette, lightPalette, darkPalette, "light")
            val darkVars = GenericUiSassCompileTask.buildThemeScssVariables(darkPalette, lightPalette, darkPalette, "dark")

            expect(lightVars["on-primary"]).toEqual("#ffffff")
            expect(lightVars["on-success"]).toEqual("#ffffff")
            expect(lightVars["on-danger"]).toEqual("#ffffff")
            expect(lightVars["on-info"]).toEqual("#ffffff")

            expect(darkVars["on-primary"]).toEqual("#121212")
            expect(darkVars["on-success"]).toEqual("#121212")
            expect(darkVars["on-warning"]).toEqual("#121212")
            expect(darkVars["on-info"]).toEqual("#121212")

            // Delta CSS: duplicate base selectors merge, state rules re-emit under dark, html/:root scope properly
            val deltaCss = GenericUiSassCompileTask.compileThemedScssForLightAndDarkStatic(
                source = """
                    :root {
                      --custom-accent: ${'$'}primary;
                    }
                    html {
                      background-color: ${'$'}surface;
                    }
                    .episode-row {
                      color: #212529;
                      background-color: ${'$'}surface;
                      &:hover {
                        color: #ffffff;
                        opacity: 0.92;
                      }
                      &.active {
                        color: #ffffff;
                        border-color: ${'$'}primary;
                      }
                    }
                    .episode-row {
                      color: ${'$'}text;
                    }
                """.trimIndent(),
                lightPalette = lightPalette + (GenericUiThemeConfig.KEY_TEXT_PRIMARY to "#212529") + (GenericUiThemeConfig.KEY_SURFACE to "#F8F9FA"),
                darkPalette = darkPalette + (GenericUiThemeConfig.KEY_TEXT_PRIMARY to "#F8FAFC") + (GenericUiThemeConfig.KEY_SURFACE to "#1B202B"),
                themeMode = "auto",
                minifyOutput = false,
                targetBackendMask = GenericUiBackendStyleMask.WEB
            )

            expect(deltaCss.contains("[data-bs-theme=\"dark\"] html")).toBe(false)
            expect(deltaCss.contains("[data-bs-theme=\"dark\"] :root")).toBe(false)
            expect(deltaCss.contains("html[data-bs-theme=\"dark\"]")).toBe(true)
            expect(deltaCss.contains(":root[data-bs-theme=\"dark\"]")).toBe(true)
            expect(deltaCss.contains("[data-bs-theme=\"dark\"] .episode-row")).toBe(true)
            expect(deltaCss.contains("[data-bs-theme=\"dark\"] .episode-row:hover")).toBe(true)
            expect(deltaCss.contains("[data-bs-theme=\"dark\"] .episode-row.active")).toBe(true)

            // Dark default emits [data-bs-theme="light"] and :system Kotlin maps it to .bs-theme-light
            val darkDefaultSystemCss = GenericUiSassCompileTask.compileThemedScssForLightAndDarkStatic(
                source = ".mode-box { background-color: ${'$'}surface; }",
                lightPalette = mapOf(GenericUiThemeConfig.KEY_SURFACE to "#FFFFFF"),
                darkPalette = mapOf(GenericUiThemeConfig.KEY_SURFACE to "#1B202B"),
                themeMode = "dark",
                minifyOutput = false,
                targetBackendMask = GenericUiBackendStyleMask.SYSTEM
            )
            expect(darkDefaultSystemCss.contains("[data-bs-theme=\"light\"] .mode-box")).toBe(true)

            val systemKt = task.generatePrecompiledKotlinSource(
                cssText = darkDefaultSystemCss,
                packageName = "com.example.sassfix",
                objectName = "DarkDefaultThemeStyleSheet",
                stylesheetName = "genericui-theme",
                cssResourcePath = "gui/genericui-theme.css",
                isThemeStyleSheet = true
            )
            expect(systemKt.contains("bs-theme-light")).toBe(true)
        } finally {
            tempRoot.deleteRecursively()
        }
    }

    it("GenericUiWebDistributionTask fixes CSS selectors, Bootstrap 5.3 vars, load order, FOUC script, sha1, and duplicate staging", timeoutMs = 30_000L) {
        val tempRoot = Files.createTempDirectory("genericui_webdist_fixes_").toFile()
        try {
            val buildDir = File(tempRoot, "build").apply { mkdirs() }
            val outDir = File(buildDir, "dist/web/development").apply { mkdirs() }
            val webCssDir = File(buildDir, "generated/genericui/web-css").apply { mkdirs() }
            File(webCssDir, "genericui-theme.css").writeText("/* duplicate theme should not stage to app/ */", Charsets.UTF_8)
            File(webCssDir, "styles/app.css").apply {
                parentFile?.mkdirs()
                writeText(".app-shell { display: flex; }", Charsets.UTF_8)
            }
            val jsDir = File(buildDir, "dist/js/developmentExecutable").apply { mkdirs() }
            File(jsDir, "myapp.js").writeText("console.log('boot');", Charsets.UTF_8)

            val project = ProjectBuilder.builder().withProjectDir(tempRoot).build()
            val task = project.tasks.register("webDistFixes", GenericUiWebDistributionTask::class.java).get().apply {
                projectRootPath.set(tempRoot.absolutePath)
                projectBuildPath.set(buildDir.absolutePath)
                baseName.set("myapp")
                appName.set("My App")
                themeMode.set("auto")
                themeColor.set("#E85D78")
                hasCustomThemeOverrides.set(true)
                lightThemeColors.set(
                    mapOf(
                        GenericUiThemeConfig.KEY_PRIMARY to "#E85D78",
                        GenericUiThemeConfig.KEY_SECONDARY to "#6C757D",
                        GenericUiThemeConfig.KEY_BACKGROUND to "#FFFFFF",
                        GenericUiThemeConfig.KEY_SURFACE to "#F8F9FA",
                        GenericUiThemeConfig.KEY_SURFACE_ELEVATED to "#FFFFFF",
                        GenericUiThemeConfig.KEY_TEXT_PRIMARY to "#212529",
                        GenericUiThemeConfig.KEY_TEXT_SECONDARY to "#6C757D",
                        GenericUiThemeConfig.KEY_BORDER to "#DEE2E6"
                    )
                )
                darkThemeColors.set(
                    mapOf(
                        GenericUiThemeConfig.KEY_PRIMARY to "#FF7E96",
                        GenericUiThemeConfig.KEY_SECONDARY to "#8E7A86",
                        GenericUiThemeConfig.KEY_BACKGROUND to "#111621",
                        GenericUiThemeConfig.KEY_SURFACE to "#1B202B",
                        GenericUiThemeConfig.KEY_SURFACE_ELEVATED to "#232A38",
                        GenericUiThemeConfig.KEY_TEXT_PRIMARY to "#F8FAFC",
                        GenericUiThemeConfig.KEY_TEXT_SECONDARY to "#A1ACC0",
                        GenericUiThemeConfig.KEY_BORDER to "#2E3748"
                    )
                )
                globalStyleSheet.set("styles/app.scss")
                jsOutputDirs.from(jsDir)
                outputDirectory.set(outDir)
            }
            task.packageWebDistribution()

            // Duplicate app/genericui-theme.css must NOT be staged
            expect(File(outDir, "app/genericui-theme.css").exists()).toBe(false)

            // Validate index.html load order, sha1 query, and pre-paint auto theme script
            val indexHtml = File(outDir, "index.html").readText(Charsets.UTF_8)
            expect(indexHtml.contains("<script id=\"genericui-theme-init\">")).toBe(true)
            expect(indexHtml.contains("gui/genericui-theme.css?")).toBe(true)
            val initPos = indexHtml.indexOf("genericui-theme-init")
            val bootstrapPos = indexHtml.indexOf("gui/bootstrap.min.css")
            val genericuiPos = indexHtml.indexOf("gui/genericui.css")
            val themePos = indexHtml.indexOf("gui/genericui-theme.css?")
            val appPos = indexHtml.indexOf("app/styles/app.css?")
            expect(initPos in 0 until bootstrapPos).toBe(true)
            expect(bootstrapPos in 0 until genericuiPos).toBe(true)
            expect(genericuiPos in 0 until themePos).toBe(true)
            expect(themePos in 0 until appPos).toBe(true)

            // Validate gui/genericui-theme.css selectors & tokens
            val themeCss = File(outDir, "gui/genericui-theme.css").readText(Charsets.UTF_8)
            expect(themeCss.contains(":root, [data-bs-theme=\"light\"] .")).toBe(false)
            expect(themeCss.contains("[data-bs-theme=\"dark\"] .btn-primary, .btn-primary")).toBe(false)
            expect(themeCss.contains("[data-bs-theme=\"dark\"] .bg-primary, .bg-primary")).toBe(false)
            expect(themeCss.contains("color-scheme: light;")).toBe(true)
            expect(themeCss.contains("color-scheme: dark;")).toBe(true)
            expect(themeCss.contains("--bs-modal-bg: #FFFFFF;")).toBe(true)
            expect(themeCss.contains("--bs-modal-bg: #232A38;")).toBe(true)
            expect(themeCss.contains("--bs-card-bg:")).toBe(true)
            expect(themeCss.contains("--bs-dropdown-bg:")).toBe(true)
            expect(themeCss.contains("--bs-popover-bg:")).toBe(true)
            expect(themeCss.contains("--bs-table-bg:")).toBe(true)

            // Dark primary #FF7E96 -> WCAG #121212 text; light #E85D78 -> #ffffff
            val darkSection = themeCss.substring(themeCss.indexOf("[data-bs-theme=\"dark\"] {"))
            expect(darkSection.contains("--bs-btn-color: #121212;")).toBe(true)
            expect(darkSection.contains("--bs-btn-color: #F8FAFC;")).toBe(true) // .btn-outline-secondary uses textPrimary
            expect(darkSection.contains("--bs-btn-border-color: #2E3748;")).toBe(true) // .btn-outline-secondary uses border
        } finally {
            tempRoot.deleteRecursively()
        }
    }
}
