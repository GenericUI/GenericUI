package com.nexustools.genericui.ide.model

/**
 * Descriptor-provided starter code/comment snippet injected into generated `MainFragment.kt`
 * files when its parent extension is enabled.
 */
data class GenericUiStarterSnippet(
    val id: String = "",
    val templateIds: Set<String> = setOf("*"),
    val imports: List<String> = emptyList(),
    val dslImports: List<String> = emptyList(),
    val onCreateLines: List<String> = emptyList(),
    val dslOnCreateLines: List<String> = emptyList(),
    val replacesCoreStyling: Boolean = false
) {
    /** Returns true when this snippet applies to the given [templateId]. */
    fun appliesToTemplate(templateId: String): Boolean {
        if (templateIds.isEmpty() || "*" in templateIds) return true
        return templateIds.any { it.equals(templateId.trim(), ignoreCase = true) }
    }
}
