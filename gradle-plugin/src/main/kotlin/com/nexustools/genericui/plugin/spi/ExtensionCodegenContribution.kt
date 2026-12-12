package com.nexustools.genericui.plugin.spi

/**
 * Generic source-code generation contribution (schema descriptors, message codecs, etc.) declared by
 * a [GenericUiExtensionContributor].
 */
data class ExtensionCodegenContribution(
    val id: String,
    val taskName: String,
    val kind: String,
    val outputRelativeDir: String,
    val description: String = "",
    val targetSourceSets: List<String> = listOf("commonMain"),
    val registrarPackageOptionKey: String? = null,
    val annotationNames: List<String> = emptyList()
)
