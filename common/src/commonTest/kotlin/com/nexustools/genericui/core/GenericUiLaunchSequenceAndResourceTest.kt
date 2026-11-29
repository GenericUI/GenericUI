package com.nexustools.genericui.core

import com.nexustools.genericui.component.action.Button
import com.nexustools.genericui.component.fragment.Fragment
import com.nexustools.genericui.component.fragment.FragmentBundle
import com.nexustools.genericui.component.fragment.FragmentRegistry
import com.nexustools.genericui.component.layout.Container
import com.nexustools.genericui.component.layout.styled.StyledContainer
import com.nexustools.genericui.component.media.Image
import com.nexustools.genericui.component.shell.Application
import com.nexustools.genericui.component.shell.Window
import com.nexustools.genericui.component.typography.Icon
import com.nexustools.genericui.component.typography.Label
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
import com.nexustools.genericui.enums.ui.ThemeMode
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
import com.nexustools.genericui.res.Resources
import com.nexustools.genericui.resources.ResourceID
import com.nexustools.genericui.resources.ResourceResolver
import com.nexustools.genericui.resources.ResourceType
import com.nexustools.genericui.style.color.RgbaColor
import com.nexustools.genericui.style.css.ComputedStyle
import com.nexustools.genericui.style.css.CssStyleSheet
import com.nexustools.genericui.style.css.PrecompiledStyleSheet
import com.nexustools.genericui.style.theme.ThemeConfig
import com.nexustools.genericui.window.TitleBar
import com.nexustools.genericui.window.WindowConfiguration
import com.nexustools.knode.jest.dsl.JestSuite
import com.nexustools.knode.jest.dsl.JestSuiteNode
import com.nexustools.knode.jest.dsl.jestSuite

private class CliAwareMainFragment : Fragment() {
    var receivedBundle: FragmentBundle? = null
    override fun onCreate(savedState: FragmentBundle?) {
        super.onCreate(savedState)
        receivedBundle = savedState
    }
}
private class SecondaryDetailFragment : Fragment()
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
private class FakeStyledContainerNativeImpl(prefix: String) :
    StubNativeImpl(prefix), StyledContainerNativeImpl<Any> {
    private var visuals: com.nexustools.genericui.style.css.StyledVisualSpec =
        com.nexustools.genericui.style.css.StyledVisualSpec()
    override fun setStyledVisuals(visuals: com.nexustools.genericui.style.css.StyledVisualSpec) { this.visuals = visuals }
    override fun getStyledVisuals(): com.nexustools.genericui.style.css.StyledVisualSpec = visuals
    override fun addChildNative(childImpl: NativeImpl<*>, index: Int) {}
    override fun removeChildNative(childImpl: NativeImpl<*>) {}
    override fun clearChildrenNative() {}
}
private class FakeStyledComponentNativeImpl(prefix: String) :
    StubNativeImpl(prefix), com.nexustools.genericui.nativeimpl.surface.StyledComponentNativeImpl<Any> {
    private var visuals: com.nexustools.genericui.style.css.StyledVisualSpec =
        com.nexustools.genericui.style.css.StyledVisualSpec()
    private var hover: com.nexustools.genericui.style.css.StyledVisualSpec? = null
    private var focus: com.nexustools.genericui.style.css.StyledVisualSpec? = null
    private var active: com.nexustools.genericui.style.css.StyledVisualSpec? = null
    private var disabled: com.nexustools.genericui.style.css.StyledVisualSpec? = null
    override fun setStyledVisuals(visuals: com.nexustools.genericui.style.css.StyledVisualSpec) { this.visuals = visuals }
    override fun getStyledVisuals(): com.nexustools.genericui.style.css.StyledVisualSpec = visuals
    override fun setHoverVisuals(visuals: com.nexustools.genericui.style.css.StyledVisualSpec?) { this.hover = visuals }
    override fun getHoverVisuals(): com.nexustools.genericui.style.css.StyledVisualSpec? = hover
    override fun setFocusVisuals(visuals: com.nexustools.genericui.style.css.StyledVisualSpec?) { this.focus = visuals }
    override fun getFocusVisuals(): com.nexustools.genericui.style.css.StyledVisualSpec? = focus
    override fun setActiveVisuals(visuals: com.nexustools.genericui.style.css.StyledVisualSpec?) { this.active = visuals }
    override fun getActiveVisuals(): com.nexustools.genericui.style.css.StyledVisualSpec? = active
    override fun setDisabledVisuals(visuals: com.nexustools.genericui.style.css.StyledVisualSpec?) { this.disabled = visuals }
    override fun getDisabledVisuals(): com.nexustools.genericui.style.css.StyledVisualSpec? = disabled
}
private class FakeWindowNativeImpl : StubNativeImpl("window"), WindowNativeImpl<Any> {
    override val supportsCustomTitleBar: Boolean = true
    override val supportsEmbeddedMenuBarInTitleBar: Boolean = true
    override val supportsMultiWindow: Boolean = true
    private var title: String = "GenericUI"
    private var windowSize: Size = Size(1280, 720)
    private var windowState: WindowState = WindowState.NORMAL
    private var fullscreen: Boolean = false
    override fun addChildNative(childImpl: NativeImpl<*>, index: Int) {}
    override fun removeChildNative(childImpl: NativeImpl<*>) {}
    override fun clearChildrenNative() {}
    override fun setTitle(title: String) { this.title = title }
    override fun getTitle(): String = title
    override fun setWindowSize(size: Size) { windowSize = size }
    override fun getWindowSize(): Size = windowSize
    override fun setWindowState(state: WindowState) {
        windowState = state
        fullscreen = (state == WindowState.FULLSCREEN)
    }
    override fun getWindowState(): WindowState = windowState
    override fun setFullscreen(fullscreen: Boolean, cutoutMode: DisplayCutoutMode) {
        this.fullscreen = fullscreen
        windowState = if (fullscreen) WindowState.FULLSCREEN else WindowState.NORMAL
    }
    override fun isFullscreen(): Boolean = fullscreen
    override fun setFullscreenElement(elementImpl: NativeImpl<*>?, cutoutMode: DisplayCutoutMode) {
        setFullscreen(elementImpl != null, cutoutMode)
    }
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
private class FakeLaunchNativeFactory : NativeFactory {
    private fun unsupported(): Nothing = throw UnsupportedOperationException("Unused in test")
    override val backendTarget: BackendTarget = BackendTarget.Swing
    override val supportsWindowStatePersistence: Boolean = false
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
    override fun createStyledContainer(classPrefix: String, tagName: String): StyledContainerNativeImpl<*> =
        FakeStyledContainerNativeImpl(classPrefix)
    override fun createStyledComponent(
        classPrefix: String,
        tagName: String
    ): com.nexustools.genericui.nativeimpl.surface.StyledComponentNativeImpl<*> =
        FakeStyledComponentNativeImpl(classPrefix)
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
    override fun createSystemTray(): SystemTrayNativeImpl = unsupported()
    override fun createNotificationManager(): NotificationManagerNativeImpl = unsupported()
    override fun createNetworkMonitor(): NetworkMonitorNativeImpl = object : NetworkMonitorNativeImpl {
        override var isDisposed: Boolean = false
        override fun dispose() { isDisposed = true }
        override fun isOnline(): Boolean = true
        override fun setOnConnectivityChanged(listener: ((Boolean) -> Unit)?) {}
    }
}
private class HiddenReceiverApplication : com.nexustools.genericui.component.shell.Application() {
    var onCreateMainFragmentCalls: Int = 0
    var lastReceivedArgs: List<String> = emptyList()

    override fun onCreateMainFragment(args: FragmentBundle?): Fragment? {
        onCreateMainFragmentCalls++
        lastReceivedArgs = args?.getCommandLineArgs().orEmpty()
        val fragment = super.createMainFragment(args) ?: CliAwareMainFragment()
        setFragment(fragment)
        mainWindow.hide()
        return fragment
    }
}

@JestSuite
val genericUiLaunchSequenceAndResourceSuite: JestSuiteNode = jestSuite("GenericUiLaunchSequenceAndResourceTest") {
    var savedThemeMode = GenericUI.defaultThemeMode

    var savedThemeConfig = GenericUI.defaultThemeConfig

    var savedAppName = GenericUI.applicationName

    var savedActiveFactory = GenericUI.activeFactory

    beforeEach {

        savedThemeMode = GenericUI.defaultThemeMode
        savedThemeConfig = GenericUI.defaultThemeConfig
        savedAppName = GenericUI.applicationName
        savedActiveFactory = GenericUI.activeFactory

    }

    afterEach {

        GenericUI.defaultThemeMode = savedThemeMode
        GenericUI.defaultThemeConfig = savedThemeConfig
        GenericUI.applicationName = savedAppName
        GenericUI.activeFactory = savedActiveFactory

    }


    it("Desktop Application overrides onCreateMainFragment while Web ignores applicationFactory and Window supports non-destructive hide and show") {

        val descriptor = GenericUiAppDescriptor(
            appId = "com.example.receiver",
            appName = "ReceiverApp",
            windowTitle = "Episode Caster Receiver",
            windowWidth = 1280,
            windowHeight = 720,
            mainFragmentClass = CliAwareMainFragment::class,
            mainFragmentFactory = { _ -> CliAwareMainFragment() },
            applicationFactory = { _ -> HiddenReceiverApplication() }
        )

        val desktopApp = GenericUiLaunchSequence.prepareApplication(
            factory = FakeLaunchNativeFactory(),
            args = arrayOf("--port", "8009"),
            descriptor = descriptor,
            isSystemTarget = true
        ) as HiddenReceiverApplication

        expect(desktopApp.onCreateMainFragmentCalls).toEqual(1)
        expect(desktopApp.lastReceivedArgs).toEqual(listOf("--port", "8009"))
        val mainFrag = desktopApp.currentFragment as? CliAwareMainFragment
        expect(mainFrag).toBeNotNull(); if (mainFrag == null) throw AssertionError("Expected mainFrag to be non-null")
        expect(desktopApp.mainWindow.isVisible).toBe(false)
        expect(mainFrag.isWindowVisible).toBe(false)

        // Show window when casting starts, toggle fullscreen, then hide again when casting stops
        mainFrag.setFullscreen(true)
        expect(mainFrag.isFullscreen()).toBe(true)
        expect(desktopApp.mainWindow.isFullscreen()).toBe(true)

        mainFrag.showWindow()
        expect(desktopApp.mainWindow.isVisible).toBe(true)
        expect(mainFrag.isWindowVisible).toBe(true)
        expect(desktopApp.mainWindow.isFullscreen()).toBe(true)

        mainFrag.hideWindow()
        expect(desktopApp.mainWindow.isVisible).toBe(false)
        expect(mainFrag.isWindowVisible).toBe(false)
        expect(mainFrag.state).toEqual(com.nexustools.genericui.enums.fragment.FragmentState.RESUMED)
        desktopApp.dispose()

        // Verify Web / non-desktop target ignores applicationFactory
        val webApp = GenericUiLaunchSequence.prepareApplication(
            factory = null,
            args = emptyArray(),
            descriptor = descriptor,
            isSystemTarget = false
        )
        expect(webApp is HiddenReceiverApplication).toBe(false)
        expect(webApp.mainWindow.activeFragment as? CliAwareMainFragment).toBeNotNull()

    }


    it("GenericUiLaunchSequence injects command line args on system targets and omits on web") {

        var resourceInstalled = false
        var providerInstalled = false

        val descriptor = GenericUiAppDescriptor(
            appId = "com.example.test",
            appName = "TestApp",
            windowTitle = "Test Window",
            windowWidth = 1440,
            windowHeight = 900,
            themeMode = "light",
            themeColor = "#ff5500",
            mainFragmentClass = CliAwareMainFragment::class,
            mainFragmentFactory = { _ -> CliAwareMainFragment() },
            fragmentRegistrations = listOf(
                CliAwareMainFragment::class to { _ -> CliAwareMainFragment() },
                SecondaryDetailFragment::class to { _ -> SecondaryDetailFragment() }
            ),
            providerInstallers = listOf({ providerInstalled = true }),
            resourceRegistryInstaller = { resourceInstalled = true }
        )

        val systemApp = GenericUiLaunchSequence.prepareApplication(
            factory = null,
            args = arrayOf("--workspace", "D:/Projects", "--debug"),
            descriptor = descriptor,
            isSystemTarget = true
        )
        expect(resourceInstalled).toBe(true)
        expect(providerInstalled).toBe(true)
        expect(FragmentRegistry.isRegistered(SecondaryDetailFragment::class)).toBe(true)
        expect(systemApp.getThemeMode()).toEqual(ThemeMode.LIGHT)
        expect(systemApp.getThemeColor()).toEqual("#ff5500")
        expect(systemApp.mainWindow.getTitle()).toEqual("Test Window")
        expect(systemApp.mainWindow.getWindowSize().width).toEqual(1440)
        expect(systemApp.mainWindow.getWindowSize().height).toEqual(900)

        val activeMain = systemApp.mainWindow.activeFragment as? CliAwareMainFragment
        expect(activeMain).toBeNotNull(); if (activeMain == null) throw AssertionError("Expected activeMain to be non-null")
        val sysBundle = activeMain.receivedBundle ?: activeMain.arguments
        expect(sysBundle).toBeNotNull(); if (sysBundle == null) throw AssertionError("Expected sysBundle to be non-null")
        expect(sysBundle.hasCommandLineArgs()).toBe(true)
        expect(sysBundle.getCommandLineArgs()).toEqual(listOf("--workspace", "D:/Projects", "--debug"))

        val webApp = GenericUiLaunchSequence.prepareApplication(
            factory = null,
            args = arrayOf("--ignored"),
            descriptor = descriptor,
            isSystemTarget = false
        )
        val webMain = webApp.mainWindow.activeFragment as? CliAwareMainFragment
        expect(webMain).toBeNotNull(); if (webMain == null) throw AssertionError("Expected webMain to be non-null")
        expect(webMain.receivedBundle?.hasCommandLineArgs() == true).toBe(false)
        expect(webMain.arguments?.hasCommandLineArgs() == true).toBe(false)

    }


    it("ResourceID and ResourceResolver resolve strings colors dimens and component overloads") {

        val titleId = ResourceID(0x7f020001, ResourceType.STRING, "welcome_msg")
        val accentId = ResourceID(0x7f030001, ResourceType.COLOR, "accent_color")
        val spacingId = ResourceID(0x7f040001, ResourceType.DIMEN, "header_height")
        val logoId = ResourceID(0x7f010001, ResourceType.DRAWABLE, "app_logo", "drawable/app_logo.png")

        Resources.activeTable.registerString(titleId, "Hello %1\$s (%2\$d)")
        Resources.activeTable.registerColor(accentId, RgbaColor.fromHex("#123456"))
        Resources.activeTable.registerDimen(spacingId, 64f)

        expect(ResourceResolver.getString(titleId, "World", 42)).toEqual("Hello World (42)")
        expect(ResourceResolver.getColor(accentId)).toEqual(RgbaColor.fromHex("#123456"))
        expect(ResourceResolver.getDimenPx(spacingId)).toEqual(64f)
        expect(ResourceResolver.getUrl(logoId).contains("app_logo")).toBe(true)

        val label = Label(titleId)
        expect(label.text).toEqual("Hello %1\$s (%2\$d)")
        label.setText(titleId, "GenericUI", 7)
        expect(label.text).toEqual("Hello GenericUI (7)")

        val btn = Button(titleId, logoId)
        expect(btn.text.isNotEmpty()).toBe(true)

        val img = Image(logoId)
        expect(img.resourceId).toEqual(logoId)

        val icon = Icon(logoId, 24)
        expect(icon.iconRes).toEqual(logoId)

        val win = Window(title = "Icon Window")
        win.setWindowIcon(logoId)
        expect(win.getWindowIcon()).toEqual(logoId.toResourceUri())

    }


    it("GenericUiLaunchSequence preserves explicit Application dark theme and applies stylesheets before single showWindow") {

        val events = mutableListOf<String>()
        var showWindowCalls = 0
        val createdContainer = StyledContainer("root-box").apply {
            addClass("dark-panel")
        }

        class ExplicitDarkStyledApp : Application(
            initialContent = createdContainer,
            title = "Explicit Dark Receiver",
            initialThemeColor = "#4f8cff"
        ) {
            init {
                setThemeMode(ThemeMode.DARK)
                setThemeColor("#FF7E96")
            }

            override fun onApplicationStarted() {
                val bgHex = (createdContainer.computedStyle?.backgroundColor ?: createdContainer.style.backgroundColor)
                    ?.toHex()?.lowercase().orEmpty()
                events.add("started:$bgHex")
                super.onApplicationStarted()
                if (!mainWindow.isWindowShown) {
                    mainWindow.show()
                }
            }
        }

        val appImpl = object : ApplicationNativeImpl<Any> {
            override val nativeApplication: Any = Any()
            override var isDisposed: Boolean = false
            private var mode: ThemeMode = ThemeMode.AUTO
            private var colorHex: String? = null
            private var themeConfig: ThemeConfig = ThemeConfig.DEFAULT
            override fun dispose() { isDisposed = true }
            override fun setThemeMode(mode: ThemeMode) { this.mode = mode }
            override fun getThemeMode(): ThemeMode = mode
            override fun setThemeColor(colorHex: String?) { this.colorHex = colorHex }
            override fun getThemeColor(): String? = colorHex
            override fun setThemeConfig(config: ThemeConfig) { this.themeConfig = config }
            override fun getThemeConfig(): ThemeConfig = themeConfig
            override fun runEventLoop(onStarted: () -> Unit) { onStarted() }
            override fun exitApplication(exitCode: Int) {}
        }

        val trackingFactory = object : NativeFactory by FakeLaunchNativeFactory() {
            override fun createApplication(): ApplicationNativeImpl<*> = appImpl
            override fun createWindow(): WindowNativeImpl<*> = object : WindowNativeImpl<Any> by FakeWindowNativeImpl() {
                override fun showWindow() {
                    showWindowCalls++
                    val bgHex = (createdContainer.computedStyle?.backgroundColor ?: createdContainer.style.backgroundColor)
                        ?.toHex()?.lowercase().orEmpty()
                    events.add("show:$bgHex")
                }
            }
        }

        val parsedSheet = CssStyleSheet.parse(
            """
            .dark-panel {
                background-color: #112233;
            }
            """.trimIndent()
        )
        val compiledSheet = object : PrecompiledStyleSheet {
            override val name: String = "receiver_test"
            override val sourcePath: String = "styles/receiver_test.scss"
            override val cssResourcePath: String = "styles/receiver_test.css"
            override val styleSheet: CssStyleSheet = parsedSheet
            override val rawCss: String = ".dark-panel { background-color: #112233; }"
        }

        val descriptor = GenericUiAppDescriptor(
            appId = "com.example.dark.receiver",
            appName = "Explicit Dark Receiver",
            themeMode = "auto",
            themeColor = "#0d6efd",
            applicationFactory = { ExplicitDarkStyledApp() },
            precompiledStyleSheetInstaller = { it.addStyleSheet(compiledSheet) }
        )

        val prevApp = Application.current
        try {
            val launched = GenericUiLaunchSequence.launch(
                factory = trackingFactory,
                args = emptyArray(),
                descriptor = descriptor,
                isSystemTarget = true
            ) as ExplicitDarkStyledApp

            expect(launched.getThemeMode()).toEqual(ThemeMode.DARK)
            expect(launched.getThemeColor()).toEqual("#FF7E96")
            expect(showWindowCalls).toEqual(1)
            expect(events).toEqual(listOf("started:#112233", "show:#112233"))
            launched.dispose()
        } finally {
            Application.current = prevApp
        }

    }
}
