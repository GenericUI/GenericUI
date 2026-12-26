package com.nexustools.genericui.component.fragment

import com.nexustools.genericui.component.dialog.DialogWindow
import com.nexustools.genericui.component.fragment.helper.CollapsiblePanelFragment
import com.nexustools.genericui.component.fragment.helper.FragmentHostFragment
import com.nexustools.genericui.component.fragment.helper.FragmentHostSystem
import com.nexustools.genericui.component.fragment.helper.FragmentNavigationChromeConfig
import com.nexustools.genericui.component.fragment.helper.FragmentRouteEntry
import com.nexustools.genericui.component.fragment.helper.FragmentTransitionSpec
import com.nexustools.genericui.component.fragment.helper.PageFragment
import com.nexustools.genericui.component.fragment.helper.TabItemSpec
import com.nexustools.genericui.component.fragment.helper.TabbedChromeMode
import com.nexustools.genericui.component.fragment.helper.TabbedChromeStyle
import com.nexustools.genericui.component.fragment.helper.TabbedFragment
import com.nexustools.genericui.component.fragment.helper.TabbedFragmentConfig
import com.nexustools.genericui.component.layout.Container
import com.nexustools.genericui.component.layout.HybridBreakpointSpec
import com.nexustools.genericui.component.layout.HybridColumnLayout
import com.nexustools.genericui.component.layout.HybridColumnSpec
import com.nexustools.genericui.component.layout.HybridFullscreenPolicy
import com.nexustools.genericui.component.layout.HybridLayoutMode
import com.nexustools.genericui.component.shell.Application
import com.nexustools.genericui.component.shell.Window
import com.nexustools.genericui.component.typography.Label
import com.nexustools.genericui.core.GenericUI
import com.nexustools.genericui.core.NativeFactory
import com.nexustools.genericui.core.NativeImpl
import com.nexustools.genericui.enums.dialog.DialogPresentationStyle
import com.nexustools.genericui.enums.system.BackendTarget
import com.nexustools.genericui.enums.ui.ObjectFit
import com.nexustools.genericui.enums.ui.ThemeMode
import com.nexustools.genericui.enums.window.DisplayCutoutMode
import com.nexustools.genericui.enums.window.SoftInputMode
import com.nexustools.genericui.window.WindowPresentationMode
import com.nexustools.genericui.enums.window.WindowState
import com.nexustools.genericui.event.KeyEvent
import com.nexustools.genericui.event.PointerEvent
import com.nexustools.genericui.event.WheelEvent
import com.nexustools.genericui.exception.FragmentMultipleWindowsUnsupportedException
import com.nexustools.genericui.exception.MultipleWindowsUnsupportedException
import com.nexustools.genericui.exception.NativeUninitializedException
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
import com.nexustools.genericui.style.css.StyledVisualSpec
import com.nexustools.genericui.window.TitleBar
import com.nexustools.genericui.window.WindowChromePreference
import com.nexustools.genericui.window.WindowConfiguration
import com.nexustools.knode.jest.dsl.JestSuite
import com.nexustools.knode.jest.dsl.JestSuiteNode
import com.nexustools.knode.jest.dsl.jestSuite

private class W5FragMain : Fragment() {
    init { pageTitle = "Main" }
}

private class W5FragTabPage(title: String = "Page") : PageFragment(title = title) {
    override fun buildPageView(args: List<Any?>) {}
}

private class W5FragDialogItem : Fragment() {
    init { pageTitle = "DialogFrag" }
}

private class W5FragSingleWin : Fragment()

private open class W5FLBaseNative(val tag: String) : NativeImpl<Any> {
    override val nativeWidget: Any = tag
    override val componentClassPrefix: String = tag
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
    override fun getBounds(): Rect = Rect(0, 0, 1280, 720)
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

private open class W5FLContainerNative(prefix: String) : W5FLBaseNative(prefix), ContainerNativeImpl<Any> {
    val children = mutableListOf<NativeImpl<*>>()
    override fun addChildNative(childImpl: NativeImpl<*>, index: Int) {
        children.removeAll { it === childImpl }
        if (index in 0..children.size) children.add(index, childImpl) else children.add(childImpl)
    }
    override fun removeChildNative(childImpl: NativeImpl<*>) { children.removeAll { it === childImpl } }
    override fun clearChildrenNative() { children.clear() }
}

private class W5FLStyledContainerNative(prefix: String) : W5FLContainerNative(prefix), StyledContainerNativeImpl<Any> {
    private var visuals = StyledVisualSpec()
    override fun setStyledVisuals(visuals: StyledVisualSpec) { this.visuals = visuals }
    override fun getStyledVisuals(): StyledVisualSpec = visuals
}

private class W5FLStyledComponentNative(prefix: String) : W5FLBaseNative(prefix), StyledComponentNativeImpl<Any> {
    private var visuals = StyledVisualSpec()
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

private open class W5FLButtonNative(prefix: String) : W5FLBaseNative(prefix), ButtonNativeImpl<Any> {
    private var text = ""
    private var icon: String? = null
    override fun setText(text: String) { this.text = text }
    override fun getText(): String = text
    override fun setIcon(icon: String?) { this.icon = icon }
    override fun getIcon(): String? = icon
}

private class W5FLStyledButtonNative(prefix: String) : W5FLButtonNative(prefix), StyledButtonNativeImpl<Any> {
    private var base = StyledVisualSpec()
    private var hover: StyledVisualSpec? = null
    private var focus: StyledVisualSpec? = null
    private var active: StyledVisualSpec? = null
    private var disabled: StyledVisualSpec? = null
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

private class W5FLTextNative : W5FLBaseNative("text"), TextNativeImpl<Any> {
    private var text = ""
    private var maxLines: Int? = null
    override fun setText(text: String) { this.text = text }
    override fun getText(): String = text
    override fun setMaxLines(maxLines: Int?) { this.maxLines = maxLines }
    override fun getMaxLines(): Int? = maxLines
}

private class W5FLImageNative : W5FLBaseNative("img"), ImageNativeImpl<Any> {
    private var src: String? = null
    private var ph: String? = null
    private var fit = ObjectFit.CONTAIN
    private var tint = ImageTintMode.NONE
    override fun setSourceUrl(url: String?) { src = url }
    override fun getSourceUrl(): String? = src
    override fun setPlaceholderUrl(url: String?) { ph = url }
    override fun getPlaceholderUrl(): String? = ph
    override fun setAntialiasing(enabled: Boolean) {}
    override fun isAntialiasing(): Boolean = true
    override fun isLoading(): Boolean = false
    override fun setFallbackText(fallback: String?) {}
    override fun setObjectFit(fit: ObjectFit) { this.fit = fit }
    override fun getObjectFit(): ObjectFit = fit
    override fun setTintColor(color: RgbaColor?) {}
    override fun getTintColor(): RgbaColor? = null
    override fun setTintMode(mode: ImageTintMode) { tint = mode }
    override fun getTintMode(): ImageTintMode = tint
    override fun setOnLoad(listener: (() -> Unit)?) {}
    override fun setOnError(listener: (() -> Unit)?) {}
}

private class W5FLTabNative : W5FLContainerNative("tab"), TabNativeImpl<Any> {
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

private class W5FLTabContainerNative : W5FLContainerNative("tabs"), TabContainerNativeImpl<Any> {
    private var sel = 0
    override fun addTabNative(title: String, contentImpl: NativeImpl<*>, index: Int) {}
    override fun removeTabNative(index: Int) {}
    override fun setTabTitleNative(index: Int, title: String) {}
    override fun setSelectedTabIndex(index: Int, fadeTransition: Boolean) { sel = index }
    override fun getSelectedTabIndex(): Int = sel
    override fun setOnTabSelected(listener: ((Int) -> Unit)?) {}
}

private class W5FLWindowNative : W5FLContainerNative("window"), WindowNativeImpl<Any> {
    override val supportsCustomTitleBar: Boolean = true
    override val supportsEmbeddedMenuBarInTitleBar: Boolean = true
    override val supportsMultiWindow: Boolean = true
    private var title = "W5FL"
    private var size = Size(1280, 720)
    private var state = WindowState.NORMAL
    private var fs = false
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

private class W5FLDialogWindowNative : W5FLContainerNative("dialog"), DialogWindowNativeImpl<Any> {
    private var title = ""
    private var style = DialogPresentationStyle.MODAL_CENTERED
    private var onClosed: (() -> Unit)? = null
    override fun setTitle(title: String) { this.title = title }
    override fun getTitle(): String = title
    override fun setPresentationStyle(style: DialogPresentationStyle) { this.style = style }
    override fun getPresentationStyle(): DialogPresentationStyle = style
    override fun setModal(modal: Boolean) {}
    override fun setFullscreen(fullscreen: Boolean) {}
    override fun showDialog(ownerWindow: WindowNativeImpl<*>?) {}
    override fun closeDialog() { onClosed?.invoke() }
    override fun setOnDialogClosed(listener: (() -> Unit)?) { onClosed = listener }
}

private class W5FLApplicationNative : ApplicationNativeImpl<Any> {
    override val nativeApplication: Any = "w5flapp"
    override var isDisposed: Boolean = false
    private var mode = ThemeMode.LIGHT
    override fun dispose() { isDisposed = true }
    override fun setThemeMode(mode: ThemeMode) { this.mode = mode }
    override fun getThemeMode(): ThemeMode = mode
    override fun runEventLoop(onStarted: () -> Unit) { onStarted() }
    override fun exitApplication(exitCode: Int) {}
}

private class W5FLFactory(
    override val backendTarget: BackendTarget = BackendTarget.Swing,
    override val supportsMultipleWindows: Boolean = true,
    override val supportsDialogWindows: Boolean = true
) : NativeFactory {
    private fun unused(): Nothing = throw UnsupportedOperationException("unused")
    override fun createApplication(): ApplicationNativeImpl<*> = W5FLApplicationNative()
    override fun createWindow(): WindowNativeImpl<*> = W5FLWindowNative()
    override fun createDialogWindow(): DialogWindowNativeImpl<*> = W5FLDialogWindowNative()
    override fun createContainer(classPrefix: String): ContainerNativeImpl<*> = W5FLContainerNative(classPrefix)
    override fun createStyledContainer(classPrefix: String, tagName: String): StyledContainerNativeImpl<*> = W5FLStyledContainerNative(classPrefix)
    override fun createStyledComponent(classPrefix: String, tagName: String): StyledComponentNativeImpl<*> = W5FLStyledComponentNative(classPrefix)
    override fun createButton(classPrefix: String): ButtonNativeImpl<*> = W5FLButtonNative(classPrefix)
    override fun createStyledButton(classPrefix: String): StyledButtonNativeImpl<*> = W5FLStyledButtonNative(classPrefix)
    override fun createText(tagName: String, classPrefix: String): TextNativeImpl<*> = W5FLTextNative()
    override fun createImage(): ImageNativeImpl<*> = W5FLImageNative()
    override fun createTab(closable: Boolean): TabNativeImpl<*> = W5FLTabNative()
    override fun createTabContainer(): TabContainerNativeImpl<*> = W5FLTabContainerNative()
    override fun createSpinner(): SpinnerNativeImpl<*> = object : W5FLBaseNative("spinner"), SpinnerNativeImpl<Any> {
        override fun setGrowStyle(grow: Boolean) {}
        override fun setLabel(label: String?) {}
    }
    override fun createNavbar(): NavbarNativeImpl<*> = object : W5FLContainerNative("navbar"), NavbarNativeImpl<Any> {
        private var brand = ""
        override fun setBrandTitle(title: String) { brand = title }
        override fun getBrandTitle(): String = brand
    }
    override fun createScrollView(): ScrollViewNativeImpl<*> = object : W5FLContainerNative("scrollview"), ScrollViewNativeImpl<Any> {
        override fun setScrollPosition(x: Int, y: Int, smooth: Boolean) {}
        override fun scrollToBottom() {}
        override fun getScrollX(): Int = 0
        override fun getScrollY(): Int = 0
        override fun getScrollWidth(): Int = 200
        override fun getScrollHeight(): Int = 200
        override fun setOnScroll(listener: ((scrollX: Int, scrollY: Int) -> Unit)?) {}
    }
    override fun createMenuBar(): MenuBarNativeImpl<*> = unused()
    override fun createMenu(): MenuNativeImpl<*> = unused()
    override fun createMenuItem(checkable: Boolean, radio: Boolean): MenuItemNativeImpl<*> = unused()
    override fun createContextMenu(): ContextMenuNativeImpl<*> = object : W5FLContainerNative("cm"), ContextMenuNativeImpl<Any> {
        override fun showAt(anchor: NativeImpl<*>?, x: Int, y: Int) {}
        override fun hide() {}
    }
    override fun createDockWorkspace(): DockWorkspaceNativeImpl<*> = unused()
    override fun createDockArea(): DockAreaNativeImpl<*> = unused()
    override fun createDockGroup(): DockGroupNativeImpl<*> = unused()
    override fun createDockPanel(): DockPanelNativeImpl<*> = unused()
    override fun createDockWindow(): DockWindowNativeImpl<*> = unused()
    override fun createToolPalette(): ToolPaletteNativeImpl<*> = unused()
    override fun createBookContainer(): BookContainerNativeImpl<*> = unused()
    override fun createDivider(): DividerNativeImpl<*> = unused()
    override fun createMarkdownView(): MarkdownViewNativeImpl<*> = unused()
    override fun createTable(): TableNativeImpl<*> = unused()
    override fun createDropdown(): DropdownNativeImpl<*> = unused()
    override fun createTextInput(multiline: Boolean): TextInputNativeImpl<*> = unused()
    override fun createStyledTextInput(multiline: Boolean, classPrefix: String): StyledTextInputNativeImpl<*> = unused()
    override fun createSelect(editable: Boolean): SelectNativeImpl<*> = unused()
    override fun createCheckbox(switchStyle: Boolean, radioStyle: Boolean): CheckboxNativeImpl<*> = unused()
    override fun createRangeSlider(): RangeSliderNativeImpl<*> = unused()
    override fun createBottomNavigationBar(): BottomNavigationBarNativeImpl<*> = unused()
    override fun createProgressBar(): ProgressBarNativeImpl<*> = object : W5FLBaseNative("progress"), ProgressBarNativeImpl<Any> {
        private var prog = 0f
        private var indet = false
        override fun setProgress(progress: Float) { prog = progress }
        override fun getProgress(): Float = prog
        override fun setIndeterminate(indeterminate: Boolean) { indet = indeterminate }
        override fun isIndeterminate(): Boolean = indet
        override fun setLabel(label: String?) {}
    }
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

@JestSuite
val wave5FragmentsAndLayoutsSuite: JestSuiteNode = jestSuite("Wave5FragmentsAndLayoutsTest") {

    test("FragmentBundle typed getters, put/get, toMap, commandLineArgs, and JSON parser edge cases") {
        val b = FragmentBundle()
        b.put("rawObj", 123)
        expect(b["rawObj"]).toBe(123)
        b.putInt("i", 7)
        b.putLong("l", 99L)
        b.putFloat("f", 2.5f)
        b.putDouble("d", 3.25)
        b.putStringList("list", listOf("a", "b"))
        expect(b.getInt("i")).toBe(7)
        expect(b.getLong("l")).toBe(99L)
        expect(b.getFloat("f")).toBe(2.5f)
        expect(b.getDouble("d")).toBe(3.25)
        expect(b.getStringList("list")).toEqual(listOf("a", "b"))
        expect(b.getStringList("i")).toEqual(emptyList<String>())
        expect(b.toMap().size).toBe(6)

        b.putCommandLineArgs(arrayOf("--flag", "val"))
        expect(b.getCommandLineArgs()).toEqual(listOf("--flag", "val"))
        b.put(FragmentBundle.KEY_COMMAND_LINE_ARGS, "")
        expect(b.getCommandLineArgs()).toEqual(emptyList<String>())
        b.put(FragmentBundle.KEY_COMMAND_LINE_ARGS, "single")
        expect(b.getCommandLineArgs()).toEqual(listOf("single"))
        b.clear()
        expect(b.keys().isEmpty()).toBe(true)

        expect(FragmentBundle.fromJson("{}").keys().isEmpty()).toBe(true)
        val parsed = FragmentBundle.fromJson(
            """{"emptyArr":[],"esc":"a\/b\b\f\r\u0041","neg":-42,"sci":1.5e2}"""
        )
        expect(parsed.getString("esc")).toBe("a/b\b\u000C\rA")
        expect(parsed.getInt("neg")).toBe(-42)
        expect(parsed.getDouble("sci")).toBe(150.0)

        for (bad in listOf(
            """{"emptyObj":{}}""",
            "{} trailing",
            "{",
            """{"k": ?}""",
            """{123: 1}""",
            """{"a": 1 ; "b": 2}""",
            """{"a": [1 ; 2]}""",
            """{"a": "\q"}""",
            """{"a": "\u12"}""",
            """{"a": "\uZZZZ"}""",
            """{"a": "unterminated""",
            """{"a": 01}""",
            """{"a": 1.}""",
            """{"a": 1e}"""
        )) {
            var threw = false
            try {
                FragmentBundle.fromJson(bad)
            } catch (_: IllegalArgumentException) {
                threw = true
            }
            expect(threw).toBe(true)
        }
    }

    test("FragmentRegistry overloads, Fragment timers/lifecycle, FragmentHostSystem, and FragmentLaunchCoordinator") {
        val prevFactory = GenericUI.activeFactory
        FragmentRegistry.clear()
        FragmentLaunchCoordinator.resetForTests(clearPlatformLauncher = true)
        try {
            val factory = W5FLFactory()
            GenericUI.initialize(factory, "W5FragCore")

            FragmentRegistry.register(W5FragMain::class, "main-id", "main-route") { W5FragMain() }
            FragmentRegistry.registerNoArg<W5FragTabPage>(multipleWindows = true, label = "TabPage") { W5FragTabPage() }
            FragmentRegistry.registerMetadata(W5FragDialogItem::class, fragmentId = "dlg-id", dialog = true, label = "Dlg")
            FragmentRegistry.register(W5FragDialogItem::class) { W5FragDialogItem() }
            FragmentRegistry.register(W5FragSingleWin::class, multipleWindows = false) { W5FragSingleWin() }

            expect(FragmentRegistry.getMetadataByIdOrRoute("main-route")?.fragmentId).toBe("main-id")
            expect(FragmentRegistry.resolveFragmentId(W5FragMain::class)).toBe("main-id")
            expect(FragmentRegistry.supportsMultipleWindows(W5FragTabPage::class)).toBe(true)
            expect(FragmentRegistry.isDialogFragment(W5FragDialogItem::class)).toBe(true)

            val app = Application(title = "W5HostApp")
            val win = app.mainWindow
            win.show(factory)

            // FragmentHostSystem direct routing & title resolution
            val stageHost = Container()
            val sys = FragmentHostSystem(stageHost, appTitle = "Suite")
            sys.registerRoute<W5FragTabPage>("tabs/home", title = "Home Route") { W5FragTabPage("Custom Title") }
            val p1 = W5FragTabPage("Page One")
            sys.setRootFragment(p1, route = "#tabs/home", args = FragmentBundle.of("k" to "v"))
            expect(sys.resolveWindowTitle(p1)).toBe("Suite - Page One")
            val p2 = W5FragMain()
            sys.pushFragment(p2)
            expect(sys.backStackDepth).toBe(1)
            sys.replaceFragment(W5FragTabPage("Replaced"))
            expect(sys.popBackStack()).toBe(true)
            expect(sys.goForward()).toBe(true)

            // Fragment timers & presentation
            val frag = app.startFragment<W5FragTabPage>("a" to 1)
            frag.presentationMode = WindowPresentationMode.FULLSCREEN
            frag.setFullscreen(true)
            expect(frag.isFullscreen()).toBe(true)
            var t1Fired = 0
            val tid1 = frag.setTimeout(0) { t1Fired++ }
            var t2Fired = 0
            val tid2 = frag.setInterval(500) { t2Fired++ }
            expect(tid1 > 0 && tid2 > 0).toBe(true)
            expect(t1Fired).toBe(1)
            expect(frag.triggerTimer(tid2)).toBe(true)
            expect(t2Fired).toBe(1)
            frag.clearInterval(tid2)
            frag.clearAllTimers()

            // Launch coordinator: dialog deduplication + finish() secondary/main/backstack paths
            val d1 = frag.startFragment<W5FragDialogItem>(FragmentBundle.of("x" to 1))
            val d2 = frag.startFragment<W5FragDialogItem>(FragmentBundle.of("x" to 2))
            expect(d1 === d2).toBe(true)
            expect(FragmentLaunchCoordinator.hasOpenFragments()).toBe(true)
            expect(FragmentLaunchCoordinator.finish(d1)).toBe(true)

            val extra = frag.startFragment<W5FragTabPage>(openAdditionalWindow = true)
            expect(FragmentLaunchCoordinator.finish(extra)).toBe(true)

            // Exception guards on unsupported multi-window / dialog
            var multiFragErr = false
            try {
                frag.startFragment<W5FragSingleWin>(openAdditionalWindow = true)
            } catch (_: FragmentMultipleWindowsUnsupportedException) {
                multiFragErr = true
            }
            expect(multiFragErr).toBe(true)

            win.close()
            app.dispose()

            val noMultiFactory = W5FLFactory(supportsMultipleWindows = false, supportsDialogWindows = false)
            GenericUI.initialize(noMultiFactory, "W5NoMulti")
            val noMultiWin = Window("NoMulti").apply {
                setContent(Container())
                show(noMultiFactory)
            }
            var noMultiErr = false
            try {
                noMultiWin.startFragment<W5FragTabPage>(openAdditionalWindow = true)
            } catch (_: MultipleWindowsUnsupportedException) {
                noMultiErr = true
            }
            expect(noMultiErr).toBe(true)
            noMultiWin.close()
        } finally {
            FragmentLaunchCoordinator.resetForTests(clearPlatformLauncher = true)
            FragmentRegistry.clear()
            GenericUI.resetForTests()
            if (prevFactory != null) GenericUI.initialize(prevFactory)
        }
    }

    test("TabbedFragment desktop/mobile chrome, HybridColumnLayout dynamic fullscreen, and CollapsiblePanelFragment") {
        val prevFactory = GenericUI.activeFactory
        try {
            val factory = W5FLFactory()
            GenericUI.initialize(factory, "W5TabbedHybrid")

            val win = Window("W5TabbedWin")
            val tabbed = TabbedFragment(
                config = TabbedFragmentConfig(
                    persistLastActiveTabKey = "w5_last_tab",
                    mobileBreakpointWidthPx = 700,
                    allowCloseLastTab = true
                ),
                id = "w5-tabbed"
            )
            tabbed.chromeStyleOverride = TabbedChromeStyle.CHROMIUM
            var activeChanges = 0
            tabbed.onActiveTabChanged = { _, _, _ -> activeChanges++ }
            tabbed.onNewTabRequested = {
                TabItemSpec(tabId = "new-tab", title = "New", fragmentFactory = { W5FragMain() })
            }

            win.setContent(tabbed)
            win.show(factory)

            tabbed.openTab(tabId = "t1", title = "Tab 1", badgeText = "3", closable = true) { W5FragMain() }
            tabbed.openAndSelectTab(TabItemSpec(tabId = "t2", title = "Tab 2", pinned = true, closable = true, fragmentFactory = { W5FragTabPage("T2") }))
            expect(tabbed.selectTabAt(0)).toBe(true)
            expect(tabbed.updateTabTitle("t1", "Tab 1 Renamed", "sub")).toBe(true)
            expect(tabbed.closeTab("t2", forceClosePinned = false)).toBe(false)
            expect(tabbed.closeTab("t2", forceClosePinned = true)).toBe(true)

            // Switch to mobile pill mode via resize
            tabbed.onResize(500, 800)
            expect(tabbed.resolvedChromeMode).toEqual(TabbedChromeMode.MOBILE_SWITCHER_PILL)
            tabbed.chromeModeOverride = TabbedChromeMode.DESKTOP_BROWSER_TABS
            tabbed.onThemeChanged()
            expect(activeChanges > 0).toBe(true)
            expect(tabbed.closeTab("t1")).toBe(true)

            // HybridColumnLayout
            val hostContainer = Container()
            val hybrid = HybridColumnLayout(
                host = hostContainer,
                breakpointSpec = HybridBreakpointSpec(mediumBreakpointDp = 600, expandedNavigationBreakpointDp = 840)
            )
            val colA = Label("Col A")
            val colB = Label("Col B")
            hybrid.addColumn("a", title = "Alpha", weight = 1f, component = colA)
            hybrid.addColumn("b", title = "Beta", weight = 2f, component = colB)
            expect(hybrid.getColumnSpec("a")?.title).toBe("Alpha")
            expect(hybrid.getColumnComponent("b") === colB).toBe(true)
            hybrid.enableDynamicFullscreen(HybridFullscreenPolicy.AUTO_PHONE_LANDSCAPE_AND_TABLET_LOCKED, win)
            expect(hybrid.toggleFullscreen()).toBe(true)
            hybrid.disableDynamicFullscreen()
            hybrid.forcedLayoutMode = HybridLayoutMode.SINGLE
            expect(hybrid.selectTab("b")).toBe(true)
            hybrid.setColumnVisible("a", false)
            hybrid.onResize(1024, 768)
            hybrid.onConfigurationChanged(WindowConfiguration(widthPx = 500, heightPx = 700))
            expect(hybrid.removeColumn("a")).toBe(true)
            hybrid.clearColumns()

            // CollapsiblePanelFragment
            val panelFrag = CollapsiblePanelFragment(title = "Panel", expanded = true, id = "w5-panel")
            panelFrag.title = "Updated Panel"
            panelFrag.setContent(Label("Body"))
            panelFrag.setContentFragment(W5FragMain())
            panelFrag.toggle()
            expect(panelFrag.isExpanded).toBe(false)
            panelFrag.onResize(800, 600)
            panelFrag.onConfigurationChanged(WindowConfiguration(widthPx = 800, heightPx = 600))

            win.close()
        } finally {
            GenericUI.resetForTests()
            if (prevFactory != null) GenericUI.initialize(prevFactory)
        }
    }
}
