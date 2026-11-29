package com.nexustools.genericui.curses.surface

import com.nexustools.genericui.curses.core.CursesSurfaceRenderHooks
import com.nexustools.genericui.curses.core.CursesWidgetHandle
import com.nexustools.genericui.system.surface.SystemSurfaceWidgetHooks

/**
 * Installs [CursesPixelSurfaceRenderer] into [CursesSurfaceRenderHooks.renderInteractiveSurface]
 * and registers interactive surface widget handle creation with [SystemSurfaceWidgetHooks].
 */
object CursesPixelSurfaceInstaller {
    var activeMode: CursesPixelSurfaceMode = CursesPixelSurfaceMode.SEXTANT
        private set

    private var installed: Boolean = false

    fun ensureInstalled(mode: CursesPixelSurfaceMode = CursesPixelSurfaceMode.SEXTANT) {
        activeMode = mode
        CursesSurfaceRenderHooks.ensureInstalled = { ensureInstalled(activeMode) }
        CursesSurfaceRenderHooks.renderInteractiveSurface = { buffer, x, y, w, h, spec, captionText ->
            CursesPixelSurfaceRenderer.renderSpec(
                buffer = buffer,
                x = x,
                y = y,
                w = w,
                h = h,
                spec = spec,
                captionText = captionText,
                mode = activeMode
            )
        }
        if (!installed) {
            installed = true
            SystemSurfaceWidgetHooks.createInteractiveSurfaceHandle = { role ->
                CursesWidgetHandle(role.ifBlank { "interactive-surface" }).apply {
                    isFocusable = true
                }
            }
        }
    }
}
