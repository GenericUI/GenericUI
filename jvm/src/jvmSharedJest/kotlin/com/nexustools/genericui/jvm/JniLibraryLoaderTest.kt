package com.nexustools.genericui.jvm

import java.io.File
import java.net.URLClassLoader
import java.nio.file.Files
import java.util.Locale
import java.util.concurrent.Callable
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.jar.JarEntry
import java.util.jar.JarOutputStream
import com.nexustools.knode.jest.dsl.JestSuite
import com.nexustools.knode.jest.dsl.JestSuiteNode
import com.nexustools.knode.jest.dsl.jestSuite
import com.nexustools.knode.jest.dsl.expect

private object JniLibraryLoaderProbe {
    @JvmStatic
    external fun nativeAdd(a: Int, b: Int): Int
}

private fun compileRealHostSharedLibrary(
    sourceFile: File,
    outputFile: File,
    jniHeaders: Pair<File, File>?
) {
    val os = JniLibraryLoader.normalizedOsName()
    val arch = JniLibraryLoader.normalizedArchName()
    val konanDeps = File(System.getProperty("user.home"), ".konan/dependencies")
    val exeSuffix = if (os == "windows") ".exe" else ""

    val konanLlvm = konanDeps.listFiles()
        ?.filter { it.isDirectory && it.name.startsWith("llvm-") && File(it, "bin/clang$exeSuffix").isFile }
        ?.maxByOrNull { it.name }
    val konanClang = konanLlvm?.let { File(it, "bin/clang$exeSuffix") }

    val command = mutableListOf<String>()
    when (os) {
        "windows" -> {
            val mingw = konanDeps.listFiles()
                ?.firstOrNull { it.isDirectory && it.name.startsWith("msys2-mingw-w64-") }
            val compiler = konanClang ?: findOnPath("clang.exe", "gcc.exe")
                ?: error("No Windows C compiler available for JNI test.")
            command.add(compiler.absolutePath)
            if (konanClang != null && mingw != null) {
                val triple = if (arch == "aarch64") "aarch64-pc-windows-gnu" else "x86_64-pc-windows-gnu"
                command.add("-target")
                command.add(triple)
                command.add("--sysroot=${mingw.absolutePath}")
                command.add("-fuse-ld=lld")
            }
            command.add("-shared")
        }

        "macos" -> {
            val compiler = findOnPath("clang", "gcc", "cc") ?: konanClang
                ?: error("No macOS C compiler available for JNI test.")
            command.add(compiler.absolutePath)
            command.add("-dynamiclib")
            command.add("-fPIC")
        }

        else -> {
            val compiler = konanClang ?: findOnPath("clang", "gcc", "cc")
                ?: error("No Linux C compiler available for JNI test.")
            command.add(compiler.absolutePath)
            command.add("-shared")
            command.add("-fPIC")
        }
    }

    if (jniHeaders != null) {
        command.add("-I${jniHeaders.first.absolutePath}")
        command.add("-I${jniHeaders.second.absolutePath}")
    }
    command.add("-O2")
    command.add(sourceFile.absolutePath)
    command.add("-o")
    command.add(outputFile.absolutePath)

    val process = ProcessBuilder(command)
        .redirectErrorStream(true)
        .start()
    val output = process.inputStream.bufferedReader().readText()
    val exitCode = process.waitFor()
    expect(exitCode).toEqual(0)
}
private fun findHostJniHeaders(): Pair<File, File>? {
    val mdSubdir = when (JniLibraryLoader.normalizedOsName()) {
        "windows" -> "win32"
        "macos" -> "darwin"
        else -> "linux"
    }
    val candidates = LinkedHashSet<File>()
    fun addHome(home: String?) {
        if (home.isNullOrBlank()) return
        val dir = File(home.trim())
        candidates.add(File(dir, "include"))
        dir.parentFile?.let { candidates.add(File(it, "include")) }
    }
    addHome(System.getenv("JAVA_HOME"))
    addHome(System.getProperty("java.home"))

    val userHome = System.getProperty("user.home").orEmpty()
    val roots = listOfNotNull(
        System.getenv("GRADLE_USER_HOME")?.takeIf { it.isNotBlank() }?.let { File(it, "jdks") },
        if (userHome.isNotEmpty()) File(userHome, ".gradle/jdks") else null,
        if (userHome.isNotEmpty()) File(userHome, ".jdks") else null
    )
    for (root in roots) {
        if (!root.isDirectory) continue
        root.walkTopDown().maxDepth(4).filter { it.isDirectory && it.name == "include" }.forEach {
            candidates.add(it)
        }
    }
    return candidates.firstNotNullOfOrNull { inc ->
        val jniH = File(inc, "jni.h")
        val mdDir = File(inc, mdSubdir)
        val mdH = File(mdDir, "jni_md.h")
        if (jniH.isFile && mdH.isFile) inc to mdDir else null
    }
}
private fun findOnPath(vararg names: String): File? {
    val path = System.getenv("PATH").orEmpty().lowercase(Locale.ROOT)
    val rawPath = System.getenv("PATH").orEmpty()
    if (path.isEmpty()) return null
    for (entry in rawPath.split(File.pathSeparatorChar)) {
        if (entry.isBlank()) continue
        val dir = File(entry)
        if (!dir.isDirectory) continue
        for (name in names) {
            val f = File(dir, name)
            if (f.isFile) return f
        }
    }
    return null
}

@JestSuite
val jniLibraryLoaderSuite: JestSuiteNode = jestSuite("JniLibraryLoaderTest") {

    it("testOsArchNormalizationAndResourcePaths") {

        expect(JniLibraryLoader.normalizedOsName("Windows 11")).toEqual("windows")
        expect(JniLibraryLoader.normalizedOsName("Mac OS X")).toEqual("macos")
        expect(JniLibraryLoader.normalizedOsName("Darwin")).toEqual("macos")
        expect(JniLibraryLoader.normalizedOsName("Linux")).toEqual("linux")

        expect(JniLibraryLoader.normalizedArchName("amd64")).toEqual("x86_64")
        expect(JniLibraryLoader.normalizedArchName("x86_64")).toEqual("x86_64")
        expect(JniLibraryLoader.normalizedArchName("aarch64")).toEqual("aarch64")
        expect(JniLibraryLoader.normalizedArchName("arm64")).toEqual("aarch64")
        expect(JniLibraryLoader.normalizedArchName("i686")).toEqual("x86")
        expect(JniLibraryLoader.normalizedArchName("x86")).toEqual("x86")
        expect(JniLibraryLoader.normalizedArchName("armeabi-v7a")).toEqual("arm")

        expect(JniLibraryLoader.osArchTag("Windows 11", "amd64")).toEqual("windows-x86_64")
        expect(JniLibraryLoader.osArchTag("Mac OS X", "arm64")).toEqual("macos-aarch64")
        expect(JniLibraryLoader.osArchTag("Linux", "x86_64")).toEqual("linux-x86_64")

        expect(JniLibraryLoader.mapLibraryName("sample", "Windows 11")).toEqual("sample.dll")
        expect(JniLibraryLoader.mapLibraryName("sample", "Mac OS X")).toEqual("libsample.dylib")
        expect(JniLibraryLoader.mapLibraryName("sample", "Linux")).toEqual("libsample.so")

        expect(JniLibraryLoader.resolveNativeResourcePath("sample", "Windows 11", "amd64")).toEqual("META-INF/native/windows-x86_64/sample.dll")
        expect(JniLibraryLoader.resolveNativeResourcePath("sample", "Mac OS X", "arm64")).toEqual("META-INF/native/macos-aarch64/libsample.dylib")
        expect(JniLibraryLoader.resolveNativeResourcePath("sample", "Linux", "amd64")).toEqual("META-INF/native/linux-x86_64/libsample.so")

    }


    it("testBlankAndMissingLibraryErrors") {

        var caughtFailure1: Throwable? = null
        try {
            JniLibraryLoader.load("   ")
        } catch (t: Throwable) {
            caughtFailure1 = t
        }
        expect(caughtFailure1 is IllegalArgumentException).toBe(true)

        val missingName = "genericui_missing_native_probe_${System.nanoTime()}"
        expect(JniLibraryLoader.isLoaded(missingName)).toBe(false)
        val err = (run { var caughtFailure2: UnsatisfiedLinkError? = null; try { JniLibraryLoader.load(missingName) } catch (t: UnsatisfiedLinkError) { caughtFailure2 = t }; expect(caughtFailure2).toBeNotNull(); caughtFailure2!! })
        val msg = err.message.orEmpty()
        expect(msg.contains(missingName)).toBe(true)
        expect(msg.contains("META-INF/native/")).toBe(true)
        expect(JniLibraryLoader.isLoaded(missingName)).toBe(false)

    }


    it("testRealCompiledSharedLibraryJarFallbackLoadAndInvocation") {

        val tempDir = Files.createTempDirectory("genericui_jni_loader_test").toFile()
        try {
            val libName = "genericui_loader_probe_${System.nanoTime()}"
            val mappedName = JniLibraryLoader.mapLibraryName(libName)
            val resourcePath = JniLibraryLoader.resolveNativeResourcePath(libName)
            val compiledLib = File(tempDir, mappedName)

            val jniHeaders = findHostJniHeaders()
            val cSource = File(tempDir, "probe.c")
            cSource.writeText(
                buildString {
                    appendLine("#include <stdint.h>")
                    if (jniHeaders != null) {
                        appendLine("#include <jni.h>")
                    }
                    appendLine("#ifdef _WIN32")
                    appendLine("#define GENERICUI_EXPORT __declspec(dllexport)")
                    appendLine("#else")
                    appendLine("#define GENERICUI_EXPORT __attribute__((visibility(\"default\")))")
                    appendLine("#endif")
                    if (jniHeaders != null) {
                        appendLine("JNIEXPORT jint JNICALL JNI_OnLoad(JavaVM* vm, void* reserved) {")
                        appendLine("    (void)vm;")
                        appendLine("    (void)reserved;")
                        appendLine("    return JNI_VERSION_1_6;")
                        appendLine("}")
                        appendLine(
                            "JNIEXPORT jint JNICALL Java_com_nexustools_genericui_jvm_JniLibraryLoaderProbe_nativeAdd("
                        )
                        appendLine("    JNIEnv* env, jclass cls, jint a, jint b")
                        appendLine(") {")
                        appendLine("    (void)env;")
                        appendLine("    (void)cls;")
                        appendLine("    return a + b;")
                        appendLine("}")
                    } else {
                        appendLine(
                            "GENERICUI_EXPORT int32_t Java_com_nexustools_genericui_jvm_JniLibraryLoaderProbe_nativeAdd("
                        )
                        appendLine("    void* env, void* cls, int32_t a, int32_t b")
                        appendLine(") {")
                        appendLine("    (void)env;")
                        appendLine("    (void)cls;")
                        appendLine("    return a + b;")
                        appendLine("}")
                    }
                }
            )

            compileRealHostSharedLibrary(cSource, compiledLib, jniHeaders)
            expect(compiledLib.isFile && compiledLib.length() > 0L).toBe(true)

            val bundleJar = File(tempDir, "native-bundle.jar")
            JarOutputStream(bundleJar.outputStream().buffered()).use { jos ->
                jos.putNextEntry(JarEntry(resourcePath))
                compiledLib.inputStream().use { it.copyTo(jos) }
                jos.closeEntry()
            }

            URLClassLoader(arrayOf(bundleJar.toURI().toURL()), null).use { isolatedLoader ->
                val threadCount = 4
                val startLatch = CountDownLatch(1)
                val pool = Executors.newFixedThreadPool(threadCount)
                try {
                    val futures = (0 until threadCount).map {
                        pool.submit(
                            Callable {
                                startLatch.await()
                                JniLibraryLoader.load(libName, isolatedLoader)
                            }
                        )
                    }
                    startLatch.countDown()
                    futures.forEach { it.get() }
                } finally {
                    pool.shutdownNow()
                }

                // Subsequent idempotent call without classloader succeeds immediately once loaded.
                JniLibraryLoader.load(libName)
                expect(JniLibraryLoader.isLoaded(libName)).toBe(true)
                expect(JniLibraryLoaderProbe.nativeAdd(19, 23)).toEqual(42)

                val expectedCacheDir = File(
                    System.getProperty("java.io.tmpdir"),
                    "genericui-jni/${JniLibraryLoader.osArchTag()}"
                )
                expect(expectedCacheDir.isDirectory).toBe(true)
            }
        } finally {
            tempDir.deleteRecursively()
        }

    }
}
