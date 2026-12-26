package com.nexustools.genericui.core

import com.nexustools.genericui.component.content.Table
import com.nexustools.genericui.component.content.TableCell
import com.nexustools.genericui.component.content.TableColumn
import com.nexustools.genericui.component.content.TableRow
import com.nexustools.genericui.component.form.styled.StyledSlider
import com.nexustools.genericui.component.layout.Container
import com.nexustools.genericui.component.layout.HStack
import com.nexustools.genericui.component.layout.Spacer
import com.nexustools.genericui.component.layout.StackConstraint
import com.nexustools.genericui.component.lazy.LazyGridTree
import com.nexustools.genericui.component.lazy.LazyGridTreeColumn
import com.nexustools.genericui.component.lazy.LazyGridTreeNode
import com.nexustools.genericui.component.shell.Application
import com.nexustools.genericui.component.shell.ContextMenu
import com.nexustools.genericui.component.shell.Window
import com.nexustools.genericui.component.typography.Badge
import com.nexustools.genericui.component.typography.Label
import com.nexustools.genericui.enums.bootstrap.AlignSelf
import com.nexustools.genericui.enums.bootstrap.BootstrapType
import com.nexustools.genericui.enums.bootstrap.FlexWrap
import com.nexustools.genericui.enums.bootstrap.SpacingScale
import com.nexustools.genericui.enums.system.BackendTarget
import com.nexustools.genericui.enums.ui.ThemeMode
import com.nexustools.genericui.enums.window.DisplayCutoutMode
import com.nexustools.genericui.enums.window.WindowState
import com.nexustools.genericui.event.KeyEvent
import com.nexustools.genericui.event.KeyShortcut
import com.nexustools.genericui.event.PointerEvent
import com.nexustools.genericui.event.WheelEvent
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
import com.nexustools.genericui.style.color.RgbaColor
import com.nexustools.genericui.style.css.ComputedStyle
import com.nexustools.genericui.style.css.CssStyleSheet
import com.nexustools.genericui.style.css.StyledVisualSpec
import com.nexustools.genericui.style.policy.StyleEngineMode
import com.nexustools.genericui.window.TitleBar
import com.nexustools.genericui.window.WindowChromeRole
import com.nexustools.genericui.window.WindowConfiguration
import com.nexustools.knode.jest.dsl.JestSuite
import com.nexustools.knode.jest.dsl.JestSuiteNode
import com.nexustools.knode.jest.dsl.jestSuite

private class W8UninitLabel : Label("Unattached") {
    fun callRequire(): NativeImpl<*> = requireInitializedNativeImpl("testOp")
}

private open class W8CBaseNative(override val componentClassPrefix: String) : NativeImpl<Any> {
    override val nativeWidget: Any = Any()
    override var isDisposed: Boolean = false
    private var cls = ""
    private var vis = true
    private var en = true
    private var tip: String? = null
    val attrs = linkedMapOf<String, String?>()
    var doubleClickCb: (() -> Unit)? = null
    var contextMenuCb: ((PointerEvent) -> Unit)? = null
    var pointerDownCb: ((PointerEvent) -> Unit)? = null
    var pointerMoveCb: ((PointerEvent) -> Unit)? = null
    var pointerUpCb: ((PointerEvent) -> Unit)? = null
    var wheelCb: ((WheelEvent) -> Unit)? = null
    var keyDownCb: ((KeyEvent) -> Unit)? = null
    var keyUpCb: ((KeyEvent) -> Unit)? = null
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
    override fun getBounds(): Rect = Rect(0, 0, 240, 40)
    override fun setAttribute(name: String, value: String?) { attrs[name] = value }
    override fun applyComputedStyle(style: ComputedStyle) {}
    override fun setOnClick(listener: (() -> Unit)?) {}
    override fun setOnDoubleClick(listener: (() -> Unit)?) { doubleClickCb = listener }
    override fun setOnContextMenu(listener: ((PointerEvent) -> Unit)?) { contextMenuCb = listener }
    override fun setOnPointerDown(listener: ((PointerEvent) -> Unit)?) { pointerDownCb = listener }
    override fun setOnPointerMove(listener: ((PointerEvent) -> Unit)?) { pointerMoveCb = listener }
    override fun setOnPointerUp(listener: ((PointerEvent) -> Unit)?) { pointerUpCb = listener }
    override fun setOnWheel(listener: ((WheelEvent) -> Unit)?) { wheelCb = listener }
    override fun setOnKeyDown(listener: ((KeyEvent) -> Unit)?) { keyDownCb = listener }
    override fun setOnKeyUp(listener: ((KeyEvent) -> Unit)?) { keyUpCb = listener }
}

private open class W8CContainerNative(prefix: String) : W8CBaseNative(prefix), ContainerNativeImpl<Any> {
    override fun addChildNative(childImpl: NativeImpl<*>, index: Int) {}
    override fun removeChildNative(childImpl: NativeImpl<*>) {}
    override fun clearChildrenNative() {}
}

private class W8CTableNative : W8CContainerNative("table"), TableNativeImpl<Any> {
    var headersState: List<String> = emptyList()
    var rowsState: List<List<String>> = emptyList()
    var stripedState: Boolean = true
    var hoverableState: Boolean = true
    var weightsState: FloatArray = FloatArray(0)
    override fun setHeaders(headers: List<String>) { headersState = headers }
    override fun setRows(rows: List<List<String>>) { rowsState = rows }
    override fun setStriped(striped: Boolean) { stripedState = striped }
    override fun setHoverable(hoverable: Boolean) { hoverableState = hoverable }
    override fun setColumnWeights(weights: FloatArray) { weightsState = weights }
}

private class W8CControlFactory(
    override val ignoresAestheticStylesOnStandardComponents: Boolean = true
) : NativeFactory {
    override val backendTarget: BackendTarget = BackendTarget.Swing
    var lastTableNative: W8CTableNative? = null
    private fun unused(): Nothing = throw UnsupportedOperationException("unused")
    override fun createApplication(): ApplicationNativeImpl<*> = unused()
    override fun createWindow(): WindowNativeImpl<*> = object : W8CContainerNative("window"), WindowNativeImpl<Any> {
        override val supportsCustomTitleBar: Boolean = false
        override val supportsEmbeddedMenuBarInTitleBar: Boolean = false
        override val supportsMultiWindow: Boolean = true
        private var t = "W8C"
        private var s = Size(1280, 800)
        private var st = WindowState.NORMAL
        private var fs = false
        override fun setTitle(title: String) { t = title }
        override fun getTitle(): String = t
        override fun setWindowSize(size: Size) { s = size }
        override fun getWindowSize(): Size = s
        override fun setWindowState(state: WindowState) { st = state }
        override fun getWindowState(): WindowState = st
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
    override fun createContainer(classPrefix: String): ContainerNativeImpl<*> = W8CContainerNative(classPrefix)
    override fun createStyledContainer(classPrefix: String, tagName: String): StyledContainerNativeImpl<*> =
        object : W8CContainerNative(classPrefix), StyledContainerNativeImpl<Any> {
            private var spec = StyledVisualSpec()
            override fun setStyledVisuals(visuals: StyledVisualSpec) { spec = visuals }
            override fun getStyledVisuals(): StyledVisualSpec = spec
            override fun setOnPointerEnter(listener: ((PointerEvent) -> Unit)?) {}
            override fun setOnPointerLeave(listener: ((PointerEvent) -> Unit)?) {}
        }
    override fun createStyledComponent(classPrefix: String, tagName: String): StyledComponentNativeImpl<*> = object : W8CBaseNative(classPrefix), StyledComponentNativeImpl<Any> {
        private var spec = StyledVisualSpec()
        override fun setStyledVisuals(visuals: StyledVisualSpec) { spec = visuals }
        override fun getStyledVisuals(): StyledVisualSpec = spec
        override fun setHoverVisuals(visuals: StyledVisualSpec?) {}
        override fun setFocusVisuals(visuals: StyledVisualSpec?) {}
        override fun setActiveVisuals(visuals: StyledVisualSpec?) {}
        override fun setDisabledVisuals(visuals: StyledVisualSpec?) {}
    }
    override fun createBookContainer(): BookContainerNativeImpl<*> = unused()
    override fun createScrollView(): ScrollViewNativeImpl<*> = object : W8CContainerNative("scroll"), ScrollViewNativeImpl<Any> {
        override fun scrollTo(x: Int, y: Int) {}
        override fun scrollToBottom() {}
    }
    override fun createDivider(): DividerNativeImpl<*> = object : W8CBaseNative("divider"), DividerNativeImpl<Any> {}
    override fun createText(tagName: String, classPrefix: String): TextNativeImpl<*> = object : W8CBaseNative(classPrefix), TextNativeImpl<Any> {
        private var txt = ""
        override fun setText(text: String) { txt = text }
        override fun getText(): String = txt
        override fun setMaxLines(maxLines: Int?) {}
        override fun getMaxLines(): Int? = null
    }
    override fun createMarkdownView(): MarkdownViewNativeImpl<*> = unused()
    override fun createImage(): ImageNativeImpl<*> = unused()
    override fun createTable(): TableNativeImpl<*> = W8CTableNative().also { lastTableNative = it }
    override fun createButton(classPrefix: String): ButtonNativeImpl<*> = object : W8CBaseNative(classPrefix), ButtonNativeImpl<Any> {
        private var txt = ""
        override fun setText(text: String) { txt = text }
        override fun getText(): String = txt
        override fun setIcon(icon: String?) {}
        override fun getIcon(): String? = null
    }
    override fun createStyledButton(classPrefix: String): StyledButtonNativeImpl<*> = object : W8CBaseNative(classPrefix), StyledButtonNativeImpl<Any> {
        private var txt = ""
        private var base = StyledVisualSpec()
        private var h: StyledVisualSpec? = null
        private var f: StyledVisualSpec? = null
        private var a: StyledVisualSpec? = null
        private var d: StyledVisualSpec? = null
        override fun setText(text: String) { txt = text }
        override fun getText(): String = txt
        override fun setIcon(icon: String?) {}
        override fun getIcon(): String? = null
        override fun setBaseVisuals(visuals: StyledVisualSpec) { base = visuals }
        override fun getBaseVisuals(): StyledVisualSpec = base
        override fun setHoverVisuals(visuals: StyledVisualSpec?) { h = visuals }
        override fun getHoverVisuals(): StyledVisualSpec? = h
        override fun setFocusVisuals(visuals: StyledVisualSpec?) { f = visuals }
        override fun getFocusVisuals(): StyledVisualSpec? = f
        override fun setActiveVisuals(visuals: StyledVisualSpec?) { a = visuals }
        override fun getActiveVisuals(): StyledVisualSpec? = a
        override fun setDisabledVisuals(visuals: StyledVisualSpec?) { d = visuals }
        override fun getDisabledVisuals(): StyledVisualSpec? = d
    }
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
    override fun createLazyGrid(): LazyGridNativeImpl<*> = object : W8CContainerNative("lazygrid"), LazyGridNativeImpl<Any> {
        override fun setColumns(columns: Int) {}
        override fun setItemCount(count: Int, itemFactory: (index: Int) -> NativeImpl<*>) {
            for (i in 0 until count) {
                itemFactory(i)
            }
        }
        override fun scrollToIndex(index: Int) {}
    }
    override fun createTreeView(): TreeViewNativeImpl<*> = unused()
    override fun createMenuBar(): MenuBarNativeImpl<*> = object : W8CContainerNative("menubar"), MenuBarNativeImpl<Any> {}
    override fun createMenu(): MenuNativeImpl<*> = object : W8CContainerNative("menu"), MenuNativeImpl<Any> {
        private var l = ""
        override fun setLabel(label: String) { l = label }
        override fun getLabel(): String = l
    }
    override fun createMenuItem(checkable: Boolean, radio: Boolean): MenuItemNativeImpl<*> = object : W8CBaseNative("menuitem"), MenuItemNativeImpl<Any> {
        private var l = ""
        private var chk = false
        override fun setLabel(label: String) { l = label }
        override fun getLabel(): String = l
        override fun setIcon(icon: String?) {}
        override fun setShortcut(shortcut: KeyShortcut?) {}
        override fun setChecked(checked: Boolean) { chk = checked }
        override fun isChecked(): Boolean = chk
    }
    override fun createContextMenu(): ContextMenuNativeImpl<*> = object : W8CContainerNative("ctx"), ContextMenuNativeImpl<Any> {
        override fun showAt(anchor: NativeImpl<*>?, x: Int, y: Int) {}
        override fun hide() {}
    }
    override fun createDockWorkspace(): DockWorkspaceNativeImpl<*> = unused()
    override fun createDockArea(): DockAreaNativeImpl<*> = unused()
    override fun createDockGroup(): DockGroupNativeImpl<*> = unused()
    override fun createDockPanel(): DockPanelNativeImpl<*> = unused()
    override fun createDockWindow(): DockWindowNativeImpl<*> = unused()
    override fun createToolPalette(): ToolPaletteNativeImpl<*> = unused()
    override fun createNetworkMonitor(): NetworkMonitorNativeImpl = unused()
    override fun createPermissionManager(): PermissionManagerNativeImpl = unused()
    override fun createSystemTray(): SystemTrayNativeImpl = unused()
}

@JestSuite
val wave8ComponentLayoutAndControlsSuite: JestSuiteNode = jestSuite("Wave8ComponentLayoutAndControlsTest") {

    test("AbstractComponent attributes, chrome roles, contextMenu, pointer/key dispatch, timers, and style media checks") {
        val prevFactory = GenericUI.activeFactory
        val factory = W8CControlFactory(ignoresAestheticStylesOnStandardComponents = true)
        GenericUI.activeFactory = factory

        val win = Window(title = "W8CWin")
        val root = Container().apply {
            id = "root-box"
            surfaceThemeOverride = ThemeMode.DARK
            styleEngineMode = StyleEngineMode.CUSTOM
            isWindowDragRegion = true
            windowChromeRole = WindowChromeRole.TITLE_BAR
        }
        val child = Label("Child").apply {
            id = "child-lbl"
            addClass("item")
        }
        val ctx = ContextMenu().apply {
            addItem("Copy", onClick = {})
        }
        root.addChild(child)
        try {
            // Uninitialized requireInitializedNativeImpl throws NativeUninitializedException
            var threwUninit = false
            try {
                W8UninitLabel().callRequire()
            } catch (_: NativeUninitializedException) {
                threwUninit = true
            }
            expect(threwUninit).toBe(true)

            expect(child.isHostedInCustomStyleEngine()).toBe(true)
            root.styleEngineMode = StyleEngineMode.NATIVE
            expect(child.isHostedInCustomStyleEngine()).toBe(false)
            root.styleEngineMode = StyleEngineMode.INHERIT
            root.setAttribute("data-style-engine", "custom")
            expect(child.isHostedInCustomStyleEngine()).toBe(true)
            root.setAttribute("data-style-engine", "native")
            expect(child.isHostedInCustomStyleEngine()).toBe(false)

            root.surfaceThemeOverride = ThemeMode.LIGHT
            root.surfaceThemeOverride = ThemeMode.AUTO
            root.surfaceThemeOverride = null
            root.isWindowDragRegion = false
            root.windowChromeRole = null

            val sheet = CssStyleSheet.parse("@media (min-width: 700px) { #child-lbl { opacity: 0.9; } }")
            win.setContent(root)
            win.show(factory)
            root.applyStyleSheet(sheet, viewportWidthPx = 800)
            expect(child.resolveActiveMediaQueryBucket(800)).toBeNotNull()
            expect(child.isStyledForCurrentTheme()).toBe(true)
            expect(child.isStyledAtViewportAndTheme(800)).toBe(true)
            expect(child.isStyledAtViewportAndTheme(500)).toBe(false)

            // ContextMenu & pointer/key/doubleClick/wheel dispatch
            var ctxCount = 0
            var dblCount = 0
            var wheelCount = 0
            var keyDownCount = 0
            var keyUpCount = 0
            var enterCount = 0
            var leaveCount = 0
            child.setContextMenu(ctx)
            expect(child.getContextMenu()).toBe(ctx)
            child.onContextMenu { ctxCount++ }
            child.onDoubleClick = { dblCount++ }
            child.onWheel = { wheelCount++ }
            child.onKeyDown = { keyDownCount++ }
            child.onKeyUp = { keyUpCount++ }
            child.onPointerEnter = { enterCount++ }
            child.onPointerLeave = { leaveCount++ }

            child.dispatchContextMenu(12f, 18f)
            child.dispatchPointerEnter(PointerEvent(5f, 5f))
            child.dispatchPointerLeave(PointerEvent(5f, 5f))
            child.triggerKeyDown(KeyEvent(key = "Enter"))
            child.triggerKeyUp(KeyEvent(key = "Enter"))
            (child.nativeImpl as? W8CBaseNative)?.doubleClickCb?.invoke()
            (child.nativeImpl as? W8CBaseNative)?.wheelCb?.invoke(WheelEvent(0f, 0f, 0f, 10f))
            expect(ctxCount).toBe(1)
            expect(enterCount).toBe(1)
            expect(leaveCount).toBe(1)
            expect(keyDownCount).toBe(1)
            expect(keyUpCount).toBe(1)
            expect(dblCount).toBe(1)
            expect(wheelCount).toBe(1)

            // Popup hookMouseWhenPopupVisible + outside click dismiss
            var dismissed = 0
            val popup = Container().apply {
                hookMouseWhenPopupVisible = true
                onPopupOutsideClickDismiss = { dismissed++ }
            }
            root.addChild(popup)
            child.triggerClick()
            popup.hookMouseWhenPopupVisible = false
            expect(dismissed).toBe(1)

            // Timers & transitions
            val t1 = child.setTimeout(50) {}
            val t2 = child.setInterval(50) {}
            child.clearTimeout(t1)
            child.clearInterval(t2)
            child.stepTransitions(16f)
            child.finishTransitions()
            val anim = child.animate(durationMs = 50, onUpdate = {})
            child.cancelAnimations()
            expect(!anim.isRunning).toBe(true)
        } finally {
            ctx.dispose()
            win.dispose()
            GenericUI.activeFactory = prevFactory
        }
    }

    test("Badge contrast resolution, Table state sync, and HStack constraints & Spacers") {
        val prevFactory = GenericUI.activeFactory
        val factory = W8CControlFactory()
        GenericUI.activeFactory = factory

        val win = Window(title = "BadgeTableHStack")
        val darkHost = Container().apply {
            surfaceThemeOverride = ThemeMode.DARK
            style.backgroundColor = RgbaColor(18, 20, 26)
        }
        val badge1 = Badge("OK", BootstrapType.SUCCESS, pill = true).apply {
            style.color = RgbaColor(255, 255, 255)
        }
        val badge2 = Badge("Warn", BootstrapType.NONE, pill = false).apply {
            style.color = RgbaColor(15, 17, 22) // low contrast on dark -> overridden
        }
        val badge3 = Badge("Comp", BootstrapType.INFO).apply {
            style.backgroundColor = RgbaColor(240, 240, 240)
            style.color = RgbaColor(235, 235, 235) // low contrast on light -> overridden
        }
        val table = Table().apply {
            setColumns(listOf(TableColumn("k", "Key"), TableColumn("v", "Value")))
            setRows(listOf(TableRow("r1", listOf(TableCell("a"), TableCell("b")))))
            setColumnWeights(1f, 2f)
            isStriped = false
            isHoverable = false
        }
        val hstack = HStack(gapPx = 12).apply {
            gap = SpacingScale.S2
            flexWrap = FlexWrap.WRAP
        }
        val fillSpacer = Spacer(widthPx = 10, heightPx = 8, weight = 1f)
        val fixedSpacer = Spacer(widthPx = 16, heightPx = 12, weight = 0f)
        val c1 = Label("One")
        val c2 = Label("Two")
        val c3 = Label("Three")
        hstack.addChild(fillSpacer)
        hstack.addChild(fixedSpacer)
        hstack.addChild(c1, weight = 2f)
        hstack.addChild(
            c2,
            StackConstraint(
                weight = 0f,
                flexShrink = 0f,
                aspectRatio = 16f / 9f,
                shrinkCrossAxis = true,
                alignSelf = AlignSelf.CENTER,
                widthPx = 100,
                heightPx = 50,
                minWidthPx = 40,
                minHeightPx = 20,
                maxWidthPx = 200,
                maxHeightPx = 100
            )
        )
        hstack.insertChildWithConstraint(c3, 0, null)
        hstack.setChildWeight(c3, 1.5f)
        expect(hstack.getChildWeight(c3)).toBe(1.5f)
        expect(hstack.captureChildConstraint(c2)).toBeNotNull()
        hstack.clearChildConstraint(c2)

        darkHost.addChild(badge1)
        darkHost.addChild(badge2)
        darkHost.addChild(badge3)
        darkHost.addChild(table)
        darkHost.addChild(hstack)
        try {
            win.setContent(darkHost)
            win.show(factory)

            expect(badge1.isOnDarkSurface()).toBe(true)
            expect(badge2.resolveEffectivePillForegroundColor(darkTheme = true)).toEqual(RgbaColor.WHITE)
            expect(badge3.resolveEffectivePillForegroundColor(darkTheme = false)).toEqual(RgbaColor(33, 37, 41))
            badge1.onThemeChanged()
            badge1.bootstrap.type = BootstrapType.INFO

            expect(table.supportsFocus).toBe(true)
            expect(table.columnWeights.size).toBe(2)
            expect(table.getColumnWeights().size).toBe(2)
            expect(factory.lastTableNative?.headersState?.size).toBe(2)
            expect(factory.lastTableNative?.rowsState?.size).toBe(1)
            expect(factory.lastTableNative?.stripedState).toBe(false)
            expect(factory.lastTableNative?.hoverableState).toBe(false)
        } finally {
            win.dispose()
            GenericUI.activeFactory = prevFactory
        }
    }

    test("StyledSlider scrubbing/keyboard/constraints and LazyGridTree virtualization/filtering") {
        val prevFactory = GenericUI.activeFactory
        val factory = W8CControlFactory()
        GenericUI.activeFactory = factory

        val win = Window(title = "SliderTreeWin")
        val slider = StyledSlider(min = 0.0, max = 100.0, value = 25.0, step = 5.0)
        var scrubEvents = 0
        var changeEvents = 0
        slider.onUserScrub = { scrubEvents++ }
        slider.onChange = { changeEvents++ }

        val tree = LazyGridTree<String>(
            treeColumns = emptyList(), // falls back to defaultTreeColumns()
            estimatedRowHeightPx = 36f,
            overscanRows = 2
        )
        val rootNode = LazyGridTreeNode(
            id = "root",
            keyText = "Root",
            isBranch = true,
            isExpanded = true,
            lazyChildrenLoader = {
                listOf(
                    LazyGridTreeNode<String>(id = "child1", keyText = "Alpha", icon = "*").apply {
                        setTextCell(1, "Val1", badgeText = "NEW", tooltipText = "Tip1")
                        setComponentCell(2, Label("InlineComp"))
                    },
                    LazyGridTreeNode<String>(id = "child2", keyText = "Beta").apply {
                        setTextCell(1, "Val2")
                    }
                )
            }
        )
        tree.setRootNodes(listOf(rootNode))
        tree.indentStepPx = 24
        tree.showHeaderRow = true
        var selectedCount = 0
        var expandedCount = 0
        tree.onNodeSelected = { selectedCount++ }
        tree.onNodeExpansionChanged = { _, _ -> expandedCount++ }

        val host = Container().apply {
            addChild(slider)
            addChild(tree)
        }
        try {
            win.setContent(host)
            win.show(factory)

            // Slider bounds/min/max/scrub/keyboard + knob drag
            slider.min = 10.0
            slider.max = 90.0
            slider.performDefaultAction()
            slider.onPointerDown?.invoke(PointerEvent(x = 60f, y = 10f))
            slider.onPointerMove?.invoke(PointerEvent(x = 120f, y = 10f))
            slider.onPointerUp?.invoke(PointerEvent(x = 140f, y = 10f))
            val knob = slider.internalCompositeChildren()[2]
            knob.onPointerDown?.invoke(PointerEvent(x = 4f, y = 4f, screenX = 100f, screenY = 10f))
            knob.onPointerMove?.invoke(PointerEvent(x = 10f, y = 4f, screenX = 140f, screenY = 10f))
            knob.onPointerUp?.invoke(PointerEvent(x = 12f, y = 4f, screenX = 160f, screenY = 10f))
            slider.isFocused = true
            slider.onKeyDown?.invoke(KeyEvent("ArrowRight"))
            slider.onKeyDown?.invoke(KeyEvent("PageUp"))
            slider.onKeyDown?.invoke(KeyEvent("PageDown"))
            slider.onKeyDown?.invoke(KeyEvent("Home"))
            slider.onKeyDown?.invoke(KeyEvent("End"))
            slider.onKeyDown?.invoke(KeyEvent("ArrowLeft"))
            expect(scrubEvents > 0).toBe(true)
            expect(changeEvents > 0).toBe(true)

            // LazyGridTree expand/collapse/filter/select/columns
            expect(tree.rootNodes.size).toBe(1)
            expect(tree.visibleRowCount).toBe(3)
            expect(tree.selectNode("child1")).toBe(true)
            expect(tree.selectNode("missing")).toBe(false)
            expect(selectedCount).toBe(1)

            expect(tree.toggleExpanded("root")).toBe(false)
            expect(tree.setExpanded("root", true)).toBe(true)
            expect(tree.toggleExpanded("child1")).toBe(false) // leaf
            expect(expandedCount >= 2).toBe(true)

            tree.collapseAll(keepRootsExpanded = false)
            expect(tree.visibleRowCount).toBe(1)
            tree.expandAll()
            expect(tree.visibleRowCount).toBe(3)

            tree.filterQuery = "NEW"
            expect(tree.visibleRowCount).toBe(2) // root + child1
            tree.filterQuery = ""
            tree.setTreeColumns(
                listOf(
                    LazyGridTreeColumn("k", "Key", isTreeColumn = true),
                    LazyGridTreeColumn("v", "Val")
                )
            )
            tree.showHeaderRow = false
            expect(tree.treeColumns.size).toBe(2)
        } finally {
            slider.dispose()
            win.dispose()
            GenericUI.activeFactory = prevFactory
        }
    }

    it("testTransparentOutlinedBadgeRetainsTransparentBackgroundAndWhiteForeground") {
        val badge = Badge("4K", BootstrapType.NONE).apply {
            addClass("outlined-feature-badge")
        }
        val css = com.nexustools.genericui.style.css.CssStyleSheet.parse(
            """
            .outlined-feature-badge {
                background-color: transparent;
                border: 1px solid #ffffff;
                color: #ffffff;
            }
            """.trimIndent()
        )
        badge.applyStyleSheet(css)
        expect(badge.resolveEffectivePillBackgroundColor(darkTheme = true))
            .toEqual(com.nexustools.genericui.style.color.RgbaColor(0, 0, 0, 0))
        expect(badge.resolveEffectivePillForegroundColor(darkTheme = true))
            .toEqual(com.nexustools.genericui.style.color.RgbaColor.WHITE)
        expect(badge.getAttribute("data-badge-bg")).toEqual("rgba(0, 0, 0, ${0f.toString()})")
        expect(badge.getAttribute("data-badge-fg")).toEqual("rgb(255, 255, 255)")
    }
}
