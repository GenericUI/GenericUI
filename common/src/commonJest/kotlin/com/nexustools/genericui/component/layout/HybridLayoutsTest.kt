package com.nexustools.genericui.component.layout

import com.nexustools.genericui.component.dock.DockMobileDrawerPolicy
import com.nexustools.genericui.component.dock.DockPanel
import com.nexustools.genericui.component.dock.DockWorkspace
import com.nexustools.genericui.component.form.NumberField
import com.nexustools.genericui.component.form.PasswordField
import com.nexustools.genericui.component.form.SearchField
import com.nexustools.genericui.component.form.TextArea
import com.nexustools.genericui.component.form.TextField
import com.nexustools.genericui.component.fragment.Fragment
import com.nexustools.genericui.component.fragment.helper.AdaptiveNavigationScaffoldFragment
import com.nexustools.genericui.component.fragment.helper.CardLayoutFragment
import com.nexustools.genericui.component.fragment.helper.CollapsibleBottomDockFragment
import com.nexustools.genericui.component.fragment.helper.CollapsiblePanelFragment
import com.nexustools.genericui.component.fragment.helper.ColumnLayoutFragment
import com.nexustools.genericui.component.fragment.helper.DockWorkspaceFragment
import com.nexustools.genericui.component.fragment.helper.HybridColumnFragment
import com.nexustools.genericui.component.fragment.helper.HybridSplitNavigationFragment
import com.nexustools.genericui.component.fragment.helper.ResponsiveBentoGridFragment
import com.nexustools.genericui.component.fragment.helper.ResponsiveMasterDetailFragment
import com.nexustools.genericui.component.fragment.helper.SplitPaneFragment
import com.nexustools.genericui.component.shell.SplitPane
import com.nexustools.genericui.component.surface.Accordion
import com.nexustools.genericui.component.surface.AccordionItem
import com.nexustools.genericui.component.surface.CollapsiblePanel
import com.nexustools.genericui.component.typography.Label
import com.nexustools.genericui.enums.bootstrap.ResponsiveBreakpoint
import com.nexustools.genericui.enums.bootstrap.SpacingScale
import com.nexustools.genericui.enums.dock.DockPosition
import com.nexustools.genericui.enums.system.BackendTarget
import com.nexustools.genericui.enums.ui.Orientation
import com.nexustools.genericui.enums.window.WindowState
import com.nexustools.genericui.style.css.CssLength
import com.nexustools.genericui.style.css.CssTransform
import com.nexustools.genericui.window.WindowConfiguration
import com.nexustools.genericui.window.WindowPresentationMode
import com.nexustools.knode.jest.dsl.JestSuite
import com.nexustools.knode.jest.dsl.JestSuiteNode
import com.nexustools.knode.jest.dsl.jestSuite

/**
 * Comprehensive unit tests for all Phase 8 hybrid layout components, helper fragments,
 * [DockWorkspace] mobile off-canvas edge drawers, and opt-in [DynamicFullscreenController].
 */

@JestSuite
val hybridLayoutsSuite: JestSuiteNode = jestSuite("HybridLayoutsTest") {

    it("testDockWorkspaceTabletWideWebAndDesktopKeepOnscreenDocks") {

        val workspace = DockWorkspace()
        workspace.addDockPanel(DockPanel("tools", "Tools"), DockPosition.LEFT)
        workspace.addDockPanel(DockPanel("layers", "Layers"), DockPosition.RIGHT)
        workspace.addDockPanel(DockPanel("header", "Header"), DockPosition.TOP)
        workspace.addDockPanel(DockPanel("timeline", "Timeline"), DockPosition.BOTTOM)

        // Default desktop/wide viewport (1280x800, smallest 800dp)
        expect(workspace.isCompactDrawerMode).toBe(false)
        expect(workspace.leftArea.isVisible).toBe(true)
        expect(workspace.rightArea.isVisible).toBe(true)
        expect(workspace.topArea.isVisible).toBe(true)
        expect(workspace.bottomArea.isVisible).toBe(true)
        expect(workspace.mobileDrawerScrim.isVisible).toBe(false)

        // Tablet portrait (600x960, smallestScreenWidthDp = 600)
        workspace.updateViewportMetrics(widthPx = 600, heightPx = 960, densityScale = 1.0f, smallestWidthDp = 600)
        expect(workspace.isCompactDrawerMode).toBe(false)
        expect(workspace.leftArea.isVisible).toBe(true)
        expect(workspace.rightArea.isVisible).toBe(true)
        expect(workspace.topArea.isVisible).toBe(true)
        expect(workspace.bottomArea.isVisible).toBe(true)

        // Wide Web / Desktop (1024x768)
        workspace.updateViewportMetrics(widthPx = 1024, heightPx = 768, densityScale = 1.0f, smallestWidthDp = 768)
        expect(workspace.isCompactDrawerMode).toBe(false)
        expect(workspace.leftArea.isVisible).toBe(true)
        expect(workspace.rightArea.isVisible).toBe(true)

    }


    it("testDockWorkspaceCompactMobileAndNarrowViewportOffCanvasDrawersAndEdgeSwipes") {

        val fragment = DockWorkspaceFragment()
        fragment.performCreate(null)
        val workspace = fragment.dockWorkspace

        workspace.addDockPanel(DockPanel("left-panel", "Tools"), DockPosition.LEFT)
        workspace.addDockPanel(DockPanel("right-panel", "Inspector"), DockPosition.RIGHT)
        workspace.addDockPanel(DockPanel("top-panel", "Ribbon"), DockPosition.TOP)
        workspace.addDockPanel(DockPanel("bottom-panel", "Timeline"), DockPosition.BOTTOM)

        // Switch to small-screen mobile / narrow viewport (390x844, smallestWidthDp = 390)
        fragment.onConfigurationChanged(
            WindowConfiguration(widthPx = 390, heightPx = 844, smallestScreenWidthDp = 390, densityScale = 1.0f)
        )
        expect(workspace.isCompactDrawerMode).toBe(true)
        expect(fragment.isCompactDrawerMode).toBe(true)
        expect(workspace.activeMobileDrawerPosition).toBeNull()
        expect(workspace.leftArea.isVisible).toBe(false)
        expect(workspace.leftArea.style.transform).toEqual(CssTransform.translate(x = CssLength.percent(-100f)))
        expect(workspace.rightArea.isVisible).toBe(false)
        expect(workspace.rightArea.style.transform).toEqual(CssTransform.translate(x = CssLength.PERCENT_100))
        expect(workspace.topArea.isVisible).toBe(false)
        expect(workspace.topArea.style.transform).toEqual(CssTransform.translate(x = CssLength.ZERO, y = CssLength.percent(-100f)))
        expect(workspace.bottomArea.isVisible).toBe(false)
        expect(workspace.bottomArea.style.transform).toEqual(CssTransform.translate(x = CssLength.ZERO, y = CssLength.PERCENT_100))
        expect(workspace.mobileDrawerScrim.isVisible).toBe(false)

        // Edge handles should be visible when no drawer is open
        expect(workspace.leftEdgeHandle.isVisible).toBe(true)
        expect(workspace.rightEdgeHandle.isVisible).toBe(true)
        expect(workspace.topEdgeHandle.isVisible).toBe(true)
        expect(workspace.bottomEdgeHandle.isVisible).toBe(true)

        // 1. Edge-swipe from LEFT edge (startX = 8f <= 28px detection zone)
        val startedLeft = workspace.beginEdgeSwipe(8f, 400f)
        expect(startedLeft).toEqual(DockPosition.LEFT)
        val midLeftFraction = workspace.updateEdgeSwipe(140f, 400f)
        expect(midLeftFraction > 0.3f).toBe(true)
        expect(workspace.leftArea.isVisible).toBe(true)
        expect(workspace.endEdgeSwipe()).toBe(true)
        expect(workspace.activeMobileDrawerPosition).toEqual(DockPosition.LEFT)
        expect(workspace.activeMobileDrawerOpenFraction).toEqual(1f)
        expect(workspace.leftArea.isVisible).toBe(true)
        expect(workspace.leftArea.style.transform).toEqual(CssTransform.translate(CssLength.ZERO, CssLength.ZERO))
        expect(workspace.mobileDrawerScrim.isVisible).toBe(true)

        // Tapping the main workspace in compact mode closes the open LEFT drawer
        expect(workspace.tapMainWorkspaceInCompactMode()).toBe(true)
        expect(workspace.activeMobileDrawerPosition).toBeNull()
        expect(workspace.activeMobileDrawerOpenFraction).toEqual(0f)
        expect(workspace.leftArea.isVisible).toBe(false)
        expect(workspace.mobileDrawerScrim.isVisible).toBe(false)

        // 2. Edge-swipe from RIGHT edge (startX = 385f >= 390 - 28)
        val startedRight = workspace.beginEdgeSwipe(385f, 400f)
        expect(startedRight).toEqual(DockPosition.RIGHT)
        workspace.updateEdgeSwipe(200f, 400f)
        expect(workspace.endEdgeSwipe()).toBe(true)
        expect(workspace.activeMobileDrawerPosition).toEqual(DockPosition.RIGHT)
        expect(workspace.rightArea.isVisible).toBe(true)

        // Tapping the scrim closes the open RIGHT drawer
        workspace.mobileDrawerScrim.onClick?.invoke()
        expect(workspace.activeMobileDrawerPosition).toBeNull()
        expect(workspace.rightArea.isVisible).toBe(false)

        // 3. Edge-swipe from TOP edge (startY = 10f <= 28px)
        val startedTop = workspace.beginEdgeSwipe(195f, 10f)
        expect(startedTop).toEqual(DockPosition.TOP)
        workspace.updateEdgeSwipe(195f, 180f)
        expect(workspace.endEdgeSwipe()).toBe(true)
        expect(workspace.activeMobileDrawerPosition).toEqual(DockPosition.TOP)
        expect(workspace.topArea.isVisible).toBe(true)

        // Swiping back toward the TOP edge closes the open drawer
        workspace.beginEdgeSwipe(195f, 180f)
        workspace.updateEdgeSwipe(195f, 10f)
        expect(workspace.endEdgeSwipe()).toBe(false)
        expect(workspace.activeMobileDrawerPosition).toBeNull()
        expect(workspace.topArea.isVisible).toBe(false)

        // 4. Edge-swipe from BOTTOM edge (startY = 838f >= 844 - 28) and openMobileDockDrawer
        val startedBottom = workspace.beginEdgeSwipe(195f, 838f)
        expect(startedBottom).toEqual(DockPosition.BOTTOM)
        workspace.updateEdgeSwipe(195f, 650f)
        expect(workspace.endEdgeSwipe()).toBe(true)
        expect(workspace.activeMobileDrawerPosition).toEqual(DockPosition.BOTTOM)
        expect(workspace.bottomArea.isVisible).toBe(true)

        // Pressing Back on DockWorkspaceFragment closes the open drawer and returns true
        expect(fragment.onBackPressed()).toBe(true)
        expect(fragment.activeMobileDrawerPosition).toBeNull()
        expect(workspace.bottomArea.isVisible).toBe(false)

        // Explicit openMobileDockDrawer for all 4 sides
        for (pos in listOf(DockPosition.LEFT, DockPosition.RIGHT, DockPosition.TOP, DockPosition.BOTTOM)) {
            expect(fragment.openMobileDockDrawer(pos)).toBe(true)
            expect(fragment.activeMobileDrawerPosition).toEqual(pos)
            expect(workspace.areaForPosition(pos).isVisible).toBe(true)
            expect(fragment.closeMobileDockDrawer()).toBe(true)
            expect(fragment.activeMobileDrawerPosition).toBeNull()
        }

        // Policy override check
        workspace.mobileDrawerPolicy = DockMobileDrawerPolicy.DISABLED
        expect(workspace.isCompactDrawerMode).toBe(false)
        workspace.mobileDrawerPolicy = DockMobileDrawerPolicy.ALWAYS_ENABLED
        expect(workspace.isCompactDrawerMode).toBe(true)

    }


    it("testHybridColumnLayoutDefaultsToDisabledFullscreen") {

        val layout = HybridColumnLayout()
        expect(layout.fullscreenPolicy).toEqual(HybridFullscreenPolicy.DISABLED)
        expect(layout.fullscreenController).toBeNull()
        expect(layout.isFullscreen).toBe(false)

        layout.addColumn("player", "Player", component = Container("div"))
        layout.addColumn("playlist", "Playlist", component = Container("div"))

        // Rotating a phone to landscape when fullscreenPolicy is DISABLED must NEVER trigger fullscreen
        layout.updateViewport(viewportWidthDp = 844, viewportHeightDp = 390, smallestScreenWidthDp = 390, isMobileTarget = true)
        expect(layout.isFullscreen).toBe(false)
        expect(layout.layoutMode).toEqual(HybridLayoutMode.SINGLE)

        // HybridColumnFragment also defaults to DISABLED
        val fragment = HybridColumnFragment()
        expect(fragment.fullscreenPolicy).toEqual(HybridFullscreenPolicy.DISABLED)
        expect(fragment.fullscreenController).toBeNull()

    }


    it("testHybridColumnLayoutPinFirstColumnTopAndSecondaryTabs") {

        val layout = HybridColumnLayout(
            foldMode = HybridFoldMode.PIN_FIRST_COLUMN_TOP,
            tabPlacement = HybridTabPlacement.TOP_TABS
        )
        val col0 = Container("div", "video-player")
        val col1 = Container("div", "episodes-list")
        layout.addColumn(
            HybridColumnSpec(id = "video", title = "Video", colMd = 7, compactAspectRatio = 16f / 9f),
            col0
        )
        layout.addColumn(
            HybridColumnSpec(id = "episodes", title = "Episodes", colMd = 5),
            col1
        )

        // Wide desktop / tablet landscape -> COLUMNS mode
        layout.updateViewport(viewportWidthDp = 1024, viewportHeightDp = 768, smallestScreenWidthDp = 768)
        expect(layout.layoutMode).toEqual(HybridLayoutMode.COLUMNS)
        expect(layout.inColumnMode).toBe(true)
        expect(layout.columnsRow.isVisible).toBe(true)
        expect(layout.singleStack.isVisible).toBe(false)
        expect(col0.isVisible).toBe(true)
        expect(col1.isVisible).toBe(true)

        // Small-screen mobile portrait (2 columns) -> SINGLE mode with col0 pinned top and col1 below (no tabs needed)
        layout.updateViewport(viewportWidthDp = 360, viewportHeightDp = 800, smallestScreenWidthDp = 360)
        expect(layout.layoutMode).toEqual(HybridLayoutMode.SINGLE)
        expect(layout.inColumnMode).toBe(false)
        expect(layout.singleStack.isVisible).toBe(true)
        expect(col0.isVisible).toBe(true)
        expect(col1.isVisible).toBe(true)
        expect(layout.topTabBar.isVisible).toBe(false)
        expect(col0.style.height?.resolvePx()?.toInt()).toEqual(203) // 360 / (16/9) = 202.5 -> 203

        // Add a 3rd column -> secondary columns (1..2) collapse into tabs below pinned col0
        val col2 = Container("div", "comments-panel")
        layout.addColumn(HybridColumnSpec(id = "comments", title = "Comments", colMd = 4), col2)
        expect(layout.layoutMode).toEqual(HybridLayoutMode.SINGLE)
        expect(col0.isVisible).toBe(true)
        expect(layout.topTabBar.isVisible).toBe(true)
        expect(layout.activeTabColumnId).toEqual("episodes")
        expect(col1.isVisible).toBe(true)
        expect(col2.isVisible).toBe(false)

        expect(layout.selectTab("comments")).toBe(true)
        expect(layout.activeTabColumnId).toEqual("comments")
        expect(col1.isVisible).toBe(false)
        expect(col2.isVisible).toBe(true)

    }


    it("testHybridColumnLayoutCollapseSecondaryAndCollapseAllColumnsToTabs") {

        // 1. COLLAPSE_SECONDARY_COLUMNS_TO_TABS
        val secLayout = HybridColumnLayout(
            foldMode = HybridFoldMode.COLLAPSE_SECONDARY_COLUMNS_TO_TABS,
            tabPlacement = HybridTabPlacement.BOTTOM_NAV
        )
        val primary = Container("div", "primary")
        val secA = Container("div", "sec-a")
        val secB = Container("div", "sec-b")
        secLayout.addColumn("primary", "Primary", component = primary)
        secLayout.addColumn("secA", "Sec A", component = secA)
        secLayout.addColumn("secB", "Sec B", component = secB)

        secLayout.updateViewport(viewportWidthDp = 390, viewportHeightDp = 844, smallestScreenWidthDp = 390)
        expect(secLayout.layoutMode).toEqual(HybridLayoutMode.SINGLE)
        expect(primary.isVisible).toBe(true)
        expect(secLayout.bottomNavBar.isVisible).toBe(true)
        expect(secLayout.topTabBar.isVisible).toBe(false)
        expect(secLayout.activeTabColumnId).toEqual("secA")
        expect(secA.isVisible).toBe(true)
        expect(secB.isVisible).toBe(false)

        // 2. COLLAPSE_ALL_COLUMNS_TO_TABS (Episode-Caster MusicScreen pattern)
        val allTabsLayout = HybridColumnLayout(
            foldMode = HybridFoldMode.COLLAPSE_ALL_COLUMNS_TO_TABS,
            tabPlacement = HybridTabPlacement.TOP_TABS
        )
        val visualizer = Container("div", "visualizer")
        val queue = Container("div", "queue")
        val lyrics = Container("div", "lyrics")
        allTabsLayout.addColumn("visualizer", "Visualizer", component = visualizer)
        allTabsLayout.addColumn("queue", "Queue", component = queue)
        allTabsLayout.addColumn("lyrics", "Lyrics", component = lyrics)

        // In SINGLE mode (e.g., phone portrait or tablet portrait), ALL columns (0..2) are in tabs
        allTabsLayout.updateViewport(viewportWidthDp = 400, viewportHeightDp = 820, smallestScreenWidthDp = 400)
        expect(allTabsLayout.layoutMode).toEqual(HybridLayoutMode.SINGLE)
        expect(allTabsLayout.topTabBar.isVisible).toBe(true)
        expect(allTabsLayout.topTabBar.entries.size).toEqual(3)
        expect(allTabsLayout.selectTab("visualizer")).toBe(true)
        expect(allTabsLayout.activeTabColumnId).toEqual("visualizer")
        expect(visualizer.isVisible).toBe(true)
        expect(queue.isVisible).toBe(false)
        expect(lyrics.isVisible).toBe(false)

        // Transitioning to COLUMNS mode (tablet landscape / desktop) promotes Column 0 ("visualizer")
        // into the dedicated left column and automatically selects Column 1 ("queue") in the right-hand tab bar!
        allTabsLayout.updateViewport(viewportWidthDp = 1024, viewportHeightDp = 768, smallestScreenWidthDp = 768)
        expect(allTabsLayout.layoutMode).toEqual(HybridLayoutMode.COLUMNS)
        expect(visualizer.isVisible).toBe(true)
        expect(allTabsLayout.activeTabColumnId).toEqual("queue")
        expect(allTabsLayout.topTabBar.entries.size).toEqual(2)
        expect(queue.isVisible).toBe(true)
        expect(lyrics.isVisible).toBe(false)

    }


    it("testHybridColumnLayoutStackVertical") {

        val stackLayout = HybridColumnLayout(foldMode = HybridFoldMode.STACK_VERTICAL)
        val c1 = Container("div", "c1")
        val c2 = Container("div", "c2")
        val c3 = Container("div", "c3")
        stackLayout.addColumn(HybridColumnSpec("c1", "C1", compactHeightPx = 180), c1)
        stackLayout.addColumn(HybridColumnSpec("c2", "C2"), c2)
        stackLayout.addColumn(HybridColumnSpec("c3", "C3"), c3)

        stackLayout.updateViewport(viewportWidthDp = 375, viewportHeightDp = 812, smallestScreenWidthDp = 375)
        expect(stackLayout.layoutMode).toEqual(HybridLayoutMode.SINGLE)
        expect(stackLayout.topTabBar.isVisible).toBe(false)
        expect(stackLayout.bottomNavBar.isVisible).toBe(false)
        expect(c1.isVisible).toBe(true)
        expect(c2.isVisible).toBe(true)
        expect(c3.isVisible).toBe(true)
        expect(c1.style.height?.resolvePx()?.toInt()).toEqual(180)

    }


    it("testDynamicFullscreenControllerOptInPhoneVsTabletBehavior") {

        val fragment = HybridColumnFragment()
        val playerCol = Container("div", "player")
        val listCol = Container("div", "list")
        fragment.addColumn("player", "Player", component = playerCol)
        fragment.addColumn("list", "List", component = listCol)
        fragment.performCreate(null)

        // Opt in to AUTO_PHONE_LANDSCAPE_AND_TABLET_LOCKED
        val controller = fragment.enableDynamicFullscreen(
            HybridFullscreenPolicy.AUTO_PHONE_LANDSCAPE_AND_TABLET_LOCKED
        )
        expect(fragment.fullscreenController).toBeNotNull()
        expect(controller.isEnabled).toBe(true)

        // 1. Small-screen mobile phone (smallestScreenWidthDp = 390 < 600):
        // Portrait -> SINGLE mode, not fullscreen
        fragment.hybridColumnLayout.updateViewport(
            viewportWidthDp = 390,
            viewportHeightDp = 844,
            smallestScreenWidthDp = 390,
            isMobileTarget = true
        )
        expect(controller.isTablet).toBe(false)
        expect(controller.isFullscreen).toBe(false)
        expect(fragment.layoutMode).toEqual(HybridLayoutMode.SINGLE)

        // Rotate phone to Landscape (844x390, smallestScreenWidthDp = 390) -> auto-enters FULLSCREEN
        fragment.hybridColumnLayout.updateViewport(
            viewportWidthDp = 844,
            viewportHeightDp = 390,
            smallestScreenWidthDp = 390,
            isMobileTarget = true
        )
        expect(controller.isFullscreen).toBe(true)
        expect(controller.requestedScreenOrientation).toEqual("USER")
        expect(fragment.layoutMode).toEqual(HybridLayoutMode.FULLSCREEN)
        expect(playerCol.isVisible).toBe(true)
        expect(listCol.isVisible).toBe(false)

        // Rotate phone back to Portrait (390x844) -> auto-exits FULLSCREEN back to SINGLE
        fragment.hybridColumnLayout.updateViewport(
            viewportWidthDp = 390,
            viewportHeightDp = 844,
            smallestScreenWidthDp = 390,
            isMobileTarget = true
        )
        expect(controller.isFullscreen).toBe(false)
        expect(fragment.layoutMode).toEqual(HybridLayoutMode.SINGLE)

        // 2. Tablet (smallestScreenWidthDp = 768 >= 600):
        // Landscape rotation uses COLUMNS mode without forcing fullscreen
        fragment.hybridColumnLayout.updateViewport(
            viewportWidthDp = 1024,
            viewportHeightDp = 768,
            smallestScreenWidthDp = 768,
            isMobileTarget = true
        )
        expect(controller.isTablet).toBe(true)
        expect(controller.isFullscreen).toBe(false)
        expect(fragment.layoutMode).toEqual(HybridLayoutMode.COLUMNS)

        // Tablet portrait rotation switches to SINGLE mode without forcing fullscreen
        fragment.hybridColumnLayout.updateViewport(
            viewportWidthDp = 768,
            viewportHeightDp = 1024,
            smallestScreenWidthDp = 768,
            isMobileTarget = true
        )
        expect(controller.isFullscreen).toBe(false)
        expect(fragment.layoutMode).toEqual(HybridLayoutMode.SINGLE)

        // Explicit fullscreen on tablet locks orientation to "LANDSCAPE"
        controller.setFullscreen(true)
        expect(controller.isFullscreen).toBe(true)
        expect(controller.requestedScreenOrientation).toEqual("LANDSCAPE")
        expect(fragment.layoutMode).toEqual(HybridLayoutMode.FULLSCREEN)

        // Pressing Back on HybridColumnFragment exits fullscreen and unlocks orientation to "UNSPECIFIED"
        expect(fragment.onBackPressed()).toBe(true)
        expect(controller.isFullscreen).toBe(false)
        expect(controller.requestedScreenOrientation).toEqual("UNSPECIFIED")
        expect(fragment.layoutMode).toEqual(HybridLayoutMode.SINGLE)

    }


    it("testHybridSplitNavigationLayoutAndFragment") {

        val fragment = HybridSplitNavigationFragment(initialInColumnMode = false)
        val moviesView = Container("div", "movies-view")
        val showsView = Container("div", "shows-view")
        val musicView = Container("div", "music-view")

        fragment.addSection("movies", "Movies", icon = "movie", content = moviesView)
        fragment.addSection("shows", "TV Shows", icon = "tv", badge = "4", content = showsView)
        fragment.addSection("music", "Music", icon = "music", content = musicView)
        fragment.performCreate(null)

        val layout = fragment.splitNavigationLayout
        expect(fragment.selectedSectionId).toEqual("movies")
        expect(fragment.inColumnMode).toBe(false)
        expect(layout.topTabLayout.isVisible).toBe(false)
        expect(layout.bottomNavigationBar.isVisible).toBe(true)

        // Select "shows" in compact bottom-nav mode
        expect(fragment.selectSection("shows")).toBe(true)
        expect(fragment.selectedSectionId).toEqual("shows")
        expect(layout.contentHost.children.firstOrNull()).toEqual(showsView)

        // Switch to wide column mode (1200x800) -> topTabLayout becomes visible, bottomNavigationBar hides,
        // and selectedSectionId ("shows") is preserved!
        fragment.onResize(1200, 800)
        expect(fragment.inColumnMode).toBe(true)
        expect(layout.topTabLayout.isVisible).toBe(true)
        expect(layout.bottomNavigationBar.isVisible).toBe(false)
        expect(fragment.selectedSectionId).toEqual("shows")
        expect(layout.contentHost.children.firstOrNull()).toEqual(showsView)

        // Switch back to compact mode (390x844) -> bottomNavigationBar becomes visible, preserving selection
        fragment.onResize(390, 844)
        expect(fragment.inColumnMode).toBe(false)
        expect(layout.topTabLayout.isVisible).toBe(false)
        expect(layout.bottomNavigationBar.isVisible).toBe(true)
        expect(fragment.selectedSectionId).toEqual("shows")

    }


    it("testCollapsibleBottomDockLayoutAndFragment") {

        val fragment = CollapsibleBottomDockFragment()
        val mainView = Container("div", "main-workspace")
        val miniPlayer = Container("div", "mini-player")
        val expandedQueue = Container("div", "expanded-queue")

        fragment.setMainContent(mainView)
        fragment.setDockContent(miniPlayer, expandedQueue)
        fragment.performCreate(null)

        val layout = fragment.bottomDockLayout
        layout.collapsedHeightPx = 64
        layout.expandedHeightPx = 360

        // Collapse to peek height
        fragment.collapseDock()
        expect(layout.isDockCollapsed).toBe(true)
        expect(layout.isDockCurrentlyVisible).toBe(true)
        expect(layout.bottomDockContainer.style.height?.resolvePx()?.toInt()).toEqual(64)
        expect(layout.expandedSheetSlot.isVisible).toBe(false)

        // Expand to full sheet height
        fragment.expandDock()
        expect(layout.isDockCollapsed).toBe(false)
        expect(layout.bottomDockContainer.style.height?.resolvePx()?.toInt()).toEqual(360)
        expect(layout.expandedSheetSlot.isVisible).toBe(true)

        // Pressing Back when expanded collapses the dock to peek height first and returns true
        expect(fragment.onBackPressed()).toBe(true)
        expect(layout.isDockCollapsed).toBe(true)
        expect(layout.bottomDockContainer.style.height?.resolvePx()?.toInt()).toEqual(64)

        // Pressing Back again when already collapsed returns false
        expect(fragment.onBackPressed()).toBe(false)

        // Auto-hide via suppression reason
        layout.setDockSuppressed("fullscreen", true)
        expect(layout.isDockSuppressed("fullscreen")).toBe(true)
        expect(layout.isDockCurrentlyVisible).toBe(false)
        expect(layout.bottomDockContainer.isVisible).toBe(false)
        layout.setDockSuppressed("fullscreen", false)
        expect(layout.isDockSuppressed("fullscreen")).toBe(false)
        expect(layout.isDockCurrentlyVisible).toBe(true)

        // Auto-hide in COMPACT_FLOATING presentation mode
        fragment.onPresentationModeChanged(WindowPresentationMode.COMPACT_FLOATING)
        expect(layout.isDockCurrentlyVisible).toBe(false)
        fragment.onPresentationModeChanged(WindowPresentationMode.NORMAL)
        expect(layout.isDockCurrentlyVisible).toBe(true)

        // Auto-hide when viewport is wide
        layout.hideInWideViewport = true
        fragment.onResize(1280, 800)
        expect(layout.isWideViewport).toBe(true)
        expect(layout.isDockCurrentlyVisible).toBe(false)
        fragment.onResize(390, 844)
        expect(layout.isWideViewport).toBe(false)
        expect(layout.isDockCurrentlyVisible).toBe(true)

    }


    it("testResponsiveMasterDetailLayoutAndFragment") {

        val fragment = ResponsiveMasterDetailFragment()
        val masterPane = Container("div", "master-list")
        val detailPane = Container("div", "detail-view")
        val inspectorPane = Container("div", "inspector-view")

        fragment.setMasterPane(masterPane, colMd = 4)
        fragment.setDetailPane(detailPane, colMd = 8)
        fragment.setInspectorPane(inspectorPane, colXl = 3)
        fragment.performCreate(null)

        val layout = fragment.masterDetailLayout

        // 1. Extra-wide viewport (1440x900 >= 1200dp) -> 3-pane side-by-side (Master + Detail + Inspector)
        fragment.onResize(1440, 900)
        expect(fragment.isSideBySideMode).toBe(true)
        expect(fragment.isInspectorSideBySide).toBe(true)
        expect(layout.masterHost.isVisible).toBe(true)
        expect(layout.detailHost.isVisible).toBe(true)
        expect(layout.inspectorHost.isVisible).toBe(true)

        // 2. Medium/Wide viewport (900x700, 600..1199dp) -> 2-pane side-by-side (Master + Detail, Inspector hidden inline)
        fragment.onResize(900, 700)
        expect(fragment.isSideBySideMode).toBe(true)
        expect(fragment.isInspectorSideBySide).toBe(false)
        expect(layout.masterHost.isVisible).toBe(true)
        expect(layout.detailHost.isVisible).toBe(true)
        expect(layout.inspectorHost.isVisible).toBe(false)

        // 3. Compact viewport (390x844 < 600dp) -> single-pane drill-down starting on Master
        fragment.onResize(390, 844)
        expect(fragment.isSideBySideMode).toBe(false)
        expect(fragment.isDetailShowingInCompact).toBe(false)
        expect(layout.masterHost.isVisible).toBe(true)
        expect(layout.detailHost.isVisible).toBe(false)
        expect(layout.inspectorHost.isVisible).toBe(false)

        // Drill down into Detail pane
        expect(fragment.openDetailInCompact()).toBe(true)
        expect(fragment.isDetailShowingInCompact).toBe(true)
        expect(layout.masterHost.isVisible).toBe(false)
        expect(layout.detailHost.isVisible).toBe(true)

        // Pressing Back in compact Detail mode navigates back to Master and returns true
        expect(fragment.onBackPressed()).toBe(true)
        expect(fragment.isDetailShowingInCompact).toBe(false)
        expect(layout.masterHost.isVisible).toBe(true)
        expect(layout.detailHost.isVisible).toBe(false)

    }


    it("testAdaptiveNavigationScaffoldAndFragment") {

        val fragment = AdaptiveNavigationScaffoldFragment()
        val homeView = Container("div", "home")
        val searchView = Container("div", "search")
        val libraryView = Container("div", "library")

        fragment.addDestination("home", "Home", icon = "H", content = homeView)
        fragment.addDestination("search", "Search", icon = "S", content = searchView)
        fragment.addDestination("library", "Library", icon = "L", badge = "12", content = libraryView)
        fragment.performCreate(null)

        val scaffold = fragment.scaffold
        expect(fragment.selectedDestinationId).toEqual("home")

        // Select "library"
        expect(fragment.selectDestination("library")).toBe(true)
        expect(fragment.selectedDestinationId).toEqual("library")

        // 1. Compact (< 600dp) -> BOTTOM_NAV
        fragment.onResize(412, 892)
        expect(fragment.activeNavigationKind).toEqual("BOTTOM_NAV")
        expect(scaffold.bottomNavigationBar.isVisible).toBe(true)
        expect(scaffold.navigationRail.isVisible).toBe(false)
        expect(scaffold.sidebar.isVisible).toBe(false)
        expect(fragment.selectedDestinationId).toEqual("library")

        // 2. Medium (600..839dp) -> NAVIGATION_RAIL
        fragment.onResize(720, 1024)
        expect(fragment.activeNavigationKind).toEqual("NAVIGATION_RAIL")
        expect(scaffold.bottomNavigationBar.isVisible).toBe(false)
        expect(scaffold.navigationRail.isVisible).toBe(true)
        expect(scaffold.sidebar.isVisible).toBe(false)
        expect(fragment.selectedDestinationId).toEqual("library")

        // 3. Expanded (>= 840dp) -> SIDEBAR
        fragment.onResize(1280, 800)
        expect(fragment.activeNavigationKind).toEqual("SIDEBAR")
        expect(scaffold.bottomNavigationBar.isVisible).toBe(false)
        expect(scaffold.navigationRail.isVisible).toBe(false)
        expect(scaffold.sidebar.isVisible).toBe(true)
        expect(fragment.selectedDestinationId).toEqual("library")

    }


    it("testResponsiveBentoGridLayoutAndFragment") {

        val fragment = ResponsiveBentoGridFragment()
        fragment.addCard(
            BentoGridItemSpec(id = "hero", title = "Hero", colXs = 12, colMd = 8, colLg = 6, colXl = 6),
            Container("div", "hero-card")
        )
        fragment.addCard(
            BentoGridItemSpec(id = "stats", title = "Stats", colXs = 12, colMd = 4, colLg = 3, colXl = 3),
            Container("div", "stats-card")
        )
        fragment.addCard(
            BentoGridItemSpec(id = "activity", title = "Activity", colXs = 12, colMd = 6, colLg = 3, colXl = 3),
            Container("div", "activity-card")
        )
        fragment.performCreate(null)

        // Extra-wide desktop (1400x900) -> colXl spans (6, 3, 3)
        fragment.onResize(1400, 900)
        expect(fragment.isSingleColumnFeed).toBe(false)
        expect(fragment.activeColumnsForItem("hero")).toEqual(6)
        expect(fragment.activeColumnsForItem("stats")).toEqual(3)
        expect(fragment.activeColumnsForItem("activity")).toEqual(3)

        // Tablet / Medium (768x1024) -> colMd spans (8, 4, 6)
        fragment.onResize(768, 1024)
        expect(fragment.isSingleColumnFeed).toBe(false)
        expect(fragment.activeColumnsForItem("hero")).toEqual(8)
        expect(fragment.activeColumnsForItem("stats")).toEqual(4)
        expect(fragment.activeColumnsForItem("activity")).toEqual(6)

        // Small-screen mobile / Narrow viewport (390x844 < 600dp) -> single-column feed (12, 12, 12)
        fragment.onResize(390, 844)
        expect(fragment.isSingleColumnFeed).toBe(true)
        expect(fragment.activeColumnsForItem("hero")).toEqual(12)
        expect(fragment.activeColumnsForItem("stats")).toEqual(12)
        expect(fragment.activeColumnsForItem("activity")).toEqual(12)

    }


    it("testColumnLayoutColumnContainerColumnSpecAndFragment") {

        val fragment = ColumnLayoutFragment(
            gutter = SpacingScale.S3,
            gutterX = SpacingScale.S2,
            gutterY = SpacingScale.S4,
            rowCols = 1,
            rowColsSm = 2,
            rowColsMd = 3,
            rowColsLg = 4,
            rowColsXl = 6,
            rowColsXxl = 6
        )
        fragment.performCreate(null)

        val container = fragment.columnContainer
        expect(container.hasClass("row")).toBe(true)
        expect(container.hasClass("g-3")).toBe(true)
        expect(container.hasClass("gx-2")).toBe(true)
        expect(container.hasClass("gy-4")).toBe(true)
        expect(container.hasClass("row-cols-1")).toBe(true)
        expect(container.hasClass("row-cols-sm-2")).toBe(true)
        expect(container.hasClass("row-cols-md-3")).toBe(true)
        expect(container.hasClass("row-cols-lg-4")).toBe(true)
        expect(container.hasClass("row-cols-xl-6")).toBe(true)
        expect(container.hasClass("row-cols-xxl-6")).toBe(true)

        val col1 = fragment.addColumn(
            ColumnSpec(
                span = 12,
                sm = 6,
                md = 4,
                lg = 3,
                xl = 2,
                xxl = 2,
                offset = 1,
                offsetMd = 2,
                order = 2,
                orderLg = 1
            ),
            content = Label("Col 1")
        )
        expect(col1.hasClass("col-12")).toBe(true)
        expect(col1.hasClass("col-sm-6")).toBe(true)
        expect(col1.hasClass("col-md-4")).toBe(true)
        expect(col1.hasClass("col-lg-3")).toBe(true)
        expect(col1.hasClass("col-xl-2")).toBe(true)
        expect(col1.hasClass("col-xxl-2")).toBe(true)
        expect(col1.hasClass("offset-1")).toBe(true)
        expect(col1.hasClass("offset-md-2")).toBe(true)
        expect(col1.hasClass("order-2")).toBe(true)
        expect(col1.hasClass("order-lg-1")).toBe(true)

        val autoCol = fragment.addColumn(
            ColumnSpec(autoWidth = true, mdAuto = true),
            content = Label("Auto Col")
        )
        expect(autoCol.hasClass("col-auto")).toBe(true)
        expect(autoCol.hasClass("col-md-auto")).toBe(true)

        // Verify responsive breakpoint cascading
        fragment.onResize(400, 800)
        expect(container.activeBreakpoint).toEqual(ResponsiveBreakpoint.XS)
        expect(col1.spec.resolveSpanForBreakpoint(ResponsiveBreakpoint.XS)).toEqual(12)

        fragment.onResize(800, 600)
        expect(container.activeBreakpoint).toEqual(ResponsiveBreakpoint.MD)
        expect(col1.spec.resolveSpanForBreakpoint(ResponsiveBreakpoint.MD)).toEqual(4)

        fragment.onResize(1440, 900)
        expect(container.activeBreakpoint).toEqual(ResponsiveBreakpoint.XXL)
        expect(col1.spec.resolveSpanForBreakpoint(ResponsiveBreakpoint.XXL)).toEqual(2)

    }


    it("testAdaptiveCardLayoutContainerAndCardLayoutFragmentModes") {

        // 1. CARD_ON_LARGE_SCREENS (default)
        val fragment = CardLayoutFragment(
            cardTitle = "Sign In",
            cardSubtitle = "Continue to workspace",
            cardMode = AdaptiveCardMode.CARD_ON_LARGE_SCREENS,
            cardMaxWidthPx = 480,
            cardBreakpointDp = 600f
        )
        val formContent = Container("div", "login-form")
        fragment.addCardContent(formContent)
        fragment.performCreate(null)

        // Wide screen -> Card active
        fragment.onResize(1280, 800)
        expect(fragment.isCardActive).toBe(true)
        expect(fragment.cardContainer.isVisible).toBe(true)
        expect(fragment.inlineContentStack.isVisible).toBe(false)
        expect(formContent.parent).toEqual(fragment.cardContainer)

        // Narrow screen (< 600dp) -> Inline stack active (no card chrome)
        fragment.onResize(390, 844)
        expect(fragment.isCardActive).toBe(false)
        expect(fragment.cardContainer.isVisible).toBe(false)
        expect(fragment.inlineContentStack.isVisible).toBe(true)
        expect(formContent.parent).toEqual(fragment.inlineContentStack)

        // 2. CARD_ON_SMALL_SCREENS
        val container = AdaptiveCardContainer(
            cardTitle = "Mobile Card",
            cardMode = AdaptiveCardMode.CARD_ON_SMALL_SCREENS,
            cardBreakpointDp = 600f
        )
        val item = Label("Body")
        container.addContent(item)

        container.updateViewport(390f, 844f, 390)
        expect(container.isCardActive).toBe(true)
        expect(container.cardContainer.isVisible).toBe(true)

        container.updateViewport(1280f, 800f, 800)
        expect(container.isCardActive).toBe(false)
        expect(container.inlineContentStack.isVisible).toBe(true)

        // 3. ALWAYS_CARD
        container.cardMode = AdaptiveCardMode.ALWAYS_CARD
        container.updateViewport(390f, 844f, 390)
        expect(container.isCardActive).toBe(true)
        container.updateViewport(1280f, 800f, 800)
        expect(container.isCardActive).toBe(true)

    }


    it("testSplitPaneLayoutContainerAndFragment") {

        val splitFragment = SplitPaneFragment(
            orientation = Orientation.HORIZONTAL,
            dividerPosition = 0.35f
        )
        val left = Container("div", "left-pane")
        val right = Container("div", "right-pane")
        splitFragment.setPanes(left, right)
        splitFragment.performCreate(null)

        val splitPane: SplitPane = splitFragment.splitPane
        expect(splitPane.orientation).toEqual(Orientation.HORIZONTAL)
        expect(splitPane.dividerPosition).toEqual(0.35f)
        expect(splitPane.firstPane).toEqual(left)
        expect(splitPane.secondPane).toEqual(right)
        expect(splitPane.hasClass("gui-split-pane-horizontal")).toBe(true)

        splitFragment.orientation = Orientation.VERTICAL
        splitFragment.dividerPosition = 0.6f
        expect(splitPane.orientation).toEqual(Orientation.VERTICAL)
        expect(splitPane.dividerPosition).toEqual(0.6f)
        expect(splitPane.hasClass("gui-split-pane-vertical")).toBe(true)

    }


    it("testCollapsiblePanelLayoutContainerAccordionAndFragment") {

        val panelFragment = CollapsiblePanelFragment(title = "Advanced Settings", expanded = true)
        val body = Container("div", "settings-body")
        panelFragment.setContent(body)
        panelFragment.performCreate(null)

        val panel: CollapsiblePanel = panelFragment.collapsiblePanel
        expect(panel.title).toEqual("Advanced Settings")
        expect(panel.isExpanded).toBe(true)
        expect(panel.bodyContainer.isVisible).toBe(true)
        expect(panel.hasClass("show")).toBe(true)

        panelFragment.toggle()
        expect(panel.isExpanded).toBe(false)
        expect(panel.bodyContainer.isVisible).toBe(false)
        expect(panel.hasClass("collapsed")).toBe(true)

        // Accordion single-expanded behavior
        val accordion = Accordion(allowMultipleExpanded = false)
        val item1 = AccordionItem("s1", "Section 1", expanded = true)
        val item2 = AccordionItem("s2", "Section 2", expanded = false)
        accordion.addItem(item1).addItem(item2)

        expect(item1.isExpanded).toBe(true)
        expect(item2.isExpanded).toBe(false)

        item2.isExpanded = true
        expect(item1.isExpanded).toBe(false)
        expect(item2.isExpanded).toBe(true)

    }


    it("testVStackHStackConstraintsAndHybridSmallScreen16x9WithBottomTabs") {

        val vstack = VStack(gapPx = 0)
        val topVideo = Container("div", "video-pane")
        val bottomTabs = Container("div", "tab-container")
        vstack.addChild(topVideo, StackConstraint.ASPECT_16_9)
        vstack.addChild(bottomTabs, StackConstraint.EXPAND)

        val videoConstraint = vstack.getChildConstraint(topVideo)
        expect(videoConstraint).toBeNotNull(); if (videoConstraint == null) throw AssertionError("Expected videoConstraint to be non-null")
        expect(videoConstraint.weight).toEqual(0f)
        expect(videoConstraint.flexShrink).toEqual(0f)
        expect(topVideo.style.aspectRatio?.numericRatio).toEqual(16f / 9f)

        val tabsConstraint = vstack.getChildConstraint(bottomTabs)
        expect(tabsConstraint).toBeNotNull(); if (tabsConstraint == null) throw AssertionError("Expected tabsConstraint to be non-null")
        expect(tabsConstraint.weight).toEqual(1f)
        expect(vstack.getChildWeight(bottomTabs)).toEqual(1f)
        expect(bottomTabs.style.flexGrow).toEqual(1f)
        expect(bottomTabs.style.minHeight?.resolvePx()?.toInt()).toEqual(0)

        val hstack = HStack(gapPx = 12)
        val leftCol = Container("div", "left-col")
        val rightCol = Container("div", "right-col")
        hstack.addChild(leftCol, 1.8f)
        hstack.addChild(rightCol, 1.0f)
        expect(hstack.getChildWeight(leftCol)).toEqual(1.8f)
        expect(hstack.getChildWeight(rightCol)).toEqual(1.0f)

        // HybridColumnLayout in SINGLE mode applies 16:9 constraint to pinned top column and expanding weight to tab container
        val hybrid = HybridColumnLayout(foldMode = HybridFoldMode.PIN_FIRST_COLUMN_TOP)
        val playerPane = Container("div", "player-pane")
        val splitNav = HybridSplitNavigationContainer(inColumnMode = false)
        splitNav.addSection("queue", "Queue", content = Container("div", "queue-list"))
        splitNav.addSection("shows", "Shows", content = Container("div", "shows-list"))
        hybrid.addColumn(
            id = "player",
            title = "Player",
            weight = 1.8f,
            colMd = 7,
            compactAspectRatio = 16f / 9f,
            component = playerPane
        )
        hybrid.addColumn(
            id = "library",
            title = "Library",
            weight = 1.0f,
            colMd = 5,
            component = splitNav
        )

        // Small screen (480x800)
        hybrid.updateViewport(viewportWidthDp = 480, viewportHeightDp = 800, smallestScreenWidthDp = 480)
        expect(hybrid.layoutMode).toEqual(HybridLayoutMode.SINGLE)
        val pinnedConstraint = hybrid.singleStack.getChildConstraint(playerPane)
        expect(pinnedConstraint).toBeNotNull(); if (pinnedConstraint == null) throw AssertionError("Expected pinnedConstraint to be non-null")
        expect(pinnedConstraint.weight).toEqual(0f)
        expect(playerPane.style.aspectRatio?.numericRatio).toEqual(16f / 9f)

        val libraryConstraint = hybrid.singleStack.getChildConstraint(splitNav)
        expect(libraryConstraint).toBeNotNull(); if (libraryConstraint == null) throw AssertionError("Expected libraryConstraint to be non-null")
        expect(libraryConstraint.weight).toEqual(1f)
        expect(splitNav.style.flexGrow).toEqual(1f)
        expect(splitNav.topTabLayout.isVisible).toBe(false)
        expect(splitNav.bottomNavigationBar.isVisible).toBe(true)

        // Web breakpoint check: < 768 is SINGLE, >= 768 is COLUMNS regardless of viewportHeightDp
        val spec = HybridBreakpointSpec.DEFAULT
        expect(spec.shouldUseWideColumns(viewportWidthDp = 500, viewportHeightDp = 900, backendTarget = BackendTarget.Web)).toBe(false)
        expect(spec.shouldUseWideColumns(viewportWidthDp = 900, viewportHeightDp = 500, backendTarget = BackendTarget.Web)).toBe(true)

    }


    it("testHybridColumnLayoutClearsFlexGrowInColumnsMode") {

        val hybrid = HybridColumnLayout(foldMode = HybridFoldMode.PIN_FIRST_COLUMN_TOP)
        val col0 = Container("div", "media-column").apply {
            bootstrap.flexGrow = com.nexustools.genericui.enums.bootstrap.BootstrapFlexGrow.GROW_1
            addClass("flex-grow-1")
            addClass("w-100")
        }
        val col1 = Container("div", "library-column").apply {
            bootstrap.flexGrow = com.nexustools.genericui.enums.bootstrap.BootstrapFlexGrow.GROW_1
            addClass("flex-grow-1")
            addClass("w-100")
        }
        hybrid.addColumn(id = "media", title = "Media", weight = 1.8f, colMd = 7, component = col0)
        hybrid.addColumn(id = "library", title = "Library", weight = 1.0f, colMd = 5, component = col1)

        // Transition to wide COLUMNS mode (1280x800)
        hybrid.updateViewport(viewportWidthDp = 1280, viewportHeightDp = 800, smallestScreenWidthDp = 800)
        expect(hybrid.layoutMode).toEqual(HybridLayoutMode.COLUMNS)
        expect(col0.bootstrap.flexGrow).toBeNull()
        expect(col0.hasClass("flex-grow-1")).toBe(false)
        expect(col0.hasClass("w-100")).toBe(false)
        expect(col1.bootstrap.flexGrow).toBeNull()
        expect(col1.hasClass("flex-grow-1")).toBe(false)
        expect(col1.hasClass("w-100")).toBe(false)
        expect(hybrid.columnsRow.getChildWeight(col0)).toEqual(1.8f)
        expect(hybrid.columnsRow.getChildWeight(col1)).toEqual(1.0f)

    }


    it("testTabContainerAndHybridSplitNavigationWithFiveContentTabsAndButtonTab") {

        var searchClickedCount = 0
        val splitNav = HybridSplitNavigationContainer(inColumnMode = true)
        val moviesPane = Container("div", "movies-pane")
        val showsPane = Container("div", "shows-pane")
        val musicPane = Container("div", "music-pane")
        val radioPane = Container("div", "radio-pane")
        val podcastsPane = Container("div", "podcasts-pane")

        splitNav.addSection("movies", "Movies", icon = "bi-film", content = moviesPane)
        splitNav.addSection("shows", "TV Shows", icon = "bi-tv", content = showsPane)
        splitNav.addSection("music", "Music", icon = "bi-music-note-beamed", content = musicPane)
        splitNav.addSection("radio", "Radio", icon = "bi-broadcast", content = radioPane)
        splitNav.addSection("podcasts", "Podcast", icon = "bi-mic", content = podcastsPane)
        splitNav.addButtonSection("search", "Search", icon = "bi-search") {
            searchClickedCount += 1
        }

        val tabContainer = splitNav.topTabLayout
        expect(tabContainer.entries.size).toEqual(6)
        // All 6 tab headers must be visible
        for (i in 0 until 6) {
            expect(tabContainer.entries[i].tab.isVisible).toBe(true)
        }
        // Only the active tab (index 0) content slot in tabContainer is visible; unselected tab slots are hidden
        expect(tabContainer.entries[0].content?.isVisible == true).toBe(true)
        for (i in 1..4) {
            expect(tabContainer.entries[i].content?.isVisible == true).toBe(false)
        }
        expect(tabContainer.entries[5].content).toBeNull()
        expect(tabContainer.entries[5].tab.isSelectable).toBe(false)
        expect(splitNav.contentHost.children).toEqual(listOf<com.nexustools.genericui.core.AbstractComponent>(moviesPane))

        // Clicking or selecting the ButtonTab invokes onClick without changing the active content tab
        expect(tabContainer.selectTab("search")).toBe(false)
        expect(searchClickedCount).toEqual(1)
        expect(tabContainer.selectedIndex).toEqual(0)
        expect(splitNav.selectedSectionId).toEqual("movies")

        // Selecting each of the 5 content tabs updates visibility and selectedIndex
        expect(splitNav.selectSection("podcasts")).toBe(true)
        expect(tabContainer.selectedIndex).toEqual(4)
        expect(tabContainer.entries[0].content?.isVisible == true).toBe(false)
        expect(tabContainer.entries[4].content?.isVisible == true).toBe(true)
        expect(splitNav.contentHost.children).toEqual(listOf<com.nexustools.genericui.core.AbstractComponent>(podcastsPane))

        // Clicking ButtonTab via selectedIndex setter keeps "podcasts" (index 4) selected
        tabContainer.selectedIndex = 5
        expect(searchClickedCount).toEqual(2)
        expect(tabContainer.selectedIndex).toEqual(4)
        expect(tabContainer.entries[4].content?.isVisible == true).toBe(true)
        expect(splitNav.contentHost.children).toEqual(listOf<com.nexustools.genericui.core.AbstractComponent>(podcastsPane))

    }


    it("testHybridSplitNavigationTopTabIconPlacementPropagatesToExistingAndNewSections") {

        val splitNav = HybridSplitNavigationContainer(inColumnMode = true)
        splitNav.addSection("queue", "Queue", icon = "bi-list", content = Container("div", "q-pane"))
        splitNav.addButtonSection("music", "Music", icon = "bi-music-note") {}

        expect(splitNav.topTabIconPlacement).toEqual(com.nexustools.genericui.component.tabs.TabIconPlacement.START)
        splitNav.topTabLayout.entries.forEach { entry ->
            expect(entry.tab.iconPlacement).toEqual(com.nexustools.genericui.component.tabs.TabIconPlacement.START)
        }

        splitNav.topTabIconPlacement = com.nexustools.genericui.component.tabs.TabIconPlacement.TOP
        splitNav.addSection("playlists", "Playlists", icon = "bi-collection", content = Container("div", "p-pane"))
        splitNav.addButtonSection("exit", "Exit", icon = "bi-x") {}

        expect(splitNav.topTabLayout.entries.size).toEqual(4)
        splitNav.topTabLayout.entries.forEach { entry ->
            expect(entry.tab.iconPlacement).toEqual(com.nexustools.genericui.component.tabs.TabIconPlacement.TOP)
        }

        splitNav.topTabIconPlacement = com.nexustools.genericui.component.tabs.TabIconPlacement.START
        splitNav.topTabLayout.entries.forEach { entry ->
            expect(entry.tab.iconPlacement).toEqual(com.nexustools.genericui.component.tabs.TabIconPlacement.START)
        }

    }


    it("testAdaptiveCardLayoutUnknownViewportAndDensityConversion") {

        val largeScreenCard = AdaptiveCardContainer(
            cardTitle = "Connect",
            cardMode = AdaptiveCardMode.CARD_ON_LARGE_SCREENS,
            cardBreakpointDp = 600f
        )
        expect(largeScreenCard.layout.isViewportKnown).toBe(false)
        expect(largeScreenCard.isCardActive).toBe(false)
        expect(largeScreenCard.inlineContentStack.isVisible).toBe(true)

        val smallScreenCard = AdaptiveCardContainer(
            cardTitle = "Compact",
            cardMode = AdaptiveCardMode.CARD_ON_SMALL_SCREENS,
            cardBreakpointDp = 600f
        )
        expect(smallScreenCard.layout.isViewportKnown).toBe(false)
        expect(smallScreenCard.isCardActive).toBe(false)

        val alwaysCard = AdaptiveCardContainer(
            cardTitle = "Always",
            cardMode = AdaptiveCardMode.ALWAYS_CARD,
            cardBreakpointDp = 600f
        )
        expect(alwaysCard.layout.isViewportKnown).toBe(false)
        expect(alwaysCard.isCardActive).toBe(true)

        // High-DPI mobile phone: 1440x3120 px at 3.75x density == 384x832 dp (< 600dp breakpoint)
        largeScreenCard.onConfigurationChanged(
            WindowConfiguration(
                widthPx = 1440,
                heightPx = 3120,
                densityScale = 3.75f,
                smallestScreenWidthDp = 384
            )
        )
        expect(largeScreenCard.layout.isViewportKnown).toBe(true)
        expect(largeScreenCard.isCardActive).toBe(false)

        // Subsequent pixel onResize(1440, 3120) must divide by cached densityScale (3.75f -> 384dp), NOT treat px as dp!
        largeScreenCard.onResize(1440, 3120)
        expect(largeScreenCard.isCardActive).toBe(false)

        // Desktop window configuration (1440x900 px at 1.0x density == 1440x900 dp >= 600dp)
        largeScreenCard.onConfigurationChanged(
            WindowConfiguration(
                widthPx = 1440,
                heightPx = 900,
                densityScale = 1f,
                smallestScreenWidthDp = 900
            )
        )
        expect(largeScreenCard.isCardActive).toBe(true)
        largeScreenCard.onResize(1280, 800)
        expect(largeScreenCard.isCardActive).toBe(true)

    }


    it("testFormInputLabelConstructorsAndProperties") {

        val textField = TextField(value = "https://example.org", placeholder = "Enter URL", label = "Server URL")
        expect(textField.label).toEqual("Server URL")
        expect(textField.value).toEqual("https://example.org")
        expect(textField.placeholder).toEqual("Enter URL")
        textField.label = "Updated URL"
        expect(textField.label).toEqual("Updated URL")
        textField.label = null
        expect(textField.label).toBeNull()

        val passwordField = PasswordField(placeholder = "Secret", label = "API Token")
        expect(passwordField.label).toEqual("API Token")
        expect(passwordField.placeholder).toEqual("Secret")

        val numberField = NumberField(numericValue = 8080.0, label = "Port")
        expect(numberField.label).toEqual("Port")
        expect(numberField.numericValue).toEqual(8080.0)

        val searchField = SearchField(placeholder = "Filter", label = "Search")
        expect(searchField.label).toEqual("Search")

        val textArea = TextArea(placeholder = "Notes", label = "Description")
        expect(textArea.label).toEqual("Description")

    }


    it("testHStackDefaultAndCustomGapStyles") {

        val defaultStack = HStack()
        expect(defaultStack.gapPx).toEqual(8)
        expect(defaultStack.style.gap?.resolvePx()).toEqual(8f)

        val zeroGapStack = HStack(0)
        expect(zeroGapStack.gapPx).toEqual(0)
        expect(zeroGapStack.style.gap?.resolvePx()).toEqual(0f)

        val customGapStack = HStack(24)
        expect(customGapStack.gapPx).toEqual(24)
        expect(customGapStack.style.gap?.resolvePx()).toEqual(24f)

        val scaleGapStack = HStack(SpacingScale.THREE)
        expect(scaleGapStack.gap).toEqual(SpacingScale.THREE)
        expect(scaleGapStack.bootstrap.gap).toEqual(SpacingScale.THREE)
        expect(scaleGapStack.style.gap).toBeNull()

    }
}
