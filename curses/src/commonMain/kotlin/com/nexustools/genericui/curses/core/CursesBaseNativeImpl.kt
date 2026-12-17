package com.nexustools.genericui.curses.core

import com.nexustools.genericui.core.NativeImpl
import com.nexustools.genericui.curses.terminal.CursesColorQuantizer
import com.nexustools.genericui.enums.bootstrap.BootstrapType
import com.nexustools.genericui.enums.bootstrap.FontWeight
import com.nexustools.genericui.enums.css.CssFontStyle
import com.nexustools.genericui.enums.css.CssTextDecoration
import com.nexustools.genericui.event.KeyEvent
import com.nexustools.genericui.event.PointerEvent
import com.nexustools.genericui.event.WheelEvent
import com.nexustools.genericui.geometry.Rect
import com.nexustools.genericui.nativeimpl.action.ButtonNativeImpl
import com.nexustools.genericui.nativeimpl.typography.MarkdownViewNativeImpl
import com.nexustools.genericui.nativeimpl.typography.TextNativeImpl
import com.nexustools.genericui.style.bootstrap.ComponentBootstrap
import com.nexustools.genericui.style.css.ComponentStyle
import com.nexustools.genericui.style.css.ComputedStyle
import com.nexustools.genericui.style.policy.AestheticStylePolicy
import com.nexustools.genericui.style.transition.CssTransitionSpec
import com.nexustools.genericui.system.style.SemanticSurfacePaintSpec
import com.nexustools.genericui.system.style.SemanticSurfaceStyleResolver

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
            "data-style-engine" -> nativeWidget.computedStyle?.let { applyComputedStyle(it) }
        }
        requestRelayoutIfNeeded()
    }

    open fun isHostedInCustomStyleEngine(): Boolean {
        var cur: CursesWidgetHandle? = nativeWidget
        while (cur != null) {
            when (cur.attributes["data-style-engine"]?.trim()?.lowercase()) {
                "custom" -> return true
                "native" -> return false
            }
            cur = cur.parent
        }
        return false
    }

    open fun allowsAestheticStyleSkinning(): Boolean {
        if (isHostedInCustomStyleEngine()) return true
        val tagName = nativeWidget.attributes["tagName"] ?: nativeWidget.tag
        return AestheticStylePolicy.isExplicitlyStyledTagOrPrefix(tagName, componentClassPrefix)
    }

    open fun allowsBootstrapSemanticColors(): Boolean {
        if (isHostedInCustomStyleEngine()) return true
        if (this is ButtonNativeImpl<*>) return true
        val tagName = nativeWidget.attributes["tagName"] ?: nativeWidget.tag
        return AestheticStylePolicy.isStandardButtonTagOrPrefix(tagName, componentClassPrefix) ||
            AestheticStylePolicy.isBootstrapSpecificNonControlTagOrPrefix(tagName, componentClassPrefix)
    }

    open fun allowsTypographyStyleOverrides(): Boolean {
        if (allowsAestheticStyleSkinning()) return true
        val tagName = (nativeWidget.attributes["tagName"] ?: nativeWidget.tag)
            .trim()
            .lowercase()
            .removePrefix("genericui:")
        val prefixTokens = componentClassPrefix
            .trim()
            .lowercase()
            .split(Regex("\\s+"))
            .filter { it.isNotEmpty() }
        val role = nativeWidget.attributes["componentRole"]?.trim()?.lowercase()
        if (role == "badge" || tagName == "badge" || "badge" in prefixTokens || "badge" in nativeWidget.classes) {
            return false
        }
        return this is TextNativeImpl<*> ||
            this is MarkdownViewNativeImpl<*> ||
            tagName in TYPOGRAPHY_TAGS ||
            prefixTokens.any { it in TYPOGRAPHY_TAGS }
    }

    internal fun effectiveSemanticBootstrapType(): BootstrapType? {
        if (!allowsBootstrapSemanticColors()) return null
        val bootstrap = nativeWidget.componentBootstrap ?: return null
        return bootstrap.backgroundType?.takeIf { it.isSemantic }
            ?: bootstrap.type?.takeIf { it.isSemantic }
    }

    internal fun resolveSemanticSurface(darkMode: Boolean = true): SemanticSurfacePaintSpec? {
        if (!allowsBootstrapSemanticColors()) return null
        val tagName = nativeWidget.attributes["tagName"] ?: nativeWidget.tag
        val classTokens = buildSet {
            addAll(nativeWidget.classes)
            componentClassPrefix.split(Regex("\\s+")).filter { it.isNotEmpty() }.forEach(::add)
        }
        val snapshot = nativeWidget.componentBootstrap?.toStyleSnapshot(componentClassPrefix)
        return SemanticSurfaceStyleResolver.resolveForTagAndClasses(
            tagName = tagName,
            classTokens = classTokens,
            snapshot = snapshot,
            darkTheme = darkMode
        )
    }

    override fun getBounds(): Rect = nativeWidget.boundsPx

    override fun applyComputedStyle(style: ComputedStyle) {
        nativeWidget.computedStyle = style
        if (allowsTypographyStyleOverrides()) {
            val fg = style.textColor?.takeIf { it.a > 0 }
            nativeWidget.fgColorRgb = if (fg != null) CursesColorQuantizer.rgb(fg.r, fg.g, fg.b) else -1
            nativeWidget.fontBold = style.fontWeight == FontWeight.BOLD ||
                (style.fontWeightNumeric != null && style.fontWeightNumeric!! >= 600)
            nativeWidget.fontItalic = style.fontStyle == CssFontStyle.ITALIC || style.fontStyle == CssFontStyle.OBLIQUE
            nativeWidget.textUnderline = style.textDecoration == CssTextDecoration.UNDERLINE
        } else {
            nativeWidget.fgColorRgb = -1
            nativeWidget.fontBold = false
            nativeWidget.fontItalic = false
            nativeWidget.textUnderline = false
        }
        if (allowsAestheticStyleSkinning()) {
            val bg = style.backgroundColor?.takeIf { it.a > 0 }
            val border = style.borderColor?.takeIf { it.a > 0 }
            val accent = style.accentColor?.takeIf { it.a > 0 }
            val focus = style.focusRingColor?.takeIf { it.a > 0 }
            nativeWidget.bgColorRgb = if (bg != null) CursesColorQuantizer.rgb(bg.r, bg.g, bg.b) else -1
            nativeWidget.borderColorRgb = if (border != null) CursesColorQuantizer.rgb(border.r, border.g, border.b) else -1
            nativeWidget.accentColorRgb = if (accent != null) CursesColorQuantizer.rgb(accent.r, accent.g, accent.b) else -1
            nativeWidget.focusRingColorRgb = if (focus != null) CursesColorQuantizer.rgb(focus.r, focus.g, focus.b) else -1
        } else {
            nativeWidget.bgColorRgb = -1
            nativeWidget.borderColorRgb = -1
            nativeWidget.accentColorRgb = -1
            nativeWidget.focusRingColorRgb = -1
        }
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

    private companion object {
        private val TYPOGRAPHY_TAGS = setOf(
            "p",
            "span",
            "label",
            "text",
            "heading",
            "h1",
            "h2",
            "h3",
            "h4",
            "h5",
            "h6",
            "strong",
            "b",
            "em",
            "i",
            "small",
            "code",
            "pre",
            "codeblock",
            "blockquote",
            "a",
            "markdown",
            "markdownview"
        )
    }
}
