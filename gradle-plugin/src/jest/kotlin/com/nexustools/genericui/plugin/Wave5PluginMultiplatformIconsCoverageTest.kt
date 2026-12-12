package com.nexustools.genericui.plugin

import com.nexustools.genericui.plugin.spi.ExtensionAppDelegateBridgeMethod
import com.nexustools.genericui.plugin.spi.ExtensionBuildContext
import com.nexustools.genericui.plugin.spi.ExtensionCodegenContribution
import com.nexustools.genericui.plugin.spi.ExtensionIncludedBuildJvmDependency
import com.nexustools.genericui.plugin.spi.ExtensionMainLaunchHook
import com.nexustools.genericui.plugin.spi.GenericUiDiscoveredSymbol
import com.nexustools.genericui.plugin.spi.GenericUiExtensionContributor
import com.nexustools.genericui.plugin.spi.GenericUiExtensionContributorRegistry
import com.nexustools.knode.jest.dsl.JestSuite
import com.nexustools.knode.jest.dsl.JestSuiteNode
import com.nexustools.knode.jest.dsl.expect
import com.nexustools.knode.jest.dsl.jestSuite
import org.gradle.api.Action
import org.gradle.testfixtures.ProjectBuilder
import java.io.File
import java.nio.file.Files

@JestSuite
val wave5PluginMultiplatformIconsSuite: JestSuiteNode = jestSuite("Wave5 Plugin, Multiplatform, SourceSets, Registry & Icons Coverage") {

    it("GenericUiSourceSetsConfig exercises all DSL Action methods and maybeCreate aliases", timeoutMs = 30_000L) {
        val cfg = GenericUiSourceSetsConfig()
        val a = Action<GenericUiSourceSetSpec> {
            kotlinSrcDir("src/${name}/kotlin")
        }
        cfg.common(a); cfg.commonMain(a); cfg.commonTest(a)
        cfg.web(a); cfg.webMain(a); cfg.webTest(a)
        cfg.systemCommon(a); cfg.systemMain(a); cfg.systemTest(a)
        cfg.desktopCommon(a); cfg.desktopMain(a); cfg.desktopTest(a)
        cfg.swing(a); cfg.swingMain(a); cfg.swingTest(a)
        cfg.nativeDesktopCommon(a); cfg.nativeDesktopMain(a); cfg.nativeDesktopTest(a)
        @Suppress("DEPRECATION")
        run {
            cfg.desktopNativeCommon(a); cfg.desktopNativeMain(a); cfg.desktopNativeTest(a)
        }
        cfg.windows(a); cfg.windowsMain(a); cfg.windowsTest(a)
        cfg.mac(a); cfg.macMain(a); cfg.macosMain(a); cfg.macTest(a); cfg.macosTest(a)
        cfg.linuxCommon(a); cfg.linuxMain(a); cfg.linuxTest(a)
        cfg.gtk(a); cfg.gtkMain(a); cfg.gtkTest(a)
        cfg.kde(a); cfg.kdeMain(a); cfg.kdeTest(a)
        cfg.mobileCommon(a); cfg.mobileMain(a); cfg.mobileTest(a)
        cfg.android(a); cfg.androidMain(a); cfg.androidTest(a)
        cfg.iosCommon(a); cfg.iosCommonMain(a); cfg.iosCommonTest(a)
        cfg.appleCommon(a); cfg.appleMain(a); cfg.appleTest(a)
        cfg.jvmCommon(a); cfg.jvmCommonTest(a)
        cfg.ios(a); cfg.iosMain(a); cfg.iosTest(a)
        cfg.ipados(a); cfg.ipadosMain(a); cfg.ipad(a); cfg.ipadMain(a); cfg.ipadosTest(a); cfg.ipadTest(a)

        @Suppress("DEPRECATION")
        expect(cfg.desktopNativeCommon === cfg.nativeDesktopCommon).toBe(true)
        @Suppress("DEPRECATION")
        expect(cfg.desktopNativeMain === cfg.nativeDesktopMain).toBe(true)
        @Suppress("DEPRECATION")
        expect(cfg.desktopNativeTest === cfg.nativeDesktopTest).toBe(true)

        val aliases = listOf(
            "common", "commonTest", "jsMain", "webTest", "system", "systemTest",
            "apple", "appleTest", "jvmCommon", "jvmCommonTest", "desktop", "desktopTest",
            "jvmMain", "jvmTest", "desktopNative", "nativeDesktopTest", "mingwX64Main",
            "windowsTest", "macos", "macosTest", "linux", "linuxTest", "gtk", "gtkTest",
            "kde", "kdeTest", "mobile", "mobileTest", "android", "androidUnitTest",
            "iosCommon", "iosCommonTest", "ios", "iosTest", "ipad", "ipadTest", "unknownName"
        )
        for (alias in aliases) {
            expect(cfg.maybeCreate(alias).name.isNotEmpty()).toBe(true)
        }
    }

    it("GenericUiExtensionContributorRegistry covers JSON discovery dirs, SPI queries, companion modules, and instantiation errors", timeoutMs = 30_000L) {
        val tempRoot = Files.createTempDirectory("wave5-ext-registry").toFile()
        try {
            val metaExt = File(tempRoot, "META-INF/genericui/extensions").apply { mkdirs() }
            File(metaExt, "alpha.json").writeText(
                """
                {
                  "id": "wave5-alpha",
                  "extensionModulePath": ":extensions:custom:alpha",
                  "targetScopes": ["common"],
                  "companionModules": {":extensions:custom:beta": ":extensions:custom:alpha_beta"}
                }
                """.trimIndent()
            )
            val srcResExt = File(tempRoot, "src/commonMain/resources/META-INF/genericui/extensions").apply { mkdirs() }
            File(srcResExt, "beta.json").writeText(
                """
                {
                  "id": "wave5-beta",
                  "extensionModulePath": ":extensions:custom:beta",
                  "targetScopes": ["common"]
                }
                """.trimIndent()
            )
            val repoExtDir = File(tempRoot, "extensions/gamma/src/commonMain/resources/META-INF/genericui/extensions").apply { mkdirs() }
            File(repoExtDir, "gamma.json").writeText(
                """
                {
                  "id": "wave5-gamma",
                  "extensionModulePath": ":extensions:custom:gamma",
                  "targetScopes": ["android"]
                }
                """.trimIndent()
            )
            val extraDir1 = File(tempRoot, "extra1").apply {
                File(this, "META-INF/genericui/extensions/d1.json").apply {
                    parentFile.mkdirs()
                    writeText("""{"id":"wave5-d1","extensionModulePath":":extensions:custom:d1","targetScopes":["common"]}""")
                }
            }
            val extraDir2 = File(tempRoot, "extra2/extensions").apply {
                mkdirs()
                File(this, "d2.json").writeText("""{"id":"wave5-d2","extensionModulePath":":extensions:custom:d2","targetScopes":["common"]}""")
            }

            val allDescs = GenericUiExtensionContributorRegistry.allDescriptors(tempRoot, listOf(extraDir1, extraDir2))
            expect(allDescs.any { it.id == "wave5-alpha" }).toBe(true)
            expect(allDescs.any { it.id == "wave5-beta" }).toBe(true)
            expect(allDescs.any { it.id == "wave5-gamma" }).toBe(true)
            expect(allDescs.any { it.id == "wave5-d1" }).toBe(true)
            expect(allDescs.any { it.id == "wave5-d2" }).toBe(true)

            val companions = GenericUiExtensionContributorRegistry.companionModulesFor(
                ":extensions:custom:beta",
                GenericUiVariantScope.COMMON,
                tempRoot
            )
            expect(companions[":extensions:custom:alpha"]).toBe(":extensions:custom:alpha_beta")
            expect(GenericUiExtensionContributorRegistry.companionModulesFor(" ", GenericUiVariantScope.COMMON, tempRoot).isEmpty()).toBe(true)

            var validatedCalled = false
            val customContrib = object : GenericUiExtensionContributor {
                override val id: String = "wave5-rich-contrib"
                override val extensionModulePath: String = ":ext:wave5rich"
                override val requiredSwingRuntimeClasses: List<String> = listOf("com.example.SwingNeeded")
                override val secondaryExecutableNames: List<String> = listOf("wave5-helper")
                override val secondaryExecutableSuffixes: List<String> = listOf("-w5")
                override val trayIconOptionKeys: List<String> = listOf("trayKey")
                override val macosTrayIconOptionKeys: List<String> = listOf("macTrayKey")
                override val macosLocalNetworkDescOptionKeys: List<String> = listOf("macLanDescKey")
                override val macosBonjourServicesOptionKeys: List<String> = listOf("macBonjourKey")
                override val includedBuildJvmDependencies: List<ExtensionIncludedBuildJvmDependency> = listOf(
                    ExtensionIncludedBuildJvmDependency("Wave5Lib", "com.wave5", listOf(":core"), requiredClasses = listOf("com.wave5.Core"))
                )
                override fun contributeThemeScss(context: ExtensionBuildContext): String = ".rich-theme { color: red; }"
                override fun validate(context: ExtensionBuildContext, symbols: List<GenericUiDiscoveredSymbol>) {
                    validatedCalled = true
                }
                override fun contributeCodegen(context: ExtensionBuildContext): List<ExtensionCodegenContribution> =
                    listOf(ExtensionCodegenContribution("w5", "w5Task", "w5kind", "generated/w5"))
                override fun contributeMainLaunchHooks(backendScope: GenericUiVariantScope, context: ExtensionBuildContext): List<ExtensionMainLaunchHook> =
                    listOf(ExtensionMainLaunchHook(GenericUiVariantScope.COMMON, listOf("com.w5.Hook.init()")))
                override fun contributeAppDelegateBridgeMethods(context: ExtensionBuildContext): List<ExtensionAppDelegateBridgeMethod> =
                    listOf(ExtensionAppDelegateBridgeMethod("onW5Event", "flag: Boolean", "com.w5.Bridge.onEvent(flag)", "func onW5Event()", "return"))
            }

            GenericUiExtensionContributorRegistry.register(customContrib)
            try {
                val activeSet = setOf(":ext:wave5rich")
                val ctx = ExtensionBuildContext(
                    projectRootDir = tempRoot,
                    projectName = "app",
                    appId = "com.example.app",
                    appName = "App",
                    appVersion = "1.0",
                    baseName = "App",
                    generatedPackageName = "com.example.gen",
                    enabledExtensionModulePaths = activeSet
                )
                expect(GenericUiExtensionContributorRegistry.collectThemeScssContributions(ctx).size).toBe(1)
                GenericUiExtensionContributorRegistry.validateActiveContributors(ctx)
                expect(validatedCalled).toBe(true)
                expect(GenericUiExtensionContributorRegistry.collectCodegenContributions(ctx).size).toBe(1)
                expect(GenericUiExtensionContributorRegistry.collectMainLaunchHooks(GenericUiVariantScope.COMMON, ctx).size).toBe(1)
                expect(GenericUiExtensionContributorRegistry.collectAppDelegateBridgeMethods(ctx).size).toBe(1)
                expect(GenericUiExtensionContributorRegistry.collectIncludedBuildJvmDependencies(activeSet, tempRoot).size).toBe(1)
                expect(GenericUiExtensionContributorRegistry.collectRequiredSwingRuntimeClasses(activeSet, tempRoot).contains("com.wave5.Core")).toBe(true)
                expect(GenericUiExtensionContributorRegistry.collectSecondaryExecutableNames(activeSet, tempRoot).contains("wave5-helper")).toBe(true)
                expect(GenericUiExtensionContributorRegistry.collectSecondaryExecutableSuffixes(activeSet, tempRoot).contains("-w5")).toBe(true)
                expect(GenericUiExtensionContributorRegistry.collectTrayIconOptionKeys(activeSet, tempRoot)).toEqual(listOf("trayKey"))
                expect(GenericUiExtensionContributorRegistry.collectMacosTrayIconOptionKeys(activeSet, tempRoot)).toEqual(listOf("macTrayKey"))
                expect(GenericUiExtensionContributorRegistry.collectMacosLocalNetworkDescOptionKeys(activeSet, tempRoot)).toEqual(listOf("macLanDescKey"))
                expect(GenericUiExtensionContributorRegistry.collectMacosBonjourServicesOptionKeys(activeSet, tempRoot)).toEqual(listOf("macBonjourKey"))
                expect(GenericUiExtensionContributorRegistry.allBinaryCodecScanSpecs(activeSet, tempRoot).isEmpty()).toBe(true)
            } finally {
                GenericUiExtensionContributorRegistry.unregister(customContrib)
            }

            // Missing contributorClass & non-contributor class errors
            var missingClassErr: IllegalStateException? = null
            try {
                GenericUiExtensionContributorRegistry.parseJsonContributor(
                    """{"id":"bad1","extensionModulePath":":ext:bad1","contributorClass":"com.nope.DoesNotExist"}"""
                )
            } catch (ex: IllegalStateException) {
                missingClassErr = ex
            }
            expect(missingClassErr?.message?.contains("missing contributorClass") == true).toBe(true)

            var wrongTypeErr: IllegalStateException? = null
            try {
                GenericUiExtensionContributorRegistry.parseJsonContributor(
                    """{"id":"bad2","extensionModulePath":":ext:bad2","contributorClass":"java.lang.String"}"""
                )
            } catch (ex: IllegalStateException) {
                wrongTypeErr = ex
            }
            expect(wrongTypeErr?.message?.contains("does not implement GenericUiExtensionContributor") == true).toBe(true)
        } finally {
            tempRoot.deleteRecursively()
        }
    }

    it("GenericUiDefaultIconProvider exercises repository icon fallbacks, SVG path rendering (all commands), ICO/ICNS/PNG conversion", timeoutMs = 30_000L) {
        val tempRoot = Files.createTempDirectory("wave5-default-icons").toFile()
        try {
            val outDir = File(tempRoot, "out").apply { mkdirs() }
            // Repo root with invalid icon files triggers classpath/SVG fallback paths
            File(tempRoot, "icon.svg").writeText("not-svg")
            File(tempRoot, "icon.png").writeBytes(byteArrayOf(1, 2, 3))
            File(tempRoot, "icon.ico").writeBytes(byteArrayOf(1, 2, 3))
            expect(GenericUiDefaultIconProvider.loadDefaultIconSvgText(tempRoot).contains("<svg")).toBe(true)
            expect(GenericUiDefaultIconProvider.loadDefaultIconPngBytes(tempRoot).size > 8).toBe(true)
            expect(GenericUiDefaultIconProvider.loadDefaultIconIcoBytes(tempRoot).size > 22).toBe(true)

            // Valid SVG using all path commands (M, m, L, l, H, h, V, v, Q, q, T, t, C, c, S, s, A, a, Z)
            val richSvg = """
                <svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 64 64">
                    <defs>
                        <linearGradient id="g1" x1="0" y1="0" x2="64" y2="64">
                            <stop offset="0%" stop-color="#FF0000"/>
                            <stop offset="100%" stop-color="#0000FF"/>
                        </linearGradient>
                    </defs>
                    <rect x="2" y="2" width="60" height="60" rx="8" fill="url(#g1)"/>
                    <circle cx="32" cy="32" r="20" fill="#00FF0080"/>
                    <ellipse cx="32" cy="32" rx="12" ry="8" fill="rgba(255,255,255,0.5)"/>
                    <line x1="4" y1="4" x2="60" y2="60" stroke="#FFF" stroke-width="2"/>
                    <polyline points="8,50 20,40 32,50" fill="none" stroke="#000"/>
                    <polygon points="40,10 52,18 44,26" fill="rgb(255,200,0)"/>
                    <path d="M 10 10 m 2 2 L 20 12 l 4 4 H 30 h 4 V 20 v 4 Q 32 30 26 30 q -4 2 -8 0 T 14 34 t -4 4 C 12 44 18 44 20 40 c 2 -2 4 -2 6 0 S 34 46 38 42 s 4 -4 6 0 A 8 6 0 1 1 50 50 a 0 4 0 0 0 -6 4 Z" fill="#123456" stroke="#fff"/>
                </svg>
            """.trimIndent()
            val svgFile = File(tempRoot, "rich.svg").apply { writeText(richSvg) }
            val pngBytes = GenericUiDefaultIconProvider.renderSvgTextToPngBytes(richSvg, 64)
            expect(pngBytes.size > 64).toBe(true)

            val icoOut = GenericUiDefaultIconProvider.ensureWindowsIcoFromSourceOrDefault(svgFile, tempRoot, outDir)
            expect(icoOut.isFile && icoOut.length() > 100L).toBe(true)
            val icnsOut = GenericUiDefaultIconProvider.ensureAppleIcnsFromSourceOrDefault(svgFile, tempRoot, outDir)
            expect(icnsOut.isFile && icnsOut.length() > 100L).toBe(true)
            val pngOut = GenericUiDefaultIconProvider.ensurePngFromSourceOrDefault(svgFile, tempRoot, outDir, requestedSizeOverride = 128)
            expect(pngOut.isFile && pngOut.length() > 100L).toBe(true)

            // Fallback when sourceIconFile is missing
            val fallbackIco = GenericUiDefaultIconProvider.ensureWindowsIcoFromSourceOrDefault(File(tempRoot, "missing.png"), tempRoot, outDir, "fallback.ico")
            expect(fallbackIco.isFile && fallbackIco.length() > 22L).toBe(true)
        } finally {
            tempRoot.deleteRecursively()
        }
    }

    it("GenericUiGradlePlugin & GenericUiMultiplatformConfigurator resolve task providers, extension options, project deps, and evaluation wiring", timeoutMs = 60_000L) {
        val tempRoot = Files.createTempDirectory("wave5-plugin-eval").toFile()
        try {
            val rootProj = ProjectBuilder.builder().withProjectDir(tempRoot).withName("rootApp").build()
            val libDir = File(tempRoot, "sharedLib").apply {
                mkdirs()
                File(this, "src/commonMain/resources/theme.scss").apply {
                    parentFile.mkdirs()
                    writeText(".shared { color: #123; }")
                }
            }
            val subProj = ProjectBuilder.builder().withProjectDir(libDir).withName("sharedLib").withParent(rootProj).build()
            subProj.configurations.create("commonMainApi")

            val appDir = File(tempRoot, "appMod").apply { mkdirs() }
            val project = ProjectBuilder.builder().withProjectDir(appDir).withName("appMod").withParent(rootProj).build()
            project.group = "com.example.wave5"
            project.version = "2.1.0"

            project.pluginManager.apply("com.nexustools.genericui")
            val ext = project.extensions.getByType(GenericUiExtension::class.java)

            ext.application {
                baseName = "Wave5App"
                mainClass = "com.example.wave5.Wave5Main"
                desktop {
                    macosTrayIcon = "tray.png"
                    macLocalNetworkUsageDescription = "Discover local devices"
                    macBonjourServices.clear()
                    macBonjourServices.addAll(listOf("_http._tcp", "_ws._tcp"))
                }
            }
            ext.backends {
                all()
            }
            project.dependencies.add("commonMainImplementation", subProj)
            ext.extensions {
                serviceWorker()
                schema()
                daemonGui {
                    enabled = true
                    coBundleDaemon = true
                    daemonId = "wave5d"
                    daemonBinaryProject = ":sharedLib"
                }
            }
            ext.android {
                variant("development") {
                    applicationIdSuffix = ".dev"
                    versionNameSuffix = "-dev"
                }
                variant("production") {
                    manifest {
                        minSdk = 26
                        compileSdk = 35
                        targetSdk = 35
                        versionCode = 42
                        versionName = "2.1.0-prod"
                    }
                }
            }

            // Evaluate lazy task providers on Android APK, Swing JAR, SW Codegen, Schema, WebDist
            val devApk = project.tasks.getByName("packageGenericUiAndroidDevelopmentApk") as GenericUiPackageAndroidApkTask
            expect(devApk.appId.get().endsWith(".dev")).toBe(true)
            expect(devApk.appVersion.get().contains("-dev")).toBe(true)
            expect(devApk.versionCode.get() > 0).toBe(true)
            expect(devApk.minSdk.get() >= 21).toBe(true)
            expect(devApk.compileSdk.get() >= 21).toBe(true)
            expect(devApk.targetSdk.get() >= 21).toBe(true)
            expect(devApk.enabledGenericUiModulePaths.get().isNotEmpty()).toBe(true)
            expect(devApk.includedBuildRootPaths.get() != null).toBe(true)
            expect(devApk.pageSize16Kb.get()).toBe(true)
            expect(devApk.manifestFile.get().asFile.name).toBe("AndroidManifest.xml")
            expect(devApk.generatedManifestResDir.get().asFile.name).toBe("res")

            val prodApk = project.tasks.getByName("packageGenericUiAndroidProductionApk") as GenericUiPackageAndroidApkTask
            expect(prodApk.versionCode.get()).toBe(42)
            expect(prodApk.appVersion.get()).toBe("2.1.0-prod")
            expect(prodApk.minSdk.get()).toBe(26)

            val swingJar = project.tasks.getByName("packageGenericUiSwingDevelopmentJar") as GenericUiPackageSwingJarTask
            expect(swingJar.baseName.get()).toBe("Wave5App")
            expect(swingJar.appName.get().isNotEmpty()).toBe(true)
            expect(swingJar.mainClass.get().isNotEmpty()).toBe(true)
            expect(swingJar.enabledGenericUiModulePaths.get().isNotEmpty()).toBe(true)

            val swCodegen = project.tasks.getByName("generateGenericUiServiceWorkerCodecs") as GenericUiCodegenTask
            expect(swCodegen.baseName.get()).toBe("Wave5App")
            expect(swCodegen.basePackageName.get().isNotEmpty()).toBe(true)
            expect(swCodegen.enabledExtensionModulePaths.get().isNotEmpty()).toBe(true)

            // Companion static helpers on GenericUiGradlePlugin
            val opts = GenericUiGradlePlugin.buildPluginExtensionOptionsStatic(ext)
            expect(opts.isNotEmpty()).toBe(true)
            val transitive = GenericUiGradlePlugin.collectTransitiveProjectDependencies(project)
            expect(transitive.any { it.name == "sharedLib" }).toBe(true)
            expect(GenericUiGradlePlugin.resolveUpstreamResourceClasspathFiles(project) != null).toBe(true)
            expect(GenericUiGradlePlugin.collectSpiThemeScssChunks(project, ext) != null).toBe(true)
            expect(GenericUiGradlePlugin.resolveUpstreamThemeAndManifestPaths(project, ext).isNotEmpty()).toBe(true)

            expect(project.tasks.findByName("developmentWindows") != null).toBe(true)
            expect(project.tasks.findByName("productionWindows") != null).toBe(true)
            expect(project.tasks.findByName("developmentSwing") != null).toBe(true)
            expect(project.tasks.findByName("developmentWeb") != null).toBe(true)
        } finally {
            tempRoot.deleteRecursively()
        }
    }
}
