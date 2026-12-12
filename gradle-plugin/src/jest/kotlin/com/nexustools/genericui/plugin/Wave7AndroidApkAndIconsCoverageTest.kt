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
import java.nio.charset.StandardCharsets
import java.nio.file.Files
import java.util.jar.JarEntry
import java.util.jar.JarOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipFile
import java.util.zip.ZipOutputStream
import javax.imageio.ImageIO
import javax.tools.ToolProvider

private fun wave7ApkUnwrap(block: () -> Unit): Throwable? = try {
    block()
    null
} catch (ex: InvocationTargetException) {
    ex.targetException ?: ex
} catch (ex: Throwable) {
    ex
}

private fun wave7WriteMinimalJar(dest: File, entries: Map<String, ByteArray>) {
    dest.parentFile?.mkdirs()
    JarOutputStream(dest.outputStream().buffered()).use { jos ->
        for ((name, bytes) in entries) {
            jos.putNextEntry(JarEntry(name))
            jos.write(bytes)
            jos.closeEntry()
        }
    }
}

private fun wave7BuildFakeD8Jar(destJar: File, workDir: File): Boolean {
    val compiler = ToolProvider.getSystemJavaCompiler() ?: return false
    val srcDir = File(workDir, "d8-src/com/android/tools/r8").apply { mkdirs() }
    val clsDir = File(workDir, "d8-cls").apply { mkdirs() }
    val javaFile = File(srcDir, "D8.java").apply {
        writeText(
            """
            package com.android.tools.r8;
            import java.io.*;
            import java.nio.charset.StandardCharsets;
            import java.nio.file.*;
            import java.util.*;

            public class D8 {
                public static void main(String[] args) throws Exception {
                    List<String> expanded = new ArrayList<>();
                    for (String a : args) {
                        if (a.startsWith("@")) {
                            expanded.addAll(Files.readAllLines(Paths.get(a.substring(1)), StandardCharsets.UTF_8));
                        } else {
                            expanded.add(a);
                        }
                    }
                    String outDir = null;
                    for (int i = 0; i < expanded.size(); i++) {
                        if (expanded.get(i).trim().equals("--output") && i + 1 < expanded.size()) {
                            outDir = expanded.get(i + 1).trim();
                            break;
                        }
                    }
                    if (outDir != null) {
                        File d = new File(outDir);
                        d.mkdirs();
                        byte[] dex = new byte[]{'d','e','x','\n','0','3','5',0};
                        Files.write(new File(d, "classes.dex").toPath(), dex);
                    }
                }
            }
            """.trimIndent(),
            StandardCharsets.UTF_8
        )
    }
    if (compiler.run(null, null, null, "-d", clsDir.absolutePath, javaFile.absolutePath) != 0) return false
    destJar.parentFile?.mkdirs()
    JarOutputStream(destJar.outputStream().buffered()).use { jos ->
        clsDir.walkTopDown().filter { it.isFile }.forEach { f ->
            jos.putNextEntry(JarEntry(f.relativeTo(clsDir).invariantSeparatorsPath))
            f.inputStream().use { it.copyTo(jos) }
            jos.closeEntry()
        }
    }
    return destJar.isFile
}

private fun wave7BuildMinimalPngBytes(size: Int, color: Color = Color(0x11, 0x66, 0xAA, 255)): ByteArray {
    val img = BufferedImage(size, size, BufferedImage.TYPE_INT_ARGB)
    val g = img.createGraphics()
    g.color = color
    g.fillRect(0, 0, size, size)
    g.dispose()
    return ByteArrayOutputStream().use { baos ->
        ImageIO.write(img, "PNG", baos)
        baos.toByteArray()
    }
}

private fun wave7BuildBmp24IcoBytes(width: Int = 16, height: Int = 16): ByteArray {
    val rowStride = ((width * 3 + 3) / 4) * 4
    val maskRowStride = ((width + 31) / 32) * 4
    val xorSize = rowStride * height
    val andSize = maskRowStride * height
    val dibSize = 40 + xorSize + andSize
    val dib = ByteArray(dibSize)
    val dbb = ByteBuffer.wrap(dib).order(ByteOrder.LITTLE_ENDIAN)
    dbb.putInt(0, 40)
    dbb.putInt(4, width)
    dbb.putInt(8, height * 2)
    dbb.putShort(12, 1)
    dbb.putShort(14, 24)
    for (y in 0 until height) {
        val rOff = 40 + y * rowStride
        for (x in 0 until width) {
            dib[rOff + x * 3] = 0x55
            dib[rOff + x * 3 + 1] = 0xAA.toByte()
            dib[rOff + x * 3 + 2] = 0xFF.toByte()
        }
        // Mark alternating pixels transparent in AND mask
        if (y % 2 == 1) {
            dib[40 + xorSize + y * maskRowStride] = 0xFF.toByte()
        }
    }

    val total = 6 + 16 + dibSize
    val out = ByteArray(total)
    val bb = ByteBuffer.wrap(out).order(ByteOrder.LITTLE_ENDIAN)
    bb.putShort(0, 0)
    bb.putShort(2, 1)
    bb.putShort(4, 1)
    out[6] = width.toByte()
    out[7] = height.toByte()
    bb.putShort(10, 1)
    bb.putShort(12, 24)
    bb.putInt(14, dibSize)
    bb.putInt(18, 22)
    System.arraycopy(dib, 0, out, 22, dibSize)
    return out
}

@JestSuite
val wave7AndroidApkAndIconsSuite: JestSuiteNode = jestSuite("Wave7 Android APK & SVG/Icon Coverage") {

    it("GenericUiPackageAndroidApkTask covers SDK resolution, buildMergedProgramJar, runD8, assembleUnsignedApk, ensureDebugKeystore, and packaging error branches", timeoutMs = 60_000L) {
        val tempDir = Files.createTempDirectory("wave7-apk").toFile()
        val origUserHome = System.getProperty("user.home")
        try {
            val fakeUserHome = File(tempDir, "user-home").apply { mkdirs() }
            System.setProperty("user.home", fakeUserHome.absolutePath)

            val rootDir = File(tempDir, "proj").apply { mkdirs() }
            val project = ProjectBuilder.builder().withProjectDir(rootDir).build()
            val task = project.tasks.register("pkgApkW7", GenericUiPackageAndroidApkTask::class.java).get()
            val cls = GenericUiPackageAndroidApkTask::class.java
            val workDir = File(tempDir, "work").apply { mkdirs() }
            val buildDir = project.layout.buildDirectory.asFile.get()

            // 1. resolveAndroidSdkDir via local.properties + missing manifest fail-fast + stale build/outputs/apk cleanup
            val fakeSdk = File(tempDir, "sdk").apply {
                File(this, "platforms/android-35/android.jar").apply {
                    parentFile?.mkdirs()
                    wave7WriteMinimalJar(this, mapOf("android/app/Activity.class" to byteArrayOf(1, 2, 3, 4)))
                }
                val bt = File(this, "build-tools/35.0.0").apply { mkdirs() }
                val isWin = System.getProperty("os.name").orEmpty().lowercase().contains("win")
                File(bt, if (isWin) "aapt2.exe" else "aapt2").writeText("aapt2")
                File(bt, if (isWin) "zipalign.exe" else "zipalign").writeText("zipalign")
                File(bt, "lib/d8.jar").apply { parentFile?.mkdirs() }
                File(bt, "lib/apksigner.jar").writeText("apksigner")
            }
            val d8Jar = File(fakeSdk, "build-tools/35.0.0/lib/d8.jar")
            val builtD8 = wave7BuildFakeD8Jar(d8Jar, workDir)
            expect(builtD8).toBe(true)

            File(rootDir, "local.properties").writeText("sdk.dir=${fakeSdk.invariantSeparatorsPath}\n", Charsets.UTF_8)
            val resolveSdkMethod = cls.getDeclaredMethod("resolveAndroidSdkDir", File::class.java).apply { isAccessible = true }
            if (System.getenv("ANDROID_HOME").isNullOrBlank() && System.getenv("ANDROID_SDK_ROOT").isNullOrBlank()) {
                expect((resolveSdkMethod.invoke(task, rootDir) as File).canonicalPath).toBe(fakeSdk.canonicalPath)
            }

            // packageApk cleans stale build/outputs/apk and throws missing AndroidManifest.xml
            val legacyApkDir = File(buildDir, "outputs/apk/debug").apply {
                mkdirs()
                File(this, "stale.apk").writeText("stale")
            }
            task.androidEnabled.set(true)
            task.outputDirectory.set(File(tempDir, "out-apk"))
            task.manifestFile.set(File(tempDir, "missing-manifest/AndroidManifest.xml"))
            val missingManifestErr = wave7ApkUnwrap { task.packageApk() }
            expect(missingManifestErr is GradleException).toBe(true)
            expect(legacyApkDir.exists()).toBe(false)

            // 2. buildMergedProgramJar: merges app/R/deps, skips module-info, META-INF/versions, duplicates, unreadable jar
            val jarA = File(workDir, "a.jar").apply {
                wave7WriteMinimalJar(
                    this,
                    mapOf(
                        "com/w7/App.class" to byteArrayOf(1, 2, 3),
                        "module-info.class" to byteArrayOf(9),
                        "pkg/module-info.class" to byteArrayOf(9),
                        "META-INF/versions/11/V.class" to byteArrayOf(9),
                        "META-INF/services/com.w7.Svc" to "com.w7.ImplA\n#comment\n".toByteArray(),
                        "kotlin/kotlin.kotlin_builtins" to byteArrayOf(5, 6),
                        "META-INF/TEST.SF" to byteArrayOf(7),
                        "META-INF/MANIFEST.MF" to "Manifest-Version: 1.0\n".toByteArray(),
                        "META-INF/LICENSE.txt" to "MIT".toByteArray(),
                        "META-INF/NOTICE" to "Notice".toByteArray(),
                        "META-INF/maven/x/pom.xml" to "<project/>".toByteArray()
                    )
                )
            }
            val jarB = File(workDir, "b.jar").apply {
                wave7WriteMinimalJar(
                    this,
                    mapOf(
                        "com/w7/App.class" to byteArrayOf(9, 9, 9), // duplicate skipped
                        "com/w7/Lib.class" to byteArrayOf(4, 5),
                        "META-INF/services/com.w7.Svc" to "com.w7.ImplB\n".toByteArray()
                    )
                )
            }
            val corruptJar = File(workDir, "bad.jar").apply { writeText("corrupt") }
            val mergedJar = File(workDir, "merged.jar")
            val mergeMethod = cls.getDeclaredMethod("buildMergedProgramJar", List::class.java, File::class.java)
                .apply { isAccessible = true }
            mergeMethod.invoke(task, listOf(jarA, jarB, corruptJar), mergedJar)
            expect(mergedJar.isFile && mergedJar.length() > 0L).toBe(true)

            // 3. runD8 with synthetic D8 jar (both debug and release)
            val dexDir = File(workDir, "dex-out").apply { mkdirs() }
            val runD8Method = cls.getDeclaredMethod(
                "runD8",
                File::class.java, File::class.java, Int::class.javaPrimitiveType,
                Boolean::class.javaPrimitiveType, File::class.java, File::class.java, File::class.java
            ).apply { isAccessible = true }
            runD8Method.invoke(
                task,
                d8Jar,
                File(fakeSdk, "platforms/android-35/android.jar"),
                24,
                true,
                mergedJar,
                dexDir,
                workDir
            )
            expect(File(dexDir, "classes.dex").isFile).toBe(true)

            // 4. assembleUnsignedApk with linked.ap_, classes.dex, assets, services, kotlin_builtins, and 16KB aligned .so
            val linkedAp = File(workDir, "linked.ap_").apply {
                ZipOutputStream(outputStream().buffered()).use { zos ->
                    val resBytes = "arsc".toByteArray()
                    val resEntry = ZipEntry("resources.arsc").apply {
                        method = ZipEntry.STORED
                        size = resBytes.size.toLong()
                        compressedSize = resBytes.size.toLong()
                        crc = java.util.zip.CRC32().apply { update(resBytes) }.value
                    }
                    zos.putNextEntry(resEntry)
                    zos.write(resBytes)
                    zos.closeEntry()

                    zos.putNextEntry(ZipEntry("AndroidManifest.xml"))
                    zos.write("bin-manifest".toByteArray())
                    zos.closeEntry()
                }
            }
            File(rootDir, "src/androidMain/assets/hello.txt").apply {
                parentFile?.mkdirs()
                writeText("asset-body")
            }
            val extraJni = File(workDir, "extra-jni").apply {
                File(this, "arm64-v8a/libw7.so").apply {
                    parentFile?.mkdirs()
                    writeBytes(byteArrayOf(0x7F, 'E'.code.toByte(), 'L'.code.toByte(), 'F'.code.toByte()))
                }
            }
            val kmpSo = File(buildDir, "bin/androidNativeArm64/debugShared/libkmp.so").apply {
                parentFile?.mkdirs()
                writeBytes(byteArrayOf(1, 2, 3, 4))
            }
            expect(kmpSo.isFile).toBe(true)
            val aarAssetDir = File(workDir, "aar-assets").apply {
                mkdirs()
                File(this, "aar.txt").writeText("from-aar")
            }
            val aarJniDir = File(workDir, "aar-jni").apply {
                File(this, "arm64-v8a/libaar.so").apply {
                    parentFile?.mkdirs()
                    writeBytes(byteArrayOf(9, 8, 7))
                }
            }
            val extractedAar = GenericUiPackageAndroidApkTask.ExtractedAar(
                name = "w7aar",
                packageName = "com.w7.aar",
                classesJars = listOf(jarB),
                resDir = null,
                assetsDir = aarAssetDir,
                jniDir = aarJniDir
            )
            val unsignedApk = File(workDir, "unsigned.apk")
            task.assembleUnsignedApk(
                linkedApFile = linkedAp,
                dexOutDir = dexDir,
                rootDir = rootDir,
                buildDir = buildDir,
                extractedAars = listOf(extractedAar),
                allInputJars = listOf(jarA, jarB, corruptJar),
                abiFilter = "",
                unsignedApk = unsignedApk,
                extraJniLibsDirs = listOf(extraJni),
                alignSoTo16Kb = true
            )
            ZipFile(unsignedApk).use { zf ->
                expect(zf.getEntry("classes.dex") != null).toBe(true)
                expect(zf.getEntry("assets/hello.txt") != null).toBe(true)
                expect(zf.getEntry("assets/aar.txt") != null).toBe(true)
                expect(zf.getEntry("lib/arm64-v8a/libw7.so") != null).toBe(true)
                expect(zf.getEntry("lib/arm64-v8a/libaar.so") != null).toBe(true)
                expect(zf.getEntry("lib/arm64-v8a/libkmp.so") != null).toBe(true)
                expect(zf.getEntry("kotlin/kotlin.kotlin_builtins") != null).toBe(true)
                val svcText = zf.getInputStream(zf.getEntry("META-INF/services/com.w7.Svc")).bufferedReader().readText()
                expect(svcText.contains("com.w7.ImplA") && svcText.contains("com.w7.ImplB")).toBe(true)
                expect(zf.getEntry("META-INF/TEST.SF") == null).toBe(true)
            }

            // 5. ensureDebugKeystore creates a real debug.keystore via keytool and hits cache on 2nd call
            val ensureKsMethod = cls.getDeclaredMethod("ensureDebugKeystore", File::class.java).apply { isAccessible = true }
            val ks1 = ensureKsMethod.invoke(task, workDir) as File
            val ks2 = ensureKsMethod.invoke(task, workDir) as File
            expect(ks1.isFile && ks1.length() > 0L && ks1.canonicalPath == ks2.canonicalPath).toBe(true)
        } finally {
            System.setProperty("user.home", origUserHome)
            tempDir.deleteRecursively()
        }
    }

    it("GenericUiDefaultIconProvider & GenericUiBuiltinSvgToVectorConverter cover repo icon fallbacks, BMP24 ICO, ICNS, launcher/monochrome PNGs, SVG arcs/gradients/clips, and VectorDrawable edge cases", timeoutMs = 45_000L) {
        val tempDir = Files.createTempDirectory("wave7-icons-svg").toFile()
        try {
            // 1. GenericUiDefaultIconProvider repo file loading (valid & invalid)
            val repoDir = File(tempDir, "repo").apply { mkdirs() }
            File(repoDir, "icon.svg").writeText("<svg viewBox='0 0 10 10'><rect width='10' height='10'/></svg>")
            File(repoDir, "icon.png").writeBytes(wave7BuildMinimalPngBytes(32))
            File(repoDir, "icon.ico").writeBytes(wave7BuildBmp24IcoBytes(16, 16))
            expect(GenericUiDefaultIconProvider.loadDefaultIconSvgText(repoDir).contains("<rect")).toBe(true)
            expect(GenericUiDefaultIconProvider.loadDefaultIconPngBytes(repoDir).isNotEmpty()).toBe(true)
            expect(GenericUiDefaultIconProvider.loadDefaultIconIcoBytes(repoDir).isNotEmpty()).toBe(true)

            val badRepoDir = File(tempDir, "bad-repo").apply { mkdirs() }
            File(badRepoDir, "icon.svg").writeText("not-svg")
            File(badRepoDir, "icon.png").writeBytes(byteArrayOf(1, 2, 3, 4, 5, 6, 7, 8, 9))
            File(badRepoDir, "icon.ico").writeBytes(ByteArray(30))
            expect(GenericUiDefaultIconProvider.loadDefaultIconSvgText(badRepoDir).contains("<svg")).toBe(true)
            expect(GenericUiDefaultIconProvider.loadDefaultIconPngBytes(badRepoDir).isNotEmpty()).toBe(true)
            expect(GenericUiDefaultIconProvider.loadDefaultIconIcoBytes(badRepoDir).isNotEmpty()).toBe(true)

            // 2. ICNS, PNG, BMP24 ICO decode, malformed SVG
            val outDir = File(tempDir, "out").apply { mkdirs() }
            val icnsDefault = GenericUiDefaultIconProvider.ensureDefaultIcnsIcon(null, outDir, "def-tiled.icns", wrapInAppleTile = true)
            expect(icnsDefault.isFile && icnsDefault.length() > 16L).toBe(true)
            val icnsCopy = GenericUiDefaultIconProvider.ensureAppleIcnsFromSourceOrDefault(
                icnsDefault, null, outDir, "copied.icns", wrapInAppleTile = false
            )
            expect(icnsCopy.isFile && GenericUiDefaultIconProvider.decodeImageFromFile(icnsCopy) != null).toBe(true)
            val svgFile = File(tempDir, "src.svg").apply {
                writeText(
                    """
                    <svg xmlns="http://www.w3.org/2000/svg" viewBox="-10 -10 120 120">
                      <defs>
                        <linearGradient id="g1" x1="0%" y1="0%" x2="100%" y2="100%">
                          <stop offset="0" stop-color="currentColor" stop-opacity="0.6"/>
                          <stop offset="1" stop-color="#80112233"/>
                        </linearGradient>
                        <clipPath id="c1">
                          <rect x="0" y="0" width="90" height="90" rx="5"/>
                          <circle cx="45" cy="45" r="40"/>
                        </clipPath>
                      </defs>
                      <g transform="translate(2,3) scale(1.1)" clip-path="url(#c1)" stroke-linecap="round" stroke-linejoin="round">
                        <path fill="url(#g1)" stroke="#123" stroke-width="2"
                              d="M 1 2 L 5 5 l 2 2 H 10 h 2 V 10 v 2 Q 12 12 15 15 q 2 2 4 4 T 25 25 t 2 2 C 30 30 32 32 35 35 c 1 1 2 2 3 3 S 42 42 45 45 s 2 2 4 4 A 5 5 0 1 0 55 55 a 5 5 0 0 0 5 5 Z"/>
                        <polygon points="10,10 20,10 15,20" fill="red"/>
                        <polyline points="20,20 30,25" stroke="currentColor" stroke-linecap="square" stroke-linejoin="bevel"/>
                        <ellipse cx="40" cy="40" rx="5" ry="3" fill="none" stroke="#112233"/>
                        <line x1="0" y1="0" x2="10" y2="10" stroke="#445566"/>
                      </g>
                    </svg>
                    """.trimIndent(),
                    Charsets.UTF_8
                )
            }
            val icnsFromSvg = GenericUiDefaultIconProvider.ensureAppleIcnsFromSourceOrDefault(
                svgFile, null, outDir, "from-svg.icns", wrapInAppleTile = true
            )
            expect(icnsFromSvg.isFile).toBe(true)

            val badSvgFile = File(tempDir, "bad.svg").apply { writeText("<not-closed") }
            val pngFromBadSvg = GenericUiDefaultIconProvider.ensurePngFromSourceOrDefault(
                badSvgFile, null, outDir, "from-bad.png", wrapInAppleTile = false, requestedSizeOverride = 192
            )
            expect(pngFromBadSvg.isFile).toBe(true)
            val pngTiledNull = GenericUiDefaultIconProvider.ensurePngFromSourceOrDefault(
                null, null, outDir, "tiled-null.png", wrapInAppleTile = true, fullBleedSquare = true, requestedSizeOverride = 128
            )
            expect(pngTiledNull.isFile).toBe(true)

            val bmpIcoFile = File(repoDir, "icon.ico")
            expect(GenericUiDefaultIconProvider.decodeImageFromFile(bmpIcoFile) != null).toBe(true)
            val nonImageFile = File(tempDir, "notes.txt").apply { writeText("hello") }
            expect(GenericUiDefaultIconProvider.decodeImageFromFile(nonImageFile)).toBeNull()
            // Malformed SVG falls back to dark 512x512 canvas in renderSvgTextToImage
            expect(GenericUiDefaultIconProvider.decodeImageFromFile(badSvgFile)?.width).toBe(512)
            val badIcnsFile = File(tempDir, "bad.icns").apply { writeBytes("icns\u0000\u0000\u0000\u0010bad!".toByteArray()) }
            expect(GenericUiDefaultIconProvider.decodeImageFromFile(badIcnsFile)).toBeNull()

            // 3. renderLauncherIconPngBytes & renderMonochromeRasterPngBytes
            val pngFile = File(repoDir, "icon.png")
            val launcherUnclipped = GenericUiDefaultIconProvider.renderLauncherIconPngBytes(
                sourceIconFile = svgFile,
                fallbackSvgText = null,
                targetSize = 64,
                backgroundColorHex = "#224466",
                backgroundDrawableFile = svgFile,
                insetPercent = 12,
                circularMask = false,
                roundedSquareMask = false
            )
            val launcherPngBg = GenericUiDefaultIconProvider.renderLauncherIconPngBytes(
                sourceIconFile = null,
                fallbackSvgText = "<svg viewBox='0 0 24 24'><circle cx='12' cy='12' r='10'/></svg>",
                targetSize = 64,
                backgroundDrawableFile = pngFile,
                circularMask = true
            )
            expect(launcherUnclipped.size > 10 && launcherPngBg.size > 10).toBe(true)
            expect(
                GenericUiDefaultIconProvider.renderMonochromeRasterPngBytes(svgFile, null, 64).size > 10 &&
                    GenericUiDefaultIconProvider.renderMonochromeRasterPngBytes(pngFile, null, 64).size > 10 &&
                    GenericUiDefaultIconProvider.renderMonochromeRasterPngBytes(null, "<svg viewBox='0 0 10 10'><rect width='8' height='8'/></svg>", 64).size > 10 &&
                    GenericUiDefaultIconProvider.renderMonochromeRasterPngBytes(null, null, 64).size > 10
            ).toBe(true)
            expect(GenericUiDefaultIconProvider.parseCssColorOrNull("currentColor", 0.5f)?.alpha).toBe(128)
            expect(GenericUiDefaultIconProvider.renderSvgTextToPngBytes("<broken-xml", 32, 32).isNotEmpty()).toBe(true)

            // 4. GenericUiBuiltinSvgToVectorConverter edge cases
            val complexSvg = """
                <svg xmlns="http://www.w3.org/2000/svg" viewBox="-5 -5 100 100">
                  <defs>
                    <radialGradient id="rg" r="50">
                      <stop stop-color="#1234"/>
                    </radialGradient>
                    <clipPath id="cg">
                      <g><rect x="0" y="0" width="50" height="50"/></g>
                    </clipPath>
                  </defs>
                  <use href="#missing_ref"/>
                  <rect x="0" y="0" width="10" height="10" fill="none" stroke="red" stroke-width="0"/>
                  <path d="M 0 0 L 10 10" opacity="0"/>
                  <g clip-path="url(#cg)" transform="translate(5, 5)">
                    <path d="M 0 0 A 5 5 0 1 0 10 10" fill="url(#rg)" stroke="blue" stroke-width="2"
                          stroke-linecap="round" stroke-linejoin="bevel"/>
                  </g>
                  <g transform="scale(2) rotate(45) skewX(10) skewY(10) matrix(1,0,0,1,0,0) bogus(1)">
                    <path d="M1e2,2e-1 m 1 1 L 2 2 H 3 V 4 Q 5 5 6 6 T 8 8 C 9 9 10 10 11 11 S 12 12 13 13 A 3 3 0 0 1 15 15 Z"
                          fill="#123" stroke="green" stroke-width="1" stroke-linecap="square" stroke-linejoin="miter"/>
                  </g>
                </svg>
            """.trimIndent()
            val convRes = GenericUiBuiltinSvgToVectorConverter.convert(complexSvg, "icon&<\"'>.svg")
            expect(convRes.vectorXml != null && convRes.vectorXml!!.contains("<vector")).toBe(true)
            val vbAndPaths = GenericUiBuiltinSvgToVectorConverter.extractViewBoxAndPaths(
                """<svg width="48" height="48"><path d="M 0 0 L 10 10"/></svg>"""
            )
            expect(vbAndPaths.first).toEqual(48f to 48f)
            expect(vbAndPaths.second.size).toBe(1)

            // Non-svg root and empty path svg
            val nonSvg = GenericUiBuiltinSvgToVectorConverter.convert("<div/>", "bad.svg")
            expect(nonSvg.fellBackToRaster && nonSvg.vectorXml == null).toBe(true)
            val emptySvg = GenericUiBuiltinSvgToVectorConverter.convert("<svg viewBox='0 0 24 24'></svg>", "empty.svg")
            expect(emptySvg.fellBackToRaster && emptySvg.vectorXml == null).toBe(true)
        } finally {
            tempDir.deleteRecursively()
        }
    }
}
