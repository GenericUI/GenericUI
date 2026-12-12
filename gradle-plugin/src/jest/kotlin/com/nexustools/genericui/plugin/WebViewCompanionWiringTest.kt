package com.nexustools.genericui.plugin

import com.nexustools.genericui.plugin.spi.ExtensionBuildContext
import com.nexustools.genericui.plugin.spi.WebViewCompanionSpec
import com.nexustools.genericui.plugin.spi.WebViewExtensionContributor
import com.nexustools.knode.jest.dsl.JestSuite
import com.nexustools.knode.jest.dsl.JestSuiteNode
import com.nexustools.knode.jest.dsl.expect
import com.nexustools.knode.jest.dsl.jestSuite
import org.gradle.testfixtures.ProjectBuilder

@JestSuite
val webViewCompanionWiringSuite: JestSuiteNode = jestSuite("WebViewCompanionWiringTest") {

    it("auto-wires registered :webview companion modules and register() calls strictly on Desktop targets", timeoutMs = 30_000L) {
        val testSpec = WebViewCompanionSpec(
            extensionModulePath = ":extensions:custom:sensor",
            companionModulePath = ":extensions:custom:sensor:webview",
            pluginRegistrarFqn = "com.nexustools.genericui.ext.sensor.webview.SensorWebViewExtension"
        )
        try {
            WebViewExtensionContributor.registerCompanion(testSpec)

            val cfg = GenericUiExtensionsConfig().apply {
                webView()
                custom(":extensions:custom:sensor")
            }

            // Common, Android, iOS, and Web must NEVER receive Desktop :webview companions
            expect(":extensions:custom:sensor:webview" in cfg.enabledExtensionModulePaths()).toBe(false)
            expect(":extensions:custom:sensor:webview" in cfg.enabledExtensionModulePathsForTarget(GenericUiVariantScope.ANDROID)).toBe(false)
            expect(":extensions:custom:sensor:webview" in cfg.enabledExtensionModulePathsForTarget(GenericUiVariantScope.IOS)).toBe(false)
            expect(":extensions:custom:sensor:webview" in cfg.enabledExtensionModulePathsForTarget(GenericUiVariantScope.WEB)).toBe(false)

            // Desktop targets auto-depend on <ext>:webview and emit <PluginObject>.register()
            for (desktopScope in listOf(
                GenericUiVariantScope.WINDOWS,
                GenericUiVariantScope.MACOS,
                GenericUiVariantScope.GTK,
                GenericUiVariantScope.KDE,
                GenericUiVariantScope.SWING,
                GenericUiVariantScope.DESKTOP_COMMON
            )) {
                expect(":extensions:custom:sensor:webview" in cfg.enabledExtensionModulePathsForTarget(desktopScope)).toBe(true)
                expect(
                    "com.nexustools.genericui.ext.sensor.webview.SensorWebViewExtension.register()" in
                        cfg.providerInstallerCallsForBackend(desktopScope)
                ).toBe(true)
            }

            // Generated Desktop worker entrypoints (Native Desktop + Swing) also call <PluginObject>.register()
            val ctx = ExtensionBuildContext(
                projectRootDir = java.io.File("."),
                projectName = "demo",
                appId = "com.example.demo",
                appName = "Demo",
                appVersion = "1.0.0",
                baseName = "demo",
                generatedPackageName = "com.example.demo.generated",
                enabledExtensionModulePaths = cfg.enabledExtensionModulePathsForTarget(GenericUiVariantScope.DESKTOP_COMMON).toSet(),
                extensionOptions = cfg.extensionOptions.toMap()
            )
            val contrib = WebViewExtensionContributor.contributeDesktop(ctx)
            expect(contrib).toBeNotNull()
            val workerSources = contrib!!.generatedSources.map { it.sourceCode }
            expect(workerSources.isNotEmpty()).toBe(true)
            for (src in workerSources) {
                expect("com.nexustools.genericui.ext.sensor.webview.SensorWebViewExtension.register()" in src).toBe(true)
            }

            // Gradle dependency resolution wires :webview companion strictly onto Desktop configurations
            val project = ProjectBuilder.builder().withName("wv-companion-wire").build()
            for (cfgName in listOf(
                "commonMainImplementation",
                "jvmMainImplementation",
                "nativeDesktopMainImplementation",
                "androidMainImplementation",
                "webMainImplementation",
                "iosMainImplementation"
            )) {
                project.configurations.create(cfgName)
            }
            project.pluginManager.apply("com.nexustools.genericui")
            val ext = project.extensions.getByType(GenericUiExtension::class.java)
            ext.configureMultiplatformTargets = false
            ext.backends { all() }
            ext.extensions {
                webView()
                gamepad()
            }
            (project as org.gradle.api.internal.project.ProjectInternal).evaluate()

            fun depCoords(cfgName: String): List<String> =
                project.configurations.getByName(cfgName).dependencies.map { "${it.group}:${it.name}" }

            expect("com.nexustools.genericui.extensions.game.gamepad:webview" in depCoords("jvmMainImplementation")).toBe(true)
            expect("com.nexustools.genericui.extensions.game.gamepad:webview" in depCoords("nativeDesktopMainImplementation")).toBe(true)
            expect("com.nexustools.genericui.extensions.game.gamepad:webview" in depCoords("commonMainImplementation")).toBe(false)
            expect("com.nexustools.genericui.extensions.game.gamepad:webview" in depCoords("androidMainImplementation")).toBe(false)
            expect("com.nexustools.genericui.extensions.game.gamepad:webview" in depCoords("webMainImplementation")).toBe(false)
            expect("com.nexustools.genericui.extensions.game.gamepad:webview" in depCoords("iosMainImplementation")).toBe(false)

            // Native shared library catalog classifies :webview companion klibs cleanly
            expect(
                GenericUiNativeSharedLibraryCatalog.classifyKlibGroup(
                    "com.nexustools.genericui.extensions.game.gamepad:webview",
                    "macos_arm64",
                    "macos"
                )
            ).toBe("genericui-ext-gamepad-webview")
            expect(
                GenericUiNativeSharedLibraryCatalog.classifyKlibGroup(
                    "com.nexustools.genericui.extensions.media.text2speech:webview",
                    "macos_arm64",
                    "macos"
                )
            ).toBe("genericui-ext-text2speech-webview")
            expect(
                GenericUiNativeSharedLibraryCatalog.classifyKlibGroup(
                    "com.nexustools.genericui.extensions.system.serviceworker:webview",
                    "macos_arm64",
                    "macos"
                )
            ).toBe("genericui-ext-serviceworker-webview")
            expect(
                GenericUiNativeSharedLibraryCatalog.classifyKlibGroup(
                    "com.nexustools.genericui.extensions.system.pushnotifications:webview",
                    "macos_arm64",
                    "macos"
                )
            ).toBe("genericui-ext-pushnotifications-webview")
        } finally {
            WebViewExtensionContributor.unregisterCompanion(testSpec.extensionModulePath)
        }
    }

    it("gates gamepad text2Speech serviceWorker and pushNotifications webview companions off by default and wires opt-ins and push->sw dependency", timeoutMs = 30_000L) {
        val spec = GenericUiWebViewExtensionSpec()
        expect(spec.enableGamepad).toBe(false)
        expect(spec.enableText2Speech).toBe(false)
        expect(spec.enableServiceWorker).toBe(false)
        expect(spec.enablePushNotifications).toBe(false)

        // Default bare webView() excludes all 4 new core modules and :webview companions
        val bareCfg = GenericUiExtensionsConfig().apply { webView() }
        val bareWinMods = bareCfg.enabledExtensionModulePathsForTarget(GenericUiVariantScope.WINDOWS)
        expect(":extensions:game:gamepad" in bareWinMods).toBe(false)
        expect(":extensions:game:gamepad:webview" in bareWinMods).toBe(false)
        expect(":extensions:media:text2speech" in bareWinMods).toBe(false)
        expect(":extensions:media:text2speech:webview" in bareWinMods).toBe(false)
        expect(":extensions:system:serviceworker" in bareWinMods).toBe(false)
        expect(":extensions:system:serviceworker:webview" in bareWinMods).toBe(false)
        expect(":extensions:system:pushnotifications" in bareWinMods).toBe(false)
        expect(":extensions:system:pushnotifications:webview" in bareWinMods).toBe(false)

        val bareWinCalls = bareCfg.providerInstallerCallsForBackend(GenericUiVariantScope.WINDOWS)
        expect(bareWinCalls.any { it.contains("GamepadWebViewExtension") }).toBe(false)
        expect(bareWinCalls.any { it.contains("Text2SpeechWebViewExtension") }).toBe(false)
        expect(bareWinCalls.any { it.contains("ServiceWorkerWebViewExtension") }).toBe(false)
        expect(bareWinCalls.any { it.contains("PushNotificationsWebViewExtension") }).toBe(false)

        // Opt-in enablePushNotifications automatically enables serviceWorker + both companions
        val pushCfg = GenericUiExtensionsConfig().apply {
            webView {
                enablePushNotifications = true
            }
        }
        val pushWinMods = pushCfg.enabledExtensionModulePathsForTarget(GenericUiVariantScope.WINDOWS)
        expect(":extensions:system:pushnotifications" in pushWinMods).toBe(true)
        expect(":extensions:system:pushnotifications:webview" in pushWinMods).toBe(true)
        expect(":extensions:system:serviceworker" in pushWinMods).toBe(true)
        expect(":extensions:system:serviceworker:webview" in pushWinMods).toBe(true)
        expect(":extensions:system:pushnotifications:webview" in pushCfg.enabledExtensionModulePathsForTarget(GenericUiVariantScope.ANDROID)).toBe(false)

        // Full opt-in wires all 4 companions and worker plugin registrations on Desktop
        val fullCfg = GenericUiExtensionsConfig().apply {
            webView {
                enableGamepad = true
                enableText2Speech = true
                enableServiceWorker = true
                enablePushNotifications = true
            }
        }
        val fullWinMods = fullCfg.enabledExtensionModulePathsForTarget(GenericUiVariantScope.WINDOWS)
        expect(":extensions:game:gamepad" in fullWinMods).toBe(true)
        expect(":extensions:game:gamepad:webview" in fullWinMods).toBe(true)
        expect(":extensions:media:text2speech" in fullWinMods).toBe(true)
        expect(":extensions:media:text2speech:webview" in fullWinMods).toBe(true)
        expect(":extensions:system:serviceworker" in fullWinMods).toBe(true)
        expect(":extensions:system:serviceworker:webview" in fullWinMods).toBe(true)
        expect(":extensions:system:pushnotifications" in fullWinMods).toBe(true)
        expect(":extensions:system:pushnotifications:webview" in fullWinMods).toBe(true)

        val fullWinCalls = fullCfg.providerInstallerCallsForBackend(GenericUiVariantScope.WINDOWS)
        expect("com.nexustools.genericui.ext.gamepad.webview.GamepadWebViewExtension.register()" in fullWinCalls).toBe(true)
        expect("com.nexustools.genericui.ext.text2speech.webview.Text2SpeechWebViewExtension.register()" in fullWinCalls).toBe(true)
        expect("com.nexustools.genericui.ext.serviceworker.webview.ServiceWorkerWebViewExtension.register()" in fullWinCalls).toBe(true)
        expect("com.nexustools.genericui.ext.pushnotifications.webview.PushNotificationsWebViewExtension.register()" in fullWinCalls).toBe(true)

        val fullCtx = ExtensionBuildContext(
            projectRootDir = java.io.File("."),
            projectName = "full",
            appId = "com.example.full",
            appName = "Full",
            appVersion = "1.0.0",
            baseName = "full",
            generatedPackageName = "com.example.full.generated",
            enabledExtensionModulePaths = fullWinMods.toSet(),
            extensionOptions = fullCfg.extensionOptions.toMap()
        )
        val fullContrib = WebViewExtensionContributor.contributeDesktop(fullCtx)
        expect(fullContrib).toBeNotNull()
        val workerSources = fullContrib!!.generatedSources.map { it.sourceCode }
        expect(workerSources.isNotEmpty()).toBe(true)
        for (src in workerSources) {
            expect("com.nexustools.genericui.ext.gamepad.webview.GamepadWebViewExtension.register()" in src).toBe(true)
            expect("com.nexustools.genericui.ext.text2speech.webview.Text2SpeechWebViewExtension.register()" in src).toBe(true)
            expect("com.nexustools.genericui.ext.serviceworker.webview.ServiceWorkerWebViewExtension.register()" in src).toBe(true)
            expect("com.nexustools.genericui.ext.pushnotifications.webview.PushNotificationsWebViewExtension.register()" in src).toBe(true)
        }
    }

    it("gates Wave 4 device and media companions off by default and wires bidirectional opt-in and explicit disable", timeoutMs = 30_000L) {
        val spec = GenericUiWebViewExtensionSpec()
        expect(spec.enableLocation).toBe(false)
        expect(spec.enableBluetooth).toBe(false)
        expect(spec.enableUsb).toBe(false)
        expect(spec.enableMediaCapture).toBe(false)
        expect(spec.enableSpeech2Text).toBe(false)

        val bareCfg = GenericUiExtensionsConfig().apply { webView() }
        val bareWinMods = bareCfg.enabledExtensionModulePathsForTarget(GenericUiVariantScope.WINDOWS)
        for (mod in listOf(
            ":extensions:ui:webview:location",
            ":extensions:ui:webview:bluetooth",
            ":extensions:ui:webview:usb",
            ":extensions:media:capture",
            ":extensions:media:capture:webview",
            ":extensions:media:speech2text",
            ":extensions:media:speech2text:webview"
        )) {
            expect(mod in bareWinMods).toBe(false)
        }

        // Opt-in via webView { enableLocation = true, ... } auto-includes KNode device extensions + :webview on Desktop only
        val optInGui = GenericUiExtension().apply {
            backends.all()
            extensions {
                webView {
                    enableLocation = true
                    enableBluetooth = true
                    enableUsb = true
                    enableMediaCapture = true
                    enableSpeech2Text = true
                }
            }
        }
        optInGui.syncKNodeConfiguration(isConsumerApp = true)
        val optInCfg = optInGui.extensions
        val optInWinMods = optInCfg.enabledExtensionModulePathsForTarget(GenericUiVariantScope.WINDOWS)
        for (mod in listOf(
            ":extensions:ui:webview:location",
            ":extensions:ui:webview:bluetooth",
            ":extensions:ui:webview:usb",
            ":extensions:media:capture",
            ":extensions:media:capture:webview",
            ":extensions:media:speech2text",
            ":extensions:media:speech2text:webview"
        )) {
            expect(mod in optInWinMods).toBe(true)
        }
        expect(":extensions:location" in optInGui.knode.extensions.enabledExtensionModulePaths()).toBe(true)
        expect(":extensions:bluetooth" in optInGui.knode.extensions.enabledExtensionModulePaths()).toBe(true)
        expect(":extensions:usb" in optInGui.knode.extensions.enabledExtensionModulePaths()).toBe(true)
        expect(":extensions:ui:webview:location" in optInCfg.enabledExtensionModulePathsForTarget(GenericUiVariantScope.ANDROID)).toBe(false)
        expect(":extensions:media:speech2text:webview" in optInCfg.enabledExtensionModulePathsForTarget(GenericUiVariantScope.WEB)).toBe(false)

        val optInCalls = optInCfg.providerInstallerCallsForBackend(GenericUiVariantScope.WINDOWS)
        expect("com.nexustools.genericui.ext.webview.location.LocationWebViewExtension.register()" in optInCalls).toBe(true)
        expect("com.nexustools.genericui.ext.webview.bluetooth.BluetoothWebViewExtension.register()" in optInCalls).toBe(true)
        expect("com.nexustools.genericui.ext.webview.usb.UsbWebViewExtension.register()" in optInCalls).toBe(true)
        expect("com.nexustools.genericui.ext.capture.webview.MediaCaptureWebViewExtension.register()" in optInCalls).toBe(true)
        expect("com.nexustools.genericui.ext.speech2text.webview.Speech2TextWebViewExtension.register()" in optInCalls).toBe(true)

        // Bidirectional opt-in + explicit disable override
        val biGui = GenericUiExtension().apply {
            backends.all()
            knode.extensions.bluetooth()
            extensions {
                speech2text()
                webView {
                    enableSpeech2Text = false
                }
            }
        }
        biGui.syncKNodeConfiguration(isConsumerApp = true)
        val biWinMods = biGui.extensions.enabledExtensionModulePathsForTarget(GenericUiVariantScope.WINDOWS)
        expect(":extensions:bluetooth" in biGui.knode.extensions.enabledExtensionModulePaths()).toBe(true)
        expect(":extensions:ui:webview:bluetooth" in biWinMods).toBe(true)
        expect(":extensions:media:speech2text" in biWinMods).toBe(true)
        expect(":extensions:media:speech2text:webview" in biWinMods).toBe(false)
    }

    it("gates Wave 5 webrtc xr webauthn and payments companions off by default and wires bidirectional opt-in and explicit disable", timeoutMs = 30_000L) {
        val spec = GenericUiWebViewExtensionSpec()
        expect(spec.enableWebRtc).toBe(false)
        expect(spec.enableXr).toBe(false)
        expect(spec.enableWebAuthn).toBe(false)
        expect(spec.enablePayments).toBe(false)

        val bareCfg = GenericUiExtensionsConfig().apply { webView() }
        val bareWinMods = bareCfg.enabledExtensionModulePathsForTarget(GenericUiVariantScope.WINDOWS)
        for (mod in listOf(
            ":extensions:ui:webview:webrtc",
            ":extensions:graphics:xr",
            ":extensions:graphics:xr:webview",
            ":extensions:ui:webview:webauthn",
            ":extensions:system:payments",
            ":extensions:system:payments:webview"
        )) {
            expect(mod in bareWinMods).toBe(false)
        }

        val optInGui = GenericUiExtension().apply {
            backends.all()
            extensions {
                webView {
                    enableWebRtc = true
                    enableXr = true
                    enableWebAuthn = true
                    enablePayments = true
                }
            }
        }
        optInGui.syncKNodeConfiguration(isConsumerApp = true)
        val optInCfg = optInGui.extensions
        val optInWinMods = optInCfg.enabledExtensionModulePathsForTarget(GenericUiVariantScope.WINDOWS)
        for (mod in listOf(
            ":extensions:ui:webview:webrtc",
            ":extensions:graphics:xr",
            ":extensions:graphics:xr:webview",
            ":extensions:ui:webview:webauthn",
            ":extensions:system:payments",
            ":extensions:system:payments:webview"
        )) {
            expect(mod in optInWinMods).toBe(true)
        }
        expect(":extensions:webrtc" in optInGui.knode.extensions.enabledExtensionModulePaths()).toBe(true)
        expect(":extensions:webauthn" in optInGui.knode.extensions.enabledExtensionModulePaths()).toBe(true)
        expect(":extensions:ui:webview:webrtc" in optInCfg.enabledExtensionModulePathsForTarget(GenericUiVariantScope.ANDROID)).toBe(false)
        expect(":extensions:ui:webview:webauthn" in optInCfg.enabledExtensionModulePathsForTarget(GenericUiVariantScope.ANDROID)).toBe(false)
        expect(":extensions:graphics:xr:webview" in optInCfg.enabledExtensionModulePathsForTarget(GenericUiVariantScope.WEB)).toBe(false)

        val optInCalls = optInCfg.providerInstallerCallsForBackend(GenericUiVariantScope.WINDOWS)
        expect("com.nexustools.genericui.ext.webview.webrtc.WebRtcWebViewExtension.register()" in optInCalls).toBe(true)
        expect("com.nexustools.genericui.ext.xr.webview.XrWebViewExtension.register()" in optInCalls).toBe(true)
        expect("com.nexustools.genericui.ext.webview.webauthn.WebAuthnWebViewExtension.register()" in optInCalls).toBe(true)
        expect("com.nexustools.genericui.ext.payments.webview.PaymentsWebViewExtension.register()" in optInCalls).toBe(true)

        val optInCtx = ExtensionBuildContext(
            projectRootDir = java.io.File("."),
            projectName = "wave5",
            appId = "com.example.wave5",
            appName = "Wave5",
            appVersion = "1.0.0",
            baseName = "wave5",
            generatedPackageName = "com.example.wave5.generated",
            enabledExtensionModulePaths = optInWinMods.toSet(),
            extensionOptions = optInCfg.extensionOptions.toMap()
        )
        val optInContrib = WebViewExtensionContributor.contributeDesktop(optInCtx)
        expect(optInContrib).toBeNotNull()
        val workerSources = optInContrib!!.generatedSources.map { it.sourceCode }
        expect(workerSources.isNotEmpty()).toBe(true)
        for (src in workerSources) {
            expect("com.nexustools.genericui.ext.webview.webrtc.WebRtcWebViewExtension.register()" in src).toBe(true)
            expect("com.nexustools.genericui.ext.xr.webview.XrWebViewExtension.register()" in src).toBe(true)
            expect("com.nexustools.genericui.ext.webview.webauthn.WebAuthnWebViewExtension.register()" in src).toBe(true)
            expect("com.nexustools.genericui.ext.payments.webview.PaymentsWebViewExtension.register()" in src).toBe(true)
        }

        val biGui = GenericUiExtension().apply {
            backends.all()
            knode.extensions.webrtc()
            knode.extensions.webauthn()
            extensions {
                xr()
                payments()
                webView {
                    enablePayments = false
                }
            }
        }
        biGui.syncKNodeConfiguration(isConsumerApp = true)
        val biWinMods = biGui.extensions.enabledExtensionModulePathsForTarget(GenericUiVariantScope.WINDOWS)
        expect(":extensions:webrtc" in biGui.knode.extensions.enabledExtensionModulePaths()).toBe(true)
        expect(":extensions:ui:webview:webrtc" in biWinMods).toBe(true)
        expect(":extensions:graphics:xr" in biWinMods).toBe(true)
        expect(":extensions:graphics:xr:webview" in biWinMods).toBe(true)
        expect(":extensions:webauthn" in biGui.knode.extensions.enabledExtensionModulePaths()).toBe(true)
        expect(":extensions:ui:webview:webauthn" in biWinMods).toBe(true)
        expect(":extensions:system:payments" in biWinMods).toBe(true)
        expect(":extensions:system:payments:webview" in biWinMods).toBe(false)
    }
}
