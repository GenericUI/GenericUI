package com.nexustools.genericui.ide.model

/**
 * Starter project template metadata contributed either by core IDE templates or dynamically by
 * extension descriptors (`META-INF/genericui/extensions/<id>.json`).
 */
data class GenericUiStarterTemplate(
    val id: String,
    val displayName: String,
    val description: String = "",
    val defaultExtensions: Set<ExtensionSelection> = emptySet(),
    val fragmentTitleSuffix: String = "",
    val docLines: List<String> = emptyList(),
    val imports: List<String> = emptyList(),
    val dslImports: List<String> = emptyList(),
    val classProperties: List<String> = emptyList(),
    val onCreateLines: List<String> = emptyList(),
    val dslOnCreateLines: List<String> = emptyList(),
    val contributorExtensionId: String? = null
) {
    override fun toString(): String = displayName
}
