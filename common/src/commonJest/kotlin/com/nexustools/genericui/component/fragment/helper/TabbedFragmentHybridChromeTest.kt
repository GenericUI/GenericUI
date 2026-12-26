package com.nexustools.genericui.component.fragment.helper

import com.nexustools.genericui.component.action.Button
import com.nexustools.genericui.component.action.styled.StyledButton
import com.nexustools.genericui.component.fragment.Fragment
import com.nexustools.genericui.component.layout.FlexBox
import com.nexustools.genericui.component.layout.ScrollView
import com.nexustools.genericui.component.layout.styled.StyledContainer
import com.nexustools.genericui.component.lazy.LazyGrid
import com.nexustools.genericui.component.lazy.LazyList
import com.nexustools.genericui.component.shell.Application
import com.nexustools.genericui.component.shell.FragmentApplication
import com.nexustools.genericui.component.shell.Window
import com.nexustools.genericui.component.typography.Label
import com.nexustools.genericui.core.GenericUI
import com.nexustools.genericui.core.NativeFactory
import com.nexustools.genericui.core.NativeImpl
import com.nexustools.genericui.enums.bootstrap.ResponsiveBreakpoint
import com.nexustools.genericui.enums.system.BackendTarget
import com.nexustools.genericui.enums.ui.GlassSurfaceStyle
import com.nexustools.genericui.enums.ui.ObjectFit
import com.nexustools.genericui.enums.ui.Orientation
import com.nexustools.genericui.enums.ui.ThemeMode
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
import com.nexustools.genericui.style.css.CssLength
import com.nexustools.genericui.style.css.PrecompiledStyleSheet
import com.nexustools.genericui.style.css.StyledVisualSpec
import com.nexustools.genericui.style.theme.ThemeConfig
import com.nexustools.genericui.window.TitleBar
import com.nexustools.genericui.window.TitleCapabilities
import com.nexustools.genericui.window.WindowConfiguration
import com.nexustools.knode.jest.dsl.JestSuite
import com.nexustools.knode.jest.dsl.JestSuiteNode
import com.nexustools.knode.jest.dsl.jestSuite

private class HybridSampleTabFragment(title: String) : Fragment() {
    init {
        pageTitle = title
    }
}

private open class HybridStubNativeImpl(val tag: String) : NativeImpl<Any> {
    override val nativeWidget: Any = tag
    override val componentClassPrefix: String = tag
    override var isDisposed: Boolean = false
    private var cls: String = ""
    private var visible: Boolean = true
    private var enabled: Boolean = true
    private var tooltip: String? = null

    var lastGlassStyle: GlassSurfaceStyle = GlassSurfaceStyle.NONE
    var lastGlassCornerRadiusPx: Float? = null
    var lastIsFloatingGlassChrome: Boolean = false
    var glassSyncCalls: Int = 0

    override fun dispose() { isDisposed = true }
    override fun setClass(className: String) { cls = className }
    override fun getClass(): String = cls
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
    override fun setGlassSurfaceAppearance(
        style: GlassSurfaceStyle,
        cornerRadiusPx: Float?,
        isFloatingChrome: Boolean
    ) {
        lastGlassStyle = style
        lastGlassCornerRadiusPx = cornerRadiusPx
        lastIsFloatingGlassChrome = isFloatingChrome
        glassSyncCalls++
    }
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

private open class HybridFakeContainerNativeImpl(prefix: String) : HybridStubNativeImpl(prefix), ContainerNativeImpl<Any> {
    val attachedChildren = mutableListOf<NativeImpl<*>>()
    override fun addChildNative(childImpl: NativeImpl<*>, index: Int) {
        attachedChildren.removeAll { it === childImpl }
        if (index in 0..attachedChildren.size) {
            attachedChildren.add(index, childImpl)
        } else {
            attachedChildren.add(childImpl)
        }
    }
    override fun removeChildNative(childImpl: NativeImpl<*>) {
        attachedChildren.removeAll { it === childImpl }
    }
    override fun clearChildrenNative() {
        attachedChildren.clear()
    }
}

private class HybridFakeStyledContainerNativeImpl(prefix: String) :
    HybridFakeContainerNativeImpl(prefix), StyledContainerNativeImpl<Any> {
    private var visuals: StyledVisualSpec = StyledVisualSpec()
    override fun setStyledVisuals(visuals: StyledVisualSpec) { this.visuals = visuals }
    override fun getStyledVisuals(): StyledVisualSpec = visuals
}

private class HybridFakeStyledComponentNativeImpl(prefix: String) :
    HybridStubNativeImpl(prefix), StyledComponentNativeImpl<Any> {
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

private class HybridFakeScrollViewNativeImpl : HybridFakeContainerNativeImpl("scroll"), ScrollViewNativeImpl<Any> {
    var scrollInsets: EdgeInsets = EdgeInsets.ZERO
    override fun scrollToBottom() {}
    override fun setScrollContentInsets(insets: EdgeInsets) { scrollInsets = insets }
    override fun getScrollContentInsets(): EdgeInsets = scrollInsets
}

private class HybridFakeLazyListNativeImpl : HybridFakeContainerNativeImpl("lazylist"), LazyListNativeImpl<Any> {
    var scrollInsets: EdgeInsets = EdgeInsets.ZERO
    override fun setOrientation(orientation: Orientation) {}
    override fun setItemCount(count: Int, itemFactory: (index: Int) -> NativeImpl<*>) {}
    override fun notifyItemRangeChanged(startIndex: Int, count: Int) {}
    override fun scrollToIndex(index: Int) {}
    override fun setScrollContentInsets(insets: EdgeInsets) { scrollInsets = insets }
    override fun getScrollContentInsets(): EdgeInsets = scrollInsets
}

private class HybridFakeLazyGridNativeImpl : HybridFakeContainerNativeImpl("lazygrid"), LazyGridNativeImpl<Any> {
    var scrollInsets: EdgeInsets = EdgeInsets.ZERO
    override fun setColumns(columns: Int) {}
    override fun setItemCount(count: Int, itemFactory: (index: Int) -> NativeImpl<*>) {}
    override fun scrollToIndex(index: Int) {}
    override fun setScrollContentInsets(insets: EdgeInsets) { scrollInsets = insets }
    override fun getScrollContentInsets(): EdgeInsets = scrollInsets
}

private open class HybridFakeButtonNativeImpl(prefix: String) : HybridStubNativeImpl(prefix), ButtonNativeImpl<Any> {
    private var text: String = ""
    private var icon: String? = null
    override fun setText(text: String) { this.text = text }
    override fun getText(): String = text
    override fun setIcon(icon: String?) { this.icon = icon }
    override fun getIcon(): String? = icon
}

private class HybridFakeStyledButtonNativeImpl(prefix: String) :
    HybridFakeButtonNativeImpl(prefix), StyledButtonNativeImpl<Any> {
    private var base: StyledVisualSpec = StyledVisualSpec()
    private var hover: StyledVisualSpec? = null
    private var focus: StyledVisualSpec? = null
    private var active: StyledVisualSpec? = null
    private var disabled: StyledVisualSpec? = null
    override fun setBaseVisuals(visuals: StyledVisualSpec) { this.base = visuals }
    override fun getBaseVisuals(): StyledVisualSpec = base
    override fun setHoverVisuals(visuals: StyledVisualSpec?) { this.hover = visuals }
    override fun getHoverVisuals(): StyledVisualSpec? = hover
    override fun setFocusVisuals(visuals: StyledVisualSpec?) { this.focus = visuals }
    override fun getFocusVisuals(): StyledVisualSpec? = focus
    override fun setActiveVisuals(visuals: StyledVisualSpec?) { this.active = visuals }
    override fun getActiveVisuals(): StyledVisualSpec? = active
    override fun setDisabledVisuals(visuals: StyledVisualSpec?) { this.disabled = visuals }
    override fun getDisabledVisuals(): StyledVisualSpec? = disabled
}

private class HybridFakeTextNativeImpl : HybridStubNativeImpl("text"), TextNativeImpl<Any> {
    private var text: String = ""
    private var maxLines: Int? = null
    override fun setText(text: String) { this.text = text }
    override fun getText(): String = text
    override fun setMaxLines(maxLines: Int?) { this.maxLines = maxLines }
    override fun getMaxLines(): Int? = maxLines
}

private class HybridFakeImageNativeImpl : HybridStubNativeImpl("img"), ImageNativeImpl<Any> {
    private var sourceUrl: String? = null
    private var placeholderUrl: String? = null
    private var objectFit: ObjectFit = ObjectFit.CONTAIN
    private var tintMode: ImageTintMode = ImageTintMode.NONE
    override fun setSourceUrl(url: String?) { this.sourceUrl = url }
    override fun getSourceUrl(): String? = sourceUrl
    override fun setPlaceholderUrl(url: String?) { this.placeholderUrl = url }
    override fun getPlaceholderUrl(): String? = placeholderUrl
    override fun setFallbackText(fallback: String?) {}
    override fun setObjectFit(fit: ObjectFit) { this.objectFit = fit }
    override fun getObjectFit(): ObjectFit = objectFit
    override fun setTintMode(mode: ImageTintMode) { this.tintMode = mode }
    override fun getTintMode(): ImageTintMode = tintMode
}

private class HybridFakeWindowNativeImpl(
    private val capabilities: TitleCapabilities,
    private val initialNativeWindowSize: Size = Size(1280, 800),
    private val nativeWindowConfiguration: WindowConfiguration? = null
) : HybridFakeContainerNativeImpl("window"), WindowNativeImpl<Any> {
    override val supportsCustomTitleBar: Boolean = capabilities.supportsCustomTitleBar
    override val supportsEmbeddedMenuBarInTitleBar: Boolean = capabilities.supportsEmbeddedMenuBar
    override val supportsMultiWindow: Boolean = true
    override val supportsNavbarMenuBar: Boolean = capabilities.titleBarRendersAsNavbar
    override fun getTitleCapabilities(): TitleCapabilities = capabilities
    override fun getCurrentWindowConfiguration(): WindowConfiguration? = nativeWindowConfiguration

    private var title: String = "GenericUI"
    private var windowSize: Size = initialNativeWindowSize
    var setWindowSizeCalls: Int = 0
    private var windowState: WindowState = WindowState.NORMAL
    private var fullscreen: Boolean = false
    var resizeListener: ((WindowConfiguration) -> Unit)? = null

    override fun setTitle(title: String) { this.title = title }
    override fun getTitle(): String = title
    override fun setWindowSize(size: Size) {
        windowSize = size
        setWindowSizeCalls++
    }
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
    override fun setOnWindowResize(listener: ((WindowConfiguration) -> Unit)?) { resizeListener = listener }
    override fun setOnWindowFocusChanged(listener: ((Boolean) -> Unit)?) {}
    override fun setOnWindowCloseRequested(listener: (() -> Boolean)?) {}
}

private class HybridFakeApplicationNativeImpl : ApplicationNativeImpl<Any> {
    override val nativeApplication: Any = Any()
    override var isDisposed: Boolean = false
    private var themeMode: ThemeMode = ThemeMode.AUTO
    override fun dispose() { isDisposed = true }
    override fun setThemeMode(mode: ThemeMode) { themeMode = mode }
    override fun getThemeMode(): ThemeMode = themeMode
    override fun addStyleSheet(styleSheet: PrecompiledStyleSheet) {}
    override fun removeStyleSheet(styleSheet: PrecompiledStyleSheet) {}
    override fun setThemeConfig(config: ThemeConfig) {}
    override fun runEventLoop(onStarted: () -> Unit) { onStarted() }
    override fun exitApplication(exitCode: Int) {}
}

private class HybridFakeFactory(
    override val backendTarget: BackendTarget,
    override val defaultTitleCapabilities: TitleCapabilities = TitleCapabilities(),
    private val nativeWindowSize: Size = Size(1280, 800),
    private val nativeWindowConfiguration: WindowConfiguration? = null
) : NativeFactory {
    val createdWindows = mutableListOf<HybridFakeWindowNativeImpl>()

    private fun unsupported(): Nothing = throw UnsupportedOperationException("Unused in TabbedFragmentHybridChromeTest")

    override fun createApplication(): ApplicationNativeImpl<*> = HybridFakeApplicationNativeImpl()
    override fun createWindow(): WindowNativeImpl<*> =
        HybridFakeWindowNativeImpl(defaultTitleCapabilities, nativeWindowSize, nativeWindowConfiguration).also {
            createdWindows.add(it)
        }
    override fun createMenuBar(): MenuBarNativeImpl<*> = unsupported()
    override fun createMenu(): MenuNativeImpl<*> = unsupported()
    override fun createMenuItem(checkable: Boolean, radio: Boolean): MenuItemNativeImpl<*> = unsupported()
    override fun createContextMenu(): ContextMenuNativeImpl<*> = object : HybridFakeContainerNativeImpl("ctx"), ContextMenuNativeImpl<Any> {
        override fun showAt(anchor: NativeImpl<*>?, x: Int, y: Int) {}
        override fun hide() {}
    }
    override fun createDockWorkspace(): DockWorkspaceNativeImpl<*> = unsupported()
    override fun createDockArea(): DockAreaNativeImpl<*> = unsupported()
    override fun createDockGroup(): DockGroupNativeImpl<*> = unsupported()
    override fun createDockPanel(): DockPanelNativeImpl<*> = unsupported()
    override fun createDockWindow(): DockWindowNativeImpl<*> = unsupported()
    override fun createToolPalette(): ToolPaletteNativeImpl<*> = unsupported()
    override fun createContainer(classPrefix: String): ContainerNativeImpl<*> = HybridFakeContainerNativeImpl(classPrefix)
    override fun createStyledContainer(classPrefix: String, tagName: String): StyledContainerNativeImpl<*> =
        HybridFakeStyledContainerNativeImpl(classPrefix)
    override fun createStyledComponent(classPrefix: String, tagName: String): StyledComponentNativeImpl<*> =
        HybridFakeStyledComponentNativeImpl(classPrefix)
    override fun createBookContainer(): BookContainerNativeImpl<*> = unsupported()
    override fun createScrollView(): ScrollViewNativeImpl<*> = HybridFakeScrollViewNativeImpl()
    override fun createDivider(): DividerNativeImpl<*> = unsupported()
    override fun createText(tagName: String, classPrefix: String): TextNativeImpl<*> = HybridFakeTextNativeImpl()
    override fun createMarkdownView(): MarkdownViewNativeImpl<*> = unsupported()
    override fun createImage(): ImageNativeImpl<*> = HybridFakeImageNativeImpl()
    override fun createTable(): TableNativeImpl<*> = unsupported()
    override fun createButton(classPrefix: String): ButtonNativeImpl<*> = HybridFakeButtonNativeImpl(classPrefix)
    override fun createStyledButton(classPrefix: String): StyledButtonNativeImpl<*> = HybridFakeStyledButtonNativeImpl(classPrefix)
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
    override fun createLazyList(): LazyListNativeImpl<*> = HybridFakeLazyListNativeImpl()
    override fun createLazyGrid(): LazyGridNativeImpl<*> = HybridFakeLazyGridNativeImpl()
    override fun createTreeView(): TreeViewNativeImpl<*> = unsupported()
    override fun createPermissionManager(): PermissionManagerNativeImpl = unsupported()
    override fun createSystemTray(): SystemTrayNativeImpl = unsupported()
    override fun createNetworkMonitor(): NetworkMonitorNativeImpl = object : NetworkMonitorNativeImpl {
        override var isDisposed: Boolean = false
        override fun dispose() { isDisposed = true }
        override fun isOnline(): Boolean = true
        override fun setOnConnectivityChanged(listener: ((Boolean) -> Unit)?) {}
    }
}

@JestSuite
val tabbedFragmentHybridChromeSuite: JestSuiteNode = jestSuite("TabbedFragmentHybridChromeTest") {
    afterEach {
        GenericUI.resetForTests()
    }

    it("windowConfigurationComputesWidthAndHeightDpFromDensityScale") {
        val phone3x = WindowConfiguration(widthPx = 1080, heightPx = 2400, densityScale = 3.0f)
        expect(phone3x.widthDp).toEqual(360)
        expect(phone3x.heightDp).toEqual(800)

        val tablet2x = WindowConfiguration(widthPx = 1600, heightPx = 2560, densityScale = 2.0f)
        expect(tablet2x.widthDp).toEqual(800)
        expect(tablet2x.heightDp).toEqual(1280)

        val desktop1x = WindowConfiguration(widthPx = 1280, heightPx = 800, densityScale = 1.0f)
        expect(desktop1x.widthDp).toEqual(1280)
        expect(desktop1x.heightDp).toEqual(800)

        // Breakpoint must evaluate against widthDp (not raw widthPx)
        val androidPhone = WindowConfiguration(widthPx = 1080, heightPx = 2400, densityScale = 2.625f)
        expect(androidPhone.widthDp).toEqual(411)
        expect(androidPhone.breakpoint).toEqual(ResponsiveBreakpoint.XS)

        val iosPhone = WindowConfiguration(
            widthPx = 402,
            heightPx = 874,
            smallestScreenWidthDp = 402,
            densityScale = 3.0f,
            widthDp = 402,
            heightDp = 874
        )
        expect(iosPhone.breakpoint).toEqual(ResponsiveBreakpoint.XS)

        val ipadPortrait = WindowConfiguration(
            widthPx = 1024,
            heightPx = 1366,
            smallestScreenWidthDp = 1024,
            densityScale = 2.0f,
            widthDp = 1024,
            heightDp = 1366
        )
        expect(ipadPortrait.breakpoint).toEqual(ResponsiveBreakpoint.LG)
    }

    it("fragmentApplicationWithHybridTabbedFragmentOnMobileNeverDispatches1280x800PreAttachAndResolvesFromNativeConfig") {
        class TrackingHybridTabbedFragment(
            config: TabbedFragmentConfig
        ) : TabbedFragment(config = config) {
            val receivedResizes = mutableListOf<Pair<Int, Int>>()
            val receivedConfigs = mutableListOf<WindowConfiguration>()

            override fun onResize(viewportWidth: Int, viewportHeight: Int) {
                receivedResizes.add(viewportWidth to viewportHeight)
                super.onResize(viewportWidth, viewportHeight)
            }

            override fun onConfigurationChanged(newConfig: WindowConfiguration) {
                receivedConfigs.add(newConfig)
                super.onConfigurationChanged(newConfig)
            }
        }

        val prevFactory = GenericUI.activeFactory
        val prevApp = com.nexustools.genericui.component.shell.Application.current
        try {
            // 1. iOS phone: compact bottom bar with full-width flexShrink=0f & 44x44 flexShrink=0f switcher button
            val iosCfg = WindowConfiguration(
                widthPx = 402,
                heightPx = 874,
                smallestScreenWidthDp = 402,
                densityScale = 3.0f,
                widthDp = 402,
                heightDp = 874
            )
            val iosFactory = HybridFakeFactory(
                backendTarget = BackendTarget.IOS,
                nativeWindowSize = Size(402, 874),
                nativeWindowConfiguration = iosCfg
            )
            GenericUI.activeFactory = iosFactory
            val iosTabbed = TrackingHybridTabbedFragment(
                TabbedFragmentConfig(
                    chromeMode = TabbedChromeMode.HYBRID,
                    chromeStyle = TabbedChromeStyle.CHROMIUM,
                    mobileBreakpointWidthPx = 720
                )
            ).apply {
                openTab("t1", "Home") { HybridSampleTabFragment("Home") }
            }
            val iosApp = FragmentApplication(iosTabbed, title = "iOS App")
            expect(iosTabbed.receivedResizes.isEmpty()).toBe(true)
            expect(iosTabbed.receivedConfigs.isEmpty()).toBe(true)

            iosApp.run(iosFactory)
        expect(iosTabbed.receivedResizes.none { it.first == 1280 && it.second == 800 }).toBe(true)
        expect(iosTabbed.receivedConfigs.none { it.widthPx == 1280 && it.heightPx == 800 }).toBe(true)
        expect(iosTabbed.currentViewportWidthDp).toEqual(402)
        expect(iosTabbed.isCompactHybridChromeActive).toBe(true)
        expect(iosTabbed.resolvedCompactChromePlacement).toEqual(CompactChromePlacement.BOTTOM)
        expect(iosTabbed.compactChromeBarContainer.style.width).toEqual(CssLength.PERCENT_100)
        expect(iosTabbed.compactChromeBarContainer.style.flexShrink).toEqual(0f)
        expect(iosTabbed.compactTabSelectorButton.style.flexShrink).toEqual(0f)
        iosApp.mainWindow.close()

        // 2. Android phone: compact top bar with width=100%, flexShrink=0f, and AUTO honors widthDp
        val androidCfg = WindowConfiguration(
            widthPx = 1080,
            heightPx = 2400,
            smallestScreenWidthDp = 411,
            densityScale = 2.625f
        )
        val androidFactory = HybridFakeFactory(
            backendTarget = BackendTarget.Android,
            nativeWindowSize = Size(1080, 2400),
            nativeWindowConfiguration = androidCfg
        )
        GenericUI.activeFactory = androidFactory
        val androidTabbed = TrackingHybridTabbedFragment(
            TabbedFragmentConfig(
                chromeMode = TabbedChromeMode.HYBRID,
                chromeStyle = TabbedChromeStyle.CHROMIUM,
                mobileBreakpointWidthPx = 720
            )
        ).apply {
            openTab("t1", "Home") { HybridSampleTabFragment("Home") }
        }
        val androidApp = FragmentApplication(androidTabbed, title = "Android App")
        expect(androidTabbed.receivedResizes.isEmpty()).toBe(true)
        expect(androidTabbed.receivedConfigs.isEmpty()).toBe(true)

        androidApp.run(androidFactory)
        expect(androidTabbed.receivedResizes.none { it.first == 1280 && it.second == 800 }).toBe(true)
        expect(androidTabbed.receivedConfigs.none { it.widthPx == 1280 && it.heightPx == 800 }).toBe(true)
        expect(androidTabbed.currentViewportWidthDp).toEqual(411)
        expect(androidTabbed.isCompactHybridChromeActive).toBe(true)
        expect(androidTabbed.resolvedCompactChromePlacement).toEqual(CompactChromePlacement.TOP)
        expect(androidTabbed.compactChromeBarContainer.style.width).toEqual(CssLength.PERCENT_100)
        expect(androidTabbed.compactChromeBarContainer.style.flexShrink).toEqual(0f)

        // AUTO mode evaluates widthDp (411 < 720) rather than widthPx (1080 >= 720)
        androidTabbed.chromeModeOverride = TabbedChromeMode.AUTO
        expect(androidTabbed.resolvedChromeMode).toEqual(TabbedChromeMode.MOBILE_SWITCHER_PILL)
        androidApp.mainWindow.close()

        // 3. iPadOS: wide native configuration resolves expanded DESKTOP_BROWSER_TABS without pre-attach 1280x800
        val ipadCfg = WindowConfiguration(
            widthPx = 1024,
            heightPx = 1366,
            smallestScreenWidthDp = 1024,
            densityScale = 2.0f,
            widthDp = 1024,
            heightDp = 1366
        )
        val ipadFactory = HybridFakeFactory(
            backendTarget = BackendTarget.IPadOS,
            nativeWindowSize = Size(1024, 1366),
            nativeWindowConfiguration = ipadCfg
        )
        GenericUI.activeFactory = ipadFactory
        val ipadTabbed = TrackingHybridTabbedFragment(
            TabbedFragmentConfig(
                chromeMode = TabbedChromeMode.HYBRID,
                chromeStyle = TabbedChromeStyle.CHROMIUM,
                mobileBreakpointWidthPx = 720
            )
        ).apply {
            openTab("t1", "Home") { HybridSampleTabFragment("Home") }
        }
        val ipadApp = FragmentApplication(ipadTabbed, title = "iPad App")
        expect(ipadTabbed.receivedResizes.isEmpty()).toBe(true)
        expect(ipadTabbed.receivedConfigs.isEmpty()).toBe(true)

            ipadApp.run(ipadFactory)
            expect(ipadTabbed.receivedResizes.none { it.first == 1280 && it.second == 800 }).toBe(true)
            expect(ipadTabbed.receivedConfigs.none { it.widthPx == 1280 && it.heightPx == 800 }).toBe(true)
            expect(ipadTabbed.currentViewportWidthDp).toEqual(1024)
            expect(ipadTabbed.isCompactHybridChromeActive).toBe(false)
            expect(ipadTabbed.resolvedChromeMode).toEqual(TabbedChromeMode.DESKTOP_BROWSER_TABS)
            ipadApp.mainWindow.close()
        } finally {
            com.nexustools.genericui.component.shell.Application.current = prevApp
            GenericUI.activeFactory = prevFactory
        }
    }

    it("abstractComponentGlassSurfaceAndScrollContentInsetsSyncOnMountAndMutation") {
        val prevFactory = GenericUI.activeFactory
        val factory = HybridFakeFactory(backendTarget = BackendTarget.IOS)
        GenericUI.activeFactory = factory
        try {

        val window = Window(title = "GlassScrollWin")
        val glassBox = StyledContainer().apply {
            glassSurfaceStyle = GlassSurfaceStyle.REGULAR
            glassSurfaceCornerRadiusPx = 24f
            isFloatingGlassChrome = true
        }
        val scroll = ScrollView().apply {
            scrollContentInsets = EdgeInsets(top = 56, right = 0, bottom = 84, left = 0)
        }
        val lazyList = LazyList().apply {
            scrollContentInsets = EdgeInsets(top = 48, right = 0, bottom = 72, left = 0)
        }
        val lazyGrid = LazyGrid().apply {
            scrollContentInsets = EdgeInsets(top = 40, right = 0, bottom = 64, left = 0)
        }

        val root = FlexBox().apply {
            addChild(glassBox)
            addChild(scroll)
            addChild(lazyList)
            addChild(lazyGrid)
        }
        window.setContent(root)
        window.show(factory)

        val glassNative = glassBox.nativeImpl as HybridFakeStyledContainerNativeImpl
        expect(glassNative.lastGlassStyle).toEqual(GlassSurfaceStyle.REGULAR)
        expect(glassNative.lastGlassCornerRadiusPx).toEqual(24f)
        expect(glassNative.lastIsFloatingGlassChrome).toBe(true)

        glassBox.glassSurfaceStyle = GlassSurfaceStyle.CLEAR
        glassBox.glassSurfaceCornerRadiusPx = 16f
        glassBox.isFloatingGlassChrome = false
        expect(glassNative.lastGlassStyle).toEqual(GlassSurfaceStyle.CLEAR)
        expect(glassNative.lastGlassCornerRadiusPx).toEqual(16f)
        expect(glassNative.lastIsFloatingGlassChrome).toBe(false)

        val scrollNative = scroll.nativeImpl as HybridFakeScrollViewNativeImpl
        expect(scrollNative.getScrollContentInsets()).toEqual(EdgeInsets(top = 56, right = 0, bottom = 84, left = 0))
        scroll.scrollContentInsets = EdgeInsets(top = 12, right = 0, bottom = 92, left = 0)
        expect(scrollNative.getScrollContentInsets()).toEqual(EdgeInsets(top = 12, right = 0, bottom = 92, left = 0))

        val listNative = lazyList.nativeImpl as HybridFakeLazyListNativeImpl
        expect(listNative.getScrollContentInsets()).toEqual(EdgeInsets(top = 48, right = 0, bottom = 72, left = 0))
        val gridNative = lazyGrid.nativeImpl as HybridFakeLazyGridNativeImpl
        expect(gridNative.getScrollContentInsets()).toEqual(EdgeInsets(top = 40, right = 0, bottom = 64, left = 0))

        window.close()
        } finally {
            GenericUI.activeFactory = prevFactory
        }
    }

    it("windowOnMobileReadsNativeSizeUnlessExplicitSizeSpecified") {
        val prevFactory = GenericUI.activeFactory
        val iosFactory = HybridFakeFactory(
            backendTarget = BackendTarget.IOS,
            nativeWindowSize = Size(390, 844)
        )
        GenericUI.activeFactory = iosFactory
        try {
            val defaultMobileWindow = Window(title = "MobileDefault")
            defaultMobileWindow.setContent(FlexBox())
            defaultMobileWindow.show(iosFactory)
            val defaultWinImpl = iosFactory.createdWindows.last()
            expect(defaultWinImpl.setWindowSizeCalls).toEqual(0)
            expect(defaultMobileWindow.getWindowSize()).toEqual(Size(390, 844))
            defaultMobileWindow.close()

            val explicitMobileWindow = Window(title = "MobileExplicit", initialSize = Size(500, 900))
            explicitMobileWindow.setContent(FlexBox())
            explicitMobileWindow.show(iosFactory)
            val explicitWinImpl = iosFactory.createdWindows.last()
            expect(explicitWinImpl.setWindowSizeCalls).toEqual(1)
            expect(explicitMobileWindow.getWindowSize()).toEqual(Size(500, 900))
            explicitMobileWindow.close()
        } finally {
            GenericUI.activeFactory = prevFactory
        }
    }

    it("hybridModeIosDefaultsCollapsedBottomFloatingLiquidGlassAndExpandsWhenWide") {
        val prevFactory = GenericUI.activeFactory
        val iosFactory = HybridFakeFactory(
            backendTarget = BackendTarget.IOS,
            nativeWindowSize = Size(390, 844)
        )
        GenericUI.activeFactory = iosFactory
        try {

        val tabbed = TabbedFragment(
            config = TabbedFragmentConfig(
                chromeMode = TabbedChromeMode.HYBRID,
                chromeStyle = TabbedChromeStyle.CHROMIUM,
                mobileBreakpointWidthPx = 720
            )
        )
        tabbed.openTab("t1", "Home", "https://example.com") { HybridSampleTabFragment("Home") }
        tabbed.openTab("t2", "Docs", "https://docs.example.com") { HybridSampleTabFragment("Docs") }
        tabbed.setTabNavbar(FlexBox().apply { addChild(Label("DesktopNav")) })

        val leadingBtn = Button("Back")
        val urlPill = Label("example.com")
        val trailingBtn = Button("Menu")
        tabbed.setCompactTabNavbar(leading = leadingBtn, center = urlPill, trailing = trailingBtn)

        // Pre-mount on iOS: collapsed with BOTTOM placement
        expect(tabbed.isCompactHybridChromeActive).toBe(true)
        expect(tabbed.resolvedChromeMode).toEqual(TabbedChromeMode.HYBRID)
        expect(tabbed.resolvedCompactChromePlacement).toEqual(CompactChromePlacement.BOTTOM)
        expect(tabbed.compactChromeBarContainer.isVisible).toBe(true)
        expect(tabbed.headerSlotContainer.isVisible).toBe(false)
        expect(tabbed.mobileHeaderBarContainer.isVisible).toBe(false)
        expect(tabbed.tabNavbarSlotContainer.isVisible).toBe(false)
        expect(tabbed.compactChromeBarContainer.isFloatingGlassChrome).toBe(true)
        expect(tabbed.compactChromeBarContainer.style.backgroundColor).toEqual(RgbaColor.TRANSPARENT)

        // Placed after stageContainer in rootContainer
        expect(tabbed.children.indexOf(tabbed.compactChromeBarContainer) > tabbed.children.indexOf(tabbed.stageContainer)).toBe(true)

        // 44x44 Liquid Glass icon button
        expect(tabbed.compactTabSelectorButton.glassSurfaceStyle).toEqual(GlassSurfaceStyle.REGULAR)
        expect(tabbed.compactTabSelectorButton.glassSurfaceCornerRadiusPx).toEqual(999f)
        expect(tabbed.compactTabSelectorButton.isFloatingGlassChrome).toBe(true)
        expect(tabbed.compactTabSelectorButton.style.width?.resolvePx()?.toInt()).toEqual(44)
        expect(tabbed.compactTabSelectorButton.style.height?.resolvePx()?.toInt()).toEqual(44)
        expect(tabbed.compactTabSelectorButton.text).toEqual("")
        expect(tabbed.compactTabSelectorButton.image?.sourceUrl?.startsWith("data:image/svg+xml")).toBe(true)

        // Switching to wide dp expands to DESKTOP_BROWSER_TABS and fires onChromeModeChanged
        val modeChanges = mutableListOf<Pair<Boolean, CompactChromePlacement>>()
        tabbed.onChromeModeChanged = { isCompact, placement -> modeChanges.add(isCompact to placement) }

        tabbed.onConfigurationChanged(WindowConfiguration(widthPx = 2400, heightPx = 1200, densityScale = 3.0f))
        expect(tabbed.currentViewportWidthDp).toEqual(800)
        expect(tabbed.isCompactHybridChromeActive).toBe(false)
        expect(tabbed.resolvedChromeMode).toEqual(TabbedChromeMode.DESKTOP_BROWSER_TABS)
        expect(tabbed.compactChromeBarContainer.isVisible).toBe(false)
        expect(tabbed.headerSlotContainer.isVisible).toBe(true)
        expect(tabbed.desktopTabStripContainer.isVisible).toBe(true)
        expect(tabbed.tabNavbarSlotContainer.isVisible).toBe(true)
        expect(modeChanges).toEqual(listOf(false to CompactChromePlacement.BOTTOM))

        tabbed.dispose()
        } finally {
            GenericUI.activeFactory = prevFactory
        }
    }

    it("hybridModeAndroidFoldableTransitionsBetweenTopBadgeBarAndExpandedDesktopTabs") {
        val prevFactory = GenericUI.activeFactory
        val androidFactory = HybridFakeFactory(
            backendTarget = BackendTarget.Android,
            nativeWindowSize = Size(1080, 2400)
        )
        GenericUI.activeFactory = androidFactory
        try {

        val tabbed = TabbedFragment(
            config = TabbedFragmentConfig(
                chromeMode = TabbedChromeMode.HYBRID,
                chromeStyle = TabbedChromeStyle.CHROMIUM,
                mobileBreakpointWidthPx = 720
            )
        )
        tabbed.openTab("a", "One") { HybridSampleTabFragment("One") }
        tabbed.openTab("b", "Two") { HybridSampleTabFragment("Two") }
        tabbed.setTabNavbar(FlexBox().apply { addChild(Label("Url")) })
        tabbed.setCompactTabNavbar(center = Label("CompactUrl"))

        // High-DPI phone: 1080px / 3.0 = 360dp (< 720) -> collapsed TOP
        tabbed.onConfigurationChanged(WindowConfiguration(widthPx = 1080, heightPx = 2400, densityScale = 3.0f))
        expect(tabbed.currentViewportWidthDp).toEqual(360)
        expect(tabbed.isCompactHybridChromeActive).toBe(true)
        expect(tabbed.resolvedCompactChromePlacement).toEqual(CompactChromePlacement.TOP)
        expect(tabbed.children.indexOf(tabbed.compactChromeBarContainer)).toEqual(0)
        expect(tabbed.headerSlotContainer.isVisible).toBe(false)
        expect(tabbed.tabNavbarSlotContainer.isVisible).toBe(false)

        // 24x24 outlined [N] badge inside 40x40 touch wrapper
        expect(tabbed.compactTabSelectorButton.text).toEqual("2")
        expect(tabbed.compactTabSelectorButton.image).toBeNull()
        expect(tabbed.compactTabSelectorButton.glassSurfaceStyle).toEqual(GlassSurfaceStyle.NONE)
        expect(tabbed.compactTabSelectorButton.style.width?.resolvePx()?.toInt()).toEqual(24)
        expect(tabbed.compactTabSelectorButton.style.height?.resolvePx()?.toInt()).toEqual(24)
        expect(tabbed.compactTabSelectorButton.parent?.style?.width?.resolvePx()?.toInt()).toEqual(40)
        expect(tabbed.compactTabSelectorButton.parent?.style?.height?.resolvePx()?.toInt()).toEqual(40)

        // Open overview while collapsed, then unfold foldable to 840dp -> auto-closes overview and expands
        tabbed.compactTabSelectorButton.triggerClick()
        expect(tabbed.isMobileTabOverviewOpen).toBe(true)
        expect(tabbed.mobileTabOverviewContainer.isVisible).toBe(true)

        tabbed.onConfigurationChanged(WindowConfiguration(widthPx = 2520, heightPx = 2200, densityScale = 3.0f))
        expect(tabbed.currentViewportWidthDp).toEqual(840)
        expect(tabbed.isCompactHybridChromeActive).toBe(false)
        expect(tabbed.resolvedChromeMode).toEqual(TabbedChromeMode.DESKTOP_BROWSER_TABS)
        expect(tabbed.isMobileTabOverviewOpen).toBe(false)
        expect(tabbed.mobileTabOverviewContainer.isVisible).toBe(false)
        expect(tabbed.stageContainer.isVisible).toBe(true)
        expect(tabbed.compactChromeBarContainer.isVisible).toBe(false)
        expect(tabbed.headerSlotContainer.isVisible).toBe(true)
        expect(tabbed.tabNavbarSlotContainer.isVisible).toBe(true)

        tabbed.dispose()
        } finally {
            GenericUI.activeFactory = prevFactory
        }
    }

    it("hybridModeIpadosAndDesktopDefaultsExpandedAndSupportsExplicitPlacementOverrides") {
        val prevFactory = GenericUI.activeFactory
        val ipadFactory = HybridFakeFactory(
            backendTarget = BackendTarget.IPadOS,
            nativeWindowSize = Size(1024, 1366)
        )
        GenericUI.activeFactory = ipadFactory
        try {

        val ipadTabbed = TabbedFragment(
            config = TabbedFragmentConfig(
                chromeMode = TabbedChromeMode.HYBRID,
                chromeStyle = TabbedChromeStyle.CHROMIUM,
                mobileBreakpointWidthPx = 720
            )
        )
        ipadTabbed.openTab("i1", "iPad") { HybridSampleTabFragment("iPad") }
        // iPadOS expanded by default when currentViewportWidthDp == null
        expect(ipadTabbed.isCompactHybridChromeActive).toBe(false)
        expect(ipadTabbed.resolvedChromeMode).toEqual(TabbedChromeMode.DESKTOP_BROWSER_TABS)

        // Stage Manager / Slide Over narrow width collapses to BOTTOM on iPadOS
        ipadTabbed.onConfigurationChanged(WindowConfiguration(widthPx = 750, heightPx = 1366, densityScale = 2.0f))
        expect(ipadTabbed.currentViewportWidthDp).toEqual(375)
        expect(ipadTabbed.isCompactHybridChromeActive).toBe(true)
        expect(ipadTabbed.resolvedCompactChromePlacement).toEqual(CompactChromePlacement.BOTTOM)
        ipadTabbed.dispose()

        // Desktop resize updates currentViewportWidthDp and collapses when narrow
        GenericUI.activeFactory = HybridFakeFactory(backendTarget = BackendTarget.MacOS)
        val desktopTabbed = TabbedFragment(
            config = TabbedFragmentConfig(
                chromeMode = TabbedChromeMode.HYBRID,
                chromeStyle = TabbedChromeStyle.CHROMIUM,
                compactChromePlacement = CompactChromePlacement.BOTTOM
            )
        )
        desktopTabbed.openTab("d1", "Desktop") { HybridSampleTabFragment("Desktop") }
        expect(desktopTabbed.isCompactHybridChromeActive).toBe(false)
        desktopTabbed.onResize(540, 800)
        expect(desktopTabbed.currentViewportWidthDp).toEqual(540)
        expect(desktopTabbed.isCompactHybridChromeActive).toBe(true)
        expect(desktopTabbed.resolvedCompactChromePlacement).toEqual(CompactChromePlacement.BOTTOM)
        desktopTabbed.dispose()
        } finally {
            GenericUI.activeFactory = prevFactory
        }
    }

    it("appleLiquidGlassAppliesToNonTitleBarChromiumChromeAndRespectsOptOut") {
        val prevFactory = GenericUI.activeFactory
        val macFactory = HybridFakeFactory(
            backendTarget = BackendTarget.MacOS,
            defaultTitleCapabilities = TitleCapabilities(
                isSupported = false,
                supportsCustomTitleBar = false,
                supportsCustomComponents = false
            )
        )
        GenericUI.activeFactory = macFactory
        try {

        val tabbed = TabbedFragment(
            config = TabbedFragmentConfig(
                chromeMode = TabbedChromeMode.HYBRID,
                chromeStyle = TabbedChromeStyle.CHROMIUM,
                glassChromeOnApple = true
            )
        )
        tabbed.openTab("m1", "Tab 1", selectImmediately = true) { HybridSampleTabFragment("Tab 1") }
        tabbed.setTabNavbar(FlexBox().apply { addChild(Label("AddressBar")) })

        expect(tabbed.headerSlotContainer.glassSurfaceStyle).toEqual(GlassSurfaceStyle.REGULAR)
        expect(tabbed.headerSlotContainer.isFloatingGlassChrome).toBe(true)
        expect(tabbed.desktopTabStripContainer.glassSurfaceStyle).toEqual(GlassSurfaceStyle.REGULAR)
        expect(tabbed.desktopTabStripContainer.isFloatingGlassChrome).toBe(true)
        expect(tabbed.desktopTabStripContainer.style.backgroundColor).toEqual(RgbaColor.TRANSPARENT)
        expect(tabbed.tabNavbarSlotContainer.glassSurfaceStyle).toEqual(GlassSurfaceStyle.REGULAR)
        expect(tabbed.tabNavbarSlotContainer.isFloatingGlassChrome).toBe(true)
        val activeTab = tabbed.desktopTabStripContainer.children.filterIsInstance<StyledContainer>()
            .single { it.hasClass("gui-tab-item--active") }
        expect((tabbed.tabNavbarSlotContainer.style.backgroundColor?.a ?: 255) < 255).toBe(true)
        expect(tabbed.tabNavbarSlotContainer.style.backgroundColor).toEqual(activeTab.style.backgroundColor)
        expect((activeTab.style.backgroundColor?.a ?: 255) < 255).toBe(true)
        tabbed.dispose()

        // Opt-out via glassChromeOnApple = false keeps opaque non-glass surfaces
        val noGlassTabbed = TabbedFragment(
            config = TabbedFragmentConfig(
                chromeMode = TabbedChromeMode.HYBRID,
                chromeStyle = TabbedChromeStyle.CHROMIUM,
                glassChromeOnApple = false
            )
        )
        noGlassTabbed.openTab("m2", "Tab 2", selectImmediately = true) { HybridSampleTabFragment("Tab 2") }
        noGlassTabbed.setTabNavbar(FlexBox().apply { addChild(Label("AddressBar")) })
        expect(noGlassTabbed.desktopTabStripContainer.glassSurfaceStyle).toEqual(GlassSurfaceStyle.NONE)
        expect(noGlassTabbed.desktopTabStripContainer.isFloatingGlassChrome).toBe(false)
        expect(noGlassTabbed.tabNavbarSlotContainer.glassSurfaceStyle).toEqual(GlassSurfaceStyle.NONE)
        expect(noGlassTabbed.tabNavbarSlotContainer.style.backgroundColor?.a).toEqual(255)
        noGlassTabbed.dispose()
        } finally {
            GenericUI.activeFactory = prevFactory
        }
    }

    it("themedChromiumOverviewSupportsScrollViewCardsNewTabCloseAndDone") {
        val prevFactory = GenericUI.activeFactory
        val iosFactory = HybridFakeFactory(
            backendTarget = BackendTarget.IOS,
            nativeWindowSize = Size(390, 844)
        )
        GenericUI.activeFactory = iosFactory
        try {

        val tabbed = TabbedFragment(
            config = TabbedFragmentConfig(
                chromeMode = TabbedChromeMode.HYBRID,
                chromeStyle = TabbedChromeStyle.CHROMIUM,
                showNewTabButton = true
            )
        )
        tabbed.openTab("t1", "Alpha", subtitle = "alpha.dev", selectImmediately = true) { HybridSampleTabFragment("Alpha") }
        tabbed.openTab("t2", "Beta", subtitle = "beta.dev", selectImmediately = false) { HybridSampleTabFragment("Beta") }
        tabbed.onNewTabRequested = {
            TabItemSpec("t3", "Gamma", subtitle = "gamma.dev", fragmentFactory = { HybridSampleTabFragment("Gamma") })
        }

        tabbed.openMobileTabOverview()
        expect(tabbed.isMobileTabOverviewOpen).toBe(true)
        expect(tabbed.mobileTabOverviewContainer.isVisible).toBe(true)
        expect(tabbed.stageContainer.isVisible).toBe(false)

        val headerLabels = mutableListOf<Label>()
        val headerButtons = mutableListOf<StyledButton>()
        val scrollViews = mutableListOf<ScrollView>()
        val cards = mutableListOf<StyledContainer>()

        fun collect(node: com.nexustools.genericui.core.AbstractComponent) {
            when (node) {
                is ScrollView -> scrollViews.add(node)
                is StyledContainer -> if (node.hasClass("gui-tab-overview-card")) cards.add(node)
                is StyledButton -> headerButtons.add(node)
                is Label -> headerLabels.add(node)
            }
            if (node is com.nexustools.genericui.core.AbstractContainer) {
                for (c in node.children) collect(c)
            }
        }
        collect(tabbed.mobileTabOverviewContainer)

        expect(scrollViews.size).toEqual(1)
        expect(cards.size).toEqual(2)
        expect(headerLabels.any { it.text == "2 Tabs" }).toBe(true)
        expect(headerButtons.any { it.text == "+ New Tab" }).toBe(true)
        expect(headerButtons.any { it.text == "Done" }).toBe(true)

        // Tap second card to select tab "t2" and close overview
        cards[1].triggerClick()
        expect(tabbed.activeTabId).toEqual("t2")
        expect(tabbed.isMobileTabOverviewOpen).toBe(false)
        expect(tabbed.stageContainer.isVisible).toBe(true)

        // Re-open overview and tap Done to close
        tabbed.openMobileTabOverview()
        val doneBtn = tabbed.mobileTabOverviewContainer.children
            .filterIsInstance<FlexBox>()
            .flatMap { it.children }
            .filterIsInstance<FlexBox>()
            .flatMap { it.children }
            .filterIsInstance<StyledButton>()
            .single { it.text == "Done" }
        doneBtn.triggerClick()
        expect(tabbed.isMobileTabOverviewOpen).toBe(false)

        // Re-open overview and tap + New Tab
        tabbed.openMobileTabOverview()
        val newBtn = tabbed.mobileTabOverviewContainer.children
            .filterIsInstance<FlexBox>()
            .flatMap { it.children }
            .filterIsInstance<FlexBox>()
            .flatMap { it.children }
            .filterIsInstance<StyledButton>()
            .single { it.text == "+ New Tab" }
        newBtn.triggerClick()
        expect(tabbed.tabCount).toEqual(3)
        expect(tabbed.activeTabId).toEqual("t3")
        expect(tabbed.isMobileTabOverviewOpen).toBe(false)

        tabbed.dispose()
        } finally {
            GenericUI.activeFactory = prevFactory
        }
    }
}
