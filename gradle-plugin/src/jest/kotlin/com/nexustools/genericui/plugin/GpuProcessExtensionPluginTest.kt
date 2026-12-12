package com.nexustools.genericui.plugin

import com.nexustools.genericui.plugin.spi.ExtensionBuildContext
import com.nexustools.genericui.plugin.spi.GpuProcessExtensionContributor
import com.nexustools.genericui.plugin.spi.WebViewExtensionContributor
import com.nexustools.knode.gradle.spi.KNodeExtensionBuildContext
import com.nexustools.knode.jest.dsl.JestSuite
import com.nexustools.knode.jest.dsl.JestSuiteNode
import com.nexustools.knode.jest.dsl.jestSuite
import java.nio.file.Files

@JestSuite
val gpuProcessExtensionPluginSuite: JestSuiteNode = jestSuite("GpuProcessExtensionPluginTest") {

    it("GenericUiGpuProcessExtensionSpec defaults and exports normalized options map", timeoutMs = 30_000L) {
        val defaults = GenericUiGpuProcessExtensionSpec()
        expect(defaults.enabled).toBe(false)
        expect(defaults.preferHardwareVulkan).toBe(true)
        expect(defaults.allowAngleFallback).toBe(true)
        expect(defaults.allowSoftwareFallback).toBe(true)
        expect(defaults.swingSubprocessMode).toBe(true)
        expect(defaults.maxCrashRestarts).toEqual(3)
        expect(defaults.watchdogTimeoutMs).toEqual(5_000L)
        expect(defaults.enableGpuTelemetry).toBe(true)

        val customized = GenericUiGpuProcessExtensionSpec().apply {
            enabled = true
            preferHardwareVulkan = false
            allowAngleFallback = true
            allowSoftwareFallback = false
            swingSubprocessMode = false
            maxCrashRestarts = 5
            watchdogTimeoutMs = 8_000L
            enableGpuTelemetry = false
        }
        val opts = customized.toOptionsMap()
        expect(opts[GenericUiGpuProcessExtensionSpec.OPTION_ENABLED]).toEqual("true")
        expect(opts[GenericUiGpuProcessExtensionSpec.OPTION_PREFER_HARDWARE_VULKAN]).toEqual("false")
        expect(opts[GenericUiGpuProcessExtensionSpec.OPTION_ALLOW_ANGLE_FALLBACK]).toEqual("true")
        expect(opts[GenericUiGpuProcessExtensionSpec.OPTION_ALLOW_SOFTWARE_FALLBACK]).toEqual("false")
        expect(opts[GenericUiGpuProcessExtensionSpec.OPTION_SWING_SUBPROCESS_MODE]).toEqual("false")
        expect(opts[GenericUiGpuProcessExtensionSpec.OPTION_MAX_CRASH_RESTARTS]).toEqual("5")
        expect(opts[GenericUiGpuProcessExtensionSpec.OPTION_WATCHDOG_TIMEOUT_MS]).toEqual("8000")
        expect(opts[GenericUiGpuProcessExtensionSpec.OPTION_ENABLE_GPU_TELEMETRY]).toEqual("false")
    }

    it("GpuProcessExtensionContributor resolves -gpu binary name and contributes native + swing artifacts", timeoutMs = 30_000L) {
        expect(GpuProcessExtensionContributor.resolveGpuBinaryBaseName("browser")).toEqual("browser-gpu")
        expect(GpuProcessExtensionContributor.resolveGpuBinaryBaseName("  ")).toEqual("app-gpu")

        val tempDir = Files.createTempDirectory("genericui-gpuprocess-contrib-").toFile()
        try {
            val spec = GenericUiGpuProcessExtensionSpec().apply {
                enabled = true
                maxCrashRestarts = 4
                watchdogTimeoutMs = 6_500L
            }
            val knodeCtx = KNodeExtensionBuildContext(
                projectRootDir = tempDir,
                projectName = "browser",
                appId = "com.example.browserapp",
                appName = "Browser",
                appVersion = "1.0.0",
                baseName = "browser",
                generatedPackageName = "com.example.browserapp.generated",
                enabledExtensionModulePaths = setOf(GpuProcessExtensionContributor.GPU_PROCESS_MODULE_PATH),
                extensionOptions = spec.toOptionsMap()
            )
            val requiredModules = GpuProcessExtensionContributor.requiredBuiltinModules(knodeCtx)
            expect("fs" in requiredModules).toBe(true)
            expect("path" in requiredModules).toBe(true)
            expect("os" in requiredModules).toBe(true)
            expect("child_process" in requiredModules).toBe(true)

            val buildCtx = ExtensionBuildContext(
                projectRootDir = tempDir,
                projectName = "browser",
                appId = "com.example.browserapp",
                appName = "Browser",
                appVersion = "1.0.0",
                baseName = "browser",
                generatedPackageName = "com.example.browserapp.generated",
                enabledExtensionModulePaths = setOf(GpuProcessExtensionContributor.GPU_PROCESS_MODULE_PATH),
                extensionOptions = spec.toOptionsMap()
            )

            val contrib = GpuProcessExtensionContributor.contributeDesktop(buildCtx)
            expect(contrib).toBeNotNull()
            if (contrib == null) throw AssertionError("Expected non-null DesktopExtensionContribution")

            val secExe = contrib.secondaryExecutables.single()
            expect(secExe.binaryBaseName).toEqual("browser-gpu")
            expect(secExe.entryPointFqn).toEqual("com.example.browserapp.generated.mainGpuProcess")
            expect(secExe.windowsSubsystem).toEqual("windows")
            expect(secExe.windowsExtraLibs).toEqual(listOf("d3d11", "dxgi", "ole32"))
            expect(secExe.macosExtraLinkerOpts).toEqual(
                listOf(
                    "-Wl,-rpath,@executable_path/../../../../Frameworks",
                    "-framework", "IOSurface",
                    "-framework", "Metal",
                    "-framework", "CoreFoundation"
                )
            )
            expect(secExe.linuxExtraLinkerOpts).toEqual(listOf("-ldl", "-lrt", "-lpthread"))
            expect(secExe.macosHelperBundleSuffix).toEqual("GPU")
            expect(secExe.macosHelperBundleIdSuffix).toEqual("gpu")
            expect(secExe.macosHelperLsUiElement).toBe(true)

            val sourceNames = contrib.generatedSources.map { it.relativeFilePath.substringAfterLast('/') }.toSet()
            expect("GeneratedWindowsGpuProcessMain.kt" in sourceNames).toBe(true)
            expect("GeneratedMacosGpuProcessMain.kt" in sourceNames).toBe(true)
            expect("GeneratedGtkGpuProcessMain.kt" in sourceNames).toBe(true)
            expect("GeneratedKdeGpuProcessMain.kt" in sourceNames).toBe(true)
            expect("GeneratedSwingGpuProcessMain.kt" in sourceNames).toBe(true)

            val swingSrc = contrib.generatedSources.first { it.relativeFilePath.endsWith("GeneratedSwingGpuProcessMain.kt") }.sourceCode
            expect(swingSrc.contains("object GeneratedSwingGpuProcessMain")).toBe(true)
            expect(swingSrc.contains("@JvmStatic")).toBe(true)
            expect(swingSrc.contains("GpuProcessMain.main(args)")).toBe(true)

            val winSrc = contrib.generatedSources.first { it.relativeFilePath.endsWith("GeneratedWindowsGpuProcessMain.kt") }.sourceCode
            expect(winSrc.contains("fun mainGpuProcess(args: Array<String>)")).toBe(true)
            expect(winSrc.contains("GpuProcessMain.main(args)")).toBe(true)

            val winCalls = GpuProcessExtensionContributor.providerInstallerCalls(GenericUiVariantScope.WINDOWS, buildCtx)
            expect(winCalls.any { it.contains("IpcExtension.registerProviders()") }).toBe(true)
            expect(winCalls.any { it.contains("gpuprocess.desktop.binaryBaseName") && it.contains("browser-gpu") }).toBe(true)
            expect(winCalls.any { it.contains("GpuProcessExtension.install(") && it.contains("maxCrashRestarts = 4") }).toBe(true)

            val swingCalls = GpuProcessExtensionContributor.providerInstallerCalls(GenericUiVariantScope.SWING, buildCtx)
            expect(swingCalls.any { it.contains("gpuprocess.swing.mainClass") && it.contains("GeneratedSwingGpuProcessMain") }).toBe(true)

            expect(GpuProcessExtensionContributor.providerInstallerCalls(GenericUiVariantScope.WEB, buildCtx).isEmpty()).toBe(true)
            expect(GpuProcessExtensionContributor.providerInstallerCalls(GenericUiVariantScope.IOS, buildCtx).isEmpty()).toBe(true)
        } finally {
            tempDir.deleteRecursively()
        }
    }

    it("WebViewExtensionContributor uses -wv binary name and includes legacy -webview cleanup entry", timeoutMs = 30_000L) {
        expect(WebViewExtensionContributor.resolveWorkerBinaryBaseName("browser")).toEqual("browser-wv")
        expect(WebViewExtensionContributor.resolveWorkerBinaryBaseName(" ")).toEqual("app-wv")

        val tempDir = Files.createTempDirectory("genericui-wv-rename-").toFile()
        try {
            val buildCtx = ExtensionBuildContext(
                projectRootDir = tempDir,
                projectName = "browser",
                appId = "com.example.browserapp",
                appName = "Browser",
                appVersion = "1.0.0",
                baseName = "browser",
                generatedPackageName = "com.example.browserapp.generated",
                enabledExtensionModulePaths = setOf(WebViewExtensionContributor.WEBVIEW_MODULE_PATH)
            )
            val contrib = WebViewExtensionContributor.contributeDesktop(buildCtx)
            expect(contrib).toBeNotNull()
            if (contrib == null) throw AssertionError("Expected non-null WebView DesktopExtensionContribution")

            val secExe = contrib.secondaryExecutables.single()
            expect(secExe.binaryBaseName).toEqual("browser-wv")
            expect(secExe.entryPointFqn).toEqual("com.example.browserapp.generated.mainWebViewWorker")
            expect("browser-webview" in secExe.legacyBinaryBaseNames).toBe(true)
            expect("genericui-webview-process" in secExe.legacyBinaryBaseNames).toBe(true)

            val winCalls = WebViewExtensionContributor.providerInstallerCalls(GenericUiVariantScope.WINDOWS, buildCtx)
            expect(winCalls.any { it.contains("webview.desktop.workerBinaryBaseName") && it.contains("browser-wv") }).toBe(true)
        } finally {
            tempDir.deleteRecursively()
        }
    }
}
