package com.nexustools.genericui.style

import com.nexustools.genericui.component.action.Button
import com.nexustools.genericui.component.composite.Composite
import com.nexustools.genericui.component.content.ImageView
import com.nexustools.genericui.component.dialog.DialogWindow
import com.nexustools.genericui.component.form.styled.StyledTextField
import com.nexustools.genericui.component.layout.Container
import com.nexustools.genericui.component.layout.styled.StyledContainer
import com.nexustools.genericui.component.shell.Application
import com.nexustools.genericui.component.shell.Window
import com.nexustools.genericui.component.surface.styled.StyledComponent
import com.nexustools.genericui.component.tabs.Tab
import com.nexustools.genericui.component.typography.Badge
import com.nexustools.genericui.core.AbstractComponent
import com.nexustools.genericui.core.GenericUI
import com.nexustools.genericui.core.NativeFactory
import com.nexustools.genericui.core.NativeImpl
import com.nexustools.genericui.enums.bootstrap.BootstrapType
import com.nexustools.genericui.enums.dialog.DialogPresentationStyle
import com.nexustools.genericui.enums.system.BackendTarget
import com.nexustools.genericui.enums.ui.ObjectFit
import com.nexustools.genericui.enums.ui.ThemeMode
import com.nexustools.genericui.enums.window.DisplayCutoutMode
import com.nexustools.genericui.enums.window.WindowState
import com.nexustools.genericui.event.KeyEvent
import com.nexustools.genericui.event.PointerEvent
import com.nexustools.genericui.event.WheelEvent
import com.nexustools.genericui.geometry.Rect
import com.nexustools.genericui.geometry.Size
import com.nexustools.genericui.image.ImageBuffer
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
import com.nexustools.genericui.style.color.ImageTintMode
import com.nexustools.genericui.style.color.RgbaColor
import com.nexustools.genericui.style.css.CompiledStyleRule
import com.nexustools.genericui.style.css.ComputedStyle
import com.nexustools.genericui.style.css.CssFilter
import com.nexustools.genericui.style.css.CssStyleSheet
import com.nexustools.genericui.style.css.PrecompiledStyleSheet
import com.nexustools.genericui.style.css.StyledVisualSpec
import com.nexustools.genericui.style.theme.SystemThemeDetector
import com.nexustools.genericui.style.theme.ThemeConfig
import com.nexustools.genericui.style.theme.ThemeStyleSheetRegistry
import com.nexustools.genericui.window.TitleBar
import com.nexustools.genericui.window.WindowConfiguration
import com.nexustools.knode.jest.dsl.JestSuite
import com.nexustools.knode.jest.dsl.JestSuiteNode
import com.nexustools.knode.jest.dsl.jestSuite

private open class ThemeTestNativeImpl(prefix: String) : NativeImpl<Any> {
    override val nativeWidget: Any = prefix
    override val componentClassPrefix: String = prefix
    override var isDisposed: Boolean = false
    var themeChangedCalls: Int = 0
    private var className: String = ""
    private var visible: Boolean = true
    private var enabled: Boolean = true
    private var tooltip: String? = null
    private val attributes = linkedMapOf<String, String>()

    override fun onThemeChanged() {
        themeChangedCalls++
    }

    override fun dispose() {
        isDisposed = true
    }

    override fun setClass(className: String) {
        this.className = className
    }

    override fun getClass(): String = className
    override fun addClass(className: String) {}
    override fun removeClass(className: String) {}
    override fun hasClass(className: String): Boolean = false
    override fun setVisible(visible: Boolean) {
        this.visible = visible
    }

    override fun isVisible(): Boolean = visible
    override fun setEnabled(enabled: Boolean) {
        this.enabled = enabled
    }

    override fun isEnabled(): Boolean = enabled
    override fun setTooltipText(tooltip: String?) {
        this.tooltip = tooltip
    }

    override fun getTooltipText(): String? = tooltip
    override fun setAttribute(name: String, value: String?) {
        if (value == null) attributes.remove(name) else attributes[name] = value
    }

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

private class ThemeTestApplicationNativeImpl : ApplicationNativeImpl<Any> {
    override val nativeApplication: Any = "ThemeTestApp"
    override var isDisposed: Boolean = false
    private var mode: ThemeMode = ThemeMode.LIGHT
    private var config: ThemeConfig = ThemeConfig.DEFAULT

    override fun dispose() {
        isDisposed = true
    }

    override fun setThemeMode(mode: ThemeMode) {
        this.mode = mode
    }

    override fun getThemeMode(): ThemeMode = mode
    override fun setThemeConfig(config: ThemeConfig) {
        this.config = config
    }

    override fun getThemeConfig(): ThemeConfig = config
    override fun runEventLoop(onStarted: () -> Unit) {
        onStarted()
    }

    override fun exitApplication(exitCode: Int) {}
}

private class ThemeTestWindowNativeImpl : ThemeTestNativeImpl("window"), WindowNativeImpl<Any> {
    private var title: String = ""
    private var size: Size = Size(1280, 800)
    private var state: WindowState = WindowState.NORMAL
    private var fullscreen: Boolean = false
    override val supportsCustomTitleBar: Boolean = false
    override val supportsEmbeddedMenuBarInTitleBar: Boolean = false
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
    override fun setFullscreen(fullscreen: Boolean, cutoutMode: DisplayCutoutMode) { this.fullscreen = fullscreen }
    override fun isFullscreen(): Boolean = fullscreen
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

private class ThemeTestContainerNativeImpl(prefix: String) : ThemeTestNativeImpl(prefix), ContainerNativeImpl<Any> {
    override fun addChildNative(childImpl: NativeImpl<*>, index: Int) {}
    override fun removeChildNative(childImpl: NativeImpl<*>) {}
    override fun clearChildrenNative() {}
}

private class ThemeTestStyledContainerNativeImpl(prefix: String) :
    ThemeTestNativeImpl(prefix),
    StyledContainerNativeImpl<Any> {
    private var visuals: StyledVisualSpec = StyledVisualSpec()
    override fun addChildNative(childImpl: NativeImpl<*>, index: Int) {}
    override fun removeChildNative(childImpl: NativeImpl<*>) {}
    override fun clearChildrenNative() {}
    override fun setStyledVisuals(visuals: StyledVisualSpec) { this.visuals = visuals }
    override fun getStyledVisuals(): StyledVisualSpec = visuals
}

private class ThemeTestStyledComponentNativeImpl(prefix: String) :
    ThemeTestNativeImpl(prefix),
    StyledComponentNativeImpl<Any> {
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

private class ThemeTestButtonNativeImpl(prefix: String) : ThemeTestNativeImpl(prefix), ButtonNativeImpl<Any> {
    private var text: String = ""
    private var icon: String? = null
    override fun setText(text: String) { this.text = text }
    override fun getText(): String = text
    override fun setIcon(icon: String?) { this.icon = icon }
    override fun getIcon(): String? = icon
}

private class ThemeTestImageNativeImpl : ThemeTestNativeImpl("img"), ImageNativeImpl<Any> {
    private var sourceUrl: String? = null
    private var fallback: String? = null
    private var fit: ObjectFit = ObjectFit.CONTAIN
    private var tintMode: ImageTintMode = ImageTintMode.NONE
    private var tintColor: RgbaColor? = null
    private var filter: CssFilter? = null
    override fun setSourceUrl(url: String?) { sourceUrl = url }
    override fun getSourceUrl(): String? = sourceUrl
    override fun setFallbackText(fallback: String?) { this.fallback = fallback }
    override fun setObjectFit(fit: ObjectFit) { this.fit = fit }
    override fun getObjectFit(): ObjectFit = fit
    override fun setTintMode(mode: ImageTintMode) { tintMode = mode }
    override fun getTintMode(): ImageTintMode = tintMode
    override fun setTintColor(color: RgbaColor?) { tintColor = color }
    override fun getTintColor(): RgbaColor? = tintColor
    override fun setCssFilter(filter: CssFilter?) { this.filter = filter }
    override fun getCssFilter(): CssFilter? = filter
}

private class ThemeTestTextNativeImpl(prefix: String) : ThemeTestNativeImpl(prefix), TextNativeImpl<Any> {
    private var text: String = ""
    private var maxLines: Int? = null
    override fun setText(text: String) { this.text = text }
    override fun getText(): String = text
    override fun setMaxLines(maxLines: Int?) { this.maxLines = maxLines }
    override fun getMaxLines(): Int? = maxLines
}

private class ThemeTestTabNativeImpl : ThemeTestNativeImpl("tab"), TabNativeImpl<Any> {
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

private class ThemeTestStyledTextInputNativeImpl(prefix: String) :
    ThemeTestNativeImpl(prefix),
    StyledTextInputNativeImpl<Any> {
    private var value: String = ""
    private var placeholder: String = ""
    private var label: String? = null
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

private class ThemeTestDialogWindowNativeImpl : ThemeTestNativeImpl("dialog"), DialogWindowNativeImpl<Any> {
    private var title: String = ""
    private var presentationStyle: DialogPresentationStyle = DialogPresentationStyle.MODAL_CENTERED
    private var onClosed: (() -> Unit)? = null
    override fun addChildNative(childImpl: NativeImpl<*>, index: Int) {}
    override fun removeChildNative(childImpl: NativeImpl<*>) {}
    override fun clearChildrenNative() {}
    override fun setTitle(title: String) { this.title = title }
    override fun getTitle(): String = title
    override fun setPresentationStyle(style: DialogPresentationStyle) { presentationStyle = style }
    override fun getPresentationStyle(): DialogPresentationStyle = presentationStyle
    override fun setModal(modal: Boolean) {}
    override fun setFullscreen(fullscreen: Boolean) {}
    override fun setClosable(closable: Boolean) {}
    override fun setDismissOnBackdropClick(dismissOnBackdropClick: Boolean) {}
    override fun showDialog(ownerWindow: WindowNativeImpl<*>?) {}
    override fun closeDialog() { onClosed?.invoke() }
    override fun setOnDialogClosed(listener: (() -> Unit)?) { onClosed = listener }
}

private class ThemeTestNativeFactory : NativeFactory {
    private fun unsupported(): Nothing = throw UnsupportedOperationException("Unused in ThemePropagationAndNativeThemeChangedTest")
    override val backendTarget: BackendTarget = BackendTarget.Swing
    val createdImpls = mutableListOf<ThemeTestNativeImpl>()

    private fun <T : ThemeTestNativeImpl> track(impl: T): T {
        createdImpls.add(impl)
        return impl
    }

    override fun createApplication(): ApplicationNativeImpl<*> = ThemeTestApplicationNativeImpl()
    override fun createWindow(): WindowNativeImpl<*> = track(ThemeTestWindowNativeImpl())
    override fun createMenuBar(): MenuBarNativeImpl<*> = unsupported()
    override fun createMenu(): MenuNativeImpl<*> = unsupported()
    override fun createMenuItem(checkable: Boolean, radio: Boolean): MenuItemNativeImpl<*> = unsupported()
    override fun createContextMenu(): ContextMenuNativeImpl<*> = unsupported()
    override fun createDockWorkspace(): DockWorkspaceNativeImpl<*> = unsupported()
    override fun createDockArea(): DockAreaNativeImpl<*> = unsupported()
    override fun createDockGroup(): DockGroupNativeImpl<*> = unsupported()
    override fun createDockPanel(): DockPanelNativeImpl<*> = unsupported()
    override fun createDockWindow(): DockWindowNativeImpl<*> = unsupported()
    override fun createToolPalette(): ToolPaletteNativeImpl<*> = unsupported()
    override fun createContainer(classPrefix: String): ContainerNativeImpl<*> = track(ThemeTestContainerNativeImpl(classPrefix))
    override fun createStyledContainer(classPrefix: String, tagName: String): StyledContainerNativeImpl<*> =
        track(ThemeTestStyledContainerNativeImpl(classPrefix))
    override fun createStyledComponent(classPrefix: String, tagName: String): StyledComponentNativeImpl<*> =
        track(ThemeTestStyledComponentNativeImpl(classPrefix))
    override fun createBookContainer(): BookContainerNativeImpl<*> = unsupported()
    override fun createScrollView(): ScrollViewNativeImpl<*> = unsupported()
    override fun createDivider(): DividerNativeImpl<*> = unsupported()
    override fun createText(tagName: String, classPrefix: String): TextNativeImpl<*> = track(ThemeTestTextNativeImpl(classPrefix))
    override fun createMarkdownView(): MarkdownViewNativeImpl<*> = unsupported()
    override fun createImage(): ImageNativeImpl<*> = track(ThemeTestImageNativeImpl())
    override fun createTable(): TableNativeImpl<*> = unsupported()
    override fun createButton(classPrefix: String): ButtonNativeImpl<*> = track(ThemeTestButtonNativeImpl(classPrefix))
    override fun createStyledButton(classPrefix: String): StyledButtonNativeImpl<*> = unsupported()
    override fun createDropdown(): DropdownNativeImpl<*> = unsupported()
    override fun createTextInput(multiline: Boolean): TextInputNativeImpl<*> = unsupported()
    override fun createStyledTextInput(multiline: Boolean, classPrefix: String): StyledTextInputNativeImpl<*> =
        track(ThemeTestStyledTextInputNativeImpl(classPrefix))
    override fun createSelect(editable: Boolean): SelectNativeImpl<*> = unsupported()
    override fun createCheckbox(switchStyle: Boolean, radioStyle: Boolean): CheckboxNativeImpl<*> = unsupported()
    override fun createRangeSlider(): RangeSliderNativeImpl<*> = unsupported()
    override fun createTab(closable: Boolean): TabNativeImpl<*> = track(ThemeTestTabNativeImpl())
    override fun createTabContainer(): TabContainerNativeImpl<*> = unsupported()
    override fun createNavbar(): NavbarNativeImpl<*> = unsupported()
    override fun createBottomNavigationBar(): BottomNavigationBarNativeImpl<*> = unsupported()
    override fun createProgressBar(): ProgressBarNativeImpl<*> = unsupported()
    override fun createSpinner(): SpinnerNativeImpl<*> = unsupported()
    override fun createPopover(): PopoverNativeImpl<*> = unsupported()
    override fun createDialogWindow(): DialogWindowNativeImpl<*> = track(ThemeTestDialogWindowNativeImpl())
    override fun createFileBrowserDialog(): FileBrowserDialogNativeImpl = unsupported()
    override fun createStandardDialogs(): StandardDialogsNativeImpl = unsupported()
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
    override fun createPreferenceStore(appName: String): PreferenceStoreNativeImpl =
        com.nexustools.genericui.nativeimpl.system.DefaultPreferenceStoreNativeImpl(appName)
}

private class ThemeTestComposite : Composite("theme-composite") {
    init {
        addCompositeChild(StyledComponent("composite-leaf").apply { addClass("composite-leaf") })
    }
}

private fun makePrecompiledSheet(name: String, sourcePath: String, css: String): PrecompiledStyleSheet =
    object : PrecompiledStyleSheet {
        override val name: String = name
        override val sourcePath: String = sourcePath
        override val cssResourcePath: String = sourcePath
        override val rawCss: String = css
        override val compiledRules: List<CompiledStyleRule> = emptyList()
        override val styleSheet: CssStyleSheet = CssStyleSheet.parse(css)
    }

@JestSuite
val themePropagationAndNativeThemeChangedSuite: JestSuiteNode = jestSuite("ThemePropagationAndNativeThemeChangedTest") {
    var savedFactory: NativeFactory? = null
    var savedThemeConfig: ThemeConfig = ThemeConfig.DEFAULT
    var savedThemeMode: ThemeMode = ThemeMode.AUTO
    var savedOverrideTheme: ThemeMode? = null

    beforeEach {
        savedFactory = GenericUI.activeFactory
        savedThemeConfig = GenericUI.defaultThemeConfig
        savedThemeMode = GenericUI.defaultThemeMode
        savedOverrideTheme = SystemThemeDetector.overrideDetectedTheme
        ThemeStyleSheetRegistry.clear()
        Application.current?.dispose()
        Window.clearShownWindowsForTests()
        GenericUI.activeFactory = null
    }

    afterEach {
        ThemeStyleSheetRegistry.clear()
        Application.current?.dispose()
        Window.clearShownWindowsForTests()
        GenericUI.activeFactory = savedFactory
        GenericUI.defaultThemeConfig = savedThemeConfig
        GenericUI.defaultThemeMode = savedThemeMode
        SystemThemeDetector.overrideDetectedTheme = savedOverrideTheme
    }

    it("AbstractContainer.addChild propagates ancestor stylesheet to newly added children and updates on theme flip") {
        val factory = ThemeTestNativeFactory()
        val root = Container()
        val app = object : Application(initialContent = root) {}
        app.setThemeMode(ThemeMode.LIGHT)
        app.run(factory)

        val themeSheet = makePrecompiledSheet(
            name = "AppTheme",
            sourcePath = "app/style.css",
            css = """
                .dynamic-card { background-color: #f8f9fa; opacity: 0.9; }
                .dynamic-leaf { color: #212529; }
                @media (prefers-color-scheme: dark) {
                    .dynamic-card { background-color: #161b22; opacity: 0.85; }
                    .dynamic-leaf { color: #e6edf3; }
                }
            """.trimIndent()
        )
        app.addStyleSheet(themeSheet)
        app.mainWindow.show()

        // Dynamically add a subtree AFTER stylesheet was already applied to root
        val dynamicCard = StyledContainer().apply { addClass("dynamic-card") }
        val dynamicLeaf = StyledComponent().apply { addClass("dynamic-leaf") }
        dynamicCard.addChild(dynamicLeaf)
        root.addChild(dynamicCard)

        expect(dynamicCard.computedStyle?.backgroundColor).toEqual(RgbaColor(248, 249, 250))
        expect(dynamicCard.computedStyle?.opacity).toEqual(0.9f)
        expect(dynamicLeaf.computedStyle?.textColor).toEqual(RgbaColor(33, 37, 41))

        // Prepare a child styled in LIGHT mode with the same sheet, then detach before flipping to DARK
        val staleLightChild = StyledContainer().apply { addClass("dynamic-card") }
        root.addChild(staleLightChild)
        expect(staleLightChild.computedStyle?.backgroundColor).toEqual(RgbaColor(248, 249, 250))
        root.removeChild(staleLightChild)

        // Flip to DARK theme: mounted children update immediately
        app.setThemeMode(ThemeMode.DARK)
        expect(dynamicCard.computedStyle?.backgroundColor).toEqual(RgbaColor(22, 27, 34))
        expect(dynamicCard.computedStyle?.opacity).toEqual(0.85f)
        expect(dynamicLeaf.computedStyle?.textColor).toEqual(RgbaColor(230, 237, 243))

        // Re-adding staleLightChild under DARK mode detects theme mismatch and restyles it immediately
        root.addChild(staleLightChild)
        expect(staleLightChild.computedStyle?.backgroundColor).toEqual(RgbaColor(22, 27, 34))
        expect(staleLightChild.isStyledForCurrentTheme()).toBe(true)

        // Adding a brand-new unstyled child under DARK mode styles it immediately
        val freshDarkChild = StyledContainer().apply { addClass("dynamic-card") }
        root.addChild(freshDarkChild)
        expect(freshDarkChild.computedStyle?.backgroundColor).toEqual(RgbaColor(22, 27, 34))
    }

    it("DialogWindow.open applies combined stylesheet cascade and applyActiveStyleSheetsToRootContent refreshes open dialogs") {
        val factory = ThemeTestNativeFactory()
        val root = Container()
        val app = object : Application(initialContent = root) {}
        app.setThemeMode(ThemeMode.LIGHT)

        // Register a theme layer in ThemeStyleSheetRegistry (not in app.getStyleSheets())
        val themeLayerCss = CssStyleSheet.parse(
            """
            .dlg-surface { background-color: #ffffff; color: #101010; }
            @media (prefers-color-scheme: dark) {
                .dlg-surface { background-color: #1e1e1e; color: #f0f0f0; }
            }
            """.trimIndent()
        )
        ThemeStyleSheetRegistry.registerCompiledThemeStyleSheet("app:theme", themeLayerCss)

        // Also register an app-level stylesheet
        val appSheet = makePrecompiledSheet(
            name = "AppStyle",
            sourcePath = "app/style.css",
            css = """
                .dlg-app-panel { opacity: 0.75; }
                .modal-footer { opacity: 0.92; }
            """.trimIndent()
        )
        app.addStyleSheet(appSheet)
        app.run(factory)
        app.mainWindow.show()

        val dialog = DialogWindow(title = "Theme Dialog")
        val preOpenSurface = StyledContainer().apply { addClass("dlg-surface") }
        val preOpenAppPanel = StyledComponent().apply { addClass("dlg-app-panel") }
        dialog.addChild(preOpenSurface)
        dialog.addChild(preOpenAppPanel)

        dialog.open(app.mainWindow)

        expect(dialog.isWindowShown).toBe(true)
        expect(app.mainWindow.attachedDialogWindows.contains(dialog)).toBe(true)
        // Both ThemeStyleSheetRegistry theme layer and app stylesheet were applied via combined cascade
        expect(preOpenSurface.computedStyle?.backgroundColor).toEqual(RgbaColor(255, 255, 255))
        expect(preOpenSurface.computedStyle?.textColor).toEqual(RgbaColor(16, 16, 16))
        expect(preOpenAppPanel.computedStyle?.opacity).toEqual(0.75f)

        // Mounting buttonBar & adding children while open applies combined cascade
        dialog.addRightButton("Save") {}
        expect(dialog.buttonBar.computedStyle?.opacity).toEqual(0.92f)

        val dynamicDlgChild = StyledContainer().apply { addClass("dlg-surface") }
        dialog.addChild(dynamicDlgChild)
        expect(dynamicDlgChild.computedStyle?.backgroundColor).toEqual(RgbaColor(255, 255, 255))

        val surfaceImpl = preOpenSurface.nativeImpl as ThemeTestNativeImpl
        val callsBeforeFlip = surfaceImpl.themeChangedCalls

        // Flip theme mode -> applyActiveStyleSheetsToRootContent() refreshes attached open dialog
        app.setThemeMode(ThemeMode.DARK)
        expect(preOpenSurface.computedStyle?.backgroundColor).toEqual(RgbaColor(30, 30, 30))
        expect(preOpenSurface.computedStyle?.textColor).toEqual(RgbaColor(240, 240, 240))
        expect(dynamicDlgChild.computedStyle?.backgroundColor).toEqual(RgbaColor(30, 30, 30))
        expect(surfaceImpl.themeChangedCalls > callsBeforeFlip).toBe(true)

        dialog.close()
        expect(dialog.isWindowShown).toBe(false)
    }

    it("AbstractComponent.onThemeChanged forwards to NativeImpl.onThemeChanged through all component overrides") {
        val factory = ThemeTestNativeFactory()
        val root = Container()
        val app = object : Application(initialContent = root) {}
        app.setThemeMode(ThemeMode.LIGHT)
        app.run(factory)

        val button = Button("Click")
        val imageView = ImageView().apply {
            setImageBuffer(ImageBuffer(2, 2))
        }
        val styledContainer = StyledContainer()
        val styledComponent = StyledComponent()
        val composite = ThemeTestComposite()
        val styledTextField = StyledTextField("hello")
        val tab = Tab(title = "Tab 1")
        val badge = Badge("NEW", BootstrapType.PRIMARY)

        root.addChild(button)
        root.addChild(imageView)
        root.addChild(styledContainer)
        root.addChild(styledComponent)
        root.addChild(composite)
        root.addChild(styledTextField)
        root.addChild(tab)
        root.addChild(badge)

        app.mainWindow.show()

        val trackedComponents: List<AbstractComponent> = listOf(
            button,
            imageView,
            styledContainer,
            styledComponent,
            composite,
            styledTextField,
            tab,
            badge
        )

        for (comp in trackedComponents) {
            val impl = comp.nativeImpl as? ThemeTestNativeImpl
            expect(impl).toBeNotNull()
            expect(impl!!.themeChangedCalls).toBe(0)
        }

        // Theme flip triggers refreshThemeDependentTree -> component.onThemeChanged() -> NativeImpl.onThemeChanged()
        app.setThemeMode(ThemeMode.DARK)

        for (comp in trackedComponents) {
            val impl = comp.nativeImpl as ThemeTestNativeImpl
            expect(impl.themeChangedCalls).toBe(1)
        }

        // Direct onThemeChanged() invocation also forwards to NativeImpl.onThemeChanged()
        for (comp in trackedComponents) {
            comp.onThemeChanged()
            val impl = comp.nativeImpl as ThemeTestNativeImpl
            expect(impl.themeChangedCalls).toBe(2)
        }
    }
}
