package com.nexustools.genericui.plugin

import com.nexustools.knode.jest.dsl.JestSuite
import com.nexustools.knode.jest.dsl.JestSuiteNode
import com.nexustools.knode.jest.dsl.expect
import com.nexustools.knode.jest.dsl.jestSuite
import org.gradle.testfixtures.ProjectBuilder
import java.io.File
import java.nio.file.Files
import java.util.jar.JarEntry
import java.util.jar.JarOutputStream
import javax.tools.ToolProvider

private fun wave10BuildMockSdkCommonJar(destJar: File, tempRoot: File): Boolean {
    val compiler = ToolProvider.getSystemJavaCompiler() ?: return false
    val srcDir = File(tempRoot, "w10-svg-src-${System.nanoTime()}").apply { mkdirs() }
    val clsDir = File(tempRoot, "w10-svg-cls-${System.nanoTime()}").apply { mkdirs() }
    val pkgDir = File(srcDir, "com/android/ide/common/vectordrawable").apply { mkdirs() }
    val javaFile = File(pkgDir, "Svg2Vector.java").apply {
        writeText(
            """
            package com.android.ide.common.vectordrawable;
            import java.io.*;
            import java.nio.charset.StandardCharsets;
            import java.nio.file.Files;
            import java.nio.file.Path;
            public class Svg2Vector {
                public static String parseSvgToXml(Path svgPath, OutputStream out) throws Exception {
                    String txt = Files.readString(svgPath, StandardCharsets.UTF_8);
                    if (txt.contains("MODE=linkage")) throw new NoClassDefFoundError("missing/guava/Dummy");
                    if (txt.contains("MODE=runtime")) throw new IllegalStateException("svg parse crashed");
                    String vec = "<vector xmlns:android=\"http://schemas.android.com/apk/res/android\" android:width=\"24dp\" android:height=\"24dp\" android:viewportWidth=\"24\" android:viewportHeight=\"24\"><path android:fillColor=\"currentColor\" android:pathData=\"M0,0L24,24\"/><gradient><item android:color=\"currentColor\" android:offset=\"0\"/></gradient></vector>";
                    out.write(vec.getBytes(StandardCharsets.UTF_8));
                    return "";
                }
            }
            """.trimIndent(),
            Charsets.UTF_8
        )
    }
    val rc = compiler.run(null, null, null, "-d", clsDir.absolutePath, javaFile.absolutePath)
    if (rc != 0) return false
    destJar.parentFile?.mkdirs()
    JarOutputStream(destJar.outputStream().buffered()).use { jos ->
        clsDir.walkTopDown().filter { it.isFile }.forEach { f ->
            val rel = f.relativeTo(clsDir).invariantSeparatorsPath
            jos.putNextEntry(JarEntry(rel))
            f.inputStream().use { it.copyTo(jos) }
            jos.closeEntry()
        }
    }
    return destJar.isFile
}

@JestSuite
val wave10IconsSvgMaskAndSwingJarSuite: JestSuiteNode = jestSuite("Wave10 Icons, SVG, BackendStyleMask & SwingJar Coverage") {

    it("GenericUiBackendStyleMask covers all parseToken aliases, expression operators/errors, canonical/Kotlin formatting, and directive scanning with escapes/comments", timeoutMs = 60_000L) {
        // 1) All uncovered parseToken branches
        expect(GenericUiBackendStyleMask.parseToken("all")).toBe(GenericUiBackendStyleMask.ALL)
        expect(GenericUiBackendStyleMask.parseToken("*")).toBe(GenericUiBackendStyleMask.ALL)
        expect(GenericUiBackendStyleMask.parseToken("none")).toBe(GenericUiBackendStyleMask.NONE)
        expect(GenericUiBackendStyleMask.parseToken("ios")).toBe(GenericUiBackendStyleMask.IOS)
        expect(GenericUiBackendStyleMask.parseToken("ipados")).toBe(GenericUiBackendStyleMask.IPADOS)
        expect(GenericUiBackendStyleMask.parseToken("native-desktop")).toBe(GenericUiBackendStyleMask.NATIVE_DESKTOP)
        expect(GenericUiBackendStyleMask.parseToken("unix")).toBe(GenericUiBackendStyleMask.UNIX)
        expect(GenericUiBackendStyleMask.parseToken("posix")).toBe(GenericUiBackendStyleMask.POSIX)
        expect(GenericUiBackendStyleMask.parseToken("native")).toBe(GenericUiBackendStyleMask.NATIVE)
        expect(GenericUiBackendStyleMask.parseToken("jvm")).toBe(GenericUiBackendStyleMask.JVM)
        expect(GenericUiBackendStyleMask.parseToken("touch-primary")).toBe(GenericUiBackendStyleMask.TOUCH_PRIMARY)
        expect(GenericUiBackendStyleMask.parseToken("unknown-token") == null).toBe(true)

        // 2) parseDirectiveHeader expression operator branches (!, &&, invalid &, invalid |, invalid char, trailing/empty)
        expect(GenericUiBackendStyleMask.parseDirectiveHeader("@backend(!windows && (macos || linux))")).toBe(
            (GenericUiBackendStyleMask.ALL xor GenericUiBackendStyleMask.WINDOWS) and
                (GenericUiBackendStyleMask.MACOS or GenericUiBackendStyleMask.LINUX)
        )
        expect(GenericUiBackendStyleMask.parseDirectiveHeader("@backend(windows & macos)") == null).toBe(true)
        expect(GenericUiBackendStyleMask.parseDirectiveHeader("@backend(windows | macos)") == null).toBe(true)
        expect(GenericUiBackendStyleMask.parseDirectiveHeader("@backend(windows \u0024 macos)") == null).toBe(true)
        expect(GenericUiBackendStyleMask.parseDirectiveHeader("@backend(windows macos)") == null).toBe(true)

        // 3) formatCanonicalDirective & formatKotlinExpr across every single mask constant
        val allMasks = listOf(
            GenericUiBackendStyleMask.ALL,
            GenericUiBackendStyleMask.NONE,
            GenericUiBackendStyleMask.WINDOWS,
            GenericUiBackendStyleMask.MACOS,
            GenericUiBackendStyleMask.GTK,
            GenericUiBackendStyleMask.KDE,
            GenericUiBackendStyleMask.SWING,
            GenericUiBackendStyleMask.CURSES,
            GenericUiBackendStyleMask.ANDROID,
            GenericUiBackendStyleMask.IOS,
            GenericUiBackendStyleMask.IPADOS,
            GenericUiBackendStyleMask.WEB,
            GenericUiBackendStyleMask.SYSTEM,
            GenericUiBackendStyleMask.DESKTOP,
            GenericUiBackendStyleMask.NATIVE_DESKTOP,
            GenericUiBackendStyleMask.LINUX,
            GenericUiBackendStyleMask.MOBILE,
            GenericUiBackendStyleMask.APPLE,
            GenericUiBackendStyleMask.IOS_FAMILY,
            GenericUiBackendStyleMask.UNIX,
            GenericUiBackendStyleMask.POSIX,
            GenericUiBackendStyleMask.JVM,
            GenericUiBackendStyleMask.WINDOWS or GenericUiBackendStyleMask.WEB
        )
        for (mask in allMasks) {
            expect(GenericUiBackendStyleMask.formatCanonicalDirective(mask).startsWith("@")).toBe(true)
            expect(GenericUiBackendStyleMask.formatKotlinExpr(mask).isNotEmpty()).toBe(true)
        }

        // 4) containsGenericUiBackendDirective with single-quoted strings, line comments, escaped quotes inside directive header
        val cssNoDirective = """
            // @windows { .x { color: red; } }
            /* @macos { .y { color: blue; } } */
            .a { content: '@windows \' { }'; }
            .b { content: "@macos \" { }"; }
            @media ('a\'b' == "c\"d") { .c { color: green; } }
        """.trimIndent()
        expect(GenericUiBackendStyleMask.containsGenericUiBackendDirective(cssNoDirective)).toBe(false)
        expect(GenericUiBackendStyleMask.containsGenericUiBackendDirective("@windows { .a { color: red; } }")).toBe(true)
    }

    it("GenericUiDefaultIconProvider covers loadDefaultIcon*, ensureDefaultIcnsIcon, decodeLargestIco/Icns edge cases, and SVG command/color edge cases", timeoutMs = 60_000L) {
        val tempDir = Files.createTempDirectory("wave10_icons_").toFile()
        try {
            // loadDefaultIconSvgText / PngBytes / IcoBytes when projectRootDir has no repo icon files (uses classpath or fallback)
            expect(GenericUiDefaultIconProvider.loadDefaultIconSvgText(tempDir).contains("<svg")).toBe(true)
            expect(GenericUiDefaultIconProvider.loadDefaultIconPngBytes(tempDir).size > 8).toBe(true)
            expect(GenericUiDefaultIconProvider.loadDefaultIconIcoBytes(tempDir).size > 22).toBe(true)

            // ensureDefaultIcnsIcon with wrapInAppleTile=false and wrapInAppleTile=true
            val icnsOut = File(tempDir, "icns-out").apply { mkdirs() }
            val icnsPlain = GenericUiDefaultIconProvider.ensureDefaultIcnsIcon(tempDir, icnsOut, "plain.icns", wrapInAppleTile = false)
            val icnsTile = GenericUiDefaultIconProvider.ensureDefaultIcnsIcon(tempDir, icnsOut, "tile.icns", wrapInAppleTile = true)
            expect(icnsPlain.isFile && icnsPlain.length() > 16).toBe(true)
            expect(icnsTile.isFile && icnsTile.length() > 16).toBe(true)

            // ensureAppleIcnsFromSourceOrDefault with corrupt/non-icns/corrupt-svg/corrupt-png
            val badIcns = File(tempDir, "bad.icns").apply { writeBytes(byteArrayOf(1, 2, 3)) }
            val outFromBadIcns = GenericUiDefaultIconProvider.ensureAppleIcnsFromSourceOrDefault(badIcns, tempDir, icnsOut, "from-bad.icns", false)
            expect(outFromBadIcns.isFile).toBe(true)
            val badSvg = File(tempDir, "bad.svg").apply { writeText("<not-xml", Charsets.UTF_8) }
            expect(GenericUiDefaultIconProvider.ensureAppleIcnsFromSourceOrDefault(badSvg, tempDir, icnsOut, "from-bad-svg.icns", false).isFile).toBe(true)
            expect(GenericUiDefaultIconProvider.ensurePngFromSourceOrDefault(badSvg, tempDir, icnsOut, "from-bad-svg.png").isFile).toBe(true)
            val badPng = File(tempDir, "bad.png").apply { writeBytes(byteArrayOf(0, 1, 2)) }
            expect(GenericUiDefaultIconProvider.ensurePngFromSourceOrDefault(badPng, tempDir, icnsOut, "from-bad-png.png").isFile).toBe(true)

            // SVG path covering all missing-arg command fallbacks & 3-digit hex & invalid hex & 'none'
            val trickySvg = """
                <svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 24 24">
                    <path fill="#abc" stroke="none" d="M 1 2 L 5 6 M , m , L , l , H , h , V , v , Q , q , T , t , C , c , S , s , A , a , ?" />
                    <path fill="#bad12" d="M 0 0 L 2 2 Z" />
                </svg>
            """.trimIndent()
            val trickySvgFile = File(tempDir, "tricky.svg").apply { writeText(trickySvg, Charsets.UTF_8) }
            val renderedTricky = GenericUiDefaultIconProvider.ensurePngFromSourceOrDefault(
                sourceIconFile = trickySvgFile,
                projectRootDir = tempDir,
                outputDir = icnsOut,
                fileName = "tricky.png",
                requestedSizeOverride = 32
            )
            expect(renderedTricky.isFile && renderedTricky.length() > 8).toBe(true)

            // Reflective decodeLargestIcnsEntry / decodeLargestIcoEntry with invalid payloads
            val provCls = GenericUiDefaultIconProvider::class.java
            val decIcns = provCls.getDeclaredMethod("decodeLargestIcnsEntry", File::class.java).apply { isAccessible = true }
            expect(decIcns.invoke(GenericUiDefaultIconProvider, File(tempDir, "nonexistent.icns")) == null).toBe(true)
            val corruptIcnsPayload = File(tempDir, "corrupt_payload.icns").apply {
                val hdr = byteArrayOf(
                    'i'.code.toByte(), 'c'.code.toByte(), 'n'.code.toByte(), 's'.code.toByte(),
                    0, 0, 0, 24,
                    'i'.code.toByte(), 'c'.code.toByte(), 'p'.code.toByte(), '4'.code.toByte(),
                    0, 0, 0, 16,
                    0x89.toByte(), 'P'.code.toByte(), 'N'.code.toByte(), 'G'.code.toByte(), 0x0D, 0x0A, 0x1A, 0x0A
                )
                writeBytes(hdr)
            }
            expect(decIcns.invoke(GenericUiDefaultIconProvider, corruptIcnsPayload) == null).toBe(true)

            val decIco = provCls.getDeclaredMethod("decodeLargestIcoEntry", File::class.java).apply { isAccessible = true }
            expect(decIco.invoke(GenericUiDefaultIconProvider, File(tempDir, "nonexistent.ico")) == null).toBe(true)
            expect(decIco.invoke(GenericUiDefaultIconProvider, badPng) == null).toBe(true)

            val hasMultiIco = provCls.getDeclaredMethod("hasMultiResolutionIcoEntries", File::class.java, Int::class.javaPrimitiveType)
                .apply { isAccessible = true }
            expect(hasMultiIco.invoke(GenericUiDefaultIconProvider, File(tempDir, "nonexistent.ico"), 2)).toBe(false)

            // parseColor edge cases
            val parseCol = provCls.getDeclaredMethod("parseColor", String::class.java, Float::class.javaPrimitiveType)
                .apply { isAccessible = true }
            expect(parseCol.invoke(GenericUiDefaultIconProvider, "none", 1f) == null).toBe(true)
            expect(parseCol.invoke(GenericUiDefaultIconProvider, "#12345", 1f) == null).toBe(true)
        } finally {
            tempDir.deleteRecursively()
        }
    }

    it("GenericUiAndroidSvgConverter and GenericUiBuiltinSvgToVectorConverter cover sdk-common mock/linkage/error fallbacks, SVG transforms/gradients/clipGroups, and path bounds", timeoutMs = 60_000L) {
        val tempDir = Files.createTempDirectory("wave10_svg_").toFile()
        try {
            // 1) Official Svg2Vector mock JAR covering currentColor normalization, LinkageError fallback, and Throwable warning
            val sdkCommonJar = File(tempDir, "sdk-common-31.9.0.jar")
            expect(wave10BuildMockSdkCommonJar(sdkCommonJar, tempDir)).toBe(true)
            val cacheDir = File(tempDir, "svg-cache").apply { mkdirs() }
            val proj = ProjectBuilder.builder().withProjectDir(File(tempDir, "p").apply { mkdirs() }).build()

            val okSvg = File(tempDir, "ok.svg").apply {
                writeText("<svg xmlns=\"http://www.w3.org/2000/svg\" width=\"24dp\" height=\"24dp\" viewBox=\"0,0 24,24\"><path style=\"fill:transparent;custom-prop:1\" d=\"M0 0L10 10\"/><path fill=\"#123456\" d=\"M1 1h2v2H1z\"/></svg>", Charsets.UTF_8)
            }
            val okRes = GenericUiAndroidSvgConverter.convertSvgFile(
                svgFile = okSvg,
                sdkCommonVersion = "31.9.0",
                cacheDir = cacheDir,
                classpathFiles = listOf(sdkCommonJar),
                project = proj,
                logger = proj.logger
            )
            expect(okRes.vectorXml?.contains("#FF000000") == true).toBe(true)

            val linkSvg = File(tempDir, "link.svg").apply {
                writeText("<svg xmlns=\"http://www.w3.org/2000/svg\" viewBox=\"0 0 24 24\"><!-- MODE=linkage --><path d=\"M0 0h24v24H0z\"/></svg>", Charsets.UTF_8)
            }
            val linkRes = GenericUiAndroidSvgConverter.convertSvgFile(
                svgFile = linkSvg,
                sdkCommonVersion = "31.9.0",
                cacheDir = cacheDir,
                classpathFiles = listOf(sdkCommonJar),
                project = proj,
                logger = proj.logger
            )
            expect(linkRes.vectorXml?.contains("<vector") == true).toBe(true)

            val runErrSvg = File(tempDir, "runerr.svg").apply {
                writeText("<svg xmlns=\"http://www.w3.org/2000/svg\" viewBox=\"0 0 24 24\"><!-- MODE=runtime --><path d=\"M0 0h24v24H0z\"/></svg>", Charsets.UTF_8)
            }
            val runErrRes = GenericUiAndroidSvgConverter.convertSvgFile(
                svgFile = runErrSvg,
                sdkCommonVersion = "31.9.0",
                cacheDir = cacheDir,
                classpathFiles = listOf(sdkCommonJar),
                project = proj,
                logger = proj.logger
            )
            expect(runErrRes.fellBackToRaster).toBe(true)

            // Force builtin fallback & non-svg root preparation & bad cache file
            val builtinRes = GenericUiAndroidSvgConverter.convertSvgFile(
                svgFile = okSvg,
                forceBuiltinFallback = true,
                cacheDir = cacheDir
            )
            expect(builtinRes.vectorXml?.contains("<vector") == true).toBe(true)

            val notSvg = File(tempDir, "notsvg.svg").apply { writeText("<html/>", Charsets.UTF_8) }
            val prepMethod = GenericUiAndroidSvgConverter::class.java.getDeclaredMethod("prepareSvgForSvg2Vector", String::class.java)
                .apply { isAccessible = true }
            expect(prepMethod.invoke(GenericUiAndroidSvgConverter, "<html/>") != null).toBe(true)
            expect(prepMethod.invoke(GenericUiAndroidSvgConverter, "not-xml") != null).toBe(true)
            expect(notSvg.isFile).toBe(true)

            // resolveSdkCommonClasspath with empty explicit + mavenRepo (detached returns empty) + m2 fallback
            val m2Dir = File(tempDir, "fake-home/.m2/repository/com/android/tools/sdk-common/99.1.0").apply { mkdirs() }
            File(m2Dir, "sdk-common-99.1.0.jar").writeBytes(byteArrayOf(1, 2))
            val origUserHome = System.getProperty("user.home")
            System.setProperty("user.home", File(tempDir, "fake-home").absolutePath)
            try {
                val resolvedM2 = GenericUiAndroidSvgConverter.resolveSdkCommonClasspath(
                    version = "99.1.0",
                    gradleUserHomeDir = File(tempDir, "empty-gradle"),
                    allowNetworkDownload = false
                )
                expect(resolvedM2.any { it.name == "sdk-common-99.1.0.jar" }).toBe(true)
                val emptyResolved = GenericUiAndroidSvgConverter.resolveSdkCommonClasspath(
                    version = "99.99.99-missing",
                    gradleUserHomeDir = File(tempDir, "empty-gradle"),
                    allowNetworkDownload = false
                )
                expect(emptyResolved.isEmpty()).toBe(true)
            } finally {
                if (origUserHome != null) System.setProperty("user.home", origUserHome)
            }

            // 2) GenericUiBuiltinSvgToVectorConverter complex SVG covering viewMinX/Y, nested clip group, <use> on <g>, stroke-linecap="butt", radialGradient without r, T/S/A/1e+x path commands, transforms, colors, escapeXml
            val complexSvg = """
                <svg xmlns="http://www.w3.org/2000/svg" viewBox="2 3 24 24">
                    <defs>
                        <clipPath id="innerClip"><rect x="0" y="0" width="10" height="10" /></clipPath>
                        <clipPath id="outerClip">
                            <g clip-path="url(#innerClip)">
                                <path fill-rule="evenodd" d="M 0 0 L 10 0 L 10 10 Z" />
                            </g>
                        </clipPath>
                        <radialGradient id="rgNoR" cx="50%" cy="50%">
                            <stop offset="0" stop-color="#112233" />
                            <stop offset="1" stop-color="#445566" />
                        </radialGradient>
                        <g id="reusedGroup">
                            <path fill="url(#rgNoR)" stroke="#000000" stroke-linecap="butt" d="M 1e+1 2e+x L 4 4 T 8 8 S 10 10 12 12 A 5 5 0 0 1 16 16" />
                        </g>
                    </defs>
                    <g clip-path="url(#outerClip)">
                        <use href="#reusedGroup" x="1" y="2" />
                    </g>
                    <path fill="transparent" stroke="#123456" d="M 0 0 m , l , h , v , q , t , c , s , a , H 5 V 6 Q 1 2 3 4 C 1 2 3 4 5 6" />
                    <path fill="#112233" transform="matrix(1) translate() scale() rotate() skewX() skewY() unknownOp(1)" d="M 0 0 L 2 2" />
                </svg>
            """.trimIndent()
            val builtOut = GenericUiBuiltinSvgToVectorConverter.convert(complexSvg, "complex & <1> \"a\" 'b'.svg")
            expect(builtOut.vectorXml?.contains("<vector") == true).toBe(true)
            expect(builtOut.vectorXml?.contains("android:strokeLineCap=\"butt\"") == true).toBe(true)

            // estimatePathBounds with all commands including T, S, empty/no-points fallback, and malformed commands
            val estBounds = GenericUiBuiltinSvgToVectorConverter::class.java.getDeclaredMethod("estimatePathBounds", String::class.java)
                .apply { isAccessible = true }
            val bounds = estBounds.invoke(
                GenericUiBuiltinSvgToVectorConverter,
                "M 0 0 L 2 3 H 4 V 5 Q 1 2 6 7 T 8 9 C 1 2 3 4 10 11 S 12 13 14 15 A 2 2 0 0 1 16 17 m , l , h , v , q , t , c , s , a , ?"
            ) as DoubleArray
            expect(bounds.size).toBe(4)
            val emptyBounds = estBounds.invoke(GenericUiBuiltinSvgToVectorConverter, "") as DoubleArray
            expect(emptyBounds[2]).toBe(24.0)

            val escXml = GenericUiBuiltinSvgToVectorConverter::class.java.getDeclaredMethod("escapeXml", String::class.java)
                .apply { isAccessible = true }
            expect(escXml.invoke(GenericUiBuiltinSvgToVectorConverter, "a&b<c>\"d'")).toEqual("a&amp;b&lt;c&gt;&quot;d&apos;")
            expect(GenericUiBuiltinSvgToVectorConverter.svgColorToAndroidHex("transparent", 1f) == null).toBe(true)
            expect(GenericUiBuiltinSvgToVectorConverter.svgColorToAndroidHex("#123456", 1f)).toEqual("#FF123456")
            expect(GenericUiBuiltinSvgToVectorConverter.svgColorToAndroidHex("#12345", 1f) == null).toBe(true)
        } finally {
            tempDir.deleteRecursively()
        }
    }

    it("GenericUiPackageSwingJarTask covers workDir cleanup, mainClass fallback/corrupt JAR, module packaging collision suffix, and dependency resolution catches", timeoutMs = 60_000L) {
        val tempDir = Files.createTempDirectory("wave10_swingjar_").toFile()
        try {
            val projDir = File(tempDir, "proj").apply { mkdirs() }
            val buildDir = File(projDir, "build").apply { mkdirs() }
            val modDir = File(projDir, "submod").apply { mkdirs() }
            File(modDir, "build/classes/kotlin/jvm/main/com/w10").apply {
                mkdirs()
                File(this, "SubMod.class").writeBytes(byteArrayOf(0xCA.toByte(), 0xFE.toByte(), 0xBA.toByte(), 0xBE.toByte()))
            }

            val rootProj = ProjectBuilder.builder().withProjectDir(projDir).withName("w10swingroot").build()
            ProjectBuilder.builder().withProjectDir(modDir).withName("submod").withParent(rootProj).build()

            val task = rootProj.tasks.register("w10SwingJar", GenericUiPackageSwingJarTask::class.java).get().apply {
                swingEnabled.set(true)
                projectRootPath.set(projDir.absolutePath)
                baseName.set("w10swing")
                appName.set("W10 Swing")
                buildVariant.set("development")
                mainClass.set("com.w10.ConfiguredMain")
                outputDirectory.set(File(buildDir, "dist/swing"))
            }

            // Pre-create workDir so cleanup branch runs
            val workDir = File(buildDir, "intermediates/genericui_swing_jar/development").apply { mkdirs() }
            File(workDir, "stale.txt").writeText("stale")

            // Corrupt appClassesJar -> resolveEffectiveMainClass falls back to configured mainClass, and empty -> GeneratedSwingMain
            val corruptJar = File(tempDir, "corrupt.jar").apply { writeBytes(byteArrayOf(1, 2, 3)) }
            expect(task.resolveEffectiveMainClass(buildDir, corruptJar)).toEqual("com.w10.ConfiguredMain")
            task.mainClass.set("")
            expect(task.resolveEffectiveMainClass(buildDir, corruptJar)).toEqual("com.nexustools.genericui.generated.GeneratedSwingMain")

            // collectModuleJvmClassesJarsFromDir collision suffix (-1)
            val cls = GenericUiPackageSwingJarTask::class.java
            val pkgMod = cls.getDeclaredMethod("collectModuleJvmClassesJarsFromDir", File::class.java, String::class.java, File::class.java)
                .apply { isAccessible = true }
            val modJarsOut = File(tempDir, "mod-jars").apply { mkdirs() }
            val jars1 = pkgMod.invoke(task, modDir, ":submod", modJarsOut) as List<*>
            val jars2 = pkgMod.invoke(task, modDir, ":submod", modJarsOut) as List<*>
            expect((jars1.first() as File).isFile).toBe(true)
            expect((jars2.first() as File).isFile && (jars2.first() as File).name.contains("-1.jar")).toBe(true)

            // Execute packageSwingJar with an unreadable runtime JAR + valid runtime JAR
            val validRtJar = File(tempDir, "valid-rt.jar")
            val dummyClassBytes = byteArrayOf(0xCA.toByte(), 0xFE.toByte(), 0xBA.toByte(), 0xBE.toByte())
            JarOutputStream(validRtJar.outputStream().buffered()).use { jos ->
                for (entryName in listOf(
                    "com/w10/ConfiguredMain.class",
                    "com/nexustools/genericui/swing/SwingLauncher.class",
                    "com/nexustools/genericui/swing/SwingNativeFactory.class",
                    "com/nexustools/genericui/swing/SwingApplicationImpl.class",
                    "com/nexustools/genericui/swing/SwingWindowImpl.class",
                    "com/nexustools/genericui/core/GenericUI.class",
                    "com/nexustools/genericui/component/fragment/Fragment.class",
                    "kotlin/Unit.class"
                )) {
                    jos.putNextEntry(JarEntry(entryName))
                    jos.write(dummyClassBytes)
                    jos.closeEntry()
                }
            }
            val rtCfg = rootProj.configurations.create("jvmRuntimeClasspath")
            rootProj.dependencies.add(rtCfg.name, rootProj.files(validRtJar, corruptJar))
            // Also add an unresolvable external module coordinate to hit detachedConfiguration offline/catch path
            rootProj.dependencies.add(rtCfg.name, "com.w10.nonexistent:missing-art:9.9.9")

            File(buildDir, "classes/kotlin/jvm/main/com/w10/ConfiguredMain.class").apply {
                parentFile?.mkdirs()
                writeBytes(byteArrayOf(0xCA.toByte(), 0xFE.toByte(), 0xBA.toByte(), 0xBE.toByte()))
            }

            task.mainClass.set("com.w10.ConfiguredMain")
            task.packageSwingJar()
            expect(File(buildDir, "dist/swing/w10swing-development.jar").isFile).toBe(true)
        } finally {
            tempDir.deleteRecursively()
        }
    }
}
