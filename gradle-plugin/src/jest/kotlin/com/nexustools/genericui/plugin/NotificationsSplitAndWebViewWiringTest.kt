package com.nexustools.genericui.plugin

import com.nexustools.genericui.plugin.spi.ExtensionBuildContext
import com.nexustools.genericui.plugin.spi.GenericUiExtensionContributorRegistry
import com.nexustools.genericui.plugin.spi.NotificationsExtensionContributor
import com.nexustools.genericui.plugin.spi.ServiceNotificationsExtensionContributor
import com.nexustools.genericui.plugin.spi.ServiceWorkerExtensionContributor
import com.nexustools.genericui.plugin.spi.WebViewExtensionContributor
import com.nexustools.knode.gradle.KNodeExtensionsConfig
import com.nexustools.knode.gradle.KNodeTargetScope
import com.nexustools.knode.gradle.spi.KNodeExtensionBuildContext
import com.nexustools.knode.jest.dsl.JestSuite
import com.nexustools.knode.jest.dsl.JestSuiteNode
import com.nexustools.knode.jest.dsl.jestSuite
import org.gradle.api.GradleException
import org.gradle.testfixtures.ProjectBuilder
import java.io.File
import java.nio.file.Files

@JestSuite
val notificationsSplitAndWebViewWiringSuite: JestSuiteNode = jestSuite("NotificationsSplitAndWebViewWiringTest") {

    it("notifications extension has zero serviceworker or ipc deps works on ios and contributes android action receiver", timeoutMs = 30_000L) {
        val cfg = GenericUiExtensionsConfig()
        cfg.notifications {
            defaultChannelId = "custom.channel"
            defaultChannelName = "Custom Alerts"
        }

        expect(cfg.notificationsEnabled).toBe(true)
        expect(cfg.serviceWorkerEnabled).toBe(false)
        expect(cfg.serviceNotificationsEnabled).toBe(false)
        expect(cfg.enabledExtensionModulePaths()).toEqual(listOf(":extensions:system:notifications"))

        for (scope in listOf(
            GenericUiVariantScope.WINDOWS,
            GenericUiVariantScope.MACOS,
            GenericUiVariantScope.ANDROID,
            GenericUiVariantScope.IOS,
            GenericUiVariantScope.IPADOS,
            GenericUiVariantScope.WEB
        )) {
            val mods = cfg.enabledExtensionModulePathsForTarget(scope)
            expect(":extensions:system:notifications" in mods).toBe(true)
            expect(":extensions:system:serviceworker" in mods).toBe(false)
            expect(":extensions:system:servicenotifications" in mods).toBe(false)
            val calls = cfg.providerInstallerCallsForBackend(scope)
            expect(
                calls.any {
                    it.contains("com.nexustools.genericui.ext.notifications.NotificationsExtension.install(") &&
                        it.contains("NotificationOptions(") &&
                        it.contains("\"custom.channel\"") &&
                        it.contains("\"Custom Alerts\"")
                }
            ).toBe(true)
            expect(calls.any { it.contains("ServiceWorkerExtension") || it.contains("ServiceNotificationsExtension") }).toBe(false)
        }

        val tempDir = Files.createTempDirectory("genericui-notif-only-").toFile()
        try {
            val knodeCtx = KNodeExtensionBuildContext(
                projectRootDir = tempDir,
                projectName = "notif",
                appId = "com.example.notif",
                appName = "NotifApp",
                appVersion = "1.0.0",
                baseName = "notif",
                generatedPackageName = "com.example.notif.generated",
                enabledExtensionModulePaths = setOf(NotificationsExtensionContributor.NOTIFICATIONS_MODULE_PATH),
                extensionOptions = cfg.extensionOptions.toMap()
            )
            expect(NotificationsExtensionContributor.requiredBuiltinModules(knodeCtx).isEmpty()).toBe(true)
            expect(NotificationsExtensionContributor.annotationScanSpecs.isEmpty()).toBe(true)

            val extCtx = ExtensionBuildContext(
                projectRootDir = tempDir,
                projectName = "notif",
                appId = "com.example.notif",
                appName = "NotifApp",
                appVersion = "1.0.0",
                baseName = "notif",
                generatedPackageName = "com.example.notif.generated",
                enabledExtensionModulePaths = setOf(NotificationsExtensionContributor.NOTIFICATIONS_MODULE_PATH),
                extensionOptions = cfg.extensionOptions.toMap()
            )
            expect(ServiceWorkerExtensionContributor.contributeDesktop(extCtx)).toBeNull()
            expect(ServiceWorkerExtensionContributor.contributeAndroid(extCtx, null)).toBeNull()

            val androidContrib = NotificationsExtensionContributor.contributeAndroid(extCtx, null)
            expect(androidContrib).toBeNotNull()
            val manifest = androidContrib!!.manifestContribution
            expect("android.permission.POST_NOTIFICATIONS" in manifest.permissions).toBe(true)
            val receiver = manifest.receivers.single()
            expect(receiver.className).toEqual("com.nexustools.genericui.ext.notifications.AndroidNotificationActionReceiver")
            expect(receiver.exported).toBe(false)
            expect(receiver.enabled).toBe(true)
            val actions = receiver.intentFilters.flatMap { it.actions }.toSet()
            expect(actions).toEqual(
                setOf(
                    "com.nexustools.genericui.ext.notifications.ACTION_CLICK",
                    "com.nexustools.genericui.ext.notifications.ACTION_BUTTON",
                    "com.nexustools.genericui.ext.notifications.ACTION_DISMISS"
                )
            )
        } finally {
            tempDir.deleteRecursively()
        }
    }

    it("serviceNotifications requires notifications serviceworker ipc validates poller emits sw and android init and omits ios", timeoutMs = 30_000L) {
        val tempDir = Files.createTempDirectory("genericui-svc-notif-").toFile()
        try {
            val commonDir = File(tempDir, "src/commonMain/kotlin/com/example/poller").apply { mkdirs() }
            File(commonDir, "MainFrag.kt").writeText(
                """
                package com.example.poller
                import com.nexustools.genericui.component.fragment.Fragment
                import com.nexustools.genericui.component.fragment.MainAppFragment
                @MainAppFragment
                class MainFrag : Fragment()
                """.trimIndent()
            )
            File(commonDir, "FeedPoller.kt").writeText(
                """
                package com.example.poller
                import com.nexustools.genericui.ext.servicenotifications.MainNotificationPoller
                @MainNotificationPoller
                class FeedPoller
                """.trimIndent()
            )

            val project = ProjectBuilder.builder().withProjectDir(tempDir).withName("pollerapp").build()
            project.group = "com.example.poller"
            project.pluginManager.apply("com.nexustools.genericui")
            val ext = project.extensions.getByType(GenericUiExtension::class.java)
            ext.application {
                appId = "com.example.poller"
                appName = "PollerApp"
                baseName = "pollerapp"
            }
            ext.backends {
                windows()
                swing { enabled = true }
                android()
                ios()
                ipados()
                web()
            }
            ext.extensions {
                serviceNotifications {
                    pollIntervalMs = 45_000L
                    autoStart = false
                    defaultChannelId = "feed.updates"
                    defaultChannelName = "Feed Updates"
                }
            }
            (project as org.gradle.api.internal.project.ProjectInternal).evaluate()

            expect(ext.extensions.serviceNotificationsEnabled).toBe(true)
            expect(ext.extensions.notificationsEnabled).toBe(true)
            expect(ext.extensions.serviceWorkerEnabled).toBe(true)
            expect(ext.knode.extensions.ipcEnabled).toBe(true)
            expect(KNodeExtensionsConfig.MODULE_IPC in ext.knode.extensions.enabledExtensionModulePaths()).toBe(true)

            val commonMods = ext.extensions.enabledExtensionModulePaths()
            expect(":extensions:system:notifications" in commonMods).toBe(true)
            expect(":extensions:system:servicenotifications" in commonMods).toBe(true)
            expect(":extensions:system:serviceworker" in commonMods).toBe(true)

            val knodeCtx = KNodeExtensionBuildContext(
                projectRootDir = tempDir,
                projectName = "pollerapp",
                appId = "com.example.poller",
                appName = "PollerApp",
                appVersion = "1.0.0",
                baseName = "pollerapp",
                generatedPackageName = "com.example.poller.generated",
                enabledExtensionModulePaths = commonMods.toSet(),
                extensionOptions = GenericUiGradlePlugin.buildPluginExtensionOptionsStatic(ext)
            )
            expect(ServiceNotificationsExtensionContributor.requiredBuiltinModules(knodeCtx)).toEqual(listOf("http", "https", "url"))

            val scanSpecs = GenericUiExtensionContributorRegistry.allAnnotationScanSpecs(commonMods.toSet(), tempDir)
            val symbols = GenericUiFragmentScanner.scanProjectSymbols(tempDir, scanSpecs)
            expect(symbols.any { it.qualifiedName == "com.example.poller.FeedPoller" }).toBe(true)

            val extCtx = ExtensionBuildContext(
                projectRootDir = tempDir,
                projectName = "pollerapp",
                appId = "com.example.poller",
                appName = "PollerApp",
                appVersion = "1.0.0",
                baseName = "pollerapp",
                generatedPackageName = "com.example.poller.generated",
                enabledExtensionModulePaths = commonMods.toSet(),
                discoveredFragments = GenericUiFragmentScanner.scanProject(tempDir),
                discoveredSymbols = symbols,
                extensionOptions = GenericUiGradlePlugin.buildPluginExtensionOptionsStatic(ext)
            )
            GenericUiExtensionContributorRegistry.validateActiveContributors(extCtx, symbols)

            // Honest iOS/iPadOS omission for ServiceNotifications while keeping NotificationsExtension
            expect(ServiceNotificationsExtensionContributor.providerInstallerCalls(GenericUiVariantScope.IOS, extCtx).isEmpty()).toBe(true)
            expect(ServiceNotificationsExtensionContributor.providerInstallerCalls(GenericUiVariantScope.IPADOS, extCtx).isEmpty()).toBe(true)
            expect(NotificationsExtensionContributor.providerInstallerCalls(GenericUiVariantScope.IOS, extCtx).isNotEmpty()).toBe(true)

            val winCalls = ServiceNotificationsExtensionContributor.providerInstallerCalls(GenericUiVariantScope.WINDOWS, extCtx)
            expect(winCalls.any { it.contains("ServiceNotificationsExtension.install(") && it.contains("pollIntervalMs = 45000L") && it.contains("autoStart = false") }).toBe(true)
            expect(winCalls.any { it.contains("ServiceNotificationsExtension.registerPollerFactory { com.example.poller.FeedPoller() }") }).toBe(true)

            // Composite worker fallback emits secondary -sw mains and Android service with BOTH notifications + servicenotifications init calls
            val desktopContrib = ServiceWorkerExtensionContributor.contributeDesktop(extCtx)
            expect(desktopContrib).toBeNotNull()
            val winSwSrc = desktopContrib!!.generatedSources.first { it.relativeFilePath.endsWith("GeneratedWindowsServiceWorkerMain.kt") }.sourceCode
            val swingSwSrc = desktopContrib.generatedSources.first { it.relativeFilePath.endsWith("GeneratedSwingServiceWorkerMain.kt") }.sourceCode
            for (src in listOf(winSwSrc, swingSwSrc)) {
                expect(src.contains("NotificationsExtension.install(")).toBe(true)
                expect(src.contains("ServiceNotificationsExtension.install(")).toBe(true)
                expect(src.contains("ServiceNotificationsExtension.registerPollerFactory { com.example.poller.FeedPoller() }")).toBe(true)
            }

            val androidContrib = ServiceWorkerExtensionContributor.contributeAndroid(extCtx, null)
            expect(androidContrib).toBeNotNull()
            val androidSvcSrc = androidContrib!!.generatedSources.first { it.relativeFilePath.endsWith("GeneratedAndroidServiceWorkerService.kt") }.sourceCode
            expect(androidSvcSrc.contains("NotificationsExtension.install(")).toBe(true)
            expect(androidSvcSrc.contains("ServiceNotificationsExtension.install(")).toBe(true)
            expect(androidSvcSrc.contains("ServiceNotificationsExtension.registerPollerFactory { com.example.poller.FeedPoller() }")).toBe(true)

            // Validation rejects non-zero-arg @MainNotificationPoller
            val badArgDir = Files.createTempDirectory("genericui-svc-notif-bad-").toFile()
            try {
                File(badArgDir, "src/commonMain/kotlin/bad/BadPoller.kt").apply { parentFile.mkdirs() }.writeText(
                    """
                    package bad
                    import com.nexustools.genericui.ext.servicenotifications.MainNotificationPoller
                    @MainNotificationPoller
                    class BadPoller(val token: String)
                    """.trimIndent()
                )
                val badSyms = GenericUiFragmentScanner.scanProjectSymbols(badArgDir, scanSpecs)
                var err: GradleException? = null
                try {
                    ServiceNotificationsExtensionContributor.validate(extCtx.copy(projectRootDir = badArgDir, discoveredSymbols = badSyms), badSyms)
                } catch (e: GradleException) {
                    err = e
                }
                expect(err).toBeNotNull()
            } finally {
                badArgDir.deleteRecursively()
            }
        } finally {
            tempDir.deleteRecursively()
        }
    }

    it("webview lightweight defaults opt outs opt ins bidirectional pairing and native rank 11 work end to end", timeoutMs = 30_000L) {
        // 1. Bare webView() keeps heavy features off, gpuProcess and svg on, and does NOT require KNode websockets
        val bareProject = ProjectBuilder.builder().withName("bare-wv").build()
        bareProject.pluginManager.apply("com.nexustools.genericui")
        val bareExt = bareProject.extensions.getByType(GenericUiExtension::class.java)
        bareExt.configureMultiplatformTargets = false
        bareExt.backends { all() }
        bareExt.extensions {
            webView()
        }
        (bareProject as org.gradle.api.internal.project.ProjectInternal).evaluate()

        expect(KNodeExtensionsConfig.MODULE_WEBSOCKETS_CLIENT in bareExt.knode.extensions.enabledExtensionModulePaths()).toBe(false)
        val bareWinMods = bareExt.extensions.enabledExtensionModulePathsForTarget(GenericUiVariantScope.WINDOWS)
        expect(":extensions:graphics:gpuprocess" in bareWinMods).toBe(true)
        expect(":extensions:graphics:svg" in bareWinMods).toBe(true)
        expect(":extensions:graphics:svg:webview" in bareWinMods).toBe(true)
        expect(":extensions:graphics:canvas2d" in bareWinMods).toBe(true)
        expect(":extensions:media:media" in bareWinMods).toBe(false)
        expect(":extensions:media:media:webview" in bareWinMods).toBe(false)
        expect(":extensions:graphics:canvas3d" in bareWinMods).toBe(false)
        expect(":extensions:graphics:canvas3d:webview" in bareWinMods).toBe(false)
        expect(":extensions:ui:webview:websockets" in bareWinMods).toBe(false)
        expect(":extensions:system:notifications" in bareWinMods).toBe(false)
        expect(":extensions:system:notifications:webview" in bareWinMods).toBe(false)
        expect(":extensions:game:gamepad:webview" in bareWinMods).toBe(false)
        expect(":extensions:media:text2speech:webview" in bareWinMods).toBe(false)
        expect(":extensions:system:serviceworker:webview" in bareWinMods).toBe(false)
        expect(":extensions:system:pushnotifications:webview" in bareWinMods).toBe(false)

        // 2. Opt-outs: enableSvg = false, enableGpuProcess = false, and gpuProcess(false)
        val optOutSvgGpu = GenericUiExtensionsConfig().apply {
            webView {
                enableSvg = false
                enableGpuProcess = false
            }
        }
        val optOutWinMods = optOutSvgGpu.enabledExtensionModulePathsForTarget(GenericUiVariantScope.WINDOWS)
        expect(":extensions:graphics:svg" in optOutWinMods).toBe(false)
        expect(":extensions:graphics:svg:webview" in optOutWinMods).toBe(false)
        expect(":extensions:graphics:gpuprocess" in optOutWinMods).toBe(false)

        val gpuProcessFalseCfg = GenericUiExtensionsConfig().apply {
            webView()
            gpuProcess(false)
        }
        expect(":extensions:graphics:gpuprocess" in gpuProcessFalseCfg.enabledExtensionModulePathsForTarget(GenericUiVariantScope.WINDOWS)).toBe(false)

        // 3. Opt-ins on webView { ... } auto-add GenericUI, KNode websockets, and companion modules
        val optInProject = ProjectBuilder.builder().withName("optin-wv").build()
        optInProject.pluginManager.apply("com.nexustools.genericui")
        val optInExt = optInProject.extensions.getByType(GenericUiExtension::class.java)
        optInExt.configureMultiplatformTargets = false
        optInExt.backends { all() }
        optInExt.extensions {
            webView {
                enableMedia = true
                enableWebGL = true
                enableWebSockets = true
                enableNotifications = true
            }
        }
        (optInProject as org.gradle.api.internal.project.ProjectInternal).evaluate()

        expect(KNodeExtensionsConfig.MODULE_WEBSOCKETS_CLIENT in optInExt.knode.extensions.enabledExtensionModulePaths()).toBe(true)
        val optInWinMods = optInExt.extensions.enabledExtensionModulePathsForTarget(GenericUiVariantScope.WINDOWS)
        expect(":extensions:media:media" in optInWinMods).toBe(true)
        expect(":extensions:media:media:webview" in optInWinMods).toBe(true)
        expect(":extensions:graphics:canvas3d" in optInWinMods).toBe(true)
        expect(":extensions:graphics:canvas3d:webview" in optInWinMods).toBe(true)
        expect(":extensions:ui:webview:websockets" in optInWinMods).toBe(true)
        expect(":extensions:system:notifications" in optInWinMods).toBe(true)
        expect(":extensions:system:notifications:webview" in optInWinMods).toBe(true)

        val optInCalls = optInExt.extensions.providerInstallerCallsForBackend(GenericUiVariantScope.WINDOWS)
        expect("com.nexustools.genericui.ext.media.webview.MediaWebViewExtension.register()" in optInCalls).toBe(true)
        expect("com.nexustools.genericui.ext.canvas3d.webview.Canvas3DWebViewExtension.register()" in optInCalls).toBe(true)
        expect("com.nexustools.genericui.ext.svg.webview.SvgWebViewExtension.register()" in optInCalls).toBe(true)
        expect("com.nexustools.genericui.ext.webview.websockets.WebSocketsWebViewExtension.register()" in optInCalls).toBe(true)
        expect("com.nexustools.genericui.ext.notifications.webview.NotificationsWebViewExtension.register()" in optInCalls).toBe(true)

        // 4. Bidirectional pairing: enabling sibling GenericUI / KNode extension enables WebView companion
        val biProject = ProjectBuilder.builder().withName("bi-wv").build()
        biProject.pluginManager.apply("com.nexustools.genericui")
        val biExt = biProject.extensions.getByType(GenericUiExtension::class.java)
        biExt.configureMultiplatformTargets = false
        biExt.backends { all() }
        biExt.knode {
            extensions {
                websockets()
            }
        }
        biExt.extensions {
            webView()
            media()
            notifications()
        }
        (biProject as org.gradle.api.internal.project.ProjectInternal).evaluate()

        val biWinMods = biExt.extensions.enabledExtensionModulePathsForTarget(GenericUiVariantScope.WINDOWS)
        expect(":extensions:media:media:webview" in biWinMods).toBe(true)
        expect(":extensions:system:notifications:webview" in biWinMods).toBe(true)
        expect(":extensions:ui:webview:websockets" in biWinMods).toBe(true)
        val biWinCalls = biExt.extensions.providerInstallerCallsForBackend(GenericUiVariantScope.WINDOWS)
        expect("com.nexustools.genericui.ext.media.webview.MediaWebViewExtension.register()" in biWinCalls).toBe(true)
        expect("com.nexustools.genericui.ext.notifications.webview.NotificationsWebViewExtension.register()" in biWinCalls).toBe(true)
        expect("com.nexustools.genericui.ext.webview.websockets.WebSocketsWebViewExtension.register()" in biWinCalls).toBe(true)

        // 5. Explicit = false opt-out overrides bidirectional pairing
        val biOptOutProject = ProjectBuilder.builder().withName("bi-optout-wv").build()
        biOptOutProject.pluginManager.apply("com.nexustools.genericui")
        val biOptOutExt = biOptOutProject.extensions.getByType(GenericUiExtension::class.java)
        biOptOutExt.configureMultiplatformTargets = false
        biOptOutExt.backends { all() }
        biOptOutExt.knode {
            extensions {
                websockets()
            }
        }
        biOptOutExt.extensions {
            webView {
                enableMedia = false
                enableWebSockets = false
                enableNotifications = false
            }
            media()
            notifications()
        }
        (biOptOutProject as org.gradle.api.internal.project.ProjectInternal).evaluate()

        expect(KNodeExtensionsConfig.MODULE_WEBSOCKETS_CLIENT in biOptOutExt.knode.extensions.enabledExtensionModulePaths()).toBe(true)
        val biOptOutMods = biOptOutExt.extensions.enabledExtensionModulePathsForTarget(GenericUiVariantScope.WINDOWS)
        expect(":extensions:media:media" in biOptOutMods).toBe(true)
        expect(":extensions:system:notifications" in biOptOutMods).toBe(true)
        expect(":extensions:media:media:webview" in biOptOutMods).toBe(false)
        expect(":extensions:ui:webview:websockets" in biOptOutMods).toBe(false)
        expect(":extensions:system:notifications:webview" in biOptOutMods).toBe(false)

        // 6. Native shared library catalog assigns rank 11 (after tier-10 ext libs) to -webview and -websockets
        expect(
            GenericUiNativeSharedLibraryCatalog.classifyKlibGroup(
                "com.nexustools.genericui.extensions.media.media:webview",
                "linux_x64",
                "gtk"
            )
        ).toEqual("genericui-ext-media-webview")
        expect(
            GenericUiNativeSharedLibraryCatalog.classifyKlibGroup(
                "com.nexustools.genericui.extensions.ui.webview:websockets",
                "linux_x64",
                "gtk"
            )
        ).toEqual("genericui-ext-webview-websockets")

        val tempRoot = Files.createTempDirectory("genericui-rank11-").toFile()
        try {
            fun klibDir(name: String, uniqueNameEscaped: String): File {
                val d = File(tempRoot, name)
                File(d, "default/manifest").apply { parentFile.mkdirs() }.writeText(
                    "unique_name=$uniqueNameEscaped\ndepends=stdlib\nnative_targets=linux_x64\n",
                    Charsets.UTF_8
                )
                return d
            }
            val stdlibKlib = klibDir("stdlib", "stdlib")
            val mediaKlib = klibDir("media", "com.nexustools.genericui.extensions.media\\:media")
            val webviewKlib = klibDir("webview", "com.nexustools.genericui.extensions.ui\\:webview")
            val mediaWebViewKlib = klibDir("media-wv", "com.nexustools.genericui.extensions.media.media\\:webview")
            val webSocketsWvKlib = klibDir("ws-wv", "com.nexustools.genericui.extensions.ui.webview\\:websockets")
            val testsKlib = klibDir("tests", "com.nexustools.genericui\\:tests")

            val plan = GenericUiNativeSharedLibraryCatalog.planSharedLibraries(
                libraryFiles = listOf(testsKlib, webSocketsWvKlib, mediaWebViewKlib, webviewKlib, mediaKlib, stdlibKlib),
                konanTargetName = "linux_x64",
                backendVariant = "gtk"
            )
            val orderedIds = plan.groupsOrdered.map { it.groupId }
            expect(orderedIds.indexOf("genericui-ext-media") < orderedIds.indexOf("genericui-ext-media-webview")).toBe(true)
            expect(orderedIds.indexOf("genericui-ext-webview") < orderedIds.indexOf("genericui-ext-webview-websockets")).toBe(true)
            expect(orderedIds.indexOf("genericui-ext-media-webview") < orderedIds.indexOf("genericui-tests")).toBe(true)
            expect(orderedIds.indexOf("genericui-ext-webview-websockets") < orderedIds.indexOf("genericui-tests")).toBe(true)
        } finally {
            tempRoot.deleteRecursively()
        }
    }
}
