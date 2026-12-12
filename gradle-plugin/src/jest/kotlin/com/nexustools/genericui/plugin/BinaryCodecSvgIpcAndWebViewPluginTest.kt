package com.nexustools.genericui.plugin

import com.nexustools.genericui.plugin.spi.ExtensionBuildContext
import com.nexustools.genericui.plugin.spi.GenericUiExtensionContributor
import com.nexustools.genericui.plugin.spi.GenericUiExtensionContributorRegistry
import com.nexustools.genericui.plugin.spi.PipExtensionContributor
import com.nexustools.genericui.plugin.spi.ServiceWorkerExtensionContributor
import com.nexustools.genericui.plugin.spi.WebViewExtensionContributor
import com.nexustools.knode.gradle.KNodeExtensionsConfig
import com.nexustools.knode.gradle.KNodeTargetScope
import org.gradle.api.GradleException
import org.gradle.testfixtures.ProjectBuilder
import java.io.File
import java.io.FileOutputStream
import java.nio.file.Files
import java.util.jar.Attributes
import java.util.jar.JarEntry
import java.util.jar.JarOutputStream
import java.util.jar.Manifest
import com.nexustools.knode.jest.dsl.JestSuite
import com.nexustools.knode.jest.dsl.JestSuiteNode
import com.nexustools.knode.jest.dsl.jestSuite

@JestSuite
val binaryCodecSvgIpcAndWebViewPluginSuite: JestSuiteNode = jestSuite("BinaryCodecSvgIpcAndWebViewPluginTest") {

    it("spi defaults and deleted non-ui dsl modules are cleaned across contributors and registry", timeoutMs = 30_000L) {

        val bareContributor = object : GenericUiExtensionContributor {
            override val extensionModulePath: String = ":extensions:custom:bare"
        }
        expect(bareContributor.dslModulePath).toBeNull()
        expect(bareContributor.alienModulePath).toBeNull()
        expect(bareContributor.binaryCodecScanSpecs.isEmpty()).toBe(true)
        expect(PipExtensionContributor.dslModulePath).toBeNull()
        expect(ServiceWorkerExtensionContributor.dslModulePath).toBeNull()

        val jsonWithoutDsl = GenericUiExtensionContributorRegistry.parseJsonContributor(
            """
            {
              "extensionModulePath": ":extensions:custom:sensor",
              "alienModulePath": ":extensions:custom:sensor:alien",
              "binaryCodecSimpleAnnotationNames": ["CustomBinary"],
              "binaryCodecQualifiedAnnotationNames": ["com.example.CustomBinary"]
            }
            """.trimIndent()
        )
        expect(jsonWithoutDsl).toBeNotNull(); if (jsonWithoutDsl == null) throw AssertionError("Expected jsonWithoutDsl to be non-null")
        expect(jsonWithoutDsl.dslModulePath).toBeNull()
        expect(jsonWithoutDsl.alienModulePath).toEqual(":extensions:custom:sensor:alien")
        expect(jsonWithoutDsl.binaryCodecScanSpecs.single().simpleAnnotationNames).toEqual(setOf("CustomBinary"))
        expect(jsonWithoutDsl.binaryCodecScanSpecs.single().qualifiedAnnotationNames).toEqual(setOf("com.example.CustomBinary"))

        val deletedDsl = setOf(
            ":extensions:system:serviceworker:dsl",
            ":extensions:media:mediacontrols:dsl",
            ":extensions:ui:pip:dsl",
            ":extensions:game:gamepad:dsl"
        )
        for (mod in deletedDsl) {
            expect(GenericUiExtensionContributorRegistry.descriptorFor(mod)).toBeNull()
        }

        val allConfig = GenericUiExtensionsConfig().apply { enableAll() }
        val allCommon = allConfig.enabledExtensionModulePaths()
        val allDesktop = allConfig.enabledExtensionModulePathsForTarget(GenericUiVariantScope.WINDOWS)
        for (mod in deletedDsl) {
            expect(mod in allCommon).toBe(false)
            expect(mod in allDesktop).toBe(false)
        }

    }


    it("ipc is backed by KNode :extensions:ipc and strictly target scoped away from web", timeoutMs = 30_000L) {

        expect(GenericUiExtensionContributorRegistry.descriptorFor(":extensions:system:ipc")).toBeNull()
        expect(GenericUiExtensionContributorRegistry.descriptorFor(":extensions:system:ipc:dsl")).toBeNull()

        val knodeCfg = KNodeExtensionsConfig().apply { ipc() }
        expect(knodeCfg.ipcEnabled).toBe(true)
        expect(KNodeExtensionsConfig.MODULE_IPC in knodeCfg.enabledExtensionModulePaths()).toBe(true)
        expect(KNodeExtensionsConfig.MODULE_IPC in knodeCfg.enabledExtensionModulePathsForTarget(KNodeTargetScope.WEB)).toBe(false)
        expect(KNodeExtensionsConfig.MODULE_IPC in knodeCfg.enabledExtensionModulePathsForTarget(KNodeTargetScope.WEB_COMMON)).toBe(false)

        for (supported in listOf(
            KNodeTargetScope.WINDOWS,
            KNodeTargetScope.MACOS,
            KNodeTargetScope.LINUX,
            KNodeTargetScope.JVM,
            KNodeTargetScope.ANDROID
        )) {
            expect(KNodeExtensionsConfig.MODULE_IPC in knodeCfg.enabledExtensionModulePathsForTarget(supported)).toBe(true)
        }

        val guiCfg = GenericUiExtensionsConfig()
        expect(":extensions:system:ipc" in guiCfg.enabledExtensionModulePaths()).toBe(false)
        for (scope in GenericUiVariantScope.ALL_BACKENDS) {
            expect(":extensions:system:ipc" in guiCfg.enabledExtensionModulePathsForTarget(scope)).toBe(false)
        }

        // Verify KMP configuration wiring propagates IPC via KNode :extensions:ipc and isolates :alien strictly to Desktop
        val project = ProjectBuilder.builder().withName("ipc-isolation").build()
        val kmpCfgNames = listOf(
            "commonMainImplementation",
            "systemMainImplementation",
            "jvmCommonImplementation",
            "jvmMainImplementation",
            "nativeDesktopMainImplementation",
            "androidMainImplementation",
            "jsMainImplementation",
            "wasmJsMainImplementation",
            "webMainImplementation",
            "iosMainImplementation",
            "ipadosMainImplementation"
        )
        for (name in kmpCfgNames) {
            project.configurations.create(name)
        }
        project.pluginManager.apply("com.nexustools.genericui")
        val ext = project.extensions.getByType(GenericUiExtension::class.java)
        ext.configureMultiplatformTargets = false
        ext.backends { all() }
        ext.extensions {
            serviceWorker()
            webView()
        }
        (project as org.gradle.api.internal.project.ProjectInternal).evaluate()

        expect(ext.knode.extensions.ipcEnabled).toBe(true)
        expect(KNodeExtensionsConfig.MODULE_IPC in ext.knode.extensions.enabledExtensionModulePaths()).toBe(true)
        expect(KNodeExtensionsConfig.MODULE_IPC in ext.knode.extensions.enabledExtensionModulePathsForTarget(KNodeTargetScope.WEB)).toBe(false)
        for (supportedKNodeScope in listOf(KNodeTargetScope.JVM, KNodeTargetScope.WINDOWS, KNodeTargetScope.ANDROID)) {
            expect(KNodeExtensionsConfig.MODULE_IPC in ext.knode.extensions.enabledExtensionModulePathsForTarget(supportedKNodeScope)).toBe(true)
        }

        fun depCoords(cfgName: String): List<String> =
            project.configurations.getByName(cfgName).dependencies.map { "${it.group}:${it.name}" }

        for (desktopCfg in listOf("jvmMainImplementation", "nativeDesktopMainImplementation")) {
            expect("com.nexustools.genericui.extensions.ui:alien" in depCoords(desktopCfg)).toBe(true)
            expect("com.nexustools.genericui.extensions.graphics.svg:alien" in depCoords(desktopCfg)).toBe(true)
        }
        expect("com.nexustools.genericui.extensions.ui:alien" in depCoords("androidMainImplementation")).toBe(false)
        for (forbiddenCfg in listOf(
            "commonMainImplementation",
            "systemMainImplementation",
            "jvmCommonImplementation",
            "jsMainImplementation",
            "wasmJsMainImplementation",
            "webMainImplementation",
            "iosMainImplementation",
            "ipadosMainImplementation"
        )) {
            expect("com.nexustools.genericui.extensions.system:ipc" in depCoords(forbiddenCfg)).toBe(false)
            expect("com.nexustools.genericui.extensions.ui:alien" in depCoords(forbiddenCfg)).toBe(false)
        }
        for (forbiddenKNodeWebCfg in listOf("commonMainImplementation", "jsMainImplementation", "wasmJsMainImplementation", "webMainImplementation")) {
            expect("com.nexustools.knode.extensions:ipc" in depCoords(forbiddenKNodeWebCfg)).toBe(false)
        }

    }


    it("svg and alien companion modules auto wire and emit bootstrap register calls", timeoutMs = 30_000L) {

        val svgOnly = GenericUiExtensionsConfig().apply { svg() }
        expect(svgOnly.svgEnabled).toBe(true)
        expect(svgOnly.enabledExtensionModulePaths()).toEqual(listOf(":extensions:graphics:svg"))
        svgOnly.dsl(true)
        expect(svgOnly.enabledExtensionModulePaths()).toEqual(listOf(":extensions:graphics:svg", ":extensions:ui:dsl", ":extensions:graphics:svg:dsl"))
        expect("com.nexustools.genericui.ext.svg.system.SystemSvgProvider.install()" in
                svgOnly.providerInstallerCallsForBackend(GenericUiVariantScope.WINDOWS)).toBe(true)
        expect("com.nexustools.genericui.ext.svg.web.WebSvgProvider.install()" in
                svgOnly.providerInstallerCallsForBackend(GenericUiVariantScope.WEB)).toBe(true)

        val alienCfg = GenericUiExtensionsConfig().apply {
            alien()
            svg()
            canvas2d()
            canvas3d()
            media()
        }
        val commonMods = alienCfg.enabledExtensionModulePaths()
        expect(":extensions:graphics:svg:alien" in commonMods).toBe(true)
        expect(":extensions:graphics:canvas2d:alien" in commonMods).toBe(true)
        expect(":extensions:graphics:canvas3d:alien" in commonMods).toBe(true)
        expect(":extensions:media:media:alien" in commonMods).toBe(true)

        for (scope in listOf(
            GenericUiVariantScope.WINDOWS,
            GenericUiVariantScope.SWING,
            GenericUiVariantScope.ANDROID,
            GenericUiVariantScope.IOS,
            GenericUiVariantScope.WEB
        )) {
            val calls = alienCfg.providerInstallerCallsForBackend(scope)
            val expectedBootstrap = if (scope == GenericUiVariantScope.WEB) {
                "com.nexustools.genericui.ext.alien.web.WebAlienBootstrap.install()"
            } else {
                "com.nexustools.genericui.ext.alien.system.SystemAlienBootstrap.install()"
            }
            expect(expectedBootstrap in calls).toBe(true)
            expect("com.nexustools.genericui.ext.svg.alien.SvgAlienExtension.register()" in calls).toBe(true)
            expect("com.nexustools.genericui.ext.canvas2d.alien.Canvas2DAlienExtension.register()" in calls).toBe(true)
            expect("com.nexustools.genericui.ext.canvas3d.alien.Canvas3DAlienExtension.register()" in calls).toBe(true)
            expect("com.nexustools.genericui.ext.media.alien.MediaAlienExtension.register()" in calls).toBe(true)
        }

    }


    it("native shared library catalog classifies alien companions at rank 5 after alien and base extensions", timeoutMs = 30_000L) {

        expect(GenericUiNativeSharedLibraryCatalog.classifyKlibGroup(
                "com.nexustools.genericui.extensions.system:ipc",
                "mingw_x64",
                "windows"
            )).toEqual("genericui-ext-ipc")
        expect(GenericUiNativeSharedLibraryCatalog.classifyKlibGroup(
                "com.nexustools.genericui.extensions.graphics:svg",
                "mingw_x64",
                "windows"
            )).toEqual("genericui-ext-svg")
        expect(GenericUiNativeSharedLibraryCatalog.classifyKlibGroup(
                "com.nexustools.genericui.extensions.ui:alien",
                "mingw_x64",
                "windows"
            )).toEqual("genericui-ext-alien")
        expect(GenericUiNativeSharedLibraryCatalog.classifyKlibGroup(
                "com.nexustools.genericui.extensions.graphics.svg:alien",
                "mingw_x64",
                "windows"
            )).toEqual("genericui-ext-svg-alien")
        expect(GenericUiNativeSharedLibraryCatalog.classifyKlibGroup(
                "com.nexustools.genericui.extensions.graphics.canvas2d:alien",
                "mingw_x64",
                "windows"
            )).toEqual("genericui-ext-canvas2d-alien")
        expect(GenericUiNativeSharedLibraryCatalog.classifyKlibGroup(
                "com.nexustools.genericui.extensions.graphics.canvas3d:alien",
                "mingw_x64",
                "windows"
            )).toEqual("genericui-ext-canvas3d-alien")
        expect(GenericUiNativeSharedLibraryCatalog.classifyKlibGroup(
                "com.nexustools.genericui.extensions.media.media:alien",
                "mingw_x64",
                "windows"
            )).toEqual("genericui-ext-media-alien")

        val tempDir = Files.createTempDirectory("genericui-alien-klib-plan").toFile()
        try {
            fun fakeKlibDir(folderName: String, escapedUniqueName: String, depends: List<String>): File {
                val dir = File(tempDir, folderName)
                val manifest = File(dir, "default/manifest").apply { parentFile.mkdirs() }
                manifest.writeText(
                    buildString {
                        appendLine("unique_name=$escapedUniqueName")
                        if (depends.isNotEmpty()) {
                            appendLine("depends=${depends.joinToString(" ")}")
                        }
                        appendLine("native_targets=macos_arm64 linux_x64 linux_arm64 mingw_x64")
                    },
                    Charsets.UTF_8
                )
                return dir
            }

            val klibDirs = listOf(
                fakeKlibDir("common", "com.nexustools.genericui\\:common", emptyList()),
                fakeKlibDir("alien", "com.nexustools.genericui.extensions.ui\\:alien", listOf("com.nexustools.genericui:common")),
                fakeKlibDir("svg", "com.nexustools.genericui.extensions.graphics\\:svg", listOf("com.nexustools.genericui:common")),
                fakeKlibDir(
                    "svg-alien",
                    "com.nexustools.genericui.extensions.graphics.svg\\:alien",
                    listOf(
                        "com.nexustools.genericui.extensions.ui:alien",
                        "com.nexustools.genericui.extensions.graphics:svg"
                    )
                )
            )
            val plan = GenericUiNativeSharedLibraryCatalog.planSharedLibraries(klibDirs, "mingw_x64", "windows")
            val groupIds = plan.groupsOrdered.map { it.groupId }
            val alienIdx = groupIds.indexOf("genericui-ext-alien")
            val svgIdx = groupIds.indexOf("genericui-ext-svg")
            val svgAlienIdx = groupIds.indexOf("genericui-ext-svg-alien")
            expect(alienIdx >= 0 && svgIdx >= 0 && svgAlienIdx > alienIdx && svgAlienIdx > svgIdx).toBe(true)
            val svgAlienPlan = plan.groupsOrdered[svgAlienIdx]
            expect("genericui-ext-alien" in svgAlienPlan.upstreamGroupIds).toBe(true)
            expect("genericui-ext-svg" in svgAlienPlan.upstreamGroupIds).toBe(true)
        } finally {
            tempDir.deleteRecursively()
        }

    }


    it("binary codec task scans BinarySerializable classes and generates registrar wired into launchers", timeoutMs = 30_000L) {

                val tempDir = Files.createTempDirectory("genericui-bincodec-test").toFile()
                try {
                    val srcDir = File(tempDir, "src/commonMain/kotlin/com/example/models").apply { mkdirs() }
                    File(srcDir, "BinaryModels.kt").writeText(
                        """
                        package com.example.models

        import com.nexustools.knode.codecs.BinarySerializable

                        enum class SyncMode { FAST, FULL }

                        @BinarySerializable
                        data class NestedMeta(
                            val tag: String = "default-tag",
                            val priority: Byte = 1,
                            val flags: Short = 2
                        )

                        @BinarySerializable
                        data class SyncPayload(
                            val id: Int,
                            val active: Boolean = true,
                            val timestamp: Long,
                            val ratio: Float = 0.5f,
                            val score: Double = 1.0,
                            val rawBytes: ByteArray? = null,
                            val mode: SyncMode = SyncMode.FAST,
                            val meta: NestedMeta = NestedMeta(),
                            val tags: List<String> = emptyList(),
                            val counts: Map<String, Int> = emptyMap(),
                            val optionalNote: String? = "note"
                        )
                        """.trimIndent()
                    )
                    File(srcDir, "MainFrag.kt").writeText(
                        """
                        package com.example.models
                        import com.nexustools.genericui.component.fragment.Fragment
                        import com.nexustools.genericui.component.fragment.MainAppFragment

                        @MainAppFragment
                        class MainFrag : Fragment()
                        """.trimIndent()
                    )

                    val project = ProjectBuilder.builder().withProjectDir(tempDir).withName("codecapp").build()
                    project.group = "com.example.models"
                    project.pluginManager.apply("com.nexustools.genericui")
                    val codecTask = project.tasks.getByName("generateGenericUiBinaryCodecs") as GenericUiGenerateBinaryCodecsTask
                    codecTask.generateBinaryCodecs()

                    val outDir = codecTask.outputDirectory.get().asFile
                    val nestedCodec = File(outDir, "com/example/models/NestedMetaBinaryCodec.kt")
                    val payloadCodec = File(outDir, "com/example/models/SyncPayloadBinaryCodec.kt")
                    val registrar = File(outDir, "com/example/models/generated/GeneratedBinaryCodecRegistrar.kt")
                    expect(nestedCodec.isFile).toBe(true)
                    expect(payloadCodec.isFile).toBe(true)
                    expect(registrar.isFile).toBe(true)

                    val payloadSrc = payloadCodec.readText()
                    expect(payloadSrc.contains("object SyncPayloadBinaryCodec : BinaryCodec<SyncPayload>")).toBe(true)
                    expect(payloadSrc.contains("BinaryValue.ofBoolean(")).toBe(true)
                    expect(payloadSrc.contains("BinaryValue.ofBytes(")).toBe(true)
                    expect(payloadSrc.contains("BinaryValue.ofArray(")).toBe(true)
                    expect(payloadSrc.contains("BinaryValue.ofMap(")).toBe(true)
                    expect(payloadSrc.contains("com.example.models.NestedMetaBinaryCodec.encode(")).toBe(true)
                    expect(payloadSrc.contains("com.example.models.SyncMode.entries")).toBe(true)

                    val regSrc = registrar.readText()
                    expect(regSrc.contains("object GeneratedBinaryCodecRegistrar")).toBe(true)
                    expect(regSrc.contains("fun registerAll()")).toBe(true)
                    expect(regSrc.contains("BinaryCodecRegistry.register(com.example.models.NestedMeta::class, com.example.models.NestedMetaBinaryCodec)")).toBe(true)
                    expect(regSrc.contains("BinaryCodecRegistry.register(com.example.models.SyncPayload::class, com.example.models.SyncPayloadBinaryCodec)")).toBe(true)

                    val ext = project.extensions.getByType(GenericUiExtension::class.java)
                    ext.backends {
                        windows()
                        android()
                        web()
                    }
                    val launcherOut = File(tempDir, "build/launchers")
                    GenericUiGenerateLaunchersTask.generateForProject(tempDir, launcherOut, ext, project.group.toString())
                    val winDescriptor = File(launcherOut, "windows/kotlin/com/example/models/generated/GeneratedWindowsAppDescriptor.kt").readText()
                    expect(winDescriptor.contains("com.example.models.generated.GeneratedBinaryCodecRegistrar.registerAll()")).toBe(true)
                } finally {
                    tempDir.deleteRecursively()
                }

    }


    it("webView spec and contributor wire desktop alien companions native executable and swing main without collisions", timeoutMs = 30_000L) {

                val specDefaults = GenericUiWebViewExtensionSpec()
                expect(specDefaults.enableCanvas2D).toBe(true)
                expect(specDefaults.enableWebGL).toBe(false)
                expect(specDefaults.enableMedia).toBe(false)
                expect(specDefaults.enableSvg).toBe(true)
                expect(specDefaults.enableWebSockets).toBe(false)
                expect(specDefaults.enableNotifications).toBe(false)
                expect(specDefaults.enableGamepad).toBe(false)
                expect(specDefaults.enableText2Speech).toBe(false)
                expect(specDefaults.enableServiceWorker).toBe(false)
                expect(specDefaults.enablePushNotifications).toBe(false)
                expect(specDefaults.enableGpuProcess).toBe(true)
                expect(specDefaults.enableStorage).toBe(true)
                expect(specDefaults.enableShadowDom).toBe(true)
                expect(specDefaults.enableIframes).toBe(true)
                expect(specDefaults.enableWorkers).toBe(true)
                expect(specDefaults.enableDevTools).toBe(false)

                val cfg = GenericUiExtensionsConfig()
                cfg.webView()
                expect(cfg.webViewEnabled).toBe(true)
                expect(cfg.extensionOptions[GenericUiWebViewExtensionSpec.OPTION_ENABLE_WEBGL]).toEqual("false")
                expect(cfg.extensionOptions[GenericUiWebViewExtensionSpec.OPTION_ENABLE_MEDIA]).toEqual("false")
                expect(cfg.extensionOptions[GenericUiWebViewExtensionSpec.OPTION_ENABLE_SVG]).toEqual("true")
                expect(cfg.extensionOptions[GenericUiWebViewExtensionSpec.OPTION_ENABLE_GPUPROCESS]).toEqual("true")
                expect(cfg.enabledExtensionModulePaths()).toEqual(listOf(":extensions:ui:webview"))
                expect(cfg.enabledExtensionModulePathsForTarget(GenericUiVariantScope.WEB)).toEqual(listOf(":extensions:ui:webview"))
                expect(cfg.enabledExtensionModulePathsForTarget(GenericUiVariantScope.ANDROID)).toEqual(listOf(":extensions:ui:webview"))
                expect(cfg.enabledExtensionModulePathsForTarget(GenericUiVariantScope.IOS)).toEqual(listOf(":extensions:ui:webview"))

                val desktopMods = cfg.enabledExtensionModulePathsForTarget(GenericUiVariantScope.WINDOWS)
                expect(":extensions:ui:webview" in desktopMods).toBe(true)
                expect(":extensions:ui:alien" in desktopMods).toBe(true)
                expect(":extensions:system:ipc" in desktopMods).toBe(false)
                expect(":extensions:graphics:gpuprocess" in desktopMods).toBe(true)
                expect(":extensions:graphics:svg" in desktopMods).toBe(true)
                expect(":extensions:graphics:svg:alien" in desktopMods).toBe(true)
                expect(":extensions:graphics:svg:webview" in desktopMods).toBe(true)
                expect(":extensions:graphics:canvas2d" in desktopMods).toBe(true)
                expect(":extensions:graphics:canvas2d:alien" in desktopMods).toBe(true)
                expect(":extensions:graphics:canvas3d:alien" in desktopMods).toBe(false)
                expect(":extensions:graphics:canvas3d:webview" in desktopMods).toBe(false)
                expect(":extensions:media:media:alien" in desktopMods).toBe(false)
                expect(":extensions:media:media:webview" in desktopMods).toBe(false)
                expect(":extensions:ui:webview:websockets" in desktopMods).toBe(false)
                expect(":extensions:system:notifications:webview" in desktopMods).toBe(false)
                expect(":extensions:game:gamepad:webview" in desktopMods).toBe(false)
                expect(":extensions:media:text2speech:webview" in desktopMods).toBe(false)
                expect(":extensions:system:serviceworker:webview" in desktopMods).toBe(false)
                expect(":extensions:system:pushnotifications:webview" in desktopMods).toBe(false)

                val tempDir = Files.createTempDirectory("genericui-webview-sw-test").toFile()
                try {
                    val srcDir = File(tempDir, "src/commonMain/kotlin/com/example/browserapp").apply { mkdirs() }
                    File(srcDir, "BrowserMain.kt").writeText(
                        """
                        package com.example.browserapp
                        import com.nexustools.genericui.component.fragment.Fragment
                        import com.nexustools.genericui.component.fragment.MainAppFragment
                        import com.nexustools.genericui.ext.serviceworker.MainServiceWorker
                        import com.nexustools.genericui.ext.serviceworker.ServiceWorker
                        import com.nexustools.knode.codecs.BinaryValue
                        import com.nexustools.knode.codecs.BinaryCodec
                        import com.nexustools.knode.codecs.BinaryCodecRegistry

                        @MainAppFragment
                        class BrowserMain : Fragment()

                        @MainServiceWorker
                        class BrowserBgWorker : ServiceWorker()
                        """.trimIndent()
                    )

                    val project = ProjectBuilder.builder().withProjectDir(tempDir).withName("browser").build()
                    project.group = "com.example.browserapp"
                    project.pluginManager.apply("com.nexustools.genericui")
                    expect(project.tasks.findByName("bundleGenericUiWebViewProcess")).toBeNull()

                    val ext = project.extensions.getByType(GenericUiExtension::class.java)
                    ext.application.baseName = "browser"
                    ext.backends {
                        windows()
                        macos()
                        gtk()
                        kde()
                        swing { enabled = true }
                        web()
                        android()
                        ios()
                    }
                    ext.extensions {
                        serviceWorker()
                        webView()
                    }

                    val launcherOut = File(tempDir, "build/launchers")
                    val generated = GenericUiGenerateLaunchersTask.generateForProject(
                        projectDir = tempDir,
                        outputRootDir = launcherOut,
                        extension = ext,
                        projectGroup = project.group.toString()
                    )
                    val swingWorkerFile = generated.firstOrNull { it.name == "GeneratedSwingWebViewWorkerMain.kt" }
                    expect(swingWorkerFile).toBeNotNull(); if (swingWorkerFile == null) throw AssertionError("Expected swingWorkerFile to be non-null")
                    val swingWorkerSrc = swingWorkerFile.readText()
                    expect(swingWorkerSrc.contains("object GeneratedSwingWebViewWorkerMain")).toBe(true)
                    expect(swingWorkerSrc.contains("@JvmStatic")).toBe(true)
                    expect(swingWorkerSrc.contains("fun main(args: Array<String>)")).toBe(true)
                    expect(swingWorkerSrc.contains("com.example.browserapp.generated.GeneratedBinaryCodecRegistrar.registerAll()")).toBe(true)
                    expect(swingWorkerSrc.contains("com.nexustools.genericui.ext.svg.alien.SvgAlienExtension.register()")).toBe(true)
                    expect(swingWorkerSrc.contains("com.nexustools.genericui.ext.svg.webview.SvgWebViewExtension.register()")).toBe(true)
                    expect(swingWorkerSrc.contains("com.nexustools.genericui.ext.canvas2d.alien.Canvas2DAlienExtension.register()")).toBe(true)
                    expect(swingWorkerSrc.contains("com.nexustools.genericui.ext.canvas3d.alien.Canvas3DAlienExtension.register()")).toBe(false)
                    expect(swingWorkerSrc.contains("com.nexustools.genericui.ext.media.alien.MediaAlienExtension.register()")).toBe(false)
                    expect(swingWorkerSrc.contains("com.nexustools.genericui.ext.webview.desktop.process.WebViewWorkerMain.main(args)")).toBe(true)

                    val winWorkerFile = generated.firstOrNull { it.name == "GeneratedWindowsWebViewWorkerMain.kt" }
                    expect(winWorkerFile).toBeNotNull(); if (winWorkerFile == null) throw AssertionError("Expected winWorkerFile to be non-null")
                    val winWorkerSrc = winWorkerFile.readText()
                    expect(winWorkerSrc.contains("fun mainWebViewWorker(args: Array<String>)")).toBe(true)
                    expect(winWorkerSrc.contains("com.nexustools.genericui.ext.webview.desktop.process.WebViewWorkerMain.main(args)")).toBe(true)

                    expect(generated.any { it.name == "GeneratedSwingServiceWorkerMain.kt" }).toBe(true)
                    expect(generated.any { it.name == "GeneratedWindowsServiceWorkerMain.kt" }).toBe(true)
                    expect(generated.size).toEqual(generated.map { it.relativeTo(launcherOut).invariantSeparatorsPath }.distinct().size)

                    val swingDescriptor = File(launcherOut, "swing/kotlin/com/example/browserapp/generated/GeneratedSwingAppDescriptor.kt").readText()
                    expect(swingDescriptor.contains("\"webview.swing.workerMainClass\", \"com.example.browserapp.generated.GeneratedSwingWebViewWorkerMain\"")).toBe(true)
                    val winDescriptor = File(launcherOut, "windows/kotlin/com/example/browserapp/generated/GeneratedWindowsAppDescriptor.kt").readText()
                    expect(winDescriptor.contains("\"webview.desktop.workerBinaryBaseName\", \"browser-wv\"")).toBe(true)
                    val webDescriptor = File(launcherOut, "web/kotlin/com/example/browserapp/generated/GeneratedWebAppDescriptor.kt").readText()
                    expect(webDescriptor.contains("SystemAlienBootstrap")).toBe(false)
                    expect(webDescriptor.contains("SvgAlienExtension")).toBe(false)
                    expect(webDescriptor.contains("IpcExtension")).toBe(false)

                    val desktopCtx = ExtensionBuildContext(
                        projectRootDir = tempDir,
                        projectName = "browser",
                        appId = "com.example.browserapp",
                        appName = "Browser",
                        appVersion = "1.0.0",
                        baseName = "browser",
                        generatedPackageName = "com.example.browserapp.generated",
                        enabledExtensionModulePaths = ext.extensions.enabledExtensionModulePathsForTarget(GenericUiVariantScope.WINDOWS).toSet(),
                        extensionOptions = GenericUiGradlePlugin.buildPluginExtensionOptionsStatic(ext)
                    )
                    val contrib = WebViewExtensionContributor.contributeDesktop(desktopCtx)
                    expect(contrib).toBeNotNull(); if (contrib == null) throw AssertionError("Expected contrib to be non-null")
                    val secExe = contrib.secondaryExecutables.single()
                    expect(secExe.binaryBaseName).toEqual("browser-wv")
                    expect("browser-webview" in secExe.legacyBinaryBaseNames).toBe(true)
                    expect(secExe.entryPointFqn).toEqual("com.example.browserapp.generated.mainWebViewWorker")
                    expect(secExe.macosHelperBundleSuffix).toEqual("WebView")
                } finally {
                    tempDir.deleteRecursively()
                }

    }


    it("native shared library catalog plans libnjs so dylib and njs dll for njs klibs", timeoutMs = 30_000L) {

        val tempDir = Files.createTempDirectory("genericui-njs-shared-plan").toFile()
        try {
            fun fakeKlibDir(folderName: String, escapedUniqueName: String, depends: List<String>): File {
                val dir = File(tempDir, folderName)
                val manifest = File(dir, "default/manifest").apply { parentFile.mkdirs() }
                manifest.writeText(
                    buildString {
                        appendLine("unique_name=$escapedUniqueName")
                        if (depends.isNotEmpty()) {
                            appendLine("depends=${depends.joinToString(" ")}")
                        }
                        appendLine("native_targets=macos_arm64 macos_x64 linux_x64 linux_arm64 mingw_x64")
                    },
                    Charsets.UTF_8
                )
                return dir
            }

            val klibDirs = listOf(
                fakeKlibDir("njs-common", "com.nexustools.njs\\:common", emptyList()),
                fakeKlibDir("njs-native", "com.nexustools.njs\\:native", listOf("com.nexustools.njs:common"))
            )

            val expectedByTarget = mapOf(
                "linux_x64" to "libnjs.so",
                "macos_arm64" to "libnjs.dylib",
                "mingw_x64" to "njs.dll"
            )
            for ((target, expectedLib) in expectedByTarget) {
                val plan = GenericUiNativeSharedLibraryCatalog.planSharedLibraries(
                    libraryFiles = klibDirs,
                    konanTargetName = target,
                    backendVariant = "windows"
                )
                val njsGroup = plan.groupsOrdered.firstOrNull { it.groupId == GenericUiNativeSharedLibraryCatalog.NJS_GROUP_ID }
                expect(njsGroup).toBeNotNull(); if (njsGroup == null) throw AssertionError("Expected njsGroup to be non-null")
                expect(njsGroup.sharedLibraryFileName).toEqual(expectedLib)
                expect(njsGroup.klibs.map { it.uniqueName }.toSet()).toEqual(setOf("com.nexustools.njs:common", "com.nexustools.njs:native"))
            }
        } finally {
            tempDir.deleteRecursively()
        }

    }


    it("swing fat jar verifier enforces njs runtime and webview worker classes when required", timeoutMs = 30_000L) {

        val tempDir = Files.createTempDirectory("genericui-swing-njs-verify").toFile()
        try {
            val project = ProjectBuilder.builder().withProjectDir(tempDir).withName("swingVerify").build()
            val task = project.tasks.register(
                "verifySwingHelper",
                GenericUiPackageSwingJarTask::class.java
            ).get()

            fun writeSyntheticJar(jarFile: File, classNames: List<String>) {
                val manifest = Manifest().apply {
                    mainAttributes[Attributes.Name.MANIFEST_VERSION] = "1.0"
                    mainAttributes[Attributes.Name.MAIN_CLASS] = "com.example.AppMain"
                }
                JarOutputStream(FileOutputStream(jarFile), manifest).use { jos ->
                    for (fqcn in classNames) {
                        jos.putNextEntry(JarEntry("${fqcn.replace('.', '/')}.class"))
                        jos.write(byteArrayOf(0xCA.toByte(), 0xFE.toByte(), 0xBA.toByte(), 0xBE.toByte()))
                        jos.closeEntry()
                    }
                }
            }

            val baseRuntime = listOf(
                "com.example.AppMain",
                "com.nexustools.genericui.swing.SwingLauncher",
                "com.nexustools.genericui.swing.SwingNativeFactory",
                "com.nexustools.genericui.swing.SwingApplicationImpl",
                "com.nexustools.genericui.swing.SwingWindowImpl",
                "com.nexustools.genericui.core.GenericUI",
                "com.nexustools.genericui.component.fragment.Fragment",
                "kotlin.Unit"
            )
            val missingNjsJar = File(tempDir, "missing-njs.jar")
            writeSyntheticJar(missingNjsJar, baseRuntime)
            val webViewRequiredClasses = GenericUiExtensionContributorRegistry
                .collectRequiredSwingRuntimeClasses(setOf(":extensions:ui:webview"))
            val missingErr = (run { var caughtFailure1: GradleException? = null; try { task.verifySwingFatJar(
                    jarFile = missingNjsJar,
                    expectedMainClass = "com.example.AppMain",
                    requireGenericUiRuntimeClasses = true,
                    requiredCustomClasses = webViewRequiredClasses
                ) } catch (t: GradleException) { caughtFailure1 = t }; expect(caughtFailure1).toBeNotNull(); caughtFailure1!! })
            expect(missingErr.message.orEmpty().contains("com.nexustools.njs.runtime.Global")).toBe(true)
            expect(missingErr.message.orEmpty().contains("com.nexustools.njs.compiler.JavaTranspiler")).toBe(true)
            expect(missingErr.message.orEmpty().contains("WebViewWorkerMain")).toBe(true)

            val completeJar = File(tempDir, "complete-swing-webview.jar")
            writeSyntheticJar(
                completeJar,
                baseRuntime + listOf(
                    "com.nexustools.njs.runtime.Global",
                    "com.nexustools.njs.compiler.JavaTranspiler",
                    "com.nexustools.genericui.ext.webview.desktop.process.WebViewWorkerMain"
                )
            )
            task.verifySwingFatJar(
                jarFile = completeJar,
                expectedMainClass = "com.example.AppMain",
                requireGenericUiRuntimeClasses = true,
                requiredCustomClasses = webViewRequiredClasses
            )
        } finally {
            tempDir.deleteRecursively()
        }

    }


    it("webview lightweight defaults keep media and schema off until opted in and gpu enabled on desktop", timeoutMs = 30_000L) {

        val desktopBackends = GenericUiBackendsConfig().apply { allDesktop() }
        val androidOnlyBackends = GenericUiBackendsConfig().apply { android(true) }

        val webViewDefault = GenericUiExtensionsConfig().apply { webView() }
        expect(webViewDefault.isCommonSchemaEnabled()).toBe(false)
        expect(webViewDefault.isDesktopSchemaEnabled(desktopBackends)).toBe(false)
        expect(webViewDefault.isDesktopSchemaEnabled(androidOnlyBackends)).toBe(false)
        expect(webViewDefault.isAnySchemaEnabled(desktopBackends)).toBe(false)
        expect(webViewDefault.isAnySchemaEnabled(androidOnlyBackends)).toBe(false)

        val webViewWithMedia = GenericUiExtensionsConfig().apply {
            webView {
                enableMedia = true
            }
        }
        expect(webViewWithMedia.isDesktopSchemaEnabled(desktopBackends)).toBe(true)
        expect(webViewWithMedia.isAnySchemaEnabled(desktopBackends)).toBe(true)
        expect(webViewWithMedia.isAnySchemaEnabled(androidOnlyBackends)).toBe(false)

        val extDefaultWebView = GenericUiExtension().apply {
            backends.all()
            extensions.webView()
        }
        expect(GenericUiMultiplatformConfigurator.isMediaExtensionEnabled(extDefaultWebView)).toBe(false)
        expect(GenericUiMultiplatformConfigurator.isGpuExtensionEnabled(extDefaultWebView)).toBe(true)
        expect(GenericUiGradlePlugin.buildPluginExtensionOptionsStatic(extDefaultWebView)[
                ServiceWorkerExtensionContributor.OPTION_SCHEMA_ENABLED
            ]).toEqual("false")

        val extMediaWebView = GenericUiExtension().apply {
            backends.all()
            extensions.webView {
                enableMedia = true
            }
        }
        expect(GenericUiMultiplatformConfigurator.isMediaExtensionEnabled(extMediaWebView)).toBe(true)
        expect(GenericUiMultiplatformConfigurator.isGpuExtensionEnabled(extMediaWebView)).toBe(true)
        expect(GenericUiGradlePlugin.buildPluginExtensionOptionsStatic(extMediaWebView)[
                ServiceWorkerExtensionContributor.OPTION_SCHEMA_ENABLED
            ]).toEqual("true")

        val extAndroidOnlyMediaWebView = GenericUiExtension().apply {
            backends.android(true)
            extensions.webView {
                enableMedia = true
            }
        }
        expect(GenericUiGradlePlugin.buildPluginExtensionOptionsStatic(extAndroidOnlyMediaWebView)[
                ServiceWorkerExtensionContributor.OPTION_SCHEMA_ENABLED
            ]).toEqual("false")

        val extNoMediaOrGlWebView = GenericUiExtension().apply {
            backends.allDesktop()
            extensions.webView {
                enableMedia = false
                enableWebGL = false
                enableSvg = false
                enableGpuProcess = false
            }
        }
        expect(GenericUiMultiplatformConfigurator.isMediaExtensionEnabled(extNoMediaOrGlWebView)).toBe(false)
        expect(":extensions:graphics:svg" in extNoMediaOrGlWebView.extensions.enabledExtensionModulePathsForTarget(GenericUiVariantScope.WINDOWS)).toBe(false)
        expect(":extensions:graphics:gpuprocess" in extNoMediaOrGlWebView.extensions.enabledExtensionModulePathsForTarget(GenericUiVariantScope.WINDOWS)).toBe(false)
        // Desktop WebView always enables Alien -> Canvas2D -> ImageProcessing -> GPU even when WebGL/GpuProcess are disabled.
        expect(GenericUiMultiplatformConfigurator.isGpuExtensionEnabled(extNoMediaOrGlWebView)).toBe(true)

        val extSchemaOnlyDesktop = GenericUiExtension().apply {
            backends.allDesktop()
            extensions.schema(true)
        }
        expect(GenericUiMultiplatformConfigurator.isMediaExtensionEnabled(extSchemaOnlyDesktop)).toBe(false)
        expect(GenericUiMultiplatformConfigurator.isGpuExtensionEnabled(extSchemaOnlyDesktop)).toBe(false)

    }
}
