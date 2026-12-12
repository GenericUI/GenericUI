package com.nexustools.genericui.component.layout

import com.nexustools.genericui.component.typography.Label
import com.nexustools.genericui.enums.bootstrap.BootstrapAspectRatio
import com.nexustools.genericui.enums.bootstrap.BootstrapWidth
import com.nexustools.genericui.enums.bootstrap.PositionMode
import com.nexustools.genericui.enums.css.CssPosition
import com.nexustools.genericui.enums.window.WindowState
import com.nexustools.genericui.style.css.CssLength
import com.nexustools.genericui.window.WindowConfiguration
import com.nexustools.knode.jest.dsl.JestSuite
import com.nexustools.knode.jest.dsl.JestSuiteNode
import com.nexustools.knode.jest.dsl.jestSuite
import kotlin.math.abs

@JestSuite
val adaptiveAspectHybridDockLayoutSuite: JestSuiteNode = jestSuite("AdaptiveAspectHybridDockLayoutTest") {

    it("morphsAdaptiveNavigationScaffoldAcrossCompactMediumAndExpandedViewports") {
        val scaffold = AdaptiveNavigationScaffoldLayout(HybridBreakpointSpec.DEFAULT)
        val homeLabel = Label("Home")
        val searchLabel = Label("Search")
        val settingsLabel = Label("Settings")

        val selectedEvents = mutableListOf<String>()
        scaffold.onDestinationSelected = { selectedEvents.add(it) }

        scaffold.addDestination("home", "Home", icon = "H", badge = "3", content = homeLabel)
        scaffold.addDestination("search", "Search", icon = null, badge = null, content = searchLabel)
        scaffold.addDestination("settings", "Settings", icon = "S", content = settingsLabel)

        expect(scaffold.destinationIds).toEqual(listOf("home", "search", "settings"))
        expect(scaffold.selectedDestinationId).toEqual("home")
        expect(scaffold.getDestinationComponent("home") === homeLabel).toBe(true)
        expect(scaffold.getDestinationComponent("missing")).toBeNull()
        expect(selectedEvents).toEqual(listOf("home"))

        // Selecting already-active destination returns true without firing duplicate callback
        expect(scaffold.selectDestination("home")).toBe(true)
        expect(selectedEvents).toEqual(listOf("home"))
        expect(scaffold.selectDestination("unknown")).toBe(false)

        // Selecting via bottomNavigationBar callback propagates cleanly
        scaffold.bottomNavigationBar.selectedItemId = "search"
        expect(scaffold.selectedDestinationId).toEqual("search")
        expect(scaffold.contentHost.children.single() === searchLabel).toBe(true)

        // Replacing an existing destination updates its content
        val homeV2 = Label("Home V2")
        scaffold.addDestination("home", "Home V2", content = homeV2)
        expect(scaffold.getDestinationComponent("home") === homeV2).toBe(true)

        // Responsive viewport morphing: Expanded (>= 840dp) -> SIDEBAR
        scaffold.updateViewport(1200, 800, smallestScreenWidthDp = 800)
        expect(scaffold.activeNavigationKind).toEqual("SIDEBAR")
        expect(scaffold.sidebar.isVisible).toBe(true)
        expect(scaffold.navigationRail.isVisible).toBe(false)
        expect(scaffold.bottomNavigationBar.isVisible).toBe(false)

        // Medium (600..839dp) -> NAVIGATION_RAIL
        scaffold.onResize(700, 900)
        expect(scaffold.activeNavigationKind).toEqual("NAVIGATION_RAIL")
        expect(scaffold.sidebar.isVisible).toBe(false)
        expect(scaffold.navigationRail.isVisible).toBe(true)
        expect(scaffold.bottomNavigationBar.isVisible).toBe(false)

        // Compact (< 600dp) -> BOTTOM_NAV
        scaffold.onConfigurationChanged(
            WindowConfiguration(widthPx = 390, heightPx = 844, densityScale = 1f, smallestScreenWidthDp = 390)
        )
        expect(scaffold.activeNavigationKind).toEqual("BOTTOM_NAV")
        expect(scaffold.sidebar.isVisible).toBe(false)
        expect(scaffold.navigationRail.isVisible).toBe(false)
        expect(scaffold.bottomNavigationBar.isVisible).toBe(true)

        // Removing active destination advances selection to first remaining; removing last clears selection
        expect(scaffold.removeDestination("missing")).toBe(false)
        expect(scaffold.removeDestination("search")).toBe(true)
        expect(scaffold.selectedDestinationId).toEqual("settings")
        expect(scaffold.removeDestination("settings")).toBe(true)
        expect(scaffold.removeDestination("home")).toBe(true)
        expect(scaffold.selectedDestinationId).toBeNull()
        expect(scaffold.contentHost.children.isEmpty()).toBe(true)
    }

    it("resolvesAndFormatsAspectRatioLayoutAcrossPresetsAndCustomRatios") {
        expect(AspectRatioLayout.resolveMatchingBootstrapRatio(1f, 1f)).toEqual(BootstrapAspectRatio.RATIO_1X1)
        expect(AspectRatioLayout.resolveMatchingBootstrapRatio(4f, 3f)).toEqual(BootstrapAspectRatio.RATIO_4X3)
        expect(AspectRatioLayout.resolveMatchingBootstrapRatio(16f, 9f)).toEqual(BootstrapAspectRatio.RATIO_16X9)
        expect(AspectRatioLayout.resolveMatchingBootstrapRatio(21f, 9f)).toEqual(BootstrapAspectRatio.RATIO_21X9)
        expect(AspectRatioLayout.resolveMatchingBootstrapRatio(3f, 2f)).toBeNull()
        expect(AspectRatioLayout.resolveMatchingBootstrapRatio(16f, 0f)).toBeNull()

        val layout = AspectRatioLayout(16f, 9f)
        expect(layout.ratio).toEqual(BootstrapAspectRatio.RATIO_16X9)
        expect(layout.customAspectRatio).toBeNull()
        expect(abs(layout.effectiveAspectRatio - (16f / 9f)) < 0.001f).toBe(true)
        expect(layout.host.bootstrap.position).toEqual(PositionMode.RELATIVE)
        expect(layout.host.bootstrap.width).toEqual(BootstrapWidth.W_100)
        expect(layout.host.hasClass("ratio-16x9")).toBe(true)

        val child = Container().apply {
            bootstrap.position = PositionMode.RELATIVE
        }
        layout.addContent(child)
        expect(child.bootstrap.position).toBeNull()
        expect(child.style.position).toEqual(CssPosition.ABSOLUTE)
        expect(child.style.width).toEqual(CssLength.PERCENT_100)
        expect(child.style.height).toEqual(CssLength.PERCENT_100)

        // Custom non-preset ratio (e.g., 2:1 -> 50%)
        layout.setAspectRatio(2f, 1f)
        expect(layout.ratio).toBeNull()
        expect(layout.customAspectRatio).toEqual(2f)
        expect(layout.host.getAttribute("data-bs-aspect-ratio")).toEqual("50%")
        expect(layout.host.hasClass("ratio-16x9")).toBe(false)

        // Setting customAspectRatio that matches 4:3 snaps to RATIO_4X3
        layout.customAspectRatio = 4f / 3f
        expect(layout.ratio).toEqual(BootstrapAspectRatio.RATIO_4X3)
        expect(layout.customAspectRatio).toBeNull()
        expect(layout.host.hasClass("ratio-4x3")).toBe(true)

        // Invalid customAspectRatio <= 0 is ignored
        layout.customAspectRatio = -1f
        expect(layout.ratio).toEqual(BootstrapAspectRatio.RATIO_4X3)

        // Preset setter & viewport update
        layout.setAspectRatio(BootstrapAspectRatio.RATIO_1X1)
        expect(layout.host.getAttribute("data-bs-aspect-ratio")).toEqual("100%")
        layout.onResize(800, 600)
        expect(layout.viewportWidthDp).toEqual(800f)
        expect(layout.viewportHeightDp).toEqual(600f)
        layout.onConfigurationChanged(WindowConfiguration(widthPx = 1000, heightPx = 500, densityScale = 2f, smallestScreenWidthDp = 250))
        expect(layout.viewportWidthDp).toEqual(500f)
        expect(layout.viewportHeightDp).toEqual(250f)
    }

    it("forwardsHybridColumnContainerAndCollapsibleBottomDockContainerOperations") {
        val hybrid = HybridColumnContainer(
            foldMode = HybridFoldMode.PIN_FIRST_COLUMN_TOP,
            tabPlacement = HybridTabPlacement.ADAPTIVE_TOP_IN_COLUMNS_BOTTOM_IN_SINGLE
        )
        val col1 = Label("Col 1")
        val col2 = Label("Col 2")
        val header = Label("Header")
        val dock = Label("Dock")
        val modeChanges = mutableListOf<HybridLayoutMode>()
        val tabChanges = mutableListOf<String>()
        hybrid.onLayoutModeChanged = { modeChanges.add(it) }
        hybrid.onActiveTabChanged = { tabChanges.add(it) }

        hybrid.addColumn("c1", title = "Primary", weight = 1f, component = col1)
            .addColumn("c2", title = "Secondary", weight = 1f, component = col2)
        hybrid.setHeaderComponent(header)
        hybrid.setBottomDockComponent(dock)

        expect(hybrid.columnSpecs.size).toEqual(2)
        expect(hybrid.visibleColumnSpecs.size).toEqual(2)
        expect(hybrid.getColumnSpec("c1")?.title).toEqual("Primary")
        expect(hybrid.getColumnComponent("c2") === col2).toBe(true)

        hybrid.setColumnVisible("c2", false)
        expect(hybrid.visibleColumnSpecs.size).toEqual(1)
        hybrid.setColumnVisible("c2", true)
        expect(hybrid.visibleColumnSpecs.size).toEqual(2)

        hybrid.updateViewport(1200, 800, smallestScreenWidthDp = 800, isMobileTarget = false)
        expect(hybrid.isWideColumnMode).toBe(true)
        expect(hybrid.inColumnMode).toBe(true)
        expect(hybrid.selectTab("c2")).toBe(true)
        expect(hybrid.activeTabColumnId).toEqual("c2")
        expect(tabChanges.contains("c2")).toBe(true)

        hybrid.updateViewport(390, 844, smallestScreenWidthDp = 390, isMobileTarget = true)
        expect(hybrid.isSmallScreenMobile).toBe(true)
        expect(hybrid.layoutMode).toEqual(HybridLayoutMode.SINGLE)

        hybrid.isFullscreen = true
        expect(hybrid.isFullscreen()).toBe(true)
        expect(hybrid.toggleFullscreen()).toBe(false)
        expect(hybrid.isFullscreen).toBe(false)
        hybrid.forcedLayoutMode = HybridLayoutMode.ISOLATED
        expect(hybrid.forcedLayoutMode).toEqual(HybridLayoutMode.ISOLATED)
        expect(hybrid.layoutMode).toEqual(HybridLayoutMode.ISOLATED)
        expect(HybridLayoutMode.ISOLATED.isIsolatedColumnMode).toBe(true)
        hybrid.forcedLayoutMode = null

        expect(hybrid.removeColumn("c2")).toBe(true)
        expect(hybrid.removeColumn("missing")).toBe(false)
        hybrid.clearColumns()
        expect(hybrid.columnSpecs.isEmpty()).toBe(true)

        // CollapsibleBottomDockContainer
        val dockContainer = CollapsibleBottomDockContainer()
        val main = Label("Main")
        val mini = Label("Mini")
        val sheet = Label("Sheet")
        val collapsedEvents = mutableListOf<Boolean>()
        val visibilityEvents = mutableListOf<Boolean>()
        dockContainer.onDockCollapsedChanged = { collapsedEvents.add(it) }
        dockContainer.onDockVisibilityChanged = { visibilityEvents.add(it) }

        dockContainer.setMainContent(main)
            .setDockContent(mini, expandedSheetContent = sheet)
        expect(dockContainer.getMainContent() === main).toBe(true)
        expect(dockContainer.getDockContent() === mini).toBe(true)
        expect(dockContainer.getExpandedSheetContent() === sheet).toBe(true)
        expect(dockContainer.isDockCollapsed).toBe(false)
        expect(dockContainer.isDockExpanded).toBe(true)

        expect(dockContainer.toggleDockExpanded()).toBe(false)
        expect(dockContainer.isDockCollapsed).toBe(true)
        expect(collapsedEvents.lastOrNull()).toBe(true)

        dockContainer.expandDock()
        expect(dockContainer.isDockExpanded).toBe(true)
        dockContainer.collapseDock()
        expect(dockContainer.isDockCollapsed).toBe(true)

        dockContainer.forcedDockVisibility = false
        expect(dockContainer.isDockCurrentlyVisible).toBe(false)
        dockContainer.forcedDockVisibility = null
        expect(dockContainer.isDockCurrentlyVisible).toBe(true)

        dockContainer.collapsedHeightPx = 64
        dockContainer.expandedHeightPx = 320
        expect(dockContainer.collapsedHeightPx).toEqual(64)
        expect(dockContainer.expandedHeightPx).toEqual(320)

        dockContainer.applyWindowConfiguration(
            WindowConfiguration(widthPx = 800, heightPx = 600, windowState = WindowState.FULLSCREEN)
        )
        dockContainer.setFullscreen(false)
        expect(dockContainer.isFullscreen()).toBe(false)
        expect(visibilityEvents.isNotEmpty()).toBe(true)
    }
}
