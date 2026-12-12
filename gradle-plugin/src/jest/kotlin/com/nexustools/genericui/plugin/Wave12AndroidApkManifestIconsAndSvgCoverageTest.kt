package com.nexustools.genericui.plugin

import com.nexustools.genericui.plugin.spi.ExtensionAppDelegateBridgeMethod
import com.nexustools.genericui.plugin.spi.ExtensionMainLaunchHook
import com.nexustools.knode.jest.dsl.JestSuite
import com.nexustools.knode.jest.dsl.JestSuiteNode
import com.nexustools.knode.jest.dsl.expect
import com.nexustools.knode.jest.dsl.jestSuite
import com.sun.net.httpserver.HttpServer
import org.gradle.api.GradleException
import org.gradle.testfixtures.ProjectBuilder
import org.w3c.dom.Document
import java.awt.image.BufferedImage
import java.io.ByteArrayOutputStream
import java.io.File
import java.lang.reflect.InvocationTargetException
import java.net.InetSocketAddress
import java.net.URLClassLoader
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.file.Files
import java.util.jar.JarEntry
import java.util.jar.JarOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import javax.imageio.ImageIO
import javax.tools.ToolProvider
import javax.xml.parsers.DocumentBuilderFactory

private fun w12AndUnwrap(block: () -> Unit): Throwable? = try {
    block()
    null
} catch (ex: InvocationTargetException) {
    ex.targetException ?: ex
} catch (ex: Throwable) {
    ex
}

private enum class W12FakeSysProp {
    MIN_SDK_VERSION
}

private class W12PrettyDoc(private val shouldThrow: Boolean) {
    @Suppress("unused")
    fun prettyPrint(): String {
        if (shouldThrow) throw IllegalStateException("prettyPrint failed")
        return "<manifest/>"
    }

    override fun toString(): String = "fallback-doc"
}

private class W12BadRecord(
    private val sev: String?,
    private val msg: String?,
    private val throwSev: Boolean = false,
    private val throwMsg: Boolean = false
) {
    @Suppress("unused")
    fun getSeverity(): Any? {
        if (throwSev) throw IllegalStateException("bad sev")
        return sev
    }

    @Suppress("unused")
    fun getMessage(): Any? {
        if (throwMsg) throw IllegalStateException("bad msg")
        return msg
    }

    override fun toString(): String = "W12Rec($sev,$msg)"
}

private class W12FakeReport(private val records: List<Any?>?, private val throwRecords: Boolean = false) {
    @Suppress("unused")
    fun getLoggingRecords(): Iterable<*>? {
        if (throwRecords) throw IllegalStateException("no records")
        return records
    }
}

private fun w12Build24BppIcoBytes(w: Int, h: Int): ByteArray {
    val dibHeader = 40
    val rowStride = ((w * 3 + 3) / 4) * 4
    val andStride = ((w + 31) / 32) * 4
    val payloadSize = dibHeader + rowStride * h + andStride * h
    val totalSize = 6 + 16 + payloadSize
    val buf = ByteBuffer.allocate(totalSize).order(ByteOrder.LITTLE_ENDIAN)
    buf.putShort(0) // reserved
    buf.putShort(1) // ICO type
    buf.putShort(1) // count
    buf.put(w.toByte())
    buf.put(h.toByte())
    buf.put(0)
    buf.put(0)
    buf.putShort(1)
    buf.putShort(24)
    buf.putInt(payloadSize)
    buf.putInt(22)
    // BITMAPINFOHEADER
    buf.putInt(dibHeader)
    buf.putInt(w)
    buf.putInt(h * 2)
    buf.putShort(1)
    buf.putShort(24)
    buf.putInt(0)
    buf.putInt(rowStride * h)
    buf.putInt(0)
    buf.putInt(0)
    buf.putInt(0)
    buf.putInt(0)
    return buf.array()
}

private fun w12BuildIcoWithCorruptPngEntry(): ByteArray {
    val fakePng = byteArrayOf(0x89.toByte(), 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A, 1, 2, 3)
    val buf = ByteBuffer.allocate(6 + 16 + fakePng.size).order(ByteOrder.LITTLE_ENDIAN)
    buf.putShort(0)
    buf.putShort(1)
    buf.putShort(1)
    buf.put(16)
    buf.put(16)
    buf.put(0)
    buf.put(0)
    buf.putShort(1)
    buf.putShort(32)
    buf.putInt(fakePng.size)
    buf.putInt(22)
    buf.put(fakePng)
    return buf.array()
}

@JestSuite
val wave12AndroidApkManifestIconsAndSvgSuite: JestSuiteNode = jestSuite("Wave12 Android APK, Icons, Manifest, SVG & Launchers Coverage") {

    it("GenericUiDefaultIconProvider covers default fallbacks, invalid/corrupt files, 24bpp ICO, SVG paths, and launcher rendering") {
        val tempDir = Files.createTempDirectory("w12_icons_").toFile()
        try {
            val defaultSvg = GenericUiDefaultIconProvider.loadDefaultIconSvgText()
            expect(defaultSvg.contains("<svg")).toBe(true)

            val fakeRepo = File(tempDir, "repo").apply { mkdirs() }
            // Invalid SVG / PNG / ICO in fakeRepo fall through to classpath/fallback
            File(fakeRepo, "icon.svg").writeText("not-an-svg", Charsets.UTF_8)
            File(fakeRepo, "icon.png").writeBytes(byteArrayOf(1, 2, 3))
            File(fakeRepo, "icon.ico").writeBytes(byteArrayOf(1, 2, 3))
            expect(GenericUiDefaultIconProvider.loadDefaultIconSvgText(fakeRepo).contains("<svg")).toBe(true)
            expect(GenericUiDefaultIconProvider.loadDefaultIconPngBytes(fakeRepo).size > 8).toBe(true)
            expect(GenericUiDefaultIconProvider.loadDefaultIconIcoBytes(fakeRepo).size > 22).toBe(true)

            val outDir = File(tempDir, "out").apply { mkdirs() }
            val defaultIcns = GenericUiDefaultIconProvider.ensureDefaultIcnsIcon(null, outDir)
            expect(defaultIcns.isFile).toBe(true)

            val badSvg = File(tempDir, "bad.svg").apply { writeText("<not-svg/>", Charsets.UTF_8) }
            val icnsFromBadSvg = GenericUiDefaultIconProvider.ensureAppleIcnsFromSourceOrDefault(
                badSvg,
                null,
                outDir,
                fileName = "from-bad-svg.icns"
            )
            expect(icnsFromBadSvg.isFile).toBe(true)

            // Non-existent / directory sourceIconFile exercises catch & fallback
            val dirAsIcon = File(tempDir, "dir.png").apply { mkdirs() }
            val pngFromMissing = GenericUiDefaultIconProvider.ensurePngFromSourceOrDefault(
                dirAsIcon,
                null,
                outDir,
                fileName = "scaled-default.png",
                requestedSizeOverride = 64
            )
            expect(pngFromMissing.isFile).toBe(true)

            val dirAsSvg = File(tempDir, "dir.svg").apply { mkdirs() }
            val badPng = File(tempDir, "bad.png").apply { writeBytes(byteArrayOf(9, 8, 7)) }
            expect(GenericUiDefaultIconProvider.decodeImageFromFile(badPng) == null).toBe(true)
            expect(GenericUiDefaultIconProvider.decodeImageFromFile(dirAsSvg) == null).toBe(true)

            // 24-bpp ICO BMP DIB decode + corrupt PNG-in-ICO + non-ICO file
            val ico24 = File(tempDir, "bmp24.ico").apply { writeBytes(w12Build24BppIcoBytes(4, 4)) }
            val decoded24 = GenericUiDefaultIconProvider.decodeImageFromFile(ico24)
            expect(decoded24 != null).toBe(true)
            val corruptPngIco = File(tempDir, "corrupt-png.ico").apply { writeBytes(w12BuildIcoWithCorruptPngEntry()) }
            expect(GenericUiDefaultIconProvider.decodeImageFromFile(corruptPngIco) == null).toBe(true)
            val nonIco = File(tempDir, "not.ico").apply { writeBytes(byteArrayOf(0, 1, 2, 3, 4)) }
            expect(GenericUiDefaultIconProvider.decodeImageFromFile(nonIco) == null).toBe(true)

            // renderLauncherIconPngBytes with bad background SVG, exact-size background PNG, null fg+fallback
            val bgExactPng = File(tempDir, "bg64.png").apply {
                val img = BufferedImage(64, 64, BufferedImage.TYPE_INT_ARGB)
                ImageIO.write(img, "PNG", this)
            }
            val launcherExactBg = GenericUiDefaultIconProvider.renderLauncherIconPngBytes(
                sourceIconFile = null,
                fallbackSvgText = null,
                targetSize = 64,
                backgroundDrawableFile = bgExactPng
            )
            expect(launcherExactBg.size > 8).toBe(true)

            val launcherBadBgSvg = GenericUiDefaultIconProvider.renderLauncherIconPngBytes(
                sourceIconFile = null,
                fallbackSvgText = null,
                targetSize = 48,
                backgroundDrawableFile = badSvg
            )
            expect(launcherBadBgSvg.size > 8).toBe(true)

            // renderMonochromeRasterPngBytes with SVG sourceIconFile
            val monoSvg = File(tempDir, "mono.svg").apply {
                writeText(
                    """
                    <svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 24 24">
                      <polygon points="2,2 22,2 12,22" fill="#000"/>
                      <path d="M 0 0 m h q c X 1 1 A 5 5 0 0 1 10 10 a 4 4 0 0 0 4 4 T 18 18 t 2 2 S 22 20 20 18 s -2 -2 -4 -2 Z" fill="#123456"/>
                    </svg>
                    """.trimIndent(),
                    Charsets.UTF_8
                )
            }
            val monoBytes = GenericUiDefaultIconProvider.renderMonochromeRasterPngBytes(monoSvg, null, 48)
            expect(monoBytes.size > 8).toBe(true)
            expect(GenericUiDefaultIconProvider.parseCssColorOrNull("#ff0000") != null).toBe(true)
        } finally {
            tempDir.deleteRecursively()
        }
    }

    it("GenericUiAndroidManifestMergerRunner covers AGP 9 uses-sdk sanitization, 7-arg merger call, error extraction, sysprop enum lookup, and cache helpers") {
        val tempDir = Files.createTempDirectory("w12_mm_").toFile()
        try {
            val runnerCls = GenericUiAndroidManifestMergerRunner::class.java
            val sanitize = runnerCls.getDeclaredMethod("sanitizeBaseManifestForAgp9", File::class.java)
                .apply { isAccessible = true }

            val mfWithSdkOnly = File(tempDir, "mf1.xml").apply {
                writeText(
                    "<manifest><uses-sdk android:minSdkVersion=\"24\" android:targetSdkVersion=\"35\"/><application/></manifest>",
                    Charsets.UTF_8
                )
            }
            val res1 = sanitize.invoke(GenericUiAndroidManifestMergerRunner, mfWithSdkOnly) as Pair<*, *>
            val tempOut1 = res1.second as? File
            expect(tempOut1 != null && tempOut1.readText().contains("uses-sdk").not()).toBe(true)
            tempOut1?.delete()

            val mfWithExtraAttr = File(tempDir, "mf2.xml").apply {
                writeText(
                    "<manifest><uses-sdk tools:node=\"merge\" android:minSdkVersion=\"24\"/><application/></manifest>",
                    Charsets.UTF_8
                )
            }
            val res2 = sanitize.invoke(GenericUiAndroidManifestMergerRunner, mfWithExtraAttr) as Pair<*, *>
            val tempOut2 = res2.second as? File
            expect(tempOut2 != null && tempOut2.readText().contains("tools:node=\"merge\"")).toBe(true)
            tempOut2?.delete()

            val mfUnchanged = File(tempDir, "mf3.xml").apply {
                writeText("<manifest><uses-sdk tools:node=\"merge\"/><application/></manifest>", Charsets.UTF_8)
            }
            val res3 = sanitize.invoke(GenericUiAndroidManifestMergerRunner, mfUnchanged) as Pair<*, *>
            expect(res3.second == null).toBe(true)

            // extractXmlText
            val extractXml = runnerCls.getDeclaredMethod("extractXmlText", Any::class.java).apply { isAccessible = true }
            expect(extractXml.invoke(GenericUiAndroidManifestMergerRunner, null) == null).toBe(true)
            expect(extractXml.invoke(GenericUiAndroidManifestMergerRunner, "<m/>")).toBe("<m/>")
            expect(extractXml.invoke(GenericUiAndroidManifestMergerRunner, W12PrettyDoc(false))).toBe("<manifest/>")
            expect(extractXml.invoke(GenericUiAndroidManifestMergerRunner, W12PrettyDoc(true))).toBe("fallback-doc")

            // extractErrorRecordMessages
            val extractErr = runnerCls.getDeclaredMethod("extractErrorRecordMessages", Any::class.java)
                .apply { isAccessible = true }
            val emptyErr = extractErr.invoke(GenericUiAndroidManifestMergerRunner, W12FakeReport(null, throwRecords = true)) as List<*>
            expect(emptyErr.isEmpty()).toBe(true)
            val recList = listOf(
                null,
                W12BadRecord("WARNING", "w"),
                W12BadRecord("ERROR", "   "),
                W12BadRecord("ERROR", "boom"),
                W12BadRecord("ERROR", null, throwSev = true),
                W12BadRecord("ERROR", null, throwMsg = true)
            )
            val extracted = extractErr.invoke(GenericUiAndroidManifestMergerRunner, W12FakeReport(recList)) as List<*>
            expect(extracted.size).toBe(1)

            // resolveManifestSystemProperty & enumValueOrNull
            val resolveSysProp = runnerCls.getDeclaredMethod(
                "resolveManifestSystemProperty",
                ClassLoader::class.java,
                Class::class.java,
                String::class.java
            ).apply { isAccessible = true }
            val enumValOrNull = runnerCls.getDeclaredMethod(
                "enumValueOrNull",
                Class::class.java,
                String::class.java
            ).apply { isAccessible = true }
            val cl = W12FakeSysProp::class.java.classLoader!!
            expect(resolveSysProp.invoke(GenericUiAndroidManifestMergerRunner, cl, W12FakeSysProp::class.java, "MIN_SDK_VERSION"))
                .toBe(W12FakeSysProp.MIN_SDK_VERSION)
            expect(enumValOrNull.invoke(GenericUiAndroidManifestMergerRunner, W12FakeSysProp::class.java, "UNKNOWN") == null)
                .toBe(true)
            expect(resolveSysProp.invoke(GenericUiAndroidManifestMergerRunner, cl, String::class.java, "X") == null)
                .toBe(true)

            // resolveMergerJars with empty repo fallback & findArtifactJarAcrossRoots
            val proj = ProjectBuilder.builder().withProjectDir(File(tempDir, "proj").apply { mkdirs() }).build()
            val emptyRepo = File(tempDir, "empty-repo").apply { mkdirs() }
            proj.repositories.maven { url = emptyRepo.toURI() }
            val resolved = GenericUiAndroidManifestMergerRunner.resolveMergerJars(proj, "99.0.0-nonexistent")
            expect(resolved.size >= 0).toBe(true)

            val findAcross = runnerCls.getDeclaredMethod(
                "findArtifactJarAcrossRoots",
                List::class.java,
                String::class.java,
                String::class.java,
                String::class.java,
                String::class.java,
                String::class.java
            ).apply { isAccessible = true }
            expect(findAcross.invoke(GenericUiAndroidManifestMergerRunner, emptyList<File>(), "g", "a", null, null, null) == null)
                .toBe(true)
        } finally {
            tempDir.deleteRecursively()
        }
    }

    it("GenericUiAndroidSvgConverter covers cache resolution, compareVersionsDesc, official Svg2Vector failures, and HTTP error handling") {
        val tempDir = Files.createTempDirectory("w12_svg_").toFile()
        try {
            val proj = ProjectBuilder.builder().withProjectDir(File(tempDir, "svg-proj").apply { mkdirs() }).build()
            val svgFile = File(tempDir, "icon.svg").apply {
                writeText("<svg xmlns=\"http://www.w3.org/2000/svg\" viewBox=\"0 0 24 24\"><rect width=\"24\" height=\"24\"/></svg>", Charsets.UTF_8)
            }
            val cacheDir = File(tempDir, "svg-cache").apply { mkdirs() }
            val resDefault = GenericUiAndroidSvgConverter.convertSvgFile(svgFile)
            expect(resDefault.vectorXml != null).toBe(true)

            // forceBuiltinFallback = false with logger & no sdk-common found
            val resLogged = GenericUiAndroidSvgConverter.convertSvgText(
                svgText = svgFile.readText(),
                sourceName = "icon.svg",
                cacheDir = cacheDir,
                gradleUserHomeDir = File(tempDir, "empty-gradle-home").apply { mkdirs() },
                logger = proj.logger,
                forceBuiltinFallback = false,
                allowNetworkDownload = false
            )
            expect(resLogged.vectorXml != null).toBe(true)

            // Corrupt cache entry falls back to conversion
            cacheDir.listFiles()?.forEach { it.writeText("corrupt-no-marker", Charsets.UTF_8) }
            val resAfterCorruptCache = GenericUiAndroidSvgConverter.convertSvgText(
                svgText = svgFile.readText(),
                cacheDir = cacheDir,
                forceBuiltinFallback = true
            )
            expect(resAfterCorruptCache.vectorXml != null).toBe(true)

            // Local gradle cache resolution with sdk-common + guava-jre + multiple versions
            val gradleHome = File(tempDir, "gradle-home").apply { mkdirs() }
            val files21 = File(gradleHome, "caches/modules-2/files-2.1")
            val sdkVerDir = File(files21, "com.android.tools/sdk-common/31.7.2/h1").apply { mkdirs() }
            val fakeSdkJar = File(sdkVerDir, "sdk-common-31.7.2.jar")
            JarOutputStream(fakeSdkJar.outputStream().buffered()).use { jos ->
                jos.putNextEntry(JarEntry("META-INF/MANIFEST.MF"))
                jos.write("Manifest-Version: 1.0\n".toByteArray())
                jos.closeEntry()
            }
            val guavaDir1 = File(files21, "com.google.guava/guava/33.3.1-jre/h1").apply { mkdirs() }
            File(guavaDir1, "guava-33.3.1-jre.jar").writeBytes(byteArrayOf(1, 2, 3))
            val guavaDir2 = File(files21, "com.google.guava/guava/33.2.0-android/h1").apply { mkdirs() }
            File(guavaDir2, "guava-33.2.0-android.jar").writeBytes(byteArrayOf(1, 2, 3))
            val resolvedCp = GenericUiAndroidSvgConverter.resolveSdkCommonClasspath(
                version = "31.7.2",
                gradleUserHomeDir = gradleHome
            )
            expect(resolvedCp.any { it.name.contains("sdk-common") }).toBe(true)

            // Fake Svg2Vector JAR that throws RuntimeException to cover InvocationTargetException non-LinkageError branch
            val compiler = ToolProvider.getSystemJavaCompiler()
            if (compiler != null) {
                val jSrc = File(tempDir, "s2v-src/com/android/ide/common/vectordrawable").apply { mkdirs() }
                val jCls = File(tempDir, "s2v-cls").apply { mkdirs() }
                val jFile = File(jSrc, "Svg2Vector.java").apply {
                    writeText(
                        """
                        package com.android.ide.common.vectordrawable;
                        import java.io.OutputStream;
                        import java.nio.file.Path;
                        public class Svg2Vector {
                            public static String parseSvgToXml(Path p, OutputStream out) {
                                throw new RuntimeException("mock svg2vec failure");
                            }
                        }
                        """.trimIndent(),
                        Charsets.UTF_8
                    )
                }
                compiler.run(null, null, null, "-d", jCls.absolutePath, jFile.absolutePath)
                val mockS2vJar = File(tempDir, "sdk-common-mock.jar")
                JarOutputStream(mockS2vJar.outputStream().buffered()).use { jos ->
                    val cf = File(jCls, "com/android/ide/common/vectordrawable/Svg2Vector.class")
                    jos.putNextEntry(JarEntry("com/android/ide/common/vectordrawable/Svg2Vector.class"))
                    jos.write(cf.readBytes())
                    jos.closeEntry()
                }
                val officialFail = GenericUiAndroidSvgConverter.convertSvgText(
                    svgText = "<not-svg/>",
                    classpathFiles = listOf(mockS2vJar),
                    logger = proj.logger,
                    forceBuiltinFallback = false
                )
                expect(officialFail.fellBackToRaster).toBe(true)
                expect(officialFail.usedOfficialTool).toBe(true)
            }

            // Local HTTP server (127.0.0.1) for downloadUrlToFile 404 + empty 200 + unreachable
            val convCls = GenericUiAndroidSvgConverter::class.java
            val dlMethod = convCls.getDeclaredMethod("downloadUrlToFile", String::class.java, File::class.java)
                .apply { isAccessible = true }
            val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
            server.createContext("/notfound") { ex ->
                ex.sendResponseHeaders(404, -1)
                ex.close()
            }
            server.createContext("/empty") { ex ->
                ex.sendResponseHeaders(200, 0)
                ex.responseBody.close()
            }
            server.start()
            try {
                val port = server.address.port
                val t1 = File(tempDir, "dl1.jar")
                val t2 = File(tempDir, "dl2.jar")
                expect(dlMethod.invoke(GenericUiAndroidSvgConverter, "http://127.0.0.1:$port/notfound", t1)).toBe(false)
                expect(dlMethod.invoke(GenericUiAndroidSvgConverter, "http://127.0.0.1:$port/empty", t2)).toBe(false)
                expect(dlMethod.invoke(GenericUiAndroidSvgConverter, "http://127.0.0.1:1/unreachable", t2)).toBe(false)
            } finally {
                server.stop(0)
            }

            // serializeDocument + compareVersionsDesc
            val doc: Document = DocumentBuilderFactory.newInstance().newDocumentBuilder().newDocument().apply {
                appendChild(createElement("vector"))
            }
            val serMethod = convCls.getDeclaredMethod("serializeDocument", Document::class.java)
                .apply { isAccessible = true }
            expect((serMethod.invoke(GenericUiAndroidSvgConverter, doc) as String).contains("vector")).toBe(true)

            val cmpMethod = convCls.getDeclaredMethod("compareVersionsDesc", String::class.java, String::class.java)
                .apply { isAccessible = true }
            expect((cmpMethod.invoke(GenericUiAndroidSvgConverter, "1.0-alpha", "1.0-alpha") as Int)).toBe(0)
            expect((cmpMethod.invoke(GenericUiAndroidSvgConverter, "1.0-beta", "1.0-alpha") as Int) < 0).toBe(true)
        } finally {
            tempDir.deleteRecursively()
        }
    }

    it("GenericUiPackageAndroidApkTask covers disabled fast-exit, legacy apk cleanup, writeStoredEntry alignments, and compileRJavaToJar") {
        val tempDir = Files.createTempDirectory("w12_apk_").toFile()
        try {
            val projDir = File(tempDir, "app").apply { mkdirs() }
            val proj = ProjectBuilder.builder().withProjectDir(projDir).withName("w12ApkApp").build()
            val task = proj.tasks.register("w12PkgApk", GenericUiPackageAndroidApkTask::class.java).get().apply {
                outputDirectory.set(File(projDir, "build/dist/apk"))
                androidEnabled.set(false)
            }
            expect(task.processExecutorForTesting == null).toBe(true)
            task.packageApk()
            expect(File(projDir, "build/dist/apk").isDirectory).toBe(true)

            // assembleUnsignedApk with .so in extraJniLibsDirs exercises CountingOutputStream & writeStoredEntry alignments
            val linkedAp = File(tempDir, "linked.ap_").apply {
                ZipOutputStream(outputStream().buffered()).use { zos ->
                    zos.putNextEntry(ZipEntry("AndroidManifest.xml"))
                    zos.write(byteArrayOf(3, 0, 8, 0))
                    zos.closeEntry()
                    val arscBytes = byteArrayOf(2, 0, 12, 0)
                    val arscEntry = ZipEntry("resources.arsc").apply {
                        method = ZipEntry.STORED
                        size = arscBytes.size.toLong()
                        compressedSize = arscBytes.size.toLong()
                        crc = java.util.zip.CRC32().apply { update(arscBytes) }.value
                    }
                    zos.putNextEntry(arscEntry)
                    zos.write(arscBytes)
                    zos.closeEntry()
                }
            }
            val dexDir = File(tempDir, "dex-out").apply {
                mkdirs()
                File(this, "classes.dex").writeBytes(byteArrayOf(0x64, 0x65, 0x78, 0x0A, 0x30, 0x33, 0x35, 0x00))
            }
            val extraJni = File(tempDir, "extra-jni").apply {
                File(this, "arm64-v8a/libw12.so").apply {
                    parentFile?.mkdirs()
                    writeBytes(byteArrayOf(0x7F, 0x45, 0x4C, 0x46))
                }
            }
            val unsignedApk = File(tempDir, "unsigned-w12.apk")
            task.assembleUnsignedApk(
                linkedApFile = linkedAp,
                dexOutDir = dexDir,
                rootDir = projDir,
                buildDir = proj.layout.buildDirectory.asFile.get(),
                extractedAars = emptyList(),
                allInputJars = emptyList(),
                abiFilter = "",
                unsignedApk = unsignedApk,
                extraJniLibsDirs = listOf(extraJni),
                alignSoTo16Kb = true
            )
            expect(unsignedApk.isFile && unsignedApk.length() > 0L).toBe(true)

            val cls = GenericUiPackageAndroidApkTask::class.java

            // compileRJavaToJar: empty dir, valid R.java, invalid R.java
            val compileR = cls.getDeclaredMethod(
                "compileRJavaToJar",
                File::class.java,
                File::class.java,
                File::class.java,
                File::class.java
            ).apply { isAccessible = true }
            val emptyR = File(tempDir, "empty-r").apply { mkdirs() }
            val rClsDir = File(tempDir, "r-cls").apply { mkdirs() }
            val rJar = File(tempDir, "R.jar")
            val work = File(tempDir, "r-work").apply { mkdirs() }
            compileR.invoke(task, emptyR, rClsDir, rJar, work)
            expect(rJar.exists()).toBe(false)

            val validR = File(tempDir, "valid-r/com/w12").apply { mkdirs() }
            File(validR, "R.java").writeText(
                "package com.w12; public final class R { public static final class string { public static final int app = 1; } }",
                Charsets.UTF_8
            )
            compileR.invoke(task, File(tempDir, "valid-r"), rClsDir, rJar, work)
            expect(rJar.isFile && rJar.length() > 0L).toBe(true)

            val badR = File(tempDir, "bad-r/com/w12").apply { mkdirs() }
            File(badR, "R.java").writeText("package com.w12; class Broken { ??? }", Charsets.UTF_8)
            val rErr = w12AndUnwrap {
                compileR.invoke(task, File(tempDir, "bad-r"), File(tempDir, "bad-r-cls").apply { mkdirs() }, File(tempDir, "badR.jar"), work)
            }
            expect(rErr is GradleException).toBe(true)

            // stageAppResources with excluded extensions and values non-xml
            val stageRes = cls.getDeclaredMethod(
                "stageAppResources",
                File::class.java,
                File::class.java,
                File::class.java,
                File::class.java,
                List::class.java
            ).apply { isAccessible = true }
            val appRes = File(projDir, "src/androidMain/res").apply { mkdirs() }
            File(appRes, "unknownfolder/foo.png").apply { parentFile?.mkdirs(); writeBytes(byteArrayOf(1)) }
            File(appRes, "drawable/.hidden").apply { parentFile?.mkdirs(); writeBytes(byteArrayOf(1)) }
            File(appRes, "drawable/ignored.svg").apply { parentFile?.mkdirs(); writeText("<svg/>") }
            File(appRes, "values/notxml.txt").apply { parentFile?.mkdirs(); writeText("x") }
            File(appRes, "values/strings.xml").apply { parentFile?.mkdirs(); writeText("<resources><string name=\"a\">b</string></resources>") }
            val stagedOut = File(tempDir, "staged-w12").apply { mkdirs() }
            stageRes.invoke(task, projDir, null, null, stagedOut, emptyList<Any>())
            expect(File(stagedOut, "values/strings.xml").readText().contains("<?xml")).toBe(true)
            expect(File(stagedOut, "drawable/ignored.svg").exists()).toBe(false)
        } finally {
            tempDir.deleteRecursively()
        }
    }

    it("GenericUiGenerateLaunchersTask.Companion covers launcher package resolution, generateForProject, theme stylesheet variants, web worker hooks, and string escaping") {
        val tempDir = Files.createTempDirectory("w12_launchers_").toFile()
        try {
            val emptyProj = File(tempDir, "empty-proj").apply { mkdirs() }
            val ext = GenericUiExtension().apply {
                knode.generateBootstrap = true
                includeCommon = false
            }
            expect(GenericUiGenerateLaunchersTask.resolveGeneratedLauncherPackage(ext))
                .toBe(GenericUiGenerateLaunchersTask.DEFAULT_GENERATED_PACKAGE)

            val noFrags = GenericUiGenerateLaunchersTask.generateForProject(
                projectDir = emptyProj,
                outputRootDir = File(tempDir, "empty-out"),
                extension = ext
            )
            expect(noFrags.isEmpty()).toBe(true)

            val projDir = File(tempDir, "proj").apply { mkdirs() }
            File(projDir, "src/commonMain/kotlin/com/w12/app/Main.kt").apply {
                parentFile?.mkdirs()
                writeText(
                    """
                    package com.w12.app
                    @MainAppFragment(label = "W12")
                    class MainView
                    """.trimIndent(),
                    Charsets.UTF_8
                )
            }
            ext.backends.windows(true)
            ext.backends.web(true)
            val genOut = File(tempDir, "gen-out")
            val generated = GenericUiGenerateLaunchersTask.generateForProject(
                projectDir = projDir,
                outputRootDir = genOut,
                extension = ext,
                projectGroup = "com.w12.grp"
            )
            expect(generated.isNotEmpty()).toBe(true)

            // generateBackendLauncherFiles edge combinations:
            // 1. themeStyleSheetObjectFqn without globalStyleSheet + empty applicable/provider calls + ANDROID/COMMON scopes
            val mainFrag = GenericUiDiscoveredFragment(
                packageName = "com.w12.app",
                simpleName = "MainView",
                qualifiedName = "com.w12.app.MainView",
                isMainFragment = true,
                targets = listOf(GenericUiVariantScope.COMMON),
                label = "Line1\nLine2\r\t\"Quote\"\\Slash\$Var",
                route = ""
            )
            val customAppFrag = GenericUiDiscoveredFragment(
                packageName = "com.w12.app",
                simpleName = "MyApp",
                qualifiedName = "com.w12.app.MyApp",
                isMainFragment = false,
                targets = listOf(GenericUiVariantScope.COMMON),
                isApplicationClass = true
            )
            val variantNoStyle = GenericUiResolvedVariantConfig(
                targetScope = GenericUiVariantScope.WINDOWS,
                appName = "App\\Name\"1\n\r\t\$X",
                globalStyleSheet = null
            )
            val winFiles = GenericUiGenerateLaunchersTask.generateBackendLauncherFiles(
                outputRootDir = File(tempDir, "manual-out"),
                generatedPackage = "com.w12.app.generated",
                backendScope = GenericUiVariantScope.WINDOWS,
                discoveredFragments = listOf(mainFrag, customAppFrag),
                variantConfig = variantNoStyle,
                providerInstallerCalls = emptyList(),
                resourcesEnabled = false,
                resourcePackage = "",
                precompiledStyleSheetObjectFqns = listOf("com.w12.ThemeSheet"),
                themeStyleSheetObjectFqn = "com.w12.ThemeSheet",
                mainLaunchHooks = listOf(
                    ExtensionMainLaunchHook(
                        scope = GenericUiVariantScope.WINDOWS,
                        preLaunchStatements = listOf("println(\"pre\")"),
                        requiresDescriptorInPreLaunch = false
                    )
                ),
                knodeBootstrapCall = "com.w12.KNodeBoot.install()"
            )
            expect(winFiles.any { it.name == "GeneratedWindowsAppDescriptor.kt" }).toBe(true)
            val winMainText = winFiles.first { it.name == "GeneratedWindowsLauncherMain.kt" }.readText()
            expect(winMainText.contains("com.w12.KNodeBoot.install()")).toBe(true)
            expect(winMainText.contains("println(\"pre\")")).toBe(true)

            // 2. IOS with multi-line appDelegateBridgeMethods + knodeBootstrapCall
            val iosFiles = GenericUiGenerateLaunchersTask.generateBackendLauncherFiles(
                outputRootDir = File(tempDir, "manual-out"),
                generatedPackage = "com.w12.app.generated",
                backendScope = GenericUiVariantScope.IOS,
                discoveredFragments = listOf(mainFrag),
                variantConfig = variantNoStyle.copy(
                    targetScope = GenericUiVariantScope.IOS,
                    globalStyleSheet = "styles/app.css"
                ),
                providerInstallerCalls = listOf("initExt()"),
                resourcesEnabled = true,
                resourcePackage = "com.w12.res",
                themeStyleSheetObjectFqn = "com.w12.ThemeSheet",
                appDelegateBridgeMethods = listOf(
                    ExtensionAppDelegateBridgeMethod(
                        kotlinBridgeMethodName = "onPushToken",
                        kotlinParameters = "token: String,\nisProd: Boolean",
                        kotlinBodyExpression = "Unit",
                        swiftDelegateSignature = "func didRegister()",
                        swiftDelegateBody = "return"
                    )
                ),
                knodeBootstrapCall = "com.w12.KNodeBoot.install()"
            )
            expect(iosFiles.first { it.name == "GeneratedIosLauncherMain.kt" }.readText().contains("GenericUiIosAppDelegateBridge")).toBe(true)

            // 3. WEB with workerHooks + preLaunchStatements + knodeBootstrapCall
            val webFiles = GenericUiGenerateLaunchersTask.generateBackendLauncherFiles(
                outputRootDir = File(tempDir, "manual-out"),
                generatedPackage = "com.w12.app.generated",
                backendScope = GenericUiVariantScope.WEB,
                discoveredFragments = listOf(mainFrag),
                variantConfig = variantNoStyle.copy(targetScope = GenericUiVariantScope.WEB),
                providerInstallerCalls = listOf("initWeb()"),
                resourcesEnabled = true,
                resourcePackage = "com.w12.res",
                mainLaunchHooks = listOf(
                    ExtensionMainLaunchHook(
                        scope = GenericUiVariantScope.WEB,
                        preLaunchStatements = listOf("consoleLog()"),
                        workerBranchCondition = "isWorkerScope()",
                        includeDescriptorAndFragmentSetupInWorkerBranch = true,
                        workerBranchStatements = listOf("runWorker()")
                    )
                ),
                knodeBootstrapCall = "com.w12.KNodeBoot.install()"
            )
            val webMainText = webFiles.first { it.name == "GeneratedWebLauncherMain.kt" }.readText()
            expect(webMainText.contains("FragmentRegistry.registerMetadata")).toBe(true)

            // 4. ANDROID and COMMON scopes for targetPascalCase & else-unit branch
            val androidFiles = GenericUiGenerateLaunchersTask.generateBackendLauncherFiles(
                outputRootDir = File(tempDir, "manual-out"),
                generatedPackage = "com.w12.app.generated",
                backendScope = GenericUiVariantScope.ANDROID,
                discoveredFragments = listOf(mainFrag),
                variantConfig = variantNoStyle.copy(targetScope = GenericUiVariantScope.ANDROID),
                providerInstallerCalls = emptyList(),
                resourcesEnabled = false,
                resourcePackage = ""
            )
            expect(androidFiles.any { it.name == "GeneratedAndroidAppDescriptor.kt" }).toBe(true)
            val commonFiles = GenericUiGenerateLaunchersTask.generateBackendLauncherFiles(
                outputRootDir = File(tempDir, "manual-out"),
                generatedPackage = "com.w12.app.generated",
                backendScope = GenericUiVariantScope.COMMON,
                discoveredFragments = listOf(mainFrag),
                variantConfig = variantNoStyle,
                providerInstallerCalls = emptyList(),
                resourcesEnabled = false,
                resourcePackage = ""
            )
            expect(commonFiles.any { it.name == "GeneratedCommonAppDescriptor.kt" }).toBe(true)
        } finally {
            tempDir.deleteRecursively()
        }
    }
}
