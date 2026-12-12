package com.nexustools.genericui.plugin

import com.nexustools.genericui.plugin.spi.ExtensionAnnotationScanSpec
import com.nexustools.knode.gradle.KNodeExtensionsConfig
import com.nexustools.knode.jest.dsl.JestSuite
import com.nexustools.knode.jest.dsl.JestSuiteNode
import com.nexustools.knode.jest.dsl.expect
import com.nexustools.knode.jest.dsl.jestSuite
import org.gradle.api.Action
import org.gradle.api.GradleException
import java.io.File
import java.nio.file.Files

@JestSuite
val wave12DslConfigsAndSpecsSuite: JestSuiteNode = jestSuite("Wave12 DSL Configs, Specs & Fragment Scanner Coverage") {

    it("GenericUiBackendsConfig covers properties, setters, overloads, callbacks, and module tier flags") {
        val backends = GenericUiBackendsConfig()
        var changeCalls = 0
        expect(backends.webManifest.enabled).toBe(false)

        backends.desktopEnabled = true
        expect(backends.desktopEnabled).toBe(true)
        backends.mobileEnabled = true
        expect(backends.mobileEnabled).toBe(true)
        backends.cursesEnabled = true
        expect(backends.cursesEnabled).toBe(true)

        backends.onChanged = { changeCalls++ }
        expect(backends.onChanged != null).toBe(true)

        backends.jvmEnabled = true
        expect(backends.jvmEnabled).toBe(true)
        expect(backends.desktopJvmEnabled).toBe(true)
        expect(backends.swingConfig.enabled).toBe(true)

        backends.desktopJvmEnabled = false
        expect(backends.jvmEnabled).toBe(false)
        expect(backends.desktopJvmEnabled).toBe(false)
        expect(backends.swingConfig.enabled).toBe(false)

        backends.gtkEnabled = true
        backends.kdeEnabled = true
        backends.linuxEnabled = true
        expect(backends.linuxEnabled).toBe(true)
        backends.linuxEnabled = false
        expect(backends.gtkEnabled).toBe(false)
        expect(backends.kdeEnabled).toBe(false)

        backends.desktop()
        expect(backends.desktopEnabled).toBe(true)
        backends.desktop(false)
        expect(backends.desktopEnabled).toBe(false)

        backends.mobile()
        expect(backends.mobileEnabled).toBe(true)
        backends.mobile(false)
        expect(backends.mobileEnabled).toBe(false)

        backends.desktopJvm(true)
        expect(backends.swingConfig.enabled).toBe(true)
        backends.desktopJvm(false)

        backends.mac()
        expect(backends.macosEnabled).toBe(true)
        backends.mac(false)
        expect(backends.macosEnabled).toBe(false)

        backends.linux(true)
        expect(backends.gtkEnabled).toBe(true)
        expect(backends.kdeEnabled).toBe(true)
        // linux(true) again when gtk/kde already true
        backends.linux(true)
        expect(backends.requiresLinuxCommonModule).toBe(true)
        backends.linux(false)
        expect(backends.requiresLinuxCommonModule).toBe(false)

        backends.kde(true)
        expect(backends.requiresLinuxCommonModule).toBe(true)
        backends.kde(false)

        backends.ipad()
        expect(backends.ipadosEnabled).toBe(true)
        backends.ipad(false)
        expect(backends.ipadosEnabled).toBe(false)

        backends.web(Action {
            shortName = "W12"
        })
        expect(backends.webEnabled).toBe(true)
        expect(backends.webManifest.shortName).toBe("W12")

        backends.allDesktopExceptSwing()
        expect(backends.windowsEnabled).toBe(true)
        expect(backends.macosEnabled).toBe(true)
        expect(backends.gtkEnabled).toBe(true)
        expect(backends.kdeEnabled).toBe(true)
        expect(backends.swingConfig.enabled).toBe(false)
        expect(backends.requiresSharedSystemModule).toBe(true)
        expect(changeCalls > 0).toBe(true)

        val noCallbackBackends = GenericUiBackendsConfig()
        noCallbackBackends.desktop(true)
        noCallbackBackends.mobile(true)
        noCallbackBackends.web(Action { shortName = "NoCb" })
        noCallbackBackends.linux(false)
        expect(noCallbackBackends.onChanged == null).toBe(true)
    }

    it("GenericUiSourceSetsConfig covers all alias properties and maybeCreate branch mappings") {
        val ss = GenericUiSourceSetsConfig()
        expect(ss.commonMain).toBe(ss.common)
        expect(ss.commonTest.name).toBe("commonTest")
        expect(ss.webMain).toBe(ss.web)
        expect(ss.systemCommon.name).toBe("systemCommon")
        expect(ss.systemMain).toBe(ss.systemCommon)
        expect(ss.systemTest.name).toBe("systemTest")
        expect(ss.appleCommon.name).toBe("appleMain")
        expect(ss.appleMain).toBe(ss.appleCommon)
        expect(ss.appleTest.name).toBe("appleTest")
        expect(ss.jvmCommon.name).toBe("jvmCommon")
        expect(ss.jvmCommonTest.name).toBe("jvmCommonTest")
        expect(ss.desktopCommon.name).toBe("desktopCommon")
        expect(ss.desktopMain).toBe(ss.desktopCommon)
        expect(ss.desktopTest.name).toBe("desktopTest")
        expect(ss.swingMain).toBe(ss.swing)
        expect(ss.swingTest.name).toBe("swingTest")
        expect(ss.windowsMain).toBe(ss.windows)
        expect(ss.windowsTest.name).toBe("windowsTest")
        expect(ss.macMain).toBe(ss.mac)
        expect(ss.macosMain).toBe(ss.mac)
        expect(ss.macTest.name).toBe("macTest")
        expect(ss.macosTest).toBe(ss.macTest)
        expect(ss.linuxCommon.name).toBe("linuxCommon")
        expect(ss.linuxMain).toBe(ss.linuxCommon)
        expect(ss.linuxTest.name).toBe("linuxTest")
        expect(ss.gtk.name).toBe("gtkMain")
        expect(ss.gtkMain).toBe(ss.gtk)
        expect(ss.gtkTest.name).toBe("gtkTest")
        expect(ss.kde.name).toBe("kdeMain")
        expect(ss.kdeMain).toBe(ss.kde)
        expect(ss.kdeTest.name).toBe("kdeTest")
        expect(ss.mobileCommon.name).toBe("mobileCommon")
        expect(ss.mobileMain).toBe(ss.mobileCommon)
        expect(ss.mobileTest.name).toBe("mobileTest")
        expect(ss.android.name).toBe("androidMain")
        expect(ss.androidMain).toBe(ss.android)
        expect(ss.iosCommon.name).toBe("iosCommon")
        expect(ss.iosCommonMain).toBe(ss.iosCommon)
        expect(ss.iosCommonTest.name).toBe("iosCommonTest")
        expect(ss.ios.name).toBe("iosMain")
        expect(ss.iosMain).toBe(ss.ios)
        expect(ss.iosTest.name).toBe("iosTest")
        expect(ss.ipados.name).toBe("ipadosMain")
        expect(ss.ipadosMain).toBe(ss.ipados)
        expect(ss.ipad).toBe(ss.ipados)
        expect(ss.ipadMain).toBe(ss.ipados)
        expect(ss.ipadTest).toBe(ss.ipadosTest)

        expect(ss.maybeCreate("commonTest")).toBe(ss.commonTest)
        expect(ss.maybeCreate("common")).toBe(ss.common)
        expect(ss.maybeCreate("system")).toBe(ss.systemCommon)
        expect(ss.maybeCreate("systemMain")).toBe(ss.systemCommon)
        expect(ss.maybeCreate("systemTest")).toBe(ss.systemTest)
        expect(ss.maybeCreate("apple")).toBe(ss.appleCommon)
        expect(ss.maybeCreate("appleMain")).toBe(ss.appleCommon)
        expect(ss.maybeCreate("appleTest")).toBe(ss.appleTest)
        expect(ss.maybeCreate("jvmCommonMain")).toBe(ss.jvmCommon)
        expect(ss.maybeCreate("jvmCommonTest")).toBe(ss.jvmCommonTest)
        expect(ss.maybeCreate("desktop")).toBe(ss.desktopCommon)
        expect(ss.maybeCreate("desktopMain")).toBe(ss.desktopCommon)
        expect(ss.maybeCreate("desktopTest")).toBe(ss.desktopTest)
        expect(ss.maybeCreate("nativeDesktop")).toBe(ss.nativeDesktopCommon)
        expect(ss.maybeCreate("desktopNativeTest")).toBe(ss.nativeDesktopTest)
        expect(ss.maybeCreate("windows")).toBe(ss.windows)
        expect(ss.maybeCreate("windowsTest")).toBe(ss.windowsTest)
        expect(ss.maybeCreate("linux")).toBe(ss.linuxCommon)
        expect(ss.maybeCreate("linuxTest")).toBe(ss.linuxTest)
        expect(ss.maybeCreate("gtk")).toBe(ss.gtk)
        expect(ss.maybeCreate("gtkTest")).toBe(ss.gtkTest)
        expect(ss.maybeCreate("kde")).toBe(ss.kde)
        expect(ss.maybeCreate("kdeTest")).toBe(ss.kdeTest)
        expect(ss.maybeCreate("mobile")).toBe(ss.mobileCommon)
        expect(ss.maybeCreate("mobileTest")).toBe(ss.mobileTest)
        expect(ss.maybeCreate("android")).toBe(ss.android)
        expect(ss.maybeCreate("androidTest")).toBe(ss.androidTest)
        expect(ss.maybeCreate("iosCommonMain")).toBe(ss.iosCommon)
        expect(ss.maybeCreate("iosCommonTest")).toBe(ss.iosCommonTest)
        expect(ss.maybeCreate("ios")).toBe(ss.ios)
        expect(ss.maybeCreate("iosTest")).toBe(ss.iosTest)
        expect(ss.maybeCreate("ipad")).toBe(ss.ipados)
        expect(ss.maybeCreate("ipadTest")).toBe(ss.ipadosTest)
        expect(ss.maybeCreate("nonExistentSourceSet")).toBe(ss.common)
    }

    it("GenericUiApplicationConfig and GenericUiResourcesConfig cover default-arg methods and icon aliases") {
        val app = GenericUiApplicationConfig()
        @Suppress("DEPRECATION")
        run {
            app.entryPoint = "com.example.Legacy"
            expect(app.entryPoint).toBe("com.example.Legacy")
        }
        app.androidCompileSdk = 36
        app.androidMinSdk = 26
        expect(app.androidCompileSdk).toBe(36)
        expect(app.androidMinSdk).toBe(26)

        app.icons(windows = "app.ico")
        app.webBuild(icon = "app.svg")
        app.desktop.webManifest.enabled = false
        app.desktop.webManifest.allowInstallAsWebApp = true
        app.webBuild(shortName = "W12App")
        app.desktop.webManifest.allowInstallAsWebApp = false
        app.webBuild()
        app.metadata()
        app.window()
        app.windowsBuild()
        app.macBuild()
        app.linuxBuild()
        expect(app.desktop.windowsIcon).toBe("app.ico")
        expect(app.desktop.webIcon).toBe("app.svg")

        val res = GenericUiResourcesConfig()
        res.translateForAllBackends = false
        expect(res.translateForAllBackends).toBe(false)
        res.icon = "base.png"
        res.appleIcon = "apple.png"
        res.macIcon = "mac.png"
        res.macosIcon = "macos.png"
        expect(res.macosIcon).toBe("macos.png")
        res.iosIcon = "ios.png"
        res.ipadosIcon = "ipados.png"
        res.ipadIcon = "ipad.png"
        expect(res.ipadIcon).toBe("ipad.png")

        res.sourceDir("   ")
        res.sourceDir("src/commonMain/resources")
        res.sourceDir("extra-res")
        expect("extra-res" in res.sourceDirs).toBe(true)

        res.icon("i1.svg")
        res.appleIcon("a1.svg")
        res.apple { icon = "a2.svg"; expect(this.icon).toBe("a2.svg") }
        res.macIcon("m1.svg")
        res.macosIcon("m2.svg")
        res.mac { icon = "m3.svg"; expect(this.icon).toBe("m3.svg") }
        res.macos { icon = "m4.svg"; expect(this.icon).toBe("m4.svg") }
        res.iosIcon("io1.svg")
        res.ios { icon = "io2.svg"; expect(this.icon).toBe("io2.svg") }
        res.ipadosIcon("ip1.svg")
        res.ipadIcon("ip2.svg")
        res.ipados { icon = "ip3.svg"; expect(this.icon).toBe("ip3.svg") }
        res.ipad { icon = "ip4.svg"; expect(this.icon).toBe("ip4.svg") }
        expect(res.appleIcon).toBe("a2.svg")
        expect(res.macIcon).toBe("m4.svg")
        expect(res.iosIcon).toBe("io2.svg")
        expect(res.ipadosIcon).toBe("ip4.svg")
    }

    it("GenericUiExtensionsConfig covers property accessors, default overloads, WebView syncs, and module graph resolution") {
        val ext = GenericUiExtensionsConfig()
        ext.gpu(true)
        ext.gpuProcess(true)
        expect(ext.gpuProcessEnabled).toBe(true)
        expect(ext.gpuProcessExplicitlySet).toBe(true)
        expect(ext.gpuProcessConfig.enabled).toBe(true)
        ext.gpuProcess()
        ext.overlay()
        ext.mediaControls()
        expect(ext.mediaControlsEnabled).toBe(true)
        ext.wysiwyg()
        expect(ext.wysiwygEnabled).toBe(true)
        ext.codeEditor()
        ext.threeJs()
        ext.mediaCapture()
        ext.speech2Text()
        ext.engine2D()
        ext.engine3D()
        ext.pip()
        ext.remote()
        ext.daemonGui()
        ext.dslEnabled = true
        expect(ext.dslEnabled).toBe(true)

        // Call Action & Kotlin lambda variants both with webViewEnabled = false and webViewEnabled = true
        ext.webViewEnabled = false
        ext.pushNotifications()
        ext.pushNotifications(Action { android { googleServicesFile = "gs1.json" } })
        ext.pushNotifications { android { googleServicesFile = "gs2.json" } }
        ext.notifications()
        ext.notifications(Action { defaultChannelId = "ch1" })
        ext.notifications { defaultChannelId = "ch2" }
        ext.serviceNotifications()
        ext.serviceNotifications(Action { pollIntervalMs = 5000L })
        ext.serviceNotifications { pollIntervalMs = 6000L }

        ext.webView(true)
        ext.webViewDevTools()
        expect(ext.webViewDevToolsEnabled).toBe(true)
        ext.devtools()
        ext.pushNotifications(Action { android { googleServicesFile = "gs3.json" } })
        ext.pushNotifications { android { googleServicesFile = "gs4.json" } }
        ext.notifications(Action { defaultChannelId = "ch3" })
        ext.notifications { defaultChannelId = "ch4" }
        ext.serviceNotifications(Action { pollIntervalMs = 7000L })
        ext.serviceNotifications { pollIntervalMs = 8000L }

        // Desktop gpuProcess active without webView
        val gpuOnly = GenericUiExtensionsConfig().apply {
            gpuProcess(true)
            custom(":custom:widget", enableDsl = true)
            dsl(true)
        }
        val desktopGpuMods = gpuOnly.enabledExtensionModulePathsForTarget(GenericUiVariantScope.DESKTOP_COMMON)
        expect(":extensions:graphics:gpuprocess" in desktopGpuMods).toBe(true)
        expect(":custom:widget:dsl" in desktopGpuMods).toBe(true)

        // Non-knode trigger path & virtual descriptor (emitModuleDependency = false) via META-INF/genericui/extensions/*.json
        val tempRoot = Files.createTempDirectory("w12_ext_").toFile()
        try {
            val extJsonDir = File(tempRoot, "META-INF/genericui/extensions").apply { mkdirs() }
            File(extJsonDir, "w12virtual.json").writeText(
                """
                {
                  "id": "w12.virtual",
                  "modulePath": ":extensions:test:w12virtual",
                  "emitModuleDependency": false,
                  "targetScopes": ["DESKTOP_COMMON"],
                  "webViewCapability": {
                    "optionKey": "webview.w12virtual",
                    "specProperty": "enableMedia",
                    "companionModulePath": ":extensions:test:w12virtual",
                    "triggerModulePath": ":extensions:test:w12trigger",
                    "enableTriggerOnWebViewOptIn": false,
                    "defaultEnabled": true
                  }
                }
                """.trimIndent(),
                Charsets.UTF_8
            )
            File(extJsonDir, "w12virtual2.json").writeText(
                """
                {
                  "id": "w12.virtual2",
                  "modulePath": ":extensions:test:w12virtual2",
                  "emitModuleDependency": false,
                  "targetScopes": ["DESKTOP_COMMON"],
                  "webViewCapability": {
                    "optionKey": "webview.w12virtual2",
                    "specProperty": "enableMedia",
                    "companionModulePath": ":extensions:test:w12virtual2",
                    "triggerModulePath": ":extensions:test:w12notactive",
                    "enableTriggerOnWebViewOptIn": false,
                    "defaultEnabled": true
                  }
                }
                """.trimIndent(),
                Charsets.UTF_8
            )
            File(extJsonDir, "w12knodecap.json").writeText(
                """
                {
                  "id": "w12.knodecap",
                  "modulePath": ":extensions:test:w12knodecap",
                  "targetScopes": ["DESKTOP_COMMON"],
                  "webViewCapability": {
                    "optionKey": "webview.w12knodecap",
                    "specProperty": "enableWebRtc",
                    "companionModulePath": ":extensions:test:w12knodecomp",
                    "triggerModulePath": "knode:webrtc",
                    "defaultEnabled": true
                  }
                }
                """.trimIndent(),
                Charsets.UTF_8
            )
            val cfg = GenericUiExtensionsConfig().apply {
                projectRootDirHint = tempRoot
                webView(true)
                dsl(true)
                activeKNodeExtensionPaths.add(":extensions:test:w12trigger")
                activeKNodeExtensionPaths.add(KNodeExtensionsConfig.MODULE_WEBRTC)
                webViewConfig.enableWebRtc = true
                webViewConfig.enableMedia = true
            }
            val resolvedDesktop = cfg.enabledExtensionModulePathsForTarget(GenericUiVariantScope.DESKTOP_COMMON)
            expect(":extensions:test:w12virtual" !in resolvedDesktop).toBe(true)
            expect(":extensions:test:w12knodecap" in resolvedDesktop).toBe(true)
            val virtualActive = cfg.activeVirtualModulePathsForTarget(GenericUiVariantScope.DESKTOP_COMMON)
            expect(":extensions:test:w12virtual" in virtualActive).toBe(true)
            expect(":extensions:test:w12virtual2" !in virtualActive).toBe(true)
        } finally {
            tempRoot.deleteRecursively()
        }
    }

    it("GenericUiAndroidActivityDefaultsSpec and GenericUiAndroidServiceSpec cover deepLink, overlay, equals, and hashCode") {
        val spec = GenericUiAndroidActivityDefaultsSpec()
        spec.metaData("k1")
        spec.metaData("k1", value = "v1")
        expect(spec.metaDataList.size).toBe(1)

        spec.deepLink("https://example.com:8443/app/open?foo=1#sec")
        spec.deepLink("https://[::1]/ipv6")
        spec.deepLink("https:///emptyhost")
        spec.deepLink("https:// :8080/portonly")
        spec.deepLink("https://hostonly:/emptyport")
        spec.deepLink("https://example.com:9000/dir/")
        spec.deepLink("https://example.com/path/*/wild")
        expect(spec.intentFilters.size).toBe(7)
        expect(spec.intentFilters[0].dataSpecs.first().port).toBe("8443")
        expect(spec.intentFilters[1].dataSpecs.first().host).toBe("[::1]")
        expect(spec.intentFilters[2].dataSpecs.first().host == null).toBe(true)
        expect(spec.intentFilters[3].dataSpecs.first().host == null).toBe(true)
        expect(spec.intentFilters[3].dataSpecs.first().port).toBe("8080")
        expect(spec.intentFilters[4].dataSpecs.first().host).toBe("hostonly")
        expect(spec.intentFilters[4].dataSpecs.first().port == null).toBe(true)
        expect(spec.intentFilters[5].dataSpecs.first().pathPrefix).toBe("/dir/")
        expect(spec.intentFilters[6].dataSpecs.first().pathPattern).toBe("/path/*/wild")

        var badUriErr: Throwable? = null
        try {
            spec.deepLink("noscheme")
        } catch (ex: GradleException) {
            badUriErr = ex
        }
        expect(badUriErr is GradleException).toBe(true)

        var badSchemeErr: Throwable? = null
        try {
            spec.deepLink("bad scheme://host")
        } catch (ex: GradleException) {
            badSchemeErr = ex
        }
        expect(badSchemeErr is GradleException).toBe(true)

        val other = GenericUiAndroidActivityDefaultsSpec().apply {
            activityClass = "com.example.MainAct"
            launcher = true
            metaData("k1", value = "v2")
            metaData("k2", resource = "@string/app_name")
        }
        spec.overlayWith(other)
        expect(spec.metaDataList.first { it.name == "k1" }.value).toBe("v2")

        val copy = spec.copyDefaults()
        expect(spec == spec).toBe(true)
        expect(spec.equals(null)).toBe(false)
        expect(spec.equals("str")).toBe(false)
        expect(spec == copy).toBe(true)
        expect(spec.hashCode()).toBe(copy.hashCode())
        copy.lockTaskMode = "if_whitelisted"
        expect(spec == copy).toBe(false)

        val svc = GenericUiAndroidServiceSpec("com.example.MyService")
        svc.intentFilter {
            action("com.example.ACTION_SYNC")
        }
        svc.metaData("skey")
        svc.metaData("skey", value = "sval")
        expect(svc.intentFilters.size).toBe(1)
        expect(svc.metaDataList.size).toBe(1)

        val svcCopy = svc.copySpec()
        expect(svc == svc).toBe(true)
        expect(svc.equals(null)).toBe(false)
        expect(svc.equals(123)).toBe(false)
        expect(svc == svcCopy).toBe(true)
        expect(svc.hashCode()).toBe(svcCopy.hashCode())
        svcCopy.exported = true
        expect(svc == svcCopy).toBe(false)
    }

    it("GenericUiFragmentScanner covers extra directories, annotation edge cases, delimiters, and constructors") {
        val tempDir = Files.createTempDirectory("w12_scanner_").toFile()
        try {
            val mainSrc = File(tempDir, "src/commonMain/kotlin").apply { mkdirs() }
            val extraMissing = File(tempDir, "does-not-exist")
            val extraValid = File(tempDir, "extra-src").apply { mkdirs() }
            val collected = GenericUiFragmentScanner.collectCandidateSourceDirectories(
                tempDir,
                listOf(extraMissing, extraValid, mainSrc)
            )
            expect(collected.size).toBe(2)

            val symSrc = """
                package com.w12.sym
                @MyWorker("ok")
                class WorkerOne
            """.trimIndent()
            val syms = GenericUiFragmentScanner.parseKotlinSymbols(
                sourceText = symSrc,
                scanSpecs = listOf(
                    ExtensionAnnotationScanSpec(
                        extensionModulePath = ":extensions:test",
                        simpleAnnotationNames = setOf("MyWorker")
                    )
                )
            )
            expect(syms.size).toBe(1)

            val edgeSource = """
                package com.w12.edges
                @file:   [Suppress("UNUSED")]
                @com . nexustools . genericui . component . fragment . MainAppFragment<String>   (
                    targets = [Target.WEB, Target.DESKTOP],
                    exported = dynamicFlag,
                    label = "a, (b), [c], {d -> e}, <T>",
                    route = "home"
                )
                class `BacktickHome` @Inject constructor() : BaseHost<List<Pair<Int, (String) -> Unit>>>(1) {
                    val `escapedProp` = 1
                }

                @AppFragment(label = "Sub")
                class NeedsArg(val x: Int) : BaseHost<Map<String, (Int) -> Int>>(1, 2) {
                    constructor() : this(0)
                }

                @AppFragment(label = "NoCtor")
                class PrivateCtor private constructor(val y: Int)

                @AppFragment(label = "StrEsc")
                class EscapedStrings {
                    val a = 'x'
                    val b = "unterminated
                }
            """.trimIndent()
            val parsed = GenericUiFragmentScanner.parseKotlinSource(edgeSource, "Edge.kt")
            expect(parsed.any { it.simpleName == "BacktickHome" && it.isMainFragment && it.hasNoArgConstructor }).toBe(true)
            expect(parsed.any { it.simpleName == "NeedsArg" && it.hasNoArgConstructor }).toBe(true)
            expect(parsed.any { it.simpleName == "PrivateCtor" && !it.hasNoArgConstructor }).toBe(true)

            // Trailing/incomplete tokens: EOF after `class`, non-ident after `class`, unclosed delimiter, raw string
            val brokenSource = """
                package com.w12.broken
                @AppFragment(fn = { a -> b }, eq = (1 == 2), neq = (1 != 2), lte = (1 <= 2), gte = (1 >= 2), label = "x"
                class 123Bad
                val r = ${'"'}${'"'}${'"'}unterminated raw
            """.trimIndent()
            val brokenParsed = GenericUiFragmentScanner.parseKotlinSource(brokenSource, "Broken.kt")
            expect(brokenParsed.isEmpty()).toBe(true)

            val eofClass = GenericUiFragmentScanner.parseKotlinSource("class", "Eof.kt")
            expect(eofClass.isEmpty()).toBe(true)
        } finally {
            tempDir.deleteRecursively()
        }
    }
}
