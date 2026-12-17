package com.nexustools.genericui.curses.core

import com.nexustools.genericui.curses.terminal.CursesInputEvent
import com.nexustools.genericui.curses.terminal.CursesScreenBuffer
import com.nexustools.genericui.enums.bootstrap.OverflowBehavior
import com.nexustools.genericui.geometry.EdgeInsets
import com.nexustools.genericui.geometry.Rect
import com.nexustools.genericui.geometry.Size
import com.nexustools.genericui.style.bootstrap.ComponentBootstrap
import com.nexustools.genericui.style.css.ComponentStyle
import com.nexustools.genericui.style.css.ComputedStyle
import com.nexustools.genericui.system.surface.SystemInteractiveSurfaceSpec

/**
 * Retained terminal UI widget handle backing every [CursesBaseNativeImpl] component and container.
 * Stores cell-grid geometry, styling metadata, interactive surface descriptors, focus state,
 * event callbacks, and custom paint/measure lambdas used by [CursesLayoutController] and [CursesLauncher].
 */
open class CursesWidgetHandle(
    val tag: String,
    val classPrefix: String = ""
) {
    var id: String? = null
    val classes: MutableSet<String> = linkedSetOf()
    val attributes: MutableMap<String, String> = linkedMapOf()
    val runtimeAttributes: MutableMap<String, Any?> = linkedMapOf()

    var computedStyle: ComputedStyle? = null
    var componentStyle: ComponentStyle? = null
    var componentBootstrap: ComponentBootstrap? = null

    var fgColorRgb: Int = -1
    var bgColorRgb: Int = -1
    var borderColorRgb: Int = -1
    var accentColorRgb: Int = -1
    var focusRingColorRgb: Int = -1
    var fontBold: Boolean = false
    var fontItalic: Boolean = false
    var textUnderline: Boolean = false

    var explicitWidthPx: Int? = null
    var explicitHeightPx: Int? = null
    var padding: EdgeInsets = EdgeInsets.ZERO
    var margin: EdgeInsets = EdgeInsets.ZERO

    var cellX: Int = 0
    var cellY: Int = 0
    var cellW: Int = 0
    var cellH: Int = 0
    var boundsPx: Rect = Rect.ZERO

    var overflowX: OverflowBehavior = OverflowBehavior.VISIBLE
    var overflowY: OverflowBehavior = OverflowBehavior.VISIBLE
    var scrollX: Int = 0
    var scrollY: Int = 0
    var scrollWidth: Int = 0
    var scrollHeight: Int = 0

    var isVisible: Boolean = true
    var clipToBoundsOnPaint: Boolean = true
    var isEnabled: Boolean = true
    var isFocusable: Boolean = false
    var isEditableTextInput: Boolean = false
    var isFocused: Boolean = false
    var isHovered: Boolean = false
    var isActivePressed: Boolean = false
    var tabIndex: Int = 0
    var zIndex: Int = 0

    var tooltipText: String? = null
    var textContent: String = ""
    var titleText: String = ""

    var parent: CursesWidgetHandle? = null
        internal set
    val children: MutableList<CursesWidgetHandle> = mutableListOf()

    var onMeasurePreferredSize: ((availCols: Int, availRows: Int) -> Size)? = null
    var onPaint: ((buffer: CursesScreenBuffer, x: Int, y: Int, w: Int, h: Int, focused: Boolean) -> Unit)? = null
    var onKeyEvent: ((event: CursesInputEvent.Key) -> Boolean)? = null
    var onMouseEvent: ((event: CursesInputEvent.Mouse, localX: Int, localY: Int) -> Boolean)? = null
    var onPasteEvent: ((event: CursesInputEvent.Paste) -> Boolean)? = null
    var onInvalidate: (() -> Unit)? = null

    var onClick: (() -> Unit)? = null
    var onDoubleClick: (() -> Unit)? = null
    var onContextMenu: ((com.nexustools.genericui.event.PointerEvent) -> Unit)? = null
    var onPointerDown: ((com.nexustools.genericui.event.PointerEvent) -> Unit)? = null
    var onPointerMove: ((com.nexustools.genericui.event.PointerEvent) -> Unit)? = null
    var onPointerUp: ((com.nexustools.genericui.event.PointerEvent) -> Unit)? = null
    var onPointerEnter: ((com.nexustools.genericui.event.PointerEvent) -> Unit)? = null
    var onPointerLeave: ((com.nexustools.genericui.event.PointerEvent) -> Unit)? = null
    var onWheel: ((com.nexustools.genericui.event.WheelEvent) -> Unit)? = null
    var onKeyDown: ((com.nexustools.genericui.event.KeyEvent) -> Unit)? = null
    var onKeyUp: ((com.nexustools.genericui.event.KeyEvent) -> Unit)? = null
    var onShortcutKeyDown: ((com.nexustools.genericui.event.KeyEvent) -> Boolean)? = null
    var onFocusChanged: ((Boolean) -> Unit)? = null
    var onScroll: ((scrollX: Int, scrollY: Int) -> Unit)? = null
    var onBeforeTargetFramePresent: ((frameSwapCount: Long, timestampMs: Double?) -> Unit)? = null
    var onPostSurfaceRender: ((buffer: CursesScreenBuffer, bounds: Rect) -> Unit)? = null

    fun addChild(child: CursesWidgetHandle, index: Int = -1) {
        if (child === this) return
        child.parent?.removeChild(child)
        child.parent = this
        if (index in 0..children.size) {
            children.add(index, child)
        } else {
            children.add(child)
        }
        invalidate()
    }

    fun removeChild(child: CursesWidgetHandle) {
        if (children.remove(child)) {
            if (child.parent === this) {
                child.parent = null
            }
            invalidate()
        }
    }

    fun clearChildren() {
        if (children.isEmpty()) return
        for (child in children) {
            if (child.parent === this) {
                child.parent = null
            }
        }
        children.clear()
        invalidate()
    }

    fun invalidate() {
        onInvalidate?.invoke()
    }

    fun containsCell(cx: Int, cy: Int): Boolean =
        isVisible && cellW > 0 && cellH > 0 &&
            cx >= cellX && cx < (cellX + cellW) &&
            cy >= cellY && cy < (cellY + cellH)

    fun hitTest(cx: Int, cy: Int): CursesWidgetHandle? {
        if (!containsCell(cx, cy)) return null
        val ordered = children.sortedBy { it.zIndex }
        for (i in ordered.lastIndex downTo 0) {
            val hit = ordered[i].hitTest(cx, cy)
            if (hit != null) return hit
        }
        return this
    }

    fun paintTree(buffer: CursesScreenBuffer) {
        if (!isVisible || cellW <= 0 || cellH <= 0) return

        val spec = runtimeAttributes["systemInteractiveSurfaceSpec"] as? SystemInteractiveSurfaceSpec
        if (spec != null) {
            val swap = spec.swapCount()
            onBeforeTargetFramePresent?.invoke(swap, null)
            spec.dispatchBeforePresentFrame(swap, null)
        }

        val pushedClip = clipToBoundsOnPaint
        if (pushedClip) {
            buffer.pushClip(cellX, cellY, cellW, cellH)
        }
        try {
            if (spec != null) {
                val renderer = CursesSurfaceRenderHooks.renderInteractiveSurface
                val handled = renderer?.invoke(
                    buffer,
                    cellX,
                    cellY,
                    cellW,
                    cellH,
                    spec,
                    onPostSurfaceRender
                ) == true
                if (!handled) {
                    paintSelfOrDefault(buffer)
                }
            } else {
                paintSelfOrDefault(buffer)
            }

            if (children.isNotEmpty()) {
                val sortedChildren = children.sortedBy { it.zIndex }
                for (child in sortedChildren) {
                    child.paintTree(buffer)
                }
            }
        } finally {
            if (pushedClip) {
                buffer.popClip()
            }
        }
    }

    private fun paintSelfOrDefault(buffer: CursesScreenBuffer) {
        val customPaint = onPaint
        if (customPaint != null) {
            customPaint(buffer, cellX, cellY, cellW, cellH, isFocused)
            return
        }
        if (bgColorRgb >= 0) {
            buffer.fillRect(cellX, cellY, cellW, cellH, char = " ", fg = fgColorRgb, bg = bgColorRgb)
        }
    }
}
