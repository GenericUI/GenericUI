package com.nexustools.genericui.plugin

import com.nexustools.knode.jest.dsl.JestSuite
import com.nexustools.knode.jest.dsl.JestSuiteNode
import com.nexustools.knode.jest.dsl.expect
import com.nexustools.knode.jest.dsl.jestSuite
import org.gradle.testfixtures.ProjectBuilder
import java.io.File
import java.nio.file.Files

@JestSuite
val wave10SassWebAndResourceCompilerSuite: JestSuiteNode = jestSuite("Wave10 Sass, WebDist & ResourceCompiler Coverage") {

    it("GenericUiSassCompileTask covers selector exclusions, custom properties, color/angle/calc/cursor/grid/animation/enum emitters, and SCSS interpolation", timeoutMs = 60_000L) {
        val tempDir = Files.createTempDirectory("wave10_sass_").toFile()
        try {
            val projDir = File(tempDir, "proj").apply { mkdirs() }
            val stylesDir = File(projDir, "src/commonMain/resources/styles").apply { mkdirs() }
            File(projDir, "src/commonMain/resources/gui/icon.svg").apply {
                parentFile?.mkdirs()
                writeText("<svg xmlns=\"http://www.w3.org/2000/svg\" viewBox=\"0 0 24 24\"/>", Charsets.UTF_8)
            }
            File(projDir, "src/commonMain/resources/assets/logo.png").apply {
                parentFile?.mkdirs()
                writeBytes(byteArrayOf(1, 2, 3, 4))
            }

            // Empty stylesheet to cover sortedRules.isEmpty()
            File(stylesDir, "empty_only.scss").writeText("/* empty */\n", Charsets.UTF_8)

            // Rich stylesheet hitting uncovered branches across parser, emitters, and SCSS functions
            File(stylesDir, "rich.scss").writeText(
                """
                ${'$'}base-pad: 12px;
                ${'$'}half-pad: ${'$'}base-pad / 2px;
                ${'$'}bad-div: 10px / 2em;
                ${'$'}gray-hsl: hsl(0, 0%, 50%);
                ${'$'}rgb-sp: rgb(100% 50% 0% / 100%);
                ${'$'}bad-rgb: rgb(1, 2);
                ${'$'}bad-rgba: rgba(1, 2);
                ${'$'}alpha-num: rgba(10, 20, 30, 50);

                @windows {
                    body { color: #112233; }
                }
                @macos {
                    @keyframes fadePulse {
                        from { opacity: 0; }
                        to { opacity: 1; }
                    }
                    .mac-only { color: #223344; }
                }

                :root {
                    --custom-raw: foo bar baz;
                    --custom-transparent: transparent;
                    --interp-val: calc(${'$'}{10 + 5} * 1px);
                }

                .card:not([disabled]):not(#badId):not(span),
                div[disabled] {
                    outline: none;
                    color: transparent;
                    background-color: rgb(100% 50% 0%);
                    border-color: hsl(120, 50%, 50%);
                    margin: 4px 8px 12px 16px 20px;
                    border-radius: 4px 8px;
                    padding: 12;
                    rotate: 45;
                    background: linear-gradient(to right, #111, #222);
                    background-image: linear-gradient(to invalid-dir, #333, #444);
                    cursor: url('@drawable/my_cur 4 8'), pointer;
                    background-size: auto;
                    background-position: left;
                    background-position-x: 10px;
                    transform: rotate(0.5turn) skewX(50grad) skewY(15);
                    width: calc(max(10px) + -var(--x) + pi + unknownFn(1px));
                    display: none;
                    visibility: invalidVis;
                    position: invalidPos;
                    box-sizing: invalidBox;
                    font-weight: normal;
                    font-style: normal;
                    text-align: left;
                    text-transform: none;
                    text-overflow: invalidOverflow;
                    text-decoration: invalidDeco;
                    white-space: normal;
                    flex-direction: invalidDir;
                    flex-wrap: invalidWrap;
                    justify-content: invalidJustify;
                    align-items: start;
                    align-self: invalidSelf;
                    justify-items: self-start;
                    justify-self: invalidJSelf;
                    pointer-events: invalidPE;
                    user-select: auto;
                    object-fit: invalidFit;
                    list-style-type: invalidList;
                    cursor: auto;
                    aspect-ratio: 0 / 0;
                    grid-template-columns: minmax(bad) repeat(bad);
                    content: invalidContent();
                    animation: spin 1s linear infinite alternate-reverse none;
                    animation-iteration-count: 3;
                    box-shadow: 1px 2px 3px #000;
                    opacity: 1.0;
                    color: ${'$'}gray-hsl;
                    border-top-color: ${'$'}alpha-num;
                    trailing-prop: 1px
                }
                .media-dup { color: #111111; }
                @media (min-width: 700px) {
                    .media-dup { color: #111111; background-color: #222222; }
                }
                .qstr { content: "it's \"quoted\"\r\n\t"; }
                .sstr { content: 'a\'b\\c'; }
                """.trimIndent(),
                Charsets.UTF_8
            )

            val proj = ProjectBuilder.builder().withProjectDir(projDir).withName("w10sass").build()
            val task = proj.tasks.register("w10Sass", GenericUiSassCompileTask::class.java).get().apply {
                sourceDirectory.set(stylesDir)
                compileSass.set(true)
                generateWebCss.set(true)
                precompileToKotlin.set(true)
                kotlinPackageName.set("")
                minify.set(false)
                includeBootstrapVariables.set(false)
                outputDirectory.set(File(tempDir, "out/styles"))
                webCssOutputDirectory.set(File(tempDir, "out/web-css"))
                kotlinOutputDirectory.set(File(tempDir, "out/kotlin"))
            }
            task.compileStyles()

            val emptyKt = File(tempDir, "out/kotlin/EmptyOnlyPrecompiledStyleSheet.kt")
            expect(emptyKt.isFile).toBe(true)
            expect(emptyKt.readText().contains("emptyList()")).toBe(true)

            val richKt = File(tempDir, "out/kotlin/RichPrecompiledStyleSheet.kt")
            expect(richKt.isFile).toBe(true)
            val richKtText = richKt.readText()
            expect(richKtText.contains("excludedIds = setOf(\"badId\")")).toBe(true)
            expect(richKtText.contains("excludedTags = setOf(\"span\")")).toBe(true)
            expect(richKtText.contains("CssDisplay.NONE")).toBe(true)

            // Reflective checks on resolveResourceTokens, normalizeCssDimen, computeSpecificity, parseDeclarations, emitBackgroundPositionExpr, splitSelectorSteps
            val cls = GenericUiSassCompileTask::class.java
            val compCls = GenericUiSassCompileTask.Companion::class.java

            val resolvedRes = task.resolveResourceTokens("@drawable/icon", false, GenericUiSassCompileTask.LocalResourceIndex())
            expect(resolvedRes.isNotEmpty()).toBe(true)

            val normDimen = cls.getDeclaredMethod("normalizeCssDimen", String::class.java, Boolean::class.javaPrimitiveType)
                .apply { isAccessible = true }
            expect(normDimen.invoke(task, "16dip", false)).toEqual("16dp")
            expect(normDimen.invoke(task, "16dp", true)).toEqual("16px")

            val parseDecls = cls.getDeclaredMethod("parseDeclarations", String::class.java).apply { isAccessible = true }
            val decls = parseDecls.invoke(task, "color: red; margin: 4px") as Map<*, *>
            expect(decls.size).toBe(2)

            val compSpec = cls.getDeclaredMethod("computeSpecificity", String::class.java).apply { isAccessible = true }
            expect((compSpec.invoke(task, "#a .b div") as Int) > 100).toBe(true)

            expect(GenericUiStyleKotlinCodegen.emitBackgroundPositionExpr("top left"))
                .toEqual("CssBackgroundPosition(CssPositionEdge.LEFT, CssPositionEdge.TOP)")
            expect(GenericUiStyleKotlinCodegen.emitBackgroundPositionExpr("10px 20px"))
                .toEqual("CssBackgroundPosition(CssPositionEdge.LEFT, CssPositionEdge.TOP, CssLength(10.0f, CssUnit.PX), CssLength(20.0f, CssUnit.PX))")
            expect(GenericUiStyleKotlinCodegen.emitBackgroundPositionExpr("left 20px"))
                .toEqual("CssBackgroundPosition(CssPositionEdge.LEFT, CssPositionEdge.TOP, null, CssLength(20.0f, CssUnit.PX))")
            expect(GenericUiStyleKotlinCodegen.emitBackgroundPositionExpr("10px"))
                .toEqual("CssBackgroundPosition(CssPositionEdge.LEFT, CssPositionEdge.TOP, CssLength(10.0f, CssUnit.PX), CssLength.PERCENT_50)")

            val wtOut = mutableListOf<String>()
            GenericUiStyleKotlinCodegen.emitFontWeightStmt(wtOut, "bold", false)
            expect(wtOut.any { it.contains("FontWeight.BOLD") }).toBe(true)

            expect(GenericUiStyleKotlinCodegen.emitAlignItemsEnum("flex-start")).toEqual("AlignItems.START")

            val splitWithQuotes = compCls.getDeclaredMethod("stripSassCommentsPreservingStringsStatic", String::class.java)
                .apply { isAccessible = true }
            val stripped = splitWithQuotes.invoke(GenericUiSassCompileTask.Companion, "/* c */ .a { content: 'x\\'y'; }") as String
            expect(stripped.contains("'x\\'y'")).toBe(true)

            // Target mask mismatch early return in transformSassSourceToCssStatic
            val winOnlyOut = GenericUiSassCompileTask.transformSassSourceToCssStatic(
                source = "@windows { .a { color: red; } }\n@macos { @keyframes k { from { opacity: 0; } } .b { color: blue; } }",
                minifyOutput = false,
                initialVariables = emptyMap(),
                targetBackendMask = GenericUiBackendStyleMask.WINDOWS
            )
            expect(winOnlyOut.contains(".a")).toBe(true)
            expect(winOnlyOut.contains(".b")).toBe(false)
        } finally {
            tempDir.deleteRecursively()
        }
    }

    it("GenericUiWebDistributionTask covers default SVG fallback, JS maxByOrNull fallback, theme-color CSS delete, resource staging/MIME/SW helpers", timeoutMs = 60_000L) {
        val tempDir = Files.createTempDirectory("wave10_webdist_").toFile()
        try {
            val projDir = File(tempDir, "proj").apply { mkdirs() }
            val buildDir = File(projDir, "build").apply { mkdirs() }
            // Put generated web resources with gui/, app/, templates/, META-INF/, fonts/, values/, xml/, duplicate IDs, and sw-plugin
            val genWeb = File(buildDir, "generated/genericui/resources/backends/web").apply { mkdirs() }
            File(genWeb, "META-INF/ignore.txt").apply { parentFile?.mkdirs(); writeText("ignore") }
            File(genWeb, "templates/ignore.html").apply { parentFile?.mkdirs(); writeText("ignore") }
            File(genWeb, "genericui-resources.json").writeText("[]")
            File(genWeb, "gui/gui_extra.txt").apply { parentFile?.mkdirs(); writeText("gui") }
            File(genWeb, "app/sub/app_extra.bin").apply { parentFile?.mkdirs(); writeBytes(byteArrayOf(1, 2)) }
            File(genWeb, "plain_root.bin").writeBytes(byteArrayOf(3, 4))

            val srcRes = File(projDir, "src/commonMain/resources").apply { mkdirs() }
            File(srcRes, "META-INF/skip.txt").apply { parentFile?.mkdirs(); writeText("skip") }
            File(srcRes, "genericui-res-meta.json").writeText("{}")
            File(srcRes, "fonts/custom.woff2").apply { parentFile?.mkdirs(); writeBytes(byteArrayOf(1)) }
            File(srcRes, "values/strings.xml").apply { parentFile?.mkdirs(); writeText("<resources/>") }
            // Duplicate resource names in different folders to hit seenIds disambiguation
            File(srcRes, "drawable/dup.png").apply { parentFile?.mkdirs(); writeBytes(byteArrayOf(1)) }
            File(srcRes, "drawable/nested/dup.png").apply { parentFile?.mkdirs(); writeBytes(byteArrayOf(2)) }
            // Theme stylesheet in web-css sub-path + duplicate root css
            val webCssDir = File(buildDir, "generated/genericui/web-css").apply { mkdirs() }
            File(webCssDir, "genericui.css").writeText("/* reserved */")
            File(webCssDir, "nested/custom_theme.css").apply { parentFile?.mkdirs(); writeText("body { color: #123456; }") }

            // JS output dir with non-matching named bundle so maxByOrNull fallback is hit
            val jsDir = File(buildDir, "dist/js/developmentExecutable").apply { mkdirs() }
            File(jsDir, "small.js").writeText("console.log(1);")
            File(jsDir, "largest_bundle.js").writeText("console.log('largest_bundle_content_here');")

            val outDir = File(buildDir, "dist/web/development").apply { mkdirs() }
            // Pre-create stale genericui-theme.css so deletion branch hits when no overrides
            File(outDir, "gui/genericui-theme.css").apply { parentFile?.mkdirs(); writeText("/* old */") }
            // SW plugin already inside outDir
            val inOutPlugin = File(outDir, "gui/sw-plugins/in-out-sw.js").apply {
                parentFile?.mkdirs()
                writeText("self.addEventListener('fetch', () => {});")
            }

            val proj = ProjectBuilder.builder().withProjectDir(projDir).withName("w10web").build()
            val task = proj.tasks.register("w10WebDist", GenericUiWebDistributionTask::class.java).get().apply {
                projectRootPath.set(projDir.absolutePath)
                projectBuildPath.set(buildDir.absolutePath)
                baseName.set("w10web")
                appName.set("W10 Web")
                buildVariant.set("development")
                jsOutputDirs.from(jsDir)
                globalStyleSheet.set("nested/custom_theme.scss")
                manifestEnabled.set(false)
                allowInstallAsWebApp.set(false)
                serviceWorkerEnabled.set(true)
                serviceWorkerPluginPaths.set(listOf(inOutPlugin.absolutePath))
                serviceWorkerBinaryBaseNames.set(listOf("w10-sw"))
                outputDirectory.set(outDir)
            }
            task.packageWebDistribution()

            expect(File(outDir, "js/w10web.js").isFile).toBe(true)
            expect(File(outDir, "js/w10web.js").readText().contains("largest_bundle_content_here")).toBe(true)
            expect(File(outDir, "gui/genericui-theme.css").exists()).toBe(false)
            expect(File(outDir, "gui/gui_extra.txt").isFile).toBe(true)
            expect(File(outDir, "app/sub/app_extra.bin").isFile).toBe(true)
            expect(File(outDir, "app/plain_root.bin").isFile).toBe(true)
            expect(File(outDir, "index.html").readText().contains("nested/custom_theme.css")).toBe(true)

            // Direct calls to internal & private helper methods
            expect(task.generateWebManifestJson(projDir, outDir, "W10", null, "app", "#12345678", emptyList()).contains("\"name\"")).toBe(true)
            expect(task.generateServiceWorkerJs(emptyList(), "", emptyList(), emptyList()).contains("v1")).toBe(true)

            val cls = GenericUiWebDistributionTask::class.java
            val inferMime = cls.getDeclaredMethod("inferResourceMimeType", String::class.java).apply { isAccessible = true }
            expect(inferMime.invoke(task, "blob.xyzunknown")).toEqual("application/octet-stream")

            val serializeDesc = cls.getDeclaredMethod("buildResourcesManifestJson", List::class.java, Boolean::class.javaPrimitiveType)
                .apply { isAccessible = true }
            expect(serializeDesc.invoke(task, emptyList<Any>(), true)).toEqual("[]\n")
            expect(serializeDesc.invoke(task, emptyList<Any>(), false)).toEqual("[]")

            val parseHex = cls.getDeclaredMethod("parseHexRgb", String::class.java)
                .apply { isAccessible = true }
            expect(parseHex.invoke(task, "#11223344")).toEqual(Triple(0x11, 0x22, 0x33))
            expect(parseHex.invoke(task, "#bad")).toEqual(Triple(0xBB, 0xAA, 0xDD))
            expect(parseHex.invoke(task, "#bad1")).toEqual(Triple(0x0D, 0x6E, 0xFD))
        } finally {
            tempDir.deleteRecursively()
        }
    }

    it("GenericUiResourceCompilerTask covers font/xml/raw/style empty payloads, Android/Apple/Win/Web emission defaults, color brightness, and JSON/string escaping", timeoutMs = 60_000L) {
        val tempDir = Files.createTempDirectory("wave10_rescomp_").toFile()
        try {
            val projDir = File(tempDir, "proj").apply { mkdirs() }
            val resDir = File(projDir, "src/commonMain/resources").apply { mkdirs() }
            File(resDir, "values/strings.xml").apply {
                parentFile?.mkdirs()
                writeText(
                    """
                    <resources>
                        <string name="escaped">Line1&#10;Tab&#9;Ret&#13;</string>
                        <color name="invalid_col">#12345</color>
                    </resources>
                    """.trimIndent(),
                    Charsets.UTF_8
                )
            }
            File(resDir, "drawable/simple.svg").apply {
                parentFile?.mkdirs()
                writeText("<svg xmlns=\"http://www.w3.org/2000/svg\" viewBox=\"0 0 24 24\"><path d=\"M0 0h24v24H0z\"/></svg>", Charsets.UTF_8)
            }
            File(resDir, "raw/empty_bin.bin").apply { parentFile?.mkdirs(); writeBytes(ByteArray(0)) }
            File(resDir, "xml/empty_xml.xml").apply { parentFile?.mkdirs(); writeBytes(ByteArray(0)) }
            File(resDir, "font/empty_font.ttf").apply { parentFile?.mkdirs(); writeBytes(ByteArray(0)) }

            val proj = ProjectBuilder.builder().withProjectDir(projDir).withName("w10res").build()
            val kotlinOut = File(tempDir, "out/kotlin")
            val backendOut = File(tempDir, "out/backends")
            val task = proj.tasks.register("w10ResComp", GenericUiResourceCompilerTask::class.java).get().apply {
                resourcesEnabled.set(true)
                projectRootPath.set(projDir.absolutePath)
                resourcePackageName.set("com.w10.res")
                appName.set("W10Res")
                themeMode.set("auto")
                candidateSourceDirs.set(listOf(resDir.absolutePath))
                translateForAllBackends.set(true)
                androidSvgConverterVersion.set("")
                kotlinOutputDirectory.set(kotlinOut)
                backendOutputDirectory.set(backendOut)
            }
            task.compileResources()

            expect(File(kotlinOut, "com/w10/res/GeneratedResourceRegistry.kt").isFile).toBe(true)
            expect(File(backendOut, "android/res/values/strings.xml").isFile).toBe(true)
            expect(File(backendOut, "ios/en.lproj/Localizable.strings").isFile).toBe(true)
            expect(File(backendOut, "macos/genericui_app_resources.c").isFile).toBe(true)
            expect(File(backendOut, "windows/genericui_resources.rc").isFile).toBe(true)
            expect(File(backendOut, "web/genericui-resources.json").isFile).toBe(true)

            // Reflective coverage of private helpers: escapeKotlinString, escapeJsonString, extractJsonField, extractJsonNumber, adjustHexBrightness
            val cls = GenericUiResourceCompilerTask::class.java
            val escKt = cls.getDeclaredMethod("escapeKotlinString", String::class.java).apply { isAccessible = true }
            expect(escKt.invoke(task, "a\r\t\$b")).toEqual("\"a\\r\\t\\\$b\"")

            val escJson = cls.getDeclaredMethod("escapeJsonString", String::class.java).apply { isAccessible = true }
            expect(escJson.invoke(task, "a\n\r\tb")).toEqual("\"a\\n\\r\\tb\"")

            val extField = cls.getDeclaredMethod("extractJsonField", String::class.java, String::class.java)
                .apply { isAccessible = true }
            expect(extField.invoke(task, """{"k":"v\"1\n\r\t\\"}""", "k")).toEqual("v\"1\n\r\t\\")
            expect(extField.invoke(task, """{"k":"v"}""", "missing") == null).toBe(true)

            val extNum = cls.getDeclaredMethod("extractJsonNumber", String::class.java, String::class.java)
                .apply { isAccessible = true }
            expect(extNum.invoke(task, """{"w":42.5}""", "w")).toEqual("42.5")
            expect(extNum.invoke(task, """{"w":42}""", "missing") == null).toBe(true)

            val adjHex = cls.getDeclaredMethod("darkenAndroidHexColor", String::class.java, Double::class.javaPrimitiveType)
                .apply { isAccessible = true }
            expect(adjHex.invoke(task, "#12345", 0.5)).toEqual("#12345")

            // Cover nested DrawableEntry/RawEntry/ValueEntry methods with null base64/text
            val drawCls = cls.declaredClasses.first { it.simpleName == "DrawableEntry" }
            val drawCtor = drawCls.declaredConstructors.first { it.parameterCount == 10 }.apply { isAccessible = true }
            val dEntry = drawCtor.newInstance("d1", 1, "drawable/d1.png", "png", null, emptyList<String>(), 24f, 24f, null, emptyList<String>())
            expect((drawCls.getDeclaredMethod("getWin32ResourceId").invoke(dEntry) as Int) > 0).toBe(true)

            val rawCls = cls.declaredClasses.first { it.simpleName == "RawEntry" }
            val rawCtor = rawCls.declaredConstructors.first { it.parameterCount == 7 }.apply { isAccessible = true }
            val rEmpty = rawCtor.newInstance("r1", 2, "raw/r1.bin", null, null, "raw", emptyList<String>())
            val rB64 = rawCtor.newInstance("r2", 3, "xml/r2.xml", null, "AQI=", "xml", emptyList<String>())
            expect((rawCls.getDeclaredMethod("win32ResourceId", Int::class.javaPrimitiveType).invoke(rEmpty, 0x07) as Int) > 0).toBe(true)

            val valCls = cls.declaredClasses.first { it.simpleName == "ValueEntry" }
            val valCtor = valCls.declaredConstructors.first { it.parameterCount == 7 }.apply { isAccessible = true }
            val fEmpty = valCtor.newInstance("f1", 4, "font/f1.ttf", null, "app", "font", emptyList<String>())

            // Exercise emitPosixBinaryResourceTranslations directly with empty-payload & base64-payload entries
            val emitPosix = cls.getDeclaredMethod(
                "emitPosixBinaryResourceTranslations",
                File::class.java,
                File::class.java,
                List::class.java,
                List::class.java,
                List::class.java,
                List::class.java,
                List::class.java,
                Boolean::class.javaPrimitiveType
            ).apply { isAccessible = true }
            val posixOut = File(tempDir, "posix-direct")
            emitPosix.invoke(
                task,
                projDir,
                posixOut,
                listOf(dEntry),
                listOf(rEmpty, rB64),
                listOf(fEmpty),
                listOf(rEmpty, rB64),
                listOf(rEmpty, rB64),
                false
            )
            expect(File(posixOut, "genericui_app_resources.c").isFile).toBe(true)
        } finally {
            tempDir.deleteRecursively()
        }
    }

    it("GenericUiStyleKotlinCodegen compiles [aria-disabled] as disabled pseudo and marks unsupported selectors unmatchable") {
        val ariaDisabledOnly = GenericUiStyleKotlinCodegen.parseSelectorSegmentsAtBuildTime("""[aria-disabled="true"]""")
        expect(ariaDisabledOnly.size).toEqual(1)
        expect(ariaDisabledOnly[0].tagName == null).toBe(true)
        expect(ariaDisabledOnly[0].classes).toEqual(emptyList<String>())
        expect(ariaDisabledOnly[0].pseudoClasses).toEqual(listOf("disabled"))
        expect(ariaDisabledOnly[0].unmatchable).toBe(false)

        val btnAriaDisabled = GenericUiStyleKotlinCodegen.parseSelectorSegmentsAtBuildTime(""".btn[aria-disabled="true"]""")
        expect(btnAriaDisabled.size).toEqual(1)
        expect(btnAriaDisabled[0].classes).toEqual(listOf("btn"))
        expect(btnAriaDisabled[0].pseudoClasses).toEqual(listOf("disabled"))
        expect(btnAriaDisabled[0].unmatchable).toBe(false)

        val readOnlySegs = GenericUiStyleKotlinCodegen.parseSelectorSegmentsAtBuildTime("[readonly]")
        expect(readOnlySegs.size).toEqual(1)
        expect(readOnlySegs[0].unmatchable).toBe(true)

        val overlayAttrSegs = GenericUiStyleKotlinCodegen.parseSelectorSegmentsAtBuildTime("""[data-overlay-role="outlined-feature-badge"].active""")
        expect(overlayAttrSegs.size).toEqual(1)
        expect(overlayAttrSegs[0].unmatchable).toBe(true)

        val placeholderSegs = GenericUiStyleKotlinCodegen.parseSelectorSegmentsAtBuildTime("input::placeholder")
        expect(placeholderSegs.size).toEqual(1)
        expect(placeholderSegs[0].unmatchable).toBe(true)

        val siblingSegs = GenericUiStyleKotlinCodegen.parseSelectorSegmentsAtBuildTime(".a + .b")
        expect(siblingSegs.size).toEqual(2)
        expect(siblingSegs[0].unmatchable).toBe(false)
        expect(siblingSegs[1].unmatchable).toBe(true)

        val firstChildSegs = GenericUiStyleKotlinCodegen.parseSelectorSegmentsAtBuildTime(".item:first-child")
        expect(firstChildSegs.size).toEqual(1)
        expect(firstChildSegs[0].unmatchable).toBe(true)

        val themedHoverSegs = GenericUiStyleKotlinCodegen.parseSelectorSegmentsAtBuildTime("""[data-bs-theme="dark"] .btn:hover:not(:disabled)""")
        expect(themedHoverSegs.size).toEqual(2)
        expect(themedHoverSegs[0].classes).toEqual(listOf("bs-theme-dark"))
        expect(themedHoverSegs[0].unmatchable).toBe(false)
        expect(themedHoverSegs[1].classes).toEqual(listOf("btn"))
        expect(themedHoverSegs[1].pseudoClasses).toEqual(listOf("hover"))
        expect(themedHoverSegs[1].excludedPseudoClasses).toEqual(listOf("disabled"))
        expect(themedHoverSegs[1].unmatchable).toBe(false)

        val inputNotAttrSegs = GenericUiStyleKotlinCodegen.parseSelectorSegmentsAtBuildTime("""input:not([type="checkbox"])""")
        expect(inputNotAttrSegs.size).toEqual(1)
        expect(inputNotAttrSegs[0].tagName).toEqual("input")
        expect(inputNotAttrSegs[0].unmatchable).toBe(false)

        val rootSegs = GenericUiStyleKotlinCodegen.parseSelectorSegmentsAtBuildTime(":root")
        expect(rootSegs.size).toEqual(1)
        expect(rootSegs[0].tagName).toEqual(":root")
        expect(rootSegs[0].unmatchable).toBe(false)

        val namespacedSegs = GenericUiStyleKotlinCodegen.parseSelectorSegmentsAtBuildTime("genericui:button:hover")
        expect(namespacedSegs.size).toEqual(1)
        expect(namespacedSegs[0].tagName).toEqual("genericui:button")
        expect(namespacedSegs[0].pseudoClasses).toEqual(listOf("hover"))
        expect(namespacedSegs[0].unmatchable).toBe(false)

        val emitted = StringBuilder()
        GenericUiStyleKotlinCodegen.emitBlinkStyleSheetRulesAndKeyframes(
            sb = emitted,
            sortedRules = listOf(
                GenericUiStyleKotlinCodegen.ParsedStyleRuleSpec(
                    selector = """[aria-disabled="true"]""",
                    declarations = mapOf("opacity" to "0.55"),
                    specificity = 10
                ),
                GenericUiStyleKotlinCodegen.ParsedStyleRuleSpec(
                    selector = "[readonly]",
                    declarations = mapOf("opacity" to "0.55"),
                    specificity = 10
                ),
                GenericUiStyleKotlinCodegen.ParsedStyleRuleSpec(
                    selector = """[data-bs-theme="dark"] .btn:hover:not(:disabled)""",
                    declarations = mapOf("color" to "#ffffff"),
                    specificity = 30
                )
            ),
            keyframes = emptyMap()
        )
        val emittedText = emitted.toString()
        expect(emittedText.contains("""pseudoClasses = setOf("disabled")""")).toBe(true)
        expect(emittedText.contains("""pseudoClass = "disabled"""")).toBe(true)
        expect(emittedText.contains("unmatchable = true")).toBe(true)
        expect(emittedText.contains("""pseudoClass = "hover"""")).toBe(true)
    }
}
