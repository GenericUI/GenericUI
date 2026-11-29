package com.nexustools.genericui.curses.core

import com.nexustools.genericui.core.NativeImpl
import com.nexustools.genericui.curses.terminal.CursesColorQuantizer
import com.nexustools.genericui.enums.bootstrap.FontWeight
import com.nexustools.genericui.enums.css.CssFontStyle
import com.nexustools.genericui.enums.css.CssTextDecoration
import com.nexustools.genericui.event.KeyEvent
import com.nexustools.genericui.event.PointerEvent
import com.nexustools.genericui.event.WheelEvent
import com.nexustools.genericui.geometry.Rect
import com.nexustools.genericui.style.bootstrap.ComponentBootstrap
import com.nexustools.genericui.style.css.ComponentStyle
import com.nexustools.genericui.style.css.ComputedStyle
import com.nexustools.genericui.style.transition.CssTransitionSpec

/**
 * Shared base [NativeImpl] implementation for all terminal/curses leaf and container widgets.
 */
open class CursesBaseNativeImpl<out W : CursesWidgetHandle>(
    override val nativeWidget: W,
    override val componentClassPrefix: String = nativeWidget.classPrefix,
    protected val onTriggerRelayout: () -> Unit = {}
) : NativeImpl<W> {

    private var batchDepth: Int = 0
    private var pendingRelayoutInBatch: Boolean = false
    private var disposed: Boolean = false

    override val isDisposed: Boolean
        get() = disposed

    protected fun requestRelayoutIfNeeded() {
        if (disposed) return
        if (batchDepth > 0) {
            pendingRelayoutInBatch = true
        } else {
            nativeWidget.invalidate()
            onTriggerRelayout()
        }
    }

    override fun setClass(className: String) {
        nativeWidget.classes.clear()
        className.split(Regex("\\s+")).filter { it.isNotEmpty() }.forEach(nativeWidget.classes::add)
        requestRelayoutIfNeeded()
    }

    override fun getClass(): String = nativeWidget.classes.joinToString(" ")

    override fun getClasses(): Set<String> = nativeWidget.classes.toSet()

    override fun addClass(className: String) {
        val added = className.split(Regex("\\s+"))
            .filter { it.isNotEmpty() }
            .fold(false) { acc, token -> nativeWidget.classes.add(token) || acc }
        if (added) requestRelayoutIfNeeded()
    }

    override fun removeClass(className: String) {
        val removed = className.split(Regex("\\s+"))
            .filter { it.isNotEmpty() }
            .fold(false) { acc, token -> nativeWidget.classes.remove(token) || acc }
        if (removed) requestRelayoutIfNeeded()
    }

    override fun hasClass(className: String): Boolean = className in nativeWidget.classes

    override fun setVisible(visible: Boolean) {
        if (nativeWidget.isVisible != visible) {
            nativeWidget.isVisible = visible
            requestRelayoutIfNeeded()
        }
    }

    override fun isVisible(): Boolean = nativeWidget.isVisible

    override fun setEnabled(enabled: Boolean) {
        if (nativeWidget.isEnabled != enabled) {
            nativeWidget.isEnabled = enabled
            nativeWidget.invalidate()
        }
    }

    override fun isEnabled(): Boolean = nativeWidget.isEnabled

    override fun setTooltipText(tooltip: String?) {
        nativeWidget.tooltipText = tooltip
    }

    override fun getTooltipText(): String? = nativeWidget.tooltipText

    override fun setAttribute(name: String, value: String?) {
        if (value == null) {
            nativeWidget.attributes.remove(name)
        } else {
            nativeWidget.attributes[name] = value
        }
        when (name) {
            "id" -> nativeWidget.id = value
            "tabindex" -> nativeWidget.tabIndex = value?.toIntOrNull() ?: 0
            "focusable" -> nativeWidget.isFocusable = value?.toBooleanStrictOrNull() ?: nativeWidget.isFocusable
        }
        requestRelayoutIfNeeded()
    }

    override fun getBounds(): Rect = nativeWidget.boundsPx

    override fun applyComputedStyle(style: ComputedStyle) {
        nativeWidget.computedStyle = style
        style.textColor?.takeIf { it.a > 0 }?.let { c ->
            nativeWidget.fgColorRgb = CursesColorQuantizer.rgb(c.r, c.g, c.b)
        }
        style.backgroundColor?.takeIf { it.a > 0 }?.let { c ->
            nativeWidget.bgColorRgb = CursesColorQuantizer.rgb(c.r, c.g, c.b)
        }
        style.borderColor?.takeIf { it.a > 0 }?.let { c ->
            nativeWidget.borderColorRgb = CursesColorQuantizer.rgb(c.r, c.g, c.b)
        }
        style.accentColor?.takeIf { it.a > 0 }?.let { c ->
            nativeWidget.accentColorRgb = CursesColorQuantizer.rgb(c.r, c.g, c.b)
        }
        style.focusRingColor?.takeIf { it.a > 0 }?.let { c ->
            nativeWidget.focusRingColorRgb = CursesColorQuantizer.rgb(c.r, c.g, c.b)
        }
        nativeWidget.fontBold = style.fontWeight == FontWeight.BOLD ||
            (style.fontWeightNumeric != null && style.fontWeightNumeric!! >= 600)
        nativeWidget.fontItalic = style.fontStyle == CssFontStyle.ITALIC || style.fontStyle == CssFontStyle.OBLIQUE
        nativeWidget.textUnderline = style.textDecoration == CssTextDecoration.UNDERLINE
        style.zIndex?.let { nativeWidget.zIndex = it }
        requestRelayoutIfNeeded()
    }

    override fun applyComponentStyle(style: ComponentStyle) {
        nativeWidget.componentStyle = style
        requestRelayoutIfNeeded()
    }

    override fun applyComponentBootstrap(bootstrap: ComponentBootstrap) {
        nativeWidget.componentBootstrap = bootstrap
        requestRelayoutIfNeeded()
    }

    override fun beginBatchAttach() {
        batchDepth += 1
    }

    override fun endBatchAttach() {
        if (batchDepth > 0) {
            batchDepth -= 1
            if (batchDepth == 0 && pendingRelayoutInBatch) {
                pendingRelayoutInBatch = false
                nativeWidget.invalidate()
                onTriggerRelayout()
            }
        }
    }

    override fun setHoveredState(hovered: Boolean) {
        if (nativeWidget.isHovered != hovered) {
            nativeWidget.isHovered = hovered
            nativeWidget.invalidate()
        }
    }

    override fun isHoveredState(): Boolean = nativeWidget.isHovered

    override fun setFocusedState(focused: Boolean) {
        if (nativeWidget.isFocused != focused) {
            nativeWidget.isFocused = focused
            nativeWidget.invalidate()
        }
    }

    override fun isFocusedState(): Boolean = nativeWidget.isFocused

    override fun setFocusable(focusable: Boolean) {
        nativeWidget.isFocusable = focusable
    }

    override fun isFocusable(): Boolean = nativeWidget.isFocusable

    override fun setActivePressedState(active: Boolean) {
        if (nativeWidget.isActivePressed != active) {
            nativeWidget.isActivePressed = active
            nativeWidget.invalidate()
        }
    }

    override fun isActivePressedState(): Boolean = nativeWidget.isActivePressed

    override fun supportsNativeTransitions(): Boolean = false

    override fun configureNativeTransitions(specs: List<CssTransitionSpec>) {}

    override fun runNativeTransition(
        property: String,
        fromValue: String?,
        toValue: String,
        spec: CssTransitionSpec,
        onComplete: () -> Unit
    ): Boolean = false

    override fun setOnBeforeTargetFramePresent(listener: ((frameSwapCount: Long, timestampMs: Double?) -> Unit)?) {
        nativeWidget.onBeforeTargetFramePresent = listener
    }

    override fun setOnClick(listener: (() -> Unit)?) {
        nativeWidget.onClick = listener
    }

    override fun setOnDoubleClick(listener: (() -> Unit)?) {
        nativeWidget.onDoubleClick = listener
    }

    override fun setOnContextMenu(listener: ((PointerEvent) -> Unit)?) {
        nativeWidget.onContextMenu = listener
    }

    override fun setOnPointerDown(listener: ((PointerEvent) -> Unit)?) {
        nativeWidget.onPointerDown = listener
    }

    override fun setOnPointerMove(listener: ((PointerEvent) -> Unit)?) {
        nativeWidget.onPointerMove = listener
    }

    override fun setOnPointerUp(listener: ((PointerEvent) -> Unit)?) {
        nativeWidget.onPointerUp = listener
    }

    override fun setOnPointerEnter(listener: ((PointerEvent) -> Unit)?) {
        nativeWidget.onPointerEnter = listener
    }

    override fun setOnPointerLeave(listener: ((PointerEvent) -> Unit)?) {
        nativeWidget.onPointerLeave = listener
    }

    override fun setOnWheel(listener: ((WheelEvent) -> Unit)?) {
        nativeWidget.onWheel = listener
    }

    override fun setOnKeyDown(listener: ((KeyEvent) -> Unit)?) {
        nativeWidget.onKeyDown = listener
    }

    override fun setOnKeyUp(listener: ((KeyEvent) -> Unit)?) {
        nativeWidget.onKeyUp = listener
    }

    override fun dispose() {
        if (disposed) return
        disposed = true
        nativeWidget.clearChildren()
        nativeWidget.parent?.removeChild(nativeWidget)
    }
}
