package com.nexustools.genericui.plugin

import com.nexustools.genericui.plugin.spi.ExtensionAnnotationScanSpec
import com.nexustools.knode.jest.dsl.JestSuite
import com.nexustools.knode.jest.dsl.JestSuiteNode
import com.nexustools.knode.jest.dsl.expect
import com.nexustools.knode.jest.dsl.jestSuite
import org.gradle.testfixtures.ProjectBuilder
import java.io.File
import java.nio.file.Files
import java.util.Base64
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

@JestSuite
val wave5SassResourceParserScannerSuite: JestSuiteNode = jestSuite("Wave5 Sass, ResourceCompiler, ManifestParser & FragmentScanner") {

    it("GenericUiSassCompileTask compiles extended CSS/SCSS properties, filters, transforms, grids, cursors, and minified mode", timeoutMs = 30_000L) {
        val tempRoot = Files.createTempDirectory("wave5-sass-full").toFile()
        try {
            val srcDir = File(tempRoot, "src/commonMain/resources/styles").apply { mkdirs() }
            val outDir = File(tempRoot, "build/styles")
            val webCssDir = File(tempRoot, "build/web-css")
            val ktDir = File(tempRoot, "build/kt")

            File(srcDir, "extended.scss").writeText(
                """
                .filters-and-transforms {
                    filter: blur(4px) brightness(120%) contrast(0.8) grayscale(50%) hue-rotate(45deg) invert(1) opacity(80%) saturate(1.5) sepia(0.3) drop-shadow(2px 4px 6px #00000080);
                    backdrop-filter: none;
                    transform: translate(10px, 20px) translateX(5px) translateY(6px) scale(1.2, 0.8) scaleX(1.1) scaleY(0.9) rotate(15deg) skew(5deg, 10deg) skewX(3deg) skewY(4deg) matrix(1, 0, 0, 1, 2, 3);
                    transition: background-color 200ms cubic-bezier(0.4, 0, 0.2, 1) 50ms, opacity 150ms linear, all 100ms ease-in, transform 100ms ease-out, color 100ms ease-in-out, width 100ms cubic-bezier(1, 2);
                }

                .grid-and-layout {
                    display: inline-grid;
                    visibility: hidden;
                    position: fixed;
                    box-sizing: content-box;
                    border-style: double;
                    grid-template-columns: repeat(auto-fill, minmax(100px, 1fr)) fit-content(200px) 1fr;
                    grid-template-rows: none;
                    grid-column: span 2 col-end;
                    grid-row: header 2 / footer;
                    grid-area: 1 / 2 / 3 / 4;
                    grid-template-areas: "head head" "nav main" "foot .";
                    aspect-ratio: 16 / 9;
                    background-size: cover;
                    background-position: top;
                }

                .typography-and-flex {
                    font-family: system-ui, serif, monospace, cursive, fantasy;
                    font-weight: 500;
                    font-style: oblique;
                    text-align: justify;
                    text-transform: capitalize;
                    text-overflow: ellipsis;
                    text-decoration: line-through;
                    white-space: break-spaces;
                    display: table-cell;
                    visibility: collapse;
                    position: sticky;
                    border-style: groove;
                    flex-direction: row-reverse;
                    flex-wrap: wrap-reverse;
                    justify-content: space-evenly;
                    align-items: baseline;
                    align-self: stretch;
                    justify-items: self-end;
                    justify-self: left;
                    overflow: scroll;
                    pointer-events: none;
                    user-select: all;
                    object-fit: scale-down;
                    list-style-type: lower-roman;
                    cursor: url("hand.png") 4 8, pointer;
                    background-size: 10px 20px;
                    background-position: left 10px top 20px;
                    content: attr(data-label);
                }

                .more-enums {
                    font-weight: lighter;
                    border-style: ridge;
                    text-decoration: overline;
                    white-space: pre-line;
                    flex-direction: column-reverse;
                    justify-content: space-around;
                    justify-items: baseline;
                    justify-self: right;
                    list-style-type: upper-alpha;
                    cursor: @drawable/custom_cur 2 3, grab;
                    content: counter(item, decimal-leading-zero);
                    background-size: contain;
                    background-position: 10px bottom;
                    aspect-ratio: 1.5;
                }

                .cursors-all { cursor: wait; }
                .c2 { cursor: progress; }
                .c3 { cursor: help; }
                .c4 { cursor: crosshair; }
                .c5 { cursor: move; }
                .c6 { cursor: grabbing; }
                .c7 { cursor: not-allowed; }
                .c8 { cursor: no-drop; }
                .c9 { cursor: col-resize; }
                .c10 { cursor: row-resize; }
                .c11 { cursor: n-resize; }
                .c12 { cursor: e-resize; }
                .c13 { cursor: s-resize; }
                .c14 { cursor: w-resize; }
                .c15 { cursor: ne-resize; }
                .c16 { cursor: nw-resize; }
                .c17 { cursor: se-resize; }
                .c18 { cursor: sw-resize; }
                .c19 { cursor: ew-resize; }
                .c20 { cursor: ns-resize; }
                .c21 { cursor: nesw-resize; }
                .c22 { cursor: nwse-resize; }
                .c23 { cursor: zoom-in; }
                .c24 { cursor: zoom-out; }
                .c25 { cursor: text; }
                """.trimIndent()
            )

            val project = ProjectBuilder.builder().withProjectDir(tempRoot).build()
            val task = project.tasks.register("compileSassWave5", GenericUiSassCompileTask::class.java).get().apply {
                sourceDirectory.set(srcDir)
                compileSass.set(true)
                generateWebCss.set(true)
                precompileToKotlin.set(true)
                kotlinPackageName.set("com.example.styles")
                minify.set(true)
                includeBootstrapVariables.set(false)
                outputDirectory.set(outDir)
                webCssOutputDirectory.set(webCssDir)
                kotlinOutputDirectory.set(ktDir)
            }
            task.compileStyles()

            val outCss = File(outDir, "extended.css")
            expect(outCss.isFile).toBe(true)
            val ktFiles = ktDir.walkTopDown().filter { it.isFile && it.extension == "kt" }.toList()
            expect(ktFiles.isNotEmpty()).toBe(true)
            val combinedKt = ktFiles.joinToString("\n") { it.readText() }
            expect(combinedKt.contains("CssFilter(")).toBe(true)
            expect(combinedKt.contains("CssTransformOp.Matrix")).toBe(true)
            expect(combinedKt.contains("CssGridTrackSize.Repeat")).toBe(true)
            expect(combinedKt.contains("CssCursor.ZOOM_OUT")).toBe(true)
            expect(combinedKt.contains("CssCustomCursor")).toBe(true)

            // Disabled compileSass branch
            task.compileSass.set(false)
            task.compileStyles()
        } finally {
            tempRoot.deleteRecursively()
        }
    }

    it("GenericUiResourceCompilerTask compiles all local resource types and upstream manifest entries across all backends", timeoutMs = 60_000L) {
        val tempRoot = Files.createTempDirectory("wave5-res-compiler").toFile()
        try {
            val resRoot = File(tempRoot, "src/commonMain/resources").apply { mkdirs() }
            File(resRoot, "values/all.xml").apply {
                parentFile.mkdirs()
                writeText(
                    """
                    <resources>
                        <string name="greeting">Hello &amp; Welcome</string>
                        <color name="accent">#FF3366</color>
                        <dimen name="pad_lg">24dp</dimen>
                        <integer name="max_items">42</integer>
                        <bool name="feature_flag">true</bool>
                    </resources>
                    """.trimIndent()
                )
            }
            File(resRoot, "raw/config.json").apply { parentFile.mkdirs(); writeText("""{"ok":true}""") }
            File(resRoot, "raw/blob.bin").writeBytes(byteArrayOf(1, 2, 3, 4))
            File(resRoot, "font/roboto.ttf").apply { parentFile.mkdirs(); writeBytes(byteArrayOf(0, 1, 0, 0)) }
            File(resRoot, "xml/prefs.xml").apply { parentFile.mkdirs(); writeText("""<PreferenceScreen/>""") }
            File(resRoot, "styles/app.scss").apply { parentFile.mkdirs(); writeText(".btn { color: red; }") }
            File(resRoot, "cursors/hand.cur").apply { parentFile.mkdirs(); writeBytes(ByteArray(32) { 0 }) }
            File(resRoot, "icons/nav/home.svg").apply {
                parentFile.mkdirs()
                writeText("""<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 24 24"><path d="M2,2 L22,22" fill="#000"/></svg>""")
            }
            File(resRoot, "drawable-night/badge.svg").apply {
                parentFile.mkdirs()
                writeText("""<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 24 24"><rect width="20" height="20" fill="#fff"/></svg>""")
            }

            // Upstream klib/jar with manifest containing all resource types
            val upstreamJar = File(tempRoot, "upstream-ext.jar")
            val b64 = Base64.getEncoder().encodeToString("hello-payload".toByteArray())
            val upSvgB64 = Base64.getEncoder().encodeToString("""<svg viewBox="0 0 16 16"><circle cx="8" cy="8" r="6" fill="#0f0"/></svg>""".toByteArray())
            val upManifest = """
                {
                  "schemaVersion": 1,
                  "package": "com.nexustools.genericui.ext.video",
                  "moduleByte": 100,
                  "moduleGroupId": "genericui-ext-video",
                  "scopePrefix": "gui/ext/ui/video",
                  "entries": [
                    {"type":"DRAWABLE","name":"up_icon","relativePath":"gui/ext/ui/video/drawable/up_icon.svg","format":"svg","svgBase64":"$upSvgB64","viewBoxWidth":16,"viewBoxHeight":16},
                    {"type":"STRING","name":"up_str","value":"UpString"},
                    {"type":"COLOR","name":"up_clr","value":"#112233"},
                    {"type":"DIMEN","name":"up_dim","value":"8dp"},
                    {"type":"INTEGER","name":"up_int","value":"7"},
                    {"type":"BOOL","name":"up_bool","value":"false"},
                    {"type":"RAW","name":"up_raw","relativePath":"gui/ext/ui/video/raw/data.bin","base64Data":"$b64"},
                    {"type":"FONT","name":"up_font","relativePath":"gui/ext/ui/video/font/f.ttf","base64Data":"$b64"},
                    {"type":"XML","name":"up_xml","relativePath":"gui/ext/ui/video/xml/cfg.xml","textBase64":"${Base64.getEncoder().encodeToString("<cfg/>".toByteArray())}"},
                    {"type":"STYLE","name":"up_style","relativePath":"gui/ext/ui/video/styles/s.css","textBase64":"${Base64.getEncoder().encodeToString(".u{color:#000}".toByteArray())}"}
                  ]
                }
            """.trimIndent()
            ZipOutputStream(upstreamJar.outputStream().buffered()).use { zos ->
                zos.putNextEntry(ZipEntry("META-INF/genericui/genericui-module-resources.json"))
                zos.write(upManifest.toByteArray(Charsets.UTF_8))
                zos.closeEntry()
            }

            val ktOut = File(tempRoot, "build/gen-kt")
            val backendOut = File(tempRoot, "build/gen-backend")
            val project = ProjectBuilder.builder().withProjectDir(tempRoot).build()
            val task = project.tasks.register("compileResWave5", GenericUiResourceCompilerTask::class.java).get().apply {
                resourcesEnabled.set(true)
                projectRootPath.set(tempRoot.absolutePath)
                resourcePackageName.set("com.example.res")
                candidateSourceDirs.set(listOf("src/commonMain/resources"))
                upstreamResourceClasspath.from(upstreamJar)
                translateForAllBackends.set(true)
                themeColor.set("#3366FF")
                themeMode.set("dark")
                appName.set("Wave5App")
                kotlinOutputDirectory.set(ktOut)
                backendOutputDirectory.set(backendOut)
            }
            task.compileResources()

            expect(File(ktOut, "com/example/res/R.kt").isFile).toBe(true)
            expect(File(ktOut, "com/example/res/RC.kt").isFile).toBe(true)
            expect(File(ktOut, "com/example/res/Resource.kt").isFile).toBe(true)
            expect(File(ktOut, "com/example/res/GeneratedResourceRegistry.kt").isFile).toBe(true)
            expect(File(backendOut, "windows/genericui_resources.rc").isFile).toBe(true)
            expect(File(backendOut, "linux/genericui_app_resources.c").isFile).toBe(true)
            expect(File(backendOut, "web/genericui-resources.json").isFile).toBe(true)
            expect(File(backendOut, "manifest/genericui-module-resources.json").isFile).toBe(true)
        } finally {
            tempRoot.deleteRecursively()
        }
    }

    it("GenericUiModuleResourceManifestParser handles JSON escapes, arrays, composites, scope prefixes, and ZIP payload extraction", timeoutMs = 30_000L) {
        val tempRoot = Files.createTempDirectory("wave5-manifest-parser").toFile()
        try {
            expect(GenericUiModuleResourceManifestParser.parseJsonManifest("{}")).toBeNull()
            expect(GenericUiModuleResourceManifestParser.stripScopePrefix("gui/ext/ui/audio/drawable/play.svg")).toBe("drawable/play.svg")
            expect(GenericUiModuleResourceManifestParser.stripScopePrefix("gui/ext/custom/icon.svg")).toBe("icon.svg")
            expect(GenericUiModuleResourceManifestParser.stripScopePrefix("gui/values/s.xml")).toBe("values/s.xml")
            expect(GenericUiModuleResourceManifestParser.stripScopePrefix("app/raw/a.txt")).toBe("raw/a.txt")

            expect(GenericUiModuleResourceManifestParser.sanitizeFlatIdentifier("")).toBe("res_unnamed")
            expect(GenericUiModuleResourceManifestParser.sanitizeFlatIdentifier("---")).toBe("res_unnamed")
            expect(GenericUiModuleResourceManifestParser.sanitizeFlatIdentifier("123-abc/x")).toBe("r_123_abc_x")

            val json = """
                {
                  "package": "com.nexustools.genericui.ext.media",
                  "moduleByte": 98,
                  "themeScssBase64": "!!!not-base64!!!",
                  "nestedObj": {"a": [1, {"b": "x}y"}]},
                  "tags": ["alpha", "beta", {"ignored": 1}, 42],
                  "entries": [
                    {
                      "type": "LAYOUT",
                      "name": "esc_test",
                      "textBase64": "!!!bad!!!",
                      "escaped": "q:\" b:\\ s:\/ \b\f\n\r\t \u0041 \uZZZZ \x"
                    },
                    {
                      "type": "MENU",
                      "name": "main_menu"
                    },
                    {
                      "type": "STYLE",
                      "name": "main_style"
                    },
                    {
                      "type": "CUSTOM_UNKNOWN",
                      "name": "misc_blob",
                      "relativePath": "raw/misc.bin"
                    }
                  ]
                }
            """.trimIndent()
            val parsed = GenericUiModuleResourceManifestParser.parseJsonManifest(json)
            expect(parsed).toBeNotNull()
            expect(parsed!!.moduleGroupId).toBe("genericui-ext-media")
            expect(parsed.scopePrefix).toBe("gui/ext/ui/media")
            expect(parsed.themeScssText).toBeNull()
            expect(parsed.entries.size).toBe(4)
            expect(parsed.entries[0].moduleLocalRelativePath).toBe("layout/esc_test")
            expect(parsed.entries[1].moduleLocalRelativePath).toBe("menu/main_menu")
            expect(parsed.entries[2].moduleLocalRelativePath).toBe("style/main_style")

            val parsedObj = GenericUiModuleResourceManifestParser.parseJsonObject(json)
            expect(parsedObj.stringArrays["tags"]).toEqual(listOf("alpha", "beta"))

            // Payload lookup from klib zip (default/resources/...)
            val klibZip = File(tempRoot, "mod.klib")
            val modJson = """
                {
                  "package": "com.nexustools.genericui.res",
                  "moduleByte": 126,
                  "entries": [
                    {"type":"RAW","name":"blob","relativePath":"raw/blob.dat","canonicalRelativePath":"gui/raw/blob.dat","nativeResourceKey":"raw_blob_dat","nativeLibraryGroupId":"genericui"}
                  ]
                }
            """.trimIndent()
            ZipOutputStream(klibZip.outputStream().buffered()).use { zos ->
                zos.putNextEntry(ZipEntry("default/resources/META-INF/genericui/module-resources/genericui.json"))
                zos.write(modJson.toByteArray())
                zos.closeEntry()
                zos.putNextEntry(ZipEntry("default/resources/raw/blob.dat"))
                zos.write("PAYLOAD_BYTES".toByteArray())
                zos.closeEntry()
            }
            val payloads = GenericUiModuleResourceManifestParser.collectResourcePayloadsForGroup(listOf(klibZip), "genericui")
            expect(String(payloads["raw_blob_dat"] ?: ByteArray(0))).toBe("PAYLOAD_BYTES")
        } finally {
            tempRoot.deleteRecursively()
        }
    }

    it("GenericUiFragmentScanner covers use-site targets, generics, backtick names, nested comments, constructors, and extension symbol scanning", timeoutMs = 30_000L) {
        val tempRoot = Files.createTempDirectory("wave5-fragment-scanner").toFile()
        try {
            val ktDir = File(tempRoot, "src/commonMain/kotlin/com/example/ui").apply { mkdirs() }
            File(ktDir, "Fragments.kt").writeText(
                """
                @file:Suppress("UNUSED")
                package com.example.ui

                import com.nexustools.genericui.annotation.*

                // @MainAppFragment class IgnoredInLineComment
                /* /* nested comment */ @AppFragment class IgnoredInNestedComment */
                const val FAKE = ${"\"\"\""}@AppFragment class IgnoredInRawString${"\"\"\""}
                const val CH = '\n'

                @com.nexustools.genericui.component.fragment.MainAppFragment(
                    targets = arrayOf(AppTarget.ANDROID, AppTarget.SWING),
                    label = "Main"
                )
                class MainScreen<T : Any>(vararg items: String, val flag: Boolean = true)

                @AppFragment([AppTarget.WEB, AppTarget.LINUX], label = "Settings")
                class `Backtick Screen`(val requiredArg: Int) {
                    constructor() : this(0)
                }

                @AppFragment(AppTarget.WINDOWS)
                class NonDefaultCtor(val id: String)

                @CustomRoute("/home")
                class RoutedScreen
                """.trimIndent()
            )

            val fragments = GenericUiFragmentScanner.scanProject(projectDir = tempRoot)
            val symbols = GenericUiFragmentScanner.scanProjectSymbols(
                projectDir = tempRoot,
                scanSpecs = listOf(
                    ExtensionAnnotationScanSpec(
                        extensionModulePath = ":ext:router",
                        simpleAnnotationNames = setOf("CustomRoute")
                    )
                )
            )
            expect(fragments.any { it.simpleName == "MainScreen" && it.isMainFragment && it.hasNoArgConstructor }).toBe(true)
            expect(fragments.any { it.simpleName == "Backtick Screen" && it.hasNoArgConstructor }).toBe(true)
            expect(fragments.any { it.simpleName == "NonDefaultCtor" && !it.hasNoArgConstructor }).toBe(true)
            expect(symbols.any { it.symbolName == "RoutedScreen" && it.annotationName == "CustomRoute" }).toBe(true)
        } finally {
            tempRoot.deleteRecursively()
        }
    }
}
