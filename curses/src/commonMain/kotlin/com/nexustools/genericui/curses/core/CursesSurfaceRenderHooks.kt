package com.nexustools.genericui.curses.core

import com.nexustools.genericui.curses.terminal.CursesScreenBuffer
import com.nexustools.genericui.geometry.Rect
import com.nexustools.genericui.system.surface.SystemInteractiveSurfaceSpec

/**
 * Render hook allowing `:curses` surface renderers (`Canvas2D`, `Canvas3D`, `Media`, `Svg`, `WebView`)
 * to rasterize live RGBA/BGRA pixel buffers onto [CursesScreenBuffer] cells cleanly via half-block
 * (`▀`/`▄`) or Braille dithering without circular package coupling.
 */
object CursesSurfaceRenderHooks {
    var renderInteractiveSurface: ((
        buffer: CursesScreenBuffer,
        x: Int,
        y: Int,
        w: Int,
        h: Int,
        spec: SystemInteractiveSurfaceSpec,
        onPostSurfaceRender: ((buffer: CursesScreenBuffer, bounds: Rect) -> Unit)?
    ) -> Boolean)? = null

    var ensureInstalled: (() -> Unit)? = null
}
