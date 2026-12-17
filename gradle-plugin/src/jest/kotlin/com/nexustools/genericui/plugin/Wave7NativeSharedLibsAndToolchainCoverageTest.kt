package com.nexustools.genericui.plugin

import com.nexustools.genericui.plugin.nativebuild.GenericUiAndroidToolchain
import com.nexustools.genericui.plugin.nativebuild.GenericUiCompileJniTask
import com.nexustools.genericui.plugin.nativebuild.GenericUiHostToolchain
import com.nexustools.genericui.plugin.nativebuild.GenericUiJniCmakeSpec
import com.nexustools.genericui.plugin.nativebuild.GenericUiJniLibrarySpec
import com.nexustools.genericui.plugin.nativebuild.GenericUiJniToolchainResolver
import com.nexustools.knode.jest.dsl.JestSuite
import com.nexustools.knode.jest.dsl.JestSuiteNode
import com.nexustools.knode.jest.dsl.expect
import com.nexustools.knode.jest.dsl.jestSuite
import com.sun.net.httpserver.HttpServer
import org.gradle.api.GradleException
import org.gradle.testfixtures.ProjectBuilder
import java.io.ByteArrayOutputStream
import java.io.File
import java.lang.reflect.InvocationTargetException
import java.net.InetSocketAddress
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.charset.StandardCharsets
import java.nio.file.Files
import java.util.Properties
import java.util.jar.JarEntry
import java.util.jar.JarOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import javax.tools.ToolProvider

private fun wave7Unwrap(block: () -> Unit): Throwable? = try {
    block()
    null
} catch (ex: InvocationTargetException) {
    ex.targetException ?: ex
} catch (ex: Throwable) {
    ex
}

private fun wave7BuildPe64NoopExeBytes(): ByteArray {
    val buf = ByteArray(0x400)
    val bb = ByteBuffer.wrap(buf).order(ByteOrder.LITTLE_ENDIAN)
    buf[0] = 'M'.code.toByte()
    buf[1] = 'Z'.code.toByte()
    bb.putInt(0x3C, 0x80)
    buf[0x80] = 'P'.code.toByte()
    buf[0x81] = 'E'.code.toByte()
    bb.putShort(0x84, 0x8664.toShort())
    bb.putShort(0x86, 1)
    bb.putShort(0x94, 240)
    bb.putShort(0x96, 0x0022)
    val opt = 0x98
    bb.putShort(opt, 0x020B)
    buf[opt + 2] = 14
    bb.putInt(opt + 4, 0x200)
    bb.putInt(opt + 16, 0x1000)
    bb.putInt(opt + 20, 0x1000)
    bb.putLong(opt + 24, 0x140000000L)
    bb.putInt(opt + 32, 0x1000)
    bb.putInt(opt + 36, 0x200)
    bb.putShort(opt + 40, 6)
    bb.putShort(opt + 48, 6)
    bb.putInt(opt + 56, 0x2000)
    bb.putInt(opt + 60, 0x200)
    bb.putShort(opt + 68, 3)
    bb.putShort(opt + 70, 0x8160.toShort())
    bb.putLong(opt + 72, 0x100000L)
    bb.putLong(opt + 80, 0x1000L)
    bb.putLong(opt + 88, 0x100000L)
    bb.putLong(opt + 96, 0x1000L)
    bb.putInt(opt + 108, 16)
    val sec = opt + 240
    ".text".toByteArray(Charsets.US_ASCII).forEachIndexed { idx, b -> buf[sec + idx] = b }
    bb.putInt(sec + 8, 0x100)
    bb.putInt(sec + 12, 0x1000)
    bb.putInt(sec + 16, 0x200)
    bb.putInt(sec + 20, 0x200)
    bb.putInt(sec + 36, 0x60000020)
    // xor eax, eax; ret
    buf[0x200] = 0x31
    buf[0x201] = 0xC0.toByte()
    buf[0x202] = 0xC3.toByte()
    return buf
}

private fun wave7WriteNoopTool(binDir: File, baseName: String): File {
    val isWin = System.getProperty("os.name").orEmpty().lowercase().contains("win")
    val file = File(binDir, if (isWin) "$baseName.exe" else baseName)
    file.parentFile?.mkdirs()
    if (isWin) {
        file.writeBytes(wave7BuildPe64NoopExeBytes())
    } else {
        file.writeText("#!/bin/sh\nexit 0\n", Charsets.UTF_8)
        file.setExecutable(true, false)
    }
    return file
}

private fun wave7BuildElf64Obj(symbols: List<Pair<String, Int>>): ByteArray {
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
    val bytes = ByteArray(total)
    val bb = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
    bytes[0] = 0x7F; bytes[1] = 'E'.code.toByte(); bytes[2] = 'L'.code.toByte(); bytes[3] = 'F'.code.toByte()
    bytes[4] = 2; bytes[5] = 1
    bb.putShort(16, 1) // ET_REL
    bb.putLong(40, shOff.toLong())
    bb.putShort(58, 64)
    bb.putShort(60, 3)
    symbols.forEachIndexed { idx, (_, stInfo) ->
        val pos = dynsymOff + (1 + idx) * 24
        bb.putInt(pos, nameOffsets[idx])
        bytes[pos + 4] = stInfo.toByte()
        bb.putShort(pos + 6, 1)
    }
    System.arraycopy(strBytes, 0, bytes, dynstrOff, strBytes.size)
    val sec1 = shOff + 64
    bb.putInt(sec1 + 4, 2) // SHT_SYMTAB
    bb.putLong(sec1 + 24, dynsymOff.toLong())
    bb.putLong(sec1 + 32, (symCount * 24).toLong())
    bb.putInt(sec1 + 40, 2)
    bb.putLong(sec1 + 56, 24L)
    val sec2 = shOff + 128
    bb.putInt(sec2 + 4, 3) // SHT_STRTAB
    bb.putLong(sec2 + 24, dynstrOff.toLong())
    bb.putLong(sec2 + 32, strBytes.size.toLong())
    return bytes
}

private fun wave7BuildCoffWeakObj(symbolName: String): ByteArray {
    val strTable = ByteArrayOutputStream().apply { write(ByteArray(4)) }
    val nameOff = strTable.size()
    strTable.write(symbolName.toByteArray(Charsets.US_ASCII))
    strTable.write(0)
    val strBytes = strTable.toByteArray()
    ByteBuffer.wrap(strBytes).order(ByteOrder.LITTLE_ENDIAN).putInt(0, strBytes.size)

    val symTableOff = 20 + 40
    val strTableOff = symTableOff + 18
    val out = ByteArray(strTableOff + strBytes.size)
    val bb = ByteBuffer.wrap(out).order(ByteOrder.LITTLE_ENDIAN)
    bb.putShort(0, 0x8664.toShort())
    bb.putShort(2, 1)
    bb.putInt(8, symTableOff)
    bb.putInt(12, 1)
    ".text".toByteArray(Charsets.US_ASCII).forEachIndexed { i, b -> out[20 + i] = b }
    bb.putInt(20 + 36, 0x60001020)
    bb.putInt(symTableOff, 0)
    bb.putInt(symTableOff + 4, nameOff)
    bb.putShort(symTableOff + 12, 1)
    bb.putShort(symTableOff + 14, 0x20)
    out[symTableOff + 16] = 2 // IMAGE_SYM_CLASS_EXTERNAL
    System.arraycopy(strBytes, 0, out, strTableOff, strBytes.size)
    return out
}

private fun wave7WriteKlibDir(
    parent: File,
    folderName: String,
    uniqueName: String,
    depends: List<String>,
    linkerOpts: List<String> = emptyList(),
    nativePayloads: Map<String, ByteArray> = emptyMap()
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
    for ((rel, bytes) in nativePayloads) {
        File(dir, rel).apply {
            parentFile?.mkdirs()
            writeBytes(bytes)
        }
    }
    return dir
}

private fun wave7BuildFullSyntheticEmbeddableJar(destJar: File, workDir: File): Boolean {
    val compiler = ToolProvider.getSystemJavaCompiler() ?: return false
    val srcRoot = File(workDir, "emb-src").apply { mkdirs() }
    val clsRoot = File(workDir, "emb-cls").apply { mkdirs() }

    val serializerNames = listOf(
        "InlineFunctionBodyReferenceSerializer",
        "ClassFieldsSerializer",
        "EagerInitializedPropertySerializer",
        "TrivialGettersSerializer"
    )
    val srcFiles = mutableListOf<File>()
    val serPkgDir = File(srcRoot, "org/jetbrains/kotlin/backend/konan/serialization").apply { mkdirs() }
    for (clsName in serializerNames) {
        srcFiles += File(serPkgDir, "$clsName.java").apply {
            writeText(
                """
                package org.jetbrains.kotlin.backend.konan.serialization;
                import java.util.List;
                public class $clsName {
                    public static final $clsName INSTANCE = new $clsName();
                    public void deserializeTo(byte[] input, List<Object> out) {
                        for (byte b : input) out.add(Byte.valueOf(b));
                    }
                    public byte[] serialize(List<Object> items) {
                        byte[] res = new byte[items.size()];
                        for (int i = 0; i < items.size(); i++) res[i] = ((Byte) items.get(i)).byteValue();
                        return res;
                    }
                }
                """.trimIndent(),
                Charsets.UTF_8
            )
        }
    }

    val utilPkgDir = File(srcRoot, "org/jetbrains/kotlin/cli/utilities").apply { mkdirs() }
    srcFiles += File(utilPkgDir, "MainKt.java").apply {
        writeText(
            """
            package org.jetbrains.kotlin.cli.utilities;
            import java.io.*;
            import java.nio.charset.StandardCharsets;
            import java.nio.file.*;
            import java.util.*;

            public class MainKt {
                public static void main(String[] args) throws Exception {
                    List<String> expanded = new ArrayList<>();
                    for (String a : args) {
                        if (a.startsWith("@")) {
                            File af = new File(a.substring(1));
                            if (af.isFile()) {
                                for (String line : Files.readAllLines(af.toPath(), StandardCharsets.UTF_8)) {
                                    String t = line.trim();
                                    if (!t.isEmpty()) expanded.add(t);
                                }
                            }
                        } else {
                            expanded.add(a);
                        }
                    }
                    String produce = "dynamic_cache";
                    String target = "linux_x64";
                    String addCache = null;
                    String cacheDir = null;
                    String tmpDir = null;
                    boolean perFile = false;
                    for (int i = 0; i < expanded.size(); i++) {
                        String tok = expanded.get(i);
                        if (tok.equals("-produce") && i + 1 < expanded.size()) produce = expanded.get(++i);
                        else if (tok.equals("-target") && i + 1 < expanded.size()) target = expanded.get(++i);
                        else if (tok.startsWith("-Xadd-cache=")) addCache = tok.substring("-Xadd-cache=".length());
                        else if (tok.startsWith("-Xcache-directory=") && cacheDir == null) cacheDir = tok.substring("-Xcache-directory=".length());
                        else if (tok.startsWith("-Xtemporary-files-dir=")) tmpDir = tok.substring("-Xtemporary-files-dir=".length());
                        else if (tok.equals("-Xmake-per-file-cache")) perFile = true;
                    }
                    if (addCache == null || cacheDir == null || tmpDir == null) return;
                    String uniqueName = "unknown";
                    File manifest = new File(addCache, "default/manifest");
                    if (manifest.isFile()) {
                        for (String line : Files.readAllLines(manifest.toPath(), StandardCharsets.UTF_8)) {
                            if (line.startsWith("unique_name=")) {
                                uniqueName = line.substring("unique_name=".length()).trim().replace("\\:", ":");
                                break;
                            }
                        }
                    }
                    String stem = uniqueName.replace(':', '_').replace('/', '_');
                    if (perFile) {
                        File pfDir = new File(cacheDir, stem + "-per-file-cache");
                        File partA = new File(pfDir, "partA");
                        new File(partA, "bin").mkdirs();
                        new File(partA, "ir").mkdirs();
                        Files.write(new File(pfDir, "metadata.properties").toPath(), "k=v\n".getBytes(StandardCharsets.UTF_8));
                        Files.write(new File(partA, "bin/bitcode_deps").toPath(), (uniqueName + "|self\ndep|1\n").getBytes(StandardCharsets.UTF_8));
                        for (String ir : new String[]{"inline_bodies", "class_fields", "eager_init", "trivial_getters"}) {
                            Files.write(new File(partA, "ir/" + ir).toPath(), new byte[]{1, 2});
                        }
                        File kdeObjDir = new File(tmpDir, "com.nexustools.genericui.kde");
                        kdeObjDir.mkdirs();
                        Files.write(new File(kdeObjDir, "Kde.o").toPath(), new byte[]{1});
                        File okObjDir = new File(tmpDir, "partA");
                        okObjDir.mkdirs();
                        Files.write(new File(okObjDir, "Ok.o").toPath(), new byte[]{1});
                    } else {
                        File mono = new File(cacheDir, stem + "-cache");
                        new File(mono, "bin").mkdirs();
                        new File(mono, "ir").mkdirs();
                        Files.write(new File(mono, "metadata.properties").toPath(), "k=v\n".getBytes(StandardCharsets.UTF_8));
                        Files.write(new File(mono, "bin/bitcode_deps").toPath(), new byte[0]);
                        Files.write(new File(mono, "ir/inline_bodies").toPath(), new byte[]{1});
                        String binName = produce.equals("static_cache")
                            ? ("lib" + stem + "-cache.a")
                            : (target.startsWith("mingw") ? (stem + "-cache.dll") : ("lib" + stem + "-cache.so"));
                        Files.write(new File(mono, "bin/" + binName).toPath(), "artifact".getBytes(StandardCharsets.UTF_8));
                        File objDir = new File(tmpDir, "objs");
                        objDir.mkdirs();
                        byte[] objBytes = Files.readAllBytes(new File(addCache, "default/manifest").toPath());
                        File sampleObj = new File(addCache, "sample.o");
                        if (sampleObj.isFile()) objBytes = Files.readAllBytes(sampleObj.toPath());
                        Files.write(new File(objDir, "unit.o").toPath(), objBytes);
                    }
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
        *listOf("-d", clsRoot.absolutePath).plus(srcFiles.map { it.absolutePath }).toTypedArray()
    )
    if (rc != 0) return false

    destJar.parentFile?.mkdirs()
    JarOutputStream(destJar.outputStream().buffered()).use { jos ->
        clsRoot.walkTopDown().filter { it.isFile }.forEach { f ->
            val rel = f.relativeTo(clsRoot).invariantSeparatorsPath
            jos.putNextEntry(JarEntry(rel))
            f.inputStream().use { it.copyTo(jos) }
            jos.closeEntry()
        }
    }
    return destJar.isFile
}

@JestSuite
val wave7NativeSharedLibsAndToolchainSuite: JestSuiteNode = jestSuite("Wave7 NativeSharedLibs & JNI Toolchain Coverage") {

    it("GenericUiBuildNativeSharedLibsTask executes buildGroupIntoCache for Linux and Windows including static platform cache, weak COFF exports, embedded resources, and klib zip extraction", timeoutMs = 60_000L) {
        val tempDir = Files.createTempDirectory("wave7-native-group").toFile()
        try {
            val project = ProjectBuilder.builder().withProjectDir(tempDir).build()
            val task = project.tasks.register("buildNativeW7", GenericUiBuildNativeSharedLibsTask::class.java).get()
            val cls = GenericUiBuildNativeSharedLibsTask::class.java

            val konanHome = File(tempDir, "konan-home-2.4").apply { mkdirs() }
            val konanData = File(tempDir, "konan-data").apply { mkdirs() }
            val depsDir = File(konanData, "dependencies").apply { mkdirs() }
            val hostKonan = GenericUiKonanCompilerShim.hostKonanTargetName()

            val llvmDir = File(depsDir, "llvm-16").apply { mkdirs() }
            val llvmBin = File(llvmDir, "bin").apply { mkdirs() }
            wave7WriteNoopTool(llvmBin, "clang")
            wave7WriteNoopTool(llvmBin, "clang++")
            wave7WriteNoopTool(llvmBin, "ld.lld")
            wave7WriteNoopTool(llvmBin, "llvm-ar")

            val linSysroot = File(depsDir, "sysroot-lin").apply {
                File(this, "usr/lib64").mkdirs()
                File(this, "usr/lib64/crti.o").writeBytes(byteArrayOf(1))
                File(this, "usr/lib64/crtn.o").writeBytes(byteArrayOf(1))
                File(this, "gcc/crtbeginS.o").apply { parentFile?.mkdirs(); writeBytes(byteArrayOf(1)) }
                File(this, "gcc/crtendS.o").writeBytes(byteArrayOf(1))
            }
            val winSysroot = File(depsDir, "sysroot-win").apply { mkdirs() }
            expect(linSysroot.isDirectory && winSysroot.isDirectory).toBe(true)

            File(konanHome, "konan/konan.properties").apply {
                parentFile?.mkdirs()
                writeText(
                    """
                    llvmHome.$hostKonan=llvm-16
                    targetSysRoot.linux_x64=sysroot-lin
                    libGcc.linux_x64=gcc
                    targetSysRoot.mingw_x64=sysroot-win
                    """.trimIndent() + "\n",
                    Charsets.UTF_8
                )
            }
            val embJar = File(konanHome, "konan/lib/kotlin-native-compiler-embeddable.jar")
            val builtEmb = wave7BuildFullSyntheticEmbeddableJar(embJar, tempDir)
            expect(builtEmb).toBe(true)

            // Fake shim JAR with empty manifest (so java -cp shim:embeddable finds MainKt)
            val shimJar = File(tempDir, "shim.jar").apply {
                JarOutputStream(outputStream().buffered()).use { jos ->
                    jos.putNextEntry(JarEntry("META-INF/MANIFEST.MF"))
                    jos.write("Manifest-Version: 1.0\n".toByteArray())
                    jos.closeEntry()
                }
            }

            val klibsRoot = File(tempDir, "klibs").apply { mkdirs() }
            val coffSampleObj = wave7BuildCoffWeakObj("Kotlin_TestWeakSym")
            val stdlibKlib = wave7WriteKlibDir(
                klibsRoot,
                "stdlib",
                "stdlib",
                emptyList(),
                nativePayloads = mapOf("sample.o" to coffSampleObj)
            )
            val posixKlib = wave7WriteKlibDir(
                klibsRoot,
                "posix",
                "org.jetbrains.kotlin.native.platform.posix",
                listOf("stdlib"),
                nativePayloads = mapOf("sample.o" to coffSampleObj)
            )
            val commonKlib = wave7WriteKlibDir(
                klibsRoot,
                "common",
                "com.nexustools.genericui:common",
                listOf("stdlib", "org.jetbrains.kotlin.native.platform.posix"),
                nativePayloads = mapOf(
                    "sample.o" to wave7BuildElf64Obj(listOf("kfun:commonInit" to 0x12)),
                    "default/targets/linux_x64/included/extra.o" to byteArrayOf(1, 2, 3, 4, 5, 6, 7, 8, 9),
                    "default/targets/linux_x64/native/libextra.a" to "!<arch>\n1234567890".toByteArray(),
                    "default/targets/mingw_x64/included/wextra.o" to byteArrayOf(1, 2, 3, 4, 5, 6, 7, 8, 9),
                    "default/targets/mingw_x64/native/libwextra.a" to "!<arch>\n1234567890".toByteArray()
                )
            )

            // Also test zip .klib extraction branch (lines 1690-1709)
            val zipKlib = File(klibsRoot, "bundled.klib").apply {
                ZipOutputStream(outputStream().buffered()).use { zos ->
                    zos.putNextEntry(ZipEntry("default/targets/linux_x64/included/z.o"))
                    zos.write("1234567890".toByteArray())
                    zos.closeEntry()
                    zos.putNextEntry(ZipEntry("default/targets/linux_x64/native/libz.a"))
                    zos.write("!<arch>\n1234567890".toByteArray())
                    zos.closeEntry()
                }
            }
            val extractedZip = task.extractBundledKlibNativeBinaries(zipKlib, "linux_x64", File(tempDir, "zip-ext"))
            expect(extractedZip.size).toBe(2)

            val buildGroupMethod = cls.declaredMethods.first { it.name == "buildGroupIntoCache" }
                .apply { isAccessible = true }
            val konanProps = task.loadKonanProperties(konanHome)

            // 1. Linux buildGroupIntoCache: upstream group (with static platform klib) + common group with embedded payloads
            val linCacheRoot = File(tempDir, "lin-cache").apply { mkdirs() }
            val linUpDir = File(linCacheRoot, "groups/klib-up").apply {
                File(this, "lib").mkdirs()
                File(this, "lib/libklib.so").writeBytes(byteArrayOf(1, 2, 3))
                val fMeta = File(this, "facades/stdlib").apply { mkdirs() }
                File(fMeta, "unique_name").writeText("stdlib")
                File(fMeta, "metadata.properties").writeText("k=v\n")
                File(fMeta, "bitcode_deps").writeText("")
                File(fMeta, "ir/x").apply { parentFile?.mkdirs(); writeBytes(byteArrayOf(1)) }

                val pMeta = File(this, "facades/posix").apply { mkdirs() }
                File(pMeta, "unique_name").writeText("org.jetbrains.kotlin.native.platform.posix")
                File(pMeta, "metadata.properties").writeText("k=v\n")
                File(pMeta, "bitcode_deps").writeText("")
                val pStem = GenericUiNativeSharedLibraryCatalog.cacheStem("org.jetbrains.kotlin.native.platform.posix")
                File(pMeta, "lib$pStem-cache.a").writeBytes("!<arch>\n".toByteArray())
            }
            val linCommonInfo = GenericUiNativeSharedLibraryCatalog.KlibManifestInfo(
                commonKlib, "com.nexustools.genericui:common",
                listOf("stdlib", "org.jetbrains.kotlin.native.platform.posix"), emptyList(), listOf("linux_x64"), false
            )
            val linStdInfo = GenericUiNativeSharedLibraryCatalog.KlibManifestInfo(
                stdlibKlib, "stdlib", emptyList(), emptyList(), listOf("linux_x64"), false
            )
            val linPosixInfo = GenericUiNativeSharedLibraryCatalog.KlibManifestInfo(
                posixKlib, "org.jetbrains.kotlin.native.platform.posix", listOf("stdlib"), emptyList(), listOf("linux_x64"), false
            )
            val linGroup = GenericUiNativeSharedLibraryCatalog.SharedLibraryGroupPlan(
                groupId = "genericui-common",
                sharedLibraryFileName = "libgenericui-common.so",
                klibs = listOf(linCommonInfo),
                upstreamGroupIds = listOf("klib")
            )
            val linPersist = File(linCacheRoot, "groups/genericui-common-fp1")
            buildGroupMethod.invoke(
                task,
                linGroup,
                linPersist,
                linCacheRoot,
                mapOf("klib" to linUpDir),
                mapOf(
                    "stdlib" to linStdInfo,
                    "org.jetbrains.kotlin.native.platform.posix" to linPosixInfo,
                    "com.nexustools.genericui:common" to linCommonInfo
                ),
                mapOf(
                    "stdlib" to "fp0",
                    "org.jetbrains.kotlin.native.platform.posix" to "fp1",
                    "com.nexustools.genericui:common" to "fp2"
                ),
                mapOf("app/hello.txt" to "world".toByteArray()),
                konanHome,
                konanData,
                konanProps,
                hostKonan,
                "linux_x64",
                "gtk",
                true,
                true,
                shimJar
            )
            expect(File(linPersist, ".complete").isFile).toBe(true)

            // Missing upstream static archive error branch (line 456)
            val missingStaticDir = File(linCacheRoot, "groups/bad-up").apply {
                val pMeta = File(this, "facades/posix").apply { mkdirs() }
                File(pMeta, "unique_name").writeText("org.jetbrains.kotlin.native.platform.posix")
                File(pMeta, "metadata.properties").writeText("k=v\n")
                File(pMeta, "bitcode_deps").writeText("")
            }
            val missingStaticErr = wave7Unwrap {
                buildGroupMethod.invoke(
                    task,
                    linGroup,
                    File(linCacheRoot, "groups/genericui-common-bad"),
                    linCacheRoot,
                    mapOf("klib" to missingStaticDir),
                    mapOf("com.nexustools.genericui:common" to linCommonInfo),
                    mapOf("com.nexustools.genericui:common" to "fp2"),
                    emptyMap<String, ByteArray>(),
                    konanHome,
                    konanData,
                    konanProps,
                    hostKonan,
                    "linux_x64",
                    "gtk",
                    false,
                    true,
                    shimJar
                )
            }
            expect(missingStaticErr is GradleException).toBe(true)

            // 2. Windows buildGroupIntoCache: stdlib (weak exports) + posix (static platform archive via COFF partitioner) + common (with RC embedding)
            val winCacheRoot = File(tempDir, "win-cache").apply { mkdirs() }
            val winGroup = GenericUiNativeSharedLibraryCatalog.SharedLibraryGroupPlan(
                groupId = "klib",
                sharedLibraryFileName = "klib.dll",
                klibs = listOf(linStdInfo, linPosixInfo, linCommonInfo),
                upstreamGroupIds = emptyList()
            )
            val winPersist = File(winCacheRoot, "groups/klib-win1")
            buildGroupMethod.invoke(
                task,
                winGroup,
                winPersist,
                winCacheRoot,
                emptyMap<String, File>(),
                mapOf(
                    "stdlib" to linStdInfo,
                    "org.jetbrains.kotlin.native.platform.posix" to linPosixInfo,
                    "com.nexustools.genericui:common" to linCommonInfo
                ),
                mapOf(
                    "stdlib" to "fpw0",
                    "org.jetbrains.kotlin.native.platform.posix" to "fpw1",
                    "com.nexustools.genericui:common" to "fpw2"
                ),
                mapOf("app/data.bin" to byteArrayOf(1, 2, 3)),
                konanHome,
                konanData,
                konanProps,
                hostKonan,
                "mingw_x64",
                "windows",
                false,
                true,
                shimJar
            )
            expect(File(winPersist, ".complete").isFile).toBe(true)

            // 3. Direct helper branches: buildWindowsPlatformDeadIntrinsicStubObject (returns null with noop clang++),
            //    normalizeDirectLdOptions, verifyLinuxSharedLibrarySymbolIsolation (gtk/kde/tests pass & fail),
            //    readElfDefinedSymbolNames (truncated, non-ELF, ELF32, globalFunctionsOnly), linkOrCopyArtifact overwrite
            val stubMethod = cls.declaredMethods.first { it.name == "buildWindowsPlatformDeadIntrinsicStubObject" }
                .apply { isAccessible = true }
            val stubRes = stubMethod.invoke(
                task,
                llvmDir, depsDir, konanProps, "mingw_x64",
                emptyList<File>(), emptyList<File>(), emptyList<File>(), listOf("-luser32"), tempDir
            )
            expect(stubRes).toBeNull()

            expect(
                task.normalizeDirectLdOptions(
                    listOf("-Wl,-rpath,/a,--gc-sections", "-static-libgcc", "-static-libstdc++", "-pthread", "--defsym", "__cxa_demangle=x", "--defsym=__cxa_demangle=y", "-lz"),
                    isMac = false
                )
            ).toEqual(listOf("-rpath", "/a", "--gc-sections", "-lpthread", "-lz"))
            expect(
                task.normalizeDirectLdOptions(listOf("-static-libgcc", "-pthread"), isMac = true)
            ).toEqual(listOf("-static-libgcc", "-pthread"))

            val truncElf = File(tempDir, "trunc.o").apply { writeBytes(byteArrayOf(1, 2)) }
            val badMagicElf = File(tempDir, "bad.o").apply { writeBytes(ByteArray(64)) }
            val elf32 = File(tempDir, "e32.o").apply {
                val b = ByteArray(64)
                b[0] = 0x7F; b[1] = 'E'.code.toByte(); b[2] = 'L'.code.toByte(); b[3] = 'F'.code.toByte()
                b[4] = 1; b[5] = 1
                writeBytes(b)
            }
            expect(GenericUiBuildNativeSharedLibsTask.readElfDefinedSymbolNames(truncElf).isEmpty()).toBe(true)
            expect(GenericUiBuildNativeSharedLibsTask.readElfDefinedSymbolNames(badMagicElf).isEmpty()).toBe(true)
            expect(GenericUiBuildNativeSharedLibsTask.readElfDefinedSymbolNames(elf32).isEmpty()).toBe(true)

            val gtkCleanSo = File(tempDir, "libgenericui-gtk.so").apply {
                writeBytes(wave7BuildElf64Obj(listOf("kfun:com.nexustools.genericui.gtk#draw()" to 0x12)))
            }
            val kdeLeakSo = File(tempDir, "libgenericui-gtk-bad.so").apply {
                writeBytes(wave7BuildElf64Obj(listOf("kfun:com.nexustools.genericui.kde#draw()" to 0x12)))
            }
            val testsLeakSo = File(tempDir, "libgenericui-tests-bad.so").apply {
                writeBytes(wave7BuildElf64Obj(listOf("kfun:com.nexustools.genericui.tests.gtk#run()" to 0x12)))
            }
            GenericUiBuildNativeSharedLibsTask.verifyLinuxSharedLibrarySymbolIsolation("genericui-gtk", "gtk", true, gtkCleanSo)
            expect(wave7Unwrap {
                GenericUiBuildNativeSharedLibsTask.verifyLinuxSharedLibrarySymbolIsolation("genericui-gtk", "gtk", true, kdeLeakSo)
            } is GradleException).toBe(true)
            expect(wave7Unwrap {
                GenericUiBuildNativeSharedLibsTask.verifyLinuxSharedLibrarySymbolIsolation("genericui-kde", "kde", true, gtkCleanSo)
            } is GradleException).toBe(true)
            expect(wave7Unwrap {
                GenericUiBuildNativeSharedLibsTask.verifyLinuxSharedLibrarySymbolIsolation(
                    GenericUiNativeSharedLibraryCatalog.TESTS_GROUP_ID, "kde", true, testsLeakSo
                )
            } is GradleException).toBe(true)
            expect(GenericUiBuildNativeSharedLibsTask.readElfDefinedSymbolNames(gtkCleanSo, globalFunctionsOnly = true).size).toBe(1)

            val srcArt = File(tempDir, "art-src.so").apply { writeText("abc") }
            val dstArt = File(tempDir, "art-dst.so").apply { writeText("old") }
            task.linkOrCopyArtifact(srcArt, dstArt)
            expect(dstArt.exists()).toBe(true)
        } finally {
            tempDir.deleteRecursively()
        }
    }

    it("GenericUiJniToolchainResolver & GenericUiCompileJniTask cover multi-OS host resolution, HTTP dep extraction, local.properties NDK, JNI header generation, and CMake Android/Host builds", timeoutMs = 60_000L) {
        val tempDir = Files.createTempDirectory("wave7-jni-full").toFile()
        val origOsName = System.getProperty("os.name")
        val origOsArch = System.getProperty("os.arch")
        val resolverCls = GenericUiJniToolchainResolver::class.java

        // Start a local HTTP server serving a valid zip + 404 for ensureKonanDependencyDir
        val zipPayloadBytes = ByteArrayOutputStream().use { baos ->
            ZipOutputStream(baos).use { zos ->
                zos.putNextEntry(ZipEntry("target-sysroot-w7/sysroot/usr/include/jni.h"))
                zos.write("/* jni */\n".toByteArray(Charsets.UTF_8))
                zos.closeEntry()
            }
            baos.toByteArray()
        }
        val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        server.createContext("/target-sysroot-w7.zip") { exchange ->
            exchange.sendResponseHeaders(200, zipPayloadBytes.size.toLong())
            exchange.responseBody.use { it.write(zipPayloadBytes) }
        }
        server.createContext("/") { exchange ->
            exchange.sendResponseHeaders(404, -1)
            exchange.close()
        }
        server.start()

        try {
            val baseUrl = "http://127.0.0.1:${server.address.port}"
            val depsDir = File(tempDir, "http-deps").apply { mkdirs() }

            // 1. Download & extract zip archive from embedded HTTP server
            System.setProperty("os.name", "Windows 11")
            val extracted = GenericUiJniToolchainResolver.ensureKonanDependencyDir(
                depsDir, "target-sysroot-w7", "target-sysroot-", "-w7", baseUrl, true
            )
            expect(extracted != null && File(extracted, "sysroot/usr/include/jni.h").isFile).toBe(true)
            // Cache hit on second call
            val cached = GenericUiJniToolchainResolver.ensureKonanDependencyDir(
                depsDir, "target-sysroot-w7", "target-sysroot-", "-w7", baseUrl, true
            )
            expect(cached?.canonicalPath).toBe(extracted?.canonicalPath)

            // Error path when server returns 404
            System.setProperty("os.name", "Linux")
            val dlErr = wave7Unwrap {
                GenericUiJniToolchainResolver.ensureKonanDependencyDir(
                    depsDir, "missing-dep-w7", "missing-", "-w7", baseUrl, true
                )
            }
            expect(dlErr is GradleException).toBe(true)

            // 2. mapHostLibraryName & resolveHostToolchain across macOS / Linux / Windows
            val ghDir = File(tempDir, "gradle-home").apply { mkdirs() }
            val konanHome = File(tempDir, "konan-home").apply {
                File(this, "konan").mkdirs()
                File(this, "konan/konan.properties").writeText(
                    """
                    llvmHome.macos_arm64=llvm-mac
                    llvmHome.linux_x64=llvm-lin
                    llvmHome.mingw_x64=llvm-win
                    toolchainDependency.mingw_x64=mingw-win
                    targetSysRoot.linux_x64=lin-sysroot
                    """.trimIndent() + "\n"
                )
            }
            val konanData = File(tempDir, "konan-data").apply { mkdirs() }
            val kdDeps = File(konanData, "dependencies").apply { mkdirs() }
            val linSysroot = File(kdDeps, "lin-sysroot").apply { mkdirs() }
            val winSysroot = File(kdDeps, "mingw-win").apply { mkdirs() }
            File(kdDeps, "llvm-mac/bin/clang").apply { parentFile?.mkdirs(); writeText("c") }
            File(kdDeps, "llvm-mac/bin/clang++").writeText("c++")
            File(kdDeps, "llvm-mac/bin/llvm-ar").writeText("ar")
            File(kdDeps, "llvm-lin/bin/clang").apply { parentFile?.mkdirs(); writeText("c") }
            File(kdDeps, "llvm-lin/bin/clang++").writeText("c++")
            File(kdDeps, "llvm-lin/bin/ld.lld").writeText("lld")
            File(kdDeps, "llvm-lin/bin/llvm-ar").writeText("ar")
            File(kdDeps, "llvm-win/bin/clang.exe").apply { parentFile?.mkdirs(); writeText("c") }
            File(kdDeps, "llvm-win/bin/clang++.exe").writeText("c++")
            File(kdDeps, "llvm-win/bin/ld.lld.exe").writeText("lld")
            File(kdDeps, "llvm-win/bin/llvm-ar.exe").writeText("ar")
            expect(linSysroot.isDirectory && winSysroot.isDirectory).toBe(true)

            System.setProperty("os.name", "Mac OS X")
            System.setProperty("os.arch", "aarch64")
            expect(GenericUiJniToolchainResolver.mapHostLibraryName("foo")).toBe("libfoo.dylib")
            expect(GenericUiJniToolchainResolver.mapHostLibraryName("libfoo.dylib")).toBe("libfoo.dylib")
            expect(GenericUiJniToolchainResolver.mapHostLibraryName("libfoo")).toBe("libfoo.dylib")
            val macTc = GenericUiJniToolchainResolver.resolveHostToolchain(tempDir, ghDir, konanHome, konanData)
            expect(macTc.osName).toBe("macos")
            expect(macTc.targetTriple).toBe("arm64-apple-macos")

            System.setProperty("os.name", "Linux")
            System.setProperty("os.arch", "x86_64")
            expect(GenericUiJniToolchainResolver.mapHostLibraryName("foo")).toBe("libfoo.so")
            expect(GenericUiJniToolchainResolver.mapHostLibraryName("libfoo.so")).toBe("libfoo.so")
            expect(GenericUiJniToolchainResolver.mapHostLibraryName("libfoo")).toBe("libfoo.so")
            val linTc = GenericUiJniToolchainResolver.resolveHostToolchain(tempDir, ghDir, konanHome, konanData)
            expect(linTc.osName).toBe("linux")
            expect(linTc.targetTriple).toBe("x86_64-unknown-linux-gnu")

            System.setProperty("os.name", "Windows 11")
            System.setProperty("os.arch", "amd64")
            expect(GenericUiJniToolchainResolver.mapHostLibraryName("foo")).toBe("foo.dll")
            expect(GenericUiJniToolchainResolver.mapHostLibraryName("foo.dll")).toBe("foo.dll")
            val winTc = GenericUiJniToolchainResolver.resolveHostToolchain(tempDir, ghDir, konanHome, konanData)
            expect(winTc.osName).toBe("windows")
            expect(winTc.targetTriple).toBe("x86_64-pc-windows-gnu")

            System.setProperty("os.name", origOsName)
            System.setProperty("os.arch", origOsArch)

            // 3. findInstalledAndroidNdk via local.properties ndk.dir & sdk.dir
            val isWinNow = GenericUiJniToolchainResolver.normalizedHostOs() == "windows"
            val hostTagField = resolverCls.getDeclaredMethod("resolveNdkHostPrebuiltTag").apply { isAccessible = true }
            val ndkTag = hostTagField.invoke(GenericUiJniToolchainResolver) as String
            val fakeNdk = File(tempDir, "fake-ndk").apply {
                File(this, "toolchains/llvm/prebuilt/$ndkTag/sysroot").mkdirs()
                File(this, "toolchains/llvm/prebuilt/$ndkTag/bin/clang${if (isWinNow) ".exe" else ""}").apply {
                    parentFile?.mkdirs(); writeText("c")
                }
            }
            val projNdk = File(tempDir, "proj-ndk").apply {
                mkdirs()
                File(this, "local.properties").writeText("ndk.dir=${fakeNdk.invariantSeparatorsPath}\n")
            }
            expect(GenericUiJniToolchainResolver.findInstalledAndroidNdk(projNdk)?.canonicalPath).toBe(fakeNdk.canonicalPath)

            val fakeSdk = File(tempDir, "fake-sdk").apply {
                File(this, "ndk/27.0.1/toolchains/llvm/prebuilt/$ndkTag/sysroot").mkdirs()
                wave7WriteNoopTool(File(this, "cmake/3.22.1/bin"), "cmake")
            }
            val projSdk = File(tempDir, "proj-sdk").apply {
                mkdirs()
                File(this, "local.properties").writeText("sdk.dir=${fakeSdk.invariantSeparatorsPath}\n")
            }
            expect(GenericUiJniToolchainResolver.findInstalledAndroidNdk(projSdk)?.name).toBe("27.0.1")

            // 4. GenericUiCompileJniTask: generateOptionalJniHeaders (with explicit jniHeaderSources file + dir + native method)
            //    and compileCmakeSpec happy path with noop cmake + pre-populated outputs!
            val jniProjDir = File(tempDir, "jni-proj").apply { mkdirs() }
            val jniProj = ProjectBuilder.builder().withProjectDir(jniProjDir).build()
            val jniTask = jniProj.tasks.register("compileJniW7", GenericUiCompileJniTask::class.java).get()
            val buildDir = jniProj.layout.buildDirectory.asFile.get()

            val hdrSrcFile = File(jniProjDir, "extra-java/NativeA.java").apply {
                parentFile?.mkdirs()
                writeText("public class NativeA { public native int ping(); }\n", Charsets.UTF_8)
            }
            val hdrSrcDir = File(jniProjDir, "extra-java-dir").apply {
                mkdirs()
                File(this, "NativeB.java").writeText("public class NativeB { public native void pong(); }\n", Charsets.UTF_8)
            }
            val jniLibSpec = GenericUiJniLibrarySpec("w7native").apply {
                generateJniHeaders = true
                jniHeaderSources(hdrSrcFile.absolutePath, hdrSrcDir.absolutePath)
            }
            val genHdrMethod = GenericUiCompileJniTask::class.java.getDeclaredMethod(
                "generateOptionalJniHeaders",
                File::class.java, File::class.java, String::class.java, GenericUiJniLibrarySpec::class.java
            ).apply { isAccessible = true }
            val generatedHdrDir = genHdrMethod.invoke(jniTask, jniProjDir, buildDir, "w7native", jniLibSpec) as File?
            expect(generatedHdrDir != null && File(generatedHdrDir, "NativeA.h").isFile && File(generatedHdrDir, "NativeB.h").isFile).toBe(true)

            // compileCmakeSpec happy path (Android zero-NDK + Host)
            val cmakeExe = File(fakeSdk, "cmake/3.22.1/bin/${if (isWinNow) "cmake.exe" else "cmake"}")
            val noopTool = wave7WriteNoopTool(File(tempDir, "noop-tools"), "clang")
            val cmSrcDir = File(jniProjDir, "cm-src").apply {
                mkdirs()
                File(this, "CMakeLists.txt").writeText("cmake_minimum_required(VERSION 3.10)\nproject(w7 C)\n")
            }
            val cmSpec = GenericUiJniCmakeSpec("w7cm").apply {
                listsFile(cmSrcDir.absolutePath)
                abis("arm64-v8a")
                targets("w7target")
                arguments("-DW7=1")
                pageSize16Kb = true
            }
            // Pre-create expected cmake build outputs inside cmBuildDir so walkTopDown collects them
            val cmAndDir = File(buildDir, "intermediates/genericui_jni/w7cm/cmake-android-arm64-v8a").apply { mkdirs() }
            File(cmAndDir, "libw7cm.so").writeBytes(byteArrayOf(1, 2, 3))
            val hostExt = if (isWinNow) "dll" else if (GenericUiJniToolchainResolver.normalizedHostOs() == "macos") "dylib" else "so"
            val hostTag = GenericUiJniToolchainResolver.hostOsArchTag()
            val cmHostDir = File(buildDir, "intermediates/genericui_jni/w7cm/cmake-host-$hostTag").apply { mkdirs() }
            File(cmHostDir, "libw7cm.$hostExt").writeBytes(byteArrayOf(1, 2, 3))

            val andTc = GenericUiAndroidToolchain(
                isFullNdk = false,
                clang = noopTool, clangPlusPlus = noopTool, lld = noopTool, archiver = noopTool,
                sysrootDir = tempDir, ndkRoot = null, cmakeExecutable = cmakeExe
            )
            val hostTcObj = GenericUiHostToolchain(
                osName = GenericUiJniToolchainResolver.normalizedHostOs(),
                archName = GenericUiJniToolchainResolver.normalizedHostArch(),
                osArchTag = hostTag,
                clang = noopTool, clangPlusPlus = noopTool, lld = null, archiver = null,
                targetTriple = null, sysrootDir = null, jniIncludeDir = tempDir, jniMdIncludeDir = tempDir, cmakeExecutable = cmakeExe
            )

            val compileCmakeMethod = GenericUiCompileJniTask::class.java.declaredMethods
                .first { it.name == "compileCmakeSpec" }.apply { isAccessible = true }
            val aOut = File(tempDir, "cm-android-out")
            val hOut = File(tempDir, "cm-host-out")
            val expAnd = mutableSetOf<String>()
            val expHost = mutableSetOf<String>()
            val manifestEntries = mutableSetOf<String>()
            compileCmakeMethod.invoke(
                jniTask, jniProjDir, buildDir, cmSpec, true, true, andTc, hostTcObj,
                aOut, hOut, expAnd, expHost, manifestEntries
            )
            expect(File(aOut, "arm64-v8a/libw7cm.so").isFile).toBe(true)
            expect(File(hOut, "$hostTag/libw7cm.$hostExt").isFile).toBe(true)
            expect(manifestEntries.any { it.contains("libw7cm.$hostExt") }).toBe(true)
        } finally {
            server.stop(0)
            System.setProperty("os.name", origOsName)
            System.setProperty("os.arch", origOsArch)
            tempDir.deleteRecursively()
        }
    }
}
