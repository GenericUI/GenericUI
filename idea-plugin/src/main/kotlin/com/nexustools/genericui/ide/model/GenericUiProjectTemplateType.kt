package com.nexustools.genericui.ide.model

/**
 * Core starter project template types built into the GenericUI IDE plugin.
 *
 * Extension-specific templates (such as 2D/3D game stages or specialized extension workspaces)
 * are discovered dynamically from `META-INF/genericui/extensions/<id>.json` via [GenericUiExtensionCatalog].
 */
enum class GenericUiProjectTemplateType(
    val id: String,
    val displayName: String,
    val description: String
) {
    STANDARD_FRAGMENT(
        id = "standard_fragment",
        displayName = "Standard Fragment Application",
        description = "Multiplatform application with a responsive Fragment, MenuBar, ToolBar, and Bootstrap/SASS styling."
    ),
    WIZARD_PAGE_SYSTEM(
        id = "wizard_page_system",
        displayName = "CenteredMenuPageFragment & ValidatedStepPageFragment (Multi-Step Wizard)",
        description = "Multi-page application with a centered launch menu and a step-by-step validated wizard flow."
    );

    /** Converts this core enum entry into a [GenericUiStarterTemplate] descriptor model. */
    fun toStarterTemplate(): GenericUiStarterTemplate = when (this) {
        STANDARD_FRAGMENT -> GenericUiStarterTemplate(
            id = id,
            displayName = displayName,
            description = description,
            defaultExtensions = emptySet(),
            fragmentTitleSuffix = "",
            docLines = listOf(
                "Primary application fragment for {{projectName}}.",
                "Built on GenericUI's Fragment & Bootstrap/CSS/SASS styling system."
            ),
            onCreateLines = listOf(
                "// Initialize GenericUI Fragment hierarchy, MenuBar, ToolBar, and responsive widgets"
            )
        )
        WIZARD_PAGE_SYSTEM -> GenericUiStarterTemplate(
            id = id,
            displayName = displayName,
            description = description,
            defaultExtensions = emptySet(),
            fragmentTitleSuffix = " - Multi-Step Wizard",
            docLines = listOf(
                "Multi-step CenteredMenuPageFragment & ValidatedStepPageFragment workflow for {{projectName}}."
            ),
            onCreateLines = listOf(
                "// Configure CenteredMenuPageFragment and ValidatedStepPageFragment navigation stack"
            )
        )
    }

    override fun toString(): String = displayName

    companion object {
        /** Looks up a core template by [id] (case-insensitive). */
        fun fromId(id: String): GenericUiProjectTemplateType? {
            val trimmed = id.trim()
            return entries.firstOrNull { it.id.equals(trimmed, ignoreCase = true) }
        }
    }
}
