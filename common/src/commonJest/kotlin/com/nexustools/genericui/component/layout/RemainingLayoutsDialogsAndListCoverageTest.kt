package com.nexustools.genericui.component.layout

import com.nexustools.genericui.component.action.Button
import com.nexustools.genericui.component.dialog.OptionDialogItem
import com.nexustools.genericui.component.dialog.OptionsDialog
import com.nexustools.genericui.component.fragment.Fragment
import com.nexustools.genericui.component.fragment.FragmentBundle
import com.nexustools.genericui.component.fragment.FragmentMetadata
import com.nexustools.genericui.component.fragment.FragmentRegistry
import com.nexustools.genericui.component.lazy.LazyAdapter
import com.nexustools.genericui.component.lazy.LazyList
import com.nexustools.genericui.component.lazy.ViewHolder
import com.nexustools.genericui.component.media.Image
import com.nexustools.genericui.component.navigation.Navbar
import com.nexustools.genericui.component.shell.Application
import com.nexustools.genericui.component.shell.MenuBar
import com.nexustools.genericui.component.shell.Window
import com.nexustools.genericui.component.tabs.ButtonTab
import com.nexustools.genericui.component.tabs.Tab
import com.nexustools.genericui.component.tabs.TabContainer
import com.nexustools.genericui.component.tabs.TabIconPlacement
import com.nexustools.genericui.component.tabs.TabPosition
import com.nexustools.genericui.component.typography.Label
import com.nexustools.genericui.core.AbstractComponent
import com.nexustools.genericui.core.GenericUI
import com.nexustools.genericui.core.GenericUiAppDescriptor
import com.nexustools.genericui.core.GenericUiLaunchSequence
import com.nexustools.genericui.core.NativeFactory
import com.nexustools.genericui.core.NativeImpl
import com.nexustools.genericui.enums.bootstrap.BootstrapSize
import com.nexustools.genericui.enums.bootstrap.BootstrapType
import com.nexustools.genericui.enums.bootstrap.SpacingScale
import com.nexustools.genericui.enums.system.BackendTarget
import com.nexustools.genericui.enums.ui.Orientation
import com.nexustools.genericui.enums.ui.ThemeMode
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
import com.nexustools.genericui.nativeimpl.system.SystemTrayNativeImpl
import com.nexustools.genericui.nativeimpl.system.UserDirectoryNativeImpl
import com.nexustools.genericui.nativeimpl.tabs.TabContainerNativeImpl
import com.nexustools.genericui.nativeimpl.tabs.TabNativeImpl
import com.nexustools.genericui.nativeimpl.typography.MarkdownViewNativeImpl
import com.nexustools.genericui.nativeimpl.typography.TextNativeImpl
import com.nexustools.genericui.res.Resources
import com.nexustools.genericui.resources.ResourceID
import com.nexustools.genericui.resources.ResourceType
import com.nexustools.genericui.style.color.ImageTintMode
import com.nexustools.genericui.style.color.RgbaColor
import com.nexustools.genericui.style.css.ComputedStyle
import com.nexustools.genericui.style.css.CssFilter
import com.nexustools.genericui.style.css.StyledVisualSpec
import com.nexustools.genericui.style.theme.ThemeConfig
import com.nexustools.genericui.util.CacheDirectory
import com.nexustools.genericui.util.ConfigDirectory
import com.nexustools.genericui.enums.window.DisplayCutoutMode
import com.nexustools.genericui.enums.window.WindowState
import com.nexustools.genericui.window.TitleBar
import com.nexustools.genericui.window.WindowConfiguration
import com.nexustools.knode.buffer.KNodeBuffer
import com.nexustools.knode.jest.dsl.JestSuite
import com.nexustools.knode.jest.dsl.JestSuiteNode
import com.nexustools.knode.jest.dsl.jestSuite

private open class RemCovNativeImpl(val tag: String) : NativeImpl<Any> {
    override val nativeWidget: Any = tag
    override val componentClassPrefix: String = tag
    override var isDisposed: Boolean = false
    private var cls = ""
    private var visible = true
    private var enabled = true
    private var hovered = false
    private var focused = false
    private var pressed = false
    override fun dispose() { isDisposed = true }
    override fun setClass(className: String) { cls = className }
    override fun getClass(): String = cls
    override fun addClass(className: String) { cls = "$cls $className".trim() }
    override fun removeClass(className: String) {}
    override fun hasClass(className: String): Boolean = cls.contains(className)
    override fun setVisible(visible: Boolean) { this.visible = visible }
    override fun isVisible(): Boolean = visible
    override fun setEnabled(enabled: Boolean) { this.enabled = enabled }
    override fun isEnabled(): Boolean = enabled
    override fun setHoveredState(hovered: Boolean) { this.hovered = hovered }
    override fun isHoveredState(): Boolean = hovered
    override fun setFocusedState(focused: Boolean) { this.focused = focused }
    override fun isFocusedState(): Boolean = focused
    override fun setActivePressedState(activePressed: Boolean) { this.pressed = activePressed }
    override fun isActivePressedState(): Boolean = pressed
    override fun setTooltipText(tooltip: String?) {}
    override fun getTooltipText(): String? = null
    override fun getBounds(): Rect = Rect(0, 0, 800, 600)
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

private class RemCovContainerNativeImpl(prefix: String) : RemCovNativeImpl(prefix), ContainerNativeImpl<Any> {
    val children = mutableListOf<NativeImpl<*>>()
    override fun addChildNative(childImpl: NativeImpl<*>, index: Int) { children.add(childImpl) }
    override fun removeChildNative(childImpl: NativeImpl<*>) { children.remove(childImpl) }
    override fun clearChildrenNative() { children.clear() }
}

private class RemCovStyledContainerNativeImpl(prefix: String) : RemCovNativeImpl(prefix), StyledContainerNativeImpl<Any> {
    private var visuals = StyledVisualSpec()
    val children = mutableListOf<NativeImpl<*>>()
    override fun addChildNative(childImpl: NativeImpl<*>, index: Int) { children.add(childImpl) }
    override fun removeChildNative(childImpl: NativeImpl<*>) { children.remove(childImpl) }
    override fun clearChildrenNative() { children.clear() }
    override fun setStyledVisuals(visuals: StyledVisualSpec) { this.visuals = visuals }
    override fun getStyledVisuals(): StyledVisualSpec = visuals
}

private class RemCovStyledComponentNativeImpl(prefix: String) : RemCovNativeImpl(prefix), StyledComponentNativeImpl<Any> {
    private var visuals = StyledVisualSpec()
    override fun setStyledVisuals(visuals: StyledVisualSpec) { this.visuals = visuals }
    override fun getStyledVisuals(): StyledVisualSpec = visuals
    override fun setHoverVisuals(visuals: StyledVisualSpec?) {}
    override fun setFocusVisuals(visuals: StyledVisualSpec?) {}
    override fun setActiveVisuals(visuals: StyledVisualSpec?) {}
    override fun setDisabledVisuals(visuals: StyledVisualSpec?) {}
}

private class RemCovButtonNativeImpl(prefix: String) : RemCovNativeImpl(prefix), ButtonNativeImpl<Any> {
    private var t = ""
    private var icon: String? = null
    override fun setText(text: String) { t = text }
    override fun getText(): String = t
    override fun setIcon(icon: String?) { this.icon = icon }
    override fun getIcon(): String? = icon
}

private class RemCovTextNativeImpl(prefix: String) : RemCovNativeImpl(prefix), TextNativeImpl<Any> {
    private var t = ""
    private var maxLines: Int? = null
    override fun setText(text: String) { t = text }
    override fun getText(): String = t
    override fun setMaxLines(maxLines: Int?) { this.maxLines = maxLines }
    override fun getMaxLines(): Int? = maxLines
}

private class RemCovImageNativeImpl : RemCovNativeImpl("img"), ImageNativeImpl<Any> {
    private var src: String? = null
    private var fit = com.nexustools.genericui.enums.ui.ObjectFit.CONTAIN
    private var fallback: String? = null
    override fun setSourceUrl(url: String?) { src = url }
    override fun getSourceUrl(): String? = src
    override fun setPlaceholderUrl(url: String?) {}
    override fun setFallbackText(fallback: String?) { this.fallback = fallback }
    override fun setObjectFit(fit: com.nexustools.genericui.enums.ui.ObjectFit) { this.fit = fit }
    override fun getObjectFit(): com.nexustools.genericui.enums.ui.ObjectFit = fit
    override fun setTintColor(color: RgbaColor?) {}
    override fun setTintMode(mode: ImageTintMode) {}
    override fun setCssFilter(filter: CssFilter?) {}
    override fun setAntialiasing(enabled: Boolean) {}
}

private class RemCovLazyListNativeImpl : RemCovNativeImpl("lazylist"), LazyListNativeImpl<Any> {
    var scrollListener: ((Float, Float) -> Unit)? = null
    var measureListener: ((Int, Float) -> Unit)? = null
    var lastScrolledIndex: Int = -1
    var beginScopeCount = 0
    var endScopeCount = 0
    override fun addChildNative(childImpl: NativeImpl<*>, index: Int) {}
    override fun removeChildNative(childImpl: NativeImpl<*>) {}
    override fun clearChildrenNative() {}
    override fun setOrientation(orientation: Orientation) {}
    override fun setItemCount(count: Int, itemFactory: (index: Int) -> NativeImpl<*>) {}
    override fun notifyItemRangeChanged(startIndex: Int, count: Int) {}
    override fun scrollToIndex(index: Int) { lastScrolledIndex = index }
    override fun setOnViewportScrollChanged(listener: ((Float, Float) -> Unit)?) { scrollListener = listener }
    override fun setOnItemExtentMeasured(listener: ((Int, Float) -> Unit)?) { measureListener = listener }
    override fun beginViewportScrollScope() { beginScopeCount++ }
    override fun endViewportScrollScope() { endScopeCount++ }
}

private class RemCovTabNativeImpl : RemCovNativeImpl("tab"), TabNativeImpl<Any> {
    private var tabId = ""
    private var title = ""
    private var selected = false
    private var closable = false
    override fun addChildNative(childImpl: NativeImpl<*>, index: Int) {}
    override fun removeChildNative(childImpl: NativeImpl<*>) {}
    override fun clearChildrenNative() {}
    override fun setTabIdNative(id: String) { tabId = id }
    override fun setTitleNative(title: String) { this.title = title }
    override fun setIconNative(icon: String?) {}
    override fun setTooltipNative(tooltip: String?) {}
    override fun setClosableNative(closable: Boolean) { this.closable = closable }
    override fun setDirtyNative(dirty: Boolean) {}
    override fun setPinnedNative(pinned: Boolean) {}
    override fun setEditableNative(editable: Boolean) {}
    override fun setBadgeNative(badgeText: String?, variantCss: String?) {}
    override fun setSelectedNative(selected: Boolean) { this.selected = selected }
    override fun setCustomHeaderComponentNative(customImpl: NativeImpl<*>?) {}
    override fun setOnCloseClicked(listener: (() -> Unit)?) {}
    override fun setOnTitleEdited(listener: ((String) -> Unit)?) {}
}

private class RemCovTabContainerNativeImpl : RemCovNativeImpl("tabcontainer"), TabContainerNativeImpl<Any> {
    val titles = linkedMapOf<Int, String>()
    private var selectedIdx = 0
    override fun addChildNative(childImpl: NativeImpl<*>, index: Int) {}
    override fun removeChildNative(childImpl: NativeImpl<*>) {}
    override fun clearChildrenNative() {}
    override fun addTabNative(title: String, contentImpl: NativeImpl<*>, index: Int) { titles[index] = title }
    override fun removeTabNative(index: Int) { titles.remove(index) }
    override fun setSelectedTabIndex(index: Int, fadeTransition: Boolean) { selectedIdx = index }
    override fun getSelectedTabIndex(): Int = selectedIdx
    override fun setTabTitleNative(index: Int, title: String) { titles[index] = title }
    override fun setTabPositionNative(position: TabPosition) {}
    override fun setOnTabSelected(listener: ((Int) -> Unit)?) {}
}

private class RemCovNavbarNativeImpl : RemCovNativeImpl("navbar"), NavbarNativeImpl<Any> {
    private var title = ""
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

private class RemCovWindowNativeImpl : RemCovNativeImpl("window"), WindowNativeImpl<Any> {
    private var title = ""
    private var size = Size(1280, 800)
    private var state = WindowState.NORMAL
    private var fs = false
    override val supportsCustomTitleBar: Boolean = true
    override val supportsEmbeddedMenuBarInTitleBar: Boolean = true
    override val supportsMultiWindow: Boolean = true
    override fun addChildNative(childImpl: NativeImpl<*>, index: Int) {}
    override fun removeChildNative(childImpl: NativeImpl<*>) {}
    override fun clearChildrenNative() {}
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

private class RemCovUserDirectoryNativeImpl(
    override val appName: String,
    override val subdirectory: String,
    private val scheme: String
) : UserDirectoryNativeImpl {
    override var isDisposed: Boolean = false
    override val directoryPath: String = "/mem/$scheme/$appName" + if (subdirectory.isEmpty()) "" else "/$subdirectory"
    override val fileSeparator: Char = '/'
    private val files = linkedMapOf<String, ByteArray>()
    override fun dispose() { isDisposed = true }
    override fun ensureDirectoryExists(): Boolean = true
    override fun resolveFilePath(fileName: String): String = "$directoryPath/$fileName"
    override fun writeBytes(fileName: String, bytes: ByteArray): Boolean { files[fileName] = bytes.copyOf(); return true }
    override fun readBytes(fileName: String): ByteArray? = files[fileName]?.copyOf()
    override fun exists(fileName: String): Boolean = fileName in files
    override fun fileSize(fileName: String): Long = files[fileName]?.size?.toLong() ?: -1L
    override fun delete(fileName: String): Boolean = files.remove(fileName) != null
    override fun listFiles(): List<String> = files.keys.toList()
    override fun clearAll(): Int { val c = files.size; files.clear(); return c }
    override fun totalByteSize(): Long = files.values.sumOf { it.size.toLong() }
}

private class RemCovFactory(override val backendTarget: BackendTarget = BackendTarget.Windows) : NativeFactory {
    private fun unsupported(): Nothing = throw UnsupportedOperationException("Unused")
    var lastLazyList: RemCovLazyListNativeImpl? = null
    override fun createApplication(): ApplicationNativeImpl<*> = object : ApplicationNativeImpl<Any> {
        override val nativeApplication: Any = "app"
        override var isDisposed: Boolean = false
        private var mode = ThemeMode.AUTO
        override fun dispose() { isDisposed = true }
        override fun setThemeMode(mode: ThemeMode) { this.mode = mode }
        override fun getThemeMode(): ThemeMode = mode
        override fun setThemeColor(colorHex: String?) {}
        override fun getThemeColor(): String? = null
        override fun runEventLoop(onStarted: () -> Unit) { onStarted() }
        override fun exitApplication(exitCode: Int) {}
    }
    override fun createWindow(): WindowNativeImpl<*> = RemCovWindowNativeImpl()
    override fun createDialogWindow(): DialogWindowNativeImpl<*> = unsupported()
    override fun createContainer(classPrefix: String): ContainerNativeImpl<*> = RemCovContainerNativeImpl(classPrefix)
    override fun createStyledContainer(classPrefix: String, tagName: String): StyledContainerNativeImpl<*> =
        RemCovStyledContainerNativeImpl(classPrefix)
    override fun createStyledComponent(classPrefix: String, tagName: String): StyledComponentNativeImpl<*> =
        RemCovStyledComponentNativeImpl(classPrefix)
    override fun createText(tagName: String, classPrefix: String): TextNativeImpl<*> =
        RemCovTextNativeImpl(classPrefix.ifEmpty { tagName })
    override fun createButton(classPrefix: String): ButtonNativeImpl<*> = RemCovButtonNativeImpl(classPrefix)
    override fun createStyledButton(classPrefix: String): StyledButtonNativeImpl<*> = object : StyledButtonNativeImpl<Any> {
        private var t = ""
        override val nativeWidget: Any = "sbtn"
        override val componentClassPrefix: String = "sbtn"
        override var isDisposed: Boolean = false
        override fun dispose() { isDisposed = true }
        override fun setClass(className: String) {}
        override fun getClass(): String = ""
        override fun addClass(className: String) {}
        override fun removeClass(className: String) {}
        override fun hasClass(className: String): Boolean = false
        override fun setVisible(visible: Boolean) {}
        override fun isVisible(): Boolean = true
        override fun setEnabled(enabled: Boolean) {}
        override fun isEnabled(): Boolean = true
        override fun setTooltipText(tooltip: String?) {}
        override fun getTooltipText(): String? = null
        override fun getBounds(): Rect = Rect(0, 0, 100, 32)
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
        override fun setText(text: String) { t = text }
        override fun getText(): String = t
        override fun setIcon(icon: String?) {}
        override fun getIcon(): String? = null
        private var baseVisuals = StyledVisualSpec()
        override fun setBaseVisuals(visuals: StyledVisualSpec) { baseVisuals = visuals }
        override fun getBaseVisuals(): StyledVisualSpec = baseVisuals
        override fun setHoverVisuals(visuals: StyledVisualSpec?) {}
        override fun getHoverVisuals(): StyledVisualSpec? = null
        override fun setFocusVisuals(visuals: StyledVisualSpec?) {}
        override fun getFocusVisuals(): StyledVisualSpec? = null
        override fun setActiveVisuals(visuals: StyledVisualSpec?) {}
        override fun getActiveVisuals(): StyledVisualSpec? = null
        override fun setDisabledVisuals(visuals: StyledVisualSpec?) {}
        override fun getDisabledVisuals(): StyledVisualSpec? = null
    }
    override fun createCheckbox(switchStyle: Boolean, radioStyle: Boolean): CheckboxNativeImpl<*> = unsupported()
    override fun createTextInput(multiline: Boolean): TextInputNativeImpl<*> = unsupported()
    override fun createStyledTextInput(multiline: Boolean, classPrefix: String): StyledTextInputNativeImpl<*> = unsupported()
    override fun createSelect(editable: Boolean): SelectNativeImpl<*> = unsupported()
    override fun createRangeSlider(): RangeSliderNativeImpl<*> = unsupported()
    override fun createProgressBar(): ProgressBarNativeImpl<*> = unsupported()
    override fun createSpinner(): SpinnerNativeImpl<*> = unsupported()
    override fun createDivider(): DividerNativeImpl<*> = object : RemCovNativeImpl("hr"), DividerNativeImpl<Any> {}
    override fun createScrollView(): ScrollViewNativeImpl<*> = object : RemCovNativeImpl("scroll"), ScrollViewNativeImpl<Any> {
        override fun addChildNative(childImpl: NativeImpl<*>, index: Int) {}
        override fun removeChildNative(childImpl: NativeImpl<*>) {}
        override fun clearChildrenNative() {}
        override fun scrollTo(x: Int, y: Int) {}
        override fun scrollToBottom() {}
    }
    override fun createTabContainer(): TabContainerNativeImpl<*> = RemCovTabContainerNativeImpl()
    override fun createTab(closable: Boolean): TabNativeImpl<*> = RemCovTabNativeImpl()
    override fun createImage(): ImageNativeImpl<*> = RemCovImageNativeImpl()
    override fun createMenuBar(): MenuBarNativeImpl<*> = unsupported()
    override fun createMenu(): MenuNativeImpl<*> = unsupported()
    override fun createMenuItem(checkable: Boolean, radio: Boolean): MenuItemNativeImpl<*> = unsupported()
    override fun createContextMenu(): ContextMenuNativeImpl<*> = unsupported()
    override fun createDropdown(): DropdownNativeImpl<*> = unsupported()
    override fun createPopover(): PopoverNativeImpl<*> = unsupported()
    override fun createTable(): TableNativeImpl<*> = unsupported()
    override fun createNavbar(): NavbarNativeImpl<*> = RemCovNavbarNativeImpl()
    override fun createBottomNavigationBar(): BottomNavigationBarNativeImpl<*> = unsupported()
    override fun createStandardDialogs(): StandardDialogsNativeImpl = unsupported()
    override fun createFileBrowserDialog(): FileBrowserDialogNativeImpl = unsupported()
    override fun createDockWorkspace(): DockWorkspaceNativeImpl<*> = unsupported()
    override fun createDockArea(): DockAreaNativeImpl<*> = unsupported()
    override fun createDockGroup(): DockGroupNativeImpl<*> = unsupported()
    override fun createDockPanel(): DockPanelNativeImpl<*> = unsupported()
    override fun createDockWindow(): DockWindowNativeImpl<*> = unsupported()
    override fun createToolPalette(): ToolPaletteNativeImpl<*> = unsupported()
    override fun createBookContainer(): BookContainerNativeImpl<*> = unsupported()
    override fun createMarkdownView(): MarkdownViewNativeImpl<*> = unsupported()
    override fun createLazyList(): LazyListNativeImpl<*> = RemCovLazyListNativeImpl().also { lastLazyList = it }
    override fun createLazyGrid(): LazyGridNativeImpl<*> = unsupported()
    override fun createTreeView(): TreeViewNativeImpl<*> = unsupported()
    override fun createPermissionManager(): PermissionManagerNativeImpl = unsupported()
    override fun createSystemTray(): SystemTrayNativeImpl = unsupported()
    override fun createNetworkMonitor(): NetworkMonitorNativeImpl = unsupported()
    override fun createConfigDirectory(appName: String, subdirectory: String): UserDirectoryNativeImpl =
        RemCovUserDirectoryNativeImpl(appName, subdirectory, "config")
    override fun createCacheDirectory(appName: String, subdirectory: String): UserDirectoryNativeImpl =
        RemCovUserDirectoryNativeImpl(appName, subdirectory, "cache")
}

private class RemLaunchMainFragment : Fragment() {
    var receivedArgs: FragmentBundle? = null
    override fun onCreate(savedState: FragmentBundle?) {
        super.onCreate(savedState)
        receivedArgs = savedState
    }
}

private class RemLaunchSecondaryFragment : Fragment()

private class RemCovAdapter(private var count: Int) : LazyAdapter<ViewHolder>() {
    var createdCount = 0
    var boundIndices = mutableListOf<Int>()
    var unboundIndices = mutableListOf<Int>()
    override fun getItemCount(): Int = count
    override fun onCreateViewHolder(viewType: Int): ViewHolder {
        createdCount++
        return ViewHolder(Label(""), viewType)
    }
    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        boundIndices.add(position)
        (holder.itemView as Label).text = "Row $position"
    }
    override fun onUnbindViewHolder(holder: ViewHolder, position: Int) {
        unboundIndices.add(position)
    }
}

@JestSuite
val remainingLayoutsDialogsAndListCoverageSuite: JestSuiteNode = jestSuite("RemainingLayoutsDialogsAndListCoverageTest") {

    var savedFactory: NativeFactory? = null
    var savedThemeConfig: ThemeConfig = ThemeConfig.DEFAULT
    var savedThemeMode: ThemeMode = ThemeMode.AUTO
    var savedAppName: String = "GenericUI"

    beforeEach {
        savedFactory = GenericUI.activeFactory
        savedThemeConfig = GenericUI.defaultThemeConfig
        savedThemeMode = GenericUI.defaultThemeMode
        savedAppName = GenericUI.applicationName
        Application.current?.dispose()
        Window.clearShownWindowsForTests()
        GenericUI.activeFactory = null
    }

    afterEach {
        com.nexustools.genericui.component.fragment.FragmentLaunchCoordinator.resetForTests(clearPlatformLauncher = true)
        FragmentRegistry.unregister(RemLaunchMainFragment::class)
        FragmentRegistry.unregister(RemLaunchSecondaryFragment::class)
        Application.current?.dispose()
        Window.clearShownWindowsForTests()
        GenericUI.activeFactory = savedFactory
        GenericUI.defaultThemeConfig = savedThemeConfig
        GenericUI.defaultThemeMode = savedThemeMode
        GenericUI.applicationName = savedAppName
    }

    it("exercises OptionsDialog option stacks and bottom bar buttons") {
        var firstClicks = 0
        var secondClicks = 0
        var leftClicks = 0
        var rightClicks = 0
        var closeCount = 0
        val dialog = OptionsDialog(
            title = "Choose Action",
            options = listOf(OptionDialogItem("Option 1", closeOnClick = true) { firstClicks++ })
        )
        dialog.onCloseHandler = { closeCount++ }
        val btn2 = dialog.addOption("Option 2", type = BootstrapType.PRIMARY, outline = false, size = BootstrapSize.SMALL, closeOnClick = false) {
            secondClicks++
        }
        val extraComp = Label("Side")
        dialog.addLeftBottomButton(extraComp)
        dialog.addLeftBottomButton("Help", type = BootstrapType.INFO) { leftClicks++ }
        dialog.addRightBottomButton(Label("Right"))
        dialog.addRightBottomButton("More") { rightClicks++ }

        // Update existing default bottom button in-place
        val updated = dialog.setDefaultBottomButton("Close Updated", BootstrapType.WARNING, outline = true) { closeCount += 10 }
        expect(updated === dialog.defaultBottomButton).toBe(true)

        // Click options and clear bottom button
        btn2.onClick?.invoke()
        expect(secondClicks).toEqual(1)
        val firstOptBtn = dialog.optionsStack.children.first { it is Button } as Button
        firstOptBtn.onClick?.invoke()
        expect(firstClicks).toEqual(1)

        expect(dialog.setDefaultBottomButton(null)).toBeNull()
        dialog.clearOptions()
        expect(dialog.optionsStack.children.isEmpty()).toBe(true)
        val recreated = dialog.setDefaultBottomButton("Done")
        expect(recreated).toBeDefined()
    }

    it("exercises LazyList virtualization, key reconciliation, adapter pooling, and native scroll sync") {
        val factory = RemCovFactory()
        GenericUI.initialize(factory)

        val list = LazyList(orientation = Orientation.VERTICAL, estimatedItemExtentPx = 50f, overscanItems = 1)
        val unloaded = mutableListOf<Int>()
        list.setItems(count = 40, onLoadItem = { idx -> Label("Item $idx") }, onUnloadItem = { idx, _ -> unloaded.add(idx) }, initialScrollIndex = 5)
        expect(list.totalItemCount).toEqual(40)
        expect(list.loadedItemCount > 0).toBe(true)

        // Incremental updateItems reconciliation
        list.updateItems(
            keys = listOf("a", "b", "c", "d", "e"),
            onLoadItem = { idx -> Label("K$idx") },
            onUpdateItem = { idx, view -> (view as? Label)?.text = "Updated$idx" }
        )
        list.updateItems(
            keys = listOf("b", "d", "f"),
            onLoadItem = { idx -> Label("New$idx") }
        )

        val win = Window("LazyWin").apply { setContent(Container().apply { addChild(list) }) }
        win.show(factory)
        list.orientation = Orientation.HORIZONTAL
        val native = factory.lastLazyList!!
        native.measureListener?.invoke(0, 65f)
        native.scrollListener?.invoke(100f, 300f)
        list.scrollToIndex(2)
        list.onViewportChanged(0f, 300f)

        val adapter = RemCovAdapter(count = 30)
        list.adapter = adapter
        list.onViewportChanged(400f, 250f)
        expect(adapter.boundIndices.isNotEmpty()).toBe(true)
        list.unloadAllVisibleItems()
        expect(adapter.unboundIndices.isNotEmpty()).toBe(true)
        win.close()
    }

    it("exercises TabContainer closeable, button, custom component tabs, image/icon updates, and Navbar") {
        val factory = RemCovFactory(backendTarget = BackendTarget.Web)
        GenericUI.initialize(factory)

        val resId = ResourceID(0x7e010001, ResourceType.DRAWABLE, "ic_tab", "drawable/ic_tab.svg")
        val tabs = TabContainer(tabPosition = TabPosition.TOP)
        var vetoClose = true
        val closeable = tabs.addCloseableTab(
            title = "Doc",
            content = Label("Body1"),
            id = "doc",
            onCloseRequested = { !vetoClose }
        )
        val btnTab = tabs.addButtonTab("Add+", id = "add_btn", iconRes = resId) {}
        tabs.addTab(Label("CustomHeader"), Label("Body2"), id = "custom", title = "Custom")
        tabs.addTab("Std", Label("Body3"), id = "std", closable = false)

        val win = Window("TabWin").apply {
            setNavBar(Navbar("AppBrand", resId, showBrand = null))
            setContent(Container().apply { addChild(tabs) })
        }
        win.show(factory)

        expect(tabs.closeTab("doc")).toBe(false)
        vetoClose = false
        expect(tabs.closeTab("doc")).toBe(true)
        expect(closeable.isCloseable).toBe(true)

        tabs.updateTabTitle("custom", "*Edited Custom", icon = "edit.svg")
        tabs.setTabImage("std", Image(resId), tintToTheme = true)
        tabs.setTabIcon("std", resId, tintToTheme = false)
        tabs.setActiveTab("std")
        expect(tabs.selectTab(btnTab.tabId)).toBe(false)
        tabs.selectTab(tabs.entries.last().tab)
        expect(tabs.removeTab(tabs.entries.last().tab)).toBe(true)
        tabs.clearTabs()

        val nav = win.getNavBar()!!
        expect(nav.isBrandVisible).toBe(true)
        expect(nav.isBrandVisibleForBackend(BackendTarget.Windows)).toBe(false)
        nav.showBrand = false
        expect(nav.isBrandVisibleForBackend(BackendTarget.Web)).toBe(false)
        nav.brandTitle = "RenamedBrand"
        nav.setBrandIcon(resId)
        expect(nav.brandTitle).toEqual("RenamedBrand")
        win.close()
    }

    it("exercises ResponsiveBentoGridContainer, ResponsiveMasterDetailContainer, and AdaptiveCardContainer") {
        val grid = ResponsiveBentoGridContainer(gapPx = 12)
        grid.addCard(BentoGridItemSpec("b1", "One", colXs = 12, colXl = 4), Label("C1"))
        grid.addCard("b2", "Two", colXs = 12, colMd = 6, colLg = 4, minHeightPx = 120, component = Label("C2"))
        expect(grid.cardCount).toEqual(2)
        expect(grid.cardIds).toEqual(listOf("b1", "b2"))
        expect(grid.getCardSpec("b1")?.title).toEqual("One")
        expect(grid.getCardComponent("b2")).toBeDefined()
        grid.gapPx = 20
        grid.updateViewport(1300, 900)
        expect(grid.activeColumnsForItem("b1")).toEqual(4)
        expect(grid.isSingleColumnFeed).toBe(false)
        grid.applyWindowConfiguration(WindowConfiguration(400, 800, smallestScreenWidthDp = 400))
        expect(grid.isSingleColumnFeed).toBe(true)
        expect(grid.removeCard("b1")).toBe(true)

        val md = ResponsiveMasterDetailContainer()
        md.setMasterPane(Label("Master")).setDetailPane(Label("Detail")).setInspectorPane(Label("Inspector"))
        md.isInspectorOpen = true
        expect(md.getMasterPane()).toBeDefined()
        expect(md.getDetailPane()).toBeDefined()
        expect(md.getInspectorPane()).toBeDefined()
        md.updateViewport(1400, 900)
        expect(md.isSideBySideMode).toBe(true)
        md.applyWindowConfiguration(WindowConfiguration(420, 800, smallestScreenWidthDp = 420))
        expect(md.openDetailInCompact()).toBe(true)
        expect(md.isDetailShowingInCompact).toBe(true)
        expect(md.navigateBackToMaster()).toBe(true)

        var modeChanges = 0
        val card = AdaptiveCardContainer(cardTitle = "Sign In", cardSubtitle = "Welcome")
        card.onCardModeChanged = { modeChanges++ }
        val c1 = Label("Field 1")
        card.addContent(c1).addContent(Label("Field 2"))
        card.cardTitle = "Auth"
        card.cardSubtitle = "Sub"
        card.cardMaxWidthPx = 480
        card.cardBreakpointDp = 700f
        card.outerPadding = SpacingScale.THREE
        card.cardPadding = SpacingScale.TWO
        card.updateViewport(360f, 640f, smallestScreenWidthDp = 360)
        expect(card.isCardActive).toBe(false)
        card.cardMode = AdaptiveCardMode.ALWAYS_CARD
        expect(card.isCardActive).toBe(true)
        card.applyWindowConfiguration(WindowConfiguration(900, 700, smallestScreenWidthDp = 720))
        expect(card.removeContent(c1)).toBe(true)
        card.clearContent()
        expect(card.contentItems.isEmpty()).toBe(true)
        expect(modeChanges >= 1).toBe(true)
    }

    it("exercises ConfigDirectory, CacheDirectory, UserDirectory, and GenericUiLaunchSequence") {
        // Default fallback before factory + migration upon factory init
        val cfg = ConfigDirectory(appName = "RemApp", subdirectory = "prefs")
        expect(cfg.writeText("pre.txt", "before")).toBe(true)
        val factory = RemCovFactory()
        GenericUI.initialize(factory)

        expect(cfg.ensureExists()).toBe(true)
        expect(cfg.exists("pre.txt")).toBe(true)
        expect(cfg.readText("pre.txt")).toEqual("before")
        expect(cfg.resolve("sub", "a.json").contains("a.json")).toBe(true)
        expect(cfg.writeKey("ui.theme", ".txt", KNodeBuffer.from("dark"))).toBe(true)
        expect(cfg.readKey("ui.theme", ".txt")?.toString()).toEqual("dark")
        expect(cfg.listFilesWithSuffix(".txt").isNotEmpty()).toBe(true)
        expect(cfg.fileSize("pre.txt")).toEqual(6L)
        expect(cfg.totalByteSize() >= 6L).toBe(true)
        expect(cfg.delete("pre.txt")).toBe(true)
        expect(cfg.clear() >= 0).toBe(true)
        cfg.dispose()

        val cache = CacheDirectory(appName = "RemApp", factory = factory)
        expect(cache.writeTextAsync("k.txt", "cached")).toBe(true)
        expect(cache.readTextAsync("k.txt")).toEqual("cached")
        cache.dispose()

        // GenericUiLaunchSequence prepareApplication desktop + custom app + CLI launch args
        val desc = GenericUiAppDescriptor(
            appId = "com.test.rem",
            appName = "RemLaunchApp",
            appVersion = "2.0.0",
            gitHash = "abc1234",
            themeMode = "dark",
            themeColor = "#ff5500",
            mainFragmentClass = RemLaunchMainFragment::class,
            mainFragmentFactory = { args -> RemLaunchMainFragment().also { it.onCreate(args) } },
            fragmentIds = mapOf(
                RemLaunchMainFragment::class to "main_f",
                RemLaunchSecondaryFragment::class to "sec_f"
            ),
            fragmentRoutes = mapOf(
                RemLaunchSecondaryFragment::class to "sec"
            ),
            fragmentMetadata = mapOf(
                RemLaunchMainFragment::class to FragmentMetadata(
                    fragmentId = "main_f",
                    route = "main",
                    label = "Main",
                    isMainFragment = true
                )
            ),
            fragmentRegistrations = listOf(RemLaunchSecondaryFragment::class to { RemLaunchSecondaryFragment() })
        )
        expect(desc.fullVersion).toEqual("2.0.0+abc1234")
        val prepared = GenericUiLaunchSequence.prepareApplication(
            factory = factory,
            args = arrayOf("--foo=bar"),
            descriptor = desc
        )
        expect(prepared.getThemeMode()).toEqual(ThemeMode.DARK)
        prepared.dispose()
    }
}
