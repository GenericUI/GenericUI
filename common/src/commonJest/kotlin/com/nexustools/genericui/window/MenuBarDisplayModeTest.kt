package com.nexustools.genericui.window

import com.nexustools.genericui.component.layout.Container
import com.nexustools.genericui.component.shell.MenuBar
import com.nexustools.genericui.component.shell.Window
import com.nexustools.genericui.core.GenericUI
import com.nexustools.genericui.core.NativeFactory
import com.nexustools.genericui.core.NativeImpl
import com.nexustools.genericui.enums.system.BackendTarget
import com.nexustools.genericui.enums.window.DisplayCutoutMode
import com.nexustools.genericui.enums.window.MenuBarDisplayMode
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
import com.nexustools.genericui.style.css.ComputedStyle
import com.nexustools.knode.jest.dsl.JestSuite
import com.nexustools.knode.jest.dsl.JestSuiteNode
import com.nexustools.knode.jest.dsl.jestSuite

private open class MbdmStubNativeImpl(
    prefix: String
) : NativeImpl<Any> {
    override val nativeWidget: Any = this
    override val componentClassPrefix: String = prefix
    override var isDisposed: Boolean = false
    private var className: String = prefix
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
    override fun hasClass(className: String): Boolean =
        this.className.split(" ").any { it == className }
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

private class MbdmFakeContainerNativeImpl(
    prefix: String
) : MbdmStubNativeImpl(prefix), ContainerNativeImpl<Any> {
    override fun addChildNative(childImpl: NativeImpl<*>, index: Int) {}
    override fun removeChildNative(childImpl: NativeImpl<*>) {}
    override fun clearChildrenNative() {}
}

private class MbdmFakeMenuBarNativeImpl : MbdmStubNativeImpl("menubar"), MenuBarNativeImpl<Any> {
    override fun addChildNative(childImpl: NativeImpl<*>, index: Int) {}
    override fun removeChildNative(childImpl: NativeImpl<*>) {}
    override fun clearChildrenNative() {}
}

private class MbdmFakeWindowNativeImpl(
    private val capabilities: TitleCapabilities
) : MbdmStubNativeImpl("window"), WindowNativeImpl<Any> {
    override val supportsCustomTitleBar: Boolean = capabilities.supportsCustomTitleBar
    override val supportsEmbeddedMenuBarInTitleBar: Boolean = capabilities.supportsEmbeddedMenuBar
    override val supportsMultiWindow: Boolean = true
    override fun getTitleCapabilities(): TitleCapabilities = capabilities

    private var title: String = "GenericUI"
    private var windowSize: Size = Size(800, 600)
    private var windowState: WindowState = WindowState.NORMAL
    private var fullscreen: Boolean = false

    val recordedDisplayModes = mutableListOf<MenuBarDisplayMode>()
    val recordedExpandedStates = mutableListOf<Boolean>()
    val recordedCenterContents = mutableListOf<NativeImpl<*>?>()

    override fun addChildNative(childImpl: NativeImpl<*>, index: Int) {}
    override fun removeChildNative(childImpl: NativeImpl<*>) {}
    override fun clearChildrenNative() {}
    override fun setTitle(title: String) { this.title = title }
    override fun getTitle(): String = title
    override fun setWindowSize(size: Size) { windowSize = size }
    override fun getWindowSize(): Size = windowSize
    override fun setWindowState(state: WindowState) { windowState = state }
    override fun getWindowState(): WindowState = windowState
    override fun setFullscreen(fullscreen: Boolean, cutoutMode: DisplayCutoutMode) {
        this.fullscreen = fullscreen
    }
    override fun isFullscreen(): Boolean = fullscreen
    override fun applyTitleBarInstructions(titleBar: TitleBar?) {}
    override fun setMenuBarNative(menuBarImpl: MenuBarNativeImpl<*>?) {}
    override fun setMenuBarDisplayMode(mode: MenuBarDisplayMode) {
        recordedDisplayModes.add(mode)
    }
    override fun setMenuBarExpanded(expanded: Boolean) {
        recordedExpandedStates.add(expanded)
    }
    override fun setTitleBarCenterContent(content: NativeImpl<*>?) {
        recordedCenterContents.add(content)
    }
    override fun setNavBarNative(navBarImpl: NativeImpl<*>?) {}
    override fun setBottomNavigationBarNative(bottomNavImpl: NativeImpl<*>?) {}
    override fun showWindow() {}
    override fun closeWindow() {}
    override fun setOnWindowResize(listener: ((WindowConfiguration) -> Unit)?) {}
    override fun setOnWindowFocusChanged(listener: ((Boolean) -> Unit)?) {}
    override fun setOnWindowCloseRequested(listener: (() -> Boolean)?) {}
}

private class MbdmFakeNativeFactory(
    override val defaultTitleCapabilities: TitleCapabilities
) : NativeFactory {
    val createdWindows = mutableListOf<MbdmFakeWindowNativeImpl>()

    private fun unsupported(): Nothing =
        throw UnsupportedOperationException("Unused in MenuBarDisplayModeTest")

    override val backendTarget: BackendTarget = BackendTarget.Swing
    override fun createApplication(): ApplicationNativeImpl<*> = unsupported()
    override fun createWindow(): WindowNativeImpl<*> =
        MbdmFakeWindowNativeImpl(defaultTitleCapabilities).also { createdWindows.add(it) }
    override fun createMenuBar(): MenuBarNativeImpl<*> = MbdmFakeMenuBarNativeImpl()
    override fun createMenu(): MenuNativeImpl<*> = unsupported()
    override fun createMenuItem(checkable: Boolean, radio: Boolean): MenuItemNativeImpl<*> = unsupported()
    override fun createContextMenu(): ContextMenuNativeImpl<*> = unsupported()
    override fun createDockWorkspace(): DockWorkspaceNativeImpl<*> = unsupported()
    override fun createDockArea(): DockAreaNativeImpl<*> = unsupported()
    override fun createDockGroup(): DockGroupNativeImpl<*> = unsupported()
    override fun createDockPanel(): DockPanelNativeImpl<*> = unsupported()
    override fun createDockWindow(): DockWindowNativeImpl<*> = unsupported()
    override fun createToolPalette(): ToolPaletteNativeImpl<*> = unsupported()
    override fun createContainer(classPrefix: String): ContainerNativeImpl<*> = MbdmFakeContainerNativeImpl(classPrefix)
    override fun createStyledContainer(classPrefix: String, tagName: String): StyledContainerNativeImpl<*> = unsupported()
    override fun createStyledComponent(classPrefix: String, tagName: String): StyledComponentNativeImpl<*> = unsupported()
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
val menuBarDisplayModeSuite: JestSuiteNode = jestSuite("MenuBarDisplayModeTest") {
    var savedActiveFactory: NativeFactory? = null

    beforeEach {
        savedActiveFactory = GenericUI.activeFactory
    }

    afterEach {
        GenericUI.activeFactory = savedActiveFactory
    }

    it("defaultsToClassicAndTitleBarIntegrationDisabled") {
        val defaults = TitleCapabilities()
        expect(defaults.supportsTitleBarIntegration).toBe(false)
        expect(defaults.supportsExpandableMenuBarInTitleBar).toBe(false)
        expect(TitleCapabilities.UNSUPPORTED.supportsTitleBarIntegration).toBe(false)

        val window = Window(initialSize = Size(900, 600))
        expect(window.menuBarDisplayMode).toEqual(MenuBarDisplayMode.CLASSIC)
        expect(window.effectiveMenuBarDisplayMode).toEqual(MenuBarDisplayMode.CLASSIC)
        expect(window.isMenuBarExpanded).toBe(false)
        expect(window.titleBarCenterContent).toBeNull()
    }

    it("togglesExpandedStateAndSyncsCenterContentWhenSupported") {
        val factory = MbdmFakeNativeFactory(
            defaultTitleCapabilities = TitleCapabilities(
                isSupported = true,
                supportsCustomTitleBar = true,
                supportsCustomComponents = true,
                supportsTitleBarIntegration = true
            )
        )
        GenericUI.activeFactory = factory

        val window = Window(initialSize = Size(1024, 720))
        val centerSlot = Container()
        window.setContent(Container())
        window.setMenuBar(MenuBar())
        window.menuBarDisplayMode = MenuBarDisplayMode.EXPANDABLE_IN_TITLEBAR
        window.setTitleBarCenterContent(centerSlot)
        window.show(factory)

        val nativeWin = factory.createdWindows.single()
        expect(window.effectiveMenuBarDisplayMode).toEqual(MenuBarDisplayMode.EXPANDABLE_IN_TITLEBAR)
        expect(window.isMenuBarExpanded).toBe(false)
        expect(centerSlot.mountedInTitleBar).toBe(true)
        expect(nativeWin.recordedDisplayModes.last()).toEqual(MenuBarDisplayMode.EXPANDABLE_IN_TITLEBAR)
        expect(nativeWin.recordedExpandedStates.last()).toBe(false)
        expect(nativeWin.recordedCenterContents.last()).toBeNotNull()

        expect(window.toggleMenuBarExpanded()).toBe(true)
        expect(window.isMenuBarExpanded).toBe(true)
        expect(nativeWin.recordedExpandedStates.last()).toBe(true)

        expect(window.toggleMenuBarExpanded()).toBe(false)
        expect(window.isMenuBarExpanded).toBe(false)
        expect(nativeWin.recordedExpandedStates.last()).toBe(false)

        window.menuBarDisplayMode = MenuBarDisplayMode.AUTO
        expect(window.effectiveMenuBarDisplayMode).toEqual(MenuBarDisplayMode.EXPANDABLE_IN_TITLEBAR)

        window.setMenuBarExpanded(true)
        expect(window.isMenuBarExpanded).toBe(true)

        window.menuBarDisplayMode = MenuBarDisplayMode.CLASSIC
        expect(window.effectiveMenuBarDisplayMode).toEqual(MenuBarDisplayMode.CLASSIC)
        expect(window.isMenuBarExpanded).toBe(false)
        expect(centerSlot.mountedInTitleBar).toBe(false)
        expect(nativeWin.recordedCenterContents.last()).toBeNull()

        window.close()
    }

    it("fallsBackCleanlyToClassicWhenTitleBarIntegrationUnsupported") {
        val factory = MbdmFakeNativeFactory(
            defaultTitleCapabilities = TitleCapabilities(
                isSupported = true,
                supportsCustomTitleBar = false,
                supportsCustomComponents = false,
                supportsTitleBarIntegration = false
            )
        )
        GenericUI.activeFactory = factory

        val window = Window(initialSize = Size(800, 600))
        val centerSlot = Container()
        window.setContent(Container())
        window.setMenuBar(MenuBar())
        window.menuBarDisplayMode = MenuBarDisplayMode.EXPANDABLE_IN_TITLEBAR
        window.setTitleBarCenterContent(centerSlot)
        window.show(factory)

        val nativeWin = factory.createdWindows.single()
        expect(window.menuBarDisplayMode).toEqual(MenuBarDisplayMode.EXPANDABLE_IN_TITLEBAR)
        expect(window.effectiveMenuBarDisplayMode).toEqual(MenuBarDisplayMode.CLASSIC)
        expect(window.isMenuBarExpanded).toBe(false)
        expect(window.toggleMenuBarExpanded()).toBe(false)
        window.setMenuBarExpanded(true)
        expect(window.isMenuBarExpanded).toBe(false)
        expect(centerSlot.mountedInTitleBar).toBe(false)
        expect(nativeWin.recordedDisplayModes.last()).toEqual(MenuBarDisplayMode.CLASSIC)
        expect(nativeWin.recordedExpandedStates.last()).toBe(false)
        expect(nativeWin.recordedCenterContents.last()).toBeNull()

        window.menuBarDisplayMode = MenuBarDisplayMode.AUTO
        expect(window.effectiveMenuBarDisplayMode).toEqual(MenuBarDisplayMode.CLASSIC)

        window.close()
    }
}
