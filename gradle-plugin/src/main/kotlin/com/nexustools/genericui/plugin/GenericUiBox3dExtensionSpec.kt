package com.nexustools.genericui.plugin

/**
 * Configuration block (`genericui { extensions { box3d { ... } } }`) for `:extensions:physics:box3d`.
 *
 * Defaults [enableVulkan] to `true` so 3D rigid-body physics worlds accelerate across hardware
 * Vulkan compute pipelines when available, with automatic software fallback.
 */
open class GenericUiBox3dExtensionSpec {

    /**
     * Enables the `:extensions:physics:box3d` extension.
     */
    var enabled: Boolean = true

    /**
     * Enables hardware Vulkan compute acceleration for [World3D] solvers (default `true`).
     */
    var enableVulkan: Boolean = true

    /**
     * Requests GPU-side physics stepping in a dedicated GPU/render process when supported.
     */
    var preferGpuProcess: Boolean = false

    fun toOptionsMap(): Map<String, String> = linkedMapOf(
        OPTION_ENABLED to enabled.toString(),
        OPTION_ENABLE_VULKAN to enableVulkan.toString(),
        OPTION_PREFER_GPU_PROCESS to preferGpuProcess.toString()
    )

    companion object {
        const val OPTION_ENABLED: String = "box3d.enabled"
        const val OPTION_ENABLE_VULKAN: String = "box3d.enableVulkan"
        const val OPTION_PREFER_GPU_PROCESS: String = "box3d.preferGpuProcess"
    }
}
