package com.nexustools.genericui

import com.nexustools.genericui.component.action.Button
import com.nexustools.genericui.component.action.IButton
import com.nexustools.genericui.component.action.setOnClick
import com.nexustools.genericui.component.action.styled.StyledButton
import com.nexustools.genericui.component.form.ISlider
import com.nexustools.genericui.component.form.ITextArea
import com.nexustools.genericui.component.form.ITextField
import com.nexustools.genericui.component.form.NumberField
import com.nexustools.genericui.component.form.PasswordField
import com.nexustools.genericui.component.form.RangeSlider
import com.nexustools.genericui.component.form.SearchField
import com.nexustools.genericui.component.form.Slider
import com.nexustools.genericui.component.form.TextArea
import com.nexustools.genericui.component.form.TextField
import com.nexustools.genericui.component.form.styled.StyledSlider
import com.nexustools.genericui.component.form.styled.StyledTextArea
import com.nexustools.genericui.component.form.styled.StyledTextField
import com.nexustools.genericui.component.layout.Container
import com.nexustools.genericui.component.shell.Window
import com.nexustools.genericui.component.typography.ILabelTarget
import com.nexustools.genericui.core.GenericUI
import com.nexustools.genericui.core.NativeFactory
import com.nexustools.genericui.core.NativeImpl
import com.nexustools.genericui.enums.bootstrap.AlignItems
import com.nexustools.genericui.enums.bootstrap.AlignSelf
import com.nexustools.genericui.enums.bootstrap.BootstrapSize
import com.nexustools.genericui.enums.bootstrap.BootstrapType
import com.nexustools.genericui.enums.bootstrap.BorderRadiusStyle
import com.nexustools.genericui.enums.bootstrap.DisplayMode
import com.nexustools.genericui.enums.bootstrap.FlexDirection
import com.nexustools.genericui.enums.bootstrap.FlexWrap
import com.nexustools.genericui.enums.bootstrap.FontWeight
import com.nexustools.genericui.enums.bootstrap.JustifyContent
import com.nexustools.genericui.enums.bootstrap.OverflowBehavior
import com.nexustools.genericui.enums.bootstrap.PositionMode
import com.nexustools.genericui.enums.bootstrap.ShadowElevation
import com.nexustools.genericui.enums.bootstrap.SpacingScale
import com.nexustools.genericui.enums.bootstrap.TextAlignment
import com.nexustools.genericui.enums.bootstrap.TextOverflow
import com.nexustools.genericui.enums.bootstrap.TextTransform
import com.nexustools.genericui.enums.css.CssBorderStyle
import com.nexustools.genericui.enums.system.BackendTarget
import com.nexustools.genericui.enums.window.DisplayCutoutMode
import com.nexustools.genericui.enums.window.WindowState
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
import com.nexustools.genericui.style.color.RgbaColor
import com.nexustools.genericui.style.css.ComputedStyle
import com.nexustools.genericui.style.css.CssFontFamily
import com.nexustools.genericui.style.css.CssStyleSheet
import com.nexustools.genericui.style.css.StyledVisualSpec
import com.nexustools.genericui.style.gradient.Gradient.LinearGradient
import com.nexustools.genericui.style.policy.AestheticStylePolicy
import com.nexustools.genericui.window.TitleBar
import com.nexustools.genericui.window.WindowConfiguration
import com.nexustools.knode.jest.dsl.JestSuite
import com.nexustools.knode.jest.dsl.JestSuiteNode
import com.nexustools.knode.jest.dsl.jestSuite

private open class StfStubNativeImpl(prefix: String) : NativeImpl<Any> {
    override val nativeWidget: Any = prefix
    override val componentClassPrefix: String = prefix
    override var isDisposed: Boolean = false
    val attributes = mutableMapOf<String, String>()
    var hoverState: Boolean = false
    var focusState: Boolean = false
    var activeState: Boolean = false
    private var className: String = ""
    private var visible: Boolean = true
    private var enabled: Boolean = true
    private var opacity: Float = 1f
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
    override fun setTooltipText(tooltip: String?) { this.tooltip = tooltip }
    override fun getTooltipText(): String? = tooltip
    override fun getBounds(): Rect = Rect.ZERO
    override fun applyComputedStyle(style: ComputedStyle) {}
    override fun setAttribute(name: String, value: String?) {
        if (value == null) attributes.remove(name) else attributes[name] = value
    }
    override fun isHoveredState(): Boolean = hoverState
    override fun isFocusedState(): Boolean = focusState
    override fun setFocusedState(focused: Boolean) { focusState = focused }
    override fun isActivePressedState(): Boolean = activeState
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
private class RecordingContainerNativeImpl(prefix: String) : StfStubNativeImpl(prefix), ContainerNativeImpl<Any> {
    override fun addChildNative(childImpl: NativeImpl<*>, index: Int) {}
    override fun removeChildNative(childImpl: NativeImpl<*>) {}
    override fun clearChildrenNative() {}
}
private class RecordingWindowNativeImpl : StfStubNativeImpl("window"), WindowNativeImpl<Any> {
    override val supportsCustomTitleBar: Boolean = true
    override val supportsEmbeddedMenuBarInTitleBar: Boolean = true
    override val supportsMultiWindow: Boolean = true
    private var title: String = ""
    private var size: Size = Size(800, 600)
    private var state: WindowState = WindowState.NORMAL
    private var fullscreen: Boolean = false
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
private open class RecordingTextInputNativeImpl(
    val initialMultiline: Boolean,
    prefix: String
) : StfStubNativeImpl(prefix), TextInputNativeImpl<Any> {
    private var currentValue: String = ""
    private var currentPlaceholder: String = ""
    private var currentLabel: String? = null
    var readOnlyFlag: Boolean = false
    var passwordFlag: Boolean = false
    var multilineFlag: Boolean = initialMultiline
    var onValueChangedListener: ((String) -> Unit)? = null
    var onSubmitListener: ((String) -> Unit)? = null

    override fun setValue(value: String) { currentValue = value }
    override fun getValue(): String = currentValue
    override fun setPlaceholder(placeholder: String) { currentPlaceholder = placeholder }
    override fun getPlaceholder(): String = currentPlaceholder
    override fun setLabel(label: String?) { currentLabel = label }
    override fun getLabel(): String? = currentLabel
    override fun setReadOnly(readOnly: Boolean) { readOnlyFlag = readOnly }
    override fun setPasswordMode(password: Boolean) { passwordFlag = password }
    override fun setMultiline(multiline: Boolean) { multilineFlag = multiline }
    override fun setOnValueChanged(listener: ((String) -> Unit)?) { onValueChangedListener = listener }
    override fun setOnSubmit(listener: ((String) -> Unit)?) { onSubmitListener = listener }
}
private class RecordingStyledTextInputNativeImpl(
    multiline: Boolean,
    prefix: String
) : RecordingTextInputNativeImpl(multiline, prefix), StyledTextInputNativeImpl<Any> {
    private var baseVisuals: StyledVisualSpec = StyledVisualSpec.EMPTY
    private var hoverVisuals: StyledVisualSpec? = null
    private var focusVisuals: StyledVisualSpec? = null
    private var activeVisuals: StyledVisualSpec? = null
    private var disabledVisuals: StyledVisualSpec? = null
    var setBaseVisualsCalls: Int = 0
        private set

    override fun setBaseVisuals(visuals: StyledVisualSpec) {
        setBaseVisualsCalls++
        baseVisuals = visuals
    }
    override fun getBaseVisuals(): StyledVisualSpec = baseVisuals
    override fun setHoverVisuals(visuals: StyledVisualSpec?) { hoverVisuals = visuals }
    override fun getHoverVisuals(): StyledVisualSpec? = hoverVisuals
    override fun setFocusVisuals(visuals: StyledVisualSpec?) { focusVisuals = visuals }
    override fun getFocusVisuals(): StyledVisualSpec? = focusVisuals
    override fun setActiveVisuals(visuals: StyledVisualSpec?) { activeVisuals = visuals }
    override fun getActiveVisuals(): StyledVisualSpec? = activeVisuals
    override fun setDisabledVisuals(visuals: StyledVisualSpec?) { disabledVisuals = visuals }
    override fun getDisabledVisuals(): StyledVisualSpec? = disabledVisuals
}
private class RecordingFormFactory : NativeFactory {
    val plainInputs = mutableListOf<RecordingTextInputNativeImpl>()
    val styledInputs = mutableListOf<RecordingStyledTextInputNativeImpl>()
    override val backendTarget: BackendTarget = BackendTarget.Windows
    private fun unsupported(): Nothing = throw UnsupportedOperationException("Unused in StyledTextFieldAndTextAreaTest")
    override fun createApplication(): ApplicationNativeImpl<*> = unsupported()
    override fun createWindow(): WindowNativeImpl<*> = RecordingWindowNativeImpl()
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
    override fun createContainer(classPrefix: String): ContainerNativeImpl<*> = RecordingContainerNativeImpl(classPrefix)
    override fun createStyledContainer(classPrefix: String, tagName: String): StyledContainerNativeImpl<*> = unsupported()
    override fun createStyledComponent(classPrefix: String, tagName: String): StyledComponentNativeImpl<*> = unsupported()
    override fun createBookContainer(): BookContainerNativeImpl<*> = unsupported()
    override fun createScrollView(): ScrollViewNativeImpl<*> = unsupported()
    override fun createDivider(): DividerNativeImpl<*> = unsupported()
    override fun createText(tagName: String, classPrefix: String): TextNativeImpl<*> = unsupported()
    override fun createMarkdownView(): MarkdownViewNativeImpl<*> = unsupported()
    override fun createImage(): ImageNativeImpl<*> = unsupported()
    override fun createTable(): TableNativeImpl<*> = unsupported()
    override fun createButton(classPrefix: String): ButtonNativeImpl<*> = unsupported()
    override fun createStyledButton(classPrefix: String): StyledButtonNativeImpl<*> = unsupported()
    override fun createDropdown(): DropdownNativeImpl<*> = unsupported()
    override fun createTextInput(multiline: Boolean): TextInputNativeImpl<*> =
        RecordingTextInputNativeImpl(multiline, "form-control").also { plainInputs.add(it) }
    override fun createStyledTextInput(multiline: Boolean, classPrefix: String): StyledTextInputNativeImpl<*> =
        RecordingStyledTextInputNativeImpl(multiline, classPrefix).also { styledInputs.add(it) }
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
val styledTextFieldAndTextAreaSuite: JestSuiteNode = jestSuite("StyledTextFieldAndTextAreaTest") {
    var savedActiveFactory: NativeFactory? = null

    beforeEach {

        savedActiveFactory = GenericUI.activeFactory

    }

    afterEach {

        GenericUI.activeFactory = savedActiveFactory

    }


    it("uniform component interfaces work polymorphically across native and styled controls") {

        var buttonClicks = 0
        val buttons: List<IButton> = listOf(Button("Native"), StyledButton("Styled"))
        buttons.forEach { button ->
            expect(button is ILabelTarget).toBe(true)
            button.setOnClick { buttonClicks++ }
            button.click()
            button.isDisabled = true
            expect(button.isEnabled).toBe(false)
            button.isDisabled = false
            expect(button.isEnabled).toBe(true)
        }
        expect(buttonClicks).toEqual(2)

        val sliderValues = mutableListOf<Double>()
        val sliders: List<ISlider> = listOf(
            Slider(min = 0.0, max = 100.0, value = 10.0, step = 5.0),
            RangeSlider(min = 0.0, max = 100.0, minValue = 20.0, maxValue = 80.0, step = 10.0),
            StyledSlider(min = 0.0, max = 100.0, value = 30.0, step = 10.0)
        )
        sliders.forEachIndexed { index, slider ->
            expect(slider is ILabelTarget).toBe(true)
            val target = 50.0 + index * 10.0
            slider.onValueChanged = { sliderValues.add(it) }
            slider.value = target - 10.0
            expect(slider.value).toEqual(target - 10.0)
            when (slider) {
                is Slider -> slider.dispatchUserValueChange(target)
                is StyledSlider -> slider.value = target
            }
            expect(slider.value).toEqual(target)
        }
        // Slider & RangeSlider stay silent on programmatic .value= (avoiding feedback loops), while StyledSlider notifies.
        expect(sliderValues).toEqual(listOf(50.0, 60.0, 60.0, 70.0))

        val formFactory = RecordingFormFactory()
        val formWindow = Window("Uniform Fields")
        val formRoot = Container()
        val fieldChanges = mutableListOf<String>()
        val fields: List<ITextField> = listOf(
            TextField(value = "a", placeholder = "p1", label = "L1"),
            StyledTextField(value = "b", placeholder = "p2", label = "L2"),
            TextArea(value = "c", placeholder = "p3", rows = 3, label = "L3"),
            StyledTextArea(value = "d", placeholder = "p4", rows = 6, label = "L4")
        )
        fields.forEach { formRoot.addChild(it.labelTargetComponent) }
        formWindow.setContent(formRoot)
        formWindow.show(formFactory)
        fields.forEachIndexed { idx, field ->
            expect(field is ILabelTarget).toBe(true)
            field.isReadOnly = idx % 2 == 1
            field.onValueChanged = { fieldChanges.add(it) }
            field.value = "next-$idx"
            expect(field.value).toEqual("next-$idx")
            val native = field.labelTargetComponent.nativeImpl as RecordingTextInputNativeImpl
            native.onValueChangedListener?.invoke("typed-$idx")
        }
        expect(fieldChanges).toEqual(listOf("typed-0", "typed-1", "typed-2", "typed-3"))

        val areas: List<ITextArea> = listOf(
            TextArea(rows = 2),
            StyledTextArea(rows = 5)
        )
        expect(areas[0].rows).toEqual(2)
        expect(areas[1].rows).toEqual(5)
        areas[0].rows = 0
        areas[1].rows = 9
        expect(areas[0].rows).toEqual(1)
        expect(areas[1].rows).toEqual(9)

    }


    it("StyledTextField and StyledTextArea resolve and sync full visual states and rows to StyledTextInputNativeImpl") {

        val factory = RecordingFormFactory()
        val window = Window("Styled Inputs")
        val root = Container()

        val plainField = TextField(value = "sys", placeholder = "System")
        val styledField = StyledTextField(value = "hello", placeholder = "Search...").apply {
            style.setCustomProperty(
                "--placeholder-color",
                com.nexustools.genericui.style.css.CssCustomPropertyValue.Color(RgbaColor(140, 152, 178, 255))
            )
            bootstrap.type = BootstrapType.DANGER
            style.update {
                backgroundColor = RgbaColor(18, 22, 34, 230)
                borderWidth = com.nexustools.genericui.style.css.CssEdgeLengths.px(2)
                borderColor = RgbaColor(80, 120, 200, 255)
                borderStyle = CssBorderStyle.SOLID
                borderRadius = com.nexustools.genericui.style.css.CssCornerRadii.px(999)
                color = RgbaColor(240, 244, 255, 255)
                padding = com.nexustools.genericui.style.css.CssEdgeLengths.px(verticalPx = 8f, horizontalPx = 16f)
                fontFamily = CssFontFamily(familyName = "Inter")
                fontSize = com.nexustools.genericui.style.css.CssLength.px(15f)
                fontWeight = FontWeight.SEMIBOLD
                backdropFilter = com.nexustools.genericui.style.css.CssFilter.blur(
                    com.nexustools.genericui.style.css.CssLength.px(8f)
                )
            }
        }
        CssStyleSheet.parse(
            """
            input:hover { border-color: rgba(110, 160, 255, 255); opacity: 0.96; }
            input:focus { background-color: rgba(24, 30, 48, 255); border-color: rgba(64, 156, 255, 255); border-width: 2.5px; focus-ring-color: rgba(64, 156, 255, 110); focus-ring-width: 3px; }
            input:active { background-color: rgba(14, 18, 28, 255); color: #ffffff; }
            input:disabled { background-color: rgba(45, 48, 56, 180); opacity: 0.55; }
            """.trimIndent()
        ).applyToTree(styledField)
        val styledArea = StyledTextArea(value = "line1\nline2", placeholder = "Notes", rows = 7).apply {
            style.update {
                backgroundImage = com.nexustools.genericui.style.css.CssBackgroundImage.fromGradient(
                    LinearGradient(90f, RgbaColor(20, 28, 46, 255), RgbaColor(32, 44, 70, 255))
                )
                borderRadius = com.nexustools.genericui.style.css.CssCornerRadii.px(14f)
            }
        }

        root.addChild(plainField)
        root.addChild(styledField)
        root.addChild(styledArea)
        window.setContent(root)
        window.show(factory)

        expect(factory.plainInputs.size).toEqual(1)
        expect(factory.styledInputs.size).toEqual(2)

        val fieldNative = factory.styledInputs[0]
        val areaNative = factory.styledInputs[1]

        expect(fieldNative.multilineFlag).toBe(false)
        expect(fieldNative.componentClassPrefix).toEqual(StyledTextField.DEFAULT_CLASS_PREFIX)
        expect(areaNative.multilineFlag).toBe(true)
        expect(areaNative.componentClassPrefix).toEqual(StyledTextArea.DEFAULT_CLASS_PREFIX)
        expect(styledArea.htmlTag).toEqual("textarea")
        expect(areaNative.attributes["rows"]).toEqual("7")

        val base = fieldNative.getBaseVisuals()
        expect(base.backgroundColor).toEqual(RgbaColor(18, 22, 34, 230))
        expect(base.borderColor).toEqual(RgbaColor(80, 120, 200, 255))
        expect(base.borderWidthPx).toEqual(2f)
        expect(base.borderStyle).toEqual(CssBorderStyle.SOLID)
        expect(base.borderRadiusPx).toEqual(999f)
        expect(base.textColor).toEqual(RgbaColor(240, 244, 255, 255))
        expect(base.placeholderColor).toEqual(RgbaColor(140, 152, 178, 255))
        expect(base.padding).toEqual(EdgeInsets(top = 8, right = 16, bottom = 8, left = 16))
        expect(base.fontFamily).toEqual("Inter")
        expect(base.fontSizePx).toEqual(15f)
        expect(base.fontWeightNumeric).toEqual(FontWeight.SEMIBOLD.numericWeight)
        expect(base.backdropBlurPx).toEqual(8f)

        val areaBase = areaNative.getBaseVisuals()
        expect(areaBase.backgroundGradient).toBeNotNull()
        expect(areaBase.borderRadiusPx).toEqual(14f)

        // Verify interactive state transitions on StyledVisualSpec & native mirror
        expect(styledField.resolveCurrentVisualSpec()).toEqual(base)
        styledField.isHovered = true
        fieldNative.hoverState = true
        expect(styledField.resolveCurrentVisualSpec().borderColor).toEqual(RgbaColor(110, 160, 255, 255))
        expect(fieldNative.resolveCurrentVisuals()).toEqual(styledField.resolveCurrentVisualSpec())

        styledField.isFocused = true
        fieldNative.focusState = true
        expect(styledField.resolveCurrentVisualSpec().borderColor).toEqual(RgbaColor(64, 156, 255, 255))
        expect(styledField.resolveCurrentVisualSpec().focusRingWidthPx).toEqual(3f)
        expect(fieldNative.resolveCurrentVisuals()).toEqual(styledField.resolveCurrentVisualSpec())

        styledField.isActivePressed = true
        fieldNative.activeState = true
        expect(styledField.resolveCurrentVisualSpec().backgroundColor).toEqual(RgbaColor(14, 18, 28, 255))
        expect(fieldNative.resolveCurrentVisuals()).toEqual(styledField.resolveCurrentVisualSpec())

        styledField.isEnabled = false
        expect(styledField.resolveCurrentVisualSpec().opacity).toEqual(0.55f)

        // Verify dynamic property updates after attach sync cleanly
        styledField.style.borderRadius = null
        expect(fieldNative.getBaseVisuals().borderRadiusPx).toBeNull()
        styledField.style.setCustomProperty(
            "--placeholder-color",
            com.nexustools.genericui.style.css.CssCustomPropertyValue.Color(RgbaColor(200, 210, 220, 255))
        )
        expect(fieldNative.getBaseVisuals().placeholderColor).toEqual(RgbaColor(200, 210, 220, 255))
        styledArea.rows = 12
        expect(areaNative.attributes["rows"]).toEqual("12")

        window.dispose()

    }


    it("AestheticStylePolicy separates system TextField and TextArea from StyledTextField and StyledTextArea") {

        val systemControls = listOf(
            TextField(),
            TextArea(),
            PasswordField(),
            SearchField(),
            NumberField()
        )
        val styledInputs = listOf(
            StyledTextField(),
            StyledTextArea()
        )

        systemControls.forEach { control ->
            expect(AestheticStylePolicy.isExplicitlyStyledComponent(control)).toBe(false)
            expect(AestheticStylePolicy.supportsBackdropFilterBlur(control, BackendTarget.Windows)).toBe(false)
            expect(AestheticStylePolicy.usesSystemThemeControlAppearance(control, BackendTarget.Windows)).toBe(true)
            expect(AestheticStylePolicy.usesSystemThemeControlAppearance(control, BackendTarget.MacOS)).toBe(true)
            expect(AestheticStylePolicy.usesSystemThemeControlAppearance(control, BackendTarget.Android)).toBe(true)
            expect(AestheticStylePolicy.usesSystemThemeControlAppearance(control, BackendTarget.IOS)).toBe(true)
        }

        styledInputs.forEach { styled ->
            expect(AestheticStylePolicy.isExplicitlyStyledComponent(styled)).toBe(true)
            expect(AestheticStylePolicy.supportsBackdropFilterBlur(styled, BackendTarget.Windows)).toBe(true)
            expect(AestheticStylePolicy.supportsBackdropFilterBlur(styled, BackendTarget.Web)).toBe(true)
            expect(AestheticStylePolicy.usesSystemThemeControlAppearance(styled, BackendTarget.Windows)).toBe(false)
            expect(AestheticStylePolicy.usesSystemThemeControlAppearance(styled, BackendTarget.MacOS)).toBe(false)
            expect(AestheticStylePolicy.usesSystemThemeControlAppearance(styled, BackendTarget.Swing)).toBe(false)
            expect(AestheticStylePolicy.usesSystemThemeControlAppearance(styled, BackendTarget.Web)).toBe(false)
        }

        // StyledTextField must never apply BootstrapType semantic colors
        val bootstrapProbe = StyledTextField().apply { bootstrap.type = BootstrapType.DANGER }
        val probeSpec = bootstrapProbe.resolveBaseVisualSpec()
        expect(probeSpec.backgroundColor).toBeNull()
        expect(probeSpec.borderColor).toBeNull()
        expect(probeSpec.textColor).toBeNull()

    }

    it("inline transparent background and border NONE are preserved on focused StyledTextField under theme stylesheet") {
        val factory = RecordingFormFactory()
        val window = Window("Focused Inline Override")
        val capsuleField = StyledTextField(value = "CharG", placeholder = "Title").apply {
            style.update {
                backgroundColor = RgbaColor.TRANSPARENT
                borderWidth = com.nexustools.genericui.style.css.CssEdgeLengths.ZERO
                borderStyle = CssBorderStyle.NONE
                borderColor = RgbaColor.TRANSPARENT
                outlineWidth = com.nexustools.genericui.style.css.CssLength.ZERO
                outlineStyle = CssBorderStyle.NONE
                focusRingWidth = com.nexustools.genericui.style.css.CssLength.ZERO
                focusRingColor = RgbaColor.TRANSPARENT
                boxShadow = com.nexustools.genericui.style.css.CssShadowList.NONE
            }
        }
        CssStyleSheet.parse(
            """
            .styled-textfield {
                background-color: #2b3035;
                border-width: 1px;
                border-style: solid;
                border-color: #495057;
            }
            .styled-textfield:focus {
                border-color: #1e1e1e;
                box-shadow: 0 0 0 0.25rem rgba(30, 30, 30, 0.35);
            }
            """.trimIndent()
        ).applyToTree(capsuleField)

        window.setContent(Container().apply { addChild(capsuleField) })
        window.show(factory)

        val fieldNative = factory.styledInputs.single()
        capsuleField.isFocused = true
        fieldNative.focusState = true

        val focusedVisuals = capsuleField.resolveCurrentVisualSpec()
        expect(capsuleField.computedStyle?.focusStyle?.backgroundColor).toBeNull()
        expect(capsuleField.computedStyle?.focusStyle?.borderWidth).toBeNull()
        expect(capsuleField.computedStyle?.focusStyle?.borderStyle).toBeNull()
        expect(focusedVisuals.backgroundColor).toEqual(RgbaColor.TRANSPARENT)
        expect(focusedVisuals.hasBorder).toBe(false)
        expect(fieldNative.resolveCurrentVisuals().backgroundColor).toEqual(RgbaColor.TRANSPARENT)
        expect(fieldNative.resolveCurrentVisuals().hasBorder).toBe(false)

        window.dispose()
    }
}
