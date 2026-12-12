package com.nexustools.genericui.plugin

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
import java.security.MessageDigest
import java.util.Properties
import java.util.jar.JarEntry
import java.util.jar.JarOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import javax.tools.ToolProvider

private fun wave6Sha256Hex(bytes: ByteArray): String =
    MessageDigest.getInstance("SHA-256")
        .digest(bytes)
        .joinToString("") { "%02x".format(it) }

private fun wave6WriteFakeKlibDir(
    parent: File,
    folderName: String,
    uniqueName: String,
    depends: List<String>,
    linkerOpts: List<String> = emptyList()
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
    return dir
}

private fun wave6BuildElf64WithSymbols(symbols: List<Pair<String, Int>>): ByteArray {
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
    bytes[4] = 2 // ELF64
    bytes[5] = 1 // little-endian
    bb.putShort(16, 3) // ET_DYN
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
    bb.putInt(sec1 + 4, 11) // SHT_DYNSYM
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

private fun wave6ResolveJavaExe(): File {
    val isWin = System.getProperty("os.name").orEmpty().lowercase().contains("win")
    val exeName = if (isWin) "java.exe" else "java"
    val home = System.getProperty("java.home").orEmpty()
    return File(home, "bin/$exeName").takeIf { it.isFile } ?: File(exeName)
}

private fun wave6UnwrapInvoke(block: () -> Unit): Throwable? = try {
    block()
    null
} catch (ex: InvocationTargetException) {
    ex.targetException ?: ex
} catch (ex: Throwable) {
    ex
}

private fun wave6BuildSyntheticEmbeddableJar(destJar: File, workDir: File): Boolean {
    val compiler = ToolProvider.getSystemJavaCompiler() ?: return false
    val srcDir = File(workDir, "embeddable-src/org/jetbrains/kotlin/backend/konan/serialization").apply { mkdirs() }
    val classesDir = File(workDir, "embeddable-classes").apply { mkdirs() }
    val names = listOf(
        "InlineFunctionBodyReferenceSerializer",
        "ClassFieldsSerializer",
        "EagerInitializedPropertySerializer",
        "TrivialGettersSerializer"
    )
    val srcFiles = names.map { clsName ->
        File(srcDir, "$clsName.java").apply {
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
            jos.putNextEntry(JarEntry(rel))
            f.inputStream().use { it.copyTo(jos) }
            jos.closeEntry()
        }
    }
    return destJar.isFile
}

@JestSuite
val wave6NativeSharedLibsSuite: JestSuiteNode = jestSuite("Wave6 NativeSharedLibs & Companion Coverage") {

    it("GenericUiBuildNativeSharedLibsTask executes buildSharedLibraries cache-hit end-to-end with static platform cache, lazy modules, and staging cleanup", timeoutMs = 60_000L) {
        val tempDir = Files.createTempDirectory("wave6-native-cache-hit").toFile()
        try {
            val project = ProjectBuilder.builder().withProjectDir(tempDir).build()
            val konanHome = File(tempDir, "konan-home-2.4").apply { mkdirs() }
            File(konanHome, "konan").mkdirs()
            File(konanHome, "konan/konan.properties").writeText("llvmHome.linux_x64=llvm-16\n", Charsets.UTF_8)
            val embeddableJar = File(konanHome, "konan/lib/kotlin-native-compiler-embeddable.jar").apply {
                parentFile.mkdirs()
                ZipOutputStream(outputStream().buffered()).use { zos ->
                    zos.putNextEntry(ZipEntry("META-INF/MANIFEST.MF"))
                    zos.write("Manifest-Version: 1.0\n".toByteArray())
                    zos.closeEntry()
                }
            }
            val stdlibDir = wave6WriteFakeKlibDir(konanHome, "klib/common/stdlib", "stdlib", emptyList())
            val posixDir = wave6WriteFakeKlibDir(
                konanHome,
                "klib/platform/linux_x64/org.jetbrains.kotlin.native.platform.posix",
                "org.jetbrains.kotlin.native.platform.posix",
                listOf("stdlib")
            )
            val klibsRoot = File(tempDir, "klibs").apply { mkdirs() }
            val commonKlib = wave6WriteFakeKlibDir(klibsRoot, "common", "com.nexustools.genericui:common", listOf("stdlib", "org.jetbrains.kotlin.native.platform.posix"))
            val desktopKlib = wave6WriteFakeKlibDir(klibsRoot, "desktop", "com.nexustools.genericui:desktop", listOf("stdlib", "com.nexustools.genericui:common"))
            val testsKlib = wave6WriteFakeKlibDir(klibsRoot, "tests", "com.nexustools.genericui:tests", listOf("stdlib", "com.nexustools.genericui:desktop"))
            val modExtraKlib = wave6WriteFakeKlibDir(klibsRoot, "mod-extra", "com.nexustools.knode:mod-extra", listOf("stdlib"))

            val gradleHome = File(tempDir, "gradle-home").apply { mkdirs() }
            val konanDataDir = File(tempDir, "konan-data").apply { mkdirs() }
            val outShared = File(tempDir, "out/libs")
            val outFacades = File(tempDir, "out/facades")
            val outManifest = File(tempDir, "out/cached-libraries.txt")
            val stagingDir = File(tempDir, "staging").apply {
                mkdirs()
                File(this, "stale.dll.a").writeText("stale")
                File(this, "libgenericui-stale.so").writeText("stale")
            }

            val task = project.tasks.register("buildNativeW6", GenericUiBuildNativeSharedLibsTask::class.java).get().apply {
                libraries.from(commonKlib, desktopKlib, testsKlib, modExtraKlib, posixDir)
                konanTargetName.set("linux_x64")
                backendVariant.set("gtk")
                optimized.set(false)
                debuggable.set(true)
                lazyLoadModules.set(false)
                includedModuleStems.set(setOf("knode-mod-allowed"))
                stagingDirectories.set(listOf(stagingDir.absolutePath))
                konanHomePath.set(konanHome.absolutePath)
                konanDataDirPath.set(konanDataDir.absolutePath)
                gradleUserHomePath.set(gradleHome.absolutePath)
                sharedLibsOutputDir.set(outShared)
                facadeCacheRootDir.set(outFacades)
                cachedLibrariesManifestFile.set(outManifest)
            }

            // Pre-populate shim jar + stamp so ensureShimJar hits fast cached path
            val shimDir = File(gradleHome, "caches/genericui-native-shared/shims/${konanHome.name}").apply { mkdirs() }
            val shim = task.createCompilerShim()
            File(shimDir, "knode-konan-shim.jar").writeBytes(embeddableJar.readBytes())
            File(shimDir, "knode-konan-shim.stamp").writeText(shim.buildStamp(embeddableJar), Charsets.UTF_8)

            val target = "linux_x64"
            val variant = "gtk"
            val modeKey = "opt-false-dbg-true"
            val shimStampHash = wave6Sha256Hex(
                (shim.buildStamp(embeddableJar) + "|v8|$target|$modeKey").toByteArray(Charsets.UTF_8)
            )
            val catalog = GenericUiNativeSharedLibraryCatalog(variant)
            val plan = catalog.planSharedLibraries(
                libraryFiles = listOf(commonKlib, desktopKlib, testsKlib, modExtraKlib, posixDir, stdlibDir),
                konanTargetName = target,
                backendVariant = variant,
                platformKlibsRootDir = File(konanHome, "klib/platform/$target")
            )
            val klibByUniqueName = plan.cachedKlibsOrdered.associateBy { it.uniqueName }
            val klibHashes = plan.cachedKlibsOrdered.associate { it.uniqueName to task.computeKlibFingerprint(it.file, target) }
            val klibStageAFp = mutableMapOf<String, String>()
            for (k in plan.cachedKlibsOrdered) {
                val mat = buildString {
                    append("v8|").append(shimStampHash).append('|').append(target).append('|').append(modeKey).append('|')
                    append(k.uniqueName).append('=').append(klibHashes.getValue(k.uniqueName)).append('|')
                    if (GenericUiBuildNativeSharedLibsTask.isStaticPlatformCacheKlib(k.uniqueName, target)) append("platStaticV1|")
                    if (k.uniqueName == "com.nexustools.genericui:desktop") append("linuxVariant=").append(variant).append("|bridgeV2|")
                    else if (k.uniqueName == "com.nexustools.genericui:tests") append("linuxTestsVariant=").append(variant).append("|bridgeV2|")
                    for (dep in task.collectTransitiveCachedDependencies(k, klibByUniqueName, klibStageAFp)) {
                        append("dep:").append(dep.uniqueName).append('=').append(klibStageAFp.getValue(dep.uniqueName)).append('|')
                    }
                }
                klibStageAFp[k.uniqueName] = wave6Sha256Hex(mat.toByteArray(Charsets.UTF_8)).take(24)
            }
            val groupFp = mutableMapOf<String, String>()
            val cacheRoot = File(gradleHome, "caches/genericui-native-shared/${konanHome.name}/$target/$modeKey")
            for (group in plan.groupsOrdered) {
                val payloads = GenericUiModuleResourceManifestParser.collectResourcePayloadsForGroup(group.klibs.map { it.file }, group.groupId)
                val mat = buildString {
                    append("v8|").append(shimStampHash).append('|').append(target).append('|').append(modeKey).append('|')
                    append(group.groupId).append('|')
                    append("platStaticGroupV1|")
                    if (group.klibs.any { it.uniqueName == "com.nexustools.genericui:desktop" }) {
                        append("linuxVariant=").append(variant).append('|')
                    }
                    for (up in group.upstreamGroupIds) append("up:").append(up).append('=').append(groupFp.getValue(up)).append('|')
                    for (k in group.klibs) append("klib:").append(k.uniqueName).append('=').append(klibStageAFp.getValue(k.uniqueName)).append('|')
                    for (rk in payloads.keys.sorted()) append("res:").append(rk).append('=').append(wave6Sha256Hex(payloads.getValue(rk)).take(16)).append('|')
                }
                val fp = wave6Sha256Hex(mat.toByteArray(Charsets.UTF_8)).take(24)
                groupFp[group.groupId] = fp

                val pDir = File(cacheRoot, "groups/${group.groupId}-$fp").apply { mkdirs() }
                File(pDir, ".complete").writeText("ok\n", Charsets.UTF_8)
                File(pDir, "lib/${group.sharedLibraryFileName}").apply {
                    parentFile.mkdirs()
                    writeBytes(wave6BuildElf64WithSymbols(listOf("kfun:ok" to 0x12)))
                }
                for (k in group.klibs) {
                    val fDir = File(pDir, "facades/${task.sanitizeFacadeDirName(k.uniqueName)}").apply { mkdirs() }
                    File(fDir, "unique_name").writeText(k.uniqueName, Charsets.UTF_8)
                    File(fDir, "metadata.properties").writeText("k=v\n", Charsets.UTF_8)
                    File(fDir, "bitcode_deps").writeText("", Charsets.UTF_8)
                    File(fDir, "ir/inline_bodies").apply { parentFile.mkdirs(); writeBytes(byteArrayOf(1)) }
                    if (GenericUiBuildNativeSharedLibsTask.isStaticPlatformCacheKlib(k.uniqueName, target)) {
                        val stem = GenericUiNativeSharedLibraryCatalog.cacheStem(k.uniqueName)
                        File(fDir, "lib$stem-cache.a").writeBytes("!<arch>\n".toByteArray(Charsets.US_ASCII))
                    }
                }
            }

            task.buildSharedLibraries()
            expect(outManifest.isFile && outManifest.readText().isNotBlank()).toBe(true)
            expect(File(stagingDir, "stale.dll.a").exists()).toBe(false)
            expect(File(stagingDir, "libgenericui-stale.so").exists()).toBe(false)
            expect(File(stagingDir, "libgenericui-gtk.so").isFile).toBe(true)

            // lazyLoadModules = true skips knode-mod-* facades
            task.lazyLoadModules.set(true)
            task.buildSharedLibraries()
            val lazyManifest = outManifest.readText()
            expect(lazyManifest.contains("mod-extra")).toBe(false)

            // Missing static platform archive throws GradleException
            val posixGroup = plan.groupsOrdered.first { g ->
                g.klibs.any { GenericUiBuildNativeSharedLibsTask.isStaticPlatformCacheKlib(it.uniqueName, target) }
            }
            val posixKlib = posixGroup.klibs.first { GenericUiBuildNativeSharedLibsTask.isStaticPlatformCacheKlib(it.uniqueName, target) }
            val posixStem = GenericUiNativeSharedLibraryCatalog.cacheStem(posixKlib.uniqueName)
            val posixDirCache = File(cacheRoot, "groups/${posixGroup.groupId}-${groupFp.getValue(posixGroup.groupId)}")
            val staticArchiveFile = File(posixDirCache, "facades/${task.sanitizeFacadeDirName(posixKlib.uniqueName)}/lib$posixStem-cache.a")
            staticArchiveFile.delete()
            var missingStaticErr: GradleException? = null
            try {
                task.buildSharedLibraries()
            } catch (ex: GradleException) {
                missingStaticErr = ex
            }
            expect(missingStaticErr?.message?.contains("static platform archive") == true).toBe(true)

            // Missing shared library throws GradleException
            val firstGroup = plan.groupsOrdered.first()
            File(cacheRoot, "groups/${firstGroup.groupId}-${groupFp.getValue(firstGroup.groupId)}/lib/${firstGroup.sharedLibraryFileName}").delete()
            var missingSharedErr: GradleException? = null
            try {
                task.buildSharedLibraries()
            } catch (ex: GradleException) {
                missingSharedErr = ex
            }
            expect(missingSharedErr?.message?.contains("Expected cached shared library") == true).toBe(true)
        } finally {
            tempDir.deleteRecursively()
        }
    }

    it("GenericUiBuildNativeSharedLibsTask exercises private linker/IR/ELF/LLVM/process helpers and Companion methods", timeoutMs = 60_000L) {
        val tempDir = Files.createTempDirectory("wave6-native-helpers").toFile()
        try {
            val project = ProjectBuilder.builder().withProjectDir(tempDir).build()
            val task = project.tasks.register("nativeHelpersW6", GenericUiBuildNativeSharedLibsTask::class.java).get()
            val cls = GenericUiBuildNativeSharedLibsTask::class.java

            // 1. selectLinuxPerFileObjects (empty, path-excluded, ELF-symbol-excluded, all-filtered)
            val emptyObjDir = File(tempDir, "objs-empty").apply { mkdirs() }
            val selectErr1 = wave6UnwrapInvoke {
                task.selectLinuxPerFileObjects(emptyObjDir, "com.nexustools.genericui.kde", "com.nexustools.genericui:desktop", "gtk")
            }
            expect(selectErr1 is GradleException).toBe(true)

            val mixedObjDir = File(tempDir, "objs-mixed").apply { mkdirs() }
            File(mixedObjDir, "com.nexustools.genericui.kde/KdeFile.o").apply {
                parentFile.mkdirs()
                writeBytes(wave6BuildElf64WithSymbols(listOf("kfun:ok" to 0x12)))
            }
            File(mixedObjDir, "partB/SymLeak.o").apply {
                parentFile.mkdirs()
                writeBytes(wave6BuildElf64WithSymbols(listOf("kfun:com.nexustools.genericui.kde#draw()" to 0x12)))
            }
            File(mixedObjDir, "partC/GtkOk.o").apply {
                parentFile.mkdirs()
                writeBytes(wave6BuildElf64WithSymbols(listOf("kfun:com.nexustools.genericui.gtk#draw()" to 0x12)))
            }
            val (keptObjs, excludedDirs) = task.selectLinuxPerFileObjects(
                mixedObjDir,
                "com.nexustools.genericui.kde",
                "com.nexustools.genericui:desktop",
                "gtk"
            )
            expect(keptObjs.map { it.name }).toEqual(listOf("GtkOk.o"))
            expect(excludedDirs.contains("com.nexustools.genericui.kde") && excludedDirs.contains("partB")).toBe(true)

            val allFilteredDir = File(tempDir, "objs-all-bad").apply { mkdirs() }
            File(allFilteredDir, "com.nexustools.genericui.kde/OnlyKde.o").apply {
                parentFile.mkdirs()
                writeBytes(wave6BuildElf64WithSymbols(listOf("kfun:x" to 0x12)))
            }
            val selectErr2 = wave6UnwrapInvoke {
                task.selectLinuxPerFileObjects(allFilteredDir, "com.nexustools.genericui.kde", "com.nexustools.genericui:desktop", "gtk")
            }
            expect(selectErr2?.message?.contains("filtered out") == true).toBe(true)

            // 2. mergePerFileIrFiles with synthetic embeddable JAR compiled via JDK javac
            val synthKonan = File(tempDir, "synth-konan").apply { mkdirs() }
            val synthEmbedJar = File(synthKonan, "konan/lib/kotlin-native-compiler-embeddable.jar")
            val builtJar = wave6BuildSyntheticEmbeddableJar(synthEmbedJar, tempDir)
            if (builtJar) {
                val pf1 = File(tempDir, "pf1").apply {
                    File(this, "ir").mkdirs()
                    File(this, "ir/inline_bodies").writeBytes(byteArrayOf(1, 2))
                    File(this, "ir/class_fields").writeBytes(byteArrayOf(3))
                    File(this, "ir/eager_init").writeBytes(byteArrayOf(4))
                    File(this, "ir/trivial_getters").writeBytes(byteArrayOf(5))
                }
                val pf2 = File(tempDir, "pf2").apply {
                    File(this, "ir").mkdirs()
                    File(this, "ir/inline_bodies").writeBytes(byteArrayOf(6))
                }
                val mergedOut = File(tempDir, "merged-ir")
                val mergeMethod = cls.getDeclaredMethod("mergePerFileIrFiles", List::class.java, File::class.java, File::class.java)
                    .apply { isAccessible = true }
                mergeMethod.invoke(task, listOf(pf1, pf2), mergedOut, synthKonan)
                expect(File(mergedOut, "inline_bodies").readBytes().toList()).toEqual(listOf<Byte>(1, 2, 6))
                expect(File(mergedOut, "class_fields").readBytes().toList()).toEqual(listOf<Byte>(3))
            }

            // 3. resolveLlvmHomeDir, resolveLlvmTool, firstExistingFile, cleanDirectory, sha256Hex
            val resolveLlvmHomeMethod = cls.getDeclaredMethod("resolveLlvmHomeDir", Properties::class.java, File::class.java, String::class.java)
                .apply { isAccessible = true }
            val resolveLlvmToolMethod = cls.getDeclaredMethod("resolveLlvmTool", File::class.java, String::class.java)
                .apply { isAccessible = true }
            val firstExistingMethod = cls.getDeclaredMethod("firstExistingFile", Array<File>::class.java)
                .apply { isAccessible = true }
            val cleanDirMethod = cls.getDeclaredMethod("cleanDirectory", File::class.java)
                .apply { isAccessible = true }
            val shaMethod = cls.getDeclaredMethod("sha256Hex", ByteArray::class.java)
                .apply { isAccessible = true }

            val props = Properties()
            expect(wave6UnwrapInvoke { resolveLlvmHomeMethod.invoke(task, props, tempDir, "linux_x64") } is GradleException).toBe(true)
            props.setProperty("llvmHome.linux_x64", "missing-llvm")
            expect(wave6UnwrapInvoke { resolveLlvmHomeMethod.invoke(task, props, tempDir, "linux_x64") } is GradleException).toBe(true)
            val validLlvm = File(tempDir, "valid-llvm").apply { mkdirs() }
            props.setProperty("llvmHome.linux_x64", "valid-llvm")
            expect((resolveLlvmHomeMethod.invoke(task, props, tempDir, "linux_x64") as File).canonicalPath).toBe(validLlvm.canonicalPath)

            expect(wave6UnwrapInvoke { resolveLlvmToolMethod.invoke(task, validLlvm, "clang") } is GradleException).toBe(true)
            val isHostWin = System.getProperty("os.name").orEmpty().lowercase().contains("win")
            val clangFile = File(validLlvm, if (isHostWin) "bin/clang.exe" else "bin/clang").apply { parentFile.mkdirs(); writeText("x") }
            val ldLldFile = File(validLlvm, if (isHostWin) "bin/ld.lld.exe" else "bin/ld.lld").apply { writeText("x") }
            val clangPlusFile = File(validLlvm, if (isHostWin) "bin/clang++.exe" else "bin/clang++").apply { writeText("x") }
            expect((resolveLlvmToolMethod.invoke(task, validLlvm, "clang") as File).isFile).toBe(true)
            expect(ldLldFile.isFile && clangPlusFile.isFile).toBe(true)

            val missingFile = File(tempDir, "nope.o")
            expect((firstExistingMethod.invoke(task, arrayOf(missingFile, clangFile) as Any) as File).canonicalPath).toBe(clangFile.canonicalPath)
            expect(wave6UnwrapInvoke { firstExistingMethod.invoke(task, arrayOf(missingFile) as Any) } is GradleException).toBe(true)

            val dirtyDir = File(tempDir, "dirty").apply { mkdirs(); File(this, "old.txt").writeText("old") }
            cleanDirMethod.invoke(task, dirtyDir)
            expect(dirtyDir.isDirectory && File(dirtyDir, "old.txt").exists().not()).toBe(true)
            expect((shaMethod.invoke(task, "abc".toByteArray()) as String).length).toBe(64)

            // 4. runProcess / runProcessOutput with real JDK java executable
            val javaExe = wave6ResolveJavaExe()
            val runProcMethod = cls.getDeclaredMethod("runProcess", List::class.java).apply { isAccessible = true }
            val runOutMethod = cls.getDeclaredMethod("runProcessOutput", List::class.java).apply { isAccessible = true }
            runProcMethod.invoke(task, listOf(javaExe.absolutePath, "-version"))
            val verOut = runOutMethod.invoke(task, listOf(javaExe.absolutePath, "-version")) as String
            expect(verOut.isNotBlank()).toBe(true)
            expect(wave6UnwrapInvoke { runProcMethod.invoke(task, listOf(javaExe.absolutePath, "-invalidflag-w6")) } is GradleException).toBe(true)
            expect(wave6UnwrapInvoke { runOutMethod.invoke(task, listOf(javaExe.absolutePath, "-invalidflag-w6")) } is GradleException).toBe(true)

            // 5. buildLinuxDesktopInitBridgeObject unsupported target + linkLinuxSharedLibrary / linkWindowsSharedLibrary missing props
            val bridgeMethod = cls.getDeclaredMethod(
                "buildLinuxDesktopInitBridgeObject",
                List::class.java, File::class.java, File::class.java, String::class.java, String::class.java
            ).apply { isAccessible = true }
            val bridgeWork = File(tempDir, "bridge-work").apply { mkdirs() }
            val bridgeElf = File(bridgeWork, "a.o").apply {
                writeBytes(wave6BuildElf64WithSymbols(listOf("_Konan_init_com.test:desktop:f0" to 0x12, "_Konan_init_com.test:desktop:f0_guard" to 0x12)))
            }
            val bridgeErr = wave6UnwrapInvoke {
                bridgeMethod.invoke(task, listOf(bridgeElf), bridgeWork, validLlvm, "mingw_x64", "com.test:desktop")
            }
            expect(bridgeErr?.message?.contains("Unsupported Linux target") == true).toBe(true)
            expect(File(bridgeWork, "desktop_init_bridge.ll").readText().contains("call void @\"_Konan_init_com.test:desktop:f0\"()")).toBe(true)

            val linkLinuxMethod = cls.getDeclaredMethod(
                "linkLinuxSharedLibrary",
                File::class.java, File::class.java, Properties::class.java, String::class.java, String::class.java,
                String::class.java, List::class.java, List::class.java, List::class.java, List::class.java,
                List::class.java, File::class.java, Boolean::class.javaPrimitiveType
            ).apply { isAccessible = true }
            val emptyProps = Properties()
            expect(wave6UnwrapInvoke {
                linkLinuxMethod.invoke(
                    task, validLlvm, tempDir, emptyProps, "linux_x64", "genericui", "libgenericui.so",
                    emptyList<File>(), emptyList<File>(), emptyList<File>(), emptyList<File>(), emptyList<String>(),
                    File(tempDir, "out.so"), true
                )
            }?.message?.contains("targetSysRoot") == true).toBe(true)
            emptyProps.setProperty("targetSysRoot.linux_x64", "sysroot-lin")
            expect(wave6UnwrapInvoke {
                linkLinuxMethod.invoke(
                    task, validLlvm, tempDir, emptyProps, "linux_x64", "genericui", "libgenericui.so",
                    emptyList<File>(), emptyList<File>(), emptyList<File>(), emptyList<File>(), emptyList<String>(),
                    File(tempDir, "out.so"), true
                )
            }?.message?.contains("libGcc") == true).toBe(true)

            val linkWinMethod = cls.getDeclaredMethod(
                "linkWindowsSharedLibrary",
                File::class.java, File::class.java, Properties::class.java, String::class.java,
                List::class.java, List::class.java, List::class.java, List::class.java, List::class.java,
                File::class.java, File::class.java, File::class.java, Boolean::class.javaPrimitiveType
            ).apply { isAccessible = true }
            expect(wave6UnwrapInvoke {
                linkWinMethod.invoke(
                    task, validLlvm, tempDir, Properties(), "mingw_x64",
                    emptyList<File>(), emptyList<File>(), emptyList<File>(), emptyList<File>(), emptyList<String>(),
                    null, File(tempDir, "out.dll"), File(tempDir, "out.dll.a"), true
                )
            }?.message?.contains("targetSysRoot") == true).toBe(true)

            val localizeMacMethod = cls.getDeclaredMethod("localizeDuplicateMacOsObjectSymbols", List::class.java, File::class.java)
                .apply { isAccessible = true }
            expect(localizeMacMethod.invoke(task, listOf(clangFile), tempDir)).toEqual(listOf(clangFile))

            // 6. collectGroupAndPlatformLinkerOpts with platform klib manifest linkerOpts
            val platManifest = File(synthKonan, "klib/platform/linux_x64/org.jetbrains.kotlin.native.platform.foo/default/manifest").apply {
                parentFile.mkdirs()
                writeText("unique_name=org.jetbrains.kotlin.native.platform.foo\nlinkerOpts=-lpthread -ldl\n", Charsets.UTF_8)
            }
            expect(platManifest.isFile).toBe(true)
            val groupLinkerOpts = task.collectGroupAndPlatformLinkerOpts(
                listOf(
                    GenericUiNativeSharedLibraryCatalog.KlibManifestInfo(
                        file = File(tempDir, "a"),
                        uniqueName = "com.test:a",
                        depends = listOf("org.jetbrains.kotlin.native.platform.foo"),
                        linkerOpts = listOf("-lz"),
                        nativeTargets = listOf("linux_x64"),
                        isInterop = false
                    )
                ),
                synthKonan,
                "linux_x64"
            )
            expect(groupLinkerOpts.contains("-lz") && groupLinkerOpts.contains("-lpthread")).toBe(true)

            // 7. Companion private helpers: resolveBackendVariant, signMacBinary(symlink), readI16LE, readFixedCString, readNullTerminatedString
            val compCls = GenericUiBuildNativeSharedLibsTask.Companion::class.java
            val resolveVariantMethod = compCls.getDeclaredMethod(
                "resolveBackendVariant",
                String::class.java, String::class.java, String::class.java, String::class.java, GenericUiExtension::class.java
            ).apply { isAccessible = true }
            val extBoth = GenericUiExtension().apply { backends { gtk(); kde() } }
            val extKdeOnly = GenericUiExtension().apply { backends { kde() } }
            expect(resolveVariantMethod.invoke(GenericUiBuildNativeSharedLibsTask.Companion, "linkDebug", "app", "EXECUTABLE", "macos_arm64", extBoth)).toBe("macos")
            expect(resolveVariantMethod.invoke(GenericUiBuildNativeSharedLibsTask.Companion, "linkDebug", "app", "EXECUTABLE", "mingw_x64", extBoth)).toBe("windows")
            expect(resolveVariantMethod.invoke(GenericUiBuildNativeSharedLibsTask.Companion, "linkKde", "app", "EXECUTABLE", "linux_x64", extBoth)).toBe("kde")
            expect(resolveVariantMethod.invoke(GenericUiBuildNativeSharedLibsTask.Companion, "linkGtk", "app", "EXECUTABLE", "linux_x64", extBoth)).toBe("gtk")
            expect(resolveVariantMethod.invoke(GenericUiBuildNativeSharedLibsTask.Companion, "linkTest", "test", "TEST", "linux_x64", extBoth)).toBe("linux")
            expect(resolveVariantMethod.invoke(GenericUiBuildNativeSharedLibsTask.Companion, "linkDebug", "app", "EXECUTABLE", "linux_x64", extKdeOnly)).toBe("kde")

            val readI16Method = compCls.getDeclaredMethod("readI16LE", ByteArray::class.java, Int::class.javaPrimitiveType).apply { isAccessible = true }
            expect(readI16Method.invoke(GenericUiBuildNativeSharedLibsTask.Companion, byteArrayOf(0xFE.toByte(), 0xFF.toByte()), 0)).toBe(-2)
            val readFixedMethod = compCls.getDeclaredMethod("readFixedCString", ByteArray::class.java, Int::class.javaPrimitiveType, Int::class.javaPrimitiveType)
                .apply { isAccessible = true }
            expect(readFixedMethod.invoke(GenericUiBuildNativeSharedLibsTask.Companion, "hello\u0000xx".toByteArray(), 0, 8)).toBe("hello")
            val readNullMethod = compCls.getDeclaredMethod("readNullTerminatedString", ByteArray::class.java, Int::class.javaPrimitiveType)
                .apply { isAccessible = true }
            expect(readNullMethod.invoke(GenericUiBuildNativeSharedLibsTask.Companion, "abc".toByteArray(), -1)).toBe("")

            // Symlink early return in signMacBinary (if filesystem permits symlinks; otherwise fallback skip)
            val symTarget = File(tempDir, "sym-target").apply { writeText("x") }
            val symLink = File(tempDir, "sym-link")
            val symCreated = try {
                Files.createSymbolicLink(symLink.toPath(), symTarget.toPath())
                true
            } catch (_: Throwable) {
                false
            }
            if (symCreated) {
                GenericUiBuildNativeSharedLibsTask.signMacBinary(symLink, "com.w6.id")
            }
        } finally {
            tempDir.deleteRecursively()
        }
    }
}
