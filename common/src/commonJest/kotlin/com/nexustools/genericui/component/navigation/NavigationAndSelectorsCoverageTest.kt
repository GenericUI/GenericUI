package com.nexustools.genericui.component.navigation

import com.nexustools.genericui.component.content.HorizontalCarouselSelector
import com.nexustools.genericui.component.content.MasterDetailStepSelect
import com.nexustools.genericui.component.layout.Container
import com.nexustools.genericui.component.typography.Label
import com.nexustools.genericui.core.GenericUI
import com.nexustools.genericui.core.NativeFactory
import com.nexustools.genericui.core.NativeImpl
import com.nexustools.genericui.enums.system.BackendTarget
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
import com.nexustools.knode.jest.dsl.JestSuite
import com.nexustools.knode.jest.dsl.JestSuiteNode
import com.nexustools.knode.jest.dsl.jestSuite

private open class NavCovStubNativeImpl(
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

private class NavCovBottomNavPeer : NavCovStubNativeImpl("bottomnav"), BottomNavigationBarNativeImpl<Any> {
    var itemsState: List<Triple<String, String, String?>> = emptyList()
    private var selected: String? = null
    var itemSelectedListener: ((String) -> Unit)? = null
    override fun setItems(items: List<Triple<String, String, String?>>) { this.itemsState = items }
    override fun setSelectedItemId(itemId: String) { selected = itemId }
    override fun getSelectedItemId(): String? = selected
    override fun setOnItemSelected(listener: ((String) -> Unit)?) { itemSelectedListener = listener }
}

private class NavCovFactory : NativeFactory {
    override val backendTarget: BackendTarget = BackendTarget.Android
    val createdBottomNavs = mutableListOf<NavCovBottomNavPeer>()
    private fun unsupported(): Nothing = throw UnsupportedOperationException("Unused in NavigationAndSelectorsCoverageTest")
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
    override fun createContainer(classPrefix: String): ContainerNativeImpl<*> = unsupported()
    override fun createStyledContainer(classPrefix: String, tagName: String): StyledContainerNativeImpl<*> = unsupported()
    override fun createBookContainer(): BookContainerNativeImpl<*> = unsupported()
    override fun createScrollView(): ScrollViewNativeImpl<*> = unsupported()
    override fun createDivider(): DividerNativeImpl<*> = unsupported()
    override fun createText(tagName: String, classPrefix: String): TextNativeImpl<*> = unsupported()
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
    override fun createTab(closable: Boolean): TabNativeImpl<*> = unsupported()
    override fun createTabContainer(): TabContainerNativeImpl<*> = unsupported()
    override fun createNavbar(): NavbarNativeImpl<*> = unsupported()
    override fun createBottomNavigationBar(): BottomNavigationBarNativeImpl<*> =
        NavCovBottomNavPeer().also { createdBottomNavs.add(it) }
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
val navigationAndSelectorsCoverageSuite: JestSuiteNode = jestSuite("NavigationAndSelectorsCoverageTest") {
    afterEach {
        GenericUI.resetForTests()
    }

    it("coversStepScrollViewScrollingWrapAroundWheelAndButtons") {
        val scroller = StepScrollView(wrapAround = true, stepHeightPx = 40)
        scroller.viewportHeightPx = 100
        scroller.contentHeightPx = 100
        val offsets = mutableListOf<Int>()
        scroller.onScrollOffsetChanged = { offsets.add(it) }

        // Not scrollable initially -> scrollUp / scrollDown reset to top
        scroller.scrollUp()
        scroller.scrollDown()
        expect(scroller.isScrollable()).toBe(false)
        expect(scroller.currentTopOffsetPx).toEqual(0)

        // Add 6 rows -> 192px > 100px
        for (i in 0 until 6) {
            scroller.addRow(Container().apply { addChild(Label("Row $i")) })
        }
        scroller.contentHeightPx = 192
        scroller.updateButtonStates()
        expect(scroller.isScrollable()).toBe(true)
        expect(scroller.upButton.isEnabled).toBe(true)

        // Wrap-around up from top jumps to bottom (-92)
        scroller.upButton.onClick?.invoke()
        expect(scroller.currentTopOffsetPx).toEqual(-92)

        // Step up by 40 -> -52
        scroller.scrollUp()
        expect(scroller.currentTopOffsetPx).toEqual(-52)

        // Down button to bottom, then wrap to top
        scroller.downButton.onClick?.invoke()
        expect(scroller.currentTopOffsetPx).toEqual(-92)
        scroller.downButton.onClick?.invoke()
        expect(scroller.currentTopOffsetPx).toEqual(0)

        // Wheel events
        scroller.viewport.onWheel?.invoke(WheelEvent(0f, 0f, 0f, 10f))
        expect(scroller.currentTopOffsetPx).toEqual(-40)
        scroller.viewport.onWheel?.invoke(WheelEvent(0f, 0f, 0f, -10f))
        expect(scroller.currentTopOffsetPx).toEqual(0)

        // Non-wraparound clamping
        scroller.wrapAround = false
        scroller.scrollUp()
        expect(scroller.currentTopOffsetPx).toEqual(0)
        scroller.scrollToBottom()
        expect(scroller.currentTopOffsetPx).toEqual(-92)
        scroller.scrollDown()
        expect(scroller.currentTopOffsetPx).toEqual(-92)

        // scrollToItem & clearRows
        scroller.scrollToItem(2, rowHeightPx = 30)
        expect(scroller.currentTopOffsetPx).toEqual(-60)
        scroller.clearRows()
        expect(scroller.currentTopOffsetPx).toEqual(0)
        scroller.scrollToItem(0)
        expect(scroller.currentTopOffsetPx).toEqual(0)
    }

    it("coversMasterDetailStepSelectItemsBadgesVisibilityOverlaysAndSelection") {
        val mds = MasterDetailStepSelect()
        val selectedIds = mutableListOf<String>()
        var clearedCount = 0
        mds.onItemSelected = { selectedIds.add(it) }
        mds.onSelectionCleared = { clearedCount++ }

        val rowA = mds.addItem("a", "Fighter", badgeText = "P") { r -> r.addClass("martial") }
        val rowB = mds.addItem("b", "Wizard")
        expect(mds.getItemRow("a")).toEqual(rowA)
        expect(mds.getItemRow("missing")).toBeNull()

        expect(mds.selectItem("missing")).toBe(false)
        rowB.onClick?.invoke()
        expect(mds.selectedItemId).toEqual("b")
        expect(rowB.hasClass("selected")).toBe(true)
        expect(selectedIds).toEqual(listOf("b"))

        mds.setItemBadge("b", "S", enabled = true, bold = true)
        mds.setItemBadge("a", "", enabled = false, bold = false)
        mds.setItemFaded("a", true)
        expect(rowA.hasClass("faded")).toBe(true)
        mds.setItemFaded("a", false)
        expect(rowA.hasClass("faded")).toBe(false)

        mds.setItemVisible("a", false)
        expect(rowA.isVisible).toBe(false)
        mds.setItemVisible("a", true)
        expect(rowA.isVisible).toBe(true)

        val overlay = StepScrollView()
        mds.registerOverlayScrollView("skills", overlay)
        expect(mds.getOverlayScrollView("skills")).toEqual(overlay)

        mds.clearSelection()
        expect(mds.selectedItemId).toBeNull()
        expect(clearedCount).toEqual(1)

        mds.clearItems()
        expect(mds.getItemRow("a")).toBeNull()
    }

    it("coversHorizontalCarouselSelectorNavigationWrappingAndScaling") {
        val carousel = HorizontalCarouselSelector()
        expect(carousel.activeEntryId()).toBeNull()
        carousel.selectPrevious()
        carousel.selectNext()
        carousel.setActiveEntryIndex(0)

        val changed = mutableListOf<Pair<Int, String>>()
        val confirmed = mutableListOf<Pair<Int, String>>()
        carousel.onActiveItemChanged = { idx, id -> changed.add(idx to id) }
        carousel.onItemConfirmed = { idx, id -> confirmed.add(idx to id) }

        val e0 = carousel.addEntry("elf", scaleRatio = 1.0f) { it.addChild(Label("Elf")) }
        val e1 = carousel.addEntry("dwarf", scaleRatio = 0.8f) { it.addChild(Label("Dwarf")) }
        val e2 = carousel.addEntry("orc", scaleRatio = 1.2f) { it.addChild(Label("Orc")) }

        carousel.setItemScaleRatio("dwarf", 0.75f)
        expect(carousel.activeEntryId()).toEqual("elf")

        // Wrap-around backwards from 0 -> 2
        carousel.prevButton.onClick?.invoke()
        expect(carousel.activeIndex).toEqual(2)
        expect(carousel.activeEntryId()).toEqual("orc")

        // Wrap-around forwards from 2 -> 0
        carousel.nextButton.onClick?.invoke()
        expect(carousel.activeIndex).toEqual(0)

        // Click entry directly
        e1.onClick?.invoke()
        expect(carousel.activeIndex).toEqual(1)
        expect(e1.hasClass("selected")).toBe(true)
        expect(e0.hasClass("selected")).toBe(false)

        carousel.selectButton.onClick?.invoke()
        expect(confirmed).toEqual(listOf(1 to "dwarf"))
        expect(changed.isNotEmpty()).toBe(true)
    }

    it("coversBottomNavigationBarItemsActionsNativeSyncAndCallbacks") {
        val factory = NavCovFactory()
        GenericUI.activeFactory = factory

        val nav = BottomNavigationBar()
        val selected = mutableListOf<String>()
        var actionClicks = 0
        nav.onItemSelected = { selected.add(it) }

        nav.addItem("home", "Home", "icons/home.svg")
        nav.addItem("library", "Library", "icons/lib.svg")
        nav.addActionItem("add", "Add", "icons/plus.svg") { actionClicks++ }
        expect(nav.items.size).toEqual(3)
        expect(nav.isActionItem("add")).toBe(true)
        expect(nav.isActionItem("home")).toBe(false)

        val peer = nav.ensureChromeNativeImpl() as? NavCovBottomNavPeer
        expect(peer).toBeNotNull()
        expect(peer!!.getSelectedItemId()).toEqual("home")

        // Selecting action item fires callback and preserves current selection
        nav.selectedItemId = "add"
        expect(actionClicks).toEqual(1)
        expect(nav.selectedItemId).toEqual("home")

        // Native selection of action item vs normal item
        peer.itemSelectedListener?.invoke("add")
        expect(actionClicks).toEqual(2)
        peer.itemSelectedListener?.invoke("library")
        expect(nav.selectedItemId).toEqual("library")
        expect(selected.contains("library")).toBe(true)

        // setItems + actionCallbacks helper
        nav.setActionCallbacks(mapOf("quick" to { actionClicks++ }))
        nav.setItems(
            listOf(
                Triple("quick", "Quick", null),
                Triple("settings", "Settings", "icons/gear.svg")
            )
        )
        expect(nav.isActionItem("quick")).toBe(true)
        peer.itemSelectedListener?.invoke("quick")
        expect(actionClicks).toEqual(3)
    }
}
