package com.nexustools.genericui.component.fragment.helper

import com.nexustools.genericui.component.action.styled.StyledButton
import com.nexustools.genericui.component.form.TextField
import com.nexustools.genericui.component.fragment.Fragment
import com.nexustools.genericui.component.layout.Container
import com.nexustools.genericui.component.shell.Menu
import com.nexustools.genericui.component.shell.MenuBar
import com.nexustools.genericui.component.shell.MenuItem
import com.nexustools.genericui.component.shell.Window
import com.nexustools.genericui.core.NativeFactory
import com.nexustools.genericui.core.NativeImpl
import com.nexustools.genericui.enums.bootstrap.TextAlignment
import com.nexustools.genericui.enums.form.TextFieldClearButtonMode
import com.nexustools.genericui.enums.form.TextInputType
import com.nexustools.genericui.enums.system.BackendTarget
import com.nexustools.genericui.enums.ui.ThemeMode
import com.nexustools.genericui.enums.window.DisplayCutoutMode
import com.nexustools.genericui.enums.window.WindowState
import com.nexustools.genericui.event.InputFocusManager
import com.nexustools.genericui.event.KeyEvent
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
import com.nexustools.genericui.style.css.ComponentStyle
import com.nexustools.genericui.style.css.ComputedStyle
import com.nexustools.genericui.style.css.CssLength
import com.nexustools.genericui.style.css.CssShadow
import com.nexustools.genericui.style.css.CssShadowList
import com.nexustools.genericui.style.css.StyledVisualSpec
import com.nexustools.genericui.style.theme.ThemeConfig
import com.nexustools.genericui.window.TitleBar
import com.nexustools.genericui.window.WindowConfiguration
import com.nexustools.knode.jest.dsl.JestSuite
import com.nexustools.knode.jest.dsl.JestSuiteNode
import com.nexustools.knode.jest.dsl.jestSuite

private class CompactSampleTabFragment(title: String) : Fragment() {
    init {
        pageTitle = title
    }
}

private open class CompactStubNativeImpl(
    override val componentClassPrefix: String = "stub"
) : NativeImpl<Any> {
    override val nativeWidget: Any = Any()
    override var isDisposed: Boolean = false
    private var cls: String = ""
    private var visible: Boolean = true
    private var enabled: Boolean = true
    private var focused: Boolean = false
    private var tooltip: String? = null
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
    override fun setFocusedState(focused: Boolean) { this.focused = focused }
    override fun isFocusedState(): Boolean = focused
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

private open class CompactFakeContainerNativeImpl(prefix: String) : CompactStubNativeImpl(prefix), ContainerNativeImpl<Any> {
    override fun addChildNative(childImpl: NativeImpl<*>, index: Int) {}
    override fun removeChildNative(childImpl: NativeImpl<*>) {}
    override fun clearChildrenNative() {}
}

private class CompactFakeStyledTextInputNativeImpl : CompactStubNativeImpl("styled-textfield"), StyledTextInputNativeImpl<Any> {
    private var value: String = ""
    private var placeholder: String = ""
    private var label: String? = null
    var lastInputType: TextInputType = TextInputType.TEXT
    var lastClearButtonMode: TextFieldClearButtonMode = TextFieldClearButtonMode.NEVER
    var lastSelectAllOnFocus: Boolean = false
    var onFocusChangedListener: ((Boolean) -> Unit)? = null
    private var base: StyledVisualSpec = StyledVisualSpec()
    private var hover: StyledVisualSpec? = null
    private var focus: StyledVisualSpec? = null
    private var active: StyledVisualSpec? = null
    private var disabled: StyledVisualSpec? = null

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
    override fun setInputType(type: TextInputType) { lastInputType = type }
    override fun setClearButtonMode(mode: TextFieldClearButtonMode) { lastClearButtonMode = mode }
    override fun setSelectAllOnFocus(selectAll: Boolean) { lastSelectAllOnFocus = selectAll }
    override fun setOnFocusChanged(listener: ((Boolean) -> Unit)?) { onFocusChangedListener = listener }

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

    fun simulateNativeFocus(focused: Boolean) {
        setFocusedState(focused)
        onFocusChangedListener?.invoke(focused)
    }
}

private class CompactFakeWindowNativeImpl(
    private val initialSize: Size = Size(390, 844)
) : CompactFakeContainerNativeImpl("window"), WindowNativeImpl<Any> {
    override val supportsCustomTitleBar: Boolean = false
    override val supportsEmbeddedMenuBarInTitleBar: Boolean = false
    override val supportsMultiWindow: Boolean = false
    var suppressedMobileMenuBarNavbar: Boolean = false
    private var title: String = "Test"
    private var size: Size = initialSize
    private var state: WindowState = WindowState.NORMAL
    private var fullscreen: Boolean = false
    override fun setTitle(title: String) { this.title = title }
    override fun getTitle(): String = title
    override fun setWindowSize(size: Size) { this.size = size }
    override fun getWindowSize(): Size = size
    override fun setWindowState(state: WindowState) { this.state = state }
    override fun getWindowState(): WindowState = state
    override fun setFullscreen(fullscreen: Boolean, cutoutMode: DisplayCutoutMode) { this.fullscreen = fullscreen }
    override fun isFullscreen(): Boolean = fullscreen
    override fun applyTitleBarInstructions(titleBar: TitleBar?) {}
    override fun setMenuBarNative(menuBarImpl: MenuBarNativeImpl<*>?) {}
    override fun setSuppressMobileMenuBarNavbar(suppress: Boolean) { suppressedMobileMenuBarNavbar = suppress }
    override fun setNavBarNative(navBarImpl: NativeImpl<*>?) {}
    override fun setBottomNavigationBarNative(bottomNavImpl: NativeImpl<*>?) {}
    override fun showWindow() {}
    override fun closeWindow() {}
    override fun setOnWindowResize(listener: ((WindowConfiguration) -> Unit)?) {}
    override fun setOnWindowFocusChanged(listener: ((Boolean) -> Unit)?) {}
    override fun setOnWindowCloseRequested(listener: (() -> Boolean)?) {}
}

private class CompactFakeNativeFactory(
    override val backendTarget: BackendTarget = BackendTarget.IOS,
    private val initialWindowSize: Size = Size(390, 844)
) : NativeFactory {
    val windows = mutableListOf<CompactFakeWindowNativeImpl>()
    val textInputs = mutableListOf<CompactFakeStyledTextInputNativeImpl>()

    private fun unsupported(): Nothing = throw UnsupportedOperationException("Unused in TabbedFragmentCompactChromeConfigTest")

    override fun createApplication(): ApplicationNativeImpl<*> = object : ApplicationNativeImpl<Any> {
        override val nativeApplication: Any = Any()
        override var isDisposed: Boolean = false
        private var mode = ThemeMode.AUTO
        override fun dispose() { isDisposed = true }
        override fun setThemeMode(mode: ThemeMode) { this.mode = mode }
        override fun getThemeMode(): ThemeMode = mode
        override fun addStyleSheet(styleSheet: com.nexustools.genericui.style.css.PrecompiledStyleSheet) {}
        override fun removeStyleSheet(styleSheet: com.nexustools.genericui.style.css.PrecompiledStyleSheet) {}
        override fun setThemeConfig(config: ThemeConfig) {}
        override fun runEventLoop(onStarted: () -> Unit) { onStarted() }
        override fun exitApplication(exitCode: Int) {}
    }

    override fun createWindow(): WindowNativeImpl<*> = CompactFakeWindowNativeImpl(initialWindowSize).also { windows.add(it) }
    override fun createMenuBar(): MenuBarNativeImpl<*> = object : CompactFakeContainerNativeImpl("menubar"), MenuBarNativeImpl<Any> {}
    override fun createMenu(): MenuNativeImpl<*> = object : CompactFakeContainerNativeImpl("menu"), MenuNativeImpl<Any> {
        private var lbl = ""
        override fun setLabel(label: String) { lbl = label }
        override fun getLabel(): String = lbl
    }
    override fun createMenuItem(checkable: Boolean, radio: Boolean): MenuItemNativeImpl<*> = object : CompactStubNativeImpl("menuitem"), MenuItemNativeImpl<Any> {
        private var lbl = ""
        override fun setLabel(label: String) { lbl = label }
        override fun getLabel(): String = lbl
        override fun setIcon(icon: String?) {}
        override fun getIcon(): String? = null
        override fun setShortcut(shortcut: com.nexustools.genericui.event.KeyShortcut?) {}
        override fun getShortcut(): com.nexustools.genericui.event.KeyShortcut? = null
        override fun setChecked(checked: Boolean) {}
        override fun isChecked(): Boolean = false
    }
    override fun createContextMenu(): ContextMenuNativeImpl<*> = object : CompactFakeContainerNativeImpl("ctx"), ContextMenuNativeImpl<Any> {
        override fun showAt(anchor: NativeImpl<*>?, x: Int, y: Int) {}
        override fun hide() {}
    }
    override fun createDockWorkspace(): DockWorkspaceNativeImpl<*> = unsupported()
    override fun createDockArea(): DockAreaNativeImpl<*> = unsupported()
    override fun createDockGroup(): DockGroupNativeImpl<*> = unsupported()
    override fun createDockPanel(): DockPanelNativeImpl<*> = unsupported()
    override fun createDockWindow(): DockWindowNativeImpl<*> = unsupported()
    override fun createToolPalette(): ToolPaletteNativeImpl<*> = unsupported()
    override fun createContainer(classPrefix: String): ContainerNativeImpl<*> = CompactFakeContainerNativeImpl(classPrefix)
    override fun createStyledContainer(classPrefix: String, tagName: String): StyledContainerNativeImpl<*> =
        object : CompactFakeContainerNativeImpl(classPrefix), StyledContainerNativeImpl<Any> {
            private var v = StyledVisualSpec()
            override fun setStyledVisuals(visuals: StyledVisualSpec) { v = visuals }
            override fun getStyledVisuals(): StyledVisualSpec = v
        }
    override fun createStyledComponent(classPrefix: String, tagName: String): StyledComponentNativeImpl<*> =
        object : CompactStubNativeImpl(classPrefix), StyledComponentNativeImpl<Any> {
            private var v = StyledVisualSpec()
            override fun setStyledVisuals(visuals: StyledVisualSpec) { v = visuals }
            override fun getStyledVisuals(): StyledVisualSpec = v
            override fun setHoverVisuals(visuals: StyledVisualSpec?) {}
            override fun getHoverVisuals(): StyledVisualSpec? = null
            override fun setFocusVisuals(visuals: StyledVisualSpec?) {}
            override fun getFocusVisuals(): StyledVisualSpec? = null
            override fun setActiveVisuals(visuals: StyledVisualSpec?) {}
            override fun getActiveVisuals(): StyledVisualSpec? = null
            override fun setDisabledVisuals(visuals: StyledVisualSpec?) {}
            override fun getDisabledVisuals(): StyledVisualSpec? = null
        }
    override fun createBookContainer(): BookContainerNativeImpl<*> = unsupported()
    override fun createScrollView(): ScrollViewNativeImpl<*> = object : CompactFakeContainerNativeImpl("scroll"), ScrollViewNativeImpl<Any> {
        override fun scrollToBottom() {}
    }
    override fun createDivider(): DividerNativeImpl<*> = object : CompactStubNativeImpl("divider"), DividerNativeImpl<Any> {}
    override fun createText(tagName: String, classPrefix: String): TextNativeImpl<*> = object : CompactStubNativeImpl("text"), TextNativeImpl<Any> {
        private var t = ""
        private var m: Int? = null
        override fun setText(text: String) { t = text }
        override fun getText(): String = t
        override fun setMaxLines(maxLines: Int?) { m = maxLines }
        override fun getMaxLines(): Int? = m
    }
    override fun createMarkdownView(): MarkdownViewNativeImpl<*> = unsupported()
    override fun createImage(): ImageNativeImpl<*> = object : CompactStubNativeImpl("img"), ImageNativeImpl<Any> {
        private var src: String? = null
        private var ph: String? = null
        private var fit = com.nexustools.genericui.enums.ui.ObjectFit.CONTAIN
        private var tint = ImageTintMode.NONE
        override fun setSourceUrl(url: String?) { src = url }
        override fun getSourceUrl(): String? = src
        override fun setPlaceholderUrl(url: String?) { ph = url }
        override fun getPlaceholderUrl(): String? = ph
        override fun setFallbackText(fallback: String?) {}
        override fun setObjectFit(fit: com.nexustools.genericui.enums.ui.ObjectFit) { this.fit = fit }
        override fun getObjectFit(): com.nexustools.genericui.enums.ui.ObjectFit = fit
        override fun setTintMode(mode: ImageTintMode) { tint = mode }
        override fun getTintMode(): ImageTintMode = tint
    }
    override fun createTable(): TableNativeImpl<*> = unsupported()
    override fun createButton(classPrefix: String): ButtonNativeImpl<*> = object : CompactStubNativeImpl(classPrefix), ButtonNativeImpl<Any> {
        private var t = ""
        private var ic: String? = null
        override fun setText(text: String) { t = text }
        override fun getText(): String = t
        override fun setIcon(icon: String?) { ic = icon }
        override fun getIcon(): String? = ic
    }
    override fun createStyledButton(classPrefix: String): StyledButtonNativeImpl<*> = object : CompactStubNativeImpl(classPrefix), StyledButtonNativeImpl<Any> {
        private var t = ""
        private var ic: String? = null
        private var base = StyledVisualSpec()
        override fun setText(text: String) { t = text }
        override fun getText(): String = t
        override fun setIcon(icon: String?) { ic = icon }
        override fun getIcon(): String? = ic
        override fun setBaseVisuals(visuals: StyledVisualSpec) { base = visuals }
        override fun getBaseVisuals(): StyledVisualSpec = base
        override fun setHoverVisuals(visuals: StyledVisualSpec?) {}
        override fun getHoverVisuals(): StyledVisualSpec? = null
        override fun setFocusVisuals(visuals: StyledVisualSpec?) {}
        override fun getFocusVisuals(): StyledVisualSpec? = null
        override fun setActiveVisuals(visuals: StyledVisualSpec?) {}
        override fun getActiveVisuals(): StyledVisualSpec? = null
        override fun setDisabledVisuals(visuals: StyledVisualSpec?) {}
        override fun getDisabledVisuals(): StyledVisualSpec? = null
    }
    override fun createTextInput(multiline: Boolean): TextInputNativeImpl<*> = CompactFakeStyledTextInputNativeImpl().also { textInputs.add(it) }
    override fun createStyledTextInput(multiline: Boolean, classPrefix: String): StyledTextInputNativeImpl<*> =
        CompactFakeStyledTextInputNativeImpl().also { textInputs.add(it) }
    override fun createDropdown(): DropdownNativeImpl<*> = unsupported()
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
    override fun createNetworkMonitor(): NetworkMonitorNativeImpl = unsupported()
}

@JestSuite
val tabbedFragmentCompactChromeConfigSuite: JestSuiteNode = jestSuite("TabbedFragmentCompactChromeConfigTest") {

    it("TextField syncs inputType, clearButtonMode, selectAllOnFocus, and onFocusChanged without double-firing") {
        InputFocusManager.reset()
        val factory = CompactFakeNativeFactory()
        val window = Window("TextField Traits Test")
        val events = mutableListOf<Boolean>()
        val field = TextField(value = "Hello", placeholder = "Title").apply {
            inputType = TextInputType.TITLE
            clearButtonMode = TextFieldClearButtonMode.WHILE_EDITING
            selectAllOnFocus = true
            onFocusChanged = { events.add(it) }
        }
        window.setContent(Container().apply { addChild(field) })
        window.show(factory)

        val nativeInput = factory.textInputs.single()
        expect(nativeInput.lastInputType).toEqual(TextInputType.TITLE)
        expect(nativeInput.lastClearButtonMode).toEqual(TextFieldClearButtonMode.WHILE_EDITING)
        expect(nativeInput.lastSelectAllOnFocus).toBe(true)

        // Native focus gain updates InputFocusManager and fires onFocusChanged once
        nativeInput.simulateNativeFocus(true)
        expect(events).toEqual(listOf(true))
        expect(InputFocusManager.focusedComponent === field).toBe(true)

        // Repeated programmatic set does not double-fire
        field.isFocused = true
        expect(events).toEqual(listOf(true))

        // Native blur updates InputFocusManager and fires onFocusChanged(false)
        nativeInput.simulateNativeFocus(false)
        expect(events).toEqual(listOf(true, false))
        expect(InputFocusManager.focusedComponent).toBeNull()

        window.dispose()
        InputFocusManager.reset()
    }

    it("StyledVisualSpec detects spread-only focus rings and preserves override semantics") {
        val focusComputed = ComputedStyle(
            boxShadow = CssShadowList.of(
                CssShadow.px(0f, 0f, blurRadius = 0f, spreadRadius = 4f, color = RgbaColor(13, 110, 253, 89))
            )
        )
        val focusSpec = StyledVisualSpec.fromComputedStyle(focusComputed)
        expect(focusSpec).toBeNotNull()
        expect(focusSpec!!.boxShadowIsSpreadOnlyRing).toBe(true)

        val blurredShadowSpec = StyledVisualSpec.fromComputedStyle(
            ComputedStyle(
                boxShadow = CssShadowList.of(
                    CssShadow.px(0f, 4f, blurRadius = 12f, spreadRadius = 0f, color = RgbaColor(0, 0, 0, 64))
                )
            )
        )!!
        expect(blurredShadowSpec.boxShadowIsSpreadOnlyRing).toBe(false)

        val mergedWithColorOverride = focusSpec.mergeWith(StyledVisualSpec(boxShadowColor = RgbaColor(255, 0, 0, 128)))
        expect(mergedWithColorOverride.boxShadowIsSpreadOnlyRing).toBe(false)

        val mergedUnrelatedOverride = focusSpec.mergeWith(StyledVisualSpec(opacity = 0.8f))
        expect(mergedUnrelatedOverride.boxShadowIsSpreadOnlyRing).toBe(true)

        val clearedByInlineNone = StyledVisualSpec.fromComponentAndComputed(
            componentStyle = ComponentStyle().apply { boxShadow = CssShadowList.NONE },
            computedStyle = focusComputed
        )
        expect(clearedByInlineNone.boxShadowColor).toBeNull()
        expect(clearedByInlineNone.boxShadowIsSpreadOnlyRing).toBe(false)
    }

    it("TabbedFragment built-in EDITABLE_TITLE, compressed MenuBar, and suppressMobileMenuBarNavbar work together") {
        val factory = CompactFakeNativeFactory(BackendTarget.IOS, Size(390, 844))
        val window = Window("Notepad")
        val menuBar = MenuBar().apply {
            addMenu(Menu("File").apply {
                addItem("New Note")
                addItem(MenuItem("Quit").apply { omitOnCompactMobile = true })
            })
        }

        val tabbed = TabbedFragment(
            config = TabbedFragmentConfig(
                chromeMode = TabbedChromeMode.HYBRID,
                chromeStyle = TabbedChromeStyle.CHROMIUM,
                mobileBreakpointWidthPx = 720,
                compactBarConfig = CompactChromeBarConfig(
                    primaryField = CompactPrimaryFieldConfig(
                        mode = CompactPrimaryFieldMode.EDITABLE_TITLE,
                        placeholder = "Note Title",
                        inputType = TextInputType.TITLE,
                        clearButtonMode = TextFieldClearButtonMode.WHILE_EDITING,
                        selectAllOnFocus = true,
                        centerTextWhenUnfocused = true
                    ),
                    compressMenuBar = true,
                    menuBarPosition = CompactMenuBarPosition.AUTO,
                    defaultTabIconDataUrl = "",
                    overviewTitleSingular = "1 Note",
                    overviewTitlePluralFormat = "%d Notes",
                    overviewNewTabLabel = "+ New Note",
                    overviewDoneLabel = "Finish"
                )
            )
        )
        tabbed.setMenuBar(menuBar)
        tabbed.openTab("n1", "Untitled Note") { CompactSampleTabFragment("Untitled Note") }
        tabbed.openTab("n2", "Shopping List", selectImmediately = false) { CompactSampleTabFragment("Shopping List") }

        window.setFragment(tabbed)
        window.show(factory)
        tabbed.updateViewportSize(390, 844)

        val winImpl = factory.windows.single()
        expect(tabbed.isCompactHybridChromeActive).toBe(true)
        expect(winImpl.suppressedMobileMenuBarNavbar).toBe(true)
        expect(tabbed.compactMenuBarButton.isVisible).toBe(true)
        expect(tabbed.compactPrimaryField.value).toEqual("Untitled Note")
        expect(tabbed.compactPrimaryField.style.textAlign).toEqual(TextAlignment.CENTER)
        expect(tabbed.compactEditCancelButton.isVisible).toBe(false)

        // Focus built-in primary field: left-align, hide flanking buttons, show cancel button
        val nativePrimaryField = factory.textInputs.single()
        nativePrimaryField.simulateNativeFocus(true)
        expect(tabbed.isCompactChromeEditingActive).toBe(true)
        expect(tabbed.compactPrimaryField.style.textAlign).toEqual(TextAlignment.START)
        expect(tabbed.compactMenuBarButton.isVisible).toBe(false)
        expect(tabbed.compactTabSelectorButton.isVisible).toBe(false)
        expect(tabbed.compactEditCancelButton.isVisible).toBe(true)

        // Canceling restores title and flanking buttons
        tabbed.compactPrimaryField.value = "Discarded Draft"
        tabbed.compactEditCancelButton.triggerClick()
        expect(tabbed.isCompactChromeEditingActive).toBe(false)
        expect(tabbed.compactPrimaryField.value).toEqual("Untitled Note")
        expect(tabbed.compactMenuBarButton.isVisible).toBe(true)
        expect(tabbed.compactTabSelectorButton.isVisible).toBe(true)
        expect(tabbed.compactEditCancelButton.isVisible).toBe(false)

        // Submitting commits new title
        nativePrimaryField.simulateNativeFocus(true)
        tabbed.compactPrimaryField.value = "Meeting Notes"
        tabbed.compactPrimaryField.onSubmit?.invoke("Meeting Notes")
        expect(tabbed.activeTabSpec?.title).toEqual("Meeting Notes")
        expect(tabbed.compactPrimaryField.value).toEqual("Meeting Notes")
        expect(tabbed.isCompactChromeEditingActive).toBe(false)

        // Triggering menu button rebuilds compactMenuBarContextMenu via onBeforeShow
        tabbed.compactMenuBarButton.triggerClick()
        expect(tabbed.compactMenuBarContextMenu.children.size).toEqual(1)
        val fileSection = tabbed.compactMenuBarContextMenu.children[0] as Menu
        expect(fileSection.children.size).toEqual(1)
        expect((fileSection.children[0] as MenuItem).getLabel()).toEqual("New Note")

        // Overview uses customized labels, dismisses compact focus, and keeps bottom chrome anchored below overview
        expect(tabbed.children.indexOf(tabbed.compactChromeBarContainer) > tabbed.children.indexOf(tabbed.mobileTabOverviewContainer)).toBe(true)
        expect(tabbed.children.indexOf(tabbed.compactChromeBarContainer) > tabbed.children.indexOf(tabbed.stageContainer)).toBe(true)
        nativePrimaryField.simulateNativeFocus(true)
        expect(tabbed.isCompactChromeEditingActive).toBe(true)
        tabbed.openMobileTabOverview()
        expect(tabbed.isMobileTabOverviewOpen).toBe(true)
        expect(tabbed.compactPrimaryField.isFocused).toBe(false)
        expect(tabbed.isCompactChromeEditingActive).toBe(false)
        expect(tabbed.children.indexOf(tabbed.compactChromeBarContainer) > tabbed.children.indexOf(tabbed.mobileTabOverviewContainer)).toBe(true)

        // Expanding to desktop width disables suppressMobileMenuBarNavbar
        tabbed.updateViewportSize(1024, 768)
        expect(tabbed.isCompactHybridChromeActive).toBe(false)
        expect(winImpl.suppressedMobileMenuBarNavbar).toBe(false)

        window.dispose()
    }

    it("TabbedFragment setCompactChromeEditing works with custom center components") {
        val tabbed = TabbedFragment(
            config = TabbedFragmentConfig(
                chromeMode = TabbedChromeMode.HYBRID,
                compactChromePlacement = CompactChromePlacement.BOTTOM,
                compactBarConfig = CompactChromeBarConfig(hideFlankingActionsWhenPrimaryFieldFocused = true)
            )
        )
        val customLeading = StyledButton("Back")
        val customCenter = StyledButton("Custom Omnibox")
        var cancelled = 0
        tabbed.setCompactTabNavbar(leading = customLeading, center = customCenter)
        tabbed.updateViewportSize(390, 844)

        expect(tabbed.compactEditCancelButton.isVisible).toBe(false)
        tabbed.setCompactChromeEditing(true) { cancelled++ }
        expect(tabbed.isCompactChromeEditingActive).toBe(true)
        expect(tabbed.compactEditCancelButton.isVisible).toBe(true)
        expect(tabbed.compactTabSelectorButton.isVisible).toBe(false)

        tabbed.compactEditCancelButton.triggerClick()
        expect(cancelled).toEqual(1)
        expect(tabbed.isCompactChromeEditingActive).toBe(false)
        expect(tabbed.compactEditCancelButton.isVisible).toBe(false)
        expect(tabbed.compactTabSelectorButton.isVisible).toBe(true)
    }
}
