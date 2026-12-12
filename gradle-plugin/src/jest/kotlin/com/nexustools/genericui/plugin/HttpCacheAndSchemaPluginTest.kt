package com.nexustools.genericui.plugin

import com.nexustools.genericui.plugin.spi.ExtensionBuildContext
import com.nexustools.genericui.plugin.spi.GenericUiExtensionContributorRegistry
import com.nexustools.genericui.plugin.spi.WebViewExtensionContributor
import com.nexustools.knode.gradle.KNodeExtensionsConfig
import com.nexustools.knode.jest.dsl.JestSuite
import com.nexustools.knode.jest.dsl.JestSuiteNode
import com.nexustools.knode.jest.dsl.jestSuite
import org.gradle.testfixtures.ProjectBuilder
import java.io.File
import java.nio.file.Files

@JestSuite
val httpCacheAndSchemaPluginSuite: JestSuiteNode = jestSuite("HttpCacheAndSchemaPluginTest") {

    it("wires fetchcache nulllogger and fetch into core KNode requirements and trigger mappings", timeoutMs = 30_000L) {
        val project = ProjectBuilder.builder().build()
        project.pluginManager.apply("com.nexustools.genericui")
        val ext = project.extensions.getByType(GenericUiExtension::class.java)

        ext.syncKNodeConfiguration(isConsumerApp = true)

        val enabledModules = ext.knode.modules.resolveEffectiveModules().map { it.canonicalName }
        expect("fs" in enabledModules).toBe(true)
        expect("stream" in enabledModules).toBe(true)
        expect("os" in enabledModules).toBe(true)
        expect("fetch" in enabledModules).toBe(true)

        val enabledKNodeExts = ext.knode.extensions.enabledExtensionModulePaths()
        expect(KNodeExtensionsConfig.MODULE_BINARY_CODECS in enabledKNodeExts).toBe(true)
        expect(KNodeExtensionsConfig.MODULE_FETCHCACHE in enabledKNodeExts).toBe(true)
        expect(KNodeExtensionsConfig.MODULE_NULLLOGGER in enabledKNodeExts).toBe(true)
    }

    it("propagates aitooling and transitive schema from aiChat() descriptor and sets external schema codegen", timeoutMs = 30_000L) {
        val tempRoot = Files.createTempDirectory("gui_aichat_schema_test").toFile()
        try {
            val aichatJsonDir = File(tempRoot, "extensions/ui/aichat/src/commonMain/resources/META-INF/genericui/extensions")
            aichatJsonDir.mkdirs()
            val repoAichatJson = File("D:/Projects/GenericUI/extensions/ui/aichat/src/commonMain/resources/META-INF/genericui/extensions/extensions.ui.aichat.json")
            val jsonContent = if (repoAichatJson.isFile) {
                repoAichatJson.readText()
            } else {
                """
                {
                  "id": "extensions.ui.aichat",
                  "modulePath": ":extensions:ui:aichat",
                  "dslAlias": "aiChat",
                  "dslAliases": ["aiChat", "aichat"],
                  "dslModulePath": ":extensions:ui:aichat:dsl",
                  "requiredExtensionModulePaths": [":extensions:data:schema"],
                  "requiredKNodeExtensions": ["aitooling", "schema"]
                }
                """.trimIndent()
            }
            File(aichatJsonDir, "extensions.ui.aichat.json").writeText(jsonContent)

            val project = ProjectBuilder.builder().withProjectDir(tempRoot).build()
            project.pluginManager.apply("com.nexustools.genericui")
            val ext = project.extensions.getByType(GenericUiExtension::class.java)
            ext.extensions.projectRootDirHint = tempRoot
            GenericUiExtensionContributorRegistry.syncToKNodeRegistry(projectRootDir = tempRoot)

            ext.backends {
                windows()
                android()
            }
            ext.extensions {
                aiChat()
            }
            ext.syncKNodeConfiguration(isConsumerApp = true)

            val commonModules = ext.extensions.enabledExtensionModulePaths()
            expect(":extensions:ui:aichat" in commonModules).toBe(true)
            expect(":extensions:data:schema" in commonModules).toBe(true)
            expect(ext.extensions.isCommonSchemaEnabled()).toBe(true)
            expect(ext.extensions.isAnySchemaEnabled(ext.backends)).toBe(true)

            val knodeExts = ext.knode.extensions.enabledExtensionModulePaths()
            expect(KNodeExtensionsConfig.MODULE_AITOOLING in knodeExts).toBe(true)
            expect(KNodeExtensionsConfig.MODULE_SCHEMA in knodeExts).toBe(true)
            expect(ext.extensions.extensionOptions[GenericUiKNodeConfig.OPTION_KNODE_EXTERNAL_SCHEMA_CODEGEN]).toBe("true")
        } finally {
            tempRoot.deleteRecursively()
        }
    }

    it("generates GenericUiHttpClient.configure startup calls across launchers and Android application from genericui.httpCache", timeoutMs = 30_000L) {
        val tempRoot = Files.createTempDirectory("gui_httpcache_codegen_test").toFile()
        try {
            val srcDir = File(tempRoot, "src/commonMain/kotlin/sample/app")
            srcDir.mkdirs()
            File(srcDir, "AppFrag.kt").writeText(
                """
                package sample.app

                import com.nexustools.genericui.component.fragment.MainAppFragment

                @MainAppFragment
                class AppFrag
                """.trimIndent()
            )

            val ext = GenericUiExtension()
            ext.app.id = "com.sample.httpcache"
            ext.app.name = "HttpCacheSample"
            ext.backends {
                windows()
                swing()
                web()
                ios()
                android()
            }
            ext.httpCache {
                enabled = false
                subdirectory = "custom-http"
                maxTotalBytes = 12_345_678L
                maxEntryBytes = 1_234_567L
                maxEntries = 512
                heuristicFreshnessPercent = 25
                maxHeuristicFreshnessSeconds = 3600L
                staleWhileRevalidate = false
                staleIfError = false
                header("X-Client", "SampleApp")
            }

            val options = GenericUiGradlePlugin.buildPluginExtensionOptionsStatic(ext)
            val stmt = options[GenericUiHttpCacheConfig.OPTION_CONFIGURE_STATEMENT]
            expect(stmt).toBeNotNull()
            expect(stmt!!.contains("GenericUiHttpClient.configure")).toBe(true)
            expect(stmt.contains("enabled = false")).toBe(true)
            expect(stmt.contains("subdirectory = \"custom-http\"")).toBe(true)
            expect(stmt.contains("maxTotalBytes = 12345678L")).toBe(true)
            expect(stmt.contains("maxEntryBytes = 1234567L")).toBe(true)
            expect(stmt.contains("maxEntries = 512")).toBe(true)
            expect(stmt.contains("heuristicFreshnessPercent = 25")).toBe(true)
            expect(stmt.contains("maxHeuristicFreshnessSeconds = 3600L")).toBe(true)
            expect(stmt.contains("staleWhileRevalidate = false")).toBe(true)
            expect(stmt.contains("staleIfError = false")).toBe(true)
            expect(stmt.contains("\"X-Client\" to \"SampleApp\"")).toBe(true)

            val launchersOut = File(tempRoot, "build/generated/genericui/launchers")
            val generatedLaunchers = GenericUiGenerateLaunchersTask.generateForProject(
                projectDir = tempRoot,
                outputRootDir = launchersOut,
                extension = ext,
                projectGroup = "sample.app"
            )
            expect(generatedLaunchers.isNotEmpty()).toBe(true)

            val winMain = File(launchersOut, "windows/kotlin/sample/app/generated/GeneratedWindowsLauncherMain.kt").readText()
            val swingMain = File(launchersOut, "swing/kotlin/sample/app/generated/GeneratedSwingLauncherMain.kt").readText()
            val webMain = File(launchersOut, "web/kotlin/sample/app/generated/GeneratedWebLauncherMain.kt").readText()
            val iosMain = File(launchersOut, "ios/kotlin/sample/app/generated/GeneratedIosLauncherMain.kt").readText()
            for (mainText in listOf(winMain, swingMain, webMain, iosMain)) {
                expect(mainText.contains(stmt)).toBe(true)
            }

            val androidOut = File(tempRoot, "build/generated/genericui/android/kotlin")
            val discovered = GenericUiFragmentScanner.scanProject(tempRoot)
            val androidFiles = GenericUiGenerateAndroidActivitiesTask.generateAndroidActivities(
                outputDir = androidOut,
                discoveredFragments = discovered,
                resolvedConfig = GenericUiVariantResolver.resolve(ext, GenericUiVariantScope.ANDROID),
                extensionOptions = options,
                httpCacheConfigureCall = ext.httpCache.renderConfigureStatement()
            )
            expect(androidFiles.isNotEmpty()).toBe(true)
            val androidAppText = File(androidOut, "com/sample/httpcache/GeneratedAndroidApplication.kt").readText()
            expect(androidAppText.contains(stmt)).toBe(true)
        } finally {
            tempRoot.deleteRecursively()
        }
    }

    it("emits webview.httpCache runtime registry properties from WebViewExtensionContributor", timeoutMs = 30_000L) {
        val ext = GenericUiExtension()
        ext.extensions {
            webView {
                httpCacheEnabled = false
                httpCacheSubdirectory = "browser-http-custom"
                httpCacheMaxTotalBytes = 99_000_000L
                httpCacheMaxEntryBytes = 9_000_000L
                httpCacheMaxEntries = 1024
                httpCacheHeuristicFreshnessPercent = 15
                httpCacheMaxHeuristicFreshnessSeconds = 86_400L
                httpCacheStaleWhileRevalidate = false
                httpCacheStaleIfError = false
            }
        }
        val opts = GenericUiGradlePlugin.buildPluginExtensionOptionsStatic(ext)
        expect(opts[GenericUiWebViewExtensionSpec.OPTION_HTTP_CACHE_ENABLED]).toBe("false")
        expect(opts[GenericUiWebViewExtensionSpec.OPTION_HTTP_CACHE_SUBDIRECTORY]).toBe("browser-http-custom")

        val ctx = ExtensionBuildContext(
            projectRootDir = File("."),
            projectName = "browser-test",
            appId = "com.example.browser",
            appName = "BrowserTest",
            appVersion = "1.0.0",
            baseName = "browser-test",
            generatedPackageName = "com.example.browser.generated",
            enabledExtensionModulePaths = setOf(WebViewExtensionContributor.WEBVIEW_MODULE_PATH),
            extensionOptions = opts
        )
        val calls = WebViewExtensionContributor.providerInstallerCalls(GenericUiVariantScope.WINDOWS, ctx)
            .joinToString("\n")
        expect(calls.contains("\"webview.httpCache.enabled\", false")).toBe(true)
        expect(calls.contains("\"webview.httpCache.subdirectory\", \"browser-http-custom\"")).toBe(true)
        expect(calls.contains("\"webview.httpCache.maxTotalBytes\", 99000000L")).toBe(true)
        expect(calls.contains("\"webview.httpCache.maxEntryBytes\", 9000000L")).toBe(true)
        expect(calls.contains("\"webview.httpCache.maxEntries\", 1024")).toBe(true)
        expect(calls.contains("\"webview.httpCache.heuristicFreshnessPercent\", 15")).toBe(true)
        expect(calls.contains("\"webview.httpCache.maxHeuristicFreshnessSeconds\", 86400L")).toBe(true)
        expect(calls.contains("\"webview.httpCache.staleWhileRevalidate\", false")).toBe(true)
        expect(calls.contains("\"webview.httpCache.staleIfError\", false")).toBe(true)
    }
}
