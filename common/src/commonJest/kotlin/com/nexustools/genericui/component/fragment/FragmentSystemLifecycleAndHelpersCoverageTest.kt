package com.nexustools.genericui.component.fragment

import com.nexustools.genericui.component.action.Button
import com.nexustools.genericui.component.dialog.Dialogs
import com.nexustools.genericui.component.fragment.helper.AdaptiveNavigationScaffoldFragment
import com.nexustools.genericui.component.fragment.helper.CollapsibleBottomDockFragment
import com.nexustools.genericui.component.fragment.helper.ColumnLayoutFragment
import com.nexustools.genericui.component.fragment.helper.FragmentHistoryBridge
import com.nexustools.genericui.component.fragment.helper.FragmentHostFragment
import com.nexustools.genericui.component.fragment.helper.FragmentHostSystem
import com.nexustools.genericui.component.fragment.helper.FragmentNavigationChromeConfig
import com.nexustools.genericui.component.fragment.helper.FragmentRouteEntry
import com.nexustools.genericui.component.fragment.helper.FragmentTransitionSpec
import com.nexustools.genericui.component.fragment.helper.HybridColumnFragment
import com.nexustools.genericui.component.fragment.helper.HybridSplitNavigationFragment
import com.nexustools.genericui.component.fragment.helper.LayeredFragment
import com.nexustools.genericui.component.fragment.helper.ResponsiveMasterDetailFragment
import com.nexustools.genericui.component.fragment.helper.SplitPaneFragment
import com.nexustools.genericui.component.fragment.helper.TabItemSpec
import com.nexustools.genericui.component.fragment.helper.TabbedChromeMode
import com.nexustools.genericui.component.fragment.helper.TabbedChromeStyle
import com.nexustools.genericui.component.fragment.helper.TabbedFragment
import com.nexustools.genericui.component.fragment.helper.TabbedFragmentConfig
import com.nexustools.genericui.component.fragment.helper.VHSelectPageFragment
import com.nexustools.genericui.component.fragment.helper.VSelectPageFragment
import com.nexustools.genericui.component.fragment.helper.WizardStepperFragment
import com.nexustools.genericui.component.layout.Column
import com.nexustools.genericui.component.layout.ColumnSpec
import com.nexustools.genericui.component.layout.Container
import com.nexustools.genericui.component.layout.HybridColumnSpec
import com.nexustools.genericui.component.layout.HybridFoldMode
import com.nexustools.genericui.component.layout.HybridFullscreenPolicy
import com.nexustools.genericui.component.layout.HybridTabPlacement
import com.nexustools.genericui.component.layout.LayerAlignment
import com.nexustools.genericui.component.layout.LayerConstraint
import com.nexustools.genericui.component.navigation.BottomNavigationBar
import com.nexustools.genericui.component.navigation.Navbar
import com.nexustools.genericui.component.shell.Application
import com.nexustools.genericui.component.shell.Menu
import com.nexustools.genericui.component.shell.MenuBar
import com.nexustools.genericui.component.shell.Window
import com.nexustools.genericui.component.system.PreferenceStore
import com.nexustools.genericui.component.tabs.ButtonTab
import com.nexustools.genericui.component.typography.Label
import com.nexustools.genericui.core.GenericUI
import com.nexustools.genericui.core.NativeFactory
import com.nexustools.genericui.core.NativeImpl
import com.nexustools.genericui.enums.bootstrap.SpacingScale
import com.nexustools.genericui.enums.fragment.FragmentState
import com.nexustools.genericui.enums.system.BackendTarget
import com.nexustools.genericui.enums.ui.Orientation
import com.nexustools.genericui.enums.ui.ThemeMode
import com.nexustools.genericui.enums.window.DisplayCutoutMode
import com.nexustools.genericui.enums.window.SoftInputMode
import com.nexustools.genericui.enums.window.WindowState
import com.nexustools.genericui.event.KeyEvent
import com.nexustools.genericui.event.KeyShortcut
import com.nexustools.genericui.event.PointerEvent
import com.nexustools.genericui.event.WheelEvent
import com.nexustools.genericui.exception.FragmentMultipleWindowsUnsupportedException
import com.nexustools.genericui.exception.MultipleWindowsUnsupportedException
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
import com.nexustools.genericui.style.css.ComputedStyle
import com.nexustools.genericui.style.css.CssStyleSheet
import com.nexustools.genericui.style.css.PrecompiledStyleSheet
import com.nexustools.genericui.window.IWindow
import com.nexustools.genericui.window.TitleBar
import com.nexustools.genericui.window.TitleCapabilities
import com.nexustools.genericui.window.WindowConfiguration
import com.nexustools.genericui.window.WindowPresentationMode
import com.nexustools.knode.jest.dsl.JestSuite
import com.nexustools.knode.jest.dsl.JestSuiteNode
import com.nexustools.knode.jest.dsl.jestSuite
import kotlin.reflect.KClass

private open class FragCovNativeImpl(val tag: String) : NativeImpl<Any> {
    override val nativeWidget: Any = tag
    override val componentClassPrefix: String = tag
    override var isDisposed: Boolean = false
    private var className: String = ""
    override fun dispose() { isDisposed = true }
    override fun setClass(className: String) { this.className = className }
    override fun getClass(): String = className
    override fun addClass(className: String) {}
    override fun removeClass(className: String) {}
    override fun hasClass(className: String): Boolean = false
    override fun setVisible(visible: Boolean) {}
    override fun isVisible(): Boolean = true
    override fun setEnabled(enabled: Boolean) {}
    override fun isEnabled(): Boolean = true
    override fun setTooltipText(tooltip: String?) {}
    override fun getTooltipText(): String? = null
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

private class FragCovContainerNativeImpl(prefix: String) : FragCovNativeImpl(prefix), ContainerNativeImpl<Any> {
    override fun addChildNative(childImpl: NativeImpl<*>, index: Int) {}
    override fun removeChildNative(childImpl: NativeImpl<*>) {}
    override fun clearChildrenNative() {}
}

private class FragCovStyledContainerNativeImpl(prefix: String) : FragCovNativeImpl(prefix), StyledContainerNativeImpl<Any> {
    private var visuals = com.nexustools.genericui.style.css.StyledVisualSpec()
    override fun addChildNative(childImpl: NativeImpl<*>, index: Int) {}
    override fun removeChildNative(childImpl: NativeImpl<*>) {}
    override fun clearChildrenNative() {}
    override fun setStyledVisuals(visuals: com.nexustools.genericui.style.css.StyledVisualSpec) { this.visuals = visuals }
    override fun getStyledVisuals(): com.nexustools.genericui.style.css.StyledVisualSpec = visuals
}

private class FragCovStyledComponentNativeImpl(prefix: String) : FragCovNativeImpl(prefix), com.nexustools.genericui.nativeimpl.surface.StyledComponentNativeImpl<Any> {
    private var visuals = com.nexustools.genericui.style.css.StyledVisualSpec()
    private var hover: com.nexustools.genericui.style.css.StyledVisualSpec? = null
    override fun setStyledVisuals(visuals: com.nexustools.genericui.style.css.StyledVisualSpec) { this.visuals = visuals }
    override fun getStyledVisuals(): com.nexustools.genericui.style.css.StyledVisualSpec = visuals
    override fun setHoverVisuals(visuals: com.nexustools.genericui.style.css.StyledVisualSpec?) { hover = visuals }
    override fun setFocusVisuals(visuals: com.nexustools.genericui.style.css.StyledVisualSpec?) {}
    override fun setActiveVisuals(visuals: com.nexustools.genericui.style.css.StyledVisualSpec?) {}
    override fun setDisabledVisuals(visuals: com.nexustools.genericui.style.css.StyledVisualSpec?) {}
}

private class FragCovStyledButtonNativeImpl(prefix: String) : FragCovNativeImpl(prefix), StyledButtonNativeImpl<Any> {
    private var text = ""
    private var icon: String? = null
    private var base = com.nexustools.genericui.style.css.StyledVisualSpec()
    private var hover: com.nexustools.genericui.style.css.StyledVisualSpec? = null
    private var focus: com.nexustools.genericui.style.css.StyledVisualSpec? = null
    private var active: com.nexustools.genericui.style.css.StyledVisualSpec? = null
    private var disabled: com.nexustools.genericui.style.css.StyledVisualSpec? = null
    override fun setText(text: String) { this.text = text }
    override fun getText(): String = text
    override fun setIcon(icon: String?) { this.icon = icon }
    override fun getIcon(): String? = icon
    override fun setBaseVisuals(visuals: com.nexustools.genericui.style.css.StyledVisualSpec) { base = visuals }
    override fun getBaseVisuals(): com.nexustools.genericui.style.css.StyledVisualSpec = base
    override fun setHoverVisuals(visuals: com.nexustools.genericui.style.css.StyledVisualSpec?) { hover = visuals }
    override fun getHoverVisuals(): com.nexustools.genericui.style.css.StyledVisualSpec? = hover
    override fun setFocusVisuals(visuals: com.nexustools.genericui.style.css.StyledVisualSpec?) { focus = visuals }
    override fun getFocusVisuals(): com.nexustools.genericui.style.css.StyledVisualSpec? = focus
    override fun setActiveVisuals(visuals: com.nexustools.genericui.style.css.StyledVisualSpec?) { active = visuals }
    override fun getActiveVisuals(): com.nexustools.genericui.style.css.StyledVisualSpec? = active
    override fun setDisabledVisuals(visuals: com.nexustools.genericui.style.css.StyledVisualSpec?) { disabled = visuals }
    override fun getDisabledVisuals(): com.nexustools.genericui.style.css.StyledVisualSpec? = disabled
}

private class FragCovWindowNativeImpl : FragCovNativeImpl("window"), WindowNativeImpl<Any> {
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
    override fun getTitleCapabilities(): TitleCapabilities = TitleCapabilities(
        supportsCustomTitleBar = true,
        supportsCustomComponents = true,
        supportsEmbeddedMenuBar = true
    )
}

private class FragCovDialogNativeImpl : FragCovNativeImpl("dialog"), DialogWindowNativeImpl<Any> {
    private var title = ""
    private var style = com.nexustools.genericui.enums.dialog.DialogPresentationStyle.APPLICATION_MODAL
    override fun addChildNative(childImpl: NativeImpl<*>, index: Int) {}
    override fun removeChildNative(childImpl: NativeImpl<*>) {}
    override fun clearChildrenNative() {}
    override fun setTitle(title: String) { this.title = title }
    override fun getTitle(): String = title
    override fun setPresentationStyle(style: com.nexustools.genericui.enums.dialog.DialogPresentationStyle) { this.style = style }
    override fun getPresentationStyle() = style
    override fun setModal(modal: Boolean) {}
    override fun setFullscreen(fullscreen: Boolean) {}
    override fun showDialog(ownerWindow: WindowNativeImpl<*>?) {}
    override fun closeDialog() {}
    override fun setOnDialogClosed(listener: (() -> Unit)?) {}
}

private class FragCovStandardDialogs : StandardDialogsNativeImpl {
    override var isDisposed: Boolean = false
    var lastAlertTitle: String? = null
    var confirmAnswer: Boolean = true
    var promptAnswer: String? = "42"
    var choiceAnswer: Int? = 0
    override fun dispose() { isDisposed = true }
    override fun showAlert(
        owner: WindowNativeImpl<*>?,
        title: String,
        message: String,
        type: com.nexustools.genericui.enums.bootstrap.BootstrapType,
        okButtonText: String,
        onDismissed: () -> Unit
    ) {
        lastAlertTitle = title
        onDismissed()
    }
    override fun showConfirm(
        owner: WindowNativeImpl<*>?,
        title: String,
        message: String,
        confirmText: String,
        cancelText: String,
        type: com.nexustools.genericui.enums.bootstrap.BootstrapType,
        onResult: (Boolean) -> Unit
    ) {
        onResult(confirmAnswer)
    }
    override fun showPrompt(
        owner: WindowNativeImpl<*>?,
        title: String,
        message: String,
        defaultValue: String,
        placeholder: String,
        confirmText: String,
        cancelText: String,
        onResult: (String?) -> Unit
    ) {
        onResult(promptAnswer)
    }
    override fun showChoice(
        owner: WindowNativeImpl<*>?,
        title: String,
        message: String,
        options: List<String>,
        selectedIndex: Int,
        onResult: (Int?) -> Unit
    ) {
        onResult(choiceAnswer)
    }
    override fun showColorChooser(
        owner: WindowNativeImpl<*>?,
        title: String,
        initialColor: com.nexustools.genericui.style.color.RgbaColor,
        onResult: (com.nexustools.genericui.style.color.RgbaColor?) -> Unit
    ) {
        onResult(initialColor)
    }
}

private class FragCovFactory(
    override val backendTarget: BackendTarget = BackendTarget.Windows,
    override val supportsMultipleWindows: Boolean = true,
    override val supportsDialogWindows: Boolean = true,
    override val providesNativeNavigationChrome: Boolean = false
) : NativeFactory {
    val stdDialogs = FragCovStandardDialogs()
    private fun unsupported(): Nothing = throw UnsupportedOperationException("Unused")
    override val defaultTitleCapabilities: TitleCapabilities = TitleCapabilities(
        supportsCustomTitleBar = true,
        supportsCustomComponents = true,
        supportsEmbeddedMenuBar = true
    )
    override fun createApplication(): ApplicationNativeImpl<*> = object : ApplicationNativeImpl<Any> {
        override val nativeApplication: Any = "app"
        override var isDisposed: Boolean = false
        private var mode = ThemeMode.LIGHT
        override fun dispose() { isDisposed = true }
        override fun setThemeMode(mode: ThemeMode) { this.mode = mode }
        override fun getThemeMode(): ThemeMode = mode
        override fun runEventLoop(onStarted: () -> Unit) { onStarted() }
        override fun exitApplication(exitCode: Int) {}
    }
    override fun createWindow(): WindowNativeImpl<*> = FragCovWindowNativeImpl()
    override fun createMenuBar(): MenuBarNativeImpl<*> = object : FragCovNativeImpl("mb"), MenuBarNativeImpl<Any> {
        override fun addChildNative(childImpl: NativeImpl<*>, index: Int) {}
        override fun removeChildNative(childImpl: NativeImpl<*>) {}
        override fun clearChildrenNative() {}
    }
    override fun createMenu(): MenuNativeImpl<*> = object : FragCovNativeImpl("m"), MenuNativeImpl<Any> {
        override fun setLabel(label: String) {}
        override fun getLabel(): String = ""
        override fun addChildNative(childImpl: NativeImpl<*>, index: Int) {}
        override fun removeChildNative(childImpl: NativeImpl<*>) {}
        override fun clearChildrenNative() {}
    }
    override fun createMenuItem(checkable: Boolean, radio: Boolean): MenuItemNativeImpl<*> = object : FragCovNativeImpl("mi"), MenuItemNativeImpl<Any> {
        override fun setLabel(label: String) {}
        override fun getLabel(): String = ""
        override fun setIcon(icon: String?) {}
        override fun setShortcut(shortcut: KeyShortcut?) {}
        override fun setChecked(checked: Boolean) {}
        override fun isChecked(): Boolean = false
    }
    override fun createContextMenu(): ContextMenuNativeImpl<*> = object : FragCovNativeImpl("cm"), ContextMenuNativeImpl<Any> {
        override fun addChildNative(childImpl: NativeImpl<*>, index: Int) {}
        override fun removeChildNative(childImpl: NativeImpl<*>) {}
        override fun clearChildrenNative() {}
        override fun showAt(anchor: NativeImpl<*>?, x: Int, y: Int) {}
        override fun hide() {}
    }
    override fun createDockWorkspace(): DockWorkspaceNativeImpl<*> = unsupported()
    override fun createDockArea(): DockAreaNativeImpl<*> = unsupported()
    override fun createDockGroup(): DockGroupNativeImpl<*> = unsupported()
    override fun createDockPanel(): DockPanelNativeImpl<*> = unsupported()
    override fun createDockWindow(): DockWindowNativeImpl<*> = unsupported()
    override fun createToolPalette(): ToolPaletteNativeImpl<*> = unsupported()
    override fun createContainer(classPrefix: String): ContainerNativeImpl<*> = FragCovContainerNativeImpl(classPrefix)
    override fun createStyledContainer(classPrefix: String, tagName: String): StyledContainerNativeImpl<*> = FragCovStyledContainerNativeImpl(classPrefix)
    override fun createStyledComponent(classPrefix: String, tagName: String): com.nexustools.genericui.nativeimpl.surface.StyledComponentNativeImpl<*> = FragCovStyledComponentNativeImpl(classPrefix)
    override fun createBookContainer(): BookContainerNativeImpl<*> = unsupported()
    override fun createScrollView(): ScrollViewNativeImpl<*> = object : FragCovNativeImpl("sv"), ScrollViewNativeImpl<Any> {
        override fun addChildNative(childImpl: NativeImpl<*>, index: Int) {}
        override fun removeChildNative(childImpl: NativeImpl<*>) {}
        override fun clearChildrenNative() {}
        override fun scrollToBottom() {}
    }
    override fun createDivider(): DividerNativeImpl<*> = object : FragCovNativeImpl("div"), DividerNativeImpl<Any> {}
    override fun createText(tagName: String, classPrefix: String): TextNativeImpl<*> = object : FragCovNativeImpl("txt"), TextNativeImpl<Any> {
        private var maxLines: Int? = null
        override fun setText(text: String) {}
        override fun getText(): String = ""
        override fun setMaxLines(maxLines: Int?) { this.maxLines = maxLines }
        override fun getMaxLines(): Int? = maxLines
    }
    override fun createMarkdownView(): MarkdownViewNativeImpl<*> = unsupported()
    override fun createImage(): ImageNativeImpl<*> = object : FragCovNativeImpl("img"), ImageNativeImpl<Any> {
        private var src: String? = null
        private var fit = com.nexustools.genericui.enums.ui.ObjectFit.CONTAIN
        override fun setSourceUrl(url: String?) { src = url }
        override fun getSourceUrl(): String? = src
        override fun setFallbackText(fallback: String?) {}
        override fun setObjectFit(fit: com.nexustools.genericui.enums.ui.ObjectFit) { this.fit = fit }
        override fun getObjectFit(): com.nexustools.genericui.enums.ui.ObjectFit = fit
    }
    override fun createTable(): TableNativeImpl<*> = unsupported()
    override fun createButton(classPrefix: String): ButtonNativeImpl<*> = object : FragCovNativeImpl("btn"), ButtonNativeImpl<Any> {
        override fun setText(text: String) {}
        override fun getText(): String = ""
        override fun setIcon(icon: String?) {}
        override fun getIcon(): String? = null
    }
    override fun createStyledButton(classPrefix: String): StyledButtonNativeImpl<*> = FragCovStyledButtonNativeImpl(classPrefix)
    override fun createDropdown(): DropdownNativeImpl<*> = unsupported()
    override fun createTextInput(multiline: Boolean): TextInputNativeImpl<*> = unsupported()
    override fun createStyledTextInput(multiline: Boolean, classPrefix: String): StyledTextInputNativeImpl<*> = unsupported()
    override fun createSelect(editable: Boolean): SelectNativeImpl<*> = unsupported()
    override fun createCheckbox(switchStyle: Boolean, radioStyle: Boolean): CheckboxNativeImpl<*> = unsupported()
    override fun createRangeSlider(): RangeSliderNativeImpl<*> = unsupported()
    override fun createTab(closable: Boolean): TabNativeImpl<*> = object : FragCovNativeImpl("tab"), TabNativeImpl<Any> {
        override fun addChildNative(childImpl: NativeImpl<*>, index: Int) {}
        override fun removeChildNative(childImpl: NativeImpl<*>) {}
        override fun clearChildrenNative() {}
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
    override fun createTabContainer(): TabContainerNativeImpl<*> = object : FragCovNativeImpl("tabs"), TabContainerNativeImpl<Any> {
        private var sel = 0
        override fun addChildNative(childImpl: NativeImpl<*>, index: Int) {}
        override fun removeChildNative(childImpl: NativeImpl<*>) {}
        override fun clearChildrenNative() {}
        override fun addTabNative(title: String, contentImpl: NativeImpl<*>, index: Int) {}
        override fun removeTabNative(index: Int) {}
        override fun setTabTitleNative(index: Int, title: String) {}
        override fun setSelectedTabIndex(index: Int, fadeTransition: Boolean) { sel = index }
        override fun getSelectedTabIndex(): Int = sel
        override fun setOnTabSelected(listener: ((Int) -> Unit)?) {}
    }
    override fun createNavbar(): NavbarNativeImpl<*> = object : FragCovNativeImpl("nav"), NavbarNativeImpl<Any> {
        override fun addChildNative(childImpl: NativeImpl<*>, index: Int) {}
        override fun removeChildNative(childImpl: NativeImpl<*>) {}
        override fun clearChildrenNative() {}
        override fun setBrandTitle(title: String) {}
        override fun getBrandTitle(): String = ""
    }
    override fun createBottomNavigationBar(): BottomNavigationBarNativeImpl<*> = object : FragCovNativeImpl("bnav"), BottomNavigationBarNativeImpl<Any> {
        override fun setItems(items: List<Triple<String, String, String?>>) {}
        override fun setSelectedItemId(itemId: String) {}
        override fun getSelectedItemId(): String? = null
        override fun setOnItemSelected(listener: ((String) -> Unit)?) {}
    }
    override fun createProgressBar(): ProgressBarNativeImpl<*> = unsupported()
    override fun createSpinner(): SpinnerNativeImpl<*> = object : FragCovNativeImpl("spinner"), SpinnerNativeImpl<Any> {
        override fun setGrowStyle(grow: Boolean) {}
        override fun setLabel(label: String?) {}
    }
    override fun createPopover(): PopoverNativeImpl<*> = unsupported()
    override fun createDialogWindow(): DialogWindowNativeImpl<*> = FragCovDialogNativeImpl()
    override fun createFileBrowserDialog(): FileBrowserDialogNativeImpl = unsupported()
    override fun createStandardDialogs(): StandardDialogsNativeImpl = stdDialogs
    override fun createLazyList(): LazyListNativeImpl<*> = unsupported()
    override fun createLazyGrid(): LazyGridNativeImpl<*> = unsupported()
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

private class TestNavFragment(val tagName: String = "nav") : Fragment() {
    var savedCount = 0
    var restoredStateSeen: FragmentBundle? = null
    var backHandled = false
    var lastResize: Pair<Int, Int>? = null
    var lastConfig: WindowConfiguration? = null

    override fun onSaveInstanceState(outState: FragmentBundle) {
        savedCount++
        outState.putString("savedTag", tagName)
    }

    override fun onRestoreInstanceState(savedState: FragmentBundle) {
        restoredStateSeen = savedState
    }

    override fun onBackPressed(): Boolean = backHandled

    override fun onResize(viewportWidth: Int, viewportHeight: Int) {
        super.onResize(viewportWidth, viewportHeight)
        lastResize = viewportWidth to viewportHeight
    }

    override fun onConfigurationChanged(newConfig: WindowConfiguration) {
        super.onConfigurationChanged(newConfig)
        lastConfig = newConfig
    }
}

private class TestSingleWindowFrag : Fragment()
private class TestMultiWindowFrag : Fragment()
private class TestDialogFrag : Fragment()

private class MinimalIFragmentImpl(
    override val hostingWindow: IWindow? = null,
    override val attachedWindow: Window? = null
) : IFragment {
    override val state: FragmentState = FragmentState.RESUMED
    override val fragmentHost: FragmentHost? = null
    override var arguments: FragmentBundle? = FragmentBundle.of("init" to 1)
    override var softInputMode: SoftInputMode = SoftInputMode.UNSPECIFIED
    override var loading: Int = 0
    override val isLoading: Boolean get() = loading > 0
    override var onLoadingStateChanged: ((Boolean, Int) -> Unit)? = null
    override val activeTimerCount: Int = 0
    override var isDisposed: Boolean = false

    private var nav: Navbar? = null
    private var bnav: BottomNavigationBar? = null
    private var mb: MenuBar? = null
    private var tb: TitleBar? = null
    private var fs = false
    private var cutout = DisplayCutoutMode.DEFAULT
    private val prefs = PreferenceStore("min-ifrag")

    override fun setNavBar(navBar: Navbar?) { nav = navBar }
    override fun getNavBar(): Navbar? = nav
    override fun setBottomNavigationBar(bottomNav: BottomNavigationBar?) { bnav = bottomNav }
    override fun getBottomNavigationBar(): BottomNavigationBar? = bnav
    override fun setMenuBar(menuBar: MenuBar?) { mb = menuBar }
    override fun getMenuBar(): MenuBar? = mb
    override fun setTitleBar(titleBar: TitleBar?) { tb = titleBar }
    override fun getTitleBar(): TitleBar? = tb
    override fun setFullscreen(fullscreen: Boolean, cutoutMode: DisplayCutoutMode) { fs = fullscreen; cutout = cutoutMode }
    override fun isFullscreen(): Boolean = fs
    override fun getDisplayCutoutMode(): DisplayCutoutMode = cutout
    override fun beginLoading() { loading++ }
    override fun endLoading() { loading = (loading - 1).coerceAtLeast(0) }
    override fun onLoadingStart() {}
    override fun onLoadingFinished() {}
    override fun onCreate(savedState: FragmentBundle?) {}
    override fun onStart() {}
    override fun onResume() {}
    override fun onPause() {}
    override fun onStop() {}
    override fun onDestroy() {}
    override fun onSaveInstanceState(outState: FragmentBundle) {}
    override fun onRestoreInstanceState(savedState: FragmentBundle) {}
    override fun onConfigurationChanged(newConfig: WindowConfiguration) {}
    override fun onBackPressed(): Boolean = false
    override fun onWindowFocusChanged(hasFocus: Boolean) {}
    override fun getPreferenceStore(): PreferenceStore = prefs
    override fun setImmediate(block: () -> Unit): Int = 0
    override fun setTimeout(delayMs: Int, block: () -> Unit): Int = 0
    override fun setInterval(intervalMs: Int, block: () -> Unit): Int = 0
    override fun clearTimeout(id: Int) {}
    override fun clearInterval(id: Int) {}
    override fun clearAllTimers() {}
    override fun triggerTimer(id: Int): Boolean = false
    override fun flushTimeouts(maxDelayMs: Int): Int = 0
    override fun alert(message: String, title: String, onDismiss: () -> Unit) {}
    override fun confirm(message: String, title: String, onResult: (Boolean) -> Unit) {}
    override fun prompt(message: String, defaultValue: String, title: String, onResult: (String?) -> Unit) {}
    override fun promptInt(message: String, defaultValue: Int, min: Int, max: Int, title: String, onResult: (Int?) -> Unit) {}
    override fun dispose() { isDisposed = true }
}

private class FakeHistoryBridge : FragmentHistoryBridge {
    override val isSupported: Boolean = true
    var initialHash: String? = null
    var initialState: FragmentBundle? = null
    var popListener: ((String, Int?, FragmentBundle?) -> Unit)? = null
    val pushed = mutableListOf<Pair<String, Int>>()
    val replaced = mutableListOf<Pair<String, Int>>()
    var goBackResult = false
    var goForwardResult = false

    override fun currentRouteHash(): String? = initialHash
    override fun currentSavedState(): FragmentBundle? = initialState
    override fun pushState(route: String, historyIndex: Int, title: String, state: FragmentBundle?) {
        pushed.add(route to historyIndex)
    }
    override fun replaceState(route: String, historyIndex: Int, title: String, state: FragmentBundle?) {
        replaced.add(route to historyIndex)
    }
    override fun goBack(): Boolean = goBackResult
    override fun goForward(): Boolean = goForwardResult
    override fun setOnPopStateListener(listener: ((String, Int?, FragmentBundle?) -> Unit)?) {
        popListener = listener
    }
}

private class TestVSelectPage(
    private val failWith: String? = null
) : VSelectPageFragment<String>(listOf("Step1", "Step2"), 0, rowHeightPx = 36) {
    override fun selectItems(args: List<Any?>, onResult: (List<String>) -> Unit, onError: (String) -> Unit) {
        if (failWith != null) onError(failWith) else onResult(listOf("Alpha", "Beta"))
    }
    override fun renderRow(rowContainer: Container, item: String, index: Int, args: List<Any?>) {
        rowContainer.addChild(Label("$index:$item"))
    }
}

private class TestVHSelectPage(
    private val failWith: String? = null
) : VHSelectPageFragment<String>(listOf("Step1", "Step2"), 0) {
    var renderedDetail: String? = null
    override fun selectItems(args: List<Any?>, onResult: (Array<String>) -> Unit, onError: (String) -> Unit) {
        if (failWith != null) onError(failWith) else onResult(arrayOf("ItemA", "ItemB"))
    }
    override fun renderItem(detailContainer: Container, item: String) {
        renderedDetail = item
        detailContainer.addChild(Label(item))
    }
}

@JestSuite
val fragmentSystemLifecycleAndHelpersCoverageSuite: JestSuiteNode = jestSuite("FragmentSystemLifecycleAndHelpersCoverageTest") {

    var savedFactory: NativeFactory? = null

    beforeEach {
        savedFactory = GenericUI.activeFactory
        FragmentLaunchCoordinator.resetForTests(clearPlatformLauncher = true)
        Application.current?.dispose()
        Window.clearShownWindowsForTests()
        GenericUI.activeFactory = null
    }

    afterEach {
        FragmentLaunchCoordinator.resetForTests(clearPlatformLauncher = true)
        FragmentRegistry.unregister(TestSingleWindowFrag::class)
        FragmentRegistry.unregister(TestMultiWindowFrag::class)
        FragmentRegistry.unregister(TestDialogFrag::class)
        FragmentRegistry.unregister(TestNavFragment::class)
        FragmentRegistry.fallbackInstantiator = null
        Application.current?.dispose()
        Window.clearShownWindowsForTests()
        GenericUI.activeFactory = savedFactory
    }

    it("exercises FragmentHostSystem routing, popstate, breakpoints, deep links, and FragmentTransitionSpec presets") {
        val bridge = FakeHistoryBridge().apply {
            initialHash = "#detail"
            initialState = FragmentBundle.of("fromHash" to true)
        }
        val root = Container()
        val sys = FragmentHostSystem(
            rootContainer = root,
            appTitle = "MyApp",
            transitionSpec = FragmentTransitionSpec.Crossfade(0, 0),
            historyBridge = bridge
        )

        expect(sys.normalizeRoute("  #/home  ")).toEqual("/home")
        expect(sys.formatRouteHash("")).toEqual("#")
        expect(sys.formatRouteHash("#about")).toEqual("#about")

        sys.registerRoute<TestNavFragment>("", title = "Index") { TestNavFragment("index") }
        sys.registerRoute("home", TestNavFragment::class, title = "Home") { TestNavFragment("home") }
        sys.registerRoute("detail", TestNavFragment::class, title = "Detail") { TestNavFragment("detail") }
        expect(sys.getRouteEntry("#home")?.title).toEqual("Home")

        // Deep link resolves initial #detail
        val deep = sys.resolveInitialDeepLink(defaultRoute = "home")
        expect(deep).toBeDefined()
        expect(sys.currentRoute).toEqual("detail")
        expect(sys.resolveWindowTitle(deep)).toEqual("MyApp - Detail")

        // Push & pop & forward & replace
        val fHome = sys.navigateToRoute("home", FragmentBundle.of("k" to 1), addToBackStack = true)
        expect(sys.canGoBack).toBe(true)
        expect(sys.backStackDepth).toEqual(1)
        expect(sys.popBackStack()).toBe(true)
        expect(sys.canGoForward).toBe(true)
        expect(sys.forwardStackDepth).toEqual(1)
        expect(sys.goForward()).toBe(true)

        // Browser popstate back to index 0, forward to index 1, and route-based popstate
        bridge.popListener?.invoke("detail", 0, FragmentBundle.of("pop" to 1))
        expect(sys.currentRoute).toEqual("detail")
        bridge.popListener?.invoke("home", 1, FragmentBundle.of("pop" to 2))
        expect(sys.currentRoute).toEqual("home")
        bridge.popListener?.invoke("detail", null, FragmentBundle.of("pop" to 3))
        expect(sys.currentRoute).toEqual("detail")
        bridge.popListener?.invoke("home", null, FragmentBundle.of("pop" to 4))

        // Loading state & soft input mode
        val loadingEvents = mutableListOf<Boolean>()
        sys.onLoadingChanged = { loadingEvents.add(it) }
        val softModes = mutableListOf<SoftInputMode>()
        sys.onActiveFragmentSoftInputModeChanged = { softModes.add(it) }
        sys.currentFragment?.beginLoading()
        expect(sys.isAnyFragmentLoading).toBe(true)
        expect(root.hasClass("loading")).toBe(true)
        sys.currentFragment?.endLoading()
        expect(sys.isAnyFragmentLoading).toBe(false)
        sys.currentFragment?.softInputMode = SoftInputMode.ADJUST_RESIZE
        expect(sys.resolveEffectiveSoftInputMode()).toEqual(SoftInputMode.ADJUST_RESIZE)

        // Viewport breakpoint tiers & stylesheets & save/restore
        val sheet = CssStyleSheet.parse(".fragment { opacity: 0.95; }")
        val pre = object : PrecompiledStyleSheet {
            override val name = "p"
            override val sourcePath = "p.css"
            override val cssResourcePath = "p.css"
            override val styleSheet = sheet
            override val rawCss = ""
        }
        sys.onApplyStyleSheet(sheet, 500)
        sys.onApplyPrecompiledStyleSheet(pre, 700)
        for (w in listOf(400, 650, 850, 1100, 1300, 1500)) {
            sys.updateViewportSize(w, 800)
        }
        sys.onConfigurationChanged(WindowConfiguration(widthPx = 900, heightPx = 700, themeMode = ThemeMode.DARK))
        val saved = FragmentBundle()
        sys.onSaveInstanceState(saved)
        expect(saved.getString("fragmentHost.currentRoute")).toBeDefined()
        sys.onRestoreInstanceState(saved)

        // Exercise all FragmentTransitionSpec Companion presets directly
        val tf = TestNavFragment("trans")
        for (spec in listOf(
            FragmentTransitionSpec.None,
            FragmentTransitionSpec.Crossfade(120, 20),
            FragmentTransitionSpec.FadeExpandShrink(200, 25),
            FragmentTransitionSpec.SlideHorizontal(180, 15)
        )) {
            spec.onEnterBegin?.invoke(tf, spec.durationMs)
            spec.onEnterActivate?.invoke(tf, spec.durationMs)
            spec.onExitBegin?.invoke(tf, spec.durationMs)
            spec.onExitComplete?.invoke(tf)
        }

        sys.replaceFragment(fHome, "home", null)
        sys.dispose()
    }

    it("exercises FragmentHostFragment navigation chrome embedding, fallback navbar, and lifecycle forwarding") {
        val factory = FragCovFactory(providesNativeNavigationChrome = false)
        GenericUI.initialize(factory)

        val chromeCfg = FragmentNavigationChromeConfig(
            showBackButton = true,
            showForwardButton = true,
            preferTitleBarNavigation = true,
            showNavbarFallback = true
        ).apply {
            addLeading(Label("L"))
            addCenter(Label("C"))
            addTrailing(Label("T"))
        }
        val hostFrag = FragmentHostFragment(
            appTitle = "HostApp",
            transitionSpec = FragmentTransitionSpec.None,
            navigationChrome = chromeCfg
        )
        hostFrag.registerRoute<TestNavFragment>("r1", "Route One") { TestNavFragment("r1") }
        hostFrag.registerRoute<TestNavFragment>("r2", "Route Two") { TestNavFragment("r2") }

        val win = Window("HostWin").apply { setFragment(hostFrag) }
        win.show(factory)

        hostFrag.navigateToRoute("r1", addToBackStack = false)
        val f2 = hostFrag.navigateToRoute("r2", addToBackStack = true) as TestNavFragment
        expect(hostFrag.backStackDepth).toEqual(1)
        expect(hostFrag.canGoBack).toBe(true)

        // Fallback navbar branch when preferTitleBarNavigation = false
        chromeCfg.preferTitleBarNavigation = false
        hostFrag.refreshNavigationChrome()
        expect(hostFrag.fallbackNavbar.isVisible).toBe(true)

        // Back button / onBackPressed delegates to active child then pops
        f2.backHandled = true
        expect(hostFrag.onBackPressed()).toBe(true)
        f2.backHandled = false
        expect(hostFrag.onBackPressed()).toBe(true)
        expect(hostFrag.goForward()).toBe(true)

        hostFrag.onResize(800, 600)
        hostFrag.onConfigurationChanged(WindowConfiguration(widthPx = 800, heightPx = 600))
        hostFrag.onWindowFocusChanged(true)
        hostFrag.onPresentationModeChanged(WindowPresentationMode.COMPACT_FLOATING)

        chromeCfg.clearCustomComponents()
        win.close()
    }

    it("exercises Fragment lifecycle, timers, dialogs, and IFragment DefaultImpls") {
        val factory = FragCovFactory()
        GenericUI.initialize(factory)

        val minIFrag: IFragment = MinimalIFragmentImpl()
        expect(minIFrag.application).toBeNull()
        expect(minIFrag.launchArgs?.getInt("init")).toEqual(1)
        expect(minIFrag.titleCapabilities).toBeDefined()
        expect(minIFrag.windowChromePreference).toBeDefined()
        expect(minIFrag.supportsEmbeddedClientTitleBar).toBe(false)
        expect(minIFrag.supportsMultipleWindows).toBe(true)
        expect(minIFrag.supportsDialogWindows).toBe(true)
        expect(minIFrag.isWindowVisible).toBe(false)
        minIFrag.hideWindow()
        minIFrag.showWindow()
        minIFrag.onResize(100, 100)
        minIFrag.presentationMode = WindowPresentationMode.NORMAL
        minIFrag.onPresentationModeChanged(WindowPresentationMode.NORMAL)
        minIFrag.requestChromeSync()
        minIFrag.onBeginEnterTransition(10)
        minIFrag.onActivateEnterTransition(10)
        minIFrag.onBeginExitTransition(10)
        minIFrag.onFinishExitTransition()

        FragmentRegistry.register<TestNavFragment> { TestNavFragment() }
        expect(minIFrag.canOpenAdditionalWindow<TestNavFragment>()).toBe(false)

        val win = Window("FragWin")
        val frag = TestNavFragment("main")
        frag.setNavBar(Navbar("Nav"))
        frag.setBottomNavigationBar(BottomNavigationBar().addItem("a", "A"))
        frag.setMenuBar(MenuBar().addMenu(Menu("File")))
        frag.setTitleBar(TitleBar(showWindowTitle = true))
        win.setFragment(frag)
        win.show(factory)

        frag.setFullscreen(true, DisplayCutoutMode.SHORT_EDGES)
        expect(frag.isFullscreen()).toBe(true)
        expect(frag.getDisplayCutoutMode()).toEqual(DisplayCutoutMode.SHORT_EDGES)
        frag.setFullscreen(false)
        expect(frag.isWindowVisible).toBe(true)
        frag.hideWindow()
        expect(frag.isWindowVisible).toBe(false)
        frag.showWindow()

        // Timers on Fragment
        var immFired = 0
        var tOutFired = 0
        var intervalFired = 0
        frag.setImmediate { immFired++ }
        val tId = frag.setTimeout(50) { tOutFired++ }
        val iId = frag.setInterval(50) { intervalFired++ }
        expect(frag.activeTimerCount).toEqual(2)
        expect(frag.flushTimeouts(100)).toEqual(1)
        expect(frag.triggerTimer(iId)).toBe(true)
        frag.clearTimeout(tId)
        frag.clearInterval(iId)
        frag.clearAllTimers()
        expect(immFired).toEqual(1)
        expect(tOutFired).toEqual(1)
        expect(intervalFired).toEqual(1)

        // Dialog helpers on Fragment
        var alerted = false
        var confirmed: Boolean? = null
        var prompted: String? = null
        var promptIntRes: Int? = -1
        frag.alert("Msg", "Title") { alerted = true }
        frag.confirm("Ok?") { confirmed = it }
        frag.prompt("Val?", "def") { prompted = it }
        frag.promptInt("Num?", 1, 1, 100) { promptIntRes = it }
        factory.stdDialogs.promptAnswer = "999"
        var outOfRangeInt: Int? = -1
        frag.promptInt("Num?", 1, 1, 10) { outOfRangeInt = it }
        expect(alerted).toBe(true)
        expect(confirmed).toBe(true)
        expect(prompted).toEqual("42")
        expect(promptIntRes).toEqual(42)
        expect(outOfRangeInt).toBeNull()

        // Reified startFragment & finishFragment
        val launched = frag.startFragment<TestNavFragment>("argKey" to "argVal")
        expect(launched.arguments?.getString("argKey")).toEqual("argVal")
        expect(launched.finishFragment()).toBe(true)
        win.close()
    }

    it("exercises FragmentRegistry overloads and FragmentLaunchCoordinator multi-window/dialog/finish paths") {
        FragmentRegistry.register<TestSingleWindowFrag>(
            multipleWindows = false,
            dialog = false,
            label = "Single",
            isMainFragment = false
        ) { TestSingleWindowFrag() }
        FragmentRegistry.register(
            fragmentClass = TestMultiWindowFrag::class,
            fragmentId = "com.test.MultiWinFrag",
            route = "/multi-win",
            multipleWindows = true,
            dialog = false,
            label = "Multi",
            isMainFragment = false
        ) { TestMultiWindowFrag() }
        FragmentRegistry.registerNoArg<TestDialogFrag>(
            multipleWindows = false,
            dialog = true,
            label = "Dlg"
        ) { TestDialogFrag() }

        expect(FragmentRegistry.isRegistered(TestMultiWindowFrag::class)).toBe(true)
        expect(FragmentRegistry.canInstantiate(TestMultiWindowFrag::class)).toBe(true)
        expect(FragmentRegistry.supportsMultipleWindows(TestMultiWindowFrag::class)).toBe(true)
        expect(FragmentRegistry.isDialogFragment(TestDialogFrag::class)).toBe(true)
        expect(FragmentRegistry.resolveRoute(TestMultiWindowFrag::class)).toEqual("/multi-win")
        expect(FragmentRegistry.resolveFragmentClass("/multi-win")).toEqual(TestMultiWindowFrag::class)
        expect(FragmentRegistry.resolveFragmentClass("multi-win")).toEqual(TestMultiWindowFrag::class)
        expect(FragmentRegistry.resolveFragmentClass("MultiWinFrag")).toEqual(TestMultiWindowFrag::class)
        expect(FragmentRegistry.getMetadataByIdOrRoute("com.test.MultiWinFrag")?.label).toEqual("Multi")

        val factory = FragCovFactory(supportsMultipleWindows = true, supportsDialogWindows = true)
        GenericUI.initialize(factory)
        val app = Application().apply {
            exitWhenNoFragmentsOpen = false
        }
        val rootFrag = TestNavFragment("root")
        app.setFragment(rootFrag)
        app.mainWindow.show(factory)

        // Start fragment in additional window
        val multiInstance = rootFrag.startFragment<TestMultiWindowFrag>(openAdditionalWindow = true)
        expect(FragmentLaunchCoordinator.hasOpenFragments()).toBe(true)
        expect(multiInstance.finishFragment()).toBe(true)

        // Start dialog fragment and reuse open dialog instance
        val d1 = rootFrag.startFragment<TestDialogFrag>(launchArgs = FragmentBundle.of("step" to 1))
        val d2 = rootFrag.startFragment<TestDialogFrag>(launchArgs = FragmentBundle.of("step" to 2))
        expect(d1 === d2).toBe(true)
        expect(d1.arguments?.getInt("step")).toEqual(2)
        expect(d1.finishFragment()).toBe(true)

        // Error branches: single-window fragment with openAdditionalWindow = true
        var threwFragMulti = false
        try {
            rootFrag.startFragment<TestSingleWindowFrag>(openAdditionalWindow = true)
        } catch (_: FragmentMultipleWindowsUnsupportedException) {
            threwFragMulti = true
        }
        expect(threwFragMulti).toBe(true)

        // Platform launcher intercept
        var platformLaunched = false
        FragmentLaunchCoordinator.platformLauncher = FragmentPlatformLauncher { _, _, _, _, _, _ ->
            platformLaunched = true
            true
        }
        rootFrag.startFragment<TestMultiWindowFrag>()
        expect(platformLaunched).toBe(true)
        FragmentLaunchCoordinator.platformLauncher = null

        // Single-window factory throws MultipleWindowsUnsupportedException
        app.mainWindow.close()
        val singleFactory = FragCovFactory(supportsMultipleWindows = false, supportsDialogWindows = false)
        GenericUI.initialize(singleFactory)
        val singleRoot = TestNavFragment("singleRoot")
        val singleWin = Window("SingleWin").apply { setFragment(singleRoot) }
        singleWin.show(singleFactory)
        try {
            var threwSysMulti = false
            try {
                singleRoot.startFragment<TestMultiWindowFrag>(openAdditionalWindow = true)
            } catch (_: MultipleWindowsUnsupportedException) {
                threwSysMulti = true
            }
            expect(threwSysMulti).toBe(true)

            var threwNoDlg = false
            try {
                singleRoot.startFragment<TestDialogFrag>()
            } catch (_: UnsupportedBackendCapabilityException) {
                threwNoDlg = true
            }
            expect(threwNoDlg).toBe(true)
        } finally {
            singleWin.close()
        }
    }

    it("exercises TabbedFragment classic/chromium modes, mobile overview, search picker, and tab mutations") {
        val factory = FragCovFactory()
        GenericUI.initialize(factory)

        val tabbed = TabbedFragment(
            TabbedFragmentConfig(
                chromeMode = TabbedChromeMode.AUTO,
                mobileBreakpointWidthPx = 720,
                showNewTabButton = true,
                allowCloseLastTab = false,
                persistLastActiveTabKey = "test.activeTab",
                chromeStyle = TabbedChromeStyle.CHROMIUM,
                showTabSearchButton = true,
                connectActiveTabToNavbar = true
            )
        )
        tabbed.setTabNavbar(Navbar("Browser"))
        val win = Window("TabsWin").apply { setFragment(tabbed) }
        win.show(factory)

        tabbed.openTab("t1", "First", subtitle = "sub1", badgeText = "3", pinned = true) { TestNavFragment("t1") }
        tabbed.openAndSelectTab(TabItemSpec(tabId = "t2", title = "Second", closable = true, fragmentFactory = { TestNavFragment("t2") }))
        tabbed.openTab("t3", "Third", closable = false) { TestNavFragment("t3") }

        expect(tabbed.tabCount).toEqual(3)
        expect(tabbed.activeTabId).toEqual("t2")
        expect(tabbed.selectTabAt(0)).toBe(true)
        expect(tabbed.activeTabIndex).toEqual(0)

        expect(tabbed.updateTabTitle("t2", "Second Renamed", "sub2")).toBe(true)
        expect(tabbed.updateTabSubtitle("t2", "sub2b")).toBe(true)
        expect(tabbed.updateTabBadge("t2", "99")).toBe(true)
        expect(tabbed.updateTabIcon("t2", iconUrl = "data:image/svg+xml;utf8,<svg/>", tintIconToTheme = true)).toBe(true)
        expect(tabbed.moveTab(1, 2)).toBe(true)
        expect(tabbed.getTabFragment("t2")).toBeDefined()
        expect(tabbed.getOrCreateTabFragment("t3")).toBeDefined()

        // Pinned & non-closable guards
        expect(tabbed.closeTab("t1", forceClosePinned = false)).toBe(false)
        expect(tabbed.closeTab("t3")).toBe(false)
        expect(tabbed.closeTab("t2")).toBe(true)

        // New tab callback
        tabbed.onNewTabRequested = { TabItemSpec("t4", "Fourth", fragmentFactory = { TestNavFragment("t4") }) }
        expect(tabbed.requestNewTab()?.tabId).toEqual("t4")

        // Search picker custom + default popup
        var searchCustomCalled = 0
        tabbed.onTabSearchRequested = { searchCustomCalled++ }
        tabbed.openTabSearchPicker()
        expect(searchCustomCalled).toEqual(1)
        tabbed.onTabSearchRequested = null
        tabbed.openTabSearchPicker()

        // Mobile overview + style switch to CLASSIC
        tabbed.updateViewportSize(480, 800)
        expect(tabbed.isCompactMode).toBe(true)
        tabbed.toggleMobileTabOverview()
        expect(tabbed.isMobileTabOverviewOpen).toBe(true)
        tabbed.toggleMobileTabOverview()
        expect(tabbed.isMobileTabOverviewOpen).toBe(false)

        tabbed.chromeStyleOverride = TabbedChromeStyle.CLASSIC
        tabbed.chromeModeOverride = TabbedChromeMode.DESKTOP_BROWSER_TABS
        tabbed.updateViewportSize(1200, 800)
        expect(tabbed.resolvedChromeStyle).toEqual(TabbedChromeStyle.CLASSIC)

        win.close()
    }

    it("exercises HybridColumnFragment, ResponsiveMasterDetailFragment, HybridSplitNavigationFragment, CollapsibleBottomDockFragment, and remaining helper fragments") {
        val factory = FragCovFactory()
        GenericUI.initialize(factory)

        // 1. HybridColumnFragment
        val colFrag = HybridColumnFragment(
            foldMode = HybridFoldMode.PIN_FIRST_COLUMN_TOP,
            tabPlacement = HybridTabPlacement.ADAPTIVE_TOP_IN_COLUMNS_BOTTOM_IN_SINGLE,
            fullscreenPolicy = HybridFullscreenPolicy.MANUAL_ONLY
        )
        val colChildFrag = TestNavFragment("colChild").apply { backHandled = true }
        colFrag.addColumn("c1", "Col 1", component = Label("One"))
        colFrag.addFragmentColumn(HybridColumnSpec("c2", "Col 2"), colChildFrag)
        val win1 = Window("ColWin").apply { setFragment(colFrag) }
        win1.show(factory)
        colFrag.enableDynamicFullscreen(HybridFullscreenPolicy.MANUAL_ONLY)
        colFrag.setFullscreen(true)
        expect(colFrag.isFullscreen()).toBe(true)
        colFrag.onResize(600, 800)
        colFrag.onConfigurationChanged(WindowConfiguration(600, 800))
        colFrag.selectTab("c2")
        expect(colFrag.onBackPressed()).toBe(true)
        expect(colFrag.onBackPressed()).toBe(true)
        colFrag.onPresentationModeChanged(WindowPresentationMode.COMPACT_FLOATING)
        colFrag.onPresentationModeChanged(WindowPresentationMode.NORMAL)
        colFrag.disableDynamicFullscreen()
        win1.close()

        // 2. ResponsiveMasterDetailFragment
        val mdFrag = ResponsiveMasterDetailFragment()
        val masterF = TestNavFragment("master")
        val detailF = TestNavFragment("detail")
        val inspF = TestNavFragment("insp")
        mdFrag.setMasterPane(Label("M"))
        mdFrag.setDetailPane(Label("D"))
        mdFrag.setInspectorPane(Label("I"))
        mdFrag.setMasterFragment(masterF)
        mdFrag.setDetailFragment(detailF)
        mdFrag.setInspectorFragment(inspF)
        mdFrag.isInspectorOpen = true
        val win2 = Window("MDWin").apply { setFragment(mdFrag) }
        win2.show(factory)
        mdFrag.onResize(480, 800)
        mdFrag.openDetailInCompact()
        mdFrag.onConfigurationChanged(WindowConfiguration(480, 800))
        expect(mdFrag.onBackPressed()).toBe(true)
        win2.close()

        // 3. HybridSplitNavigationFragment
        val splitNav = HybridSplitNavigationFragment(initialInColumnMode = false)
        var navBtnClicked = 0
        splitNav.setHeaderComponent(Label("Header"))
        splitNav.addSection("s1", "Sec 1", content = Label("C1"))
        val secFrag = TestNavFragment("s2").apply { backHandled = true }
        splitNav.addFragmentSection("s2", "Sec 2", fragment = secFrag)
        splitNav.addButtonSection("b1", "Act") { navBtnClicked++ }
        splitNav.addButtonSection(ButtonTab("Act2", "b2"))
        val win3 = Window("SplitNavWin").apply { setFragment(splitNav) }
        win3.show(factory)
        expect(splitNav.selectSection("s2")).toBe(true)
        expect(splitNav.getSectionFragment("s2") === secFrag).toBe(true)
        expect(splitNav.onBackPressed()).toBe(true)
        splitNav.inColumnMode = true
        splitNav.onResize(1024, 768)
        splitNav.onConfigurationChanged(WindowConfiguration(1024, 768))
        expect(splitNav.removeSection("s1")).toBe(true)
        win3.close()

        // 4. CollapsibleBottomDockFragment
        val dockFrag = CollapsibleBottomDockFragment()
        val mainF = TestNavFragment("mainDock")
        val barF = TestNavFragment("barDock")
        val sheetF = TestNavFragment("sheetDock")
        dockFrag.setMainContent(Label("Main"))
        dockFrag.setDockContent(Label("Dock"), Label("Sheet"))
        dockFrag.setMainFragment(mainF)
        dockFrag.setDockFragment(barF, sheetF)
        val win4 = Window("DockWin").apply { setFragment(dockFrag) }
        win4.show(factory)
        dockFrag.expandDock()
        expect(dockFrag.onBackPressed()).toBe(true)
        dockFrag.toggleDockExpanded()
        dockFrag.collapseDock()
        dockFrag.onResize(900, 700)
        dockFrag.onConfigurationChanged(WindowConfiguration(900, 700))
        dockFrag.onPresentationModeChanged(WindowPresentationMode.FULLSCREEN)
        win4.close()

        // 5. SplitPaneFragment, ColumnLayoutFragment, AdaptiveNavigationScaffoldFragment, LayeredFragment, WizardStepperFragment
        val spFrag = SplitPaneFragment(Orientation.HORIZONTAL, 0.4f)
        spFrag.setPanes(Label("L"), Label("R"))
        spFrag.setFragments(TestNavFragment("l"), TestNavFragment("r"))
        spFrag.orientation = Orientation.VERTICAL
        spFrag.dividerPosition = 0.6f
        spFrag.performCreate()
        spFrag.onResize(800, 600)
        spFrag.onConfigurationChanged(WindowConfiguration(800, 600))

        val colLayoutFrag = ColumnLayoutFragment(gutter = SpacingScale.TWO, rowCols = 2)
        colLayoutFrag.addColumn(Column(ColumnSpec(span = 6)))
        colLayoutFrag.addColumn(span = 6, md = 4, content = Label("Cell"))
        expect(colLayoutFrag.columns.size).toEqual(2)
        colLayoutFrag.clearColumns()

        val adaptFrag = AdaptiveNavigationScaffoldFragment()
        adaptFrag.addDestination("d1", "Dest 1", content = Label("D1"))
        val destF = TestNavFragment("d2").apply { backHandled = true }
        adaptFrag.addFragmentDestination("d2", "Dest 2", fragment = destF)
        adaptFrag.selectDestination("d2")
        expect(adaptFrag.getDestinationFragment("d2") === destF).toBe(true)
        expect(adaptFrag.onBackPressed()).toBe(true)
        adaptFrag.onResize(500, 800)
        adaptFrag.onConfigurationChanged(WindowConfiguration(900, 800))
        expect(adaptFrag.removeDestination("d1")).toBe(true)

        val layeredFrag = LayeredFragment()
        val l1 = Label("Base")
        val l2 = Label("Overlay")
        layeredFrag.addFillLayer(l1, zIndex = 1)
        layeredFrag.addFloatingLayer(l2, alignment = LayerAlignment.BOTTOM_END, offsetXPx = 8, offsetYPx = 8)
        layeredFrag.setLayerConstraint(l2, LayerConstraint.fill())
        expect(layeredFrag.layers.size).toEqual(2)
        layeredFrag.removeLayer(l1)
        layeredFrag.clearLayers()

        var wizardDone = 0
        val wizard = WizardStepperFragment { wizardDone++ }
        wizard.addStep("One", TestNavFragment("w1"))
        wizard.addStep("Two", TestNavFragment("w2"))
        wizard.performCreate()
        expect(wizard.nextStep()).toBe(true)
        expect(wizard.currentStepIndex).toEqual(1)
        expect(wizard.onBackPressed()).toBe(true)
        expect(wizard.currentStepIndex).toEqual(0)
        expect(wizard.nextStep()).toBe(true)
        expect(wizard.nextStep()).toBe(false)
        expect(wizardDone).toEqual(1)

        // 6. VSelectPageFragment & VHSelectPageFragment
        val vSelectOk = TestVSelectPage()
        vSelectOk.performCreate()
        expect(vSelectOk.loadedItems).toEqual(listOf("Alpha", "Beta"))
        vSelectOk.scrollItem(1)
        val vSelectErr = TestVSelectPage(failWith = "BoomV")
        vSelectErr.performCreate()
        expect(factory.stdDialogs.lastAlertTitle).toEqual("Notice")

        val vhSelectOk = TestVHSelectPage()
        vhSelectOk.performCreate()
        expect(vhSelectOk.selectItem("ItemB")).toBe(true)
        expect(vhSelectOk.renderedDetail).toEqual("ItemB")
        vhSelectOk.clearSelection()
        vhSelectOk.scrollToTop()
        vhSelectOk.scrollToBottom()
        val vhSelectErr = TestVHSelectPage(failWith = "BoomVH")
        vhSelectErr.performCreate()
    }
}
