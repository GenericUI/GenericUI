package com.nexustools.genericui.plugin

import org.gradle.testfixtures.ProjectBuilder
import com.nexustools.knode.jest.dsl.JestSuite
import com.nexustools.knode.jest.dsl.JestSuiteNode
import com.nexustools.knode.jest.dsl.jestSuite

@JestSuite
val genericUiGradlePluginSuite: JestSuiteNode = jestSuite("GenericUiGradlePluginTest") {

    it("plugin registers genericui extension and resolves transitive extension modules", timeoutMs = 30_000L) {

        val project = ProjectBuilder.builder().build()
        project.pluginManager.apply("java")
        project.pluginManager.apply("com.nexustools.genericui")

        val ext = project.extensions.findByType(GenericUiExtension::class.java)
        expect(ext).toBeNotNull(); if (ext == null) throw AssertionError("Expected ext to be non-null")

        ext.backends {
            windows()
            gtk()
            kde()
            android()
            ios()
            ipados()
            swing {
                useLwjglGL = true
                useVulkan = true
                targetAllDesktopClassifiers()
            }
            web()
        }
        ext.graphics {
            bundleAngleOnWindows = true
            bundleMoltenVkOnApple = true
            bundleShaderc = true
            bundleVlcOnDesktop = true
            enableVlcHdrToneMapping = true
            enableVlcHardwareDecode = true
        }
        ext.extensions {
            imageProcessing() // transitively enables gpu
            media()           // self-contained media extension (libvlc / libvlcj / native components)
            webView()         // categorized :extensions:ui:webview
            aiChat()          // transitively enables codeEditor -> canvas2d
            box2d()           // transitively enables canvas2d + canvas3d -> gpu
            box3d()           // transitively enables canvas3d + threeJs -> gpu
        }
        ext.styles {
            compileSass = true
            minify = true
        }

        expect(ext.backends.windowsEnabled).toBe(true)
        expect(ext.backends.ipadosEnabled).toBe(true)
        expect(ext.backends.requiresSharedDesktopModule).toBe(true)
        expect(ext.backends.requiresSharedMobileModule).toBe(true)
        expect(ext.backends.requiresAppleModule).toBe(true)
        expect(ext.backends.requiresJvmModule).toBe(true)
        expect(ext.backends.enabledBackendModulePaths().containsAll(
            listOf(
                ":system",
                ":jvm",
                ":apple",
                ":desktop",
                ":mobile",
                ":web"
            )
        )).toBe(true)
        expect(ext.backends.swingConfig.enabled).toBe(true)
        expect(ext.backends.swingConfig.useLwjglGL).toBe(true)
        expect(ext.backends.swingConfig.useVulkan).toBe(true)
        expect(ext.backends.swingConfig.targetClassifiers.size == 8).toBe(true)
        expect(ext.backends.swingConfig.targetClassifiers.all { it.isDesktop }).toBe(true)
        expect(ext.graphics.bundleVlcOnDesktop).toBe(true)
        expect(ext.graphics.enableVlcHdrToneMapping).toBe(true)
        expect(ext.graphics.enableVlcHardwareDecode).toBe(true)

        // Verify transitive extension resolution and :extensions:ui:webview
        expect(ext.extensions.gpuEnabled).toBe(true)
        expect(ext.extensions.imageProcessingEnabled).toBe(true)
        expect(ext.extensions.canvas2dEnabled).toBe(true)
        expect(ext.extensions.canvas3dEnabled).toBe(true)
        expect(ext.extensions.mediaEnabled).toBe(true)
        expect(ext.extensions.webViewEnabled).toBe(true)
        expect(ext.extensions.codeEditorEnabled).toBe(true)
        expect(ext.extensions.aiChatEnabled).toBe(true)
        expect(ext.extensions.threeJsEnabled).toBe(true)
        expect(ext.extensions.box2dEnabled).toBe(true)
        expect(ext.extensions.box3dEnabled).toBe(true)
        expect(GenericUiGradlePlugin.PROJECT_OF_PROJECTS_EXTENSIONS.isEmpty()).toBe(true)
        expect(ext.extensions.enabledExtensionModulePaths().containsAll(
            listOf(
                ":extensions:graphics:gpu",
                ":extensions:graphics:imageprocessing",
                ":extensions:graphics:canvas2d",
                ":extensions:graphics:canvas3d",
                ":extensions:media:media",
                ":extensions:ui:webview",
                ":extensions:ui:codeeditor",
                ":extensions:ui:aichat",
                ":extensions:graphics:threejs",
                ":extensions:physics:box2d",
                ":extensions:physics:box3d"
            )
        )).toBe(true)
        expect(ext.extensions.providerInstallerCallsForBackend(GenericUiVariantScope.ANDROID)
                .contains("com.nexustools.genericui.android.AndroidWebViewExtensionProvider.install()")).toBe(true)
        expect(ext.extensions.providerInstallerCallsForBackend(GenericUiVariantScope.IOS)
                .contains("com.nexustools.genericui.ios.IosWebViewExtensionProvider.install()")).toBe(true)
        expect(ext.extensions.providerInstallerCallsForBackend(GenericUiVariantScope.IPADOS)
                .contains("com.nexustools.genericui.ios.IosWebViewExtensionProvider.install()")).toBe(true)
        expect(ext.extensions.providerInstallerCallsForBackend(GenericUiVariantScope.WEB)
                .contains("com.nexustools.genericui.ext.webview.web.WebWebViewExtensionProvider.install()")).toBe(true)
        expect(ext.extensions.providerInstallerCallsForBackend(GenericUiVariantScope.WINDOWS)
                .contains("com.nexustools.genericui.ext.webview.desktop.DesktopWebViewExtensionProvider.install()")).toBe(true)
        expect(ext.extensions.providerInstallerCallsForBackend(GenericUiVariantScope.SWING)
                .contains("com.nexustools.genericui.ext.webview.swing.SwingWebViewExtensionProvider.install()")).toBe(true)

        expect(project.tasks.findByName("bundleGenericUiAngle")).toBeNotNull()
        expect(project.tasks.findByName("bundleGenericUiVulkan")).toBeNotNull()
        expect(project.tasks.findByName("compileGenericUiSass")).toBeNotNull()
        expect(project.tasks.findByName("printGenericUiConfig")).toBeNotNull()

    }


    it("presets allExceptSwing and allDesktopExceptSwing and composite build coordinates work", timeoutMs = 30_000L) {

        val project = ProjectBuilder.builder().build()
        project.pluginManager.apply("com.nexustools.genericui")
        val ext = project.extensions.getByType(GenericUiExtension::class.java)

        ext.backends.allExceptSwing()
        expect(ext.backends.windowsEnabled).toBe(true)
        expect(ext.backends.macosEnabled).toBe(true)
        expect(ext.backends.gtkEnabled).toBe(true)
        expect(ext.backends.kdeEnabled).toBe(true)
        expect(ext.backends.androidEnabled).toBe(true)
        expect(ext.backends.iosEnabled).toBe(true)
        expect(ext.backends.ipadosEnabled).toBe(true)
        expect(ext.backends.webEnabled).toBe(true)
        expect(!ext.backends.swingConfig.enabled).toBe(true)

        ext.backends.allNativeDesktop()
        expect(ext.backends.windowsEnabled).toBe(true)
        expect(ext.backends.macosEnabled).toBe(true)
        expect(ext.backends.gtkEnabled).toBe(true)
        expect(ext.backends.kdeEnabled).toBe(true)
        expect(!ext.backends.swingConfig.enabled).toBe(true)
        expect(!ext.backends.androidEnabled).toBe(true)
        expect(!ext.backends.iosEnabled).toBe(true)
        expect(!ext.backends.ipadosEnabled).toBe(true)
        expect(!ext.backends.webEnabled).toBe(true)

        expect(GenericUiGradlePlugin.toMavenCoordinate(":common")).toEqual("com.nexustools.genericui:common:0.1.0-SNAPSHOT")
        expect(GenericUiGradlePlugin.toMavenCoordinate(":desktop")).toEqual("com.nexustools.genericui:desktop:0.1.0-SNAPSHOT")
        expect(GenericUiGradlePlugin.toMavenCoordinate(":extensions:graphics:canvas2d")).toEqual("com.nexustools.genericui.extensions.graphics:canvas2d:0.1.0-SNAPSHOT")
        expect(GenericUiGradlePlugin.toMavenCoordinate(":extensions:game:engine2d:dsl")).toEqual("com.nexustools.genericui.extensions.game.engine2d:dsl:0.1.0-SNAPSHOT")

        // Verify precompiling SASS into Kotlin (.kt) PrecompiledStyleSheet source
        val sassTask = project.tasks.getByName("compileGenericUiSass") as GenericUiSassCompileTask
        val css = sassTask.transformSassToCss(
            """
            ${'$'}primary: #713b15;
            .page {
                background-color: ${'$'}primary;
                .menu {
                    color: #ffffff;
                    &:hover {
                        opacity: 0.9;
                    }
                }
            }
            """.trimIndent(),
            minifyOutput = false
        )
        val generatedKt = sassTask.generatePrecompiledKotlinSource(
            cssText = css,
            packageName = "com.example.styles",
            objectName = "StylePrecompiledStyleSheet",
            stylesheetName = "style"
        )
        expect(generatedKt.contains("package com.example.styles")).toBe(true)
        expect(generatedKt.contains("object StylePrecompiledStyleSheet : BlinkStyleSheet()")).toBe(true)
        expect(generatedKt.contains("override val cssResourcePath: String = \"style.css\"")).toBe(true)
        expect(generatedKt.contains("override val rawCss: String = \"\"")).toBe(true)
        expect(generatedKt.contains("override val compiledRules: List<CompiledStyleRule>")).toBe(true)
        expect(generatedKt.contains("override val ruleSet: BlinkRuleBucketMap by lazy { BlinkRuleBucketMap.fromCompiledStyleRules(compiledRules) }")).toBe(true)
        expect(generatedKt.contains("CompiledStyleRule(")).toBe(true)
        expect(generatedKt.contains("CompiledSelectorSegment(")).toBe(true)
        expect(generatedKt.contains("ComponentStyle().apply")).toBe(true)
        expect(generatedKt.contains("BlinkStyleEngine.registerStyleSheet(this)")).toBe(true)
        expect(generatedKt.contains("StyleSheetRegistry.register(name, cssResourcePath, this)")).toBe(true)
        expect(generatedKt.contains("fun install(app: IApplication)")).toBe(true)
        expect(generatedKt.contains("attachTo(app)")).toBe(true)
        expect(generatedKt.contains("selector = \".page\"")).toBe(true)
        expect(generatedKt.contains("selector = \".page .menu\"")).toBe(true)
        expect(generatedKt.contains("selector = \".page .menu:hover\"")).toBe(true)
        expect(generatedKt.contains("backgroundColor = RgbaColor(113, 59, 21, 255)")).toBe(true)
        expect(generatedKt.contains("setRawDeclaration")).toBe(false)
        expect(generatedKt.contains(".parse(")).toBe(false)
        expect(generatedKt.contains("CssTransform2D")).toBe(false)

    }


    it("compileGenericUiSass generates css files from compiled sass for the web target", timeoutMs = 30_000L) {

        val project = ProjectBuilder.builder().build()
        project.pluginManager.apply("com.nexustools.genericui")
        val ext = project.extensions.getByType(GenericUiExtension::class.java)
        ext.backends {
            web()
        }
        ext.styles {
            compileSass = true
            generateWebCss = true
            webCssBundleFileName = "bundle.css"
            sourceDir = "src/commonMain/resources"
        }

        val resourcesDir = java.io.File(project.projectDir, "src/commonMain/resources")
        val stylesSubDir = java.io.File(resourcesDir, "styles")
        val valuesSubDir = java.io.File(resourcesDir, "values")
        val drawableSubDir = java.io.File(resourcesDir, "drawable")
        stylesSubDir.mkdirs()
        valuesSubDir.mkdirs()
        drawableSubDir.mkdirs()

        java.io.File(valuesSubDir, "colors.xml").writeText(
            """
            <resources>
                <color name="brand_primary">#2563eb</color>
                <dimen name="card_pad">16dp</dimen>
            </resources>
            """.trimIndent()
        )
        java.io.File(drawableSubDir, "hero_bg.svg").writeText("<svg xmlns=\"http://www.w3.org/2000/svg\"></svg>")

        java.io.File(resourcesDir, "_tokens.scss").writeText("\$brand-bg: #112233;\n")
        java.io.File(resourcesDir, "style.scss").writeText(
            """
            @import "tokens";
            body {
                background: ${'$'}brand-bg;
                .hero {
                    color: @color/brand_primary;
                    background-image: url("@drawable/hero_bg");
                    padding: @dimen/card_pad;
                }
            }
            """.trimIndent()
        )
        java.io.File(stylesSubDir, "app.scss").writeText(
            """
            ${'$'}accent: #ff6600;
            genericui:app {
                .card {
                    border-color: ${'$'}accent;
                }
            }
            """.trimIndent()
        )

        val sassTask = project.tasks.getByName("compileGenericUiSass") as GenericUiSassCompileTask
        sassTask.sourceDirectory.set(resourcesDir)
        sassTask.compileStyles()

        val webCssDir = sassTask.webCssOutputDirectory.get().asFile
        val rootStyleCss = java.io.File(webCssDir, "style.css")
        val nestedAppCss = java.io.File(webCssDir, "styles/app.css")
        val rootAppCss = java.io.File(webCssDir, "app.css")
        val bundleCss = java.io.File(webCssDir, "bundle.css")

        expect(rootStyleCss.exists()).toBe(true)
        expect(nestedAppCss.exists()).toBe(true)
        expect(rootAppCss.exists()).toBe(true)
        expect(bundleCss.exists()).toBe(true)

        val styleCssContent = rootStyleCss.readText()
        expect(styleCssContent.contains("#112233")).toBe(true)
        expect(styleCssContent.contains("#2563eb")).toBe(true)
        expect(styleCssContent.contains("app/drawable/hero_bg.svg")).toBe(true)
        expect(styleCssContent.contains("16px")).toBe(true)
        expect(styleCssContent.contains("body .hero")).toBe(true)
        expect(rootAppCss.readText().contains("#ff6600")).toBe(true)
        expect(rootAppCss.readText().contains("genericui\\:app .card")).toBe(true)

    }


    it("multiplatform configurator creates genericui sourcesets and development production target tasks", timeoutMs = 30_000L) {

        val project = ProjectBuilder.builder().build()
        project.pluginManager.apply("com.nexustools.genericui")
        val ext = project.extensions.getByType(GenericUiExtension::class.java)

        ext.application {
            baseName = "ExampleApp"
        }
        ext.backends {
            all()
        }
        ext.sourceSets {
            common {
                implementation("org.jetbrains.kotlinx:kotlinx-datetime:0.6.1")
            }
            windowsMain {
                kotlinSrcDir("src/windowsMain/kotlin")
            }
            macMain {
                kotlinSrcDir("src/macMain/kotlin")
            }
            gtkMain {
                kotlinSrcDir("src/gtkMain/kotlin")
            }
            kdeMain {
                kotlinSrcDir("src/kdeMain/kotlin")
            }
            webMain {
                kotlinSrcDir("src/webMain/kotlin")
            }
        }

        val kotlin = project.extensions.getByType(
            org.jetbrains.kotlin.gradle.dsl.KotlinMultiplatformExtension::class.java
        )
        val sourceSetNames = kotlin.sourceSets.names
        val expectedSourceSets = listOf(
            "commonMain",
            "common",
            "commonTest",
            "web",
            "webMain",
            "webTest",
            "systemCommon",
            "systemMain",
            "systemTest",
            "appleCommon",
            "appleMain",
            "appleTest",
            "jvmCommon",
            "jvmCommonTest",
            "desktopCommon",
            "desktopMain",
            "desktopTest",
            "swing",
            "swingMain",
            "swingTest",
            "desktopNativeCommon",
            "desktopNativeMain",
            "desktopNativeTest",
            "nativeDesktopCommon",
            "nativeDesktopMain",
            "nativeDesktopTest",
            "windows",
            "windowsMain",
            "windowsTest",
            "mac",
            "macMain",
            "macosMain",
            "macTest",
            "macosTest",
            "linuxCommon",
            "linuxMain",
            "linuxTest",
            "gtk",
            "gtkMain",
            "gtkTest",
            "kde",
            "kdeMain",
            "kdeTest",
            "mobileCommon",
            "mobileMain",
            "mobileTest",
            "android",
            "androidMain",
            "androidTest",
            "iosCommon",
            "iosCommonTest",
            "ios",
            "iosMain",
            "iosTest",
            "ipados",
            "ipadosMain",
            "ipadosTest",
            "wasmJsMain",
            "jsMain"
        )
        for (expected in expectedSourceSets) {
            expect(expected in sourceSetNames).toBe(true)
        }

        // Verify the exact hierarchical dependsOn graph:
        // common -> web
        // common -> systemCommon -> (appleCommon, jvmCommon)
        //                        -> desktopCommon -> swing
        //                        -> desktopCommon -> desktopNativeCommon -> (windows, mac, linuxCommon -> (gtk, kde))
        //                        -> mobileCommon -> (android, iosCommon -> (ios, ipados))
        val ss = kotlin.sourceSets
        expect(ss.getByName("common") in ss.getByName("web").dependsOn).toBe(true)
        expect(ss.getByName("common") in ss.getByName("systemCommon").dependsOn).toBe(true)
        expect(ss.getByName("systemMain") in ss.getByName("appleCommon").dependsOn).toBe(true)
        expect(ss.getByName("appleCommon") in ss.getByName("appleMain").dependsOn).toBe(true)
        expect(ss.getByName("systemMain") in ss.getByName("jvmCommon").dependsOn).toBe(true)
        expect(ss.getByName("systemMain") in ss.getByName("desktopCommon").dependsOn).toBe(true)
        expect(ss.getByName("systemMain") in ss.getByName("mobileCommon").dependsOn).toBe(true)
        expect(ss.getByName("desktopMain") in ss.getByName("swing").dependsOn).toBe(true)
        expect(ss.getByName("jvmCommon") in ss.getByName("swing").dependsOn).toBe(true)
        expect(ss.getByName("desktopMain") in ss.getByName("nativeDesktopCommon").dependsOn).toBe(true)
        expect(ss.getByName("nativeDesktopMain") in ss.getByName("linuxCommon").dependsOn).toBe(true)
        expect(ss.getByName("linuxCommon") in ss.getByName("linuxMain").dependsOn).toBe(true)
        expect(ss.getByName("nativeDesktopTest") in ss.getByName("linuxTest").dependsOn).toBe(true)
        expect(ss.getByName("linuxMain") in ss.getByName("gtk").dependsOn).toBe(true)
        expect(ss.getByName("linuxMain") in ss.getByName("kde").dependsOn).toBe(true)
        expect(ss.getByName("linuxTest") in ss.getByName("gtkTest").dependsOn).toBe(true)
        expect(ss.getByName("linuxTest") in ss.getByName("kdeTest").dependsOn).toBe(true)
        expect(ss.getByName("nativeDesktopMain") in ss.getByName("windows").dependsOn).toBe(true)
        expect(ss.getByName("nativeDesktopMain") in ss.getByName("mac").dependsOn).toBe(true)
        expect(ss.getByName("appleMain") in ss.getByName("mac").dependsOn).toBe(true)
        expect(ss.getByName("mobileMain") in ss.getByName("android").dependsOn).toBe(true)
        expect(ss.getByName("jvmCommon") in ss.getByName("android").dependsOn).toBe(true)
        expect(ss.getByName("mobileMain") in ss.getByName("iosCommon").dependsOn).toBe(true)
        expect(ss.getByName("appleMain") in ss.getByName("iosCommon").dependsOn).toBe(true)
        expect(ss.getByName("iosCommon") in ss.getByName("ios").dependsOn).toBe(true)
        expect(ss.getByName("iosCommon") in ss.getByName("ipados").dependsOn).toBe(true)

        val targetNames = kotlin.targets.names
        expect("macosArm64" in targetNames).toBe(true)
        expect("iosArm64" in targetNames).toBe(true)
        expect("iosSimulatorArm64" in targetNames).toBe(true)
        expect("macosX64" in targetNames).toBe(false)
        expect("iosX64" in targetNames).toBe(false)
        expect("macosX64" in sourceSetNames).toBe(false)
        expect("macosX64Main" in sourceSetNames).toBe(false)
        expect("macosX64Test" in sourceSetNames).toBe(false)
        expect("iosX64" in sourceSetNames).toBe(false)
        expect("iosX64Main" in sourceSetNames).toBe(false)
        expect("iosX64Test" in sourceSetNames).toBe(false)

        val expectedBuildTargetTasks = listOf(
            "developmentWindows",
            "productionWindows",
            "developmentWindowsX64",
            "productionWindowsX64",
            "developmentWindowsX32",
            "productionWindowsX32",
            "developmentWindowsArm64",
            "productionWindowsArm64",
            "developmentMac",
            "productionMac",
            "developmentMacArm64",
            "productionMacArm64",
            "developmentLinuxGtk",
            "productionLinuxGtk",
            "developmentLinuxGtkX32",
            "productionLinuxGtkX32",
            "developmentLinuxGtkX64",
            "productionLinuxGtkX64",
            "developmentLinuxGtkArm32",
            "productionLinuxGtkArm32",
            "developmentLinuxGtkArm64",
            "productionLinuxGtkArm64",
            "developmentLinuxKde",
            "productionLinuxKde",
            "developmentLinuxKdeX32",
            "productionLinuxKdeX32",
            "developmentLinuxKdeX64",
            "productionLinuxKdeX64",
            "developmentLinuxKdeArm32",
            "productionLinuxKdeArm32",
            "developmentLinuxKdeArm64",
            "productionLinuxKdeArm64",
            "developmentAndroid",
            "productionAndroid",
            "developmentAndroidDex",
            "productionAndroidDex",
            "developmentAndroidX32",
            "productionAndroidX32",
            "developmentAndroidX64",
            "productionAndroidX64",
            "developmentAndroidArm32",
            "productionAndroidArm32",
            "developmentAndroidArm64",
            "productionAndroidArm64",
            "developmentIos",
            "productionIos",
            "developmentIosArm64",
            "productionIosArm64",
            "developmentIosSimulatorArm64",
            "productionIosSimulatorArm64",
            "developmentIpados",
            "productionIpados",
            "developmentIpadosArm64",
            "productionIpadosArm64",
            "developmentIpadosSimulatorArm64",
            "productionIpadosSimulatorArm64",
            "developmentSwing",
            "productionSwing",
            "developmentWeb",
            "productionWeb",
            "packageGenericUiWebDistribution",
            "packageGenericUiWebDevelopmentDistribution",
            "packageGenericUiWebProductionDistribution",
            "packageGenericUiWebJsTestDistribution",
            "packageGenericUiWebWasmJsTestDistribution",
            "packageGenericUiAndroidDevelopmentApk",
            "packageGenericUiAndroidProductionApk"
        )
        for (taskName in expectedBuildTargetTasks) {
            expect(project.tasks.findByName(taskName)).toBeNotNull()
        }

        val expectedJestTasks = listOf(
            "jestElectricRunner",
            "jestElectricRunnerCoverageReport",
            "verifyGenericUiJestOnlyTests",
            "jestElectricRunnerWindows",
            "jestElectricRunnerWindowsX64",
            "jestElectricRunnerMacos",
            "jestElectricRunnerMacosArm64",
            "jestElectricRunnerLinux",
            "jestElectricRunnerLinuxGtk",
            "jestElectricRunnerLinuxGtkX64",
            "jestElectricRunnerLinuxKde",
            "jestElectricRunnerLinuxKdeX64",
            "jestElectricRunnerSwing",
            "jestElectricRunnerIos",
            "jestElectricRunnerIosArm64",
            "jestElectricRunnerIosSimulatorArm64",
            "jestElectricRunnerIpados",
            "jestElectricRunnerIpadosArm64",
            "jestElectricRunnerIpadosSimulatorArm64",
            "jestElectricRunnerWeb",
            "jestElectricRunnerWebJs",
            "jestElectricRunnerWebWasmJs"
        )
        for (jestTaskName in expectedJestTasks) {
            val jestTask = (project.tasks.findByName(jestTaskName)).also { expect(it).toBeNotNull() }!!
            expect(jestTask.group).toEqual("verification")
        }
        val forbiddenLegacyTasks = listOf(
            "testWindows", "testWindowsX64", "testWindowsX32", "testWindowsArm64",
            "testMac", "testMacos", "testMacArm64", "testMacosArm64",
            "testLinux", "testGtk", "testLinuxGtk", "testLinuxGtkX64", "testLinuxGtkArm64",
            "testKde", "testLinuxKde", "testLinuxKdeX64", "testLinuxKdeArm64",
            "testSwing", "testCurses", "testAndroid", "testAndroidDex",
            "testIos", "testIosArm64", "testIosSimulatorArm64",
            "testIpados", "testIpadosArm64", "testIpadosSimulatorArm64",
            "testWeb", "windowsVisualTest", "runJestElectricWindowsVisualTest",
            "kjestJvmTest", "kjestMingwX64Test", "packageGenericUiWebTestDistribution"
        )
        for (legacyName in forbiddenLegacyTasks) {
            expect(project.tasks.findByName(legacyName)).toBeNull()
        }

        val expectedDistPaths = mapOf(
            "developmentWindowsX64" to "dist/windows/x64/development",
            "productionWindowsX64" to "dist/windows/x64/production",
            "developmentWindowsX32" to "dist/windows/x32/development",
            "productionWindowsX32" to "dist/windows/x32/production",
            "developmentWindowsArm64" to "dist/windows/arm64/development",
            "productionWindowsArm64" to "dist/windows/arm64/production",
            "developmentMac" to "dist/mac/development",
            "productionMac" to "dist/mac/production",
            "developmentMacArm64" to "dist/mac/development",
            "productionMacArm64" to "dist/mac/production",
            "developmentLinuxGtkX64" to "dist/linux-gtk/x64/development",
            "productionLinuxGtkX64" to "dist/linux-gtk/x64/production",
            "developmentLinuxKdeArm64" to "dist/linux-kde/arm64/development",
            "productionLinuxKdeArm64" to "dist/linux-kde/arm64/production",
            "developmentAndroid" to "dist/android/dex/development",
            "productionAndroid" to "dist/android/dex/production",
            "developmentAndroidDex" to "dist/android/dex/development",
            "productionAndroidDex" to "dist/android/dex/production",
            "developmentAndroidArm64" to "dist/android/arm64/development",
            "productionAndroidArm64" to "dist/android/arm64/production",
            "developmentIosArm64" to "dist/ios/arm64/development",
            "productionIosArm64" to "dist/ios/arm64/production",
            "developmentIosSimulatorArm64" to "dist/ios/simulatorArm64/development",
            "productionIosSimulatorArm64" to "dist/ios/simulatorArm64/production",
            "developmentSwing" to "dist/swing/development",
            "productionSwing" to "dist/swing/production",
            "developmentWeb" to "dist/web/development",
            "productionWeb" to "dist/web/production"
        )
        for ((taskName, expectedDistRelPath) in expectedDistPaths) {
            val task = project.tasks.getByName(taskName)
            expect(task.extensions.extraProperties.get("genericUiDistRelativePath") == expectedDistRelPath).toBe(true)
        }

        val removedLegacyBuildTargetTasks = listOf(
            "windowsDevelopment",
            "windowsProduction",
            "macDevelopment",
            "macProduction",
            "macosDevelopment",
            "macosProduction",
            "linuxDevelopmentGtk",
            "linuxProductionGtk",
            "linuxDevelopmentKde",
            "linuxProductionKde",
            "swingDevelopment",
            "swingProduction",
            "androidDevelopment",
            "androidProduction",
            "iosDevelopment",
            "iosProduction",
            "webDevelopment",
            "webProduction"
        )
        for (legacyTaskName in removedLegacyBuildTargetTasks) {
            expect(project.tasks.findByName(legacyTaskName)).toBeNull()
        }

    }


    it("packageGenericUiWebDistribution generates index html with svg favicon splash icon and hashed wasm js loader scripts", timeoutMs = 30_000L) {

        val project = ProjectBuilder.builder().build()
        project.pluginManager.apply("com.nexustools.genericui")
        val ext = project.extensions.getByType(GenericUiExtension::class.java)

        ext.application {
            appName = "Test Web Studio"
            baseName = "test-web-studio"
            icons(
                windows = "win-icon.ico",
                linux = "linux-icon.png",
                web = "web-icon.svg",
                common = "common-icon.png"
            )
        }
        ext.backends {
            web()
        }

        expect(ext.application.resolveEffectiveWebIconPath()).toEqual("web-icon.svg")
        java.io.File(project.projectDir, "web-icon.svg").writeText("<svg xmlns=\"http://www.w3.org/2000/svg\" viewBox=\"0 0 64 64\"></svg>")

        // Stage sample application resources in src/commonMain/resources to verify resources-manifest.json discovery
        val sampleDrawable = java.io.File(project.projectDir, "src/commonMain/resources/drawable/hero-banner.png")
        sampleDrawable.parentFile.mkdirs()
        sampleDrawable.writeBytes(GenericUiDefaultIconProvider.loadDefaultIconPngBytes())
        val sampleStyle = java.io.File(project.projectDir, "src/commonMain/resources/styles/custom-theme.css")
        sampleStyle.parentFile.mkdirs()
        sampleStyle.writeText(":root { --brand-accent: #ff5500; }")
        val sampleXml = java.io.File(project.projectDir, "src/commonMain/resources/xml/main-layout.xml")
        sampleXml.parentFile.mkdirs()
        sampleXml.writeText("<genericui:fragment xmlns:genericui=\"https://nexustools.com/ns/genericui\"/>")

        val buildDir = project.layout.buildDirectory.get().asFile
        val wasmDistDir = java.io.File(buildDir, "dist/wasmJs/developmentExecutable").apply { mkdirs() }
        java.io.File(wasmDistDir, "test-web-studio.wasm").writeBytes(byteArrayOf(0x00, 0x61, 0x73, 0x6d, 1, 0, 0, 0))
        java.io.File(wasmDistDir, "test-web-studio.wasm-loader.mjs").writeText("export default 'test-web-studio.wasm';")
        val jsDistDir = java.io.File(buildDir, "dist/js/developmentExecutable").apply { mkdirs() }
        java.io.File(jsDistDir, "test-web-studio.js").writeText("console.log('test-web-studio');")

        val webDistTask = project.tasks.getByName("packageGenericUiWebDistribution") as GenericUiWebDistributionTask
        webDistTask.packageWebDistribution()

        val distDir = webDistTask.outputDirectory.get().asFile
        expect(distDir.invariantSeparatorsPath.endsWith("build/dist/web/development")).toBe(true)
        val indexHtmlFile = java.io.File(distDir, "index.html")
        val loaderJsFile = java.io.File(distDir, "loader.js")
        val namespaceXmlFile = java.io.File(distDir, "genericui-namespace.xml")
        val genericUiCssFile = java.io.File(distDir, "gui/genericui.css")
        val resourcesManifestFile = java.io.File(distDir, "resources.json")
        val stagedIconFile = java.io.File(distDir, "app/web-icon.svg")

        expect(indexHtmlFile.exists()).toBe(true)
        expect(loaderJsFile.exists()).toBe(true)
        expect(namespaceXmlFile.exists()).toBe(true)
        expect(genericUiCssFile.exists()).toBe(true)
        expect(resourcesManifestFile.exists()).toBe(true)
        expect(stagedIconFile.exists()).toBe(true)

        // Verify root directory only contains allowed root files + wasm/ + js/ + gui/ + app/
        val allowedRootEntries = setOf(
            "index.html",
            "loader.js",
            "serviceworker.js",
            "manifest.webmanifest",
            "genericui-namespace.xml",
            "resources.json",
            "wasm",
            "js",
            "gui",
            "app"
        )
        for (entry in distDir.listFiles().orEmpty()) {
            expect(entry.name in allowedRootEntries).toBe(true)
        }
        expect(java.io.File(distDir, "wasm/test-web-studio.wasm").isFile).toBe(true)
        expect(java.io.File(distDir, "wasm/test-web-studio.wasm-loader.mjs").isFile).toBe(true)
        expect(java.io.File(distDir, "js/test-web-studio.js").isFile).toBe(true)

        // Verify resources.json entries (scoped IDs + preloadMode tags)
        val resourcesManifestJson = resourcesManifestFile.readText()
        expect(resourcesManifestJson.contains("\"id\": \"gui/genericui\"")).toBe(true)
        expect(resourcesManifestJson.contains("\"path\": \"gui/genericui.css\"")).toBe(true)
        expect(resourcesManifestJson.contains("\"preloadMode\": \"active-link\"")).toBe(true)
        expect(resourcesManifestJson.contains("\"id\": \"genericui-namespace\"")).toBe(true)
        expect(resourcesManifestJson.contains("\"path\": \"genericui-namespace.xml\"")).toBe(true)
        expect(resourcesManifestJson.contains("\"id\": \"app/drawable/hero-banner\"")).toBe(true)
        expect(resourcesManifestJson.contains("\"path\": \"app/drawable/hero-banner.png\"")).toBe(true)
        expect(resourcesManifestJson.contains("\"mimeType\": \"image/png\"")).toBe(true)
        expect(resourcesManifestJson.contains("\"preloadMode\": \"image\"")).toBe(true)
        expect(resourcesManifestJson.contains("\"id\": \"app/styles/custom-theme\"")).toBe(true)
        expect(resourcesManifestJson.contains("\"path\": \"app/styles/custom-theme.css\"")).toBe(true)
        expect(resourcesManifestJson.contains("\"mimeType\": \"text/css\"")).toBe(true)
        expect(resourcesManifestJson.contains("\"id\": \"app/xml/main-layout\"")).toBe(true)
        expect(resourcesManifestJson.contains("\"path\": \"app/xml/main-layout.xml\"")).toBe(true)
        expect(resourcesManifestJson.contains("\"hash\": \"")).toBe(true)
        expect(resourcesManifestJson.contains("\"mimeType\": \"application/xml\"")).toBe(true)
        expect(resourcesManifestJson.contains("\"preloadMode\": \"none\"")).toBe(true)
        expect(resourcesManifestJson.contains("\"size\": ")).toBe(true)

        val namespaceXml = namespaceXmlFile.readText()
        expect(namespaceXml.contains("<namespaceSpec xmlns=\"https://nexustools.com/ns/genericui/spec\" prefix=\"genericui\" uri=\"https://nexustools.com/ns/genericui\" version=\"1.0\">")).toBe(true)
        expect(namespaceXml.contains("tag=\"genericui:app\"")).toBe(true)
        expect(namespaceXml.contains("tag=\"genericui:window\"")).toBe(true)
        expect(namespaceXml.contains("tag=\"genericui:fragment\"")).toBe(true)
        expect(namespaceXml.contains("tag=\"genericui:fragment-container\"")).toBe(true)
        expect(namespaceXml.contains("tag=\"genericui:menubar\"")).toBe(true)
        expect(namespaceXml.contains("tag=\"genericui:dockworkspace\"")).toBe(true)

        val genericUiCss = genericUiCssFile.readText()
        expect(genericUiCss.contains("genericui\\:app")).toBe(true)
        expect(genericUiCss.contains("hr.dropdown-divider,\ngenericui\\:menuseparator")).toBe(true)
        expect(genericUiCss.contains("genericui\\:fragment.scroll-fragment")).toBe(true)

        val html = indexHtmlFile.readText()
        expect(html.contains("xmlns:genericui=\"https://nexustools.com/ns/genericui\"")).toBe(true)
        expect(html.contains("<link id=\"genericui-namespace-spec\" rel=\"namespace\" data-namespace-prefix=\"genericui\" data-namespace-uri=\"https://nexustools.com/ns/genericui\" type=\"application/xml\" href=\"genericui-namespace.xml?")).toBe(true)
        expect(html.contains("<link id=\"genericui-css\" rel=\"stylesheet\" href=\"gui/genericui.css?")).toBe(true)
        expect(html.contains("<genericui:app></genericui:app>")).toBe(true)
        expect(!html.contains("<div id=\"genericui-app\"")).toBe(true)
        expect(html.contains("<link id=\"genericui-favicon\" rel=\"icon\" type=\"image/svg+xml\" href=\"app/web-icon.svg\">")).toBe(true)
        expect(html.contains("<img id=\"genericui-splash-icon\" src=\"app/web-icon.svg\"")).toBe(true)
        expect(html.contains("width=\"64\" height=\"64\"")).toBe(true)
        expect(html.contains("id=\"genericui-splash-progress-bar\"")).toBe(true)
        expect(html.contains("id=\"genericui-splash-error-stack\"")).toBe(true)
        expect(html.contains("<script type=\"loader-wasm\" src=\"wasm/test-web-studio.wasm-loader.mjs?")).toBe(true)
        expect(html.contains("data-wasm-binary=\"wasm/test-web-studio.wasm?")).toBe(true)
        expect(html.contains("<script type=\"loader-js\" src=\"js/test-web-studio.js?")).toBe(true)
        expect(html.contains("<link id=\"genericui-resources-manifest\" rel=\"resources\" type=\"application/json\" href=\"resources.json?")).toBe(true)
        expect(!html.contains("<script id=\"genericui-resource-manifest\">")).toBe(true)
        expect(html.contains("<script id=\"genericui-loader-script\" src=\"loader.js?")).toBe(true)
        expect(html.contains("<link id=\"genericui-bootstrap-css\" rel=\"stylesheet\" href=\"gui/bootstrap.min.css?")).toBe(true)
        expect(html.contains("<script id=\"genericui-bootstrap-js\" src=\"gui/bootstrap.bundle.min.js?")).toBe(true)
        expect(html.contains("<link id=\"genericui-bootstrap-icons-css\" rel=\"stylesheet\" href=\"gui/bootstrap-icons.min.css?")).toBe(true)
        expect(!html.contains("cdn.jsdelivr.net")).toBe(true)

        // Verify strictly short 5 status strings in index.html and loader.js
        val loaderJs = loaderJsFile.readText()
        expect(html.contains("id=\"genericui-splash-status\"")).toBe(true)
        expect(html.contains(">Initializing</span></div>")).toBe(true)
        expect(html.contains("id=\"genericui-splash-status-icon\" class=\"genericui-splash-status-icon spinner-border spinner-border-sm\"")).toBe(true)
        expect(!html.contains("Loading application...")).toBe(true)
        expect(loaderJs.contains("\"Initializing\"")).toBe(true)
        expect(loaderJs.contains("\"Loading Resources\"")).toBe(true)
        expect(loaderJs.contains("\"Loading Application\"")).toBe(true)
        expect(loaderJs.contains("\"Error\"")).toBe(true)
        expect(loaderJs.contains("\"Ready\"")).toBe(true)
        expect(!loaderJs.contains("Detecting WebAssembly support")).toBe(true)
        expect(!loaderJs.contains("Downloading WebAssembly")).toBe(true)
        expect(!loaderJs.contains("Initializing WebAssembly")).toBe(true)
        expect(!loaderJs.contains("Downloading JavaScript")).toBe(true)
        expect(!loaderJs.contains("Starting JavaScript")).toBe(true)

        // Resources preloaded before Wasm/JS regardless of webManifest; Wasm failures fall back to JS silently
        expect(loaderJs.contains("\"Loading Fallback\"")).toBe(true)
        expect(loaderJs.contains("link[rel=\"resources\"]")).toBe(true)
        expect(loaderJs.contains("buildHashedResourceUrl")).toBe(true)
        expect(loaderJs.contains("./resources.json")).toBe(true)
        expect(loaderJs.contains("logWasmFallbackErrorSilently(wasmErr);")).toBe(true)
        expect(loaderJs.indexOf("state.wasmSupported = detectWasmSupport();") < loaderJs.indexOf("return preloadAllResources(config)")).toBe(true)
        expect(loaderJs.contains("state.totalBytes = state.resourceBytes + appBundleBytes;")).toBe(true)
        expect(genericUiCss.contains("user-select: text !important")).toBe(true)
        expect(genericUiCss.contains(".genericui-splash.genericui-splash-hidden")).toBe(true)
        val splashMarkup = html.substring(html.indexOf("id=\"genericui-splash\""), html.indexOf("<genericui:app>"))
        expect(!splashMarkup.contains("style=\"")).toBe(true)
        expect(genericUiCss.contains("#genericui-splash-error-stack")).toBe(true)
        expect(!resourcesManifestJson.contains(".php\"")).toBe(true)
        expect(!resourcesManifestJson.contains(".scss\"")).toBe(true)

    }


    it("testWebManifestInstallableWebAppAndThemeColorAcrossBackends", timeoutMs = 30_000L) {

        val project = ProjectBuilder.builder().build()
        project.pluginManager.apply("com.nexustools.genericui")
        val ext = project.extensions.getByType(GenericUiExtension::class.java)

        ext.application {
            appName = "Sample Web Studio"
            baseName = "sample-web-studio"
            description = "Cross-platform media & studio showcase"
            themeColor = "#2A80FF"
            webIcon("web-icon.svg")
            webManifest {
                allowInstallAsWebApp = true
                shortName = "SampleWebStudio"
                display = "standalone"
                orientation = "any"
                backgroundColor = "#0B0E14"
                categories("entertainment", "multimedia")
                shortcut(
                    name = "Now Playing",
                    shortName = "Playing",
                    description = "Jump directly to the active player",
                    url = "./?tab=player"
                )
            }
        }
        ext.backends {
            allExceptSwing()
        }

        java.io.File(project.projectDir, "web-icon.svg").writeText("<svg xmlns=\"http://www.w3.org/2000/svg\" viewBox=\"0 0 64 64\"></svg>")

        // Stage a sample app resource to verify inclusion in manifest.webmanifest resources and gui/genericui-sw.js
        val appFont = java.io.File(project.projectDir, "src/commonMain/resources/font/inter.woff2")
        appFont.parentFile.mkdirs()
        appFont.writeBytes(byteArrayOf(0x77, 0x4F, 0x46, 0x32))

        // Stage real Kotlin/Wasm + Kotlin/JS build outputs so the offline resource list contains existing bundle files
        val wasmOut = java.io.File(project.layout.buildDirectory.get().asFile, "dist/wasmJs/productionExecutable").apply { mkdirs() }
        java.io.File(wasmOut, "sample-web-studio-wasm-js.js").writeText("/* wasm glue */")
        java.io.File(wasmOut, "sample-web-studio-wasm-js.wasm").writeBytes(byteArrayOf(0x00, 0x61, 0x73, 0x6d, 0x01, 0x00, 0x00, 0x00))
        val jsOut = java.io.File(project.layout.buildDirectory.get().asFile, "dist/js/productionExecutable").apply { mkdirs() }
        java.io.File(jsOut, "sample-web-studio.js").writeText("/* js ir bundle */")

        // A comment-only placeholder left behind by an older plugin version must be removed from the distribution
        val distDirEarly = (project.tasks.getByName("packageGenericUiWebDistribution") as GenericUiWebDistributionTask).outputDirectory.get().asFile
        distDirEarly.mkdirs()
        java.io.File(distDirEarly, "bootstrap.min.css").writeText("/* GenericUI Offline Bootstrap 5.3.3 Stylesheet (bootstrap.min.css) */\n")

        // 1. Verify Web Distribution (manifest.webmanifest + ./serviceworker.js + resources.json + installable WebApp HTML tags + themeColor)
        val buildDir = project.layout.buildDirectory.get().asFile
        val wasmDistDir = java.io.File(buildDir, "dist/wasmJs/developmentExecutable").apply { mkdirs() }
        java.io.File(wasmDistDir, "test-web-studio.wasm").writeBytes(byteArrayOf(0x00, 0x61, 0x73, 0x6d, 1, 0, 0, 0))
        java.io.File(wasmDistDir, "test-web-studio.wasm-loader.mjs").writeText("export default 'test-web-studio.wasm';")
        val jsDistDir = java.io.File(buildDir, "dist/js/developmentExecutable").apply { mkdirs() }
        java.io.File(jsDistDir, "test-web-studio.js").writeText("console.log('test-web-studio');")

        val webDistTask = project.tasks.getByName("packageGenericUiWebDistribution") as GenericUiWebDistributionTask
        webDistTask.packageWebDistribution()

        val distDir = webDistTask.outputDirectory.get().asFile
        val manifestFile = java.io.File(distDir, "manifest.webmanifest")
        val swFile = java.io.File(distDir, "serviceworker.js")
        val resourcesManifestFile = java.io.File(distDir, "resources.json")
        val indexHtmlFile = java.io.File(distDir, "index.html")
        val loaderJsFile = java.io.File(distDir, "loader.js")

        expect(manifestFile.exists()).toBe(true)
        expect(swFile.exists()).toBe(true)
        expect(java.io.File(distDir, "gui/genericui-sw.js").exists()).toBe(false)
        expect(resourcesManifestFile.exists()).toBe(true)

        val manifestJson = manifestFile.readText()
        expect(manifestJson.contains("\"name\": \"Sample Web Studio\"")).toBe(true)
        expect(manifestJson.contains("\"short_name\": \"SampleWebStudio\"")).toBe(true)
        expect(manifestJson.contains("\"description\": \"Cross-platform media & studio showcase\"")).toBe(true)
        expect(manifestJson.contains("\"display\": \"standalone\"")).toBe(true)
        expect(manifestJson.contains("\"theme_color\": \"#2A80FF\"")).toBe(true)
        expect(manifestJson.contains("\"background_color\": \"#0B0E14\"")).toBe(true)
        expect(manifestJson.contains("\"categories\": [\"entertainment\", \"multimedia\"]")).toBe(true)
        expect(manifestJson.contains("\"sizes\": \"192x192 512x512\"")).toBe(true)
        expect(manifestJson.contains("\"url\": \"./?tab=player\"")).toBe(true)
        expect(manifestJson.contains("\"offline_enabled\": true")).toBe(true)
        expect(manifestJson.contains("\"resources\": [")).toBe(true)
        expect(manifestJson.contains("\"./\"")).toBe(true)
        expect(manifestJson.contains("\"index.html\"")).toBe(true)
        expect(manifestJson.contains("\"gui/genericui.css\"")).toBe(true)
        // Comment-only placeholder assets are removed, while real packaged Bootstrap assets are staged in gui/
        expect(!java.io.File(distDir, "genericui-styles.css").exists()).toBe(true)
        for (packagedAsset in listOf("gui/bootstrap.min.css", "gui/bootstrap.bundle.min.js", "gui/bootstrap-icons.min.css", "gui/fonts/bootstrap-icons.woff2", "gui/fonts/bootstrap-icons.woff")) {
            val f = java.io.File(distDir, packagedAsset)
            expect(f.exists() && f.length() > 1000L).toBe(true)
        }
        expect(manifestJson.contains("\"resources.json\"")).toBe(true)
        expect(manifestJson.contains("\"wasm/sample-web-studio.wasm\"")).toBe(true)
        expect(manifestJson.contains("\"js/sample-web-studio.js\"")).toBe(true)
        val sampleResourcesJson = resourcesManifestFile.readText()
        expect(sampleResourcesJson.contains("\"id\": \"wasm/sample-web-studio\"")).toBe(true)
        expect(sampleResourcesJson.contains("\"id\": \"js/sample-web-studio\"")).toBe(true)
        expect(sampleResourcesJson.contains("\"size\": ")).toBe(true)
        expect(manifestJson.contains("\"app/web-icon.svg\"")).toBe(true)
        expect(manifestJson.contains("\"app/icon-192.png\"")).toBe(true)
        expect(manifestJson.contains("\"app/icon-512.png\"")).toBe(true)
        expect(manifestJson.contains("\"app/favicon.ico\"")).toBe(true)
        expect(manifestJson.contains("\"app/font/inter.woff2\"")).toBe(true)

        val swJs = swFile.readText()
        expect(swJs.contains("const CACHE_NAME = \"genericui-offline-")).toBe(true)
        expect(swJs.contains("const BUILD_HASH = ")).toBe(true)
        expect(swJs.contains("self.skipWaiting()")).toBe(true)
        expect(swJs.contains("self.clients.claim()")).toBe(true)
        expect(swJs.contains("\"./\"")).toBe(true)
        expect(swJs.contains("\"index.html\"")).toBe(true)
        expect(swJs.contains("\"resources.json\"")).toBe(true)
        expect(swJs.contains("\"app/font/inter.woff2\"")).toBe(true)

        val html = indexHtmlFile.readText()
        val loaderJs = loaderJsFile.readText()
        expect(html.contains("<link id=\"genericui-web-manifest\" rel=\"manifest\" href=\"manifest.webmanifest?")).toBe(true)
        expect(html.contains("<meta id=\"genericui-build-hash\"")).toBe(true)
        expect(html.contains("<meta id=\"genericui-sw-enabled\" content=\"true\">")).toBe(true)
        expect(html.contains("<meta id=\"genericui-theme-color\" name=\"theme-color\" content=\"#2A80FF\">")).toBe(true)
        expect(html.contains("<meta id=\"genericui-mobile-web-app-capable\" name=\"mobile-web-app-capable\" content=\"yes\">")).toBe(true)
        expect(html.contains("<meta id=\"genericui-apple-mobile-web-app-capable\" name=\"apple-mobile-web-app-capable\" content=\"yes\">")).toBe(true)
        expect(html.contains("<meta id=\"genericui-application-name\" name=\"application-name\" content=\"SampleWebStudio\">")).toBe(true)
        expect(html.contains("<link id=\"genericui-apple-touch-icon\" rel=\"apple-touch-icon\" href=\"app/web-icon.svg\">")).toBe(true)
        expect(html.contains("id=\"genericui-sw-register\"")).toBe(false)
        expect(loaderJs.contains("navigator.serviceWorker.register(\"./serviceworker.js\")")).toBe(true)

        // 2. Verify Desktop Resources (Windows .rc, macOS Info.plist, Linux .desktop) receive themeColor
        val desktopResTask = project.tasks.getByName("prepareGenericUiDesktopResources") as GenericUiDesktopResourceTask
        desktopResTask.generateDesktopResources()
        val desktopOutDir = desktopResTask.outputDirectory.get().asFile
        val winRc = java.io.File(desktopOutDir, "windows/app_resources.rc").readText()
        val macPlist = java.io.File(desktopOutDir, "macos/Info.plist").readText()
        val linuxDesktop = java.io.File(desktopOutDir, "linux/sample-web-studio.desktop").readText()

        expect(winRc.contains("VALUE \"ThemeColor\", \"#2A80FF\\0\"")).toBe(true)
        expect(macPlist.contains("<key>GenericUIThemeColor</key>")).toBe(true)
        expect(macPlist.contains("<string>#2A80FF</string>")).toBe(true)
        expect(linuxDesktop.contains("X-GenericUI-ThemeColor=#2A80FF")).toBe(true)

        // 3. Verify Resource Compiler (R.kt / RC.kt, Android colors.xml, iOS/macOS AccentColor.colorset, Web CSS vars)
        val resTask = project.tasks.getByName("compileGenericUiResources") as GenericUiResourceCompilerTask
        resTask.compileResources()
        val ktResOut = resTask.kotlinOutputDirectory.get().asFile
        val backendResOut = resTask.backendOutputDirectory.get().asFile

        val rKtFile = ktResOut.walkTopDown().first { it.name == "R.kt" }
        val rKtText = rKtFile.readText()
        expect(rKtText.contains("val theme_color: ColorResourceID")).toBe(true)
        expect(rKtText.contains("val colorPrimary: ColorResourceID")).toBe(true)

        val regKtFile = ktResOut.walkTopDown().first { it.name == "GeneratedResourceRegistry.kt" }
        val regKtText = regKtFile.readText()
        expect(regKtText.contains("const val APP_NAME: String = \"Sample Web Studio\"")).toBe(true)
        expect(regKtText.contains("GenericUI.applicationName = APP_NAME")).toBe(true)

        val androidColorsXml = java.io.File(backendResOut, "android/res/values/colors.xml").readText()
        expect(androidColorsXml.contains("<color name=\"app_color_theme_color\">#2A80FF</color>")).toBe(true)
        expect(androidColorsXml.contains("<color name=\"app_color_colorprimary\">#2A80FF</color>")).toBe(true)

        val appleAccentColorJson = java.io.File(backendResOut, "ios/Assets.xcassets/AccentColor.colorset/Contents.json").readText()
        expect(appleAccentColorJson.contains("\"hex\": \"#2A80FF\"")).toBe(true)

        val webCssVars = java.io.File(backendResOut, "web/genericui-resource-vars.css").readText()
        expect(webCssVars.contains("--genericui-theme-color: #2A80FF;")).toBe(true)
        expect(webCssVars.contains("--rc-color-theme-color: #2A80FF;")).toBe(true)

    }


    it("default genericui icon is used across web desktop and resources when no icons are provided by build kts", timeoutMs = 30_000L) {

        val project = ProjectBuilder.builder().build()
        project.pluginManager.apply("com.nexustools.genericui")
        val ext = project.extensions.getByType(GenericUiExtension::class.java)

        ext.application {
            appName = "Iconless App"
            baseName = "iconless-app"
        }
        ext.backends {
            allExceptSwing()
        }

        // Verify default icon paths across web and desktop backends
        expect(ext.application.resolveEffectiveWebIconPath()).toEqual("icon.svg")
        expect(ext.application.desktop.resolveEffectiveWindowsIconPath()).toEqual("icon.ico")
        expect(ext.application.desktop.resolveEffectiveMacIconPath()).toEqual("icon.png")
        expect(ext.application.desktop.resolveEffectiveLinuxIconPath()).toEqual("icon.png")
        expect(ext.application.desktop.resolveEffectiveCommonIconPath()).toEqual("icon.png")
        expect(GenericUiDefaultIconProvider.loadDefaultIconIcoBytes().size > 1000).toBe(true)
        expect(GenericUiDefaultIconProvider.loadDefaultIconPngBytes().size > 1000).toBe(true)

        // 1. Web distribution should stage and reference the default gui/icon.svg
        val buildDir = project.layout.buildDirectory.get().asFile
        val wasmDistDir = java.io.File(buildDir, "dist/wasmJs/developmentExecutable").apply { mkdirs() }
        java.io.File(wasmDistDir, "test-web-studio.wasm").writeBytes(byteArrayOf(0x00, 0x61, 0x73, 0x6d, 1, 0, 0, 0))
        java.io.File(wasmDistDir, "test-web-studio.wasm-loader.mjs").writeText("export default 'test-web-studio.wasm';")
        val jsDistDir = java.io.File(buildDir, "dist/js/developmentExecutable").apply { mkdirs() }
        java.io.File(jsDistDir, "test-web-studio.js").writeText("console.log('test-web-studio');")

        val webDistTask = project.tasks.getByName("packageGenericUiWebDistribution") as GenericUiWebDistributionTask
        webDistTask.packageWebDistribution()
        val distDir = webDistTask.outputDirectory.get().asFile
        val defaultWebSvg = java.io.File(distDir, "gui/icon.svg")
        expect(defaultWebSvg.exists()).toBe(true)
        val svgContent = defaultWebSvg.readText()
        expect(svgContent.contains("macTopClip") && svgContent.contains("gtkTopClip") && svgContent.contains("winTopClip")).toBe(true)
        val indexHtml = java.io.File(distDir, "index.html").readText()
        expect(indexHtml.contains("<link id=\"genericui-favicon\" rel=\"icon\" type=\"image/svg+xml\" href=\"gui/icon.svg\">")).toBe(true)
        expect(indexHtml.contains("<img id=\"genericui-splash-icon\" src=\"gui/icon.svg\"")).toBe(true)

        // 2. Desktop resources should stage default icon.ico, icon.png, and icon.svg
        val desktopResTask = project.tasks.getByName("prepareGenericUiDesktopResources") as GenericUiDesktopResourceTask
        desktopResTask.generateDesktopResources()
        val desktopOutDir = desktopResTask.outputDirectory.get().asFile
        expect(java.io.File(desktopOutDir, "runtime-assets/icon.ico").exists()).toBe(true)
        expect(java.io.File(desktopOutDir, "runtime-assets/icon.png").exists()).toBe(true)
        expect(java.io.File(desktopOutDir, "runtime-assets/icon.svg").exists()).toBe(true)
        val winRc = java.io.File(desktopOutDir, "windows/app_resources.rc").readText()
        expect(winRc.contains("1 ICON")).toBe(true)
        expect(winRc.contains("IDI_APPICON ICON")).toBe(true)
        expect(winRc.contains("icon.ico")).toBe(true)

        // 3. Resource compiler should register R.drawable.icon and stage default icon.ico / icon.png across backends
        val resTask = project.tasks.getByName("compileGenericUiResources") as GenericUiResourceCompilerTask
        resTask.compileResources()
        val rKtFile = resTask.kotlinOutputDirectory.get().asFile.walkTopDown().first { it.name == "R.kt" }
        expect(rKtFile.readText().contains("val icon: DrawableResourceID")).toBe(true)
        val backendResOut = resTask.backendOutputDirectory.get().asFile
        expect(java.io.File(backendResOut, "windows/icon.ico").exists()).toBe(true)
        expect(java.io.File(backendResOut, "android/res/drawable/app_drawable_icon.xml").exists()).toBe(true)
        expect(java.io.File(backendResOut, "android/res/mipmap-anydpi-v26/ic_launcher.xml").exists()).toBe(true)
        expect(java.io.File(backendResOut, "ios/Assets.xcassets/AppIcon.appiconset/icon.png").exists()).toBe(true)
        expect(java.io.File(backendResOut, "ios/Assets.xcassets/AppIcon.appiconset/icon.icns").exists()).toBe(false)
        expect(java.io.File(backendResOut, "apple/Assets.xcassets").exists()).toBe(false)
        expect(java.io.File(backendResOut, "ios/icon.icns").exists()).toBe(false)
        expect(java.io.File(desktopOutDir, "macos/icon.icns").exists()).toBe(true)
        expect(java.io.File(backendResOut, "linux/genericui_app_resources.c").exists()).toBe(true)
        expect(java.io.File(backendResOut, "linux/drawable/icon.png").exists()).toBe(false)
        expect(java.io.File(backendResOut, "web/icon.png").exists()).toBe(true)
        expect(java.io.File(backendResOut, "web/icon.ico").exists()).toBe(true)

        // 4. Verify non-512 viewBox SVG and SVG arc (A/a) paths rasterize and generate valid Windows .ico and Apple .icns
        val pinkTvSvg = """
            <svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 512 512" width="512" height="512" fill="none">
              <path d="M 227 112 V 89 A 22 22 0 0 1 271 89 V 112 Z" fill="#E0E7EF" stroke="#000000" stroke-width="20"/>
              <rect x="34" y="112" width="444" height="345" rx="46" fill="#FF7E96"/>
            </svg>
        """.trimIndent()
        val tempSvg = java.io.File(project.projectDir, "pink-tv.svg").apply { writeText(pinkTvSvg) }
        val genIconsDir = java.io.File(project.projectDir, "build/test-gen-icons").apply { mkdirs() }
        val genWinIco = GenericUiDefaultIconProvider.ensureWindowsIcoFromSourceOrDefault(tempSvg, project.projectDir, genIconsDir, "pink-tv.ico")
        val genMacIcns = GenericUiDefaultIconProvider.ensureAppleIcnsFromSourceOrDefault(tempSvg, project.projectDir, genIconsDir, "pink-tv.icns")
        expect(genWinIco.exists() && genWinIco.length() > 1000L).toBe(true)
        val icnsBytes = genMacIcns.readBytes()
        expect(icnsBytes.size > 1000 &&
                icnsBytes[0] == 'i'.code.toByte() &&
                icnsBytes[1] == 'c'.code.toByte() &&
                icnsBytes[2] == 'n'.code.toByte() &&
                icnsBytes[3] == 's'.code.toByte()).toBe(true)
        val svg128 = """
            <svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 128 128">
                <rect x="0" y="0" width="128" height="128" fill="#FF3366"/>
            </svg>
        """.trimIndent()
        val rendered256 = javax.imageio.ImageIO.read(
            java.io.ByteArrayInputStream(GenericUiDefaultIconProvider.renderSvgTextToPngBytes(svg128, 256))
        )
        val bottomRightAlpha = (rendered256.getRGB(240, 240) ushr 24) and 0xFF
        expect(bottomRightAlpha > 200).toBe(true)

    }


    it("jestElectricRunner tasks respect enabled backends and separated web test distributions stage isolated js and wasmJs bundles", timeoutMs = 30_000L) {

        val desktopOnlyProject = ProjectBuilder.builder().withName("desktop-only-app").build()
        desktopOnlyProject.pluginManager.apply("com.nexustools.genericui")
        val desktopExt = desktopOnlyProject.extensions.getByType(GenericUiExtension::class.java)
        desktopExt.backends {
            allNativeDesktop()
        }

        // Enabled native desktop backends must register their canonical jestElectricRunner* tasks
        for (enabledTask in listOf(
            "jestElectricRunner",
            "verifyGenericUiJestOnlyTests",
            "jestElectricRunnerWindows",
            "jestElectricRunnerWindowsX64",
            "jestElectricRunnerMacos",
            "jestElectricRunnerMacosArm64",
            "jestElectricRunnerLinux",
            "jestElectricRunnerLinuxGtk",
            "jestElectricRunnerLinuxGtkX64",
            "jestElectricRunnerLinuxKde",
            "jestElectricRunnerLinuxKdeX64"
        )) {
            expect(desktopOnlyProject.tasks.findByName(enabledTask)).toBeNotNull()
        }

        // Disabled backends and legacy test* / kjest* / visual tasks must NOT register
        for (disabledTask in listOf(
            "jestElectricRunnerLinuxGtkArm64",
            "jestElectricRunnerLinuxKdeArm64",
            "jestElectricRunnerWeb",
            "jestElectricRunnerWebJs",
            "jestElectricRunnerWebWasmJs",
            "packageGenericUiWebJsTestDistribution",
            "packageGenericUiWebWasmJsTestDistribution",
            "jestElectricRunnerAndroid",
            "jestElectricRunnerIos",
            "jestElectricRunnerIosArm64",
            "jestElectricRunnerSwing",
            "testWeb",
            "testWindows",
            "testAndroid",
            "testSwing",
            "windowsVisualTest",
            "runJestElectricWindowsVisualTest",
            "kjestJvmTest"
        )) {
            expect(desktopOnlyProject.tasks.findByName(disabledTask)).toBeNull()
        }

        // Verify separated web test distribution packaging and auto-generated test bootstraps
        val webProject = ProjectBuilder.builder().withName("sample-web-test-app").build()
        webProject.group = "com.example.webtest"
        webProject.pluginManager.apply("com.nexustools.genericui")
        val webExt = webProject.extensions.getByType(GenericUiExtension::class.java)
        webExt.application {
            appName = "Sample Web Test App"
            baseName = "sample-web-test-app"
        }
        webExt.backends {
            all()
        }

        val launchersTask = webProject.tasks.getByName("generateGenericUiLaunchers") as GenericUiGenerateLaunchersTask
        launchersTask.generateLaunchers()
        val launchersRoot = launchersTask.outputDirectory.get().asFile
        val expectedBootstraps = mapOf(
            "windowsJestElectricRunner/kotlin/com/example/webtest/generated/GeneratedWindowsTestBootstrap.kt" to "WindowsJestElectricBootstrap.installIfEnabled()",
            "macosJestElectricRunner/kotlin/com/example/webtest/generated/GeneratedMacosTestBootstrap.kt" to "MacosJestElectricBootstrap.installIfEnabled()",
            "gtkJestElectricRunner/kotlin/com/example/webtest/generated/GeneratedGtkTestBootstrap.kt" to "GtkJestElectricBootstrap.installIfEnabled()",
            "kdeJestElectricRunner/kotlin/com/example/webtest/generated/GeneratedKdeTestBootstrap.kt" to "KdeJestElectricBootstrap.installIfEnabled()",
            "swingJestElectricRunner/kotlin/com/example/webtest/generated/GeneratedSwingTestBootstrap.kt" to "SwingJestElectricBootstrap.installIfEnabled()",
            "androidJestElectricRunner/kotlin/com/example/webtest/generated/GeneratedAndroidTestBootstrap.kt" to "AndroidJestElectricBootstrap.installIfEnabled()",
            "iosJestElectricRunner/kotlin/com/example/webtest/generated/GeneratedIosTestBootstrap.kt" to "IosJestElectricBootstrap.installIfEnabled()",
            "webJestElectricRunner/kotlin/com/example/webtest/generated/GeneratedWebTestBootstrap.kt" to "WebJestElectricBootstrap.installIfEnabled()"
        )
        for ((relPath, expectedCall) in expectedBootstraps) {
            val file = java.io.File(launchersRoot, relPath)
            expect(file.isFile).toBe(true)
            expect(file.readText().contains(expectedCall)).toBe(true)
        }

        // Stage separated JS-IR and WasmJS bundles
        val buildDir = webProject.layout.buildDirectory.get().asFile
        val jsMainDir = java.io.File(buildDir, "dist/js/developmentExecutable").apply { mkdirs() }
        java.io.File(jsMainDir, "sample-web-test-app.js").writeText("/* main js bundle */")
        val jsTestDir = java.io.File(buildDir, "compileSync/js/test/testDevelopmentExecutable/kotlin").apply { mkdirs() }
        java.io.File(jsTestDir, "sample-web-test-app_test.js").writeText("/* test js bundle */")

        val wasmMainDir = java.io.File(buildDir, "dist/wasmJs/developmentExecutable").apply { mkdirs() }
        java.io.File(wasmMainDir, "sample-web-test-app.wasm").writeBytes(byteArrayOf(0x00, 0x61, 0x73, 0x6d, 1, 0, 0, 0))
        java.io.File(wasmMainDir, "sample-web-test-app.mjs").writeText("export default 'sample-web-test-app.wasm';")
        val wasmTestDir = java.io.File(buildDir, "compileSync/wasmJs/test/testDevelopmentExecutable/kotlin").apply { mkdirs() }
        java.io.File(wasmTestDir, "sample-web-test-app_test.wasm").writeBytes(byteArrayOf(0x00, 0x61, 0x73, 0x6d, 1, 0, 0, 0))
        java.io.File(wasmTestDir, "sample-web-test-app_test.mjs").writeText("export default 'sample-web-test-app_test.wasm';")

        val jsTestDistTask = webProject.tasks.getByName("packageGenericUiWebJsTestDistribution") as GenericUiWebDistributionTask
        jsTestDistTask.packageWebDistribution()
        val jsDistDir = jsTestDistTask.outputDirectory.get().asFile
        expect(jsDistDir.invariantSeparatorsPath.endsWith("build/distributions/web/test-js")).toBe(true)
        expect(java.io.File(jsDistDir, "js/sample-web-test-app.js").isFile).toBe(true)
        expect(java.io.File(jsDistDir, "test-js/sample-web-test-app-test.js").isFile).toBe(true)
        expect(java.io.File(jsDistDir, "wasm").exists()).toBe(false)
        expect(java.io.File(jsDistDir, "test-wasm").exists()).toBe(false)
        expect(java.io.File(jsDistDir, "web-test-harness.js").isFile).toBe(true)
        val jsHarnessHtml = java.io.File(jsDistDir, "test-harness.html").readText()
        expect(jsHarnessHtml.contains("<script type=\"loader-js\" src=\"test-js/sample-web-test-app-test.js?")).toBe(true)
        expect(jsHarnessHtml.contains("<script type=\"loader-js\" src=\"web-test-harness.js?")).toBe(true)
        expect(jsHarnessHtml.contains("data-pinned-runtime=\"js\"")).toBe(true)

        val wasmTestDistTask = webProject.tasks.getByName("packageGenericUiWebWasmJsTestDistribution") as GenericUiWebDistributionTask
        wasmTestDistTask.packageWebDistribution()
        val wasmDistDir = wasmTestDistTask.outputDirectory.get().asFile
        expect(wasmDistDir.invariantSeparatorsPath.endsWith("build/distributions/web/test-wasm")).toBe(true)
        expect(java.io.File(wasmDistDir, "wasm/sample-web-test-app.wasm").isFile).toBe(true)
        expect(java.io.File(wasmDistDir, "wasm/sample-web-test-app.wasm-loader.mjs").isFile).toBe(true)
        expect(java.io.File(wasmDistDir, "test-wasm/sample-web-test-app-test.wasm").isFile).toBe(true)
        expect(java.io.File(wasmDistDir, "test-wasm/sample-web-test-app-test.wasm-loader.mjs").isFile).toBe(true)
        expect(java.io.File(wasmDistDir, "js").exists()).toBe(false)
        expect(java.io.File(wasmDistDir, "test-js").exists()).toBe(false)
        val wasmHarnessHtml = java.io.File(wasmDistDir, "test-harness.html").readText()
        expect(wasmHarnessHtml.contains("<script type=\"loader-wasm\" src=\"test-wasm/sample-web-test-app-test.wasm-loader.mjs?")).toBe(true)
        expect(wasmHarnessHtml.contains("data-wasm-binary=\"test-wasm/sample-web-test-app-test.wasm?")).toBe(true)
        expect(wasmHarnessHtml.contains("data-pinned-runtime=\"wasmJs\"")).toBe(true)

        val testLoaderJs = java.io.File(wasmDistDir, "loader.js").readText()
        expect(testLoaderJs.contains("querySelectorAll('script[type=\"loader-js\"]')")).toBe(true)
        expect(testLoaderJs.contains("loadAdditionalJsScriptsSequentially")).toBe(true)
        expect(testLoaderJs.contains("var strictWasmOnly = config.pinnedRuntime === \"wasmJs\";")).toBe(true)
        expect(testLoaderJs.contains("Strict wasmJs runtime pinned")).toBe(true)
    }


    it("theme DSL configures light and dark overrides and emits Android Material XML, launcher ThemeConfig, and Web genericui-theme css", timeoutMs = 30_000L) {

        val project = ProjectBuilder.builder().withName("themed-app").build()
        project.group = "com.example.themed"
        project.pluginManager.apply("com.nexustools.genericui")

        val commonKotlinDir = java.io.File(project.projectDir, "src/commonMain/kotlin/com/example/themed").apply { mkdirs() }
        java.io.File(commonKotlinDir, "MainFragment.kt").writeText(
            """
            package com.example.themed

            import com.nexustools.genericui.component.fragment.Fragment
            import com.nexustools.genericui.component.fragment.MainAppFragment

            @MainAppFragment
            class MainFragment : Fragment()
            """.trimIndent()
        )

        val ext = project.extensions.getByType(GenericUiExtension::class.java)
        expect(ext.themeConfig.hasCustomThemeOverrides()).toBe(false)

        ext.app {
            id = "com.example.themed"
            name = "Themed App"
            packageName = "com.example.themed"
        }
        ext.backends {
            all()
        }
        ext.theme {
            mode = "auto"
            primaryColor = "#2563eb"
            secondaryColor = "#475569"
            accentColor = "#7c3aed"
            successColor = "#16a34a"
            dangerColor = "#dc2626"
            warningColor = "#d97706"
            infoColor = "#0284c7"
            light {
                backgroundColor = "#f8fafc"
                surfaceColor = "#ffffff"
                textPrimaryColor = "#0f172a"
                borderColor = "#e2e8f0"
            }
            dark {
                primaryColor = "#60a5fa"
                backgroundColor = "#0f172a"
                surfaceColor = "#1e293b"
                textPrimaryColor = "#f8fafc"
                borderColor = "#334155"
            }
        }

        expect(ext.themeConfig.hasCustomThemeOverrides()).toBe(true)
        expect(ext.themeConfig.light.hasCustomOverrides()).toBe(true)
        expect(ext.themeConfig.dark.hasCustomOverrides()).toBe(true)
        val lightResolved = ext.themeConfig.resolveLightColors()
        val darkResolved = ext.themeConfig.resolveDarkColors()
        expect(lightResolved["primary"]).toEqual("#2563eb")
        expect(lightResolved["accent"]).toEqual("#7c3aed")
        expect(lightResolved["background"]).toEqual("#f8fafc")
        expect(darkResolved["primary"]).toEqual("#60a5fa")
        expect(darkResolved["background"]).toEqual("#0f172a")
        expect(darkResolved["surface"]).toEqual("#1e293b")

        // 1. Verify Android resource compiler generates genericui_theme_colors.xml, values/themes.xml, and values-night/themes.xml
        val resTask = project.tasks.getByName("compileGenericUiResources") as GenericUiResourceCompilerTask
        resTask.compileResources()
        val androidResDir = java.io.File(resTask.backendOutputDirectory.get().asFile, "android/res")
        val themeColorsXmlFile = java.io.File(androidResDir, "values/genericui_theme_colors.xml")
        val dayThemesXmlFile = java.io.File(androidResDir, "values/themes.xml")
        val nightThemesXmlFile = java.io.File(androidResDir, "values-night/themes.xml")
        expect(themeColorsXmlFile.isFile).toBe(true)
        expect(dayThemesXmlFile.isFile).toBe(true)
        expect(nightThemesXmlFile.isFile).toBe(true)

        val themeColorsXml = themeColorsXmlFile.readText()
        expect(themeColorsXml.contains("<color name=\"genericui_light_primary\">#2563eb</color>")).toBe(true)
        expect(themeColorsXml.contains("<color name=\"genericui_light_primary_dark\">")).toBe(true)
        expect(themeColorsXml.contains("<color name=\"genericui_light_accent\">#7c3aed</color>")).toBe(true)
        expect(themeColorsXml.contains("<color name=\"genericui_light_background\">#f8fafc</color>")).toBe(true)
        expect(themeColorsXml.contains("<color name=\"genericui_dark_primary\">#60a5fa</color>")).toBe(true)
        expect(themeColorsXml.contains("<color name=\"genericui_dark_background\">#0f172a</color>")).toBe(true)
        expect(themeColorsXml.contains("<color name=\"genericui_dark_surface\">#1e293b</color>")).toBe(true)

        val dayThemesXml = dayThemesXmlFile.readText()
        expect(dayThemesXml.contains("<style name=\"Theme.GenericUI.App\" parent=\"Theme.MaterialComponents.Light.NoActionBar\">")).toBe(true)
        expect(dayThemesXml.contains("<item name=\"android:colorPrimary\">@color/genericui_light_primary</item>")).toBe(true)
        expect(dayThemesXml.contains("<item name=\"android:colorAccent\">@color/genericui_light_accent</item>")).toBe(true)
        expect(dayThemesXml.contains("<item name=\"android:statusBarColor\">@color/genericui_light_primary_dark</item>")).toBe(true)

        val nightThemesXml = nightThemesXmlFile.readText()
        expect(nightThemesXml.contains("<style name=\"Theme.GenericUI.App\" parent=\"Theme.MaterialComponents.NoActionBar\">")).toBe(true)
        expect(nightThemesXml.contains("<item name=\"android:colorPrimary\">@color/genericui_dark_primary</item>")).toBe(true)
        expect(nightThemesXml.contains("<item name=\"android:windowBackground\">@color/genericui_dark_background</item>")).toBe(true)

        // 2. Verify AndroidManifest.xml uses @style/Theme.GenericUI.App by default
        val manifestTask = project.tasks.getByName("generateGenericUiAndroidManifest") as GenericUiGenerateAndroidManifestTask
        manifestTask.generate()
        val manifestXml = manifestTask.outputManifestFile.get().asFile.readText()
        expect(manifestXml.contains("android:theme=\"@style/Theme.GenericUI.App\"")).toBe(true)

        // 3. Verify generated launcher descriptors and Android Application emit ThemeConfig(light = ThemeColorSet.fromHex(...), dark = ThemeColorSet.fromHex(...))
        val launchersTask = project.tasks.getByName("generateGenericUiLaunchers") as GenericUiGenerateLaunchersTask
        launchersTask.generateLaunchers()
        val launchersRoot = launchersTask.outputDirectory.get().asFile
        val winDescriptor = java.io.File(launchersRoot, "windows/kotlin/com/example/themed/generated/GeneratedWindowsAppDescriptor.kt").readText()
        val winMain = java.io.File(launchersRoot, "windows/kotlin/com/example/themed/generated/GeneratedWindowsLauncherMain.kt").readText()
        expect(winDescriptor.contains("themeConfig = ThemeConfig(")).toBe(true)
        expect(winDescriptor.contains("light = ThemeColorSet.fromHex(")).toBe(true)
        expect(winDescriptor.contains("dark = ThemeColorSet.fromHex(")).toBe(true)
        expect(winDescriptor.contains("primary = \"#2563eb\"")).toBe(true)
        expect(winDescriptor.contains("primary = \"#60a5fa\"")).toBe(true)
        expect(winMain.contains("GenericUI.defaultThemeConfig =")).toBe(true)
        expect(winMain.contains("app.setThemeConfig(")).toBe(true)

        val androidActivitiesTask = project.tasks.getByName("generateGenericUiAndroidActivities") as GenericUiGenerateAndroidActivitiesTask
        androidActivitiesTask.generate()
        val androidAppKt = java.io.File(androidActivitiesTask.outputDirectory.get().asFile, "com/example/themed/GeneratedAndroidApplication.kt").readText()
        expect(androidAppKt.contains("themeConfig = ThemeConfig(")).toBe(true)
        expect(androidAppKt.contains("light = ThemeColorSet.fromHex(")).toBe(true)
        expect(androidAppKt.contains("dark = ThemeColorSet.fromHex(")).toBe(true)
        expect(androidAppKt.contains("GenericUI.defaultThemeConfig =")).toBe(true)
        expect(androidAppKt.contains("app.setThemeConfig(")).toBe(true)

        // 4. Verify Web distribution pre-generates gui/genericui-theme.css and injects <link id="genericui-build-theme-css" ...>
        val buildDir = project.layout.buildDirectory.get().asFile
        val wasmDistDir = java.io.File(buildDir, "dist/wasmJs/developmentExecutable").apply { mkdirs() }
        java.io.File(wasmDistDir, "test-web-studio.wasm").writeBytes(byteArrayOf(0x00, 0x61, 0x73, 0x6d, 1, 0, 0, 0))
        java.io.File(wasmDistDir, "test-web-studio.wasm-loader.mjs").writeText("export default 'test-web-studio.wasm';")
        val jsDistDir = java.io.File(buildDir, "dist/js/developmentExecutable").apply { mkdirs() }
        java.io.File(jsDistDir, "test-web-studio.js").writeText("console.log('test-web-studio');")

        val webDistTask = project.tasks.getByName("packageGenericUiWebDistribution") as GenericUiWebDistributionTask
        webDistTask.packageWebDistribution()
        val webOutDir = webDistTask.outputDirectory.get().asFile
        val themeCssFile = java.io.File(webOutDir, "gui/genericui-theme.css")
        expect(themeCssFile.isFile).toBe(true)
        val themeCss = themeCssFile.readText()
        expect(themeCss.contains(":root, [data-bs-theme=\"light\"]")).toBe(true)
        expect(themeCss.contains("[data-bs-theme=\"dark\"]")).toBe(true)
        expect(themeCss.contains("--bs-primary: #2563eb;")).toBe(true)
        expect(themeCss.contains("--bs-primary-rgb: 37, 99, 235;")).toBe(true)
        expect(themeCss.contains("--bs-primary: #60a5fa;")).toBe(true)
        expect(themeCss.contains(".btn-primary")).toBe(true)
        expect(themeCss.contains(".btn-outline-primary")).toBe(true)
        expect(themeCss.contains(".bg-primary")).toBe(true)
        expect(themeCss.contains(".text-primary")).toBe(true)
        expect(themeCss.contains(".border-primary")).toBe(true)

        val indexHtml = java.io.File(webOutDir, "index.html").readText()
        expect(indexHtml.contains("<link id=\"genericui-build-theme-css\" rel=\"stylesheet\" href=\"gui/genericui-theme.css?")).toBe(true)
        expect(java.io.File(webOutDir, "app/genericui-theme.css").exists()).toBe(false)

    }


    it("configurable app copyright propagates across desktop rc macos plists ios plists and descriptor with vendor fallback", timeoutMs = 30_000L) {

        fun verifyCopyrightPropagation(
            projectName: String,
            configuredPackageName: String = "com.example.copytest",
            configuredVendor: String,
            configuredCopyright: String?,
            expectedCopyright: String
        ) {
            val tempDir = java.nio.file.Files.createTempDirectory("genericui-copyright-$projectName").toFile()
            try {
                val srcRel = configuredPackageName.replace('.', '/')
                val srcDir = java.io.File(tempDir, "src/commonMain/kotlin/$srcRel").apply { mkdirs() }
                java.io.File(srcDir, "MainFrag.kt").writeText(
                    """
                    package $configuredPackageName
                    import com.nexustools.genericui.component.fragment.Fragment
                    import com.nexustools.genericui.component.fragment.MainAppFragment
                    @MainAppFragment
                    class MainFrag : Fragment()
                    """.trimIndent()
                )
                java.io.File(srcDir, "CopyWorker.kt").writeText(
                    """
                    package $configuredPackageName
                    import com.nexustools.genericui.ext.serviceworker.MainServiceWorker
                    import com.nexustools.genericui.ext.serviceworker.ServiceWorker
                    @MainServiceWorker
                    class CopyWorker : ServiceWorker()
                    """.trimIndent()
                )

                val project = ProjectBuilder.builder().withProjectDir(tempDir).withName(projectName).build()
                project.group = configuredPackageName
                project.version = "1.0.0"
                project.pluginManager.apply("com.nexustools.genericui")
                val ext = project.extensions.getByType(GenericUiExtension::class.java)

                ext.app {
                    id = configuredPackageName
                    name = "CopyTest"
                    version = "1.0.0"
                    packageName = configuredPackageName
                    vendor = configuredVendor
                    if (configuredCopyright != null) {
                        copyright = configuredCopyright
                    }
                }
                ext.application {
                    baseName = "copytest"
                }
                ext.backends {
                    windows()
                    macos()
                    ios()
                    ipados()
                }
                ext.extensions {
                    serviceWorker {
                        autostart = true
                    }
                }

                // Variant resolution check
                expect(GenericUiVariantResolver.resolve(ext, GenericUiVariantScope.WINDOWS).copyright).toEqual(expectedCopyright)
                expect(GenericUiVariantResolver.resolve(ext, GenericUiVariantScope.MACOS).copyright).toEqual(expectedCopyright)

                // 1. Windows .rc LegalCopyright and macOS desktop-resources Info.plist
                val desktopTask = project.tasks.getByName("prepareGenericUiDesktopResources") as GenericUiDesktopResourceTask
                desktopTask.embedWindowsResources.set(false)
                desktopTask.generateDesktopResources()
                val desktopOut = desktopTask.outputDirectory.get().asFile
                val winRc = java.io.File(desktopOut, "windows/app_resources.rc").readText(Charsets.UTF_8)
                expect(winRc.contains("VALUE \"LegalCopyright\", \"$expectedCopyright\\0\"")).toBe(true)
                val desktopMacPlist = java.io.File(desktopOut, "macos/Info.plist").readText(Charsets.UTF_8)
                expect(desktopMacPlist.contains("<key>NSHumanReadableCopyright</key>")).toBe(true)
                expect(desktopMacPlist.contains("<string>$expectedCopyright</string>")).toBe(true)

                // 2. macOS main .app Info.plist (fallback path without desktop-resources Info.plist) + Service Worker helper Info.plist
                desktopOut.deleteRecursively()
                val buildDir = project.layout.buildDirectory.asFile.get()
                fun writeStub(rel: String) {
                    val f = java.io.File(buildDir, rel)
                    f.parentFile?.mkdirs()
                    f.writeBytes(byteArrayOf(1, 2, 3, 4))
                }
                writeStub("bin/macosArm64/debugExecutable/copytest.kexe")
                writeStub("bin/macosArm64/debugExecutable/copytest-sw.kexe")

                val devMac = project.tasks.getByName("developmentMac")
                devMac.actions.forEach { it.execute(devMac) }
                val appBundle = java.io.File(buildDir, "dist/mac/development/CopyTest.app")
                val mainMacPlist = java.io.File(appBundle, "Contents/Info.plist").readText(Charsets.UTF_8)
                expect(mainMacPlist.contains("<key>NSHumanReadableCopyright</key>")).toBe(true)
                expect(mainMacPlist.contains("<string>$expectedCopyright</string>")).toBe(true)
                val helperMacPlist = java.io.File(appBundle, "Contents/Helpers/CopyTest Service Worker.app/Contents/Info.plist").readText(Charsets.UTF_8)
                expect(helperMacPlist.contains("<key>NSHumanReadableCopyright</key>")).toBe(true)
                expect(helperMacPlist.contains("<string>$expectedCopyright</string>")).toBe(true)

                // 3. iOS & iPadOS Info.plist
                val iosTask = project.tasks.getByName("generateGenericUiIosApp") as GenericUiGenerateIosAppTask
                iosTask.generateIosApp()
                val iosPlist = java.io.File(iosTask.outputDirectory.get().asFile, "Info.plist").readText(Charsets.UTF_8)
                expect(iosPlist.contains("<key>NSHumanReadableCopyright</key>")).toBe(true)
                expect(iosPlist.contains("<string>$expectedCopyright</string>")).toBe(true)

                val ipadosTask = project.tasks.getByName("generateGenericUiIpadosApp") as GenericUiGenerateIosAppTask
                ipadosTask.generateIosApp()
                val ipadosPlist = java.io.File(ipadosTask.outputDirectory.get().asFile, "Info.plist").readText(Charsets.UTF_8)
                expect(ipadosPlist.contains("<key>NSHumanReadableCopyright</key>")).toBe(true)
                expect(ipadosPlist.contains("<string>$expectedCopyright</string>")).toBe(true)

                // 4. GenericUiAppDescriptor
                val launchersTask = project.tasks.getByName("generateGenericUiLaunchers") as GenericUiGenerateLaunchersTask
                launchersTask.generateLaunchers()
                val winDescriptor = java.io.File(
                    launchersTask.outputDirectory.get().asFile,
                    "windows/kotlin/$srcRel/generated/GeneratedWindowsAppDescriptor.kt"
                ).readText(Charsets.UTF_8)
                expect(winDescriptor.contains("copyright = \"$expectedCopyright\"")).toBe(true)
            } finally {
                tempDir.deleteRecursively()
            }
        }

        expect(GenericUiVariantResolver.deriveDefaultCopyright("com.nexustools", null, "Acme")).toEqual("Copyright (c) nexustools")
        expect(GenericUiVariantResolver.deriveDefaultCopyright("com.katelynslater", null, "Acme")).toEqual("Copyright (c) katelynslater")
        expect(GenericUiVariantResolver.deriveDefaultCopyright("myorg", null, "Acme")).toEqual("Copyright (c) myorg")
        expect(GenericUiVariantResolver.deriveDefaultCopyright("", "", "Acme")).toEqual("Copyright (c) Acme")

        verifyCopyrightPropagation(
            projectName = "explicit-copy",
            configuredVendor = "Katelyn Slater",
            configuredCopyright = "Copyright © Katelyn Slater",
            expectedCopyright = "Copyright © Katelyn Slater"
        )
        verifyCopyrightPropagation(
            projectName = "default-nexustools",
            configuredPackageName = "com.nexustools.demo",
            configuredVendor = "Acme Corp",
            configuredCopyright = null,
            expectedCopyright = "Copyright (c) nexustools"
        )
        verifyCopyrightPropagation(
            projectName = "default-katelynslater",
            configuredPackageName = "com.katelynslater.episodecaster",
            configuredVendor = "Episode Caster",
            configuredCopyright = null,
            expectedCopyright = "Copyright (c) katelynslater"
        )

    }


    it("configurable app version defaults to latest git tag and includes git hash across all backends with override support", timeoutMs = 30_000L) {

        expect(GenericUiGitVersionResolver.normalizeTagVersion("v1.0.0-beta.1")).toEqual("1.0.0-beta.1")
        expect(GenericUiGitVersionResolver.normalizeTagVersion("V2.3.4")).toEqual("2.3.4")
        expect(GenericUiGitVersionResolver.normalizeTagVersion("1.2.3")).toEqual("1.2.3")
        expect(GenericUiGitVersionResolver.formatVersionWithGitHash("1.0.0-beta.1", "abc1234")).toEqual("1.0.0-beta.1+abc1234")
        expect(GenericUiGitVersionResolver.formatVersionWithGitHash("1.0.0-beta.1", "")).toEqual("1.0.0-beta.1")
        expect(GenericUiGitVersionResolver.resolveMacosBundleVersion("1.0.0-beta.1", "", "abc1234")).toEqual("abc1234")
        expect(GenericUiGitVersionResolver.resolveMacosBundleVersion("1.0.0-beta.1", "42", "abc1234")).toEqual("42")
        expect(GenericUiGitVersionResolver.resolveNumericAppleBuildVersion("1.0.0-beta.1", "")).toEqual("1.0.0")

        fun runGit(dir: java.io.File, vararg args: String): String {
            val proc = ProcessBuilder(listOf("git") + args.toList())
                .directory(dir)
                .redirectErrorStream(true)
                .start()
            val out = proc.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }.trim()
            expect(proc.waitFor()).toEqual(0)
            return out
        }

        val repoDir = java.nio.file.Files.createTempDirectory("genericui-git-version-repo").toFile()
        val nonGitDir = java.nio.file.Files.createTempDirectory("genericui-nongit-version").toFile()
        try {
            runGit(repoDir, "init")
            runGit(repoDir, "config", "user.email", "test@example.com")
            runGit(repoDir, "config", "user.name", "Test User")
            val srcRel = "com/example/vertest"
            val srcDir = java.io.File(repoDir, "src/commonMain/kotlin/$srcRel").apply { mkdirs() }
            java.io.File(srcDir, "MainFrag.kt").writeText(
                """
                package com.example.vertest
                import com.nexustools.genericui.component.fragment.Fragment
                import com.nexustools.genericui.component.fragment.MainAppFragment
                @MainAppFragment
                class MainFrag : Fragment()
                """.trimIndent()
            )
            java.io.File(srcDir, "VerWorker.kt").writeText(
                """
                package com.example.vertest
                import com.nexustools.genericui.ext.serviceworker.MainServiceWorker
                import com.nexustools.genericui.ext.serviceworker.ServiceWorker
                @MainServiceWorker
                class VerWorker : ServiceWorker()
                """.trimIndent()
            )
            runGit(repoDir, "add", ".")
            runGit(repoDir, "commit", "-m", "Initial commit")
            runGit(repoDir, "tag", "v2.4.0-beta.1")
            val expectedHash = runGit(repoDir, "rev-parse", "--short", "HEAD")

            val gitInfo = GenericUiGitVersionResolver.resolveFromDirectory(repoDir)
            expect(gitInfo.shortHash).toEqual(expectedHash)
            expect(gitInfo.latestTag).toEqual("v2.4.0-beta.1")
            expect(gitInfo.normalizedTagVersion).toEqual("2.4.0-beta.1")

            // 1. Default consumer project inside git repo: inherits tag 2.4.0-beta.1 and git hash
            val defaultProject = ProjectBuilder.builder().withProjectDir(repoDir).withName("vertest").build()
            defaultProject.group = "com.example.vertest"
            defaultProject.version = "0.9.0"
            defaultProject.pluginManager.apply("com.nexustools.genericui")
            val ext = defaultProject.extensions.getByType(GenericUiExtension::class.java)
            ext.app {
                id = "com.example.vertest"
                name = "VerTest"
                packageName = "com.example.vertest"
            }
            ext.application {
                baseName = "vertest"
            }
            ext.backends {
                all()
            }
            ext.extensions {
                serviceWorker {
                    autostart = true
                }
            }

            val resolvedMac = GenericUiGradlePlugin.resolveVariantWithProjectFallbacksStatic(
                defaultProject,
                ext,
                GenericUiVariantScope.MACOS
            )
            expect(resolvedMac.appVersion).toEqual("2.4.0-beta.1")
            expect(resolvedMac.gitHash).toEqual(expectedHash)
            expect(resolvedMac.buildVersion).toEqual(expectedHash)

            // Desktop resources: Windows .rc, macOS Info.plist, Linux .desktop
            val desktopTask = defaultProject.tasks.getByName("prepareGenericUiDesktopResources") as GenericUiDesktopResourceTask
            desktopTask.embedWindowsResources.set(false)
            desktopTask.generateDesktopResources()
            val desktopOut = desktopTask.outputDirectory.get().asFile
            val winRc = java.io.File(desktopOut, "windows/app_resources.rc").readText(Charsets.UTF_8)
            expect(winRc.contains("FILEVERSION 2,4,0,0")).toBe(true)
            expect(winRc.contains("PRODUCTVERSION 2,4,0,0")).toBe(true)
            expect(winRc.contains("VALUE \"FileVersion\", \"2.4.0-beta.1+$expectedHash\\0\"")).toBe(true)
            expect(winRc.contains("VALUE \"ProductVersion\", \"2.4.0-beta.1+$expectedHash\\0\"")).toBe(true)
            expect(winRc.contains("VALUE \"GitCommit\", \"$expectedHash\\0\"")).toBe(true)

            val macPlist = java.io.File(desktopOut, "macos/Info.plist").readText(Charsets.UTF_8)
            expect(macPlist.contains("<key>CFBundleShortVersionString</key>\n    <string>2.4.0-beta.1</string>")).toBe(true)
            expect(macPlist.contains("<key>CFBundleVersion</key>\n    <string>$expectedHash</string>")).toBe(true)
            expect(macPlist.contains("<key>GenericUIGitCommit</key>\n    <string>$expectedHash</string>")).toBe(true)

            val linuxDesktop = java.io.File(desktopOut, "linux/vertest.desktop").readText(Charsets.UTF_8)
            expect(linuxDesktop.contains("Version=1.0")).toBe(true)
            expect(linuxDesktop.contains("X-GenericUI-AppVersion=2.4.0-beta.1")).toBe(true)
            expect(linuxDesktop.contains("X-GenericUI-GitCommit=$expectedHash")).toBe(true)

            // macOS bundle + Service Worker helper Info.plist
            desktopOut.deleteRecursively()
            val buildDir = defaultProject.layout.buildDirectory.asFile.get()
            fun writeStub(rel: String) {
                val f = java.io.File(buildDir, rel)
                f.parentFile?.mkdirs()
                f.writeBytes(byteArrayOf(1, 2, 3, 4))
            }
            writeStub("bin/macosArm64/debugExecutable/vertest.kexe")
            writeStub("bin/macosArm64/debugExecutable/vertest-sw.kexe")
            val devMac = defaultProject.tasks.getByName("developmentMac")
            devMac.actions.forEach { it.execute(devMac) }
            val helperPlist = java.io.File(
                buildDir,
                "dist/mac/development/VerTest.app/Contents/Helpers/VerTest Service Worker.app/Contents/Info.plist"
            ).readText(Charsets.UTF_8)
            expect(helperPlist.contains("<key>CFBundleShortVersionString</key>\n    <string>2.4.0-beta.1</string>")).toBe(true)
            expect(helperPlist.contains("<key>CFBundleVersion</key>\n    <string>$expectedHash</string>")).toBe(true)
            expect(helperPlist.contains("<key>GenericUIGitCommit</key>\n    <string>$expectedHash</string>")).toBe(true)

            // Android manifest + iOS Info.plist + Launchers descriptor + Swing MANIFEST.MF + Web index.html check
            val manifestTask = defaultProject.tasks.getByName("generateGenericUiAndroidManifest") as GenericUiGenerateAndroidManifestTask
            manifestTask.generate()
            val androidManifest = manifestTask.outputManifestFile.get().asFile.readText(Charsets.UTF_8)
            expect(androidManifest.contains("android:versionName=\"2.4.0-beta.1+$expectedHash\"")).toBe(true)
            expect(androidManifest.contains("android:versionCode=\"20400\"")).toBe(true)

            val iosTask = defaultProject.tasks.getByName("generateGenericUiIosApp") as GenericUiGenerateIosAppTask
            iosTask.generateIosApp()
            val iosPlist = java.io.File(iosTask.outputDirectory.get().asFile, "Info.plist").readText(Charsets.UTF_8)
            expect(iosPlist.contains("<key>CFBundleShortVersionString</key>\n    <string>2.4.0-beta.1</string>")).toBe(true)
            expect(iosPlist.contains("<key>CFBundleVersion</key>\n    <string>2.4.0</string>")).toBe(true)
            expect(iosPlist.contains("<key>GenericUIGitCommit</key>\n    <string>$expectedHash</string>")).toBe(true)

            val launchersTask = defaultProject.tasks.getByName("generateGenericUiLaunchers") as GenericUiGenerateLaunchersTask
            launchersTask.generateLaunchers()
            val macDescriptor = java.io.File(
                launchersTask.outputDirectory.get().asFile,
                "macos/kotlin/$srcRel/generated/GeneratedMacosAppDescriptor.kt"
            ).readText(Charsets.UTF_8)
            expect(macDescriptor.contains("appVersion = \"2.4.0-beta.1\"")).toBe(true)
            expect(macDescriptor.contains("gitHash = \"$expectedHash\"")).toBe(true)

            val swingJarOut = java.io.File(buildDir, "test-swing.jar")
            val swingTask = defaultProject.tasks.getByName("packageGenericUiSwingDevelopmentJar") as GenericUiPackageSwingJarTask
            swingTask.buildFatSwingJar(
                inputJars = emptyList(),
                mainClass = "com.example.vertest.Main",
                appTitle = "VerTest",
                appVersion = resolvedMac.appVersion,
                outputJarFile = swingJarOut,
                gitHash = resolvedMac.gitHash
            )
            java.util.jar.JarFile(swingJarOut).use { jf ->
                val attrs = jf.manifest.mainAttributes
                expect(attrs.getValue("Implementation-Version")).toEqual("2.4.0-beta.1+$expectedHash")
                expect(attrs.getValue("Implementation-Build")).toEqual(expectedHash)
                Unit
            }

            val webTask = defaultProject.tasks.getByName("packageGenericUiWebDevelopmentDistribution") as GenericUiWebDistributionTask
            expect(webTask.appVersion.orNull).toEqual("2.4.0-beta.1")
            expect(webTask.gitHash.orNull).toEqual(expectedHash)

            // 2. Explicit consumer override (including explicit "1.0.0") must not be clobbered by tag or project.version
            val explicitExt = GenericUiExtension().apply {
                app {
                    id = "com.example.explicit"
                    name = "ExplicitApp"
                    version = "1.0.0"
                }
            }
            val explicitResolved = GenericUiVariantResolver.resolve(
                extension = explicitExt,
                targetScope = GenericUiVariantScope.MACOS,
                projectVersion = "0.9.0",
                gitInfo = gitInfo
            )
            expect(explicitResolved.appVersion).toEqual("1.0.0")
            expect(explicitResolved.gitHash).toEqual(expectedHash)

            // Opt-out flags
            val optOutExt = GenericUiExtension().apply {
                app {
                    useGitTagVersion = false
                    includeGitHash = false
                }
            }
            val optOutResolved = GenericUiVariantResolver.resolve(
                extension = optOutExt,
                targetScope = GenericUiVariantScope.MACOS,
                projectVersion = "0.9.0",
                gitInfo = gitInfo
            )
            expect(optOutResolved.appVersion).toEqual("0.9.0")
            expect(optOutResolved.gitHash).toEqual("")

            // 3. Non-git directory falls back cleanly to project.version -> "1.0.0" with empty hash
            val nonGitInfo = GenericUiGitVersionResolver.resolveFromDirectory(nonGitDir)
            expect(nonGitInfo.shortHash).toBeNull()
            expect(nonGitInfo.normalizedTagVersion).toBeNull()
            val nonGitResolved = GenericUiVariantResolver.resolve(
                extension = GenericUiExtension(),
                targetScope = GenericUiVariantScope.MACOS,
                projectVersion = null,
                gitInfo = nonGitInfo
            )
            expect(nonGitResolved.appVersion).toEqual("1.0.0")
            expect(nonGitResolved.gitHash).toEqual("")
            expect(GenericUiGitVersionResolver.resolveMacosBundleVersion("1.0.0", "", nonGitResolved.gitHash)).toEqual("1.0.0")
        } finally {
            repoDir.deleteRecursively()
            nonGitDir.deleteRecursively()
        }

    }

    it("jestElectricRunner sourceSets, real compilations without kjestTest, and KJestSourceVerificationTask rules work end-to-end", timeoutMs = 30_000L) {
        val project = ProjectBuilder.builder().withName("electric-hierarchy-app").build()
        project.pluginManager.apply("com.nexustools.genericui")
        val ext = project.extensions.getByType(GenericUiExtension::class.java)
        expect(ext.testing.sourceSetTreeName).toEqual("jestElectricRunner")
        ext.backends {
            nodejs(true)
            all()
        }

        val kmp = project.extensions.getByType(
            org.jetbrains.kotlin.gradle.dsl.KotlinMultiplatformExtension::class.java
        )
        val ss = kmp.sourceSets
        val expectedElectricSourceSets = listOf(
            "commonJestElectricRunner",
            "webJestElectricRunner",
            "nodeJestElectricRunner",
            "systemJestElectricRunner",
            "appleJestElectricRunner",
            "jvmCommonJestElectricRunner",
            "desktopJestElectricRunner",
            "swingJestElectricRunner",
            "cursesJestElectricRunner",
            "nativeDesktopJestElectricRunner",
            "windowsJestElectricRunner",
            "macJestElectricRunner",
            "macosJestElectricRunner",
            "linuxJestElectricRunner",
            "gtkJestElectricRunner",
            "kdeJestElectricRunner",
            "mobileJestElectricRunner",
            "androidJestElectricRunner",
            "iosCommonJestElectricRunner",
            "iosJestElectricRunner",
            "ipadosJestElectricRunner"
        )
        for (name in expectedElectricSourceSets) {
            expect(name in ss.names).toBe(true)
        }

        // Verify strict intra-tree dependsOn hierarchy (zero cross-tree edges to *Main or *Test)
        expect(ss.getByName("commonJestElectricRunner") in ss.getByName("webJestElectricRunner").dependsOn).toBe(true)
        expect(ss.getByName("commonJestElectricRunner") in ss.getByName("nodeJestElectricRunner").dependsOn).toBe(true)
        expect(ss.getByName("commonJestElectricRunner") in ss.getByName("systemJestElectricRunner").dependsOn).toBe(true)
        expect(ss.getByName("systemJestElectricRunner") in ss.getByName("appleJestElectricRunner").dependsOn).toBe(true)
        expect(ss.getByName("systemJestElectricRunner") in ss.getByName("jvmCommonJestElectricRunner").dependsOn).toBe(true)
        expect(ss.getByName("systemJestElectricRunner") in ss.getByName("desktopJestElectricRunner").dependsOn).toBe(true)
        expect(ss.getByName("desktopJestElectricRunner") in ss.getByName("swingJestElectricRunner").dependsOn).toBe(true)
        expect(ss.getByName("jvmCommonJestElectricRunner") in ss.getByName("swingJestElectricRunner").dependsOn).toBe(true)
        expect(ss.getByName("systemJestElectricRunner") in ss.getByName("cursesJestElectricRunner").dependsOn).toBe(true)
        expect(ss.getByName("desktopJestElectricRunner") in ss.getByName("nativeDesktopJestElectricRunner").dependsOn).toBe(true)
        expect(ss.getByName("nativeDesktopJestElectricRunner") in ss.getByName("windowsJestElectricRunner").dependsOn).toBe(true)
        expect(ss.getByName("nativeDesktopJestElectricRunner") in ss.getByName("macJestElectricRunner").dependsOn).toBe(true)
        expect(ss.getByName("appleJestElectricRunner") in ss.getByName("macJestElectricRunner").dependsOn).toBe(true)
        expect(ss.getByName("macJestElectricRunner") in ss.getByName("macosJestElectricRunner").dependsOn).toBe(true)
        expect(ss.getByName("nativeDesktopJestElectricRunner") in ss.getByName("linuxJestElectricRunner").dependsOn).toBe(true)
        expect(ss.getByName("linuxJestElectricRunner") in ss.getByName("gtkJestElectricRunner").dependsOn).toBe(true)
        expect(ss.getByName("linuxJestElectricRunner") in ss.getByName("kdeJestElectricRunner").dependsOn).toBe(true)
        expect(ss.getByName("systemJestElectricRunner") in ss.getByName("mobileJestElectricRunner").dependsOn).toBe(true)
        expect(ss.getByName("mobileJestElectricRunner") in ss.getByName("androidJestElectricRunner").dependsOn).toBe(true)
        expect(ss.getByName("jvmCommonJestElectricRunner") in ss.getByName("androidJestElectricRunner").dependsOn).toBe(true)
        expect(ss.getByName("mobileJestElectricRunner") in ss.getByName("iosCommonJestElectricRunner").dependsOn).toBe(true)
        expect(ss.getByName("appleJestElectricRunner") in ss.getByName("iosCommonJestElectricRunner").dependsOn).toBe(true)
        expect(ss.getByName("iosCommonJestElectricRunner") in ss.getByName("iosJestElectricRunner").dependsOn).toBe(true)
        expect(ss.getByName("iosCommonJestElectricRunner") in ss.getByName("ipadosJestElectricRunner").dependsOn).toBe(true)

        for (name in expectedElectricSourceSets) {
            val deps = ss.getByName(name).dependsOn.map { it.name }
            expect(deps.none { it.endsWith("Test") || it.endsWith("Main") || it == "common" }).toBe(true)
        }

        // Verify real jestElectricRunner compilations on JVM, Native, JS, WasmJS and ZERO kjestTest compilations
        val expectedTargets = listOf(
            "jvm",
            "mingwX64",
            "macosArm64",
            "linuxX64",
            "linuxArm64",
            "iosArm64",
            "iosSimulatorArm64",
            "jsWeb",
            "wasmJsWeb",
            "jsNode",
            "wasmJsNode"
        )
        for (targetName in expectedTargets) {
            val target = kmp.targets.getByName(targetName)
            expect("jestElectricRunner" in target.compilations.names).toBe(true)
            expect("kjestTest" in target.compilations.names).toBe(false)
            val mainComp = target.compilations.getByName("main")
            val electricComp = target.compilations.getByName("jestElectricRunner")
            expect(mainComp in electricComp.associatedCompilations).toBe(true)
        }
        expect(ss.getByName("swingJestElectricRunner") in ss.getByName("jvmJestElectricRunner").dependsOn).toBe(true)
        expect(ss.getByName("windowsJestElectricRunner") in ss.getByName("mingwX64JestElectricRunner").dependsOn).toBe(true)
        expect(ss.getByName("macosJestElectricRunner") in ss.getByName("macosArm64JestElectricRunner").dependsOn).toBe(true)
        expect(ss.getByName("gtkJestElectricRunner") in ss.getByName("linuxX64JestElectricRunner").dependsOn).toBe(true)
        expect(ss.getByName("kdeJestElectricRunner") in ss.getByName("linuxX64JestElectricRunner").dependsOn).toBe(true)
        expect(ss.getByName("iosJestElectricRunner") in ss.getByName("iosArm64JestElectricRunner").dependsOn).toBe(true)
        expect(ss.getByName("ipadosJestElectricRunner") in ss.getByName("iosArm64JestElectricRunner").dependsOn).toBe(true)
        expect(ss.getByName("webJestElectricRunner") in ss.getByName("jsWebJestElectricRunner").dependsOn).toBe(true)
        expect(ss.getByName("webJestElectricRunner") in ss.getByName("wasmJsWebJestElectricRunner").dependsOn).toBe(true)
        expect(ss.getByName("nodeJestElectricRunner") in ss.getByName("jsNodeJestElectricRunner").dependsOn).toBe(true)
        expect(ss.getByName("nodeJestElectricRunner") in ss.getByName("wasmJsNodeJestElectricRunner").dependsOn).toBe(true)

        // Verify GenericUiSourceSetsConfig exposes all *JestElectricRunner specs
        for (specName in listOf(
            "commonJestElectricRunner",
            "webJestElectricRunner",
            "nodeJestElectricRunner",
            "systemJestElectricRunner",
            "appleJestElectricRunner",
            "jvmCommonJestElectricRunner",
            "desktopJestElectricRunner",
            "swingJestElectricRunner",
            "cursesJestElectricRunner",
            "nativeDesktopJestElectricRunner",
            "windowsJestElectricRunner",
            "macJestElectricRunner",
            "linuxJestElectricRunner",
            "gtkJestElectricRunner",
            "kdeJestElectricRunner",
            "mobileJestElectricRunner",
            "androidJestElectricRunner",
            "iosCommonJestElectricRunner",
            "iosJestElectricRunner",
            "ipadosJestElectricRunner"
        )) {
            expect(ext.sourceSets.maybeCreate(specName).name).toEqual(specName)
        }

        // Verify verifyGenericUiJestOnlyTests rejects forbidden patterns & anti-cheat in src/commonJestElectricRunner/
        val commonElectricDir = java.io.File(project.projectDir, "src/commonJestElectricRunner/kotlin/com/example").apply { mkdirs() }
        val sampleFile = java.io.File(commonElectricDir, "SampleElectricTest.kt")
        sampleFile.writeText(
            """
            package com.example
            import com.nexustools.knode.jest.dsl.jestSuite
            val okSuite = jestSuite("Ok") {
                it("passes") { expect(1 + 1).toEqual(2) }
            }
            """.trimIndent()
        )
        val verifyTask = project.tasks.getByName("verifyGenericUiJestOnlyTests")
        verifyTask.actions.forEach { it.execute(verifyTask) }

        val badSnippets = listOf(
            "import " + "org.junit.Test",
            "import " + "kotlin.test.assertEquals",
            "val r = " + "RoboElectricRunner()",
            "import " + "org.robolectric.Robolectric",
            "val s = jestSuite(\"Skip\") { " + "x" + "it(\"skipped\") { } }"
        )
        for (bad in badSnippets) {
            sampleFile.writeText("package com.example\n$bad\n")
            var threw = false
            try {
                verifyTask.actions.forEach { it.execute(verifyTask) }
            } catch (_: org.gradle.api.GradleException) {
                threw = true
            }
            expect(threw).toBe(true)
        }
    }

    it("D4 dual-tree enableRawJestTasks=true configures both jest* and jestElectricRunner* trees without error", timeoutMs = 30_000L) {
        val project = ProjectBuilder.builder().withName("d4-dual-tree-app").build()
        project.pluginManager.apply("com.nexustools.genericui")
        val ext = project.extensions.getByType(GenericUiExtension::class.java)
        ext.testing {
            enableRawJestTasks = true
        }
        ext.backends {
            nodejs(true)
            all()
        }

        (project as org.gradle.api.internal.project.ProjectInternal).evaluate()

        val kmp = project.extensions.getByType(
            org.jetbrains.kotlin.gradle.dsl.KotlinMultiplatformExtension::class.java
        )
        expect("commonJest" in kmp.sourceSets.names).toBe(true)
        expect("commonJestElectricRunner" in kmp.sourceSets.names).toBe(true)
        expect("androidJestElectricRunner" in kmp.sourceSets.names).toBe(true)

        for (targetName in listOf("jvm", "mingwX64", "macosArm64", "linuxX64", "jsWeb", "wasmJsWeb", "jsNode", "wasmJsNode")) {
            val target = kmp.targets.getByName(targetName)
            expect("jest" in target.compilations.names).toBe(true)
            expect("jestElectricRunner" in target.compilations.names).toBe(true)
            expect("kjestTest" in target.compilations.names).toBe(false)
        }

        for (taskName in listOf(
            "jest",
            "jestJvm",
            "jestWindowsX64",
            "jestNodeJs",
            "jestNodeWasmJs",
            "jestElectricRunner",
            "jestElectricRunnerSwing",
            "jestElectricRunnerWindowsX64",
            "jestElectricRunnerNodeJs",
            "jestElectricRunnerNodeWasmJs",
            "jestElectricRunnerWebJs",
            "jestElectricRunnerWebWasmJs"
        )) {
            expect(project.tasks.findByName(taskName)).toBeNotNull()
        }
    }
}
