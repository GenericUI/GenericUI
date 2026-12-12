package com.nexustools.genericui.curses.surface

import com.nexustools.genericui.curses.core.CursesSurfaceRenderHooks
import com.nexustools.genericui.curses.core.CursesWidgetHandle
import com.nexustools.genericui.system.surface.SystemSurfaceHandleDescriptor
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
        CursesSurfaceRenderHooks.renderInteractiveSurface = { buffer, x, y, w, h, spec, onPostSurfaceRender ->
            CursesPixelSurfaceRenderer.renderSpec(
                buffer = buffer,
                x = x,
                y = y,
                w = w,
                h = h,
                spec = spec,
                mode = activeMode,
                onPostSurfaceRender = onPostSurfaceRender
            )
        }
        if (!installed) {
            installed = true
            SystemSurfaceWidgetHooks.createInteractiveSurfaceHandle = { role ->
                SystemSurfaceHandleDescriptor(
                    handle = CursesWidgetHandle(role.ifBlank { "interactive-surface" }).apply {
                        isFocusable = true
                    },
                    apiName = "ANSI/VT Cell Raster (${activeMode.name})"
                )
            }
        }
    }
}
