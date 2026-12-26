package com.nexustools.genericui.component.fragment

import com.nexustools.genericui.component.dock.DockHeaderAction
import com.nexustools.genericui.component.dock.DockPanel
import com.nexustools.genericui.component.dock.StudioDocument
import com.nexustools.genericui.component.dock.ToolPalette
import com.nexustools.genericui.component.dock.ToolPaletteItem
import com.nexustools.genericui.component.fragment.helper.CardLayoutFragment
import com.nexustools.genericui.component.fragment.helper.DockWorkspaceFragment
import com.nexustools.genericui.component.fragment.helper.FragmentHostFragment
import com.nexustools.genericui.component.fragment.helper.FragmentNavigationChromeConfig
import com.nexustools.genericui.component.fragment.helper.FragmentTransitionSpec
import com.nexustools.genericui.component.fragment.helper.HybridColumnFragment
import com.nexustools.genericui.component.fragment.helper.PageFragment
import com.nexustools.genericui.component.fragment.helper.ResponsiveBentoGridFragment
import com.nexustools.genericui.component.fragment.helper.TabItemSpec
import com.nexustools.genericui.component.fragment.helper.TabbedChromeMode
import com.nexustools.genericui.component.fragment.helper.TabbedChromeStyle
import com.nexustools.genericui.component.fragment.helper.TabbedFragment
import com.nexustools.genericui.component.fragment.helper.TabbedFragmentConfig
import com.nexustools.genericui.component.layout.AdaptiveCardMode
import com.nexustools.genericui.component.layout.BentoGridItemSpec
import com.nexustools.genericui.component.layout.Container
import com.nexustools.genericui.component.layout.HybridColumnSpec
import com.nexustools.genericui.component.layout.HybridFoldMode
import com.nexustools.genericui.component.layout.HybridFullscreenPolicy
import com.nexustools.genericui.component.layout.HybridLayoutMode
import com.nexustools.genericui.component.layout.HybridTabPlacement
import com.nexustools.genericui.component.media.Image
import com.nexustools.genericui.component.navigation.Navbar
import com.nexustools.genericui.component.shell.Application
import com.nexustools.genericui.component.shell.Window
import com.nexustools.genericui.component.system.PreferenceChangeListener
import com.nexustools.genericui.component.typography.Label
import com.nexustools.genericui.core.GenericUI
import com.nexustools.genericui.core.NativeFactory
import com.nexustools.genericui.core.NativeImpl
import com.nexustools.genericui.enums.bootstrap.SpacingScale
import com.nexustools.genericui.enums.dialog.DialogPresentationStyle
import com.nexustools.genericui.enums.dock.DockGroupMode
import com.nexustools.genericui.enums.dock.DockPosition
import com.nexustools.genericui.enums.dock.StudioWindowMode
import com.nexustools.genericui.enums.system.BackendTarget
import com.nexustools.genericui.enums.ui.ObjectFit
import com.nexustools.genericui.enums.ui.Placement
import com.nexustools.genericui.enums.ui.ThemeMode
import com.nexustools.genericui.enums.window.DisplayCutoutMode
import com.nexustools.genericui.enums.window.SoftInputMode
import com.nexustools.genericui.enums.window.WindowState
import com.nexustools.genericui.event.KeyEvent
import com.nexustools.genericui.event.KeyShortcut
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
import com.nexustools.genericui.nativeimpl.system.PreferenceStoreNativeImpl
import com.nexustools.genericui.nativeimpl.system.SystemTrayNativeImpl
import com.nexustools.genericui.nativeimpl.tabs.TabContainerNativeImpl
import com.nexustools.genericui.nativeimpl.tabs.TabNativeImpl
import com.nexustools.genericui.nativeimpl.typography.MarkdownViewNativeImpl
import com.nexustools.genericui.nativeimpl.typography.TextNativeImpl
import com.nexustools.genericui.style.color.RgbaColor
import com.nexustools.genericui.style.css.ComputedStyle
import com.nexustools.genericui.style.css.StyledVisualSpec
import com.nexustools.genericui.window.TitleBar
import com.nexustools.genericui.window.TitleCapabilities
import com.nexustools.genericui.window.WindowChromePreference
import com.nexustools.genericui.window.WindowConfiguration
import com.nexustools.genericui.window.WindowPresentationMode
import com.nexustools.knode.codecs.BinaryValue
import com.nexustools.knode.jest.dsl.JestSuite
import com.nexustools.knode.jest.dsl.JestSuiteNode
import com.nexustools.knode.jest.dsl.jestSuite

private class W8FRouteA : Fragment() {
    init { pageTitle = "" }
}

private class W8FRouteB : PageFragment(title = "Route B Title") {
    override fun buildPageView(args: List<Any?>) {}
}

private class W8FChildFrag(title: String = "Child") : Fragment() {
    var backHandled = false
    init {
        pageTitle = title
        addChild(Label(title))
    }
    override fun onBackPressed(): Boolean = backHandled
}

private class W8FDialogFrag : Fragment() {
    init { pageTitle = "DialogFrag" }
}

private open class W8FBaseNative(override val componentClassPrefix: String) : NativeImpl<Any> {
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

private open class W8FContainerNative(prefix: String) : W8FBaseNative(prefix), ContainerNativeImpl<Any> {
    override fun addChildNative(childImpl: NativeImpl<*>, index: Int) {}
    override fun removeChildNative(childImpl: NativeImpl<*>) {}
    override fun clearChildrenNative() {}
}

private class W8FPrefNative(override val appName: String) : PreferenceStoreNativeImpl {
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

private class W8FragmentFactory(
    val prefNative: W8FPrefNative = W8FPrefNative("w8frag")
) : NativeFactory {
    override val backendTarget: BackendTarget = BackendTarget.Swing
    override val supportsMultipleWindows: Boolean = true
    override val supportsDialogWindows: Boolean = true
    private fun unused(): Nothing = throw UnsupportedOperationException("unused")
    override fun createApplication(): ApplicationNativeImpl<*> = object : ApplicationNativeImpl<Any> {
        override val nativeApplication: Any = "w8f-app"
        override var isDisposed: Boolean = false
        private var m = ThemeMode.LIGHT
        override fun dispose() { isDisposed = true }
        override fun setThemeMode(mode: ThemeMode) { m = mode }
        override fun getThemeMode(): ThemeMode = m
        override fun runEventLoop(onStarted: () -> Unit) { onStarted() }
        override fun exitApplication(exitCode: Int) {}
    }
    override fun createWindow(): WindowNativeImpl<*> = object : W8FContainerNative("window"), WindowNativeImpl<Any> {
        override val supportsCustomTitleBar: Boolean = true
        override val supportsEmbeddedMenuBarInTitleBar: Boolean = true
        override val supportsMultiWindow: Boolean = true
        private var t = "W8F"
        private var s = Size(1200, 800)
        private var st = WindowState.NORMAL
        private var fs = false
        override fun getTitleCapabilities(): TitleCapabilities = TitleCapabilities(
            isSupported = true,
            isTitleBarRequired = true,
            supportsCustomTitleBar = true,
            supportsCustomComponents = true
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
    override fun createPreferenceStore(appName: String): PreferenceStoreNativeImpl = prefNative
    override fun createContainer(classPrefix: String): ContainerNativeImpl<*> = W8FContainerNative(classPrefix)
    override fun createStyledContainer(classPrefix: String, tagName: String): StyledContainerNativeImpl<*> =
        object : W8FContainerNative(classPrefix), StyledContainerNativeImpl<Any> {
            private var spec = StyledVisualSpec()
            override fun setStyledVisuals(visuals: StyledVisualSpec) { spec = visuals }
            override fun getStyledVisuals(): StyledVisualSpec = spec
            override fun setOnPointerEnter(listener: ((PointerEvent) -> Unit)?) {}
            override fun setOnPointerLeave(listener: ((PointerEvent) -> Unit)?) {}
        }
    override fun createStyledComponent(classPrefix: String, tagName: String): StyledComponentNativeImpl<*> =
        object : W8FBaseNative(classPrefix), StyledComponentNativeImpl<Any> {
            private var spec = StyledVisualSpec()
            override fun setStyledVisuals(visuals: StyledVisualSpec) { spec = visuals }
            override fun getStyledVisuals(): StyledVisualSpec = spec
            override fun setHoverVisuals(visuals: StyledVisualSpec?) {}
            override fun setFocusVisuals(visuals: StyledVisualSpec?) {}
            override fun setActiveVisuals(visuals: StyledVisualSpec?) {}
            override fun setDisabledVisuals(visuals: StyledVisualSpec?) {}
        }
    override fun createBookContainer(): BookContainerNativeImpl<*> = unused()
    override fun createScrollView(): ScrollViewNativeImpl<*> = object : W8FContainerNative("scroll"), ScrollViewNativeImpl<Any> {
        override fun scrollTo(x: Int, y: Int) {}
        override fun scrollToBottom() {}
    }
    override fun createDivider(): DividerNativeImpl<*> = object : W8FBaseNative("divider"), DividerNativeImpl<Any> {}
    override fun createText(tagName: String, classPrefix: String): TextNativeImpl<*> = object : W8FBaseNative(classPrefix), TextNativeImpl<Any> {
        private var txt = ""
        override fun setText(text: String) { txt = text }
        override fun getText(): String = txt
        override fun setMaxLines(maxLines: Int?) {}
        override fun getMaxLines(): Int? = null
    }
    override fun createMarkdownView(): MarkdownViewNativeImpl<*> = unused()
    override fun createImage(): ImageNativeImpl<*> = object : W8FBaseNative("img"), ImageNativeImpl<Any> {
        private var u: String? = null
        private var fit = ObjectFit.CONTAIN
        override fun setSourceUrl(url: String?) { u = url }
        override fun getSourceUrl(): String? = u
        override fun setFallbackText(fallback: String?) {}
        override fun setObjectFit(fit: ObjectFit) { this.fit = fit }
        override fun getObjectFit(): ObjectFit = fit
    }
    override fun createTable(): TableNativeImpl<*> = unused()
    override fun createButton(classPrefix: String): ButtonNativeImpl<*> = object : W8FBaseNative(classPrefix), ButtonNativeImpl<Any> {
        private var txt = ""
        private var ico: String? = null
        override fun setText(text: String) { txt = text }
        override fun getText(): String = txt
        override fun setIcon(icon: String?) { ico = icon }
        override fun getIcon(): String? = ico
    }
    override fun createStyledButton(classPrefix: String): StyledButtonNativeImpl<*> = object : W8FBaseNative(classPrefix), StyledButtonNativeImpl<Any> {
        private var txt = ""
        private var ico: String? = null
        private var base = StyledVisualSpec()
        private var h: StyledVisualSpec? = null
        private var f: StyledVisualSpec? = null
        private var a: StyledVisualSpec? = null
        private var d: StyledVisualSpec? = null
        override fun setText(text: String) { txt = text }
        override fun getText(): String = txt
        override fun setIcon(icon: String?) { ico = icon }
        override fun getIcon(): String? = ico
        override fun setBaseVisuals(visuals: StyledVisualSpec) { base = visuals }
        override fun getBaseVisuals(): StyledVisualSpec = base
        override fun setHoverVisuals(visuals: StyledVisualSpec?) { h = visuals }
        override fun getHoverVisuals(): StyledVisualSpec? = h
        override fun setFocusVisuals(visuals: StyledVisualSpec?) { f = visuals }
        override fun getFocusVisuals(): StyledVisualSpec? = f
        override fun setActiveVisuals(visuals: StyledVisualSpec?) { a = visuals }
        override fun getActiveVisuals(): StyledVisualSpec? = a
        override fun setDisabledVisuals(visuals: StyledVisualSpec?) { d = visuals }
        override fun getDisabledVisuals(): StyledVisualSpec? = d
    }
    override fun createDropdown(): DropdownNativeImpl<*> = unused()
    override fun createTextInput(multiline: Boolean): TextInputNativeImpl<*> = unused()
    override fun createStyledTextInput(multiline: Boolean, classPrefix: String): StyledTextInputNativeImpl<*> = unused()
    override fun createSelect(editable: Boolean): SelectNativeImpl<*> = unused()
    override fun createCheckbox(switchStyle: Boolean, radioStyle: Boolean): CheckboxNativeImpl<*> = unused()
    override fun createRangeSlider(): RangeSliderNativeImpl<*> = unused()
    override fun createTab(closable: Boolean): TabNativeImpl<*> = object : W8FContainerNative("tab"), TabNativeImpl<Any> {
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
    override fun createTabContainer(): TabContainerNativeImpl<*> = object : W8FContainerNative("tabs"), TabContainerNativeImpl<Any> {
        private var idx = 0
        override fun addTabNative(title: String, contentImpl: NativeImpl<*>, index: Int) {}
        override fun removeTabNative(index: Int) {}
        override fun setTabTitleNative(index: Int, title: String) {}
        override fun setSelectedTabIndex(index: Int, fadeTransition: Boolean) { idx = index }
        override fun getSelectedTabIndex(): Int = idx
        override fun setOnTabSelected(listener: ((Int) -> Unit)?) {}
    }
    override fun createNavbar(): NavbarNativeImpl<*> = object : W8FContainerNative("navbar"), NavbarNativeImpl<Any> {
        private var bt = ""
        override fun setBrandTitle(title: String) { bt = title }
        override fun getBrandTitle(): String = bt
    }
    override fun createBottomNavigationBar(): BottomNavigationBarNativeImpl<*> = object : W8FBaseNative("bnav"), BottomNavigationBarNativeImpl<Any> {
        private var sel: String? = null
        override fun setItems(items: List<Triple<String, String, String?>>) {}
        override fun setSelectedItemId(itemId: String) { sel = itemId }
        override fun getSelectedItemId(): String? = sel
        override fun setOnItemSelected(listener: ((String) -> Unit)?) {}
    }
    override fun createProgressBar(): ProgressBarNativeImpl<*> = unused()
    override fun createSpinner(): SpinnerNativeImpl<*> = object : W8FBaseNative("spinner"), SpinnerNativeImpl<Any> {
        override fun setGrowStyle(grow: Boolean) {}
        override fun setLabel(label: String?) {}
    }
    override fun createPopover(): PopoverNativeImpl<*> = object : W8FContainerNative("popover"), PopoverNativeImpl<Any> {
        override fun setTitle(title: String?) {}
        override fun setPlacement(placement: Placement) {}
        override fun showAnchored(anchor: NativeImpl<*>?, x: Int, y: Int) {}
        override fun hide() {}
    }
    override fun createDialogWindow(): DialogWindowNativeImpl<*> = object : W8FContainerNative("dlg"), DialogWindowNativeImpl<Any> {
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
    override fun createFileBrowserDialog(): FileBrowserDialogNativeImpl = unused()
    override fun createStandardDialogs(): StandardDialogsNativeImpl = unused()
    override fun createLazyList(): LazyListNativeImpl<*> = unused()
    override fun createLazyGrid(): LazyGridNativeImpl<*> = unused()
    override fun createTreeView(): TreeViewNativeImpl<*> = unused()
    override fun createMenuBar(): MenuBarNativeImpl<*> = object : W8FContainerNative("menubar"), MenuBarNativeImpl<Any> {}
    override fun createMenu(): MenuNativeImpl<*> = object : W8FContainerNative("menu"), MenuNativeImpl<Any> {
        private var l = ""
        override fun setLabel(label: String) { l = label }
        override fun getLabel(): String = l
    }
    override fun createMenuItem(checkable: Boolean, radio: Boolean): MenuItemNativeImpl<*> = object : W8FBaseNative("menuitem"), MenuItemNativeImpl<Any> {
        private var l = ""
        private var chk = false
        override fun setLabel(label: String) { l = label }
        override fun getLabel(): String = l
        override fun setIcon(icon: String?) {}
        override fun setShortcut(shortcut: KeyShortcut?) {}
        override fun setChecked(checked: Boolean) { chk = checked }
        override fun isChecked(): Boolean = chk
    }
    override fun createContextMenu(): ContextMenuNativeImpl<*> = object : W8FContainerNative("ctx"), ContextMenuNativeImpl<Any> {
        override fun showAt(anchor: NativeImpl<*>?, x: Int, y: Int) {}
        override fun hide() {}
    }
    override fun createDockWorkspace(): DockWorkspaceNativeImpl<*> = object : W8FContainerNative("dw"), DockWorkspaceNativeImpl<Any> {
        override fun setCentralDocumentNative(centralImpl: NativeImpl<*>?) {}
        override fun attachDockAreaNative(position: DockPosition, areaImpl: DockAreaNativeImpl<*>) {}
        override fun setWindowModeNative(modeName: String) {}
    }
    override fun createDockArea(): DockAreaNativeImpl<*> = object : W8FContainerNative("da"), DockAreaNativeImpl<Any> {
        private var c = false
        override fun setPosition(position: DockPosition) {}
        override fun setCollapsed(collapsed: Boolean) { c = collapsed }
        override fun isCollapsed(): Boolean = c
    }
    override fun createDockGroup(): DockGroupNativeImpl<*> = object : W8FContainerNative("dg"), DockGroupNativeImpl<Any> {
        private var gm = DockGroupMode.TABS
        private var idx = 0
        override fun setGroupMode(mode: DockGroupMode) { gm = mode }
        override fun getGroupMode(): DockGroupMode = gm
        override fun setActivePanelIndex(index: Int) { idx = index }
        override fun getActivePanelIndex(): Int = idx
    }
    override fun createDockPanel(): DockPanelNativeImpl<*> = object : W8FContainerNative("dp"), DockPanelNativeImpl<Any> {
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
    override fun createDockWindow(): DockWindowNativeImpl<*> = object : W8FContainerNative("dwin"), DockWindowNativeImpl<Any> {
        override fun setTitle(title: String) {}
        override fun setWindowBounds(bounds: Rect) {}
        override fun showDockWindow() {}
        override fun hideDockWindow() {}
        override fun setOnDockWindowCloseRequested(listener: (() -> Unit)?) {}
    }
    override fun createToolPalette(): ToolPaletteNativeImpl<*> = object : W8FContainerNative("tp"), ToolPaletteNativeImpl<Any> {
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

@JestSuite
val wave8FragmentsAndHostSystemSuite: JestSuiteNode = jestSuite("Wave8FragmentsAndHostSystemTest") {

    test("TabbedFragment persistence, classic/chromium styles, tab ops, overview, search, and navbar") {
        val prevFactory = GenericUI.activeFactory
        val prevApp = Application.current
        val pref = W8FPrefNative("tabpref")
        pref.writeValue("w8_active_tab", BinaryValue.ofString("t2"))
        val factory = W8FragmentFactory(pref)
        GenericUI.activeFactory = factory

        val app = Application(title = "TabApp").apply { exitWhenNoFragmentsOpen = false }
        val tabbed = TabbedFragment(
            config = TabbedFragmentConfig(
                chromeMode = TabbedChromeMode.AUTO,
                mobileBreakpointWidthPx = 700,
                showNewTabButton = true,
                allowCloseLastTab = false,
                persistLastActiveTabKey = "w8_active_tab",
                chromeStyle = TabbedChromeStyle.CHROMIUM,
                showTabSearchButton = true
            )
        )
        try {
            var activeChanges = 0
            var opened = 0
            var closed = 0
            var overviewChanges = 0
            var syncedModes = 0
            tabbed.onActiveTabChanged = { _, _, _ -> activeChanges++ }
            tabbed.onTabOpened = { opened++ }
            tabbed.onTabClosed = { closed++ }
            tabbed.onMobileOverviewStateChanged = { overviewChanges++ }
            tabbed.onChromeLayoutSynced = { syncedModes++ }
            tabbed.onNewTabRequested = {
                TabItemSpec(tabId = "t4", title = "Four", fragmentFactory = { W8FChildFrag("Four") })
            }

            tabbed.openTab(
                TabItemSpec(
                    tabId = "t1",
                    title = "One",
                    iconName = "https://example.com/one.bmp",
                    badgeText = "3",
                    fragmentFactory = { W8FChildFrag("One") }
                ),
                selectImmediately = false
            )
            tabbed.openTab(
                TabItemSpec(
                    tabId = "t2",
                    title = "Two",
                    iconName = "DOC",
                    iconImage = Image("https://example.com/two.png"),
                    badgeText = "5",
                    fragmentFactory = { W8FChildFrag("Two") }
                ),
                selectImmediately = false
            )
            tabbed.openTab(
                TabItemSpec(tabId = "t3", title = "Three", fragmentFactory = { W8FChildFrag("Three") }),
                selectImmediately = false
            )

            app.setFragment(tabbed)
            app.suppressInitialMainWindowShow = true
            app.run(factory)

            expect(tabbed.activeTabId).toBe("t2") // restored from pref
            expect(tabbed.getTabFragment("t2")).toBeNotNull()
            expect(tabbed.getOrCreateTabFragment("missing")).toBeNull()

            // Classic style + caption updates + tab reordering + closing
            tabbed.chromeStyleOverride = TabbedChromeStyle.CLASSIC
            tabbed.updateTabTitle("t1", "One Renamed")
            tabbed.updateTabBadge("t1", "9")
            tabbed.updateTabIcon("t1", iconUrl = "/icon.png")
            expect(tabbed.moveTab(0, 2)).toBe(true)
            expect(tabbed.moveTab(-1, 0)).toBe(false)
            expect(tabbed.moveTab(1, 1)).toBe(true)
            expect(tabbed.selectTab("missing")).toBe(false)
            expect(tabbed.selectTabAt(99)).toBe(false)
            expect(tabbed.closeTab("missing")).toBe(false)
            expect(tabbed.closeTab("t3")).toBe(true)
            expect(tabbed.requestNewTab()?.tabId).toBe("t4")

            // Navbar re-parenting + tab search picker
            val oldParent = Container()
            val nav = Navbar().apply { brandTitle = "Nav" }
            oldParent.addChild(nav)
            tabbed.setTabNavbar(nav)
            tabbed.setTabNavbar(nav)
            tabbed.openTabSearchPicker()

            // Responsive mobile switch & overview
            tabbed.chromeStyleOverride = TabbedChromeStyle.CHROMIUM
            tabbed.updateViewportSize(500, 800)
            expect(tabbed.isCompactMode).toBe(true)
            tabbed.toggleMobileTabOverview()
            expect(overviewChanges >= 1).toBe(true)
            tabbed.onResize(1100, 800)
            expect(tabbed.isCompactMode).toBe(false)
            tabbed.onConfigurationChanged(WindowConfiguration(widthPx = 540, heightPx = 780, densityScale = 1f))
            expect(activeChanges > 0).toBe(true)
            expect(opened >= 3).toBe(true)
            expect(closed).toBe(1)
            expect(syncedModes > 0).toBe(true)
        } finally {
            app.dispose()
            FragmentLaunchCoordinator.resetForTests()
            FragmentRegistry.clear()
            Application.current = prevApp
            GenericUI.activeFactory = prevFactory
        }
    }

    test("FragmentHostFragment, FragmentHostSystem, FragmentRegistry, Fragment, and FragmentLaunchCoordinator") {
        val prevFactory = GenericUI.activeFactory
        val prevApp = Application.current
        FragmentLaunchCoordinator.resetForTests()
        FragmentRegistry.clear()
        val factory = W8FragmentFactory()
        GenericUI.activeFactory = factory

        val chrome = FragmentNavigationChromeConfig(
            showBackButton = true,
            showForwardButton = true,
            hideDisabledNavButtons = true,
            preferTitleBarNavigation = false,
            showNavbarFallback = true,
            showCurrentPageTitleInNavbar = true
        )
        val hostFrag = FragmentHostFragment(
            appTitle = "HostApp",
            transitionSpec = FragmentTransitionSpec.Crossfade(durationMs = 60),
            navigationChrome = chrome
        )
        val app = Application(title = "HostAppWin").apply { exitWhenNoFragmentsOpen = false }
        try {
            FragmentRegistry.register(
                fragmentClass = W8FRouteA::class,
                fragmentId = "route-a",
                route = "a",
                multipleWindows = true,
                dialog = false,
                label = "Route A"
            ) { _ -> W8FRouteA() }
            FragmentRegistry.registerNoArg<W8FRouteB>(
                multipleWindows = true,
                dialog = false,
                label = "Route B"
            ) { W8FRouteB() }
            FragmentRegistry.registerNoArg<W8FDialogFrag>(
                multipleWindows = false,
                dialog = true,
                label = "DialogFrag"
            ) { W8FDialogFrag() }
            expect(FragmentRegistry.getMetadataByIdOrRoute("route-a")?.label).toBe("Route A")
            expect(FragmentRegistry.isRegistered(W8FRouteA::class)).toBe(true)

            hostFrag.registerRoute<W8FRouteA>("a", title = "Custom A")
            hostFrag.registerRoute<W8FRouteB>("b", title = "Custom B")
            var softChanges = 0
            hostFrag.onActiveFragmentSoftInputModeChanged = { softChanges++ }
            hostFrag.softInputMode = SoftInputMode.ADJUST_RESIZE

            app.setFragment(hostFrag)
            app.suppressInitialMainWindowShow = true
            app.run(factory)

            val rA = W8FRouteA()
            hostFrag.setFragment(rA)
            expect(hostFrag.hostSystem.resolveTitleForFragment(rA)).toBe("Custom A")
            val rB = W8FRouteB()
            hostFrag.pushFragment(rB)
            expect(hostFrag.hostSystem.resolveTitleForFragment(rB)).toBe("Route B Title")
            expect(hostFrag.forwardStackDepth).toBe(0)
            expect(hostFrag.popFragment()).toBe(true)
            expect(hostFrag.canGoForward).toBe(true)
            expect(hostFrag.goForward()).toBe(true)

            val rC = W8FChildFrag("Replaced")
            hostFrag.replaceFragment(rC)
            expect(rC.hostingWindow).toBe(app.mainWindow)
            expect(rC.supportsEmbeddedClientTitleBar).toBe(true)
            expect(rC.canUseCustomChromeFor(app.mainWindow)).toBe(true)
            expect(rC.getPreferenceStore()).toBe(app.getPreferenceStore())
            var immediateRan = false
            rC.setImmediate { immediateRan = true }
            var timeoutRan = false
            val tZero = rC.setTimeout(0) { timeoutRan = true }
            val tDelayed = rC.setTimeout(50) {}
            rC.flushTimeouts(100)
            val ivId = rC.setInterval(100) {}
            rC.clearInterval(ivId)
            expect(immediateRan).toBe(true)
            expect(timeoutRan).toBe(true)
            expect(tZero > 0).toBe(true)
            expect(tDelayed > 0).toBe(true)
            rC.setFullscreen(true, DisplayCutoutMode.SHORT_EDGES)
            expect(rC.isFullscreen()).toBe(true)
            rC.setFullscreen(false, DisplayCutoutMode.DEFAULT)

            // LaunchCoordinator duplicate dialog bringToFront + secondary window close
            val dlg1 = app.startFragment<W8FDialogFrag>("id" to 1)
            val dlg2 = app.startFragment<W8FDialogFrag>("id" to 2)
            expect(dlg1).toBe(dlg2)
            dlg1.finishFragment()

            val secWinFrag = app.startFragment<W8FRouteA>(openAdditionalWindow = true)
            expect(secWinFrag is W8FRouteA).toBe(true)
            secWinFrag.finishFragment()
        } finally {
            app.dispose()
            FragmentLaunchCoordinator.resetForTests()
            FragmentRegistry.clear()
            Application.current = prevApp
            GenericUI.activeFactory = prevFactory
        }
    }

    test("CardLayoutFragment, ResponsiveBentoGridFragment, HybridColumnFragment, and DockWorkspaceFragment") {
        val prevFactory = GenericUI.activeFactory
        val factory = W8FragmentFactory()
        GenericUI.activeFactory = factory

        val win = Window(title = "HelpersWin")
        val cardFrag = CardLayoutFragment(
            cardTitle = "Profile",
            cardSubtitle = "Details",
            cardMode = AdaptiveCardMode.CARD_ON_LARGE_SCREENS,
            cardMaxWidthPx = 480,
            cardBreakpointDp = 600f,
            outerPadding = SpacingScale.S3,
            cardPadding = SpacingScale.S2
        )
        val bentoFrag = ResponsiveBentoGridFragment(gapPx = 12)
        val hybridFrag = HybridColumnFragment(
            foldMode = HybridFoldMode.PIN_FIRST_COLUMN_TOP,
            tabPlacement = HybridTabPlacement.ADAPTIVE_TOP_IN_COLUMNS_BOTTOM_IN_SINGLE,
            fullscreenPolicy = HybridFullscreenPolicy.AUTO_PHONE_LANDSCAPE_AND_TABLET_LOCKED
        )
        val dockFrag = DockWorkspaceFragment(
            initialBackgroundComponent = Container(),
            overlayPanelsOverBackground = true
        )

        try {
            // CardLayoutFragment full property coverage
            val cardLabel = Label("Card Body")
            cardFrag.addCardContent(cardLabel)
            expect(cardFrag.cardLayout).toBe(cardFrag.layout)
            expect(cardFrag.contentItems.size).toBe(1)
            cardFrag.cardTitle = "Updated"
            cardFrag.cardSubtitle = "Sub"
            cardFrag.cardMode = AdaptiveCardMode.ALWAYS_CARD
            cardFrag.cardMaxWidthPx = 560
            cardFrag.cardBreakpointDp = 640f
            cardFrag.outerPadding = SpacingScale.S4
            cardFrag.cardPadding = SpacingScale.S3
            expect(cardFrag.cardTitle).toBe("Updated")
            expect(cardFrag.cardSubtitle).toBe("Sub")
            expect(cardFrag.cardMode).toBe(AdaptiveCardMode.ALWAYS_CARD)
            expect(cardFrag.cardMaxWidthPx).toBe(560)
            expect(cardFrag.cardBreakpointDp).toBe(640f)
            expect(cardFrag.outerPadding).toBe(SpacingScale.S4)
            expect(cardFrag.cardPadding).toBe(SpacingScale.S3)
            expect(cardFrag.removeCardContent(cardLabel)).toBe(true)
            cardFrag.clearCardContent()

            // ResponsiveBentoGridFragment coverage
            val bComp = Label("Metric")
            val bFrag = W8FChildFrag("Chart")
            bentoFrag.addCard(BentoGridItemSpec("m1", "Metric", colMd = 6), bComp)
            bentoFrag.addFragmentCard(BentoGridItemSpec("f1", "Chart", colMd = 6), bFrag)
            expect(bentoFrag.bentoGridLayout).toBe(bentoFrag.layout)
            expect(bentoFrag.cardIds.size).toBe(2)
            expect(bentoFrag.cardCount).toBe(2)
            expect(bentoFrag.getCardSpec("m1")).toBeNotNull()
            expect(bentoFrag.getCardComponent("m1")).toBe(bComp)
            expect(bentoFrag.getCardFragment("f1")).toBe(bFrag)
            bentoFrag.performCreate(null)
            bentoFrag.onResize(400, 800)
            bentoFrag.onConfigurationChanged(WindowConfiguration(widthPx = 1280, heightPx = 800, densityScale = 1f))
            expect(bentoFrag.removeCard("f1")).toBe(true)

            // HybridColumnFragment coverage
            val colChild = W8FChildFrag("ColumnFrag").apply { backHandled = true }
            hybridFrag.addColumn("c0", "Primary", component = Label("Main"))
            hybridFrag.addFragmentColumn(HybridColumnSpec("c1", "Secondary"), colChild)
            hybridFrag.foldMode = HybridFoldMode.COLLAPSE_ALL_COLUMNS_TO_TABS
            hybridFrag.tabPlacement = HybridTabPlacement.BOTTOM_NAV
            hybridFrag.fullscreenPolicy = HybridFullscreenPolicy.DISABLED
            expect(hybridFrag.foldMode).toBe(HybridFoldMode.COLLAPSE_ALL_COLUMNS_TO_TABS)
            expect(hybridFrag.tabPlacement).toBe(HybridTabPlacement.BOTTOM_NAV)
            expect(hybridFrag.fullscreenPolicy).toBe(HybridFullscreenPolicy.DISABLED)
            hybridFrag.enableDynamicFullscreen(HybridFullscreenPolicy.AUTO_PHONE_LANDSCAPE_AND_TABLET_LOCKED)
            hybridFrag.performCreate(null)
            hybridFrag.performStart()
            hybridFrag.performResume()
            hybridFrag.onResize(420, 760)
            hybridFrag.onConfigurationChanged(WindowConfiguration(widthPx = 1280, heightPx = 800, densityScale = 1f))
            hybridFrag.onPresentationModeChanged(WindowPresentationMode.COMPACT_FLOATING)
            expect(hybridFrag.layout.forcedLayoutMode).toBe(HybridLayoutMode.ISOLATED)
            hybridFrag.onPresentationModeChanged(WindowPresentationMode.NORMAL)
            expect(hybridFrag.onBackPressed()).toBe(true)
            hybridFrag.disableDynamicFullscreen()
            hybridFrag.performPause()
            hybridFrag.performStop()
            hybridFrag.performDestroy()

            // DockWorkspaceFragment coverage
            val host = Container().apply { addChild(dockFrag) }
            win.setContent(host)
            win.show(factory)
            dockFrag.performCreate(null)
            dockFrag.setBackgroundComponent(Container(), enableOverlay = true)
            val panel = DockPanel(panelId = "layers", title = "Layers", preferredPosition = DockPosition.RIGHT)
            dockFrag.addOverlayPanel(panel, DockPosition.LEFT, xOffsetPx = 12, yOffsetPx = 24)
            dockFrag.setToolPalette(ToolPalette())
            val doc1 = StudioDocument("d1", "Canvas1", Label("C1"))
            val doc2 = StudioDocument("d2", "Canvas2", Label("C2"))
            dockFrag.openDocument(doc1)
            dockFrag.openDocument(doc2)
            doc2.isDirty = true
            doc2.onMetadataChanged?.invoke(doc2)
            dockFrag.toggleWindowMode()
            expect(dockFrag.windowMode).toBe(StudioWindowMode.MULTI_WINDOW_MODE)
            val detachedWin = dockFrag.detachDockPanel(panel)
            dockFrag.reattachDockWindow(detachedWin, DockPosition.RIGHT)
            dockFrag.toggleWindowMode()
            expect(dockFrag.closeDocument("d2")).toBe(true)
            expect(dockFrag.closeDocument("missing")).toBe(false)
        } finally {
            cardFrag.performDestroy()
            bentoFrag.performDestroy()
            dockFrag.performDestroy()
            win.dispose()
            GenericUI.activeFactory = prevFactory
        }
    }
}
