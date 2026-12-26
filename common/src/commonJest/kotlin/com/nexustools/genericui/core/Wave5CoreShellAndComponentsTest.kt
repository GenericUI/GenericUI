package com.nexustools.genericui.core

import com.nexustools.genericui.component.action.Button
import com.nexustools.genericui.component.composite.Composite
import com.nexustools.genericui.component.dialog.DialogWindow
import com.nexustools.genericui.component.fragment.Fragment
import com.nexustools.genericui.component.fragment.FragmentBundle
import com.nexustools.genericui.component.fragment.FragmentRegistry
import com.nexustools.genericui.component.layout.Container
import com.nexustools.genericui.component.layout.SplitPaneLayout
import com.nexustools.genericui.component.media.Image
import com.nexustools.genericui.component.shell.Application
import com.nexustools.genericui.component.shell.Window
import com.nexustools.genericui.component.tabs.TabContainer
import com.nexustools.genericui.component.tabs.TabPosition
import com.nexustools.genericui.component.typography.Label
import com.nexustools.genericui.enums.bootstrap.BootstrapSize
import com.nexustools.genericui.enums.bootstrap.BootstrapType
import com.nexustools.genericui.enums.dialog.DialogPresentationStyle
import com.nexustools.genericui.enums.dock.DockPosition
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
import com.nexustools.genericui.style.policy.StyleEngineMode
import com.nexustools.genericui.style.theme.ThemeConfig
import com.nexustools.genericui.window.TitleBar
import com.nexustools.genericui.window.WindowChromeRole
import com.nexustools.genericui.window.WindowConfiguration
import com.nexustools.knode.jest.dsl.JestSuite
import com.nexustools.knode.jest.dsl.JestSuiteNode
import com.nexustools.knode.jest.dsl.jestSuite

private class W5FragA : Fragment() {
    init { pageTitle = "FragA" }
}

private class W5FragB : Fragment() {
    init { pageTitle = "FragB" }
}

private open class W5BaseNative(val prefix: String) : NativeImpl<Any> {
    override val nativeWidget: Any = prefix
    override val componentClassPrefix: String = prefix
    override var isDisposed: Boolean = false
    private var className = ""
    private var visible = true
    private var enabled = true
    private var hovered = false
    private var focused = false
    private var activePressed = false
    private var focusable = true
    private var tooltip: String? = null
    val attrs = linkedMapOf<String, String>()
    var styleAppliedCount = 0

    override fun dispose() { isDisposed = true }
    override fun setClass(className: String) { this.className = className }
    override fun getClass(): String = className
    override fun addClass(className: String) { this.className = "${this.className} $className".trim() }
    override fun removeClass(className: String) {}
    override fun hasClass(className: String): Boolean = className in this.className.split(' ')
    override fun setVisible(visible: Boolean) { this.visible = visible }
    override fun isVisible(): Boolean = visible
    override fun setEnabled(enabled: Boolean) { this.enabled = enabled }
    override fun isEnabled(): Boolean = enabled
    override fun setHoveredState(hovered: Boolean) { this.hovered = hovered }
    override fun isHoveredState(): Boolean = hovered
    override fun setFocusedState(focused: Boolean) { this.focused = focused }
    override fun isFocusedState(): Boolean = focused
    override fun setActivePressedState(activePressed: Boolean) { this.activePressed = activePressed }
    override fun isActivePressedState(): Boolean = activePressed
    override fun setFocusable(focusable: Boolean) { this.focusable = focusable }
    override fun isFocusable(): Boolean = focusable
    override fun setTooltipText(tooltip: String?) { this.tooltip = tooltip }
    override fun getTooltipText(): String? = tooltip
    override fun setAttribute(name: String, value: String?) {
        if (value == null) attrs.remove(name) else attrs[name] = value
    }
    override fun getBounds(): Rect = Rect(0, 0, 320, 200)
    override fun applyComputedStyle(style: ComputedStyle) { styleAppliedCount++ }
    override fun setOnClick(listener: (() -> Unit)?) {}
    override fun setOnDoubleClick(listener: (() -> Unit)?) {}
    override fun setOnContextMenu(listener: ((PointerEvent) -> Unit)?) {}
    override fun setOnPointerDown(listener: ((PointerEvent) -> Unit)?) {}
    override fun setOnPointerMove(listener: ((PointerEvent) -> Unit)?) {}
    override fun setOnPointerUp(listener: ((PointerEvent) -> Unit)?) {}
    override fun setOnPointerEnter(listener: ((PointerEvent) -> Unit)?) {}
    override fun setOnPointerLeave(listener: ((PointerEvent) -> Unit)?) {}
    override fun setOnWheel(listener: ((WheelEvent) -> Unit)?) {}
    override fun setOnKeyDown(listener: ((KeyEvent) -> Unit)?) {}
    override fun setOnKeyUp(listener: ((KeyEvent) -> Unit)?) {}
}

private open class W5ContainerNative(prefix: String) : W5BaseNative(prefix), ContainerNativeImpl<Any> {
    val children = mutableListOf<NativeImpl<*>>()
    override fun addChildNative(childImpl: NativeImpl<*>, index: Int) {
        children.removeAll { it === childImpl }
        if (index in 0..children.size) children.add(index, childImpl) else children.add(childImpl)
    }
    override fun removeChildNative(childImpl: NativeImpl<*>) { children.removeAll { it === childImpl } }
    override fun clearChildrenNative() { children.clear() }
}

private class W5StyledContainerNative(prefix: String) : W5ContainerNative(prefix), StyledContainerNativeImpl<Any> {
    private var visuals = com.nexustools.genericui.style.css.StyledVisualSpec()
    override fun setStyledVisuals(visuals: com.nexustools.genericui.style.css.StyledVisualSpec) { this.visuals = visuals }
    override fun getStyledVisuals(): com.nexustools.genericui.style.css.StyledVisualSpec = visuals
}

private class W5ButtonNative(prefix: String) : W5BaseNative(prefix), ButtonNativeImpl<Any> {
    private var text = ""
    private var icon: String? = null
    override fun setText(text: String) { this.text = text }
    override fun getText(): String = text
    override fun setIcon(icon: String?) { this.icon = icon }
    override fun getIcon(): String? = icon
}

private class W5TextNative : W5BaseNative("text"), TextNativeImpl<Any> {
    private var text = ""
    private var maxLines: Int? = null
    override fun setText(text: String) { this.text = text }
    override fun getText(): String = text
    override fun setMaxLines(maxLines: Int?) { this.maxLines = maxLines }
    override fun getMaxLines(): Int? = maxLines
}

private class W5ImageNative : W5BaseNative("img"), ImageNativeImpl<Any> {
    private var src: String? = null
    private var placeholder: String? = null
    private var fit = com.nexustools.genericui.enums.ui.ObjectFit.CONTAIN
    private var tintMode = ImageTintMode.NONE
    override fun setSourceUrl(url: String?) { src = url }
    override fun getSourceUrl(): String? = src
    override fun setPlaceholderUrl(url: String?) { placeholder = url }
    override fun getPlaceholderUrl(): String? = placeholder
    override fun setAntialiasing(enabled: Boolean) {}
    override fun isAntialiasing(): Boolean = true
    override fun isLoading(): Boolean = false
    override fun setFallbackText(fallback: String?) {}
    override fun setObjectFit(fit: com.nexustools.genericui.enums.ui.ObjectFit) { this.fit = fit }
    override fun getObjectFit(): com.nexustools.genericui.enums.ui.ObjectFit = fit
    override fun setTintColor(color: RgbaColor?) {}
    override fun getTintColor(): RgbaColor? = null
    override fun setTintMode(mode: ImageTintMode) { tintMode = mode }
    override fun getTintMode(): ImageTintMode = tintMode
    override fun setOnLoad(listener: (() -> Unit)?) {}
    override fun setOnError(listener: (() -> Unit)?) {}
}

private class W5TabNative(private val closableFlag: Boolean) : W5ContainerNative("tab"), TabNativeImpl<Any> {
    private var tabIdVal = ""
    private var title = ""
    private var badge: String? = null
    private var icon: String? = null
    private var selected = false
    private var closeable = closableFlag
    private var dirty = false
    private var pinned = false
    private var editable = false
    override fun setTabIdNative(id: String) { tabIdVal = id }
    override fun setTitleNative(title: String) { this.title = title }
    override fun setIconNative(icon: String?) { this.icon = icon }
    override fun setTooltipNative(tooltip: String?) { setTooltipText(tooltip) }
    override fun setClosableNative(closable: Boolean) { this.closeable = closable }
    override fun setDirtyNative(dirty: Boolean) { this.dirty = dirty }
    override fun setPinnedNative(pinned: Boolean) { this.pinned = pinned }
    override fun setEditableNative(editable: Boolean) { this.editable = editable }
    override fun setBadgeNative(badgeText: String?, variantCss: String?) { this.badge = badgeText }
    override fun setSelectedNative(selected: Boolean) { this.selected = selected }
    override fun setCustomHeaderComponentNative(customImpl: NativeImpl<*>?) {}
    override fun setOnCloseClicked(listener: (() -> Unit)?) {}
    override fun setOnTitleEdited(listener: ((String) -> Unit)?) {}
}

private class W5TabContainerNative : W5BaseNative("tabs"), TabContainerNativeImpl<Any> {
    val children = mutableListOf<NativeImpl<*>>()
    var selectedIdx = 0
    override fun addChildNative(childImpl: NativeImpl<*>, index: Int) { children.add(childImpl) }
    override fun removeChildNative(childImpl: NativeImpl<*>) { children.remove(childImpl) }
    override fun clearChildrenNative() { children.clear() }
    override fun addTabNative(tabImpl: TabNativeImpl<*>, contentImpl: NativeImpl<*>, index: Int) {}
    override fun addTabNative(title: String, contentImpl: NativeImpl<*>, index: Int) {}
    override fun addButtonTabNative(tabImpl: TabNativeImpl<*>, index: Int) {}
    override fun removeTabNative(index: Int) {}
    override fun setTabTitleNative(index: Int, title: String) {}
    override fun setSelectedTabIndex(index: Int, fadeTransition: Boolean) { selectedIdx = index }
    override fun getSelectedTabIndex(): Int = selectedIdx
    override fun setTabPositionNative(position: TabPosition) {}
    override fun setOnTabSelected(listener: ((Int) -> Unit)?) {}
    override fun setOnTabCloseRequested(listener: ((Int) -> Boolean)?) {}
}

private class W5WindowNative : W5BaseNative("window"), WindowNativeImpl<Any> {
    override val supportsCustomTitleBar: Boolean = true
    override val supportsEmbeddedMenuBarInTitleBar: Boolean = true
    override val supportsMultiWindow: Boolean = true
    private var title = "GenericUI"
    private var size = Size(1000, 700)
    private var posX = 10
    private var posY = 20
    private var minSize: Size? = null
    private var alwaysOnTop = false
    private var aspectRatio: Double? = null
    private var state = WindowState.NORMAL
    private var fullscreen = false
    private var fsElem: NativeImpl<*>? = null
    var bringToFrontCalls = 0
    var resizeCb: ((WindowConfiguration) -> Unit)? = null
    var moveCb: ((Int, Int) -> Unit)? = null
    var focusCb: ((Boolean) -> Unit)? = null
    var closeCb: (() -> Boolean)? = null
    val children = mutableListOf<NativeImpl<*>>()

    override fun addChildNative(childImpl: NativeImpl<*>, index: Int) { children.add(childImpl) }
    override fun removeChildNative(childImpl: NativeImpl<*>) { children.remove(childImpl) }
    override fun clearChildrenNative() { children.clear() }
    override fun setTitle(title: String) { this.title = title }
    override fun getTitle(): String = title
    override fun setWindowIcon(iconPathOrSvg: String?) {}
    override fun setWindowSize(size: Size) { this.size = size }
    override fun getWindowSize(): Size = size
    override fun setWindowPosition(x: Int, y: Int) { posX = x; posY = y }
    override fun getWindowPosition(): Point = Point(posX.toFloat(), posY.toFloat())
    override fun hasExplicitWindowPosition(): Boolean = true
    override fun getMinWindowSize(): Size? = minSize
    override fun setMinWindowSize(minSize: Size?) { this.minSize = minSize }
    override fun setAlwaysOnTop(alwaysOnTop: Boolean) { this.alwaysOnTop = alwaysOnTop }
    override fun isAlwaysOnTop(): Boolean = alwaysOnTop
    override fun setAspectRatio(aspectRatio: Double?) { this.aspectRatio = aspectRatio }
    override fun getAspectRatio(): Double? = aspectRatio
    override fun setWindowState(state: WindowState) { this.state = state }
    override fun getWindowState(): WindowState = state
    override fun setFullscreen(fullscreen: Boolean, cutoutMode: DisplayCutoutMode) { this.fullscreen = fullscreen }
    override fun isFullscreen(): Boolean = fullscreen
    override fun setFullscreenElement(elementImpl: NativeImpl<*>?, cutoutMode: DisplayCutoutMode) { fsElem = elementImpl }
    override fun getFullscreenElement(): NativeImpl<*>? = fsElem
    override fun applyTitleBarInstructions(titleBar: TitleBar?) {}
    override fun setMenuBarNative(menuBarImpl: MenuBarNativeImpl<*>?) {}
    override fun setNavBarNative(navBarImpl: NativeImpl<*>?) {}
    override fun setBottomNavigationBarNative(bottomNavImpl: NativeImpl<*>?) {}
    override fun showWindow() {}
    override fun closeWindow() {}
    override fun bringToFront() { bringToFrontCalls++ }
    override fun setOnWindowResize(listener: ((WindowConfiguration) -> Unit)?) { resizeCb = listener }
    override fun setOnWindowMoved(listener: ((Int, Int) -> Unit)?) { moveCb = listener }
    override fun setOnWindowFocusChanged(listener: ((Boolean) -> Unit)?) { focusCb = listener }
    override fun setOnWindowCloseRequested(listener: (() -> Boolean)?) { closeCb = listener }
}

private class W5DialogWindowNative : W5BaseNative("dialog"), DialogWindowNativeImpl<Any> {
    private var title = ""
    private var style = DialogPresentationStyle.MODAL_CENTERED
    private var bounds = Rect(0, 0, 480, 320)
    val children = mutableListOf<NativeImpl<*>>()
    var closedCb: (() -> Unit)? = null
    var shown = false

    override fun addChildNative(childImpl: NativeImpl<*>, index: Int) { children.add(childImpl) }
    override fun removeChildNative(childImpl: NativeImpl<*>) { children.remove(childImpl) }
    override fun clearChildrenNative() { children.clear() }
    override fun setTitle(title: String) { this.title = title }
    override fun getTitle(): String = title
    override fun setPresentationStyle(style: DialogPresentationStyle) { this.style = style }
    override fun getPresentationStyle(): DialogPresentationStyle = style
    override fun setModal(modal: Boolean) {}
    override fun setFullscreen(fullscreen: Boolean) {}
    override fun setBounds(x: Int, y: Int, width: Int, height: Int) { bounds = Rect(x, y, width, height) }
    override fun getBounds(): Rect = bounds
    override fun showDialog(ownerWindow: WindowNativeImpl<*>?) { shown = true }
    override fun closeDialog() { shown = false; closedCb?.invoke() }
    override fun setOnDialogClosed(listener: (() -> Unit)?) { closedCb = listener }
}

private class W5ApplicationNative : ApplicationNativeImpl<Any> {
    override val nativeApplication: Any = "w5app"
    override var isDisposed: Boolean = false
    private var mode = ThemeMode.LIGHT
    private var color: String? = null
    private var config = ThemeConfig.DEFAULT
    val sheets = mutableListOf<PrecompiledStyleSheet>()
    var exitCode: Int? = null

    override fun dispose() { isDisposed = true }
    override fun setThemeMode(mode: ThemeMode) { this.mode = mode }
    override fun getThemeMode(): ThemeMode = mode
    override fun setThemeColor(colorHex: String?) { color = colorHex }
    override fun getThemeColor(): String? = color
    override fun setThemeConfig(config: ThemeConfig) { this.config = config }
    override fun getThemeConfig(): ThemeConfig = config
    override fun addStyleSheet(styleSheet: PrecompiledStyleSheet) { sheets.add(styleSheet) }
    override fun removeStyleSheet(styleSheet: PrecompiledStyleSheet) { sheets.remove(styleSheet) }
    override fun runEventLoop(onStarted: () -> Unit) { onStarted() }
    override fun exitApplication(exitCode: Int) { this.exitCode = exitCode }
}

private class W5NativeFactory : NativeFactory {
    override val backendTarget: BackendTarget = BackendTarget.Swing
    override val supportsWindowStatePersistence: Boolean = true
    private fun unused(): Nothing = throw UnsupportedOperationException("unused")
    override fun createApplication(): ApplicationNativeImpl<*> = W5ApplicationNative()
    override fun createWindow(): WindowNativeImpl<*> = W5WindowNative()
    override fun createDialogWindow(): DialogWindowNativeImpl<*> = W5DialogWindowNative()
    override fun createContainer(classPrefix: String): ContainerNativeImpl<*> = W5ContainerNative(classPrefix)
    override fun createButton(classPrefix: String): ButtonNativeImpl<*> = W5ButtonNative(classPrefix)
    override fun createText(tagName: String, classPrefix: String): TextNativeImpl<*> = W5TextNative()
    override fun createImage(): ImageNativeImpl<*> = W5ImageNative()
    override fun createTab(closable: Boolean): TabNativeImpl<*> = W5TabNative(closable)
    override fun createTabContainer(): TabContainerNativeImpl<*> = W5TabContainerNative()
    override fun createMenuBar(): MenuBarNativeImpl<*> = unused()
    override fun createMenu(): MenuNativeImpl<*> = unused()
    override fun createMenuItem(checkable: Boolean, radio: Boolean): MenuItemNativeImpl<*> = unused()
    override fun createContextMenu(): ContextMenuNativeImpl<*> = unused()
    override fun createDockWorkspace(): DockWorkspaceNativeImpl<*> = unused()
    override fun createDockArea(): DockAreaNativeImpl<*> = unused()
    override fun createDockGroup(): DockGroupNativeImpl<*> = unused()
    override fun createDockPanel(): DockPanelNativeImpl<*> = unused()
    override fun createDockWindow(): DockWindowNativeImpl<*> = unused()
    override fun createToolPalette(): ToolPaletteNativeImpl<*> = unused()
    override fun createStyledContainer(classPrefix: String, tagName: String): StyledContainerNativeImpl<*> = W5StyledContainerNative(classPrefix)
    override fun createBookContainer(): BookContainerNativeImpl<*> = unused()
    override fun createScrollView(): ScrollViewNativeImpl<*> = unused()
    override fun createDivider(): DividerNativeImpl<*> = unused()
    override fun createMarkdownView(): MarkdownViewNativeImpl<*> = unused()
    override fun createTable(): TableNativeImpl<*> = unused()
    override fun createStyledButton(classPrefix: String): StyledButtonNativeImpl<*> = unused()
    override fun createDropdown(): DropdownNativeImpl<*> = unused()
    override fun createTextInput(multiline: Boolean): TextInputNativeImpl<*> = unused()
    override fun createStyledTextInput(multiline: Boolean, classPrefix: String): StyledTextInputNativeImpl<*> = unused()
    override fun createSelect(editable: Boolean): SelectNativeImpl<*> = unused()
    override fun createCheckbox(switchStyle: Boolean, radioStyle: Boolean): CheckboxNativeImpl<*> = unused()
    override fun createRangeSlider(): RangeSliderNativeImpl<*> = unused()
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
    override fun createPermissionManager(): PermissionManagerNativeImpl = unused()
    override fun createSystemTray(): SystemTrayNativeImpl = unused()
    override fun createNetworkMonitor(): NetworkMonitorNativeImpl = object : NetworkMonitorNativeImpl {
        override var isDisposed: Boolean = false
        override fun isOnline(): Boolean = true
        override fun setOnConnectivityChanged(listener: ((Boolean) -> Unit)?) {}
        override fun dispose() { isDisposed = true }
    }
}

private class W5CompositeComponent : Composite("w5-comp", "section") {
    val innerLabel = Label("Composite Child").apply {
        id = "w5-comp-child"
        addClass("inner-cls")
    }
    init {
        addCompositeChild(innerLabel)
    }
    override fun createNativeImpl(factory: NativeFactory): StyledContainerNativeImpl<*> =
        factory.createStyledContainer(componentClassPrefix, htmlTag)
}

private class W5CustomComponent(tag: String = "") : AbstractComponent("w5-custom", tag) {
    var defaultActionCalls = 0
    override fun performDefaultAction(): Boolean {
        defaultActionCalls++
        return true
    }
    override fun createNativeImpl(factory: NativeFactory): StyledContainerNativeImpl<*> =
        factory.createStyledContainer(componentClassPrefix, htmlTag)
}

@JestSuite
val wave5CoreShellAndComponentsSuite: JestSuiteNode = jestSuite("Wave5CoreShellAndComponentsTest") {

    test("AbstractComponent metadata props, styleEngineMode, popup mouse hook, Composite invalidation, and media walk") {
        val prevFactory = GenericUI.activeFactory
        try {
            val factory = W5NativeFactory()
            GenericUI.initialize(factory, "W5AbstractComp")

            val win = Window("W5Host")
            val root = Container().apply {
                addClass("w5-root")
                id = "w5-root-id"
            }
            val custom = W5CustomComponent("").apply {
                htmlTag = ""
                surfaceThemeOverride = ThemeMode.DARK
                styleEngineMode = StyleEngineMode.CUSTOM
                isWindowDragRegion = true
                windowChromeRole = WindowChromeRole.TITLE_BAR
                hookMouseWhenPopupVisible = true
            }
            val comp = W5CompositeComponent()
            root.addChild(custom)
            root.addChild(comp)
            win.setContent(root)
            win.show(factory)

            expect(custom.htmlTag).toBe("genericui:component")
            expect(custom.performDefaultAction()).toBe(true)
            expect(custom.defaultActionCalls).toBe(1)
            expect(custom.isTransitioning).toBe(false)
            custom.styleEngineMode = StyleEngineMode.NATIVE
            expect(custom.styleEngineMode).toBe(StyleEngineMode.NATIVE)
            custom.styleEngineMode = StyleEngineMode.CUSTOM
            custom.invalidateRenderCache()
            root.invalidateRenderCache()

            var dismissed = 0
            custom.onPopupOutsideClickDismiss = { dismissed++ }
            val tId = custom.setInterval(1000) {}
            expect(tId > 0).toBe(true)
            custom.dispose()

            // Media query & ancestor invalidation across Composite + Container
            val mediaSheet = CssStyleSheet.parse(
                """
                #w5-root-id .inner-cls { color: #112233; }
                .w5-root section { opacity: 0.7; }
                @media (min-width: 1000px) {
                    .w5-root .inner-cls { color: #445566; }
                }
                """.trimIndent()
            )
            root.applyStyleSheet(mediaSheet, viewportWidthPx = 800)
            root.applyStyleSheet(mediaSheet, viewportWidthPx = 1200)
            root.applyStyleSheet(mediaSheet, viewportWidthPx = 1200)
            expect(comp.hasCachedSheetBaseStyle()).toBe(true)

            win.close()
        } finally {
            GenericUI.resetForTests()
            if (prevFactory != null) GenericUI.initialize(prevFactory)
        }
    }

    test("Application and Window lifecycle, navigation, visibility fullscreen, resize/move/focus forwarding, and DialogWindow") {
        val prevFactory = GenericUI.activeFactory
        FragmentRegistry.clear()
        try {
            val factory = W5NativeFactory()
            GenericUI.initialize(factory, "W5AppAndWin")
            FragmentRegistry.register(W5FragA::class, multipleWindows = true) { W5FragA() }
            FragmentRegistry.register(W5FragB::class, multipleWindows = false) { W5FragB() }

            val app = Application(title = "W5 App")
            app.mainFragmentClass = W5FragA::class
            app.setTitleBar(TitleBar(showWindowTitle = true))
            expect(app.canOpenAdditionalWindow<W5FragA>()).toBe(true)
            expect(app.canOpenAdditionalWindow<W5FragB>()).toBe(false)
            expect(app.backStackDepth).toBe(0)
            expect(app.forwardStackDepth).toBe(0)
            expect(app.canGoBack).toBe(false)
            expect(app.canGoForward).toBe(false)
            expect(app.popFragment()).toBe(false)
            expect(app.goForward()).toBe(false)

            val createdMain = app.createMainFragment(FragmentBundle.of("k" to "v"))
            expect(createdMain is W5FragA).toBe(true)
            val mountedMain = app.onCreateMainFragment(arrayOf("--arg=1"))
            expect(mountedMain is W5FragA).toBe(true)

            val win = app.mainWindow
            win.show(factory)
            val fA = app.startFragment<W5FragA>("x" to 1)
            val fB = app.startFragment<W5FragB>(FragmentBundle.of("y" to 2), addToBackStack = true)
            expect(app.currentFragment === fB).toBe(true)
            expect(app.backStackDepth > 0).toBe(true)
            expect(app.popFragment()).toBe(true)
            expect(app.canGoForward).toBe(true)
            expect(app.goForward()).toBe(true)

            // Window native event forwarders & fullscreen visibility toggles
            val wNative = win.nativeImpl as W5WindowNative
            win.setMinWindowSize(Size(320, 240))
            win.setWindowPosition(50, 60)
            win.bringToFront()
            expect(wNative.bringToFrontCalls).toBe(1)
            expect(win.isClosable).toBe(true)
            expect(win.isResizable).toBe(true)
            expect(win.isModal).toBe(false)
            expect(win.isAlwaysOnTop).toBe(false)

            val fsChild = Container()
            win.setContent(fsChild)
            win.requestElementFullscreen(fsChild, DisplayCutoutMode.SHORT_EDGES)
            win.isVisible = false
            win.isVisible = true
            win.exitElementFullscreen()
            wNative.moveCb?.invoke(120, 140)
            wNative.resizeCb?.invoke(WindowConfiguration(widthPx = 1100, heightPx = 760))
            wNative.focusCb?.invoke(true)
            expect(win.isWindowFocused).toBe(true)

            // DialogWindow button bar, fragments, bounds, and open/close
            val dlg = DialogWindow(title = "W5 Dialog").apply {
                fitToContent = false
                isResizable = false
                setTitleBar(TitleBar(showWindowTitle = true))
            }
            var leftClicked = 0
            var closeCbCalled = 0
            var dlgResized = 0
            dlg.setOnWindowResize { dlgResized++ }
            dlg.addLeftButton("Help", BootstrapType.INFO, BootstrapSize.SM, outline = true) { leftClicked++ }
            val closeBtn = dlg.addCloseButton("Dismiss") { closeCbCalled++ }
            expect(dlg.buttonBar.isVisible).toBe(true)
            dlg.windowBounds = Rect(20, 30, 500, 360)
            dlg.setMinWindowSize(Size(600, 420))
            expect(dlg.getWindowSize().width >= 600).toBe(true)
            expect(dlgResized >= 2).toBe(true)
            dlg.open(win)
            expect(dlg.canOpenAdditionalWindow<W5FragA>()).toBe(true)
            val dlgFrag = dlg.startFragment<W5FragA>("dlgKey" to "dlgVal")
            expect(dlgFrag.arguments?.getString("dlgKey")).toBe("dlgVal")
            dlg.setWindowState(WindowState.FULLSCREEN)
            expect(dlg.getWindowState()).toEqual(WindowState.FULLSCREEN)
            dlg.setWindowState(WindowState.NORMAL)
            closeBtn.onClick?.invoke()
            expect(closeCbCalled).toBe(1)
            dlg.clearButtons()
            expect(dlg.buttonBar.isVisible).toBe(false)
            dlg.dispose()

            // Remove stylesheet variants
            val sheetRes = ResourceID(0x7f050001, ResourceType.STYLE, "w5_style", "styles/w5.css")
            val preSheet = object : PrecompiledStyleSheet {
                override val name = "w5_style"
                override val sourcePath = "styles/w5.css"
                override val styleSheet = CssStyleSheet.empty()
                override val rawCss = ""
            }
            app.addStyleSheet(preSheet)
            expect(app.removeStyleSheet(preSheet)).toBe(true)
            expect(app.removeStyleSheet("styles/w5.css")).toBe(false)
            expect(app.removeStyleSheet(sheetRes)).toBe(false)

            app.dispose()
        } finally {
            FragmentRegistry.clear()
            GenericUI.resetForTests()
            if (prevFactory != null) GenericUI.initialize(prevFactory)
        }
    }

    test("SplitPaneLayout, TabContainer overloads, and Button constructors") {
        val prevFactory = GenericUI.activeFactory
        try {
            val factory = W5NativeFactory()
            GenericUI.initialize(factory, "W5SplitTabsBtn")

            // SplitPaneLayout
            val split = SplitPaneLayout(orientation = Orientation.HORIZONTAL, dividerPosition = 0.4f)
            var dividerChanges = 0
            split.onDividerPositionChanged = { dividerChanges++ }
            val pane1 = Label("Pane 1")
            val pane2 = Label("Pane 2")
            split.setFirstPane(pane1)
            split.applySplitPaneState()
            expect(split.firstPane === pane1).toBe(true)
            expect(split.dividerBar.isVisible).toBe(false)
            split.setFirstPane(null)
            split.setSecondPane(pane2)
            split.applySplitPaneState()
            expect(split.secondPane === pane2).toBe(true)
            split.setPanes(pane1, pane2)
            split.orientation = Orientation.VERTICAL
            split.dividerPosition = 0.7f
            split.applySplitPaneState()
            expect(dividerChanges).toBe(1)
            expect(split.isStructuralChild(split.dividerBar)).toBe(true)
            split.clearPanes()

            // TabContainer overloads
            val win = Window("W5TabsHost")
            val tabs = TabContainer().apply {
                fadeTransition = true
                adaptiveTabPosition = true
                updateAdaptiveTabPosition(true)
                setTabsOnBottom()
                setTabsOnTop()
            }
            win.setContent(Container().apply { addChild(tabs) })
            win.show(factory)

            tabs.addTab(title = "General", content = Label("G"), id = "t1", closable = true)
            tabs.addTab(tabComponent = Label("CustomHdr"), content = Label("C"), id = "t2", title = "Custom")
            var btnTabClicks = 0
            tabs.addButtonTab(title = "+", id = "add-tab") { btnTabClicks++ }
            tabs.selectedIndex = 1
            tabs.updateTabTitle("t1", "General Updated")
            tabs.removeTabAt(0)
            expect(tabs.selectedIndex >= 0).toBe(true)

            // Button constructors & helpers
            val strId = ResourceID(0x7f050010, ResourceType.STRING, "w5_btn_txt", "values/strings.xml")
            val icoId = ResourceID(0x7f050011, ResourceType.DRAWABLE, "w5_btn_ico", "drawable/w5_btn_ico.png")
            Resources.activeTable.registerString(strId, "Confirm")
            Resources.activeTable.registerDrawable(
                DrawableResource(icoId, format = "svg")
            )
            val bStr = Button(textRes = strId, iconRes = icoId, type = BootstrapType.PRIMARY, size = BootstrapSize.LG, outline = true)
            val bImg = Button(image = Image(resId = icoId), text = "Go", type = BootstrapType.SUCCESS, size = BootstrapSize.SM)
            val bResOnly = Button(iconRes = icoId, tooltipText = "Tooltip")
            bResOnly.setImage(Image(resId = icoId))
            bResOnly.setIcon(icoId)
            expect(bStr.text).toBe("Confirm")
            expect(bImg.isIconOnly).toBe(false)
            expect(bResOnly.tooltipText).toBe("Tooltip")

            win.close()
        } finally {
            GenericUI.resetForTests()
            if (prevFactory != null) GenericUI.initialize(prevFactory)
        }
    }
}
