package com.nexustools.genericui.plugin

/**
 * Configuration block for `:extensions:graphics:gpuprocess` (`genericui { extensions { gpuProcess { ... } } }`).
 *
 * Controls out-of-process GPU execution preferences, fallback policy (`Vulkan -> ANGLE -> SwiftShader -> CPU`),
 * Swing subprocess mode, watchdog supervision, and GPU telemetry reporting.
 */
open class GenericUiGpuProcessExtensionSpec {

    var enabled: Boolean = false
    var preferHardwareVulkan: Boolean = true
    var allowAngleFallback: Boolean = true
    var allowSoftwareFallback: Boolean = true
    var swingSubprocessMode: Boolean = true
    var maxCrashRestarts: Int = 3
    var watchdogTimeoutMs: Long = 5_000L
    var enableGpuTelemetry: Boolean = true

    fun toOptionsMap(): Map<String, String> = linkedMapOf(
        OPTION_ENABLED to enabled.toString(),
        OPTION_PREFER_HARDWARE_VULKAN to preferHardwareVulkan.toString(),
        OPTION_ALLOW_ANGLE_FALLBACK to allowAngleFallback.toString(),
        OPTION_ALLOW_SOFTWARE_FALLBACK to allowSoftwareFallback.toString(),
        OPTION_SWING_SUBPROCESS_MODE to swingSubprocessMode.toString(),
        OPTION_MAX_CRASH_RESTARTS to maxCrashRestarts.toString(),
        OPTION_WATCHDOG_TIMEOUT_MS to watchdogTimeoutMs.toString(),
        OPTION_ENABLE_GPU_TELEMETRY to enableGpuTelemetry.toString()
    )

    companion object {
        const val OPTION_ENABLED: String = "gpuProcess.enabled"
        const val OPTION_PREFER_HARDWARE_VULKAN: String = "gpuProcess.preferHardwareVulkan"
        const val OPTION_ALLOW_ANGLE_FALLBACK: String = "gpuProcess.allowAngleFallback"
        const val OPTION_ALLOW_SOFTWARE_FALLBACK: String = "gpuProcess.allowSoftwareFallback"
        const val OPTION_SWING_SUBPROCESS_MODE: String = "gpuProcess.swingSubprocessMode"
        const val OPTION_MAX_CRASH_RESTARTS: String = "gpuProcess.maxCrashRestarts"
        const val OPTION_WATCHDOG_TIMEOUT_MS: String = "gpuProcess.watchdogTimeoutMs"
        const val OPTION_ENABLE_GPU_TELEMETRY: String = "gpuProcess.enableGpuTelemetry"
    }
}
