package com.nexustools.genericui.component.tabs

import com.nexustools.genericui.component.fragment.Fragment
import com.nexustools.genericui.component.layout.Container
import com.nexustools.genericui.component.media.Image
import com.nexustools.genericui.core.GenericUI
import com.nexustools.genericui.core.NativeFactory
import com.nexustools.genericui.core.NativeImpl
import com.nexustools.genericui.enums.bootstrap.AlignItems
import com.nexustools.genericui.enums.bootstrap.AlignSelf
import com.nexustools.genericui.enums.bootstrap.BootstrapSize
import com.nexustools.genericui.enums.bootstrap.BootstrapType
import com.nexustools.genericui.enums.bootstrap.BorderRadiusStyle
import com.nexustools.genericui.enums.bootstrap.DisplayMode
import com.nexustools.genericui.enums.bootstrap.FlexDirection
import com.nexustools.genericui.enums.bootstrap.FlexWrap
import com.nexustools.genericui.enums.bootstrap.FontWeight
import com.nexustools.genericui.enums.bootstrap.JustifyContent
import com.nexustools.genericui.enums.bootstrap.OverflowBehavior
import com.nexustools.genericui.enums.bootstrap.PositionMode
import com.nexustools.genericui.enums.bootstrap.ShadowElevation
import com.nexustools.genericui.enums.bootstrap.SpacingScale
import com.nexustools.genericui.enums.bootstrap.TextAlignment
import com.nexustools.genericui.enums.bootstrap.TextOverflow
import com.nexustools.genericui.enums.bootstrap.TextTransform
import com.nexustools.genericui.enums.system.BackendTarget
import com.nexustools.genericui.enums.ui.ObjectFit
import com.nexustools.genericui.event.KeyEvent
import com.nexustools.genericui.event.PointerEvent
import com.nexustools.genericui.event.WheelEvent
import com.nexustools.genericui.geometry.EdgeInsets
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
import com.nexustools.genericui.nativeimpl.system.NotificationManagerNativeImpl
import com.nexustools.genericui.nativeimpl.system.PermissionManagerNativeImpl
import com.nexustools.genericui.nativeimpl.system.SystemTrayNativeImpl
import com.nexustools.genericui.nativeimpl.tabs.TabContainerNativeImpl
import com.nexustools.genericui.nativeimpl.tabs.TabNativeImpl
import com.nexustools.genericui.nativeimpl.typography.MarkdownViewNativeImpl
import com.nexustools.genericui.nativeimpl.typography.TextNativeImpl
import com.nexustools.genericui.resources.ResourceID
import com.nexustools.genericui.resources.ResourceType
import com.nexustools.genericui.style.color.ImageTintMode
import com.nexustools.genericui.style.css.ComputedStyle
import com.nexustools.knode.jest.dsl.JestSuite
import com.nexustools.knode.jest.dsl.JestSuiteNode
import com.nexustools.knode.jest.dsl.jestSuite

private open class StubNativeImpl(val tag: String) : NativeImpl<Any> {
    override val nativeWidget: Any = tag
    override val componentClassPrefix: String = tag
    override var isDisposed: Boolean = false
    private var className: String = ""
    private var visible: Boolean = true
    private var enabled: Boolean = true
    private var hovered: Boolean = false
    private var focused: Boolean = false
    private var activePressed: Boolean = false
    private var tooltip: String? = null

    override fun dispose() { isDisposed = true }
    override fun setClass(className: String) { this.className = className }
    override fun getClass(): String = className
    override fun addClass(className: String) {}
    override fun removeClass(className: String) {}
    override fun hasClass(className: String): Boolean = false
    override fun setVisible(visible: Boolean) { this.visible = visible }
    override fun isVisible(): Boolean = visible
    override fun setEnabled(enabled: Boolean) { this.enabled = enabled }
    override fun isEnabled(): Boolean = enabled
    override fun setHoveredState(hovered: Boolean) { this.hovered = hovered }
    override fun isHoveredState(): Boolean = hovered
    override fun setFocusedState(focused: Boolean) { this.focused = focused }
    override fun isFocusedState(): Boolean = focused
    override fun setActivePressedState(active: Boolean) { this.activePressed = active }
    override fun isActivePressedState(): Boolean = activePressed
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
private open class FakeContainerNativeImpl(prefix: String) : StubNativeImpl(prefix), ContainerNativeImpl<Any> {
    override fun addChildNative(childImpl: NativeImpl<*>, index: Int) {}
    override fun removeChildNative(childImpl: NativeImpl<*>) {}
    override fun clearChildrenNative() {}
}
private class FakeTabNativeImpl(val initialClosable: Boolean) : FakeContainerNativeImpl("tab"), TabNativeImpl<Any> {
    var closableState: Boolean = initialClosable
    var tintImageToThemeState: Boolean = true
    var iconState: String? = null
    var onCloseClickedListener: (() -> Unit)? = null
    val callLog = mutableListOf<String>()

    override fun setTabIdNative(id: String) {}
    override fun setTitleNative(title: String) {}
    override fun setIconNative(icon: String?) {
        iconState = icon
        callLog.add("setIconNative:$icon")
    }
    override fun setTintImageToThemeNative(tintToTheme: Boolean) {
        tintImageToThemeState = tintToTheme
        callLog.add("setTintImageToThemeNative:$tintToTheme")
    }
    override fun setTooltipNative(tooltip: String?) {}
    override fun setClosableNative(closable: Boolean) {
        closableState = closable
        callLog.add("setClosableNative:$closable")
    }
    override fun setDirtyNative(dirty: Boolean) {}
    override fun setPinnedNative(pinned: Boolean) {}
    override fun setEditableNative(editable: Boolean) {}
    override fun setBadgeNative(badgeText: String?, variantCss: String?) {}
    override fun setSelectedNative(selected: Boolean) {}
    override fun setCustomHeaderComponentNative(customImpl: NativeImpl<*>?) {}
    override fun setOnCloseClicked(listener: (() -> Unit)?) {
        onCloseClickedListener = listener
        callLog.add("setOnCloseClicked:${listener != null}")
    }
    override fun setOnTitleEdited(listener: ((String) -> Unit)?) {}
}
private class FakeTabContainerNativeImpl : FakeContainerNativeImpl("tab-container"), TabContainerNativeImpl<Any> {
    private var selectedIndex: Int = 0
    override fun addTabNative(title: String, contentImpl: NativeImpl<*>, index: Int) {}
    override fun removeTabNative(index: Int) {}
    override fun setTabTitleNative(index: Int, title: String) {}
    override fun setSelectedTabIndex(index: Int, fadeTransition: Boolean) { selectedIndex = index }
    override fun getSelectedTabIndex(): Int = selectedIndex
    override fun setOnTabSelected(listener: ((Int) -> Unit)?) {}
}
private class FakeImageNativeImpl : StubNativeImpl("img"), ImageNativeImpl<Any> {
    private var url: String? = null
    private var fit: ObjectFit = ObjectFit.CONTAIN
    override fun setSourceUrl(url: String?) { this.url = url }
    override fun getSourceUrl(): String? = url
    override fun setFallbackText(fallback: String?) {}
    override fun setObjectFit(fit: ObjectFit) { this.fit = fit }
    override fun getObjectFit(): ObjectFit = fit
}
private class FakeTabTestFactory : NativeFactory {
    override val backendTarget: BackendTarget = BackendTarget.Swing
    val createdTabs = mutableListOf<FakeTabNativeImpl>()
    private fun unsupported(): Nothing = throw UnsupportedOperationException("Unused in TabImageTest")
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
    override fun createContainer(classPrefix: String): ContainerNativeImpl<*> = FakeContainerNativeImpl(classPrefix)
    override fun createStyledContainer(classPrefix: String, tagName: String): StyledContainerNativeImpl<*> = unsupported()
    override fun createStyledComponent(classPrefix: String, tagName: String): StyledComponentNativeImpl<*> = unsupported()
    override fun createBookContainer(): BookContainerNativeImpl<*> = unsupported()
    override fun createScrollView(): ScrollViewNativeImpl<*> = unsupported()
    override fun createDivider(): DividerNativeImpl<*> = unsupported()
    override fun createText(tagName: String, classPrefix: String): TextNativeImpl<*> = unsupported()
    override fun createMarkdownView(): MarkdownViewNativeImpl<*> = unsupported()
    override fun createImage(): ImageNativeImpl<*> = FakeImageNativeImpl()
    override fun createTable(): TableNativeImpl<*> = unsupported()
    override fun createButton(classPrefix: String): ButtonNativeImpl<*> = unsupported()
    override fun createStyledButton(classPrefix: String): StyledButtonNativeImpl<*> = unsupported()
    override fun createDropdown(): DropdownNativeImpl<*> = unsupported()
    override fun createTextInput(multiline: Boolean): TextInputNativeImpl<*> = unsupported()
    override fun createStyledTextInput(multiline: Boolean, classPrefix: String): StyledTextInputNativeImpl<*> = unsupported()
    override fun createSelect(): SelectNativeImpl<*> = unsupported()
    override fun createCheckbox(switchStyle: Boolean, radioStyle: Boolean): CheckboxNativeImpl<*> = unsupported()
    override fun createRangeSlider(): RangeSliderNativeImpl<*> = unsupported()
    override fun createTab(closable: Boolean): TabNativeImpl<*> =
        FakeTabNativeImpl(closable).also { createdTabs.add(it) }
    override fun createTabContainer(): TabContainerNativeImpl<*> = FakeTabContainerNativeImpl()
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
    override fun createNotificationManager(): NotificationManagerNativeImpl = unsupported()
    override fun createNetworkMonitor(): NetworkMonitorNativeImpl = unsupported()
}
private class TestMountHost(private val factory: NativeFactory) : Container() {
    override fun resolveActiveFactory(): NativeFactory? = factory
}

@JestSuite
val tabImageSuite: JestSuiteNode = jestSuite("TabImageTest") {
    afterEach {

        GenericUI.resetForTests()

    }


    it("tabSupportsImageIconResIconPlacementAndZeroDefaultTooltip") {

        val resId = ResourceID(0x7f010001, ResourceType.DRAWABLE, "ic_library", "drawable/ic_library.svg")
        val img = Image(resId, alt = "Library").apply {
            style.update {
                width = com.nexustools.genericui.style.css.CssLength.px(22)
                height = com.nexustools.genericui.style.css.CssLength.px(22)
            }
        }

        val tab = Tab(
            tabId = "library",
            title = "LIBRARY",
            image = img,
            tintImageToTheme = true,
            iconSizePx = 22,
            iconPlacement = TabIconPlacement.TOP
        )

        expect(tab.tabId).toEqual("library")
        expect(tab.title).toEqual("LIBRARY")
        expect(tab.image === img).toBe(true)
        expect(tab.iconRes).toEqual(resId)
        expect(tab.icon).toEqual(resId.toResourceUri())
        expect(tab.tintImageToTheme).toBe(true)
        expect(tab.iconSizePx).toEqual(22)
        expect(tab.iconPlacement).toEqual(TabIconPlacement.TOP)
        expect(tab.tooltip).toBeNull()

        // Verify setIcon(ResourceID) updates iconRes, icon, and image
        val searchRes = ResourceID(0x7f010002, ResourceType.DRAWABLE, "ic_search", "drawable/ic_search.svg")
        tab.setIcon(searchRes)
        expect(tab.iconRes).toEqual(searchRes)
        expect(tab.icon).toEqual(searchRes.toResourceUri())
        expect(tab.image).toBeNotNull()
        expect(tab.image?.resourceId).toEqual(searchRes)

        // Verify setImage(src, tintToTheme = false)
        tab.setImage("https://example.com/custom.png", tintToTheme = false)
        expect(tab.tintImageToTheme).toBe(false)
        expect(tab.icon).toEqual("https://example.com/custom.png")
        expect(tab.image).toBeNotNull()
        expect(tab.image!!.tintMode).toEqual(ImageTintMode.NONE)

    }


    it("tabSubclassesForwardImageAndIconParametersWithZeroDefaultTooltips") {

        val resId = ResourceID(0x7f010003, ResourceType.DRAWABLE, "ic_downloads", "drawable/ic_downloads.svg")

        val closeable = CloseableTab(
            tabId = "closeable",
            title = "Closeable",
            iconRes = resId,
            tintImageToTheme = false,
            iconSizePx = 24,
            iconPlacement = TabIconPlacement.TOP
        )
        expect(closeable.iconRes).toEqual(resId)
        expect(closeable.icon).toEqual(resId.toResourceUri())
        expect(closeable.image).toBeNotNull()
        expect(closeable.tintImageToTheme).toBe(false)
        expect(closeable.iconSizePx).toEqual(24)
        expect(closeable.iconPlacement).toEqual(TabIconPlacement.TOP)
        expect(closeable.tooltip).toBeNull()

        val badge = BadgeTab(
            tabId = "badge",
            title = "Updates",
            badgeText = "4",
            iconRes = resId,
            iconSizePx = 18,
            iconPlacement = TabIconPlacement.TOP
        )
        expect(badge.iconRes).toEqual(resId)
        expect(badge.badgeText).toEqual("4")
        expect(badge.iconSizePx).toEqual(18)
        expect(badge.iconPlacement).toEqual(TabIconPlacement.TOP)
        expect(badge.tooltip).toBeNull()

        val buttonTab = ButtonTab(
            title = "+",
            id = "add",
            iconRes = resId,
            iconSizePx = 16
        )
        expect(buttonTab.iconRes).toEqual(resId)
        expect(buttonTab.iconSizePx).toEqual(16)
        expect(buttonTab.tooltip).toBeNull()

        val editable = EditableTab(
            tabId = "editable",
            title = "Editable",
            iconRes = resId,
            iconPlacement = TabIconPlacement.TOP
        )
        expect(editable.iconRes).toEqual(resId)
        expect(editable.iconPlacement).toEqual(TabIconPlacement.TOP)
        expect(editable.tooltip).toBeNull()

        val pinned = PinnedTab(
            tabId = "pinned",
            title = "Pinned",
            iconRes = resId,
            iconSizePx = 20
        )
        expect(pinned.iconRes).toEqual(resId)
        expect(pinned.iconSizePx).toEqual(20)
        expect(pinned.tooltip).toBeNull()

    }


    it("tabContainerSupportsFullWidthTabsAndTabImageMutators") {

        val container = TabContainer()
        expect(container.fullWidthTabs).toBe(false)
        container.fullWidthTabs = true
        expect(container.fullWidthTabs).toBe(true)

        val libRes = ResourceID(0x7f010004, ResourceType.DRAWABLE, "ic_library", "drawable/ic_library.svg")
        val dlRes = ResourceID(0x7f010005, ResourceType.DRAWABLE, "ic_downloads", "drawable/ic_downloads.svg")

        container.addTab(
            title = "LIBRARY",
            content = Container(),
            iconRes = libRes,
            iconSizePx = 22,
            iconPlacement = TabIconPlacement.TOP
        )
        container.addCloseableTab(
            title = "DOWNLOADS",
            content = Container(),
            iconRes = dlRes,
            iconSizePx = 22,
            iconPlacement = TabIconPlacement.TOP
        )

        val entries = container.entries
        expect(entries.size).toEqual(2)
        expect(entries[0].tab.iconRes).toEqual(libRes)
        expect(entries[0].tab.iconSizePx).toEqual(22)
        expect(entries[0].tab.iconPlacement).toEqual(TabIconPlacement.TOP)
        expect(entries[0].tab.tooltip).toBeNull()

        val newRes = ResourceID(0x7f010006, ResourceType.DRAWABLE, "ic_sources", "drawable/ic_sources.svg")
        val firstTabId = entries[0].id
        container.setTabIcon(firstTabId, newRes, tintToTheme = false)
        expect(entries[0].tab.iconRes).toEqual(newRes)
        expect(entries[0].tab.tintImageToTheme).toBe(false)

        val customImg = Image("https://example.com/tab.png").apply {
            style.update {
                width = com.nexustools.genericui.style.css.CssLength.px(24)
                height = com.nexustools.genericui.style.css.CssLength.px(24)
            }
        }
        container.setTabImage(firstTabId, customImg, tintToTheme = true)
        expect(entries[0].tab.image === customImg).toBe(true)
        expect(entries[0].tab.tintImageToTheme).toBe(true)

    }


    it("fragmentTabContainerSupportsFullWidthTabsAndIconParameters") {

        val fragTabs = FragmentTabContainer()
        expect(fragTabs.fullWidthTabs).toBe(false)
        fragTabs.fullWidthTabs = true
        expect(fragTabs.fullWidthTabs).toBe(true)

        val res1 = ResourceID(0x7f010007, ResourceType.DRAWABLE, "ic_tab1", "drawable/ic_tab1.svg")
        val res2 = ResourceID(0x7f010008, ResourceType.DRAWABLE, "ic_tab2", "drawable/ic_tab2.svg")

        fragTabs.addTab(
            title = "FIRST",
            fragment = object : Fragment() {},
            iconRes = res1,
            iconSizePx = 22,
            iconPlacement = TabIconPlacement.TOP
        )
        fragTabs.addCloseableTab(
            title = "SECOND",
            fragment = object : Fragment() {},
            iconRes = res2,
            tintImageToTheme = false,
            iconSizePx = 20,
            iconPlacement = TabIconPlacement.START
        )

        val tab0 = fragTabs.entries[0].tab
        val tab1 = fragTabs.entries[1].tab
        expect(tab0.iconRes).toEqual(res1)
        expect(tab0.iconSizePx).toEqual(22)
        expect(tab0.iconPlacement).toEqual(TabIconPlacement.TOP)
        expect(tab0.tooltip).toBeNull()

        expect(tab1.iconRes).toEqual(res2)
        expect(tab1.tintImageToTheme).toBe(false)
        expect(tab1.iconSizePx).toEqual(20)
        expect(tab1.iconPlacement).toEqual(TabIconPlacement.START)
        expect(tab1.tooltip).toBeNull()

        val updatedRes = ResourceID(0x7f010009, ResourceType.DRAWABLE, "ic_updated", "drawable/ic_updated.svg")
        fragTabs.setTabIcon(tab0.tabId, updatedRes, tintToTheme = false)
        expect(tab0.iconRes).toEqual(updatedRes)
        expect(tab0.tintImageToTheme).toBe(false)

    }


    it("tabSupportsNativeClosableConstructorAndDynamicClosableToggling") {

        val factory = FakeTabTestFactory()
        GenericUI.initialize(factory)

        var allowClose = false
        var closeRequestedCount = 0
        var closedCount = 0

        val host = TestMountHost(factory)
        val container = TabContainer()
        host.addChild(container)
        val tab = Tab(
            tabId = "closable_base",
            title = "Browser Tab",
            closable = true,
            onCloseRequested = {
                closeRequestedCount++
                allowClose
            },
            onClosed = {
                closedCount++
            }
        )
        expect(tab.isCloseable).toBe(true)
        expect(tab.isClosable).toBe(true)
        container.addTab(tab, Container())
        host.ensureNativeImpl()

        val nativeTab = factory.createdTabs.single()
        expect(nativeTab.initialClosable).toBe(true)
        expect(nativeTab.closableState).toBe(true)
        expect(nativeTab.onCloseClickedListener).toBeNotNull()

        // Vetoed close leaves tab open and does not invoke onClosed
        nativeTab.onCloseClickedListener?.invoke()
        expect(closeRequestedCount).toEqual(1)
        expect(closedCount).toEqual(0)
        expect(container.entries.size).toEqual(1)

        // Allowed close removes tab from container and invokes onClosed once
        allowClose = true
        nativeTab.onCloseClickedListener?.invoke()
        expect(closeRequestedCount).toEqual(2)
        expect(closedCount).toEqual(1)
        expect(container.entries.isEmpty()).toBe(true)

        // Dynamic closability toggling after creation wires setClosableNative(true) & setOnCloseClicked
        var dynamicClosed = 0
        val dynamicTab = Tab(
            tabId = "dynamic_tab",
            title = "Dynamic",
            onClosed = { dynamicClosed++ }
        )
        container.addTab(dynamicTab, Container())
        val dynamicNative = factory.createdTabs[1]
        expect(dynamicNative.initialClosable).toBe(false)
        expect(dynamicNative.closableState).toBe(false)

        dynamicTab.isCloseable = true
        expect(dynamicNative.closableState).toBe(true)
        expect(dynamicNative.onCloseClickedListener).toBeNotNull()
        dynamicNative.onCloseClickedListener?.invoke()
        expect(dynamicClosed).toEqual(1)
        expect(container.entries.isEmpty()).toBe(true)

    }


    it("tabDisablesThemeTintingAutomaticallyForRemoteAndRasterFaviconsUnlessOverridden") {

        expect(Tab.isRasterOrRemoteColorIcon("https://example.com/favicon.png")).toBe(true)
        expect(Tab.isRasterOrRemoteColorIcon("http://localhost:8080/favicon.ico")).toBe(true)
        expect(Tab.isRasterOrRemoteColorIcon("data:image/png;base64,iVBORw0KGgo=")).toBe(true)
        expect(Tab.isRasterOrRemoteColorIcon("icons/site.webp")).toBe(true)
        expect(Tab.isRasterOrRemoteColorIcon("icons/photo.jpg")).toBe(true)
        expect(Tab.isRasterOrRemoteColorIcon("icons/photo.jpeg")).toBe(true)
        expect(Tab.isRasterOrRemoteColorIcon("icons/anim.gif")).toBe(true)
        expect(Tab.isRasterOrRemoteColorIcon("icons/img.bmp")).toBe(true)

        expect(Tab.isRasterOrRemoteColorIcon("https://example.com/logo.svg")).toBe(false)
        expect(Tab.isRasterOrRemoteColorIcon("https://example.com/logo.svg?v=2")).toBe(false)
        expect(Tab.isRasterOrRemoteColorIcon("data:image/svg+xml;base64,PHN2Zz48L3N2Zz4=")).toBe(false)
        expect(Tab.isRasterOrRemoteColorIcon("res://drawable/ic_home")).toBe(false)
        expect(Tab.isRasterOrRemoteColorIcon(null)).toBe(false)
        expect(Tab.isRasterOrRemoteColorIcon("")).toBe(false)

        val factory = FakeTabTestFactory()
        GenericUI.initialize(factory)
        val host = TestMountHost(factory)

        // Remote raster favicon defaults tintImageToTheme to false and syncs tint before icon
        val autoFaviconTab = Tab(
            tabId = "auto_favicon",
            title = "Example",
            icon = "https://example.com/favicon.png"
        )
        expect(autoFaviconTab.tintImageToTheme).toBe(false)
        expect(autoFaviconTab.image?.tintMode).toEqual(ImageTintMode.NONE)
        host.addChild(autoFaviconTab)
        autoFaviconTab.ensureNativeImpl()
        val autoNative = factory.createdTabs.last()
        expect(autoNative.tintImageToThemeState).toBe(false)
        expect(autoNative.iconState).toEqual("https://example.com/favicon.png")
        val tintIdx = autoNative.callLog.indexOf("setTintImageToThemeNative:false")
        val iconIdx = autoNative.callLog.indexOf("setIconNative:https://example.com/favicon.png")
        expect(tintIdx >= 0 && iconIdx > tintIdx).toBe(true)

        // Image constructor with .ico defaults tintImageToTheme to false
        val icoImageTab = Tab(
            tabId = "ico_tab",
            title = "ICO",
            image = Image("https://example.org/favicon.ico")
        )
        expect(icoImageTab.tintImageToTheme).toBe(false)

        // Explicit tintImageToTheme = true overrides smart default
        val forcedTintTab = Tab(
            tabId = "forced_tint",
            title = "Forced",
            icon = "https://example.com/favicon.png",
            tintImageToTheme = true
        )
        expect(forcedTintTab.tintImageToTheme).toBe(true)
        expect(forcedTintTab.image?.tintMode).toEqual(ImageTintMode.MONOCOLOR_AUTO_THEME)

        // setImage(src) and icon = src without explicit tintToTheme follow smart default
        val dynamicTab = Tab(tabId = "dyn_icon", title = "Home")
        expect(dynamicTab.tintImageToTheme).toBe(true)
        dynamicTab.setImage("https://kotlinlang.org/favicon.ico")
        expect(dynamicTab.tintImageToTheme).toBe(false)
        expect(dynamicTab.image?.tintMode).toEqual(ImageTintMode.NONE)
        dynamicTab.icon = "res://drawable/ic_home.svg"
        expect(dynamicTab.tintImageToTheme).toBe(true)
        dynamicTab.icon = "https://example.com/avatar.webp"
        expect(dynamicTab.tintImageToTheme).toBe(false)
        dynamicTab.setImage("https://example.com/avatar.webp", tintToTheme = true)
        expect(dynamicTab.tintImageToTheme).toBe(true)

    }
}
