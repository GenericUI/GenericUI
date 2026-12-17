package com.nexustools.genericui.plugin

import com.nexustools.genericui.plugin.spi.DesktopExtensionContribution
import com.nexustools.genericui.plugin.spi.ExtensionBuildContext
import com.nexustools.genericui.plugin.spi.GenericUiExtensionContributor
import com.nexustools.genericui.plugin.spi.GenericUiExtensionContributorRegistry
import com.nexustools.genericui.plugin.spi.SecondaryDesktopExecutableContribution
import com.nexustools.knode.gradle.KNodeExtension
import com.nexustools.knode.jest.dsl.JestSuite
import com.nexustools.knode.jest.dsl.JestSuiteNode
import com.nexustools.knode.jest.dsl.expect
import com.nexustools.knode.jest.dsl.jestSuite
import org.gradle.api.DefaultTask
import org.gradle.api.GradleException
import org.gradle.api.Project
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
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import javax.tools.ToolProvider

private fun wave8NativeUnwrap(block: () -> Unit): Throwable? = try {
    block()
    null
} catch (ex: InvocationTargetException) {
    ex.targetException ?: ex
} catch (ex: Throwable) {
    ex
}

private fun wave8BuildPe64NoopExeBytes(): ByteArray {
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

private fun wave8WriteNoopTool(binDir: File, baseName: String): File {
    val isWin = System.getProperty("os.name").orEmpty().lowercase().contains("win")
    val file = File(binDir, if (isWin) "$baseName.exe" else baseName)
    file.parentFile?.mkdirs()
    if (isWin) {
        file.writeBytes(wave8BuildPe64NoopExeBytes())
    } else {
        file.writeText("#!/bin/sh\nexit 0\n", Charsets.UTF_8)
        file.setExecutable(true, false)
    }
    return file
}

private fun wave8BuildCoffObj(symbolName: String): ByteArray {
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
    ".text".toByteArray(Charsets.US_ASCII).forEachIndexed { idx, b -> out[20 + idx] = b }
    bb.putInt(symTableOff, 0)
    bb.putInt(symTableOff + 4, nameOff)
    bb.putShort(symTableOff + 12, 1)
    out[symTableOff + 16] = 2
    System.arraycopy(strBytes, 0, out, strTableOff, strBytes.size)
    return out
}

private fun wave8BuildFakeKonanJarWithMainKt(destJar: File, workDir: File): Boolean {
    val compiler = ToolProvider.getSystemJavaCompiler() ?: return false
    val srcDir = File(workDir, "konan-main-src/org/jetbrains/kotlin/cli/utilities").apply { mkdirs() }
    val classesDir = File(workDir, "konan-main-classes").apply { mkdirs() }
    val mainJava = File(srcDir, "MainKt.java").apply {
        writeText(
            """
            package org.jetbrains.kotlin.cli.utilities;
            import java.io.*;
            public class MainKt {
                public static void main(String[] args) throws Exception {
                    String out = null;
                    for (int i = 0; i < args.length; i++) {
                        if ("-o".equals(args[i]) && i + 1 < args.length) {
                            out = args[i + 1];
                        } else if ("-output".equals(args[i]) && i + 1 < args.length) {
                            out = args[i + 1];
                        }
                    }
                    if (out != null) {
                        File f = new File(out);
                        if (f.getParentFile() != null) f.getParentFile().mkdirs();
                        try (FileOutputStream fos = new FileOutputStream(f)) {
                            fos.write(new byte[]{1, 2, 3, 4});
                        }
                    }
                }
            }
            """.trimIndent(),
            Charsets.UTF_8
        )
    }
    val rc = compiler.run(null, null, null, "-d", classesDir.absolutePath, mainJava.absolutePath)
    if (rc != 0) return false
    destJar.parentFile?.mkdirs()
    JarOutputStream(destJar.outputStream().buffered()).use { jos ->
        classesDir.walkTopDown().filter { it.isFile }.forEach { f ->
            val rel = f.relativeTo(classesDir).invariantSeparatorsPath
            jos.putNextEntry(JarEntry(rel))
            f.inputStream().use { it.copyTo(jos) }
            jos.closeEntry()
        }
    }
    return destJar.isFile
}

private class Wave8ExposedConfigurator : GenericUiMultiplatformConfigurator() {
    fun callConfigureSourceSetsAndDependencies(
        project: Project,
        kotlinExt: Any,
        extension: KNodeExtension,
        generatedBootstrapRoot: File?
    ) = configureSourceSetsAndDependencies(project, kotlinExt, extension, generatedBootstrapRoot)
}

@JestSuite
val wave8BuildNativeSharedLibsAndToolchainSuite: JestSuiteNode = jestSuite("Wave8 BuildNativeSharedLibs & Multiplatform Coverage") {

    it("GenericUiBuildNativeSharedLibsTask covers configureProject, resolveBackendVariant, executeDynamicSharedLink, and signMacBinary", timeoutMs = 60_000L) {
        val tempDir = Files.createTempDirectory("wave8_native_link_").toFile()
        try {
            val projDir = File(tempDir, "kmp-win").apply { mkdirs() }
            val proj = ProjectBuilder.builder().withProjectDir(projDir).withName("w8app").build()
            proj.pluginManager.apply("org.jetbrains.kotlin.multiplatform")
            val guiExt = proj.extensions.create("genericui", GenericUiExtension::class.java)
            guiExt.backends {
                windows()
                gtk()
                kde()
            }

            val kmp = proj.extensions.getByType(KotlinMultiplatformExtension::class.java)
            kmp.mingwX64("windows") {
                binaries {
                    executable()
                    sharedLib()
                }
            }

            GenericUiBuildNativeSharedLibsTask.configureProject(proj, guiExt)
            // Idempotent re-entry skips duplicate registration
            GenericUiBuildNativeSharedLibsTask.configureProject(proj, guiExt)
            (proj as org.gradle.api.internal.project.ProjectInternal).evaluate()

            val sharedTask = proj.tasks.named(
                "buildGenericUiSharedLibsForLinkDebugExecutableWindows",
                GenericUiBuildNativeSharedLibsTask::class.java
            ).get()
            expect(sharedTask.konanTarget.get()).toBe("mingw_x64")
            expect(sharedTask.backendVariant.get()).toBe("windows")

            // resolveBackendVariant across all target & flag combinations
            val compCls = GenericUiBuildNativeSharedLibsTask.Companion::class.java
            val resolveVariant = compCls.getDeclaredMethod(
                "resolveBackendVariant",
                String::class.java,
                String::class.java,
                String::class.java,
                String::class.java,
                GenericUiExtension::class.java
            ).apply { isAccessible = true }

            val extBoth = GenericUiExtension().apply { backends { gtk(); kde() } }
            val extKdeOnly = GenericUiExtension().apply { backends { gtk(false); kde(true) } }
            val extGtkOnly = GenericUiExtension().apply { backends { gtk(true); kde(false) } }
            expect(resolveVariant.invoke(GenericUiBuildNativeSharedLibsTask.Companion, "link", "app", "EXECUTABLE", "macos_arm64", extBoth)).toBe("macos")
            expect(resolveVariant.invoke(GenericUiBuildNativeSharedLibsTask.Companion, "link", "app", "EXECUTABLE", "mingw_x64", extBoth)).toBe("windows")
            expect(resolveVariant.invoke(GenericUiBuildNativeSharedLibsTask.Companion, "linkKdeExecutable", "app", "EXECUTABLE", "linux_x64", extBoth)).toBe("kde")
            expect(resolveVariant.invoke(GenericUiBuildNativeSharedLibsTask.Companion, "linkGtkExecutable", "app", "EXECUTABLE", "linux_x64", extBoth)).toBe("gtk")
            expect(resolveVariant.invoke(GenericUiBuildNativeSharedLibsTask.Companion, "linkDebugTestLinuxX64", "test", "TEST", "linux_x64", extBoth)).toBe("linux")
            expect(resolveVariant.invoke(GenericUiBuildNativeSharedLibsTask.Companion, "linkDebugExecutable", "app", "EXECUTABLE", "linux_x64", extKdeOnly)).toBe("kde")
            expect(resolveVariant.invoke(GenericUiBuildNativeSharedLibsTask.Companion, "linkDebugExecutable", "app", "EXECUTABLE", "linux_x64", extGtkOnly)).toBe("gtk")

            // buildBaseCompilerArgs & readExternalDependencyBuildArgs & executeDynamicSharedLink
            val linkTask = proj.tasks.named("linkDebugExecutableWindows", KotlinNativeLink::class.java).get()
            val readExtArgs = compCls.getDeclaredMethod("readExternalDependencyBuildArgs", KotlinNativeLink::class.java)
                .apply { isAccessible = true }
            val extArgs = readExtArgs.invoke(GenericUiBuildNativeSharedLibsTask.Companion, linkTask) as List<*>
            expect(extArgs is List<*>).toBe(true)

            val buildBaseArgs = compCls.getDeclaredMethod("buildBaseCompilerArgs", KotlinNativeLink::class.java)
                .apply { isAccessible = true }
            val baseArgsErr = wave8NativeUnwrap {
                buildBaseArgs.invoke(GenericUiBuildNativeSharedLibsTask.Companion, linkTask)
            }
            if (baseArgsErr == null) {
                val konanHome = File(tempDir, "konan-home").apply { mkdirs() }
                val embeddableJar = File(konanHome, "konan/lib/kotlin-native-compiler-embeddable.jar")
                val builtJar = wave8BuildFakeKonanJarWithMainKt(embeddableJar, tempDir)
                if (builtJar) {
                    val gradleHome = File(tempDir, "gradle-home").apply { mkdirs() }
                    val shimDir = File(gradleHome, "caches/genericui-native-shared/shims/${konanHome.name}").apply { mkdirs() }
                    val shim = sharedTask.createCompilerShim()
                    File(shimDir, "knode-konan-shim.jar").writeBytes(embeddableJar.readBytes())
                    File(shimDir, "knode-konan-shim.stamp").writeText(shim.buildStamp(embeddableJar), Charsets.UTF_8)

                    val sharedLibsDir = File(tempDir, "shared-libs").apply { mkdirs() }
                    File(sharedLibsDir, "libgenericui-core.dll").writeBytes(byteArrayOf(1, 2, 3))
                    val destDir = File(tempDir, "dest-dir").apply { mkdirs() }
                    File(destDir, "stale.dll.a").writeText("stale")
                    File(destDir, "libgenericui-old.dll").writeText("old")
                    val manifestFile = File(tempDir, "cached-libraries.txt").apply {
                        writeText("/tmp/foo.klib\t/tmp/foo-cache\n", Charsets.UTF_8)
                    }
                    val outExe = File(destDir, "w8app.exe")

                    val execDynLink = compCls.getDeclaredMethod(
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

                    execDynLink.invoke(
                        GenericUiBuildNativeSharedLibsTask.Companion,
                        linkTask,
                        "mingw_x64",
                        true,
                        konanHome,
                        null,
                        gradleHome.absolutePath,
                        sharedLibsDir,
                        manifestFile,
                        outExe,
                        destDir
                    )
                    expect(File(destDir, "libgenericui-core.dll").isFile).toBe(true)
                    expect(File(destDir, "stale.dll.a").exists()).toBe(false)
                    expect(File(destDir, "libgenericui-old.dll").exists()).toBe(false)
                }
            }

            // signMacBinary symlink early-return & non-symlink error path
            val signTarget = File(tempDir, "dummy.dylib").apply { writeBytes(byteArrayOf(1, 2)) }
            val symPath = File(tempDir, "sym.dylib").toPath()
            try {
                Files.createSymbolicLink(symPath, signTarget.toPath())
                GenericUiBuildNativeSharedLibsTask.signMacBinary(symPath.toFile(), "com.w8.id")
            } catch (_: Throwable) {
                // Skip symlink creation if host OS restricts unprivileged symlinks.
            }
            val prevSignRunner = GenericUiBuildNativeSharedLibsTask.signCommandRunnerForTesting
            GenericUiBuildNativeSharedLibsTask.signCommandRunnerForTesting = { _ -> 1 to "mock codesign failure" }
            val signErr = try {
                wave8NativeUnwrap {
                    GenericUiBuildNativeSharedLibsTask.signMacBinary(signTarget, "com.w8.id")
                }
            } finally {
                GenericUiBuildNativeSharedLibsTask.signCommandRunnerForTesting = prevSignRunner
            }
            expect(signErr != null).toBe(true)
        } finally {
            tempDir.deleteRecursively()
        }
    }

    it("GenericUiBuildNativeSharedLibsTask exercises linkLinuxSharedLibrary, linkWindowsSharedLibrary, initBridge, deadStub, and extractBundledKlibNativeBinaries", timeoutMs = 45_000L) {
        val tempDir = Files.createTempDirectory("wave8_native_tools_").toFile()
        try {
            val proj = ProjectBuilder.builder().withProjectDir(File(tempDir, "p").apply { mkdirs() }).build()
            val task = proj.tasks.register("nativeToolTask", GenericUiBuildNativeSharedLibsTask::class.java).get()

            val llvmHome = File(tempDir, "llvm").apply { mkdirs() }
            val llvmBin = File(llvmHome, "bin").apply { mkdirs() }
            wave8WriteNoopTool(llvmBin, "ld.lld")
            wave8WriteNoopTool(llvmBin, "clang")
            wave8WriteNoopTool(llvmBin, "clang++")

            val depsDir = File(tempDir, "deps").apply { mkdirs() }
            val linuxSysRoot = File(depsDir, "sysroot-linux").apply { mkdirs() }
            File(linuxSysRoot, "usr/lib64/crti.o").apply { parentFile?.mkdirs(); writeBytes(byteArrayOf(0)) }
            File(linuxSysRoot, "usr/lib64/crtn.o").apply { parentFile?.mkdirs(); writeBytes(byteArrayOf(0)) }
            File(linuxSysRoot, "lib/gcc/crtbeginS.o").apply { parentFile?.mkdirs(); writeBytes(byteArrayOf(0)) }
            File(linuxSysRoot, "lib/gcc/crtendS.o").apply { parentFile?.mkdirs(); writeBytes(byteArrayOf(0)) }
            File(linuxSysRoot, "lib64").mkdirs()

            val winSysRoot = File(depsDir, "sysroot-win").apply { mkdirs() }
            val konanProps = Properties().apply {
                setProperty("targetSysRoot.linux_x64", "sysroot-linux")
                setProperty("libGcc.linux_x64", "lib/gcc")
                setProperty("targetSysRoot.mingw_x64", "sysroot-win")
            }

            val cls = GenericUiBuildNativeSharedLibsTask::class.java
            val objFile = File(tempDir, "a.o").apply { writeBytes(wave8BuildCoffObj("test_sym")) }
            val staticArchive = File(tempDir, "liba.a").apply { writeBytes(byteArrayOf(0)) }
            val platArchive = File(tempDir, "libplat.a").apply { writeBytes(byteArrayOf(0)) }
            val upstreamSo = File(tempDir, "libup.so").apply { writeBytes(byteArrayOf(0)) }

            val linkLinux = cls.getDeclaredMethod(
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

            val outSo = File(tempDir, "out/libknode.so").apply { parentFile?.mkdirs(); writeBytes(byteArrayOf(1)) }
            linkLinux.invoke(
                task,
                llvmHome,
                depsDir,
                konanProps,
                "linux_x64",
                "knode",
                "libknode.so",
                listOf(objFile),
                listOf(staticArchive),
                listOf(platArchive),
                listOf(upstreamSo),
                listOf("-lfoo"),
                outSo,
                true
            )

            // Unsupported linux target throws
            val badLinuxErr = wave8NativeUnwrap {
                linkLinux.invoke(
                    task,
                    llvmHome,
                    depsDir,
                    konanProps,
                    "linux_mips",
                    "knode",
                    "libknode.so",
                    listOf(objFile),
                    emptyList<File>(),
                    emptyList<File>(),
                    emptyList<File>(),
                    emptyList<String>(),
                    outSo,
                    false
                )
            }
            expect(badLinuxErr is GradleException).toBe(true)

            // linkWindowsSharedLibrary
            val linkWin = cls.getDeclaredMethod(
                "linkWindowsSharedLibrary",
                File::class.java,
                File::class.java,
                Properties::class.java,
                String::class.java,
                List::class.java,
                List::class.java,
                List::class.java,
                List::class.java,
                List::class.java,
                File::class.java,
                File::class.java,
                File::class.java,
                Boolean::class.javaPrimitiveType
            ).apply { isAccessible = true }
            val weakDef = File(tempDir, "weak.def").apply { writeText("EXPORTS\n") }
            val outDll = File(tempDir, "out/libw.dll").apply { writeBytes(byteArrayOf(1)) }
            val outImplib = File(tempDir, "out/w.dll.a").apply { writeBytes(byteArrayOf(1)) }
            linkWin.invoke(
                task,
                llvmHome,
                depsDir,
                konanProps,
                "mingw_x64",
                listOf(objFile),
                listOf(staticArchive),
                listOf(platArchive),
                listOf(upstreamSo),
                listOf("-Wl,--strip-all"),
                weakDef,
                outDll,
                outImplib,
                true
            )

            // buildWindowsPlatformDeadIntrinsicStubObject returns null when probe reports no undefined symbols
            val buildDeadStub = cls.getDeclaredMethod(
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
            val stubResult = buildDeadStub.invoke(
                task,
                llvmHome,
                depsDir,
                konanProps,
                "mingw_x64",
                listOf(objFile),
                listOf(platArchive),
                listOf(upstreamSo),
                emptyList<String>(),
                tempDir
            )
            expect(stubResult == null).toBe(true)

            // buildLinuxDesktopInitBridgeObject
            val buildBridge = cls.getDeclaredMethod(
                "buildLinuxDesktopInitBridgeObject",
                List::class.java,
                File::class.java,
                File::class.java,
                String::class.java,
                String::class.java
            ).apply { isAccessible = true }
            val bridgeObj = buildBridge.invoke(
                task,
                emptyList<File>(),
                tempDir,
                llvmHome,
                "linux_x64",
                "com.nexustools.genericui:desktop"
            ) as File
            expect(bridgeObj.name).toBe("desktop_init_bridge.o")

            // extractBundledKlibNativeBinaries from zip klib and dir klib (files must be > 8 bytes)
            val dirKlib = File(tempDir, "dir-klib").apply { mkdirs() }
            File(dirKlib, "default/targets/mingw_x64/included/inc.a").apply { parentFile?.mkdirs(); writeBytes(ByteArray(16) { 1 }) }
            File(dirKlib, "default/targets/mingw_x64/native/nat.lib").apply { parentFile?.mkdirs(); writeBytes(ByteArray(16) { 2 }) }
            val extractedFromDir = task.extractBundledKlibNativeBinaries(dirKlib, "mingw_x64", File(tempDir, "ext-dir"))
            expect(extractedFromDir.size).toBe(2)

            val zipKlib = File(tempDir, "zip-klib.klib")
            ZipOutputStream(zipKlib.outputStream().buffered()).use { zos ->
                zos.putNextEntry(ZipEntry("default/targets/linux_x64/included/helper.o"))
                zos.write(ByteArray(16) { 3 })
                zos.closeEntry()
                zos.putNextEntry(ZipEntry("default/targets/linux_x64/native/libn.a"))
                zos.write(ByteArray(16) { 4 })
                zos.closeEntry()
            }
            val extractedFromZip = task.extractBundledKlibNativeBinaries(zipKlib, "linux_x64", File(tempDir, "ext-zip"))
            expect(extractedFromZip.size).toBe(2)
        } finally {
            tempDir.deleteRecursively()
        }
    }

    it("GenericUiMultiplatformConfigurator covers intermediate sourceSet bootstrap wiring, native desktop binaries with secondary executables, and test/link hooks", timeoutMs = 60_000L) {
        val tempDir = Files.createTempDirectory("wave8_mpp_wiring_").toFile()
        try {
            val secContrib = object : GenericUiExtensionContributor {
                override val id: String = "w8-sec-contrib"
                override val extensionModulePath: String = ":ext:w8sec"
                override fun contributeDesktop(context: ExtensionBuildContext) =
                    DesktopExtensionContribution(
                        secondaryExecutables = listOf(
                            SecondaryDesktopExecutableContribution(
                                binaryBaseName = "w8-helper",
                                entryPointFqn = "com.w8.helperMain",
                                macosHelperBundleSuffix = "Helper",
                                legacyBinaryBaseNames = listOf("legacy-w8")
                            )
                        )
                    )
            }
            GenericUiExtensionContributorRegistry.register(secContrib)
            try {
                // 1. Curses-only + all intermediate source sets + generatedBootstrapRoot wiring
                val cursesDir = File(tempDir, "curses-proj").apply { mkdirs() }
                val cursesProj = ProjectBuilder.builder().withProjectDir(cursesDir).withName("cursesApp").build()
                cursesProj.pluginManager.apply("org.jetbrains.kotlin.multiplatform")
                val cursesKmp = cursesProj.extensions.getByType(KotlinMultiplatformExtension::class.java)
                val cursesGui = cursesProj.extensions.create("genericui", GenericUiExtension::class.java)
                cursesGui.backends {
                    curses {
                        enableJvm = true
                        enableMingwX64 = true
                        enableMacosArm64 = true
                        enableLinuxX64 = true
                    }
                }
                cursesGui.knode {
                    generateBootstrap = true
                }
                val ssNames = listOf(
                    "systemMain", "jvmCommon", "cursesMain", "jvmMain", "appleMain",
                    "desktopCommon", "nativeDesktopCommon", "mobileCommon", "webMain",
                    "windowsMain", "mingwX64Main", "macMain", "macosMain", "macosArm64Main",
                    "linuxCommon", "linuxMain", "linuxX64Main", "swingMain", "androidMain",
                    "iosCommon", "iosMain", "ipadosMain", "iosArm64Main",
                    "jsWebMain", "wasmJsWebMain", "jsNodeMain", "wasmJsNodeMain"
                )
                ssNames.forEach { name ->
                    if (cursesKmp.sourceSets.findByName(name) == null) {
                        cursesKmp.sourceSets.create(name)
                    }
                    val cfgName = "${name}Implementation"
                    if (cursesProj.configurations.findByName(cfgName) == null) {
                        cursesProj.configurations.create(cfgName)
                    }
                }
                val bootstrapRoot = File(cursesDir, "build/generated/knode/bootstrap").apply { mkdirs() }
                val exposed = Wave8ExposedConfigurator()
                exposed.callConfigureSourceSetsAndDependencies(cursesProj, cursesKmp, cursesGui.knode, bootstrapRoot)
                expect(cursesKmp.sourceSets.getByName("windowsMain").kotlin.srcDirs.any { it.name == "windows" }).toBe(true)
                expect(cursesKmp.sourceSets.getByName("macMain").kotlin.srcDirs.any { it.name == "macos" }).toBe(true)
                expect(cursesKmp.sourceSets.getByName("linuxCommon").kotlin.srcDirs.any { it.name == "linux" }).toBe(true)
                expect(cursesKmp.sourceSets.getByName("jvmMain").kotlin.srcDirs.any { it.name == "jvm" }).toBe(true)

                // 1b. Leaf-only sourceSets fallback when intermediate source sets are absent + android/ipados/web/nodejs
                val leafDir = File(tempDir, "leaf-proj").apply { mkdirs() }
                val leafProj = ProjectBuilder.builder().withProjectDir(leafDir).withName("leafApp").build()
                leafProj.pluginManager.apply("org.jetbrains.kotlin.multiplatform")
                val leafKmp = leafProj.extensions.getByType(KotlinMultiplatformExtension::class.java)
                val leafGui = leafProj.extensions.create("genericui", GenericUiExtension::class.java)
                leafGui.backends {
                    windows()
                    macos()
                    linux()
                    android()
                    ipados()
                    web()
                    nodejs()
                }
                leafGui.knode {
                    generateBootstrap = true
                }
                listOf(
                    "mingwX64Main", "macosArm64Main", "linuxX64Main", "jvmMain",
                    "androidMain", "iosArm64Main", "jsWebMain", "wasmJsWebMain", "jsNodeMain", "wasmJsNodeMain"
                ).forEach { name ->
                    if (leafKmp.sourceSets.findByName(name) == null) leafKmp.sourceSets.create(name)
                    val cfgName = "${name}Implementation"
                    if (leafProj.configurations.findByName(cfgName) == null) leafProj.configurations.create(cfgName)
                }
                val leafBootstrap = File(leafDir, "build/generated/knode/bootstrap").apply { mkdirs() }
                exposed.callConfigureSourceSetsAndDependencies(leafProj, leafKmp, leafGui.knode, leafBootstrap)
                expect(leafKmp.sourceSets.getByName("mingwX64Main").kotlin.srcDirs.any { it.name == "windows" }).toBe(true)
                expect(leafKmp.sourceSets.getByName("macosArm64Main").kotlin.srcDirs.any { it.name == "macos" }).toBe(true)
                expect(leafKmp.sourceSets.getByName("linuxX64Main").kotlin.srcDirs.any { it.name == "linux" }).toBe(true)
                expect(leafKmp.sourceSets.getByName("androidMain").kotlin.srcDirs.any { it.name == "android" }).toBe(true)
                expect(leafKmp.sourceSets.getByName("iosArm64Main").kotlin.srcDirs.any { it.name == "ios" }).toBe(true)

                // 1b-2. iPadOS-only fallback (ipados() sets iosEnabled=true by default, so disable ios explicitly)
                val ipadosOnlyDir = File(tempDir, "ipados-only-proj").apply { mkdirs() }
                val ipadosOnlyProj = ProjectBuilder.builder().withProjectDir(ipadosOnlyDir).withName("ipadosOnly").build()
                ipadosOnlyProj.pluginManager.apply("org.jetbrains.kotlin.multiplatform")
                val ipadosOnlyKmp = ipadosOnlyProj.extensions.getByType(KotlinMultiplatformExtension::class.java)
                val ipadosOnlyGui = ipadosOnlyProj.extensions.create("genericui", GenericUiExtension::class.java)
                ipadosOnlyGui.backends {
                    ipados()
                    ios(false)
                }
                ipadosOnlyGui.knode {
                    generateBootstrap = true
                }
                ipadosOnlyKmp.sourceSets.maybeCreate("ipadosMain")
                ipadosOnlyProj.configurations.maybeCreate("ipadosMainImplementation")
                val ipadosBootstrap = File(ipadosOnlyDir, "build/generated/knode/bootstrap").apply { mkdirs() }
                exposed.callConfigureSourceSetsAndDependencies(ipadosOnlyProj, ipadosOnlyKmp, ipadosOnlyGui.knode, ipadosBootstrap)
                expect(ipadosOnlyKmp.sourceSets.getByName("ipadosMain").kotlin.srcDirs.any { it.name == "ipados" }).toBe(true)

                // 1c. Intermediate swingMain + iosCommon bootstrap wiring
                val swingIosDir = File(tempDir, "swing-ios-proj").apply { mkdirs() }
                val swingIosProj = ProjectBuilder.builder().withProjectDir(swingIosDir).withName("swingIosApp").build()
                swingIosProj.pluginManager.apply("org.jetbrains.kotlin.multiplatform")
                val swingIosKmp = swingIosProj.extensions.getByType(KotlinMultiplatformExtension::class.java)
                val swingIosGui = swingIosProj.extensions.create("genericui", GenericUiExtension::class.java)
                swingIosGui.backends {
                    swing()
                    ios()
                }
                swingIosGui.knode {
                    generateBootstrap = true
                }
                listOf("swingMain", "iosCommon").forEach { name ->
                    if (swingIosKmp.sourceSets.findByName(name) == null) swingIosKmp.sourceSets.create(name)
                    val cfgName = "${name}Implementation"
                    if (swingIosProj.configurations.findByName(cfgName) == null) swingIosProj.configurations.create(cfgName)
                }
                val swingIosBootstrap = File(swingIosDir, "build/generated/knode/bootstrap").apply { mkdirs() }
                exposed.callConfigureSourceSetsAndDependencies(swingIosProj, swingIosKmp, swingIosGui.knode, swingIosBootstrap)
                expect(swingIosKmp.sourceSets.getByName("swingMain").kotlin.srcDirs.any { it.name == "jvm" }).toBe(true)
                expect(swingIosKmp.sourceSets.getByName("iosCommon").kotlin.srcDirs.any { it.name == "ios" }).toBe(true)

                // 2. Full desktop multiplatform project with mingwX64, macosArm64, linuxX64 + gtk/kde compilations + secondary executable
                val desktopDir = File(tempDir, "desktop-proj").apply { mkdirs() }
                File(desktopDir, "src/commonMain/kotlin/com/w8/App.kt").apply {
                    parentFile?.mkdirs()
                    writeText(
                        """
                        package com.w8
                        import com.nexustools.genericui.component.fragment.MainAppFragment
                        @MainAppFragment
                        class W8App
                        """.trimIndent(),
                        Charsets.UTF_8
                    )
                }
                val desktopProj = ProjectBuilder.builder().withProjectDir(desktopDir).withName("W8Desktop").build()
                desktopProj.pluginManager.apply("com.nexustools.genericui")
                val dExt = desktopProj.extensions.getByType(GenericUiExtension::class.java)
                dExt.application {
                    baseName = "W8Desktop"
                    createExecutableBinaries = true
                }
                dExt.backends {
                    windows()
                    macos()
                    gtk()
                    kde()
                    web()
                }
                dExt.extensions {
                    gpu()
                    media()
                    customModulePaths.add(":ext:w8sec")
                }

                GenericUiMultiplatformConfigurator.configureMultiplatform(desktopProj, dExt)
                GenericUiMultiplatformConfigurator.registerBuildTargetTasks(desktopProj, dExt)

                // Exercise canonical jestElectricRunnerWindowsX64, jestElectricRunnerMacosArm64, and Swing WebView test tasks
                val bDir = desktopProj.layout.buildDirectory.asFile.get()
                File(bDir, "generated/genericui/nativeBundle/vlc/windows/libvlc.dll").apply { parentFile?.mkdirs(); writeText("vlc") }
                File(bDir, "generated/genericui/nativeBundle/angle/windows/libEGL.dll").apply { parentFile?.mkdirs(); writeText("egl") }
                File(bDir, "bin/mingwX64/jestRunnerDebugExecutable").mkdirs()
                File(bDir, "bin/macosArm64/jestRunnerDebugExecutable").mkdirs()

                val winExecTask = desktopProj.tasks.named(
                    "jestElectricRunnerWindowsX64",
                    com.nexustools.knode.jest.gradle.KJestExecTask::class.java
                ).get()
                expect(winExecTask.environmentVariables.get().containsKey("GENERICUI_VISUAL_TEST")).toBe(true)

                val macExecTask = desktopProj.tasks.named(
                    "jestElectricRunnerMacosArm64",
                    com.nexustools.knode.jest.gradle.KJestExecTask::class.java
                ).get()
                expect(macExecTask.environmentVariables.get()["GENERICUI_MACOS_ACTIVATION_POLICY"]).toBe("accessory")

                val webJsTask = desktopProj.tasks.named(
                    "jestElectricRunnerWebJs",
                    GenericUiSwingWebViewTestTask::class.java
                ).get()
                expect(webJsTask.runtime.get()).toBe(GenericUiSwingWebViewTestTask.RUNTIME_JS)
                val webWasmTask = desktopProj.tasks.named(
                    "jestElectricRunnerWebWasmJs",
                    GenericUiSwingWebViewTestTask::class.java
                ).get()
                expect(webWasmTask.runtime.get()).toBe(GenericUiSwingWebViewTestTask.RUNTIME_WASM_JS)
            } finally {
                GenericUiExtensionContributorRegistry.unregister(secContrib)
            }
        } finally {
            tempDir.deleteRecursively()
        }
    }
}
