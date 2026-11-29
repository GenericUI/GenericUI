package com.nexustools.genericui.plugin.packaging.config

import org.gradle.api.Action
import java.io.Serializable

/**
 * Top-level release packaging configuration (`genericui { packaging { ... } }`).
 */
open class GenericUiPackagingConfig : Serializable {
    /** Whether release packaging task registration is enabled. */
    var enabled: Boolean = true

    /** Output directory path relative to project root (or absolute) for emitted installers and manifests. */
    var outputDir: String = "build/release"

    /** Whether to emit `SHA256SUMS.txt` and `release-manifest.json` alongside artifacts. */
    var writeChecksums: Boolean = true

    /** Whether to register `packageDevelopment*` tasks alongside `package*` production tasks. */
    var includeDevelopmentTasks: Boolean = true

    /** Windows packaging options. */
    val windows: WindowsPackagingConfig = WindowsPackagingConfig()

    /** macOS packaging options. */
    val mac: MacPackagingConfig = MacPackagingConfig()

    /** Linux packaging options. */
    val linux: LinuxPackagingConfig = LinuxPackagingConfig()

    /** Optional post-package signing hook configuration. */
    val signing: ReleaseSigningConfig = ReleaseSigningConfig()

    fun windows(action: Action<WindowsPackagingConfig>) {
        action.execute(windows)
    }

    fun windows(configure: WindowsPackagingConfig.() -> Unit) {
        windows.configure()
    }

    fun mac(action: Action<MacPackagingConfig>) {
        action.execute(mac)
    }

    fun mac(configure: MacPackagingConfig.() -> Unit) {
        mac.configure()
    }

    fun macos(action: Action<MacPackagingConfig>) {
        mac(action)
    }

    fun macos(configure: MacPackagingConfig.() -> Unit) {
        mac(configure)
    }

    fun linux(action: Action<LinuxPackagingConfig>) {
        action.execute(linux)
    }

    fun linux(configure: LinuxPackagingConfig.() -> Unit) {
        linux.configure()
    }

    fun signing(action: Action<ReleaseSigningConfig>) {
        action.execute(signing)
    }

    fun signing(configure: ReleaseSigningConfig.() -> Unit) {
        signing.configure()
    }
}
