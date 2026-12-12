package com.nexustools.genericui.core

/**
 * Contract for surfaces or scrollable viewports that report usable viewport dimensions and
 * notify listeners when the viewport size changes.
 */
interface ViewportSurfaceProvider {
    val viewportWidth: Int
    val viewportHeight: Int
    val viewportExcludesScrollbars: Boolean
    fun addViewportSizeListener(listener: (Int, Int) -> Unit): Disposable
}
