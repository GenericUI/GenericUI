package com.nexustools.genericui.component.fragment

import com.nexustools.genericui.component.action.Button
import com.nexustools.genericui.component.dialog.DialogWindow
import com.nexustools.genericui.component.fragment.helper.FragmentHistoryBridge
import com.nexustools.genericui.component.fragment.helper.FragmentHostFragment
import com.nexustools.genericui.component.fragment.helper.FragmentNavigationChromeConfig
import com.nexustools.genericui.component.fragment.helper.FragmentTransitionSpec
import com.nexustools.genericui.component.fragment.helper.TabItemSpec
import com.nexustools.genericui.component.fragment.helper.TabbedChromeMode
import com.nexustools.genericui.component.fragment.helper.TabbedChromeStyle
import com.nexustools.genericui.component.fragment.helper.TabbedFragment
import com.nexustools.genericui.component.fragment.helper.TabbedFragmentConfig
import com.nexustools.genericui.component.layout.Container
import com.nexustools.genericui.component.layout.HybridColumnLayout
import com.nexustools.genericui.component.layout.HybridColumnSpec
import com.nexustools.genericui.component.layout.HybridFoldMode
import com.nexustools.genericui.component.layout.HybridFullscreenPolicy
import com.nexustools.genericui.component.layout.HybridLayoutMode
import com.nexustools.genericui.component.layout.HybridTabPlacement
import com.nexustools.genericui.component.media.Image
import com.nexustools.genericui.component.shell.Application
import com.nexustools.genericui.component.shell.Window
import com.nexustools.genericui.component.typography.Label
import com.nexustools.genericui.core.GenericUI
import com.nexustools.genericui.core.NativeFactory
import com.nexustools.genericui.core.NativeImpl
import com.nexustools.genericui.enums.bootstrap.BootstrapSize
import com.nexustools.genericui.enums.bootstrap.BootstrapType
import com.nexustools.genericui.enums.dialog.DialogPresentationStyle
import com.nexustools.genericui.enums.system.BackendTarget
import com.nexustools.genericui.enums.ui.ObjectFit
import com.nexustools.genericui.enums.ui.ThemeMode
import com.nexustools.genericui.enums.window.DisplayCutoutMode
import com.nexustools.genericui.enums.window.SoftInputMode
import com.nexustools.genericui.enums.window.WindowState
import com.nexustools.genericui.event.KeyEvent
import com.nexustools.genericui.event.KeyShortcut
import com.nexustools.genericui.event.PointerEvent
import com.nexustools.genericui.event.WheelEvent
import com.nexustools.genericui.exception.FragmentNotRegisteredException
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
import com.nexustools.genericui.res.DrawableResource
import com.nexustools.genericui.res.Resources
import com.nexustools.genericui.resources.ResourceID
import com.nexustools.genericui.resources.ResourceType
import com.nexustools.genericui.style.color.ImageTintMode
import com.nexustools.genericui.style.color.RgbaColor
import com.nexustools.genericui.style.css.ComputedStyle
import com.nexustools.genericui.style.css.CssStyleSheet
import com.nexustools.genericui.style.css.PrecompiledStyleSheet
import com.nexustools.genericui.style.css.StyledVisualSpec
import com.nexustools.genericui.window.TitleBar
import com.nexustools.genericui.window.WindowConfiguration
import com.nexustools.knode.jest.dsl.JestSuite
import com.nexustools.knode.jest.dsl.JestSuiteNode
import com.nexustools.knode.jest.dsl.jestSuite

private class W4FragHome : Fragment() {
    init { pageTitle = "Home" }
    override fun onSaveInstanceState(outState: FragmentBundle) {
        outState.putString("savedFrom", "Home")
    }
}

private class W4FragDetail : Fragment() {
    init { pageTitle = "Detail" }
    var restoredTag: String? = null
    override fun onRestoreInstanceState(savedState: FragmentBundle) {
        restoredTag = savedState.getString("restoredTag")
    }
}

private class W4FragSettings : Fragment() {
    init { pageTitle = "Settings" }
}

private class W4FragUnregistered : Fragment()

private open class W4FragNativeImpl(val tag: String) : NativeImpl<Any> {
    override val nativeWidget: Any = tag
    override val componentClassPrefix: String = tag
    override var isDisposed: Boolean = false
    private var className = ""
    private var visible = true
    private var enabled = true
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

private open class W4FragContainerImpl(prefix: String) : W4FragNativeImpl(prefix), ContainerNativeImpl<Any> {
    val children = mutableListOf<NativeImpl<*>>()
    override fun addChildNative(childImpl: NativeImpl<*>, index: Int) {
        children.removeAll { it === childImpl }
        if (index in 0..children.size) children.add(index, childImpl) else children.add(childImpl)
    }
    override fun removeChildNative(childImpl: NativeImpl<*>) { children.removeAll { it === childImpl } }
    override fun clearChildrenNative() { children.clear() }
}

private class W4FragStyledContainerImpl(prefix: String) : W4FragContainerImpl(prefix), StyledContainerNativeImpl<Any> {
    private var spec = StyledVisualSpec()
    override fun setStyledVisuals(visuals: StyledVisualSpec) { spec = visuals }
    override fun getStyledVisuals(): StyledVisualSpec = spec
}

private class W4FragStyledComponentImpl(prefix: String) : W4FragNativeImpl(prefix), StyledComponentNativeImpl<Any> {
    private var spec = StyledVisualSpec()
    private var hover: StyledVisualSpec? = null
    private var focus: StyledVisualSpec? = null
    private var active: StyledVisualSpec? = null
    private var disabled: StyledVisualSpec? = null
    override fun setStyledVisuals(visuals: StyledVisualSpec) { spec = visuals }
    override fun getStyledVisuals(): StyledVisualSpec = spec
    override fun setHoverVisuals(visuals: StyledVisualSpec?) { hover = visuals }
    override fun getHoverVisuals(): StyledVisualSpec? = hover
    override fun setFocusVisuals(visuals: StyledVisualSpec?) { focus = visuals }
    override fun getFocusVisuals(): StyledVisualSpec? = focus
    override fun setActiveVisuals(visuals: StyledVisualSpec?) { active = visuals }
    override fun getActiveVisuals(): StyledVisualSpec? = active
    override fun setDisabledVisuals(visuals: StyledVisualSpec?) { disabled = visuals }
    override fun getDisabledVisuals(): StyledVisualSpec? = disabled
}

private open class W4FragButtonImpl(prefix: String) : W4FragNativeImpl(prefix), ButtonNativeImpl<Any> {
    private var text = ""
    private var icon: String? = null
    override fun setText(text: String) { this.text = text }
    override fun getText(): String = text
    override fun setIcon(icon: String?) { this.icon = icon }
    override fun getIcon(): String? = icon
}

private class W4FragStyledButtonImpl(prefix: String) : W4FragButtonImpl(prefix), StyledButtonNativeImpl<Any> {
    private var base = StyledVisualSpec()
    private var hover: StyledVisualSpec? = null
    private var focus: StyledVisualSpec? = null
    private var active: StyledVisualSpec? = null
    private var disabled: StyledVisualSpec? = null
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
}

private class W4FragTextImpl : W4FragNativeImpl("text"), TextNativeImpl<Any> {
    private var text = ""
    private var maxLines: Int? = null
    override fun setText(text: String) { this.text = text }
    override fun getText(): String = text
    override fun setMaxLines(maxLines: Int?) { this.maxLines = maxLines }
    override fun getMaxLines(): Int? = maxLines
}

private class W4FragImageImpl : W4FragNativeImpl("img"), ImageNativeImpl<Any> {
    private var src: String? = null
    private var ph: String? = null
    private var fit = ObjectFit.CONTAIN
    private var tintMode = ImageTintMode.NONE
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
    override fun setTintMode(mode: ImageTintMode) { tintMode = mode }
    override fun getTintMode(): ImageTintMode = tintMode
    override fun setOnLoad(listener: (() -> Unit)?) {}
    override fun setOnError(listener: (() -> Unit)?) {}
}

private class W4FragSpinnerImpl : W4FragNativeImpl("spinner"), SpinnerNativeImpl<Any> {
    override fun setGrowStyle(grow: Boolean) {}
    override fun setLabel(label: String?) {}
}

private class W4FragNavbarImpl : W4FragContainerImpl("navbar"), NavbarNativeImpl<Any> {
    private var brand = ""
    override fun setBrandTitle(title: String) { brand = title }
    override fun getBrandTitle(): String = brand
}

private class W4FragBottomNavImpl : W4FragNativeImpl("bottomnav"), BottomNavigationBarNativeImpl<Any> {
    private var selectedId: String? = null
    override fun setItems(items: List<Triple<String, String, String?>>) {}
    override fun setSelectedItemId(itemId: String) { selectedId = itemId }
    override fun getSelectedItemId(): String? = selectedId
    override fun setOnItemSelected(listener: ((String) -> Unit)?) {}
}

private class W4FragTabImpl : W4FragContainerImpl("tab"), TabNativeImpl<Any> {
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

private class W4FragTabContainerImpl : W4FragContainerImpl("tabcontainer"), TabContainerNativeImpl<Any> {
    private var sel = -1
    override fun addTabNative(title: String, contentImpl: NativeImpl<*>, index: Int) {}
    override fun removeTabNative(index: Int) {}
    override fun setTabTitleNative(index: Int, title: String) {}
    override fun setSelectedTabIndex(index: Int, fadeTransition: Boolean) { sel = index }
    override fun getSelectedTabIndex(): Int = sel
    override fun setOnTabSelected(listener: ((Int) -> Unit)?) {}
}

private class W4FragDialogWindowImpl : W4FragContainerImpl("dialog"), DialogWindowNativeImpl<Any> {
    private var title = ""
    private var style = DialogPresentationStyle.MODAL_CENTERED
    var shownCount = 0
    var closedCount = 0
    var lastBounds: Rect? = null
    private var onClosed: (() -> Unit)? = null
    override fun setTitle(title: String) { this.title = title }
    override fun getTitle(): String = title
    override fun setPresentationStyle(style: DialogPresentationStyle) { this.style = style }
    override fun getPresentationStyle(): DialogPresentationStyle = style
    override fun setModal(modal: Boolean) {}
    override fun setFullscreen(fullscreen: Boolean) {}
    override fun setBounds(x: Int, y: Int, width: Int, height: Int) { lastBounds = Rect(x, y, width, height) }
    override fun showDialog(ownerWindow: WindowNativeImpl<*>?) { shownCount++ }
    override fun closeDialog() { closedCount++; onClosed?.invoke() }
    override fun setOnDialogClosed(listener: (() -> Unit)?) { onClosed = listener }
}

private class W4FragWindowImpl : W4FragContainerImpl("window"), WindowNativeImpl<Any> {
    override val supportsCustomTitleBar = true
    override val supportsEmbeddedMenuBarInTitleBar = true
    override val supportsMultiWindow = true
    private var title = "W4Window"
    private var size = Size(1024, 768)
    private var state = WindowState.NORMAL
    private var fs = false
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

private class W4FragAppImpl : ApplicationNativeImpl<Any> {
    override val nativeApplication = "w4fragapp"
    override var isDisposed = false
    private var mode = ThemeMode.LIGHT
    override fun dispose() { isDisposed = true }
    override fun setThemeMode(mode: ThemeMode) { this.mode = mode }
    override fun getThemeMode(): ThemeMode = mode
    override fun runEventLoop(onStarted: () -> Unit) { onStarted() }
    override fun exitApplication(exitCode: Int) {}
}

private class W4FragFactory : NativeFactory {
    private fun unused(): Nothing = throw UnsupportedOperationException("unused")
    override val backendTarget: BackendTarget = BackendTarget.Swing
    override fun createApplication(): ApplicationNativeImpl<*> = W4FragAppImpl()
    override fun createWindow(): WindowNativeImpl<*> = W4FragWindowImpl()
    override fun createMenuBar(): MenuBarNativeImpl<*> = unused()
    override fun createMenu(): MenuNativeImpl<*> = unused()
    override fun createMenuItem(checkable: Boolean, radio: Boolean): MenuItemNativeImpl<*> = unused()
    override fun createContextMenu(): ContextMenuNativeImpl<*> = object : W4FragContainerImpl("cm"), ContextMenuNativeImpl<Any> {
        override fun showAt(anchor: NativeImpl<*>?, x: Int, y: Int) {}
        override fun hide() {}
    }
    override fun createDockWorkspace(): DockWorkspaceNativeImpl<*> = unused()
    override fun createDockArea(): DockAreaNativeImpl<*> = unused()
    override fun createDockGroup(): DockGroupNativeImpl<*> = unused()
    override fun createDockPanel(): DockPanelNativeImpl<*> = unused()
    override fun createDockWindow(): DockWindowNativeImpl<*> = unused()
    override fun createToolPalette(): ToolPaletteNativeImpl<*> = unused()
    override fun createContainer(classPrefix: String): ContainerNativeImpl<*> = W4FragContainerImpl(classPrefix)
    override fun createStyledContainer(classPrefix: String, tagName: String): StyledContainerNativeImpl<*> = W4FragStyledContainerImpl(classPrefix)
    override fun createStyledComponent(classPrefix: String, tagName: String): StyledComponentNativeImpl<*> = W4FragStyledComponentImpl(classPrefix)
    override fun createBookContainer(): BookContainerNativeImpl<*> = unused()
    override fun createScrollView(): ScrollViewNativeImpl<*> = unused()
    override fun createDivider(): DividerNativeImpl<*> = unused()
    override fun createText(tagName: String, classPrefix: String): TextNativeImpl<*> = W4FragTextImpl()
    override fun createMarkdownView(): MarkdownViewNativeImpl<*> = unused()
    override fun createImage(): ImageNativeImpl<*> = W4FragImageImpl()
    override fun createTable(): TableNativeImpl<*> = unused()
    override fun createButton(classPrefix: String): ButtonNativeImpl<*> = W4FragButtonImpl(classPrefix)
    override fun createStyledButton(classPrefix: String): StyledButtonNativeImpl<*> = W4FragStyledButtonImpl(classPrefix)
    override fun createDropdown(): DropdownNativeImpl<*> = unused()
    override fun createTextInput(multiline: Boolean): TextInputNativeImpl<*> = unused()
    override fun createStyledTextInput(multiline: Boolean, classPrefix: String): StyledTextInputNativeImpl<*> = unused()
    override fun createSelect(editable: Boolean): SelectNativeImpl<*> = unused()
    override fun createCheckbox(switchStyle: Boolean, radioStyle: Boolean): CheckboxNativeImpl<*> = unused()
    override fun createRangeSlider(): RangeSliderNativeImpl<*> = unused()
    override fun createTab(closable: Boolean): TabNativeImpl<*> = W4FragTabImpl()
    override fun createTabContainer(): TabContainerNativeImpl<*> = W4FragTabContainerImpl()
    override fun createNavbar(): NavbarNativeImpl<*> = W4FragNavbarImpl()
    override fun createBottomNavigationBar(): BottomNavigationBarNativeImpl<*> = W4FragBottomNavImpl()
    override fun createProgressBar(): ProgressBarNativeImpl<*> = unused()
    override fun createSpinner(): SpinnerNativeImpl<*> = W4FragSpinnerImpl()
    override fun createPopover(): PopoverNativeImpl<*> = unused()
    override fun createDialogWindow(): DialogWindowNativeImpl<*> = W4FragDialogWindowImpl()
    override fun createFileBrowserDialog(): FileBrowserDialogNativeImpl = unused()
    override fun createStandardDialogs(): StandardDialogsNativeImpl = unused()
    override fun createLazyList(): LazyListNativeImpl<*> = unused()
    override fun createLazyGrid(): LazyGridNativeImpl<*> = unused()
    override fun createTreeView(): TreeViewNativeImpl<*> = unused()
    override fun createPermissionManager(): PermissionManagerNativeImpl = unused()
    override fun createSystemTray(): SystemTrayNativeImpl = unused()
    override fun createNetworkMonitor(): NetworkMonitorNativeImpl = object : NetworkMonitorNativeImpl {
        override var isDisposed = false
        override fun isOnline(): Boolean = true
        override fun setOnConnectivityChanged(listener: ((Boolean) -> Unit)?) {}
        override fun dispose() { isDisposed = true }
    }
}

private class W4TestHistoryBridge(
    private var initialHash: String? = null,
    private var initialState: FragmentBundle? = null
) : FragmentHistoryBridge {
    override val isSupported: Boolean = true
    var popListener: ((String, Int?, FragmentBundle?) -> Unit)? = null
    override fun currentRouteHash(): String? = initialHash
    override fun currentSavedState(): FragmentBundle? = initialState
    override fun setOnPopStateListener(listener: ((route: String, historyIndex: Int?, restoredState: FragmentBundle?) -> Unit)?) {
        popListener = listener
    }
}

@JestSuite
val wave4FragmentsDialogsAndLayoutSuite: JestSuiteNode = jestSuite("Wave4FragmentsDialogsAndLayoutTest") {

    test("TabbedFragment Chromium & Classic openTab, icon slots, updateTabBadge, closeTab last tab, and navbar sync") {
        val prevFactory = GenericUI.activeFactory
        try {
            val factory = W4FragFactory()
            GenericUI.initialize(factory, "W4Tabbed")
            val iconId = ResourceID(0x7f070001, ResourceType.DRAWABLE, "w4_tab_ico", "drawable/w4_tab_ico.png")
            Resources.activeTable.registerDrawable(
                DrawableResource(iconId, format = "svg")
            )

            val tabbed = TabbedFragment(
                config = TabbedFragmentConfig(
                    chromeMode = TabbedChromeMode.DESKTOP_BROWSER_TABS,
                    chromeStyle = TabbedChromeStyle.CHROMIUM,
                    allowCloseLastTab = true,
                    persistLastActiveTabKey = "w4_last_tab",
                    showTabSearchButton = true
                )
            )
            val win = Window("TabbedWin")
            win.setFragment(tabbed)
            win.show(factory)

            val explicitImg = Image(src = "res://drawable/w4_tab_ico")
            tabbed.openTab(
                TabItemSpec(
                    tabId = "t-img",
                    title = "Image Tab",
                    iconImage = explicitImg,
                    tintIconToTheme = true,
                    badgeText = "1",
                    fragmentFactory = { W4FragHome() }
                ),
                selectImmediately = true
            )
            tabbed.openTab(
                tabId = "t-res",
                title = "Res Tab",
                iconRes = iconId,
                selectImmediately = false
            ) { W4FragDetail() }
            tabbed.openTab(
                tabId = "t-svg",
                title = "Svg Tab",
                iconUrl = "data:image/svg+xml,<svg xmlns='http://www.w3.org/2000/svg'/>",
                selectImmediately = false
            ) { W4FragSettings() }
            tabbed.openTab(
                tabId = "t-glyph",
                title = "Glyph Tab",
                iconName = "★",
                selectImmediately = false
            ) { W4FragHome() }
            tabbed.openTab(
                tabId = "t-fallback",
                title = "Fallback Globe Tab",
                selectImmediately = false
            ) { W4FragDetail() }

            // Re-open existing tab with updated title & update badge/subtitle
            tabbed.openTab(
                TabItemSpec(
                    tabId = "t-res",
                    title = "Res Updated",
                    subtitle = "sub",
                    iconRes = iconId,
                    fragmentFactory = { W4FragDetail() }
                ),
                selectImmediately = false
            )
            expect(tabbed.updateTabBadge("t-img", "9+")).toBe(true)
            expect(tabbed.updateTabSubtitle("t-img", "New sub")).toBe(true)
            expect(tabbed.selectTab("t-fallback")).toBe(true)

            // Close all tabs including the last active tab (allowCloseLastTab = true)
            expect(tabbed.closeTab("t-res")).toBe(true)
            expect(tabbed.closeTab("t-svg")).toBe(true)
            expect(tabbed.closeTab("t-glyph")).toBe(true)
            expect(tabbed.closeTab("t-img")).toBe(true)
            expect(tabbed.closeTab("t-fallback")).toBe(true)
            expect(tabbed.activeTabId).toBeNull()

            win.close()
        } finally {
            GenericUI.resetForTests()
            if (prevFactory != null) GenericUI.initialize(prevFactory)
        }
    }

    test("FragmentHostSystem & FragmentHostFragment deep link, popState historyIndex/route, and chrome properties") {
        val prevFactory = GenericUI.activeFactory
        FragmentRegistry.clear()
        try {
            val factory = W4FragFactory()
            GenericUI.initialize(factory, "W4FragHost")
            FragmentRegistry.register(W4FragHome::class) { W4FragHome() }
            FragmentRegistry.register(W4FragDetail::class) { W4FragDetail() }
            FragmentRegistry.register(W4FragSettings::class) { W4FragSettings() }

            val bridge = W4TestHistoryBridge(
                initialHash = "#detail",
                initialState = FragmentBundle.of("restoredTag" to "fromHash")
            )
            val root = Container()
            val sys = com.nexustools.genericui.component.fragment.helper.FragmentHostSystem(
                rootContainer = root,
                appTitle = "W4App",
                historyBridge = bridge
            )
            sys.registerRoute("home", W4FragHome::class, title = "Home")
            sys.registerRoute("detail", W4FragDetail::class, title = "Detail")
            sys.registerRoute("settings", W4FragSettings::class, title = "Settings")

            val initial = sys.resolveInitialDeepLink(defaultRoute = "home")
            expect(initial is W4FragDetail).toBe(true)
            expect(sys.currentRoute).toBe("detail")

            sys.navigateToRoute("settings", FragmentBundle.of("restoredTag" to "step2"), addToBackStack = true)
            sys.navigateToRoute("home", addToBackStack = true)
            expect(sys.backStackDepth).toBe(2)

            // Pop back to historyIndex 0 (detail), then forward to historyIndex 2 (home), then route fallback
            bridge.popListener?.invoke("detail", 0, FragmentBundle.of("restoredTag" to "viaPopBack"))
            expect(sys.currentRoute).toBe("detail")
            bridge.popListener?.invoke("home", 2, FragmentBundle.of("restoredTag" to "viaPopForward"))
            expect(sys.currentRoute).toBe("home")
            bridge.popListener?.invoke("settings", null, FragmentBundle.of("restoredTag" to "viaRoute"))
            expect(sys.currentRoute).toBe("settings")
            sys.replaceFragment(W4FragDetail(), route = "detail")
            expect(sys.currentRoute).toBe("detail")

            // FragmentHostFragment wrapper properties & methods
            val hostFrag = FragmentHostFragment(
                appTitle = "InitialTitle",
                transitionSpec = FragmentTransitionSpec.None,
                navigationChrome = FragmentNavigationChromeConfig(hideDisabledNavButtons = false)
            )
            val win = Window("HostWin")
            win.setFragment(hostFrag)
            win.show(factory)

            hostFrag.appTitle = "Updated Host Title"
            hostFrag.transitionSpec = FragmentTransitionSpec.Crossfade(durationMs = 100)
            var softModeObserved: SoftInputMode? = null
            hostFrag.onActiveFragmentSoftInputModeChanged = { softModeObserved = it }
            hostFrag.softInputMode = SoftInputMode.ADJUST_RESIZE
            expect(softModeObserved).toBe(SoftInputMode.ADJUST_RESIZE)

            hostFrag.registerRoute<W4FragHome>("home", "HomeTitle")
            hostFrag.registerRoute("detail", W4FragDetail::class, "DetailTitle")
            val deepFrag = hostFrag.resolveInitialDeepLink(defaultRoute = "home")
            expect(deepFrag is W4FragHome).toBe(true)
            hostFrag.navigateToRoute("detail")
            expect(hostFrag.canGoBack).toBe(true)
            hostFrag.replaceFragment(W4FragSettings(), route = "settings")
            val outBundle = FragmentBundle()
            hostFrag.onSaveInstanceState(outBundle)
            hostFrag.onRestoreInstanceState(outBundle)
            val pre = object : PrecompiledStyleSheet {
                override val name = "w4-host-css"
                override val sourcePath = "styles/w4-host.css"
                override val styleSheet = CssStyleSheet.parse(".fragment-nav-title { color: #222222; }")
                override val rawCss = ".fragment-nav-title { color: #222222; }"
            }
            hostFrag.applyPrecompiledStyleSheet(pre)
            expect(hostFrag.exitingFragments.size).toBe(2)
            expect(hostFrag.loaderSpinner != null).toBe(true)

            win.close()
        } finally {
            FragmentRegistry.clear()
            GenericUI.resetForTests()
            if (prevFactory != null) GenericUI.initialize(prevFactory)
        }
    }

    test("FragmentRegistry, Fragment timers/startFragment, and FragmentBundle typed edge cases") {
        val prevFactory = GenericUI.activeFactory
        FragmentRegistry.clear()
        try {
            val factory = W4FragFactory()
            GenericUI.initialize(factory, "W4RegBundle")

            FragmentRegistry.registerMetadata(W4FragHome::class, fragmentId = "w4.home", route = "/home")
            FragmentRegistry.registerNoArg(W4FragHome::class) { W4FragHome() }
            FragmentRegistry.registerMetadata(W4FragDetail::class, fragmentId = "w4.detail", route = "detail")
            FragmentRegistry.registerNoArg<W4FragDetail> { W4FragDetail() }
            expect(FragmentRegistry.resolveFragmentClass("/detail") == W4FragDetail::class).toBe(true)
            expect(FragmentRegistry.resolveFragmentClass("detail") == W4FragDetail::class).toBe(true)
            expect(FragmentRegistry.resolveFragmentId(W4FragUnregistered::class).isNotBlank()).toBe(true)

            var notRegErr: FragmentNotRegisteredException? = null
            try {
                FragmentRegistry.instantiate(W4FragUnregistered::class)
            } catch (e: FragmentNotRegisteredException) {
                notRegErr = e
            }
            expect(notRegErr != null).toBe(true)

            val win = Window("FragWin")
            val home = W4FragHome()
            win.setFragment(home)
            win.show(factory)

            val t1 = home.setTimeout(500) {}
            val t2 = home.setInterval(500) {}
            home.clearTimeout(t1)
            home.clearInterval(t2)
            home.clearAllTimers()

            val started1 = home.startFragment<W4FragDetail>("id" to "99")
            expect(started1.arguments?.getString("id")).toBe("99")
            val started2 = started1.startFragment(W4FragSettings())
            expect(started2 is W4FragSettings).toBe(true)

            // FragmentBundle typed serialization + special floats + error cases
            val bundle = FragmentBundle().apply {
                putString("esc", "line1\nline2\t\"q\"\\b\u0007")
                putDouble("nanD", Double.NaN)
                putDouble("infD", Double.POSITIVE_INFINITY)
                putDouble("ninfD", Double.NEGATIVE_INFINITY)
                putFloat("nanF", Float.NaN)
                putFloat("infF", Float.POSITIVE_INFINITY)
                putFloat("ninfF", Float.NEGATIVE_INFINITY)
                putStringList("tags", listOf("a", "b"))
            }
            val json = bundle.toJson()
            val restored = FragmentBundle.fromJson(json)
            expect(restored.getString("esc")).toBe("line1\nline2\t\"q\"\\b\u0007")
            expect(restored.getDouble("nanD").isNaN()).toBe(true)
            expect(restored.getDouble("infD")).toBe(Double.POSITIVE_INFINITY)
            expect(restored.getDouble("ninfD")).toBe(Double.NEGATIVE_INFINITY)
            expect(restored.getFloat("nanF").isNaN()).toBe(true)
            expect(restored.getFloat("infF")).toBe(Float.POSITIVE_INFINITY)
            expect(restored.getFloat("ninfF")).toBe(Float.NEGATIVE_INFINITY)
            expect(restored.getStringList("tags")).toEqual(listOf("a", "b"))

            var badArrayThrew = false
            try {
                FragmentBundle.of("bad" to arrayOf(1, 2)).toJson()
            } catch (_: IllegalArgumentException) {
                badArrayThrew = true
            }
            expect(badArrayThrew).toBe(true)

            var badTypeThrew = false
            try {
                FragmentBundle.of("badObj" to Any()).toJson()
            } catch (_: IllegalArgumentException) {
                badTypeThrew = true
            }
            expect(badTypeThrew).toBe(true)

            win.close()
        } finally {
            FragmentRegistry.clear()
            GenericUI.resetForTests()
            if (prevFactory != null) GenericUI.initialize(prevFactory)
        }
    }

    test("DialogWindow open/startFragment/buttons/focus and HybridColumnLayout fold modes & dynamic fullscreen") {
        val prevFactory = GenericUI.activeFactory
        FragmentRegistry.clear()
        try {
            val factory = W4FragFactory()
            GenericUI.initialize(factory, "W4DlgHybrid")
            FragmentRegistry.register(W4FragHome::class) { W4FragHome() }
            FragmentRegistry.register(W4FragDetail::class, multipleWindows = true) { W4FragDetail() }

            val app = Application(title = "DlgApp")
            app.mainWindow.setFragment(W4FragHome())
            app.mainWindow.show(factory)

            val dlg = DialogWindow("Settings Dialog", modal = true, presentationStyle = DialogPresentationStyle.MODAL_CENTERED)
            dlg.setWindowSize(Size(480, 360))
            dlg.addLeftButton(Label("LeftHint"))
            dlg.addCloseButton(text = "Done")
            dlg.open(app.mainWindow)
            expect(dlg.canOpenAdditionalWindow<W4FragHome>()).toBe(false)
            expect(dlg.canOpenAdditionalWindow<W4FragDetail>()).toBe(true)
            val dlgFrag = dlg.startFragment<W4FragDetail>("tab" to "general")
            expect(dlgFrag.arguments?.getString("tab")).toBe("general")
            dlg.focus()
            dlg.bringToFront()
            expect((dlg.nativeImpl as W4FragDialogWindowImpl).shownCount).toBe(3)
            dlg.close()

            // HybridColumnLayout across fold modes, tab placements, dynamic fullscreen, and resize
            val host = Container()
            val layout = HybridColumnLayout(
                host = host,
                foldMode = HybridFoldMode.PIN_FIRST_COLUMN_TOP,
                tabPlacement = HybridTabPlacement.BOTTOM_NAV
            )
            layout.addColumn(HybridColumnSpec(id = "nav", title = "Nav", weight = 1f, scrollableInColumnMode = true), Container().apply { addChild(Label("Nav")) })
            layout.addColumn(HybridColumnSpec(id = "main", title = "Main", weight = 2f, scrollableInColumnMode = true), Container().apply { addChild(Label("Main")) })
            layout.addColumn(id = "inspector", title = "Inspector", weight = 1f, component = Container().apply { addChild(Label("Inspector")) })

            expect(layout.isWideColumnMode).toBe(true)
            layout.onResize(400, 800)
            expect(layout.layoutMode).toBe(HybridLayoutMode.SINGLE)
            layout.foldMode = HybridFoldMode.COLLAPSE_SECONDARY_COLUMNS_TO_TABS
            layout.foldMode = HybridFoldMode.COLLAPSE_ALL_COLUMNS_TO_TABS
            layout.tabPlacement = HybridTabPlacement.TOP_TABS

            layout.enableDynamicFullscreen(HybridFullscreenPolicy.MANUAL_ONLY, app.mainWindow)
            layout.isFullscreen = true
            expect(layout.isFullscreen).toBe(true)
            layout.isFullscreen = false

            app.dispose()
        } finally {
            FragmentRegistry.clear()
            GenericUI.resetForTests()
            if (prevFactory != null) GenericUI.initialize(prevFactory)
        }
    }
}
