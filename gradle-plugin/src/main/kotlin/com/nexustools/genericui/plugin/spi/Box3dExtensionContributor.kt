package com.nexustools.genericui.plugin.spi

import com.nexustools.genericui.plugin.GenericUiBox3dExtensionSpec
import com.nexustools.genericui.plugin.GenericUiVariantScope

/**
 * Built-in SPI contributor for `:extensions:physics:box3d` emitting runtime Vulkan compute
 * configuration properties into `GenericUiExtensionRegistry`.
 */
object Box3dExtensionContributor : GenericUiExtensionContributor {

    const val BOX3D_MODULE_PATH: String = ":extensions:physics:box3d"
    const val OPTION_ENABLE_VULKAN: String = GenericUiBox3dExtensionSpec.OPTION_ENABLE_VULKAN
    const val OPTION_PREFER_GPU_PROCESS: String = GenericUiBox3dExtensionSpec.OPTION_PREFER_GPU_PROCESS

    override val extensionModulePath: String = BOX3D_MODULE_PATH

    override val dslModulePath: String? = null

    override fun providerInstallerCalls(
        backendScope: GenericUiVariantScope,
        context: ExtensionBuildContext
    ): List<String> {
        val active = context.enabledExtensionModulePaths + context.customExtensionModulePaths
        if (BOX3D_MODULE_PATH !in active) return emptyList()

        val enableVulkan = context.extensionOptions[OPTION_ENABLE_VULKAN]
            ?.toBooleanStrictOrNull()
            ?: true
        val preferGpuProcess = context.extensionOptions[OPTION_PREFER_GPU_PROCESS]
            ?.toBooleanStrictOrNull()
            ?: false

        val registryFqn = "com.nexustools.genericui.core.GenericUiExtensionRegistry"
        return listOf(
            "$registryFqn.setExtensionProperty(\"$OPTION_ENABLE_VULKAN\", $enableVulkan)",
            "$registryFqn.setExtensionProperty(\"$OPTION_PREFER_GPU_PROCESS\", $preferGpuProcess)"
        )
    }
}
