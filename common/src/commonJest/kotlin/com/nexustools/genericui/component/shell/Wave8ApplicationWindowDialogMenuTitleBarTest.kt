package com.nexustools.genericui.component.shell

import com.nexustools.genericui.component.dialog.DialogWindow
import com.nexustools.genericui.component.fragment.Fragment
import com.nexustools.genericui.component.fragment.FragmentBundle
import com.nexustools.genericui.component.fragment.FragmentLaunchCoordinator
import com.nexustools.genericui.component.fragment.FragmentRegistry
import com.nexustools.genericui.component.layout.Container
import com.nexustools.genericui.component.system.PreferenceChangeListener
import com.nexustools.genericui.component.typography.Label
import com.nexustools.genericui.core.GenericUI
import com.nexustools.genericui.core.NativeFactory
import com.nexustools.genericui.core.NativeImpl
import com.nexustools.genericui.enums.dialog.DialogPresentationStyle
import com.nexustools.genericui.enums.system.BackendTarget
import com.nexustools.genericui.enums.ui.ThemeMode
import com.nexustools.genericui.enums.window.DisplayCutoutMode
import com.nexustools.genericui.enums.window.TitleBarControlsPlacement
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
import com.nexustools.genericui.resources.ResourceID
import com.nexustools.genericui.resources.ResourceType
import com.nexustools.genericui.style.color.RgbaColor
import com.nexustools.genericui.style.css.ComputedStyle
import com.nexustools.genericui.style.css.CssStyleSheet
import com.nexustools.genericui.style.css.PrecompiledStyleSheet
import com.nexustools.genericui.style.css.StyledVisualSpec
import com.nexustools.genericui.style.theme.SystemThemeDetector
import com.nexustools.genericui.style.theme.ThemeColorSet
import com.nexustools.genericui.style.theme.ThemeConfig
import com.nexustools.genericui.window.MainWindowSavedState
import com.nexustools.genericui.window.TitleBar
import com.nexustools.genericui.window.TitleCapabilities
import com.nexustools.genericui.window.WindowConfiguration
import com.nexustools.knode.codecs.BinaryValue
import com.nexustools.knode.jest.dsl.JestSuite
import com.nexustools.knode.jest.dsl.JestSuiteNode
import com.nexustools.knode.jest.dsl.jestSuite

private class W8MainFrag : Fragment() {
    init { pageTitle = "W8Main" }
}

private class W8SecondFrag : Fragment() {
    init { pageTitle = "W8Second" }
}

private class W8DlgFrag : Fragment() {
    init { pageTitle = "W8Dlg" }
}

private open class W8BaseNative(override val componentClassPrefix: String) : NativeImpl<Any> {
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

private open class W8ContainerNative(prefix: String) : W8BaseNative(prefix), ContainerNativeImpl<Any> {
    override fun addChildNative(childImpl: NativeImpl<*>, index: Int) {}
    override fun removeChildNative(childImpl: NativeImpl<*>) {}
    override fun clearChildrenNative() {}
}

private class W8WindowNative : W8ContainerNative("window"), WindowNativeImpl<Any> {
    override val supportsCustomTitleBar: Boolean = true
    override val supportsEmbeddedMenuBarInTitleBar: Boolean = true
    override val supportsMultiWindow: Boolean = true
    private var title = "W8Win"
    private var size = Size(1000, 700)
    private var pos = Point(100f, 100f)
    private var hasPos = false
    private var minSize: Size? = null
    private var aspect: Double? = null
    private var state = WindowState.NORMAL
    var fs = false
    var icon: String? = null
    var onTop = false
    var appliedTitleBar: TitleBar? = null
    var embeddedMenuBar: MenuBarNativeImpl<*>? = null
    var resizeCb: ((WindowConfiguration) -> Unit)? = null
    var stateCb: ((WindowState) -> Unit)? = null
    var movedCb: ((Int, Int) -> Unit)? = null
    var focusCb: ((Boolean) -> Unit)? = null
    override fun getTitleCapabilities(): TitleCapabilities = TitleCapabilities(
        isSupported = true,
        isTitleBarRequired = true,
        supportsCustomTitleBar = true,
        supportsCustomComponents = true
    )
    override fun setTitle(title: String) { this.title = title }
    override fun getTitle(): String = title
    override fun setWindowIcon(iconPathOrSvg: String?) { icon = iconPathOrSvg }
    override fun setWindowSize(size: Size) { this.size = size }
    override fun getWindowSize(): Size = size
    override fun setWindowPosition(x: Int, y: Int) { pos = Point(x.toFloat(), y.toFloat()); hasPos = true }
    override fun getWindowPosition(): Point = pos
    override fun hasExplicitWindowPosition(): Boolean = hasPos
    override fun setMinWindowSize(minSize: Size?) { this.minSize = minSize }
    override fun getMinWindowSize(): Size? = minSize
    override fun setAlwaysOnTop(alwaysOnTop: Boolean) { onTop = alwaysOnTop }
    override fun isAlwaysOnTop(): Boolean = onTop
    override fun setAspectRatio(aspectRatio: Double?) { aspect = aspectRatio }
    override fun getAspectRatio(): Double? = aspect
    override fun setWindowState(state: WindowState) { this.state = state }
    override fun getWindowState(): WindowState = state
    override fun setFullscreen(fullscreen: Boolean, cutoutMode: DisplayCutoutMode) { fs = fullscreen }
    override fun isFullscreen(): Boolean = fs
    override fun applyTitleBarInstructions(titleBar: TitleBar?) { appliedTitleBar = titleBar }
    override fun setMenuBarNative(menuBarImpl: MenuBarNativeImpl<*>?) { embeddedMenuBar = menuBarImpl }
    override fun setNavBarNative(navBarImpl: NativeImpl<*>?) {}
    override fun setBottomNavigationBarNative(bottomNavImpl: NativeImpl<*>?) {}
    override fun showWindow() {}
    override fun closeWindow() {}
    override fun setOnWindowResize(listener: ((WindowConfiguration) -> Unit)?) { resizeCb = listener }
    override fun setOnWindowStateChanged(listener: ((WindowState) -> Unit)?) { stateCb = listener }
    override fun setOnWindowMoved(listener: ((Int, Int) -> Unit)?) { movedCb = listener }
    override fun setOnWindowFocusChanged(listener: ((Boolean) -> Unit)?) { focusCb = listener }
    override fun setOnWindowCloseRequested(listener: (() -> Boolean)?) {}
}

private class W8DialogNative : W8ContainerNative("dialog"), DialogWindowNativeImpl<Any> {
    private var title = ""
    private var style = DialogPresentationStyle.MODAL_CENTERED
    private var onClosed: (() -> Unit)? = null
    var frontCount = 0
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

private class W8AppNative : ApplicationNativeImpl<Any> {
    override val nativeApplication: Any = "w8-app"
    override var isDisposed: Boolean = false
    private var mode = ThemeMode.AUTO
    private var color: String? = null
    private var config = ThemeConfig.DEFAULT
    var sysMenuTitle: String? = null
    var sysMenuImpl: MenuNativeImpl<*>? = null
    var offlineCb: ((Boolean) -> Unit)? = null
    override fun dispose() { isDisposed = true }
    override fun setThemeMode(mode: ThemeMode) { this.mode = mode }
    override fun getThemeMode(): ThemeMode = mode
    override fun detectSystemThemeMode(): ThemeMode = ThemeMode.DARK
    override fun setThemeColor(colorHex: String?) { color = colorHex }
    override fun getThemeColor(): String? = color
    override fun setThemeConfig(config: ThemeConfig) { this.config = config }
    override fun getThemeConfig(): ThemeConfig = config
    override fun setOnOfflineChanged(listener: ((Boolean) -> Unit)?) { offlineCb = listener }
    override fun setSystemApplicationMenu(menuImpl: MenuNativeImpl<*>?, appTitle: String?) {
        sysMenuImpl = menuImpl
        sysMenuTitle = appTitle
    }
    override fun runEventLoop(onStarted: () -> Unit) { onStarted() }
    override fun exitApplication(exitCode: Int) {}
}

private class W8PrefStoreNative(override val appName: String) : PreferenceStoreNativeImpl {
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

private class W8ShellFactory(
    val prefStore: W8PrefStoreNative = W8PrefStoreNative("w8app")
) : NativeFactory {
    override val backendTarget: BackendTarget = BackendTarget.Swing
    override val supportsMultipleWindows: Boolean = true
    override val supportsDialogWindows: Boolean = true
    override val supportsSystemApplicationMenu: Boolean = true
    override val supportsWindowStatePersistence: Boolean = true
    var monitorOnline: Boolean = true
    var monitorCb: ((Boolean) -> Unit)? = null
    var lastAppNative: W8AppNative? = null
    override fun getPrimaryMonitorBounds(): Rect = Rect(0, 0, 1920, 1080)
    private fun unused(): Nothing = throw UnsupportedOperationException("unused")
    override fun createApplication(): ApplicationNativeImpl<*> = W8AppNative().also { lastAppNative = it }
    override fun createWindow(): WindowNativeImpl<*> = W8WindowNative()
    override fun createDialogWindow(): DialogWindowNativeImpl<*> = W8DialogNative()
    override fun createPreferenceStore(appName: String): PreferenceStoreNativeImpl = prefStore
    override fun createContainer(classPrefix: String): ContainerNativeImpl<*> = W8ContainerNative(classPrefix)
    override fun createStyledContainer(classPrefix: String, tagName: String): StyledContainerNativeImpl<*> =
        object : W8ContainerNative(classPrefix), StyledContainerNativeImpl<Any> {
            private var spec = StyledVisualSpec()
            override fun setStyledVisuals(visuals: StyledVisualSpec) { spec = visuals }
            override fun getStyledVisuals(): StyledVisualSpec = spec
            override fun setOnPointerEnter(listener: ((PointerEvent) -> Unit)?) {}
            override fun setOnPointerLeave(listener: ((PointerEvent) -> Unit)?) {}
        }
    override fun createStyledComponent(classPrefix: String, tagName: String): StyledComponentNativeImpl<*> =
        object : W8BaseNative(classPrefix), StyledComponentNativeImpl<Any> {
            private var spec = StyledVisualSpec()
            override fun setStyledVisuals(visuals: StyledVisualSpec) { spec = visuals }
            override fun getStyledVisuals(): StyledVisualSpec = spec
            override fun setHoverVisuals(visuals: StyledVisualSpec?) {}
            override fun setFocusVisuals(visuals: StyledVisualSpec?) {}
            override fun setActiveVisuals(visuals: StyledVisualSpec?) {}
            override fun setDisabledVisuals(visuals: StyledVisualSpec?) {}
        }
    override fun createBookContainer(): BookContainerNativeImpl<*> = unused()
    override fun createScrollView(): ScrollViewNativeImpl<*> = object : W8ContainerNative("scroll"), ScrollViewNativeImpl<Any> {
        override fun scrollTo(x: Int, y: Int) {}
        override fun scrollToBottom() {}
    }
    override fun createDivider(): DividerNativeImpl<*> = object : W8BaseNative("divider"), DividerNativeImpl<Any> {}
    override fun createText(tagName: String, classPrefix: String): TextNativeImpl<*> = object : W8BaseNative(classPrefix), TextNativeImpl<Any> {
        private var txt = ""
        override fun setText(text: String) { txt = text }
        override fun getText(): String = txt
        override fun setMaxLines(maxLines: Int?) {}
        override fun getMaxLines(): Int? = null
    }
    override fun createMarkdownView(): MarkdownViewNativeImpl<*> = unused()
    override fun createImage(): ImageNativeImpl<*> = unused()
    override fun createTable(): TableNativeImpl<*> = unused()
    override fun createButton(classPrefix: String): ButtonNativeImpl<*> = object : W8BaseNative(classPrefix), ButtonNativeImpl<Any> {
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
    override fun createMenuBar(): MenuBarNativeImpl<*> = object : W8ContainerNative("menubar"), MenuBarNativeImpl<Any> {}
    override fun createMenu(): MenuNativeImpl<*> = object : W8ContainerNative("menu"), MenuNativeImpl<Any> {
        private var lbl = ""
        private var ico: String? = null
        override fun setLabel(label: String) { lbl = label }
        override fun getLabel(): String = lbl
        override fun setIcon(icon: String?) { ico = icon }
        override fun getIcon(): String? = ico
    }
    override fun createMenuItem(checkable: Boolean, radio: Boolean): MenuItemNativeImpl<*> = object : W8BaseNative("menuitem"), MenuItemNativeImpl<Any> {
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
    override fun createContextMenu(): ContextMenuNativeImpl<*> = object : W8ContainerNative("ctx"), ContextMenuNativeImpl<Any> {
        override fun showAt(anchor: NativeImpl<*>?, x: Int, y: Int) {}
        override fun hide() {}
    }
    override fun createDockWorkspace(): DockWorkspaceNativeImpl<*> = unused()
    override fun createDockArea(): DockAreaNativeImpl<*> = unused()
    override fun createDockGroup(): DockGroupNativeImpl<*> = unused()
    override fun createDockPanel(): DockPanelNativeImpl<*> = unused()
    override fun createDockWindow(): DockWindowNativeImpl<*> = unused()
    override fun createToolPalette(): ToolPaletteNativeImpl<*> = unused()
    override fun createNetworkMonitor(): NetworkMonitorNativeImpl = object : NetworkMonitorNativeImpl {
        override var isDisposed: Boolean = false
        override fun dispose() { isDisposed = true }
        override fun isOnline(): Boolean = monitorOnline
        override fun setOnConnectivityChanged(listener: ((Boolean) -> Unit)?) { monitorCb = listener }
    }
    override fun createPermissionManager(): PermissionManagerNativeImpl = unused()
    override fun createSystemTray(): SystemTrayNativeImpl = unused()
}

private class W8MenuTestApp(title: String) : Application(title = title, initialThemeColor = "#112233") {
    var menuInstalledCount = 0
    override fun onInstallSystemApplicationMenu(menu: SystemApplicationMenu) {
        menuInstalledCount++
        menu.addItem("About", onClick = {})
        menu.addCheckItem("Auto Check", checked = true, onToggled = {})
        menu.addSeparator()
        val sub = Menu("Sub", iconRes = ResourceID(0x7F050010, ResourceType.DRAWABLE, "sub_ico", "icons/sub.png"))
        sub.addItem(Label("Custom Item"))
        menu.addSubmenu(sub)
    }
}

private class W8PrecompiledSheet(
    override val name: String,
    override val sourcePath: String,
    override val cssResourcePath: String,
    override val styleSheet: CssStyleSheet,
    override val rawCss: String = ""
) : PrecompiledStyleSheet

@JestSuite
val wave8ApplicationWindowDialogMenuTitleBarSuite: JestSuiteNode = jestSuite("Wave8ApplicationWindowDialogMenuTitleBarTest") {

    test("Application system menu, network monitor, themes, stylesheets, and window state restoration") {
        val prevFactory = GenericUI.activeFactory
        val prevApp = Application.current
        val prevOverrideTheme = SystemThemeDetector.overrideDetectedTheme
        val prevThemeAppliedHook = SystemThemeDetector.onThemeAppliedHook
        val prevThemeConfigHook = SystemThemeDetector.onThemeConfigChangedHook
        val prevSheetHook = SystemThemeDetector.onStyleSheetChangedHook
        FragmentLaunchCoordinator.resetForTests()
        FragmentRegistry.clear()

        val prefStore = W8PrefStoreNative("w8app")
        // Pre-seed an offscreen saved state so centered fallback triggers on run()
        prefStore.writeValue(
            MainWindowSavedState.PREF_KEY,
            MainWindowSavedState(x = 9000, y = 9000, width = 960, height = 640, fullscreen = false, windowState = WindowState.MAXIMIZED).toBinaryValue()
        )
        val factory = W8ShellFactory(prefStore)
        GenericUI.activeFactory = factory

        var appliedHooks = 0
        var configHooks = 0
        var sheetHooks = 0
        SystemThemeDetector.onThemeAppliedHook = { _, _ -> appliedHooks++ }
        SystemThemeDetector.onThemeConfigChangedHook = { _, _, _ -> configHooks++ }
        SystemThemeDetector.onStyleSheetChangedHook = { _ -> sheetHooks++ }

        val app = W8MenuTestApp("My W8 App").apply { exitWhenNoFragmentsOpen = false }
        try {
            FragmentRegistry.register(W8MainFrag::class, multipleWindows = true) { W8MainFrag() }
            FragmentRegistry.registerNoArg<W8SecondFrag> { W8SecondFrag() }
            app.mainFragmentFactory = { args -> W8MainFrag().apply { arguments = args } }
            app.suppressInitialMainWindowShow = true

            app.run(factory)
            expect(app.menuInstalledCount).toBe(1)
            expect(factory.lastAppNative?.sysMenuImpl).toBeNotNull()
            expect(app.canOpenAdditionalWindow<W8MainFrag>()).toBe(true)
            expect(app.canOpenAdditionalWindow<W8SecondFrag>()).toBe(false)

            // Offline monitor & simulated offline
            var offlineEvents = 0
            val offListener: (Boolean) -> Unit = { offlineEvents++ }
            app.addOfflineListener(offListener)
            app.setOnOfflineChanged { }
            expect(app.isOnline).toBe(true)
            factory.monitorCb?.invoke(false)
            app.setSimulatedOffline(true)
            expect(app.isOffline).toBe(true)
            expect(app.isOnline).toBe(false)
            app.setSimulatedOffline(null)
            app.removeOfflineListener(offListener)
            expect(offlineEvents >= 2).toBe(true)

            // Theme detector AUTO notify + ThemeConfig
            app.setThemeMode(ThemeMode.AUTO)
            SystemThemeDetector.overrideDetectedTheme = ThemeMode.LIGHT
            SystemThemeDetector.notifySystemThemeChanged(ThemeMode.LIGHT)
            app.setThemeColor("#445566")
            app.setThemeConfig(
                ThemeConfig(
                    mode = ThemeMode.DARK,
                    colors = ThemeColorSet(primary = RgbaColor(0x22, 0x66, 0xAA))
                )
            )
            app.applyDescriptorThemeDefaults(ThemeConfig.DEFAULT, ThemeMode.LIGHT, "#001122")
            expect(appliedHooks > 0).toBe(true)
            expect(configHooks > 0).toBe(true)

            // Stylesheet ordering & path/resource operations
            val coreSheet = W8PrecompiledSheet("w8_genericui", "w8/genericui/core.css", "w8/genericui/core.css", CssStyleSheet.parse(".a { color: #111111; }"))
            val extSheet = W8PrecompiledSheet("w8_ext", "w8/ext/plugin.css", "w8/ext/plugin.css", CssStyleSheet.parse(".b { color: #222222; }"))
            val appSheet = W8PrecompiledSheet("w8_style", "w8/styles/style.css", "w8/styles/style.css", CssStyleSheet.parse(".c { color: #333333; }"))
            app.addStyleSheet(coreSheet)
            app.addStyleSheet(extSheet)
            app.addStyleSheet(appSheet)
            app.addStyleSheet("w8/custom/fallback.css")
            expect(app.hasStyleSheet("w8/styles/style.css")).toBe(true)
            expect(app.hasStyleSheet("style.css")).toBe(true)
            expect(app.hasStyleSheet("w8/custom/fallback.css")).toBe(true)
            expect(app.removeStyleSheet("w8/custom/fallback.css")).toBe(true)
            expect(app.removeStyleSheet("missing.css")).toBe(false)
            expect(sheetHooks > 0).toBe(true)

            // Content + Fragment + startFragment + onCreateMainFragment(Array)
            val mountedMain = app.onCreateMainFragment(arrayOf("--env=prod"))
            expect(mountedMain is W8MainFrag).toBe(true)
            expect(app.currentFragment).toBe(mountedMain)

            val launched = app.startFragment<W8SecondFrag>(FragmentBundle.of("k" to "v"), openAdditionalWindow = false)
            expect(launched is W8SecondFrag).toBe(true)
            expect(app.canGoBack).toBe(true)
            expect(app.popFragment()).toBe(true)
            expect(app.canGoForward).toBe(true)
            expect(app.goForward()).toBe(true)

            // TitleBar & MenuBar shortcuts on Application
            val tb = TitleBar(embedMenuBar = true, controlsPlacement = TitleBarControlsPlacement.TRAILING)
            app.setTitleBar(tb)
            expect(app.getTitleBar()).toBe(tb)
            val mb = MenuBar().addMenu(Menu("File"))
            app.setMenuBar(mb)
            expect(app.getMenuBar()).toBe(mb)

            // Fullscreen + defaultMainWindowGeometry fallback path
            app.setDefaultMainWindowGeometry(800, 600, 4000, 4000)
            app.defaultMainWindowFullscreen = true
            prefStore.clear()
            app.applyInitialMainWindowStateIfNeeded(factory)
            expect(app.mainWindow.isFullscreen()).toBe(true)
        } finally {
            app.dispose()
            FragmentLaunchCoordinator.resetForTests()
            FragmentRegistry.clear()
            SystemThemeDetector.overrideDetectedTheme = prevOverrideTheme
            SystemThemeDetector.onThemeAppliedHook = prevThemeAppliedHook
            SystemThemeDetector.onThemeConfigChangedHook = prevThemeConfigHook
            SystemThemeDetector.onStyleSheetChangedHook = prevSheetHook
            Application.current = prevApp
            GenericUI.activeFactory = prevFactory
        }
    }

    test("Window aspect ratio, resize/state callbacks, TitleBar batch/components, Menu, and DialogWindow") {
        val prevFactory = GenericUI.activeFactory
        val prevApp = Application.current
        FragmentLaunchCoordinator.resetForTests()
        FragmentRegistry.clear()

        val factory = W8ShellFactory()
        GenericUI.activeFactory = factory
        val app = Application(title = "WinTestApp").apply { exitWhenNoFragmentsOpen = false }
        val win = app.mainWindow
        val tb = TitleBar(embedMenuBar = true)
        val lead1 = Label("L1")
        val lead2 = Label("L2")
        val ctr1 = Label("C1")
        val trl1 = Label("T1")
        val menuBar = MenuBar()
        val fileMenu = Menu("File", icon = "file.png")
        val subMenu = Menu("Recent")
        val dlg = DialogWindow(title = "D1")
        try {
            FragmentRegistry.register(W8MainFrag::class, multipleWindows = true) { W8MainFrag() }
            FragmentRegistry.registerNoArg<W8DlgFrag>(dialog = true) { W8DlgFrag() }

            // Menu & MenuItem coverage
            var mutated = 0
            fileMenu.onMenuMutated = { mutated++ }
            fileMenu.addItem(MenuItem("Open", icon = "open.png", shortcutText = "Ctrl+O"))
            fileMenu.addItem("Save", icon = "save.png", shortcut = null, onClick = {})
            fileMenu.addItem(Label("Extra"))
            fileMenu.addSubmenu(subMenu)
            fileMenu.setLabel("File Renamed")
            fileMenu.setIcon("file2.png")
            fileMenu.setIconResource(ResourceID(0x7F050011, ResourceType.DRAWABLE, "f_ico", "icons/f.png"))
            fileMenu.isVisible = false
            fileMenu.isVisible = true
            fileMenu.isEnabled = false
            fileMenu.isEnabled = true
            expect(fileMenu.getLabel()).toBe("File Renamed")
            expect(fileMenu.getIcon()).toBe("app/icons/f.png")
            expect(fileMenu.removeChild(subMenu)).toBe(true)
            expect(fileMenu.removeChild(Label("NotAdded"))).toBe(false)
            menuBar.addMenu(fileMenu)

            // TitleBar batching & component operations
            tb.beginBatchUpdate()
            tb.addLeading(lead1)
            tb.addCenter(ctr1)
            tb.addTrailing(trl1)
            tb.endBatchUpdate()
            tb.endBatchUpdate() // depth <= 0 guard
            expect(tb.containsComponent(lead1)).toBe(true)
            expect(tb.containsComponent(ctr1)).toBe(true)
            expect(tb.containsComponent(trl1)).toBe(true)
            expect(tb.removeLeading(lead2)).toBe(false)
            expect(tb.removeCenter(lead2)).toBe(false)
            expect(tb.removeTrailing(lead2)).toBe(false)
            expect(tb.removeComponent(lead2)).toBe(false)
            expect(tb.removeCenter(ctr1)).toBe(true)
            expect(tb.removeTrailing(trl1)).toBe(true)
            expect(tb.removeComponent(lead1)).toBe(true)
            expect(tb.replaceComponents(listOf(lead1), listOf(ctr1), listOf(trl1))).toBe(true)
            expect(tb.replaceComponents(listOf(lead1), listOf(ctr1), listOf(trl1))).toBe(false)
            tb.notifyComponentsUpdated()
            tb.clearComponents()
            tb.clearComponents()

            win.setTitleBar(tb)
            win.setMenuBar(menuBar)
            win.setWindowIcon("app.png")
            win.setAlwaysOnTop(true)
            win.setMinWindowSize(Size(400, 300))
            win.setAspectRatio(16.0 / 9.0)
            win.setWindowPosition(120, 90)
            win.setWindowSize(Size(960, 540))

            var titleChanges = 0
            val titleListener: (String) -> Unit = { titleChanges++ }
            win.addOnWindowTitleChanged(titleListener)
            win.setTitle("Win Renamed")
            win.removeOnWindowTitleChanged(titleListener)
            expect(titleChanges).toBe(1)

            win.show(factory)
            val wNative = win.nativeImpl as W8WindowNative
            // Trigger native resize/fullscreen/state/moved callbacks
            wNative.fs = true
            wNative.resizeCb?.invoke(WindowConfiguration(widthPx = 1920, heightPx = 1080, densityScale = 1f, isFullscreen = true))
            expect(win.isFullscreen()).toBe(true)
            wNative.fs = false
            wNative.resizeCb?.invoke(WindowConfiguration(widthPx = 1000, heightPx = 700, densityScale = 1f, isFullscreen = false))
            expect(win.isFullscreen()).toBe(false)
            wNative.stateCb?.invoke(WindowState.MAXIMIZED)
            wNative.stateCb?.invoke(WindowState.NORMAL)
            wNative.movedCb?.invoke(200, 150)
            wNative.focusCb?.invoke(true)

            expect(win.canOpenAdditionalWindow<W8MainFrag>()).toBe(true)
            val fragFromWin = win.startFragment<W8MainFrag>(launchArgs = FragmentBundle.of("a" to 1))
            expect(fragFromWin is W8MainFrag).toBe(true)
            expect(win.popFragment()).toBe(false)
            expect(win.goForward()).toBe(false)

            // DialogWindow attached to win, stylesheet child addition, bringToFront, reified startFragment
            val holder = Container()
            holder.addChild(dlg)
            dlg.open(null) // resolves Application.current?.mainWindow
            expect(dlg.canOpenAdditionalWindow<W8MainFrag>()).toBe(true)
            val df = dlg.startFragment<W8DlgFrag>(FragmentBundle.of("dlg" to true))
            expect(df is W8DlgFrag).toBe(true)
            dlg.addChild(Label("InsideDialog"))
            dlg.bringToFront()
            dlg.close()
        } finally {
            dlg.dispose()
            app.dispose()
            FragmentLaunchCoordinator.resetForTests()
            FragmentRegistry.clear()
            Application.current = prevApp
            GenericUI.activeFactory = prevFactory
        }
    }
}
