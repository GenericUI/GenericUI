package com.nexustools.genericui.ide.ui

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
 * with the currently enabled target backends and extensions, and writes the updated `build.gradle.kts`
 * when the user applies changes.
 */
class GenericUiManageTargetsDialog(
    val projectDir: Path,
    private val projectManagerService: GenericUiProjectManagerService = GenericUiProjectManagerService()
) : JPanel(BorderLayout(10, 10)) {

    val checkboxPanel: GenericUiTargetCheckboxPanel = GenericUiTargetCheckboxPanel()
    private var loadedConfig: GenericUiProjectConfig

    init {
        loadedConfig = projectManagerService.loadProjectConfig(projectDir)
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
     * Reloads the project's `build.gradle.kts` from disk and updates all checkboxes.
     */
    fun reloadFromDisk(): GenericUiProjectConfig {
        loadedConfig = projectManagerService.loadProjectConfig(projectDir)
        checkboxPanel.applyProjectConfig(loadedConfig)
        return loadedConfig
    }

    /**
     * Writes the updated target backends, Swing LWJGL options, extensions, SASS setting,
     * `:tests` (`JestElectricRunner`) flag, window defaults, and Apple icon overrides
     * back to the project's `build.gradle.kts`.
     */
    fun applyChanges(): Path {
        val aspectRatio = checkboxPanel.getSelectedWindowAspectRatio()
        val updatedBuildFile = projectManagerService.updateProjectTargetsAndExtensions(
            projectDir = projectDir,
            updatedBackends = checkboxPanel.getSelectedBackends(),
            updatedExtensions = checkboxPanel.getSelectedExtensions(),
            updatedExtraKNodeExtensions = checkboxPanel.getSelectedExtraKNodeExtensions(),
            swingUseLwjglGL = checkboxPanel.swingLwjglGlCheckbox.isSelected,
            swingUseVulkan = checkboxPanel.swingVulkanCheckbox.isSelected,
            compileSass = checkboxPanel.compileSassCheckbox.isSelected,
            enableTesting = checkboxPanel.enableTestingCheckbox.isSelected,
            windowAlwaysOnTop = checkboxPanel.windowAlwaysOnTopCheckbox.isSelected,
            windowAspectRatioWidth = aspectRatio?.first,
            windowAspectRatioHeight = aspectRatio?.second,
            clearWindowAspectRatio = aspectRatio == null,
            appleIcon = checkboxPanel.appleIconField.text.trim(),
            macIcon = checkboxPanel.macIconField.text.trim(),
            iosIcon = checkboxPanel.iosIconField.text.trim(),
            ipadosIcon = checkboxPanel.ipadosIconField.text.trim()
        )
        loadedConfig = projectManagerService.loadProjectConfig(projectDir)
        return updatedBuildFile
    }
}
