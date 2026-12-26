package com.nexustools.genericui.plugin

import com.nexustools.genericui.plugin.spi.DaemonGuiExtensionContributor
import com.nexustools.genericui.plugin.spi.ExtensionBuildContext
import com.nexustools.genericui.plugin.spi.GenericUiExtensionContributorRegistry
import com.nexustools.genericui.plugin.spi.RemoteExtensionContributor
import com.nexustools.genericui.plugin.spi.ServiceWorkerExtensionContributor
import com.nexustools.knode.gradle.KNodeExtensionsConfig
import com.nexustools.knode.gradle.spi.KNodeExtensionBuildContext
import com.nexustools.knode.gradle.spi.KNodeExtensionContributorRegistry
import com.nexustools.knode.jest.dsl.JestSuite
import com.nexustools.knode.jest.dsl.JestSuiteNode
import com.nexustools.knode.jest.dsl.jestSuite
import org.gradle.testfixtures.ProjectBuilder
import java.io.File
import java.nio.file.Files

@JestSuite
val daemonGuiExtensionPluginSuite: JestSuiteNode = jestSuite("DaemonGuiExtensionPluginTest") {

    it("GenericUiDaemonGuiExtensionSpec exports normalized daemonGui and delegated serviceWorker options", timeoutMs = 30_000L) {
            val spec = GenericUiDaemonGuiExtensionSpec().apply {
                enabled = true
                daemonProjectPath = ":episode-daemon"
                executableName = "episode-daemon"
                daemonId = "episode-daemon"
                daemonDisplayName = "Episode Caster Daemon"
                daemonJvmMainClass = "com.example.daemon.MainKt"
                daemonAssets("../assets/milkdrop", "assets/milkdrop")
                coBundleDaemon = true
                autoStartOnLogin = true
                ipcEndpointName = "episode-caster-ipc"
                enableRemoteBridge = true
                enableCursesAttach = true
                trayIcon = "drawable/tray_daemon.svg"
                openWindowOnLaunch = false
            }

            val options = spec.toOptionsMap()
            expect(options[DaemonGuiExtensionContributor.OPTION_ENABLED]).toBe("true")
            expect(options[DaemonGuiExtensionContributor.OPTION_DAEMON_BINARY_PROJECT]).toBe(":episode-daemon")
            expect(options[DaemonGuiExtensionContributor.OPTION_DAEMON_EXECUTABLE_NAME]).toBe("episode-daemon")
            expect(options[DaemonGuiExtensionContributor.OPTION_DAEMON_ID]).toBe("episode-daemon")
            expect(options[DaemonGuiExtensionContributor.OPTION_DAEMON_DISPLAY_NAME]).toBe("Episode Caster Daemon")
            expect(options[DaemonGuiExtensionContributor.OPTION_DAEMON_JVM_MAIN_CLASS]).toBe("com.example.daemon.MainKt")
            expect(options[DaemonGuiExtensionContributor.OPTION_DAEMON_ASSETS]).toBe("../assets/milkdrop=>assets/milkdrop")
        expect(options[DaemonGuiExtensionContributor.OPTION_CO_BUNDLE_DAEMON]).toBe("true")
        expect(options[DaemonGuiExtensionContributor.OPTION_AUTO_START_ON_LOGIN]).toBe("true")
        expect(options[DaemonGuiExtensionContributor.OPTION_IPC_ENDPOINT_NAME]).toBe("episode-caster-ipc")
        expect(options[DaemonGuiExtensionContributor.OPTION_ENABLE_REMOTE_BRIDGE]).toBe("true")
        expect(options[DaemonGuiExtensionContributor.OPTION_ENABLE_CURSES_ATTACH]).toBe("true")
        expect(options[ServiceWorkerExtensionContributor.OPTION_AUTOSTART]).toBe("true")
        expect(options[ServiceWorkerExtensionContributor.OPTION_TRAY_ICON]).toBe("drawable/tray_daemon.svg")
        expect(options[ServiceWorkerExtensionContributor.OPTION_OPEN_WINDOW_ON_LAUNCH]).toBe("false")
    }

    it("DaemonGuiExtensionContributor requires local IPC/child_process modules and emits non-mobile installers", timeoutMs = 30_000L) {
        val tempDir = Files.createTempDirectory("daemongui-contrib-").toFile()
        try {
            val spec = GenericUiDaemonGuiExtensionSpec().apply {
                enabled = true
                daemonId = "media-daemon"
                daemonDisplayName = "Media Daemon"
                daemonExecutableName = "mediad"
                ipcEndpointName = "mediad-ipc"
                autoStartOnLogin = true
                enableRemoteBridge = true
                enableCursesAttach = true
            }
            val options = spec.toOptionsMap()

            val knodeContext = KNodeExtensionBuildContext(
                projectRootDir = tempDir,
                projectName = "media-gui",
                appId = "com.example.mediagui",
                appName = "Media GUI",
                appVersion = "1.0.0",
                baseName = "mediagui",
                generatedPackageName = "com.example.mediagui.gen",
                enabledExtensionModulePaths = setOf(DaemonGuiExtensionContributor.DAEMON_GUI_MODULE_PATH),
                extensionOptions = options
            )

            expect(DaemonGuiExtensionContributor.requiredKNodeExtensions).toEqual(listOf("daemon", "nulllogger"))

            val disabledKNodeContext = KNodeExtensionBuildContext(
                projectRootDir = tempDir,
                projectName = "media-gui",
                appId = "com.example.mediagui",
                appName = "Media GUI",
                appVersion = "1.0.0",
                baseName = "mediagui",
                generatedPackageName = "com.example.mediagui.gen",
                enabledExtensionModulePaths = emptySet(),
                extensionOptions = options
            )
            expect(DaemonGuiExtensionContributor.requiredBuiltinModules(disabledKNodeContext).isEmpty()).toBe(true)

            val requiredModules = DaemonGuiExtensionContributor.requiredBuiltinModules(knodeContext)
            expect("fs" in requiredModules).toBe(true)
            expect("path" in requiredModules).toBe(true)
            expect("os" in requiredModules).toBe(true)
            expect("child_process" in requiredModules).toBe(true)

            val buildContext = ExtensionBuildContext(
                projectRootDir = tempDir,
                projectName = "media-gui",
                appId = "com.example.mediagui",
                appName = "Media GUI",
                appVersion = "1.0.0",
                baseName = "mediagui",
                generatedPackageName = "com.example.mediagui.gen",
                enabledExtensionModulePaths = setOf(DaemonGuiExtensionContributor.DAEMON_GUI_MODULE_PATH),
                extensionOptions = options
            )

            val desktopCalls = DaemonGuiExtensionContributor.providerInstallerCalls(
                GenericUiVariantScope.WINDOWS,
                buildContext
            )
            expect(desktopCalls.any { it.contains("DaemonGuiExtension.install(") && it.contains("media-daemon") }).toBe(true)
            expect(desktopCalls.any { it.contains("enableRemoteBridge = true") }).toBe(true)

            val iosCalls = DaemonGuiExtensionContributor.providerInstallerCalls(
                GenericUiVariantScope.IOS,
                buildContext
            )
            expect(iosCalls.any { it.contains("DaemonGuiExtension.install(") }).toBe(false)
            val ipadosCalls = DaemonGuiExtensionContributor.providerInstallerCalls(
                GenericUiVariantScope.IPADOS,
                buildContext
            )
            expect(ipadosCalls.any { it.contains("DaemonGuiExtension.install(") }).toBe(false)
            expect(DaemonGuiExtensionContributor.contributeAppleMobile(buildContext)).toBeNull()

            val desktopContribution = DaemonGuiExtensionContributor.contributeDesktop(buildContext)
            expect(desktopContribution).toBeNotNull()
        } finally {
            tempDir.deleteRecursively()
        }
    }

    it("GenericUiNativeBundleTask daemongui bundle stages daemon binary and metadata into dist and output directories", timeoutMs = 30_000L) {
        val tempDir = Files.createTempDirectory("daemongui-cobundle-").toFile()
        try {
            val sourceBinDir = File(tempDir, "daemon-build").apply { mkdirs() }
            val fakeBinary = File(sourceBinDir, "episode-daemon.exe").apply {
                writeText("fake-pe-binary")
            }
            val distDir = File(tempDir, "dist/windows/x64/production").apply { mkdirs() }
            val outputDir = File(tempDir, "generated/daemonguiBundle")

            val project = ProjectBuilder.builder().withProjectDir(tempDir).withName("gui-app").build()
            val task = project.tasks.register("stageDaemonGuiBundle", GenericUiNativeBundleTask::class.java) {
                bundleId.set("daemongui")
                bundleKind.set("daemongui")
                bundleEnabled.set(true)
                options.set(
                    mapOf(
                        GenericUiNativeBundleTask.OPT_DAEMON_BINARY_PROJECT to ":episode-daemon",
                        GenericUiNativeBundleTask.OPT_DAEMON_EXECUTABLE_NAME to "episode-daemon",
                        GenericUiNativeBundleTask.OPT_DAEMON_ID to "episode-daemon",
                        GenericUiNativeBundleTask.OPT_DAEMON_DISPLAY_NAME to "Episode Daemon",
                        GenericUiNativeBundleTask.OPT_CO_BUNDLE_DAEMON to "true",
                        GenericUiNativeBundleTask.OPT_AUTOSTART to "true",
                        GenericUiNativeBundleTask.OPT_DAEMON_IPC_ENDPOINT to "episode-ipc",
                        GenericUiNativeBundleTask.OPT_ENABLE_REMOTE_BRIDGE to "true",
                        GenericUiNativeBundleTask.OPT_ENABLE_CURSES_ATTACH to "true"
                    )
                )
                sourceFiles.from(fakeBinary)
                distDirectories.from(distDir)
                outputDirectory.set(outputDir)
            }.get()

            task.stageNativeBundle()

            val stagedBin = File(outputDir, "bin/episode-daemon.exe")
            val distBin = File(distDir, "episode-daemon.exe")
            val propsFile = File(outputDir, "daemongui-bundle.properties")
            val distPropsFile = File(distDir, "daemongui-bundle.properties")
            val autostartJson = File(distDir, "daemongui-autostart.json")

            expect(stagedBin.exists()).toBe(false)
            expect(distBin.isFile).toBe(true)
            expect(propsFile.isFile).toBe(true)
            expect(distPropsFile.isFile).toBe(true)
            expect(autostartJson.isFile).toBe(true)
            expect(propsFile.readText().contains("daemon.ipcEndpointName=episode-ipc")).toBe(true)
            expect(propsFile.readText().contains("daemon.launchKind=native")).toBe(true)
            expect(propsFile.readText().contains("daemon.executableRelativePath=episode-daemon")).toBe(true)
            expect(autostartJson.readText().contains("\"autoStartOnLogin\": true")).toBe(true)
        } finally {
            tempDir.deleteRecursively()
        }
    }

    it("Generated desktop and Android ServiceWorker entrypoints install DaemonGuiExtension, RemoteExtension, and theme config", timeoutMs = 60_000L) {
        val tempDir = Files.createTempDirectory("daemongui-sw-installers-").toFile()
        try {
            val srcDir = File(tempDir, "src/commonMain/kotlin/com/example/cast").apply { mkdirs() }
            File(srcDir, "MainFrag.kt").writeText(
                """
                package com.example.cast
                import com.nexustools.genericui.component.fragment.Fragment
                import com.nexustools.genericui.component.fragment.MainAppFragment
                @MainAppFragment
                class MainFrag : Fragment()
                """.trimIndent()
            )
            File(srcDir, "CastWorker.kt").writeText(
                """
                package com.example.cast
                import com.nexustools.genericui.ext.daemongui.DaemonGuiServiceWorker
                import com.nexustools.genericui.ext.serviceworker.MainServiceWorker
                @MainServiceWorker
                class CastWorker : DaemonGuiServiceWorker()
                """.trimIndent()
            )

            val ext = GenericUiExtension().apply {
                app.id = "com.example.cast"
                app.name = "Episode Caster"
                app.version = "1.0.0"
                app.packageName = "com.example.cast"
                application.baseName = "episode-caster"
                backends.windowsEnabled = true
                backends.macosEnabled = true
                backends.gtkEnabled = true
                backends.kdeEnabled = true
                backends.swingConfig.enabled = true
                backends.androidEnabled = true
                extensions.remote(true)
                extensions.daemonGui {
                    daemonId = "caster-daemon"
                    daemonDisplayName = "Episode Caster Daemon"
                    daemonExecutableName = "caster-daemon"
                    ipcEndpointName = "caster-daemon-ipc"
                }
            }

            val launcherOut = File(tempDir, "build/launchers")
            GenericUiGenerateLaunchersTask.generateForProject(
                projectDir = tempDir,
                outputRootDir = launcherOut,
                extension = ext
            )

            for ((scopeDir, capName) in listOf(
                "windows" to "Windows",
                "macos" to "Macos",
                "gtk" to "Gtk",
                "kde" to "Kde",
                "swing" to "Swing"
            )) {
                val workerMain = File(
                    launcherOut,
                    "$scopeDir/kotlin/com/example/cast/generated/Generated${capName}ServiceWorkerMain.kt"
                ).readText(Charsets.UTF_8)

                expect(workerMain.contains("com.nexustools.genericui.ext.daemongui.DaemonGuiExtension.install(")).toBe(true)
                expect(workerMain.contains("com.nexustools.genericui.ext.daemongui.DaemonGuiOptions(")).toBe(true)
                expect(workerMain.contains("daemonId = \"caster-daemon\"")).toBe(true)
                expect(workerMain.contains("daemonDisplayName = \"Episode Caster Daemon\"")).toBe(true)
                expect(workerMain.contains("daemonExecutableName = \"caster-daemon\"")).toBe(true)
                expect(workerMain.contains("ipcEndpointName = \"caster-daemon-ipc\"")).toBe(true)
                expect(workerMain.contains("com.nexustools.genericui.ext.remote.RemoteExtension.install()")).toBe(true)
                expect(workerMain.contains("com.nexustools.genericui.core.GenericUI.defaultThemeConfig = " +
                    "com.example.cast.generated.Generated${capName}AppDescriptor.create().themeConfig")).toBe(true)

                val appDescriptor = File(
                    launcherOut,
                    "$scopeDir/kotlin/com/example/cast/generated/Generated${capName}AppDescriptor.kt"
                ).readText(Charsets.UTF_8)
                val installToken = "com.nexustools.genericui.ext.daemongui.DaemonGuiExtension.install("
                expect(appDescriptor.contains(installToken)).toBe(true)
                expect(appDescriptor.split(installToken).size - 1).toEqual(1)
            }

            // Also verify Android service contributor emits DaemonGuiExtension and RemoteExtension installers
            val extOptions = GenericUiGradlePlugin.buildPluginExtensionOptionsStatic(ext)
            val scanSpecs = com.nexustools.genericui.plugin.spi.GenericUiExtensionContributorRegistry
                .allAnnotationScanSpecs(ext.extensions.enabledExtensionModulePaths().toSet(), tempDir)
            val discoveredFrags = GenericUiFragmentScanner.scanProject(tempDir)
            val discoveredSyms = GenericUiFragmentScanner.scanProjectSymbols(tempDir, scanSpecs)
            val androidCtx = ExtensionBuildContext(
                projectRootDir = tempDir,
                projectName = "cast",
                appId = ext.app.id,
                appName = ext.app.name,
                appVersion = ext.app.version,
                baseName = ext.application.baseName,
                generatedPackageName = "com.example.cast.generated",
                enabledExtensionModulePaths = ext.extensions.enabledExtensionModulePaths().toSet(),
                discoveredFragments = discoveredFrags,
                discoveredSymbols = discoveredSyms,
                extensionOptions = extOptions
            )
            expect(RemoteExtensionContributor.REMOTE_MODULE_PATH in androidCtx.enabledExtensionModulePaths).toBe(true)
            val androidContrib = DaemonGuiExtensionContributor.contributeAndroid(androidCtx, null)
            expect(androidContrib).toBeNotNull()
            val androidServiceSrc = androidContrib!!.generatedSources
                .first { it.relativeFilePath.endsWith("GeneratedAndroidServiceWorkerService.kt") }
                .sourceCode
            expect(androidServiceSrc.contains("DaemonGuiExtension.install(")).toBe(true)
            expect(androidServiceSrc.contains("daemonId = \"caster-daemon\"")).toBe(true)
            expect(androidServiceSrc.contains("RemoteExtension.install()")).toBe(true)
        } finally {
            tempDir.deleteRecursively()
        }
    }

    it("daemonGui() requires both daemon and nulllogger KNode extensions plus transitive tty/util/fs/path/os/child_process modules", timeoutMs = 30_000L) {
        val tempDir = Files.createTempDirectory("daemongui-knode-deps-").toFile()
        try {
            val project = ProjectBuilder.builder().withProjectDir(tempDir).build()
            val ext = GenericUiExtension().apply {
                includeCommon = false
                backends.windows(true)
                extensions.daemonGui()
            }
            ext.syncKNodeConfiguration(isConsumerApp = true)

            val enabledKNodeExts = ext.knode.extensions.enabledExtensionModulePaths()
            expect(KNodeExtensionsConfig.MODULE_DAEMON in enabledKNodeExts).toBe(true)
            expect(KNodeExtensionsConfig.MODULE_NULLLOGGER in enabledKNodeExts).toBe(true)
            expect("genericui:daemongui" in ext.knode.extensions.requiredBy(KNodeExtensionsConfig.MODULE_DAEMON)).toBe(true)
            expect("genericui:daemongui" in ext.knode.extensions.requiredBy(KNodeExtensionsConfig.MODULE_NULLLOGGER)).toBe(true)

            GenericUiExtensionContributorRegistry.syncToKNodeRegistry()
            val spiCtx = GenericUiMultiplatformConfigurator.buildGenericUiKNodeSpiContext(project, ext, ext.knode)
            val spiBuiltinModules = KNodeExtensionContributorRegistry.collectRequiredBuiltinModules(spiCtx)
            for (modName in spiBuiltinModules) {
                ext.modules.requireModule(modName, "spi-contributor")
            }

            val resolvedModules = ext.modules.resolveEffectiveModules().map { it.canonicalName }.toSet()
            for (requiredModule in listOf("tty", "util", "fs", "path", "os", "child_process")) {
                expect(requiredModule in spiBuiltinModules).toBe(true)
                expect(requiredModule in resolvedModules).toBe(true)
            }
        } finally {
            tempDir.deleteRecursively()
        }
    }
}
