package com.nexustools.genericui.plugin

import com.nexustools.genericui.plugin.nativebuild.GenericUiArchiveExtractor
import com.nexustools.genericui.plugin.nativebuild.GenericUiCompileJniTask
import com.nexustools.genericui.plugin.nativebuild.GenericUiFetchNativeSourceArchiveTask
import com.nexustools.genericui.plugin.nativebuild.GenericUiJniToolchainResolver
import com.nexustools.genericui.plugin.nativebuild.GenericUiNativeBuildResolver
import com.sun.net.httpserver.HttpServer
import org.gradle.api.Project
import org.gradle.api.internal.project.ProjectInternal
import org.gradle.api.tasks.testing.Test as GradleTestTask
import org.gradle.testfixtures.ProjectBuilder
import java.io.ByteArrayOutputStream
import java.io.File
import java.net.InetSocketAddress
import java.net.URLClassLoader
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.charset.StandardCharsets
import java.nio.file.Files
import java.util.Properties
import java.util.jar.JarEntry
import java.util.jar.JarFile
import java.util.jar.JarOutputStream
import java.util.zip.GZIPOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipFile
import java.util.zip.ZipOutputStream
import javax.tools.ToolProvider
import com.nexustools.knode.jest.dsl.JestSuite
import com.nexustools.knode.jest.dsl.JestSuiteNode
import com.nexustools.knode.jest.dsl.jestSuite
import com.nexustools.knode.jest.dsl.expect

private data class ZipEntryOffsetInfo(
    val compressionMethod: Int,
    val dataOffset: Long
)
private fun compileAndInvokeJavaBridge(
    workDir: File,
    sharedLibFile: File,
    a: Int,
    b: Int
): Int {
    val compiler = ToolProvider.getSystemJavaCompiler()
        ?: error("System Java compiler is required to verify JNI native execution.")
    val javaSrcDir = File(workDir, "java-bridge-src-${System.nanoTime()}").apply { mkdirs() }
    val javaClassDir = File(workDir, "java-bridge-classes-${System.nanoTime()}").apply { mkdirs() }
    val bridgeSource = File(javaSrcDir, "com/example/GenericUiJniTestBridge.java").apply {
        parentFile.mkdirs()
        writeText(
            """
            package com.example;

            public final class GenericUiJniTestBridge {
                public static native int compute(int a, int b);

                public static int loadAndCompute(String libraryPath, int a, int b) {
                    System.load(libraryPath);
                    return compute(a, b);
                }
            }
            """.trimIndent() + "\n"
        )
    }
    val rc = compiler.run(null, null, null, "-d", javaClassDir.absolutePath, bridgeSource.absolutePath)
    expect(rc).toEqual(0)

    // Copy shared library to an isolated per-invocation file so Windows DLL locks on loaded modules
    // do not block incremental re-linking of build/intermediates/genericui_jni/host/<os>-<arch>/*.
    val isolatedLibCopy = File(javaClassDir, sharedLibFile.name)
    sharedLibFile.copyTo(isolatedLibCopy, overwrite = true)

    URLClassLoader(arrayOf(javaClassDir.toURI().toURL()), null).use { loader ->
        val cls = Class.forName("com.example.GenericUiJniTestBridge", true, loader)
        val method = cls.getMethod(
            "loadAndCompute",
            String::class.java,
            Int::class.javaPrimitiveType,
            Int::class.javaPrimitiveType
        )
        return method.invoke(null, isolatedLibCopy.absolutePath, a, b) as Int
    }
}
private fun verifySharedLibraryElf16Kb(
    bytes: ByteArray,
    expectedEiClass: Int,
    expectedMachine: Int,
    abiLabel: String,
    expectedSymbol: String
) {
    expect(bytes.size >= 64).toBe(true)
    expect(bytes[0]).toEqual(0x7F.toByte())
    expect(bytes[1]).toEqual('E'.code.toByte())
    expect(bytes[2]).toEqual('L'.code.toByte())
    expect(bytes[3]).toEqual('F'.code.toByte())
    expect(bytes[4].toInt() and 0xFF).toEqual(expectedEiClass)
    expect(bytes[5].toInt() and 0xFF).toEqual(1)

    val buf = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
    val eType = buf.getShort(16).toInt() and 0xFFFF
    val eMachine = buf.getShort(18).toInt() and 0xFFFF
    expect(eType).toEqual(3)
    expect(eMachine).toEqual(expectedMachine)

    var ptLoadCount = 0
    if (expectedEiClass == 2) {
        val phOff = buf.getLong(32).toInt()
        val phEntSize = buf.getShort(54).toInt() and 0xFFFF
        val phNum = buf.getShort(56).toInt() and 0xFFFF
        expect(phNum > 0).toBe(true)
        for (i in 0 until phNum) {
            val base = phOff + i * phEntSize
            val pType = buf.getInt(base)
            if (pType == 1) { // PT_LOAD
                ptLoadCount++
                val pAlign = buf.getLong(base + 48)
                expect(pAlign).toEqual(16384L)
            }
        }
    } else {
        val phOff = buf.getInt(28)
        val phEntSize = buf.getShort(42).toInt() and 0xFFFF
        val phNum = buf.getShort(44).toInt() and 0xFFFF
        expect(phNum > 0).toBe(true)
        for (i in 0 until phNum) {
            val base = phOff + i * phEntSize
            val pType = buf.getInt(base)
            if (pType == 1) { // PT_LOAD
                ptLoadCount++
                val pAlign = buf.getInt(base + 28).toLong() and 0xFFFFFFFFL
                expect(pAlign).toEqual(16384L)
            }
        }
    }
    expect(ptLoadCount > 0).toBe(true)

    val asciiScan = String(bytes, StandardCharsets.ISO_8859_1)
    expect(asciiScan.contains(expectedSymbol)).toBe(true)
}
private fun readZipEntryPayloadOffsets(zipFile: File): Map<String, ZipEntryOffsetInfo> {
    val bytes = zipFile.readBytes()
    val buf = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
    var eocdOffset = -1
    val minStart = maxOf(0, bytes.size - 65557)
    for (i in (bytes.size - 22) downTo minStart) {
        if (buf.getInt(i) == 0x06054b50) {
            eocdOffset = i
            break
        }
    }
    expect(eocdOffset >= 0).toBe(true)
    val totalEntries = buf.getShort(eocdOffset + 10).toInt() and 0xFFFF
    var cdOffset = buf.getInt(eocdOffset + 16)

    val result = linkedMapOf<String, ZipEntryOffsetInfo>()
    repeat(totalEntries) {
        expect(buf.getInt(cdOffset)).toEqual(0x02014b50)
        val method = buf.getShort(cdOffset + 10).toInt() and 0xFFFF
        val nameLen = buf.getShort(cdOffset + 28).toInt() and 0xFFFF
        val extraLen = buf.getShort(cdOffset + 30).toInt() and 0xFFFF
        val commentLen = buf.getShort(cdOffset + 32).toInt() and 0xFFFF
        val lfhOffset = buf.getInt(cdOffset + 42).toLong() and 0xFFFFFFFFL
        val name = String(bytes, cdOffset + 46, nameLen, StandardCharsets.UTF_8)

        val lfhOffInt = lfhOffset.toInt()
        expect(buf.getInt(lfhOffInt)).toEqual(0x04034b50)
        val lfhNameLen = buf.getShort(lfhOffInt + 26).toInt() and 0xFFFF
        val lfhExtraLen = buf.getShort(lfhOffInt + 28).toInt() and 0xFFFF
        val dataOffset = lfhOffset + 30L + lfhNameLen + lfhExtraLen

        result[name] = ZipEntryOffsetInfo(method, dataOffset)
        cdOffset += 46 + nameLen + extraLen + commentLen
    }
    return result
}
private fun buildZipArchive(entries: Map<String, ByteArray>): ByteArray {
    val baos = ByteArrayOutputStream()
    ZipOutputStream(baos).use { zos ->
        for ((path, content) in entries) {
            zos.putNextEntry(ZipEntry(path))
            zos.write(content)
            zos.closeEntry()
        }
    }
    return baos.toByteArray()
}
private fun buildTarGzArchive(entries: Map<String, ByteArray>): ByteArray {
    val baos = ByteArrayOutputStream()
    GZIPOutputStream(baos).use { gzos ->
        for ((path, content) in entries) {
            val nameBytes = path.toByteArray(StandardCharsets.UTF_8)
            require(nameBytes.size <= 100) { "Test tar path exceeds 100 bytes: $path" }
            val header = ByteArray(512)
            System.arraycopy(nameBytes, 0, header, 0, nameBytes.size)
            writeAsciiOctal(header, 100, 8, 0b110_100_100) // 0644
            writeAsciiOctal(header, 108, 8, 0)
            writeAsciiOctal(header, 116, 8, 0)
            writeAsciiOctal(header, 124, 12, content.size.toLong())
            writeAsciiOctal(header, 136, 12, 1700000000L)
            for (i in 148 until 156) header[i] = ' '.code.toByte()
            header[156] = '0'.code.toByte()
            System.arraycopy("ustar\u0000".toByteArray(StandardCharsets.US_ASCII), 0, header, 257, 6)
            System.arraycopy("00".toByteArray(StandardCharsets.US_ASCII), 0, header, 263, 2)
            var sum = 0
            for (b in header) sum += (b.toInt() and 0xFF)
            val chk = sum.toString(8).padStart(6, '0')
            System.arraycopy(chk.toByteArray(StandardCharsets.US_ASCII), 0, header, 148, 6)
            header[154] = 0
            header[155] = ' '.code.toByte()

            gzos.write(header)
            gzos.write(content)
            val rem = content.size % 512
            if (rem != 0) {
                gzos.write(ByteArray(512 - rem))
            }
        }
        gzos.write(ByteArray(1024))
    }
    return baos.toByteArray()
}
private fun writeAsciiOctal(buf: ByteArray, offset: Int, length: Int, value: Long) {
    val digitsLen = length - 1
    val oct = value.toString(8).padStart(digitsLen, '0')
    val bytes = oct.takeLast(digitsLen).toByteArray(StandardCharsets.US_ASCII)
    System.arraycopy(bytes, 0, buf, offset, bytes.size)
    buf[offset + digitsLen] = 0
}

@JestSuite
val genericUiJniBuildSystemSuite: JestSuiteNode = jestSuite("GenericUiJniBuildSystemTest") {

    it("testDslScopesMergingAndGradleTaskWiring", timeoutMs = 60_000L) {

        val projectDir = Files.createTempDirectory("genericui_jni_dsl_test").toFile()
        try {
            File(projectDir, "native").mkdirs()
            File(projectDir, "native/probe.c").writeText("int probe(void) { return 1; }\n")
            File(projectDir, "native/probe.h").writeText("int probe(void);\n")
            File(projectDir, "native/probe.def").writeText("headers = probe.h\n")
            File(projectDir, "native/swing.c").writeText("int swing_only(void) { return 2; }\n")
            File(projectDir, "native/CMakeLists.txt").writeText("cmake_minimum_required(VERSION 3.18)\nproject(cmprobe C)\n")
            File(projectDir, "prebuilts/global/arm64-v8a").mkdirs()

            val project = ProjectBuilder.builder().withProjectDir(projectDir).build()
            project.pluginManager.apply("com.nexustools.genericui")
            val ext = project.extensions.getByType(GenericUiExtension::class.java)

            ext.backends {
                android(true)
                swing(true)
                macos(true)
                windows(true)
                gtk(true)
                ios(true)
            }

            ext.jni {
                jniLibsDirs("prebuilts/global")
                library("probe") {
                    sources("native/probe.c")
                    includeDirs("native")
                    defines("BASE=1")
                    abis("arm64-v8a", "armeabi-v7a")
                    cStandard = "c11"
                    cppStandard = "c++17"
                    pageSize16Kb = true
                }
                cmake("cmprobe") {
                    listsFile("native/CMakeLists.txt")
                    arguments("-DFOO=ON")
                }
            }
            ext.cinterops {
                create("nativeprobe") {
                    defFile("native/probe.def")
                    packageName("com.example.nativeprobe")
                    headers("native/probe.h")
                    includeDirs("native")
                    compilerOpts("-DTEST_OPT=1")
                    extraOpts("-verbose")
                }
            }
            ext.nativeLibraries {
                link("m", "-Wl,-z,now")
            }

            ext.android {
                jni {
                    library("probe") {
                        defines("ANDROID_EXTRA=2")
                        androidLinkLibraries("log")
                        abis("arm64-v8a", "armeabi-v7a", "x86_64", "x86")
                    }
                }
                nativeLibraries { link("android") }
            }
            ext.swing {
                jni {
                    library("swing_only") {
                        sources("native/swing.c")
                    }
                }
            }
            ext.nativeDesktopCommon {
                nativeLibraries { link("pthread") }
            }
            ext.macos {
                nativeLibraries { linkerOpts("-framework", "CoreFoundation") }
            }
            ext.windows {
                nativeLibraries { link("winmm") }
            }
            ext.linuxCommon {
                nativeLibraries { link("dl") }
            }
            ext.iosCommon {
                nativeLibraries { linkerOpts("-framework", "Foundation") }
            }

            (project as ProjectInternal).evaluate()

            val mergedLibs = GenericUiNativeBuildResolver.resolveJniLibraries(project, ext)
            val probe = mergedLibs.first { it.name == "probe" }
            expect(probe.defines["BASE"]).toEqual("1")
            expect(probe.defines["ANDROID_EXTRA"]).toEqual("2")
            expect(probe.androidLinkLibraries.contains("log")).toBe(true)
            expect(probe.abis).toEqual(listOf("arm64-v8a", "armeabi-v7a", "x86_64", "x86"))
            expect(probe.buildHostLibraryForTests).toBe(true)
            expect(probe.bundleInSwingJar).toBe(true)
            expect(probe.buildAndroidLibraries).toBe(true)

            val swingOnly = mergedLibs.first { it.name == "swing_only" }
            expect(swingOnly.buildAndroidLibraries).toBe(false)
            expect(swingOnly.buildHostLibraryForTests).toBe(true)
            expect(swingOnly.bundleInSwingJar).toBe(true)

            val mergedCmake = GenericUiNativeBuildResolver.resolveJniCmakes(project, ext).first { it.name == "cmprobe" }
            expect(mergedCmake.arguments.contains("-DFOO=ON")).toBe(true)

            val prebuiltPaths = GenericUiNativeBuildResolver.resolveJniLibsDirPaths(project, ext)
            expect(prebuiltPaths.any { File(it).name == "global" }).toBe(true)

            val fetchTask = project.tasks.getByName("fetchGenericUiNativeSources") as GenericUiFetchNativeSourceArchiveTask
            val compileTask = project.tasks.getByName("compileGenericUiJniLibraries") as GenericUiCompileJniTask
            expect(compileTask.taskDependencies.getDependencies(compileTask).contains(fetchTask)).toBe(true)

            val apkTasks = project.tasks.matching {
                it.name.startsWith("packageGenericUiAndroid") && it.name.endsWith("Apk")
            }.toList()
            expect(apkTasks.isNotEmpty()).toBe(true)
            apkTasks.forEach { apkTask ->
                expect(apkTask.taskDependencies.getDependencies(apkTask).contains(compileTask)).toBe(true)
            }

            val jarTasks = project.tasks.matching {
                it.name.startsWith("packageGenericUiSwing") && it.name.endsWith("Jar")
            }.toList()
            expect(jarTasks.isNotEmpty()).toBe(true)
            jarTasks.forEach { jarTask ->
                expect(jarTask.taskDependencies.getDependencies(jarTask).contains(compileTask)).toBe(true)
            }

            // Register a KJestExecTask after plugin evaluation to verify configureEach wiring for
            // jestJvm / jestAndroid / jestElectricRunnerSwing / jestElectricRunnerAndroid.
            val syntheticUnitTest = project.tasks.create("jestAndroid", com.nexustools.knode.jest.gradle.KJestExecTask::class.java)
            expect(syntheticUnitTest.taskDependencies.getDependencies(syntheticUnitTest).contains(compileTask)).toBe(true)
            syntheticUnitTest.extraJvmArgs.finalizeValue()
            syntheticUnitTest.environmentVariables.finalizeValue()
            val expectedHostDir = project.layout.buildDirectory.dir(
                "intermediates/genericui_jni/host/${GenericUiJniToolchainResolver.hostOsArchTag()}"
            ).get().asFile.absolutePath
            val libPath = syntheticUnitTest.extraJvmArgs.getOrElse(emptyList())
                .firstOrNull { it.startsWith("-Djava.library.path=") }
                ?.removePrefix("-Djava.library.path=")
                .orEmpty()
            expect(libPath.contains(expectedHostDir)).toBe(true)
            expect(syntheticUnitTest.environmentVariables.getOrElse(emptyMap()).values.any { it.contains(expectedHostDir) }).toBe(true)
        } finally {
            projectDir.deleteRecursively()
        }

    }


    it("testRemoteSourceArchiveFetchShaVerificationOfflineReuseAndKonanDepCache", timeoutMs = 60_000L) {

        val tempDir = Files.createTempDirectory("genericui_archive_fetch_test").toFile()
        try {
            val archiveEntries = linkedMapOf(
                "libprobe-1.2.3/include/probe_math.h" to
                    "#pragma once\nint probe_triple(int x);\n".toByteArray(StandardCharsets.UTF_8),
                "libprobe-1.2.3/src/probe_math.c" to
                    "#include \"probe_math.h\"\nint probe_triple(int x) { return x * 3; }\n".toByteArray(StandardCharsets.UTF_8),
                "libprobe-1.2.3/src/probe_demo.c" to
                    "#error demo should be excluded\n".toByteArray(StandardCharsets.UTF_8)
            )
            val tarGzBytes = buildTarGzArchive(archiveEntries)
            val validSha256 = GenericUiArchiveExtractor.sha256Hex(tarGzBytes)

            val konanMockZipBytes = buildZipArchive(
                linkedMapOf(
                    "target-sysroot-1-testmock/usr/lib/aarch64-linux-android/24/crtbegin_so.o" to
                        byteArrayOf(0x7F, 'E'.code.toByte(), 'L'.code.toByte(), 'F'.code.toByte())
                )
            )

            val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
            server.createContext("/libprobe-1.2.3.tar.gz") { exchange ->
                exchange.sendResponseHeaders(200, tarGzBytes.size.toLong())
                exchange.responseBody.use { it.write(tarGzBytes) }
            }
            server.createContext("/konan/target-sysroot-1-testmock.zip") { exchange ->
                exchange.sendResponseHeaders(200, konanMockZipBytes.size.toLong())
                exchange.responseBody.use { it.write(konanMockZipBytes) }
            }
            server.start()

            val port = server.address.port
            val baseUrl = "http://127.0.0.1:$port"
            val gradleUserHome = File(tempDir, "gradle-home")
            val projectDir = File(tempDir, "project").apply { mkdirs() }

            // 1. Mismatched SHA-256 must fail strictly.
            val badProject = ProjectBuilder.builder()
                .withProjectDir(projectDir)
                .withGradleUserHomeDir(gradleUserHome)
                .build()
            badProject.pluginManager.apply("com.nexustools.genericui")
            val badExt = badProject.extensions.getByType(GenericUiExtension::class.java)
            badExt.jni {
                library("remoteprobe") {
                    sourceArchive(
                        url = "$baseUrl/libprobe-1.2.3.tar.gz",
                        sha256 = "0000000000000000000000000000000000000000000000000000000000000000",
                        stripComponents = 1
                    )
                    archiveSources("src/*.c")
                    exclude("src/*_demo.c")
                }
            }
            (badProject as ProjectInternal).evaluate()
            val badFetch = badProject.tasks.getByName("fetchGenericUiNativeSources") as GenericUiFetchNativeSourceArchiveTask
            var caughtFailure1: Throwable? = null
            try {
                badFetch.fetchSources()
            } catch (t: Throwable) {
                caughtFailure1 = t
            }
            expect(caughtFailure1 is Exception).toBe(true)

            // 2. Valid SHA-256 downloads, extracts with stripComponents=1, and writes manifest.
            val goodProject = ProjectBuilder.builder()
                .withProjectDir(projectDir)
                .withGradleUserHomeDir(gradleUserHome)
                .build()
            goodProject.pluginManager.apply("com.nexustools.genericui")
            val goodExt = goodProject.extensions.getByType(GenericUiExtension::class.java)
            goodExt.jni {
                library("remoteprobe") {
                    sourceArchive(
                        url = "$baseUrl/libprobe-1.2.3.tar.gz",
                        sha256 = validSha256,
                        stripComponents = 1
                    )
                    archiveSources("src/*.c")
                    exclude("src/*_demo.c")
                    archiveIncludeDirs("include")
                }
            }
            (goodProject as ProjectInternal).evaluate()
            val goodFetch = goodProject.tasks.getByName("fetchGenericUiNativeSources") as GenericUiFetchNativeSourceArchiveTask
            goodFetch.fetchSources()

            val manifestFile = goodFetch.sourcesManifestFile.get().asFile
            val mappedPaths = manifestFile.readLines(StandardCharsets.UTF_8)
                .filter { it.contains('\t') }
                .associate { line ->
                    val parts = line.split('\t', limit = 2)
                    parts[0] to parts[1]
                }
            val extractedRoot = mappedPaths["remoteprobe"]
            expect(extractedRoot).toBeNotNull(); if (extractedRoot == null) throw AssertionError("Expected extractedRoot to be non-null")
            expect(File(extractedRoot, "include/probe_math.h").isFile).toBe(true)
            expect(File(extractedRoot, "src/probe_math.c").isFile).toBe(true)

            // 3. Test Konan dependency resolver download & caching against HttpServer.
            val mockKonanDeps = File(tempDir, "konan-deps").apply { mkdirs() }
            val downloadedDep = GenericUiJniToolchainResolver.ensureKonanDependencyDir(
                depsDir = mockKonanDeps,
                depName = "target-sysroot-1-testmock",
                fallbackPrefix = "target-sysroot-",
                fallbackSuffix = "-testmock",
                dependenciesUrl = "$baseUrl/konan",
                allowNetworkDownload = true
            )
            expect(downloadedDep).toBeNotNull(); if (downloadedDep == null) throw AssertionError("Expected downloadedDep to be non-null")
            expect(File(downloadedDep, "usr/lib/aarch64-linux-android/24/crtbegin_so.o").isFile).toBe(true)

            // 4. Stop HTTP server and verify both tasks work offline from cache.
            server.stop(0)

            goodFetch.fetchSources()
            expect(File(extractedRoot, "src/probe_math.c").isFile).toBe(true)

            val offlineDep = GenericUiJniToolchainResolver.ensureKonanDependencyDir(
                depsDir = mockKonanDeps,
                depName = "target-sysroot-1-testmock",
                fallbackPrefix = "target-sysroot-",
                fallbackSuffix = "-testmock",
                dependenciesUrl = "$baseUrl/konan",
                allowNetworkDownload = false
            )
            expect(offlineDep).toBeNotNull(); if (offlineDep == null) throw AssertionError("Expected offlineDep to be non-null")
            expect(offlineDep.absolutePath).toEqual(downloadedDep.absolutePath)
        } finally {
            tempDir.deleteRecursively()
        }

    }


    it("testRealAndroid4Abi16KbElfAndHostDllCompilationIncrementalCacheAndJvmInvocation", timeoutMs = 60_000L) {

        val tempDir = Files.createTempDirectory("genericui_real_native_compile_test").toFile()
        try {
            val gradleUserHome = File(System.getProperty("user.home"), ".gradle")
            val projectDir = File(tempDir, "consumer-app").apply { mkdirs() }
            File(projectDir, "native/include").mkdirs()
            File(projectDir, "native/src").mkdirs()

            File(projectDir, "native/include/calc_math.h").writeText(
                """
                #pragma once
                int calc_weighted(int a, int b);
                """.trimIndent() + "\n"
            )
            val calcMathC = File(projectDir, "native/src/calc_math.c").apply {
                writeText(
                    """
                    #include "calc_math.h"
                    int calc_weighted(int a, int b) {
                        return a + b;
                    }
                    """.trimIndent() + "\n"
                )
            }
            val calcJniC = File(projectDir, "native/src/calc_jni.c").apply {
                writeText(
                    """
                    #include <jni.h>
                    #include "calc_math.h"

                    JNIEXPORT jint JNICALL JNI_OnLoad(JavaVM* vm, void* reserved) {
                        (void)vm;
                        (void)reserved;
                        return JNI_VERSION_1_6;
                    }

                    JNIEXPORT jint JNICALL Java_com_example_GenericUiJniTestBridge_compute(
                        JNIEnv* env, jclass cls, jint a, jint b
                    ) {
                        (void)env;
                        (void)cls;
                        return (jint)calc_weighted((int)a, (int)b);
                    }
                    """.trimIndent() + "\n"
                )
            }
            // Excluded demo file containing intentional error so glob exclusion is proved real.
            File(projectDir, "native/src/calc_demo.c").writeText("#error calc_demo.c must be excluded\n")

            val project = ProjectBuilder.builder()
                .withProjectDir(projectDir)
                .withGradleUserHomeDir(gradleUserHome)
                .build()
            project.pluginManager.apply("com.nexustools.genericui")
            val ext = project.extensions.getByType(GenericUiExtension::class.java)
            ext.backends {
                android(true)
                swing(true)
            }
            ext.jni {
                library("calcnative") {
                    sources("native/src/*.c")
                    exclude("native/src/*_demo.c")
                    includeDirs("native/include")
                    defines("PROBE_FACTOR=1")
                    abis("arm64-v8a", "armeabi-v7a", "x86_64", "x86")
                    pageSize16Kb = true
                    buildHostLibraryForTests = true
                    bundleInSwingJar = true
                    generateJniHeaders = false
                }
            }
            (project as ProjectInternal).evaluate()

            val fetchTask = project.tasks.getByName("fetchGenericUiNativeSources") as GenericUiFetchNativeSourceArchiveTask
            fetchTask.fetchSources()

            val compileTask = project.tasks.getByName("compileGenericUiJniLibraries") as GenericUiCompileJniTask
            compileTask.compileAll()

            // 1. Verify all 4 Android ABI .so outputs, ELF machine types, 16KB PT_LOAD alignment, and JNI export symbol.
            val androidOut = File(project.layout.buildDirectory.asFile.get(), "intermediates/genericui_jni/android")
            val expectedMachines = mapOf(
                "arm64-v8a" to (2 to 183),    // ELF64, EM_AARCH64
                "armeabi-v7a" to (1 to 40),   // ELF32, EM_ARM
                "x86_64" to (2 to 62),        // ELF64, EM_X86_64
                "x86" to (1 to 3)             // ELF32, EM_386
            )
            for ((abi, classAndMachine) in expectedMachines) {
                val soFile = File(androidOut, "$abi/libcalcnative.so")
                expect(soFile.isFile && soFile.length() > 0L).toBe(true)
                val bytes = soFile.readBytes()
                verifySharedLibraryElf16Kb(
                    bytes = bytes,
                    expectedEiClass = classAndMachine.first,
                    expectedMachine = classAndMachine.second,
                    abiLabel = abi,
                    expectedSymbol = "Java_com_example_GenericUiJniTestBridge_compute"
                )
            }

            // 2. Verify host shared library + bundle manifest + real JVM invocation via System.load!
            val hostTag = GenericUiJniToolchainResolver.hostOsArchTag()
            val mappedHostName = GenericUiJniToolchainResolver.mapHostLibraryName("calcnative")
            val hostLibFile = File(
                project.layout.buildDirectory.asFile.get(),
                "intermediates/genericui_jni/host/$hostTag/$mappedHostName"
            )
            expect(hostLibFile.isFile && hostLibFile.length() > 0L).toBe(true)
            val bundleManifest = compileTask.hostBundleManifestFile.get().asFile.readText()
            expect(bundleManifest.contains("$hostTag\t${hostLibFile.absolutePath}\ttrue")).toBe(true)

            expect(compileAndInvokeJavaBridge(tempDir, hostLibFile, 19, 23)).toEqual(42)

            // 3. Verify incremental `.o` cache keeps object files untouched on rerun, then recompiles only modified TU.
            val arm64ObjDir = File(
                project.layout.buildDirectory.asFile.get(),
                "intermediates/genericui_jni/calcnative/android-arm64-v8a/obj"
            )
            val objFiles = arm64ObjDir.listFiles()?.filter { it.isFile && it.name.endsWith(".o") }.orEmpty()
            expect(objFiles.size).toEqual(2)
            val mathObj = objFiles.first { it.name.contains("calc_math") }
            val jniObj = objFiles.first { it.name.contains("calc_jni") }
            val sentinelMtime = 1_600_000_000_000L
            expect(mathObj.setLastModified(sentinelMtime)).toBe(true)
            expect(jniObj.setLastModified(sentinelMtime)).toBe(true)

            compileTask.compileAll()
            expect(mathObj.lastModified()).toEqual(sentinelMtime)
            expect(jniObj.lastModified()).toEqual(sentinelMtime)

            // Modify ONLY calc_math.c and verify calc_math.o updates while calc_jni.o remains cached + output reflects change.
            calcMathC.writeText(
                """
                #include "calc_math.h"
                int calc_weighted(int a, int b) {
                    return a + b + 100;
                }
                """.trimIndent() + "\n"
            )
            compileTask.compileAll()
            expect(mathObj.lastModified() > sentinelMtime).toBe(true)
            expect(jniObj.lastModified()).toEqual(sentinelMtime)

            val updatedHostLib = File(tempDir, "calcnative-v2-$mappedHostName")
            hostLibFile.copyTo(updatedHostLib, overwrite = true)
            expect(compileAndInvokeJavaBridge(tempDir, updatedHostLib, 19, 23)).toEqual(142)

            // 4. Verify bundled fallback OpenJDK-compatible jni.h / jni_md.h headers compile C JNI cleanly.
            val fallbackDir = File(tempDir, "bundled-jni-headers")
            val (bundledInc, bundledMd) = GenericUiJniToolchainResolver.extractBundledJniHeaders(fallbackDir)
            expect(File(bundledInc, "jni.h").isFile).toBe(true)
            expect(File(bundledMd, "jni_md.h").isFile).toBe(true)
            val hostTc = GenericUiJniToolchainResolver.resolveHostToolchain(projectDir, gradleUserHome)
            val bundledProbeOut = File(tempDir, "bundled-hdr-probe-$mappedHostName")
            val bundledObj = File(tempDir, "bundled_jni.o")
            val bundledMathObj = File(tempDir, "bundled_math.o")
            val baseArgs = hostTc.buildCompileArgs(isCpp = false).filterNot {
                it == "-I${hostTc.jniIncludeDir.absolutePath}" || it == "-I${hostTc.jniMdIncludeDir.absolutePath}"
            }
            fun compileWithBundledHeaders(src: File, objOut: File) {
                val cmd = buildList {
                    add(hostTc.clang.absolutePath)
                    addAll(baseArgs)
                    add("-I${File(projectDir, "native/include").absolutePath}")
                    add("-I${bundledInc.absolutePath}")
                    add("-I${bundledMd.absolutePath}")
                    add("-c")
                    add(src.absolutePath)
                    add("-o")
                    add(objOut.absolutePath)
                }
                val p = ProcessBuilder(cmd).redirectErrorStream(true).start()
                val out = p.inputStream.bufferedReader().readText()
                expect(p.waitFor()).toEqual(0)
            }
            compileWithBundledHeaders(calcJniC, bundledObj)
            compileWithBundledHeaders(calcMathC, bundledMathObj)
            val linkCmd = hostTc.buildLinkCommand(
                hasCpp = false,
                objectFiles = listOf(bundledObj, bundledMathObj),
                userLinkerFlags = emptyList(),
                userLinkLibraries = emptyList(),
                outputSharedLib = bundledProbeOut
            )
            val proc = ProcessBuilder(linkCmd).redirectErrorStream(true).start()
            val procOut = proc.inputStream.bufferedReader().readText()
            expect(proc.waitFor()).toEqual(0)
            expect(bundledProbeOut.isFile && bundledProbeOut.length() > 0L).toBe(true)
        } finally {
            tempDir.deleteRecursively()
        }

    }


    it("testAndroidApkJniLibs16KbAlignmentAndSwingJarNativeBundling", timeoutMs = 60_000L) {

        val tempDir = Files.createTempDirectory("genericui_apk_jar_jni_pkg_test").toFile()
        try {
            val gradleUserHome = File(System.getProperty("user.home"), ".gradle")
            val projectDir = File(tempDir, "app").apply { mkdirs() }

            // Create minimal C JNI source that builds for both Android and Host.
            File(projectDir, "native").mkdirs()
            File(projectDir, "native/bridge.c").writeText(
                """
                #include <jni.h>
                JNIEXPORT jint JNICALL Java_com_example_PkgProbe_ping(JNIEnv* env, jclass cls) {
                    (void)env;
                    (void)cls;
                    return 77;
                }
                """.trimIndent() + "\n"
            )
            File(projectDir, "native/host_excluded.c").writeText(
                """
                #include <jni.h>
                JNIEXPORT jint JNICALL Java_com_example_PkgProbe_ex(JNIEnv* env, jclass cls) {
                    (void)env;
                    (void)cls;
                    return 11;
                }
                """.trimIndent() + "\n"
            )

            // Stage prebuilt .so files across src/androidMain/jniLibs, src/android/jniLibs, and configured jniLibsDirs.
            val mainJniSo = File(projectDir, "src/androidMain/jniLibs/arm64-v8a/libprebuilt_main.so")
            val altJniSo = File(projectDir, "src/android/jniLibs/arm64-v8a/libprebuilt_alt.so")
            val customJniSo = File(projectDir, "custom-jnilibs/arm64-v8a/libcustom_dir.so")
            val filteredOutSo = File(projectDir, "custom-jnilibs/x86/libfiltered_out.so")
            listOf(mainJniSo, altJniSo, customJniSo, filteredOutSo).forEachIndexed { idx, file ->
                file.parentFile.mkdirs()
                file.writeBytes(
                    byteArrayOf(0x7F, 'E'.code.toByte(), 'L'.code.toByte(), 'F'.code.toByte()) +
                        ByteArray(256) { (idx + it).toByte() }
                )
            }

            // Minimal compiled Java class for Swing JAR + APK dex packaging inputs.
            val classesDir = File(projectDir, "build/classes/kotlin/jvm/main").apply { mkdirs() }
            JarOutputStream(File(tempDir, "dummy-lib.jar").outputStream()).use { jos ->
                jos.putNextEntry(JarEntry("com/example/Dummy.class"))
                jos.write(byteArrayOf(0xCA.toByte(), 0xFE.toByte(), 0xBA.toByte(), 0xBE.toByte()))
                jos.closeEntry()
            }
            File(classesDir, "Main.class").writeBytes(
                byteArrayOf(0xCA.toByte(), 0xFE.toByte(), 0xBA.toByte(), 0xBE.toByte())
            )

            val project = ProjectBuilder.builder()
                .withProjectDir(projectDir)
                .withGradleUserHomeDir(gradleUserHome)
                .build()
            project.pluginManager.apply("com.nexustools.genericui")
            val ext = project.extensions.getByType(GenericUiExtension::class.java)
            ext.app {
                name = "ProbeApp"
                packageName = "com.example.probeapp"
            }
            ext.mainClass = "com.example.MainKt"
            ext.backends {
                android(true)
                swing(true)
            }
            ext.jni {
                jniLibsDirs("custom-jnilibs")
                library("compiledjni") {
                    sources("native/bridge.c")
                    abis("arm64-v8a", "x86")
                    pageSize16Kb = true
                    buildHostLibraryForTests = true
                    bundleInSwingJar = true
                    generateJniHeaders = false
                }
                library("excludedhost") {
                    sources("native/host_excluded.c")
                    buildAndroidLibraries = false
                    buildHostLibraryForTests = true
                    bundleInSwingJar = false
                    generateJniHeaders = false
                }
            }
            (project as ProjectInternal).evaluate()

            val fetchTask = project.tasks.getByName("fetchGenericUiNativeSources") as GenericUiFetchNativeSourceArchiveTask
            fetchTask.fetchSources()
            val compileTask = project.tasks.getByName("compileGenericUiJniLibraries") as GenericUiCompileJniTask
            compileTask.compileAll()

            val buildDir = project.layout.buildDirectory.asFile.get()

            // Verify Swing JAR native bundling (bundles bundleInSwingJar=true, excludes bundleInSwingJar=false).
            val hostTag = GenericUiJniToolchainResolver.hostOsArchTag()
            val includedMapped = GenericUiJniToolchainResolver.mapHostLibraryName("compiledjni")
            val excludedMapped = GenericUiJniToolchainResolver.mapHostLibraryName("excludedhost")
            val swingJarTask = project.tasks.matching {
                it.name.startsWith("packageGenericUiSwing") && it.name.endsWith("Jar")
            }.first() as GenericUiPackageSwingJarTask
            val swingEntries = swingJarTask.collectBundledNativeEntries(
                buildDir = buildDir,
                rootDir = projectDir
            )
            val expectedIncludeRes = "META-INF/native/$hostTag/$includedMapped"
            val expectedExcludeRes = "META-INF/native/$hostTag/$excludedMapped"
            expect(swingEntries.containsKey(expectedIncludeRes)).toBe(true)
            expect(swingEntries.containsKey(expectedExcludeRes)).toBe(false)

            val outJar = File(tempDir, "probe-swing-fat.jar")
            swingJarTask.buildFatSwingJar(
                inputJars = listOf(File(tempDir, "dummy-lib.jar")),
                mainClass = "com.example.MainKt",
                appTitle = "ProbeApp",
                appVersion = "1.0.0",
                outputJarFile = outJar,
                additionalEntries = swingEntries
            )
            expect(outJar.isFile && outJar.length() > 0L).toBe(true)
            JarFile(outJar).use { jar ->
                val entry = jar.getJarEntry(expectedIncludeRes)
                expect(entry).toBeNotNull(); if (entry == null) throw AssertionError("Expected entry to be non-null")
                expect(jar.getJarEntry(expectedExcludeRes)).toEqual(null)
                val jarBytes = jar.getInputStream(entry).use { it.readBytes() }
                val diskBytes = swingEntries.getValue(expectedIncludeRes).readBytes()
                expect(jarBytes.contentEquals(diskBytes)).toBe(true)
            }

            // Build unsigned APK via GenericUiPackageAndroidApkTask.assembleUnsignedApk staging all native sources.
            val apkTask = project.tasks.matching {
                it.name.startsWith("packageGenericUiAndroid") && it.name.endsWith("Apk")
            }.first() as GenericUiPackageAndroidApkTask
            expect(apkTask.jniLibsDirectories.get().any { File(it).name == "custom-jnilibs" }).toBe(true)
            expect(apkTask.pageSize16Kb.get()).toBe(true)

            val linkedApFile = File(tempDir, "linked.ap_")
            ZipOutputStream(linkedApFile.outputStream().buffered()).use { zos ->
                zos.putNextEntry(ZipEntry("AndroidManifest.xml"))
                zos.write(
                    """
                    <?xml version="1.0" encoding="utf-8"?>
                    <manifest xmlns:android="http://schemas.android.com/apk/res/android" package="com.example.probeapp">
                        <application android:label="ProbeApp" />
                    </manifest>
                    """.trimIndent().toByteArray(StandardCharsets.UTF_8)
                )
                zos.closeEntry()
                zos.putNextEntry(ZipEntry("resources.arsc"))
                zos.write(byteArrayOf(0x02, 0x00, 0x0C, 0x00, 0, 0, 0, 0, 0, 0, 0, 0))
                zos.closeEntry()
            }
            val dexOutDir = File(tempDir, "dex-out").apply { mkdirs() }
            File(dexOutDir, "classes.dex").writeBytes(
                byteArrayOf('d'.code.toByte(), 'e'.code.toByte(), 'x'.code.toByte(), '\n'.code.toByte(), '0'.code.toByte(), '3'.code.toByte(), '5'.code.toByte(), 0)
            )
            val apkOut = File(tempDir, "probe-16kb.apk")
            apkTask.assembleUnsignedApk(
                linkedApFile = linkedApFile,
                dexOutDir = dexOutDir,
                rootDir = projectDir,
                buildDir = buildDir,
                extractedAars = emptyList(),
                allInputJars = emptyList(),
                abiFilter = "arm64-v8a",
                unsignedApk = apkOut,
                extraJniLibsDirs = emptyList(),
                alignSoTo16Kb = true
            )
            expect(apkOut.isFile && apkOut.length() > 0L).toBe(true)

            ZipFile(apkOut).use { zip ->
                expect(zip.getEntry("lib/arm64-v8a/libprebuilt_main.so")).toBeNotNull()
                expect(zip.getEntry("lib/arm64-v8a/libprebuilt_alt.so")).toBeNotNull()
                expect(zip.getEntry("lib/arm64-v8a/libcustom_dir.so")).toBeNotNull()
                expect(zip.getEntry("lib/arm64-v8a/libcompiledjni.so")).toBeNotNull()
                expect(zip.getEntry("lib/x86/libcompiledjni.so")).toEqual(null)
            }

            // Parse raw ZIP local file headers to verify every STORED lib/**/*.so payload starts on a 16KB boundary!
            val offsets = readZipEntryPayloadOffsets(apkOut)
            val soOffsets = offsets.filterKeys { it.startsWith("lib/") && it.endsWith(".so") }
            expect(soOffsets.size).toEqual(4)
            for ((entryName, info) in soOffsets) {
                expect(info.compressionMethod).toEqual(0)
                expect(info.dataOffset % 16384L).toEqual(0L)
            }
        } finally {
            tempDir.deleteRecursively()
        }

    }
}
