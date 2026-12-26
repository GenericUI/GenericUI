package com.nexustools.genericui.plugin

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
import java.lang.reflect.InvocationTargetException
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.file.Files
import java.util.jar.JarEntry
import java.util.jar.JarOutputStream
import java.util.zip.CRC32
import java.util.zip.ZipEntry
import java.util.zip.ZipFile
import java.util.zip.ZipOutputStream
import javax.imageio.ImageIO
import javax.tools.ToolProvider

private fun w13AndUnwrap(block: () -> Unit): Throwable? = try {
    block()
    null
} catch (ex: InvocationTargetException) {
    ex.targetException ?: ex
} catch (ex: Throwable) {
    ex
}

private fun w13MakePngBytes(w: Int, h: Int): ByteArray {
    val img = BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB)
    val g = img.createGraphics()
    g.color = Color(0x33, 0x66, 0xCC, 255)
    g.fillRect(0, 0, w, h)
    g.dispose()
    val baos = ByteArrayOutputStream()
    ImageIO.write(img, "PNG", baos)
    return baos.toByteArray()
}

private fun w13BuildMinimalClassBytes(fqcn: String): ByteArray {
    // Minimal valid Java 8 class file bytes with ACC_PUBLIC class extending java/lang/Object
    val internalName = fqcn.replace('.', '/')
    val baos = ByteArrayOutputStream()
    val dos = java.io.DataOutputStream(baos)
    dos.writeInt(0xCAFEBABE.toInt())
    dos.writeShort(0) // minor
    dos.writeShort(52) // major (Java 8)
    dos.writeShort(5) // constant_pool_count = 5 (indices 1..4)
    // #1 CONSTANT_Class -> #2
    dos.writeByte(7); dos.writeShort(2)
    // #2 CONSTANT_Utf8 internalName
    dos.writeByte(1); dos.writeUTF(internalName)
    // #3 CONSTANT_Class -> #4
    dos.writeByte(7); dos.writeShort(4)
    // #4 CONSTANT_Utf8 java/lang/Object
    dos.writeByte(1); dos.writeUTF("java/lang/Object")
    dos.writeShort(0x0021) // access_flags: ACC_PUBLIC | ACC_SUPER
    dos.writeShort(1) // this_class
    dos.writeShort(3) // super_class
    dos.writeShort(0) // interfaces_count
    dos.writeShort(0) // fields_count
    dos.writeShort(0) // methods_count
    dos.writeShort(0) // attributes_count
    dos.flush()
    return baos.toByteArray()
}

private fun w13BuildFakeIcnsWithChunks(vararg chunks: Pair<String, ByteArray>): ByteArray {
    val body = ByteArrayOutputStream()
    for ((tag, payload) in chunks) {
        val tagBytes = tag.toByteArray(Charsets.US_ASCII).copyOf(4)
        val chunkLen = 8 + payload.size
        body.write(tagBytes)
        body.write(ByteBuffer.allocate(4).order(ByteOrder.BIG_ENDIAN).putInt(chunkLen).array())
        body.write(payload)
    }
    val total = 8 + body.size()
    val out = ByteArrayOutputStream()
    out.write("icns".toByteArray(Charsets.US_ASCII))
    out.write(ByteBuffer.allocate(4).order(ByteOrder.BIG_ENDIAN).putInt(total).array())
    out.write(body.toByteArray())
    return out.toByteArray()
}

private fun w13BuildFakeIcoWithMultipleEntries(): ByteArray {
    val p16 = w13MakePngBytes(16, 16)
    val p32 = w13MakePngBytes(32, 32)
    val headerAndDir = 6 + 2 * 16
    val off1 = headerAndDir
    val off2 = off1 + p16.size
    val buf = ByteBuffer.allocate(off2 + p32.size).order(ByteOrder.LITTLE_ENDIAN)
    buf.putShort(0); buf.putShort(1); buf.putShort(2)
    // Entry 1: 16x16
    buf.put(16.toByte()); buf.put(16.toByte()); buf.put(0); buf.put(0)
    buf.putShort(1); buf.putShort(32); buf.putInt(p16.size); buf.putInt(off1)
    // Entry 2: 32x32
    buf.put(32.toByte()); buf.put(32.toByte()); buf.put(0); buf.put(0)
    buf.putShort(1); buf.putShort(32); buf.putInt(p32.size); buf.putInt(off2)
    buf.put(p16)
    buf.put(p32)
    return buf.array()
}

@JestSuite
val wave13ApkIconsSvgAndWindowsResSuite: JestSuiteNode = jestSuite(
    "Wave13 APK Packaging, Icons, SVG Converters & Windows Resources Coverage"
) {
    it("GenericUiCompileWindowsResourcesTask compiles/falls back across rcScriptFile, windows subdir, and findWindresExecutable") {
        val tempDir = Files.createTempDirectory("w13_winres_").toFile()
        try {
            val projDir = File(tempDir, "proj").apply { mkdirs() }
            val proj = ProjectBuilder.builder().withProjectDir(projDir).withName("w13WinRes").build()
            val task = proj.tasks.register("w13WinResTask", GenericUiCompileWindowsResourcesTask::class.java).get()

            // Case 1: windowsResourceDirectory has windows/genericui_resources.rc, rcScriptFile unset
            val winSubDir = File(projDir, "win-res").apply {
                File(this, "windows/genericui_resources.rc").apply {
                    parentFile?.mkdirs()
                    writeText("1 ICON \"app.ico\"\n", Charsets.UTF_8)
                }
            }
            val outRes1 = File(tempDir, "out1/app.res")
            val outObj1 = File(tempDir, "out1/app.o")
            task.windowsResourceDirectory.set(winSubDir)
            task.outputResFile.set(outRes1)
            task.outputObjectFile.set(outObj1)
            task.compileWindowsResources()
            expect(outRes1.isFile && outRes1.length() >= 32L).toBe(true)
            expect(outObj1.isFile && outObj1.length() >= 20L).toBe(true)

            // Case 2: direct genericui_resources.rc + explicit rcScriptFile + runWindres failure path
            val directRc = File(winSubDir, "genericui_resources.rc").apply {
                writeText("INVALID_SYNTAX ???\n", Charsets.UTF_8)
            }
            val outRes2 = File(tempDir, "out2/app.res")
            val outObj2 = File(tempDir, "out2/app.o")
            task.rcScriptFile.set(directRc)
            task.outputResFile.set(outRes2)
            task.outputObjectFile.set(outObj2)
            task.compileWindowsResources()
            expect(outRes2.isFile && outRes2.length() >= 32L).toBe(true)
            expect(outObj2.isFile && outObj2.length() >= 20L).toBe(true)

            // Exercise runWindres directly with nonexistent binary -> false, and writeFallbackCoffObjectHeader directly
            val taskCls = GenericUiCompileWindowsResourcesTask::class.java
            val runWindres = taskCls.getDeclaredMethod(
                "runWindres",
                File::class.java,
                File::class.java,
                File::class.java,
                String::class.java,
                File::class.java
            ).apply { isAccessible = true }
            val missingBin = File(tempDir, "no-such-windres.exe")
            val resDummy = File(tempDir, "dummy.res")
            expect(runWindres.invoke(task, missingBin, winSubDir, directRc, "res", resDummy)).toBe(false)

            val writeCoff = taskCls.getDeclaredMethod("writeFallbackCoffObjectHeader", File::class.java)
                .apply { isAccessible = true }
            val coffFile = File(tempDir, "fallback.o")
            writeCoff.invoke(task, coffFile)
            val coffBytes = coffFile.readBytes()
            expect(coffBytes.size).toBe(20)
            expect(coffBytes[0]).toBe(0x64.toByte())
            expect(coffBytes[1]).toBe(0x86.toByte())

            // findWindresExecutable
            task.findWindresExecutable()
        } finally {
            tempDir.deleteRecursively()
        }
    }

    it("WindowsCurResourceGenerator covers generateCurFile, oversized PNG scaling, SVG primitives, path ops, and CSS colors") {
        val tempDir = Files.createTempDirectory("w13_cur_").toFile()
        try {
            // generateCurFile with nested output directory and non-existent source fallback
            val missingSrc = File(tempDir, "missing.png")
            val nestedCur = File(tempDir, "nested/sub/out.cur")
            val written = WindowsCurResourceGenerator.generateCurFile(
                sourceFile = missingSrc,
                outputFile = nestedCur,
                hotspotX = null,
                hotspotY = null,
                targetWidth = 32,
                targetHeight = 32
            )
            expect(written.isFile).toBe(true)
            expect(WindowsCurResourceGenerator.isCurBinary(written.readBytes())).toBe(true)

            // convertFileToCurBytes with .cur file (valid vs invalid) and .png file
            val validCurBytes = WindowsCurResourceGenerator.convertFileToCurBytes(written)
            expect(WindowsCurResourceGenerator.isCurBinary(validCurBytes)).toBe(true)

            val badCurFile = File(tempDir, "bad.cur").apply { writeBytes(byteArrayOf(1, 2, 3, 4)) }
            val badCurFallback = WindowsCurResourceGenerator.convertFileToCurBytes(badCurFile, hotspotX = 2, hotspotY = 3)
            expect(WindowsCurResourceGenerator.isCurBinary(badCurFallback)).toBe(true)

            val bigPngBytes = w13MakePngBytes(300, 300)
            val bigPngFile = File(tempDir, "big_4_5.png").apply { writeBytes(bigPngBytes) }
            val scaledFromFile = WindowsCurResourceGenerator.convertFileToCurBytes(bigPngFile)
            expect(WindowsCurResourceGenerator.isCurBinary(scaledFromFile)).toBe(true)

            // convertPngBytesToCurBytes with empty bytes, garbage bytes, and oversized PNG
            expect(WindowsCurResourceGenerator.isCurBinary(WindowsCurResourceGenerator.convertPngBytesToCurBytes(ByteArray(0)))).toBe(true)
            expect(WindowsCurResourceGenerator.isCurBinary(WindowsCurResourceGenerator.convertPngBytesToCurBytes(byteArrayOf(9, 8, 7)))).toBe(true)
            expect(WindowsCurResourceGenerator.isCurBinary(WindowsCurResourceGenerator.convertPngBytesToCurBytes(bigPngBytes, 5, 5))).toBe(true)

            // convertSvgToCurBytes with default args + comprehensive SVG shapes & path commands + CSS colors
            val fullSvg = """
                <svg xmlns="http://www.w3.org/2000/svg" width="32px" height="32px">
                  <defs><rect width="1" height="1"/></defs>
                  <g>
                    <rect x="1" y="1" width="10" height="8" rx="2" ry="1" fill="#12345680" stroke="white" stroke-width="1px"/>
                    <rect x="12" y="1" width="6" height="6" fill="black"/>
                    <circle cx="16" cy="16" r="4" fill="currentColor" stroke="#ABC"/>
                    <ellipse cx="22" cy="22" rx="4" ry="2" fill="#FF0000" stroke="none"/>
                    <line x1="0" y1="0" x2="10" y2="10" fill="none" stroke="#00FF00"/>
                    <polygon points="2,20 8,20 5,28" fill="#12345"/>
                    <polyline points="20,2 28,2 24,10" fill="none" stroke="#ZZZZZZ"/>
                    <path d="M 2 2 L 6 2 m 2 2 l 3 3 H 15 h 2 V 18 v 2 Q 10 20 12 24 C 12 24 14 26 16 26 Z" fill="#FFFFFF"/>
                    <path d="M 1 m 1 L 1 l 1 H h V v Q 1 2 C 1 2 3 X" fill="none" stroke="#0000FF"/>
                  </g>
                </svg>
            """.trimIndent()
            val curDefaultSvg = WindowsCurResourceGenerator.convertSvgToCurBytes(fullSvg)
            expect(WindowsCurResourceGenerator.isCurBinary(curDefaultSvg)).toBe(true)

            // Malformed SVG triggers catch block & fallback image
            val curBadSvg = WindowsCurResourceGenerator.convertSvgToCurBytes("<svg><broken", hotspotX = 1, hotspotY = 2)
            expect(WindowsCurResourceGenerator.isCurBinary(curBadSvg)).toBe(true)

            // Oversized BufferedImage directly into encodeBufferedImageToCurBytes
            val oversizedImg = BufferedImage(300, 280, BufferedImage.TYPE_INT_ARGB)
            val curOversized = WindowsCurResourceGenerator.encodeBufferedImageToCurBytes(oversizedImg)
            expect(WindowsCurResourceGenerator.isCurBinary(curOversized)).toBe(true)
        } finally {
            tempDir.deleteRecursively()
        }
    }

    it("GenericUiAndroidLauncherIconGenerator covers raster fallback for invalid/empty SVGs, @color refs, night bg, roundIcon=false, and monochrome edge cases") {
        val tempDir = Files.createTempDirectory("w13_licon_").toFile()
        try {
            val projDir = File(tempDir, "proj").apply { mkdirs() }
            val outResDir = File(tempDir, "android-res")
            val emptySvg = File(projDir, "empty.svg").apply {
                // Valid XML <svg> with no paths -> Builtin converter returns vectorXml = null -> raster fallback!
                writeText("""<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 24 24"><defs/></svg>""", Charsets.UTF_8)
            }
            val bgEmptySvg = File(projDir, "bg-empty.svg").apply {
                writeText("""<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 24 24"><defs/></svg>""", Charsets.UTF_8)
            }
            val monoEmptySvg = File(projDir, "mono-empty.svg").apply {
                writeText("""<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 24 24"><defs/></svg>""", Charsets.UTF_8)
            }

            // 1. Source, backgroundDrawable, and monochromeSource all SVGs that fall back to raster
            val cfg1 = GenericUiAndroidLauncherIconConfig().apply {
                source = emptySvg.name
                backgroundDrawable = bgEmptySvg.name
                monochrome = true
                monochromeSource = monoEmptySvg.name
                roundIcon = false
                legacyPngs = true
            }
            // Pre-create stale round icons so deletion branches execute
            File(outResDir, "mipmap-anydpi-v26/ic_launcher_round.xml").apply {
                parentFile?.mkdirs()
                writeText("<adaptive-icon/>")
            }
            File(outResDir, "mipmap-mdpi/ic_launcher_round.png").apply {
                parentFile?.mkdirs()
                writeBytes(byteArrayOf(1, 2, 3))
            }

            GenericUiAndroidLauncherIconGenerator.generate(
                projDir = projDir,
                androidResDir = outResDir,
                launcherConfig = cfg1,
                fallbackSourceIconFile = null,
                offlineMode = true
            )
            expect(File(outResDir, "drawable-xhdpi/icon.png").isFile).toBe(true)
            expect(File(outResDir, "drawable-xhdpi/ic_launcher_background_layer.png").isFile).toBe(true)
            expect(File(outResDir, "drawable/ic_launcher_monochrome.png").isFile).toBe(true)
            expect(File(outResDir, "mipmap-anydpi-v26/ic_launcher_round.xml").exists()).toBe(false)
            expect(File(outResDir, "mipmap-mdpi/ic_launcher_round.png").exists()).toBe(false)

            // 2. backgroundColor = "@color/brand_bg", backgroundColorNight, monochrome without explicit source
            val outRes2 = File(tempDir, "android-res2")
            val cfg2 = GenericUiAndroidLauncherIconConfig().apply {
                source = emptySvg.name
                backgroundColor = "@color/brand_bg"
                monochrome = true
                monochromeSource = null
                roundIcon = true
                legacyPngs = true
            }
            GenericUiAndroidLauncherIconGenerator.generate(
                projDir = projDir,
                androidResDir = outRes2,
                launcherConfig = cfg2,
                fallbackSourceIconFile = null,
                resolvedColors = mapOf("brand_bg" to "112233"),
                offlineMode = true
            )
            expect(File(outRes2, "mipmap-anydpi-v26/ic_launcher_round.xml").readText().contains("@color/brand_bg")).toBe(true)

            // 3. backgroundColorNight + @color unresolved ref -> fallback #FFFFFF + night XML
            val outRes3 = File(tempDir, "android-res3")
            val cfg3 = GenericUiAndroidLauncherIconConfig().apply {
                backgroundColor = "334455"
                backgroundColorNight = "001122"
                monochrome = true
                roundIcon = true
                legacyPngs = false
            }
            GenericUiAndroidLauncherIconGenerator.generate(
                projDir = projDir,
                androidResDir = outRes3,
                launcherConfig = cfg3,
                fallbackSourceIconFile = null,
                offlineMode = true
            )
            expect(File(outRes3, "values-night/ic_launcher_background.xml").isFile).toBe(true)

            // 4. Missing configured file throws GradleException
            val missingErr = w13AndUnwrap {
                GenericUiAndroidLauncherIconGenerator.generate(
                    projDir = projDir,
                    androidResDir = outRes3,
                    launcherConfig = GenericUiAndroidLauncherIconConfig().apply { source = "does-not-exist.svg" },
                    fallbackSourceIconFile = null
                )
            }
            expect(missingErr is GradleException).toBe(true)

            // 5. normalizeVectorXmlToMonochrome edge cases & escapeXml / resolveColorRefHex / isVisibleColor / normalizeAndroidColorHex
            expect(GenericUiAndroidLauncherIconGenerator.normalizeVectorXmlToMonochrome("not-xml", false, 10)).toBe("not-xml")
            expect(GenericUiAndroidLauncherIconGenerator.normalizeVectorXmlToMonochrome("<svg/>", false, 10)).toBe("<svg/>")
            val emptyVector = """<vector xmlns:android="http://schemas.android.com/apk/res/android" xmlns:aapt="http://schemas.android.com/aapt"/>"""
            val monoEmpty = GenericUiAndroidLauncherIconGenerator.normalizeVectorXmlToMonochrome(emptyVector, false, 16)
            expect(monoEmpty.contains("<vector")).toBe(true)

            val genCls = GenericUiAndroidLauncherIconGenerator::class.java
            val resolveRef = genCls.getDeclaredMethod("resolveColorRefHex", String::class.java, Map::class.java)
                .apply { isAccessible = true }
            expect(resolveRef.invoke(GenericUiAndroidLauncherIconGenerator, "@color/missing", emptyMap<String, String>()) == null).toBe(true)
            expect(resolveRef.invoke(GenericUiAndroidLauncherIconGenerator, "@color/alias", mapOf("alias" to "@color/other")) == null).toBe(true)
            expect(resolveRef.invoke(GenericUiAndroidLauncherIconGenerator, "@color/valid", mapOf("valid" to "AABBCC"))).toBe("#AABBCC")

            val normColor = genCls.getDeclaredMethod("normalizeAndroidColorHex", String::class.java, String::class.java)
                .apply { isAccessible = true }
            expect(normColor.invoke(GenericUiAndroidLauncherIconGenerator, "  ", "#ABCDEF")).toBe("#ABCDEF")
            expect(normColor.invoke(GenericUiAndroidLauncherIconGenerator, "@color/x", "#ABCDEF")).toBe("@color/x")

            val isVis = genCls.getDeclaredMethod("isVisibleColor", String::class.java).apply { isAccessible = true }
            expect(isVis.invoke(GenericUiAndroidLauncherIconGenerator, "#00FF0000")).toBe(false)

            val escXml = genCls.getDeclaredMethod("escapeXml", String::class.java).apply { isAccessible = true }
            expect(escXml.invoke(GenericUiAndroidLauncherIconGenerator, "a&b<c>d\"e'f"))
                .toBe("a&amp;b&lt;c&gt;d&quot;e&apos;f")
        } finally {
            tempDir.deleteRecursively()
        }
    }

    it("GenericUiAndroidSvgConverter covers detached config resolution, m2 repo cache, postprocess edge cases, official LinkageError, and cached warnings") {
        val tempDir = Files.createTempDirectory("w13_svgconv_").toFile()
        try {
            // postprocessVectorDrawableXml with invalid XML, non-vector root, and missing dimension attributes
            expect(GenericUiAndroidSvgConverter.postprocessVectorDrawableXml("<<<bad")).toBe("<<<bad")
            expect(GenericUiAndroidSvgConverter.postprocessVectorDrawableXml("<svg/>")).toBe("<svg/>")
            val vecMissingDims = """<vector xmlns:android="http://schemas.android.com/apk/res/android"><path android:fillColor="#000000" android:pathData="M0,0L10,10"/></vector>"""
            val postProcessed = GenericUiAndroidSvgConverter.postprocessVectorDrawableXml(vecMissingDims)
            expect(postProcessed.contains("<vector")).toBe(true)

            // detectUnsupportedSvgElements on invalid XML
            expect(GenericUiAndroidSvgConverter.detectUnsupportedSvgElements("<<<bad")).toEqual(emptyList<String>())

            // resolveSdkCommonClasspath via ProjectBuilder detachedConfiguration with flatDir / maven repo containing sdk-common
            val projDir = File(tempDir, "proj").apply { mkdirs() }
            val proj = ProjectBuilder.builder().withProjectDir(projDir).withName("w13SvgProj").build()
            val mavenRepo = File(tempDir, "maven-repo").apply { mkdirs() }
            val artVer = File(mavenRepo, "com/android/tools/sdk-common/31.7.2").apply { mkdirs() }
            val sdkJar = File(artVer, "sdk-common-31.7.2.jar")
            JarOutputStream(sdkJar.outputStream().buffered()).use { jos ->
                jos.putNextEntry(JarEntry("META-INF/MANIFEST.MF"))
                jos.write("Manifest-Version: 1.0\n".toByteArray())
                jos.closeEntry()
            }
            File(artVer, "sdk-common-31.7.2.pom").writeText(
                """
                <project xmlns="http://maven.apache.org/POM/4.0.0">
                  <modelVersion>4.0.0</modelVersion>
                  <groupId>com.android.tools</groupId>
                  <artifactId>sdk-common</artifactId>
                  <version>31.7.2</version>
                </project>
                """.trimIndent(),
                Charsets.UTF_8
            )
            proj.repositories.maven { url = mavenRepo.toURI() }
            val resolvedViaProj = GenericUiAndroidSvgConverter.resolveSdkCommonClasspath(
                version = "31.7.2",
                project = proj,
                gradleUserHomeDir = File(tempDir, "empty-gh").apply { mkdirs() }
            )
            expect(resolvedViaProj.any { it.name.contains("sdk-common") }).toBe(true)

            // runOfficialSvg2Vector when Svg2Vector throws NoClassDefFoundError (LinkageError) -> falls back to builtin converter
            val compiler = ToolProvider.getSystemJavaCompiler()
            if (compiler != null) {
                val jSrc = File(tempDir, "s2v-link-src/com/android/ide/common/vectordrawable").apply { mkdirs() }
                val jCls = File(tempDir, "s2v-link-cls").apply { mkdirs() }
                val jFile = File(jSrc, "Svg2Vector.java").apply {
                    writeText(
                        """
                        package com.android.ide.common.vectordrawable;
                        import java.io.OutputStream;
                        import java.nio.file.Path;
                        public class Svg2Vector {
                            public static String parseSvgToXml(Path p, OutputStream out) {
                                throw new NoClassDefFoundError("missing transitive class");
                            }
                        }
                        """.trimIndent(),
                        Charsets.UTF_8
                    )
                }
                compiler.run(null, null, null, "-d", jCls.absolutePath, jFile.absolutePath)
                val linkJar = File(tempDir, "sdk-common-linkage.jar")
                JarOutputStream(linkJar.outputStream().buffered()).use { jos ->
                    val cf = File(jCls, "com/android/ide/common/vectordrawable/Svg2Vector.class")
                    jos.putNextEntry(JarEntry("com/android/ide/common/vectordrawable/Svg2Vector.class"))
                    jos.write(cf.readBytes())
                    jos.closeEntry()
                }
                val linkFallback = GenericUiAndroidSvgConverter.convertSvgText(
                    svgText = """<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 24 24"><rect width="20" height="20" fill="#123456"/></svg>""",
                    classpathFiles = listOf(linkJar),
                    logger = proj.logger,
                    forceBuiltinFallback = false
                )
                expect(linkFallback.vectorXml != null).toBe(true)
                expect(linkFallback.usedOfficialTool).toBe(false)
            }

            // Cached result with warningsCount > 0 (readCachedResult + writeCachedResult)
            val cacheDir = File(tempDir, "svg-cache").apply { mkdirs() }
            val warnSvg = """<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 24 24"><text>hi</text><rect width="10" height="10"/></svg>"""
            val firstWarnRes = GenericUiAndroidSvgConverter.convertSvgText(
                svgText = warnSvg,
                cacheDir = cacheDir,
                forceBuiltinFallback = true,
                failOnWarnings = false
            )
            expect(firstWarnRes.warnings.isNotEmpty()).toBe(true)
            val cachedWarnRes = GenericUiAndroidSvgConverter.convertSvgText(
                svgText = warnSvg,
                cacheDir = cacheDir,
                forceBuiltinFallback = true,
                failOnWarnings = false
            )
            expect(cachedWarnRes.warnings).toEqual(firstWarnRes.warnings)

            // parseDpValue blank / null + tryDownloadFromGoogleAndMavenCentral with existing cached file
            val convCls = GenericUiAndroidSvgConverter::class.java
            val parseDp = convCls.getDeclaredMethod("parseDpValue", String::class.java).apply { isAccessible = true }
            expect(parseDp.invoke(GenericUiAndroidSvgConverter, null) == null).toBe(true)
            expect(parseDp.invoke(GenericUiAndroidSvgConverter, "   ") == null).toBe(true)
        } finally {
            tempDir.deleteRecursively()
        }
    }

    it("GenericUiBuiltinSvgToVectorConverter covers extractViewBoxAndPaths, length units, gradients, relative path bounds, and RGBA/percent colors") {
        val conv = GenericUiBuiltinSvgToVectorConverter
        // extractViewBoxAndPaths: valid, invalid XML, non-svg root, clip-path
        val badVb = conv.extractViewBoxAndPaths("<<<not-xml")
        expect(badVb.first).toEqual(24f to 24f)
        expect(badVb.second).toEqual(emptyList<String>())

        val nonSvgVb = conv.extractViewBoxAndPaths("<not-svg/>")
        expect(nonSvgVb.first).toEqual(24f to 24f)
        expect(nonSvgVb.second).toEqual(emptyList<String>())

        val complexSvg = """
            <svg xmlns="http://www.w3.org/2000/svg" viewBox="2 3 48 48">
              <defs>
                <clipPath id="cp">
                  <rect x="0" y="0" width="20" height="20"/>
                </clipPath>
                <linearGradient id="lg1" spreadMethod="reflect" x1="10%" y1="0" x2="90%" y2="1">
                  <stop offset="0%" stop-color="rgb(50%, 25%, 10%)"/>
                  <stop offset="100%" stop-color="rgba(10, 20, 30, 50%)"/>
                </linearGradient>
                <radialGradient id="rg1" spreadMethod="repeat" r="50%">
                  <stop offset="0" stop-color="rgba(10, 20, 30, 128)"/>
                </radialGradient>
                <radialGradient id="rg2" gradientUnits="userSpaceOnUse" r="12">
                  <stop offset="0" stop-color="#123456"/>
                  <stop offset="1" stop-color="#ABCDEF"/>
                </radialGradient>
              </defs>
              <g clip-path="url(#cp)">
                <rect x="0" y="0" width="10" height="10" rx="-2" ry="20" fill="url(#lg1)"/>
                <circle cx="24" cy="24" r="6" fill="url(#rg1)" fill-opacity="50%"/>
                <ellipse cx="10" cy="30" rx="5" ry="3" fill="url(#rg2)" stroke-opacity="bad"/>
                <line x1="1pt" y1="1pc" x2="0.5in" y2="0.5cm" stroke="#000"/>
                <line x1="1mm" y1="1em" x2="1ex" y2="2dp" stroke="#111"/>
                <path d="M 2 2 m 1 1 l 2 2 h 3 v 4 q 1 1 2 2 t 2 2 T 20 20 c 1 0 2 1 3 2 s 1 1 2 2 S 30 30 32 32 a 4 4 0 0 1 4 4 A 4 4 0 0 0 40 40 z" fill="url(#lg1)"/>
              </g>
              <!-- Invalid/zero geometry branches -->
              <rect x="0" y="0" width="0" height="10"/>
              <rect x="0" y="0" width="10"/>
              <circle cx="5" cy="5" r="0"/>
              <circle cx="5" cy="5"/>
              <ellipse cx="5" cy="5" rx="0" ry="5"/>
              <ellipse cx="5" cy="5" rx="5"/>
              <polygon points="1,2"/>
            </svg>
        """.trimIndent()
        val vbAndPaths = conv.extractViewBoxAndPaths(complexSvg)
        expect(vbAndPaths.first).toEqual(48f to 48f)
        expect(vbAndPaths.second.isNotEmpty()).toBe(true)

        val converted = conv.convert(complexSvg, "complex.svg")
        expect(converted.vectorXml != null).toBe(true)
        expect(converted.vectorXml!!.contains("android:tileMode=\"mirror\"")).toBe(true)
        expect(converted.vectorXml!!.contains("android:tileMode=\"repeat\"")).toBe(true)

        // Color & URL edge cases
        expect(conv.svgColorToAndroidHex("rgb(1,2)") == null).toBe(true)
        expect(conv.svgColorToAndroidHex("rgba(1,2,3)") == null).toBe(true)
        expect(conv.svgColorToAndroidHex("#12345") == null).toBe(true)
        expect(conv.svgColorToAndroidHex("   ") == null).toBe(true)
        expect(conv.svgColorToAndroidHex("transparent") == null).toBe(true)
        expect(conv.svgColorToAndroidHex("rebeccapurple") != null).toBe(true)

        val cls = GenericUiBuiltinSvgToVectorConverter::class.java
        val extractUrl = cls.getDeclaredMethod("extractUrlId", String::class.java).apply { isAccessible = true }
        expect(extractUrl.invoke(conv, "url(nohash)") == null).toBe(true)
        expect(extractUrl.invoke(conv, "url(#)") == null).toBe(true)

        val normArgb = cls.getDeclaredMethod("normalizeToArgb8", String::class.java).apply { isAccessible = true }
        expect(normArgb.invoke(conv, "#123456")).toBe("#FF123456")
        expect(normArgb.invoke(conv, "#1234")).toBe("#FF000000")
    }

    it("GenericUiDefaultIconProvider covers repo/classpath fallbacks, decodeImageFromFile, ICNS/ICO BMP DIB decoding, and SVG gradients/clips") {
        val tempDir = Files.createTempDirectory("w13_deficon_").toFile()
        try {
            // 1. Repo icon file loading (valid, unreadable/corrupt, missing)
            val repoRoot = File(tempDir, "repo-root").apply { mkdirs() }
            File(repoRoot, "icon.svg").writeText("<svg/>", Charsets.UTF_8)
            expect(GenericUiDefaultIconProvider.loadDefaultIconSvgText(repoRoot).contains("<svg")).toBe(true)
            // Invalid SVG text in repo falls through to classpath
            File(repoRoot, "icon.svg").writeText("not-an-svg", Charsets.UTF_8)
            expect(GenericUiDefaultIconProvider.loadDefaultIconSvgText(repoRoot).contains("<svg")).toBe(true)

            File(repoRoot, "icon.png").writeBytes(byteArrayOf(1, 2, 3))
            expect(GenericUiDefaultIconProvider.loadDefaultIconPngBytes(repoRoot).size > 8).toBe(true)
            File(repoRoot, "icon.ico").writeBytes(byteArrayOf(1, 2, 3))
            expect(GenericUiDefaultIconProvider.loadDefaultIconIcoBytes(repoRoot).size > 22).toBe(true)

            // 2. ensureAppleIcnsFromSourceOrDefault with SVG and with ICNS + wrapInAppleTile
            val outDir = File(tempDir, "out-icons").apply { mkdirs() }
            val srcSvg = File(tempDir, "src.svg").apply {
                writeText(
                    """
                    <svg xmlns="http://www.w3.org/2000/svg" width="64px" height="64px">
                      <defs>
                        <clipPath id="c1"><rect x="0" y="0" width="64" height="64" rx="8" ry="8"/></clipPath>
                        <linearGradient id="g1" x1="0%" y1="0%" x2="100%" y2="100%">
                          <stop offset="0%" stop-color="#FF0000" stop-opacity="0.8"/>
                          <stop offset="100%" stop-color="#0000FF"/>
                        </linearGradient>
                      </defs>
                      <g clip-path="url(#c1)" transform="translate(2, 2)" style="opacity:0.9;stroke-linecap:round;stroke-linejoin:bevel">
                        <rect x="4" y="4" width="40" height="40" fill="url(#g1)" stroke="#000" stroke-width="2px"/>
                        <circle cx="32" cy="32" r="10" fill="currentColor" stroke="none"/>
                        <ellipse cx="20" cy="20" rx="6" ry="4" fill="#123"/>
                        <line x1="0" y1="0" x2="20" y2="20" stroke="#0F0"/>
                        <polyline points="1,1 10,5 15,15" fill="none" stroke="#F0F"/>
                        <path d="M 5 5 A 10 10 0 1 1 25 25 Z" fill="#112233"/>
                      </g>
                    </svg>
                    """.trimIndent(),
                    Charsets.UTF_8
                )
            }
            val icnsFromSvg = GenericUiDefaultIconProvider.ensureAppleIcnsFromSourceOrDefault(
                sourceIconFile = srcSvg,
                projectRootDir = null,
                outputDir = outDir,
                fileName = "from_svg.icns",
                wrapInAppleTile = true
            )
            expect(icnsFromSvg.isFile && icnsFromSvg.length() > 16).toBe(true)

            val icnsBytes = w13BuildFakeIcnsWithChunks("ic07" to w13MakePngBytes(64, 64), "ic08" to w13MakePngBytes(128, 128))
            val icnsFile = File(tempDir, "valid.icns").apply { writeBytes(icnsBytes) }
            val copiedIcns = GenericUiDefaultIconProvider.ensureAppleIcnsFromSourceOrDefault(
                sourceIconFile = icnsFile,
                projectRootDir = null,
                outputDir = outDir,
                fileName = "copied.icns",
                wrapInAppleTile = false
            )
            expect(copiedIcns.isFile).toBe(true)

            // 3. ensurePngFromSourceOrDefault with requestedSizeOverride & missing source
            val resizedDefaultPng = GenericUiDefaultIconProvider.ensurePngFromSourceOrDefault(
                sourceIconFile = null,
                projectRootDir = null,
                outputDir = outDir,
                fileName = "resized-96.png",
                requestedSizeOverride = 96
            )
            val decodedResized = GenericUiDefaultIconProvider.decodeImageFromFile(resizedDefaultPng)
            expect(decodedResized?.width).toBe(96)
            expect(decodedResized?.height).toBe(96)

            // 4. decodeImageFromFile for .ico (multi-entry + 24bpp DIB), .icns, .svg, non-existent
            expect(GenericUiDefaultIconProvider.decodeImageFromFile(File(tempDir, "nope.png")) == null).toBe(true)
            expect(GenericUiDefaultIconProvider.decodeImageFromFile(icnsFile)?.width).toBe(128)
            val multiIco = File(tempDir, "multi.ico").apply { writeBytes(w13BuildFakeIcoWithMultipleEntries()) }
            expect(GenericUiDefaultIconProvider.decodeImageFromFile(multiIco)?.width).toBe(32)
            val decodedSvgImg = GenericUiDefaultIconProvider.decodeImageFromFile(srcSvg)
            expect(decodedSvgImg != null).toBe(true)

            // 5. renderLauncherIconPngBytes with SVG source + SVG backgroundDrawable + no clip mask
            val launcherOut = GenericUiDefaultIconProvider.renderLauncherIconPngBytes(
                sourceIconFile = srcSvg,
                fallbackSvgText = null,
                targetSize = 64,
                backgroundColorHex = "#AABBCC",
                backgroundDrawableFile = srcSvg,
                insetPercent = 10,
                circularMask = false,
                roundedSquareMask = false
            )
            expect(launcherOut.size > 8).toBe(true)

            // 6. renderMonochromeRasterPngBytes with raster source + missing source
            val rasterSrc = File(tempDir, "raster.png").apply { writeBytes(w13MakePngBytes(48, 48)) }
            expect(GenericUiDefaultIconProvider.renderMonochromeRasterPngBytes(rasterSrc, null, 64).size > 8).toBe(true)
            expect(GenericUiDefaultIconProvider.renderMonochromeRasterPngBytes(null, null, 32).size > 8).toBe(true)

            // 7. parseCssColorOrNull / parseColor edge cases
            expect(GenericUiDefaultIconProvider.parseCssColorOrNull("currentColor") != null).toBe(true)
            expect(GenericUiDefaultIconProvider.parseCssColorOrNull("#12345") == null).toBe(true)
            expect(GenericUiDefaultIconProvider.parseCssColorOrNull("#ZZZZZZ") == null).toBe(true)
            expect(GenericUiDefaultIconProvider.parseCssColorOrNull("#ZZZ") == null).toBe(true)
        } finally {
            tempDir.deleteRecursively()
        }
    }

    it("GenericUiPackageAndroidApkTask covers end-to-end packageApk with mock executor, AAR extraction, manifest ref checks, module jars, and 16KB alignment") {
        val tempDir = Files.createTempDirectory("w13_apk_").toFile()
        val origUserHome = System.getProperty("user.home")
        try {
            val fakeHomeDir = File(tempDir, "fake-user-home").apply { mkdirs() }
            val realGradleDir = origUserHome?.let { File(it, ".gradle") }
            val fakeGradleLink = File(fakeHomeDir, ".gradle")
            if (realGradleDir != null && realGradleDir.exists() && !Files.isSymbolicLink(fakeGradleLink.toPath())) {
                Files.createSymbolicLink(fakeGradleLink.toPath(), realGradleDir.toPath())
            }
            System.setProperty("user.home", fakeHomeDir.absolutePath)

            val rootDir = File(tempDir, "root").apply { mkdirs() }
            val projDir = File(rootDir, "app").apply { mkdirs() }
            val subModDir = File(rootDir, "common").apply { mkdirs() }

            // Create fake Android SDK in local.properties of parent dir
            val isWin = System.getProperty("os.name").orEmpty().lowercase().contains("win")
            val sdkDir = File(tempDir, "fake-sdk").apply { mkdirs() }
            val btDir = File(sdkDir, "build-tools/35.0.0").apply { mkdirs() }
            File(btDir, if (isWin) "aapt2.exe" else "aapt2").writeBytes(byteArrayOf(1))
            File(btDir, if (isWin) "zipalign.exe" else "zipalign").writeBytes(byteArrayOf(1))
            File(btDir, "lib/d8.jar").apply { parentFile?.mkdirs(); writeBytes(byteArrayOf(1)) }
            File(btDir, "lib/apksigner.jar").apply { parentFile?.mkdirs(); writeBytes(byteArrayOf(1)) }
            File(sdkDir, "platforms/android-35.1/android.jar").apply { parentFile?.mkdirs(); writeBytes(byteArrayOf(1)) }
            File(rootDir, "local.properties").writeText("sdk.dir=${sdkDir.absolutePath.replace("\\", "/")}\n", Charsets.UTF_8)

            // Create subproject compiled classes dir (no direct jar) so collectModuleAndroidClassesJarsFromDir builds a jar from tmp/kotlin-classes
            val subClsDir = File(subModDir, "build/tmp/kotlin-classes/androidMain/com/nexustools/genericui/core").apply { mkdirs() }
            File(subClsDir, "GenericUI.class").writeBytes(w13BuildMinimalClassBytes("com.nexustools.genericui.core.GenericUI"))

            // Create app compiled classes + runtime jar containing required GenericUI classes
            val appClsDir = File(projDir, "build/classes/kotlin/android/main/com/w13/app").apply { mkdirs() }
            File(appClsDir, "MainActivity.class").writeBytes(w13BuildMinimalClassBytes("com.w13.app.MainActivity"))

            val reqJar = File(tempDir, "genericui-runtime.jar")
            JarOutputStream(reqJar.outputStream().buffered()).use { jos ->
                val fqcns = listOf(
                    "com.nexustools.genericui.android.GenericUiAndroidApplication",
                    "com.nexustools.genericui.android.GenericUiFragmentActivity",
                    "com.nexustools.genericui.android.AndroidNativeFactory",
                    "com.nexustools.genericui.core.GenericUI",
                    "com.nexustools.genericui.component.fragment.Fragment"
                )
                for (fqcn in fqcns) {
                    val path = fqcn.replace('.', '/') + ".class"
                    jos.putNextEntry(JarEntry(path))
                    jos.write(w13BuildMinimalClassBytes(fqcn))
                    jos.closeEntry()
                }
                jos.putNextEntry(JarEntry("META-INF/services/com.w13.Svc"))
                jos.write("com.w13.SvcImpl\n#comment\n".toByteArray())
                jos.closeEntry()
                jos.putNextEntry(JarEntry("com/w13/app/app.kotlin_builtins"))
                jos.write(byteArrayOf(1, 2, 3))
                jos.closeEntry()
                jos.putNextEntry(JarEntry("META-INF/versions/9/Foo.class"))
                jos.write(byteArrayOf(1, 2, 3))
                jos.closeEntry()
                jos.putNextEntry(JarEntry("module-info.class"))
                jos.write(byteArrayOf(1, 2, 3))
                jos.closeEntry()
                jos.putNextEntry(JarEntry("META-INF/LICENSE.txt"))
                jos.write("Apache".toByteArray())
                jos.closeEntry()
            }

            // Create valid AARs (including material & appcompat) and a corrupt AAR
            val materialAar = File(tempDir, "material-1.12.0.aar")
            ZipOutputStream(materialAar.outputStream().buffered()).use { zos ->
                zos.putNextEntry(ZipEntry("AndroidManifest.xml"))
                zos.write("""<manifest package="com.google.android.material"><application/></manifest>""".toByteArray())
                zos.closeEntry()
                zos.putNextEntry(ZipEntry("classes.jar"))
                val cj = ByteArrayOutputStream()
                JarOutputStream(cj).use { j ->
                    j.putNextEntry(JarEntry("com/google/android/material/Mat.class"))
                    j.write(w13BuildMinimalClassBytes("com.google.android.material.Mat"))
                    j.closeEntry()
                }
                zos.write(cj.toByteArray())
                zos.closeEntry()
                zos.putNextEntry(ZipEntry("libs/extra.jar"))
                zos.write(cj.toByteArray())
                zos.closeEntry()
                zos.putNextEntry(ZipEntry("res/values/values.xml"))
                zos.write("<resources><color name=\"mat_c\">#112233</color></resources>".toByteArray())
                zos.closeEntry()
                zos.putNextEntry(ZipEntry("assets/mat.txt"))
                zos.write("mat".toByteArray())
                zos.closeEntry()
                zos.putNextEntry(ZipEntry("jni/arm64-v8a/libmat.so"))
                zos.write(byteArrayOf(0x7F, 0x45, 0x4C, 0x46))
                zos.closeEntry()
            }

            val rootProj = ProjectBuilder.builder().withProjectDir(rootDir).withName("GenericUI").build()
            val subProj = ProjectBuilder.builder().withProjectDir(subModDir).withParent(rootProj).withName("common").build()
            val appProj = ProjectBuilder.builder().withProjectDir(projDir).withParent(rootProj).withName("app").build()

            // Attach resolvable androidRuntimeClasspath with reqJar + materialAar + subProj
            val cfg = appProj.configurations.maybeCreate("androidRuntimeClasspath")
            appProj.dependencies.add("androidRuntimeClasspath", appProj.files(reqJar, materialAar))
            appProj.dependencies.add("androidRuntimeClasspath", subProj)

            // Manifest and resources
            val manifest = File(projDir, "build/generated/genericui/android-manifest/AndroidManifest.xml").apply {
                parentFile?.mkdirs()
                writeText(
                    """
                    <?xml version="1.0" encoding="utf-8"?>
                    <manifest xmlns:android="http://schemas.android.com/apk/res/android" package="com.w13.app">
                        <application android:name="com.nexustools.genericui.android.GenericUiAndroidApplication" android:icon="@drawable/icon" android:label="@string/app_name">
                            <activity android:name=".MainActivity"/>
                        </application>
                    </manifest>
                    """.trimIndent(),
                    Charsets.UTF_8
                )
            }
            File(projDir, "src/androidMain/res/values/strings.xml").apply {
                parentFile?.mkdirs()
                writeText("""<resources><string name="app_name">W13</string><item type="color" name="ic_col">#FFFFFF</item></resources>""")
            }
            File(projDir, "src/androidMain/res/values/themes.xml").apply {
                parentFile?.mkdirs()
                writeText("""<resources><style name="AppTheme" parent="@android:style/Theme.Material.Light.NoActionBar"></style></resources>""")
            }
            // Duplicate stem in drawable (png + xml) to trigger stale extension cleanup
            File(projDir, "src/androidMain/res/drawable/dup_item.png").apply {
                parentFile?.mkdirs()
                writeBytes(w13MakePngBytes(8, 8))
            }
            File(projDir, "src/androidMain/res/drawable/dup_item.xml").apply {
                parentFile?.mkdirs()
                writeText("<shape/>")
            }
            // ABI .so in build/bin/androidNativeArm64
            File(projDir, "build/bin/androidNativeArm64/debugShared/libgenericui.so").apply {
                parentFile?.mkdirs()
                writeBytes(byteArrayOf(0x7F, 0x45, 0x4C, 0x46))
            }
            // Legacy outputs/apk & stale output/secondary apk to exercise cleanup
            File(projDir, "build/outputs/apk/legacy.apk").apply { parentFile?.mkdirs(); writeBytes(byteArrayOf(1)) }
            val outDir = File(projDir, "build/dist/apk").apply {
                mkdirs()
                File(this, "old.apk").writeBytes(byteArrayOf(1))
                File(this, "old.apk.idsig").writeBytes(byteArrayOf(1))
            }
            val secDir = File(projDir, "build/dist/secondary").apply {
                mkdirs()
                File(this, "sec-old.apk").writeBytes(byteArrayOf(1))
            }

            val task = appProj.tasks.register("w13PackageApkFull", GenericUiPackageAndroidApkTask::class.java).get().apply {
                androidEnabled.set(true)
                buildVariant.set("production")
                baseName.set("W13App")
                appId.set("com.w13.app")
                appVersion.set("2.1.0")
                compileSdk.set(35)
                pageSize16Kb.set(true)
                manifestFile.set(manifest)
                outputDirectory.set(outDir)
                secondaryOutputDirectory.set(secDir)
                enabledGenericUiModulePaths.set(listOf(":GenericUI:common", "GenericUI:common", ":app"))
                includedBuildRootPaths.set(listOf(rootDir.absolutePath))
            }

            // Mock processExecutorForTesting for aapt2 compile, aapt2 link, d8, zipalign, keytool, apksigner
            task.processExecutorForTesting = { cmd ->
                val joined = cmd.joinToString(" ")
                when {
                    cmd.contains("compile") -> {
                        val oIdx = cmd.indexOf("-o")
                        if (oIdx >= 0 && oIdx + 1 < cmd.size) {
                            File(cmd[oIdx + 1]).apply { parentFile?.mkdirs(); writeBytes(byteArrayOf(1, 2, 3)) }
                        }
                        0 to "ok"
                    }
                    cmd.contains("link") -> {
                        val oIdx = cmd.indexOf("-o")
                        if (oIdx >= 0 && oIdx + 1 < cmd.size) {
                            val apFile = File(cmd[oIdx + 1]).apply { parentFile?.mkdirs() }
                            ZipOutputStream(apFile.outputStream().buffered()).use { zos ->
                                zos.putNextEntry(ZipEntry("AndroidManifest.xml"))
                                zos.write(byteArrayOf(3, 0, 8, 0))
                                zos.closeEntry()
                                val arsc = byteArrayOf(2, 0, 12, 0)
                                val ze = ZipEntry("resources.arsc").apply {
                                    method = ZipEntry.STORED
                                    size = arsc.size.toLong()
                                    compressedSize = arsc.size.toLong()
                                    crc = CRC32().apply { update(arsc) }.value
                                }
                                zos.putNextEntry(ze); zos.write(arsc); zos.closeEntry()
                            }
                        }
                        val javaIdx = cmd.indexOf("--java")
                        if (javaIdx >= 0 && javaIdx + 1 < cmd.size) {
                            val rDir = File(cmd[javaIdx + 1], "com/w13/app").apply { mkdirs() }
                            File(rDir, "R.java").writeText("package com.w13.app; public final class R { public static final int id = 1; }")
                        }
                        0 to "ok"
                    }
                    (joined.contains("com.android.tools.r8.D8") || joined.contains("com.android.tools.r8.R8")) -> {
                        val argsFile = File(cmd.last().removePrefix("@"))
                        val lines = argsFile.readLines()
                        val mapIdx = lines.indexOf("--pg-map-output")
                        if (mapIdx >= 0 && mapIdx + 1 < lines.size) {
                            File(lines[mapIdx + 1]).apply { parentFile?.mkdirs(); writeText("# mapping\n") }
                        }
                        val outIdx = lines.indexOf("--output")
                        val dexOut = File(lines[outIdx + 1]).apply { mkdirs() }
                        val descriptors = listOf(
                            "Lcom/w13/app/MainActivity;",
                            "Lcom/nexustools/genericui/android/GenericUiAndroidApplication;",
                            "Lcom/nexustools/genericui/android/GenericUiFragmentActivity;",
                            "Lcom/nexustools/genericui/android/AndroidNativeFactory;",
                            "Lcom/nexustools/genericui/core/GenericUI;",
                            "Lcom/nexustools/genericui/component/fragment/Fragment;"
                        ).joinToString("")
                        File(dexOut, "classes.dex").writeBytes(descriptors.toByteArray(Charsets.ISO_8859_1))
                        0 to "ok"
                    }
                    cmd.first().contains("zipalign") -> {
                        if (cmd.contains("-P")) {
                            // Force fallback to -p 4
                            1 to "unknown option -P"
                        } else {
                            File(cmd.last()).apply { parentFile?.mkdirs(); writeBytes(byteArrayOf(0x50, 0x4B, 0x03, 0x04)) }
                            0 to "ok"
                        }
                    }
                    cmd.contains("-genkeypair") -> {
                        val ksIdx = cmd.indexOf("-keystore")
                        if (ksIdx >= 0 && ksIdx + 1 < cmd.size) {
                            File(cmd[ksIdx + 1]).apply { parentFile?.mkdirs(); writeBytes(byteArrayOf(1, 2, 3)) }
                        }
                        0 to "ok"
                    }
                    cmd.contains("sign") -> {
                        if (cmd.contains("--alignment-preserved")) {
                            1 to "unrecognized option --alignment-preserved"
                        } else {
                            val outIdx = cmd.indexOf("--out")
                            File(cmd[outIdx + 1]).apply { parentFile?.mkdirs(); writeBytes(byteArrayOf(0x50, 0x4B, 0x03, 0x04, 1, 2)) }
                            0 to "ok"
                        }
                    }
                    else -> 0 to "ok"
                }
            }

            // Only invoke full packageApk() if ANDROID_HOME/SDK or local.properties resolves to our fake SDK:
            // Note: resolveAndroidSdkDir checks env ANDROID_HOME first, so let's verify before calling packageApk()!
            val taskCls = GenericUiPackageAndroidApkTask::class.java
            val resolveSdk = taskCls.getDeclaredMethod("resolveAndroidSdkDir", File::class.java).apply { isAccessible = true }
            val resolvedSdk = resolveSdk.invoke(task, rootDir) as File
            if (resolvedSdk.canonicalFile == sdkDir.canonicalFile) {
                task.packageApk()
                expect(File(outDir, "W13App-production.apk").isFile).toBe(true)
                expect(File(secDir, "W13App-production.apk").isFile).toBe(true)
                expect(File(projDir, "build/outputs/apk").exists()).toBe(false)
            } else {
                // Exercise packaging pipeline helpers directly when host ANDROID_HOME overrides local.properties
                val resolveBt = taskCls.getDeclaredMethod("resolveBuildTools", File::class.java, Int::class.javaPrimitiveType)
                    .apply { isAccessible = true }
                val sdkTools = resolveBt.invoke(task, sdkDir, 35)
                expect(sdkTools != null).toBe(true)

                val workDir = File(tempDir, "manual-work").apply { mkdirs() }
                val collectApp = taskCls.getDeclaredMethod("collectAppClassesJar", File::class.java, File::class.java)
                    .apply { isAccessible = true }
                val appJar = collectApp.invoke(task, appProj.layout.buildDirectory.asFile.get(), workDir) as File
                expect(appJar.isFile).toBe(true)

                val resolveRt = taskCls.getDeclaredMethod("resolveRuntimeJarsAndAars", File::class.java, File::class.java)
                    .apply { isAccessible = true }
                val rtPair = resolveRt.invoke(task, workDir, rootDir) as Pair<*, *>
                expect((rtPair.first as List<*>).isNotEmpty()).toBe(true)
                expect((rtPair.second as List<*>).isNotEmpty()).toBe(true)

                val extractM = taskCls.getDeclaredMethod("extractAars", List::class.java, File::class.java)
                    .apply { isAccessible = true }
                val exAars = extractM.invoke(task, listOf(materialAar), File(workDir, "aars")) as List<*>

                val stagedDir = File(workDir, "staged-res").apply { mkdirs() }
                val stageM = taskCls.getDeclaredMethod(
                    "stageAppResources",
                    File::class.java,
                    File::class.java,
                    File::class.java,
                    File::class.java,
                    List::class.java
                ).apply { isAccessible = true }
                stageM.invoke(task, projDir, null, null, stagedDir, exAars)
                expect(File(stagedDir, "drawable/icon.xml").isFile).toBe(true)

                val compileResM = taskCls.getDeclaredMethod(
                    "compileResourcesWithAapt2",
                    File::class.java,
                    List::class.java,
                    File::class.java,
                    File::class.java
                ).apply { isAccessible = true }
                val compDir = File(workDir, "compiled-res").apply { mkdirs() }
                val aapt2File = File(btDir, if (isWin) "aapt2.exe" else "aapt2")
                val flataPair = compileResM.invoke(task, aapt2File, exAars, stagedDir, compDir) as Pair<*, *>
                expect(flataPair.second != null).toBe(true)

                val linkResM = taskCls.getDeclaredMethod(
                    "linkResourcesWithAapt2",
                    File::class.java,
                    File::class.java,
                    File::class.java,
                    String::class.java,
                    Int::class.javaPrimitiveType,
                    String::class.java,
                    Int::class.javaPrimitiveType,
                    Int::class.javaPrimitiveType,
                    List::class.java,
                    List::class.java,
                    File::class.java,
                    File::class.java,
                    File::class.java,
                    File::class.java
                ).apply { isAccessible = true }
                val rJavaOut = File(workDir, "r-java").apply { mkdirs() }
                val linkedOut = File(workDir, "linked.ap_")
                linkResM.invoke(
                    task,
                    aapt2File,
                    File(sdkDir, "platforms/android-35.1/android.jar"),
                    manifest,
                    "com.w13.app",
                    1,
                    "2.1.0",
                    24,
                    35,
                    exAars,
                    flataPair.first as List<*>,
                    flataPair.second as File?,
                    rJavaOut,
                    linkedOut,
                    workDir
                )
                expect(linkedOut.isFile).toBe(true)

                val runD8M = taskCls.getDeclaredMethod(
                    "runD8",
                    File::class.java,
                    File::class.java,
                    Int::class.javaPrimitiveType,
                    Boolean::class.javaPrimitiveType,
                    File::class.java,
                    File::class.java,
                    File::class.java
                ).apply { isAccessible = true }
                val dexOut = File(workDir, "dex").apply { mkdirs() }
                runD8M.invoke(
                    task,
                    File(btDir, "lib/d8.jar"),
                    File(sdkDir, "platforms/android-35.1/android.jar"),
                    24,
                    true,
                    reqJar,
                    dexOut,
                    workDir
                )
                expect(File(dexOut, "classes.dex").isFile).toBe(true)
            }

            // Directly verify helper methods for missed branches:
            val extractAars = taskCls.getDeclaredMethod("extractAars", List::class.java, File::class.java)
                .apply { isAccessible = true }
            val badAar = File(tempDir, "corrupt.aar").apply { writeBytes(byteArrayOf(1, 2, 3)) }
            val extractedList = extractAars.invoke(task, listOf(materialAar, badAar), File(tempDir, "aars-ex")) as List<*>
            expect(extractedList.size).toBe(2)

            // aarLibraryCandidates duplicate packageName & null manifest
            val aarCands = taskCls.getDeclaredMethod("aarLibraryCandidates", List::class.java, MutableSet::class.java)
                .apply { isAccessible = true }
            val dupAar = GenericUiPackageAndroidApkTask.ExtractedAar(
                name = "dup",
                packageName = "com.google.android.material",
                classesJars = emptyList(),
                resDir = null,
                assetsDir = null,
                jniDir = null,
                manifestFile = File(tempDir, "fake-mf.xml").apply { writeText("<manifest/>") }
            )
            val seenPkgs = hashSetOf("com.google.android.material")
            val candsRes = aarCands.invoke(task, listOf(extractedList[1], dupAar), seenPkgs) as List<*>
            expect(candsRes).toEqual(emptyList<Any>())

            // validateManifestResourceReferences throws GradleException on missing ref
            val valMf = taskCls.getDeclaredMethod(
                "validateManifestResourceReferences",
                File::class.java,
                File::class.java,
                List::class.java
            ).apply { isAccessible = true }
            val badMf = File(tempDir, "bad-ref-manifest.xml").apply {
                writeText("""<manifest><application android:icon="@drawable/missing_icon"/></manifest>""")
            }
            val valErr = w13AndUnwrap {
                valMf.invoke(task, badMf, File(tempDir, "empty-staged").apply { mkdirs() }, emptyList<Any>())
            }
            expect(valErr is GradleException).toBe(true)

            // sanitizeAndroidResFileStem
            val sanitizeStem = taskCls.getDeclaredMethod("sanitizeAndroidResFileStem", String::class.java)
                .apply { isAccessible = true }
            expect(sanitizeStem.invoke(task, "   ")).toBe("res_item")
            expect(sanitizeStem.invoke(task, "123icon")).toBe("_123icon")

            // resolveExistingOrSiblingArtifact (compile -> runtime sibling)
            val resolveSibling = taskCls.getDeclaredMethod("resolveExistingOrSiblingArtifact", File::class.java)
                .apply { isAccessible = true }
            val compileClasses = File(tempDir, "sib/intermediates/compile_library_classes_jar/androidMain/bundleAndroidMainClassesToCompileJar/classes.jar")
            val runtimeClasses = File(tempDir, "sib/intermediates/runtime_library_classes_jar/androidMain/bundleAndroidMainClassesToRuntimeJar/classes.jar").apply {
                parentFile?.mkdirs()
                writeBytes(byteArrayOf(1, 2, 3))
            }
            val sibRes = resolveSibling.invoke(task, compileClasses) as File?
            expect(sibRes?.canonicalFile).toEqual(runtimeClasses.canonicalFile)

            // verifyRequiredClassesInMergedJarAndDex missing JAR / missing class / missing DEX
            val missingJarErr = w13AndUnwrap {
                task.verifyRequiredClassesInMergedJarAndDex(
                    manifest,
                    "com.w13.app",
                    File(tempDir, "missing.jar"),
                    File(tempDir, "no-dex"),
                    true
                )
            }
            expect(missingJarErr is GradleException).toBe(true)

            val missingClsErr = w13AndUnwrap {
                task.verifyRequiredClassesInMergedJarAndDex(
                    manifest,
                    "com.w13.app",
                    reqJar,
                    File(tempDir, "no-dex"),
                    true
                )
            }
            expect(missingClsErr is GradleException).toBe(true)

            // compareVersionStrings
            val cmpVer = taskCls.getDeclaredMethod("compareVersionStrings", String::class.java, String::class.java)
                .apply { isAccessible = true }
            expect((cmpVer.invoke(task, "35.0.1", "35.0") as Int) > 0).toBe(true)
            expect(cmpVer.invoke(task, "35", "35")).toBe(0)

            // buildMergedProgramJar with corrupt jar
            val buildMerged = taskCls.getDeclaredMethod("buildMergedProgramJar", List::class.java, File::class.java)
                .apply { isAccessible = true }
            val mergedOut = File(tempDir, "merged-prog.jar")
            buildMerged.invoke(task, listOf(reqJar, badAar, File(tempDir, "nonexistent.jar")), mergedOut)
            expect(mergedOut.isFile && mergedOut.length() > 0L).toBe(true)

            // assembleUnsignedApk with alignSoTo16Kb = false and abiFilter = "arm64-v8a"
            val linkedAp = File(tempDir, "linked-only.ap_").apply {
                ZipOutputStream(outputStream().buffered()).use { zos ->
                    zos.putNextEntry(ZipEntry("AndroidManifest.xml")); zos.write(byteArrayOf(3, 0, 8, 0)); zos.closeEntry()
                }
            }
            val dexDir = File(tempDir, "dex-only").apply {
                mkdirs()
                File(this, "classes.dex").writeBytes(byteArrayOf(1, 2, 3))
            }
            val unsigned2 = File(tempDir, "unsigned-4k.apk")
            task.assembleUnsignedApk(
                linkedApFile = linkedAp,
                dexOutDir = dexDir,
                rootDir = rootDir,
                buildDir = appProj.layout.buildDirectory.asFile.get(),
                extractedAars = emptyList(),
                allInputJars = listOf(reqJar, badAar),
                abiFilter = "arm64-v8a",
                unsignedApk = unsigned2,
                alignSoTo16Kb = false
            )
            ZipFile(unsigned2).use { zf ->
                expect(zf.getEntry("META-INF/services/com.w13.Svc") != null).toBe(true)
                expect(zf.getEntry("com/w13/app/app.kotlin_builtins") != null).toBe(true)
            }
        } finally {
            if (origUserHome != null) System.setProperty("user.home", origUserHome)
            Files.deleteIfExists(File(tempDir, "fake-user-home/.gradle").toPath())
            tempDir.deleteRecursively()
        }
    }
}
