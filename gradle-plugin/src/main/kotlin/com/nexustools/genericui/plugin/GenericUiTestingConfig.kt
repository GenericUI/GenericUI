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
     * Step delay (ms) between scripted visual UI interactions on Windows.
     */
    var visualStepDelayMs: Long = 24L

    /**
     * When `true` (or `-PvisualWebTests=true` / `-PvisualOnWindows=true`), shows live Swing WebView
     * frames during `jestElectricRunnerWeb*` execution instead of headless execution.
     */
    var visualWebTests: Boolean = false

    /**
     * Canonical KMP test sourceSet tree name used by GenericUI (`"jestElectricRunner"`).
     */
    override var sourceSetTreeName: String = "jestElectricRunner"

    /**
     * When `true` (opt-in D4 dual-tree mode), enables raw `jest*` tasks and the `commonJest` /
     * `jest` sourceSet tree alongside GenericUI's canonical `jestElectricRunner*` matrix.
     */
    open var enableRawJestTasks: Boolean = false
        set(value) {
            field = value
            suppressRawJestTasks = !value
        }

    init {
        suppressRawJestTasks = true
    }

    /**
     * Maximum duration in seconds allowed for any `jestElectricRunner*` task before it times out.
     */
    override var testTimeoutSeconds: Long = 120L

    /**
     * Maximum duration in milliseconds allowed for an individual test case in `knode:jest`.
     */
    override var perTestTimeoutMs: Long = 15_000L
}
