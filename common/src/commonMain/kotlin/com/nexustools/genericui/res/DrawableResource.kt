package com.nexustools.genericui.res

import com.nexustools.genericui.resources.ResourceID

/**
 * Lightweight compiled drawable resource metadata registered in [com.nexustools.genericui.resources.ResourceTable].
 *
 * Asset payloads are packaged natively per backend (`:web` static assets, Windows `RT_RCDATA`,
 * Swing JAR, Android `res/`/`assets/`, Apple `NSBundle`/`Assets.xcassets`/Mach-O `__TEXT,__const`,
 * Linux ELF `.rodata`) and never compiled into Kotlin source as base64 or inline SVG strings.
 */
data class DrawableResource(
    val resId: ResourceID,
    val format: String = "svg",
    val viewBoxWidth: Float = 24f,
    val viewBoxHeight: Float = 24f
)
