package com.nexustools.genericui.component.layout

import com.nexustools.genericui.component.dock.DockArea
import com.nexustools.genericui.component.dock.DockHeaderAction
import com.nexustools.genericui.component.dock.DockMobileDrawerPolicy
import com.nexustools.genericui.component.dock.DockPanel
import com.nexustools.genericui.component.dock.DockWorkspace
import com.nexustools.genericui.component.dock.StudioDocument
import com.nexustools.genericui.component.dock.ToolPalette
import com.nexustools.genericui.component.dock.ToolPaletteItem
import com.nexustools.genericui.component.shell.Window
import com.nexustools.genericui.component.tabs.TabIconPlacement
import com.nexustools.genericui.component.typography.Label
import com.nexustools.genericui.core.GenericUI
import com.nexustools.genericui.core.NativeFactory
import com.nexustools.genericui.core.NativeImpl
import com.nexustools.genericui.enums.bootstrap.ResponsiveBreakpoint
import com.nexustools.genericui.enums.dock.DockGroupMode
import com.nexustools.genericui.enums.dock.DockPosition
import com.nexustools.genericui.enums.dock.StudioWindowMode
import com.nexustools.genericui.enums.system.BackendTarget
import com.nexustools.genericui.enums.ui.ThemeMode
import com.nexustools.genericui.enums.window.DisplayCutoutMode
import com.nexustools.genericui.enums.window.WindowState
import com.nexustools.genericui.event.KeyEvent
import com.nexustools.genericui.event.PointerEvent
import com.nexustools.genericui.event.WheelEvent
import com.nexustools.genericui.geometry.Rect
import com.nexustools.genericui.geometry.Size
import com.nexustools.genericui.nativeimpl.action.ButtonNativeImpl
import com.nexustools.genericui.nativeimpl.action.DropdownNativeImpl
import com.nexustools.genericui.nativeimpl.action.StyledButtonNativeImpl
import com.nexustools.genericui.nativeimpl.content.ImageNativeImpl
import com.nexustools.genericui.nativeimpl.content.TableNativeImpl
import com.nexustools.genericui.nativeimpl.dialog.DialogWindowNativeImpl
import com.nexustools.genericui.nativeimpl.dialog.FileBrowserDialogNativeImpl
import com.nexustools.genericui.nativeimpl.dialog.StandardDialogsNativeImpl
import com.nexustools.genericui.nativeimpl.dock.DockAreaNativeImpl
import com.nexustools.genericui.nativeimpl.dock.DockGroupNativeImpl
import com.nexustools.genericui.nativeimpl.dock.DockPanelNativeImpl
import com.nexustools.genericui.nativeimpl.dock.DockWindowNativeImpl
import com.nexustools.genericui.nativeimpl.dock.DockWorkspaceNativeImpl
import com.nexustools.genericui.nativeimpl.dock.ToolPaletteNativeImpl
import com.nexustools.genericui.nativeimpl.document.BookContainerNativeImpl
import com.nexustools.genericui.nativeimpl.feedback.ProgressBarNativeImpl
import com.nexustools.genericui.nativeimpl.feedback.SpinnerNativeImpl
import com.nexustools.genericui.nativeimpl.form.CheckboxNativeImpl
import com.nexustools.genericui.nativeimpl.form.RangeSliderNativeImpl
import com.nexustools.genericui.nativeimpl.form.SelectNativeImpl
import com.nexustools.genericui.nativeimpl.form.StyledTextInputNativeImpl
import com.nexustools.genericui.nativeimpl.form.TextInputNativeImpl
import com.nexustools.genericui.nativeimpl.layout.ContainerNativeImpl
import com.nexustools.genericui.nativeimpl.layout.DividerNativeImpl
import com.nexustools.genericui.nativeimpl.layout.ScrollViewNativeImpl
import com.nexustools.genericui.nativeimpl.layout.StyledContainerNativeImpl
import com.nexustools.genericui.nativeimpl.lazy.LazyGridNativeImpl
import com.nexustools.genericui.nativeimpl.lazy.LazyListNativeImpl
import com.nexustools.genericui.nativeimpl.lazy.TreeViewNativeImpl
import com.nexustools.genericui.nativeimpl.navigation.BottomNavigationBarNativeImpl
import com.nexustools.genericui.nativeimpl.navigation.NavbarNativeImpl
import com.nexustools.genericui.nativeimpl.overlay.PopoverNativeImpl
import com.nexustools.genericui.nativeimpl.shell.ApplicationNativeImpl
import com.nexustools.genericui.nativeimpl.shell.ContextMenuNativeImpl
import com.nexustools.genericui.nativeimpl.shell.MenuBarNativeImpl
import com.nexustools.genericui.nativeimpl.shell.MenuItemNativeImpl
import com.nexustools.genericui.nativeimpl.shell.MenuNativeImpl
import com.nexustools.genericui.nativeimpl.shell.WindowNativeImpl
import com.nexustools.genericui.nativeimpl.surface.StyledComponentNativeImpl
import com.nexustools.genericui.nativeimpl.system.NetworkMonitorNativeImpl
import com.nexustools.genericui.nativeimpl.system.PermissionManagerNativeImpl
import com.nexustools.genericui.nativeimpl.system.SystemTrayNativeImpl
import com.nexustools.genericui.nativeimpl.tabs.TabContainerNativeImpl
import com.nexustools.genericui.nativeimpl.tabs.TabNativeImpl
import com.nexustools.genericui.nativeimpl.typography.MarkdownViewNativeImpl
import com.nexustools.genericui.nativeimpl.typography.TextNativeImpl
import com.nexustools.genericui.style.color.RgbaColor
import com.nexustools.genericui.style.css.ComputedStyle
import com.nexustools.genericui.style.css.CssStyleSheet
import com.nexustools.genericui.window.TitleBar
import com.nexustools.genericui.window.WindowConfiguration
import com.nexustools.knode.jest.dsl.JestSuite
import com.nexustools.knode.jest.dsl.JestSuiteNode
import com.nexustools.knode.jest.dsl.jestSuite

private open class W8LBaseNative(override val componentClassPrefix: String) : NativeImpl<Any> {
    override val nativeWidget: Any = Any()
    override var isDisposed: Boolean = false
    private var cls = ""
    private var vis = true
    private var en = true
    private var tip: String? = null
    override fun dispose() { isDisposed = true }
    override fun setClass(className: String) { cls = className }
    override fun getClass(): String = cls
    override fun addClass(className: String) {}
    override fun removeClass(className: String) {}
    override fun hasClass(className: String): Boolean = false
    override fun setVisible(visible: Boolean) { vis = visible }
    override fun isVisible(): Boolean = vis
    override fun setEnabled(enabled: Boolean) { en = enabled }
    override fun isEnabled(): Boolean = en
    override fun setTooltipText(tooltip: String?) { tip = tooltip }
    override fun getTooltipText(): String? = tip
    override fun getBounds(): Rect = Rect(0, 0, 1280, 720)
    override fun applyComputedStyle(style: ComputedStyle) {}
    override fun setOnClick(listener: (() -> Unit)?) {}
    override fun setOnDoubleClick(listener: (() -> Unit)?) {}
    override fun setOnContextMenu(listener: ((PointerEvent) -> Unit)?) {}
    override fun setOnPointerDown(listener: ((PointerEvent) -> Unit)?) {}
    override fun setOnPointerMove(listener: ((PointerEvent) -> Unit)?) {}
    override fun setOnPointerUp(listener: ((PointerEvent) -> Unit)?) {}
    override fun setOnWheel(listener: ((WheelEvent) -> Unit)?) {}
    override fun setOnKeyDown(listener: ((KeyEvent) -> Unit)?) {}
    override fun setOnKeyUp(listener: ((KeyEvent) -> Unit)?) {}
}

private open class W8LContainerNative(prefix: String) : W8LBaseNative(prefix), ContainerNativeImpl<Any> {
    override fun addChildNative(childImpl: NativeImpl<*>, index: Int) {}
    override fun removeChildNative(childImpl: NativeImpl<*>) {}
    override fun clearChildrenNative() {}
}

private class W8LayoutFactory(
    override val backendTarget: BackendTarget = BackendTarget.Swing
) : NativeFactory {
    override val supportsMultipleWindows: Boolean = true
    override val supportsToolModalWindows: Boolean = true
    private fun unused(): Nothing = throw UnsupportedOperationException("unused")
    override fun createApplication(): ApplicationNativeImpl<*> = unused()
    override fun createWindow(): WindowNativeImpl<*> = object : W8LContainerNative("window"), WindowNativeImpl<Any> {
        override val supportsCustomTitleBar: Boolean = false
        override val supportsEmbeddedMenuBarInTitleBar: Boolean = false
        override val supportsMultiWindow: Boolean = true
        private var t = "W8L"
        private var s = Size(1280, 800)
        private var st = WindowState.NORMAL
        private var fs = false
        override fun setTitle(title: String) { t = title }
        override fun getTitle(): String = t
        override fun setWindowSize(size: Size) { s = size }
        override fun getWindowSize(): Size = s
        override fun setWindowState(state: WindowState) { st = state }
        override fun getWindowState(): WindowState = st
        override fun setFullscreen(fullscreen: Boolean, cutoutMode: DisplayCutoutMode) { fs = fullscreen }
        override fun isFullscreen(): Boolean = fs
        override fun applyTitleBarInstructions(titleBar: TitleBar?) {}
        override fun setMenuBarNative(menuBarImpl: MenuBarNativeImpl<*>?) {}
        override fun setNavBarNative(navBarImpl: NativeImpl<*>?) {}
        override fun setBottomNavigationBarNative(bottomNavImpl: NativeImpl<*>?) {}
        override fun showWindow() {}
        override fun closeWindow() {}
        override fun setOnWindowResize(listener: ((WindowConfiguration) -> Unit)?) {}
        override fun setOnWindowFocusChanged(listener: ((Boolean) -> Unit)?) {}
        override fun setOnWindowCloseRequested(listener: (() -> Boolean)?) {}
    }
    override fun createContainer(classPrefix: String): ContainerNativeImpl<*> = W8LContainerNative(classPrefix)
    override fun createStyledContainer(classPrefix: String, tagName: String): StyledContainerNativeImpl<*> = unused()
    override fun createBookContainer(): BookContainerNativeImpl<*> = unused()
    override fun createScrollView(): ScrollViewNativeImpl<*> = object : W8LContainerNative("scroll"), ScrollViewNativeImpl<Any> {
        override fun scrollTo(x: Int, y: Int) {}
        override fun scrollToBottom() {}
    }
    override fun createDivider(): DividerNativeImpl<*> = unused()
    override fun createText(tagName: String, classPrefix: String): TextNativeImpl<*> = object : W8LBaseNative(classPrefix), TextNativeImpl<Any> {
        private var txt = ""
        override fun setText(text: String) { txt = text }
        override fun getText(): String = txt
        override fun setMaxLines(maxLines: Int?) {}
        override fun getMaxLines(): Int? = null
    }
    override fun createMarkdownView(): MarkdownViewNativeImpl<*> = unused()
    override fun createImage(): ImageNativeImpl<*> = unused()
    override fun createTable(): TableNativeImpl<*> = unused()
    override fun createButton(classPrefix: String): ButtonNativeImpl<*> = object : W8LBaseNative(classPrefix), ButtonNativeImpl<Any> {
        private var txt = ""
        override fun setText(text: String) { txt = text }
        override fun getText(): String = txt
        override fun setIcon(icon: String?) {}
        override fun getIcon(): String? = null
    }
    override fun createStyledButton(classPrefix: String): StyledButtonNativeImpl<*> = unused()
    override fun createDropdown(): DropdownNativeImpl<*> = unused()
    override fun createTextInput(multiline: Boolean): TextInputNativeImpl<*> = unused()
    override fun createStyledTextInput(multiline: Boolean, classPrefix: String): StyledTextInputNativeImpl<*> = unused()
    override fun createSelect(editable: Boolean): SelectNativeImpl<*> = unused()
    override fun createCheckbox(switchStyle: Boolean, radioStyle: Boolean): CheckboxNativeImpl<*> = unused()
    override fun createRangeSlider(): RangeSliderNativeImpl<*> = unused()
    override fun createTab(closable: Boolean): TabNativeImpl<*> = object : W8LContainerNative("tab"), TabNativeImpl<Any> {
        override fun setTabIdNative(id: String) {}
        override fun setTitleNative(title: String) {}
        override fun setIconNative(icon: String?) {}
        override fun setTooltipNative(tooltip: String?) {}
        override fun setClosableNative(closable: Boolean) {}
        override fun setDirtyNative(dirty: Boolean) {}
        override fun setPinnedNative(pinned: Boolean) {}
        override fun setEditableNative(editable: Boolean) {}
        override fun setBadgeNative(badgeText: String?, variantCss: String?) {}
        override fun setSelectedNative(selected: Boolean) {}
        override fun setCustomHeaderComponentNative(customImpl: NativeImpl<*>?) {}
        override fun setOnCloseClicked(listener: (() -> Unit)?) {}
        override fun setOnTitleEdited(listener: ((String) -> Unit)?) {}
    }
    override fun createTabContainer(): TabContainerNativeImpl<*> = object : W8LContainerNative("tabs"), TabContainerNativeImpl<Any> {
        private var idx = 0
        override fun addTabNative(title: String, contentImpl: NativeImpl<*>, index: Int) {}
        override fun removeTabNative(index: Int) {}
        override fun setTabTitleNative(index: Int, title: String) {}
        override fun setSelectedTabIndex(index: Int, fadeTransition: Boolean) { idx = index }
        override fun getSelectedTabIndex(): Int = idx
        override fun setOnTabSelected(listener: ((Int) -> Unit)?) {}
    }
    override fun createNavbar(): NavbarNativeImpl<*> = unused()
    override fun createBottomNavigationBar(): BottomNavigationBarNativeImpl<*> = object : W8LBaseNative("bnav"), BottomNavigationBarNativeImpl<Any> {
        private var sel: String? = null
        var itemSelectedCb: ((String) -> Unit)? = null
        override fun setItems(items: List<Triple<String, String, String?>>) {}
        override fun setSelectedItemId(itemId: String) { sel = itemId }
        override fun getSelectedItemId(): String? = sel
        override fun setOnItemSelected(listener: ((String) -> Unit)?) { itemSelectedCb = listener }
    }
    override fun createProgressBar(): ProgressBarNativeImpl<*> = unused()
    override fun createSpinner(): SpinnerNativeImpl<*> = unused()
    override fun createPopover(): PopoverNativeImpl<*> = unused()
    override fun createDialogWindow(): DialogWindowNativeImpl<*> = unused()
    override fun createFileBrowserDialog(): FileBrowserDialogNativeImpl = unused()
    override fun createStandardDialogs(): StandardDialogsNativeImpl = unused()
    override fun createLazyList(): LazyListNativeImpl<*> = unused()
    override fun createLazyGrid(): LazyGridNativeImpl<*> = unused()
    override fun createTreeView(): TreeViewNativeImpl<*> = unused()
    override fun createMenuBar(): MenuBarNativeImpl<*> = unused()
    override fun createMenu(): MenuNativeImpl<*> = unused()
    override fun createMenuItem(checkable: Boolean, radio: Boolean): MenuItemNativeImpl<*> = unused()
    override fun createContextMenu(): ContextMenuNativeImpl<*> = unused()
    override fun createDockWorkspace(): DockWorkspaceNativeImpl<*> = object : W8LContainerNative("dw"), DockWorkspaceNativeImpl<Any> {
        override fun setCentralDocumentNative(centralImpl: NativeImpl<*>?) {}
        override fun attachDockAreaNative(position: DockPosition, areaImpl: DockAreaNativeImpl<*>) {}
        override fun setWindowModeNative(modeName: String) {}
    }
    override fun createDockArea(): DockAreaNativeImpl<*> = object : W8LContainerNative("da"), DockAreaNativeImpl<Any> {
        private var c = false
        override fun setPosition(position: DockPosition) {}
        override fun setCollapsed(collapsed: Boolean) { c = collapsed }
        override fun isCollapsed(): Boolean = c
    }
    override fun createDockGroup(): DockGroupNativeImpl<*> = object : W8LContainerNative("dg"), DockGroupNativeImpl<Any> {
        private var gm = DockGroupMode.TABS
        private var idx = 0
        override fun setGroupMode(mode: DockGroupMode) { gm = mode }
        override fun getGroupMode(): DockGroupMode = gm
        override fun setActivePanelIndex(index: Int) { idx = index }
        override fun getActivePanelIndex(): Int = idx
    }
    override fun createDockPanel(): DockPanelNativeImpl<*> = object : W8LContainerNative("dp"), DockPanelNativeImpl<Any> {
        private var t = ""
        private var c = false
        private var f = false
        private var acts: List<DockHeaderAction> = emptyList()
        private var tb: TitleBar? = null
        override fun setTitle(title: String) { t = title }
        override fun getTitle(): String = t
        override fun setIcon(icon: String?) {}
        override fun setCollapsed(collapsed: Boolean) { c = collapsed }
        override fun isCollapsed(): Boolean = c
        override fun setOnCollapsedChanged(listener: ((Boolean) -> Unit)?) {}
        override fun setFloating(floating: Boolean) { f = floating }
        override fun isFloating(): Boolean = f
        override fun setHeaderActions(actions: List<DockHeaderAction>) { acts = actions }
        override fun getHeaderActions(): List<DockHeaderAction> = acts
        override fun applyTitleBarInstructions(titleBar: TitleBar?) { tb = titleBar }
        override fun getTitleBarInstructions(): TitleBar? = tb
    }
    override fun createDockWindow(): DockWindowNativeImpl<*> = object : W8LContainerNative("dwin"), DockWindowNativeImpl<Any> {
        override fun setTitle(title: String) {}
        override fun setWindowBounds(bounds: Rect) {}
        override fun showDockWindow() {}
        override fun hideDockWindow() {}
        override fun setOnDockWindowCloseRequested(listener: (() -> Unit)?) {}
    }
    override fun createToolPalette(): ToolPaletteNativeImpl<*> = object : W8LContainerNative("tp"), ToolPaletteNativeImpl<Any> {
        override fun setColumns(columns: Int) {}
        override fun setTools(tools: List<ToolPaletteItem>, activeToolId: String?) {}
        override fun setActiveToolId(toolId: String?) {}
        override fun setForegroundColor(color: RgbaColor) {}
        override fun setBackgroundColor(color: RgbaColor) {}
        override fun setOnToolSelected(listener: ((String) -> Unit)?) {}
        override fun setOnColorsSwapped(listener: ((RgbaColor, RgbaColor) -> Unit)?) {}
    }
    override fun createNetworkMonitor(): NetworkMonitorNativeImpl = unused()
    override fun createPermissionManager(): PermissionManagerNativeImpl = unused()
    override fun createSystemTray(): SystemTrayNativeImpl = unused()
}

@JestSuite
val wave8HybridLayoutsAndDockWorkspaceSuite: JestSuiteNode = jestSuite("Wave8HybridLayoutsAndDockWorkspaceTest") {

    test("HybridColumnLayout visibility, specs, fullscreen toggling, density config, and column removal") {
        val prevFactory = GenericUI.activeFactory
        val factory = W8LayoutFactory()
        GenericUI.activeFactory = factory

        val win = Window(title = "HColWin")
        val host = Container()
        val layout = HybridColumnLayout(
            host = host,
            foldMode = HybridFoldMode.PIN_FIRST_COLUMN_TOP,
            tabPlacement = HybridTabPlacement.ADAPTIVE_TOP_IN_COLUMNS_BOTTOM_IN_SINGLE
        )
        var modeChanges = 0
        var tabChanges = 0
        layout.onLayoutModeChanged = { modeChanges++ }
        layout.onActiveTabChanged = { tabChanges++ }

        try {
            val c1 = Label("Col 1")
            val c2 = Label("Col 2")
            val c3 = Label("Col 3")
            layout.addColumn("c1", "First", weight = 1f, component = c1)
            layout.addColumn("c2", "Second", weight = 1f, compactHeightPx = 120, compactAspectRatio = 16f / 9f, component = c2)
            layout.addColumn("c3", "Third", weight = 1f, component = c3)

            win.setContent(host)
            win.show(factory)

            expect(layout.getColumnSpec("c2")?.title).toBe("Second")
            expect(layout.getColumnComponent("c2")).toBe(c2)
            expect(layout.getColumnSpec("missing")).toBeNull()

            layout.setColumnVisible("c3", false)
            expect(layout.getColumnSpec("c3")?.visible).toBe(false)
            expect(layout.selectTab("c3")).toBe(false)
            expect(layout.selectTab("c2")).toBe(true)
            expect(tabChanges >= 1).toBe(true)

            layout.foldMode = HybridFoldMode.COLLAPSE_ALL_COLUMNS_TO_TABS
            layout.tabPlacement = HybridTabPlacement.BOTTOM_NAV
            layout.breakpointSpec = HybridBreakpointSpec(columnBreakpointDp = 700)
            layout.forcedLayoutMode = HybridLayoutMode.SINGLE
            expect(layout.isWideColumnMode).toBe(false)
            layout.forcedLayoutMode = HybridLayoutMode.ISOLATED
            expect(layout.isWideColumnMode).toBe(false)
            layout.forcedLayoutMode = null

            layout.enableDynamicFullscreen(HybridFullscreenPolicy.AUTO_PHONE_LANDSCAPE_AND_TABLET_LOCKED, win)
            expect(layout.toggleFullscreen()).toBe(true)
            layout.onConfigurationChanged(
                WindowConfiguration(widthPx = 1200, heightPx = 800, densityScale = 2.0f, smallestScreenWidthDp = 800, isFullscreen = false)
            )
            layout.onResize(500, 900)
            layout.disableDynamicFullscreen()

            expect(layout.removeColumn("c3")).toBe(true)
            expect(layout.removeColumn("missing")).toBe(false)
            layout.clearColumns()
            expect(layout.getColumnSpec("c1")).toBeNull()
            expect(modeChanges > 0).toBe(true)
        } finally {
            win.dispose()
            GenericUI.activeFactory = prevFactory
        }
    }

    test("HybridSplitNavigationLayout VStack host, sections, badges, headerSlot, prewarming, and stylesheets") {
        val prevFactory = GenericUI.activeFactory
        val factory = W8LayoutFactory()
        GenericUI.activeFactory = factory

        val win = Window(title = "SplitNavWin")
        val stackHost = VStack(gapPx = 0)
        val split = HybridSplitNavigationLayout(host = stackHost, inColumnMode = false)
        var selectedCount = 0
        var btnClicked = 0
        split.onSectionSelected = { selectedCount++ }

        try {
            val s1 = Container().apply { addChild(Label("Sec1")) }
            val s2 = Container().apply { addChild(Label("Sec2")) }
            val s3 = Container().apply { addChild(Label("Sec3")) }
            split.addSection("s1", "Home", icon = "H", badge = "2", content = s1)
            split.addSection("s2", "Feed", icon = "F", content = s2)
            split.addSection("s3", "Settings", content = s3)
            // Replace existing section
            split.addSection("s3", "Prefs", badge = "!", content = s3)
            split.addButtonSection("action", "New", icon = "+") { btnClicked++ }

            val hdr = Label("Header Search")
            split.setHeaderComponent(hdr)
            expect(split.getHeaderComponent()).toBe(hdr)

            win.setContent(stackHost)
            win.show(factory)

            val sheet = CssStyleSheet.parse(".gui-hybrid-split-navigation { opacity: 0.98; }")
            stackHost.applyStyleSheet(sheet, viewportWidthPx = 1024)
            split.headerSlot.applyStyleSheet(sheet, viewportWidthPx = 1024)
            split.contentHost.applyStyleSheet(sheet, viewportWidthPx = 1024)

            split.topTabIconPlacement = TabIconPlacement.TOP
            split.setSectionBadge("s1", "5")
            expect(split.getSectionBadge("s1")).toBe("5")
            expect(split.getSectionTitle("s2")).toBe("Feed")
            expect(split.getSectionComponent("s2")).toBe(s2)

            expect(split.selectSection("action")).toBe(false)
            expect(btnClicked).toBe(1)
            expect(split.selectSection("s2")).toBe(true)
            expect(split.selectedSectionId).toBe("s2")

            split.updateViewport(1200, 800)
            expect(split.inColumnMode).toBe(true)
            split.updateViewport(420, 800)
            expect(split.inColumnMode).toBe(false)

            expect(split.removeSection("s2")).toBe(true)
            expect(split.removeSection("missing")).toBe(false)
            split.setHeaderComponent(null)
            expect(split.getHeaderComponent()).toBeNull()
            expect(selectedCount >= 2).toBe(true)
        } finally {
            win.dispose()
            GenericUI.activeFactory = prevFactory
        }
    }

    test("DockWorkspace areas, floating/docking, documents, layout save/restore, and compact drawer swipes") {
        val prevFactory = GenericUI.activeFactory
        val factory = W8LayoutFactory()
        GenericUI.activeFactory = factory

        val win = Window(title = "DockWin")
        val dock = DockWorkspace(windowMode = StudioWindowMode.SINGLE_WINDOW_MODE)
        var drawerEvents = 0
        var modeEvents = 0
        var docEvents = 0
        dock.onMobileDrawerStateChanged = { _, _ -> drawerEvents++ }
        dock.onWindowModeChanged = { modeEvents++ }
        dock.onActiveDocumentChanged = { docEvents++ }

        try {
            dock.attachDockArea(DockPosition.LEFT, DockArea(DockPosition.LEFT))
            dock.attachDockArea(DockPosition.RIGHT, DockArea(DockPosition.RIGHT))
            dock.attachDockArea(DockPosition.TOP, DockArea(DockPosition.TOP))
            dock.attachDockArea(DockPosition.BOTTOM, DockArea(DockPosition.BOTTOM))
            dock.attachDockArea(DockPosition.CENTER, DockArea(DockPosition.CENTER))

            val pLeft = DockPanel("left", "Tools", preferredPosition = DockPosition.LEFT)
            val pRight = DockPanel("right", "Layers", preferredPosition = DockPosition.RIGHT)
            val pTop = DockPanel("top", "Options", preferredPosition = DockPosition.TOP)
            val pBottom = DockPanel("bottom", "Timeline", preferredPosition = DockPosition.BOTTOM)
            dock.registerPanel(pLeft, DockPosition.LEFT)
            dock.dockPanel(pRight, DockPosition.RIGHT)
            dock.dockPanel(pTop, DockPosition.TOP)
            dock.dockPanel(pBottom, DockPosition.BOTTOM)
            dock.setToolPalette(ToolPalette())

            val d1 = StudioDocument("doc1", "One", Label("Doc1"))
            val d2 = StudioDocument("doc2", "Two", Label("Doc2"))
            dock.addDocument(d1).addDocument(d2)
            dock.selectDocument("doc2")
            expect(dock.removeDocument("doc2")).toBe(true)
            expect(dock.removeDocument("missing")).toBe(false)

            win.setContent(Container().apply { addChild(dock) })
            win.show(factory)

            // Save & restore layout + multi-window transition
            val saved = dock.saveLayoutState()
            dock.floatPanel(pRight, Rect(40, 40, 260, 320))
            dock.dockPanel(pRight, DockPosition.RIGHT)
            dock.windowMode = StudioWindowMode.MULTI_WINDOW_MODE
            dock.windowMode = StudioWindowMode.SINGLE_WINDOW_MODE
            dock.restoreLayoutState(saved)

            // Compact drawer mode & swipes across LEFT / RIGHT / TOP / BOTTOM
            dock.mobileDrawerPolicy = DockMobileDrawerPolicy.AUTO
            dock.applyWindowConfiguration(WindowConfiguration(widthPx = 420, heightPx = 760, densityScale = 1f))
            expect(dock.isCompactDrawerMode).toBe(true)

            for (pos in listOf(DockPosition.LEFT, DockPosition.RIGHT, DockPosition.TOP, DockPosition.BOTTOM)) {
                expect(dock.openMobileDockDrawer(pos)).toBe(true)
                expect(dock.activeMobileDrawerPosition).toBe(pos)
                expect(dock.tapMainWorkspaceInCompactMode()).toBe(true)
            }

            // Edge swipe gestures (left & right)
            dock.beginEdgeSwipe(4f, 200f)
            dock.updateEdgeSwipe(140f, 200f)
            dock.endEdgeSwipe(velocityPxPerSec = 500f)
            dock.closeMobileDockDrawer()

            dock.beginEdgeSwipe(416f, 200f)
            dock.updateEdgeSwipe(260f, 200f)
            dock.endEdgeSwipe(velocityPxPerSec = 0f)
            dock.closeMobileDockDrawer()

            expect(drawerEvents > 0).toBe(true)
            expect(modeEvents >= 2).toBe(true)
            expect(docEvents > 0).toBe(true)
        } finally {
            dock.dispose()
            win.dispose()
            GenericUI.activeFactory = prevFactory
        }
    }

    test("all 11 responsive layouts honor widthDp and heightDp without double-dividing iOS or iPadOS point configs") {
        val prevFactory = GenericUI.activeFactory
        val iosPhoneCfg = WindowConfiguration(
            widthPx = 402,
            heightPx = 874,
            smallestScreenWidthDp = 402,
            densityScale = 3.0f,
            widthDp = 402,
            heightDp = 874
        )
        val ipadLandscapeCfg = WindowConfiguration(
            widthPx = 1024,
            heightPx = 768,
            smallestScreenWidthDp = 768,
            densityScale = 2.0f,
            widthDp = 1024,
            heightDp = 768
        )
        val iosFactory = W8LayoutFactory(BackendTarget.IOS)
        val ipadFactory = W8LayoutFactory(BackendTarget.IPadOS)

        try {
            // 1. HybridBreakpointSpec
            expect(HybridBreakpointSpec.DEFAULT.shouldUseWideColumns(iosPhoneCfg, BackendTarget.IOS)).toBe(false)
            expect(HybridBreakpointSpec.DEFAULT.shouldUseWideColumns(ipadLandscapeCfg, BackendTarget.IPadOS)).toBe(true)
            expect(HybridBreakpointSpec.DEFAULT.shouldUseWideColumns(ipadLandscapeCfg, null)).toBe(true)

            // 2. DockWorkspace
            GenericUI.activeFactory = iosFactory
            val dock = DockWorkspace()
            dock.applyWindowConfiguration(iosPhoneCfg)
            expect(dock.viewportWidthDp).toBe(402)
            expect(dock.viewportHeightDp).toBe(874)
            expect(dock.isCompactDrawerMode).toBe(true)
            GenericUI.activeFactory = ipadFactory
            dock.applyWindowConfiguration(ipadLandscapeCfg)
            expect(dock.viewportWidthDp).toBe(1024)
            expect(dock.viewportHeightDp).toBe(768)
            expect(dock.isCompactDrawerMode).toBe(false)
            dock.dispose()

            // 3. AdaptiveCardLayout
            GenericUI.activeFactory = iosFactory
            val card = AdaptiveCardLayout()
            card.onConfigurationChanged(iosPhoneCfg)
            expect(card.isCardActive).toBe(false)
            GenericUI.activeFactory = ipadFactory
            card.onConfigurationChanged(ipadLandscapeCfg)
            expect(card.isCardActive).toBe(true)
            card.dispose()

            // 4. AdaptiveNavigationScaffoldLayout
            GenericUI.activeFactory = iosFactory
            val scaffold = AdaptiveNavigationScaffoldLayout()
            scaffold.applyWindowConfiguration(iosPhoneCfg)
            expect(scaffold.activeNavigationKind).toBe("BOTTOM_NAV")
            GenericUI.activeFactory = ipadFactory
            scaffold.applyWindowConfiguration(ipadLandscapeCfg)
            expect(scaffold.activeNavigationKind).toBe("SIDEBAR")
            scaffold.dispose()

            // 5. AspectRatioLayout
            GenericUI.activeFactory = iosFactory
            val aspect = AspectRatioLayout()
            aspect.onConfigurationChanged(iosPhoneCfg)
            expect(aspect.viewportWidthDp).toBe(402f)
            expect(aspect.viewportHeightDp).toBe(874f)
            GenericUI.activeFactory = ipadFactory
            aspect.onConfigurationChanged(ipadLandscapeCfg)
            expect(aspect.viewportWidthDp).toBe(1024f)
            expect(aspect.viewportHeightDp).toBe(768f)

            // 6. CollapsibleBottomDockLayout
            GenericUI.activeFactory = iosFactory
            val bottomDock = CollapsibleBottomDockLayout()
            bottomDock.applyWindowConfiguration(iosPhoneCfg)
            expect(bottomDock.isWideViewport).toBe(false)
            GenericUI.activeFactory = ipadFactory
            bottomDock.applyWindowConfiguration(ipadLandscapeCfg)
            expect(bottomDock.isWideViewport).toBe(true)

            // 7. ColumnLayout
            GenericUI.activeFactory = iosFactory
            val columnLayout = ColumnLayout()
            columnLayout.onConfigurationChanged(iosPhoneCfg)
            expect(columnLayout.activeBreakpoint).toBe(ResponsiveBreakpoint.XS)
            GenericUI.activeFactory = ipadFactory
            columnLayout.onConfigurationChanged(ipadLandscapeCfg)
            expect(columnLayout.activeBreakpoint).toBe(ResponsiveBreakpoint.LG)

            // 8. HybridColumnLayout
            GenericUI.activeFactory = iosFactory
            val hybridCol = HybridColumnLayout().apply {
                addColumn("c1", "First", component = Label("One"))
                addColumn("c2", "Second", component = Label("Two"))
            }
            hybridCol.applyWindowConfiguration(iosPhoneCfg)
            expect(hybridCol.viewportWidthDp).toBe(402)
            expect(hybridCol.viewportHeightDp).toBe(874)
            expect(hybridCol.smallestScreenWidthDp).toBe(402)
            expect(hybridCol.isWideColumnMode).toBe(false)
            GenericUI.activeFactory = ipadFactory
            hybridCol.applyWindowConfiguration(ipadLandscapeCfg)
            expect(hybridCol.viewportWidthDp).toBe(1024)
            expect(hybridCol.viewportHeightDp).toBe(768)
            expect(hybridCol.smallestScreenWidthDp).toBe(768)
            expect(hybridCol.isWideColumnMode).toBe(true)

            // 9. HybridSplitNavigationLayout
            GenericUI.activeFactory = iosFactory
            val splitNav = HybridSplitNavigationLayout().apply {
                addSection("s1", "Home", content = Label("Home"))
            }
            splitNav.applyWindowConfiguration(iosPhoneCfg)
            expect(splitNav.inColumnMode).toBe(false)
            GenericUI.activeFactory = ipadFactory
            splitNav.applyWindowConfiguration(ipadLandscapeCfg)
            expect(splitNav.inColumnMode).toBe(true)

            // 10. ResponsiveBentoGridLayout
            GenericUI.activeFactory = iosFactory
            val bento = ResponsiveBentoGridLayout().apply {
                addCard(id = "card1", colXs = 12, colMd = 6, colLg = 4, colXl = 3, component = Label("C1"))
            }
            bento.applyWindowConfiguration(iosPhoneCfg)
            expect(bento.isSingleColumnFeed).toBe(true)
            expect(bento.activeColumnsForItem("card1")).toBe(12)
            GenericUI.activeFactory = ipadFactory
            bento.applyWindowConfiguration(ipadLandscapeCfg)
            expect(bento.isSingleColumnFeed).toBe(false)
            expect(bento.activeColumnsForItem("card1")).toBe(4)

            // 11. ResponsiveMasterDetailLayout
            GenericUI.activeFactory = iosFactory
            val masterDetail = ResponsiveMasterDetailLayout()
            masterDetail.applyWindowConfiguration(iosPhoneCfg)
            expect(masterDetail.isSideBySideMode).toBe(false)
            GenericUI.activeFactory = ipadFactory
            masterDetail.applyWindowConfiguration(ipadLandscapeCfg)
            expect(masterDetail.isSideBySideMode).toBe(true)
        } finally {
            GenericUI.activeFactory = prevFactory
        }
    }
}
