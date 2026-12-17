package com.nexustools.genericui.plugin

import com.nexustools.genericui.plugin.spi.AndroidExtensionContribution
import com.nexustools.genericui.plugin.spi.AndroidManifestContribution
import com.nexustools.knode.jest.dsl.JestSuite
import com.nexustools.knode.jest.dsl.JestSuiteNode
import com.nexustools.knode.jest.dsl.expect
import com.nexustools.knode.jest.dsl.jestSuite
import org.gradle.api.GradleException
import org.gradle.testfixtures.ProjectBuilder
import java.io.ByteArrayOutputStream
import java.io.File
import java.lang.reflect.InvocationTargetException
import java.net.URLClassLoader
import java.nio.file.Files
import java.util.jar.JarEntry
import java.util.jar.JarOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import javax.tools.ToolProvider

private fun wave10AndUnwrap(block: () -> Unit): Throwable? = try {
    block()
    null
} catch (ex: InvocationTargetException) {
    ex.targetException ?: ex
} catch (ex: Throwable) {
    ex
}

private fun wave10BuildMockManifestMergerJar(destJar: File, tempRoot: File): Boolean {
    val compiler = ToolProvider.getSystemJavaCompiler() ?: return false
    val srcDir = File(tempRoot, "w10-mm-src-${System.nanoTime()}").apply { mkdirs() }
    val clsDir = File(tempRoot, "w10-mm-cls-${System.nanoTime()}").apply { mkdirs() }
    val utilsDir = File(srcDir, "com/android/utils").apply { mkdirs() }
    val mmDir = File(srcDir, "com/android/manifmerger").apply { mkdirs() }

    val files = listOf(
        File(utilsDir, "ILogger.java").apply {
            writeText(
                """
                package com.android.utils;
                public interface ILogger {
                    void error(Throwable t, String msgFormat, Object... args);
                    void warning(String msgFormat, Object... args);
                    void info(String msgFormat, Object... args);
                    void lifecycle(String msgFormat, Object... args);
                    void quiet(String msgFormat, Object... args);
                    void verbose(String msgFormat, Object... args);
                }
                """.trimIndent(),
                Charsets.UTF_8
            )
        },
        File(mmDir, "ManifestSystemProperty.java").apply {
            writeText(
                """
                package com.android.manifmerger;
                public enum ManifestSystemProperty {
                    MIN_SDK_VERSION,
                    TARGET_SDK_VERSION
                }
                """.trimIndent(),
                Charsets.UTF_8
            )
        },
        File(mmDir, "MergingReport.java").apply {
            writeText(
                """
                package com.android.manifmerger;
                import com.android.utils.ILogger;
                import java.util.*;
                public class MergingReport {
                    public enum MergedManifestKind { MERGED }
                    public enum Severity { ERROR, WARNING }
                    public static class Result {
                        private final boolean error;
                        public Result(boolean error) { this.error = error; }
                        public boolean isError() { return error; }
                    }
                    public static class Record {
                        private final Severity sev;
                        private final boolean throwMsg;
                        public Record(Severity sev, boolean throwMsg) { this.sev = sev; this.throwMsg = throwMsg; }
                        public Severity getSeverity() { return sev; }
                        public String getMessage() { if (throwMsg) throw new RuntimeException("no msg"); return "bad attr"; }
                        public String toString() { return "Record(" + sev + ")"; }
                    }
                    private final String mode;
                    public MergingReport(String mode) { this.mode = mode; }
                    public void log(ILogger logger) {
                        logger.error(null, "err no throwable %d", "bad-int-fmt");
                        logger.error(new RuntimeException("boom"), "err with throwable");
                        logger.warning("warn %s", "ok");
                    }
                    public Result getResult() { return new Result("error".equals(mode)); }
                    public String getReportString() {
                        if ("error".equals(mode)) throw new RuntimeException("report unavailable");
                        return "report ok";
                    }
                    public List<Record> getLoggingRecords() {
                        return Arrays.asList(new Record(Severity.ERROR, false), new Record(Severity.ERROR, true), new Record(Severity.WARNING, false));
                    }
                    public Object getMergedDocument(MergedManifestKind kind) {
                        if ("xml-doc-pretty".equals(mode)) return null;
                        if ("empty".equals(mode)) return null;
                        return "  <manifest/>  ";
                    }
                    public Object getMergedXmlDocument(MergedManifestKind kind) {
                        if ("empty".equals(mode)) return null;
                        return new Object() {
                            public String prettyPrint() {
                                throw new RuntimeException("no prettyPrint");
                            }
                            public String toString() {
                                return "<manifest package=\"com.w10\"/>";
                            }
                        };
                    }
                }
                """.trimIndent(),
                Charsets.UTF_8
            )
        },
        File(mmDir, "ManifestMerger2.java").apply {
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
                        public enum Feature { REMOVE_TOOLS_DECLARATIONS, SUPPRESS_MANIFEST_PACKAGE_WARNING }
                        private final String mode;
                        public Invoker(String mode) { this.mode = mode; }
                        public Invoker addFlavorAndBuildTypeManifests(File... files) { return this; }
                        public Invoker setPlaceHolderValues(Map<String, Object> ph) { return this; }
                        public Invoker setOverride(ManifestSystemProperty prop, String val) {
                            throw new IllegalStateException("override unsupported");
                        }
                        public Invoker withFeatures(Feature... features) { return this; }
                        public MergingReport merge() { return new MergingReport(mode); }
                    }
                    public static Invoker newMerger(File base, ILogger logger, MergeType type) throws IOException {
                        String txt = Files.readString(base.toPath(), StandardCharsets.UTF_8);
                        String mode = "normal";
                        if (txt.contains("MODE=error")) mode = "error";
                        else if (txt.contains("MODE=xml-doc-pretty")) mode = "xml-doc-pretty";
                        else if (txt.contains("MODE=empty")) mode = "empty";
                        return new Invoker(mode);
                    }
                }
                """.trimIndent(),
                Charsets.UTF_8
            )
        }
    )

    val rc = compiler.run(null, null, null, *listOf("-d", clsDir.absolutePath).plus(files.map { it.absolutePath }).toTypedArray())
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
val wave10AndroidApkAndManifestSuite: JestSuiteNode = jestSuite("Wave10 Android APK & Manifest Coverage") {

    it("GenericUiPackageAndroidApkTask covers SDK/local.properties lookup, zipalign/apksigner/D8/aapt2/javac failure branches, CountingOutputStream, and AAR directory entries", timeoutMs = 60_000L) {
        val tempDir = Files.createTempDirectory("wave10_apk_").toFile()
        val origAndroidHome = System.getenv("ANDROID_HOME")
        val origUserHome = System.getProperty("user.home")
        val origJavaHome = System.getProperty("java.home")
        try {
            val projDir = File(tempDir, "proj").apply { mkdirs() }
            val buildDir = File(projDir, "build").apply { mkdirs() }
            val sdkDir = File(tempDir, "android-sdk").apply { mkdirs() }
            val btDir = File(sdkDir, "build-tools/35.0.0").apply { mkdirs() }
            val platDir = File(sdkDir, "platforms/android-35").apply { mkdirs() }
            val isWin = System.getProperty("os.name").orEmpty().lowercase().contains("win")
            val exeExt = if (isWin) ".exe" else ""
            File(btDir, "aapt2$exeExt").writeBytes(byteArrayOf(1))
            File(btDir, "zipalign$exeExt").writeBytes(byteArrayOf(1))
            File(btDir, "lib/d8.jar").apply { parentFile?.mkdirs(); writeBytes(byteArrayOf(1)) }
            File(btDir, "lib/apksigner.jar").apply { parentFile?.mkdirs(); writeBytes(byteArrayOf(1)) }
            File(platDir, "android.jar").writeBytes(byteArrayOf(1))

            val proj = ProjectBuilder.builder().withProjectDir(projDir).withName("w10apk").build()
            val task = proj.tasks.register("w10PkgApk", GenericUiPackageAndroidApkTask::class.java).get().apply {
                projectRootPath.set(projDir.absolutePath)
                buildVariant.set("development")
                baseName.set("w10app")
                appId.set("com.w10.app")
                appVersion.set("1.0.0")
                minSdk.set(24)
                compileSdk.set(35)
                targetSdk.set(35)
                outputDirectory.set(File(buildDir, "dist/apk"))
            }

            // Test resolveAndroidSdkDir local.properties & fallback failure (only when ANDROID_HOME/SDK_ROOT not in env, or invoke via local.properties in projDir if env missing)
            val cls = GenericUiPackageAndroidApkTask::class.java
            val resolveSdk = cls.getDeclaredMethod("resolveAndroidSdkDir", File::class.java).apply { isAccessible = true }
            if (origAndroidHome.isNullOrBlank() && System.getenv("ANDROID_SDK_ROOT").isNullOrBlank()) {
                File(projDir, "local.properties").writeText("sdk.dir=${sdkDir.absolutePath.replace("\\", "/")}\n", Charsets.UTF_8)
                val resolvedFromProps = resolveSdk.invoke(task, projDir) as File
                expect(resolvedFromProps.canonicalPath).toEqual(sdkDir.canonicalPath)
                File(projDir, "local.properties").delete()
            }

            // Prepare default manifest + resources + classes + AAR with directory entry
            val defManifest = File(buildDir, "generated/genericui/android-manifest/AndroidManifest.xml").apply {
                parentFile?.mkdirs()
                writeText("<manifest xmlns:android=\"http://schemas.android.com/apk/res/android\" package=\"com.w10.app\"><application/></manifest>", Charsets.UTF_8)
            }
            expect(defManifest.isFile).toBe(true)
            File(buildDir, "generated/genericui/resources/backends/android/res/values/strings.xml").apply {
                parentFile?.mkdirs()
                writeText("<resources><string name=\"app_name\">W10</string></resources>", Charsets.UTF_8)
            }
            File(buildDir, "generated/genericui/android-manifest/res/xml").mkdirs()

            // Create fake runtime JAR + AAR with directory entry
            val runtimeJar = File(tempDir, "rt.jar")
            val dummyApkClassBytes = byteArrayOf(0xCA.toByte(), 0xFE.toByte(), 0xBA.toByte(), 0xBE.toByte())
            JarOutputStream(runtimeJar.outputStream().buffered()).use { jos ->
                for (entryName in listOf(
                    "com/w10/Dummy.class",
                    "com/nexustools/genericui/android/GenericUiAndroidApplication.class",
                    "com/nexustools/genericui/android/GenericUiFragmentActivity.class",
                    "com/nexustools/genericui/android/AndroidNativeFactory.class",
                    "com/nexustools/genericui/core/GenericUI.class",
                    "com/nexustools/genericui/component/fragment/Fragment.class"
                )) {
                    jos.putNextEntry(JarEntry(entryName))
                    jos.write(dummyApkClassBytes)
                    jos.closeEntry()
                }
            }
            val aarFile = File(tempDir, "sample.aar")
            ZipOutputStream(aarFile.outputStream().buffered()).use { zos ->
                zos.putNextEntry(ZipEntry("res/"))
                zos.closeEntry()
                zos.putNextEntry(ZipEntry("classes.jar"))
                zos.write(runtimeJar.readBytes())
                zos.closeEntry()
                zos.putNextEntry(ZipEntry("AndroidManifest.xml"))
                zos.write("<manifest package=\"com.w10.lib\"/>".toByteArray(Charsets.UTF_8))
                zos.closeEntry()
            }
            File(buildDir, "classes/kotlin/android/main/com/w10/Dummy.class").apply {
                parentFile?.mkdirs()
                writeBytes(byteArrayOf(0xCA.toByte(), 0xFE.toByte(), 0xBA.toByte(), 0xBE.toByte()))
            }
            val andRtCfg = proj.configurations.create("androidRuntimeClasspath")
            proj.dependencies.add(andRtCfg.name, proj.files(runtimeJar, aarFile))

            val secDir = File(tempDir, "sec-apk-out").apply { mkdirs() }
            File(secDir, "old.apk").writeBytes(byteArrayOf(1))
            File(secDir, "old.idsig").writeBytes(byteArrayOf(1))
            task.secondaryOutputDirectory.set(secDir)

            // CountingOutputStream.write(ByteArray) + resolveJava/Javac/Keytool fallbacks + ensureDebugKeystore with empty user.home
            val countingCls = cls.declaredClasses.first { it.simpleName == "CountingOutputStream" }
            val countingCtor = countingCls.declaredConstructors.first().apply { isAccessible = true }
            val baos = ByteArrayOutputStream()
            val cos = countingCtor.newInstance(baos) as java.io.OutputStream
            cos.write(byteArrayOf(1, 2, 3, 4, 5))
            val getBytesWritten = countingCls.getDeclaredMethod("getBytesWritten").apply { isAccessible = true }
            expect(getBytesWritten.invoke(cos)).toBe(5L)

            System.setProperty("java.home", "")
            val rJava = cls.getDeclaredMethod("resolveJavaExecutable").apply { isAccessible = true }.invoke(task) as File
            val rJavac = cls.getDeclaredMethod("resolveJavacExecutable").apply { isAccessible = true }.invoke(task) as File
            val rKeytool = cls.getDeclaredMethod("resolveKeytoolExecutable").apply { isAccessible = true }.invoke(task) as File
            expect(rJava.name.startsWith("java")).toBe(true)
            expect(rJavac.name.startsWith("javac")).toBe(true)
            expect(rKeytool.name.startsWith("keytool")).toBe(true)
            System.setProperty("java.home", origJavaHome)

            System.setProperty("user.home", "")
            task.processExecutorForTesting = { cmd ->
                val ksIdx = cmd.indexOf("-keystore")
                if (ksIdx >= 0 && ksIdx + 1 < cmd.size) {
                    File(cmd[ksIdx + 1]).apply { parentFile?.mkdirs(); writeBytes(byteArrayOf(1, 2, 3)) }
                }
                0 to ""
            }
            val ensureKs = cls.getDeclaredMethod("ensureDebugKeystore", File::class.java).apply { isAccessible = true }
            val workKsDir = File(tempDir, "ks-work").apply { mkdirs() }
            val ksRes = ensureKs.invoke(task, workKsDir) as File
            expect(ksRes.isFile).toBe(true)
            System.setProperty("user.home", origUserHome)

            // Test extractAars with directory ZipEntry
            val extractAars = cls.getDeclaredMethod("extractAars", List::class.java, File::class.java).apply { isAccessible = true }
            val extracted = extractAars.invoke(task, listOf(aarFile), File(tempDir, "ext-aars").apply { mkdirs() }) as List<*>
            expect(extracted.size).toBe(1)

            // Test error branches inside runD8, compileRJava, linkResourcesWithAapt2, and packageApk zipalign/apksigner/finalApk
            val linkAapt2 = cls.getDeclaredMethod(
                "linkResourcesWithAapt2",
                File::class.java,
                File::class.java,
                File::class.java,
                String::class.java,
                Int::class.javaPrimitiveType,
                String::class.java,
                Int::class.javaPrimitiveType,
                Int::class.javaPrimitiveType,
                List::class.java,
                List::class.java,
                File::class.java,
                File::class.java,
                File::class.java,
                File::class.java
            ).apply { isAccessible = true }
            task.processExecutorForTesting = { _ -> 0 to "" }
            val aapt2Err = wave10AndUnwrap {
                linkAapt2.invoke(
                    task,
                    File(btDir, "aapt2$exeExt"),
                    File(platDir, "android.jar"),
                    defManifest,
                    "com.w10.diffapp",
                    24,
                    "1.0.0",
                    24,
                    35,
                    extracted,
                    emptyList<File>(),
                    null,
                    File(tempDir, "r-src").apply { mkdirs() },
                    File(tempDir, "missing-out.ap_"),
                    File(tempDir, "work-aapt").apply { mkdirs() }
                )
            }
            expect(aapt2Err is GradleException).toBe(true)

            val runD8 = cls.getDeclaredMethod(
                "runD8",
                File::class.java,
                File::class.java,
                Int::class.javaPrimitiveType,
                Boolean::class.javaPrimitiveType,
                File::class.java,
                File::class.java,
                File::class.java
            ).apply { isAccessible = true }
            val d8Err = wave10AndUnwrap {
                runD8.invoke(
                    task,
                    File(btDir, "lib/d8.jar"),
                    File(platDir, "android.jar"),
                    24,
                    false,
                    runtimeJar,
                    File(tempDir, "dex-empty").apply { mkdirs() },
                    File(tempDir, "d8-work").apply { mkdirs() }
                )
            }
            expect(d8Err is GradleException).toBe(true)

            val compileRJava = cls.getDeclaredMethod(
                "compileRJavaToJar",
                File::class.java,
                File::class.java,
                File::class.java,
                File::class.java
            ).apply { isAccessible = true }
            val badRSrc = File(tempDir, "bad-r-src").apply {
                mkdirs()
                File(this, "com/w10/R.java").apply { parentFile?.mkdirs(); writeText("class { invalid java !!!", Charsets.UTF_8) }
            }
            val rCompileErr = wave10AndUnwrap {
                compileRJava.invoke(
                    task,
                    badRSrc,
                    File(tempDir, "r-cls").apply { mkdirs() },
                    File(tempDir, "r.jar"),
                    File(tempDir, "r-work").apply { mkdirs() }
                )
            }
            expect(rCompileErr is GradleException).toBe(true)

            // Exercise packageApk zipalign fail & apksigner fail using local.properties / env SDK
            val origLocalProps = File(projDir, "local.properties")
            if (origAndroidHome.isNullOrBlank() && System.getenv("ANDROID_SDK_ROOT").isNullOrBlank()) {
                origLocalProps.writeText("sdk.dir=${sdkDir.absolutePath.replace("\\", "/")}\n", Charsets.UTF_8)
            }
            val sdkResolved = wave10AndUnwrap { resolveSdk.invoke(task, projDir) } == null
            if (sdkResolved) {
                File(buildDir, "outputs/apk/stale.apk").apply { parentFile?.mkdirs(); writeBytes(byteArrayOf(1)) }
                val aapt2CompileStub: (List<String>) -> Pair<Int, String> = { cmd ->
                    val oIdx = cmd.indexOf("-o")
                    if (oIdx >= 0 && oIdx + 1 < cmd.size) {
                        ZipOutputStream(File(cmd[oIdx + 1]).outputStream().buffered()).use { zos ->
                            zos.putNextEntry(ZipEntry("values_strings.arsc.flat"))
                            zos.write(byteArrayOf(1, 2, 3, 4))
                            zos.closeEntry()
                        }
                    }
                    0 to ""
                }
                val aapt2LinkStub: (List<String>) -> Pair<Int, String> = { cmd ->
                    val oIdx = cmd.indexOf("-o")
                    if (oIdx >= 0 && oIdx + 1 < cmd.size) {
                        ZipOutputStream(File(cmd[oIdx + 1]).outputStream().buffered()).use { zos ->
                            zos.putNextEntry(ZipEntry("resources.arsc"))
                            zos.write(byteArrayOf(1, 2, 3, 4))
                            zos.closeEntry()
                        }
                    }
                    val jIdx = cmd.indexOf("--java")
                    if (jIdx >= 0 && jIdx + 1 < cmd.size) {
                        File(cmd[jIdx + 1], "com/w10/app/R.java").apply {
                            parentFile?.mkdirs()
                            writeText("package com.w10.app;\npublic final class R {}\n", Charsets.UTF_8)
                        }
                    }
                    0 to ""
                }
                val d8Stub: (List<String>) -> Pair<Int, String> = { cmd ->
                    val outIdx = cmd.indexOfFirst { it.startsWith("@") }
                    val argsTxt = File(cmd[outIdx].removePrefix("@")).readLines()
                    val dexDir = File(argsTxt[argsTxt.indexOf("--output") + 1])
                    File(dexDir, "classes.dex").apply {
                        parentFile?.mkdirs()
                        writeBytes(
                            (
                                "dex\n035\u0000" +
                                    "Lcom/nexustools/genericui/android/GenericUiAndroidApplication;" +
                                    "Lcom/nexustools/genericui/android/GenericUiFragmentActivity;" +
                                    "Lcom/nexustools/genericui/android/AndroidNativeFactory;" +
                                    "Lcom/nexustools/genericui/core/GenericUI;" +
                                    "Lcom/nexustools/genericui/component/fragment/Fragment;"
                                ).toByteArray(Charsets.ISO_8859_1)
                        )
                    }
                    0 to ""
                }
                val keytoolStub: (List<String>) -> Pair<Int, String> = { cmd ->
                    val ksIdx = cmd.indexOf("-keystore")
                    if (ksIdx >= 0 && ksIdx + 1 < cmd.size) {
                        File(cmd[ksIdx + 1]).apply { parentFile?.mkdirs(); writeBytes(byteArrayOf(1, 2, 3)) }
                    }
                    0 to ""
                }
                val fakeHomeDir = File(tempDir, "fake-user-home").apply { mkdirs() }
                val realGradleDir = origUserHome?.let { File(it, ".gradle") }
                val fakeGradleLink = File(fakeHomeDir, ".gradle")
                if (realGradleDir != null && realGradleDir.exists() && !java.nio.file.Files.isSymbolicLink(fakeGradleLink.toPath())) {
                    java.nio.file.Files.createSymbolicLink(fakeGradleLink.toPath(), realGradleDir.toPath())
                }
                System.setProperty("user.home", fakeHomeDir.absolutePath)

                // zipalign fails without -p mention
                task.processExecutorForTesting = { cmd ->
                    val joined = cmd.joinToString(" ")
                    when {
                        joined.contains("aapt2") && joined.contains("compile") -> aapt2CompileStub(cmd)
                        joined.contains("aapt2") && joined.contains("link") -> aapt2LinkStub(cmd)
                        joined.contains("D8") -> d8Stub(cmd)
                        joined.contains("keytool") -> keytoolStub(cmd)
                        joined.contains("zipalign") -> 1 to "zipalign fatal error"
                        else -> 0 to ""
                    }
                }
                expect(wave10AndUnwrap { task.packageApk() } is GradleException).toBe(true)

                // zipalign succeeds with empty output -> line 412
                task.processExecutorForTesting = { cmd ->
                    val joined = cmd.joinToString(" ")
                    when {
                        joined.contains("aapt2") && joined.contains("compile") -> aapt2CompileStub(cmd)
                        joined.contains("aapt2") && joined.contains("link") -> aapt2LinkStub(cmd)
                        joined.contains("D8") -> d8Stub(cmd)
                        joined.contains("keytool") -> keytoolStub(cmd)
                        else -> 0 to ""
                    }
                }
                expect(wave10AndUnwrap { task.packageApk() } is GradleException).toBe(true)

                // zipalign writes file, apksigner --alignment-preserved fails without mentioning alignment-preserved -> line 455
                task.processExecutorForTesting = { cmd ->
                    val joined = cmd.joinToString(" ")
                    when {
                        joined.contains("aapt2") && joined.contains("compile") -> aapt2CompileStub(cmd)
                        joined.contains("aapt2") && joined.contains("link") -> aapt2LinkStub(cmd)
                        joined.contains("D8") -> d8Stub(cmd)
                        joined.contains("keytool") -> keytoolStub(cmd)
                        joined.contains("zipalign") -> {
                            File(cmd.last()).apply { parentFile?.mkdirs(); writeBytes(byteArrayOf(1, 2, 3)) }
                            0 to ""
                        }
                        joined.contains("apksigner") -> 1 to "keystore corrupted"
                        else -> 0 to ""
                    }
                }
                expect(wave10AndUnwrap { task.packageApk() } is GradleException).toBe(true)

                // apksigner returns 0 without writing finalApk -> line 465
                task.processExecutorForTesting = { cmd ->
                    val joined = cmd.joinToString(" ")
                    when {
                        joined.contains("aapt2") && joined.contains("compile") -> aapt2CompileStub(cmd)
                        joined.contains("aapt2") && joined.contains("link") -> aapt2LinkStub(cmd)
                        joined.contains("D8") -> d8Stub(cmd)
                        joined.contains("keytool") -> keytoolStub(cmd)
                        joined.contains("zipalign") -> {
                            File(cmd.last()).apply { parentFile?.mkdirs(); writeBytes(byteArrayOf(1, 2, 3)) }
                            0 to ""
                        }
                        else -> 0 to ""
                    }
                }
                expect(wave10AndUnwrap { task.packageApk() } is GradleException).toBe(true)

                // Full success writes finalApk and cleans secondaryDir
                task.processExecutorForTesting = { cmd ->
                    val joined = cmd.joinToString(" ")
                    when {
                        joined.contains("aapt2") && joined.contains("compile") -> aapt2CompileStub(cmd)
                        joined.contains("aapt2") && joined.contains("link") -> aapt2LinkStub(cmd)
                        joined.contains("D8") -> d8Stub(cmd)
                        joined.contains("keytool") -> keytoolStub(cmd)
                        joined.contains("zipalign") -> {
                            File(cmd.last()).apply { parentFile?.mkdirs(); writeBytes(byteArrayOf(1, 2, 3)) }
                            0 to ""
                        }
                        joined.contains("apksigner") -> {
                            val outIdx = cmd.indexOf("--out")
                            if (outIdx >= 0 && outIdx + 1 < cmd.size) {
                                File(cmd[outIdx + 1]).apply { parentFile?.mkdirs(); writeBytes(byteArrayOf(1, 2, 3, 4)) }
                            }
                            0 to ""
                        }
                        else -> 0 to ""
                    }
                }
                task.packageApk()
                expect(File(secDir, "w10app-development.apk").isFile).toBe(true)
                expect(File(secDir, "old.apk").exists()).toBe(false)
                expect(File(secDir, "old.idsig").exists()).toBe(false)
            }
        } finally {
            if (origUserHome != null) System.setProperty("user.home", origUserHome)
            if (origJavaHome != null) System.setProperty("java.home", origJavaHome)
            Files.deleteIfExists(File(tempDir, "fake-user-home/.gradle").toPath())
            tempDir.deleteRecursively()
        }
    }

    it("GenericUiAndroidManifestMergerRunner covers runMergerInClassLoader, xmlDoc fallback, error reporting, formatLoggerArgs, findArtifactJar, and resolveMergerJars", timeoutMs = 60_000L) {
        val tempDir = Files.createTempDirectory("wave10_mm_").toFile()
        try {
            val mmJar = File(tempDir, "manifest-merger-mock.jar")
            expect(wave10BuildMockManifestMergerJar(mmJar, tempDir)).toBe(true)
            val runnerCls = GenericUiAndroidManifestMergerRunner::class.java
            val runInCl = runnerCls.getDeclaredMethod(
                "runMergerInClassLoader",
                ClassLoader::class.java,
                File::class.java,
                List::class.java,
                List::class.java,
                Map::class.java,
                Int::class.javaObjectType,
                Int::class.javaObjectType,
                org.gradle.api.logging.Logger::class.java
            ).apply { isAccessible = true }

            val proj = ProjectBuilder.builder().withProjectDir(File(tempDir, "p").apply { mkdirs() }).build()
            val overlay = File(tempDir, "overlay.xml").apply { writeText("<manifest/>", Charsets.UTF_8) }

            URLClassLoader(arrayOf(mmJar.toURI().toURL()), ClassLoader.getPlatformClassLoader()).use { cl ->
                // 1) Normal merge
                val baseNormal = File(tempDir, "base-normal.xml").apply { writeText("<manifest/>", Charsets.UTF_8) }
                val resNormal = runInCl.invoke(
                    GenericUiAndroidManifestMergerRunner,
                    cl,
                    baseNormal,
                    listOf(overlay),
                    emptyList<Pair<String, File>>(),
                    mapOf("applicationId" to "com.w10"),
                    24,
                    35,
                    proj.logger
                ) as String
                expect(resNormal.contains("<manifest")).toBe(true)

                // 2) getMergedDocument == null -> getMergedXmlDocument fallback + prettyPrint throwing -> toString()
                val baseXmlDoc = File(tempDir, "base-xmldoc.xml").apply { writeText("<!-- MODE=xml-doc-pretty --><manifest/>", Charsets.UTF_8) }
                val resXmlDoc = runInCl.invoke(
                    GenericUiAndroidManifestMergerRunner,
                    cl,
                    baseXmlDoc,
                    listOf(overlay),
                    emptyList<Pair<String, File>>(),
                    emptyMap<String, String>(),
                    null,
                    null,
                    null
                ) as String
                expect(resXmlDoc.contains("com.w10")).toBe(true)

                // 3) Empty merged document -> GradleException
                val baseEmpty = File(tempDir, "base-empty.xml").apply { writeText("<!-- MODE=empty --><manifest/>", Charsets.UTF_8) }
                val emptyErr = wave10AndUnwrap {
                    runInCl.invoke(
                        GenericUiAndroidManifestMergerRunner,
                        cl,
                        baseEmpty,
                        listOf(overlay),
                        emptyList<Pair<String, File>>(),
                        emptyMap<String, String>(),
                        null,
                        null,
                        null
                    )
                }
                expect(emptyErr is GradleException).toBe(true)

                // 4) isError == true -> getReportString throws, getLoggingRecords returns ERROR records (one throwing getMessage)
                val baseErr = File(tempDir, "base-err.xml").apply { writeText("<!-- MODE=error --><manifest/>", Charsets.UTF_8) }
                val mergeErr = wave10AndUnwrap {
                    runInCl.invoke(
                        GenericUiAndroidManifestMergerRunner,
                        cl,
                        baseErr,
                        listOf(overlay),
                        emptyList<Pair<String, File>>(),
                        emptyMap<String, String>(),
                        null,
                        null,
                        proj.logger
                    )
                }
                expect(mergeErr is GradleException).toBe(true)
            }

            // findArtifactJar second loop fallback (preferSuffix doesn't match, acceptable does) + compareVersionsDesc equal return 0
            val findJar = runnerCls.getDeclaredMethod(
                "findArtifactJar",
                File::class.java,
                String::class.java,
                String::class.java,
                String::class.java,
                String::class.java,
                String::class.java
            ).apply { isAccessible = true }
            val filesRoot = File(tempDir, "m2").apply { mkdirs() }
            val artVerDir = File(filesRoot, "com.example/my-lib/1.2.3/hash1").apply { mkdirs() }
            File(artVerDir, "my-lib-1.2.3-sources.jar").writeBytes(byteArrayOf(1))
            File(artVerDir, "my-lib-1.2.3.jar").writeBytes(byteArrayOf(1, 2))
            val foundFallback = findJar.invoke(
                GenericUiAndroidManifestMergerRunner,
                filesRoot,
                "com.example",
                "my-lib",
                "1.2.3",
                "-nonexistent.jar",
                "-sources.jar"
            ) as Pair<*, *>
            expect((foundFallback.first as File).name).toEqual("my-lib-1.2.3.jar")

            val cmpVer = runnerCls.getDeclaredMethod("compareVersionsDesc", String::class.java, String::class.java)
                .apply { isAccessible = true }
            expect(cmpVer.invoke(GenericUiAndroidManifestMergerRunner, "1.2.3", "1.2.3")).toBe(0)

            // resolveMergerJars returns null/empty-missing branch when caches lack requested version
            val emptyFilesRoot = File(tempDir, "empty-files-2.1").apply { mkdirs() }
            expect(
                findJar.invoke(
                    GenericUiAndroidManifestMergerRunner,
                    emptyFilesRoot,
                    "com.android.tools.build",
                    "manifest-merger",
                    "99.99.99-nonexistent-w10",
                    null,
                    null
                ) == null
            ).toBe(true)

            val prevHome = System.getProperty("user.home")
            try {
                val emptyHome = File(tempDir, "empty-home").apply { mkdirs() }
                val emptyGradleHome = File(tempDir, "empty-gradle-home").apply { mkdirs() }
                System.setProperty("user.home", emptyHome.absolutePath)
                val repoProj = ProjectBuilder.builder()
                    .withProjectDir(File(tempDir, "rp").apply { mkdirs() })
                    .withGradleUserHomeDir(emptyGradleHome)
                    .build()
                repoProj.repositories.mavenCentral()
                val missingErr = wave10AndUnwrap {
                    GenericUiAndroidManifestMergerRunner.resolveMergerJars(repoProj, "99.99.99-nonexistent-w10")
                }
                if (System.getenv("GRADLE_USER_HOME").isNullOrBlank()) {
                    expect(missingErr is GradleException).toBe(true)
                } else {
                    expect(missingErr == null || missingErr is GradleException).toBe(true)
                }
            } finally {
                if (prevHome != null) System.setProperty("user.home", prevHome)
            }
        } finally {
            tempDir.deleteRecursively()
        }
    }

    it("GenericUiAndroidManifestXmlGenerator covers glEsVersion, queries providers, logo, FileProvider default, raw attrs, networkSecurity, shortcuts, and XML helpers", timeoutMs = 60_000L) {
        val tempDir = Files.createTempDirectory("wave10_mxml_").toFile()
        try {
            val cfg = GenericUiAndroidManifestConfig().apply {
                logo = "@drawable/app_logo"
                usesFeature("", required = true, glEsVersion = 0x00030000)
                queries {
                    providerAuthority("com.w10.provider.auth")
                }
                fileProvider {
                    enabled = true
                    authorities = "\${applicationId}.fileprovider"
                }
                activityDefaults {
                    taskAffinity = "com.w10.affinity"
                    documentLaunchMode = "intoExisting"
                    lockTaskMode = "if_whitelisted"
                    rawAttributes["android:persistableMode"] = "persistAcrossReboots"
                }
                mainActivity {
                    activityClass = "com.w10.CustomMainActivity"
                    rawAttributes["android:exported"] = "true"
                    rawAttributes["android:spiAttr"] = "overriddenByMain"
                    deepLink("https://example.com/open", autoVerify = true)
                    intentFilters.last().label = "Open & View <App> \"Main\" '1'"
                }
                activity("SecondFrag") {
                    rawAttributes["android:screenOrientation"] = "portrait"
                }
                inlineServices.add(GenericUiAndroidServiceSpec("com.w10.MyService"))
                provider("com.w10.MyProvider") {
                    authorities = "com.w10.myprovider"
                }
                networkSecurity {
                    trustUserCertificates = true
                    domainConfig("example.org") {
                        trustAnchors {
                            certificateResources.add("@raw/custom_ca")
                        }
                    }
                }
                shortcuts {
                    shortcut("sc_dup_1", shortLabel = "Quick & Open", icon = "@drawable/sc_icon", urlOrAction = "")
                    shortcut("sc!dup@1", shortLabel = "Quick 2", urlOrAction = "")
                }
            }

            // Second model with explicit baseConfig + trustUserCertificates to hit copySpec trustUser=true
            val cfgWithBase = GenericUiAndroidManifestConfig().apply {
                networkSecurity {
                    trustUserCertificates = true
                    baseConfig {
                        trustAnchors {
                            trustSystem = true
                            certificateResources.add("@raw/base_ca")
                        }
                    }
                }
            }

            val mainFrag = GenericUiDiscoveredFragment(
                packageName = "com.w10",
                simpleName = "MainFrag",
                qualifiedName = "com.w10.MainFrag",
                isMainFragment = true,
                targets = listOf(GenericUiVariantScope.ANDROID)
            )
            val secondFrag = GenericUiDiscoveredFragment(
                packageName = "com.w10",
                simpleName = "SecondFrag",
                qualifiedName = "com.w10.SecondFrag",
                isMainFragment = false,
                targets = listOf(GenericUiVariantScope.ANDROID)
            )

            val model1 = GenericUiAndroidManifestModelSerializer.toModel(cfg)
            val spiContrib = AndroidExtensionContribution(
                manifestContribution = AndroidManifestContribution(
                    activityAttributes = mapOf("android:spiAttr" to "fromSpi")
                )
            )
            // Invoke renderActivityElement via generate and also exercise spi activityAttributes override on custom fallback
            val genCls = GenericUiAndroidManifestXmlGenerator::class.java
            val renderAct = genCls.getDeclaredMethod(
                "renderActivityElement",
                StringBuilder::class.java,
                GenericUiDiscoveredFragment::class.java,
                Boolean::class.javaPrimitiveType,
                String::class.java,
                GenericUiAndroidManifestModel::class.java,
                Boolean::class.javaPrimitiveType,
                Map::class.java,
                Set::class.java,
                List::class.java
            ).apply { isAccessible = true }
            val actSb = StringBuilder()
            renderAct.invoke(
                GenericUiAndroidManifestXmlGenerator,
                actSb,
                mainFrag,
                true,
                "W10App",
                model1,
                true,
                mapOf("applicationId" to "com.w10.app"),
                emptySet<String>(),
                listOf(spiContrib)
            )
            val actXml = actSb.toString()
            expect(actXml.contains("android:spiAttr=\"overriddenByMain\"")).toBe(true)
            expect(actXml.contains("android:taskAffinity=\"com.w10.affinity\"")).toBe(true)
            expect(actXml.contains("android:documentLaunchMode=\"intoExisting\"")).toBe(true)
            expect(actXml.contains("android:lockTaskMode=\"if_whitelisted\"")).toBe(true)
            expect(actXml.contains("android:autoVerify=\"true\"")).toBe(true)

            val out1 = GenericUiAndroidManifestXmlGenerator.generate(
                appId = "com.w10.app",
                appName = "W10 App",
                appVersion = "1.0.0",
                model = model1,
                fragments = listOf(mainFrag, secondFrag),
                projectRootDir = tempDir
            )
            expect(out1.manifestXml.contains("android:glEsVersion=\"0x00030000\"")).toBe(true)
            expect(out1.manifestXml.contains("android:authorities=\"com.w10.provider.auth\"")).toBe(true)
            expect(out1.manifestXml.contains("android:logo=\"@drawable/app_logo\"")).toBe(true)
            expect(out1.manifestXml.contains("androidx.core.content.FileProvider")).toBe(true)
            expect(out1.manifestXml.contains("com.w10.MyService")).toBe(true)
            expect(out1.manifestXml.contains("com.w10.MyProvider")).toBe(true)

            val netSec1 = out1.generatedResFiles["xml/network_security_config.xml"].orEmpty()
            expect(netSec1.contains("src=\"user\"")).toBe(true)
            expect(netSec1.contains("src=\"@raw/custom_ca\"")).toBe(true)

            val shortcutsXml = out1.generatedResFiles["xml/shortcuts.xml"].orEmpty()
            expect(shortcutsXml.contains("android:icon=\"@drawable/sc_icon\"")).toBe(true)
            expect(shortcutsXml.contains("android.intent.action.VIEW")).toBe(true)
            expect(out1.generatedResFiles["values/genericui_shortcut_strings.xml"].orEmpty().contains("_2")).toBe(true)

            val out2 = GenericUiAndroidManifestXmlGenerator.generate(
                appId = "com.w10.app",
                appName = "W10 App",
                appVersion = "1.0.0",
                model = GenericUiAndroidManifestModelSerializer.toModel(cfgWithBase),
                fragments = listOf(mainFrag),
                projectRootDir = tempDir
            )
            expect(out2.generatedResFiles["xml/network_security_config.xml"].orEmpty().contains("src=\"@raw/base_ca\"")).toBe(true)

            // Direct calls to appendOpenTag, appendInlineTag, renderIntentElement with 0 attrs
            val appendOpen = genCls.getDeclaredMethod(
                "appendOpenTag",
                StringBuilder::class.java,
                String::class.java,
                String::class.java,
                Map::class.java,
                Boolean::class.javaPrimitiveType
            ).apply { isAccessible = true }
            val tagSb = StringBuilder()
            appendOpen.invoke(GenericUiAndroidManifestXmlGenerator, tagSb, "    ", "emptyTag", emptyMap<String, String>(), true)
            appendOpen.invoke(GenericUiAndroidManifestXmlGenerator, tagSb, "    ", "oneTag", mapOf("a" to "1&2"), false)
            expect(tagSb.toString().contains("<emptyTag />")).toBe(true)
            expect(tagSb.toString().contains("<oneTag a=\"1&amp;2\">")).toBe(true)

            val appendInline = genCls.getDeclaredMethod(
                "appendInlineTag",
                StringBuilder::class.java,
                String::class.java,
                String::class.java,
                Map::class.java
            ).apply { isAccessible = true }
            appendInline.invoke(GenericUiAndroidManifestXmlGenerator, tagSb, "    ", "inlineEmpty", emptyMap<String, String>())
            expect(tagSb.toString().contains("<inlineEmpty />")).toBe(true)

            val renderIntent = genCls.getDeclaredMethod(
                "renderIntentElement",
                StringBuilder::class.java,
                String::class.java,
                String::class.java,
                GenericUiAndroidIntentFilterSpec::class.java,
                Boolean::class.javaPrimitiveType,
                Map::class.java
            ).apply { isAccessible = true }
            val intentSb = StringBuilder()
            renderIntent.invoke(
                GenericUiAndroidManifestXmlGenerator,
                intentSb,
                "    ",
                "intent",
                GenericUiAndroidIntentFilterSpec(),
                false,
                emptyMap<String, String>()
            )
            expect(intentSb.toString().contains("<intent>")).toBe(true)
        } finally {
            tempDir.deleteRecursively()
        }
    }
}
