package com.nexustools.genericui.plugin

import com.nexustools.knode.jest.dsl.JestSuite
import com.nexustools.knode.jest.dsl.JestSuiteNode
import com.nexustools.knode.jest.dsl.jestSuite
import org.gradle.testfixtures.ProjectBuilder
import java.io.File
import java.nio.file.Files

@JestSuite
val sassCompilerDepthSuite: JestSuiteNode = jestSuite("GenericUiSassCompileTask Deep Coverage") {

    it("compileStyles executes full SCSS pipeline with imports resources themes web bundle and precompiled Kotlin", timeoutMs = 30_000L) {
        val tempRoot = Files.createTempDirectory("genericui-sass-depth").toFile()
        try {
            val srcDir = File(tempRoot, "src/commonMain/resources/styles").apply { mkdirs() }
            val valuesDir = File(tempRoot, "src/commonMain/resources/values").apply { mkdirs() }
            val drawableDir = File(tempRoot, "src/commonMain/resources/drawable").apply { mkdirs() }
            val fontDir = File(tempRoot, "src/commonMain/resources/font").apply { mkdirs() }
            val outDir = File(tempRoot, "build/styles")
            val webCssDir = File(tempRoot, "build/web-css")
            val ktDir = File(tempRoot, "build/generated-kt")

            File(valuesDir, "colors.xml").writeText(
                """<resources><color name="brand-accent">#224488</color></resources>"""
            )
            File(valuesDir, "dimens.xml").writeText(
                """<resources><dimen name="card-pad">12dp</dimen><dimen name="font-sm">13sp</dimen></resources>"""
            )
            File(valuesDir, "strings.xml").writeText(
                """<resources><string name="app-title">DemoTitle</string></resources>"""
            )
            File(drawableDir, "hero-banner.svg").writeText("<svg xmlns=\"http://www.w3.org/2000/svg\"/>")
            File(fontDir, "inter-regular.ttf").writeBytes(byteArrayOf(0, 1, 0, 0))

            File(srcDir, "_tokens.scss").writeText(
                """
                ${'$'}card-bg: #1e293b;
                ${'$'}spacing: 8px + 4px;
                @mixin pill(${'$'}bg, ${'$'}radius: 999px) {
                    background-color: ${'$'}bg;
                    border-radius: ${'$'}radius;
                }
                """.trimIndent()
            )
            // Circular import target to exercise cycle guard cleanly
            File(srcDir, "_cycle_a.scss").writeText("""@import "cycle_b"; .cy-a { opacity: 0.9; }""")
            File(srcDir, "_cycle_b.scss").writeText("""@import "cycle_a"; .cy-b { opacity: 0.8; }""")
            File(srcDir, "theme.scss").writeText(
                """
                .theme-surface {
                    background-color: var(--gui-primary);
                    color: @color/brand-accent;
                }
                """.trimIndent()
            )
            File(srcDir, "main.scss").writeText(
                """
                @import "tokens";
                @import "cycle_a";
                @import "nonexistent_partial";
                @import "https://fonts.example.com/font.css";

                // Line comment stripped cleanly
                /* Block comment stripped cleanly */
                .card {
                    @include pill(lighten(${'$'}card-bg, 10%), 12px);
                    padding: @dimen/card-pad;
                    margin: ${'$'}spacing 16px;
                    color: rgba(#ff8800, 0.75);
                    border-color: darken(#336699, 15%);
                    background-image: url("@drawable/hero-banner");
                    font-family: "inter-regular", sans-serif;

                    &:hover {
                        background-color: mix(#ff0000, #0000ff, 25%);
                        opacity: 0.95;
                    }

                    & > .title {
                        font-size: @dimen/font-sm;
                        font-weight: 700;
                    }
                }

                @media (min-width: 600px) {
                    .card { max-width: calc(100% - 32px); }
                }

                @web {
                    .web-only { display: flex; }
                }

                @desktop {
                    .desktop-only { display: block; }
                }

                @keyframes fadeSlide {
                    from { opacity: 0; transform: translateY(8px); }
                    50% { opacity: 0.5; }
                    to { opacity: 1; transform: translateY(0px); }
                }
                """.trimIndent()
            )
            File(srcDir, "sub/nested.scss").apply {
                parentFile?.mkdirs()
                writeText(".nested-item { display: block; }")
            }

            val project = ProjectBuilder.builder().withProjectDir(tempRoot).build()
            val task = project.tasks.register("compileStylesDepth", GenericUiSassCompileTask::class.java).get().apply {
                sourceDirectory.set(srcDir)
                outputDirectory.set(outDir)
                webCssOutputDirectory.set(webCssDir)
                kotlinOutputDirectory.set(ktDir)
                compileSass.set(true)
                generateWebCss.set(true)
                webCssBundleFileName.set("all-styles.css")
                precompileToKotlin.set(true)
                kotlinPackageName.set("com.example.generated.styles")
                minify.set(false)
                includeBootstrapVariables.set(true)
                consumerApplicationMode.set(true)
                themeColor.set("#2563eb")
                themeMode.set("dark")
                lightThemeColors.set(mapOf("surface" to "#ffffff"))
                darkThemeColors.set(mapOf("surface" to "#0f172a"))
                spiThemeScssChunks.set(listOf(".spi-chunk { color: #123456; }"))
                themeCssFileName.set("custom-theme.css")
            }

            task.compileStyles()

            val mainCss = File(outDir, "main.css").readText()
            expect(mainCss.contains(".card")).toBe(true)
            expect(mainCss.contains(".card:hover")).toBe(true)
            expect(mainCss.contains(".card > .title")).toBe(true)
            expect(mainCss.contains("desktop-only")).toBe(true)
            expect(mainCss.contains("web-only")).toBe(false)
            expect(mainCss.contains("res://drawable/hero_banner")).toBe(true)
            expect(mainCss.contains("@keyframes fadeSlide")).toBe(true)

            val webMainCss = File(webCssDir, "main.css").readText()
            expect(webMainCss.contains("web-only")).toBe(true)
            expect(webCssDir.resolve("nested.css").isFile).toBe(true)
            expect(webCssDir.resolve("sub/nested.css").isFile).toBe(true)
            expect(webCssDir.resolve("all-styles.css").isFile).toBe(true)
            expect(outDir.resolve("custom-theme.css").isFile).toBe(true)
            expect(webCssDir.resolve("custom-theme.css").isFile).toBe(true)

            val ktPkg = File(ktDir, "com/example/generated/styles")
            val mainKt = File(ktPkg, "MainPrecompiledStyleSheet.kt").readText()
            expect(mainKt.contains("object MainPrecompiledStyleSheet : BlinkStyleSheet()")).toBe(true)
            expect(mainKt.contains("CompiledStyleRule(")).toBe(true)
            expect(mainKt.contains("fadeSlide")).toBe(true)

            val themeKt = File(ktPkg, "${GenericUiSassCompileTask.GENERATED_THEME_STYLESHEET_OBJECT_NAME}.kt")
            expect(themeKt.isFile).toBe(true)

            val manifestJson = File(outDir, "styles-manifest.json").readText()
            expect(manifestJson.contains("\"compileSass\": true")).toBe(true)
            expect(manifestJson.contains("\"all-styles.css\"")).toBe(true)

            // Re-run with compileSass = false & consumerApplicationMode = false -> deletes stale theme KT & writes bootstrap defaults
            task.compileSass.set(false)
            task.consumerApplicationMode.set(false)
            task.minify.set(true)
            task.compileStyles()
            expect(themeKt.exists()).toBe(false)
            expect(File(outDir, "genericui-bootstrap-defaults.css").isFile).toBe(true)
            expect(File(ktPkg, "GenericUiBootstrapDefaultsPrecompiledStyleSheet.kt").isFile).toBe(true)
        } finally {
            tempRoot.deleteRecursively()
        }
    }

    it("transformSassToCss evaluates Sass color math functions backend directives and minification", timeoutMs = 30_000L) {
        val tempDir = Files.createTempDirectory("genericui-sass-funcs").toFile()
        try {
            val project = ProjectBuilder.builder().withProjectDir(tempDir).build()
            val task = project.tasks.register("sassFuncTest", GenericUiSassCompileTask::class.java).get()

            val scss = """
                ${'$'}base: #4080c0;
                ${'$'}unit-a: 10px + 6px;
                ${'$'}unit-b: 24px - 4px;
                ${'$'}scaled: 4px * 3;
                ${'$'}halved: 20px / 2;
                .palette {
                    c-rgb: rgb(10, 20, 30);
                    c-rgb-space: rgb(10 20 30 / 0.5);
                    c-rgba2: rgba(${'$'}base, 0.4);
                    c-rgba4: rgba(100, 150, 200, 50%);
                    c-mix: mix(#ffffff, #000000, 30%);
                    c-light: lighten(${'$'}base, 10%);
                    c-dark: darken(${'$'}base, 10%);
                    c-opac: fade-in(rgba(10, 20, 30, 0.2), 0.3);
                    c-trans: fade-out(${'$'}base, 0.25);
                    w: ${'$'}unit-a;
                    h: ${'$'}unit-b;
                    pad: ${'$'}scaled ${'$'}halved;
                }
                @windows { .win-btn { color: #111; } }
                @backend(macos || linux) { .apple-linux { color: #222; } }
            """.trimIndent()

            val expanded = task.transformSassToCss(scss, minifyOutput = false, targetBackendMask = null)
            expect(expanded.contains("c-rgb: #0a141e;")).toBe(true)
            expect(expanded.contains("c-rgb-space: rgba(10, 20, 30,")).toBe(true)
            expect(expanded.contains("w: 16px;")).toBe(true)
            expect(expanded.contains("h: 20px;")).toBe(true)
            expect(expanded.contains("pad: 12px 10px;")).toBe(true)
            expect(expanded.contains("@windows")).toBe(true)
            expect(expanded.contains("@backend(macos, gtk, kde)")).toBe(true)

            val minified = task.transformSassToCss(scss, minifyOutput = true, targetBackendMask = GenericUiBackendStyleMask.WINDOWS)
            expect(minified.contains("\n")).toBe(false)
            expect(minified.contains(".win-btn")).toBe(true)
            expect(minified.contains(".apple-linux")).toBe(false)

            val flatSel = task.compileRulesToCss("div .btn, span .lnk")
            expect(flatSel.contains("div .btn")).toBe(true)
        } finally {
            tempDir.deleteRecursively()
        }
    }

    it("generatePrecompiledKotlinSource emits Blink rules selectors gradients transforms transitions and shadows", timeoutMs = 30_000L) {
        val tempDir = Files.createTempDirectory("genericui-sass-codegen").toFile()
        try {
            val project = ProjectBuilder.builder().withProjectDir(tempDir).build()
            val task = project.tasks.register("sassCodegenTest", GenericUiSassCompileTask::class.java).get()

            val richCss = """
                * { box-sizing: border-box; }
                div#app.shell[data-theme="dark"]:hover > main + section ~ footer:not(.hidden):nth-child(2) {
                    display: flex;
                    position: relative;
                    visibility: visible;
                    top: 1px; right: 2px; bottom: 3px; left: 4px;
                    width: 100%; height: 480px;
                    min-width: 120px; min-height: 60px; max-width: 960px; max-height: 800px;
                    margin: 4px 8px 12px 16px;
                    margin-top: 1px; margin-right: 2px; margin-bottom: 3px; margin-left: 4px;
                    padding: 10px 12px;
                    padding-top: 1px; padding-right: 2px; padding-bottom: 3px; padding-left: 4px;
                    float: left;
                    clear: both;
                    color: #f8fafc;
                    accent-color: #38bdf8;
                    background-color: rgba(15, 23, 42, 0.9);
                    background: linear-gradient(90deg, #1d4ed8 0%, #9333ea 100%);
                    background-clip: padding-box;
                    background-origin: border-box;
                    border: 1px solid #475569;
                    border-top: 2px dashed #64748b;
                    border-right: 1px dotted #94a3b8;
                    border-bottom: 2px solid #cbd5e1;
                    border-left: 1px solid #e2e8f0;
                    border-width: 1px 2px 3px 4px;
                    border-top-width: 1px; border-right-width: 2px; border-bottom-width: 3px; border-left-width: 4px;
                    border-style: solid;
                    border-top-style: solid; border-right-style: dashed; border-bottom-style: dotted; border-left-style: none;
                    border-top-color: #111; border-right-color: #222; border-bottom-color: #333; border-left-color: #444;
                    border-radius: 8px 10px 12px 14px;
                    outline: 2px solid #38bdf8;
                    outline-width: 2px; outline-style: solid; outline-color: #0ea5e9; outline-offset: 2px;
                    opacity: 0.92;
                    font-size: 14px;
                    font-weight: 600;
                    font-style: italic;
                    font-family: "Inter", sans-serif;
                    line-height: 1.5;
                    letter-spacing: 0.5px;
                    text-align: center;
                    text-transform: uppercase;
                    text-overflow: ellipsis;
                    text-decoration: underline;
                    white-space: nowrap;
                    word-break: break-word;
                    vertical-align: middle;
                    text-indent: 8px;
                    flex-direction: column;
                    flex-wrap: wrap;
                    justify-content: space-between;
                    align-items: center;
                    align-self: stretch;
                    align-content: space-around;
                    flex-grow: 1;
                    flex-shrink: 0;
                    flex-basis: auto;
                    order: 2;
                    gap: 8px 12px;
                    row-gap: 8px;
                    column-gap: 12px;
                    overflow: hidden;
                    overflow-x: auto;
                    overflow-y: scroll;
                    pointer-events: auto;
                    user-select: none;
                    object-fit: cover;
                    aspect-ratio: 16 / 9;
                    cursor: pointer;
                    z-index: 25;
                    transform: translate(4px, 8px) scale(1.05) rotate(15deg);
                    transform-origin: center center;
                    transition: opacity 200ms ease-in-out 10ms, transform 150ms linear;
                    transition-property: opacity, transform;
                    transition-duration: 200ms, 150ms;
                    transition-timing-function: ease-in, ease-out;
                    transition-delay: 0ms, 25ms;
                    animation: pulseGlow 1200ms ease-in-out 0ms infinite alternate both;
                    animation-name: pulseGlow;
                    animation-duration: 1200ms;
                    animation-timing-function: ease-in-out;
                    animation-delay: 50ms;
                    animation-iteration-count: infinite;
                    animation-direction: alternate;
                    box-shadow: 0px 4px 12px rgba(0, 0, 0, 0.35);
                }
                .grid-box {
                    display: grid;
                    grid-template-columns: 1fr 2fr 120px;
                    grid-template-rows: auto 100px;
                    grid-template-areas: "hdr hdr" "nav main";
                    grid-area: main;
                    grid-column: 1 / span 2;
                    grid-column-start: 1;
                    grid-column-end: 3;
                    grid-row: 2 / 3;
                    grid-row-start: 2;
                    grid-row-end: 3;
                    grid-auto-flow: row dense;
                    grid-auto-rows: 48px;
                    grid-auto-columns: 80px;
                    justify-items: center;
                    justify-self: end;
                    place-items: center stretch;
                    place-self: start center;
                    background-image: radial-gradient(circle, #ffffff, #000000);
                }
                @keyframes pulseGlow {
                    0% { opacity: 0.2; }
                    100% { opacity: 1.0; }
                }
            """.trimIndent()

            val kt = task.generatePrecompiledKotlinSource(
                cssText = richCss,
                packageName = "com.example.styles",
                objectName = "RichStyleSheet",
                stylesheetName = "rich",
                cssResourcePath = "styles/rich.css",
                isThemeStyleSheet = true
            )
            expect(kt.contains("package com.example.styles")).toBe(true)
            expect(kt.contains("object RichStyleSheet : BlinkStyleSheet()")).toBe(true)
            expect(kt.contains("ThemeStyleSheetRegistry")).toBe(true)
            expect(kt.contains("LinearGradient(")).toBe(true)
            expect(kt.contains("RadialGradient(")).toBe(true)
            expect(kt.contains("CssTransitionSpec(")).toBe(true)
            expect(kt.contains("SelectorSegment(")).toBe(true)
            expect(kt.contains("pulseGlow")).toBe(true)
        } finally {
            tempDir.deleteRecursively()
        }
    }

    it("generatePrecompiledKotlinSource expands CSS flex shorthand into flexGrow flexShrink and flexBasis", timeoutMs = 30_000L) {
        val tempDir = Files.createTempDirectory("genericui-sass-flex-shorthand").toFile()
        try {
            val project = ProjectBuilder.builder().withProjectDir(tempDir).build()
            val task = project.tasks.register("sassFlexShorthandTest", GenericUiSassCompileTask::class.java).get()

            val css = """
                .flex-grow-zero-basis { flex: 1 1 0% !important; }
                .flex-fixed { flex: 0 0 auto; }
                .flex-none { flex: none; }
                .flex-auto { flex: auto; }
                .flex-initial { flex: initial; }
                .flex-single-num { flex: 2; }
                .flex-single-len { flex: 240px; }
                .flex-two-nums { flex: 1.5 0.5; }
                .flex-num-len { flex: 1 120px; }
            """.trimIndent()

            val kt = task.generatePrecompiledKotlinSource(
                cssText = css,
                packageName = "com.example.styles",
                objectName = "FlexStyleSheet",
                stylesheetName = "flex",
                cssResourcePath = "styles/flex.css",
                isThemeStyleSheet = false
            )
            expect(kt.contains("flexGrow = 1.0f")).toBe(true)
            expect(kt.contains("flexShrink = 1.0f")).toBe(true)
            expect(kt.contains("flexBasis = CssLength(0.0f, CssUnit.PERCENT)")).toBe(true)
            expect(kt.contains("markImportant(CssProperty.FLEX_GROW, true)")).toBe(true)
            expect(kt.contains("markImportant(CssProperty.FLEX_SHRINK, true)")).toBe(true)
            expect(kt.contains("markImportant(CssProperty.FLEX_BASIS, true)")).toBe(true)
            expect(kt.contains("flexGrow = 0.0f")).toBe(true)
            expect(kt.contains("flexShrink = 0.0f")).toBe(true)
            expect(kt.contains("flexBasis = CssLength.AUTO")).toBe(true)
            expect(kt.contains("flexGrow = 2.0f")).toBe(true)
            expect(kt.contains("flexBasis = CssLength(240.0f, CssUnit.PX)")).toBe(true)
            expect(kt.contains("flexGrow = 1.5f")).toBe(true)
            expect(kt.contains("flexShrink = 0.5f")).toBe(true)
            expect(kt.contains("flexBasis = CssLength(120.0f, CssUnit.PX)")).toBe(true)
        } finally {
            tempDir.deleteRecursively()
        }
    }
}
