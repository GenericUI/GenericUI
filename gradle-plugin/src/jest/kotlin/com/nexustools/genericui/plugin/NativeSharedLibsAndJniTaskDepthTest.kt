package com.nexustools.genericui.plugin

import com.nexustools.genericui.plugin.nativebuild.GenericUiAndroidToolchain
import com.nexustools.genericui.plugin.nativebuild.GenericUiCompileJniTask
import com.nexustools.genericui.plugin.nativebuild.GenericUiJniLibrarySpec
import com.nexustools.knode.jest.dsl.JestSuite
import com.nexustools.knode.jest.dsl.JestSuiteNode
import com.nexustools.knode.jest.dsl.jestSuite
import org.gradle.api.GradleException
import org.gradle.testfixtures.ProjectBuilder
import java.io.ByteArrayOutputStream
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.file.Files
import java.util.Properties
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

private fun buildSyntheticCoffWeakObject(): ByteArray {
    // 2 sections: .text$fn (code + COMDAT 0x1020) and .data$glob (data 0xC0000040)
    // 4 symbol slots: [0] Kotlin_WeakFn (COMDAT ext function), [1] Kotlin_WeakData (WEAK_EXTERNAL + 1 aux), [2] aux pointing to [3], [3] target global data
    val strTable = ByteArrayOutputStream().apply { write(ByteArray(4)) }
    fun addStr(s: String): Int {
        val off = strTable.size()
        strTable.write(s.toByteArray(Charsets.US_ASCII))
        strTable.write(0)
        return off
    }
    val fnOff = addStr("Kotlin_WeakFn")
    val weakOff = addStr("Kotlin_WeakData")
    val targetOff = addStr("Kotlin_WeakData_impl")
    val strBytes = strTable.toByteArray()
    ByteBuffer.wrap(strBytes).order(ByteOrder.LITTLE_ENDIAN).putInt(0, strBytes.size)

    val numSec = 2
    val symTableOff = 20 + numSec * 40
    val numSyms = 4
    val strTableOff = symTableOff + numSyms * 18
    val out = ByteArray(strTableOff + strBytes.size)
    val bb = ByteBuffer.wrap(out).order(ByteOrder.LITTLE_ENDIAN)

    bb.putShort(0, 0x8664.toShort())
    bb.putShort(2, numSec.toShort())
    bb.putInt(8, symTableOff)
    bb.putInt(12, numSyms)

    // Section 1: .text (CODE | EXECUTE | READ | LNK_COMDAT = 0x60001020)
    ".text".toByteArray(Charsets.US_ASCII).forEachIndexed { i, b -> out[20 + i] = b }
    bb.putInt(20 + 36, 0x60001020)
    // Section 2: .data (INITIALIZED_DATA | READ | WRITE = 0xC0000040)
    ".data".toByteArray(Charsets.US_ASCII).forEachIndexed { i, b -> out[60 + i] = b }
    bb.putInt(60 + 36, 0xC0000040.toInt())

    // Sym 0: Kotlin_WeakFn, sec=1, type=0x20 (function), storageClass=2 (EXTERNAL)
    val s0 = symTableOff
    bb.putInt(s0, 0)
    bb.putInt(s0 + 4, fnOff)
    bb.putShort(s0 + 12, 1)
    bb.putShort(s0 + 14, 0x20)
    out[s0 + 16] = 2

    // Sym 1: Kotlin_WeakData, sec=0, type=0, storageClass=105 (WEAK_EXTERNAL), aux=1 -> target slot 3
    val s1 = symTableOff + 18
    bb.putInt(s1, 0)
    bb.putInt(s1 + 4, weakOff)
    out[s1 + 16] = 105
    out[s1 + 17] = 1
    val s2 = symTableOff + 36
    bb.putInt(s2, 3) // tagIndex = 3

    // Sym 3: Kotlin_WeakData_impl, sec=2 (.data), type=0, storageClass=2
    val s3 = symTableOff + 54
    bb.putInt(s3, 0)
    bb.putInt(s3 + 4, targetOff)
    bb.putShort(s3 + 12, 2)
    out[s3 + 16] = 2

    System.arraycopy(strBytes, 0, out, strTableOff, strBytes.size)
    return out
}

private fun buildSyntheticElf64Dynsym(symbolNames: List<String>): ByteArray {
    val strOut = ByteArrayOutputStream().apply { write(0) }
    val nameOffsets = symbolNames.map { sym ->
        val off = strOut.size()
        strOut.write(sym.toByteArray(Charsets.UTF_8))
        strOut.write(0)
        off
    }
    val strBytes = strOut.toByteArray()
    val symCount = 1 + symbolNames.size
    val dynsymSize = symCount * 24

    val ehdrSize = 64
    val dynsymOff = ehdrSize
    val dynstrOff = dynsymOff + dynsymSize
    val shdrOff = dynstrOff + strBytes.size
    val totalSize = shdrOff + 3 * 64 // null + .dynsym + .dynstr

    val out = ByteArray(totalSize)
    val bb = ByteBuffer.wrap(out).order(ByteOrder.LITTLE_ENDIAN)
    out[0] = 0x7F; out[1] = 'E'.code.toByte(); out[2] = 'L'.code.toByte(); out[3] = 'F'.code.toByte()
    out[4] = 2 // ELF64
    out[5] = 1 // little endian
    bb.putShort(16, 3) // ET_DYN
    bb.putLong(40, shdrOff.toLong())
    bb.putShort(58, 64)
    bb.putShort(60, 3)

    // Write Elf64_Sym entries (STB_GLOBAL=1 << 4 | STT_FUNC=2 -> 0x12, st_shndx=1)
    for ((i, nameOff) in nameOffsets.withIndex()) {
        val base = dynsymOff + (1 + i) * 24
        bb.putInt(base, nameOff)
        out[base + 4] = 0x12
        bb.putShort(base + 6, 1)
    }
    System.arraycopy(strBytes, 0, out, dynstrOff, strBytes.size)

    // Section 1: SHT_DYNSYM (type=11), link=2 (.dynstr), entsize=24
    val sec1 = shdrOff + 64
    bb.putInt(sec1 + 4, 11)
    bb.putLong(sec1 + 24, dynsymOff.toLong())
    bb.putLong(sec1 + 32, dynsymSize.toLong())
    bb.putInt(sec1 + 40, 2)
    bb.putLong(sec1 + 56, 24L)

    // Section 2: SHT_STRTAB (type=3)
    val sec2 = shdrOff + 128
    bb.putInt(sec2 + 4, 3)
    bb.putLong(sec2 + 24, dynstrOff.toLong())
    bb.putLong(sec2 + 32, strBytes.size.toLong())

    return out
}

@JestSuite
val nativeSharedLibsAndJniTaskDepthSuite: JestSuiteNode = jestSuite("NativeSharedLibs and CompileJni Tasks Depth") {

    it("GenericUiBuildNativeSharedLibsTask enforces target guards resolves konan properties COFF weak exports ELF isolation and klib bundles", timeoutMs = 60_000L) {
        val tempDir = Files.createTempDirectory("genericui-nativeshared-depth").toFile()
        try {
            val project = ProjectBuilder.builder().withProjectDir(tempDir).build()
            val task = project.tasks.register("buildNativeSharedDepth", GenericUiBuildNativeSharedLibsTask::class.java).get().apply {
                konanTargetName.set("ios_arm64")
                backendVariant.set("gtk")
            }

            expect(task.createCatalog().javaClass.simpleName).toEqual("GenericUiNativeSharedLibraryCatalog")
            expect(task.createCompilerShim().javaClass.simpleName).toEqual("GenericUiKonanCompilerShim")

            // Non-desktop target fail-fast
            var nonDesktopErr: GradleException? = null
            try {
                task.buildSharedLibraries()
            } catch (ex: GradleException) {
                nonDesktopErr = ex
            }
            expect(nonDesktopErr?.message?.contains("non-desktop target") == true).toBe(true)

            // normalizeDirectLdOptions for Linux/Windows vs macOS
            val opts = listOf("-Wl,-z,defs,--as-needed", "-static-libgcc", "-static-libstdc++", "-pthread", "--defsym", "__cxa_demangle=0", "--defsym=__cxa_demangle=1", "-ldl")
            expect(task.normalizeDirectLdOptions(opts, isMac = false)).toEqual(listOf("-z", "defs", "--as-needed", "-lpthread", "-ldl"))
            expect(task.normalizeDirectLdOptions(opts, isMac = true)).toEqual(listOf("-z", "defs", "--as-needed", "-static-libgcc", "-static-libstdc++", "-pthread", "--defsym", "__cxa_demangle=0", "--defsym=__cxa_demangle=1", "-ldl"))

            // konan.properties loading + recursive property resolution
            val fakeKonan = File(tempDir, "konan-home").apply {
                File(this, "konan").mkdirs()
                File(this, "konan/konan.properties").writeText(
                    """
                    llvmBase = llvm-16
                    llvmHome.linux_x64 = dependencies/${'$'}llvmBase
                    linker.mingw_x64-linux_x64 = lld
                    loopA = ${'$'}loopB
                    loopB = ${'$'}loopA
                    """.trimIndent()
                )
            }
            val props = task.loadKonanProperties(fakeKonan)
            expect(task.resolveKonanProperty(props, "llvmHome.linux_x64")).toEqual("dependencies/llvm-16")
            expect(task.resolveTargetKonanProperty(props, "linker", "mingw_x64", "linux_x64")).toEqual("lld")
            expect(task.resolveTargetKonanProperty(props, "llvmHome", "macos_arm64", "linux_x64")).toEqual("dependencies/llvm-16")
            expect(task.resolveKonanProperty(props, "loopA")).toEqual("${'$'}loopB")
            expect(task.resolveKonanProperty(props, "missingKey")).toBeNull()

            var missingPropsErr: GradleException? = null
            try {
                task.loadKonanProperties(File(tempDir, "missing-konan"))
            } catch (ex: GradleException) {
                missingPropsErr = ex
            }
            expect(missingPropsErr?.message?.contains("konan.properties not found") == true).toBe(true)

            // klib binary extraction from extracted klib directory & zipped .klib + fingerprinting
            val klibDir = File(tempDir, "sample.klib.dir").apply {
                File(this, "default/manifest").apply {
                    parentFile.mkdirs()
                    writeText("unique_name=com.example\\:sample\ndepends=stdlib\n")
                }
                File(this, "default/targets/linux_x64/included/helper.o").apply {
                    parentFile.mkdirs()
                    writeBytes(ByteArray(16) { 2 })
                }
                File(this, "default/targets/linux_x64/native/libextra.a").apply {
                    parentFile.mkdirs()
                    writeBytes(ByteArray(16) { 3 })
                }
                File(this, "default/targets/macos_arm64/native/libignored.a").apply {
                    parentFile.mkdirs()
                    writeBytes(ByteArray(16) { 4 })
                }
            }
            val extractedFromDir = task.extractBundledKlibNativeBinaries(klibDir, "linux_x64", File(tempDir, "ext-dir"))
            expect(extractedFromDir.size).toBe(2)

            val zippedKlib = File(tempDir, "packed.klib")
            ZipOutputStream(zippedKlib.outputStream().buffered()).use { zos ->
                zos.putNextEntry(ZipEntry("default/targets/mingw_x64/included/glue.o"))
                zos.write(ByteArray(16) { 5 })
                zos.closeEntry()
            }
            val extractedFromZip = task.extractBundledKlibNativeBinaries(zippedKlib, "mingw_x64", File(tempDir, "ext-zip"))
            expect(extractedFromZip.size).toBe(1)

            val fp1 = task.computeKlibFingerprint(klibDir, "linux_x64")
            val fp2 = task.computeKlibFingerprint(zippedKlib, "mingw_x64")
            expect(fp1.length).toBe(64)
            expect(fp2.length).toBe(64)

            // COFF weak symbols & .def export file synthesis
            val coffFile = File(tempDir, "weak.o").apply { writeBytes(buildSyntheticCoffWeakObject()) }
            val weakSyms = task.readCoffWeakKotlinSymbols(coffFile)
            expect(weakSyms.any { it.name == "Kotlin_WeakData" && it.isData }).toBe(true)
            expect(weakSyms.any { it.name == "Kotlin_WeakFn" && !it.isData }).toBe(true)

            val defFile = File(tempDir, "exports.def")
            val exportedCount = task.writeWindowsWeakExportsDef(listOf(coffFile), defFile)
            expect(exportedCount).toBe(2)
            val defText = defFile.readText()
            expect(defText.contains("Kotlin_WeakData DATA")).toBe(true)
            expect(defText.contains("  Kotlin_WeakFn")).toBe(true)

            // ELF symbol parsing + GTK/KDE isolation checks
            val cleanGtkSo = File(tempDir, "libgtk-clean.so").apply {
                writeBytes(buildSyntheticElf64Dynsym(listOf("kfun:com.nexustools.genericui.gtk.GtkWindow#show()")))
            }
            expect(GenericUiBuildNativeSharedLibsTask.readElfDefinedSymbolNames(cleanGtkSo, globalFunctionsOnly = true)).toEqual(
                listOf("kfun:com.nexustools.genericui.gtk.GtkWindow#show()")
            )
            GenericUiBuildNativeSharedLibsTask.verifyLinuxSharedLibrarySymbolIsolation("genericui-gtk", "gtk", true, cleanGtkSo)

            val leakyGtkSo = File(tempDir, "libgtk-leaky.so").apply {
                writeBytes(buildSyntheticElf64Dynsym(listOf("kfun:com.nexustools.genericui.kde.KdeWindow#show()")))
            }
            var isoErr: GradleException? = null
            try {
                GenericUiBuildNativeSharedLibsTask.verifyLinuxSharedLibrarySymbolIsolation("genericui-gtk", "gtk", true, leakyGtkSo)
            } catch (ex: GradleException) {
                isoErr = ex
            }
            expect(isoErr?.message?.contains("Backend isolation check failed") == true).toBe(true)
            expect(GenericUiBuildNativeSharedLibsTask.linuxExcludedPackageForKlib("com.nexustools.genericui:desktop", "kde")).toEqual("com.nexustools.genericui.gtk")
            expect(GenericUiBuildNativeSharedLibsTask.linuxExcludedPackageForKlib("com.nexustools.genericui:tests", "gtk")).toEqual("com.nexustools.genericui.tests.kde")
            expect(GenericUiBuildNativeSharedLibsTask.isExcludedLinuxCinteropKlibForBackend("com.nexustools.genericui:desktop-cinterop-kdeAbi", "gtk")).toBe(true)
            expect(GenericUiBuildNativeSharedLibsTask.isExcludedLinuxCinteropKlibForBackend("com.nexustools.genericui:desktop-cinterop-kdeAbi", "kde")).toBe(false)
            expect(GenericUiBuildNativeSharedLibsTask.isExcludedLinuxCinteropKlibForBackend("com.nexustools.genericui:desktop", "gtk")).toBe(false)

            // copyFacadeSupportToCacheDir & sanitizeFacadeDirName & linkOrCopyArtifact
            val srcMeta = File(tempDir, "facade-meta").apply {
                File(this, "ir").mkdirs()
                File(this, "metadata.properties").writeText("k=v")
                File(this, "bitcode_deps").writeText("dep")
                File(this, "ir/inline_bodies").writeBytes(byteArrayOf(1, 2))
            }
            val dstCache = File(tempDir, "facade-cache")
            task.copyFacadeSupportToCacheDir(srcMeta, dstCache)
            expect(File(dstCache, "metadata.properties").isFile).toBe(true)
            expect(File(dstCache, "bin/bitcode_deps").isFile).toBe(true)
            expect(File(dstCache, "ir/inline_bodies").isFile).toBe(true)
            expect(task.sanitizeFacadeDirName("org.jetbrains.kotlinx:atomicfu")).toEqual("org.jetbrains.kotlinx_atomicfu")

            val srcArt = File(tempDir, "art.so").apply { writeBytes(byteArrayOf(9, 8)) }
            val dstLink = File(tempDir, "links/art.so")
            task.linkOrCopyArtifact(srcArt, dstLink)
            expect(dstLink.exists()).toBe(true)

            // collectTransitiveCachedDependencies & collectGroupAndPlatformLinkerOpts
            val depKlibDir = File(tempDir, "dep.klib").apply {
                File(this, "default/manifest").apply {
                    parentFile.mkdirs()
                    writeText("unique_name=stdlib\nlinkerOpts=-lm\n")
                }
            }
            val platPosix = File(fakeKonan, "klib/platform/linux_x64/org.jetbrains.kotlin.native.platform.posix").apply {
                File(this, "default/manifest").apply {
                    parentFile.mkdirs()
                    writeText("unique_name=org.jetbrains.kotlin.native.platform.posix\nlinkerOpts=-lpthread\n")
                }
            }
            val rootKlibDir = File(tempDir, "root.klib").apply {
                File(this, "default/manifest").apply {
                    parentFile.mkdirs()
                    writeText("unique_name=com.example\\:root\ndepends=stdlib org.jetbrains.kotlin.native.platform.posix\nlinkerOpts=-ldl\n")
                }
            }
            val depInfo = GenericUiNativeSharedLibraryCatalog.readManifest(depKlibDir, "linux_x64")!!
            val rootInfo = GenericUiNativeSharedLibraryCatalog.readManifest(rootKlibDir, "linux_x64")!!
            val trans = task.collectTransitiveCachedDependencies(
                rootInfo,
                mapOf("stdlib" to depInfo, "com.example:root" to rootInfo),
                mapOf("stdlib" to Any())
            )
            expect(trans.map { it.uniqueName }).toEqual(listOf("stdlib"))
            val ldOpts = task.collectGroupAndPlatformLinkerOpts(listOf(rootInfo), fakeKonan, "linux_x64")
            expect("-ldl" in ldOpts && "-lpthread" in ldOpts).toBe(true)
        } finally {
            tempDir.deleteRecursively()
        }
    }

    it("GenericUiCompileJniTask covers empty compile guard missing sources toolchain file fingerprints depfiles globs and pruning", timeoutMs = 60_000L) {
        val tempDir = Files.createTempDirectory("genericui-jni-depth").toFile()
        try {
            val androidOut = File(tempDir, "build/jni-android")
            val hostOut = File(tempDir, "build/jni-host")
            val manifestOut = File(tempDir, "build/jni-bundle.manifest")

            val project = ProjectBuilder.builder().withProjectDir(tempDir).build()
            val task = project.tasks.register("compileJniDepth", GenericUiCompileJniTask::class.java).get().apply {
                projectRootPath.set(tempDir.absolutePath)
                gradleUserHomePath.set(File(tempDir, "gradle-home").absolutePath)
                androidEnabled.set(false)
                swingEnabled.set(false)
                offlineMode.set(true)
                libraries.set(emptyList())
                cmakes.set(emptyList())
                androidOutputDirectory.set(androidOut)
                hostOutputDirectory.set(hostOut)
                hostBundleManifestFile.set(manifestOut)
            }

            // Empty libraries & cmakes writes empty manifest without toolchain resolution
            task.compileAll()
            expect(manifestOut.isFile).toBe(true)
            expect(manifestOut.readText()).toEqual("")

            // Non-empty library matching zero sources fails fast with GradleException
            val missingSrcLib = GenericUiJniLibrarySpec("empty_lib").apply {
                sources.add("src/nonexistent/*.c")
                buildAndroidLibraries = false
                buildHostLibraryForTests = false
                bundleInSwingJar = false
            }
            task.libraries.set(listOf(missingSrcLib))
            var zeroSrcErr: GradleException? = null
            try {
                task.compileAll()
            } catch (ex: GradleException) {
                zeroSrcErr = ex
            }
            expect(zeroSrcErr?.message?.contains("matched zero C/C++ source files") == true).toBe(true)

            // CMake toolchain file generation with 16KB flags vs without
            val fakeToolchain = GenericUiAndroidToolchain(
                isFullNdk = false,
                clang = File(tempDir, "bin/clang"),
                clangPlusPlus = File(tempDir, "bin/clang++"),
                lld = File(tempDir, "bin/ld.lld"),
                archiver = File(tempDir, "bin/llvm-ar"),
                sysrootDir = File(tempDir, "sysroot")
            )
            val cmakeToolchain16k = task.writeZeroNdkCmakeToolchainFile(
                toolchain = fakeToolchain,
                abi = "arm64-v8a",
                minApiLevel = 26,
                pageSize16Kb = true,
                destFile = File(tempDir, "tc-arm64.cmake")
            )
            val tcText = cmakeToolchain16k.readText()
            expect(tcText.contains("set(CMAKE_SYSTEM_PROCESSOR aarch64)")).toBe(true)
            expect(tcText.contains("max-page-size=16384")).toBe(true)

            val cmakeToolchainX86 = task.writeZeroNdkCmakeToolchainFile(
                toolchain = fakeToolchain,
                abi = "x86",
                minApiLevel = 21,
                pageSize16Kb = false,
                destFile = File(tempDir, "tc-x86.cmake")
            )
            expect(cmakeToolchainX86.readText().contains("i686-linux-android21")).toBe(true)

            // Source globbing, single-nested archive unwrapping, include dirs & exclusions
            File(tempDir, "src/native/keep.c").apply { parentFile.mkdirs(); writeText("int k = 1;") }
            File(tempDir, "src/native/skip_test.c").apply { writeText("int s = 0;") }
            File(tempDir, "src/native/include").mkdirs()

            val archiveRoot = File(tempDir, "fetched-archive").apply {
                File(this, "libfoo-1.0/src/core.cpp").apply { parentFile.mkdirs(); writeText("int c(){return 0;}") }
                File(this, "libfoo-1.0/src/ignore.cpp").apply { writeText("int x(){return 0;}") }
                File(this, "libfoo-1.0/include").mkdirs()
            }
            val fullSpec = GenericUiJniLibrarySpec("foo").apply {
                sources.add("src/native/*.c")
                archiveSources.add("src/*.cpp")
                excludes.add("*_test.c")
                excludes.add("src/ignore.cpp")
                includeDirs.add("src/native/include")
                archiveIncludeDirs.add("include")
            }
            val resolvedSrcs = task.resolveLibrarySources(tempDir, archiveRoot, fullSpec)
            expect(resolvedSrcs.map { it.name }).toEqual(listOf("core.cpp", "keep.c"))
            val resolvedIncs = task.resolveLibraryIncludeDirs(tempDir, archiveRoot, fullSpec)
            expect(resolvedIncs.size).toBe(2)

            // Depfile parsing (backslash line continuation + escaped spaces) & fingerprints
            val hdr = File(tempDir, "src/native/include/my header.h").apply { writeText("#pragma once\n") }
            val depFile = File(tempDir, "keep.d").apply {
                writeText("keep.o: src/native/keep.c \\\n  ${hdr.absolutePath.replace(" ", "\\ ")} ${hdr.absolutePath.replace(" ", "\\ ")}\n")
            }
            val deps = task.parseDepfileHeaders(depFile)
            expect(deps.size).toBe(1)

            val cFile = File(tempDir, "src/native/keep.c")
            val fpA = task.computeCompileFingerprint(fakeToolchain.clang, listOf("-O2"), cFile, depFile)
            hdr.writeText("#pragma once\n#define X 1\n")
            val fpB = task.computeCompileFingerprint(fakeToolchain.clang, listOf("-O2"), cFile, depFile)
            expect(fpA == fpB).toBe(false)

            val linkFp = task.computeLinkFingerprint(listOf("ld.lld", "-shared"), listOf(cFile))
            expect(linkFp.length).toBe(64)

            // Define flags, sources manifest parsing, and stale output pruning
            expect(task.buildDefineFlags(linkedMapOf("NDEBUG" to null, "API" to "26"))).toEqual(listOf("-DNDEBUG", "-DAPI=26"))

            val manifestFile = File(tempDir, "sources.manifest").apply {
                writeText("foo\t${archiveRoot.absolutePath}\nmissing\t${File(tempDir, "nope").absolutePath}\n")
            }
            val parsedManifest = task.parseSourcesManifest(manifestFile)
            expect(parsedManifest.keys.toList()).toEqual(listOf("foo"))

            val pruneRoot = File(tempDir, "prune-out").apply { mkdirs() }
            val keepOut = File(pruneRoot, "arm64-v8a/libfoo.so").apply { parentFile.mkdirs(); writeBytes(byteArrayOf(1)) }
            val staleOut = File(pruneRoot, "arm64-v8a/libold.so").apply { writeBytes(byteArrayOf(2)) }
            task.pruneStaleOutputs(pruneRoot, setOf("arm64-v8a/libfoo.so"))
            expect(keepOut.isFile).toBe(true)
            expect(staleOut.exists()).toBe(false)
        } finally {
            tempDir.deleteRecursively()
        }
    }
}
