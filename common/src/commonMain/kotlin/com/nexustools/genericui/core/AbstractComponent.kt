package com.nexustools.genericui.core

import com.nexustools.genericui.component.composite.Composite
import com.nexustools.genericui.component.shell.ContextMenu
import com.nexustools.genericui.enums.bootstrap.*
import com.nexustools.genericui.enums.system.BackendTarget
import com.nexustools.genericui.enums.ui.GlassSurfaceStyle
import com.nexustools.genericui.enums.ui.ThemeMode
import com.nexustools.genericui.enums.window.DisplayCutoutMode
import com.nexustools.genericui.event.InputFocusManager
import com.nexustools.genericui.event.KeyEvent
import com.nexustools.genericui.event.KeyShortcutRegistry
import com.nexustools.genericui.event.PointerDragManager
import com.nexustools.genericui.event.PointerDragSession
import com.nexustools.genericui.event.PointerEvent
import com.nexustools.genericui.event.PopupMouseCaptureManager
import com.nexustools.genericui.event.WheelEvent
import com.nexustools.genericui.geometry.Rect
import com.nexustools.genericui.style.bootstrap.ComponentBootstrap
import com.nexustools.genericui.style.css.ComponentStyle
import com.nexustools.genericui.style.css.ComputedStyle
import com.nexustools.genericui.style.css.CssProperty
import com.nexustools.genericui.style.css.CssRule
import com.nexustools.genericui.style.css.CssStyleSheet
import com.nexustools.genericui.style.css.PrecompiledStyleSheet
import com.nexustools.genericui.style.mapper.BootstrapClassMapper
import com.nexustools.genericui.style.mapper.BootstrapStyleSnapshot
import com.nexustools.genericui.style.policy.StyleEngineMode
import com.nexustools.genericui.style.transition.CssTransitionController
import com.nexustools.genericui.threading.GenericUiThreading
import com.nexustools.genericui.threading.PlatformReentrantLock
import com.nexustools.genericui.threading.withLock
import com.nexustools.genericui.window.WindowChromeRole
import kotlin.concurrent.Volatile

/**
 * Base class for all GenericUI components (`AbstractComponent`).
 *
 * Implements **Deferred Upward `NativeImpl` Resolution**:
 * - [nativeImpl] is `null` when a component is constructed in Kotlin.
 * - Properties, Bootstrap Enums, CSS classes, and listeners are stored in lightweight Kotlin state on the component.
 * - [nativeImpl] is resolved upwards through [parent] (`resolveActiveFactory()`) **only** when the component
 *   is connected to a visible on-screen `Window` / `Application` AND [isVisible] is `true`.
 */
abstract class AbstractComponent(
    val componentClassPrefix: String = "",
    htmlTag: String = "genericui:component"
) : Disposable {

    private val initialHtmlTag: String = htmlTag.trim().ifEmpty { "genericui:component" }
    internal var lastAppliedStyleSheet: CssStyleSheet? = null
    internal var scopedStyleSheet: CssStyleSheet? = null
    private var cachedScopedMergeBaseSheet: CssStyleSheet? = null
    private var cachedScopedMergeLocalSheet: CssStyleSheet? = null
    private var cachedScopedMergeResult: CssStyleSheet? = null
    internal var lastStyleSheetViewportWidthPx: Int = 1280
    private var lastStyleSheetMediaBucket: Int = Int.MIN_VALUE
    private var lastStyleSheetDarkTheme: Boolean? = null
    private var lastStyleSheetBackendTarget: BackendTarget? = null
    private var cachedSheetBaseStyle: ComputedStyle? = null
    var cachedSheetHasMediaRules: Boolean = true
    var cachedSelectorClasses: LinkedHashSet<String>? = null
    private var suppressComponentStyleCallback: Boolean = false

    internal fun invalidateCachedSheetBaseStyle() {
        cachedSheetBaseStyle = null
        cachedSheetHasMediaRules = true
        cachedSelectorClasses = null
        invalidateDescendantSheetBaseStyles(
            wholeSubtree = true,
            clearSelectorClasses = true,
            targetClasses = emptySet(),
            targetIds = emptySet(),
            targetTags = emptySet()
        )
    }

    internal fun hasCachedSheetBaseStyle(): Boolean = cachedSheetBaseStyle != null

    internal fun collectSelectorClassSnapshot(): Set<String> {
        cachedSelectorClasses?.let { return it }
        val classes = LinkedHashSet<String>()
        classes.addAll(styleSnapshot.customClasses)
        componentBootstrapState?.let {
            classes.addAll(it.toEnumClassSet(componentClassPrefix))
        }
        if (componentClassPrefix.isNotBlank()) {
            for (prefixTok in splitClassTokens(componentClassPrefix)) {
                classes.add(prefixTok)
            }
        }
        cachedSelectorClasses = classes
        return classes
    }

    private fun matchesInvalidationTargets(
        targetClasses: Set<String>,
        targetIds: Set<String>,
        targetTags: Set<String>,
        isDark: Boolean = false
    ): Boolean {
        if (targetIds.isNotEmpty() && id != null && id in targetIds) return true
        val normalizedTag = if (targetTags.isNotEmpty() || (isDark && "bs-theme-dark" in targetClasses)) {
            CssRule.normalizeSelectorTag(htmlTag.ifEmpty { "genericui:component" })
        } else {
            ""
        }
        if (targetTags.isNotEmpty() && normalizedTag in targetTags) return true
        if (targetClasses.isNotEmpty()) {
            if (isDark && "bs-theme-dark" in targetClasses && normalizedTag == "genericui:app") {
                return true
            }
            val allClasses = collectSelectorClassSnapshot()
            for (tc in targetClasses) {
                if (tc in allClasses) return true
            }
        }
        return false
    }

    private fun invalidateDescendantSheetBaseStyles(
        wholeSubtree: Boolean,
        clearSelectorClasses: Boolean,
        targetClasses: Set<String>,
        targetIds: Set<String>,
        targetTags: Set<String>
    ) {
        if (this is AbstractContainer) {
            var i = 0
            while (i < children.size) {
                children.getOrNull(i)?.invalidateSubtreeForAncestorChange(
                    wholeSubtree,
                    clearSelectorClasses,
                    targetClasses,
                    targetIds,
                    targetTags
                )
                i++
            }
        }
        if (this is Composite) {
            val compChildren = internalCompositeChildren()
            var i = 0
            while (i < compChildren.size) {
                compChildren.getOrNull(i)?.invalidateSubtreeForAncestorChange(
                    wholeSubtree,
                    clearSelectorClasses,
                    targetClasses,
                    targetIds,
                    targetTags
                )
                i++
            }
        }
    }

    private fun invalidateSubtreeForAncestorChange(
        wholeSubtree: Boolean,
        clearSelectorClasses: Boolean,
        targetClasses: Set<String>,
        targetIds: Set<String>,
        targetTags: Set<String>
    ) {
        if (clearSelectorClasses) {
            cachedSelectorClasses = null
        }
        if (wholeSubtree || matchesInvalidationTargets(targetClasses, targetIds, targetTags)) {
            cachedSheetBaseStyle = null
            cachedSheetHasMediaRules = true
        }
        invalidateDescendantSheetBaseStyles(
            wholeSubtree,
            clearSelectorClasses,
            targetClasses,
            targetIds,
            targetTags
        )
    }

    internal fun resolveEffectiveAncestorStyleSheet(): CssStyleSheet? {
        lastAppliedStyleSheet?.let { return it }
        var cur = parent
        while (cur != null) {
            cur.lastAppliedStyleSheet?.let { return it }
            cur = cur.parent
        }
        return null
    }

    /**
     * Resolves the media-query breakpoint bucket for [viewportWidthPx] against the active stylesheet,
     * returning `null` if no stylesheet has been applied to this component or its ancestors yet.
     */
    fun resolveActiveMediaQueryBucket(viewportWidthPx: Int): Int? =
        resolveEffectiveAncestorStyleSheet()?.resolveMediaQueryBucket(viewportWidthPx)

    fun isStyledForCurrentTheme(): Boolean {
        if (lastAppliedStyleSheet == null) return false
        val isDark = com.nexustools.genericui.component.shell.Application.current?.getResolvedTheme() ==
            com.nexustools.genericui.enums.ui.ThemeMode.DARK
        return lastStyleSheetDarkTheme == isDark
    }

    fun isStyledAtViewportAndTheme(viewportWidthPx: Int): Boolean {
        val sheet = lastAppliedStyleSheet ?: return false
        val isDark = com.nexustools.genericui.component.shell.Application.current?.getResolvedTheme() ==
            com.nexustools.genericui.enums.ui.ThemeMode.DARK
        if (lastStyleSheetDarkTheme != isDark) return false
        return lastStyleSheetMediaBucket == sheet.resolveMediaQueryBucket(viewportWidthPx)
    }

    private fun resolveOrGetCachedSheetBaseStyle(): ComputedStyle? {
        val sheet = lastAppliedStyleSheet ?: return null
        cachedSheetBaseStyle?.let { return it }
        return sheet.resolveSheetStyleForComponent(this, viewportWidthPx = lastStyleSheetViewportWidthPx).also {
            cachedSheetBaseStyle = it
        }
    }

    protected open fun defaultHtmlTag(): String = initialHtmlTag

    open var htmlTag: String = initialHtmlTag
        set(value) {
            val normalized = value.trim().ifEmpty { defaultHtmlTag() }
            if (field == normalized) return
            field = normalized
            invalidateCachedSheetBaseStyle()
            runOnNativeUi { it.setAttribute("data-genericui-tag", normalized) }
            val sheet = lastAppliedStyleSheet
            if (sheet != null) {
                applyStyleSheet(sheet, lastStyleSheetViewportWidthPx)
            }
        }
    open var id: String? = null
        set(value) {
            if (field == value) return
            field = value
            invalidateCachedSheetBaseStyle()
            runOnNativeUi { it.setAttribute("id", value) }
        }
    var parent: AbstractComponent? = null
        internal set(value) {
            if (field === value) return
            field = value
            recomputeInheritedFocusableFromParent()
        }

    /**
     * `true` when this component is currently mounted inside a [com.nexustools.genericui.window.TitleBar]'s
     * leading, center, or trailing slots on a host that supports custom titlebar components
     * (`TitleCapabilities.canEmbedComponentsInTitleBar`), ensuring it is rendered only once and skipped
     * by standard body/container layout walkers.
     */
    var mountedInTitleBar: Boolean = false

    @PublishedApi
    @Volatile
    internal var nativeImpl: NativeImpl<*>? = null

    @Volatile
    internal var nativeImplInitialized: Boolean = false

    private val nativeRealizeLock: PlatformReentrantLock = PlatformReentrantLock()
    private val componentStateLock: PlatformReentrantLock = PlatformReentrantLock()
    private var inInitialEnsureAttach: Boolean = false

    open val activeFactory: NativeFactory?
        get() = resolveActiveFactory()

    open val isTextInputComponent: Boolean
        get() = false

    var ignoreKeyEventsWhenTypingInTextInput: Boolean = true

    var hookMouseWhenPopupVisible: Boolean = false
        set(value) {
            if (field == value) return
            field = value
            syncPopupMouseCaptureRegistration()
        }

    var onPopupOutsideClickDismiss: (() -> Unit)? = null

    private fun syncPopupMouseCaptureRegistration() {
        if (hookMouseWhenPopupVisible && visibleState) {
            PopupMouseCaptureManager.registerPopup(this) {
                isVisible = false
                onPopupOutsideClickDismiss?.invoke()
            }
        } else {
            PopupMouseCaptureManager.unregisterPopup(this)
        }
    }

    // Lightweight pre-attachment Kotlin state
    private var visibleState: Boolean = true
    private var enabledState: Boolean = true
    private var lastAppliedEnabledForComputedStyle: Boolean = true
    private var hoveredState: Boolean = false
    private var focusedState: Boolean = false
    private var focusableState: Boolean = true
    internal var inheritedFocusableState: Boolean = true
    private var activePressedState: Boolean = false
    private var suppressVisualResyncOnComputedStyleChange: Boolean = false

    open val supportsFocus: Boolean
        get() = false

    open val isFocusLeaf: Boolean
        get() = false

    open fun performDefaultAction(): Boolean = false

    private var surfaceThemeOverrideState: ThemeMode? = null
    open var surfaceThemeOverride: ThemeMode?
        get() = surfaceThemeOverrideState
        set(value) {
            if (surfaceThemeOverrideState == value) return
            surfaceThemeOverrideState = value
            when (value) {
                ThemeMode.DARK -> setAttribute("data-surface-theme", "dark")
                ThemeMode.LIGHT -> setAttribute("data-surface-theme", "light")
                ThemeMode.AUTO -> setAttribute("data-surface-theme", "auto")
                null -> removeAttribute("data-surface-theme")
            }
        }

    private var styleEngineModeState: StyleEngineMode = StyleEngineMode.INHERIT
    open var styleEngineMode: StyleEngineMode
        get() = styleEngineModeState
        set(value) {
            if (styleEngineModeState == value) return
            styleEngineModeState = value
            when (value) {
                StyleEngineMode.CUSTOM -> setAttribute("data-style-engine", "custom")
                StyleEngineMode.NATIVE -> setAttribute("data-style-engine", "native")
                StyleEngineMode.INHERIT -> removeAttribute("data-style-engine")
            }
        }

    private var windowDragRegionState: Boolean = false
    open var isWindowDragRegion: Boolean
        get() = windowDragRegionState
        set(value) {
            if (windowDragRegionState == value) return
            windowDragRegionState = value
            if (value) {
                setAttribute("data-window-drag-region", "true")
            } else {
                removeAttribute("data-window-drag-region")
            }
        }

    private var windowChromeRoleState: WindowChromeRole? = null
    open var windowChromeRole: WindowChromeRole?
        get() = windowChromeRoleState
        set(value) {
            if (windowChromeRoleState == value) return
            windowChromeRoleState = value
            if (value != null) {
                setAttribute("data-window-chrome-role", value.attributeValue)
            } else {
                removeAttribute("data-window-chrome-role")
            }
        }

    var glassSurfaceStyle: GlassSurfaceStyle = GlassSurfaceStyle.NONE
        set(value) {
            if (field == value) return
            field = value
            syncGlassSurfaceAppearanceToNative()
        }

    var glassSurfaceCornerRadiusPx: Float? = null
        set(value) {
            if (field == value) return
            field = value
            syncGlassSurfaceAppearanceToNative()
        }

    var isFloatingGlassChrome: Boolean = false
        set(value) {
            if (field == value) return
            field = value
            syncGlassSurfaceAppearanceToNative()
        }

    private fun syncGlassSurfaceAppearanceToNative() {
        runOnNativeUi {
            it.setGlassSurfaceAppearance(
                style = glassSurfaceStyle,
                cornerRadiusPx = glassSurfaceCornerRadiusPx,
                isFloatingChrome = isFloatingGlassChrome
            )
        }
    }
    private var opacityState: Float = 1.0f
    private var tooltipTextState: String? = null
    private var customAttributesState: MutableMap<String, String>? = null
    @Volatile
    internal var computedStyleGeneration: Long = 0L
        private set
    private var computedStyleFrameSeq: Long = 0L
    private var computedStyleState: ComputedStyle? = null
    private var steadyComputedStyleState: ComputedStyle? = null
    @Volatile
    private var transitionControllerState: CssTransitionController? = null
    val transitionController: CssTransitionController
        get() = transitionControllerState ?: componentStateLock.withLock {
            transitionControllerState ?: CssTransitionController(this).also {
                transitionControllerState = it
            }
        }
    @Volatile
    private var shortcutsRegistryState: KeyShortcutRegistry? = null
    val shortcuts: KeyShortcutRegistry
        get() = shortcutsRegistryState ?: componentStateLock.withLock {
            shortcutsRegistryState ?: KeyShortcutRegistry().also {
                shortcutsRegistryState = it
            }
        }
    private var activeAnimations: MutableSet<com.nexustools.genericui.animation.AnimationHandle>? = null

    internal fun peekTransitionController(): CssTransitionController? = transitionControllerState

    fun peekShortcuts(): KeyShortcutRegistry? = shortcutsRegistryState

    val isTransitioning: Boolean
        get() = transitionControllerState?.isTransitioning == true

    private var styleSnapshot: BootstrapStyleSnapshot = BootstrapStyleSnapshot(componentPrefix = componentClassPrefix)

    @Volatile
    private var componentStyleState: ComponentStyle? = null

    @Volatile
    private var componentBootstrapState: ComponentBootstrap? = null

    internal fun peekComponentStyle(): ComponentStyle? = componentStyleState

    internal fun peekComponentBootstrap(): ComponentBootstrap? = componentBootstrapState

    open val acceptsTypographyComponentStyles: Boolean
        get() = com.nexustools.genericui.style.policy.AestheticStylePolicy.isExplicitlyStyledComponent(this)

    open val acceptsAestheticSkinComponentStyles: Boolean
        get() = com.nexustools.genericui.style.policy.AestheticStylePolicy.isExplicitlyStyledComponent(this)

    open val acceptsCssFilterComponentStyles: Boolean
        get() = acceptsAestheticSkinComponentStyles

    open fun isHostedInCustomStyleEngine(): Boolean {
        val factory = resolveActiveFactory() ?: GenericUI.activeFactory
        if (factory != null && !factory.ignoresAestheticStylesOnStandardComponents) {
            return true
        }
        var curr: AbstractComponent? = this
        while (curr != null) {
            when (curr.styleEngineMode) {
                StyleEngineMode.CUSTOM -> return true
                StyleEngineMode.NATIVE -> return false
                StyleEngineMode.INHERIT -> {
                    when (curr.getAttribute("data-style-engine")?.trim()?.lowercase()) {
                        "custom" -> return true
                        "native" -> return false
                    }
                }
            }
            curr = curr.parent
        }
        return false
    }

    internal fun shouldFilterAestheticStylesForSystemBackend(
        resolvedFactory: NativeFactory? = resolveActiveFactory() ?: GenericUI.activeFactory
    ): Boolean {
        val factory = resolvedFactory ?: return false
        if (!factory.ignoresAestheticStylesOnStandardComponents) return false
        return !isHostedInCustomStyleEngine()
    }

    internal fun effectiveComponentStyle(
        filterSystem: Boolean = shouldFilterAestheticStylesForSystemBackend()
    ): ComponentStyle {
        val currentStyle = style
        return if (filterSystem) {
            currentStyle.copyFilteredForSystemComponent(
                allowTypography = acceptsTypographyComponentStyles,
                allowAestheticSkin = acceptsAestheticSkinComponentStyles,
                allowFilter = acceptsCssFilterComponentStyles
            )
        } else {
            currentStyle
        }
    }

    open fun onSingleInlineStylePropertyMutated(property: CssProperty) {
        if (suppressComponentStyleCallback) return
        val activeFactory = resolveActiveFactory() ?: GenericUI.activeFactory
        val engineEnabled = activeFactory?.isStyleSheetEngineEnabled ?: true
        val rawSheetBase = if (engineEnabled) resolveOrGetCachedSheetBaseStyle() else null
        val filterSystem = shouldFilterAestheticStylesForSystemBackend(activeFactory)
        val sheetBase = if (filterSystem && rawSheetBase != null) {
            rawSheetBase.copyFilteredForSystemComponent(
                allowTypography = acceptsTypographyComponentStyles,
                allowAestheticSkin = acceptsAestheticSkinComponentStyles,
                allowFilter = acceptsCssFilterComponentStyles
            )
        } else {
            rawSheetBase
        }
        val effectiveStyle = effectiveComponentStyle(filterSystem)
        val currentBase = steadyComputedStyleState ?: computedStyleState ?: sheetBase ?: ComputedStyle.EMPTY
        val updatedRaw = effectiveStyle.applySinglePropertyToComputed(property, currentBase, sheetBase)
        val updated = if (filterSystem) {
            updatedRaw.copyFilteredForSystemComponent(
                allowTypography = acceptsTypographyComponentStyles,
                allowAestheticSkin = acceptsAestheticSkinComponentStyles,
                allowFilter = acceptsCssFilterComponentStyles
            )
        } else {
            updatedRaw
        }
        suppressVisualResyncOnComputedStyleChange = isPurePositionProperty(property)
        try {
            applyComputedStyle(updated)
        } finally {
            suppressVisualResyncOnComputedStyleChange = false
        }
        runOnNativeUi {
            it.applyComponentStyle(effectiveStyle)
        }
    }

    private fun isPurePositionProperty(property: CssProperty): Boolean =
        property == CssProperty.LEFT ||
            property == CssProperty.TOP ||
            property == CssProperty.RIGHT ||
            property == CssProperty.BOTTOM ||
            property == CssProperty.Z_INDEX

    private fun onComponentStyleChanged() {
        if (suppressComponentStyleCallback) return
        val activeFactory = resolveActiveFactory() ?: GenericUI.activeFactory
        val engineEnabled = activeFactory?.isStyleSheetEngineEnabled ?: true
        val rawBase = if (engineEnabled) {
            resolveOrGetCachedSheetBaseStyle() ?: steadyComputedStyleState ?: computedStyleState
        } else {
            steadyComputedStyleState ?: computedStyleState
        }
        val filterSystem = shouldFilterAestheticStylesForSystemBackend(activeFactory)
        val base = if (filterSystem && rawBase != null) {
            rawBase.copyFilteredForSystemComponent(
                allowTypography = acceptsTypographyComponentStyles,
                allowAestheticSkin = acceptsAestheticSkinComponentStyles,
                allowFilter = acceptsCssFilterComponentStyles
            )
        } else {
            rawBase
        }
        val effectiveStyle = effectiveComponentStyle(filterSystem)
        val updated = effectiveStyle.toComputedStyle(base)
        applyComputedStyle(updated)
        runOnNativeUi {
            it.applyComponentStyle(effectiveStyle)
        }
    }

    internal open fun onAfterBootstrapChanged() {}

    open fun onThemeChanged() {
        runOnNativeUi { it.onThemeChanged() }
    }

    internal open fun onComponentOpacityChanged() {}

    internal open fun onComponentEnabledChanged(enabled: Boolean) {}

    internal open fun onComponentPaddingChanged() {}

    protected open fun onAncestorHierarchyChanged() {}

    internal fun dispatchAncestorHierarchyChanged() {
        if (isDisposed) return
        onAncestorHierarchyChanged()
        if (this is AbstractContainer) {
            for (child in children) {
                child.dispatchAncestorHierarchyChanged()
            }
        }
    }

    private fun onComponentBootstrapChanged(bootstrap: ComponentBootstrap) {
        val nextSnapshot = bootstrap.applyToSnapshot(styleSnapshot)
        if (nextSnapshot != styleSnapshot) {
            styleSnapshot = nextSnapshot
            invalidateCachedSheetBaseStyle()
        }
        notifyParentCacheDirty()
        runOnNativeUi { impl ->
            impl.applyComponentBootstrap(bootstrap)
        }
        onAfterBootstrapChanged()
    }

    /**
     * Marks any ancestor [AbstractContainer] offscreen render caches as dirty because this
     * component's visual content changed (forcing a re-render on the next animation frame).
     */
    fun invalidateRenderCache() {
        if (this is AbstractContainer) {
            markRenderCacheDirty()
        } else {
            (parent as? AbstractContainer)?.markRenderCacheDirty()
        }
    }

    internal fun notifyParentCacheDirty() {
        var cur = parent
        while (cur != null) {
            if (cur is AbstractContainer) {
                cur.markRenderCacheDirty()
                return
            }
            cur = cur.parent
        }
    }

    /**
     * Steps any active CSS transitions on this component and (if this is an [AbstractContainer] or
     * [Composite]) recursively on all child components by [deltaMs] milliseconds.
     */
    fun stepTransitions(deltaMs: Float) {
        transitionControllerState?.step(deltaMs)
        if (this is AbstractContainer) {
            for (child in children) {
                child.stepTransitions(deltaMs)
            }
        }
        if (this is Composite) {
            for (child in internalCompositeChildren()) {
                child.stepTransitions(deltaMs)
            }
        }
    }

    /**
     * Immediately completes any active CSS transitions on this component and its children.
     */
    fun finishTransitions() {
        transitionControllerState?.finishAllTransitions()
        if (this is AbstractContainer) {
            for (child in children) {
                child.finishTransitions()
            }
        }
        if (this is Composite) {
            for (child in internalCompositeChildren()) {
                child.finishTransitions()
            }
        }
    }

    /**
     * Runs a native/VBlank-backed eased `0f -> 1f` animation scoped to this component's lifetime
     * (automatically cancelled on [dispose]).
     */
    fun animate(
        durationMs: Int,
        delayMs: Int = 0,
        timingFunction: com.nexustools.genericui.style.transition.CssTimingFunction =
            com.nexustools.genericui.style.transition.CssTimingFunction.EASE_IN_OUT,
        onUpdate: (progress: Float) -> Unit,
        onComplete: ((cancelled: Boolean) -> Unit)? = null
    ): com.nexustools.genericui.animation.AnimationHandle {
        lateinit var handle: com.nexustools.genericui.animation.AnimationHandle
        var finishedEarly = false
        handle = com.nexustools.genericui.animation.Animator.animate(
            durationMs = durationMs,
            delayMs = delayMs,
            timingFunction = timingFunction,
            target = nativeImpl,
            onUpdate = onUpdate,
            onComplete = { cancelled ->
                finishedEarly = true
                componentStateLock.withLock { activeAnimations?.remove(handle) }
                onComplete?.invoke(cancelled)
            }
        )
        if (!finishedEarly && handle.isRunning) {
            componentStateLock.withLock {
                val active = activeAnimations ?: mutableSetOf<com.nexustools.genericui.animation.AnimationHandle>().also {
                    activeAnimations = it
                }
                active.add(handle)
            }
        }
        return handle
    }

    fun cancelAnimations() {
        val snapshot = componentStateLock.withLock {
            val active = activeAnimations
            if (active == null || active.isEmpty()) {
                emptyList()
            } else {
                val copy = active.toList()
                active.clear()
                copy
            }
        }
        for (handle in snapshot) {
            handle.cancel()
        }
        transitionControllerState?.cancelAllTransitions(disposing = false)
    }

    // Event listeners
    internal var internalClickAction: (() -> Unit)? = null
        set(value) {
            field = value
            runOnNativeUi { it.setOnClick(buildEffectiveClickListener()) }
        }

    open var onClick: (() -> Unit)? = null
        set(value) {
            field = value
            runOnNativeUi { it.setOnClick(buildEffectiveClickListener()) }
        }

    var bubblesClickEvents: Boolean = true
        set(value) {
            if (field == value) return
            field = value
            runOnNativeUi { it.setBubblesClickEvents(value) }
        }

    private fun buildEffectiveClickListener(): (() -> Unit)? {
        val internal = internalClickAction
        val raw = onClick
        if (internal == null && raw == null) return null
        return {
            if (!PopupMouseCaptureManager.interceptClick(target = this)) {
                internalClickAction?.invoke()
                val userHandler = onClick
                if (userHandler != null) {
                    GenericUiThreading.runOnLogic {
                        userHandler()
                    }
                }
            }
        }
    }

    open fun triggerClick() {
        if (!isEnabled) return
        if (PopupMouseCaptureManager.interceptClick(target = this)) return
        internalClickAction?.invoke()
        val raw = onClick ?: return
        GenericUiThreading.runOnLogic {
            raw()
        }
    }
    var onDoubleClick: (() -> Unit)? = null
        set(value) {
            val wrapped: (() -> Unit)? = if (value == null) null else {
                {
                    GenericUiThreading.runOnLogic {
                        value()
                    }
                }
            }
            field = wrapped
            runOnNativeUi { it.setOnDoubleClick(wrapped) }
        }
    var onContextMenu: ((PointerEvent) -> Unit)? = null
        set(value) {
            field = value
            syncContextMenuListener()
        }

    /**
     * Optional popup [ContextMenu] attached to this component.
     * Automatically opens at the pointer coordinates when a context-menu gesture occurs.
     */
    var contextMenu: ContextMenu? = null
        set(value) {
            field = value
            syncContextMenuListener()
        }

    @kotlin.jvm.JvmName("assignContextMenu")
    fun setContextMenu(menu: ContextMenu?) {
        contextMenu = menu
    }

    @kotlin.jvm.JvmName("obtainContextMenu")
    fun getContextMenu(): ContextMenu? = contextMenu

    fun onContextMenu(handler: (PointerEvent) -> Unit) {
        onContextMenu = handler
    }

    fun dispatchContextMenu(event: PointerEvent = PointerEvent(0f, 0f)) {
        contextMenu?.showAt(this, event.x.toInt(), event.y.toInt())
        val handler = onContextMenu ?: return
        GenericUiThreading.runOnLogic {
            handler(event)
        }
    }

    fun dispatchContextMenu(x: Float, y: Float) {
        dispatchContextMenu(PointerEvent(x = x, y = y))
    }

    private fun buildEffectiveContextMenuListener(): ((PointerEvent) -> Unit)? {
        val menu = contextMenu
        val userHandler = onContextMenu
        if (menu == null && userHandler == null) return null
        return { event ->
            contextMenu?.showAt(this, event.x.toInt(), event.y.toInt())
            val handler = onContextMenu
            if (handler != null) {
                GenericUiThreading.runOnLogic {
                    handler(event)
                }
            }
        }
    }

    private fun syncContextMenuListener() {
        runOnNativeUi { it.setOnContextMenu(buildEffectiveContextMenuListener()) }
    }

    private fun wrapPointerListener(listener: ((PointerEvent) -> Unit)?): ((PointerEvent) -> Unit)? {
        if (listener == null) return null
        return { ev ->
            if (GenericUiThreading.isOnLogicThread()) {
                listener(ev)
            } else {
                GenericUiThreading.runOnLogic {
                    listener(ev)
                }
            }
        }
    }

    var onPointerDown: ((PointerEvent) -> Unit)? = null
        set(value) {
            val wrapped = wrapPointerListener(value)
            field = wrapped
            runOnNativeUi { it.setOnPointerDown(wrapped) }
        }
    var onPointerMove: ((PointerEvent) -> Unit)? = null
        set(value) {
            val wrapped = wrapPointerListener(value)
            field = wrapped
            runOnNativeUi { it.setOnPointerMove(wrapped) }
        }
    var onPointerUp: ((PointerEvent) -> Unit)? = null
        set(value) {
            val wrapped = wrapPointerListener(value)
            field = wrapped
            runOnNativeUi { it.setOnPointerUp(wrapped) }
        }
    var onPointerEnter: ((PointerEvent) -> Unit)? = null
        set(value) {
            field = wrapPointerListener(value)
            runOnNativeUi { it.setOnPointerEnter(buildEffectivePointerEnterListener()) }
        }
    var onPointerLeave: ((PointerEvent) -> Unit)? = null
        set(value) {
            field = wrapPointerListener(value)
            runOnNativeUi { it.setOnPointerLeave(buildEffectivePointerLeaveListener()) }
        }

    private fun buildEffectivePointerEnterListener(): (PointerEvent) -> Unit = { ev ->
        GenericUiThreading.runOnLogic {
            updateHoveredStateInternal(true, pushToNative = false)
            onPointerEnter?.invoke(ev)
        }
    }

    private fun buildEffectivePointerLeaveListener(): (PointerEvent) -> Unit = { ev ->
        GenericUiThreading.runOnLogic {
            updateHoveredStateInternal(false, pushToNative = false)
            onPointerLeave?.invoke(ev)
        }
    }
    var onWheel: ((WheelEvent) -> Unit)? = null
        set(value) {
            val wrapped: ((WheelEvent) -> Unit)? = if (value == null) null else { ev ->
                GenericUiThreading.runOnLogic {
                    value(ev)
                }
            }
            field = wrapped
            runOnNativeUi { it.setOnWheel(wrapped) }
        }
    var onKeyDown: ((KeyEvent) -> Unit)? = null
        set(value) {
            val wrapped: ((KeyEvent) -> Unit)? = if (value == null) null else { ev ->
                if (!InputFocusManager.shouldIgnoreShortcutKeyEvent(ev, this)) {
                    GenericUiThreading.runOnLogic {
                        value(ev)
                    }
                }
            }
            field = wrapped
            runOnNativeUi { it.setOnKeyDown(wrapped) }
        }
    var onKeyUp: ((KeyEvent) -> Unit)? = null
        set(value) {
            val wrapped: ((KeyEvent) -> Unit)? = if (value == null) null else { ev ->
                if (!InputFocusManager.shouldIgnoreShortcutKeyEvent(ev, this)) {
                    GenericUiThreading.runOnLogic {
                        value(ev)
                    }
                }
            }
            field = wrapped
            runOnNativeUi { it.setOnKeyUp(wrapped) }
        }

    open fun triggerKeyDown(ev: KeyEvent) {
        if (!isEnabled || ev.isPropagationStopped) return
        if (InputFocusManager.shouldIgnoreShortcutKeyEvent(ev, this)) return
        onKeyDown?.invoke(ev)
    }

    open fun triggerKeyUp(ev: KeyEvent) {
        if (!isEnabled || ev.isPropagationStopped) return
        if (InputFocusManager.shouldIgnoreShortcutKeyEvent(ev, this)) return
        onKeyUp?.invoke(ev)
    }

    private val activeComponentTimerIds = linkedSetOf<Int>()

    /**
     * Dispatches a pointer-enter event on this component, updating [isHovered] to `true`
     * and invoking [onPointerEnter].
     */
    fun dispatchPointerEnter(event: PointerEvent = PointerEvent()) {
        if (!isEnabled) return
        isHovered = true
        onPointerEnter?.invoke(event)
    }

    /**
     * Dispatches a pointer-leave event on this component, updating [isHovered] to `false`
     * and invoking [onPointerLeave].
     */
    fun dispatchPointerLeave(event: PointerEvent = PointerEvent()) {
        isHovered = false
        if (!isEnabled) return
        onPointerLeave?.invoke(event)
    }

    /**
     * Schedules a lifecycle-scoped one-shot UI timer that executes [callback] after [delayMs] milliseconds.
     * Automatically cancelled if this component is disposed before the timer fires.
     */
    open fun setTimeout(delayMs: Int, callback: () -> Unit): Int {
        var assignedId = -1
        val id = UiTimerScheduler.setTimeout(delayMs) {
            if (assignedId != -1) {
                activeComponentTimerIds.remove(assignedId)
            }
            if (!isDisposed) {
                callback()
            }
        }
        assignedId = id
        if (id > 0) {
            activeComponentTimerIds.add(id)
        }
        return id
    }

    /**
     * Schedules a lifecycle-scoped repeating UI timer that executes [callback] every [intervalMs] milliseconds.
     * Automatically cancelled when this component is disposed.
     */
    open fun setInterval(intervalMs: Int, callback: () -> Unit): Int {
        var assignedId = -1
        val id = UiTimerScheduler.setInterval(intervalMs) {
            if (!isDisposed) {
                callback()
            } else if (assignedId != -1) {
                clearInterval(assignedId)
            }
        }
        assignedId = id
        if (id > 0) {
            activeComponentTimerIds.add(id)
        }
        return id
    }

    /**
     * Cancels a lifecycle-scoped one-shot timer created via [setTimeout].
     */
    open fun clearTimeout(timerId: Int) {
        activeComponentTimerIds.remove(timerId)
        UiTimerScheduler.clearTimer(timerId)
    }

    /**
     * Cancels a lifecycle-scoped repeating timer created via [setInterval].
     */
    open fun clearInterval(timerId: Int) {
        activeComponentTimerIds.remove(timerId)
        UiTimerScheduler.clearTimer(timerId)
    }

    /**
     * Cancels all active lifecycle-scoped timers created on this component via [setTimeout] or [setInterval].
     */
    open fun clearAllTimers() {
        val snapshot = activeComponentTimerIds.toList()
        activeComponentTimerIds.clear()
        for (timerId in snapshot) {
            UiTimerScheduler.clearTimer(timerId)
        }
    }

    protected inline fun <reified T : NativeImpl<*>> typedNative(): T? = nativeImpl as? T

    protected inline fun <reified T : NativeImpl<*>> requireInitializedNativeImpl(operationName: String): T {
        val impl = nativeImpl as? T
        if (impl != null) return impl
        val targetName = this::class.simpleName ?: htmlTag
        throw com.nexustools.genericui.exception.NativeUninitializedException(targetName, operationName)
    }

    protected inline fun runOnNativeUi(crossinline block: (NativeImpl<*>) -> Unit) {
        if (isDisposed) return
        val impl = nativeImpl ?: return
        if (!GenericUiThreading.isOnUiThread() && GenericUiThreading.isSplitThreadingEnabled) {
            GenericUiThreading.runOnUi {
                if (!isDisposed) {
                    val currentImpl = nativeImpl ?: impl
                    block(currentImpl)
                }
            }
        } else {
            block(impl)
        }
    }

    protected inline fun <reified T : NativeImpl<*>> writeToNativeUi(crossinline block: (T) -> Unit) {
        if (isDisposed) return
        val current = nativeImpl
        if (current == null && resolveActiveFactory() == null) return
        if (GenericUiThreading.isOnUiThread() || !GenericUiThreading.isSplitThreadingEnabled) {
            (current as? T)?.let(block)
        } else {
            GenericUiThreading.runOnUi {
                if (!isDisposed) {
                    (nativeImpl as? T)?.let(block)
                }
            }
        }
    }

    protected inline fun <reified T : NativeImpl<*>, R> readFromNativeUi(default: R, crossinline block: (T) -> R): R {
        if (isDisposed) return default
        val current = nativeImpl ?: return default
        return if (GenericUiThreading.isOnUiThread() || !GenericUiThreading.isSplitThreadingEnabled) {
            (current as? T)?.let(block) ?: default
        } else {
            GenericUiThreading.runOnUiSync {
                if (isDisposed) {
                    default
                } else {
                    (nativeImpl as? T)?.let(block) ?: default
                }
            }
        }
    }

    protected inline fun <T> runNativePeerLifecycleOnUiIfRequired(crossinline block: () -> T): T {
        val activeFactory = resolveActiveFactory()
        if (activeFactory == null && nativeImpl == null) {
            return block()
        }
        val requiresUi = (activeFactory ?: GenericUI.activeFactory)
            ?.requiresUiThreadNativePeerLifecycle == true
        return if (requiresUi && GenericUiThreading.isSplitThreadingEnabled && !GenericUiThreading.isOnUiThread()) {
            GenericUiThreading.runOnUiSync { block() }
        } else {
            block()
        }
    }

    open fun resolveActiveFactory(): NativeFactory? {
        if (!visibleState) return null
        return parent?.resolveChildFactory()
    }

    /**
     * Returns the [NativeFactory] to provide to direct and descendant children of this component.
     * Defaults to [resolveActiveFactory], allowing specialized containers to override the factory
     * provided to their children.
     */
    open fun resolveChildFactory(): NativeFactory? = resolveActiveFactory()

    protected abstract fun createNativeImpl(factory: NativeFactory): NativeImpl<*>

    open fun ensureNativeImpl(): NativeImpl<*>? {
        if (!visibleState) return null
        val fastExisting = nativeImpl
        if (fastExisting != null && nativeImplInitialized) return fastExisting

        return runNativePeerLifecycleOnUiIfRequired {
            nativeRealizeLock.withLock {
                if (!visibleState) return@withLock null
                val existing = nativeImpl
                if (existing != null) {
                    return@withLock existing
                }

                val factory = resolveActiveFactory() ?: return@withLock null
                val created = createNativeImpl(factory)
                nativeImplInitialized = false
                nativeImpl = created
                inInitialEnsureAttach = true
                created.beginBatchAttach()
                try {
                    onAttachNative(created)
                    syncStateToNative()
                    nativeImplInitialized = true
                } catch (t: Throwable) {
                    if (nativeImpl === created) {
                        nativeImpl = null
                        nativeImplInitialized = false
                    }
                    try {
                        created.dispose()
                    } catch (disposeErr: Throwable) {
                        if (disposeErr is Error || disposeErr is kotlinx.coroutines.CancellationException) {
                            throw disposeErr
                        }
                        t.addSuppressed(disposeErr)
                    }
                    throw t
                } finally {
                    inInitialEnsureAttach = false
                    created.endBatchAttach()
                }
                created
            }
        }
    }

    protected open fun syncStateToNative() {
        if (!inInitialEnsureAttach) {
            nativeImpl?.let { syncBaseStateToNative(it) }
        }
    }

    internal fun syncStateToNativeInternal() = syncStateToNative()

    protected open fun resolveInitialNativeVisibility(): Boolean = visibleState

    protected open fun onAttachNative(impl: NativeImpl<*>) {
        syncBaseStateToNative(impl)
    }

    protected fun syncBaseStateToNative(impl: NativeImpl<*>) {
        if (styleSnapshot.customClasses.isNotEmpty()) {
            impl.setClass(styleSnapshot.customClasses.joinToString(" "))
        }
        impl.setVisible(resolveInitialNativeVisibility())
        impl.setEnabled(enabledState)
        val effectiveFocusable = isFocusable
        val allowsFocus = supportsFocus || focusableOverride != null
        if ((allowsFocus || (this is AbstractContainer && !effectiveFocusable)) && this !is Composite) {
            impl.setFocusable(effectiveFocusable)
        }
        impl.setHoveredState(hoveredState)
        impl.setFocusedState(if ((supportsFocus || focusableOverride == true) && effectiveFocusable) focusedState else false)
        impl.setActivePressedState(activePressedState)
        impl.setTooltipText(tooltipTextState)
        impl.setAttribute("data-genericui-tag", htmlTag)
        id?.let { impl.setAttribute("id", it) }
        val attrSnapshot = componentStateLock.withLock {
            customAttributesState?.entries?.map { it.key to it.value } ?: emptyList()
        }
        for ((attrKey, attrVal) in attrSnapshot) {
            impl.setAttribute(attrKey, attrVal)
        }
        val filterSystem = shouldFilterAestheticStylesForSystemBackend()
        computedStyleState?.let {
            val ctrl = transitionControllerState
            val baseComputed = if (ctrl != null && ctrl.hasActiveSoftwareTransition("opacity")) {
                it.copy(opacity = ctrl.currentFrameState.opacity)
            } else {
                it
            }
            val effectiveComputed = if (filterSystem) {
                baseComputed.copyFilteredForSystemComponent(
                    allowTypography = acceptsTypographyComponentStyles,
                    allowAestheticSkin = acceptsAestheticSkinComponentStyles,
                    allowFilter = acceptsCssFilterComponentStyles
                )
            } else {
                baseComputed
            }
            impl.applyComputedStyle(effectiveComputed)
        }
        val compStyle = componentStyleState
        if (compStyle != null && !compStyle.isEmpty()) {
            impl.applyComponentStyle(effectiveComponentStyle())
        }
        componentBootstrapState?.let {
            impl.applyComponentBootstrap(it)
        }
        impl.setGlassSurfaceAppearance(
            style = glassSurfaceStyle,
            cornerRadiusPx = glassSurfaceCornerRadiusPx,
            isFloatingChrome = isFloatingGlassChrome
        )
        impl.setBubblesClickEvents(bubblesClickEvents)
        impl.setOnClick(buildEffectiveClickListener())
        impl.setOnDoubleClick(onDoubleClick)
        impl.setOnContextMenu(buildEffectiveContextMenuListener())
        impl.setOnPointerDown(onPointerDown)
        impl.setOnPointerMove(onPointerMove)
        impl.setOnPointerUp(onPointerUp)
        impl.setOnPointerEnter(buildEffectivePointerEnterListener())
        impl.setOnPointerLeave(buildEffectivePointerLeaveListener())
        impl.setOnWheel(onWheel)
        impl.setOnKeyDown(onKeyDown)
        impl.setOnKeyUp(onKeyUp)
    }

    // String-based CSS Class API (strictly isolated to user-added custom classes)
    @get:kotlin.jvm.JvmName("obtainCustomClasses")
    val classes: Set<String>
        get() = getClasses()

    fun getClasses(): Set<String> = styleSnapshot.customClasses.toSet()

    private fun splitClassTokens(className: String): List<String> {
        val trimmed = className.trim()
        if (trimmed.isEmpty()) return emptyList()
        if (!trimmed.contains(' ') && !trimmed.contains('\t') && !trimmed.contains('\n')) {
            return listOf(trimmed)
        }
        val out = ArrayList<String>(4)
        var start = -1
        for (i in trimmed.indices) {
            val ch = trimmed[i]
            if (ch.isWhitespace()) {
                if (start >= 0) {
                    out.add(trimmed.substring(start, i))
                    start = -1
                }
            } else if (start < 0) {
                start = i
            }
        }
        if (start >= 0) {
            out.add(trimmed.substring(start))
        }
        return out
    }

    fun setClass(className: String) {
        val oldCustom = styleSnapshot.customClasses
        val customSet = splitClassTokens(className).toSet()
        if (oldCustom == customSet) return
        val changedTokens = ArrayList<String>(oldCustom.size + customSet.size).apply {
            for (c in oldCustom) if (c !in customSet) add(c)
            for (c in customSet) if (c !in oldCustom) add(c)
        }
        styleSnapshot = styleSnapshot.copy(customClasses = customSet)
        val joined = customSet.joinToString(" ")
        handleCustomClassesChanged(changedTokens) { it.setClass(joined) }
    }

    fun setClasses(classNames: Collection<String>) {
        setClass(classNames.joinToString(" "))
    }

    fun getClass(): String = styleSnapshot.customClasses.joinToString(" ")

    fun addClass(className: String) {
        val tokens = splitClassTokens(className)
        if (tokens.isEmpty()) return
        val updated = LinkedHashSet(styleSnapshot.customClasses)
        if (!updated.addAll(tokens)) return
        styleSnapshot = styleSnapshot.copy(customClasses = updated)
        handleCustomClassesChanged(tokens) { impl ->
            for (tok in tokens) {
                impl.addClass(tok)
            }
        }
    }

    fun addClass(vararg classNames: String) {
        for (cls in classNames) {
            addClass(cls)
        }
    }

    fun removeClass(className: String) {
        val tokens = splitClassTokens(className)
        if (tokens.isEmpty()) return
        val updated = LinkedHashSet(styleSnapshot.customClasses)
        var changed = false
        for (tok in tokens) {
            if (updated.remove(tok)) changed = true
        }
        if (!changed) return
        styleSnapshot = styleSnapshot.copy(customClasses = updated)
        handleCustomClassesChanged(tokens) { impl ->
            for (tok in tokens) {
                impl.removeClass(tok)
            }
        }
    }

    fun removeClass(vararg classNames: String) {
        for (cls in classNames) {
            removeClass(cls)
        }
    }

    fun toggleClass(className: String, force: Boolean? = null): Boolean {
        val tokens = splitClassTokens(className)
        if (tokens.isEmpty()) return false
        val shouldAdd = force ?: !hasClass(className)
        if (shouldAdd) {
            addClass(className)
        } else {
            removeClass(className)
        }
        return shouldAdd
    }

    private fun handleCustomClassesChanged(
        changedTokens: List<String>,
        notifyNative: (NativeImpl<*>) -> Unit
    ) {
        cachedSelectorClasses = null
        val sheet = resolveEffectiveAncestorStyleSheet()
        if (sheet == null) {
            invalidateCachedSheetBaseStyle()
            notifyParentCacheDirty()
            runOnNativeUi(notifyNative)
            return
        }

        var affectsSelf = false
        for (cls in changedTokens) {
            if (sheet.isClassReferencedInSubject(cls)) {
                affectsSelf = true
                break
            }
        }
        val targetClasses = linkedSetOf<String>()
        val targetIds = linkedSetOf<String>()
        val targetTags = linkedSetOf<String>()
        val descendantMode = sheet.collectDescendantInvalidation(
            component = this,
            changedClasses = changedTokens,
            outSubjectClasses = targetClasses,
            outSubjectIds = targetIds,
            outSubjectTags = targetTags
        )
        val affectsDescendants = descendantMode != CssStyleSheet.DESCENDANT_INVALIDATION_NONE

        if (affectsSelf || affectsDescendants) {
            cachedSheetBaseStyle = null
            cachedSheetHasMediaRules = true
        }
        if (affectsDescendants) {
            invalidateDescendantSheetBaseStyles(
                wholeSubtree = descendantMode == CssStyleSheet.DESCENDANT_INVALIDATION_WHOLE_SUBTREE,
                clearSelectorClasses = false,
                targetClasses = targetClasses,
                targetIds = targetIds,
                targetTags = targetTags
            )
        }
        if (affectsSelf || affectsDescendants) {
            notifyParentCacheDirty()
        }
        runOnNativeUi(notifyNative)
        if (affectsDescendants) {
            applyStyleSheetForInvalidatedDescendants(
                styleSheet = sheet,
                viewportWidthPx = lastStyleSheetViewportWidthPx,
                wholeSubtree = descendantMode == CssStyleSheet.DESCENDANT_INVALIDATION_WHOLE_SUBTREE,
                targetClasses = targetClasses,
                targetIds = targetIds,
                targetTags = targetTags
            )
        } else if (affectsSelf) {
            applyStyleSheetSelfOnly(sheet, lastStyleSheetViewportWidthPx)
        }
    }

    fun hasClass(className: String): Boolean {
        val tokens = splitClassTokens(className)
        if (tokens.isEmpty()) return false
        return styleSnapshot.customClasses.containsAll(tokens)
    }

    // ComponentBootstrap API
    @get:kotlin.jvm.JvmName("obtainComponentBootstrap")
    val bootstrap: ComponentBootstrap
        get() = componentBootstrapState ?: componentStateLock.withLock {
            componentBootstrapState ?: ComponentBootstrap(
                owner = this,
                onChange = { onComponentBootstrapChanged(it) }
            ).also { componentBootstrapState = it }
        }

    // Visibility, State & Geometry
    open var isVisible: Boolean
        get() = visibleState
        set(value) {
            val prevVisible = visibleState
            visibleState = value
            if (hookMouseWhenPopupVisible || !value) {
                syncPopupMouseCaptureRegistration()
            }
            if (prevVisible == value && (!value || (nativeImpl != null && nativeImplInitialized))) return
            if (value) {
                var anc = parent
                while (anc != null) {
                    if (anc is AbstractContainer) {
                        anc.markChildrenReconcileDirty()
                        break
                    }
                    anc = anc.parent
                }
                val impl = ensureNativeImpl()
                if (impl != null) {
                    runOnNativeUi {
                        impl.setVisible(true)
                        (parent as? AbstractContainer)?.attachRealizedChildToNative(this, impl)
                        (parent as? Composite)?.attachRealizedCompositeChildToNative(this, impl)
                    }
                }
            } else {
                runOnNativeUi { it.setVisible(false) }
            }
        }

    open var isEnabled: Boolean
        get() = enabledState
        set(value) {
            val changed = enabledState != value
            enabledState = value
            if (!value) {
                val wasFocused = focusedState
                hoveredState = false
                focusedState = false
                activePressedState = false
                InputFocusManager.onComponentFocusChanged(this, false)
                runOnNativeUi {
                    it.setHoveredState(false)
                    it.setFocusedState(false)
                    it.setActivePressedState(false)
                }
                if (wasFocused) {
                    onFocusStateChanged(false)
                }
            }
            runOnNativeUi { it.setEnabled(value) }
            if (changed) {
                invalidateCachedSheetBaseStyle()
                resolveEffectiveAncestorStyleSheet()?.let { sheet ->
                    applyStyleSheet(sheet, lastStyleSheetViewportWidthPx)
                }
                onComponentEnabledChanged(value)
            }
        }

    var isHovered: Boolean
        get() = if (!enabledState) false else (nativeImpl?.isHoveredState() ?: hoveredState)
        set(value) {
            updateHoveredStateInternal(value, pushToNative = true)
        }

    private fun updateHoveredStateInternal(value: Boolean, pushToNative: Boolean) {
        val coerced = if (!enabledState) false else value
        val changed = hoveredState != coerced
        hoveredState = coerced
        if (pushToNative) {
            runOnNativeUi { it.setHoveredState(coerced) }
        }
        if (changed) {
            invalidateDescendantsForPseudoChange(listOf("pseudo:hover"))
        } else {
            notifyParentCacheDirty()
        }
    }

    private fun invalidateDescendantsForPseudoChange(changedTokens: List<String>) {
        val sheet = resolveEffectiveAncestorStyleSheet()
        if (sheet == null) {
            notifyParentCacheDirty()
            return
        }
        val targetClasses = linkedSetOf<String>()
        val targetIds = linkedSetOf<String>()
        val targetTags = linkedSetOf<String>()
        val descendantMode = sheet.collectDescendantInvalidation(
            component = this,
            changedClasses = changedTokens,
            outSubjectClasses = targetClasses,
            outSubjectIds = targetIds,
            outSubjectTags = targetTags
        )
        val affectsDescendants = descendantMode != CssStyleSheet.DESCENDANT_INVALIDATION_NONE
        if (affectsDescendants) {
            invalidateDescendantSheetBaseStyles(
                wholeSubtree = descendantMode == CssStyleSheet.DESCENDANT_INVALIDATION_WHOLE_SUBTREE,
                clearSelectorClasses = false,
                targetClasses = targetClasses,
                targetIds = targetIds,
                targetTags = targetTags
            )
            notifyParentCacheDirty()
            applyStyleSheetForInvalidatedDescendants(
                styleSheet = sheet,
                viewportWidthPx = lastStyleSheetViewportWidthPx,
                wholeSubtree = descendantMode == CssStyleSheet.DESCENDANT_INVALIDATION_WHOLE_SUBTREE,
                targetClasses = targetClasses,
                targetIds = targetIds,
                targetTags = targetTags
            )
        } else {
            notifyParentCacheDirty()
        }
    }

    open var focusableOverride: Boolean? = null
        set(value) {
            if (field == value) return
            val prevEffective = isFocusableStateInternal()
            field = value
            val nextEffective = isFocusableStateInternal()
            if (prevEffective != nextEffective) {
                onEffectiveFocusableChanged(nextEffective)
            }
        }

    @set:kotlin.jvm.JvmName("setFocusableProp")
    var isFocusable: Boolean
        get() = isFocusableStateInternal()
        set(value) = setFocusable(value)

    internal open fun isFocusableStateInternal(): Boolean {
        if (!inheritedFocusableState) return false
        focusableOverride?.let { return it }
        return if (supportsFocus) focusableState else false
    }

    open fun setFocusable(focusable: Boolean) {
        if (!supportsFocus) return
        if (focusableState == focusable) return
        val prevEffective = isFocusableStateInternal()
        focusableState = focusable
        val nextEffective = isFocusableStateInternal()
        if (prevEffective != nextEffective) {
            onEffectiveFocusableChanged(nextEffective)
        }
    }

    internal open fun effectiveDescendantFocusAllowed(): Boolean = inheritedFocusableState

    internal open fun onEffectiveFocusableChanged(effectiveFocusable: Boolean) {
        if (!effectiveFocusable) {
            val wasFocused = focusedState
            focusedState = false
            InputFocusManager.onComponentFocusChanged(this, false)
            runOnNativeUi {
                it.setFocusedState(false)
                it.setFocusable(false)
            }
            notifyParentCacheDirty()
            if (wasFocused) {
                onFocusStateChanged(false)
            }
        } else {
            runOnNativeUi {
                it.setFocusable(true)
            }
        }
    }

    internal open fun updateInheritedFocusable(ancestorAllowsFocus: Boolean) {
        if (!supportsFocus && focusableOverride == null) {
            inheritedFocusableState = ancestorAllowsFocus
            return
        }
        val prevEffective = isFocusableStateInternal()
        inheritedFocusableState = ancestorAllowsFocus
        val nextEffective = isFocusableStateInternal()
        if (prevEffective != nextEffective) {
            onEffectiveFocusableChanged(nextEffective)
        }
    }

    internal fun recomputeInheritedFocusableFromParent() {
        val allow = parent?.effectiveDescendantFocusAllowed() ?: true
        updateInheritedFocusable(allow)
    }

    internal open fun canAcceptFocusForIsFocused(): Boolean =
        (supportsFocus || focusableOverride == true) && isFocusable

    internal fun clearFocusedFromAncestorSuppression() {
        val wasFocused = focusedState
        focusedState = false
        InputFocusManager.onComponentFocusChanged(this, false)
        runOnNativeUi { it.setFocusedState(false) }
        notifyParentCacheDirty()
        if (wasFocused) {
            onFocusStateChanged(false)
        }
    }

    internal fun applyNativeFocusState(hasFocus: Boolean): Boolean {
        val coerced = if (!enabledState || !canAcceptFocusForIsFocused()) false else hasFocus
        val changed = focusedState != coerced
        focusedState = coerced
        InputFocusManager.onComponentFocusChanged(this, coerced)
        notifyParentCacheDirty()
        return changed
    }

    internal open fun onFocusStateChanged(hasFocus: Boolean) {}

    open var isFocused: Boolean
        get() = if (!enabledState || !canAcceptFocusForIsFocused()) false else (nativeImpl?.isFocusedState() ?: focusedState)
        set(value) {
            val coerced = if (!enabledState || !canAcceptFocusForIsFocused()) false else value
            focusedState = coerced
            InputFocusManager.onComponentFocusChanged(this, coerced)
            runOnNativeUi { it.setFocusedState(coerced) }
            notifyParentCacheDirty()
            onFocusStateChanged(coerced)
        }

    var isActivePressed: Boolean
        get() = if (!enabledState) false else (nativeImpl?.isActivePressedState() ?: activePressedState)
        set(value) {
            val coerced = if (!enabledState) false else value
            activePressedState = coerced
            runOnNativeUi { it.setActivePressedState(coerced) }
            notifyParentCacheDirty()
        }

    internal fun currentOpacityInternal(): Float = opacityState

    val animatedOpacity: Float
        get() {
            val ctrl = transitionControllerState
            return if (ctrl != null && ctrl.hasActiveSoftwareTransition("opacity")) {
                ctrl.currentFrameState.opacity
            } else {
                opacityState
            }
        }

    internal fun applyAnimatedOpacityForTransition(value: Float) {
        val clamped = value.coerceIn(0f, 1f)
        val (expectedGen, frameSeq, nativeComputed) = componentStateLock.withLock {
            val nextSeq = ++computedStyleFrameSeq
            val base = computedStyleState ?: ComputedStyle.EMPTY
            Triple(computedStyleGeneration, nextSeq, base.copy(opacity = clamped))
        }
        runOnNativeUi {
            val stillCurrent = componentStateLock.withLock {
                computedStyleGeneration == expectedGen && computedStyleFrameSeq == frameSeq
            }
            if (stillCurrent) {
                it.applyComputedStyle(nativeComputed)
            }
        }
        onComponentOpacityChanged()
    }

    open var tooltipText: String?
        get() = tooltipTextState
        set(value) {
            tooltipTextState = value
            runOnNativeUi { it.setTooltipText(value) }
        }

    open fun setAttribute(name: String, value: String) {
        when (name) {
            "data-style-engine" -> {
                styleEngineModeState = when (value.trim().lowercase()) {
                    "custom" -> StyleEngineMode.CUSTOM
                    "native" -> StyleEngineMode.NATIVE
                    else -> StyleEngineMode.INHERIT
                }
            }
            "data-surface-theme" -> {
                surfaceThemeOverrideState = when (value.trim().lowercase()) {
                    "dark" -> ThemeMode.DARK
                    "light" -> ThemeMode.LIGHT
                    "auto" -> ThemeMode.AUTO
                    else -> null
                }
            }
            "data-window-drag-region" -> {
                windowDragRegionState = value.equals("true", ignoreCase = true)
            }
        }
        val changed = componentStateLock.withLock {
            val attrs = customAttributesState ?: linkedMapOf<String, String>().also { customAttributesState = it }
            if (attrs[name] == value) {
                false
            } else {
                attrs[name] = value
                true
            }
        }
        if (!changed) return
        runOnNativeUi { it.setAttribute(name, value) }
        if (name == "data-style-engine") {
            resyncEffectiveStylesForStyleEngineChange()
        }
    }

    fun getAttribute(name: String): String? = componentStateLock.withLock { customAttributesState?.get(name) }

    fun getAttributes(): Map<String, String> = componentStateLock.withLock {
        customAttributesState?.toMap() ?: emptyMap()
    }

    fun removeAttribute(name: String) {
        when (name) {
            "data-style-engine" -> styleEngineModeState = StyleEngineMode.INHERIT
            "data-surface-theme" -> surfaceThemeOverrideState = null
            "data-window-drag-region" -> windowDragRegionState = false
            "data-window-chrome-role" -> windowChromeRoleState = null
        }
        componentStateLock.withLock {
            customAttributesState?.remove(name)
        }
        runOnNativeUi { it.setAttribute(name, null) }
        if (name == "data-style-engine") {
            resyncEffectiveStylesForStyleEngineChange()
        }
    }

    private fun resyncEffectiveStylesForStyleEngineChange() {
        runOnNativeUi { impl ->
            computedStyleState?.let { base ->
                val filterSystem = shouldFilterAestheticStylesForSystemBackend()
                val effectiveComputed = if (filterSystem) {
                    base.copyFilteredForSystemComponent(
                        allowTypography = acceptsTypographyComponentStyles,
                        allowAestheticSkin = acceptsAestheticSkinComponentStyles,
                        allowFilter = acceptsCssFilterComponentStyles
                    )
                } else {
                    base
                }
                impl.applyComputedStyle(effectiveComputed)
            }
            val compStyle = componentStyleState
            if (compStyle != null && !compStyle.isEmpty()) {
                impl.applyComponentStyle(effectiveComponentStyle())
            }
        }
        if (this is AbstractContainer) {
            for (child in children) {
                child.resyncEffectiveStylesForStyleEngineChange()
            }
        }
    }

    fun getBounds(): Rect = nativeImpl?.getBounds() ?: Rect.ZERO

    @get:kotlin.jvm.JvmName("obtainBoundsRect")
    val bounds: Rect
        get() = getBounds()

    open fun applyComputedStyle(style: ComputedStyle) {
        applyComputedStyleInternal(style, suppressTransitions = false)
    }

    internal fun applyResolvedSheetComputedStyle(style: ComputedStyle, isInitialStyleSheet: Boolean) {
        applyComputedStyleInternal(style, suppressTransitions = isInitialStyleSheet)
    }

    private fun applyComputedStyleInternal(style: ComputedStyle, suppressTransitions: Boolean) {
        val previousSteady = steadyComputedStyleState
        val previousDisplay = computedStyleState
        if (!suppressTransitions &&
            (previousSteady === style || previousSteady == style) &&
            lastAppliedEnabledForComputedStyle == enabledState
        ) {
            steadyComputedStyleState = style
            return
        }
        lastAppliedEnabledForComputedStyle = enabledState
        steadyComputedStyleState = style
        val (gen, seq) = componentStateLock.withLock {
            val nextGen = ++computedStyleGeneration
            val nextSeq = ++computedStyleFrameSeq
            nextGen to nextSeq
        }
        val transitionPreviousForController = if (suppressTransitions) null else previousSteady
        val transitionPreviousForHook = if (suppressTransitions) null else previousDisplay
        val effectiveTransitions = style.resolveEffectiveTransitions()
        if (effectiveTransitions.isNotEmpty() ||
            transitionPreviousForController?.resolveEffectiveTransitions()?.isNotEmpty() == true
        ) {
            transitionController.updateTransitionSpecs(effectiveTransitions)
        }
        transitionControllerState?.onStyleChanged(transitionPreviousForController, style)
        val animatedStyle = systemCssAnimationHook?.invoke(this, transitionPreviousForHook, style, lastAppliedStyleSheet)
        val resolvedStyle = animatedStyle ?: style
        val effectiveForState = if (!enabledState && resolvedStyle.disabledStyle != null) {
            resolvedStyle.mergeWith(resolvedStyle.disabledStyle)
        } else {
            resolvedStyle
        }
        val shouldDispatchNative = componentStateLock.withLock {
            if (computedStyleGeneration == gen && computedStyleFrameSeq == seq) {
                computedStyleState = resolvedStyle
                opacityState = effectiveForState.opacity.coerceIn(0f, 1f)
                true
            } else {
                false
            }
        }
        if (shouldDispatchNative) {
            val ctrl = transitionControllerState
            val softwareOpacityAnimating = ctrl != null && ctrl.hasActiveSoftwareTransition("opacity")
            val nativeComputed = if (softwareOpacityAnimating) {
                resolvedStyle.copy(opacity = ctrl.currentFrameState.opacity)
            } else {
                resolvedStyle
            }
            runOnNativeUi {
                val stillCurrent = componentStateLock.withLock {
                    computedStyleGeneration == gen && computedStyleFrameSeq == seq
                }
                if (stillCurrent) {
                    it.applyComputedStyle(nativeComputed)
                }
            }
        }
        if (!suppressVisualResyncOnComputedStyleChange) {
            onComputedStyleChanged(previousDisplay, resolvedStyle)
        }
    }

    internal open fun onComputedStyleChanged(previous: ComputedStyle?, current: ComputedStyle) {}

    internal fun applyCssAnimationFrameInternal(
        animatedStyle: ComputedStyle,
        expectedGeneration: Long = computedStyleGeneration
    ) {
        val frameSeq = componentStateLock.withLock {
            if (expectedGeneration != computedStyleGeneration) {
                return
            }
            val nextSeq = ++computedStyleFrameSeq
            computedStyleState = animatedStyle
            opacityState = animatedStyle.opacity.coerceIn(0f, 1f)
            nextSeq
        }
        runOnNativeUi {
            val stillCurrent = componentStateLock.withLock {
                computedStyleGeneration == expectedGeneration && computedStyleFrameSeq == frameSeq
            }
            if (stillCurrent) {
                it.applyComputedStyle(animatedStyle)
            }
        }
        onComponentOpacityChanged()
        notifyParentCacheDirty()
    }

    val computedStyle: ComputedStyle?
        get() = computedStyleState

    @get:kotlin.jvm.JvmName("obtainComponentStyle")
    val style: ComponentStyle
        get() = componentStyleState ?: componentStateLock.withLock {
            componentStyleState ?: ComponentStyle(
                onChange = { onComponentStyleChanged() },
                onPropertyChange = { prop -> onSingleInlineStylePropertyMutated(prop) }
            ).also { componentStyleState = it }
        }

    /**
     * Resolves the effective [ComputedStyle] for this component's current interactive state
     * ([isHovered], [isFocused], [isActivePressed], [isEnabled]).
     */
    fun resolveEffectiveStyle(checked: Boolean = false): ComputedStyle =
        (computedStyleState ?: ComputedStyle()).resolveForState(
            hovered = isEnabled && isHovered,
            focused = isEnabled && isFocused,
            active = isEnabled && isActivePressed,
            enabled = isEnabled,
            checked = checked
        )

    private fun resolveEffectiveStyleSheetForSelf(styleSheet: CssStyleSheet): CssStyleSheet {
        val localScoped = scopedStyleSheet
        if (localScoped == null) {
            cachedScopedMergeBaseSheet = null
            cachedScopedMergeLocalSheet = null
            cachedScopedMergeResult = null
            return styleSheet
        }
        if (localScoped === styleSheet) {
            return styleSheet
        }
        val cached = cachedScopedMergeResult
        if (cached != null &&
            cachedScopedMergeBaseSheet === styleSheet &&
            cachedScopedMergeLocalSheet === localScoped
        ) {
            return cached
        }
        val merged = CssStyleSheet.combineWithScopedOverride(styleSheet, localScoped)
        cachedScopedMergeBaseSheet = styleSheet
        cachedScopedMergeLocalSheet = localScoped
        cachedScopedMergeResult = merged
        return merged
    }

    private fun resolveActiveStyleBackendTarget(activeFactory: NativeFactory?): BackendTarget =
        com.nexustools.genericui.style.css.BackendStyleMask.resolveRuntimeBackendTarget(
            com.nexustools.genericui.component.shell.Application.current?.backendTarget,
            activeFactory?.backendTarget
        )

    private fun applyStyleSheetSelfResolved(
        effectiveSheet: CssStyleSheet,
        viewportWidthPx: Int,
        mediaBucket: Int,
        isDark: Boolean,
        activeFactory: NativeFactory?
    ) {
        val isInitialStyleSheet = lastAppliedStyleSheet == null
        lastAppliedStyleSheet = effectiveSheet
        lastStyleSheetViewportWidthPx = viewportWidthPx
        lastStyleSheetMediaBucket = mediaBucket
        lastStyleSheetDarkTheme = isDark
        lastStyleSheetBackendTarget = resolveActiveStyleBackendTarget(activeFactory)
        val rawResolved = effectiveSheet.resolveSheetStyleForComponent(this, viewportWidthPx = viewportWidthPx)
        cachedSheetBaseStyle = rawResolved
        val filterSystem = shouldFilterAestheticStylesForSystemBackend(activeFactory)
        val resolved = if (filterSystem) {
            rawResolved.copyFilteredForSystemComponent(
                allowTypography = acceptsTypographyComponentStyles,
                allowAestheticSkin = acceptsAestheticSkinComponentStyles,
                allowFilter = acceptsCssFilterComponentStyles
            )
        } else {
            rawResolved
        }
        val compStyle = componentStyleState
        val effective = if (compStyle == null || compStyle.isEmpty()) {
            resolved
        } else {
            effectiveComponentStyle(filterSystem).toComputedStyle(resolved)
        }
        applyResolvedSheetComputedStyle(effective, isInitialStyleSheet = isInitialStyleSheet)
    }

    private fun applyStyleSheetSelfOnly(styleSheet: CssStyleSheet, viewportWidthPx: Int = 1280): CssStyleSheet? {
        val activeFactory = resolveActiveFactory() ?: GenericUI.activeFactory
        if (activeFactory != null && !activeFactory.isStyleSheetEngineEnabled) return null
        val effectiveSheet = resolveEffectiveStyleSheetForSelf(styleSheet)
        val mediaBucket = effectiveSheet.resolveMediaQueryBucket(viewportWidthPx)
        val isDark = com.nexustools.genericui.component.shell.Application.current?.getResolvedTheme() ==
            com.nexustools.genericui.enums.ui.ThemeMode.DARK
        val activeBackend = resolveActiveStyleBackendTarget(activeFactory)
        if (lastAppliedStyleSheet !== effectiveSheet ||
            cachedSheetBaseStyle == null ||
            lastStyleSheetDarkTheme != isDark ||
            lastStyleSheetBackendTarget != activeBackend ||
            (lastStyleSheetMediaBucket != mediaBucket && cachedSheetHasMediaRules)
        ) {
            applyStyleSheetSelfResolved(effectiveSheet, viewportWidthPx, mediaBucket, isDark, activeFactory)
        } else {
            lastStyleSheetViewportWidthPx = viewportWidthPx
            lastStyleSheetMediaBucket = mediaBucket
        }
        return effectiveSheet
    }

    private fun applyStyleSheetForInvalidatedDescendants(
        styleSheet: CssStyleSheet,
        viewportWidthPx: Int,
        wholeSubtree: Boolean,
        targetClasses: Set<String>,
        targetIds: Set<String>,
        targetTags: Set<String>
    ) {
        val effectiveSheet = applyStyleSheetSelfOnly(styleSheet, viewportWidthPx) ?: return
        walkDescendantsForInvalidatedStyleSheet(
            effectiveSheet = effectiveSheet,
            viewportWidthPx = viewportWidthPx,
            wholeSubtree = wholeSubtree,
            targetClasses = targetClasses,
            targetIds = targetIds,
            targetTags = targetTags
        )
    }

    private fun walkDescendantsForInvalidatedStyleSheet(
        effectiveSheet: CssStyleSheet,
        viewportWidthPx: Int,
        wholeSubtree: Boolean,
        targetClasses: Set<String>,
        targetIds: Set<String>,
        targetTags: Set<String>
    ) {
        if (this is AbstractContainer) {
            var i = 0
            while (i < children.size) {
                children.getOrNull(i)?.applyStyleSheetIfInvalidated(
                    styleSheet = effectiveSheet,
                    viewportWidthPx = viewportWidthPx,
                    wholeSubtree = wholeSubtree,
                    targetClasses = targetClasses,
                    targetIds = targetIds,
                    targetTags = targetTags
                )
                i++
            }
        }
        if (this is Composite) {
            val compChildren = internalCompositeChildren()
            var i = 0
            while (i < compChildren.size) {
                compChildren.getOrNull(i)?.applyStyleSheetIfInvalidated(
                    styleSheet = effectiveSheet,
                    viewportWidthPx = viewportWidthPx,
                    wholeSubtree = wholeSubtree,
                    targetClasses = targetClasses,
                    targetIds = targetIds,
                    targetTags = targetTags
                )
                i++
            }
        }
    }

    private fun applyStyleSheetIfInvalidated(
        styleSheet: CssStyleSheet,
        viewportWidthPx: Int,
        wholeSubtree: Boolean,
        targetClasses: Set<String>,
        targetIds: Set<String>,
        targetTags: Set<String>
    ) {
        val nextEffectiveSheet = if (wholeSubtree || cachedSheetBaseStyle == null || matchesInvalidationTargets(targetClasses, targetIds, targetTags)) {
            applyStyleSheetSelfOnly(styleSheet, viewportWidthPx) ?: return
        } else {
            val activeFactory = resolveActiveFactory() ?: GenericUI.activeFactory
            if (activeFactory != null && !activeFactory.isStyleSheetEngineEnabled) return
            resolveEffectiveStyleSheetForSelf(styleSheet)
        }
        walkDescendantsForInvalidatedStyleSheet(
            effectiveSheet = nextEffectiveSheet,
            viewportWidthPx = viewportWidthPx,
            wholeSubtree = wholeSubtree,
            targetClasses = targetClasses,
            targetIds = targetIds,
            targetTags = targetTags
        )
    }

    internal open fun applyStyleSheetWalk(
        styleSheet: CssStyleSheet,
        viewportWidthPx: Int,
        walkSheet: CssStyleSheet,
        activeFactory: NativeFactory?,
        isDark: Boolean,
        mediaBucket: Int,
        refOldWidthPx: Int,
        mediaMode: Int,
        targetClasses: Set<String>,
        targetIds: Set<String>,
        targetTags: Set<String>,
        targetAncestorClasses: Set<String> = emptySet(),
        targetAncestorIds: Set<String> = emptySet(),
        targetAncestorTags: Set<String> = emptySet(),
        inInvalidatedAncestorSubtree: Boolean = false
    ) {
        if (scopedStyleSheet == null && styleSheet === walkSheet) {
            val activeBackend = resolveActiveStyleBackendTarget(activeFactory)
            if (lastAppliedStyleSheet === walkSheet &&
                cachedSheetBaseStyle != null &&
                lastStyleSheetDarkTheme == isDark &&
                lastStyleSheetBackendTarget == activeBackend
            ) {
                if (lastStyleSheetMediaBucket == mediaBucket) {
                    lastStyleSheetViewportWidthPx = viewportWidthPx
                } else if (lastStyleSheetViewportWidthPx == refOldWidthPx &&
                    mediaMode != CssStyleSheet.DESCENDANT_INVALIDATION_WHOLE_SUBTREE
                ) {
                    if (mediaMode == CssStyleSheet.DESCENDANT_INVALIDATION_NONE ||
                        (!inInvalidatedAncestorSubtree && !matchesInvalidationTargets(targetClasses, targetIds, targetTags, isDark))
                    ) {
                        lastStyleSheetViewportWidthPx = viewportWidthPx
                        lastStyleSheetMediaBucket = mediaBucket
                    } else {
                        applyStyleSheetSelfResolved(walkSheet, viewportWidthPx, mediaBucket, isDark, activeFactory)
                    }
                } else if (!cachedSheetHasMediaRules) {
                    lastStyleSheetViewportWidthPx = viewportWidthPx
                    lastStyleSheetMediaBucket = mediaBucket
                } else {
                    applyStyleSheetSelfResolved(walkSheet, viewportWidthPx, mediaBucket, isDark, activeFactory)
                }
            } else {
                applyStyleSheetSelfResolved(walkSheet, viewportWidthPx, mediaBucket, isDark, activeFactory)
            }
            val nextInInvalidatedAncestorSubtree = inInvalidatedAncestorSubtree ||
                (mediaMode == CssStyleSheet.DESCENDANT_INVALIDATION_TARGETED &&
                    matchesInvalidationTargets(targetAncestorClasses, targetAncestorIds, targetAncestorTags, isDark))
            if (this is AbstractContainer) {
                var i = 0
                while (i < children.size) {
                    children.getOrNull(i)?.applyStyleSheetWalk(
                        styleSheet = walkSheet,
                        viewportWidthPx = viewportWidthPx,
                        walkSheet = walkSheet,
                        activeFactory = activeFactory,
                        isDark = isDark,
                        mediaBucket = mediaBucket,
                        refOldWidthPx = refOldWidthPx,
                        mediaMode = mediaMode,
                        targetClasses = targetClasses,
                        targetIds = targetIds,
                        targetTags = targetTags,
                        targetAncestorClasses = targetAncestorClasses,
                        targetAncestorIds = targetAncestorIds,
                        targetAncestorTags = targetAncestorTags,
                        inInvalidatedAncestorSubtree = nextInInvalidatedAncestorSubtree
                    )
                    i++
                }
            }
            if (this is Composite) {
                val compChildren = internalCompositeChildren()
                var i = 0
                while (i < compChildren.size) {
                    compChildren.getOrNull(i)?.applyStyleSheetWalk(
                        styleSheet = walkSheet,
                        viewportWidthPx = viewportWidthPx,
                        walkSheet = walkSheet,
                        activeFactory = activeFactory,
                        isDark = isDark,
                        mediaBucket = mediaBucket,
                        refOldWidthPx = refOldWidthPx,
                        mediaMode = mediaMode,
                        targetClasses = targetClasses,
                        targetIds = targetIds,
                        targetTags = targetTags,
                        targetAncestorClasses = targetAncestorClasses,
                        targetAncestorIds = targetAncestorIds,
                        targetAncestorTags = targetAncestorTags,
                        inInvalidatedAncestorSubtree = nextInInvalidatedAncestorSubtree
                    )
                    i++
                }
            }
        } else {
            val effectiveSheet = applyStyleSheetSelfOnly(styleSheet, viewportWidthPx) ?: return
            if (this is AbstractContainer) {
                for (child in children) {
                    child.applyStyleSheet(effectiveSheet, viewportWidthPx)
                }
            }
            if (this is Composite) {
                for (child in internalCompositeChildren()) {
                    child.applyStyleSheet(effectiveSheet, viewportWidthPx)
                }
            }
        }
    }

    /**
     * Resolves and applies [styleSheet] rules to this component and (if this is an [AbstractContainer]
     * or [Composite]) recursively to all child components.
     */
    open fun applyStyleSheet(styleSheet: CssStyleSheet, viewportWidthPx: Int = 1280) {
        val activeFactory = resolveActiveFactory() ?: GenericUI.activeFactory
        if (activeFactory != null && !activeFactory.isStyleSheetEngineEnabled) return
        val isDark = com.nexustools.genericui.component.shell.Application.current?.getResolvedTheme() ==
            com.nexustools.genericui.enums.ui.ThemeMode.DARK
        val mediaBucket = styleSheet.resolveMediaQueryBucket(viewportWidthPx)
        val activeBackend = resolveActiveStyleBackendTarget(activeFactory)
        val refOldWidthPx = if (lastAppliedStyleSheet === styleSheet &&
            lastStyleSheetDarkTheme == isDark &&
            lastStyleSheetBackendTarget == activeBackend
        ) {
            lastStyleSheetViewportWidthPx
        } else {
            -1
        }
        val targetClasses = linkedSetOf<String>()
        val targetIds = linkedSetOf<String>()
        val targetTags = linkedSetOf<String>()
        val targetAncestorClasses = linkedSetOf<String>()
        val targetAncestorIds = linkedSetOf<String>()
        val targetAncestorTags = linkedSetOf<String>()
        val mediaMode = if (refOldWidthPx > 0 && refOldWidthPx != viewportWidthPx && lastStyleSheetMediaBucket != mediaBucket) {
            styleSheet.collectMediaInvalidation(
                oldViewportWidthPx = refOldWidthPx,
                newViewportWidthPx = viewportWidthPx,
                outSubjectClasses = targetClasses,
                outSubjectIds = targetIds,
                outSubjectTags = targetTags,
                outAncestorClasses = targetAncestorClasses,
                outAncestorIds = targetAncestorIds,
                outAncestorTags = targetAncestorTags
            )
        } else {
            CssStyleSheet.DESCENDANT_INVALIDATION_NONE
        }
        applyStyleSheetWalk(
            styleSheet = styleSheet,
            viewportWidthPx = viewportWidthPx,
            walkSheet = styleSheet,
            activeFactory = activeFactory,
            isDark = isDark,
            mediaBucket = mediaBucket,
            refOldWidthPx = refOldWidthPx,
            mediaMode = mediaMode,
            targetClasses = targetClasses,
            targetIds = targetIds,
            targetTags = targetTags,
            targetAncestorClasses = targetAncestorClasses,
            targetAncestorIds = targetAncestorIds,
            targetAncestorTags = targetAncestorTags
        )
    }

    /**
     * Applies a build-time precompiled Kotlin stylesheet ([PrecompiledStyleSheet]) to this component
     * and all of its descendants with zero runtime SASS/CSS parsing overhead.
     */
    open fun applyPrecompiledStyleSheet(precompiled: PrecompiledStyleSheet, viewportWidthPx: Int = 1280) {
        val activeFactory = resolveActiveFactory() ?: GenericUI.activeFactory
        if (activeFactory != null && !activeFactory.isStyleSheetEngineEnabled) return
        applyStyleSheet(precompiled.styleSheet, viewportWidthPx)
    }

    // Element-Level Fullscreen API
    private var fullscreenElementState: Boolean = false
    private var fullscreenCutoutModeState: DisplayCutoutMode = DisplayCutoutMode.SHORT_EDGES
    private val fullscreenListeners = mutableListOf<(Boolean) -> Unit>()
    private var fullscreenDelegateSubscription: Disposable? = null

    var fullscreenDelegate: AbstractComponent? = null
        set(value) {
            if (field === value) return
            fullscreenDelegateSubscription?.dispose()
            fullscreenDelegateSubscription = null
            field = value
            val delegate = value?.takeIf { it !== this }
            if (delegate != null) {
                fullscreenDelegateSubscription = delegate.addFullscreenListener { fs ->
                    updateFullscreenElementState(fs, delegate.fullscreenCutoutModeState)
                }
                updateFullscreenElementState(delegate.isFullscreen(), delegate.fullscreenCutoutModeState)
            }
        }

    var onFullscreenChanged: ((Boolean) -> Unit)? = null

    fun addFullscreenListener(listener: (Boolean) -> Unit): Disposable {
        if (listener !in fullscreenListeners) {
            fullscreenListeners.add(listener)
        }
        return object : Disposable {
            override var isDisposed: Boolean = false
                private set

            override fun dispose() {
                if (isDisposed) return
                isDisposed = true
                removeFullscreenListener(listener)
            }
        }
    }

    fun removeFullscreenListener(listener: (Boolean) -> Unit) {
        fullscreenListeners.remove(listener)
    }

    /**
     * Returns `true` when this component (or window/fragment) is currently displayed in fullscreen mode.
     */
    open fun isFullscreen(): Boolean {
        fullscreenDelegate?.takeIf { it !== this }?.let { return it.isFullscreen() }
        val hostWin = resolveHostingWindow()
        if (hostWin != null && hostWin !== this) {
            return hostWin.fullscreenElement === this || fullscreenElementState
        }
        return fullscreenElementState
    }

    /**
     * Requests that this component (and all of its child components)
     * enter fullscreen mode across the hosting window/viewport.
     */
    open fun requestFullscreen(cutoutMode: DisplayCutoutMode = DisplayCutoutMode.SHORT_EDGES) {
        fullscreenDelegate?.takeIf { it !== this }?.let {
            it.requestFullscreen(cutoutMode)
            return
        }
        fullscreenCutoutModeState = cutoutMode
        val hostWin = resolveHostingWindow()
        if (hostWin != null && hostWin !== this) {
            hostWin.requestElementFullscreen(this, cutoutMode)
        } else {
            updateFullscreenElementState(true, cutoutMode)
        }
    }

    /**
     * Exits fullscreen mode if this component (or its hosting window) is currently fullscreen.
     */
    open fun exitFullscreen() {
        fullscreenDelegate?.takeIf { it !== this }?.let {
            it.exitFullscreen()
            return
        }
        val hostWin = resolveHostingWindow()
        if (hostWin != null && hostWin !== this) {
            if (hostWin.fullscreenElement === this || hostWin.isFullscreen()) {
                hostWin.exitElementFullscreen()
            } else {
                updateFullscreenElementState(false, fullscreenCutoutModeState)
            }
        } else {
            updateFullscreenElementState(false, fullscreenCutoutModeState)
        }
    }

    /**
     * Toggles fullscreen state for this component and returns the new fullscreen state.
     */
    open fun toggleFullscreen(cutoutMode: DisplayCutoutMode = DisplayCutoutMode.SHORT_EDGES): Boolean {
        fullscreenDelegate?.takeIf { it !== this }?.let { return it.toggleFullscreen(cutoutMode) }
        if (isFullscreen()) {
            exitFullscreen()
        } else {
            requestFullscreen(cutoutMode)
        }
        return isFullscreen()
    }

    /**
     * Sets whether this component is in fullscreen mode.
     */
    open fun setFullscreen(fullscreen: Boolean) {
        setFullscreen(fullscreen, DisplayCutoutMode.SHORT_EDGES)
    }

    /**
     * Sets whether this component is in fullscreen mode with the given [cutoutMode].
     */
    open fun setFullscreen(fullscreen: Boolean, cutoutMode: DisplayCutoutMode) {
        if (fullscreen) {
            requestFullscreen(cutoutMode)
        } else {
            exitFullscreen()
        }
    }

    internal fun updateFullscreenElementState(
        fullscreen: Boolean,
        cutoutMode: DisplayCutoutMode = fullscreenCutoutModeState
    ) {
        val changed = fullscreenElementState != fullscreen
        fullscreenElementState = fullscreen
        fullscreenCutoutModeState = cutoutMode
        if (fullscreen) {
            setAttribute("data-genericui-fullscreen-element", "true")
        } else {
            removeAttribute("data-genericui-fullscreen-element")
        }
        if (changed) {
            onFullscreenChanged?.invoke(fullscreen)
            for (listener in fullscreenListeners.toList()) {
                listener(fullscreen)
            }
        }
    }

    internal fun resolveHostingWindow(): com.nexustools.genericui.component.shell.Window? {
        var cur: AbstractComponent? = this
        while (cur != null) {
            if (cur is com.nexustools.genericui.component.shell.Window) return cur
            if (cur is com.nexustools.genericui.component.fragment.Fragment) {
                cur.attachedWindow?.let { return it }
                (cur.hostingWindow as? com.nexustools.genericui.component.shell.Window)?.let { return it }
            }
            if (cur is com.nexustools.genericui.component.fragment.FragmentContainer) {
                cur.hostWindow?.let { return it }
            }
            cur = cur.parent
        }
        return com.nexustools.genericui.component.shell.Application.current?.mainWindow
    }

    // Event Listeners
    @kotlin.jvm.JvmName("assignOnClick")
    fun setOnClick(listener: (() -> Unit)?) { onClick = listener }
    @kotlin.jvm.JvmName("assignOnDoubleClick")
    fun setOnDoubleClick(listener: (() -> Unit)?) { onDoubleClick = listener }
    @kotlin.jvm.JvmName("assignOnContextMenu")
    fun setOnContextMenu(listener: ((PointerEvent) -> Unit)?) { onContextMenu = listener }
    @kotlin.jvm.JvmName("assignOnPointerDown")
    fun setOnPointerDown(listener: ((PointerEvent) -> Unit)?) { onPointerDown = listener }
    @kotlin.jvm.JvmName("assignOnPointerMove")
    fun setOnPointerMove(listener: ((PointerEvent) -> Unit)?) { onPointerMove = listener }
    @kotlin.jvm.JvmName("assignOnPointerUp")
    fun setOnPointerUp(listener: ((PointerEvent) -> Unit)?) { onPointerUp = listener }
    @kotlin.jvm.JvmName("assignOnPointerEnter")
    fun setOnPointerEnter(listener: ((PointerEvent) -> Unit)?) { onPointerEnter = listener }
    @kotlin.jvm.JvmName("assignOnPointerLeave")
    fun setOnPointerLeave(listener: ((PointerEvent) -> Unit)?) { onPointerLeave = listener }
    @kotlin.jvm.JvmName("assignOnWheel")
    fun setOnWheel(listener: ((WheelEvent) -> Unit)?) { onWheel = listener }
    @kotlin.jvm.JvmName("assignOnKeyDown")
    fun setOnKeyDown(listener: ((KeyEvent) -> Unit)?) { onKeyDown = listener }
    @kotlin.jvm.JvmName("assignOnKeyUp")
    fun setOnKeyUp(listener: ((KeyEvent) -> Unit)?) { onKeyUp = listener }

    val isPointerDragging: Boolean
        get() = PointerDragManager.isDragging(this)

    /**
     * Starts a global pointer drag session via [PointerDragManager] so dragging continues
     * when the pointer leaves this component's bounds and pointer release (`pointerup` / `mouseup`)
     * is handled even outside the boundary of this component.
     */
    fun startPointerDrag(
        initialEvent: PointerEvent = PointerEvent(),
        onDragMove: (PointerEvent) -> Unit,
        onDragEnd: (event: PointerEvent, cancelled: Boolean) -> Unit = { _, _ -> }
    ): PointerDragSession = PointerDragManager.startDrag(
        target = this,
        initialEvent = initialEvent,
        onDragMove = onDragMove,
        onDragEnd = onDragEnd
    )

    internal open fun detachNativePeer() {
        runNativePeerLifecycleOnUiIfRequired {
            if (this is Composite) {
                for (compChild in internalCompositeChildren()) {
                    compChild.detachNativePeer()
                }
            }
            val implToDispose = nativeRealizeLock.withLock {
                val impl = nativeImpl ?: return@runNativePeerLifecycleOnUiIfRequired
                nativeImplInitialized = false
                nativeImpl = null
                impl
            }
            if (!implToDispose.isDisposed) {
                implToDispose.dispose()
            }
        }
    }

    override fun dispose() {
        runNativePeerLifecycleOnUiIfRequired {
            fullscreenDelegateSubscription?.dispose()
            fullscreenDelegateSubscription = null
            fullscreenListeners.clear()
            if (PointerDragManager.isDragging(this)) {
                PointerDragManager.cancelActiveDrag()
            }
            PopupMouseCaptureManager.unregisterPopup(this)
            InputFocusManager.onComponentFocusChanged(this, false)
            shortcutsRegistryState?.clear()
            clearAllTimers()
            cancelAnimations()
            transitionControllerState?.cancelAllTransitions(disposing = true)
            systemCssAnimationDisposeHook?.invoke(this)
            nativeRealizeLock.withLock {
                nativeImplInitialized = false
                nativeImpl?.dispose()
                nativeImpl = null
            }
        }
    }

    companion object {
        private val labelTargetIdLock: PlatformReentrantLock = PlatformReentrantLock()
        private var nextLabelTargetSeq: Long = 0L

        internal fun allocateLabelTargetId(): String = labelTargetIdLock.withLock {
            nextLabelTargetSeq += 1L
            "genericui-label-target-$nextLabelTargetSeq"
        }

        internal var systemCssAnimationHook: ((
            component: AbstractComponent,
            previous: ComputedStyle?,
            current: ComputedStyle,
            sheet: CssStyleSheet?
        ) -> ComputedStyle?)? = null

        internal var systemCssAnimationDisposeHook: ((component: AbstractComponent) -> Unit)? = null
    }
}
