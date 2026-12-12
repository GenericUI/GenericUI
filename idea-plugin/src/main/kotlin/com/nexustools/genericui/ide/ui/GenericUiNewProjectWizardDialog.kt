package com.nexustools.genericui.ide.ui

import com.nexustools.genericui.ide.model.GenericUiExtensionCatalog
import com.nexustools.genericui.ide.model.GenericUiProjectConfig
import com.nexustools.genericui.ide.service.GenericUiProjectManagerService
import java.awt.BorderLayout
import java.awt.GridLayout
import java.nio.file.Path
import javax.swing.BorderFactory
import javax.swing.JLabel
import javax.swing.JPanel
import javax.swing.JTextField
import javax.swing.event.DocumentEvent
import javax.swing.event.DocumentListener

/**
 * New Project Wizard component & controller for creating a new `GenericUI` multiplatform project
 * in IntelliJ IDEA.
 *
 * Collects project name, package name, project root directory, and environment-backed framework paths
 * (`GENERICUI_HOME`, `KNODE_HOME`, or blank `""`), dynamically reloads extension descriptors from
 * [genericUiLibPathField], validates inputs, and invokes [GenericUiProjectManagerService.createProject].
 */
class GenericUiNewProjectWizardDialog(
    private val projectManagerService: GenericUiProjectManagerService = GenericUiProjectManagerService(),
    initialConfig: GenericUiProjectConfig? = null,
    initialCatalog: GenericUiExtensionCatalog? = null
) : JPanel(BorderLayout(10, 10)) {

    val projectNameField: JTextField = JTextField(initialConfig?.projectName ?: "MyGenericUiApp", 28)
    val packageNameField: JTextField = JTextField(initialConfig?.packageName ?: "com.example.mygenericuiapp", 28)
    val projectRootPathField: JTextField = JTextField(initialConfig?.projectRootPath ?: "", 36)
    val genericUiLibPathField: JTextField = JTextField(
        initialConfig?.genericUiLibPath ?: GenericUiExtensionCatalog.defaultGenericUiLibPath(),
        36
    )
    val knodeLibPathField: JTextField = JTextField(
        initialConfig?.knodeLibPath ?: GenericUiExtensionCatalog.defaultKNodeLibPath(),
        36
    )

    val checkboxPanel: GenericUiTargetCheckboxPanel = GenericUiTargetCheckboxPanel(
        scriptGenerator = projectManagerService.scriptGenerator,
        initialCatalog = initialCatalog
            ?: projectManagerService.resolveCatalog(genericUiLibPath = genericUiLibPathField.text.trim())
    )

    init {
        val metadataPanel = JPanel(GridLayout(5, 2, 8, 6)).apply {
            border = BorderFactory.createTitledBorder("GenericUI Project Metadata")
            add(JLabel("Project Name:"))
            add(projectNameField)
            add(JLabel("Package Name:"))
            add(packageNameField)
            add(JLabel("Project Location:"))
            add(projectRootPathField)
            add(JLabel("GenericUI Framework Path (or GENERICUI_HOME):"))
            add(genericUiLibPathField)
            add(JLabel("KNode Runtime Path (or KNODE_HOME):"))
            add(knodeLibPathField)
        }

        add(metadataPanel, BorderLayout.NORTH)
        add(checkboxPanel, BorderLayout.CENTER)

        if (initialConfig != null) {
            checkboxPanel.applyProjectConfig(initialConfig)
        }

        if (initialCatalog == null) {
            genericUiLibPathField.document.addDocumentListener(object : DocumentListener {
                override fun insertUpdate(e: DocumentEvent?) = reloadCatalogFromLibPath()
                override fun removeUpdate(e: DocumentEvent?) = reloadCatalogFromLibPath()
                override fun changedUpdate(e: DocumentEvent?) = reloadCatalogFromLibPath()
            })
        }
    }

    /**
     * Reloads [checkboxPanel]'s [GenericUiExtensionCatalog] based on the current
     * [genericUiLibPathField] value.
     */
    fun reloadCatalogFromLibPath() {
        val resolved = projectManagerService.resolveCatalog(
            genericUiLibPath = genericUiLibPathField.text.trim()
        )
        checkboxPanel.setExtensionCatalog(resolved)
    }

    /**
     * Validates the wizard fields and checkbox selections.
     * Returns a list of validation error messages (empty when valid).
     */
    fun validateWizardInputs(): List<String> = buildList {
        if (projectNameField.text.isBlank()) {
            add("Project name must not be blank.")
        }
        val pkg = packageNameField.text.trim()
        if (pkg.isBlank() || !Regex("""^[a-zA-Z_][a-zA-Z0-9_]*(\.[a-zA-Z_][a-zA-Z0-9_]*)*$""").matches(pkg)) {
            add("Package name '$pkg' is not a valid Kotlin package identifier.")
        }
        if (projectRootPathField.text.isBlank()) {
            add("Project root path must not be blank.")
        }
        if (checkboxPanel.getSelectedBackends().isEmpty()) {
            add("Select at least one GenericUI target backend.")
        }
    }

    /**
     * Constructs the [GenericUiProjectConfig] from the current wizard text fields and checkbox selections.
     */
    fun buildProjectConfig(): GenericUiProjectConfig =
        checkboxPanel.toProjectConfig(
            projectName = projectNameField.text.trim(),
            packageName = packageNameField.text.trim(),
            projectRootPath = projectRootPathField.text.trim(),
            genericUiLibPath = genericUiLibPathField.text.trim(),
            knodeLibPath = knodeLibPathField.text.trim()
        )

    /**
     * Validates the wizard state and scaffolds the new `GenericUI` project on disk.
     */
    fun finishAndCreateProject(): Path {
        val errors = validateWizardInputs()
        require(errors.isEmpty()) {
            "Invalid GenericUI New Project Wizard configuration: ${errors.joinToString("; ")}"
        }
        return projectManagerService.createProject(buildProjectConfig(), checkboxPanel.catalog)
    }
}
