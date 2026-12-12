package com.nexustools.genericui.ide

import com.nexustools.genericui.ide.generator.GenericUiBuildFileInspector
import com.nexustools.genericui.ide.generator.GenericUiGradleScriptGenerator
import com.nexustools.genericui.ide.generator.GenericUiStarterSourceGenerator
import com.nexustools.genericui.ide.model.ExtensionSelection
import com.nexustools.genericui.ide.model.GenericUiDescriptorException
import com.nexustools.genericui.ide.model.GenericUiDescriptorJsonParser
import com.nexustools.genericui.ide.model.GenericUiExtensionCatalog
import com.nexustools.genericui.ide.model.GenericUiExtensionDescriptor
import com.nexustools.genericui.ide.model.GenericUiProjectConfig
import com.nexustools.genericui.ide.model.GenericUiStarterSnippet
import com.nexustools.genericui.ide.model.GenericUiStarterTemplate
import com.nexustools.genericui.ide.model.GenericUiTargetBackend
import com.nexustools.genericui.ide.service.GenericUiPluginActions
import com.nexustools.genericui.ide.service.GenericUiProjectManagerService
import com.nexustools.genericui.ide.ui.GenericUiManageTargetsDialog
import com.nexustools.genericui.ide.ui.GenericUiNewProjectWizardDialog
import com.nexustools.genericui.ide.ui.GenericUiTargetCheckboxPanel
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

private fun w14CleanTempTree(root: Path) {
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

private fun w14BuildCatalog(): GenericUiExtensionCatalog {
    return GenericUiExtensionCatalog.fromDescriptors(
        listOf(
            GenericUiExtensionDescriptor(
                id = "gpu",
                dslMethodName = "gpu",
                category = "Graphics",
                displayName = "GPU",
                modulePath = ":extensions:graphics:gpu",
                enablesGraphicsConfig = true
            ),
            GenericUiExtensionDescriptor(
                id = "w14dsl",
                dslMethodName = "w14dsl",
                category = "UI",
                displayName = "W14 DSL",
                modulePath = ":extensions:ui:dsl",
                activatesCompanionRole = "dsl"
            ),
            GenericUiExtensionDescriptor(
                id = "w14snip",
                dslMethodName = "w14snip",
                category = "Other",
                displayName = "W14 Snip",
                modulePath = ":extensions:other:w14snip",
                starterSnippets = listOf(
                    GenericUiStarterSnippet(
                        id = "w14-s",
                        templateIds = setOf("custom_w14"),
                        imports = listOf("com.example.CoreImp"),
                        dslImports = listOf("com.example.DslImp"),
                        onCreateLines = listOf("// core line"),
                        dslOnCreateLines = listOf("// dsl line")
                    )
                )
            )
        )
    )
}

@JestSuite
val wave14IdeaPluginCoverageSuite: JestSuiteNode = jestSuite("Wave14IdeaPluginCoverageTest") {

    it("covers GenericUiBuildFileInspector escaped quotes, unclosed call brace, stray punctuation, assignment comments/parens/braces/EOF, and dedent normalization") {
        val catalog = w14BuildCatalog()
        val inspector = GenericUiBuildFileInspector(defaultCatalog = catalog)

        // 1. Escaped string directly inside extensions block, stray comma, property assignments with comments/parens/braces, and EOF assignment
        val script1 = """
            genericui {
                backends {
                    swing()
                }
                extensions {
                    "top-level \"escaped\" string"
                    ,
                    gpuEnabled = // line comment before rhs
                        /* block comment before rhs */
                        (listOf("a") + run {
                            /* block inside parens */
                            // line inside parens
                            val q = "x\"y"
                            "b"
                        })
                    unknownProp = /* trailing block */ true // trailing line comment
                    trailingAssign = 42""".trimIndent() + "\n                }\n            }"

        val parsed1 = inspector.parseExtensionsBlock(script1, catalog)
        expect(parsed1.preservedStatements.any { it.contains("unknownProp") }).toBe(true)

        // 1b. Balanced gpu(true) { nested { } } configures gpu, while an unclosed extensions/genericui block returns empty safely
        val scriptConfiguredGpu = """
            genericui {
                backends {
                    swing()
                }
                extensions {
                    gpu(true) {
                        nested { }
                    }
                }
            }""".trimIndent()
        val parsedConfiguredGpu = inspector.parseExtensionsBlock(scriptConfiguredGpu, catalog)
        expect(parsedConfiguredGpu.selectedExtensions.any { it.extensionId == "gpu" }).toBe(true)
        expect(parsedConfiguredGpu.configuredBlocks["gpu"]).toBeNotNull()

        val scriptUnclosedGpu = """
            genericui {
                backends {
                    swing()
                }
                extensions {
                    gpu(true) {
                        nested { }
        """.trimIndent() + "\n                }\n            }"
        val parsedUnclosedGpu = inspector.parseExtensionsBlock(scriptUnclosedGpu, catalog)
        expect(parsedUnclosedGpu.selectedExtensions.isEmpty()).toBe(true)

        // 2. Balanced unknownBrace + less-indented closing brace in normalizeExtractedStatement + assignment ending at EOF of extensions block
        val script3 = """
            genericui {
                backends {
                    swing()
                }
                extensions {
                    unknownBrace {
                        nested { }
                    }
                    gpu {
                        enabled = true
}
                    eofProp = 123""".trimIndent() + "\n}\n}"
        val parsed3 = inspector.parseExtensionsBlock(script3, catalog)
        expect(parsed3.selectedExtensions.any { it.extensionId == "gpu" }).toBe(true)
        expect(parsed3.preservedStatements.any { it.contains("eofProp = 123") }).toBe(true)

        // 3. Direct assignment reaching end of extensions block without newline/semicolon
        val script4 = "genericui { backends { swing() } extensions { gpuEnabled = true } }"
        val parsed4 = inspector.parseExtensionsBlock(script4, catalog)
        expect(parsed4.selectedExtensions.any { it.extensionId == "gpu" }).toBe(true)
    }

    it("covers GenericUiExtensionCatalog resolveTransitive defaults, role/coreGraphics fallbacks, directory discovery, and GenericUiDescriptorJsonParser error paths") {
        val tempRoot = Files.createTempDirectory("w14-idea-cat")
        try {
            val extDir = tempRoot.resolve("genericui/extensions")
            Files.createDirectories(extDir)
            Files.writeString(
                extDir.resolve("w14.json"),
                """
                {
                  "extensions": [
                    {
                      "id": "w14file",
                      "dslMethodName": "w14file",
                      "category": "Other",
                      "displayName": "W14 File",
                      "modulePath": ":extensions:other:w14file"
                    }
                  ]
                }
                """.trimIndent(),
                StandardCharsets.UTF_8
            )

            // Discover directly from genericui/extensions directory itself (hits normalized.fileName == "extensions" && parent == "genericui")
            val discoveredFromExtDir = GenericUiExtensionCatalog.discover(genericUiLibPath = extDir.toString())
            expect(discoveredFromExtDir.find("w14file")).toBeNotNull()

            // Minimal catalog without dsl or graphics descriptors so fallback checks (by modulePath / extensionId) trigger
            val minimalCatalog = GenericUiExtensionCatalog.fromDescriptors(emptyList())
            val dslSel = ExtensionSelection("dsl", ":extensions:ui:dsl")
            val gfxSel = ExtensionSelection("gpu", ":extensions:graphics:gpu")
            expect(minimalCatalog.resolveTransitive(setOf(dslSel)).contains(dslSel)).toBe(true)
            expect(minimalCatalog.isCompanionRoleEnabled("dsl", setOf(dslSel))).toBe(true)
            expect(minimalCatalog.isGraphicsConfigActive(setOf(gfxSel))).toBe(true)
            expect(minimalCatalog.isCanvas3dOptionsActive(setOf(gfxSel))).toBe(true)

            // GenericUiDescriptorJsonParser error branches
            val parser = GenericUiDescriptorJsonParser()
            fun expectDescriptorErr(block: () -> Unit) {
                var threw = false
                try {
                    block()
                } catch (_: GenericUiDescriptorException) {
                    threw = true
                }
                expect(threw).toBe(true)
            }
            expectDescriptorErr { parser.parseDescriptors("   ") }
            expectDescriptorErr { parser.parseDescriptors("""{"extensions": [{}]}""") }
            expectDescriptorErr { parser.parseDescriptors("""{"extensions": [""") }
            expectDescriptorErr { parser.parseDescriptors("""{"extensions": {"a": 1""") }
        } finally {
            w14CleanTempTree(tempRoot)
        }
    }

    it("covers GenericUiStarterSourceGenerator, GenericUiGradleScriptGenerator, GenericUiTargetBackend, GenericUiStarterSnippet, GenericUiPluginActions, and UI dialogs") {
        val tempRoot = Files.createTempDirectory("w14-idea-gen")
        try {
            val extDir = tempRoot.resolve("genericui/extensions")
            Files.createDirectories(extDir)
            Files.writeString(
                extDir.resolve("w14-snip.json"),
                """
                {
                  "extensions": [
                    {
                      "id": "w14ext",
                      "dslMethodName": "w14ext",
                      "category": "Other",
                      "displayName": "W14 Ext",
                      "modulePath": ":extensions:other:w14ext",
                      "starterSnippets": [
                        {
                          "id": "snip-1",
                          "templateIds": ["custom_w14"],
                          "imports": ["com.example.A"],
                          "dslImports": ["com.example.B"],
                          "onCreateLines": ["// core"],
                          "dslOnCreateLines": ["// dsl"]
                        }
                      ]
                    }
                  ]
                }
                """.trimIndent(),
                StandardCharsets.UTF_8
            )

            val catalog = w14BuildCatalog()
            val tplWithProps = GenericUiStarterTemplate(
                id = "custom_w14",
                displayName = "Custom W14",
                description = "Custom template",
                classProperties = listOf("val appLabel: String = \"{{projectName}}\"")
            )
            val snip = GenericUiStarterSnippet(id = "s1", templateIds = setOf("custom_w14"))
            expect(snip.appliesToTemplate(" CUSTOM_W14 ")).toBe(true)
            expect(snip.appliesToTemplate("other")).toBe(false)

            // GenericUiTargetBackend.isIosFamily
            expect(GenericUiTargetBackend.IOS.isIosFamily).toBe(true)
            expect(GenericUiTargetBackend.IPADOS.isIosFamily).toBe(true)
            expect(GenericUiTargetBackend.SWING.isIosFamily).toBe(false)

            // GenericUiStarterSourceGenerator with default catalog + classProperties + dslOnCreateLines
            val cfgWithLib = GenericUiProjectConfig(
                projectName = "W14App",
                packageName = "com.example.w14app",
                projectRootPath = tempRoot.resolve("proj").toString(),
                genericUiLibPath = tempRoot.toString(),
                selectedBackends = setOf(GenericUiTargetBackend.SWING),
                selectedExtensions = setOf(
                    ExtensionSelection.forDescriptor(catalog.find("w14dsl")!!),
                    ExtensionSelection.forDescriptor(catalog.find("w14snip")!!)
                ),
                customExtensionPaths = setOf(":vendor:w14custom"),
                templateId = "custom_w14",
                starterTemplate = tplWithProps
            )
            val srcGen = GenericUiStarterSourceGenerator()
            val mainKt = srcGen.generateMainFragmentKt(cfgWithLib.copy(starterTemplate = null))
            expect(mainKt.contains("class MainFragment")).toBe(true)
            val mainKtProps = srcGen.generateMainFragmentKt(cfgWithLib, catalog)
            expect(mainKtProps.contains("val appLabel: String = \"W14App\"")).toBe(true)
            expect(mainKtProps.contains("// dsl line")).toBe(true)
            expect(srcGen.generateCompanionFiles(cfgWithLib).isEmpty()).toBe(true)

            // GenericUiGradleScriptGenerator default catalog + resolveCatalog from genericUiLibPath + custom extension path
            val scriptGen = GenericUiGradleScriptGenerator()
            val dslBlock = scriptGen.generateGenericUiDslBlock(cfgWithLib)
            expect(dslBlock.contains("backends {")).toBe(true)
            expect(dslBlock.contains("custom(\":vendor:w14custom\")")).toBe(true)

            // GenericUiTargetCheckboxPanel default constructor & templateId fallback
            val defaultPanel = GenericUiTargetCheckboxPanel()
            expect(defaultPanel.selectedTargets().isNotEmpty()).toBe(true)
            val emptyPanel = GenericUiTargetCheckboxPanel(initialCatalog = GenericUiExtensionCatalog.fromDescriptors(emptyList()))
            emptyPanel.selectedTemplateId = "standard_fragment"
            expect(emptyPanel.selectedTemplateId).toEqual("standard_fragment")

            // GenericUiPluginActions defaults, GenericUiManageTargetsDialog defaults, GenericUiNewProjectWizardDialog DocumentListener
            val actions = GenericUiPluginActions()
            val projDir = tempRoot.resolve("proj").also { Files.createDirectories(it) }
            Files.writeString(projDir.resolve("build.gradle.kts"), "genericui {\n    backends {\n        swing()\n    }\n}\n", StandardCharsets.UTF_8)
            val manageDlg: GenericUiManageTargetsDialog = actions.createManageTargetsDialog(projDir)
            expect(manageDlg.projectDir).toEqual(projDir)

            val wizard = GenericUiNewProjectWizardDialog(initialCatalog = null)
            wizard.genericUiLibPathField.text = tempRoot.toString()
            wizard.genericUiLibPathField.text = ""
        } finally {
            w14CleanTempTree(tempRoot)
        }
    }
}
