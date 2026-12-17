package com.nexustools.genericui.plugin

import com.nexustools.knode.jest.dsl.JestSuite
import com.nexustools.knode.jest.dsl.JestSuiteNode
import com.nexustools.knode.jest.dsl.jestSuite
import org.gradle.api.internal.project.ProjectInternal
import org.gradle.testfixtures.ProjectBuilder
import java.io.ByteArrayOutputStream
import java.io.File
import java.nio.charset.StandardCharsets
import java.nio.file.Files
import java.util.jar.JarEntry
import java.util.jar.JarOutputStream
import javax.tools.ToolProvider

@JestSuite
val mobileSizeAndResourcePruningSuite: JestSuiteNode = jestSuite("Mobile Optimization DSL & Resource Pruning") {

    it("Android and Apple optimization configs resolve dev vs prod defaults, DSL helpers, and variant overrides") {
        val androidOpt = GenericUiAndroidOptimizationConfig()
        expect(androidOpt.effectiveMinify(isProduction = false)).toBe(false)
        expect(androidOpt.effectiveShrinkResources(isProduction = false)).toBe(false)
        expect(androidOpt.effectiveOptimizeAapt2(isProduction = false)).toBe(false)
        expect(androidOpt.effectiveStripDebugData(isProduction = false)).toBe(false)
        expect(androidOpt.effectivePruneUnreferencedResources(isProduction = false)).toBe(false)

        expect(androidOpt.effectiveMinify(isProduction = true)).toBe(true)
        expect(androidOpt.effectiveShrinkResources(isProduction = true)).toBe(true)
        expect(androidOpt.effectiveOptimizeAapt2(isProduction = true)).toBe(true)
        expect(androidOpt.effectiveStripDebugData(isProduction = true)).toBe(true)
        expect(androidOpt.effectivePruneUnreferencedResources(isProduction = true)).toBe(true)
        expect(androidOpt.convertPngToWebp).toBe(true)

        androidOpt.locale("en", "es", "en")
        androidOpt.density("xhdpi", "xxhdpi")
        androidOpt.keepResource("drawable/hero_*", "raw/config.json")
        androidOpt.proguardFile("proguard-rules.pro")
        expect(androidOpt.locales).toEqual(listOf("en", "es"))
        expect(androidOpt.targetDensities).toEqual(listOf("xhdpi", "xxhdpi"))
        expect(androidOpt.keepResources).toEqual(listOf("drawable/hero_*", "raw/config.json"))
        expect(androidOpt.proguardFiles).toEqual(listOf("proguard-rules.pro"))

        val prodOverride = GenericUiAndroidOptimizationConfig().apply {
            minifyEnabled = false
            convertPngToWebp = false
            locale("fr")
            keepResource("xml/custom_*")
        }
        val mergedAndroid = androidOpt.mergeWith(prodOverride)
        expect(mergedAndroid.effectiveMinify(isProduction = true)).toBe(false)
        expect(mergedAndroid.effectiveShrinkResources(isProduction = true)).toBe(true)
        expect(mergedAndroid.convertPngToWebp).toBe(false)
        expect(mergedAndroid.locales).toEqual(listOf("en", "es", "fr"))
        expect(mergedAndroid.keepResources).toEqual(listOf("drawable/hero_*", "raw/config.json", "xml/custom_*"))

        val appleOpt = GenericUiAppleOptimizationConfig()
        expect(appleOpt.effectiveStripSymbols(isProduction = false)).toBe(false)
        expect(appleOpt.effectiveDeadStrip(isProduction = false)).toBe(false)
        expect(appleOpt.effectiveStripDebugData(isProduction = false)).toBe(false)
        expect(appleOpt.effectivePruneUnreferencedResources(isProduction = false)).toBe(false)

        expect(appleOpt.effectiveStripSymbols(isProduction = true)).toBe(true)
        expect(appleOpt.effectiveDeadStrip(isProduction = true)).toBe(true)
        expect(appleOpt.effectiveStripDebugData(isProduction = true)).toBe(true)
        expect(appleOpt.effectivePruneUnreferencedResources(isProduction = true)).toBe(true)
        expect(appleOpt.pureUiKitHost).toBe(false)

        appleOpt.keepResource("drawable/splash_*")
        val iosOverride = GenericUiAppleOptimizationConfig().apply {
            pureUiKitHost = true
            stripSymbols = false
            keepResource("raw/seed.json")
        }
        val mergedApple = appleOpt.mergeWith(iosOverride)
        expect(mergedApple.pureUiKitHost).toBe(true)
        expect(mergedApple.effectiveStripSymbols(isProduction = true)).toBe(false)
        expect(mergedApple.effectiveDeadStrip(isProduction = true)).toBe(true)
        expect(mergedApple.keepResources).toEqual(listOf("drawable/splash_*", "raw/seed.json"))
    }

    it("GenericUiGradlePlugin wires Android and Apple optimization DSL onto tasks for dev and prod") {
        val tempDir = Files.createTempDirectory("genericui-opt-dsl").toFile()
        try {
            val project = ProjectBuilder.builder().withProjectDir(tempDir).withName("OptDslApp").build()
            project.pluginManager.apply("com.nexustools.genericui")
            val ext = project.extensions.getByType(GenericUiExtension::class.java)
            ext.backends {
                android(true)
                ios(true)
                ipados(true)
            }
            ext.android {
                optimization {
                    locale("en", "de")
                    density("xxhdpi")
                    keepResource("drawable/keep_from_base")
                    proguardFile("custom.pro")
                }
                variant("production") {
                    optimization {
                        convertPngToWebp = false
                    }
                }
            }
            ext.appleCommon {
                optimization {
                    keepResource("drawable/shared_apple")
                }
            }
            ext.ios {
                optimization {
                    pureUiKitHost = true
                    keepResource("raw/ios_only")
                }
            }
            (project as ProjectInternal).evaluate()

            val devApk = project.tasks.getByName("packageGenericUiAndroidDevelopmentApk") as GenericUiPackageAndroidApkTask
            expect(devApk.minifyEnabled.get()).toBe(false)
            expect(devApk.shrinkResources.get()).toBe(false)
            expect(devApk.optimizeAapt2.get()).toBe(false)
            expect(devApk.stripDebugData.get()).toBe(false)
            expect(devApk.pruneUnreferencedResources.get()).toBe(false)

            val prodApk = project.tasks.getByName("packageGenericUiAndroidProductionApk") as GenericUiPackageAndroidApkTask
            expect(prodApk.minifyEnabled.get()).toBe(true)
            expect(prodApk.shrinkResources.get()).toBe(true)
            expect(prodApk.optimizeAapt2.get()).toBe(true)
            expect(prodApk.stripDebugData.get()).toBe(true)
            expect(prodApk.pruneUnreferencedResources.get()).toBe(true)
            expect(prodApk.convertPngToWebp.get()).toBe(false)
            expect(prodApk.locales.get()).toEqual(listOf("en", "de"))
            expect(prodApk.targetDensities.get()).toEqual(listOf("xxhdpi"))
            expect(prodApk.keepResources.get()).toEqual(listOf("drawable/keep_from_base"))
            expect(prodApk.proguardFiles.get()).toEqual(listOf("custom.pro"))

            val iosTask = project.tasks.getByName("generateGenericUiIosApp") as GenericUiGenerateIosAppTask
            expect(iosTask.pureUiKitHost.get()).toBe(true)
            expect(iosTask.stripSymbols.get()).toBe(true)
            expect(iosTask.deadStrip.get()).toBe(true)
            expect(iosTask.stripDebugData.get()).toBe(true)
            expect(iosTask.pruneUnreferencedResources.get()).toBe(true)
            expect(iosTask.keepResources.get()).toEqual(listOf("drawable/shared_apple", "raw/ios_only"))

            val ipadosTask = project.tasks.getByName("generateGenericUiIpadosApp") as GenericUiGenerateIosAppTask
            expect(ipadosTask.pureUiKitHost.get()).toBe(false)
            expect(ipadosTask.keepResources.get()).toEqual(listOf("drawable/shared_apple"))
        } finally {
            tempDir.deleteRecursively()
        }
    }

    it("GenericUiAndroidResourcePruner parses r8-usage.txt, scans bytecode/manifest/XML, prunes assets, and writes report") {
        val tempDir = Files.createTempDirectory("genericui-android-prune").toFile()
        try {
            val usageFile = File(tempDir, "r8-usage.txt").apply {
                writeText(
                    """
                    com.example.res.R${'$'}drawable:
                        public static final int unused_banner
                    com.example.res.Resource${'$'}raw:
                        public static final int unused_blob
                    com.example.res.R${'$'}xml
                    com.example.DeadScreen:
                        public void renderUnused()
                    """.trimIndent() + "\n",
                    StandardCharsets.UTF_8
                )
            }
            val deadUsage = GenericUiAndroidResourcePruner.parseR8UsageFile(usageFile)
            expect("com.example.res.R${'$'}drawable#unused_banner" in deadUsage).toBe(true)
            expect("drawable/unused_banner" in deadUsage).toBe(true)
            expect("raw/unused_blob" in deadUsage).toBe(true)
            expect("com.example.res.R${'$'}xml" in deadUsage).toBe(true)

            // Compile real Java classes so binary constant-pool Fieldref + String scanning is exercised
            val srcDir = File(tempDir, "src").apply { mkdirs() }
            val clsDir = File(tempDir, "classes").apply { mkdirs() }
            val rJava = File(srcDir, "com/example/res/R.java").apply {
                parentFile.mkdirs()
                writeText(
                    """
                    package com.example.res;
                    public final class R {
                        public static final class drawable {
                            public static int used_hero = 1;
                            public static int unused_banner = 2;
                        }
                    }
                    """.trimIndent()
                )
            }
            val appJava = File(srcDir, "com/example/LiveScreen.java").apply {
                parentFile.mkdirs()
                writeText(
                    """
                    package com.example;
                    import com.example.res.R;
                    public class LiveScreen {
                        public int id() { return R.drawable.used_hero; }
                        public String uri() { return "res://raw/used_uri.json"; }
                    }
                    """.trimIndent()
                )
            }
            val deadJava = File(srcDir, "com/example/DeadScreen.java").apply {
                parentFile.mkdirs()
                writeText(
                    """
                    package com.example;
                    import com.example.res.R;
                    public class DeadScreen {
                        public int renderUnused() { return R.drawable.unused_banner; }
                    }
                    """.trimIndent()
                )
            }
            val compiler = ToolProvider.getSystemJavaCompiler()
            expect(compiler != null).toBe(true)
            val errOut = ByteArrayOutputStream()
            val exit = compiler!!.run(
                null,
                ByteArrayOutputStream(),
                errOut,
                "-d",
                clsDir.absolutePath,
                rJava.absolutePath,
                appJava.absolutePath,
                deadJava.absolutePath
            )
            expect(exit).toEqual(0)

            val appJar = File(tempDir, "app.jar")
            JarOutputStream(appJar.outputStream().buffered()).use { jos ->
                clsDir.walkTopDown().filter { it.isFile && it.extension == "class" }.forEach { f ->
                    val rel = f.relativeTo(clsDir).invariantSeparatorsPath
                    jos.putNextEntry(JarEntry(rel))
                    jos.write(f.readBytes())
                    jos.closeEntry()
                }
            }

            val manifest = File(tempDir, "AndroidManifest.xml").apply {
                writeText(
                    """
                    <manifest xmlns:android="http://schemas.android.com/apk/res/android" package="com.example">
                        <application android:icon="@mipmap/ic_launcher" android:networkSecurityConfig="@xml/net_sec"/>
                    </manifest>
                    """.trimIndent()
                )
            }
            val stagedRes = File(tempDir, "staged-res").apply { mkdirs() }
            File(stagedRes, "mipmap-anydpi-v26/ic_launcher.xml").apply {
                parentFile.mkdirs()
                writeText(
                    """
                    <adaptive-icon xmlns:android="http://schemas.android.com/apk/res/android">
                        <foreground android:drawable="@drawable/ic_launcher_foreground"/>
                    </adaptive-icon>
                    """.trimIndent()
                )
            }
            File(stagedRes, "drawable/ic_launcher_foreground.xml").apply {
                parentFile.mkdirs()
                writeText("<inset xmlns:android=\"http://schemas.android.com/apk/res/android\" android:drawable=\"@drawable/icon\"/>")
            }
            File(stagedRes, "drawable/icon.xml").writeText("<vector/>")
            File(stagedRes, "xml/net_sec.xml").apply {
                parentFile.mkdirs()
                writeText("<network-security-config/>")
            }
            File(stagedRes, "drawable/used_hero.png").writeBytes(ByteArray(128) { 1 })
            File(stagedRes, "drawable/unused_banner.png").writeBytes(ByteArray(512) { 2 })
            File(stagedRes, "font/unused_font.ttf").apply {
                parentFile.mkdirs()
                writeBytes(ByteArray(256) { 3 })
            }

            val stagedAssets = File(tempDir, "staged-assets").apply { mkdirs() }
            File(stagedAssets, "raw/used_uri.json").apply {
                parentFile.mkdirs()
                writeText("{\"used\":true}")
            }
            File(stagedAssets, "raw/kept_blob.bin").apply {
                parentFile.mkdirs()
                writeBytes(ByteArray(64) { 4 })
            }
            File(stagedAssets, "raw/unused_blob.dat").writeBytes(ByteArray(1024) { 5 })

            val keepPatterns = listOf("raw/kept_*")
            val refs = GenericUiAndroidResourcePruner.scanClasspathResourceReferences(
                classpathInputs = listOf(appJar),
                manifestFile = manifest,
                stagedAppResDir = stagedRes,
                deadUsageEntries = deadUsage,
                keepPatterns = keepPatterns
            )
            expect("drawable/used_hero" in refs).toBe(true)
            expect("drawable/icon" in refs).toBe(true)
            expect("xml/net_sec" in refs).toBe(true)
            expect("drawable/unused_banner" in refs).toBe(false)

            val reportFile = File(tempDir, "reports/android-resource-usage.txt")
            val summary = GenericUiAndroidResourcePruner.pruneUnreferencedAssets(
                stagedAppResDir = stagedRes,
                assetRoots = listOf(stagedAssets),
                referencedKeys = refs,
                deadUsageEntries = deadUsage,
                keepPatterns = keepPatterns,
                reportFile = reportFile
            )

            expect(File(stagedRes, "drawable/used_hero.png").isFile).toBe(true)
            expect(File(stagedRes, "drawable/icon.xml").isFile).toBe(true)
            expect(File(stagedRes, "xml/net_sec.xml").isFile).toBe(true)
            expect(File(stagedAssets, "raw/used_uri.json").isFile).toBe(true)
            expect(File(stagedAssets, "raw/kept_blob.bin").isFile).toBe(true)

            expect(File(stagedRes, "drawable/unused_banner.png").exists()).toBe(false)
            expect(File(stagedRes, "font/unused_font.ttf").exists()).toBe(false)
            expect(File(stagedAssets, "raw/unused_blob.dat").exists()).toBe(false)

            expect(summary.bytesSaved).toEqual(512L + 256L + 1024L)
            val reportText = reportFile.readText(StandardCharsets.UTF_8)
            expect(reportText.contains("BYTES SAVED: 1792 bytes")).toBe(true)
            expect(reportText.contains("KEEP drawable/used_hero")).toBe(true)
            expect(reportText.contains("STRIP drawable/unused_banner")).toBe(true)
            expect(reportText.contains("REMOVE drawable/unused_banner.png (512 bytes)")).toBe(true)
        } finally {
            tempDir.deleteRecursively()
        }
    }

    it("GenericUiIosResourcePruner parses Apple linkmap symbols, prunes bundle assets, and writes usage report") {
        val tempDir = Files.createTempDirectory("genericui-ios-prune").toFile()
        try {
            val linkmapFile = File(tempDir, "genericui-linkmap.txt").apply {
                writeText(
                    """
                    # Path: /tmp/iosApp.app/iosApp
                    # Arch: arm64
                    # Symbols:
                    # Address\tSize    \tFile  Name
                    0x100004000\t0x00000040\t[  1] _kfun:com.example.res.R.drawable#<get-used_logo>(){}com.nexustools.genericui.resource.DrawableResourceID
                    # Dead Stripped Symbols:
                    #         \tSize    \tFile  Name
                    <<dead>> \t0x00000040\t[  2] _kfun:com.example.res.R.drawable#<get-dead_splash>(){}com.nexustools.genericui.resource.DrawableResourceID
                    <<dead>> \t0x00000040\t[  2] _kfun:com.example.res.R.raw#<get-dead_dump>(){}com.nexustools.genericui.resource.RawResourceID
                    """.trimIndent() + "\n",
                    StandardCharsets.UTF_8
                )
            }
            val manifestJson = File(tempDir, "genericui-module-resources.json").apply {
                writeText(
                    """
                    {
                      "schemaVersion": 2,
                      "entries": [
                        {"type":"DRAWABLE","name":"used_logo","id":1,"relativePath":"app/drawable/used_logo.png","canonicalRelativePath":"app/drawable/used_logo.png","nativeResourceKey":"app/drawable/used_logo.png"},
                        {"type":"DRAWABLE","name":"dead_splash","id":2,"relativePath":"app/drawable/dead_splash.png","canonicalRelativePath":"app/drawable/dead_splash.png","nativeResourceKey":"app/drawable/dead_splash.png"},
                        {"type":"RAW","name":"dead_dump","id":3,"relativePath":"app/raw/dead_dump.bin","canonicalRelativePath":"app/raw/dead_dump.bin","nativeResourceKey":"app/raw/dead_dump.bin"},
                        {"type":"RAW","name":"kept_seed","id":4,"relativePath":"app/raw/kept_seed.json","canonicalRelativePath":"app/raw/kept_seed.json","nativeResourceKey":"app/raw/kept_seed.json"}
                      ]
                    }
                    """.trimIndent(),
                    StandardCharsets.UTF_8
                )
            }

            val appBundle = File(tempDir, "iosApp.app").apply { mkdirs() }
            File(appBundle, "Info.plist").writeText(
                """
                <?xml version="1.0" encoding="UTF-8"?>
                <plist version="1.0"><dict><key>CFBundleIconName</key><string>AppIcon</string></dict></plist>
                """.trimIndent()
            )
            File(appBundle, "Assets.car").writeBytes(ByteArray(32) { 7 })
            File(appBundle, "Resources/app/drawable/used_logo.png").apply {
                parentFile.mkdirs()
                writeBytes(ByteArray(100) { 1 })
            }
            File(appBundle, "Resources/app/drawable/dead_splash.png").apply {
                parentFile.mkdirs()
                writeBytes(ByteArray(400) { 2 })
            }
            File(appBundle, "Resources/app/raw/dead_dump.bin").apply {
                parentFile.mkdirs()
                writeBytes(ByteArray(800) { 3 })
            }
            File(appBundle, "Resources/app/raw/kept_seed.json").apply {
                parentFile.mkdirs()
                writeText("{\"seed\":1}")
            }

            val reportFile = File(tempDir, "reports/genericui/ios-resource-usage.txt")
            val summary = GenericUiIosResourcePruner.pruneAppBundle(
                appBundleDir = appBundle,
                linkmapFile = linkmapFile,
                moduleResourcesManifest = manifestJson,
                keepPatterns = listOf("raw/kept_*"),
                reportFile = reportFile
            )

            expect(File(appBundle, "Assets.car").isFile).toBe(true)
            expect(File(appBundle, "Resources/app/drawable/used_logo.png").isFile).toBe(true)
            expect(File(appBundle, "Resources/app/raw/kept_seed.json").isFile).toBe(true)
            expect(File(appBundle, "Resources/app/drawable/dead_splash.png").exists()).toBe(false)
            expect(File(appBundle, "Resources/app/raw/dead_dump.bin").exists()).toBe(false)
            expect(summary.bytesSaved).toEqual(1200L)

            val reportText = reportFile.readText(StandardCharsets.UTF_8)
            expect(reportText.contains("BYTES SAVED: 1200 bytes")).toBe(true)
            expect(reportText.contains("KEEP drawable/used_logo")).toBe(true)
            expect(reportText.contains("STRIP drawable/dead_splash")).toBe(true)
            expect(reportText.contains("STRIP raw/dead_dump")).toBe(true)

            val script = GenericUiIosResourcePruner.renderXcodePostLinkPruneScript("ipados", listOf("raw/kept_*"))
            expect(script.contains("CONFIGURATION")).toBe(true)
            expect(script.contains("genericui-linkmap.txt")).toBe(true)
            expect(script.contains("ipados-resource-usage.txt")).toBe(true)
        } finally {
            tempDir.deleteRecursively()
        }
    }

    it("GenericUiGenerateIosAppTask emits Debug/Release strip & dead-strip settings, post-link prune phase, pureUiKitHost, and filters stray artifacts") {
        val tempDir = Files.createTempDirectory("genericui-ios-pbx").toFile()
        try {
            val pbx = GenericUiGenerateIosAppTask.renderPbxproj(
                appName = "OptIos",
                appId = "com.example.optios",
                appVersion = "1.0.0",
                frameworkName = "OptIos",
                deviceFamily = GenericUiGenerateIosAppTask.DEVICE_FAMILY_IPHONE
            )
            expect(pbx.contains("DEBUG_INFORMATION_FORMAT = dwarf;")).toBe(true)
            expect(pbx.contains("STRIP_INSTALLED_PRODUCT = NO;")).toBe(true)
            expect(pbx.contains("ENABLE_TESTABILITY = YES;")).toBe(true)
            expect(pbx.contains("DEAD_CODE_STRIPPING = NO;")).toBe(true)

            expect(pbx.contains("DEBUG_INFORMATION_FORMAT = \"dwarf-with-dsym\";")).toBe(true)
            expect(pbx.contains("DEPLOYMENT_POSTPROCESSING = YES;")).toBe(true)
            expect(pbx.contains("STRIP_INSTALLED_PRODUCT = YES;")).toBe(true)
            expect(pbx.contains("STRIP_STYLE = all;")).toBe(true)
            expect(pbx.contains("STRIP_SWIFT_SYMBOLS = YES;")).toBe(true)
            expect(pbx.contains("SWIFT_REFLECTION_METADATA_LEVEL = none;")).toBe(true)
            expect(pbx.contains("SWIFT_OPTIMIZATION_LEVEL = \"-Osize\";")).toBe(true)
            expect(pbx.contains("LLVM_LTO = YES_THIN;")).toBe(true)
            expect(pbx.contains("DEAD_CODE_STRIPPING = YES;")).toBe(true)
            expect(pbx.contains("-Wl,-dead_strip")).toBe(true)
            expect(pbx.contains("-Wl,-dead_strip_dylibs")).toBe(true)
            expect(pbx.contains("-Wl,-map,\$(TARGET_TEMP_DIR)/genericui-linkmap.txt")).toBe(true)
            expect(pbx.contains("PBXShellScriptBuildPhase")).toBe(true)
            expect(pbx.contains("GenericUI Release Resource Prune")).toBe(true)

            val compiledResDir = File(tempDir, "compiled-ios").apply { mkdirs() }
            File(compiledResDir, "app/styles/theme.scss").apply { parentFile.mkdirs(); writeText("\$a: 1;") }
            File(compiledResDir, "app/bootstrap.min.css").apply { parentFile.mkdirs(); writeText("body{}") }
            File(compiledResDir, "app/icon.icns").apply { parentFile.mkdirs(); writeBytes(byteArrayOf(1)) }
            File(compiledResDir, "app/drawable/logo.png").apply { parentFile.mkdirs(); writeBytes(byteArrayOf(2)) }
            File(compiledResDir, "gui/main.css.map").apply { parentFile.mkdirs(); writeText("{}") }

            val outDir = File(tempDir, "iosApp")
            GenericUiGenerateIosAppTask.generateIosHostProject(
                outputDir = outDir,
                appName = "OptIos",
                appId = "com.example.optios",
                appVersion = "1.0.0",
                frameworkName = "OptIos",
                compiledBackendResourceDir = compiledResDir,
                pureUiKitHost = true
            )
            expect(File(outDir, "AppDelegate.swift").isFile).toBe(true)
            expect(File(outDir, "iOSApp.swift").exists()).toBe(false)
            expect(File(outDir, "ContentView.swift").exists()).toBe(false)
            val delegateSwift = File(outDir, "AppDelegate.swift").readText(StandardCharsets.UTF_8)
            expect(delegateSwift.contains("UIWindow")).toBe(true)
            expect(delegateSwift.contains("MainViewController()")).toBe(true)
            expect(delegateSwift.contains("import SwiftUI")).toBe(false)

            expect(File(outDir, "Resources/app/drawable/logo.png").isFile).toBe(true)
            expect(File(outDir, "Resources/app/styles/theme.scss").exists()).toBe(false)
            expect(File(outDir, "Resources/app/bootstrap.min.css").exists()).toBe(false)
            expect(File(outDir, "Resources/app/icon.icns").exists()).toBe(false)
            expect(File(outDir, "Resources/gui/main.css.map").exists()).toBe(false)
        } finally {
            tempDir.deleteRecursively()
        }
    }

    it("GenericUiPackageAndroidApkTask generates minimal R8 rules, aapt2 optimize flags, stripDebugData entry filtering, and icon/mipmap deduplication") {
        val tempDir = Files.createTempDirectory("genericui-apk-opt").toFile()
        try {
            val project = ProjectBuilder.builder().withProjectDir(tempDir).build()
            val task = project.tasks.register("pkgApkOptTest", GenericUiPackageAndroidApkTask::class.java).get()

            val usageFile = File(tempDir, "r8-usage.txt")
            val mappingFile = File(tempDir, "r8-mapping.txt")
            val aapt2Rules = File(tempDir, "aapt2-rules.pro").apply { writeText("-keep class com.example.AppActivity { <init>(); }\n") }
            val userRules = File(tempDir, "user.pro").apply { writeText("-keep class com.example.KeepDto { *; }\n") }
            val strippedRules = task.generateR8Rules(
                manifestClasses = listOf("com.example.AppActivity", "com.nexustools.genericui.android.GenericUiAndroidApplication"),
                aapt2RulesFile = aapt2Rules,
                serviceProviders = listOf("com.example.spi.DemoProvider"),
                stripDebugData = true,
                r8UsageOutFile = usageFile,
                r8MappingOutFile = mappingFile,
                userProguardFiles = listOf(userRules),
                rulesOutFile = File(tempDir, "rules-stripped.pro")
            ).readText(StandardCharsets.UTF_8)

            expect(strippedRules.contains("-allowaccessmodification")).toBe(true)
            expect(strippedRules.contains("-repackageclasses ''")).toBe(true)
            expect(strippedRules.contains("-printusage")).toBe(true)
            expect(strippedRules.contains("-printmapping")).toBe(true)
            expect(strippedRules.contains("kotlin.jvm.internal.Intrinsics")).toBe(true)
            expect(strippedRules.contains("native <methods>;")).toBe(true)
            expect(strippedRules.contains("extends android.view.View")).toBe(true)
            expect(strippedRules.contains("Parcelable\$Creator")).toBe(true)
            expect(strippedRules.contains("-keep class com.example.spi.DemoProvider")).toBe(true)
            expect(strippedRules.contains("-dontobfuscate")).toBe(false)
            expect(strippedRules.contains("-keep class com.nexustools.**")).toBe(false)
            expect(strippedRules.contains("SourceFile")).toBe(false)
            expect(strippedRules.contains("LocalVariableTable")).toBe(false)

            val devRules = task.generateR8Rules(
                manifestClasses = listOf("com.example.AppActivity"),
                aapt2RulesFile = null,
                serviceProviders = emptyList(),
                stripDebugData = false,
                r8UsageOutFile = usageFile,
                r8MappingOutFile = mappingFile,
                userProguardFiles = emptyList(),
                rulesOutFile = File(tempDir, "rules-dev.pro")
            ).readText(StandardCharsets.UTF_8)
            expect(devRules.contains("SourceFile")).toBe(true)
            expect(devRules.contains("LocalVariableTable")).toBe(true)

            val cfgFile = File(tempDir, "resources.cfg").apply { writeText("drawable/icon#no_collapse\n") }
            val cmd28 = task.buildAapt2OptimizeCommand(
                aapt2 = File(tempDir, "aapt2"),
                linkedApFile = File(tempDir, "linked.ap_"),
                optimizedApFile = File(tempDir, "opt.ap_"),
                minSdk = 28,
                locales = listOf("es"),
                targetDensities = listOf("xhdpi", "xxhdpi"),
                resourcesConfigFile = cfgFile
            )
            expect("--shorten-resource-paths" in cmd28).toBe(true)
            expect("--collapse-resource-names" in cmd28).toBe(true)
            expect("--deduplicate-entry-values" in cmd28).toBe(true)
            expect("--enable-compact-entries" in cmd28).toBe(true)
            expect("--enable-sparse-encoding" in cmd28).toBe(true)
            expect("-c" in cmd28).toBe(true)
            expect("es,en" in cmd28).toBe(true)
            expect("xhdpi,xxhdpi" in cmd28).toBe(true)

            val cmd24 = task.buildAapt2OptimizeCommand(
                aapt2 = File(tempDir, "aapt2"),
                linkedApFile = File(tempDir, "linked.ap_"),
                optimizedApFile = File(tempDir, "opt.ap_"),
                minSdk = 24,
                locales = emptyList(),
                targetDensities = emptyList(),
                resourcesConfigFile = null
            )
            expect("--enable-sparse-encoding" in cmd24).toBe(false)
            expect("en" in cmd24).toBe(true)

            expect(task.shouldSkipPackagingEntry("kotlin/kotlin.kotlin_builtins", stripDebugData = false)).toBe(false)
            expect(task.shouldSkipPackagingEntry("kotlin/kotlin.kotlin_builtins", stripDebugData = true)).toBe(true)
            expect(task.shouldSkipPackagingEntry("DebugProbesKt.bin", stripDebugData = true)).toBe(true)
            expect(task.shouldSkipPackagingEntry("META-INF/app.kotlin_module", stripDebugData = true)).toBe(true)
            expect(task.shouldSkipPackagingEntry("kotlin-tooling-metadata.json", stripDebugData = true)).toBe(true)

            val resDir = File(tempDir, "android-res").apply { mkdirs() }
            GenericUiAndroidLauncherIconGenerator.generate(
                projDir = tempDir,
                androidResDir = resDir,
                launcherConfig = GenericUiAndroidLauncherIconConfig(),
                fallbackSourceIconFile = null,
                minSdk = 26
            )
            expect(File(resDir, "mipmap-anydpi-v26/ic_launcher.xml").isFile).toBe(true)
            expect(File(resDir, "mipmap-hdpi/ic_launcher.png").exists()).toBe(false)
            expect(File(resDir, "mipmap-xxxhdpi/ic_launcher.png").exists()).toBe(false)

            val iconXml = File(resDir, "drawable/icon.xml")
            val appIconXml = File(resDir, "drawable/app_icon.xml")
            appIconXml.writeText(iconXml.readText(StandardCharsets.UTF_8), StandardCharsets.UTF_8)
            val deduped = GenericUiAndroidLauncherIconGenerator.deduplicateIconDrawables(resDir)
            expect(deduped).toBe(true)
            expect(iconXml.exists()).toBe(false)
            expect(appIconXml.isFile).toBe(true)
            expect(File(resDir, "drawable/ic_launcher_foreground.xml").readText(StandardCharsets.UTF_8).contains("@drawable/app_icon")).toBe(true)
        } finally {
            tempDir.deleteRecursively()
        }
    }
}
