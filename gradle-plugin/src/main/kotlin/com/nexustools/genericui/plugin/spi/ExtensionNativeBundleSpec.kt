package com.nexustools.genericui.plugin.spi

import com.nexustools.genericui.plugin.GenericUiVariantScope

/**
 * Generic descriptor for a native library/binary staging bundle contributed by a
 * [GenericUiExtensionContributor] (e.g. ANGLE, Vulkan/MoltenVK, LibVLC, DaemonGui co-bundle).
 */
data class ExtensionNativeBundleSpec(
    val id: String,
    val taskName: String,
    val kind: String,
    val outputRelativeDir: String,
    val stageSubdir: String = id,
    val description: String = "",
    val targetScopes: List<GenericUiVariantScope> = emptyList(),
    val windowsLibraries: List<String> = emptyList(),
    val appleLibraries: List<String> = emptyList(),
    val linuxLibraries: List<String> = emptyList(),
    val macosIcdRelativePath: String? = null,
    val copyIntoMacosResourcesSubpath: String? = null
)
