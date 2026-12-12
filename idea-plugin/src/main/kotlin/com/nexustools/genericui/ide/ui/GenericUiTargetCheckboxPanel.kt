package com.nexustools.genericui.ide.ui

import com.nexustools.genericui.ide.generator.GenericUiGradleScriptGenerator
import com.nexustools.genericui.ide.model.ExtensionSelection
import com.nexustools.genericui.ide.model.GenericUiExtensionCatalog
import com.nexustools.genericui.ide.model.GenericUiExtensionDescriptor
import com.nexustools.genericui.ide.model.GenericUiProjectConfig
import com.nexustools.genericui.ide.model.GenericUiProjectTemplateType
import com.nexustools.genericui.ide.model.GenericUiStarterTemplate
import com.nexustools.genericui.ide.model.GenericUiTargetBackend
import com.nexustools.knode.idea.model.KNodeExtensionModule
import com.nexustools.knode.idea.model.KNodeTargetBackend
import com.nexustools.knode.idea.ui.KNodeExtensionCheckboxPanel
import com.nexustools.knode.idea.ui.KNodeTargetCheckboxPanel
import java.awt.BorderLayout
import java.awt.FlowLayout
import java.awt.GridLayout
import javax.swing.BorderFactory
import javax.swing.BoxLayout
import javax.swing.DefaultComboBoxModel
import javax.swing.JButton
import javax.swing.JCheckBox
import javax.swing.JComboBox
import javax.swing.JLabel
import javax.swing.JPanel
import javax.swing.JScrollPane
import javax.swing.JTextArea
import javax.swing.JTextField
import javax.swing.event.DocumentEvent
import javax.swing.event.DocumentListener

/**
 * Interactive Swing/IntelliJ IDEA configuration panel extending [KNodeTargetCheckboxPanel] with grouped
 * checkboxes for all 9 `GenericUI` target backends, quick-select preset buttons, dynamically discovered
 * categorized GenericUI extension checkboxes from [GenericUiExtensionCatalog], `custom(":...")` module
 * path input, strictly gated GPU & Swing Canvas3D GL/VK options, an embedded [KNodeExtensionCheckboxPanel],
 * starter project template selector (core + descriptor-contributed templates), testing/SASS/window defaults,
 * Apple icon overrides, and a live preview of the generated `genericui { ... }` Gradle DSL block.
 */
open class GenericUiTargetCheckboxPanel(
    private val scriptGenerator: GenericUiGradleScriptGenerator = GenericUiGradleScriptGenerator(),
    initialCatalog: GenericUiExtensionCatalog = GenericUiExtensionCatalog.discover()
) : KNodeTargetCheckboxPanel(
    initialSelection = GenericUiTargetBackend.defaultSelectedSet()
        .map { it.toKNodeBackend() }
        .toCollection(LinkedHashSet())
) {

    var catalog: GenericUiExtensionCatalog = initialCatalog
        private set

    val backendCheckboxes: Map<GenericUiTargetBackend, JCheckBox> =
        GenericUiTargetBackend.entries.associateWith { backend ->
            JCheckBox(backend.displayName, backend.defaultSelected).apply {
                name = "backend_${backend.id}"
            }
        }

    val swingLwjglGlCheckbox: JCheckBox =
        JCheckBox("Swing: Enable LWJGL OpenGL / OpenGL ES (Canvas3D GL)", false).apply {
            name = "swing_lwjgl_gl"
            isEnabled = false
        }

    val swingVulkanCheckbox: JCheckBox =
        JCheckBox("Swing: Enable LWJGL Vulkan & MoltenVK (Canvas3D VK)", false).apply {
            name = "swing_vulkan"
            isEnabled = false
        }

    val bundleAngleCheckbox: JCheckBox =
        JCheckBox("Graphics: Bundle Google ANGLE on Windows", false).apply {
            name = "graphics_bundle_angle"
            isEnabled = false
        }

    val bundleMoltenVkCheckbox: JCheckBox =
        JCheckBox("Graphics: Bundle MoltenVK on Apple", false).apply {
            name = "graphics_bundle_moltenvk"
            isEnabled = false
        }

    val bundleShadercCheckbox: JCheckBox =
        JCheckBox("Graphics: Bundle Shaderc SPIR-V Compiler", false).apply {
            name = "graphics_bundle_shaderc"
            isEnabled = false
        }

    var extensionCheckboxes: Map<String, JCheckBox> = emptyMap()
        private set

    val customExtensionsField: JTextField = JTextField("", 32).apply {
        name = "custom_extensions_field"
        toolTipText = "Comma-separated custom Gradle module paths emitted as custom(\":...\")"
    }

    val knodeExtensionsPanel: KNodeExtensionCheckboxPanel = KNodeExtensionCheckboxPanel(
        initialSelection = emptySet(),
        initialTargets = GenericUiTargetBackend.defaultSelectedSet()
            .map { it.toKNodeBackend() }
            .toCollection(LinkedHashSet())
    )

    val allExceptSwingButton: JButton = JButton("All Except Swing")
    val desktopOnlyNoSwingButton: JButton = JButton("Desktop Only (No Swing)")
    val mobileOnlyButton: JButton = JButton("Mobile Only")
    val appleOnlyButton: JButton = JButton("Apple Only")
    val selectAllButton: JButton = JButton("Select All")
    val clearAllButton: JButton = JButton("Clear All")

    val templateComboBox: JComboBox<GenericUiStarterTemplate> = JComboBox()

    val compileSassCheckbox: JCheckBox = JCheckBox("Compile SASS (.scss / .sass) Stylesheets at Build Time", true)
    val enableTestingCheckbox: JCheckBox = JCheckBox("Enable knode:jest & :tests (JestElectricRunner)", true)
    val windowAlwaysOnTopCheckbox: JCheckBox = JCheckBox("Window: Always On Top", false)
    val windowAspectRatioComboBox: JComboBox<String> = JComboBox(
        arrayOf("Unconstrained", "16:9", "16:10", "21:9", "4:3", "1:1")
    )

    val appleIconField: JTextField = JTextField("", 14)
    val macIconField: JTextField = JTextField("", 14)
    val iosIconField: JTextField = JTextField("", 14)
    val ipadosIconField: JTextField = JTextField("", 14)

    val dslPreviewArea: JTextArea = JTextArea(14, 60).apply {
        isEditable = false
    }

    private val extensionsPanel: JPanel = JPanel().apply {
        layout = BoxLayout(this, BoxLayout.Y_AXIS)
        border = BorderFactory.createTitledBorder("GenericUI Extension Modules (Discovered from Catalog)")
    }

    private var updatingCheckboxes: Boolean = false
    private var syncingSuperTargets: Boolean = false
    private var lastGraphicsActive: Boolean = false
    private var lastCanvas3dActive: Boolean = false
    private var preservedExtensionStatements: List<String> = emptyList()
    private var configuredExtensionBlocks: Map<String, String> = emptyMap()
    private var preservedThemeMode: String = "auto"
    private var preservedGlobalStyleSheet: String = "styles/main.scss"

    init {
        removeAll()
        layout = BorderLayout(8, 8)
        val mainContent = JPanel()
        mainContent.layout = BoxLayout(mainContent, BoxLayout.Y_AXIS)

        // 1. Preset Buttons Row
        val presetBar = JPanel(FlowLayout(FlowLayout.LEFT, 6, 4)).apply {
            border = BorderFactory.createTitledBorder("Quick Target Presets")
            add(allExceptSwingButton)
            add(desktopOnlyNoSwingButton)
            add(mobileOnlyButton)
            add(appleOnlyButton)
            add(selectAllButton)
            add(clearAllButton)
        }
        mainContent.add(presetBar)

        // 2. Grouped Target Backend Checkboxes
        val backendsContainer = JPanel(GridLayout(1, 3, 8, 8)).apply {
            border = BorderFactory.createTitledBorder("Target Platform Backends")
        }

        val desktopPanel = JPanel().apply {
            layout = BoxLayout(this, BoxLayout.Y_AXIS)
            border = BorderFactory.createTitledBorder("Desktop Targets")
            for (backend in GenericUiTargetBackend.entries.filter { it.category == "Desktop" }) {
                add(backendCheckboxes.getValue(backend))
            }
            add(swingLwjglGlCheckbox)
            add(swingVulkanCheckbox)
        }

        val mobilePanel = JPanel().apply {
            layout = BoxLayout(this, BoxLayout.Y_AXIS)
            border = BorderFactory.createTitledBorder("Mobile & Tablet Targets")
            for (backend in GenericUiTargetBackend.entries.filter { it.category == "Mobile" }) {
                add(backendCheckboxes.getValue(backend))
            }
        }

        val webPanel = JPanel().apply {
            layout = BoxLayout(this, BoxLayout.Y_AXIS)
            border = BorderFactory.createTitledBorder("Web Targets")
            for (backend in GenericUiTargetBackend.entries.filter { it.category == "Web" }) {
                add(backendCheckboxes.getValue(backend))
            }
        }

        backendsContainer.add(desktopPanel)
        backendsContainer.add(mobilePanel)
        backendsContainer.add(webPanel)
        mainContent.add(backendsContainer)

        // 2b. Gated Graphics Pipeline Options (Active only when :extensions:graphics:gpu or :extensions:graphics:canvas3d is selected)
        val graphicsOptionsPanel = JPanel(FlowLayout(FlowLayout.LEFT, 8, 4)).apply {
            border = BorderFactory.createTitledBorder("GPU & Graphics Pipeline Options (Requires :extensions:graphics:gpu or :extensions:graphics:canvas3d)")
            add(bundleAngleCheckbox)
            add(bundleMoltenVkCheckbox)
            add(bundleShadercCheckbox)
        }
        mainContent.add(graphicsOptionsPanel)

        // 3. Dynamically Discovered Categorized Extension Checkboxes + Custom Module Input
        rebuildExtensionsPanel(selectedBefore = emptySet())
        mainContent.add(extensionsPanel)

        val customPanel = JPanel(FlowLayout(FlowLayout.LEFT, 8, 4)).apply {
            border = BorderFactory.createTitledBorder("Custom Extension Module Paths")
            add(JLabel("custom(\"...\") paths (comma-separated):"))
            add(customExtensionsField)
        }
        mainContent.add(customPanel)

        // 3b. Embedded KNode Extensions Checkboxes
        val knodePanel = JPanel(BorderLayout()).apply {
            border = BorderFactory.createTitledBorder("Embedded KNode Extensions (Locked = Required by GenericUI)")
            add(knodeExtensionsPanel, BorderLayout.CENTER)
        }
        mainContent.add(knodePanel)

        // 4. Template, SASS, Testing, & Window Options
        rebuildTemplateComboBox(selectedTemplateId = GenericUiProjectTemplateType.STANDARD_FRAGMENT.id)
        val optionsPanel = JPanel(FlowLayout(FlowLayout.LEFT, 8, 4)).apply {
            border = BorderFactory.createTitledBorder("Starter Template, Testing & Window Defaults")
            add(JLabel("Starter Template:"))
            add(templateComboBox)
            add(compileSassCheckbox)
            add(enableTestingCheckbox)
            add(windowAlwaysOnTopCheckbox)
            add(JLabel("Aspect Ratio:"))
            add(windowAspectRatioComboBox)
        }
        mainContent.add(optionsPanel)

        // 5. Apple Icon & Per-Target Apple Icon Options
        val appleIconPanel = JPanel(FlowLayout(FlowLayout.LEFT, 8, 4)).apply {
            border = BorderFactory.createTitledBorder("Apple Icon Options (Optional)")
            add(JLabel("Shared appleIcon:"))
            add(appleIconField)
            add(JLabel("macOS icon:"))
            add(macIconField)
            add(JLabel("iOS icon:"))
            add(iosIconField)
            add(JLabel("iPadOS icon:"))
            add(ipadosIconField)
        }
        mainContent.add(appleIconPanel)

        add(JScrollPane(mainContent), BorderLayout.CENTER)

        // 6. Live Gradle DSL Preview
        val previewPanel = JPanel(BorderLayout()).apply {
            border = BorderFactory.createTitledBorder("Generated build.gradle.kts genericui { ... } DSL Preview")
            add(JScrollPane(dslPreviewArea), BorderLayout.CENTER)
        }
        add(previewPanel, BorderLayout.SOUTH)

        wireListeners()
        syncGraphicsAndSwingSubCheckboxes()
        syncKNodePanels()
        refreshDslPreview()
    }

    /**
     * Replaces the active [GenericUiExtensionCatalog], rebuilding extension checkboxes and starter
     * template options dynamically while preserving currently selected extension IDs/paths.
     */
    fun setExtensionCatalog(newCatalog: GenericUiExtensionCatalog) {
        val currentSelection = getSelectedExtensions()
        val currentTemplateId = selectedTemplateId
        catalog = newCatalog

        updatingCheckboxes = true
        try {
            rebuildExtensionsPanel(selectedBefore = currentSelection)
            val remainingCustom = getCustomExtensionPaths().filter { newCatalog.find(it) == null }
            customExtensionsField.text = remainingCustom.joinToString(", ")
            rebuildTemplateComboBox(selectedTemplateId = currentTemplateId)
            syncGraphicsAndSwingSubCheckboxes()
            syncKNodePanels()
        } finally {
            updatingCheckboxes = false
        }
        revalidate()
        repaint()
        refreshDslPreview()
    }

    private fun rebuildExtensionsPanel(selectedBefore: Set<ExtensionSelection>) {
        extensionsPanel.removeAll()
        val builtCheckboxes = linkedMapOf<String, JCheckBox>()

        if (catalog.isEmpty()) {
            extensionsPanel.add(
                JLabel("No extension descriptors discovered yet. Set GenericUI Framework Path or use custom(...) below.")
            )
        } else {
            for (category in catalog.categories) {
                val descriptors = catalog.byCategory(category)
                if (descriptors.isEmpty()) continue
                val categoryPanel = JPanel(GridLayout(0, 2, 6, 2)).apply {
                    border = BorderFactory.createTitledBorder(category)
                    for (desc in descriptors) {
                        val isChecked = selectedBefore.any { sel ->
                            desc.matchesIdentifier(sel.modulePath.ifBlank { sel.extensionId })
                        }
                        val cb = JCheckBox(desc.displayName, isChecked).apply {
                            name = "ext_${desc.id}"
                            toolTipText = desc.description
                            addActionListener {
                                if (!updatingCheckboxes) {
                                    if (isSelected) {
                                        enableRequiredExtensionsFor(desc)
                                    }
                                    syncGraphicsAndSwingSubCheckboxes()
                                    syncKNodePanels()
                                    refreshDslPreview()
                                }
                            }
                        }
                        builtCheckboxes[desc.id] = cb
                        add(cb)
                    }
                }
                extensionsPanel.add(categoryPanel)
            }
        }
        extensionCheckboxes = builtCheckboxes
    }

    private fun rebuildTemplateComboBox(selectedTemplateId: String) {
        val allTemplates = catalog.templates()
        templateComboBox.model = DefaultComboBoxModel(allTemplates.toTypedArray())
        val matching = allTemplates.firstOrNull { it.id.equals(selectedTemplateId, ignoreCase = true) }
            ?: allTemplates.firstOrNull()
        if (matching != null) {
            templateComboBox.selectedItem = matching
        }
    }

    private fun wireListeners() {
        allExceptSwingButton.addActionListener { selectAllExceptSwing() }
        desktopOnlyNoSwingButton.addActionListener { selectDesktopExceptSwing() }
        mobileOnlyButton.addActionListener { selectMobileOnly() }
        appleOnlyButton.addActionListener { selectAppleOnly() }
        selectAllButton.addActionListener { selectAllBackends() }
        clearAllButton.addActionListener { clearAllBackends() }

        for ((_, checkbox) in backendCheckboxes) {
            checkbox.addActionListener {
                if (!updatingCheckboxes) {
                    syncGraphicsAndSwingSubCheckboxes()
                    syncKNodePanels()
                    refreshDslPreview()
                }
            }
        }

        swingLwjglGlCheckbox.addActionListener {
            if (!updatingCheckboxes) refreshDslPreview()
        }
        swingVulkanCheckbox.addActionListener {
            if (!updatingCheckboxes) refreshDslPreview()
        }
        bundleAngleCheckbox.addActionListener {
            if (!updatingCheckboxes) refreshDslPreview()
        }
        bundleMoltenVkCheckbox.addActionListener {
            if (!updatingCheckboxes) refreshDslPreview()
        }
        bundleShadercCheckbox.addActionListener {
            if (!updatingCheckboxes) refreshDslPreview()
        }

        customExtensionsField.onTextChanged {
            if (!updatingCheckboxes) {
                syncGraphicsAndSwingSubCheckboxes()
                syncKNodePanels()
                refreshDslPreview()
            }
        }

        knodeExtensionsPanel.setOnSelectionChanged {
            if (!updatingCheckboxes) {
                refreshDslPreview()
            }
        }

        templateComboBox.addActionListener {
            if (!updatingCheckboxes) {
                val chosen = selectedTemplate
                if (chosen.defaultExtensions.isNotEmpty()) {
                    val merged = getSelectedExtensions() + chosen.defaultExtensions
                    setSelectedExtensions(merged)
                } else {
                    refreshDslPreview()
                }
            }
        }

        compileSassCheckbox.addItemListener {
            if (!updatingCheckboxes) refreshDslPreview()
        }
        enableTestingCheckbox.addItemListener {
            if (!updatingCheckboxes) refreshDslPreview()
        }
        windowAlwaysOnTopCheckbox.addItemListener {
            if (!updatingCheckboxes) refreshDslPreview()
        }
        windowAspectRatioComboBox.addActionListener {
            if (!updatingCheckboxes) refreshDslPreview()
        }

        appleIconField.onTextChanged { if (!updatingCheckboxes) refreshDslPreview() }
        macIconField.onTextChanged { if (!updatingCheckboxes) refreshDslPreview() }
        iosIconField.onTextChanged { if (!updatingCheckboxes) refreshDslPreview() }
        ipadosIconField.onTextChanged { if (!updatingCheckboxes) refreshDslPreview() }
    }

    private fun JTextField.onTextChanged(callback: () -> Unit) {
        document.addDocumentListener(object : DocumentListener {
            override fun insertUpdate(e: DocumentEvent?) = callback()
            override fun removeUpdate(e: DocumentEvent?) = callback()
            override fun changedUpdate(e: DocumentEvent?) = callback()
        })
    }

    private fun syncGraphicsAndSwingSubCheckboxes() {
        val graphicsActive = isGraphicsPipelineSelected()
        val canvas3dActive = isCanvas3dOptionsSelected()
        val swingChecked = backendCheckboxes.getValue(GenericUiTargetBackend.SWING).isSelected

        if (!graphicsActive) {
            bundleAngleCheckbox.isEnabled = false
            bundleAngleCheckbox.isSelected = false
            bundleMoltenVkCheckbox.isEnabled = false
            bundleMoltenVkCheckbox.isSelected = false
            bundleShadercCheckbox.isEnabled = false
            bundleShadercCheckbox.isSelected = false
        } else {
            bundleAngleCheckbox.isEnabled = true
            bundleMoltenVkCheckbox.isEnabled = true
            bundleShadercCheckbox.isEnabled = true
            if (!lastGraphicsActive) {
                bundleAngleCheckbox.isSelected = true
                bundleMoltenVkCheckbox.isSelected = true
                bundleShadercCheckbox.isSelected = true
            }
        }

        if (!canvas3dActive || !swingChecked) {
            swingLwjglGlCheckbox.isEnabled = false
            swingVulkanCheckbox.isEnabled = false
            if (!canvas3dActive) {
                swingLwjglGlCheckbox.isSelected = false
                swingVulkanCheckbox.isSelected = false
            }
        } else {
            swingLwjglGlCheckbox.isEnabled = true
            swingVulkanCheckbox.isEnabled = true
            if (!lastCanvas3dActive) {
                swingLwjglGlCheckbox.isSelected = true
                swingVulkanCheckbox.isSelected = true
            }
        }

        lastGraphicsActive = graphicsActive
        lastCanvas3dActive = canvas3dActive
    }

    private fun computeAutoRequiredKNodeReasons(): Map<KNodeExtensionModule, Set<String>> =
        GenericUiProjectConfig(
            projectName = "",
            packageName = "",
            projectRootPath = "",
            selectedBackends = getSelectedBackends(),
            selectedExtensions = getSelectedExtensions(),
            customExtensionPaths = getCustomExtensionPaths()
        ).autoRequiredKNodeExtensionReasons(catalog)

    private fun syncKNodePanels() {
        val kNodeTargets = getSelectedBackends()
            .map { it.toKNodeBackend() }
            .toCollection(LinkedHashSet())
        val prevUpdating = updatingCheckboxes
        updatingCheckboxes = true
        try {
            if (!syncingSuperTargets) {
                syncingSuperTargets = true
                try {
                    super.setSelectedTargets(kNodeTargets)
                } finally {
                    syncingSuperTargets = false
                }
            }
            knodeExtensionsPanel.setActiveTargets(kNodeTargets)
            knodeExtensionsPanel.setLockedRequiredExtensions(computeAutoRequiredKNodeReasons())
        } finally {
            updatingCheckboxes = prevUpdating
        }
    }

    private fun enableRequiredExtensionsFor(descriptor: GenericUiExtensionDescriptor) {
        updatingCheckboxes = true
        try {
            val resolved = catalog.resolveTransitive(
                setOf(descriptor.toSelection()),
                getSelectedBackends()
            )
            for (req in resolved) {
                checkboxForExtension(req.modulePath.ifBlank { req.extensionId })?.isSelected = true
            }
        } finally {
            updatingCheckboxes = false
        }
    }

    override fun selectedTargets(): Set<KNodeTargetBackend> =
        getSelectedBackends().map { it.toKNodeBackend() }.toCollection(LinkedHashSet())

    override fun setSelectedTargets(selection: Set<KNodeTargetBackend>) {
        if (syncingSuperTargets) {
            super.setSelectedTargets(selection)
            return
        }
        val mapped = LinkedHashSet<GenericUiTargetBackend>()
        for (backend in GenericUiTargetBackend.entries) {
            if (backend.toKNodeBackend() in selection) {
                mapped.add(backend)
            }
        }
        setSelectedBackends(mapped)
    }

    /** Returns optional user-toggled KNode extensions (excluding auto-required KNode extensions). */
    fun getSelectedExtraKNodeExtensions(): Set<KNodeExtensionModule> {
        val locked = computeAutoRequiredKNodeReasons().keys
        return knodeExtensionsPanel.selectedExtensions()
            .filterTo(LinkedHashSet()) { it !in locked }
    }

    /** Returns all KNode extensions automatically required by GenericUI core and selected extensions. */
    fun getAutoRequiredKNodeExtensions(): Set<KNodeExtensionModule> =
        KNodeExtensionModule.expandDependencies(computeAutoRequiredKNodeReasons().keys)

    /** Sets optional user-toggled KNode extensions while preserving locked auto-required KNode extensions. */
    fun setSelectedExtraKNodeExtensions(extensions: Set<KNodeExtensionModule>) {
        updatingCheckboxes = true
        try {
            knodeExtensionsPanel.setSelectedExtensions(extensions)
            syncKNodePanels()
        } finally {
            updatingCheckboxes = false
        }
        refreshDslPreview()
    }

    /** Returns the currently checked [GenericUiTargetBackend]s in canonical declaration order. */
    fun getSelectedBackends(): Set<GenericUiTargetBackend> =
        GenericUiTargetBackend.entries
            .filter { backendCheckboxes.getValue(it).isSelected }
            .toCollection(LinkedHashSet())

    /** Updates the target backend checkboxes to match [backends] and refreshes the DSL preview. */
    fun setSelectedBackends(backends: Set<GenericUiTargetBackend>) {
        updatingCheckboxes = true
        try {
            for ((backend, checkbox) in backendCheckboxes) {
                checkbox.isSelected = backend in backends
            }
            syncGraphicsAndSwingSubCheckboxes()
            syncKNodePanels()
        } finally {
            updatingCheckboxes = false
        }
        refreshDslPreview()
    }

    /** Checks or unchecks a single [backend] checkbox and refreshes the DSL preview. */
    fun setBackendSelected(backend: GenericUiTargetBackend, selected: Boolean) {
        updatingCheckboxes = true
        try {
            backendCheckboxes.getValue(backend).isSelected = selected
            syncGraphicsAndSwingSubCheckboxes()
            syncKNodePanels()
        } finally {
            updatingCheckboxes = false
        }
        refreshDslPreview()
    }

    /** Returns true if [backend]'s checkbox is currently checked. */
    fun isBackendSelected(backend: GenericUiTargetBackend): Boolean =
        backendCheckboxes.getValue(backend).isSelected

    /** Parses the comma/whitespace-separated custom module paths entered in [customExtensionsField]. */
    fun getCustomExtensionPaths(): Set<String> =
        customExtensionsField.text
            .split(',', '\n', ';')
            .map { ExtensionSelection.normalizeCustomModulePath(it) }
            .filter { it.isNotEmpty() }
            .toCollection(LinkedHashSet())

    /** Populates [customExtensionsField] with [paths] and refreshes gated controls & preview. */
    fun setCustomExtensionPaths(paths: Set<String>) {
        updatingCheckboxes = true
        try {
            customExtensionsField.text = paths
                .map { ExtensionSelection.normalizeCustomModulePath(it) }
                .filter { it.isNotEmpty() }
                .distinct()
                .joinToString(", ")
            syncGraphicsAndSwingSubCheckboxes()
            syncKNodePanels()
        } finally {
            updatingCheckboxes = false
        }
        refreshDslPreview()
    }

    /** Returns the checkbox associated with [idOrModulePath], or `null` if not in [catalog]. */
    fun checkboxForExtension(idOrModulePath: String): JCheckBox? {
        val desc = catalog.find(idOrModulePath) ?: return extensionCheckboxes[idOrModulePath.trim()]
        return extensionCheckboxes[desc.id]
    }

    /**
     * Returns the currently active [ExtensionSelection] entries (checked catalog checkboxes +
     * [customExtensionsField] entries, transitively resolved against [catalog]).
     */
    fun getSelectedExtensions(): Set<ExtensionSelection> {
        val direct = linkedSetOf<ExtensionSelection>()
        for (desc in catalog.all()) {
            if (extensionCheckboxes[desc.id]?.isSelected == true) {
                direct.add(desc.toSelection())
            }
        }
        for (customPath in getCustomExtensionPaths()) {
            val matched = catalog.find(customPath)
            if (matched != null) {
                direct.add(matched.toSelection())
            } else {
                direct.add(ExtensionSelection.custom(customPath))
            }
        }
        return catalog.resolveTransitive(direct, getSelectedBackends())
    }

    /** Updates the extension checkboxes and custom paths field to match [extensions] cleanly. */
    fun setSelectedExtensions(extensions: Set<ExtensionSelection>) {
        val resolved = catalog.resolveTransitive(extensions, getSelectedBackends())
        val customPaths = LinkedHashSet<String>()
        updatingCheckboxes = true
        try {
            for ((_, cb) in extensionCheckboxes) {
                cb.isSelected = false
            }
            for (sel in resolved) {
                val desc = catalog.descriptorFor(sel)
                if (desc != null) {
                    extensionCheckboxes[desc.id]?.isSelected = true
                } else if (sel.modulePath.isNotBlank()) {
                    customPaths.add(sel.modulePath.trim())
                }
            }
            customExtensionsField.text = customPaths.joinToString(", ")
            syncGraphicsAndSwingSubCheckboxes()
            syncKNodePanels()
        } finally {
            updatingCheckboxes = false
        }
        refreshDslPreview()
    }

    /**
     * Checks or unchecks an extension by [idOrModulePath]. When [selected] is true,
     * all required transitive catalog dependencies compatible with current backends are also enabled.
     */
    fun setExtensionSelected(idOrModulePath: String, selected: Boolean) {
        val desc = catalog.find(idOrModulePath)
        val currentBackends = getSelectedBackends()
        updatingCheckboxes = true
        try {
            if (desc != null) {
                val cb = extensionCheckboxes[desc.id]
                if (selected && !desc.supportsAnyBackend(currentBackends)) {
                    cb?.isSelected = false
                } else {
                    cb?.isSelected = selected
                    if (selected) {
                        val resolved = catalog.resolveTransitive(setOf(desc.toSelection()), currentBackends)
                        for (req in resolved) {
                            checkboxForExtension(req.modulePath.ifBlank { req.extensionId })?.isSelected = true
                        }
                    }
                }
            } else {
                val normalized = ExtensionSelection.normalizeCustomModulePath(idOrModulePath)
                if (normalized.isNotEmpty()) {
                    val existing = getCustomExtensionPaths().toMutableSet()
                    if (selected) existing.add(normalized) else existing.removeAll { it.equals(normalized, ignoreCase = true) }
                    customExtensionsField.text = existing.joinToString(", ")
                }
            }
            syncGraphicsAndSwingSubCheckboxes()
            syncKNodePanels()
        } finally {
            updatingCheckboxes = false
        }
        refreshDslPreview()
    }

    /** Returns true if the extension matching [idOrModulePath] is selected (via checkbox or custom path). */
    fun isExtensionSelected(idOrModulePath: String): Boolean {
        val desc = catalog.find(idOrModulePath)
        if (desc != null && extensionCheckboxes[desc.id]?.isSelected == true) {
            return true
        }
        val trimmed = idOrModulePath.trim()
        return getCustomExtensionPaths().any {
            it.equals(trimmed, ignoreCase = true) ||
                (desc != null && desc.matchesIdentifier(it))
        }
    }

    /** True when `:extensions:graphics:gpu` or `:extensions:graphics:canvas3d` is currently selected. */
    fun isGraphicsPipelineSelected(): Boolean =
        catalog.isGraphicsConfigActive(
            selected = getSelectedExtensions(),
            customPaths = getCustomExtensionPaths(),
            backends = getSelectedBackends()
        )

    /** True when Swing Canvas3D GL / Vulkan sub-options are permitted (`:extensions:graphics:gpu` or `:extensions:graphics:canvas3d` selected). */
    fun isCanvas3dOptionsSelected(): Boolean =
        catalog.isCanvas3dOptionsActive(
            selected = getSelectedExtensions(),
            customPaths = getCustomExtensionPaths(),
            backends = getSelectedBackends()
        )

    /** Preset action: checks all backends EXCEPT Swing (`windows`, `macos`, `gtk`, `kde`, `android`, `ios`, `ipados`, `web`). */
    fun selectAllExceptSwing() {
        setSelectedBackends(GenericUiTargetBackend.allExceptSwingSet())
    }

    /** Preset action: checks only the 4 native Desktop backends (`windows`, `macos`, `gtk`, `kde`). */
    fun selectDesktopExceptSwing() {
        setSelectedBackends(GenericUiTargetBackend.desktopExceptSwingSet())
    }

    /** Preset action: checks only the Mobile backends (`android`, `ios`, `ipados`). */
    fun selectMobileOnly() {
        setSelectedBackends(GenericUiTargetBackend.mobileSet())
    }

    /** Preset action: checks only the Apple backends (`macos`, `ios`, `ipados`). */
    fun selectAppleOnly() {
        setSelectedBackends(GenericUiTargetBackend.appleSet())
    }

    /** Preset action: checks all 9 target backends including Swing. */
    fun selectAllBackends() {
        setSelectedBackends(GenericUiTargetBackend.allSet())
    }

    /** Preset action: unchecks all target backend checkboxes. */
    fun clearAllBackends() {
        setSelectedBackends(emptySet())
    }

    /** Returns the selected window aspect ratio pair `(width, height)`, or `null` when unconstrained. */
    fun getSelectedWindowAspectRatio(): Pair<Int, Int>? {
        val raw = (windowAspectRatioComboBox.selectedItem as? String)?.trim() ?: return null
        val parts = raw.split(':')
        if (parts.size != 2) return null
        val w = parts[0].toIntOrNull() ?: return null
        val h = parts[1].toIntOrNull() ?: return null
        if (w <= 0 || h <= 0) return null
        return w to h
    }

    /** Sets the selected window aspect ratio preset (`null` for `"Unconstrained"`). */
    fun setSelectedWindowAspectRatio(width: Int?, height: Int?) {
        updatingCheckboxes = true
        try {
            applyAspectRatioSelection(width, height)
        } finally {
            updatingCheckboxes = false
        }
        refreshDslPreview()
    }

    private fun applyAspectRatioSelection(width: Int?, height: Int?) {
        if (width == null || height == null || width <= 0 || height <= 0) {
            windowAspectRatioComboBox.selectedItem = "Unconstrained"
            return
        }
        val label = "$width:$height"
        var found = false
        for (i in 0 until windowAspectRatioComboBox.itemCount) {
            if (windowAspectRatioComboBox.getItemAt(i) == label) {
                found = true
                break
            }
        }
        if (!found) {
            windowAspectRatioComboBox.addItem(label)
        }
        windowAspectRatioComboBox.selectedItem = label
    }

    /** Currently selected starter template object in [templateComboBox]. */
    var selectedTemplate: GenericUiStarterTemplate
        get() = (templateComboBox.selectedItem as? GenericUiStarterTemplate)
            ?: GenericUiProjectTemplateType.STANDARD_FRAGMENT.toStarterTemplate()
        set(value) {
            val model = templateComboBox.model
            for (i in 0 until model.size) {
                if (model.getElementAt(i).id.equals(value.id, ignoreCase = true)) {
                    templateComboBox.selectedIndex = i
                    return
                }
            }
            templateComboBox.addItem(value)
            templateComboBox.selectedItem = value
        }

    /** Currently selected starter template identifier in [templateComboBox]. */
    var selectedTemplateId: String
        get() = selectedTemplate.id
        set(value) {
            val found = catalog.findTemplateById(value)
                ?: GenericUiProjectTemplateType.fromId(value)?.toStarterTemplate()
            if (found != null) {
                selectedTemplate = found
            }
        }

    /** Returns the current live preview of the `genericui { ... }` Gradle DSL block. */
    fun getDslPreviewText(): String = dslPreviewArea.text

    /** Recomputes and updates [dslPreviewArea] based on current checkbox states. */
    fun refreshDslPreview() {
        val snapshotConfig = toProjectConfig(
            projectName = "PreviewApp",
            packageName = "com.example.preview",
            projectRootPath = "."
        )
        dslPreviewArea.text = scriptGenerator.generateGenericUiDslBlock(snapshotConfig, catalog)
    }

    /** Builds a [GenericUiProjectConfig] from the current UI state and supplied project metadata. */
    fun toProjectConfig(
        projectName: String,
        packageName: String,
        projectRootPath: String,
        genericUiLibPath: String = GenericUiExtensionCatalog.defaultGenericUiLibPath(),
        knodeLibPath: String = GenericUiExtensionCatalog.defaultKNodeLibPath()
    ): GenericUiProjectConfig {
        val aspectRatio = getSelectedWindowAspectRatio()
        val selectedExts = getSelectedExtensions()
        val customPaths = getCustomExtensionPaths()
        val graphicsActive = isGraphicsPipelineSelected()
        val canvas3dActive = isCanvas3dOptionsSelected()
        val swingChecked = isBackendSelected(GenericUiTargetBackend.SWING)

        val retainedConfiguredBlocks = configuredExtensionBlocks.filterKeys { key ->
            val desc = catalog.find(key)
            selectedExts.any { sel ->
                sel.matchesIdOrPath(key) ||
                    (desc != null && desc.matchesIdentifier(sel.modulePath.ifBlank { sel.extensionId }))
            }
        }

        val currentTemplate = selectedTemplate
        return GenericUiProjectConfig(
            projectName = projectName,
            packageName = packageName,
            projectRootPath = projectRootPath,
            genericUiLibPath = genericUiLibPath,
            knodeLibPath = knodeLibPath,
            selectedBackends = getSelectedBackends(),
            selectedExtensions = selectedExts,
            customExtensionPaths = customPaths,
            configuredExtensionBlocks = retainedConfiguredBlocks,
            preservedExtensionStatements = preservedExtensionStatements,
            selectedExtraKNodeExtensions = getSelectedExtraKNodeExtensions(),
            templateId = currentTemplate.id,
            starterTemplate = currentTemplate,
            compileSass = compileSassCheckbox.isSelected,
            swingUseLwjglGL = canvas3dActive && swingChecked && swingLwjglGlCheckbox.isSelected,
            swingUseVulkan = canvas3dActive && swingChecked && swingVulkanCheckbox.isSelected,
            bundleAngleOnWindows = graphicsActive && bundleAngleCheckbox.isSelected,
            bundleMoltenVkOnApple = graphicsActive && bundleMoltenVkCheckbox.isSelected,
            bundleShaderc = graphicsActive && bundleShadercCheckbox.isSelected,
            themeMode = preservedThemeMode,
            globalStyleSheet = preservedGlobalStyleSheet,
            enableTesting = enableTestingCheckbox.isSelected,
            windowAlwaysOnTop = windowAlwaysOnTopCheckbox.isSelected,
            windowAspectRatioWidth = aspectRatio?.first,
            windowAspectRatioHeight = aspectRatio?.second,
            appleIcon = appleIconField.text.trim(),
            macIcon = macIconField.text.trim(),
            iosIcon = iosIconField.text.trim(),
            ipadosIcon = ipadosIconField.text.trim()
        )
    }

    /** Populates all checkboxes and controls in this panel from an existing [GenericUiProjectConfig]. */
    fun applyProjectConfig(config: GenericUiProjectConfig) {
        updatingCheckboxes = true
        try {
            preservedExtensionStatements = config.preservedExtensionStatements
            configuredExtensionBlocks = config.configuredExtensionBlocks
            preservedThemeMode = config.themeMode
            preservedGlobalStyleSheet = config.globalStyleSheet

            for ((backend, checkbox) in backendCheckboxes) {
                checkbox.isSelected = backend in config.selectedBackends
            }

            val resolvedExts = config.resolvedExtensions(catalog)
            for ((_, cb) in extensionCheckboxes) {
                cb.isSelected = false
            }
            val customOnlyPaths = LinkedHashSet<String>()
            for (sel in resolvedExts) {
                val desc = catalog.descriptorFor(sel)
                if (desc != null) {
                    extensionCheckboxes[desc.id]?.isSelected = true
                } else if (sel.modulePath.isNotBlank()) {
                    customOnlyPaths.add(sel.modulePath.trim())
                }
            }
            for (rawCustom in config.customExtensionPaths) {
                val norm = ExtensionSelection.normalizeCustomModulePath(rawCustom)
                if (norm.isNotEmpty() && catalog.find(norm) == null) {
                    customOnlyPaths.add(norm)
                }
            }
            customExtensionsField.text = customOnlyPaths.joinToString(", ")

            val graphicsActive = isGraphicsPipelineSelected()
            val canvas3dActive = isCanvas3dOptionsSelected()
            val swingChecked = GenericUiTargetBackend.SWING in config.selectedBackends
            lastGraphicsActive = graphicsActive
            lastCanvas3dActive = canvas3dActive

            bundleAngleCheckbox.isEnabled = graphicsActive
            bundleAngleCheckbox.isSelected = graphicsActive && config.bundleAngleOnWindows
            bundleMoltenVkCheckbox.isEnabled = graphicsActive
            bundleMoltenVkCheckbox.isSelected = graphicsActive && config.bundleMoltenVkOnApple
            bundleShadercCheckbox.isEnabled = graphicsActive
            bundleShadercCheckbox.isSelected = graphicsActive && config.bundleShaderc

            swingLwjglGlCheckbox.isEnabled = canvas3dActive && swingChecked
            swingLwjglGlCheckbox.isSelected = canvas3dActive && config.swingUseLwjglGL
            swingVulkanCheckbox.isEnabled = canvas3dActive && swingChecked
            swingVulkanCheckbox.isSelected = canvas3dActive && config.swingUseVulkan

            knodeExtensionsPanel.setSelectedExtensions(config.selectedExtraKNodeExtensions)
            syncKNodePanels()

            val resolvedTemplate = config.resolveTemplate(catalog)
            selectedTemplate = resolvedTemplate
            compileSassCheckbox.isSelected = config.compileSass
            enableTestingCheckbox.isSelected = config.enableTesting
            windowAlwaysOnTopCheckbox.isSelected = config.windowAlwaysOnTop
            applyAspectRatioSelection(config.windowAspectRatioWidth, config.windowAspectRatioHeight)
            appleIconField.text = config.appleIcon
            macIconField.text = config.macIcon
            iosIconField.text = config.iosIcon
            ipadosIconField.text = config.ipadosIcon
        } finally {
            updatingCheckboxes = false
        }
        refreshDslPreview()
    }
}
