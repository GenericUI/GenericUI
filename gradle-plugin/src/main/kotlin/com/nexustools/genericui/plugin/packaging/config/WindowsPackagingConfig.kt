package com.nexustools.genericui.plugin.packaging.config

import org.gradle.api.Action
import java.io.Serializable

/**
 * Windows release packaging configuration (`genericui { packaging { windows { ... } } }`).
 */
open class WindowsPackagingConfig : Serializable {
    /** Enabled Windows output formats (`"msi"`, `"zip"`, `"win-msi"`, `"win-zip"`). */
    var formats: List<String> = listOf("msi", "zip")

    /** Target Windows architectures (`"x64"`, `"arm64"`, `"x32"`). Empty = auto-detect from enabled KMP targets. */
    var archs: List<String> = listOf("x64", "arm64")

    /** Whether to patch Windows PE `.exe` icon (`RT_ICON`/`RT_GROUP_ICON`) and `VS_VERSIONINFO`. */
    var patchPeResources: Boolean = true

    /** Optional `.ico` or `.png`/`.svg` icon path override for Windows packages. */
    var icon: String? = null

    /** Detailed MSI configuration. */
    val msi: WindowsMsiConfig = WindowsMsiConfig()

    fun msi(action: Action<WindowsMsiConfig>) {
        action.execute(msi)
    }

    fun msi(configure: WindowsMsiConfig.() -> Unit) {
        msi.configure()
    }
}
