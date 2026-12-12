package com.nexustools.genericui.plugin

import com.nexustools.genericui.plugin.packaging.config.GenericUiPackagingConfig
import com.nexustools.genericui.plugin.packaging.model.ReleaseArchiveEntry
import com.nexustools.genericui.plugin.packaging.model.ReleaseTargetPlatform
import com.nexustools.genericui.plugin.packaging.tasks.GenericUiStagingCollector
import com.nexustools.genericui.plugin.spi.ExtensionIncludedBuildJvmDependency
import com.nexustools.knode.jest.dsl.JestSuite
import com.nexustools.knode.jest.dsl.JestSuiteNode
import com.nexustools.knode.jest.dsl.expect
import com.nexustools.knode.jest.dsl.jestSuite
import org.gradle.api.GradleException
import org.gradle.testfixtures.ProjectBuilder
import java.io.ByteArrayOutputStream
import java.io.DataOutputStream
import java.io.File
import java.lang.reflect.InvocationTargetException
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.file.Files
import java.nio.file.Path
import java.util.jar.Attributes
import java.util.jar.JarEntry
import java.util.jar.JarFile
import java.util.jar.JarOutputStream
import java.util.jar.Manifest

private fun w13SwUnwrap(block: () -> Unit): Throwable? = try {
    block()
    null
} catch (ex: InvocationTargetException) {
    ex.targetException ?: ex
} catch (ex: Throwable) {
    ex
}

private fun w13SwClassBytes(fqcn: String): ByteArray {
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

private fun w13SwMinimalPeExe(): ByteArray {
    val buf = ByteArray(0x400)
    val bb = ByteBuffer.wrap(buf).order(ByteOrder.LITTLE_ENDIAN)
    buf[0] = 'M'.code.toByte(); buf[1] = 'Z'.code.toByte()
    bb.putInt(0x3C, 0x80)
    buf[0x80] = 'P'.code.toByte(); buf[0x81] = 'E'.code.toByte()
    bb.putShort(0x84, 0x8664.toShort())
    bb.putShort(0x86, 1)
    bb.putShort(0x94, 240)
    bb.putShort(0x96, 0x0022)
    val opt = 0x98
    bb.putShort(opt, 0x020B)
    bb.putInt(opt + 4, 0x200)
    bb.putInt(opt + 16, 0x1000)
    bb.putLong(opt + 24, 0x140000000L)
    bb.putInt(opt + 32, 0x1000)
    bb.putInt(opt + 36, 0x200)
    bb.putShort(opt + 40, 6)
    bb.putShort(opt + 48, 6)
    bb.putInt(opt + 56, 0x2000)
    bb.putInt(opt + 60, 0x200)
    bb.putShort(opt + 68, 3)
    bb.putInt(opt + 108, 16)
    val sec = opt + 240
    ".text".toByteArray(Charsets.US_ASCII).forEachIndexed { i, b -> buf[sec + i] = b }
    bb.putInt(sec + 8, 0x100)
    bb.putInt(sec + 12, 0x1000)
    bb.putInt(sec + 16, 0x200)
    bb.putInt(sec + 20, 0x200)
    bb.putInt(sec + 36, 0x60000020)
    return buf
}

@JestSuite
val wave13SwingJarResourcesSymlinkAndStagingSuite: JestSuiteNode = jestSuite(
    "Wave13 SwingJar, Resources, DesktopResources, WebDist, SymlinkCopy & Staging Coverage"
) {
    it("GenericUiSymlinkPreservingCopy covers same-path skip, dir-to-file replacement, broken/external symlinks, bottomUp walk, and mac code-sign targets") {
        val tempDir = Files.createTempDirectory("w13_sym_").toFile()
        try {
            val f1 = File(tempDir, "libfoo.so").apply { writeBytes(byteArrayOf(1, 2, 3)) }
            // Same source and destination -> early return
            GenericUiSymlinkPreservingCopy.copyRegularFileNoFollowDst(f1, f1, setExecutableOnBinaries = true)
            expect(f1.isFile).toBe(true)

            // Copy onto an existing directory at dst -> deletes directory and writes file
            val dstDirToOverwrite = File(tempDir, "dst-as-dir").apply {
                mkdirs()
                File(this, "nested.txt").writeText("old")
            }
            GenericUiSymlinkPreservingCopy.copyRegularFileNoFollowDst(f1, dstDirToOverwrite, setExecutableOnBinaries = true)
            expect(dstDirToOverwrite.isFile).toBe(true)

            // copyDirectoryContentsPreservingSymlinks when targetDir is a regular file -> replaces with dir
            val srcDir = File(tempDir, "src-dir").apply {
                mkdirs()
                File(this, "My.framework/My").apply { parentFile?.mkdirs(); writeBytes(byteArrayOf(1)) }
                File(this, "liba.dylib").writeBytes(byteArrayOf(2))
            }
            val targetAsFile = File(tempDir, "target-was-file").apply { writeText("old-file") }
            GenericUiSymlinkPreservingCopy.copyDirectoryContentsPreservingSymlinks(srcDir, targetAsFile)
            expect(targetAsFile.isDirectory).toBe(true)
            expect(File(targetAsFile, "liba.dylib").isFile).toBe(true)

            // collectMacCodeSignTargets
            val signTargets = GenericUiSymlinkPreservingCopy.collectMacCodeSignTargets(targetAsFile)
            expect(signTargets.first.any { it.name == "liba.dylib" }).toBe(true)
            expect(signTargets.second.any { it.name == "My.framework" }).toBe(true)

            // walkPathsNoFollow: non-existent root & bottomUp = true
            val visitedMissing = mutableListOf<Path>()
            GenericUiSymlinkPreservingCopy.walkPathsNoFollow(File(tempDir, "does-not-exist"), bottomUp = true) {
                visitedMissing.add(it)
            }
            expect(visitedMissing).toEqual(emptyList<Path>())

            val visitedBottomUp = mutableListOf<String>()
            GenericUiSymlinkPreservingCopy.walkPathsNoFollow(targetAsFile, bottomUp = true) {
                visitedBottomUp.add(it.fileName.toString())
            }
            expect(visitedBottomUp.last()).toBe("target-was-file")

            // Symlink creation / broken symlink / fallback copy action
            val symDir = File(tempDir, "sym-tests").apply { mkdirs() }
            val extTargetDir = File(tempDir, "ext-real-dir").apply {
                mkdirs()
                File(this, "inside.txt").writeText("hi")
            }
            val extLink = File(symDir, "ext-dir-link")
            val symSupported = try {
                Files.createSymbolicLink(extLink.toPath(), extTargetDir.toPath())
                true
            } catch (_: Throwable) {
                false
            }
            if (symSupported) {
                val outExt = File(tempDir, "out-ext-copy")
                GenericUiSymlinkPreservingCopy.copyEntryPreservingSymlinks(extLink, outExt, sourceRoot = symDir)
                expect(File(outExt, "inside.txt").readText()).toBe("hi")

                // Broken symlink -> toRealPath() catches cleanly and skips
                val brokenLink = File(symDir, "broken-link")
                Files.createSymbolicLink(brokenLink.toPath(), File(tempDir, "missing-target").toPath())
                val outBroken = File(tempDir, "out-broken")
                GenericUiSymlinkPreservingCopy.copyEntryPreservingSymlinks(brokenLink, outBroken, sourceRoot = symDir)
                expect(outBroken.exists()).toBe(false)
            }

            // copyResolvedTargetIfRegular via reflection
            val symCls = GenericUiSymlinkPreservingCopy::class.java
            val copyResolvedM = symCls.getDeclaredMethod(
                "copyResolvedTargetIfRegular",
                Path::class.java,
                File::class.java,
                Boolean::class.javaPrimitiveType
            ).apply { isAccessible = true }
            val dstFromResolved = File(tempDir, "resolved-copy.so")
            copyResolvedM.invoke(GenericUiSymlinkPreservingCopy, f1.toPath(), dstFromResolved, true)
            expect(dstFromResolved.isFile).toBe(true)
            copyResolvedM.invoke(GenericUiSymlinkPreservingCopy, File(tempDir, "missing-res").toPath(), File(tempDir, "no.so"), false)

            // createOrUpdateSymlinkOrFallback with non-existent parent & fallback lambda
            var fallbackRan = false
            GenericUiSymlinkPreservingCopy.createOrUpdateSymlinkOrFallback(
                dstLink = File(tempDir, "fb/link"),
                targetPath = Path.of("rel-target")
            ) {
                fallbackRan = true
            }
            // Note: fallbackRan is true if symlinks disabled, false if created; either way call completes cleanly
            expect(fallbackRan || Files.isSymbolicLink(File(tempDir, "fb/link").toPath())).toBe(true)
        } finally {
            tempDir.deleteRecursively()
        }
    }

    it("GenericUiStagingCollector covers resolveAppMetadata fallbacks, MACOS wrapping, WINDOWS PE icon override, and isKnownExecutableOrSharedLib") {
        val tempDir = Files.createTempDirectory("w13_stage_").toFile()
        try {
            val projDir = File(tempDir, "proj").apply { mkdirs() }
            val icoFile = File(projDir, "app.ico").apply {
                writeBytes(GenericUiDefaultIconProvider.loadDefaultIconIcoBytes(null))
            }
            val proj = ProjectBuilder.builder().withProjectDir(projDir).withName("w13StageApp").build()
            proj.group = "com.w13.grp"
            proj.version = "unspecified"
            val ext = GenericUiExtension().apply {
                application.baseName = "W13Exec"
                application.desktop.linuxCategories = "  "
                application.desktop.macCategory = ""
                application.desktop.macMinimumSystemVersion = ""
                application.desktop.icon = "app.ico"
                application.desktop.windowsIcon = icoFile.absolutePath
            }
            val meta = GenericUiStagingCollector.resolveAppMetadata(proj, ext)
            expect(meta.appId).toBe("com.w13.grp.w13exec")
            expect(meta.version).toBe("1.0.0")
            expect(meta.vendor).toBe("NexusTools")
            expect(meta.license).toBe("Proprietary")
            expect(meta.linuxCategories).toEqual(listOf("Utility"))

            // Non-existent distDir returns empty list
            val pkgCfg = GenericUiPackagingConfig()
            expect(
                GenericUiStagingCollector.collectStagedEntries(
                    File(tempDir, "no-dist"),
                    ReleaseTargetPlatform.LINUX_GTK,
                    meta,
                    pkgCfg
                )
            ).toEqual(emptyList<ReleaseArchiveEntry>())

            // MACOS standalone wrap (includes Contents/Info.plist and regular app binary)
            val macDist = File(tempDir, "mac-dist").apply {
                mkdirs()
                File(this, "W13Exec").writeBytes(byteArrayOf(0xCF.toByte(), 0xFA.toByte(), 0xED.toByte(), 0xFE.toByte()))
                File(this, "Contents/Resources/data.txt").apply { parentFile?.mkdirs(); writeText("res") }
            }
            val macEntries = GenericUiStagingCollector.collectStagedEntries(
                macDist,
                ReleaseTargetPlatform.MACOS,
                meta,
                pkgCfg
            )
            expect(macEntries.any { it.normalizedPath == "W13Exec.app/Contents/MacOS/W13Exec" }).toBe(true)
            expect(macEntries.any { it.normalizedPath == "W13Exec.app/Contents/Resources/data.txt" }).toBe(true)

            // WINDOWS PE patching with packaging.windows.icon override
            val winDist = File(tempDir, "win-dist").apply {
                mkdirs()
                File(this, "other.exe").writeBytes(w13SwMinimalPeExe())
            }
            pkgCfg.windows.patchPeResources = true
            pkgCfg.windows.icon = "app.ico"
            val winEntries = GenericUiStagingCollector.collectStagedEntries(
                winDist,
                ReleaseTargetPlatform.WINDOWS,
                meta,
                pkgCfg,
                secondaryExecutableNames = setOf("helper"),
                secondaryExecutableSuffixes = setOf("-worker")
            )
            expect(winEntries.size).toBe(1)

            // Direct reflection coverage of isKnownExecutableOrSharedLib and isBinaryHeader
            val collectorCls = GenericUiStagingCollector::class.java
            val isKnownM = collectorCls.getDeclaredMethod(
                "isKnownExecutableOrSharedLib",
                String::class.java,
                String::class.java,
                ByteArray::class.java,
                Set::class.java,
                Set::class.java
            ).apply { isAccessible = true }
            expect(isKnownM.invoke(GenericUiStagingCollector, "a.exe", "a.exe", ByteArray(0), emptySet<String>(), emptySet<String>())).toBe(true)
            expect(isKnownM.invoke(GenericUiStagingCollector, "a.sh", "a.sh", ByteArray(0), emptySet<String>(), emptySet<String>())).toBe(true)
            expect(isKnownM.invoke(GenericUiStagingCollector, "a.kexe", "a.kexe", ByteArray(0), emptySet<String>(), emptySet<String>())).toBe(true)
            expect(isKnownM.invoke(GenericUiStagingCollector, "a.so", "a.so", ByteArray(0), emptySet<String>(), emptySet<String>())).toBe(true)
            expect(isKnownM.invoke(GenericUiStagingCollector, "a.so.1", "a.so.1", ByteArray(0), emptySet<String>(), emptySet<String>())).toBe(true)
            expect(isKnownM.invoke(GenericUiStagingCollector, "a.dylib", "a.dylib", ByteArray(0), emptySet<String>(), emptySet<String>())).toBe(true)
            expect(isKnownM.invoke(GenericUiStagingCollector, "app-worker", "app-worker", ByteArray(0), emptySet<String>(), setOf("-worker"))).toBe(true)
            expect(isKnownM.invoke(GenericUiStagingCollector, "myhelper", "myhelper", ByteArray(0), setOf("helper"), emptySet<String>())).toBe(true)
            expect(isKnownM.invoke(GenericUiStagingCollector, "App.app/Contents/Helpers/h", "h", ByteArray(0), emptySet<String>(), emptySet<String>())).toBe(true)
            expect(isKnownM.invoke(GenericUiStagingCollector, "App.app/Contents/MacOS/m", "m", ByteArray(0), emptySet<String>(), emptySet<String>())).toBe(true)
            expect(isKnownM.invoke(GenericUiStagingCollector, "bin", "bin", "#!/bin/sh\n".toByteArray(), emptySet<String>(), emptySet<String>())).toBe(true)
            expect(isKnownM.invoke(GenericUiStagingCollector, "plain.txt", "plain.txt", "hello".toByteArray(), emptySet<String>(), emptySet<String>())).toBe(false)
        } finally {
            tempDir.deleteRecursively()
        }
    }

    it("GenericUiPackageSwingJarTask covers full packageSwingJar, build/libs fallback, includedBuild JVM jars, native bundling, and verifySwingFatJar errors") {
        val tempDir = Files.createTempDirectory("w13_swing_").toFile()
        try {
            val rootDir = File(tempDir, "root").apply { mkdirs() }
            val projDir = File(rootDir, "app").apply { mkdirs() }
            val extBuildDir = File(tempDir, "ext-build").apply {
                File(this, "submod/build.gradle.kts").apply { parentFile?.mkdirs(); writeText("//") }
                val subCls = File(this, "submod/build/classes/kotlin/jvm/main/com/w13/ext").apply { mkdirs() }
                File(subCls, "ExtClass.class").writeBytes(w13SwClassBytes("com.w13.ext.ExtClass"))
                File(this, "submod/src/commonMain/resources/ext.txt").apply { parentFile?.mkdirs(); writeText("ext") }
            }

            val proj = ProjectBuilder.builder().withProjectDir(projDir).withName("w13SwingApp").build()
            val buildDir = proj.layout.buildDirectory.asFile.get()

            // Create app classes + required Swing runtime classes + kotlin.Unit inside runtime jar
            val appClsDir = File(buildDir, "classes/kotlin/jvm/main/com/w13/app").apply { mkdirs() }
            File(appClsDir, "GeneratedSwingMain.class").writeBytes(w13SwClassBytes("com.w13.app.GeneratedSwingMain"))
            File(buildDir, "generated/genericui/resources/backends/web/assets/skip.txt").apply { parentFile?.mkdirs(); writeText("skip") }
            File(buildDir, "generated/genericui/resources/backends/web/app.css").apply { parentFile?.mkdirs(); writeText("body{}") }
            File(buildDir, "processedResources/jvm/main/hello.txt").apply { parentFile?.mkdirs(); writeText("hello") }

            val rtJar = File(tempDir, "swing-rt.jar")
            JarOutputStream(rtJar.outputStream().buffered()).use { jos ->
                val required = listOf(
                    "com.nexustools.genericui.swing.SwingLauncher",
                    "com.nexustools.genericui.swing.SwingNativeFactory",
                    "com.nexustools.genericui.swing.SwingApplicationImpl",
                    "com.nexustools.genericui.swing.SwingWindowImpl",
                    "com.nexustools.genericui.core.GenericUI",
                    "com.nexustools.genericui.component.fragment.Fragment",
                    "kotlin.Unit"
                )
                for (fqcn in required) {
                    jos.putNextEntry(JarEntry(fqcn.replace('.', '/') + ".class"))
                    jos.write(w13SwClassBytes(fqcn))
                    jos.closeEntry()
                }
                jos.putNextEntry(JarEntry("META-INF/services/com.w13.SwSvc"))
                jos.write("com.w13.SwSvcImpl\n#ignored\n".toByteArray())
                jos.closeEntry()
                jos.putNextEntry(JarEntry("META-INF/DUMMY.SF"))
                jos.write("sig".toByteArray())
                jos.closeEntry()
                jos.putNextEntry(JarEntry("module-info.class"))
                jos.write(byteArrayOf(1, 2))
                jos.closeEntry()
            }
            proj.configurations.maybeCreate("jvmRuntimeClasspath")
            proj.dependencies.add("jvmRuntimeClasspath", proj.files(rtJar))

            val nativeManifest = File(tempDir, "native-manifest.txt")
            val nativeLibFile = File(tempDir, "libw13.so").apply { writeBytes(byteArrayOf(0x7F, 0x45, 0x4C, 0x46)) }
            nativeManifest.writeText("linux-x86_64\t${nativeLibFile.absolutePath}\ttrue\n")
            val jniDir = File(projDir, "jni-extra").apply {
                File(this, "windows-x86_64/w13.dll").apply { parentFile?.mkdirs(); writeBytes(byteArrayOf(0x4D, 0x5A)) }
            }

            val outDir = File(tempDir, "swing-dist").apply {
                mkdirs()
                File(this, "stale.jar").writeBytes(byteArrayOf(1))
                File(this, "stale-dir/old.txt").apply { parentFile?.mkdirs(); writeText("old") }
            }
            val includedSpec = ExtensionIncludedBuildJvmDependency(
                buildName = "ext-build",
                mavenGroup = "com.w13.ext",
                modulePaths = listOf(":submod"),
                requiredClasses = listOf("com.w13.ext.ExtClass")
            ).toJsonString()

            val task = proj.tasks.register("w13PkgSwing", GenericUiPackageSwingJarTask::class.java).get().apply {
                swingEnabled.set(true)
                projectRootPath.set(rootDir.absolutePath)
                buildVariant.set("development")
                baseName.set("W13Swing")
                appName.set("W13 Swing")
                appVersion.set("1.0.0")
                gitHash.set("abc1234")
                generatedLauncherPackage.set("com.w13.app")
                includedBuildRootPaths.set(listOf(extBuildDir.absolutePath))
                includedBuildJvmDependencySpecs.set(listOf(includedSpec))
                requiredSwingRuntimeClasses.set(listOf("com.w13.app.GeneratedSwingMain"))
                bundledNativeLibrariesManifest.set(nativeManifest)
                jniLibsDirectories.set(listOf(jniDir.absolutePath))
                outputDirectory.set(outDir)
            }
            task.packageSwingJar()

            val fatJar = File(outDir, "W13Swing-development.jar")
            expect(fatJar.isFile).toBe(true)
            expect(File(outDir, "stale.jar").exists()).toBe(false)
            JarFile(fatJar).use { jf ->
                expect(jf.getEntry("com/w13/ext/ExtClass.class") != null).toBe(true)
                expect(jf.getEntry("META-INF/native/linux-x86_64/libw13.so") != null).toBe(true)
                expect(jf.getEntry("META-INF/native/windows-x86_64/w13.dll") != null).toBe(true)
                expect(jf.getEntry("META-INF/services/com.w13.SwSvc") != null).toBe(true)
                expect(jf.getEntry("hello.txt") != null).toBe(true)
                expect(jf.getEntry("assets/skip.txt") == null).toBe(true)
            }

            // Test build/libs fallback when no classes/ dirs exist & error when no classes found
            val fbProjDir = File(tempDir, "fb-app").apply { mkdirs() }
            val fbProj = ProjectBuilder.builder().withProjectDir(fbProjDir).withName("w13Fb").build()
            val fbTask = fbProj.tasks.register("w13FbSwing", GenericUiPackageSwingJarTask::class.java).get()
            val fbBuildDir = fbProj.layout.buildDirectory.asFile.get()
            val libsJar = File(fbBuildDir, "libs/fb-jvm.jar").apply {
                parentFile?.mkdirs()
                JarOutputStream(outputStream().buffered()).use { jos ->
                    jos.putNextEntry(JarEntry("com/w13/fb/Main.class"))
                    jos.write(w13SwClassBytes("com.w13.fb.Main"))
                    jos.closeEntry()
                }
            }
            File(fbBuildDir, "libs/fb-sources.jar").writeBytes(byteArrayOf(1, 2, 3))
            File(fbBuildDir, "libs/fb-corrupt.jar").writeBytes(byteArrayOf(1, 2, 3))
            val swingCls = GenericUiPackageSwingJarTask::class.java
            val collectAppM = swingCls.getDeclaredMethod(
                "collectAppJvmClassesAndResourcesJar",
                File::class.java,
                File::class.java,
                File::class.java
            ).apply { isAccessible = true }
            val fbOutJar = collectAppM.invoke(fbTask, fbBuildDir, fbProjDir, File(tempDir, "fb-work").apply { mkdirs() }) as File
            expect(fbOutJar.isFile).toBe(true)

            // Empty classes -> throws GradleException
            libsJar.delete()
            val emptyErr = w13SwUnwrap {
                collectAppM.invoke(fbTask, fbBuildDir, fbProjDir, File(tempDir, "fb-work2").apply { mkdirs() })
            }
            expect(emptyErr is GradleException).toBe(true)

            // verifySwingFatJar error paths (missing jar, wrong Main-Class, missing class)
            val missingErr = w13SwUnwrap {
                fbTask.verifySwingFatJar(File(tempDir, "nope.jar"), "com.w13.Main", false)
            }
            expect(missingErr is GradleException).toBe(true)

            val wrongMainJar = File(tempDir, "wrong-main.jar").apply {
                val mf = Manifest().apply {
                    mainAttributes[Attributes.Name.MANIFEST_VERSION] = "1.0"
                    mainAttributes[Attributes.Name.MAIN_CLASS] = "com.w13.Other"
                }
                JarOutputStream(outputStream().buffered(), mf).use { jos ->
                    jos.putNextEntry(JarEntry("com/w13/Other.class"))
                    jos.write(w13SwClassBytes("com.w13.Other"))
                    jos.closeEntry()
                }
            }
            val wrongMainErr = w13SwUnwrap {
                fbTask.verifySwingFatJar(wrongMainJar, "com.w13.Expected", false)
            }
            expect(wrongMainErr is GradleException).toBe(true)
        } finally {
            tempDir.deleteRecursively()
        }
    }

    it("GenericUiDesktopResourceTask covers explicit mac/apple icons, tray icons, bundledResourcePaths, linux .ico conversion, and version/windres helpers") {
        val tempDir = Files.createTempDirectory("w13_deskres_").toFile()
        try {
            val projDir = File(tempDir, "proj").apply { mkdirs() }
            val proj = ProjectBuilder.builder().withProjectDir(projDir).withName("w13DeskRes").build()
            val svgIcon = File(projDir, "custom.svg").apply {
                writeText("""<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 24 24"><rect width="24" height="24" fill="#123456"/></svg>""")
            }
            val icoIcon = File(projDir, "linux.ico").apply {
                writeBytes(GenericUiDefaultIconProvider.loadDefaultIconIcoBytes(null))
            }
            val extraAsset = File(projDir, "assets/extra.txt").apply {
                parentFile?.mkdirs()
                writeText("extra")
            }
            expect(extraAsset.isFile).toBe(true)

            val outDir = File(tempDir, "desk-out")
            val task = proj.tasks.register("w13DeskResTask", GenericUiDesktopResourceTask::class.java).get().apply {
                projectRootPath.set(projDir.absolutePath)
                baseName.set("W13Desk")
                appName.set("W13 Desk")
                appId.set("com.w13.desk")
                appVersion.set("v1.2.3-rc1+99")
                vendor.set("NexusTools")
                embedWindowsResources.set(false)
                macMinimumSystemVersion.set("12.0")
                macCategory.set("public.app-category.developer-tools")
                macHighResolutionCapable.set(true)
                macIconPath.set("custom.svg")
                macAppleIconExplicitlyProvided.set(true)
                macosTrayIconPath.set("custom.svg")
                trayIconOptionKeys.set(listOf("trayIcon"))
                extensionOptions.set(mapOf("trayIcon" to "custom.svg"))
                linuxIconPath.set("linux.ico")
                linuxCategories.set("Development;Utility")
                linuxTerminal.set(false)
                customResourceEntries.set(mapOf("k1" to "v1"))
                bundledResourcePaths.set(listOf("assets/extra.txt"))
                outputDirectory.set(outDir)
            }
            task.generateDesktopResources()

            expect(File(outDir, "macos/tray_icon.svg").isFile).toBe(true)
            expect(File(outDir, "macos/macos_tray_icon.svg").isFile).toBe(true)
            expect(File(outDir, "runtime-assets/extra.txt").readText()).toBe("extra")
            expect(File(outDir, "windows/app_resources.rc").isFile).toBe(true)

            val deskCls = GenericUiDesktopResourceTask::class.java
            val parseVerM = deskCls.getDeclaredMethod("parseFourPartVersion", String::class.java).apply { isAccessible = true }
            expect(parseVerM.invoke(task, "v1.2.3-rc1+99") as List<*>).toEqual(listOf(1, 2, 3, 0))

            GenericUiDesktopResourceTask.findClangPreprocessorExecutable()
            GenericUiDesktopResourceTask.findWindresExecutable()
        } finally {
            tempDir.deleteRecursively()
        }
    }

    it("GenericUiResourceCompilerTask covers raster fallback drawables, density qualifiers, Android theme XML, escaping, and entry helpers") {
        val tempDir = Files.createTempDirectory("w13_rescomp_").toFile()
        try {
            val projDir = File(tempDir, "proj").apply { mkdirs() }
            val proj = ProjectBuilder.builder().withProjectDir(projDir).withName("w13ResComp").build()
            val resDir = File(projDir, "src/commonMain/resources").apply { mkdirs() }

            // Empty SVG (no vector content) triggers emitRasterFallbackDrawables in both explicit-density and multi-density modes!
            File(resDir, "drawable-xhdpi/empty_explicit.svg").apply {
                parentFile?.mkdirs()
                writeText("""<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 240 120"><defs/></svg>""")
            }
            File(resDir, "drawable-anydpi-v26/empty_multi.svg").apply {
                parentFile?.mkdirs()
                writeText("""<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 48 48"><defs/></svg>""")
            }
            File(resDir, "mipmap-hdpi/mip_icon.svg").apply {
                parentFile?.mkdirs()
                writeText("""<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 24 24"><rect width="24" height="24" fill="#112233"/></svg>""")
            }
            File(resDir, "values/strings.xml").apply {
                parentFile?.mkdirs()
                writeText("""<resources><string name="hello">Line1\nLine2\t\${'$'}X"Q"</string></resources>""")
            }
            File(resDir, "raw/blob.bin").apply {
                parentFile?.mkdirs()
                writeBytes(byteArrayOf(1, 2, 3, 4))
            }

            val ktOut = File(tempDir, "kt-out")
            val backendOut = File(tempDir, "backend-out")
            val task = proj.tasks.register("w13ResCompTask", GenericUiResourceCompilerTask::class.java).get().apply {
                resourcesEnabled.set(true)
                projectRootPath.set(projDir.absolutePath)
                resourcePackageName.set("com.w13.res")
                candidateSourceDirs.set(listOf("src/commonMain/resources"))
                translateForAllBackends.set(true)
                themeColor.set("#336699")
                themeMode.set("auto")
                lightThemeColors.set(mapOf(GenericUiThemeConfig.KEY_PRIMARY to "#112233"))
                darkThemeColors.set(mapOf(GenericUiThemeConfig.KEY_PRIMARY to "#AABBCC"))
                appName.set("W13Res")
                offlineMode.set(true)
                kotlinOutputDirectory.set(ktOut)
                backendOutputDirectory.set(backendOut)
            }
            task.compileResources()

            expect(File(backendOut, "android/res/drawable-xhdpi/app_drawable_xhdpi_empty_explicit.png").isFile).toBe(true)
            expect(File(backendOut, "android/res/drawable-xxhdpi-v26/app_drawable_anydpi_v26_empty_multi.png").isFile).toBe(true)
            expect(File(backendOut, "android/res/mipmap-hdpi/app_mipmap_hdpi_mip_icon.xml").isFile).toBe(true)
            expect(File(backendOut, "android/res/values/colors.xml").isFile).toBe(true)

            val resCls = GenericUiResourceCompilerTask::class.java
            val escapeM = resCls.getDeclaredMethod("escapeKotlinString", String::class.java).apply { isAccessible = true }
            val escaped = escapeM.invoke(task, "a\nb\rc\td\"e\\f\$g") as String
            expect(escaped).toBe("\"a\\nb\\rc\\td\\\"e\\\\f\\\$g\"")

            val canonicalM = resCls.getDeclaredMethod("canonicalAppPath", String::class.java).apply { isAccessible = true }
            expect(canonicalM.invoke(task, "app/drawable/ic.svg")).toBe("app/drawable/ic.svg")
            expect(canonicalM.invoke(task, "drawable/ic.svg")).toBe("app/drawable/ic.svg")
        } finally {
            tempDir.deleteRecursively()
        }
    }

    it("GenericUiWebDistributionTask covers PWA installable manifest, test scripts, service worker plugins/binaries/offline URLs, and app stylesheets") {
        val tempDir = Files.createTempDirectory("w13_webdist_").toFile()
        try {
            val rootDir = File(tempDir, "proj").apply { mkdirs() }
            val buildDir = File(rootDir, "build").apply { mkdirs() }
            val outDir = File(tempDir, "web-dist")

            File(rootDir, "src/webMain/resources/styles/app.scss").apply { parentFile?.mkdirs(); writeText("\$a: 1;") }
            File(rootDir, "src/webMain/resources/manifest-icon.png").apply {
                parentFile?.mkdirs()
                writeBytes(GenericUiDefaultIconProvider.loadDefaultIconPngBytes(null))
            }
            File(rootDir, "sw-root-plugin.js").writeText("self.__rootSw=true;")
            File(buildDir, "sw-build-plugin.js").apply { parentFile?.mkdirs(); writeText("self.__buildSw=true;") }
            File(buildDir, "generated/genericui/web-css/styles/app.css").apply { parentFile?.mkdirs(); writeText("body{color:red;}") }
            File(buildDir, "dist/wasmJs/productionExecutable/W13Web.wasm").apply { parentFile?.mkdirs(); writeBytes(byteArrayOf(0, 0x61, 0x73, 0x6D)) }
            File(buildDir, "dist/wasmJs/productionExecutable/W13Web.js").writeText("fetch(\"W13Web.wasm\");")
            File(buildDir, "dist/wasmJs/productionExecutable/worker.sw.wasm").writeBytes(byteArrayOf(0, 0x61, 0x73, 0x6D))
            File(buildDir, "dist/wasmJs/productionExecutable/worker.sw.js").writeText("fetch(\"worker.sw.wasm\");")
            val testJsDir = File(buildDir, "compileSync/js/test/developmentExecutable/kotlin").apply {
                mkdirs()
                File(this, "suite-test.js").writeText("console.log('test');")
            }

            val proj = ProjectBuilder.builder().withProjectDir(rootDir).withName("w13Web").build()
            val task = proj.tasks.register("w13WebDist", GenericUiWebDistributionTask::class.java).get().apply {
                projectRootPath.set(rootDir.absolutePath)
                projectBuildPath.set(buildDir.absolutePath)
                baseName.set("W13Web")
                appName.set("W13 Web App")
                appVersion.set("1.0.0")
                appDescription.set("Web desc")
                themeColor.set("#123456")
                themeMode.set("auto")
                lightThemeColors.set(mapOf("primary" to "#123456"))
                darkThemeColors.set(mapOf("primary" to "#654321"))
                hasCustomThemeOverrides.set(true)
                globalStyleSheet.set("styles/app.scss")
                manifestEnabled.set(true)
                allowInstallAsWebApp.set(true)
                manifestFileName.set("manifest.webmanifest")
                manifestId.set("/w13")
                manifestDisplayOverride.set(listOf("window-controls-overlay"))
                manifestCategories.set(listOf("utilities"))
                manifestIcons.set(listOf(GenericUiWebManifestIconSpec("src/webMain/resources/manifest-icon.png", "192x192", "image/png")))
                manifestShortcuts.set(listOf(GenericUiWebManifestShortcutSpec("Home", "Home", "Open Home", "./home")))
                buildVariant.set("production")
                includeTestScripts.set(true)
                jsTestOutputDirs.from(testJsDir)
                serviceWorkerEnabled.set(true)
                serviceWorkerInlinePlugins.set(mapOf("gui/inline-sw.js" to "self.__inline=true;"))
                serviceWorkerPluginPaths.set(listOf("sw-root-plugin.js", "sw-build-plugin.js", "remote/custom-sw.js"))
                serviceWorkerBinaryBaseNames.set(listOf("worker"))
                serviceWorkerOfflineUrls.set(listOf("https://cdn.example.com/font.woff2", "./offline-extra.txt"))
                outputDirectory.set(outDir)
            }
            task.packageWebDistribution()

            expect(File(outDir, "manifest.webmanifest").isFile).toBe(true)
            expect(File(outDir, "index.html").readText().contains("apple-mobile-web-app-capable")).toBe(true)
            expect(File(outDir, "web-test-harness.js").isFile).toBe(true)
            expect(File(outDir, "worker.sw.wasm").isFile).toBe(true)
            expect(File(outDir, "worker.sw.js").isFile).toBe(true)
            expect(File(outDir, "gui/inline-sw.js").isFile).toBe(true)
            expect(File(outDir, "gui/sw-plugins/sw-root-plugin.js").isFile).toBe(true)
            expect(File(outDir, "app/styles/app.css").isFile).toBe(true)
        } finally {
            tempDir.deleteRecursively()
        }
    }
}
