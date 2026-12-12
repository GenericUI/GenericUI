package com.nexustools.genericui.ide.ui

import com.nexustools.genericui.ide.model.GenericUiExtensionCatalog
import com.nexustools.genericui.ide.model.GenericUiProjectConfig
import com.nexustools.genericui.ide.service.GenericUiProjectManagerService
import java.awt.BorderLayout
import java.nio.file.Path
import javax.swing.BorderFactory
import javax.swing.JLabel
import javax.swing.JPanel

/**
 * Project Management dialog panel (`Tools -> GenericUI -> Manage GenericUI Targets & Extensions...`)
 * that inspects an existing project's `build.gradle.kts`, pre-populates [GenericUiTargetCheckboxPanel]
 * with the currently enabled target backends, catalog extensions, custom paths, and gated GPU/Canvas3D
 * options, and writes the updated `build.gradle.kts` non-destructively when the user applies changes.
 */
class GenericUiManageTargetsDialog(
    val projectDir: Path,
    private val projectManagerService: GenericUiProjectManagerService = GenericUiProjectManagerService(),
    catalogOverride: GenericUiExtensionCatalog? = null
) : JPanel(BorderLayout(10, 10)) {

    private val effectiveCatalogOverride: GenericUiExtensionCatalog? = catalogOverride

    val checkboxPanel: GenericUiTargetCheckboxPanel = GenericUiTargetCheckboxPanel(
        scriptGenerator = projectManagerService.scriptGenerator,
        initialCatalog = catalogOverride ?: projectManagerService.resolveCatalog(projectDir = projectDir)
    )

    private var loadedConfig: GenericUiProjectConfig

    init {
        loadedConfig = projectManagerService.loadProjectConfig(projectDir, effectiveCatalogOverride)
        checkboxPanel.applyProjectConfig(loadedConfig)

        val headerPanel = JPanel(BorderLayout()).apply {
            border = BorderFactory.createTitledBorder("Managing Existing GenericUI Project")
            add(
                JLabel("Project: ${loadedConfig.projectName} (${projectDir.toAbsolutePath().normalize()})"),
                BorderLayout.CENTER
            )
        }

        add(headerPanel, BorderLayout.NORTH)
        add(checkboxPanel, BorderLayout.CENTER)
    }

    /**
     * Reloads the project's `build.gradle.kts` and extension catalog from disk and updates all checkboxes.
     */
    fun reloadFromDisk(): GenericUiProjectConfig {
        val refreshedCatalog = effectiveCatalogOverride ?: projectManagerService.resolveCatalog(projectDir = projectDir)
        checkboxPanel.setExtensionCatalog(refreshedCatalog)
        loadedConfig = projectManagerService.loadProjectConfig(projectDir, refreshedCatalog)
        checkboxPanel.applyProjectConfig(loadedConfig)
        return loadedConfig
    }

    /**
     * Writes the updated target backends, gated Swing Canvas3D GL/VK & GPU bundle options,
     * extensions, custom paths, preserved unknown statements, SASS setting, `:tests` flag,
     * window defaults, and Apple icon overrides back to the project's `build.gradle.kts`.
     */
    fun applyChanges(): Path {
        val aspectRatio = checkboxPanel.getSelectedWindowAspectRatio()
        val updatedBuildFile = projectManagerService.updateProjectTargetsAndExtensions(
            projectDir = projectDir,
            updatedBackends = checkboxPanel.getSelectedBackends(),
            updatedExtensions = checkboxPanel.getSelectedExtensions(),
            updatedCustomExtensionPaths = checkboxPanel.getCustomExtensionPaths(),
            updatedExtraKNodeExtensions = checkboxPanel.getSelectedExtraKNodeExtensions(),
            swingUseLwjglGL = checkboxPanel.swingLwjglGlCheckbox.isSelected,
            swingUseVulkan = checkboxPanel.swingVulkanCheckbox.isSelected,
            bundleAngleOnWindows = checkboxPanel.bundleAngleCheckbox.isSelected,
            bundleMoltenVkOnApple = checkboxPanel.bundleMoltenVkCheckbox.isSelected,
            bundleShaderc = checkboxPanel.bundleShadercCheckbox.isSelected,
            compileSass = checkboxPanel.compileSassCheckbox.isSelected,
            enableTesting = checkboxPanel.enableTestingCheckbox.isSelected,
            windowAlwaysOnTop = checkboxPanel.windowAlwaysOnTopCheckbox.isSelected,
            windowAspectRatioWidth = aspectRatio?.first,
            windowAspectRatioHeight = aspectRatio?.second,
            clearWindowAspectRatio = aspectRatio == null,
            appleIcon = checkboxPanel.appleIconField.text.trim(),
            macIcon = checkboxPanel.macIconField.text.trim(),
            iosIcon = checkboxPanel.iosIconField.text.trim(),
            ipadosIcon = checkboxPanel.ipadosIconField.text.trim(),
            catalogOverride = checkboxPanel.catalog
        )
        loadedConfig = projectManagerService.loadProjectConfig(projectDir, checkboxPanel.catalog)
        return updatedBuildFile
    }
}
