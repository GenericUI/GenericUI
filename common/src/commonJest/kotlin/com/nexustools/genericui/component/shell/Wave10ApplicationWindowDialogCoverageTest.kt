package com.nexustools.genericui.component.shell

import com.nexustools.genericui.component.action.Button
import com.nexustools.genericui.component.dialog.DialogWindow
import com.nexustools.genericui.component.dock.DockHeaderAction
import com.nexustools.genericui.component.dock.DockPanel
import com.nexustools.genericui.component.dock.PanelWindow
import com.nexustools.genericui.component.fragment.Fragment
import com.nexustools.genericui.component.fragment.FragmentBundle
import com.nexustools.genericui.component.fragment.FragmentRegistry
import com.nexustools.genericui.component.layout.Container
import com.nexustools.genericui.component.system.PreferenceChangeListener
import com.nexustools.genericui.component.system.PreferenceStore
import com.nexustools.genericui.component.typography.Label
import com.nexustools.genericui.core.GenericUI
import com.nexustools.genericui.core.NativeFactory
import com.nexustools.genericui.core.NativeImpl
import com.nexustools.genericui.core.UiTimerScheduler
import com.nexustools.genericui.enums.dialog.DialogPresentationStyle
import com.nexustools.genericui.enums.system.BackendTarget
import com.nexustools.genericui.enums.ui.Orientation
import com.nexustools.genericui.enums.ui.ThemeMode
import com.nexustools.genericui.enums.window.DisplayCutoutMode
import com.nexustools.genericui.enums.window.WindowState
import com.nexustools.genericui.event.KeyEvent
import com.nexustools.genericui.event.KeyShortcut
import com.nexustools.genericui.event.PointerEvent
import com.nexustools.genericui.event.WheelEvent
import com.nexustools.genericui.geometry.Point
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
import com.nexustools.genericui.nativeimpl.system.PreferenceStoreNativeImpl
import com.nexustools.genericui.nativeimpl.system.SystemTrayNativeImpl
import com.nexustools.genericui.nativeimpl.tabs.TabContainerNativeImpl
import com.nexustools.genericui.nativeimpl.tabs.TabNativeImpl
import com.nexustools.genericui.nativeimpl.typography.MarkdownViewNativeImpl
import com.nexustools.genericui.nativeimpl.typography.TextNativeImpl
import com.nexustools.genericui.res.Resources
import com.nexustools.genericui.style.css.ComputedStyle
import com.nexustools.genericui.style.css.CssStyleSheet
import com.nexustools.genericui.style.css.PrecompiledStyleSheet
import com.nexustools.genericui.style.theme.SystemThemeDetector
import com.nexustools.genericui.style.theme.ThemeConfig
import com.nexustools.genericui.window.MainWindowSavedState
import com.nexustools.genericui.window.TitleBar
import com.nexustools.genericui.window.TitleCapabilities
import com.nexustools.genericui.window.WindowConfiguration
import com.nexustools.knode.codecs.BinaryValue
import com.nexustools.knode.jest.dsl.JestSuite
import com.nexustools.knode.jest.dsl.JestSuiteNode
import com.nexustools.knode.jest.dsl.jestSuite

private open class W10ShellBaseNative(override val componentClassPrefix: String) : NativeImpl<Any> {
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
    override fun getBounds(): Rect = Rect(0, 0, 1024, 768)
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

private open class W10ShellContainerNative(prefix: String) : W10ShellBaseNative(prefix), ContainerNativeImpl<Any> {
    override fun addChildNative(childImpl: NativeImpl<*>, index: Int) {}
    override fun removeChildNative(childImpl: NativeImpl<*>) {}
    override fun clearChildrenNative() {}
}

private class W10ShellWindowNative : W10ShellContainerNative("window"), WindowNativeImpl<Any> {
    override val supportsCustomTitleBar: Boolean = true
    override val supportsEmbeddedMenuBarInTitleBar: Boolean = true
    override val supportsMultiWindow: Boolean = true
    private var title = "W10Win"
    private var size = Size(1000, 700)
    private var pos = Point(100f, 100f)
    private var hasPos = false
    private var minSize: Size? = null
    private var aspect: Double? = null
    private var state = WindowState.NORMAL
    var fs = false
    var fsEl: NativeImpl<*>? = null
    var resizeCb: ((WindowConfiguration) -> Unit)? = null
    var focusCb: ((Boolean) -> Unit)? = null
    var bringFrontCount = 0
    override fun getTitleCapabilities(): TitleCapabilities = TitleCapabilities(
        isSupported = true, isTitleBarRequired = true, supportsCustomTitleBar = true, supportsCustomComponents = true
    )
    override fun setTitle(title: String) { this.title = title }
    override fun getTitle(): String = title
    override fun setWindowSize(size: Size) { this.size = size }
    override fun getWindowSize(): Size = size
    override fun setWindowPosition(x: Int, y: Int) { pos = Point(x.toFloat(), y.toFloat()); hasPos = true }
    override fun getWindowPosition(): Point = pos
    override fun hasExplicitWindowPosition(): Boolean = hasPos
    override fun setMinWindowSize(minSize: Size?) { this.minSize = minSize }
    override fun getMinWindowSize(): Size? = minSize
    override fun setAspectRatio(aspectRatio: Double?) { aspect = aspectRatio }
    override fun getAspectRatio(): Double? = aspect
    override fun setWindowState(state: WindowState) { this.state = state }
    override fun getWindowState(): WindowState = state
    override fun setFullscreen(fullscreen: Boolean, cutoutMode: DisplayCutoutMode) { fs = fullscreen }
    override fun isFullscreen(): Boolean = fs
    override fun setFullscreenElement(elementImpl: NativeImpl<*>?, cutoutMode: DisplayCutoutMode) {
        fsEl = elementImpl
        fs = elementImpl != null
    }
    override fun getFullscreenElement(): NativeImpl<*>? = fsEl
    override fun applyTitleBarInstructions(titleBar: TitleBar?) {}
    override fun setMenuBarNative(menuBarImpl: MenuBarNativeImpl<*>?) {}
    override fun setNavBarNative(navBarImpl: NativeImpl<*>?) {}
    override fun setBottomNavigationBarNative(bottomNavImpl: NativeImpl<*>?) {}
    override fun showWindow() {}
    override fun closeWindow() {}
    override fun bringToFront() { bringFrontCount++ }
    override fun setOnWindowResize(listener: ((WindowConfiguration) -> Unit)?) { resizeCb = listener }
    override fun setOnWindowFocusChanged(listener: ((Boolean) -> Unit)?) { focusCb = listener }
    override fun setOnWindowCloseRequested(listener: (() -> Boolean)?) {}
}

private class W10ShellDialogNative : W10ShellContainerNative("dialog"), DialogWindowNativeImpl<Any> {
    private var title = ""
    private var style = DialogPresentationStyle.MODAL_CENTERED
    private var onClosed: (() -> Unit)? = null
    var lastDismissOnBackdrop = true
    var lastClosable = true
    var lastFs = false
    override fun setTitle(title: String) { this.title = title }
    override fun getTitle(): String = title
    override fun setPresentationStyle(style: DialogPresentationStyle) { this.style = style }
    override fun getPresentationStyle(): DialogPresentationStyle = style
    override fun setModal(modal: Boolean) {}
    override fun setClosable(closable: Boolean) { lastClosable = closable }
    override fun setDismissOnBackdropClick(dismiss: Boolean) { lastDismissOnBackdrop = dismiss }
    override fun setFullscreen(fullscreen: Boolean) { lastFs = fullscreen }
    override fun showDialog(ownerWindow: WindowNativeImpl<*>?) {}
    override fun closeDialog() { onClosed?.invoke() }
    override fun setOnDialogClosed(listener: (() -> Unit)?) { onClosed = listener }
}

private class W10ShellAppNative : ApplicationNativeImpl<Any> {
    override val nativeApplication: Any = "w10-app"
    override var isDisposed: Boolean = false
    private var mode = ThemeMode.AUTO
    var addedSheets = mutableListOf<PrecompiledStyleSheet>()
    var removedSheets = mutableListOf<PrecompiledStyleSheet>()
    override fun dispose() { isDisposed = true }
    override fun setThemeMode(mode: ThemeMode) { this.mode = mode }
    override fun getThemeMode(): ThemeMode = mode
    override fun addStyleSheet(styleSheet: PrecompiledStyleSheet) { addedSheets.add(styleSheet) }
    override fun removeStyleSheet(styleSheet: PrecompiledStyleSheet) { removedSheets.add(styleSheet) }
    override fun runEventLoop(onStarted: () -> Unit) { onStarted() }
    override fun exitApplication(exitCode: Int) {}
}

private class W10ShellPrefStoreNative(override val appName: String) : PreferenceStoreNativeImpl {
    override val storageLocationDescription: String = "mem://$appName"
    override val usesNativeChangeListener: Boolean = false
    override var isDisposed: Boolean = false
    private val map = linkedMapOf<String, BinaryValue>()
    override fun dispose() { isDisposed = true }
    override fun writeValue(key: String, value: BinaryValue) { map[key] = value }
    override fun readValue(key: String): BinaryValue? = map[key]
    override fun contains(key: String): Boolean = key in map
    override fun keys(): Set<String> = map.keys.toSet()
    override fun remove(key: String) { map.remove(key) }
    override fun clear() { map.clear() }
    override fun flush(): Boolean = true
    override fun addChangeListener(listener: PreferenceChangeListener) {}
    override fun removeChangeListener(listener: PreferenceChangeListener) {}
}

private class W10ShellFactory(
    val prefStore: W10ShellPrefStoreNative = W10ShellPrefStoreNative("w10app")
) : NativeFactory {
    override val backendTarget: BackendTarget = BackendTarget.Swing
    override val supportsMultipleWindows: Boolean = true
    override val supportsDialogWindows: Boolean = true
    override val supportsSystemApplicationMenu: Boolean = true
    override val supportsWindowStatePersistence: Boolean = true
    var lastAppNative: W10ShellAppNative? = null
    val createdWindows = mutableListOf<W10ShellWindowNative>()
    override fun getPrimaryMonitorBounds(): Rect = Rect(0, 0, 1200, 900)
    private fun unused(): Nothing = throw UnsupportedOperationException("unused")
    override fun createApplication(): ApplicationNativeImpl<*> = W10ShellAppNative().also { lastAppNative = it }
    override fun createWindow(): WindowNativeImpl<*> = W10ShellWindowNative().also { createdWindows.add(it) }
    override fun createDialogWindow(): DialogWindowNativeImpl<*> = W10ShellDialogNative()
    override fun createPreferenceStore(appName: String): PreferenceStoreNativeImpl = prefStore
    override fun createContainer(classPrefix: String): ContainerNativeImpl<*> = W10ShellContainerNative(classPrefix)
    override fun createStyledContainer(classPrefix: String, tagName: String): StyledContainerNativeImpl<*> = unused()
    override fun createBookContainer(): BookContainerNativeImpl<*> = unused()
    override fun createScrollView(): ScrollViewNativeImpl<*> = unused()
    override fun createDivider(): DividerNativeImpl<*> = unused()
    override fun createText(tagName: String, classPrefix: String): TextNativeImpl<*> = object : W10ShellBaseNative(classPrefix), TextNativeImpl<Any> {
        private var txt = ""
        override fun setText(text: String) { txt = text }
        override fun getText(): String = txt
        override fun setMaxLines(maxLines: Int?) {}
        override fun getMaxLines(): Int? = null
    }
    override fun createMarkdownView(): MarkdownViewNativeImpl<*> = unused()
    override fun createImage(): ImageNativeImpl<*> = unused()
    override fun createTable(): TableNativeImpl<*> = unused()
    override fun createButton(classPrefix: String): ButtonNativeImpl<*> = object : W10ShellBaseNative(classPrefix), ButtonNativeImpl<Any> {
        private var txt = ""
        override fun setText(text: String) { txt = text }
        override fun getText(): String = txt
        override fun setIcon(icon: String?) {}
        override fun getIcon(): String? = null
    }
    override fun createStyledButton(classPrefix: String): StyledButtonNativeImpl<*> = unused()
    override fun createDropdown(): DropdownNativeImpl<*> = unused()
    override fun createTextInput(multiline: Boolean): TextInputNativeImpl<*> = unused()
    override fun createStyledTextInput(multiline: Boolean, classPrefix: String): StyledTextInputNativeImpl<*> = unused()
    override fun createSelect(editable: Boolean): SelectNativeImpl<*> = unused()
    override fun createCheckbox(switchStyle: Boolean, radioStyle: Boolean): CheckboxNativeImpl<*> = unused()
    override fun createRangeSlider(): RangeSliderNativeImpl<*> = unused()
    override fun createTab(closable: Boolean): TabNativeImpl<*> = unused()
    override fun createTabContainer(): TabContainerNativeImpl<*> = unused()
    override fun createNavbar(): NavbarNativeImpl<*> = unused()
    override fun createBottomNavigationBar(): BottomNavigationBarNativeImpl<*> = unused()
    override fun createProgressBar(): ProgressBarNativeImpl<*> = unused()
    override fun createSpinner(): SpinnerNativeImpl<*> = unused()
    override fun createPopover(): PopoverNativeImpl<*> = unused()
    override fun createFileBrowserDialog(): FileBrowserDialogNativeImpl = unused()
    override fun createStandardDialogs(): StandardDialogsNativeImpl = unused()
    override fun createLazyList(): LazyListNativeImpl<*> = unused()
    override fun createLazyGrid(): LazyGridNativeImpl<*> = unused()
    override fun createTreeView(): TreeViewNativeImpl<*> = unused()
    override fun createMenuBar(): MenuBarNativeImpl<*> = object : W10ShellContainerNative("menubar"), MenuBarNativeImpl<Any> {}
    override fun createMenu(): MenuNativeImpl<*> = object : W10ShellContainerNative("menu"), MenuNativeImpl<Any> {
        private var lbl = ""
        private var ico: String? = null
        override fun setLabel(label: String) { lbl = label }
        override fun getLabel(): String = lbl
        override fun setIcon(icon: String?) { ico = icon }
        override fun getIcon(): String? = ico
    }
    override fun createMenuItem(checkable: Boolean, radio: Boolean): MenuItemNativeImpl<*> = object : W10ShellBaseNative("menuitem"), MenuItemNativeImpl<Any> {
        private var lbl = ""
        private var ico: String? = null
        private var sc: KeyShortcut? = null
        private var chk = false
        override fun setLabel(label: String) { lbl = label }
        override fun getLabel(): String = lbl
        override fun setIcon(icon: String?) { ico = icon }
        override fun getIcon(): String? = ico
        override fun setShortcut(shortcut: KeyShortcut?) { sc = shortcut }
        override fun getShortcut(): KeyShortcut? = sc
        override fun setChecked(checked: Boolean) { chk = checked }
        override fun isChecked(): Boolean = chk
    }
    override fun createContextMenu(): ContextMenuNativeImpl<*> = unused()
    override fun createDockWorkspace(): DockWorkspaceNativeImpl<*> = unused()
    override fun createDockArea(): DockAreaNativeImpl<*> = unused()
    override fun createDockGroup(): DockGroupNativeImpl<*> = unused()
    override fun createDockPanel(): DockPanelNativeImpl<*> = object : W10ShellContainerNative("dp"), DockPanelNativeImpl<Any> {
        private var t = ""
        private var c = false
        private var f = false
        private var acts: List<DockHeaderAction> = emptyList()
        private var tb: TitleBar? = null
        override fun setTitle(title: String) { t = title }
        override fun getTitle(): String = t
        override fun setIcon(icon: String?) {}
        override fun setCollapsed(collapsed: Boolean) { c = collapsed }
        override fun isCollapsed(): Boolean = c
        override fun setOnCollapsedChanged(listener: ((Boolean) -> Unit)?) {}
        override fun setFloating(floating: Boolean) { f = floating }
        override fun isFloating(): Boolean = f
        override fun setHeaderActions(actions: List<DockHeaderAction>) { acts = actions }
        override fun getHeaderActions(): List<DockHeaderAction> = acts
        override fun applyTitleBarInstructions(titleBar: TitleBar?) { tb = titleBar }
        override fun getTitleBarInstructions(): TitleBar? = tb
    }
    override fun createDockWindow(): DockWindowNativeImpl<*> = object : W10ShellContainerNative("dockwin"), DockWindowNativeImpl<Any> {
        override fun setTitle(title: String) {}
        override fun setWindowBounds(bounds: Rect) {}
        override fun showDockWindow() {}
        override fun hideDockWindow() {}
        override fun setOnDockWindowCloseRequested(listener: (() -> Unit)?) {}
    }
    override fun createToolPalette(): ToolPaletteNativeImpl<*> = unused()
    override fun createNetworkMonitor(): NetworkMonitorNativeImpl = object : NetworkMonitorNativeImpl {
        override var isDisposed: Boolean = false
        override fun dispose() { isDisposed = true }
        override fun isOnline(): Boolean = true
        override fun setOnConnectivityChanged(listener: ((Boolean) -> Unit)?) {}
    }
    override fun createPermissionManager(): PermissionManagerNativeImpl = unused()
    override fun createSystemTray(): SystemTrayNativeImpl = unused()
}

private class W10ShellFrag : Fragment() {
    init { pageTitle = "W10ShellFrag" }
}

private class W10CustomPrefObj(val label: String)

private class W10ShellSheet(
    override val name: String,
    override val sourcePath: String,
    override val cssResourcePath: String,
    override val styleSheet: CssStyleSheet,
    override val rawCss: String = ""
) : PrecompiledStyleSheet

@JestSuite
val wave10ApplicationWindowDialogCoverageSuite: JestSuiteNode = jestSuite("Wave10ApplicationWindowDialogCoverageTest") {

    test("Application Fragment content, mainFragmentFactory, built-in stylesheets, and window state edge cases") {
        val prevFactory = GenericUI.activeFactory
        val prevApp = Application.current
        val prevOverrideTheme = SystemThemeDetector.overrideDetectedTheme
        try {
            val factory = W10ShellFactory()
            GenericUI.initialize(factory, "W10App")
            FragmentRegistry.registerNoArg(W10ShellFrag::class) { W10ShellFrag() }

            val initialFrag = W10ShellFrag()
            val app = Application(initialContent = initialFrag, title = "GenericUI Application")
            expect(initialFrag.application === app).toBe(true)

            val contentFrag = W10ShellFrag()
            app.setContent(contentFrag)
            expect(contentFrag.application === app).toBe(true)

            expect(app.canOpenAdditionalWindow<W10ShellFrag>()).toBe(false)
            val sf1 = app.startFragment<W10ShellFrag>()
            expect(sf1.application).toBeNotNull()
            val sf2 = app.startFragment<W10ShellFrag>("k" to "v")
            expect(sf2.arguments?.getString("k")).toEqual("v")

            // Built-in stylesheet matching & removal
            val customBoot = W10ShellSheet(
                name = "bootstrap",
                sourcePath = Resources.BOOTSTRAP.relativePath,
                cssResourcePath = Resources.BOOTSTRAP.relativePath,
                styleSheet = CssStyleSheet.parse(".btn { color: #111111; }")
            )
            app.addStyleSheet(customBoot)
            app.addStyleSheet(customBoot)
            expect(app.removeStyleSheet(customBoot)).toBe(true)

            // Saved window state with offscreen coords & fullscreen = true
            factory.prefStore.writeValue(
                MainWindowSavedState.PREF_KEY,
                MainWindowSavedState(width = 600, height = 400, x = -9000, y = -9000, fullscreen = true, windowState = WindowState.MAXIMIZED).toBinaryValue()
            )
            app.mainFragmentFactory = { W10ShellFrag() }
            app.run(factory)
            expect(app.mainWindow.isFullscreen()).toBe(true)

            // Debounced persistent window state write via UiTimerScheduler
            app.mainWindow.setFullscreen(false)
            app.mainWindow.setWindowSize(Size(700, 500))
            UiTimerScheduler.flushAll()

            // Non-fullscreen saved state without explicit theme overrides
            val factory2 = W10ShellFactory()
            factory2.prefStore.writeValue(
                MainWindowSavedState.PREF_KEY,
                MainWindowSavedState(width = 640, height = 480, x = 20, y = 20, fullscreen = false, windowState = WindowState.NORMAL).toBinaryValue()
            )
            val app2 = Application(title = "App2")
            app2.mainWindow.setFullscreen(true)
            app2.run(factory2)
            expect(app2.mainWindow.isFullscreen()).toBe(false)
            app2.getPreferenceStore().dispose()
            app2.mainWindow.setWindowSize(Size(650, 490))
            app2.flushPendingMainWindowState()

            // No saved state with explicit fullscreen on mainWindow
            val factory3 = W10ShellFactory()
            GenericUI.activeFactory = factory3
            val app3 = Application(title = "App3")
            app3.mainWindow.setFullscreen(true)
            app3.applyInitialMainWindowStateIfNeeded(factory3)
            expect(app3.mainWindow.isFullscreen()).toBe(true)

            app.exit(0)
            app2.exit(0)
            app3.exit(0)
        } finally {
            FragmentRegistry.unregister(W10ShellFrag::class)
            SystemThemeDetector.overrideDetectedTheme = prevOverrideTheme
            Application.current = prevApp
            GenericUI.activeFactory = prevFactory
        }
    }

    test("Window aspect-ratio fullscreen exit, minWindowSize clamping, focus listeners, and attached windows") {
        val prevFactory = GenericUI.activeFactory
        try {
            val factory = W10ShellFactory()
            GenericUI.initialize(factory, "W10WinApp")
            FragmentRegistry.registerNoArg(W10ShellFrag::class) { W10ShellFrag() }

            val win = Window(title = "W10MainWin", initialSize = Size(800, 600))
            expect(win.canOpenAdditionalWindow<W10ShellFrag>()).toBe(false)
            win.startFragment<W10ShellFrag>()
            win.startFragment<W10ShellFrag>("tab" to 1)

            val focusEvents = mutableListOf<Boolean>()
            val focusListener: (Boolean) -> Unit = { focusEvents.add(it) }
            win.addOnWindowFocusChanged(focusListener)

            val panel = DockPanel(panelId = "p1", title = "Tools")
            val panelWin = PanelWindow(title = "Tools", panel = panel, ownerWindow = win)
            panelWin.show(factory)

            val dlg = DialogWindow("AttachedDlg")
            dlg.open(win)

            win.show(factory)
            val winNative = win.ensureNativeImpl() as W10ShellWindowNative
            winNative.focusCb?.invoke(true)
            expect(focusEvents).toEqual(listOf(true))
            win.removeOnWindowFocusChanged(focusListener)

            win.setAspectRatio(16, 9)
            win.setMinWindowSize(Size(960, 540))
            expect(win.getWindowSize().width >= 960).toBe(true)

            win.setWindowPosition(40, 50)
            win.setWindowState(WindowState.MAXIMIZED)
            win.setStateBeforeFullscreenInternal(WindowState.FULLSCREEN)
            win.setFullscreen(true)
            winNative.resizeCb?.invoke(WindowConfiguration(1200, 900, windowState = WindowState.NORMAL, isFullscreen = false))
            winNative.resizeCb?.invoke(WindowConfiguration(1000, 700, windowState = WindowState.MAXIMIZED, isFullscreen = false))
            win.setAspectRatio(null)

            val fsChild = Container("fs-child")
            win.addChild(fsChild)
            win.requestElementFullscreen(fsChild, DisplayCutoutMode.SHORT_EDGES)
            expect(win.isFullscreen()).toBe(true)
            win.setFullscreen(false)

            dlg.close()
            panelWin.close()
            win.close()
        } finally {
            FragmentRegistry.unregister(W10ShellFrag::class)
            GenericUI.activeFactory = prevFactory
        }
    }

    test("DialogWindow properties, re-parenting owners, stylesheet button bar, and explicitFactory") {
        val prevFactory = GenericUI.activeFactory
        val prevApp = Application.current
        try {
            val factory = W10ShellFactory()
            GenericUI.initialize(factory, "W10DlgApp")
            FragmentRegistry.registerNoArg(W10ShellFrag::class) { W10ShellFrag() }

            val app = Application(title = "DlgHostApp")
            app.addStyleSheet(
                W10ShellSheet("dlg", "dlg.css", "/styles/dlg.css", CssStyleSheet.parse(".modal-footer { padding: 8px; }"))
            )
            app.run(factory)

            val owner1 = Window("Owner1").apply {
                setContent(Container().apply { addChild(Label("Owner1")) })
                show(factory)
            }
            val owner2 = Window("Owner2").apply {
                setContent(Container().apply { addChild(Label("Owner2")) })
                show(factory)
            }

            val dlg = DialogWindow("Prefs", modal = false, presentationStyle = DialogPresentationStyle.MODELESS)
            expect(dlg.canOpenAdditionalWindow<W10ShellFrag>()).toBe(false)
            expect(dlg.isMinimizable).toBe(false)
            expect(dlg.isMaximizable).toBe(false)
            expect(dlg.isToolWindow).toBe(false)
            expect(dlg.isAlwaysOnTop).toBe(false)

            dlg.open(owner1)
            dlg.dismissOnBackdropClick = false
            dlg.isClosable = false
            dlg.isFullscreen = true
            dlg.addLeftButton(Button("Reset"))
            dlg.startFragment<W10ShellFrag>()
            dlg.startFragment<W10ShellFrag>("page" to "general")
            dlg.open(owner2)
            expect(dlg.ownerWindow === owner2).toBe(true)
            dlg.close()
            owner1.close()
            owner2.close()
            app.exit(0)

            // open(null) when GenericUI.activeFactory == null uses explicitFactory
            val standalone = DialogWindow("Standalone")
            GenericUI.activeFactory = factory
            standalone.show(factory)
            GenericUI.activeFactory = null
            standalone.open(null)
            standalone.close()
        } finally {
            FragmentRegistry.unregister(W10ShellFrag::class)
            Application.current = prevApp
            GenericUI.activeFactory = prevFactory
        }
    }

    test("SplitPane and PreferenceStore cover layout properties, edit blocks, and object factories") {
        val sp = SplitPane(Orientation.HORIZONTAL, 0.4f)
        expect(sp.orientation).toEqual(Orientation.HORIZONTAL)
        sp.orientation = Orientation.VERTICAL
        sp.dividerPosition = 0.6f
        var divMoved = -1f
        sp.onDividerPositionChanged = { divMoved = it }
        sp.onDividerPositionChanged?.invoke(0.65f)
        expect(divMoved).toBe(0.65f)
        expect(sp.firstPaneHost).toBeNotNull()
        expect(sp.dividerBar).toBeNotNull()
        expect(sp.secondPaneHost).toBeNotNull()

        val l1 = Label("One")
        val l2 = Label("Two")
        val l3 = Label("Three")
        sp.addChild(l1)
        sp.addChild(l2)
        sp.addChild(l3)
        expect(sp.firstPane === l1).toBe(true)
        expect(sp.secondPane === l2).toBe(true)
        sp.clearChildren()
        expect(sp.firstPane).toBeNull()
        sp.setFirstPane(l1).setSecondPane(l2)
        expect(sp.secondPane === l2).toBe(true)
        sp.setPanes(l2, l1)
        expect(sp.firstPane === l2).toBe(true)

        val store = PreferenceStore.open("W10PrefApp", null)
        expect(store.storageLocation.isNotEmpty()).toBe(true)
        store.edit {
            put("nullable", "val")
            put("nullable", null as String?)
            putString("s", "hello")
            putString("s_null", null)
            putStringList("items", listOf("a", "b"))
            putInt("not_list", 7)
        }
        expect(store.get<String>("s")).toEqual("hello")
        expect(store.get("missing", String::class, "def")).toEqual("def")
        expect(store.getOrDefault("missing2", "fallback")).toEqual("fallback")
        expect(store.getStringOrDefault("missing3", "d")).toEqual("d")
        expect(store.getStringList("items")).toEqual(listOf("a", "b"))
        expect(store.getStringList("missing_list", listOf("x"))).toEqual(listOf("x"))
        expect(store.getStringList("not_list", listOf("y"))).toEqual(listOf("y"))
        val all = store.getAll()
        expect(all["s"]).toEqual("hello")

        PreferenceStore.registerObjectFactory(W10CustomPrefObj::class) { fields ->
            W10CustomPrefObj(fields["label"]?.asString() ?: "none")
        }
        PreferenceStore.registerObjectFactory<W10CustomPrefObj> { fields ->
            W10CustomPrefObj(fields["label"]?.asString() ?: "reified")
        }
        store.dispose()
    }
}
