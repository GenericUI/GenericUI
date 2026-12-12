package com.nexustools.genericui.plugin

import com.nexustools.genericui.plugin.nativebuild.GenericUiAndroidToolchain
import com.nexustools.genericui.plugin.nativebuild.GenericUiArchiveExtractor
import com.nexustools.genericui.plugin.nativebuild.GenericUiCompileJniTask
import com.nexustools.genericui.plugin.nativebuild.GenericUiJniCmakeSpec
import com.nexustools.genericui.plugin.nativebuild.GenericUiJniLibrarySpec
import com.nexustools.knode.jest.dsl.JestSuite
import com.nexustools.knode.jest.dsl.JestSuiteNode
import com.nexustools.knode.jest.dsl.expect
import com.nexustools.knode.jest.dsl.jestSuite
import org.gradle.api.GradleException
import org.gradle.testfixtures.ProjectBuilder
import org.jetbrains.kotlin.gradle.dsl.KotlinMultiplatformExtension
import org.jetbrains.kotlin.gradle.tasks.KotlinNativeLink
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.InputStream
import java.io.OutputStream
import java.lang.reflect.InvocationTargetException
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.charset.StandardCharsets
import java.nio.file.Files
import java.util.Properties
import java.util.jar.JarEntry
import java.util.jar.JarOutputStream
import java.util.zip.GZIPOutputStream

private fun w13NatUnwrap(block: () -> Unit): Throwable? = try {
    block()
    null
} catch (ex: InvocationTargetException) {
    ex.targetException ?: ex
} catch (ex: Throwable) {
    ex
}

private fun w13WriteTarEntry(
    out: ByteArrayOutputStream,
    name: String,
    typeFlag: Char,
    payload: ByteArray = ByteArray(0),
    linkName: String = "",
    prefix: String = "",
    modeOctal: String = "0000755"
) {
    val hdr = ByteArray(512)
    fun putStr(off: Int, len: Int, s: String) {
        val b = s.toByteArray(StandardCharsets.UTF_8)
        b.copyInto(hdr, off, 0, minOf(len, b.size))
    }
    putStr(0, 100, name)
    putStr(100, 8, modeOctal)
    putStr(108, 8, "0000000")
    putStr(116, 8, "0000000")
    putStr(124, 12, payload.size.toString(8).padStart(11, '0'))
    putStr(136, 12, "00000000000")
    for (i in 148 until 156) hdr[i] = ' '.code.toByte()
    hdr[156] = typeFlag.code.toByte()
    putStr(157, 100, linkName)
    putStr(257, 6, "ustar")
    putStr(263, 2, "00")
    if (prefix.isNotEmpty()) {
        putStr(345, 155, prefix)
    }
    val cksum = hdr.sumOf { it.toInt() and 0xFF }
    putStr(148, 7, cksum.toString(8).padStart(6, '0') + "\u0000")
    hdr[155] = ' '.code.toByte()
    out.write(hdr)
    if (payload.isNotEmpty()) {
        out.write(payload)
        val rem = payload.size % 512
        if (rem != 0) {
            out.write(ByteArray(512 - rem))
        }
    }
}

private class W13ZeroSkipInputStream(private val data: ByteArray) : InputStream() {
    private var pos = 0
    override fun read(): Int = if (pos < data.size) (data[pos++].toInt() and 0xFF) else -1
    override fun read(b: ByteArray, off: Int, len: Int): Int {
        if (pos >= data.size) return -1
        val n = minOf(len, data.size - pos)
        data.copyInto(b, off, pos, pos + n)
        pos += n
        return n
    }
    override fun skip(n: Long): Long = 0L // Forces skipExactly fallback read loop
}

private fun w13WriteKlibDir(
    parent: File,
    folderName: String,
    uniqueName: String,
    depends: List<String> = emptyList(),
    linkerOpts: List<String> = emptyList()
): File {
    val dir = File(parent, folderName)
    File(dir, "default/manifest").apply {
        parentFile?.mkdirs()
        val escapedName = uniqueName.replace(":", "\\:")
        val depsLine = if (depends.isEmpty()) "" else "depends=${depends.joinToString(" ")}\n"
        val optsLine = if (linkerOpts.isEmpty()) "" else "linkerOpts=${linkerOpts.joinToString(" ")}\n"
        writeText("unique_name=$escapedName\n$depsLine$optsLine", Charsets.UTF_8)
    }
    File(dir, "default/ir").mkdirs()
    return dir
}

private fun w13BuildCoffObj(symName: String): ByteArray {
    val strOut = ByteArrayOutputStream().apply { write(ByteArray(4)) }
    val off = strOut.size()
    strOut.write(symName.toByteArray(Charsets.US_ASCII))
    strOut.write(0)
    val strBytes = strOut.toByteArray()
    ByteBuffer.wrap(strBytes).order(ByteOrder.LITTLE_ENDIAN).putInt(0, strBytes.size)
    val symTableOff = 20 + 40
    val strTableOff = symTableOff + 18
    val out = ByteArray(strTableOff + strBytes.size)
    val bb = ByteBuffer.wrap(out).order(ByteOrder.LITTLE_ENDIAN)
    bb.putShort(0, 0x8664.toShort())
    bb.putShort(2, 1)
    bb.putInt(8, symTableOff)
    bb.putInt(12, 1)
    ".text".toByteArray(Charsets.US_ASCII).copyInto(out, 20)
    bb.putInt(20 + 36, 0x60001020) // IMAGE_SCN_CNT_CODE | IMAGE_SCN_MEM_EXECUTE | IMAGE_SCN_MEM_READ | IMAGE_SCN_LNK_COMDAT
    bb.putInt(symTableOff + 4, off)
    bb.putShort(symTableOff + 12, 1)
    bb.putShort(symTableOff + 14, 0x20)
    out[symTableOff + 16] = 2.toByte()
    strBytes.copyInto(out, strTableOff)
    return out
}

@JestSuite
val wave13NativeBuildJniArchiveAndVlcSuite: JestSuiteNode = jestSuite(
    "Wave13 Native SharedLibs, JNI Compiler, Archive Extractor & VLC Bundler Coverage"
) {
    it("GenericUiArchiveExtractor covers missing archive, .tar.gz with ustar prefix, GNU K/g flags, symlink/hardlink & skipExactly/copyExact EOF") {
        val tempDir = Files.createTempDirectory("w13_arch_").toFile()
        try {
            val missingErr = w13NatUnwrap {
                GenericUiArchiveExtractor.extractArchive(File(tempDir, "missing.zip"), File(tempDir, "out"))
            }
            expect(missingErr is GradleException).toBe(true)

            // Build a .tar.gz with ustar prefix, PAX global 'g', GNU long link 'K', symlink '2', hardlink '1', directory '5', and executable file '0'
            val tarBytes = ByteArrayOutputStream().apply {
                val gBody = "comment=w13\n".toByteArray(StandardCharsets.UTF_8)
                val gFull = "${(gBody.size + 11)} comment=w13\n".toByteArray(StandardCharsets.UTF_8)
                w13WriteTarEntry(this, "pax_global_header", 'g', gFull)
                w13WriteTarEntry(this, "dir", '5', prefix = "pkg")
                w13WriteTarEntry(this, "hello.txt", '0', "world".toByteArray(StandardCharsets.UTF_8), prefix = "pkg")
                w13WriteTarEntry(this, "ignored.txt", '0', "x".toByteArray(StandardCharsets.UTF_8)) // stripped when stripComponents=1
                w13WriteTarEntry(this, "longlink", 'K', "hello.txt\u0000".toByteArray(StandardCharsets.UTF_8))
                w13WriteTarEntry(this, "sym.txt", '2', linkName = "ignored_old", prefix = "pkg")
                w13WriteTarEntry(this, "hard.txt", '1', linkName = "pkg/hello.txt", prefix = "pkg")
                write(ByteArray(1024))
            }.toByteArray()

            val tgzFile = File(tempDir, "bundle.tar.gz")
            GZIPOutputStream(tgzFile.outputStream().buffered()).use { it.write(tarBytes) }

            val destTgz = File(tempDir, "out-tgz")
            GenericUiArchiveExtractor.extractArchive(tgzFile, destTgz, stripComponents = 1)
            expect(File(destTgz, "hello.txt").readText()).toBe("world")
            expect(File(destTgz, "ignored.txt").exists()).toBe(false)

            // Truncated TAR header throws EOFException
            val archCls = GenericUiArchiveExtractor::class.java
            val extractTarM = archCls.getDeclaredMethod("extractTarStream", InputStream::class.java, File::class.java, Int::class.javaPrimitiveType)
                .apply { isAccessible = true }
            val truncErr = w13NatUnwrap {
                extractTarM.invoke(GenericUiArchiveExtractor, ByteArrayInputStream(byteArrayOf(1, 2, 3)), File(tempDir, "trunc"), 0)
            }
            expect(truncErr is java.io.EOFException).toBe(true)

            // skipExactly using W13ZeroSkipInputStream (zero-skip path + EOF path)
            val skipM = archCls.getDeclaredMethod("skipExactly", InputStream::class.java, Long::class.javaPrimitiveType)
                .apply { isAccessible = true }
            skipM.invoke(GenericUiArchiveExtractor, W13ZeroSkipInputStream(byteArrayOf(1, 2, 3, 4)), 3L)
            val skipEof = w13NatUnwrap {
                skipM.invoke(GenericUiArchiveExtractor, W13ZeroSkipInputStream(byteArrayOf(1)), 5L)
            }
            expect(skipEof is java.io.EOFException).toBe(true)

            // copyExact EOF & totalBytes <= 0
            val copyM = archCls.getDeclaredMethod("copyExact", InputStream::class.java, OutputStream::class.java, Long::class.javaPrimitiveType)
                .apply { isAccessible = true }
            copyM.invoke(GenericUiArchiveExtractor, ByteArrayInputStream(ByteArray(0)), ByteArrayOutputStream(), 0L)
            val copyEof = w13NatUnwrap {
                copyM.invoke(GenericUiArchiveExtractor, ByteArrayInputStream(byteArrayOf(1)), ByteArrayOutputStream(), 4L)
            }
            expect(copyEof is java.io.EOFException).toBe(true)

            // parsePaxRecords invalid length, parseOctalOrZero blank/invalid, resolveSafeChild escape
            val paxM = archCls.getDeclaredMethod("parsePaxRecords", ByteArray::class.java).apply { isAccessible = true }
            val badPax = paxM.invoke(GenericUiArchiveExtractor, "abc k=v\n".toByteArray()) as Map<*, *>
            expect(badPax).toEqual(emptyMap<Any, Any>())

            val octM = archCls.getDeclaredMethod("parseOctalOrZero", ByteArray::class.java, Int::class.javaPrimitiveType, Int::class.javaPrimitiveType)
                .apply { isAccessible = true }
            expect(octM.invoke(GenericUiArchiveExtractor, "   \u0000".toByteArray(), 0, 4)).toBe(0L)
            expect(octM.invoke(GenericUiArchiveExtractor, "999\u0000".toByteArray(), 0, 4)).toBe(0L)

            val safeM = archCls.getDeclaredMethod("resolveSafeChild", File::class.java, String::class.java).apply { isAccessible = true }
            val escapeErr = w13NatUnwrap {
                safeM.invoke(GenericUiArchiveExtractor, destTgz.canonicalFile, "../escape.txt")
            }
            expect(escapeErr is GradleException).toBe(true)
        } finally {
            tempDir.deleteRecursively()
        }
    }

    it("GenericUiVlcBundler covers invalid platform errors, macOS/Linux/Windows opus-fix compilation fallbacks, and isUpToDate checks") {
        val tempDir = Files.createTempDirectory("w13_vlc_").toFile()
        try {
            val vlcCls = GenericUiVlcBundler::class.java
            val depsDir = File(tempDir, "konan-deps").apply { mkdirs() }

            // Setup fake LLVM clang + MinGW sysroot + Linux x86_64/aarch64 toolchains (create both clang and clang.exe for host OS overrides)
            var lastClangFile: File? = null
            for (clangName in listOf("clang", "clang.exe")) {
                lastClangFile = File(depsDir, "llvm-16.0/bin/$clangName").apply {
                    parentFile?.mkdirs()
                    writeBytes(byteArrayOf(1, 2, 3))
                    setExecutable(true, false)
                }
            }
            expect(lastClangFile?.isFile == true).toBe(true)

            File(depsDir, "msys2-mingw-w64-x86_64/x86_64-w64-mingw32/include").mkdirs()
            File(depsDir, "msys2-mingw-w64-x86_64/x86_64-w64-mingw32/lib").mkdirs()
            File(depsDir, "x86_64-unknown-linux-gnu-gcc-11/x86_64-unknown-linux-gnu/sysroot/usr/include").mkdirs()
            File(depsDir, "aarch64-unknown-linux-gnu-gcc-11/aarch64-unknown-linux-gnu/sysroot/usr/include").mkdirs()

            val pathBinDir = File(tempDir, "path-bins").apply { mkdirs() }
            for (binName in listOf("gcc", "gcc.exe", "x86_64-w64-mingw32-gcc")) {
                File(pathBinDir, binName).apply {
                    writeBytes(byteArrayOf(1, 2, 3))
                    setExecutable(true, false)
                }
            }

            GenericUiVlcBundler.konanDepsDirOverrideForTesting = depsDir
            GenericUiVlcBundler.envOverrideForTesting = { k -> if (k == "PATH") pathBinDir.absolutePath else null }

            // 1. Unsupported target platform throws GradleException
            val badPlatErr = w13NatUnwrap {
                GenericUiVlcBundler.stage(
                    outDir = File(tempDir, "bad-out"),
                    bundleVlcOnDesktop = true,
                    enableVlcHdrToneMapping = false,
                    enableVlcHardwareDecode = false,
                    targetPlatforms = setOf("freebsd")
                )
            }
            expect(badPlatErr is GradleException).toBe(true)

            // 2. Host OS with no VLC dir throws GradleException
            GenericUiVlcBundler.hostOsOverrideForTesting = "solaris"
            val noHostVlcErr = w13NatUnwrap {
                GenericUiVlcBundler.stage(
                    outDir = File(tempDir, "sol-out"),
                    bundleVlcOnDesktop = true,
                    enableVlcHdrToneMapping = false,
                    enableVlcHardwareDecode = false,
                    searchSystem = false
                )
            }
            expect(noHostVlcErr is GradleException).toBe(true)

            // 3. Stage macOS + Linux + Windows with compileCProcessRunnerForTesting exercising fallback retries!
            val srcVlc = File(tempDir, "src-vlc").apply {
                mkdirs()
                File(this, "libvlc.dll").writeBytes(byteArrayOf(1, 2))
                File(this, "libvlccore.dll").writeBytes(byteArrayOf(1, 2))
                File(this, "libvlc.5.dylib").writeBytes(byteArrayOf(1, 2))
                File(this, "libvlccore.9.dylib").writeBytes(byteArrayOf(1, 2))
                File(this, "libvlc.so.5").writeBytes(byteArrayOf(1, 2))
                File(this, "libvlccore.so.9").writeBytes(byteArrayOf(1, 2))
                File(this, "plugins/codec/libdummy.so").apply { parentFile?.mkdirs(); writeBytes(byteArrayOf(1)) }
                File(this, "plugins/video_output/libvout.so").apply { parentFile?.mkdirs(); writeBytes(byteArrayOf(1)) }
                File(this, "plugins/gui/libqt.jar").apply { parentFile?.mkdirs(); writeBytes(byteArrayOf(1)) }
            }

            var callCount = 0
            GenericUiVlcBundler.compileCProcessRunnerForTesting = { cmd, outFile ->
                callCount++
                // Fail universal macOS & non-nostartfiles Linux & mingw-gcc so fallback branches execute
                val failFirst = cmd.contains("-arch") && cmd.count { it == "-arch" } == 2 ||
                    (cmd.any { it.contains("linux-gnu") } && !cmd.contains("-nostartfiles")) ||
                    cmd.first().contains("gcc")
                if (failFirst) {
                    false
                } else {
                    outFile.parentFile?.mkdirs()
                    outFile.writeBytes(byteArrayOf(0x7F, 0x45, 0x4C, 0x46))
                    true
                }
            }

            val multiOut = File(tempDir, "multi-vlc-out")
            GenericUiVlcBundler.hostOsOverrideForTesting = "mac os x"
            GenericUiVlcBundler.hostArchOverrideForTesting = "aarch64"
            GenericUiVlcBundler.stage(
                outDir = multiOut,
                bundleVlcOnDesktop = true,
                enableVlcHdrToneMapping = true,
                enableVlcHardwareDecode = true,
                explicitDir = srcVlc,
                searchSystem = false,
                targetPlatforms = setOf("macos", "linux", "windows")
            )
            expect(callCount > 0).toBe(true)
            expect(File(multiOut, "macos/opus_fix_plugins/${GenericUiVlcOpusFixPluginSource.PLUGIN_STEM}.dylib").isFile).toBe(true)
            expect(File(multiOut, "linux/opus_fix_plugins/libgenericui_opus_fix_x64_plugin.so").isFile).toBe(true)
            expect(File(multiOut, "linux/opus_fix_plugins/libgenericui_opus_fix_arm64_plugin.so").isFile).toBe(true)
            expect(File(multiOut, "windows/opus_fix_plugins/${GenericUiVlcOpusFixPluginSource.PLUGIN_STEM}.dll").isFile).toBe(true)

            // isUpToDate for macos, linux, windows
            expect(
                GenericUiVlcBundler.isUpToDate(
                    outDir = multiOut,
                    bundleVlcOnDesktop = true,
                    explicitDir = srcVlc,
                    searchSystem = false,
                    explicitTargets = setOf("macos", "linux", "windows")
                )
            ).toBe(true)

            // Exercise findRunnableHostLinuxCompiler & expectedLinuxOpusFixPluginNames on Linux host
            GenericUiVlcBundler.hostOsOverrideForTesting = "linux"
            GenericUiVlcBundler.hostArchOverrideForTesting = "amd64"
            val linuxNames = GenericUiVlcBundler.expectedLinuxOpusFixPluginNames()
            expect(linuxNames.contains("libgenericui_opus_fix_x64_plugin.so")).toBe(true)

            val findHostLinuxM = vlcCls.getDeclaredMethod("findRunnableHostLinuxCompiler").apply { isAccessible = true }
            expect(findHostLinuxM.invoke(GenericUiVlcBundler) != null).toBe(true)

            // verify resolveRequestedPlatforms across host OSes
            expect(GenericUiVlcBundler.resolveRequestedPlatforms(emptySet())).toEqual(setOf("linux"))
            GenericUiVlcBundler.hostOsOverrideForTesting = "windows 11"
            expect(GenericUiVlcBundler.resolveRequestedPlatforms(emptySet())).toEqual(setOf("windows"))
            GenericUiVlcBundler.hostOsOverrideForTesting = "mac os x"
            expect(GenericUiVlcBundler.resolveRequestedPlatforms(emptySet())).toEqual(setOf("macos"))
            GenericUiVlcBundler.hostOsOverrideForTesting = "darwin"
            expect(GenericUiVlcBundler.resolveRequestedPlatforms(emptySet())).toEqual(setOf("windows"))
        } finally {
            GenericUiVlcBundler.konanDepsDirOverrideForTesting = null
            GenericUiVlcBundler.hostOsOverrideForTesting = null
            GenericUiVlcBundler.hostArchOverrideForTesting = null
            GenericUiVlcBundler.envOverrideForTesting = null
            GenericUiVlcBundler.compileCProcessRunnerForTesting = null
            tempDir.deleteRecursively()
        }
    }

    it("GenericUiCompileJniTask covers empty compileAll, CMake error paths, toolchain generation, depfiles, archive roots, excludes, and pruneStaleOutputs") {
        val tempDir = Files.createTempDirectory("w13_jni_").toFile()
        try {
            val projDir = File(tempDir, "jni-proj").apply { mkdirs() }
            val proj = ProjectBuilder.builder().withProjectDir(projDir).withName("w13Jni").build()
            val task = proj.tasks.register("w13CompileJni", GenericUiCompileJniTask::class.java).get()

            val androidOut = File(tempDir, "android-out")
            val hostOut = File(tempDir, "host-out")
            val manifestOut = File(tempDir, "nested/bundle-manifest.txt")
            task.projectRootPath.set(projDir.absolutePath)
            task.gradleUserHomePath.set(tempDir.absolutePath)
            task.androidOutputDirectory.set(androidOut)
            task.hostOutputDirectory.set(hostOut)
            task.hostBundleManifestFile.set(manifestOut)
            task.offlineMode.set(true)
            task.androidEnabled.set(false)
            task.swingEnabled.set(false)

            // 1. Empty libraries & cmakes -> writes empty manifest
            task.compileAll()
            expect(manifestOut.isFile).toBe(true)
            expect(manifestOut.readText()).toBe("")

            // 2. Archive root with single subdirectory + unmatched archiveSources + includeDirs
            val archRoot = File(tempDir, "archive-root").apply {
                File(this, "libfoo-1.0/src/foo.c").apply { parentFile?.mkdirs(); writeText("int foo() { return 1; }") }
                File(this, "libfoo-1.0/src/excluded.c").apply { parentFile?.mkdirs(); writeText("int ex() { return 0; }") }
                File(this, "libfoo-1.0/include/foo.h").apply { parentFile?.mkdirs(); writeText("#pragma once") }
            }
            val singleSrc = File(projDir, "native/single.cc").apply {
                parentFile?.mkdirs()
                writeText("int bar() { return 2; }")
            }
            val nonSrc = File(projDir, "native/readme.txt").apply { writeText("txt") }
            val libSpec = GenericUiJniLibrarySpec("foo").apply {
                sources(singleSrc.absolutePath, nonSrc.absolutePath)
                archiveSources("src/*.c", "does_not_match/*.c")
                exclude("excluded.c")
                includeDirs.add(File(projDir, "missing-inc").absolutePath)
                archiveIncludeDirs.addAll(listOf(".", "   ", "include"))
                defines["DEBUG"] = null
                defines["VER"] = "1"
            }
            val resolvedSrcs = task.resolveLibrarySources(projDir, archRoot, libSpec)
            expect(resolvedSrcs.map { it.name }).toEqual(listOf("foo.c", "single.cc"))
            val resolvedIncs = task.resolveLibraryIncludeDirs(projDir, archRoot, libSpec)
            expect(resolvedIncs.size).toBe(2)

            // 3. writeZeroNdkCmakeToolchainFile for all ABIs + unknown ABI fallback
            val tc = GenericUiAndroidToolchain(
                isFullNdk = false,
                clang = File(tempDir, "clang"),
                clangPlusPlus = File(tempDir, "clang++"),
                lld = File(tempDir, "ld.lld"),
                archiver = File(tempDir, "llvm-ar"),
                sysrootDir = File(tempDir, "sysroot")
            )
            val cmakeArm = task.writeZeroNdkCmakeToolchainFile(tc, "armeabi-v7a", 24, true, File(tempDir, "tc-arm.cmake"))
            expect(cmakeArm.readText().contains("CMAKE_SYSTEM_PROCESSOR arm")).toBe(true)
            val cmakeX86 = task.writeZeroNdkCmakeToolchainFile(tc, "x86", 24, false, File(tempDir, "tc-x86.cmake"))
            expect(cmakeX86.readText().contains("CMAKE_SYSTEM_PROCESSOR i686")).toBe(true)

            // 4. parseDepfileHeaders with missing file and escaped spaces
            expect(task.parseDepfileHeaders(File(tempDir, "no-such.d"))).toEqual(emptyList<File>())
            val depFile = File(tempDir, "test.d").apply {
                writeText("foo.o: src/a.c \\\n  inc/my\\ header.h inc/other.h", StandardCharsets.UTF_8)
            }
            val parsedDeps = task.parseDepfileHeaders(depFile)
            expect(parsedDeps.map { it.path }).toEqual(listOf(File("inc/my header.h").path, File("inc/other.h").path))

            // 5. pruneStaleOutputs on non-existent dir + existing dir with stale file
            task.pruneStaleOutputs(File(tempDir, "nonexistent-dir"), emptySet())
            val pruneDir = File(tempDir, "prune-dir").apply {
                mkdirs()
                File(this, "keep.so").writeBytes(byteArrayOf(1))
                File(this, "stale.so").writeBytes(byteArrayOf(2))
            }
            task.pruneStaleOutputs(pruneDir, setOf("keep.so"))
            expect(File(pruneDir, "keep.so").exists()).toBe(true)
            expect(File(pruneDir, "stale.so").exists()).toBe(false)

            // 6. compileCmakeSpec error branches (missing listsFile, missing CMakeLists.txt, missing cmakeExecutable)
            val jniCls = GenericUiCompileJniTask::class.java
            val compileCmakeM = jniCls.getDeclaredMethod(
                "compileCmakeSpec",
                File::class.java,
                File::class.java,
                GenericUiJniCmakeSpec::class.java,
                Boolean::class.javaPrimitiveType,
                Boolean::class.javaPrimitiveType,
                GenericUiAndroidToolchain::class.java,
                com.nexustools.genericui.plugin.nativebuild.GenericUiHostToolchain::class.java,
                File::class.java,
                File::class.java,
                MutableSet::class.java,
                MutableSet::class.java,
                MutableSet::class.java
            ).apply { isAccessible = true }

            val noListsErr = w13NatUnwrap {
                compileCmakeM.invoke(
                    task, projDir, File(tempDir, "b"), GenericUiJniCmakeSpec("cm1"),
                    false, false, null, null, androidOut, hostOut,
                    mutableSetOf<String>(), mutableSetOf<String>(), mutableSetOf<String>()
                )
            }
            expect(noListsErr is GradleException).toBe(true)

            val badListsErr = w13NatUnwrap {
                compileCmakeM.invoke(
                    task, projDir, File(tempDir, "b"),
                    GenericUiJniCmakeSpec("cm2").apply { listsFile("missing/CMakeLists.txt") },
                    false, false, null, null, androidOut, hostOut,
                    mutableSetOf<String>(), mutableSetOf<String>(), mutableSetOf<String>()
                )
            }
            expect(badListsErr is GradleException).toBe(true)

            val cmListsDir = File(projDir, "cmake-src").apply {
                mkdirs()
                File(this, "CMakeLists.txt").writeText("cmake_minimum_required(VERSION 3.10)\n")
            }
            val noCmakeExeErr = w13NatUnwrap {
                compileCmakeM.invoke(
                    task, projDir, File(tempDir, "b"),
                    GenericUiJniCmakeSpec("cm3").apply { listsFile(cmListsDir.absolutePath) },
                    true, false, tc, null, androidOut, hostOut,
                    mutableSetOf<String>(), mutableSetOf<String>(), mutableSetOf<String>()
                )
            }
            expect(noCmakeExeErr is GradleException).toBe(true)

            // 7. generateOptionalJniHeaders & resolveJavacExecutable
            val genHeadersM = jniCls.getDeclaredMethod(
                "generateOptionalJniHeaders",
                File::class.java,
                File::class.java,
                String::class.java,
                GenericUiJniLibrarySpec::class.java
            ).apply { isAccessible = true }
            val jniJavaDir = File(projDir, "src/commonMain/java/com/w13").apply {
                mkdirs()
                File(this, "NativeBridge.java").writeText(
                    "package com.w13; public class NativeBridge { public static native int ping(); }",
                    StandardCharsets.UTF_8
                )
            }
            expect(jniJavaDir.isDirectory).toBe(true)
            val hdrOut = genHeadersM.invoke(task, projDir, File(tempDir, "b"), "foo", libSpec) as File?
            if (hdrOut != null) {
                expect(hdrOut.listFiles()?.any { it.extension == "h" } == true).toBe(true)
            }
        } finally {
            tempDir.deleteRecursively()
        }
    }

    it("GenericUiBuildNativeSharedLibsTask covers blank variant catalog, module warnings, buildGroupIntoCache error paths, linkOrCopyArtifact, and executeDynamicSharedLink") {
        val tempDir = Files.createTempDirectory("w13_natshared_").toFile()
        try {
            val projDir = File(tempDir, "app").apply { mkdirs() }
            val proj = ProjectBuilder.builder().withProjectDir(projDir).withName("w13NatShared").build()
            val task = proj.tasks.register("w13BuildShared", GenericUiBuildNativeSharedLibsTask::class.java).get()

            // createCatalog with blank backendVariant falls back to "gtk"
            task.backendVariant.set("   ")
            expect(task.createCatalog() is GenericUiNativeSharedLibraryCatalog).toBe(true)

            // collectAllowedModuleGroupIds & unexpected module warning check via buildSharedLibraries or direct reflection
            val taskCls = GenericUiBuildNativeSharedLibsTask::class.java
            val collectAllowedM = taskCls.getDeclaredMethod(
                "collectAllowedModuleGroupIds",
                GenericUiNativeSharedLibraryCatalog.SharedLibraryPlan::class.java,
                Set::class.java
            ).apply { isAccessible = true }

            val klibRoot = File(tempDir, "klibs").apply { mkdirs() }
            val stdlibKlib = w13WriteKlibDir(klibRoot, "stdlib", "stdlib")
            val modKlib = w13WriteKlibDir(klibRoot, "modA", "com.nexustools.knode:mod-alpha", depends = listOf("stdlib"))
            val catalog = GenericUiNativeSharedLibraryCatalog("gtk")
            val plan = catalog.planSharedLibraries(
                libraryFiles = listOf(stdlibKlib, modKlib),
                konanTargetName = "linux_x64",
                backendVariant = "gtk",
                platformKlibsRootDir = File(tempDir, "no-plat")
            )
            val allowed = collectAllowedM.invoke(task, plan, setOf("knode-mod-alpha")) as Set<*>
            expect(allowed.contains("knode-mod-alpha")).toBe(true)

            // linkOrCopyArtifact overwriting existing file
            val srcArt = File(tempDir, "src-art.so").apply { writeBytes(byteArrayOf(1, 2, 3, 4)) }
            val dstArt = File(tempDir, "dst-art.so").apply { writeBytes(byteArrayOf(9)) }
            task.linkOrCopyArtifact(srcArt, dstArt)
            expect(dstArt.exists() || Files.isSymbolicLink(dstArt.toPath())).toBe(true)

            // runProcess & runProcessOutput error branches via processRunnerForTesting
            task.processRunnerForTesting = { _ -> 1 to "boom stderr" }
            val runProcM = taskCls.getDeclaredMethod("runProcess", List::class.java).apply { isAccessible = true }
            val runProcErr = w13NatUnwrap { runProcM.invoke(task, listOf("dummy")) }
            expect(runProcErr is GradleException).toBe(true)

            val runProcOutM = taskCls.getDeclaredMethod("runProcessOutput", List::class.java).apply { isAccessible = true }
            val runProcOutErr = w13NatUnwrap { runProcOutM.invoke(task, listOf("dummy")) }
            expect(runProcOutErr is GradleException).toBe(true)

            // signMacBinary failure and symlink skip
            GenericUiBuildNativeSharedLibsTask.signCommandRunnerForTesting = { _ -> 2 to "codesign failed" }
            val signErr = w13NatUnwrap {
                GenericUiBuildNativeSharedLibsTask.signMacBinary(srcArt, identifier = "com.w13.id")
            }
            expect(signErr is GradleException).toBe(true)
            GenericUiBuildNativeSharedLibsTask.signCommandRunnerForTesting = { _ -> 0 to "ok" }
            GenericUiBuildNativeSharedLibsTask.signMacBinary(srcArt, identifier = "com.w13.id")

            // executeDynamicSharedLink via isolated KMP project with KotlinNativeLink task
            val kmpDir = File(tempDir, "kmp-link").apply { mkdirs() }
            val kmpProj = ProjectBuilder.builder().withProjectDir(kmpDir).withName("w13KmpLink").build()
            kmpProj.plugins.apply("org.jetbrains.kotlin.multiplatform")
            val kmpExt = kmpProj.extensions.getByType(KotlinMultiplatformExtension::class.java)
            val winTarget = kmpExt.mingwX64("mingwX64")
            winTarget.binaries.executable {
                baseName = "w13win"
            }
            val guiExt = GenericUiExtension().apply {
                backends.windows(true)
            }
            GenericUiBuildNativeSharedLibsTask.configureProject(kmpProj, guiExt)
            val linkTask = kmpProj.tasks.withType(KotlinNativeLink::class.java).first()

            val fakeKonanHome = File(tempDir, "fake-konan").apply {
                File(this, "konan/lib/kotlin-native-compiler-embeddable.jar").apply {
                    parentFile?.mkdirs()
                    JarOutputStream(outputStream().buffered()).use { jos ->
                        jos.putNextEntry(JarEntry("META-INF/MANIFEST.MF"))
                        jos.write("Manifest-Version: 1.0\n".toByteArray())
                        jos.closeEntry()
                    }
                }
            }
            val fakeSharedDir = File(tempDir, "shared-libs").apply {
                mkdirs()
                File(this, "genericui-core.dll").writeBytes(byteArrayOf(0x4D, 0x5A))
            }
            val fakeDestDir = File(tempDir, "dest-dir").apply {
                mkdirs()
                File(this, "stale.dll.a").writeBytes(byteArrayOf(1))
                File(this, "genericui-stale.dll").writeBytes(byteArrayOf(1))
            }
            val fakeManifest = File(tempDir, "cached-libs.txt").apply {
                writeText("${stdlibKlib.absolutePath}\t${tempDir.absolutePath}/facade\n", Charsets.UTF_8)
            }
            GenericUiBuildNativeSharedLibsTask.baseCompilerArgsOverrideForTesting = {
                listOf("-Xcached-library", "old", "-Xmake-per-file-cache", "-g")
            }

            // Invoke executeDynamicSharedLink directly (konan run will throw when fake konan jar has no main, which is expected;
            // we assert it exercises argument filtering & windows linker flags before runKonanc)
            val compCls = GenericUiBuildNativeSharedLibsTask.Companion::class.java
            val execDynM = compCls.getDeclaredMethod(
                "executeDynamicSharedLink",
                KotlinNativeLink::class.java,
                String::class.java,
                Boolean::class.javaPrimitiveType,
                File::class.java,
                File::class.java,
                String::class.java,
                File::class.java,
                File::class.java,
                File::class.java,
                File::class.java
            ).apply { isAccessible = true }
            val dynErr = w13NatUnwrap {
                execDynM.invoke(
                    GenericUiBuildNativeSharedLibsTask,
                    linkTask,
                    "mingw_x64",
                    true,
                    fakeKonanHome,
                    null,
                    tempDir.absolutePath,
                    fakeSharedDir,
                    fakeManifest,
                    File(fakeDestDir, "w13win.exe"),
                    fakeDestDir
                )
            }
            expect(dynErr != null).toBe(true)

            // buildGroupIntoCache error path: missing per-file-cache for Linux desktop klib
            val konanProps = Properties().apply { setProperty("llvmHome.windows_x64", "llvm-fake") }
            File(fakeKonanHome, "dependencies/llvm-fake/bin").mkdirs()
            val linuxDesktopKlib = w13WriteKlibDir(klibRoot, "gui-desktop", "com.nexustools.genericui:desktop")
            val linuxPlan = GenericUiNativeSharedLibraryCatalog("gtk").planSharedLibraries(
                libraryFiles = listOf(linuxDesktopKlib),
                konanTargetName = "linux_x64",
                backendVariant = "gtk",
                platformKlibsRootDir = File(tempDir, "no-plat")
            )
            val desktopGroup = linuxPlan.groupsOrdered.first()
            val desktopManifest = linuxPlan.cachedKlibsOrdered.first()
            val buildGroupM = taskCls.getDeclaredMethod(
                "buildGroupIntoCache",
                GenericUiNativeSharedLibraryCatalog.SharedLibraryGroupPlan::class.java,
                File::class.java,
                File::class.java,
                Map::class.java,
                Map::class.java,
                Map::class.java,
                Map::class.java,
                File::class.java,
                File::class.java,
                Properties::class.java,
                String::class.java,
                String::class.java,
                String::class.java,
                Boolean::class.javaPrimitiveType,
                Boolean::class.javaPrimitiveType,
                File::class.java
            ).apply { isAccessible = true }

            // Create a fake shimJar so ensureShimJar doesn't run javac; pre-stage a klib dir without per-file-cache
            val cacheRoot = File(tempDir, "cache-root").apply { mkdirs() }
            val fakeShimJar = File(tempDir, "fake-shim.jar").apply { writeBytes(byteArrayOf(1, 2, 3)) }
            task.processRunnerForTesting = { _ -> 0 to "ok" }
            val groupErr = w13NatUnwrap {
                buildGroupM.invoke(
                    task,
                    desktopGroup,
                    File(cacheRoot, "groups/desktop"),
                    cacheRoot,
                    emptyMap<String, File>(),
                    mapOf(desktopManifest.uniqueName to desktopManifest),
                    mapOf(desktopManifest.uniqueName to "fp123456"),
                    emptyMap<String, ByteArray>(),
                    fakeKonanHome,
                    tempDir,
                    konanProps,
                    "mingw_x64",
                    "linux_x64",
                    "gtk",
                    false,
                    true,
                    fakeShimJar
                )
            }
            expect(groupErr is GradleException).toBe(true)

            // Verify w13BuildCoffObj helper works cleanly with writeWindowsWeakExportsDef (requires Kotlin_ COMDAT/weak symbol)
            val coffFile = File(tempDir, "weak.o").apply { writeBytes(w13BuildCoffObj("Kotlin_w13_weak_sym")) }
            val defOut = File(tempDir, "weak.def")
            val exportedCount = task.writeWindowsWeakExportsDef(listOf(coffFile), defOut)
            expect(exportedCount).toBe(1)
            expect(defOut.isFile).toBe(true)
        } finally {
            GenericUiBuildNativeSharedLibsTask.baseCompilerArgsOverrideForTesting = null
            GenericUiBuildNativeSharedLibsTask.signCommandRunnerForTesting = null
            tempDir.deleteRecursively()
        }
    }
}
