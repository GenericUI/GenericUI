package com.nexustools.genericui.plugin

import com.nexustools.genericui.plugin.nativebuild.GenericUiJniToolchainResolver
import com.nexustools.knode.jest.dsl.JestSuite
import com.nexustools.knode.jest.dsl.JestSuiteNode
import com.nexustools.knode.jest.dsl.expect
import com.nexustools.knode.jest.dsl.jestSuite
import org.gradle.api.GradleException
import org.gradle.testfixtures.ProjectBuilder
import java.io.ByteArrayOutputStream
import java.io.File
import java.lang.reflect.InvocationTargetException
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.file.Files
import java.util.Properties
import java.util.jar.JarEntry
import java.util.jar.JarOutputStream
import java.util.zip.GZIPOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import javax.tools.ToolProvider

private fun wave9NativeUnwrap(block: () -> Unit): Throwable? = try {
    block()
    null
} catch (ex: InvocationTargetException) {
    ex.targetException ?: ex
} catch (ex: Throwable) {
    ex
}

private fun wave9WriteKlibDir(
    parent: File,
    folderName: String,
    uniqueName: String,
    depends: List<String>,
    linkerOpts: List<String> = emptyList(),
    embeddedResource: Pair<String, ByteArray>? = null
): File {
    val dir = File(parent, folderName)
    File(dir, "default/manifest").apply {
        parentFile.mkdirs()
        val escapedName = uniqueName.replace(":", "\\:")
        val depsLine = if (depends.isEmpty()) "" else "depends=${depends.joinToString(" ")}\n"
        val optsLine = if (linkerOpts.isEmpty()) "" else "linkerOpts=${linkerOpts.joinToString(" ")}\n"
        writeText("unique_name=$escapedName\n$depsLine$optsLine", Charsets.UTF_8)
    }
    File(dir, "default/ir").mkdirs()
    if (embeddedResource != null) {
        val resFile = File(dir, "default/resources/META-INF/genericui/${embeddedResource.first}")
        resFile.parentFile?.mkdirs()
        resFile.writeBytes(embeddedResource.second)
    }
    return dir
}

private fun wave9BuildCoffObjWithWeakKotlin(
    weakFuncSym: String,
    weakDataSym: String,
    comdatSym: String
): ByteArray {
    // 2 sections: .text (CODE | COMDAT = 0x00001020), .rdata (INITIALIZED_DATA | COMDAT = 0x00001040)
    // 4 symbols:
    //  0: weakFuncSym (WEAK_EXTERNAL = 105, aux = 1 -> target idx 2)
    //  1: aux entry for sym 0 (targetIdx = 2)
    //  2: comdatSym (EXTERNAL = 2, secNum = 1 (.text, CODE), type = 0x20)
    //  3: weakDataSym (EXTERNAL = 2, secNum = 2 (.rdata, DATA | COMDAT), type = 0)
    val strOut = ByteArrayOutputStream().apply { write(ByteArray(4)) }
    fun addStr(s: String): Int {
        val off = strOut.size()
        strOut.write(s.toByteArray(Charsets.US_ASCII))
        strOut.write(0)
        return off
    }
    val off0 = addStr(weakFuncSym)
    val off2 = addStr(comdatSym)
    val off3 = addStr(weakDataSym)
    val strBytes = strOut.toByteArray()
    ByteBuffer.wrap(strBytes).order(ByteOrder.LITTLE_ENDIAN).putInt(0, strBytes.size)

    val numSections = 2
    val numSymbols = 4
    val symTableOff = 20 + numSections * 40
    val strTableOff = symTableOff + numSymbols * 18
    val out = ByteArray(strTableOff + strBytes.size)
    val bb = ByteBuffer.wrap(out).order(ByteOrder.LITTLE_ENDIAN)

    bb.putShort(0, 0x8664.toShort())
    bb.putShort(2, numSections.toShort())
    bb.putInt(8, symTableOff)
    bb.putInt(12, numSymbols)

    ".text".toByteArray(Charsets.US_ASCII).copyInto(out, 20)
    bb.putInt(20 + 36, 0x00001020)
    ".rdata".toByteArray(Charsets.US_ASCII).copyInto(out, 60)
    bb.putInt(60 + 36, 0x00001040)

    // sym 0: weak external with aux
    val s0 = symTableOff
    bb.putInt(s0, 0)
    bb.putInt(s0 + 4, off0)
    bb.putShort(s0 + 12, 0)
    bb.putShort(s0 + 14, 0)
    out[s0 + 16] = 105.toByte()
    out[s0 + 17] = 1.toByte()

    // sym 1: aux pointing to sym 2
    val s1 = symTableOff + 18
    bb.putInt(s1, 2)

    // sym 2: comdat function in .text
    val s2 = symTableOff + 36
    bb.putInt(s2, 0)
    bb.putInt(s2 + 4, off2)
    bb.putShort(s2 + 12, 1)
    bb.putShort(s2 + 14, 0x20)
    out[s2 + 16] = 2.toByte()

    // sym 3: comdat data in .rdata
    val s3 = symTableOff + 54
    bb.putInt(s3, 0)
    bb.putInt(s3 + 4, off3)
    bb.putShort(s3 + 12, 2)
    bb.putShort(s3 + 14, 0)
    out[s3 + 16] = 2.toByte()

    System.arraycopy(strBytes, 0, out, strTableOff, strBytes.size)
    return out
}

private fun wave9BuildBigObjWithWeakKotlin(symName: String): ByteArray {
    val strOut = ByteArrayOutputStream().apply { write(ByteArray(4)) }
    val off0 = strOut.size()
    strOut.write(symName.toByteArray(Charsets.US_ASCII))
    strOut.write(0)
    val strBytes = strOut.toByteArray()
    ByteBuffer.wrap(strBytes).order(ByteOrder.LITTLE_ENDIAN).putInt(0, strBytes.size)

    val numSections = 1
    val numSymbols = 1
    val symTableOff = 56 + numSections * 40
    val strTableOff = symTableOff + numSymbols * 20
    val out = ByteArray(strTableOff + strBytes.size)
    val bb = ByteBuffer.wrap(out).order(ByteOrder.LITTLE_ENDIAN)

    bb.putShort(0, 0)
    bb.putShort(2, 0xFFFF.toShort())
    ".data".toByteArray(Charsets.US_ASCII).copyInto(out, 56)
    bb.putInt(56 + 36, 0x00001040)
    bb.putInt(44, numSections)
    bb.putInt(48, symTableOff)
    bb.putInt(52, numSymbols)

    bb.putInt(symTableOff, 0)
    bb.putInt(symTableOff + 4, off0)
    bb.putInt(symTableOff + 12, 1)
    bb.putShort(symTableOff + 16, 0)
    out[symTableOff + 18] = 2.toByte()

    System.arraycopy(strBytes, 0, out, strTableOff, strBytes.size)
    return out
}

private fun wave9BuildElf64(symbols: List<Pair<String, Int>>): ByteArray {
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

    bytes[0] = 0x7F
    bytes[1] = 'E'.code.toByte()
    bytes[2] = 'L'.code.toByte()
    bytes[3] = 'F'.code.toByte()
    bytes[4] = 2
    bytes[5] = 1
    bb.putShort(16, 3)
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
    bb.putInt(sec1 + 4, 11)
    bb.putLong(sec1 + 24, dynsymOff.toLong())
    bb.putLong(sec1 + 32, (symCount * 24).toLong())
    bb.putInt(sec1 + 40, 2)
    bb.putLong(sec1 + 56, 24L)

    val sec2 = shOff + 128
    bb.putInt(sec2 + 4, 3)
    bb.putLong(sec2 + 24, dynstrOff.toLong())
    bb.putLong(sec2 + 32, strBytes.size.toLong())
    return bytes
}

private fun wave9BuildStageAMockKonanJar(
    destJar: File,
    workDir: File,
    coffBytes: ByteArray,
    elfBytes: ByteArray
): Boolean {
    val compiler = ToolProvider.getSystemJavaCompiler() ?: return false
    val srcDir = File(workDir, "mock-konan-src/org/jetbrains/kotlin/cli/utilities").apply { mkdirs() }
    val serDir = File(workDir, "mock-konan-src/org/jetbrains/kotlin/backend/konan/serialization").apply { mkdirs() }
    val targetDir = File(workDir, "mock-konan-src/org/jetbrains/kotlin/konan/target").apply { mkdirs() }
    val libDir = File(workDir, "mock-konan-src/org/jetbrains/kotlin/library").apply { mkdirs() }
    val fileDir = File(workDir, "mock-konan-src/org/jetbrains/kotlin/konan/file").apply { mkdirs() }
    val irDir = File(workDir, "mock-konan-src/org/jetbrains/kotlin/ir/declarations").apply { mkdirs() }
    val konanPkgDir = File(workDir, "mock-konan-src/org/jetbrains/kotlin/backend/konan").apply { mkdirs() }
    val phasesDir = File(workDir, "mock-konan-src/org/jetbrains/kotlin/backend/konan/driver/phases").apply { mkdirs() }
    val intrinsicsDir = File(workDir, "mock-konan-src/kotlin/jvm/internal").apply { mkdirs() }
    val optDir = File(workDir, "mock-konan-src/org/jetbrains/kotlin/backend/common/lower/optimizations").apply { mkdirs() }
    val classesDir = File(workDir, "mock-konan-classes").apply { mkdirs() }
    val srcFiles = mutableListOf<File>()

    srcFiles.add(
        File(intrinsicsDir, "Intrinsics.java").apply {
            writeText(
                """
                package kotlin.jvm.internal;
                public class Intrinsics {
                    public static boolean areEqual(Object first, Object second) {
                        return first == null ? second == null : first.equals(second);
                    }
                }
                """.trimIndent(),
                Charsets.UTF_8
            )
        }
    )

    srcFiles.add(
        File(targetDir, "KonanTarget.java").apply {
            writeText(
                """
                package org.jetbrains.kotlin.konan.target;
                public abstract class KonanTarget {
                    public static final class MINGW_X64 extends KonanTarget {
                        public static final MINGW_X64 INSTANCE = new MINGW_X64();
                    }
                }
                """.trimIndent(),
                Charsets.UTF_8
            )
        }
    )
    srcFiles.add(
        File(libDir, "BaseKotlinLibrary.java").apply {
            writeText("package org.jetbrains.kotlin.library;\npublic interface BaseKotlinLibrary {}\n", Charsets.UTF_8)
        }
    )
    srcFiles.add(
        File(libDir, "KotlinLibrary.java").apply {
            writeText("package org.jetbrains.kotlin.library;\npublic interface KotlinLibrary extends BaseKotlinLibrary {}\n", Charsets.UTF_8)
        }
    )
    srcFiles.add(
        File(libDir, "KotlinLibraryKt.java").apply {
            writeText(
                """
                package org.jetbrains.kotlin.library;
                public class KotlinLibraryKt {
                    public static String getUniqueName(BaseKotlinLibrary lib) { return "stub:lib"; }
                }
                """.trimIndent(),
                Charsets.UTF_8
            )
        }
    )
    srcFiles.add(
        File(fileDir, "File.java").apply {
            writeText(
                """
                package org.jetbrains.kotlin.konan.file;
                public class File {
                    public File() {}
                    public File child(String name) { return this; }
                }
                """.trimIndent(),
                Charsets.UTF_8
            )
        }
    )
    srcFiles.add(
        File(irDir, "IrProperty.java").apply {
            writeText("package org.jetbrains.kotlin.ir.declarations;\npublic interface IrProperty {}\n", Charsets.UTF_8)
        }
    )
    srcFiles.add(
        File(konanPkgDir, "CachedLibraries.java").apply {
            writeText(
                """
                package org.jetbrains.kotlin.backend.konan;
                import org.jetbrains.kotlin.konan.file.File;
                import org.jetbrains.kotlin.konan.target.KonanTarget;
                import org.jetbrains.kotlin.library.KotlinLibrary;
                import org.jetbrains.kotlin.library.KotlinLibraryKt;
                public class CachedLibraries {
                    private final KonanTarget target;
                    public static final Companion Companion = new Companion();
                    public CachedLibraries(KonanTarget target) {
                        this.target = target;
                        if (kotlin.jvm.internal.Intrinsics.areEqual(this.target, KonanTarget.MINGW_X64.INSTANCE)) {
                            return;
                        }
                    }
                    public boolean getHasStaticCaches() { return false; }
                    public boolean getHasDynamicCaches() { return true; }
                    public static class Companion {
                        public String getCachedLibraryName(String name) {
                            return new StringBuilder().append(name).append("-cache").toString();
                        }
                        public String getPerFileCachedLibraryName(KotlinLibrary lib) {
                            return new StringBuilder().append(KotlinLibraryKt.getUniqueName(lib)).append("-cache").toString();
                        }
                        public File computeLibraryCacheDirectory(File base, KotlinLibrary lib, KonanTarget target) {
                            return base.child(KotlinLibraryKt.getUniqueName(lib));
                        }
                    }
                }
                """.trimIndent(),
                Charsets.UTF_8
            )
        }
    )
    srcFiles.add(
        File(phasesDir, "TopLevelPhasesKt.java").apply {
            writeText(
                """
                package org.jetbrains.kotlin.backend.konan.driver.phases;
                import org.jetbrains.kotlin.backend.konan.CachedLibraries;
                public class TopLevelPhasesKt {
                    public static boolean hasCaches(CachedLibraries libs) { return libs.getHasStaticCaches(); }
                }
                """.trimIndent(),
                Charsets.UTF_8
            )
        }
    )
    srcFiles.add(
        File(optDir, "PropertyAccessorInlineLowering.java").apply {
            writeText(
                """
                package org.jetbrains.kotlin.backend.common.lower.optimizations;
                import org.jetbrains.kotlin.ir.declarations.IrProperty;
                public class PropertyAccessorInlineLowering {
                    public boolean isSafeToInlineInClosedWorld(IrProperty prop) { return true; }
                    public boolean isSafeToInline(IrProperty prop) { return isSafeToInlineInClosedWorld(prop); }
                }
                """.trimIndent(),
                Charsets.UTF_8
            )
        }
    )

    for (clsName in listOf(
        "InlineFunctionBodyReferenceSerializer",
        "ClassFieldsSerializer",
        "EagerInitializedPropertySerializer",
        "TrivialGettersSerializer"
    )) {
        srcFiles.add(
            File(serDir, "$clsName.java").apply {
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
        )
    }

    val coffHex = coffBytes.joinToString(",") { "(byte)0x%02X".format(it) }
    val elfHex = elfBytes.joinToString(",") { "(byte)0x%02X".format(it) }
    srcFiles.add(
        File(srcDir, "MainKt.java").apply {
            writeText(
                """
                package org.jetbrains.kotlin.cli.utilities;
                import java.io.*;
                import java.nio.charset.StandardCharsets;
                import java.util.*;
                public class MainKt {
                    private static final byte[] COFF_OBJ = new byte[]{ $coffHex };
                    private static final byte[] ELF_OBJ = new byte[]{ $elfHex };
                    private static void writeFile(File f, byte[] data) throws Exception {
                        if (f.getParentFile() != null) f.getParentFile().mkdirs();
                        try (FileOutputStream fos = new FileOutputStream(f)) { fos.write(data); }
                    }
                    public static void main(String[] args) throws Exception {
                        String klibPath = null, cacheDir = null, tmpDir = null, target = "", produce = "";
                        boolean perFile = false;
                        for (int i = 0; i < args.length; i++) {
                            String a = args[i];
                            if (a.startsWith("-Xadd-cache=")) klibPath = a.substring("-Xadd-cache=".length());
                            else if (a.startsWith("-Xcache-directory=") && cacheDir == null) cacheDir = a.substring("-Xcache-directory=".length());
                            else if (a.startsWith("-Xtemporary-files-dir=")) tmpDir = a.substring("-Xtemporary-files-dir=".length());
                            else if (a.equals("-Xmake-per-file-cache")) perFile = true;
                            else if (a.equals("-target") && i + 1 < args.length) target = args[++i];
                            else if (a.equals("-produce") && i + 1 < args.length) produce = args[++i];
                        }
                        if (klibPath == null || cacheDir == null || tmpDir == null) return;
                        Properties manifest = new Properties();
                        File mf = new File(klibPath, "default/manifest");
                        if (mf.isFile()) {
                            try (FileInputStream fis = new FileInputStream(mf)) { manifest.load(fis); }
                        }
                        String uniqueName = manifest.getProperty("unique_name", "").trim();
                        File stemFile = new File(new File(klibPath).getParentFile(), "stems.properties");
                        if (!stemFile.isFile()) stemFile = new File(new File(klibPath).getParentFile().getParentFile(), "stems.properties");
                        if (!stemFile.isFile()) stemFile = new File(new File(klibPath).getParentFile().getParentFile().getParentFile(), "stems.properties");
                        Properties stems = new Properties();
                        if (stemFile.isFile()) {
                            try (FileInputStream fis = new FileInputStream(stemFile)) { stems.load(fis); }
                        }
                        String stem = stems.getProperty("stem." + uniqueName, uniqueName.replace(':', '_'));
                        String artifact = stems.getProperty("artifact." + uniqueName, "lib" + stem + "-cache.a");
                        if (perFile) {
                            File pf = new File(cacheDir, stem + "-per-file-cache");
                            writeFile(new File(pf, "metadata.properties"), "klib=ok\n".getBytes(StandardCharsets.UTF_8));
                            writeFile(new File(pf, "f0/bin/bitcode_deps"), (uniqueName + "|0\nstdlib|1\n").getBytes(StandardCharsets.UTF_8));
                            writeFile(new File(pf, "f0/ir/inline_bodies"), new byte[]{1, 2});
                            writeFile(new File(pf, "f0/ir/class_fields"), new byte[]{3, 4});
                            writeFile(new File(pf, "f0/ir/eager_init"), new byte[]{5});
                            writeFile(new File(pf, "f0/ir/trivial_getters"), new byte[]{6});
                            writeFile(new File(pf, "com.nexustools.genericui.kde/bin/bitcode_deps"), "stdlib|1\n".getBytes(StandardCharsets.UTF_8));
                            writeFile(new File(pf, "com.nexustools.genericui.tests.kde/bin/bitcode_deps"), "stdlib|1\n".getBytes(StandardCharsets.UTF_8));
                            writeFile(new File(tmpDir, "f0/gtk.o"), ELF_OBJ);
                            writeFile(new File(tmpDir, "com.nexustools.genericui.kde/kde.o"), ELF_OBJ);
                            writeFile(new File(tmpDir, "com.nexustools.genericui.tests.kde/tests_kde.o"), ELF_OBJ);
                        } else {
                            File mono = new File(cacheDir, stem + "-cache");
                            writeFile(new File(mono, "metadata.properties"), "klib=ok\n".getBytes(StandardCharsets.UTF_8));
                            writeFile(new File(mono, "bin/bitcode_deps"), "".getBytes(StandardCharsets.UTF_8));
                            writeFile(new File(mono, "ir/mod.knb"), new byte[]{7, 8});
                            writeFile(new File(mono, "bin/" + artifact), new byte[]{1, 2, 3, 4});
                            writeFile(new File(tmpDir, "obj0.o"), COFF_OBJ);
                            writeFile(new File(tmpDir, "obj1.o"), COFF_OBJ);
                        }
                    }
                }
                """.trimIndent(),
                Charsets.UTF_8
            )
        }
    )

    val rc = compiler.run(
        null,
        null,
        null,
        *listOf("-d", classesDir.absolutePath).plus(srcFiles.map { it.absolutePath }).toTypedArray()
    )
    if (rc != 0) return false
    destJar.parentFile?.mkdirs()
    JarOutputStream(destJar.outputStream().buffered()).use { jos ->
        classesDir.walkTopDown().filter { it.isFile }.forEach { f ->
            val rel = f.relativeTo(classesDir).invariantSeparatorsPath
            if (rel.startsWith("kotlin/")) return@forEach
            jos.putNextEntry(JarEntry(rel))
            f.inputStream().use { it.copyTo(jos) }
            jos.closeEntry()
        }
    }
    return destJar.isFile
}

private fun wave9CreateTarGz(outFile: File, rootFolderName: String, entries: Map<String, ByteArray>) {
    outFile.parentFile?.mkdirs()
    GZIPOutputStream(outFile.outputStream().buffered()).use { gz ->
        for ((relPath, data) in entries) {
            val fullPath = "$rootFolderName/$relPath"
            val hdr = ByteArray(512)
            val nameBytes = fullPath.toByteArray(Charsets.UTF_8)
            System.arraycopy(nameBytes, 0, hdr, 0, minOf(nameBytes.size, 100))
            "0000644\u0000".toByteArray(Charsets.US_ASCII).copyInto(hdr, 100)
            "0000000\u0000".toByteArray(Charsets.US_ASCII).copyInto(hdr, 108)
            "0000000\u0000".toByteArray(Charsets.US_ASCII).copyInto(hdr, 116)
            val sizeOct = "%011o\u0000".format(data.size).toByteArray(Charsets.US_ASCII)
            sizeOct.copyInto(hdr, 124)
            "00000000000\u0000".toByteArray(Charsets.US_ASCII).copyInto(hdr, 136)
            for (k in 148 until 156) hdr[k] = ' '.code.toByte()
            hdr[156] = '0'.code.toByte()
            "ustar\u000000".toByteArray(Charsets.US_ASCII).copyInto(hdr, 257)
            var sum = 0
            for (b in hdr) sum += (b.toInt() and 0xFF)
            "%06o\u0000 ".format(sum).toByteArray(Charsets.US_ASCII).copyInto(hdr, 148)
            gz.write(hdr)
            gz.write(data)
            val rem = data.size % 512
            if (rem != 0) gz.write(ByteArray(512 - rem))
        }
        gz.write(ByteArray(1024))
    }
}

private fun wave9BuildPe64NoopExeBytes(): ByteArray {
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
    buf[0x200] = 0x31
    buf[0x201] = 0xC0.toByte()
    buf[0x202] = 0xC3.toByte()
    return buf
}

private fun wave9WriteNoopTool(binDir: File, baseName: String): File {
    val isWin = System.getProperty("os.name").orEmpty().lowercase().contains("win")
    val file = File(binDir, if (isWin) "$baseName.exe" else baseName)
    file.parentFile?.mkdirs()
    if (isWin) {
        file.writeBytes(wave9BuildPe64NoopExeBytes())
    } else {
        file.writeText("#!/bin/sh\nexit 0\n", Charsets.UTF_8)
        file.setExecutable(true, false)
    }
    return file
}

@JestSuite
val wave9BuildNativeSharedLibsAndJniToolchainSuite: JestSuiteNode = jestSuite("Wave9 BuildNativeSharedLibs & JniToolchain Coverage") {

    it("GenericUiBuildNativeSharedLibsTask builds mingw_x64, linux_x64 per-file, and macos_arm64 groups end-to-end", timeoutMs = 60_000L) {
        val tempDir = Files.createTempDirectory("wave9_native_build_").toFile()
        try {
            val coffBytes = wave9BuildCoffObjWithWeakKotlin(
                weakFuncSym = "Kotlin_weakFn",
                weakDataSym = "Kotlin_weakData",
                comdatSym = "Kotlin_comdatFn"
            )
            val konanHome = File(tempDir, "konan-home-2.4").apply { mkdirs() }
            val konanData = File(tempDir, "konan-data").apply { mkdirs() }
            val depsDir = File(konanData, "dependencies").apply { mkdirs() }
            val llvmDir = File(depsDir, "llvm-win-16").apply { mkdirs() }
            val llvmBin = File(llvmDir, "bin").apply { mkdirs() }
            listOf("clang", "clang++", "ld.lld", "llvm-ar").forEach { tool ->
                wave9WriteNoopTool(llvmBin, tool)
            }
            val winSysRoot = File(depsDir, "sysroot-win").apply { mkdirs() }
            val linuxSysRoot = File(depsDir, "sysroot-linux").apply { mkdirs() }
            File(linuxSysRoot, "usr/lib64/crti.o").apply { parentFile?.mkdirs(); writeBytes(byteArrayOf(0)) }
            File(linuxSysRoot, "usr/lib64/crtn.o").apply { parentFile?.mkdirs(); writeBytes(byteArrayOf(0)) }
            File(linuxSysRoot, "lib/gcc/crtbeginS.o").apply { parentFile?.mkdirs(); writeBytes(byteArrayOf(0)) }
            File(linuxSysRoot, "lib/gcc/crtendS.o").apply { parentFile?.mkdirs(); writeBytes(byteArrayOf(0)) }
            File(linuxSysRoot, "lib64").mkdirs()

            File(konanHome, "konan").mkdirs()
            File(konanHome, "konan/konan.properties").writeText(
                """
                llvmHome.mingw_x64=llvm-win-16
                llvmHome.linux_x64=llvm-win-16
                llvmHome.macos_arm64=llvm-win-16
                targetSysRoot.mingw_x64=sysroot-win
                targetSysRoot.linux_x64=sysroot-linux
                libGcc.linux_x64=lib/gcc
                minVersion.macos=13.0
                """.trimIndent(),
                Charsets.UTF_8
            )

            val elfPerFileObj = wave9BuildElf64(
                listOf(
                    "_Konan_init_com.nexustools.genericui:desktop:ctor0" to 0x12,
                    "_Konan_init_com.nexustools.genericui:tests:ctor0" to 0x12
                )
            )
            val embeddableJar = File(konanHome, "konan/lib/kotlin-native-compiler-embeddable.jar")
            val builtJar = wave9BuildStageAMockKonanJar(embeddableJar, tempDir, coffBytes, elfPerFileObj)
            expect(builtJar).toBe(true)

            val stdlibDir = wave9WriteKlibDir(konanHome, "klib/common/stdlib", "stdlib", emptyList())
            val klibsRoot = File(tempDir, "klibs").apply { mkdirs() }
            val winPosix = wave9WriteKlibDir(
                konanHome,
                "klib/platform/mingw_x64/org.jetbrains.kotlin.native.platform.posix",
                "org.jetbrains.kotlin.native.platform.posix",
                listOf("stdlib"),
                linkerOpts = listOf("-lws2_32")
            )
            val linuxPosix = wave9WriteKlibDir(
                konanHome,
                "klib/platform/linux_x64/org.jetbrains.kotlin.native.platform.posix",
                "org.jetbrains.kotlin.native.platform.posix",
                listOf("stdlib")
            )
            val commonKlib = wave9WriteKlibDir(
                klibsRoot,
                "common",
                "com.nexustools.genericui:common",
                listOf("stdlib", "org.jetbrains.kotlin.native.platform.posix"),
                embeddedResource = "common-res.txt" to "hello-res".toByteArray(Charsets.UTF_8)
            )
            val desktopKlib = wave9WriteKlibDir(
                klibsRoot,
                "desktop",
                "com.nexustools.genericui:desktop",
                listOf("stdlib", "com.nexustools.genericui:common")
            )
            val testsKlib = wave9WriteKlibDir(
                klibsRoot,
                "tests",
                "com.nexustools.genericui:tests",
                listOf("stdlib", "com.nexustools.genericui:desktop")
            )
            val modKlib = wave9WriteKlibDir(
                klibsRoot,
                "mod-extra",
                "com.nexustools.knode:mod-extra",
                listOf("stdlib")
            )

            fun writeStemsProperties(targetName: String, rootDir: File) {
                val props = Properties()
                val allNames = listOf(
                    "stdlib",
                    "org.jetbrains.kotlin.native.platform.posix",
                    "com.nexustools.genericui:common",
                    "com.nexustools.genericui:desktop",
                    "com.nexustools.genericui:tests",
                    "com.nexustools.knode:mod-extra"
                )
                for (u in allNames) {
                    val stem = GenericUiNativeSharedLibraryCatalog.cacheStem(u)
                    props.setProperty("stem.$u", stem)
                    val art = if (GenericUiBuildNativeSharedLibsTask.isStaticPlatformCacheKlib(u, targetName)) {
                        "lib$stem-cache.a"
                    } else {
                        GenericUiNativeSharedLibraryCatalog.cacheArtifactFileName(u, targetName)
                    }
                    props.setProperty("artifact.$u", art)
                }
                File(rootDir, "stems.properties").outputStream().use { props.store(it, null) }
            }

            val gradleHome = File(tempDir, "gradle-home").apply { mkdirs() }
            val macSdkDir = File(tempDir, "MacOSX.sdk").apply { mkdirs() }
            val macRtDir = File(tempDir, "clang-rt").apply {
                mkdirs()
                File(this, "libclang_rt.osx.a").writeBytes(byteArrayOf(1, 2))
            }

            // 1) mingw_x64 full buildSharedLibraries()
            writeStemsProperties("mingw_x64", klibsRoot)
            writeStemsProperties("mingw_x64", File(konanHome, "klib/common"))
            writeStemsProperties("mingw_x64", File(konanHome, "klib/platform/mingw_x64"))

            val projWin = ProjectBuilder.builder().withProjectDir(File(tempDir, "proj-win").apply { mkdirs() }).build()
            val stagingWin = File(tempDir, "staging-win").apply {
                mkdirs()
                File(this, "stale.dll.a").writeText("stale")
                File(this, "libgenericui-old.dll").writeText("old")
            }
            val taskWin = projWin.tasks.register("buildWinSharedW9", GenericUiBuildNativeSharedLibsTask::class.java).get().apply {
                libraries.from(commonKlib, desktopKlib, modKlib, winPosix)
                konanTargetName.set("mingw_x64")
                backendVariant.set("windows")
                optimized.set(true)
                debuggable.set(false)
                lazyLoadModules.set(false)
                includedModuleStems.set(setOf("knode-mod-other"))
                stagingDirectories.set(listOf(stagingWin.absolutePath))
                konanHomePath.set(konanHome.absolutePath)
                konanDataDirPath.set(konanData.absolutePath)
                gradleUserHomePath.set(gradleHome.absolutePath)
                sharedLibsOutputDir.set(File(tempDir, "out-win/libs"))
                facadeCacheRootDir.set(File(tempDir, "out-win/facades"))
                cachedLibrariesManifestFile.set(File(tempDir, "out-win/manifest.txt"))
                processRunnerForTesting = { cmd ->
                    val joined = cmd.joinToString(" ")
                    when {
                        joined.contains("probe_platform.dll") -> {
                            1 to "ld.lld: error: undefined symbol: missing_win_fn\nld.lld: error: undefined symbol: __declspec(dllimport) missing_imp_sym\nld.lld: error: undefined symbol: kfun:ignored\n"
                        }
                        cmd.contains("-cc1") -> {
                            val oIdx = cmd.indexOf("-o")
                            if (oIdx >= 0 && oIdx + 1 < cmd.size) {
                                File(cmd[oIdx + 1]).apply { parentFile?.mkdirs(); writeBytes(coffBytes) }
                            }
                            0 to ""
                        }
                        cmd.any { it.contains("llvm-ar") } -> {
                            val arIdx = cmd.indexOfFirst { it.endsWith(".a") }
                            if (arIdx >= 0) {
                                File(cmd[arIdx]).apply { parentFile?.mkdirs(); writeBytes(byteArrayOf(1, 2, 3, 4)) }
                            }
                            0 to ""
                        }
                        else -> {
                            val oIdx = cmd.indexOf("-o")
                            if (oIdx >= 0 && oIdx + 1 < cmd.size) {
                                File(cmd[oIdx + 1]).apply { parentFile?.mkdirs(); writeBytes(byteArrayOf(1, 2, 3, 4)) }
                            }
                            val implibOpt = cmd.firstOrNull { it.startsWith("-Wl,--out-implib,") }
                            if (implibOpt != null) {
                                File(implibOpt.removePrefix("-Wl,--out-implib,")).apply {
                                    parentFile?.mkdirs()
                                    writeBytes(byteArrayOf(5, 6))
                                }
                            }
                            0 to ""
                        }
                    }
                }
            }
            taskWin.buildSharedLibraries()
            expect(File(tempDir, "out-win/libs/genericui.dll").isFile).toBe(true)
            expect(File(tempDir, "staging-win/genericui.dll").isFile).toBe(true)
            expect(File(tempDir, "staging-win/stale.dll.a").exists()).toBe(false)
            expect(File(tempDir, "staging-win/libgenericui-old.dll").exists()).toBe(false)
            expect(File(tempDir, "out-win/manifest.txt").readText().contains("com.nexustools.genericui")).toBe(true)

            // Non-desktop target rejection
            val badTargetTask = projWin.tasks.register("badTargetW9", GenericUiBuildNativeSharedLibsTask::class.java).get().apply {
                konanTargetName.set("ios_arm64")
                backendVariant.set("ios")
                optimized.set(false)
            }
            expect(wave9NativeUnwrap { badTargetTask.buildSharedLibraries() } is GradleException).toBe(true)

            // 2) linux_x64 (gtk) with per-file partitioning & ELF isolation check
            writeStemsProperties("linux_x64", klibsRoot)
            writeStemsProperties("linux_x64", File(konanHome, "klib/common"))
            writeStemsProperties("linux_x64", File(konanHome, "klib/platform/linux_x64"))
            val validElfBytes = wave9BuildElf64(listOf("com.nexustools.genericui.gtk_init" to 0x12))
            val projLinux = ProjectBuilder.builder().withProjectDir(File(tempDir, "proj-linux").apply { mkdirs() }).build()
            val taskLinux = projLinux.tasks.register("buildLinuxSharedW9", GenericUiBuildNativeSharedLibsTask::class.java).get().apply {
                libraries.from(commonKlib, desktopKlib, testsKlib, linuxPosix)
                konanTargetName.set("linux_x64")
                backendVariant.set("gtk")
                optimized.set(false)
                debuggable.set(true)
                lazyLoadModules.set(true)
                konanHomePath.set(konanHome.absolutePath)
                konanDataDirPath.set(konanData.absolutePath)
                gradleUserHomePath.set(gradleHome.absolutePath)
                sharedLibsOutputDir.set(File(tempDir, "out-linux/libs"))
                facadeCacheRootDir.set(File(tempDir, "out-linux/facades"))
                cachedLibrariesManifestFile.set(File(tempDir, "out-linux/manifest.txt"))
                processRunnerForTesting = { cmd ->
                    val oIdx = cmd.indexOf("-o")
                    if (oIdx >= 0 && oIdx + 1 < cmd.size) {
                        val outFile = File(cmd[oIdx + 1])
                        outFile.parentFile?.mkdirs()
                        if (outFile.name.endsWith(".so")) {
                            outFile.writeBytes(validElfBytes)
                        } else {
                            outFile.writeBytes(coffBytes)
                        }
                    }
                    0 to ""
                }
            }
            taskLinux.buildSharedLibraries()
            expect(File(tempDir, "out-linux/libs/libgenericui-gtk.so").isFile).toBe(true)
            expect(File(tempDir, "out-linux/libs/libgenericui-tests.so").isFile).toBe(true)

            // 3) macos_arm64 with duplicate symbol localization, xcrun SDK, codesign, and staging
            writeStemsProperties("macos_arm64", klibsRoot)
            writeStemsProperties("macos_arm64", File(konanHome, "klib/common"))
            val projMac = ProjectBuilder.builder().withProjectDir(File(tempDir, "proj-mac").apply { mkdirs() }).build()
            val stagingMac = File(tempDir, "staging-mac").apply { mkdirs() }
            val taskMac = projMac.tasks.register("buildMacSharedW9", GenericUiBuildNativeSharedLibsTask::class.java).get().apply {
                libraries.from(commonKlib, desktopKlib)
                konanTargetName.set("macos_arm64")
                backendVariant.set("macos")
                optimized.set(false)
                debuggable.set(true)
                stagingDirectories.set(listOf(stagingMac.absolutePath))
                konanHomePath.set(konanHome.absolutePath)
                konanDataDirPath.set(konanData.absolutePath)
                gradleUserHomePath.set(gradleHome.absolutePath)
                sharedLibsOutputDir.set(File(tempDir, "out-mac/libs"))
                facadeCacheRootDir.set(File(tempDir, "out-mac/facades"))
                cachedLibrariesManifestFile.set(File(tempDir, "out-mac/manifest.txt"))
                processRunnerForTesting = { cmd ->
                    when {
                        cmd.contains("--show-sdk-version") -> 0 to "15.0\n"
                        cmd.contains("--show-sdk-path") -> 0 to macSdkDir.absolutePath
                        cmd.contains("--print-runtime-dir") -> 0 to macRtDir.absolutePath
                        cmd.contains("nm") -> 0 to "0000000000000000 T _dup_mac_sym\n"
                        cmd.contains("nmedit") -> 0 to ""
                        cmd.firstOrNull() == "codesign" -> 0 to ""
                        else -> {
                            val oIdx = cmd.indexOf("-o")
                            if (oIdx >= 0 && oIdx + 1 < cmd.size) {
                                File(cmd[oIdx + 1]).apply { parentFile?.mkdirs(); writeBytes(byteArrayOf(0xCF.toByte(), 0xFA.toByte(), 0xED.toByte(), 0xFE.toByte())) }
                            }
                            0 to ""
                        }
                    }
                }
            }
            GenericUiBuildNativeSharedLibsTask.signCommandRunnerForTesting = { _ -> 0 to "" }
            try {
                taskMac.buildSharedLibraries()
                expect(File(tempDir, "out-mac/libs/libgenericui-macos.dylib").isFile).toBe(true)
                expect(File(tempDir, "staging-mac/libgenericui-macos.dylib").isFile).toBe(true)
                // Re-running hits persistent cache
                taskMac.buildSharedLibraries()
                expect(File(tempDir, "out-mac/libs/libgenericui.dylib").isFile).toBe(true)
            } finally {
                GenericUiBuildNativeSharedLibsTask.signCommandRunnerForTesting = null
            }

            // 4) Helper coverage: BigObj weak symbol, ELF isolation failure, normalizeDirectLdOptions, resolveKonanProperty depth > 16
            val bigObjFile = File(tempDir, "big.o").apply { writeBytes(wave9BuildBigObjWithWeakKotlin("Kotlin_bigData")) }
            val bigSyms = taskWin.readCoffWeakKotlinSymbols(bigObjFile)
            expect(bigSyms.size).toBe(1)
            expect(bigSyms[0].name).toEqual("Kotlin_bigData")
            expect(bigSyms[0].isData).toBe(true)

            val badElfFile = File(tempDir, "libbad.so").apply {
                writeBytes(wave9BuildElf64(listOf("com.nexustools.genericui.tests.kde.Foo" to 0x12)))
            }
            val isoErr = wave9NativeUnwrap {
                GenericUiBuildNativeSharedLibsTask.verifyLinuxSharedLibrarySymbolIsolation(
                    groupId = GenericUiNativeSharedLibraryCatalog.TESTS_GROUP_ID,
                    backendVariant = "gtk",
                    isLinuxSingleBackendVariant = true,
                    soFile = badElfFile
                )
            }
            expect(isoErr is GradleException).toBe(true)
            expect(GenericUiBuildNativeSharedLibsTask.readElfDefinedSymbolNames(badElfFile, globalFunctionsOnly = true).size).toBe(1)

            val norm = taskWin.normalizeDirectLdOptions(
                listOf("-Wl,-rpath,/opt", "-static-libgcc", "-pthread", "--defsym", "__cxa_demangle=foo", "--defsym=__cxa_demangle=bar", "-lbar"),
                isMac = false
            )
            expect(norm).toEqual(listOf("-rpath", "/opt", "-lpthread", "-lbar"))

            val cycleProps = Properties().apply { setProperty("a", "\$a") }
            expect(taskWin.resolveKonanProperty(cycleProps, "a")).toEqual("\$a")
            expect(taskWin.resolveKonanProperty(cycleProps, "a", depth = 17) == null).toBe(true)
        } finally {
            tempDir.deleteRecursively()
        }
    }

    it("GenericUiJniToolchainResolver covers NDK discovery, Konan download/extraction, and Windows/macOS/Linux host toolchains", timeoutMs = 45_000L) {
        val tempDir = Files.createTempDirectory("wave9_jni_toolchain_").toFile()
        try {
            val projDir = File(tempDir, "proj").apply { mkdirs() }
            val gradleUserHome = File(tempDir, "gradle-home").apply { mkdirs() }
            val konanHome = File(tempDir, "konan-home").apply { mkdirs() }
            val konanData = File(tempDir, "konan-data").apply { mkdirs() }
            val depsDir = File(konanData, "dependencies").apply { mkdirs() }
            File(konanHome, "konan").mkdirs()
            File(konanHome, "konan/konan.properties").writeText(
                """
                dependenciesUrl=${tempDir.toURI().toURL()}
                targetSysRoot.android_arm64=target-sysroot-1-android_ndk
                targetToolchain.mingw_x64-android_arm64=target-toolchain-2-windows-android_ndk
                """.trimIndent(),
                Charsets.UTF_8
            )

            // Prepare local file:// zip & tar.gz archives for ensureKonanDependencyDir
            val repoDir = File(tempDir, "repo").apply { mkdirs() }
            val zipDep = File(repoDir, "target-sysroot-1-android_ndk.zip")
            ZipOutputStream(zipDep.outputStream().buffered()).use { zos ->
                zos.putNextEntry(ZipEntry("target-sysroot-1-android_ndk/usr/include/jni.h"))
                zos.write("/* jni */".toByteArray())
                zos.closeEntry()
            }
            val tgzDep = File(repoDir, "target-toolchain-2-linux-android_ndk.tar.gz")
            wave9CreateTarGz(
                tgzDep,
                "target-toolchain-2-linux-android_ndk",
                mapOf("sysroot/usr/include/android/api-level.h" to "/* api */".toByteArray())
            )
            // Also test ensureKonanDependencyDir failure cleanup when archive is corrupt
            val badArchive = File(repoDir, "bad-dep.zip").apply { writeText("not-a-zip") }
            val badErr = wave9NativeUnwrap {
                GenericUiJniToolchainResolver.ensureKonanDependencyDir(
                    depsDir = depsDir,
                    depName = "bad-dep",
                    fallbackPrefix = "bad-",
                    fallbackSuffix = "-none",
                    dependenciesUrl = repoDir.toURI().toURL().toString(),
                    allowNetworkDownload = true
                )
            }
            expect(badErr is GradleException).toBe(true)
            expect(badArchive.isFile).toBe(true)

            // Zero-NDK error paths: missing clang / missing ld.lld
            val llvmPartial = File(depsDir, "llvm-16-win").apply { File(this, "bin").mkdirs() }
            GenericUiJniToolchainResolver.hostOsOverrideForTesting = "Windows 11"
            GenericUiJniToolchainResolver.hostArchOverrideForTesting = "amd64"
            GenericUiJniToolchainResolver.envOverrideForTesting = { _ -> null }
            try {
                // No clang yet
                expect(
                    wave9NativeUnwrap {
                        GenericUiJniToolchainResolver.resolveAndroidToolchain(
                            projectDir = projDir,
                            gradleUserHomeDir = gradleUserHome,
                            konanHomeDir = konanHome,
                            konanDataDir = konanData,
                            allowNetworkDownload = false
                        )
                    } is GradleException
                ).toBe(true)

                // Add clang.exe, still missing ld.lld.exe
                File(llvmPartial, "bin/clang.exe").writeBytes(byteArrayOf(1, 2))
                expect(
                    wave9NativeUnwrap {
                        GenericUiJniToolchainResolver.resolveAndroidToolchain(
                            projectDir = projDir,
                            gradleUserHomeDir = gradleUserHome,
                            konanHomeDir = konanHome,
                            konanDataDir = konanData,
                            allowNetworkDownload = false
                        )
                    } is GradleException
                ).toBe(true)

                // resolveHostToolchain on Windows with PATH compiler fallback (when no Konan mingw sysroot)
                val pathBin = File(tempDir, "path-bin").apply { mkdirs() }
                File(pathBin, "clang.exe").writeBytes(byteArrayOf(1))
                File(pathBin, "clang++.exe").writeBytes(byteArrayOf(1))
                File(pathBin, "llvm-ar.exe").writeBytes(byteArrayOf(1))
                File(llvmPartial, "bin/clang.exe").delete()
                GenericUiJniToolchainResolver.envOverrideForTesting = { name ->
                    if (name == "PATH") pathBin.absolutePath else null
                }
                val winPathTc = GenericUiJniToolchainResolver.resolveHostToolchain(
                    projectDir = projDir,
                    gradleUserHomeDir = gradleUserHome,
                    konanHomeDir = konanHome,
                    konanDataDir = konanData
                )
                expect(winPathTc.clang.name).toEqual("clang.exe")
                expect(winPathTc.targetTriple == null).toBe(true)

                // Missing compiler throws on Windows
                GenericUiJniToolchainResolver.envOverrideForTesting = { _ -> null }
                expect(
                    wave9NativeUnwrap {
                        GenericUiJniToolchainResolver.resolveHostToolchain(
                            projectDir = projDir,
                            gradleUserHomeDir = gradleUserHome,
                            konanHomeDir = konanHome,
                            konanDataDir = konanData
                        )
                    } is GradleException
                ).toBe(true)

                // macOS host toolchain + JDK Contents/Home + mapHostLibraryName + NDK from local.properties
                val macJdk = File(gradleUserHome, "jdks/temurin-21.jdk/Contents/Home/include/darwin").apply { mkdirs() }
                File(macJdk.parentFile, "jni.h").writeText("/* jni */")
                File(macJdk, "jni_md.h").writeText("/* jni_md */")
                val macSdk = File(tempDir, "MacSDK").apply { mkdirs() }
                val macPathBin = File(tempDir, "mac-bin").apply { mkdirs() }
                File(macPathBin, "clang").writeBytes(byteArrayOf(1))
                File(macPathBin, "ar").writeBytes(byteArrayOf(1))
                GenericUiJniToolchainResolver.hostOsOverrideForTesting = "Mac OS X"
                GenericUiJniToolchainResolver.hostArchOverrideForTesting = "aarch64"
                GenericUiJniToolchainResolver.envOverrideForTesting = { name ->
                    if (name == "PATH") macPathBin.absolutePath else null
                }
                GenericUiJniToolchainResolver.processOutputOverrideForTesting = { cmd ->
                    if (cmd.contains("--show-sdk-path")) macSdk.absolutePath else null
                }
                expect(GenericUiJniToolchainResolver.mapHostLibraryName("foo")).toEqual("libfoo.dylib")
                expect(GenericUiJniToolchainResolver.mapHostLibraryName("libbar")).toEqual("libbar.dylib")
                expect(GenericUiJniToolchainResolver.hostOsArchTag()).toEqual("macos-aarch64")
                val macTc = GenericUiJniToolchainResolver.resolveHostToolchain(
                    projectDir = projDir,
                    gradleUserHomeDir = gradleUserHome,
                    konanHomeDir = konanHome,
                    konanDataDir = konanData
                )
                expect(macTc.targetTriple).toEqual("arm64-apple-macos")
                expect(macTc.sysrootDir?.absolutePath).toEqual(macSdk.absolutePath)

                // Linux host toolchain (Konan sysroot + PATH fallback + ensureKonanDependencyDir tar.gz)
                val linuxDeps = File(tempDir, "linux-konan/dependencies").apply { mkdirs() }
                File(linuxDeps, "llvm-16-linux/bin").mkdirs()
                File(linuxDeps, "x86_64-unknown-linux-gnu-gcc-8/x86_64-unknown-linux-gnu/sysroot/usr").mkdirs()
                val linuxBin = File(tempDir, "linux-bin").apply { mkdirs() }
                File(linuxBin, "gcc").writeBytes(byteArrayOf(1))
                GenericUiJniToolchainResolver.hostOsOverrideForTesting = "Linux"
                GenericUiJniToolchainResolver.hostArchOverrideForTesting = "x86_64"
                GenericUiJniToolchainResolver.envOverrideForTesting = { name ->
                    when (name) {
                        "PATH" -> linuxBin.absolutePath
                        "KONAN_DATA_DIR" -> File(tempDir, "linux-konan").absolutePath
                        else -> null
                    }
                }
                expect(GenericUiJniToolchainResolver.mapHostLibraryName("baz")).toEqual("libbaz.so")
                val linuxFallbackTc = GenericUiJniToolchainResolver.resolveHostToolchain(
                    projectDir = projDir,
                    gradleUserHomeDir = gradleUserHome,
                    konanHomeDir = konanHome,
                    konanDataDir = null
                )
                expect(linuxFallbackTc.clang.name).toEqual("gcc")

                // Download & extract .tar.gz on Linux via file:// dependenciesUrl
                File(linuxDeps, "llvm-16-linux/bin/clang").writeBytes(byteArrayOf(1))
                File(linuxDeps, "llvm-16-linux/bin/ld.lld").writeBytes(byteArrayOf(1))
                val linuxProps = Properties().apply { setProperty("dependenciesUrl", repoDir.toURI().toURL().toString()) }
                val linuxKonanHome = File(tempDir, "linux-konan-home").apply {
                    File(this, "konan").mkdirs()
                    File(this, "konan/konan.properties").outputStream().use { linuxProps.store(it, null) }
                }
                val linuxAndroidTc = GenericUiJniToolchainResolver.resolveAndroidToolchain(
                    projectDir = projDir,
                    gradleUserHomeDir = gradleUserHome,
                    konanHomeDir = linuxKonanHome,
                    konanDataDir = null,
                    allowNetworkDownload = true
                )
                expect(linuxAndroidTc.isFullNdk).toBe(false)
                expect(linuxAndroidTc.sysrootDir.isDirectory).toBe(true)

                // NDK discovery via local.properties ndk.dir
                val customNdk = File(tempDir, "custom-ndk").apply {
                    File(this, "toolchains/llvm/prebuilt/linux-x86_64/sysroot").mkdirs()
                    File(this, "toolchains/llvm/prebuilt/linux-x86_64/bin/clang").apply { parentFile?.mkdirs(); writeBytes(byteArrayOf(1)) }
                }
                File(projDir, "local.properties").writeText("ndk.dir=${customNdk.absolutePath.replace("\\", "\\\\")}\n")
                val ndkTc = GenericUiJniToolchainResolver.resolveAndroidToolchain(
                    projectDir = projDir,
                    gradleUserHomeDir = gradleUserHome,
                    allowNetworkDownload = false
                )
                expect(ndkTc.isFullNdk).toBe(true)
            } finally {
                GenericUiJniToolchainResolver.hostOsOverrideForTesting = null
                GenericUiJniToolchainResolver.hostArchOverrideForTesting = null
                GenericUiJniToolchainResolver.processOutputOverrideForTesting = null
                GenericUiJniToolchainResolver.envOverrideForTesting = null
            }
        } finally {
            tempDir.deleteRecursively()
        }
    }
}
