package com.nexustools.genericui.component.layout

import com.nexustools.genericui.component.navigation.BottomNavigationBar
import com.nexustools.genericui.component.tabs.TabContainer
import com.nexustools.genericui.component.tabs.TabPosition
import com.nexustools.genericui.core.AbstractComponent
import com.nexustools.genericui.core.AbstractContainer
import com.nexustools.genericui.core.GenericUI
import com.nexustools.genericui.enums.bootstrap.AlignItems
import com.nexustools.genericui.enums.bootstrap.DisplayMode
import com.nexustools.genericui.enums.bootstrap.FlexDirection
import com.nexustools.genericui.window.IWindow
import com.nexustools.genericui.window.WindowConfiguration
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Bootstrap-style responsive multi-column layout helper (`HybridColumnLayout`) that displays columns
 * side-by-side in [HybridLayoutMode.COLUMNS] on tablets in landscape, wide web viewports, and desktops,
 * and folds into a single interface ([HybridLayoutMode.SINGLE]) on small-screen mobile phones, tablet portrait,
 * and narrow viewports according to [foldMode] and [tabPlacement].
 *
 * Fullscreen and rotation-driven fullscreen are **disabled by default** ([HybridFullscreenPolicy.DISABLED])
 * and can be opted into via [fullscreenPolicy] or [enableDynamicFullscreen].
 */
open class HybridColumnLayout(
    host: AbstractContainer = Container("genericui:hybridcolumnlayout", "hybrid-column-layout"),
    foldMode: HybridFoldMode = HybridFoldMode.PIN_FIRST_COLUMN_TOP,
    tabPlacement: HybridTabPlacement = HybridTabPlacement.ADAPTIVE_TOP_IN_COLUMNS_BOTTOM_IN_SINGLE,
    breakpointSpec: HybridBreakpointSpec = HybridBreakpointSpec.DEFAULT,
    fullscreenPolicy: HybridFullscreenPolicy = HybridFullscreenPolicy.DISABLED,
    var fullscreenTargetColumnIndex: Int = 0
) : Layout<HybridColumnLayoutImpl>(host, breakpointSpec) {

    constructor(
        foldMode: HybridFoldMode,
        tabPlacement: HybridTabPlacement = HybridTabPlacement.ADAPTIVE_TOP_IN_COLUMNS_BOTTOM_IN_SINGLE,
        breakpointSpec: HybridBreakpointSpec = HybridBreakpointSpec.DEFAULT,
        fullscreenPolicy: HybridFullscreenPolicy = HybridFullscreenPolicy.DISABLED,
        fullscreenTargetColumnIndex: Int = 0
    ) : this(
        host = Container("genericui:hybridcolumnlayout", "hybrid-column-layout"),
        foldMode = foldMode,
        tabPlacement = tabPlacement,
        breakpointSpec = breakpointSpec,
        fullscreenPolicy = fullscreenPolicy,
        fullscreenTargetColumnIndex = fullscreenTargetColumnIndex
    )

    private class ColumnRegistration(
        var spec: HybridColumnSpec,
        val component: AbstractComponent,
        val originalHeight: com.nexustools.genericui.style.css.CssLength? = component.style.height,
        val originalAspectRatio: com.nexustools.genericui.style.css.CssAspectRatio? = component.style.aspectRatio,
        val appliedGridClasses: MutableSet<String> = linkedSetOf(),
        var compactSizingApplied: Boolean = false
    )

    private val registrations = mutableListOf<ColumnRegistration>()
    private var isRebuildingLayout: Boolean = false
    private var structureDirty: Boolean = true
    private var lastAppliedMode: HybridLayoutMode? = null
    private var internalFullscreenState: Boolean = false
    private var lastWindowConfiguration: WindowConfiguration? = null
    private var lastObservedConfigFullscreen: Boolean? = null

    var foldMode: HybridFoldMode = foldMode
        set(value) {
            if (field != value) {
                field = value
                structureDirty = true
                rebuildLayout()
            }
        }

    var tabPlacement: HybridTabPlacement = tabPlacement
        set(value) {
            if (field != value) {
                field = value
                structureDirty = true
                rebuildLayout()
            }
        }

    override var breakpointSpec: HybridBreakpointSpec = breakpointSpec
        set(value) {
            if (field != value) {
                field = value
                fullscreenController?.breakpointSpec = value
                rebuildLayout()
            }
        }

    var fullscreenPolicy: HybridFullscreenPolicy = fullscreenPolicy
        set(value) {
            field = value
            if (value == HybridFullscreenPolicy.DISABLED) {
                internalFullscreenState = false
                fullscreenController?.policy = HybridFullscreenPolicy.DISABLED
                fullscreenController = null
                rebuildLayout()
            } else {
                val existing = fullscreenController
                if (existing == null) {
                    val controller = DynamicFullscreenController(
                        policy = value,
                        breakpointSpec = breakpointSpec
                    )
                    wireFullscreenController(controller)
                    fullscreenController = controller
                } else {
                    existing.policy = value
                    existing.breakpointSpec = breakpointSpec
                }
                rebuildLayout()
            }
        }

    var fullscreenController: DynamicFullscreenController? =
        if (fullscreenPolicy != HybridFullscreenPolicy.DISABLED) {
            DynamicFullscreenController(
                policy = fullscreenPolicy,
                breakpointSpec = breakpointSpec
            )
        } else {
            null
        }
        set(value) {
            field = value
            if (value != null) {
                wireFullscreenController(value)
            }
        }

    var viewportWidthDp: Int = 1280
        private set

    var viewportHeightDp: Int = 800
        private set

    var smallestScreenWidthDp: Int = 800
        private set

    val isTablet: Boolean
        get() = breakpointSpec.isTablet(smallestScreenWidthDp)

    val isSmallScreenMobile: Boolean
        get() = breakpointSpec.isSmallScreenMobile(smallestScreenWidthDp)

    val isWideColumnMode: Boolean
        get() {
            if (isFullscreen || forcedLayoutMode == HybridLayoutMode.ISOLATED) return false
            return when (forcedLayoutMode) {
                HybridLayoutMode.COLUMNS -> true
                HybridLayoutMode.SINGLE -> false
                HybridLayoutMode.FULLSCREEN, HybridLayoutMode.ISOLATED -> false
                null -> breakpointSpec.shouldUseWideColumns(
                    viewportWidthDp = viewportWidthDp,
                    viewportHeightDp = viewportHeightDp,
                    smallestScreenWidthDp = smallestScreenWidthDp,
                    backendTarget = host.resolveActiveFactory()?.backendTarget
                )
            }
        }

    var layoutMode: HybridLayoutMode = HybridLayoutMode.COLUMNS
        private set

    val inColumnMode: Boolean
        get() = layoutMode == HybridLayoutMode.COLUMNS

    var isFullscreen: Boolean
        get() = fullscreenController?.isFullscreen ?: internalFullscreenState
        set(value) {
            if (value && fullscreenPolicy == HybridFullscreenPolicy.DISABLED) {
                fullscreenPolicy = HybridFullscreenPolicy.MANUAL_ONLY
            }
            internalFullscreenState = value
            val controller = fullscreenController
            if (controller != null && controller.isEnabled) {
                if (controller.isFullscreen != value) {
                    controller.setFullscreen(value, userInitiated = true)
                } else {
                    rebuildLayout()
                }
            } else {
                rebuildLayout()
            }
        }

    var forcedLayoutMode: HybridLayoutMode? = null
        set(value) {
            if (field == value) return
            field = value
            rebuildLayout()
        }

    var activeTabColumnId: String? = null
        private set

    var onLayoutModeChanged: ((HybridLayoutMode) -> Unit)? = null
    var onActiveTabChanged: ((String) -> Unit)? = null

    val headerSlot: Container = Container("div", "gui-hybrid-header-slot").apply { isVisible = false }
    val columnsRow: HStack = HStack(gapPx = 0).apply {
        addClass("gui-hybrid-columns-row")
        bootstrap.alignItems = AlignItems.STRETCH
        style.update {
            width = com.nexustools.genericui.style.css.CssLength.PERCENT_100
            height = com.nexustools.genericui.style.css.CssLength.PERCENT_100
            flexWrap = com.nexustools.genericui.enums.bootstrap.FlexWrap.NOWRAP
            minHeight = com.nexustools.genericui.style.css.CssLength.ZERO
            overflow = com.nexustools.genericui.enums.bootstrap.OverflowBehavior.HIDDEN
        }
    }
    val singleStack: VStack = VStack(gapPx = 0).apply {
        addClass("gui-hybrid-single-stack")
        style.update {
            width = com.nexustools.genericui.style.css.CssLength.PERCENT_100
            height = com.nexustools.genericui.style.css.CssLength.PERCENT_100
            minHeight = com.nexustools.genericui.style.css.CssLength.ZERO
            overflow = com.nexustools.genericui.enums.bootstrap.OverflowBehavior.HIDDEN
        }
    }
    val rightTabbedColumn: VStack = VStack(gapPx = 0).apply {
        addClass("col gui-hybrid-tabbed-column")
        style.minWidth = com.nexustools.genericui.style.css.CssLength.ZERO
    }
    val topTabBar: TabContainer = TabContainer().apply { addClass("gui-hybrid-top-tabs") }
    val bottomNavBar: BottomNavigationBar = BottomNavigationBar().apply { addClass("gui-hybrid-bottom-nav") }
    val bottomDockSlot: Container = Container("div", "gui-hybrid-bottom-dock-slot").apply { isVisible = false }

    val columnSpecs: List<HybridColumnSpec>
        get() = registrations.map { it.spec }

    val visibleColumnSpecs: List<HybridColumnSpec>
        get() = registrations.filter { it.spec.visible }.map { it.spec }

    init {
        ensureMounted()
    }

    override fun createImpl(factory: LayoutFactory): HybridColumnLayoutImpl =
        factory.createHybridColumnLayout(this)

    override fun onMount() {
        host.addClass("hybrid-column-layout")
        host.bootstrap.display = DisplayMode.FLEX
        host.bootstrap.flexDirection = FlexDirection.COLUMN
        host.style.update {
            width = com.nexustools.genericui.style.css.CssLength.PERCENT_100
            height = com.nexustools.genericui.style.css.CssLength.PERCENT_100
            minHeight = com.nexustools.genericui.style.css.CssLength.ZERO
            flexGrow = 1f
            overflow = com.nexustools.genericui.enums.bootstrap.OverflowBehavior.HIDDEN
        }
        fullscreenController?.let { wireFullscreenController(it) }

        topTabBar.setOnTabSelected { tabId ->
            if (!isRebuildingLayout) {
                selectTab(tabId)
            }
        }
        bottomNavBar.onItemSelected = { itemId ->
            if (!isRebuildingLayout) {
                selectTab(itemId)
            }
        }

        rebuildLayout()
    }

    private fun wireFullscreenController(controller: DynamicFullscreenController) {
        controller.breakpointSpec = breakpointSpec
        controller.onFullscreenChanged = { enabled ->
            internalFullscreenState = enabled
            rebuildLayout()
        }
    }

    /**
     * Explicitly enables dynamic fullscreen behavior with the specified [policy] and optional [window].
     */
    fun enableDynamicFullscreen(
        policy: HybridFullscreenPolicy = HybridFullscreenPolicy.AUTO_PHONE_LANDSCAPE_AND_TABLET_LOCKED,
        window: IWindow? = null
    ): DynamicFullscreenController {
        val effectivePolicy = if (policy == HybridFullscreenPolicy.DISABLED) {
            HybridFullscreenPolicy.AUTO_PHONE_LANDSCAPE_AND_TABLET_LOCKED
        } else {
            policy
        }
        this.fullscreenPolicy = effectivePolicy
        val controller = fullscreenController ?: DynamicFullscreenController(
            policy = effectivePolicy,
            breakpointSpec = breakpointSpec
        ).also {
            wireFullscreenController(it)
            fullscreenController = it
        }
        if (window != null) {
            controller.targetWindow = window
        }
        controller.onViewportOrOrientationChanged(
            viewportWidthDp = viewportWidthDp,
            viewportHeightDp = viewportHeightDp,
            smallestScreenWidthDp = smallestScreenWidthDp,
            isMobileTarget = host.resolveActiveFactory()?.backendTarget?.isMobile ?: true
        )
        rebuildLayout()
        return controller
    }

    /**
     * Disables dynamic fullscreen and clears [fullscreenController].
     */
    fun disableDynamicFullscreen() {
        fullscreenController?.targetWindow?.setFullscreen(false)
        internalFullscreenState = false
        fullscreenPolicy = HybridFullscreenPolicy.DISABLED
    }

    /**
     * Toggles fullscreen mode (automatically enabling [HybridFullscreenPolicy.MANUAL_ONLY] if currently disabled).
     */
    fun toggleFullscreen(): Boolean {
        isFullscreen = !isFullscreen
        return isFullscreen
    }

    /**
     * Registers a column with its [spec] and [component].
     */
    fun addColumn(spec: HybridColumnSpec, component: AbstractComponent): HybridColumnLayout = apply {
        val existingIdx = registrations.indexOfFirst { it.spec.id == spec.id }
        val entry = ColumnRegistration(
            spec = spec,
            component = component,
            originalHeight = component.style.height,
            originalAspectRatio = component.style.aspectRatio
        )
        if (existingIdx >= 0) {
            val old = registrations[existingIdx]
            detachFromParent(old.component)
            if (old.component !== component) {
                old.component.detachNativePeer()
            }
            registrations[existingIdx] = entry
        } else {
            registrations.add(entry)
        }
        structureDirty = true
        rebuildLayout()
    }

    /**
     * Convenience overload for registering a column by parameters.
     */
    fun addColumn(
        id: String,
        title: String = id,
        weight: Float = 1.0f,
        colMd: Int? = null,
        colLg: Int? = null,
        colXl: Int? = null,
        icon: String? = null,
        compactHeightPx: Int? = null,
        compactAspectRatio: Float? = null,
        component: AbstractComponent
    ): HybridColumnLayout = addColumn(
        spec = HybridColumnSpec(
            id = id,
            title = title,
            icon = icon,
            weight = weight,
            colMd = colMd,
            colLg = colLg,
            colXl = colXl,
            compactHeightPx = compactHeightPx,
            compactAspectRatio = compactAspectRatio
        ),
        component = component
    )

    /**
     * Removes the column with the given [id].
     */
    fun removeColumn(id: String): Boolean {
        val idx = registrations.indexOfFirst { it.spec.id == id }
        if (idx < 0) return false
        val removed = registrations.removeAt(idx)
        resetColumnFormatting(removed)
        detachFromParent(removed.component)
        removed.component.detachNativePeer()
        if (activeTabColumnId == id) {
            activeTabColumnId = null
        }
        structureDirty = true
        rebuildLayout()
        return true
    }

    /**
     * Removes all columns from this layout.
     */
    fun clearColumns() {
        for (reg in registrations) {
            resetColumnFormatting(reg)
            detachFromParent(reg.component)
            reg.component.detachNativePeer()
        }
        registrations.clear()
        activeTabColumnId = null
        structureDirty = true
        rebuildLayout()
    }

    /**
     * Shows or hides a registered column by [id] and rebuilds the layout.
     */
    fun setColumnVisible(id: String, visible: Boolean) {
        val reg = registrations.firstOrNull { it.spec.id == id } ?: return
        if (reg.spec.visible != visible) {
            reg.spec = reg.spec.copy(visible = visible)
            structureDirty = true
            rebuildLayout()
        }
    }

    fun getColumnSpec(id: String): HybridColumnSpec? =
        registrations.firstOrNull { it.spec.id == id }?.spec

    fun getColumnComponent(id: String): AbstractComponent? =
        registrations.firstOrNull { it.spec.id == id }?.component

    /**
     * Selects the tab for [columnId] when columns are collapsed into tabs.
     */
    fun selectTab(columnId: String): Boolean {
        val reg = registrations.firstOrNull { it.spec.id == columnId && it.spec.visible } ?: return false
        val changed = activeTabColumnId != reg.spec.id
        activeTabColumnId = reg.spec.id
        if (changed) {
            structureDirty = true
        }
        rebuildLayout()
        if (changed) {
            onActiveTabChanged?.invoke(reg.spec.id)
        }
        return true
    }

    /**
     * Sets an optional header component above the columns/stack (automatically hidden in fullscreen/PiP).
     */
    fun setHeaderComponent(component: AbstractComponent?) {
        headerSlot.clearChildren()
        if (component != null) {
            headerSlot.addChild(component)
        }
        structureDirty = true
        rebuildLayout()
    }

    /**
     * Sets an optional bottom dock component below the columns/stack (automatically hidden in fullscreen/PiP).
     */
    fun setBottomDockComponent(component: AbstractComponent?) {
        bottomDockSlot.clearChildren()
        if (component != null) {
            bottomDockSlot.addChild(component)
        }
        structureDirty = true
        rebuildLayout()
    }

    private var lastEffectiveMobileTarget: Boolean? = null

    /**
     * Updates viewport dimensions in `dp`, notifies [fullscreenController] if enabled, and rebuilds the layout.
     */
    fun updateViewport(
        viewportWidthDp: Int,
        viewportHeightDp: Int,
        smallestScreenWidthDp: Int = min(viewportWidthDp, viewportHeightDp),
        isMobileTarget: Boolean? = null
    ) {
        val nextW = viewportWidthDp.coerceAtLeast(1)
        val nextH = viewportHeightDp.coerceAtLeast(1)
        val nextS = smallestScreenWidthDp.coerceAtLeast(1)
        val resolvedMobileTarget = isMobileTarget ?: (host.resolveActiveFactory()?.backendTarget?.isMobile ?: true)
        if (!structureDirty &&
            lastAppliedMode != null &&
            this.viewportWidthDp == nextW &&
            this.viewportHeightDp == nextH &&
            this.smallestScreenWidthDp == nextS &&
            this.lastEffectiveMobileTarget == resolvedMobileTarget
        ) {
            return
        }
        this.viewportWidthDp = nextW
        this.viewportHeightDp = nextH
        this.smallestScreenWidthDp = nextS
        this.lastEffectiveMobileTarget = resolvedMobileTarget

        val controller = fullscreenController
        if (controller != null && controller.isEnabled) {
            controller.onViewportOrOrientationChanged(
                viewportWidthDp = this.viewportWidthDp,
                viewportHeightDp = this.viewportHeightDp,
                smallestScreenWidthDp = this.smallestScreenWidthDp,
                isMobileTarget = resolvedMobileTarget
            )
        }

        rebuildLayout()
    }

    /**
     * Applies a [WindowConfiguration] snapshot by converting pixel dimensions to `dp` via [breakpointSpec].
     */
    fun applyWindowConfiguration(config: WindowConfiguration) {
        lastWindowConfiguration = config
        val widthDp = config.widthDp
        val heightDp = config.heightDp
        val rawSmallest = config.smallestScreenWidthDp
        val smallestDp = if (config.densityScale != 1.0f && config.widthPx != widthDp && rawSmallest == min(config.widthPx, config.heightPx)) {
            min(widthDp, heightDp)
        } else {
            rawSmallest
        }
        val observedFs = lastObservedConfigFullscreen
        lastObservedConfigFullscreen = config.isFullscreen
        if (fullscreenPolicy != HybridFullscreenPolicy.DISABLED &&
            observedFs != null &&
            observedFs != config.isFullscreen &&
            config.isFullscreen != isFullscreen
        ) {
            isFullscreen = config.isFullscreen
        } else if (fullscreenPolicy != HybridFullscreenPolicy.DISABLED && config.isFullscreen && !isFullscreen) {
            isFullscreen = true
        }
        updateViewport(
            viewportWidthDp = widthDp,
            viewportHeightDp = heightDp,
            smallestScreenWidthDp = smallestDp
        )
        lastObservedConfigFullscreen = this.isFullscreen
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
     * Reconstructs the active hierarchy ([HybridLayoutMode.COLUMNS], [HybridLayoutMode.SINGLE],
     * [HybridLayoutMode.FULLSCREEN], or [HybridLayoutMode.PIP]) based on current viewport, fold mode, and tab state.
     */
    fun rebuildLayout() {
        if (isRebuildingLayout) return
        impl.syncLayout(
            viewportWidthDp = viewportWidthDp.toFloat(),
            viewportHeightDp = viewportHeightDp.toFloat(),
            smallestScreenWidthDp = smallestScreenWidthDp
        )
    }

    /**
     * Applies the [nextMode] evaluated by [impl] and assembles the component hierarchy inside [host].
     */
    fun applyEvaluatedMode(nextMode: HybridLayoutMode) {
        if (isRebuildingLayout) return
        if (!structureDirty && lastAppliedMode == nextMode) {
            updateInPlaceViewportFormatting(nextMode)
            return
        }
        isRebuildingLayout = true
        try {
            val previousMode = layoutMode
            layoutMode = nextMode
            lastAppliedMode = nextMode
            structureDirty = false

            // Detach all structural containers and column components before reassembling
            columnsRow.clearChildrenPreservingNativePeers()
            singleStack.clearChildrenPreservingNativePeers()
            rightTabbedColumn.clearChildrenPreservingNativePeers()
            detachFromParent(headerSlot)
            detachFromParent(columnsRow)
            detachFromParent(singleStack)
            detachFromParent(rightTabbedColumn)
            detachFromParent(topTabBar)
            detachFromParent(bottomNavBar)
            detachFromParent(bottomDockSlot)

            val visibleRegs = registrations.filter { it.spec.visible }
            for (reg in registrations) {
                resetColumnFormatting(reg)
                detachFromParent(reg.component)
                reg.component.isVisible = false
            }

            if (nextMode == HybridLayoutMode.FULLSCREEN || nextMode == HybridLayoutMode.ISOLATED) {
                headerSlot.isVisible = false
                columnsRow.isVisible = false
                singleStack.isVisible = false
                topTabBar.isVisible = false
                bottomNavBar.isVisible = false
                bottomDockSlot.isVisible = false

                val targetReg = visibleRegs.getOrNull(fullscreenTargetColumnIndex) ?: visibleRegs.firstOrNull()
                if (targetReg != null) {
                    targetReg.component.isVisible = true
                    targetReg.compactSizingApplied = true
                    targetReg.component.style.update {
                        aspectRatio = null
                        width = com.nexustools.genericui.style.css.CssLength.PERCENT_100
                        height = com.nexustools.genericui.style.css.CssLength.PERCENT_100
                        flexGrow = 1f
                    }
                    host.addChild(targetReg.component)
                }
            } else if (nextMode == HybridLayoutMode.COLUMNS) {
                mountHeaderIfPresent()
                singleStack.isVisible = false
                columnsRow.isVisible = true
                columnsRow.setFlexGrow(1f)
                host.addChild(columnsRow)

                val shouldCollapseSecondaryInColumns =
                    visibleRegs.size > 2 &&
                        (foldMode == HybridFoldMode.COLLAPSE_ALL_COLUMNS_TO_TABS ||
                            foldMode == HybridFoldMode.COLLAPSE_SECONDARY_COLUMNS_TO_TABS)

                if (shouldCollapseSecondaryInColumns) {
                    val primaryReg = visibleRegs.first()
                    val secondaryRegs = visibleRegs.drop(1)

                    primaryReg.component.isVisible = true
                    columnsRow.addChild(
                        primaryReg.component,
                        StackConstraint(
                            weight = primaryReg.spec.weight,
                            flexShrink = 1f,
                            flexBasis = com.nexustools.genericui.style.css.CssLength.percent(0),
                            minWidthPx = primaryReg.spec.minWidthPx ?: 0,
                            maxWidthPx = primaryReg.spec.maxWidthPx,
                            fillCrossAxis = true
                        )
                    )
                    applyColumnModeFormatting(primaryReg)

                    // Promote Column 0 out of tabs and ensure activeTabColumnId selects a secondary column (1..N)
                    if (activeTabColumnId == null || secondaryRegs.none { it.spec.id == activeTabColumnId }) {
                        activeTabColumnId = secondaryRegs.first().spec.id
                    }

                    val useBottomNavComponent = tabPlacement == HybridTabPlacement.BOTTOM_NAV
                    topTabBar.tabPosition = TabPosition.TOP
                    populateTabBars(secondaryRegs.map { it.spec }, useBottomNavComponent = useBottomNavComponent)

                    rightTabbedColumn.isVisible = true
                    rightTabbedColumn.setFlexGrow(1f)
                    columnsRow.addChild(rightTabbedColumn, StackConstraint.EXPAND)
                    if (!useBottomNavComponent) {
                        rightTabbedColumn.addChild(topTabBar, StackConstraint.FIXED)
                    }
                    val activeSecReg = secondaryRegs.firstOrNull { it.spec.id == activeTabColumnId } ?: secondaryRegs.first()
                    activeSecReg.component.isVisible = true
                    activeSecReg.component.setFlexGrow(1f)
                    if (activeSecReg.spec.scrollableInColumnMode) {
                        activeSecReg.component.addClass("overflow-auto")
                        activeSecReg.appliedGridClasses.add("overflow-auto")
                    }
                    rightTabbedColumn.addChild(activeSecReg.component, StackConstraint.EXPAND)
                    if (useBottomNavComponent) {
                        rightTabbedColumn.addChild(bottomNavBar, StackConstraint.FIXED)
                    }
                } else {
                    topTabBar.tabPosition = TabPosition.TOP
                    topTabBar.isVisible = false
                    bottomNavBar.isVisible = false
                    for (reg in visibleRegs) {
                        reg.component.isVisible = true
                        columnsRow.addChild(
                            reg.component,
                            StackConstraint(
                                weight = reg.spec.weight,
                                flexShrink = 1f,
                                flexBasis = com.nexustools.genericui.style.css.CssLength.percent(0),
                                minWidthPx = reg.spec.minWidthPx ?: 0,
                                maxWidthPx = reg.spec.maxWidthPx,
                                fillCrossAxis = true
                            )
                        )
                        applyColumnModeFormatting(reg)
                    }
                }

                mountBottomDockIfPresent()
            } else {
                // HybridLayoutMode.SINGLE
                mountHeaderIfPresent()
                columnsRow.isVisible = false
                singleStack.isVisible = true
                singleStack.style.update {
                    setFlex(1f, 1f, com.nexustools.genericui.style.css.CssLength.percent(0))
                    width = com.nexustools.genericui.style.css.CssLength.PERCENT_100
                    height = com.nexustools.genericui.style.css.CssLength.PERCENT_100
                    minHeight = com.nexustools.genericui.style.css.CssLength.ZERO
                    overflow = com.nexustools.genericui.enums.bootstrap.OverflowBehavior.HIDDEN
                }
                host.addChild(singleStack)

                val tabsOnTop = tabPlacement == HybridTabPlacement.TOP_TABS
                val useBottomNavComponent = tabPlacement == HybridTabPlacement.BOTTOM_NAV
                topTabBar.tabPosition = if (tabsOnTop) TabPosition.TOP else TabPosition.BOTTOM

                when (foldMode) {
                    HybridFoldMode.PIN_FIRST_COLUMN_TOP -> {
                        if (visibleRegs.size <= 2) {
                            topTabBar.isVisible = false
                            bottomNavBar.isVisible = false
                            visibleRegs.firstOrNull()?.let { firstReg ->
                                val constraint = buildPinnedTopStackConstraint(firstReg)
                                applyCompactPinnedFormatting(firstReg)
                                firstReg.component.isVisible = true
                                singleStack.addChild(firstReg.component, constraint)
                            }
                            if (visibleRegs.size == 2) {
                                val secondReg = visibleRegs[1]
                                val constraint = buildExpandingBodyStackConstraint(secondReg)
                                applySingleModeBodyFormatting(secondReg)
                                secondReg.component.isVisible = true
                                singleStack.addChild(secondReg.component, constraint)
                            }
                        } else {
                            val firstReg = visibleRegs.first()
                            val secondaryRegs = visibleRegs.drop(1)
                            val pinnedConstraint = buildPinnedTopStackConstraint(firstReg)
                            applyCompactPinnedFormatting(firstReg)
                            firstReg.component.isVisible = true
                            singleStack.addChild(firstReg.component, pinnedConstraint)

                            if (activeTabColumnId == null || secondaryRegs.none { it.spec.id == activeTabColumnId }) {
                                activeTabColumnId = secondaryRegs.first().spec.id
                            }
                            populateTabBars(secondaryRegs.map { it.spec }, useBottomNavComponent = useBottomNavComponent)

                            if (tabsOnTop) {
                                singleStack.addChild(topTabBar, StackConstraint.FIXED)
                            }
                            val activeSecReg = secondaryRegs.firstOrNull { it.spec.id == activeTabColumnId } ?: secondaryRegs.first()
                            val bodyConstraint = buildExpandingBodyStackConstraint(activeSecReg)
                            applySingleModeBodyFormatting(activeSecReg)
                            activeSecReg.component.isVisible = true
                            singleStack.addChild(activeSecReg.component, bodyConstraint)
                            if (!tabsOnTop) {
                                singleStack.addChild(if (useBottomNavComponent) bottomNavBar else topTabBar, StackConstraint.FIXED)
                            }
                        }
                    }

                    HybridFoldMode.COLLAPSE_SECONDARY_COLUMNS_TO_TABS -> {
                        if (visibleRegs.size <= 1) {
                            topTabBar.isVisible = false
                            bottomNavBar.isVisible = false
                            visibleRegs.firstOrNull()?.let { firstReg ->
                                val bodyConstraint = buildExpandingBodyStackConstraint(firstReg)
                                applySingleModeBodyFormatting(firstReg)
                                firstReg.component.isVisible = true
                                singleStack.addChild(firstReg.component, bodyConstraint)
                            }
                        } else {
                            val firstReg = visibleRegs.first()
                            val secondaryRegs = visibleRegs.drop(1)
                            val pinnedConstraint = buildPinnedTopStackConstraint(firstReg)
                            applyCompactPinnedFormatting(firstReg)
                            firstReg.component.isVisible = true
                            singleStack.addChild(firstReg.component, pinnedConstraint)

                            if (activeTabColumnId == null || secondaryRegs.none { it.spec.id == activeTabColumnId }) {
                                activeTabColumnId = secondaryRegs.first().spec.id
                            }
                            populateTabBars(secondaryRegs.map { it.spec }, useBottomNavComponent = useBottomNavComponent)

                            if (tabsOnTop) {
                                singleStack.addChild(topTabBar, StackConstraint.FIXED)
                            }
                            val activeSecReg = secondaryRegs.firstOrNull { it.spec.id == activeTabColumnId } ?: secondaryRegs.first()
                            val bodyConstraint = buildExpandingBodyStackConstraint(activeSecReg)
                            applySingleModeBodyFormatting(activeSecReg)
                            activeSecReg.component.isVisible = true
                            singleStack.addChild(activeSecReg.component, bodyConstraint)
                            if (!tabsOnTop) {
                                singleStack.addChild(if (useBottomNavComponent) bottomNavBar else topTabBar, StackConstraint.FIXED)
                            }
                        }
                    }

                    HybridFoldMode.COLLAPSE_ALL_COLUMNS_TO_TABS -> {
                        if (visibleRegs.isEmpty()) {
                            topTabBar.isVisible = false
                            bottomNavBar.isVisible = false
                        } else {
                            if (activeTabColumnId == null || visibleRegs.none { it.spec.id == activeTabColumnId }) {
                                activeTabColumnId = visibleRegs.first().spec.id
                            }
                            populateTabBars(visibleRegs.map { it.spec }, useBottomNavComponent = useBottomNavComponent)

                            if (tabsOnTop) {
                                singleStack.addChild(topTabBar, StackConstraint.FIXED)
                            }
                            val activeReg = visibleRegs.firstOrNull { it.spec.id == activeTabColumnId } ?: visibleRegs.first()
                            val bodyConstraint = buildExpandingBodyStackConstraint(activeReg)
                            applySingleModeBodyFormatting(activeReg)
                            activeReg.component.isVisible = true
                            singleStack.addChild(activeReg.component, bodyConstraint)
                            if (!tabsOnTop) {
                                singleStack.addChild(if (useBottomNavComponent) bottomNavBar else topTabBar, StackConstraint.FIXED)
                            }
                        }
                    }

                    HybridFoldMode.STACK_VERTICAL -> {
                        topTabBar.isVisible = false
                        bottomNavBar.isVisible = false
                        for ((idx, reg) in visibleRegs.withIndex()) {
                            val constraint = if (idx == 0 && (reg.spec.compactHeightPx != null || reg.spec.compactAspectRatio != null)) {
                                applyCompactPinnedFormatting(reg)
                                buildPinnedTopStackConstraint(reg)
                            } else {
                                applySingleModeBodyFormatting(reg)
                                buildExpandingBodyStackConstraint(reg)
                            }
                            reg.component.isVisible = true
                            singleStack.addChild(reg.component, constraint)
                        }
                    }
                }

                mountBottomDockIfPresent()
            }

            if (previousMode != nextMode) {
                onLayoutModeChanged?.invoke(nextMode)
            }
        } finally {
            isRebuildingLayout = false
        }
    }

    private fun mountHeaderIfPresent() {
        if (headerSlot.children.isNotEmpty()) {
            headerSlot.isVisible = true
            host.addChild(headerSlot)
        } else {
            headerSlot.isVisible = false
        }
    }

    private fun mountBottomDockIfPresent() {
        if (bottomDockSlot.children.isNotEmpty()) {
            bottomDockSlot.isVisible = true
            host.addChild(bottomDockSlot)
        } else {
            bottomDockSlot.isVisible = false
        }
    }

    private fun populateTabBars(specs: List<HybridColumnSpec>, useBottomNavComponent: Boolean) {
        while (topTabBar.entries.isNotEmpty()) {
            topTabBar.removeTabAt(0)
        }
        for (spec in specs) {
            topTabBar.addTab(
                title = spec.title,
                content = Container("div", "gui-hybrid-tab-placeholder"),
                id = spec.id,
                icon = spec.icon,
                closable = false
            )
        }
        val selectedIdx = specs.indexOfFirst { it.id == activeTabColumnId }.coerceAtLeast(0)
        if (specs.isNotEmpty()) {
            topTabBar.selectedIndex = selectedIdx
        }

        bottomNavBar.setItems(specs.map { Triple(it.id, it.title, it.icon) })
        if (activeTabColumnId != null) {
            bottomNavBar.selectedItemId = activeTabColumnId
        }

        topTabBar.isVisible = !useBottomNavComponent && specs.isNotEmpty()
        bottomNavBar.isVisible = useBottomNavComponent && specs.isNotEmpty()
    }

    private fun applyColumnModeFormatting(reg: ColumnRegistration) {
        val spec = reg.spec
        val comp = reg.component
        val classesToAdd = linkedSetOf<String>()

        spec.colSm?.let { classesToAdd.add("col-sm-${it.coerceIn(1, 12)}") }
        spec.colMd?.let { classesToAdd.add("col-md-${it.coerceIn(1, 12)}") }
        spec.colLg?.let { classesToAdd.add("col-lg-${it.coerceIn(1, 12)}") }
        spec.colXl?.let { classesToAdd.add("col-xl-${it.coerceIn(1, 12)}") }

        val resolvedSpan = spec.resolveBootstrapColSpan(viewportWidthDp)
        if (resolvedSpan != null) {
            classesToAdd.add("col-$resolvedSpan")
        } else {
            classesToAdd.add("col")
        }

        if (spec.scrollableInColumnMode) {
            classesToAdd.add("overflow-auto")
        }

        for (cls in classesToAdd) {
            comp.addClass(cls)
            reg.appliedGridClasses.add(cls)
        }

        // Ensure .w-100 (width: 100% !important) and .flex-grow-1 (flex-grow: 1 !important)
        // are removed when entering side-by-side column mode so weighted column ratios apply cleanly
        if (comp.bootstrap.width == com.nexustools.genericui.enums.bootstrap.BootstrapWidth.W_100) {
            comp.bootstrap.width = null
        }
        comp.bootstrap.flexGrow = null
        comp.removeClass("w-100")
        comp.removeClass("flex-grow-1")
        comp.style.update {
            width = null
            flexGrow = spec.weight
            flexShrink = 1f
            flexBasis = com.nexustools.genericui.style.css.CssLength.percent(0)
            minWidth = spec.minWidthPx?.let { com.nexustools.genericui.style.css.CssLength.px(it) }
                ?: com.nexustools.genericui.style.css.CssLength.ZERO
            minHeight = com.nexustools.genericui.style.css.CssLength.ZERO
            maxWidth = spec.maxWidthPx?.let { com.nexustools.genericui.style.css.CssLength.px(it) }
        }
    }

    private fun updateInPlaceViewportFormatting(mode: HybridLayoutMode) {
        val visibleRegs = registrations.filter { it.spec.visible }
        if (mode == HybridLayoutMode.COLUMNS) {
            val shouldCollapseSecondaryInColumns =
                visibleRegs.size > 2 &&
                    (foldMode == HybridFoldMode.COLLAPSE_ALL_COLUMNS_TO_TABS ||
                        foldMode == HybridFoldMode.COLLAPSE_SECONDARY_COLUMNS_TO_TABS)
            val columnRegs = if (shouldCollapseSecondaryInColumns) listOfNotNull(visibleRegs.firstOrNull()) else visibleRegs
            for (reg in columnRegs) {
                val comp = reg.component
                val oldSpanClasses = reg.appliedGridClasses.filter { it.startsWith("col-") && it.count { c -> c == '-' } == 1 }
                val resolvedSpan = reg.spec.resolveBootstrapColSpan(viewportWidthDp)
                val targetSpanClass = if (resolvedSpan != null) "col-$resolvedSpan" else "col"
                if (oldSpanClasses.size != 1 || oldSpanClasses.first() != targetSpanClass) {
                    for (oldCls in oldSpanClasses) {
                        comp.removeClass(oldCls)
                        reg.appliedGridClasses.remove(oldCls)
                    }
                    comp.addClass(targetSpanClass)
                    reg.appliedGridClasses.add(targetSpanClass)
                }
            }
        } else if (mode == HybridLayoutMode.SINGLE) {
            visibleRegs.firstOrNull()?.let { firstReg ->
                if (firstReg.compactSizingApplied && firstReg.spec.compactHeightPx == null) {
                    val ratio = firstReg.spec.compactAspectRatio ?: (16f / 9f)
                    if (ratio > 0f) {
                        val computedHeight = (viewportWidthDp / ratio).roundToInt()
                        firstReg.component.style.height = com.nexustools.genericui.style.css.CssLength.px(computedHeight)
                        singleStack.setChildConstraint(
                            firstReg.component,
                            buildPinnedTopStackConstraint(firstReg)
                        )
                    }
                }
            }
        }
    }

    private fun buildPinnedTopStackConstraint(reg: ColumnRegistration): StackConstraint {
        val spec = reg.spec
        val ratio = spec.compactAspectRatio ?: if (spec.compactHeightPx == null) (16f / 9f) else null
        val height = spec.compactHeightPx ?: ratio?.takeIf { it > 0f }?.let { (viewportWidthDp / it).roundToInt() }
        return StackConstraint(
            weight = 0f,
            flexShrink = 0f,
            flexBasis = com.nexustools.genericui.style.css.CssLength.AUTO,
            aspectRatio = ratio,
            heightPx = height,
            fillCrossAxis = true
        )
    }

    private fun buildExpandingBodyStackConstraint(reg: ColumnRegistration): StackConstraint {
        return StackConstraint(
            weight = reg.spec.weight.coerceAtLeast(1f),
            flexShrink = 1f,
            flexBasis = com.nexustools.genericui.style.css.CssLength.percent(0),
            minHeightPx = 0,
            fillCrossAxis = true
        )
    }

    private fun applyCompactPinnedFormatting(reg: ColumnRegistration) {
        val spec = reg.spec
        val comp = reg.component
        val effectiveRatio = spec.compactAspectRatio ?: if (spec.compactHeightPx == null) (16f / 9f) else null
        comp.style.update {
            width = com.nexustools.genericui.style.css.CssLength.PERCENT_100
            flexGrow = 0f
            flexShrink = 0f
            flexBasis = com.nexustools.genericui.style.css.CssLength.AUTO
            if (spec.compactHeightPx != null) {
                height = com.nexustools.genericui.style.css.CssLength.px(spec.compactHeightPx)
                reg.compactSizingApplied = true
            } else if (effectiveRatio != null && effectiveRatio > 0f) {
                aspectRatio = com.nexustools.genericui.style.css.CssAspectRatio.of(effectiveRatio, 1f)
                height = com.nexustools.genericui.style.css.CssLength.px((viewportWidthDp / effectiveRatio).roundToInt())
                reg.compactSizingApplied = true
            }
        }
    }

    private fun applySingleModeBodyFormatting(reg: ColumnRegistration) {
        val spec = reg.spec
        val comp = reg.component
        val weight = spec.weight.coerceAtLeast(1f)
        comp.style.update {
            flexGrow = weight
            flexShrink = 1f
            flexBasis = com.nexustools.genericui.style.css.CssLength.percent(0)
            width = com.nexustools.genericui.style.css.CssLength.PERCENT_100
            minHeight = com.nexustools.genericui.style.css.CssLength.ZERO
        }
        if (spec.scrollableInSingleMode) {
            comp.addClass("overflow-auto")
            reg.appliedGridClasses.add("overflow-auto")
        }
    }

    private fun resetColumnFormatting(reg: ColumnRegistration) {
        val comp = reg.component
        for (cls in reg.appliedGridClasses) {
            comp.removeClass(cls)
        }
        reg.appliedGridClasses.clear()
        val restoreHeight = reg.compactSizingApplied
        val prevHeight = reg.originalHeight
        val prevAspect = reg.originalAspectRatio
        if (reg.compactSizingApplied) {
            reg.compactSizingApplied = false
        }
        singleStack.clearChildConstraint(comp)
        columnsRow.clearChildConstraint(comp)
        comp.style.update {
            width = null
            height = if (restoreHeight) prevHeight else null
            flexGrow = null
            flexShrink = null
            flexBasis = null
            aspectRatio = if (restoreHeight) prevAspect else null
            minWidth = null
            minHeight = null
        }
    }

    private fun detachFromParent(component: AbstractComponent) {
        (component.parent as? AbstractContainer)?.removeChildPreservingNativePeer(component)
    }

    override fun dispose() {
        if (isDisposed) return
        for (reg in registrations) {
            if (reg.component.parent == null) {
                reg.component.detachNativePeer()
            }
        }
        val structuralSlots = arrayOf(
            headerSlot,
            columnsRow,
            singleStack,
            rightTabbedColumn,
            topTabBar,
            bottomNavBar,
            bottomDockSlot
        )
        for (slot in structuralSlots) {
            if (slot.parent == null) {
                slot.detachNativePeer()
            }
        }
        super.dispose()
    }

    private fun AbstractComponent.setFlexGrow(weight: Float) {
        style.flexGrow = weight
    }
}
