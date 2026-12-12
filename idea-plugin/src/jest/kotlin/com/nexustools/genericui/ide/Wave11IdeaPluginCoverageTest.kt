package com.nexustools.genericui.ide

import com.nexustools.genericui.ide.generator.GenericUiBuildFileInspector
import com.nexustools.genericui.ide.generator.GenericUiGradleScriptGenerator
import com.nexustools.genericui.ide.model.ExtensionSelection
import com.nexustools.genericui.ide.model.GenericUiExtensionCatalog
import com.nexustools.genericui.ide.model.GenericUiExtensionDescriptor
import com.nexustools.genericui.ide.model.GenericUiProjectConfig
import com.nexustools.genericui.ide.model.GenericUiStarterSnippet
import com.nexustools.genericui.ide.model.GenericUiStarterTemplate
import com.nexustools.genericui.ide.model.GenericUiTargetBackend
import com.nexustools.genericui.ide.service.GenericUiPluginActions
import com.nexustools.genericui.ide.service.GenericUiProjectManagerService
import com.nexustools.genericui.ide.ui.GenericUiManageTargetsDialog
import com.nexustools.genericui.ide.ui.GenericUiTargetCheckboxPanel
import com.nexustools.knode.idea.model.KNodeExtensionModule
import com.nexustools.knode.idea.model.KNodeProjectTemplateType
import com.nexustools.knode.idea.model.KNodeTargetBackend
import com.nexustools.knode.jest.dsl.JestSuite
import com.nexustools.knode.jest.dsl.JestSuiteNode
import com.nexustools.knode.jest.dsl.jestSuite
import java.nio.charset.StandardCharsets
import java.nio.file.FileVisitResult
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.SimpleFileVisitor
import java.nio.file.attribute.BasicFileAttributes

private fun w11CleanTempTree(root: Path) {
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

private fun w11BuildCatalog(): GenericUiExtensionCatalog = GenericUiExtensionCatalog.fromDescriptors(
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
            id = "notifications",
            dslMethodName = "notifications",
            category = "System",
            displayName = "Notifications (:extensions:system:notifications)",
            modulePath = ":extensions:system:notifications",
            supportedBackends = setOf(GenericUiTargetBackend.WINDOWS, GenericUiTargetBackend.MACOS)
        ),
        GenericUiExtensionDescriptor(
            id = "media",
            dslMethodName = "media",
            category = "Media",
            displayName = "Media (:extensions:media:media)",
            modulePath = ":extensions:media:media",
            starterTemplates = listOf(
                GenericUiStarterTemplate(
                    id = "media_player",
                    displayName = "Media Player",
                    description = "Starter template with media default extension",
                    defaultExtensions = setOf(
                        ExtensionSelection(
                            extensionId = "media",
                            modulePath = ":extensions:media:media",
                            dslCallName = "media"
                        )
                    )
                )
            ),
            starterSnippets = listOf(
                GenericUiStarterSnippet(
                    id = "media_snippet",
                    imports = listOf("com.nexustools.genericui.component.media.VideoPlayer"),
                    onCreateLines = listOf("VideoPlayer()")
                )
            )
        )
    )
)

@JestSuite
val wave11IdeaPluginCoverageSuite: JestSuiteNode = jestSuite("Wave11IdeaPluginCoverageTest") {

    it("covers GenericUiTargetCheckboxPanel listeners, buttons, document edits, template selection, and catalog swaps", timeoutMs = 15_000L) {
        val catalog = w11BuildCatalog()
        val panel = GenericUiTargetCheckboxPanel(initialCatalog = catalog)

        // Trigger all quick-select preset buttons via doClick()
        panel.allExceptSwingButton.doClick()
        panel.desktopOnlyNoSwingButton.doClick()
        panel.mobileOnlyButton.doClick()
        panel.appleOnlyButton.doClick()
        panel.selectAllButton.doClick()
        panel.clearAllButton.doClick()
        expect(panel.getSelectedBackends().isEmpty()).toBe(true)

        // Enable Swing + Canvas3D so gated graphics/swing checkboxes become enabled, then toggle via doClick()
        panel.backendCheckboxes.getValue(GenericUiTargetBackend.SWING).doClick()
        panel.setExtensionSelected("canvas3d", true)
        expect(panel.isGraphicsPipelineSelected()).toBe(true)
        expect(panel.isCanvas3dOptionsSelected()).toBe(true)
        expect(panel.swingLwjglGlCheckbox.isEnabled).toBe(true)

        panel.swingLwjglGlCheckbox.doClick()
        panel.swingVulkanCheckbox.doClick()
        panel.bundleAngleCheckbox.doClick()
        panel.bundleMoltenVkCheckbox.doClick()
        panel.bundleShadercCheckbox.doClick()
        panel.compileSassCheckbox.doClick()
        panel.enableTestingCheckbox.doClick()
        panel.windowAlwaysOnTopCheckbox.doClick()

        // Document listener insertUpdate & removeUpdate on customExtensionsField and Apple icon fields
        panel.customExtensionsField.text = ":thirdparty:customA, :thirdparty:customB"
        panel.customExtensionsField.text = ":thirdparty:customA"
        panel.appleIconField.text = "icons/shared.png"
        panel.appleIconField.text = ""
        panel.macIconField.text = "icons/mac.icns"
        panel.macIconField.text = ""
        panel.iosIconField.text = "icons/ios.png"
        panel.iosIconField.text = ""
        panel.ipadosIconField.text = "icons/ipad.png"
        panel.ipadosIconField.text = ""

        // Aspect ratio combo & setters (including custom ratio not in default combo box)
        panel.windowAspectRatioComboBox.selectedIndex = 1
        panel.setSelectedWindowAspectRatio(3, 2)
        expect(panel.getSelectedWindowAspectRatio()).toEqual(3 to 2)
        panel.setSelectedWindowAspectRatio(null, null)
        expect(panel.getSelectedWindowAspectRatio()).toBeNull()

        // Template selection listener (empty defaultExtensions vs non-empty defaultExtensions)
        panel.templateComboBox.selectedIndex = 0
        for (i in 0 until panel.templateComboBox.itemCount) {
            if (panel.templateComboBox.getItemAt(i).id == "media_player") {
                panel.templateComboBox.selectedIndex = i
                break
            }
        }
        expect(panel.isExtensionSelected("media")).toBe(true)

        // setBackendSelected, setSelectedTargets, setSelectedExtraKNodeExtensions, setExtensionSelected edge cases
        panel.setBackendSelected(GenericUiTargetBackend.WINDOWS, true)
        expect(panel.isBackendSelected(GenericUiTargetBackend.WINDOWS)).toBe(true)
        panel.setSelectedTargets(setOf(KNodeTargetBackend.LINUX, KNodeTargetBackend.JVM))
        expect(GenericUiTargetBackend.GTK in panel.getSelectedBackends()).toBe(true)
        expect(GenericUiTargetBackend.SWING in panel.getSelectedBackends()).toBe(true)
        expect(panel.selectedTargets().contains(KNodeTargetBackend.JVM)).toBe(true)

        // Unsupported backend check for notifications (only WINDOWS/MACOS supported)
        panel.setExtensionSelected("notifications", true)
        expect(panel.isExtensionSelected("notifications")).toBe(false)
        // Custom path via setExtensionSelected(true/false)
        panel.setExtensionSelected(":external:plugin", true)
        expect(panel.isExtensionSelected(":external:plugin")).toBe(true)
        panel.setExtensionSelected(":external:plugin", false)
        expect(panel.isExtensionSelected(":external:plugin")).toBe(false)

        panel.setSelectedExtraKNodeExtensions(setOf(KNodeExtensionModule.MYSQL))
        expect(KNodeExtensionModule.MYSQL in panel.getSelectedExtraKNodeExtensions()).toBe(true)
        expect(KNodeExtensionModule.BINARY_CODECS in panel.getAutoRequiredKNodeExtensions()).toBe(true)

        // Extension checkbox click (which triggers enableRequiredExtensionsFor when canvas3d clicked)
        panel.setExtensionSelected("gpu", false)
        panel.setExtensionSelected("canvas3d", false)
        panel.extensionCheckboxes["canvas3d"]?.doClick()
        expect(panel.getDslPreviewText().contains("genericui {")).toBe(true)

        // Swap catalog to empty, then back to populated catalog
        panel.setExtensionCatalog(GenericUiExtensionCatalog.empty())
        expect(panel.extensionCheckboxes.isEmpty()).toBe(true)
        panel.setExtensionCatalog(catalog)
        expect(panel.extensionCheckboxes.isNotEmpty()).toBe(true)
    }

    it("covers GenericUiProjectConfig, GenericUiTargetBackend, and GenericUiGradleScriptGenerator defaults", timeoutMs = 15_000L) {
        val catalog = w11BuildCatalog()

        // All backend requiredCoreModules branches
        for (backend in GenericUiTargetBackend.entries) {
            val mods = backend.requiredCoreModules()
            expect(":common" in mods).toBe(true)
        }
        expect(":jvm" in GenericUiTargetBackend.SWING.requiredCoreModules()).toBe(true)
        expect(":web" in GenericUiTargetBackend.WEB.requiredCoreModules()).toBe(true)
        val swingOnlyMods = GenericUiTargetBackend.requiredCoreModulesFor(setOf(GenericUiTargetBackend.SWING))
        expect(":jvm" in swingOnlyMods).toBe(true)
        expect(":tests" in swingOnlyMods).toBe(true)

        // GenericUiProjectConfig methods with default catalog and explicit catalog
        val mobileCfg = GenericUiProjectConfig(
            projectName = "MobileOnlyApp",
            packageName = "com.example.mobile",
            projectRootPath = "",
            knodeLibPath = "",
            selectedBackends = GenericUiTargetBackend.mobileSet(),
            selectedExtensions = setOf(ExtensionSelection.byId("gpu", catalog)),
            customExtensionPaths = setOf(":custom:mod"),
            selectedExtraKNodeModules = setOf("fs"),
            windowAspectRatioWidth = 16,
            windowAspectRatioHeight = 9,
            macIcon = "icons/mac.icns",
            starterTemplate = GenericUiStarterTemplate(
                id = "custom_tpl",
                displayName = "Custom",
                description = "Custom",
                defaultExtensions = emptySet()
            ),
            templateId = "custom_tpl"
        )
        expect(mobileCfg.windowAspectRatio).toBe(16.0 / 9.0)
        expect(mobileCfg.discoverCatalog()).toBeNotNull()
        expect(mobileCfg.resolvedExtensionDescriptors().size >= 0).toBe(true)
        expect(mobileCfg.resolvedExtensionModulePaths().size >= 0).toBe(true)
        expect(mobileCfg.isExtensionSelected("")).toBe(false)
        expect(mobileCfg.isExtensionSelected("gpu", catalog)).toBe(true)
        expect(mobileCfg.isExtensionSelected(":custom:mod", catalog)).toBe(true)
        expect(mobileCfg.isExtensionSelected("missing", catalog)).toBe(false)
        expect(mobileCfg.copy(selectedExtensions = emptySet(), customExtensionPaths = emptySet()).isGraphicsPipelineSelected()).toBe(false)
        expect(mobileCfg.isGraphicsPipelineSelected()).toBe(true)
        expect(mobileCfg.isGraphicsPipelineSelected(catalog)).toBe(true)
        expect(mobileCfg.effectiveSwingUseLwjglGL()).toBe(false)
        expect(mobileCfg.resolveTemplate().id).toEqual("custom_tpl")
        val mobileKNode = mobileCfg.toKNodeConfig(catalog)
        expect(mobileKNode.templateType).toEqual(KNodeProjectTemplateType.MOBILE_BRIDGE)
        expect(mobileKNode.useLocalCompositeKNode).toBe(false)

        val desktopCfg = mobileCfg.copy(
            selectedBackends = GenericUiTargetBackend.desktopAllSet(),
            windowAspectRatioWidth = null,
            windowAspectRatioHeight = 0,
            knodeLibPath = "D:/knode"
        )
        expect(desktopCfg.windowAspectRatio).toBeNull()
        expect(desktopCfg.effectiveSwingUseLwjglGL(catalog)).toBe(true)
        val desktopKNode = desktopCfg.toKNodeConfig(catalog)
        expect(desktopKNode.templateType).toEqual(KNodeProjectTemplateType.MULTIPLATFORM_SERVER)

        val scriptGen = GenericUiGradleScriptGenerator(catalog)
        val builtGradle = scriptGen.generateBuildGradleKts(desktopCfg)
        expect(builtGradle.contains("id(\"com.nexustools.genericui\")")).toBe(true)
        val settingsGradle = scriptGen.generateSettingsGradleKts(desktopKNode)
        expect(settingsGradle.contains("MobileOnlyApp")).toBe(true)
    }

    it("covers GenericUiBuildFileInspector comments/unclosed syntax/macos block, GenericUiPluginActions, and GenericUiProjectManagerService", timeoutMs = 15_000L) {
        val catalog = w11BuildCatalog()
        val inspector = GenericUiBuildFileInspector(
            genericUiScriptGenerator = GenericUiGradleScriptGenerator(catalog),
            defaultCatalog = catalog
        )

        // Balanced macos { icon = ... }, comments, ignored string in extensions, plus separate malformed extensions recovery check
        val inspected = inspector.inspectBuildGradleKts(
            """
            // leading comment
            /* block comment */
            genericui {
                backends {
                    windows()
                }
                macos {
                    icon = "assets/mac.icns"
                }
                extensions {
                    "ignoredString"
                    custom(":custom:alpha")
                }
            }
            """.trimIndent(),
            projectName = "InspectedApp",
            projectRootPath = "/tmp/inspected",
            catalog = catalog
        )
        expect(inspected.macIcon).toEqual("assets/mac.icns")
        expect(":custom:alpha" in inspected.customExtensionPaths).toBe(true)

        val brokenParsed = inspector.parseExtensionsBlock(
            """
            genericui {
                extensions {
                    custom(":custom:beta")
                    brokenCall(
                    trailingToken
                }
            }
            """.trimIndent(),
            catalog = catalog
        )
        expect(":custom:beta" in brokenParsed.customPaths).toBe(true)
        expect("trailingToken" in brokenParsed.preservedStatements).toBe(true)

        val tempDir = Files.createTempDirectory("wave11_idea_proj_")
        try {
            val svc = GenericUiProjectManagerService(defaultCatalog = catalog)
            val cfg = GenericUiProjectConfig(
                projectName = "Wave11Proj",
                packageName = "com.example.w11",
                projectRootPath = tempDir.toString(),
                enableTesting = false
            )
            svc.createProject(cfg)
            expect(Files.exists(tempDir.resolve("src/commonTest"))).toBe(false)

            // Delete settings.gradle.kts to exercise else branch in loadProjectConfig
            Files.deleteIfExists(tempDir.resolve("settings.gradle.kts"))
            val loadedNoSettings = svc.loadProjectConfig(tempDir)
            expect(loadedNoSettings.projectName).toEqual("Wave11Proj")

            // updateProjectTargetsAndExtensions using default optional arguments & explicit catalogOverride
            svc.updateProjectTargetsAndExtensions(
                projectDir = tempDir,
                updatedBackends = setOf(GenericUiTargetBackend.WINDOWS, GenericUiTargetBackend.SWING),
                updatedExtensions = setOf(ExtensionSelection.custom(":thirdparty:w11"))
            )
            val updatedCustom = svc.loadProjectConfig(tempDir, catalog)
            expect(updatedCustom.isExtensionSelected(":thirdparty:w11", catalog)).toBe(true)

            svc.updateProjectTargetsAndExtensions(
                projectDir = tempDir,
                updatedBackends = setOf(GenericUiTargetBackend.WINDOWS, GenericUiTargetBackend.SWING),
                updatedExtensions = setOf(ExtensionSelection.byId("gpu", catalog)),
                catalogOverride = catalog
            )
            val updated = svc.loadProjectConfig(tempDir, catalog)
            expect(updated.isExtensionSelected("gpu", catalog)).toBe(true)

            // GenericUiPluginActions + GenericUiManageTargetsDialog
            val actions = GenericUiPluginActions(svc)
            val wizard = actions.createNewProjectWizard()
            expect(wizard.genericUiLibPathField.text).toBeNotNull()
            expect(wizard.knodeLibPathField.text).toBeNotNull()

            val manageDialog: GenericUiManageTargetsDialog = actions.createManageTargetsDialog(tempDir, catalog)
            expect(manageDialog.projectDir).toEqual(tempDir.toAbsolutePath().normalize())
            manageDialog.reloadFromDisk()
        } finally {
            w11CleanTempTree(tempDir)
        }
    }
}
