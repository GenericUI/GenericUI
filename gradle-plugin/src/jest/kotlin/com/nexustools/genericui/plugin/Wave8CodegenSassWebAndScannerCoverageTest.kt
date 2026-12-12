package com.nexustools.genericui.plugin

import com.nexustools.genericui.plugin.spi.BinaryCodecCodegen
import com.nexustools.genericui.plugin.spi.ExtensionAnnotationScanSpec
import com.nexustools.genericui.plugin.spi.ExtensionBuildContext
import com.nexustools.genericui.plugin.spi.GenericUiDiscoveredSymbol
import com.nexustools.genericui.plugin.spi.ServiceWorkerExtensionContributor
import com.nexustools.genericui.plugin.spi.ServiceWorkerMessageCodegen
import com.nexustools.knode.jest.dsl.JestSuite
import com.nexustools.knode.jest.dsl.JestSuiteNode
import com.nexustools.knode.jest.dsl.expect
import com.nexustools.knode.jest.dsl.jestSuite
import org.gradle.api.GradleException
import org.gradle.testfixtures.ProjectBuilder
import java.io.File
import java.lang.reflect.InvocationTargetException
import java.nio.file.Files

private fun wave8Unwrap5(block: () -> Unit): Throwable? = try {
    block()
    null
} catch (ex: InvocationTargetException) {
    ex.targetException ?: ex
} catch (ex: Throwable) {
    ex
}

@JestSuite
val wave8CodegenSassWebAndScannerSuite: JestSuiteNode = jestSuite("Wave8 Codegen, Sass, WebDist & Scanner Coverage") {

    it("BinaryCodecCodegen and ServiceWorkerMessageCodegen cover generics, constructor modifiers, char/raw/escaped string literals, and nested block comments", timeoutMs = 45_000L) {
        val tempDir = Files.createTempDirectory("wave8_codecs_").toFile()
        try {
            val srcDir = File(tempDir, "src/commonMain/kotlin/com/w8/codecs").apply { mkdirs() }
            File(srcDir, "ComplexModels.kt").writeText(
                """
                package com.w8.codecs

                import com.nexustools.knode.codecs.BinarySerializable
                import com.nexustools.genericui.ext.serviceworker.ServiceWorkerMessage

                /* Outer block comment /* nested block comment */ still in comment */
                enum class W8Status { READY, BUSY }

                class W8CharLiterals {
                    val marker: Char = '\''
                    val escapedSlash: Char = '\\'
                }

                @BinarySerializable
                data class ComplexPacket<T : Any> public constructor(
                    @field:Suppress("unused")
                    @param:Suppress("unused")
                    override val id: String = "a\\b\"c\n\r\t${'$'}d",
                    val count: Int = 1,
                    val rawText: String = ${"\"\"\""}hello, "world" /* not comment */${"\"\"\""},
                    val tags: List<Map<String, Int>> = emptyList(),
                    var status: W8Status = W8Status.READY // trailing comment
                )

                @ServiceWorkerMessage
                data class ComplexWorkerMsg<T> internal constructor(
                    @field:Suppress("unused")
                    val topic: String = "a\\b\"c\n\r\t${'$'}z",
                    val code: Int = 2,
                    val rawPayload: String = ${"\"\"\""}line1, line2${"\"\"\""},
                    val counts: Map<String, List<Int>> = emptyMap(),
                    val kind: W8Status = W8Status.BUSY
                )
                """.trimIndent(),
                Charsets.UTF_8
            )

            val binOut = File(tempDir, "out-bin")
            val binGenerated = BinaryCodecCodegen.generateCodecSources(
                sourceDirectories = listOf(srcDir),
                outputDirectory = binOut,
                registrarPackageName = "com.w8.codecs.gen"
            )
            expect(binGenerated.isNotEmpty()).toBe(true)

            val swOut = File(tempDir, "out-sw")
            val swGenerated = ServiceWorkerMessageCodegen.generateCodecSources(
                sourceDirectories = listOf(srcDir),
                outputDirectory = swOut,
                registrarPackageName = "com.w8.codecs.gen"
            )
            expect(swGenerated.isNotEmpty()).toBe(true)

            val badCharDir = File(tempDir, "bad-char").apply { mkdirs() }
            File(badCharDir, "BadChar.kt").writeText(
                """
                package com.w8.codecs
                import com.nexustools.knode.codecs.BinarySerializable
                @BinarySerializable
                data class BadCharPacket(val marker: Char = '\'')
                """.trimIndent(),
                Charsets.UTF_8
            )
            val charErr = wave8Unwrap5 {
                BinaryCodecCodegen.generateCodecSources(
                    sourceDirectories = listOf(badCharDir),
                    outputDirectory = File(tempDir, "out-bad-char"),
                    registrarPackageName = "com.w8.codecs.bad"
                )
            }
            expect(charErr is IllegalArgumentException).toBe(true)
            expect(charErr?.message?.contains("Unsupported property type 'Char'") == true).toBe(true)
        } finally {
            tempDir.deleteRecursively()
        }
    }

    it("ServiceWorkerExtensionContributor covers web worker validation, multi-level inheritance, FGS permissions, and backend options", timeoutMs = 45_000L) {
        val tempDir = Files.createTempDirectory("wave8_sw_contrib_").toFile()
        try {
            val projDir = File(tempDir, "proj").apply { mkdirs() }
            val workerSrc = File(projDir, "src/commonMain/kotlin/com/w8/sw/MyWorker.kt").apply {
                parentFile?.mkdirs()
                writeText(
                    """
                    package com.w8.sw
                    import com.nexustools.genericui.ext.serviceworker.ServiceWorker
                    open class IntermediateWorker : ServiceWorker()
                    class GoodWorker : IntermediateWorker()
                    class BadWorker
                    """.trimIndent(),
                    Charsets.UTF_8
                )
            }

            val contributor = ServiceWorkerExtensionContributor
            val goodSym = GenericUiDiscoveredSymbol(
                annotationName = "MainServiceWorker",
                qualifiedAnnotationName = "com.nexustools.genericui.ext.serviceworker.MainServiceWorker",
                extensionModulePath = ServiceWorkerExtensionContributor.SERVICE_WORKER_MODULE_PATH,
                symbolName = "GoodWorker",
                qualifiedName = "com.w8.sw.GoodWorker",
                packageName = "com.w8.sw",
                hasNoArgConstructor = true,
                sourceFilePath = workerSrc.absolutePath
            )
            val goodCtx = ExtensionBuildContext(
                projectRootDir = projDir,
                projectName = "w8sw",
                appId = "com.w8.sw",
                appName = "W8 SW",
                appVersion = "1.0.0",
                baseName = "w8sw",
                generatedPackageName = "com.w8.sw.gen",
                enabledExtensionModulePaths = setOf(ServiceWorkerExtensionContributor.SERVICE_WORKER_MODULE_PATH),
                discoveredSymbols = listOf(goodSym),
                extensionOptions = mapOf(
                    ServiceWorkerExtensionContributor.OPTION_ENABLED_BACKENDS to "web,swing,android",
                    ServiceWorkerExtensionContributor.OPTION_AUTOSTART to "true",
                    ServiceWorkerExtensionContributor.OPTION_OPEN_WINDOW_ON_LAUNCH to "false",
                    ServiceWorkerExtensionContributor.OPTION_TRAY_ICON to "tray.png",
                    ServiceWorkerExtensionContributor.OPTION_MACOS_TRAY_ICON to "mac_tray.png",
                    ServiceWorkerExtensionContributor.OPTION_ANDROID_FGS_TYPE to
                        "specialUse|mediaPlayback|dataSync|microphone|camera|location|connectedDevice|mediaProjection|phoneCall|health|remoteMessaging|systemExempted"
                )
            )
            val webContrib = contributor.contributeWebServiceWorker(goodCtx)
            expect(webContrib?.enableServiceWorker).toBe(true)
            expect(webContrib?.workerBinaries?.singleOrNull()?.entryPointFqn).toBe("com.w8.sw.gen.mainWebServiceWorker")

            val swingOptsExpr = contributor.buildOptionsExpressionForBackend(goodCtx, GenericUiVariantScope.SWING)
            expect(swingOptsExpr.contains("GeneratedSwingServiceWorkerMain")).toBe(true)
            expect(swingOptsExpr.contains("macosTrayIcon = \"mac_tray.png\"")).toBe(true)

            val iosOptsExpr = contributor.buildOptionsExpressionForBackend(goodCtx, GenericUiVariantScope.IOS)
            expect(iosOptsExpr.contains("hasWorker = false")).toBe(true)

            val androidContrib = contributor.contributeAndroid(goodCtx, null)
            expect(androidContrib?.manifestContribution?.permissions?.contains("android.permission.FOREGROUND_SERVICE_HEALTH")).toBe(true)
            expect(androidContrib?.manifestContribution?.permissions?.contains("android.permission.FOREGROUND_SERVICE_SYSTEM_EXEMPTED")).toBe(true)

            // Non-zero-arg constructor throws GradleException
            val noArgErrSym = goodSym.copy(hasNoArgConstructor = false)
            val noArgErr = wave8Unwrap5 {
                contributor.contributeWebServiceWorker(goodCtx.copy(discoveredSymbols = listOf(noArgErrSym)))
            }
            expect(noArgErr is GradleException).toBe(true)

            // Bad inheritance throws GradleException
            val badInheritSym = goodSym.copy(symbolName = "BadWorker", qualifiedName = "com.w8.sw.BadWorker")
            val inheritErr = wave8Unwrap5 {
                contributor.contributeWebServiceWorker(goodCtx.copy(discoveredSymbols = listOf(badInheritSym)))
            }
            expect(inheritErr is GradleException).toBe(true)
        } finally {
            tempDir.deleteRecursively()
        }
    }

    it("GenericUiFragmentScanner handles raw strings, char literals, nested braces/brackets/angles, and arrow expressions", timeoutMs = 30_000L) {
        val tempDir = Files.createTempDirectory("wave8_scanner_").toFile()
        try {
            val projDir = File(tempDir, "proj").apply { mkdirs() }
            val ktFile = File(projDir, "src/commonMain/kotlin/com/w8/scan/ComplexAnnotated.kt").apply {
                parentFile?.mkdirs()
                writeText(
                    """
                    package com.w8.scan
                    import com.nexustools.genericui.component.fragment.MainAppFragment

                    @MainAppFragment(
                        route = "home\"path",
                        raw = ${"\"\"\""}triple { [ < > ] } quote${"\"\"\""}
                    )
                    class ScannedFragment {
                        val ch: Char = '\''
                        val nl: Char = '\n'
                        val arrowMap: Map<String, (Int) -> Int> = mapOf("k" to { x -> x + 1 })
                        // line comment with @MainAppFragment fake
                        /* block comment with unclosed ' char */
                    }
                    """.trimIndent(),
                    Charsets.UTF_8
                )
            }
            val frags = GenericUiFragmentScanner.scanProject(projDir)
            expect(frags.any { it.qualifiedName == "com.w8.scan.ScannedFragment" && it.isMainFragment }).toBe(true)

            val specs = listOf(
                ExtensionAnnotationScanSpec(
                    extensionModulePath = ":extensions:ui:test",
                    simpleAnnotationNames = setOf("MainAppFragment"),
                    qualifiedAnnotationNames = setOf("com.nexustools.genericui.component.fragment.MainAppFragment")
                )
            )
            val syms = GenericUiFragmentScanner.scanProjectSymbols(projDir, specs)
            expect(syms.any { it.qualifiedName == "com.w8.scan.ScannedFragment" }).toBe(true)
            expect(ktFile.isFile).toBe(true)
        } finally {
            tempDir.deleteRecursively()
        }
    }

    it("GenericUiSassCompileTask and GenericUiWebDistributionTask cover all remaining CSS enums, cursor/bg-position/transform branches, mixins, and web-css/gui resource staging", timeoutMs = 45_000L) {
        val tempDir = Files.createTempDirectory("wave8_sass_web_").toFile()
        try {
            val projDir = File(tempDir, "proj").apply { mkdirs() }
            val project = ProjectBuilder.builder().withProjectDir(projDir).build()
            val sassTask = project.tasks.register("sassW8", GenericUiSassCompileTask::class.java).get()

            val stylesDir = File(projDir, "src/commonMain/resources/styles").apply { mkdirs() }
            val scssContent = """
                @mixin empty_mixin() {
                    content: "a\\b\"c";
                }
                @mixin card_mixin(${'$'}bg: #fff, ${'$'}pad: 10px) {
                    content: 'hi\'there';
                    background-color: ${'$'}bg;
                    padding: ${'$'}pad;
                }
                .all-enums {
                    @include empty_mixin();
                    @include card_mixin(#123456, 8px);
                    content: counter(sec, lower-roman);
                    display: contents;
                    display: table;
                    display: table-row;
                    display: table-cell;
                    visibility: collapse;
                    position: sticky;
                    box-sizing: border-box;
                    box-sizing: content-box;
                    border-style: dashed;
                    border-style: dotted;
                    border-style: double;
                    border-style: groove;
                    border-style: ridge;
                    border-style: inset;
                    border-style: outset;
                    border-style: hidden;
                    font-weight: normal;
                    font-weight: bold;
                    font-weight: lighter;
                    font-weight: bolder;
                    font-weight: 550;
                    font-style: normal;
                    font-style: italic;
                    font-style: oblique;
                    text-align: justify;
                    text-transform: none;
                    text-transform: lowercase;
                    text-transform: uppercase;
                    text-transform: capitalize;
                    text-overflow: ellipsis;
                    text-overflow: nowrap;
                    text-overflow: clip;
                    text-decoration: overline;
                    text-decoration: line-through;
                    text-decoration: underline;
                    text-decoration: none;
                    white-space: normal;
                    white-space: nowrap;
                    white-space: pre;
                    white-space: pre-wrap;
                    white-space: pre-line;
                    white-space: break-spaces;
                    flex-direction: row-reverse;
                    flex-direction: column-reverse;
                    flex-wrap: wrap-reverse;
                    justify-content: space-between;
                    justify-content: space-around;
                    justify-content: space-evenly;
                    align-items: baseline;
                    align-items: stretch;
                    align-self: auto;
                    align-self: baseline;
                    align-self: stretch;
                    justify-items: normal;
                    justify-items: self-start;
                    justify-items: self-end;
                    justify-items: left;
                    justify-items: right;
                    justify-items: baseline;
                    justify-self: auto;
                    justify-self: normal;
                    justify-self: stretch;
                    justify-self: start;
                    justify-self: end;
                    justify-self: center;
                    justify-self: flex-start;
                    justify-self: flex-end;
                    justify-self: self-start;
                    justify-self: self-end;
                    justify-self: left;
                    justify-self: right;
                    justify-self: baseline;
                    overflow: clip;
                    overflow: scroll;
                    pointer-events: auto;
                    pointer-events: none;
                    user-select: auto;
                    user-select: none;
                    user-select: text;
                    user-select: all;
                    object-fit: scale-down;
                    object-fit: none;
                    list-style-type: decimal-leading-zero;
                    list-style-type: lower-roman;
                    list-style-type: upper-roman;
                    list-style-type: lower-alpha;
                    list-style-type: upper-alpha;
                    cursor: progress;
                    cursor: help;
                    cursor: crosshair;
                    cursor: move;
                    cursor: @drawable/hand 4 8, pointer;
                    background-size: auto;
                    background-position: left;
                    background-position: 10px;
                    background-position: top right;
                    background-position: 10px 20px;
                    background-position: left 20px;
                    background-position: left 10px top;
                    transform: translate(calc(10px + 2px), 5px);
                }
            """.trimIndent()
            File(stylesDir, "theme.scss").writeText(scssContent, Charsets.UTF_8)

            val sassOutDir = File(tempDir, "sass-styles-out")
            val kotlinOutDir = File(tempDir, "sass-kt-out")
            val cssOutDir = File(tempDir, "sass-css-out")
            sassTask.compileSass.set(true)
            sassTask.minify.set(false)
            sassTask.includeBootstrapVariables.set(false)
            sassTask.sourceDirectory.set(stylesDir)
            sassTask.outputDirectory.set(sassOutDir)
            sassTask.webCssOutputDirectory.set(cssOutDir)
            sassTask.kotlinOutputDirectory.set(kotlinOutDir)
            sassTask.kotlinPackageName.set("com.w8.styles")
            sassTask.compileStyles()
            expect(kotlinOutDir.walkTopDown().any { it.isFile && it.extension == "kt" }).toBe(true)

            // WebDistributionTask: gui/ + app/ staging, web-css dir, globalStyleSheet matching, icon mime types
            val buildDir = project.layout.buildDirectory.asFile.get()
            File(buildDir, "dist/wasmJs/developmentExecutable/W8App.wasm").apply { parentFile?.mkdirs(); writeBytes(byteArrayOf(0, 97, 115, 109)) }
            File(buildDir, "dist/wasmJs/developmentExecutable/W8App.js").writeText("console.log('w8');")
            File(buildDir, "processedResources/wasmJs/main/gui/widget.css").apply { parentFile?.mkdirs(); writeText(".g { color: blue; }") }
            File(buildDir, "processedResources/wasmJs/main/app/custom.css").apply { parentFile?.mkdirs(); writeText(".c { color: green; }") }
            File(buildDir, "generated/genericui/web-css/app/theme.css").apply { parentFile?.mkdirs(); writeText(".t { color: black; }") }

            val webOut = File(tempDir, "web-dist-out")
            val webTask = project.tasks.register("webDistW8", GenericUiWebDistributionTask::class.java).get().apply {
                projectRootPath.set(projDir.absolutePath)
                projectBuildPath.set(buildDir.absolutePath)
                baseName.set("W8App")
                appName.set("W8 App")
                buildVariant.set("development")
                manifestEnabled.set(true)
                globalStyleSheet.set("theme.scss")
                outputDirectory.set(webOut)
            }
            webTask.packageWebDistribution()
            expect(File(webOut, "gui/widget.css").isFile).toBe(true)
            expect(File(webOut, "app/custom.css").isFile).toBe(true)
            expect(File(webOut, "app/styles/theme.css").isFile).toBe(true)

            val inferMime = GenericUiWebDistributionTask::class.java.getDeclaredMethod("inferIconMimeType", String::class.java)
                .apply { isAccessible = true }
            expect(inferMime.invoke(webTask, "a.svg")).toBe("image/svg+xml")
            expect(inferMime.invoke(webTask, "a.png")).toBe("image/png")
            expect(inferMime.invoke(webTask, "a.ico")).toBe("image/x-icon")
            expect(inferMime.invoke(webTask, "a.webp")).toBe("image/webp")
            expect(inferMime.invoke(webTask, "a.unknown")).toBe("image/svg+xml")
        } finally {
            tempDir.deleteRecursively()
        }
    }
}
