package com.nexustools.genericui.plugin

import com.nexustools.knode.jest.dsl.JestSuite
import com.nexustools.knode.jest.dsl.JestSuiteNode
import com.nexustools.knode.jest.dsl.jestSuite
import org.gradle.api.GradleException
import org.gradle.testfixtures.ProjectBuilder
import java.io.File
import java.nio.charset.StandardCharsets
import java.nio.file.Files

@JestSuite
val silhouetteIconGradlePluginSuite: JestSuiteNode = jestSuite("SilhouetteIconGradlePluginTest") {

    val evenOddSilhouetteSvg = """
        <svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 512 512" width="512" height="512" fill="none">
          <path d="M 84 130 H 428 A 50 50 0 0 1 478 180 V 402 A 50 50 0 0 1 428 452 H 84 A 50 50 0 0 1 34 402 V 180 A 50 50 0 0 1 84 130 Z M 404 174 Q 256 164 108 174 A 26 26 0 0 0 82 200 Q 72 291 82 382 A 26 26 0 0 0 108 408 Q 256 418 404 408 A 26 26 0 0 0 430 382 Q 440 291 430 200 A 26 26 0 0 0 404 174 Z" fill="#000000" fill-rule="evenodd"/>
          <path d="M 136 292 A 64 64 0 0 1 200 356" fill="none" stroke="#000000" stroke-width="24" stroke-linecap="round"/>
        </svg>
    """.trimIndent()

    val fullColorAppSvg = """
        <svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 24 24" width="24" height="24">
          <rect x="2" y="2" width="20" height="20" rx="4" fill="#FF7E96"/>
        </svg>
    """.trimIndent()

    it("resolves silhouetteIcon across all DSL placements and variant specificity chains", timeoutMs = 45_000L) {
        val ext = GenericUiExtension()

        ext.common.silhouetteIcon("common.svg")
        expect(GenericUiVariantResolver.resolveEffectiveSilhouetteIconPath(ext, GenericUiVariantScope.MACOS)).toEqual("common.svg")
        expect(GenericUiVariantResolver.resolveEffectiveSilhouetteIconPath(ext, GenericUiVariantScope.ANDROID)).toEqual("common.svg")

        ext.windowConfig.silhouetteIcon = "window.svg"
        expect(GenericUiVariantResolver.resolveEffectiveSilhouetteIconPath(ext, GenericUiVariantScope.MACOS)).toEqual("window.svg")

        ext.resources.silhouetteIcon("resources.svg")
        expect(GenericUiVariantResolver.resolveEffectiveSilhouetteIconPath(ext, GenericUiVariantScope.MACOS)).toEqual("resources.svg")

        ext.application.desktop.silhouetteIcon = "desktop.svg"
        expect(GenericUiVariantResolver.resolveEffectiveSilhouetteIconPath(ext, GenericUiVariantScope.MACOS)).toEqual("desktop.svg")

        ext.application.silhouetteIcon("app.svg")
        expect(GenericUiVariantResolver.resolveEffectiveSilhouetteIconPath(ext, GenericUiVariantScope.MACOS)).toEqual("app.svg")

        ext.silhouetteIcon = "ext.svg"
        expect(GenericUiVariantResolver.resolveEffectiveSilhouetteIconPath(ext, GenericUiVariantScope.ANDROID)).toEqual("ext.svg")

        ext.icons(silhouette = "icons_helper.svg")
        expect(GenericUiVariantResolver.resolveEffectiveSilhouetteIconPath(ext, GenericUiVariantScope.MACOS)).toEqual("icons_helper.svg")

        ext.appleCommon.silhouetteIcon("apple_common.svg")
        ext.mobileCommon.silhouetteIcon("mobile_common.svg")
        expect(GenericUiVariantResolver.resolveEffectiveSilhouetteIconPath(ext, GenericUiVariantScope.MACOS)).toEqual("apple_common.svg")
        expect(GenericUiVariantResolver.resolveEffectiveSilhouetteIconPath(ext, GenericUiVariantScope.ANDROID)).toEqual("mobile_common.svg")

        ext.macos.silhouetteIcon("macos_only.svg")
        ext.android.window.silhouetteIcon = "android_window.svg"
        val resolvedMac = GenericUiVariantResolver.resolve(ext, GenericUiVariantScope.MACOS)
        val resolvedAndroid = GenericUiVariantResolver.resolve(ext, GenericUiVariantScope.ANDROID)
        expect(resolvedMac.silhouetteIconPath).toEqual("macos_only.svg")
        expect(resolvedAndroid.silhouetteIconPath).toEqual("android_window.svg")
    }

    it("wires silhouetteIcon to macOS tray Mach-O C table, Swing resources, desktop staging, and serviceWorker options respecting explicit overrides", timeoutMs = 60_000L) {
        val tempRoot = Files.createTempDirectory("genericui-silhouette-tray").toFile()
        try {
            val project = ProjectBuilder.builder().withProjectDir(tempRoot).withName("traySilApp").build()
            project.group = "com.example.tray"
            project.version = "1.0.0"
            project.pluginManager.apply("com.nexustools.genericui")

            val resDir = File(tempRoot, "src/commonMain/resources").apply { mkdirs() }
            File(resDir, "icon.svg").writeText(fullColorAppSvg)
            File(resDir, "icon-silhouette.svg").writeText(evenOddSilhouetteSvg)
            File(resDir, "explicit-macos-tray.svg").writeText(evenOddSilhouetteSvg)

            val ext = project.extensions.getByType(GenericUiExtension::class.java)
            ext.application {
                icon = "src/commonMain/resources/icon.svg"
                silhouetteIcon = "src/commonMain/resources/icon-silhouette.svg"
            }
            ext.extensions {
                serviceWorker {
                    autostart = true
                }
            }

            // 1. Default wiring picks up silhouetteIcon when macosTrayIcon is unset
            expect(GenericUiGradlePlugin.resolveEffectiveMacosTrayIconPathStatic(ext))
                .toEqual("src/commonMain/resources/icon-silhouette.svg")
            val autoOpts = GenericUiGradlePlugin.buildPluginExtensionOptionsStatic(ext)
            expect(autoOpts["serviceWorker.macosTrayIcon"]).toEqual("src/commonMain/resources/icon-silhouette.svg")

            // 2. Compile resources + stage desktop resources emit macos_tray_icon_svg & macos_tray_icon_png
            val resTask = project.tasks.getByName("compileGenericUiResources") as GenericUiResourceCompilerTask
            expect(resTask.macosTrayIconPath.get()).toEqual("src/commonMain/resources/icon-silhouette.svg")
            resTask.compileResources()

            val backendOut = resTask.backendOutputDirectory.get().asFile
            val macC = File(backendOut, "macos/genericui_app_resources.c").readText(StandardCharsets.UTF_8)
            expect(macC.contains("\"macos_tray_icon_svg\"")).toBe(true)
            expect(macC.contains("\"macos_tray_icon_png\"")).toBe(true)
            expect(File(backendOut, "web/macos_tray_icon.svg").isFile).toBe(true)
            expect(File(backendOut, "web/macos_tray_icon.png").isFile).toBe(true)

            val desktopTask = project.tasks.getByName("prepareGenericUiDesktopResources") as GenericUiDesktopResourceTask
            desktopTask.embedWindowsResources.set(false)
            expect(desktopTask.macosTrayIconPath.get()).toEqual("src/commonMain/resources/icon-silhouette.svg")
            desktopTask.generateDesktopResources()

            val desktopOut = desktopTask.outputDirectory.get().asFile
            expect(File(desktopOut, "macos/macos_tray_icon.svg").isFile).toBe(true)
            expect(File(desktopOut, "macos/macos_tray_icon.png").isFile).toBe(true)

            // 3. desktop.macosTrayIcon overrides silhouetteIcon
            ext.application.desktop.macosTrayIcon = "src/commonMain/resources/explicit-macos-tray.svg"
            expect(GenericUiGradlePlugin.resolveEffectiveMacosTrayIconPathStatic(ext))
                .toEqual("src/commonMain/resources/explicit-macos-tray.svg")
            val desktopOverrideOpts = GenericUiGradlePlugin.buildPluginExtensionOptionsStatic(ext)
            expect(desktopOverrideOpts["serviceWorker.macosTrayIcon"])
                .toEqual("src/commonMain/resources/explicit-macos-tray.svg")

            // 4. Explicit serviceWorker.macosTrayIcon wins over both desktop.macosTrayIcon & silhouetteIcon
            ext.extensions.serviceWorker {
                macosTrayIcon = "custom/sw-tray.svg"
            }
            expect(GenericUiGradlePlugin.resolveEffectiveMacosTrayIconPathStatic(ext))
                .toEqual("custom/sw-tray.svg")
            val swOverrideOpts = GenericUiGradlePlugin.buildPluginExtensionOptionsStatic(ext)
            expect(swOverrideOpts["serviceWorker.macosTrayIcon"]).toEqual("custom/sw-tray.svg")
        } finally {
            tempRoot.deleteRecursively()
        }
    }

    it("auto-enables Android monochrome from silhouetteIcon or monochromeSource with proper safe-zone inset, fails on missing silhouette, and survives resource pruning", timeoutMs = 60_000L) {
        val tempRoot = Files.createTempDirectory("genericui-android-silhouette").toFile()
        try {
            val resDir = File(tempRoot, "src/commonMain/resources").apply { mkdirs() }
            File(resDir, "icon.svg").writeText(fullColorAppSvg)
            File(resDir, "icon-silhouette.svg").writeText(evenOddSilhouetteSvg)
            File(resDir, "explicit-mono.svg").writeText(
                """
                <svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 108 108" width="108" height="108">
                  <path d="M 30 30 H 78 V 78 H 30 Z" fill="#123456"/>
                </svg>
                """.trimIndent()
            )

            // 1. Direct config: assigning monochromeSource auto-enables monochrome even if previously false
            val launcherCfg = GenericUiAndroidLauncherIconConfig().apply {
                monochrome = false
                monochromeSource = "src/commonMain/resources/explicit-mono.svg"
            }
            expect(launcherCfg.monochrome).toBe(true)

            // 2. Shared application.icon + silhouetteIcon without explicit foregroundInsetPercent -> defaults to 27% safe-zone inset (scale 0.46)
            val projSharedSil = ProjectBuilder.builder().withProjectDir(tempRoot).withName("androidSharedSilApp").build()
            projSharedSil.group = "com.example.sharedandroidsil"
            projSharedSil.pluginManager.apply("com.nexustools.genericui")
            val extSharedSil = projSharedSil.extensions.getByType(GenericUiExtension::class.java)
            extSharedSil.application {
                icon = "src/commonMain/resources/icon.svg"
                silhouetteIcon = "src/commonMain/resources/icon-silhouette.svg"
            }
            val resTaskSharedSil = projSharedSil.tasks.getByName("compileGenericUiResources") as GenericUiResourceCompilerTask
            expect(resTaskSharedSil.androidIconExplicitlyProvided.get()).toBe(false)
            resTaskSharedSil.compileResources()
            val sharedAndroidResDir = File(resTaskSharedSil.backendOutputDirectory.get().asFile, "android/res")
            expect(
                File(sharedAndroidResDir, "drawable/ic_launcher_foreground.xml").readText(StandardCharsets.UTF_8)
                    .contains("android:inset=\"27%\"")
            ).toBe(true)
            val sharedMonoXml = File(sharedAndroidResDir, "drawable/ic_launcher_monochrome.xml").readText(StandardCharsets.UTF_8)
            // 27% shared safe-zone inset -> scale = 1 - 0.54 = 0.46 inside centered <group>
            expect(sharedMonoXml.contains("android:scaleX=\"0.46\"")).toBe(true)
            expect(sharedMonoXml.contains("android:scaleY=\"0.46\"")).toBe(true)

            // 3. Plugin build where android.launcherIcon.monochrome = false, but silhouetteIcon is set + explicit foregroundInsetPercent = 16 -> monochrome auto-enabled with 16% inset
            val projSilhouette = ProjectBuilder.builder().withProjectDir(tempRoot).withName("androidSilApp").build()
            projSilhouette.group = "com.example.androidsil"
            projSilhouette.pluginManager.apply("com.nexustools.genericui")
            val extSil = projSilhouette.extensions.getByType(GenericUiExtension::class.java)
            extSil.application {
                icon = "src/commonMain/resources/icon.svg"
                silhouetteIcon = "src/commonMain/resources/icon-silhouette.svg"
            }
            extSil.android {
                launcherIcon {
                    monochrome = false
                    foregroundInsetPercent = 16
                }
            }

            val resTaskSil = projSilhouette.tasks.getByName("compileGenericUiResources") as GenericUiResourceCompilerTask
            expect(resTaskSil.silhouetteIconPath.get()).toEqual("src/commonMain/resources/icon-silhouette.svg")
            expect(
                GenericUiAndroidLauncherIconConfig.fromSerializedString(resTaskSil.androidLauncherIconConfig.get()).monochrome
            ).toBe(true)
            resTaskSil.compileResources()

            val androidResDir = File(resTaskSil.backendOutputDirectory.get().asFile, "android/res")
            val adaptiveXml = File(androidResDir, "mipmap-anydpi-v26/ic_launcher.xml").readText(StandardCharsets.UTF_8)
            expect(adaptiveXml.contains("<monochrome android:drawable=\"@drawable/ic_launcher_monochrome\"")).toBe(true)

            val monoXml = File(androidResDir, "drawable/ic_launcher_monochrome.xml").readText(StandardCharsets.UTF_8)
            expect(monoXml.contains("android:fillType=\"evenOdd\"")).toBe(true)
            expect(monoXml.contains("android:fillColor=\"#FFFFFFFF\"")).toBe(true)
            expect(monoXml.contains("android:strokeColor=\"#FFFFFFFF\"")).toBe(true)
            // 16% inset -> scale = 1 - 0.32 = 0.68 inside centered <group>
            expect(monoXml.contains("android:scaleX=\"0.68\"")).toBe(true)
            expect(monoXml.contains("android:scaleY=\"0.68\"")).toBe(true)

            // 3. Explicit monochromeSource overrides silhouetteIcon with 0% inset and auto-enables monochrome
            extSil.android.launcherIcon {
                monochromeSource = "src/commonMain/resources/explicit-mono.svg"
            }
            resTaskSil.compileResources()
            val explicitMonoXml = File(androidResDir, "drawable/ic_launcher_monochrome.xml").readText(StandardCharsets.UTF_8)
            expect(explicitMonoXml.contains("android:fillColor=\"#FFFFFFFF\"")).toBe(true)
            expect(explicitMonoXml.contains("android:scaleX=")).toBe(false)

            // 4. GenericUiAndroidResourcePruner preserves drawable/ic_launcher_monochrome reachable from AndroidManifest -> ic_launcher.xml
            val prunerStage = Files.createTempDirectory("genericui-prune-sil").toFile()
            try {
                val manifest = File(prunerStage, "AndroidManifest.xml").apply {
                    writeText("""<manifest package="com.example.androidsil"><application android:icon="@mipmap/ic_launcher"/></manifest>""")
                }
                val copiedRes = File(prunerStage, "res")
                androidResDir.copyRecursively(copiedRes, overwrite = true)
                File(copiedRes, "drawable/unused_extra.png").writeBytes(ByteArray(32) { 1 })

                val refs = GenericUiAndroidResourcePruner.scanClasspathResourceReferences(
                    classpathInputs = emptyList(),
                    manifestFile = manifest,
                    stagedAppResDir = copiedRes
                )
                expect("drawable/ic_launcher_monochrome" in refs).toBe(true)

                GenericUiAndroidResourcePruner.pruneUnreferencedAssets(
                    stagedAppResDir = copiedRes,
                    assetRoots = emptyList(),
                    referencedKeys = refs,
                    deadUsageEntries = emptySet(),
                    keepPatterns = emptyList(),
                    reportFile = File(prunerStage, "usage.txt")
                )
                expect(File(copiedRes, "drawable/ic_launcher_monochrome.xml").isFile).toBe(true)
                expect(File(copiedRes, "drawable/unused_extra.png").exists()).toBe(false)
            } finally {
                prunerStage.deleteRecursively()
            }

            // 5. Missing silhouetteIcon file fails fast with GradleException
            val missingExtProj = ProjectBuilder.builder().withProjectDir(tempRoot).withName("missingSilApp").build()
            missingExtProj.group = "com.example.missing"
            missingExtProj.pluginManager.apply("com.nexustools.genericui")
            val missingExt = missingExtProj.extensions.getByType(GenericUiExtension::class.java)
            missingExt.application.silhouetteIcon = "src/commonMain/resources/does-not-exist.svg"
            val missingTask = missingExtProj.tasks.getByName("compileGenericUiResources") as GenericUiResourceCompilerTask
            var threwMissing = false
            try {
                missingTask.compileResources()
            } catch (_: GradleException) {
                threwMissing = true
            }
            expect(threwMissing).toBe(true)
        } finally {
            tempRoot.deleteRecursively()
        }
    }
}
