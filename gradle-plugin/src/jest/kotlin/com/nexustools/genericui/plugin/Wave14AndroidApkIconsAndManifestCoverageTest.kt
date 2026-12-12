package com.nexustools.genericui.plugin

import com.nexustools.knode.jest.dsl.JestSuite
import com.nexustools.knode.jest.dsl.JestSuiteNode
import com.nexustools.knode.jest.dsl.expect
import com.nexustools.knode.jest.dsl.jestSuite
import org.gradle.api.GradleException
import org.gradle.testfixtures.ProjectBuilder
import java.awt.Color
import java.awt.image.BufferedImage
import java.io.ByteArrayOutputStream
import java.io.DataOutputStream
import java.io.File
import java.lang.reflect.InvocationTargetException
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.file.Files
import java.util.jar.JarEntry
import java.util.jar.JarOutputStream
import java.util.zip.CRC32
import java.util.zip.ZipEntry
import java.util.zip.ZipFile
import java.util.zip.ZipOutputStream
import javax.imageio.ImageIO
import javax.tools.ToolProvider

private fun w14AndUnwrap(block: () -> Unit): Throwable? = try {
    block()
    null
} catch (ex: InvocationTargetException) {
    ex.targetException ?: ex
} catch (ex: Throwable) {
    ex
}

private fun w14MakePngBytes(w: Int, h: Int): ByteArray {
    val img = BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB)
    val g = img.createGraphics()
    g.color = Color(0x22, 0x88, 0xEE, 255)
    g.fillRect(0, 0, w, h)
    g.dispose()
    val baos = ByteArrayOutputStream()
    ImageIO.write(img, "PNG", baos)
    return baos.toByteArray()
}

private fun w14ClassBytes(fqcn: String): ByteArray {
    val internalName = fqcn.replace('.', '/')
    val baos = ByteArrayOutputStream()
    val dos = DataOutputStream(baos)
    dos.writeInt(0xCAFEBABE.toInt())
    dos.writeShort(0)
    dos.writeShort(52)
    dos.writeShort(5)
    dos.writeByte(7); dos.writeShort(2)
    dos.writeByte(1); dos.writeUTF(internalName)
    dos.writeByte(7); dos.writeShort(4)
    dos.writeByte(1); dos.writeUTF("java/lang/Object")
    dos.writeShort(0x0021)
    dos.writeShort(1)
    dos.writeShort(3)
    dos.writeShort(0)
    dos.writeShort(0)
    dos.writeShort(0)
    dos.writeShort(0)
    dos.flush()
    return baos.toByteArray()
}

private fun w14BuildIcoWith24BppDib(w: Int, h: Int): ByteArray {
    val headerSize = 40
    val xorRowStride = ((w * 3 + 3) / 4) * 4
    val andRowStride = ((w + 31) / 32) * 4
    val payloadSize = headerSize + xorRowStride * h + andRowStride * h
    val dib = ByteBuffer.allocate(payloadSize).order(ByteOrder.LITTLE_ENDIAN)
    dib.putInt(headerSize)
    dib.putInt(w)
    dib.putInt(h * 2)
    dib.putShort(1)
    dib.putShort(24)
    dib.putInt(0)
    dib.putInt(xorRowStride * h + andRowStride * h)
    dib.putInt(0); dib.putInt(0); dib.putInt(0); dib.putInt(0)
    val xorStart = headerSize
    for (row in 0 until h) {
        for (x in 0 until w) {
            val off = xorStart + row * xorRowStride + x * 3
            dib.put(off, 0x10)
            dib.put(off + 1, 0x80.toByte())
            dib.put(off + 2, 0xF0.toByte())
        }
    }
    val andStart = xorStart + xorRowStride * h
    // Mask bit 0 on pixel (0, h-1) -> transparent
    dib.put(andStart, 0x80.toByte())
    val dibBytes = dib.array()
    val dataOff = 6 + 16
    val ico = ByteBuffer.allocate(dataOff + dibBytes.size).order(ByteOrder.LITTLE_ENDIAN)
    ico.putShort(0); ico.putShort(1); ico.putShort(1)
    ico.put(w.toByte()); ico.put(h.toByte()); ico.put(0); ico.put(0)
    ico.putShort(1); ico.putShort(24); ico.putInt(dibBytes.size); ico.putInt(dataOff)
    ico.put(dibBytes)
    return ico.array()
}

private fun w14BuildMultiIcoEntries(count: Int): ByteArray {
    val png = w14MakePngBytes(16, 16)
    val dataOff = 6 + count * 16
    val buf = ByteBuffer.allocate(dataOff + png.size).order(ByteOrder.LITTLE_ENDIAN)
    buf.putShort(0); buf.putShort(1); buf.putShort(count.toShort())
    for (i in 0 until count) {
        buf.put(16); buf.put(16); buf.put(0); buf.put(0)
        buf.putShort(1); buf.putShort(32); buf.putInt(png.size); buf.putInt(dataOff)
    }
    buf.put(png)
    return buf.array()
}

private fun w14BuildFakeIcns(vararg chunks: Pair<String, ByteArray>): ByteArray {
    val body = ByteArrayOutputStream()
    for ((tag, payload) in chunks) {
        body.write(tag.toByteArray(Charsets.US_ASCII).copyOf(4))
        body.write(ByteBuffer.allocate(4).order(ByteOrder.BIG_ENDIAN).putInt(8 + payload.size).array())
        body.write(payload)
    }
    val out = ByteArrayOutputStream()
    out.write("icns".toByteArray(Charsets.US_ASCII))
    out.write(ByteBuffer.allocate(4).order(ByteOrder.BIG_ENDIAN).putInt(8 + body.size()).array())
    out.write(body.toByteArray())
    return out.toByteArray()
}

private fun w14CreateManifestMergerFakeJar(tempDir: File, jarOut: File, mode: String): Boolean {
    val compiler = ToolProvider.getSystemJavaCompiler() ?: return false
    val srcRoot = File(tempDir, "mm-src-$mode").apply { mkdirs() }
    val clsRoot = File(tempDir, "mm-cls-$mode").apply { mkdirs() }

    val iLoggerFile = File(srcRoot, "com/android/utils/ILogger.java").apply {
        parentFile?.mkdirs()
        writeText(
            """
            package com.android.utils;
            public interface ILogger {
                void error(Throwable t, String msgFormat, Object... args);
                void warning(String msgFormat, Object... args);
                void info(String msgFormat, Object... args);
                void verbose(String msgFormat, Object... args);
            }
            """.trimIndent(),
            Charsets.UTF_8
        )
    }

    val sysPropFile = File(srcRoot, "com/android/manifmerger/ManifestSystemProperty.java").apply {
        parentFile?.mkdirs()
        writeText(
            """
            package com.android.manifmerger;
            public class ManifestSystemProperty {
                public enum UsesSdk {
                    MIN_SDK_VERSION,
                    TARGET_SDK_VERSION
                }
            }
            """.trimIndent(),
            Charsets.UTF_8
        )
    }

    val xmlDocFile = File(srcRoot, "com/android/manifmerger/XmlDocument.java").apply {
        parentFile?.mkdirs()
        writeText(
            """
            package com.android.manifmerger;
            public class XmlDocument {
                private final String text;
                public XmlDocument(String text) { this.text = text; }
                public String prettyPrint() { return text; }
            }
            """.trimIndent(),
            Charsets.UTF_8
        )
    }

    val reportFile = File(srcRoot, "com/android/manifmerger/MergingReport.java").apply {
        parentFile?.mkdirs()
        writeText(
            """
            package com.android.manifmerger;
            import com.android.utils.ILogger;
            import java.util.*;
            public class MergingReport {
                public enum MergedManifestKind { MERGED }
                public static class Result {
                    private final boolean error;
                    public Result(boolean error) { this.error = error; }
                    public boolean isError() { return error; }
                }
                public static class Record {
                    private final String sev;
                    private final String msg;
                    public Record(String sev, String msg) { this.sev = sev; this.msg = msg; }
                    public String getSeverity() { return sev; }
                    public String getMessage() { return msg; }
                    @Override public String toString() { return sev + ": " + msg; }
                }
                private final String mode;
                private final String mergedXml;
                public MergingReport(String mode, String mergedXml) {
                    this.mode = mode;
                    this.mergedXml = mergedXml;
                }
                public void log(ILogger logger) {
                    logger.info("merging info %s", "arg1");
                    logger.warning("merging warning %d", 1);
                    logger.verbose("merging verbose");
                    if ("error".equals(mode)) {
                        logger.error(new RuntimeException("boom"), "merge failed %s", "here");
                    }
                }
                public Result getResult() { return new Result("error".equals(mode)); }
                public String getReportString() { return "error".equals(mode) ? "Report failure details" : ""; }
                public List<Record> getLoggingRecords() {
                    if ("error".equals(mode)) {
                        return Arrays.asList(new Record("WARNING", "warn"), new Record("ERROR", "fatal conflict"));
                    }
                    return Collections.emptyList();
                }
                public Object getMergedDocument(MergedManifestKind kind) {
                    if ("xml_doc_fallback".equals(mode)) return null;
                    if ("empty".equals(mode)) return null;
                    return new XmlDocument(mergedXml);
                }
                public Object getMergedXmlDocument(MergedManifestKind kind) {
                    if ("xml_doc_fallback".equals(mode)) return mergedXml;
                    return null;
                }
            }
            """.trimIndent(),
            Charsets.UTF_8
        )
    }

    val mergerFile = File(srcRoot, "com/android/manifmerger/ManifestMerger2.java").apply {
        parentFile?.mkdirs()
        writeText(
            """
            package com.android.manifmerger;
            import com.android.utils.ILogger;
            import java.io.*;
            import java.nio.charset.StandardCharsets;
            import java.nio.file.Files;
            import java.util.*;
            public class ManifestMerger2 {
                public enum MergeType { APPLICATION }
                public static class Invoker {
                    public enum Feature {
                        REMOVE_TOOLS_DECLARATIONS,
                        SUPPRESS_MANIFEST_PACKAGE_WARNING
                    }
                    private final File baseFile;
                    private final List<File> overlays = new ArrayList<>();
                    private final List<File> libs = new ArrayList<>();
                    private final Map<String, Object> placeholders = new LinkedHashMap<>();
                    private final String mode;
                    public Invoker(File baseFile, String mode) {
                        this.baseFile = baseFile;
                        this.mode = mode;
                    }
                    public Invoker addFlavorAndBuildTypeManifests(File... files) {
                        Collections.addAll(overlays, files);
                        return this;
                    }
                    public Invoker addLibraryManifest(String name, File file) {
                        libs.add(file);
                        return this;
                    }
                    public Invoker setPlaceHolderValues(Map<String, ?> map) {
                        placeholders.putAll(map);
                        return this;
                    }
                    public Invoker setOverride(ManifestSystemProperty.UsesSdk prop, String val) { return this; }
                    public Invoker withFeatures(Feature... features) { return this; }
                    public MergingReport merge() throws Exception {
                        if ("throw_runtime".equals(mode)) {
                            throw new IllegalStateException("unexpected merger crash");
                        }
                        String base = new String(Files.readAllBytes(baseFile.toPath()), StandardCharsets.UTF_8);
                        return new MergingReport(mode, base + "<!-- merged overlays=" + overlays.size() + " libs=" + libs.size() + " -->");
                    }
                }
                public static Invoker newMerger(File base, ILogger logger, MergeType type) {
                    return new Invoker(base, "$mode");
                }
            }
            """.trimIndent(),
            Charsets.UTF_8
        )
    }

    val rc = compiler.run(
        null,
        null,
        null,
        "-d",
        clsRoot.absolutePath,
        iLoggerFile.absolutePath,
        sysPropFile.absolutePath,
        xmlDocFile.absolutePath,
        reportFile.absolutePath,
        mergerFile.absolutePath
    )
    if (rc != 0) return false

    jarOut.parentFile?.mkdirs()
    JarOutputStream(jarOut.outputStream().buffered()).use { jos ->
        clsRoot.walkTopDown().filter { it.isFile && it.extension == "class" }.forEach { f ->
            val rel = f.relativeTo(clsRoot).invariantSeparatorsPath
            jos.putNextEntry(JarEntry(rel))
            jos.write(f.readBytes())
            jos.closeEntry()
        }
    }
    return true
}

@JestSuite
val wave14AndroidApkIconsAndManifestSuite: JestSuiteNode = jestSuite(
    "Wave14 Android APK, Icons, SVG, WidgetSpec, Manifest & Merger Coverage"
) {
    it("GenericUiAndroidWidgetSpec covers equals, hashCode, and copySpec across all properties") {
        val a = GenericUiAndroidWidgetSpec("com.example.MyWidget").apply {
            minWidthDp = 250
            minHeightDp = 120
            updatePeriodMillis = 3600000
            previewImage = "@drawable/widget_preview"
            initialLayout = "@layout/widget_layout"
            resizeMode = "horizontal"
            widgetCategory = "keyguard"
            descriptionRes = "@string/widget_desc"
        }
        val b = a.copySpec()
        expect(a == a).toBe(true)
        expect(a.equals(null)).toBe(false)
        expect(a.equals("not-a-widget")).toBe(false)
        expect(a == b).toBe(true)
        expect(a.hashCode()).toBe(b.hashCode())

        val diffProvider = GenericUiAndroidWidgetSpec("com.example.OtherWidget")
        expect(a == diffProvider).toBe(false)

        val diffW = a.copySpec().apply { minWidthDp = 300 }
        val diffH = a.copySpec().apply { minHeightDp = 200 }
        val diffUpdate = a.copySpec().apply { updatePeriodMillis = 0 }
        val diffPreview = a.copySpec().apply { previewImage = null }
        val diffLayout = a.copySpec().apply { initialLayout = null }
        val diffResize = a.copySpec().apply { resizeMode = "none" }
        val diffCat = a.copySpec().apply { widgetCategory = "home_screen" }
        val diffDesc = a.copySpec().apply { descriptionRes = null }
        expect(a == diffW).toBe(false)
        expect(a == diffH).toBe(false)
        expect(a == diffUpdate).toBe(false)
        expect(a == diffPreview).toBe(false)
        expect(a == diffLayout).toBe(false)
        expect(a == diffResize).toBe(false)
        expect(a == diffCat).toBe(false)
        expect(a == diffDesc).toBe(false)
    }

    it("GenericUiGenerateAndroidManifestTask covers disabled flag, default paths, custom dirs, variants, overlays, and companion generateManifestXml") {
        val tempDir = Files.createTempDirectory("w14_manifest_task_").toFile()
        try {
            val projDir = File(tempDir, "proj").apply { mkdirs() }
            val proj = ProjectBuilder.builder().withProjectDir(projDir).withName("w14ManifestProj").build()

            // 1. androidEnabled = false with outputDirectory only (no outputManifestFile, no outputResDirectory)
            val tDisabled = proj.tasks.register("w14MfDisabled", GenericUiGenerateAndroidManifestTask::class.java).get()
            val outDir1 = File(tempDir, "out-disabled")
            tDisabled.androidEnabled.set(false)
            tDisabled.outputDirectory.set(outDir1)
            tDisabled.generate()
            expect(File(outDir1, "res").isDirectory).toBe(true)

            // 2. Default paths (neither outputManifestFile nor outputDirectory set), blank properties, stale variants dir cleanup
            val tDefault = proj.tasks.register("w14MfDefault", GenericUiGenerateAndroidManifestTask::class.java).get()
            val staleVariants = File(proj.layout.buildDirectory.asFile.get(), "generated/genericui/android-manifest/variants/old").apply {
                mkdirs()
                File(this, "stale.txt").writeText("old")
            }
            tDefault.appId.set("  ")
            tDefault.appName.set("  ")
            tDefault.appVersion.set("  ")
            tDefault.packageName.set("  ")
            tDefault.manifestMergerVersion.set("  ")
            tDefault.generate()
            val defaultMf = File(proj.layout.buildDirectory.asFile.get(), "generated/genericui/android-manifest/AndroidManifest.xml")
            expect(defaultMf.isFile).toBe(true)
            expect(defaultMf.readText().contains("com.nexustools.genericui.app")).toBe(true)
            expect(staleVariants.exists()).toBe(false)

            // 3. sourceDirectories, manifestModelJson with variantOverrides, auto src/androidMain + src/androidDev overlay
            val customSrc = File(projDir, "custom-src").apply { mkdirs() }
            File(customSrc, "MainFrag.kt").writeText(
                """
                package com.w14.app
                import com.nexustools.genericui.annotation.MainFragment
                @MainFragment
                class MainFrag
                """.trimIndent(),
                Charsets.UTF_8
            )
            File(projDir, "src/androidMain/AndroidManifest.xml").apply {
                parentFile?.mkdirs()
                writeText("""<manifest xmlns:android="http://schemas.android.com/apk/res/android"><application/></manifest>""")
            }
            File(projDir, "src/androidDev/AndroidManifest.xml").apply {
                parentFile?.mkdirs()
                writeText("""<manifest xmlns:android="http://schemas.android.com/apk/res/android"><application/></manifest>""")
            }

            val model = GenericUiAndroidManifestModel(
                minSdk = 24,
                targetSdk = 35,
                variantOverrides = linkedMapOf(
                    "dev" to GenericUiAndroidVariantManifestModel(
                        variantName = "dev",
                        applicationIdSuffix = ".dev",
                        versionNameSuffix = "-dev",
                        manifest = GenericUiAndroidManifestModel(minSdk = 24, targetSdk = 35)
                    )
                )
            )
            val modelJson = GenericUiAndroidManifestModelSerializer.toJson(model)
            val outDir3 = File(tempDir, "out-variants").apply {
                File(this, "variants/stale").mkdirs()
            }
            val tVariant = proj.tasks.register("w14MfVariants", GenericUiGenerateAndroidManifestTask::class.java).get()
            tVariant.projectRootPath.set(projDir.absolutePath)
            tVariant.sourceDirectories.set(listOf(customSrc.absolutePath, File(projDir, "missing-src").absolutePath))
            tVariant.outputDirectory.set(outDir3)
            tVariant.appId.set("com.w14.app")
            tVariant.appName.set("W14App")
            tVariant.appVersion.set("1.2.3")
            tVariant.gitHash.set("abc1234")
            tVariant.manifestModelJson.set(modelJson)
            // Note: without AGP merger jars on disk, overlay merge throws GradleException unless merger jar exists;
            // test missing configured overlay throwing GradleException first:
            tVariant.overlayManifestPaths.set(listOf("does-not-exist.xml"))
            val missingOverlayErr = w14AndUnwrap { tVariant.generate() }
            expect(missingOverlayErr is GradleException).toBe(true)

            // Verify companion generateManifestXml directly
            val directXml = GenericUiGenerateAndroidManifestTask.generateManifestXml(
                appId = "com.w14.direct",
                appName = "W14Direct",
                manifestConfig = GenericUiAndroidManifestConfig(),
                services = emptyList(),
                fragments = emptyList()
            )
            expect(directXml.contains("com.w14.direct")).toBe(true)

            // Verify collectOverlayManifestFiles & collectVariantOverlayFiles with blank & existing relative/absolute paths
            val taskCls = GenericUiGenerateAndroidManifestTask::class.java
            val collectOverlays = taskCls.getDeclaredMethod("collectOverlayManifestFiles", File::class.java, List::class.java)
                .apply { isAccessible = true }
            val absOverlay = File(tempDir, "abs-overlay.xml").apply { writeText("<manifest/>") }
            tVariant.overlayManifestPaths.set(listOf("   ", absOverlay.absolutePath))
            val foundOverlays = collectOverlays.invoke(tVariant, projDir, listOf("src/androidMain/AndroidManifest.xml")) as List<*>
            expect(foundOverlays.size).toBe(2)

            val collectVarOverlays = taskCls.getDeclaredMethod(
                "collectVariantOverlayFiles",
                File::class.java,
                String::class.java,
                List::class.java
            ).apply { isAccessible = true }
            val varOverlays = collectVarOverlays.invoke(tVariant, projDir, "dev", emptyList<String>()) as List<*>
            expect(varOverlays.size).toBe(3)
        } finally {
            tempDir.deleteRecursively()
        }
    }

    it("GenericUiAndroidManifestMergerRunner covers detached repo resolution, uses-sdk sanitization, isolated merger execution, error reports, and cache lookup") {
        val tempDir = Files.createTempDirectory("w14_merger_").toFile()
        try {
            val baseManifest = File(tempDir, "base.xml").apply {
                writeText(
                    """
                    <?xml version="1.0" encoding="utf-8"?>
                    <manifest xmlns:android="http://schemas.android.com/apk/res/android" package="com.w14.app">
                        <uses-sdk android:minSdkVersion="24" android:targetSdkVersion="35" />
                        <uses-sdk android:custom="1" />
                        <application android:label="${'$'}{appLabel}" />
                    </manifest>
                    """.trimIndent(),
                    Charsets.UTF_8
                )
            }
            val overlayManifest = File(tempDir, "overlay.xml").apply {
                writeText("""<manifest xmlns:android="http://schemas.android.com/apk/res/android"><application/></manifest>""")
            }

            // 1. No existing overlays/libraries -> expands placeholders directly
            val expanded = GenericUiAndroidManifestMergerRunner.merge(
                baseManifestFile = baseManifest,
                overlayFiles = listOf(File(tempDir, "nonexistent.xml")),
                placeholders = mapOf("appLabel" to "HelloW14")
            )
            expect(expanded.contains("HelloW14")).toBe(true)

            // 2. Missing merger jars in empty gradle home throws GradleException
            val emptyGh = File(tempDir, "empty-gh").apply { mkdirs() }
            val emptyProj = ProjectBuilder.builder()
                .withProjectDir(File(tempDir, "empty-proj").apply { mkdirs() })
                .withGradleUserHomeDir(emptyGh)
                .build()
            val origUserHome = System.getProperty("user.home")
            val missingMergerErr = try {
                System.setProperty("user.home", emptyGh.absolutePath)
                w14AndUnwrap {
                    GenericUiAndroidManifestMergerRunner.resolveMergerJars(emptyProj, "99.99.99")
                }
            } finally {
                if (origUserHome != null) System.setProperty("user.home", origUserHome)
            }
            expect(missingMergerErr is GradleException).toBe(true)

            // 3. resolveFromGradleCaches with version sorting, preferSuffix, avoidSuffix, and missing jars
            val ghDir = File(tempDir, "gh-cache").apply { mkdirs() }
            val files21 = File(ghDir, "caches/modules-2/files-2.1").apply { mkdirs() }
            fun putCachedJar(group: String, artifact: String, version: String, fileName: String) {
                val dir = File(files21, "$group/$artifact/$version/hash123").apply { mkdirs() }
                File(dir, fileName).writeBytes(byteArrayOf(0x50, 0x4B, 0x05, 0x06) + ByteArray(18))
            }
            putCachedJar("com.android.tools.build", "manifest-merger", "32.1.1-alpha", "manifest-merger-sources.jar")
            putCachedJar("com.android.tools.build", "manifest-merger", "32.1.1-alpha", "manifest-merger-32.1.1-alpha.jar")
            putCachedJar("com.android.tools.build", "manifest-merger", "32.1.2", "manifest-merger-32.1.2.jar")
            putCachedJar("com.google.guava", "guava", "33.0.0", "guava-33.0.0-android.jar")
            putCachedJar("com.google.guava", "guava", "33.0.0", "guava-33.0.0-jre.jar")
            putCachedJar("com.google.code.gson", "gson", "2.11.0", "gson-2.11.0-all.jar")
            putCachedJar("com.google.code.gson", "gson", "2.11.0", "gson-2.11.0.jar")
            val cacheProj = ProjectBuilder.builder()
                .withProjectDir(File(tempDir, "cache-proj").apply { mkdirs() })
                .withGradleUserHomeDir(ghDir)
                .build()
            val cachedJars = GenericUiAndroidManifestMergerRunner.resolveMergerJars(cacheProj, "32.1.1-alpha")
            expect(cachedJars.any { it.name == "manifest-merger-32.1.1-alpha.jar" }).toBe(true)
            expect(cachedJars.any { it.name == "guava-33.0.0-jre.jar" }).toBe(true)
            expect(cachedJars.any { it.name == "gson-2.11.0.jar" }).toBe(true)

            // 4. resolveMergerJars via detachedConfiguration with local Maven repository + merge() using fake ManifestMerger2
            val repoDir = File(tempDir, "mm-maven").apply { mkdirs() }
            val mmVerDir = File(repoDir, "com/android/tools/build/manifest-merger/98.1.0").apply { mkdirs() }
            val fakeOkJar = File(mmVerDir, "manifest-merger-98.1.0.jar")
            if (w14CreateManifestMergerFakeJar(tempDir, fakeOkJar, "ok")) {
                File(mmVerDir, "manifest-merger-98.1.0.pom").writeText(
                    """
                    <project xmlns="http://maven.apache.org/POM/4.0.0">
                      <modelVersion>4.0.0</modelVersion>
                      <groupId>com.android.tools.build</groupId>
                      <artifactId>manifest-merger</artifactId>
                      <version>98.1.0</version>
                    </project>
                    """.trimIndent(),
                    Charsets.UTF_8
                )
                val mavenProj = ProjectBuilder.builder()
                    .withProjectDir(File(tempDir, "mm-proj").apply { mkdirs() })
                    .build()
                mavenProj.repositories.maven { url = repoDir.toURI() }

                val resolved = GenericUiAndroidManifestMergerRunner.resolveMergerJars(mavenProj, "98.1.0")
                expect(resolved.any { it.name.contains("manifest-merger") }).toBe(true)

                val merged = GenericUiAndroidManifestMergerRunner.merge(
                    baseManifestFile = baseManifest,
                    overlayFiles = listOf(overlayManifest),
                    libraryManifestFiles = listOf("libA" to overlayManifest),
                    placeholders = mapOf("appLabel" to "MergedApp"),
                    mergerVersion = "98.1.0",
                    minSdk = 24,
                    targetSdk = 35,
                    project = mavenProj,
                    logger = mavenProj.logger
                )
                expect(merged.contains("MergedApp")).toBe(true)
                expect(merged.contains("merged overlays=1 libs=1")).toBe(true)

                // Exercise error, empty, xml_doc_fallback, and throw_runtime modes via runMergerInClassLoader
                val runnerCls = GenericUiAndroidManifestMergerRunner::class.java
                val run7 = runnerCls.getDeclaredMethod(
                    "runMergerInClassLoader",
                    ClassLoader::class.java,
                    File::class.java,
                    List::class.java,
                    Map::class.java,
                    Integer::class.java,
                    Integer::class.java,
                    org.gradle.api.logging.Logger::class.java
                ).apply { isAccessible = true }

                java.net.URLClassLoader(arrayOf(fakeOkJar.toURI().toURL()), ClassLoader.getPlatformClassLoader()).use { cl ->
                    val res = run7.invoke(GenericUiAndroidManifestMergerRunner, cl, baseManifest, listOf(overlayManifest), emptyMap<String, String>(), 24, 35, mavenProj.logger) as String
                    expect(res.contains("merged overlays=1")).toBe(true)
                }

                for (mode in listOf("error", "empty", "xml_doc_fallback", "throw_runtime")) {
                    val modeJar = File(tempDir, "mm-$mode.jar")
                    if (w14CreateManifestMergerFakeJar(tempDir, modeJar, mode)) {
                        java.net.URLClassLoader(arrayOf(modeJar.toURI().toURL()), ClassLoader.getPlatformClassLoader()).use { cl ->
                            if (mode == "xml_doc_fallback") {
                                val res = run7.invoke(GenericUiAndroidManifestMergerRunner, cl, baseManifest, listOf(overlayManifest), emptyMap<String, String>(), null, null, mavenProj.logger) as String
                                expect(res.contains("merged overlays=1")).toBe(true)
                            } else {
                                val err = w14AndUnwrap {
                                    run7.invoke(GenericUiAndroidManifestMergerRunner, cl, baseManifest, listOf(overlayManifest), emptyMap<String, String>(), 24, 35, mavenProj.logger)
                                }
                                expect(err is GradleException).toBe(true)
                            }
                        }
                    }
                }
            }

            // 5. Private helpers: formatLoggerArgs, resolveManifestSystemProperty with enum class, compareVersionsDesc
            val runnerCls = GenericUiAndroidManifestMergerRunner::class.java
            val fmtArgs = runnerCls.getDeclaredMethod("formatLoggerArgs", Array<Any?>::class.java, Int::class.javaPrimitiveType)
                .apply { isAccessible = true }
            expect(fmtArgs.invoke(GenericUiAndroidManifestMergerRunner, null, 0)).toBe("")
            expect(fmtArgs.invoke(GenericUiAndroidManifestMergerRunner, arrayOf<Any?>("hello %d", arrayOf<Any?>(42)), 0)).toBe("hello 42")
            expect(fmtArgs.invoke(GenericUiAndroidManifestMergerRunner, arrayOf<Any?>("bad %d", arrayOf<Any?>("nope")), 0).toString().contains("nope")).toBe(true)

            val cmpVer = runnerCls.getDeclaredMethod("compareVersionsDesc", String::class.java, String::class.java)
                .apply { isAccessible = true }
            expect((cmpVer.invoke(GenericUiAndroidManifestMergerRunner, "32.1.1-alpha", "32.1.1-beta") as Int) > 0).toBe(true)
            expect(cmpVer.invoke(GenericUiAndroidManifestMergerRunner, "32.1", "32.1")).toBe(0)
        } finally {
            tempDir.deleteRecursively()
        }
    }

    it("GenericUiAndroidSvgConverter covers official Svg2Vector warnings/exceptions, m2 cache, download fallback, cache read/write, and XML preprocessing") {
        val tempDir = Files.createTempDirectory("w14_svgconv_").toFile()
        try {
            val proj = ProjectBuilder.builder().withProjectDir(File(tempDir, "proj").apply { mkdirs() }).build()

            // 1. Blank version fallback, non-svg root preprocessing, viewBox normalization, style expansion, root presentation attrs
            val preNonSvg = GenericUiAndroidSvgConverter.preprocessSvgForSvg2Vector("<notSvg fill=\"currentColor\"/>")
            expect(preNonSvg.contains("#000000")).toBe(true)

            val svgWithRootStyles = """
                <svg xmlns="http://www.w3.org/2000/svg" viewBox="0,0,24,24" width="48dp" height="48dp" fill="none" stroke="currentColor" stroke-width="2">
                  <title>Icon</title>
                  <rect width="20" height="20" style="fill:transparent;stroke:currentColor;display:inline"/>
                </svg>
            """.trimIndent()
            val preparedXml = GenericUiAndroidSvgConverter.preprocessSvgForSvg2Vector(svgWithRootStyles)
            expect(preparedXml.contains("48px")).toBe(true)
            expect(preparedXml.contains("<g ")).toBe(true)
            expect(preparedXml.contains("fill=\"none\"")).toBe(true)

            // 2. postprocessVectorDrawableXml with stroke="currentColor", stroke="transparent", item color="currentColor", normalizeBlackToArgb=true
            val convCls = GenericUiAndroidSvgConverter::class.java
            val postMethod = convCls.getDeclaredMethod("postprocessVectorDrawableXml", String::class.java, Boolean::class.javaPrimitiveType)
                .apply { isAccessible = true }
            val rawVec = """
                <vector xmlns:android="http://schemas.android.com/apk/res/android"
                        xmlns:aapt="http://schemas.android.com/aapt"
                        android:width="216dp" android:height="108dp"
                        android:viewportWidth="216" android:viewportHeight="108">
                  <path android:fillColor="#000000" android:strokeColor="currentColor" android:pathData="M0,0L10,10">
                    <aapt:attr name="android:fillColor">
                      <gradient><item android:offset="0" android:color="currentColor"/><item android:offset="1" android:color="#000000"/></gradient>
                    </aapt:attr>
                  </path>
                  <path android:fillColor="none" android:strokeColor="transparent" android:pathData="M1,1L5,5"/>
                </vector>
            """.trimIndent()
            val postRes = postMethod.invoke(GenericUiAndroidSvgConverter, rawVec, true) as String
            expect(postRes.contains("108dp")).toBe(true)
            expect(postRes.contains("#FF000000")).toBe(true)
            expect(postRes.contains("currentColor")).toBe(false)

            // 3. Official Svg2Vector fake JAR: (a) returns warning string -> fellBackToRaster; (b) throws RuntimeException -> fellBackToRaster; (c) empty output
            val compiler = ToolProvider.getSystemJavaCompiler()
            if (compiler != null) {
                for (mode in listOf("warn", "throw", "empty", "ok")) {
                    val srcDir = File(tempDir, "s2v-$mode/com/android/ide/common/vectordrawable").apply { mkdirs() }
                    val clsDir = File(tempDir, "s2v-cls-$mode").apply { mkdirs() }
                    val body = when (mode) {
                        "warn" -> """return "Unsupported element foo\n";"""
                        "throw" -> """throw new IllegalArgumentException("bad svg data");"""
                        "empty" -> """return "";"""
                        else -> """out.write("<vector xmlns:android=\"http://schemas.android.com/apk/res/android\" android:width=\"24dp\" android:height=\"24dp\" android:viewportWidth=\"24\" android:viewportHeight=\"24\"><path android:fillColor=\"#000000\" android:pathData=\"M0,0L10,10\"/></vector>".getBytes("UTF-8")); return "";"""
                    }
                    val jf = File(srcDir, "Svg2Vector.java").apply {
                        writeText(
                            """
                            package com.android.ide.common.vectordrawable;
                            import java.io.OutputStream;
                            import java.nio.file.Path;
                            public class Svg2Vector {
                                public static String parseSvgToXml(Path p, OutputStream out) throws Exception {
                                    $body
                                }
                            }
                            """.trimIndent(),
                            Charsets.UTF_8
                        )
                    }
                    compiler.run(null, null, null, "-d", clsDir.absolutePath, jf.absolutePath)
                    val jarFile = File(tempDir, "sdk-common-$mode.jar")
                    JarOutputStream(jarFile.outputStream().buffered()).use { jos ->
                        jos.putNextEntry(JarEntry("com/android/ide/common/vectordrawable/Svg2Vector.class"))
                        jos.write(File(clsDir, "com/android/ide/common/vectordrawable/Svg2Vector.class").readBytes())
                        jos.closeEntry()
                    }
                    val convRes = GenericUiAndroidSvgConverter.convertSvgText(
                        svgText = """<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 24 24"><rect width="20" height="20" fill="currentColor"/></svg>""",
                        sourceName = "$mode.svg",
                        sdkCommonVersion = "",
                        classpathFiles = listOf(jarFile),
                        failOnWarnings = false,
                        logger = proj.logger,
                        forceBuiltinFallback = false
                    )
                    if (mode == "ok") {
                        expect(convRes.usedOfficialTool).toBe(true)
                        expect(convRes.vectorXml!!.contains("#FF000000")).toBe(true)
                    } else {
                        expect(convRes.fellBackToRaster).toBe(true)
                        expect(convRes.warnings.isNotEmpty()).toBe(true)
                    }
                }
            }

            // 4. Local files-2.1 cache resolution with guava -jre preference + failOnWarnings=true
            val ghDir = File(tempDir, "svg-gh").apply { mkdirs() }
            val files21 = File(ghDir, "caches/modules-2/files-2.1").apply { mkdirs() }
            File(files21, "com.android.tools/sdk-common/99.1.0/h1/sdk-common-99.1.0.jar").apply {
                parentFile?.mkdirs(); writeBytes(byteArrayOf(0x50, 0x4B, 0x05, 0x06) + ByteArray(18))
            }
            File(files21, "com.google.guava/guava/33.0.0/h2/guava-33.0.0-jre.jar").apply {
                parentFile?.mkdirs(); writeBytes(byteArrayOf(0x50, 0x4B, 0x05, 0x06) + ByteArray(18))
            }
            val cp = GenericUiAndroidSvgConverter.resolveSdkCommonClasspath(
                version = "99.1.0",
                gradleUserHomeDir = ghDir,
                allowNetworkDownload = false,
                logger = proj.logger
            )
            expect(cp.any { it.name == "sdk-common-99.1.0.jar" }).toBe(true)
            expect(cp.any { it.name == "guava-33.0.0-jre.jar" }).toBe(true)

            // 5. Corrupt cache file readCachedResult + downloadUrlToFile failure + compareVersionsDesc
            val corruptCache = File(tempDir, "corrupt.cache").apply { writeText("no-marker-here") }
            val readCacheM = convCls.getDeclaredMethod("readCachedResult", File::class.java).apply { isAccessible = true }
            expect(readCacheM.invoke(GenericUiAndroidSvgConverter, corruptCache) == null).toBe(true)

            val dlUrlM = convCls.getDeclaredMethod("downloadUrlToFile", String::class.java, File::class.java).apply { isAccessible = true }
            expect(dlUrlM.invoke(GenericUiAndroidSvgConverter, "http://127.0.0.1:1/nonexistent.jar", File(tempDir, "dl.jar"))).toBe(false)

            val cmpVer = convCls.getDeclaredMethod("compareVersionsDesc", String::class.java, String::class.java).apply { isAccessible = true }
            expect((cmpVer.invoke(GenericUiAndroidSvgConverter, "31.7.2-alpha", "31.7.2-beta") as Int) > 0).toBe(true)
            expect(cmpVer.invoke(GenericUiAndroidSvgConverter, "31.7.2", "31.7.2")).toBe(0)
        } finally {
            tempDir.deleteRecursively()
        }
    }

    it("GenericUiBuiltinSvgToVectorConverter covers CSS rules, gradient inheritance, <use>, transforms, arcs, and path bounds") {
        val conv = GenericUiBuiltinSvgToVectorConverter
        // 1. CSS selectors (*, #id, .cls, tag.cls, tag), gradient href inheritance, clipPath with transform, <use> on <g> and cycle, non-scaling-stroke, single-stop gradient
        val richSvg = """
            <svg xmlns="http://www.w3.org/2000/svg" xmlns:xlink="http://www.w3.org/1999/xlink" viewBox="10 20 100 100" width="200dp" height="200dp">
              <style>
                /* comment */
                * { stroke-linejoin: miter; }
                #heroRect { fill: #1234; }
                .accent { stroke: #FF0000AA; stroke-width: 2; stroke-linecap: butt; }
                circle.dot { fill: rgb(10, 20, 30); }
                polygon { fill-rule: evenodd; }
              </style>
              <defs>
                <linearGradient id="baseGrad">
                  <stop offset="0.1" stop-color="#112233" stop-opacity="0.5"/>
                </linearGradient>
                <linearGradient id="childGrad" xlink:href="#baseGrad" x1="0" y1="0" x2="1" y2="1" gradientUnits="objectBoundingBox"/>
                <clipPath id="clipWithTx" transform="translate(5,5)">
                  <g><rect x="0" y="0" width="40" height="40" rx="5"/></g>
                </clipPath>
                <g id="reusableGroup">
                  <circle class="dot" cx="15" cy="15" r="5"/>
                  <use href="#reusableGroup"/>
                </g>
              </defs>
              <g clip-path="url(#clipWithTx)" transform="matrix(1,0,0,1,2,3) skewX(5) skewY(2) rotate(10,50,50)">
                <rect id="heroRect" x="12" y="22" width="30" height="20" class="accent" vector-effect="non-scaling-stroke"/>
                <rect x="20" y="30" width="15" height="15" fill="url(#childGrad)" stroke="url(#baseGrad)" stroke-width="2" stroke-linecap="square" stroke-linejoin="round"/>
                <use xlink:href="#reusableGroup" x="10" y="10"/>
                <polygon points="10,10 30,10 20,30" fill-rule="nonzero"/>
                <polyline points="5,5 15,15 25,5" fill="none" stroke="#00FF00" stroke-width="1"/>
                <path d="M 10 20 H 30 h 5 V 40 v 5 Q 40 50 50 50 T 60 60 t 5 5 C 65 65 70 70 75 70 S 80 75 85 80 s 2 2 5 5 A 0 5 0 0 1 90 90 a 6 6 15 1 0 5 5 Z" fill="#ABCDEF"/>
              </g>
              <rect x="0" y="0" width="10" height="10" stroke="#000" stroke-width="0" fill="none"/>
              <path d="M0,0" fill="#000"/>
              <g display="none"><rect x="0" y="0" width="10" height="10"/></g>
            </svg>
        """.trimIndent()
        val res = conv.convert(richSvg, "rich.svg")
        expect(res.vectorXml != null).toBe(true)
        expect(res.vectorXml!!.contains("<clip-path")).toBe(true)
        expect(res.vectorXml!!.contains("<gradient")).toBe(true)
        expect(res.vectorXml!!.contains("evenOdd")).toBe(true)

        // Translation-only transform keeps A command in pathData
        val translateOnlySvg = """
            <svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 24 24">
              <path transform="translate(2, 3)" d="M 2 2 A 5 5 0 0 1 12 12 Z" fill="#112233"/>
            </svg>
        """.trimIndent()
        val transRes = conv.convert(translateOnlySvg, "translate.svg")
        expect(transRes.vectorXml!!.contains("A5,5")).toBe(true)

        // Direct reflection on svgArcToCubicSegments & estimatePathBounds & parseTransformAttribute edge cases
        val cls = GenericUiBuiltinSvgToVectorConverter::class.java
        val arcM = cls.getDeclaredMethod(
            "svgArcToCubicSegments",
            Double::class.javaPrimitiveType,
            Double::class.javaPrimitiveType,
            Double::class.javaPrimitiveType,
            Double::class.javaPrimitiveType,
            Double::class.javaPrimitiveType,
            Boolean::class.javaPrimitiveType,
            Boolean::class.javaPrimitiveType,
            Double::class.javaPrimitiveType,
            Double::class.javaPrimitiveType
        ).apply { isAccessible = true }
        expect((arcM.invoke(conv, 5.0, 5.0, 4.0, 4.0, 0.0, false, true, 5.0, 5.0) as List<*>).isEmpty()).toBe(true)
        expect((arcM.invoke(conv, 0.0, 0.0, 0.0, 4.0, 0.0, false, true, 10.0, 10.0) as List<*>).size).toBe(1)

        val estBounds = cls.getDeclaredMethod("estimatePathBounds", String::class.java).apply { isAccessible = true }
        val b = estBounds.invoke(conv, "M 1 2 m 1 1 L 5 6 l 2 2 H 10 h 2 V 12 v 2 Q 12 14 14 16 q 1 1 2 2 T 20 20 t 2 2 C 22 22 24 24 26 26 c 1 1 2 2 3 3 S 30 30 32 32 s 1 1 2 2 A 5 5 0 0 1 40 40 a 2 2 0 0 0 4 4 Z") as DoubleArray
        expect(b[2] >= 40.0).toBe(true)
        val emptyB = estBounds.invoke(conv, "Z") as DoubleArray
        expect(emptyB[2]).toBe(24.0)

        expect(conv.parseTransformAttribute("unknown(1,2)") == null).toBe(true)
        expect(conv.parseTransformAttribute("scale(2,3) rotate(45)") != null).toBe(true)
    }

    it("GenericUiDefaultIconProvider covers circularMask, non-square raster downscaling, 24bpp ICO DIB, SVG path arcs/curves, and parsePercent") {
        val tempDir = Files.createTempDirectory("w14_deficon_").toFile()
        try {
            // 1. Valid repo icon files (svg, png, ico)
            val repoDir = File(tempDir, "repo-valid").apply { mkdirs() }
            File(repoDir, "icon.svg").writeText("""<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 24 24"><rect width="24" height="24"/></svg>""")
            File(repoDir, "icon.png").writeBytes(w14MakePngBytes(64, 64))
            val validIcoBytes = w14BuildMultiIcoEntries(6)
            File(repoDir, "icon.ico").writeBytes(validIcoBytes)
            expect(GenericUiDefaultIconProvider.loadDefaultIconSvgText(repoDir).contains("<rect")).toBe(true)
            expect(GenericUiDefaultIconProvider.loadDefaultIconPngBytes(repoDir).size > 8).toBe(true)
            expect(GenericUiDefaultIconProvider.loadDefaultIconIcoBytes(repoDir).size > 22).toBe(true)

            // 2. ensureWindowsIcoFromSourceOrDefault with >=5 entry ico + single-entry 24bpp DIB ico
            val outDir = File(tempDir, "out").apply { mkdirs() }
            val multiIco = File(tempDir, "multi6.ico").apply { writeBytes(validIcoBytes) }
            val outMulti = GenericUiDefaultIconProvider.ensureWindowsIcoFromSourceOrDefault(multiIco, null, outDir, "multi.ico")
            expect(outMulti.isFile).toBe(true)

            val dib24Ico = File(tempDir, "dib24.ico").apply { writeBytes(w14BuildIcoWith24BppDib(16, 16)) }
            val decodedDib24 = GenericUiDefaultIconProvider.decodeImageFromFile(dib24Ico)
            expect(decodedDib24?.width).toBe(16)
            val outFromDib24 = GenericUiDefaultIconProvider.ensureWindowsIcoFromSourceOrDefault(dib24Ico, null, outDir, "from24.ico")
            expect(outFromDib24.isFile).toBe(true)

            // 3. ensureAppleIcnsFromSourceOrDefault with invalid icns & corrupt svg falls back to default
            val badIcns = File(tempDir, "bad.icns").apply { writeBytes(byteArrayOf(1, 2, 3, 4)) }
            expect(GenericUiDefaultIconProvider.ensureAppleIcnsFromSourceOrDefault(badIcns, null, outDir, "fb1.icns").isFile).toBe(true)

            // 4. ensurePngFromSourceOrDefault with SVG >= 512, wrapInAppleTile=true + null source, and requestedSizeOverride
            val svgFile = File(tempDir, "big.svg").apply {
                writeText(
                    """
                    <svg xmlns="http://www.w3.org/2000/svg" viewBox="5 5 100 100">
                      <defs>
                        <linearGradient id="g0"/>
                        <linearGradient id="g1" x1="10%" y1="0.2" x2="bad%" y2="100%">
                          <stop offset="0" stop-color="#FF0000"/>
                        </linearGradient>
                      </defs>
                      <g style="stroke-linecap:butt;stroke-linejoin:round;visibility:hidden">
                        <rect x="0" y="0" width="10" height="10"/>
                      </g>
                      <g style="stroke-linecap:square;stroke-linejoin:miter;opacity:0.8">
                        <rect x="10" y="10" width="40" height="40" rx="6" fill="url(#g1)" stroke="#11223344" stroke-width="2"/>
                        <path d="M 10 10 L 20 10 l 5 5 H 35 h 5 V 25 v 5 Q 40 35 45 40 q 2 2 4 4 T 55 50 t 2 2 C 60 55 65 60 70 60 c 1 1 2 2 3 3 S 80 70 85 75 s 1 1 2 2 A 0 5 0 0 1 90 80 a 6 4 20 1 0 5 5 z" fill="#AABBCC"/>
                        <path d="M 20 20 A 5 5 0 0 1 20 20" fill="#000"/>
                      </g>
                    </svg>
                    """.trimIndent(),
                    Charsets.UTF_8
                )
            }
            val svgPng512 = GenericUiDefaultIconProvider.ensurePngFromSourceOrDefault(svgFile, null, outDir, "icon-1024.png", wrapInAppleTile = false)
            expect(GenericUiDefaultIconProvider.decodeImageFromFile(svgPng512)?.width).toBe(1024)
            val tileDefaultPng = GenericUiDefaultIconProvider.ensurePngFromSourceOrDefault(null, null, outDir, "tile-192.png", wrapInAppleTile = true, fullBleedSquare = true)
            expect(GenericUiDefaultIconProvider.decodeImageFromFile(tileDefaultPng)?.width).toBe(192)

            // 5. renderSvgTextToPngBytes non-square + renderLauncherIconPngBytes circularMask + raster bg + renderMonochromeRasterPngBytes with SVG
            val rectPng = GenericUiDefaultIconProvider.renderSvgTextToPngBytes(svgFile.readText(), 120, 80)
            expect(rectPng.size > 8).toBe(true)

            val rasterBg = File(tempDir, "bg.png").apply { writeBytes(w14MakePngBytes(128, 96)) }
            val circBytes = GenericUiDefaultIconProvider.renderLauncherIconPngBytes(
                sourceIconFile = rasterBg,
                fallbackSvgText = null,
                targetSize = 72,
                backgroundColorHex = "#112233",
                backgroundDrawableFile = rasterBg,
                insetPercent = 12,
                circularMask = true,
                roundedSquareMask = false
            )
            expect(circBytes.size > 8).toBe(true)
            expect(GenericUiDefaultIconProvider.renderMonochromeRasterPngBytes(svgFile, null, 64).size > 8).toBe(true)

            // 6. Invalid ICNS chunk & non-ICO file passed to decodeLargestIcoEntry
            val badChunkIcns = File(tempDir, "badchunk.icns").apply {
                writeBytes("icns".toByteArray() + byteArrayOf(0, 0, 0, 20, 'i'.code.toByte(), 'c'.code.toByte(), '0'.code.toByte(), '7'.code.toByte(), 0, 0, 0, 2))
            }
            expect(GenericUiDefaultIconProvider.decodeImageFromFile(badChunkIcns) == null).toBe(true)
        } finally {
            tempDir.deleteRecursively()
        }
    }

    it("GenericUiPackageAndroidApkTask covers disabled execution, missing SDK/build-tools errors, class/resource validation, alignment, and packaging helpers") {
        val tempDir = Files.createTempDirectory("w14_apk_").toFile()
        try {
            val rootDir = File(tempDir, "root").apply { mkdirs() }
            val projDir = File(rootDir, "app").apply { mkdirs() }
            val rootProj = ProjectBuilder.builder().withProjectDir(rootDir).withName("GenericUI").build()
            val appProj = ProjectBuilder.builder().withProjectDir(projDir).withParent(rootProj).withName("app").build()
            val task = appProj.tasks.register("w14PkgTask", GenericUiPackageAndroidApkTask::class.java).get()
            val taskCls = GenericUiPackageAndroidApkTask::class.java

            // 1. androidEnabled = false early return
            val disabledOut = File(tempDir, "disabled-out")
            task.androidEnabled.set(false)
            task.outputDirectory.set(disabledOut)
            task.packageApk()
            expect(disabledOut.isDirectory).toBe(true)

            // 2. resolveBuildTools errors (missing build-tools, missing platform android.jar)
            val badSdk = File(tempDir, "bad-sdk").apply { mkdirs() }
            val resolveBt = taskCls.getDeclaredMethod("resolveBuildTools", File::class.java, Int::class.javaPrimitiveType)
                .apply { isAccessible = true }
            val noBtErr = w14AndUnwrap { resolveBt.invoke(task, badSdk, 35) }
            expect(noBtErr is GradleException).toBe(true)

            val isWin = System.getProperty("os.name").orEmpty().lowercase().contains("win")
            val bt35 = File(badSdk, "build-tools/35.0.0").apply { mkdirs() }
            File(bt35, if (isWin) "aapt2.exe" else "aapt2").writeBytes(byteArrayOf(1))
            File(bt35, if (isWin) "zipalign.exe" else "zipalign").writeBytes(byteArrayOf(1))
            File(bt35, "lib/d8.jar").apply { parentFile?.mkdirs(); writeBytes(byteArrayOf(1)) }
            File(bt35, "lib/apksigner.jar").apply { parentFile?.mkdirs(); writeBytes(byteArrayOf(1)) }
            val noPlatErr = w14AndUnwrap { resolveBt.invoke(task, badSdk, 35) }
            expect(noPlatErr is GradleException).toBe(true)

            // 3. collectAppClassesJar: missing classes throws GradleException, runtime_library_classes_jar succeeds
            val collectApp = taskCls.getDeclaredMethod("collectAppClassesJar", File::class.java, File::class.java)
                .apply { isAccessible = true }
            val workDir = File(tempDir, "work").apply { mkdirs() }
            val emptyBuild = File(tempDir, "empty-build").apply { mkdirs() }
            val noClsErr = w14AndUnwrap { collectApp.invoke(task, emptyBuild, workDir) }
            expect(noClsErr is GradleException).toBe(true)

            val jarBuild = File(tempDir, "jar-build").apply { mkdirs() }
            val rtClassJar = File(jarBuild, "intermediates/runtime_library_classes_jar/androidMain/bundleAndroidMainClassesToRuntimeJar/classes.jar").apply {
                parentFile?.mkdirs()
            }
            JarOutputStream(rtClassJar.outputStream().buffered()).use { jos ->
                jos.putNextEntry(JarEntry("com/w14/RuntimeCls.class"))
                jos.write(w14ClassBytes("com.w14.RuntimeCls"))
                jos.closeEntry()
            }
            val collectedJar = collectApp.invoke(task, jarBuild, workDir) as File
            expect(collectedJar.isFile && collectedJar.length() > 0L).toBe(true)

            // 4. resolveModuleAndroidClassesJars via intermediates/runtime_library_classes_jar recursive walk
            val subDir = File(rootDir, "submod").apply { mkdirs() }
            File(subDir, "build/intermediates/runtime_library_classes_jar/custom/classes.jar").apply {
                parentFile?.mkdirs()
                writeBytes(rtClassJar.readBytes())
            }
            val modJarsDir = File(workDir, "mod-jars").apply { mkdirs() }
            val modJars = task.resolveModuleAndroidClassesJars(listOf(":submod", ":", "   "), rootDir, modJarsDir)
            expect(modJars.isNotEmpty()).toBe(true)

            // 5. extractManifestRequiredClasses with bare class name & verifyRequiredClassesInMergedJarAndDex missingFromDex
            val mfFile = File(tempDir, "AndroidManifest.xml").apply {
                writeText(
                    """
                    <manifest xmlns:android="http://schemas.android.com/apk/res/android" package="com.w14.pkg">
                      <application android:name="BareApp">
                        <activity android:name=".MainActivity"/>
                      </application>
                    </manifest>
                    """.trimIndent(),
                    Charsets.UTF_8
                )
            }
            val reqClasses = task.extractManifestRequiredClasses(mfFile.readText(), "com.w14.fallback")
            expect(reqClasses.contains("com.w14.pkg.BareApp")).toBe(true)
            expect(reqClasses.contains("com.w14.pkg.MainActivity")).toBe(true)

            val fullProgramJar = File(tempDir, "full-prog.jar")
            JarOutputStream(fullProgramJar.outputStream().buffered()).use { jos ->
                for (fqcn in reqClasses) {
                    val p = fqcn.replace('.', '/') + ".class"
                    jos.putNextEntry(JarEntry(p))
                    jos.write(w14ClassBytes(fqcn))
                    jos.closeEntry()
                }
            }
            val partialDexDir = File(tempDir, "partial-dex").apply {
                mkdirs()
                File(this, "classes.dex").writeBytes("Lcom/w14/pkg/BareApp;".toByteArray(Charsets.ISO_8859_1))
            }
            val missingDexErr = w14AndUnwrap {
                task.verifyRequiredClassesInMergedJarAndDex(mfFile, "com.w14.pkg", fullProgramJar, partialDexDir, requireGenericUiRuntimeClasses = false)
            }
            expect(missingDexErr is GradleException).toBe(true)

            // 6. stageAppResources with appcompat-only AAR, themes.xml, values without xml header, non-xml in values skipped
            val appResSrc = File(projDir, "src/androidMain/res").apply { mkdirs() }
            File(appResSrc, "values/no_header.xml").apply {
                parentFile?.mkdirs()
                writeText("""<resources><string name="s1">Hello</string></resources>""")
            }
            File(appResSrc, "values/ignore.txt").writeText("ignored")
            File(appResSrc, "values/themes.xml").writeText(
                """<resources><style name="T" parent="@android:style/Theme.Material.NoActionBar"></style></resources>"""
            )
            File(appResSrc, "drawable/nine.9.png").apply {
                parentFile?.mkdirs()
                writeBytes(w14MakePngBytes(8, 8))
            }
            val appCompatAar = GenericUiPackageAndroidApkTask.ExtractedAar(
                name = "appcompat-1.7.0",
                packageName = "androidx.appcompat",
                classesJars = emptyList(),
                resDir = File(tempDir, "appcompat-res").apply {
                    File(this, "values/vals.xml").apply {
                        parentFile?.mkdirs()
                        writeText("""<resources><item name="ac_col" type="color">#112233</item></resources>""")
                    }
                },
                assetsDir = null,
                jniDir = null
            )
            val stagedRes = File(workDir, "staged").apply { mkdirs() }
            val stageM = taskCls.getDeclaredMethod(
                "stageAppResources",
                File::class.java,
                File::class.java,
                File::class.java,
                File::class.java,
                List::class.java
            ).apply { isAccessible = true }
            stageM.invoke(task, projDir, null, null, stagedRes, listOf(appCompatAar))
            expect(File(stagedRes, "values/no_header.xml").readText().startsWith("<?xml")).toBe(true)
            expect(File(stagedRes, "values/ignore.txt").exists()).toBe(false)
            expect(File(stagedRes, "values/themes.xml").readText().contains("Theme.AppCompat.NoActionBar")).toBe(true)

            val valMf = taskCls.getDeclaredMethod(
                "validateManifestResourceReferences",
                File::class.java,
                File::class.java,
                List::class.java
            ).apply { isAccessible = true }
            val validRefMf = File(tempDir, "valid-ref-mf.xml").apply {
                writeText("""<manifest><application android:icon="@drawable/nine" android:label="@string/s1" android:theme="@color/ac_col"/></manifest>""")
            }
            valMf.invoke(task, validRefMf, stagedRes, listOf(appCompatAar))

            // 7. compileDirWithAapt2 primary success, legacy retry, and failure; compileRJavaToJar empty & compile error; runD8 error
            var failCompile = false
            task.processExecutorForTesting = { cmd ->
                when {
                    cmd.contains("compile") -> {
                        if (failCompile) {
                            1 to "compile error"
                        } else if (!cmd.contains("--legacy")) {
                            1 to "try legacy"
                        } else {
                            File(cmd[cmd.indexOf("-o") + 1]).apply { parentFile?.mkdirs(); writeBytes(byteArrayOf(1)) }
                            0 to "ok"
                        }
                    }
                    else -> 1 to "failed"
                }
            }
            val compDirM = taskCls.getDeclaredMethod("compileDirWithAapt2", File::class.java, File::class.java, File::class.java)
                .apply { isAccessible = true }
            val flataOut = File(workDir, "legacy.flata")
            compDirM.invoke(task, File(bt35, "aapt2"), stagedRes, flataOut)
            expect(flataOut.isFile).toBe(true)

            failCompile = true
            val compErr = w14AndUnwrap { compDirM.invoke(task, File(bt35, "aapt2"), stagedRes, File(workDir, "fail.flata")) }
            expect(compErr is GradleException).toBe(true)

            val compRJava = taskCls.getDeclaredMethod("compileRJavaToJar", File::class.java, File::class.java, File::class.java, File::class.java)
                .apply { isAccessible = true }
            val emptyRJava = File(workDir, "empty-rjava").apply { mkdirs() }
            val emptyRJar = File(workDir, "empty-r.jar")
            compRJava.invoke(task, emptyRJava, File(workDir, "r-cls").apply { mkdirs() }, emptyRJar, workDir)
            expect(emptyRJar.exists()).toBe(false)

            // 8. assembleUnsignedApk with STORED .so entry in linked.ap_, assets, extraJniLibsDirs, writeStoredEntry padding
            val linkedAp = File(workDir, "linked-with-so.ap_")
            ZipOutputStream(linkedAp.outputStream().buffered()).use { zos ->
                val soBytes = byteArrayOf(0x7F, 0x45, 0x4C, 0x46)
                val ze = ZipEntry("lib/arm64-v8a/libap.so").apply {
                    method = ZipEntry.STORED
                    size = soBytes.size.toLong()
                    compressedSize = soBytes.size.toLong()
                    crc = CRC32().apply { update(soBytes) }.value
                }
                zos.putNextEntry(ze); zos.write(soBytes); zos.closeEntry()
                zos.putNextEntry(ZipEntry("res/raw/hello.txt")); zos.write("hi".toByteArray()); zos.closeEntry()
            }
            File(projDir, "src/commonMain/assets/sub/a.txt").apply { parentFile?.mkdirs(); writeText("asset") }
            val extraJni = File(workDir, "extra-jni").apply {
                File(this, "arm64-v8a/libextra.so").apply { parentFile?.mkdirs(); writeBytes(byteArrayOf(1, 2, 3)) }
            }
            val unsignedApk = File(workDir, "unsigned-extra.apk")
            task.assembleUnsignedApk(
                linkedApFile = linkedAp,
                dexOutDir = partialDexDir,
                rootDir = projDir,
                buildDir = jarBuild,
                extractedAars = emptyList(),
                allInputJars = emptyList(),
                abiFilter = "",
                unsignedApk = unsignedApk,
                extraJniLibsDirs = listOf(extraJni),
                alignSoTo16Kb = true
            )
            ZipFile(unsignedApk).use { zf ->
                expect(zf.getEntry("assets/sub/a.txt") != null).toBe(true)
                expect(zf.getEntry("lib/arm64-v8a/libextra.so") != null).toBe(true)
                expect(zf.getEntry("lib/arm64-v8a/libap.so") != null).toBe(true)
            }

            // 9. shouldSkipPackagingEntry & resolveJava/Javac/Keytool
            val skipM = taskCls.getDeclaredMethod("shouldSkipPackagingEntry", String::class.java).apply { isAccessible = true }
            for (skipName in listOf(
                "AndroidManifest.xml",
                "resources.arsc",
                "META-INF/CERT.SF",
                "META-INF/CERT.DSA",
                "META-INF/CERT.RSA",
                "META-INF/CERT.EC",
                "META-INF/MANIFEST.MF",
                "META-INF/foo.version",
                "META-INF/maven/a/pom.xml",
                "META-INF/proguard/rules.pro",
                "META-INF/com.android.tools/r8.pro",
                "META-INF/AL2.0",
                "META-INF/LGPL2.1",
                "META-INF/NOTICE.txt"
            )) {
                expect(skipM.invoke(task, skipName)).toBe(true)
            }
            expect(skipM.invoke(task, "com/w14/Keep.class")).toBe(false)

            val resJava = taskCls.getDeclaredMethod("resolveJavaExecutable").apply { isAccessible = true }
            val resJavac = taskCls.getDeclaredMethod("resolveJavacExecutable").apply { isAccessible = true }
            val resKeytool = taskCls.getDeclaredMethod("resolveKeytoolExecutable").apply { isAccessible = true }
            expect((resJava.invoke(task) as File).name.startsWith("java")).toBe(true)
            expect((resJavac.invoke(task) as File).name.startsWith("javac")).toBe(true)
            expect((resKeytool.invoke(task) as File).name.startsWith("keytool")).toBe(true)
        } finally {
            tempDir.deleteRecursively()
        }
    }
}
