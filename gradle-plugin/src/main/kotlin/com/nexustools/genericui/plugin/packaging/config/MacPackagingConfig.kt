package com.nexustools.genericui.plugin.packaging.config

import org.gradle.api.Action
import java.io.Serializable

/**
 * macOS release packaging configuration (`genericui { packaging { mac { ... } } }`).
 */
open class MacPackagingConfig : Serializable {
    /** Enabled macOS output formats (`"dmg"`, `"mac-dmg"`). */
    var formats: List<String> = listOf("dmg")

    /** Target macOS architectures (`"arm64"`, `"x64"`). */
    var archs: List<String> = listOf("arm64")

    /** Optional `.icns`/`.png`/`.svg` icon path override for macOS packages. */
    var icon: String? = null

    /** Detailed DMG configuration. */
    val dmg: MacDmgConfig = MacDmgConfig()

    fun dmg(action: Action<MacDmgConfig>) {
        action.execute(dmg)
    }

    fun dmg(configure: MacDmgConfig.() -> Unit) {
        dmg.configure()
    }

    fun background(action: Action<MacDmgBackgroundConfig>) {
        dmg.background(action)
    }

    fun background(configure: MacDmgBackgroundConfig.() -> Unit) {
        dmg.background(configure)
    }
}
