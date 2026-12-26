package com.nexustools.genericui.core

import com.nexustools.genericui.component.action.Button
import com.nexustools.genericui.component.action.DropdownButton
import com.nexustools.genericui.component.action.SplitDropdownButton
import com.nexustools.genericui.component.action.ToggleButton
import com.nexustools.genericui.component.form.CheckBox
import com.nexustools.genericui.component.form.RadioButton
import com.nexustools.genericui.component.form.Select
import com.nexustools.genericui.component.form.Slider
import com.nexustools.genericui.component.form.TextField
import com.nexustools.genericui.component.form.styled.StyledSlider
import com.nexustools.genericui.component.fragment.ChildFragmentHost
import com.nexustools.genericui.component.fragment.Fragment
import com.nexustools.genericui.component.fragment.helper.FragmentHostFragment
import com.nexustools.genericui.component.htmlcompat.A
import com.nexustools.genericui.component.htmlcompat.Summary
import com.nexustools.genericui.component.layout.ConstraintPreservingContainer
import com.nexustools.genericui.component.layout.Container
import com.nexustools.genericui.component.layout.ContainerStackingMode
import com.nexustools.genericui.component.layout.HStack
import com.nexustools.genericui.component.layout.LayerConstraint
import com.nexustools.genericui.component.layout.LayeredContainer
import com.nexustools.genericui.component.layout.StackConstraint
import com.nexustools.genericui.component.layout.VStack
import com.nexustools.genericui.component.shell.Application
import com.nexustools.genericui.component.tabs.ButtonTab
import com.nexustools.genericui.component.tabs.Tab
import com.nexustools.genericui.component.tabs.TabContainer
import com.nexustools.genericui.component.typography.Badge
import com.nexustools.genericui.component.typography.Label
import com.nexustools.genericui.enums.bootstrap.BootstrapType
import com.nexustools.genericui.enums.system.BackendTarget
import com.nexustools.genericui.enums.system.PermissionStatus
import com.nexustools.genericui.enums.ui.ThemeMode
import com.nexustools.genericui.enums.window.DisplayCutoutMode
import com.nexustools.genericui.enums.window.WindowState
import com.nexustools.genericui.event.KeyEvent
import com.nexustools.genericui.event.PointerEvent
import com.nexustools.genericui.event.WheelEvent
import com.nexustools.genericui.exception.UnsupportedBackendCapabilityException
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
import com.nexustools.genericui.nativeimpl.system.ScreenWakeLockNativeImpl
import com.nexustools.genericui.nativeimpl.system.SystemTrayNativeImpl
import com.nexustools.genericui.nativeimpl.tabs.TabContainerNativeImpl
import com.nexustools.genericui.nativeimpl.tabs.TabNativeImpl
import com.nexustools.genericui.nativeimpl.typography.MarkdownViewNativeImpl
import com.nexustools.genericui.nativeimpl.typography.TextNativeImpl
import com.nexustools.genericui.permission.PermissionId
import com.nexustools.genericui.permission.PermissionManager
import com.nexustools.genericui.style.color.RgbaColor
import com.nexustools.genericui.style.css.ComputedStyle
import com.nexustools.genericui.style.policy.StyleEngineMode
import com.nexustools.genericui.system.ClipboardService
import com.nexustools.genericui.system.ScreenWakeLockManager
import com.nexustools.genericui.system.SystemClipboard
import com.nexustools.genericui.system.WakeLockKind
import com.nexustools.genericui.threading.DefaultUiThreadDispatcherNativeImpl
import com.nexustools.genericui.threading.GenericUiThreading
import com.nexustools.genericui.window.IWindow
import com.nexustools.genericui.window.TitleBar
import com.nexustools.genericui.window.TitleCapabilities
import com.nexustools.genericui.window.WindowChromePreference
import com.nexustools.genericui.window.WindowChromeRole
import com.nexustools.genericui.window.WindowConfiguration
import com.nexustools.genericui.window.WindowPresentationMode
import com.nexustools.knode.jest.dsl.JestSuite
import com.nexustools.knode.jest.dsl.JestSuiteNode
import com.nexustools.knode.jest.dsl.jestSuite

private open class StageA1StubNativeImpl(val tag: String) : NativeImpl<Any> {
    override val nativeWidget: Any = tag
    override val componentClassPrefix: String = tag
    override var isDisposed: Boolean = false
    private var className: String = ""
    override fun dispose() { isDisposed = true }
    override fun setClass(className: String) { this.className = className }
    override fun getClass(): String = className
    override fun addClass(className: String) { this.className = className }
    override fun removeClass(className: String) {}
    override fun hasClass(className: String): Boolean = this.className == className
    override fun setVisible(visible: Boolean) {}
    override fun isVisible(): Boolean = true
    override fun setEnabled(enabled: Boolean) {}
    override fun isEnabled(): Boolean = true
    override fun setTooltipText(tooltip: String?) {}
    override fun getTooltipText(): String? = null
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

private class FakeScreenWakeLockNativeImpl : ScreenWakeLockNativeImpl {
    val acquireCalls = mutableListOf<Pair<WakeLockKind, String>>()
    var releaseCalls: Int = 0
    override var isHeld: Boolean = false
    override var isDisposed: Boolean = false

    override fun acquire(reason: String, kind: WakeLockKind) {
        isHeld = true
        acquireCalls.add(kind to reason)
    }

    override fun release() {
        isHeld = false
        releaseCalls++
    }

    override fun dispose() {
        isDisposed = true
    }
}

private class FakeClipboardService : ClipboardService {
    var storedText: String? = null
    override var isDisposed: Boolean = false

    override fun hasText(): Boolean = storedText != null
    override fun getText(): String? = storedText
    override fun setText(text: String) { storedText = text }
    override fun clear() { storedText = null }
    override fun dispose() { isDisposed = true }
}

private class FakePermissionManagerNativeImpl : PermissionManagerNativeImpl {
    val checkedPermissions = mutableListOf<PermissionId>()
    val requestedPermissions = mutableListOf<PermissionId>()
    var statusToReturn: PermissionStatus = PermissionStatus.DENIED
    override var isDisposed: Boolean = false

    override fun checkPermission(permission: PermissionId): PermissionStatus {
        checkedPermissions.add(permission)
        return statusToReturn
    }

    override fun requestPermission(permission: PermissionId, onResult: (PermissionStatus) -> Unit) {
        requestedPermissions.add(permission)
        onResult(PermissionStatus.GRANTED)
    }

    override fun dispose() {
        isDisposed = true
    }
}

private class FakeStageA1AppNativeImpl : ApplicationNativeImpl<Any> {
    override val nativeApplication: Any = "app"
    override var isDisposed: Boolean = false
    private var themeMode: ThemeMode = ThemeMode.LIGHT
    override fun dispose() { isDisposed = true }
    override fun setThemeMode(mode: ThemeMode) { themeMode = mode }
    override fun getThemeMode(): ThemeMode = themeMode
    override fun runEventLoop(onStarted: () -> Unit) { onStarted() }
    override fun exitApplication(exitCode: Int) {}
}

private class FakeStageA1NetworkMonitor : NetworkMonitorNativeImpl {
    override var isDisposed: Boolean = false
    override fun dispose() { isDisposed = true }
    override fun isOnline(): Boolean = true
    override fun setOnConnectivityChanged(listener: ((Boolean) -> Unit)?) {}
}

private class FakeStageA1WindowNativeImpl : StageA1StubNativeImpl("window"), WindowNativeImpl<Any> {
    override val supportsCustomTitleBar: Boolean = true
    override val supportsEmbeddedMenuBarInTitleBar: Boolean = true
    override val supportsMultiWindow: Boolean = true
    override fun addChildNative(childImpl: NativeImpl<*>, index: Int) {}
    override fun removeChildNative(childImpl: NativeImpl<*>) {}
    override fun clearChildrenNative() {}
    override fun setTitle(title: String) {}
    override fun getTitle(): String = ""
    override fun setWindowSize(size: Size) {}
    override fun getWindowSize(): Size = Size(800, 600)
    override fun setWindowState(state: WindowState) {}
    override fun getWindowState(): WindowState = WindowState.NORMAL
    override fun setFullscreen(fullscreen: Boolean, cutoutMode: DisplayCutoutMode) {}
    override fun isFullscreen(): Boolean = false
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

private class FakeStageA1ContainerNativeImpl(prefix: String) : StageA1StubNativeImpl(prefix), ContainerNativeImpl<Any> {
    override fun addChildNative(childImpl: NativeImpl<*>, index: Int) {}
    override fun removeChildNative(childImpl: NativeImpl<*>) {}
    override fun clearChildrenNative() {}
}

private class FakeStageA1Factory(
    override val supportsScreenWakeLock: Boolean = true,
    override val supportsClipboardService: Boolean = true,
    override val isSplashScreenSupported: Boolean = true
) : NativeFactory {
    val wakeLockImpl = FakeScreenWakeLockNativeImpl()
    val clipboardService = FakeClipboardService()
    val permissionManager = FakePermissionManagerNativeImpl()
    var splashStatus: String? = null
    var splashProgress: Int? = null
    var splashError: String? = null
    var splashFinishedCount: Int = 0

    private fun unsupported(): Nothing = throw UnsupportedOperationException("Unused in StageA1 test")
    override val backendTarget: BackendTarget = BackendTarget.Swing
    override fun createApplication(): ApplicationNativeImpl<*> = FakeStageA1AppNativeImpl()
    override fun createWindow(): WindowNativeImpl<*> = FakeStageA1WindowNativeImpl()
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
    override fun createContainer(classPrefix: String): ContainerNativeImpl<*> = FakeStageA1ContainerNativeImpl(classPrefix)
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
    override fun createPermissionManager(): PermissionManagerNativeImpl = permissionManager
    override fun createSystemTray(): SystemTrayNativeImpl = unsupported()
    override fun createNetworkMonitor(): NetworkMonitorNativeImpl = FakeStageA1NetworkMonitor()
    override fun createScreenWakeLock(): ScreenWakeLockNativeImpl = wakeLockImpl
    override fun createClipboardService(): ClipboardService = clipboardService

    override fun setSplashScreenStatus(statusText: String, type: BootstrapType) {
        splashStatus = statusText
    }

    override fun setSplashScreenProgress(progressPercent: Int, type: BootstrapType) {
        splashProgress = progressPercent
    }

    override fun setSplashScreenError(message: String, stackTrace: String?, title: String) {
        splashError = message
    }

    override fun finishSplashScreen() {
        splashFinishedCount++
    }
}

@JestSuite
val stageA1CoreAbstractionsSuite: JestSuiteNode = jestSuite("StageA1CoreAbstractionsTest") {
    var savedFactory: NativeFactory? = null

    beforeEach {
        savedFactory = GenericUI.activeFactory
        GenericUiThreading.customDispatcherOverride = null
    }

    afterEach {
        GenericUI.resetForTests()
        GenericUI.activeFactory = savedFactory
        GenericUiThreading.customDispatcherOverride = null
    }

    it("abstract component attributes and style engine mode walk cleanly without alien string checks") {
        val root = Container("root")
        val child = Container("child")
        val nested = Label("Nested")
        val nativeSubtree = Container("native-subtree").apply {
            styleEngineMode = StyleEngineMode.NATIVE
        }
        val nestedInNative = Label("NativeChild")
        nativeSubtree.addChild(nestedInNative)
        root.addChild(child)
        child.addChild(nested)
        root.addChild(nativeSubtree)

        root.styleEngineMode = StyleEngineMode.CUSTOM
        expect(root.getAttribute("data-style-engine")).toEqual("custom")
        expect(root.isHostedInCustomStyleEngine()).toBe(true)
        expect(nested.isHostedInCustomStyleEngine()).toBe(true)
        expect(nativeSubtree.getAttribute("data-style-engine")).toEqual("native")
        expect(nativeSubtree.isHostedInCustomStyleEngine()).toBe(false)
        expect(nestedInNative.isHostedInCustomStyleEngine()).toBe(false)

        root.styleEngineMode = StyleEngineMode.INHERIT
        expect(root.getAttribute("data-style-engine")).toBeNull()
        expect(nested.isHostedInCustomStyleEngine()).toBe(false)

        // Unrecognized/legacy string tokens no longer trigger custom style engine
        root.setAttribute("data-style-engine", "alien")
        expect(root.isHostedInCustomStyleEngine()).toBe(false)

        root.surfaceThemeOverride = ThemeMode.DARK
        expect(root.getAttribute("data-surface-theme")).toEqual("dark")
        root.surfaceThemeOverride = ThemeMode.LIGHT
        expect(root.getAttribute("data-surface-theme")).toEqual("light")
        root.surfaceThemeOverride = null
        expect(root.getAttribute("data-surface-theme")).toBeNull()

        root.isWindowDragRegion = true
        expect(root.getAttribute("data-window-drag-region")).toEqual("true")
        root.isWindowDragRegion = false
        expect(root.getAttribute("data-window-drag-region")).toBeNull()

        root.windowChromeRole = WindowChromeRole.TITLE_BAR
        expect(root.getAttribute("data-window-chrome-role")).toEqual("title-bar")
        root.windowChromeRole = WindowChromeRole.CONTROLS_GROUP
        expect(root.getAttribute("data-window-chrome-role")).toEqual("controls-group")
        root.windowChromeRole = null
        expect(root.getAttribute("data-window-chrome-role")).toBeNull()
    }

    it("focusable override, focus leaf, and performDefaultAction work uniformly") {
        val label = Label("Plain Label")
        expect(label.supportsFocus).toBe(false)
        expect(label.isFocusable).toBe(false)
        label.focusableOverride = true
        expect(label.isFocusable).toBe(true)
        label.focusableOverride = false
        expect(label.isFocusable).toBe(false)
        label.focusableOverride = null
        expect(label.isFocusable).toBe(false)

        var clicked = 0
        val btn = Button("Click").apply {
            onClick = { clicked++ }
        }
        expect(btn.isFocusLeaf).toBe(true)
        expect(btn.isFocusable).toBe(true)
        expect(btn.performDefaultAction()).toBe(true)
        expect(clicked).toEqual(1)

        btn.focusableOverride = false
        expect(btn.isFocusable).toBe(false)
        btn.isEnabled = false
        expect(btn.performDefaultAction()).toBe(false)
        expect(clicked).toEqual(1)

        val checkBox = CheckBox("Agree", checked = false)
        var checkUpdates = 0
        checkBox.onCheckedChanged = { checkUpdates++ }
        expect(checkBox.isFocusLeaf).toBe(true)
        expect(checkBox.performDefaultAction()).toBe(true)
        expect(checkBox.isChecked).toBe(true)
        expect(checkUpdates).toEqual(1)

        val radio = RadioButton("a", "Option A", checked = false)
        expect(radio.isFocusLeaf).toBe(true)
        expect(radio.performDefaultAction()).toBe(true)
        expect(radio.isChecked).toBe(true)

        val tabs = TabContainer()
        val tab1 = Tab(title = "One", tabId = "one")
        val tab2 = Tab(title = "Two", tabId = "two")
        tabs.addTab(tab1, Label("One content"))
        tabs.addTab(tab2, Label("Two content"))
        expect(tab2.isFocusLeaf).toBe(true)
        expect(tabs.selectedIndex).toEqual(0)
        expect(tab2.performDefaultAction()).toBe(true)
        expect(tabs.selectedIndex).toEqual(1)
        expect(tab1.isSelected).toBe(false)
        expect(tab2.isSelected).toBe(true)

        var buttonTabClicked = 0
        val btnTab = ButtonTab("add", "+") { buttonTabClicked++ }
        expect(btnTab.performDefaultAction()).toBe(true)
        expect(buttonTabClicked).toEqual(1)

        var primarySplits = 0
        val splitBtn = SplitDropdownButton("Split", onPrimaryAction = { primarySplits++ })
        expect(splitBtn.isFocusLeaf).toBe(true)
        expect(splitBtn.performDefaultAction()).toBe(true)
        expect(primarySplits).toEqual(1)

        val anchor = A("Docs", href = "https://example.org")
        val summary = Summary("More")
        val select = Select()
        val dropdown = DropdownButton("Menu")
        val slider = Slider()
        val styledSlider = StyledSlider()
        val field = TextField()
        expect(anchor.isFocusLeaf).toBe(true)
        expect(summary.isFocusLeaf).toBe(true)
        expect(select.isFocusLeaf).toBe(true)
        expect(dropdown.isFocusLeaf).toBe(true)
        expect(slider.isFocusLeaf).toBe(true)
        expect(styledSlider.isFocusLeaf).toBe(true)
        expect(field.isFocusLeaf).toBe(true)
    }

    it("fullscreen delegate, listeners, onThemeChanged, stackingMode, and ConstraintPreservingContainer work") {
        val delegateHost = Container("delegate-host")
        val caller = Container("caller").apply {
            fullscreenDelegate = delegateHost
        }
        val observed = mutableListOf<Boolean>()
        val subscription = caller.addFullscreenListener { observed.add(it) }

        caller.requestFullscreen()
        expect(caller.isFullscreen()).toBe(true)
        expect(delegateHost.isFullscreen()).toBe(true)
        expect(observed).toEqual(listOf(true))

        expect(caller.toggleFullscreen()).toBe(false)
        expect(delegateHost.isFullscreen()).toBe(false)
        expect(observed).toEqual(listOf(true, false))

        subscription.dispose()
        caller.requestFullscreen()
        expect(observed).toEqual(listOf(true, false))
        caller.exitFullscreen()

        // Custom component receives onThemeChanged through Application refresh
        var themeChanges = 0
        val customThemeAware = object : AbstractComponent("custom-theme") {
            override fun createNativeImpl(factory: NativeFactory): NativeImpl<*> =
                FakeStageA1ContainerNativeImpl("custom-theme")

            override fun onThemeChanged() {
                themeChanges++
            }
        }
        val factory = FakeStageA1Factory()
        val app = Application(title = "ThemeTest")
        app.run(factory)
        app.mainWindow.setContent(Container("win-root").apply { addChild(customThemeAware) })
        app.setThemeMode(ThemeMode.DARK)
        expect(themeChanges > 0).toBe(true)
        app.dispose()

        // Badge dark surface detection honors surfaceThemeOverride and background luminance
        val badge = Badge("LIVE", type = BootstrapType.INFO, pill = true)
        val lightSurface = Container("light-surf").apply {
            surfaceThemeOverride = ThemeMode.LIGHT
            addChild(badge)
        }
        expect(badge.isOnDarkSurface()).toBe(false)
        lightSurface.surfaceThemeOverride = ThemeMode.DARK
        expect(badge.isOnDarkSurface()).toBe(true)
        lightSurface.surfaceThemeOverride = null
        lightSurface.style.backgroundColor = RgbaColor(20, 20, 24, 255)
        expect(badge.isOnDarkSurface()).toBe(true)

        // Stacking modes and ConstraintPreservingContainer
        val layered = LayeredContainer()
        expect(layered.stackingMode).toEqual(ContainerStackingMode.LAYERED)
        expect(layered.getAttribute("data-stacking-mode")).toEqual("layered")

        val floatingChild = Label("Float")
        val layerConstraint = LayerConstraint.float(zIndex = 25, offsetXPx = 12)
        layered.addLayer(floatingChild, layerConstraint)
        val capturedLayer = (layered as ConstraintPreservingContainer).captureChildConstraint(floatingChild)
        expect(capturedLayer).toEqual(layerConstraint)
        layered.removeChild(floatingChild)
        layered.insertChildWithConstraint(floatingChild, 0, capturedLayer)
        expect(layered.getLayerConstraint(floatingChild)).toEqual(layerConstraint)

        val vStack = VStack()
        val vItem = Label("Weighted")
        val stackConstraint = StackConstraint.weight(2.5f)
        vStack.addChild(vItem, stackConstraint)
        val capturedV = (vStack as ConstraintPreservingContainer).captureChildConstraint(vItem)
        vStack.removeChild(vItem)
        vStack.insertChildWithConstraint(vItem, 0, capturedV)
        expect(vStack.getChildConstraint(vItem)).toEqual(stackConstraint)

        val hStack = HStack()
        val hItem = Label("HItem")
        hStack.addChild(hItem, stackConstraint)
        val capturedH = (hStack as ConstraintPreservingContainer).captureChildConstraint(hItem)
        hStack.removeChild(hItem)
        hStack.insertChildWithConstraint(hItem, 0, capturedH)
        expect(hStack.getChildConstraint(hItem)).toEqual(stackConstraint)
    }

    it("wake lock manager, system clipboard, permission id, unwrapHostFactory, and splash hooks work") {
        // Without activeFactory: wake lock still ref-counts; clipboard is unsupported
        expect(ScreenWakeLockManager.isSupported).toBe(false)
        val offlineHandle = ScreenWakeLockManager.acquire("offline-op", WakeLockKind.PARTIAL_CPU)
        expect(ScreenWakeLockManager.activeLockCount).toEqual(1)
        offlineHandle.dispose()
        expect(ScreenWakeLockManager.activeLockCount).toEqual(0)

        expect(SystemClipboard.isSupported).toBe(false)
        val factoryNoCaps = FakeStageA1Factory(
            supportsScreenWakeLock = false,
            supportsClipboardService = false,
            isSplashScreenSupported = false
        )
        GenericUI.activeFactory = factoryNoCaps
        var caughtUnsupported = false
        try {
            SystemClipboard.getText()
        } catch (_: UnsupportedBackendCapabilityException) {
            caughtUnsupported = true
        }
        expect(caughtUnsupported).toBe(true)

        val factory = FakeStageA1Factory()
        GenericUI.activeFactory = factory
        expect(factory.unwrapHostFactory() === factory).toBe(true)
        val wrappedFactory = object : NativeFactory by factory {
            override fun unwrapHostFactory(): NativeFactory = factory.unwrapHostFactory()
        }
        expect(wrappedFactory.unwrapHostFactory() === factory).toBe(true)

        // ScreenWakeLockManager ref counting & strongest kind escalation
        expect(ScreenWakeLockManager.isSupported).toBe(true)
        val cpuLock = ScreenWakeLockManager.acquire("download", WakeLockKind.PARTIAL_CPU)
        expect(ScreenWakeLockManager.activeLockCount).toEqual(1)
        expect(factory.wakeLockImpl.acquireCalls.last()).toEqual(WakeLockKind.PARTIAL_CPU to "download")

        val brightLock = ScreenWakeLockManager.acquire("playback", WakeLockKind.SCREEN_BRIGHT)
        expect(ScreenWakeLockManager.activeLockCount).toEqual(2)
        expect(factory.wakeLockImpl.acquireCalls.last()).toEqual(WakeLockKind.SCREEN_BRIGHT to "playback")

        // Disposing CPU lock while SCREEN_BRIGHT remains active must keep native wake lock active
        cpuLock.dispose()
        cpuLock.dispose()
        expect(ScreenWakeLockManager.activeLockCount).toEqual(1)
        expect(factory.wakeLockImpl.releaseCalls).toEqual(0)

        brightLock.dispose()
        expect(ScreenWakeLockManager.activeLockCount).toEqual(0)
        expect(factory.wakeLockImpl.releaseCalls).toEqual(1)

        // SystemClipboard sync & async round-trip
        expect(SystemClipboard.isSupported).toBe(true)
        expect(SystemClipboard.hasText()).toBe(false)
        SystemClipboard.setText("hello-sync")
        expect(SystemClipboard.hasText()).toBe(true)
        expect(SystemClipboard.getText()).toEqual("hello-sync")
        SystemClipboard.setTextAsync("hello-async")
        expect(SystemClipboard.getTextAsync()).toEqual("hello-async")
        SystemClipboard.clear()
        expect(SystemClipboard.hasText()).toBe(false)

        // PermissionId constants & custom IDs
        val customCamera = PermissionId("android.permission.CAMERA")
        expect(customCamera).toEqual(PermissionId("android.permission.CAMERA"))
        expect(PermissionId.SYSTEM_TRAY.id).toEqual("system_tray")
        expect(PermissionManager.checkPermission(PermissionId.STORAGE_READ)).toEqual(PermissionStatus.DENIED)
        expect(PermissionManager.checkPermission(customCamera)).toEqual(PermissionStatus.DENIED)
        var requestedStatus: PermissionStatus? = null
        PermissionManager.requestPermission(PermissionId.STORAGE_WRITE) { requestedStatus = it }
        expect(requestedStatus).toEqual(PermissionStatus.GRANTED)
        expect(factory.permissionManager.checkedPermissions).toEqual(listOf(PermissionId.STORAGE_READ, customCamera))
        expect(factory.permissionManager.requestedPermissions).toEqual(listOf(PermissionId.STORAGE_WRITE))

        // GenericUI UI thread helpers & withUiThread
        expect(GenericUI.isOnUiThread()).toBe(true)
        var uiRuns = 0
        GenericUI.runOnUiThread { uiRuns++ }
        expect(uiRuns).toEqual(1)
        val computed = GenericUI.withUiThread { "ui-ok" }
        expect(computed).toEqual("ui-ok")

        GenericUiThreading.customDispatcherOverride = DefaultUiThreadDispatcherNativeImpl(isSplitThreadingEnabled = true)
        var crossThreadResult = ""
        var ranOnUiDuringWith = false
        GenericUiThreading.runOnLogic {
            expect(GenericUI.isOnUiThread()).toBe(false)
            // Note: calling suspend withUiThread inside a non-suspend runOnLogic lambda isn't possible,
            // so test runOnUiThread dispatch here cleanly
            GenericUI.runOnUiThread {
                ranOnUiDuringWith = GenericUI.isOnUiThread()
                crossThreadResult = "queued-to-ui"
            }
        }
        expect(ranOnUiDuringWith).toBe(true)
        expect(crossThreadResult).toEqual("queued-to-ui")

        // Splash screen hooks on Application
        val app = Application(title = "SplashApp")
        app.run(factory)
        expect(app.isSplashScreenSupported).toBe(true)
        expect(factory.splashFinishedCount).toEqual(1)
        app.setSplashScreenStatus("Loading extensions...")
        app.setSplashScreenProgress(42)
        app.setSplashScreenError("Recoverable notice")
        app.finishSplashScreen()
        expect(factory.splashStatus).toEqual("Loading extensions...")
        expect(factory.splashProgress).toEqual(42)
        expect(factory.splashError).toEqual("Recoverable notice")
        expect(factory.splashFinishedCount).toEqual(2)
        app.dispose()
    }

    it("window chrome preference, title capabilities, and ChildFragmentHost delegation behave consistently") {
        val unsupportedCaps = TitleCapabilities(
            isSupported = true,
            isTitleBarRequired = true,
            supportsCustomTitleBar = false,
            supportsCustomComponents = false,
            prefersTranslucentCustomTitleBarBackdrop = false,
            usesNativeClientTitleBarControls = false
        )
        val customWin = object : IWindow {
            var currentCaps: TitleCapabilities = TitleCapabilities(
                isSupported = true,
                isTitleBarRequired = true,
                supportsCustomTitleBar = true,
                supportsCustomComponents = true,
                prefersTranslucentCustomTitleBarBackdrop = true,
                usesNativeClientTitleBarControls = true
            )
            var lastUndecorated: Boolean = false
            var clearedTitleBarCalls: Int = 0
            override val windowId: String = "custom-win"
            override val ownerWindow: IWindow? = null
            override val childWindows: List<IWindow> = emptyList()
            override val titleCapabilities: TitleCapabilities get() = currentCaps
            override val supportsMultipleWindows: Boolean = false
            override val supportsDialogWindows: Boolean = false
            override var windowBounds: Rect = Rect(0, 0, 800, 600)
            override val isWindowShown: Boolean = true
            override val isVisible: Boolean = true
            override val isWindowFocused: Boolean = true
            override val isClosable: Boolean = true
            override val isMinimizable: Boolean = true
            override val isMaximizable: Boolean = true
            override val isResizable: Boolean = true
            override val isModal: Boolean = false
            override val isToolWindow: Boolean = false
            override val isAlwaysOnTop: Boolean = false
            override val isUndecorated: Boolean get() = lastUndecorated
            override fun setUndecorated(undecorated: Boolean) { lastUndecorated = undecorated }
            override fun getWindowIcon(): String? = null
            override fun setWindowIcon(iconPathOrSvg: String?) {}
            override fun setTitleBar(titleBar: TitleBar?) { if (titleBar == null) clearedTitleBarCalls++ }
            override fun getTitleBar(): TitleBar? = null
            override fun isFullscreen(): Boolean = false
            override fun setFullscreen(fullscreen: Boolean, cutoutMode: DisplayCutoutMode) {}
            override fun show(factory: NativeFactory?) {}
            override fun hide() {}
            override fun close() {}
            override fun minimize() {}
            override fun maximize() {}
            override fun restore() {}
            override fun focus() {}
            override fun bringToFront() {}
            override fun setContent(container: Container) {}
            override fun getContent(): Container? = null
            override val fragmentContainer: com.nexustools.genericui.component.fragment.FragmentContainer? = null
            override fun getOrCreateFragmentContainer(): com.nexustools.genericui.component.fragment.FragmentContainer =
                throw UnsupportedOperationException()
            override fun setTitle(title: String) {}
            override fun getTitle(): String = ""
            override fun setWindowSize(size: Size) {}
            override fun getWindowSize(): Size = Size.ZERO
            override fun setWindowState(state: WindowState) {}
            override fun getWindowState(): WindowState = WindowState.NORMAL
            override fun setOnWindowFocusChanged(listener: ((Boolean) -> Unit)?) {}
            override fun setOnWindowResize(listener: ((WindowConfiguration) -> Unit)?) {}
            override fun setOnWindowCloseRequested(listener: (() -> Boolean)?) {}
            override fun dispose() {}
            override var isDisposed: Boolean = false
        }

        expect(customWin.titleCapabilities.prefersTranslucentCustomTitleBarBackdrop).toBe(true)
        expect(customWin.titleCapabilities.usesNativeClientTitleBarControls).toBe(true)
        expect(customWin.applyChromePreference(WindowChromePreference.CUSTOM_OVERLAY_CHROME)).toBe(true)
        expect(customWin.isUndecorated).toBe(true)
        expect(customWin.clearedTitleBarCalls).toEqual(1)

        expect(customWin.applyChromePreference(WindowChromePreference.SYSTEM_DEFAULT)).toBe(true)
        expect(customWin.isUndecorated).toBe(false)

        customWin.currentCaps = unsupportedCaps
        expect(customWin.applyChromePreference(WindowChromePreference.CUSTOM_OVERLAY_CHROME)).toBe(false)
        expect(customWin.isUndecorated).toBe(false)
        expect(customWin.applyChromePreference(WindowChromePreference.BORDERLESS)).toBe(true)
        expect(customWin.isUndecorated).toBe(true)

        val hostFrag = FragmentHostFragment()
        val observedModes = mutableListOf<WindowPresentationMode>()
        val childFrag = object : Fragment() {
            override val windowChromePreference: WindowChromePreference =
                WindowChromePreference.CUSTOM_OVERLAY_CHROME

            override fun onPresentationModeChanged(mode: WindowPresentationMode) {
                super.onPresentationModeChanged(mode)
                observedModes.add(mode)
            }
        }.apply {
            setFullscreen(false, DisplayCutoutMode.ALWAYS)
        }
        hostFrag.setRootFragment(childFrag)
        expect((hostFrag as ChildFragmentHost).activeChildFragment === childFrag).toBe(true)
        expect(hostFrag.windowChromePreference).toEqual(WindowChromePreference.CUSTOM_OVERLAY_CHROME)
        expect(hostFrag.getDisplayCutoutMode()).toEqual(DisplayCutoutMode.ALWAYS)
        hostFrag.onPresentationModeChanged(WindowPresentationMode.EMBEDDED)
        expect(childFrag.presentationMode).toEqual(WindowPresentationMode.EMBEDDED)
        expect(observedModes).toEqual(listOf(WindowPresentationMode.EMBEDDED))
    }
}
