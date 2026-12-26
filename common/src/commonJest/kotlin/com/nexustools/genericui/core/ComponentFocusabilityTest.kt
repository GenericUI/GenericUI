package com.nexustools.genericui.core

import com.nexustools.genericui.component.action.Button
import com.nexustools.genericui.component.action.styled.StyledButton
import com.nexustools.genericui.component.form.CheckBox
import com.nexustools.genericui.component.form.Select
import com.nexustools.genericui.component.form.Slider
import com.nexustools.genericui.component.form.styled.StyledSlider
import com.nexustools.genericui.component.form.TextField
import com.nexustools.genericui.component.layout.Container
import com.nexustools.genericui.component.layout.HStack
import com.nexustools.genericui.component.layout.VStack
import com.nexustools.genericui.component.lazy.LazyAdapter
import com.nexustools.genericui.component.lazy.LazyList
import com.nexustools.genericui.component.lazy.ViewHolder
import com.nexustools.genericui.component.shell.Window
import com.nexustools.genericui.component.surface.styled.StyledComponent
import com.nexustools.genericui.component.typography.Text
import com.nexustools.genericui.enums.bootstrap.*
import com.nexustools.genericui.enums.system.BackendTarget
import com.nexustools.genericui.enums.ui.Orientation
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
import com.nexustools.genericui.nativeimpl.dock.*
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
import com.nexustools.genericui.nativeimpl.shell.*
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

private open class RecordingNativeImpl(val prefix: String) : NativeImpl<Any> {
    override val nativeWidget: Any = Any()
    override val componentClassPrefix: String = prefix
    override var isDisposed: Boolean = false
    private var className: String = ""
    var visibleField = true
    var enabledField = true
    var hoveredField = false
    var focusedField = false
    var activeField = false
    var focusableField = true
    var setFocusableCallCount = 0
    private var tooltip: String? = null

    override fun dispose() { isDisposed = true }
    override fun setClass(className: String) { this.className = className }
    override fun getClass(): String = className
    override fun addClass(className: String) {}
    override fun removeClass(className: String) {}
    override fun hasClass(className: String): Boolean = false
    override fun setVisible(visible: Boolean) { this.visibleField = visible }
    override fun isVisible(): Boolean = visibleField
    override fun setEnabled(enabled: Boolean) { this.enabledField = enabled }
    override fun isEnabled(): Boolean = enabledField
    override fun setHoveredState(hovered: Boolean) { this.hoveredField = hovered }
    override fun isHoveredState(): Boolean = hoveredField
    override fun setFocusedState(focused: Boolean) { this.focusedField = focused }
    override fun isFocusedState(): Boolean = focusedField
    override fun setFocusable(focusable: Boolean) {
        setFocusableCallCount++
        this.focusableField = focusable
    }
    override fun isFocusable(): Boolean = focusableField
    override fun setActivePressedState(active: Boolean) { this.activeField = active }
    override fun isActivePressedState(): Boolean = activeField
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
private open class RecordingContainerImpl(prefix: String) : RecordingNativeImpl(prefix), ContainerNativeImpl<Any> {
    val attached = mutableListOf<NativeImpl<*>>()
    override fun addChildNative(childImpl: NativeImpl<*>, index: Int) {
        attached.removeAll { it === childImpl }
        attached.add(index.coerceIn(0, attached.size), childImpl)
    }
    override fun removeChildNative(childImpl: NativeImpl<*>) {
        attached.removeAll { it === childImpl }
    }
    override fun clearChildrenNative() { attached.clear() }
}
private class RecordingTextImpl : RecordingNativeImpl("text"), TextNativeImpl<Any> {
    private var text = ""
    private var maxLines: Int? = null
    override fun setText(text: String) { this.text = text }
    override fun getText(): String = text
    override fun setMaxLines(maxLines: Int?) { this.maxLines = maxLines }
    override fun getMaxLines(): Int? = maxLines
}
private class RecordingButtonImpl(prefix: String) : RecordingNativeImpl(prefix), ButtonNativeImpl<Any> {
    private var text = ""
    private var icon: String? = null
    override fun setText(text: String) { this.text = text }
    override fun getText(): String = text
    override fun setIcon(icon: String?) { this.icon = icon }
    override fun getIcon(): String? = icon
}
private class RecordingStyledButtonImpl(prefix: String) : RecordingNativeImpl(prefix), StyledButtonNativeImpl<Any> {
    private var text = ""
    private var icon: String? = null
    private var base = StyledVisualSpec()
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
private class RecordingStyledContainerImpl(prefix: String) : RecordingContainerImpl(prefix), StyledContainerNativeImpl<Any> {
    private var visuals = StyledVisualSpec()
    override fun setStyledVisuals(visuals: StyledVisualSpec) { this.visuals = visuals }
    override fun getStyledVisuals(): StyledVisualSpec = visuals
}
private class RecordingStyledComponentImpl(prefix: String) : RecordingNativeImpl(prefix), StyledComponentNativeImpl<Any> {
    private var base = StyledVisualSpec()
    private var hover: StyledVisualSpec? = null
    private var focus: StyledVisualSpec? = null
    private var active: StyledVisualSpec? = null
    private var disabled: StyledVisualSpec? = null
    override fun setStyledVisuals(visuals: StyledVisualSpec) { base = visuals }
    override fun getStyledVisuals(): StyledVisualSpec = base
    override fun setHoverVisuals(visuals: StyledVisualSpec?) { hover = visuals }
    override fun getHoverVisuals(): StyledVisualSpec? = hover
    override fun setFocusVisuals(visuals: StyledVisualSpec?) { focus = visuals }
    override fun getFocusVisuals(): StyledVisualSpec? = focus
    override fun setActiveVisuals(visuals: StyledVisualSpec?) { active = visuals }
    override fun getActiveVisuals(): StyledVisualSpec? = active
    override fun setDisabledVisuals(visuals: StyledVisualSpec?) { disabled = visuals }
    override fun getDisabledVisuals(): StyledVisualSpec? = disabled
}
private class RecordingTextInputImpl : RecordingNativeImpl("textinput"), TextInputNativeImpl<Any> {
    private var value = ""
    private var placeholder = ""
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
private class RecordingLazyListImpl : RecordingContainerImpl("lazylist"), LazyListNativeImpl<Any> {
    private var itemFactory: ((Int) -> NativeImpl<*>)? = null
    var itemCount: Int = 0
    override fun setOrientation(orientation: Orientation) {}
    override fun setItemCount(count: Int, itemFactory: (index: Int) -> NativeImpl<*>) {
        itemCount = count
        this.itemFactory = itemFactory
    }
    override fun notifyItemRangeChanged(startIndex: Int, count: Int) {}
    override fun scrollToIndex(index: Int) {}
}
private class RecordingWindowImpl : RecordingContainerImpl("window"), WindowNativeImpl<Any> {
    override val supportsCustomTitleBar: Boolean = true
    override val supportsEmbeddedMenuBarInTitleBar: Boolean = true
    override val supportsMultiWindow: Boolean = true
    override fun setTitle(title: String) {}
    override fun getTitle(): String = ""
    override fun setWindowSize(size: Size) {}
    override fun getWindowSize(): Size = Size(1280, 720)
    override fun setWindowState(state: WindowState) {}
    override fun getWindowState(): WindowState = WindowState.NORMAL
    override fun setFullscreen(fullscreen: Boolean, cutoutMode: DisplayCutoutMode) {}
    override fun isFullscreen(): Boolean = false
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
private class RecordingFactory : NativeFactory {
    private fun unsupported(): Nothing = throw UnsupportedOperationException("Unused in test")
    override val backendTarget: BackendTarget = BackendTarget.Swing
    override fun createApplication(): ApplicationNativeImpl<*> = unsupported()
    override fun createWindow(): WindowNativeImpl<*> = RecordingWindowImpl()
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
    override fun createContainer(classPrefix: String): ContainerNativeImpl<*> = RecordingContainerImpl(classPrefix)
    override fun createStyledContainer(classPrefix: String, tagName: String): StyledContainerNativeImpl<*> = RecordingStyledContainerImpl(classPrefix)
    override fun createStyledComponent(classPrefix: String, tagName: String): StyledComponentNativeImpl<*> = RecordingStyledComponentImpl(classPrefix)
    override fun createBookContainer(): BookContainerNativeImpl<*> = unsupported()
    override fun createScrollView(): ScrollViewNativeImpl<*> = unsupported()
    override fun createDivider(): DividerNativeImpl<*> = unsupported()
    override fun createText(tagName: String, classPrefix: String): TextNativeImpl<*> = RecordingTextImpl()
    override fun createMarkdownView(): MarkdownViewNativeImpl<*> = unsupported()
    override fun createImage(): ImageNativeImpl<*> = unsupported()
    override fun createTable(): TableNativeImpl<*> = unsupported()
    override fun createButton(classPrefix: String): ButtonNativeImpl<*> = RecordingButtonImpl(classPrefix)
    override fun createStyledButton(classPrefix: String): StyledButtonNativeImpl<*> = RecordingStyledButtonImpl(classPrefix)
    override fun createDropdown(): DropdownNativeImpl<*> = unsupported()
    override fun createTextInput(multiline: Boolean): TextInputNativeImpl<*> = RecordingTextInputImpl()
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
    override fun createLazyList(): LazyListNativeImpl<*> = RecordingLazyListImpl()
    override fun createLazyGrid(): LazyGridNativeImpl<*> = unsupported()
    override fun createTreeView(): TreeViewNativeImpl<*> = unsupported()
    override fun createPermissionManager(): PermissionManagerNativeImpl = unsupported()
    override fun createSystemTray(): SystemTrayNativeImpl = unsupported()
    override fun createNetworkMonitor(): NetworkMonitorNativeImpl = unsupported()
}
private class SpyButton(text: String) : Button(text) {
    var setFocusableCalls = 0
    override fun setFocusable(focusable: Boolean) {
        setFocusableCalls++
        super.setFocusable(focusable)
    }
}

@JestSuite
val componentFocusabilitySuite: JestSuiteNode = jestSuite("ComponentFocusabilityTest") {
    afterEach {

        InputFocusManager.reset()
        GenericUI.resetForTests()

    }


    it("nonFocusableLeafSilentlyIgnoresSetFocusableAndRejectsFocus") {

        val factory = RecordingFactory()
        val text = Text("Static label")
        val styledLeaf = StyledComponent("decor")

        expect(text.supportsFocus).toBe(false)
        expect(text.isFocusable).toBe(false)
        expect(styledLeaf.supportsFocus).toBe(false)
        expect(styledLeaf.isFocusable).toBe(false)

        text.setFocusable(true)
        expect(text.isFocusable).toBe(false)
        text.isFocusable = false
        expect(text.isFocusable).toBe(false)
        text.isFocused = true
        expect(text.isFocused).toBe(false)

        val root = Container().apply {
            addChild(text)
            addChild(styledLeaf)
        }
        Window().apply { setContent(root) }.show(factory)

        val textNative = text.nativeImpl as RecordingTextImpl
        val leafNative = styledLeaf.nativeImpl as RecordingStyledComponentImpl
        expect(textNative.setFocusableCallCount).toEqual(0)
        expect(leafNative.setFocusableCallCount).toEqual(0)

        text.setFocusable(false)
        styledLeaf.setFocusable(true)
        expect(textNative.setFocusableCallCount).toEqual(0)
        expect(leafNative.setFocusableCallCount).toEqual(0)

    }


    it("focusableControlDisablesFocusClearsInputFocusAndRejectsRefocus") {

        val factory = RecordingFactory()
        val button = Button("Play")
        val textField = TextField(value = "hello")
        val checkBox = CheckBox("Check")
        val select = Select()
        val slider = Slider()

        expect(button.supportsFocus && button.isFocusable).toBe(true)
        expect(textField.supportsFocus && textField.isFocusable).toBe(true)
        expect(checkBox.supportsFocus && checkBox.isFocusable).toBe(true)
        expect(select.supportsFocus && select.isFocusable).toBe(true)
        expect(slider.supportsFocus && slider.isFocusable).toBe(true)

        val root = VStack().apply {
            addChild(button)
            addChild(textField)
        }
        Window().apply { setContent(root) }.show(factory)

        val textNative = textField.nativeImpl as RecordingTextInputImpl
        expect(textNative.focusableField).toBe(true)

        textField.isFocused = true
        expect(textField.isFocused).toBe(true)
        expect(InputFocusManager.focusedComponent === textField).toBe(true)
        expect(InputFocusManager.isTypingInTextInput).toBe(true)

        textField.setFocusable(false)
        expect(textField.isFocusable).toBe(false)
        expect(textField.isFocused).toBe(false)
        expect(textNative.focusableField).toBe(false)
        expect(textNative.focusedField).toBe(false)
        expect(InputFocusManager.focusedComponent).toBeNull()
        expect(InputFocusManager.isTypingInTextInput).toBe(false)

        textField.isFocused = true
        expect(textField.isFocused).toBe(false)
        expect(textNative.focusedField).toBe(false)

        textField.setFocusable(true)
        expect(textField.isFocusable).toBe(true)
        expect(textNative.focusableField).toBe(true)
        textField.isFocused = true
        expect(textField.isFocused).toBe(true)
        expect(InputFocusManager.focusedComponent === textField).toBe(true)

    }


    it("containerSetFocusablePreservesChildLocalFocusableStateWithoutCallingChildSetFocusable") {

        val factory = RecordingFactory()
        val btnEnabled = SpyButton("Enabled")
        val btnSelfDisabled = SpyButton("Self Disabled").apply {
            setFocusable(false)
        }
        val nestedBtn = SpyButton("Nested")
        val label = Text("Non-focusable")

        expect(btnEnabled.setFocusableCalls).toEqual(0)
        expect(btnSelfDisabled.setFocusableCalls).toEqual(1)
        expect(btnSelfDisabled.isFocusable).toBe(false)

        val nestedRow = HStack().apply { addChild(nestedBtn) }
        val container = VStack().apply {
            addChild(btnEnabled)
            addChild(btnSelfDisabled)
            addChild(nestedRow)
            addChild(label)
        }
        Window().apply { setContent(container) }.show(factory)

        val btnEnabledNative = btnEnabled.nativeImpl as RecordingButtonImpl
        val btnSelfDisabledNative = btnSelfDisabled.nativeImpl as RecordingButtonImpl
        val nestedBtnNative = nestedBtn.nativeImpl as RecordingButtonImpl
        val labelNative = label.nativeImpl as RecordingTextImpl

        expect(btnEnabledNative.focusableField).toBe(true)
        expect(btnSelfDisabledNative.focusableField).toBe(false)
        expect(nestedBtnNative.focusableField).toBe(true)

        btnEnabled.isFocused = true
        expect(btnEnabled.isFocused).toBe(true)

        container.setFocusable(false)
        expect(container.isFocusable).toBe(false)
        expect(btnEnabled.isFocusable).toBe(false)
        expect(btnEnabled.isFocused).toBe(false)
        expect(btnEnabledNative.focusableField).toBe(false)
        expect(btnSelfDisabled.isFocusable).toBe(false)
        expect(btnSelfDisabledNative.focusableField).toBe(false)
        expect(nestedRow.isFocusable).toBe(false)
        expect(nestedBtn.isFocusable).toBe(false)
        expect(nestedBtnNative.focusableField).toBe(false)
        expect(label.isFocusable).toBe(false)
        expect(labelNative.setFocusableCallCount).toEqual(0)

        // Container must NEVER call child.setFocusable(...)
        expect(btnEnabled.setFocusableCalls).toEqual(0)
        expect(btnSelfDisabled.setFocusableCalls).toEqual(1)
        expect(nestedBtn.setFocusableCalls).toEqual(0)

        // Dynamic attachment while container is non-focusable inherits false; detachment restores true
        val dynamicBtn = SpyButton("Dynamic")
        container.addChild(dynamicBtn)
        expect(dynamicBtn.isFocusable).toBe(false)
        expect(dynamicBtn.setFocusableCalls).toEqual(0)
        container.removeChild(dynamicBtn)
        expect(dynamicBtn.isFocusable).toBe(true)

        // Re-enabling container restores focusable siblings while keeping btnSelfDisabled non-focusable
        container.setFocusable(true)
        expect(container.isFocusable).toBe(true)
        expect(btnEnabled.isFocusable).toBe(true)
        expect(btnEnabledNative.focusableField).toBe(true)
        expect(nestedRow.isFocusable).toBe(true)
        expect(nestedBtn.isFocusable).toBe(true)
        expect(nestedBtnNative.focusableField).toBe(true)
        expect(btnSelfDisabled.isFocusable).toBe(false)
        expect(btnSelfDisabledNative.focusableField).toBe(false)
        expect(btnEnabled.setFocusableCalls).toEqual(0)
        expect(btnSelfDisabled.setFocusableCalls).toEqual(1)
        expect(nestedBtn.setFocusableCalls).toEqual(0)

    }


    it("lazyListPropagatesFocusableAcrossPrewarmedActiveAndRecycledHolders") {

        val factory = RecordingFactory()
        val lazyList = LazyList(orientation = Orientation.VERTICAL, estimatedItemExtentPx = 50f, overscanItems = 1)
        val buttonsByIndex = linkedMapOf<Int, Button>()
        lazyList.setItems(
            count = 20,
            onLoadItem = { idx ->
                Button("Item $idx").also { btn ->
                    if (idx == 1) btn.setFocusable(false)
                    buttonsByIndex[idx] = btn
                }
            }
        )

        Window().apply { setContent(Container().apply { addChild(lazyList) }) }.show(factory)

        // Index 0 is active and focusable; index 1 explicitly setFocusable(false)
        expect(buttonsByIndex[0]!!.isFocusable).toBe(true)
        expect(buttonsByIndex[1]!!.isFocusable).toBe(false)

        lazyList.setFocusable(false)
        expect(lazyList.isFocusable).toBe(false)
        for ((_, btn) in buttonsByIndex) {
            expect(btn.isFocusable).toBe(false)
        }

        // Scroll to load later items while LazyList is non-focusable
        lazyList.onViewportChanged(scrollOffsetPx = 600f, viewportExtentPx = 200f)
        val loadedAfterScroll = lazyList.loadedItemIndices.mapNotNull { buttonsByIndex[it] }
        expect(loadedAfterScroll.isNotEmpty()).toBe(true)
        for (btn in loadedAfterScroll) {
            expect(btn.isFocusable).toBe(false)
        }

        // Re-enable focusability on LazyList and test adapter recycling
        lazyList.setFocusable(true)
        for (idx in lazyList.loadedItemIndices) {
            expect(buttonsByIndex[idx]!!.isFocusable).toBe(true)
        }

        val recycledList = LazyList(orientation = Orientation.VERTICAL, estimatedItemExtentPx = 50f, overscanItems = 0)
        val createdHolders = mutableListOf<ViewHolder>()
        recycledList.adapter = object : LazyAdapter<ViewHolder>() {
            override fun getItemCount(): Int = 10
            override fun onCreateViewHolder(viewType: Int): ViewHolder =
                ViewHolder(Button("Pooled"), viewType).also { createdHolders.add(it) }
            override fun onBindViewHolder(holder: ViewHolder, position: Int) {
                (holder.itemView as Button).text = "Item $position"
            }
        }
        Window().apply { setContent(Container().apply { addChild(recycledList) }) }.show(factory)
        recycledList.setFocusable(false)
        recycledList.onViewportChanged(scrollOffsetPx = 400f, viewportExtentPx = 100f)
        expect(recycledList.loadedItemIndices.isNotEmpty()).toBe(true)
        for (child in recycledList.children) {
            expect(child.isFocusable).toBe(false)
        }

    }


    it("styledSliderDelegatesFocusStrictlyToKnobButton") {

        val factory = RecordingFactory()
        val slider = StyledSlider(min = 0.0, max = 100.0, value = 25.0, step = 5.0)
        val track = slider.internalTrackButton()
        val progress = slider.internalProgressSegment()
        val knob = slider.internalKnobButton()

        expect(slider.supportsFocus).toBe(true)
        expect(slider.isFocusable).toBe(true)
        expect(track.isFocusable).toBe(false)
        expect(progress.isFocusable).toBe(false)
        expect(knob.isFocusable).toBe(true)
        expect(slider.getAttribute("tabindex")).toBeNull()
        expect(track.getAttribute("tabindex")).toBeNull()
        expect(knob.getAttribute("tabindex")).toBeNull()

        Window().apply { setContent(Container().apply { addChild(slider) }) }.show(factory)

        val knobNative = knob.nativeImpl as RecordingStyledButtonImpl
        val trackNative = track.nativeImpl as RecordingStyledButtonImpl
        val sliderNative = slider.nativeImpl as RecordingStyledContainerImpl

        expect(knobNative.focusableField).toBe(true)
        expect(trackNative.focusableField).toBe(false)
        expect(sliderNative.setFocusableCallCount).toEqual(0)

        slider.isFocused = true
        expect(slider.isFocused).toBe(true)
        expect(knob.isFocused).toBe(true)
        expect(track.isFocused).toBe(false)

        slider.setFocusable(false)
        expect(slider.isFocusable).toBe(false)
        expect(slider.isFocused).toBe(false)
        expect(knob.isFocusable).toBe(false)
        expect(knob.isFocused).toBe(false)
        expect(knobNative.focusableField).toBe(false)
        expect(sliderNative.setFocusableCallCount).toEqual(0)

        slider.isFocused = true
        expect(slider.isFocused).toBe(false)
        expect(knob.isFocused).toBe(false)

        slider.setFocusable(true)
        expect(slider.isFocusable).toBe(true)
        expect(knob.isFocusable).toBe(true)
        expect(knobNative.focusableField).toBe(true)
        // Track stays permanently non-focusable
        expect(track.isFocusable).toBe(false)
        expect(trackNative.focusableField).toBe(false)

    }


    it("containerSetFocusableNotifiesContainerAndNestedContainerNativeImpls") {

        val factory = RecordingFactory()
        val nestedHStack = HStack()
        val nestedLazyList = LazyList(orientation = Orientation.VERTICAL, estimatedItemExtentPx = 50f, overscanItems = 0)
        val selfBlockedVStack = VStack().apply {
            setFocusable(false)
        }
        val root = VStack().apply {
            addChild(nestedHStack)
            addChild(nestedLazyList)
            addChild(selfBlockedVStack)
        }
        Window().apply { setContent(root) }.show(factory)

        val rootNative = root.nativeImpl as RecordingContainerImpl
        val hStackNative = nestedHStack.nativeImpl as RecordingContainerImpl
        val lazyNative = nestedLazyList.nativeImpl as RecordingLazyListImpl
        val selfBlockedNative = selfBlockedVStack.nativeImpl as RecordingContainerImpl

        // Default focusable containers do NOT call impl.setFocusable(true) on mount,
        // while an already-blocked container syncs impl.setFocusable(false) on mount.
        expect(rootNative.setFocusableCallCount).toEqual(0)
        expect(hStackNative.setFocusableCallCount).toEqual(0)
        expect(lazyNative.setFocusableCallCount).toEqual(0)
        expect(selfBlockedNative.setFocusableCallCount).toEqual(1)
        expect(selfBlockedNative.focusableField).toBe(false)

        root.setFocusable(false)
        expect(root.isFocusable).toBe(false)
        expect(rootNative.focusableField).toBe(false)
        expect(rootNative.setFocusableCallCount).toEqual(1)
        expect(nestedHStack.isFocusable).toBe(false)
        expect(hStackNative.focusableField).toBe(false)
        expect(hStackNative.setFocusableCallCount).toEqual(1)
        expect(nestedLazyList.isFocusable).toBe(false)
        expect(lazyNative.focusableField).toBe(false)
        expect(lazyNative.setFocusableCallCount).toEqual(1)
        expect(selfBlockedVStack.isFocusable).toBe(false)
        expect(selfBlockedNative.focusableField).toBe(false)
        expect(selfBlockedNative.setFocusableCallCount).toEqual(1)

        root.setFocusable(true)
        expect(root.isFocusable).toBe(true)
        expect(rootNative.focusableField).toBe(true)
        expect(rootNative.setFocusableCallCount).toEqual(2)
        expect(nestedHStack.isFocusable).toBe(true)
        expect(hStackNative.focusableField).toBe(true)
        expect(hStackNative.setFocusableCallCount).toEqual(2)
        expect(nestedLazyList.isFocusable).toBe(true)
        expect(lazyNative.focusableField).toBe(true)
        expect(lazyNative.setFocusableCallCount).toEqual(2)
        expect(selfBlockedVStack.isFocusable).toBe(false)
        expect(selfBlockedNative.focusableField).toBe(false)
        expect(selfBlockedNative.setFocusableCallCount).toEqual(1)

    }


    it("containerMountedInsideBlockedAncestorSyncsNativeFocusableFalseOnMount") {

        val factory = RecordingFactory()
        val root = VStack()
        Window().apply { setContent(root) }.show(factory)

        root.setFocusable(false)
        expect(root.isFocusable).toBe(false)

        val dynamicContainer = HStack()
        val dynamicNestedVStack = VStack()
        val dynamicBtn = Button("Dynamic")
        dynamicNestedVStack.addChild(dynamicBtn)
        dynamicContainer.addChild(dynamicNestedVStack)

        root.addChild(dynamicContainer)

        val dynamicContainerNative = dynamicContainer.nativeImpl as RecordingContainerImpl
        val dynamicNestedNative = dynamicNestedVStack.nativeImpl as RecordingContainerImpl
        val dynamicBtnNative = dynamicBtn.nativeImpl as RecordingButtonImpl

        expect(dynamicContainer.isFocusable).toBe(false)
        expect(dynamicContainerNative.focusableField).toBe(false)
        expect(dynamicContainerNative.setFocusableCallCount).toEqual(1)
        expect(dynamicNestedVStack.isFocusable).toBe(false)
        expect(dynamicNestedNative.focusableField).toBe(false)
        expect(dynamicNestedNative.setFocusableCallCount).toEqual(1)
        expect(dynamicBtn.isFocusable).toBe(false)
        expect(dynamicBtnNative.focusableField).toBe(false)
        expect(dynamicBtnNative.setFocusableCallCount).toEqual(1)

        root.setFocusable(true)
        expect(dynamicContainer.isFocusable).toBe(true)
        expect(dynamicContainerNative.focusableField).toBe(true)
        expect(dynamicContainerNative.setFocusableCallCount).toEqual(2)
        expect(dynamicNestedVStack.isFocusable).toBe(true)
        expect(dynamicNestedNative.focusableField).toBe(true)
        expect(dynamicNestedNative.setFocusableCallCount).toEqual(2)
        expect(dynamicBtn.isFocusable).toBe(true)
        expect(dynamicBtnNative.focusableField).toBe(true)
        expect(dynamicBtnNative.setFocusableCallCount).toEqual(2)

    }


    it("childWithFocusableOverrideTrueIsBlockedByNonFocusableAncestorAndRestoredOnReenable") {

        val factory = RecordingFactory()
        val decor = StyledComponent("decor").apply {
            focusableOverride = true
        }
        val btn = Button("OverrideBtn").apply {
            focusableOverride = true
        }
        val slider = StyledSlider(min = 0.0, max = 100.0, value = 50.0).apply {
            focusableOverride = true
        }
        val container = VStack().apply {
            addChild(decor)
            addChild(btn)
            addChild(slider)
        }
        Window().apply { setContent(container) }.show(factory)

        val decorNative = decor.nativeImpl as RecordingStyledComponentImpl
        val btnNative = btn.nativeImpl as RecordingButtonImpl
        val sliderNative = slider.nativeImpl as RecordingStyledContainerImpl

        expect(decor.isFocusable).toBe(true)
        expect(decorNative.focusableField).toBe(true)
        expect(decorNative.setFocusableCallCount).toEqual(1)
        expect(btn.isFocusable).toBe(true)
        expect(btnNative.focusableField).toBe(true)
        expect(slider.isFocusable).toBe(true)
        expect(sliderNative.setFocusableCallCount).toEqual(0)

        decor.isFocused = true
        expect(decor.isFocused).toBe(true)

        container.setFocusable(false)
        expect(decor.isFocusable).toBe(false)
        expect(decor.isFocused).toBe(false)
        expect(decorNative.focusableField).toBe(false)
        expect(decorNative.focusedField).toBe(false)
        expect(decorNative.setFocusableCallCount).toEqual(2)
        expect(btn.isFocusable).toBe(false)
        expect(btnNative.focusableField).toBe(false)
        expect(slider.isFocusable).toBe(false)
        expect(sliderNative.setFocusableCallCount).toEqual(0)

        container.setFocusable(true)
        expect(decor.isFocusable).toBe(true)
        expect(decorNative.focusableField).toBe(true)
        expect(decorNative.setFocusableCallCount).toEqual(3)
        expect(btn.isFocusable).toBe(true)
        expect(btnNative.focusableField).toBe(true)
        expect(slider.isFocusable).toBe(true)
        expect(sliderNative.setFocusableCallCount).toEqual(0)

    }
}
