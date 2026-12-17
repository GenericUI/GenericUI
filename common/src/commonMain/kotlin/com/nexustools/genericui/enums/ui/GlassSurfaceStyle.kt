package com.nexustools.genericui.enums.ui

/**
 * Native glass / translucency material style applied to chrome surfaces on supporting
 * platforms (such as Apple 26+ Liquid Glass via `NSGlassEffectView` / `UIGlassEffect`).
 */
enum class GlassSurfaceStyle {
    /** Standard opaque or CSS-styled surface with no native glass material. */
    NONE,

    /** Standard adaptive Liquid Glass material for floating toolbars and chrome bars. */
    REGULAR,

    /** Lighter, high-transparency glass material for overlays over rich media. */
    CLEAR,

    /** Subtle low-contrast frosted glass treatment for docked headers and strips. */
    SUBTLE
}
