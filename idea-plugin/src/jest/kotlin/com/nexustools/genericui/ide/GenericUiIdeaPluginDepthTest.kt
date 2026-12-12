package com.nexustools.genericui.ide

import com.nexustools.genericui.ide.generator.GenericUiBuildFileInspector
import com.nexustools.genericui.ide.generator.GenericUiGradleScriptGenerator
import com.nexustools.genericui.ide.generator.GenericUiStarterSourceGenerator
import com.nexustools.genericui.ide.model.ExtensionSelection
import com.nexustools.genericui.ide.model.GenericUiCompanionFileTemplate
import com.nexustools.genericui.ide.model.GenericUiExtensionCatalog
import com.nexustools.genericui.ide.model.GenericUiExtensionDescriptor
import com.nexustools.genericui.ide.model.GenericUiProjectConfig
import com.nexustools.genericui.ide.model.GenericUiProjectTemplateType
import com.nexustools.genericui.ide.model.GenericUiTargetBackend
import com.nexustools.genericui.ide.service.GenericUiProjectManagerService
import com.nexustools.genericui.ide.ui.GenericUiManageTargetsDialog
import com.nexustools.genericui.ide.ui.GenericUiNewProjectWizardDialog
import com.nexustools.knode.idea.model.KNodeExtensionModule
import com.nexustools.knode.jest.dsl.JestSuite
import com.nexustools.knode.jest.dsl.JestSuiteNode
import com.nexustools.knode.jest.dsl.jestSuite
import java.nio.charset.StandardCharsets
import java.nio.file.FileVisitResult
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.SimpleFileVisitor
import java.nio.file.attribute.BasicFileAttributes

private fun cleanTempTreeSafe(root: Path) {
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

private fun buildSampleCatalog(): GenericUiExtensionCatalog = GenericUiExtensionCatalog.fromDescriptors(
    listOf(
        GenericUiExtensionDescriptor(
            id = "gpu",
            dslMethodName = "gpu",
            category = "Graphics",
            displayName = "GPU (:extensions:graphics:gpu)",
            modulePath = ":extensions:graphics:gpu",
            enablesGraphicsConfig = true,
            enablesCanvas3dOptions = true
        ),
        GenericUiExtensionDescriptor(
            id = "canvas3d",
            dslMethodName = "canvas3d",
            category = "Graphics",
            displayName = "Canvas 3D (:extensions:graphics:canvas3d)",
            modulePath = ":extensions:graphics:canvas3d",
            requiredExtensions = listOf("gpu"),
            enablesGraphicsConfig = true,
            enablesCanvas3dOptions = true
        ),
        GenericUiExtensionDescriptor(
            id = "svg",
            dslMethodName = "svg",
            category = "Graphics",
            displayName = "SVG (:extensions:graphics:svg)",
            modulePath = ":extensions:graphics:svg",
            dslModulePath = ":extensions:graphics:svg:dsl",
            requiredKNodeExtensions = listOf("htmlparser")
        ),
        GenericUiExtensionDescriptor(
            id = "notifications",
            dslMethodName = "notifications",
            category = "System",
            displayName = "Notifications (:extensions:system:notifications)",
            modulePath = ":extensions:system:notifications"
        ),
        GenericUiExtensionDescriptor(
            id = "pip",
            dslMethodName = "pip",
            category = "UI",
            displayName = "Picture-in-Picture (:extensions:ui:pip)",
            modulePath = ":extensions:ui:pip"
        ),
        GenericUiExtensionDescriptor(
            id = "dsl",
            dslMethodName = "dsl",
            category = "UI",
            displayName = "Component DSL (:extensions:ui:dsl)",
            modulePath = ":extensions:ui:dsl",
            activatesCompanionRole = "dsl"
        )
    )
)

@JestSuite
val genericUiIdeaPluginDepthSuite: JestSuiteNode = jestSuite("GenericUiIdeaPluginDepthTest") {

    it("GenericUiNewProjectWizardDialog validates inputs, reloads catalog on workspace path edit, and scaffolds cleanly", timeoutMs = 20_000L) {
        val tempDir = Files.createTempDirectory("genericui_wizard_depth_")
        try {
            val catalog = buildSampleCatalog()
            val wizard = GenericUiNewProjectWizardDialog(initialCatalog = catalog)
            // Default projectRootPathField is blank -> must fail validation
            val defaultErrors = wizard.validateWizardInputs()
            expect(defaultErrors.any { "Project root path" in it }).toBe(true)

            // Default framework fields must never hold hardcoded Windows developer paths
            expect(wizard.genericUiLibPathField.text.contains("D:/IdeaProjects")).toBe(false)
            expect(wizard.knodeLibPathField.text.contains("D:/IdeaProjects")).toBe(false)

            wizard.projectNameField.text = "   "
            wizard.packageNameField.text = "123.invalid-pkg."
            wizard.projectRootPathField.text = ""
            wizard.checkboxPanel.clearAllBackends()

            val allErrors = wizard.validateWizardInputs()
            expect(allErrors.size).toBe(4)
            expect(allErrors.any { "Project name" in it }).toBe(true)
            expect(allErrors.any { "not a valid Kotlin package" in it }).toBe(true)
            expect(allErrors.any { "Project root path" in it }).toBe(true)
            expect(allErrors.any { "at least one GenericUI target backend" in it }).toBe(true)

            var thrown: IllegalArgumentException? = null
            try {
                wizard.finishAndCreateProject()
            } catch (ex: IllegalArgumentException) {
                thrown = ex
            }
            expect(thrown).toBeNotNull()

            // Dynamic catalog reload when workspace path changes
            val workspaceDir = Files.createDirectory(tempDir.resolve("dynamic-workspace"))
            val extMetaDir = workspaceDir.resolve("META-INF/genericui/extensions")
            Files.createDirectories(extMetaDir)
            Files.writeString(
                extMetaDir.resolve("payments.json"),
                """
                {
                  "id": "payments",
                  "dslMethodName": "payments",
                  "category": "System",
                  "displayName": "Payments (:extensions:system:payments)",
                  "modulePath": ":extensions:system:payments"
                }
                """.trimIndent(),
                StandardCharsets.UTF_8
            )
            val dynamicWizard = GenericUiNewProjectWizardDialog()
            dynamicWizard.genericUiLibPathField.text = workspaceDir.toString()
            expect(dynamicWizard.checkboxPanel.checkboxForExtension("payments")).toBeNotNull()

            // Trimming and scaffolding with prefilled initial config
            val appOutDir = tempDir.resolve("trimmed-app")
            val initialCfg = GenericUiProjectConfig(
                projectName = "  TrimmedApp  ",
                packageName = "  com.example.trimmed  ",
                projectRootPath = "  ${appOutDir}  ",
                genericUiLibPath = "",
                knodeLibPath = "",
                selectedBackends = setOf(GenericUiTargetBackend.WINDOWS, GenericUiTargetBackend.GTK),
                selectedExtensions = setOf(ExtensionSelection.byId("svg", catalog)),
                windowAlwaysOnTop = true,
                windowAspectRatioWidth = 4,
                windowAspectRatioHeight = 3
            )
            val prefilled = GenericUiNewProjectWizardDialog(
                projectManagerService = GenericUiProjectManagerService(defaultCatalog = catalog),
                initialConfig = initialCfg,
                initialCatalog = catalog
            )
            expect(prefilled.validateWizardInputs().isEmpty()).toBe(true)
            val built = prefilled.buildProjectConfig()
            expect(built.projectName).toEqual("TrimmedApp")
            expect(built.packageName).toEqual("com.example.trimmed")
            expect(built.windowAlwaysOnTop).toBe(true)
            expect(built.windowAspectRatioWidth).toEqual(4)
            expect(built.windowAspectRatioHeight).toEqual(3)

            val created = prefilled.finishAndCreateProject()
            expect(Files.isRegularFile(created.resolve("build.gradle.kts"))).toBe(true)
        } finally {
            cleanTempTreeSafe(tempDir)
        }
    }

    it("GenericUiManageTargetsDialog reloads disk edits, toggles options, and preserves unknown extensions", timeoutMs = 20_000L) {
        val tempDir = Files.createTempDirectory("genericui_manage_depth_")
        try {
            val catalog = buildSampleCatalog()
            val svc = GenericUiProjectManagerService(defaultCatalog = catalog)
            svc.createProject(
                GenericUiProjectConfig(
                    projectName = "ManageDemo",
                    packageName = "com.example.managedemo",
                    projectRootPath = tempDir.toString(),
                    genericUiLibPath = "",
                    knodeLibPath = "",
                    selectedBackends = setOf(GenericUiTargetBackend.WINDOWS),
                    windowAlwaysOnTop = true,
                    windowAspectRatioWidth = 16,
                    windowAspectRatioHeight = 9
                ),
                catalogOverride = catalog
            )

            // Inject custom and unknown third-party extensions into build.gradle.kts on disk
            val buildFile = tempDir.resolve("build.gradle.kts")
            val withUnknown = Files.readString(buildFile, StandardCharsets.UTF_8)
                .replace("windows()", "windows()\n        kde()")
                .replace(
                    "    knode {",
                    """
                    |    extensions {
                    |        svg()
                    |        custom(":thirdparty:billing")
                    |        vendorFeature {
                    |            apiKey = "secret-key"
                    |        }
                    |    }
                    |    knode {
                    """.trimMargin()
                )
            Files.writeString(buildFile, withUnknown, StandardCharsets.UTF_8)

            val dialog = GenericUiManageTargetsDialog(tempDir, svc, catalogOverride = catalog)
            expect(GenericUiTargetBackend.KDE in dialog.checkboxPanel.getSelectedBackends()).toBe(true)
            expect(dialog.checkboxPanel.isExtensionSelected("svg")).toBe(true)
            expect(":thirdparty:billing" in dialog.checkboxPanel.getCustomExtensionPaths()).toBe(true)
            expect(dialog.checkboxPanel.windowAlwaysOnTopCheckbox.isSelected).toBe(true)
            expect(dialog.checkboxPanel.getSelectedWindowAspectRatio()).toEqual(16 to 9)

            // Clear aspect ratio, disable SASS & testing, set Apple icons, check notifications, applyChanges()
            dialog.checkboxPanel.setSelectedWindowAspectRatio(null, null)
            dialog.checkboxPanel.windowAlwaysOnTopCheckbox.isSelected = false
            dialog.checkboxPanel.compileSassCheckbox.isSelected = false
            dialog.checkboxPanel.enableTestingCheckbox.isSelected = false
            dialog.checkboxPanel.macIconField.text = "icons/mac.icns"
            dialog.checkboxPanel.iosIconField.text = "icons/ios.png"
            dialog.checkboxPanel.setExtensionSelected("notifications", true)
            dialog.applyChanges()

            val afterApplyText = Files.readString(buildFile, StandardCharsets.UTF_8)
            expect(afterApplyText.contains("notifications()")).toBe(true)
            expect(afterApplyText.contains("custom(\":thirdparty:billing\")")).toBe(true)
            expect(afterApplyText.contains("vendorFeature {")).toBe(true)
            expect(afterApplyText.contains("apiKey = \"secret-key\"")).toBe(true)

            val afterApply = svc.loadProjectConfig(tempDir, catalog)
            expect(afterApply.windowAlwaysOnTop).toBe(false)
            expect(afterApply.windowAspectRatioWidth).toBeNull()
            expect(afterApply.windowAspectRatioHeight).toBeNull()
            expect(afterApply.compileSass).toBe(false)
            expect(afterApply.enableTesting).toBe(false)
            expect(afterApply.macIcon).toEqual("icons/mac.icns")
            expect(afterApply.iosIcon).toEqual("icons/ios.png")
            expect(afterApply.isExtensionSelected("notifications", catalog)).toBe(true)
            expect(":thirdparty:billing" in afterApply.customExtensionPaths).toBe(true)
        } finally {
            cleanTempTreeSafe(tempDir)
        }
    }

    it("GenericUiBuildFileInspector handles comments, strings, generic property names, custom blocks, and malformed syntax", timeoutMs = 15_000L) {
        val catalog = buildSampleCatalog()
        val inspector = GenericUiBuildFileInspector(
            genericUiScriptGenerator = GenericUiGradleScriptGenerator(catalog),
            defaultCatalog = catalog
        )

        expect(inspector.parseSelectedBackends("plugins { kotlin(\"multiplatform\") }").isEmpty()).toBe(true)
        expect(inspector.parseSelectedExtensions("genericui { backends { windows() } }", catalog).isEmpty()).toBe(true)

        val overrideBackends = inspector.parseSelectedBackends(
            """
            genericui {
                backends {
                    allExceptSwing()
                    web(false)
                    mac(false)
                    ipad(false)
                    swing {
                        useLwjglGL = true
                    }
                }
            }
            """.trimIndent()
        )
        expect(GenericUiTargetBackend.WEB in overrideBackends).toBe(false)
        expect(GenericUiTargetBackend.MACOS in overrideBackends).toBe(false)
        expect(GenericUiTargetBackend.IPADOS in overrideBackends).toBe(false)
        expect(GenericUiTargetBackend.SWING in overrideBackends).toBe(true)
        expect(GenericUiTargetBackend.WINDOWS in overrideBackends).toBe(true)

        val parsedBlock = inspector.parseExtensionsBlock(
            """
            genericui {
                backends { windows() }
                extensions {
                    // svg()
                    /* canvas3d() */
                    val fake = "gpu() \"canvas3d()\""
                    custom(":extensions:graphics:svg", true)
                    notificationsEnabled = true
                    notificationsEnabled = false
                    pip(true)
                    custom(":external:analytics", true)
                    unknownExtensionBlock {
                        nested {
                            enabled = true
                        }
                    }
                    arbitraryCall(42)
                }
            }
            """.trimIndent(),
            catalog = catalog
        )
        expect(parsedBlock.selectedExtensions.any { it.matchesIdOrPath("svg") }).toBe(true)
        expect(parsedBlock.selectedExtensions.any { it.matchesIdOrPath("dsl") }).toBe(true)
        expect(parsedBlock.selectedExtensions.any { it.matchesIdOrPath("pip") }).toBe(true)
        expect(parsedBlock.selectedExtensions.any { it.matchesIdOrPath("notifications") }).toBe(false)
        expect(parsedBlock.selectedExtensions.any { it.matchesIdOrPath("gpu") }).toBe(false)
        expect(":external:analytics" in parsedBlock.customPaths).toBe(true)
        expect(parsedBlock.preservedStatements.any { "unknownExtensionBlock {" in it }).toBe(true)
        expect(parsedBlock.preservedStatements.any { "arbitraryCall(42)" in it }).toBe(true)

        // enableAll with empty backends returns all catalog entries; enableAll(false) is empty
        val allExts = inspector.parseSelectedExtensions("genericui { extensions { enableAll() } }", catalog)
        expect(allExts.size).toEqual(catalog.all().size)
        val disabledAllExts = inspector.parseSelectedExtensions("genericui { extensions { enableAll(false) } }", catalog)
        expect(disabledAllExts.isEmpty()).toBe(true)

        // Malformed unclosed delimiters do not hang or throw
        val malformed = inspector.parseSelectedExtensions("genericui { extensions { svg( ; pip { }", catalog)
        expect(malformed.isEmpty()).toBe(true)

        // Appending genericui block when missing preserves existing Gradle plugins block
        val complexInspected = inspector.inspectBuildGradleKts(
            """
            group = "org.fallback.pkg"
            genericui {
                window {
                    alwaysOnTop(false)
                    aspectRatio = 21.0 / 9.0
                }
                styles {
                    compileSass = false
                }
                knode {
                    modules {
                        modules("sqlite")
                    }
                    extensions {
                        ipc()
                        websockets()
                    }
                }
            }
            """.trimIndent(),
            projectName = "FallbackName",
            catalog = catalog
        )
        expect(complexInspected.packageName).toEqual("org.fallback.pkg")
        expect(complexInspected.compileSass).toBe(false)
        expect("sqlite" in complexInspected.selectedExtraKNodeModules).toBe(true)
        expect(KNodeExtensionModule.IPC in complexInspected.selectedExtraKNodeExtensions).toBe(true)
        expect(KNodeExtensionModule.WEBSOCKETS in complexInspected.selectedExtraKNodeExtensions).toBe(true)

        val noBlockUpdated = inspector.updateBuildGradleKts("plugins { kotlin(\"multiplatform\") }", complexInspected, catalog)
        expect(noBlockUpdated.contains("plugins { kotlin(\"multiplatform\") }")).toBe(true)
        expect(noBlockUpdated.contains("genericui {")).toBe(true)
    }

    it("GenericUiGradleScriptGenerator strictly gates graphics {} and Swing Canvas3D GL/VK on :extensions:graphics:gpu / :extensions:graphics:canvas3d", timeoutMs = 15_000L) {
        val catalog = buildSampleCatalog()
        val gen = GenericUiGradleScriptGenerator(catalog)

        // 1. Plain core UI with Swing enabled + all 9 backends: ZERO graphics {}, ZERO useLwjglGL, ZERO useVulkan
        val plainWithSwing = GenericUiProjectConfig(
            projectName = "BareApp",
            packageName = "com.bare.app",
            projectRootPath = "/tmp/bare",
            genericUiLibPath = "",
            knodeLibPath = "",
            selectedBackends = GenericUiTargetBackend.allSet(),
            swingUseLwjglGL = true,
            swingUseVulkan = true,
            bundleAngleOnWindows = true,
            bundleMoltenVkOnApple = true,
            bundleShaderc = true,
            compileSass = false,
            selectedExtensions = emptySet(),
            enableTesting = false
        )
        val plainDsl = gen.generateGenericUiDslBlock(plainWithSwing, catalog)
        expect(plainDsl.contains("all()")).toBe(true)
        expect(plainDsl.contains("graphics {")).toBe(false)
        expect(plainDsl.contains("useLwjglGL")).toBe(false)
        expect(plainDsl.contains("useVulkan")).toBe(false)
        expect(plainDsl.contains("extensions {")).toBe(false)

        // 2. Non-graphics extension (svg, notifications) with Swing: still ZERO graphics {}, ZERO useLwjglGL/useVulkan
        val svgOnlyWithSwing = plainWithSwing.copy(
            selectedBackends = setOf(GenericUiTargetBackend.WINDOWS, GenericUiTargetBackend.SWING),
            selectedExtensions = setOf(ExtensionSelection.byId("svg", catalog))
        )
        val svgDsl = gen.generateGenericUiDslBlock(svgOnlyWithSwing, catalog)
        expect(svgDsl.contains("swing()")).toBe(true)
        expect(svgDsl.contains("graphics {")).toBe(false)
        expect(svgDsl.contains("useLwjglGL")).toBe(false)
        expect(svgDsl.contains("useVulkan")).toBe(false)

        // 3. :extensions:graphics:gpu via custom(":extensions:graphics:gpu") unlocks graphics {} and Swing GL/VK even with empty catalog
        val customGpuWithAll = plainWithSwing.copy(
            customExtensionPaths = setOf(":extensions:graphics:gpu")
        )
        val customGpuDsl = gen.generateGenericUiDslBlock(customGpuWithAll, GenericUiExtensionCatalog.empty())
        expect(customGpuDsl.contains("all()")).toBe(false)
        expect(customGpuDsl.contains("useLwjglGL = true")).toBe(true)
        expect(customGpuDsl.contains("useVulkan = true")).toBe(true)
        expect(customGpuDsl.contains("graphics {")).toBe(true)
        expect(customGpuDsl.contains("custom(\":extensions:graphics:gpu\")")).toBe(true)
    }

    it("GenericUiStarterSourceGenerator emits core templates cleanly and rejects unsafe companion paths", timeoutMs = 15_000L) {
        val gen = GenericUiStarterSourceGenerator()
        val catalog = buildSampleCatalog()

        for (template in GenericUiProjectTemplateType.entries) {
            val cfg = GenericUiProjectConfig(
                projectName = "CoreApp",
                packageName = "com.example.coreapp",
                projectRootPath = "/tmp/coreapp",
                templateId = template.id
            )
            val src = gen.generateMainFragmentKt(cfg, catalog)
            expect(src.contains("package com.example.coreapp")).toBe(true)
            expect(src.contains("bootstrap.apply {")).toBe(true)
            expect(src.contains("style.apply {")).toBe(true)
            expect(src.contains("com.nexustools.genericui.ext.")).toBe(false)
        }

        // Unsafe companion file path attempting directory traversal must fail fast
        val unsafeCatalog = GenericUiExtensionCatalog.fromDescriptors(
            listOf(
                GenericUiExtensionDescriptor(
                    id = "unsafe",
                    dslMethodName = "unsafe",
                    category = "Test",
                    displayName = "Unsafe",
                    modulePath = ":extensions:test:unsafe",
                    companionFiles = listOf(
                        GenericUiCompanionFileTemplate(
                            relativePathTemplate = "../../outside.txt",
                            contentTemplate = "oops"
                        )
                    )
                )
            )
        )
        val tempDir = Files.createTempDirectory("genericui_unsafe_companion_")
        try {
            var thrown: IllegalArgumentException? = null
            try {
                GenericUiProjectManagerService(defaultCatalog = unsafeCatalog).createProject(
                    GenericUiProjectConfig(
                        projectName = "SafeCheck",
                        packageName = "com.example.safecheck",
                        projectRootPath = tempDir.resolve("proj").toString(),
                        selectedExtensions = setOf(ExtensionSelection.byId("unsafe", unsafeCatalog))
                    ),
                    catalogOverride = unsafeCatalog
                )
            } catch (ex: IllegalArgumentException) {
                thrown = ex
            }
            expect(thrown).toBeNotNull()
        } finally {
            cleanTempTreeSafe(tempDir)
        }
    }
}
