package com.nexustools.genericui.component.fragment

import com.nexustools.genericui.component.dock.DockHeaderAction
import com.nexustools.genericui.component.dock.DockPanel
import com.nexustools.genericui.component.dock.StudioDocument
import com.nexustools.genericui.component.dock.ToolPalette
import com.nexustools.genericui.component.dock.ToolPaletteItem
import com.nexustools.genericui.component.fragment.helper.AspectRatioLayoutFragment
import com.nexustools.genericui.component.fragment.helper.DockWorkspaceFragment
import com.nexustools.genericui.component.fragment.helper.FragmentHistoryBridge
import com.nexustools.genericui.component.fragment.helper.FragmentHostFragment
import com.nexustools.genericui.component.fragment.helper.FragmentHostSystem
import com.nexustools.genericui.component.fragment.helper.FragmentNavigationChromeConfig
import com.nexustools.genericui.component.fragment.helper.TabItemSpec
import com.nexustools.genericui.component.fragment.helper.TabbedChromeMode
import com.nexustools.genericui.component.fragment.helper.TabbedChromeStyle
import com.nexustools.genericui.component.fragment.helper.TabbedFragment
import com.nexustools.genericui.component.fragment.helper.TabbedFragmentConfig
import com.nexustools.genericui.component.layout.Container
import com.nexustools.genericui.component.shell.Application
import com.nexustools.genericui.component.shell.MdiContainer
import com.nexustools.genericui.component.shell.MdiWindow
import com.nexustools.genericui.component.shell.Window
import com.nexustools.genericui.component.system.PreferenceChangeListener
import com.nexustools.genericui.component.typography.Label
import com.nexustools.genericui.core.GenericUI
import com.nexustools.genericui.core.NativeFactory
import com.nexustools.genericui.core.NativeImpl
import com.nexustools.genericui.enums.bootstrap.BootstrapAspectRatio
import com.nexustools.genericui.enums.dialog.DialogPresentationStyle
import com.nexustools.genericui.enums.dock.DockGroupMode
import com.nexustools.genericui.enums.dock.DockPosition
import com.nexustools.genericui.enums.dock.StudioWindowMode
import com.nexustools.genericui.enums.fragment.FragmentState
import com.nexustools.genericui.enums.system.BackendTarget
import com.nexustools.genericui.enums.ui.ObjectFit
import com.nexustools.genericui.enums.ui.ThemeMode
import com.nexustools.genericui.enums.window.DisplayCutoutMode
import com.nexustools.genericui.enums.window.WindowState
import com.nexustools.genericui.event.KeyEvent
import com.nexustools.genericui.event.KeyShortcut
import com.nexustools.genericui.event.PointerEvent
import com.nexustools.genericui.event.WheelEvent
import com.nexustools.genericui.exception.FragmentNotRegisteredException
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
import com.nexustools.genericui.style.color.RgbaColor
import com.nexustools.genericui.style.css.ComputedStyle
import com.nexustools.genericui.style.css.CssStyleSheet
import com.nexustools.genericui.style.css.StyledVisualSpec
import com.nexustools.genericui.style.theme.ThemeConfig
import com.nexustools.genericui.window.TitleBar
import com.nexustools.genericui.window.TitleCapabilities
import com.nexustools.genericui.window.WindowConfiguration
import com.nexustools.genericui.window.WindowPresentationMode
import com.nexustools.knode.codecs.BinaryValue
import com.nexustools.knode.jest.dsl.JestSuite
import com.nexustools.knode.jest.dsl.JestSuiteNode
import com.nexustools.knode.jest.dsl.jestSuite
import kotlin.reflect.KClass

private open class W10FragBaseNative(override val componentClassPrefix: String) : NativeImpl<Any> {
    override val nativeWidget: Any = Any()
    override var isDisposed: Boolean = false
    private var cls = ""
    private var vis = true
    private var en = true
    private var tip: String? = null
    var onClickCb: (() -> Unit)? = null
    var onEnterCb: ((PointerEvent) -> Unit)? = null
    var onLeaveCb: ((PointerEvent) -> Unit)? = null
    var onDownCb: ((PointerEvent) -> Unit)? = null
    var onUpCb: ((PointerEvent) -> Unit)? = null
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
    override fun setOnClick(listener: (() -> Unit)?) { onClickCb = listener }
    override fun setOnDoubleClick(listener: (() -> Unit)?) {}
    override fun setOnContextMenu(listener: ((PointerEvent) -> Unit)?) {}
    override fun setOnPointerDown(listener: ((PointerEvent) -> Unit)?) { onDownCb = listener }
    override fun setOnPointerMove(listener: ((PointerEvent) -> Unit)?) {}
    override fun setOnPointerUp(listener: ((PointerEvent) -> Unit)?) { onUpCb = listener }
    override fun setOnPointerEnter(listener: ((PointerEvent) -> Unit)?) { onEnterCb = listener }
    override fun setOnPointerLeave(listener: ((PointerEvent) -> Unit)?) { onLeaveCb = listener }
    override fun setOnWheel(listener: ((WheelEvent) -> Unit)?) {}
    override fun setOnKeyDown(listener: ((KeyEvent) -> Unit)?) {}
    override fun setOnKeyUp(listener: ((KeyEvent) -> Unit)?) {}
}

private open class W10FragContainerNative(prefix: String) : W10FragBaseNative(prefix), ContainerNativeImpl<Any> {
    override fun addChildNative(childImpl: NativeImpl<*>, index: Int) {}
    override fun removeChildNative(childImpl: NativeImpl<*>) {}
    override fun clearChildrenNative() {}
}

private class W10FragPrefNative(override val appName: String) : PreferenceStoreNativeImpl {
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

private class W10FragFactory(
    private val pref: W10FragPrefNative = W10FragPrefNative("w10frag"),
    override val backendTarget: BackendTarget = BackendTarget.Swing
) : NativeFactory {
    override val supportsMultipleWindows: Boolean = true
    override val supportsDialogWindows: Boolean = true
    private fun unused(): Nothing = throw UnsupportedOperationException("unused")
    override fun createApplication(): ApplicationNativeImpl<*> = object : ApplicationNativeImpl<Any> {
        override val nativeApplication: Any = "app"
        override var isDisposed: Boolean = false
        private var m = ThemeMode.LIGHT
        override fun dispose() { isDisposed = true }
        override fun setThemeMode(mode: ThemeMode) { m = mode }
        override fun getThemeMode(): ThemeMode = m
        override fun detectSystemThemeMode(): ThemeMode = ThemeMode.LIGHT
        override fun runEventLoop(onStarted: () -> Unit) { onStarted() }
        override fun exitApplication(exitCode: Int) {}
    }
    override fun createWindow(): WindowNativeImpl<*> = object : W10FragContainerNative("win"), WindowNativeImpl<Any> {
        override val supportsCustomTitleBar: Boolean = true
        override val supportsEmbeddedMenuBarInTitleBar: Boolean = true
        override val supportsMultiWindow: Boolean = true
        private var t = "Win"
        private var s = Size(1280, 720)
        private var st = WindowState.NORMAL
        private var fs = false
        override fun getTitleCapabilities(): TitleCapabilities = TitleCapabilities(
            isSupported = true, isTitleBarRequired = true, supportsCustomTitleBar = true, supportsCustomComponents = true
        )
        override fun setTitle(title: String) { t = title }
        override fun getTitle(): String = t
        override fun setWindowSize(size: Size) { s = size }
        override fun getWindowSize(): Size = s
        override fun setWindowState(state: WindowState) { st = state }
        override fun getWindowState(): WindowState = st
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
    override fun createDialogWindow(): DialogWindowNativeImpl<*> = object : W10FragContainerNative("dlg"), DialogWindowNativeImpl<Any> {
        private var t = ""
        private var st = DialogPresentationStyle.MODAL_CENTERED
        private var cb: (() -> Unit)? = null
        override fun setTitle(title: String) { t = title }
        override fun getTitle(): String = t
        override fun setPresentationStyle(style: DialogPresentationStyle) { st = style }
        override fun getPresentationStyle(): DialogPresentationStyle = st
        override fun setModal(modal: Boolean) {}
        override fun setFullscreen(fullscreen: Boolean) {}
        override fun showDialog(ownerWindow: WindowNativeImpl<*>?) {}
        override fun closeDialog() { cb?.invoke() }
        override fun setOnDialogClosed(listener: (() -> Unit)?) { cb = listener }
    }
    override fun createPreferenceStore(appName: String): PreferenceStoreNativeImpl = pref
    override fun createContainer(classPrefix: String): ContainerNativeImpl<*> = W10FragContainerNative(classPrefix)
    override fun createStyledContainer(classPrefix: String, tagName: String): StyledContainerNativeImpl<*> =
        object : W10FragContainerNative(classPrefix), StyledContainerNativeImpl<Any> {
            private var s = StyledVisualSpec()
            override fun setStyledVisuals(visuals: StyledVisualSpec) { s = visuals }
            override fun getStyledVisuals(): StyledVisualSpec = s
        }
    override fun createStyledComponent(classPrefix: String, tagName: String): StyledComponentNativeImpl<*> =
        object : W10FragBaseNative(classPrefix), StyledComponentNativeImpl<Any> {
            private var s = StyledVisualSpec()
            override fun setStyledVisuals(visuals: StyledVisualSpec) { s = visuals }
            override fun getStyledVisuals(): StyledVisualSpec = s
            override fun setHoverVisuals(visuals: StyledVisualSpec?) {}
            override fun setFocusVisuals(visuals: StyledVisualSpec?) {}
            override fun setActiveVisuals(visuals: StyledVisualSpec?) {}
            override fun setDisabledVisuals(visuals: StyledVisualSpec?) {}
        }
    override fun createBookContainer(): BookContainerNativeImpl<*> = unused()
    override fun createScrollView(): ScrollViewNativeImpl<*> = object : W10FragContainerNative("scroll"), ScrollViewNativeImpl<Any> {
        override fun scrollTo(x: Int, y: Int) {}
        override fun scrollToBottom() {}
    }
    override fun createDivider(): DividerNativeImpl<*> = object : W10FragBaseNative("divider"), DividerNativeImpl<Any> {}
    override fun createText(tagName: String, classPrefix: String): TextNativeImpl<*> = object : W10FragBaseNative(classPrefix), TextNativeImpl<Any> {
        private var txt = ""
        override fun setText(text: String) { txt = text }
        override fun getText(): String = txt
        override fun setMaxLines(maxLines: Int?) {}
        override fun getMaxLines(): Int? = null
    }
    override fun createMarkdownView(): MarkdownViewNativeImpl<*> = unused()
    override fun createImage(): ImageNativeImpl<*> = object : W10FragBaseNative("img"), ImageNativeImpl<Any> {
        private var src: String? = null
        private var fit = ObjectFit.CONTAIN
        override fun setSourceUrl(url: String?) { src = url }
        override fun getSourceUrl(): String? = src
        override fun setFallbackText(fallback: String?) {}
        override fun setObjectFit(fit: ObjectFit) { this.fit = fit }
        override fun getObjectFit(): ObjectFit = fit
    }
    override fun createTable(): TableNativeImpl<*> = unused()
    override fun createButton(classPrefix: String): ButtonNativeImpl<*> = object : W10FragBaseNative(classPrefix), ButtonNativeImpl<Any> {
        private var t = ""
        override fun setText(text: String) { t = text }
        override fun getText(): String = t
        override fun setIcon(icon: String?) {}
        override fun getIcon(): String? = null
    }
    override fun createStyledButton(classPrefix: String): StyledButtonNativeImpl<*> = object : W10FragBaseNative(classPrefix), StyledButtonNativeImpl<Any> {
        private var t = ""
        private var s = StyledVisualSpec()
        override fun setText(text: String) { t = text }
        override fun getText(): String = t
        override fun setIcon(icon: String?) {}
        override fun getIcon(): String? = null
        override fun setBaseVisuals(visuals: StyledVisualSpec) { s = visuals }
        override fun getBaseVisuals(): StyledVisualSpec = s
        override fun setHoverVisuals(visuals: StyledVisualSpec?) {}
        override fun getHoverVisuals(): StyledVisualSpec? = null
        override fun setFocusVisuals(visuals: StyledVisualSpec?) {}
        override fun getFocusVisuals(): StyledVisualSpec? = null
        override fun setActiveVisuals(visuals: StyledVisualSpec?) {}
        override fun getActiveVisuals(): StyledVisualSpec? = null
        override fun setDisabledVisuals(visuals: StyledVisualSpec?) {}
        override fun getDisabledVisuals(): StyledVisualSpec? = null
    }
    override fun createDropdown(): DropdownNativeImpl<*> = unused()
    override fun createTextInput(multiline: Boolean): TextInputNativeImpl<*> = unused()
    override fun createStyledTextInput(multiline: Boolean, classPrefix: String): StyledTextInputNativeImpl<*> = unused()
    override fun createSelect(editable: Boolean): SelectNativeImpl<*> = unused()
    override fun createCheckbox(switchStyle: Boolean, radioStyle: Boolean): CheckboxNativeImpl<*> = unused()
    override fun createRangeSlider(): RangeSliderNativeImpl<*> = unused()
    override fun createTab(closable: Boolean): TabNativeImpl<*> = object : W10FragContainerNative("tab"), TabNativeImpl<Any> {
        override fun setTabIdNative(id: String) {}
        override fun setTitleNative(title: String) {}
        override fun setIconNative(icon: String?) {}
        override fun setTooltipNative(tooltip: String?) {}
        override fun setClosableNative(closable: Boolean) {}
        override fun setDirtyNative(dirty: Boolean) {}
        override fun setPinnedNative(pinned: Boolean) {}
        override fun setEditableNative(editable: Boolean) {}
        override fun setBadgeNative(badgeText: String?, variantCss: String?) {}
        override fun setSelectedNative(selected: Boolean) {}
        override fun setCustomHeaderComponentNative(customImpl: NativeImpl<*>?) {}
        override fun setOnCloseClicked(listener: (() -> Unit)?) {}
        override fun setOnTitleEdited(listener: ((String) -> Unit)?) {}
    }
    override fun createTabContainer(): TabContainerNativeImpl<*> = object : W10FragContainerNative("tabc"), TabContainerNativeImpl<Any> {
        private var sel = 0
        override fun addTabNative(title: String, contentImpl: NativeImpl<*>, index: Int) {}
        override fun removeTabNative(index: Int) {}
        override fun setTabTitleNative(index: Int, title: String) {}
        override fun setSelectedTabIndex(index: Int, fadeTransition: Boolean) { sel = index }
        override fun getSelectedTabIndex(): Int = sel
        override fun setOnTabSelected(listener: ((Int) -> Unit)?) {}
    }
    override fun createNavbar(): NavbarNativeImpl<*> = object : W10FragContainerNative("nav"), NavbarNativeImpl<Any> {
        private var b = ""
        override fun setBrandTitle(title: String) { b = title }
        override fun getBrandTitle(): String = b
    }
    override fun createBottomNavigationBar(): BottomNavigationBarNativeImpl<*> = unused()
    override fun createProgressBar(): ProgressBarNativeImpl<*> = unused()
    override fun createSpinner(): SpinnerNativeImpl<*> = unused()
    override fun createPopover(): PopoverNativeImpl<*> = unused()
    override fun createFileBrowserDialog(): FileBrowserDialogNativeImpl = unused()
    override fun createStandardDialogs(): StandardDialogsNativeImpl = unused()
    override fun createLazyList(): LazyListNativeImpl<*> = unused()
    override fun createLazyGrid(): LazyGridNativeImpl<*> = unused()
    override fun createTreeView(): TreeViewNativeImpl<*> = unused()
    override fun createMenuBar(): MenuBarNativeImpl<*> = object : W10FragContainerNative("mb"), MenuBarNativeImpl<Any> {}
    override fun createMenu(): MenuNativeImpl<*> = object : W10FragContainerNative("m"), MenuNativeImpl<Any> {
        private var l = ""
        override fun setLabel(label: String) { l = label }
        override fun getLabel(): String = l
        override fun setIcon(icon: String?) {}
        override fun getIcon(): String? = null
    }
    override fun createMenuItem(checkable: Boolean, radio: Boolean): MenuItemNativeImpl<*> = object : W10FragBaseNative("mi"), MenuItemNativeImpl<Any> {
        private var l = ""
        private var c = false
        override fun setLabel(label: String) { l = label }
        override fun getLabel(): String = l
        override fun setIcon(icon: String?) {}
        override fun getIcon(): String? = null
        override fun setShortcut(shortcut: KeyShortcut?) {}
        override fun getShortcut(): KeyShortcut? = null
        override fun setChecked(checked: Boolean) { c = checked }
        override fun isChecked(): Boolean = c
    }
    override fun createContextMenu(): ContextMenuNativeImpl<*> = unused()
    override fun createDockWorkspace(): DockWorkspaceNativeImpl<*> = object : W10FragContainerNative("dw"), DockWorkspaceNativeImpl<Any> {
        override fun setCentralDocumentNative(centralImpl: NativeImpl<*>?) {}
        override fun attachDockAreaNative(position: DockPosition, areaImpl: DockAreaNativeImpl<*>) {}
        override fun setWindowModeNative(modeName: String) {}
    }
    override fun createDockArea(): DockAreaNativeImpl<*> = object : W10FragContainerNative("da"), DockAreaNativeImpl<Any> {
        private var c = false
        override fun setPosition(position: DockPosition) {}
        override fun setCollapsed(collapsed: Boolean) { c = collapsed }
        override fun isCollapsed(): Boolean = c
    }
    override fun createDockGroup(): DockGroupNativeImpl<*> = object : W10FragContainerNative("dg"), DockGroupNativeImpl<Any> {
        private var gm = DockGroupMode.TABS
        private var idx = 0
        override fun setGroupMode(mode: DockGroupMode) { gm = mode }
        override fun getGroupMode(): DockGroupMode = gm
        override fun setActivePanelIndex(index: Int) { idx = index }
        override fun getActivePanelIndex(): Int = idx
    }
    override fun createDockPanel(): DockPanelNativeImpl<*> = object : W10FragContainerNative("dp"), DockPanelNativeImpl<Any> {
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
    override fun createDockWindow(): DockWindowNativeImpl<*> = object : W10FragContainerNative("dwin"), DockWindowNativeImpl<Any> {
        override fun setTitle(title: String) {}
        override fun setWindowBounds(bounds: Rect) {}
        override fun showDockWindow() {}
        override fun hideDockWindow() {}
        override fun setOnDockWindowCloseRequested(listener: (() -> Unit)?) {}
    }
    override fun createToolPalette(): ToolPaletteNativeImpl<*> = object : W10FragContainerNative("tp"), ToolPaletteNativeImpl<Any> {
        override fun setColumns(columns: Int) {}
        override fun setTools(tools: List<ToolPaletteItem>, activeToolId: String?) {}
        override fun setActiveToolId(toolId: String?) {}
        override fun setForegroundColor(color: RgbaColor) {}
        override fun setBackgroundColor(color: RgbaColor) {}
        override fun setOnToolSelected(listener: ((String) -> Unit)?) {}
        override fun setOnColorsSwapped(listener: ((RgbaColor, RgbaColor) -> Unit)?) {}
    }
    override fun createNetworkMonitor(): NetworkMonitorNativeImpl = object : NetworkMonitorNativeImpl {
        override var isDisposed: Boolean = false
        override fun dispose() { isDisposed = true }
        override fun isOnline(): Boolean = true
        override fun setOnConnectivityChanged(listener: ((Boolean) -> Unit)?) {}
    }
    override fun createPermissionManager(): PermissionManagerNativeImpl = unused()
    override fun createSystemTray(): SystemTrayNativeImpl = unused()
}

private class W10RouteOne : Fragment() {
    var restored = false
    init { pageTitle = "RouteOne" }
    override fun onRestoreInstanceState(savedState: FragmentBundle) {
        super.onRestoreInstanceState(savedState)
        restored = true
    }
    override fun onSaveInstanceState(outState: FragmentBundle) {
        super.onSaveInstanceState(outState)
        outState.putBoolean("savedFlag", true)
    }
}

private class W10RouteTwo : Fragment() {
    init { pageTitle = "RouteTwo" }
}

private class W10BlankTitleFrag : Fragment() {
    init { pageTitle = "" }
}

private class W10UnregisteredFrag : Fragment()

@JestSuite
val wave10FragmentsAndHostCoverageSuite: JestSuiteNode = jestSuite("Wave10FragmentsAndHostCoverageTest") {

    test("FragmentRegistry, FragmentBundle, Fragment, and FragmentLaunchCoordinator cover uncovered paths") {
        val prevFactory = GenericUI.activeFactory
        val prevApp = Application.current
        val prevFallback = FragmentRegistry.fallbackInstantiator
        try {
            val factory = W10FragFactory()
            GenericUI.initialize(factory, "W10FragApp")

            FragmentRegistry.registerMetadata(
                W10RouteOne::class,
                FragmentMetadata(fragmentId = "", route = "/one", label = "OneLabel", multipleWindows = true)
            )
            FragmentRegistry.register(W10RouteTwo::class, multipleWindows = true, dialog = false, label = "TwoLabel") { W10RouteTwo() }
            FragmentRegistry.register(W10BlankTitleFrag::class, "blank.id", "blank/route") { W10BlankTitleFrag() }
            FragmentRegistry.registerNoArg(W10BlankTitleFrag::class, multipleWindows = true, label = "BlankLabel") { W10BlankTitleFrag() }
            FragmentRegistry.register<W10RouteOne> { W10RouteOne() }
            FragmentRegistry.register<W10RouteOne>(multipleWindows = true) { W10RouteOne() }
            FragmentRegistry.registerNoArg<W10RouteTwo> { W10RouteTwo() }
            FragmentRegistry.registerNoArg<W10RouteTwo>(multipleWindows = true) { W10RouteTwo() }

            expect(FragmentRegistry.resolveFragmentClass("blank/route") == W10BlankTitleFrag::class).toBe(true)
            expect(FragmentRegistry.resolveFragmentClass("/one") == W10RouteOne::class).toBe(true)
            expect(FragmentRegistry.resolveFragmentClass("missing_route")).toBeNull()

            // fallbackInstantiator path + unregistered throw
            FragmentRegistry.fallbackInstantiator = { cls, _ ->
                if (cls == W10UnregisteredFrag::class) W10UnregisteredFrag() else null
            }
            expect(FragmentRegistry.instantiate(W10UnregisteredFrag::class) is W10UnregisteredFrag).toBe(true)
            FragmentRegistry.fallbackInstantiator = null
            var threwNotReg = false
            try { FragmentRegistry.instantiate(W10UnregisteredFrag::class) } catch (_: FragmentNotRegisteredException) { threwNotReg = true }
            expect(threwNotReg).toBe(true)

            // FragmentBundle error cases & escaping
            val strArrBundle = FragmentBundle.of("arr" to arrayOf("a", "b"), "esc" to "\b\u000C\r\n\t\u0007")
            val json = strArrBundle.toJson()
            val decoded = FragmentBundle.fromJson(json)
            expect(decoded.getStringList("arr")).toEqual(listOf("a", "b"))

            var threwBadList = false
            try { FragmentBundle.of("bad" to listOf(1, 2)).toJson() } catch (_: IllegalArgumentException) { threwBadList = true }
            expect(threwBadList).toBe(true)
            var threwBadArr = false
            try { FragmentBundle.of("bad" to arrayOf(1, 2)).toJson() } catch (_: IllegalArgumentException) { threwBadArr = true }
            expect(threwBadArr).toBe(true)
            var threwBadTag = false
            try { FragmentBundle.fromJson("""{"k":{"t":"bad","v":1}}""") } catch (_: IllegalArgumentException) { threwBadTag = true }
            expect(threwBadTag).toBe(true)
            var threwBadStr = false
            try { FragmentBundle.fromJson("""{"k":{"t":"s","v":1}}""") } catch (_: IllegalArgumentException) { threwBadStr = true }
            expect(threwBadStr).toBe(true)
            var threwBadFloat = false
            try { FragmentBundle.fromJson("""{"k":{"t":"f","v":"nope"}}""") } catch (_: IllegalArgumentException) { threwBadFloat = true }
            expect(threwBadFloat).toBe(true)
            var threwBadDouble = false
            try { FragmentBundle.fromJson("""{"k":{"t":"d","v":"nope"}}""") } catch (_: IllegalArgumentException) { threwBadDouble = true }
            expect(threwBadDouble).toBe(true)
            var threwBadLs = false
            try { FragmentBundle.fromJson("""{"k":{"t":"ls","v":123}}""") } catch (_: IllegalArgumentException) { threwBadLs = true }
            expect(threwBadLs).toBe(true)

            // Fragment reified helpers & lifecycle performStart/performCreate(savedState)
            val app = Application(title = "FragApp").apply { exitWhenNoFragmentsOpen = false }
            app.run(factory)
            val rootFrag = W10RouteOne()
            rootFrag.performStart()
            expect(rootFrag.state).toEqual(FragmentState.STARTED)
            val restoredFrag = W10RouteOne()
            restoredFrag.performCreate(FragmentBundle.of("x" to 1))
            expect(restoredFrag.restored).toBe(true)

            app.setFragment(rootFrag)
            expect(rootFrag.canOpenAdditionalWindow<W10RouteTwo>()).toBe(true)
            val launched1 = rootFrag.startFragment<W10RouteTwo>()
            expect(launched1.state).toEqual(FragmentState.RESUMED)
            val launched2 = launched1.startFragment<W10RouteTwo>("p" to "q")
            expect(launched2.arguments?.getString("p")).toEqual("q")

            // openAdditionalWindow with blank pageTitle uses registry label / window title
            val extraWinFrag = launched2.startFragment<W10BlankTitleFrag>(openAdditionalWindow = true)
            expect(extraWinFrag.attachedWindow).toBeNotNull()
            expect(extraWinFrag.finishFragment()).toBe(true)

            // FragmentLaunchCoordinator platformLauncher hook & MdiWindow finish
            var platformCalls = 0
            FragmentLaunchCoordinator.platformLauncher = FragmentPlatformLauncher { _, _, _, _, _, _ ->
                platformCalls++
                true
            }
            launched2.startFragment<W10RouteTwo>()
            launched2.startFragment(W10RouteTwo())
            expect(platformCalls).toBe(2)
            FragmentLaunchCoordinator.platformLauncher = null

            val mdi = MdiContainer()
            val mdiWin = MdiWindow("MdiFragWin")
            mdi.addWindow(mdiWin)
            val mdiChild = W10RouteTwo()
            val mdiFc = FragmentContainer()
            mdiWin.setContent(mdiFc)
            mdiFc.setFragment(mdiChild)
            expect(mdiChild.finishFragment()).toBe(true)

            var threwNoWin = false
            try {
                FragmentLaunchCoordinator.start(null, null, W10RouteOne::class, null, false, true, false, null)
            } catch (_: IllegalStateException) {
                threwNoWin = true
            }
            expect(threwNoWin).toBe(true)

            FragmentLaunchCoordinator.resetForTests(clearPlatformLauncher = true)
            app.exit(0)
        } finally {
            FragmentLaunchCoordinator.resetForTests(clearPlatformLauncher = true)
            FragmentRegistry.fallbackInstantiator = prevFallback
            FragmentRegistry.unregister(W10RouteOne::class)
            FragmentRegistry.unregister(W10RouteTwo::class)
            FragmentRegistry.unregister(W10BlankTitleFrag::class)
            Application.current = prevApp
            GenericUI.activeFactory = prevFactory
        }
    }

    test("TabbedFragment classic/chromium/mobile modes, pointer events, navbar, and TitleBar batching") {
        val prevFactory = GenericUI.activeFactory
        val prevApp = Application.current
        try {
            val factory = W10FragFactory()
            GenericUI.initialize(factory, "W10TabApp")
            val app = Application(title = "TabApp").apply { exitWhenNoFragmentsOpen = false }
            val tabbed = TabbedFragment(
                config = TabbedFragmentConfig(
                    chromeMode = TabbedChromeMode.AUTO,
                    mobileBreakpointWidthPx = 700,
                    showNewTabButton = true,
                    allowCloseLastTab = false,
                    chromeStyle = TabbedChromeStyle.CHROMIUM,
                    showTabSearchButton = true
                )
            )
            tabbed.onNewTabRequested = { TabItemSpec(tabId = "new_tab", title = "New", fragmentFactory = { W10RouteOne() }) }
            tabbed.openTab(TabItemSpec(tabId = "a", title = "A", subtitle = "SubA", badgeText = "1", iconName = "star", fragmentFactory = { W10RouteOne() }))
            tabbed.openTab(TabItemSpec(tabId = "b", title = "B", fragmentFactory = { W10RouteTwo() }))
            tabbed.setTabNavbar(Label("TabNav"))
            expect(tabbed.currentTabNavbar).toBeNotNull()

            tabbed.navigationChrome.showBackButton = true
            app.setFragment(tabbed)
            app.run(factory)

            // Trigger pointer events on Chromium close button & search button
            val searchNative = tabbed.tabSearchButton.nativeImpl as W10FragBaseNative
            searchNative.onEnterCb?.invoke(PointerEvent(0f, 0f))
            searchNative.onDownCb?.invoke(PointerEvent(0f, 0f))
            searchNative.onUpCb?.invoke(PointerEvent(0f, 0f))
            searchNative.onLeaveCb?.invoke(PointerEvent(0f, 0f))

            // Switch to CLASSIC style & click select/close
            tabbed.chromeStyleOverride = TabbedChromeStyle.CLASSIC
            tabbed.refreshNavigationChrome()
            expect(tabbed.resolvedChromeStyle).toEqual(TabbedChromeStyle.CLASSIC)

            // Switch to MOBILE mode, open overview, click card buttons, onBackPressed
            tabbed.chromeModeOverride = TabbedChromeMode.MOBILE_SWITCHER_PILL
            expect(tabbed.isCompactMode).toBe(true)
            tabbed.openMobileTabOverview()
            expect(tabbed.isMobileTabOverviewOpen).toBe(true)
            expect(tabbed.onBackPressed()).toBe(true)
            expect(tabbed.isMobileTabOverviewOpen).toBe(false)

            tabbed.onStop()
            tabbed.onStart()
            tabbed.onResume()
            app.mainWindow.applyStyleSheet(CssStyleSheet.parse(".gui-tab-strip { padding: 2px; }"))
            app.exit(0)
        } finally {
            Application.current = prevApp
            GenericUI.activeFactory = prevFactory
        }
    }

    test("FragmentHostFragment, FragmentHostSystem, AspectRatioLayoutFragment, and DockWorkspaceFragment") {
        val prevFactory = GenericUI.activeFactory
        val prevApp = Application.current
        FragmentHistoryBridge.resetInMemoryHistoryForTesting()
        try {
            val factory = W10FragFactory()
            GenericUI.initialize(factory, "W10HostApp")
            val app = Application(title = "HostApp").apply { exitWhenNoFragmentsOpen = false }

            val navConfig = FragmentNavigationChromeConfig(
                showBackButton = true,
                showForwardButton = true,
                preferTitleBarNavigation = false,
                showNavbarFallback = true
            ).apply {
                addLeading(Label("L"))
                addCenter(Label("C"))
                addTrailing(Label("T"))
            }
            val hostFrag = FragmentHostFragment(appTitle = "W10Host", navigationChrome = navConfig)
            hostFrag.registerRoute<W10RouteOne>("home", "Home") { W10RouteOne() }
            hostFrag.registerRoute<W10RouteTwo>("detail", "Detail") { W10RouteTwo() }
            hostFrag.registerRoute<W10BlankTitleFrag>("about", "About") { W10BlankTitleFrag() }

            app.setFragment(hostFrag)
            app.run(factory)

            expect(hostFrag.resolveInitialDeepLink("missing")).toBeNull()
            hostFrag.navigateToRoute("home")
            hostFrag.pushFragment(W10RouteTwo(), "detail", FragmentBundle.of("id" to 1))
            hostFrag.pushFragment(W10BlankTitleFrag(), "about", FragmentBundle.of("id" to 2))

            // Simulate browser popstate jumps via FragmentHistoryBridge
            FragmentHistoryBridge.simulatePopState("home", FragmentBundle.of("popped" to true), index = 0)
            FragmentHistoryBridge.simulatePopState("about", FragmentBundle.of("fwd" to true), index = 2)
            FragmentHistoryBridge.simulatePopState("detail", null, index = 1)
            expect(hostFrag.goForward()).toBe(true)
            expect(hostFrag.onBackPressed()).toBe(true)
            hostFrag.onWindowFocusChanged(true)
            hostFrag.onPresentationModeChanged(WindowPresentationMode.FULLSCREEN)
            val saved = FragmentBundle()
            hostFrag.onSaveInstanceState(saved)
            hostFrag.onResize(900, 600)
            hostFrag.onConfigurationChanged(WindowConfiguration(900, 600))
            expect(hostFrag.hostSystem.registeredRoutes.size).toBe(3)
            expect(hostFrag.hostSystem.lastViewportSizePx).toEqual(900 to 600)
            expect(hostFrag.hostSystem.lastWindowConfiguration).toBeNotNull()

            // AspectRatioLayoutFragment
            val arFrag = AspectRatioLayoutFragment(
                ratio = BootstrapAspectRatio.RATIO_16X9,
                customAspectRatio = null,
                id = "ar-1"
            )
            expect(arFrag.layout).toBeNotNull()
            arFrag.ratio = BootstrapAspectRatio.RATIO_4X3
            arFrag.customAspectRatio = 1.5f
            expect(arFrag.effectiveAspectRatio).toBe(1.5f)
            arFrag.addAspectContent(Label("Video"))
            arFrag.removeChild(arFrag.aspectRatioContainer)
            arFrag.onCreate(null)
            expect(arFrag.aspectRatioContainer.parent === arFrag).toBe(true)

            // DockWorkspaceFragment multi-window migration & panel detach/reattach
            val dwf = DockWorkspaceFragment(
                initialMode = StudioWindowMode.SINGLE_WINDOW_MODE,
                initialBackgroundComponent = Container("bg"),
                overlayPanelsOverBackground = true
            )
            dwf.isOverlayMode = false
            dwf.setBackgroundComponent(Container("bg2"), enableOverlay = true)
            val p1 = DockPanel("p1", "Layers")
            dwf.addOverlayPanel(p1, DockPosition.LEFT, xOffsetPx = 10, yOffsetPx = 12)
            dwf.setDocumentMenuBarFactory { com.nexustools.genericui.component.shell.MenuBar() }
            dwf.setDocumentTitleBarFactory { TitleBar(showWindowTitle = true) }
            app.setFragment(dwf)
            dwf.openDocument(StudioDocument("d1", "Doc1", Label("C1")))
            dwf.openDocument(StudioDocument("d2", "Doc2", Label("C2")))
            val pWin = dwf.detachDockPanel(p1)
            dwf.setWindowMode(StudioWindowMode.MULTI_WINDOW_MODE)
            expect(dwf.windowMode).toEqual(StudioWindowMode.MULTI_WINDOW_MODE)
            dwf.reattachDockWindow(pWin, DockPosition.RIGHT)
            dwf.setWindowMode(StudioWindowMode.SINGLE_WINDOW_MODE)
            expect(dwf.windowMode).toEqual(StudioWindowMode.SINGLE_WINDOW_MODE)
            dwf.onResize(500, 600)
            dwf.onConfigurationChanged(WindowConfiguration(500, 600))
            dwf.onBackPressed()

            app.exit(0)
        } finally {
            FragmentHistoryBridge.resetInMemoryHistoryForTesting()
            Application.current = prevApp
            GenericUI.activeFactory = prevFactory
        }
    }
}
