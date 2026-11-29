package com.nexustools.genericui.plugin

import com.nexustools.genericui.plugin.spi.DaemonGuiExtensionContributor
import com.nexustools.genericui.plugin.spi.ExtensionBuildContext
import com.nexustools.genericui.plugin.spi.ServiceWorkerExtensionContributor
import com.nexustools.knode.gradle.spi.KNodeExtensionBuildContext
import com.nexustools.knode.jest.dsl.JestSuite
import com.nexustools.knode.jest.dsl.JestSuiteNode
import com.nexustools.knode.jest.dsl.jestSuite
import org.gradle.testfixtures.ProjectBuilder
import java.io.File
import java.nio.file.Files

@JestSuite
val daemonGuiExtensionPluginSuite: JestSuiteNode = jestSuite("DaemonGuiExtensionPluginTest") {

    it("GenericUiDaemonGuiExtensionSpec exports normalized daemonGui and delegated serviceWorker options") {
        val spec = GenericUiDaemonGuiExtensionSpec().apply {
            enabled = true
            daemonBinaryProject = ":episode-daemon"
            daemonExecutableName = "episode-daemon"
            daemonId = "episode-daemon"
            daemonDisplayName = "Episode Caster Daemon"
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
        expect(options[DaemonGuiExtensionContributor.OPTION_CO_BUNDLE_DAEMON]).toBe("true")
        expect(options[DaemonGuiExtensionContributor.OPTION_AUTO_START_ON_LOGIN]).toBe("true")
        expect(options[DaemonGuiExtensionContributor.OPTION_IPC_ENDPOINT_NAME]).toBe("episode-caster-ipc")
        expect(options[DaemonGuiExtensionContributor.OPTION_ENABLE_REMOTE_BRIDGE]).toBe("true")
        expect(options[DaemonGuiExtensionContributor.OPTION_ENABLE_CURSES_ATTACH]).toBe("true")
        expect(options[ServiceWorkerExtensionContributor.OPTION_AUTOSTART]).toBe("true")
        expect(options[ServiceWorkerExtensionContributor.OPTION_TRAY_ICON]).toBe("drawable/tray_daemon.svg")
        expect(options[ServiceWorkerExtensionContributor.OPTION_OPEN_WINDOW_ON_LAUNCH]).toBe("false")
    }

    it("DaemonGuiExtensionContributor requires local IPC/child_process modules and emits non-mobile installers") {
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
            expect(DaemonGuiExtensionContributor.contributeAppleMobile(buildContext)).toBeNull()

            val desktopContribution = DaemonGuiExtensionContributor.contributeDesktop(buildContext)
            expect(desktopContribution).toBeNotNull()
        } finally {
            tempDir.deleteRecursively()
        }
    }

    it("DaemonGuiCoBundleTask stages daemon binary and metadata into dist and output directories") {
        val tempDir = Files.createTempDirectory("daemongui-cobundle-").toFile()
        try {
            val sourceBinDir = File(tempDir, "daemon-build").apply { mkdirs() }
            val fakeBinary = File(sourceBinDir, "episode-daemon.exe").apply {
                writeText("fake-pe-binary")
            }
            val distDir = File(tempDir, "dist/windows/x64/production").apply { mkdirs() }
            val outputDir = File(tempDir, "generated/daemonguiBundle")

            val project = ProjectBuilder.builder().withProjectDir(tempDir).withName("gui-app").build()
            val task = project.tasks.register("stageDaemonGuiBundle", DaemonGuiCoBundleTask::class.java) {
                daemonBinaryProject.set(":episode-daemon")
                daemonExecutableName.set("episode-daemon")
                daemonId.set("episode-daemon")
                daemonDisplayName.set("Episode Daemon")
                coBundleDaemon.set(true)
                autoStartOnLogin.set(true)
                ipcEndpointName.set("episode-ipc")
                enableRemoteBridge.set(true)
                enableCursesAttach.set(true)
                sourceBinaryFiles.from(fakeBinary)
                desktopDistDirectories.from(distDir)
                outputDirectory.set(outputDir)
            }.get()

            task.stageDaemonBundle()

            val stagedBin = File(outputDir, "bin/episode-daemon.exe")
            val distBin = File(distDir, "episode-daemon.exe")
            val propsFile = File(outputDir, "daemongui-bundle.properties")
            val autostartJson = File(distDir, "daemongui-autostart.json")

            expect(stagedBin.isFile).toBe(true)
            expect(distBin.isFile).toBe(true)
            expect(propsFile.isFile).toBe(true)
            expect(autostartJson.isFile).toBe(true)
            expect(propsFile.readText().contains("daemon.ipcEndpointName=episode-ipc")).toBe(true)
            expect(autostartJson.readText().contains("\"autoStartOnLogin\": true")).toBe(true)
        } finally {
            tempDir.deleteRecursively()
        }
    }
}
