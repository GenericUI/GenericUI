package com.nexustools.genericui.plugin

import org.gradle.testfixtures.ProjectBuilder
import java.awt.Color
import java.awt.image.BufferedImage
import java.io.ByteArrayInputStream
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import javax.imageio.ImageIO
import com.nexustools.knode.jest.dsl.JestSuite
import com.nexustools.knode.jest.dsl.JestSuiteNode
import com.nexustools.knode.jest.dsl.jestSuite

private fun writeSolidRgbaPng(file: File, size: Int, color: Color) {
    file.parentFile?.mkdirs()
    val img = BufferedImage(size, size, BufferedImage.TYPE_INT_ARGB)
    val g = img.createGraphics()
    g.color = color
    g.fillRect(0, 0, size, size)
    g.dispose()
    ImageIO.write(img, "PNG", file)
}
private fun decodeLargestPngChunkFromIcns(icnsFile: File): BufferedImage? {
    val bytes = icnsFile.readBytes()
    if (bytes.size < 16) return null
    var offset = 8
    var best: BufferedImage? = null
    var bestArea = -1
    while (offset + 8 <= bytes.size) {
        val chunkLen = ByteBuffer.wrap(bytes, offset + 4, 4).order(ByteOrder.BIG_ENDIAN).int
        if (chunkLen < 8 || offset + chunkLen > bytes.size) break
        val payload = bytes.copyOfRange(offset + 8, offset + chunkLen)
        if (payload.size >= 8 && payload[0] == 0x89.toByte() && payload[1] == 0x50.toByte()) {
            val img = ImageIO.read(ByteArrayInputStream(payload))
            if (img != null && img.width * img.height > bestArea) {
                best = img
                bestArea = img.width * img.height
            }
        }
        offset += chunkLen
    }
    return best
}

@JestSuite
val wave4PluginFeaturesSuite: JestSuiteNode = jestSuite("Wave4PluginFeaturesTest") {

    it("categorized extension coordinates support gamepad engine engine2d and engine3d with dsl and transitive providers", timeoutMs = 30_000L) {

        val project = ProjectBuilder.builder().build()
        project.pluginManager.apply("com.nexustools.genericui")
        val ext = project.extensions.getByType(GenericUiExtension::class.java)

        ext.extensions {
            gamepad()
        }
        expect(ext.extensions.gamepadEnabled).toBe(true)
        expect(ext.extensions.enabledExtensionModulePaths()).toEqual(listOf(":extensions:game:gamepad"))

        ext.extensions {
            engine()
        }
        expect(ext.extensions.engineEnabled).toBe(true)
        expect(ext.extensions.gamepadEnabled).toBe(true)
        expect(ext.extensions.enabledExtensionModulePaths()).toEqual(listOf(":extensions:game:gamepad", ":extensions:game:engine"))

        ext.extensions {
            engine2d()
            dsl()
        }
        val engine2dModules = ext.extensions.enabledExtensionModulePaths()
        expect(":extensions:game:engine2d" in engine2dModules).toBe(true)
        expect(":extensions:game:engine" in engine2dModules).toBe(true)
        expect(":extensions:game:gamepad" in engine2dModules).toBe(true)
        expect(":extensions:physics:box2d" in engine2dModules).toBe(true)
        expect(":extensions:graphics:canvas2d" in engine2dModules).toBe(true)
        expect(":extensions:graphics:imageprocessing" in engine2dModules).toBe(true)
        expect(":extensions:graphics:gpu" in engine2dModules).toBe(true)
        expect(":extensions:ui:overlay" in engine2dModules).toBe(false)
        expect(":extensions:ui:dsl" in engine2dModules).toBe(true)
        expect(":extensions:game:engine2d:dsl" in engine2dModules).toBe(true)
        expect(":extensions:game:engine:dsl" in engine2dModules).toBe(true)
        expect(":extensions:game:gamepad:dsl" in engine2dModules).toBe(false)

        val macProviders = ext.extensions.providerInstallerCallsForBackend(GenericUiVariantScope.MACOS)
        expect("com.nexustools.genericui.ext.gpu.desktop.DesktopGpuProvider.install()" in macProviders).toBe(true)
        expect("com.nexustools.genericui.ext.imageprocessing.context2d.SystemGpuImageBuffer.installFactory()" in macProviders).toBe(true)
        expect("com.nexustools.genericui.ext.canvas2d.desktop.DesktopCanvas2DProvider.install()" in macProviders).toBe(true)

        val project3d = ProjectBuilder.builder().build()
        project3d.pluginManager.apply("com.nexustools.genericui")
        val ext3d = project3d.extensions.getByType(GenericUiExtension::class.java)
        ext3d.extensions {
            engine3d()
            dsl()
        }
        val modules3d = ext3d.extensions.enabledExtensionModulePaths()
        expect(":extensions:game:engine3d" in modules3d).toBe(true)
        expect(":extensions:graphics:threejs" in modules3d).toBe(true)
        expect(":extensions:physics:box3d" in modules3d).toBe(true)
        expect(":extensions:graphics:canvas3d" in modules3d).toBe(true)
        expect(":extensions:game:engine3d:dsl" in modules3d).toBe(true)

        val ipadosProviders = ext3d.extensions.providerInstallerCallsForBackend(GenericUiVariantScope.IPADOS)
        expect("com.nexustools.genericui.ext.gpu.mobile.MobileGpuProvider.install()" in ipadosProviders).toBe(true)
        expect("com.nexustools.genericui.ext.canvas3d.mobile.MobileCanvas3DProvider.install()" in ipadosProviders).toBe(true)

        val overlayMediaCfg = GenericUiExtensionsConfig().apply {
            media(true)
            overlay(true)
        }
        expect(":extensions:media:media:overlay" in overlayMediaCfg.enabledExtensionModulePaths()).toBe(true)
        val daemonRemoteCfg = GenericUiExtensionsConfig().apply {
            daemonGui(true)
            remote(true)
        }
        expect(":extensions:system:daemongui:remote" in daemonRemoteCfg.enabledExtensionModulePaths()).toBe(true)

        val registry = com.nexustools.genericui.plugin.spi.GenericUiExtensionContributorRegistry
        for (extPath in listOf(
            ":extensions:ui:webview",
            ":extensions:ui:pip",
            ":extensions:ui:remote",
            ":extensions:graphics:svg:remote",
            ":extensions:graphics:canvas2d:remote",
            ":extensions:graphics:canvas3d:remote",
            ":extensions:media:media:remote",
            ":extensions:system:daemongui",
            ":extensions:data:schema",
            ":extensions:data:schema:dsl",
            ":extensions:system:serviceworker",
            ":extensions:graphics:svg",
            ":extensions:graphics:svg:dsl",
            ":extensions:graphics:svg:alien",
            ":extensions:graphics:gpuprocess",
            ":extensions:ui:webviewdevtools",
            ":extensions:ui:wysiwyg",
            ":extensions:ui:wysiwyg:dsl",
            ":extensions:system:notifications",
            ":extensions:system:notifications:webview",
            ":extensions:system:servicenotifications",
            ":extensions:graphics:svg:webview",
            ":extensions:graphics:canvas3d:webview",
            ":extensions:media:media:webview",
            ":extensions:ui:webview:websockets",
            ":extensions:game:gamepad:webview",
            ":extensions:media:text2speech:webview",
            ":extensions:system:serviceworker:webview",
            ":extensions:system:pushnotifications:webview",
            ":extensions:ui:webview:location",
            ":extensions:ui:webview:bluetooth",
            ":extensions:ui:webview:usb",
            ":extensions:media:capture",
            ":extensions:media:capture:webview",
            ":extensions:media:speech2text",
            ":extensions:media:speech2text:webview",
            ":extensions:ui:webview:webrtc",
            ":extensions:graphics:xr",
            ":extensions:graphics:xr:webview",
            ":extensions:ui:webview:webauthn",
            ":extensions:system:payments",
            ":extensions:system:payments:webview"
        )) {
            expect(registry.descriptorFor(extPath)).toBeNotNull()
        }
        expect(registry.descriptorFor(":extensions:ui:pip:dsl")).toBeNull()
        expect(registry.descriptorFor(":extensions:system:ipc")).toBeNull()
        expect(registry.descriptorFor(":extensions:network:webrtc")).toBeNull()
        expect(registry.descriptorFor(":extensions:device:location")).toBeNull()
        expect(registry.descriptorFor(":extensions:device:bluetooth")).toBeNull()
        expect(registry.descriptorFor(":extensions:device:usb")).toBeNull()
        expect(registry.descriptorFor(":extensions:system:webauthn")).toBeNull()
        expect(registry.descriptorFor(":extensions:system:serviceworker:dsl")).toBeNull()
        for (coreMod in listOf(":curses", ":system", ":jvm", ":apple", ":tests")) {
            expect(coreMod in GenericUiGradlePlugin.CORE_MODULE_PATHS).toBe(true)
        }
        val emittableDescriptorCount = registry.allDescriptors().count { it.emitModuleDependency }
        expect(emittableDescriptorCount + GenericUiGradlePlugin.CORE_MODULE_PATHS.size).toEqual(91)

    }


    it("webview desktop worker replaces legacy c stub bundle task cleanly", timeoutMs = 30_000L) {

        val project = ProjectBuilder.builder().withName("webview-consumer").build()
        project.pluginManager.apply("com.nexustools.genericui")
        val ext = project.extensions.getByType(GenericUiExtension::class.java)
        ext.extensions {
            webView()
        }

        expect(project.tasks.findByName("bundleGenericUiWebViewProcess")).toBeNull()
        expect(project.tasks.findByName("generateGenericUiBinaryCodecs")).toBeNotNull()

    }


    it("ipados backend generates UIDeviceFamily 2 Xcode project shared apple jvm modules and dual ios ipados frameworks", timeoutMs = 30_000L) {

        val project = ProjectBuilder.builder().withName("tablet-suite").build()
        project.group = "com.example.tablet"
        project.version = "2.1.0"

        val srcDir = File(project.projectDir, "src/commonMain/kotlin/com/example/tablet").apply { mkdirs() }
        File(srcDir, "MainFragment.kt").writeText(
            """
            package com.example.tablet
            import com.nexustools.genericui.component.fragment.Fragment
            import com.nexustools.genericui.component.fragment.MainAppFragment
            import com.nexustools.genericui.enums.system.AppTarget

            @MainAppFragment(targets = [AppTarget.COMMON])
            class MainTabletFragment : Fragment()
            """.trimIndent()
        )

        project.pluginManager.apply("com.nexustools.genericui")
        val ext = project.extensions.getByType(GenericUiExtension::class.java)
        ext.backends {
            ios(true)
            ipados(true)
        }

        expect(ext.backends.requiresAppleModule).toBe(true)
        expect(ext.backends.requiresMobileModule).toBe(true)
        expect(":apple" in ext.backends.enabledBackendModulePaths()).toBe(true)
        expect(":mobile" in ext.backends.enabledBackendModulePaths()).toBe(true)
        expect(":system" in ext.backends.enabledBackendModulePaths()).toBe(true)

        val kmp = project.extensions.getByType(org.jetbrains.kotlin.gradle.dsl.KotlinMultiplatformExtension::class.java)
        val ss = kmp.sourceSets
        expect("appleCommon" in ss.names).toBe(true)
        expect("appleMain" in ss.names).toBe(true)
        expect("iosCommon" in ss.names).toBe(true)
        expect("iosMain" in ss.names).toBe(true)
        expect("ipadosMain" in ss.names).toBe(true)
        expect("ipadosTest" in ss.names).toBe(true)

        expect(project.tasks.findByName("developmentIos")).toBeNotNull()
        expect(project.tasks.findByName("developmentIpados")).toBeNotNull()
        expect(project.tasks.findByName("productionIpados")).toBeNotNull()
        expect(project.tasks.findByName("jestElectricRunnerIpados")).toBeNotNull()
        expect(project.tasks.findByName("jestElectricRunnerIpadosSimulatorArm64")).toBeNotNull()
        expect(project.tasks.findByName("testIpados")).toBeNull()

        for (targetName in listOf("iosArm64", "iosSimulatorArm64")) {
            val nativeTarget = kmp.targets.getByName(targetName)
            val binaries = nativeTarget.javaClass.getMethod("getBinaries").invoke(nativeTarget) as Collection<*>
            val binaryNames = binaries.mapNotNull { it?.javaClass?.getMethod("getName")?.invoke(it) as? String }
            expect("debugFramework" in binaryNames).toBe(true)
            expect("ipadosDebugFramework" in binaryNames).toBe(true)
            expect("ipadosReleaseFramework" in binaryNames).toBe(true)
        }

        val iosAppTask = project.tasks.getByName("generateGenericUiIosApp") as GenericUiGenerateIosAppTask
        iosAppTask.generateIosApp()
        val iosOutDir = iosAppTask.outputDirectory.get().asFile
        expect(File(iosOutDir, "Info.plist").readText().contains("<integer>1</integer>")).toBe(true)
        expect(File(iosOutDir, "project.yml").readText().contains("TARGETED_DEVICE_FAMILY: \"1\"")).toBe(true)
        expect(File(iosOutDir, "iosApp.xcodeproj/project.pbxproj").readText().contains("TARGETED_DEVICE_FAMILY = \"1\";")).toBe(true)

        val ipadosAppTask = project.tasks.getByName("generateGenericUiIpadosApp") as GenericUiGenerateIosAppTask
        ipadosAppTask.generateIosApp()
        val ipadosOutDir = ipadosAppTask.outputDirectory.get().asFile
        val ipadosPlist = File(ipadosOutDir, "Info.plist").readText()
        val ipadosYml = File(ipadosOutDir, "project.yml").readText()
        val ipadosPbxproj = File(ipadosOutDir, "ipadosApp.xcodeproj/project.pbxproj").readText()
        expect(ipadosPlist.contains("<key>UIDeviceFamily</key>")).toBe(true)
        expect(ipadosPlist.contains("<integer>2</integer>")).toBe(true)
        expect(ipadosPlist.contains("<integer>1</integer>")).toBe(false)
        expect(ipadosYml.contains("TARGETED_DEVICE_FAMILY: \"2\"")).toBe(true)
        expect(ipadosYml.contains("ipadosDebugFramework")).toBe(true)
        expect(ipadosPbxproj.contains("TARGETED_DEVICE_FAMILY = \"2\";")).toBe(true)
        expect(ipadosPbxproj.contains("ipadosDebugFramework")).toBe(true)

    }


    it("window alwaysOnTop and client viewport aspectRatio validate and emit into generated descriptors", timeoutMs = 30_000L) {

        val project = ProjectBuilder.builder().withName("pip-window").build()
        project.group = "com.example.pip"
        project.version = "1.0.0"
        project.pluginManager.apply("com.nexustools.genericui")

        val ext = project.extensions.getByType(GenericUiExtension::class.java)
        ext.application {
            appId = "com.example.pip"
        }
        ext.backends {
            windows()
            macos()
            android()
            ipados()
        }
        ext.window {
            alwaysOnTop = true
            aspectRatio(16, 9)
        }
        ext.macos {
            window {
                alwaysOnTop = false
                aspectRatio(4, 3)
            }
        }

        var caughtFailure1: Throwable? = null
        try {
            ext.windows {
                window {
                    aspectRatio(0, 9)
                }
            }
        } catch (t: Throwable) {
            caughtFailure1 = t
        }
        expect(caughtFailure1 is IllegalArgumentException).toBe(true)
        var caughtFailure2: Throwable? = null
        try {
            ext.windows {
                window {
                    aspectRatio(16, -9)
                }
            }
        } catch (t: Throwable) {
            caughtFailure2 = t
        }
        expect(caughtFailure2 is IllegalArgumentException).toBe(true)

        val winResolved = GenericUiVariantResolver.resolve(ext, GenericUiVariantScope.WINDOWS)
        expect(winResolved.windowAlwaysOnTop).toBe(true)
        expect(winResolved.windowAspectRatio).toEqual(16.0 / 9.0)

        val macResolved = GenericUiVariantResolver.resolve(ext, GenericUiVariantScope.MACOS)
        expect(macResolved.windowAlwaysOnTop).toBe(false)
        expect(macResolved.windowAspectRatio).toEqual(4.0 / 3.0)

        val srcDir = File(project.projectDir, "src/commonMain/kotlin/com/example/pip").apply { mkdirs() }
        File(srcDir, "PipFragment.kt").writeText(
            """
            package com.example.pip
            import com.nexustools.genericui.component.fragment.Fragment
            import com.nexustools.genericui.component.fragment.MainAppFragment
            import com.nexustools.genericui.enums.system.AppTarget

            @MainAppFragment(targets = [AppTarget.COMMON])
            class PipMainFragment : Fragment()
            """.trimIndent()
        )

        val launchersTask = project.tasks.getByName("generateGenericUiLaunchers") as GenericUiGenerateLaunchersTask
        launchersTask.generateLaunchers()
        val launchersRoot = launchersTask.outputDirectory.get().asFile

        val winDesc = File(launchersRoot, "windows/kotlin/com/example/pip/generated/GeneratedWindowsAppDescriptor.kt").readText()
        expect(winDesc.contains("windowAlwaysOnTop = true")).toBe(true)
        expect(winDesc.contains("windowAspectRatio = ${16.0 / 9.0}")).toBe(true)

        val macDesc = File(launchersRoot, "macos/kotlin/com/example/pip/generated/GeneratedMacosAppDescriptor.kt").readText()
        expect(macDesc.contains("windowAlwaysOnTop = false")).toBe(true)
        expect(macDesc.contains("windowAspectRatio = ${4.0 / 3.0}")).toBe(true)

        val ipadDesc = File(launchersRoot, "ipados/kotlin/com/example/pip/generated/GeneratedIpadosAppDescriptor.kt").readText()
        expect(ipadDesc.contains("windowAlwaysOnTop = true")).toBe(true)
        expect(ipadDesc.contains("windowAspectRatio = ${16.0 / 9.0}")).toBe(true)

        val androidActTask = project.tasks.getByName("generateGenericUiAndroidActivities") as GenericUiGenerateAndroidActivitiesTask
        androidActTask.generate()
        val androidApp = File(androidActTask.outputDirectory.get().asFile, "com/example/pip/GeneratedAndroidApplication.kt").readText()
        expect(androidApp.contains("windowAlwaysOnTop = true")).toBe(true)
        expect(androidApp.contains("windowAspectRatio = ${16.0 / 9.0}")).toBe(true)

    }


    it("apple icon precedence and Chrome white squircle auto wrapping produce expected descriptor flag and output pixels", timeoutMs = 30_000L) {

        // Case 1: Only generic icon configured -> auto-wrapped Chrome-style white squircle (macOS) & opaque white tile (iOS/iPadOS)
        val projectGeneric = ProjectBuilder.builder().withName("generic-icon-app").build()
        projectGeneric.group = "com.example.icons"
        projectGeneric.version = "1.0.0"
        projectGeneric.pluginManager.apply("com.nexustools.genericui")

        val brandPng = File(projectGeneric.projectDir, "brand.png")
        writeSolidRgbaPng(brandPng, size = 256, color = Color(220, 35, 50, 255))

        val srcDirGeneric = File(projectGeneric.projectDir, "src/commonMain/kotlin/com/example/icons").apply { mkdirs() }
        File(srcDirGeneric, "Main.kt").writeText(
            """
            package com.example.icons
            import com.nexustools.genericui.component.fragment.Fragment
            import com.nexustools.genericui.component.fragment.MainAppFragment
            import com.nexustools.genericui.enums.system.AppTarget

            @MainAppFragment(targets = [AppTarget.COMMON])
            class IconMainFragment : Fragment()
            """.trimIndent()
        )

        val extGeneric = projectGeneric.extensions.getByType(GenericUiExtension::class.java)
        extGeneric.backends {
            macos()
            ios()
            ipados()
        }
        extGeneric.application {
            icon("brand.png")
        }

        val resolvedMacGeneric = GenericUiVariantResolver.resolve(extGeneric, GenericUiVariantScope.MACOS)
        val resolvedIosGeneric = GenericUiVariantResolver.resolve(extGeneric, GenericUiVariantScope.IOS)
        val resolvedIpadGeneric = GenericUiVariantResolver.resolve(extGeneric, GenericUiVariantScope.IPADOS)
        expect(resolvedMacGeneric.appleIconExplicitlyProvided).toBe(false)
        expect(resolvedIosGeneric.appleIconExplicitlyProvided).toBe(false)
        expect(resolvedIpadGeneric.appleIconExplicitlyProvided).toBe(false)
        expect(resolvedMacGeneric.iconPath).toEqual("brand.png")

        val launchersGeneric = projectGeneric.tasks.getByName("generateGenericUiLaunchers") as GenericUiGenerateLaunchersTask
        launchersGeneric.generateLaunchers()
        val macDescText = File(
            launchersGeneric.outputDirectory.get().asFile,
            "macos/kotlin/com/example/icons/generated/GeneratedMacosAppDescriptor.kt"
        ).readText()
        expect(macDescText.contains("appleIconExplicitlyProvided = false")).toBe(true)

        val desktopResTask = projectGeneric.tasks.getByName("prepareGenericUiDesktopResources") as GenericUiDesktopResourceTask
        desktopResTask.generateDesktopResources()
        val macIcnsFile = File(desktopResTask.outputDirectory.get().asFile, "macos/icon.icns")
        expect(macIcnsFile.isFile).toBe(true)
        val macIcnsLargestPng = decodeLargestPngChunkFromIcns(macIcnsFile)
        expect(macIcnsLargestPng).toBeNotNull(); if (macIcnsLargestPng == null) throw AssertionError("Expected macIcnsLargestPng to be non-null")
        // Outer corner pixel must be transparent (squircle margin around Chrome-style tile)
        val cornerAlpha = (macIcnsLargestPng.getRGB(2, 2) ushr 24) and 0xFF
        expect(cornerAlpha < 15).toBe(true)
        // Top rim inside the squircle padding must be bright near-white
        val topWhiteRgb = macIcnsLargestPng.getRGB(macIcnsLargestPng.width / 2, (macIcnsLargestPng.height * 0.14).toInt())
        val topR = (topWhiteRgb ushr 16) and 0xFF
        val topG = (topWhiteRgb ushr 8) and 0xFF
        val topB = topWhiteRgb and 0xFF
        expect(topR >= 240 && topG >= 240 && topB >= 240).toBe(true)
        // Center pixel must be the red brand artwork
        val centerRgb = macIcnsLargestPng.getRGB(macIcnsLargestPng.width / 2, macIcnsLargestPng.height / 2)
        val centerR = (centerRgb ushr 16) and 0xFF
        val centerG = (centerRgb ushr 8) and 0xFF
        expect(centerR > 180 && centerG < 80).toBe(true)

        val iosAppTask = projectGeneric.tasks.getByName("generateGenericUiIosApp") as GenericUiGenerateIosAppTask
        iosAppTask.generateIosApp()
        val iosAppIconPng = ImageIO.read(File(iosAppTask.outputDirectory.get().asFile, "Assets.xcassets/AppIcon.appiconset/icon.png"))
        expect(iosAppIconPng.getRGB(0, 0)).toEqual(Color(255, 255, 255, 255).rgb)

        val ipadosAppTask = projectGeneric.tasks.getByName("generateGenericUiIpadosApp") as GenericUiGenerateIosAppTask
        ipadosAppTask.generateIosApp()
        val ipadosAppIconPng = ImageIO.read(File(ipadosAppTask.outputDirectory.get().asFile, "Assets.xcassets/AppIcon.appiconset/icon.png"))
        expect(ipadosAppIconPng.getRGB(0, 0)).toEqual(Color(255, 255, 255, 255).rgb)

        // Case 2 & 3: Explicit shared appleIcon vs per-target override (ipados { icon = File(...) })
        val projectExplicit = ProjectBuilder.builder().withName("explicit-apple-app").build()
        projectExplicit.group = "com.example.explicit"
        projectExplicit.version = "1.0.0"
        projectExplicit.pluginManager.apply("com.nexustools.genericui")

        val genericFile = File(projectExplicit.projectDir, "generic.png")
        val appleFile = File(projectExplicit.projectDir, "apple-shared.png")
        val ipadFile = File(projectExplicit.projectDir, "ipad-override.png")
        writeSolidRgbaPng(genericFile, size = 256, color = Color(220, 35, 50, 255))
        writeSolidRgbaPng(appleFile, size = 256, color = Color(25, 110, 240, 255))
        writeSolidRgbaPng(ipadFile, size = 256, color = Color(20, 175, 90, 255))

        val srcDirExplicit = File(projectExplicit.projectDir, "src/commonMain/kotlin/com/example/explicit").apply { mkdirs() }
        File(srcDirExplicit, "Main.kt").writeText(
            """
            package com.example.explicit
            import com.nexustools.genericui.component.fragment.Fragment
            import com.nexustools.genericui.component.fragment.MainAppFragment
            import com.nexustools.genericui.enums.system.AppTarget

            @MainAppFragment(targets = [AppTarget.COMMON])
            class ExplicitMainFragment : Fragment()
            """.trimIndent()
        )

        val extExplicit = projectExplicit.extensions.getByType(GenericUiExtension::class.java)
        extExplicit.backends {
            windows()
            macos()
            ios()
            ipados()
        }
        extExplicit.application {
            icon("generic.png")
            apple {
                icon = "apple-shared.png"
            }
            ipados {
                icon = ipadFile
            }
        }

        val winResolved = GenericUiVariantResolver.resolve(extExplicit, GenericUiVariantScope.WINDOWS)
        val macExplicit = GenericUiVariantResolver.resolve(extExplicit, GenericUiVariantScope.MACOS)
        val iosExplicit = GenericUiVariantResolver.resolve(extExplicit, GenericUiVariantScope.IOS)
        val ipadExplicit = GenericUiVariantResolver.resolve(extExplicit, GenericUiVariantScope.IPADOS)

        expect(winResolved.iconPath).toEqual("generic.png")
        expect(winResolved.appleIconExplicitlyProvided).toBe(false)
        expect(winResolved.windowAspectRatio).toBeNull()

        expect(macExplicit.iconPath).toEqual("apple-shared.png")
        expect(macExplicit.appleIconExplicitlyProvided).toBe(true)
        expect(iosExplicit.iconPath).toEqual("apple-shared.png")
        expect(iosExplicit.appleIconExplicitlyProvided).toBe(true)
        expect(ipadExplicit.iconPath).toEqual(ipadFile.path)
        expect(ipadExplicit.appleIconExplicitlyProvided).toBe(true)

        val launchersExplicit = projectExplicit.tasks.getByName("generateGenericUiLaunchers") as GenericUiGenerateLaunchersTask
        launchersExplicit.generateLaunchers()
        val macExplicitDesc = File(
            launchersExplicit.outputDirectory.get().asFile,
            "macos/kotlin/com/example/explicit/generated/GeneratedMacosAppDescriptor.kt"
        ).readText()
        expect(macExplicitDesc.contains("appleIconExplicitlyProvided = true")).toBe(true)

        val explicitMacRes = projectExplicit.tasks.getByName("prepareGenericUiDesktopResources") as GenericUiDesktopResourceTask
        explicitMacRes.generateDesktopResources()
        val unwrappedMacIcns = decodeLargestPngChunkFromIcns(File(explicitMacRes.outputDirectory.get().asFile, "macos/icon.icns"))
        expect(unwrappedMacIcns).toBeNotNull(); if (unwrappedMacIcns == null) throw AssertionError("Expected unwrappedMacIcns to be non-null")
        // Explicit shared blue apple icon must remain unwrapped at corners (blue, not white/transparent tile!)
        val unwrappedCorner = unwrappedMacIcns.getRGB(2, 2)
        val unwrappedCornerB = unwrappedCorner and 0xFF
        val unwrappedCornerR = (unwrappedCorner ushr 16) and 0xFF
        expect(unwrappedCornerB > 200 && unwrappedCornerR < 60).toBe(true)

        val explicitIpadosTask = projectExplicit.tasks.getByName("generateGenericUiIpadosApp") as GenericUiGenerateIosAppTask
        explicitIpadosTask.generateIosApp()
        val explicitIpadosIcon = ImageIO.read(File(explicitIpadosTask.outputDirectory.get().asFile, "Assets.xcassets/AppIcon.appiconset/icon.png"))
        val ipadCorner = explicitIpadosIcon.getRGB(0, 0)
        val ipadCornerG = (ipadCorner ushr 8) and 0xFF
        val ipadCornerR = (ipadCorner ushr 16) and 0xFF
        expect(ipadCornerG > 140 && ipadCornerR < 60).toBe(true)

        // Verify compileGenericUiResources also translates per-target Apple icons (apple/, ios/, ipados/)
        val compileResTask = projectExplicit.tasks.getByName("compileGenericUiResources") as GenericUiResourceCompilerTask
        compileResTask.compileResources()
        val backendResRoot = compileResTask.backendOutputDirectory.get().asFile
        val compiledIosIcon = ImageIO.read(File(backendResRoot, "ios/Assets.xcassets/AppIcon.appiconset/icon.png"))
        expect((compiledIosIcon.getRGB(0, 0) and 0xFF) > 200).toBe(true)
        expect(File(backendResRoot, "apple/Assets.xcassets").exists()).toBe(false)
        val compiledIpadosIcon = ImageIO.read(File(backendResRoot, "ipados/Assets.xcassets/AppIcon.appiconset/icon.png"))
        expect(((compiledIpadosIcon.getRGB(0, 0) ushr 8) and 0xFF) > 140).toBe(true)

    }
}
