package com.nexustools.genericui.plugin.packaging.config

import org.gradle.api.Action
import java.io.Serializable

/**
 * macOS `.dmg` disk image layout and visual background configuration
 * (`genericui { packaging { mac { dmg { ... } } } }`).
 */
open class MacDmgConfig : Serializable {
    /** Mounted HFS+ volume name (null defaults to `"${appName} ${version}"`). */
    var volumeName: String? = null

    /** Finder window width in points. */
    var windowWidth: Int = 600

    /** Finder window height in points. */
    var windowHeight: Int = 400

    /** Finder icon size in points. */
    var iconSize: Int = 80

    /** Finder icon grid spacing in points. */
    var gridSpacing: Int = 100

    /** Finder icon label text size in points. */
    var textSize: Int = 13

    /** X coordinate of `<AppName>.app` in the Finder window. */
    var appIconX: Int = 160

    /** Y coordinate of `<AppName>.app` in the Finder window. */
    var appIconY: Int = 200

    /** X coordinate of the `Applications` symlink in the Finder window. */
    var applicationsX: Int = 440

    /** Y coordinate of the `Applications` symlink in the Finder window. */
    var applicationsY: Int = 200

    /** Optional custom PNG/SVG background image path overriding the default rendered splash. */
    var backgroundImage: String? = null

    /** Default rendered visual background styling. */
    val background: MacDmgBackgroundConfig = MacDmgBackgroundConfig()

    fun background(action: Action<MacDmgBackgroundConfig>) {
        action.execute(background)
    }

    fun background(configure: MacDmgBackgroundConfig.() -> Unit) {
        background.configure()
    }
}
