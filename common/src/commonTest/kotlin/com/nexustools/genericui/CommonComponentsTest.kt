package com.nexustools.genericui

import com.nexustools.genericui.component.action.Button
import com.nexustools.genericui.component.dock.DockPanel
import com.nexustools.genericui.component.dock.DockWorkspace
import com.nexustools.genericui.component.dock.PanelWindow
import com.nexustools.genericui.component.fragment.Fragment
import com.nexustools.genericui.component.fragment.ScrollFragment
import com.nexustools.genericui.component.fragment.helper.DockWorkspaceFragment
import com.nexustools.genericui.component.layout.Container
import com.nexustools.genericui.component.shell.Application
import com.nexustools.genericui.component.shell.ContextMenu
import com.nexustools.genericui.component.shell.FragmentApplication
import com.nexustools.genericui.component.shell.Menu
import com.nexustools.genericui.component.shell.MenuBar
import com.nexustools.genericui.component.shell.MenuItem
import com.nexustools.genericui.component.shell.MenuSeparator
import com.nexustools.genericui.component.shell.Window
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
import com.nexustools.genericui.enums.dock.DockGroupMode
import com.nexustools.genericui.enums.dock.DockPosition
import com.nexustools.genericui.enums.dock.StudioWindowMode
import com.nexustools.genericui.enums.system.BackendTarget
import com.nexustools.genericui.enums.window.DisplayCutoutMode
import com.nexustools.genericui.enums.window.WindowState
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
import com.nexustools.genericui.nativeimpl.system.NotificationManagerNativeImpl
import com.nexustools.genericui.nativeimpl.system.PermissionManagerNativeImpl
import com.nexustools.genericui.nativeimpl.system.SystemTrayNativeImpl
import com.nexustools.genericui.nativeimpl.tabs.TabContainerNativeImpl
import com.nexustools.genericui.nativeimpl.tabs.TabNativeImpl
import com.nexustools.genericui.nativeimpl.typography.MarkdownViewNativeImpl
import com.nexustools.genericui.nativeimpl.typography.TextNativeImpl
import com.nexustools.genericui.style.color.RgbaColor
import com.nexustools.genericui.style.css.ComputedStyle
import com.nexustools.genericui.style.css.CssStyleSheet
import com.nexustools.genericui.style.css.StyledVisualSpec
import com.nexustools.genericui.style.sass.SassCompiler
import com.nexustools.genericui.window.TitleBar
import com.nexustools.genericui.window.WindowConfiguration
import com.nexustools.knode.jest.dsl.JestSuite
import com.nexustools.knode.jest.dsl.JestSuiteNode
import com.nexustools.knode.jest.dsl.jestSuite

private open class StubNativeImpl(val tag: String) : NativeImpl<Any> {
    override val nativeWidget: Any = tag
    override val componentClassPrefix: String = tag
    override var isDisposed: Boolean = false
    private var className: String = ""
    private var visible: Boolean = true
    private var enabled: Boolean = true
    private var hovered: Boolean = false
    private var focused: Boolean = false
    private var activePressed: Boolean = false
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
    override fun setHoveredState(hovered: Boolean) { this.hovered = hovered }
    override fun isHoveredState(): Boolean = hovered
    override fun setFocusedState(focused: Boolean) { this.focused = focused }
    override fun isFocusedState(): Boolean = focused
    override fun setActivePressedState(active: Boolean) { this.activePressed = active }
    override fun isActivePressedState(): Boolean = activePressed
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
private open class FakeContainerNativeImpl(prefix: String) : StubNativeImpl(prefix), ContainerNativeImpl<Any> {
    override fun addChildNative(childImpl: NativeImpl<*>, index: Int) {}
    override fun removeChildNative(childImpl: NativeImpl<*>) {}
    override fun clearChildrenNative() {}
}
private class FakeStyledContainerNativeImpl(prefix: String) : FakeContainerNativeImpl(prefix), StyledContainerNativeImpl<Any> {
    private var visuals: StyledVisualSpec = StyledVisualSpec()
    override fun setStyledVisuals(visuals: StyledVisualSpec) { this.visuals = visuals }
    override fun getStyledVisuals(): StyledVisualSpec = visuals
}
private class FakeStyledComponentNativeImpl(prefix: String) : StubNativeImpl(prefix), com.nexustools.genericui.nativeimpl.surface.StyledComponentNativeImpl<Any> {
    private var visuals: StyledVisualSpec = StyledVisualSpec()
    private var hover: StyledVisualSpec? = null
    private var focus: StyledVisualSpec? = null
    private var active: StyledVisualSpec? = null
    private var disabled: StyledVisualSpec? = null
    override fun setStyledVisuals(visuals: StyledVisualSpec) { this.visuals = visuals }
    override fun getStyledVisuals(): StyledVisualSpec = visuals
    override fun setHoverVisuals(visuals: StyledVisualSpec?) { this.hover = visuals }
    override fun getHoverVisuals(): StyledVisualSpec? = hover
    override fun setFocusVisuals(visuals: StyledVisualSpec?) { this.focus = visuals }
    override fun getFocusVisuals(): StyledVisualSpec? = focus
    override fun setActiveVisuals(visuals: StyledVisualSpec?) { this.active = visuals }
    override fun getActiveVisuals(): StyledVisualSpec? = active
    override fun setDisabledVisuals(visuals: StyledVisualSpec?) { this.disabled = visuals }
    override fun getDisabledVisuals(): StyledVisualSpec? = disabled
}
private class FakeScrollViewNativeImpl : FakeContainerNativeImpl("scrollview"), ScrollViewNativeImpl<Any> {
    override fun scrollTo(x: Int, y: Int) {}
    override fun scrollToBottom() {}
}
private class FakeDividerNativeImpl : StubNativeImpl("divider"), DividerNativeImpl<Any>
private class FakeTextNativeImpl : StubNativeImpl("text"), TextNativeImpl<Any> {
    private var text: String = ""
    private var maxLines: Int? = null
    override fun setText(text: String) { this.text = text }
    override fun getText(): String = text
    override fun setMaxLines(maxLines: Int?) { this.maxLines = maxLines }
    override fun getMaxLines(): Int? = maxLines
}
private class FakeButtonNativeImpl(prefix: String) : StubNativeImpl(prefix), ButtonNativeImpl<Any> {
    private var text: String = ""
    private var icon: String? = null
    override fun setText(text: String) { this.text = text }
    override fun getText(): String = text
    override fun setIcon(icon: String?) { this.icon = icon }
    override fun getIcon(): String? = icon
}
private class FakeContextMenuNativeImpl : FakeContainerNativeImpl("context-menu"), ContextMenuNativeImpl<Any> {
    override fun showAt(anchor: NativeImpl<*>?, x: Int, y: Int) {}
    override fun hide() {}
}
private class FakeMenuNativeImpl : FakeContainerNativeImpl("menu"), MenuNativeImpl<Any> {
    private var label: String = ""
    private var icon: String? = null
    override fun setLabel(label: String) { this.label = label }
    override fun getLabel(): String = label
    override fun setIcon(icon: String?) { this.icon = icon }
    override fun getIcon(): String? = icon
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
private class FakeWindowNativeImpl : FakeContainerNativeImpl("window"), WindowNativeImpl<Any> {
    override val supportsCustomTitleBar: Boolean = true
    override val supportsEmbeddedMenuBarInTitleBar: Boolean = true
    override val supportsMultiWindow: Boolean = true
    private var title: String = "GenericUI"
    private var windowSize: Size = Size(1280, 800)
    private var windowState: WindowState = WindowState.NORMAL
    private var fullscreen: Boolean = false
    override fun setTitle(title: String) { this.title = title }
    override fun getTitle(): String = title
    override fun setWindowSize(size: Size) { windowSize = size }
    override fun getWindowSize(): Size = windowSize
    override fun setWindowState(state: WindowState) { windowState = state }
    override fun getWindowState(): WindowState = windowState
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
private class FakeDockWorkspaceNativeImpl : FakeContainerNativeImpl("dock-workspace"), DockWorkspaceNativeImpl<Any> {
    override fun setCentralDocumentNative(centralImpl: NativeImpl<*>?) {}
    override fun attachDockAreaNative(position: DockPosition, areaImpl: DockAreaNativeImpl<*>) {}
}
private class FakeDockAreaNativeImpl : FakeContainerNativeImpl("dock-area"), DockAreaNativeImpl<Any> {
    private var collapsed: Boolean = false
    override fun setPosition(position: DockPosition) {}
    override fun setCollapsed(collapsed: Boolean) { this.collapsed = collapsed }
    override fun isCollapsed(): Boolean = collapsed
}
private class FakeDockGroupNativeImpl : FakeContainerNativeImpl("dock-group"), DockGroupNativeImpl<Any> {
    private var mode: DockGroupMode = DockGroupMode.TABBED
    private var activeIndex: Int = 0
    override fun setGroupMode(mode: DockGroupMode) { this.mode = mode }
    override fun getGroupMode(): DockGroupMode = mode
    override fun setActivePanelIndex(index: Int) { this.activeIndex = index }
    override fun getActivePanelIndex(): Int = activeIndex
}
private class FakeTabNativeImpl : FakeContainerNativeImpl("tab"), TabNativeImpl<Any> {
    private var title: String = ""
    override fun setTabIdNative(id: String) {}
    override fun setTitleNative(title: String) { this.title = title }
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
private class FakeTabContainerNativeImpl : FakeContainerNativeImpl("tab-container"), TabContainerNativeImpl<Any> {
    private var selectedTabIndex: Int = 0
    override fun addTabNative(title: String, contentImpl: NativeImpl<*>, index: Int) {}
    override fun removeTabNative(index: Int) {}
    override fun setTabTitleNative(index: Int, title: String) {}
    override fun setSelectedTabIndex(index: Int, fadeTransition: Boolean) { selectedTabIndex = index }
    override fun getSelectedTabIndex(): Int = selectedTabIndex
    override fun setOnTabSelected(listener: ((Int) -> Unit)?) {}
}
private class FakeDockPanelNativeImpl : FakeContainerNativeImpl("dock-panel"), DockPanelNativeImpl<Any> {
    private var title: String = ""
    private var collapsed: Boolean = false
    private var floating: Boolean = false
    override fun setTitle(title: String) { this.title = title }
    override fun getTitle(): String = title
    override fun setIcon(icon: String?) {}
    override fun setCollapsed(collapsed: Boolean) { this.collapsed = collapsed }
    override fun isCollapsed(): Boolean = collapsed
    override fun setFloating(floating: Boolean) { this.floating = floating }
    override fun isFloating(): Boolean = floating
    override fun setHeaderActions(actions: List<com.nexustools.genericui.component.dock.DockHeaderAction>) {}
}
private class FakeCommonComponentsFactory : NativeFactory {
    private fun unsupported(): Nothing = throw UnsupportedOperationException("Unused in CommonComponentsTest")
    override val backendTarget: BackendTarget = BackendTarget.Swing
    override fun createApplication(): ApplicationNativeImpl<*> = unsupported()
    override fun createWindow(): WindowNativeImpl<*> = FakeWindowNativeImpl()
    override fun createMenuBar(): MenuBarNativeImpl<*> = unsupported()
    override fun createMenu(): MenuNativeImpl<*> = FakeMenuNativeImpl()
    override fun createMenuItem(checkable: Boolean, radio: Boolean): MenuItemNativeImpl<*> = FakeMenuItemNativeImpl()
    override fun createContextMenu(): ContextMenuNativeImpl<*> = FakeContextMenuNativeImpl()
    override fun createDockWorkspace(): DockWorkspaceNativeImpl<*> = FakeDockWorkspaceNativeImpl()
    override fun createDockArea(): DockAreaNativeImpl<*> = FakeDockAreaNativeImpl()
    override fun createDockGroup(): DockGroupNativeImpl<*> = FakeDockGroupNativeImpl()
    override fun createDockPanel(): DockPanelNativeImpl<*> = FakeDockPanelNativeImpl()
    override fun createDockWindow(): DockWindowNativeImpl<*> = unsupported()
    override fun createToolPalette(): ToolPaletteNativeImpl<*> = unsupported()
    override fun createContainer(classPrefix: String): ContainerNativeImpl<*> = FakeContainerNativeImpl(classPrefix)
    override fun createStyledContainer(classPrefix: String, tagName: String): StyledContainerNativeImpl<*> = FakeStyledContainerNativeImpl(classPrefix)
    override fun createStyledComponent(
        classPrefix: String,
        tagName: String
    ): com.nexustools.genericui.nativeimpl.surface.StyledComponentNativeImpl<*> = FakeStyledComponentNativeImpl(classPrefix)
    override fun createBookContainer(): BookContainerNativeImpl<*> = unsupported()
    override fun createScrollView(): ScrollViewNativeImpl<*> = FakeScrollViewNativeImpl()
    override fun createDivider(): DividerNativeImpl<*> = FakeDividerNativeImpl()
    override fun createText(tagName: String, classPrefix: String): TextNativeImpl<*> = FakeTextNativeImpl()
    override fun createMarkdownView(): MarkdownViewNativeImpl<*> = unsupported()
    override fun createImage(): ImageNativeImpl<*> = unsupported()
    override fun createTable(): TableNativeImpl<*> = unsupported()
    override fun createButton(classPrefix: String): ButtonNativeImpl<*> = FakeButtonNativeImpl(classPrefix)
    override fun createStyledButton(classPrefix: String): StyledButtonNativeImpl<*> = unsupported()
    override fun createDropdown(): DropdownNativeImpl<*> = unsupported()
    override fun createTextInput(multiline: Boolean): TextInputNativeImpl<*> = unsupported()
    override fun createStyledTextInput(multiline: Boolean, classPrefix: String): StyledTextInputNativeImpl<*> = unsupported()
    override fun createSelect(): SelectNativeImpl<*> = unsupported()
    override fun createCheckbox(switchStyle: Boolean, radioStyle: Boolean): CheckboxNativeImpl<*> = unsupported()
    override fun createRangeSlider(): RangeSliderNativeImpl<*> = unsupported()
    override fun createTab(closable: Boolean): TabNativeImpl<*> = FakeTabNativeImpl()
    override fun createTabContainer(): TabContainerNativeImpl<*> = FakeTabContainerNativeImpl()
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

@JestSuite
val commonComponentsSuite: JestSuiteNode = jestSuite("CommonComponentsTest") {

    it("testWindowAndFragmentApplicationTagRootWithGenericUiRoot") {

        val window = Window("Test Window")
        val container = Container()
        expect(container.htmlTag).toEqual("genericui:container")

        window.setContent(container)
        expect(container.htmlTag).toEqual("genericui:app")

        val fragment = object : Fragment() {}
        expect(fragment.htmlTag).toEqual("genericui:fragment")
        val app = FragmentApplication(fragment, title = "Fragment App")
        expect(app.rootFragmentContainer.htmlTag).toEqual("genericui:app")
        expect(fragment.htmlTag).toEqual("genericui:fragment")

        val nextFragment = object : Fragment() {}
        app.pushFragment(nextFragment)
        expect(nextFragment.htmlTag).toEqual("genericui:fragment")

    }


    it("testGenericUiRootSelectorAndScssEscapingMatchRootContainerAndFragment") {

        val sheet = CssStyleSheet.parse("genericui:app { background-color: #112233; }")

        val container = Container()
        val window = Window("Styled Window")
        window.setContent(container)
        container.applyStyleSheet(sheet)

        expect(container.computedStyle?.backgroundColor).toEqual(RgbaColor.fromHex("#112233"))

        val manualRoot = Container()
        manualRoot.htmlTag = "app"
        manualRoot.applyStyleSheet(sheet)
        expect(manualRoot.computedStyle?.backgroundColor).toEqual(RgbaColor.fromHex("#112233"))

        // Verify applying stylesheet before Window.setContent re-evaluates when htmlTag becomes genericui:app
        val preStyledContainer = Container()
        preStyledContainer.applyStyleSheet(sheet)
        Window("Deferred Root Window").setContent(preStyledContainer)
        expect(preStyledContainer.computedStyle?.backgroundColor).toEqual(RgbaColor.fromHex("#112233"))

        // Verify SassCompiler escapes genericui:app to genericui\:app and parses cleanly
        val compiledCss = SassCompiler.compileToCss(
            """
            genericui:app {
                background-color: #223344;
                .child-btn {
                    border-radius: 14px;
                }
            }
            """.trimIndent()
        )
        expect(compiledCss.contains("genericui\\:app")).toBe(true)

        val scssSheet = CssStyleSheet.parse(compiledCss)
        val childBtn = Button("Action")
        childBtn.addClass("child-btn")
        container.addChild(childBtn)
        container.applyStyleSheet(scssSheet)

        expect(container.computedStyle?.backgroundColor).toEqual(RgbaColor.fromHex("#223344"))
        expect(childBtn.computedStyle?.borderRadius?.topLeft?.resolvePx()).toEqual(14f)

    }


    it("testBuiltInStyleSheetResourcesAndApplicationRemoval") {

        expect(com.nexustools.genericui.core.GenericUI.GENERICUI === com.nexustools.genericui.res.Resources.GENERICUI).toBe(true)
        expect(com.nexustools.genericui.core.GenericUI.BOOTSTRAP === com.nexustools.genericui.res.Resources.BOOTSTRAP).toBe(true)
        expect(com.nexustools.genericui.core.GenericUI.BOOTSTRAP_JS === com.nexustools.genericui.res.Resources.BOOTSTRAP_JS).toBe(true)
        expect(com.nexustools.genericui.core.GenericUI.BOOTSTRAP_ICONS === com.nexustools.genericui.res.Resources.BOOTSTRAP_ICONS).toBe(true)
        expect(com.nexustools.genericui.core.GenericUI.GENERICUI_NAMESPACE === com.nexustools.genericui.res.Resources.GENERICUI_NAMESPACE).toBe(true)

        val app = Application(title = "StyleSheet App")
        expect(app.hasStyleSheet(com.nexustools.genericui.res.Resources.GENERICUI)).toBe(true)
        expect(app.hasStyleSheet(com.nexustools.genericui.res.Resources.BOOTSTRAP)).toBe(true)
        expect(app.hasStyleSheet(com.nexustools.genericui.res.Resources.BOOTSTRAP_ICONS)).toBe(true)

        expect(app.removeStyleSheet(com.nexustools.genericui.res.Resources.BOOTSTRAP)).toBe(true)
        expect(!app.hasStyleSheet(com.nexustools.genericui.res.Resources.BOOTSTRAP)).toBe(true)
        expect(app.hasStyleSheet(com.nexustools.genericui.res.Resources.GENERICUI)).toBe(true)

    }


    it("testContextMenuAndMenuApiAndDispatchContextMenu") {

        val prevFactory = GenericUI.activeFactory
        try {
            GenericUI.initialize(FakeCommonComponentsFactory())
            val menu = ContextMenu()
            var clickedCut = false
            val cutItem = menu.addItem(
                label = "Cut",
                icon = "bi-scissors",
                shortcut = KeyShortcut.parse("Ctrl+X")
            ) {
                clickedCut = true
            }
            expect(cutItem.getLabel()).toEqual("Cut")
            expect(cutItem.getIcon()).toEqual("bi-scissors")
            expect(cutItem.getShortcut()).toBeNotNull()

            val copyItem = MenuItem("Copy")
            menu.addItem(copyItem)
            menu.addSeparator()

            val submenu = Menu("Export")
            val exportPng = submenu.addItem("PNG", icon = "bi-image")
            submenu.addSeparator()
            menu.addSubmenu(submenu)

            expect(menu.children.size).toEqual(4)
            expect(menu.children[0] is MenuItem).toBe(true)
            expect(menu.children[1] === copyItem).toBe(true)
            expect(menu.children[2] is MenuSeparator).toBe(true)
            expect(menu.children[3] === submenu).toBe(true)
            expect(exportPng.getLabel()).toEqual("PNG")

            val button = Button("Right Click Target")
            var customHandlerEvent: PointerEvent? = null
            button.contextMenu = menu
            button.onContextMenu { event ->
                customHandlerEvent = event
            }

            button.dispatchContextMenu(PointerEvent(x = 48f, y = 96f))

            expect(menu.isShowing).toBe(true)
            expect(menu.lastShownX).toEqual(48)
            expect(menu.lastShownY).toEqual(96)
            expect(menu.lastAnchor === button).toBe(true)
            expect(customHandlerEvent).toBeNotNull(); if (customHandlerEvent == null) throw AssertionError("Expected customHandlerEvent to be non-null")
            expect(customHandlerEvent.x).toEqual(48f)
            expect(customHandlerEvent.y).toEqual(96f)

            cutItem.onClick?.invoke()
            expect(clickedCut).toBe(true)

            menu.hide()
            expect(!menu.isShowing).toBe(true)

            // Verify Application.setMenuBar / getMenuBar convenience methods
            val app = Application(title = "Menu App")
            val menuBar = MenuBar().addMenu(submenu)
            app.setMenuBar(menuBar)
            expect(app.getMenuBar() === menuBar).toBe(true)
        } finally {
            GenericUI.resetForTests()
            GenericUI.activeFactory = prevFactory
        }

    }


    it("testScrollFragmentStateAndEvents") {

        val scrollFragment = object : ScrollFragment() {}
        expect(scrollFragment.htmlTag).toEqual("genericui:fragment")
        expect(scrollFragment.bootstrap.overflow).toEqual(com.nexustools.genericui.enums.bootstrap.OverflowBehavior.AUTO)
        expect(!scrollFragment.hasClass("overflow-auto")).toBe(true)
        expect(scrollFragment.hasClass("scroll-fragment")).toBe(true)

        var observedX = -1
        var observedY = -1
        scrollFragment.onScroll { sx, sy ->
            observedX = sx
            observedY = sy
        }

        scrollFragment.scrollTo(24, 160)
        expect(scrollFragment.scrollX).toEqual(24)
        expect(scrollFragment.scrollY).toEqual(160)
        expect(observedX).toEqual(24)
        expect(observedY).toEqual(160)

        scrollFragment.dispatchScroll(0, 320)
        expect(scrollFragment.scrollX).toEqual(0)
        expect(scrollFragment.scrollY).toEqual(320)
        expect(observedX).toEqual(0)
        expect(observedY).toEqual(320)

    }


    it("testPanelWindowToolModalAttachmentAndMultiWindowFocusBringingPanelsToFront") {

        val prevFactory = GenericUI.activeFactory
        val factory = FakeCommonComponentsFactory()
        var app: FragmentApplication? = null
        try {
            GenericUI.initialize(factory)
            val workspaceFragment = object : DockWorkspaceFragment(StudioWindowMode.SINGLE_WINDOW_MODE) {}
            val createdApp = FragmentApplication(workspaceFragment, title = "Studio App")
            app = createdApp
            val mainWindow = createdApp.mainWindow
            mainWindow.show(factory)

            val layersPanel = DockPanel("layers", "Layers")
            val toolsPanel = DockPanel("tools", "Tool Options")
            workspaceFragment.addDockPanel(layersPanel, DockPosition.RIGHT)
            workspaceFragment.addDockPanel(toolsPanel, DockPosition.LEFT)

            // Switch to Multi-Window Mode
            workspaceFragment.setWindowMode(StudioWindowMode.MULTI_WINDOW_MODE)

            val panelWindows = workspaceFragment.dockWorkspace.panelWindows.values.toList()
            expect(panelWindows.size).toEqual(2)
            expect(mainWindow.attachedPanelWindows.size).toEqual(2)

            for (panelWin in panelWindows) {
                expect(panelWin.isToolModalWindow).toBe(true)
                expect(!panelWin.hasTaskbarEntry).toBe(true)
                expect(!panelWin.isMinimizable).toBe(true)
                expect(panelWin.isAlwaysOnTopOfOwner).toBe(true)
                expect(panelWin.getTitleBar()?.showMinimizeButton).toEqual(false)
                expect(panelWin.attachedMainWindow === mainWindow).toBe(true)
                expect(panelWin in mainWindow.attachedPanelWindows).toBe(true)
            }

            // Simulate focusing another window and then focusing mainWindow:
            // Focusing mainWindow must bring mainWindow and then all attached PanelWindows to the front!
            mainWindow.dispatchWindowFocusChanged(true)
            expect(mainWindow.isFocused).toBe(true)
            expect(mainWindow.frontOrderSequence > 0L).toBe(true)
            for (panelWin in panelWindows) {
                expect(panelWin.frontOrderSequence > mainWindow.frontOrderSequence).toBe(true)
            }

            // Switching back to Single-Window Mode closes and unregisters detached PanelWindows
            workspaceFragment.setWindowMode(StudioWindowMode.SINGLE_WINDOW_MODE)
            expect(mainWindow.attachedPanelWindows.isEmpty()).toBe(true)
        } finally {
            app?.dispose()
            GenericUI.resetForTests()
            GenericUI.activeFactory = prevFactory
        }

    }


    it("testThemeModeAutoPreservationLiveSystemSyncAndDarkThemeCssVariables") {

        val prevOverride = com.nexustools.genericui.style.theme.SystemThemeDetector.overrideDetectedTheme
        try {
            com.nexustools.genericui.style.theme.SystemThemeDetector.overrideDetectedTheme =
                com.nexustools.genericui.enums.ui.ThemeMode.DARK

            val app = Application(title = "Theme Auto Test")
            app.setThemeMode(com.nexustools.genericui.enums.ui.ThemeMode.AUTO)
            expect(app.getThemeMode()).toEqual(com.nexustools.genericui.enums.ui.ThemeMode.AUTO)
            expect(app.getResolvedTheme()).toEqual(com.nexustools.genericui.enums.ui.ThemeMode.DARK)

            val observedThemes = mutableListOf<com.nexustools.genericui.enums.ui.ThemeMode>()
            app.addThemeChangeListener { resolved ->
                observedThemes.add(resolved)
            }

            // Simulate live OS theme switching to LIGHT while app is in AUTO mode
            com.nexustools.genericui.style.theme.SystemThemeDetector.overrideDetectedTheme =
                com.nexustools.genericui.enums.ui.ThemeMode.LIGHT
            com.nexustools.genericui.style.theme.SystemThemeDetector.notifySystemThemeChanged(
                com.nexustools.genericui.enums.ui.ThemeMode.LIGHT
            )

            expect(app.getThemeMode()).toEqual(com.nexustools.genericui.enums.ui.ThemeMode.AUTO)
            expect(app.getResolvedTheme()).toEqual(com.nexustools.genericui.enums.ui.ThemeMode.LIGHT)
            expect(observedThemes.contains(com.nexustools.genericui.enums.ui.ThemeMode.LIGHT)).toBe(true)

            // Simulate live OS theme switching back to DARK while app is in AUTO mode
            com.nexustools.genericui.style.theme.SystemThemeDetector.overrideDetectedTheme =
                com.nexustools.genericui.enums.ui.ThemeMode.DARK
            com.nexustools.genericui.style.theme.SystemThemeDetector.notifySystemThemeChanged(
                com.nexustools.genericui.enums.ui.ThemeMode.DARK
            )

            expect(app.getThemeMode()).toEqual(com.nexustools.genericui.enums.ui.ThemeMode.AUTO)
            expect(app.getResolvedTheme()).toEqual(com.nexustools.genericui.enums.ui.ThemeMode.DARK)
            expect(observedThemes.last()).toEqual(com.nexustools.genericui.enums.ui.ThemeMode.DARK)

            // Verify Bootstrap CSS variables and dark-mode contrast remapping in CssStyleSheet
            val sheet = CssStyleSheet.parse(
                """
                .card-item {
                    color: var(--bs-body-color);
                    background-color: var(--bs-body-bg);
                }
                .legacy-body-text {
                    color: #212529;
                }
                """.trimIndent()
            )
            val cardStyleDark = sheet.resolveStyleForClasses(setOf("card-item"))
            expect(cardStyleDark.textColor).toEqual(RgbaColor(222, 226, 230, 255))
            expect(cardStyleDark.backgroundColor).toEqual(RgbaColor(33, 37, 41, 255))

            val legacyTextDark = sheet.resolveStyleForClasses(setOf("legacy-body-text"))
            expect(legacyTextDark.textColor).toEqual(RgbaColor(222, 226, 230, 255))
        } finally {
            com.nexustools.genericui.style.theme.SystemThemeDetector.overrideDetectedTheme = prevOverride
        }

    }


    it("testMonocolorImageRecolorProcessorAndCssFilterOnImageView") {

        // 1. Create a 2x2 monocolor black icon buffer (black pixels with varying alpha)
        val iconBuffer = com.nexustools.genericui.image.ImageBuffer(2, 2)
        iconBuffer.setPixel(0, 0, RgbaColor(0, 0, 0, 255))
        iconBuffer.setPixel(1, 0, RgbaColor(0, 0, 0, 128))
        iconBuffer.setPixel(0, 1, RgbaColor(0, 0, 0, 0))
        iconBuffer.setPixel(1, 1, RgbaColor(12, 12, 12, 255))

        expect(com.nexustools.genericui.image.MonocolorImageRecolorProcessor.isMonocolorRgba(
                iconBuffer.bytes,
                iconBuffer.width,
                iconBuffer.height
            )).toBe(true)

        val darkRecolored = com.nexustools.genericui.image.MonocolorImageRecolorProcessor.processImageBuffer(
            buffer = iconBuffer,
            mode = com.nexustools.genericui.style.color.ImageTintMode.MONOCOLOR_AUTO_THEME,
            tintColor = null,
            isDarkTheme = true
        )
        expect(darkRecolored.getPixel(0, 0).r).toEqual(245)
        expect(darkRecolored.getPixel(0, 0).g).toEqual(245)
        expect(darkRecolored.getPixel(0, 0).b).toEqual(247)
        expect(darkRecolored.getPixel(0, 0).a).toEqual(255)
        expect(darkRecolored.getPixel(1, 0).a).toEqual(128)
        expect(darkRecolored.getPixel(0, 1).a).toEqual(0)

        // 2. Create a 2x2 colorful thumbnail buffer and verify MONOCOLOR_AUTO_THEME leaves it untouched
        val colorBuffer = com.nexustools.genericui.image.ImageBuffer(2, 2)
        colorBuffer.setPixel(0, 0, RgbaColor(240, 20, 30, 255))
        colorBuffer.setPixel(1, 0, RgbaColor(20, 220, 40, 255))
        colorBuffer.setPixel(0, 1, RgbaColor(30, 60, 240, 255))
        colorBuffer.setPixel(1, 1, RgbaColor(250, 220, 10, 255))

        expect(!com.nexustools.genericui.image.MonocolorImageRecolorProcessor.isMonocolorRgba(
                colorBuffer.bytes,
                colorBuffer.width,
                colorBuffer.height
            )).toBe(true)
        val preservedColor = com.nexustools.genericui.image.MonocolorImageRecolorProcessor.processImageBuffer(
            buffer = colorBuffer,
            mode = com.nexustools.genericui.style.color.ImageTintMode.MONOCOLOR_AUTO_THEME,
            tintColor = null,
            isDarkTheme = true
        )
        expect(preservedColor.getPixel(0, 0)).toEqual(RgbaColor(240, 20, 30, 255))

        // 3. Verify SRC_IN and MULTIPLY modes
        val srcInBuffer = com.nexustools.genericui.image.MonocolorImageRecolorProcessor.processImageBuffer(
            buffer = iconBuffer,
            mode = com.nexustools.genericui.style.color.ImageTintMode.SRC_IN,
            tintColor = RgbaColor(100, 150, 200, 255),
            isDarkTheme = false
        )
        expect(srcInBuffer.getPixel(0, 0)).toEqual(RgbaColor(100, 150, 200, 255))

        // 4. Verify CssFilter.monocolorWhite() ("brightness(0) invert(1)") on ImageView
        val imgView = com.nexustools.genericui.component.content.ImageView()
        imgView.setImageBuffer(iconBuffer)
        imgView.cssFilter = com.nexustools.genericui.style.css.CssFilter.monocolorWhite()
        val filteredBuf = imgView.imageBuffer
        expect(filteredBuf).toBeNotNull(); if (filteredBuf == null) throw AssertionError("Expected filteredBuf to be non-null")
        expect(filteredBuf.getPixel(0, 0)).toEqual(RgbaColor(255, 255, 255, 255))
        expect(filteredBuf.getPixel(1, 0).a).toEqual(128)

    }


    it("testElementLevelFullscreenOnComponentAndWindow") {

        val window = Window("Fullscreen Host")
        val root = com.nexustools.genericui.component.layout.VStack()
        val playerContainer = com.nexustools.genericui.component.layout.VStack()
        val controlsOverlay = com.nexustools.genericui.component.layout.HStack()
        playerContainer.addChild(controlsOverlay)
        root.addChild(playerContainer)
        window.setContent(root)

        val fullscreenEvents = mutableListOf<Boolean>()
        playerContainer.onFullscreenChanged = { isFs ->
            fullscreenEvents.add(isFs)
        }

        expect(!window.isFullscreen()).toBe(true)
        expect(!playerContainer.isFullscreen()).toBe(true)

        // Request element-level fullscreen on playerContainer
        playerContainer.requestFullscreen()
        expect(playerContainer.isFullscreen()).toBe(true)
        expect(window.isFullscreen()).toBe(true)
        expect(window.fullscreenElement === playerContainer).toBe(true)
        expect(playerContainer.getAttribute("data-genericui-fullscreen-element")).toEqual("true")
        expect(fullscreenEvents).toEqual(listOf(true))

        // Toggle fullscreen off
        val afterToggleOff = playerContainer.toggleFullscreen()
        expect(!afterToggleOff).toBe(true)
        expect(!playerContainer.isFullscreen()).toBe(true)
        expect(!window.isFullscreen()).toBe(true)
        expect(window.fullscreenElement).toEqual(null)
        expect(fullscreenEvents).toEqual(listOf(true, false))

    }


    it("testButtonWithImageAndStyledContainerAndStyledButtonStates") {

        val iconImg = com.nexustools.genericui.component.media.Image(src = "res://drawable/ic_play")
        val btnWithImage = Button(image = iconImg, text = "Play")
        expect(btnWithImage.image === iconImg).toBe(true)
        expect(btnWithImage.icon).toEqual("res://drawable/ic_play")

        val styledContainer = com.nexustools.genericui.component.layout.styled.StyledContainer().apply {
            style.update {
                backgroundColor = RgbaColor(12, 8, 6, 200)
                borderWidth = com.nexustools.genericui.style.css.CssEdgeLengths.px(1)
                borderColor = RgbaColor(255, 255, 255, 32)
                borderStyle = com.nexustools.genericui.enums.css.CssBorderStyle.SOLID
                borderRadius = com.nexustools.genericui.style.css.CssCornerRadii.px(8)
                backgroundImage = com.nexustools.genericui.style.css.CssBackgroundImage.fromGradient(
                    com.nexustools.genericui.style.gradient.Gradient.LinearGradient(
                        angleDegrees = 180f,
                        stops = listOf(
                            com.nexustools.genericui.style.gradient.Gradient.GradientStop(RgbaColor(12, 8, 6, 224), 0f),
                            com.nexustools.genericui.style.gradient.Gradient.GradientStop(RgbaColor(12, 8, 6, 0), 1f)
                        )
                    )
                )
            }
        }
        val containerSpec = styledContainer.resolveVisualSpec()
        expect(containerSpec.backgroundColor).toEqual(RgbaColor(12, 8, 6, 200))
        expect(containerSpec.borderWidthPx).toEqual(1f)
        expect(containerSpec.borderRadiusPx).toEqual(8f)
        expect(containerSpec.backgroundGradient).toBeNotNull()

        val styledBtn = com.nexustools.genericui.component.action.styled.StyledButton(
            image = com.nexustools.genericui.component.media.Image(src = "res://drawable/ic_pause"),
            text = "Pause"
        ).apply {
            style.update {
                backgroundColor = RgbaColor(255, 255, 255, 16)
                color = RgbaColor(246, 240, 234, 255)
                borderWidth = com.nexustools.genericui.style.css.CssEdgeLengths.px(1)
                borderColor = RgbaColor(255, 255, 255, 36)
                borderStyle = com.nexustools.genericui.enums.css.CssBorderStyle.SOLID
                borderRadius = com.nexustools.genericui.style.css.CssCornerRadii.px(6)
            }
        }
        CssStyleSheet.parse(
            """
            button:hover { background-color: rgba(255, 102, 0, 72); border-color: rgba(255, 122, 26, 210); color: #ffffff; }
            button:focus { border-color: rgba(255, 122, 26, 245); focus-ring-color: rgba(255, 102, 0, 128); focus-ring-width: 2px; }
            button:active { background-color: rgba(255, 102, 0, 120); }
            button:disabled { opacity: 0.4; }
            """.trimIndent()
        ).applyToTree(styledBtn)

        val baseResolved = styledBtn.resolveCurrentVisualSpec()
        expect(baseResolved.backgroundColor).toEqual(RgbaColor(255, 255, 255, 16))
        expect(baseResolved.borderRadiusPx).toEqual(6f)

        styledBtn.isHovered = true
        val hoverResolved = styledBtn.resolveCurrentVisualSpec()
        expect(hoverResolved.backgroundColor).toEqual(RgbaColor(255, 102, 0, 72))
        expect(hoverResolved.borderColor).toEqual(RgbaColor(255, 122, 26, 210))

        styledBtn.isFocused = true
        val focusResolved = styledBtn.resolveCurrentVisualSpec()
        expect(focusResolved.borderColor).toEqual(RgbaColor(255, 122, 26, 245))
        expect(focusResolved.focusRingColor).toEqual(RgbaColor(255, 102, 0, 128))
        expect(focusResolved.focusRingWidthPx).toEqual(2f)

        styledBtn.isActivePressed = true
        val activeResolved = styledBtn.resolveCurrentVisualSpec()
        expect(activeResolved.backgroundColor).toEqual(RgbaColor(255, 102, 0, 120))

        styledBtn.isEnabled = false
        val disabledResolved = styledBtn.resolveCurrentVisualSpec()
        expect(disabledResolved.opacity).toEqual(0.4f)

    }


    it("testVStackAndHStackShrinkCrossAxisConstraint") {

        val vstack = com.nexustools.genericui.component.layout.VStack()
        val vChild = com.nexustools.genericui.component.content.ImageView("banner.png")
        vstack.addChild(
            vChild,
            com.nexustools.genericui.component.layout.StackConstraint.shrinkCrossAxis()
        )
        expect(vChild.getAttribute("data-stack-shrink-cross")).toEqual("true")
        expect(vChild.style.width).toEqual(com.nexustools.genericui.style.css.CssLength.ZERO)
        expect(vChild.style.minWidth).toEqual(com.nexustools.genericui.style.css.CssLength.PERCENT_100)
        expect(vChild.style.maxWidth).toEqual(com.nexustools.genericui.style.css.CssLength.PERCENT_100)
        expect(vChild.style.height).toEqual(com.nexustools.genericui.style.css.CssLength.AUTO)

        vstack.clearChildConstraint(vChild)
        expect(vChild.getAttribute("data-stack-shrink-cross")).toEqual(null)

        val hstack = com.nexustools.genericui.component.layout.HStack()
        val hChild = com.nexustools.genericui.component.content.ImageView("poster.png")
        hstack.addChild(
            hChild,
            com.nexustools.genericui.component.layout.StackConstraint(shrinkCrossAxis = true)
        )
        expect(hChild.getAttribute("data-stack-shrink-cross")).toEqual("true")
        expect(hChild.style.height).toEqual(com.nexustools.genericui.style.css.CssLength.ZERO)
        expect(hChild.style.minHeight).toEqual(com.nexustools.genericui.style.css.CssLength.PERCENT_100)
        expect(hChild.style.maxHeight).toEqual(com.nexustools.genericui.style.css.CssLength.PERCENT_100)
        expect(hChild.style.width).toEqual(com.nexustools.genericui.style.css.CssLength.AUTO)

    }
}
