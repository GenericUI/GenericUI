package com.nexustools.genericui.plugin

import com.nexustools.genericui.plugin.nativebuild.GenericUiAndroidToolchain
import com.nexustools.genericui.plugin.nativebuild.GenericUiCompileJniTask
import com.nexustools.genericui.plugin.nativebuild.GenericUiJniCmakeSpec
import com.nexustools.genericui.plugin.nativebuild.GenericUiJniLibrarySpec
import com.nexustools.genericui.plugin.packaging.model.MsiFileEntry
import com.nexustools.genericui.plugin.spi.DesktopAutostartContribution
import com.nexustools.genericui.plugin.spi.DesktopExtensionContribution
import com.nexustools.genericui.plugin.spi.ExtensionBuildContext
import com.nexustools.genericui.plugin.spi.ExtensionIncludedBuildJvmDependency
import com.nexustools.genericui.plugin.spi.GenericUiExtensionContributor
import com.nexustools.genericui.plugin.spi.GenericUiExtensionContributorRegistry
import com.nexustools.knode.jest.dsl.JestSuite
import com.nexustools.knode.jest.dsl.JestSuiteNode
import com.nexustools.knode.jest.dsl.expect
import com.nexustools.knode.jest.dsl.jestSuite
import org.gradle.api.GradleException
import org.gradle.api.Project
import org.gradle.testfixtures.ProjectBuilder
import java.io.ByteArrayOutputStream
import java.io.DataOutputStream
import java.io.File
import java.lang.reflect.InvocationTargetException
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.charset.StandardCharsets
import java.nio.file.Files
import java.nio.file.Paths
import java.util.Properties
import java.util.jar.JarEntry
import java.util.jar.JarFile
import java.util.jar.JarOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

private fun w14PkgUnwrap(block: () -> Unit): Throwable? = try {
    block()
    null
} catch (ex: InvocationTargetException) {
    ex.targetException ?: ex
} catch (ex: Throwable) {
    ex
}

private fun w14PkgClassBytes(fqcn: String): ByteArray {
    val internalName = fqcn.replace('.', '/')
    val baos = ByteArrayOutputStream()
    val dos = DataOutputStream(baos)
    dos.writeInt(0xCAFEBABE.toInt())
    dos.writeShort(0)
    dos.writeShort(52)
    dos.writeShort(5)
    dos.writeByte(7); dos.writeShort(2)
    dos.writeByte(1); dos.writeUTF(internalName)
    dos.writeByte(7); dos.writeShort(4)
    dos.writeByte(1); dos.writeUTF("java/lang/Object")
    dos.writeShort(0x0021)
    dos.writeShort(1)
    dos.writeShort(3)
    dos.writeShort(0)
    dos.writeShort(0)
    dos.writeShort(0)
    dos.writeShort(0)
    dos.flush()
    return baos.toByteArray()
}

private fun w14WriteKlibZip(
    klibFile: File,
    uniqueName: String,
    depends: List<String> = emptyList(),
    linkerOpts: List<String> = emptyList(),
    isInterop: Boolean = false,
    bundledNativeEntry: Pair<String, ByteArray>? = null
): File {
    klibFile.parentFile?.mkdirs()
    ZipOutputStream(klibFile.outputStream().buffered()).use { zos ->
        zos.putNextEntry(ZipEntry("default/manifest"))
        val escaped = uniqueName.replace(":", "\\:")
        val manifest = buildString {
            appendLine("unique_name=$escaped")
            if (depends.isNotEmpty()) appendLine("depends=${depends.joinToString(" ")}")
            if (linkerOpts.isNotEmpty()) appendLine("linkerOpts=${linkerOpts.joinToString(" ")}")
            if (isInterop) appendLine("interop=true")
            appendLine("native_targets=linux_x64 macos_arm64 mingw_x64")
        }
        zos.write(manifest.toByteArray(Charsets.UTF_8))
        zos.closeEntry()
        if (bundledNativeEntry != null) {
            zos.putNextEntry(ZipEntry(bundledNativeEntry.first))
            zos.write(bundledNativeEntry.second)
            zos.closeEntry()
        }
    }
    return klibFile
}

private fun w14WriteKlibDir(
    dir: File,
    uniqueName: String,
    depends: List<String> = emptyList()
): File {
    File(dir, "default/manifest").apply {
        parentFile?.mkdirs()
        val escaped = uniqueName.replace(":", "\\:")
        val deps = if (depends.isEmpty()) "" else "depends=${depends.joinToString(" ")}\n"
        writeText("unique_name=$escaped\n${deps}native_targets=linux_x64\n", Charsets.UTF_8)
    }
    return dir
}

private class W14DeskAutostartContributor(
    override val id: String,
    override val extensionModulePath: String,
    private val entries: List<DesktopAutostartContribution>
) : GenericUiExtensionContributor {
    override fun contributeDesktop(context: ExtensionBuildContext): DesktopExtensionContribution =
        DesktopExtensionContribution(autostartEntries = entries)
}

@JestSuite
val wave14PackagingNativeResourcesAndVlcSuite: JestSuiteNode = jestSuite(
    "Wave14 Packaging, SwingJar, NativeBuild, JNI, Resources, WebDist, Symlinks & VLC Coverage"
) {
    it("MsiFileEntry covers equals, hashCode, and all properties") {
        val base = MsiFileEntry(
            fileKey = "F1",
            componentKey = "C1",
            directoryKey = "INSTALLDIR",
            fileNameField = "APP~1.EXE|app-long.exe",
            longFileName = "app-long.exe",
            relativePath = "bin/app-long.exe",
            fileSize = 4L,
            data = byteArrayOf(1, 2, 3, 4),
            sequence = 1,
            isMainExecutable = true
        )
        val same = base.copy(data = byteArrayOf(1, 2, 3, 4))
        expect(base == base).toBe(true)
        expect(base.equals(null)).toBe(false)
        expect(base.equals("str")).toBe(false)
        expect(base == same).toBe(true)
        expect(base.hashCode()).toBe(same.hashCode())
        expect(base.longFileName).toBe("app-long.exe")

        val diffs = listOf(
            base.copy(fileKey = "F2"),
            base.copy(componentKey = "C2"),
            base.copy(directoryKey = "SUBDIR"),
            base.copy(fileNameField = "OTHER.EXE"),
            base.copy(longFileName = "other.exe"),
            base.copy(relativePath = "other/app.exe"),
            base.copy(fileSize = 9L),
            base.copy(data = byteArrayOf(9, 8, 7, 6)),
            base.copy(sequence = 2),
            base.copy(isMainExecutable = false)
        )
        for (d in diffs) {
            expect(base == d).toBe(false)
        }
    }

    it("GenericUiSymlinkPreservingCopy covers internal/external symlinks, entryFilter skip, non-dir source, and top-down walk") {
        val tempDir = Files.createTempDirectory("w14_sym_").toFile()
        try {
            expect(GenericUiSymlinkPreservingCopy.isBinaryFileName("mybin")).toBe(true)
            expect(GenericUiSymlinkPreservingCopy.isBinaryFileName("libfoo.so.5")).toBe(true)
            expect(GenericUiSymlinkPreservingCopy.isBinaryFileName("readme.txt")).toBe(false)

            // copyDirectoryContentsPreservingSymlinks on regular file -> early return
            val regFile = File(tempDir, "reg.txt").apply { writeText("hi") }
            val outNotDir = File(tempDir, "out-not-dir")
            GenericUiSymlinkPreservingCopy.copyDirectoryContentsPreservingSymlinks(regFile, outNotDir)
            expect(outNotDir.exists()).toBe(false)

            // entryFilter = false skips entry
            val skippedDst = File(tempDir, "skipped.txt")
            GenericUiSymlinkPreservingCopy.copyEntryPreservingSymlinks(regFile, skippedDst, entryFilter = { false })
            expect(skippedDst.exists()).toBe(false)

            // Top-down walk & collectMacCodeSignTargets with nested .so and .framework
            val fwRoot = File(tempDir, "fw-root").apply {
                File(this, "Sub.framework/Versions/A/libinner.dylib").apply { parentFile?.mkdirs(); writeBytes(byteArrayOf(1)) }
                File(this, "libtop.so").apply { parentFile?.mkdirs(); writeBytes(byteArrayOf(2)) }
            }
            val topDownVisited = mutableListOf<String>()
            GenericUiSymlinkPreservingCopy.walkPathsNoFollow(fwRoot, bottomUp = false) {
                topDownVisited.add(it.fileName.toString())
            }
            expect(topDownVisited.first()).toBe("fw-root")
            val signTargets = GenericUiSymlinkPreservingCopy.collectMacCodeSignTargets(fwRoot)
            expect(signTargets.first.any { it.name == "libtop.so" }).toBe(true)
            expect(signTargets.second.any { it.name == "Sub.framework" }).toBe(true)

            // Symlinks (when OS supports creating symlinks)
            val srcRoot = File(tempDir, "src-root").apply { mkdirs() }
            val realInRoot = File(srcRoot, "real.so").apply { writeBytes(byteArrayOf(1, 2, 3)) }
            val relLink = File(srcRoot, "rel.so")
            val absLink = File(srcRoot, "abs.so")
            val extReal = File(tempDir, "external/libext.1.dylib").apply { parentFile?.mkdirs(); writeBytes(byteArrayOf(4, 5)) }
            val extAlias1 = File(srcRoot, "libext.1.dylib")
            val extAlias2 = File(srcRoot, "libext.dylib")
            val symSupported = try {
                Files.createSymbolicLink(relLink.toPath(), Paths.get("real.so"))
                Files.createSymbolicLink(absLink.toPath(), realInRoot.toPath().toAbsolutePath())
                Files.createSymbolicLink(extAlias1.toPath(), extReal.toPath().toAbsolutePath())
                Files.createSymbolicLink(extAlias2.toPath(), extReal.toPath().toAbsolutePath())
                true
            } catch (_: Throwable) {
                false
            }
            if (symSupported) {
                // Re-running createOrUpdateSymlinkOrFallback with identical target returns immediately
                GenericUiSymlinkPreservingCopy.createOrUpdateSymlinkOrFallback(relLink, Paths.get("real.so"))
                val dstRoot = File(tempDir, "dst-root")
                GenericUiSymlinkPreservingCopy.copyDirectoryContentsPreservingSymlinks(srcRoot, dstRoot, setExecutableOnBinaries = true)
                expect(Files.exists(File(dstRoot, "rel.so").toPath(), java.nio.file.LinkOption.NOFOLLOW_LINKS)).toBe(true)
                expect(Files.exists(File(dstRoot, "abs.so").toPath(), java.nio.file.LinkOption.NOFOLLOW_LINKS)).toBe(true)
                expect(Files.exists(File(dstRoot, "libext.1.dylib").toPath(), java.nio.file.LinkOption.NOFOLLOW_LINKS)).toBe(true)
                expect(Files.exists(File(dstRoot, "libext.dylib").toPath(), java.nio.file.LinkOption.NOFOLLOW_LINKS)).toBe(true)
            }

            // Directly exercise private helpers copyResolvedTargetIfRegular & findMatchingExternalAliases
            val symCls = GenericUiSymlinkPreservingCopy::class.java
            val copyResM = symCls.getDeclaredMethod("copyResolvedTargetIfRegular", java.nio.file.Path::class.java, File::class.java, Boolean::class.javaPrimitiveType)
                .apply { isAccessible = true }
            val resolvedOut = File(tempDir, "resolved-copy.so")
            copyResM.invoke(GenericUiSymlinkPreservingCopy, regFile.toPath(), resolvedOut, true)
            expect(resolvedOut.isFile).toBe(true)
            copyResM.invoke(GenericUiSymlinkPreservingCopy, File(tempDir, "missing-target").toPath(), File(tempDir, "never"), false)

            val findAliasM = symCls.getDeclaredMethod(
                "findMatchingExternalAliases",
                File::class.java,
                java.nio.file.Path::class.java,
                Function1::class.java
            ).apply { isAccessible = true }
            val aliases = findAliasM.invoke(GenericUiSymlinkPreservingCopy, null, regFile.toPath(), { _: File -> true }) as List<*>
            expect(aliases).toEqual(emptyList<Any>())
        } finally {
            tempDir.deleteRecursively()
        }
    }

    it("GenericUiNativeSharedLibraryCatalog covers classification, readManifest ZIP/dir, platform dominance, topological closedness, and shell tokenizers") {
        val tempDir = Files.createTempDirectory("w14_cat_").toFile()
        try {
            val cat = GenericUiNativeSharedLibraryCatalog("gtk")

            // Classification branches
            expect(cat.classifyKlibGroup("com.nexustools.genericui:common", "ios_arm64", "ios") == null).toBe(true)
            expect(cat.classifyKlibGroup("org.jetbrains.kotlin.native.platform.posix", "linux_x64", "gtk") == null).toBe(true)
            expect(cat.classifyKlibGroup("com.nexustools.genericui:apple", "linux_x64", "gtk") == null).toBe(true)
            expect(cat.classifyKlibGroup("com.nexustools.genericui:apple", "macos_arm64", "macos")).toBe("genericui")
            expect(cat.classifyKlibGroup("com.nexustools.genericui:curses", "linux_x64", "curses")).toBe("genericui-curses")
            expect(cat.classifyKlibGroup("com.nexustools.jitdynamo:core", "linux_x64", "gtk")).toBe("jitdynamo")
            expect(cat.classifyKlibGroup("com.nexustools.njs:runtime", "linux_x64", "gtk")).toBe("njs")
            expect(cat.classifyKlibGroup("com.nexustools.genericui:tests", "linux_x64", "gtk")).toBe("genericui-tests")
            expect(cat.classifyKlibGroup("com.nexustools.genericui.extensions.ui:dsl", "linux_x64", "gtk")).toBe("genericui-ext-dsl")
            expect(cat.classifyKlibGroup("com.nexustools.genericui.extensions.ui.webview:dsl", "linux_x64", "gtk")).toBe("genericui-ext-webview-dsl")
            expect(cat.classifyKlibGroup("com.nexustools.genericui.extensions.ui.webview:alien", "linux_x64", "gtk")).toBe("genericui-ext-webview-alien")
            expect(cat.classifyKlibGroup("com.nexustools.genericui.extensions.ui.webview:remote", "linux_x64", "gtk")).toBe("genericui-ext-webview-remote")
            expect(cat.classifyKlibGroup("com.nexustools.genericui.extensions.ui.webview:webview", "linux_x64", "gtk")).toBe("genericui-ext-webview-webview")
            expect(cat.classifyKlibGroup("com.nexustools.genericui.extensions.ui.webview:websockets", "linux_x64", "gtk")).toBe("genericui-ext-webview-websockets")

            expect(cat.backendGroupId("linux_x64", "curses")).toBe("genericui-curses")
            expect(cat.backendGroupId("linux_x64", "kde")).toBe("genericui-kde")
            expect(cat.backendGroupId("linux_x64", "linux")).toBe("genericui-linux")
            expect(w14PkgUnwrap { cat.backendGroupId("ios_arm64", "ios") } is IllegalArgumentException).toBe(true)

            // readManifest edge cases (missing dir manifest, .klib zip, corrupt .klib, missing unique_name)
            val emptyDir = File(tempDir, "empty-klib").apply { mkdirs() }
            expect(cat.readManifest(emptyDir, "linux_x64") == null).toBe(true)
            val badKlib = File(tempDir, "bad.klib").apply { writeBytes(byteArrayOf(1, 2, 3)) }
            expect(cat.readManifest(badKlib, "linux_x64") == null).toBe(true)
            val noNameKlib = File(tempDir, "noname.klib")
            ZipOutputStream(noNameKlib.outputStream().buffered()).use { zos ->
                zos.putNextEntry(ZipEntry("default/manifest"))
                zos.write("depends=stdlib\n".toByteArray())
                zos.closeEntry()
            }
            expect(cat.readManifest(noNameKlib, "linux_x64") == null).toBe(true)

            // planSharedLibraries full graph with platform klibs, topological closedness, and group ranks
            val klibDir = File(tempDir, "klibs").apply { mkdirs() }
            val platRoot = File(tempDir, "platform").apply { mkdirs() }
            w14WriteKlibDir(File(platRoot, "org.jetbrains.kotlin.native.platform.posix"), "org.jetbrains.kotlin.native.platform.posix")
            w14WriteKlibDir(File(platRoot, "org.jetbrains.kotlin.native.platform.linux"), "org.jetbrains.kotlin.native.platform.linux", depends = listOf("org.jetbrains.kotlin.native.platform.posix"))

            val klibs = listOf(
                w14WriteKlibZip(File(klibDir, "stdlib.klib"), "stdlib"),
                w14WriteKlibZip(File(klibDir, "atomicfu.klib"), "org.jetbrains.kotlinx:atomicfu", depends = listOf("stdlib")),
                w14WriteKlibZip(File(klibDir, "coroutines.klib"), "org.jetbrains.kotlinx:kotlinx-coroutines-core", depends = listOf("org.jetbrains.kotlinx:atomicfu")),
                w14WriteKlibZip(File(klibDir, "knode-common.klib"), "com.nexustools.knode:common", depends = listOf("org.jetbrains.kotlinx:kotlinx-coroutines-core")),
                w14WriteKlibZip(File(klibDir, "knode-system.klib"), "com.nexustools.knode:system", depends = listOf("com.nexustools.knode:common")),
                w14WriteKlibZip(File(klibDir, "knode-desktop.klib"), "com.nexustools.knode:desktop", depends = listOf("com.nexustools.knode:system", "org.jetbrains.kotlin.native.platform.linux")),
                w14WriteKlibZip(File(klibDir, "knode-mod-fs.klib"), "com.nexustools.knode.modules:fs", depends = listOf("com.nexustools.knode:system")),
                w14WriteKlibZip(File(klibDir, "knode-ext-loc.klib"), "com.nexustools.knode.extensions:location", depends = listOf("com.nexustools.knode:common")),
                w14WriteKlibZip(File(klibDir, "knode-jest.klib"), "com.nexustools.knode.jest:core", depends = listOf("com.nexustools.knode:common")),
                w14WriteKlibZip(File(klibDir, "gui-common.klib"), "com.nexustools.genericui:common", depends = listOf("com.nexustools.knode:common")),
                w14WriteKlibZip(File(klibDir, "gui-system.klib"), "com.nexustools.genericui:system", depends = listOf("com.nexustools.genericui:common", "com.nexustools.knode:system")),
                w14WriteKlibZip(File(klibDir, "gui-desktop.klib"), "com.nexustools.genericui:desktop", depends = listOf("com.nexustools.genericui:system", "com.nexustools.knode:desktop")),
                w14WriteKlibZip(File(klibDir, "jit.klib"), "com.nexustools.jitdynamo:core", depends = listOf("com.nexustools.knode:common")),
                w14WriteKlibZip(File(klibDir, "njs.klib"), "com.nexustools.njs:runtime", depends = listOf("com.nexustools.jitdynamo:core")),
                w14WriteKlibZip(File(klibDir, "ext-dsl.klib"), "com.nexustools.genericui.extensions.ui:dsl", depends = listOf("com.nexustools.genericui:common")),
                w14WriteKlibZip(File(klibDir, "ext-wv.klib"), "com.nexustools.genericui.extensions.ui:webview", depends = listOf("com.nexustools.genericui:desktop")),
                w14WriteKlibZip(File(klibDir, "ext-wv-sub.klib"), "com.nexustools.genericui.extensions.ui.webview:dsl", depends = listOf("com.nexustools.genericui.extensions.ui:webview")),
                w14WriteKlibZip(File(klibDir, "gui-tests.klib"), "com.nexustools.genericui:tests", depends = listOf("com.nexustools.genericui:common", "com.nexustools.knode.jest:core")),
                // Third-party klib (uncached) + a genericui klib depending on it (demoted to uncached by topological closedness)
                w14WriteKlibZip(File(klibDir, "thirdparty.klib"), "com.example:thirdparty", isInterop = true),
                w14WriteKlibZip(File(klibDir, "demoted.klib"), "com.nexustools.genericui.extensions.media:audio", depends = listOf("com.example:thirdparty"))
            )
            val plan = cat.planSharedLibraries(klibs, "linux_x64", "gtk", platRoot)
            expect(plan.groupsOrdered.any { it.groupId == "genericui-gtk" }).toBe(true)
            expect(plan.groupsOrdered.any { it.groupId == "genericui-tests" }).toBe(true)
            expect(plan.uncachedKlibs.any { it.uniqueName == "com.example:thirdparty" }).toBe(true)
            expect(plan.uncachedKlibs.any { it.uniqueName == "com.nexustools.genericui.extensions.media:audio" }).toBe(true)
            expect(plan.cachedKlibsOrdered.any { it.uniqueName == "org.jetbrains.kotlin.native.platform.posix" }).toBe(true)

            // Tokenizers
            expect(GenericUiNativeSharedLibraryCatalog.splitWhitespaceTokens("  ")).toEqual(emptyList<String>())
            expect(GenericUiNativeSharedLibraryCatalog.splitWhitespaceTokens("a   b\tc")).toEqual(listOf("a", "b", "c"))
            expect(GenericUiNativeSharedLibraryCatalog.splitShellTokens("-framework 'App Kit' \"foo\\\"bar\" trail\\"))
                .toEqual(listOf("-framework", "App Kit", "foo\"bar", "trail\\"))
        } finally {
            tempDir.deleteRecursively()
        }
    }

    it("GenericUiCompileJniTask covers empty noop, missing sources/lists errors, zero-NDK toolchain files, incremental fingerprint & stale pruning") {
        val tempDir = Files.createTempDirectory("w14_jni_").toFile()
        try {
            val projDir = File(tempDir, "proj").apply { mkdirs() }
            val proj = ProjectBuilder.builder().withProjectDir(projDir).withName("w14Jni").build()
            val task = proj.tasks.register("w14JniTask", GenericUiCompileJniTask::class.java).get()

            val andOut = File(tempDir, "and-out")
            val hostOut = File(tempDir, "host-out")
            val manifestOut = File(tempDir, "host-manifest.txt")
            task.projectRootPath.set(projDir.absolutePath)
            task.gradleUserHomePath.set(File(tempDir, "gh").apply { mkdirs() }.absolutePath)
            task.androidEnabled.set(false)
            task.swingEnabled.set(false)
            task.offlineMode.set(true)
            task.androidOutputDirectory.set(andOut)
            task.hostOutputDirectory.set(hostOut)
            task.hostBundleManifestFile.set(manifestOut)

            // 1. Empty libraries & cmakes -> writes empty manifest
            task.libraries.set(emptyList())
            task.cmakes.set(emptyList())
            task.compileAll()
            expect(manifestOut.isFile && manifestOut.readText().isEmpty()).toBe(true)

            // 2. Library matching zero sources -> throws GradleException
            val missingLib = GenericUiJniLibrarySpec("myjni").apply {
                sources("nonexistent/*.cpp")
                buildAndroidLibraries = false
                buildHostLibraryForTests = false
            }
            task.libraries.set(listOf(missingLib))
            expect(w14PkgUnwrap { task.compileAll() } is GradleException).toBe(true)

            // 3. CMake missing listsFile / missing CMakeLists.txt
            val jniCls = GenericUiCompileJniTask::class.java
            val compCmakeM = jniCls.getDeclaredMethod(
                "compileCmakeSpec",
                File::class.java, File::class.java, GenericUiJniCmakeSpec::class.java,
                Boolean::class.javaPrimitiveType, Boolean::class.javaPrimitiveType,
                GenericUiAndroidToolchain::class.java,
                com.nexustools.genericui.plugin.nativebuild.GenericUiHostToolchain::class.java,
                File::class.java, File::class.java,
                MutableSet::class.java, MutableSet::class.java, MutableSet::class.java
            ).apply { isAccessible = true }

            val cmakeNoLists = GenericUiJniCmakeSpec("cm1")
            expect(
                w14PkgUnwrap {
                    compCmakeM.invoke(
                        task, projDir, proj.layout.buildDirectory.asFile.get(), cmakeNoLists,
                        false, false, null, null, andOut, hostOut,
                        mutableSetOf<String>(), mutableSetOf<String>(), mutableSetOf<String>()
                    )
                } is GradleException
            ).toBe(true)

            val cmakeBadLists = GenericUiJniCmakeSpec("cm2").apply { listsFile = "missing/CMakeLists.txt" }
            expect(
                w14PkgUnwrap {
                    compCmakeM.invoke(
                        task, projDir, proj.layout.buildDirectory.asFile.get(), cmakeBadLists,
                        false, false, null, null, andOut, hostOut,
                        mutableSetOf<String>(), mutableSetOf<String>(), mutableSetOf<String>()
                    )
                } is GradleException
            ).toBe(true)

            // 4. writeZeroNdkCmakeToolchainFile across all ABIs + pageSize16Kb true/false
            val fakeSysroot = File(tempDir, "sysroot").apply { mkdirs() }
            val fakeBin = File(tempDir, "llvm/bin").apply { mkdirs() }
            val fakeTool = File(fakeBin, "clang").apply { writeBytes(byteArrayOf(1)) }
            val fakeAndToolchain = GenericUiAndroidToolchain(
                isFullNdk = false,
                ndkRoot = null,
                sysrootDir = fakeSysroot,
                clang = fakeTool,
                clangPlusPlus = fakeTool,
                lld = fakeTool,
                archiver = fakeTool,
                cmakeExecutable = null
            )
            for ((abi, p16) in listOf("arm64-v8a" to true, "armeabi-v7a" to false, "x86_64" to true, "x86" to false)) {
                val tcOut = task.writeZeroNdkCmakeToolchainFile(fakeAndToolchain, abi, 24, p16, File(tempDir, "tc-$abi.cmake"))
                expect(tcOut.isFile).toBe(true)
            }
            expect(
                w14PkgUnwrap {
                    task.writeZeroNdkCmakeToolchainFile(fakeAndToolchain, "riscv64", 24, true, File(tempDir, "tc-riscv64.cmake"))
                } is IllegalArgumentException
            ).toBe(true)

            // 5. resolveLibrarySources & resolveLibraryIncludeDirs with single-subdir archive root & excludes & depfile & incremental hit
            val srcRoot = File(projDir, "native").apply {
                mkdirs()
                File(this, "keep.c").writeText("int f() { return 1; }")
                File(this, "skip.c").writeText("int s() { return 0; }")
            }
            val archSingle = File(tempDir, "arch-single").apply {
                File(this, "pkg-1.0/src/sub.cpp").apply { parentFile?.mkdirs(); writeText("int g() { return 2; }") }
                File(this, "pkg-1.0/include/h.h").apply { parentFile?.mkdirs(); writeText("#define H 1\n") }
            }
            val libSpec = GenericUiJniLibrarySpec("nativelib").apply {
                sources("native")
                exclude("skip.c")
                archiveSources("src/*.cpp")
                includeDirs("native")
                archiveIncludeDirs.addAll(listOf("  ", ".", "include"))
                define("FOO", "1")
                define("BAR", null)
            }
            val resSrcs = task.resolveLibrarySources(projDir, archSingle, libSpec)
            expect(resSrcs.any { it.name == "keep.c" }).toBe(true)
            expect(resSrcs.any { it.name == "sub.cpp" }).toBe(true)
            expect(resSrcs.any { it.name == "skip.c" }).toBe(false)
            val resIncs = task.resolveLibraryIncludeDirs(projDir, archSingle, libSpec)
            expect(resIncs.size >= 2).toBe(true)
            expect(task.buildDefineFlags(libSpec.defines)).toEqual(listOf("-DFOO=1", "-DBAR"))

            // Incremental cache hit on compileTranslationUnitIncremental & linkIncremental
            val objDir = File(tempDir, "obj-cache").apply { mkdirs() }
            val srcC = File(srcRoot, "keep.c")
            val tuKey = com.nexustools.genericui.plugin.nativebuild.GenericUiArchiveExtractor
                .sha256Hex(srcC.canonicalPath.toByteArray(StandardCharsets.UTF_8)).take(8)
            val depFile = File(objDir, "${tuKey}_keep.c.d").apply {
                writeText("keep.c.o: ${srcC.absolutePath} ${File(archSingle, "pkg-1.0/include/h.h").absolutePath} ${File(tempDir, "missing.h").absolutePath}\n")
            }
            val objFile = File(objDir, "${tuKey}_keep.c.o").apply { writeBytes(byteArrayOf(0x7F, 0x45)) }
            val fp = task.computeCompileFingerprint(fakeTool, listOf("-O2"), srcC, depFile)
            File(objDir, "${tuKey}_keep.c.hash").writeText(fp)
            val compTuM = jniCls.getDeclaredMethod(
                "compileTranslationUnitIncremental",
                File::class.java, List::class.java, File::class.java, File::class.java
            ).apply { isAccessible = true }
            val cachedObj = compTuM.invoke(task, fakeTool, listOf("-O2"), srcC, objDir) as File
            expect(cachedObj.canonicalFile).toEqual(objFile.canonicalFile)

            val outSo = File(tempDir, "libnativelib.so").apply { writeBytes(byteArrayOf(0x7F, 0x45, 0x4C)) }
            val linkCmd = listOf("ld", "-shared", "-o", outSo.absolutePath)
            File(objDir, "libnativelib.so.linkhash").writeText(task.computeLinkFingerprint(linkCmd, listOf(objFile)))
            val linkIncM = jniCls.getDeclaredMethod(
                "linkIncremental",
                List::class.java, List::class.java, File::class.java, File::class.java, String::class.java
            ).apply { isAccessible = true }
            linkIncM.invoke(task, linkCmd, listOf(objFile), outSo, objDir, "cached")

            // pruneStaleOutputs & parseSourcesManifest & runCheckedCommand non-zero failure
            val staleDir = File(tempDir, "prune").apply {
                File(this, "keep.so").apply { parentFile?.mkdirs(); writeBytes(byteArrayOf(1)) }
                File(this, "drop.so").writeBytes(byteArrayOf(1))
            }
            task.pruneStaleOutputs(staleDir, setOf("keep.so"))
            expect(File(staleDir, "keep.so").isFile).toBe(true)
            expect(File(staleDir, "drop.so").exists()).toBe(false)

            val srcMf = File(tempDir, "sources-mf.txt").apply {
                writeText("nativelib\t${archSingle.absolutePath}\nmissing\t${File(tempDir, "nope").absolutePath}\n")
            }
            expect(task.parseSourcesManifest(srcMf).containsKey("nativelib")).toBe(true)

            val runChkM = jniCls.getDeclaredMethod("runCheckedCommand", List::class.java, String::class.java)
                .apply { isAccessible = true }
            val badCmdErr = w14PkgUnwrap {
                runChkM.invoke(task, listOf("nonexistent_binary_w14_xyz"), "failStep")
            }
            expect(badCmdErr != null).toBe(true)
        } finally {
            tempDir.deleteRecursively()
        }
    }

    it("GenericUiBuildNativeSharedLibsTask covers properties, embedded payloads, bundle extraction, backend variant resolution, signing, and process errors") {
        val tempDir = Files.createTempDirectory("w14_natbuild_").toFile()
        var task: GenericUiBuildNativeSharedLibsTask? = null
        try {
            val projDir = File(tempDir, "proj").apply { mkdirs() }
            val proj = ProjectBuilder.builder().withProjectDir(projDir).withName("w14NatBuild").build()
            val builtTask = proj.tasks.register("w14NatBuildTask", GenericUiBuildNativeSharedLibsTask::class.java).get()
            task = builtTask

            // Non-desktop target throws early; DefaultTask.enabled toggle
            task.enabled = false
            expect(task.enabled).toBe(false)
            task.enabled = true
            task.konanTarget.set("ios_arm64")
            expect(w14PkgUnwrap { task.buildSharedLibraries() } is GradleException).toBe(true)

            // extractBundledKlibNativeBinaries from both directory and .klib ZIP
            val klibDir = File(tempDir, "dir.klib").apply {
                File(this, "default/targets/linux_x64/included/inc.o").apply { parentFile?.mkdirs(); writeBytes(ByteArray(16)) }
                File(this, "default/targets/linux_x64/native/libfoo.a").apply { parentFile?.mkdirs(); writeBytes(ByteArray(16)) }
            }
            val extractedDir = task.extractBundledKlibNativeBinaries(klibDir, "linux_x64", File(tempDir, "ex-dir"))
            expect(extractedDir.size).toBe(2)

            val klibZip = w14WriteKlibZip(
                File(tempDir, "zip.klib"),
                "com.w14:zip",
                bundledNativeEntry = "default/targets/linux_x64/included/z.a" to ByteArray(16)
            )
            val extractedZip = task.extractBundledKlibNativeBinaries(klibZip, "linux_x64", File(tempDir, "ex-zip"))
            expect(extractedZip.size).toBe(1)

            // normalizeDirectLdOptions for Linux and macOS
            val normOpts = task.normalizeDirectLdOptions(
                listOf("-Wl,-rpath,/opt", "-static-libgcc", "-pthread", "--defsym", "__cxa_demangle=0", "--defsym=__cxa_demangle=1", "-lz"),
                isMac = false
            )
            expect(normOpts).toEqual(listOf("-rpath", "/opt", "-lpthread", "-lz"))
            val macOpts = task.normalizeDirectLdOptions(listOf("-static-libgcc", "-pthread"), isMac = true)
            expect(macOpts).toEqual(listOf("-static-libgcc", "-pthread"))

            // resolveKonanProperty & resolveTargetKonanProperty & loadKonanProperties
            val konanHome = File(tempDir, "konan-home").apply { mkdirs() }
            expect(w14PkgUnwrap { task.loadKonanProperties(konanHome) } is GradleException).toBe(true)
            File(konanHome, "konan/konan.properties").apply {
                parentFile?.mkdirs()
                writeText("base=foo\nref.linux_x64=\${base}-bar\nref.linux_x64-linux_x64=\${base}-host\n", Charsets.UTF_8)
            }
            val props = task.loadKonanProperties(konanHome)
            expect(task.resolveTargetKonanProperty(props, "ref", "linux_x64", "linux_x64")).toBe("foo-host")
            expect(task.resolveTargetKonanProperty(props, "ref", null, "linux_x64")).toBe("foo-bar")

            // buildWindowsPlatformDeadIntrinsicStubObject via reflection (missing sysroot + mock processRunnerForTesting -> null)
            val stubLlvmDir = File(tempDir, "stub-llvm").apply {
                for (toolName in listOf("clang", "clang.exe", "clang++", "clang++.exe", "ld.lld", "ld.lld.exe")) {
                    File(this, "bin/$toolName").apply { parentFile?.mkdirs(); writeBytes(byteArrayOf(1)) }
                }
            }
            val fakeClang = File(stubLlvmDir, "bin/clang")
            val stubMethod = GenericUiBuildNativeSharedLibsTask::class.java.getDeclaredMethod(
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
            val stubWork = File(tempDir, "stub-work").apply { mkdirs() }

            expect(
                w14PkgUnwrap {
                    stubMethod.invoke(
                        task, stubLlvmDir, tempDir, Properties(), "mingw_x64",
                        emptyList<File>(), emptyList<File>(), emptyList<File>(), emptyList<String>(), stubWork
                    )
                } is GradleException
            ).toBe(true)

            task.processRunnerForTesting = { _ -> 1 to "no undefined here\n" }
            val winProps = Properties().apply { setProperty("targetSysRoot.mingw_x64", "win-sysroot") }
            val stubNull = stubMethod.invoke(
                task, stubLlvmDir, tempDir, winProps, "mingw_x64",
                emptyList<File>(), emptyList<File>(), emptyList<File>(), emptyList<String>(), stubWork
            ) as File?
            expect(stubNull == null || stubNull.isFile).toBe(true)

            // signMacBinary success & failure via signCommandRunnerForTesting
            val dummyBin = File(tempDir, "dummy.dylib").apply { writeBytes(byteArrayOf(1)) }
            GenericUiBuildNativeSharedLibsTask.signCommandRunnerForTesting = { cmd ->
                expect(cmd.contains("--identifier")).toBe(true)
                0 to "signed"
            }
            GenericUiBuildNativeSharedLibsTask.signMacBinary(dummyBin, identifier = "com.w14.dylib")

            GenericUiBuildNativeSharedLibsTask.signCommandRunnerForTesting = { _ -> 1 to "codesign err" }
            expect(
                w14PkgUnwrap { GenericUiBuildNativeSharedLibsTask.signMacBinary(dummyBin) } is GradleException
            ).toBe(true)

            // resolveBackendVariant via Companion reflection
            val compCls = GenericUiBuildNativeSharedLibsTask.Companion::class.java
            val resVarM = compCls.getDeclaredMethod(
                "resolveBackendVariant",
                String::class.java,
                String::class.java,
                String::class.java,
                String::class.java,
                GenericUiExtension::class.java
            ).apply { isAccessible = true }
            val ext = GenericUiExtension().apply {
                backends.gtk(true)
                backends.kde(true)
            }
            expect(resVarM.invoke(GenericUiBuildNativeSharedLibsTask, "linkDebugTestLinuxX64", "test", "TEST", "linux_x64", ext)).toBe("linux")
            expect(resVarM.invoke(GenericUiBuildNativeSharedLibsTask, "linkKdeDebugExecutableLinuxX64", "app", "EXECUTABLE", "linux_x64", ext)).toBe("kde")
            expect(resVarM.invoke(GenericUiBuildNativeSharedLibsTask, "linkDebugExecutableMacosArm64", "app", "EXECUTABLE", "macos_arm64", ext)).toBe("macos")
            expect(resVarM.invoke(GenericUiBuildNativeSharedLibsTask, "linkDebugExecutableMingwX64", "app", "EXECUTABLE", "mingw_x64", ext)).toBe("windows")

            // computeKlibFingerprint on directory klib
            val dirKlib = w14WriteKlibDir(File(tempDir, "fp-klib"), "com.w14:fp")
            File(dirKlib, "default/targets/linux_x64/ir/a.bin").apply { parentFile?.mkdirs(); writeBytes(byteArrayOf(1, 2)) }
            File(dirKlib, "default/targets/other_target/ir/b.bin").apply { parentFile?.mkdirs(); writeBytes(byteArrayOf(3, 4)) }
            expect(task.computeKlibFingerprint(dirKlib, "linux_x64").length).toBe(64)
            expect(fakeClang.isFile).toBe(true)
        } finally {
            GenericUiBuildNativeSharedLibsTask.signCommandRunnerForTesting = null
            task?.processRunnerForTesting = null
            tempDir.deleteRecursively()
        }
    }

    it("GenericUiVlcBundler covers isUpToDate for Windows/macOS/Linux, unversioned fallback libs, and Linux/macOS opus-fix staging") {
        val tempDir = Files.createTempDirectory("w14_vlc_").toFile()
        try {
            val depsDir = File(tempDir, "konan-deps").apply { mkdirs() }
            for (cName in listOf("clang", "clang.exe")) {
                File(depsDir, "llvm-17.0/bin/$cName").apply {
                    parentFile?.mkdirs(); writeBytes(byteArrayOf(1)); setExecutable(true, false)
                }
            }
            File(depsDir, "msys2-mingw-w64-x86_64/x86_64-w64-mingw32/include").mkdirs()
            File(depsDir, "msys2-mingw-w64-x86_64/x86_64-w64-mingw32/lib").mkdirs()
            File(depsDir, "x86_64-unknown-linux-gnu-gcc-12/x86_64-unknown-linux-gnu/sysroot/usr/include").mkdirs()
            File(depsDir, "aarch64-unknown-linux-gnu-gcc-12/aarch64-unknown-linux-gnu/sysroot/usr/include").mkdirs()

            GenericUiVlcBundler.konanDepsDirOverrideForTesting = depsDir
            GenericUiVlcBundler.compileCProcessRunnerForTesting = { _, outFile ->
                outFile.parentFile?.mkdirs()
                outFile.writeBytes(byteArrayOf(1, 2, 3, 4))
                true
            }

            // Unversioned libvlc.dylib / libvlc.so without plugins dir
            val unvMacSrc = File(tempDir, "mac-unv").apply {
                mkdirs()
                File(this, "libvlc.dylib").writeBytes(byteArrayOf(1, 2))
                File(this, "libvlccore.dylib").writeBytes(byteArrayOf(1, 2))
            }
            val unvLinuxSrc = File(tempDir, "linux-unv").apply {
                mkdirs()
                File(this, "libvlc.so").writeBytes(byteArrayOf(1, 2))
                File(this, "libvlccore.so").writeBytes(byteArrayOf(1, 2))
            }
            val winSrc = File(tempDir, "win-src").apply {
                mkdirs()
                File(this, "libvlc.dll").writeBytes(byteArrayOf(1, 2))
                File(this, "libvlccore.dll").writeBytes(byteArrayOf(1, 2))
                File(this, "plugins/plugins.dat").apply { parentFile?.mkdirs(); writeBytes(byteArrayOf(1)) }
                File(this, "plugins/video_output/sub/libvout_plugin.dll").apply { parentFile?.mkdirs(); writeBytes(byteArrayOf(1)) }
            }

            val macOut = File(tempDir, "out-mac")
            GenericUiVlcBundler.hostOsOverrideForTesting = "Mac OS X"
            GenericUiVlcBundler.hostArchOverrideForTesting = "aarch64"
            GenericUiVlcBundler.stage(
                outDir = macOut,
                bundleVlcOnDesktop = true,
                enableVlcHdrToneMapping = true,
                enableVlcHardwareDecode = true,
                explicitDir = unvMacSrc,
                searchSystem = false
            )
            expect(GenericUiVlcBundler.isUpToDate(macOut, true, unvMacSrc, false, emptySet())).toBe(true)

            val linuxOut = File(tempDir, "out-linux")
            GenericUiVlcBundler.hostOsOverrideForTesting = "Linux"
            GenericUiVlcBundler.hostArchOverrideForTesting = "amd64"
            GenericUiVlcBundler.stage(
                outDir = linuxOut,
                bundleVlcOnDesktop = true,
                enableVlcHdrToneMapping = false,
                enableVlcHardwareDecode = false,
                explicitDir = unvLinuxSrc,
                searchSystem = false
            )
            expect(GenericUiVlcBundler.isUpToDate(linuxOut, true, unvLinuxSrc, false, emptySet())).toBe(true)

            val winOut = File(tempDir, "out-win")
            GenericUiVlcBundler.hostOsOverrideForTesting = "Windows 11"
            GenericUiVlcBundler.stage(
                outDir = winOut,
                bundleVlcOnDesktop = true,
                enableVlcHdrToneMapping = true,
                enableVlcHardwareDecode = true,
                explicitDir = winSrc,
                searchSystem = false
            )
            expect(GenericUiVlcBundler.isUpToDate(winOut, true, winSrc, false, emptySet())).toBe(true)

            // bundleVlcOnDesktop = false -> isUpToDate checks vlc-runtime.properties only
            val disabledOut = File(tempDir, "out-disabled")
            GenericUiVlcBundler.stage(disabledOut, false, false, false)
            expect(GenericUiVlcBundler.isUpToDate(disabledOut, false, null, false, emptySet())).toBe(true)
        } finally {
            GenericUiVlcBundler.konanDepsDirOverrideForTesting = null
            GenericUiVlcBundler.hostOsOverrideForTesting = null
            GenericUiVlcBundler.hostArchOverrideForTesting = null
            GenericUiVlcBundler.envOverrideForTesting = null
            GenericUiVlcBundler.compileCProcessRunnerForTesting = null
            tempDir.deleteRecursively()
        }
    }

    it("GenericUiPackageSwingJarTask covers swingEnabled=false, SIG-* stripping, duplicate module jars, resolveEffectiveMainClass fallback, and missing required classes") {
        val tempDir = Files.createTempDirectory("w14_swing_").toFile()
        try {
            val rootDir = File(tempDir, "root").apply { mkdirs() }
            val appDir = File(rootDir, "app").apply { mkdirs() }
            val modDir = File(rootDir, "mod").apply { mkdirs() }
            val rootProj = ProjectBuilder.builder().withProjectDir(rootDir).withName("GenericUI").build()
            val modProj = ProjectBuilder.builder().withProjectDir(modDir).withParent(rootProj).withName("mod").build()
            val appProj = ProjectBuilder.builder().withProjectDir(appDir).withParent(rootProj).withName("app").build()

            val task = appProj.tasks.register("w14SwingTask", GenericUiPackageSwingJarTask::class.java).get()

            // 1. swingEnabled = false
            val disabledOut = File(tempDir, "swing-disabled")
            task.swingEnabled.set(false)
            task.outputDirectory.set(disabledOut)
            task.packageSwingJar()
            expect(disabledOut.isDirectory).toBe(true)

            // 2. resolveEffectiveMainClass scanning buildDir/classes/kotlin/jvm/main for GeneratedSwingMain.class & default fallback
            val emptyBuild = File(tempDir, "empty-b").apply { mkdirs() }
            val emptyJar = File(tempDir, "empty.jar")
            expect(task.resolveEffectiveMainClass(emptyBuild, emptyJar)).toBe("com.nexustools.genericui.generated.GeneratedSwingMain")

            File(emptyBuild, "classes/kotlin/jvm/main/com/w14/scan/GeneratedSwingMain.class").apply {
                parentFile?.mkdirs()
                writeBytes(w14PkgClassBytes("com.w14.scan.GeneratedSwingMain"))
            }
            expect(task.resolveEffectiveMainClass(emptyBuild, emptyJar)).toBe("com.w14.scan.GeneratedSwingMain")

            // 3. buildFatSwingJar strips SIG-*, .SF, .DSA, .RSA, module-info, META-INF/versions/, merges services
            val inJar = File(tempDir, "in.jar")
            JarOutputStream(inJar.outputStream().buffered()).use { jos ->
                jos.putNextEntry(JarEntry("com/w14/App.class"))
                jos.write(w14PkgClassBytes("com.w14.App"))
                jos.closeEntry()
                jos.putNextEntry(JarEntry("META-INF/SIG-FOO.SF")); jos.write(byteArrayOf(1)); jos.closeEntry()
                jos.putNextEntry(JarEntry("META-INF/KEY.RSA")); jos.write(byteArrayOf(1)); jos.closeEntry()
                jos.putNextEntry(JarEntry("META-INF/KEY.DSA")); jos.write(byteArrayOf(1)); jos.closeEntry()
                jos.putNextEntry(JarEntry("META-INF/versions/11/V.class")); jos.write(byteArrayOf(1)); jos.closeEntry()
                jos.putNextEntry(JarEntry("module-info.class")); jos.write(byteArrayOf(1)); jos.closeEntry()
                jos.putNextEntry(JarEntry("META-INF/services/com.w14.Svc"))
                jos.write("com.w14.Impl\n#ignore\n".toByteArray())
                jos.closeEntry()
            }
            val extraFile = File(tempDir, "extra.dat").apply { writeBytes(byteArrayOf(7, 8)) }
            val outFat = File(tempDir, "out/fat.jar")
            task.buildFatSwingJar(
                inputJars = listOf(inJar, File(tempDir, "missing.jar")),
                mainClass = "com.w14.App",
                appTitle = "W14Title",
                appVersion = "1.0.0",
                outputJarFile = outFat,
                additionalEntries = mapOf("/META-INF/native/test.dat" to extraFile),
                gitHash = "beef123"
            )
            JarFile(outFat).use { jf ->
                expect(jf.manifest.mainAttributes.getValue("Implementation-Build")).toBe("beef123")
                expect(jf.getEntry("META-INF/SIG-FOO.SF") == null).toBe(true)
                expect(jf.getEntry("META-INF/native/test.dat") != null).toBe(true)
            }

            // verifySwingFatJar throws when requiredCustomClasses missing
            expect(
                w14PkgUnwrap {
                    task.verifySwingFatJar(outFat, "com.w14.App", requireGenericUiRuntimeClasses = false, requiredCustomClasses = listOf("com.w14.Missing"))
                } is GradleException
            ).toBe(true)

            // 4. resolveModuleJvmClassesJars & collectModuleJvmClassesJarsFromDir with duplicate output filename collision & resources
            File(modDir, "build/classes/kotlin/jvm/main/com/w14/Mod.class").apply {
                parentFile?.mkdirs()
                writeBytes(w14PkgClassBytes("com.w14.Mod"))
            }
            File(modDir, "src/commonMain/resources/mod.txt").apply { parentFile?.mkdirs(); writeText("mod") }
            File(modDir, "build/libs/mod-sources.jar").apply { parentFile?.mkdirs(); writeBytes(byteArrayOf(1)) }
            val modJarsDir = File(tempDir, "mod-jars").apply { mkdirs() }
            val firstPass = task.resolveModuleJvmClassesJars(listOf(":mod", ":", "  "), rootDir, modJarsDir)
            val secondPass = task.resolveModuleJvmClassesJars(listOf(":mod"), rootDir, modJarsDir)
            expect(firstPass.isNotEmpty() && secondPass.isNotEmpty()).toBe(true)
            expect(secondPass.first().name.contains("-1.jar")).toBe(true)

            // 5. collectBundledNativeEntries skipping bundle=false & malformed lines
            val natMf = File(appProj.layout.buildDirectory.asFile.get(), "intermediates/genericui_jni/host-bundle-manifest.txt").apply {
                parentFile?.mkdirs()
                writeText("badline\nlinux-x86_64\t${extraFile.absolutePath}\tfalse\nlinux-x86_64\t${extraFile.absolutePath}\ttrue\n")
            }
            expect(natMf.isFile).toBe(true)
            val entries = task.collectBundledNativeEntries(appProj.layout.buildDirectory.asFile.get(), rootDir)
            expect(entries.containsKey("META-INF/native/linux-x86_64/extra.dat")).toBe(true)
            expect(modProj.name).toBe("mod")
        } finally {
            tempDir.deleteRecursively()
        }
    }

    it("GenericUiDesktopResourceTask covers blank fallbacks, mac tile wrapping, autostart SPI entries, bonjour services, and Info.plist generation") {
        val tempDir = Files.createTempDirectory("w14_deskres_").toFile()
        try {
            val reg = GenericUiExtensionContributorRegistry
            reg.register(
                W14DeskAutostartContributor(
                    id = "w14-desk-autostart",
                    extensionModulePath = ":extensions:test:w14desk",
                    entries = listOf(
                        DesktopAutostartContribution(
                            identifier = "com.w14.helper",
                            displayName = "W14 Helper",
                            executableName = "w14-helper",
                            arguments = listOf("--daemon"),
                            runAtStartup = true,
                            macosHelperBundleSuffix = "Helper"
                        ),
                        DesktopAutostartContribution(
                            identifier = "com.w14.cli",
                            displayName = "W14 CLI",
                            executableName = "w14-cli",
                            arguments = emptyList(),
                            runAtStartup = false,
                            macosHelperBundleSuffix = null
                        )
                    )
                )
            )

            val projDir = File(tempDir, "proj").apply { mkdirs() }
            val proj = ProjectBuilder.builder().withProjectDir(projDir).withName("w14Desk").build()
            val task = proj.tasks.register("w14DeskTask", GenericUiDesktopResourceTask::class.java).get()
            val outDir = File(tempDir, "desk-out")

            task.projectRootPath.set(projDir.absolutePath)
            task.baseName.set("   ")
            task.appName.set("   ")
            task.appId.set("   ")
            task.appVersion.set("   ")
            task.vendor.set("   ")
            task.gitHash.set("c0ffee1")
            task.themeColor.set("#334455")
            task.embedWindowsResources.set(false)
            task.macMultipleInstancesProhibited.set(false)
            task.macHighResolutionCapable.set(false)
            task.macBonjourServices.set(listOf("_w14._tcp"))
            task.enabledExtensionModulePaths.set(listOf(":extensions:test:w14desk"))
            task.outputDirectory.set(outDir)
            task.generateDesktopResources()

            expect(File(outDir, "runtime-assets/macos-icon.png").isFile).toBe(true)
            val plist = File(outDir, "macos/Info.plist").readText()
            expect(plist.contains("NSLocalNetworkUsageDescription")).toBe(true)
            expect(plist.contains("_w14._tcp")).toBe(true)
            expect(plist.contains("GenericUIThemeColor")).toBe(true)
            expect(File(outDir, "windows/app_resources.rc").readText().contains("GitCommit")).toBe(true)
            expect(File(outDir, "linux/GenericUiApp.desktop").readText().contains("X-GenericUI-ThemeColor")).toBe(true)
            expect(File(outDir, "autostart/linux/com.w14.helper.desktop").readText().contains("--daemon")).toBe(true)
            expect(File(outDir, "autostart/macos/com.w14.helper.plist").readText().contains("GenericUiApp Helper.app")).toBe(true)
            expect(File(outDir, "autostart/macos/com.w14.cli.plist").readText().contains("<false/>")).toBe(true)
        } finally {
            GenericUiExtensionContributorRegistry.clearCustomContributors()
            tempDir.deleteRecursively()
        }
    }

    it("GenericUiResourceCompilerTask covers fonts, xmls, styles, values (integer/bool/dimen), dark/light themes, Apple fullBleed & AccentColor, and translateForAllBackends=false") {
        val tempDir = Files.createTempDirectory("w14_rescomp_").toFile()
        try {
            val projDir = File(tempDir, "proj").apply { mkdirs() }
            val proj = ProjectBuilder.builder().withProjectDir(projDir).withName("w14Res").build()
            val resDir = File(projDir, "src/commonMain/resources").apply { mkdirs() }

            File(resDir, "styles/app.scss").apply { parentFile?.mkdirs(); writeText("\$x: 1;\n") }
            File(resDir, "values/all_vals.xml").apply {
                parentFile?.mkdirs()
                writeText(
                    """
                    <resources>
                      <string name="app_name">W14 App</string>
                      <color name="theme_color">#ABC</color>
                      <color name="bad_hex">nothex</color>
                      <dimen name="pad">16dp</dimen>
                      <integer name="max_items">42</integer>
                      <bool name="flag_on">true</bool>
                    </resources>
                    """.trimIndent(),
                    Charsets.UTF_8
                )
            }
            File(resDir, "raw/config.json").apply { parentFile?.mkdirs(); writeText("{\"a\":1}") }
            File(resDir, "raw/config.txt").apply { parentFile?.mkdirs(); writeText("hello") }
            File(resDir, "fonts/inter.ttf").apply { parentFile?.mkdirs(); writeBytes(byteArrayOf(0, 1, 0, 0)) }
            File(resDir, "fonts/inter.woff2").apply { parentFile?.mkdirs(); writeBytes(byteArrayOf(0x77, 0x4F, 0x46, 0x32)) }
            File(resDir, "xml/network.xml").apply { parentFile?.mkdirs(); writeText("<network-security-config/>") }
            File(resDir, "cursors/hand.cur").apply {
                parentFile?.mkdirs()
                writeBytes(WindowsCurResourceGenerator.convertPngBytesToCurBytes(w14MakePng24(16, 16)))
            }
            File(resDir, "sub/unique_icon.png").apply { parentFile?.mkdirs(); writeBytes(w14MakePng24(16, 16)) }

            val ktOut = File(tempDir, "kt-out")
            val backendOut = File(tempDir, "backend-out")
            val task = proj.tasks.register("w14ResTask", GenericUiResourceCompilerTask::class.java).get().apply {
                resourcesEnabled.set(true)
                projectRootPath.set(projDir.absolutePath)
                resourcePackageName.set("  ")
                candidateSourceDirs.set(listOf("src/commonMain/resources"))
                translateForAllBackends.set(true)
                themeMode.set("dark")
                appleIconPath.set("src/commonMain/resources/sub/unique_icon.png")
                offlineMode.set(true)
                kotlinOutputDirectory.set(ktOut)
                backendOutputDirectory.set(backendOut)
            }
            task.compileResources()

            expect(File(backendOut, "android/res/values/integers.xml").readText().contains("42")).toBe(true)
            expect(File(backendOut, "android/res/values/bools.xml").readText().contains("true")).toBe(true)
            expect(File(backendOut, "android/res/values/dimens.xml").readText().contains("16dp")).toBe(true)
            expect(File(backendOut, "android/res/raw").listFiles()?.isNotEmpty() == true).toBe(true)
            expect(File(backendOut, "android/res/font").listFiles()?.isNotEmpty() == true).toBe(true)
            expect(File(backendOut, "android/res/xml").listFiles()?.isNotEmpty() == true).toBe(true)
            expect(File(backendOut, "ios/Assets.xcassets/AccentColor.colorset/Contents.json").isFile).toBe(true)
            expect(File(backendOut, "web/genericui-resource-vars.css").readText().contains("--rc-dimen-pad")).toBe(true)

            // translateForAllBackends = false & resourcesEnabled = false
            task.translateForAllBackends.set(false)
            task.themeMode.set("light")
            task.compileResources()
            expect(File(backendOut, "android").exists()).toBe(false)

            task.resourcesEnabled.set(false)
            task.compileResources()
            expect(ktOut.listFiles().orEmpty().isEmpty()).toBe(true)

            // Private helper coverage: sanitizeIdentifier & darkenAndroidHexColor
            val resCls = GenericUiResourceCompilerTask::class.java
            val sanM = resCls.getDeclaredMethod("sanitizeIdentifier", String::class.java).apply { isAccessible = true }
            expect(sanM.invoke(task, "   ")).toBe("")
            expect(sanM.invoke(task, "123_abc")).toBe("_123_abc")
            val darkM = resCls.getDeclaredMethod("darkenAndroidHexColor", String::class.java, Double::class.javaPrimitiveType)
                .apply { isAccessible = true }
            expect(darkM.invoke(task, "#ABC", 0.5).toString().startsWith("#")).toBe(true)
            expect(darkM.invoke(task, "#FF112233", 0.5).toString().startsWith("#")).toBe(true)
            expect(darkM.invoke(task, "#1234", 0.5)).toBe("#1234")
        } finally {
            tempDir.deleteRecursively()
        }
    }

    it("GenericUiWebDistributionTask covers development/default variant discovery, light/dark theme CSS, resource classification, and disabled manifest cleanup") {
        val tempDir = Files.createTempDirectory("w14_webdist_").toFile()
        try {
            val rootDir = File(tempDir, "proj").apply { mkdirs() }
            val buildDir = File(rootDir, "build").apply { mkdirs() }
            val outDir = File(tempDir, "web-dist").apply {
                mkdirs()
                File(this, "serviceworker.js").writeText("stale")
            }

            File(rootDir, "src/commonMain/resources/theme.scss").apply {
                parentFile?.mkdirs()
                writeText(".w14-theme { color: \$primary; }")
            }
            File(rootDir, "src/webMain/resources/images/pic.png").apply { parentFile?.mkdirs(); writeBytes(w14MakePng24(8, 8)) }
            File(rootDir, "src/webMain/resources/fonts/font.woff2").apply { parentFile?.mkdirs(); writeBytes(byteArrayOf(1, 2)) }
            File(rootDir, "src/webMain/resources/layout/main.xml").apply { parentFile?.mkdirs(); writeText("<div/>") }
            File(rootDir, "src/webMain/resources/menu/m.xml").apply { parentFile?.mkdirs(); writeText("<menu/>") }
            File(rootDir, "src/webMain/resources/values/v.xml").apply { parentFile?.mkdirs(); writeText("<resources/>") }
            File(rootDir, "src/webMain/resources/raw/shader.glsl").apply { parentFile?.mkdirs(); writeText("void main(){}") }
            File(rootDir, "src/webMain/resources/custom/data.bin").apply { parentFile?.mkdirs(); writeBytes(byteArrayOf(9)) }
            File(buildDir, "dist/js/developmentExecutable/W14Dev.js").apply {
                parentFile?.mkdirs()
                writeText("console.log('js-fallback');")
            }

            val proj = ProjectBuilder.builder().withProjectDir(rootDir).withName("w14Web").build()
            val task = proj.tasks.register("w14WebDist", GenericUiWebDistributionTask::class.java).get().apply {
                projectRootPath.set(rootDir.absolutePath)
                projectBuildPath.set(buildDir.absolutePath)
                baseName.set("W14Dev")
                appName.set("W14 Dev")
                appVersion.set("1.0.0")
                gitHash.set("abc999")
                themeColor.set("#225588")
                themeMode.set("dark")
                manifestEnabled.set(false)
                allowInstallAsWebApp.set(false)
                serviceWorkerEnabled.set(false)
                buildVariant.set("development")
                spiThemeScssChunks.set(listOf(".spi-rule { opacity: 1; }"))
                outputDirectory.set(outDir)
            }
            task.packageWebDistribution()

            expect(File(outDir, "serviceworker.js").exists()).toBe(false)
            expect(File(outDir, "js/W14Dev.js").isFile).toBe(true)
            expect(File(outDir, "gui/genericui-theme.css").readText().contains(".w14-theme")).toBe(true)
            val resJson = File(outDir, "resources.json").readText()
            expect(resJson.contains("images/pic")).toBe(true)
            expect(resJson.contains("fonts/font") && resJson.contains("\"type\": \"font\"")).toBe(true)
            expect(resJson.contains("layout/main")).toBe(true)
            expect(resJson.contains("menu/m")).toBe(true)
            expect(resJson.contains("values/v")).toBe(true)
            expect(resJson.contains("raw/shader")).toBe(true)
            expect(resJson.contains("custom/data")).toBe(true)
            expect(File(outDir, "index.html").readText().contains("genericui-git-commit")).toBe(true)

            // Exercise private helpers classifyResourceTypeAndName & inferResourceTypeFromExtension for remaining branches
            val webCls = GenericUiWebDistributionTask::class.java
            val classifyM = webCls.getDeclaredMethod("classifyResourceTypeAndName", String::class.java)
                .apply { isAccessible = true }
            expect((classifyM.invoke(task, "gui/ext/ui/webview/styles/w.css") as Pair<*, *>).first).toBe("styles")
            expect((classifyM.invoke(task, "gui/plain.woff2") as Pair<*, *>).first).toBe("font")
            expect((classifyM.invoke(task, "gui/icon.svg") as Pair<*, *>).first).toBe("drawable")
            expect((classifyM.invoke(task, "gui/cfg.xml") as Pair<*, *>).first).toBe("xml")
            expect((classifyM.invoke(task, "gui/mod.js") as Pair<*, *>).first).toBe("raw")
            expect((classifyM.invoke(task, "root.css") as Pair<*, *>).first).toBe("styles")
        } finally {
            tempDir.deleteRecursively()
        }
    }
}

private fun w14MakePng24(w: Int, h: Int): ByteArray {
    val img = java.awt.image.BufferedImage(w, h, java.awt.image.BufferedImage.TYPE_INT_ARGB)
    val baos = ByteArrayOutputStream()
    javax.imageio.ImageIO.write(img, "PNG", baos)
    return baos.toByteArray()
}
