package com.nexustools.genericui.plugin

import com.nexustools.genericui.plugin.spi.AndroidExtensionContribution
import com.nexustools.genericui.plugin.spi.AndroidManifestContribution
import com.nexustools.genericui.plugin.spi.AndroidReceiverContribution
import com.nexustools.genericui.plugin.spi.AndroidServiceContribution
import com.nexustools.genericui.plugin.spi.ExtensionBuildContext
import com.nexustools.genericui.plugin.spi.GenericUiExtensionContributor
import com.nexustools.genericui.plugin.spi.GenericUiExtensionContributorRegistry
import com.nexustools.knode.jest.dsl.JestSuite
import com.nexustools.knode.jest.dsl.JestSuiteNode
import com.nexustools.knode.jest.dsl.expect
import com.nexustools.knode.jest.dsl.jestSuite
import org.gradle.api.GradleException
import org.gradle.testfixtures.ProjectBuilder
import java.io.ByteArrayOutputStream
import java.io.File
import java.lang.reflect.InvocationTargetException
import java.nio.file.Files
import java.util.jar.JarEntry
import java.util.jar.JarOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import javax.tools.ToolProvider

private fun writeZipFile(target: File, entries: Map<String, ByteArray>) {
    target.parentFile?.mkdirs()
    ZipOutputStream(target.outputStream().buffered()).use { zos ->
        for ((name, data) in entries) {
            zos.putNextEntry(ZipEntry(name))
            zos.write(data)
            zos.closeEntry()
        }
    }
}

private fun compileJavaToJar(workDir: File, classFqcn: String, javaSource: String, jarFile: File) {
    val compiler = ToolProvider.getSystemJavaCompiler()
        ?: error("JDK compiler required for test")
    val srcDir = File(workDir, "src-${System.nanoTime()}").apply { mkdirs() }
    val clsDir = File(workDir, "cls-${System.nanoTime()}").apply { mkdirs() }
    val relJava = "${classFqcn.replace('.', '/')}.java"
    val javaFile = File(srcDir, relJava).apply {
        parentFile.mkdirs()
        writeText(javaSource)
    }
    val rc = compiler.run(null, null, null, "-d", clsDir.absolutePath, javaFile.absolutePath)
    if (rc != 0) error("Failed to compile $classFqcn")

    jarFile.parentFile?.mkdirs()
    JarOutputStream(jarFile.outputStream().buffered()).use { jos ->
        clsDir.walkTopDown().filter { it.isFile && it.extension == "class" }.forEach { cls ->
            val rel = cls.relativeTo(clsDir).invariantSeparatorsPath
            jos.putNextEntry(JarEntry(rel))
            cls.inputStream().buffered().use { it.copyTo(jos) }
            jos.closeEntry()
        }
    }
}

private fun invokePrivateTaskMethod(target: Any, name: String, vararg args: Any?): Any? {
    var cls: Class<*>? = target.javaClass
    var method: java.lang.reflect.Method? = null
    while (cls != null && method == null) {
        method = cls.declaredMethods.firstOrNull {
            it.name == name && it.parameterCount == args.size
        }
        cls = cls.superclass
    }
    if (method == null) {
        error("Missing method $name/${args.size} on ${target.javaClass.name}")
    }
    method.isAccessible = true
    return try {
        method.invoke(target, *args)
    } catch (ex: InvocationTargetException) {
        throw ex.targetException ?: ex
    }
}

@JestSuite
val wave5AndroidApkSvgManifestSuite: JestSuiteNode = jestSuite("Wave5 Android APK, SVG & Manifest Coverage") {

    it("GenericUiPackageAndroidApkTask covers AAR extraction, resource staging, manifest validation, R.java, JAR merge, and D8/build-tools", timeoutMs = 60_000L) {
        val tempDir = Files.createTempDirectory("wave5-apk-internals").toFile()
        try {
            val rootDir = File(tempDir, "app").apply { mkdirs() }
            val buildDir = File(rootDir, "build").apply { mkdirs() }
            val project = ProjectBuilder.builder().withProjectDir(rootDir).build()
            val task = project.tasks.register("packageApkInternals", GenericUiPackageAndroidApkTask::class.java).get().apply {
                projectRootPath.set(rootDir.absolutePath)
                enabledGenericUiModulePaths.set(listOf(":core"))
            }

            // 1. extractAars (valid AAR with libs/, res/, assets/, jni/, traversal guard, plus corrupt AAR)
            val classesJar = File(tempDir, "in-classes.jar")
            writeZipFile(classesJar, mapOf("com/dep/Dep.class" to byteArrayOf(0xCA.toByte(), 0xFE.toByte(), 0xBA.toByte(), 0xBE.toByte())))
            val libsJar = File(tempDir, "in-libs.jar")
            writeZipFile(libsJar, mapOf("com/dep/Lib.class" to byteArrayOf(0xCA.toByte(), 0xFE.toByte(), 0xBA.toByte(), 0xBE.toByte())))
            val materialAar = File(tempDir, "material-1.0.aar")
            writeZipFile(
                materialAar,
                mapOf(
                    "AndroidManifest.xml" to """<manifest package="com.google.android.material"/>""".toByteArray(),
                    "classes.jar" to classesJar.readBytes(),
                    "libs/extra.jar" to libsJar.readBytes(),
                    "res/values/values.xml" to """<resources><string name="mat_str">Hi</string></resources>""".toByteArray(),
                    "assets/mat.txt" to "mat".toByteArray(),
                    "jni/arm64-v8a/libmat.so" to ByteArray(16) { 1 },
                    "../../evil.txt" to "nope".toByteArray()
                )
            )
            val appcompatAar = File(tempDir, "appcompat-1.0.aar")
            writeZipFile(
                appcompatAar,
                mapOf(
                    "AndroidManifest.xml" to """<manifest package="androidx.appcompat"/>""".toByteArray(),
                    "res/drawable/abc_ic.png" to byteArrayOf(1, 2, 3)
                )
            )
            val corruptAar = File(tempDir, "corrupt.aar").apply { writeText("not-a-zip") }
            val aarsOutRoot = File(tempDir, "extracted-aars").apply { mkdirs() }
            @Suppress("UNCHECKED_CAST")
            val extractedAars = invokePrivateTaskMethod(
                task,
                "extractAars",
                listOf(materialAar, appcompatAar, corruptAar),
                aarsOutRoot
            ) as List<GenericUiPackageAndroidApkTask.ExtractedAar>
            expect(extractedAars.size).toBe(3)
            expect(extractedAars[0].packageName).toBe("com.google.android.material")
            expect(extractedAars[0].classesJars.size).toBe(2)
            expect(extractedAars[0].resDir != null).toBe(true)
            expect(extractedAars[0].assetsDir != null).toBe(true)
            expect(extractedAars[0].jniDir != null).toBe(true)

            // 2. stageAppResources (filters .svg/.scss, adds <?xml> header, deduplicates stems, rewrites Material/AppCompat themes, adds default icon.xml)
            File(rootDir, "src/androidMain/res/drawable/logo.png").apply { parentFile.mkdirs(); writeBytes(byteArrayOf(1)) }
            File(rootDir, "src/androidMain/res/drawable/logo.jpg").writeBytes(byteArrayOf(2))
            File(rootDir, "src/androidMain/res/drawable/ignored.svg").writeText("<svg/>")
            File(rootDir, "src/androidMain/res/values/strings.xml").apply {
                parentFile.mkdirs()
                writeText("""<resources><string name="app_name">Demo</string></resources>""")
            }
            File(rootDir, "src/androidMain/res/values/notes.txt").writeText("skip")
            File(rootDir, "src/androidMain/res/values/themes.xml").writeText(
                """<resources><style name="AppTheme" parent="@android:style/Theme.Material.Light.NoActionBar"><item name="genericui_dark_primary">#000</item></style></resources>"""
            )
            File(rootDir, "src/androidMain/res/unknown/ignored.bin").apply { parentFile.mkdirs(); writeBytes(byteArrayOf(0)) }

            val stagedRes = File(tempDir, "staged-res").apply { mkdirs() }
            invokePrivateTaskMethod(task, "stageAppResources", rootDir, null, null, stagedRes, extractedAars)
            expect(File(stagedRes, "drawable/icon.xml").isFile).toBe(true)
            expect(File(stagedRes, "drawable/ignored.svg").exists()).toBe(false)
            expect(File(stagedRes, "values/strings.xml").readText().startsWith("<?xml")).toBe(true)
            val rewrittenTheme = File(stagedRes, "values/themes.xml").readText()
            expect(rewrittenTheme.contains("Theme.MaterialComponents.Light.NoActionBar")).toBe(true)
            expect(rewrittenTheme.contains("colorPrimaryVariant")).toBe(true)

            // 3. validateManifestResourceReferences (valid & missing refs)
            val validManifest = File(tempDir, "ValidManifest.xml").apply {
                writeText("""<manifest><application android:icon="@drawable/icon" android:label="@string/app_name"><meta-data android:name="x" android:value="@string/mat_str"/></application></manifest>""")
            }
            invokePrivateTaskMethod(task, "validateManifestResourceReferences", validManifest, stagedRes, extractedAars)

            val invalidManifest = File(tempDir, "InvalidManifest.xml").apply {
                writeText("""<manifest><application android:icon="@drawable/does_not_exist" android:label="@string/missing_str"/></manifest>""")
            }
            var missingResErr: Throwable? = null
            try {
                invokePrivateTaskMethod(task, "validateManifestResourceReferences", invalidManifest, stagedRes, extractedAars)
            } catch (ex: GradleException) {
                missingResErr = ex
            }
            expect(missingResErr?.message?.contains("@drawable/does_not_exist") == true).toBe(true)

            // 4. collectAppClassesJar (empty throws, populated succeeds)
            val workDir = File(tempDir, "work").apply { mkdirs() }
            var emptyClassesErr: Throwable? = null
            try {
                invokePrivateTaskMethod(task, "collectAppClassesJar", buildDir, workDir)
            } catch (ex: GradleException) {
                emptyClassesErr = ex
            }
            expect(emptyClassesErr?.message?.contains("No compiled Android .class files") == true).toBe(true)

            File(buildDir, "classes/kotlin/android/main/com/example/App.class").apply {
                parentFile.mkdirs()
                writeBytes(byteArrayOf(0xCA.toByte(), 0xFE.toByte(), 0xBA.toByte(), 0xBE.toByte()))
            }
            val appJar = invokePrivateTaskMethod(task, "collectAppClassesJar", buildDir, workDir) as File
            expect(appJar.isFile && appJar.length() > 0L).toBe(true)

            // 5. compileRJavaToJar + buildMergedProgramJar
            val rJavaDir = File(tempDir, "r-java").apply {
                File(this, "com/example/R.java").apply {
                    parentFile.mkdirs()
                    writeText("package com.example;\npublic final class R { public static final class string { public static final int app_name = 1; } }\n")
                }
            }
            val rClassesDir = File(tempDir, "r-classes").apply { mkdirs() }
            val rJarFile = File(tempDir, "r-classes.jar")
            invokePrivateTaskMethod(task, "compileRJavaToJar", rJavaDir, rClassesDir, rJarFile, workDir)
            expect(rJarFile.isFile && rJarFile.length() > 0L).toBe(true)

            val mergedJar = File(tempDir, "merged.jar")
            invokePrivateTaskMethod(task, "buildMergedProgramJar", listOf(appJar, rJarFile, classesJar), mergedJar)
            expect(mergedJar.isFile && mergedJar.length() > 0L).toBe(true)

            // 6. verifyRequiredClassesInMergedJarAndDex missing class from JAR
            val reqManifest = File(tempDir, "ReqManifest.xml").apply {
                writeText("""<manifest package="com.example"><application android:name=".MissingApp"/></manifest>""")
            }
            var missingFromJarErr: GradleException? = null
            try {
                task.verifyRequiredClassesInMergedJarAndDex(reqManifest, "com.example", mergedJar, tempDir, false)
            } catch (ex: GradleException) {
                missingFromJarErr = ex
            }
            expect(missingFromJarErr?.message?.contains("missing from merged program classes") == true).toBe(true)

            // 7. resolveRuntimeJarsAndAars & resolveExistingOrSiblingArtifact
            val rtCfg = project.configurations.create("androidRuntimeClasspath")
            val depJar = File(tempDir, "dep.jar").apply { writeBytes(classesJar.readBytes()) }
            project.dependencies.add(rtCfg.name, project.files(depJar, materialAar))
            val rtPairObj = invokePrivateTaskMethod(task, "resolveRuntimeJarsAndAars", workDir, rootDir)
            @Suppress("UNCHECKED_CAST")
            val rtPair = rtPairObj as Pair<List<File>, List<File>>
            val rtJars = rtPair.first
            val rtAars = rtPair.second
            expect(rtJars.any { it.name == "dep.jar" }).toBe(true)
            expect(rtAars.any { it.name == "material-1.0.aar" }).toBe(true)

            val rtDirJar = File(tempDir, "mod/build/intermediates/runtime_library_classes_jar/androidMain/bundleAndroidMainClassesToRuntimeJar/classes.jar")
            val cmpDirJar = File(tempDir, "mod/build/intermediates/compile_library_classes_jar/androidMain/bundleAndroidMainClassesToCompileJar/classes.jar").apply {
                parentFile.mkdirs()
                writeBytes(classesJar.readBytes())
            }
            val sibling = invokePrivateTaskMethod(task, "resolveExistingOrSiblingArtifact", rtDirJar) as File?
            expect(sibling?.canonicalPath).toEqual(cmpDirJar.canonicalPath)

            // 8. runD8 using a compiled stub D8.jar in tempDir + missing classes.dex check
            val fakeD8Jar = File(tempDir, "d8.jar")
            compileJavaToJar(
                workDir,
                "com.android.tools.r8.D8",
                """
                package com.android.tools.r8;
                import java.io.File;
                import java.nio.file.Files;
                import java.util.List;
                public class D8 {
                    public static void main(String[] args) throws Exception {
                        if (args.length > 0 && args[0].startsWith("@")) {
                            List<String> lines = Files.readAllLines(new File(args[0].substring(1)).toPath());
                            for (int i = 0; i < lines.size() - 1; i++) {
                                if ("--output".equals(lines.get(i))) {
                                    File outDir = new File(lines.get(i + 1));
                                    outDir.mkdirs();
                                    if (!Boolean.getBoolean("wave5.skip.dex")) {
                                        Files.write(new File(outDir, "classes.dex").toPath(), new byte[]{0x64, 0x65, 0x78});
                                    }
                                }
                            }
                        }
                    }
                }
                """.trimIndent(),
                fakeD8Jar
            )
            val dexOut = File(tempDir, "dex-out").apply { mkdirs() }
            val fakeAndroidJar = File(tempDir, "android.jar").apply { writeBytes(byteArrayOf(1)) }
            invokePrivateTaskMethod(task, "runD8", fakeD8Jar, fakeAndroidJar, 24, true, mergedJar, dexOut, workDir)
            expect(File(dexOut, "classes.dex").isFile).toBe(true)

            // 9. resolveBuildTools missing build-tools / missing android.jar
            val badSdk = File(tempDir, "bad-sdk").apply { mkdirs() }
            var noBuildToolsErr: Throwable? = null
            try {
                invokePrivateTaskMethod(task, "resolveBuildTools", badSdk, 35)
            } catch (ex: GradleException) {
                noBuildToolsErr = ex
            }
            expect(noBuildToolsErr?.message?.contains("No complete Android SDK build-tools") == true).toBe(true)
        } finally {
            tempDir.deleteRecursively()
        }
    }

    it("GenericUiAndroidSvgConverter covers official Svg2Vector JAR execution, caching, preprocessing/postprocessing, and warning failures", timeoutMs = 60_000L) {
        val tempDir = Files.createTempDirectory("wave5-svg-converter").toFile()
        try {
            val workDir = File(tempDir, "work").apply { mkdirs() }
            val cacheDir = File(tempDir, "cache").apply { mkdirs() }
            val gradleHome = File(tempDir, "gradle-home").apply { mkdirs() }
            val sdkCommonJar = File(gradleHome, "caches/modules-2/files-2.1/com.android.tools/sdk-common/99.0.1/abc/sdk-common-99.0.1.jar")
            compileJavaToJar(
                workDir,
                "com.android.ide.common.vectordrawable.Svg2Vector",
                """
                package com.android.ide.common.vectordrawable;
                import java.io.OutputStream;
                import java.nio.charset.StandardCharsets;
                import java.nio.file.Files;
                import java.nio.file.Path;
                public class Svg2Vector {
                    public static String parseSvgToXml(Path svgFile, OutputStream out) throws Exception {
                        String in = Files.readString(svgFile, StandardCharsets.UTF_8);
                        if (in.contains("TRIGGER_WARN")) {
                            return "Line 1: unsupported pattern";
                        }
                        if (in.contains("TRIGGER_THROW")) {
                            throw new IllegalStateException("Boom from Svg2Vector");
                        }
                        if (in.contains("TRIGGER_EMPTY")) {
                            return "";
                        }
                        String vec = "<vector xmlns:android=\"http://schemas.android.com/apk/res/android\" " +
                            "android:width=\"216dp\" android:height=\"108dp\" " +
                            "android:viewportWidth=\"24\" android:viewportHeight=\"24\">" +
                            "<path android:fillColor=\"#000000\" android:strokeColor=\"none\" android:pathData=\"M0,0L24,24\"/>" +
                            "<path android:fillColor=\"transparent\" android:strokeColor=\"currentColor\" android:pathData=\"M24,0L0,24\"/>" +
                            "<gradient><item android:color=\"#000000\"/></gradient>" +
                            "</vector>";
                        out.write(vec.getBytes(StandardCharsets.UTF_8));
                        return "";
                    }
                }
                """.trimIndent(),
                sdkCommonJar
            )

            val svgInput = """
                <svg xmlns="http://www.w3.org/2000/svg" viewBox="0, 0, 24, 24" width="48dp" height="48dp" fill="none" stroke="currentColor">
                    <defs><title>Test</title></defs>
                    <path d="M1,1 L20,20" style="fill:currentColor;stroke:transparent;opacity:0.5"/>
                </svg>
            """.trimIndent()
            val svgFile = File(tempDir, "icon.svg").apply { writeText(svgInput) }

            val project = ProjectBuilder.builder().withProjectDir(tempDir).build()
            val res1 = GenericUiAndroidSvgConverter.convertSvgFile(
                svgFile = svgFile,
                sdkCommonVersion = "99.0.1",
                cacheDir = cacheDir,
                project = project,
                gradleUserHomeDir = gradleHome,
                allowNetworkDownload = false
            )
            expect(res1.usedOfficialTool).toBe(true)
            expect(res1.fellBackToRaster).toBe(false)
            val xml = res1.vectorXml ?: ""
            expect(xml.contains("108dp")).toBe(true)
            expect(xml.contains("54dp")).toBe(true)
            expect(xml.contains("#FF000000")).toBe(true)

            // Cache hit on second invocation
            val resCached = GenericUiAndroidSvgConverter.convertSvgFile(
                svgFile = svgFile,
                sdkCommonVersion = "99.0.1",
                cacheDir = cacheDir,
                classpathFiles = listOf(sdkCommonJar),
                allowNetworkDownload = false
            )
            expect(resCached.vectorXml).toBe(res1.vectorXml)

            // Warnings -> fallback & failOnWarnings=true
            val warnSvg = """<svg viewBox="0 0 24 24"><rect width="10" height="10"/><!-- TRIGGER_WARN --></svg>"""
            val warnRes = GenericUiAndroidSvgConverter.convertSvgText(
                svgText = warnSvg,
                sourceName = "warn.svg",
                sdkCommonVersion = "99.0.1",
                classpathFiles = listOf(sdkCommonJar),
                failOnWarnings = false
            )
            expect(warnRes.fellBackToRaster).toBe(true)

            var failWarnErr: GradleException? = null
            try {
                GenericUiAndroidSvgConverter.convertSvgText(
                    svgText = warnSvg,
                    sourceName = "warn.svg",
                    sdkCommonVersion = "99.0.1",
                    classpathFiles = listOf(sdkCommonJar),
                    failOnWarnings = true
                )
            } catch (ex: GradleException) {
                failWarnErr = ex
            }
            expect(failWarnErr).toBeNotNull()

            // Exception & empty output from Svg2Vector
            val throwRes = GenericUiAndroidSvgConverter.convertSvgText(
                svgText = """<svg viewBox="0 0 24 24"><!-- TRIGGER_THROW --></svg>""",
                sdkCommonVersion = "99.0.1",
                classpathFiles = listOf(sdkCommonJar)
            )
            expect(throwRes.fellBackToRaster).toBe(true)

            val emptyRes = GenericUiAndroidSvgConverter.convertSvgText(
                svgText = """<svg viewBox="0 0 24 24"><!-- TRIGGER_EMPTY --></svg>""",
                sdkCommonVersion = "99.0.1",
                classpathFiles = listOf(sdkCommonJar)
            )
            expect(emptyRes.fellBackToRaster).toBe(true)

            // Unsupported elements & preprocess/postprocess edge cases
            val unsupportedWarnings = GenericUiAndroidSvgConverter.detectUnsupportedSvgElements(
                """<svg><text>Hi</text><filter/><animate/></svg>"""
            )
            expect(unsupportedWarnings.size).toBe(3)
            expect(GenericUiAndroidSvgConverter.preprocessSvgForSvg2Vector("not-xml currentColor").contains("#000000")).toBe(true)
            expect(GenericUiAndroidSvgConverter.postprocessVectorDrawableXml("<notvector/>")).toBe("<notvector/>")
        } finally {
            tempDir.deleteRecursively()
        }
    }

    it("GenericUiBuiltinSvgToVectorConverter exercises all SVG path commands, arcs, CSS selectors, colors, units, and transforms", timeoutMs = 30_000L) {
        val svg = """
            <svg xmlns="http://www.w3.org/2000/svg" width="24pt" height="2in" viewBox="0 0 100 100">
                <style>
                    * { stroke-opacity: 90%; }
                    #hero { fill: #f0a8; }
                    .badge { stroke: rgba(255, 128, 0, 50%); }
                    path.accent { fill: #11223344; }
                </style>
                <g transform="translate(5, 5) scale(1.1, 1.2) rotate(15, 50, 50) skewX(5) skewY(5) matrix(1 0 0 1 0 0)">
                    <path id="hero" d="M 10 10 L 30 10 H 40 V 30 h -5 v -5 Q 35 40 25 40 q 5 5 10 0 T 50 50 t 5 5 C 60 55 65 60 70 60 c 2 2 4 4 6 0 S 85 70 90 70 s 2 5 5 5 A 15 10 30 1 1 80 90 a 0 5 0 0 0 -10 -5 a 5 5 0 0 1 -5 5 Z"/>
                    <path class="badge accent" d="m 2 2 l 4 4 h 2 v 2 Z" style="fill: rgb(10%, 20%, 30%); stroke-width: 1mm"/>
                    <rect x="1pc" y="1cm" width="1em" height="10%" rx="2" fill="rebeccapurple"/>
                </g>
            </svg>
        """.trimIndent()
        val res = GenericUiBuiltinSvgToVectorConverter.convert(svg, "complex.svg")
        expect(res.fellBackToRaster).toBe(false)
        val xml = res.vectorXml ?: ""
        expect(xml.contains("<vector")).toBe(true)
        expect(xml.contains("android:pathData=")).toBe(true)
        expect(GenericUiBuiltinSvgToVectorConverter.parseTransformAttribute("matrix(1 0 0 1 2 3)") != null).toBe(true)
        expect(GenericUiBuiltinSvgToVectorConverter.svgColorToAndroidHex("currentColor", 0.5f)).toBe("#80000000")
        expect(GenericUiBuiltinSvgToVectorConverter.svgColorToAndroidHex("crimson")).toBe("#FFDC143C")
    }

    it("GenericUiAndroidManifestXmlGenerator covers validation errors, SPI service merging, shortcuts, widgets, locales, backup rules, and FileProvider", timeoutMs = 30_000L) {
        val tempDir = Files.createTempDirectory("wave5-manifest-gen").toFile()
        try {
            val mainFrag = GenericUiDiscoveredFragment(
                packageName = "com.example.app",
                simpleName = "MainFragment",
                qualifiedName = "com.example.app.MainFragment",
                isMainFragment = true,
                targets = listOf(GenericUiVariantScope.ANDROID),
                label = "Home",
                hasNoArgConstructor = true
            )
            val dialogFrag = GenericUiDiscoveredFragment(
                packageName = "com.example.app",
                simpleName = "SettingsDialog",
                qualifiedName = "com.example.app.SettingsDialog",
                isMainFragment = false,
                targets = listOf(GenericUiVariantScope.ANDROID),
                dialog = true,
                exported = false
            )

            val customSvcContrib = object : GenericUiExtensionContributor {
                override val id: String = "wave5-svc-contrib"
                override val extensionModulePath: String = ":ext:wave5svc"
                override fun contributeAndroid(
                    context: ExtensionBuildContext,
                    fragment: GenericUiDiscoveredFragment?
                ): AndroidExtensionContribution = AndroidExtensionContribution(
                    manifestContribution = AndroidManifestContribution(
                        services = listOf(
                            AndroidServiceContribution(
                                className = "com.example.app.SyncService",
                                exported = true,
                                enabled = true,
                                foregroundServiceType = "dataSync",
                                permission = "android.permission.BIND_JOB_SERVICE",
                                process = ":sync",
                                stopWithTask = true,
                                isolatedProcess = false,
                                metaData = listOf(GenericUiAndroidMetaDataSpec("sync.meta", value = "1")),
                                properties = mapOf("sync.prop" to "true")
                            ),
                            AndroidServiceContribution(
                                className = "com.example.app.AddedSpiService",
                                exported = false,
                                enabled = true,
                                foregroundServiceType = "mediaPlayback"
                            )
                        ),
                        receivers = listOf(
                            AndroidReceiverContribution(
                                className = "com.example.app.SpiReceiver",
                                exported = false,
                                enabled = true,
                                permission = "com.example.PERM",
                                process = ":rcv",
                                metaData = listOf(GenericUiAndroidMetaDataSpec("rcv.meta", value = "yes"))
                            )
                        )
                    )
                )
            }
            GenericUiExtensionContributorRegistry.register(customSvcContrib)
            try {
                val model = GenericUiAndroidManifestModel(
                    minSdk = 26,
                    compileSdk = 35,
                    targetSdk = 35,
                    versionCode = null,
                    versionName = "v1.2.3-rc1",
                    androidTv = GenericUiAndroidTvConfig().apply { enabled = true },
                    androidAuto = GenericUiAndroidAutoConfig().apply {
                        enabled = true
                        mediaBrowserService = "com.example.app.SyncService"
                    },
                    locales = listOf("en-US", "fr-FR"),
                    backupRules = GenericUiAndroidBackupRulesConfig().apply {
                        include("sharedpref", ".")
                        exclude("file", "cache.db")
                        deviceTransferInclude("database", "main.db")
                    },
                    fileProvider = GenericUiAndroidFileProviderConfig().apply {
                        enabled = true
                        authorities = "\${applicationId}.fileprovider"
                    },
                    shortcuts = GenericUiAndroidShortcutsConfig().apply {
                        shortcut("open_url", "Open Web", longLabel = "Open Web Page", icon = "@drawable/ic_web", urlOrAction = "https://example.com/app", targetFragment = "MainFragment")
                        shortcut("open_url", "Duplicate", urlOrAction = "com.example.ACTION_VIEW")
                        shortcut("open_rel", "@string/rel_lbl", urlOrAction = "/settings", targetFragment = "com.example.app.SettingsDialog")
                    },
                    widgets = listOf(
                        GenericUiAndroidWidgetSpec("com.example.WidgetProvider").apply {
                            previewImage = "@drawable/preview"
                            initialLayout = "@layout/widget"
                            descriptionRes = "@string/widget_desc"
                        },
                        GenericUiAndroidWidgetSpec("org.other.WidgetProvider")
                    ),
                    services = listOf(
                        GenericUiAndroidServiceSpec("com.example.app.SyncService").apply {
                            exported = false
                            enabled = false
                        }
                    ),
                    manifestAttributes = mapOf("tools:ignore" to "MissingApplicationIcon")
                )

                val out = GenericUiAndroidManifestXmlGenerator.generate(
                    appId = "com.example.app",
                    appName = "Wave5App",
                    appVersion = "1.2.3",
                    model = model,
                    fragments = listOf(mainFrag, dialogFrag),
                    enabledExtensionModulePaths = listOf(":ext:wave5svc"),
                    projectRootDir = tempDir
                )
                expect(out.manifestXml.contains("xmlns:tools=\"http://schemas.android.com/tools\"")).toBe(true)
                expect(out.manifestXml.contains("android.media.browse.MediaBrowserService")).toBe(true)
                expect(out.manifestXml.contains("AddedSpiService")).toBe(true)
                expect(out.manifestXml.contains("SpiReceiver")).toBe(true)
                expect(out.manifestXml.contains("@style/Theme.GenericUI.Dialog")).toBe(true)
                expect(out.generatedResFiles.containsKey("xml/shortcuts.xml")).toBe(true)
                expect(out.generatedResFiles.containsKey("xml/locales_config.xml")).toBe(true)
                expect(out.generatedResFiles.containsKey("xml/backup_rules.xml")).toBe(true)
                expect(out.generatedResFiles.containsKey("xml/data_extraction_rules.xml")).toBe(true)
                expect(out.generatedResFiles.containsKey("xml/file_paths.xml")).toBe(true)
                expect(out.generatedResFiles.keys.any { it.startsWith("xml/widget") }).toBe(true)
            } finally {
                GenericUiExtensionContributorRegistry.unregister(customSvcContrib)
            }

            // Validation error branches
            val invalidModels = listOf(
                GenericUiAndroidManifestModel(minSdk = 0),
                GenericUiAndroidManifestModel(versionCode = 0),
                GenericUiAndroidManifestModel(providers = listOf(GenericUiAndroidProviderSpec("P").apply { authorities = "" })),
                GenericUiAndroidManifestModel(fileProvider = GenericUiAndroidFileProviderConfig().apply { enabled = true; authorities = "" }),
                GenericUiAndroidManifestModel(widgets = listOf(GenericUiAndroidWidgetSpec("W").apply { minWidthDp = 0 })),
                GenericUiAndroidManifestModel(activityDefaults = GenericUiAndroidActivityDefaultsSpec().apply { launchMode = "bogus" }),
                GenericUiAndroidManifestModel(activityDefaults = GenericUiAndroidActivityDefaultsSpec().apply { windowSoftInputMode = "stateHidden|" }),
                GenericUiAndroidManifestModel(activityDefaults = GenericUiAndroidActivityDefaultsSpec().apply { windowSoftInputMode = "stateHidden|stateVisible" }),
                GenericUiAndroidManifestModel(activityDefaults = GenericUiAndroidActivityDefaultsSpec().apply { maxRecents = 0 })
            )
            for (badModel in invalidModels) {
                var err: GradleException? = null
                try {
                    GenericUiAndroidManifestXmlGenerator.validate(badModel, "1.0.0")
                } catch (ex: GradleException) {
                    err = ex
                }
                expect(err).toBeNotNull()
            }

            val illegalDialogFrag = mainFrag.copy(hasIllegalMainDialogFlag = true)
            var dialogErr: GradleException? = null
            try {
                GenericUiAndroidManifestXmlGenerator.generate("com.a.b", "App", "1.0", GenericUiAndroidManifestModel(), listOf(illegalDialogFrag))
            } catch (ex: GradleException) {
                dialogErr = ex
            }
            expect(dialogErr?.message?.contains("hasIllegalMainDialogFlag") == true || dialogErr?.message?.contains("dialog") == true).toBe(true)
        } finally {
            tempDir.deleteRecursively()
        }
    }
}
