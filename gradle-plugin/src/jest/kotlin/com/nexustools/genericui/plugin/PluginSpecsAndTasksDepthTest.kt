package com.nexustools.genericui.plugin

import com.nexustools.genericui.plugin.nativebuild.GenericUiJniLibrarySpec
import com.nexustools.genericui.plugin.spi.BinaryCodecCodegen
import com.nexustools.knode.jest.dsl.JestSuite
import com.nexustools.knode.jest.dsl.JestSuiteNode
import com.nexustools.knode.jest.dsl.jestSuite
import org.gradle.api.Action
import org.gradle.api.GradleException
import org.gradle.testfixtures.ProjectBuilder
import java.awt.Color
import java.awt.image.BufferedImage
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.file.Files
import javax.imageio.ImageIO

@JestSuite
val pluginSpecsAndTasksDepthSuite: JestSuiteNode = jestSuite("PluginSpecsAndTasksDepthTest") {

    it("BinaryCodecCodegen generates codecs and registrar for primitives collections maps enums nested models and rejects invalid types", timeoutMs = 30_000L) {
        val tempRoot = Files.createTempDirectory("genericui-binary-codec-codegen").toFile()
        try {
            val srcDir = File(tempRoot, "src").apply { mkdirs() }
            val outDir = File(tempRoot, "out").apply { mkdirs() }
            val staleFile = File(outDir, "com/example/StaleOldCodec.kt").apply {
                parentFile.mkdirs()
                writeText("object StaleOldCodec")
            }

            File(srcDir, "Models.kt").writeText(
                """
                package com.example.models

                import com.nexustools.knode.codecs.BinarySerializable
                import com.nexustools.knode.codecs.BinaryValue

                /* /* nested block comment */ @BinarySerializable class IgnoredInComment */
                const val IGNORED_RAW = ${"\"\"\""}@BinarySerializable data class Fake(val x: Int)${"\"\"\""}

                enum class Role { ADMIN, USER }

                @BinarySerializable
                data class NestedTag(val label: String, val weight: Double = 1.5)

                @com.nexustools.knode.codecs.BinarySerializable
                data class FullPayload(
                    val flag: Boolean,
                    val b: Byte,
                    val s: Short,
                    val i: Int = 42,
                    val l: Long,
                    val f: Float,
                    val d: Double,
                    val text: String,
                    val bytes: ByteArray,
                    val rawVal: BinaryValue,
                    val optText: String? = null,
                    val role: Role,
                    val nested: NestedTag,
                    val items: MutableList<String>,
                    val tags: Set<NestedTag>,
                    val scores: MutableMap<Int, NestedTag>,
                    val roleMap: Map<Role, String>
                )

                @BinarySerializable
                data class EmptyBox()
                """.trimIndent()
            )

            val generated = BinaryCodecCodegen.generateCodecSources(
                sourceDirectories = listOf(srcDir),
                outputDirectory = outDir,
                registrarPackageName = "com.example.generated"
            )
            expect(staleFile.exists()).toBe(false)
            expect(generated.any { it.name == "NestedTagBinaryCodec.kt" }).toBe(true)
            expect(generated.any { it.name == "FullPayloadBinaryCodec.kt" }).toBe(true)
            expect(generated.any { it.name == "EmptyBoxBinaryCodec.kt" }).toBe(true)
            expect(generated.any { it.name == "GeneratedBinaryCodecRegistrar.kt" }).toBe(true)

            val fullCodecSrc = File(outDir, "com/example/models/FullPayloadBinaryCodec.kt").readText()
            expect(fullCodecSrc.contains("object FullPayloadBinaryCodec : BinaryCodec<FullPayload>")).toBe(true)
            expect(fullCodecSrc.contains("BinaryValue.ofBoolean(value.flag)")).toBe(true)
            expect(fullCodecSrc.contains("BinaryValue.ofByte(value.b)")).toBe(true)
            expect(fullCodecSrc.contains("BinaryValue.ofShort(value.s)")).toBe(true)
            expect(fullCodecSrc.contains("BinaryValue.ofInt(value.i)")).toBe(true)
            expect(fullCodecSrc.contains("BinaryValue.ofLong(value.l)")).toBe(true)
            expect(fullCodecSrc.contains("BinaryValue.ofFloat(value.f)")).toBe(true)
            expect(fullCodecSrc.contains("BinaryValue.ofDouble(value.d)")).toBe(true)
            expect(fullCodecSrc.contains("BinaryValue.ofString(value.text)")).toBe(true)
            expect(fullCodecSrc.contains("BinaryValue.ofBytes(value.bytes)")).toBe(true)
            expect(fullCodecSrc.contains("com.example.models.NestedTagBinaryCodec.encode")).toBe(true)
            expect(fullCodecSrc.contains(".toMutableList()")).toBe(true)
            expect(fullCodecSrc.contains(".toSet()")).toBe(true)
            expect(fullCodecSrc.contains(".toMutableMap()")).toBe(true)
            expect(fullCodecSrc.contains("com.example.models.Role.valueOf(")).toBe(true)
            expect(fullCodecSrc.contains("FakeBinaryCodec")).toBe(false)

            val registrarSrc = File(outDir, "com/example/generated/GeneratedBinaryCodecRegistrar.kt").readText()
            expect(registrarSrc.contains("BinaryCodecRegistry.register(com.example.models.FullPayload::class, com.example.models.FullPayloadBinaryCodec)")).toBe(true)

            // Re-running with no changes preserves timestamps
            val fullCodecFile = File(outDir, "com/example/models/FullPayloadBinaryCodec.kt")
            val mtime = fullCodecFile.lastModified()
            BinaryCodecCodegen.generateCodecSources(
                sourceDirectories = listOf(srcDir),
                outputDirectory = outDir,
                registrarPackageName = "com.example.generated"
            )
            expect(fullCodecFile.lastModified()).toBe(mtime)

            // Unsupported property type throws IllegalArgumentException
            val badSrcDir = File(tempRoot, "bad-src").apply { mkdirs() }
            File(badSrcDir, "Bad.kt").writeText(
                """
                package com.example.bad
                import com.nexustools.knode.codecs.BinarySerializable
                @BinarySerializable
                data class BadModel(val unknown: java.util.UUID)
                """.trimIndent()
            )
            var badTypeErr: IllegalArgumentException? = null
            try {
                BinaryCodecCodegen.generateCodecSources(listOf(badSrcDir), File(tempRoot, "bad-out"), "com.example.bad")
            } catch (ex: IllegalArgumentException) {
                badTypeErr = ex
            }
            expect(badTypeErr).toBeNotNull()

            // Unsupported Map key type throws IllegalArgumentException
            val badMapDir = File(tempRoot, "bad-map-src").apply { mkdirs() }
            File(badMapDir, "BadMap.kt").writeText(
                """
                package com.example.badmap
                import com.nexustools.knode.codecs.BinarySerializable
                @BinarySerializable
                data class KeyObj(val id: Int)
                @BinarySerializable
                data class BadMapModel(val m: Map<KeyObj, String>)
                """.trimIndent()
            )
            var badMapErr: IllegalArgumentException? = null
            try {
                BinaryCodecCodegen.generateCodecSources(listOf(badMapDir), File(tempRoot, "bad-map-out"), "com.example.badmap")
            } catch (ex: IllegalArgumentException) {
                badMapErr = ex
            }
            expect(badMapErr).toBeNotNull()
        } finally {
            tempRoot.deleteRecursively()
        }
    }

    it("WindowsCurResourceGenerator converts CUR PNG SVG shapes colors and missing fallbacks accurately", timeoutMs = 30_000L) {
        val tempRoot = Files.createTempDirectory("genericui-cur-gen-test").toFile()
        try {
            // 1. SVG with hotspot attrs and every SVG primitive
            val svgFile = File(tempRoot, "crosshair.svg").apply {
                writeText(
                    """
                    <svg viewBox="0 0 32 32" data-hotspot-x="16" data-hotspot-y="16">
                        <defs><rect width="32" height="32"/></defs>
                        <g>
                            <rect x="2" y="2" width="10" height="10" rx="2" fill="#f00" opacity="0.8"/>
                            <circle cx="16" cy="16" r="6" fill="currentColor" stroke="black" stroke-width="2px"/>
                            <ellipse cx="20" cy="20" rx="4" ry="2" fill="#00ff0080"/>
                            <line x1="0" y1="16" x2="32" y2="16" stroke="#ffffff"/>
                            <polygon points="4,4 8,4 6,8" fill="white"/>
                            <polyline points="10,10 14,12 18,10" fill="none" stroke="#112233"/>
                            <path d="M2 2 L10 2 l2 2 H14 h2 V14 v2 Q18 18 20 16 C22 14 24 14 26 16 Z" fill="#abcdef"/>
                        </g>
                    </svg>
                    """.trimIndent()
                )
            }
            val svgCurOut = File(tempRoot, "out/crosshair.cur")
            WindowsCurResourceGenerator.generateCurFile(svgFile, svgCurOut)
            val svgCurBytes = svgCurOut.readBytes()
            expect(WindowsCurResourceGenerator.isCurBinary(svgCurBytes)).toBe(true)
            val svgHdr = ByteBuffer.wrap(svgCurBytes).order(ByteOrder.LITTLE_ENDIAN)
            expect(svgHdr.getShort(6 + 4).toInt()).toBe(16) // wXHotSpot
            expect(svgHdr.getShort(6 + 6).toInt()).toBe(16) // wYHotSpot

            // 2. Existing valid .cur passed through verbatim, corrupt .cur falls back cleanly
            val passThroughOut = File(tempRoot, "out/passthrough.cur")
            WindowsCurResourceGenerator.generateCurFile(svgCurOut, passThroughOut)
            expect(passThroughOut.readBytes().contentEquals(svgCurBytes)).toBe(true)

            val corruptCur = File(tempRoot, "bad_4_5.cur").apply { writeText("not-a-cur") }
            val corruptOutBytes = WindowsCurResourceGenerator.convertFileToCurBytes(corruptCur)
            expect(WindowsCurResourceGenerator.isCurBinary(corruptOutBytes)).toBe(true)
            val corruptHdr = ByteBuffer.wrap(corruptOutBytes).order(ByteOrder.LITTLE_ENDIAN)
            expect(corruptHdr.getShort(6 + 4).toInt()).toBe(4)
            expect(corruptHdr.getShort(6 + 6).toInt()).toBe(5)

            // 3. Oversized >256 PNG scales down and encodes bWidth=0 (256)
            val bigImg = BufferedImage(300, 300, BufferedImage.TYPE_INT_ARGB).apply {
                val g = createGraphics()
                g.color = Color.CYAN
                g.fillRect(0, 0, 300, 300)
                g.dispose()
            }
            val bigPngBaos = ByteArrayOutputStream().also { ImageIO.write(bigImg, "PNG", it) }.toByteArray()
            val bigCur = WindowsCurResourceGenerator.convertPngBytesToCurBytes(bigPngBaos, hotspotX = 300, hotspotY = 12)
            expect(WindowsCurResourceGenerator.isCurBinary(bigCur)).toBe(true)
            expect(bigCur[6]).toBe(0.toByte()) // 256 encoded as 0 in ICONDIRENTRY
            expect(ByteBuffer.wrap(bigCur).order(ByteOrder.LITTLE_ENDIAN).getShort(6 + 4).toInt()).toBe(255) // clamped

            // 4. Missing file + invalid PNG bytes produce valid fallback cursor
            expect(WindowsCurResourceGenerator.isCurBinary(WindowsCurResourceGenerator.convertFileToCurBytes(File(tempRoot, "missing.png")))).toBe(true)
            expect(WindowsCurResourceGenerator.isCurBinary(WindowsCurResourceGenerator.convertPngBytesToCurBytes(byteArrayOf(1, 2, 3)))).toBe(true)
        } finally {
            tempRoot.deleteRecursively()
        }
    }

    it("GenericUiAppleIconTileComposer renders squircle macOS and full-bleed iOS tiles with bilinear sampling", timeoutMs = 30_000L) {
        // Non-ARGB source image (TYPE_INT_RGB) with opaque center square
        val rgbArt = BufferedImage(40, 40, BufferedImage.TYPE_INT_RGB).apply {
            val g = createGraphics()
            g.color = Color(20, 90, 220)
            g.fillRect(0, 0, 40, 40)
            g.dispose()
        }
        val macImg = GenericUiAppleIconTileComposer.composeImage(rgbArt, targetSize = 128, fullBleedSquare = false)
        expect(macImg.width).toBe(128)
        expect(macImg.height).toBe(128)
        // Corner pixel outside squircle must be transparent
        expect((macImg.getRGB(0, 0) ushr 24) and 0xFF).toBe(0)
        // Center pixel must contain artwork blue channel
        val centerPixel = macImg.getRGB(64, 64)
        expect((centerPixel ushr 24) and 0xFF).toBe(255)
        expect((centerPixel and 0xFF) > 150).toBe(true)

        // Full-bleed iOS square has opaque white corners and clamped minimum size >= 16
        val iosPng = GenericUiAppleIconTileComposer.composePngBytes(
            source = BufferedImage(10, 10, BufferedImage.TYPE_INT_ARGB), // all transparent -> full bounds fallback
            targetSize = 8, // clamped to 16
            fullBleedSquare = true,
            artworkScaleFraction = 1.5f // clamped to 0.92f
        )
        val iosDecoded = ImageIO.read(ByteArrayInputStream(iosPng))
        expect(iosDecoded.width).toBe(16)
        expect(iosDecoded.height).toBe(16)
        expect(iosDecoded.getRGB(0, 0)).toBe(0xFFFFFFFF.toInt())
    }

    it("GenericUiWebManifestConfig GenericUiJniLibrarySpec GenericUiApplicationConfig and GenericUiSourceSetsConfig cover all DSL APIs", timeoutMs = 30_000L) {
        // GenericUiWebManifestConfig
        val manifest = GenericUiWebManifestConfig()
        expect(manifest.isActive).toBe(false)
        manifest.allowInstallAsWebApp = true
        expect(manifest.isActive).toBe(true)
        manifest.icon("   ") // ignored
        manifest.icon("icons/192.png", sizes = "192x192", type = "image/png", purpose = "maskable")
        manifest.shortcut("") // ignored
        manifest.shortcut("Launch", url = "/go", shortName = "Go", description = "Open app")
        manifest.categories("utilities", "utilities", " ", "productivity")
        manifest.displayOverride("window-controls-overlay", "standalone", "standalone")
        expect(manifest.icons.size).toBe(1)
        expect(manifest.shortcuts.size).toBe(1)
        expect(manifest.categories).toEqual(listOf("utilities", "productivity"))
        expect(manifest.displayOverride).toEqual(listOf("window-controls-overlay", "standalone"))

        // GenericUiJniLibrarySpec
        val jni = GenericUiJniLibrarySpec("nativecore").apply {
            sourceArchive("https://example.com/src.tar.gz", "deadbeef", stripComponents = -2)
            sources("src/a.c", "src/b.cpp")
            archiveSources("core/*.c", " ")
            exclude("**/test_*.c")
            includeDirs("include")
            archiveIncludeDirs("inc")
            defines("FOO=1", "BAR", " ")
            defines("BAZ" to "2")
            define("QUX", null)
            cFlags("-O2")
            cppFlags("-fno-exceptions")
            linkerFlags("-Wl,-s")
            androidLinkLibraries("-llog", "android")
            hostLinkLibraries("-lm", "pthread")
            abis("arm64-v8a", "arm64-v8a", "x86_64")
            jniHeaderSources("src/java")
        }
        expect(jni.sourceArchiveStripComponents).toBe(0)
        expect(jni.abis).toEqual(listOf("arm64-v8a", "x86_64"))
        expect(jni.defines["FOO"]).toEqual("1")
        expect("BAR" in jni.defines && jni.defines["BAR"] == null).toBe(true)
        expect(jni.androidLinkLibraries).toEqual(listOf("log", "android"))
        val snap = jni.toSnapshot({ it.toString() }, defaultBuildAndroid = false, defaultBuildHostTests = false, defaultBundleSwing = false)
        expect(snap.buildAndroidLibraries).toBe(false)
        expect(snap.buildHostLibraryForTests).toBe(false)
        expect(snap.bundleInSwingJar).toBe(false)
        val overrideJni = GenericUiJniLibrarySpec("nativecore").apply {
            sourceArchiveStripComponents = 1
            abis("armeabi-v7a")
            buildAndroidLibraries = true
            buildHostLibraryForTests = false
            bundleInSwingJar = false
        }
        snap.mergeFrom(overrideJni)
        expect(snap.sourceArchiveStripComponents).toBe(1)
        expect(snap.abis).toEqual(listOf("armeabi-v7a"))
        expect(snap.buildAndroidLibraries).toBe(true)

        // GenericUiApplicationConfig
        val appCfg = GenericUiApplicationConfig()
        appCfg.icons(windows = "w.ico", mac = "m.icns", linux = "l.png", web = "w.svg", common = "c.png", apple = "a.png", ios = "i.png", ipados = "p.png")
        expect(appCfg.resolveEffectiveWebIconPath()).toEqual("w.svg")
        appCfg.webBuild(icon = "web2.svg", generateManifest = true, allowInstallAsWebApp = true, shortName = "App", themeColor = "#123456")
        expect(appCfg.webManifest.isActive).toBe(true)
        expect(appCfg.themeColor).toEqual("#123456")
        appCfg.metadata(appName = "Demo", appId = "com.demo", appVersion = "1.2", vendor = "Nexus", description = "Desc", copyright = "Copy", license = "MIT", homepageUrl = "https://a", issuesUrl = "https://b")
        appCfg.window(title = "Win", width = 800, height = 600, minWidth = 400, minHeight = 300, resizable = false)
        appCfg.windowsBuild(icon = "w2.ico", installSubdir = "Demo", msiUpgradeCode = "{1}", requireAdmin = true, highDpiAware = false)
        appCfg.macBuild(icon = "m2.icns", bundleId = "com.demo.mac", category = "public.app-category.utilities", minimumSystemVersion = "13.0")
        appCfg.linuxBuild(icon = "l2.png", categories = "Utility")
        appCfg.resource("customKey", "customVal")
        appCfg.bundleResource("assets")
        appCfg.windowsLinkerOpts("-lws2_32")
        appCfg.posixLinkerOpts("-lz")
        appCfg.apple(Action { icon = "apple2.png" })
        appCfg.mac(Action { icon = "mac3.icns" })
        appCfg.ios(Action { icon = "ios2.png" })
        appCfg.ipados(Action { icon = "ipad2.png" })
        expect(appCfg.appleIcon).toEqual("apple2.png")
        expect(appCfg.macIcon).toEqual("mac3.icns")
        expect(appCfg.iosIcon).toEqual("ios2.png")
        expect(appCfg.ipadosIcon).toEqual("ipad2.png")
        expect(appCfg.extraWindowsLinkerOpts).toEqual(listOf("-lws2_32"))
        expect(appCfg.extraPosixLinkerOpts).toEqual(listOf("-lz"))

        // GenericUiSourceSetsConfig
        val ss = GenericUiSourceSetsConfig()
        expect(ss.allSpecs().size).toBe(56)
        expect(ss.maybeCreate("commonJestElectricRunner")).toBe(ss.commonJestElectricRunner)
        expect(ss.maybeCreate("jsMain")).toBe(ss.web)
        expect(ss.maybeCreate("wasmJsTest")).toBe(ss.webTest)
        expect(ss.maybeCreate("jvmMain")).toBe(ss.swing)
        expect(ss.maybeCreate("mingwX64Main")).toBe(ss.windows)
        expect(ss.maybeCreate("macosMain")).toBe(ss.mac)
        expect(ss.maybeCreate("androidUnitTest")).toBe(ss.androidTest)
        expect(ss.maybeCreate("ipadTest")).toBe(ss.ipadosTest)
        expect(ss.maybeCreate("nonexistentSourceSet")).toBe(ss.common)
        ss.kde(Action { dependencies { } })
        ss.gtk(Action { })
        ss.ipados(Action { })
    }

    it("GenericUiSwingWebViewTestTask configures runtime bundleDir junitXml timeouts and visual flag cleanly", timeoutMs = 30_000L) {
        val tempRoot = Files.createTempDirectory("genericui-swing-webview-task").toFile()
        try {
            val jsBundleDir = File(tempRoot, "test-js").apply { mkdirs() }
            File(jsBundleDir, "test-harness.html").writeText("<html></html>")
            val wasmBundleDir = File(tempRoot, "test-wasm").apply { mkdirs() }
            File(wasmBundleDir, "test-harness.html").writeText("<html></html>")

            val project = ProjectBuilder.builder().withProjectDir(tempRoot).build()
            val jsJunitDir = File(tempRoot, "test-results/jestElectricRunnerWebJs")
            val jsTask = project.tasks.register("jestElectricRunnerWebJs", GenericUiSwingWebViewTestTask::class.java) {
                runtime.set(GenericUiSwingWebViewTestTask.RUNTIME_JS)
                bundleDir.set(jsBundleDir)
                junitXmlDir.set(jsJunitDir)
                perTestTimeoutMs.set(20_000L)
                globalTimeoutMs.set(180_000L)
                visual.set(false)
            }.get()
            expect(jsTask.mainClass.get()).toBe(GenericUiSwingWebViewTestTask.DEFAULT_RUNNER_MAIN_CLASS)
            expect(jsTask.runtime.get()).toBe("js")
            expect(jsTask.perTestTimeoutMs.get()).toBe(20_000L)
            expect(jsTask.globalTimeoutMs.get()).toBe(180_000L)
            expect(jsTask.visual.get()).toBe(false)

            val wasmJunitDir = File(tempRoot, "test-results/jestElectricRunnerWebWasmJs")
            val wasmTask = project.tasks.register("jestElectricRunnerWebWasmJs", GenericUiSwingWebViewTestTask::class.java) {
                runtime.set(GenericUiSwingWebViewTestTask.RUNTIME_WASM_JS)
                bundleDir.set(wasmBundleDir)
                junitXmlDir.set(wasmJunitDir)
                perTestTimeoutMs.set(25_000L)
                globalTimeoutMs.set(240_000L)
                visual.set(true)
            }.get()
            expect(wasmTask.runtime.get()).toBe("wasmJs")
            expect(wasmTask.visual.get()).toBe(true)

            val invalidRuntimeTask = project.tasks.register("invalidRuntimeTask", GenericUiSwingWebViewTestTask::class.java) {
                runtime.set("invalid")
                bundleDir.set(jsBundleDir)
                junitXmlDir.set(jsJunitDir)
            }.get()
            var invalidErr: Throwable? = null
            try {
                invalidRuntimeTask.exec()
            } catch (ex: Throwable) {
                invalidErr = ex
            }
            expect(invalidErr).toBeNotNull()

            val missingDirTask = project.tasks.register("missingDirTask", GenericUiSwingWebViewTestTask::class.java) {
                runtime.set(GenericUiSwingWebViewTestTask.RUNTIME_WASM_JS)
                bundleDir.set(File(tempRoot, "does-not-exist"))
                junitXmlDir.set(wasmJunitDir)
            }.get()
            var missingDirErr: Throwable? = null
            try {
                missingDirTask.exec()
            } catch (ex: Throwable) {
                missingDirErr = ex
            }
            expect(missingDirErr).toBeNotNull()
        } finally {
            tempRoot.deleteRecursively()
        }
    }

    it("GenericUiNativeBundleTask angle bundle stages real ANGLE binaries without synthesizing fake stubs and generates accurate manifest", timeoutMs = 30_000L) {
        val tempRoot = Files.createTempDirectory("genericui-angle-bundle-test").toFile()
        try {
            val angleSrc = File(tempRoot, "real-angle").apply { mkdirs() }
            File(angleSrc, "windows").apply {
                mkdirs()
                File(this, "libEGL.dll").writeBytes("REAL-WIN-EGL".encodeToByteArray())
                File(this, "libGLESv2.dll").writeBytes("REAL-WIN-GLES".encodeToByteArray())
                File(this, "d3dcompiler_47.dll").writeBytes("REAL-D3DCOMPILER".encodeToByteArray())
                File(this, "vk_swiftshader.dll").writeBytes("REAL-SWIFTSHADER".encodeToByteArray())
            }
            File(angleSrc, "macos").apply {
                mkdirs()
                File(this, "libEGL.dylib").writeBytes("REAL-MAC-EGL".encodeToByteArray())
                File(this, "libGLESv2.dylib").writeBytes("REAL-MAC-GLES".encodeToByteArray())
                File(this, "libvk_swiftshader.dylib").writeBytes("REAL-MAC-SS".encodeToByteArray())
            }
            File(angleSrc, "linux").apply {
                mkdirs()
                File(this, "libEGL.so.1").writeBytes("REAL-LINUX-EGL".encodeToByteArray())
                File(this, "libGLESv2.so.2").writeBytes("REAL-LINUX-GLES".encodeToByteArray())
            }

            val project = ProjectBuilder.builder().withProjectDir(tempRoot).build()
            val outDir = File(tempRoot, "generated/angle")
            val task = project.tasks.register("testAngleReal", GenericUiNativeBundleTask::class.java) {
                bundleId.set("angle")
                bundleKind.set("angle")
                bundleEnabled.set(true)
                options.set(
                    mapOf(
                        GenericUiNativeBundleTask.OPT_ANGLE_WINDOWS to "true",
                        GenericUiNativeBundleTask.OPT_ANGLE_APPLE to "true",
                        GenericUiNativeBundleTask.OPT_SOFTWARE_FALLBACK to "true",
                        GenericUiNativeBundleTask.OPT_COMPILE_SHADERS to "true",
                        GenericUiNativeBundleTask.OPT_ANGLE_RENDERER to "vulkan",
                        GenericUiNativeBundleTask.OPT_PREFER_OPENGLES31 to "true",
                        GenericUiNativeBundleTask.OPT_SEARCH_SYSTEM_PATHS to "false"
                    )
                )
                targetClassifiers.set(listOf("natives-windows", "natives-macos-arm64"))
                sourceDirectory.set(angleSrc)
                outputDirectory.set(outDir)
            }.get()

            task.stageNativeBundle()

            val props = File(outDir, "angle-runtime.properties").readText()
            expect(props.contains("angle.gles.version=3.1")).toBe(true)
            expect(props.contains("angle.softwareFallback.enabled=true")).toBe(true)
            expect(props.contains("angle.compileShaders=true")).toBe(true)
            expect(props.contains("angle.backend.renderer=vulkan")).toBe(true)
            expect(props.contains("vk_swiftshader.dll")).toBe(true)

            val gpuRoot = File(tempRoot, "generated/nativeBundle/gpu")
            expect(File(gpuRoot, "windows/libEGL.dll").readText()).toEqual("REAL-WIN-EGL")
            expect(File(gpuRoot, "windows/vk_swiftshader.dll").readText()).toEqual("REAL-SWIFTSHADER")
            expect(File(gpuRoot, "windows/vk_swiftshader_icd.json").isFile).toBe(true)
            expect(File(gpuRoot, "macos/libEGL.dylib").readText()).toEqual("REAL-MAC-EGL")
            expect(File(gpuRoot, "macos/libvk_swiftshader.dylib").readText()).toEqual("REAL-MAC-SS")
            expect(File(gpuRoot, "linux/libEGL.so.1").readText()).toEqual("REAL-LINUX-EGL")

            // Empty ANGLE dir + disabled software fallback -> must NEVER synthesize fake stub DLL/dylib/so files
            val emptyRoot = File(tempRoot, "empty-run").apply { mkdirs() }
            val emptyOut = File(emptyRoot, "generated/angle")
            val emptyTask = project.tasks.register("testAngleEmpty", GenericUiNativeBundleTask::class.java) {
                bundleId.set("angle")
                bundleKind.set("angle")
                bundleEnabled.set(false)
                options.set(
                    mapOf(
                        GenericUiNativeBundleTask.OPT_ANGLE_WINDOWS to "false",
                        GenericUiNativeBundleTask.OPT_ANGLE_APPLE to "false",
                        GenericUiNativeBundleTask.OPT_SOFTWARE_FALLBACK to "false",
                        GenericUiNativeBundleTask.OPT_ANGLE_RENDERER to "d3d11",
                        GenericUiNativeBundleTask.OPT_PREFER_OPENGLES31 to "false",
                        GenericUiNativeBundleTask.OPT_SEARCH_SYSTEM_PATHS to "false"
                    )
                )
                targetClassifiers.set(emptyList())
                sourceDirectory.set(File(tempRoot, "no-angle-here").apply { mkdirs() })
                outputDirectory.set(emptyOut)
            }.get()

            emptyTask.stageNativeBundle()
            val emptyProps = File(emptyOut, "angle-runtime.properties").readText()
            expect(emptyProps.contains("angle.gles.version=3.0")).toBe(true)
            expect(File(emptyRoot, "generated/nativeBundle/gpu/windows/libEGL.dll").exists()).toBe(false)
            expect(File(emptyRoot, "generated/nativeBundle/gpu/macos/libEGL.dylib").exists()).toBe(false)
            expect(File(emptyRoot, "generated/nativeBundle/gpu/linux/libEGL.so.1").exists()).toBe(false)
        } finally {
            tempRoot.deleteRecursively()
        }
    }
}
