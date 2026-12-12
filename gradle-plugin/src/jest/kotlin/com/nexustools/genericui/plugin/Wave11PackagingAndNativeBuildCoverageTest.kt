package com.nexustools.genericui.plugin

import com.nexustools.genericui.plugin.nativebuild.GenericUiArchiveExtractor
import com.nexustools.genericui.plugin.nativebuild.GenericUiCompileJniTask
import com.nexustools.genericui.plugin.nativebuild.GenericUiJniCmakeSpec
import com.nexustools.genericui.plugin.nativebuild.GenericUiNativeBuildResolver
import com.nexustools.genericui.plugin.packaging.codecs.DmgSplashImageRenderer
import com.nexustools.genericui.plugin.packaging.codecs.PosixTarArchiveCodec
import com.nexustools.genericui.plugin.packaging.codecs.PosixZipArchiveReader
import com.nexustools.genericui.plugin.packaging.codecs.PosixZipArchiveWriter
import com.nexustools.genericui.plugin.packaging.config.GenericUiPackagingConfig
import com.nexustools.genericui.plugin.packaging.config.MacDmgConfig
import com.nexustools.genericui.plugin.packaging.model.ReleaseAppMetadata
import com.nexustools.genericui.plugin.packaging.model.ReleaseArchiveEntry
import com.nexustools.genericui.plugin.packaging.model.ReleasePackageFormat
import com.nexustools.genericui.plugin.packaging.model.ReleaseTargetPlatform
import com.nexustools.genericui.plugin.packaging.tasks.GenericUiPackageReleaseTask
import com.nexustools.genericui.plugin.packaging.tasks.GenericUiStagingCollector
import com.nexustools.knode.jest.dsl.JestSuite
import com.nexustools.knode.jest.dsl.JestSuiteNode
import com.nexustools.knode.jest.dsl.expect
import com.nexustools.knode.jest.dsl.jestSuite
import org.gradle.api.GradleException
import org.gradle.api.tasks.JavaExec
import org.gradle.api.tasks.testing.Test as GradleTestTask
import org.gradle.testfixtures.ProjectBuilder
import java.awt.image.BufferedImage
import java.io.ByteArrayOutputStream
import java.io.File
import java.lang.reflect.InvocationTargetException
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.file.Files
import java.nio.file.Paths
import java.util.zip.GZIPOutputStream
import javax.imageio.ImageIO

private fun wave11PkgUnwrap(block: () -> Unit): Throwable? = try {
    block()
    null
} catch (ex: InvocationTargetException) {
    ex.targetException ?: ex
} catch (ex: Throwable) {
    ex
}

private fun wave11CreateTarHeader(
    name: String,
    size: Long,
    typeFlag: Char,
    linkName: String = "",
    mode: Int = 0b110_100_100
): ByteArray {
    val header = ByteArray(512)
    name.toByteArray(Charsets.UTF_8).copyInto(header, 0)
    (mode.toString(8).padStart(7, '0') + "\u0000").toByteArray(Charsets.US_ASCII).copyInto(header, 100)
    "0000000\u0000".toByteArray(Charsets.US_ASCII).copyInto(header, 108)
    "0000000\u0000".toByteArray(Charsets.US_ASCII).copyInto(header, 116)
    (size.toString(8).padStart(11, '0') + "\u0000").toByteArray(Charsets.US_ASCII).copyInto(header, 124)
    "00000000000\u0000".toByteArray(Charsets.US_ASCII).copyInto(header, 136)
    "        ".toByteArray(Charsets.US_ASCII).copyInto(header, 148)
    header[156] = typeFlag.code.toByte()
    linkName.toByteArray(Charsets.UTF_8).copyInto(header, 157)
    "ustar\u0000".toByteArray(Charsets.US_ASCII).copyInto(header, 257)
    "00".toByteArray(Charsets.US_ASCII).copyInto(header, 263)
    var sum = 0
    for (b in header) sum += (b.toInt() and 0xFF)
    (sum.toString(8).padStart(6, '0') + "\u0000 ").toByteArray(Charsets.US_ASCII).copyInto(header, 148)
    return header
}

private fun wave11Pad512(data: ByteArray): ByteArray {
    val rem = data.size % 512
    return if (rem == 0) data else data + ByteArray(512 - rem)
}

@JestSuite
val wave11PackagingAndNativeBuildSuite: JestSuiteNode = jestSuite("Wave11 Packaging Codecs, Release Task & NativeBuild Coverage") {

    it("PosixZipArchiveWriter, PosixZipArchiveReader, PosixTarArchiveCodec, and DmgSplashImageRenderer cover directory/symlink/longlink/PAX/custom-splash branches", timeoutMs = 60_000L) {
        val tempDir = Files.createTempDirectory("wave11_codecs_").toFile()
        try {
            // 1) PosixZipArchiveWriter.addDirectory + addEntries + executable headers + directory without trailing slash
            val srcRoot = File(tempDir, "zip-src").apply { mkdirs() }
            File(srcRoot, "sub").mkdirs()
            File(srcRoot, "sub/app.exe").writeBytes(byteArrayOf('M'.code.toByte(), 'Z'.code.toByte(), 0, 0))
            File(srcRoot, "sub/run.sh").writeBytes("#!/bin/sh\necho ok\n".toByteArray(Charsets.UTF_8))
            File(srcRoot, "sub/libfoo.so.1").writeBytes(byteArrayOf(0x7F.toByte(), 'E'.code.toByte(), 'L'.code.toByte(), 'F'.code.toByte()))
            val machOBytes = ByteBuffer.allocate(4).order(ByteOrder.LITTLE_ENDIAN).putInt(0xFEEDFACF.toInt()).array()
            File(srcRoot, "sub/libbar.dylib").writeBytes(machOBytes)
            File(srcRoot, "sub/notes.txt").writeText("hello zip", Charsets.UTF_8)
            try {
                Files.createSymbolicLink(File(srcRoot, "sub/link.txt").toPath(), Paths.get("notes.txt"))
            } catch (_: Throwable) {
                // Symlink creation may require privilege on some Windows setups.
            }

            val writer = PosixZipArchiveWriter()
            writer.addDirectory(File(tempDir, "does-not-exist"), "")
            writer.addDirectory(srcRoot, "topdir")
            writer.addEntries(
                listOf(
                    ReleaseArchiveEntry("topdir/extra_dir", isDirectory = true, posixMode = ReleaseArchiveEntry.MODE_DIR),
                    ReleaseArchiveEntry("topdir/plain_mode.bin", data = byteArrayOf(1, 2, 3), posixMode = 0b110_100_100)
                )
            )
            val zipOut = File(tempDir, "out/archive.zip")
            writer.writeToFile(zipOut)
            val zipBytes = zipOut.readBytes()

            // PosixZipArchiveReader.extractToDirectory with stripTopLevelDir = true + readEntries error cases
            val extractDest = File(tempDir, "zip-ext")
            PosixZipArchiveReader.extractToDirectory(zipBytes, extractDest, stripTopLevelDir = true)
            expect(File(extractDest, "sub/notes.txt").isFile).toBe(true)

            PosixZipArchiveReader.extractToDirectory(zipBytes, File(tempDir, "zip-ext-flat"), stripTopLevelDir = false)
            expect(File(tempDir, "zip-ext-flat/topdir/sub/notes.txt").isFile).toBe(true)

            val badZipErr = wave11PkgUnwrap {
                PosixZipArchiveReader.readEntries(byteArrayOf(1, 2, 3, 4))
            }
            expect(badZipErr is IllegalArgumentException).toBe(true)

            // Unsupported compression method error
            val methodZip = PosixZipArchiveWriter().apply {
                addEntry(ReleaseArchiveEntry("a.txt", "abc".toByteArray()))
            }.toByteArray(0)
            // Corrupt compression method to 99 in both local header (offset 8) and central directory
            val modMethodZip = methodZip.copyOf()
            modMethodZip[8] = 99
            val cdIdx = ByteBuffer.wrap(modMethodZip).order(ByteOrder.LITTLE_ENDIAN).getInt(modMethodZip.size - 6)
            modMethodZip[cdIdx + 10] = 99
            val methodErr = wave11PkgUnwrap {
                PosixZipArchiveReader.readEntries(modMethodZip)
            }
            expect(methodErr != null).toBe(true)

            // 2) PosixTarArchiveCodec: long path ('L'), long symlink ('K'), directory without '/', raw TAR decode, PAX ('x'/'g')
            val longPath = "a/".repeat(60) + "deep.txt"
            val longLinkTarget = "target/".repeat(20) + "dest.bin"
            val tarBytes = PosixTarArchiveCodec.encodeTar(
                listOf(
                    ReleaseArchiveEntry("mydir", isDirectory = true),
                    ReleaseArchiveEntry(longPath, data = "long-content".toByteArray(Charsets.UTF_8)),
                    ReleaseArchiveEntry("sym", isSymlink = true, symlinkTarget = longLinkTarget)
                )
            )
            val decodedTar = PosixTarArchiveCodec.decodeTar(tarBytes)
            expect(decodedTar.any { it.relativePath == longPath }).toBe(true)
            expect(decodedTar.any { it.isSymlink && it.symlinkTarget == longLinkTarget }).toBe(true)

            // PAX x/g records
            val paxPayload = "20 path=pax/file.txt\n22 linkpath=pax/dest\n".toByteArray(Charsets.UTF_8)
            val paxOut = ByteArrayOutputStream().apply {
                write(wave11CreateTarHeader("PaxHeader/x", paxPayload.size.toLong(), 'x'))
                write(wave11Pad512(paxPayload))
                write(wave11CreateTarHeader("ignored", 0L, '2', linkName = "ignored"))
                write(ByteArray(1024))
            }.toByteArray()
            val paxDecoded = PosixTarArchiveCodec.decodeTar(paxOut)
            expect(paxDecoded.any { it.relativePath == "pax/file.txt" && it.symlinkTarget == "pax/dest" }).toBe(true)

            // 3) DmgSplashImageRenderer: custom SVG, exact-size PNG, mismatched-size PNG, scale = 2, custom appIconFile
            val svgBg = File(tempDir, "bg.svg").apply {
                writeText("<svg xmlns=\"http://www.w3.org/2000/svg\" viewBox=\"0 0 600 400\"><rect width=\"600\" height=\"400\" fill=\"#223344\"/></svg>", Charsets.UTF_8)
            }
            val dmgCfgSvg = MacDmgConfig().apply { backgroundImage = svgBg.absolutePath }
            val renderedSvgBg = DmgSplashImageRenderer.renderDmgBackgroundPng(dmgCfgSvg, null, tempDir, scale = 1)
            expect(renderedSvgBg.size > 16).toBe(true)

            val exactPng = File(tempDir, "exact.png")
            ImageIO.write(BufferedImage(600, 400, BufferedImage.TYPE_INT_ARGB), "PNG", exactPng)
            val dmgCfgExact = MacDmgConfig().apply { backgroundImage = "exact.png" }
            val renderedExact = DmgSplashImageRenderer.renderDmgBackgroundPng(dmgCfgExact, null, tempDir, scale = 1)
            expect(renderedExact.size > 16).toBe(true)

            val smallPng = File(tempDir, "small.png")
            ImageIO.write(BufferedImage(64, 64, BufferedImage.TYPE_INT_ARGB), "PNG", smallPng)
            val dmgCfgSmall = MacDmgConfig().apply { backgroundImage = "small.png" }
            val renderedScaled = DmgSplashImageRenderer.renderDmgBackgroundPng(dmgCfgSmall, null, tempDir, scale = 1)
            expect(renderedScaled.size > 16).toBe(true)

            val dmgCfg2x = MacDmgConfig().apply {
                background.captionText = "Drag to Applications"
                background.showAppIconPreview = true
            }
            val rendered2x = DmgSplashImageRenderer.renderDmgBackgroundPng(dmgCfg2x, smallPng, tempDir, scale = 2)
            expect(rendered2x.size > 16).toBe(true)
        } finally {
            tempDir.deleteRecursively()
        }
    }

    it("GenericUiPackageReleaseTask and GenericUiStagingCollector cover all builders, manifest merge/parse, invalid inputs, symlink dir, and secondary suffixes", timeoutMs = 60_000L) {
        val tempDir = Files.createTempDirectory("wave11_rel_").toFile()
        try {
            // 1) builderFor every enum
            for (fmt in ReleasePackageFormat.entries) {
                expect(GenericUiPackageReleaseTask.builderFor(fmt) != null).toBe(true)
            }

            // 2) Error branches + real ZIP run with pre-existing release-manifest.json + signing callback
            val proj = ProjectBuilder.builder().withProjectDir(tempDir).withName("w11rel").build()
            val task = proj.tasks.register("pkgRel", GenericUiPackageReleaseTask::class.java).get()

            val badPlatErr = wave11PkgUnwrap {
                task.platformId.set("bogus")
                task.archId.set("x64")
                task.variantName.set("production")
                task.metadata.set(
                    ReleaseAppMetadata("com.w11", "W11", "w11", "w11", "1.0.0", "Nexus", "Desc", "Copy", "MIT", "https://ex.com")
                )
                task.packagingConfig.set(GenericUiPackagingConfig())
                task.outputDirectory.set(File(tempDir, "rel-out"))
                task.packageRelease()
            }
            expect(badPlatErr is GradleException).toBe(true)

            val badArchErr = wave11PkgUnwrap {
                task.platformId.set("windows")
                task.archId.set("sparc")
                task.packageRelease()
            }
            expect(badArchErr is GradleException).toBe(true)

            val missingDistErr = wave11PkgUnwrap {
                task.archId.set("x64")
                task.packageRelease()
            }
            expect(missingDistErr is GradleException).toBe(true)

            val nonExistentDistErr = wave11PkgUnwrap {
                task.distDirectory.set(File(tempDir, "no-dist"))
                task.packageRelease()
            }
            expect(nonExistentDistErr is GradleException).toBe(true)

            // Valid run merging existing release-manifest.json
            val distDir = File(tempDir, "dist").apply { mkdirs() }
            File(distDir, "w11-helper.exe").writeBytes(byteArrayOf('M'.code.toByte(), 'Z'.code.toByte(), 0, 0))
            File(distDir, "sub/data.txt").apply { parentFile?.mkdirs(); writeText("ok", Charsets.UTF_8) }
            try {
                Files.createSymbolicLink(File(distDir, "symdir").toPath(), Paths.get("sub"))
            } catch (_: Throwable) {
                // Ignore if OS disallows symlink creation.
            }

            val outDir = File(tempDir, "rel-out").apply { mkdirs() }
            File(outDir, "release-manifest.json").writeText(
                """
                {
                  "appId": "com.w11",
                  "artifacts": [
                    {
                      "platform": "windows",
                      "arch": "x64",
                      "variant": "production",
                      "format": "win-zip",
                      "fileName": "prev-1.0.0.zip",
                      "filePath": "/tmp/prev-1.0.0.zip",
                      "sizeBytes": 123,
                      "sha256": "deadbeef"
                    }
                  ]
                }
                """.trimIndent(),
                Charsets.UTF_8
            )
            var signedCount = 0
            val pkgCfg = GenericUiPackagingConfig().apply {
                windows.patchPeResources = false
                signing.enabled = true
                signing.onPackageArtifact = { _, _ -> signedCount++ }
            }
            task.distDirectory.set(distDir)
            task.packagingConfig.set(pkgCfg)
            task.formatIds.set(listOf("win-zip"))
            task.secondaryExecutableNames.set(listOf("w11-helper"))
            task.secondaryExecutableSuffixes.set(listOf("-helper"))
            task.packageRelease()
            expect(signedCount).toBe(1)
            expect(File(outDir, "release-manifest.json").readText().contains("prev-1.0.0.zip")).toBe(true)

            // 3) GenericUiStagingCollector direct macOS existing bundle + custom Windows icon path
            val macDist = File(tempDir, "mac-dist").apply { mkdirs() }
            val macOsDir = File(macDist, "W11.app/Contents/MacOS").apply { mkdirs() }
            File(macOsDir, "W11").writeBytes(byteArrayOf(0x7F.toByte(), 'E'.code.toByte(), 'L'.code.toByte(), 'F'.code.toByte()))
            val macEntries = GenericUiStagingCollector.collectStagedEntries(
                distDir = macDist,
                platform = ReleaseTargetPlatform.MACOS,
                metadata = ReleaseAppMetadata("com.w11", "W11", "w11", "W11", "1.0.0", "Nexus", "Desc", "Copy", "MIT", "https://ex.com"),
                packaging = pkgCfg
            )
            expect(macEntries.any { it.relativePath.endsWith("Contents/MacOS/W11") && it.posixMode == ReleaseArchiveEntry.MODE_EXEC }).toBe(true)
        } finally {
            tempDir.deleteRecursively()
        }
    }

    it("GenericUiArchiveExtractor, GenericUiCompileJniTask, GenericUiNativeBuildResolver, and GenericUiBuildNativeSharedLibsTask cover PAX/hardlinks/CMake errors/reflection hooks", timeoutMs = 60_000L) {
        val tempDir = Files.createTempDirectory("wave11_native_").toFile()
        try {
            // 1) GenericUiArchiveExtractor: TAR with 'L', 'K', 'x', 'g', hardlink ('1'), symlink ('2'), unknown type, path traversal, and missing file:// URL
            val missingUrlErr = wave11PkgUnwrap {
                GenericUiArchiveExtractor.downloadFile(File(tempDir, "missing.tar").toURI().toString(), File(tempDir, "dl.tar"))
            }
            expect(missingUrlErr is GradleException).toBe(true)

            val tarDir = File(tempDir, "tar-in").apply { mkdirs() }
            val paxBytes = "18 path=a/b/c.txt\n".toByteArray(Charsets.UTF_8)
            val paxBad = "badline\n".toByteArray(Charsets.UTF_8)
            val tarStream = ByteArrayOutputStream().apply {
                write(wave11CreateTarHeader("base/orig.txt", 3L, '0'))
                write(wave11Pad512("abc".toByteArray(Charsets.UTF_8)))
                write(wave11CreateTarHeader("PaxHeader/global", paxBad.size.toLong(), 'g'))
                write(wave11Pad512(paxBad))
                write(wave11CreateTarHeader("PaxHeader/entry", paxBytes.size.toLong(), 'x'))
                write(wave11Pad512(paxBytes))
                write(wave11CreateTarHeader("placeholder", 2L, '0'))
                write(wave11Pad512("hi".toByteArray(Charsets.UTF_8)))
                write(wave11CreateTarHeader("base/hard.txt", 0L, '1', linkName = "base/orig.txt"))
                write(wave11CreateTarHeader("base/sym.txt", 0L, '2', linkName = "orig.txt"))
                write(wave11CreateTarHeader("base/fifo", 0L, '6'))
                write(ByteArray(1024))
            }.toByteArray()
            val tgzFile = File(tarDir, "sample.tar.gz")
            GZIPOutputStream(tgzFile.outputStream().buffered()).use { it.write(tarStream) }
            val extOut = File(tempDir, "tar-out")
            GenericUiArchiveExtractor.extractArchive(tgzFile, extOut, stripComponents = 0)
            expect(File(extOut, "a/b/c.txt").readText()).toEqual("hi")
            expect(File(extOut, "base/hard.txt").readText()).toEqual("abc")

            val traversalTar = File(tempDir, "bad-trav.tar").apply {
                writeBytes(
                    ByteArrayOutputStream().apply {
                        write(wave11CreateTarHeader("../escape.txt", 1L, '0'))
                        write(wave11Pad512(byteArrayOf('x'.code.toByte())))
                        write(ByteArray(1024))
                    }.toByteArray()
                )
            }
            val travErr = wave11PkgUnwrap {
                GenericUiArchiveExtractor.extractArchive(traversalTar, File(tempDir, "trav-out"))
            }
            expect(travErr is GradleException).toBe(true)

            // 2) GenericUiCompileJniTask: compileCmakeSpec errors, glob patterns, manifest, pruneStaleOutputs, javac fallback
            val proj = ProjectBuilder.builder().withProjectDir(tempDir).withName("w11jni").build()
            val jniTask = proj.tasks.register("w11CompileJni", GenericUiCompileJniTask::class.java).get()
            val jniCls = GenericUiCompileJniTask::class.java

            val cmMissingLists = GenericUiJniCmakeSpec("cm1").apply { listsFile = null }
            val cmErr1 = wave11PkgUnwrap {
                jniCls.getDeclaredMethod(
                    "compileCmakeSpec",
                    File::class.java,
                    File::class.java,
                    GenericUiJniCmakeSpec::class.java,
                    Boolean::class.javaPrimitiveType,
                    Boolean::class.javaPrimitiveType,
                    com.nexustools.genericui.plugin.nativebuild.GenericUiAndroidToolchain::class.java,
                    com.nexustools.genericui.plugin.nativebuild.GenericUiHostToolchain::class.java,
                    File::class.java,
                    File::class.java,
                    MutableSet::class.java,
                    MutableSet::class.java,
                    MutableSet::class.java
                ).apply { isAccessible = true }.invoke(
                    jniTask,
                    tempDir,
                    File(tempDir, "build"),
                    cmMissingLists,
                    false,
                    false,
                    null,
                    null,
                    File(tempDir, "aout"),
                    File(tempDir, "hout"),
                    mutableSetOf<String>(),
                    mutableSetOf<String>(),
                    mutableSetOf<String>()
                )
            }
            expect(cmErr1 is GradleException).toBe(true)

            val cmBadPath = GenericUiJniCmakeSpec("cm2").apply { listsFile = "no/such/CMakeLists.txt" }
            val cmErr2 = wave11PkgUnwrap {
                jniCls.getDeclaredMethod(
                    "compileCmakeSpec",
                    File::class.java,
                    File::class.java,
                    GenericUiJniCmakeSpec::class.java,
                    Boolean::class.javaPrimitiveType,
                    Boolean::class.javaPrimitiveType,
                    com.nexustools.genericui.plugin.nativebuild.GenericUiAndroidToolchain::class.java,
                    com.nexustools.genericui.plugin.nativebuild.GenericUiHostToolchain::class.java,
                    File::class.java,
                    File::class.java,
                    MutableSet::class.java,
                    MutableSet::class.java,
                    MutableSet::class.java
                ).apply { isAccessible = true }.invoke(
                    jniTask,
                    tempDir,
                    File(tempDir, "build"),
                    cmBadPath,
                    false,
                    false,
                    null,
                    null,
                    File(tempDir, "aout"),
                    File(tempDir, "hout"),
                    mutableSetOf<String>(),
                    mutableSetOf<String>(),
                    mutableSetOf<String>()
                )
            }
            expect(cmErr2 is GradleException).toBe(true)

            val globs = jniCls.getDeclaredMethod("buildGlobMatchers", List::class.java)
                .apply { isAccessible = true }
                .invoke(jniTask, listOf("", "   ", "*.c")) as List<*>
            expect(globs.size).toBe(2)

            val origJavaHome = System.getProperty("java.home")
            System.setProperty("java.home", "")
            try {
                jniCls.getDeclaredMethod("resolveJavacExecutable").apply { isAccessible = true }.invoke(jniTask)
            } finally {
                if (origJavaHome != null) System.setProperty("java.home", origJavaHome)
            }

            // 3) GenericUiNativeBuildResolver: collectLocalInputFiles with glob/dir/file + configureJniTaskWiring Test/JavaExec doFirst
            val srcSub = File(tempDir, "jni-src").apply { mkdirs() }
            File(srcSub, "native.c").writeText("int f(void){return 0;}", Charsets.UTF_8)
            val ext = GenericUiExtension().apply {
                jni {
                    library("mylib") {
                        sources("jni-src/*.c", "jni-src", "jni-src/native.c")
                        includeDirs("jni-src")
                    }
                }
            }
            val collected = GenericUiNativeBuildResolver.collectLocalInputFiles(proj, ext)
            expect(collected.isNotEmpty()).toBe(true)

            proj.tasks.register("fetchGenericUiNativeSources")
            proj.tasks.register("compileAndroidMain")
            val testTask = proj.tasks.register("jestJvm", com.nexustools.knode.jest.gradle.KJestExecTask::class.java).get()
            val runTask = proj.tasks.register("jvmRun", JavaExec::class.java).get()
            GenericUiNativeBuildResolver.configureJniTaskWiring(
                project = proj,
                extension = ext,
                fetchTaskName = "fetchGenericUiNativeSources",
                compileTaskName = "w11CompileJni",
                androidApkTaskNames = emptyList(),
                swingJarTaskNames = emptyList()
            )
            // Finalize KJestExecTask configuration-time properties and execute doFirst action on jvmRun
            testTask.extraJvmArgs.finalizeValue()
            testTask.environmentVariables.finalizeValue()
            runTask.actions.first().execute(runTask)
            expect(testTask.extraJvmArgs.getOrElse(emptyList()).any { it.startsWith("-Djava.library.path=") }).toBe(true)
            expect(testTask.environmentVariables.getOrElse(emptyMap()).let { it["PATH"] != null || it["LD_LIBRARY_PATH"] != null || it["DYLD_LIBRARY_PATH"] != null }).toBe(true)
            expect(runTask.environment["PATH"] != null || runTask.environment["LD_LIBRARY_PATH"] != null || runTask.environment["DYLD_LIBRARY_PATH"] != null).toBe(true)

            // 4) GenericUiBuildNativeSharedLibsTask: signMacBinary symlink skip + error exit
            val symBin = File(tempDir, "sym.dylib")
            val realBin = File(tempDir, "real.dylib").apply { writeBytes(byteArrayOf(1, 2, 3)) }
            try {
                Files.createSymbolicLink(symBin.toPath(), realBin.toPath())
                GenericUiBuildNativeSharedLibsTask.signMacBinary(symBin)
            } catch (_: Throwable) {
                // Ignore if symlinks unavailable.
            }
            GenericUiBuildNativeSharedLibsTask.signCommandRunnerForTesting = { _ -> 1 to "codesign err" }
            try {
                val signErr = wave11PkgUnwrap {
                    GenericUiBuildNativeSharedLibsTask.signMacBinary(realBin, identifier = "com.w11.id")
                }
                expect(signErr is GradleException).toBe(true)
            } finally {
                GenericUiBuildNativeSharedLibsTask.signCommandRunnerForTesting = null
            }
        } finally {
            tempDir.deleteRecursively()
        }
    }
}
