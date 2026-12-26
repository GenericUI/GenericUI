package com.nexustools.genericui.component.shell

import com.nexustools.genericui.component.dialog.DialogWindow
import com.nexustools.genericui.component.dock.DockHeaderAction
import com.nexustools.genericui.component.dock.DockMobileDrawerPolicy
import com.nexustools.genericui.component.dock.DockPanel
import com.nexustools.genericui.component.dock.DockWorkspace
import com.nexustools.genericui.component.fragment.Fragment
import com.nexustools.genericui.component.fragment.FragmentBundle
import com.nexustools.genericui.component.fragment.FragmentLaunchCoordinator
import com.nexustools.genericui.component.fragment.FragmentRegistry
import com.nexustools.genericui.component.layout.Container
import com.nexustools.genericui.component.layout.HybridColumnContainer
import com.nexustools.genericui.component.layout.HybridColumnSpec
import com.nexustools.genericui.component.layout.HybridFullscreenPolicy
import com.nexustools.genericui.component.layout.HybridLayoutMode
import com.nexustools.genericui.component.layout.HybridTabPlacement
import com.nexustools.genericui.component.typography.Label
import com.nexustools.genericui.core.GenericUI
import com.nexustools.genericui.core.NativeFactory
import com.nexustools.genericui.core.NativeImpl
import com.nexustools.genericui.enums.dialog.DialogPresentationStyle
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
import com.nexustools.genericui.resources.ResourceID
import com.nexustools.genericui.resources.ResourceType
import com.nexustools.genericui.style.css.ComputedStyle
import com.nexustools.genericui.style.css.CssStyleSheet
import com.nexustools.genericui.window.TitleBar
import com.nexustools.genericui.window.WindowConfiguration
import com.nexustools.knode.jest.dsl.JestSuite
import com.nexustools.knode.jest.dsl.JestSuiteNode
import com.nexustools.knode.jest.dsl.jestSuite

private class W6ShellMainFragment : Fragment() {
    init { pageTitle = "ShellMain" }
}

private class W6ShellDialogFragment : Fragment() {
    init { pageTitle = "ShellDialog" }
}

private open class W6SBaseNative(override val componentClassPrefix: String) : NativeImpl<Any> {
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

private open class W6SContainerNative(prefix: String) : W6SBaseNative(prefix), ContainerNativeImpl<Any> {
    override fun addChildNative(childImpl: NativeImpl<*>, index: Int) {}
    override fun removeChildNative(childImpl: NativeImpl<*>) {}
    override fun clearChildrenNative() {}
}

private class W6SWindowNative : W6SContainerNative("window"), WindowNativeImpl<Any> {
    override val supportsCustomTitleBar: Boolean = true
    override val supportsEmbeddedMenuBarInTitleBar: Boolean = true
    override val supportsMultiWindow: Boolean = true
    private var title = "W6Window"
    private var size = Size(1000, 700)
    private var minSize: Size? = null
    private var state = WindowState.NORMAL
    private var fs = false
    var focusListener: ((Boolean) -> Unit)? = null
    var resizeListener: ((WindowConfiguration) -> Unit)? = null
    var frontCalls = 0
    override fun setTitle(title: String) { this.title = title }
    override fun getTitle(): String = title
    override fun setWindowSize(size: Size) { this.size = size }
    override fun getWindowSize(): Size = size
    override fun setMinWindowSize(minSize: Size?) { this.minSize = minSize }
    override fun getMinWindowSize(): Size? = minSize
    override fun setWindowState(state: WindowState) { this.state = state }
    override fun getWindowState(): WindowState = state
    override fun setFullscreen(fullscreen: Boolean, cutoutMode: DisplayCutoutMode) { fs = fullscreen }
    override fun isFullscreen(): Boolean = fs
    override fun applyTitleBarInstructions(titleBar: TitleBar?) {}
    override fun setMenuBarNative(menuBarImpl: MenuBarNativeImpl<*>?) {}
    override fun setNavBarNative(navBarImpl: NativeImpl<*>?) {}
    override fun setBottomNavigationBarNative(bottomNavImpl: NativeImpl<*>?) {}
    override fun showWindow() {}
    override fun closeWindow() {}
    override fun bringToFront() { frontCalls++ }
    override fun setOnWindowResize(listener: ((WindowConfiguration) -> Unit)?) { resizeListener = listener }
    override fun setOnWindowFocusChanged(listener: ((Boolean) -> Unit)?) { focusListener = listener }
    override fun setOnWindowCloseRequested(listener: (() -> Boolean)?) {}
}

private class W6SDialogWindowNative : W6SContainerNative("dialog"), DialogWindowNativeImpl<Any> {
    private var title = ""
    private var style = DialogPresentationStyle.MODAL_CENTERED
    private var onClosed: (() -> Unit)? = null
    override fun setTitle(title: String) { this.title = title }
    override fun getTitle(): String = title
    override fun setPresentationStyle(style: DialogPresentationStyle) { this.style = style }
    override fun getPresentationStyle(): DialogPresentationStyle = style
    override fun setModal(modal: Boolean) {}
    override fun setFullscreen(fullscreen: Boolean) {}
    override fun showDialog(ownerWindow: WindowNativeImpl<*>?) {}
    override fun closeDialog() { onClosed?.invoke() }
    override fun setOnDialogClosed(listener: (() -> Unit)?) { onClosed = listener }
}

private class W6SApplicationNative : ApplicationNativeImpl<Any> {
    override val nativeApplication: Any = "w6-app"
    override var isDisposed: Boolean = false
    private var mode = ThemeMode.LIGHT
    override fun dispose() { isDisposed = true }
    override fun setThemeMode(mode: ThemeMode) { this.mode = mode }
    override fun getThemeMode(): ThemeMode = mode
    override fun runEventLoop(onStarted: () -> Unit) { onStarted() }
    override fun exitApplication(exitCode: Int) {}
}

private class W6ShellFactory : NativeFactory {
    override val backendTarget: BackendTarget = BackendTarget.Swing
    override val supportsMultipleWindows: Boolean = true
    override val supportsDialogWindows: Boolean = true
    override val supportsWindowStatePersistence: Boolean = true
    override fun getPrimaryMonitorBounds(): Rect = Rect(0, 0, 1920, 1080)
    private fun unused(): Nothing = throw UnsupportedOperationException("unused")
    override fun createApplication(): ApplicationNativeImpl<*> = W6SApplicationNative()
    override fun createWindow(): WindowNativeImpl<*> = W6SWindowNative()
    override fun createDialogWindow(): DialogWindowNativeImpl<*> = W6SDialogWindowNative()
    override fun createContainer(classPrefix: String): ContainerNativeImpl<*> = W6SContainerNative(classPrefix)
    override fun createStyledContainer(classPrefix: String, tagName: String): StyledContainerNativeImpl<*> = unused()
    override fun createBookContainer(): BookContainerNativeImpl<*> = unused()
    override fun createScrollView(): ScrollViewNativeImpl<*> = unused()
    override fun createDivider(): DividerNativeImpl<*> = unused()
    override fun createText(tagName: String, classPrefix: String): TextNativeImpl<*> = object : W6SBaseNative(classPrefix), TextNativeImpl<Any> {
        private var txt = ""
        private var ml: Int? = null
        override fun setText(text: String) { txt = text }
        override fun getText(): String = txt
        override fun setMaxLines(maxLines: Int?) { ml = maxLines }
        override fun getMaxLines(): Int? = ml
    }
    override fun createMarkdownView(): MarkdownViewNativeImpl<*> = unused()
    override fun createImage(): ImageNativeImpl<*> = unused()
    override fun createTable(): TableNativeImpl<*> = unused()
    override fun createButton(classPrefix: String): ButtonNativeImpl<*> = object : W6SBaseNative(classPrefix), ButtonNativeImpl<Any> {
        private var txt = ""
        private var icon: String? = null
        override fun setText(text: String) { txt = text }
        override fun getText(): String = txt
        override fun setIcon(icon: String?) { this.icon = icon }
        override fun getIcon(): String? = icon
    }
    override fun createStyledButton(classPrefix: String): StyledButtonNativeImpl<*> = unused()
    override fun createDropdown(): DropdownNativeImpl<*> = unused()
    override fun createTextInput(multiline: Boolean): TextInputNativeImpl<*> = unused()
    override fun createStyledTextInput(multiline: Boolean, classPrefix: String): StyledTextInputNativeImpl<*> = unused()
    override fun createSelect(editable: Boolean): SelectNativeImpl<*> = unused()
    override fun createCheckbox(switchStyle: Boolean, radioStyle: Boolean): CheckboxNativeImpl<*> = unused()
    override fun createRangeSlider(): RangeSliderNativeImpl<*> = unused()
    override fun createTab(closable: Boolean): TabNativeImpl<*> = object : W6SContainerNative("tab"), TabNativeImpl<Any> {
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
    override fun createTabContainer(): TabContainerNativeImpl<*> = object : W6SContainerNative("tabs"), TabContainerNativeImpl<Any> {
        private var idx = 0
        override fun addTabNative(title: String, contentImpl: NativeImpl<*>, index: Int) {}
        override fun removeTabNative(index: Int) {}
        override fun setTabTitleNative(index: Int, title: String) {}
        override fun setSelectedTabIndex(index: Int, fadeTransition: Boolean) { idx = index }
        override fun getSelectedTabIndex(): Int = idx
        override fun setOnTabSelected(listener: ((Int) -> Unit)?) {}
    }
    override fun createNavbar(): NavbarNativeImpl<*> = unused()
    override fun createBottomNavigationBar(): BottomNavigationBarNativeImpl<*> = object : W6SBaseNative("bnav"), BottomNavigationBarNativeImpl<Any> {
        private var sel: String? = null
        override fun setItems(items: List<Triple<String, String, String?>>) {}
        override fun setSelectedItemId(itemId: String) { sel = itemId }
        override fun getSelectedItemId(): String? = sel
        override fun setOnItemSelected(listener: ((String) -> Unit)?) {}
    }
    override fun createProgressBar(): ProgressBarNativeImpl<*> = unused()
    override fun createSpinner(): SpinnerNativeImpl<*> = unused()
    override fun createPopover(): PopoverNativeImpl<*> = unused()
    override fun createFileBrowserDialog(): FileBrowserDialogNativeImpl = unused()
    override fun createStandardDialogs(): StandardDialogsNativeImpl = unused()
    override fun createLazyList(): LazyListNativeImpl<*> = unused()
    override fun createLazyGrid(): LazyGridNativeImpl<*> = unused()
    override fun createTreeView(): TreeViewNativeImpl<*> = unused()
    override fun createMenuBar(): MenuBarNativeImpl<*> = unused()
    override fun createMenu(): MenuNativeImpl<*> = unused()
    override fun createMenuItem(checkable: Boolean, radio: Boolean): MenuItemNativeImpl<*> = unused()
    override fun createContextMenu(): ContextMenuNativeImpl<*> = unused()
    override fun createDockWorkspace(): DockWorkspaceNativeImpl<*> = object : W6SContainerNative("dw"), DockWorkspaceNativeImpl<Any> {
        override fun setCentralDocumentNative(centralImpl: NativeImpl<*>?) {}
        override fun attachDockAreaNative(position: DockPosition, areaImpl: DockAreaNativeImpl<*>) {}
        override fun setWindowModeNative(modeName: String) {}
    }
    override fun createDockArea(): DockAreaNativeImpl<*> = object : W6SContainerNative("da"), DockAreaNativeImpl<Any> {
        private var col = false
        override fun setPosition(position: DockPosition) {}
        override fun setCollapsed(collapsed: Boolean) { col = collapsed }
        override fun isCollapsed(): Boolean = col
    }
    override fun createDockGroup(): DockGroupNativeImpl<*> = object : W6SContainerNative("dg"), DockGroupNativeImpl<Any> {
        private var mode = DockGroupMode.TABS
        private var idx = 0
        override fun setGroupMode(mode: DockGroupMode) { this.mode = mode }
        override fun getGroupMode(): DockGroupMode = mode
        override fun setActivePanelIndex(index: Int) { idx = index }
        override fun getActivePanelIndex(): Int = idx
    }
    override fun createDockPanel(): DockPanelNativeImpl<*> = object : W6SContainerNative("dp"), DockPanelNativeImpl<Any> {
        private var t = ""
        private var col = false
        private var fl = false
        private var acts: List<DockHeaderAction> = emptyList()
        private var tb: TitleBar? = null
        override fun setTitle(title: String) { t = title }
        override fun getTitle(): String = t
        override fun setIcon(icon: String?) {}
        override fun setCollapsed(collapsed: Boolean) { col = collapsed }
        override fun isCollapsed(): Boolean = col
        override fun setOnCollapsedChanged(listener: ((Boolean) -> Unit)?) {}
        override fun setFloating(floating: Boolean) { fl = floating }
        override fun isFloating(): Boolean = fl
        override fun setHeaderActions(actions: List<DockHeaderAction>) { acts = actions }
        override fun getHeaderActions(): List<DockHeaderAction> = acts
        override fun applyTitleBarInstructions(titleBar: TitleBar?) { tb = titleBar }
        override fun getTitleBarInstructions(): TitleBar? = tb
    }
    override fun createDockWindow(): DockWindowNativeImpl<*> = object : W6SContainerNative("dwin"), DockWindowNativeImpl<Any> {
        private var t = ""
        override fun setTitle(title: String) { t = title }
        override fun setWindowBounds(bounds: Rect) {}
        override fun showDockWindow() {}
        override fun hideDockWindow() {}
        override fun setOnDockWindowCloseRequested(listener: (() -> Unit)?) {}
    }
    override fun createToolPalette(): ToolPaletteNativeImpl<*> = unused()
    override fun createNetworkMonitor(): NetworkMonitorNativeImpl = object : NetworkMonitorNativeImpl {
        override var isDisposed: Boolean = false
        override fun dispose() { isDisposed = true }
        override fun isOnline(): Boolean = true
        override fun setOnConnectivityChanged(listener: ((Boolean) -> Unit)?) {}
    }
    override fun createPermissionManager(): PermissionManagerNativeImpl = unused()
    override fun createSystemTray(): SystemTrayNativeImpl = unused()
}

@JestSuite
val wave6ShellWindowAndLayoutCoverageSuite: JestSuiteNode = jestSuite("Wave6ShellWindowAndLayoutCoverageTest") {

    test("Application mainFragmentClass, stylesheets, main window state, Window fullscreenElement, and DialogWindow") {
        val prevFactory = GenericUI.activeFactory
        val prevApp = Application.current
        FragmentLaunchCoordinator.resetForTests()
        FragmentRegistry.clear()
        val factory = W6ShellFactory()
        GenericUI.activeFactory = factory

        val contentRoot = Container()
        val app = Application(initialContent = contentRoot, title = "W6App")
        try {
            FragmentRegistry.registerNoArg<W6ShellMainFragment> { W6ShellMainFragment() }
            FragmentRegistry.registerNoArg<W6ShellDialogFragment>(dialog = true) { W6ShellDialogFragment() }
            app.mainFragmentClass = W6ShellMainFragment::class
            app.launchArguments = FragmentBundle.of("env" to "test")
            val createdMain = app.createMainFragment()
            expect(createdMain is W6ShellMainFragment).toBe(true)
            expect(app.getContent()).toBe(contentRoot)
            expect(app.isOffline).toBe(false)

            // StyleSheet add/has/remove by ResourceID & fallback
            val resSheetId = ResourceID(0x7F060099, ResourceType.STYLE, "w6_theme", "styles/w6_theme.css")
            app.addStyleSheet(resSheetId)
            expect(app.hasStyleSheet(resSheetId)).toBe(true)
            expect(app.removeStyleSheet(resSheetId)).toBe(true)
            expect(app.hasStyleSheet(resSheetId)).toBe(false)

            app.suppressInitialMainWindowShow = true
            app.run(factory)
            app.applyInitialMainWindowStateIfNeeded(factory)

            val win = app.mainWindow
            val fsTarget = Container()
            contentRoot.addChild(fsTarget)
            win.show(factory)
            win.requestElementFullscreen(fsTarget, DisplayCutoutMode.SHORT_EDGES)
            expect(win.isFullscreen()).toBe(true)
            win.exitElementFullscreen()
            expect(win.isFullscreen()).toBe(false)

            // Reified startFragment on Application and Window
            val launchedFromApp = app.startFragment<W6ShellMainFragment>("step" to 1)
            expect(launchedFromApp is W6ShellMainFragment).toBe(true)

            val launchedFromWin = win.startFragment<W6ShellMainFragment>("step" to 2)
            expect(launchedFromWin is W6ShellMainFragment).toBe(true)

            var focusEvents = 0
            val focusCb: (Boolean) -> Unit = { focusEvents++ }
            win.addOnWindowFocusChanged(focusCb)
            win.dispatchWindowFocusChanged(true)
            win.removeOnWindowFocusChanged(focusCb)
            expect(focusEvents).toBe(1)

            // DialogWindow reified startFragment, buttons, open, bringToFront, close
            val dlg = DialogWindow(title = "W6 Dialog")
            try {
                dlg.addCloseButton()
                dlg.open(win)
                val dlgFrag = dlg.startFragment<W6ShellDialogFragment>("mode" to "edit")
                expect(dlgFrag is W6ShellDialogFragment).toBe(true)
                expect(win.attachedDialogWindows.contains(dlg)).toBe(true)
                win.bringToFront()
                dlg.close()
            } finally {
                dlg.dispose()
            }
        } finally {
            app.dispose()
            FragmentLaunchCoordinator.resetForTests()
            FragmentRegistry.clear()
            Application.current = prevApp
            GenericUI.activeFactory = prevFactory
        }
    }

    test("HybridColumnLayout modes, dynamic fullscreen, column replacement, and DockWorkspace compact drawers") {
        val prevFactory = GenericUI.activeFactory
        val factory = W6ShellFactory()
        GenericUI.activeFactory = factory

        val win = Window(title = "HybridDockHost")
        val hybrid = HybridColumnContainer(tabPlacement = HybridTabPlacement.BOTTOM_NAV)
        val dock = DockWorkspace(windowMode = StudioWindowMode.SINGLE_WINDOW, overlayMode = false)
        try {
            val colA = Label("Col A")
            val colA2 = Label("Col A Replaced")
            val colB = Label("Col B")
            hybrid.addColumn(HybridColumnSpec("a", "First"), colA)
            hybrid.addColumn(HybridColumnSpec("a", "First"), colA2) // replaces & detaches colA
            hybrid.addColumn(HybridColumnSpec("b", "Second"), colB)

            val hostBox = Container().apply {
                addChild(hybrid)
                addChild(dock)
            }
            win.setContent(hostBox)
            win.show(factory)

            hybrid.enableDynamicFullscreen(HybridFullscreenPolicy.DISABLED, win)
            hybrid.layout.onConfigurationChanged(WindowConfiguration(widthPx = 420, heightPx = 760, densityScale = 1f, isFullscreen = false))
            expect(hybrid.isWideColumnMode).toBe(false)
            expect(hybrid.selectTab("b")).toBe(true)

            hybrid.forcedLayoutMode = HybridLayoutMode.FULLSCREEN
            expect(hybrid.isWideColumnMode).toBe(false)
            hybrid.forcedLayoutMode = HybridLayoutMode.COLUMNS
            expect(hybrid.isWideColumnMode).toBe(true)
            hybrid.layout.onResize(1200, 800)

            // DockWorkspace compact drawer open/close, tapMainWorkspace, background component, float & reattach
            val bgView = Container()
            dock.setBackgroundComponent(bgView, enableOverlay = true)
            expect(dock.isOverlayMode).toBe(true)

            val leftPanel = DockPanel(panelId = "tools", title = "Tools", preferredPosition = DockPosition.LEFT)
            dock.dockPanel(leftPanel, DockPosition.LEFT)

            dock.mobileDrawerPolicy = DockMobileDrawerPolicy.AUTO
            dock.applyWindowConfiguration(WindowConfiguration(widthPx = 480, heightPx = 800, densityScale = 1f))
            expect(dock.isCompactDrawerMode).toBe(true)

            expect(dock.openMobileDockDrawer(DockPosition.LEFT)).toBe(true)
            expect(dock.activeMobileDrawerPosition).toBe(DockPosition.LEFT)
            expect(dock.tapMainWorkspaceInCompactMode()).toBe(true)
            expect(dock.activeMobileDrawerPosition).toBeNull()

            // Edge swipe cancel & commit
            expect(dock.openMobileDockDrawer(DockPosition.RIGHT)).toBe(false) // no right panels
            dock.beginEdgeSwipe(4f, 200f)
            dock.updateEdgeSwipe(140f, 200f)
            dock.endEdgeSwipe(velocityPxPerSec = 0f)
            dock.closeMobileDockDrawer()

            // Multi-window float & reattach
            dock.windowMode = StudioWindowMode.MULTI_WINDOW
            dock.dockPanel(leftPanel, DockPosition.LEFT)
        } finally {
            dock.dispose()
            hybrid.dispose()
            win.dispose()
            GenericUI.activeFactory = prevFactory
        }
    }
}
