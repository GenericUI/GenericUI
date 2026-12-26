package com.nexustools.genericui.core

import com.nexustools.genericui.component.action.styled.StyledButton
import com.nexustools.genericui.component.fragment.Fragment
import com.nexustools.genericui.component.fragment.FragmentBundle
import com.nexustools.genericui.component.fragment.FragmentMetadata
import com.nexustools.genericui.component.fragment.FragmentRegistry
import com.nexustools.genericui.component.fragment.IFragment
import com.nexustools.genericui.component.layout.Container
import com.nexustools.genericui.component.media.Image
import com.nexustools.genericui.component.shell.Application
import com.nexustools.genericui.component.shell.ContextMenu
import com.nexustools.genericui.component.shell.IApplication
import com.nexustools.genericui.component.shell.MenuBar
import com.nexustools.genericui.component.shell.MenuItem
import com.nexustools.genericui.component.shell.Window
import com.nexustools.genericui.component.shell.canOpenAdditionalWindow
import com.nexustools.genericui.component.shell.startFragment
import com.nexustools.genericui.component.system.PreferenceStore
import com.nexustools.genericui.component.typography.Label
import com.nexustools.genericui.enums.bootstrap.BootstrapSize
import com.nexustools.genericui.enums.bootstrap.BootstrapType
import com.nexustools.genericui.enums.system.BackendTarget
import com.nexustools.genericui.enums.ui.ThemeMode
import com.nexustools.genericui.enums.window.DisplayCutoutMode
import com.nexustools.genericui.enums.window.WindowState
import com.nexustools.genericui.event.KeyEvent
import com.nexustools.genericui.event.KeyShortcut
import com.nexustools.genericui.event.PointerEvent
import com.nexustools.genericui.event.WheelEvent
import com.nexustools.genericui.exception.NativeUninitializedException
import com.nexustools.genericui.exception.UnsupportedBackendCapabilityException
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
import com.nexustools.genericui.style.css.StyledVisualSpec
import com.nexustools.genericui.style.theme.ThemeConfig
import com.nexustools.genericui.window.MainWindowSavedState
import com.nexustools.genericui.window.TitleBar
import com.nexustools.genericui.window.WindowConfiguration
import com.nexustools.knode.jest.dsl.JestSuite
import com.nexustools.knode.jest.dsl.JestSuiteNode
import com.nexustools.knode.jest.dsl.jestSuite
import kotlin.reflect.KClass

private class W4DefaultMainFragment : Fragment()
private class W4SecondaryFragment : Fragment()
private class W4DialogTargetFragment : Fragment()

private open class W4BaseNativeImpl(val tag: String) : NativeImpl<Any> {
    override val nativeWidget: Any = tag
    override val componentClassPrefix: String = tag
    override var isDisposed: Boolean = false
    private var className: String = ""
    private var visible: Boolean = true
    private var enabled: Boolean = true
    private var hovered: Boolean = false
    private var focused: Boolean = false
    private var activePressed: Boolean = false
    private var focusable: Boolean = true
    private var tooltip: String? = null
    val attrs = linkedMapOf<String, String>()
    var lastStyle: ComputedStyle? = null
    var onContextMenuCb: ((PointerEvent) -> Unit)? = null
    var onPointerEnterCb: ((PointerEvent) -> Unit)? = null
    var onPointerLeaveCb: ((PointerEvent) -> Unit)? = null
    var onWheelCb: ((WheelEvent) -> Unit)? = null
    var onKeyDownCb: ((KeyEvent) -> Unit)? = null
    var onKeyUpCb: ((KeyEvent) -> Unit)? = null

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
    override fun getBounds(): Rect = Rect(0, 0, 200, 100)
    override fun applyComputedStyle(style: ComputedStyle) { lastStyle = style }
    override fun setOnClick(listener: (() -> Unit)?) {}
    override fun setOnDoubleClick(listener: (() -> Unit)?) {}
    override fun setOnContextMenu(listener: ((PointerEvent) -> Unit)?) { onContextMenuCb = listener }
    override fun setOnPointerDown(listener: ((PointerEvent) -> Unit)?) {}
    override fun setOnPointerMove(listener: ((PointerEvent) -> Unit)?) {}
    override fun setOnPointerUp(listener: ((PointerEvent) -> Unit)?) {}
    override fun setOnPointerEnter(listener: ((PointerEvent) -> Unit)?) { onPointerEnterCb = listener }
    override fun setOnPointerLeave(listener: ((PointerEvent) -> Unit)?) { onPointerLeaveCb = listener }
    override fun setOnWheel(listener: ((WheelEvent) -> Unit)?) { onWheelCb = listener }
    override fun setOnKeyDown(listener: ((KeyEvent) -> Unit)?) { onKeyDownCb = listener }
    override fun setOnKeyUp(listener: ((KeyEvent) -> Unit)?) { onKeyUpCb = listener }
}

private class W4ContainerNativeImpl(prefix: String) : W4BaseNativeImpl(prefix), ContainerNativeImpl<Any> {
    val children = mutableListOf<NativeImpl<*>>()
    override fun addChildNative(childImpl: NativeImpl<*>, index: Int) {
        children.removeAll { it === childImpl }
        if (index in 0..children.size) children.add(index, childImpl) else children.add(childImpl)
    }
    override fun removeChildNative(childImpl: NativeImpl<*>) { children.removeAll { it === childImpl } }
    override fun clearChildrenNative() { children.clear() }
}

private class W4ScrollViewNativeImpl : W4BaseNativeImpl("scrollview"), ScrollViewNativeImpl<Any> {
    val children = mutableListOf<NativeImpl<*>>()
    override fun addChildNative(childImpl: NativeImpl<*>, index: Int) { children.add(childImpl) }
    override fun removeChildNative(childImpl: NativeImpl<*>) { children.remove(childImpl) }
    override fun clearChildrenNative() { children.clear() }
    override fun setScrollPosition(x: Int, y: Int, smooth: Boolean) {}
    override fun scrollToBottom() {}
    override fun getScrollX(): Int = 0
    override fun getScrollY(): Int = 0
    override fun getScrollWidth(): Int = 200
    override fun getScrollHeight(): Int = 200
    override fun setOnScroll(listener: ((scrollX: Int, scrollY: Int) -> Unit)?) {}
}

private class W4ContextMenuNativeImpl : W4BaseNativeImpl("contextmenu"), ContextMenuNativeImpl<Any> {
    var shownAtCalls = 0
    var lastX = -1
    var lastY = -1
    override fun addChildNative(childImpl: NativeImpl<*>, index: Int) {}
    override fun removeChildNative(childImpl: NativeImpl<*>) {}
    override fun clearChildrenNative() {}
    override fun showAt(anchor: NativeImpl<*>?, x: Int, y: Int) {
        shownAtCalls++
        lastX = x
        lastY = y
    }
    override fun hide() {}
}

private class W4MenuItemNativeImpl : W4BaseNativeImpl("menuitem"), MenuItemNativeImpl<Any> {
    private var label = ""
    private var icon: String? = null
    private var shortcut: KeyShortcut? = null
    private var checked = false
    override fun setLabel(label: String) { this.label = label }
    override fun getLabel(): String = label
    override fun setIcon(icon: String?) { this.icon = icon }
    override fun getIcon(): String? = icon
    override fun setShortcut(shortcut: KeyShortcut?) { this.shortcut = shortcut }
    override fun getShortcut(): KeyShortcut? = shortcut
    override fun setChecked(checked: Boolean) { this.checked = checked }
    override fun isChecked(): Boolean = checked
}

private open class W4ButtonNativeImpl(prefix: String) : W4BaseNativeImpl(prefix), ButtonNativeImpl<Any> {
    private var text = ""
    private var icon: String? = null
    override fun setText(text: String) { this.text = text }
    override fun getText(): String = text
    override fun setIcon(icon: String?) { this.icon = icon }
    override fun getIcon(): String? = icon
}

private class W4StyledButtonNativeImpl(prefix: String) : W4ButtonNativeImpl(prefix), StyledButtonNativeImpl<Any> {
    var setBaseCount = 0
    private var base: StyledVisualSpec = StyledVisualSpec()
    private var hover: StyledVisualSpec? = null
    private var focus: StyledVisualSpec? = null
    private var active: StyledVisualSpec? = null
    private var disabled: StyledVisualSpec? = null
    override fun setBaseVisuals(visuals: StyledVisualSpec) { base = visuals; setBaseCount++ }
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

private class W4StyledContainerNativeImpl(prefix: String) : W4BaseNativeImpl(prefix), StyledContainerNativeImpl<Any> {
    private var visuals = StyledVisualSpec()
    val children = mutableListOf<NativeImpl<*>>()
    override fun setStyledVisuals(visuals: StyledVisualSpec) { this.visuals = visuals }
    override fun getStyledVisuals(): StyledVisualSpec = visuals
    override fun addChildNative(childImpl: NativeImpl<*>, index: Int) { children.add(childImpl) }
    override fun removeChildNative(childImpl: NativeImpl<*>) { children.remove(childImpl) }
    override fun clearChildrenNative() { children.clear() }
}

private class W4TextNativeImpl : W4BaseNativeImpl("text"), TextNativeImpl<Any> {
    private var text = ""
    private var maxLines: Int? = null
    override fun setText(text: String) { this.text = text }
    override fun getText(): String = text
    override fun setMaxLines(maxLines: Int?) { this.maxLines = maxLines }
    override fun getMaxLines(): Int? = maxLines
}

private class W4ImageNativeImpl : W4BaseNativeImpl("img"), ImageNativeImpl<Any> {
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

private class W4WindowNativeImpl : W4BaseNativeImpl("window"), WindowNativeImpl<Any> {
    override val supportsCustomTitleBar: Boolean = true
    override val supportsEmbeddedMenuBarInTitleBar: Boolean = true
    override val supportsMultiWindow: Boolean = true
    private var title = "GenericUI Application"
    private var size = Size(800, 600)
    private var posX = 0
    private var posY = 0
    private var explicitPos = false
    private var minSize: Size? = null
    private var alwaysOnTop = false
    private var aspectRatio: Double? = null
    private var state = WindowState.NORMAL
    private var fullscreen = false
    private var fsElement: NativeImpl<*>? = null
    var iconSet: String? = null
    var showCalls = 0
    var closeCalls = 0
    var resizeCb: ((WindowConfiguration) -> Unit)? = null
    var focusCb: ((Boolean) -> Unit)? = null
    var closeCb: (() -> Boolean)? = null
    val children = mutableListOf<NativeImpl<*>>()

    override fun addChildNative(childImpl: NativeImpl<*>, index: Int) { children.add(childImpl) }
    override fun removeChildNative(childImpl: NativeImpl<*>) { children.remove(childImpl) }
    override fun clearChildrenNative() { children.clear() }
    override fun setTitle(title: String) { this.title = title }
    override fun getTitle(): String = title
    override fun setWindowIcon(iconPathOrSvg: String?) { iconSet = iconPathOrSvg }
    override fun setWindowSize(size: Size) { this.size = size }
    override fun getWindowSize(): Size = size
    override fun setWindowPosition(x: Int, y: Int) { posX = x; posY = y; explicitPos = true }
    override fun getWindowPosition(): com.nexustools.genericui.geometry.Point =
        com.nexustools.genericui.geometry.Point(posX.toFloat(), posY.toFloat())
    override fun hasExplicitWindowPosition(): Boolean = explicitPos
    override fun getMinWindowSize(): Size? = minSize
    override fun setMinWindowSize(minSize: Size?) { this.minSize = minSize }
    override fun setAlwaysOnTop(alwaysOnTop: Boolean) { this.alwaysOnTop = alwaysOnTop }
    override fun isAlwaysOnTop(): Boolean = alwaysOnTop
    override fun setAspectRatio(aspectRatio: Double?) { this.aspectRatio = aspectRatio }
    override fun getAspectRatio(): Double? = aspectRatio
    override fun setWindowState(state: WindowState) {
        this.state = state
        fullscreen = (state == WindowState.FULLSCREEN)
    }
    override fun getWindowState(): WindowState = state
    override fun setFullscreen(fullscreen: Boolean, cutoutMode: DisplayCutoutMode) {
        this.fullscreen = fullscreen
        if (fullscreen) state = WindowState.FULLSCREEN else if (state == WindowState.FULLSCREEN) state = WindowState.NORMAL
    }
    override fun isFullscreen(): Boolean = fullscreen
    override fun setFullscreenElement(elementImpl: NativeImpl<*>?, cutoutMode: DisplayCutoutMode) {
        fsElement = elementImpl
        setFullscreen(elementImpl != null, cutoutMode)
    }
    override fun getFullscreenElement(): NativeImpl<*>? = fsElement
    override fun applyTitleBarInstructions(titleBar: TitleBar?) {}
    override fun setMenuBarNative(menuBarImpl: MenuBarNativeImpl<*>?) {}
    override fun setNavBarNative(navBarImpl: NativeImpl<*>?) {}
    override fun setBottomNavigationBarNative(bottomNavImpl: NativeImpl<*>?) {}
    override fun showWindow() { showCalls++ }
    override fun closeWindow() { closeCalls++ }
    override fun setOnWindowResize(listener: ((WindowConfiguration) -> Unit)?) { resizeCb = listener }
    override fun setOnWindowFocusChanged(listener: ((Boolean) -> Unit)?) { focusCb = listener }
    override fun setOnWindowCloseRequested(listener: (() -> Boolean)?) { closeCb = listener }
}

private class W4ApplicationNativeImpl : ApplicationNativeImpl<Any> {
    override val nativeApplication: Any = "w4app"
    override var isDisposed: Boolean = false
    private var mode = ThemeMode.LIGHT
    private var color: String? = null
    private var config = ThemeConfig.DEFAULT
    val addedSheets = mutableListOf<PrecompiledStyleSheet>()
    val removedSheets = mutableListOf<PrecompiledStyleSheet>()
    var runCount = 0
    var lastExitCode: Int? = null

    override fun dispose() { isDisposed = true }
    override fun setThemeMode(mode: ThemeMode) { this.mode = mode }
    override fun getThemeMode(): ThemeMode = mode
    override fun setThemeColor(colorHex: String?) { color = colorHex }
    override fun getThemeColor(): String? = color
    override fun setThemeConfig(config: ThemeConfig) { this.config = config }
    override fun getThemeConfig(): ThemeConfig = config
    override fun addStyleSheet(styleSheet: PrecompiledStyleSheet) { addedSheets.add(styleSheet) }
    override fun removeStyleSheet(styleSheet: PrecompiledStyleSheet) { removedSheets.add(styleSheet) }
    override fun runEventLoop(onStarted: () -> Unit) {
        runCount++
        onStarted()
    }
    override fun exitApplication(exitCode: Int) { lastExitCode = exitCode }
}

/**
 * Intentionally does NOT override ANY default methods on [NativeFactory] so that
 * `NativeFactory$DefaultImpls` is exercised directly.
 */
private open class W4MinimalDefaultNativeFactory(
    private val monitorBounds: Rect? = null,
    override val backendTarget: BackendTarget = BackendTarget.Swing
) : NativeFactory {
    private fun unused(): Nothing = throw UnsupportedOperationException("unused")
    override fun getPrimaryMonitorBounds(): Rect? = monitorBounds
    override fun createApplication(): ApplicationNativeImpl<*> = W4ApplicationNativeImpl()
    override fun createWindow(): WindowNativeImpl<*> = W4WindowNativeImpl()
    override fun createMenuBar(): MenuBarNativeImpl<*> = unused()
    override fun createMenu(): MenuNativeImpl<*> = unused()
    override fun createMenuItem(checkable: Boolean, radio: Boolean): MenuItemNativeImpl<*> = W4MenuItemNativeImpl()
    override fun createContextMenu(): ContextMenuNativeImpl<*> = W4ContextMenuNativeImpl()
    override fun createDockWorkspace(): DockWorkspaceNativeImpl<*> = unused()
    override fun createDockArea(): DockAreaNativeImpl<*> = unused()
    override fun createDockGroup(): DockGroupNativeImpl<*> = unused()
    override fun createDockPanel(): DockPanelNativeImpl<*> = unused()
    override fun createDockWindow(): DockWindowNativeImpl<*> = unused()
    override fun createToolPalette(): ToolPaletteNativeImpl<*> = unused()
    override fun createContainer(classPrefix: String): ContainerNativeImpl<*> = W4ContainerNativeImpl(classPrefix)
    override fun createStyledContainer(classPrefix: String, tagName: String): StyledContainerNativeImpl<*> =
        W4StyledContainerNativeImpl(classPrefix)
    override fun createBookContainer(): BookContainerNativeImpl<*> = unused()
    override fun createScrollView(): ScrollViewNativeImpl<*> = W4ScrollViewNativeImpl()
    override fun createDivider(): DividerNativeImpl<*> = unused()
    override fun createText(tagName: String, classPrefix: String): TextNativeImpl<*> = W4TextNativeImpl()
    override fun createMarkdownView(): MarkdownViewNativeImpl<*> = unused()
    override fun createImage(): ImageNativeImpl<*> = W4ImageNativeImpl()
    override fun createTable(): TableNativeImpl<*> = unused()
    override fun createButton(classPrefix: String): ButtonNativeImpl<*> = W4ButtonNativeImpl(classPrefix)
    override fun createStyledButton(classPrefix: String): StyledButtonNativeImpl<*> = W4StyledButtonNativeImpl(classPrefix)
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
    override fun createDialogWindow(): DialogWindowNativeImpl<*> = unused()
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

/**
 * Intentionally does NOT override ANY default methods on [IApplication] so that
 * `IApplication$DefaultImpls` is exercised directly.
 */
private class W4MinimalIApplication(
    override val mainWindow: Window
) : IApplication {
    override var isDisposed: Boolean = false
    override var persistMainWindowState: Boolean = false
    override var defaultMainWindowFullscreen: Boolean = false
    private var content: Container? = null
    private var menuBar: MenuBar? = null
    private var titleBar: TitleBar? = null
    private var themeMode = ThemeMode.LIGHT
    private var themeColor: String? = null
    private val store = PreferenceStore("w4-minimal-iapp")
    var runInvoked = 0
    var exitInvoked: Int? = null

    override fun dispose() { isDisposed = true; store.dispose() }
    override fun setContent(container: Container) { content = container }
    override fun getContent(): Container? = content
    override fun setMenuBar(menuBar: MenuBar?) { this.menuBar = menuBar }
    override fun getMenuBar(): MenuBar? = menuBar
    override fun setTitleBar(titleBar: TitleBar?) { this.titleBar = titleBar }
    override fun getTitleBar(): TitleBar? = titleBar
    override fun setThemeMode(mode: ThemeMode) { themeMode = mode }
    override fun getThemeMode(): ThemeMode = themeMode
    override fun setThemeColor(colorHex: String?) { themeColor = colorHex }
    override fun getThemeColor(): String? = themeColor
    override fun setDefaultMainWindowGeometry(width: Int, height: Int, x: Int?, y: Int?) {}
    override fun getPreferenceStore(): PreferenceStore = store
    override fun run(factory: NativeFactory) { runInvoked++ }
    override fun exit(exitCode: Int) { exitInvoked = exitCode }
}

private class W4TestableComponent(
    classPrefix: String = "box",
    tagName: String = "div"
) : AbstractComponent(classPrefix, tagName) {
    override fun createNativeImpl(factory: NativeFactory): NativeImpl<*> = factory.createContainer(componentClassPrefix)

    fun callRequireNativeImpl(): ContainerNativeImpl<*> =
        requireInitializedNativeImpl("testRequire")
}

@JestSuite
val wave4CoreAbstractionsAndLaunchSuite: JestSuiteNode = jestSuite("Wave4CoreAbstractionsAndLaunchTest") {

    test("NativeFactory default implementations and UnsupportedBackendCapabilityException") {
        val prevFactory = GenericUI.activeFactory
        try {
            val noBoundsFactory = W4MinimalDefaultNativeFactory(monitorBounds = null)
            expect(noBoundsFactory.supportsWindowStatePersistence).toBe(false)
            expect(noBoundsFactory.isWindowRectOnScreen(Rect(5000, 5000, 100, 100))).toBe(true)
            expect(noBoundsFactory.isStyleSheetEngineEnabled).toBe(true)
            expect(noBoundsFactory.defaultAntialiasing).toBe(true)
            expect(noBoundsFactory.displayDensityScale).toBe(1f)
            expect(noBoundsFactory.isSplashScreenSupported).toBe(false)
            expect(noBoundsFactory.unwrapHostFactory() === noBoundsFactory).toBe(true)
            expect(noBoundsFactory.ignoresAestheticStylesOnStandardComponents).toBe(true)

            noBoundsFactory.setSplashScreenStatus("Loading")
            noBoundsFactory.setSplashScreenProgress(42)
            noBoundsFactory.setSplashScreenError("Oops")
            noBoundsFactory.finishSplashScreen()
            noBoundsFactory.configureKNodeRuntime()
            expect(noBoundsFactory.createExtensionNativeImpl(W4TestableComponent())).toBeNull()

            val withMonitor = W4MinimalDefaultNativeFactory(monitorBounds = Rect(0, 0, 1920, 1080))
            expect(withMonitor.isWindowRectOnScreen(Rect(100, 100, 800, 600))).toBe(true)
            expect(withMonitor.isWindowRectOnScreen(Rect(5000, 5000, 400, 300))).toBe(false)

            // Default parameter & overload methods
            val c1 = withMonitor.createContainer()
            val c2 = withMonitor.createContainer("panel", "section")
            expect(c1.componentClassPrefix).toBe("container")
            expect(c2.componentClassPrefix).toBe("panel")

            val sc = withMonitor.createStyledContainer()
            expect(sc.componentClassPrefix).toBe("styled-container")

            val sv = withMonitor.createScrollView("aside")
            expect(sv.componentClassPrefix).toBe("scrollview")

            val txt = withMonitor.createText()
            expect(txt.componentClassPrefix).toBe("text")

            val btn = withMonitor.createButton()
            val sbtn = withMonitor.createStyledButton()
            expect(btn.componentClassPrefix).toBe("btn")
            expect(sbtn.componentClassPrefix).toBe("styled-btn")

            val mi = withMonitor.createMenuItem()
            expect(mi.isChecked()).toBe(false)

            var styledCompErr: UnsupportedBackendCapabilityException? = null
            try {
                withMonitor.createStyledComponent()
            } catch (e: UnsupportedBackendCapabilityException) {
                styledCompErr = e
            }
            expect(styledCompErr?.capability).toBe("createStyledComponent")

            var wakeErr: UnsupportedBackendCapabilityException? = null
            try {
                withMonitor.createScreenWakeLock()
            } catch (e: UnsupportedBackendCapabilityException) {
                wakeErr = e
            }
            expect(wakeErr?.capability).toBe("screenWakeLock")

            var clipErr: UnsupportedBackendCapabilityException? = null
            try {
                withMonitor.createClipboardService()
            } catch (e: UnsupportedBackendCapabilityException) {
                clipErr = e
            }
            expect(clipErr?.capability).toBe("clipboardService")

            val pref = withMonitor.createPreferenceStore("w4_default_pref")
            val cfgDir = withMonitor.createConfigDirectory("w4_default_cfg")
            val cacheDir = withMonitor.createCacheDirectory("w4_default_cache")
            val db = withMonitor.createDatabase("w4_default_db")
            val resResolver = withMonitor.createResourceResolver()
            expect(pref.isDisposed).toBe(false)
            expect(cfgDir.isDisposed).toBe(false)
            expect(cacheDir.isDisposed).toBe(false)
            expect(db.isDisposed).toBe(false)
            expect(resResolver.resolveString(ResourceID(0x7f090001, ResourceType.STRING, "missing_x", "x"))).toBe(null)
            pref.dispose(); cfgDir.dispose(); cacheDir.dispose(); db.dispose()
        } finally {
            GenericUI.resetForTests()
            if (prevFactory != null) GenericUI.initialize(prevFactory)
        }
    }

    test("IApplication default implementations and uninitialized capability guards") {
        val prevFactory = GenericUI.activeFactory
        FragmentRegistry.clear()
        try {
            GenericUI.resetForTests()
            val winNoFactory = Window("NoFactory")
            val iAppUninit = W4MinimalIApplication(winNoFactory)

            var uninitMult = false
            try { iAppUninit.supportsMultipleWindows } catch (_: NativeUninitializedException) { uninitMult = true }
            expect(uninitMult).toBe(true)

            var uninitDlg = false
            try { iAppUninit.supportsDialogWindows } catch (_: NativeUninitializedException) { uninitDlg = true }
            expect(uninitDlg).toBe(true)

            var uninitCanOpen = false
            try { iAppUninit.canOpenAdditionalWindow<W4DefaultMainFragment>() } catch (_: NativeUninitializedException) { uninitCanOpen = true }
            expect(uninitCanOpen).toBe(true)

            val factory = W4MinimalDefaultNativeFactory(backendTarget = BackendTarget.Swing)
            GenericUI.initialize(factory, "W4IAppTest")
            FragmentRegistry.register(W4DefaultMainFragment::class) { W4DefaultMainFragment() }
            FragmentRegistry.register(W4SecondaryFragment::class) { W4SecondaryFragment() }

            val win = Window("IAppHost")
            val app = W4MinimalIApplication(win)
            expect(app.mainIWindow === win).toBe(true)
            expect(app.backendName).toBe(factory.backendName)
            expect(app.backendTarget).toBe(BackendTarget.Swing)
            expect(app.systemOsName).toBe(BackendTarget.Swing.osFamilyName)
            expect(app.isSystem).toBe(true)
            expect(app.isDesktop).toBe(true)
            expect(app.isJvm).toBe(true)
            expect(app.isDesktopOrTerminal).toBe(true)
            expect(app.isOffline).toBe(false)
            expect(app.isOnline).toBe(true)
            expect(app.supportsMultipleWindows).toBe(true)
            expect(app.supportsDialogWindows).toBe(true)
            expect(app.canOpenAdditionalWindow<W4SecondaryFragment>()).toBe(false)
            FragmentRegistry.register(W4SecondaryFragment::class, multipleWindows = true) { W4SecondaryFragment() }
            expect(app.canOpenAdditionalWindow<W4SecondaryFragment>()).toBe(true)
            expect(app.supportsToolModalWindows).toBe(true)
            expect(app.supportsServices).toBe(false)
            expect(app.supportsCustomTitleBar).toBe(true)
            expect(app.supportsEmbeddedMenuBarInTitleBar).toBe(false)
            expect(app.supportsSystemMenuBar).toBe(false)
            expect(app.supportsSystemApplicationMenu).toBe(false)
            expect(app.supportsNavbarMenuBar).toBe(false)
            expect(app.supportsSystemTray).toBe(true)
            expect(app.supportsNativeFileDialogs).toBe(true)
            expect(app.supportsDirectorySelection).toBe(true)
            expect(app.supportsDirectFileSystemAccess).toBe(true)
            expect(app.supportsFullscreen).toBe(true)
            expect(app.supportsSystemThemeDetection).toBe(true)
            expect(app.supportsThemeAccentColor).toBe(true)
            expect(app.supportsHardwareGpuAcceleration).toBe(true)
            expect(app.isSplashScreenSupported).toBe(false)

            app.setSplashScreenStatus("Booting")
            app.setSplashScreenProgress(75)
            app.setSplashScreenError("Err")
            app.finishSplashScreen()

            val offCb: (Boolean) -> Unit = {}
            app.addOfflineListener(offCb)
            app.removeOfflineListener(offCb)
            app.setOnOfflineChanged(offCb)
            val themeCb: (ThemeMode) -> Unit = {}
            app.addThemeChangeListener(themeCb)
            app.removeThemeChangeListener(themeCb)
            app.setThemeConfig(ThemeConfig.DEFAULT)
            expect(app.getThemeConfig()).toBe(ThemeConfig.DEFAULT)
            expect(app.getResolvedTheme()).toBe(ThemeMode.LIGHT)

            val sheet = object : PrecompiledStyleSheet {
                override val name = "w4-sheet"
                override val sourcePath = "styles/w4.css"
                override val styleSheet = CssStyleSheet.empty()
                override val rawCss = ""
            }
            app.addStyleSheet("styles/w4.css")
            app.addStyleSheet(ResourceID(0x7f010011, ResourceType.STYLE, "w4_s", "styles/w4.css"))
            app.addStyleSheet(sheet)
            expect(app.removeStyleSheet("styles/w4.css")).toBe(false)
            expect(app.removeStyleSheet(ResourceID(0x7f010011, ResourceType.STYLE, "w4_s", "styles/w4.css"))).toBe(false)
            expect(app.removeStyleSheet(sheet)).toBe(false)
            expect(app.hasStyleSheet(sheet)).toBe(false)
            expect(app.getStyleSheets().isEmpty()).toBe(true)
            expect(app.getStyleSheetPaths().isEmpty()).toBe(true)

            val f1 = app.startFragment<W4DefaultMainFragment>()
            val f2 = app.startFragment<W4SecondaryFragment>("id" to "42", "flag" to true)
            val f3 = W4SecondaryFragment()
            val f4 = app.startFragment(f3, FragmentBundle.of("k" to "v"))
            expect(f1.arguments).toBeNull()
            expect(f2.arguments?.getString("id")).toBe("42")
            expect(f4 === f3).toBe(true)
            expect(f4.arguments?.getString("k")).toBe("v")

            app.dispose()
            iAppUninit.dispose()
        } finally {
            FragmentRegistry.clear()
            GenericUI.resetForTests()
            if (prevFactory != null) GenericUI.initialize(prevFactory)
        }
    }

    test("GenericUiLaunchSequence launchDesktop, non-Application IApplication, secondary target modes, and Application fragment hooks") {
        val prevFactory = GenericUI.activeFactory
        FragmentRegistry.clear()
        try {
            val factory = W4MinimalDefaultNativeFactory(monitorBounds = Rect(10, 20, 1280, 720))
            val iconRes = ResourceID(0x7f020099, ResourceType.DRAWABLE, "w4_app_icon", "drawable/w4_app_icon.png")
            val sheetRes = ResourceID(0x7f030099, ResourceType.STYLE, "w4_app_sheet", "styles/w4_app_sheet.css")
            val preSheet = object : PrecompiledStyleSheet {
                override val name = "w4_app_sheet"
                override val sourcePath = "styles/w4_app_sheet.css"
                override val styleSheet = CssStyleSheet.parse(".card { color: #123456; }")
                override val rawCss = ".card { color: #123456; }"
            }
            Resources.activeTable.registerStyleSheet(sheetRes, preSheet)

            var customPreparedCount = 0
            val customWin = Window(title = "")
            val customIApp = W4MinimalIApplication(customWin)
            customWin.addChild(Container())

            val customDescriptor = GenericUiAppDescriptor(
                appName = "CustomIApp",
                windowTitle = "Custom Title",
                windowWidth = 900,
                windowHeight = 600,
                minWindowWidth = 400,
                minWindowHeight = 300,
                windowAlwaysOnTop = true,
                windowAspectRatio = 16.0 / 9.0,
                themeMode = "dark",
                themeColor = "#ff5500",
                iconResourceId = iconRes,
                globalStyleSheetResourceId = sheetRes,
                globalStyleSheetPath = "styles/extra_nonexistent.css",
                precompiledStyleSheetInstaller = { customPreparedCount++ },
                fragmentRoutes = mapOf(W4SecondaryFragment::class to "/secondary"),
                applicationFactory = { customIApp }
            )
            val launchedCustom = GenericUiLaunchSequence.launch(
                factory = factory,
                args = arrayOf("--foo=bar"),
                descriptor = customDescriptor,
                initialLaunchArgs = FragmentBundle.of("init" to 7)
            )
            expect(launchedCustom === customIApp).toBe(true)
            expect(customIApp.runInvoked).toBe(1)
            expect(customPreparedCount).toBe(1)
            expect(customWin.getTitle()).toBe("Custom Title")
            expect(customWin.isAlwaysOnTop).toBe(true)
            expect(customWin.getMinWindowSize()).toEqual(Size(400, 300))
            expect(customWin.getAspectRatio()).toBe(16.0 / 9.0)
            customIApp.dispose()

            // Default Window() ("GenericUI" title) receives descriptor.windowTitle, whereas an explicit custom title is preserved
            val defaultTitleWin = Window()
            val defaultTitleApp = W4MinimalIApplication(defaultTitleWin)
            defaultTitleWin.addChild(Container())
            GenericUiLaunchSequence.launch(
                factory = factory,
                args = emptyArray(),
                descriptor = GenericUiAppDescriptor(
                    appName = "DefaultWinTitleApp",
                    windowTitle = "Overridden Default Title",
                    applicationFactory = { defaultTitleApp }
                )
            )
            expect(defaultTitleWin.getTitle()).toBe("Overridden Default Title")
            defaultTitleApp.dispose()

            val explicitTitleWin = Window(title = "Explicit Custom Title")
            val explicitTitleApp = W4MinimalIApplication(explicitTitleWin)
            explicitTitleWin.addChild(Container())
            GenericUiLaunchSequence.launch(
                factory = factory,
                args = emptyArray(),
                descriptor = GenericUiAppDescriptor(
                    appName = "ExplicitWinTitleApp",
                    windowTitle = "Ignored Descriptor Title",
                    applicationFactory = { explicitTitleApp }
                )
            )
            expect(explicitTitleWin.getTitle()).toBe("Explicit Custom Title")
            explicitTitleApp.dispose()

            // launchDesktop path
            val desktopApp = GenericUiLaunchSequence.launchDesktop(
                factory = factory,
                appProvider = { Application() },
                defaultFragmentFactory = { cli ->
                    W4DefaultMainFragment().apply {
                        arguments = FragmentBundle.fromCommandLineArgs(cli)
                    }
                },
                title = "Desktop Launch Title",
                args = arrayOf("--mode=preview")
            )
            expect(desktopApp.mainWindow.getTitle()).toBe("Desktop Launch Title")
            expect(desktopApp.mainWindow.fragmentContainer?.currentFragment != null).toBe(true)
            // Direct Application.createMainFragment & onCreateMainFragment overloads
            val createdFromBundle = desktopApp.createMainFragment(FragmentBundle.of("cliArgs" to listOf("--alpha")))
            val createdFromArray = desktopApp.createMainFragment(arrayOf("--beta"))
            val mountedFromBundle = desktopApp.onCreateMainFragment(FragmentBundle.of("x" to 1))
            val mountedFromArray = desktopApp.onCreateMainFragment(arrayOf("--gamma"))
            expect(createdFromBundle != null).toBe(true)
            expect(createdFromArray != null).toBe(true)
            expect(mountedFromBundle != null).toBe(true)
            expect(mountedFromArray != null).toBe(true)

            // Secondary target with SAME_WINDOW vs NEW_WINDOW and dialog fragment metadata
            FragmentRegistry.register(W4DefaultMainFragment::class) { W4DefaultMainFragment() }
            FragmentRegistry.register(W4SecondaryFragment::class) { W4SecondaryFragment() }
            FragmentRegistry.registerMetadata(
                W4DialogTargetFragment::class,
                FragmentMetadata(fragmentId = "w4-dialog", dialog = true)
            )
            FragmentRegistry.register(W4DialogTargetFragment::class) { W4DialogTargetFragment() }

            val secSameWinApp = GenericUiLaunchSequence.prepareApplication(
                factory = factory,
                args = arrayOf("--fragment=${FragmentRegistry.resolveFragmentId(W4SecondaryFragment::class)}", "--launch-mode=SAME_WINDOW"),
                descriptor = GenericUiAppDescriptor(
                    appName = "SecSameWin",
                    mainFragmentClass = W4DefaultMainFragment::class,
                    mainFragmentFactory = { W4DefaultMainFragment() },
                    applicationFactory = { Application(title = "SecSameWin") }
                )
            ) as Application
            expect(secSameWinApp.mainWindow.fragmentContainer?.currentFragment is W4SecondaryFragment).toBe(true)

            val dlgSuppressedApp = GenericUiLaunchSequence.prepareApplication(
                factory = factory,
                args = arrayOf("--fragment=w4-dialog"),
                descriptor = GenericUiAppDescriptor(
                    appName = "DlgSuppressed",
                    mainFragmentClass = W4DefaultMainFragment::class,
                    mainFragmentFactory = { W4DefaultMainFragment() },
                    applicationFactory = { Application(title = "DlgSuppressed") }
                )
            ) as Application
            expect(dlgSuppressedApp.suppressInitialMainWindowShow).toBe(true)

            // Application.removeStyleSheet and MainWindowState persistence branches
            val persistFactory = object : W4MinimalDefaultNativeFactory(monitorBounds = Rect(0, 0, 1440, 900)) {
                override val supportsWindowStatePersistence: Boolean = true
            }
            val persistApp = Application(title = "PersistWinApp")
            persistApp.persistMainWindowState = true
            persistApp.defaultMainWindowFullscreen = true
            persistApp.setDefaultMainWindowGeometry(960, 640, 100, 80)
            persistApp.addStyleSheet(preSheet)
            expect(persistApp.hasStyleSheet(preSheet)).toBe(true)
            expect(persistApp.removeStyleSheet(preSheet)).toBe(true)
            expect(persistApp.hasStyleSheet(preSheet)).toBe(false)
            persistApp.applyInitialMainWindowStateIfNeeded(persistFactory)
            expect(persistApp.mainWindow.isFullscreen()).toBe(true)
            persistApp.mainWindow.isVisible = false
            persistApp.mainWindow.isVisible = true
            persistApp.mainWindow.exitElementFullscreen()
            persistApp.mainWindow.setMinWindowSize(Size(300, 200))
            persistApp.mainWindow.setOnWindowFocusChanged { }
            (persistApp.mainWindow.nativeImpl as? W4WindowNativeImpl)?.focusCb?.invoke(false)

            desktopApp.dispose()
            secSameWinApp.dispose()
            dlgSuppressedApp.dispose()
            persistApp.dispose()
        } finally {
            FragmentRegistry.clear()
            GenericUI.resetForTests()
            if (prevFactory != null) GenericUI.initialize(prevFactory)
        }
    }

    test("StyledButton all constructors, theme icon tinting, visual states, and native sync") {
        val prevFactory = GenericUI.activeFactory
        try {
            val factory = W4MinimalDefaultNativeFactory()
            GenericUI.initialize(factory, "W4StyledBtn")

            val strId = ResourceID(0x7f040001, ResourceType.STRING, "w4_btn_lbl", "values/strings.xml")
            val iconId = ResourceID(0x7f040002, ResourceType.DRAWABLE, "w4_btn_ico", "drawable/w4_btn_ico.png")
            Resources.activeTable.registerString(strId, "Save Item")
            Resources.activeTable.registerDrawable(
                DrawableResource(iconId, format = "svg")
            )

            val b1 = StyledButton("Primary", BootstrapType.PRIMARY, BootstrapSize.LG, outline = true, classPrefix = "custom-btn")
            val img = Image(resId = iconId)
            val b2 = StyledButton(image = img, text = "WithImage", type = null, size = BootstrapSize.SM, outline = true)
            val b3 = StyledButton(textResId = iconId, iconResId = null) // drawable-only constructor branch
            val b4 = StyledButton(textResId = strId, iconResId = iconId) // string + icon constructor branch
            val b5 = StyledButton(iconRes = iconId, tooltipText = "Tip Text", type = BootstrapType.NONE, size = BootstrapSize.SM, outline = false)
            val b6 = StyledButton(textRes = strId, iconRes = iconId, type = BootstrapType.SUCCESS, size = BootstrapSize.MD, outline = false)

            expect(b1.componentClassPrefix).toBe("custom-btn")
            expect(b3.iconRes).toBe(iconId)
            expect(b3.text).toBe("")
            expect(b4.text).toBe("Save Item")
            expect(b4.iconRes).toBe(iconId)
            expect(b5.tooltipText).toBe("Tip Text")
            expect(b6.text).toBe("Save Item")

            b2.tintImageToTheme = true
            val specB2 = b2.resolveBaseVisualSpec()
            expect(specB2.textColor != null).toBe(true)
            expect(specB2.borderColor != null).toBe(true)

            val root = Container()
            val win = Window("StyledBtnHost")
            win.setContent(root)
            root.addChild(b2)
            root.addChild(b4)
            win.show(factory)

            val nativeB2 = b2.nativeImpl as W4StyledButtonNativeImpl
            val countBefore = nativeB2.setBaseCount
            b2.style.opacity = 0.7f
            b2.isEnabled = false
            b2.isEnabled = true
            b2.bootstrap.type = BootstrapType.INFO
            b2.text = "Updated"
            b2.onThemeChanged()
            expect(nativeB2.setBaseCount > countBefore).toBe(true)

            b2.isHovered = true
            b2.isFocused = true
            b2.isActivePressed = true
            expect(b2.resolveCurrentVisualSpec().backgroundColor != null || b2.resolveCurrentVisualSpec().textColor != null).toBe(true)
            b2.isEnabled = false
            expect(b2.resolveCurrentVisualSpec().backgroundColor != null || b2.resolveCurrentVisualSpec().textColor != null).toBe(true)

            win.close()
        } finally {
            GenericUI.resetForTests()
            if (prevFactory != null) GenericUI.initialize(prevFactory)
        }
    }

    test("AbstractComponent timers, context menu, pointer/key dispatch, scoped stylesheet, media & pseudo invalidation") {
        val prevFactory = GenericUI.activeFactory
        try {
            val factory = W4MinimalDefaultNativeFactory()
            GenericUI.initialize(factory, "W4AbstractComp")

            val unrealized = W4TestableComponent("div", "unrealized")
            var threwUninit = false
            try {
                unrealized.callRequireNativeImpl()
            } catch (_: NativeUninitializedException) {
                threwUninit = true
            }
            expect(threwUninit).toBe(true)

            val win = Window("CompHost")
            val root = Container().apply { addClass("parent-box") }
            val comp = W4TestableComponent(classPrefix = "w4-item", tagName = "button").apply {
                id = "w4-target"
                addClass("item-btn")
            }
            val childLabel = Label("Child").apply { addClass("child-lbl") }
            val containerChild = Container().apply { addClass("child-wrap") }
            containerChild.addChild(childLabel)
            root.addChild(comp)
            root.addChild(containerChild)
            win.setContent(root)
            win.show(factory)

            // ContextMenu + onContextMenu dispatch
            val cm = ContextMenu().apply {
                addItem(MenuItem("Copy"))
            }
            var ctxEventFired = 0
            comp.contextMenu = cm
            comp.onContextMenu = { ctxEventFired++ }
            comp.dispatchContextMenu(25f, 35f)
            expect(ctxEventFired).toBe(1)
            expect((cm.nativeImpl as W4ContextMenuNativeImpl).shownAtCalls).toBe(1)

            // Pointer enter/leave + key events
            var enterCount = 0
            var leaveCount = 0
            var keyDownCount = 0
            var keyUpCount = 0
            comp.onPointerEnter = { enterCount++ }
            comp.onPointerLeave = { leaveCount++ }
            comp.onKeyDown = { keyDownCount++ }
            comp.onKeyUp = { keyUpCount++ }

            comp.dispatchPointerEnter(PointerEvent(x = 5f, y = 5f))
            expect(comp.isHovered).toBe(true)
            expect(enterCount).toBe(1)
            comp.dispatchPointerLeave(PointerEvent(x = 500f, y = 500f))
            expect(comp.isHovered).toBe(false)
            expect(leaveCount).toBe(1)

            comp.triggerKeyDown(KeyEvent(key = "Enter"))
            comp.triggerKeyUp(KeyEvent(key = "Enter"))
            expect(keyDownCount).toBe(1)
            expect(keyUpCount).toBe(1)
            comp.isEnabled = false
            comp.triggerKeyDown(KeyEvent(key = "Enter"))
            expect(keyDownCount).toBe(1)
            comp.isEnabled = true

            // Timers (setTimeout, setInterval, clearTimeout, clearInterval, clearAllTimers)
            val t1 = comp.setTimeout(500) {}
            val t2 = comp.setInterval(500) {}
            val t3 = comp.setInterval(500) {}
            expect(t1 > 0 && t2 > 0 && t3 > 0).toBe(true)
            comp.clearTimeout(t1)
            comp.clearInterval(t2)
            comp.clearAllTimers()

            // Scoped stylesheet + media query bucket invalidation + pseudo invalidation
            comp.scopedStyleSheet = CssStyleSheet.parse(".item-btn { opacity: 0.85; }")
            val mediaSheet = CssStyleSheet.parse(
                """
                .parent-box:hover .child-lbl { color: #ff0000; }
                .item-btn { color: #111111; }
                @media (min-width: 900px) {
                    .child-wrap .child-lbl { color: #00aa00; }
                    .item-btn { color: #0000ff; }
                }
                """.trimIndent()
            )
            root.applyStyleSheet(mediaSheet, viewportWidthPx = 600)
            root.applyStyleSheet(mediaSheet, viewportWidthPx = 1200)
            root.isHovered = true
            root.isHovered = false
            expect(comp.resolveEffectiveStyle().opacity).toBe(0.85f)

            win.close()
        } finally {
            GenericUI.resetForTests()
            if (prevFactory != null) GenericUI.initialize(prevFactory)
        }
    }
}
