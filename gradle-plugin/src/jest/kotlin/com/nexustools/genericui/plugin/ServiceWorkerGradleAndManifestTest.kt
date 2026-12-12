package com.nexustools.genericui.plugin

import com.nexustools.genericui.plugin.spi.ExtensionBuildContext
import com.nexustools.genericui.plugin.spi.GenericUiExtensionContributorRegistry
import com.nexustools.genericui.plugin.spi.ServiceWorkerExtensionContributor
import com.nexustools.genericui.plugin.spi.ServiceWorkerMessageCodegen
import org.gradle.api.GradleException
import org.gradle.testfixtures.ProjectBuilder
import java.awt.image.BufferedImage
import java.io.File
import java.nio.file.Files
import javax.imageio.ImageIO
import com.nexustools.knode.jest.dsl.JestSuite
import com.nexustools.knode.jest.dsl.JestSuiteNode
import com.nexustools.knode.jest.dsl.jestSuite

private fun writePngFile(file: File, argbColor: Int) {
    file.parentFile?.mkdirs()
    val img = BufferedImage(4, 4, BufferedImage.TYPE_INT_ARGB)
    for (y in 0 until 4) {
        for (x in 0 until 4) {
            img.setRGB(x, y, argbColor)
        }
    }
    ImageIO.write(img, "PNG", file)
}
private fun createBasicAppExtension(enableServiceWorker: Boolean = true): GenericUiExtension {
    val ext = GenericUiExtension().apply {
        app.id = "com.example.swapp"
        app.name = "SwApp"
        app.version = "1.2.3"
        app.packageName = "com.example.swapp"
        application.baseName = "swapp"
        backends.windowsEnabled = true
        backends.macosEnabled = true
        backends.swingConfig.enabled = true
        backends.androidEnabled = true
        backends.iosEnabled = true
        backends.webEnabled = true
        if (enableServiceWorker) {
            extensions.serviceWorker(true)
        }
    }
    return ext
}

@JestSuite
val serviceWorkerGradleAndManifestSuite: JestSuiteNode = jestSuite("ServiceWorkerGradleAndManifestTest") {

    it("extensionsDslCatalogAndLibraryMappingRegisterServiceWorkerCleanly", timeoutMs = 30_000L) {

        val registry = com.nexustools.genericui.plugin.spi.GenericUiExtensionContributorRegistry
        val emittableDescriptors = registry.allDescriptors().filter { it.emitModuleDependency }
        expect(emittableDescriptors.size + GenericUiGradlePlugin.CORE_MODULE_PATHS.size).toEqual(91)
        for (modPath in listOf(
            ":extensions:system:notifications",
            ":extensions:system:notifications:webview",
            ":extensions:system:servicenotifications",
            ":extensions:system:serviceworker",
            ":extensions:system:serviceworker:webview",
            ":extensions:system:pushnotifications:webview",
            ":extensions:game:gamepad:webview",
            ":extensions:media:text2speech:webview",
            ":extensions:ui:webview:location",
            ":extensions:ui:webview:bluetooth",
            ":extensions:ui:webview:usb",
            ":extensions:media:capture",
            ":extensions:media:capture:webview",
            ":extensions:media:speech2text",
            ":extensions:media:speech2text:webview",
            ":extensions:ui:webview:webrtc",
            ":extensions:graphics:xr",
            ":extensions:graphics:xr:webview",
            ":extensions:ui:webview:webauthn",
            ":extensions:system:payments",
            ":extensions:system:payments:webview"
        )) {
            expect(registry.descriptorFor(modPath)).toBeNotNull()
        }
        expect(registry.descriptorFor(":extensions:system:serviceworker:dsl")).toBeNull()
        expect(registry.descriptorFor(":extensions:system:ipc")).toBeNull()
        expect(registry.descriptorFor(":extensions:network:webrtc")).toBeNull()
        expect(registry.descriptorFor(":extensions:device:location")).toBeNull()
        expect(registry.descriptorFor(":extensions:device:bluetooth")).toBeNull()
        expect(registry.descriptorFor(":extensions:device:usb")).toBeNull()
        expect(registry.descriptorFor(":extensions:system:webauthn")).toBeNull()
        expect(ServiceWorkerExtensionContributor.dslModulePath).toBeNull()
        expect(GenericUiNativeSharedLibraryCatalog.classifyKlibGroup(
                uniqueName = "com.nexustools.genericui.extensions.system:serviceworker",
                konanTargetName = "mingw_x64",
                backendVariant = "windows"
            )).toEqual("genericui-ext-serviceworker")
        expect(GenericUiNativeSharedLibraryCatalog.classifyKlibGroup(
                uniqueName = "com.nexustools.knode.extensions:ipc",
                konanTargetName = "mingw_x64",
                backendVariant = "windows"
            )).toEqual("knode-ext-ipc")

        val config = GenericUiExtensionsConfig()
        config.serviceWorker {
            autostart = true
            trayIcon = "src/commonMain/resources/tray.png"
            openWindowOnLaunch = false
            androidForegroundServiceType = "mediaPlayback|dataSync"
            androidSpecialUseFgsSubtype = "Custom media sync"
        }
        expect(config.serviceWorkerEnabled).toBe(true)
        expect(config.serviceWorkerConfig.autostart).toBe(true)
        expect(config.serviceWorkerConfig.trayIcon).toEqual("src/commonMain/resources/tray.png")
        expect(config.serviceWorkerConfig.openWindowOnLaunch).toBe(false)
        expect(config.serviceWorkerConfig.androidForegroundServiceType).toEqual("mediaPlayback|dataSync")
        expect(config.extensionOptions["serviceWorker.autostart"]).toEqual("true")
        expect(config.extensionOptions["serviceWorker.trayIcon"]).toEqual("src/commonMain/resources/tray.png")
        expect(config.extensionOptions["serviceWorker.openWindowOnLaunch"]).toEqual("false")
        expect(config.extensionOptions["serviceWorker.androidForegroundServiceType"]).toEqual("mediaPlayback|dataSync")
        expect(":extensions:system:serviceworker" in config.enabledExtensionModulePaths()).toBe(true)

        val allConfig = GenericUiExtensionsConfig().apply { enableAll() }
        expect(allConfig.serviceWorkerEnabled).toBe(true)
        expect(":extensions:system:serviceworker" in allConfig.enabledExtensionModulePaths()).toBe(true)

    }


    it("zeroDefaultFootprintWhenNoMainServiceWorkerExists", timeoutMs = 60_000L) {

        val tempDir = Files.createTempDirectory("genericui-sw-zero").toFile()
        try {
            val commonDir = File(tempDir, "src/commonMain/kotlin/com/example/zero").apply { mkdirs() }
            File(commonDir, "MainFrag.kt").writeText(
                """
                package com.example.zero
                import com.nexustools.genericui.component.fragment.Fragment
                import com.nexustools.genericui.component.fragment.MainAppFragment

                @MainAppFragment
                class MainFrag : Fragment()
                """.trimIndent()
            )
            val ext = createBasicAppExtension(enableServiceWorker = true)
            val extContext = ExtensionBuildContext(
                projectRootDir = tempDir,
                projectName = "zeroapp",
                appId = ext.app.id,
                appName = ext.app.name,
                appVersion = ext.app.version,
                baseName = ext.application.baseName,
                generatedPackageName = "com.example.zero.generated",
                enabledExtensionModulePaths = ext.extensions.enabledExtensionModulePaths().toSet(),
                discoveredFragments = GenericUiFragmentScanner.scanProject(tempDir),
                discoveredSymbols = emptyList(),
                extensionOptions = GenericUiGradlePlugin.buildPluginExtensionOptionsStatic(ext)
            )

            expect(ServiceWorkerExtensionContributor.contributeAndroid(extContext, null)).toBeNull()
            expect(ServiceWorkerExtensionContributor.contributeDesktop(extContext)).toBeNull()
            expect(ServiceWorkerExtensionContributor.contributeWebServiceWorker(extContext)).toBeNull()
            expect(ServiceWorkerExtensionContributor.contributeAppleMobile(extContext)).toBeNull()

            val manifestOut = GenericUiAndroidManifestXmlGenerator.generate(
                appId = ext.app.id,
                appName = ext.app.name,
                appVersion = ext.app.version,
                model = GenericUiAndroidManifestModel(),
                fragments = extContext.discoveredFragments,
                enabledExtensionModulePaths = ext.extensions.enabledExtensionModulePaths(),
                projectRootDir = tempDir,
                discoveredSymbols = emptyList(),
                extensionOptions = extContext.extensionOptions
            )
            expect(manifestOut.manifestXml.contains("<service")).toBe(false)
            expect(manifestOut.manifestXml.contains("GeneratedAndroidServiceWorkerBootReceiver")).toBe(false)
            expect(manifestOut.manifestXml.contains("FOREGROUND_SERVICE")).toBe(false)
            expect(manifestOut.manifestXml.contains("POST_NOTIFICATIONS")).toBe(false)
            expect(manifestOut.manifestXml.contains("RECEIVE_BOOT_COMPLETED")).toBe(false)

            val launcherOut = File(tempDir, "build/launchers")
            val generatedLaunchers = GenericUiGenerateLaunchersTask.generateForProject(
                projectDir = tempDir,
                outputRootDir = launcherOut,
                extension = ext
            )
            expect(generatedLaunchers.any { it.name.contains("ServiceWorkerMain") }).toBe(false)
            val winMain = File(launcherOut, "windows/kotlin/com/example/swapp/generated/GeneratedWindowsLauncherMain.kt")
                .readText(Charsets.UTF_8)
            expect(winMain.contains("prepareDesktopMainLaunch")).toBe(false)
            val webMain = File(launcherOut, "web/kotlin/com/example/swapp/generated/GeneratedWebLauncherMain.kt")
                .readText(Charsets.UTF_8)
            expect(webMain.contains("isWorkerGlobalScope")).toBe(false)

            // Web distribution with manifestEnabled=true but no @MainServiceWorker must emit ZERO .sw.js/.sw.wasm
            val webDistOut = File(tempDir, "build/dist/web")
            val buildJsDir = File(tempDir, "build/dist/js/productionExecutable").apply { mkdirs() }
            File(buildJsDir, "swapp.js").writeText("console.log('main app');", Charsets.UTF_8)
            val buildWasmDir = File(tempDir, "build/dist/wasmJs/productionExecutable").apply { mkdirs() }
            File(buildWasmDir, "swapp.wasm").writeBytes(byteArrayOf(0x00, 0x61, 0x73, 0x6d))

            val project = ProjectBuilder.builder().withProjectDir(tempDir).build()
            val webTask = project.tasks.register("packageWebTest", GenericUiWebDistributionTask::class.java).get()
            webTask.projectRootPath.set(tempDir.absolutePath)
            webTask.projectBuildPath.set(File(tempDir, "build").absolutePath)
            webTask.baseName.set("swapp")
            webTask.appName.set("SwApp")
            webTask.manifestEnabled.set(true)
            webTask.allowInstallAsWebApp.set(false)
            webTask.serviceWorkerEnabled.set(false)
            webTask.serviceWorkerBinaryBaseNames.set(emptyList())
            webTask.outputDirectory.set(webDistOut)
            webTask.packageWebDistribution()

            expect(File(webDistOut, "serviceworker.js").isFile).toBe(true)
            expect(File(webDistOut, "swapp.sw.js").exists()).toBe(false)
            expect(File(webDistOut, "swapp.sw.wasm").exists()).toBe(false)
            expect(File(webDistOut, "serviceworker.js").readText().contains("const SW_WASM_BASES = [];")).toBe(true)
        } finally {
            tempDir.deleteRecursively()
        }

    }


    it("compileTimeValidationRejectsMultipleWorkersBadBaseClassOrMissingNoArgConstructor", timeoutMs = 60_000L) {

        val scanSpecs = GenericUiExtensionContributorRegistry.allAnnotationScanSpecs(
            setOf(":extensions:system:serviceworker")
        )

        fun scanAndValidate(files: Map<String, String>, enabledBackends: String = "windows,android") {
            val dir = Files.createTempDirectory("genericui-sw-val").toFile()
            try {
                for ((rel, content) in files) {
                    val f = File(dir, rel).apply { parentFile?.mkdirs() }
                    f.writeText(content, Charsets.UTF_8)
                }
                val symbols = GenericUiFragmentScanner.scanProjectSymbols(dir, scanSpecs)
                val ctx = ExtensionBuildContext(
                    projectRootDir = dir,
                    projectName = "val",
                    appId = "com.example.val",
                    appName = "ValApp",
                    appVersion = "1.0.0",
                    baseName = "val",
                    generatedPackageName = "com.example.val.generated",
                    enabledExtensionModulePaths = setOf(":extensions:system:serviceworker"),
                    discoveredSymbols = symbols,
                    extensionOptions = mapOf(ServiceWorkerExtensionContributor.OPTION_ENABLED_BACKENDS to enabledBackends)
                )
                GenericUiExtensionContributorRegistry.validateActiveContributors(ctx, symbols)
            } finally {
                dir.deleteRecursively()
            }
        }

        // 1. Two common @MainServiceWorker classes fail with GradleException
        var caughtFailure1: Throwable? = null
        try {
            scanAndValidate(
                mapOf(
                    "src/commonMain/kotlin/a/WorkerA.kt" to """
                        package a
                        import com.nexustools.genericui.ext.serviceworker.MainServiceWorker
                        import com.nexustools.genericui.ext.serviceworker.ServiceWorker
                        @MainServiceWorker class WorkerA : ServiceWorker()
                    """.trimIndent(),
                    "src/commonMain/kotlin/a/WorkerB.kt" to """
                        package a
                        import com.nexustools.genericui.ext.serviceworker.MainServiceWorker
                        import com.nexustools.genericui.ext.serviceworker.ServiceWorker
                        @MainServiceWorker class WorkerB : ServiceWorker()
                    """.trimIndent()
                )
            )
        } catch (t: Throwable) {
            caughtFailure1 = t
        }
        expect(caughtFailure1 is GradleException).toBe(true)

        // 2. Does not extend ServiceWorker -> GradleException
        var caughtFailure2: Throwable? = null
        try {
            scanAndValidate(
                mapOf(
                    "src/commonMain/kotlin/a/BadBaseWorker.kt" to """
                        package a
                        import com.nexustools.genericui.ext.serviceworker.MainServiceWorker
                        @MainServiceWorker class BadBaseWorker
                    """.trimIndent()
                )
            )
        } catch (t: Throwable) {
            caughtFailure2 = t
        }
        expect(caughtFailure2 is GradleException).toBe(true)

        // 3. Missing zero-arg / all-default constructor -> GradleException
        var caughtFailure3: Throwable? = null
        try {
            scanAndValidate(
                mapOf(
                    "src/commonMain/kotlin/a/ArgWorker.kt" to """
                        package a
                        import com.nexustools.genericui.ext.serviceworker.MainServiceWorker
                        import com.nexustools.genericui.ext.serviceworker.ServiceWorker
                        @MainServiceWorker class ArgWorker(val required: String) : ServiceWorker()
                    """.trimIndent()
                )
            )
        } catch (t: Throwable) {
            caughtFailure3 = t
        }
        expect(caughtFailure3 is GradleException).toBe(true)

        // 4. Target-scoped workers for disjoint targets pass validation and resolve distinctly!
        scanAndValidate(
            mapOf(
                "src/commonMain/kotlin/a/AndroidOnlyWorker.kt" to """
                    package a
                    import com.nexustools.genericui.enums.system.AppTarget
                    import com.nexustools.genericui.ext.serviceworker.MainServiceWorker
                    import com.nexustools.genericui.ext.serviceworker.ServiceWorker
                    @MainServiceWorker(targets = [AppTarget.ANDROID])
                    class AndroidOnlyWorker(val tag: String = "ok") : ServiceWorker()
                """.trimIndent(),
                "src/commonMain/kotlin/a/WindowsOnlyWorker.kt" to """
                    package a
                    import com.nexustools.genericui.enums.system.AppTarget
                    import com.nexustools.genericui.ext.serviceworker.MainServiceWorker
                    import com.nexustools.genericui.ext.serviceworker.ServiceWorker
                    @MainServiceWorker(targets = [AppTarget.WINDOWS])
                    class WindowsOnlyWorker : ServiceWorker()
                """.trimIndent()
            )
        )

    }


    it("messageCodegenEmitsOnePublicTypePerFileWithNestedEnumsListsMapsAndNullables", timeoutMs = 60_000L) {

        val tempDir = Files.createTempDirectory("genericui-sw-codegen").toFile()
        try {
            val srcDir = File(tempDir, "src/commonMain/kotlin/com/example/msgs").apply { mkdirs() }
            File(srcDir, "Priority.kt").writeText(
                """
                package com.example.msgs
                enum class Priority { LOW, HIGH }
                """.trimIndent()
            )
            File(srcDir, "Attachment.kt").writeText(
                """
                package com.example.msgs
                import com.nexustools.genericui.ext.serviceworker.ServiceWorkerMessage
                @ServiceWorkerMessage
                data class Attachment(val path: String, val sizeBytes: Long)
                """.trimIndent()
            )
            File(srcDir, "UploadTaskMsg.kt").writeText(
                """
                package com.example.msgs
                import com.nexustools.genericui.ext.serviceworker.ServiceWorkerMessage
                @ServiceWorkerMessage
                data class UploadTaskMsg(
                    val id: Int,
                    val title: String,
                    val note: String? = null,
                    val progress: Float = 0f,
                    val duration: Double = 1.5,
                    val urgent: Boolean = false,
                    val priority: Priority = Priority.LOW,
                    val tags: List<String> = emptyList(),
                    val headers: Map<String, Int> = emptyMap(),
                    val attachment: Attachment? = null
                )
                """.trimIndent()
            )

            val outDir = File(tempDir, "build/generated/serviceworker")
            val generated = ServiceWorkerMessageCodegen.generateCodecSources(
                sourceDirectories = listOf(File(tempDir, "src/commonMain/kotlin")),
                outputDirectory = outDir,
                registrarPackageName = "com.example.generated"
            )
            expect(generated.size).toEqual(3)
            val attachmentCodec = generated.first { it.name == "AttachmentServiceWorkerCodec.kt" }
            val uploadCodec = generated.first { it.name == "UploadTaskMsgServiceWorkerCodec.kt" }
            val registrar = generated.first { it.name == "GeneratedServiceWorkerCodecRegistrar.kt" }

            // Strict 1 public top-level declaration per generated file
            val topLevelDecls = Regex("""(?m)^(?:public\s+)?(?:object|class|interface|enum\s+class)\s+""")
            for (f in generated) {
                val txt = f.readText(Charsets.UTF_8)
                expect(topLevelDecls.findAll(txt).count()).toEqual(1)
                expect(txt.contains("::class.java")).toBe(false)
            }

            val uploadSrc = uploadCodec.readText(Charsets.UTF_8)
            expect(uploadSrc.contains("AttachmentServiceWorkerCodec.encode")).toBe(true)
            expect(uploadSrc.contains("com.example.msgs.Priority.entries.firstOrNull")).toBe(true)
            expect(uploadSrc.contains("it.isArray")).toBe(true)
            expect(uploadSrc.contains("it.isMap || it.isObject")).toBe(true)

            val registrarSrc = registrar.readText(Charsets.UTF_8)
            expect(registrarSrc.contains("ServiceWorkerCodecRegistry.register(com.example.msgs.AttachmentServiceWorkerCodec)")).toBe(true)
            expect(registrarSrc.contains("ServiceWorkerCodecRegistry.register(com.example.msgs.UploadTaskMsgServiceWorkerCodec)")).toBe(true)
            expect(attachmentCodec.exists()).toBe(true)
        } finally {
            tempDir.deleteRecursively()
        }

    }


    it("androidDesktopWebAndIosGenerationRespectAllFlagsAndZeroIosSimulation", timeoutMs = 60_000L) {

        val tempDir = Files.createTempDirectory("genericui-sw-full").toFile()
        try {
            val commonDir = File(tempDir, "src/commonMain/kotlin/com/example/swapp").apply { mkdirs() }
            File(commonDir, "AppFrag.kt").writeText(
                """
                package com.example.swapp
                import com.nexustools.genericui.component.fragment.Fragment
                import com.nexustools.genericui.component.fragment.MainAppFragment
                @MainAppFragment
                class AppFrag : Fragment()
                """.trimIndent()
            )
            File(commonDir, "BackgroundWorker.kt").writeText(
                """
                package com.example.swapp
                import com.nexustools.genericui.ext.serviceworker.MainServiceWorker
                import com.nexustools.genericui.ext.serviceworker.ServiceWorker
                @MainServiceWorker
                class BackgroundWorker : ServiceWorker()
                """.trimIndent()
            )

            // Distinct PNGs for app icon vs trayIcon
            val appIconFile = File(tempDir, "src/commonMain/resources/app_icon.png")
            val trayIconFile = File(tempDir, "src/commonMain/resources/custom_tray.png")
            writePngFile(appIconFile, 0xFF112233.toInt())
            writePngFile(trayIconFile, 0xFF44CC55.toInt())

            val ext = createBasicAppExtension(enableServiceWorker = true).apply {
                application.desktop.icon = "src/commonMain/resources/app_icon.png"
                extensions.serviceWorker {
                    autostart = false
                    trayIcon = "src/commonMain/resources/custom_tray.png"
                    openWindowOnLaunch = false
                    androidForegroundServiceType = "mediaPlayback|dataSync"
                }
            }
            val scanSpecs = GenericUiExtensionContributorRegistry.allAnnotationScanSpecs(
                ext.extensions.enabledExtensionModulePaths().toSet(),
                tempDir
            )
            val discoveredFrags = GenericUiFragmentScanner.scanProject(tempDir)
            val discoveredSyms = GenericUiFragmentScanner.scanProjectSymbols(tempDir, scanSpecs)
            val extOptions = GenericUiGradlePlugin.buildPluginExtensionOptionsStatic(ext)
            val extCtx = ExtensionBuildContext(
                projectRootDir = tempDir,
                projectName = "swapp",
                appId = ext.app.id,
                appName = ext.app.name,
                appVersion = ext.app.version,
                baseName = ext.application.baseName,
                generatedPackageName = "com.example.swapp.generated",
                enabledExtensionModulePaths = ext.extensions.enabledExtensionModulePaths().toSet(),
                discoveredFragments = discoveredFrags,
                discoveredSymbols = discoveredSyms,
                extensionOptions = extOptions
            )

            // 1. Android with autostart=false: mediaPlayback|dataSync permissions & service, NO BOOT_COMPLETED
            val androidOff = GenericUiAndroidManifestXmlGenerator.generate(
                appId = ext.app.id,
                appName = ext.app.name,
                appVersion = ext.app.version,
                model = GenericUiAndroidManifestModel(),
                fragments = discoveredFrags,
                enabledExtensionModulePaths = ext.extensions.enabledExtensionModulePaths(),
                projectRootDir = tempDir,
                discoveredSymbols = discoveredSyms,
                extensionOptions = extOptions
            )
            expect(androidOff.manifestXml.contains("android.permission.FOREGROUND_SERVICE")).toBe(true)
            expect(androidOff.manifestXml.contains("android.permission.POST_NOTIFICATIONS")).toBe(true)
            expect(androidOff.manifestXml.contains("android.permission.FOREGROUND_SERVICE_MEDIA_PLAYBACK")).toBe(true)
            expect(androidOff.manifestXml.contains("android.permission.FOREGROUND_SERVICE_DATA_SYNC")).toBe(true)
            expect(androidOff.manifestXml.contains("android:name=\".GeneratedAndroidServiceWorkerService\"")).toBe(true)
            expect(androidOff.manifestXml.contains("android:foregroundServiceType=\"mediaPlayback|dataSync\"")).toBe(true)
            expect(androidOff.manifestXml.contains("RECEIVE_BOOT_COMPLETED")).toBe(false)
            expect(androidOff.manifestXml.contains("GeneratedAndroidServiceWorkerBootReceiver")).toBe(false)

            // 2. Android with autostart=true + specialUse: emits BOOT_COMPLETED, BootReceiver, and PROPERTY_SPECIAL_USE_FGS_SUBTYPE
            ext.extensions.serviceWorker {
                autostart = true
                trayIcon = "src/commonMain/resources/custom_tray.png"
                openWindowOnLaunch = false
                androidForegroundServiceType = "specialUse"
            }
            val autostartOpts = GenericUiGradlePlugin.buildPluginExtensionOptionsStatic(ext)
            val androidOn = GenericUiAndroidManifestXmlGenerator.generate(
                appId = ext.app.id,
                appName = ext.app.name,
                appVersion = ext.app.version,
                model = GenericUiAndroidManifestModel(),
                fragments = discoveredFrags,
                enabledExtensionModulePaths = ext.extensions.enabledExtensionModulePaths(),
                projectRootDir = tempDir,
                discoveredSymbols = discoveredSyms,
                extensionOptions = autostartOpts
            )
            expect(androidOn.manifestXml.contains("android.permission.RECEIVE_BOOT_COMPLETED")).toBe(true)
            expect(androidOn.manifestXml.contains("android.permission.FOREGROUND_SERVICE_SPECIAL_USE")).toBe(true)
            expect(androidOn.manifestXml.contains("android.app.PROPERTY_SPECIAL_USE_FGS_SUBTYPE")).toBe(true)
            expect(androidOn.manifestXml.contains("android:name=\".GeneratedAndroidServiceWorkerBootReceiver\"")).toBe(true)

            val androidContribOn = ServiceWorkerExtensionContributor.contributeAndroid(
                extCtx.copy(extensionOptions = autostartOpts),
                null
            )
            expect(androidContribOn).toBeNotNull(); if (androidContribOn == null) throw AssertionError("Expected androidContribOn to be non-null")
            expect(androidContribOn.generatedSources.any { it.relativeFilePath.endsWith("GeneratedAndroidServiceWorkerService.kt") }).toBe(true)
            expect(androidContribOn.generatedSources.any { it.relativeFilePath.endsWith("GeneratedAndroidServiceWorkerBootReceiver.kt") }).toBe(true)

            val androidActOut = File(tempDir, "build/android-activities-check")
            val androidConfig = GenericUiResolvedVariantConfig(
                targetScope = GenericUiVariantScope.ANDROID,
                appId = ext.app.id,
                appName = ext.app.name,
                appVersion = ext.app.version,
                packageName = ext.app.packageName
            )
            GenericUiGenerateAndroidActivitiesTask.generateAndroidActivities(
                outputDir = androidActOut,
                discoveredFragments = discoveredFrags,
                resolvedConfig = androidConfig,
                enabledExtensionModulePaths = ext.extensions.enabledExtensionModulePaths(),
                projectRootDir = tempDir,
                extensionOptions = autostartOpts
            )
            val swServiceFile = File(androidActOut, "com/example/swapp/GeneratedAndroidServiceWorkerService.kt")
            expect(swServiceFile.isFile).toBe(true)
            val swServiceSrc = swServiceFile.readText(Charsets.UTF_8)
            expect(swServiceSrc.contains("com.example.swapp.generated.GeneratedServiceWorkerCodecRegistrar.registerAll()")).toBe(true)
            expect(swServiceSrc.contains("com.example.swapp.GeneratedServiceWorkerCodecRegistrar.registerAll()")).toBe(false)

            val wiredProject = ProjectBuilder.builder().withProjectDir(tempDir).build()
            wiredProject.plugins.apply("com.nexustools.genericui")
            val wiredExt = wiredProject.extensions.getByType(GenericUiExtension::class.java)
            wiredExt.app.id = "com.example.swapp"
            wiredExt.app.packageName = "com.example.swapp"
            wiredExt.backends.android(true)
            wiredExt.extensions.serviceWorker(true)
            val wiredActTask = wiredProject.tasks.getByName("generateGenericUiAndroidActivities") as GenericUiGenerateAndroidActivitiesTask
            val wiredManifestTask = wiredProject.tasks.getByName("generateGenericUiAndroidManifest") as GenericUiGenerateAndroidManifestTask
            expect(wiredActTask.sourceFiles.files.any { it.name == "BackgroundWorker.kt" }).toBe(true)
            expect(wiredManifestTask.sourceFiles.files.any { it.name == "AppFrag.kt" }).toBe(true)
            expect(wiredActTask.generatedRegistrarPackageName.get()).toEqual("com.example.swapp.generated")

            // 3. Desktop secondary binary + autostart + trayIcon unwrapped precedence + openWindowOnLaunch=false check
            val desktopContrib = ServiceWorkerExtensionContributor.contributeDesktop(
                extCtx.copy(extensionOptions = autostartOpts)
            )
            expect(desktopContrib).toBeNotNull(); if (desktopContrib == null) throw AssertionError("Expected desktopContrib to be non-null")
            expect(desktopContrib.secondaryExecutables.map { it.binaryBaseName }).toEqual(listOf("swapp-sw"))
            expect(desktopContrib.secondaryExecutables.single().windowsSubsystem).toEqual("windows")
            expect(desktopContrib.secondaryExecutables.single().macosHelperBundleSuffix).toEqual("Service Worker")
            expect(desktopContrib.secondaryExecutables.single().macosHelperBundleIdSuffix).toEqual("serviceworker")
            expect(desktopContrib.secondaryExecutables.single().macosHelperLsUiElement).toBe(true)
            expect(desktopContrib.autostartEntries.size).toEqual(1)
            expect(desktopContrib.autostartEntries.single().executableName).toEqual("swapp-sw")
            expect(desktopContrib.autostartEntries.single().macosHelperBundleSuffix).toEqual("Service Worker")
            expect(desktopContrib.generatedSources.any { it.relativeFilePath.endsWith("GeneratedSwingServiceWorkerMain.kt") }).toBe(true)

            val project = ProjectBuilder.builder().withProjectDir(tempDir).build()
            val desktopOut = File(tempDir, "build/desktop-res")
            val desktopTask = project.tasks.register("desktopResTest", GenericUiDesktopResourceTask::class.java).get()
            desktopTask.projectRootPath.set(tempDir.absolutePath)
            desktopTask.baseName.set("swapp")
            desktopTask.appName.set("SwApp")
            desktopTask.appId.set("com.example.swapp")
            desktopTask.appVersion.set("1.2.3")
            desktopTask.vendor.set("Example")
            desktopTask.fallbackIconPath.set("src/commonMain/resources/app_icon.png")
            desktopTask.embedWindowsResources.set(false)
            desktopTask.macMinimumSystemVersion.set("12.0")
            desktopTask.macCategory.set("public.app-category.utilities")
            desktopTask.macHighResolutionCapable.set(true)
            desktopTask.linuxCategories.set("Utility;")
            desktopTask.linuxTerminal.set(false)
            desktopTask.customResourceEntries.set(emptyMap())
            desktopTask.enabledExtensionModulePaths.set(ext.extensions.enabledExtensionModulePaths())
            desktopTask.extensionOptions.set(autostartOpts)
            desktopTask.outputDirectory.set(desktopOut)
            desktopTask.generateDesktopResources()

            val stagedMacTrayIcon = File(desktopOut, "macos/tray_icon.png")
            expect(stagedMacTrayIcon.isFile).toBe(true)
            val stagedTrayImg = ImageIO.read(stagedMacTrayIcon)
            expect(stagedTrayImg.getRGB(0, 0)).toEqual(0xFF44CC55.toInt())
            expect(stagedTrayImg.getRGB(stagedTrayImg.width / 2, stagedTrayImg.height / 2)).toEqual(0xFF44CC55.toInt())

            // Launchers check: Desktop openWindowOnLaunch=false hook, Web worker branch, iOS zero-simulation
            val launchersDir = File(tempDir, "build/launchers-on")
            GenericUiGenerateLaunchersTask.generateForProject(tempDir, launchersDir, ext)
            val winMain = File(launchersDir, "windows/kotlin/com/example/swapp/generated/GeneratedWindowsLauncherMain.kt")
                .readText(Charsets.UTF_8)
            expect(winMain.contains("ServiceWorkerExtension.configure")).toBe(true)
            expect(winMain.contains("openWindowOnLaunch = false")).toBe(true)
            expect(winMain.contains("workerBinaryBaseName = \"swapp-sw\"")).toBe(true)
            expect(winMain.contains("prepareDesktopMainLaunch(args)")).toBe(true)

            val swingWorkerMain = File(launchersDir, "swing/kotlin/com/example/swapp/generated/GeneratedSwingServiceWorkerMain.kt")
                .readText(Charsets.UTF_8)
            expect(swingWorkerMain.contains("@file:JvmName(\"GeneratedSwingServiceWorkerMain\")")).toBe(true)
            expect(swingWorkerMain.contains("BackgroundWorker()")).toBe(true)

            val webMain = File(launchersDir, "web/kotlin/com/example/swapp/generated/GeneratedWebLauncherMain.kt")
                .readText(Charsets.UTF_8)
            expect(webMain.contains("WebWorkerGlobalBridge.isWorkerGlobalScope")).toBe(true)
            expect(webMain.contains("ServiceWorkerExtension.ensureStarted()")).toBe(true)

            val iosDescriptor = File(launchersDir, "ios/kotlin/com/example/swapp/generated/GeneratedIosAppDescriptor.kt")
                .readText(Charsets.UTF_8)
            expect(iosDescriptor.contains("ServiceWorkerExtension.install")).toBe(false)
            expect(iosDescriptor.contains("registerWorkerFactory")).toBe(false)
            val iosMain = File(launchersDir, "ios/kotlin/com/example/swapp/generated/GeneratedIosLauncherMain.kt")
                .readText(Charsets.UTF_8)
            expect(iosMain.contains("ServiceWorkerExtension")).toBe(false)

            // 4. Web distribution with @MainServiceWorker on Web emits swapp.sw.js, swapp.sw.wasm, and SW_WASM_BASES
            val webDistOut = File(tempDir, "build/dist-with-sw/web")
            val buildJsDir = File(tempDir, "build/dist/js/productionExecutable").apply { mkdirs() }
            File(buildJsDir, "swapp.js").writeText("console.log('boot swapp.wasm');", Charsets.UTF_8)
            val buildWasmDir = File(tempDir, "build/dist/wasmJs/productionExecutable").apply { mkdirs() }
            File(buildWasmDir, "swapp.wasm").writeBytes(byteArrayOf(0x00, 0x61, 0x73, 0x6d))

            val webTask = project.tasks.register("packageWebWithSw", GenericUiWebDistributionTask::class.java).get()
            webTask.projectRootPath.set(tempDir.absolutePath)
            webTask.projectBuildPath.set(File(tempDir, "build").absolutePath)
            webTask.baseName.set("swapp")
            webTask.appName.set("SwApp")
            webTask.manifestEnabled.set(false)
            webTask.allowInstallAsWebApp.set(false)
            webTask.serviceWorkerEnabled.set(true)
            webTask.serviceWorkerBinaryBaseNames.set(listOf("swapp"))
            webTask.outputDirectory.set(webDistOut)
            webTask.packageWebDistribution()

            val swWasm = File(webDistOut, "swapp.sw.wasm")
            val swJs = File(webDistOut, "swapp.sw.js")
            val rootSw = File(webDistOut, "serviceworker.js")
            expect(swWasm.isFile).toBe(true)
            expect(swJs.isFile).toBe(true)
            expect(swJs.readText().contains("swapp.sw.wasm")).toBe(true)
            val rootSwTxt = rootSw.readText()
            expect(rootSwTxt.contains("const SW_WASM_BASES = [\"swapp\"];")).toBe(true)
            expect(rootSwTxt.contains("importScripts(\"./\" + SW_WASM_BASES[i] + \".sw.js\")")).toBe(true)
        } finally {
            tempDir.deleteRecursively()
        }

    }


    it("desktopDistributionsIncludeAndStageSecondaryServiceWorkerExecutables", timeoutMs = 60_000L) {

        val tempDir = Files.createTempDirectory("genericui-sw-desktop-dist").toFile()
        try {
            val commonDir = File(tempDir, "src/commonMain/kotlin/com/example/swdist").apply { mkdirs() }
            File(commonDir, "AppFrag.kt").writeText(
                """
                package com.example.swdist
                import com.nexustools.genericui.component.fragment.Fragment
                import com.nexustools.genericui.component.fragment.MainAppFragment
                @MainAppFragment
                class AppFrag : Fragment()
                """.trimIndent()
            )
            File(commonDir, "DistWorker.kt").writeText(
                """
                package com.example.swdist
                import com.nexustools.genericui.ext.serviceworker.MainServiceWorker
                import com.nexustools.genericui.ext.serviceworker.ServiceWorker
                @MainServiceWorker
                class DistWorker : ServiceWorker()
                """.trimIndent()
            )
            val ext = createBasicAppExtension(enableServiceWorker = true).apply {
                app.id = "com.example.swdist"
                app.name = "SwDist"
                app.packageName = "com.example.swdist"
                application.baseName = "swdist"
                backends.gtkEnabled = true
                backends.kdeEnabled = true
            }
            val project = ProjectBuilder.builder().withProjectDir(tempDir).build()
            listOf(
                "genericuiValidateApp",
                "generateGenericUiLaunchers",
                "compileGenericUiResources",
                "prepareGenericUiDesktopResources",
                "bundleGenericUiAngle",
                "bundleGenericUiVulkan",
                "linkDebugExecutableMingwX64",
                "compileKotlinMingwX64",
                "linkSwdistswDebugExecutableMingwX64",
                "linkDebugExecutableMacosArm64",
                "compileKotlinMacosArm64",
                "linkSwdistswDebugExecutableMacosArm64",
                "linkGtkDebugExecutableLinuxX64",
                "compileGtkKotlinLinuxX64",
                "linkGtkSwdistswDebugExecutableLinuxX64",
                "linkDebugExecutableLinuxX64",
                "compileKotlinLinuxX64",
                "linkKdeDebugExecutableLinuxX64",
                "compileKdeKotlinLinuxX64",
                "linkKdeSwdistswDebugExecutableLinuxX64"
            ).forEach { name ->
                project.tasks.register(name)
            }

            GenericUiMultiplatformConfigurator.registerBuildTargetTasks(project, ext)

            val devWin = project.tasks.getByName("developmentWindows")
            val winDeps = devWin.taskDependencies.getDependencies(devWin).map { it.name }.toSet()
            expect("linkDebugExecutableMingwX64" in winDeps).toBe(true)
            expect("linkSwdistswDebugExecutableMingwX64" in winDeps).toBe(true)

            val devMac = project.tasks.getByName("developmentMac")
            val macDeps = devMac.taskDependencies.getDependencies(devMac).map { it.name }.toSet()
            expect("linkDebugExecutableMacosArm64" in macDeps).toBe(true)
            expect("linkSwdistswDebugExecutableMacosArm64" in macDeps).toBe(true)

            val devGtk = project.tasks.getByName("developmentLinuxGtk")
            val gtkDeps = devGtk.taskDependencies.getDependencies(devGtk).map { it.name }.toSet()
            expect("linkGtkDebugExecutableLinuxX64" in gtkDeps).toBe(true)
            expect("linkGtkSwdistswDebugExecutableLinuxX64" in gtkDeps).toBe(true)

            val devKde = project.tasks.getByName("developmentLinuxKde")
            val kdeDeps = devKde.taskDependencies.getDependencies(devKde).map { it.name }.toSet()
            expect("linkKdeDebugExecutableLinuxX64" in kdeDeps).toBe(true)
            expect("linkKdeSwdistswDebugExecutableLinuxX64" in kdeDeps).toBe(true)

            val buildDir = project.layout.buildDirectory.asFile.get()
            fun writeStubFile(rel: String, content: ByteArray = byteArrayOf(1, 2, 3, 4)) {
                val f = File(buildDir, rel)
                f.parentFile?.mkdirs()
                f.writeBytes(content)
            }
            writeStubFile("bin/mingwX64/debugExecutable/swdist.exe")
            writeStubFile("bin/mingwX64/debugExecutable/libgenericui.dll")
            writeStubFile("bin/mingwX64/swdistswDebugExecutable/swdist-sw.exe")
            writeStubFile("bin/macosArm64/debugExecutable/swdist.kexe")
            writeStubFile("bin/macosArm64/debugExecutable/libgenericui.dylib")
            writeStubFile("bin/macosArm64/swdistswDebugExecutable/swdist-sw.kexe")
            writeStubFile("bin/linuxX64/gtkDebugExecutable/swdist-gtk.kexe")
            writeStubFile("bin/linuxX64/gtkDebugExecutable/libgenericui-gtk.so")
            writeStubFile("bin/linuxX64/gtkSwdistswDebugExecutable/swdist-sw.kexe")
            writeStubFile("bin/linuxX64/kdeDebugExecutable/swdist-kde.kexe")
            writeStubFile("bin/linuxX64/kdeDebugExecutable/libgenericui-kde.so")
            writeStubFile("bin/linuxX64/kdeSwdistswDebugExecutable/swdist-sw.kexe")

            // Seed legacy serviceworker binaries in dist/bundle directories to verify stale cleanup
            writeStubFile("dist/windows/x64/development/serviceworker.exe")
            writeStubFile("dist/mac/development/SwDist.app/Contents/MacOS/serviceworker")
            writeStubFile("dist/mac/development/SwDist.app/Contents/Helpers/SwDist Service Worker.app/Contents/MacOS/serviceworker")
            writeStubFile("dist/linux-gtk/x64/development/serviceworker.kexe")
            writeStubFile("dist/linux-gtk/x64/development/serviceworker")
            writeStubFile("dist/linux-kde/x64/development/serviceworker.kexe")
            writeStubFile("dist/linux-kde/x64/development/serviceworker")

            devWin.actions.forEach { it.execute(devWin) }
            val winDist = File(buildDir, "dist/windows/x64/development")
            expect(File(winDist, "swdist.exe").isFile).toBe(true)
            expect(File(winDist, "swdist-sw.exe").isFile).toBe(true)
            expect(File(winDist, "serviceworker.exe").exists()).toBe(false)

            devMac.actions.forEach { it.execute(devMac) }
            val macAppDir = File(buildDir, "dist/mac/development/SwDist.app")
            val macOsDir = File(macAppDir, "Contents/MacOS")
            expect(File(macOsDir, "swdist").isFile).toBe(true)
            expect(File(macOsDir, "swdist-sw").exists()).toBe(false)
            expect(File(macOsDir, "serviceworker").exists()).toBe(false)
            val helperBundle = File(macAppDir, "Contents/Helpers/SwDist Service Worker.app")
            expect(File(helperBundle, "Contents/MacOS/swdist-sw").isFile).toBe(true)
            expect(File(helperBundle, "Contents/MacOS/serviceworker").exists()).toBe(false)
            expect(File(helperBundle, "Contents/PkgInfo").isFile).toBe(true)
            val helperPlist = File(helperBundle, "Contents/Info.plist").readText(Charsets.UTF_8)
            expect(helperPlist.contains("com.example.swdist.serviceworker")).toBe(true)
            expect(helperPlist.contains("<string>SwDist Service Worker</string>")).toBe(true)
            expect(helperPlist.contains("<string>swdist-sw</string>")).toBe(true)
            expect(helperPlist.contains("<key>LSUIElement</key>")).toBe(true)
            expect(helperPlist.contains("<key>LSMultipleInstancesProhibited</key>")).toBe(true)
            expect(helperPlist.contains("<key>NSLocalNetworkUsageDescription</key>")).toBe(true)
            val mainPlist = File(macAppDir, "Contents/Info.plist").readText(Charsets.UTF_8)
            expect(mainPlist.contains("<key>LSMultipleInstancesProhibited</key>")).toBe(true)
            expect(mainPlist.contains("<true/>")).toBe(true)

            devGtk.actions.forEach { it.execute(devGtk) }
            val gtkDist = File(buildDir, "dist/linux-gtk/x64/development")
            expect(File(gtkDist, "swdist-gtk.kexe").isFile).toBe(true)
            expect(File(gtkDist, "swdist-sw.kexe").isFile).toBe(true)
            expect(File(gtkDist, "swdist-sw").isFile).toBe(true)
            expect(File(gtkDist, "serviceworker.kexe").exists()).toBe(false)
            expect(File(gtkDist, "serviceworker").exists()).toBe(false)

            devKde.actions.forEach { it.execute(devKde) }
            val kdeDist = File(buildDir, "dist/linux-kde/x64/development")
            expect(File(kdeDist, "swdist-kde.kexe").isFile).toBe(true)
            expect(File(kdeDist, "swdist-sw.kexe").isFile).toBe(true)
            expect(File(kdeDist, "swdist-sw").isFile).toBe(true)
            expect(File(kdeDist, "serviceworker.kexe").exists()).toBe(false)
            expect(File(kdeDist, "serviceworker").exists()).toBe(false)
        } finally {
            tempDir.deleteRecursively()
        }

    }


    it("serviceWorkerAndDesktopDslConfigureMacosTrayIconLocalNetworkAndBonjourServices", timeoutMs = 60_000L) {

        val extConfig = GenericUiExtensionsConfig()
        extConfig.serviceWorker {
            autostart = true
            trayIcon = "icons/tray.svg"
            macosTrayIcon("icons/macos-tray.svg")
            macLocalNetworkUsageDescription = "Discover receivers on your local network."
            bonjourServices("_googlecast._tcp", "_googlecast._tcp.")
        }
        expect(extConfig.serviceWorkerConfig.macosTrayIcon).toEqual("icons/macos-tray.svg")
        expect(extConfig.serviceWorkerConfig.macLocalNetworkUsageDescription).toEqual("Discover receivers on your local network.")
        expect(extConfig.serviceWorkerConfig.macBonjourServices).toEqual(listOf("_googlecast._tcp", "_googlecast._tcp."))
        expect(extConfig.extensionOptions["serviceWorker.macosTrayIcon"]).toEqual("icons/macos-tray.svg")
        expect(extConfig.extensionOptions["serviceWorker.macLocalNetworkUsageDescription"]).toEqual("Discover receivers on your local network.")
        expect(extConfig.extensionOptions["serviceWorker.macBonjourServices"]).toEqual("_googlecast._tcp,_googlecast._tcp.")

        val desktopConfig = GenericUiDesktopConfig().apply {
            macMultipleInstancesProhibited = false
            macosTrayIcon("icons/desktop-macos-tray.png")
            macLocalNetworkUsageDescription = "Desktop local network usage"
            bonjourServices("_airplay._tcp")
        }
        expect(desktopConfig.macMultipleInstancesProhibited).toBe(false)
        expect(desktopConfig.macosTrayIcon).toEqual("icons/desktop-macos-tray.png")
        expect(desktopConfig.macLocalNetworkUsageDescription).toEqual("Desktop local network usage")
        expect(desktopConfig.macBonjourServices).toEqual(listOf("_airplay._tcp"))

    }


    it("macosResourceCompilerEmitsMacosTrayIconKeysOnlyWhenExplicitlyConfigured", timeoutMs = 60_000L) {

        val tempRoot = Files.createTempDirectory("genericui-sw-mactray").toFile()
        try {
            val noOverrideDir = File(tempRoot, "no-override").apply { mkdirs() }
            writePngFile(File(noOverrideDir, "src/commonMain/resources/app_icon.png"), 0xFF2266AA.toInt())
            File(noOverrideDir, "src/commonMain/resources/tray.svg").writeText(
                """<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 24 24"><circle cx="12" cy="12" r="9"/></svg>"""
            )

            val projNoOverride = ProjectBuilder.builder().withProjectDir(noOverrideDir).build()
            projNoOverride.pluginManager.apply("com.nexustools.genericui")
            val extNoOverride = projNoOverride.extensions.getByType(GenericUiExtension::class.java)
            extNoOverride.application {
                appName = "SilhouetteApp"
                baseName = "silhouette"
                icons(common = "src/commonMain/resources/app_icon.png")
            }
            extNoOverride.backends { macos(true) }
            extNoOverride.extensions.serviceWorker {
                trayIcon = "src/commonMain/resources/tray.svg"
            }

            val desktopNoOverride = projNoOverride.tasks.getByName("prepareGenericUiDesktopResources") as GenericUiDesktopResourceTask
            desktopNoOverride.generateDesktopResources()
            val macResOut1 = desktopNoOverride.outputDirectory.get().asFile
            expect(File(macResOut1, "macos/tray_icon.png").isFile).toBe(true)
            expect(File(macResOut1, "macos/tray_icon.svg").isFile).toBe(true)
            expect(File(macResOut1, "macos/macos_tray_icon.png").exists()).toBe(false)
            expect(File(macResOut1, "macos/macos_tray_icon.svg").exists()).toBe(false)

            val resNoOverride = projNoOverride.tasks.getByName("compileGenericUiResources") as GenericUiResourceCompilerTask
            resNoOverride.compileResources()
            val macCNoOverride = File(resNoOverride.backendOutputDirectory.get().asFile, "macos/genericui_app_resources.c")
                .readText(Charsets.UTF_8)
            expect(macCNoOverride.contains("\"tray_icon_png\"")).toBe(true)
            expect(macCNoOverride.contains("\"tray_icon_svg\"")).toBe(true)
            expect(macCNoOverride.contains("\"macos_tray_icon_png\"")).toBe(false)
            expect(macCNoOverride.contains("\"macos_tray_icon_svg\"")).toBe(false)

            val withOverrideDir = File(tempRoot, "with-override").apply { mkdirs() }
            writePngFile(File(withOverrideDir, "src/commonMain/resources/app_icon.png"), 0xFF2266AA.toInt())
            File(withOverrideDir, "src/commonMain/resources/tray.svg").writeText(
                """<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 24 24"><circle cx="12" cy="12" r="9"/></svg>"""
            )
            File(withOverrideDir, "src/commonMain/resources/macos_tray.svg").writeText(
                """<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 24 24"><rect x="4" y="4" width="16" height="16"/></svg>"""
            )

            val projWithOverride = ProjectBuilder.builder().withProjectDir(withOverrideDir).build()
            projWithOverride.pluginManager.apply("com.nexustools.genericui")
            val extWithOverride = projWithOverride.extensions.getByType(GenericUiExtension::class.java)
            extWithOverride.application {
                appName = "ExplicitMacTray"
                baseName = "explicitmactray"
                icons(common = "src/commonMain/resources/app_icon.png")
            }
            extWithOverride.backends { macos(true) }
            extWithOverride.extensions.serviceWorker {
                trayIcon = "src/commonMain/resources/tray.svg"
                macosTrayIcon("src/commonMain/resources/macos_tray.svg")
            }

            val desktopWithOverride = projWithOverride.tasks.getByName("prepareGenericUiDesktopResources") as GenericUiDesktopResourceTask
            desktopWithOverride.generateDesktopResources()
            val macResOut2 = desktopWithOverride.outputDirectory.get().asFile
            expect(File(macResOut2, "macos/macos_tray_icon.png").isFile).toBe(true)
            expect(File(macResOut2, "macos/macos_tray_icon.svg").isFile).toBe(true)

            val resWithOverride = projWithOverride.tasks.getByName("compileGenericUiResources") as GenericUiResourceCompilerTask
            resWithOverride.compileResources()
            val macCWithOverride = File(resWithOverride.backendOutputDirectory.get().asFile, "macos/genericui_app_resources.c")
                .readText(Charsets.UTF_8)
            expect(macCWithOverride.contains("\"macos_tray_icon_png\"")).toBe(true)
            expect(macCWithOverride.contains("\"macos_tray_icon_svg\"")).toBe(true)
        } finally {
            tempRoot.deleteRecursively()
        }

    }


    it("macosInfoPlistAndNestedHelperBundleIncludeLocalNetworkAndBonjourConfiguration", timeoutMs = 60_000L) {

        val tempDir = Files.createTempDirectory("genericui-sw-mac-plist").toFile()
        try {
            val commonDir = File(tempDir, "src/commonMain/kotlin/com/example/cast").apply { mkdirs() }
            File(commonDir, "CastFrag.kt").writeText(
                """
                package com.example.cast
                import com.nexustools.genericui.component.fragment.Fragment
                import com.nexustools.genericui.component.fragment.MainAppFragment
                @MainAppFragment
                class CastFrag : Fragment()
                """.trimIndent()
            )
            File(commonDir, "CastWorker.kt").writeText(
                """
                package com.example.cast
                import com.nexustools.genericui.ext.serviceworker.MainServiceWorker
                import com.nexustools.genericui.ext.serviceworker.ServiceWorker
                @MainServiceWorker
                class CastWorker : ServiceWorker()
                """.trimIndent()
            )

            val ext = createBasicAppExtension(enableServiceWorker = true).apply {
                app.id = "com.example.castreceiver"
                app.name = "Cast Receiver"
                app.packageName = "com.example.cast"
                application.baseName = "castreceiver"
                extensions.serviceWorker {
                    autostart = true
                    macLocalNetworkUsageDescription = "Required for local Cast mDNS receiver discovery."
                    bonjourServices("_googlecast._tcp", "_googlecast._tcp.")
                }
            }
            val project = ProjectBuilder.builder().withProjectDir(tempDir).build()
            listOf(
                "genericuiValidateApp",
                "generateGenericUiLaunchers",
                "compileGenericUiResources",
                "prepareGenericUiDesktopResources",
                "bundleGenericUiAngle",
                "bundleGenericUiVulkan",
                "linkDebugExecutableMacosArm64",
                "compileKotlinMacosArm64",
                "linkCastreceiverswDebugExecutableMacosArm64"
            ).forEach { name ->
                project.tasks.register(name)
            }
            GenericUiMultiplatformConfigurator.registerBuildTargetTasks(project, ext)

            val buildDir = project.layout.buildDirectory.asFile.get()
            fun writeStub(rel: String) {
                val f = File(buildDir, rel)
                f.parentFile?.mkdirs()
                f.writeBytes(byteArrayOf(1, 2, 3, 4))
            }
            writeStub("bin/macosArm64/debugExecutable/castreceiver.kexe")
            writeStub("bin/macosArm64/castreceiverswDebugExecutable/castreceiver-sw.kexe")

            val devMac = project.tasks.getByName("developmentMac")
            devMac.actions.forEach { it.execute(devMac) }

            val appBundle = File(buildDir, "dist/mac/development/Cast Receiver.app")
            val mainPlist = File(appBundle, "Contents/Info.plist").readText(Charsets.UTF_8)
            expect(mainPlist.contains("<key>LSMultipleInstancesProhibited</key>")).toBe(true)
            expect(mainPlist.contains("<true/>")).toBe(true)
            expect(mainPlist.contains("<key>NSLocalNetworkUsageDescription</key>")).toBe(true)
            expect(mainPlist.contains("Required for local Cast mDNS receiver discovery.")).toBe(true)
            expect(mainPlist.contains("<key>NSBonjourServices</key>")).toBe(true)
            expect(mainPlist.contains("<string>_googlecast._tcp</string>")).toBe(true)
            expect(mainPlist.contains("<string>_googlecast._tcp.</string>")).toBe(true)

            val helperBundle = File(appBundle, "Contents/Helpers/Cast Receiver Service Worker.app")
            expect(File(helperBundle, "Contents/MacOS/castreceiver-sw").isFile).toBe(true)
            val helperPlist = File(helperBundle, "Contents/Info.plist").readText(Charsets.UTF_8)
            expect(helperPlist.contains("com.example.castreceiver.serviceworker")).toBe(true)
            expect(helperPlist.contains("<string>castreceiver-sw</string>")).toBe(true)
            expect(helperPlist.contains("<key>LSUIElement</key>")).toBe(true)
            expect(helperPlist.contains("<key>LSMultipleInstancesProhibited</key>")).toBe(true)
            expect(helperPlist.contains("Required for local Cast mDNS receiver discovery.")).toBe(true)
            expect(helperPlist.contains("<string>_googlecast._tcp</string>")).toBe(true)

            // Also verify prepareGenericUiDesktopResources emits the same keys + Helpers autostart path
            val project2 = ProjectBuilder.builder().withProjectDir(tempDir).build()
            val desktopOut = File(tempDir, "build/desktop-res-plist")
            val desktopTask = project2.tasks.register("desktopPlistCheck", GenericUiDesktopResourceTask::class.java).get()
            desktopTask.projectRootPath.set(tempDir.absolutePath)
            desktopTask.baseName.set("castreceiver")
            desktopTask.appName.set("Cast Receiver")
            desktopTask.appId.set("com.example.castreceiver")
            desktopTask.appVersion.set("1.0.0")
            desktopTask.vendor.set("Example")
            desktopTask.embedWindowsResources.set(false)
            desktopTask.macMinimumSystemVersion.set("12.0")
            desktopTask.macCategory.set("public.app-category.utilities")
            desktopTask.macHighResolutionCapable.set(true)
            desktopTask.linuxCategories.set("Utility;")
            desktopTask.linuxTerminal.set(false)
            desktopTask.customResourceEntries.set(emptyMap())
            desktopTask.enabledExtensionModulePaths.set(ext.extensions.enabledExtensionModulePaths())
            desktopTask.extensionOptions.set(GenericUiGradlePlugin.buildPluginExtensionOptionsStatic(ext))
            desktopTask.outputDirectory.set(desktopOut)
            desktopTask.generateDesktopResources()

            val generatedInfoPlist = File(desktopOut, "macos/Info.plist").readText(Charsets.UTF_8)
            expect(generatedInfoPlist.contains("<key>LSMultipleInstancesProhibited</key>")).toBe(true)
            expect(generatedInfoPlist.contains("<key>NSLocalNetworkUsageDescription</key>")).toBe(true)
            expect(generatedInfoPlist.contains("<key>NSBonjourServices</key>")).toBe(true)
            expect(generatedInfoPlist.contains("<string>_googlecast._tcp</string>")).toBe(true)

            val macAutostartPlist = File(desktopOut, "autostart/macos/com.example.castreceiver.serviceworker.plist")
                .readText(Charsets.UTF_8)
            expect(macAutostartPlist.contains("Contents/Helpers/Cast Receiver Service Worker.app/Contents/MacOS/castreceiver-sw")).toBe(true)
            expect(macAutostartPlist.contains("<key>MachServices</key>")).toBe(true)
            expect(macAutostartPlist.contains("<key>com.example.castreceiver.serviceworker</key>")).toBe(true)
            expect(macAutostartPlist.contains("<true/>")).toBe(true)

            val linuxDesktopFile = File(
                desktopOut,
                "autostart/linux/com.example.castreceiver.serviceworker.desktop"
            )
            expect(linuxDesktopFile.isFile).toBe(true)
            val linuxDesktop = linuxDesktopFile.readText(Charsets.UTF_8)
            expect(linuxDesktop.contains("[Desktop Entry]")).toBe(true)
            expect(linuxDesktop.contains("Name=Cast Receiver")).toBe(true)
            expect(linuxDesktop.contains("Exec=castreceiver-sw")).toBe(true)
            expect(linuxDesktop.contains("X-GNOME-Autostart-enabled=true")).toBe(true)

            val linuxAutostartDir = File(desktopOut, "autostart/linux")
            expect(linuxAutostartDir.listFiles()?.none { it.name.endsWith(".service") } == true).toBe(true)
        } finally {
            tempDir.deleteRecursively()
        }

    }


    it("desktopAutostartEmitsMacosMachServicesPlistAndLinuxDesktopOnly", timeoutMs = 60_000L) {

        val tempDir = Files.createTempDirectory("genericui-sw-autostart").toFile()
        try {
            val commonDir = File(tempDir, "src/commonMain/kotlin/com/example/numapp").apply { mkdirs() }
            File(commonDir, "MainFrag.kt").writeText(
                """
                package com.example.numapp
                import com.nexustools.genericui.component.fragment.Fragment
                import com.nexustools.genericui.component.fragment.MainAppFragment
                @MainAppFragment
                class MainFrag : Fragment()
                """.trimIndent()
            )
            File(commonDir, "NumWorker.kt").writeText(
                """
                package com.example.numapp
                import com.nexustools.genericui.ext.serviceworker.MainServiceWorker
                import com.nexustools.genericui.ext.serviceworker.ServiceWorker
                @MainServiceWorker
                class NumWorker : ServiceWorker()
                """.trimIndent()
            )

            val ext = createBasicAppExtension(enableServiceWorker = true).apply {
                app.id = "com.example.99-cast.app"
                app.name = "Num Cast"
                app.packageName = "com.example.numapp"
                application.baseName = "numcast"
                extensions.serviceWorker {
                    autostart = true
                }
            }

            val project = ProjectBuilder.builder().withProjectDir(tempDir).build()
            val desktopOut = File(tempDir, "build/desktop-res-autostart")
            val desktopTask = project.tasks.register("desktopAutostartCheck", GenericUiDesktopResourceTask::class.java).get()
            desktopTask.projectRootPath.set(tempDir.absolutePath)
            desktopTask.baseName.set("numcast")
            desktopTask.appName.set("Num Cast")
            desktopTask.appId.set("com.example.99-cast.app")
            desktopTask.appVersion.set("1.0.0")
            desktopTask.vendor.set("Example")
            desktopTask.embedWindowsResources.set(false)
            desktopTask.macMinimumSystemVersion.set("12.0")
            desktopTask.macCategory.set("public.app-category.utilities")
            desktopTask.macHighResolutionCapable.set(true)
            desktopTask.linuxCategories.set("Utility;")
            desktopTask.linuxTerminal.set(false)
            desktopTask.customResourceEntries.set(emptyMap())
            desktopTask.enabledExtensionModulePaths.set(ext.extensions.enabledExtensionModulePaths())
            desktopTask.extensionOptions.set(GenericUiGradlePlugin.buildPluginExtensionOptionsStatic(ext))
            desktopTask.outputDirectory.set(desktopOut)
            desktopTask.generateDesktopResources()

            val linuxAutostartDir = File(desktopOut, "autostart/linux")
            val linuxDesktopFile = File(linuxAutostartDir, "com.example.99-cast.app.serviceworker.desktop")
            expect(linuxDesktopFile.isFile).toBe(true)
            val linuxDesktopText = linuxDesktopFile.readText(Charsets.UTF_8)
            expect(linuxDesktopText.contains("[Desktop Entry]")).toBe(true)
            expect(linuxDesktopText.contains("Name=Num Cast")).toBe(true)
            expect(linuxDesktopText.contains("Exec=numcast-sw")).toBe(true)
            expect(linuxDesktopText.contains("X-GNOME-Autostart-enabled=true")).toBe(true)
            expect(linuxAutostartDir.listFiles()?.none { it.name.endsWith(".service") } == true).toBe(true)

            val macPlist = File(desktopOut, "autostart/macos/com.example.99-cast.app.serviceworker.plist")
                .readText(Charsets.UTF_8)
            expect(macPlist.contains("/Applications/Num Cast.app/Contents/Helpers/Num Cast Service Worker.app/Contents/MacOS/numcast-sw")).toBe(true)
            val expectedMachServicesBlock = listOf(
                "    <key>MachServices</key>",
                "    <dict>",
                "        <key>com.example.99-cast.app.serviceworker</key>",
                "        <true/>",
                "    </dict>"
            ).joinToString("\n")
            expect(macPlist.replace("\r\n", "\n").contains(expectedMachServicesBlock)).toBe(true)
        } finally {
            tempDir.deleteRecursively()
        }

    }


    it("generatedServiceWorkerMainsInitializeResourcesAndSchemaAndLinkHelpersRpath", timeoutMs = 60_000L) {

        val tempDir = Files.createTempDirectory("genericui-sw-init-calls").toFile()
        try {
            val commonDir = File(tempDir, "src/commonMain/kotlin/com/example/initapp").apply { mkdirs() }
            File(commonDir, "MainFrag.kt").writeText(
                """
                package com.example.initapp
                import com.nexustools.genericui.component.fragment.Fragment
                import com.nexustools.genericui.component.fragment.MainAppFragment
                @MainAppFragment
                class MainFrag : Fragment()
                """.trimIndent()
            )
            File(commonDir, "BgWorker.kt").writeText(
                """
                package com.example.initapp
                import com.nexustools.genericui.ext.serviceworker.MainServiceWorker
                import com.nexustools.genericui.ext.serviceworker.ServiceWorker
                @MainServiceWorker
                class BgWorker : ServiceWorker()
                """.trimIndent()
            )

            val ext = createBasicAppExtension(enableServiceWorker = true).apply {
                app.id = "com.example.initapp"
                app.name = "InitApp"
                app.packageName = "com.example.initapp"
                application.baseName = "initapp"
                resources.enabled = true
                resources.packageName = "com.example.initapp.res"
                extensions.schema(true)
                extensions.serviceWorker {
                    macosTrayIcon("icons/mac_tray.svg")
                }
            }

            val launcherOut = File(tempDir, "build/launchers")
            GenericUiGenerateLaunchersTask.generateForProject(
                projectDir = tempDir,
                outputRootDir = launcherOut,
                extension = ext
            )

            val macWorkerSrc = File(launcherOut, "macos/kotlin/com/example/initapp/generated/GeneratedMacosServiceWorkerMain.kt")
                .readText(Charsets.UTF_8)
            expect(macWorkerSrc.contains("com.example.initapp.res.GeneratedResourceRegistry.ensureInitialized()")).toBe(true)
            expect(macWorkerSrc.contains("com.example.initapp.generated.GeneratedSchemaRegistrar.ensureRegistered()")).toBe(true)
            expect(macWorkerSrc.contains("com.example.initapp.generated.GeneratedServiceWorkerCodecRegistrar.registerAll()")).toBe(true)
            expect(macWorkerSrc.contains("macosTrayIcon = \"icons/mac_tray.svg\"")).toBe(true)
            expect(macWorkerSrc.contains("workerBinaryBaseName = \"initapp-sw\"")).toBe(true)
            expect(macWorkerSrc.indexOf("GeneratedResourceRegistry.ensureInitialized()") <
                    macWorkerSrc.indexOf("runDesktopWorkerMain")).toBe(true)
            expect(macWorkerSrc.indexOf("GeneratedSchemaRegistrar.ensureRegistered()") <
                    macWorkerSrc.indexOf("runDesktopWorkerMain")).toBe(true)

            val swingWorkerSrc = File(launcherOut, "swing/kotlin/com/example/initapp/generated/GeneratedSwingServiceWorkerMain.kt")
                .readText(Charsets.UTF_8)
            expect(swingWorkerSrc.contains("com.example.initapp.res.GeneratedResourceRegistry.ensureInitialized()")).toBe(true)
            expect(swingWorkerSrc.contains("com.example.initapp.generated.GeneratedSchemaRegistrar.ensureRegistered()")).toBe(true)
            expect(swingWorkerSrc.contains("com.example.initapp.generated.GeneratedServiceWorkerCodecRegistrar.registerAll()")).toBe(true)
            expect(swingWorkerSrc.contains("macosTrayIcon = \"icons/mac_tray.svg\"")).toBe(true)

            val extCtx = ExtensionBuildContext(
                projectRootDir = tempDir,
                projectName = "initapp",
                appId = ext.app.id,
                appName = ext.app.name,
                appVersion = ext.app.version,
                baseName = ext.application.baseName,
                generatedPackageName = "com.example.initapp.generated",
                enabledExtensionModulePaths = ext.extensions.enabledExtensionModulePaths().toSet(),
                discoveredFragments = GenericUiFragmentScanner.scanProject(tempDir),
                discoveredSymbols = GenericUiFragmentScanner.scanProjectSymbols(
                    tempDir,
                    GenericUiExtensionContributorRegistry.allAnnotationScanSpecs(
                        ext.extensions.enabledExtensionModulePaths().toSet(),
                        tempDir
                    )
                ),
                extensionOptions = GenericUiGradlePlugin.buildPluginExtensionOptionsStatic(ext)
            )
            val contrib = ServiceWorkerExtensionContributor.contributeDesktop(extCtx)
            expect(contrib).toBeNotNull(); if (contrib == null) throw AssertionError("Expected contrib to be non-null")
            expect(contrib.secondaryExecutables.single().binaryBaseName).toEqual("initapp-sw")
            expect("-Wl,-rpath,@executable_path/../../../../Frameworks" in
                    contrib.secondaryExecutables.single().macosExtraLinkerOpts).toBe(true)
        } finally {
            tempDir.deleteRecursively()
        }

    }


    it("hyphenatedBaseNameProducesSanitizedSecondaryTaskAndSwBinaryNames", timeoutMs = 60_000L) {

        expect(ServiceWorkerExtensionContributor.resolveWorkerBinaryBaseName("")).toEqual("app-sw")
        expect(ServiceWorkerExtensionContributor.resolveWorkerBinaryBaseName("episode-caster-receiver")).toEqual("episode-caster-receiver-sw")

        val tempDir = Files.createTempDirectory("genericui-sw-hyphen-base").toFile()
        try {
            val commonDir = File(tempDir, "src/commonMain/kotlin/com/example/epcast").apply { mkdirs() }
            File(commonDir, "MainFrag.kt").writeText(
                """
                package com.example.epcast
                import com.nexustools.genericui.component.fragment.Fragment
                import com.nexustools.genericui.component.fragment.MainAppFragment
                @MainAppFragment
                class MainFrag : Fragment()
                """.trimIndent()
            )
            File(commonDir, "CastWorker.kt").writeText(
                """
                package com.example.epcast
                import com.nexustools.genericui.ext.serviceworker.MainServiceWorker
                import com.nexustools.genericui.ext.serviceworker.ServiceWorker
                @MainServiceWorker
                class CastWorker : ServiceWorker()
                """.trimIndent()
            )
            val ext = createBasicAppExtension(enableServiceWorker = true).apply {
                app.id = "com.example.episodecaster"
                app.name = "Episode Caster Receiver"
                app.packageName = "com.example.epcast"
                application.baseName = "episode-caster-receiver"
                backends.gtkEnabled = true
                backends.kdeEnabled = true
                extensions.serviceWorker {
                    autostart = true
                }
            }
            val project = ProjectBuilder.builder().withProjectDir(tempDir).build()
            listOf(
                "genericuiValidateApp",
                "generateGenericUiLaunchers",
                "compileGenericUiResources",
                "prepareGenericUiDesktopResources",
                "bundleGenericUiAngle",
                "bundleGenericUiVulkan",
                "linkDebugExecutableMingwX64",
                "compileKotlinMingwX64",
                "linkEpisodecasterreceiverswDebugExecutableMingwX64",
                "linkDebugExecutableMacosArm64",
                "compileKotlinMacosArm64",
                "linkEpisodecasterreceiverswDebugExecutableMacosArm64",
                "linkGtkDebugExecutableLinuxX64",
                "compileGtkKotlinLinuxX64",
                "linkGtkEpisodecasterreceiverswDebugExecutableLinuxX64",
                "linkDebugExecutableLinuxX64",
                "compileKotlinLinuxX64",
                "linkKdeDebugExecutableLinuxX64",
                "compileKdeKotlinLinuxX64",
                "linkKdeEpisodecasterreceiverswDebugExecutableLinuxX64"
            ).forEach { name ->
                project.tasks.register(name)
            }
            GenericUiMultiplatformConfigurator.registerBuildTargetTasks(project, ext)

            val devWin = project.tasks.getByName("developmentWindows")
            val devMac = project.tasks.getByName("developmentMac")
            val devGtk = project.tasks.getByName("developmentLinuxGtk")
            val devKde = project.tasks.getByName("developmentLinuxKde")
            expect("linkEpisodecasterreceiverswDebugExecutableMingwX64" in devWin.taskDependencies.getDependencies(devWin).map { it.name }).toBe(true)
            expect("linkEpisodecasterreceiverswDebugExecutableMacosArm64" in devMac.taskDependencies.getDependencies(devMac).map { it.name }).toBe(true)
            expect("linkGtkEpisodecasterreceiverswDebugExecutableLinuxX64" in devGtk.taskDependencies.getDependencies(devGtk).map { it.name }).toBe(true)
            expect("linkKdeEpisodecasterreceiverswDebugExecutableLinuxX64" in devKde.taskDependencies.getDependencies(devKde).map { it.name }).toBe(true)

            val buildDir = project.layout.buildDirectory.asFile.get()
            fun writeStub(rel: String) {
                val f = File(buildDir, rel)
                f.parentFile?.mkdirs()
                f.writeBytes(byteArrayOf(1, 2, 3, 4))
            }
            writeStub("bin/mingwX64/debugExecutable/episode-caster-receiver.exe")
            writeStub("bin/mingwX64/episodecasterreceiverswDebugExecutable/episode-caster-receiver-sw.exe")
            writeStub("bin/macosArm64/debugExecutable/episode-caster-receiver.kexe")
            writeStub("bin/macosArm64/episodecasterreceiverswDebugExecutable/episode-caster-receiver-sw.kexe")
            writeStub("bin/linuxX64/gtkDebugExecutable/episode-caster-receiver-gtk.kexe")
            writeStub("bin/linuxX64/gtkEpisodecasterreceiverswDebugExecutable/episode-caster-receiver-sw.kexe")
            writeStub("bin/linuxX64/kdeDebugExecutable/episode-caster-receiver-kde.kexe")
            writeStub("bin/linuxX64/kdeEpisodecasterreceiverswDebugExecutable/episode-caster-receiver-sw.kexe")

            devWin.actions.forEach { it.execute(devWin) }
            expect(File(buildDir, "dist/windows/x64/development/episode-caster-receiver-sw.exe").isFile).toBe(true)

            devMac.actions.forEach { it.execute(devMac) }
            val helperApp = File(
                buildDir,
                "dist/mac/development/Episode Caster Receiver.app/Contents/Helpers/Episode Caster Receiver Service Worker.app"
            )
            expect(File(helperApp, "Contents/MacOS/episode-caster-receiver-sw").isFile).toBe(true)
            val helperPlist = File(helperApp, "Contents/Info.plist").readText(Charsets.UTF_8)
            expect(helperPlist.contains("<key>CFBundleExecutable</key>")).toBe(true)
            expect(helperPlist.contains("<string>episode-caster-receiver-sw</string>")).toBe(true)
            expect(helperPlist.contains("<string>com.example.episodecaster.serviceworker</string>")).toBe(true)

            devGtk.actions.forEach { it.execute(devGtk) }
            expect(File(buildDir, "dist/linux-gtk/x64/development/episode-caster-receiver-sw.kexe").isFile).toBe(true)
            expect(File(buildDir, "dist/linux-gtk/x64/development/episode-caster-receiver-sw").isFile).toBe(true)

            devKde.actions.forEach { it.execute(devKde) }
            expect(File(buildDir, "dist/linux-kde/x64/development/episode-caster-receiver-sw.kexe").isFile).toBe(true)
            expect(File(buildDir, "dist/linux-kde/x64/development/episode-caster-receiver-sw").isFile).toBe(true)

            val resProject = ProjectBuilder.builder().withProjectDir(tempDir).build()
            val desktopOut = File(tempDir, "build/desktop-res-hyphen")
            val desktopTask = resProject.tasks.register("desktopHyphenCheck", GenericUiDesktopResourceTask::class.java).get()
            desktopTask.projectRootPath.set(tempDir.absolutePath)
            desktopTask.baseName.set("episode-caster-receiver")
            desktopTask.appName.set("Episode Caster Receiver")
            desktopTask.appId.set("com.example.episodecaster")
            desktopTask.appVersion.set("1.0.0")
            desktopTask.vendor.set("Example")
            desktopTask.embedWindowsResources.set(false)
            desktopTask.macMinimumSystemVersion.set("12.0")
            desktopTask.macCategory.set("public.app-category.utilities")
            desktopTask.macHighResolutionCapable.set(true)
            desktopTask.linuxCategories.set("Utility;")
            desktopTask.linuxTerminal.set(false)
            desktopTask.customResourceEntries.set(emptyMap())
            desktopTask.enabledExtensionModulePaths.set(ext.extensions.enabledExtensionModulePaths())
            desktopTask.extensionOptions.set(GenericUiGradlePlugin.buildPluginExtensionOptionsStatic(ext))
            desktopTask.outputDirectory.set(desktopOut)
            desktopTask.generateDesktopResources()

            val macAgentPlist = File(desktopOut, "autostart/macos/com.example.episodecaster.serviceworker.plist")
                .readText(Charsets.UTF_8)
            expect(macAgentPlist.contains(
                    "/Applications/Episode Caster Receiver.app/Contents/Helpers/Episode Caster Receiver Service Worker.app/Contents/MacOS/episode-caster-receiver-sw"
                )).toBe(true)
            val linuxDesktop = File(desktopOut, "autostart/linux/com.example.episodecaster.serviceworker.desktop")
                .readText(Charsets.UTF_8)
            expect(linuxDesktop.contains("Exec=episode-caster-receiver-sw")).toBe(true)
        } finally {
            tempDir.deleteRecursively()
        }

    }
}
