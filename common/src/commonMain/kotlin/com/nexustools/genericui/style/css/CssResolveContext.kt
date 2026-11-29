package com.nexustools.genericui.style.css

/**
 * Strongly-typed unit resolution context carrying percentage reference basis, font metrics,
 * viewport dimensions, and OS DPI / font scaling factors for resolving [CssLength] values.
 */
data class CssResolveContext(
    val referenceBasisPx: Float? = null,
    val rootFontSizePx: Float = 16f,
    val parentFontSizePx: Float = 16f,
    val viewportWidthPx: Float = 0f,
    val viewportHeightPx: Float = 0f,
    val densityScale: Float = 1f,
    val fontScale: Float = 1f,
    val chAdvancePx: Float = 8f,
    val exHeightPx: Float = 8f
)
