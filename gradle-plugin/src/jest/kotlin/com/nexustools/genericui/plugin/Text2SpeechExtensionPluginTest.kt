package com.nexustools.genericui.plugin

import com.nexustools.genericui.plugin.spi.ExtensionBuildContext
import com.nexustools.genericui.plugin.spi.GenericUiExtensionContributorRegistry
import com.nexustools.genericui.plugin.spi.RemoteExtensionContributor
import com.nexustools.genericui.plugin.spi.Text2SpeechExtensionContributor
import com.nexustools.knode.gradle.spi.KNodeExtensionBuildContext
import com.nexustools.knode.jest.dsl.JestSuite
import com.nexustools.knode.jest.dsl.JestSuiteNode
import com.nexustools.knode.jest.dsl.jestSuite
import org.gradle.testfixtures.ProjectBuilder
import java.io.File
import java.nio.file.Files

@JestSuite
val text2SpeechExtensionPluginSuite: JestSuiteNode = jestSuite("Text2SpeechExtensionPluginTest") {

    it("GenericUiExtensionsConfig text2speech enables module paths, remote companion, and enableAll cleanly", timeoutMs = 30_000L) {
        val cfg = GenericUiExtensionsConfig()
        expect(cfg.text2speechEnabled).toBe(false)
        expect(cfg.enabledExtensionModulePaths()).toEqual(emptyList<String>())

        cfg.text2speech()
        expect(cfg.text2speechEnabled).toBe(true)
        expect(cfg.enabledExtensionModulePaths()).toEqual(listOf(":extensions:media:text2speech"))

        cfg.dsl(true)
        expect(cfg.enabledExtensionModulePaths()).toEqual(
            listOf(
                ":extensions:media:text2speech",
                ":extensions:ui:dsl"
            )
        )
        expect(":extensions:media:text2speech:dsl" in cfg.enabledExtensionModulePaths()).toBe(false)

        cfg.remote(true)
        expect(":extensions:ui:remote" in cfg.enabledExtensionModulePaths()).toBe(true)
        expect(":extensions:media:text2speech:remote" in cfg.enabledExtensionModulePaths()).toBe(true)

        cfg.text2speech(false)
        expect(cfg.text2speechEnabled).toBe(false)
        expect(":extensions:media:text2speech" in cfg.enabledExtensionModulePaths()).toBe(false)
        expect(":extensions:media:text2speech:remote" in cfg.enabledExtensionModulePaths()).toBe(false)

        val allCfg = GenericUiExtensionsConfig().apply { enableAll() }
        expect(allCfg.text2speechEnabled).toBe(true)
        expect(":extensions:media:text2speech" in allCfg.enabledExtensionModulePaths()).toBe(true)
        expect(":extensions:media:text2speech:remote" in allCfg.enabledExtensionModulePaths()).toBe(true)
        expect(GenericUiExtensionContributorRegistry.descriptorFor(":extensions:media:text2speech")).toBeNotNull()
        expect(GenericUiExtensionContributorRegistry.descriptorFor(":extensions:media:text2speech:remote")).toBeNotNull()

        // Verify per-variant override support in providerInstallerCallsForBackend
        val overriddenOff = cfg.apply { text2speech(true) }.providerInstallerCallsForBackend(
            backendScope = GenericUiVariantScope.WINDOWS,
            extensionOverrides = mapOf("text2speech" to false)
        )
        expect(overriddenOff.any { it.contains("Text2SpeechProvider") }).toBe(false)

        val overriddenOn = GenericUiExtensionsConfig().providerInstallerCallsForBackend(
            backendScope = GenericUiVariantScope.CURSES,
            extensionOverrides = mapOf("textToSpeech" to true)
        )
        expect(
            """com.nexustools.genericui.ext.text2speech.UnsupportedText2SpeechProvider.register("curses", "Terminal Curses backend does not support audio text-to-speech.")""" in overriddenOn
        ).toBe(true)
    }

    it("Text2SpeechExtensionContributor resolves builtins, Android queries, and all 10 backends including CURSES", timeoutMs = 30_000L) {
        val tempDir = Files.createTempDirectory("t2s-contrib-").toFile()
        try {
            expect(Text2SpeechExtensionContributor.extensionModulePath).toEqual(":extensions:media:text2speech")
            expect(Text2SpeechExtensionContributor.dslModulePath).toBeNull()
            expect(Text2SpeechExtensionContributor in GenericUiExtensionContributorRegistry.allContributors(tempDir)).toBe(true)

            val disabledKNodeCtx = KNodeExtensionBuildContext(
                projectRootDir = tempDir,
                projectName = "t2s-app",
                appId = "com.example.t2s",
                appName = "TTS App",
                appVersion = "1.0.0",
                baseName = "t2sapp",
                generatedPackageName = "com.example.t2s.gen",
                enabledExtensionModulePaths = emptySet()
            )
            expect(Text2SpeechExtensionContributor.requiredBuiltinModules(disabledKNodeCtx)).toEqual(emptyList<String>())

            val enabledKNodeCtx = KNodeExtensionBuildContext(
                projectRootDir = tempDir,
                projectName = "t2s-app",
                appId = "com.example.t2s",
                appName = "TTS App",
                appVersion = "1.0.0",
                baseName = "t2sapp",
                generatedPackageName = "com.example.t2s.gen",
                enabledExtensionModulePaths = setOf(":extensions:media:text2speech")
            )
            expect(Text2SpeechExtensionContributor.requiredBuiltinModules(enabledKNodeCtx))
                .toEqual(listOf("child_process", "os", "path", "fs"))

            val disabledExtCtx = ExtensionBuildContext(
                projectRootDir = tempDir,
                projectName = "t2s-app",
                appId = "com.example.t2s",
                appName = "TTS App",
                appVersion = "1.0.0",
                baseName = "t2sapp",
                generatedPackageName = "com.example.t2s.gen",
                enabledExtensionModulePaths = emptySet()
            )
            expect(Text2SpeechExtensionContributor.contributeAndroid(disabledExtCtx, null)).toBeNull()

            val enabledExtCtx = disabledExtCtx.copy(
                enabledExtensionModulePaths = setOf(":extensions:media:text2speech")
            )
            val androidContrib = Text2SpeechExtensionContributor.contributeAndroid(enabledExtCtx, null)
            expect(androidContrib).toBeNotNull()
            expect(androidContrib!!.manifestContribution.queryIntentActions)
                .toEqual(listOf("android.intent.action.TTS_SERVICE"))

            val expectedProviders = linkedMapOf(
                GenericUiVariantScope.WINDOWS to "com.nexustools.genericui.ext.text2speech.windows.WindowsText2SpeechProvider.register()",
                GenericUiVariantScope.MACOS to "com.nexustools.genericui.ext.text2speech.macos.MacosText2SpeechProvider.register()",
                GenericUiVariantScope.GTK to "com.nexustools.genericui.ext.text2speech.linux.LinuxText2SpeechProvider.register()",
                GenericUiVariantScope.KDE to "com.nexustools.genericui.ext.text2speech.linux.LinuxText2SpeechProvider.register()",
                GenericUiVariantScope.SWING to "com.nexustools.genericui.ext.text2speech.swing.SwingText2SpeechProvider.register()",
                GenericUiVariantScope.CURSES to """com.nexustools.genericui.ext.text2speech.UnsupportedText2SpeechProvider.register("curses", "Terminal Curses backend does not support audio text-to-speech.")""",
                GenericUiVariantScope.ANDROID to "com.nexustools.genericui.ext.text2speech.android.AndroidText2SpeechProvider.register()",
                GenericUiVariantScope.IOS to "com.nexustools.genericui.ext.text2speech.ios.IosText2SpeechProvider.register()",
                GenericUiVariantScope.IPADOS to "com.nexustools.genericui.ext.text2speech.ios.IosText2SpeechProvider.register()",
                GenericUiVariantScope.WEB to "com.nexustools.genericui.ext.text2speech.web.WebText2SpeechProvider.register()"
            )
            expect(expectedProviders.keys.toSet()).toEqual(GenericUiVariantScope.ALL_BACKENDS.toSet())

            val cfg = GenericUiExtensionsConfig().apply { text2speech(true) }
            for ((scope, expectedCall) in expectedProviders) {
                expect(Text2SpeechExtensionContributor.providerInstallerCalls(scope, enabledExtCtx))
                    .toEqual(listOf(expectedCall))
                val configCalls = cfg.providerInstallerCallsForBackend(scope)
                expect(expectedCall in configCalls).toBe(true)
                expect(configCalls.count { it == expectedCall }).toEqual(1)
            }
            expect(
                Text2SpeechExtensionContributor.providerInstallerCalls(
                    GenericUiVariantScope.LINUX_COMMON,
                    enabledExtCtx
                )
            ).toEqual(listOf("com.nexustools.genericui.ext.text2speech.linux.LinuxText2SpeechProvider.register()"))
            expect(
                Text2SpeechExtensionContributor.providerInstallerCalls(
                    GenericUiVariantScope.IOS_COMMON,
                    enabledExtCtx
                )
            ).toEqual(listOf("com.nexustools.genericui.ext.text2speech.ios.IosText2SpeechProvider.register()"))
        } finally {
            tempDir.deleteRecursively()
        }
    }

    it("RemoteExtensionContributor resolves text2speech remote companion module and installer", timeoutMs = 30_000L) {
        val tempDir = Files.createTempDirectory("t2s-remote-").toFile()
        try {
            expect(
                RemoteExtensionContributor.companionModulePathsFor(
                    setOf(":extensions:media:text2speech")
                )
            ).toEqual(emptyList<String>())

            expect(
                RemoteExtensionContributor.companionModulePathsFor(
                    setOf(":extensions:ui:remote", ":extensions:media:text2speech")
                )
            ).toEqual(listOf(":extensions:media:text2speech:remote"))

            val ctx = ExtensionBuildContext(
                projectRootDir = tempDir,
                projectName = "t2s-remote-app",
                appId = "com.example.t2sremote",
                appName = "TTS Remote App",
                appVersion = "1.0.0",
                baseName = "t2sremote",
                generatedPackageName = "com.example.t2sremote.gen",
                enabledExtensionModulePaths = setOf(
                    ":extensions:ui:remote",
                    ":extensions:media:text2speech",
                    ":extensions:media:text2speech:remote"
                )
            )
            val calls = RemoteExtensionContributor.providerInstallerCalls(GenericUiVariantScope.WINDOWS, ctx)
            expect("com.nexustools.genericui.ext.remote.RemoteExtension.install()" in calls).toBe(true)
            expect("com.nexustools.genericui.ext.text2speech.remote.Text2SpeechRemoteExtension.install()" in calls).toBe(true)

            val cfg = GenericUiExtensionsConfig().apply {
                text2speech(true)
                remote(true)
            }
            val cfgCalls = cfg.providerInstallerCallsForBackend(GenericUiVariantScope.WINDOWS)
            expect("com.nexustools.genericui.ext.text2speech.remote.Text2SpeechRemoteExtension.install()" in cfgCalls).toBe(true)
            expect("com.nexustools.genericui.ext.text2speech.windows.WindowsText2SpeechProvider.register()" in cfgCalls).toBe(true)
        } finally {
            tempDir.deleteRecursively()
        }
    }

    it("GenericUiNativeSharedLibraryCatalog classifies text2speech and text2speech remote klibs", timeoutMs = 30_000L) {
        for ((konanTarget, variant) in listOf(
            "linux_x64" to "gtk",
            "macos_arm64" to "macos",
            "mingw_x64" to "windows"
        )) {
            expect(
                GenericUiNativeSharedLibraryCatalog.classifyKlibGroup(
                    uniqueName = "com.nexustools.genericui.extensions.media:text2speech",
                    konanTargetName = konanTarget,
                    backendVariant = variant
                )
            ).toEqual("genericui-ext-text2speech")

            expect(
                GenericUiNativeSharedLibraryCatalog.classifyKlibGroup(
                    uniqueName = "com.nexustools.genericui.extensions.media.text2speech:remote",
                    konanTargetName = konanTarget,
                    backendVariant = variant
                )
            ).toEqual("genericui-ext-text2speech-remote")
        }
    }

    it("GenericUiAndroidManifestXmlGenerator emits and deduplicates TTS_SERVICE queries declaration", timeoutMs = 30_000L) {
        val project = ProjectBuilder.builder().withName("tts-manifest-app").build()
        project.group = "com.example.ttsapp"
        project.version = "1.0.0"
        project.pluginManager.apply("com.nexustools.genericui")

        File(project.projectDir, "src/commonMain/kotlin/com/example/ttsapp/MainFragment.kt").apply {
            parentFile.mkdirs()
            writeText(
                """
                package com.example.ttsapp
                import com.nexustools.genericui.component.fragment.Fragment
                import com.nexustools.genericui.component.fragment.MainAppFragment
                @MainAppFragment
                class MainFragment : Fragment()
                """.trimIndent()
            )
        }

        val ext = project.extensions.getByType(GenericUiExtension::class.java)
        ext.backends {
            android()
        }
        ext.extensions {
            text2speech(true)
        }

        val manifestTask = project.tasks.getByName("generateGenericUiAndroidManifest") as GenericUiGenerateAndroidManifestTask
        manifestTask.generate()

        val xml = manifestTask.outputManifestFile.get().asFile.readText()
        expect(xml.contains("<queries>")).toBe(true)
        expect(
            xml.contains(
                """
                |    <queries>
                |        <intent>
                |            <action android:name="android.intent.action.TTS_SERVICE" />
                |        </intent>
                |    </queries>
                """.trimMargin()
            )
        ).toBe(true)

        // Verify deduplication if consumer manifest also declares TTS_SERVICE query
        ext.android {
            manifest {
                queries {
                    intentAction("android.intent.action.TTS_SERVICE")
                }
            }
        }
        manifestTask.generate()
        val dedupXml = manifestTask.outputManifestFile.get().asFile.readText()
        val occurrences = Regex("""android\.intent\.action\.TTS_SERVICE""").findAll(dedupXml).count()
        expect(occurrences).toEqual(1)
    }
}
