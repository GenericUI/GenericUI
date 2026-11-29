package com.nexustools.genericui.plugin

import com.nexustools.knode.gradle.KNodeTestingConfig

/**
 * Configuration block (`genericui { testing { ... } }`) for GenericUI's **`knode:jest`** and
 * cross-platform visual UI testing integration, extending [KNodeTestingConfig].
 */
open class GenericUiTestingConfig : KNodeTestingConfig() {

    /**
     * When `true` (default), automatically wires `com.nexustools.knode.jest:core`, `:tests`, and
     * the matching platform test configuration into the project's test source sets.
     */
    override var enabled: Boolean = true

    /**
     * When `true` (default), running `windowsVisualTest` on `:desktop` / Windows launches the real
     * Win32 native window on screen so developers can watch the automated UI tests execute live.
     */
    var visualOnWindows: Boolean = true

    /**
     * Delay in milliseconds pumped between visual UI interactions on Windows.
     */
    var visualStepDelayMs: Long = 24L

    /**
     * Optional custom entry-point function or binary task name for `windowsVisualTest`.
     */
    var windowsVisualTestTaskName: String = "mingwX64Test"

    /**
     * Maximum duration in seconds allowed for any Gradle test task (`jvmTest`, `jsTest`, `jsNodeTest`,
     * `jsBrowserTest`, `wasmJsTest`, `mingwX64Test`, `kjestTest`, etc.) before it times out.
     */
    override var testTimeoutSeconds: Long = 120L

    /**
     * Maximum duration in milliseconds allowed for an individual test case in `knode:jest`.
     */
    override var perTestTimeoutMs: Long = 15_000L
}
