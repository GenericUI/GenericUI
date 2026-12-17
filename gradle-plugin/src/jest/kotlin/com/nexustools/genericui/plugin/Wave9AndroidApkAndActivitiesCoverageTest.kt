package com.nexustools.genericui.plugin

import com.nexustools.genericui.plugin.spi.AndroidExtensionContribution
import com.nexustools.genericui.plugin.spi.AndroidManifestContribution
import com.nexustools.genericui.plugin.spi.ExtensionBuildContext
import com.nexustools.genericui.plugin.spi.ExtensionGeneratedSource
import com.nexustools.genericui.plugin.spi.GenericUiExtensionContributor
import com.nexustools.genericui.plugin.spi.GenericUiExtensionContributorRegistry
import com.nexustools.knode.jest.dsl.JestSuite
import com.nexustools.knode.jest.dsl.JestSuiteNode
import com.nexustools.knode.jest.dsl.expect
import com.nexustools.knode.jest.dsl.jestSuite
import org.gradle.api.GradleException
import org.gradle.testfixtures.ProjectBuilder
import java.io.ByteArrayOutputStream
import java.io.File
import java.nio.charset.StandardCharsets
import java.nio.file.Files
import java.util.Properties
import java.util.jar.JarEntry
import java.util.jar.JarFile
import java.util.jar.JarOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipFile
import java.util.zip.ZipOutputStream

private fun wave9CreateTempDir(prefix: String): File =
    Files.createTempDirectory(prefix).toFile()

private fun wave9WriteJar(target: File, entries: Map<String, ByteArray>) {
    target.parentFile?.mkdirs()
    JarOutputStream(target.outputStream().buffered()).use { jos ->
        for ((name, bytes) in entries) {
            jos.putNextEntry(JarEntry(name))
            jos.write(bytes)
            jos.closeEntry()
        }
    }
}

private fun wave9WriteZip(target: File, entries: Map<String, ByteArray>) {
    target.parentFile?.mkdirs()
    ZipOutputStream(target.outputStream().buffered()).use { zos ->
        for ((name, bytes) in entries) {
            zos.putNextEntry(ZipEntry(name))
            zos.write(bytes)
            zos.closeEntry()
        }
    }
}

private fun wave9CreateAndroidSdkLayout(sdkDir: File, compileSdk: Int = 35): File {
    val isWin = System.getProperty("os.name").orEmpty().lowercase().contains("win")
    val aapt2Name = if (isWin) "aapt2.exe" else "aapt2"
    val zipalignName = if (isWin) "zipalign.exe" else "zipalign"
    val buildTools = File(sdkDir, "build-tools/$compileSdk.0.0").apply { mkdirs() }
    File(buildTools, aapt2Name).writeText("stub-aapt2")
    File(buildTools, zipalignName).writeText("stub-zipalign")
    File(buildTools, "lib").mkdirs()
    File(buildTools, "lib/d8.jar").writeText("stub-d8")
    File(buildTools, "lib/apksigner.jar").writeText("stub-apksigner")
    val platform = File(sdkDir, "platforms/android-$compileSdk").apply { mkdirs() }
    File(platform, "android.jar").writeText("stub-android-jar")
    return sdkDir
}

private fun wave9WriteClassFiles(classesDir: File, classNames: List<String>) {
    val stubBytes = byteArrayOf(0xCA.toByte(), 0xFE.toByte(), 0xBA.toByte(), 0xBE.toByte(), 0, 0, 0, 52)
    for (fqcn in classNames) {
        val file = File(classesDir, "${fqcn.replace('.', '/')}.class")
        file.parentFile?.mkdirs()
        file.writeBytes(stubBytes)
    }
}

private fun wave9BuildAar(
    targetAar: File,
    manifestXml: String,
    resEntries: Map<String, ByteArray>,
    assetEntries: Map<String, ByteArray> = emptyMap(),
    jniEntries: Map<String, ByteArray> = emptyMap(),
    classesEntries: Map<String, ByteArray> = mapOf("com/example/lib/LibMarker.class" to byteArrayOf(1, 2, 3, 4)),
    extraLibEntries: Map<String, ByteArray> = mapOf("com/example/dep/DepMarker.class" to byteArrayOf(5, 6, 7, 8))
) {
    val classesJarBytes = ByteArrayOutputStream().use { baos ->
        JarOutputStream(baos).use { jos ->
            for ((k, v) in classesEntries) {
                jos.putNextEntry(JarEntry(k))
                jos.write(v)
                jos.closeEntry()
            }
        }
        baos.toByteArray()
    }
    val extraJarBytes = ByteArrayOutputStream().use { baos ->
        JarOutputStream(baos).use { jos ->
            for ((k, v) in extraLibEntries) {
                jos.putNextEntry(JarEntry(k))
                jos.write(v)
                jos.closeEntry()
            }
        }
        baos.toByteArray()
    }
    val allEntries = linkedMapOf<String, ByteArray>(
        "AndroidManifest.xml" to manifestXml.toByteArray(StandardCharsets.UTF_8),
        "classes.jar" to classesJarBytes,
        "libs/extra-dep.jar" to extraJarBytes
    )
    for ((k, v) in resEntries) allEntries["res/$k"] = v
    for ((k, v) in assetEntries) allEntries["assets/$k"] = v
    for ((k, v) in jniEntries) allEntries["jni/$k"] = v
    wave9WriteZip(targetAar, allEntries)
}

private class Wave9AndroidTestContributor(
    override val extensionModulePath: String,
    private val includeFragSources: Boolean = true
) : GenericUiExtensionContributor {
    override fun contributeAndroid(
        context: ExtensionBuildContext,
        fragment: GenericUiDiscoveredFragment?
    ): AndroidExtensionContribution {
        return if (fragment == null) {
            AndroidExtensionContribution(
                manifestContribution = AndroidManifestContribution(),
                generatedSources = listOf(
                    ExtensionGeneratedSource(
                        relativeFilePath = "${context.generatedPackageName.replace('.', '/')}/GlobalAndroidHelper.kt",
                        sourceCode = "package ${context.generatedPackageName}\nclass GlobalAndroidHelper\n"
                    )
                ),
                applicationImports = listOf("com.example.ext.GlobalRuntimeInit"),
                applicationOnCreateStatements = listOf("GlobalRuntimeInit.boot(this)"),
                providerInstallerCalls = listOf("com.example.ext.installSpiProvider()")
            )
        } else {
            val extraSrc = if (includeFragSources) {
                listOf(
                    ExtensionGeneratedSource(
                        relativeFilePath = "${fragment.packageName.replace('.', '/')}/${fragment.simpleName}Binding.kt",
                        sourceCode = "package ${fragment.packageName}\nclass ${fragment.simpleName}Binding\n"
                    )
                )
            } else {
                emptyList()
            }
            AndroidExtensionContribution(
                generatedSources = extraSrc,
                activityProperties = listOf("private var extAttached: Boolean = false"),
                activityOnCreateAfterSuperStatements = listOf("extAttached = true"),
                activityOnDestroyBeforeSuperStatements = listOf("extAttached = false"),
                activityMethods = listOf("fun wave9CheckAttached(): Boolean = extAttached"),
                activityImports = listOf("com.example.ext.ActivityHook")
            )
        }
    }
}

@JestSuite
val wave9AndroidApkAndActivitiesSuite: JestSuiteNode = jestSuite("Wave9 Android APK & Activities Coverage") {

    test("packageApk executes full packaging pipeline with legacy compile, zipalign/apksigner fallbacks, AARs, JNI, assets, and secondary output") {
        val rootDir = wave9CreateTempDir("wave9-apk-full")
        val origUserHome = System.getProperty("user.home")
        try {
            val fakeHomeDir = File(rootDir, "fake-user-home").apply { mkdirs() }
            val realGradleDir = origUserHome?.let { File(it, ".gradle") }
            val fakeGradleLink = File(fakeHomeDir, ".gradle")
            if (realGradleDir != null && realGradleDir.exists() && !java.nio.file.Files.isSymbolicLink(fakeGradleLink.toPath())) {
                java.nio.file.Files.createSymbolicLink(fakeGradleLink.toPath(), realGradleDir.toPath())
            }
            System.setProperty("user.home", fakeHomeDir.absolutePath)

            val sdkDir = wave9CreateAndroidSdkLayout(File(rootDir, "fake-sdk"), compileSdk = 35)
            val props = Properties().apply { setProperty("sdk.dir", sdkDir.absolutePath) }
            File(rootDir, "local.properties").outputStream().use { props.store(it, "test") }

            val project = ProjectBuilder.builder().withProjectDir(rootDir).build()
            val buildDir = project.layout.buildDirectory.get().asFile.apply { mkdirs() }

            val requiredClasses = listOf(
                "com.nexustools.genericui.android.GenericUiAndroidApplication",
                "com.nexustools.genericui.android.GenericUiFragmentActivity",
                "com.nexustools.genericui.android.AndroidNativeFactory",
                "com.nexustools.genericui.core.GenericUI",
                "com.nexustools.genericui.component.fragment.Fragment",
                "com.example.apkapp.MainActivity",
                "com.example.apkapp.GeneratedAndroidApplication"
            )
            wave9WriteClassFiles(File(buildDir, "classes/kotlin/android/main"), requiredClasses)

            val runtimeJar = File(rootDir, "libs/runtime-extra.jar")
            wave9WriteJar(
                runtimeJar,
                mapOf(
                    "com/example/runtime/Helper.class" to byteArrayOf(1, 2, 3, 4),
                    "META-INF/services/com.example.ServiceApi" to "com.example.impl.DefaultService\n".toByteArray(),
                    "kotlin/kotlin.kotlin_builtins" to byteArrayOf(9, 8, 7),
                    "META-INF/TESTKEY.SF" to byteArrayOf(1),
                    "META-INF/LICENSE.txt" to byteArrayOf(2),
                    "module-info.class" to byteArrayOf(3)
                )
            )

            val materialAar = File(rootDir, "libs/material-1.12.0.aar")
            wave9BuildAar(
                targetAar = materialAar,
                manifestXml = """<manifest package="com.google.android.material"/>""",
                resEntries = mapOf("values/values.xml" to "<resources><string name=\"mtrl_tag\">1</string></resources>".toByteArray()),
                assetEntries = mapOf("aar_asset.txt" to "from-aar".toByteArray()),
                jniEntries = mapOf("arm64-v8a/libmtrl_jni.so" to byteArrayOf(0x7F, 'E'.code.toByte(), 'L'.code.toByte(), 'F'.code.toByte()))
            )
            val appcompatAar = File(rootDir, "libs/appcompat-1.7.0.aar")
            wave9BuildAar(
                targetAar = appcompatAar,
                manifestXml = """<manifest package="androidx.appcompat"/>""",
                resEntries = mapOf("values/attrs.xml" to "<resources/>".toByteArray())
            )

            val androidRtCfg = project.configurations.create("androidRuntimeClasspath")
            project.dependencies.add(androidRtCfg.name, project.files(runtimeJar, materialAar, appcompatAar))

            val manifestFile = File(rootDir, "build/generated/AndroidManifest.xml").apply { parentFile?.mkdirs() }
            manifestFile.writeText(
                """
                <?xml version="1.0" encoding="utf-8"?>
                <manifest xmlns:android="http://schemas.android.com/apk/res/android" package="com.example.apkapp">
                    <application
                        android:name="com.example.apkapp.GeneratedAndroidApplication"
                        android:label="@string/app_name"
                        android:icon="@drawable/icon"
                        android:theme="@style/Theme.GenericUi">
                        <activity android:name=".MainActivity" android:exported="true" />
                    </application>
                </manifest>
                """.trimIndent()
            )

            val manifestResDir = File(rootDir, "build/generated/manifest-res").apply { mkdirs() }
            File(manifestResDir, "values").mkdirs()
            // Write XML without <?xml header to exercise header normalization + Material/AppCompat theme rewriting
            File(manifestResDir, "values/themes.xml").writeText(
                """
                <resources>
                    <string name="app_name">Wave9App</string>
                    <color name="genericui_light_primary">#0D6EFD</color>
                    <color name="genericui_light_primary_dark">#0A58CA</color>
                    <color name="genericui_light_accent">#0D6EFD</color>
                    <style name="Theme.GenericUi" parent="@android:style/Theme.Material.Light.NoActionBar" />
                </resources>
                """.trimIndent()
            )
            val generatedResDir = File(rootDir, "build/generated/android-res").apply { mkdirs() }
            File(generatedResDir, "raw").mkdirs()
            File(generatedResDir, "raw/sample_doc.txt").writeText("raw-content")

            File(rootDir, "src/androidMain/assets").apply { mkdirs() }
            File(rootDir, "src/androidMain/assets/app_asset.json").writeText("{}")
            File(rootDir, "src/androidMain/jniLibs/arm64-v8a").apply { mkdirs() }
            File(rootDir, "src/androidMain/jniLibs/arm64-v8a/libappnative.so").writeBytes(byteArrayOf(0x7F, 0x45, 0x4C, 0x46))
            File(buildDir, "bin/androidNativeArm64").apply { mkdirs() }
            File(buildDir, "bin/androidNativeArm64/libknapp.so").writeBytes(byteArrayOf(0x7F, 0x45, 0x4C, 0x46, 1))

            val customJniDir = File(rootDir, "custom-jni").apply {
                File(this, "arm64-v8a").mkdirs()
                File(this, "arm64-v8a/libcustom.so").writeBytes(byteArrayOf(0x7F, 0x45, 0x4C, 0x46, 2))
            }

            val outDir = File(rootDir, "out-apks").apply { mkdirs() }
            // Seed stale apk/idsig to exercise cleanup
            File(outDir, "stale-old.apk").writeText("old")
            File(outDir, "stale-old.apk.idsig").writeText("old-sig")
            val secondaryOut = File(rootDir, "secondary-out-apks")

            val task = project.tasks.register("packageTestApk", GenericUiPackageAndroidApkTask::class.java).get()
            task.androidEnabled.set(true)
            task.projectRootPath.set(rootDir.absolutePath)
            task.baseName.set("wave9app")
            task.appId.set("com.example.apkapp")
            task.appVersion.set("2.4.0")
            task.gitHash.set("abc1234")
            task.versionCode.set(24)
            task.minSdk.set(24)
            task.compileSdk.set(35)
            task.targetSdk.set(35)
            task.buildVariant.set("development")
            task.targetAbi.set("arm64-v8a")
            task.pageSize16Kb.set(true)
            task.jniLibsDirectories.set(listOf("custom-jni"))
            task.manifestFile.set(manifestFile)
            task.generatedManifestResDir.set(manifestResDir)
            task.generatedAndroidResDir.set(generatedResDir)
            task.outputDirectory.set(outDir)
            task.secondaryOutputDirectory.set(secondaryOut)

            val recordedCmds = mutableListOf<List<String>>()
            var legacyFallbackTriggered = false
            var zipalignFallbackTriggered = false
            var apksignerFallbackTriggered = false

            task.processExecutorForTesting = { cmd ->
                recordedCmds.add(cmd)
                val exe = File(cmd.first()).name.lowercase()
                when {
                    exe.startsWith("aapt2") && cmd.getOrNull(1) == "compile" -> {
                        val outIdx = cmd.indexOf("-o")
                        val outFlata = File(cmd[outIdx + 1])
                        if (!cmd.contains("--legacy") && outFlata.name == "app-res.flata") {
                            legacyFallbackTriggered = true
                            1 to "legacy compile required"
                        } else {
                            outFlata.parentFile?.mkdirs()
                            outFlata.writeBytes(byteArrayOf(1, 2, 3))
                            0 to ""
                        }
                    }

                    exe.startsWith("aapt2") && cmd.getOrNull(1) == "link" -> {
                        val javaIdx = cmd.indexOf("--java")
                        val rJavaDir = File(cmd[javaIdx + 1])
                        val outIdx = cmd.indexOf("-o")
                        val linkedAp = File(cmd[outIdx + 1])
                        val pkgR = File(rJavaDir, "com/example/apkapp/R.java")
                        pkgR.parentFile?.mkdirs()
                        pkgR.writeText(
                            """
                            package com.example.apkapp;
                            public final class R {
                                public static final class string {
                                    public static final int app_name = 0x7f010001;
                                }
                            }
                            """.trimIndent()
                        )
                        wave9WriteZip(
                            linkedAp,
                            mapOf(
                                "AndroidManifest.xml" to byteArrayOf(0x03, 0x00, 0x08, 0x00),
                                "resources.arsc" to byteArrayOf(0x02, 0x00, 0x0C, 0x00),
                                "res/raw/sample_doc.txt" to "raw-content".toByteArray()
                            )
                        )
                        0 to ""
                    }

                    exe.startsWith("aapt2") && cmd.getOrNull(1) == "optimize" -> {
                        val outIdx = cmd.indexOf("-o")
                        val outAp = File(cmd[outIdx + 1])
                        val inAp = File(cmd.last())
                        outAp.parentFile?.mkdirs()
                        inAp.copyTo(outAp, overwrite = true)
                        0 to ""
                    }

                    cmd.contains("com.android.tools.r8.D8") || cmd.contains("com.android.tools.r8.R8") -> {
                        val atArg = cmd.first { it.startsWith("@") }.removePrefix("@")
                        val lines = File(atArg).readLines()
                        val dexOutDir = File(lines[lines.indexOf("--output") + 1])
                        dexOutDir.mkdirs()
                        val dexDescriptors = requiredClasses.joinToString("\u0000") { "L${it.replace('.', '/')};" }
                        File(dexOutDir, "classes.dex").writeBytes("dex\n039\u0000$dexDescriptors".toByteArray(StandardCharsets.ISO_8859_1))
                        val mapIdx = lines.indexOf("--pg-map-output")
                        if (mapIdx >= 0 && mapIdx + 1 < lines.size) {
                            File(lines[mapIdx + 1]).apply { parentFile?.mkdirs() }.writeText("")
                        }
                        0 to ""
                    }

                    exe.startsWith("zipalign") -> {
                        val outApk = File(cmd.last())
                        val inApk = File(cmd[cmd.size - 2])
                        if (cmd.contains("-P")) {
                            zipalignFallbackTriggered = true
                            1 to "unsupported -P option"
                        } else {
                            inApk.copyTo(outApk, overwrite = true)
                            0 to ""
                        }
                    }

                    cmd.any { it.contains("apksigner", ignoreCase = true) } -> {
                        if (cmd.contains("--alignment-preserved")) {
                            apksignerFallbackTriggered = true
                            2 to "Unknown option: --alignment-preserved"
                        } else {
                            val outIdx = cmd.indexOf("--out")
                            val signedApk = File(cmd[outIdx + 1])
                            val inApk = File(cmd.last())
                            inApk.copyTo(signedApk, overwrite = true)
                            File("${signedApk.absolutePath}.idsig").writeText("v4sig")
                            0 to ""
                        }
                    }

                    exe.startsWith("keytool") -> {
                        val ksIdx = cmd.indexOf("-keystore")
                        File(cmd[ksIdx + 1]).apply { parentFile?.mkdirs() }.writeText("stub-keystore")
                        0 to ""
                    }

                    else -> 0 to ""
                }
            }

            task.packageApk()

            expect(legacyFallbackTriggered).toEqual(true)
            expect(zipalignFallbackTriggered).toEqual(true)
            expect(apksignerFallbackTriggered).toEqual(true)

            val expectedApk = File(outDir, "wave9app-development.apk")
            expect(expectedApk.isFile).toEqual(true)
            expect(File(outDir, "stale-old.apk").exists()).toEqual(false)
            expect(File(outDir, "stale-old.apk.idsig").exists()).toEqual(false)

            val secondaryApk = File(secondaryOut, "wave9app-development.apk")
            expect(secondaryApk.isFile).toEqual(true)
            expect(File(secondaryOut, "wave9app-development.apk.idsig").exists()).toEqual(false)

            val apkEntries = ZipFile(expectedApk).use { zf ->
                zf.entries().asSequence().map { it.name }.toSet()
            }
            expect("classes.dex" in apkEntries).toEqual(true)
            expect("assets/app_asset.json" in apkEntries).toEqual(true)
            expect("assets/aar_asset.txt" in apkEntries).toEqual(true)
            expect("META-INF/services/com.example.ServiceApi" in apkEntries).toEqual(true)
            expect("kotlin/kotlin.kotlin_builtins" in apkEntries).toEqual(true)
            expect("lib/arm64-v8a/libappnative.so" in apkEntries).toEqual(true)
            expect("lib/arm64-v8a/libcustom.so" in apkEntries).toEqual(true)
            expect("lib/arm64-v8a/libknapp.so" in apkEntries).toEqual(true)
            expect("lib/arm64-v8a/libmtrl_jni.so" in apkEntries).toEqual(true)

            // Verify second run with pageSize16Kb = false takes direct 4KB zipalign and non-preserved apksigner branch
            task.pageSize16Kb.set(false)
            task.buildVariant.set("production")
            zipalignFallbackTriggered = false
            apksignerFallbackTriggered = false
            task.packageApk()
            expect(zipalignFallbackTriggered).toEqual(false)
            expect(apksignerFallbackTriggered).toEqual(false)
            expect(File(outDir, "wave9app-production.apk").isFile).toEqual(true)
            expect(recordedCmds.any { it.contains("--release") }).toEqual(false)
        } finally {
            if (origUserHome != null) System.setProperty("user.home", origUserHome)
            java.nio.file.Files.deleteIfExists(File(rootDir, "fake-user-home/.gradle").toPath())
            rootDir.deleteRecursively()
        }
    }

    test("packageApk skips when disabled, validates missing manifest refs, and resolves includedBuildRootPaths") {
        val rootDir = wave9CreateTempDir("wave9-apk-errors")
        try {
            val sdkDir = wave9CreateAndroidSdkLayout(File(rootDir, "sdk"), compileSdk = 35)
            val props = Properties().apply { setProperty("sdk.dir", sdkDir.absolutePath) }
            File(rootDir, "local.properties").outputStream().use { props.store(it, "test") }

            val project = ProjectBuilder.builder().withProjectDir(rootDir).build()
            val outDir = File(rootDir, "out")
            val manifest = File(rootDir, "AndroidManifest.xml")

            val task = project.tasks.register("packageApkChecks", GenericUiPackageAndroidApkTask::class.java).get()
            task.androidEnabled.set(false)
            task.outputDirectory.set(outDir)
            task.manifestFile.set(manifest)
            task.generatedManifestResDir.set(File(rootDir, "mres"))
            task.generatedAndroidResDir.set(File(rootDir, "ares"))
            task.packageApk()
            expect(outDir.isDirectory).toEqual(true)

            // Enabled without manifest throws
            task.androidEnabled.set(true)
            var missingManifestMsg = ""
            try {
                task.packageApk()
            } catch (ex: GradleException) {
                missingManifestMsg = ex.message.orEmpty()
            }
            expect(missingManifestMsg.contains("AndroidManifest.xml not found")).toEqual(true)

            // Enabled with manifest + missing @drawable/missing_icon triggers validateManifestResourceReferences
            val incRoot = File(rootDir, "included-lib").apply { mkdirs() }
            val incBuild = File(incRoot, "mobile/build").apply { mkdirs() }
            wave9WriteClassFiles(File(incBuild, "classes/kotlin/android/main"), listOf("com.example.inc.IncludedView"))
            val buildDir = project.layout.buildDirectory.get().asFile.apply { mkdirs() }
            wave9WriteClassFiles(
                File(buildDir, "classes/kotlin/android/main"),
                listOf("com.example.app.App")
            )
            File(rootDir, "mres/values").apply { mkdirs() }
            File(rootDir, "mres/values/strings.xml").writeText("<resources><string name=\"ok\">ok</string></resources>")
            manifest.writeText(
                """<manifest xmlns:android="http://schemas.android.com/apk/res/android" package="com.example.app"><application android:icon="@drawable/missing_icon" android:name=".App"/></manifest>"""
            )

            task.projectRootPath.set(rootDir.absolutePath)
            task.includedBuildRootPaths.set(listOf(incRoot.absolutePath))
            task.enabledGenericUiModulePaths.set(listOf(":mobile"))
            var missingRefMsg = ""
            try {
                task.packageApk()
            } catch (ex: GradleException) {
                missingRefMsg = ex.message.orEmpty()
            }
            expect(missingRefMsg.contains("@drawable/missing_icon")).toEqual(true)
        } finally {
            rootDir.deleteRecursively()
        }
    }

    test("GenerateAndroidActivitiesTask handles disabled flag, SPI contributions, KNode bootstrap, empty maps, and validation failures") {
        val rootDir = wave9CreateTempDir("wave9-gen-activities")
        val contributor = Wave9AndroidTestContributor(extensionModulePath = ":ext:wave9-android-spi")
        GenericUiExtensionContributorRegistry.register(contributor)
        try {
            val project = ProjectBuilder.builder().withProjectDir(rootDir).build()
            val outDir = File(rootDir, "generated-activities")
            val srcDir = File(rootDir, "custom-src").apply { mkdirs() }
            File(srcDir, "MainView.kt").writeText(
                """
                package com.example.act
                import com.nexustools.genericui.annotation.MainAppFragment
                import com.nexustools.genericui.annotation.AppFragment

                @MainAppFragment(label = "Home", route = "/home")
                class HomeScreen

                @AppFragment(route = "/details", dialog = true)
                class DetailDialog
                """.trimIndent()
            )

            val task = project.tasks.register("genActTask", GenericUiGenerateAndroidActivitiesTask::class.java).get()
            task.outputDirectory.set(outDir)
            task.androidEnabled.set(false)
            task.generate()
            expect(outDir.isDirectory).toEqual(true)

            task.androidEnabled.set(true)
            task.projectRootPath.set(rootDir.absolutePath)
            task.sourceDirectories.set(listOf(srcDir.absolutePath))
            task.appId.set("com.example.act")
            task.appName.set("Wave9ActApp")
            task.appVersion.set("1.2.3")
            task.gitHash.set("feedbeef")
            task.themeColor.set("#336699")
            task.lightThemeColors.set(emptyMap())
            task.darkThemeColors.set(emptyMap())
            task.themeStyleSheetObjectFqn.set("com.example.act.GeneratedThemeStyles")
            task.precompiledStyleSheetObjectFqn.set("com.example.act.PrecompiledStyles")
            task.enabledExtensionModulePaths.set(listOf(":ext:wave9-android-spi"))
            task.binaryCodecsEnabled.set(false)
            task.knodeBootstrapCall.set("com.example.knode.bootstrapRuntime()")
            task.generate()

            val homeActivity = File(outDir, "com/example/act/HomeScreenActivity.kt").readText()
            expect(homeActivity.contains("private var extAttached: Boolean = false")).toEqual(true)
            expect(homeActivity.contains("extAttached = true")).toEqual(true)
            expect(homeActivity.contains("extAttached = false")).toEqual(true)
            expect(homeActivity.contains("fun wave9CheckAttached(): Boolean = extAttached")).toEqual(true)
            expect(homeActivity.contains("import com.example.ext.ActivityHook")).toEqual(true)

            val appFile = File(outDir, "com/example/act/GeneratedAndroidApplication.kt").readText()
            expect(appFile.contains("GlobalRuntimeInit.boot(this)")).toEqual(true)
            expect(appFile.contains("com.example.ext.installSpiProvider()")).toEqual(true)
            expect(appFile.contains("com.example.knode.bootstrapRuntime((try { applicationContext }")).toEqual(true)
            expect(appFile.contains("feedbeef")).toEqual(true)
            expect(appFile.contains("GeneratedThemeStyles")).toEqual(true)

            expect(File(outDir, "com/example/act/HomeScreenBinding.kt").isFile).toEqual(true)
            expect(File(outDir, "com/example/act/generated/GlobalAndroidHelper.kt").isFile).toEqual(true)

            // Direct Companion call with projectRootDir = null, raw non-() knodeBootstrapCall, empty fragments
            val directOut = File(rootDir, "direct-out")
            val emptyConfig = GenericUiResolvedVariantConfig(
                targetScope = GenericUiVariantScope.ANDROID,
                appId = "com.example.empty",
                appName = "EmptyApp",
                appVersion = "1.0.0",
                gitHash = "",
                packageName = "com.example.empty",
                windowTitle = "EmptyApp",
                windowWidth = 800,
                windowHeight = 600,
                minWindowWidth = 320,
                minWindowHeight = 240,
                windowResizable = true,
                fullscreen = false,
                windowAlwaysOnTop = false,
                windowAspectRatio = null,
                themeMode = "dark",
                themeColor = "#0d6efd",
                lightThemeColors = emptyMap(),
                darkThemeColors = emptyMap(),
                hasCustomThemeOverrides = false,
                iconPath = null,
                appleIconExplicitlyProvided = false,
                globalStyleSheet = null
            )
            val emptyFiles = GenericUiGenerateAndroidActivitiesTask.generateAndroidActivities(
                outputDir = directOut,
                discoveredFragments = emptyList(),
                resolvedConfig = emptyConfig,
                projectRootDir = null,
                binaryCodecsEnabled = true,
                knodeBootstrapCall = "println(\"boot\")"
            )
            expect(emptyFiles.any { it.name == "GeneratedAndroidApplication.kt" }).toEqual(true)
            val emptyAppSrc = emptyFiles.first { it.name == "GeneratedAndroidApplication.kt" }.readText()
            expect(emptyAppSrc.contains("println(\"boot\")")).toEqual(true)

            // Validation failures in resolveAndroidFragments:
            val nonNoArgFrag = GenericUiDiscoveredFragment(
                packageName = "com.example.bad",
                simpleName = "BadCtorFragment",
                qualifiedName = "com.example.bad.BadCtorFragment",
                isMainFragment = true,
                targets = listOf(GenericUiVariantScope.ANDROID),
                hasNoArgConstructor = false
            )
            var badCtorThrown = false
            try {
                GenericUiGenerateAndroidActivitiesTask.resolveAndroidFragments(listOf(nonNoArgFrag))
            } catch (_: GradleException) {
                badCtorThrown = true
            }
            expect(badCtorThrown).toEqual(true)

            val dupMain1 = GenericUiDiscoveredFragment(
                packageName = "com.example.dup",
                simpleName = "MainA",
                qualifiedName = "com.example.dup.MainA",
                isMainFragment = true,
                targets = listOf(GenericUiVariantScope.ANDROID),
                hasNoArgConstructor = true
            )
            val dupMain2 = GenericUiDiscoveredFragment(
                packageName = "com.example.dup",
                simpleName = "MainB",
                qualifiedName = "com.example.dup.MainB",
                isMainFragment = true,
                targets = listOf(GenericUiVariantScope.ANDROID),
                hasNoArgConstructor = true
            )
            var dupMainThrown = false
            try {
                GenericUiGenerateAndroidActivitiesTask.resolveAndroidFragments(listOf(dupMain1, dupMain2))
            } catch (_: GradleException) {
                dupMainThrown = true
            }
            expect(dupMainThrown).toEqual(true)
        } finally {
            GenericUiExtensionContributorRegistry.unregister(contributor)
            rootDir.deleteRecursively()
        }
    }
}
