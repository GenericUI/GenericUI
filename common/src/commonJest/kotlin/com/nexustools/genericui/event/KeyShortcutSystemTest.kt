package com.nexustools.genericui.event

import com.nexustools.genericui.component.action.Button
import com.nexustools.genericui.component.action.styled.StyledButton
import com.nexustools.genericui.component.composite.Composite
import com.nexustools.genericui.component.form.ComboBox
import com.nexustools.genericui.component.form.TextField
import com.nexustools.genericui.component.form.styled.StyledSlider
import com.nexustools.genericui.component.fragment.Fragment
import com.nexustools.genericui.component.layout.Container
import com.nexustools.genericui.component.shell.Application
import com.nexustools.genericui.component.shell.CheckMenuItem
import com.nexustools.genericui.component.shell.Menu
import com.nexustools.genericui.component.shell.MenuBar
import com.nexustools.genericui.component.shell.MenuItem
import com.nexustools.genericui.component.shell.SystemApplicationMenu
import com.nexustools.genericui.component.shell.Window
import com.nexustools.genericui.core.AbstractComponent
import com.nexustools.genericui.core.GenericUI
import com.nexustools.genericui.core.NativeFactory
import com.nexustools.genericui.core.NativeImpl
import com.nexustools.genericui.enums.system.BackendTarget
import com.nexustools.genericui.enums.ui.ThemeMode
import com.nexustools.genericui.enums.window.DisplayCutoutMode
import com.nexustools.genericui.enums.window.WindowState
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
import com.nexustools.genericui.style.css.ComputedStyle
import com.nexustools.genericui.style.css.StyledVisualSpec
import com.nexustools.genericui.window.TitleBar
import com.nexustools.genericui.window.WindowConfiguration
import com.nexustools.knode.jest.dsl.JestSuite
import com.nexustools.knode.jest.dsl.JestSuiteNode
import com.nexustools.knode.jest.dsl.jestSuite

private open class ShortcutTestNativeImpl(val prefix: String) : NativeImpl<Any> {
    override val nativeWidget: Any = Any()
    override val componentClassPrefix: String = prefix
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

private open class ShortcutTestContainerImpl(prefix: String) : ShortcutTestNativeImpl(prefix), ContainerNativeImpl<Any> {
    override fun addChildNative(childImpl: NativeImpl<*>, index: Int) {}
    override fun removeChildNative(childImpl: NativeImpl<*>) {}
    override fun clearChildrenNative() {}
}

private class ShortcutTestStyledContainerImpl(prefix: String) : ShortcutTestContainerImpl(prefix), StyledContainerNativeImpl<Any> {
    private var visuals: StyledVisualSpec = StyledVisualSpec()
    override fun setStyledVisuals(visuals: StyledVisualSpec) { this.visuals = visuals }
    override fun getStyledVisuals(): StyledVisualSpec = visuals
}

private class ShortcutTestStyledComponentImpl(prefix: String) : ShortcutTestNativeImpl(prefix), StyledComponentNativeImpl<Any> {
    private var visuals: StyledVisualSpec = StyledVisualSpec()
    private var hover: StyledVisualSpec? = null
    private var focus: StyledVisualSpec? = null
    private var active: StyledVisualSpec? = null
    private var disabled: StyledVisualSpec? = null
    override fun setStyledVisuals(visuals: StyledVisualSpec) { this.visuals = visuals }
    override fun getStyledVisuals(): StyledVisualSpec = visuals
    override fun setHoverVisuals(visuals: StyledVisualSpec?) { hover = visuals }
    override fun getHoverVisuals(): StyledVisualSpec? = hover
    override fun setFocusVisuals(visuals: StyledVisualSpec?) { focus = visuals }
    override fun getFocusVisuals(): StyledVisualSpec? = focus
    override fun setActiveVisuals(visuals: StyledVisualSpec?) { active = visuals }
    override fun getActiveVisuals(): StyledVisualSpec? = active
    override fun setDisabledVisuals(visuals: StyledVisualSpec?) { disabled = visuals }
    override fun getDisabledVisuals(): StyledVisualSpec? = disabled
}

private class ShortcutTestButtonImpl(prefix: String) : ShortcutTestNativeImpl(prefix), ButtonNativeImpl<Any> {
    private var text: String = ""
    private var icon: String? = null
    override fun setText(text: String) { this.text = text }
    override fun getText(): String = text
    override fun setIcon(icon: String?) { this.icon = icon }
    override fun getIcon(): String? = icon
}

private class ShortcutTestStyledButtonImpl(prefix: String) : ShortcutTestNativeImpl(prefix), StyledButtonNativeImpl<Any> {
    private var text: String = ""
    private var icon: String? = null
    private var base: StyledVisualSpec = StyledVisualSpec()
    private var hover: StyledVisualSpec? = null
    private var focus: StyledVisualSpec? = null
    private var active: StyledVisualSpec? = null
    private var disabled: StyledVisualSpec? = null
    override fun setText(text: String) { this.text = text }
    override fun getText(): String = text
    override fun setIcon(icon: String?) { this.icon = icon }
    override fun getIcon(): String? = icon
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

private class ShortcutTestTextInputImpl : ShortcutTestNativeImpl("text-input"), TextInputNativeImpl<Any> {
    private var value: String = ""
    private var placeholder: String = ""
    private var label: String? = null
    override fun setValue(value: String) { this.value = value }
    override fun getValue(): String = value
    override fun setPlaceholder(placeholder: String) { this.placeholder = placeholder }
    override fun getPlaceholder(): String = placeholder
    override fun setLabel(label: String?) { this.label = label }
    override fun getLabel(): String? = label
    override fun setReadOnly(readOnly: Boolean) {}
    override fun setPasswordMode(password: Boolean) {}
    override fun setMultiline(multiline: Boolean) {}
    override fun setOnValueChanged(listener: ((String) -> Unit)?) {}
    override fun setOnSubmit(listener: ((String) -> Unit)?) {}
}

private class ShortcutTestMenuBarImpl : ShortcutTestContainerImpl("menubar"), MenuBarNativeImpl<Any>
private class ShortcutTestMenuImpl : ShortcutTestContainerImpl("menu"), MenuNativeImpl<Any> {
    private var label: String = ""
    private var icon: String? = null
    override fun setLabel(label: String) { this.label = label }
    override fun getLabel(): String = label
    override fun setIcon(icon: String?) { this.icon = icon }
    override fun getIcon(): String? = icon
}

private class ShortcutTestMenuItemImpl : ShortcutTestNativeImpl("menuitem"), MenuItemNativeImpl<Any> {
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

private class ShortcutTestWindowImpl : ShortcutTestContainerImpl("window"), WindowNativeImpl<Any> {
    override val supportsCustomTitleBar: Boolean = true
    override val supportsEmbeddedMenuBarInTitleBar: Boolean = true
    override val supportsMultiWindow: Boolean = true
    private var title: String = "Test"
    private var size: Size = Size(1280, 800)
    private var state: WindowState = WindowState.NORMAL
    private var fullscreen: Boolean = false
    private var fsElement: NativeImpl<*>? = null
    var shortcutKeyDownListener: ((KeyEvent) -> Boolean)? = null
    var resizeListener: ((WindowConfiguration) -> Unit)? = null

    override fun setTitle(title: String) { this.title = title }
    override fun getTitle(): String = title
    override fun setWindowSize(size: Size) { this.size = size }
    override fun getWindowSize(): Size = size
    override fun setWindowState(state: WindowState) { this.state = state }
    override fun getWindowState(): WindowState = state
    override fun setFullscreen(fullscreen: Boolean, cutoutMode: DisplayCutoutMode) {
        this.fullscreen = fullscreen
        if (!fullscreen) fsElement = null
    }
    override fun isFullscreen(): Boolean = fullscreen || fsElement != null
    override fun setFullscreenElement(elementImpl: NativeImpl<*>?, cutoutMode: DisplayCutoutMode) {
        fsElement = elementImpl
        fullscreen = elementImpl != null
    }
    override fun getFullscreenElement(): NativeImpl<*>? = fsElement
    override fun applyTitleBarInstructions(titleBar: TitleBar?) {}
    override fun setMenuBarNative(menuBarImpl: MenuBarNativeImpl<*>?) {}
    override fun setNavBarNative(navBarImpl: NativeImpl<*>?) {}
    override fun setBottomNavigationBarNative(bottomNavImpl: NativeImpl<*>?) {}
    override fun showWindow() {}
    override fun closeWindow() {}
    override fun setOnWindowResize(listener: ((WindowConfiguration) -> Unit)?) { resizeListener = listener }
    override fun setOnWindowFocusChanged(listener: ((Boolean) -> Unit)?) {}
    override fun setOnWindowCloseRequested(listener: (() -> Boolean)?) {}
    override fun setOnShortcutKeyDown(listener: ((KeyEvent) -> Boolean)?) {
        shortcutKeyDownListener = listener
    }
}

private class ShortcutTestApplicationImpl : ApplicationNativeImpl<Any> {
    override val nativeApplication: Any = Any()
    override var isDisposed: Boolean = false
    private var themeMode: ThemeMode = ThemeMode.AUTO
    override fun dispose() { isDisposed = true }
    override fun setThemeMode(mode: ThemeMode) { themeMode = mode }
    override fun getThemeMode(): ThemeMode = themeMode
    override fun runEventLoop(onStarted: () -> Unit) { onStarted() }
    override fun exitApplication(exitCode: Int) {}
}

private class ShortcutTestNetworkMonitorImpl : NetworkMonitorNativeImpl {
    override var isDisposed: Boolean = false
    override fun dispose() { isDisposed = true }
    override fun isOnline(): Boolean = true
    override fun setOnConnectivityChanged(listener: ((Boolean) -> Unit)?) {}
}

private class ShortcutTestFactory(
    override val backendTarget: BackendTarget = BackendTarget.Windows,
    override val supportsSystemApplicationMenu: Boolean = true
) : NativeFactory {
    val windows = mutableListOf<ShortcutTestWindowImpl>()
    private fun unsupported(): Nothing = throw UnsupportedOperationException("Unused in test")
    override fun createApplication(): ApplicationNativeImpl<*> = ShortcutTestApplicationImpl()
    override fun createWindow(): WindowNativeImpl<*> = ShortcutTestWindowImpl().also { windows.add(it) }
    override fun createMenuBar(): MenuBarNativeImpl<*> = ShortcutTestMenuBarImpl()
    override fun createMenu(): MenuNativeImpl<*> = ShortcutTestMenuImpl()
    override fun createMenuItem(checkable: Boolean, radio: Boolean): MenuItemNativeImpl<*> = ShortcutTestMenuItemImpl()
    override fun createContextMenu(): ContextMenuNativeImpl<*> = unsupported()
    override fun createDockWorkspace(): DockWorkspaceNativeImpl<*> = unsupported()
    override fun createDockArea(): DockAreaNativeImpl<*> = unsupported()
    override fun createDockGroup(): DockGroupNativeImpl<*> = unsupported()
    override fun createDockPanel(): DockPanelNativeImpl<*> = unsupported()
    override fun createDockWindow(): DockWindowNativeImpl<*> = unsupported()
    override fun createToolPalette(): ToolPaletteNativeImpl<*> = unsupported()
    override fun createContainer(classPrefix: String): ContainerNativeImpl<*> = ShortcutTestContainerImpl(classPrefix)
    override fun createStyledContainer(classPrefix: String, tagName: String): StyledContainerNativeImpl<*> =
        ShortcutTestStyledContainerImpl(classPrefix)
    override fun createStyledComponent(classPrefix: String, tagName: String): StyledComponentNativeImpl<*> =
        ShortcutTestStyledComponentImpl(classPrefix)
    override fun createBookContainer(): BookContainerNativeImpl<*> = unsupported()
    override fun createScrollView(): ScrollViewNativeImpl<*> = unsupported()
    override fun createDivider(): DividerNativeImpl<*> = unsupported()
    override fun createText(tagName: String, classPrefix: String): TextNativeImpl<*> = unsupported()
    override fun createMarkdownView(): MarkdownViewNativeImpl<*> = unsupported()
    override fun createImage(): ImageNativeImpl<*> = unsupported()
    override fun createTable(): TableNativeImpl<*> = unsupported()
    override fun createButton(classPrefix: String): ButtonNativeImpl<*> = ShortcutTestButtonImpl(classPrefix)
    override fun createStyledButton(classPrefix: String): StyledButtonNativeImpl<*> = ShortcutTestStyledButtonImpl(classPrefix)
    override fun createDropdown(): DropdownNativeImpl<*> = unsupported()
    override fun createTextInput(multiline: Boolean): TextInputNativeImpl<*> = ShortcutTestTextInputImpl()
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
    override fun createLazyList(): LazyListNativeImpl<*> = unsupported()
    override fun createLazyGrid(): LazyGridNativeImpl<*> = unsupported()
    override fun createTreeView(): TreeViewNativeImpl<*> = unsupported()
    override fun createPermissionManager(): PermissionManagerNativeImpl = unsupported()
    override fun createSystemTray(): SystemTrayNativeImpl = unsupported()
    override fun createNetworkMonitor(): NetworkMonitorNativeImpl = ShortcutTestNetworkMonitorImpl()
}

private class DelegateTextComposite(delegate: AbstractComponent?) : Composite("delegate-test") {
    private val backingDelegate: AbstractComponent? = delegate
    init {
        if (delegate != null) {
            addCompositeChild(delegate)
        }
    }
    override val focusDelegateChild: AbstractComponent?
        get() = backingDelegate
}

@JestSuite
val keyShortcutSystemSuite: JestSuiteNode = jestSuite("KeyShortcutSystemTest") {
    afterEach {
        InputFocusManager.reset()
        GenericUI.resetForTests()
    }

    describe("KeyEvent") {
        it("normalizesKeyNamesAndTracksPreventDefaultAndFnKey") {
            expect(KeyEvent.normalizeKeyName(" ")).toEqual(" ")
            expect(KeyEvent.normalizeKeyName("space")).toEqual(" ")
            expect(KeyEvent.normalizeKeyName("Spacebar")).toEqual(" ")
            expect(KeyEvent.normalizeKeyName("left")).toEqual("ArrowLeft")
            expect(KeyEvent.normalizeKeyName("ArrowLeft")).toEqual("ArrowLeft")
            expect(KeyEvent.normalizeKeyName("right")).toEqual("ArrowRight")
            expect(KeyEvent.normalizeKeyName("up")).toEqual("ArrowUp")
            expect(KeyEvent.normalizeKeyName("down")).toEqual("ArrowDown")
            expect(KeyEvent.normalizeKeyName("esc")).toEqual("Escape")
            expect(KeyEvent.normalizeKeyName("Escape")).toEqual("Escape")
            expect(KeyEvent.normalizeKeyName("return")).toEqual("Enter")
            expect(KeyEvent.normalizeKeyName("Enter")).toEqual("Enter")
            expect(KeyEvent.normalizeKeyName("f1")).toEqual("F1")
            expect(KeyEvent.normalizeKeyName("f11")).toEqual("F11")
            expect(KeyEvent.normalizeKeyName("F12")).toEqual("F12")
            expect(KeyEvent.normalizeKeyName("Backspace")).toEqual("Backspace")
            expect(KeyEvent.normalizeKeyName("Delete")).toEqual("Delete")
            expect(KeyEvent.normalizeKeyName("Home")).toEqual("Home")
            expect(KeyEvent.normalizeKeyName("End")).toEqual("End")
            expect(KeyEvent.normalizeKeyName("PageUp")).toEqual("PageUp")
            expect(KeyEvent.normalizeKeyName("PageDown")).toEqual("PageDown")
            expect(KeyEvent.normalizeKeyName("Tab")).toEqual("Tab")
            expect(KeyEvent.normalizeKeyName("f")).toEqual("f")
            expect(KeyEvent.normalizeKeyName("F")).toEqual("F")

            val ev = KeyEvent(key = "f", fnKey = true)
            expect(ev.fnKey).toBe(true)
            expect(ev.isDefaultPrevented).toBe(false)
            expect(ev.isPropagationStopped).toBe(false)
            ev.preventDefault()
            ev.stopPropagation()
            expect(ev.isDefaultPrevented).toBe(true)
            expect(ev.isPropagationStopped).toBe(true)

            val copied = ev.copy()
            expect(copied.isDefaultPrevented).toBe(false)
            expect(copied.isPropagationStopped).toBe(false)
            expect(copied.fnKey).toBe(true)
        }
    }

    describe("KeyShortcut") {
        it("matchesModifiersKeysAndRepeatAcrossAppleAndNonApplePlatforms") {
            val save = KeyShortcut.ctrlCmd("s")
            expect(save.matches(KeyEvent(key = "s", ctrlKey = true), isApplePlatform = false)).toBe(true)
            expect(save.matches(KeyEvent(key = "S", ctrlKey = true), isApplePlatform = false)).toBe(true)
            expect(save.matches(KeyEvent(key = "s", metaKey = true), isApplePlatform = false)).toBe(false)
            expect(save.matches(KeyEvent(key = "s", metaKey = true), isApplePlatform = true)).toBe(true)
            expect(save.matches(KeyEvent(key = "s", ctrlKey = true), isApplePlatform = true)).toBe(false)

            val f11 = KeyShortcut.bare("F11")
            expect(f11.matches(KeyEvent(key = "f11"), isApplePlatform = false)).toBe(true)
            expect(f11.matches(KeyEvent(key = "F11", isRepeat = true), isApplePlatform = false)).toBe(false)

            val repeatingSeek = KeyShortcut.bare("ArrowRight", allowRepeat = true)
            expect(repeatingSeek.matches(KeyEvent(key = "right", isRepeat = true), isApplePlatform = false)).toBe(true)

            val altEnter = KeyShortcut.alt("Enter")
            expect(altEnter.matches(KeyEvent(key = "return", altKey = true), isApplePlatform = false)).toBe(true)
            expect(altEnter.matches(KeyEvent(key = "Enter"), isApplePlatform = false)).toBe(false)

            val fnF = KeyShortcut.fn("f")
            expect(fnF.matches(KeyEvent(key = "F", fnKey = true), isApplePlatform = true)).toBe(true)
            expect(fnF.matches(KeyEvent(key = "f", fnKey = false), isApplePlatform = true)).toBe(false)

            val ctrlCmdF = KeyShortcut(key = "f", ctrlOrCmd = false, ctrl = true, meta = true)
            expect(ctrlCmdF.matches(KeyEvent(key = "f", ctrlKey = true, metaKey = true), isApplePlatform = true)).toBe(true)
            expect(ctrlCmdF.matches(KeyEvent(key = "f", metaKey = true), isApplePlatform = true)).toBe(false)

            val space = KeyShortcut.bare(" ")
            expect(space.matches(KeyEvent(key = "Space"), isApplePlatform = false)).toBe(true)
            expect(space.matches(KeyEvent(key = " "), isApplePlatform = false)).toBe(true)
        }

        it("parsesAndFormatsShortcutsPreservingExistingTokenBehavior") {
            expect(KeyShortcut.parse(null)).toBeNull()
            expect(KeyShortcut.parse("   ")).toBeNull()
            expect(KeyShortcut.parse("Ctrl+")).toBeNull()

            val ctrlCmdF = KeyShortcut.parse("Ctrl+Cmd+F")!!
            expect(ctrlCmdF.ctrl).toBe(true)
            expect(ctrlCmdF.meta).toBe(true)
            expect(ctrlCmdF.ctrlOrCmd).toBe(false)
            expect(ctrlCmdF.key).toEqual("F")
            expect(ctrlCmdF.format(isApplePlatform = true)).toEqual("Ctrl+Cmd+F")

            val fnF = KeyShortcut.parse("Fn+F")!!
            expect(fnF.fn).toBe(true)
            expect(fnF.ctrlOrCmd).toBe(false)
            expect(fnF.format(isApplePlatform = true)).toEqual("Fn+F")

            val altEnter = KeyShortcut.parse("Alt+Enter")!!
            expect(altEnter.alt).toBe(true)
            expect(altEnter.ctrlOrCmd).toBe(false)
            expect(altEnter.key).toEqual("Enter")
            expect(altEnter.format(isApplePlatform = false)).toEqual("Alt+Enter")

            val f11 = KeyShortcut.parse("F11")!!
            expect(f11.ctrlOrCmd).toBe(false)
            expect(f11.key).toEqual("F11")
            expect(f11.format(isApplePlatform = false)).toEqual("F11")

            val space = KeyShortcut.parse("Space")!!
            expect(space.ctrlOrCmd).toBe(false)
            expect(space.key).toEqual(" ")
            expect(space.format(isApplePlatform = false)).toEqual("Space")
            expect(space.toString()).toEqual("Space")

            val ctrlX = KeyShortcut.parse("Ctrl+X")!!
            expect(ctrlX.ctrlOrCmd).toBe(true)
            expect(ctrlX.ctrl).toBe(false)
            expect(ctrlX.meta).toBe(false)
            expect(ctrlX.toString()).toEqual("Ctrl+X")
            expect(ctrlX.format(isApplePlatform = true)).toEqual("Cmd+X")
            expect(ctrlX.format(isApplePlatform = false)).toEqual("Ctrl+X")

            val cmdComma = KeyShortcut.parse("Cmd+,")!!
            expect(cmdComma.ctrlOrCmd).toBe(true)
            expect(cmdComma.key).toEqual(",")
            expect(cmdComma.toString()).toEqual("Cmd+,")

            val plus = KeyShortcut.parse("+")!!
            expect(plus.key).toEqual("+")
            expect(plus.ctrlOrCmd).toBe(false)

            val ctrlPlus = KeyShortcut.parse("Ctrl++")!!
            expect(ctrlPlus.ctrlOrCmd).toBe(true)
            expect(ctrlPlus.key).toEqual("+")
        }
    }

    describe("KeyShortcutRegistry") {
        it("ordersByPriorityThenLatestRegistrationAndRespectsEnabledAndTextInput") {
            val registry = KeyShortcutRegistry()
            var called = ""
            val lowFirst = KeyShortcutBinding(
                id = "low-1",
                shortcut = KeyShortcut.bare("k"),
                priority = 0
            ) { called = "low-1"; true }
            val lowSecond = KeyShortcutBinding(
                id = "low-2",
                shortcut = KeyShortcut.bare("k"),
                priority = 0
            ) { called = "low-2"; true }
            val highDisabled = KeyShortcutBinding(
                id = "high-disabled",
                shortcut = KeyShortcut.bare("k"),
                priority = 10,
                enabled = { false }
            ) { called = "high-disabled"; true }

            val d1 = registry.register(lowFirst)
            registry.register(lowSecond)
            registry.register(highDisabled)

            expect(registry.bindings().size).toEqual(3)
            val match1 = registry.findMatch(KeyEvent("k"), isApplePlatform = false, isTextInputFocused = false)
            expect(match1?.id).toEqual("low-2")

            // When typing in text input, bare shortcut with allowInTextInput=false is skipped
            expect(registry.findMatch(KeyEvent("k"), isApplePlatform = false, isTextInputFocused = true)).toBeNull()

            // Re-registering low-1 updates order so low-1 is latest; stale d1 must NOT remove new low-1
            val replacement = lowFirst.copy(allowInTextInput = true)
            registry.register(replacement)
            d1.dispose()
            val match2 = registry.findMatch(KeyEvent("k"), isApplePlatform = false, isTextInputFocused = true)
            expect(match2?.id).toEqual("low-1")
            expect(match2?.action?.invoke(KeyEvent("k"))).toBe(true)
            expect(called).toEqual("low-1")

            expect(registry.unregister("low-1")).toBe(true)
            expect(registry.unregister("low-1")).toBe(false)
            registry.clear()
            expect(registry.bindings().isEmpty()).toBe(true)
        }
    }

    describe("InputFocusManager") {
        it("tracksNativeEditableTokensSoLateBlurFromFieldADoesNotClobberFieldB") {
            val tokenA = Any()
            val tokenB = Any()

            InputFocusManager.setEditableInputFocused(true, tokenA)
            expect(InputFocusManager.isNativeTextInputFocused).toBe(true)
            expect(InputFocusManager.isTypingInTextInput).toBe(true)

            InputFocusManager.setEditableInputFocused(true, tokenB)
            // Late blur from Field A must NOT clear focus while Field B is focused
            InputFocusManager.setEditableInputFocused(false, tokenA)
            expect(InputFocusManager.isNativeTextInputFocused).toBe(true)
            expect(InputFocusManager.isTypingInTextInput).toBe(true)

            // Blur from Field B clears focus
            InputFocusManager.setEditableInputFocused(false, tokenB)
            expect(InputFocusManager.isNativeTextInputFocused).toBe(false)
            expect(InputFocusManager.isTypingInTextInput).toBe(false)
        }
    }

    describe("TextInputComponentsAndStyledSlider") {
        it("exposesIsTextInputComponentOnCompositeAndComboBox") {
            val field = TextField()
            val button = StyledButton("Go")
            val textComposite = DelegateTextComposite(field)
            val buttonComposite = DelegateTextComposite(button)
            val emptyComposite = DelegateTextComposite(null)

            expect(textComposite.isTextInputComponent).toBe(true)
            expect(buttonComposite.isTextInputComponent).toBe(false)
            expect(emptyComposite.isTextInputComponent).toBe(false)

            val editableCombo = ComboBox(allowCustomInput = true)
            val readonlyCombo = ComboBox(allowCustomInput = false)
            expect(editableCombo.isTextInputComponent).toBe(true)
            expect(readonlyCombo.isTextInputComponent).toBe(false)
            editableCombo.allowCustomInput = false
            expect(editableCombo.isTextInputComponent).toBe(false)
        }

        it("stopsPropagationAndPreventsDefaultOnFocusedStyledSliderAndIsolatesFromWindowArrowShortcuts") {
            val factory = ShortcutTestFactory(BackendTarget.Windows)
            val slider = StyledSlider(min = 0.0, max = 100.0, value = 50.0, step = 10.0)
            var seekCalls = 0
            var playToggleCalls = 0

            val root = Container().apply { addChild(slider) }
            val window = Window("Slider").apply {
                setContent(root)
                shortcuts.register(KeyShortcutBinding("seek-right", KeyShortcut.bare("ArrowRight")) {
                    seekCalls++
                    true
                })
                shortcuts.register(KeyShortcutBinding("play-pause", KeyShortcut.bare(" ")) {
                    playToggleCalls++
                    true
                })
            }
            window.show(factory)

            slider.isFocused = true
            val rightEv = KeyEvent("ArrowRight")
            // Window shortcut dispatch must yield slider navigation keys to the focused StyledSlider
            expect(window.dispatchShortcutKeyDown(rightEv)).toBe(false)
            expect(seekCalls).toEqual(0)

            slider.triggerKeyDown(rightEv)
            expect(slider.value).toEqual(60.0)
            expect(rightEv.isPropagationStopped).toBe(true)
            expect(rightEv.isDefaultPrevented).toBe(true)

            // Even at boundary max, focused StyledSlider consumes ArrowRight
            slider.value = 100.0
            val boundaryEv = KeyEvent("ArrowRight")
            slider.triggerKeyDown(boundaryEv)
            expect(boundaryEv.isPropagationStopped).toBe(true)
            expect(boundaryEv.isDefaultPrevented).toBe(true)

            // Non-slider shortcut (Space) still fires while StyledSlider is focused
            val spaceEv = KeyEvent(" ")
            expect(window.dispatchShortcutKeyDown(spaceEv)).toBe(true)
            expect(playToggleCalls).toEqual(1)
            expect(spaceEv.isPropagationStopped).toBe(true)
            expect(spaceEv.isDefaultPrevented).toBe(true)

            // Unfocused StyledSlider allows Window ArrowRight seek shortcut to fire
            slider.isFocused = false
            expect(window.dispatchShortcutKeyDown(KeyEvent("ArrowRight"))).toBe(true)
            expect(seekCalls).toEqual(1)
        }
    }

    describe("AbstractComponentAndWindowDispatch") {
        it("lazilyAllocatesComponentShortcutRegistryAndDispatchesInnermostToOutermost") {
            val factory = ShortcutTestFactory(BackendTarget.Windows)
            val btn = Button("Play")
            expect(btn.peekShortcuts()).toBeNull()

            val order = mutableListOf<String>()
            val overlay = Container()
            val hiddenOverlay = Container().apply { isVisible = false }
            val fragment = Fragment()
            fragment.addChild(btn)
            fragment.addChild(overlay)
            fragment.addChild(hiddenOverlay)

            btn.shortcuts.register(KeyShortcutBinding("btn-k", KeyShortcut.bare("k")) {
                order.add("button")
                true
            })
            expect(btn.peekShortcuts()).toBeNotNull()

            overlay.shortcuts.register(KeyShortcutBinding("overlay-k", KeyShortcut.bare("k")) {
                order.add("overlay")
                true
            })
            hiddenOverlay.shortcuts.register(KeyShortcutBinding("hidden-m", KeyShortcut.bare("m")) {
                order.add("hidden")
                true
            })
            fragment.shortcuts.register(KeyShortcutBinding("frag-k", KeyShortcut.bare("k")) {
                order.add("fragment")
                true
            })
            fragment.shortcuts.register(KeyShortcutBinding("frag-m", KeyShortcut.bare("m")) {
                order.add("fragment-m")
                true
            })

            val window = Window("Order").apply {
                setFragment(fragment)
                shortcuts.register(KeyShortcutBinding("win-k", KeyShortcut.bare("k")) {
                    order.add("window")
                    true
                })
            }
            window.show(factory)
            expect(factory.windows.single().shortcutKeyDownListener).toBeNotNull()

            // Focused button wins over sibling overlay, fragment, and window
            btn.isFocused = true
            expect(window.dispatchShortcutKeyDown(KeyEvent("k"))).toBe(true)
            expect(order).toEqual(listOf("button"))

            // When button is not focused, topmost visible overlay wins over fragment and window
            btn.isFocused = false
            order.clear()
            expect(window.dispatchShortcutKeyDown(KeyEvent("k"))).toBe(true)
            expect(order).toEqual(listOf("overlay"))

            // Invisible overlay is skipped; fragment handles 'm'
            order.clear()
            expect(window.dispatchShortcutKeyDown(KeyEvent("m"))).toBe(true)
            expect(order).toEqual(listOf("fragment-m"))
        }

        it("dispatchesAttachedMenuBarAndSystemApplicationMenuShortcuts") {
            val factory = ShortcutTestFactory(BackendTarget.MacOS, supportsSystemApplicationMenu = true)
            var savedCount = 0
            var toggledState = false
            var bareMenuCount = 0
            var disabledCount = 0

            val app = object : Application(title = "MenuShortcutApp") {
                override fun onInstallSystemApplicationMenu(menu: SystemApplicationMenu) {
                    menu.addCheckItem("Loop", shortcut = KeyShortcut.ctrlCmd("l")) { checked ->
                        toggledState = checked
                    }
                }
            }
            val menuBar = MenuBar().addMenu(
                Menu("File").apply {
                    addItem("Save", shortcut = KeyShortcut.ctrlCmd("s")) { savedCount++ }
                    addItem("Bare", shortcut = KeyShortcut.bare("b")) { bareMenuCount++ }
                    addItem(MenuItem("Disabled", shortcut = KeyShortcut.ctrlCmd("d")) { disabledCount++ }.apply {
                        isEnabled = false
                    })
                }
            )
            app.setMenuBar(menuBar)
            val textField = TextField()
            app.setContent(Container().apply { addChild(textField) })
            app.run(factory)

            expect(app.mainWindow.isApplePlatform).toBe(true)

            // Cmd+S triggers MenuBar item
            expect(app.mainWindow.dispatchShortcutKeyDown(KeyEvent(key = "s", metaKey = true))).toBe(true)
            expect(savedCount).toEqual(1)

            // Cmd+L triggers SystemApplicationMenu CheckMenuItem
            expect(app.mainWindow.dispatchShortcutKeyDown(KeyEvent(key = "l", metaKey = true))).toBe(true)
            expect(toggledState).toBe(true)

            // Disabled menu item does not trigger
            expect(app.mainWindow.dispatchShortcutKeyDown(KeyEvent(key = "d", metaKey = true))).toBe(false)
            expect(disabledCount).toEqual(0)

            // While typing in text input: modifier menu shortcut still triggers, bare shortcut is suppressed
            textField.isFocused = true
            expect(app.mainWindow.dispatchShortcutKeyDown(KeyEvent(key = "b"))).toBe(false)
            expect(bareMenuCount).toEqual(0)
            expect(app.mainWindow.dispatchShortcutKeyDown(KeyEvent(key = "s", metaKey = true))).toBe(true)
            expect(savedCount).toEqual(2)
        }

        it("handlesAppleAndNonAppleFullscreenShortcutsAndEscapeSynchronouslyThroughFragment") {
            // Non-Apple (Windows)
            val winFactory = ShortcutTestFactory(BackendTarget.Windows)
            val winFrag = Fragment()
            val winWindow = Window("WinFS").apply { setFragment(winFrag) }
            winWindow.show(winFactory)

            expect(winWindow.isApplePlatform).toBe(false)
            expect(winWindow.isFullscreen()).toBe(false)

            // Escape when not fullscreen does not consume
            expect(winWindow.dispatchShortcutKeyDown(KeyEvent("Escape"))).toBe(false)

            // F11 toggles fullscreen on even when text input is focused
            val winField = TextField()
            winFrag.addChild(winField)
            winField.isFocused = true
            expect(winWindow.dispatchShortcutKeyDown(KeyEvent("F11"))).toBe(true)
            expect(winWindow.isFullscreen()).toBe(true)
            expect(winFrag.isFullscreen()).toBe(true)

            // Alt+Enter is ignored while typing in text input, Escape is ignored while typing
            expect(winWindow.dispatchShortcutKeyDown(KeyEvent("Enter", altKey = true))).toBe(false)
            expect(winWindow.dispatchShortcutKeyDown(KeyEvent("Escape"))).toBe(false)
            expect(winWindow.isFullscreen()).toBe(true)

            // Blur text input: Escape exits fullscreen
            winField.isFocused = false
            expect(winWindow.dispatchShortcutKeyDown(KeyEvent("Escape"))).toBe(true)
            expect(winWindow.isFullscreen()).toBe(false)
            expect(winFrag.isFullscreen()).toBe(false)

            // Alt+Enter toggles fullscreen when not typing
            expect(winWindow.dispatchShortcutKeyDown(KeyEvent("Enter", altKey = true))).toBe(true)
            expect(winWindow.isFullscreen()).toBe(true)

            // Apple shortcuts do not trigger on non-Apple
            expect(winWindow.dispatchShortcutKeyDown(KeyEvent("f", fnKey = true))).toBe(false)
            expect(winWindow.dispatchShortcutKeyDown(KeyEvent("f", ctrlKey = true, metaKey = true))).toBe(false)

            // Disabling system fullscreen shortcuts suppresses F11 / Alt+Enter / Escape
            winWindow.enableSystemFullscreenShortcuts = false
            expect(winWindow.dispatchShortcutKeyDown(KeyEvent("Escape"))).toBe(false)
            expect(winWindow.isFullscreen()).toBe(true)
            winWindow.close()

            // Apple (macOS)
            val macFactory = ShortcutTestFactory(BackendTarget.MacOS)
            val macFrag = Fragment()
            val macWindow = Window("MacFS").apply { setFragment(macFrag) }
            macWindow.show(macFactory)

            expect(macWindow.isApplePlatform).toBe(true)
            expect(macWindow.dispatchShortcutKeyDown(KeyEvent("F11"))).toBe(false)
            expect(macWindow.dispatchShortcutKeyDown(KeyEvent("Enter", altKey = true))).toBe(false)

            // Fn+F toggles fullscreen on
            expect(macWindow.dispatchShortcutKeyDown(KeyEvent("f", fnKey = true))).toBe(true)
            expect(macWindow.isFullscreen()).toBe(true)
            expect(macFrag.isFullscreen()).toBe(true)

            // Ctrl+Cmd+F toggles fullscreen off (even with text input focused)
            val macField = TextField()
            macFrag.addChild(macField)
            macField.isFocused = true
            expect(macWindow.dispatchShortcutKeyDown(KeyEvent("f", ctrlKey = true, metaKey = true))).toBe(true)
            expect(macWindow.isFullscreen()).toBe(false)
            expect(macFrag.isFullscreen()).toBe(false)

            // Overlay Escape binding with enabled predicate takes precedence over system Escape exit
            macField.isFocused = false
            var overlayOpen = true
            macFrag.shortcuts.register(
                KeyShortcutBinding(
                    id = "dismiss-popover",
                    shortcut = KeyShortcut.bare("Escape"),
                    enabled = { overlayOpen }
                ) {
                    overlayOpen = false
                    true
                }
            )
            expect(macWindow.dispatchShortcutKeyDown(KeyEvent("f", fnKey = true))).toBe(true)
            expect(macWindow.isFullscreen()).toBe(true)

            // First Escape dismisses overlay without exiting fullscreen
            expect(macWindow.dispatchShortcutKeyDown(KeyEvent("Escape"))).toBe(true)
            expect(overlayOpen).toBe(false)
            expect(macWindow.isFullscreen()).toBe(true)

            // Second Escape exits fullscreen
            expect(macWindow.dispatchShortcutKeyDown(KeyEvent("Escape"))).toBe(true)
            expect(macWindow.isFullscreen()).toBe(false)
        }
    }
}
