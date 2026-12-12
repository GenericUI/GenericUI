package com.nexustools.genericui.plugin

import org.gradle.testfixtures.ProjectBuilder
import java.io.File
import java.nio.file.Files
import com.nexustools.knode.jest.dsl.JestSuite
import com.nexustools.knode.jest.dsl.JestSuiteNode
import com.nexustools.knode.jest.dsl.jestSuite

@JestSuite
val genericUiSassCompileTaskBackendTagsSuite: JestSuiteNode = jestSuite("GenericUiSassCompileTaskBackendTagsTest") {

    it("GenericUiBackendStyleMask parses expressions canonicalizes and detects directives accurately", timeoutMs = 30_000L) {

        expect(GenericUiBackendStyleMask.parseToken("macos")).toEqual(GenericUiBackendStyleMask.MACOS)
        expect(GenericUiBackendStyleMask.parseToken("Darwin")).toEqual(GenericUiBackendStyleMask.MACOS)
        expect(GenericUiBackendStyleMask.parseToken("system")).toEqual(GenericUiBackendStyleMask.SYSTEM)
        expect(GenericUiBackendStyleMask.parseToken("desktop")).toEqual(GenericUiBackendStyleMask.DESKTOP)
        expect(GenericUiBackendStyleMask.parseToken("mobile")).toEqual(GenericUiBackendStyleMask.MOBILE)
        expect(GenericUiBackendStyleMask.parseToken("apple")).toEqual(GenericUiBackendStyleMask.APPLE)
        expect(GenericUiBackendStyleMask.parseToken("browser")).toEqual(GenericUiBackendStyleMask.WEB)
        expect(GenericUiBackendStyleMask.parseToken("media")).toBeNull()

        expect(GenericUiBackendStyleMask.parseExpression("not web")).toEqual(GenericUiBackendStyleMask.SYSTEM)
        expect(GenericUiBackendStyleMask.parseExpression("windows, linux")).toEqual(GenericUiBackendStyleMask.WINDOWS or GenericUiBackendStyleMask.LINUX)
        expect(GenericUiBackendStyleMask.parseExpression("apple and not macos")).toEqual(GenericUiBackendStyleMask.IOS_FAMILY)
        expect(GenericUiBackendStyleMask.parseExpression("not macos and desktop")).toEqual(GenericUiBackendStyleMask.DESKTOP and GenericUiBackendStyleMask.MACOS.inv())
        expect(GenericUiBackendStyleMask.parseExpression("desktop or mobile and not android")).toEqual(GenericUiBackendStyleMask.DESKTOP or GenericUiBackendStyleMask.IOS_FAMILY)
        expect(GenericUiBackendStyleMask.parseExpression("(windows or macos) and not swing")).toEqual(GenericUiBackendStyleMask.WINDOWS or GenericUiBackendStyleMask.MACOS)
        expect(GenericUiBackendStyleMask.parseExpression("")).toBeNull()
        expect(GenericUiBackendStyleMask.parseExpression("windows, ")).toBeNull()
        expect(GenericUiBackendStyleMask.parseExpression("(windows")).toBeNull()
        expect(GenericUiBackendStyleMask.parseExpression("unknown_platform")).toBeNull()

        expect(GenericUiBackendStyleMask.parseDirectiveHeader("@macos")).toEqual(GenericUiBackendStyleMask.MACOS)
        expect(GenericUiBackendStyleMask.parseDirectiveHeader("@web")).toEqual(GenericUiBackendStyleMask.WEB)
        expect(GenericUiBackendStyleMask.parseDirectiveHeader("@backend(not web)")).toEqual(GenericUiBackendStyleMask.SYSTEM)
        expect(GenericUiBackendStyleMask.parseDirectiveHeader("@platform(apple and not macos)")).toEqual(GenericUiBackendStyleMask.IOS_FAMILY)
        expect(GenericUiBackendStyleMask.parseDirectiveHeader("@target(desktop and not swing)")).toEqual(GenericUiBackendStyleMask.NATIVE_DESKTOP)
        expect(GenericUiBackendStyleMask.parseDirectiveHeader("@media (min-width: 768px)")).toBeNull()
        expect(GenericUiBackendStyleMask.parseDirectiveHeader("@keyframes pulse")).toBeNull()
        expect(GenericUiBackendStyleMask.parseDirectiveHeader("@-webkit-keyframes pulse")).toBeNull()
        expect(GenericUiBackendStyleMask.parseDirectiveHeader("@supports (display: grid)")).toBeNull()
        expect(GenericUiBackendStyleMask.parseDirectiveHeader("@font-face")).toBeNull()
        expect(GenericUiBackendStyleMask.parseDirectiveHeader("@layer base")).toBeNull()
        expect(GenericUiBackendStyleMask.parseDirectiveHeader("@container (min-width: 400px)")).toBeNull()
        expect(GenericUiBackendStyleMask.parseDirectiveHeader("@property --x")).toBeNull()

        val winLinux = GenericUiBackendStyleMask.WINDOWS or GenericUiBackendStyleMask.LINUX
        expect(GenericUiBackendStyleMask.formatCanonicalDirective(winLinux)).toEqual("@backend(windows, gtk, kde)")
        expect(GenericUiBackendStyleMask.parseDirectiveHeader(GenericUiBackendStyleMask.formatCanonicalDirective(winLinux))).toEqual(winLinux)
        expect(GenericUiBackendStyleMask.formatCanonicalDirective(GenericUiBackendStyleMask.MACOS)).toEqual("@macos")
        expect(GenericUiBackendStyleMask.formatKotlinExpr(GenericUiBackendStyleMask.ALL)).toEqual("BackendStyleMask.ALL")
        expect(GenericUiBackendStyleMask.formatKotlinExpr(GenericUiBackendStyleMask.MACOS)).toEqual("BackendStyleMask.MACOS")
        expect(GenericUiBackendStyleMask.formatKotlinExpr(GenericUiBackendStyleMask.DESKTOP)).toEqual("BackendStyleMask.DESKTOP")
        expect(GenericUiBackendStyleMask.formatKotlinExpr(winLinux)).toEqual("0x00D")

        expect(GenericUiBackendStyleMask.containsGenericUiBackendDirective("/* @macos { .a { color: red; } } */\n.b { content: \"@web {}\"; }\n@media (min-width: 600px) { .c { color: blue; } }")).toBe(false)
        expect(GenericUiBackendStyleMask.containsGenericUiBackendDirective("@media (min-width: 600px) {\n  @macos { .c { color: blue; } }\n}")).toBe(true)

    }


    it("compileGenericUiSass strips non-web directives unwraps web directives and emits backendMask in Kotlin", timeoutMs = 30_000L) {

        val workRoot = Files.createTempDirectory("genericui_backend_tags_test_").toFile()
        try {
            val project = ProjectBuilder.builder().withName("backend-tags-app").withProjectDir(workRoot).build()
            project.group = "com.example.tags"
            project.pluginManager.apply("com.nexustools.genericui")

            val ext = project.extensions.getByType(GenericUiExtension::class.java)
            ext.app {
                id = "com.example.tags"
                name = "TagsApp"
                packageName = "com.example.tags"
            }
            ext.backends {
                all()
            }
            ext.styles {
                compileSass = true
                generateWebCss = true
                precompileToKotlin = true
                includeBootstrapVariables = false
                webCssBundleFileName = "bundle.css"
                sourceDir = "src/commonMain/resources"
            }
            ext.theme {
                primaryColor = "#2563eb"
                accentColor = "#ff5500"
                light {
                    surfaceColor = "#ffffff"
                }
                dark {
                    accentColor = "#38bdf8"
                    surfaceColor = "#0f172a"
                }
            }

            val resDir = File(workRoot, "src/commonMain/resources").apply { mkdirs() }
            val stylesSubDir = File(resDir, "styles").apply { mkdirs() }

            File(resDir, "style.scss").writeText(
                """
                .shared-box {
                  opacity: 0.9;
                }

                @macos {
                  .mac-only {
                    padding: 14px;
                  }
                  @keyframes macPulse {
                    from { opacity: 0.2; }
                    to { opacity: 1; }
                  }
                }

                @system {
                  .system-only {
                    margin: 6px;
                  }
                }

                @desktop {
                  .desktop-only {
                    border-width: 1px;
                  }
                }

                @mobile {
                  .mobile-only {
                    padding: 20px;
                  }
                  @macos {
                    .contradictory-never-emitted {
                      opacity: 0;
                    }
                  }
                }

                @apple {
                  .apple-only {
                    border-radius: 10px;
                  }
                }

                @backend(windows, linux) {
                  .win-linux-only {
                    margin-left: 4px;
                  }
                }

                @platform(apple and not macos) {
                  .ios-family-only {
                    margin-top: 8px;
                  }
                }

                @backend(not web) {
                  .not-web-only {
                    z-index: 5;
                  }
                }

                @web {
                  .web-only {
                    padding: 2px;
                  }
                  @keyframes webFade {
                    0% { opacity: 0; }
                    100% { opacity: 1; }
                  }
                }

                @browser {
                  .browser-only {
                    margin-right: 3px;
                  }
                }

                .card {
                  width: 100%;
                  @macos {
                    padding: 12px;
                  }
                  @web {
                    padding: 16px;
                  }
                }

                @media (min-width: 768px) {
                  @macos {
                    .wide-mac {
                      width: 640px;
                    }
                  }
                }
                """.trimIndent(),
                Charsets.UTF_8
            )

            File(stylesSubDir, "app.scss").writeText(
                """
                @macos {
                  .nested-mac {
                    color: #111111;
                  }
                }
                @web {
                  .nested-web {
                    color: #222222;
                  }
                }
                """.trimIndent(),
                Charsets.UTF_8
            )

            File(resDir, "theme.scss").writeText(
                """
                .theme-shared {
                  color: ${'$'}accent;
                }
                @macos {
                  .theme-mac {
                    background-color: ${'$'}accent;
                  }
                }
                @desktop {
                  .theme-desktop {
                    border-color: ${'$'}primary;
                  }
                }
                @web {
                  .theme-web {
                    background-color: ${'$'}accent;
                  }
                }
                """.trimIndent(),
                Charsets.UTF_8
            )

            val sassTask = project.tasks.getByName("compileGenericUiSass") as GenericUiSassCompileTask
            sassTask.compileStyles()

            val webCssDir = sassTask.webCssOutputDirectory.get().asFile
            val webStyleCss = File(webCssDir, "style.css").readText(Charsets.UTF_8)
            val webNestedAppCss = File(webCssDir, "styles/app.css").readText(Charsets.UTF_8)
            val webRootAppCss = File(webCssDir, "app.css").readText(Charsets.UTF_8)
            val webBundleCss = File(webCssDir, "bundle.css").readText(Charsets.UTF_8)
            val webThemeCss = File(webCssDir, "genericui-theme.css").readText(Charsets.UTF_8)

            for ((label, css) in listOf(
                "web style.css" to webStyleCss,
                "web styles/app.css" to webNestedAppCss,
                "web root app.css" to webRootAppCss,
                "web bundle.css" to webBundleCss,
                "web genericui-theme.css" to webThemeCss
            )) {
                expect(GenericUiBackendStyleMask.containsGenericUiBackendDirective(css)).toBe(false)
            }

            // Web CSS drops all non-web rules & keyframes and unwraps @web/@browser rules
            expect(webStyleCss.contains(".shared-box")).toBe(true)
            expect(webStyleCss.contains(".web-only")).toBe(true)
            expect(webStyleCss.contains(".browser-only")).toBe(true)
            expect(webStyleCss.contains("@keyframes webFade")).toBe(true)
            expect(webStyleCss.contains("padding: 16px;")).toBe(true)
            expect(webStyleCss.contains(".mac-only")).toBe(false)
            expect(webStyleCss.contains("macPulse")).toBe(false)
            expect(webStyleCss.contains(".system-only")).toBe(false)
            expect(webStyleCss.contains(".desktop-only")).toBe(false)
            expect(webStyleCss.contains(".mobile-only")).toBe(false)
            expect(webStyleCss.contains(".apple-only")).toBe(false)
            expect(webStyleCss.contains(".win-linux-only")).toBe(false)
            expect(webStyleCss.contains(".ios-family-only")).toBe(false)
            expect(webStyleCss.contains(".not-web-only")).toBe(false)
            expect(webStyleCss.contains(".wide-mac")).toBe(false)
            expect(webStyleCss.contains(".contradictory-never-emitted")).toBe(false)
            expect(webStyleCss.contains("padding: 12px;")).toBe(false)

            expect(webNestedAppCss.contains(".nested-web")).toBe(true)
            expect(webNestedAppCss.contains(".nested-mac")).toBe(false)
            expect(webRootAppCss.contains(".nested-web")).toBe(true)
            expect(webRootAppCss.contains(".nested-mac")).toBe(false)
            expect(webBundleCss.contains(".web-only")).toBe(true)
            expect(webBundleCss.contains(".nested-web")).toBe(true)
            expect(webBundleCss.contains(".mac-only")).toBe(false)
            expect(webBundleCss.contains(".nested-mac")).toBe(false)

            expect(webThemeCss.contains(".theme-shared")).toBe(true)
            expect(webThemeCss.contains(".theme-web")).toBe(true)
            expect(webThemeCss.contains("[data-bs-theme=\"dark\"] .theme-web")).toBe(true)
            expect(webThemeCss.contains(".theme-mac")).toBe(false)
            expect(webThemeCss.contains(".theme-desktop")).toBe(false)

            // Native Kotlin precompiled stylesheets drop @web-only rules and emit exact backendMask
            val ktDir = sassTask.kotlinOutputDirectory.get().asFile
            val styleKt = File(ktDir, "com/example/tags/styles/StylePrecompiledStyleSheet.kt").readText(Charsets.UTF_8)
            val appKt = File(ktDir, "com/example/tags/styles/AppPrecompiledStyleSheet.kt").readText(Charsets.UTF_8)
            val themeKt = File(ktDir, "com/example/tags/styles/GenericUiGeneratedThemeStyleSheet.kt").readText(Charsets.UTF_8)

            expect(styleKt.contains(".web-only")).toBe(false)
            expect(styleKt.contains(".browser-only")).toBe(false)
            expect(styleKt.contains("webFade")).toBe(false)
            expect(styleKt.contains(".contradictory-never-emitted")).toBe(false)
            expect(styleKt.contains("padding: 16px") || styleKt.contains("CssLength(16.0f, CssUnit.PX)")).toBe(false)

            expect(styleKt.contains("macPulse")).toBe(true)
            expect(styleKt.contains("selector = \".mac-only\"") && styleKt.contains("backendMask = BackendStyleMask.MACOS")).toBe(true)
            expect(styleKt.contains("selector = \".system-only\"") && styleKt.contains("backendMask = BackendStyleMask.SYSTEM")).toBe(true)
            expect(styleKt.contains("selector = \".desktop-only\"") && styleKt.contains("backendMask = BackendStyleMask.DESKTOP")).toBe(true)
            expect(styleKt.contains("selector = \".mobile-only\"") && styleKt.contains("backendMask = BackendStyleMask.MOBILE")).toBe(true)
            expect(styleKt.contains("selector = \".apple-only\"") && styleKt.contains("backendMask = BackendStyleMask.APPLE")).toBe(true)
            expect(styleKt.contains("selector = \".ios-family-only\"") && styleKt.contains("backendMask = BackendStyleMask.IOS_FAMILY")).toBe(true)
            expect(styleKt.contains("selector = \".win-linux-only\"") && styleKt.contains("backendMask = 0x00D")).toBe(true)
            expect(styleKt.contains("selector = \".not-web-only\"") && styleKt.contains("backendMask = BackendStyleMask.SYSTEM")).toBe(true)

            // Nested @media + @macos preserves both mediaMinWidthPx and backendMask
            val wideMacBlock = styleKt.substringAfter("selector = \".wide-mac\",").substringBefore("pseudoClass =")
            expect(wideMacBlock.contains("mediaMinWidthPx = 768") && wideMacBlock.contains("backendMask = BackendStyleMask.MACOS")).toBe(true)

            // Untagged .shared-box rule should not emit an explicit backendMask (uses default BackendStyleMask.ALL)
            val sharedBlock = styleKt.substringAfter("selector = \".shared-box\",").substringBefore("pseudoClass =")
            expect(sharedBlock.contains("backendMask =")).toBe(false)

            expect(appKt.contains("selector = \".nested-mac\"") && appKt.contains("backendMask = BackendStyleMask.MACOS")).toBe(true)
            expect(appKt.contains(".nested-web")).toBe(false)

            expect(themeKt.contains("selector = \".theme-shared\"")).toBe(true)
            expect(themeKt.contains("selector = \".theme-mac\"") && themeKt.contains("backendMask = BackendStyleMask.MACOS")).toBe(true)
            expect(themeKt.contains("selector = \".theme-desktop\"") && themeKt.contains("backendMask = BackendStyleMask.DESKTOP")).toBe(true)
            val darkThemeMacBlock = themeKt
                .substringAfter("selector = \"[data-bs-theme=\\\"dark\\\"] .theme-mac\",")
                .substringBefore("pseudoClass =")
            expect(themeKt.contains("selector = \"[data-bs-theme=\\\"dark\\\"] .theme-mac\"") &&
                    darkThemeMacBlock.contains("backendMask = BackendStyleMask.MACOS")).toBe(true)
            expect(themeKt.contains(".theme-web")).toBe(false)
        } finally {
            workRoot.deleteRecursively()
        }

    }


    it("packageGenericUiWebDistribution strips backend directives from theme and staged css assets", timeoutMs = 30_000L) {

        val workRoot = Files.createTempDirectory("genericui_web_dist_tags_test_").toFile()
        try {
            val project = ProjectBuilder.builder().withName("web-dist-tags").withProjectDir(workRoot).build()
            project.group = "com.example.webtags"
            project.pluginManager.apply("com.nexustools.genericui")

            val ext = project.extensions.getByType(GenericUiExtension::class.java)
            ext.app {
                id = "com.example.webtags"
                name = "WebTags"
                packageName = "com.example.webtags"
            }
            ext.backends {
                web()
            }
            ext.theme {
                primaryColor = "#1d4ed8"
                accentColor = "#ff5500"
                dark {
                    accentColor = "#38bdf8"
                }
            }

            val resDir = File(workRoot, "src/commonMain/resources").apply { mkdirs() }
            val stylesSubDir = File(resDir, "styles").apply { mkdirs() }
            File(stylesSubDir, "theme.scss").writeText(
                """
                @macos {
                  .mac-theme-rule {
                    color: ${'$'}accent;
                  }
                }
                @web {
                  .web-theme-rule {
                    color: ${'$'}accent;
                  }
                }
                """.trimIndent(),
                Charsets.UTF_8
            )
            File(stylesSubDir, "style.scss").writeText(
                """
                @system {
                  .native-only {
                    padding: 4px;
                  }
                }
                @web {
                  .browser-only {
                    padding: 8px;
                  }
                }
                """.trimIndent(),
                Charsets.UTF_8
            )
            // Also include a raw .css resource with directives to verify copyWebCssOrFile sanitization
            File(resDir, "extra.css").writeText(
                """
                @macos {
                  .extra-mac { color: #111111; }
                }
                @web {
                  .extra-web { color: #222222; }
                }
                """.trimIndent(),
                Charsets.UTF_8
            )

            val sassTask = project.tasks.getByName("compileGenericUiSass") as GenericUiSassCompileTask
            sassTask.compileStyles()

            val webTask = project.tasks.getByName("packageGenericUiWebDistribution") as GenericUiWebDistributionTask
            webTask.packageWebDistribution()

            val webOut = webTask.outputDirectory.get().asFile
            val distThemeCss = File(webOut, "gui/genericui-theme.css").readText(Charsets.UTF_8)
            expect(GenericUiBackendStyleMask.containsGenericUiBackendDirective(distThemeCss)).toBe(false)
            expect(distThemeCss.contains(".web-theme-rule")).toBe(true)
            expect(distThemeCss.contains("[data-bs-theme=\"dark\"] .web-theme-rule")).toBe(true)
            expect(distThemeCss.contains(".mac-theme-rule")).toBe(false)

            val distStyleCss = File(webOut, "app/styles/style.css").readText(Charsets.UTF_8)
            expect(GenericUiBackendStyleMask.containsGenericUiBackendDirective(distStyleCss)).toBe(false)
            expect(distStyleCss.contains(".browser-only")).toBe(true)
            expect(distStyleCss.contains(".native-only")).toBe(false)

            val distExtraCss = File(webOut, "app/extra.css").readText(Charsets.UTF_8)
            expect(GenericUiBackendStyleMask.containsGenericUiBackendDirective(distExtraCss)).toBe(false)
            expect(distExtraCss.contains(".extra-web")).toBe(true)
            expect(distExtraCss.contains(".extra-mac")).toBe(false)
        } finally {
            workRoot.deleteRecursively()
        }

    }
}
