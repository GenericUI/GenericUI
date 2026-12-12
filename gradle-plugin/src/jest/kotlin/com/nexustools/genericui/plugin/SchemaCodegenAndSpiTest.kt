package com.nexustools.genericui.plugin

import com.nexustools.genericui.plugin.spi.ExtensionBuildContext
import com.nexustools.genericui.plugin.spi.GenericUiExtensionContributorRegistry
import com.nexustools.genericui.plugin.spi.SchemaExtensionContributor
import org.gradle.testfixtures.ProjectBuilder
import java.io.File
import java.nio.file.Files
import com.nexustools.knode.jest.dsl.JestSuite
import com.nexustools.knode.jest.dsl.JestSuiteNode
import com.nexustools.knode.jest.dsl.jestSuite

@JestSuite
val schemaCodegenAndSpiSuite: JestSuiteNode = jestSuite("SchemaCodegenAndSpiTest") {

    it("testSchemaDslWiringMediaAutoDependencyAndSpiContributor", timeoutMs = 30_000L) {

        val extConfig = GenericUiExtensionsConfig()
        expect(extConfig.schemaEnabled).toBe(false)
        expect(":extensions:data:schema" !in extConfig.enabledExtensionModulePaths()).toBe(true)

        extConfig.schema(true)
        expect(":extensions:data:schema" in extConfig.enabledExtensionModulePaths()).toBe(true)
        expect(":extensions:data:schema:dsl" !in extConfig.enabledExtensionModulePaths()).toBe(true)

        extConfig.dsl(true)
        expect(":extensions:data:schema:dsl" in extConfig.enabledExtensionModulePaths()).toBe(true)

        // Enabling media automatically activates schema without pulling in optional overlay chrome
        val mediaOnly = GenericUiExtensionsConfig().apply {
            media(true)
        }
        expect(mediaOnly.schemaEnabled).toBe(true)
        expect(mediaOnly.overlayEnabled).toBe(false)
        expect(":extensions:data:schema" in mediaOnly.enabledExtensionModulePaths()).toBe(true)
        expect(":extensions:media:media:overlay" !in mediaOnly.enabledExtensionModulePaths()).toBe(true)

        // Verify SPI registry includes SchemaExtensionContributor and emits registrar call across backends
        val registryContributors = GenericUiExtensionContributorRegistry.allContributors(null)
        expect(registryContributors.any { it === SchemaExtensionContributor }).toBe(true)

        val swingCalls = extConfig.providerInstallerCallsForBackend(
            backendScope = GenericUiVariantScope.SWING,
            generatedPackageName = "com.example.studio.generated"
        )
        expect("com.nexustools.genericui.ext.schema.SchemaExtension.install()" in swingCalls).toBe(true)
        expect("com.example.studio.generated.GeneratedSchemaRegistrar.ensureRegistered()" in swingCalls).toBe(true)

        val androidCalls = extConfig.providerInstallerCallsForBackend(
            backendScope = GenericUiVariantScope.ANDROID,
            generatedPackageName = "com.example.studio"
        )
        expect("com.nexustools.genericui.ext.schema.SchemaExtension.install()" in androidCalls).toBe(true)
        expect("com.example.studio.generated.GeneratedSchemaRegistrar.ensureRegistered()" in androidCalls).toBe(true)

        val schemaGui = GenericUiExtension().apply {
            backends.allDesktop()
            extensions.schema(true)
        }
        schemaGui.syncKNodeConfiguration(isConsumerApp = true)
        expect(com.nexustools.knode.gradle.KNodeExtensionsConfig.MODULE_SCHEMA in schemaGui.knode.extensions.enabledExtensionModulePaths()).toBe(true)
        expect(schemaGui.knode.extensions.extensionOptions[com.nexustools.knode.gradle.spi.KNodeSchemaExtensionContributor.OPTION_EXTERNAL_MANAGED]).toEqual("true")

        // Generated launcher sources are intentionally empty because generateGenericUiSchemas writes to commonMain
        val ctx = ExtensionBuildContext(
            projectRootDir = File("."),
            projectName = "studio",
            appId = "com.example.studio",
            appName = "Studio",
            appVersion = "1.0.0",
            baseName = "studio",
            generatedPackageName = "com.example.studio.generated",
            enabledExtensionModulePaths = setOf(":extensions:data:schema")
        )
        expect(SchemaExtensionContributor.generatedLauncherSources(GenericUiVariantScope.SWING, ctx).isEmpty()).toBe(true)

    }


    it("testCompileTimeSchemaCodegenEmitsStrictOneTypePerFileAndRegistrar", timeoutMs = 30_000L) {

        val tempRoot = Files.createTempDirectory("genericui_schema_codegen").toFile()
        try {
            val srcDir = File(tempRoot, "src/commonMain/kotlin/com/demo/model").apply { mkdirs() }
            val outDir = File(tempRoot, "build/generated/genericui/schema/commonMain/kotlin")

            File(srcDir, "DemoModels.kt").writeText(
                """
                package com.demo.model

                import com.nexustools.knode.schema.SchemaData
                import com.nexustools.knode.schema.SchemaEnabledWhen
                import com.nexustools.knode.schema.SchemaField
                import com.nexustools.knode.schema.SchemaIgnore
                import com.nexustools.knode.schema.SchemaVisibleWhen
                import com.nexustools.knode.schema.SchemaWidgetHint
                import com.nexustools.genericui.style.color.RgbaColor

                enum class RenderQuality {
                    LOW,
                    HIGH
                }

                @SchemaData(id = "audio_cfg", title = "Audio Config")
                data class AudioConfig(
                    @SchemaField(min = 0.0, max = 100.0, unit = "%")
                    val volume: Int = 80,
                    val muted: Boolean = false
                )

                @SchemaData(id = "studio_settings", title = "Studio Settings", description = "Main export profile")
                data class StudioSettings(
                    val enabled: Boolean = true,
                    val maxSizeMb: Long = 2048L,
                    @SchemaField(min = 0.0, max = 1.0, step = 0.05, precision = 2)
                    val opacity: Float = 0.9f,
                    @SchemaField(group = "video", legacyKeys = ["legacy_scale"])
                    val scale: Double = 1.5,
                    @SchemaField(required = true, maxLength = 64, placeholder = "Profile name")
                    val name: String = "Default",
                    val quality: RenderQuality = RenderQuality.HIGH,
                    val tags: List<String> = listOf("hdr", "stereo"),
                    val accent: RgbaColor = RgbaColor(255, 128, 0, 255),
                    val audio: AudioConfig = AudioConfig(),
                    @SchemaVisibleWhen(field = "enabled")
                    @SchemaEnabledWhen(field = "quality", equalsValue = "HIGH")
                    val highBitrateKbps: Int = 12000,
                    @SchemaIgnore
                    val transientCacheKey: String = "tmp"
                )
                """.trimIndent(),
                Charsets.UTF_8
            )

            val generated = SchemaExtensionContributor.generateSchemaSources(
                sourceDirectories = listOf(File(tempRoot, "src/commonMain/kotlin")),
                outputDirectory = outDir,
                registrarPackageName = "com.demo.generated"
            )

            expect(generated.size).toEqual(3)
            val audioFile = File(outDir, "com/demo/model/AudioConfigSchemaDescriptor.kt")
            val studioFile = File(outDir, "com/demo/model/StudioSettingsSchemaDescriptor.kt")
            val registrarFile = File(outDir, "com/demo/generated/GeneratedSchemaRegistrar.kt")
            expect(audioFile.isFile).toBe(true)
            expect(studioFile.isFile).toBe(true)
            expect(registrarFile.isFile).toBe(true)

            // Verify strict 1 public type per file in every generated file
            val topLevelTypeRegex = Regex("""(?m)^(?:object|class|interface|enum\s+class)\s+([A-Za-z_][A-Za-z0-9_]*)\b""")
            for (genFile in listOf(audioFile, studioFile, registrarFile)) {
                val text = genFile.readText()
                val declaredTypes = topLevelTypeRegex.findAll(text).map { it.groupValues[1] }.toList()
                expect(declaredTypes.size).toEqual(1)
                expect(declaredTypes.first()).toEqual(genFile.nameWithoutExtension)
            }

            val studioText = studioFile.readText()
            expect("import com.nexustools.knode.schema.*" in studioText).toBe(true)
            expect("import com.nexustools.genericui.style.color.RgbaColor" in studioText).toBe(true)
            expect("BooleanFieldSpec(" in studioText).toBe(true)
            expect("isLong = true" in studioText).toBe(true)
            expect("isFloat = true" in studioText).toBe(true)
            expect("legacyKeys = listOf(\"legacy_scale\")" in studioText).toBe(true)
            expect("SelectFieldSpec(" in studioText).toBe(true)
            expect("OrderedMultiSelectFieldSpec(" in studioText).toBe(true)
            expect("ColorFieldSpec(" in studioText).toBe(true)
            expect("SchemaGroupSpec(" in studioText).toBe(true)
            expect("SchemaCondition.IsTrue(\"enabled\")" in studioText).toBe(true)
            expect("SchemaCondition.Equals(\"quality\", \"HIGH\")" in studioText).toBe(true)
            expect("transientCacheKey" in studioText).toBe(false)
            expect("override fun toBinaryValue(" in studioText).toBe(true)
            expect("override fun fromBinaryValue(" in studioText).toBe(true)
            expect("override fun toJson(" in studioText).toBe(true)
            expect("override fun fromJson(" in studioText).toBe(true)
            expect("PreferenceStore" in studioText).toBe(false)
            expect("override fun saveTo(" in studioText).toBe(false)
            expect("override fun loadFrom(" in studioText).toBe(false)

            val registrarText = registrarFile.readText()
            expect("import com.nexustools.knode.schema.SchemaRegistry" in registrarText).toBe(true)
            expect("SchemaRegistry.register(com.demo.model.AudioConfigSchemaDescriptor, com.demo.model.AudioConfig::class)" in registrarText).toBe(true)
            expect("SchemaRegistry.register(com.demo.model.StudioSettingsSchemaDescriptor, com.demo.model.StudioSettings::class)" in registrarText).toBe(true)
        } finally {
            tempRoot.deleteRecursively()
        }

    }


    it("testPluginRegistersGenerateGenericUiSchemasTask", timeoutMs = 30_000L) {

        val project = ProjectBuilder.builder().build()
        project.plugins.apply(GenericUiGradlePlugin::class.java)
        val ext = project.extensions.getByType(GenericUiExtension::class.java)
        ext.extensions {
            schema(true)
        }
        val task = project.tasks.findByName("generateGenericUiSchemas")
        expect(task).toBeNotNull(); if (task == null) throw AssertionError("Expected task to be non-null")
        expect(task is GenericUiCodegenTask).toBe(true)
        expect((task as GenericUiCodegenTask).codegenKind.get()).toEqual(GenericUiCodegenTask.KIND_SCHEMA)

    }

    it("discovers declarative extension descriptors dynamically and gates iOS AppDelegate bridge generation", timeoutMs = 30_000L) {
        val registry = com.nexustools.genericui.plugin.spi.GenericUiExtensionContributorRegistry
        val descriptors = registry.allDescriptors(null)
        expect(descriptors.count { it.emitModuleDependency }).toEqual(82)
        expect(registry.descriptorFor(":extensions:media:media:overlay")?.emitModuleDependency).toBe(true)
        expect(registry.descriptorFor(":extensions:system:daemongui:remote")?.emitModuleDependency).toBe(true)
        expect(registry.descriptorFor(":extensions:system:ipc")).toBeNull()

        val contributors = registry.allContributors(null)
        expect(SchemaExtensionContributor in contributors).toBe(true)
        expect(com.nexustools.genericui.plugin.spi.PipExtensionContributor in contributors).toBe(true)
        expect(com.nexustools.genericui.plugin.spi.PushNotificationsExtensionContributor in contributors).toBe(true)

        val plainCtx = com.nexustools.genericui.plugin.spi.ExtensionBuildContext(
            projectRootDir = File("."),
            projectName = "plain",
            appId = "com.example.plain",
            appName = "Plain",
            appVersion = "1.0.0",
            baseName = "plain",
            generatedPackageName = "com.example.plain.generated",
            enabledExtensionModulePaths = setOf(":extensions:ui:pip")
        )
        expect(registry.collectAppDelegateBridgeMethods(plainCtx).isEmpty()).toBe(true)
        val plainSwift = GenericUiGenerateIosAppTask.renderIosAppSwift(
            frameworkName = "PlainApp",
            appDelegateBridgeMethods = registry.collectAppDelegateBridgeMethods(plainCtx)
        )
        expect(plainSwift.contains("GenericUiIosAppDelegateAdaptor")).toBe(false)
        expect(plainSwift.contains("UIApplicationDelegateAdaptor")).toBe(false)

        val pushCtx = plainCtx.copy(enabledExtensionModulePaths = setOf(":extensions:system:pushnotifications"))
        val pushBridgeMethods = registry.collectAppDelegateBridgeMethods(pushCtx)
        expect(pushBridgeMethods.size).toEqual(3)
        val pushSwift = GenericUiGenerateIosAppTask.renderIosAppSwift(
            frameworkName = "PushApp",
            appDelegateBridgeMethods = pushBridgeMethods
        )
        expect(pushSwift.contains("GenericUiIosAppDelegateAdaptor")).toBe(true)
        expect(pushSwift.contains("@UIApplicationDelegateAdaptor(GenericUiIosAppDelegateAdaptor.self) var appDelegate")).toBe(true)
        expect(pushSwift.contains("didRegisterForRemoteNotificationsWithDeviceToken")).toBe(true)
    }
}
