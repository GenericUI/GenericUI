package com.nexustools.genericui.core

import com.nexustools.genericui.animation.AnimationHandle
import com.nexustools.genericui.animation.AnimationSpec
import com.nexustools.genericui.component.action.Button
import com.nexustools.genericui.component.action.IButton
import com.nexustools.genericui.component.action.setOnClick
import com.nexustools.genericui.component.fragment.Fragment
import com.nexustools.genericui.component.fragment.FragmentBundle
import com.nexustools.genericui.component.fragment.FragmentContainer
import com.nexustools.genericui.component.fragment.FragmentHost
import com.nexustools.genericui.component.fragment.FragmentLaunchCoordinator
import com.nexustools.genericui.component.fragment.FragmentPlatformLauncher
import com.nexustools.genericui.component.fragment.FragmentRegistry
import com.nexustools.genericui.component.fragment.IFragment
import com.nexustools.genericui.component.fragment.canOpenAdditionalWindow
import com.nexustools.genericui.component.fragment.helper.FragmentHistoryBridge
import com.nexustools.genericui.component.fragment.startFragment
import com.nexustools.genericui.component.layout.AdaptiveCardLayout
import com.nexustools.genericui.component.layout.AdaptiveNavigationScaffoldLayout
import com.nexustools.genericui.component.layout.AspectRatioLayout
import com.nexustools.genericui.component.layout.CollapsibleBottomDockLayout
import com.nexustools.genericui.component.layout.CollapsiblePanelLayout
import com.nexustools.genericui.component.layout.ColumnLayout
import com.nexustools.genericui.component.layout.Container
import com.nexustools.genericui.component.layout.HybridColumnLayout
import com.nexustools.genericui.component.layout.HybridSplitNavigationLayout
import com.nexustools.genericui.component.layout.LayeredLayout
import com.nexustools.genericui.component.layout.LayoutFactory
import com.nexustools.genericui.component.layout.ResponsiveBentoGridLayout
import com.nexustools.genericui.component.layout.ResponsiveMasterDetailLayout
import com.nexustools.genericui.component.layout.SplitPaneLayout
import com.nexustools.genericui.component.navigation.BottomNavigationBar
import com.nexustools.genericui.component.navigation.Navbar
import com.nexustools.genericui.component.shell.Application
import com.nexustools.genericui.component.shell.IApplication
import com.nexustools.genericui.component.shell.MenuBar
import com.nexustools.genericui.component.shell.Window
import com.nexustools.genericui.component.shell.canOpenAdditionalWindow
import com.nexustools.genericui.component.shell.startFragment
import com.nexustools.genericui.component.system.PreferenceStore
import com.nexustools.genericui.component.tabs.TabPosition
import com.nexustools.genericui.component.typography.ILabelTarget
import com.nexustools.genericui.enums.bootstrap.BootstrapType
import com.nexustools.genericui.enums.fragment.FragmentState
import com.nexustools.genericui.enums.system.BackendTarget
import com.nexustools.genericui.enums.ui.ObjectFit
import com.nexustools.genericui.enums.ui.Orientation
import com.nexustools.genericui.enums.ui.ThemeMode
import com.nexustools.genericui.enums.window.DisplayCutoutMode
import com.nexustools.genericui.enums.window.SoftInputMode
import com.nexustools.genericui.enums.window.WindowState
import com.nexustools.genericui.event.KeyEvent
import com.nexustools.genericui.event.PointerEvent
import com.nexustools.genericui.event.WheelEvent
import com.nexustools.genericui.exception.NativeUninitializedException
import com.nexustools.genericui.exception.UnsupportedBackendCapabilityException
import com.nexustools.genericui.geometry.Point
import com.nexustools.genericui.geometry.Rect
import com.nexustools.genericui.geometry.Size
import com.nexustools.genericui.image.ImageBuffer
import com.nexustools.genericui.image.PixelFormat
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
import com.nexustools.genericui.nativeimpl.system.AnimationNativeImpl
import com.nexustools.genericui.nativeimpl.system.NetworkMonitorNativeImpl
import com.nexustools.genericui.nativeimpl.system.PermissionManagerNativeImpl
import com.nexustools.genericui.nativeimpl.system.SystemTrayNativeImpl
import com.nexustools.genericui.nativeimpl.system.UiTimerNativeImpl
import com.nexustools.genericui.nativeimpl.system.UserDirectoryNativeImpl
import com.nexustools.genericui.nativeimpl.tabs.TabContainerNativeImpl
import com.nexustools.genericui.nativeimpl.tabs.TabNativeImpl
import com.nexustools.genericui.nativeimpl.typography.MarkdownViewNativeImpl
import com.nexustools.genericui.nativeimpl.typography.TextNativeImpl
import com.nexustools.genericui.res.Resources
import com.nexustools.genericui.resources.ResourceID
import com.nexustools.genericui.resources.ResourceResolverNativeImpl
import com.nexustools.genericui.resources.ResourceType
import com.nexustools.genericui.style.color.ImageTintMode
import com.nexustools.genericui.style.color.RgbaColor
import com.nexustools.genericui.style.css.ComputedStyle
import com.nexustools.genericui.style.css.CssLength
import com.nexustools.genericui.style.css.CssProperty
import com.nexustools.genericui.style.css.CssRule
import com.nexustools.genericui.style.css.CssSelectorNode
import com.nexustools.genericui.style.css.CssStyleSheet
import com.nexustools.genericui.style.css.CssTransitionProperty
import com.nexustools.genericui.style.css.PrecompiledStyleSheet
import com.nexustools.genericui.style.css.StyledVisualSpec
import com.nexustools.genericui.style.theme.ThemeConfig
import com.nexustools.genericui.style.transition.ContainerAnimationFrameState
import com.nexustools.genericui.style.transition.CssTransitionSpec
import com.nexustools.genericui.system.ClipboardService
import com.nexustools.genericui.window.IWindow
import com.nexustools.genericui.window.TitleBar
import com.nexustools.genericui.window.TitleCapabilities
import com.nexustools.genericui.window.WindowChromePreference
import com.nexustools.genericui.window.WindowConfiguration
import com.nexustools.genericui.window.WindowPresentationMode
import com.nexustools.genericui.window.canOpenAdditionalWindow
import com.nexustools.genericui.window.startFragment
import com.nexustools.knode.buffer.KNodeBuffer
import com.nexustools.knode.buffer.KNodeBufferEncoding
import com.nexustools.knode.jest.dsl.JestSuite
import com.nexustools.knode.jest.dsl.JestSuiteNode
import com.nexustools.knode.jest.dsl.jestSuite
import kotlin.reflect.KClass

private open class W10MinNative(override val componentClassPrefix: String = "min") : NativeImpl<Any> {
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
    override fun getBounds(): Rect = Rect(0, 0, 120, 40)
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

private open class W10MinContainerNative(prefix: String = "container") : W10MinNative(prefix), ContainerNativeImpl<Any> {
    val added = mutableListOf<Pair<NativeImpl<*>, Int>>()
    override fun addChildNative(childImpl: NativeImpl<*>, index: Int) { added.add(childImpl to index) }
    override fun removeChildNative(childImpl: NativeImpl<*>) {}
    override fun clearChildrenNative() { added.clear() }
}

private class W10MinWindowNative : W10MinContainerNative("window"), WindowNativeImpl<Any> {
    override val supportsCustomTitleBar: Boolean = false
    override val supportsEmbeddedMenuBarInTitleBar: Boolean = false
    override val supportsMultiWindow: Boolean = true
    private var title = "MinWin"
    private var size = Size(640, 480)
    private var state = WindowState.NORMAL
    var fs = false
    var fsCutout = DisplayCutoutMode.DEFAULT
    override fun setTitle(title: String) { this.title = title }
    override fun getTitle(): String = title
    override fun setWindowSize(size: Size) { this.size = size }
    override fun getWindowSize(): Size = size
    override fun setWindowState(state: WindowState) { this.state = state }
    override fun getWindowState(): WindowState = state
    override fun setFullscreen(fullscreen: Boolean, cutoutMode: DisplayCutoutMode) { fs = fullscreen; fsCutout = cutoutMode }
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

private class W10MinAppNative : ApplicationNativeImpl<Any> {
    override val nativeApplication: Any = "min-app"
    override var isDisposed: Boolean = false
    private var mode = ThemeMode.AUTO
    var exitedCode: Int = -1
    override fun dispose() { isDisposed = true }
    override fun setThemeMode(mode: ThemeMode) { this.mode = mode }
    override fun getThemeMode(): ThemeMode = mode
    override fun runEventLoop(onStarted: () -> Unit) { onStarted() }
    override fun exitApplication(exitCode: Int) { exitedCode = exitCode }
}

private class W10MinImageNative : W10MinNative("img"), ImageNativeImpl<Any> {
    private var url: String? = null
    private var fit = ObjectFit.CONTAIN
    override fun setSourceUrl(url: String?) { this.url = url }
    override fun getSourceUrl(): String? = url
    override fun setFallbackText(fallback: String?) {}
    override fun setObjectFit(fit: ObjectFit) { this.fit = fit }
    override fun getObjectFit(): ObjectFit = fit
}

private class W10MinTabContainerNative : W10MinContainerNative("tab-container"), TabContainerNativeImpl<Any> {
    val titles = mutableListOf<String>()
    private var selected = 0
    override fun addTabNative(title: String, contentImpl: NativeImpl<*>, index: Int) { titles.add(title) }
    override fun removeTabNative(index: Int) { if (index in titles.indices) titles.removeAt(index) }
    override fun setTabTitleNative(index: Int, title: String) { if (index in titles.indices) titles[index] = title }
    override fun setSelectedTabIndex(index: Int, fadeTransition: Boolean) { selected = index }
    override fun getSelectedTabIndex(): Int = selected
    override fun setOnTabSelected(listener: ((Int) -> Unit)?) {}
}

private class W10MinTabNative : W10MinContainerNative("tab"), TabNativeImpl<Any> {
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

private class W10MinLazyListNative : W10MinContainerNative("lazylist"), LazyListNativeImpl<Any> {
    override fun setOrientation(orientation: Orientation) {}
    override fun setItemCount(count: Int, itemFactory: (index: Int) -> NativeImpl<*>) {}
    override fun notifyItemRangeChanged(startIndex: Int, count: Int) {}
    override fun scrollToIndex(index: Int) {}
}

private class W10MinLazyGridNative : W10MinContainerNative("lazygrid"), LazyGridNativeImpl<Any> {
    override fun setColumns(columns: Int) {}
    override fun setItemCount(count: Int, itemFactory: (index: Int) -> NativeImpl<*>) {}
    override fun scrollToIndex(index: Int) {}
}

private class W10MinNavbarNative : W10MinContainerNative("navbar"), NavbarNativeImpl<Any> {
    private var title = "Nav"
    override fun setBrandTitle(title: String) { this.title = title }
    override fun getBrandTitle(): String = title
}

private class W10MinDockWindowNative : W10MinContainerNative("dock-win"), DockWindowNativeImpl<Any> {
    override fun setTitle(title: String) {}
    override fun setWindowBounds(bounds: Rect) {}
    override fun showDockWindow() {}
    override fun hideDockWindow() {}
    override fun setOnDockWindowCloseRequested(listener: (() -> Unit)?) {}
}

private class W10MinStyledCompNative : W10MinNative("styled-comp"), StyledComponentNativeImpl<Any> {
    private var spec = StyledVisualSpec()
    override fun setStyledVisuals(visuals: StyledVisualSpec) { spec = visuals }
    override fun getStyledVisuals(): StyledVisualSpec = spec
    override fun setHoverVisuals(visuals: StyledVisualSpec?) {}
    override fun setFocusVisuals(visuals: StyledVisualSpec?) {}
    override fun setActiveVisuals(visuals: StyledVisualSpec?) {}
    override fun setDisabledVisuals(visuals: StyledVisualSpec?) {}
}

private class W10MinStyledBtnNative : W10MinNative("styled-btn"), StyledButtonNativeImpl<Any> {
    private var txt = ""
    private var ico: String? = null
    private var base = StyledVisualSpec()
    private var hover: StyledVisualSpec? = null
    private var focus: StyledVisualSpec? = null
    private var active: StyledVisualSpec? = null
    private var disabled: StyledVisualSpec? = null
    var hovered = false
    var focused = false
    var pressed = false
    override fun isHoveredState(): Boolean = hovered
    override fun isFocusedState(): Boolean = focused
    override fun isActivePressedState(): Boolean = pressed
    override fun setText(text: String) { txt = text }
    override fun getText(): String = txt
    override fun setIcon(icon: String?) { ico = icon }
    override fun getIcon(): String? = ico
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

private class W10MinStyledTextNative : W10MinNative("styled-txt"), StyledTextInputNativeImpl<Any> {
    private var value = ""
    private var ph = ""
    private var lbl: String? = null
    private var base = StyledVisualSpec()
    private var hover: StyledVisualSpec? = null
    private var focus: StyledVisualSpec? = null
    private var active: StyledVisualSpec? = null
    private var disabled: StyledVisualSpec? = null
    var hovered = false
    var focused = false
    var pressed = false
    override fun isHoveredState(): Boolean = hovered
    override fun isFocusedState(): Boolean = focused
    override fun isActivePressedState(): Boolean = pressed
    override fun setValue(value: String) { this.value = value }
    override fun getValue(): String = value
    override fun setPlaceholder(placeholder: String) { ph = placeholder }
    override fun getPlaceholder(): String = ph
    override fun setLabel(label: String?) { lbl = label }
    override fun getLabel(): String? = lbl
    override fun setReadOnly(readOnly: Boolean) {}
    override fun setPasswordMode(password: Boolean) {}
    override fun setMultiline(multiline: Boolean) {}
    override fun setOnValueChanged(listener: ((String) -> Unit)?) {}
    override fun setOnSubmit(listener: ((String) -> Unit)?) {}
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

private class W10MinStandardDialogs : StandardDialogsNativeImpl {
    var lastAlertOk: String = ""
    var lastConfirmCancel: String = ""
    var lastPromptDefault: String = ""
    var lastChoiceIdx: Int = -1
    override fun showAlert(owner: WindowNativeImpl<*>?, title: String, message: String, type: BootstrapType, okButtonText: String, onDismissed: () -> Unit) {
        lastAlertOk = okButtonText
        onDismissed()
    }
    override fun showConfirm(owner: WindowNativeImpl<*>?, title: String, message: String, confirmText: String, cancelText: String, type: BootstrapType, onResult: (Boolean) -> Unit) {
        lastConfirmCancel = cancelText
        onResult(true)
    }
    override fun showPrompt(owner: WindowNativeImpl<*>?, title: String, message: String, defaultValue: String, placeholder: String, confirmText: String, cancelText: String, onResult: (String?) -> Unit) {
        lastPromptDefault = defaultValue
        onResult(defaultValue)
    }
    override fun showChoice(owner: WindowNativeImpl<*>?, title: String, message: String, options: List<String>, selectedIndex: Int, onResult: (Int?) -> Unit) {
        lastChoiceIdx = selectedIndex
        onResult(selectedIndex)
    }
    override fun showColorChooser(owner: WindowNativeImpl<*>?, title: String, initialColor: RgbaColor, onResult: (RgbaColor?) -> Unit) {
        onResult(initialColor)
    }
    override fun dispose() {}
}

private open class W10MinFactory(
    override val backendTarget: BackendTarget = BackendTarget.Swing
) : NativeFactory {
    private fun unused(): Nothing = throw UnsupportedOperationException("unused")
    override fun createApplication(): ApplicationNativeImpl<*> = W10MinAppNative()
    override fun createWindow(): WindowNativeImpl<*> = W10MinWindowNative()
    override fun createMenuBar(): MenuBarNativeImpl<*> = unused()
    override fun createMenu(): MenuNativeImpl<*> = unused()
    override fun createMenuItem(checkable: Boolean, radio: Boolean): MenuItemNativeImpl<*> = unused()
    override fun createContextMenu(): ContextMenuNativeImpl<*> = unused()
    override fun createDockWorkspace(): DockWorkspaceNativeImpl<*> = unused()
    override fun createDockArea(): DockAreaNativeImpl<*> = unused()
    override fun createDockGroup(): DockGroupNativeImpl<*> = unused()
    override fun createDockPanel(): DockPanelNativeImpl<*> = unused()
    override fun createDockWindow(): DockWindowNativeImpl<*> = W10MinDockWindowNative()
    override fun createToolPalette(): ToolPaletteNativeImpl<*> = unused()
    override fun createContainer(classPrefix: String): ContainerNativeImpl<*> = W10MinContainerNative(classPrefix)
    override fun createStyledContainer(classPrefix: String, tagName: String): StyledContainerNativeImpl<*> = unused()
    override fun createBookContainer(): BookContainerNativeImpl<*> = unused()
    override fun createScrollView(): ScrollViewNativeImpl<*> = object : W10MinContainerNative("scroll"), ScrollViewNativeImpl<Any> {
        override fun scrollTo(x: Int, y: Int) {}
        override fun scrollToBottom() {}
    }
    override fun createDivider(): DividerNativeImpl<*> = unused()
    override fun createText(tagName: String, classPrefix: String): TextNativeImpl<*> = object : W10MinNative(classPrefix), TextNativeImpl<Any> {
        private var t = ""
        override fun setText(text: String) { t = text }
        override fun getText(): String = t
        override fun setMaxLines(maxLines: Int?) {}
        override fun getMaxLines(): Int? = null
    }
    override fun createMarkdownView(): MarkdownViewNativeImpl<*> = unused()
    override fun createImage(): ImageNativeImpl<*> = W10MinImageNative()
    override fun createTable(): TableNativeImpl<*> = unused()
    override fun createButton(classPrefix: String): ButtonNativeImpl<*> = object : W10MinNative(classPrefix), ButtonNativeImpl<Any> {
        private var t = ""
        override fun setText(text: String) { t = text }
        override fun getText(): String = t
        override fun setIcon(icon: String?) {}
        override fun getIcon(): String? = null
    }
    override fun createStyledButton(classPrefix: String): StyledButtonNativeImpl<*> = W10MinStyledBtnNative()
    override fun createDropdown(): DropdownNativeImpl<*> = unused()
    override fun createTextInput(multiline: Boolean): TextInputNativeImpl<*> = object : W10MinNative("input"), TextInputNativeImpl<Any> {
        private var v = ""
        private var p = ""
        private var l: String? = null
        override fun setValue(value: String) { v = value }
        override fun getValue(): String = v
        override fun setPlaceholder(placeholder: String) { p = placeholder }
        override fun getPlaceholder(): String = p
        override fun setLabel(label: String?) { l = label }
        override fun getLabel(): String? = l
        override fun setReadOnly(readOnly: Boolean) {}
        override fun setPasswordMode(password: Boolean) {}
        override fun setMultiline(multiline: Boolean) {}
        override fun setOnValueChanged(listener: ((String) -> Unit)?) {}
        override fun setOnSubmit(listener: ((String) -> Unit)?) {}
    }
    override fun createStyledTextInput(multiline: Boolean, classPrefix: String): StyledTextInputNativeImpl<*> = W10MinStyledTextNative()
    override fun createSelect(editable: Boolean): SelectNativeImpl<*> = unused()
    override fun createCheckbox(switchStyle: Boolean, radioStyle: Boolean): CheckboxNativeImpl<*> = object : W10MinNative("chk"), CheckboxNativeImpl<Any> {
        private var l = ""
        private var c = false
        override fun setLabel(label: String) { l = label }
        override fun getLabel(): String = l
        override fun setChecked(checked: Boolean) { c = checked }
        override fun isChecked(): Boolean = c
        override fun setOnCheckedChanged(listener: ((Boolean) -> Unit)?) {}
    }
    override fun createRangeSlider(): RangeSliderNativeImpl<*> = unused()
    override fun createTab(closable: Boolean): TabNativeImpl<*> = W10MinTabNative()
    override fun createTabContainer(): TabContainerNativeImpl<*> = W10MinTabContainerNative()
    override fun createNavbar(): NavbarNativeImpl<*> = W10MinNavbarNative()
    override fun createBottomNavigationBar(): BottomNavigationBarNativeImpl<*> = unused()
    override fun createProgressBar(): ProgressBarNativeImpl<*> = unused()
    override fun createSpinner(): SpinnerNativeImpl<*> = unused()
    override fun createPopover(): PopoverNativeImpl<*> = unused()
    override fun createDialogWindow(): DialogWindowNativeImpl<*> = unused()
    override fun createFileBrowserDialog(): FileBrowserDialogNativeImpl = unused()
    override fun createStandardDialogs(): StandardDialogsNativeImpl = W10MinStandardDialogs()
    override fun createLazyList(): LazyListNativeImpl<*> = W10MinLazyListNative()
    override fun createLazyGrid(): LazyGridNativeImpl<*> = W10MinLazyGridNative()
    override fun createTreeView(): TreeViewNativeImpl<*> = unused()
    override fun createPermissionManager(): PermissionManagerNativeImpl = unused()
    override fun createSystemTray(): SystemTrayNativeImpl = unused()
    override fun createNetworkMonitor(): NetworkMonitorNativeImpl = unused()
}

private class W10MonitorFactory : W10MinFactory(BackendTarget.Windows) {
    override fun getPrimaryMonitorBounds(): Rect = Rect(0, 0, 1024, 768)
}

private class W10SampleFrag : Fragment() {
    var createdArgs: FragmentBundle? = null
    override fun onCreate(savedState: FragmentBundle?) {
        super.onCreate(savedState)
        createdArgs = savedState
    }
}

private class W10MinApplication(override val mainWindow: Window) : IApplication {
    override var isDisposed: Boolean = false
    private var content: Container? = null
    private var menuBar: MenuBar? = null
    private var titleBar: TitleBar? = null
    private var themeMode: ThemeMode = ThemeMode.AUTO
    private var themeColor: String? = null
    private var prefStore: PreferenceStore? = null
    override var persistMainWindowState: Boolean = true
    override var defaultMainWindowFullscreen: Boolean = false
    var ranWithFactory: NativeFactory? = null
    var lastExitCode: Int = -1
    override fun dispose() { isDisposed = true }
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
    override fun getPreferenceStore(): PreferenceStore = prefStore ?: PreferenceStore("w10-min-app").also { prefStore = it }
    override fun run(factory: NativeFactory) { ranWithFactory = factory }
    override fun exit(exitCode: Int) { lastExitCode = exitCode }
}

private class W10MinWindow(
    override val windowId: String = "w10-win",
    override val titleCapabilities: TitleCapabilities = TitleCapabilities()
) : IWindow {
    override var isDisposed: Boolean = false
    override val ownerWindow: IWindow? = null
    override val childWindows: List<IWindow> = emptyList()
    private var title: String = "W10MinWindow"
    private var icon: String? = null
    private var titleBar: TitleBar? = null
    private var size: Size = Size(800, 600)
    override var windowBounds: Rect = Rect(0, 0, 800, 600)
    private var state: WindowState = WindowState.NORMAL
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
    private var fs: Boolean = false
    private var content: Container? = null
    private var fc: FragmentContainer? = null
    var lastFactory: NativeFactory? = null
    override fun dispose() { isDisposed = true }
    override fun getTitle(): String = title
    override fun setTitle(title: String) { this.title = title }
    override fun getWindowIcon(): String? = icon
    override fun setWindowIcon(iconPathOrSvg: String?) { icon = iconPathOrSvg }
    override fun getTitleBar(): TitleBar? = titleBar
    override fun setTitleBar(titleBar: TitleBar?) { this.titleBar = titleBar }
    override fun getWindowSize(): Size = size
    override fun setWindowSize(size: Size) { this.size = size }
    override fun getWindowState(): WindowState = state
    override fun setWindowState(state: WindowState) { this.state = state }
    override fun isFullscreen(): Boolean = fs
    override fun setFullscreen(fullscreen: Boolean, cutoutMode: DisplayCutoutMode) { fs = fullscreen }
    override fun show(factory: NativeFactory?) { lastFactory = factory }
    override fun hide() {}
    override fun close() {}
    override fun minimize() {}
    override fun maximize() {}
    override fun restore() {}
    override fun focus() {}
    override fun bringToFront() {}
    override fun setContent(container: Container) { content = container }
    override fun getContent(): Container? = content
    override val fragmentContainer: FragmentContainer? get() = fc
    override fun getOrCreateFragmentContainer(): FragmentContainer = fc ?: FragmentContainer().also { fc = it }
    override fun setOnWindowResize(listener: ((WindowConfiguration) -> Unit)?) {}
    override fun setOnWindowFocusChanged(listener: ((Boolean) -> Unit)?) {}
    override fun setOnWindowCloseRequested(listener: (() -> Boolean)?) {}
}

private class W10MinFragment(
    override val hostingWindow: IWindow? = null,
    override val application: IApplication? = null
) : IFragment {
    override var isDisposed: Boolean = false
    override val state: FragmentState = FragmentState.RESUMED
    override val fragmentHost: FragmentHost? = null
    override val attachedWindow: Window? = hostingWindow as? Window
    override var arguments: FragmentBundle? = null
    private var nav: Navbar? = null
    private var bottom: BottomNavigationBar? = null
    private var menu: MenuBar? = null
    private var titleBar: TitleBar? = null
    var fs = false
    var cutout = DisplayCutoutMode.DEFAULT
    override var softInputMode: SoftInputMode = SoftInputMode.UNSPECIFIED
    override var loading: Int = 0
    override val isLoading: Boolean get() = loading > 0
    override var onLoadingStateChanged: ((Boolean, Int) -> Unit)? = null
    override val activeTimerCount: Int = 0
    var flushedMaxDelay = -1
    var lastAlertMsg = ""
    override fun dispose() { isDisposed = true }
    override fun setNavBar(navBar: Navbar?) { nav = navBar }
    override fun getNavBar(): Navbar? = nav
    override fun setBottomNavigationBar(bottomNav: BottomNavigationBar?) { bottom = bottomNav }
    override fun getBottomNavigationBar(): BottomNavigationBar? = bottom
    override fun setMenuBar(menuBar: MenuBar?) { menu = menuBar }
    override fun getMenuBar(): MenuBar? = menu
    override fun setTitleBar(titleBar: TitleBar?) { this.titleBar = titleBar }
    override fun getTitleBar(): TitleBar? = titleBar
    override fun setFullscreen(fullscreen: Boolean, cutoutMode: DisplayCutoutMode) { fs = fullscreen; cutout = cutoutMode }
    override fun isFullscreen(): Boolean = fs
    override fun getDisplayCutoutMode(): DisplayCutoutMode = cutout
    override fun beginLoading() { loading++ }
    override fun endLoading() { if (loading > 0) loading-- }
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
    override fun getPreferenceStore(): PreferenceStore = PreferenceStore("w10-min-frag")
    override fun setImmediate(block: () -> Unit): Int = 1
    override fun setTimeout(delayMs: Int, block: () -> Unit): Int = 2
    override fun setInterval(intervalMs: Int, block: () -> Unit): Int = 3
    override fun clearTimeout(id: Int) {}
    override fun clearInterval(id: Int) {}
    override fun clearAllTimers() {}
    override fun triggerTimer(id: Int): Boolean = false
    override fun flushTimeouts(maxDelayMs: Int): Int { flushedMaxDelay = maxDelayMs; return 0 }
    override fun alert(message: String, title: String, onDismiss: () -> Unit) { lastAlertMsg = message; onDismiss() }
    override fun confirm(message: String, title: String, onResult: (Boolean) -> Unit) { onResult(true) }
    override fun prompt(message: String, defaultValue: String, title: String, onResult: (String?) -> Unit) { onResult(defaultValue) }
    override fun promptInt(message: String, defaultValue: Int, min: Int, max: Int, title: String, onResult: (Int?) -> Unit) { onResult(defaultValue) }
}

private class W10MinLayoutFactory : LayoutFactory

private class W10MinFragmentHost(override val backStackDepth: Int = 1) : FragmentHost {
    override var currentFragment: Fragment? = null
    override fun setFragment(fragment: Fragment) { currentFragment = fragment }
    override fun pushFragment(fragment: Fragment) { currentFragment = fragment }
    override fun popFragment(): Boolean = false
    override fun replaceFragment(fragment: Fragment) { currentFragment = fragment }
}

private class W10MinHistoryBridge : FragmentHistoryBridge

private class W10MinPrecompiledSheet(
    override val name: String = "w10",
    override val styleSheet: CssStyleSheet = CssStyleSheet.parse(".box { color: #112233; }"),
    override val rawCss: String = ".box { color: #112233; }"
) : PrecompiledStyleSheet

private class W10MinSelectorNode(
    override val selectorTagName: String = "input",
    override val selectorId: String? = "email",
    override val selectorClasses: Set<String> = setOf("field", "primary"),
    override val selectorAttributes: Map<String, String> = mapOf("Data-Role" to "editor", "type" to "text"),
    override val selectorParent: CssSelectorNode? = null,
    override val selectorChildren: List<CssSelectorNode> = emptyList(),
    override val selectorIsEnabled: Boolean = false,
    override val selectorIsChecked: Boolean = true
) : CssSelectorNode

private class W10MinClipboard : ClipboardService {
    private var text: String? = "hello"
    override fun getText(): String? = text
    override fun setText(text: String) { this.text = text }
}

private class W10MinUserDirNative(
    override val usesFileSystemBasePath: Boolean,
    override val directoryPath: String = "build/tmp/w10_user_dir_test"
) : UserDirectoryNativeImpl {
    override val appName: String = "W10App"
    override val subdirectory: String = "sub"
    override val fileSeparator: Char = '/'
    override var isDisposed: Boolean = false
    private val files = linkedMapOf<String, ByteArray>()
    var dirExists = false
    override fun dispose() { isDisposed = true }
    override fun ensureDirectoryExists(): Boolean { dirExists = true; return true }
    override fun resolveFilePath(fileName: String): String = "$directoryPath/$fileName"
    override fun writeBytes(fileName: String, bytes: ByteArray): Boolean { files[fileName] = bytes; return true }
    override fun readBytes(fileName: String): ByteArray? = files[fileName]
    override fun exists(fileName: String): Boolean = fileName in files
    override fun fileSize(fileName: String): Long = files[fileName]?.size?.toLong() ?: 0L
    override fun delete(fileName: String): Boolean = files.remove(fileName) != null
    override fun listFiles(): List<String> = files.keys.toList()
    override fun clearAll(): Int { val c = files.size; files.clear(); return c }
    override fun totalByteSize(): Long = files.values.sumOf { it.size.toLong() }
}

private class W10MinResourceResolver : ResourceResolverNativeImpl {
    override var isDisposed: Boolean = false
    override fun dispose() { isDisposed = true }
    override fun resolveUrl(resId: ResourceID): String = "res://${resId.name}"
    override fun resolveBytes(resId: ResourceID): ByteArray? = byteArrayOf(1, 2, 3)
    override fun resolveString(resId: ResourceID): String? = resId.name
    override fun resolveColor(resId: ResourceID): RgbaColor? = null
    override fun resolveDimenPx(resId: ResourceID): Float? = null
}

private class W10MinUiTimer : UiTimerNativeImpl {
    override var isDisposed: Boolean = false
    var clearedId = -1
    override fun dispose() { isDisposed = true }
    override fun setTimeout(delayMs: Int, callback: () -> Unit): Int = 10
    override fun setInterval(intervalMs: Int, callback: () -> Unit): Int = 20
    override fun clearTimer(timerId: Int) { clearedId = timerId }
    override fun clearAllTimers() {}
}

private class W10MinAnimation : AnimationNativeImpl {
    override var isDisposed: Boolean = false
    override fun dispose() { isDisposed = true }
    override fun startAnimation(spec: AnimationSpec, target: NativeImpl<*>?, onUpdate: (Float) -> Unit, onComplete: ((Boolean) -> Unit)?): AnimationHandle {
        return object : AnimationHandle {
            override val id: Int = 1
            override val isRunning: Boolean = false
            override fun cancel() {}
        }
    }
    override fun requestAnimationFrame(callback: (Double) -> Unit): Int = 1
    override fun cancelAnimationFrame(handle: Int) {}
    override fun watchVBlank(listener: (Double, Double, Long) -> Unit): Int = 1
    override fun unwatchVBlank(watcherId: Int) {}
    override fun cancelAllAnimations() {}
}

private class W10MinExtHook : ApplicationLifecycleExtensionHook

@JestSuite
val wave10DefaultImplsCoverageSuite: JestSuiteNode = jestSuite("Wave10DefaultImplsCoverageTest") {

    test("NativeFactory DefaultImpls exercises all default properties, factories, and error throws") {
        val minFactory: NativeFactory = W10MinFactory(BackendTarget.Swing)
        expect(minFactory.backendName).toEqual(BackendTarget.Swing.displayName)
        expect(minFactory.defaultTitleCapabilities).toEqual(TitleCapabilities())
        expect(minFactory.usesBrowserManagedImageLoading).toBe(false)
        expect(minFactory.supportsNativeHtmlLabelFor).toBe(false)
        expect(minFactory.supportsMultipleWindows).toBe(true)
        expect(minFactory.supportsDialogWindows).toBe(true)
        expect(minFactory.supportsToolModalWindows).toBe(true)
        expect(minFactory.supportsServices).toBe(false)
        expect(minFactory.supportsSystemMenuBar).toBe(false)
        expect(minFactory.supportsSystemApplicationMenu).toBe(false)
        expect(minFactory.supportsSystemTray).toBe(true)
        expect(minFactory.supportsScreenWakeLock).toBe(false)
        expect(minFactory.supportsClipboardService).toBe(false)
        expect(minFactory.supportsDirectorySelection).toBe(true)
        expect(minFactory.supportsDirectFileSystemAccess).toBe(true)
        expect(minFactory.providesNativeNavigationChrome).toBe(false)
        expect(minFactory.supportsWindowStatePersistence).toBe(false)
        expect(minFactory.getPrimaryMonitorBounds()).toBeNull()
        expect(minFactory.isWindowRectOnScreen(Rect(10, 10, 200, 200))).toBe(true)
        expect(minFactory.isStyleSheetEngineEnabled).toBe(true)
        expect(minFactory.defaultAntialiasing).toBe(true)
        expect(minFactory.layoutFactory === com.nexustools.genericui.component.layout.DefaultLayoutFactory).toBe(true)
        expect(minFactory.displayDensityScale).toBe(1f)
        expect(minFactory.isSplashScreenSupported).toBe(false)
        minFactory.setSplashScreenStatus("loading")
        minFactory.setSplashScreenProgress(50)
        minFactory.setSplashScreenError("err")
        minFactory.finishSplashScreen()
        expect(minFactory.unwrapHostFactory() === minFactory).toBe(true)
        expect(minFactory.ignoresAestheticStylesOnStandardComponents).toBe(true)

        expect(minFactory.createContainer().componentClassPrefix).toEqual("container")
        expect(minFactory.createContainer("card", "div").componentClassPrefix).toEqual("card")
        expect(minFactory.createScrollView("section").componentClassPrefix).toEqual("scroll")
        expect(minFactory.createText().componentClassPrefix).toEqual("")
        expect(minFactory.createButton().componentClassPrefix).toEqual("btn")
        expect(minFactory.createStyledButton().componentClassPrefix).toEqual("styled-btn")
        expect(minFactory.createTextInput().componentClassPrefix).toEqual("input")
        expect(minFactory.createStyledTextInput().componentClassPrefix).toEqual("styled-txt")
        expect(minFactory.createStyledTextInput(true).componentClassPrefix).toEqual("styled-txt")
        expect(minFactory.createCheckbox().componentClassPrefix).toEqual("chk")
        expect(minFactory.createTab().componentClassPrefix).toEqual("tab")
        expect(minFactory.createUiThreadDispatcher()).toBeNotNull()
        expect(minFactory.createUiTimerScheduler().isDisposed).toBe(false)
        expect(minFactory.createAnimationScheduler().isDisposed).toBe(false)
        expect(minFactory.createPreferenceStore().appName).toEqual(GenericUI.applicationName)
        expect(minFactory.createConfigDirectory().appName).toEqual(GenericUI.applicationName)
        expect(minFactory.createCacheDirectory().appName).toEqual(GenericUI.applicationName)
        val db = minFactory.createDatabase()
        expect(db.isDisposed).toBe(false)
        db.dispose()
        expect(minFactory.createResourceResolver().isDisposed).toBe(false)
        minFactory.configureKNodeRuntime()
        expect(minFactory.createExtensionNativeImpl(Container())).toBeNull()

        var threwStyledComp = false
        try { minFactory.createStyledComponent() } catch (_: UnsupportedBackendCapabilityException) { threwStyledComp = true }
        expect(threwStyledComp).toBe(true)

        var threwWake = false
        try { minFactory.createScreenWakeLock() } catch (_: UnsupportedBackendCapabilityException) { threwWake = true }
        expect(threwWake).toBe(true)

        var threwClip = false
        try { minFactory.createClipboardService() } catch (_: UnsupportedBackendCapabilityException) { threwClip = true }
        expect(threwClip).toBe(true)

        val monFactory: NativeFactory = W10MonitorFactory()
        expect(monFactory.isWindowRectOnScreen(Rect(0, 0, 500, 400))).toBe(true)
        expect(monFactory.isWindowRectOnScreen(Rect(5000, 5000, 200, 200))).toBe(false)
    }

    test("IApplication DefaultImpls covers capabilities, stylesheets, splash, and fragment launches") {
        val prevFactory = GenericUI.activeFactory
        try {
            val minFactory = W10MinFactory(BackendTarget.Swing)
            GenericUI.activeFactory = null
            val app: IApplication = W10MinApplication(Window("IAppWin"))
            expect(app.backendName).toEqual("")
            val expectedDefaultTarget = com.nexustools.genericui.style.css.resolveHostDefaultBackendTarget()
            expect(app.backendTarget).toEqual(expectedDefaultTarget)
            expect(app.systemOsName).toEqual(expectedDefaultTarget.osFamilyName)
            expect(app.supportsToolModalWindows).toBe(true)
            expect(app.supportsServices).toBe(false)
            expect(app.supportsSystemMenuBar).toBe(false)
            expect(app.supportsSystemApplicationMenu).toBe(false)
            expect(app.supportsSystemTray).toBe(true)
            expect(app.supportsDirectorySelection).toBe(true)
            expect(app.supportsDirectFileSystemAccess).toBe(true)
            expect(app.isSplashScreenSupported).toBe(false)

            var threwMulti = false
            try { app.supportsMultipleWindows } catch (_: NativeUninitializedException) { threwMulti = true }
            expect(threwMulti).toBe(true)
            var threwDlg = false
            try { app.supportsDialogWindows } catch (_: NativeUninitializedException) { threwDlg = true }
            expect(threwDlg).toBe(true)
            var threwCanOpen = false
            try { app.canOpenAdditionalWindow<W10SampleFrag>() } catch (_: NativeUninitializedException) { threwCanOpen = true }
            expect(threwCanOpen).toBe(true)

            GenericUI.activeFactory = minFactory
            FragmentRegistry.registerNoArg(W10SampleFrag::class) { W10SampleFrag() }

            expect(app.mainIWindow === app.mainWindow).toBe(true)
            expect(app.backendName).toEqual(BackendTarget.Swing.displayName)
            expect(app.backendTarget).toEqual(BackendTarget.Swing)
            expect(app.systemOsName).toEqual(BackendTarget.Swing.osFamilyName)
            expect(app.isSystem).toBe(true)
            expect(app.isDesktop).toBe(true)
            expect(app.isTerminal).toBe(false)
            expect(app.isDesktopOrTerminal).toBe(true)
            expect(app.isNativeDesktop).toBe(false)
            expect(app.isLinux).toBe(false)
            expect(app.isMobile).toBe(false)
            expect(app.isApple).toBe(false)
            expect(app.isUnix).toBe(false)
            expect(app.isPosix).toBe(false)
            expect(app.isNative).toBe(false)
            expect(app.isJvm).toBe(true)
            expect(app.isTouchPrimary).toBe(false)
            expect(app.isBrowser).toBe(false)

            expect(app.titleCapabilities).toEqual(app.mainIWindow.titleCapabilities)
            expect(app.supportsMultipleWindows).toBe(true)
            expect(app.supportsDialogWindows).toBe(true)
            expect(app.canOpenAdditionalWindow<W10SampleFrag>()).toBe(false)
            expect(app.supportsCustomTitleBar).toBe(app.titleCapabilities.supportsCustomTitleBar)
            expect(app.supportsEmbeddedMenuBarInTitleBar).toBe(app.titleCapabilities.supportsEmbeddedMenuBar)
            expect(app.supportsNavbarMenuBar).toBe(app.titleCapabilities.supportsNavbarMenuBar)
            expect(app.supportsNativeFileDialogs).toBe(true)
            expect(app.supportsFullscreen).toBe(true)
            expect(app.supportsSystemThemeDetection).toBe(true)
            expect(app.supportsThemeAccentColor).toBe(true)
            expect(app.supportsHardwareGpuAcceleration).toBe(true)
            expect(app.isOffline).toBe(false)
            expect(app.isOnline).toBe(true)
            val offCb: (Boolean) -> Unit = {}
            app.addOfflineListener(offCb)
            app.removeOfflineListener(offCb)
            app.setOnOfflineChanged(offCb)

            app.setThemeMode(ThemeMode.DARK)
            expect(app.getResolvedTheme()).toEqual(ThemeMode.DARK)
            val themeCb: (ThemeMode) -> Unit = {}
            app.addThemeChangeListener(themeCb)
            app.removeThemeChangeListener(themeCb)
            app.setThemeConfig(ThemeConfig.DEFAULT)
            expect(app.getThemeConfig()).toEqual(GenericUI.defaultThemeConfig)

            val resId = ResourceID(0x7F040001, ResourceType.STYLE, "w10_css", "styles/w10.css")
            val sheet = W10MinPrecompiledSheet()
            app.addStyleSheet("styles/w10.css")
            app.addStyleSheet(resId)
            app.addStyleSheet(sheet)
            expect(app.removeStyleSheet("styles/w10.css")).toBe(false)
            expect(app.removeStyleSheet(resId)).toBe(false)
            expect(app.removeStyleSheet(sheet)).toBe(false)
            expect(app.hasStyleSheet("styles/w10.css")).toBe(false)
            expect(app.hasStyleSheet(resId)).toBe(false)
            expect(app.hasStyleSheet(sheet)).toBe(false)
            expect(app.getStyleSheets()).toEqual(emptyList<PrecompiledStyleSheet>())
            expect(app.getStyleSheetPaths()).toEqual(emptyList<String>())

            app.setSplashScreenStatus("Ready")
            app.setSplashScreenProgress(75)
            app.setSplashScreenError("Oops")
            app.finishSplashScreen()

            val f1 = app.startFragment<W10SampleFrag>()
            expect(f1.createdArgs).toBeNull()
            val f2 = app.startFragment<W10SampleFrag>("k" to "v", "n" to 42)
            expect(f2.createdArgs?.getString("k")).toEqual("v")
            val f3 = W10SampleFrag()
            expect(app.startFragment(f3) === f3).toBe(true)

            app.run()
            expect((app as W10MinApplication).ranWithFactory === minFactory).toBe(true)
            app.exit()
            expect(app.lastExitCode).toBe(0)
        } finally {
            FragmentRegistry.unregister(W10SampleFrag::class)
            GenericUI.activeFactory = prevFactory
        }
    }

    test("IWindow and IFragment DefaultImpls cover chrome, aspect ratio, dialogs, and navigation") {
        val prevFactory = GenericUI.activeFactory
        try {
            val minFactory = W10MinFactory()
            GenericUI.activeFactory = null

            val winNoFactory: IWindow = W10MinWindow(
                windowId = "no-fac",
                titleCapabilities = TitleCapabilities(isTitleBarRequired = true, supportsCustomTitleBar = false, supportsCustomComponents = false)
            )
            var threwWinMulti = false
            try { winNoFactory.supportsMultipleWindows } catch (_: NativeUninitializedException) { threwWinMulti = true }
            expect(threwWinMulti).toBe(true)
            var threwWinDlg = false
            try { winNoFactory.supportsDialogWindows } catch (_: NativeUninitializedException) { threwWinDlg = true }
            expect(threwWinDlg).toBe(true)
            var threwWinCanOpen = false
            try { winNoFactory.canOpenAdditionalWindow<W10SampleFrag>() } catch (_: NativeUninitializedException) { threwWinCanOpen = true }
            expect(threwWinCanOpen).toBe(true)

            expect(winNoFactory.canApplyChromePreference(WindowChromePreference.CUSTOM_OVERLAY_CHROME)).toBe(false)
            expect(winNoFactory.applyChromePreference(WindowChromePreference.CUSTOM_OVERLAY_CHROME)).toBe(false)

            GenericUI.activeFactory = minFactory
            FragmentRegistry.registerNoArg(W10SampleFrag::class) { W10SampleFrag() }

            val win: IWindow = W10MinWindow(
                titleCapabilities = TitleCapabilities(isTitleBarRequired = false, supportsCustomTitleBar = true, supportsCustomComponents = true)
            )
            win.setWindowIcon(ResourceID(0x7F050002, ResourceType.DRAWABLE, "w10_ico", "gui/drawable/w10.png"))
            expect(win.getWindowIcon()).toEqual("gui/drawable/w10.png")
            expect(win.getMinWindowSize()).toBeNull()
            win.setMinWindowSize(Size(100, 100))
            expect(win.getAspectRatio()).toBeNull()
            win.setAspectRatio(1.5)
            win.setAspectRatio(16, 9)
            var threwRatio = false
            try { win.setAspectRatio(0, 9) } catch (_: IllegalArgumentException) { threwRatio = true }
            expect(threwRatio).toBe(true)
            win.setAlwaysOnTop(true)
            expect(win.isUndecorated).toBe(false)
            win.setUndecorated(true)
            win.startSystemMove()
            expect(win.canApplyChromePreference(WindowChromePreference.SYSTEM_DEFAULT)).toBe(true)
            expect(win.applyChromePreference(WindowChromePreference.SYSTEM_DEFAULT)).toBe(true)
            expect(win.canApplyChromePreference(WindowChromePreference.CUSTOM_OVERLAY_CHROME)).toBe(true)
            expect(win.applyChromePreference(WindowChromePreference.CUSTOM_OVERLAY_CHROME)).toBe(true)
            expect(win.canApplyChromePreference(WindowChromePreference.BORDERLESS)).toBe(true)
            expect(win.applyChromePreference(WindowChromePreference.BORDERLESS)).toBe(true)

            win.setFullscreen(true)
            expect(win.isFullscreen()).toBe(true)
            win.show()
            expect((win as W10MinWindow).lastFactory).toBeNull()
            expect(win.popFragmentBackStack()).toBe(false)
            expect(win.activeFragment).toBeNull()

            expect(win.supportsMultipleWindows).toBe(true)
            expect(win.supportsDialogWindows).toBe(true)
            expect(win.canOpenAdditionalWindow<W10SampleFrag>()).toBe(false)
            val wf1 = win.startFragment<W10SampleFrag>()
            expect(win.activeFragment === wf1).toBe(true)
            val wf2 = win.startFragment<W10SampleFrag>("a" to 1, "b" to "two")
            expect(wf2.createdArgs?.getInt("a")).toBe(1)
            val wf3 = W10SampleFrag()
            expect(win.startFragment(wf3) === wf3).toBe(true)
            expect(win.popFragmentBackStack()).toBe(true)
            win.setOnWindowStateChanged(null)
            val fCb: (Boolean) -> Unit = {}
            win.addOnWindowFocusChanged(fCb)
            win.removeOnWindowFocusChanged(fCb)
            val tCb: (String) -> Unit = {}
            win.addOnWindowTitleChanged(tCb)
            win.removeOnWindowTitleChanged(tCb)

            // IFragment DefaultImpls: unattached, application-attached, and window-attached
            GenericUI.activeFactory = null
            val unattachedFrag: IFragment = W10MinFragment()
            var threwFragMulti = false
            try { unattachedFrag.supportsMultipleWindows } catch (_: NativeUninitializedException) { threwFragMulti = true }
            expect(threwFragMulti).toBe(true)
            var threwFragDlg = false
            try { unattachedFrag.supportsDialogWindows } catch (_: NativeUninitializedException) { threwFragDlg = true }
            expect(threwFragDlg).toBe(true)
            var threwFragOpen = false
            try { unattachedFrag.canOpenAdditionalWindow<W10SampleFrag>() } catch (_: NativeUninitializedException) { threwFragOpen = true }
            expect(threwFragOpen).toBe(true)

            GenericUI.activeFactory = minFactory
            expect(unattachedFrag.application).toBeNull()
            expect(unattachedFrag.launchArgs).toBeNull()
            expect(unattachedFrag.titleCapabilities).toEqual(TitleCapabilities())
            expect(unattachedFrag.windowChromePreference).toEqual(WindowChromePreference.SYSTEM_DEFAULT)
            expect(unattachedFrag.supportsEmbeddedClientTitleBar).toBe(false)
            expect(unattachedFrag.supportsMultipleWindows).toBe(true)
            expect(unattachedFrag.supportsDialogWindows).toBe(true)
            expect(unattachedFrag.canOpenAdditionalWindow<W10SampleFrag>()).toBe(false)
            expect(unattachedFrag.isWindowVisible).toBe(false)
            unattachedFrag.hideWindow()
            unattachedFrag.showWindow()

            val minApp = W10MinApplication(Window("AppFragWin"))
            val appFrag: IFragment = W10MinFragment(hostingWindow = null, application = minApp)
            expect(appFrag.supportsMultipleWindows).toBe(true)
            expect(appFrag.supportsDialogWindows).toBe(true)
            expect(appFrag.canOpenAdditionalWindow<W10SampleFrag>()).toBe(false)

            val winFrag: IFragment = W10MinFragment(
                hostingWindow = W10MinWindow(
                    titleCapabilities = TitleCapabilities(isTitleBarRequired = true, supportsCustomTitleBar = true, supportsCustomComponents = true)
                )
            )
            expect(winFrag.supportsEmbeddedClientTitleBar).toBe(true)
            expect(winFrag.supportsMultipleWindows).toBe(true)
            expect(winFrag.supportsDialogWindows).toBe(true)
            expect(winFrag.canOpenAdditionalWindow<W10SampleFrag>()).toBe(false)
            expect(winFrag.isWindowVisible).toBe(true)
            winFrag.hideWindow()
            winFrag.showWindow()
            winFrag.setFullscreen(true)
            expect(winFrag.isFullscreen()).toBe(true)
            winFrag.onResize(800, 600)
            expect(winFrag.presentationMode).toEqual(WindowPresentationMode.NORMAL)
            winFrag.presentationMode = WindowPresentationMode.FULLSCREEN
            winFrag.onPresentationModeChanged(WindowPresentationMode.NORMAL)
            winFrag.requestChromeSync()
            winFrag.onBeginEnterTransition(100)
            winFrag.onActivateEnterTransition(100)
            winFrag.onBeginExitTransition(100)
            winFrag.onFinishExitTransition()
            winFrag.flushTimeouts()
            expect((winFrag as W10MinFragment).flushedMaxDelay).toBe(Int.MAX_VALUE)
            winFrag.alert("Alert message")
            expect(winFrag.lastAlertMsg).toEqual("Alert message")
            var confirmed = false
            winFrag.confirm("Proceed?") { confirmed = it }
            expect(confirmed).toBe(true)
            var prompted: String? = null
            winFrag.prompt("Name?") { prompted = it }
            expect(prompted).toEqual("")
            var promptedNum: Int? = null
            winFrag.promptInt("Qty?") { promptedNum = it }
            expect(promptedNum).toBe(1)

            val ff1 = winFrag.startFragment<W10SampleFrag>()
            expect(ff1.createdArgs).toBeNull()
            val ff2 = winFrag.startFragment<W10SampleFrag>("x" to "y")
            expect(ff2.createdArgs?.getString("x")).toEqual("y")
            val ff3 = W10SampleFrag()
            expect(winFrag.startFragment(ff3) === ff3).toBe(true)
            expect(winFrag.finishFragment()).toBe(false)
        } finally {
            FragmentRegistry.unregister(W10SampleFrag::class)
            GenericUI.activeFactory = prevFactory
        }
    }

    test("NativeImpl, WindowNativeImpl, LayoutFactory, and component NativeImpl DefaultImpls") {
        val nav: NativeImpl<Any> = W10MinNative("btn")
        nav.setClass("  alpha  beta alpha ")
        expect(nav.getClasses()).toEqual(setOf("alpha", "beta"))
        nav.setAttribute("role", "button")
        nav.applyComponentStyle(com.nexustools.genericui.style.css.ComponentStyle())
        nav.applyComponentBootstrap(com.nexustools.genericui.style.bootstrap.ComponentBootstrap())
        nav.beginBatchAttach()
        nav.endBatchAttach()
        nav.setHoveredState(true)
        expect(nav.isHoveredState()).toBe(false)
        nav.setFocusedState(true)
        expect(nav.isFocusedState()).toBe(false)
        nav.setFocusable(false)
        expect(nav.isFocusable()).toBe(true)
        nav.setActivePressedState(true)
        expect(nav.isActivePressedState()).toBe(false)
        expect(nav.supportsNativeTransitions()).toBe(false)
        nav.configureNativeTransitions(emptyList())
        expect(nav.runNativeTransition("opacity", "0", "1", CssTransitionSpec(CssTransitionProperty.Property(CssProperty.OPACITY), CssLength.ms(200f)), {})).toBe(false)
        expect(nav.scheduleDelayed(16, {})).toBe(false)
        nav.setOnBeforeTargetFramePresent(null)
        nav.setOnLayoutSizeChanged(null)
        nav.setOnPointerEnter(null)
        nav.setOnPointerLeave(null)

        val cNav: AbstractContainerNativeImpl<Any> = W10MinContainerNative("cont")
        cNav.addChildNative(nav)
        cNav.syncOverflowPolicy(
            com.nexustools.genericui.enums.bootstrap.OverflowBehavior.AUTO,
            com.nexustools.genericui.enums.bootstrap.OverflowBehavior.HIDDEN
        )
        cNav.setScrollPosition(10, 20)
        expect(cNav.getScrollX()).toBe(0)
        expect(cNav.getScrollY()).toBe(0)
        expect(cNav.getScrollWidth()).toBe(0)
        expect(cNav.getScrollHeight()).toBe(0)
        cNav.setOnScroll(null)
        cNav.enableHardwareLayerCache(true)
        expect(cNav.captureOffscreenBuffer(100, 100)).toBeNull()
        cNav.presentAnimatedBuffer(ImageBuffer(2, 2, PixelFormat.RGBA_8888), ContainerAnimationFrameState())
        cNav.releaseAnimatedBuffer()

        val wNav: WindowNativeImpl<Any> = W10MinWindowNative()
        expect(wNav.supportsNavbarMenuBar).toBe(false)
        expect(wNav.supportsMobileNavbarMenuBar).toBe(false)
        wNav.setWindowIcon("icon.png")
        wNav.setWindowPosition(10, 20)
        expect(wNav.getWindowPosition()).toEqual(Point.ZERO)
        expect(wNav.hasExplicitWindowPosition()).toBe(false)
        expect(wNav.getMinWindowSize()).toBeNull()
        wNav.setMinWindowSize(Size(100, 100))
        wNav.setAlwaysOnTop(true)
        expect(wNav.isAlwaysOnTop()).toBe(false)
        wNav.setAspectRatio(1.5)
        expect(wNav.getAspectRatio()).toBeNull()
        wNav.setFullscreen(true)
        wNav.setFullscreenElement(nav)
        expect(wNav.isFullscreen()).toBe(true)
        wNav.setFullscreenElement(null)
        expect(wNav.isFullscreen()).toBe(false)
        expect(wNav.getFullscreenElement()).toBeNull()
        expect(wNav.isUndecorated()).toBe(false)
        wNav.setUndecorated(true)
        wNav.startSystemMove()
        wNav.setOnWindowStateChanged(null)
        wNav.setOnWindowMoved(null)
        wNav.configureAsToolModalWindow(null)
        wNav.bringToFront()
        expect(wNav.getTitleCapabilities()).toEqual(TitleCapabilities())

        val lf: LayoutFactory = W10MinLayoutFactory()
        expect(lf.createColumnLayout(ColumnLayout())).toBeNotNull()
        expect(lf.createAdaptiveCardLayout(AdaptiveCardLayout())).toBeNotNull()
        expect(lf.createHybridColumnLayout(HybridColumnLayout())).toBeNotNull()
        expect(lf.createHybridSplitNavigationLayout(HybridSplitNavigationLayout())).toBeNotNull()
        expect(lf.createCollapsibleBottomDockLayout(CollapsibleBottomDockLayout())).toBeNotNull()
        expect(lf.createResponsiveMasterDetailLayout(ResponsiveMasterDetailLayout())).toBeNotNull()
        expect(lf.createResponsiveBentoGridLayout(ResponsiveBentoGridLayout())).toBeNotNull()
        expect(lf.createAdaptiveNavigationScaffoldLayout(AdaptiveNavigationScaffoldLayout())).toBeNotNull()
        expect(lf.createSplitPaneLayout(SplitPaneLayout())).toBeNotNull()
        expect(lf.createCollapsiblePanelLayout(CollapsiblePanelLayout())).toBeNotNull()
        expect(lf.createAspectRatioLayout(AspectRatioLayout())).toBeNotNull()
        expect(lf.createLayeredLayout(LayeredLayout())).toBeNotNull()

        val imgNav: ImageNativeImpl<Any> = W10MinImageNative()
        imgNav.setImageBuffer(null)
        imgNav.setPlaceholderUrl(null)
        expect(imgNav.getPlaceholderUrl()).toBeNull()
        imgNav.setAntialiasing(true)
        expect(imgNav.isAntialiasing()).toBe(true)
        expect(imgNav.isLoading()).toBe(false)
        imgNav.setTintColor(null)
        expect(imgNav.getTintColor()).toBeNull()
        imgNav.setTintMode(ImageTintMode.SRC_IN)
        expect(imgNav.getTintMode()).toEqual(ImageTintMode.NONE)
        imgNav.setCssFilter(null)
        expect(imgNav.getCssFilter()).toBeNull()
        imgNav.setOnLoad(null)
        imgNav.setOnError(null)

        val appNav: ApplicationNativeImpl<Any> = W10MinAppNative()
        expect(appNav.detectSystemThemeMode()).toBeNotNull()
        appNav.setThemeColor("#ffffff")
        expect(appNav.getThemeColor()).toBeNull()
        appNav.setThemeConfig(ThemeConfig.DEFAULT)
        expect(appNav.getThemeConfig()).toEqual(ThemeConfig.DEFAULT)
        val sheet = W10MinPrecompiledSheet()
        appNav.addStyleSheet(sheet)
        appNav.removeStyleSheet(sheet)
        expect(appNav.isOffline()).toBe(false)
        appNav.setOnOfflineChanged(null)
        appNav.setSystemApplicationMenu(null)
        appNav.exitApplication()

        val tabContNav: TabContainerNativeImpl<Any> = W10MinTabContainerNative()
        expect(tabContNav.supportsNativeFadeTransition).toBe(true)
        val tabNav: TabNativeImpl<Any> = W10MinTabNative()
        tabContNav.addTabNative(tabNav, nav)
        tabContNav.addButtonTabNative(tabNav)
        tabContNav.addTabNative("Second", nav)
        tabContNav.updateTabNative(0, tabNav)
        tabContNav.setTabPositionNative(TabPosition.TOP)
        tabContNav.setTabBarStyleNative(com.nexustools.genericui.component.tabs.TabBarStyle.PILLS)
        tabContNav.setFullWidthTabsNative(true)
        tabContNav.setSelectedTabIndex(0)
        tabContNav.setOnTabCloseRequested(null)

        tabNav.setIconSizePxNative(16)
        tabNav.setIconPlacementNative(com.nexustools.genericui.component.tabs.TabIconPlacement.START)
        tabNav.setTintImageToThemeNative(true)

        val listNav: LazyListNativeImpl<Any> = W10MinLazyListNative()
        listNav.setEstimatedItemExtent(40f)
        listNav.updateViewportMetrics(0f, 100f, 0, 2, 0f, 0f, 120f)
        listNav.setOnViewportScrollChanged(null)
        listNav.setOnItemExtentMeasured(null)
        listNav.beginViewportScrollScope()
        listNav.endViewportScrollScope()

        val gridNav: LazyGridNativeImpl<Any> = W10MinLazyGridNative()
        gridNav.setMinColumnWidthPx(120)
        gridNav.setEstimatedRowExtent(60f)
        gridNav.updateViewportMetrics(0f, 100f, 0, 1, 0f, 0f, 120f)
        gridNav.setOnViewportScrollChanged(null)

        val navBar: NavbarNativeImpl<Any> = W10MinNavbarNative()
        navBar.setBrandIcon(null)
        expect(navBar.getBrandIcon()).toBeNull()
        navBar.setShowBrand(null)
        expect(navBar.getShowBrand()).toBeNull()
        expect(navBar.isBrandVisible()).toBe(true)

        val dockWin: DockWindowNativeImpl<Any> = W10MinDockWindowNative()
        expect(dockWin.isToolModalWindow).toBe(true)
        expect(dockWin.hasTaskbarEntry).toBe(false)
        expect(dockWin.isMinimizable).toBe(false)
        expect(dockWin.isAlwaysOnTopOfOwner).toBe(true)
        dockWin.attachToOwnerWindow(null)
        dockWin.bringToFront()

        val styledComp: StyledComponentNativeImpl<Any> = W10MinStyledCompNative()
        expect(styledComp.getHoverVisuals()).toBeNull()
        expect(styledComp.getFocusVisuals()).toBeNull()
        expect(styledComp.getActiveVisuals()).toBeNull()
        expect(styledComp.getDisabledVisuals()).toBeNull()
        expect(styledComp.resolveCurrentVisuals()).toEqual(StyledVisualSpec())

        val styledBtn = W10MinStyledBtnNative()
        styledBtn.setEnabled(false)
        styledBtn.resolveCurrentVisuals()
        styledBtn.setEnabled(true)
        styledBtn.focused = true
        styledBtn.hovered = true
        styledBtn.pressed = true
        styledBtn.resolveCurrentVisuals()

        val styledTxt = W10MinStyledTextNative()
        styledTxt.setEnabled(false)
        styledTxt.resolveCurrentVisuals()
        styledTxt.setEnabled(true)
        styledTxt.hovered = true
        styledTxt.focused = true
        styledTxt.pressed = true
        styledTxt.resolveCurrentVisuals()

        val dialogs: StandardDialogsNativeImpl = W10MinStandardDialogs()
        dialogs.showAlert(null, "T", "M") {}
        expect((dialogs as W10MinStandardDialogs).lastAlertOk).toEqual("OK")
        dialogs.showConfirm(null, "T", "M") {}
        expect(dialogs.lastConfirmCancel).toEqual("Cancel")
        dialogs.showPrompt(null, "T", "M") {}
        expect(dialogs.lastPromptDefault).toEqual("")
        dialogs.showChoice(null, "T", "M", listOf("A", "B")) {}
        expect(dialogs.lastChoiceIdx).toBe(0)

        val uiTimer: UiTimerNativeImpl = W10MinUiTimer()
        uiTimer.clearTimeout(10)
        expect((uiTimer as W10MinUiTimer).clearedId).toBe(10)
        uiTimer.clearInterval(20)
        expect(uiTimer.clearedId).toBe(20)
        expect(uiTimer.advanceTimeBy(10)).toBe(0)
        expect(uiTimer.flushAll()).toBe(0)

        val anim: AnimationNativeImpl = W10MinAnimation()
        expect(anim.getRefreshRateHz()).toBe(0.0)
        expect(anim.stepFrame()).toBe(0)
        expect(anim.advanceTimeBy(16.0)).toBe(0)
        expect(anim.flushAll()).toBe(0)

        val hook: ApplicationLifecycleExtensionHook = W10MinExtHook()
        val desc = GenericUiAppDescriptor()
        hook.onBeforeAppPrepare(desc)
        val dummyApp = W10MinApplication(Window("Ext"))
        hook.onAppPrepared(dummyApp, desc)
        hook.onBeforeAppRun(dummyApp, null)
        val realApp = Application(title = "ExtApp")
        hook.onAppEventLoopStarted(realApp, W10MinFactory())
        expect(hook.hasOpenFragments(realApp)).toBe(false)
        hook.onAppShutdown(dummyApp)
    }

    test("FragmentHost, FragmentHistoryBridge, PrecompiledStyleSheet, CssSelectorNode, Clipboard, ResourceResolver, IButton, and UserDirectoryNativeImpl DefaultImpls") {
        val fh: FragmentHost = W10MinFragmentHost(backStackDepth = 1)
        expect(fh.forwardStackDepth).toBe(0)
        expect(fh.canGoBack).toBe(true)
        expect(fh.canGoForward).toBe(false)
        expect(fh.goForward()).toBe(false)
        fh.onResize(640, 480)
        fh.onConfigurationChanged(WindowConfiguration(640, 480))
        fh.onWindowFocusChanged(true)
        expect(fh.onBackPressed()).toBe(false)
        fh.onPresentationModeChanged(WindowPresentationMode.NORMAL)
        val frag = W10SampleFrag()
        fh.setFragment(frag)
        fh.onResize(800, 600)
        fh.onConfigurationChanged(WindowConfiguration(800, 600))
        fh.onWindowFocusChanged(false)
        expect(fh.onBackPressed()).toBe(false)
        fh.onPresentationModeChanged(WindowPresentationMode.FULLSCREEN)

        val hb: FragmentHistoryBridge = W10MinHistoryBridge()
        expect(hb.isSupported).toBe(false)
        expect(hb.currentRouteHash()).toBeNull()
        expect(hb.currentHistoryIndex()).toBeNull()
        expect(hb.currentSavedState()).toBeNull()
        hb.pushState("home", 1, "Home", null)
        hb.replaceState("home2", 1, "Home2", null)
        expect(hb.goBack()).toBe(false)
        expect(hb.goForward()).toBe(false)
        hb.setOnPopStateListener(null)
        hb.dispose()

        FragmentHistoryBridge.resetInMemoryHistoryForTesting()
        val memBridge = FragmentHistoryBridge.create()
        expect(memBridge.isSupported).toBe(true)
        memBridge.pushState("#alpha", 1, "Alpha", FragmentBundle.of("tab" to 2))
        expect(FragmentHistoryBridge.currentHashRoute()).toEqual("alpha")
        expect(FragmentHistoryBridge.currentSavedStateForTesting()?.getInt("tab")).toBe(2)
        expect(memBridge.currentHistoryIndex()).toBe(1)
        var poppedRoute = ""
        memBridge.setOnPopStateListener { route, _, _ -> poppedRoute = route }
        FragmentHistoryBridge.simulatePopState("#beta", FragmentBundle.of("x" to "y"), 2)
        expect(poppedRoute).toEqual("beta")
        memBridge.dispose()
        FragmentHistoryBridge.resetInMemoryHistoryForTesting()

        val ps: PrecompiledStyleSheet = W10MinPrecompiledSheet()
        expect(ps.cssResourcePath).toEqual("/styles/w10.css")
        expect(ps.sourcePath).toEqual("/styles/w10.css")
        expect(ps.compiledRules).toEqual(emptyList<com.nexustools.genericui.style.css.CompiledStyleRule>())
        expect(ps.keyframes).toEqual(emptyMap<String, Map<String, Map<String, String>>>())
        expect(ps.rulesForBackend(BackendTarget.Swing).isEmpty()).toBe(true)
        expect(ps.styleSheetForBackend(BackendTarget.Web).rules.size).toBe(1)
        expect(ps.rawCssForBackend(BackendTarget.Web)).toEqual(".box { color: #112233; }")
        expect(ps.rawCssForBackend(BackendTarget.Swing).contains(".box")).toBe(true)
        ps.applyTo(W10MinApplication(Window("PS")))

        val selNode: CssSelectorNode = W10MinSelectorNode()
        expect(selNode.selectorHasTextContent).toBe(false)
        expect(selNode.selectorIsHovered).toBe(false)
        expect(selNode.selectorIsFocused).toBe(false)
        expect(selNode.selectorIsActive).toBe(false)
        expect(selNode.selectorIsEnabled).toBe(false)
        expect(selNode.selectorIsChecked).toBe(true)
        expect(selNode.selectorIsValid).toBe(true)
        expect(selNode.selectorIsPlaceholderShown).toBe(false)
        expect(selNode.selectorInheritedCustomProperties).toEqual(emptyMap<String, String>())
        expect(selNode.getSelectorAttribute("Data-Role")).toEqual("editor")
        expect(selNode.getSelectorAttribute("TYPE")).toEqual("text")
        expect(selNode.getSelectorAttribute("data-role")).toEqual("editor")
        expect(selNode.getSelectorAttribute("id")).toEqual("email")
        expect(selNode.getSelectorAttribute("class")).toEqual("field primary")
        expect(selNode.getSelectorAttribute("disabled")).toEqual("")
        expect(selNode.getSelectorAttribute("checked")).toEqual("")
        expect(selNode.getSelectorAttribute("missing")).toBeNull()

        val clip: ClipboardService = W10MinClipboard()
        expect(clip.isDisposed).toBe(false)
        expect(clip.hasText()).toBe(true)
        expect(clip.getTextAsync()).toEqual("hello")
        clip.setTextAsync("world")
        expect(clip.getText()).toEqual("world")
        clip.clear()
        expect(clip.hasText()).toBe(false)
        clip.dispose()

        val rr: ResourceResolverNativeImpl = W10MinResourceResolver()
        val rid = ResourceID(0x7F070001, ResourceType.RAW, "w10_raw", "raw/w10.txt")
        val rStream = rr.openReadable(rid)
        expect(rStream).toBeNotNull()
        expect(rStream!!.readAll().await().toByteArray().toList()).toEqual(listOf<Byte>(1, 2, 3))

        val btn: IButton = Button("Save")
        var clicked = 0
        btn.setOnClick { clicked++ }
        btn.click()
        expect(clicked).toBe(1)
        expect(btn.isDisabled).toBe(false)
        btn.isDisabled = true
        expect(btn.isEnabled).toBe(false)
        btn.setImage(null)
        btn.setImage("icons/save.png")
        btn.setImage(ResourceID(0x7F050001, ResourceType.DRAWABLE, "save", "gui/drawable/save.png"))
        val lblTarget: ILabelTarget = btn
        expect(lblTarget.labelTargetId).toBeNull()
        val generatedId = lblTarget.ensureLabelTargetId()
        expect(generatedId.isNotEmpty()).toBe(true)
        btn.isEnabled = true
        lblTarget.focusFromLabel()
        expect((btn as Button).isFocused).toBe(true)

        // UserDirectoryNativeImpl DefaultImpls (in-memory mode + fs mode)
        val memDir: UserDirectoryNativeImpl = W10MinUserDirNative(usesFileSystemBasePath = false)
        expect(memDir.usesFileSystemBasePath).toBe(false)
        expect(memDir.writeText("note.txt", "abc")).toBe(true)
        expect(memDir.readText("note.txt")).toEqual("abc")
        expect(memDir.writeAsync("async.bin", KNodeBuffer.from("hi", KNodeBufferEncoding.UTF8))).toBe(true)
        expect(memDir.writeAsync("async.bin", KNodeBuffer.from("!", KNodeBufferEncoding.UTF8), append = true)).toBe(true)
        expect(memDir.readAsync("async.bin")?.toString(KNodeBufferEncoding.UTF8)).toEqual("hi!")
        val readable = memDir.openReadableAsync("async.bin")
        expect(readable).toBeNotNull()
        expect(readable!!.readAll().await().toString(KNodeBufferEncoding.UTF8)).toEqual("hi!")
        expect(memDir.openReadableAsync("missing.bin")).toBeNull()
        val writable = memDir.openWritableAsync("streamed.txt")
        writable.write("stream-data")
        writable.end().await()
        expect(memDir.readText("streamed.txt")).toEqual("stream-data")

        val fsDir: UserDirectoryNativeImpl = W10MinUserDirNative(
            usesFileSystemBasePath = true,
            directoryPath = "nonexistent_w10_dir_xyz"
        )
        expect(fsDir.readAsync("missing_w10.bin")).toBeNull()
        expect(fsDir.openReadableAsync("missing_w10.bin")).toBeNull()
        expect(fsDir.writeAsync("missing_w10.bin", KNodeBuffer.from("x", KNodeBufferEncoding.UTF8))).toBe(false)
        expect(fsDir.writeAsync("missing_w10.bin", KNodeBuffer.from("y", KNodeBufferEncoding.UTF8), append = true)).toBe(false)
    }
}
