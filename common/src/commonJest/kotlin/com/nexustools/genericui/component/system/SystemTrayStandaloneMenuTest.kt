package com.nexustools.genericui.component.system

import com.nexustools.genericui.component.shell.Application
import com.nexustools.genericui.component.shell.ContextMenu
import com.nexustools.genericui.component.shell.Menu
import com.nexustools.genericui.component.shell.MenuBar
import com.nexustools.genericui.component.shell.MenuItem
import com.nexustools.genericui.component.shell.SystemApplicationMenu
import com.nexustools.genericui.core.GenericUI
import com.nexustools.genericui.core.NativeFactory
import com.nexustools.genericui.core.NativeImpl
import com.nexustools.genericui.enums.ui.ThemeMode
import com.nexustools.genericui.enums.window.DisplayCutoutMode
import com.nexustools.genericui.enums.window.WindowState
import com.nexustools.genericui.geometry.Point
import com.nexustools.genericui.window.TitleBar
import com.nexustools.genericui.window.TitleCapabilities
import com.nexustools.genericui.window.WindowConfiguration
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
import com.nexustools.genericui.event.KeyEvent
import com.nexustools.genericui.event.KeyShortcut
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

private open class StubNativeImpl(val tag: String) : NativeImpl<Any> {
    override val nativeWidget: Any = tag
    override val componentClassPrefix: String = tag
    override var isDisposed: Boolean = false
    private var className: String = ""
    var visibleState: Boolean = true
    private var enabled: Boolean = true
    private var tooltip: String? = null

    override fun dispose() { isDisposed = true }
    override fun setClass(className: String) { this.className = className }
    override fun getClass(): String = className
    override fun addClass(className: String) {}
    override fun removeClass(className: String) {}
    override fun hasClass(className: String): Boolean = false
    override fun setVisible(visible: Boolean) { this.visibleState = visible }
    override fun isVisible(): Boolean = visibleState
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
private class FakeContainerNativeImpl(prefix: String) : StubNativeImpl(prefix), ContainerNativeImpl<Any> {
    val addedChildren = mutableListOf<NativeImpl<*>>()
    override fun addChildNative(childImpl: NativeImpl<*>, index: Int) { addedChildren.add(childImpl) }
    override fun removeChildNative(childImpl: NativeImpl<*>) { addedChildren.remove(childImpl) }
    override fun clearChildrenNative() { addedChildren.clear() }
}
private class FakeMenuBarNativeImpl : StubNativeImpl("menubar"), MenuBarNativeImpl<Any> {
    val addedChildren = mutableListOf<NativeImpl<*>>()
    override fun addChildNative(childImpl: NativeImpl<*>, index: Int) { addedChildren.add(childImpl) }
    override fun removeChildNative(childImpl: NativeImpl<*>) { addedChildren.remove(childImpl) }
    override fun clearChildrenNative() { addedChildren.clear() }
}
private class FakeContextMenuNativeImpl : StubNativeImpl("context-menu"), ContextMenuNativeImpl<Any> {
    val children = mutableListOf<NativeImpl<*>>()
    override fun addChildNative(childImpl: NativeImpl<*>, index: Int) { children.add(childImpl) }
    override fun removeChildNative(childImpl: NativeImpl<*>) { children.remove(childImpl) }
    override fun clearChildrenNative() { children.clear() }
    override fun showAt(anchor: NativeImpl<*>?, x: Int, y: Int) {}
    override fun hide() {}
}
private class FakeMenuNativeImpl : StubNativeImpl("menu"), MenuNativeImpl<Any> {
    private var label: String = ""
    private var icon: String? = null
    val children = mutableListOf<NativeImpl<*>>()
    override fun setLabel(label: String) { this.label = label }
    override fun getLabel(): String = label
    override fun setIcon(icon: String?) { this.icon = icon }
    override fun getIcon(): String? = icon
    override fun addChildNative(childImpl: NativeImpl<*>, index: Int) { children.add(childImpl) }
    override fun removeChildNative(childImpl: NativeImpl<*>) { children.remove(childImpl) }
    override fun clearChildrenNative() { children.clear() }
}
private class FakeMenuItemNativeImpl : StubNativeImpl("menuitem"), MenuItemNativeImpl<Any> {
    private var label: String = ""
    private var icon: String? = null
    private var shortcut: KeyShortcut? = null
    private var checked: Boolean = false
    override fun setLabel(label: String) { this.label = label }
    override fun getLabel(): String = label
    override fun setIcon(icon: String?) { this.icon = icon }
    override fun getIcon(): String? = icon
    override fun setShortcut(shortcut: KeyShortcut?) { this.shortcut = shortcut }
    override fun getShortcut(): KeyShortcut? = shortcut
    override fun setChecked(checked: Boolean) { this.checked = checked }
    override fun isChecked(): Boolean = checked
}
private class FakeSystemTrayNativeImpl : SystemTrayNativeImpl {
    override val isSupported: Boolean = true
    override var isDisposed: Boolean = false
    var lastIcon: String? = null
    var lastMacosIcon: String? = null
    var lastTooltip: String? = null
    var lastBadge: String? = null
    var boundContextMenu: ContextMenuNativeImpl<*>? = null
    override fun dispose() { isDisposed = true }
    override fun setIcon(iconPathOrUrl: String?) { lastIcon = iconPathOrUrl }
    override fun setMacosIcon(iconPathOrUrl: String?) { lastMacosIcon = iconPathOrUrl }
    override fun setTooltip(tooltip: String?) { lastTooltip = tooltip }
    override fun setBadgeText(badge: String?) { lastBadge = badge }
    override fun setContextMenu(menuImpl: ContextMenuNativeImpl<*>?) { boundContextMenu = menuImpl }
    override fun setOnTrayIconClicked(listener: (() -> Unit)?) {}
}
private class FakeApplicationNativeImpl : ApplicationNativeImpl<Any> {
    override val nativeApplication: Any = "app"
    override var isDisposed: Boolean = false
    private var themeMode: ThemeMode = ThemeMode.AUTO
    val applicationMenuCalls = mutableListOf<Pair<MenuNativeImpl<*>?, String?>>()
    override fun dispose() { isDisposed = true }
    override fun setThemeMode(mode: ThemeMode) { themeMode = mode }
    override fun getThemeMode(): ThemeMode = themeMode
    override fun setSystemApplicationMenu(menuImpl: MenuNativeImpl<*>?, appTitle: String?) {
        applicationMenuCalls.add(menuImpl to appTitle)
    }
    override fun runEventLoop(onStarted: () -> Unit) { onStarted() }
    override fun exitApplication(exitCode: Int) {}
}
private class FakeWindowNativeImpl : StubNativeImpl("window"), WindowNativeImpl<Any> {
    override val supportsCustomTitleBar: Boolean = false
    override val supportsEmbeddedMenuBarInTitleBar: Boolean = false
    override val supportsMultiWindow: Boolean = true
    private var title: String = ""
    private var size: Size = Size(800, 600)
    private var state: WindowState = WindowState.NORMAL
    private var fullscreen: Boolean = false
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
private class FakeNetworkMonitorNativeImpl : NetworkMonitorNativeImpl {
    override var isDisposed: Boolean = false
    override fun dispose() { isDisposed = true }
    override fun isOnline(): Boolean = true
    override fun setOnConnectivityChanged(listener: ((Boolean) -> Unit)?) {}
}
private class FakeTrayFactory(
    override val supportsSystemMenuBar: Boolean = false,
    override val supportsSystemApplicationMenu: Boolean = supportsSystemMenuBar,
    override val backendTarget: BackendTarget = BackendTarget.Swing
) : NativeFactory {
    val anchorContainers = mutableListOf<FakeContainerNativeImpl>()
    val trayImpls = mutableListOf<FakeSystemTrayNativeImpl>()
    val appImpls = mutableListOf<FakeApplicationNativeImpl>()
    private fun unsupported(): Nothing = throw UnsupportedOperationException("Unused in test")
    override fun createApplication(): ApplicationNativeImpl<*> =
        FakeApplicationNativeImpl().also { appImpls.add(it) }
    override fun createWindow(): WindowNativeImpl<*> = FakeWindowNativeImpl()
    override fun createMenuBar(): MenuBarNativeImpl<*> = FakeMenuBarNativeImpl()
    override fun createMenu(): MenuNativeImpl<*> = FakeMenuNativeImpl()
    override fun createMenuItem(checkable: Boolean, radio: Boolean): MenuItemNativeImpl<*> = FakeMenuItemNativeImpl()
    override fun createContextMenu(): ContextMenuNativeImpl<*> = FakeContextMenuNativeImpl()
    override fun createDockWorkspace(): DockWorkspaceNativeImpl<*> = unsupported()
    override fun createDockArea(): DockAreaNativeImpl<*> = unsupported()
    override fun createDockGroup(): DockGroupNativeImpl<*> = unsupported()
    override fun createDockPanel(): DockPanelNativeImpl<*> = unsupported()
    override fun createDockWindow(): DockWindowNativeImpl<*> = unsupported()
    override fun createToolPalette(): ToolPaletteNativeImpl<*> = unsupported()
    override fun createContainer(classPrefix: String): ContainerNativeImpl<*> =
        FakeContainerNativeImpl(classPrefix).also { anchorContainers.add(it) }
    override fun createStyledContainer(classPrefix: String, tagName: String): StyledContainerNativeImpl<*> = unsupported()
    override fun createStyledComponent(
        classPrefix: String,
        tagName: String
    ): com.nexustools.genericui.nativeimpl.surface.StyledComponentNativeImpl<*> = unsupported()
    override fun createBookContainer(): BookContainerNativeImpl<*> = unsupported()
    override fun createScrollView(): ScrollViewNativeImpl<*> = unsupported()
    override fun createDivider(): DividerNativeImpl<*> = FakeDividerNativeImpl()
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
    override fun createSystemTray(): SystemTrayNativeImpl =
        FakeSystemTrayNativeImpl().also { trayImpls.add(it) }
    override fun createNetworkMonitor(): NetworkMonitorNativeImpl = FakeNetworkMonitorNativeImpl()

    private class FakeDividerNativeImpl : StubNativeImpl("divider"), DividerNativeImpl<Any>
}

@JestSuite
val systemTrayStandaloneMenuSuite: JestSuiteNode = jestSuite("SystemTrayStandaloneMenuTest") {
    var savedFactory: NativeFactory? = null

    beforeEach {

        savedFactory = GenericUI.activeFactory

    }

    afterEach {

        GenericUI.activeFactory = savedFactory

    }


    it("assigning standalone ContextMenu to SystemTrayIcon realizes ContextMenu and child items via hidden anchor") {

        val factory = FakeTrayFactory()
        GenericUI.activeFactory = factory

        val tray = SystemTrayIcon(iconPathOrUrl = "tray.png", tooltip = "App Tray")
        val menu = ContextMenu()
        val openItem = menu.addItem("Open Player")
        menu.addSeparator()
        val subMenu = Menu("Quality")
        val hdItem = subMenu.addItem("1080p")
        menu.addSubmenu(subMenu)

        tray.contextMenu = menu

        expect(menu.nativeImpl).toBeNotNull()
        expect(openItem.nativeImpl).toBeNotNull()
        expect(subMenu.nativeImpl).toBeNotNull()
        expect(hdItem.nativeImpl).toBeNotNull()

        val trayImpl = factory.trayImpls.single()
        expect(trayImpl.boundContextMenu === menu.nativeImpl).toBe(true)
        val anchorImpl = factory.anchorContainers.single()
        expect(anchorImpl.visibleState).toBe(false)
        expect(anchorImpl.addedChildren.isEmpty()).toBe(true)

        tray.dispose()

    }


    it("standalone ContextMenu configured before GenericUI activeFactory realizes cleanly on show") {

        GenericUI.activeFactory = null

        val tray = SystemTrayIcon(iconPathOrUrl = "tray.svg", tooltip = "Deferred Tray", macosIconPathOrUrl = "mac.svg")
        val menu = ContextMenu()
        val quitItem = menu.addItem("Quit")
        tray.contextMenu = menu
        tray.badgeText = "3"

        val factory = FakeTrayFactory()
        GenericUI.activeFactory = factory
        tray.show()

        val trayImpl = factory.trayImpls.single()
        expect(trayImpl.lastIcon).toEqual("tray.svg")
        expect(trayImpl.lastMacosIcon).toEqual("mac.svg")
        expect(trayImpl.lastTooltip).toEqual("Deferred Tray")
        expect(trayImpl.lastBadge).toEqual("3")
        expect(menu.nativeImpl).toBeNotNull()
        expect(quitItem.nativeImpl).toBeNotNull()
        expect(trayImpl.boundContextMenu === menu.nativeImpl).toBe(true)

        tray.dispose()

    }


    it("system application menu hook is skipped when unsupported and isolated from window menu bar") {

        val factory = FakeTrayFactory(supportsSystemApplicationMenu = false, backendTarget = BackendTarget.Windows)
        var systemHookCalled = false
        val app = object : Application(title = "WindowsApp") {
            override fun onInstallSystemApplicationMenu(menu: SystemApplicationMenu) {
                systemHookCalled = true
                menu.addItem("App Preferences", shortcut = KeyShortcut.parse("Cmd+,")) {}
            }
        }
        val winMenuBar = MenuBar().addMenu(Menu("File").also { it.addItem("Open") })
        app.setMenuBar(winMenuBar)

        app.run(factory)

        expect(app.supportsSystemApplicationMenu).toBe(false)
        expect(systemHookCalled).toBe(false)
        expect(app.systemApplicationMenu).toBeNull()
        expect(factory.appImpls.single().applicationMenuCalls.isEmpty()).toBe(true)
        expect(factory.anchorContainers.isEmpty()).toBe(true)
        expect(app.getMenuBar() === winMenuBar).toBe(true)

        app.dispose()

    }


    it("system application menu hook realizes when supported regardless of backend target and resyncs mutations") {

        val factory = FakeTrayFactory(supportsSystemApplicationMenu = true, backendTarget = BackendTarget.Swing)
        lateinit var prefsItem: MenuItem
        lateinit var monoItem: MenuItem
        lateinit var audioSub: Menu
        var systemHookCalls = 0

        val app = object : Application(title = "Episode Caster") {
            override fun onInstallSystemApplicationMenu(menu: SystemApplicationMenu) {
                systemHookCalls++
                prefsItem = menu.addItem("Preferences") {}
                menu.addSeparator()
                audioSub = Menu("Audio")
                monoItem = audioSub.addItem("Mono")
                menu.addSubmenu(audioSub)
            }
        }
        val winMenuBar = MenuBar().addMenu(Menu("WindowFile").also { it.addItem("New Tab") })
        app.setMenuBar(winMenuBar)

        app.run(factory)

        expect(app.supportsSystemApplicationMenu).toBe(true)
        expect(systemHookCalls).toEqual(1)
        val sysMenu = (app.systemApplicationMenu).also { expect(it).toBeNotNull() }!!
        val appImpl = factory.appImpls.single()
        expect(appImpl.applicationMenuCalls.size).toEqual(1)
        expect(appImpl.applicationMenuCalls.last().second).toEqual("Episode Caster")
        expect(appImpl.applicationMenuCalls.last().first).toBeNotNull()
        expect(prefsItem.nativeImpl).toBeNotNull()
        expect(audioSub.nativeImpl).toBeNotNull()
        expect(monoItem.nativeImpl).toBeNotNull()
        expect(factory.anchorContainers.single().visibleState).toBe(false)

        // Mutating the window's MenuBar must not mutate systemApplicationMenu items
        winMenuBar.addMenu(Menu("Edit"))
        expect(sysMenu.items.size).toEqual(3)

        // Live mutations on items and nested submenus inside SystemApplicationMenu re-sync setSystemApplicationMenu
        monoItem.setLabel("Stereo")
        prefsItem.isEnabled = false
        prefsItem.setShortcut(KeyShortcut.parse("Cmd+,"))
        prefsItem.setChecked(true)
        prefsItem.isVisible = false
        expect(appImpl.applicationMenuCalls.size).toEqual(6)

        sysMenu.clear()
        expect(appImpl.applicationMenuCalls.size).toEqual(7)
        expect(sysMenu.items.isEmpty()).toBe(true)

        app.dispose()

    }
}
