package com.nexustools.genericui.plugin

import org.gradle.testfixtures.ProjectBuilder
import java.io.File
import java.nio.file.Files
import com.nexustools.knode.jest.dsl.JestSuite
import com.nexustools.knode.jest.dsl.JestSuiteNode
import com.nexustools.knode.jest.dsl.expect
import com.nexustools.knode.jest.dsl.jestSuite

private fun extractActivityBlock(manifestXml: String, activityName: String): String {
    val marker = """android:name="$activityName""""
    val idx = manifestXml.indexOf(marker)
    expect(idx >= 0).toBe(true)
    val openIdx = manifestXml.lastIndexOf("<activity", idx)
    val selfCloseIdx = manifestXml.indexOf("/>", idx)
    val fullCloseIdx = manifestXml.indexOf("</activity>", idx)
    val tagStartAfterOpen = manifestXml.indexOf(">", idx)
    val endIdx = if (tagStartAfterOpen > 0 && manifestXml[tagStartAfterOpen - 1] == '/') {
        selfCloseIdx + 2
    } else {
        fullCloseIdx + "</activity>".length
    }
    return manifestXml.substring(openIdx, endIdx)
}
private fun extractConfigChangesTokens(activityBlock: String): List<String> {
    val match = Regex("""android:configChanges="([^"]*)"""").find(activityBlock) ?: return emptyList()
    return match.groupValues[1].split('|').map { it.trim() }.filter { it.isNotEmpty() }
}

@JestSuite
val pipActivityExtensionCodegenSuite: JestSuiteNode = jestSuite("PipActivityExtensionCodegenTest") {

    it("scanner captures PiPCompatible before and after MainAppFragment and AppFragment cleanly", timeoutMs = 30_000L) {

        val discovered = GenericUiFragmentScanner.parseKotlinSource(
            """
            package com.example.pipapp

            import com.nexustools.genericui.component.fragment.AppApplication
            import com.nexustools.genericui.component.fragment.AppFragment
            import com.nexustools.genericui.component.fragment.Fragment
            import com.nexustools.genericui.component.fragment.MainAppFragment
            import com.nexustools.genericui.enums.system.AppTarget
            import com.nexustools.genericui.ext.pip.PiPCompatible

            @Deprecated("unrelated earlier declaration without braces")
            val LEGACY_FLAG = "class FakeInString @MainAppFragment"

            @PiPCompatible
            @Suppress("UNUSED", "class FakeInsideAnnotationArgs")
            @MainAppFragment(targets = [AppTarget.MOBILE_COMMON], label = "Player")
            open class BeforeMainPlayerFragment : Fragment()

            @AppFragment(targets = [AppTarget.ANDROID], label = "Inline Player")
            @PiPCompatible(autoEnter = true)
            internal open class AfterAppPlayerFragment : Fragment()

            @com.nexustools.genericui.ext.pip.PiPCompatible
            @AppFragment(targets = [AppTarget.ANDROID], label = "Qualified Before")
            class QualifiedBeforeFragment : Fragment()

            @AppFragment(targets = [AppTarget.ANDROID], label = "Qualified After")
            @com.nexustools.genericui.ext.pip.PiPCompatible
            public class QualifiedAfterFragment : Fragment()

            @AppFragment(targets = [AppTarget.ANDROID], label = "Plain Settings")
            class PlainSettingsFragment : Fragment()

            @PiPCompatible
            @AppApplication(targets = [AppTarget.COMMON])
            class SamplePipApp : com.nexustools.genericui.component.shell.Application()
            """.trimIndent()
        )

        expect(discovered.size).toEqual(6)

        val beforeMain = discovered.first { it.simpleName == "BeforeMainPlayerFragment" }
        expect(beforeMain.isMainFragment).toBe(true)
        expect(beforeMain.hasAnnotation("PiPCompatible")).toBe(true)
        expect(beforeMain.hasAnnotation("@PiPCompatible")).toBe(true)
        expect(beforeMain.hasAnnotation("pipcompatible")).toBe(true)
        expect(beforeMain.hasAnnotation("com.nexustools.genericui.ext.pip.PiPCompatible")).toBe(true)
        expect(beforeMain.hasAnnotation("Suppress")).toBe(true)
        expect(beforeMain.hasAnnotation("Deprecated")).toBe(false)
        expect(beforeMain.hasAnnotation("open")).toBe(false)

        val afterApp = discovered.first { it.simpleName == "AfterAppPlayerFragment" }
        expect(afterApp.isMainFragment).toBe(false)
        expect(afterApp.hasAnnotation("PiPCompatible")).toBe(true)
        expect(afterApp.hasAnnotation("internal")).toBe(false)
        expect(afterApp.hasAnnotation("open")).toBe(false)

        val qualifiedBefore = discovered.first { it.simpleName == "QualifiedBeforeFragment" }
        expect(qualifiedBefore.hasAnnotation("PiPCompatible")).toBe(true)
        expect(qualifiedBefore.hasAnnotation("com.nexustools.genericui.ext.pip.PiPCompatible")).toBe(true)
        expect("com.nexustools.genericui.ext.pip.PiPCompatible" in qualifiedBefore.annotations).toBe(true)
        expect("PiPCompatible" in qualifiedBefore.annotations).toBe(true)

        val qualifiedAfter = discovered.first { it.simpleName == "QualifiedAfterFragment" }
        expect(qualifiedAfter.hasAnnotation("PiPCompatible")).toBe(true)
        expect(qualifiedAfter.hasAnnotation("com.nexustools.genericui.ext.pip.PiPCompatible")).toBe(true)

        val plain = discovered.first { it.simpleName == "PlainSettingsFragment" }
        expect(plain.hasAnnotation("PiPCompatible")).toBe(false)

        val appClass = discovered.first { it.simpleName == "SamplePipApp" }
        expect(appClass.isApplicationClass).toBe(true)
        expect(appClass.hasAnnotation("PiPCompatible")).toBe(true)
        val pipAppCheckCtx = com.nexustools.genericui.plugin.spi.ExtensionBuildContext(
            projectRootDir = File("."),
            projectName = "pip-test",
            appId = "com.example.pip",
            appName = "PipTest",
            appVersion = "1.0.0",
            baseName = "piptest",
            generatedPackageName = "com.example.pip.generated",
            enabledExtensionModulePaths = setOf(":extensions:ui:pip")
        )
        expect(com.nexustools.genericui.plugin.spi.PipExtensionContributor.contributeAndroid(pipAppCheckCtx, appClass)).toBeNull()

    }


    it("generateAndroidActivities emits open PiP Activity only when pip extension is enabled", timeoutMs = 30_000L) {

        val fragments = GenericUiFragmentScanner.parseKotlinSource(
            """
            package com.example.media

            import com.nexustools.genericui.component.fragment.AppFragment
            import com.nexustools.genericui.component.fragment.Fragment
            import com.nexustools.genericui.component.fragment.MainAppFragment
            import com.nexustools.genericui.enums.system.AppTarget
            import com.nexustools.genericui.ext.pip.PiPCompatible

            @PiPCompatible
            @MainAppFragment(targets = [AppTarget.MOBILE_COMMON], label = "Media Player")
            class PlayerHostFragment : Fragment()

            @AppFragment(targets = [AppTarget.ANDROID], label = "Detail")
            @com.nexustools.genericui.ext.pip.PiPCompatible
            class MiniDetailFragment : Fragment()

            @AppFragment(targets = [AppTarget.ANDROID], label = "Settings")
            class SettingsFragment : Fragment()
            """.trimIndent()
        )

        val resolvedConfig = GenericUiResolvedVariantConfig(
            targetScope = GenericUiVariantScope.ANDROID,
            appId = "com.example.media",
            appName = "Media App",
            appVersion = "1.0.0",
            packageName = "com.example.media"
        )

        val outWithPip = Files.createTempDirectory("genericui-pip-act-with").toFile()
        val outWithoutPip = Files.createTempDirectory("genericui-pip-act-without").toFile()
        try {
            GenericUiGenerateAndroidActivitiesTask.generateAndroidActivities(
                outputDir = outWithPip,
                discoveredFragments = fragments,
                resolvedConfig = resolvedConfig,
                enabledExtensionModulePaths = listOf(":extensions:ui:overlay", ":extensions:ui:pip")
            )

            val playerActivitySrc = File(outWithPip, "com/example/media/PlayerHostFragmentActivity.kt").readText()
            expect(playerActivitySrc.contains("open class PlayerHostFragmentActivity : GenericUiFragmentActivity() {")).toBe(true)
            expect(playerActivitySrc.contains("import android.content.res.Configuration")).toBe(true)
            expect(playerActivitySrc.contains("import android.os.Bundle")).toBe(true)
            expect(playerActivitySrc.contains("import com.nexustools.genericui.ext.pip.android.AndroidPipActivityDelegate")).toBe(true)
            expect(playerActivitySrc.contains("val pipActivityDelegate: AndroidPipActivityDelegate = AndroidPipActivityDelegate(this)")).toBe(true)
            expect(playerActivitySrc.contains("val isPipSupportedOnDevice: Boolean get() = pipActivityDelegate.isPipSupportedOnDevice")).toBe(true)
            expect(playerActivitySrc.contains("val isCurrentlyInPipMode: Boolean get() = pipActivityDelegate.isCurrentlyInPipMode")).toBe(true)
            expect(playerActivitySrc.contains("override fun onCreate(savedInstanceState: Bundle?)")).toBe(true)
            expect(playerActivitySrc.contains("super.onCreate(savedInstanceState)")).toBe(true)
            expect(playerActivitySrc.contains("pipActivityDelegate.onActivityCreated(savedInstanceState)")).toBe(true)
            expect(playerActivitySrc.contains("override fun onDestroy()")).toBe(true)
            expect(playerActivitySrc.contains("pipActivityDelegate.onActivityDestroyed()")).toBe(true)
            expect(playerActivitySrc.contains("super.onDestroy()")).toBe(true)
            expect(playerActivitySrc.indexOf("pipActivityDelegate.onActivityDestroyed()") <
                    playerActivitySrc.indexOf("super.onDestroy()")).toBe(true)
            expect(playerActivitySrc.contains("open fun enterFragmentPictureInPicture(): Boolean = pipActivityDelegate.enterFragmentPictureInPicture()")).toBe(true)
            expect(playerActivitySrc.contains("open fun updatePictureInPictureParams(autoEnterEligible: Boolean = false, width: Int = 16, height: Int = 9)")).toBe(true)
            expect(playerActivitySrc.contains("pipActivityDelegate.updatePictureInPictureParams(autoEnterEligible = autoEnterEligible, aspectWidth = width, aspectHeight = height)")).toBe(true)
            expect(playerActivitySrc.contains("override fun onPause()")).toBe(true)
            expect(playerActivitySrc.contains("pipActivityDelegate.onActivityPaused()")).toBe(true)
            expect(playerActivitySrc.indexOf("pipActivityDelegate.onActivityPaused()") <
                    playerActivitySrc.indexOf("super.onPause()")).toBe(true)
            expect(playerActivitySrc.contains("override fun onStop()")).toBe(true)
            expect(playerActivitySrc.contains("pipActivityDelegate.onActivityStopped()")).toBe(true)
            expect(playerActivitySrc.indexOf("pipActivityDelegate.onActivityStopped()") <
                    playerActivitySrc.indexOf("super.onStop()")).toBe(true)
            expect(playerActivitySrc.contains("override fun onUserLeaveHint()")).toBe(true)
            expect(playerActivitySrc.contains("super.onUserLeaveHint()")).toBe(true)
            expect(playerActivitySrc.contains("pipActivityDelegate.onUserLeaveHint()")).toBe(true)
            expect(playerActivitySrc.contains("override fun onPictureInPictureModeChanged(isInPictureInPictureMode: Boolean, newConfig: Configuration)")).toBe(true)
            expect(playerActivitySrc.contains("super.onPictureInPictureModeChanged(isInPictureInPictureMode, newConfig)")).toBe(true)
            expect(playerActivitySrc.contains("pipActivityDelegate.onPictureInPictureModeChanged(isInPictureInPictureMode, newConfig)")).toBe(true)

            val miniDetailSrc = File(outWithPip, "com/example/media/MiniDetailFragmentActivity.kt").readText()
            expect(miniDetailSrc.contains("open class MiniDetailFragmentActivity : GenericUiFragmentActivity() {")).toBe(true)
            expect(miniDetailSrc.contains("pipActivityDelegate")).toBe(true)
            expect(miniDetailSrc.contains("enterFragmentPictureInPicture()")).toBe(true)

            val settingsActivitySrc = File(outWithPip, "com/example/media/SettingsFragmentActivity.kt").readText()
            expect(settingsActivitySrc.contains("open class SettingsFragmentActivity : GenericUiFragmentActivity() {")).toBe(true)
            expect(settingsActivitySrc.contains("pipActivityDelegate")).toBe(false)
            expect(settingsActivitySrc.contains("enterFragmentPictureInPicture")).toBe(false)
            expect(settingsActivitySrc.contains("onActivityPaused")).toBe(false)
            expect(settingsActivitySrc.contains("onActivityStopped")).toBe(false)
            expect(settingsActivitySrc.contains("onUserLeaveHint")).toBe(false)
            expect(settingsActivitySrc.contains("onPictureInPictureModeChanged")).toBe(false)
            expect(settingsActivitySrc.contains("onCreate(")).toBe(false)
            expect(settingsActivitySrc.contains("onDestroy(")).toBe(false)

            // Without :extensions:ui:pip enabled, even @PiPCompatible fragments must NOT get PiP codegen
            GenericUiGenerateAndroidActivitiesTask.generateAndroidActivities(
                outputDir = outWithoutPip,
                discoveredFragments = fragments,
                resolvedConfig = resolvedConfig,
                enabledExtensionModulePaths = emptyList()
            )
            val playerWithoutPipSrc = File(outWithoutPip, "com/example/media/PlayerHostFragmentActivity.kt").readText()
            expect(playerWithoutPipSrc.contains("open class PlayerHostFragmentActivity : GenericUiFragmentActivity() {")).toBe(true)
            expect(playerWithoutPipSrc.contains("pipActivityDelegate")).toBe(false)
            expect(playerWithoutPipSrc.contains("enterFragmentPictureInPicture")).toBe(false)
            expect(playerWithoutPipSrc.contains("onActivityPaused")).toBe(false)
            expect(playerWithoutPipSrc.contains("onActivityStopped")).toBe(false)
            expect(playerWithoutPipSrc.contains("onUserLeaveHint")).toBe(false)
            expect(playerWithoutPipSrc.contains("onPictureInPictureModeChanged")).toBe(false)
        } finally {
            outWithPip.deleteRecursively()
            outWithoutPip.deleteRecursively()
        }

    }


    it("manifest generator auto-enables supportsPictureInPicture and smallestScreenSize unless overridden false", timeoutMs = 30_000L) {

        val fragments = GenericUiFragmentScanner.parseKotlinSource(
            """
            package com.example.manifestpip

            import com.nexustools.genericui.component.fragment.AppFragment
            import com.nexustools.genericui.component.fragment.Fragment
            import com.nexustools.genericui.component.fragment.MainAppFragment
            import com.nexustools.genericui.enums.system.AppTarget
            import com.nexustools.genericui.ext.pip.PiPCompatible

            @PiPCompatible
            @MainAppFragment(targets = [AppTarget.MOBILE_COMMON], label = "Main Player")
            class MainPlayerFragment : Fragment()

            @AppFragment(targets = [AppTarget.ANDROID], label = "Disabled Override Player")
            @PiPCompatible
            class DisabledOverrideFragment : Fragment()

            @AppFragment(targets = [AppTarget.ANDROID], label = "Custom Subclass Player")
            @PiPCompatible
            class CustomHostFragment : Fragment()

            @AppFragment(targets = [AppTarget.ANDROID], label = "About")
            class AboutFragment : Fragment()
            """.trimIndent()
        )

        val disabledOverride = GenericUiAndroidActivityOverrideSpec("DisabledOverrideFragment").apply {
            activityAttribute("android:supportsPictureInPicture", "false")
        }
        val customClassOverride = GenericUiAndroidActivityOverrideSpec("CustomHostFragment").apply {
            activityClass = "com.example.manifestpip.CustomAndroidActivity"
        }

        // Model activityDefaults sets supportsPictureInPicture="false"; @PiPCompatible overrides to "true" unless overridden per fragment
        val model = GenericUiAndroidManifestModel(
            activityDefaults = GenericUiAndroidActivityDefaultsSpec().apply {
                activityAttribute("android:supportsPictureInPicture", "false")
            },
            activityOverrides = mapOf(
                "DisabledOverrideFragment" to disabledOverride,
                "CustomHostFragment" to customClassOverride
            )
        )

        val output = GenericUiAndroidManifestXmlGenerator.generate(
            appId = "com.example.manifestpip",
            appName = "Manifest PiP",
            appVersion = "1.0.0",
            model = model,
            fragments = fragments,
            enabledExtensionModulePaths = listOf(":extensions:ui:pip")
        )
        val xml = output.manifestXml

        val mainBlock = extractActivityBlock(xml, "com.example.manifestpip.MainPlayerFragmentActivity")
        expect(mainBlock.contains("""android:supportsPictureInPicture="true"""")).toBe(true)
        expect(mainBlock.contains("smallestScreenSize")).toBe(true)
        val mainConfigTokens = extractConfigChangesTokens(mainBlock)
        expect(mainConfigTokens.distinct().size).toEqual(mainConfigTokens.size)
        expect("smallestScreenSize" in mainConfigTokens).toBe(true)
        expect("orientation" in mainConfigTokens).toBe(true)
        expect("screenSize" in mainConfigTokens).toBe(true)
        expect("screenLayout" in mainConfigTokens).toBe(true)

        val disabledBlock = extractActivityBlock(xml, "com.example.manifestpip.DisabledOverrideFragmentActivity")
        expect(disabledBlock.contains("""android:supportsPictureInPicture="false"""")).toBe(true)

        val customPrimaryBlock = extractActivityBlock(xml, "com.example.manifestpip.CustomAndroidActivity")
        expect(customPrimaryBlock.contains("""android:supportsPictureInPicture="true"""")).toBe(true)
        expect("smallestScreenSize" in extractConfigChangesTokens(customPrimaryBlock)).toBe(true)

        val customFallbackBlock = extractActivityBlock(xml, "com.example.manifestpip.CustomHostFragmentActivity")
        expect(customFallbackBlock.contains("""android:supportsPictureInPicture="true"""")).toBe(true)
        expect("smallestScreenSize" in extractConfigChangesTokens(customFallbackBlock)).toBe(true)

        val aboutBlock = extractActivityBlock(xml, "com.example.manifestpip.AboutFragmentActivity")
        expect(aboutBlock.contains("""android:supportsPictureInPicture="false"""")).toBe(true)
        expect("smallestScreenSize" in extractConfigChangesTokens(aboutBlock)).toBe(false)

    }


    it("extensions pip enables overlay dsl modules known modules and Contract B provider installers", timeoutMs = 30_000L) {

        val cfg = GenericUiExtensionsConfig()
        cfg.pip()
        expect(cfg.pipEnabled).toBe(true)
        expect(cfg.overlayEnabled).toBe(false)
        expect(cfg.enabledExtensionModulePaths()).toEqual(listOf(":extensions:ui:pip"))

        cfg.dsl(true)
        expect(cfg.enabledExtensionModulePaths()).toEqual(listOf(
                ":extensions:ui:pip",
                ":extensions:ui:dsl"
            ))
        expect(":extensions:ui:pip:dsl" in cfg.enabledExtensionModulePaths()).toBe(false)

        val allCfg = GenericUiExtensionsConfig()
        allCfg.enableAll()
        expect(allCfg.pipEnabled).toBe(true)
        expect(":extensions:ui:pip" in allCfg.enabledExtensionModulePaths()).toBe(true)
        expect(":extensions:ui:pip:dsl" in allCfg.enabledExtensionModulePaths()).toBe(false)
        expect(com.nexustools.genericui.plugin.spi.GenericUiExtensionContributorRegistry.descriptorFor(":extensions:ui:pip")).toBeNotNull()
        expect(com.nexustools.genericui.plugin.spi.GenericUiExtensionContributorRegistry.descriptorFor(":extensions:ui:pip:dsl")).toBeNull()

        val expectedProviders = mapOf(
            GenericUiVariantScope.WINDOWS to "com.nexustools.genericui.ext.pip.windows.WindowsPipProvider.register()",
            GenericUiVariantScope.MACOS to "com.nexustools.genericui.ext.pip.macos.MacosPipProvider.register()",
            GenericUiVariantScope.GTK to "com.nexustools.genericui.ext.pip.gtk.GtkPipProvider.register()",
            GenericUiVariantScope.KDE to "com.nexustools.genericui.ext.pip.kde.KdePipProvider.register()",
            GenericUiVariantScope.LINUX_COMMON to "com.nexustools.genericui.ext.pip.desktop.DesktopPipProvider.register()",
            GenericUiVariantScope.NATIVE_DESKTOP_COMMON to "com.nexustools.genericui.ext.pip.desktop.DesktopPipProvider.register()",
            GenericUiVariantScope.DESKTOP_COMMON to "com.nexustools.genericui.ext.pip.desktop.DesktopPipProvider.register()",
            GenericUiVariantScope.SWING to "com.nexustools.genericui.ext.pip.swing.SwingPipProvider.register()",
            GenericUiVariantScope.ANDROID to "com.nexustools.genericui.ext.pip.android.AndroidPipProvider.register()",
            GenericUiVariantScope.IOS to "com.nexustools.genericui.ext.pip.ios.IosPipProvider.register()",
            GenericUiVariantScope.IPADOS to "com.nexustools.genericui.ext.pip.ios.IosPipProvider.register()",
            GenericUiVariantScope.IOS_COMMON to "com.nexustools.genericui.ext.pip.ios.IosPipProvider.register()",
            GenericUiVariantScope.WEB to "com.nexustools.genericui.ext.pip.web.WebPipProvider.register()"
        )

        for ((scope, expectedCall) in expectedProviders) {
            val calls = cfg.providerInstallerCallsForBackend(scope)
            expect(expectedCall in calls).toBe(true)
        }

    }


    it("ios Info plist emits UIBackgroundModes audio for pip and media and plugin wires tasks", timeoutMs = 30_000L) {

        val noMediaPlist = GenericUiGenerateIosAppTask.renderInfoPlist(
            appName = "PlainApp",
            appId = "com.example.plain",
            appVersion = "1.0.0",
            enabledExtensionModulePaths = emptyList()
        )
        expect(noMediaPlist.contains("<key>UIBackgroundModes</key>")).toBe(false)

        val pipPlist = GenericUiGenerateIosAppTask.renderInfoPlist(
            appName = "PipApp",
            appId = "com.example.pip",
            appVersion = "1.0.0",
            enabledExtensionModulePaths = listOf(":extensions:ui:pip")
        )
        expect(pipPlist.contains("<key>UIBackgroundModes</key>")).toBe(true)
        expect(pipPlist.contains("<string>audio</string>")).toBe(true)

        val mediaPlist = GenericUiGenerateIosAppTask.renderInfoPlist(
            appName = "MediaApp",
            appId = "com.example.media",
            appVersion = "1.0.0",
            enabledExtensionModulePaths = listOf(":extensions:media:media")
        )
        expect(mediaPlist.contains("<key>UIBackgroundModes</key>")).toBe(true)
        expect(mediaPlist.contains("<string>audio</string>")).toBe(true)

        val project = ProjectBuilder.builder().withName("pip-wired-app").build()
        project.group = "com.example.pipwired"
        project.version = "1.0.0"
        project.pluginManager.apply("com.nexustools.genericui")

        val ext = project.extensions.getByType(GenericUiExtension::class.java)
        ext.backends {
            android()
            ios()
            ipados()
        }
        ext.extensions {
            pip()
        }

        val srcDir = File(project.projectDir, "src/commonMain/kotlin/com/example/pipwired").apply { mkdirs() }
        File(srcDir, "WatchFragment.kt").writeText(
            """
            package com.example.pipwired

            import com.nexustools.genericui.component.fragment.Fragment
            import com.nexustools.genericui.component.fragment.MainAppFragment
            import com.nexustools.genericui.enums.system.AppTarget
            import com.nexustools.genericui.ext.pip.PiPCompatible

            @PiPCompatible
            @MainAppFragment(targets = [AppTarget.COMMON], label = "Watch")
            class WatchFragment : Fragment()
            """.trimIndent()
        )

        val actTask = project.tasks.getByName("generateGenericUiAndroidActivities") as GenericUiGenerateAndroidActivitiesTask
        actTask.generate()
        val actSrc = File(actTask.outputDirectory.get().asFile, "com/example/pipwired/WatchFragmentActivity.kt").readText()
        expect(actSrc.contains("open class WatchFragmentActivity : GenericUiFragmentActivity() {")).toBe(true)
        expect(actSrc.contains("pipActivityDelegate")).toBe(true)
        expect(actSrc.contains("enterFragmentPictureInPicture()")).toBe(true)

        val manifestTask = project.tasks.getByName("generateGenericUiAndroidManifest") as GenericUiGenerateAndroidManifestTask
        manifestTask.generate()
        val manifestXml = manifestTask.outputManifestFile.get().asFile.readText()
        expect(manifestXml.contains("""android:supportsPictureInPicture="true"""")).toBe(true)
        expect(manifestXml.contains("smallestScreenSize")).toBe(true)

        val iosTask = project.tasks.getByName("generateGenericUiIosApp") as GenericUiGenerateIosAppTask
        iosTask.generateIosApp()
        val iosPlist = File(iosTask.outputDirectory.get().asFile, "Info.plist").readText()
        expect(iosPlist.contains("<key>UIBackgroundModes</key>")).toBe(true)
        expect(iosPlist.contains("<string>audio</string>")).toBe(true)

        val ipadosTask = project.tasks.getByName("generateGenericUiIpadosApp") as GenericUiGenerateIosAppTask
        ipadosTask.generateIosApp()
        val ipadosPlist = File(ipadosTask.outputDirectory.get().asFile, "Info.plist").readText()
        expect(ipadosPlist.contains("<key>UIBackgroundModes</key>")).toBe(true)
        expect(ipadosPlist.contains("<string>audio</string>")).toBe(true)

    }


    it("GenericUiVlcBundler retains video_output vout d3d11 gl opengl direct3d and chroma plugins", timeoutMs = 30_000L) {

        val tempRoot = Files.createTempDirectory("genericui-vlc-plugins-test").toFile()
        try {
            val srcPlugins = File(tempRoot, "src/plugins").apply { mkdirs() }
            val dstPlugins = File(tempRoot, "dst/plugins")

            val expectedRetained = listOf(
                "video_output/libdirect3d11_plugin.dll",
                "video_output/libdirect3d9_plugin.dll",
                "video_output/libgl_plugin.dll",
                "video_output/libglwin32_plugin.dll",
                "video_output/libvmem_plugin.dll",
                "d3d11/libdirect3d11_filters_plugin.dll",
                "d3d9/libdirect3d9_filters_plugin.dll",
                "video_chroma/libswscale_plugin.dll",
                "video_chroma/libyuvp_plugin.dll",
                "vout/libvout_custom_plugin.so",
                "opengl/libopengl_plugin.so",
                "direct3d/libdirect3d_plugin.dll",
                "chroma/libchroma_plugin.so",
                "libvout_macosx_plugin.dylib",
                "libgl_plugin.dylib"
            )
            for (rel in expectedRetained) {
                File(srcPlugins, rel).apply {
                    parentFile.mkdirs()
                    writeText("stub-plugin")
                }
            }

            val expectedExcluded = listOf(
                "video_output/libcaca_plugin.dll",
                "access/libvnc_plugin.dll"
            )
            for (rel in expectedExcluded) {
                File(srcPlugins, rel).apply {
                    parentFile.mkdirs()
                    writeText("excluded-plugin")
                }
            }

            GenericUiVlcBundler.copyVlcPluginsFiltered(srcPlugins, dstPlugins)

            for (rel in expectedRetained) {
                expect(File(dstPlugins, rel).isFile).toBe(true)
            }
            for (rel in expectedExcluded) {
                expect(File(dstPlugins, rel).exists()).toBe(false)
            }
        } finally {
            tempRoot.deleteRecursively()
        }

    }

    it("GenericUiVlcBundler retains libpng_plugin and libjpeg_plugin while excluding standalone static core libraries", timeoutMs = 30_000L) {

        val tempRoot = Files.createTempDirectory("genericui-vlc-image-plugins-test").toFile()
        try {
            val srcPlugins = File(tempRoot, "src/plugins").apply { mkdirs() }
            val dstPlugins = File(tempRoot, "dst/plugins")
            val copiedPlugins = File(tempRoot, "copied/plugins")

            val expectedRetained = listOf(
                "codec/libpng_plugin.dylib",
                "codec/libjpeg_plugin.dylib",
                "codec/libpng_plugin.so",
                "codec/libjpeg_plugin.so",
                "codec/libpng_plugin.dll",
                "codec/libjpeg_plugin.dll",
                "libpng_plugin.dylib",
                "libjpeg_plugin.dylib"
            )
            for (rel in expectedRetained) {
                File(srcPlugins, rel).apply {
                    parentFile.mkdirs()
                    writeText("vlc-image-plugin")
                }
            }

            val expectedExcluded = listOf(
                "libpng16.dylib",
                "libpng16-16.dll",
                "libjpeg.8.dylib",
                "libjpeg.so.8",
                "codec/libpng16.so",
                "codec/libjpeg.8.dylib",
                "codec/libturbojpeg.dylib",
                "codec/zlib1.dll"
            )
            for (rel in expectedExcluded) {
                File(srcPlugins, rel).apply {
                    parentFile.mkdirs()
                    writeText("standalone-static-core")
                }
            }

            GenericUiVlcBundler.copyVlcPluginsFiltered(srcPlugins, dstPlugins)
            GenericUiMultiplatformConfigurator.copyFilteredDirectoryContents(dstPlugins, copiedPlugins)

            for (rel in expectedRetained) {
                val srcFile = File(srcPlugins, rel)
                expect(GenericUiVlcBundler.isVlcPluginModuleFile(srcFile)).toBe(true)
                expect(GenericUiMultiplatformConfigurator.isExcludedStaticCoreLibrary(srcFile)).toBe(false)
                expect(File(dstPlugins, rel).isFile).toBe(true)
                expect(File(copiedPlugins, rel).isFile).toBe(true)
            }
            for (rel in expectedExcluded) {
                val srcFile = File(srcPlugins, rel)
                expect(GenericUiVlcBundler.isVlcPluginModuleFile(srcFile)).toBe(false)
                expect(GenericUiMultiplatformConfigurator.isExcludedStaticCoreLibrary(srcFile)).toBe(true)
                expect(File(dstPlugins, rel).exists()).toBe(false)
                expect(File(copiedPlugins, rel).exists()).toBe(false)
            }
        } finally {
            tempRoot.deleteRecursively()
        }

    }
}
