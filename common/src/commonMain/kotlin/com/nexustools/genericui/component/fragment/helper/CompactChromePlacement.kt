package com.nexustools.genericui.component.fragment.helper

/**
 * Placement of the compact chrome bar when [TabbedChromeMode.HYBRID] is in its collapsed state.
 */
enum class CompactChromePlacement {
    /** Uses the platform idiom: [BOTTOM] on iOS/iPadOS and [TOP] on Android/Desktop/Web. */
    PLATFORM_DEFAULT,

    /** Docked compact header bar placed above the stage container. */
    TOP,

    /** Floating compact chrome bar placed below the stage container. */
    BOTTOM
}
