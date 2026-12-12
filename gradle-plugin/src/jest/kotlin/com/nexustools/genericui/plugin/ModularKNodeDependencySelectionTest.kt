package com.nexustools.genericui.plugin

import com.nexustools.genericui.plugin.spi.ExtensionBuildContext
import com.nexustools.genericui.plugin.spi.GenericUiExtensionContributorRegistry
import com.nexustools.genericui.plugin.spi.ServiceWorkerExtensionContributor
import com.nexustools.genericui.plugin.spi.WebViewExtensionContributor
import com.nexustools.knode.gradle.KNodeExtensionsConfig
import com.nexustools.knode.gradle.KNodeGeneratedBootstrapTask
import com.nexustools.knode.gradle.KNodeTargetScope
import com.nexustools.knode.gradle.spi.KNodeExtensionContributorRegistry
import com.nexustools.knode.jest.dsl.JestSuite
import com.nexustools.knode.jest.dsl.JestSuiteNode
import com.nexustools.knode.jest.dsl.expect
import com.nexustools.knode.jest.dsl.jestSuite
import org.gradle.testfixtures.ProjectBuilder
import java.io.File

@JestSuite
val modularKNodeDependencySelectionSuite: JestSuiteNode = jestSuite("ModularKNodeDependencySelectionTest") {

    it("default consumer app resolves only minimal core KNode modules and binarycodecs", timeoutMs = 30_000L) {
        val tempDir = File(System.getProperty("java.io.tmpdir"), "gui-modular-core-${System.nanoTime()}").apply {
            mkdirs()
        }
        try {
            val project = ProjectBuilder.builder().withProjectDir(tempDir).build()
            val plugin = GenericUiGradlePlugin()
            val ext = GenericUiExtension().apply {
                backends.windows(true)
            }
            ext.syncKNodeConfiguration(isConsumerApp = true)

            val spiCtx = GenericUiMultiplatformConfigurator.buildGenericUiKNodeSpiContext(project, ext, ext.knode)
            GenericUiExtensionContributorRegistry.syncToKNodeRegistry()
            for (modName in KNodeExtensionContributorRegistry.collectRequiredBuiltinModules(spiCtx)) {
                ext.modules.requireModule(modName, "spi-contributor")
            }

            val resolved = ext.modules.resolveEffectiveModules().map { it.canonicalName }.toSet()
            expect(resolved).toEqual(
                setOf(
                    "fs",
                    "stream",
                    "os",
                    "dns",
                    "net",
                    "http",
                    "crypto",
                    "tls",
                    "https",
                    "zlib",
                    "fetch",
                    "tty",
                    "util",
                    "path",
                    "punycode",
                    "url"
                )
            )
            expect(ext.knode.extensions.enabledExtensionModulePaths()).toEqual(
                setOf(
                    KNodeExtensionsConfig.MODULE_BINARY_CODECS,
                    KNodeExtensionsConfig.MODULE_FETCHCACHE,
                    KNodeExtensionsConfig.MODULE_NULLLOGGER
                )
            )
            expect(ext.knode.generateBootstrap).toBe(true)
        } finally {
            tempDir.deleteRecursively()
        }
    }

    it("library module keeps generateBootstrap disabled by default while consumer enables it", timeoutMs = 30_000L) {
        val libCfg = GenericUiKNodeConfig()
        libCfg.syncGenericUiRequirements(
            includeCore = true,
            isConsumerApp = false,
            extensionsConfig = GenericUiExtensionsConfig()
        )
        expect(libCfg.generateBootstrap).toBe(false)

        val appCfg = GenericUiKNodeConfig()
        appCfg.syncGenericUiRequirements(
            includeCore = true,
            isConsumerApp = true,
            extensionsConfig = GenericUiExtensionsConfig()
        )
        expect(appCfg.generateBootstrap).toBe(true)

        val explicitFalseApp = GenericUiKNodeConfig().apply {
            generateBootstrap = false
        }
        explicitFalseApp.syncGenericUiRequirements(
            includeCore = true,
            isConsumerApp = true,
            extensionsConfig = GenericUiExtensionsConfig()
        )
        expect(explicitFalseApp.generateBootstrap).toBe(false)
    }

    it("enabling webView propagates GenericUI extension into SPI context and requires fetch plus WebView KNode modules without duplicating installers", timeoutMs = 30_000L) {
        val tempDir = File(System.getProperty("java.io.tmpdir"), "gui-modular-webview-${System.nanoTime()}").apply {
            mkdirs()
        }
        try {
            val project = ProjectBuilder.builder().withProjectDir(tempDir).build()
            project.plugins.apply("com.nexustools.genericui")
            val guiExt = project.extensions.getByType(GenericUiExtension::class.java)
            guiExt.apply {
                app {
                    id = "com.example.webviewtest"
                    name = "WebViewTest"
                }
                backends {
                    windows(true)
                }
                extensions {
                    webView()
                }
            }
            guiExt.syncKNodeConfiguration(isConsumerApp = true)

            GenericUiExtensionContributorRegistry.syncToKNodeRegistry()
            val spiCtx = GenericUiMultiplatformConfigurator.buildGenericUiKNodeSpiContext(project, guiExt, guiExt.knode)
            expect(WebViewExtensionContributor.WEBVIEW_MODULE_PATH in spiCtx.enabledExtensionModulePaths).toBe(true)

            val requiredModules = KNodeExtensionContributorRegistry.collectRequiredBuiltinModules(spiCtx).toSet()
            expect("fetch" in requiredModules).toBe(true)
            expect("http" in requiredModules).toBe(true)
            expect("https" in requiredModules).toBe(true)
            expect("crypto" in requiredModules).toBe(true)
            expect("zlib" in requiredModules).toBe(true)

            val plugin = project.plugins.getPlugin(GenericUiGradlePlugin::class.java)
            val method = GenericUiGradlePlugin::class.java.getDeclaredMethod(
                "collectBootstrapProviderInstallerCalls",
                KNodeTargetScope::class.java,
                com.nexustools.knode.gradle.KNodeExtension::class.java,
                com.nexustools.knode.gradle.spi.KNodeExtensionBuildContext::class.java
            ).apply { isAccessible = true }
            @Suppress("UNCHECKED_CAST")
            val calls = method.invoke(plugin, KNodeTargetScope.WINDOWS, guiExt.knode, spiCtx) as List<String>

            expect(calls.none { it.contains("WebViewExtension") || it.contains("SvgWebViewExtension") }).toBe(true)
            val guiCalls = GenericUiExtensionContributorRegistry.collectProviderInstallerCalls(
                backendScope = GenericUiVariantScope.WINDOWS,
                context = ExtensionBuildContext(
                    projectRootDir = tempDir,
                    projectName = "webviewtest",
                    appId = "com.example.webviewtest",
                    appName = "WebViewTest",
                    appVersion = "1.0.0",
                    baseName = "webviewtest",
                    generatedPackageName = "com.example.webviewtest.generated",
                    enabledExtensionModulePaths = spiCtx.enabledExtensionModulePaths,
                    extensionOptions = guiExt.extensions.extensionOptions
                )
            )
            expect(guiCalls.any { it.contains("webview.desktop.workerBinaryBaseName") }).toBe(true)

            for (modName in requiredModules) {
                guiExt.modules.requireModule(modName, "spi-contributor")
            }
            val renderedBootstrap = KNodeGeneratedBootstrapTask.renderBootstrapSource(
                targetScope = KNodeTargetScope.WINDOWS,
                generatedPackageName = "com.example.webviewtest.generated",
                lazyLoadModules = false,
                effectiveModules = guiExt.modules.resolveEffectiveModules(),
                extensionInstallerCalls = calls
            )
            expect(renderedBootstrap.contains("KNodeFetchModuleProvider")).toBe(true)
            expect(renderedBootstrap.contains("KNodeCryptoModuleProvider")).toBe(true)
        } finally {
            tempDir.deleteRecursively()
        }
    }

    it("enabling serviceWorker or webrtc requires only their exact KNode builtin modules", timeoutMs = 30_000L) {
        val tempDir = File(System.getProperty("java.io.tmpdir"), "gui-modular-sw-${System.nanoTime()}").apply {
            mkdirs()
        }
        try {
            val project = ProjectBuilder.builder().withProjectDir(tempDir).build()
            val swExt = GenericUiExtension().apply {
                backends.windows(true)
                extensions.serviceWorker()
            }
            swExt.syncKNodeConfiguration(isConsumerApp = true)
            GenericUiExtensionContributorRegistry.syncToKNodeRegistry()
            val swCtx = GenericUiMultiplatformConfigurator.buildGenericUiKNodeSpiContext(project, swExt, swExt.knode)
            for (modName in KNodeExtensionContributorRegistry.collectRequiredBuiltinModules(swCtx)) {
                swExt.modules.requireModule(modName, "spi-contributor")
            }
            val swModules = swExt.modules.resolveEffectiveModules().map { it.canonicalName }.toSet()
            expect(swModules).toEqual(
                setOf(
                    "fs",
                    "stream",
                    "os",
                    "dns",
                    "net",
                    "http",
                    "crypto",
                    "tls",
                    "https",
                    "zlib",
                    "fetch",
                    "tty",
                    "util",
                    "path",
                    "punycode",
                    "url"
                )
            )
            expect(ServiceWorkerExtensionContributor.requiredBuiltinModules(swCtx)).toEqual(listOf("fs", "path", "os"))

            val rtcExt = GenericUiExtension().apply {
                backends.windows(true)
                knode.extensions.webrtc()
            }
            rtcExt.syncKNodeConfiguration(isConsumerApp = true)
            val rtcCtx = GenericUiMultiplatformConfigurator.buildGenericUiKNodeSpiContext(project, rtcExt, rtcExt.knode)
            expect(KNodeExtensionsConfig.MODULE_WEBRTC in rtcCtx.enabledExtensionModulePaths).toBe(true)
            val rtcModules = KNodeExtensionContributorRegistry.collectRequiredBuiltinModules(rtcCtx)
            expect(rtcModules).toEqual(
                listOf("dgram", "tls", "crypto", "tty", "util", "fetch", "fs", "path", "url", "stream")
            )
        } finally {
            tempDir.deleteRecursively()
        }
    }
}
