package com.nexustools.genericui.component.tabs

import com.nexustools.genericui.component.fragment.Fragment
import com.nexustools.genericui.component.layout.Container
import com.nexustools.genericui.component.media.Image
import com.nexustools.genericui.component.typography.Label
import com.nexustools.genericui.core.GenericUI
import com.nexustools.genericui.core.NativeFactory
import com.nexustools.genericui.core.NativeImpl
import com.nexustools.genericui.enums.css.CssDisplay
import com.nexustools.genericui.enums.fragment.FragmentState
import com.nexustools.genericui.enums.system.BackendTarget
import com.nexustools.genericui.enums.ui.ObjectFit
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
import com.nexustools.genericui.resources.ResourceID
import com.nexustools.genericui.resources.ResourceType
import com.nexustools.genericui.style.css.ComputedStyle
import com.nexustools.genericui.style.css.CssLength
import com.nexustools.genericui.style.css.CssStyleSheet
import com.nexustools.knode.jest.dsl.JestSuite
import com.nexustools.knode.jest.dsl.JestSuiteNode
import com.nexustools.knode.jest.dsl.jestSuite

private open class TabCovStubNativeImpl(
    override val componentClassPrefix: String
) : NativeImpl<Any> {
    override val nativeWidget: Any = Any()
    override var isDisposed: Boolean = false
    private var className: String = ""
    private var visible: Boolean = true
    private var enabled: Boolean = true
    private var tooltip: String? = null
    var clickListener: (() -> Unit)? = null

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
    override fun setOnClick(listener: (() -> Unit)?) { clickListener = listener }
    override fun setOnDoubleClick(listener: (() -> Unit)?) {}
    override fun setOnContextMenu(listener: ((PointerEvent) -> Unit)?) {}
    override fun setOnPointerDown(listener: ((PointerEvent) -> Unit)?) {}
    override fun setOnPointerMove(listener: ((PointerEvent) -> Unit)?) {}
    override fun setOnPointerUp(listener: ((PointerEvent) -> Unit)?) {}
    override fun setOnWheel(listener: ((WheelEvent) -> Unit)?) {}
    override fun setOnKeyDown(listener: ((KeyEvent) -> Unit)?) {}
    override fun setOnKeyUp(listener: ((KeyEvent) -> Unit)?) {}
}

private class TabCovContainerPeer(prefix: String) : TabCovStubNativeImpl(prefix), ContainerNativeImpl<Any> {
    override fun addChildNative(childImpl: NativeImpl<*>, index: Int) {}
    override fun removeChildNative(childImpl: NativeImpl<*>) {}
    override fun clearChildrenNative() {}
}

private class TabCovTextPeer(prefix: String) : TabCovStubNativeImpl(prefix), TextNativeImpl<Any> {
    private var text: String = ""
    private var maxL: Int? = null
    override fun setText(text: String) { this.text = text }
    override fun getText(): String = text
    override fun setMaxLines(maxLines: Int?) { maxL = maxLines }
    override fun getMaxLines(): Int? = maxL
}

private class TabCovImagePeer : TabCovStubNativeImpl("img"), ImageNativeImpl<Any> {
    private var url: String? = null
    private var fit: ObjectFit = ObjectFit.CONTAIN
    override fun setSourceUrl(url: String?) { this.url = url }
    override fun getSourceUrl(): String? = url
    override fun setFallbackText(fallback: String?) {}
    override fun setObjectFit(fit: ObjectFit) { this.fit = fit }
    override fun getObjectFit(): ObjectFit = fit
}

private class TabCovTabPeer(closable: Boolean) : TabCovStubNativeImpl("tab"), TabNativeImpl<Any> {
    var tabId: String = ""
    var title: String = ""
    var icon: String? = null
    var iconSizePx: Int = 20
    var iconPlacement: TabIconPlacement = TabIconPlacement.START
    var tint: Boolean = true
    var tabTooltipState: String? = null
    var closable: Boolean = closable
    var dirty: Boolean = false
    var pinned: Boolean = false
    var editable: Boolean = false
    var badge: String? = null
    var selected: Boolean = false
    var customHeader: NativeImpl<*>? = null
    var closeListener: (() -> Unit)? = null
    var titleEditedListener: ((String) -> Unit)? = null

    override fun addChildNative(childImpl: NativeImpl<*>, index: Int) {}
    override fun removeChildNative(childImpl: NativeImpl<*>) {}
    override fun clearChildrenNative() {}
    override fun setTabIdNative(id: String) { tabId = id }
    override fun setTitleNative(title: String) { this.title = title }
    override fun setIconNative(icon: String?) { this.icon = icon }
    override fun setIconSizePxNative(sizePx: Int) { iconSizePx = sizePx }
    override fun setIconPlacementNative(placement: TabIconPlacement) { iconPlacement = placement }
    override fun setTintImageToThemeNative(tintToTheme: Boolean) { tint = tintToTheme }
    override fun setTooltipNative(tooltip: String?) { tabTooltipState = tooltip }
    override fun setClosableNative(closable: Boolean) { this.closable = closable }
    override fun setDirtyNative(dirty: Boolean) { this.dirty = dirty }
    override fun setPinnedNative(pinned: Boolean) { this.pinned = pinned }
    override fun setEditableNative(editable: Boolean) { this.editable = editable }
    override fun setBadgeNative(badgeText: String?, variantCss: String?) { badge = badgeText }
    override fun setSelectedNative(selected: Boolean) { this.selected = selected }
    override fun setCustomHeaderComponentNative(customImpl: NativeImpl<*>?) { customHeader = customImpl }
    override fun setOnCloseClicked(listener: (() -> Unit)?) { closeListener = listener }
    override fun setOnTitleEdited(listener: ((String) -> Unit)?) { titleEditedListener = listener }
}

private class TabCovContainerTabPeer(
    override val supportsNativeFadeTransition: Boolean = false,
    override val defaultTabPosition: TabPosition = TabPosition.TOP,
    override val defaultTabBarStyle: TabBarStyle = TabBarStyle.TABS
) : TabCovStubNativeImpl("tab-container"), TabContainerNativeImpl<Any> {
    var tabPos: TabPosition = TabPosition.TOP
    var barStyle: TabBarStyle = TabBarStyle.TABS
    var fullWidth: Boolean = false
    var selectedIdx: Int = 0
    val addedTabs = mutableListOf<String>()
    val addedButtons = mutableListOf<TabNativeImpl<*>>()
    val removedIndices = mutableListOf<Int>()
    val updatedTitles = mutableListOf<Pair<Int, String>>()
    var selectedListener: ((Int) -> Unit)? = null
    var closeRequestedListener: ((Int) -> Boolean)? = null

    override fun addChildNative(childImpl: NativeImpl<*>, index: Int) {}
    override fun removeChildNative(childImpl: NativeImpl<*>) {}
    override fun clearChildrenNative() {}
    override fun addTabNative(tabImpl: TabNativeImpl<*>, contentImpl: NativeImpl<*>, index: Int) {
        addedTabs.add((tabImpl as? TabCovTabPeer)?.tabId ?: "")
    }
    override fun addButtonTabNative(tabImpl: TabNativeImpl<*>, index: Int) {
        addedButtons.add(tabImpl)
    }
    override fun addTabNative(title: String, contentImpl: NativeImpl<*>, index: Int) {
        addedTabs.add(title)
    }
    override fun removeTabNative(index: Int) { removedIndices.add(index) }
    override fun setTabTitleNative(index: Int, title: String) { updatedTitles.add(index to title) }
    override fun setTabPositionNative(position: TabPosition) { tabPos = position }
    override fun setTabBarStyleNative(style: TabBarStyle) { barStyle = style }
    override fun setFullWidthTabsNative(fullWidth: Boolean) { this.fullWidth = fullWidth }
    override fun setSelectedTabIndex(index: Int, fadeTransition: Boolean) { selectedIdx = index }
    override fun getSelectedTabIndex(): Int = selectedIdx
    override fun setOnTabSelected(listener: ((Int) -> Unit)?) { selectedListener = listener }
    override fun setOnTabCloseRequested(listener: ((Int) -> Boolean)?) { closeRequestedListener = listener }
}

private class TabCovFactory(
    private val supportsNativeFade: Boolean = false,
    private val defaultTabPosition: TabPosition = TabPosition.TOP,
    private val defaultTabBarStyle: TabBarStyle = TabBarStyle.TABS
) : NativeFactory {
    override val backendTarget: BackendTarget = BackendTarget.Swing
    val createdTabContainers = mutableListOf<TabCovContainerTabPeer>()
    val createdTabs = mutableListOf<TabCovTabPeer>()

    private fun unsupported(): Nothing = throw UnsupportedOperationException("Unused in TabAndFragmentTabContainerCoverageTest")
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
    override fun createContainer(classPrefix: String): ContainerNativeImpl<*> = TabCovContainerPeer(classPrefix)
    override fun createStyledContainer(classPrefix: String, tagName: String): StyledContainerNativeImpl<*> = unsupported()
    override fun createBookContainer(): BookContainerNativeImpl<*> = unsupported()
    override fun createScrollView(): ScrollViewNativeImpl<*> = unsupported()
    override fun createDivider(): DividerNativeImpl<*> = unsupported()
    override fun createText(tagName: String, classPrefix: String): TextNativeImpl<*> = TabCovTextPeer(classPrefix)
    override fun createMarkdownView(): MarkdownViewNativeImpl<*> = unsupported()
    override fun createImage(): ImageNativeImpl<*> = TabCovImagePeer()
    override fun createTable(): TableNativeImpl<*> = unsupported()
    override fun createButton(classPrefix: String): ButtonNativeImpl<*> = unsupported()
    override fun createStyledButton(classPrefix: String): StyledButtonNativeImpl<*> = unsupported()
    override fun createDropdown(): DropdownNativeImpl<*> = unsupported()
    override fun createTextInput(multiline: Boolean): TextInputNativeImpl<*> = unsupported()
    override fun createStyledTextInput(multiline: Boolean, classPrefix: String): StyledTextInputNativeImpl<*> = unsupported()
    override fun createSelect(editable: Boolean): SelectNativeImpl<*> = unsupported()
    override fun createCheckbox(switchStyle: Boolean, radioStyle: Boolean): CheckboxNativeImpl<*> = unsupported()
    override fun createRangeSlider(): RangeSliderNativeImpl<*> = unsupported()
    override fun createTab(closable: Boolean): TabNativeImpl<*> =
        TabCovTabPeer(closable).also { createdTabs.add(it) }
    override fun createTabContainer(): TabContainerNativeImpl<*> =
        TabCovContainerTabPeer(
            supportsNativeFadeTransition = supportsNativeFade,
            defaultTabPosition = defaultTabPosition,
            defaultTabBarStyle = defaultTabBarStyle
        ).also { createdTabContainers.add(it) }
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

private class TabCovMountHost(private val factory: NativeFactory) : Container() {
    override fun resolveActiveFactory(): NativeFactory? = factory
}

private class SampleTabFragment(val tag: String) : Fragment() {
    var created = 0
    var stopped = 0
    var destroyed = 0
    override fun onCreate(savedState: com.nexustools.genericui.component.fragment.FragmentBundle?) {
        super.onCreate(savedState)
        created++
    }
    override fun onStop() {
        super.onStop()
        stopped++
    }
    override fun onDestroy() {
        super.onDestroy()
        destroyed++
    }
}

@JestSuite
val tabAndFragmentTabContainerCoverageSuite: JestSuiteNode = jestSuite("TabAndFragmentTabContainerCoverageTest") {
    afterEach {
        GenericUI.resetForTests()
    }

    it("coversTabContainerPropertiesButtonTabsOverloadsRemovalAndNativeCallbacks") {
        val factory = TabCovFactory(supportsNativeFade = false)
        val host = TabCovMountHost(factory)
        val tc = TabContainer(
            fadeTransition = true,
            tabPosition = TabPosition.TOP,
            tabBarStyle = TabBarStyle.TABS,
            adaptiveTabPosition = true
        )
        expect(tc.isTabsOnTop).toBe(true)
        expect(tc.isTabsOnBottom).toBe(false)
        tc.setTabsOnBottom()
        expect(tc.isTabsOnBottom).toBe(true)
        tc.updateAdaptiveTabPosition(inColumnMode = true)
        expect(tc.isTabsOnTop).toBe(true)
        tc.setTabsOnTop()

        val selectedIndices = mutableListOf<Int>()
        val selectedIds = mutableListOf<String>()
        val selectedEntries = mutableListOf<String>()
        val closeRequestedIds = mutableListOf<String>()
        tc.onTabSelected = { selectedIndices.add(it) }
        tc.onTabEntrySelected = { selectedEntries.add(it.id) }
        tc.setOnTabSelected { selectedIds.add(it) }
        tc.setOnTabCloseRequested { closeRequestedIds.add(it) }

        val c1 = Container().apply { style.display = CssDisplay.NONE }
        val c2 = Container()
        val c3 = Container()
        val customHeader = Label("Custom Header")

        tc.addTab(title = "Tab One", content = c1, id = "t1", icon = "icons/home.svg", closable = false)
        tc.addTab(tabComponent = customHeader, content = c2, id = "t2", title = "Tab Two", index = 1)
        var closeVeto = true
        var closedCallbackCount = 0
        val closeable = tc.addCloseableTab(
            title = "Doc",
            content = c3,
            id = "t3",
            isDirty = true,
            onCloseRequested = { !closeVeto }
        )
        closeable.onClosed = { closedCallbackCount++ }

        var buttonTabClicks = 0
        val btnTab = tc.addButtonTab(title = "New", id = "btn_new") { buttonTabClicks++ }

        // Adding a ButtonTab with content throws IllegalArgumentException
        var threwForButtonTab = false
        try {
            tc.addTab(btnTab, Container())
        } catch (_: IllegalArgumentException) {
            threwForButtonTab = true
        }
        expect(threwForButtonTab).toBe(true)

        // Mount into host with fake factory
        val sheet = CssStyleSheet.parse(".tab { color: #ffffff; }")
        tc.applyStyleSheet(sheet)
        host.addChild(tc)
        host.ensureNativeImpl()

        val peer = factory.createdTabContainers.single()
        tc.tabBarStyle = TabBarStyle.PILLS
        tc.fullWidthTabs = true
        expect(peer.barStyle).toEqual(TabBarStyle.PILLS)
        expect(peer.fullWidth).toBe(true)
        expect(peer.addedTabs.size).toEqual(3)
        expect(peer.addedButtons.size).toEqual(1)

        // Selecting ButtonTab triggers click without changing activeIndex
        tc.activeIndex = 3
        expect(buttonTabClicks).toEqual(1)
        expect(tc.selectedIndex).toEqual(0)
        expect(tc.selectTab("btn_new")).toBe(false)
        expect(buttonTabClicks).toEqual(2)
        tc.selectTab(btnTab)
        expect(buttonTabClicks).toEqual(3)

        // Native selection on ButtonTab triggers click & restores index
        peer.selectedListener?.invoke(3)
        expect(buttonTabClicks).toEqual(4)

        // Native selection on regular tab updates selectedIndex
        peer.selectedListener?.invoke(1)
        expect(tc.selectedIndex).toEqual(1)
        expect(selectedIds.contains("t2")).toBe(true)

        // Title, icon, image helpers
        val resId = ResourceID(0x7e010001, ResourceType.DRAWABLE, "ic_tab", "gui/drawable/ic_tab.svg")
        tc.updateTabTitle("t2", "*Updated Two", icon = "icons/new.svg")
        tc.setTabImage("t2", Image(src = "icons/pic.png"), tintToTheme = false)
        tc.setTabIcon("t2", resId, tintToTheme = true)
        tc.setActiveTab("t1")
        expect(tc.getTab("t1")?.title).toEqual("Tab One")
        expect(tc.getTab("missing")).toBeNull()

        // Close vetoed by tab, then vetoed by container, then allowed
        expect(tc.closeTab("t1")).toBe(false) // not closeable
        expect(tc.closeTab("t3")).toBe(false) // tab veto
        closeVeto = false
        tc.onTabCloseRequested = { false }
        expect(tc.closeTab("t3")).toBe(false) // container veto
        tc.onTabCloseRequested = { true }
        expect(peer.closeRequestedListener?.invoke(2)).toBe(true)
        expect(closeRequestedIds.contains("t3")).toBe(true)
        expect(closedCallbackCount).toEqual(1)

        // Visibility toggle re-syncs
        tc.isVisible = false
        tc.isVisible = true

        // Remove by tab object, out-of-bounds, and clearTabs
        expect(tc.removeTabAt(99)).toBeNull()
        val tabTwo = tc.getTab("t2")!!
        expect(tc.removeTab(tabTwo)).toBe(true)
        expect(tc.removeTab("missing")).toBe(false)
        tc.clearTabs()
        expect(tc.tabs.isEmpty()).toBe(true)
    }

    it("coversFragmentTabContainerLifecycleOverloadsSelectionAndCallbacks") {
        val factory = TabCovFactory(supportsNativeFade = false)
        val host = TabCovMountHost(factory)
        val ftc = FragmentTabContainer(
            fadeTransition = true,
            tabPosition = TabPosition.BOTTOM,
            tabBarStyle = TabBarStyle.PILLS,
            adaptiveTabPosition = true
        )
        expect(ftc.isTabsOnBottom).toBe(true)
        expect(ftc.isTabsOnTop).toBe(false)
        ftc.setTabsOnTop()
        expect(ftc.isTabsOnTop).toBe(true)
        ftc.updateAdaptiveTabPosition(inColumnMode = false)
        expect(ftc.isTabsOnBottom).toBe(true)
        ftc.setTabsOnBottom()

        val f1 = SampleTabFragment("f1")
        val f2 = SampleTabFragment("f2")
        val f3 = SampleTabFragment("f3")
        val f4 = SampleTabFragment("f4")

        val tabIdsSelected = mutableListOf<String>()
        val entriesSelected = mutableListOf<String>()
        val closedIds = mutableListOf<String>()
        ftc.onTabSelected = {}
        ftc.onFragmentTabSelected = { entriesSelected.add(it.id) }
        ftc.setOnTabSelected { tabIdsSelected.add(it) }
        ftc.setOnTabCloseRequested { closedIds.add(it) }

        ftc.addTab(title = "First", fragment = f1, id = "ft1", icon = "icons/f1.svg", closable = false)
        ftc.addTab(tabComponent = Label("Custom F2"), fragment = f2, id = "ft2", title = "Second", index = 1)
        ftc.addTab(title = "Third", fragment = f3, id = "ft3", closable = true)
        var veto = true
        var onClosedHits = 0
        val closeable = ftc.addCloseableTab(
            title = "Fourth",
            fragment = f4,
            id = "ft4",
            isDirty = true,
            onCloseRequested = { !veto }
        )
        closeable.onClosed = { onClosedHits++ }

        expect(ftc.entries.size).toEqual(4)
        expect(ftc.tabs.size).toEqual(4)

        host.addChild(ftc)
        host.ensureNativeImpl()
        val peer = factory.createdTabContainers.single()
        ftc.tabBarStyle = TabBarStyle.TABS
        ftc.fullWidthTabs = true
        expect(peer.barStyle).toEqual(TabBarStyle.TABS)
        expect(peer.fullWidth).toBe(true)
        expect(ftc.activeFragment).toEqual(f1)
        expect(f1.state).toEqual(FragmentState.RESUMED)

        // Switching tabs stops outgoing and resumes incoming
        ftc.activeIndex = 1
        expect(ftc.activeIndex).toEqual(1)
        expect(ftc.activeFragment).toEqual(f2)
        expect(f1.stopped).toEqual(1)
        expect(f2.state).toEqual(FragmentState.RESUMED)
        expect(tabIdsSelected.contains("ft2")).toBe(true)
        expect(entriesSelected.contains("ft2")).toBe(true)

        // Native selection callback
        peer.selectedListener?.invoke(2)
        expect(ftc.selectedIndex).toEqual(2)
        expect(ftc.activeFragment).toEqual(f3)

        // Title / image / icon / setActiveTab / getTab
        val resId = ResourceID(0x7e010002, ResourceType.DRAWABLE, "ic_frag", "gui/drawable/ic_frag.svg")
        ftc.updateTabTitle("ft3", "*Edited Third", icon = "icons/f3.svg")
        ftc.setTabImage("ft3", Image(src = "icons/a.png"), tintToTheme = false)
        ftc.setTabIcon("ft3", resId, tintToTheme = true)
        ftc.setActiveTab("ft1")
        expect(ftc.selectedIndex).toEqual(0)
        expect(ftc.getTab("ft1")?.title).toEqual("First")

        // Close veto & success
        expect(ftc.closeTab("ft1")).toBe(false)
        expect(ftc.closeTab("ft4")).toBe(false)
        veto = false
        ftc.onTabCloseRequested = { false }
        expect(ftc.closeTab("ft4")).toBe(false)
        ftc.onTabCloseRequested = { true }
        expect(peer.closeRequestedListener?.invoke(3)).toBe(true)
        expect(closedIds.contains("ft4")).toBe(true)
        expect(onClosedHits).toEqual(1)
        expect(f4.destroyed).toEqual(1)

        // Tab-initiated close via ownerRequestClose
        expect(ftc.getTab("ft3")?.requestClose()).toBe(true)
        expect(f3.destroyed).toEqual(1)

        // Remove by tab object & out-of-bounds
        expect(ftc.removeTabAt(-1)).toBeNull()
        val t2 = ftc.getTab("ft2")!!
        expect(ftc.removeTab(t2)).toBe(true)
        expect(f2.destroyed).toEqual(1)
        expect(ftc.removeTab("nonexistent")).toBe(false)

        ftc.isVisible = false
        ftc.isVisible = true
    }

    it("coversTabIconsTintingCustomComponentActionsAndHelpers") {
        val factory = TabCovFactory()
        val host = TabCovMountHost(factory)
        val resSvg = ResourceID(0x7e010010, ResourceType.DRAWABLE, "ic_vec", "gui/drawable/ic_vec.svg")
        val tab = Tab(tabId = "custom_t", title = "Initial", tooltip = "Hint", closable = true)
        tab.setIcon(resSvg)
        expect(tab.iconRes).toEqual(resSvg)

        // Raster/remote detection
        expect(tab.isRasterOrRemoteColorIcon("https://example.com/a.png")).toBe(true)
        expect(tab.isRasterOrRemoteColorIcon("data:image/png;base64,AAA")).toBe(true)
        expect(tab.isRasterOrRemoteColorIcon("data:image/svg+xml;utf8,<svg/>")).toBe(false)
        expect(tab.isRasterOrRemoteColorIcon("icons/photo.webp?v=2")).toBe(true)
        expect(tab.isRasterOrRemoteColorIcon("icons/icon.svg")).toBe(false)
        expect(tab.isRasterOrRemoteColorIcon(null)).toBe(false)

        // setImage overloads
        tab.setImage("icons/avatar.png", tintToTheme = null)
        expect(tab.tintImageToTheme).toBe(false)
        tab.setImage(null as Image?, tintToTheme = true)
        expect(tab.image).toBeNull()
        expect(tab.tintImageToTheme).toBe(true)
        tab.setImage(resSvg, tintToTheme = false)
        expect(tab.tintImageToTheme).toBe(false)

        // Custom component replacement
        val h1 = Label("H1")
        val h2 = Label("H2")
        tab.customComponent = h1
        tab.customComponent = h2
        expect(tab.customComponent).toEqual(h2)

        // isClosable alias
        tab.isClosable = false
        expect(tab.isCloseable).toBe(false)
        tab.isClosable = true
        expect(tab.isClosable).toBe(true)

        // performDefaultAction standalone & disabled
        tab.isEnabled = false
        expect(tab.performDefaultAction()).toBe(false)
        tab.isEnabled = true
        var selectedCallback = 0
        tab.onSelected = { selectedCallback++ }
        expect(tab.performDefaultAction()).toBe(true)
        expect(selectedCallback).toEqual(1)
        expect(tab.performDefaultAction()).toBe(false) // already selected

        // Mount and verify theme & native close callback
        val customImg = Image(src = "icons/vec.svg").apply {
            style.width = CssLength.px(18)
        }
        tab.setImage(customImg, tintToTheme = true)
        host.addChild(tab)
        host.ensureNativeImpl()
        tab.onThemeChanged()
        tab.onComputedStyleChanged(null, ComputedStyle())

        var closeCount = 0
        tab.onClosed = { closeCount++ }
        val peer = factory.createdTabs.single()
        peer.closeListener?.invoke()
        expect(closeCount).toEqual(1)
    }

    it("adoptsBackendDefaultTabPositionAndTabBarStyleUnlessExplicitlyOverridden") {
        val bottomFactory = TabCovFactory(
            defaultTabPosition = TabPosition.BOTTOM,
            defaultTabBarStyle = TabBarStyle.PILLS
        )
        val host = TabCovMountHost(bottomFactory)

        // Default constructor (tabPosition = null, tabBarStyle = null) adopts backend defaults on attach
        val defaultTabs = TabContainer()
        val defaultFragTabs = FragmentTabContainer()
        // Pre-mount fallback before native impl attaches
        expect(defaultTabs.tabPosition).toEqual(TabPosition.TOP)
        expect(defaultTabs.tabBarStyle).toEqual(TabBarStyle.TABS)

        // Explicit constructor override preserves TOP/TABS even on a BOTTOM/PILLS backend
        val explicitTabs = TabContainer(
            tabPosition = TabPosition.TOP,
            tabBarStyle = TabBarStyle.TABS
        )
        val explicitFragTabs = FragmentTabContainer(
            tabPosition = TabPosition.TOP,
            tabBarStyle = TabBarStyle.TABS
        )

        host.addChild(defaultTabs)
        host.addChild(defaultFragTabs)
        host.addChild(explicitTabs)
        host.addChild(explicitFragTabs)
        host.ensureNativeImpl()

        expect(defaultTabs.tabPosition).toEqual(TabPosition.BOTTOM)
        expect(defaultTabs.isTabsOnBottom).toBe(true)
        expect(defaultTabs.tabBarStyle).toEqual(TabBarStyle.PILLS)
        expect(defaultTabs.hasClass(TabPosition.BOTTOM.cssClass)).toBe(true)

        expect(defaultFragTabs.tabPosition).toEqual(TabPosition.BOTTOM)
        expect(defaultFragTabs.tabBarStyle).toEqual(TabBarStyle.PILLS)

        expect(explicitTabs.tabPosition).toEqual(TabPosition.TOP)
        expect(explicitTabs.isTabsOnTop).toBe(true)
        expect(explicitTabs.tabBarStyle).toEqual(TabBarStyle.TABS)

        expect(explicitFragTabs.tabPosition).toEqual(TabPosition.TOP)
        expect(explicitFragTabs.tabBarStyle).toEqual(TabBarStyle.TABS)

        val peers = bottomFactory.createdTabContainers
        expect(peers.size).toEqual(4)
        expect(peers[0].tabPos).toEqual(TabPosition.BOTTOM)
        expect(peers[0].barStyle).toEqual(TabBarStyle.PILLS)
        expect(peers[1].tabPos).toEqual(TabPosition.BOTTOM)
        expect(peers[1].barStyle).toEqual(TabBarStyle.PILLS)
        expect(peers[2].tabPos).toEqual(TabPosition.TOP)
        expect(peers[2].barStyle).toEqual(TabBarStyle.TABS)
        expect(peers[3].tabPos).toEqual(TabPosition.TOP)
        expect(peers[3].barStyle).toEqual(TabBarStyle.TABS)
    }
}
