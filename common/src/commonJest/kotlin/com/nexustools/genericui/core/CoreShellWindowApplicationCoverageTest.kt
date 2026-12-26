package com.nexustools.genericui.core

import com.nexustools.genericui.component.action.Button
import com.nexustools.genericui.component.composite.Composite
import com.nexustools.genericui.component.dialog.DialogWindow
import com.nexustools.genericui.component.dock.DockPanel
import com.nexustools.genericui.component.dock.PanelWindow
import com.nexustools.genericui.component.fragment.AppFragment
import com.nexustools.genericui.component.fragment.Fragment
import com.nexustools.genericui.component.fragment.FragmentBundle
import com.nexustools.genericui.component.fragment.FragmentContainer
import com.nexustools.genericui.component.fragment.FragmentRegistry
import com.nexustools.genericui.component.fragment.IFragment
import com.nexustools.genericui.component.layout.Container
import com.nexustools.genericui.component.navigation.BottomNavigationBar
import com.nexustools.genericui.component.navigation.Navbar
import com.nexustools.genericui.component.shell.Application
import com.nexustools.genericui.component.shell.IApplication
import com.nexustools.genericui.component.shell.Menu
import com.nexustools.genericui.component.shell.MenuBar
import com.nexustools.genericui.component.shell.MenuItem
import com.nexustools.genericui.component.shell.SystemApplicationMenu
import com.nexustools.genericui.component.shell.Window
import com.nexustools.genericui.component.shell.canOpenAdditionalWindow
import com.nexustools.genericui.component.shell.startFragment
import com.nexustools.genericui.component.system.PreferenceChangeListener
import com.nexustools.genericui.component.typography.Label
import com.nexustools.genericui.enums.bootstrap.BootstrapType
import com.nexustools.genericui.enums.dialog.DialogPresentationStyle
import com.nexustools.genericui.enums.system.AppTarget
import com.nexustools.genericui.enums.system.BackendTarget
import com.nexustools.genericui.enums.ui.ThemeMode
import com.nexustools.genericui.enums.window.DisplayCutoutMode
import com.nexustools.genericui.enums.window.WindowState
import com.nexustools.genericui.event.KeyEvent
import com.nexustools.genericui.event.KeyShortcut
import com.nexustools.genericui.event.PointerDragManager
import com.nexustools.genericui.event.PointerEvent
import com.nexustools.genericui.event.PopupMouseCaptureManager
import com.nexustools.genericui.event.WheelEvent
import com.nexustools.genericui.exception.MultipleWindowsUnsupportedException
import com.nexustools.genericui.exception.NativeUninitializedException
import com.nexustools.genericui.exception.UnsupportedBackendCapabilityException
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
import com.nexustools.genericui.nativeimpl.system.PreferenceStoreNativeImpl
import com.nexustools.genericui.nativeimpl.system.SystemTrayNativeImpl
import com.nexustools.genericui.nativeimpl.tabs.TabContainerNativeImpl
import com.nexustools.genericui.nativeimpl.tabs.TabNativeImpl
import com.nexustools.genericui.nativeimpl.typography.MarkdownViewNativeImpl
import com.nexustools.genericui.nativeimpl.typography.TextNativeImpl
import com.nexustools.genericui.res.Resources
import com.nexustools.genericui.resources.ResourceID
import com.nexustools.genericui.resources.ResourceType
import com.nexustools.genericui.style.css.ComputedStyle
import com.nexustools.genericui.style.css.CssProperty
import com.nexustools.genericui.style.css.CssStyleSheet
import com.nexustools.genericui.style.css.PrecompiledStyleSheet
import com.nexustools.genericui.style.policy.StyleEngineMode
import com.nexustools.genericui.style.theme.SystemThemeDetector
import com.nexustools.genericui.style.theme.ThemeConfig
import com.nexustools.genericui.style.transition.CssTimingFunction
import com.nexustools.genericui.style.transition.CssTransitionSpec
import com.nexustools.genericui.window.IWindow
import com.nexustools.genericui.window.MainWindowSavedState
import com.nexustools.genericui.window.TitleBar
import com.nexustools.genericui.window.TitleCapabilities
import com.nexustools.genericui.window.WindowChromePreference
import com.nexustools.genericui.window.WindowChromeRole
import com.nexustools.genericui.window.WindowConfiguration
import com.nexustools.genericui.window.canOpenAdditionalWindow
import com.nexustools.genericui.window.startFragment
import com.nexustools.knode.codecs.BinaryValue
import com.nexustools.knode.jest.dsl.JestSuite
import com.nexustools.knode.jest.dsl.JestSuiteNode
import com.nexustools.knode.jest.dsl.jestSuite

private open class CoreCovNativeImpl(val tag: String) : NativeImpl<Any> {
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
    val attributes = linkedMapOf<String, String>()
    var lastComputedStyle: ComputedStyle? = null
    var onClickCb: (() -> Unit)? = null
    var onDoubleClickCb: (() -> Unit)? = null
    var onContextMenuCb: ((PointerEvent) -> Unit)? = null
    var onPointerDownCb: ((PointerEvent) -> Unit)? = null
    var onPointerMoveCb: ((PointerEvent) -> Unit)? = null
    var onPointerUpCb: ((PointerEvent) -> Unit)? = null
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
    override fun hasClass(className: String): Boolean = this.className.contains(className)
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
        if (value == null) attributes.remove(name) else attributes[name] = value
    }
    override fun getBounds(): Rect = Rect(1, 2, 120, 40)
    override fun applyComputedStyle(style: ComputedStyle) { lastComputedStyle = style }
    override fun setOnClick(listener: (() -> Unit)?) { onClickCb = listener }
    override fun setOnDoubleClick(listener: (() -> Unit)?) { onDoubleClickCb = listener }
    override fun setOnContextMenu(listener: ((PointerEvent) -> Unit)?) { onContextMenuCb = listener }
    override fun setOnPointerDown(listener: ((PointerEvent) -> Unit)?) { onPointerDownCb = listener }
    override fun setOnPointerMove(listener: ((PointerEvent) -> Unit)?) { onPointerMoveCb = listener }
    override fun setOnPointerUp(listener: ((PointerEvent) -> Unit)?) { onPointerUpCb = listener }
    override fun setOnPointerEnter(listener: ((PointerEvent) -> Unit)?) { onPointerEnterCb = listener }
    override fun setOnPointerLeave(listener: ((PointerEvent) -> Unit)?) { onPointerLeaveCb = listener }
    override fun setOnWheel(listener: ((WheelEvent) -> Unit)?) { onWheelCb = listener }
    override fun setOnKeyDown(listener: ((KeyEvent) -> Unit)?) { onKeyDownCb = listener }
    override fun setOnKeyUp(listener: ((KeyEvent) -> Unit)?) { onKeyUpCb = listener }
}

private class CoreCovContainerNativeImpl(prefix: String) : CoreCovNativeImpl(prefix), ContainerNativeImpl<Any> {
    val children = mutableListOf<NativeImpl<*>>()
    override fun addChildNative(childImpl: NativeImpl<*>, index: Int) {
        if (index in 0..children.size) children.add(index, childImpl) else children.add(childImpl)
    }
    override fun removeChildNative(childImpl: NativeImpl<*>) { children.remove(childImpl) }
    override fun clearChildrenNative() { children.clear() }
}

private class CoreCovButtonNativeImpl(prefix: String) : CoreCovNativeImpl(prefix), ButtonNativeImpl<Any> {
    private var text: String = ""
    private var icon: String? = null
    override fun setText(text: String) { this.text = text }
    override fun getText(): String = text
    override fun setIcon(icon: String?) { this.icon = icon }
    override fun getIcon(): String? = icon
}

private class CoreCovTextNativeImpl(prefix: String) : CoreCovNativeImpl(prefix), TextNativeImpl<Any> {
    private var text: String = ""
    private var maxLines: Int? = null
    override fun setText(text: String) { this.text = text }
    override fun getText(): String = text
    override fun setMaxLines(maxLines: Int?) { this.maxLines = maxLines }
    override fun getMaxLines(): Int? = maxLines
}

private class CoreCovMenuBarNativeImpl : CoreCovNativeImpl("menubar"), MenuBarNativeImpl<Any> {
    val items = mutableListOf<NativeImpl<*>>()
    override fun addChildNative(childImpl: NativeImpl<*>, index: Int) { items.add(childImpl) }
    override fun removeChildNative(childImpl: NativeImpl<*>) { items.remove(childImpl) }
    override fun clearChildrenNative() { items.clear() }
}

private class CoreCovMenuNativeImpl : CoreCovNativeImpl("menu"), MenuNativeImpl<Any> {
    private var label: String = ""
    private var icon: String? = null
    val items = mutableListOf<NativeImpl<*>>()
    override fun setLabel(label: String) { this.label = label }
    override fun getLabel(): String = label
    override fun setIcon(icon: String?) { this.icon = icon }
    override fun getIcon(): String? = icon
    override fun addChildNative(childImpl: NativeImpl<*>, index: Int) { items.add(childImpl) }
    override fun removeChildNative(childImpl: NativeImpl<*>) { items.remove(childImpl) }
    override fun clearChildrenNative() { items.clear() }
}

private class CoreCovMenuItemNativeImpl : CoreCovNativeImpl("menuitem"), MenuItemNativeImpl<Any> {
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

private class CoreCovContextMenuNativeImpl : CoreCovNativeImpl("contextmenu"), ContextMenuNativeImpl<Any> {
    var shownAtCount = 0
    override fun addChildNative(childImpl: NativeImpl<*>, index: Int) {}
    override fun removeChildNative(childImpl: NativeImpl<*>) {}
    override fun clearChildrenNative() {}
    override fun showAt(anchor: NativeImpl<*>?, x: Int, y: Int) { shownAtCount++ }
    override fun hide() {}
}

private class CoreCovNavbarNativeImpl : CoreCovNativeImpl("navbar"), NavbarNativeImpl<Any> {
    private var title: String = ""
    private var icon: String? = null
    private var showBrand: Boolean? = null
    override fun addChildNative(childImpl: NativeImpl<*>, index: Int) {}
    override fun removeChildNative(childImpl: NativeImpl<*>) {}
    override fun clearChildrenNative() {}
    override fun setBrandTitle(title: String) { this.title = title }
    override fun getBrandTitle(): String = title
    override fun setBrandIcon(icon: String?) { this.icon = icon }
    override fun getBrandIcon(): String? = icon
    override fun setShowBrand(show: Boolean?) { this.showBrand = show }
    override fun getShowBrand(): Boolean? = showBrand
}

private class CoreCovBottomNavNativeImpl : CoreCovNativeImpl("bottomnav"), BottomNavigationBarNativeImpl<Any> {
    var currentItems: List<Triple<String, String, String?>> = emptyList()
    var currentSelected: String? = null
    override fun setItems(items: List<Triple<String, String, String?>>) { this.currentItems = items }
    override fun setSelectedItemId(itemId: String) { currentSelected = itemId }
    override fun getSelectedItemId(): String? = currentSelected
    override fun setOnItemSelected(listener: ((String) -> Unit)?) {}
}

private class CoreCovWindowNativeImpl(
    override val supportsCustomTitleBar: Boolean = true,
    override val supportsEmbeddedMenuBarInTitleBar: Boolean = true,
    override val supportsMultiWindow: Boolean = true,
    private val titleCaps: TitleCapabilities = TitleCapabilities(
        supportsCustomTitleBar = true,
        supportsCustomComponents = true,
        supportsEmbeddedMenuBar = true
    )
) : CoreCovNativeImpl("window"), WindowNativeImpl<Any> {
    private var title: String = ""
    private var icon: String? = null
    private var size: Size = Size(1280, 800)
    private var posX: Int = 0
    private var posY: Int = 0
    private var hasPos: Boolean = false
    private var minSize: Size? = null
    private var alwaysOnTop: Boolean = false
    private var aspectRatio: Double? = null
    private var state: WindowState = WindowState.NORMAL
    private var fullscreen: Boolean = false
    private var fsElement: NativeImpl<*>? = null
    private var undecorated: Boolean = false
    var systemMoveCount: Int = 0
    var bringToFrontCount: Int = 0
    var showCount: Int = 0
    var closeCount: Int = 0
    var lastTitleBar: TitleBar? = null
    var lastMenuBar: MenuBarNativeImpl<*>? = null
    var lastNavBar: NativeImpl<*>? = null
    var lastBottomNav: NativeImpl<*>? = null
    var resizeListener: ((WindowConfiguration) -> Unit)? = null
    var stateListener: ((WindowState) -> Unit)? = null
    var movedListener: ((Int, Int) -> Unit)? = null
    var focusListener: ((Boolean) -> Unit)? = null
    var closeRequestedListener: (() -> Boolean)? = null
    var toolModalConfigured: Boolean = false

    override fun addChildNative(childImpl: NativeImpl<*>, index: Int) {}
    override fun removeChildNative(childImpl: NativeImpl<*>) {}
    override fun clearChildrenNative() {}
    override fun setTitle(title: String) { this.title = title }
    override fun getTitle(): String = title
    override fun setWindowIcon(iconPathOrSvg: String?) { icon = iconPathOrSvg }
    override fun setWindowSize(size: Size) { this.size = size }
    override fun getWindowSize(): Size = size
    override fun setWindowPosition(x: Int, y: Int) { posX = x; posY = y; hasPos = true }
    override fun getWindowPosition(): Point = Point(posX.toFloat(), posY.toFloat())
    override fun hasExplicitWindowPosition(): Boolean = hasPos
    override fun getMinWindowSize(): Size? = minSize
    override fun setMinWindowSize(minSize: Size?) { this.minSize = minSize }
    override fun setAlwaysOnTop(alwaysOnTop: Boolean) { this.alwaysOnTop = alwaysOnTop }
    override fun isAlwaysOnTop(): Boolean = alwaysOnTop
    override fun setAspectRatio(aspectRatio: Double?) { this.aspectRatio = aspectRatio }
    override fun getAspectRatio(): Double? = aspectRatio
    override fun setWindowState(state: WindowState) { this.state = state }
    override fun getWindowState(): WindowState = state
    override fun setFullscreen(fullscreen: Boolean, cutoutMode: DisplayCutoutMode) { this.fullscreen = fullscreen }
    override fun isFullscreen(): Boolean = fullscreen || fsElement != null
    override fun setFullscreenElement(elementImpl: NativeImpl<*>?, cutoutMode: DisplayCutoutMode) {
        fsElement = elementImpl
        fullscreen = elementImpl != null
    }
    override fun getFullscreenElement(): NativeImpl<*>? = fsElement
    override fun applyTitleBarInstructions(titleBar: TitleBar?) { lastTitleBar = titleBar }
    override fun setMenuBarNative(menuBarImpl: MenuBarNativeImpl<*>?) { lastMenuBar = menuBarImpl }
    override fun setNavBarNative(navBarImpl: NativeImpl<*>?) { lastNavBar = navBarImpl }
    override fun setBottomNavigationBarNative(bottomNavImpl: NativeImpl<*>?) { lastBottomNav = bottomNavImpl }
    override fun isUndecorated(): Boolean = undecorated
    override fun setUndecorated(undecorated: Boolean) { this.undecorated = undecorated }
    override fun startSystemMove() { systemMoveCount++ }
    override fun showWindow() { showCount++ }
    override fun closeWindow() { closeCount++ }
    override fun setOnWindowResize(listener: ((WindowConfiguration) -> Unit)?) { resizeListener = listener }
    override fun setOnWindowStateChanged(listener: ((WindowState) -> Unit)?) { stateListener = listener }
    override fun setOnWindowMoved(listener: ((Int, Int) -> Unit)?) { movedListener = listener }
    override fun setOnWindowFocusChanged(listener: ((Boolean) -> Unit)?) { focusListener = listener }
    override fun setOnWindowCloseRequested(listener: (() -> Boolean)?) { closeRequestedListener = listener }
    override fun configureAsToolModalWindow(
        ownerWindow: WindowNativeImpl<*>?,
        showInTaskbar: Boolean,
        minimizable: Boolean,
        alwaysOnTopOfOwner: Boolean
    ) { toolModalConfigured = true }
    override fun bringToFront() { bringToFrontCount++ }
    override fun getTitleCapabilities(): TitleCapabilities = titleCaps
}

private class CoreCovDialogNativeImpl : CoreCovNativeImpl("dialog"), DialogWindowNativeImpl<Any> {
    private var title: String = ""
    private var style: DialogPresentationStyle = DialogPresentationStyle.APPLICATION_MODAL
    var modalFlag: Boolean = true
    var fullscreenFlag: Boolean = false
    var closableFlag: Boolean = true
    var dismissBackdrop: Boolean = true
    var lastBounds: Rect? = null
    var showCount: Int = 0
    var closeCount: Int = 0
    var onClosedCb: (() -> Unit)? = null

    override fun addChildNative(childImpl: NativeImpl<*>, index: Int) {}
    override fun removeChildNative(childImpl: NativeImpl<*>) {}
    override fun clearChildrenNative() {}
    override fun setTitle(title: String) { this.title = title }
    override fun getTitle(): String = title
    override fun setPresentationStyle(style: DialogPresentationStyle) { this.style = style }
    override fun getPresentationStyle(): DialogPresentationStyle = style
    override fun setModal(modal: Boolean) { modalFlag = modal }
    override fun setFullscreen(fullscreen: Boolean) { fullscreenFlag = fullscreen }
    override fun setClosable(closable: Boolean) { closableFlag = closable }
    override fun setDismissOnBackdropClick(dismissOnBackdropClick: Boolean) { dismissBackdrop = dismissOnBackdropClick }
    override fun setBounds(x: Int, y: Int, width: Int, height: Int) { lastBounds = Rect(x, y, width, height) }
    override fun showDialog(ownerWindow: WindowNativeImpl<*>?) { showCount++ }
    override fun closeDialog() { closeCount++ }
    override fun setOnDialogClosed(listener: (() -> Unit)?) { onClosedCb = listener }
}

private class CoreCovAppNativeImpl : ApplicationNativeImpl<Any> {
    override val nativeApplication: Any = "core-cov-app"
    override var isDisposed: Boolean = false
    private var mode: ThemeMode = ThemeMode.AUTO
    private var color: String? = null
    private var config: ThemeConfig = ThemeConfig.DEFAULT
    val addedSheets = mutableListOf<PrecompiledStyleSheet>()
    val removedSheets = mutableListOf<PrecompiledStyleSheet>()
    var systemMenuImpl: MenuNativeImpl<*>? = null
    var systemMenuTitle: String? = null
    var exitCodeReceived: Int? = null
    var offlineCb: ((Boolean) -> Unit)? = null

    override fun dispose() { isDisposed = true }
    override fun setThemeMode(mode: ThemeMode) { this.mode = mode }
    override fun getThemeMode(): ThemeMode = mode
    override fun setThemeColor(colorHex: String?) { color = colorHex }
    override fun getThemeColor(): String? = color
    override fun setThemeConfig(config: ThemeConfig) { this.config = config }
    override fun getThemeConfig(): ThemeConfig = config
    override fun addStyleSheet(styleSheet: PrecompiledStyleSheet) { addedSheets.add(styleSheet) }
    override fun removeStyleSheet(styleSheet: PrecompiledStyleSheet) { removedSheets.add(styleSheet) }
    override fun setOnOfflineChanged(listener: ((Boolean) -> Unit)?) { offlineCb = listener }
    override fun setSystemApplicationMenu(menuImpl: MenuNativeImpl<*>?, appTitle: String?) {
        systemMenuImpl = menuImpl
        systemMenuTitle = appTitle
    }
    override fun runEventLoop(onStarted: () -> Unit) { onStarted() }
    override fun exitApplication(exitCode: Int) { exitCodeReceived = exitCode }
}

private class CoreCovNetworkMonitor : NetworkMonitorNativeImpl {
    override var isDisposed: Boolean = false
    var online: Boolean = true
    var listener: ((Boolean) -> Unit)? = null
    override fun dispose() { isDisposed = true }
    override fun isOnline(): Boolean = online
    override fun setOnConnectivityChanged(listener: ((Boolean) -> Unit)?) { this.listener = listener }
}

private class CoreCovPrefStoreNativeImpl(override val appName: String) : PreferenceStoreNativeImpl {
    override val storageLocationDescription: String = "memory://$appName"
    override val usesNativeChangeListener: Boolean = false
    override var isDisposed: Boolean = false
    private val map = linkedMapOf<String, BinaryValue>()
    private val listeners = mutableListOf<PreferenceChangeListener>()

    override fun writeValue(key: String, value: BinaryValue) { map[key] = value }
    override fun readValue(key: String): BinaryValue? = map[key]
    override fun contains(key: String): Boolean = key in map
    override fun keys(): Set<String> = map.keys.toSet()
    override fun remove(key: String) { map.remove(key) }
    override fun clear() { map.clear() }
    override fun flush(): Boolean = true
    override fun addChangeListener(listener: PreferenceChangeListener) { listeners.add(listener) }
    override fun removeChangeListener(listener: PreferenceChangeListener) { listeners.remove(listener) }
    override fun dispose() { isDisposed = true }
}

private class CoreCovFactory(
    override val backendTarget: BackendTarget = BackendTarget.Windows,
    override val supportsMultipleWindows: Boolean = true,
    override val supportsDialogWindows: Boolean = true,
    override val supportsSystemApplicationMenu: Boolean = true,
    override val supportsWindowStatePersistence: Boolean = true,
    override val isSplashScreenSupported: Boolean = true,
    private val monitorBounds: Rect? = Rect(0, 0, 1920, 1080),
    private val supportsCustomTitleBar: Boolean = true,
    private val canEmbedTitleBar: Boolean = true
) : NativeFactory {
    val createdWindows = mutableListOf<CoreCovWindowNativeImpl>()
    val createdDialogs = mutableListOf<CoreCovDialogNativeImpl>()
    var lastNetworkMonitor: CoreCovNetworkMonitor? = null
    val sharedPrefStore = CoreCovPrefStoreNativeImpl("CoreCovApp")
    var splashStatus: String? = null
    var splashProgress: Int? = null
    var splashError: String? = null
    var splashFinished = 0

    private fun unsupported(): Nothing = throw UnsupportedOperationException("Unused in CoreCovFactory")
    override val defaultTitleCapabilities: TitleCapabilities = TitleCapabilities(
        supportsCustomTitleBar = supportsCustomTitleBar,
        supportsCustomComponents = canEmbedTitleBar,
        supportsEmbeddedMenuBar = true
    )
    override fun getPrimaryMonitorBounds(): Rect? = monitorBounds
    override fun setSplashScreenStatus(statusText: String, type: BootstrapType) { splashStatus = "$statusText:$type" }
    override fun setSplashScreenProgress(progressPercent: Int, type: BootstrapType) { splashProgress = progressPercent }
    override fun setSplashScreenError(message: String, stackTrace: String?, title: String) { splashError = "$title:$message" }
    override fun finishSplashScreen() { splashFinished++ }

    override fun createApplication(): ApplicationNativeImpl<*> = CoreCovAppNativeImpl()
    override fun createWindow(): WindowNativeImpl<*> = CoreCovWindowNativeImpl(
        supportsCustomTitleBar = supportsCustomTitleBar,
        supportsEmbeddedMenuBarInTitleBar = true,
        supportsMultiWindow = supportsMultipleWindows,
        titleCaps = defaultTitleCapabilities
    ).also { createdWindows.add(it) }
    override fun createMenuBar(): MenuBarNativeImpl<*> = CoreCovMenuBarNativeImpl()
    override fun createMenu(): MenuNativeImpl<*> = CoreCovMenuNativeImpl()
    override fun createMenuItem(checkable: Boolean, radio: Boolean): MenuItemNativeImpl<*> = CoreCovMenuItemNativeImpl()
    override fun createContextMenu(): ContextMenuNativeImpl<*> = CoreCovContextMenuNativeImpl()
    override fun createDockWorkspace(): DockWorkspaceNativeImpl<*> = unsupported()
    override fun createDockArea(): DockAreaNativeImpl<*> = unsupported()
    override fun createDockGroup(): DockGroupNativeImpl<*> = unsupported()
    override fun createDockPanel(): DockPanelNativeImpl<*> = object : CoreCovNativeImpl("dockpanel"), DockPanelNativeImpl<Any> {
        private var t = ""
        private var collapsed = false
        private var floating = false
        override fun addChildNative(childImpl: NativeImpl<*>, index: Int) {}
        override fun removeChildNative(childImpl: NativeImpl<*>) {}
        override fun clearChildrenNative() {}
        override fun setTitle(title: String) { t = title }
        override fun getTitle(): String = t
        override fun setIcon(icon: String?) {}
        override fun setCollapsed(collapsed: Boolean) { this.collapsed = collapsed }
        override fun isCollapsed(): Boolean = collapsed
        override fun setFloating(floating: Boolean) { this.floating = floating }
        override fun isFloating(): Boolean = floating
        override fun setHeaderActions(actions: List<com.nexustools.genericui.component.dock.DockHeaderAction>) {}
    }
    override fun createDockWindow(): DockWindowNativeImpl<*> = unsupported()
    override fun createToolPalette(): ToolPaletteNativeImpl<*> = unsupported()
    override fun createContainer(classPrefix: String): ContainerNativeImpl<*> = CoreCovContainerNativeImpl(classPrefix)
    override fun createStyledContainer(classPrefix: String, tagName: String): StyledContainerNativeImpl<*> =
        object : CoreCovNativeImpl(classPrefix), StyledContainerNativeImpl<Any> {
            private var visuals = com.nexustools.genericui.style.css.StyledVisualSpec()
            override fun addChildNative(childImpl: NativeImpl<*>, index: Int) {}
            override fun removeChildNative(childImpl: NativeImpl<*>) {}
            override fun clearChildrenNative() {}
            override fun setStyledVisuals(visuals: com.nexustools.genericui.style.css.StyledVisualSpec) { this.visuals = visuals }
            override fun getStyledVisuals(): com.nexustools.genericui.style.css.StyledVisualSpec = visuals
        }
    override fun createBookContainer(): BookContainerNativeImpl<*> = unsupported()
    override fun createScrollView(): ScrollViewNativeImpl<*> = unsupported()
    override fun createDivider(): DividerNativeImpl<*> = object : CoreCovNativeImpl("hr"), DividerNativeImpl<Any> {}
    override fun createText(tagName: String, classPrefix: String): TextNativeImpl<*> = CoreCovTextNativeImpl(classPrefix)
    override fun createMarkdownView(): MarkdownViewNativeImpl<*> = unsupported()
    override fun createImage(): ImageNativeImpl<*> = unsupported()
    override fun createTable(): TableNativeImpl<*> = unsupported()
    override fun createButton(classPrefix: String): ButtonNativeImpl<*> = CoreCovButtonNativeImpl(classPrefix)
    override fun createStyledButton(classPrefix: String): StyledButtonNativeImpl<*> = unsupported()
    override fun createDropdown(): DropdownNativeImpl<*> = unsupported()
    override fun createTextInput(multiline: Boolean): TextInputNativeImpl<*> = unsupported()
    override fun createStyledTextInput(multiline: Boolean, classPrefix: String): StyledTextInputNativeImpl<*> = unsupported()
    override fun createSelect(editable: Boolean): SelectNativeImpl<*> = unsupported()
    override fun createCheckbox(switchStyle: Boolean, radioStyle: Boolean): CheckboxNativeImpl<*> = unsupported()
    override fun createRangeSlider(): RangeSliderNativeImpl<*> = unsupported()
    override fun createTab(closable: Boolean): TabNativeImpl<*> = unsupported()
    override fun createTabContainer(): TabContainerNativeImpl<*> = unsupported()
    override fun createNavbar(): NavbarNativeImpl<*> = CoreCovNavbarNativeImpl()
    override fun createBottomNavigationBar(): BottomNavigationBarNativeImpl<*> = CoreCovBottomNavNativeImpl()
    override fun createProgressBar(): ProgressBarNativeImpl<*> = unsupported()
    override fun createSpinner(): SpinnerNativeImpl<*> = unsupported()
    override fun createPopover(): PopoverNativeImpl<*> = unsupported()
    override fun createDialogWindow(): DialogWindowNativeImpl<*> = CoreCovDialogNativeImpl().also { createdDialogs.add(it) }
    override fun createFileBrowserDialog(): FileBrowserDialogNativeImpl = unsupported()
    override fun createStandardDialogs(): StandardDialogsNativeImpl = unsupported()
    override fun createLazyList(): LazyListNativeImpl<*> = unsupported()
    override fun createLazyGrid(): LazyGridNativeImpl<*> = unsupported()
    override fun createTreeView(): TreeViewNativeImpl<*> = unsupported()
    override fun createPermissionManager(): PermissionManagerNativeImpl = unsupported()
    override fun createSystemTray(): SystemTrayNativeImpl = unsupported()
    override fun createNetworkMonitor(): NetworkMonitorNativeImpl = CoreCovNetworkMonitor().also { lastNetworkMonitor = it }
    override fun createPreferenceStore(appName: String): PreferenceStoreNativeImpl = sharedPrefStore
}

private class MinimalDefaultImplsNativeFactory(
    override val backendTarget: BackendTarget = BackendTarget.Swing
) : NativeFactory {
    private fun unsupported(): Nothing = throw UnsupportedOperationException("Minimal")
    override fun createApplication(): ApplicationNativeImpl<*> = CoreCovAppNativeImpl()
    override fun createWindow(): WindowNativeImpl<*> = CoreCovWindowNativeImpl()
    override fun createMenuBar(): MenuBarNativeImpl<*> = CoreCovMenuBarNativeImpl()
    override fun createMenu(): MenuNativeImpl<*> = CoreCovMenuNativeImpl()
    override fun createMenuItem(checkable: Boolean, radio: Boolean): MenuItemNativeImpl<*> = CoreCovMenuItemNativeImpl()
    override fun createContextMenu(): ContextMenuNativeImpl<*> = CoreCovContextMenuNativeImpl()
    override fun createDockWorkspace(): DockWorkspaceNativeImpl<*> = unsupported()
    override fun createDockArea(): DockAreaNativeImpl<*> = unsupported()
    override fun createDockGroup(): DockGroupNativeImpl<*> = unsupported()
    override fun createDockPanel(): DockPanelNativeImpl<*> = object : CoreCovNativeImpl("dockpanel"), DockPanelNativeImpl<Any> {
        private var t = ""
        private var collapsed = false
        private var floating = false
        override fun addChildNative(childImpl: NativeImpl<*>, index: Int) {}
        override fun removeChildNative(childImpl: NativeImpl<*>) {}
        override fun clearChildrenNative() {}
        override fun setTitle(title: String) { t = title }
        override fun getTitle(): String = t
        override fun setIcon(icon: String?) {}
        override fun setCollapsed(collapsed: Boolean) { this.collapsed = collapsed }
        override fun isCollapsed(): Boolean = collapsed
        override fun setFloating(floating: Boolean) { this.floating = floating }
        override fun isFloating(): Boolean = floating
        override fun setHeaderActions(actions: List<com.nexustools.genericui.component.dock.DockHeaderAction>) {}
    }
    override fun createDockWindow(): DockWindowNativeImpl<*> = unsupported()
    override fun createToolPalette(): ToolPaletteNativeImpl<*> = unsupported()
    override fun createContainer(classPrefix: String): ContainerNativeImpl<*> = CoreCovContainerNativeImpl(classPrefix)
    override fun createStyledContainer(classPrefix: String, tagName: String): StyledContainerNativeImpl<*> =
        object : CoreCovNativeImpl(classPrefix), StyledContainerNativeImpl<Any> {
            private var visuals = com.nexustools.genericui.style.css.StyledVisualSpec()
            override fun addChildNative(childImpl: NativeImpl<*>, index: Int) {}
            override fun removeChildNative(childImpl: NativeImpl<*>) {}
            override fun clearChildrenNative() {}
            override fun setStyledVisuals(visuals: com.nexustools.genericui.style.css.StyledVisualSpec) { this.visuals = visuals }
            override fun getStyledVisuals(): com.nexustools.genericui.style.css.StyledVisualSpec = visuals
        }
    override fun createBookContainer(): BookContainerNativeImpl<*> = unsupported()
    override fun createScrollView(): ScrollViewNativeImpl<*> = unsupported()
    override fun createDivider(): DividerNativeImpl<*> = object : CoreCovNativeImpl("hr"), DividerNativeImpl<Any> {}
    override fun createText(tagName: String, classPrefix: String): TextNativeImpl<*> = CoreCovTextNativeImpl(classPrefix)
    override fun createMarkdownView(): MarkdownViewNativeImpl<*> = unsupported()
    override fun createImage(): ImageNativeImpl<*> = unsupported()
    override fun createTable(): TableNativeImpl<*> = unsupported()
    override fun createButton(classPrefix: String): ButtonNativeImpl<*> = CoreCovButtonNativeImpl(classPrefix)
    override fun createStyledButton(classPrefix: String): StyledButtonNativeImpl<*> = unsupported()
    override fun createDropdown(): DropdownNativeImpl<*> = unsupported()
    override fun createTextInput(multiline: Boolean): TextInputNativeImpl<*> = unsupported()
    override fun createStyledTextInput(multiline: Boolean, classPrefix: String): StyledTextInputNativeImpl<*> = unsupported()
    override fun createSelect(editable: Boolean): SelectNativeImpl<*> = unsupported()
    override fun createCheckbox(switchStyle: Boolean, radioStyle: Boolean): CheckboxNativeImpl<*> = unsupported()
    override fun createRangeSlider(): RangeSliderNativeImpl<*> = unsupported()
    override fun createTab(closable: Boolean): TabNativeImpl<*> = unsupported()
    override fun createTabContainer(): TabContainerNativeImpl<*> = unsupported()
    override fun createNavbar(): NavbarNativeImpl<*> = CoreCovNavbarNativeImpl()
    override fun createBottomNavigationBar(): BottomNavigationBarNativeImpl<*> = CoreCovBottomNavNativeImpl()
    override fun createProgressBar(): ProgressBarNativeImpl<*> = unsupported()
    override fun createSpinner(): SpinnerNativeImpl<*> = unsupported()
    override fun createPopover(): PopoverNativeImpl<*> = unsupported()
    override fun createDialogWindow(): DialogWindowNativeImpl<*> = CoreCovDialogNativeImpl()
    override fun createFileBrowserDialog(): FileBrowserDialogNativeImpl = unsupported()
    override fun createStandardDialogs(): StandardDialogsNativeImpl = unsupported()
    override fun createLazyList(): LazyListNativeImpl<*> = unsupported()
    override fun createLazyGrid(): LazyGridNativeImpl<*> = unsupported()
    override fun createTreeView(): TreeViewNativeImpl<*> = unsupported()
    override fun createPermissionManager(): PermissionManagerNativeImpl = unsupported()
    override fun createSystemTray(): SystemTrayNativeImpl = unsupported()
    override fun createNetworkMonitor(): NetworkMonitorNativeImpl = CoreCovNetworkMonitor()
}

@AppFragment(targets = [AppTarget.COMMON], label = "CoreCovFrag", route = "corecov")
private class CoreCovFragment : Fragment() {
    var createdWith: FragmentBundle? = null
    override fun onCreate(savedState: FragmentBundle?) {
        super.onCreate(savedState)
        createdWith = savedState
    }
}

private class CoreCovCustomComponent : AbstractComponent("cov-comp", htmlTag = "genericui:cov-comp") {
    var nativeCreated = false
    override val supportsFocus: Boolean = true
    override fun createNativeImpl(factory: NativeFactory): NativeImpl<*> {
        nativeCreated = true
        return CoreCovNativeImpl("cov-comp")
    }
}

private class CoreCovComposite : Composite("cov-composite") {
    val innerLabel = Label("inner")
    var themeChangeCount = 0
    init {
        addCompositeChild(innerLabel)
    }
    override fun onThemeChanged() {
        super.onThemeChanged()
        themeChangeCount++
    }
}

private class BareIWindowImpl(
    override val titleCapabilities: TitleCapabilities = TitleCapabilities(
        supportsCustomTitleBar = true,
        supportsCustomComponents = true
    )
) : IWindow {
    override var isDisposed: Boolean = false
    override fun dispose() { isDisposed = true }
    override val windowId: String = "bare-win-1"
    override val ownerWindow: IWindow? = null
    override val childWindows: List<IWindow> = emptyList()
    private var titleState = "Bare"
    private var iconState: String? = null
    private var titleBarState: TitleBar? = null
    private var sizeState = Size(640, 480)
    override var windowBounds: Rect = Rect(0, 0, 640, 480)
    private var windowStateVal = WindowState.NORMAL
    private var fs = false
    private var content: Container? = null
    private var fc: FragmentContainer? = null
    override val isWindowShown: Boolean = true
    override val isVisible: Boolean = true
    override val isWindowFocused: Boolean = true
    override val isClosable: Boolean = true
    override val isMinimizable: Boolean = true
    override val isMaximizable: Boolean = true
    override val isResizable: Boolean = true
    override val isModal: Boolean = false
    override val isToolWindow: Boolean = false
    override val isAlwaysOnTop: Boolean = false
    override fun getTitle(): String = titleState
    override fun setTitle(title: String) { titleState = title }
    override fun getWindowIcon(): String? = iconState
    override fun setWindowIcon(iconPathOrSvg: String?) { iconState = iconPathOrSvg }
    override fun getTitleBar(): TitleBar? = titleBarState
    override fun setTitleBar(titleBar: TitleBar?) { titleBarState = titleBar }
    override fun getWindowSize(): Size = sizeState
    override fun setWindowSize(size: Size) { sizeState = size }
    override fun getWindowState(): WindowState = windowStateVal
    override fun setWindowState(state: WindowState) { windowStateVal = state }
    override fun isFullscreen(): Boolean = fs
    override fun setFullscreen(fullscreen: Boolean, cutoutMode: DisplayCutoutMode) { fs = fullscreen }
    override fun show(factory: NativeFactory?) {}
    override fun hide() {}
    override fun close() {}
    override fun minimize() {}
    override fun maximize() {}
    override fun restore() {}
    override fun focus() {}
    override fun bringToFront() {}
    override fun setContent(container: Container) {
        content = container
        if (container is FragmentContainer) fc = container
    }
    override fun getContent(): Container? = content
    override val fragmentContainer: FragmentContainer? get() = fc
    override fun getOrCreateFragmentContainer(): FragmentContainer {
        return fc ?: FragmentContainer(null, null).also {
            it.hostingIWindow = this
            fc = it
            content = it
        }
    }
    override fun setOnWindowResize(listener: ((WindowConfiguration) -> Unit)?) {}
    override fun setOnWindowFocusChanged(listener: ((Boolean) -> Unit)?) {}
    override fun setOnWindowCloseRequested(listener: (() -> Boolean)?) {}
}

private class BareIApplicationImpl(override val mainWindow: Window) : IApplication {
    override var isDisposed: Boolean = false
    override fun dispose() { isDisposed = true }
    private var content: Container? = null
    private var menuBar: MenuBar? = null
    private var titleBar: TitleBar? = null
    private var themeMode: ThemeMode = ThemeMode.AUTO
    private var themeColor: String? = null
    override var persistMainWindowState: Boolean = true
    override var defaultMainWindowFullscreen: Boolean = false
    private val prefs = com.nexustools.genericui.component.system.PreferenceStore("bare-iapp")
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
    override fun getPreferenceStore(): com.nexustools.genericui.component.system.PreferenceStore = prefs
    override fun run(factory: NativeFactory) {}
    override fun exit(exitCode: Int) {}
}

private class TestCustomApp : Application(title = "CustomAppTitle") {
    var startedCount = 0
    var appMenuInstalledCount = 0
    override fun onInstallSystemApplicationMenu(menu: SystemApplicationMenu) {
        appMenuInstalledCount++
        menu.addItem("About", shortcut = KeyShortcut.parse("Ctrl+I")) {}
        menu.addCheckItem("Auto Check", checked = true) {}
        menu.addSeparator()
        val sub = Menu("Tools").apply { addItem("Inspect") {} }
        menu.addSubmenu(sub)
    }
    override fun onApplicationStarted() {
        startedCount++
    }
}

@JestSuite
val coreShellWindowApplicationCoverageSuite: JestSuiteNode = jestSuite("CoreShellWindowApplicationCoverageTest") {

    var savedFactory: NativeFactory? = null
    var savedThemeConfig: ThemeConfig = ThemeConfig.DEFAULT
    var savedThemeMode: ThemeMode = ThemeMode.AUTO
    var savedAppName: String = "GenericUI"
    var savedOverrideTheme: ThemeMode? = null

    beforeEach {
        savedFactory = GenericUI.activeFactory
        savedThemeConfig = GenericUI.defaultThemeConfig
        savedThemeMode = GenericUI.defaultThemeMode
        savedAppName = GenericUI.applicationName
        savedOverrideTheme = SystemThemeDetector.overrideDetectedTheme
        Application.current?.dispose()
        Window.clearShownWindowsForTests()
        GenericUI.activeFactory = null
    }

    afterEach {
        com.nexustools.genericui.component.fragment.FragmentLaunchCoordinator.resetForTests(clearPlatformLauncher = true)
        FragmentRegistry.unregister(CoreCovFragment::class)
        Application.current?.dispose()
        Window.clearShownWindowsForTests()
        GenericUI.activeFactory = savedFactory
        GenericUI.defaultThemeConfig = savedThemeConfig
        GenericUI.defaultThemeMode = savedThemeMode
        GenericUI.applicationName = savedAppName
        SystemThemeDetector.overrideDetectedTheme = savedOverrideTheme
        SystemThemeDetector.onThemeAppliedHook = null
        SystemThemeDetector.onThemeConfigChangedHook = null
        SystemThemeDetector.onStyleSheetChangedHook = null
        AbstractComponent.systemCssAnimationHook = null
        AbstractComponent.systemCssAnimationDisposeHook = null
    }

    it("exercises NativeFactory default implementations and capability exceptions") {
        val factory = MinimalDefaultImplsNativeFactory(BackendTarget.Web)
        expect(factory.backendName).toEqual("Web (HTML5 / JS / Wasm)")
        expect(factory.defaultTitleCapabilities.supportsCustomTitleBar).toBe(true)
        expect(factory.usesBrowserManagedImageLoading).toBe(false)
        expect(factory.supportsNativeHtmlLabelFor).toBe(true)
        expect(factory.supportsMultipleWindows).toBe(true)
        expect(factory.supportsDialogWindows).toBe(true)
        expect(factory.supportsToolModalWindows).toBe(true)
        expect(factory.supportsServices).toBe(false)
        expect(factory.supportsSystemMenuBar).toBe(false)
        expect(factory.supportsSystemApplicationMenu).toBe(false)
        expect(factory.supportsSystemTray).toBe(true)
        expect(factory.supportsScreenWakeLock).toBe(false)
        expect(factory.supportsClipboardService).toBe(false)
        expect(factory.supportsDirectorySelection).toBe(true)
        expect(factory.supportsDirectFileSystemAccess).toBe(true)
        expect(factory.providesNativeNavigationChrome).toBe(false)
        expect(factory.supportsWindowStatePersistence).toBe(false)
        expect(factory.getPrimaryMonitorBounds()).toBeNull()
        expect(factory.isWindowRectOnScreen(Rect(0, 0, 100, 100))).toBe(true)
        expect(factory.isStyleSheetEngineEnabled).toBe(true)
        expect(factory.defaultAntialiasing).toBe(true)
        expect(factory.layoutFactory).toBeDefined()
        expect(factory.displayDensityScale).toEqual(1f)
        expect(factory.isSplashScreenSupported).toBe(false)
        factory.setSplashScreenStatus("Loading")
        factory.setSplashScreenProgress(50)
        factory.setSplashScreenError("Err")
        factory.finishSplashScreen()
        expect(factory.unwrapHostFactory() === factory).toBe(true)
        expect(factory.ignoresAestheticStylesOnStandardComponents).toBe(true)

        val c = factory.createContainer("box", "div")
        expect(c.componentClassPrefix).toEqual("box")
        expect(factory.createUiThreadDispatcher()).toBeDefined()
        expect(factory.createUiTimerScheduler()).toBeDefined()
        expect(factory.createAnimationScheduler()).toBeDefined()
        expect(factory.createPreferenceStore("nf-test").appName).toEqual("nf-test")
        expect(factory.createConfigDirectory("nf-test", "sub")).toBeDefined()
        expect(factory.createCacheDirectory("nf-test", "sub")).toBeDefined()
        expect(factory.createDatabase("nf-db", null, 1)).toBeDefined()
        expect(factory.createResourceResolver()).toBeDefined()
        factory.configureKNodeRuntime()
        expect(factory.createExtensionNativeImpl(Container())).toBeNull()

        var threwStyled = false
        try { factory.createStyledComponent() } catch (_: UnsupportedBackendCapabilityException) { threwStyled = true }
        expect(threwStyled).toBe(true)

        var threwWake = false
        try { factory.createScreenWakeLock() } catch (_: UnsupportedBackendCapabilityException) { threwWake = true }
        expect(threwWake).toBe(true)

        var threwClip = false
        try { factory.createClipboardService() } catch (_: UnsupportedBackendCapabilityException) { threwClip = true }
        expect(threwClip).toBe(true)
    }

    it("exercises IApplication and IWindow DefaultImpls with uninitialized and active factories") {
        FragmentRegistry.register(CoreCovFragment::class, multipleWindows = true) { CoreCovFragment() }
        val mainWin = Window("Main")
        val bareApp: IApplication = BareIApplicationImpl(mainWin)
        val bareWin: IWindow = BareIWindowImpl()

        // Uninitialized capability checks throw NativeUninitializedException
        var threwAppMulti = false
        try { bareApp.supportsMultipleWindows } catch (_: NativeUninitializedException) { threwAppMulti = true }
        expect(threwAppMulti).toBe(true)
        var threwAppDialog = false
        try { bareApp.supportsDialogWindows } catch (_: NativeUninitializedException) { threwAppDialog = true }
        expect(threwAppDialog).toBe(true)
        var threwAppCanOpen = false
        try { bareApp.canOpenAdditionalWindow<CoreCovFragment>() } catch (_: NativeUninitializedException) { threwAppCanOpen = true }
        expect(threwAppCanOpen).toBe(true)

        var threwWinMulti = false
        try { bareWin.supportsMultipleWindows } catch (_: NativeUninitializedException) { threwWinMulti = true }
        expect(threwWinMulti).toBe(true)
        var threwWinDialog = false
        try { bareWin.supportsDialogWindows } catch (_: NativeUninitializedException) { threwWinDialog = true }
        expect(threwWinDialog).toBe(true)
        var threwWinCanOpen = false
        try { bareWin.canOpenAdditionalWindow<CoreCovFragment>() } catch (_: NativeUninitializedException) { threwWinCanOpen = true }
        expect(threwWinCanOpen).toBe(true)

        // With active factory
        val factory = CoreCovFactory(backendTarget = BackendTarget.Kde)
        GenericUI.initialize(factory)
        expect(bareApp.mainIWindow === mainWin).toBe(true)
        expect(bareApp.backendName).toEqual("Linux (KDE Plasma)")
        expect(bareApp.backendTarget).toEqual(BackendTarget.Kde)
        expect(bareApp.systemOsName).toEqual("Linux")
        expect(bareApp.isSystem).toBe(true)
        expect(bareApp.isDesktop).toBe(true)
        expect(bareApp.isTerminal).toBe(false)
        expect(bareApp.isDesktopOrTerminal).toBe(true)
        expect(bareApp.isNativeDesktop).toBe(true)
        expect(bareApp.isLinux).toBe(true)
        expect(bareApp.isMobile).toBe(false)
        expect(bareApp.isApple).toBe(false)
        expect(bareApp.isUnix).toBe(true)
        expect(bareApp.isPosix).toBe(true)
        expect(bareApp.isNative).toBe(true)
        expect(bareApp.isJvm).toBe(false)
        expect(bareApp.isTouchPrimary).toBe(false)
        expect(bareApp.isBrowser).toBe(false)
        expect(bareApp.titleCapabilities).toBeDefined()
        expect(bareApp.supportsMultipleWindows).toBe(true)
        expect(bareApp.supportsDialogWindows).toBe(true)
        expect(bareApp.canOpenAdditionalWindow<CoreCovFragment>()).toBe(true)
        expect(bareApp.supportsToolModalWindows).toBe(true)
        expect(bareApp.supportsServices).toBe(false)
        expect(bareApp.supportsCustomTitleBar).toBe(true)
        expect(bareApp.supportsEmbeddedMenuBarInTitleBar).toBe(true)
        expect(bareApp.supportsSystemMenuBar).toBe(false)
        expect(bareApp.supportsSystemApplicationMenu).toBe(true)
        expect(bareApp.supportsNavbarMenuBar).toBe(false)
        expect(bareApp.supportsSystemTray).toBe(true)
        expect(bareApp.supportsNativeFileDialogs).toBe(true)
        expect(bareApp.supportsDirectorySelection).toBe(true)
        expect(bareApp.supportsDirectFileSystemAccess).toBe(true)
        expect(bareApp.supportsFullscreen).toBe(true)
        expect(bareApp.supportsSystemThemeDetection).toBe(true)
        expect(bareApp.supportsThemeAccentColor).toBe(true)
        expect(bareApp.supportsHardwareGpuAcceleration).toBe(true)
        expect(bareApp.isOffline).toBe(false)
        expect(bareApp.isOnline).toBe(true)
        bareApp.addOfflineListener {}
        bareApp.removeOfflineListener {}
        bareApp.setOnOfflineChanged(null)
        expect(bareApp.getResolvedTheme()).toBeDefined()
        bareApp.addThemeChangeListener {}
        bareApp.removeThemeChangeListener {}
        bareApp.setThemeConfig(ThemeConfig.DEFAULT)
        expect(bareApp.getThemeConfig()).toEqual(ThemeConfig.DEFAULT)
        bareApp.addStyleSheet("a.css")
        bareApp.addStyleSheet(Resources.GENERICUI)
        val dummySheet = object : PrecompiledStyleSheet {
            override val name = "d"
            override val sourcePath = "d.css"
            override val cssResourcePath = "d.css"
            override val styleSheet = CssStyleSheet.empty()
            override val rawCss = ""
        }
        bareApp.addStyleSheet(dummySheet)
        expect(bareApp.removeStyleSheet("a.css")).toBe(false)
        expect(bareApp.removeStyleSheet(Resources.GENERICUI)).toBe(false)
        expect(bareApp.removeStyleSheet(dummySheet)).toBe(false)
        expect(bareApp.hasStyleSheet("a.css")).toBe(false)
        expect(bareApp.hasStyleSheet(Resources.GENERICUI)).toBe(false)
        expect(bareApp.hasStyleSheet(dummySheet)).toBe(false)
        expect(bareApp.getStyleSheets()).toEqual(emptyList<PrecompiledStyleSheet>())
        expect(bareApp.getStyleSheetPaths()).toEqual(emptyList<String>())
        expect(bareApp.isSplashScreenSupported).toBe(true)
        bareApp.setSplashScreenStatus("ok")
        bareApp.setSplashScreenProgress(10)
        bareApp.setSplashScreenError("err")
        bareApp.finishSplashScreen()

        val started1 = bareApp.startFragment<CoreCovFragment>("k" to "v")
        expect(started1.createdWith?.getString("k")).toEqual("v")
        val started2 = bareApp.startFragment<CoreCovFragment>(launchArgs = FragmentBundle.of("n" to 2))
        expect(started2.createdWith?.getInt("n")).toEqual(2)
        val started3 = bareApp.startFragment(CoreCovFragment(), FragmentBundle.of("m" to 3))
        expect(started3.createdWith?.getInt("m")).toEqual(3)

        // IWindow DefaultImpls
        val iconRes = ResourceID(0x7e010001, ResourceType.DRAWABLE, "ic_win", "drawable/ic_win.svg")
        bareWin.setWindowIcon(iconRes)
        expect(bareWin.getWindowIcon()).toEqual("gui/drawable/ic_win.svg")
        expect(bareWin.getMinWindowSize()).toBeNull()
        bareWin.setMinWindowSize(Size(100, 100))
        expect(bareWin.getAspectRatio()).toBeNull()
        bareWin.setAspectRatio(16, 9)
        var threwRatio = false
        try { bareWin.setAspectRatio(0, 9) } catch (_: IllegalArgumentException) { threwRatio = true }
        expect(threwRatio).toBe(true)
        bareWin.setAlwaysOnTop(true)
        expect(bareWin.isUndecorated).toBe(false)
        bareWin.setUndecorated(true)
        bareWin.startSystemMove()
        expect(bareWin.canApplyChromePreference(WindowChromePreference.SYSTEM_DEFAULT)).toBe(true)
        expect(bareWin.canApplyChromePreference(WindowChromePreference.CUSTOM_OVERLAY_CHROME)).toBe(true)
        expect(bareWin.canApplyChromePreference(WindowChromePreference.BORDERLESS)).toBe(true)
        expect(bareWin.applyChromePreference(WindowChromePreference.SYSTEM_DEFAULT)).toBe(true)
        expect(bareWin.applyChromePreference(WindowChromePreference.CUSTOM_OVERLAY_CHROME)).toBe(true)
        expect(bareWin.applyChromePreference(WindowChromePreference.BORDERLESS)).toBe(true)
        val bareNoOverlay = BareIWindowImpl(TitleCapabilities(supportsCustomTitleBar = false, supportsCustomComponents = false, isTitleBarRequired = true))
        expect(bareNoOverlay.applyChromePreference(WindowChromePreference.CUSTOM_OVERLAY_CHROME)).toBe(false)

        expect(bareWin.supportsMultipleWindows).toBe(true)
        expect(bareWin.supportsDialogWindows).toBe(true)
        expect(bareWin.canOpenAdditionalWindow<CoreCovFragment>()).toBe(true)
        val wf1 = bareWin.startFragment<CoreCovFragment>("wk" to "wv")
        expect(bareWin.activeFragment === wf1).toBe(true)
        val wf2 = bareWin.startFragment<CoreCovFragment>(launchArgs = FragmentBundle.of("wk" to "wv2"))
        expect(wf2.createdWith?.getString("wk")).toEqual("wv2")
        expect(bareWin.popFragmentBackStack()).toBe(true)
        bareWin.startFragment(CoreCovFragment(), FragmentBundle.of("wk" to "wv3"))
        bareWin.setOnWindowStateChanged(null)
        bareWin.addOnWindowFocusChanged {}
        bareWin.removeOnWindowFocusChanged {}
        bareWin.addOnWindowTitleChanged {}
        bareWin.removeOnWindowTitleChanged {}
    }

    it("exercises Window lifecycle, fullscreen, titlebar, resize clamping, and attached child windows") {
        val factory = CoreCovFactory()
        GenericUI.initialize(factory)

        val win = Window("Initial", Size(800, 600))
        // Empty show throws IllegalStateException
        var threwEmpty = false
        try { win.show() } catch (_: IllegalStateException) { threwEmpty = true }
        expect(threwEmpty).toBe(true)

        // Unshown operations throw NativeUninitializedException
        var threwFront = false
        try { win.bringToFront() } catch (_: NativeUninitializedException) { threwFront = true }
        expect(threwFront).toBe(true)
        var threwFocus = false
        try { win.focus() } catch (_: NativeUninitializedException) { threwFocus = true }
        expect(threwFocus).toBe(true)
        var threwMove = false
        try { win.startSystemMove() } catch (_: NativeUninitializedException) { threwMove = true }
        expect(threwMove).toBe(true)

        val root = Container()
        val childBtn = Button("ClickMe")
        root.addChild(childBtn)
        win.setContent(root)

        val tbBtn1 = Button("TB1")
        val tbBtn2 = Button("TB2")
        val tb = TitleBar().apply { addLeading(tbBtn1); addTrailing(tbBtn2) }
        var titleBarChangedCount = 0
        val tbListener: (TitleBar?) -> Unit = { titleBarChangedCount++ }
        win.addOnTitleBarChangedListener(tbListener)
        win.setTitleBar(tb)
        expect(titleBarChangedCount).toEqual(1)
        win.removeOnTitleBarChangedListener(tbListener)

        val menuBar = MenuBar().addMenu(Menu("File").apply { addItem("Open") {} })
        win.setMenuBar(menuBar)
        expect(win.getMenuBar() === menuBar).toBe(true)
        val navBar = Navbar("Brand")
        win.setNavBar(navBar)
        expect(win.getNavBar() === navBar).toBe(true)
        val bottomNav = BottomNavigationBar().addItem("home", "Home")
        win.setBottomNavigationBar(bottomNav)
        expect(win.getBottomNavigationBar() === bottomNav).toBe(true)

        val titles = mutableListOf<String>()
        val titleListener: (String) -> Unit = { titles.add(it) }
        win.addOnWindowTitleChanged(titleListener)
        win.setTitle("Updated")
        expect(titles).toEqual(listOf("Updated"))
        win.removeOnWindowTitleChanged(titleListener)
        win.setTitle("Updated2")
        expect(titles).toEqual(listOf("Updated"))

        val iconRes = ResourceID(0x7e010002, ResourceType.DRAWABLE, "app_icon", "drawable/app_icon.png")
        win.setWindowIcon(iconRes)
        expect(win.getWindowIconResource()).toEqual(iconRes)
        expect(win.getWindowIcon()).toEqual(com.nexustools.genericui.resources.ResourceResolver.getUrl(iconRes))

        win.setAlwaysOnTop(true)
        expect(win.isAlwaysOnTop).toBe(true)
        win.setUndecorated(true)
        expect(win.isUndecorated).toBe(true)

        // Show hidden path
        win.hide()
        win.show(factory)
        expect(win.isWindowShown).toBe(true)
        expect(win.isVisible).toBe(false)
        win.isVisible = true
        expect(win.isVisible).toBe(true)

        val nativeWin = factory.createdWindows.first()
        win.startSystemMove()
        expect(nativeWin.systemMoveCount).toEqual(1)

        // Focus & bringToFront with attached PanelWindow and DialogWindow
        val panelWin = PanelWindow("Tool", DockPanel("p1", "P1"), ownerWindow = win)
        panelWin.setContent(Container().apply { addChild(Label("Tool")) })
        panelWin.show(factory)
        val dlgWin = DialogWindow("Dlg").apply { setContent(Container().apply { addChild(Label("Dlg")) }) }
        dlgWin.open(win)

        val focusEvents = mutableListOf<Boolean>()
        val focusListener: (Boolean) -> Unit = { focusEvents.add(it) }
        win.addOnWindowFocusChanged(focusListener)
        win.focus()
        expect(focusEvents).toEqual(listOf(true))
        win.bringToFront()
        expect(nativeWin.bringToFrontCount >= 2).toBe(true)
        win.removeOnWindowFocusChanged(focusListener)

        // Geometry, minWindowSize, aspect ratio, bounds, and resize callbacks
        win.setAspectRatio(16.0 / 9.0)
        win.setMinWindowSize(Size(320, 180))
        expect(win.getMinWindowSize()).toEqual(Size(320, 180))
        win.windowBounds = Rect(50, 60, 960, 540)
        expect(win.windowBounds.x).toEqual(50)
        nativeWin.setWindowPosition(100, 120)
        nativeWin.movedListener?.invoke(100, 120)
        expect(win.windowBounds.x).toEqual(100)

        val observedStates = mutableListOf<WindowState>()
        win.setOnWindowStateChanged { observedStates.add(it) }
        val resizeConfigs = mutableListOf<WindowConfiguration>()
        win.setOnWindowResize { resizeConfigs.add(it) }

        // Native resize with wrong aspect ratio triggers clamp
        nativeWin.resizeListener?.invoke(WindowConfiguration(widthPx = 800, heightPx = 800, windowState = WindowState.NORMAL, isFullscreen = false))
        expect(resizeConfigs.isNotEmpty()).toBe(true)

        // Fullscreen element + switch + exit
        win.requestElementFullscreen(childBtn, DisplayCutoutMode.ALWAYS)
        expect(win.isFullscreen()).toBe(true)
        expect(childBtn.isFullscreen()).toBe(true)
        win.requestElementFullscreen(root, DisplayCutoutMode.SHORT_EDGES)
        expect(childBtn.isFullscreen()).toBe(false)
        win.setFullscreen(false)
        expect(win.isFullscreen()).toBe(false)

        // Native resize enters & exits fullscreen
        nativeWin.setFullscreen(true)
        nativeWin.resizeListener?.invoke(WindowConfiguration(widthPx = 1920, heightPx = 1080, windowState = WindowState.FULLSCREEN, isFullscreen = true))
        expect(win.isFullscreen()).toBe(true)
        nativeWin.setFullscreen(false)
        nativeWin.setWindowState(WindowState.NORMAL)
        nativeWin.resizeListener?.invoke(WindowConfiguration(widthPx = 1200, heightPx = 800, windowState = WindowState.NORMAL, isFullscreen = false))
        expect(win.isFullscreen()).toBe(false)

        // Minimize / Maximize / Restore / State changed
        win.maximize()
        expect(win.getWindowState()).toEqual(WindowState.MAXIMIZED)
        win.minimize()
        expect(win.getWindowState()).toEqual(WindowState.MINIMIZED)
        win.restore()
        expect(win.getWindowState()).toEqual(WindowState.NORMAL)
        win.setWindowState(WindowState.FULLSCREEN)
        expect(win.isFullscreen()).toBe(true)
        win.setWindowState(WindowState.NORMAL)
        expect(win.isFullscreen()).toBe(false)

        // TitleBar stylesheet propagation & stale component detachment
        val sheet = CssStyleSheet.parse("button { color: #112233; }")
        win.applyStyleSheet(sheet, 1280)
        win.refreshTitleBar()
        val tb2 = TitleBar().apply { addLeading(tbBtn1) }
        win.setTitleBar(tb2)
        expect(tbBtn2.mountedInTitleBar).toBe(false)

        // Key down / up dispatch to descendants
        var downFired = 0
        var upFired = 0
        childBtn.onKeyDown = { downFired++ }
        childBtn.onKeyUp = { upFired++ }
        win.triggerKeyDown(KeyEvent(key = "A", code = "KeyA"))
        win.triggerKeyUp(KeyEvent(key = "A", code = "KeyA"))
        expect(downFired).toEqual(1)
        expect(upFired).toEqual(1)

        // Fragment helpers on Window
        val f1 = CoreCovFragment()
        val f2 = CoreCovFragment()
        win.setFragment(f1)
        win.pushFragment(f2)
        expect(win.popFragment()).toBe(true)
        expect(win.goForward()).toBe(true)
        win.replaceFragment(CoreCovFragment())

        // Single-window factory throws MultipleWindowsUnsupportedException on second window
        val singleFactory = CoreCovFactory(supportsMultipleWindows = false)
        val wSingle1 = Window("S1").apply { setContent(Container().apply { addChild(Label("1")) }) }
        val wSingle2 = Window("S2").apply { setContent(Container().apply { addChild(Label("2")) }) }
        wSingle1.show(singleFactory)
        var threwMulti = false
        try { wSingle2.show(singleFactory) } catch (_: MultipleWindowsUnsupportedException) { threwMulti = true }
        expect(threwMulti).toBe(true)
        wSingle1.close()
        win.close()
    }

    it("exercises Application lifecycle, SystemApplicationMenu, stylesheets, themes, offline state, and window state persistence") {
        val factory = CoreCovFactory(supportsSystemApplicationMenu = true, supportsWindowStatePersistence = true)
        val app = TestCustomApp().apply {
            exitWhenNoFragmentsOpen = false
        }

        // Pre-seed saved window state in PreferenceStore
        val saved = MainWindowSavedState(x = 120, y = 80, width = 1024, height = 768, fullscreen = false, windowState = WindowState.MAXIMIZED)
        factory.sharedPrefStore.writeValue(MainWindowSavedState.PREF_KEY, saved.toBinaryValue())

        app.mainFragmentFactory = { args -> CoreCovFragment().also { it.arguments = args } }
        app.launchArguments = FragmentBundle.of("launchKey" to "launchVal")
        app.setDefaultMainWindowGeometry(900, 700, 40, 50)

        // Stylesheet add / has / remove before run
        app.addStyleSheet("custom/theme-extra.css")
        expect(app.hasStyleSheet("custom/theme-extra.css")).toBe(true)
        expect(app.getStyleSheetPaths().contains("custom/theme-extra.css")).toBe(true)
        app.addStyleSheet(Resources.GENERICUI)
        expect(app.hasStyleSheet(Resources.GENERICUI)).toBe(true)
        val customPrecompiled = object : PrecompiledStyleSheet {
            override val name = "app_extra"
            override val sourcePath = "styles/app_extra.scss"
            override val cssResourcePath = "styles/app_extra.css"
            override val styleSheet = CssStyleSheet.parse(".cov-composite { opacity: 0.9; }")
            override val rawCss = ""
        }
        app.addStyleSheet(customPrecompiled)
        expect(app.hasStyleSheet(customPrecompiled)).toBe(true)

        val comp = CoreCovComposite()
        app.setContent(Container().apply { addChild(comp) })

        app.run(factory)
        expect(app.startedCount).toEqual(1)
        expect(app.appMenuInstalledCount).toEqual(1)
        expect(app.systemApplicationMenu).toBeDefined()
        app.systemApplicationMenu?.addItem("Dynamic") {}
        app.systemApplicationMenu?.clear()

        // Splash screen methods
        expect(app.isSplashScreenSupported).toBe(true)
        app.setSplashScreenStatus("Ready", BootstrapType.SUCCESS)
        app.setSplashScreenProgress(100, BootstrapType.SUCCESS)
        app.setSplashScreenError("Warn", "trace", "Warning")
        app.finishSplashScreen()
        expect(factory.splashStatus).toEqual("Ready:SUCCESS")
        expect(factory.splashProgress).toEqual(100)
        expect(factory.splashError).toEqual("Warning:Warn")
        expect(factory.splashFinished >= 2).toBe(true)

        // Theme management & system theme observer
        val seenThemes = mutableListOf<ThemeMode>()
        val themeListener: (ThemeMode) -> Unit = { seenThemes.add(it) }
        app.addThemeChangeListener(themeListener)
        app.setThemeMode(ThemeMode.AUTO)
        SystemThemeDetector.overrideDetectedTheme = ThemeMode.DARK
        SystemThemeDetector.notifySystemThemeChanged(ThemeMode.DARK)
        expect(app.getResolvedTheme()).toEqual(ThemeMode.DARK)
        app.setThemeColor("#123456")
        expect(app.getThemeColor()).toEqual("#123456")
        app.setThemeConfig(ThemeConfig.DEFAULT.withMode(ThemeMode.LIGHT))
        expect(app.getThemeMode()).toEqual(ThemeMode.LIGHT)
        app.removeThemeChangeListener(themeListener)

        // Offline listeners + simulated offline + native monitor callback
        val offlineEvents = mutableListOf<Boolean>()
        val offListener: (Boolean) -> Unit = { offlineEvents.add(it) }
        app.addOfflineListener(offListener)
        app.setOnOfflineChanged { offlineEvents.add(it) }
        app.setSimulatedOffline(true)
        expect(app.isOffline).toBe(true)
        expect(app.isOnline).toBe(false)
        app.setSimulatedOffline(null)
        factory.lastNetworkMonitor?.listener?.invoke(false)
        expect(offlineEvents.contains(true)).toBe(true)
        app.removeOfflineListener(offListener)

        // FragmentHost delegation on Application
        val f1 = CoreCovFragment()
        val f2 = CoreCovFragment()
        app.setFragment(f1)
        app.pushFragment(f2)
        expect(app.canGoBack).toBe(true)
        expect(app.backStackDepth).toEqual(1)
        expect(app.popFragment()).toBe(true)
        expect(app.canGoForward).toBe(true)
        expect(app.forwardStackDepth).toEqual(1)
        expect(app.goForward()).toBe(true)
        app.replaceFragment(CoreCovFragment())
        expect(app.hasAnyOpenFragment()).toBe(true)

        // Stylesheet removal
        expect(app.removeStyleSheet("custom/theme-extra.css")).toBe(true)
        expect(app.removeStyleSheet(Resources.GENERICUI)).toBe(true)
        expect(app.removeStyleSheet(customPrecompiled)).toBe(true)
        expect(app.removeStyleSheet("nonexistent.css")).toBe(false)

        // Window state persistence flush & exit
        app.mainWindow.setWindowSize(Size(1100, 820))
        app.flushPendingMainWindowState()
        app.exit(0)
        expect(app.mainWindow.isWindowShown).toBe(false)
    }

    it("exercises DialogWindow lifecycle, button bars, bounds, and vetoed close") {
        val factory = CoreCovFactory()
        GenericUI.initialize(factory)

        val owner = Window("Owner").apply { setContent(Container().apply { addChild(Label("Owner")) }) }
        owner.show(factory)

        val dlg = DialogWindow("Initial Dialog", modal = true, presentationStyle = DialogPresentationStyle.APPLICATION_MODAL)
        dlg.setTitle("Renamed Dialog")
        expect(dlg.getTitle()).toEqual("Renamed Dialog")
        dlg.setWindowIcon("icon.svg")
        expect(dlg.getWindowIcon()).toEqual("icon.svg")

        val tbComp = Label("Header")
        val tb = TitleBar().apply { addLeading(tbComp) }
        dlg.setTitleBar(tb)
        expect(dlg.getTitleBar() === tb).toBe(true)

        dlg.setPreferredSize(Size(400, 300))
        dlg.setPreferredSize(null)
        dlg.setWindowSize(Size(500, 360))
        dlg.setMinWindowSize(Size(550, 420))
        expect(dlg.getWindowSize()).toEqual(Size(550, 420))
        dlg.setMinWindowSize(null)
        dlg.windowBounds = Rect(10, 20, 600, 440)
        expect(dlg.windowBounds).toEqual(Rect(10, 20, 600, 440))

        var resizeCount = 0
        dlg.setOnWindowResize { resizeCount++ }
        dlg.windowBounds = Rect(15, 25, 620, 460)
        expect(resizeCount).toEqual(1)

        var leftClicked = 0
        var rightClicked = 0
        var closeBtnClicked = 0
        dlg.addLeftButton("Help") { leftClicked++ }
        dlg.addLeftButton("More") {}
        dlg.addRightButton("Apply") { rightClicked++ }
        dlg.addCloseButton("Done") { closeBtnClicked++ }
        expect(dlg.leftButtonBarGroup.children.isNotEmpty()).toBe(true)
        expect(dlg.rightButtonBarGroup.children.isNotEmpty()).toBe(true)

        // Unshown focus/bringToFront throw
        var threwDlgFocus = false
        try { dlg.focus() } catch (_: NativeUninitializedException) { threwDlgFocus = true }
        expect(threwDlgFocus).toBe(true)
        var threwDlgFront = false
        try { dlg.bringToFront() } catch (_: NativeUninitializedException) { threwDlgFront = true }
        expect(threwDlgFront).toBe(true)

        val body = Container().apply { addChild(Label("Body")) }
        dlg.setContent(body)
        expect(dlg.getContent() === body).toBe(true)

        dlg.open(owner)
        expect(dlg.isWindowShown).toBe(true)
        dlg.focus()
        dlg.bringToFront()
        dlg.isClosable = false
        dlg.dismissOnBackdropClick = false
        dlg.isModal = false
        dlg.presentationStyle = DialogPresentationStyle.SHEET_PULL_DOWN
        dlg.setFullscreen(true)
        expect(dlg.isFullscreen()).toBe(true)
        dlg.setWindowState(WindowState.MAXIMIZED)
        expect(dlg.getWindowState()).toEqual(WindowState.MAXIMIZED)
        dlg.minimize()
        dlg.maximize()
        dlg.restore()
        expect(dlg.getWindowState()).toEqual(WindowState.NORMAL)

        // Vetoed close
        var allowClose = false
        var onClosedCalled = 0
        dlg.onCloseHandler = { onClosedCalled++ }
        dlg.setOnWindowCloseRequested { allowClose }
        dlg.close()
        expect(dlg.isWindowShown).toBe(true)
        expect(onClosedCalled).toEqual(0)

        allowClose = true
        dlg.close()
        expect(dlg.isWindowShown).toBe(false)
        expect(onClosedCalled).toEqual(1)

        dlg.clearButtons()
        dlg.show(factory)
        dlg.hide()
        expect(dlg.isWindowShown).toBe(false)

        // Unsupported dialog backend throws
        val noDlgFactory = CoreCovFactory(supportsDialogWindows = false)
        val unsupportedDlg = DialogWindow("Blocked")
        var threwUnsupported = false
        try { unsupportedDlg.open(null.also { GenericUI.initialize(noDlgFactory) }) } catch (_: UnsupportedBackendCapabilityException) {
            threwUnsupported = true
        }
        expect(threwUnsupported).toBe(true)
        owner.close()
    }

    it("exercises MenuItem constructors, setters, and mutation propagation") {
        val factory = CoreCovFactory()
        GenericUI.initialize(factory)

        var mutatedCount = 0
        val menu = Menu("File")
        val item1 = MenuItem("Save", icon = "save.png", shortcutText = "Ctrl+S", checked = true, disabled = true) {}
        item1.onMenuMutated = { mutatedCount++ }
        val resId = ResourceID(0x7e010003, ResourceType.DRAWABLE, "ic_open", "drawable/ic_open.svg")
        val item2 = MenuItem("Open", iconRes = resId, shortcutText = "Ctrl+O", checked = false, disabled = false) {}

        menu.addItem(item1)
        menu.addItem(item2)

        val win = Window("MenuWin").apply {
            setMenuBar(MenuBar().addMenu(menu))
            setContent(Container().apply { addChild(Label("Content")) })
        }
        win.show(factory)

        item1.setLabel("Save As")
        expect(item1.getLabel()).toEqual("Save As")
        item1.setIconResource(resId)
        expect(item1.getIcon()).toEqual("gui/drawable/ic_open.svg")
        item1.setShortcutText("Ctrl+Shift+S")
        expect(item1.getShortcutText()).toBeDefined()
        item1.setChecked(false)
        expect(item1.isChecked()).toBe(false)
        item1.isVisible = false
        item1.isEnabled = true
        expect(mutatedCount >= 5).toBe(true)
        win.close()
    }

    it("exercises AbstractComponent attributes, styles, events, timers, drag, and fullscreen delegation") {
        val factory = CoreCovFactory()
        GenericUI.initialize(factory)

        val comp = CoreCovCustomComponent()
        val delegateComp = CoreCovCustomComponent()
        val root = Container().apply {
            addChild(comp)
            addChild(delegateComp)
        }
        val win = Window("CompWin").apply { setContent(root) }
        win.show(factory)

        val sheet = CssStyleSheet.parse("""
            @media (min-width: 900px) {
                .cov-comp { opacity: 0.85; }
            }
        """.trimIndent())
        win.applyStyleSheet(sheet, 1000)
        expect(comp.resolveActiveMediaQueryBucket(1000)).toBeDefined()
        expect(comp.isStyledForCurrentTheme()).toBe(true)
        expect(comp.isStyledAtViewportAndTheme(1000)).toBe(true)

        // Attributes and special data-* sync
        comp.surfaceThemeOverride = ThemeMode.DARK
        comp.surfaceThemeOverride = ThemeMode.LIGHT
        comp.surfaceThemeOverride = ThemeMode.AUTO
        comp.surfaceThemeOverride = null
        comp.styleEngineMode = StyleEngineMode.CUSTOM
        expect(comp.isHostedInCustomStyleEngine()).toBe(true)
        comp.styleEngineMode = StyleEngineMode.NATIVE
        comp.styleEngineMode = StyleEngineMode.INHERIT
        comp.isWindowDragRegion = true
        comp.windowChromeRole = WindowChromeRole.DRAG_REGION
        comp.setAttribute("data-style-engine", "custom")
        comp.setAttribute("data-surface-theme", "dark")
        comp.setAttribute("data-window-drag-region", "true")
        comp.setAttribute("custom-attr", "val")
        expect(comp.getAttributes()["custom-attr"]).toEqual("val")
        comp.removeAttribute("data-style-engine")
        comp.removeAttribute("data-surface-theme")
        comp.removeAttribute("data-window-drag-region")
        comp.removeAttribute("data-window-chrome-role")
        comp.removeAttribute("custom-attr")

        comp.htmlTag = "genericui:custom-tag"
        comp.id = "comp-id-1"
        comp.tooltipText = "Hint"
        expect(comp.tooltipText).toEqual("Hint")
        expect(comp.bounds).toEqual(Rect(1, 2, 120, 40))

        // Style mutations & animation frame
        comp.style.opacity = 0.7f
        expect(comp.resolveEffectiveStyle().opacity).toBeDefined()
        comp.applyCssAnimationFrameInternal(ComputedStyle(opacity = 0.5f))
        comp.applyAnimatedOpacityForTransition(0.4f)
        expect(comp.animatedOpacity).toBeDefined()

        // Focusability & active pressed & hover
        comp.focusableOverride = false
        expect(comp.isFocusable).toBe(false)
        comp.focusableOverride = null
        comp.setFocusable(false)
        comp.setFocusable(true)
        comp.isFocused = true
        comp.clearFocusedFromAncestorSuppression()
        comp.isActivePressed = true
        expect(comp.isActivePressed).toBe(true)
        comp.dispatchPointerEnter(PointerEvent(1f, 2f))
        expect(comp.isHovered).toBe(true)
        comp.dispatchPointerLeave(PointerEvent(1f, 2f))
        expect(comp.isHovered).toBe(false)

        // Event handlers & context menu
        var ctxFired = 0
        comp.onContextMenu { ctxFired++ }
        comp.dispatchContextMenu(10f, 12f)
        expect(ctxFired).toEqual(1)

        comp.setOnDoubleClick {}
        comp.setOnPointerDown {}
        comp.setOnPointerMove {}
        comp.setOnPointerUp {}
        comp.setOnWheel {}
        comp.setOnKeyDown {}
        comp.setOnKeyUp {}

        // Timers
        val t1 = comp.setTimeout(50) {}
        val t2 = comp.setInterval(50) {}
        comp.clearTimeout(t1)
        comp.clearInterval(t2)
        comp.clearAllTimers()

        // Popup capture & pointer drag
        comp.hookMouseWhenPopupVisible = true
        PopupMouseCaptureManager.unregisterPopup(comp)
        var dragEnded = false
        val session = comp.startPointerDrag(
            initialEvent = PointerEvent(0f, 0f),
            onDragMove = {},
            onDragEnd = { _, _ -> dragEnded = true }
        )
        expect(comp.isPointerDragging).toBe(true)
        session.cancel()
        expect(dragEnded).toBe(true)

        // Fullscreen delegate & listener Disposable
        var fsEvents = 0
        val sub = comp.addFullscreenListener { fsEvents++ }
        comp.fullscreenDelegate = delegateComp
        expect(comp.toggleFullscreen(DisplayCutoutMode.SHORT_EDGES)).toBe(true)
        expect(comp.isFullscreen()).toBe(true)
        comp.setFullscreen(false)
        expect(comp.isFullscreen()).toBe(false)
        sub.dispose()
        comp.removeFullscreenListener {}

        win.close()
    }
}
