package com.nexustools.genericui.component.layout

import com.nexustools.genericui.core.AbstractComponent
import com.nexustools.genericui.core.AbstractContainer
import com.nexustools.genericui.core.GenericUI
import com.nexustools.genericui.enums.bootstrap.DisplayMode
import com.nexustools.genericui.enums.bootstrap.FlexDirection
import com.nexustools.genericui.window.WindowConfiguration
import kotlin.math.min

/**
 * Persistent collapsible bottom dock / mini-player layout (`CollapsibleBottomDockLayout`) generalizing
 * `Episode-Caster`'s `MainActivity` bottom mini-player bar across media, IDE, and productivity apps.
 *
 * - Hosts a primary [mainContentHost] (`flex-grow: 1`) above a persistent [bottomDockContainer].
 * - Supports collapsed peek height ([collapsedHeightPx], when [isDockCollapsed] is `true`) and expanded
 *   sheet height ([expandedHeightPx], when [isDockCollapsed] is `false`).
 * - Automatically hides the bottom dock when [forcedDockVisibility] is `false`, any suppression reason is
 *   active via [setDockSuppressed], or when [hideInWideViewport] and [isWideViewport] are both `true`.
 */
open class CollapsibleBottomDockLayout(
    host: AbstractContainer = Container("genericui:collapsiblebottomdocklayout", "gui-collapsible-bottom-dock"),
    breakpointSpec: HybridBreakpointSpec = HybridBreakpointSpec.DEFAULT
) : Layout<CollapsibleBottomDockLayoutImpl>(host, breakpointSpec) {

    constructor(
        breakpointSpec: HybridBreakpointSpec
    ) : this(
        host = Container("genericui:collapsiblebottomdocklayout", "gui-collapsible-bottom-dock"),
        breakpointSpec = breakpointSpec
    )

    val mainContentHost: Container = Container("div", "gui-bottom-dock-main-content")
    val bottomDockContainer: Container = Container("div", "gui-bottom-dock-bar")
    val collapsedContentSlot: Container = Container("div", "gui-bottom-dock-collapsed-slot")
    val expandedSheetSlot: Container = Container("div", "gui-bottom-dock-expanded-slot")

    private var hasDockContent: Boolean = false
    private var lastKnownVisibleState: Boolean = false
    private var lastWindowConfiguration: WindowConfiguration? = null
    private val dockSuppressionReasons = LinkedHashSet<String>()

    var isDockCollapsed: Boolean = false
        set(value) {
            val changed = (field != value)
            if (!changed) return
            field = value
            impl.syncDockState()
            onDockCollapsedChanged?.invoke(value)
        }

    val isDockExpanded: Boolean
        get() = !isDockCollapsed

    var forcedDockVisibility: Boolean? = null
        set(value) {
            if (field == value) return
            field = value
            impl.syncDockState()
        }

    fun setDockSuppressed(reason: String, suppressed: Boolean) {
        val changed = if (suppressed) {
            dockSuppressionReasons.add(reason)
        } else {
            dockSuppressionReasons.remove(reason)
        }
        if (changed) {
            impl.syncDockState()
        }
    }

    fun isDockSuppressed(reason: String): Boolean = reason in dockSuppressionReasons

    var hideInWideViewport: Boolean = false
        set(value) {
            if (field == value) return
            field = value
            impl.syncDockState()
        }

    var isWideViewport: Boolean = false
        set(value) {
            if (field == value) return
            field = value
            impl.syncDockState()
        }

    var collapsedHeightPx: Int = 60
        set(value) {
            field = value.coerceAtLeast(0)
            impl.syncDockState()
        }

    var expandedHeightPx: Int = 320
        set(value) {
            field = value.coerceAtLeast(0)
            impl.syncDockState()
        }

    val isDockCurrentlyVisible: Boolean
        get() {
            if (!hasDockContent) return false
            forcedDockVisibility?.let { return it }
            return dockSuppressionReasons.isEmpty() &&
                !(hideInWideViewport && isWideViewport)
        }

    var onDockCollapsedChanged: ((Boolean) -> Unit)? = null
    var onDockVisibilityChanged: ((Boolean) -> Unit)? = null

    init {
        ensureMounted()
    }

    override fun createImpl(factory: LayoutFactory): CollapsibleBottomDockLayoutImpl =
        factory.createCollapsibleBottomDockLayout(this)

    override fun onMount() {
        host.addClass("gui-collapsible-bottom-dock")
        host.bootstrap.display = DisplayMode.FLEX
        host.bootstrap.flexDirection = FlexDirection.COLUMN
        host.style.update {
            width = com.nexustools.genericui.style.css.CssLength.PERCENT_100
            height = com.nexustools.genericui.style.css.CssLength.PERCENT_100
            minHeight = com.nexustools.genericui.style.css.CssLength.ZERO
            flexGrow = 1f
            overflow = com.nexustools.genericui.enums.bootstrap.OverflowBehavior.HIDDEN
        }

        mainContentHost.bootstrap.display = DisplayMode.FLEX
        mainContentHost.bootstrap.flexDirection = FlexDirection.COLUMN
        mainContentHost.style.update {
            width = com.nexustools.genericui.style.css.CssLength.PERCENT_100
            height = com.nexustools.genericui.style.css.CssLength.PERCENT_100
            minHeight = com.nexustools.genericui.style.css.CssLength.ZERO
            flexGrow = 1f
            overflow = com.nexustools.genericui.enums.bootstrap.OverflowBehavior.HIDDEN
        }

        bottomDockContainer.bootstrap.display = DisplayMode.FLEX
        bottomDockContainer.bootstrap.flexDirection = FlexDirection.COLUMN
        if (!bottomDockContainer.children.contains(collapsedContentSlot)) {
            bottomDockContainer.addChild(collapsedContentSlot)
        }
        if (!bottomDockContainer.children.contains(expandedSheetSlot)) {
            bottomDockContainer.addChild(expandedSheetSlot)
        }

        if (!host.children.contains(mainContentHost)) {
            host.addChild(mainContentHost)
        }
        if (!host.children.contains(bottomDockContainer)) {
            host.addChild(bottomDockContainer)
        }

        impl.syncDockState()
    }

    /**
     * Mounts the primary workspace or navigation content inside [mainContentHost].
     */
    fun setMainContent(component: AbstractComponent): CollapsibleBottomDockLayout = apply {
        mainContentHost.clearChildren()
        mainContentHost.addChild(component)
    }

    /**
     * Returns the component currently mounted inside [mainContentHost], or `null`.
     */
    fun getMainContent(): AbstractComponent? = mainContentHost.children.firstOrNull()

    /**
     * Mounts the persistent bottom dock bar content ([component]) and optional [expandedSheetContent]
     * shown when the dock is expanded ([isDockCollapsed] == `false`).
     */
    fun setDockContent(
        component: AbstractComponent?,
        expandedSheetContent: AbstractComponent? = null
    ): CollapsibleBottomDockLayout = apply {
        collapsedContentSlot.clearChildren()
        expandedSheetSlot.clearChildren()
        if (component != null) {
            collapsedContentSlot.addChild(component)
        }
        if (expandedSheetContent != null) {
            expandedSheetSlot.addChild(expandedSheetContent)
        }
        hasDockContent = (component != null || expandedSheetContent != null)
        impl.syncDockState()
    }

    /**
     * Returns the collapsed/peek bar component inside [collapsedContentSlot], or `null`.
     */
    fun getDockContent(): AbstractComponent? = collapsedContentSlot.children.firstOrNull()

    /**
     * Returns the optional expanded sheet component inside [expandedSheetSlot], or `null`.
     */
    fun getExpandedSheetContent(): AbstractComponent? = expandedSheetSlot.children.firstOrNull()

    /**
     * Expands the bottom dock to [expandedHeightPx] ([isDockCollapsed] = `false`).
     */
    fun expandDock() {
        isDockCollapsed = false
    }

    /**
     * Collapses the bottom dock to its peek bar height [collapsedHeightPx] ([isDockCollapsed] = `true`).
     */
    fun collapseDock() {
        isDockCollapsed = true
    }

    /**
     * Toggles between collapsed peek height and expanded height.
     * Returns `true` if the dock is now expanded (`!isDockCollapsed`), or `false` if now collapsed.
     */
    fun toggleDockExpanded(): Boolean {
        isDockCollapsed = !isDockCollapsed
        return !isDockCollapsed
    }

    /**
     * Evaluates [breakpointSpec] for the given viewport dimensions (in dp) and updates
     * [isWideViewport].
     */
    fun updateViewport(
        viewportWidthDp: Int,
        viewportHeightDp: Int,
        smallestScreenWidthDp: Int = min(viewportWidthDp, viewportHeightDp)
    ) {
        val wideColumns = breakpointSpec.shouldUseWideColumns(
            viewportWidthDp = viewportWidthDp,
            viewportHeightDp = viewportHeightDp,
            smallestScreenWidthDp = smallestScreenWidthDp,
            backendTarget = host.resolveActiveFactory()?.backendTarget
        )
        if (isWideViewport != wideColumns) {
            isWideViewport = wideColumns
        } else {
            impl.syncDockState()
        }
    }

    /**
     * Applies a [WindowConfiguration] snapshot, syncing the `"fullscreen"` suppression reason
     * and viewport breakpoints.
     */
    fun applyWindowConfiguration(config: WindowConfiguration) {
        lastWindowConfiguration = config
        setDockSuppressed("fullscreen", config.isFullscreen)
        updateViewport(
            viewportWidthDp = config.widthDp,
            viewportHeightDp = config.heightDp,
            smallestScreenWidthDp = config.smallestScreenWidthDp
        )
    }

    override fun onConfigurationChanged(config: WindowConfiguration) {
        super.onConfigurationChanged(config)
        applyWindowConfiguration(config)
    }

    override fun onResize(viewportWidth: Int, viewportHeight: Int) {
        super.onResize(viewportWidth, viewportHeight)
        val cfg = lastWindowConfiguration
        val activeFactory = host.resolveActiveFactory() ?: GenericUI.activeFactory
        val reportedInPoints = (cfg != null && cfg.widthPx == cfg.widthDp) ||
            activeFactory?.backendTarget?.isIosFamily == true
        val effectiveDensity = cfg?.densityScale?.takeIf { it > 0f }
            ?: activeFactory?.displayDensityScale?.takeIf { it > 0f }
            ?: 1.0f
        if (!reportedInPoints && effectiveDensity != 1.0f) {
            val wDp = breakpointSpec.toDp(viewportWidth, effectiveDensity)
            val hDp = breakpointSpec.toDp(viewportHeight, effectiveDensity)
            val rawSmallest = cfg?.smallestScreenWidthDp ?: 0
            val smallestDp = when {
                rawSmallest <= 0 -> min(wDp, hDp)
                cfg != null && rawSmallest == min(cfg.widthPx, cfg.heightPx) -> min(wDp, hDp)
                else -> rawSmallest.coerceAtMost(min(wDp, hDp))
            }
            updateViewport(wDp, hDp, smallestDp)
        } else {
            updateViewport(viewportWidth, viewportHeight)
        }
    }

    /**
     * Applies the current dock visibility and height state to [bottomDockContainer] and [expandedSheetSlot].
     */
    fun applyDockState() {
        val visible = isDockCurrentlyVisible
        if (bottomDockContainer.isVisible != visible) {
            bottomDockContainer.isVisible = visible
        }
        val targetH = com.nexustools.genericui.style.css.CssLength.px(
            if (isDockCollapsed) collapsedHeightPx else expandedHeightPx
        )
        if (bottomDockContainer.style.height != targetH) {
            bottomDockContainer.style.height = targetH
        }
        val sheetVis = !isDockCollapsed && expandedSheetSlot.children.isNotEmpty()
        if (expandedSheetSlot.isVisible != sheetVis) {
            expandedSheetSlot.isVisible = sheetVis
        }

        if (isDockCollapsed) {
            if (!bottomDockContainer.hasClass("gui-bottom-dock-collapsed")) {
                bottomDockContainer.addClass("gui-bottom-dock-collapsed")
            }
            if (bottomDockContainer.hasClass("gui-bottom-dock-expanded")) {
                bottomDockContainer.removeClass("gui-bottom-dock-expanded")
            }
        } else {
            if (!bottomDockContainer.hasClass("gui-bottom-dock-expanded")) {
                bottomDockContainer.addClass("gui-bottom-dock-expanded")
            }
            if (bottomDockContainer.hasClass("gui-bottom-dock-collapsed")) {
                bottomDockContainer.removeClass("gui-bottom-dock-collapsed")
            }
        }

        if (visible != lastKnownVisibleState) {
            lastKnownVisibleState = visible
            onDockVisibilityChanged?.invoke(visible)
        }
    }
}
