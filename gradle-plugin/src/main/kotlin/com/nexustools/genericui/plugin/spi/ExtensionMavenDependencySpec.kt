package com.nexustools.genericui.plugin.spi

import com.nexustools.genericui.plugin.GenericUiVariantScope

/**
 * Maven dependency contributed for a specific [GenericUiVariantScope] by a
 * [GenericUiExtensionContributor].
 */
data class ExtensionMavenDependencySpec(
    val scope: GenericUiVariantScope,
    val group: String,
    val artifact: String,
    val version: String,
    val configurationName: String? = null,
    val classifier: String? = null
)
