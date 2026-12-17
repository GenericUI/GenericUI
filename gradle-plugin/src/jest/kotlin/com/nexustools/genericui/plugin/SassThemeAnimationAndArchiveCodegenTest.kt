package com.nexustools.genericui.plugin

import org.gradle.testfixtures.ProjectBuilder
import java.io.File
import java.util.Base64
import java.util.zip.ZipEntry
import java.util.zip.ZipFile
import java.util.zip.ZipOutputStream
import com.nexustools.knode.jest.dsl.JestSuite
import com.nexustools.knode.jest.dsl.JestSuiteNode
import com.nexustools.knode.jest.dsl.jestSuite

@JestSuite
val sassThemeAnimationAndArchiveCodegenSuite: JestSuiteNode = jestSuite("SassThemeAnimationAndArchiveCodegenTest") {

    it("sass compiler evaluates color functions math interpolation keyframes selectors transform cursor none and animations into CSS and Kotlin", timeoutMs = 30_000L) {

        val project = ProjectBuilder.builder().withName("sass-feature-app").build()
        val tempDir = project.projectDir
        val stylesDir = File(tempDir, "src/commonMain/resources/styles").apply { mkdirs() }
        val outDir = File(tempDir, "build/compiled-css")
        val webCssDir = File(tempDir, "build/web-css")
        val ktDir = File(tempDir, "build/generated-kt")

        File(stylesDir, "style.scss").writeText(
            """
            ${'$'}base-pad: 8px;
            ${'$'}col-width: 120px;
            ${'$'}gap: (${'$'}base-pad + 4px);
            ${'$'}accent-soft: rgba(${'$'}accent, 0.45);
            ${'$'}accent-light: lighten(${'$'}accent, 15%);
            ${'$'}accent-dark: darken(${'$'}accent, 15%);
            ${'$'}accent-mix: mix(${'$'}primary, #ffffff, 50%);
            ${'$'}solid-rgb: rgb(16, 32, 48);

            @mixin rounded-pill(${'$'}radius: 999px) {
              border-radius: ${'$'}radius;
            }

            @keyframes fadeOverlayOut {
              0% {
                opacity: 1;
                transform: translate(0, 0);
              }
              100% {
                opacity: 0;
                transform: translate(0, -50%);
              }
            }

            @keyframes pulseAccent {
              from, 50% {
                background-color: ${'$'}accent-soft;
              }
              to {
                background-color: ${'$'}accent-dark;
              }
            }

            .overlay-root {
              @include rounded-pill(12px);
              z-index: 20;
              padding: ${'$'}base-pad * 2;
              margin-left: ${'$'}gap;
              min-width: ${'$'}col-width / 2;
              max-width: ${'$'}col-width - 20px;
              border-color: ${'$'}solid-rgb;
              aspect-ratio: 16 / 9;
              line-height: 1.38;

              &:not(.hidden) {
                opacity: 1;
                background-color: ${'$'}accent-mix;
                color: ${'$'}accent-light;
              }

              &.hidden {
                opacity: 0;
                pointer-events: none;
                cursor: none;
                animation-name: fadeOverlayOut;
                animation-duration: 220ms;
                animation-timing-function: ease-out;
                animation-fill-mode: forwards;
              }
            }

            composite > .seek-bar-track:disabled,
            genericui\:styled-slider .seek-bar-knob {
              position: absolute;
              top: 50%;
              left: -50%;
              transform: translate(-50%, -50%);
              width: calc(100% - 24px);
              line-height: 1;
              animation: pulseAccent 1s linear infinite;
            }

            .badge-px-line-height {
              line-height: 24px;
            }
            """.trimIndent(),
            Charsets.UTF_8
        )

        val sassTask = project.tasks.register("compileTestSass", GenericUiSassCompileTask::class.java) {
            sourceDirectory.set(stylesDir)
            compileSass.set(true)
            generateWebCss.set(true)
            precompileToKotlin.set(true)
            kotlinPackageName.set("com.example.media.styles")
            minify.set(false)
            includeBootstrapVariables.set(false)
            themeColor.set("#2563eb")
            lightThemeColors.set(
                mapOf(
                    GenericUiThemeConfig.KEY_PRIMARY to "#2563eb",
                    GenericUiThemeConfig.KEY_ACCENT to "#ff5500"
                )
            )
            darkThemeColors.set(
                mapOf(
                    GenericUiThemeConfig.KEY_PRIMARY to "#2563eb",
                    GenericUiThemeConfig.KEY_ACCENT to "#ff5500"
                )
            )
            outputDirectory.set(outDir)
            webCssOutputDirectory.set(webCssDir)
            kotlinOutputDirectory.set(ktDir)
        }.get()

        sassTask.compileStyles()

        val cssFile = File(outDir, "style.css")
        expect(cssFile.isFile).toBe(true)
        val cssText = cssFile.readText(Charsets.UTF_8)

        expect(cssText.contains("padding: 16px;")).toBe(true)
        expect(cssText.contains("margin-left: 12px;")).toBe(true)
        expect(cssText.contains("min-width: 60px;")).toBe(true)
        expect(cssText.contains("max-width: 100px;")).toBe(true)
        expect(cssText.contains("border-radius: 12px;")).toBe(true)
        expect(cssText.contains("border-color: #102030;")).toBe(true)
        expect(cssText.contains("aspect-ratio: 16 / 9;")).toBe(true)
        expect(cssText.contains("width: calc(100% - 24px);")).toBe(true)
        expect(cssText.contains(".overlay-root:not(.hidden)")).toBe(true)
        expect(cssText.contains("genericui\\:composite > .seek-bar-track:disabled")).toBe(true)
        expect(cssText.contains("genericui\\:styled-slider .seek-bar-knob")).toBe(true)
        expect(cssText.contains("cursor: none;")).toBe(true)
        expect(cssText.contains("pointer-events: none;")).toBe(true)
        expect(cssText.contains("transform: translate(-50%, -50%);")).toBe(true)
        expect(cssText.contains("@keyframes fadeOverlayOut")).toBe(true)
        expect(cssText.contains("@keyframes pulseAccent")).toBe(true)
        expect(cssText.contains("background-color: rgba(255, 85, 0, 0.45);")).toBe(true)
        expect(cssText.contains("background-color: #b33b00;")).toBe(true)
        expect(cssText.contains("color: #ff884d;")).toBe(true)
        expect(cssText.contains("background-color: #92b1f5;")).toBe(true)

        val ktFile = File(ktDir, "com/example/media/styles/StylePrecompiledStyleSheet.kt")
        expect(ktFile.isFile).toBe(true)
        val ktText = ktFile.readText(Charsets.UTF_8)

        // Selectors & pseudo-states
        expect(ktText.contains("selector = \".overlay-root:not(.hidden)\"")).toBe(true)
        expect(ktText.contains("classes = setOf(\"overlay-root\"), pseudoClasses = emptySet()") &&
                ktText.contains("excludedClasses = setOf(\"hidden\")") &&
                !ktText.contains("pseudoClasses = setOf(\"not(.hidden)\")")).toBe(true)
        expect(ktText.contains("specificity = 200")).toBe(true)
        expect(ktText.contains("tagName = \"genericui:composite\"")).toBe(true)
        expect(ktText.contains("tagName = \"genericui:styled-slider\"")).toBe(true)
        expect(ktText.contains("pseudoClasses = setOf(\"disabled\")")).toBe(true)
        expect(ktText.contains("pseudoClass = \"disabled\"")).toBe(true)

        // Declarations & typed statements (zero runtime .parse calls)
        expect(ktText.contains(".parse(")).toBe(false)
        expect(ktText.contains("CssTransform2D")).toBe(false)
        expect(ktText.contains("cursor = CssCursor.NONE")).toBe(true)
        expect(ktText.contains("pointerEvents = CssPointerEvents.NONE")).toBe(true)
        expect(ktText.contains("zIndex = 20")).toBe(true)
        expect(ktText.contains("top = CssLength.PERCENT_50")).toBe(true)
        expect(ktText.contains("left = CssLength(-50.0f, CssUnit.PERCENT)")).toBe(true)
        expect(ktText.contains("lineHeight = CssLength(1.38f, CssUnit.NUMBER)")).toBe(true)
        expect(ktText.contains("lineHeight = CssLength(1.0f, CssUnit.NUMBER)")).toBe(true)
        expect(ktText.contains("lineHeight = CssLength(24.0f, CssUnit.PX)")).toBe(true)
        expect(ktText.contains("transform = CssTransform(listOf(CssTransformOp.Translate(CssLength(-50.0f, CssUnit.PERCENT), CssLength(-50.0f, CssUnit.PERCENT))))")).toBe(true)
        expect(ktText.contains("width = CssLength(0f, CssUnit.PX, CalcExpression.BinaryOp(CalcOperator.SUBTRACT, CalcExpression.Literal(CssLength(100.0f, CssUnit.PERCENT)), CalcExpression.Literal(CssLength(24.0f, CssUnit.PX))))")).toBe(true)
        expect(ktText.contains("animationNames = listOf(\"fadeOverlayOut\")")).toBe(true)
        expect(ktText.contains("animationDurations = listOf(CssLength(220.0f, CssUnit.MS))")).toBe(true)
        expect(ktText.contains("animationTimingFunctions = listOf(CssTimingFunction.EASE_OUT)")).toBe(true)
        expect(ktText.contains("animationFillModes = listOf(CssAnimationFillMode.FORWARDS)")).toBe(true)
        expect(ktText.contains("animations = listOf(CssAnimationSpec(name = \"pulseAccent\", duration = CssLength(1.0f, CssUnit.S), timingFunction = CssTimingFunction.LINEAR, delay = CssLength(0.0f, CssUnit.MS), iterationCount = CssIterationCount.Infinite")).toBe(true)
        expect(ktText.contains("declarations = emptyMap()")).toBe(true)
        expect(ktText.contains("\"animation-name\" to \"fadeOverlayOut\"")).toBe(false)
        expect(ktText.contains("override val keyframes: Map<String, Map<String, Map<String, String>>> = buildKeyframes()")).toBe(true)
        expect(ktText.contains("private fun buildKeyframesChunk0(): Map<String, Map<String, Map<String, String>>> = mapOf(")).toBe(true)
        expect(ktText.contains("\"fadeOverlayOut\" to mapOf(")).toBe(true)
        expect(ktText.contains("\"pulseAccent\" to mapOf(")).toBe(true)
        expect(ktText.contains("\"transform\" to \"translate(0, -50%)\"")).toBe(true)
        expect(ktText.contains("isPrecompiled = true")).toBe(true)

    }


    it("raw theme scss templates from prebuilt jar and klib archives compile exclusively in consumer app and register across system and web", timeoutMs = 30_000L) {

        val workRoot = File(System.getProperty("java.io.tmpdir"), "genericui-theme-klib-test-${System.nanoTime()}").apply {
            mkdirs()
        }
        try {
            // 1. Create a prebuilt extension .jar carrying raw META-INF/genericui/themes/ + module manifest (NO compiled ThemeStyleSheet!)
            val overlayJar = File(workRoot, "overlay-extension.jar")
            val overlayThemeScss = """
                ${'$'}btn-tint: rgba(${'$'}accent, 0.25);
                .player-btn:not(:disabled):hover {
                  background-color: ${'$'}btn-tint;
                  border-color: ${'$'}accent;
                }
            """.trimIndent()
            val overlayB64 = Base64.getEncoder().encodeToString(overlayThemeScss.toByteArray(Charsets.UTF_8))
            val overlayManifestJson = """
                {
                  "schemaVersion": 2,
                  "scopeId": "genericui-ext-ui-overlay",
                  "moduleByte": 100,
                  "moduleGroupId": "genericui-ext-overlay",
                  "scopePrefix": "gui/ext/ui/overlay",
                  "package": "com.nexustools.genericui.ext.overlay.res",
                  "themeScssBase64": "$overlayB64",
                  "entries": []
                }
            """.trimIndent()
            ZipOutputStream(overlayJar.outputStream().buffered()).use { zip ->
                zip.putNextEntry(ZipEntry("META-INF/genericui/themes/genericui-ext-ui-overlay.scss"))
                zip.write(overlayThemeScss.toByteArray(Charsets.UTF_8))
                zip.closeEntry()
                zip.putNextEntry(ZipEntry("META-INF/genericui/module-resources/genericui-ext-ui-overlay.json"))
                zip.write(overlayManifestJson.toByteArray(Charsets.UTF_8))
                zip.closeEntry()
            }

            // 2. Create BOTH a packed .klib archive AND an unpacked .klib directory carrying raw default/resources/META-INF/genericui/themes/
            val mediaKlibZip = File(workRoot, "media-extension.klib")
            val mediaThemeScss = """
                .seek-bar-progress {
                  background-color: ${'$'}accent;
                }
                .seek-bar-knob {
                  border-color: ${'$'}primary;
                  background-color: ${'$'}surface;
                }
            """.trimIndent()
            val mediaB64 = Base64.getEncoder().encodeToString(mediaThemeScss.toByteArray(Charsets.UTF_8))
            val mediaManifestJson = """
                {
                  "schemaVersion": 2,
                  "scopeId": "genericui-ext-media-media",
                  "moduleByte": 101,
                  "moduleGroupId": "genericui-ext-media",
                  "scopePrefix": "gui/ext/media/media",
                  "package": "com.nexustools.genericui.component.media.res",
                  "themeScssBase64": "$mediaB64",
                  "entries": []
                }
            """.trimIndent()
            ZipOutputStream(mediaKlibZip.outputStream().buffered()).use { zip ->
                zip.putNextEntry(ZipEntry("default/manifest"))
                zip.write("unique_name=com.nexustools.genericui.ext\\:media\n".toByteArray(Charsets.UTF_8))
                zip.closeEntry()
                zip.putNextEntry(ZipEntry("default/resources/META-INF/genericui/themes/genericui-ext-media-media.scss"))
                zip.write(mediaThemeScss.toByteArray(Charsets.UTF_8))
                zip.closeEntry()
                zip.putNextEntry(ZipEntry("default/resources/META-INF/genericui/module-resources/genericui-ext-media-media.json"))
                zip.write(mediaManifestJson.toByteArray(Charsets.UTF_8))
                zip.closeEntry()
            }

            val unpackedKlibDir = File(workRoot, "common-unpacked.klib").apply { mkdirs() }
            val commonThemeScss = """
                .gui-focus-ring:focus-visible {
                  border-color: ${'$'}accent;
                }
            """.trimIndent()
            File(unpackedKlibDir, "default/resources/META-INF/genericui/themes/genericui-common.scss").apply {
                parentFile.mkdirs()
                writeText(commonThemeScss, Charsets.UTF_8)
            }

            // 3. Verify parser extracts raw theme templates in :common -> extensions order from jar + klib + dir
            val extracted = GenericUiModuleResourceManifestParser.readThemeTemplatesFromSources(
                listOf(mediaKlibZip, overlayJar, unpackedKlibDir)
            )
            expect(extracted.map { it.scopeId }).toEqual(listOf("genericui-common", "genericui-ext-media-media", "genericui-ext-ui-overlay"))

            // 4. Verify library mode produces ZERO compiled ThemeStyleSheet / genericui-theme.css even when theme.scss exists
            val libProj = ProjectBuilder.builder().withProjectDir(File(workRoot, "lib-mod").apply { mkdirs() }).build()
            val libStylesDir = File(libProj.projectDir, "src/commonMain/resources/styles").apply { mkdirs() }
            File(libStylesDir, "theme.scss").writeText(".lib-only { color: ${'$'}accent; }")
            File(libStylesDir, "style.scss").writeText(".lib-base { display: flex; }")
            val libOutCss = File(libProj.projectDir, "build/css")
            val libWebCss = File(libProj.projectDir, "build/web-css")
            val libKt = File(libProj.projectDir, "build/kt")
            val libTask = libProj.tasks.register("compileLibSass", GenericUiSassCompileTask::class.java) {
                sourceDirectory.set(libStylesDir)
                compileSass.set(true)
                generateWebCss.set(true)
                precompileToKotlin.set(true)
                kotlinPackageName.set("com.example.lib.styles")
                minify.set(false)
                includeBootstrapVariables.set(false)
                consumerApplicationMode.set(false)
                outputDirectory.set(libOutCss)
                webCssOutputDirectory.set(libWebCss)
                kotlinOutputDirectory.set(libKt)
            }.get()
            libTask.compileStyles()
            expect(File(libKt, "com/example/lib/styles/GenericUiGeneratedThemeStyleSheet.kt").exists()).toBe(false)
            expect(File(libKt, "com/example/lib/styles/ThemePrecompiledStyleSheet.kt").exists()).toBe(false)
            expect(File(libOutCss, "genericui-theme.css").exists()).toBe(false)
            expect(File(libKt, "com/example/lib/styles/StylePrecompiledStyleSheet.kt").isFile).toBe(true)

            // 5. Verify consumer app extracts from prebuilt .jar + .klib + consumer theme.scss,
            // compiles GenericUiGeneratedThemeStyleSheet (:system) & gui/genericui-theme.css (:web),
            // and registers it in Launchers (incl. MainViewController/iOS), Android, and Web!
            val appDir = File(workRoot, "consumer-app").apply { mkdirs() }
            val appProject = ProjectBuilder.builder().withName("consumer-app").withProjectDir(appDir).build()
            appProject.group = "com.example.player"
            appProject.pluginManager.apply("com.nexustools.genericui")

            val commonSrc = File(appDir, "src/commonMain/kotlin/com/example/player").apply { mkdirs() }
            File(commonSrc, "PlayerFragment.kt").writeText(
                """
                package com.example.player

                import com.nexustools.genericui.component.fragment.Fragment
                import com.nexustools.genericui.component.fragment.MainAppFragment

                @MainAppFragment
                class PlayerFragment : Fragment()
                """.trimIndent()
            )
            val consumerStylesDir = File(appDir, "src/commonMain/resources/styles").apply { mkdirs() }
            File(consumerStylesDir, "theme.scss").writeText(
                """
                .consumer-badge {
                  background-color: mix(${'$'}accent, #000000, 80%);
                }
                """.trimIndent()
            )
            File(consumerStylesDir, "style.scss").writeText(
                """
                .player-shell {
                  cursor: none;
                }
                """.trimIndent()
            )

            val ext = appProject.extensions.getByType(GenericUiExtension::class.java)
            ext.app {
                id = "com.example.player"
                name = "Player"
                packageName = "com.example.player"
            }
            ext.backends {
                all()
            }
            ext.theme {
                primaryColor = "#1d4ed8"
                accentColor = "#ff5500"
                light {
                    surfaceColor = "#ffffff"
                }
                dark {
                    accentColor = "#38bdf8"
                    surfaceColor = "#111827"
                }
            }

            val appSassTask = appProject.tasks.getByName("compileGenericUiSass") as GenericUiSassCompileTask
            appSassTask.upstreamResourceClasspath.from(overlayJar, mediaKlibZip, unpackedKlibDir)
            appSassTask.compileStyles()

            val themeKtFile = File(
                appSassTask.kotlinOutputDirectory.get().asFile,
                "com/example/player/styles/GenericUiGeneratedThemeStyleSheet.kt"
            )
            expect(themeKtFile.isFile).toBe(true)
            expect(File(appSassTask.kotlinOutputDirectory.get().asFile, "com/example/player/styles/ThemePrecompiledStyleSheet.kt").exists()).toBe(false)
            val themeKt = themeKtFile.readText(Charsets.UTF_8)
            expect(themeKt.contains("object GenericUiGeneratedThemeStyleSheet : BlinkStyleSheet()")).toBe(true)
            expect(themeKt.contains("ThemeStyleSheetRegistry.registerCompiledThemeStyleSheet(name, styleSheet, layerOrder = 600)")).toBe(true)
            expect(themeKt.contains("CssStyleSheet(")).toBe(true)
            expect(themeKt.contains("isPrecompiled = true")).toBe(true)
            expect(themeKt.contains("\".seek-bar-progress\"")).toBe(true)
            expect(themeKt.contains("\".player-btn:not(:disabled):hover\"")).toBe(true)
            expect(themeKt.contains("\".gui-focus-ring:focus-visible\"")).toBe(true)
            expect(themeKt.contains("\".consumer-badge\"")).toBe(true)
            expect(themeKt.contains("RgbaColor(255, 85, 0, 255)")).toBe(true)
            expect(themeKt.contains("RgbaColor(255, 85, 0, 64)") || themeKt.contains("RgbaColor(255, 85, 0, 63)")).toBe(true)
            expect(themeKt.contains(".bs-theme-dark") || themeKt.contains("[data-bs-theme=\\\"dark\\\"]")).toBe(true)

            // Verify Web distribution compiles gui/genericui-theme.css & updated NAMESPACE_XML_SOURCE / GENERICUI_CSS_SOURCE
            val webTask = appProject.tasks.getByName("packageGenericUiWebDistribution") as GenericUiWebDistributionTask
            webTask.upstreamResourceClasspath.from(overlayJar, mediaKlibZip, unpackedKlibDir)
            webTask.packageWebDistribution()
            val webOut = webTask.outputDirectory.get().asFile
            val webThemeCss = File(webOut, "gui/genericui-theme.css").readText(Charsets.UTF_8)
            expect(webThemeCss.contains("--genericui-accent: #ff5500;")).toBe(true)
            expect(webThemeCss.contains("--genericui-accent: #38bdf8;")).toBe(true)
            expect(webThemeCss.contains("background-color: #ff5500;")).toBe(true)
            expect(webThemeCss.contains("background-color: rgba(255, 85, 0, 0.25);")).toBe(true)
            expect(webThemeCss.contains("[data-bs-theme=\"dark\"] .seek-bar-progress")).toBe(true)
            expect(webThemeCss.contains("background-color: #38bdf8;")).toBe(true)
            expect(webThemeCss.contains(".consumer-badge")).toBe(true)

            val namespaceXml = File(webOut, "genericui-namespace.xml").readText(Charsets.UTF_8)
            for (tag in listOf("genericui:composite", "genericui:spacer", "genericui:styled-container", "genericui:layered-container", "genericui:styled-component", "genericui:styled-slider")) {
                expect(namespaceXml.contains("tag=\"$tag\"")).toBe(true)
            }
            val coreWebCss = File(webOut, "gui/genericui.css").readText(Charsets.UTF_8)
            expect(coreWebCss.contains("genericui\\:composite")).toBe(true)
            expect(coreWebCss.contains("genericui\\:styled-component")).toBe(true)
            expect(coreWebCss.contains("genericui\\:styled-slider")).toBe(true)
            expect(coreWebCss.contains(".disabled")).toBe(true)
            expect(coreWebCss.contains(".hidden")).toBe(true)

            // Verify Launchers (Desktop + iOS) & Android automatically detect and register GenericUiGeneratedThemeStyleSheet cleanly
            val launchersTask = appProject.tasks.getByName("generateGenericUiLaunchers") as GenericUiGenerateLaunchersTask
            launchersTask.generateLaunchers()
            val launchersOut = launchersTask.outputDirectory.get().asFile
            val macDesc = File(launchersOut, "macos/kotlin/com/example/player/generated/GeneratedMacosAppDescriptor.kt").readText()
            val macMain = File(launchersOut, "macos/kotlin/com/example/player/generated/GeneratedMacosLauncherMain.kt").readText()
            val iosDesc = File(launchersOut, "ios/kotlin/com/example/player/generated/GeneratedIosAppDescriptor.kt").readText()
            val iosMain = File(launchersOut, "ios/kotlin/com/example/player/generated/GeneratedIosLauncherMain.kt").readText()
            expect(macDesc.contains("com.example.player.styles.GenericUiGeneratedThemeStyleSheet.install(app)")).toBe(true)
            expect(macDesc.contains("ThemeStyleSheetRegistry.registerCompiledThemeStyleSheet")).toBe(true)
            expect(macDesc.contains("ThemePrecompiledStyleSheet")).toBe(false)
            expect(macMain.contains("com.example.player.styles.GenericUiGeneratedThemeStyleSheet.install(app)")).toBe(true)
            expect(iosDesc.contains("com.example.player.styles.GenericUiGeneratedThemeStyleSheet.install(app)")).toBe(true)
            expect(iosMain.contains("fun MainViewController()")).toBe(true)
            expect(iosMain.contains("ThemeStyleSheetRegistry.registerCompiledThemeStyleSheet")).toBe(true)

            val androidTask = appProject.tasks.getByName("generateGenericUiAndroidActivities") as GenericUiGenerateAndroidActivitiesTask
            androidTask.generate()
            val androidAppKt = File(androidTask.outputDirectory.get().asFile, "com/example/player/GeneratedAndroidApplication.kt").readText()
            expect(androidAppKt.contains("com.example.player.styles.GenericUiGeneratedThemeStyleSheet.install(app)")).toBe(true)
            expect(androidAppKt.contains("ThemeStyleSheetRegistry.registerCompiledThemeStyleSheet")).toBe(true)
        } finally {
            workRoot.deleteRecursively()
        }

    }


    it("largeCompiledStylesheetChunksRulesIntoHelperMethodsToAvoidJvmClinitOverflow", timeoutMs = 30_000L) {

        val workRoot = java.nio.file.Files.createTempDirectory("genericui_sass_chunk_test_").toFile()
        try {
            val resDir = File(workRoot, "src/commonMain/resources/styles").apply { mkdirs() }
            val commonSrc = File(workRoot, "src/commonMain/kotlin/com/example/chunktest").apply { mkdirs() }
            File(commonSrc, "ChunkAppFragment.kt").writeText(
                """
                package com.example.chunktest

                import com.nexustools.genericui.component.fragment.Fragment
                import com.nexustools.genericui.component.fragment.MainAppFragment

                @MainAppFragment
                class ChunkAppFragment : Fragment()
                """.trimIndent(),
                Charsets.UTF_8
            )
            val scss = buildString {
                for (i in 0 until 520) {
                    appendLine(".large-rule-$i {")
                    appendLine("    background-color: \$primary;")
                    appendLine("    color: \$on-primary;")
                    appendLine("    border-color: \$accent;")
                    appendLine("    opacity: 0.95;")
                    appendLine("}")
                }
            }
            File(resDir, "theme.scss").writeText(scss, Charsets.UTF_8)

            val project = ProjectBuilder.builder().withName("chunk-app").withProjectDir(workRoot).build()
            project.group = "com.example.chunktest"
            project.pluginManager.apply("com.nexustools.genericui")
            val ext = project.extensions.getByType(GenericUiExtension::class.java)
            ext.app {
                id = "com.example.chunktest"
                name = "ChunkTest"
                packageName = "com.example.chunktest"
            }
            ext.backends {
                all()
            }
            ext.theme {
                primaryColor = "#FF5C7C"
                accentColor = "#FF7E96"
            }
            val compileTask = project.tasks.getByName("compileGenericUiSass") as GenericUiSassCompileTask
            compileTask.compileStyles()

            val generatedKt = File(
                compileTask.kotlinOutputDirectory.get().asFile,
                "com/example/chunktest/styles/GenericUiGeneratedThemeStyleSheet.kt"
            ).readText(Charsets.UTF_8)
            expect(generatedKt.contains("override val compiledRules: List<CompiledStyleRule> = buildCompiledRules()")).toBe(true)
            expect(generatedKt.contains("private fun buildCompiledRules(): List<CompiledStyleRule>")).toBe(true)
            expect(generatedKt.contains("private fun buildCompiledRulesChunk0(): List<CompiledStyleRule>")).toBe(true)
            expect(generatedKt.contains("private fun buildCompiledRulesChunk25(): List<CompiledStyleRule>")).toBe(true)
            expect(generatedKt.contains("sourceOrder = 519")).toBe(true)
            expect(generatedKt.contains("override val compiledRules: List<CompiledStyleRule> = listOf(")).toBe(false)
            expect(generatedKt.contains(".parse(")).toBe(false)
        } finally {
            workRoot.deleteRecursively()
        }

    }


    it("emits typed grid important clip calc transitions fontFamily customCursor and lossless web dp sp clip css with zero parse calls", timeoutMs = 30_000L) {

        val project = ProjectBuilder.builder().withName("sass-typed-golden-app").build()
        val tempDir = project.projectDir
        val stylesDir = File(tempDir, "src/commonMain/resources/styles").apply { mkdirs() }
        val outDir = File(tempDir, "build/compiled-css")
        val webCssDir = File(tempDir, "build/web-css")
        val ktDir = File(tempDir, "build/generated-kt")

        File(stylesDir, "golden.scss").writeText(
            """
            .golden-card {
              padding: 12dp;
              font-size: 20sp;
              overflow-x: clip;
              width: clamp(200px, 50vw, 800dp);
              grid-template-columns: repeat(2, 1fr);
              font-family: "Inter", sans-serif;
              cursor: url("res://drawable/wand") 4 6, pointer;
              transform-origin: center top;
              transition: opacity 250ms ease-in 10ms;
              background-color: #112233 !important;
            }
            """.trimIndent(),
            Charsets.UTF_8
        )

        val sassTask = project.tasks.register("compileGoldenSass", GenericUiSassCompileTask::class.java) {
            sourceDirectory.set(stylesDir)
            compileSass.set(true)
            generateWebCss.set(true)
            precompileToKotlin.set(true)
            kotlinPackageName.set("com.example.golden.styles")
            minify.set(false)
            includeBootstrapVariables.set(false)
            outputDirectory.set(outDir)
            webCssOutputDirectory.set(webCssDir)
            kotlinOutputDirectory.set(ktDir)
        }.get()

        sassTask.compileStyles()

        val ktText = File(ktDir, "com/example/golden/styles/GoldenPrecompiledStyleSheet.kt").readText(Charsets.UTF_8)
        expect(ktText.contains(".parse(")).toBe(false)
        expect(ktText.contains("CssTransform2D")).toBe(false)
        expect(ktText.contains("padding = CssEdgeLengths.all(CssLength(12.0f, CssUnit.DP))")).toBe(true)
        expect(ktText.contains("fontSize = CssLength(20.0f, CssUnit.SP)")).toBe(true)
        expect(ktText.contains("overflowX = OverflowBehavior.CLIP")).toBe(true)
        expect(ktText.contains("CalcExpression.Func(CalcFunctionKind.CLAMP")).toBe(true)
        expect(ktText.contains("gridTemplateColumns = CssGridTrackList(listOf(CssGridTrackSize.Repeat(CssGridRepeatCount.Fixed(2), listOf(CssGridTrackSize.Fixed(CssLength(1.0f, CssUnit.FR))))), false)")).toBe(true)
        expect(ktText.contains("fontFamily = CssFontFamily(resourceId = null, genericFamily = null, familyName = \"Inter\", fallbacks = listOf(CssGenericFontFamily.SANS_SERIF))")).toBe(true)
        expect(ktText.contains("cursor = CssCustomCursor(resourceId = null, imageBuffer = null, svgMarkup = null, urlOrPath = \"res://drawable/wand\", widthPx = 32, heightPx = 32, hotspotX = 4, hotspotY = 6, fallback = CssCursor.POINTER)")).toBe(true)
        expect(ktText.contains("transformOrigin = CssBackgroundPosition(CssPositionEdge.CENTER, CssPositionEdge.TOP)")).toBe(true)
        expect(ktText.contains("transitions = listOf(CssTransitionSpec(CssTransitionProperty.Property(CssProperty.OPACITY), CssLength(250.0f, CssUnit.MS), CssTimingFunction.EASE_IN, CssLength(10.0f, CssUnit.MS)))")).toBe(true)
        expect(ktText.contains("backgroundColor = RgbaColor(17, 34, 51, 255)")).toBe(true)
        expect(ktText.contains("markImportant(CssProperty.BACKGROUND_COLOR, true)")).toBe(true)

        val webCssText = File(webCssDir, "golden.css").readText(Charsets.UTF_8)
        expect(webCssText.contains("padding: 12px;")).toBe(true)
        expect(webCssText.contains("font-size: calc(1.25rem * var(--genericui-font-scale, 1));")).toBe(true)
        expect(webCssText.contains("overflow-x: clip;")).toBe(true)

    }

    it("theme config and sass variables emit derived dark surface-elevated instead of white") {
        val cfg = GenericUiThemeConfig().apply {
            dark.surfaceColor = "#1A1F29"
        }
        val lightPalette = cfg.resolveLightColors()
        val darkPalette = cfg.resolveDarkColors()
        val darkElevated = darkPalette[GenericUiThemeConfig.KEY_SURFACE_ELEVATED]
        expect(darkElevated).toBeNotNull()
        expect(darkElevated!!.lowercase()).toEqual("#2c313a")
        expect(darkElevated.equals("#ffffff", ignoreCase = true)).toBe(false)

        val darkVars = GenericUiSassCompileTask.buildThemeScssVariables(
            activePalette = darkPalette,
            lightPalette = lightPalette,
            darkPalette = darkPalette,
            modeName = "dark"
        )
        expect(darkVars["surface-elevated"]).toEqual(darkElevated)
        expect(darkVars["dark-surface-elevated"]).toEqual(darkElevated)
        expect(darkVars["text-muted"]).toEqual(darkPalette[GenericUiThemeConfig.KEY_TEXT_SECONDARY])
        expect(darkVars["on-primary"]).toEqual("#ffffff")
    }

    it("testDarkDefaultModeMapsLightSelectorToBsThemeLightWithoutEmptyClasses") {
        val workRoot = java.nio.file.Files.createTempDirectory("sass-dark-default-light-iso").toFile()
        try {
            val resDir = File(workRoot, "src/commonMain/resources/styles").apply { mkdirs() }
            File(resDir, "theme.scss").writeText(
                """
                .seek-bar {
                    .styled-slider-progress {
                        background-color: #FF99AC;
                    }
                    .seek-bar-preload {
                        background-color: rgba(#FF99AC, 0.36);
                    }
                }
                [data-bs-theme="light"] {
                    .seek-bar {
                        .styled-slider-progress {
                            background-color: #FF4769;
                        }
                        .seek-bar-preload {
                            background-color: rgba(#FF4769, 0.36);
                        }
                    }
                }
                """.trimIndent(),
                Charsets.UTF_8
            )

            val project = ProjectBuilder.builder().withName("dark-default-app").withProjectDir(workRoot).build()
            project.group = "com.example.darkdefault"
            project.pluginManager.apply("com.nexustools.genericui")
            val ext = project.extensions.getByType(GenericUiExtension::class.java)
            ext.app {
                id = "com.example.darkdefault"
                name = "DarkDefault"
                packageName = "com.example.darkdefault"
            }
            ext.backends {
                all()
            }
            ext.theme {
                mode = "dark"
                primaryColor = "#FF7E96"
                accentColor = "#FF99AC"
            }
            val compileTask = project.tasks.getByName("compileGenericUiSass") as GenericUiSassCompileTask
            compileTask.compileStyles()

            val themeKt = File(
                compileTask.kotlinOutputDirectory.get().asFile,
                "com/example/darkdefault/styles/GenericUiGeneratedThemeStyleSheet.kt"
            ).readText(Charsets.UTF_8)

            expect(themeKt.contains("classes = setOf(\"bs-theme-light\")")).toBe(true)
            expect(themeKt.contains("classes = emptySet()")).toBe(false)
            expect(themeKt.contains("override val styleSheet: CssStyleSheet")).toBe(true)
            expect(themeKt.contains("ThemeStyleSheetRegistry.registerCompiledThemeStyleSheet(name, styleSheet, layerOrder = 600)")).toBe(true)
        } finally {
            workRoot.deleteRecursively()
        }
    }
}
