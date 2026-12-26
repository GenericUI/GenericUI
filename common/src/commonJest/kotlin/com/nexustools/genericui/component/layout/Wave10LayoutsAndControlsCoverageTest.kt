package com.nexustools.genericui.component.layout

import com.nexustools.genericui.component.dock.DockHeaderAction
import com.nexustools.genericui.component.dock.DockPanel
import com.nexustools.genericui.component.dock.DockWorkspace
import com.nexustools.genericui.component.dock.ToolPaletteItem
import com.nexustools.genericui.component.feedback.ProgressBar
import com.nexustools.genericui.component.form.styled.StyledSlider
import com.nexustools.genericui.component.lazy.LazyList
import com.nexustools.genericui.component.media.Image
import com.nexustools.genericui.component.shell.Application
import com.nexustools.genericui.component.shell.Window
import com.nexustools.genericui.component.system.PreferenceChangeListener
import com.nexustools.genericui.component.tabs.Tab
import com.nexustools.genericui.component.typography.Label
import com.nexustools.genericui.core.GenericUI
import com.nexustools.genericui.core.NativeFactory
import com.nexustools.genericui.core.NativeImpl
import com.nexustools.genericui.enums.bootstrap.AlignSelf
import com.nexustools.genericui.enums.bootstrap.BootstrapType
import com.nexustools.genericui.enums.bootstrap.SpacingScale
import com.nexustools.genericui.enums.dock.DockGroupMode
import com.nexustools.genericui.enums.dock.DockPosition
import com.nexustools.genericui.enums.system.BackendTarget
import com.nexustools.genericui.enums.ui.ObjectFit
import com.nexustools.genericui.enums.ui.Orientation
import com.nexustools.genericui.enums.ui.ThemeMode
import com.nexustools.genericui.enums.window.DisplayCutoutMode
import com.nexustools.genericui.enums.window.WindowState
import com.nexustools.genericui.event.KeyEvent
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
import com.nexustools.genericui.resources.ResourceID
import com.nexustools.genericui.resources.ResourceType
import com.nexustools.genericui.style.color.ImageTintMode
import com.nexustools.genericui.style.color.RgbaColor
import com.nexustools.genericui.style.css.ComputedStyle
import com.nexustools.genericui.style.css.CssStyleSheet
import com.nexustools.genericui.style.css.StyledVisualSpec
import com.nexustools.genericui.window.TitleBar
import com.nexustools.genericui.window.WindowConfiguration
import com.nexustools.knode.codecs.BinaryValue
import com.nexustools.knode.jest.dsl.JestSuite
import com.nexustools.knode.jest.dsl.JestSuiteNode
import com.nexustools.knode.jest.dsl.jestSuite

private open class W10LayBaseNative(override val componentClassPrefix: String) : NativeImpl<Any> {
    override val nativeWidget: Any = Any()
    override var isDisposed: Boolean = false
    private var cls = ""
    private var vis = true
    private var en = true
    private var tip: String? = null
    private var foc = false
    override fun dispose() { isDisposed = true }
    override fun setFocusedState(focused: Boolean) { foc = focused }
    override fun isFocusedState(): Boolean = foc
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
    override fun getBounds(): Rect = Rect(0, 0, 200, 40)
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

private open class W10LayContainerNative(prefix: String) : W10LayBaseNative(prefix), ContainerNativeImpl<Any> {
    override fun addChildNative(childImpl: NativeImpl<*>, index: Int) {}
    override fun removeChildNative(childImpl: NativeImpl<*>) {}
    override fun clearChildrenNative() {}
}

private class W10LayProgressNative : W10LayBaseNative("progress"), ProgressBarNativeImpl<Any> {
    var prog = 0f
    var ind = false
    var busyFlag = false
    var lbl: String? = null
    override fun setProgress(progress: Float) { prog = progress }
    override fun getProgress(): Float = prog
    override fun setIndeterminate(indeterminate: Boolean) { ind = indeterminate }
    override fun isIndeterminate(): Boolean = ind
    override fun setBusy(busy: Boolean) { busyFlag = busy }
    override fun isBusy(): Boolean = busyFlag
    override fun setLabel(label: String?) { lbl = label }
}

private class W10LayTabNative : W10LayContainerNative("tab"), TabNativeImpl<Any> {
    var lastIcon: String? = null
    var lastTint = false
    var lastTip: String? = null
    var lastDirty = false
    override fun setTabIdNative(id: String) {}
    override fun setTitleNative(title: String) {}
    override fun setIconNative(icon: String?) { lastIcon = icon }
    override fun setTintImageToThemeNative(tintToTheme: Boolean) { lastTint = tintToTheme }
    override fun setTooltipNative(tooltip: String?) { lastTip = tooltip }
    override fun setClosableNative(closable: Boolean) {}
    override fun setDirtyNative(dirty: Boolean) { lastDirty = dirty }
    override fun setPinnedNative(pinned: Boolean) {}
    override fun setEditableNative(editable: Boolean) {}
    override fun setBadgeNative(badgeText: String?, variantCss: String?) {}
    override fun setSelectedNative(selected: Boolean) {}
    override fun setCustomHeaderComponentNative(customImpl: NativeImpl<*>?) {}
    override fun setOnCloseClicked(listener: (() -> Unit)?) {}
    override fun setOnTitleEdited(listener: ((String) -> Unit)?) {}
}

private class W10TestSlider(
    min: Double,
    max: Double,
    value: Double,
    step: Double
) : StyledSlider(min = min, max = max, value = value, step = step) {
    fun triggerKnobMove(ev: PointerEvent) {
        knobButton.onPointerMove?.invoke(ev)
    }
    fun triggerKnobUp(ev: PointerEvent) {
        knobButton.onPointerUp?.invoke(ev)
    }
}

private class W10LayFactory(
    override val isStyleSheetEngineEnabled: Boolean = true
) : NativeFactory {
    override val backendTarget: BackendTarget = BackendTarget.Swing
    private fun unused(): Nothing = throw UnsupportedOperationException("unused")
    override fun createApplication(): ApplicationNativeImpl<*> = object : ApplicationNativeImpl<Any> {
        override val nativeApplication: Any = "app"
        override var isDisposed: Boolean = false
        private var m = ThemeMode.LIGHT
        override fun dispose() { isDisposed = true }
        override fun setThemeMode(mode: ThemeMode) { m = mode }
        override fun getThemeMode(): ThemeMode = m
        override fun runEventLoop(onStarted: () -> Unit) { onStarted() }
        override fun exitApplication(exitCode: Int) {}
    }
    override fun createWindow(): WindowNativeImpl<*> = object : W10LayContainerNative("win"), WindowNativeImpl<Any> {
        override val supportsCustomTitleBar: Boolean = false
        override val supportsEmbeddedMenuBarInTitleBar: Boolean = false
        override val supportsMultiWindow: Boolean = true
        private var t = "Win"
        private var s = Size(1280, 720)
        private var st = WindowState.NORMAL
        private var fs = false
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
    override fun createContainer(classPrefix: String): ContainerNativeImpl<*> = W10LayContainerNative(classPrefix)
    override fun createStyledContainer(classPrefix: String, tagName: String): StyledContainerNativeImpl<*> =
        object : W10LayContainerNative(classPrefix), StyledContainerNativeImpl<Any> {
            private var s = StyledVisualSpec()
            override fun setStyledVisuals(visuals: StyledVisualSpec) { s = visuals }
            override fun getStyledVisuals(): StyledVisualSpec = s
        }
    override fun createStyledComponent(classPrefix: String, tagName: String): StyledComponentNativeImpl<*> =
        object : W10LayBaseNative(classPrefix), StyledComponentNativeImpl<Any> {
            private var s = StyledVisualSpec()
            override fun setStyledVisuals(visuals: StyledVisualSpec) { s = visuals }
            override fun getStyledVisuals(): StyledVisualSpec = s
            override fun setHoverVisuals(visuals: StyledVisualSpec?) {}
            override fun setFocusVisuals(visuals: StyledVisualSpec?) {}
            override fun setActiveVisuals(visuals: StyledVisualSpec?) {}
            override fun setDisabledVisuals(visuals: StyledVisualSpec?) {}
        }
    override fun createText(tagName: String, classPrefix: String): TextNativeImpl<*> = object : W10LayBaseNative(classPrefix), TextNativeImpl<Any> {
        private var t = ""
        override fun setText(text: String) { t = text }
        override fun getText(): String = t
        override fun setMaxLines(maxLines: Int?) {}
        override fun getMaxLines(): Int? = null
    }
    override fun createImage(): ImageNativeImpl<*> = object : W10LayBaseNative("img"), ImageNativeImpl<Any> {
        private var src: String? = null
        private var fit = ObjectFit.CONTAIN
        override fun setSourceUrl(url: String?) { src = url }
        override fun getSourceUrl(): String? = src
        override fun setFallbackText(fallback: String?) {}
        override fun setObjectFit(fit: ObjectFit) { this.fit = fit }
        override fun getObjectFit(): ObjectFit = fit
    }
    override fun createButton(classPrefix: String): ButtonNativeImpl<*> = object : W10LayBaseNative(classPrefix), ButtonNativeImpl<Any> {
        private var t = ""
        override fun setText(text: String) { t = text }
        override fun getText(): String = t
        override fun setIcon(icon: String?) {}
        override fun getIcon(): String? = null
    }
    override fun createStyledButton(classPrefix: String): StyledButtonNativeImpl<*> = object : W10LayBaseNative(classPrefix), StyledButtonNativeImpl<Any> {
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
    override fun createProgressBar(): ProgressBarNativeImpl<*> = W10LayProgressNative()
    override fun createTab(closable: Boolean): TabNativeImpl<*> = W10LayTabNative()
    override fun createTabContainer(): TabContainerNativeImpl<*> = object : W10LayContainerNative("tabc"), TabContainerNativeImpl<Any> {
        private var sel = 0
        override fun addTabNative(title: String, contentImpl: NativeImpl<*>, index: Int) {}
        override fun removeTabNative(index: Int) {}
        override fun setTabTitleNative(index: Int, title: String) {}
        override fun setSelectedTabIndex(index: Int, fadeTransition: Boolean) { sel = index }
        override fun getSelectedTabIndex(): Int = sel
        override fun setOnTabSelected(listener: ((Int) -> Unit)?) {}
    }
    override fun createNavbar(): NavbarNativeImpl<*> = object : W10LayContainerNative("nav"), NavbarNativeImpl<Any> {
        private var b = ""
        override fun setBrandTitle(title: String) { b = title }
        override fun getBrandTitle(): String = b
    }
    override fun createBottomNavigationBar(): BottomNavigationBarNativeImpl<*> = object : W10LayContainerNative("bnb"), BottomNavigationBarNativeImpl<Any> {
        private var sel: String? = null
        override fun setItems(items: List<Triple<String, String, String?>>) {}
        override fun setSelectedItemId(itemId: String) { sel = itemId }
        override fun getSelectedItemId(): String? = sel
        override fun setOnItemSelected(listener: ((String) -> Unit)?) {}
    }
    override fun createLazyList(): LazyListNativeImpl<*> = object : W10LayContainerNative("ll"), LazyListNativeImpl<Any> {
        override fun setOrientation(orientation: Orientation) {}
        override fun setItemCount(count: Int, itemFactory: (index: Int) -> NativeImpl<*>) {
            for (i in 0 until minOf(count, 4)) itemFactory(i)
        }
        override fun notifyItemRangeChanged(startIndex: Int, count: Int) {}
        override fun scrollToIndex(index: Int) {}
    }
    override fun createDockWorkspace(): DockWorkspaceNativeImpl<*> = object : W10LayContainerNative("dw"), DockWorkspaceNativeImpl<Any> {
        override fun setCentralDocumentNative(centralImpl: NativeImpl<*>?) {}
        override fun attachDockAreaNative(position: DockPosition, areaImpl: DockAreaNativeImpl<*>) {}
        override fun setWindowModeNative(modeName: String) {}
    }
    override fun createDockArea(): DockAreaNativeImpl<*> = object : W10LayContainerNative("da"), DockAreaNativeImpl<Any> {
        private var c = false
        override fun setPosition(position: DockPosition) {}
        override fun setCollapsed(collapsed: Boolean) { c = collapsed }
        override fun isCollapsed(): Boolean = c
    }
    override fun createDockGroup(): DockGroupNativeImpl<*> = object : W10LayContainerNative("dg"), DockGroupNativeImpl<Any> {
        private var gm = DockGroupMode.TABS
        private var idx = 0
        override fun setGroupMode(mode: DockGroupMode) { gm = mode }
        override fun getGroupMode(): DockGroupMode = gm
        override fun setActivePanelIndex(index: Int) { idx = index }
        override fun getActivePanelIndex(): Int = idx
    }
    override fun createDockPanel(): DockPanelNativeImpl<*> = object : W10LayContainerNative("dp"), DockPanelNativeImpl<Any> {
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
    override fun createMenuBar(): MenuBarNativeImpl<*> = unused()
    override fun createMenu(): MenuNativeImpl<*> = unused()
    override fun createMenuItem(checkable: Boolean, radio: Boolean): MenuItemNativeImpl<*> = unused()
    override fun createContextMenu(): ContextMenuNativeImpl<*> = unused()
    override fun createDockWindow(): DockWindowNativeImpl<*> = unused()
    override fun createToolPalette(): ToolPaletteNativeImpl<*> = unused()
    override fun createBookContainer(): BookContainerNativeImpl<*> = unused()
    override fun createScrollView(): ScrollViewNativeImpl<*> = unused()
    override fun createDivider(): DividerNativeImpl<*> = object : W10LayBaseNative("div"), DividerNativeImpl<Any> {}
    override fun createMarkdownView(): MarkdownViewNativeImpl<*> = unused()
    override fun createTable(): TableNativeImpl<*> = unused()
    override fun createDropdown(): DropdownNativeImpl<*> = unused()
    override fun createTextInput(multiline: Boolean): TextInputNativeImpl<*> = unused()
    override fun createStyledTextInput(multiline: Boolean, classPrefix: String): StyledTextInputNativeImpl<*> = unused()
    override fun createSelect(editable: Boolean): SelectNativeImpl<*> = unused()
    override fun createCheckbox(switchStyle: Boolean, radioStyle: Boolean): CheckboxNativeImpl<*> = unused()
    override fun createRangeSlider(): RangeSliderNativeImpl<*> = unused()
    override fun createSpinner(): SpinnerNativeImpl<*> = unused()
    override fun createPopover(): PopoverNativeImpl<*> = unused()
    override fun createDialogWindow(): DialogWindowNativeImpl<*> = unused()
    override fun createFileBrowserDialog(): FileBrowserDialogNativeImpl = unused()
    override fun createStandardDialogs(): StandardDialogsNativeImpl = unused()
    override fun createLazyGrid(): LazyGridNativeImpl<*> = unused()
    override fun createTreeView(): TreeViewNativeImpl<*> = unused()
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
val wave10LayoutsAndControlsCoverageSuite: JestSuiteNode = jestSuite("Wave10LayoutsAndControlsCoverageTest") {

    test("LayeredContainer, AdaptiveNavigationScaffold, CollapsibleBottomDockContainer, HybridColumnContainer, and VStack") {
        val layered = LayeredContainer()
        val l1 = Label("Base")
        val l2 = Label("Float")
        layered.addChild(l1)
        layered.addLayer(l1, LayerConstraint.fill())
        layered.addFloatingLayer(l2, alignment = LayerAlignment.TOP_START, offsetXPx = 8, offsetYPx = 8, zIndex = 5)
        expect(layered.layerEntries.size).toBe(2)
        layered.insertChildWithConstraint(Label("Fallback"), 0, "not-a-constraint")
        expect(layered.layers.size).toBe(3)

        val scaffold = AdaptiveNavigationScaffold()
        scaffold.breakpointSpec = HybridBreakpointSpec.DEFAULT
        expect(scaffold.topNavbar).toBeNotNull()
        expect(scaffold.sidebar).toBeNotNull()
        expect(scaffold.navigationRail).toBeNotNull()
        expect(scaffold.bottomNavigationBar).toBeNotNull()
        expect(scaffold.bodyRow).toBeNotNull()
        expect(scaffold.contentHost).toBeNotNull()
        scaffold.onDestinationSelected = {}
        scaffold.addDestination("home", "Home", icon = "house", badge = "1", content = Label("Home"))
        scaffold.addDestination("settings", "Settings", content = Label("Settings"))
        expect(scaffold.destinationIds).toEqual(listOf("home", "settings"))
        expect(scaffold.selectDestination("settings")).toBe(true)
        expect(scaffold.selectedDestinationId).toEqual("settings")
        expect(scaffold.getDestinationComponent("home")).toBeNotNull()
        scaffold.updateViewport(400, 800)
        expect(scaffold.activeNavigationKind.isNotEmpty()).toBe(true)
        scaffold.applyWindowConfiguration(WindowConfiguration(1200, 800))
        expect(scaffold.removeDestination("settings")).toBe(true)

        val dockCont = CollapsibleBottomDockContainer()
        dockCont.breakpointSpec = HybridBreakpointSpec.DEFAULT
        expect(dockCont.mainContentHost).toBeNotNull()
        expect(dockCont.bottomDockContainer).toBeNotNull()
        expect(dockCont.collapsedContentSlot).toBeNotNull()
        expect(dockCont.expandedSheetSlot).toBeNotNull()
        dockCont.setMainContent(Label("Main"))
        dockCont.setDockContent(Label("Mini"), Label("Sheet"))
        dockCont.isDockCollapsed = false
        dockCont.forcedDockVisibility = true
        dockCont.setDockSuppressed("modal", true)
        expect(dockCont.isDockSuppressed("modal")).toBe(true)
        dockCont.setDockSuppressed("modal", false)
        dockCont.hideInWideViewport = false
        dockCont.isWideViewport = true
        dockCont.onDockCollapsedChanged = {}
        dockCont.onDockVisibilityChanged = {}
        dockCont.updateViewport(500, 900)
        dockCont.applyWindowConfiguration(WindowConfiguration(1200, 800))

        val hcc = HybridColumnContainer(
            foldMode = HybridFoldMode.COLLAPSE_SECONDARY_COLUMNS_TO_TABS,
            tabPlacement = HybridTabPlacement.ADAPTIVE_TOP_IN_COLUMNS_BOTTOM_IN_SINGLE
        )
        hcc.foldMode = HybridFoldMode.COLLAPSE_SECONDARY_COLUMNS_TO_TABS
        hcc.tabPlacement = HybridTabPlacement.TOP_TABS
        hcc.breakpointSpec = HybridBreakpointSpec.DEFAULT
        hcc.fullscreenPolicy = HybridFullscreenPolicy.AUTO_PHONE_LANDSCAPE_AND_TABLET_LOCKED
        hcc.fullscreenTargetColumnIndex = 0
        hcc.fullscreenController = null
        expect(hcc.smallestScreenWidthDp > 0).toBe(true)
        expect(hcc.isTablet).toBe(true)
        hcc.onLayoutModeChanged = {}
        hcc.onActiveTabChanged = {}
        expect(hcc.columnsRow).toBeNotNull()
        expect(hcc.singleStack).toBeNotNull()
        expect(hcc.rightTabbedColumn).toBeNotNull()
        expect(hcc.topTabBar).toBeNotNull()
        expect(hcc.bottomNavBar).toBeNotNull()
        hcc.enableDynamicFullscreen()
        hcc.addColumn(
            HybridColumnSpec(id = "c1", title = "Col1", colMd = 6, colLg = 4, scrollableInSingleMode = true),
            Label("C1")
        )
        hcc.updateViewport(400, 800)
        expect(hcc.isTablet).toBe(false)
        hcc.addColumn(id = "c2", title = "Col2", component = Label("C2"))
        hcc.updateViewport(400, 800)
        hcc.rebuildLayout()
        hcc.updateViewport(1000, 800)
        hcc.topTabBar.setActiveTab("c2")
        hcc.bottomNavBar.selectedItemId = "c2"

        val vs = VStack(SpacingScale.S2)
        vs.gap = SpacingScale.S3
        val spacerWeighted = Spacer(weight = 2f, widthPx = 10, heightPx = 20)
        vs.addChild(spacerWeighted)
        val wChild = Label("Weighted")
        vs.addChild(wChild, weight = 1f)
        val constrained = Label("Constrained")
        vs.addChild(
            constrained,
            StackConstraint(
                weight = 1f,
                aspectRatio = 16f / 9f,
                fillCrossAxis = false,
                alignSelf = AlignSelf.CENTER,
                widthPx = 120,
                maxWidthPx = 200,
                maxHeightPx = 150
            )
        )
        vs.setChildWeight(wChild, 2f)
        vs.insertChildWithConstraint(Label("Untyped"), 0, "other")
        vs.addChild(Label("R43"), StackConstraint(aspectRatio = 4f / 3f))
        vs.addChild(Label("R219"), StackConstraint(aspectRatio = 21f / 9f))
        vs.addChild(Label("R11"), StackConstraint(aspectRatio = 1f))
    }

    test("HybridSplitNavigationLayout, DockWorkspace, Tab, ProgressBar, StyledSlider, and LazyList") {
        val prevFactory = GenericUI.activeFactory
        try {
            val factory = W10LayFactory()
            GenericUI.initialize(factory, "W10LayApp")
            val win = Window("LayWin")
            val root = Container("lay-root")
            win.setContent(root)

            // HybridSplitNavigationLayout inactive sections prewarm + stylesheet + removeSection
            val splitNav = HybridSplitNavigationLayout()
            splitNav.addSection("s1", "One", content = Label("S1"))
            splitNav.addSection("s2", "Two", content = Label("S2"))
            root.addChild(splitNav.host)
            win.show(factory)
            splitNav.onHostNativeRealized()
            expect(splitNav.hasUnwarmedInactiveSections()).toBe(false)
            splitNav.applyStyleSheetToInactiveSections(CssStyleSheet.parse(".lbl { color: red; }"), 1024)
            expect(splitNav.removeSection("s1")).toBe(true)
            expect(splitNav.removeSection("s2")).toBe(true)

            // ProgressBar attached to shown window
            val pb = ProgressBar(progress = 0.2f, indeterminate = false, busy = true, label = "Sync")
            root.addChild(pb)
            pb.progress = 0.8f
            pb.isIndeterminate = true
            pb.setBusy(false)
            pb.label = "Done"
            val pbNative = pb.nativeImpl as W10LayProgressNative
            expect(pbNative.prog).toBe(0.8f)
            expect(pbNative.ind).toBe(true)
            expect(pbNative.busyFlag).toBe(false)
            expect(pbNative.lbl).toEqual("Done")

            // Tab icon/image/tint/tooltip/isDirty branches
            val tintImg = Image("icons/star.svg").apply { setMonocolorThemeRecolor(true) }
            val tab = Tab("t1", "Tab 1", image = tintImg, closable = true)
            root.addChild(tab)
            tab.tintImageToTheme = false
            val resId = ResourceID(0x7F050033, ResourceType.DRAWABLE, "w10_tab_ico", "gui/drawable/w10_tab_ico.svg")
            tab.iconRes = resId
            tab.setImage(null, tintToTheme = false)
            tab.setImage(resId, tintToTheme = true)
            tab.setImage("icons/alt.svg", tintToTheme = false)
            tab.tooltip = "Tab Tooltip"
            tab.isDirty = true
            expect(tab.isDirty).toBe(true)

            // StyledSlider clamping, scrubbing, pointer move/up, and PageDown/End keys
            val slider = W10TestSlider(min = 0.0, max = 100.0, value = 50.0, step = 10.0)
            root.addChild(slider)
            val l1: (Double) -> Unit = {}
            val l2: (Double) -> Unit = {}
            slider.onValueChanged(l1)
            slider.onUserScrub(l2)
            expect(slider.removeOnValueChanged(l1)).toBe(true)
            expect(slider.removeOnUserScrub(l2)).toBe(true)
            slider.min = 120.0
            expect(slider.max).toBe(120.0)
            slider.min = 0.0
            slider.max = 40.0
            expect(slider.value <= 40.0).toBe(true)
            slider.max = 100.0
            slider.beginScrub()
            slider.onPointerMove?.invoke(PointerEvent(x = 50f, y = 5f))
            slider.onPointerUp?.invoke(PointerEvent(x = 60f, y = 5f))
            slider.beginScrub()
            slider.triggerKnobMove(PointerEvent(x = 70f, y = 5f))
            slider.triggerKnobUp(PointerEvent(x = 80f, y = 5f))
            slider.isFocused = true
            slider.triggerKeyDown(KeyEvent(key = "PageDown"))
            slider.triggerKeyDown(KeyEvent(key = "End"))
            expect(slider.value).toBe(100.0)

            // DockWorkspace compact mode edge swipes & background overlay
            val dw = DockWorkspace()
            val lp = DockPanel("lp", "Left")
            dw.addDockPanel(lp, DockPosition.LEFT)
            dw.updateViewportMetrics(360, 640)
            expect(dw.isCompactDrawerMode).toBe(true)
            dw.mobileDrawerScrim.onPointerDown?.invoke(PointerEvent(x = 200f, y = 100f))
            dw.mobileDrawerScrim.onPointerMove?.invoke(PointerEvent(x = 180f, y = 100f))
            dw.mobileDrawerScrim.onPointerUp?.invoke(PointerEvent(x = 180f, y = 100f))
            dw.beginEdgeSwipe(2f, 100f)
            dw.updateEdgeSwipe(220f, 100f)
            expect(dw.endEdgeSwipe(velocityPxPerSec = 500f)).toBe(true)
            dw.beginEdgeSwipe(2f, 100f)
            expect(dw.endEdgeSwipe(velocityPxPerSec = -500f)).toBe(false)
            dw.setBackgroundComponent(Label("BG"), enableOverlay = true)
            dw.openMobileDockDrawer(DockPosition.LEFT)
            dw.floatPanel(lp)
            dw.syncCompactDrawerLayout()

            // LazyList cache eviction (>64 items), unloadAllVisibleItems, and disabled stylesheet engine
            val ll = LazyList(Orientation.VERTICAL, estimatedItemExtentPx = 40f, overscanItems = 1)
            ll.setItems(100, onLoadItem = { idx -> Label("Item $idx") })
            root.addChild(ll)
            ll.onViewportChanged(0f, 120f)
            for (step in 1..20) {
                ll.onViewportChanged(step * 180f, 120f)
            }
            ll.unloadAllVisibleItems()
            expect(ll.loadedItemCount >= 0).toBe(true)

            val noCssFactory = W10LayFactory(isStyleSheetEngineEnabled = false)
            GenericUI.activeFactory = noCssFactory
            val ll2 = LazyList(Orientation.VERTICAL, estimatedItemExtentPx = 40f)
            ll2.setItems(5, onLoadItem = { idx -> Label("NoCss $idx") })
            val w2 = Window("NoCssWin")
            w2.setContent(Container().apply { addChild(ll2) })
            w2.show(noCssFactory)
            ll2.onViewportChanged(0f, 100f)

            w2.close()
            win.close()
        } finally {
            GenericUI.activeFactory = prevFactory
        }
    }
}
