package com.nexustools.genericui.core

import com.nexustools.genericui.enums.ui.GlassSurfaceStyle
import com.nexustools.genericui.event.KeyEvent
import com.nexustools.genericui.event.PointerEvent
import com.nexustools.genericui.event.WheelEvent
import com.nexustools.genericui.geometry.Rect
import com.nexustools.genericui.style.bootstrap.ComponentBootstrap
import com.nexustools.genericui.style.css.ComponentStyle
import com.nexustools.genericui.style.css.ComputedStyle
import com.nexustools.genericui.style.transition.CssTransitionSpec

/**
 * Root Native Implementation interface (`NativeImpl<W>`) for all UI components.
 *
 * Consolidated around three canonical styling channels:
 * - [applyComponentBootstrap] for Bootstrap utility enum state,
 * - [applyComponentStyle] for inline strongly-typed [ComponentStyle] overrides, and
 * - [applyComputedStyle] for cascaded stylesheet + inline [ComputedStyle] resolution,
 * alongside CSS class management, geometry readout, state flags, transitions, and event listeners.
 */
interface NativeImpl<out W> : Disposable {
    val nativeWidget: W
    val componentClassPrefix: String

    // String-based CSS Class API (exclusively user-added custom classes)
    fun setClass(className: String)
    fun getClass(): String
    fun getClasses(): Set<String> =
        getClass().split(Regex("\\s+")).filter { it.isNotEmpty() }.toSet()
    fun addClass(className: String)
    fun removeClass(className: String)
    fun hasClass(className: String): Boolean

    // Geometry, Visibility, State & Custom CSS
    fun setVisible(visible: Boolean)
    fun isVisible(): Boolean

    fun setEnabled(enabled: Boolean)
    fun isEnabled(): Boolean

    fun setTooltipText(tooltip: String?)
    fun getTooltipText(): String?

    fun setAttribute(name: String, value: String?) {}

    fun getBounds(): Rect

    fun applyComputedStyle(style: ComputedStyle)
    fun applyComponentStyle(style: ComponentStyle) {}
    fun applyComponentBootstrap(bootstrap: ComponentBootstrap) {}
    fun setGlassSurfaceAppearance(
        style: GlassSurfaceStyle,
        cornerRadiusPx: Float? = null,
        isFloatingChrome: Boolean = false
    ) {}
    fun onThemeChanged() {}
    fun beginBatchAttach() {}
    fun endBatchAttach() {}

    fun setHoveredState(hovered: Boolean) {}
    fun isHoveredState(): Boolean = false

    fun setFocusedState(focused: Boolean) {}
    fun isFocusedState(): Boolean = false

    fun setFocusable(focusable: Boolean) {}
    fun isFocusable(): Boolean = true

    fun setActivePressedState(active: Boolean) {}
    fun isActivePressedState(): Boolean = false

    // Native CSS Transition Processing (overridden by backends with native compositor animation)
    fun supportsNativeTransitions(): Boolean = false
    fun configureNativeTransitions(specs: List<CssTransitionSpec>) {}
    fun runNativeTransition(
        property: String,
        fromValue: String?,
        toValue: String,
        spec: CssTransitionSpec,
        onComplete: () -> Unit
    ): Boolean = false

    fun scheduleDelayed(delayMs: Int, action: () -> Unit): Boolean = false

    fun setOnBeforeTargetFramePresent(listener: ((frameSwapCount: Long, timestampMs: Double?) -> Unit)?) {}

    fun setOnLayoutSizeChanged(listener: ((widthDp: Int, heightDp: Int) -> Unit)?) {}

    // Event Listeners
    fun setBubblesClickEvents(bubbles: Boolean) {}
    fun setOnClick(listener: (() -> Unit)?)
    fun setOnDoubleClick(listener: (() -> Unit)?)
    fun setOnContextMenu(listener: ((PointerEvent) -> Unit)?)
    fun setOnPointerDown(listener: ((PointerEvent) -> Unit)?)
    fun setOnPointerMove(listener: ((PointerEvent) -> Unit)?)
    fun setOnPointerUp(listener: ((PointerEvent) -> Unit)?)
    fun setOnPointerEnter(listener: ((PointerEvent) -> Unit)?) {}
    fun setOnPointerLeave(listener: ((PointerEvent) -> Unit)?) {}
    fun setOnWheel(listener: ((WheelEvent) -> Unit)?)
    fun setOnKeyDown(listener: ((KeyEvent) -> Unit)?)
    fun setOnKeyUp(listener: ((KeyEvent) -> Unit)?)
}
