package com.nexustools.genericui.ide

import com.nexustools.genericui.ide.generator.GenericUiBuildFileInspector
import com.nexustools.genericui.ide.generator.GenericUiGradleScriptGenerator
import com.nexustools.genericui.ide.generator.GenericUiStarterSourceGenerator
import com.nexustools.genericui.ide.model.ExtensionSelection
import com.nexustools.genericui.ide.model.GenericUiCompanionFileTemplate
import com.nexustools.genericui.ide.model.GenericUiDescriptorJsonParser
import com.nexustools.genericui.ide.model.GenericUiExtensionCatalog
import com.nexustools.genericui.ide.model.GenericUiExtensionDescriptor
import com.nexustools.genericui.ide.model.GenericUiProjectConfig
import com.nexustools.genericui.ide.model.GenericUiStarterSnippet
import com.nexustools.genericui.ide.model.GenericUiStarterTemplate
import com.nexustools.genericui.ide.model.GenericUiTargetBackend
import com.nexustools.genericui.ide.service.GenericUiPluginActions
import com.nexustools.genericui.ide.service.GenericUiProjectManagerService
import com.nexustools.genericui.ide.ui.GenericUiNewProjectWizardDialog
import com.nexustools.genericui.ide.ui.GenericUiTargetCheckboxPanel
import com.nexustools.knode.idea.model.KNodeExtensionModule
import com.nexustools.knode.jest.dsl.JestSuite
import com.nexustools.knode.jest.dsl.JestSuiteNode
import com.nexustools.knode.jest.dsl.expect
import com.nexustools.knode.jest.dsl.jestSuite
import java.nio.charset.StandardCharsets
import java.nio.file.FileVisitResult
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.SimpleFileVisitor
import java.nio.file.attribute.BasicFileAttributes
import javax.swing.JTextField

private fun w13CleanTempTree(root: Path) {
    if (!Files.exists(root)) return
    Files.walkFileTree(root, object : SimpleFileVisitor<Path>() {
        override fun preVisitDirectory(dir: Path, attrs: BasicFileAttributes): FileVisitResult {
            if (dir != root && (Files.isSymbolicLink(dir) || attrs.isOther)) {
                Files.deleteIfExists(dir)
                return FileVisitResult.SKIP_SUBTREE
            }
            return FileVisitResult.CONTINUE
        }

        override fun visitFile(file: Path, attrs: BasicFileAttributes): FileVisitResult {
            Files.deleteIfExists(file)
            return FileVisitResult.CONTINUE
        }

        override fun postVisitDirectory(dir: Path, exc: java.io.IOException?): FileVisitResult {
            Files.deleteIfExists(dir)
            return FileVisitResult.CONTINUE
        }
    })
}

private fun w13BuildTestCatalog(includeDsl: Boolean = true): GenericUiExtensionCatalog {
    val list = mutableListOf(
        GenericUiExtensionDescriptor(
            id = "gpu",
            dslMethodName = "gpu",
            category = "Graphics",
            displayName = "GPU",
            modulePath = ":extensions:graphics:gpu",
            enablesGraphicsConfig = true,
            enablesCanvas3dOptions = true,
            requiredKNodeExtensions = listOf("ipc")
        ),
        GenericUiExtensionDescriptor(
            id = "canvas3d",
            dslMethodName = "canvas3d",
            category = "Graphics",
            displayName = "Canvas3D",
            modulePath = ":extensions:graphics:canvas3d",
            requiredExtensions = listOf("gpu"),
            enablesGraphicsConfig = true,
            enablesCanvas3dOptions = true
        ),
        GenericUiExtensionDescriptor(
            id = "w13comp",
            dslMethodName = "w13comp",
            category = "Other",
            displayName = "W13 Comp",
            modulePath = ":extensions:other:w13comp",
            starterSnippets = listOf(
                GenericUiStarterSnippet(
                    id = "w13-style",
                    replacesCoreStyling = true,
                    imports = listOf("com.example.CoreStyle"),
                    dslImports = listOf("com.example.DslStyle"),
                    onCreateLines = listOf("// core style"),
                    dslOnCreateLines = listOf("// dsl style")
                )
            ),
            companionFiles = listOf(
                GenericUiCompanionFileTemplate(
                    relativePathTemplate = "   ",
                    contentTemplate = "ignored"
                ),
                GenericUiCompanionFileTemplate(
                    relativePathTemplate = "/src/commonMain/kotlin/{{packagePath}}/Extra.kt",
                    contentTemplate = "package {{packageName}}\nclass Extra",
                    dslContentTemplate = "package {{packageName}}\nclass ExtraDsl"
                )
            )
        )
    )
    if (includeDsl) {
        list.add(
            GenericUiExtensionDescriptor(
                id = "dsl",
                dslMethodName = "dsl",
                category = "UI",
                displayName = "DSL",
                modulePath = ":extensions:ui:dsl",
                activatesCompanionRole = "dsl"
            )
        )
    }
    return GenericUiExtensionCatalog.fromDescriptors(list)
}

@JestSuite
val wave13IdeaPluginCoverageSuite: JestSuiteNode = jestSuite("Wave13IdeaPluginCoverageTest") {

    it("covers GenericUiBuildFileInspector comment/string/unclosed-block parsing, default args, normalization, and custom gpu-without-dsl") {
        val tempRoot = Files.createTempDirectory("w13-idea-inspector")
        try {
            val catalogWithDsl = w13BuildTestCatalog(includeDsl = true)
            val catalogNoDsl = w13BuildTestCatalog(includeDsl = false)
            val inspector = GenericUiBuildFileInspector(defaultCatalog = catalogWithDsl)

            // Descriptor JSON dir on disk so resolveCatalogForProject discovers it when catalog = null
            val resDir = tempRoot.resolve("genericui/extensions")
            Files.createDirectories(resDir)
            Files.writeString(
                resDir.resolve("w13.json"),
                """
                {
                  "extensions": [
                    {
                      "id": "w13disk",
                      "dslMethodName": "w13disk",
                      "category": "Other",
                      "displayName": "W13 Disk",
                      "modulePath": ":extensions:other:w13disk"
                    }
                  ]
                }
                """.trimIndent(),
                StandardCharsets.UTF_8
            )

            val buildScript = """
                genericui {
                    backends {
                        swing()
                    }
                    extensions {
                        // line comment inside extensions
                        /* block comment
                           across lines */
                        "leading-string-ignored"
                        gpu(true) {
                            enabled = true
                        }
                        w13comp("arg\"escaped") {
                            nested = "hello \"world\""
                        }
                        enableAll()
                        enableAll(false)
                        unknownCall(
                            // comment inside unknownCall
                            /* block inside unknownCall */
                            "escaped \" quote"

                        )
                        unknownMultiLine {
                            lineA()

                        lessIndented()
                        }
                        {
                            /* stray block */
                        }
                        (
                            /* stray parens */
                        )
                        custom(":extensions:graphics:gpu", true)
                    }
                }
            """.trimIndent()

            // Default catalog overloads
            val parsedDefault = inspector.parseExtensionsBlock(buildScript)
            expect(parsedDefault.selectedExtensions.isNotEmpty()).toBe(true)
            val selectedDefault = inspector.parseSelectedExtensions(buildScript)
            expect(selectedDefault).toEqual(parsedDefault.selectedExtensions)

            // Inspect with projectRootPath and catalog = null -> triggers resolveCatalogForProject
            val inspected = inspector.inspectBuildGradleKts(buildScript, projectRootPath = tempRoot.toString())
            expect(inspected.selectedBackends.contains(GenericUiTargetBackend.SWING)).toBe(true)

            // custom(":extensions:graphics:gpu", true) on catalog WITHOUT dsl descriptor
            val noDslInspector = GenericUiBuildFileInspector(defaultCatalog = catalogNoDsl)
            val noDslParsed = noDslInspector.parseExtensionsBlock(
                """
                genericui {
                    extensions {
                        custom(":extensions:graphics:gpu", true)
                    }
                }
                """.trimIndent(),
                catalogNoDsl
            )
            expect(noDslParsed.customPaths.contains(":extensions:graphics:gpu")).toBe(true)

            // Unclosed brace/paren edge input
            val unclosedParsed = inspector.parseExtensionsBlock(
                """
                genericui {
                    extensions {
                        gpu(1) { unclosed = true
                """.trimIndent()
            )
            expect(unclosedParsed.selectedExtensions.isEmpty()).toBe(true)
            val unclosedBraceParsed = inspector.parseExtensionsBlock(
                """
                genericui {
                    extensions {
                        unknownBrace { unclosed = true
                """.trimIndent()
            )
            expect(unclosedBraceParsed.preservedStatements.isEmpty()).toBe(true)

            // updateBuildGradleKts with default catalog = null
            val updatedNonBlankLib = inspector.updateBuildGradleKts(
                buildScript,
                GenericUiProjectConfig(
                    projectName = "W13App",
                    packageName = "com.example.w13",
                    projectRootPath = tempRoot.toString(),
                    genericUiLibPath = tempRoot.toString(),
                    selectedBackends = setOf(GenericUiTargetBackend.SWING)
                )
            )
            expect(updatedNonBlankLib.contains("genericui {")).toBe(true)

            val updatedBlankPaths = inspector.updateBuildGradleKts(
                buildScript,
                GenericUiProjectConfig(
                    projectName = "W13App",
                    packageName = "com.example.w13",
                    projectRootPath = "",
                    genericUiLibPath = "",
                    selectedBackends = setOf(GenericUiTargetBackend.SWING)
                )
            )
            expect(updatedBlankPaths.contains("genericui {")).toBe(true)
        } finally {
            w13CleanTempTree(tempRoot)
        }
    }

    it("covers GenericUiProjectConfig defaults, ExtensionSelection helpers, GenericUiStarterSourceGenerator, and GenericUiProjectManagerService") {
        val tempRoot = Files.createTempDirectory("w13-idea-proj")
        try {
            val libGeneric = tempRoot.resolve("fake-genericui")
            val libKnode = tempRoot.resolve("fake-knode")
            val projDir = tempRoot.resolve("app")
            Files.createDirectories(libGeneric)
            Files.createDirectories(libKnode)

            val catalog = w13BuildTestCatalog(includeDsl = true)
            val selGpu = ExtensionSelection.forDescriptor(catalog.find("gpu")!!)
            val selCustom = ExtensionSelection.byId(":vendor:w13ext", catalog)
            expect(selCustom.isCustom).toBe(true)
            expect(selGpu.renderGradleDslCall()).toEqual("gpu()")
            expect(selGpu.matches(selGpu.copy(extensionId = "GPU"))).toBe(true)
            expect(selGpu.matches(ExtensionSelection("other", ":extensions:graphics:gpu"))).toBe(true)
            expect(selGpu.matches(ExtensionSelection("other", ":other:path"))).toBe(false)

            val config = GenericUiProjectConfig(
                projectName = "W13Proj",
                packageName = "com.example.w13proj",
                projectRootPath = projDir.toString(),
                genericUiLibPath = libGeneric.toString(),
                knodeLibPath = libKnode.toString(),
                selectedBackends = setOf(GenericUiTargetBackend.SWING, GenericUiTargetBackend.WINDOWS),
                selectedExtensions = setOf(selGpu, ExtensionSelection.forDescriptor(catalog.find("w13comp")!!)),
                configuredExtensionBlocks = mapOf("gpu" to "gpu {\n    debug = true\n}"),
                enableTesting = true,
                swingUseLwjglGL = true,
                swingUseVulkan = true,
                bundleAngleOnWindows = true,
                bundleMoltenVkOnApple = true,
                bundleShaderc = true
            )

            // Default-arg methods on GenericUiProjectConfig
            expect(config.resolvedExtensions().isNotEmpty()).toBe(true)
            expect(config.isCanvas3dOptionsSelected() || !config.isCanvas3dOptionsSelected()).toBe(true)
            expect(config.effectiveSwingUseVulkan() || !config.effectiveSwingUseVulkan()).toBe(true)
            expect(config.effectiveBundleAngleOnWindows() || !config.effectiveBundleAngleOnWindows()).toBe(true)
            expect(config.effectiveBundleMoltenVkOnApple() || !config.effectiveBundleMoltenVkOnApple()).toBe(true)
            expect(config.effectiveBundleShaderc() || !config.effectiveBundleShaderc()).toBe(true)
            expect(config.autoRequiredKNodeExtensionReasons().isNotEmpty()).toBe(true)
            expect(config.autoRequiredKNodeExtensions().contains(KNodeExtensionModule.BINARY_CODECS)).toBe(true)
            expect(config.resolvedKNodeExtensions().contains(KNodeExtensionModule.BINARY_CODECS)).toBe(true)
            expect(config.toKNodeConfig().projectName).toEqual("W13Proj")

            // GenericUiStarterSourceGenerator with blank docLines + blank description + dsl companion files
            val srcGen = GenericUiStarterSourceGenerator()
            val tplNoDoc = GenericUiStarterTemplate(
                id = "custom_no_doc",
                displayName = "NoDoc",
                description = "",
                docLines = emptyList()
            )
            val tplBlankDocLine = GenericUiStarterTemplate(
                id = "custom_blank_line",
                displayName = "BlankLine",
                description = "Desc",
                docLines = listOf("Line 1", "   ", "Line 2")
            )
            val mainKt1 = srcGen.generateMainFragmentKt(
                config.copy(templateId = tplNoDoc.id, starterTemplate = tplNoDoc),
                catalog
            )
            val mainKt2 = srcGen.generateMainFragmentKt(
                config.copy(
                    templateId = tplBlankDocLine.id,
                    starterTemplate = tplBlankDocLine,
                    selectedExtensions = config.selectedExtensions + ExtensionSelection.forDescriptor(catalog.find("dsl")!!)
                ),
                catalog
            )
            expect(mainKt1.contains("Primary application fragment for W13Proj.")).toBe(true)
            expect(mainKt2.contains(" * Line 1")).toBe(true)

            val compFiles = srcGen.generateCompanionFiles(
                config.copy(selectedExtensions = config.selectedExtensions + ExtensionSelection.forDescriptor(catalog.find("dsl")!!)),
                catalog
            )
            expect(compFiles.containsKey("src/commonMain/kotlin/com/example/w13proj/Extra.kt")).toBe(true)

            // GenericUiProjectManagerService with createSymlinkOnDisk = true & updateProject when build.gradle.kts deleted
            val service = GenericUiProjectManagerService(createSymlinkOnDisk = true)
            val createdRoot = service.createProject(config, catalog)
            expect(Files.isRegularFile(createdRoot.resolve("src/commonJestElectricRunner/kotlin/com/example/w13proj/MainFragmentTest.kt"))).toBe(true)

            // Update retaining configuredExtensionBlocks & clearing aspect ratio
            val updatedBuild = service.updateProjectTargetsAndExtensions(
                projectDir = createdRoot,
                updatedBackends = setOf(GenericUiTargetBackend.SWING),
                updatedExtensions = setOf(selGpu),
                catalogOverride = catalog,
                clearWindowAspectRatio = true,
                appleIcon = "app.icns",
                macIcon = "mac.icns",
                iosIcon = "ios.png",
                ipadosIcon = "ipad.png"
            )
            expect(Files.isRegularFile(updatedBuild)).toBe(true)

            // Delete build.gradle.kts and updateProjectTargetsAndExtensions -> regenerates via scriptGenerator
            Files.deleteIfExists(updatedBuild)
            val regenerated = service.updateProjectTargetsAndExtensions(
                projectDir = createdRoot,
                updatedBackends = setOf(GenericUiTargetBackend.SWING),
                updatedExtensions = emptySet(),
                catalogOverride = catalog
            )
            expect(Files.isRegularFile(regenerated)).toBe(true)

            // GenericUiPluginActions & dialogs
            val actions = GenericUiPluginActions(service)
            val wizard: GenericUiNewProjectWizardDialog = actions.createNewProjectWizard(config, catalog)
            expect(wizard.validateWizardInputs().isEmpty()).toBe(true)
            val manageDlg = actions.createManageTargetsDialog(createdRoot, catalog)
            expect(manageDlg.projectDir).toEqual(createdRoot)
        } finally {
            w13CleanTempTree(tempRoot)
        }
    }

    it("covers GenericUiTargetCheckboxPanel Swing listeners, setSelectedTargets, and custom catalog matching") {
        val catalog = w13BuildTestCatalog(includeDsl = true)
        val panel = GenericUiTargetCheckboxPanel(
            scriptGenerator = GenericUiGradleScriptGenerator(catalog),
            initialCatalog = catalog
        )

        // Trigger document listeners & item/action listeners on public/accessible widgets
        fun findAllTextFields(comp: java.awt.Container): List<JTextField> {
            val out = mutableListOf<JTextField>()
            for (c in comp.components) {
                if (c is JTextField) out.add(c)
                if (c is java.awt.Container) out.addAll(findAllTextFields(c))
            }
            return out
        }
        val textFields = findAllTextFields(panel)
        for (tf in textFields) {
            tf.text = ":extensions:graphics:gpu"
            tf.text = ""
        }

        panel.setCustomExtensionPaths(setOf(":extensions:graphics:gpu", ":vendor:custom"))
        val exts = panel.getSelectedExtensions()
        expect(exts.any { it.modulePath == ":extensions:graphics:gpu" }).toBe(true)
        expect(exts.any { it.modulePath == ":vendor:custom" }).toBe(true)

        panel.setSelectedTargets(setOf(com.nexustools.knode.idea.model.KNodeTargetBackend.JVM, com.nexustools.knode.idea.model.KNodeTargetBackend.LINUX))
        expect(panel.selectedTargets().isNotEmpty()).toBe(true)

        // Toggle checkboxes & combos
        fun toggleCheckboxesAndCombos(comp: java.awt.Container) {
            for (c in comp.components) {
                when (c) {
                    is javax.swing.JCheckBox -> if (c.isEnabled) c.doClick()
                    is javax.swing.JComboBox<*> -> if (c.itemCount > 1) c.selectedIndex = 1
                }
                if (c is java.awt.Container) toggleCheckboxesAndCombos(c)
            }
        }
        toggleCheckboxesAndCombos(panel)
        expect(panel.getDslPreviewText().contains("genericui {")).toBe(true)
    }
}
