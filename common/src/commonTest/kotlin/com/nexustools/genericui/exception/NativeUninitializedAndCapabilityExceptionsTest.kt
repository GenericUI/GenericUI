package com.nexustools.genericui.exception

import com.nexustools.genericui.component.dialog.Dialogs
import com.nexustools.genericui.component.dialog.DialogWindow
import com.nexustools.genericui.component.dialog.FileBrowserCallback
import com.nexustools.genericui.component.dialog.FileBrowserDialog
import com.nexustools.genericui.component.dialog.FileTypeFilter
import com.nexustools.genericui.component.dialog.SelectedFile
import com.nexustools.genericui.component.dock.PanelWindow
import com.nexustools.genericui.component.fragment.Fragment
import com.nexustools.genericui.component.fragment.FragmentRegistry
import com.nexustools.genericui.component.fragment.IFragment
import com.nexustools.genericui.component.layout.Container
import com.nexustools.genericui.component.overlay.Modal
import com.nexustools.genericui.component.overlay.Popover
import com.nexustools.genericui.component.shell.Application
import com.nexustools.genericui.component.shell.ContextMenu
import com.nexustools.genericui.component.shell.IApplication
import com.nexustools.genericui.component.shell.Window
import com.nexustools.genericui.component.system.SystemTrayIcon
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
import com.nexustools.genericui.enums.dialog.FileBrowserMode
import com.nexustools.genericui.enums.system.BackendTarget
import com.nexustools.genericui.enums.window.DisplayCutoutMode
import com.nexustools.genericui.enums.window.WindowState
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
import com.nexustools.genericui.nativeimpl.system.NetworkMonitorNativeImpl
import com.nexustools.genericui.nativeimpl.system.NotificationManagerNativeImpl
import com.nexustools.genericui.nativeimpl.system.PermissionManagerNativeImpl
import com.nexustools.genericui.nativeimpl.system.SystemTrayNativeImpl
import com.nexustools.genericui.nativeimpl.tabs.TabContainerNativeImpl
import com.nexustools.genericui.nativeimpl.tabs.TabNativeImpl
import com.nexustools.genericui.nativeimpl.typography.MarkdownViewNativeImpl
import com.nexustools.genericui.nativeimpl.typography.TextNativeImpl
import com.nexustools.genericui.style.color.RgbaColor
import com.nexustools.genericui.style.css.ComputedStyle
import com.nexustools.genericui.window.IWindow
import com.nexustools.genericui.window.TitleBar
import com.nexustools.genericui.window.WindowConfiguration
import com.nexustools.knode.jest.dsl.JestSuite
import com.nexustools.knode.jest.dsl.JestSuiteNode
import com.nexustools.knode.jest.dsl.jestSuite

private class SampleFragment : Fragment()
private open class StubNativeImpl(val tag: String) : NativeImpl<Any> {
    override val nativeWidget: Any = tag
    override val componentClassPrefix: String = tag
    override var isDisposed: Boolean = false
    private var className: String = ""
    private var visible: Boolean = true
    private var enabled: Boolean = true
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
    override fun addChildNative(childImpl: NativeImpl<*>, index: Int) {}
    override fun removeChildNative(childImpl: NativeImpl<*>) {}
    override fun clearChildrenNative() {}
}
private class FakeWindowNativeImpl : StubNativeImpl("window"), WindowNativeImpl<Any> {
    override val supportsCustomTitleBar: Boolean = true
    override val supportsEmbeddedMenuBarInTitleBar: Boolean = true
    override val supportsMultiWindow: Boolean = true
    private var title: String = "GenericUI"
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
private class UnsupportedTrayImpl : SystemTrayNativeImpl {
    override val isSupported: Boolean = false
    override var isDisposed: Boolean = false
    override fun dispose() { isDisposed = true }
    override fun setIcon(iconPathOrUrl: String?) {}
    override fun setTooltip(tooltip: String?) {}
    override fun setBadgeText(badge: String?) {}
    override fun setContextMenu(menuImpl: ContextMenuNativeImpl<*>?) {}
    override fun setOnTrayIconClicked(listener: (() -> Unit)?) {}
}
private class ConstrainedBackendFactory(
    override val backendTarget: BackendTarget = BackendTarget.Web,
    override val supportsMultipleWindows: Boolean = false,
    override val supportsToolModalWindows: Boolean = false,
    override val supportsSystemTray: Boolean = false,
    override val supportsDirectorySelection: Boolean = false,
    private val trayImplSupported: Boolean = false
) : NativeFactory {
    private fun unsupported(): Nothing = throw UnsupportedOperationException("Unused in test")
    override fun createApplication(): ApplicationNativeImpl<*> = unsupported()
    override fun createWindow(): WindowNativeImpl<*> = FakeWindowNativeImpl()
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
    override fun createStyledComponent(
        classPrefix: String,
        tagName: String
    ): com.nexustools.genericui.nativeimpl.surface.StyledComponentNativeImpl<*> = unsupported()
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
    override fun createSelect(): SelectNativeImpl<*> = unsupported()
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
    override fun createSystemTray(): SystemTrayNativeImpl = if (trayImplSupported) {
        throw IllegalStateException("Expected trayImplSupported = false")
    } else {
        UnsupportedTrayImpl()
    }
    override fun createNotificationManager(): NotificationManagerNativeImpl = unsupported()
    override fun createNetworkMonitor(): NetworkMonitorNativeImpl = object : NetworkMonitorNativeImpl {
        override var isDisposed: Boolean = false
        override fun dispose() { isDisposed = true }
        override fun isOnline(): Boolean = true
        override fun setOnConnectivityChanged(listener: ((Boolean) -> Unit)?) {}
    }
}

@JestSuite
val nativeUninitializedAndCapabilityExceptionsSuite: JestSuiteNode = jestSuite("NativeUninitializedAndCapabilityExceptionsTest") {
    var savedFactory: NativeFactory? = null

    beforeEach {

        savedFactory = GenericUI.activeFactory
        GenericUI.resetForTests()

    }

    afterEach {

        GenericUI.resetForTests()
        GenericUI.activeFactory = savedFactory

    }


    it("nativeUninitializedExceptionsAreThrownAcrossAllImperativeApis") {

        expect(GenericUI.isInitialized).toBe(false)
        var caughtFailure1: Throwable? = null
        try {
            GenericUI.requireFactory()
        } catch (t: Throwable) {
            caughtFailure1 = t
        }
        expect(caughtFailure1 is NativeUninitializedException).toBe(true)
        var caughtFailure2: Throwable? = null
        try {
            GenericUI.supportsMultipleWindows
        } catch (t: Throwable) {
            caughtFailure2 = t
        }
        expect(caughtFailure2 is NativeUninitializedException).toBe(true)
        var caughtFailure3: Throwable? = null
        try {
            GenericUI.supportsDialogWindows
        } catch (t: Throwable) {
            caughtFailure3 = t
        }
        expect(caughtFailure3 is NativeUninitializedException).toBe(true)
        var caughtFailure4: Throwable? = null
        try {
            GenericUI.canOpenAdditionalWindow(SampleFragment::class)
        } catch (t: Throwable) {
            caughtFailure4 = t
        }
        expect(caughtFailure4 is NativeUninitializedException).toBe(true)

        val app = Application(title = "DetachedApp")
        val iApp: IApplication = app
        var caughtFailure5: Throwable? = null
        try {
            iApp.supportsMultipleWindows
        } catch (t: Throwable) {
            caughtFailure5 = t
        }
        expect(caughtFailure5 is NativeUninitializedException).toBe(true)
        var caughtFailure6: Throwable? = null
        try {
            iApp.supportsDialogWindows
        } catch (t: Throwable) {
            caughtFailure6 = t
        }
        expect(caughtFailure6 is NativeUninitializedException).toBe(true)
        var caughtFailure7: Throwable? = null
        try {
            iApp.canOpenAdditionalWindow(SampleFragment::class)
        } catch (t: Throwable) {
            caughtFailure7 = t
        }
        expect(caughtFailure7 is NativeUninitializedException).toBe(true)

        val window = Window("DetachedWindow")
        val iWin: IWindow = window
        var caughtFailure8: Throwable? = null
        try {
            iWin.supportsMultipleWindows
        } catch (t: Throwable) {
            caughtFailure8 = t
        }
        expect(caughtFailure8 is NativeUninitializedException).toBe(true)
        var caughtFailure9: Throwable? = null
        try {
            iWin.supportsDialogWindows
        } catch (t: Throwable) {
            caughtFailure9 = t
        }
        expect(caughtFailure9 is NativeUninitializedException).toBe(true)
        var caughtFailure10: Throwable? = null
        try {
            iWin.canOpenAdditionalWindow(SampleFragment::class)
        } catch (t: Throwable) {
            caughtFailure10 = t
        }
        expect(caughtFailure10 is NativeUninitializedException).toBe(true)
        var caughtFailure11: Throwable? = null
        try {
            window.show()
        } catch (t: Throwable) {
            caughtFailure11 = t
        }
        expect(caughtFailure11 is NativeUninitializedException).toBe(true)
        var caughtFailure12: Throwable? = null
        try {
            window.startSystemMove()
        } catch (t: Throwable) {
            caughtFailure12 = t
        }
        expect(caughtFailure12 is NativeUninitializedException).toBe(true)
        var caughtFailure13: Throwable? = null
        try {
            window.bringToFront()
        } catch (t: Throwable) {
            caughtFailure13 = t
        }
        expect(caughtFailure13 is NativeUninitializedException).toBe(true)
        var caughtFailure14: Throwable? = null
        try {
            window.focus()
        } catch (t: Throwable) {
            caughtFailure14 = t
        }
        expect(caughtFailure14 is NativeUninitializedException).toBe(true)

        val frag: IFragment = SampleFragment()
        var caughtFailure15: Throwable? = null
        try {
            frag.supportsMultipleWindows
        } catch (t: Throwable) {
            caughtFailure15 = t
        }
        expect(caughtFailure15 is NativeUninitializedException).toBe(true)
        var caughtFailure16: Throwable? = null
        try {
            frag.supportsDialogWindows
        } catch (t: Throwable) {
            caughtFailure16 = t
        }
        expect(caughtFailure16 is NativeUninitializedException).toBe(true)
        var caughtFailure17: Throwable? = null
        try {
            frag.canOpenAdditionalWindow(SampleFragment::class)
        } catch (t: Throwable) {
            caughtFailure17 = t
        }
        expect(caughtFailure17 is NativeUninitializedException).toBe(true)
        FragmentRegistry.registerNoArg(SampleFragment::class) { SampleFragment() }
        var caughtFailure18: Throwable? = null
        try {
            frag.startFragment(SampleFragment::class)
        } catch (t: Throwable) {
            caughtFailure18 = t
        }
        expect(caughtFailure18 is NativeUninitializedException).toBe(true)

        val dialog = DialogWindow(title = "UninitDialog")
        var caughtFailure19: Throwable? = null
        try {
            dialog.open()
        } catch (t: Throwable) {
            caughtFailure19 = t
        }
        expect(caughtFailure19 is NativeUninitializedException).toBe(true)
        var caughtFailure20: Throwable? = null
        try {
            dialog.focus()
        } catch (t: Throwable) {
            caughtFailure20 = t
        }
        expect(caughtFailure20 is NativeUninitializedException).toBe(true)
        var caughtFailure21: Throwable? = null
        try {
            dialog.bringToFront()
        } catch (t: Throwable) {
            caughtFailure21 = t
        }
        expect(caughtFailure21 is NativeUninitializedException).toBe(true)

        val modal = Modal(title = "UninitModal")
        var caughtFailure22: Throwable? = null
        try {
            modal.open()
        } catch (t: Throwable) {
            caughtFailure22 = t
        }
        expect(caughtFailure22 is NativeUninitializedException).toBe(true)

        var caughtFailure23: Throwable? = null
        try {
            ContextMenu().showAt(null, 10, 20)
        } catch (t: Throwable) {
            caughtFailure23 = t
        }
        expect(caughtFailure23 is NativeUninitializedException).toBe(true)
        var caughtFailure24: Throwable? = null
        try {
            Popover(title = "Info").showAnchored(null, 0, 0)
        } catch (t: Throwable) {
            caughtFailure24 = t
        }
        expect(caughtFailure24 is NativeUninitializedException).toBe(true)
        var caughtFailure25: Throwable? = null
        try {
            SystemTrayIcon("tray.png", "App").show()
        } catch (t: Throwable) {
            caughtFailure25 = t
        }
        expect(caughtFailure25 is NativeUninitializedException).toBe(true)

        var caughtFailure26: Throwable? = null
        try {
            Dialogs.alert("Title", "Message")
        } catch (t: Throwable) {
            caughtFailure26 = t
        }
        expect(caughtFailure26 is NativeUninitializedException).toBe(true)
        var caughtFailure27: Throwable? = null
        try {
            Dialogs.confirm("Title", "Confirm?") {}
        } catch (t: Throwable) {
            caughtFailure27 = t
        }
        expect(caughtFailure27 is NativeUninitializedException).toBe(true)
        var caughtFailure28: Throwable? = null
        try {
            Dialogs.prompt("Title", "Name?") {}
        } catch (t: Throwable) {
            caughtFailure28 = t
        }
        expect(caughtFailure28 is NativeUninitializedException).toBe(true)
        var caughtFailure29: Throwable? = null
        try {
            Dialogs.choice("Title", "Pick", listOf("A", "B")) {}
        } catch (t: Throwable) {
            caughtFailure29 = t
        }
        expect(caughtFailure29 is NativeUninitializedException).toBe(true)
        var caughtFailure30: Throwable? = null
        try {
            Dialogs.chooseColor("Color") {}
        } catch (t: Throwable) {
            caughtFailure30 = t
        }
        expect(caughtFailure30 is NativeUninitializedException).toBe(true)

        var caughtFailure31: Throwable? = null
        try {
            FileBrowserDialog(mode = FileBrowserMode.OPEN_SINGLE_FILE).show(
                callback = object : FileBrowserCallback {
                    override fun onFilesSelected(files: List<SelectedFile>, selectedFilter: FileTypeFilter?) {}
                    override fun onCancelled() {}
                }
            )
        } catch (t: Throwable) {
            caughtFailure31 = t
        }
        expect(caughtFailure31 is NativeUninitializedException).toBe(true)

        app.dispose()

    }


    it("unsupportedBackendCapabilityExceptionsThrowTypedSubclasses") {

        val constrainedFactory = ConstrainedBackendFactory(
            backendTarget = BackendTarget.Web,
            supportsMultipleWindows = false,
            supportsToolModalWindows = false,
            supportsSystemTray = false,
            supportsDirectorySelection = false
        )
        GenericUI.initialize(constrainedFactory)

        // MultipleWindowsUnsupportedException on 2nd shown top-level Window
        val firstWindow = Window("First").apply { setContent(Container()) }
        val secondWindow = Window("Second").apply { setContent(Container()) }
        try {
            firstWindow.show(constrainedFactory)
            val mwEx = (run { var caughtFailure34: MultipleWindowsUnsupportedException? = null; try { secondWindow.show(constrainedFactory) } catch (t: MultipleWindowsUnsupportedException) { caughtFailure34 = t }; expect(caughtFailure34).toBeNotNull(); caughtFailure34!! })
            expect(mwEx.capability).toEqual("multipleWindows")
            expect(mwEx.backendName).toEqual(BackendTarget.Web.displayName)
        } finally {
            firstWindow.close()
        }

        // ToolModalWindowsUnsupportedException
        val panelWindow = PanelWindow("Inspector")
        val toolEx = (run { var caughtFailure35: ToolModalWindowsUnsupportedException? = null; try { panelWindow.show(constrainedFactory) } catch (t: ToolModalWindowsUnsupportedException) { caughtFailure35 = t }; expect(caughtFailure35).toBeNotNull(); caughtFailure35!! })
        expect(toolEx.capability).toEqual("toolModalWindows")

        // SystemTrayUnsupportedException (factory capability disabled)
        val trayEx = (run { var caughtFailure36: SystemTrayUnsupportedException? = null; try { SystemTrayIcon("icon.png", "Tray").show() } catch (t: SystemTrayUnsupportedException) { caughtFailure36 = t }; expect(caughtFailure36).toBeNotNull(); caughtFailure36!! })
        expect(trayEx.capability).toEqual("systemTray")

        // SystemTrayUnsupportedException (trayImpl.isSupported == false even when factory reports true)
        val implDisabledFactory = ConstrainedBackendFactory(
            backendTarget = BackendTarget.Gtk,
            supportsSystemTray = true,
            trayImplSupported = false
        )
        GenericUI.initialize(implDisabledFactory)
        var caughtFailure37: Throwable? = null
        try {
            SystemTrayIcon("icon.png", "Tray").show()
        } catch (t: Throwable) {
            caughtFailure37 = t
        }
        expect(caughtFailure37 is SystemTrayUnsupportedException).toBe(true)
        GenericUI.initialize(constrainedFactory)

        // DirectorySelectionUnsupportedException
        val dirEx = (run { var caughtFailure38: DirectorySelectionUnsupportedException? = null; try { FileBrowserDialog(mode = FileBrowserMode.SELECT_FOLDER).show(onSelected = {}) } catch (t: DirectorySelectionUnsupportedException) { caughtFailure38 = t }; expect(caughtFailure38).toBeNotNull(); caughtFailure38!! })
        expect(dirEx.capability).toEqual("directorySelection")
        var caughtFailure39: Throwable? = null
        try {
            Dialogs.selectFolder(onSelected = {})
        } catch (t: Throwable) {
            caughtFailure39 = t
        }
        expect(caughtFailure39 is DirectorySelectionUnsupportedException).toBe(true)

    }
}
