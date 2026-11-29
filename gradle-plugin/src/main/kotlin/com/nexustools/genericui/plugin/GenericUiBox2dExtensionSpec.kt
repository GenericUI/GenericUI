package com.nexustools.genericui.plugin

/**
 * Configuration block (`genericui { extensions { box2d { ... } } }`) for `:extensions:physics:box2d`.
 *
 * Defaults [enableVulkan] to `true` so 2D rigid-body physics worlds accelerate across hardware
 * Vulkan compute pipelines when available, with automatic software fallback.
 */
open class GenericUiBox2dExtensionSpec {

    /**
     * Enables the `:extensions:physics:box2d` extension.
     */
    var enabled: Boolean = true

    /**
     * Enables hardware Vulkan compute acceleration for [World2D] solvers (default `true`).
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
        const val OPTION_ENABLED: String = "box2d.enabled"
        const val OPTION_ENABLE_VULKAN: String = "box2d.enableVulkan"
        const val OPTION_PREFER_GPU_PROCESS: String = "box2d.preferGpuProcess"
    }
}
