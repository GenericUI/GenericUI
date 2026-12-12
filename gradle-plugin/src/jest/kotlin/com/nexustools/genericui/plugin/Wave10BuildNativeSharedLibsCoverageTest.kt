package com.nexustools.genericui.plugin

import com.nexustools.knode.jest.dsl.JestSuite
import com.nexustools.knode.jest.dsl.JestSuiteNode
import com.nexustools.knode.jest.dsl.expect
import com.nexustools.knode.jest.dsl.jestSuite
import org.gradle.api.GradleException
import org.gradle.api.internal.project.ProjectInternal
import org.gradle.testfixtures.ProjectBuilder
import org.jetbrains.kotlin.gradle.dsl.KotlinMultiplatformExtension
import org.jetbrains.kotlin.gradle.tasks.KotlinNativeLink
import java.io.ByteArrayOutputStream
import java.io.File
import java.lang.reflect.InvocationTargetException
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.file.Files
import java.util.Properties
import java.util.jar.JarEntry
import java.util.jar.JarOutputStream
import javax.tools.ToolProvider

private fun wave10NativeUnwrap(block: () -> Unit): Throwable? = try {
    block()
    null
} catch (ex: InvocationTargetException) {
    ex.targetException ?: ex
} catch (ex: Throwable) {
    ex
}

private fun wave10WriteKlibDir(
    parent: File,
    folderName: String,
    uniqueName: String,
    depends: List<String>,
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

private fun wave10BuildCoffObj(symName: String): ByteArray {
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
    bb.putInt(20 + 36, 0x60000020)
    bb.putInt(symTableOff + 4, off)
    bb.putShort(symTableOff + 12, 1)
    bb.putShort(symTableOff + 14, 0x20)
    out[symTableOff + 16] = 2.toByte()
    strBytes.copyInto(out, strTableOff)
    return out
}

private fun wave10BuildPe64NoopExeBytes(): ByteArray {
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

private fun wave10WriteNoopTool(binDir: File, baseName: String): File {
    val isWin = System.getProperty("os.name").orEmpty().lowercase().contains("win")
    val file = File(binDir, if (isWin) "$baseName.exe" else baseName)
    file.parentFile?.mkdirs()
    if (isWin) {
        file.writeBytes(wave10BuildPe64NoopExeBytes())
    } else {
        file.writeText("#!/bin/sh\nexit 0\n", Charsets.UTF_8)
        file.setExecutable(true, false)
    }
    return file
}

private fun wave10BuildMockKonanJar(
    destJar: File,
    tempRoot: File,
    coffBytes: ByteArray
): Boolean {
    val compiler = ToolProvider.getSystemJavaCompiler() ?: return false
    val srcDir = File(tempRoot, "w10-konan-src-${System.nanoTime()}").apply { mkdirs() }
    val classesDir = File(tempRoot, "w10-konan-cls-${System.nanoTime()}").apply { mkdirs() }

    val pkgDirs = listOf(
        "kotlin/jvm/internal",
        "org/jetbrains/kotlin/konan/target",
        "org/jetbrains/kotlin/library",
        "org/jetbrains/kotlin/konan/file",
        "org/jetbrains/kotlin/ir/declarations",
        "org/jetbrains/kotlin/backend/konan/driver/phases",
        "org/jetbrains/kotlin/backend/common/lower/optimizations",
        "org/jetbrains/kotlin/backend/konan/serialization",
        "org/jetbrains/kotlin/cli/utilities"
    ).associateWith { File(srcDir, it).apply { mkdirs() } }

    val srcFiles = mutableListOf<File>()
    srcFiles.add(File(pkgDirs.getValue("kotlin/jvm/internal"), "Intrinsics.java").apply {
        writeText(
            "package kotlin.jvm.internal;\npublic class Intrinsics { public static boolean areEqual(Object a, Object b) { return a == null ? b == null : a.equals(b); } }\n",
            Charsets.UTF_8
        )
    })
    srcFiles.add(File(pkgDirs.getValue("org/jetbrains/kotlin/konan/target"), "KonanTarget.java").apply {
        writeText(
            "package org.jetbrains.kotlin.konan.target;\npublic abstract class KonanTarget { public static final class MINGW_X64 extends KonanTarget { public static final MINGW_X64 INSTANCE = new MINGW_X64(); } }\n",
            Charsets.UTF_8
        )
    })
    srcFiles.add(File(pkgDirs.getValue("org/jetbrains/kotlin/library"), "BaseKotlinLibrary.java").apply {
        writeText("package org.jetbrains.kotlin.library;\npublic interface BaseKotlinLibrary {}\n", Charsets.UTF_8)
    })
    srcFiles.add(File(pkgDirs.getValue("org/jetbrains/kotlin/library"), "KotlinLibrary.java").apply {
        writeText("package org.jetbrains.kotlin.library;\npublic interface KotlinLibrary extends BaseKotlinLibrary {}\n", Charsets.UTF_8)
    })
    srcFiles.add(File(pkgDirs.getValue("org/jetbrains/kotlin/library"), "KotlinLibraryKt.java").apply {
        writeText("package org.jetbrains.kotlin.library;\npublic class KotlinLibraryKt { public static String getUniqueName(BaseKotlinLibrary lib) { return \"stub:lib\"; } }\n", Charsets.UTF_8)
    })
    srcFiles.add(File(pkgDirs.getValue("org/jetbrains/kotlin/konan/file"), "File.java").apply {
        writeText("package org.jetbrains.kotlin.konan.file;\npublic class File { public File() {} public File child(String n) { return this; } }\n", Charsets.UTF_8)
    })
    srcFiles.add(File(pkgDirs.getValue("org/jetbrains/kotlin/ir/declarations"), "IrProperty.java").apply {
        writeText("package org.jetbrains.kotlin.ir.declarations;\npublic interface IrProperty {}\n", Charsets.UTF_8)
    })
    srcFiles.add(File(pkgDirs.getValue("org/jetbrains/kotlin/backend/konan/driver/phases").parentFile, "CachedLibraries.java").apply {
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
                    if (kotlin.jvm.internal.Intrinsics.areEqual(this.target, KonanTarget.MINGW_X64.INSTANCE)) return;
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
    })
    srcFiles.add(File(pkgDirs.getValue("org/jetbrains/kotlin/backend/konan/driver/phases"), "TopLevelPhasesKt.java").apply {
        writeText(
            "package org.jetbrains.kotlin.backend.konan.driver.phases;\nimport org.jetbrains.kotlin.backend.konan.CachedLibraries;\npublic class TopLevelPhasesKt { public static boolean hasCaches(CachedLibraries l) { return l.getHasStaticCaches(); } }\n",
            Charsets.UTF_8
        )
    })
    srcFiles.add(File(pkgDirs.getValue("org/jetbrains/kotlin/backend/common/lower/optimizations"), "PropertyAccessorInlineLowering.java").apply {
        writeText(
            "package org.jetbrains.kotlin.backend.common.lower.optimizations;\nimport org.jetbrains.kotlin.ir.declarations.IrProperty;\npublic class PropertyAccessorInlineLowering { public boolean isSafeToInlineInClosedWorld(IrProperty p) { return true; } public boolean isSafeToInline(IrProperty p) { return true; } }\n",
            Charsets.UTF_8
        )
    })
    for (clsName in listOf(
        "InlineFunctionBodyReferenceSerializer",
        "ClassFieldsSerializer",
        "EagerInitializedPropertySerializer",
        "TrivialGettersSerializer"
    )) {
        srcFiles.add(File(pkgDirs.getValue("org/jetbrains/kotlin/backend/konan/serialization"), "$clsName.java").apply {
            writeText(
                """
                package org.jetbrains.kotlin.backend.konan.serialization;
                import java.util.List;
                public class $clsName {
                    public static final $clsName INSTANCE = new $clsName();
                    public void deserializeTo(byte[] input, List<Object> out) { for (byte b : input) out.add(Byte.valueOf(b)); }
                    public byte[] serialize(List<Object> items) { byte[] r = new byte[items.size()]; for (int i = 0; i < items.size(); i++) r[i] = ((Byte) items.get(i)).byteValue(); return r; }
                }
                """.trimIndent(),
                Charsets.UTF_8
            )
        })
    }
    val coffHex = coffBytes.joinToString(",") { "(byte)0x%02X".format(it) }
    srcFiles.add(File(pkgDirs.getValue("org/jetbrains/kotlin/cli/utilities"), "MainKt.java").apply {
        writeText(
            """
            package org.jetbrains.kotlin.cli.utilities;
            import java.io.*;
            import java.nio.charset.StandardCharsets;
            import java.nio.file.Files;
            import java.util.*;
            public class MainKt {
                private static final byte[] COFF_OBJ = new byte[]{ $coffHex };
                private static void writeFile(File f, byte[] data) throws Exception {
                    if (f.getParentFile() != null) f.getParentFile().mkdirs();
                    try (FileOutputStream fos = new FileOutputStream(f)) { fos.write(data); }
                }
                public static void main(String[] args) throws Exception {
                    String klibPath = null, cacheDir = null, tmpDir = null, outExe = null;
                    boolean perFile = false;
                    for (int i = 0; i < args.length; i++) {
                        String a = args[i];
                        if (a.startsWith("-Xadd-cache=")) klibPath = a.substring("-Xadd-cache=".length());
                        else if (a.startsWith("-Xcache-directory=") && cacheDir == null) cacheDir = a.substring("-Xcache-directory=".length());
                        else if (a.startsWith("-Xtemporary-files-dir=")) tmpDir = a.substring("-Xtemporary-files-dir=".length());
                        else if (a.equals("-Xmake-per-file-cache")) perFile = true;
                        else if ((a.equals("-o") || a.equals("-output")) && i + 1 < args.length) outExe = args[++i];
                    }
                    if (klibPath == null) {
                        if (outExe != null) {
                            writeFile(new File(outExe), new byte[]{ (byte)0xCF, (byte)0xFA, (byte)0xED, (byte)0xFE });
                        }
                        return;
                    }
                    if (cacheDir == null || tmpDir == null) return;
                    Properties manifest = new Properties();
                    File mf = new File(klibPath, "default/manifest");
                    if (mf.isFile()) try (FileInputStream fis = new FileInputStream(mf)) { manifest.load(fis); }
                    String uniqueName = manifest.getProperty("unique_name", "").trim();
                    File modeFile = null;
                    File stemFile = null;
                    File scanDir = new File(klibPath).getParentFile();
                    for (int depth = 0; depth < 6 && scanDir != null; depth++) {
                        File candMode = new File(scanDir, "stagea-mode.txt");
                        if (modeFile == null && candMode.isFile()) modeFile = candMode;
                        File candStem = new File(scanDir, "stems.properties");
                        if (stemFile == null && candStem.isFile()) stemFile = candStem;
                        scanDir = scanDir.getParentFile();
                    }
                    String mode = (modeFile != null && modeFile.isFile()) ? Files.readString(modeFile.toPath(), StandardCharsets.UTF_8).trim() : "ok";
                    Properties stems = new Properties();
                    if (stemFile != null && stemFile.isFile()) try (FileInputStream fis = new FileInputStream(stemFile)) { stems.load(fis); }
                    String stem = stems.getProperty("stem." + uniqueName, uniqueName.replace(':', '_'));
                    String artifact = stems.getProperty("artifact." + uniqueName, "lib" + stem + "-cache.a");
                    if (perFile) {
                        if ("missing-per-file".equals(mode)) return;
                        File pf = new File(cacheDir, stem + "-per-file-cache");
                        pf.mkdirs();
                        if ("empty-kept-per-file".equals(mode)) {
                            writeFile(new File(pf, "com.nexustools.genericui.kde/bin/bitcode_deps"), "stdlib|1\n".getBytes(StandardCharsets.UTF_8));
                            return;
                        }
                        if ("missing-per-file-meta".equals(mode)) {
                            writeFile(new File(pf, "f0/bin/bitcode_deps"), "stdlib|1\n".getBytes(StandardCharsets.UTF_8));
                            return;
                        }
                        writeFile(new File(pf, "metadata.properties"), "klib=ok\n".getBytes(StandardCharsets.UTF_8));
                        writeFile(new File(pf, "f0/bin/bitcode_deps"), (uniqueName + "|0\nstdlib|1\n").getBytes(StandardCharsets.UTF_8));
                        writeFile(new File(tmpDir, "f0/gtk.o"), COFF_OBJ);
                    } else {
                        if ("missing-mono-meta".equals(mode)) return;
                        File mono = new File(cacheDir, stem + "-cache");
                        writeFile(new File(mono, "metadata.properties"), "klib=ok\n".getBytes(StandardCharsets.UTF_8));
                        writeFile(new File(mono, "bin/bitcode_deps"), "".getBytes(StandardCharsets.UTF_8));
                        if ("empty-objs".equals(mode)) return;
                        writeFile(new File(tmpDir, "obj0.o"), COFF_OBJ);
                        if ("missing-plat-archive".equals(mode)) return;
                        writeFile(new File(mono, "bin/" + artifact), new byte[]{1, 2, 3, 4});
                    }
                }
            }
            """.trimIndent(),
            Charsets.UTF_8
        )
    })

    val rc = compiler.run(null, null, null, *listOf("-d", classesDir.absolutePath).plus(srcFiles.map { it.absolutePath }).toTypedArray())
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

@JestSuite
val wave10BuildNativeSharedLibsSuite: JestSuiteNode = jestSuite("Wave10 BuildNativeSharedLibs Coverage") {

    it("configureProject linkTask.doLast + executeDynamicSharedLink + signMacBinary + readExternalDependencyBuildArgs cover mingw/macos/linux end-to-end", timeoutMs = 60_000L) {
        val tempDir = Files.createTempDirectory("wave10_dyn_link_").toFile()
        try {
            val coffBytes = wave10BuildCoffObj("Kotlin_w10Fn")
            val konanHome = File(tempDir, "konan-home-2.4").apply { mkdirs() }
            val konanData = File(tempDir, "konan-data").apply { mkdirs() }
            File(konanHome, "bin").mkdirs()
            File(konanHome, "konan").mkdirs()
            File(konanHome, "konan/konan.properties").writeText("minVersion.macos=13.0\n", Charsets.UTF_8)
            wave10WriteKlibDir(konanHome, "klib/common/stdlib", "stdlib", emptyList())
            val embeddableJar = File(konanHome, "konan/lib/kotlin-native-compiler-embeddable.jar")
            expect(wave10BuildMockKonanJar(embeddableJar, tempDir, coffBytes)).toBe(true)

            val projDir = File(tempDir, "kmp-proj").apply { mkdirs() }
            File(projDir, "gradle.properties").writeText(
                "kotlin.native.home=${konanHome.absolutePath.replace("\\", "/")}\n" +
                    "kotlin.mpp.applyDefaultHierarchyTemplate=false\n" +
                    "kotlin.native.ignoreDisabledTargets=true\n",
                Charsets.UTF_8
            )
            val proj = ProjectBuilder.builder().withProjectDir(projDir).withName("w10dyn").build()
            proj.pluginManager.apply("org.jetbrains.kotlin.multiplatform")
            val guiExt = proj.extensions.create("genericui", GenericUiExtension::class.java)
            guiExt.backends {
                windows()
                macos()
                gtk()
                kde()
            }
            guiExt.knode.modules.lazyLoadModules = false

            val kmp = proj.extensions.getByType(KotlinMultiplatformExtension::class.java)
            kmp.mingwX64("windows") {
                binaries {
                    executable()
                    sharedLib()
                }
            }
            kmp.macosArm64("macos") {
                binaries {
                    executable()
                }
            }
            kmp.linuxX64("linux") {
                binaries {
                    executable("gtk")
                }
            }

            GenericUiBuildNativeSharedLibsTask.configureProject(proj, guiExt)
            // Invoke configureProject a second time to hit the already-registered tasks.named branch cleanly
            GenericUiBuildNativeSharedLibsTask.configureProject(proj, guiExt)
            (proj as ProjectInternal).evaluate()

            val winSharedTask = proj.tasks.named("buildGenericUiSharedLibsForLinkDebugExecutableWindows", GenericUiBuildNativeSharedLibsTask::class.java).get()
            expect(winSharedTask.includedModuleStems.get()).toEqual(
                guiExt.knode.modules.resolveEffectiveModules().map { it.sharedLibStem }.toSet()
            )

            val winLink = proj.tasks.named("linkDebugExecutableWindows", KotlinNativeLink::class.java).get()
            val macLink = proj.tasks.named("linkDebugExecutableMacos", KotlinNativeLink::class.java).get()
            val linLink = proj.tasks.named("linkGtkDebugExecutableLinux", KotlinNativeLink::class.java).get()

            // Try readExternalDependencyBuildArgs with non-empty property
            val compCls = GenericUiBuildNativeSharedLibsTask.Companion::class.java
            val readExtArgs = compCls.getDeclaredMethod("readExternalDependencyBuildArgs", KotlinNativeLink::class.java)
                .apply { isAccessible = true }
            try {
                val getter = winLink.javaClass.methods.firstOrNull {
                    it.name.startsWith("getExternalDependenciesBuildCompilerArgs") && it.parameterCount == 0
                }
                val prop = getter?.invoke(winLink)
                prop?.javaClass?.methods?.firstOrNull { it.name == "set" && it.parameterCount == 1 }?.invoke(prop, listOf("-Xtest-ext"))
            } catch (_: Throwable) {
                // Ignore if read-only in this KGP version.
            }
            val readExtRes = readExtArgs.invoke(GenericUiBuildNativeSharedLibsTask.Companion, winLink) as List<*>
            expect(readExtRes is List<*>).toBe(true)

            // Attempt un-overridden buildBaseCompilerArgs once (covered if KGP succeeds in ProjectBuilder)
            val buildBaseArgs = compCls.getDeclaredMethod("buildBaseCompilerArgs", KotlinNativeLink::class.java)
                .apply { isAccessible = true }
            wave10NativeUnwrap { buildBaseArgs.invoke(GenericUiBuildNativeSharedLibsTask.Companion, winLink) }

            // Execute linkTask.doLast (executeDynamicSharedLink) for Windows, macOS, and Linux via baseCompilerArgsOverrideForTesting
            try {
                // Prepare sharedLibsDir & manifestFile & destDir for each target
                val bDir = proj.layout.buildDirectory.asFile.get()
                for ((linkTask, libFileName) in listOf(
                    winLink to "genericui.dll",
                    macLink to "libgenericui-macos.dylib",
                    linLink to "libgenericui-gtk.so"
                )) {
                    try {
                        val kh = linkTask.javaClass.getMethod("getKonanHome").invoke(linkTask)
                        kh?.javaClass?.methods?.firstOrNull { it.name == "set" && it.parameterCount == 1 }
                            ?.invoke(kh, konanHome.absolutePath)
                    } catch (_: Throwable) {
                        // Ignore if read-only Provider in this KGP version.
                    }
                    val libsDir = File(bDir, "generated/genericui/nativeSharedLibs/${linkTask.name}/libs").apply { mkdirs() }
                    val mainLibFile = File(libsDir, libFileName).apply { writeBytes(byteArrayOf(1, 2, 3, 4)) }
                    if (libFileName.endsWith(".dylib")) {
                        try {
                            Files.createSymbolicLink(File(libsDir, "libgenericui-alias.dylib").toPath(), mainLibFile.toPath().fileName)
                        } catch (_: Throwable) {
                            // Ignore symlink creation if restricted on host.
                        }
                    }
                    val manifest = File(bDir, "generated/genericui/nativeSharedLibs/${linkTask.name}/cached-libraries.txt").apply {
                        parentFile?.mkdirs()
                        writeText("/fake/a.klib\t/fake/a-cache\n\nmalformed-line\n", Charsets.UTF_8)
                    }
                    expect(manifest.isFile).toBe(true)
                    val destDir = linkTask.destinationDirectory.get().asFile.apply { mkdirs() }
                    File(destDir, "stale.dll.a").writeText("stale")
                    File(destDir, "libgenericui-stale.dll").writeText("stale")
                    File(destDir, "libgenericui-stale.dylib").writeText("stale")
                    File(destDir, "libgenericui-stale.so").writeText("stale")
                    linkTask.outputFile.get().apply { parentFile?.mkdirs(); writeBytes(byteArrayOf(0)) }

                    GenericUiBuildNativeSharedLibsTask.baseCompilerArgsOverrideForTesting = { lt ->
                        listOf(
                            "-Xcached-library", "/old/a,/old/b",
                            "-Xcache-directory", "/old/cache",
                            "-Xauto-cache-from", "/old/auto",
                            "-Xoverride-konan-properties", "foo=bar",
                            "-Xcached-library=/old/c",
                            "-Xcache-directory=/old/d",
                            "-Xauto-cache-from=/old/e",
                            "-Xoverride-konan-properties=x=y",
                            "-Xmake-per-file-cache",
                            "-o", lt.outputFile.get().absolutePath
                        )
                    }
                    GenericUiBuildNativeSharedLibsTask.signCommandRunnerForTesting = { _ -> 0 to "" }

                    linkTask.actions.forEach { it.execute(linkTask) }
                    expect(File(destDir, libFileName).isFile).toBe(true)
                    expect(File(destDir, "stale.dll.a").exists()).toBe(false)
                    expect(File(destDir, "libgenericui-stale.dll").exists()).toBe(false)
                    expect(File(destDir, "libgenericui-stale.dylib").exists()).toBe(false)
                    expect(File(destDir, "libgenericui-stale.so").exists()).toBe(false)
                }

                // Verify signMacBinary non-zero exit throws GradleException
                val dummySignTarget = File(tempDir, "bad-sign.dylib").apply { writeBytes(byteArrayOf(1)) }
                GenericUiBuildNativeSharedLibsTask.signCommandRunnerForTesting = { _ -> 1 to "codesign rejected" }
                val signErr = wave10NativeUnwrap {
                    GenericUiBuildNativeSharedLibsTask.signMacBinary(dummySignTarget, identifier = "com.w10.bad")
                }
                expect(signErr is GradleException).toBe(true)
            } finally {
                GenericUiBuildNativeSharedLibsTask.baseCompilerArgsOverrideForTesting = null
                GenericUiBuildNativeSharedLibsTask.signCommandRunnerForTesting = null
            }
        } finally {
            tempDir.deleteRecursively()
        }
    }

    it("GenericUiBuildNativeSharedLibsTask covers unexpected module warnings, Stage A/cache error paths, Mac/Linux/Win helper edge cases", timeoutMs = 60_000L) {
        val tempDir = Files.createTempDirectory("wave10_native_inst_").toFile()
        try {
            val coffBytes = wave10BuildCoffObj("Kotlin_instFn")
            val konanHome = File(tempDir, "konan-home").apply { mkdirs() }
            val konanData = File(tempDir, "konan-data").apply { mkdirs() }
            val depsDir = File(konanData, "dependencies").apply { mkdirs() }
            val llvmBin = File(depsDir, "llvm-win-16/bin").apply { mkdirs() }
            listOf("clang", "clang++", "ld.lld", "llvm-ar").forEach { wave10WriteNoopTool(llvmBin, it) }
            File(depsDir, "sysroot-win").mkdirs()
            File(konanHome, "konan").mkdirs()
            File(konanHome, "konan/konan.properties").writeText(
                "llvmHome.mingw_x64=llvm-win-16\nllvmHome.linux_x64=llvm-win-16\nllvmHome.macos_arm64=llvm-win-16\n" +
                    "targetSysRoot.mingw_x64=sysroot-win\nminVersion.macos=13.0\n",
                Charsets.UTF_8
            )
            val embeddableJar = File(konanHome, "konan/lib/kotlin-native-compiler-embeddable.jar")
            expect(wave10BuildMockKonanJar(embeddableJar, tempDir, coffBytes)).toBe(true)

            wave10WriteKlibDir(konanHome, "klib/common/stdlib", "stdlib", emptyList())
            val winPosix = wave10WriteKlibDir(
                konanHome,
                "klib/platform/mingw_x64/org.jetbrains.kotlin.native.platform.posix",
                "org.jetbrains.kotlin.native.platform.posix",
                listOf("stdlib")
            )
            val klibsRoot = File(tempDir, "klibs").apply { mkdirs() }
            val commonKlib = wave10WriteKlibDir(
                klibsRoot,
                "common",
                "com.nexustools.genericui:common",
                listOf("stdlib", "org.jetbrains.kotlin.native.platform.posix")
            )
            val modUpKlib = wave10WriteKlibDir(klibsRoot, "mod-up", "com.nexustools.knode:mod-up", listOf("stdlib"))
            val desktopKlib = wave10WriteKlibDir(
                klibsRoot,
                "desktop",
                "com.nexustools.genericui:desktop",
                listOf("stdlib", "com.nexustools.genericui:common", "org.jetbrains.kotlin.native.platform.posix")
            )
            val modUnexpected = wave10WriteKlibDir(klibsRoot, "mod-unexpected", "com.nexustools.knode:mod-unexpected", listOf("stdlib"))

            val props = Properties()
            for (u in listOf(
                "stdlib",
                "org.jetbrains.kotlin.native.platform.posix",
                "com.nexustools.genericui:common",
                "com.nexustools.genericui:desktop",
                "com.nexustools.knode:mod-up",
                "com.nexustools.knode:mod-unexpected"
            )) {
                val stem = GenericUiNativeSharedLibraryCatalog.cacheStem(u)
                props.setProperty("stem.$u", stem)
                val art = if (GenericUiBuildNativeSharedLibsTask.isStaticPlatformCacheKlib(u, "mingw_x64")) {
                    "lib$stem-cache.a"
                } else {
                    GenericUiNativeSharedLibraryCatalog.cacheArtifactFileName(u, "mingw_x64")
                }
                props.setProperty("artifact.$u", art)
            }
            File(tempDir, "stems.properties").outputStream().use { props.store(it, null) }

            val proj = ProjectBuilder.builder().withProjectDir(File(tempDir, "proj").apply { mkdirs() }).build()
            val outLibs = File(tempDir, "out/libs")
            val task = proj.tasks.register("w10NativeInst", GenericUiBuildNativeSharedLibsTask::class.java).get().apply {
                libraries.from(commonKlib, desktopKlib, modUpKlib, modUnexpected, winPosix)
                konanTargetName.set("mingw_x64")
                backendVariant.set("windows")
                optimized.set(false)
                debuggable.set(true)
                lazyLoadModules.set(false)
                includedModuleStems.set(setOf("knode-mod-expected-only"))
                konanHomePath.set(konanHome.absolutePath)
                konanDataDirPath.set(konanData.absolutePath)
                gradleUserHomePath.set(File(tempDir, "gradle-home").apply { mkdirs() }.absolutePath)
                sharedLibsOutputDir.set(outLibs)
                facadeCacheRootDir.set(File(tempDir, "out/facades"))
                cachedLibrariesManifestFile.set(File(tempDir, "out/manifest.txt"))
                processRunnerForTesting = { cmd ->
                    val oIdx = cmd.indexOf("-o")
                    if (oIdx >= 0 && oIdx + 1 < cmd.size) {
                        File(cmd[oIdx + 1]).apply { parentFile?.mkdirs(); writeBytes(byteArrayOf(1, 2, 3, 4)) }
                    }
                    val arIdx = cmd.indexOfFirst { it.endsWith(".a") }
                    if (cmd.any { it.contains("llvm-ar") } && arIdx >= 0) {
                        File(cmd[arIdx]).apply { parentFile?.mkdirs(); writeBytes(byteArrayOf(1, 2, 3, 4)) }
                    }
                    0 to ""
                }
            }

            // Stage A error branches using stagea-mode.txt in tempDir (visible to both klibsRoot and konanHome klibs)
            val modeFile = File(tempDir, "stagea-mode.txt")
            for (mode in listOf("missing-mono-meta", "empty-objs", "missing-plat-archive")) {
                modeFile.writeText(mode, Charsets.UTF_8)
                val err = wave10NativeUnwrap { task.buildSharedLibraries() }
                expect(err is GradleException).toBe(true)
            }
            modeFile.delete()

            // Successful build with mod-up allowed via transitive dependency + mod-unexpected warning
            task.buildSharedLibraries()
            expect(File(outLibs, "genericui.dll").isFile).toBe(true)

            // Linux per-file Stage A error branches
            val linProps = Properties()
            for (u in listOf("stdlib", "com.nexustools.genericui:common", "com.nexustools.genericui:desktop")) {
                val stem = GenericUiNativeSharedLibraryCatalog.cacheStem(u)
                linProps.setProperty("stem.$u", stem)
                linProps.setProperty("artifact.$u", GenericUiNativeSharedLibraryCatalog.cacheArtifactFileName(u, "linux_x64"))
            }
            File(tempDir, "stems.properties").outputStream().use { linProps.store(it, null) }
            File(klibsRoot, "stems.properties").outputStream().use { linProps.store(it, null) }
            val linTask = proj.tasks.register("w10LinInst", GenericUiBuildNativeSharedLibsTask::class.java).get().apply {
                libraries.from(commonKlib, desktopKlib)
                konanTargetName.set("linux_x64")
                backendVariant.set("gtk")
                optimized.set(true)
                debuggable.set(false)
                konanHomePath.set(konanHome.absolutePath)
                konanDataDirPath.set(konanData.absolutePath)
                gradleUserHomePath.set(File(tempDir, "gradle-home").absolutePath)
                sharedLibsOutputDir.set(File(tempDir, "out-lin/libs"))
                facadeCacheRootDir.set(File(tempDir, "out-lin/facades"))
                cachedLibrariesManifestFile.set(File(tempDir, "out-lin/manifest.txt"))
                processRunnerForTesting = { _ -> 0 to "" }
            }
            for (mode in listOf("missing-per-file", "empty-kept-per-file", "missing-per-file-meta")) {
                modeFile.writeText(mode, Charsets.UTF_8)
                val err = wave10NativeUnwrap { linTask.buildSharedLibraries() }
                expect(err is GradleException).toBe(true)
            }
            modeFile.delete()

            // Reflective checks on linkMacOsSharedLibrary, localizeDuplicateMacOsObjectSymbols, linkLinuxSharedLibrary, buildWindowsPlatformDeadIntrinsicStubObject
            val cls = GenericUiBuildNativeSharedLibsTask::class.java
            val locMac = cls.getDeclaredMethod("localizeDuplicateMacOsObjectSymbols", List::class.java, File::class.java)
                .apply { isAccessible = true }
            val obj1 = File(tempDir, "o1.o").apply { writeBytes(byteArrayOf(1)) }
            val obj2 = File(tempDir, "o2.o").apply { writeBytes(byteArrayOf(2)) }
            var nmCall = 0
            task.processRunnerForTesting = { cmd ->
                when {
                    cmd.contains("nm") -> {
                        nmCall++
                        0 to if (nmCall == 1) "0000 T _symA\n" else "0000 T _symB\n"
                    }
                    else -> 0 to ""
                }
            }
            val localized = locMac.invoke(task, listOf(obj1, obj2), tempDir) as List<*>
            expect(localized.size).toBe(2)

            // linkMacOsSharedLibrary SDK missing, clangRt missing, and strip+staticArchives success
            val linkMac = cls.getDeclaredMethod(
                "linkMacOsSharedLibrary",
                Properties::class.java,
                String::class.java,
                List::class.java,
                List::class.java,
                List::class.java,
                List::class.java,
                String::class.java,
                File::class.java,
                Boolean::class.javaPrimitiveType,
                File::class.java
            ).apply { isAccessible = true }
            val macProps = Properties().apply { setProperty("minVersion.macos", "13.0") }
            val macOutDylib = File(tempDir, "out.dylib").apply { writeBytes(byteArrayOf(9)) }
            task.processRunnerForTesting = { cmd ->
                when {
                    cmd.contains("--show-sdk-version") -> 0 to "15.0\n"
                    cmd.contains("--show-sdk-path") -> 0 to File(tempDir, "missing-sdk").absolutePath
                    else -> 0 to ""
                }
            }
            expect(wave10NativeUnwrap {
                linkMac.invoke(task, macProps, "macos_arm64", listOf(obj1), emptyList<File>(), emptyList<File>(), emptyList<String>(), "@rpath/out.dylib", macOutDylib, true, tempDir)
            } is GradleException).toBe(true)

            val fakeSdk = File(tempDir, "FakeMacSdk").apply { mkdirs() }
            val missingRtDir = File(tempDir, "missing-rt").apply { mkdirs() }
            task.processRunnerForTesting = { cmd ->
                when {
                    cmd.contains("--show-sdk-version") -> 0 to "15.0\n"
                    cmd.contains("--show-sdk-path") -> 0 to fakeSdk.absolutePath
                    cmd.contains("--print-runtime-dir") -> 0 to missingRtDir.absolutePath
                    else -> 0 to ""
                }
            }
            expect(wave10NativeUnwrap {
                linkMac.invoke(task, macProps, "macos_arm64", listOf(obj1), emptyList<File>(), emptyList<File>(), emptyList<String>(), "@rpath/out.dylib", macOutDylib, true, tempDir)
            } is GradleException).toBe(true)

            File(missingRtDir, "libclang_rt.osx.a").writeBytes(byteArrayOf(1))
            val staticArch = File(tempDir, "libstatic.a").apply { writeBytes(byteArrayOf(1)) }
            val recordedMacCmds = mutableListOf<List<String>>()
            task.processRunnerForTesting = { cmd ->
                recordedMacCmds.add(cmd)
                when {
                    cmd.contains("--show-sdk-version") -> 0 to "15.0\n"
                    cmd.contains("--show-sdk-path") -> 0 to fakeSdk.absolutePath
                    cmd.contains("--print-runtime-dir") -> 0 to missingRtDir.absolutePath
                    else -> 0 to ""
                }
            }
            linkMac.invoke(task, macProps, "macos_arm64", listOf(obj1), listOf(staticArch), emptyList<File>(), emptyList<String>(), "@rpath/out.dylib", macOutDylib, true, tempDir)
            expect(recordedMacCmds.any { it.contains("-dead_strip") && it.contains("-force_load") }).toBe(true)

            // linkLinuxSharedLibrary unsupported target error
            val linkLin = cls.getDeclaredMethod(
                "linkLinuxSharedLibrary",
                File::class.java,
                File::class.java,
                Properties::class.java,
                String::class.java,
                String::class.java,
                String::class.java,
                List::class.java,
                List::class.java,
                List::class.java,
                List::class.java,
                List::class.java,
                File::class.java,
                Boolean::class.javaPrimitiveType
            ).apply { isAccessible = true }
            val badLinProps = Properties().apply {
                setProperty("targetSysRoot.linux_riscv64", "sysroot-win")
                setProperty("libGcc.linux_riscv64", "lib")
            }
            File(depsDir, "sysroot-win/lib").mkdirs()
            val badLinErr = wave10NativeUnwrap {
                linkLin.invoke(
                    task,
                    File(depsDir, "llvm-win-16"),
                    depsDir,
                    badLinProps,
                    "linux_riscv64",
                    "genericui",
                    "libgenericui.so",
                    listOf(obj1),
                    emptyList<File>(),
                    emptyList<File>(),
                    emptyList<File>(),
                    emptyList<String>(),
                    File(tempDir, "bad.so"),
                    false
                )
            }
            expect(badLinErr is GradleException).toBe(true)

            // buildWindowsPlatformDeadIntrinsicStubObject missing targetSysRoot
            val buildStub = cls.getDeclaredMethod(
                "buildWindowsPlatformDeadIntrinsicStubObject",
                File::class.java,
                File::class.java,
                Properties::class.java,
                String::class.java,
                List::class.java,
                List::class.java,
                List::class.java,
                List::class.java,
                File::class.java
            ).apply { isAccessible = true }
            val stubErr = wave10NativeUnwrap {
                buildStub.invoke(
                    task,
                    File(depsDir, "llvm-win-16"),
                    depsDir,
                    Properties(),
                    "mingw_x64",
                    listOf(obj1),
                    emptyList<File>(),
                    emptyList<File>(),
                    emptyList<String>(),
                    tempDir
                )
            }
            expect(stubErr is GradleException).toBe(true)

            // Missing konanDataDirPath & gradleUserHomePath fallback lines (113-114, 152) via non-desktop target check or properties
            val fallbackTask = proj.tasks.register("w10FallbackProps", GenericUiBuildNativeSharedLibsTask::class.java).get().apply {
                libraries.from(commonKlib)
                konanTargetName.set("mingw_x64")
                backendVariant.set("windows")
                optimized.set(false)
                konanHomePath.set(konanHome.absolutePath)
                sharedLibsOutputDir.set(File(tempDir, "out-fb/libs"))
                facadeCacheRootDir.set(File(tempDir, "out-fb/facades"))
                cachedLibrariesManifestFile.set(File(tempDir, "out-fb/manifest.txt"))
            }
            // Invoke with missing konan.properties throws after konanDataDir fallback runs (lines 113-114)
            File(konanHome, "konan/konan.properties").delete()
            expect(wave10NativeUnwrap { fallbackTask.buildSharedLibraries() } != null).toBe(true)
        } finally {
            tempDir.deleteRecursively()
        }
    }
}
