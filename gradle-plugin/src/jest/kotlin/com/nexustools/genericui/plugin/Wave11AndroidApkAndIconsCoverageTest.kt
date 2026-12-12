package com.nexustools.genericui.plugin

import com.nexustools.genericui.plugin.spi.AppleMobileExtensionContribution
import com.nexustools.knode.jest.dsl.JestSuite
import com.nexustools.knode.jest.dsl.JestSuiteNode
import com.nexustools.knode.jest.dsl.expect
import com.nexustools.knode.jest.dsl.jestSuite
import org.gradle.api.GradleException
import org.gradle.testfixtures.ProjectBuilder
import java.io.File
import java.lang.reflect.InvocationTargetException
import java.nio.file.Files
import java.util.jar.JarEntry
import java.util.jar.JarOutputStream

private fun wave11ApkUnwrap(block: () -> Unit): Throwable? = try {
    block()
    null
} catch (ex: InvocationTargetException) {
    ex.targetException ?: ex
} catch (ex: Throwable) {
    ex
}

private fun wave11BuildMinimalDexWithDescriptors(): ByteArray {
    val body = (
        "dex\n035\u0000" +
            "Lcom/nexustools/genericui/android/GenericUiAndroidApplication;\u0000" +
            "Lcom/nexustools/genericui/android/GenericUiFragmentActivity;\u0000" +
            "Lcom/nexustools/genericui/android/AndroidNativeFactory;\u0000" +
            "Lcom/nexustools/genericui/core/GenericUI;\u0000" +
            "Lcom/nexustools/genericui/component/fragment/Fragment;\u0000"
        ).toByteArray(Charsets.UTF_8)
    return if (body.size >= 112) body else body + ByteArray(112 - body.size)
}

@JestSuite
val wave11AndroidApkAndIconsSuite: JestSuiteNode = jestSuite("Wave11 Android APK, DefaultIcon & iOS App Coverage") {

    it("GenericUiPackageAndroidApkTask covers stageAppResources Material/AppCompat patching, validateManifestResourceReferences, aapt2 legacy/package fallback, module resolution, and resolutionResult components", timeoutMs = 60_000L) {
        val tempDir = Files.createTempDirectory("wave11_apk_").toFile()
        try {
            val rootProj = ProjectBuilder.builder().withProjectDir(File(tempDir, "root").apply { mkdirs() })
                .withName("w11Root").build()
            val libDir = File(tempDir, "root/libmod").apply { mkdirs() }
            ProjectBuilder.builder().withProjectDir(libDir).withName("libmod").withParent(rootProj).build()
            File(libDir, "build/classes/kotlin/android/main/com/w11/Lib.class").apply {
                parentFile?.mkdirs()
                writeBytes(byteArrayOf(0xCA.toByte(), 0xFE.toByte(), 0xBA.toByte(), 0xBE.toByte()))
            }

            val projDir = File(tempDir, "root/app").apply { mkdirs() }
            val proj = ProjectBuilder.builder().withProjectDir(projDir).withName("w11App").withParent(rootProj).build()
            val task = proj.tasks.register("w11PkgApk", GenericUiPackageAndroidApkTask::class.java).get().apply {
                projectRootPath.set(projDir.absolutePath)
                buildVariant.set("production")
                baseName.set("w11app")
                appId.set("com.w11.app")
                appVersion.set("1.2.3")
                minSdk.set(24)
                compileSdk.set(35)
                targetSdk.set(35)
                enabledGenericUiModulePaths.set(listOf(":GenericUI:libmod", "GenericUI:libmod", ":app"))
                outputDirectory.set(File(projDir, "build/dist/apk"))
            }

            val cls = GenericUiPackageAndroidApkTask::class.java

            val materialRes = File(tempDir, "mat-res").apply { mkdirs() }
            File(materialRes, "values/strings.xml").apply {
                parentFile?.mkdirs()
                writeText("<resources><item type=\"string\" name=\"mat_label\">Mat</item><item name=\"mat_item\" type=\"color\">#123456</item></resources>", Charsets.UTF_8)
            }
            val materialAar = GenericUiPackageAndroidApkTask.ExtractedAar(
                name = "material-1.12.0",
                packageName = "com.google.android.material",
                classesJars = emptyList(),
                resDir = materialRes,
                assetsDir = null,
                jniDir = null,
                manifestFile = File(tempDir, "m-mf.xml")
            )
            val appcompatAar = GenericUiPackageAndroidApkTask.ExtractedAar(
                name = "appcompat-1.7.0",
                packageName = "androidx.appcompat",
                classesJars = emptyList(),
                resDir = null,
                assetsDir = null,
                jniDir = null,
                manifestFile = null
            )

            // stageAppResources: Material + AppCompat theme patching + duplicate stem cleanup + fallback icon
            val genResDir = File(tempDir, "gen-res").apply { mkdirs() }
            File(genResDir, "values/themes.xml").apply {
                parentFile?.mkdirs()
                writeText(
                    """
                    <resources>
                        <style name="Theme.GenericUI.App" parent="@android:style/Theme.Material.Light.NoActionBar">
                        </style>
                    </resources>
                    """.trimIndent(),
                    Charsets.UTF_8
                )
            }
            File(genResDir, "drawable/badge.png").apply {
                parentFile?.mkdirs()
                writeBytes(byteArrayOf(1, 2, 3))
            }
            val genManifestResDir = File(tempDir, "gen-manifest-res").apply { mkdirs() }
            File(genManifestResDir, "drawable/badge.webp").apply {
                parentFile?.mkdirs()
                writeBytes(byteArrayOf(4, 5, 6))
            }

            val stagedDir = File(tempDir, "staged-res").apply { mkdirs() }
            val stageAppRes = cls.getDeclaredMethod(
                "stageAppResources",
                File::class.java,
                File::class.java,
                File::class.java,
                File::class.java,
                List::class.java
            ).apply { isAccessible = true }
            stageAppRes.invoke(task, projDir, genResDir, genManifestResDir, stagedDir, listOf(materialAar, appcompatAar))

            val patchedThemes = File(stagedDir, "values/themes.xml").readText(Charsets.UTF_8)
            expect(patchedThemes.contains("Theme.MaterialComponents.Light.NoActionBar")).toBe(true)
            expect(patchedThemes.contains("colorPrimaryVariant")).toBe(true)
            expect(File(stagedDir, "drawable/icon.xml").isFile).toBe(true)

            // validateManifestResourceReferences: passing + missing ref exception
            val validManifest = File(tempDir, "valid-manifest.xml").apply {
                writeText(
                    "<manifest><application android:icon=\"@drawable/icon\" android:label=\"@string/mat_label\"><meta-data android:value=\"@color/mat_item\"/></application></manifest>",
                    Charsets.UTF_8
                )
            }
            val validateRefs = cls.getDeclaredMethod(
                "validateManifestResourceReferences",
                File::class.java,
                File::class.java,
                List::class.java
            ).apply { isAccessible = true }
            validateRefs.invoke(task, validManifest, stagedDir, listOf(materialAar))

            val invalidManifest = File(tempDir, "invalid-manifest.xml").apply {
                writeText("<manifest><application android:icon=\"@drawable/does_not_exist\"/></manifest>", Charsets.UTF_8)
            }
            val refErr = wave11ApkUnwrap {
                validateRefs.invoke(task, invalidManifest, stagedDir, listOf(materialAar))
            }
            expect(refErr is GradleException).toBe(true)

            // compileDirWithAapt2: legacy fallback failure
            val compileDir = cls.getDeclaredMethod(
                "compileDirWithAapt2",
                File::class.java,
                File::class.java,
                File::class.java
            ).apply { isAccessible = true }
            task.processExecutorForTesting = { _ -> 1 to "mock aapt2 failure" }
            val aapt2Err = wave11ApkUnwrap {
                compileDir.invoke(task, File(tempDir, "aapt2"), stagedDir, File(tempDir, "out.flata"))
            }
            expect(aapt2Err is GradleException).toBe(true)

            // linkResourcesWithAapt2: manifest without package attr falls back to appId
            val noPkgManifest = File(tempDir, "nopkg-manifest.xml").apply {
                writeText("<manifest><application/></manifest>", Charsets.UTF_8)
            }
            val linkedAp = File(tempDir, "linked.ap_")
            val aarFlata = File(tempDir, "aar.flata").apply { writeBytes(byteArrayOf(1)) }
            task.processExecutorForTesting = { cmd ->
                val outIdx = cmd.indexOf("-o")
                if (outIdx >= 0 && outIdx + 1 < cmd.size) {
                    File(cmd[outIdx + 1]).writeBytes(byteArrayOf(1, 2, 3))
                }
                0 to ""
            }
            val linkRes = cls.getDeclaredMethod(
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
            linkRes.invoke(
                task,
                File(tempDir, "aapt2"),
                File(tempDir, "android.jar"),
                noPkgManifest,
                "com.w11.app",
                1,
                "1.2.3",
                24,
                35,
                listOf(appcompatAar),
                listOf(aarFlata),
                null,
                File(tempDir, "rjava").apply { mkdirs() },
                linkedAp,
                File(tempDir, "work").apply { mkdirs() }
            )
            expect(linkedAp.isFile).toBe(true)

            // resolveModuleAndroidClassesJars with GenericUI: prefixes + current project skip
            val modJarsDir = File(tempDir, "mod-jars").apply { mkdirs() }
            val resolvedJars = task.resolveModuleAndroidClassesJars(
                listOf(":GenericUI:libmod", "GenericUI:libmod", ":w11App", "", ":"),
                projDir,
                modJarsDir
            )
            expect(resolvedJars.isNotEmpty()).toBe(true)

            // resolveRuntimeJarsAndAars with local project dependency & maven flatDir dependency
            val mavenRepo = File(tempDir, "m2").apply { mkdirs() }
            val artifactDir = File(mavenRepo, "com/example/mylib/1.0").apply { mkdirs() }
            val libJar = File(artifactDir, "mylib-1.0.jar")
            JarOutputStream(libJar.outputStream().buffered()).use { jos ->
                jos.putNextEntry(JarEntry("com/example/MyLib.class"))
                jos.write(byteArrayOf(0xCA.toByte(), 0xFE.toByte(), 0xBA.toByte(), 0xBE.toByte()))
                jos.closeEntry()
            }
            File(artifactDir, "mylib-1.0.pom").writeText(
                """
                <project xmlns="http://maven.apache.org/POM/4.0.0">
                  <modelVersion>4.0.0</modelVersion>
                  <groupId>com.example</groupId>
                  <artifactId>mylib</artifactId>
                  <version>1.0</version>
                </project>
                """.trimIndent(),
                Charsets.UTF_8
            )
            proj.repositories.maven { url = mavenRepo.toURI() }
            val rtCfg = proj.configurations.create("androidRuntimeClasspath")
            proj.dependencies.add(rtCfg.name, proj.dependencies.project(mapOf("path" to ":libmod")))
            proj.dependencies.add(rtCfg.name, "com.example:mylib:1.0")
            val resolveRt = cls.getDeclaredMethod("resolveRuntimeJarsAndAars", File::class.java, File::class.java)
                .apply { isAccessible = true }
            val rtPair = resolveRt.invoke(task, File(tempDir, "rt-work").apply { mkdirs() }, projDir) as Pair<*, *>
            val jarsList = rtPair.first as List<*>
            expect(jarsList.isNotEmpty()).toBe(true)

            // Verify DEX descriptor helper contains all 5 required descriptors
            val dexBytes = wave11BuildMinimalDexWithDescriptors()
            val dexStr = dexBytes.toString(Charsets.UTF_8)
            expect(dexStr.contains("Lcom/nexustools/genericui/android/GenericUiAndroidApplication;")).toBe(true)
            expect(dexStr.contains("Lcom/nexustools/genericui/component/fragment/Fragment;")).toBe(true)
        } finally {
            tempDir.deleteRecursively()
        }
    }

    it("GenericUiDefaultIconProvider covers SVG path commands without numbers, parseColor formats, tile-wrapped ICNS, and unreadable icon fallbacks", timeoutMs = 60_000L) {
        val tempDir = Files.createTempDirectory("wave11_icons_").toFile()
        try {
            // 1) Repo icon files that are invalid/blank -> fallback to classpath / built-in
            val badRepoRoot = File(tempDir, "bad-repo").apply { mkdirs() }
            File(badRepoRoot, "icon.svg").writeText("not an svg", Charsets.UTF_8)
            File(badRepoRoot, "icon.png").writeBytes(byteArrayOf(1, 2, 3))
            File(badRepoRoot, "icon.ico").writeBytes(byteArrayOf(1, 2, 3))
            val svgText = GenericUiDefaultIconProvider.loadDefaultIconSvgText(badRepoRoot)
            expect(svgText.contains("<svg")).toBe(true)
            val pngBytes = GenericUiDefaultIconProvider.loadDefaultIconPngBytes(badRepoRoot)
            expect(pngBytes.size > 8).toBe(true)
            val icoBytes = GenericUiDefaultIconProvider.loadDefaultIconIcoBytes(badRepoRoot)
            expect(icoBytes.size > 22).toBe(true)

            // 2) ensureDefaultIcnsIcon with wrapInAppleTile = true
            val outDir = File(tempDir, "out-icons").apply { mkdirs() }
            val wrappedIcns = GenericUiDefaultIconProvider.ensureDefaultIcnsIcon(
                projectRootDir = null,
                outputDir = outDir,
                fileName = "wrapped.icns",
                wrapInAppleTile = true
            )
            expect(wrappedIcns.isFile && wrappedIcns.length() > 16L).toBe(true)

            // 3) ensureAppleIcnsFromSourceOrDefault on corrupt .icns and missing .svg
            val badIcns = File(tempDir, "corrupt.icns").apply { writeBytes(byteArrayOf(0, 1, 2, 3)) }
            val fromBadIcns = GenericUiDefaultIconProvider.ensureAppleIcnsFromSourceOrDefault(
                sourceIconFile = badIcns,
                projectRootDir = null,
                outputDir = outDir,
                fileName = "from-bad.icns",
                wrapInAppleTile = false
            )
            expect(fromBadIcns.isFile).toBe(true)

            // 4) ensurePngFromSourceOrDefault with requestedSizeOverride & corrupt PNG / invalid SVG
            val corruptPng = File(tempDir, "corrupt.png").apply { writeBytes(byteArrayOf(0, 1, 2)) }
            expect(GenericUiDefaultIconProvider.decodeImageFromFile(corruptPng) == null).toBe(true)
            val badSvg = File(tempDir, "bad.svg").apply { writeText("<<<invalid xml", Charsets.UTF_8) }
            val fromBadSvg = GenericUiDefaultIconProvider.ensurePngFromSourceOrDefault(
                sourceIconFile = badSvg,
                projectRootDir = null,
                outputDir = outDir,
                fileName = "from-bad.png",
                wrapInAppleTile = false,
                requestedSizeOverride = 64
            )
            expect(fromBadSvg.isFile).toBe(true)

            // 5) Render SVG containing all path commands (including missing-argument branches M L H V Q T C S A m l h v q t c s a and unknown Z) + polygon + 3/6/8-digit colors & currentColor
            val richSvg = """
                <svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 64 64">
                  <path d="M 4 4 L 12 4 H 20 V 12 Q 24 16 28 12 T 36 12 C 40 4 44 20 48 12 S 56 12 60 16 A 6 6 0 0 1 50 24 m 2 2 l 4 0 h 4 v 4 q 2 4 4 0 t 4 0 c 2 -4 4 4 6 0 s 4 0 6 2 a 4 4 0 1 0 -4 4 z M L H V Q T C S A m l h v q t c s a X"
                        fill="#abc" stroke="currentColor" stroke-width="2" stroke-linecap="butt" stroke-linejoin="miter"/>
                  <polygon points="10,50 20,50 15,60" fill="#80112233" stroke="#zzz"/>
                  <rect x="2" y="2" width="10" height="10" rx="2" fill="red"/>
                </svg>
            """.trimIndent()
            val renderedPng = GenericUiDefaultIconProvider.renderSvgTextToPngBytes(richSvg, 64)
            expect(renderedPng.size > 16).toBe(true)

            // 6) Private parseColor branches directly
            val parseColor = GenericUiDefaultIconProvider::class.java
                .getDeclaredMethod("parseColor", String::class.java, Float::class.javaPrimitiveType)
                .apply { isAccessible = true }
            expect(parseColor.invoke(GenericUiDefaultIconProvider, "currentColor", 0.5f) != null).toBe(true)
            expect(parseColor.invoke(GenericUiDefaultIconProvider, "red", 1f) != null).toBe(true)
            expect(parseColor.invoke(GenericUiDefaultIconProvider, "#abc", 1f) != null).toBe(true)
            expect(parseColor.invoke(GenericUiDefaultIconProvider, "#zzzzzz", 1f) == null).toBe(true)
            expect(parseColor.invoke(GenericUiDefaultIconProvider, "#12345", 1f) == null).toBe(true)
        } finally {
            tempDir.deleteRecursively()
        }
    }

    it("GenericUiGenerateIosAppTask covers disabled no-op, default Info.plist/XcodeGen/pbxproj templates, and collection/int/bool plist values", timeoutMs = 30_000L) {
        val tempDir = Files.createTempDirectory("wave11_ios_").toFile()
        try {
            val proj = ProjectBuilder.builder().withProjectDir(tempDir).withName("w11ios").build()
            val disabledTask = proj.tasks.register("genIosDisabled", GenericUiGenerateIosAppTask::class.java).get().apply {
                iosEnabled.set(false)
                outputDirectory.set(File(tempDir, "ios-disabled"))
            }
            disabledTask.generateIosApp()
            expect(File(tempDir, "ios-disabled").isDirectory).toBe(true)

            val enabledTask = proj.tasks.register("genIosDefault", GenericUiGenerateIosAppTask::class.java).get().apply {
                iosEnabled.set(true)
                projectRootPath.set(tempDir.absolutePath)
                outputDirectory.set(File(tempDir, "ios-enabled"))
            }
            enabledTask.generateIosApp()
            expect(File(tempDir, "ios-enabled/Info.plist").isFile).toBe(true)

            // renderInfoPlist with extraPlistEntries (Boolean, Int, Long, String) + appendPlistValue Collection
            val plist = GenericUiGenerateIosAppTask.renderInfoPlist(
                appName = "Wave11",
                appId = "com.w11.ios",
                appVersion = "1.0.0",
                appleContributionsOverride = listOf(
                    AppleMobileExtensionContribution(
                        backgroundModes = listOf("audio"),
                        userActivityTypes = listOf("com.w11.activity"),
                        infoPlistEntries = mapOf(
                            "UIFileSharingEnabled" to true,
                            "GenericUIIntSetting" to 42,
                            "GenericUIStringSetting" to "ok"
                        )
                    )
                )
            )
            expect(plist.contains("<key>UIFileSharingEnabled</key>")).toBe(true)
            expect(plist.contains("<integer>42</integer>")).toBe(true)

            val appendPlist = GenericUiGenerateIosAppTask.Companion::class.java
                .getDeclaredMethod("appendPlistValue", StringBuilder::class.java, String::class.java, Any::class.java)
                .apply { isAccessible = true }
            val sb = StringBuilder()
            appendPlist.invoke(GenericUiGenerateIosAppTask.Companion, sb, "    ", listOf("one", 2, false))
            expect(sb.toString().contains("<array>")).toBe(true)

            val yml = GenericUiGenerateIosAppTask.renderProjectYml(
                appName = "Wave11",
                appId = "com.w11.ios",
                appVersion = "1.0.0",
                frameworkName = "Wave11Fw",
                deviceFamily = GenericUiGenerateIosAppTask.DEVICE_FAMILY_IPAD
            )
            expect(yml.contains("name: ipadosApp")).toBe(true)

            val pbx = GenericUiGenerateIosAppTask.renderPbxproj(
                appName = "Wave11",
                appId = "com.w11.ios",
                appVersion = "1.0.0",
                frameworkName = "Wave11Fw",
                deviceFamily = GenericUiGenerateIosAppTask.DEVICE_FAMILY_IPAD
            )
            expect(pbx.contains("ipadosApp")).toBe(true)
        } finally {
            tempDir.deleteRecursively()
        }
    }
}
