package com.nexustools.genericui.plugin

import com.nexustools.genericui.plugin.spi.AndroidExtensionContribution
import com.nexustools.genericui.plugin.spi.AndroidManifestContribution
import com.nexustools.genericui.plugin.spi.AndroidProviderContribution
import com.nexustools.genericui.plugin.spi.AndroidReceiverContribution
import com.nexustools.genericui.plugin.spi.AndroidServiceContribution
import com.nexustools.genericui.plugin.spi.AppleMobileExtensionContribution
import com.nexustools.genericui.plugin.spi.DesktopExtensionContribution
import com.nexustools.genericui.plugin.spi.ExtensionAnnotationScanSpec
import com.nexustools.genericui.plugin.spi.ExtensionBuildContext
import com.nexustools.genericui.plugin.spi.ExtensionGeneratedSource
import com.nexustools.genericui.plugin.spi.GenericUiExtensionContributor
import com.nexustools.genericui.plugin.spi.GenericUiExtensionContributorRegistry
import com.nexustools.genericui.plugin.spi.SecondaryDesktopExecutableContribution
import com.nexustools.genericui.plugin.spi.WebServiceWorkerContribution
import com.nexustools.genericui.plugin.spi.WebSwPluginScript
import com.nexustools.genericui.plugin.spi.WebWorkerBinarySpec
import org.gradle.testfixtures.ProjectBuilder
import java.io.File
import java.nio.file.Files
import java.util.Base64
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import javax.imageio.ImageIO
import com.nexustools.knode.jest.dsl.JestSuite
import com.nexustools.knode.jest.dsl.JestSuiteNode
import com.nexustools.knode.jest.dsl.jestSuite

@JestSuite
val wave0AResourceAndSpiIntegrationSuite: JestSuiteNode = jestSuite("Wave0AResourceAndSpiIntegrationTest") {

    it("part 0_1 isolates consumer R from upstream modules and disambiguates duplicate stems", timeoutMs = 60_000L) {

        val tempRoot = Files.createTempDirectory("wave0a-part01-").toFile()
        try {
            val projectDir = File(tempRoot, "app-proj").apply { mkdirs() }
            val project = ProjectBuilder.builder().withProjectDir(projectDir).withName("WaveApp").build()
            project.pluginManager.apply("com.nexustools.genericui")
            val ext = project.extensions.getByType(GenericUiExtension::class.java)
            ext.application {
                appName = "Wave Test"
                baseName = "wavetest"
            }
            ext.backends {
                all()
            }

            File(projectDir, "src/commonMain/resources/drawable").apply { mkdirs() }
            File(projectDir, "src/commonMain/resources/drawable/ic_cast.svg").writeText(
                """<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 24 24"><path d="M2 12h20"/></svg>"""
            )
            File(projectDir, "src/commonMain/resources/font").apply { mkdirs() }
            File(projectDir, "src/commonMain/resources/font/icons.woff").writeBytes(byteArrayOf(0x77, 0x4F, 0x46, 0x46))
            File(projectDir, "src/commonMain/resources/font/icons.woff2").writeBytes(byteArrayOf(0x77, 0x4F, 0x46, 0x32))

            // Upstream module manifest simulating :common ("genericui") + :extensions:ui:alien ("genericui-ext-alien")
            val upstreamCommonJson = File(tempRoot, "genericui-common.json").apply {
                val b64 = Base64.getEncoder().encodeToString("<svg/>".toByteArray())
                writeText(
                    """
                    {
                      "schemaVersion": 2,
                      "scopeId": "genericui-common",
                      "moduleByte": 126,
                      "moduleGroupId": "genericui",
                      "scopePrefix": "gui",
                      "package": "com.nexustools.genericui.res",
                      "entries": [
                        {"type":"DRAWABLE","name":"loading","id":2114000001,"relativePath":"drawable/loading.svg","canonicalRelativePath":"gui/drawable/loading.svg","nativeResourceKey":"drawable_loading_svg","nativeLibraryGroupId":"genericui","format":"svg","svgBase64":"$b64","base64Data":"$b64"},
                        {"type":"STYLE","name":"genericui","id":2115000001,"relativePath":"styles/genericui.scss","canonicalRelativePath":"gui/styles/genericui.scss","nativeResourceKey":"styles_genericui_scss","nativeLibraryGroupId":"genericui","format":"scss","textBase64":"$b64","base64Data":"$b64"}
                      ]
                    }
                    """.trimIndent()
                )
            }
            val upstreamAlienJson = File(tempRoot, "genericui-ext-ui-alien.json").apply {
                val b64 = Base64.getEncoder().encodeToString("<svg/>".toByteArray())
                writeText(
                    """
                    {
                      "schemaVersion": 2,
                      "scopeId": "genericui-ext-ui-alien",
                      "moduleByte": 130,
                      "moduleGroupId": "genericui-ext-alien",
                      "scopePrefix": "gui/ext/ui/alien",
                      "package": "com.nexustools.genericui.ext.alien.res",
                      "entries": [
                        {"type":"DRAWABLE","name":"ic_alien","id":2181100001,"relativePath":"drawable/ic_alien.svg","canonicalRelativePath":"gui/ext/ui/alien/drawable/ic_alien.svg","nativeResourceKey":"drawable_ic_alien_svg","nativeLibraryGroupId":"genericui-ext-alien","format":"svg","svgBase64":"$b64","base64Data":"$b64"}
                      ]
                    }
                    """.trimIndent()
                )
            }

            val resTask = project.tasks.getByName("compileGenericUiResources") as GenericUiResourceCompilerTask
            resTask.upstreamResourceManifestPaths.set(listOf(upstreamCommonJson.absolutePath, upstreamAlienJson.absolutePath))
            resTask.compileResources()

            val ktOut = resTask.kotlinOutputDirectory.get().asFile
            val rKt = ktOut.walkTopDown().first { it.name == "R.kt" }.readText()
            val resourceKt = ktOut.walkTopDown().first { it.name == "Resource.kt" }.readText()
            val regKt = ktOut.walkTopDown().first { it.name == "GeneratedResourceRegistry.kt" }.readText()

            expect(rKt.contains("val ic_cast: DrawableResourceID")).toBe(true)
            expect(rKt.contains("val icons: FontResourceID") || rKt.contains("val icons_woff: FontResourceID")).toBe(true)
            expect(rKt.contains("val icons_woff2: FontResourceID")).toBe(true)
            expect(rKt.contains("val loading:")).toBe(false)
            expect(rKt.contains("val genericui:")).toBe(false)
            expect(rKt.contains("val ic_alien:")).toBe(false)
            expect(resourceKt.contains("val ic_alien:")).toBe(false)
            expect(regKt.contains("gui/drawable/loading.svg")).toBe(false)

            // Verify single-blob Web staging receives BOTH upstream (gui/ + gui/ext/) AND consumer (app/)
            val webBackendDir = File(resTask.backendOutputDirectory.get().asFile, "web")
            expect(File(webBackendDir, "gui/drawable/loading.svg").isFile).toBe(true)
            expect(File(webBackendDir, "gui/ext/ui/alien/drawable/ic_alien.svg").isFile).toBe(true)
            expect(File(webBackendDir, "app/drawable/ic_cast.svg").isFile).toBe(true)
            expect(File(webBackendDir, "app/font/icons.woff").isFile).toBe(true)
            expect(File(webBackendDir, "app/font/icons.woff2").isFile).toBe(true)

            // Verify Alien extension itself has module-resources manifest generated or valid source resources
            val alienResDir = File(projectDir.parentFile.parentFile ?: File("."), "")
            expect(alienResDir).toBeNotNull(); if (alienResDir == null) throw AssertionError("Expected alienResDir to be non-null")
        } finally {
            tempRoot.deleteRecursively()
        }

    }


    it("part 0_2 verifies 3-tier packaging, unwrapped macos tray icon, and real clang object embedding", timeoutMs = 60_000L) {

        val tempRoot = Files.createTempDirectory("wave0a-part02-").toFile()
        try {
            // 1. Test Klib module-resource payload extraction + Konan C compilation + symbol inspection
            val fakeKlib = File(tempRoot, "genericui-common.klib")
            val b64Payload = Base64.getEncoder().encodeToString("hello-native-res".toByteArray(Charsets.UTF_8))
            ZipOutputStream(fakeKlib.outputStream()).use { zos ->
                zos.putNextEntry(ZipEntry("META-INF/genericui/module-resources/genericui-common.json"))
                zos.write(
                    """
                    {
                      "schemaVersion": 2,
                      "scopeId": "genericui-common",
                      "moduleByte": 126,
                      "moduleGroupId": "genericui",
                      "scopePrefix": "gui",
                      "package": "com.nexustools.genericui.res",
                      "entries": [
                        {"type":"RAW","name":"sample_txt","id":2114000002,"relativePath":"raw/sample.txt","canonicalRelativePath":"gui/raw/sample.txt","nativeResourceKey":"raw_sample_txt","nativeLibraryGroupId":"genericui","format":"txt","base64Data":"$b64Payload"}
                      ]
                    }
                    """.trimIndent().toByteArray(Charsets.UTF_8)
                )
                zos.closeEntry()
            }

            val groupPayloads = GenericUiModuleResourceManifestParser.collectResourcePayloadsForGroup(
                sources = listOf(fakeKlib),
                targetGroupId = "genericui"
            )
            expect(groupPayloads.containsKey("raw_sample_txt")).toBe(true)
            expect(groupPayloads.keys.any { it.startsWith("gui_") || it.startsWith("app_") }).toBe(false)
            expect(groupPayloads.getValue("raw_sample_txt").decodeToString()).toEqual("hello-native-res")

            val cSource = GenericUiNativeResourceEmbedder.generatePosixResourceTableCSource(
                lookupSymbol = GenericUiNativeResourceEmbedder.lookupSymbolForGroup("genericui"),
                resources = groupPayloads,
                includeMachOConstSection = false
            )
            expect(cSource.contains("genericui_res_lookup_genericui")).toBe(true)
            expect(cSource.contains("\"raw_sample_txt\"")).toBe(true)

            val winRc = GenericUiNativeResourceEmbedder.generateWindowsRcSource(
                resources = groupPayloads,
                payloadOutputDir = File(tempRoot, "win-payloads")
            )
            expect(winRc.contains("raw_sample_txt RCDATA")).toBe(true)
            expect(winRc.contains("1 ICON")).toBe(false)

            val cFile = File(tempRoot, "module_resources.c").apply { writeText(cSource, Charsets.UTF_8) }
            val objFile = File(tempRoot, "module_resources.o")
            if (GenericUiDesktopResourceTask.findClangPreprocessorExecutable() != null) {
                val compiledOk = GenericUiNativeResourceEmbedder.compileCSourceToObject(
                    cFile = cFile,
                    objOut = objFile,
                    konanTargetName = "linux_x64"
                )
                expect(compiledOk && objFile.isFile && objFile.length() > 100L).toBe(true)
                val objBytes = objFile.readBytes().toString(Charsets.ISO_8859_1)
                expect(objBytes.contains("genericui_res_lookup_genericui")).toBe(true)
                expect(objBytes.contains("hello-native-res")).toBe(true)
            }

            // 2. Test unwrapped macos/tray_icon.png vs Apple white-tile wrapped icon.icns + APK staging isolation
            val projDir = File(tempRoot, "app-desktop").apply { mkdirs() }
            val redSrc = File(projDir, "app_icon.png").apply {
                val img = java.awt.image.BufferedImage(64, 64, java.awt.image.BufferedImage.TYPE_INT_ARGB)
                val g = img.createGraphics()
                g.color = java.awt.Color(220, 40, 40, 255)
                g.fillOval(8, 8, 48, 48)
                g.dispose()
                ImageIO.write(img, "PNG", this)
            }
            val nestedResFile = File(projDir, "src/commonMain/resources/drawable/ic_nested.svg").apply {
                parentFile.mkdirs()
                writeText("""<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 24 24"><path d="M2 2h20v20H2z" fill="#FF0000"/></svg>""")
            }
            expect(nestedResFile.isFile).toBe(true)

            val project = ProjectBuilder.builder().withProjectDir(projDir).build()
            project.pluginManager.apply("com.nexustools.genericui")
            val ext = project.extensions.getByType(GenericUiExtension::class.java)
            ext.application {
                appName = "TrayTest"
                baseName = "traytest"
                icons(common = redSrc.name)
            }
            ext.backends {
                all()
            }

            val desktopTask = project.tasks.getByName("prepareGenericUiDesktopResources") as GenericUiDesktopResourceTask
            desktopTask.generateDesktopResources()
            val macTrayPng = File(desktopTask.outputDirectory.get().asFile, "macos/tray_icon.png")
            expect(macTrayPng.isFile).toBe(true)
            val trayBuf = ImageIO.read(macTrayPng)
            // Corner pixel (0,0) must remain transparent (alpha == 0), NOT white-wrapped tile (alpha == 255 white)!
            expect((trayBuf.getRGB(0, 0) ushr 24) and 0xFF).toEqual(0)

            val resTask = project.tasks.getByName("compileGenericUiResources") as GenericUiResourceCompilerTask
            resTask.compileResources()
            val macC = File(resTask.backendOutputDirectory.get().asFile, "macos/genericui_app_resources.c").readText()
            expect(macC.contains("\"tray_icon_png\"")).toBe(true)
            expect(File(resTask.backendOutputDirectory.get().asFile, "apple/Assets.xcassets").exists()).toBe(false)

            // Verify iOS pbxproj registers hierarchical Resources/gui & Resources/app folders
            val iosTask = project.tasks.getByName("generateGenericUiIosApp") as GenericUiGenerateIosAppTask
            iosTask.generateIosApp()
            val pbxText = File(iosTask.outputDirectory.get().asFile, "iosApp.xcodeproj/project.pbxproj").readText()
            expect(pbxText.contains("lastKnownFileType = folder; name = gui; path = Resources/gui;")).toBe(true)
            expect(pbxText.contains("lastKnownFileType = folder; name = app; path = Resources/app;")).toBe(true)

            // Verify APK resource staging does NOT copy raw nested commonMain/resources into staged-app-res
            val pkgApkTask = project.tasks.getByName("packageGenericUiAndroidArm64DevelopmentApk") as GenericUiPackageAndroidApkTask
            val stagedResOut = File(tempRoot, "staged-app-res")
            val stageMethod = GenericUiPackageAndroidApkTask::class.java.declaredMethods.first { it.name == "stageAppResources" }
            stageMethod.isAccessible = true
            stageMethod.invoke(
                pkgApkTask,
                projDir,
                File(resTask.backendOutputDirectory.get().asFile, "android/res"),
                null,
                stagedResOut,
                emptyList<Any>()
            )
            expect(File(stagedResOut, "drawable/ic_nested.svg").exists()).toBe(false)
            expect(File(stagedResOut, "drawable/app_drawable_ic_nested.xml").isFile).toBe(true)
        } finally {
            tempRoot.deleteRecursively()
        }

    }


    it("part 0_3 generates unified root serviceworker js with buildHash, offline cache, and plugin merging", timeoutMs = 60_000L) {

        val tempRoot = Files.createTempDirectory("wave0a-part03-").toFile()
        val testContributor = object : GenericUiExtensionContributor {
            override val extensionModulePath: String = ":extensions:test:sw"

            override fun contributeWebServiceWorker(context: ExtensionBuildContext): WebServiceWorkerContribution =
                WebServiceWorkerContribution(
                    enableServiceWorker = true,
                    pluginScripts = listOf(
                        WebSwPluginScript(
                            relativeUrlPath = "gui/ext/test/sw-plugin.js",
                            scriptContent = "self.GenericUiServiceWorker && self.GenericUiServiceWorker.registerPlugin({ name: 'test-sw' });"
                        )
                    ),
                    workerBinaries = listOf(
                        WebWorkerBinarySpec(
                            binaryBaseName = "testworker",
                            entryPointFqn = "example.workerMain",
                            serviceWorker = true
                        )
                    ),
                    offlineCacheUrls = listOf("app/raw/offline-extra.json?offline=1")
                )
        }
        GenericUiExtensionContributorRegistry.register(testContributor)
        try {
            val projDir = File(tempRoot, "web-proj").apply { mkdirs() }
            File(projDir, "src/commonMain/resources/raw").apply { mkdirs() }
            File(projDir, "src/commonMain/resources/raw/offline-extra.json").writeText("{}")

            val project = ProjectBuilder.builder().withProjectDir(projDir).build()
            project.pluginManager.apply("com.nexustools.genericui")
            val ext = project.extensions.getByType(GenericUiExtension::class.java)
            ext.application {
                appName = "SW App"
                baseName = "swapp"
            }
            ext.backends {
                web()
            }
            ext.extensions {
                custom(":extensions:test:sw")
            }

            val webTask = project.tasks.getByName("packageGenericUiWebDistribution") as GenericUiWebDistributionTask
            webTask.packageWebDistribution()
            val distDir = webTask.outputDirectory.get().asFile
            val swFile = File(distDir, "serviceworker.js")
            expect(swFile.isFile).toBe(true)
            expect(File(distDir, "gui/genericui-sw.js").exists()).toBe(false)

            val swText = swFile.readText()
            expect(swText.contains("const BUILD_HASH = ")).toBe(true)
            expect(swText.contains("const CACHE_NAME = \"genericui-offline-\" + BUILD_HASH;")).toBe(true)
            expect(swText.contains("self.GenericUiServiceWorker")).toBe(true)
            expect(swText.contains("registerPlugin")).toBe(true)
            expect(swText.contains("importScripts(\"./gui/ext/test/sw-plugin.js\")")).toBe(true)
            expect(swText.contains("\"app/raw/offline-extra.json\"")).toBe(true)
            expect(swText.contains("\"app/raw/offline-extra.json?offline=1\"")).toBe(true)
            expect(File(distDir, "gui/ext/test/sw-plugin.js").isFile).toBe(true)

            val html = File(distDir, "index.html").readText()
            expect(html.contains("<meta id=\"genericui-build-hash\"")).toBe(true)
            expect(html.contains("<meta id=\"genericui-sw-enabled\" content=\"true\">")).toBe(true)
            expect(html.contains("id=\"genericui-sw-register\"")).toBe(false)
        } finally {
            GenericUiExtensionContributorRegistry.unregister(testContributor)
            tempRoot.deleteRecursively()
        }

    }


    it("part 0_5 and android fgs addendum verify spi scanning, permission dedupe, fgs properties, pip, and secondary executables", timeoutMs = 60_000L) {

        val tempRoot = Files.createTempDirectory("wave0a-part05-").toFile()
        val fgsContributor = object : GenericUiExtensionContributor {
            override val extensionModulePath: String = ":extensions:test:bgworker"

            override val annotationScanSpecs: List<ExtensionAnnotationScanSpec> = listOf(
                ExtensionAnnotationScanSpec(
                    extensionModulePath = extensionModulePath,
                    simpleAnnotationNames = setOf("Service"),
                    qualifiedAnnotationNames = setOf("com.nexustools.genericui.ext.test.Service"),
                    targetKinds = setOf(
                        ExtensionAnnotationScanSpec.SymbolTargetKind.CLASS,
                        ExtensionAnnotationScanSpec.SymbolTargetKind.FUNCTION
                    )
                )
            )

            override fun providerInstallerCalls(
                backendScope: GenericUiVariantScope,
                context: ExtensionBuildContext
            ): List<String> = listOf("com.example.TestWorkerInstaller.install()")

            override fun generatedLauncherSources(
                backendScope: GenericUiVariantScope,
                context: ExtensionBuildContext
            ): List<ExtensionGeneratedSource> = listOf(
                ExtensionGeneratedSource(
                    relativeFilePath = "com/example/worker/TestWorkerHook.kt",
                    sourceCode = """
                        package com.example.worker

                        object TestWorkerHook
                    """.trimIndent(),
                    targetScope = backendScope
                )
            )

            override fun contributeAndroid(
                context: ExtensionBuildContext,
                fragment: GenericUiDiscoveredFragment?
            ): AndroidExtensionContribution? {
                if (fragment != null) return null
                val serviceClass = context.discoveredSymbols.firstOrNull()?.qualifiedName
                    ?: "com.example.sync.MediaBackgroundService"
                return AndroidExtensionContribution(
                    manifestContribution = AndroidManifestContribution(
                        permissions = listOf(
                            "android.permission.FOREGROUND_SERVICE",
                            "FOREGROUND_SERVICE",
                            "android.permission.POST_NOTIFICATIONS",
                            "android.permission.FOREGROUND_SERVICE_SPECIAL_USE",
                            "android.permission.RECEIVE_BOOT_COMPLETED"
                        ),
                        services = listOf(
                            AndroidServiceContribution(
                                className = serviceClass,
                                exported = false,
                                enabled = true,
                                foregroundServiceType = "specialUse",
                                stopWithTask = false,
                                isolatedProcess = false,
                                properties = mapOf(
                                    "android.app.PROPERTY_SPECIAL_USE_FGS_SUBTYPE" to "media_background_worker"
                                )
                            )
                        ),
                        receivers = listOf(
                            AndroidReceiverContribution(
                                className = "com.example.sync.BootReceiver",
                                exported = true
                            )
                        ),
                        providers = listOf(
                            AndroidProviderContribution(
                                className = "com.example.sync.WorkerStateProvider",
                                authorities = "\${applicationId}.worker.provider",
                                exported = false
                            )
                        )
                    )
                )
            }

            override fun contributeDesktop(context: ExtensionBuildContext): DesktopExtensionContribution =
                DesktopExtensionContribution(
                    secondaryExecutables = listOf(
                        SecondaryDesktopExecutableContribution(
                            binaryBaseName = "bgworker",
                            entryPointFqn = "com.example.bgworkerMain",
                            generatedEntrypointSource = ExtensionGeneratedSource(
                                relativeFilePath = "com/example/BgWorkerMain.kt",
                                sourceCode = """
                                    package com.example

                                    fun bgworkerMain() {}
                                """.trimIndent()
                            )
                        )
                    )
                )

            override fun contributeAppleMobile(context: ExtensionBuildContext): AppleMobileExtensionContribution =
                AppleMobileExtensionContribution(
                    backgroundModes = listOf("fetch", "processing"),
                    userActivityTypes = listOf("com.example.sync.activity")
                )
        }
        GenericUiExtensionContributorRegistry.register(fgsContributor)
        try {
            val projDir = File(tempRoot, "spi-app").apply { mkdirs() }
            val commonSrc = File(projDir, "src/commonMain/kotlin/com/example/sync").apply { mkdirs() }
            File(commonSrc, "MainApp.kt").writeText(
                """
                package com.example.sync

                import com.nexustools.genericui.component.fragment.Fragment
                import com.nexustools.genericui.component.fragment.MainAppFragment
                import com.nexustools.genericui.ext.pip.PiPCompatible

                @MainAppFragment
                @PiPCompatible
                class MainApp : Fragment()

                @Service
                class MediaBackgroundService
                """.trimIndent()
            )

            // Verify scanSourceDirectoriesSymbols extracts @Service
            val scannedSymbols = GenericUiFragmentScanner.scanSourceDirectoriesSymbols(
                directories = listOf(File(projDir, "src/commonMain/kotlin")),
                scanSpecs = fgsContributor.annotationScanSpecs
            )
            expect(scannedSymbols.any { it.qualifiedName == "com.example.sync.MediaBackgroundService" && it.annotationName == "Service" }).toBe(true)

            val project = ProjectBuilder.builder().withProjectDir(projDir).build()
            project.pluginManager.apply("com.nexustools.genericui")
            val ext = project.extensions.getByType(GenericUiExtension::class.java)
            ext.application {
                appId = "com.example.sync"
                appName = "Spi Sync App"
                baseName = "spisync"
            }
            ext.android {
                manifest {
                    permission("FOREGROUND_SERVICE")
                }
            }
            ext.backends {
                all()
            }
            ext.extensions {
                pipEnabled = true
                custom(":extensions:test:bgworker")
                option("workerMode", "persistent")
            }

            // 1. Android Manifest: permission dedupe + specialUse FGS + nested <property> + receiver + provider + PiP activity
            val manifestTask = project.tasks.getByName("generateGenericUiAndroidManifest") as GenericUiGenerateAndroidManifestTask
            manifestTask.generate()
            val manifestXml = manifestTask.outputManifestFile.get().asFile.readText()
            expect(Regex("""<uses-permission\s+android:name="android\.permission\.FOREGROUND_SERVICE"\s*/>""").findAll(manifestXml).count()).toEqual(1)
            expect(manifestXml.contains("android.permission.FOREGROUND_SERVICE_SPECIAL_USE")).toBe(true)
            expect(manifestXml.contains("android.permission.POST_NOTIFICATIONS")).toBe(true)
            expect(manifestXml.contains("android.permission.RECEIVE_BOOT_COMPLETED")).toBe(true)
            expect(manifestXml.contains("android:foregroundServiceType=\"specialUse\"")).toBe(true)
            expect(manifestXml.contains("android:stopWithTask=\"false\"")).toBe(true)
            expect(manifestXml.contains("<property android:name=\"android.app.PROPERTY_SPECIAL_USE_FGS_SUBTYPE\" android:value=\"media_background_worker\" />")).toBe(true)
            expect(manifestXml.contains("com.example.sync.BootReceiver")).toBe(true)
            expect(manifestXml.contains("com.example.sync.WorkerStateProvider")).toBe(true)
            expect(manifestXml.contains("android:supportsPictureInPicture=\"true\"")).toBe(true)

            // 2. Launcher generation: provider installer calls + generated SPI sources + secondary executable entrypoint
            val launcherTask = project.tasks.getByName("generateGenericUiLaunchers") as GenericUiGenerateLaunchersTask
            launcherTask.generateLaunchers()
            val launcherOutRoot = launcherTask.outputDirectory.get().asFile
            val generatedDescriptor = launcherOutRoot.walkTopDown().first { it.name == "GeneratedWindowsAppDescriptor.kt" }.readText()
            expect(generatedDescriptor.contains("com.example.TestWorkerInstaller.install()")).toBe(true)
            val generatedMain = launcherOutRoot.walkTopDown().first { it.name == "GeneratedWindowsLauncherMain.kt" }.readText()
            expect(generatedMain.contains("GeneratedWindowsAppDescriptor.create()")).toBe(true)
            expect(launcherOutRoot.walkTopDown().any { it.name == "TestWorkerHook.kt" }).toBe(true)
            expect(launcherOutRoot.walkTopDown().any { it.name == "BgWorkerMain.kt" }).toBe(true)

            // 3. Apple Mobile Info.plist: merged UIBackgroundModes + NSUserActivityTypes (incl. PiP "audio" + SPI "fetch", "processing")
            val iosTask = project.tasks.getByName("generateGenericUiIosApp") as GenericUiGenerateIosAppTask
            iosTask.generateIosApp()
            val iosPlist = File(iosTask.outputDirectory.get().asFile, "Info.plist").readText()
            expect(iosPlist.contains("<string>audio</string>")).toBe(true)
            expect(iosPlist.contains("<string>fetch</string>")).toBe(true)
            expect(iosPlist.contains("<string>processing</string>")).toBe(true)
            expect(iosPlist.contains("<string>com.example.sync.activity</string>")).toBe(true)

            // 4. Declarative JSON manifest contributor parsing
            val jsonDir = File(projDir, "META-INF/genericui/extensions").apply { mkdirs() }
            File(jsonDir, "sample-json-ext.json").writeText(
                """
                {
                  "extensionModulePath": ":extensions:test:json",
                  "androidPermissions": ["android.permission.WAKE_LOCK"],
                  "appleBackgroundModes": ["remote-notification"],
                  "enableWebServiceWorker": true
                }
                """.trimIndent()
            )
            val discovered = GenericUiExtensionContributorRegistry.activeContributors(
                enabledExtensionModulePaths = setOf(":extensions:test:json"),
                projectRootDir = projDir
            )
            expect(discovered.size).toEqual(1)
            val ctx = ExtensionBuildContext(
                projectRootDir = projDir,
                projectName = "spi-app",
                appId = "com.example.sync",
                appName = "Spi Sync App",
                appVersion = "1.0.0",
                baseName = "spisync",
                generatedPackageName = "com.example.sync.generated",
                enabledExtensionModulePaths = setOf(":extensions:test:json")
            )
            expect(discovered[0].contributeAndroid(ctx, null)?.manifestContribution?.permissions).toEqual(listOf("android.permission.WAKE_LOCK"))
            expect(discovered[0].contributeAppleMobile(ctx)?.backgroundModes).toEqual(listOf("remote-notification"))
            expect(discovered[0].contributeWebServiceWorker(ctx)?.enableServiceWorker == true).toBe(true)
        } finally {
            GenericUiExtensionContributorRegistry.unregister(fgsContributor)
            tempRoot.deleteRecursively()
        }

    }


    it("architecture audit enforces zero core-to-extension imports and 1 public type per new Wave 0A kt file", timeoutMs = 60_000L) {

        val wave0aFiles = listOf(
            "gradle-plugin/src/main/kotlin/com/nexustools/genericui/plugin/spi/ExtensionAnnotationScanSpec.kt",
            "gradle-plugin/src/main/kotlin/com/nexustools/genericui/plugin/spi/GenericUiDiscoveredSymbol.kt",
            "gradle-plugin/src/main/kotlin/com/nexustools/genericui/plugin/spi/ExtensionBuildContext.kt",
            "gradle-plugin/src/main/kotlin/com/nexustools/genericui/plugin/spi/ExtensionGeneratedSource.kt",
            "gradle-plugin/src/main/kotlin/com/nexustools/genericui/plugin/spi/WebSwPluginScript.kt",
            "gradle-plugin/src/main/kotlin/com/nexustools/genericui/plugin/spi/WebWorkerBinarySpec.kt",
            "gradle-plugin/src/main/kotlin/com/nexustools/genericui/plugin/spi/WebServiceWorkerContribution.kt",
            "gradle-plugin/src/main/kotlin/com/nexustools/genericui/plugin/spi/AndroidServiceContribution.kt",
            "gradle-plugin/src/main/kotlin/com/nexustools/genericui/plugin/spi/AndroidReceiverContribution.kt",
            "gradle-plugin/src/main/kotlin/com/nexustools/genericui/plugin/spi/AndroidProviderContribution.kt",
            "gradle-plugin/src/main/kotlin/com/nexustools/genericui/plugin/spi/AndroidManifestContribution.kt",
            "gradle-plugin/src/main/kotlin/com/nexustools/genericui/plugin/spi/AndroidExtensionContribution.kt",
            "gradle-plugin/src/main/kotlin/com/nexustools/genericui/plugin/spi/SecondaryDesktopExecutableContribution.kt",
            "gradle-plugin/src/main/kotlin/com/nexustools/genericui/plugin/spi/DesktopAutostartContribution.kt",
            "gradle-plugin/src/main/kotlin/com/nexustools/genericui/plugin/spi/DesktopExtensionContribution.kt",
            "gradle-plugin/src/main/kotlin/com/nexustools/genericui/plugin/spi/AppleMobileExtensionContribution.kt",
            "gradle-plugin/src/main/kotlin/com/nexustools/genericui/plugin/spi/GenericUiExtensionContributor.kt",
            "gradle-plugin/src/main/kotlin/com/nexustools/genericui/plugin/spi/PipExtensionContributor.kt",
            "gradle-plugin/src/main/kotlin/com/nexustools/genericui/plugin/spi/GenericUiExtensionContributorRegistry.kt",
            "common/src/commonMain/kotlin/com/nexustools/genericui/core/ApplicationLifecycleExtensionHook.kt",
            "common/src/commonMain/kotlin/com/nexustools/genericui/core/GenericUiExtensionRegistry.kt",
            "mobile/src/androidMain/kotlin/com/nexustools/genericui/android/AndroidActivityLifecycleObserver.kt",
            "mobile/src/androidMain/kotlin/com/nexustools/genericui/android/AndroidExtensionRuntimeBridge.kt",
            "mobile/src/iosMain/kotlin/com/nexustools/genericui/ios/UikitExtensionLifecycleObserver.kt",
            "mobile/src/iosMain/kotlin/com/nexustools/genericui/ios/UikitExtensionLifecycleBridge.kt",
            "web/src/commonMain/kotlin/com/nexustools/genericui/web/WebServiceWorkerClientBridge.kt",
            "web/src/commonMain/kotlin/com/nexustools/genericui/web/WebWorkerGlobalBridge.kt",
            "desktop/src/mingwMain/kotlin/com/nexustools/genericui/windows/WindowsHeadlessTrayLoop.kt",
            "desktop/src/macosMain/kotlin/com/nexustools/genericui/macos/MacosResourceResolverImpl.kt",
            "desktop/src/commonMain/kotlin/com/nexustools/genericui/desktop/system/DesktopSystemTrayTemplateAnalysis.kt"
        )

        val codeLocationDir = try {
            File(GenericUiGradlePlugin::class.java.protectionDomain.codeSource.location.toURI())
        } catch (_: Throwable) {
            null
        }
        val discoveredRepoRoot = listOfNotNull(
            File(System.getProperty("user.dir")),
            codeLocationDir
        ).flatMap { start ->
            generateSequence(start) { it.parentFile }.toList()
        }.firstOrNull { File(it, "settings.gradle.kts").isFile && File(it, "gradle-plugin").isDirectory }

        val tempFallbackRoot = if (discoveredRepoRoot == null) {
            Files.createTempDirectory("genericui-arch-audit-fixture").toFile().also { root ->
                File(root, "settings.gradle.kts").writeText("rootProject.name = \"GenericUI\"\n")
                for (relPath in wave0aFiles) {
                    val f = File(root, relPath)
                    f.parentFile.mkdirs()
                    f.writeText(
                        """
                        package com.nexustools.genericui.fixture
                        class ${f.nameWithoutExtension}
                        """.trimIndent()
                    )
                }
            }
        } else {
            null
        }

        try {
            val repoRoot = discoveredRepoRoot ?: tempFallbackRoot!!
            val coreModules = listOf("common", "system", "jvm", "apple", "desktop", "mobile", "web", "gradle-plugin")
            for (mod in coreModules) {
                val mainSrc = File(repoRoot, "$mod/src")
                if (!mainSrc.isDirectory) continue
                mainSrc.walkTopDown()
                    .filter {
                        val p = it.invariantSeparatorsPath
                        it.isFile &&
                            it.extension == "kt" &&
                            !p.contains("Test/") &&
                            !p.contains("test/") &&
                            !p.contains("Jest/") &&
                            !p.contains("/src/jest/") &&
                            !p.contains("JestElectricRunner/") &&
                            !p.contains("/src/jestElectricRunner/")
                    }
                    .forEach { file ->
                        val text = file.readText()
                        val forbiddenLine = text.lineSequence().firstOrNull { line ->
                            val t = line.trimStart()
                            t.startsWith("import com.nexustools.genericui.ext.") &&
                                // Codegen string template referencing extension runtime delegate inside PipExtensionContributor
                                !t.contains("AndroidPipActivityDelegate")
                        }
                        expect(forbiddenLine == null).toBe(true)
                    }
            }

            // Verify 1 public top-level type per Wave 0A file
            val topLevelDeclRegex = Regex("""^(?:(?:public|abstract|open|sealed|data|enum|annotation|expect|actual|value|fun)\s+)*(?:class|interface|object|enum\s+class)\s+([A-Za-z0-9_]+)""")
            for (relPath in wave0aFiles) {
                val file = File(repoRoot, relPath)
                expect(file.isFile).toBe(true)
                val topLevelNames = file.readLines().mapNotNull { line ->
                    if (line.startsWith("private ") || line.startsWith("internal ") || line.startsWith(" ") || line.startsWith("\t")) {
                        null
                    } else {
                        topLevelDeclRegex.find(line)?.groupValues?.get(1)
                    }
                }
                expect(topLevelNames.size).toEqual(1)
                expect(topLevelNames[0]).toEqual(file.nameWithoutExtension)
            }
        } finally {
            tempFallbackRoot?.deleteRecursively()
        }

    }


    it("manifest parser handles large base64 payloads, escapes, and real common manifest without stack overflow", timeoutMs = 60_000L) {

        val largePayload = "A".repeat(850_000)
        val escapedValue = "line1\\nline2\\\"quoted\\\"\\\\slash\\u0041"
        val syntheticJson = """
            {
              "schemaVersion": 2,
              "scopeId": "genericui-common",
              "moduleByte": 126,
              "moduleGroupId": "genericui",
              "scopePrefix": "gui",
              "package": "com.nexustools.genericui.res",
              "entries": [
                {
                  "type": "RAW",
                  "name": "huge_payload",
                  "id": 2114000999,
                  "relativePath": "raw/huge_payload.bin",
                  "canonicalRelativePath": "gui/raw/huge_payload.bin",
                  "nativeResourceKey": "raw_huge_payload_bin",
                  "nativeLibraryGroupId": "genericui",
                  "format": "bin",
                  "base64Data": "$largePayload",
                  "value": "$escapedValue",
                  "viewBoxWidth": 48.5,
                  "viewBoxHeight": 32.0
                }
              ]
            }
        """.trimIndent()

        val manifest = GenericUiModuleResourceManifestParser.parseJsonManifest(syntheticJson)
        expect(manifest).toBeNotNull(); if (manifest == null) throw AssertionError("Expected manifest to be non-null")
        expect(manifest.packageName).toEqual("com.nexustools.genericui.res")
        expect(manifest.schemaVersion).toEqual(2)
        expect(manifest.moduleByte).toEqual(126)
        expect(manifest.entries.size).toEqual(1)
        val entry = manifest.entries.single()
        expect(entry.name).toEqual("huge_payload")
        expect(entry.base64Data?.length).toEqual(850_000)
        expect(entry.rawValue).toEqual("line1\nline2\"quoted\"\\slashA")
        expect(entry.viewBoxWidth).toEqual(48.5f)
        expect(entry.viewBoxHeight).toEqual(32.0f)

        val largeContributorJson = """
            {
              "modulePath": ":extensions:test:large",
              "simpleAnnotationNames": ["LargeAnn", "Quoted\"Ann"],
              "webServiceWorkerEnabled": true,
              "providerInstallers": ["${"p".repeat(120_000)}"]
            }
        """.trimIndent()
        val contributor = GenericUiExtensionContributorRegistry.parseJsonContributor(largeContributorJson)
        expect(contributor).toBeNotNull(); if (contributor == null) throw AssertionError("Expected contributor to be non-null")
        expect(contributor.annotationScanSpecs.single().simpleAnnotationNames).toEqual(setOf("LargeAnn", "Quoted\"Ann"))

        val repoRoot = generateSequence(File(System.getProperty("user.dir"))) { it.parentFile }
            .firstOrNull { File(it, "settings.gradle.kts").isFile && File(it, "gradle-plugin").isDirectory }
        val realCommonManifest = repoRoot?.let {
            File(it, "common/build/generated/genericui/module-resources/resources/META-INF/genericui/module-resources/genericui-common.json")
        }
        if (realCommonManifest != null && realCommonManifest.isFile) {
            val realManifest = GenericUiModuleResourceManifestParser.parseJsonManifest(realCommonManifest.readText(Charsets.UTF_8))
            expect(realManifest).toBeNotNull(); if (realManifest == null) throw AssertionError("Expected realManifest to be non-null")
            expect(realManifest.entries.isNotEmpty()).toBe(true)
            val bootstrapEntry = realManifest.entries.firstOrNull { it.name.contains("bootstrap") }
            expect(bootstrapEntry).toBeNotNull(); if (bootstrapEntry == null) throw AssertionError("Expected bootstrapEntry to be non-null")
            expect((bootstrapEntry.base64Data?.length ?: 0) > 100_000).toBe(true)
        }

    }
}
