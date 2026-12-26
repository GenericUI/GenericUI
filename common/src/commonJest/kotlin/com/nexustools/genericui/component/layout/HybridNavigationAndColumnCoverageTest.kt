package com.nexustools.genericui.component.layout

import com.nexustools.genericui.component.lazy.LazyList
import com.nexustools.genericui.component.tabs.ButtonTab
import com.nexustools.genericui.component.tabs.TabIconPlacement
import com.nexustools.genericui.component.typography.Label
import com.nexustools.genericui.core.GenericUI
import com.nexustools.genericui.core.NativeFactory
import com.nexustools.genericui.core.NativeImpl
import com.nexustools.genericui.enums.system.BackendTarget
import com.nexustools.genericui.enums.ui.Orientation
import com.nexustools.genericui.event.KeyEvent
import com.nexustools.genericui.event.PointerEvent
import com.nexustools.genericui.event.WheelEvent
import com.nexustools.genericui.geometry.Rect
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
import com.nexustools.genericui.style.css.ComputedStyle
import com.nexustools.genericui.style.css.CssStyleSheet
import com.nexustools.genericui.window.WindowConfiguration
import com.nexustools.knode.jest.dsl.JestSuite
import com.nexustools.knode.jest.dsl.JestSuiteNode
import com.nexustools.knode.jest.dsl.jestSuite

private open class HybCovStubNativeImpl(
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

private class HybCovContainerPeer(prefix: String) : HybCovStubNativeImpl(prefix), ContainerNativeImpl<Any> {
    override fun addChildNative(childImpl: NativeImpl<*>, index: Int) {}
    override fun removeChildNative(childImpl: NativeImpl<*>) {}
    override fun clearChildrenNative() {}
}

private class HybCovTextPeer(prefix: String) : HybCovStubNativeImpl(prefix), TextNativeImpl<Any> {
    private var t = ""
    private var maxL: Int? = null
    override fun setText(text: String) { t = text }
    override fun getText(): String = t
    override fun setMaxLines(maxLines: Int?) { maxL = maxLines }
    override fun getMaxLines(): Int? = maxL
}

private class HybCovTabPeer(closable: Boolean) : HybCovStubNativeImpl("tab"), TabNativeImpl<Any> {
    var closable = closable
    override fun addChildNative(childImpl: NativeImpl<*>, index: Int) {}
    override fun removeChildNative(childImpl: NativeImpl<*>) {}
    override fun clearChildrenNative() {}
    override fun setTabIdNative(id: String) {}
    override fun setTitleNative(title: String) {}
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

private class HybCovTabContainerPeer : HybCovStubNativeImpl("tab-container"), TabContainerNativeImpl<Any> {
    private var sel = 0
    override fun addChildNative(childImpl: NativeImpl<*>, index: Int) {}
    override fun removeChildNative(childImpl: NativeImpl<*>) {}
    override fun clearChildrenNative() {}
    override fun addTabNative(title: String, contentImpl: NativeImpl<*>, index: Int) {}
    override fun removeTabNative(index: Int) {}
    override fun setTabTitleNative(index: Int, title: String) {}
    override fun setSelectedTabIndex(index: Int, fadeTransition: Boolean) { sel = index }
    override fun getSelectedTabIndex(): Int = sel
    override fun setOnTabSelected(listener: ((Int) -> Unit)?) {}
}

private class HybCovBottomNavPeer : HybCovStubNativeImpl("bottomnav"), BottomNavigationBarNativeImpl<Any> {
    private var sel: String? = null
    override fun setItems(items: List<Triple<String, String, String?>>) {}
    override fun setSelectedItemId(itemId: String) { sel = itemId }
    override fun getSelectedItemId(): String? = sel
    override fun setOnItemSelected(listener: ((String) -> Unit)?) {}
}

private class HybCovLazyListPeer : HybCovStubNativeImpl("lazylist"), LazyListNativeImpl<Any> {
    override fun addChildNative(childImpl: NativeImpl<*>, index: Int) {}
    override fun removeChildNative(childImpl: NativeImpl<*>) {}
    override fun clearChildrenNative() {}
    override fun setOrientation(orientation: Orientation) {}
    override fun setItemCount(count: Int, itemFactory: (index: Int) -> NativeImpl<*>) {}
    override fun notifyItemRangeChanged(startIndex: Int, count: Int) {}
    override fun scrollToIndex(index: Int) {}
}

private class HybCovFactory : NativeFactory {
    override val backendTarget: BackendTarget = BackendTarget.Swing
    private fun unsupported(): Nothing = throw UnsupportedOperationException("Unused in HybridNavigationAndColumnCoverageTest")
    override fun createApplication(): ApplicationNativeImpl<*> = unsupported()
    override fun createWindow(): WindowNativeImpl<*> = unsupported()
    override fun createMenuBar(): MenuBarNativeImpl<*> = unsupported()
    override fun createMenu(): MenuNativeImpl<*> = unsupported()
    override fun createMenuItem(checkable: Boolean, radio: Boolean): MenuItemNativeImpl<*> = unsupported()
    override fun createContextMenu(): ContextMenuNativeImpl<*> = unsupported()
    override fun createDockWorkspace(): DockWorkspaceNativeImpl<*> = unsupported()
    override fun createDockArea(): DockAreaNativeImpl<*> = unsupported()
    override fun createDockGroup(): DockGroupNativeImpl<*> = unsupported()
    override fun createDockPanel(): DockPanelNativeImpl<*> = unsupported()
    override fun createDockWindow(): DockWindowNativeImpl<*> = unsupported()
    override fun createToolPalette(): ToolPaletteNativeImpl<*> = unsupported()
    override fun createContainer(classPrefix: String): ContainerNativeImpl<*> = HybCovContainerPeer(classPrefix)
    override fun createStyledContainer(classPrefix: String, tagName: String): StyledContainerNativeImpl<*> = unsupported()
    override fun createBookContainer(): BookContainerNativeImpl<*> = unsupported()
    override fun createScrollView(): ScrollViewNativeImpl<*> = unsupported()
    override fun createDivider(): DividerNativeImpl<*> = unsupported()
    override fun createText(tagName: String, classPrefix: String): TextNativeImpl<*> = HybCovTextPeer(classPrefix)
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
    override fun createTab(closable: Boolean): TabNativeImpl<*> = HybCovTabPeer(closable)
    override fun createTabContainer(): TabContainerNativeImpl<*> = HybCovTabContainerPeer()
    override fun createNavbar(): NavbarNativeImpl<*> = unsupported()
    override fun createBottomNavigationBar(): BottomNavigationBarNativeImpl<*> = HybCovBottomNavPeer()
    override fun createProgressBar(): ProgressBarNativeImpl<*> = unsupported()
    override fun createSpinner(): SpinnerNativeImpl<*> = unsupported()
    override fun createPopover(): PopoverNativeImpl<*> = unsupported()
    override fun createDialogWindow(): DialogWindowNativeImpl<*> = unsupported()
    override fun createFileBrowserDialog(): FileBrowserDialogNativeImpl = unsupported()
    override fun createStandardDialogs(): StandardDialogsNativeImpl = unsupported()
    override fun createLazyList(): LazyListNativeImpl<*> = HybCovLazyListPeer()
    override fun createLazyGrid(): LazyGridNativeImpl<*> = unsupported()
    override fun createTreeView(): TreeViewNativeImpl<*> = unsupported()
    override fun createPermissionManager(): PermissionManagerNativeImpl = unsupported()
    override fun createSystemTray(): SystemTrayNativeImpl = unsupported()
    override fun createNetworkMonitor(): NetworkMonitorNativeImpl = unsupported()
}

private class HybCovMountHost(private val factory: NativeFactory) : Container() {
    override fun resolveActiveFactory(): NativeFactory? = factory
}

@JestSuite
val hybridNavigationAndColumnCoverageSuite: JestSuiteNode = jestSuite("HybridNavigationAndColumnCoverageTest") {
    afterEach {
        GenericUI.resetForTests()
    }

    it("coversHybridSplitNavigationLayoutAndContainerSectionsBadgesPrewarmAndModes") {
        val factory = HybCovFactory()
        val host = HybCovMountHost(factory)

        val navContainer = HybridSplitNavigationContainer(inColumnMode = false)
        navContainer.breakpointSpec = HybridBreakpointSpec.DEFAULT
        navContainer.topTabIconPlacement = TabIconPlacement.TOP
        expect(navContainer.topTabIconPlacement).toEqual(TabIconPlacement.TOP)

        val selectedLog = mutableListOf<String>()
        navContainer.onSectionSelected = { selectedLog.add(it) }

        val lazyContent = LazyList().apply {
            setItems(10, onLoadItem = { idx -> Label("Item $idx") })
        }
        val sec1 = Container().apply { addChild(Label("Home View")) }
        val sec2 = Container().apply { addChild(lazyContent) }
        val sec3 = Container().apply { addChild(Label("Queue View")) }

        navContainer.addSection(id = "home", title = "Home", icon = "icons/home.svg", badge = "3", content = sec1)
        navContainer.addSection(id = "library", title = "Library", icon = "icons/lib.svg", content = sec2)
        // Replacing existing section id removes old before re-adding
        navContainer.addSection(id = "queue", title = "Queue", content = sec3)
        navContainer.addSection(id = "queue", title = "Queue 2", content = sec3)

        var btnActionCount = 0
        navContainer.addButtonSection(id = "add", title = "Add", icon = "icons/plus.svg") { btnActionCount++ }
        navContainer.addButtonSection(ButtonTab(title = "Sync", id = "sync") { btnActionCount++ })

        expect(navContainer.sectionCount).toEqual(5)
        expect(navContainer.sectionIds.size).toEqual(5)
        expect(navContainer.getSectionComponent("home")).toEqual(sec1)
        expect(navContainer.getSectionTitle("queue")).toEqual("Queue 2")
        expect(navContainer.getSectionBadge("home")).toEqual("3")
        navContainer.setSectionBadge("home", "7")
        expect(navContainer.getSectionBadge("home")).toEqual("7")

        val header = Label("Filter Bar").apply { isVisible = false }
        navContainer.setHeaderComponent(header)
        expect(navContainer.getHeaderComponent()).toEqual(header)
        expect(navContainer.headerSlot.isVisible).toBe(true)

        // Mount into host and apply stylesheet -> exercises prewarming & stale stylesheet paths
        val sheet = CssStyleSheet.parse(".gui-hybrid-split-navigation { padding: 4px; }")
        host.addChild(navContainer)
        navContainer.applyStyleSheet(sheet, 1200)

        // Switch sections & click button section
        expect(navContainer.selectSection("library")).toBe(true)
        expect(navContainer.selectedSectionId).toEqual("library")
        expect(navContainer.selectSection("add")).toBe(false)
        expect(btnActionCount).toEqual(1)

        // Responsive switching between column and compact modes
        navContainer.updateViewport(1280, 800)
        expect(navContainer.inColumnMode).toBe(true)
        expect(navContainer.topTabLayout.isVisible).toBe(true)
        expect(navContainer.bottomNavigationBar.isVisible).toBe(false)

        navContainer.applyWindowConfiguration(WindowConfiguration(widthPx = 400, heightPx = 750, smallestScreenWidthDp = 400))
        expect(navContainer.inColumnMode).toBe(false)
        expect(navContainer.bottomNavigationBar.isVisible).toBe(true)

        navContainer.layout.onResize(1100, 720)
        expect(navContainer.inColumnMode).toBe(true)

        // Removing active section selects next available section
        expect(navContainer.removeSection("library")).toBe(true)
        expect(navContainer.selectedSectionId).toEqual("home")
        expect(navContainer.removeSection("missing")).toBe(false)
        navContainer.setHeaderComponent(null)
        expect(navContainer.headerSlot.isVisible).toBe(false)
    }

    it("coversHybridColumnLayoutFoldModesTabPlacementFullscreenPolicyAndConfigs") {
        val container = HybridColumnContainer(
            foldMode = HybridFoldMode.PIN_FIRST_COLUMN_TOP,
            tabPlacement = HybridTabPlacement.ADAPTIVE_TOP_IN_COLUMNS_BOTTOM_IN_SINGLE,
            fullscreenPolicy = HybridFullscreenPolicy.MANUAL_ONLY
        )
        val col1 = Container().apply { addChild(Label("Primary")) }
        val col2 = Container().apply { addChild(Label("Secondary")) }
        val col3 = Container().apply { addChild(Label("Tertiary")) }
        container.addColumn("c1", "Primary", component = col1)
        container.addColumn("c2", "Secondary", component = col2)
        container.addColumn("c3", "Tertiary", component = col3)

        expect(container.columnSpecs.size).toEqual(3)
        expect(container.visibleColumnSpecs.size).toEqual(3)
        expect(container.getColumnSpec("c1")?.title).toEqual("Primary")
        expect(container.getColumnComponent("c2")).toEqual(col2)
        container.setHeaderComponent(Label("Header"))
        container.setBottomDockComponent(Label("Footer"))
        expect(container.headerSlot.children.size).toEqual(1)
        expect(container.bottomDockSlot.children.size).toEqual(1)

        // Change foldMode, tabPlacement, breakpointSpec, and fullscreenPolicy dynamically
        container.foldMode = HybridFoldMode.COLLAPSE_ALL_COLUMNS_TO_TABS
        container.tabPlacement = HybridTabPlacement.BOTTOM_NAV
        container.breakpointSpec = HybridBreakpointSpec(columnBreakpointDp = 700)

        // Config with densityScale != 1f exercises scaled dp conversion & fullscreen sync
        container.applyWindowConfiguration(
            WindowConfiguration(
                widthPx = 1800,
                heightPx = 1000,
                densityScale = 2.0f,
                smallestScreenWidthDp = 500,
                isFullscreen = true
            )
        )
        container.layout.onResize(1600, 900)
        expect(container.viewportWidthDp).toEqual(800)
        expect(container.viewportHeightDp).toEqual(450)
        expect(container.selectTab("c2")).toBe(true)
        expect(container.activeTabColumnId).toEqual("c2")

        // Toggle fullscreenPolicy to DISABLED and back to AUTO_FULLSCREEN_ON_PHONE_LANDSCAPE
        container.fullscreenPolicy = HybridFullscreenPolicy.DISABLED
        expect(container.fullscreenController).toBeNull()
        container.enableDynamicFullscreen(HybridFullscreenPolicy.AUTO_FULLSCREEN_ON_PHONE_LANDSCAPE)
        expect(container.fullscreenController).toBeNotNull()
        expect(container.isFullscreen()).toBe(true)
        expect(container.toggleFullscreen()).toBe(false)
        expect(container.isFullscreen()).toBe(false)
        expect(container.toggleFullscreen()).toBe(true)
        expect(container.isFullscreen()).toBe(true)
        container.setFullscreen(false)
        expect(container.isFullscreen()).toBe(false)

        container.applyWindowConfiguration(
            WindowConfiguration(
                widthPx = 900,
                heightPx = 420,
                densityScale = 1.0f,
                smallestScreenWidthDp = 420,
                isFullscreen = false
            )
        )
        container.setColumnVisible("c3", false)
        expect(container.visibleColumnSpecs.size).toEqual(2)
        expect(container.removeColumn("c3")).toBe(true)
        container.disableDynamicFullscreen()
        container.clearColumns()
        expect(container.columnSpecs.isEmpty()).toBe(true)
    }

    it("hybridColumnLayoutModeSwitchesPreserveNativePeersAndDisposeDetachesUnmountedPeers") {
        val factory = HybCovFactory()
        val host = HybCovMountHost(factory)
        GenericUI.initialize(factory)

        val container = HybridColumnContainer(
            foldMode = HybridFoldMode.PIN_FIRST_COLUMN_TOP,
            tabPlacement = HybridTabPlacement.TOP_TABS
        )
        val col1 = Container().apply { addChild(Label("Primary Video")) }
        val col2 = Container().apply { addChild(Label("Secondary Library")) }
        val col3 = Container().apply { addChild(Label("Tertiary Queue")) }
        container.addColumn("c1", "Primary", component = col1)
        container.addColumn("c2", "Secondary", component = col2)
        container.addColumn("c3", "Tertiary", component = col3)
        host.addChild(container)
        host.ensureNativeImpl()

        // Wide COLUMNS mode realizes all 3 column peers in columnsRow
        container.layout.updateViewport(1280, 800, smallestScreenWidthDp = 800, isMobileTarget = false)
        val col1Peer = col1.ensureNativeImpl()!!
        val col2Peer = col2.ensureNativeImpl()!!
        val col3Peer = col3.ensureNativeImpl()!!
        expect(col1Peer.isDisposed).toBe(false)
        expect(col2Peer.isDisposed).toBe(false)
        expect(col3Peer.isDisposed).toBe(false)

        // COLUMNS -> ISOLATED (PiP) -> COLUMNS preserves nativeImpl identity
        container.layout.fullscreenTargetColumnIndex = 0
        container.layout.forcedLayoutMode = HybridLayoutMode.ISOLATED
        expect(container.layoutMode).toEqual(HybridLayoutMode.ISOLATED)
        expect(col1.nativeImpl === col1Peer).toBe(true)
        expect(col1Peer.isDisposed).toBe(false)

        container.layout.forcedLayoutMode = null
        expect(container.layoutMode).toEqual(HybridLayoutMode.COLUMNS)
        expect(col1.nativeImpl === col1Peer).toBe(true)
        expect(col2.nativeImpl === col2Peer).toBe(true)
        expect(col3.nativeImpl === col3Peer).toBe(true)

        // SINGLE <-> COLUMNS preserves column component peers across inactive/active tabs
        container.layout.updateViewport(390, 844, smallestScreenWidthDp = 390, isMobileTarget = true)
        expect(container.layoutMode).toEqual(HybridLayoutMode.SINGLE)
        container.selectTab("c2")
        expect(col2.nativeImpl === col2Peer).toBe(true)
        expect(col2Peer.isDisposed).toBe(false)
        expect(col3.nativeImpl === col3Peer).toBe(true)
        expect(col3Peer.isDisposed).toBe(false)

        // Removing an inactive/detached column still disposes its preserved peer
        expect(container.removeColumn("c3")).toBe(true)
        expect(col3Peer.isDisposed).toBe(true)
        expect(col3.nativeImpl).toBeNull()

        container.layout.updateViewport(1280, 800, smallestScreenWidthDp = 800, isMobileTarget = false)
        expect(container.layoutMode).toEqual(HybridLayoutMode.COLUMNS)
        expect(col1.nativeImpl === col1Peer).toBe(true)
        expect(col2.nativeImpl === col2Peer).toBe(true)

        // Layout dispose detaches unmounted structural/registered peers
        val col1PeerBeforeDispose = col1.nativeImpl
        val singleStackPeer = container.layout.singleStack.nativeImpl
        container.layout.dispose()
        if (singleStackPeer != null && container.layout.singleStack.parent == null) {
            expect(singleStackPeer.isDisposed).toBe(true)
        }
        expect(col1PeerBeforeDispose?.isDisposed).toBe(false) // still attached in columnsRow -> disposed with host
        host.dispose()
        expect(col1PeerBeforeDispose?.isDisposed).toBe(true)
    }
}
