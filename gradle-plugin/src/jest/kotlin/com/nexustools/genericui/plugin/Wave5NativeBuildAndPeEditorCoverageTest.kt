package com.nexustools.genericui.plugin

import com.nexustools.genericui.plugin.nativebuild.GenericUiAndroidToolchain
import com.nexustools.genericui.plugin.nativebuild.GenericUiCompileJniTask
import com.nexustools.genericui.plugin.nativebuild.GenericUiHostToolchain
import com.nexustools.genericui.plugin.nativebuild.GenericUiJniCmakeSpec
import com.nexustools.genericui.plugin.nativebuild.GenericUiJniLibrarySpec
import com.nexustools.genericui.plugin.nativebuild.GenericUiJniToolchainResolver
import com.nexustools.genericui.plugin.packaging.codecs.PeResourceEditor
import com.nexustools.knode.jest.dsl.JestSuite
import com.nexustools.knode.jest.dsl.JestSuiteNode
import com.nexustools.knode.jest.dsl.expect
import com.nexustools.knode.jest.dsl.jestSuite
import org.gradle.api.GradleException
import org.gradle.testfixtures.ProjectBuilder
import java.awt.Color
import java.awt.image.BufferedImage
import java.io.ByteArrayOutputStream
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.charset.StandardCharsets
import java.nio.file.Files
import java.util.Properties
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import javax.imageio.ImageIO

private fun buildMinimalPeImage(
    isPe32Plus: Boolean,
    includeRsrcSection: Boolean,
    sizeOfHeaders: Int = 0x400
): ByteArray {
    val fileAlign = 0x200
    val secAlign = 0x1000
    val peOffset = 0x80
    val optHeaderSize = if (isPe32Plus) 240 else 224
    val numSections = if (includeRsrcSection) 2 else 1
    val secTableOffset = peOffset + 24 + optHeaderSize
    val rsrcRawOffset = 0x400
    val totalSize = if (includeRsrcSection) rsrcRawOffset + 0x200 else 0x400
    val bytes = ByteArray(totalSize)
    val bb = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)

    bb.putShort(0, 0x5A4D)
    bb.putInt(0x3C, peOffset)
    bb.putInt(peOffset, 0x00004550)
    bb.putShort(peOffset + 4, if (isPe32Plus) 0x8664.toShort() else 0x014C.toShort())
    bb.putShort(peOffset + 6, numSections.toShort())
    bb.putShort(peOffset + 20, optHeaderSize.toShort())

    val optOff = peOffset + 24
    bb.putShort(optOff, if (isPe32Plus) 0x020B.toShort() else 0x010B.toShort())
    bb.putInt(optOff + 32, secAlign)
    bb.putInt(optOff + 36, fileAlign)
    bb.putInt(optOff + 56, 0x3000)
    bb.putInt(optOff + 60, sizeOfHeaders)
    bb.putInt(optOff + 64, 0x123456)

    // .text section
    ".text".toByteArray(Charsets.US_ASCII).forEachIndexed { idx, b -> bytes[secTableOffset + idx] = b }
    bb.putInt(secTableOffset + 8, 0x100)
    bb.putInt(secTableOffset + 12, 0x1000)
    bb.putInt(secTableOffset + 16, 0x200)
    bb.putInt(secTableOffset + 20, 0x200)
    bb.putInt(secTableOffset + 36, 0x60000020)

    if (includeRsrcSection) {
        val rsrcSecOff = secTableOffset + 40
        ".rsrc".toByteArray(Charsets.US_ASCII).forEachIndexed { idx, b -> bytes[rsrcSecOff + idx] = b }
        bb.putInt(rsrcSecOff + 8, 0x40)
        bb.putInt(rsrcSecOff + 12, 0x2000)
        bb.putInt(rsrcSecOff + 16, 0x200)
        bb.putInt(rsrcSecOff + 20, rsrcRawOffset)
        bb.putInt(rsrcSecOff + 36, 0x40000040)
    }

    return bytes
}

private fun buildBigObjCoffWithKotlinSymbols(): ByteArray {
    // BigObj COFF header is 56 bytes, section header is 40 bytes, symbol entry is 20 bytes
    val strOut = ByteArrayOutputStream().apply { write(ByteArray(4)) }
    fun addStr(s: String): Int {
        val off = strOut.size()
        strOut.write(s.toByteArray(Charsets.US_ASCII))
        strOut.write(0)
        return off
    }
    val weakNameOff = addStr("Kotlin_BigWeakSym")
    val targetNameOff = addStr("Kotlin_BigWeakSym_target")
    val strBytes = strOut.toByteArray()
    ByteBuffer.wrap(strBytes).order(ByteOrder.LITTLE_ENDIAN).putInt(0, strBytes.size)

    val numSections = 2
    val secOff = 56
    val symOff = secOff + numSections * 40
    val numSyms = 4
    val strOff = symOff + numSyms * 20
    val out = ByteArray(strOff + strBytes.size)
    val bb = ByteBuffer.wrap(out).order(ByteOrder.LITTLE_ENDIAN)

    bb.putShort(0, 0) // machine = 0 -> BigObj
    bb.putShort(2, 0xFFFF.toShort()) // sig2 = 0xFFFF
    bb.putInt(44, numSections)
    bb.putInt(48, symOff)
    bb.putInt(52, numSyms)

    // Section 1: .text (CODE | COMDAT)
    ".text".toByteArray(Charsets.US_ASCII).forEachIndexed { i, b -> out[secOff + i] = b }
    bb.putInt(secOff + 36, 0x60001020)
    // Section 2: .data (DATA)
    ".data".toByteArray(Charsets.US_ASCII).forEachIndexed { i, b -> out[secOff + 40 + i] = b }
    bb.putInt(secOff + 40 + 36, 0xC0000040.toInt())

    // Sym 0: Kotlin_Fn (short name <= 8 bytes, wait: 9 chars -> test short name "Kotlin_F")
    "Kotlin_F".toByteArray(Charsets.US_ASCII).forEachIndexed { i, b -> out[symOff + i] = b }
    bb.putInt(symOff + 12, 1) // sec 1
    bb.putShort(symOff + 16, 0x20) // func
    out[symOff + 18] = 2 // EXTERNAL
    out[symOff + 19] = 0 // aux

    // Sym 1: WEAK_EXTERNAL long name -> aux points to Sym 3 (.data)
    val s1 = symOff + 20
    bb.putInt(s1, 0)
    bb.putInt(s1 + 4, weakNameOff)
    bb.putInt(s1 + 12, 0)
    out[s1 + 18] = 105 // WEAK_EXTERNAL
    out[s1 + 19] = 1 // 1 aux

    // Sym 2: aux record pointing to Sym 3
    val s2 = symOff + 40
    bb.putInt(s2, 3)

    // Sym 3: target in .data
    val s3 = symOff + 60
    bb.putInt(s3, 0)
    bb.putInt(s3 + 4, targetNameOff)
    bb.putInt(s3 + 12, 2)
    out[s3 + 18] = 2

    System.arraycopy(strBytes, 0, out, strOff, strBytes.size)
    return out
}

private fun buildSyntheticElf64WithSymbols(symbols: List<Pair<String, Int>>): ByteArray {
    val strOut = ByteArrayOutputStream().apply { write(0) }
    val nameOffsets = symbols.map { (name, _) ->
        val off = strOut.size()
        strOut.write(name.toByteArray(Charsets.UTF_8))
        strOut.write(0)
        off
    }
    val strBytes = strOut.toByteArray()
    val symCount = 1 + symbols.size
    val dynsymOff = 64
    val dynstrOff = dynsymOff + symCount * 24
    val shOff = dynstrOff + strBytes.size
    val total = shOff + 3 * 64

    val out = ByteArray(total)
    val bb = ByteBuffer.wrap(out).order(ByteOrder.LITTLE_ENDIAN)
    out[0] = 0x7F; out[1] = 'E'.code.toByte(); out[2] = 'L'.code.toByte(); out[3] = 'F'.code.toByte()
    out[4] = 2; out[5] = 1
    bb.putShort(16, 3)
    bb.putLong(40, shOff.toLong())
    bb.putShort(58, 64)
    bb.putShort(60, 3)

    symbols.forEachIndexed { idx, (_, stInfo) ->
        val base = dynsymOff + (1 + idx) * 24
        bb.putInt(base, nameOffsets[idx])
        out[base + 4] = stInfo.toByte()
        bb.putShort(base + 6, 1)
    }
    System.arraycopy(strBytes, 0, out, dynstrOff, strBytes.size)

    val sec1 = shOff + 64
    bb.putInt(sec1 + 4, 11) // SHT_DYNSYM
    bb.putLong(sec1 + 24, dynsymOff.toLong())
    bb.putLong(sec1 + 32, (symCount * 24).toLong())
    bb.putInt(sec1 + 40, 2)
    bb.putLong(sec1 + 56, 24)

    val sec2 = shOff + 128
    bb.putInt(sec2 + 4, 3) // SHT_STRTAB
    bb.putLong(sec2 + 24, dynstrOff.toLong())
    bb.putLong(sec2 + 32, strBytes.size.toLong())

    return out
}

private fun makePngBytes(width: Int, height: Int, color: Color): ByteArray {
    val img = BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB)
    val g = img.createGraphics()
    g.color = color
    g.fillRect(0, 0, width, height)
    g.dispose()
    val out = ByteArrayOutputStream()
    ImageIO.write(img, "PNG", out)
    return out.toByteArray()
}

private fun makeSinglePngIcoBytes(pngBytes: ByteArray, w: Int, h: Int): ByteArray {
    val total = 22 + pngBytes.size
    val bb = ByteBuffer.allocate(total).order(ByteOrder.LITTLE_ENDIAN)
    bb.putShort(0, 0)
    bb.putShort(2, 1)
    bb.putShort(4, 1)
    bb.put(6, w.toByte())
    bb.put(7, h.toByte())
    bb.putShort(10, 1)
    bb.putShort(12, 32)
    bb.putInt(14, pngBytes.size)
    bb.putInt(18, 22)
    System.arraycopy(pngBytes, 0, bb.array(), 22, pngBytes.size)
    return bb.array()
}

@JestSuite
val wave5NativeBuildAndPeEditorSuite: JestSuiteNode = jestSuite("Wave5 NativeBuild & PE Editor Coverage") {

    it("PeResourceEditor handles PE32/PE32+, existing .rsrc replacement, header limits, and icon formats", timeoutMs = 30_000L) {
        val tempDir = Files.createTempDirectory("wave5-pe-editor").toFile()
        try {
            // 1. Invalid inputs return unchanged bytes
            val shortBuf = byteArrayOf(1, 2, 3)
            expect(PeResourceEditor.applyResources(shortBuf, null, "App", "Desc", "1.0", "Co", "Copy", "app.exe").size).toBe(3)
            val badPe = ByteArray(128).apply { this[0] = 'M'.code.toByte(); this[1] = 'Z'.code.toByte() }
            expect(PeResourceEditor.applyResources(badPe, null, "App", "Desc", "1.0", "Co", "Copy", "app.exe").size).toBe(128)

            // 2. PE32+ append .rsrc with SVG icon
            val svgBytes = """<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 32 32"><rect width="32" height="32" fill="#2288FF"/></svg>""".toByteArray(Charsets.UTF_8)
            val pe64 = buildMinimalPeImage(isPe32Plus = true, includeRsrcSection = false)
            val patched64 = PeResourceEditor.applyResources(pe64, svgBytes, "TestApp", "Test Desc", "2.3.4-beta", "Nexus", "(c) 2026", "test.exe")
            expect(patched64.size > pe64.size).toBe(true)
            expect(String(patched64, Charsets.US_ASCII).contains(".rsrc")).toBe(true)

            // 3. PE32 replace existing .rsrc section with PNG-in-ICO icon
            val png64 = makePngBytes(64, 64, Color(200, 40, 80, 180))
            val pngOnlyIco = makeSinglePngIcoBytes(png64, 64, 64)
            val pe32WithRsrc = buildMinimalPeImage(isPe32Plus = false, includeRsrcSection = true)
            val patched32 = PeResourceEditor.applyResources(pe32WithRsrc, pngOnlyIco, "App32", "Desc32", "1.2.3.4", "Nexus", "Copyright", "app32.exe")
            expect(patched32.size > pe32WithRsrc.size).toBe(true)

            // 4. Exhausted header room returns original exeBytes
            val tightPe = buildMinimalPeImage(isPe32Plus = true, includeRsrcSection = false, sizeOfHeaders = 0x100)
            val unchanged = PeResourceEditor.applyResources(tightPe, png64, "App", "Desc", "1.0", "Co", "Copy", "app.exe")
            expect(unchanged.size).toBe(tightPe.size)

            // 5. ensureMultiResIcoBytes & ensurePngBytes variants (PNG, ICO-with-PNG, SVG, JPG, garbage, null)
            val icoFromPng = PeResourceEditor.ensureMultiResIcoBytes(png64, tempDir)
            expect(icoFromPng.size > 22).toBe(true)
            val icoFromSvg = PeResourceEditor.ensureMultiResIcoBytes(svgBytes, tempDir)
            expect(icoFromSvg.size > 22).toBe(true)
            val icoFromGarbage = PeResourceEditor.ensureMultiResIcoBytes("not-an-image".toByteArray(), tempDir)
            expect(icoFromGarbage.isNotEmpty()).toBe(true)

            expect(PeResourceEditor.ensurePngBytes(null, tempDir).isNotEmpty()).toBe(true)
            expect(PeResourceEditor.ensurePngBytes(png64, tempDir).contentEquals(png64)).toBe(true)
            expect(PeResourceEditor.ensurePngBytes(pngOnlyIco, tempDir).contentEquals(png64)).toBe(true)
            expect(PeResourceEditor.ensurePngBytes(svgBytes, tempDir, size = 48).isNotEmpty()).toBe(true)
            expect(PeResourceEditor.ensurePngBytes("garbage".toByteArray(), tempDir).isNotEmpty()).toBe(true)

            val jpgOut = ByteArrayOutputStream()
            val rgbImg = BufferedImage(16, 16, BufferedImage.TYPE_INT_RGB)
            ImageIO.write(rgbImg, "JPG", jpgOut)
            val pngFromJpg = PeResourceEditor.ensurePngBytes(jpgOut.toByteArray(), tempDir)
            expect(pngFromJpg.size >= 24 && pngFromJpg[1] == 'P'.code.toByte()).toBe(true)
        } finally {
            tempDir.deleteRecursively()
        }
    }

    it("GenericUiJniToolchainResolver covers OS/Arch normalization, NDK via local.properties, Konan fallback & error paths", timeoutMs = 30_000L) {
        val tempDir = Files.createTempDirectory("wave5-jni-toolchain").toFile()
        try {
            expect(GenericUiJniToolchainResolver.normalizedHostOs("Mac OS X")).toBe("macos")
            expect(GenericUiJniToolchainResolver.normalizedHostOs("Darwin")).toBe("macos")
            expect(GenericUiJniToolchainResolver.normalizedHostOs("Windows 11")).toBe("windows")
            expect(GenericUiJniToolchainResolver.normalizedHostOs("Linux")).toBe("linux")
            expect(GenericUiJniToolchainResolver.normalizedHostOs("FreeBSD 14")).toBe("freebsd-14")
            expect(GenericUiJniToolchainResolver.normalizedHostOs("")).toBe("unknown")

            expect(GenericUiJniToolchainResolver.normalizedHostArch("amd64")).toBe("x86_64")
            expect(GenericUiJniToolchainResolver.normalizedHostArch("arm64")).toBe("aarch64")
            expect(GenericUiJniToolchainResolver.normalizedHostArch("i686")).toBe("x86")
            expect(GenericUiJniToolchainResolver.normalizedHostArch("armv7l")).toBe("arm")
            expect(GenericUiJniToolchainResolver.normalizedHostArch("riscv64!")).toBe("riscv64")
            expect(GenericUiJniToolchainResolver.normalizedHostArch("")).toBe("unknown")

            expect(GenericUiJniToolchainResolver.hostOsArchTag().contains("-")).toBe(true)
            expect(GenericUiJniToolchainResolver.mapHostLibraryName("my_lib").isNotEmpty()).toBe(true)
            expect(GenericUiJniToolchainResolver.mapAndroidLibraryName("demo")).toBe("libdemo.so")
            expect(GenericUiJniToolchainResolver.mapAndroidLibraryName("libdemo")).toBe("libdemo.so")
            expect(GenericUiJniToolchainResolver.mapAndroidLibraryName("demo.so")).toBe("libdemo.so")
            expect(GenericUiJniToolchainResolver.mapAndroidLibraryName("libdemo.so")).toBe("libdemo.so")

            val gradleHome = File(tempDir, "gradle-home").apply { mkdirs() }
            val (incDir, mdDir) = GenericUiJniToolchainResolver.extractBundledJniHeaders(File(tempDir, "jni-hdrs"))
            expect(File(incDir, "jni.h").isFile).toBe(true)
            expect(File(mdDir, "jni_md.h").isFile).toBe(true)
            // Second call hits cached .ready marker
            val (incDir2, _) = GenericUiJniToolchainResolver.extractBundledJniHeaders(File(tempDir, "jni-hdrs"))
            expect(incDir2.absolutePath).toBe(incDir.absolutePath)

            val hostOs = GenericUiJniToolchainResolver.normalizedHostOs()
            val exeSuffix = if (hostOs == "windows") ".exe" else ""
            val ndkHostTag = when (hostOs) {
                "windows" -> "windows-x86_64"
                "macos" -> if (GenericUiJniToolchainResolver.normalizedHostArch() == "aarch64") "darwin-arm64" else "darwin-x86_64"
                else -> "linux-x86_64"
            }

            // Test NDK + SDK discovery via local.properties
            val projWithNdk = File(tempDir, "proj-ndk").apply { mkdirs() }
            val fakeSdk = File(tempDir, "android-sdk").apply { mkdirs() }
            val fakeNdk = File(fakeSdk, "ndk/26.1.10909125").apply { mkdirs() }
            val prebuiltBin = File(fakeNdk, "toolchains/llvm/prebuilt/$ndkHostTag/bin").apply { mkdirs() }
            File(fakeNdk, "toolchains/llvm/prebuilt/$ndkHostTag/sysroot").mkdirs()
            File(prebuiltBin, "clang$exeSuffix").writeText("clang")
            File(prebuiltBin, "clang++$exeSuffix").writeText("clang++")
            File(prebuiltBin, "ld.lld$exeSuffix").writeText("lld")
            File(prebuiltBin, "llvm-ar$exeSuffix").writeText("ar")
            val cmakeBin = File(fakeSdk, "cmake/3.22.1/bin").apply { mkdirs() }
            File(cmakeBin, if (hostOs == "windows") "cmake.exe" else "cmake").writeText("cmake")
            File(projWithNdk, "local.properties").writeText(
                "sdk.dir=${fakeSdk.invariantSeparatorsPath}\nndk.dir=${fakeNdk.invariantSeparatorsPath}\n"
            )

            // Only assert NDK path if ANDROID_NDK_HOME is not overriding in env
            val resolvedWithLocal = GenericUiJniToolchainResolver.resolveAndroidToolchain(
                projectDir = projWithNdk,
                gradleUserHomeDir = gradleHome,
                allowNetworkDownload = false
            )
            expect(resolvedWithLocal.isFullNdk).toBe(true)

            // Test Konan zero-NDK fallback if no env NDK overrides (if env NDK exists, we still test ensureKonanDependencyDir directly)
            val depsDir = File(tempDir, "konan-data/dependencies").apply { mkdirs() }
            val exactDep = File(depsDir, "target-sysroot-1-android_ndk").apply {
                mkdirs()
                File(this, "usr/include").mkdirs()
            }
            val foundExact = GenericUiJniToolchainResolver.ensureKonanDependencyDir(
                depsDir, "target-sysroot-1-android_ndk", "target-sysroot-", "-android_ndk", "https://example.invalid", false
            )
            expect(foundExact?.canonicalPath).toBe(exactDep.canonicalPath)

            val fallbackDep = File(depsDir, "target-toolchain-99-custom-android_ndk").apply {
                mkdirs()
                File(this, "sysroot").mkdirs()
            }
            val foundFallback = GenericUiJniToolchainResolver.ensureKonanDependencyDir(
                depsDir, "target-toolchain-missing", "target-toolchain-", "-android_ndk", "https://example.invalid", false
            )
            expect(foundFallback?.canonicalPath).toBe(fallbackDep.canonicalPath)

            val missingOffline = GenericUiJniToolchainResolver.ensureKonanDependencyDir(
                depsDir, "nope", "nope-", "-nope", "https://example.invalid", false
            )
            expect(missingOffline).toBeNull()

            // Test resolveHostToolchain with Konan LLVM + MinGW/Linux sysroot
            val konanHome = File(tempDir, "konan-home").apply { mkdirs() }
            val hostKonan = when (hostOs) {
                "windows" -> "mingw_x64"
                "macos" -> if (GenericUiJniToolchainResolver.normalizedHostArch() == "aarch64") "macos_arm64" else "macos_x64"
                else -> if (GenericUiJniToolchainResolver.normalizedHostArch() == "aarch64") "linux_arm64" else "linux_x64"
            }
            val llvmRel = "llvm-16.0.0-test"
            val llvmBin = File(depsDir, "$llvmRel/bin").apply { mkdirs() }
            File(llvmBin, "clang$exeSuffix").writeText("clang")
            File(llvmBin, "clang++$exeSuffix").writeText("clang++")
            File(llvmBin, "ld.lld$exeSuffix").writeText("lld")
            File(llvmBin, "llvm-ar$exeSuffix").writeText("ar")
            val mingwDir = File(depsDir, "msys2-mingw-w64-test").apply { mkdirs() }
            val linuxSysroot = File(depsDir, "x86_64-unknown-linux-gnu-gcc-test/x86_64-unknown-linux-gnu/sysroot").apply { mkdirs() }
            File(konanHome, "konan").mkdirs()
            File(konanHome, "konan/konan.properties").writeText(
                """
                llvmHome.$hostKonan=$llvmRel
                toolchainDependency.mingw_x64=${mingwDir.name}
                targetSysRoot.linux_x64=x86_64-unknown-linux-gnu-gcc-test/x86_64-unknown-linux-gnu/sysroot
                targetSysRoot.linux_arm64=x86_64-unknown-linux-gnu-gcc-test/x86_64-unknown-linux-gnu/sysroot
                """.trimIndent()
            )
            expect(linuxSysroot.isDirectory).toBe(true)
            val hostTc = GenericUiJniToolchainResolver.resolveHostToolchain(
                projectDir = projWithNdk,
                gradleUserHomeDir = gradleHome,
                konanHomeDir = konanHome,
                konanDataDir = File(tempDir, "konan-data")
            )
            expect(hostTc.osName).toBe(hostOs)
            expect(hostTc.buildCompileArgs(isCpp = true).isNotEmpty()).toBe(true)
            expect(hostTc.buildLinkCommand(hasCpp = true, objectFiles = emptyList(), userLinkerFlags = emptyList(), userLinkLibraries = listOf("m"), outputSharedLib = File(tempDir, "out.so")).isNotEmpty()).toBe(true)
        } finally {
            tempDir.deleteRecursively()
        }
    }

    it("GenericUiCompileJniTask covers source/include resolution, depfile parsing, fingerprints, CMake toolchain, JNI headers, and error paths", timeoutMs = 30_000L) {
        val tempDir = Files.createTempDirectory("wave5-compile-jni").toFile()
        try {
            val projDir = File(tempDir, "proj").apply { mkdirs() }
            val project = ProjectBuilder.builder().withProjectDir(projDir).build()
            val task = project.tasks.register("compileJniWave5", GenericUiCompileJniTask::class.java).get()

            // 1. Empty libs & cmakes writes empty manifest
            val androidOut = File(tempDir, "out/android")
            val hostOut = File(tempDir, "out/host")
            val manifestOut = File(tempDir, "out/manifest.txt")
            task.projectRootPath.set(projDir.absolutePath)
            task.gradleUserHomePath.set(File(tempDir, "gradle-home").apply { mkdirs() }.absolutePath)
            task.androidEnabled.set(false)
            task.swingEnabled.set(false)
            task.offlineMode.set(true)
            task.libraries.set(emptyList())
            task.cmakes.set(emptyList())
            task.androidOutputDirectory.set(androidOut)
            task.hostOutputDirectory.set(hostOut)
            task.hostBundleManifestFile.set(manifestOut)
            task.compileAll()
            expect(manifestOut.readText()).toBe("")

            // 2. Zero matching sources throws GradleException
            val emptyLib = GenericUiJniLibrarySpec("empty_lib").apply {
                buildAndroidLibraries = false
                buildHostLibraryForTests = false
                bundleInSwingJar = false
                sources("nonexistent/*.c")
            }
            task.libraries.set(listOf(emptyLib))
            var zeroSrcErr: GradleException? = null
            try {
                task.compileAll()
            } catch (ex: GradleException) {
                zeroSrcErr = ex
            }
            expect(zeroSrcErr?.message?.contains("matched zero C/C++ source files") == true).toBe(true)

            // 3. Archive sources + nested root + exclude glob + archiveIncludeDirs
            val archiveRoot = File(tempDir, "fetched/libarchive").apply { mkdirs() }
            val innerRoot = File(archiveRoot, "pkg-1.0").apply { mkdirs() }
            File(innerRoot, "src/core.c").apply { parentFile.mkdirs(); writeText("int core() { return 1; }") }
            File(innerRoot, "src/skip_test.c").apply { writeText("int test() { return 0; }") }
            File(innerRoot, "include/api.h").apply { parentFile.mkdirs(); writeText("#pragma once") }
            File(projDir, "local/extra.cpp").apply { parentFile.mkdirs(); writeText("int extra() { return 2; }") }
            File(projDir, "local_inc").mkdirs()

            val libSpec = GenericUiJniLibrarySpec("demo").apply {
                sources("local/extra.cpp")
                archiveSources("src/*.c")
                exclude("*_test.c")
                includeDirs("local_inc")
                archiveIncludeDirs(".", "include")
                defines("FOO=1", "BAR")
            }
            val resolvedSrcs = task.resolveLibrarySources(projDir, archiveRoot, libSpec)
            expect(resolvedSrcs.map { it.name }).toEqual(listOf("core.c", "extra.cpp"))
            val resolvedIncs = task.resolveLibraryIncludeDirs(projDir, archiveRoot, libSpec)
            expect(resolvedIncs.size).toBe(3)
            expect(task.buildDefineFlags(libSpec.defines)).toEqual(listOf("-DFOO=1", "-DBAR"))

            // 4. parseSourcesManifest + pruneStaleOutputs
            val srcManifest = File(tempDir, "sources.manifest").apply {
                writeText("demo\t${archiveRoot.absolutePath}\nmissing\t${File(tempDir, "nope").absolutePath}\n")
            }
            val parsedManifest = task.parseSourcesManifest(srcManifest)
            expect(parsedManifest.containsKey("demo")).toBe(true)
            expect(parsedManifest.containsKey("missing")).toBe(false)

            val stale = File(androidOut, "arm64-v8a/libstale.so").apply { parentFile.mkdirs(); writeText("x") }
            val keep = File(androidOut, "arm64-v8a/libkeep.so").apply { writeText("y") }
            task.pruneStaleOutputs(androidOut, setOf("arm64-v8a/libkeep.so"))
            expect(stale.exists()).toBe(false)
            expect(keep.exists()).toBe(true)

            // 5. parseDepfileHeaders & computeCompileFingerprint & computeLinkFingerprint
            val hdr1 = File(tempDir, "hdr 1.h").apply { writeText("#define A 1") }
            val depFile = File(tempDir, "tu.d").apply {
                writeText("tu.o: main.c \\\n  ${hdr1.absolutePath.replace(" ", "\\ ")} \\\n  ${File(tempDir, "missing.h").absolutePath}\n")
            }
            val parsedHeaders = task.parseDepfileHeaders(depFile)
            expect(parsedHeaders.size).toBe(2)
            expect(task.parseDepfileHeaders(File(tempDir, "no-colon.d").apply { writeText("invalid") }).isEmpty()).toBe(true)

            val fakeCompiler = File(tempDir, "clang").apply { writeText("c") }
            val cFile = File(innerRoot, "src/core.c")
            val fp1 = task.computeCompileFingerprint(fakeCompiler, listOf("-O2"), cFile, depFile)
            val linkFp = task.computeLinkFingerprint(listOf("ld", "-shared"), listOf(cFile))
            expect(fp1.length).toBe(64)
            expect(linkFp.length).toBe(64)

            // 6. writeZeroNdkCmakeToolchainFile for all ABIs
            val fakeTc = GenericUiAndroidToolchain(
                isFullNdk = false,
                clang = fakeCompiler,
                clangPlusPlus = fakeCompiler,
                lld = fakeCompiler,
                archiver = fakeCompiler,
                sysrootDir = tempDir
            )
            for ((abi, arch) in listOf(
                "arm64-v8a" to "aarch64",
                "armeabi-v7a" to "arm",
                "x86_64" to "x86_64",
                "x86" to "i686"
            )) {
                val cmFile = task.writeZeroNdkCmakeToolchainFile(fakeTc, abi, 24, abi == "arm64-v8a", File(tempDir, "tc-$abi.cmake"))
                val txt = cmFile.readText()
                expect(txt.contains("CMAKE_SYSTEM_PROCESSOR $arch")).toBe(true)
            }
            var unsupportedAbiErr: IllegalArgumentException? = null
            try {
                task.writeZeroNdkCmakeToolchainFile(fakeTc, "riscv64", 24, false, File(tempDir, "tc-riscv64.cmake"))
            } catch (ex: IllegalArgumentException) {
                unsupportedAbiErr = ex
            }
            expect(unsupportedAbiErr).toBeNotNull()

            // 7. generateOptionalJniHeaders via reflection using real JDK javac
            val javaNativeFile = File(projDir, "src/main/java/com/example/NativeBridge.java").apply {
                parentFile.mkdirs()
                writeText("package com.example;\npublic class NativeBridge { public static native int add(int a, int b); }\n")
            }
            val genHdrMethod = GenericUiCompileJniTask::class.java.getDeclaredMethod(
                "generateOptionalJniHeaders",
                File::class.java,
                File::class.java,
                String::class.java,
                GenericUiJniLibrarySpec::class.java
            ).apply { isAccessible = true }
            val hdrOut = genHdrMethod.invoke(task, projDir, project.layout.buildDirectory.asFile.get(), "demo", libSpec) as File?
            expect(hdrOut != null && File(hdrOut, "com_example_NativeBridge.h").isFile).toBe(true)
            expect(javaNativeFile.isFile).toBe(true)

            // 8. compileCmakeSpec error branches (missing listsFile, missing CMakeLists.txt, missing cmake exe)
            val compileCmakeMethod = GenericUiCompileJniTask::class.java.declaredMethods.first { it.name == "compileCmakeSpec" }
                .apply { isAccessible = true }
            var noListsErr: Throwable? = null
            try {
                compileCmakeMethod.invoke(
                    task, projDir, project.layout.buildDirectory.asFile.get(),
                    GenericUiJniCmakeSpec("cm1"), false, false, null, null,
                    androidOut, hostOut, mutableSetOf<String>(), mutableSetOf<String>(), mutableSetOf<String>()
                )
            } catch (ex: java.lang.reflect.InvocationTargetException) {
                noListsErr = ex.targetException
            }
            expect(noListsErr is GradleException).toBe(true)

            val cmNoFile = GenericUiJniCmakeSpec("cm2").apply { listsFile("missing/CMakeLists.txt") }
            var missingCmakeListsErr: Throwable? = null
            try {
                compileCmakeMethod.invoke(
                    task, projDir, project.layout.buildDirectory.asFile.get(),
                    cmNoFile, false, false, null, null,
                    androidOut, hostOut, mutableSetOf<String>(), mutableSetOf<String>(), mutableSetOf<String>()
                )
            } catch (ex: java.lang.reflect.InvocationTargetException) {
                missingCmakeListsErr = ex.targetException
            }
            expect(missingCmakeListsErr is GradleException).toBe(true)

            val cmLists = File(projDir, "cm/CMakeLists.txt").apply { parentFile.mkdirs(); writeText("cmake_minimum_required(VERSION 3.10)") }
            val cmValid = GenericUiJniCmakeSpec("cm3").apply { listsFile(cmLists.parentFile.absolutePath) }
            val tcNoCmake = fakeTc.copy(cmakeExecutable = null)
            var noCmakeExeErr: Throwable? = null
            try {
                compileCmakeMethod.invoke(
                    task, projDir, project.layout.buildDirectory.asFile.get(),
                    cmValid, true, false, tcNoCmake, null,
                    androidOut, hostOut, mutableSetOf<String>(), mutableSetOf<String>(), mutableSetOf<String>()
                )
            } catch (ex: java.lang.reflect.InvocationTargetException) {
                noCmakeExeErr = ex.targetException
            }
            expect(noCmakeExeErr?.message?.contains("requires 'cmake'") == true).toBe(true)

            val hostNoCmake = GenericUiHostToolchain(
                osName = "linux", archName = "x86_64", osArchTag = "linux-x86_64",
                clang = fakeCompiler, clangPlusPlus = fakeCompiler, lld = null, archiver = null,
                targetTriple = null, sysrootDir = null, jniIncludeDir = tempDir, jniMdIncludeDir = tempDir, cmakeExecutable = null
            )
            var noHostCmakeErr: Throwable? = null
            try {
                compileCmakeMethod.invoke(
                    task, projDir, project.layout.buildDirectory.asFile.get(),
                    cmValid, false, true, null, hostNoCmake,
                    androidOut, hostOut, mutableSetOf<String>(), mutableSetOf<String>(), mutableSetOf<String>()
                )
            } catch (ex: java.lang.reflect.InvocationTargetException) {
                noHostCmakeErr = ex.targetException
            }
            expect(noHostCmakeErr?.message?.contains("requires 'cmake'") == true).toBe(true)
        } finally {
            tempDir.deleteRecursively()
        }
    }

    it("GenericUiBuildNativeSharedLibsTask covers BigObj COFF, KLib native binaries, ELF symbol isolation, ld opts, and Companion helpers", timeoutMs = 30_000L) {
        val tempDir = Files.createTempDirectory("wave5-native-shared-libs").toFile()
        try {
            val projDir = File(tempDir, "proj").apply { mkdirs() }
            val project = ProjectBuilder.builder().withProjectDir(projDir).build()
            val task = project.tasks.register("buildSharedWave5", GenericUiBuildNativeSharedLibsTask::class.java).get().apply {
                backendVariant.set("gtk")
                konanTarget.set("ios_arm64")
            }

            // 1. Non-desktop konanTarget rejects immediately
            var nonDesktopErr: GradleException? = null
            try {
                task.buildSharedLibraries()
            } catch (ex: GradleException) {
                nonDesktopErr = ex
            }
            expect(nonDesktopErr?.message?.contains("non-desktop target") == true).toBe(true)

            // 2. BigObj COFF weak/COMDAT symbols & writeWindowsWeakExportsDef
            val bigObjFile = File(tempDir, "big.o").apply { writeBytes(buildBigObjCoffWithKotlinSymbols()) }
            val bigSyms = task.readCoffWeakKotlinSymbols(bigObjFile)
            expect(bigSyms.any { it.name == "Kotlin_F" && !it.isData }).toBe(true)
            expect(bigSyms.any { it.name == "Kotlin_BigWeakSym" && it.isData }).toBe(true)

            val defFile = File(tempDir, "exports.def")
            expect(task.writeWindowsWeakExportsDef(listOf(bigObjFile), defFile)).toBe(2)
            val defText = defFile.readText()
            expect(defText.contains("Kotlin_BigWeakSym DATA")).toBe(true)
            expect(defText.contains("Kotlin_F")).toBe(true)
            expect(task.writeWindowsWeakExportsDef(emptyList(), File(tempDir, "empty.def"))).toBe(0)

            // 3. extractBundledKlibNativeBinaries (directory klib + zip .klib)
            val dirKlib = File(tempDir, "dir-klib").apply {
                File(this, "default/targets/linux_x64/included/helper.o").apply { parentFile.mkdirs(); writeBytes(ByteArray(16) { 1 }) }
                File(this, "default/targets/linux_x64/native/libextra.a").apply { parentFile.mkdirs(); writeBytes(ByteArray(16) { 2 }) }
            }
            val extractedFromDir = task.extractBundledKlibNativeBinaries(dirKlib, "linux_x64", File(tempDir, "ext-dir"))
            expect(extractedFromDir.size).toBe(2)

            val zipKlib = File(tempDir, "zipped.klib")
            ZipOutputStream(zipKlib.outputStream().buffered()).use { zos ->
                zos.putNextEntry(ZipEntry("default/targets/mingw_x64/included/a.o"))
                zos.write(ByteArray(20) { 3 })
                zos.closeEntry()
                zos.putNextEntry(ZipEntry("default/targets/mingw_x64/native/b.lib"))
                zos.write(ByteArray(20) { 4 })
                zos.closeEntry()
            }
            val extractedFromZip = task.extractBundledKlibNativeBinaries(zipKlib, "mingw_x64", File(tempDir, "ext-zip"))
            expect(extractedFromZip.size).toBe(2)

            // 4. normalizeDirectLdOptions (Linux vs macOS)
            val linuxOpts = task.normalizeDirectLdOptions(
                listOf("-Wl,-z,relro", "-static-libgcc", "-static-libstdc++", "-pthread", "--defsym", "__cxa_demangle=foo", "--defsym=__cxa_demangle=bar", "-lm"),
                isMac = false
            )
            expect(linuxOpts).toEqual(listOf("-z", "relro", "-lpthread", "-lm"))
            val macOpts = task.normalizeDirectLdOptions(listOf("-Wl,-dead_strip", "-static-libgcc", "-pthread"), isMac = true)
            expect(macOpts).toEqual(listOf("-dead_strip", "-static-libgcc", "-pthread"))

            // 5. computeKlibFingerprint, resolveTargetKonanProperty, resolveKonanProperty (cycle guard), loadKonanProperties
            val fpDir = task.computeKlibFingerprint(dirKlib, "linux_x64")
            val fpZip = task.computeKlibFingerprint(zipKlib, "mingw_x64")
            expect(fpDir.length).toBe(64)
            expect(fpZip.length).toBe(64)

            val konanHome = File(tempDir, "konan").apply {
                File(this, "konan").mkdirs()
                File(this, "konan/konan.properties").writeText("a=\$b\nb=val\ncyc=\$cyc\ntargetSysRoot.linux_x64=sysroot/x64\ntargetSysRoot.mingw_x64-linux_x64=sysroot/cross\n")
            }
            val props = task.loadKonanProperties(konanHome)
            expect(task.resolveKonanProperty(props, "a")).toBe("val")
            expect(task.resolveKonanProperty(props, "cyc")?.contains("\$cyc") == true).toBe(true)
            expect(task.resolveTargetKonanProperty(props, "targetSysRoot", "mingw_x64", "linux_x64")).toBe("sysroot/cross")
            expect(task.resolveTargetKonanProperty(props, "targetSysRoot", null, "linux_x64")).toBe("sysroot/x64")

            var missingPropsErr: GradleException? = null
            try {
                task.loadKonanProperties(File(tempDir, "no-konan"))
            } catch (ex: GradleException) {
                missingPropsErr = ex
            }
            expect(missingPropsErr).toBeNotNull()

            // 6. linkOrCopyArtifact & sanitizeFacadeDirName
            val srcArt = File(tempDir, "src.so").apply { writeBytes(byteArrayOf(1, 2, 3)) }
            val dstArt = File(tempDir, "dst/out.so")
            task.linkOrCopyArtifact(srcArt, dstArt)
            task.linkOrCopyArtifact(srcArt, dstArt)
            expect(dstArt.exists() || Files.isSymbolicLink(dstArt.toPath())).toBe(true)
            expect(task.sanitizeFacadeDirName("com.foo:bar/baz")).toBe("com.foo_bar_baz")

            // 7. Companion helpers: linuxExcludedPackageForKlib, readElfDefinedSymbolNames, verifyLinuxSharedLibrarySymbolIsolation
            expect(GenericUiBuildNativeSharedLibsTask.linuxExcludedPackageForKlib("com.nexustools.genericui:desktop", "gtk")).toBe("com.nexustools.genericui.kde")
            expect(GenericUiBuildNativeSharedLibsTask.linuxExcludedPackageForKlib("com.nexustools.genericui:desktop", "kde")).toBe("com.nexustools.genericui.gtk")
            expect(GenericUiBuildNativeSharedLibsTask.linuxExcludedPackageForKlib("com.nexustools.genericui:tests", "gtk")).toBe("com.nexustools.genericui.tests.kde")
            expect(GenericUiBuildNativeSharedLibsTask.linuxExcludedPackageForKlib("com.nexustools.genericui:tests", "kde")).toBe("com.nexustools.genericui.tests.gtk")
            expect(GenericUiBuildNativeSharedLibsTask.linuxExcludedPackageForKlib("other", "gtk")).toBeNull()

            val cleanElf = File(tempDir, "clean.so").apply {
                writeBytes(buildSyntheticElf64WithSymbols(listOf("_Konan_init_com.nexustools.genericui:desktop:0" to 0x12, "local_sym" to 0x02)))
            }
            val globalSyms = GenericUiBuildNativeSharedLibsTask.readElfDefinedSymbolNames(cleanElf, globalFunctionsOnly = true)
            expect(globalSyms.contains("_Konan_init_com.nexustools.genericui:desktop:0")).toBe(true)
            expect(globalSyms.contains("local_sym")).toBe(false)
            GenericUiBuildNativeSharedLibsTask.verifyLinuxSharedLibrarySymbolIsolation("genericui-gtk", "gtk", true, cleanElf)

            val badGtkElf = File(tempDir, "bad-gtk.so").apply {
                writeBytes(buildSyntheticElf64WithSymbols(listOf("kfun:com.nexustools.genericui.kde.KdeApp#<init>()" to 0x12)))
            }
            var isoErr1: GradleException? = null
            try {
                GenericUiBuildNativeSharedLibsTask.verifyLinuxSharedLibrarySymbolIsolation("genericui-gtk", "gtk", true, badGtkElf)
            } catch (ex: GradleException) {
                isoErr1 = ex
            }
            expect(isoErr1?.message?.contains("Backend isolation check failed") == true).toBe(true)

            val badTestsElf = File(tempDir, "bad-tests.so").apply {
                writeBytes(buildSyntheticElf64WithSymbols(listOf("kfun:com.nexustools.genericui.tests.gtk/run()" to 0x12)))
            }
            var isoErr2: GradleException? = null
            try {
                GenericUiBuildNativeSharedLibsTask.verifyLinuxSharedLibrarySymbolIsolation(
                    GenericUiNativeSharedLibraryCatalog.TESTS_GROUP_ID, "kde", true, badTestsElf
                )
            } catch (ex: GradleException) {
                isoErr2 = ex
            }
            expect(isoErr2?.message?.contains("Backend isolation check failed") == true).toBe(true)

            expect(GenericUiBuildNativeSharedLibsTask.isStaticPlatformCacheKlib("org.jetbrains.kotlin.native.platform.posix", "linux_x64")).toBe(true)
            expect(GenericUiBuildNativeSharedLibsTask.isStaticPlatformCacheKlib("org.jetbrains.kotlin.native.platform.posix", "mingw_x64")).toBe(true)
            expect(GenericUiBuildNativeSharedLibsTask.isStaticPlatformCacheKlib("org.jetbrains.kotlin.native.platform.posix", "macos_arm64")).toBe(false)
            expect(GenericUiBuildNativeSharedLibsTask.isManagedSharedLibraryFileName("libgenericui-gtk.so")).toBe(true)
            expect(GenericUiBuildNativeSharedLibsTask.buildKonanOverrideArg("linux_x64", "linux_x64", true).isNotEmpty()).toBe(true)

            // 8. Reflection checks on internal private helpers (copyFacadeSupportToCacheDir, mergePerFileIrFiles error, resolveLlvmHomeDir error)
            val srcMeta = File(tempDir, "meta").apply {
                mkdirs()
                File(this, "metadata.properties").writeText("k=v\n")
                File(this, "bitcode_deps").writeText("")
                File(this, "ir/inline_bodies").apply { parentFile.mkdirs(); writeBytes(byteArrayOf(1)) }
            }
            val dstFacade = File(tempDir, "dst-facade")
            val copyFacadeMethod = GenericUiBuildNativeSharedLibsTask::class.java.declaredMethods.first {
                it.name.startsWith("copyFacadeSupportToCacheDir") && it.parameterCount == 2
            }.apply { isAccessible = true }
            copyFacadeMethod.invoke(task, srcMeta, dstFacade)
            expect(File(dstFacade, "ir/inline_bodies").isFile).toBe(true)

            val mergeIrMethod = GenericUiBuildNativeSharedLibsTask::class.java.getDeclaredMethod("mergePerFileIrFiles", List::class.java, File::class.java, File::class.java)
                .apply { isAccessible = true }
            var missingEmbedErr: Throwable? = null
            try {
                mergeIrMethod.invoke(task, listOf(srcMeta), File(tempDir, "merged-ir"), konanHome)
            } catch (ex: java.lang.reflect.InvocationTargetException) {
                missingEmbedErr = ex.targetException
            }
            expect(missingEmbedErr?.message?.contains("Missing embeddable JAR") == true).toBe(true)

            // configureProject idempotency & no-KMP guard
            val ext = GenericUiExtension()
            GenericUiBuildNativeSharedLibsTask.configureProject(project, ext)
            GenericUiBuildNativeSharedLibsTask.configureProject(project, ext)
            expect(project.extensions.extraProperties.has("genericUiNativeSharedLinkingRegistered")).toBe(true)
        } finally {
            tempDir.deleteRecursively()
        }
    }
}
