package com.nexustools.genericui.component.fragment

import com.nexustools.genericui.component.dialog.DialogWindow
import com.nexustools.genericui.component.fragment.helper.FragmentHostSystem
import com.nexustools.genericui.component.fragment.helper.FragmentRouteEntry
import com.nexustools.genericui.component.fragment.helper.TabItemSpec
import com.nexustools.genericui.component.fragment.helper.TabbedChromeMode
import com.nexustools.genericui.component.fragment.helper.TabbedChromeStyle
import com.nexustools.genericui.component.fragment.helper.TabbedFragment
import com.nexustools.genericui.component.fragment.helper.TabbedFragmentConfig
import com.nexustools.genericui.component.layout.Container
import com.nexustools.genericui.component.layout.FlexBox
import com.nexustools.genericui.component.media.Image
import com.nexustools.genericui.component.shell.Window
import com.nexustools.genericui.component.typography.Label
import com.nexustools.genericui.core.GenericUI
import com.nexustools.genericui.core.NativeFactory
import com.nexustools.genericui.core.NativeImpl
import com.nexustools.genericui.core.UiTimerScheduler
import com.nexustools.genericui.enums.dialog.DialogPresentationStyle
import com.nexustools.genericui.enums.system.BackendTarget
import com.nexustools.genericui.enums.ui.ObjectFit
import com.nexustools.genericui.enums.ui.ThemeMode
import com.nexustools.genericui.enums.window.DisplayCutoutMode
import com.nexustools.genericui.enums.window.WindowState
import com.nexustools.genericui.event.KeyEvent
import com.nexustools.genericui.event.KeyShortcut
import com.nexustools.genericui.event.PointerEvent
import com.nexustools.genericui.event.WheelEvent
import com.nexustools.genericui.exception.FragmentMultipleWindowsUnsupportedException
import com.nexustools.genericui.exception.MultipleWindowsUnsupportedException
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
import com.nexustools.genericui.style.color.ImageTintMode
import com.nexustools.genericui.style.color.RgbaColor
import com.nexustools.genericui.style.css.ComputedStyle
import com.nexustools.genericui.style.css.StyledVisualSpec
import com.nexustools.genericui.window.TitleBar
import com.nexustools.genericui.window.TitleCapabilities
import com.nexustools.genericui.window.WindowConfiguration
import com.nexustools.knode.jest.dsl.JestSuite
import com.nexustools.knode.jest.dsl.JestSuiteNode
import com.nexustools.knode.jest.dsl.jestSuite

private class W6HomeFrag : Fragment() {
    var restoredParam: String? = null
    init { pageTitle = "Home" }
    override fun onRestoreInstanceState(savedState: FragmentBundle) {
        super.onRestoreInstanceState(savedState)
        restoredParam = savedState.getString("savedKey")
    }
}

private class W6DetailFrag : Fragment() {
    init { pageTitle = "Detail" }
}

private class W6DialogFrag : Fragment() {
    init { pageTitle = "DialogFrag" }
}

private class W6SingleWinFrag : Fragment()

private class W6TabChildFrag(title: String) : Fragment() {
    init {
        pageTitle = title
        addChild(Label(title))
    }
}

private open class W6FTBaseNative(override val componentClassPrefix: String) : NativeImpl<Any> {
    override val nativeWidget: Any = Any()
    override var isDisposed: Boolean = false
    private var cls = ""
    private var vis = true
    private var en = true
    private var tip: String? = null
    override fun dispose() { isDisposed = true }
    override fun setClass(className: String) { cls = className }
    override fun getClass(): String = cls
    override fun addClass(className: String) {}
    override fun removeClass(className: String) {}
    override fun hasClass(className: String): Boolean = false
    override fun setVisible(visible: Boolean) { vis = visible }
    override fun isVisible(): Boolean = vis
    override fun setEnabled(enabled: Boolean) { en = enabled }
    override fun isEnabled(): Boolean = en
    override fun setTooltipText(tooltip: String?) { tip = tooltip }
    override fun getTooltipText(): String? = tip
    override fun getBounds(): Rect = Rect(0, 0, 1280, 720)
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

private open class W6FTContainerNative(prefix: String) : W6FTBaseNative(prefix), ContainerNativeImpl<Any> {
    override fun addChildNative(childImpl: NativeImpl<*>, index: Int) {}
    override fun removeChildNative(childImpl: NativeImpl<*>) {}
    override fun clearChildrenNative() {}
}

private class W6FTStyledContainerNative(prefix: String) : W6FTContainerNative(prefix), StyledContainerNativeImpl<Any> {
    private var visSpec = StyledVisualSpec()
    var onPointerEnterCb: ((PointerEvent) -> Unit)? = null
    var onPointerLeaveCb: ((PointerEvent) -> Unit)? = null
    var onPointerDownCb: ((PointerEvent) -> Unit)? = null
    var onPointerUpCb: ((PointerEvent) -> Unit)? = null
    var onClickCb: (() -> Unit)? = null
    override fun setStyledVisuals(visuals: StyledVisualSpec) { visSpec = visuals }
    override fun getStyledVisuals(): StyledVisualSpec = visSpec
    override fun setOnClick(listener: (() -> Unit)?) { onClickCb = listener }
    override fun setOnPointerDown(listener: ((PointerEvent) -> Unit)?) { onPointerDownCb = listener }
    override fun setOnPointerUp(listener: ((PointerEvent) -> Unit)?) { onPointerUpCb = listener }
    override fun setOnPointerEnter(listener: ((PointerEvent) -> Unit)?) { onPointerEnterCb = listener }
    override fun setOnPointerLeave(listener: ((PointerEvent) -> Unit)?) { onPointerLeaveCb = listener }
}

private class W6FTStyledButtonNative(prefix: String) : W6FTBaseNative(prefix), StyledButtonNativeImpl<Any> {
    private var txt = ""
    private var icon: String? = null
    private var base = StyledVisualSpec()
    private var hover: StyledVisualSpec? = null
    private var focus: StyledVisualSpec? = null
    private var active: StyledVisualSpec? = null
    private var disabled: StyledVisualSpec? = null
    var clickCb: (() -> Unit)? = null
    override fun setText(text: String) { txt = text }
    override fun getText(): String = txt
    override fun setIcon(icon: String?) { this.icon = icon }
    override fun getIcon(): String? = icon
    override fun setBaseVisuals(visuals: StyledVisualSpec) { base = visuals }
    override fun getBaseVisuals(): StyledVisualSpec = base
    override fun setHoverVisuals(visuals: StyledVisualSpec?) { hover = visuals }
    override fun getHoverVisuals(): StyledVisualSpec? = hover
    override fun setFocusVisuals(visuals: StyledVisualSpec?) { focus = visuals }
    override fun getFocusVisuals(): StyledVisualSpec? = focus
    override fun setActiveVisuals(visuals: StyledVisualSpec?) { active = visuals }
    override fun getActiveVisuals(): StyledVisualSpec? = active
    override fun setDisabledVisuals(visuals: StyledVisualSpec?) { disabled = visuals }
    override fun getDisabledVisuals(): StyledVisualSpec? = disabled
    override fun setOnClick(listener: (() -> Unit)?) { clickCb = listener }
}

private class W6FTButtonNative(prefix: String) : W6FTBaseNative(prefix), ButtonNativeImpl<Any> {
    private var txt = ""
    private var icon: String? = null
    var clickCb: (() -> Unit)? = null
    override fun setText(text: String) { txt = text }
    override fun getText(): String = txt
    override fun setIcon(icon: String?) { this.icon = icon }
    override fun getIcon(): String? = icon
    override fun setOnClick(listener: (() -> Unit)?) { clickCb = listener }
}

private class W6FTWindowNative(
    override val supportsMultiWindow: Boolean = true
) : W6FTContainerNative("window"), WindowNativeImpl<Any> {
    override val supportsCustomTitleBar: Boolean = true
    override val supportsEmbeddedMenuBarInTitleBar: Boolean = true
    private var title = "W6FT"
    private var size = Size(1200, 800)
    private var state = WindowState.NORMAL
    private var fs = false
    override fun getTitleCapabilities(): TitleCapabilities = TitleCapabilities(
        isSupported = true,
        isTitleBarRequired = true,
        supportsCustomTitleBar = true,
        supportsCustomComponents = true
    )
    override fun setTitle(title: String) { this.title = title }
    override fun getTitle(): String = title
    override fun setWindowSize(size: Size) { this.size = size }
    override fun getWindowSize(): Size = size
    override fun setWindowState(state: WindowState) { this.state = state }
    override fun getWindowState(): WindowState = state
    override fun setFullscreen(fullscreen: Boolean, cutoutMode: DisplayCutoutMode) { fs = fullscreen }
    override fun isFullscreen(): Boolean = fs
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

private class W6FTDialogWindowNative : W6FTContainerNative("dialog"), DialogWindowNativeImpl<Any> {
    private var title = ""
    private var style = DialogPresentationStyle.MODAL_CENTERED
    private var onClosed: (() -> Unit)? = null
    var frontCalls = 0
    override fun setTitle(title: String) { this.title = title }
    override fun getTitle(): String = title
    override fun setPresentationStyle(style: DialogPresentationStyle) { this.style = style }
    override fun getPresentationStyle(): DialogPresentationStyle = style
    override fun setModal(modal: Boolean) {}
    override fun setFullscreen(fullscreen: Boolean) {}
    override fun showDialog(ownerWindow: WindowNativeImpl<*>?) {}
    override fun closeDialog() { onClosed?.invoke() }
    override fun setOnDialogClosed(listener: (() -> Unit)?) { onClosed = listener }
}

private class W6FTFactory(
    override val supportsMultipleWindows: Boolean = true
) : NativeFactory {
    override val backendTarget: BackendTarget = BackendTarget.Swing
    override val supportsDialogWindows: Boolean = true
    private fun unused(): Nothing = throw UnsupportedOperationException("unused")
    override fun createApplication(): ApplicationNativeImpl<*> = unused()
    override fun createWindow(): WindowNativeImpl<*> = W6FTWindowNative(supportsMultipleWindows)
    override fun createDialogWindow(): DialogWindowNativeImpl<*> = W6FTDialogWindowNative()
    override fun createContainer(classPrefix: String): ContainerNativeImpl<*> = W6FTContainerNative(classPrefix)
    override fun createStyledContainer(classPrefix: String, tagName: String): StyledContainerNativeImpl<*> = W6FTStyledContainerNative(classPrefix)
    override fun createStyledComponent(classPrefix: String, tagName: String): StyledComponentNativeImpl<*> = object : W6FTBaseNative(classPrefix), StyledComponentNativeImpl<Any> {
        private var visSpec = StyledVisualSpec()
        private var hv: StyledVisualSpec? = null
        private var fc: StyledVisualSpec? = null
        private var ac: StyledVisualSpec? = null
        private var ds: StyledVisualSpec? = null
        override fun setStyledVisuals(visuals: StyledVisualSpec) { visSpec = visuals }
        override fun getStyledVisuals(): StyledVisualSpec = visSpec
        override fun setHoverVisuals(visuals: StyledVisualSpec?) { hv = visuals }
        override fun getHoverVisuals(): StyledVisualSpec? = hv
        override fun setFocusVisuals(visuals: StyledVisualSpec?) { fc = visuals }
        override fun getFocusVisuals(): StyledVisualSpec? = fc
        override fun setActiveVisuals(visuals: StyledVisualSpec?) { ac = visuals }
        override fun getActiveVisuals(): StyledVisualSpec? = ac
        override fun setDisabledVisuals(visuals: StyledVisualSpec?) { ds = visuals }
        override fun getDisabledVisuals(): StyledVisualSpec? = ds
    }
    override fun createBookContainer(): BookContainerNativeImpl<*> = unused()
    override fun createScrollView(): ScrollViewNativeImpl<*> = object : W6FTContainerNative("scroll"), ScrollViewNativeImpl<Any> {
        override fun scrollToBottom() {}
    }
    override fun createDivider(): DividerNativeImpl<*> = unused()
    override fun createText(tagName: String, classPrefix: String): TextNativeImpl<*> = object : W6FTBaseNative(classPrefix), TextNativeImpl<Any> {
        private var t = ""
        private var ml: Int? = null
        override fun setText(text: String) { t = text }
        override fun getText(): String = t
        override fun setMaxLines(maxLines: Int?) { ml = maxLines }
        override fun getMaxLines(): Int? = ml
    }
    override fun createMarkdownView(): MarkdownViewNativeImpl<*> = unused()
    override fun createImage(): ImageNativeImpl<*> = object : W6FTBaseNative("img"), ImageNativeImpl<Any> {
        private var src: String? = null
        private var ph: String? = null
        private var fit = ObjectFit.CONTAIN
        private var tint = ImageTintMode.NONE
        override fun setSourceUrl(url: String?) { src = url }
        override fun getSourceUrl(): String? = src
        override fun setPlaceholderUrl(url: String?) { ph = url }
        override fun getPlaceholderUrl(): String? = ph
        override fun setAntialiasing(enabled: Boolean) {}
        override fun isAntialiasing(): Boolean = true
        override fun isLoading(): Boolean = false
        override fun setFallbackText(fallback: String?) {}
        override fun setObjectFit(fit: ObjectFit) { this.fit = fit }
        override fun getObjectFit(): ObjectFit = fit
        override fun setTintColor(color: RgbaColor?) {}
        override fun getTintColor(): RgbaColor? = null
        override fun setTintMode(mode: ImageTintMode) { tint = mode }
        override fun getTintMode(): ImageTintMode = tint
        override fun setOnLoad(listener: (() -> Unit)?) {}
        override fun setOnError(listener: (() -> Unit)?) {}
    }
    override fun createTable(): TableNativeImpl<*> = unused()
    override fun createButton(classPrefix: String): ButtonNativeImpl<*> = W6FTButtonNative(classPrefix)
    override fun createStyledButton(classPrefix: String): StyledButtonNativeImpl<*> = W6FTStyledButtonNative(classPrefix)
    override fun createDropdown(): DropdownNativeImpl<*> = unused()
    override fun createTextInput(multiline: Boolean): TextInputNativeImpl<*> = unused()
    override fun createStyledTextInput(multiline: Boolean, classPrefix: String): StyledTextInputNativeImpl<*> = unused()
    override fun createSelect(editable: Boolean): SelectNativeImpl<*> = unused()
    override fun createCheckbox(switchStyle: Boolean, radioStyle: Boolean): CheckboxNativeImpl<*> = unused()
    override fun createRangeSlider(): RangeSliderNativeImpl<*> = unused()
    override fun createTab(closable: Boolean): TabNativeImpl<*> = unused()
    override fun createTabContainer(): TabContainerNativeImpl<*> = unused()
    override fun createNavbar(): NavbarNativeImpl<*> = object : W6FTContainerNative("navbar"), NavbarNativeImpl<Any> {
        private var b = ""
        override fun setBrandTitle(title: String) { b = title }
        override fun getBrandTitle(): String = b
    }
    override fun createBottomNavigationBar(): BottomNavigationBarNativeImpl<*> = unused()
    override fun createProgressBar(): ProgressBarNativeImpl<*> = unused()
    override fun createSpinner(): SpinnerNativeImpl<*> = object : W6FTBaseNative("spinner"), SpinnerNativeImpl<Any> {
        override fun setGrowStyle(grow: Boolean) {}
        override fun setLabel(label: String?) {}
    }
    override fun createPopover(): PopoverNativeImpl<*> = unused()
    override fun createFileBrowserDialog(): FileBrowserDialogNativeImpl = unused()
    override fun createStandardDialogs(): StandardDialogsNativeImpl = unused()
    override fun createLazyList(): LazyListNativeImpl<*> = unused()
    override fun createLazyGrid(): LazyGridNativeImpl<*> = unused()
    override fun createTreeView(): TreeViewNativeImpl<*> = unused()
    override fun createMenuBar(): MenuBarNativeImpl<*> = unused()
    override fun createMenu(): MenuNativeImpl<*> = object : W6FTContainerNative("menu"), MenuNativeImpl<Any> {
        private var lbl = ""
        override fun setLabel(label: String) { lbl = label }
        override fun getLabel(): String = lbl
    }
    override fun createMenuItem(checkable: Boolean, radio: Boolean): MenuItemNativeImpl<*> = object : W6FTBaseNative("menuitem"), MenuItemNativeImpl<Any> {
        private var lbl = ""
        private var icon: String? = null
        private var sc: KeyShortcut? = null
        private var chk = false
        override fun setLabel(label: String) { lbl = label }
        override fun getLabel(): String = lbl
        override fun setIcon(icon: String?) { this.icon = icon }
        override fun getIcon(): String? = icon
        override fun setShortcut(shortcut: KeyShortcut?) { sc = shortcut }
        override fun getShortcut(): KeyShortcut? = sc
        override fun setChecked(checked: Boolean) { chk = checked }
        override fun isChecked(): Boolean = chk
    }
    override fun createContextMenu(): ContextMenuNativeImpl<*> = object : W6FTContainerNative("cm"), ContextMenuNativeImpl<Any> {
        override fun showAt(anchor: NativeImpl<*>?, x: Int, y: Int) {}
        override fun hide() {}
    }
    override fun createDockWorkspace(): DockWorkspaceNativeImpl<*> = unused()
    override fun createDockArea(): DockAreaNativeImpl<*> = unused()
    override fun createDockGroup(): DockGroupNativeImpl<*> = unused()
    override fun createDockPanel(): DockPanelNativeImpl<*> = unused()
    override fun createDockWindow(): DockWindowNativeImpl<*> = unused()
    override fun createToolPalette(): ToolPaletteNativeImpl<*> = unused()
    override fun createNetworkMonitor(): NetworkMonitorNativeImpl = unused()
    override fun createPermissionManager(): PermissionManagerNativeImpl = unused()
    override fun createSystemTray(): SystemTrayNativeImpl = unused()
}

@JestSuite
val wave6FragmentAndTabbedCoverageSuite: JestSuiteNode = jestSuite("Wave6FragmentAndTabbedCoverageTest") {

    test("FragmentRegistry reified helpers, Fragment timers/chrome, FragmentLaunchCoordinator, and FragmentHostSystem") {
        val prevFactory = GenericUI.activeFactory
        FragmentLaunchCoordinator.resetForTests()
        FragmentRegistry.clear()
        val factory = W6FTFactory(supportsMultipleWindows = true)
        GenericUI.activeFactory = factory

        val win = Window(title = "W6Host")
        try {
            // FragmentRegistry registration & route overwrite + reified convenience
            FragmentRegistry.register(
                fragmentClass = W6HomeFrag::class,
                fragmentId = "W6HomeFrag",
                route = "home",
                label = "Home Label",
                isMainFragment = true
            ) { args ->
                W6HomeFrag().apply { arguments = args }
            }
            FragmentRegistry.register(
                fragmentClass = W6HomeFrag::class,
                fragmentId = "W6HomeFrag",
                route = "home2"
            ) { args ->
                W6HomeFrag().apply { arguments = args }
            }
            FragmentRegistry.registerNoArg<W6DetailFrag>(multipleWindows = true) { W6DetailFrag() }
            FragmentRegistry.registerNoArg<W6DialogFrag>(dialog = true) { W6DialogFrag() }
            FragmentRegistry.registerNoArg<W6SingleWinFrag>(multipleWindows = false) { W6SingleWinFrag() }
            expect(FragmentRegistry.resolveRoute(W6HomeFrag::class)).toBe("home2")

            // FragmentHostSystem routes, fallback push on empty stack, navigateToRoute, popFragment, save/restore state
            val hostRoot = Container()
            val sys = FragmentHostSystem(hostRoot, appTitle = "App")
            sys.attachedWindowProvider = { win }
            sys.hostingWindowProvider = { win }
            sys.registerRoute<W6HomeFrag>("", title = "Root")
            sys.registerRoute<W6DetailFrag>("detail", title = "Detail Page")

            val home = W6HomeFrag()
            sys.pushFragment(home) // empty stack falls back to setRootFragment
            expect(sys.currentFragment).toBe(home)
            expect(sys.resolveTitleForFragment()).toBe("Home")
            expect(sys.resolveWindowTitle()).toBe("App - Home")

            // Fragment timers & cancel
            var timerHits = 0
            val tid = home.setInterval(50) { timerHits++ }
            UiTimerScheduler.advanceTimeBy(60)
            home.clearInterval(tid)
            UiTimerScheduler.advanceTimeBy(60)
            expect(timerHits).toBe(1)

            // navigateToRoute with addToBackStack = false and missing route throwing
            sys.navigateToRoute("detail", FragmentBundle.of("k" to 1), addToBackStack = false)
            expect(sys.currentFragment is W6DetailFrag).toBe(true)

            var missingRouteThrew = false
            try {
                sys.navigateToRoute("does/not/exist")
            } catch (_: IllegalStateException) {
                missingRouteThrew = true
            }
            expect(missingRouteThrew).toBe(true)

            sys.pushFragment(W6HomeFrag(), route = "", args = FragmentBundle.of("savedKey" to "restored-val"))
            expect(sys.popFragment()).toBe(true)

            // Save & restore state
            val saved = FragmentBundle()
            sys.onSaveInstanceState(saved)
            sys.onRestoreInstanceState(saved)

            // Fragment reified startFragment & FragmentLaunchCoordinator dialog reuse + multi-window errors
            win.setContent(hostRoot)
            win.show(factory)

            val launchedDetail = home.startFragment<W6DetailFrag>("x" to 9, addToBackStack = false, targetWindow = win)
            expect(launchedDetail is W6DetailFrag).toBe(true)

            val d1 = FragmentLaunchCoordinator.start(
                sourceWindow = win,
                sourceFragment = null,
                fragmentClass = W6DialogFrag::class,
                launchArgs = FragmentBundle.of("d" to 1),
                openAdditionalWindow = false,
                addToBackStack = true,
                clearTask = false,
                targetWindow = null
            )
            val d2 = FragmentLaunchCoordinator.start(
                sourceWindow = win,
                sourceFragment = null,
                fragment = d1,
                launchArgs = FragmentBundle.of("d" to 2),
                openAdditionalWindow = false,
                addToBackStack = true,
                clearTask = false,
                targetWindow = null
            )
            expect(d2).toBe(d1)
            expect(FragmentLaunchCoordinator.finish(d1)).toBe(true)

            // FragmentMultipleWindowsUnsupportedException when fragment disallows multiple windows
            var fragMultiErr = false
            try {
                FragmentLaunchCoordinator.start(
                    sourceWindow = win,
                    sourceFragment = null,
                    fragmentClass = W6SingleWinFrag::class,
                    launchArgs = null,
                    openAdditionalWindow = true,
                    addToBackStack = true,
                    clearTask = false,
                    targetWindow = null
                )
            } catch (_: FragmentMultipleWindowsUnsupportedException) {
                fragMultiErr = true
            }
            expect(fragMultiErr).toBe(true)

            // MultipleWindowsUnsupportedException when factory disallows multiple windows
            GenericUI.activeFactory = W6FTFactory(supportsMultipleWindows = false)
            val singleFactoryWin = Window(title = "SingleFactoryWin")
            var factMultiErr = false
            try {
                FragmentLaunchCoordinator.start(
                    sourceWindow = singleFactoryWin,
                    sourceFragment = null,
                    fragmentClass = W6DetailFrag::class,
                    launchArgs = null,
                    openAdditionalWindow = true,
                    addToBackStack = true,
                    clearTask = false,
                    targetWindow = null
                )
            } catch (_: MultipleWindowsUnsupportedException) {
                factMultiErr = true
            } finally {
                singleFactoryWin.dispose()
            }
            expect(factMultiErr).toBe(true)

            sys.dispose()
        } finally {
            try {
                win.dispose()
                FragmentLaunchCoordinator.resetForTests()
                FragmentRegistry.clear()
            } finally {
                GenericUI.activeFactory = prevFactory
            }
        }
    }

    test("TabbedFragment Chromium & Mobile pill modes, hover/press/close callbacks, icon variants, and theme reload") {
        val prevFactory = GenericUI.activeFactory
        val factory = W6FTFactory()
        GenericUI.activeFactory = factory

        val win = Window(title = "TabbedHost")
        val tabbed = TabbedFragment(
            config = TabbedFragmentConfig(
                chromeStyle = TabbedChromeStyle.CHROMIUM,
                showTabSearchButton = true,
                connectActiveTabToNavbar = true,
                allowCloseLastTab = true
            )
        )
        try {
            var openedCount = 0
            var closedCount = 0
            var overviewStates = mutableListOf<Boolean>()
            tabbed.onTabOpened = { openedCount++ }
            tabbed.onTabClosed = { closedCount++ }
            tabbed.onMobileOverviewStateChanged = { overviewStates.add(it) }
            tabbed.onNewTabRequested = {
                TabItemSpec(
                    tabId = "tab-new-${tabbed.tabCount + 1}",
                    title = "New Tab",
                    iconName = "★",
                    badgeText = "1",
                    fragmentFactory = { W6TabChildFrag("New Tab") }
                )
            }

            tabbed.openTab(
                TabItemSpec(
                    tabId = "t1",
                    title = "First",
                    iconUrl = "data:image/svg+xml,<svg/>",
                    fragmentFactory = { W6TabChildFrag("First") }
                ),
                selectImmediately = true
            )
            tabbed.openTab(
                TabItemSpec(
                    tabId = "t2",
                    title = "Second",
                    iconImage = Image(src = "res://missing.png"),
                    fragmentFactory = { W6TabChildFrag("Second") }
                ),
                selectImmediately = false
            )
            val navBar = FlexBox()
            tabbed.setTabNavbar(navBar)

            win.setFragment(tabbed)
            win.show(factory)

            expect(openedCount).toBe(2)

            // Trigger Chromium tab hover, enter, leave, press, release, and close button on native stubs
            fun walkInvoke(comp: com.nexustools.genericui.core.AbstractComponent) {
                val impl = comp.nativeImpl
                if (impl is W6FTStyledContainerNative) {
                    impl.onPointerEnterCb?.invoke(PointerEvent(1f, 1f))
                    impl.onPointerDownCb?.invoke(PointerEvent(1f, 1f))
                    impl.onPointerUpCb?.invoke(PointerEvent(1f, 1f))
                    impl.onPointerLeaveCb?.invoke(PointerEvent(1f, 1f))
                    impl.onClickCb?.invoke()
                } else if (impl is W6FTStyledButtonNative) {
                    impl.clickCb?.invoke()
                }
                if (comp is com.nexustools.genericui.core.AbstractContainer) {
                    for (c in comp.children.toList()) {
                        walkInvoke(c)
                    }
                }
            }
            walkInvoke(tabbed.desktopTabStripContainer)

            // requestNewTab & updateTabIcon
            expect(tabbed.requestNewTab()).toBeNotNull()
            tabbed.updateTabIcon("t1", iconUrl = null, iconRes = null, iconImage = null)

            // Theme change on strip & navbar slot
            tabbed.desktopTabStripContainer.onThemeChanged()
            tabbed.tabNavbarSlotContainer.onThemeChanged()

            // Switch to MOBILE_SWITCHER_PILL & toggle overview
            tabbed.chromeModeOverride = TabbedChromeMode.MOBILE_SWITCHER_PILL
            tabbed.onResize(390, 844)
            tabbed.openMobileTabOverview()
            expect(tabbed.isMobileTabOverviewOpen).toBe(true)
            expect(tabbed.onBackPressed()).toBe(true)
            expect(tabbed.isMobileTabOverviewOpen).toBe(false)
            expect(overviewStates).toEqual(listOf(true, false))

            // Close tab & check onTabClosed
            tabbed.chromeModeOverride = TabbedChromeMode.DESKTOP_BROWSER_TABS
            tabbed.onResize(1280, 800)
            if (tabbed.tabCount > 1) {
                val targetId = tabbed.tabs.last().tabId
                expect(tabbed.closeTab(targetId)).toBe(true)
                expect(closedCount >= 1).toBe(true)
            }
        } finally {
            try {
                win.dispose()
            } finally {
                GenericUI.activeFactory = prevFactory
            }
        }
    }
}
