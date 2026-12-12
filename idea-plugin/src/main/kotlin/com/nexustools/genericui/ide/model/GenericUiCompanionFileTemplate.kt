package com.nexustools.genericui.ide.model

/**
 * Descriptor-provided companion starter file template (such as background worker or schema model
 * files) generated alongside `MainFragment.kt` when its parent extension is enabled.
 *
 * Supports `{{projectName}}`, `{{packageName}}`, `{{packagePath}}`, `{{appName}}`,
 * `{{baseName}}`, and `{{themeMode}}` template placeholders.
 */
data class GenericUiCompanionFileTemplate(
    val relativePathTemplate: String,
    val description: String = "",
    val contentTemplate: String,
    val dslContentTemplate: String? = null
)
