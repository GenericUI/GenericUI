package com.nexustools.genericui.plugin

import com.nexustools.genericui.plugin.spi.AppleMobileExtensionContribution
import com.nexustools.genericui.plugin.spi.ExtensionAppDelegateBridgeMethod
import com.nexustools.genericui.plugin.spi.ExtensionBuildContext
import com.nexustools.genericui.plugin.spi.GenericUiExtensionContributor
import com.nexustools.genericui.plugin.spi.GenericUiExtensionContributorRegistry
import com.nexustools.genericui.plugin.spi.SecondaryDesktopExecutableContribution
import com.nexustools.knode.gradle.KNodeExtension
import com.nexustools.knode.gradle.KNodeGeneratedBootstrapTask
import com.nexustools.knode.gradle.KNodeTargetScope
import com.nexustools.knode.jest.dsl.JestSuite
import com.nexustools.knode.jest.dsl.JestSuiteNode
import com.nexustools.knode.jest.dsl.expect
import com.nexustools.knode.jest.dsl.jestSuite
import org.gradle.api.Action
import org.gradle.api.GradleException
import org.gradle.api.Named
import org.gradle.api.NamedDomainObjectContainer
import org.gradle.api.Project
import org.gradle.api.file.SourceDirectorySet
import org.gradle.api.tasks.bundling.Jar
import org.gradle.testfixtures.ProjectBuilder
import java.io.File
import java.lang.reflect.InvocationTargetException
import java.nio.file.Files
import java.util.jar.JarEntry
import java.util.jar.JarOutputStream

private fun w14MppUnwrap(block: () -> Unit): Throwable? = try {
    block()
    null
} catch (ex: InvocationTargetException) {
    ex.targetException ?: ex
} catch (ex: Throwable) {
    ex
}

private class W14ExposedGradlePlugin : GenericUiGradlePlugin() {
    fun callOnAfterEvaluate(
        project: Project,
        extension: KNodeExtension,
        generatedBootstrapRoot: File,
        bootstrapTaskProvider: org.gradle.api.tasks.TaskProvider<KNodeGeneratedBootstrapTask>
    ) {
        super.onAfterEvaluate(project, extension, generatedBootstrapRoot, bootstrapTaskProvider)
    }

    fun callWireJestTesting(project: Project, extension: KNodeExtension) {
        super.wireJestTestingIntegration(project, extension)
    }

    fun callCollectBootstrapCalls(
        scope: KNodeTargetScope,
        extension: KNodeExtension,
        spiContext: com.nexustools.knode.gradle.spi.KNodeExtensionBuildContext
    ): List<String> = super.collectBootstrapProviderInstallerCalls(scope, extension, spiContext)

    fun callBuildSpiContext(project: Project, extension: KNodeExtension) =
        super.buildSpiContext(project, extension)
}

internal class W14FakeSourceSet(
    private val ssName: String,
    val kotlin: SourceDirectorySet,
    val resources: SourceDirectorySet
) : Named {
    val dependsOnSet: MutableSet<Any> = linkedSetOf()
    override fun getName(): String = ssName
    @Suppress("unused")
    fun getDependsOn(): Set<Any> = dependsOnSet
    @Suppress("unused")
    fun dependsOn(other: Any) {
        dependsOnSet.add(other)
    }
}

internal class W14FakeCompilation(val defaultSourceSet: W14FakeSourceSet) : Named {
    override fun getName(): String = defaultSourceSet.name
}

internal class W14FakeNativeTarget(
    private val tName: String,
    val compilations: NamedDomainObjectContainer<W14FakeCompilation>
) : Named {
    override fun getName(): String = tName
}

internal class W14FakeKotlinExt(
    val sourceSets: NamedDomainObjectContainer<W14FakeSourceSet>,
    val targets: NamedDomainObjectContainer<W14FakeNativeTarget>,
    val android: W14FakeAndroidTarget? = null
)

internal class W14FakeAndroidTarget {
    var namespace: String? = null
    var compileSdk: Int? = null
    var minSdk: Int? = null
    var includeAndroidResources: Boolean = false
    var returnDefaultValues: Boolean = false
    @Suppress("unused")
    fun withHostTest(action: Action<Any>) {
        action.execute(this)
    }
}

private class W14FakeKjestExt {
    var perTestTimeoutMs: Long = 0L
    var testTimeoutSeconds: Long = 0L
}

private class W14CustomRegistryContributor(
    override val id: String,
    override val extensionModulePath: String,
    override val secondaryExecutableNames: List<String> = emptyList(),
    override val secondaryExecutableSuffixes: List<String> = emptyList(),
    override val trayIconOptionKeys: List<String> = emptyList(),
    override val macosTrayIconOptionKeys: List<String> = emptyList(),
    override val macosLocalNetworkDescOptionKeys: List<String> = emptyList(),
    override val macosBonjourServicesOptionKeys: List<String> = emptyList(),
    override val requiredSwingRuntimeClasses: List<String> = emptyList(),
    private val appleContrib: AppleMobileExtensionContribution? = null,
    private val bridgeMethods: List<ExtensionAppDelegateBridgeMethod> = emptyList(),
    private val themeScss: String? = null
) : GenericUiExtensionContributor {
    override fun contributeAppleMobile(context: ExtensionBuildContext): AppleMobileExtensionContribution? = appleContrib
    override fun contributeAppDelegateBridgeMethods(context: ExtensionBuildContext): List<ExtensionAppDelegateBridgeMethod> = bridgeMethods
    override fun contributeThemeScss(context: ExtensionBuildContext): String? = themeScss
}

@JestSuite
val wave14MultiplatformPluginSpecAndRegistrySuite: JestSuiteNode = jestSuite(
    "Wave14 Multiplatform Configurator, Gradle Plugin, Extension, Specs, Parser, Validator & iOS Coverage"
) {
    it("GenericUiExtension covers all variant DSL blocks, icon shorthands, metadata/window/build helpers, and knode/modules sync") {
        val ext = GenericUiExtension()
        var callbackCount = 0
        ext.onConfiguredCallback = { callbackCount++ }

        ext.coroutinesVersion = "1.9.0"
        ext.version = "2.0.0"
        ext.knodeVersion = "0.2.0"
        expect(ext.coroutinesVersion).toBe("1.9.0")
        expect(ext.version).toBe("2.0.0")
        expect(ext.knodeVersion).toBe("0.2.0")

        @Suppress("DEPRECATION")
        run {
            ext.entryPoint = "com.w14.main"
            expect(ext.entryPoint).toBe("com.w14.main")
        }
        ext.baseName = "W14App"
        ext.mainClass = "com.w14.MainKt"
        ext.consoleApplication = true
        ext.androidNamespace = "com.w14.ns"
        ext.themeColor = "#112233"
        ext.globalStyleSheet = "styles/app.scss"
        expect(ext.styleSheet).toBe("styles/app.scss")
        ext.styleSheet = "styles/other.scss"
        ext.styleSheet("styles/third.scss")
        ext.allowInstallAsWebApp = true

        expect(ext.baseName).toBe("W14App")
        expect(ext.mainClass).toBe("com.w14.MainKt")
        expect(ext.consoleApplication).toBe(true)
        expect(ext.androidNamespace).toBe("com.w14.ns")
        expect(ext.themeColor).toBe("#112233")
        expect(ext.globalStyleSheet).toBe("styles/third.scss")
        expect(ext.allowInstallAsWebApp).toBe(true)

        // Variant config properties & action DSLs
        ext.common { title = "CommonW14" }
        ext.systemCommon { icon = "sys.png" }
        ext.appleCommon { title = "AppleCommonW14" }
        ext.apple { themeColor = "#111111" }
        expect(ext.apple.title).toBe("AppleCommonW14")
        ext.jvmCommon { title = "JvmW14" }
        ext.desktopCommon { title = "DesktopW14" }
        ext.nativeDesktopCommon { title = "NativeDesktopW14" }
        @Suppress("DEPRECATION")
        run {
            ext.desktopNativeCommon { styleSheet = "native.scss" }
            expect(ext.desktopNativeCommon.title).toBe("NativeDesktopW14")
        }
        ext.linuxCommon { title = "LinuxW14" }
        ext.mobileCommon { title = "MobileW14" }
        ext.iosCommon { title = "IosCommonW14" }
        ext.windows { title = "WinW14" }
        ext.macos { title = "MacosW14" }
        ext.mac { themeColor = "#222222" }
        expect(ext.mac.title).toBe("MacosW14")
        ext.gtk { title = "GtkW14" }
        ext.kde { title = "KdeW14" }
        ext.swing { title = "SwingW14" }
        ext.curses { title = "CursesW14" }
        ext.ios { title = "IosW14" }
        ext.ipados { title = "IpadOsW14" }
        ext.ipad { themeColor = "#333333" }
        expect(ext.ipad.title).toBe("IpadOsW14")
        ext.web { title = "WebW14" }
        ext.android { manifest { minSdk = 26 } }

        // Icon, build, metadata, window, app, theme, knode, modules, jni, cinterops, nativeLibraries
        ext.backends { web(true) }
        ext.application { baseName = "W14App2" }
        ext.desktop { windowWidth = 1024 }
        ext.icon("icon.svg")
        ext.windowsIcon("win.ico")
        ext.appleIcon("apple.png")
        ext.macIcon("mac.icns")
        ext.macosIcon("macos.icns")
        ext.iosIcon("ios.png")
        ext.ipadosIcon("ipados.png")
        ext.ipadIcon("ipad.png")
        ext.linuxIcon("linux.png")
        ext.webIcon("web.png")
        ext.themeColor("#445566")
        ext.webManifest { shortName = "W14" }
        ext.webBuild(shortName = "W14Short")
        ext.icons(windows = "w.ico", mac = "m.icns", linux = "l.png", web = "web.png", common = "c.svg")
        ext.metadata(appName = "MetaW14", appId = "com.w14.meta", appVersion = "2.0.0", vendor = "Nexus")
        ext.window(title = "WinTitle", width = 800, height = 600)
        ext.windowsBuild(highDpiAware = true)
        ext.macBuild(bundleId = "com.w14.mac")
        ext.linuxBuild(categories = "Development;")
        ext.knode { generateBootstrap = true }
        ext.modules {
            fs()
            path()
        }
        ext.app {
            id = "com.w14.app"
            name = "AppName"
            version = "3.0.0"
            buildVersion = "30"
            description = "Desc"
            vendor = "Vendor"
            copyright = "Copyright"
            packageName = "com.w14.pkg"
        }
        ext.window { width = 900 }
        ext.theme { color = "#778899" }
        ext.jni { library("mylib") }
        ext.cinterops { create("myinterop") }
        ext.nativeLibraries { link("foo") }
        ext.syncKNodeConfiguration(isConsumerApp = true)
        expect(callbackCount > 20).toBe(true)
    }

    it("GenericUiWebViewExtensionSpec covers all explicit capability flags, toOptionsMap, and capabilityState") {
        val spec = GenericUiWebViewExtensionSpec()
        spec.enableCanvas2D = false
        spec.enableWebGL = true
        spec.enableMedia = true
        spec.enableSvg = false
        spec.enableWebSockets = true
        spec.enableNotifications = true
        spec.enableGamepad = true
        spec.enableText2Speech = true
        spec.enableServiceWorker = true
        spec.enablePushNotifications = true
        spec.enableLocation = true
        spec.enableBluetooth = true
        spec.enableUsb = true
        spec.enableMediaCapture = true
        spec.enableSpeech2Text = true
        spec.enableWebRtc = true
        spec.enableXr = true
        spec.enableWebAuthn = true
        spec.enablePayments = true
        spec.enableGpuProcess = false
        spec.enableStorage = false
        spec.enableShadowDom = false
        spec.enableIframes = false
        spec.enableWorkers = false
        spec.enableDevTools = true

        val map = spec.toOptionsMap()
        expect(map[GenericUiWebViewExtensionSpec.OPTION_ENABLE_WEBGL]).toBe("true")
        expect(map[GenericUiWebViewExtensionSpec.OPTION_ENABLE_DEVTOOLS]).toBe("true")
        expect(map[GenericUiWebViewExtensionSpec.OPTION_ENABLE_CANVAS2D]).toBe("false")

        expect(spec.capabilityState("enableCanvas2D")?.first).toBe(false)
        expect(spec.capabilityState("enableWebGL")).toEqual(true to true)
        expect(spec.capabilityState("enableMedia")).toEqual(true to true)
        expect(spec.capabilityState("enableSvg")).toEqual(false to false)
        expect(spec.capabilityState("enableWebSockets")).toEqual(true to true)
        expect(spec.capabilityState("enableNotifications")).toEqual(true to true)
        expect(spec.capabilityState("enableGamepad")).toEqual(true to true)
        expect(spec.capabilityState("enableText2Speech")).toEqual(true to true)
        expect(spec.capabilityState("enableServiceWorker")).toEqual(true to true)
        expect(spec.capabilityState("enablePushNotifications")).toEqual(true to true)
        expect(spec.capabilityState("enableLocation")).toEqual(true to true)
        expect(spec.capabilityState("enableBluetooth")).toEqual(true to true)
        expect(spec.capabilityState("enableUsb")).toEqual(true to true)
        expect(spec.capabilityState("enableMediaCapture")).toEqual(true to true)
        expect(spec.capabilityState("enableSpeech2Text")).toEqual(true to true)
        expect(spec.capabilityState("enableWebRtc")).toEqual(true to true)
        expect(spec.capabilityState("enableXr")).toEqual(true to true)
        expect(spec.capabilityState("enableWebAuthn")).toEqual(true to true)
        expect(spec.capabilityState("enablePayments")).toEqual(true to true)
        expect(spec.capabilityState("enableGpuProcess")).toEqual(false to false)
        expect(spec.capabilityState("enableDevTools")).toEqual(true to true)
        expect(spec.capabilityState("unknownProp") == null).toBe(true)
    }

    it("GenericUiJsonParser covers parseValue, writeJsonValue types, string escapes, typed map helpers, and parse error branches") {
        // writeJsonValue & writeJsonString
        val sb = StringBuilder()
        val payload = linkedMapOf<String, Any?>(
            "z" to null,
            "a" to true,
            "b" to false,
            "c" to -42,
            "d" to 3.5e2,
            "e" to "quote\"bs\\bf\b\u000Cnl\ncr\rtab\tctrl\u0001",
            "f" to listOf("x", 1, StringBuilder("custom"))
        )
        GenericUiJsonParser.writeJsonValue(payload, sb)
        val jsonStr = sb.toString()
        val parsed = GenericUiJsonParser.parseRootObject(jsonStr, "test.json")
        with(GenericUiJsonParser) {
            expect(parsed.bool("a")).toBe(true)
            expect(parsed.bool("b")).toBe(false)
            expect(parsed.long("c")).toBe(-42L)
            expect(parsed.int("c")).toBe(-42)
            expect(parsed.str("e")?.contains("\u0001")).toBe(true)
            expect(parsed.stringList("f")).toEqual(listOf("x", "custom"))
        }

        // parseValue for primitives & unicode escapes & stringMap/stringListMap
        expect(GenericUiJsonParser.parseValue("  12345  ")).toBe(12345L)
        expect(GenericUiJsonParser.parseValue("-1.25e+2")).toBe(-125.0)
        expect(GenericUiJsonParser.parseValue("null") == null).toBe(true)
        expect(GenericUiJsonParser.parseValue("\"\\u0041\\/\\b\\f\\n\\r\\t\"")).toBe("A/\b\u000C\n\r\t")

        val mapsRoot = GenericUiJsonParser.parseRootObject(
            """{"smap":{"b":"2","a":"1","skip":9},"slmap":{"k":["v1",2,"v2"],"bad":"str"}}"""
        )
        with(GenericUiJsonParser) {
            expect(mapsRoot.stringMap("smap")).toEqual(linkedMapOf("a" to "1", "b" to "2"))
            expect(mapsRoot.stringListMap("slmap")).toEqual(linkedMapOf("k" to listOf("v1", "v2")))
        }

        // Error cases
        val badCases = listOf(
            "" to { GenericUiJsonParser.parseValue("", "empty") },
            "trailing" to { GenericUiJsonParser.parseRootObject("{} extra", "trailObj") },
            "trailingVal" to { GenericUiJsonParser.parseValue("1 2", "trailVal") },
            "badToken" to { GenericUiJsonParser.parseValue("@", "badTok") },
            "badObjSep" to { GenericUiJsonParser.parseRootObject("{\"a\":1 \"b\":2}", "badObj") },
            "badArrSep" to { GenericUiJsonParser.parseValue("[1 2]", "badArr") },
            "untermEsc" to { GenericUiJsonParser.parseValue("\"\\", "untermEsc") },
            "shortUni" to { GenericUiJsonParser.parseValue("\"\\u12\"", "shortUni") },
            "badUni" to { GenericUiJsonParser.parseValue("\"\\uZZZZ\"", "badUni") },
            "badEsc" to { GenericUiJsonParser.parseValue("\"\\q\"", "badEsc") },
            "untermStr" to { GenericUiJsonParser.parseValue("\"abc", "untermStr") },
            "badBool" to { GenericUiJsonParser.parseValue("tru", "badBool") },
            "badNull" to { GenericUiJsonParser.parseValue("nul", "badNull") },
            "badNum" to { GenericUiJsonParser.parseValue("-", "badNum") },
            "badFloat" to { GenericUiJsonParser.parseValue("1.2e", "badFloat") },
            "missingExpect" to { GenericUiJsonParser.parseRootObject("[1]", "notObj") }
        )
        for ((_, fn) in badCases) {
            expect(w14MppUnwrap { fn(); Unit } is GradleException).toBe(true)
        }
    }

    it("GenericUiExtensionContributorRegistry covers registration/cleanup, collect* option keys, companionModulesFor, and repo/dir descriptor loading") {
        val tempDir = Files.createTempDirectory("w14_reg_").toFile()
        try {
            val reg = GenericUiExtensionContributorRegistry
            val customContrib = W14CustomRegistryContributor(
                id = "w14-custom",
                extensionModulePath = ":extensions:test:w14custom",
                secondaryExecutableNames = listOf("HelperA", " "),
                secondaryExecutableSuffixes = listOf("helper", ""),
                trayIconOptionKeys = listOf("w14.tray", " "),
                macosTrayIconOptionKeys = listOf("w14.macTray", ""),
                macosLocalNetworkDescOptionKeys = listOf("w14.localNet", ""),
                macosBonjourServicesOptionKeys = listOf("w14.bonjour", ""),
                requiredSwingRuntimeClasses = listOf("com.w14.SwingReq", " "),
                themeScss = "  \$accent: #123456;  "
            )
            reg.register(customContrib)
            // Re-registering same class+path hits deduplication branch
            reg.register(customContrib)
            expect(reg.descriptorFor("   ") == null).toBe(true)
            expect(reg.activeContributors(emptySet())).toEqual(emptyList<GenericUiExtensionContributor>())

            val activeSet = setOf(":extensions:test:w14custom")
            expect(reg.collectSecondaryExecutableNames(activeSet)).toEqual(setOf("helpera"))
            expect(reg.collectSecondaryExecutableSuffixes(activeSet)).toEqual(setOf("helper"))
            expect(reg.collectTrayIconOptionKeys(activeSet)).toEqual(listOf("w14.tray"))
            expect(reg.collectMacosTrayIconOptionKeys(activeSet)).toEqual(listOf("w14.macTray"))
            expect(reg.collectMacosLocalNetworkDescOptionKeys(activeSet)).toEqual(listOf("w14.localNet"))
            expect(reg.collectMacosBonjourServicesOptionKeys(activeSet)).toEqual(listOf("w14.bonjour"))
            expect(reg.collectRequiredSwingRuntimeClasses(activeSet)).toEqual(listOf("com.w14.SwingReq"))
            expect(reg.allBinaryCodecScanSpecs(activeSet).isEmpty()).toBe(true)

            val ctx = ExtensionBuildContext(
                projectRootDir = tempDir,
                projectName = "w14",
                appId = "com.w14.app",
                appName = "W14",
                appVersion = "1.0.0",
                baseName = "W14",
                generatedPackageName = "com.w14.gen",
                enabledExtensionModulePaths = activeSet
            )
            expect(reg.collectThemeScssContributions(ctx).size).toBe(1)

            // companionModulesFor blank & valid trigger
            expect(reg.companionModulesFor("  ", GenericUiVariantScope.WINDOWS).isEmpty()).toBe(true)
            val companions = reg.companionModulesFor(":extensions:ui:webview", GenericUiVariantScope.WINDOWS)
            expect(companions.isNotEmpty()).toBe(true)

            // Descriptor JSON loading from additionalClasspathDirs ("extensions" dir) & projectRootDir/extensions tree
            val extJsonDir = File(tempDir, "extensions").apply { mkdirs() }
            File(extJsonDir, "demo.json").writeText(
                """
                {
                  "id": "w14-json-demo",
                  "extensionModulePath": ":extensions:test:jsondemo",
                  "supportedTargets": ["desktop_common"],
                  "contributorClass": "com.nexustools.genericui.plugin.spi.NonExistentClass"
                }
                """.trimIndent(),
                Charsets.UTF_8
            )
            val missingClassErr = w14MppUnwrap {
                reg.allDescriptors(additionalClasspathDirs = listOf(extJsonDir))
            }
            expect(missingClassErr is IllegalStateException).toBe(true)

            // Valid JSON descriptor without contributorClass
            extJsonDir.deleteRecursively()
            val validSubDir = File(tempDir, "proj-ext/extensions/test/jsondemo/src/commonMain/resources/META-INF/genericui/extensions").apply { mkdirs() }
            File(validSubDir, "demo.json").writeText(
                """
                {
                  "id": "w14-json-demo",
                  "extensionModulePath": ":extensions:test:jsondemo",
                  "supportedTargets": ["desktop_common"]
                }
                """.trimIndent(),
                Charsets.UTF_8
            )
            val loaded = reg.descriptorFor(":extensions:test:jsondemo", projectRootDir = File(tempDir, "proj-ext"))
            expect(loaded?.id).toBe("w14-json-demo")

            // clearCustomContributors
            reg.clearCustomContributors()
            expect(reg.activeContributors(activeSet).isEmpty()).toBe(true)
        } finally {
            GenericUiExtensionContributorRegistry.clearCustomContributors()
            tempDir.deleteRecursively()
        }
    }

    it("GenericUiValidateAppTask covers task execution, extra source dirs, SPI validation, library mode, and missing no-arg constructor error") {
        val tempDir = Files.createTempDirectory("w14_validate_").toFile()
        try {
            val projDir = File(tempDir, "proj").apply { mkdirs() }
            val extraDir = File(tempDir, "extra-src").apply { mkdirs() }
            File(extraDir, "AppFrags.kt").writeText(
                """
                package com.w14.valtest
                @MainAppFragment(label = "Main")
                class MyMainFragment
                """.trimIndent(),
                Charsets.UTF_8
            )

            val proj = ProjectBuilder.builder().withProjectDir(projDir).withName("w14ValProj").build()
            val task = proj.tasks.register("w14ValidateTask", GenericUiValidateAppTask::class.java).get()
            val reportFile = File(tempDir, "reports/validate.txt")
            task.projectRootPath.set(projDir.absolutePath)
            task.extraSourceDirectories.set(listOf("missing-rel", extraDir.absolutePath))
            task.enabledBackendIds.set(listOf("swing", "web"))
            task.generatedLauncherPackage.set("com.w14.gen")
            task.requireMainAppFragment.set(true)
            task.enabledExtensionModulePaths.set(listOf(":extensions:ui:dsl"))
            task.appId.set("   ")
            task.appName.set("   ")
            task.appVersion.set("   ")
            task.baseName.set("   ")
            task.validationReportFile.set(reportFile)
            task.validateApp()
            expect(reportFile.isFile).toBe(true)
            expect(reportFile.readText().contains("backend.swing.mainFragment=com.w14.valtest.MyMainFragment")).toBe(true)

            // Library mode (no main fragments, requireMainAppFragment = false)
            val libReport = GenericUiValidateAppTask.validateDiscoveredFragments(
                discoveredFragments = emptyList(),
                enabledBackends = emptyList(),
                requireMainAppFragment = false
            )
            expect(libReport[0]).toBe("mode=library")

            // Missing no-arg constructor on @AppApplication, @MainAppFragment, @AppFragment
            for ((isMain, isApp) in listOf(false to true, true to false, false to false)) {
                val badFrag = GenericUiDiscoveredFragment(
                    qualifiedName = "com.w14.BadFrag",
                    simpleName = "BadFrag",
                    packageName = "com.w14",
                    isMainFragment = isMain,
                    targets = listOf(GenericUiVariantScope.COMMON),
                    isApplicationClass = isApp,
                    hasNoArgConstructor = false
                )
                val err = w14MppUnwrap {
                    GenericUiValidateAppTask.validateDiscoveredFragments(
                        discoveredFragments = listOf(badFrag),
                        enabledBackends = listOf(GenericUiVariantScope.COMMON)
                    )
                }
                expect(err is IllegalStateException).toBe(true)
            }
        } finally {
            tempDir.deleteRecursively()
        }
    }

    it("GenericUiGenerateIosAppTask covers execute(), entitlements, AppDelegate bridge methods, compiled backend assets/lproj, and iPadOS mode") {
        val tempDir = Files.createTempDirectory("w14_ios_").toFile()
        try {
            val reg = GenericUiExtensionContributorRegistry
            val customIosContrib = W14CustomRegistryContributor(
                id = "w14-ios-contrib",
                extensionModulePath = ":extensions:test:w14ios",
                appleContrib = AppleMobileExtensionContribution(
                    backgroundModes = listOf("fetch", "  "),
                    userActivityTypes = listOf("com.w14.activity", " "),
                    infoPlistEntries = mapOf("W14BoolTrue" to true, "W14BoolFalse" to false, "W14Int" to 7, "W14Str" to "ok"),
                    entitlements = mapOf(
                        "com.apple.developer.associated-domains" to listOf("applinks:w14.example.com"),
                        "aps-environment" to "development",
                        "com.w14.flag" to true,
                        "com.w14.num" to 42
                    )
                ),
                bridgeMethods = listOf(
                    ExtensionAppDelegateBridgeMethod(
                        kotlinBridgeMethodName = "onOpenUrl",
                        kotlinParameters = "url: String",
                        kotlinBodyExpression = "Unit",
                        swiftDelegateSignature = "func application(_ app: UIApplication,\n open url: URL) -> Bool",
                        swiftDelegateBody = "return true"
                    ),
                    ExtensionAppDelegateBridgeMethod(
                        kotlinBridgeMethodName = "onDidFinish",
                        kotlinParameters = "",
                        kotlinBodyExpression = "Unit",
                        swiftDelegateSignature = "func applicationDidBecomeActive(_ app: UIApplication)",
                        swiftDelegateBody = "print(\"active\")"
                    )
                )
            )
            reg.register(customIosContrib)

            val projDir = File(tempDir, "proj").apply { mkdirs() }
            File(projDir, "icon.png").writeBytes(ByteArray(0))
            val resDir = File(projDir, "build/generated/genericui/resources/backends/ipados").apply {
                File(this, "Assets.xcassets/CustomColor.colorset/Contents.json").apply { parentFile?.mkdirs(); writeText("{}") }
                File(this, "Assets.xcassets/Splash.png").apply { parentFile?.mkdirs(); writeBytes(byteArrayOf(1, 2)) }
                File(this, "gui/theme.css").apply { parentFile?.mkdirs(); writeText("body{}") }
                File(this, "app/data.txt").apply { parentFile?.mkdirs(); writeText("hello") }
                File(this, "en.lproj/Localizable.strings").apply { parentFile?.mkdirs(); writeText("\"hi\" = \"hi\";") }
            }
            expect(resDir.isDirectory).toBe(true)

            val proj = ProjectBuilder.builder().withProjectDir(projDir).withName("w14IosProj").build()
            val task = proj.tasks.register("w14GenIos", GenericUiGenerateIosAppTask::class.java).get()
            val outDir = File(tempDir, "ios-out")
            task.outputDirectory.set(outDir)
            task.projectRootPath.set(projDir.absolutePath)
            task.appName.set("W14iPad")
            task.appId.set("com.w14.ipad")
            task.appVersion.set("1.0.0")
            task.gitHash.set("deadbeef")
            task.deviceFamily.set(GenericUiGenerateIosAppTask.DEVICE_FAMILY_IPAD)
            task.frameworkName.set("123-my-framework")
            task.supportedOrientations.set(listOf("   "))
            task.enabledExtensionModulePaths.set(listOf(":extensions:test:w14ios"))
            task.generateIosApp()

            expect(File(outDir, "Info.plist").readText().contains("GenericUIGitCommit")).toBe(true)
            expect(File(outDir, "App123MyFramework.entitlements").readText().contains("applinks:w14.example.com")).toBe(true)
            expect(File(outDir, "iOSApp.swift").readText().contains("GenericUiIosAppDelegateAdaptor")).toBe(true)
            expect(File(outDir, "ipadosApp.xcodeproj/project.pbxproj").readText().contains("CODE_SIGN_ENTITLEMENTS")).toBe(true)
            expect(File(outDir, "Resources/gui/theme.css").isFile).toBe(true)
            expect(File(outDir, "Resources/app/data.txt").isFile).toBe(true)
            expect(File(outDir, "en.lproj/Localizable.strings").isFile).toBe(true)
            expect(File(outDir, "Assets.xcassets/CustomColor.colorset/Contents.json").isFile).toBe(true)

            expect(GenericUiGenerateIosAppTask.sanitizeFrameworkName("   ")).toBe("GenericUiApp")
        } finally {
            GenericUiExtensionContributorRegistry.clearCustomContributors()
            tempDir.deleteRecursively()
        }
    }

    it("GenericUiGradlePlugin & GenericUiMultiplatformConfigurator cover Android/Swing task configuration, packaging, staging, and target wiring") {
        val tempDir = Files.createTempDirectory("w14_full_plugin_").toFile()
        try {
            val rootDir = File(tempDir, "GenericUI").apply { mkdirs() }
            File(rootDir, "desktop/build.gradle.kts").apply { parentFile?.mkdirs(); writeText("//") }
            val extDemoDir = File(rootDir, "extensions/demo").apply { mkdirs() }
            val upstreamDir = File(rootDir, "upstream").apply { mkdirs() }
            val appDir = File(rootDir, "app").apply { mkdirs() }

            File(upstreamDir, "build/generated/genericui/module-resources/resources/META-INF/genericui/module-resources").mkdirs()
            File(appDir, "src/commonMain/kotlin/com/w14/Main.kt").apply {
                parentFile?.mkdirs()
                writeText("package com.w14\n@MainAppFragment\nclass MainView\n", Charsets.UTF_8)
            }
            File(appDir, "src/commonMain/resources/styles/theme.scss").apply {
                parentFile?.mkdirs()
                writeText("\$primary: #224466;\n", Charsets.UTF_8)
            }

            val rootProj = ProjectBuilder.builder().withProjectDir(rootDir).withName("GenericUI").build()
            val upstreamProj = ProjectBuilder.builder().withProjectDir(upstreamDir).withParent(rootProj).withName("upstream").build()
            val appProj = ProjectBuilder.builder().withProjectDir(appDir).withParent(rootProj).withName("app").build()
            appProj.group = "com.w14.grp"
            appProj.version = "2.5.0"

            val ssContainer = appProj.objects.domainObjectContainer(W14FakeSourceSet::class.java) { ssName ->
                W14FakeSourceSet(
                    ssName,
                    appProj.objects.sourceDirectorySet("k_$ssName", "k_$ssName"),
                    appProj.objects.sourceDirectorySet("r_$ssName", "r_$ssName")
                )
            }.apply {
                for (n in listOf(
                    "commonMain", "commonTest", "systemMain", "systemTest", "appleMain", "appleTest",
                    "jvmCommon", "jvmCommonTest", "jvmMain", "jvmTest", "desktopCommon", "desktopMain",
                    "desktopTest", "nativeDesktopCommon", "nativeDesktopMain", "nativeDesktopTest",
                    "windowsMain", "macMain", "macosMain", "macosArm64Main", "macosArm64Test",
                    "linuxCommon", "linuxMain", "linuxTest", "linuxX64Main", "linuxX64Test",
                    "linuxArm64Main", "linuxArm64Test", "gtkMain", "kdeMain",
                    "mobileCommon", "mobileMain", "mobileTest", "androidMain", "androidTest",
                    "androidUnitTest", "androidHostTest", "iosCommon", "iosCommonTest",
                    "iosMain", "iosTest", "iosArm64Main", "iosArm64Test", "iosSimulatorArm64Main",
                    "iosSimulatorArm64Test", "ipadosMain", "ipadosTest", "webMain", "jsMain", "wasmJsMain",
                    "swingMain", "cursesMain"
                )) {
                    maybeCreate(n)
                }
            }
            val fakeTargets = appProj.objects.domainObjectContainer(W14FakeNativeTarget::class.java) { tName ->
                val comps = appProj.objects.domainObjectContainer(W14FakeCompilation::class.java) { cName ->
                    W14FakeCompilation(ssContainer.maybeCreate("${tName}_$cName"))
                }
                W14FakeNativeTarget(tName, comps)
            }.apply {
                for (t in listOf("mingwX64", "macosArm64", "linuxX64", "linuxArm64", "iosArm64", "iosSimulatorArm64")) {
                    maybeCreate(t)
                }
            }
            val fakeAndroid = W14FakeAndroidTarget()
            appProj.extensions.add("kotlin", W14FakeKotlinExt(ssContainer, fakeTargets, fakeAndroid))

            for (cfg in listOf(
                "commonMainImplementation", "commonTestImplementation", "systemMainImplementation",
                "appleMainImplementation", "jvmCommonImplementation", "jvmMainImplementation",
                "jvmMainRuntimeOnly", "desktopCommonImplementation", "nativeDesktopCommonImplementation",
                "windowsMainImplementation", "macMainImplementation", "macosMainImplementation",
                "linuxCommonImplementation", "gtkMainImplementation", "kdeMainImplementation",
                "mobileCommonImplementation", "androidMainImplementation", "androidHostTestImplementation",
                "androidUnitTestImplementation", "webMainImplementation", "compileClasspath"
            )) {
                appProj.configurations.maybeCreate(cfg)
            }
            appProj.dependencies.add("commonMainImplementation", upstreamProj)
            appProj.configurations.getByName("compileClasspath").let { cfg ->
                val fakeJar = File(tempDir, "upstream.jar")
                JarOutputStream(fakeJar.outputStream().buffered()).use { jos ->
                    jos.putNextEntry(JarEntry("META-INF/MANIFEST.MF"))
                    jos.write("Manifest-Version: 1.0\n".toByteArray())
                    jos.closeEntry()
                }
                appProj.dependencies.add("compileClasspath", appProj.files(fakeJar))
            }

            val plugin = W14ExposedGradlePlugin()
            plugin.apply(appProj)

            val guiExt = appProj.extensions.getByType(GenericUiExtension::class.java)
            val knodeExt = appProj.extensions.getByType(KNodeExtension::class.java)
            guiExt.apply {
                application.baseName = "W14Full"
                application.desktop.macosTrayIcon = "mactray.png"
                application.desktop.macLocalNetworkUsageDescription = "Discover LAN"
                application.desktop.macBonjourServices.add("_http._tcp")
                styles.compileSass = true
                styles.precompileToKotlin = true
                styles.generateWebCss = true
                testing.enabled = true
                testing.perTestTimeoutMs = 5555L
                testing.testTimeoutSeconds = 33L
                graphics.bundleAngleOnWindows = true
                graphics.bundleMoltenVkOnApple = true
                graphics.bundleShaderc = true
                graphics.bundleVlcOnDesktop = true
                extensions.serviceWorkerEnabled = true
                extensions.schemaEnabled = true
                modules { fs() }
                android {
                    variant("development") {
                        applicationIdSuffix = ".dev"
                        versionNameSuffix = "-dev"
                        manifest {
                            versionName = "2.5.1"
                            versionCode = 251
                            minSdk = 26
                            compileSdk = 35
                            targetSdk = 35
                        }
                    }
                }
                backends {
                    windows(true)
                    macos(true)
                    gtk(true)
                    kde(true)
                    swing(true)
                    android(true)
                    ios(true)
                    ipados(true)
                    web(true)
                }
            }

            // Trigger configure + onAfterEvaluate
            val knodeBoot = appProj.tasks.named("generateKNodeBootstrap", KNodeGeneratedBootstrapTask::class.java)
            plugin.callOnAfterEvaluate(appProj, knodeExt, File(tempDir, "boot"), knodeBoot)
            plugin.callWireJestTesting(appProj, knodeExt)
            val realKjest = appProj.extensions.getByType(com.nexustools.knode.jest.gradle.KJestExtension::class.java)
            expect(realKjest.timeoutMs.get()).toBe(5555L)
            expect(realKjest.taskTimeoutSeconds.get()).toBe(33L)
            val spiCtx = plugin.callBuildSpiContext(appProj, knodeExt)
            val bootCalls = plugin.callCollectBootstrapCalls(KNodeTargetScope.COMMON, knodeExt, spiCtx)
            expect(bootCalls).toEqual(emptyList<String>())

            // Evaluate registered lazy tasks so their configure providers execute
            val pkgAndroidTask = appProj.tasks.findByName("packageGenericUiAndroidDevelopmentApk") as? GenericUiPackageAndroidApkTask
            expect(pkgAndroidTask != null).toBe(true)
            expect(pkgAndroidTask!!.appId.get()).toBe("com.w14.grp.dev")
            expect(pkgAndroidTask.appVersion.get()).toBe("2.5.1-dev")
            expect(pkgAndroidTask.versionCode.get()).toBe(251)
            expect(pkgAndroidTask.minSdk.get()).toBe(26)
            expect(pkgAndroidTask.compileSdk.get()).toBe(35)
            expect(pkgAndroidTask.targetSdk.get()).toBe(35)

            val angleTask = appProj.tasks.findByName("bundleGenericUiAngle") as? GenericUiNativeBundleTask
            expect(angleTask?.bundleEnabled?.get()).toBe(true)
            val vulkanTask = appProj.tasks.findByName("bundleGenericUiVulkan") as? GenericUiNativeBundleTask
            expect(vulkanTask?.bundleEnabled?.get()).toBe(true)
            val webDistTask = appProj.tasks.findByName("packageGenericUiWebDevelopmentDistribution") as? GenericUiWebDistributionTask
            expect(webDistTask != null).toBe(true)
            expect(webDistTask!!.appVersion.get().isNotBlank()).toBe(true)

            if (appProj.plugins.hasPlugin("com.android.kotlin.multiplatform.library")) {
                val hostTestRJar = appProj.tasks.findByName("packageGenericUiAndroidHostTestRJar") as? Jar
                expect(hostTestRJar != null).toBe(true)
            }

            // Also execute GenericUiMultiplatformConfigurator.configure + build target doLast actions for Windows/Mac/Linux
            GenericUiMultiplatformConfigurator.configure(appProj, knodeExt, File(tempDir, "boot2"))

            val buildDir = appProj.layout.buildDirectory.asFile.get()
            // Stage fake native outputs for Windows, macOS, and Linux so dist doLast actions copy & clean them
            val winBin = File(buildDir, "bin/mingwX64/debugExecutable").apply { mkdirs() }
            File(winBin, "W14Full.exe").writeBytes(byteArrayOf(0x4D, 0x5A))
            File(winBin, "stale.dll.a").writeBytes(byteArrayOf(1))
            val macBin = File(buildDir, "bin/macosArm64/debugExecutable").apply { mkdirs() }
            File(macBin, "W14Full.kexe").writeBytes(byteArrayOf(0xCF.toByte(), 0xFA.toByte(), 0xED.toByte(), 0xFE.toByte()))
            File(macBin, "libsample.dylib").writeBytes(byteArrayOf(1, 2))
            val gtkBin = File(buildDir, "bin/linuxX64/gtkDebugExecutable").apply { mkdirs() }
            File(gtkBin, "W14Full-gtk.kexe").writeBytes(byteArrayOf(0x7F, 0x45, 0x4C, 0x46))
            val kdeBin = File(buildDir, "bin/linuxX64/kdeDebugExecutable").apply { mkdirs() }
            File(kdeBin, "W14Full-kde.kexe").writeBytes(byteArrayOf(0x7F, 0x45, 0x4C, 0x46))

            for (taskName in listOf("developmentWindows", "developmentMac", "developmentLinuxGtk", "developmentLinuxKde")) {
                val t = appProj.tasks.findByName(taskName)
                expect(t != null).toBe(true)
                t!!.actions.forEach { it.execute(t) }
            }
            expect(File(buildDir, "dist/windows/x64/development/W14Full.exe").isFile).toBe(true)
            val resolvedMacAppName = guiExt.application.desktop.appName
                .ifBlank { guiExt.app.name }
                .ifBlank { guiExt.application.baseName }
                .ifBlank { appProj.name }
            expect(File(buildDir, "dist/mac/development/$resolvedMacAppName.app/Contents/Info.plist").isFile).toBe(true)
            expect(File(buildDir, "dist/linux-gtk/x64/development/W14Full-gtk.kexe").isFile).toBe(true)
            expect(File(buildDir, "dist/linux-kde/x64/development/W14Full-kde.kexe").isFile).toBe(true)

            // assembleMacosAppBundle directly with secondary helper app & isMachOBinary
            val compCls = GenericUiMultiplatformConfigurator.Companion::class.java
            val isMachOM = compCls.getDeclaredMethod("isMachOBinary", File::class.java).apply { isAccessible = true }
            val machFile = File(tempDir, "macho.bin").apply { writeBytes(byteArrayOf(0xCF.toByte(), 0xFA.toByte(), 0xED.toByte(), 0xFE.toByte())) }
            expect(isMachOM.invoke(GenericUiMultiplatformConfigurator, machFile)).toBe(true)
            expect(isMachOM.invoke(GenericUiMultiplatformConfigurator, File(tempDir, "missing.bin"))).toBe(false)

            val secHelperExe = File(macBin, "w14helper.kexe").apply { writeBytes(byteArrayOf(0xCF.toByte(), 0xFA.toByte(), 0xED.toByte(), 0xFE.toByte())) }
            expect(secHelperExe.isFile).toBe(true)
            val assembleMacM = compCls.getDeclaredMethod(
                "assembleMacosAppBundle",
                Project::class.java,
                GenericUiExtension::class.java,
                File::class.java,
                File::class.java,
                List::class.java,
                String::class.java,
                Boolean::class.javaPrimitiveType,
                Boolean::class.javaPrimitiveType,
                List::class.java
            ).apply { isAccessible = true }
            val macHelperDist = File(tempDir, "mac-helper-dist").apply { mkdirs() }
            assembleMacM.invoke(
                GenericUiMultiplatformConfigurator,
                appProj,
                guiExt,
                buildDir,
                macHelperDist,
                listOf(macBin),
                "development",
                true,
                true,
                listOf(
                    SecondaryDesktopExecutableContribution(
                        binaryBaseName = "w14helper",
                        entryPointFqn = "com.w14.helperMain",
                        macosHelperBundleSuffix = "Helper",
                        macosHelperBundleIdSuffix = "helper"
                    )
                )
            )
            expect(File(macHelperDist, "$resolvedMacAppName.app/Contents/Helpers/$resolvedMacAppName Helper.app/Contents/Info.plist").isFile).toBe(true)

            // Verify resolveUpstreamResourceClasspathFiles & resolveUpstreamThemeAndManifestPaths & isGenericUiLibraryModule on :extensions:demo
            expect(GenericUiGradlePlugin.resolveUpstreamResourceClasspathFiles(appProj).isNotEmpty()).toBe(true)
            expect(GenericUiGradlePlugin.resolveUpstreamThemeAndManifestPaths(appProj, guiExt).isNotEmpty()).toBe(true)
            val extensionsParentProj = ProjectBuilder.builder().withProjectDir(File(rootDir, "extensions")).withParent(rootProj).withName("extensions").build()
            val extDemoProj = ProjectBuilder.builder().withProjectDir(extDemoDir).withParent(extensionsParentProj).withName("demo").build()
            expect(extDemoProj.path).toBe(":extensions:demo")
            val isLibM = GenericUiGradlePlugin::class.java.getDeclaredMethod("isGenericUiLibraryModule", Project::class.java)
                .apply { isAccessible = true }
            expect(isLibM.invoke(plugin, extDemoProj)).toBe(true)
            expect(isLibM.invoke(plugin, appProj)).toBe(false)
        } finally {
            tempDir.deleteRecursively()
        }
    }
}
