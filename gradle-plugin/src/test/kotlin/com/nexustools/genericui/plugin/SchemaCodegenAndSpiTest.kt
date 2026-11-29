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

    it("testSchemaDslWiringMediaAutoDependencyAndSpiContributor") {

        val extConfig = GenericUiExtensionsConfig()
        expect(extConfig.schemaEnabled).toBe(false)
        expect(":extensions:data:schema" !in extConfig.enabledExtensionModulePaths()).toBe(true)

        extConfig.schema(true)
        expect(":extensions:data:schema" in extConfig.enabledExtensionModulePaths()).toBe(true)
        expect(":extensions:data:schema:dsl" !in extConfig.enabledExtensionModulePaths()).toBe(true)

        extConfig.dsl(true)
        expect(":extensions:data:schema:dsl" in extConfig.enabledExtensionModulePaths()).toBe(true)

        // Enabling media automatically activates schema + overlay
        val mediaOnly = GenericUiExtensionsConfig().apply {
            media(true)
        }
        expect(mediaOnly.schemaEnabled).toBe(true)
        expect(mediaOnly.overlayEnabled).toBe(true)
        expect(":extensions:data:schema" in mediaOnly.enabledExtensionModulePaths()).toBe(true)

        // Verify SPI registry includes SchemaExtensionContributor and emits registrar call across backends
        val registryContributors = GenericUiExtensionContributorRegistry.allContributors(null)
        expect(registryContributors.any { it === SchemaExtensionContributor }).toBe(true)

        val swingCalls = extConfig.providerInstallerCallsForBackend(
            backendScope = GenericUiVariantScope.SWING,
            generatedPackageName = "com.example.studio.generated"
        )
        expect("com.example.studio.generated.GeneratedSchemaRegistrar.ensureRegistered()" in swingCalls).toBe(true)

        val androidCalls = extConfig.providerInstallerCallsForBackend(
            backendScope = GenericUiVariantScope.ANDROID,
            generatedPackageName = "com.example.studio"
        )
        expect("com.example.studio.generated.GeneratedSchemaRegistrar.ensureRegistered()" in androidCalls).toBe(true)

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


    it("testCompileTimeSchemaCodegenEmitsStrictOneTypePerFileAndRegistrar") {

        val tempRoot = Files.createTempDirectory("genericui_schema_codegen").toFile()
        try {
            val srcDir = File(tempRoot, "src/commonMain/kotlin/com/demo/model").apply { mkdirs() }
            val outDir = File(tempRoot, "build/generated/genericui/schema/commonMain/kotlin")

            File(srcDir, "DemoModels.kt").writeText(
                """
                package com.demo.model

                import com.nexustools.genericui.ext.schema.SchemaData
                import com.nexustools.genericui.ext.schema.SchemaEnabledWhen
                import com.nexustools.genericui.ext.schema.SchemaField
                import com.nexustools.genericui.ext.schema.SchemaIgnore
                import com.nexustools.genericui.ext.schema.SchemaVisibleWhen
                import com.nexustools.genericui.ext.schema.SchemaWidgetHint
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
            expect("override fun saveTo(" in studioText).toBe(true)
            expect("override fun loadFrom(" in studioText).toBe(true)

            val registrarText = registrarFile.readText()
            expect("SchemaRegistry.register(com.demo.model.AudioConfigSchemaDescriptor, com.demo.model.AudioConfig::class)" in registrarText).toBe(true)
            expect("SchemaRegistry.register(com.demo.model.StudioSettingsSchemaDescriptor, com.demo.model.StudioSettings::class)" in registrarText).toBe(true)
        } finally {
            tempRoot.deleteRecursively()
        }

    }


    it("testPluginRegistersGenerateGenericUiSchemasTask") {

        val project = ProjectBuilder.builder().build()
        project.plugins.apply(GenericUiGradlePlugin::class.java)
        val ext = project.extensions.getByType(GenericUiExtension::class.java)
        ext.extensions {
            schema(true)
        }
        val task = project.tasks.findByName("generateGenericUiSchemas")
        expect(task).toBeNotNull(); if (task == null) throw AssertionError("Expected task to be non-null")
        expect(task is GenericUiGenerateSchemaSourcesTask).toBe(true)

    }
}
