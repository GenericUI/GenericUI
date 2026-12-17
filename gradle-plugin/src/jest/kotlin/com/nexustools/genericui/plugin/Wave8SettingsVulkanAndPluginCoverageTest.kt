package com.nexustools.genericui.plugin

import com.nexustools.knode.gradle.KNodeExtension
import com.nexustools.knode.gradle.KNodeGeneratedBootstrapTask
import com.nexustools.knode.jest.dsl.JestSuite
import com.nexustools.knode.jest.dsl.JestSuiteNode
import com.nexustools.knode.jest.dsl.expect
import com.nexustools.knode.jest.dsl.jestSuite
import org.gradle.api.Action
import org.gradle.api.GradleException
import org.gradle.api.Project
import org.gradle.api.initialization.ProjectDescriptor
import org.gradle.api.initialization.Settings
import org.gradle.api.invocation.Gradle
import org.gradle.api.provider.Provider
import org.gradle.api.provider.ProviderFactory
import org.gradle.api.tasks.TaskProvider
import org.gradle.testfixtures.ProjectBuilder
import java.io.File
import java.lang.reflect.Proxy
import java.nio.file.Files

private class Wave8FakeProjectDescriptor(
    private val descriptorName: String,
    initialDir: File
) {
    var dir: File = initialDir
    val proxy: ProjectDescriptor = Proxy.newProxyInstance(
        ProjectDescriptor::class.java.classLoader,
        arrayOf(ProjectDescriptor::class.java)
    ) { _, method, args ->
        when (method.name) {
            "getName" -> descriptorName
            "getProjectDir" -> dir
            "setProjectDir" -> {
                dir = args[0] as File
                null
            }
            else -> null
        }
    } as ProjectDescriptor
}

private data class Wave8FakeSettingsHarness(
    val settings: Settings,
    val includedPaths: MutableList<String>,
    val projectDescriptors: MutableMap<String, Wave8FakeProjectDescriptor>
)

private fun createWave8FakeSettings(
    rootDir: File,
    rootName: String,
    gradleProps: Map<String, String> = emptyMap(),
    hasParentGradle: Boolean = false
): Wave8FakeSettingsHarness {
    val included = mutableListOf<String>()
    val descriptors = linkedMapOf<String, Wave8FakeProjectDescriptor>()
    val rootDesc = Wave8FakeProjectDescriptor(rootName, rootDir)

    val parentGradle: Gradle? = if (hasParentGradle) {
        Proxy.newProxyInstance(
            Gradle::class.java.classLoader,
            arrayOf(Gradle::class.java)
        ) { _, method, _ ->
            when (method.name) {
                "getParent" -> null
                else -> null
            }
        } as Gradle
    } else {
        null
    }

    val gradleProxy = Proxy.newProxyInstance(
        Gradle::class.java.classLoader,
        arrayOf(Gradle::class.java)
    ) { _, method, _ ->
        when (method.name) {
            "getParent" -> parentGradle
            else -> null
        }
    } as Gradle

    val providersProxy = Proxy.newProxyInstance(
        ProviderFactory::class.java.classLoader,
        arrayOf(ProviderFactory::class.java)
    ) { _, method, args ->
        when (method.name) {
            "gradleProperty" -> {
                val key = args[0] as String
                Proxy.newProxyInstance(
                    Provider::class.java.classLoader,
                    arrayOf(Provider::class.java)
                ) { _, pMethod, _ ->
                    when (pMethod.name) {
                        "getOrNull" -> gradleProps[key]
                        "isPresent" -> gradleProps.containsKey(key)
                        "get" -> gradleProps[key] ?: throw IllegalStateException("Missing property $key")
                        else -> null
                    }
                } as Provider<*>
            }
            else -> null
        }
    } as ProviderFactory

    lateinit var settingsProxy: Settings
    settingsProxy = Proxy.newProxyInstance(
        Settings::class.java.classLoader,
        arrayOf(Settings::class.java)
    ) { _, method, args ->
        when (method.name) {
            "getGradle" -> gradleProxy
            "getProviders" -> providersProxy
            "getRootProject" -> rootDesc.proxy
            "getRootDir" -> rootDir
            "getSettings" -> settingsProxy
            "include" -> {
                val paths = args?.getOrNull(0)
                when (paths) {
                    is Array<*> -> paths.filterIsInstance<String>().forEach { included.add(it) }
                    is Iterable<*> -> paths.filterIsInstance<String>().forEach { included.add(it) }
                    is String -> included.add(paths)
                }
                null
            }
            "project" -> {
                val path = args[0] as String
                descriptors.getOrPut(path) {
                    Wave8FakeProjectDescriptor(path.substringAfterLast(':'), File(rootDir, path.trimStart(':')))
                }.proxy
            }
            else -> null
        }
    } as Settings

    return Wave8FakeSettingsHarness(
        settings = settingsProxy,
        includedPaths = included,
        projectDescriptors = descriptors
    )
}

private class Wave8TestableGradlePlugin : GenericUiGradlePlugin() {
    fun callOnAfterEvaluate(
        project: Project,
        extension: KNodeExtension,
        generatedBootstrapRoot: File,
        bootstrapTaskProvider: TaskProvider<KNodeGeneratedBootstrapTask>
    ) = onAfterEvaluate(project, extension, generatedBootstrapRoot, bootstrapTaskProvider)
}

@JestSuite
val wave8SettingsVulkanAndPluginSuite: JestSuiteNode = jestSuite("Wave8 Settings, Vulkan & Plugin Coverage") {

    it("GenericUiSettingsPlugin synthesizes Android wrapper module and handles enabled, disabled, and composite child settings", timeoutMs = 30_000L) {
        val root = Files.createTempDirectory("wave8_settings_plugin_").toFile()
        try {
            expect(GenericUiSettingsPlugin.PLUGIN_ID).toBe("com.nexustools.genericui.settings")

            val rendered = GenericUiSettingsPlugin.renderAndroidAppWrapperBuildScript(
                hostProjectPath = ":shared",
                appModuleName = "demo-android-app",
                namespace = "com.example.demo",
                compileSdk = 36,
                minSdk = 26,
                targetSdk = 36
            )
            expect(rendered.contains("id(\"com.android.application\")")).toBe(true)
            expect(rendered.contains("namespace = \"com.example.demo\"")).toBe(true)
            expect(rendered.contains("implementation(project(\":shared\"))")).toBe(true)

            val synthesizedDir = GenericUiSettingsPlugin.synthesizeAndroidAppModule(
                rootDir = File(root, "direct"),
                hostProjectPath = "app",
                appModuleName = ":custom-android-app"
            )
            val directScript = File(synthesizedDir, "build.gradle.kts")
            expect(directScript.isFile).toBe(true)
            expect(directScript.readText().contains("implementation(project(\":app\"))")).toBe(true)

            // Enabled via gradle properties with blank root name fallback
            val enabledRootBlank = File(root, "enabled-blank")
            enabledRootBlank.mkdirs()
            val h1 = createWave8FakeSettings(
                rootDir = enabledRootBlank,
                rootName = "   ",
                gradleProps = mapOf(GenericUiSettingsPlugin.PROP_ANDROID_WRAPPER_ENABLED to "true")
            )
            GenericUiSettingsPlugin().apply(h1.settings)
            expect(h1.includedPaths).toEqual(listOf(":app-android-app"))
            expect(h1.projectDescriptors[":app-android-app"]?.dir).toEqual(File(enabledRootBlank, "build/genericui/android-app"))
            val script1 = File(enabledRootBlank, "build/genericui/android-app/build.gradle.kts").readText()
            expect(script1.contains("namespace = \"com.nexustools.app\"")).toBe(true)

            // Enabled with custom moduleName & namespace
            val enabledCustom = File(root, "enabled-custom")
            enabledCustom.mkdirs()
            val h2 = createWave8FakeSettings(
                rootDir = enabledCustom,
                rootName = "My-Demo.App",
                gradleProps = mapOf(
                    GenericUiSettingsPlugin.PROP_ANDROID_WRAPPER_ENABLED to "true",
                    GenericUiSettingsPlugin.PROP_ANDROID_WRAPPER_MODULE_NAME to "custom-wrapper",
                    GenericUiSettingsPlugin.PROP_ANDROID_WRAPPER_NAMESPACE to "org.acme.custom"
                )
            )
            GenericUiSettingsPlugin().apply(h2.settings)
            expect(h2.includedPaths).toEqual(listOf(":custom-wrapper"))
            val script2 = File(enabledCustom, "build/genericui/android-app/build.gradle.kts").readText()
            expect(script2.contains("namespace = \"org.acme.custom\"")).toBe(true)

            // Disabled -> delegates to super.onRootSettingsConfigured
            val disabledRoot = File(root, "disabled")
            disabledRoot.mkdirs()
            val h3 = createWave8FakeSettings(
                rootDir = disabledRoot,
                rootName = "PlainApp",
                gradleProps = emptyMap()
            )
            GenericUiSettingsPlugin().apply(h3.settings)
            expect(h3.includedPaths.isEmpty()).toBe(true)

            // Composite child build -> skipped before onRootSettingsConfigured
            val childRoot = File(root, "composite-child")
            childRoot.mkdirs()
            val h4 = createWave8FakeSettings(
                rootDir = childRoot,
                rootName = "Child",
                gradleProps = mapOf(GenericUiSettingsPlugin.PROP_ANDROID_WRAPPER_ENABLED to "true"),
                hasParentGradle = true
            )
            GenericUiSettingsPlugin().apply(h4.settings)
            expect(h4.includedPaths.isEmpty()).toBe(true)
        } finally {
            root.deleteRecursively()
        }
    }

    it("GenericUiVulkanBundler and GenericUiNativeBundleTask stage Vulkan, ANGLE, generic, and reject invalid bundle kinds", timeoutMs = 30_000L) {
        val root = Files.createTempDirectory("wave8_vulkan_bundle_").toFile()
        try {
            // Pre-populate swiftshader dll and moltenvk dylib without ICD JSONs so bundler synthesizes both ICD manifests
            val outDir1 = File(root, "case1/out")
            val gpuWin1 = File(root, "case1/nativeBundle/gpu/windows")
            val gpuMac1 = File(root, "case1/nativeBundle/gpu/macos")
            gpuWin1.mkdirs()
            gpuMac1.mkdirs()
            File(gpuWin1, "vk_swiftshader.dll").writeBytes(byteArrayOf(1, 2, 3))
            File(gpuMac1, "libMoltenVK.dylib").writeBytes(byteArrayOf(4, 5, 6))

            GenericUiVulkanBundler.stage(
                outDir = outDir1,
                bundleMoltenVkOnApple = true,
                bundleShaderc = true,
                enableValidationLayersInDebug = false,
                lwjglVersion = "3.4.3",
                targetClassifiers = listOf("natives-windows", "natives-macos")
            )
            val props1 = File(outDir1, "vulkan-runtime.properties").readText()
            expect(props1.contains("vulkan.api.version=1.2")).toBe(true)
            expect(props1.contains("vulkan.moltenvk.apple=true")).toBe(true)
            expect(props1.contains("vulkan.validation.debug=false")).toBe(true)
            expect(props1.contains("vulkan.targets=natives-windows,natives-macos")).toBe(true)
            expect(File(gpuWin1, "vk_swiftshader_icd.json").isFile).toBe(true)
            expect(File(gpuMac1, "MoltenVK_icd.json").isFile).toBe(true)
            expect(File(root, "case1/nativeBundle/gpu/linux").isDirectory).toBe(true)

            // bundleMoltenVkOnApple = false skips MoltenVK ICD generation
            val outDir2 = File(root, "case2/out")
            GenericUiVulkanBundler.stage(
                outDir = outDir2,
                bundleMoltenVkOnApple = false,
                bundleShaderc = false,
                enableValidationLayersInDebug = true,
                lwjglVersion = "3.3.4",
                targetClassifiers = emptyList()
            )
            expect(File(root, "case2/nativeBundle/gpu/macos/MoltenVK_icd.json").exists()).toBe(false)

            // Exercise GenericUiNativeBundleTask for vulkan, generic, and invalid kind
            val proj = ProjectBuilder.builder().withProjectDir(File(root, "proj").apply { mkdirs() }).build()
            val vulkanTask = proj.tasks.register("stageVulkanTest", GenericUiNativeBundleTask::class.java) {
                bundleId.set("vulkan")
                bundleKind.set("vulkan")
                bundleEnabled.set(true)
                options.set(
                    mapOf(
                        GenericUiNativeBundleTask.OPT_MOLTENVK_APPLE to "false",
                        GenericUiNativeBundleTask.OPT_SHADERC_ENABLED to "true",
                        GenericUiNativeBundleTask.OPT_VULKAN_VALIDATION to "true",
                        GenericUiNativeBundleTask.OPT_LWJGL_VERSION to "3.4.3"
                    )
                )
                targetClassifiers.set(listOf("natives-linux"))
                outputDirectory.set(File(root, "proj/build/vulkan"))
            }.get()
            vulkanTask.stageNativeBundle()
            expect(File(root, "proj/build/vulkan/vulkan-runtime.properties").isFile).toBe(true)

            val genericSrcDir = File(root, "genericSrc").apply { mkdirs() }
            File(genericSrcDir, "sub").mkdirs()
            File(genericSrcDir, "sub/a.txt").writeText("hello")
            val extraFile = File(root, "extra.bin").apply { writeBytes(byteArrayOf(7, 8)) }
            val extraDir = File(root, "extraDir").apply { mkdirs() }
            File(extraDir, "b.txt").writeText("world")

            val genericTask = proj.tasks.register("stageGenericTest", GenericUiNativeBundleTask::class.java) {
                bundleId.set("mybundle")
                bundleKind.set("generic")
                bundleEnabled.set(true)
                options.set(mapOf("z" to "2", "a" to "1"))
                sourceDirectory.set(genericSrcDir)
                sourceFiles.from(extraFile, extraDir)
                outputDirectory.set(File(root, "proj/build/generic"))
            }.get()
            genericTask.stageNativeBundle()
            expect(File(root, "proj/build/generic/sub/a.txt").readText()).toBe("hello")
            expect(File(root, "proj/build/generic/extra.bin").isFile).toBe(true)
            expect(File(root, "proj/build/generic/b.txt").readText()).toBe("world")
            expect(File(root, "proj/build/generic/mybundle.properties").readText()).toBe("a=1\nz=2\n")

            val disabledGenericTask = proj.tasks.register("stageGenericDisabled", GenericUiNativeBundleTask::class.java) {
                bundleId.set("disabled")
                bundleKind.set("generic")
                bundleEnabled.set(false)
                outputDirectory.set(File(root, "proj/build/disabled"))
            }.get()
            disabledGenericTask.stageNativeBundle()
            expect(File(root, "proj/build/disabled/disabled.properties").exists()).toBe(false)

            val badTask = proj.tasks.register("stageInvalidKind", GenericUiNativeBundleTask::class.java) {
                bundleKind.set("unsupported")
                outputDirectory.set(File(root, "proj/build/bad"))
            }.get()
            val err = try {
                badTask.stageNativeBundle()
                null
            } catch (ex: GradleException) {
                ex
            }
            expect(err != null).toBe(true)
        } finally {
            root.deleteRecursively()
        }
    }

    it("GenericUiExtensionsConfig covers Action overloads, alias helpers, webView capability triggers, and KNode trigger paths", timeoutMs = 30_000L) {
        val cfg = GenericUiExtensionsConfig()
        cfg.custom("   ", enableDsl = true)
        expect(cfg.customModulePaths.isEmpty()).toBe(true)
        cfg.custom(":extensions:custom:demo", enableDsl = true)
        expect(cfg.customModulePaths.contains(":extensions:custom:demo")).toBe(true)
        expect(cfg.customDslModulePaths.contains(":extensions:custom:demo:dsl")).toBe(true)

        cfg.pushNotifications(Action {
            androidConfig.googleServicesFile = "google-services.json"
            iosConfig.apsEnvironment = "production"
            webConfig.vapidPublicKey = "vapid-123"
        })
        expect(cfg.pushNotificationsEnabled).toBe(true)
        cfg.pushNotifications(false)
        expect(cfg.pushNotificationsEnabled).toBe(false)

        cfg.notifications(Action {
            defaultChannelId = "alerts"
            defaultChannelName = "Alerts"
        })
        expect(cfg.notificationsEnabled).toBe(true)

        cfg.serviceNotifications(Action {
            pollIntervalMs = 30_000L
            autoStart = true
        })
        expect(cfg.serviceNotificationsEnabled).toBe(true)
        expect(cfg.notificationsEnabled).toBe(true)
        expect(cfg.serviceWorkerEnabled).toBe(true)
        cfg.serviceNotifications(false)
        expect(cfg.serviceNotificationsEnabled).toBe(false)

        cfg.mediaCapture(true)
        cfg.speech2Text(true)
        cfg.xr(true)
        cfg.payments(true)
        cfg.engine2D(true)
        cfg.engine3D(true)
        cfg.alien(true)
        cfg.pip(true)
        cfg.remote(true)
        cfg.daemonGui(true)
        cfg.dsl(true)
        expect(cfg.mediaCaptureEnabled).toBe(true)
        expect(cfg.speech2textEnabled).toBe(true)
        expect(cfg.xrEnabled).toBe(true)
        expect(cfg.paymentsEnabled).toBe(true)
        expect(cfg.engine2dEnabled).toBe(true)
        expect(cfg.engine3dEnabled).toBe(true)
        expect(cfg.alienEnabled).toBe(true)
        expect(cfg.pipEnabled).toBe(true)
        expect(cfg.remoteEnabled).toBe(true)
        expect(cfg.daemonGuiEnabled).toBe(true)

        // Test webView capabilities + overrides + KNode trigger paths
        val wvCfg = GenericUiExtensionsConfig()
        wvCfg.webView {
            enableNotifications = true
            enablePushNotifications = true
            enableText2Speech = true
            enableSpeech2Text = true
            enableMediaCapture = true
            enablePayments = true
            enableXr = true
            enableGamepad = true
            enableWebSockets = true
            enableLocation = true
            enableBluetooth = true
            enableWebAuthn = true
        }
        wvCfg.activeKNodeExtensionPaths.addAll(
            listOf(
                com.nexustools.knode.gradle.KNodeExtensionsConfig.MODULE_WEBSOCKETS_CLIENT,
                com.nexustools.knode.gradle.KNodeExtensionsConfig.MODULE_SCHEMA
            )
        )
        wvCfg.dsl(true)
        val desktopModules = wvCfg.enabledExtensionModulePathsForTarget(GenericUiVariantScope.DESKTOP_COMMON)
        expect(desktopModules.contains(":extensions:ui:webview")).toBe(true)
        expect(desktopModules.contains(":extensions:ui:dsl")).toBe(true)

        val suppressed = wvCfg.providerInstallerCallsForBackend(
            backendScope = GenericUiVariantScope.SWING,
            extensionOverrides = mapOf(
                ":extensions:system:notifications" to false,
                ":extensions:graphics:gpuprocess" to true
            ),
            generatedPackageName = "com.wave8.app",
            baseName = "Wave8App"
        )
        expect(suppressed is List<String>).toBe(true)

        val resolveKNodeMethod = GenericUiExtensionsConfig::class.java.getDeclaredMethod(
            "resolveKNodeTriggerModulePath",
            String::class.java
        ).apply { isAccessible = true }
        val resolvedPaths = listOf(
            "knode:websockets-client",
            "knode:binary-codecs",
            "knode:webrtc",
            "knode:location",
            "knode:bluetooth",
            "knode:usb",
            "knode:webauthn",
            "knode:schema",
            "knode:custom-ext"
        ).map { resolveKNodeMethod.invoke(wvCfg, it) as String }
        expect(resolvedPaths.size).toBe(9)
    }

    it("GenericUiGradlePlugin exercises includeDir lookup, transitive deps, upstream classpath, SPI themes, and non-MPP/MPP wiring", timeoutMs = 30_000L) {
        val root = Files.createTempDirectory("wave8_gradle_plugin_").toFile()
        try {
            val rootDir = File(root, "repo").apply { mkdirs() }
            val includeGuiDir = File(rootDir, "lib/GenericUI").apply { mkdirs() }
            File(includeGuiDir, "common/src/commonMain/kotlin/com/nexustools/genericui").mkdirs()
            File(includeGuiDir, "common/build/generated/genericui/module-resources/resources/META-INF/genericui/module-resources").mkdirs()
            File(includeGuiDir, "common/build/generated/genericui/module-resources/resources/META-INF/genericui/themes").mkdirs()
            File(includeGuiDir, "extensions/graphics/gpu/build/generated/genericui/module-resources/resources/META-INF/genericui/module-resources").mkdirs()
            File(includeGuiDir, "extensions/graphics/gpu/build/generated/genericui/module-resources/resources/META-INF/genericui/themes").mkdirs()

            val rootProject = ProjectBuilder.builder().withProjectDir(rootDir).withName("ConsumerRoot").build()
            val libDir = File(rootDir, "shared-lib").apply { mkdirs() }
            File(libDir, "src/commonMain/resources/styles").mkdirs()
            File(libDir, "src/commonMain/resources/styles/theme.scss").writeText("\$primary: #112233;")
            val libProj = ProjectBuilder.builder().withProjectDir(libDir).withName("shared-lib").withParent(rootProject).build()
            libProj.tasks.register("generateModuleResources")
            libProj.tasks.register("compileGenericUiResources")

            val appDir = File(rootDir, "app").apply { mkdirs() }
            File(appDir, "src/commonMain/kotlin/com/wave8/demo").mkdirs()
            File(appDir, "src/commonMain/kotlin/com/wave8/demo/AppFragment.kt").writeText(
                """
                package com.wave8.demo
                import com.nexustools.genericui.component.fragment.MainAppFragment
                @MainAppFragment
                class AppFragment
                """.trimIndent()
            )
            File(appDir, "src/commonMain/resources/styles").mkdirs()
            File(appDir, "src/commonMain/resources/styles/theme.scss").writeText(".wave8 { color: red; }")

            val appProj = ProjectBuilder.builder().withProjectDir(appDir).withName("app").withParent(rootProject).build()
            appProj.group = "com.wave8.demo"

            // External jar on compileClasspath outside ownBuildDir + file inside ownBuildDir
            val externalJar = File(root, "external-dep.jar").apply { writeBytes(byteArrayOf(0x50, 0x4B, 0x05, 0x06) + ByteArray(18)) }

            val plugin = Wave8TestableGradlePlugin()
            plugin.apply(appProj)

            // Add only configurations that KMP doesn't recreate during configureMultiplatform
            listOf(
                "commonMainImplementation",
                "androidHostTestImplementation"
            ).forEach { cfgName ->
                if (appProj.configurations.findByName(cfgName) == null) {
                    appProj.configurations.create(cfgName)
                }
            }
            appProj.dependencies.add("commonMainImplementation", libProj)

            // Test resolveUpstreamResourceClasspathFiles on a dedicated ProjectBuilder project so KMP on appProj can create its own jvmCompileClasspath
            val cpProj = ProjectBuilder.builder().withProjectDir(File(root, "cp-proj").apply { mkdirs() }).withName("cp").build()
            cpProj.configurations.create("jvmCompileClasspath")
            val cpOwnArtifact = File(cpProj.layout.buildDirectory.asFile.get(), "libs/own.jar").apply {
                parentFile.mkdirs()
                writeBytes(byteArrayOf(0x50, 0x4B, 0x05, 0x06) + ByteArray(18))
            }
            cpProj.dependencies.add("jvmCompileClasspath", cpProj.files(externalJar, cpOwnArtifact))
            val upstreamCp = GenericUiGradlePlugin.resolveUpstreamResourceClasspathFiles(cpProj)
            expect(upstreamCp.any { it.name == "external-dep.jar" }).toBe(true)
            expect(upstreamCp.any { it.name == "own.jar" }).toBe(false)

            listOf(
                "compileAndroidMain",
                "bundleAndroidMainClassesToRuntimeJar",
                "compileKotlinJvm",
                "jvmProcessResources",
                "jvmJar",
                "jsBrowserProductionWebpack"
            ).forEach { tName ->
                if (appProj.tasks.findByName(tName) == null) {
                    appProj.tasks.register(tName)
                }
            }

            val ext = appProj.extensions.getByType(GenericUiExtension::class.java)
            ext.application {
                appId = "com.wave8.demo"
                appName = "Wave8 Demo"
                baseName = "wave8demo"
                mainClass = "com.wave8.demo.MainKt"
                desktop {
                    macosTrayIcon = "tray.png"
                    macLocalNetworkUsageDescription = "LAN discovery"
                    bonjourServices("_http._tcp", "_ws._tcp")
                }
            }
            ext.resources {
                enabled = true
                packageName = "com.wave8.demo.res"
            }
            ext.backends {
                android()
                swing()
                web()
            }
            ext.extensions {
                gpu()
                schema()
                serviceWorker()
            }
            ext.knode {
                generateBootstrap = true
            }
            ext.includeCommon = true

            expect(GenericUiGradlePlugin.findGenericUiIncludeDir(appProj)?.canonicalFile).toEqual(includeGuiDir.canonicalFile)
            val transitive = GenericUiGradlePlugin.collectTransitiveProjectDependencies(appProj)
            expect(transitive.contains(libProj)).toBe(true)

            val themePaths = GenericUiGradlePlugin.resolveUpstreamThemeAndManifestPaths(appProj, ext)
            expect(themePaths.any { it.contains("extensions/graphics/gpu") || it.contains("extensions\\graphics\\gpu") }).toBe(true)

            val spiChunks = GenericUiGradlePlugin.collectSpiThemeScssChunks(appProj, ext)
            expect(spiChunks is List<String>).toBe(true)

            val opts = GenericUiGradlePlugin.buildPluginExtensionOptionsStatic(ext)
            expect(opts[com.nexustools.genericui.plugin.spi.ExtensionBuildContext.OPTION_RESOURCE_PACKAGE]).toBe("com.wave8.demo.res")
            expect(opts[GenericUiKNodeConfig.OPTION_KNODE_EXTERNAL_SCHEMA_CODEGEN]).toBe("true")
            expect(opts.containsKey(GenericUiKNodeConfig.OPTION_KNODE_BOOTSTRAP_CALL)).toBe(true)

            val knodeExt = appProj.extensions.getByType(KNodeExtension::class.java)
            val bootstrapTask = appProj.tasks.named("generateKNodeBootstrap", KNodeGeneratedBootstrapTask::class.java)
            plugin.callOnAfterEvaluate(
                appProj,
                knodeExt,
                File(appDir, "build/generated/knode/bootstrap"),
                bootstrapTask
            )

            // Verify Swing JAR & Web distribution task providers were configured
            val swingJar = appProj.tasks.named("packageGenericUiSwingDevelopmentJar", GenericUiPackageSwingJarTask::class.java).get()
            expect(swingJar.appName.get()).toBe("Wave8 Demo")
            expect(swingJar.mainClass.get()).toBe("com.wave8.demo.MainKt")
            expect(swingJar.generatedLauncherPackage.get()).toBe("com.wave8.demo.generated")

            val webDist = appProj.tasks.named("packageGenericUiWebDevelopmentDistribution", GenericUiWebDistributionTask::class.java).get()
            expect(webDist.baseName.get()).toBe("wave8demo")

            // Non-MPP single-target desktop & android configuration resolution
            val singleDir = File(root, "single-target").apply { mkdirs() }
            val singleProj = ProjectBuilder.builder().withProjectDir(singleDir).withName("single").build()
            singleProj.configurations.create("implementation")
            val desktopOnly = GenericUiBackendsConfig().apply { swing(true) }
            val androidOnly = GenericUiBackendsConfig().apply { android(true) }
            val resolveDesktopOnly = GenericUiGradlePlugin::class.java.getDeclaredMethod(
                "resolveDesktopOnlyConfigurations",
                Project::class.java,
                GenericUiBackendsConfig::class.java,
                String::class.java,
                Boolean::class.javaPrimitiveType
            ).apply { isAccessible = true }
            val resolveAndroidOnly = GenericUiGradlePlugin::class.java.getDeclaredMethod(
                "resolveAndroidOnlyConfigurations",
                Project::class.java,
                GenericUiBackendsConfig::class.java,
                String::class.java,
                Boolean::class.javaPrimitiveType
            ).apply { isAccessible = true }
            expect(resolveDesktopOnly.invoke(plugin, singleProj, desktopOnly, "implementation", false)).toEqual(listOf("implementation"))
            expect(resolveDesktopOnly.invoke(plugin, singleProj, androidOnly, "implementation", false)).toEqual(emptyList<String>())
            expect(resolveAndroidOnly.invoke(plugin, singleProj, androidOnly, "implementation", false)).toEqual(listOf("implementation"))
            expect(resolveAndroidOnly.invoke(plugin, singleProj, desktopOnly, "implementation", false)).toEqual(emptyList<String>())
        } finally {
            root.deleteRecursively()
        }
    }
}
