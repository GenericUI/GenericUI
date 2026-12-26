package com.nexustools.genericui.component.dock

import com.nexustools.genericui.component.fragment.FragmentContainer
import com.nexustools.genericui.component.fragment.helper.DockWorkspaceFragment
import com.nexustools.genericui.component.layout.Container
import com.nexustools.genericui.component.shell.MenuBar
import com.nexustools.genericui.component.shell.Window
import com.nexustools.genericui.component.tabs.TabBarStyle
import com.nexustools.genericui.component.tabs.TabPosition
import com.nexustools.genericui.component.typography.Label
import com.nexustools.genericui.core.GenericUI
import com.nexustools.genericui.core.NativeFactory
import com.nexustools.genericui.core.NativeImpl
import com.nexustools.genericui.enums.dock.DockGroupMode
import com.nexustools.genericui.enums.dock.DockPosition
import com.nexustools.genericui.enums.dock.StudioWindowMode
import com.nexustools.genericui.enums.system.BackendTarget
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
import com.nexustools.genericui.nativeimpl.system.NetworkMonitorNativeImpl
import com.nexustools.genericui.nativeimpl.system.PermissionManagerNativeImpl
import com.nexustools.genericui.nativeimpl.system.SystemTrayNativeImpl
import com.nexustools.genericui.nativeimpl.tabs.TabContainerNativeImpl
import com.nexustools.genericui.nativeimpl.tabs.TabNativeImpl
import com.nexustools.genericui.nativeimpl.typography.MarkdownViewNativeImpl
import com.nexustools.genericui.nativeimpl.typography.TextNativeImpl
import com.nexustools.genericui.style.color.RgbaColor
import com.nexustools.genericui.style.css.ComputedStyle
import com.nexustools.genericui.style.css.CssLength
import com.nexustools.genericui.window.TitleBar
import com.nexustools.genericui.window.TitleCapabilities
import com.nexustools.genericui.window.WindowConfiguration
import com.nexustools.knode.jest.dsl.JestSuite
import com.nexustools.knode.jest.dsl.JestSuiteNode
import com.nexustools.knode.jest.dsl.jestSuite

private open class DockStubNativeImpl(
    override val componentClassPrefix: String
) : NativeImpl<Any> {
    override val nativeWidget: Any = Any()
    override var isDisposed: Boolean = false
    private var className: String = ""
    private var visible: Boolean = true
    private var enabled: Boolean = true
    private var tooltip: String? = null

    override fun dispose() { isDisposed = true }
    override fun setClass(className: String) { this.className = className }
    override fun getClass(): String = className
    override fun addClass(className: String) {
        val parts = this.className.split(" ").filter { it.isNotBlank() }.toMutableSet()
        parts.add(className)
        this.className = parts.joinToString(" ")
    }
    override fun removeClass(className: String) {
        val parts = this.className.split(" ").filter { it.isNotBlank() && it != className }
        this.className = parts.joinToString(" ")
    }
    override fun hasClass(className: String): Boolean = this.className.split(" ").any { it == className }
    override fun setVisible(visible: Boolean) { this.visible = visible }
    override fun isVisible(): Boolean = visible
    override fun setEnabled(enabled: Boolean) { this.enabled = enabled }
    override fun isEnabled(): Boolean = enabled
    override fun setTooltipText(tooltip: String?) { this.tooltip = tooltip }
    override fun getTooltipText(): String? = tooltip
    override fun getBounds(): Rect = Rect.ZERO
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

private class DockFakeContainerPeer(prefix: String) : DockStubNativeImpl(prefix), ContainerNativeImpl<Any> {
    override fun addChildNative(childImpl: NativeImpl<*>, index: Int) {}
    override fun removeChildNative(childImpl: NativeImpl<*>) {}
    override fun clearChildrenNative() {}
}

private class DockFakeTextPeer(prefix: String) : DockStubNativeImpl(prefix), TextNativeImpl<Any> {
    private var txt: String = ""
    private var maxL: Int? = null
    override fun setText(text: String) { txt = text }
    override fun getText(): String = txt
    override fun setMaxLines(maxLines: Int?) { maxL = maxLines }
    override fun getMaxLines(): Int? = maxL
}

private class DockFakeWorkspacePeer : DockStubNativeImpl("dock-workspace"), DockWorkspaceNativeImpl<Any> {
    var modeName: String = ""
    var centralImpl: NativeImpl<*>? = null
    val attachedAreas = mutableMapOf<DockPosition, DockAreaNativeImpl<*>>()
    override fun addChildNative(childImpl: NativeImpl<*>, index: Int) {}
    override fun removeChildNative(childImpl: NativeImpl<*>) {}
    override fun clearChildrenNative() {}
    override fun setCentralDocumentNative(centralImpl: NativeImpl<*>?) { this.centralImpl = centralImpl }
    override fun attachDockAreaNative(position: DockPosition, areaImpl: DockAreaNativeImpl<*>) {
        attachedAreas[position] = areaImpl
    }
    override fun setWindowModeNative(modeName: String) { this.modeName = modeName }
}

private class DockFakeAreaPeer : DockStubNativeImpl("dock-area"), DockAreaNativeImpl<Any> {
    var pos: DockPosition = DockPosition.LEFT
    private var collapsed: Boolean = false
    override fun addChildNative(childImpl: NativeImpl<*>, index: Int) {}
    override fun removeChildNative(childImpl: NativeImpl<*>) {}
    override fun clearChildrenNative() {}
    override fun setPosition(position: DockPosition) { pos = position }
    override fun setCollapsed(collapsed: Boolean) { this.collapsed = collapsed }
    override fun isCollapsed(): Boolean = collapsed
}

private class DockFakeGroupPeer : DockStubNativeImpl("dock-group"), DockGroupNativeImpl<Any> {
    private var mode: DockGroupMode = DockGroupMode.TABS
    private var activeIdx: Int = 0
    override fun addChildNative(childImpl: NativeImpl<*>, index: Int) {}
    override fun removeChildNative(childImpl: NativeImpl<*>) {}
    override fun clearChildrenNative() {}
    override fun setGroupMode(mode: DockGroupMode) { this.mode = mode }
    override fun getGroupMode(): DockGroupMode = mode
    override fun setActivePanelIndex(index: Int) { activeIdx = index }
    override fun getActivePanelIndex(): Int = activeIdx
}

private class DockFakePanelPeer : DockStubNativeImpl("dock-panel"), DockPanelNativeImpl<Any> {
    private var title: String = ""
    private var icon: String? = null
    private var collapsed: Boolean = false
    private var floating: Boolean = false
    private var actions: List<DockHeaderAction> = emptyList()
    private var titleBar: TitleBar? = null
    var collapseListener: ((Boolean) -> Unit)? = null

    override fun addChildNative(childImpl: NativeImpl<*>, index: Int) {}
    override fun removeChildNative(childImpl: NativeImpl<*>) {}
    override fun clearChildrenNative() {}
    override fun setTitle(title: String) { this.title = title }
    override fun getTitle(): String = title
    override fun setIcon(icon: String?) { this.icon = icon }
    override fun setCollapsed(collapsed: Boolean) { this.collapsed = collapsed }
    override fun isCollapsed(): Boolean = collapsed
    override fun setOnCollapsedChanged(listener: ((Boolean) -> Unit)?) { collapseListener = listener }
    override fun setFloating(floating: Boolean) { this.floating = floating }
    override fun isFloating(): Boolean = floating
    override fun setHeaderActions(actions: List<DockHeaderAction>) { this.actions = actions }
    override fun getHeaderActions(): List<DockHeaderAction> = actions
    override fun applyTitleBarInstructions(titleBar: TitleBar?) { this.titleBar = titleBar }
    override fun getTitleBarInstructions(): TitleBar? = titleBar
}

private class DockFakeWindowPeer(
    override val supportsMultiWindow: Boolean = true
) : DockStubNativeImpl("window"), WindowNativeImpl<Any> {
    override val supportsCustomTitleBar: Boolean = true
    override val supportsEmbeddedMenuBarInTitleBar: Boolean = true
    private var title: String = ""
    private var size: Size = Size(1024, 768)
    private var state: WindowState = WindowState.NORMAL
    private var fullscreen: Boolean = false
    var focusListener: ((Boolean) -> Unit)? = null
    var closeRequestedListener: (() -> Boolean)? = null
    var shownCount = 0
    var closedCount = 0
    var frontCount = 0

    override fun getTitleCapabilities(): TitleCapabilities = TitleCapabilities(
        isSupported = true,
        isTitleBarRequired = true,
        supportsCustomTitleBar = true,
        supportsCustomComponents = true
    )
    override fun addChildNative(childImpl: NativeImpl<*>, index: Int) {}
    override fun removeChildNative(childImpl: NativeImpl<*>) {}
    override fun clearChildrenNative() {}
    override fun setTitle(title: String) { this.title = title }
    override fun getTitle(): String = title
    override fun setWindowSize(size: Size) { this.size = size }
    override fun getWindowSize(): Size = size
    override fun setWindowState(state: WindowState) { this.state = state }
    override fun getWindowState(): WindowState = state
    override fun setFullscreen(fullscreen: Boolean, cutoutMode: DisplayCutoutMode) { this.fullscreen = fullscreen }
    override fun isFullscreen(): Boolean = fullscreen
    override fun setFullscreenElement(elementImpl: NativeImpl<*>?, cutoutMode: DisplayCutoutMode) {}
    override fun applyTitleBarInstructions(titleBar: TitleBar?) {}
    override fun setMenuBarNative(menuBarImpl: MenuBarNativeImpl<*>?) {}
    override fun setNavBarNative(navBarImpl: NativeImpl<*>?) {}
    override fun setBottomNavigationBarNative(bottomNavImpl: NativeImpl<*>?) {}
    override fun showWindow() { shownCount++ }
    override fun closeWindow() { closedCount++ }
    override fun setOnWindowResize(listener: ((WindowConfiguration) -> Unit)?) {}
    override fun setOnWindowStateChanged(listener: ((WindowState) -> Unit)?) {}
    override fun setOnWindowFocusChanged(listener: ((Boolean) -> Unit)?) { focusListener = listener }
    override fun setOnWindowCloseRequested(listener: (() -> Boolean)?) { closeRequestedListener = listener }
    override fun configureAsToolModalWindow(
        ownerWindow: WindowNativeImpl<*>?,
        showInTaskbar: Boolean,
        minimizable: Boolean,
        alwaysOnTopOfOwner: Boolean
    ) {}
    override fun bringToFront() { frontCount++ }
}

private class DockFakeTabPeer(closable: Boolean) : DockStubNativeImpl("tab"), TabNativeImpl<Any> {
    var tabId: String = ""
    var title: String = ""
    var closable: Boolean = closable
    override fun addChildNative(childImpl: NativeImpl<*>, index: Int) {}
    override fun removeChildNative(childImpl: NativeImpl<*>) {}
    override fun clearChildrenNative() {}
    override fun setTabIdNative(id: String) { tabId = id }
    override fun setTitleNative(title: String) { this.title = title }
    override fun setIconNative(icon: String?) {}
    override fun setTooltipNative(tooltip: String?) {}
    override fun setClosableNative(closable: Boolean) { this.closable = closable }
    override fun setDirtyNative(dirty: Boolean) {}
    override fun setPinnedNative(pinned: Boolean) {}
    override fun setEditableNative(editable: Boolean) {}
    override fun setBadgeNative(badgeText: String?, variantCss: String?) {}
    override fun setSelectedNative(selected: Boolean) {}
    override fun setCustomHeaderComponentNative(customImpl: NativeImpl<*>?) {}
    override fun setOnCloseClicked(listener: (() -> Unit)?) {}
    override fun setOnTitleEdited(listener: ((String) -> Unit)?) {}
}

private class DockFakeTabContainerPeer : DockStubNativeImpl("tab-container"), TabContainerNativeImpl<Any> {
    private var selectedIdx: Int = 0
    var tabSelectedListener: ((Int) -> Unit)? = null
    var tabCloseListener: ((Int) -> Boolean)? = null
    override fun addChildNative(childImpl: NativeImpl<*>, index: Int) {}
    override fun removeChildNative(childImpl: NativeImpl<*>) {}
    override fun clearChildrenNative() {}
    override fun addTabNative(title: String, contentImpl: NativeImpl<*>, index: Int) {}
    override fun removeTabNative(index: Int) {}
    override fun setTabTitleNative(index: Int, title: String) {}
    override fun setSelectedTabIndex(index: Int, fadeTransition: Boolean) { selectedIdx = index }
    override fun getSelectedTabIndex(): Int = selectedIdx
    override fun setOnTabSelected(listener: ((Int) -> Unit)?) { tabSelectedListener = listener }
    override fun setOnTabCloseRequested(listener: ((Int) -> Boolean)?) { tabCloseListener = listener }
}

private class DockFakeToolPalettePeer : DockStubNativeImpl("tool-palette"), ToolPaletteNativeImpl<Any> {
    override fun addChildNative(childImpl: NativeImpl<*>, index: Int) {}
    override fun removeChildNative(childImpl: NativeImpl<*>) {}
    override fun clearChildrenNative() {}
    override fun setColumns(columns: Int) {}
    override fun setTools(tools: List<ToolPaletteItem>, activeToolId: String?) {}
    override fun setActiveToolId(toolId: String?) {}
    override fun setForegroundColor(color: RgbaColor) {}
    override fun setBackgroundColor(color: RgbaColor) {}
    override fun setOnToolSelected(listener: ((String) -> Unit)?) {}
    override fun setOnColorsSwapped(listener: ((RgbaColor, RgbaColor) -> Unit)?) {}
}

private class DockFakeMenuBarPeer : DockStubNativeImpl("menubar"), MenuBarNativeImpl<Any> {
    override fun addChildNative(childImpl: NativeImpl<*>, index: Int) {}
    override fun removeChildNative(childImpl: NativeImpl<*>) {}
    override fun clearChildrenNative() {}
}

private class DockFakeNativeFactory(
    var allowMultiWindow: Boolean = true
) : NativeFactory {
    override val backendTarget: BackendTarget = BackendTarget.Swing
    val createdWorkspaces = mutableListOf<DockFakeWorkspacePeer>()
    val createdWindows = mutableListOf<DockFakeWindowPeer>()
    val createdPanels = mutableListOf<DockFakePanelPeer>()
    val createdTabContainers = mutableListOf<DockFakeTabContainerPeer>()

    private fun unsupported(): Nothing = throw UnsupportedOperationException("Unused in DockWorkspaceAndFragmentCoverageTest")

    override fun createApplication(): ApplicationNativeImpl<*> = unsupported()
    override fun createWindow(): WindowNativeImpl<*> =
        DockFakeWindowPeer(allowMultiWindow).also { createdWindows.add(it) }
    override fun createMenuBar(): MenuBarNativeImpl<*> = DockFakeMenuBarPeer()
    override fun createMenu(): MenuNativeImpl<*> = unsupported()
    override fun createMenuItem(checkable: Boolean, radio: Boolean): MenuItemNativeImpl<*> = unsupported()
    override fun createContextMenu(): ContextMenuNativeImpl<*> = unsupported()
    override fun createDockWorkspace(): DockWorkspaceNativeImpl<*> =
        DockFakeWorkspacePeer().also { createdWorkspaces.add(it) }
    override fun createDockArea(): DockAreaNativeImpl<*> = DockFakeAreaPeer()
    override fun createDockGroup(): DockGroupNativeImpl<*> = DockFakeGroupPeer()
    override fun createDockPanel(): DockPanelNativeImpl<*> =
        DockFakePanelPeer().also { createdPanels.add(it) }
    override fun createDockWindow(): DockWindowNativeImpl<*> = unsupported()
    override fun createToolPalette(): ToolPaletteNativeImpl<*> = DockFakeToolPalettePeer()
    override fun createContainer(classPrefix: String): ContainerNativeImpl<*> = DockFakeContainerPeer(classPrefix)
    override fun createStyledContainer(classPrefix: String, tagName: String): StyledContainerNativeImpl<*> = unsupported()
    override fun createBookContainer(): BookContainerNativeImpl<*> = unsupported()
    override fun createScrollView(): ScrollViewNativeImpl<*> = unsupported()
    override fun createDivider(): DividerNativeImpl<*> = unsupported()
    override fun createText(tagName: String, classPrefix: String): TextNativeImpl<*> = DockFakeTextPeer(classPrefix)
    override fun createMarkdownView(): MarkdownViewNativeImpl<*> = unsupported()
    override fun createImage(): ImageNativeImpl<*> = unsupported()
    override fun createTable(): TableNativeImpl<*> = unsupported()
    override fun createButton(classPrefix: String): ButtonNativeImpl<*> = unsupported()
    override fun createStyledButton(classPrefix: String): StyledButtonNativeImpl<*> = unsupported()
    override fun createDropdown(): DropdownNativeImpl<*> = unsupported()
    override fun createTextInput(multiline: Boolean): TextInputNativeImpl<*> = unsupported()
    override fun createStyledTextInput(multiline: Boolean, classPrefix: String): StyledTextInputNativeImpl<*> = unsupported()
    override fun createSelect(editable: Boolean): SelectNativeImpl<*> = unsupported()
    override fun createCheckbox(switchStyle: Boolean, radioStyle: Boolean): CheckboxNativeImpl<*> = unsupported()
    override fun createRangeSlider(): RangeSliderNativeImpl<*> = unsupported()
    override fun createTab(closable: Boolean): TabNativeImpl<*> = DockFakeTabPeer(closable)
    override fun createTabContainer(): TabContainerNativeImpl<*> =
        DockFakeTabContainerPeer().also { createdTabContainers.add(it) }
    override fun createNavbar(): NavbarNativeImpl<*> = unsupported()
    override fun createBottomNavigationBar(): BottomNavigationBarNativeImpl<*> = unsupported()
    override fun createProgressBar(): ProgressBarNativeImpl<*> = unsupported()
    override fun createSpinner(): SpinnerNativeImpl<*> = unsupported()
    override fun createPopover(): PopoverNativeImpl<*> = unsupported()
    override fun createDialogWindow(): DialogWindowNativeImpl<*> = unsupported()
    override fun createFileBrowserDialog(): FileBrowserDialogNativeImpl = unsupported()
    override fun createStandardDialogs(): StandardDialogsNativeImpl = unsupported()
    override fun createLazyList(): LazyListNativeImpl<*> = unsupported()
    override fun createLazyGrid(): LazyGridNativeImpl<*> = unsupported()
    override fun createTreeView(): TreeViewNativeImpl<*> = unsupported()
    override fun createPermissionManager(): PermissionManagerNativeImpl = unsupported()
    override fun createSystemTray(): SystemTrayNativeImpl = unsupported()
    override fun createNetworkMonitor(): NetworkMonitorNativeImpl = unsupported()
}

@JestSuite
val dockWorkspaceAndFragmentCoverageSuite: JestSuiteNode = jestSuite("DockWorkspaceAndFragmentCoverageTest") {
    afterEach {
        GenericUI.resetForTests()
    }

    it("coversDockPanelPropertiesTitleBarHeaderActionsAndDetachReattach") {
        val factory = DockFakeNativeFactory()
        GenericUI.activeFactory = factory

        val win = Window(title = "DockPanel Host")
        val ws = DockWorkspace()
        val panel = DockPanel("layers", title = "Layers", preferredPosition = DockPosition.RIGHT)
        panel.preferredDockPosition = DockPosition.LEFT
        expect(panel.preferredPosition).toEqual(DockPosition.LEFT)

        var collapsedObserved: Boolean? = null
        panel.onCollapsedChanged = { collapsedObserved = it }
        expect(panel.toggleCollapsed()).toBe(true)
        expect(panel.isCollapsed).toBe(true)
        expect(collapsedObserved).toBe(true)
        panel.isCollapsible = false
        expect(panel.toggleCollapsed()).toBe(true)
        panel.isCollapsible = true

        var headerClicked = 0
        panel.addHeaderAction(DockHeaderAction("add", "Add", tooltip = "Add layer") { headerClicked++ })
        expect(panel.headerActions.size).toEqual(1)
        panel.headerActions.single().onClick()
        expect(headerClicked).toEqual(1)

        val tbBadge = Label("Live")
        val tb = TitleBar(customTitleBar = true).apply {
            addTrailing(tbBadge)
        }
        panel.titleBar = tb
        expect(panel.getTitleBar()).toEqual(tb)
        tb.heightPx = 40
        tb.notifyComponentsUpdated()

        panel.title = "Layers Updated"
        panel.iconSvgOrPath = "icons/layers.svg"
        panel.setFloating(true)
        expect(panel.isFloating).toBe(true)
        panel.setFloating(false)

        ws.addDockPanel(panel, DockPosition.LEFT)
        win.setContent(Container().apply { addChild(ws) })
        win.show(factory)

        val panelPeer = factory.createdPanels.single()
        expect(panelPeer.getTitle()).toEqual("Layers Updated")
        expect(panelPeer.getHeaderActions().size).toEqual(1)
        panelPeer.collapseListener?.invoke(false)
        expect(panel.isCollapsed).toBe(false)

        panel.detachToFloatingWindow(Rect(40, 50, 280, 420))
        expect(panel.isFloating).toBe(true)
        expect(ws.floatingWindows.containsKey("layers")).toBe(true)
        expect(ws.panelWindows.containsKey("layers")).toBe(true)
        expect(ws.hasDockedPanelsAt(DockPosition.FLOATING)).toBe(true)

        panel.reattachToDock(DockPosition.RIGHT)
        expect(panel.isFloating).toBe(false)
        expect(panel.preferredPosition).toEqual(DockPosition.RIGHT)

        win.close()
    }

    it("coversDockWorkspaceCompactDrawersEdgeSwipesPointerHandlersAndOverlayMode") {
        val ws = DockWorkspace(windowMode = StudioWindowMode.SINGLE_WINDOW, overlayMode = false)
        expect(ws.mode).toEqual(StudioWindowMode.SINGLE_WINDOW)
        expect(ws.isOverlayMode).toBe(false)

        // Add panels on all four peripheral edges
        val leftP = DockPanel("p-left", "Left")
        val rightP = DockPanel("p-right", "Right")
        val topP = DockPanel("p-top", "Top")
        val bottomP = DockPanel("p-bottom", "Bottom")
        ws.addDockPanel(leftP, DockPosition.LEFT)
        ws.addDockPanel(rightP, DockPosition.RIGHT)
        ws.addDockPanel(topP, DockPosition.TOP)
        ws.addDockPanel(bottomP, DockPosition.BOTTOM)

        val events = mutableListOf<Pair<DockPosition?, Float>>()
        ws.onMobileDrawerStateChanged = { pos, frac -> events.add(pos to frac) }

        // Not compact initially -> drawer actions & swipes are no-ops
        ws.viewportWidthDp = 1280
        ws.viewportHeightDp = 800
        ws.smallestScreenWidthDp = 800
        expect(ws.isCompactDrawerMode).toBe(false)
        expect(ws.openMobileDockDrawer(DockPosition.LEFT)).toBe(false)
        expect(ws.toggleMobileDockDrawer(DockPosition.LEFT)).toBe(false)
        expect(ws.beginEdgeSwipe(2f, 200f)).toBeNull()
        expect(ws.updateEdgeSwipe(100f, 200f)).toEqual(0f)
        expect(ws.endEdgeSwipe()).toBe(false)
        expect(ws.tapMainWorkspaceInCompactMode()).toBe(false)

        // Enter compact drawer mode
        ws.compactDrawerBreakpointDp = 700
        ws.mobileDrawerPolicy = DockMobileDrawerPolicy.AUTO
        ws.updateViewportMetrics(widthPx = 420, heightPx = 780, densityScale = 1.0f)
        expect(ws.isCompactDrawerMode).toBe(true)
        expect(ws.leftEdgeHandle.isVisible).toBe(true)
        expect(ws.rightEdgeHandle.isVisible).toBe(true)
        expect(ws.topEdgeHandle.isVisible).toBe(true)
        expect(ws.bottomEdgeHandle.isVisible).toBe(true)

        // Invalid drawer positions
        expect(ws.openMobileDockDrawer(DockPosition.CENTER)).toBe(false)
        expect(ws.openMobileDockDrawer(DockPosition.FLOATING)).toBe(false)
        expect(ws.toggleMobileDockDrawer(DockPosition.CENTER)).toBe(false)
        expect(ws.closeMobileDockDrawer()).toBe(false)

        // Toggle open/close
        expect(ws.toggleMobileDockDrawer(DockPosition.LEFT)).toBe(true)
        expect(ws.activeMobileDrawerPosition).toEqual(DockPosition.LEFT)
        expect(ws.toggleMobileDockDrawer(DockPosition.LEFT)).toBe(true)
        expect(ws.activeMobileDrawerPosition).toBeNull()

        // Swipe open from RIGHT, TOP, BOTTOM, and LEFT edges
        expect(ws.beginEdgeSwipe(418f, 300f)).toEqual(DockPosition.RIGHT)
        expect(ws.updateEdgeSwipe(300f, 300f) > 0f).toBe(true)
        expect(ws.endEdgeSwipe(velocityPxPerSec = 400f)).toBe(true)
        expect(ws.activeMobileDrawerPosition).toEqual(DockPosition.RIGHT)

        // Tap main area closes drawer
        expect(ws.tapMainWorkspaceInCompactMode()).toBe(true)
        expect(ws.activeMobileDrawerPosition).toBeNull()

        expect(ws.beginEdgeSwipe(200f, 5f)).toEqual(DockPosition.TOP)
        expect(ws.updateEdgeSwipe(200f, 150f) > 0f).toBe(true)
        expect(ws.endEdgeSwipe()).toBe(true)
        expect(ws.closeMobileDockDrawer()).toBe(true)

        expect(ws.beginEdgeSwipe(200f, 775f)).toEqual(DockPosition.BOTTOM)
        expect(ws.updateEdgeSwipe(200f, 600f) > 0f).toBe(true)
        // Negative velocity forces close
        expect(ws.endEdgeSwipe(velocityPxPerSec = -500f)).toBe(false)

        // Pointer callbacks on workspace, edge handles, center area, and scrim
        ws.leftEdgeHandle.onPointerDown?.invoke(PointerEvent(x = 2f, y = 100f))
        ws.leftEdgeHandle.onPointerMove?.invoke(PointerEvent(x = 120f, y = 100f))
        ws.leftEdgeHandle.onPointerUp?.invoke(PointerEvent(x = 120f, y = 100f))
        expect(ws.activeMobileDrawerPosition).toEqual(DockPosition.LEFT)

        // Short tap on edge handle opens immediately
        ws.closeMobileDockDrawer()
        ws.rightEdgeHandle.onPointerDown?.invoke(PointerEvent(x = 415f, y = 100f))
        ws.rightEdgeHandle.onPointerUp?.invoke(PointerEvent(x = 416f, y = 101f))
        expect(ws.activeMobileDrawerPosition).toEqual(DockPosition.RIGHT)

        // Tap on scrim closes drawer
        ws.mobileDrawerScrim.onClick?.invoke()
        expect(ws.activeMobileDrawerPosition).toBeNull()

        // Swipe-to-close from open drawer via workspace pointer events
        ws.openMobileDockDrawer(DockPosition.LEFT)
        ws.onPointerDown?.invoke(PointerEvent(x = 220f, y = 200f))
        ws.onPointerMove?.invoke(PointerEvent(x = 20f, y = 200f))
        ws.onPointerUp?.invoke(PointerEvent(x = 20f, y = 200f))
        expect(ws.activeMobileDrawerPosition).toBeNull()

        // Main area pointer tap when drawer is open
        ws.openMobileDockDrawer(DockPosition.LEFT)
        ws.centerArea.onPointerDown?.invoke(PointerEvent(x = 200f, y = 200f))
        ws.centerArea.onPointerUp?.invoke(PointerEvent(x = 201f, y = 201f))
        expect(ws.activeMobileDrawerPosition).toBeNull()

        // Edge handles toggle
        ws.showMobileEdgeHandles = false
        expect(ws.leftEdgeHandle.isVisible).toBe(false)

        // Exiting compact mode while drawer is open notifies listeners
        ws.openMobileDockDrawer(DockPosition.LEFT)
        ws.mobileDrawerPolicy = DockMobileDrawerPolicy.DISABLED
        expect(ws.activeMobileDrawerPosition).toBeNull()

        // Overlay mode + background component + clearing background
        val bg = Container("div", "viewport-bg")
        ws.setBackgroundComponent(bg, enableOverlay = true)
        expect(ws.backgroundComponent).toEqual(bg)
        expect(ws.isOverlayMode).toBe(true)
        expect(ws.hasClass("dock-workspace-overlay")).toBe(true)
        ws.setBackgroundComponent(null, enableOverlay = false)
        expect(ws.backgroundComponent).toBeNull()
        expect(ws.hasClass("dock-workspace-overlay")).toBe(false)
    }

    it("coversDockWorkspaceLayoutStateDocumentsToolsAndAreas") {
        val ws = DockWorkspace()
        var modeChanges = 0
        var activeDocEvents = mutableListOf<String?>()
        ws.onWindowModeChanged = { modeChanges++ }
        ws.onActiveDocumentChanged = { activeDocEvents.add(it?.id) }

        val palette = ToolPalette(columns = 2)
        ws.setToolPalette(palette)
        expect(ws.toolPalette).toEqual(palette)

        val customCenter = DockArea(DockPosition.CENTER)
        ws.attachDockArea(DockPosition.CENTER, customCenter)
        ws.attachDockArea(DockPosition.TOP, DockArea(DockPosition.TOP))
        ws.attachDockArea(DockPosition.BOTTOM, DockArea(DockPosition.BOTTOM))
        ws.attachDockArea(DockPosition.LEFT, DockArea(DockPosition.LEFT))
        ws.attachDockArea(DockPosition.RIGHT, DockArea(DockPosition.RIGHT))
        expect(ws.getDockArea(DockPosition.CENTER)).toEqual(customCenter)

        val p1 = DockPanel("inspector", "Inspector", preferredPosition = DockPosition.RIGHT)
        val p2 = DockPanel("console", "Console", preferredPosition = DockPosition.BOTTOM)
        ws.dockPanel(p1, DockPosition.RIGHT)
        ws.floatPanel(p2, Rect(10, 20, 300, 200))
        expect(ws.panels.size).toEqual(2)
        expect(p2.isFloating).toBe(true)

        val d1 = StudioDocument("doc-1", "Main", Container())
        val d2 = StudioDocument("doc-2", "Sheet", Container())
        ws.addDocument(d1).addDocument(d2)
        expect(ws.documents.size).toEqual(2)
        expect(ws.activeDocumentId).toEqual("doc-1")
        ws.selectDocument("doc-2")
        expect(ws.activeDocumentId).toEqual("doc-2")
        ws.selectDocument("missing")
        expect(ws.activeDocumentId).toEqual("doc-2")

        p1.isCollapsed = true
        val saved = ws.saveLayoutState()
        p1.isCollapsed = false
        ws.mode = StudioWindowMode.MULTI_WINDOW_MODE
        expect(p1.isFloating).toBe(true)
        ws.restoreLayoutState(saved)
        expect(ws.windowMode).toEqual(StudioWindowMode.SINGLE_WINDOW_MODE)
        expect(p1.isCollapsed).toBe(true)
        expect(modeChanges >= 2).toBe(true)

        expect(ws.removeDocument("doc-2")).toBe(true)
        expect(ws.activeDocumentId).toEqual("doc-1")
        expect(ws.removeDocument("doc-2")).toBe(false)

        // findOwnerWindow via FragmentContainer
        val win = Window(title = "ContainerHost")
        val fc = FragmentContainer(hostWindow = win)
        fc.addChild(ws)
        expect(ws.findOwnerWindow()).toEqual(win)
    }

    it("coversDockWorkspaceFragmentSingleAndMultiWindowLifecycle") {
        val factory = DockFakeNativeFactory(allowMultiWindow = true)
        GenericUI.activeFactory = factory

        val bg = Label("3D Viewport")
        val frag = DockWorkspaceFragment(
            initialMode = StudioWindowMode.SINGLE_WINDOW_MODE,
            initialBackgroundComponent = bg,
            overlayPanelsOverBackground = true
        )
        expect(frag.backgroundComponent).toEqual(bg)
        expect(frag.isOverlayMode).toBe(true)

        frag.mobileDrawerPolicy = DockMobileDrawerPolicy.AUTO
        frag.compactDrawerBreakpointDp = 640
        expect(frag.mobileDrawerPolicy).toEqual(DockMobileDrawerPolicy.AUTO)
        expect(frag.compactDrawerBreakpointDp).toEqual(640)

        val win = Window(title = "Studio Host")
        val fc = FragmentContainer(hostWindow = win)
        fc.setFragment(frag)
        win.setContent(fc)
        win.show(factory)

        val activeDocs = mutableListOf<String?>()
        val modeHistory = mutableListOf<StudioWindowMode>()
        frag.addOnActiveDocumentChangedListener { activeDocs.add(it?.documentId) }
        frag.addOnWindowModeChangedListener { modeHistory.add(it) }
        frag.setDocumentMenuBarFactory { MenuBar() }
        frag.setDocumentTitleBarFactory { TitleBar(customTitleBar = true).apply { heightPx = 38 } }
        frag.setToolPalette(ToolPalette())

        val overlayPanel = DockPanel("hud", "HUD")
        frag.addOverlayPanel(overlayPanel, DockPosition.LEFT, xOffsetPx = 16, yOffsetPx = 24)
        expect(overlayPanel.style.left).toEqual(CssLength.px(16))
        expect(overlayPanel.style.top).toEqual(CssLength.px(24))

        val doc1 = StudioDocument("d1", "Canvas 1", Container(), isDirty = false)
        val doc2 = StudioDocument("d2", "Canvas 2", Label("Leaf Content"), isDirty = true)
        frag.openDocument(doc1, activate = true)
        frag.openDocument(doc2, activate = false)
        // Re-opening existing activates it
        frag.openDocument(doc2, activate = true)
        expect(frag.documents.size).toEqual(2)
        expect(frag.activeDocument).toEqual(doc2)

        // Update metadata in single-window mode
        doc2.title = "Canvas 2*"
        doc2.onMetadataChanged?.invoke(doc2)

        // Resize & config changes & compact drawer back press
        frag.onResume()
        frag.onResize(400, 700)
        expect(frag.isCompactDrawerMode).toBe(true)
        expect(frag.openMobileDockDrawer(DockPosition.LEFT)).toBe(true)
        expect(frag.activeMobileDrawerPosition).toEqual(DockPosition.LEFT)
        expect(frag.activeMobileDrawerOpenFraction).toEqual(1f)
        expect(frag.onBackPressed()).toBe(true)
        expect(frag.activeMobileDrawerPosition).toBeNull()
        expect(frag.toggleMobileDockDrawer(DockPosition.LEFT)).toBe(true)
        expect(frag.closeMobileDockDrawer()).toBe(true)
        frag.onConfigurationChanged(WindowConfiguration(widthPx = 1400, heightPx = 900))
        expect(frag.isCompactDrawerMode).toBe(false)

        // Detach and reattach panel via fragment helper
        val detachedWin = frag.detachDockPanel(overlayPanel, Rect(50, 60, 260, 320))
        expect(frag.detachedPanelWindows.size).toEqual(1)
        expect(frag.detachedDockWindows.size).toEqual(1)
        frag.reattachDockWindow(detachedWin, DockPosition.RIGHT)
        expect(frag.detachedPanelWindows.isEmpty()).toBe(true)

        // Switch to MULTI_WINDOW_MODE -> spawns detached window for doc2
        frag.toggleWindowMode()
        expect(frag.windowMode).toEqual(StudioWindowMode.MULTI_WINDOW_MODE)
        expect(doc2.detachedDocumentWindow).toBeNotNull()
        doc2.title = "Canvas 2 Detached"
        doc2.onMetadataChanged?.invoke(doc2)

        //Simulate focus on doc1/doc2 window and opening a 3rd doc in multi-window mode
        val doc3 = StudioDocument("d3", "Canvas 3", Container())
        frag.openDocument(doc3, activate = true)
        expect(doc3.detachedDocumentWindow).toBeNotNull()

        // Guarded close request
        doc3.onCloseRequested = { false }
        expect(frag.closeDocument("d3")).toBe(false)
        doc3.onCloseRequested = { true }
        expect(frag.closeDocument("d3")).toBe(true)
        expect(frag.closeDocument("nonexistent")).toBe(false)

        // Switch back to SINGLE_WINDOW_MODE
        frag.toggleWindowMode()
        expect(frag.windowMode).toEqual(StudioWindowMode.SINGLE_WINDOW_MODE)
        expect(doc2.detachedDocumentWindow).toBeNull()

        // Tab container callbacks
        frag.documentTabContainer.isVisible = true
        frag.documentTabContainer.ensureNativeImpl()
        val tabPeer = factory.createdTabContainers.first()
        tabPeer.tabSelectedListener?.invoke(0)
        expect(frag.activeDocument).toEqual(doc1)
        expect(tabPeer.tabCloseListener?.invoke(1)).toBe(true)

        // Fallback when supportsMultiWindow is false
        val noMultiFactory = DockFakeNativeFactory(allowMultiWindow = false)
        GenericUI.activeFactory = noMultiFactory
        val singleWin = Window(title = "No Multi")
        val singleFc = FragmentContainer(hostWindow = singleWin)
        val singleFrag = DockWorkspaceFragment()
        singleFc.setFragment(singleFrag)
        singleWin.setContent(singleFc)
        singleWin.show(noMultiFactory)
        singleFrag.setWindowMode(StudioWindowMode.MULTI_WINDOW_MODE)
        expect(singleFrag.windowMode).toEqual(StudioWindowMode.SINGLE_WINDOW_MODE)

        win.close()
        singleWin.close()
    }
}
