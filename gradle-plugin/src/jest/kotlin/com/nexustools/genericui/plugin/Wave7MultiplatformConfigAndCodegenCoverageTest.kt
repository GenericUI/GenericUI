package com.nexustools.genericui.plugin

import com.nexustools.genericui.plugin.spi.ExtensionBuildContext
import com.nexustools.genericui.plugin.spi.GenericUiExtensionContributor
import com.nexustools.genericui.plugin.spi.GenericUiExtensionContributorRegistry
import com.nexustools.genericui.plugin.spi.SecondaryDesktopExecutableContribution
import com.nexustools.knode.gradle.KNodeExtension
import com.nexustools.knode.gradle.KNodeTargetScope
import com.nexustools.knode.gradle.spi.KNodeExtensionBuildContext
import com.nexustools.knode.jest.dsl.JestSuite
import com.nexustools.knode.jest.dsl.JestSuiteNode
import com.nexustools.knode.jest.dsl.expect
import com.nexustools.knode.jest.dsl.jestSuite
import org.gradle.api.Action
import org.gradle.api.GradleException
import org.gradle.api.Project
import org.gradle.testfixtures.ProjectBuilder
import java.io.File
import java.lang.reflect.InvocationTargetException
import java.nio.file.Files

private fun wave7MppUnwrap(block: () -> Unit): Throwable? = try {
    block()
    null
} catch (ex: InvocationTargetException) {
    ex.targetException ?: ex
} catch (ex: Throwable) {
    ex
}

private class Wave7FakeHostTestBuilder {
    var includeAndroidResources: Boolean = false
    var returnDefaultValues: Boolean = false
}

private class Wave7FakeAndroidExtAction {
    var namespace: String = ""
    var compileSdk: Int = 0
    var minSdk: Int = 0
    val hostTestBuilder = Wave7FakeHostTestBuilder()
    fun withHostTest(action: Action<Wave7FakeHostTestBuilder>) {
        action.execute(hostTestBuilder)
    }
}

private class Wave7FakeAndroidExtFn1 {
    val hostTestBuilder = Wave7FakeHostTestBuilder()
    fun withHostTest(fn: (Wave7FakeHostTestBuilder) -> Unit) {
        fn(hostTestBuilder)
    }
}

private class Wave7FakeAndroidExtNoArg {
    var called: Boolean = false
    fun withHostTest() {
        called = true
    }
}

private class Wave7ExposedConfigurator : GenericUiMultiplatformConfigurator() {
    fun callConfigureKotlinTargets(project: Project, kotlinExt: Any, extension: KNodeExtension) =
        configureKotlinTargets(project, kotlinExt, extension)

    fun callConfigureAndroidTarget(project: Project, kotlinExt: Any, hasTarget: (String) -> Boolean) =
        configureAndroidTarget(project, kotlinExt, hasTarget)

    fun callConfigureNativeDesktopDependencies(
        project: Project,
        kotlinExt: Any,
        extension: KNodeExtension,
        systemExtensionPaths: List<String>,
        scope: KNodeTargetScope,
        candidateSourceSets: List<String>,
        generatedBootstrapRoot: File?
    ) = configureNativeDesktopDependencies(
        project, kotlinExt, extension, systemExtensionPaths, scope, candidateSourceSets, generatedBootstrapRoot
    )

    fun callConfigureNativeBinariesAndLinks(project: Project, kotlinExt: Any, extension: KNodeExtension) =
        configureNativeBinariesAndLinks(project, kotlinExt, extension)

    fun callConfigureSourceSetsAndDependencies(
        project: Project,
        kotlinExt: Any,
        extension: KNodeExtension,
        generatedBootstrapRoot: File?
    ) = configureSourceSetsAndDependencies(project, kotlinExt, extension, generatedBootstrapRoot)

    fun callBuildSpiContext(project: Project, extension: KNodeExtension): KNodeExtensionBuildContext =
        buildSpiContext(project, extension)
}

@JestSuite
val wave7MultiplatformConfigAndCodegenSuite: JestSuiteNode = jestSuite("Wave7 Multiplatform, Config & Codegen Coverage") {

    it("GenericUiApplicationConfig and GenericUiDesktopConfig cover all delegated metadata, icon, window, and build DSL methods", timeoutMs = 30_000L) {
        val desktop = GenericUiDesktopConfig()
        val app = GenericUiApplicationConfig(desktop)

        app.appName = "Wave7 App"
        app.appId = "com.w7.app"
        app.appVersion = "3.2.1"
        app.buildVersion = "99"
        app.vendor = "NexusTools"
        app.description = "Wave7 Test Application"
        app.copyright = "Copyright 2026"
        app.license = "Apache-2.0"
        app.homepageUrl = "https://example.org"
        app.issuesUrl = "https://example.org/issues"
        app.themeColor = "#112233"
        app.allowInstallAsWebApp = true
        app.icon = "icon.png"
        app.windowsIcon = "win.ico"
        app.appleIcon = "apple.png"
        app.macIcon = "mac.icns"
        app.macosIcon = "macos.icns"
        app.iosIcon = "ios.png"
        app.ipadosIcon = "ipados.png"
        app.ipadIcon = "ipad.png"
        app.linuxIcon = "linux.png"
        app.webIcon = "web.svg"
        app.windowWidth = 1440
        app.windowHeight = 900

        expect(app.appName).toBe("Wave7 App")
        expect(app.appId).toBe("com.w7.app")
        expect(app.appVersion).toBe("3.2.1")
        expect(app.buildVersion).toBe("99")
        expect(app.vendor).toBe("NexusTools")
        expect(app.description).toBe("Wave7 Test Application")
        expect(app.copyright).toBe("Copyright 2026")
        expect(app.license).toBe("Apache-2.0")
        expect(app.homepageUrl).toBe("https://example.org")
        expect(app.issuesUrl).toBe("https://example.org/issues")
        expect(app.themeColor).toBe("#112233")
        expect(app.allowInstallAsWebApp).toBe(true)
        expect(app.icon).toBe("icon.png")
        expect(app.windowsIcon).toBe("win.ico")
        expect(app.appleIcon).toBe("apple.png")
        expect(app.macIcon).toBe("macos.icns")
        expect(app.macosIcon).toBe("macos.icns")
        expect(app.iosIcon).toBe("ios.png")
        expect(app.ipadosIcon).toBe("ipad.png")
        expect(app.ipadIcon).toBe("ipad.png")
        expect(app.linuxIcon).toBe("linux.png")
        expect(app.webIcon).toBe("web.svg")
        expect(app.windowWidth).toBe(1440)
        expect(app.windowHeight).toBe(900)
        expect(app.resolveEffectiveWebIconPath()).toBe("web.svg")

        app.desktop {
            requireAdminOnWindows = true
            darkTitleBar = false
            macosTrayIcon("tray.png")
            bonjourServices("_http._tcp", "_http._tcp", " _ws._tcp ")
        }
        expect(desktop.requireAdminOnWindows).toBe(true)
        expect(desktop.darkTitleBar).toBe(false)
        expect(desktop.darkTitleBarExplicitlySet).toBe(true)
        expect(desktop.macosTrayIcon).toBe("tray.png")
        expect(desktop.macBonjourServices).toEqual(listOf("_http._tcp", "_ws._tcp"))

        app.icon("c.png")
        app.windowsIcon("w.ico")
        app.appleIcon("a.png")
        app.apple { icon = "a2.png" }
        app.macIcon("m.icns")
        app.macosIcon("m2.icns")
        app.mac { icon = "m3.icns" }
        app.macos { icon = "m4.icns" }
        app.iosIcon("i.png")
        app.ios { icon = "i2.png" }
        app.ipadosIcon("p.png")
        app.ipadIcon("p2.png")
        app.ipados { icon = "p3.png" }
        app.ipad { icon = "p4.png" }
        app.linuxIcon("l.png")
        app.webIcon("w.svg")
        app.themeColor("#224466")
        app.webManifest { shortName = "W7" }
        app.webBuild(
            icon = "wb.svg",
            generateManifest = true,
            allowInstallAsWebApp = true,
            shortName = "W7B",
            themeColor = "#335577",
            backgroundColor = "#000000",
            display = "fullscreen",
            orientation = "portrait",
            startUrl = "/index.html",
            scope = "/",
            categories = listOf("utilities", "productivity")
        )
        app.metadata(
            appName = "W7Meta",
            appId = "com.w7.meta",
            appVersion = "4.0.0",
            vendor = "W7Vendor",
            description = "Desc",
            copyright = "Copy",
            license = "MIT",
            homepageUrl = "https://w7.dev",
            issuesUrl = "https://w7.dev/issues",
            themeColor = "#446688"
        )
        app.window(
            title = "WinTitle",
            width = 1600,
            height = 1000,
            minWidth = 800,
            minHeight = 600,
            resizable = false
        )
        app.windowsBuild(
            icon = "wb.ico",
            installSubdir = "W7\\Sub",
            msiUpgradeCode = "11111111-1111-1111-1111-111111111111",
            requireAdmin = false,
            highDpiAware = false
        )
        app.macBuild(
            icon = "mb.icns",
            bundleId = "com.w7.mac",
            category = "public.app-category.developer-tools",
            minimumSystemVersion = "13.0"
        )
        app.linuxBuild(icon = "lb.png", categories = "Development;")
        app.icons(
            windows = "iw.ico",
            mac = "im.icns",
            linux = "il.png",
            web = "iw.svg",
            common = "ic.png",
            apple = "ia.png",
            ios = "ii.png",
            ipados = "ip.png"
        )
        app.resource("CustomKey", "CustomVal")
        app.bundleResource("assets/extra")

        expect(desktop.resolveEffectiveWindowsIconPath()).toBe("iw.ico")
        expect(desktop.resolveEffectiveAppleIconPath()).toBe("ia.png")
        expect(desktop.resolveEffectiveMacIconPath()).toBe("im.icns")
        expect(desktop.resolveEffectiveIosIconPath()).toBe("ii.png")
        expect(desktop.resolveEffectiveIpadosIconPath()).toBe("ip.png")
        expect(desktop.resolveEffectiveLinuxIconPath()).toBe("il.png")
        expect(desktop.resolveEffectiveCommonIconPath()).toBe("ic.png")
        expect(desktop.customResourceEntries["CustomKey"]).toBe("CustomVal")
        expect(desktop.bundledResourcePaths).toEqual(listOf("assets/extra"))
    }

    it("GenericUiCodegenTask covers disabled cleanup, schema, serviceWorkerCodecs, binaryCodecs, default dirs, and unsupported kind error", timeoutMs = 45_000L) {
        val tempDir = Files.createTempDirectory("wave7-codegen-task").toFile()
        try {
            val projDir = File(tempDir, "proj").apply { mkdirs() }
            File(projDir, "src/commonMain/kotlin/com/w7/Models.kt").apply {
                parentFile?.mkdirs()
                writeText(
                    """
                    package com.w7
                    import com.nexustools.genericui.component.fragment.MainAppFragment
                    @MainAppFragment
                    class W7App
                    """.trimIndent(),
                    Charsets.UTF_8
                )
            }
            val project = ProjectBuilder.builder().withProjectDir(projDir).build()
            val task = project.tasks.register("codegenW7", GenericUiCodegenTask::class.java).get()

            // 1. Disabled deletes stale output dir and recreates empty
            val outDisabled = File(tempDir, "out-disabled").apply {
                mkdirs()
                File(this, "stale.kt").writeText("stale")
            }
            task.codegenEnabled.set(false)
            task.codegenKind.set(GenericUiCodegenTask.KIND_SCHEMA)
            task.outputDirectory.set(outDisabled)
            task.sourceDirectories.set(emptyList())
            task.basePackageName.set("com.w7.gen")
            task.generateSources()
            expect(outDisabled.isDirectory && !File(outDisabled, "stale.kt").exists()).toBe(true)

            // 2. Enabled KIND_SCHEMA with default dirs fallback (sourceDirectories empty)
            task.codegenEnabled.set(true)
            task.projectRootPath.set(projDir.absolutePath)
            task.projectNameValue.set("w7proj")
            task.outputDirectory.set(File(tempDir, "out-schema"))
            task.generateSources()
            expect(File(tempDir, "out-schema").exists()).toBe(true)

            // 3. Enabled KIND_SERVICE_WORKER_CODECS
            task.codegenKind.set(GenericUiCodegenTask.KIND_SERVICE_WORKER_CODECS)
            task.outputDirectory.set(File(tempDir, "out-sw"))
            task.generateSources()
            expect(File(tempDir, "out-sw").exists()).toBe(true)

            // 4. Enabled KIND_BINARY_CODECS
            task.codegenKind.set(GenericUiCodegenTask.KIND_BINARY_CODECS)
            task.outputDirectory.set(File(tempDir, "out-bin"))
            task.generateSources()
            expect(File(tempDir, "out-bin").exists()).toBe(true)

            // 5. Unsupported kind throws GradleException
            task.codegenKind.set("unknownKind")
            var badKindErr: GradleException? = null
            try {
                task.generateSources()
            } catch (ex: GradleException) {
                badKindErr = ex
            }
            expect(badKindErr?.message?.contains("Unsupported GenericUiCodegenTask kind") == true).toBe(true)
        } finally {
            tempDir.deleteRecursively()
        }
    }

    it("GenericUiMultiplatformConfigurator covers instance overrides, KNode delegation, curses wiring, addSpecDepsToConfig fallbacks, secondary executable dist staging, and Android hostTest", timeoutMs = 60_000L) {
        val tempDir = Files.createTempDirectory("wave7-mpp-cfg").toFile()
        try {
            val configurator = Wave7ExposedConfigurator()

            // 1. resolveModuleDependency branches
            val plainProj = ProjectBuilder.builder().withProjectDir(File(tempDir, "plain")).withName("plain").build()
            expect(configurator.resolveModuleDependency(plainProj, "org.foo:bar:1.0", "1.0")).toBe("org.foo:bar:1.0")
            expect(configurator.resolveModuleDependency(plainProj, ":system", "2.0")).toBe("com.nexustools.knode:system:2.0")
            expect(configurator.resolveModuleDependency(plainProj, ":jest:core", "2.0")).toBe("com.nexustools.knode.jest:core:2.0")
            expect(wave7MppUnwrap { configurator.resolveModuleDependency(plainProj, ":", "2.0") } is GradleException).toBe(true)

            val knodeRoot = ProjectBuilder.builder().withProjectDir(File(tempDir, "knode")).withName("knode").build()
            expect(configurator.resolveModuleDependency(knodeRoot, ":system", "2.0").toString().isNotEmpty()).toBe(true)

            // 2. Instance overrides delegating to super when GenericUiExtension is absent
            val noGuiProj = ProjectBuilder.builder().withProjectDir(File(tempDir, "no-gui")).build()
            val knodeExtOnly = KNodeExtension()
            configurator.configureTargetsAndBinariesEarly(noGuiProj, knodeExtOnly)
            // Calling configure without KMP plugin throws expected GradleException
            expect(wave7MppUnwrap { configurator.configure(noGuiProj, knodeExtOnly, null) } is GradleException).toBe(true)
            noGuiProj.pluginManager.apply("org.jetbrains.kotlin.multiplatform")
            val realKmp = noGuiProj.extensions.getByName("kotlin")
            configurator.configure(noGuiProj, knodeExtOnly, null)
            configurator.callConfigureKotlinTargets(noGuiProj, realKmp, knodeExtOnly)
            configurator.callConfigureAndroidTarget(noGuiProj, realKmp) { true }
            expect(wave7MppUnwrap { configurator.callConfigureAndroidTarget(noGuiProj, realKmp) { false } } != null).toBe(true)
            configurator.callConfigureNativeDesktopDependencies(noGuiProj, realKmp, knodeExtOnly, emptyList(), KNodeTargetScope.LINUX, emptyList(), null)
            configurator.callConfigureNativeBinariesAndLinks(noGuiProj, realKmp, knodeExtOnly)
            configurator.callConfigureSourceSetsAndDependencies(noGuiProj, realKmp, knodeExtOnly, null)
            expect(configurator.callBuildSpiContext(noGuiProj, knodeExtOnly).projectName).toBe(noGuiProj.name)

            // 3. Instance overrides short-circuiting when GenericUiExtension IS present + configureMultiplatformTargets=false
            val withGuiProj = ProjectBuilder.builder().withProjectDir(File(tempDir, "with-gui")).build()
            val guiExtDisabled = GenericUiExtension().apply { configureMultiplatformTargets = false }
            withGuiProj.extensions.add("genericui", guiExtDisabled)
            configurator.configure(withGuiProj, knodeExtOnly, null)
            configurator.callConfigureKotlinTargets(withGuiProj, realKmp, knodeExtOnly)
            configurator.callConfigureAndroidTarget(withGuiProj, realKmp) { false }
            configurator.callConfigureNativeDesktopDependencies(withGuiProj, realKmp, knodeExtOnly, emptyList(), KNodeTargetScope.LINUX, emptyList(), null)
            configurator.callConfigureNativeBinariesAndLinks(withGuiProj, realKmp, knodeExtOnly)
            expect(configurator.callBuildSpiContext(withGuiProj, knodeExtOnly).projectName).toBe(withGuiProj.name)

            // 4. addSpecDepsToConfig fallback paths via reflection
            val addSpecMethod = GenericUiMultiplatformConfigurator.Companion::class.java.getDeclaredMethod(
                "addSpecDepsToConfig",
                org.gradle.api.Project::class.java,
                String::class.java,
                List::class.java
            ).apply { isAccessible = true }
            val cfgProj = ProjectBuilder.builder().withProjectDir(File(tempDir, "cfg-proj")).build()
            val fallbackConfigs = listOf(
                "linuxMainImplementation", "nativeDesktopMainImplementation", "desktopMainImplementation",
                "systemMainImplementation", "mobileMainImplementation", "appleMainImplementation",
                "iosCommonImplementation", "ipadosMainImplementation", "jvmCommonImplementation",
                "commonMainImplementation"
            )
            fallbackConfigs.forEach { cfgProj.configurations.create(it) }
            val probePrefixes = listOf(
                "linuxCustomImplementation", "nativeDesktopCustomImplementation", "desktopCustomImplementation",
                "systemCustomImplementation", "mobileCustomImplementation", "appleCustomImplementation",
                "iosCommonCustomImplementation", "ipadosCustomImplementation", "jvmCommonCustomImplementation",
                "otherCustomImplementation"
            )
            for (p in probePrefixes) {
                addSpecMethod.invoke(GenericUiMultiplatformConfigurator.Companion, cfgProj, p, listOf("com.example:lib:1.0"))
            }
            expect(cfgProj.configurations.getByName("linuxMainImplementation").dependencies.isNotEmpty()).toBe(true)
            expect(cfgProj.configurations.getByName("commonMainImplementation").dependencies.isNotEmpty()).toBe(true)

            // 5. configureAndroidTargetIfPresent + configureHostTest (Action, Function1, NoArg) + invokeNoArg
            val compCls = GenericUiMultiplatformConfigurator.Companion::class.java
            val cfgHostTestMethod = compCls.getDeclaredMethod("configureHostTest", Any::class.java).apply { isAccessible = true }
            val extAction = Wave7FakeAndroidExtAction()
            val extFn1 = Wave7FakeAndroidExtFn1()
            val extNoArg = Wave7FakeAndroidExtNoArg()
            cfgHostTestMethod.invoke(GenericUiMultiplatformConfigurator.Companion, extAction)
            cfgHostTestMethod.invoke(GenericUiMultiplatformConfigurator.Companion, extFn1)
            cfgHostTestMethod.invoke(GenericUiMultiplatformConfigurator.Companion, extNoArg)
            expect(extAction.hostTestBuilder.includeAndroidResources && extAction.hostTestBuilder.returnDefaultValues).toBe(true)
            expect(extFn1.hostTestBuilder.includeAndroidResources && extFn1.hostTestBuilder.returnDefaultValues).toBe(true)
            expect(extNoArg.called).toBe(true)

            // 6. Curses-only configurator project + secondary desktop executable + dist task execution
            val secContrib = object : GenericUiExtensionContributor {
                override val id: String = "w7-sec-contrib"
                override val extensionModulePath: String = ":ext:w7sec"
                override fun contributeDesktop(context: ExtensionBuildContext) =
                    com.nexustools.genericui.plugin.spi.DesktopExtensionContribution(
                        secondaryExecutables = listOf(
                            SecondaryDesktopExecutableContribution(
                                binaryBaseName = "w7helper",
                                entryPointFqn = "com.w7.helperMain",
                                macosHelperBundleSuffix = "Helper",
                                legacyBinaryBaseNames = listOf("oldhelper")
                            )
                        )
                    )
            }
            GenericUiExtensionContributorRegistry.register(secContrib)
            try {
                val appProjDir = File(tempDir, "app-full").apply { mkdirs() }
                val appProj = ProjectBuilder.builder().withProjectDir(appProjDir).withName("W7App").build()
                appProj.pluginManager.apply("com.nexustools.genericui")
                val appExt = appProj.extensions.getByType(GenericUiExtension::class.java)
                appExt.application.baseName = "W7App"
                appExt.backends { all(); curses() }
                appExt.extensions.customModulePaths.add(":ext:w7sec")

                val bDir = appProj.layout.buildDirectory.asFile.get()
                // Pre-populate fake binaries and stale files for developmentWindows, productionMac, developmentLinuxGtk, developmentLinuxKde
                File(bDir, "bin/mingwX64/debugExecutable/W7App.exe").apply { parentFile?.mkdirs(); writeText("exe") }
                File(bDir, "bin/mingwX64/debugExecutable/stale.dll.a").writeText("stale")
                File(bDir, "bin/macosArm64/releaseExecutable/W7App.kexe").apply { parentFile?.mkdirs(); writeBytes(byteArrayOf(1, 2, 3, 4)) }
                File(bDir, "bin/macosArm64/releaseExecutable/w7helper.kexe").writeBytes(byteArrayOf(1, 2, 3, 4))
                File(bDir, "bin/linuxX64/gtkDebugExecutable/W7App-gtk.kexe").apply { parentFile?.mkdirs(); writeText("gtk") }
                File(bDir, "bin/linuxX64/gtkDebugExecutable/w7helper.kexe").writeText("helper")
                File(bDir, "bin/linuxX64/gtkDebugExecutable/libgenericui-kde.so").writeText("bad")
                File(bDir, "bin/linuxX64/kdeDebugExecutable/W7App-kde.kexe").apply { parentFile?.mkdirs(); writeText("kde") }
                File(bDir, "bin/linuxX64/kdeDebugExecutable/libgenericui-gtk.so").writeText("bad")

                val devWinTask = appProj.tasks.getByName("developmentWindows")
                devWinTask.actions.forEach { it.execute(devWinTask) }
                expect(File(bDir, "dist/windows/x64/development/W7App.exe").isFile).toBe(true)

                val devGtkTask = appProj.tasks.getByName("developmentLinuxGtk")
                devGtkTask.actions.forEach { it.execute(devGtkTask) }
                expect(File(bDir, "dist/linux-gtk/x64/development/w7helper").isFile).toBe(true)
                expect(File(bDir, "dist/linux-gtk/x64/development/libgenericui-kde.so").exists()).toBe(false)

                val devKdeTask = appProj.tasks.getByName("developmentLinuxKde")
                devKdeTask.actions.forEach { it.execute(devKdeTask) }
                expect(File(bDir, "dist/linux-kde/x64/development/libgenericui-gtk.so").exists()).toBe(false)

                // Run assembleMacosAppBundle in non-mac host (creates Mach-O or copies primaryExe + Helper.app)
                val prodMacTask = appProj.tasks.getByName("productionMac")
                val origOs = System.getProperty("os.name")
                try {
                    System.setProperty("os.name", "Linux")
                    prodMacTask.actions.forEach { it.execute(prodMacTask) }
                } finally {
                    System.setProperty("os.name", origOs)
                }
                expect(File(bDir, "dist/mac/production/W7App.app/Contents/MacOS/W7App").isFile).toBe(true)
                expect(File(bDir, "dist/mac/production/W7App.app/Contents/Helpers/W7App Helper.app/Contents/MacOS/w7helper").isFile).toBe(true)
            } finally {
                GenericUiExtensionContributorRegistry.unregister(secContrib)
            }

            // 7. isMachOBinary & writeMinimalMachOArm64Executable & escapePlistXml
            val machOFile = File(tempDir, "macho.bin")
            val writeMachOMethod = compCls.getDeclaredMethod("writeMinimalMachOArm64Executable", File::class.java)
                .apply { isAccessible = true }
            val isMachOMethod = compCls.getDeclaredMethod("isMachOBinary", File::class.java)
                .apply { isAccessible = true }
            val escapePlistMethod = compCls.getDeclaredMethod("escapePlistXml", String::class.java)
                .apply { isAccessible = true }
            writeMachOMethod.invoke(GenericUiMultiplatformConfigurator.Companion, machOFile)
            expect(isMachOMethod.invoke(GenericUiMultiplatformConfigurator.Companion, machOFile)).toBe(true)
            expect(isMachOMethod.invoke(GenericUiMultiplatformConfigurator.Companion, File(tempDir, "missing.bin"))).toBe(false)
            expect(escapePlistMethod.invoke(GenericUiMultiplatformConfigurator.Companion, "a&b<c>d\"e'f"))
                .toBe("a&amp;b&lt;c&gt;d&quot;e&apos;f")
        } finally {
            tempDir.deleteRecursively()
        }
    }
}
