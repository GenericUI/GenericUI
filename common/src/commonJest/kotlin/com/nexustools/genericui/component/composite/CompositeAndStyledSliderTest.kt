package com.nexustools.genericui.component.composite

import com.nexustools.genericui.component.action.styled.StyledButton
import com.nexustools.genericui.component.form.styled.StyledSlider
import com.nexustools.genericui.component.layout.Container
import com.nexustools.genericui.component.shell.Window
import com.nexustools.genericui.component.surface.styled.StyledComponent
import com.nexustools.genericui.core.AbstractComponent
import com.nexustools.genericui.core.AbstractContainer
import com.nexustools.genericui.core.GenericUI
import com.nexustools.genericui.core.NativeFactory
import com.nexustools.genericui.core.NativeImpl
import com.nexustools.genericui.enums.bootstrap.*
import com.nexustools.genericui.enums.css.CssCursor
import com.nexustools.genericui.enums.system.BackendTarget
import com.nexustools.genericui.enums.window.DisplayCutoutMode
import com.nexustools.genericui.enums.window.WindowState
import com.nexustools.genericui.event.KeyEvent
import com.nexustools.genericui.event.PointerDragManager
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
import com.nexustools.genericui.style.color.RgbaColor
import com.nexustools.genericui.style.css.ComputedStyle
import com.nexustools.genericui.style.css.CssCursorValue
import com.nexustools.genericui.style.css.CssCustomCursor
import com.nexustools.genericui.style.css.CssProperty
import com.nexustools.genericui.style.css.CssStyleSheet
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
    var visibleState = true
    var enabledState = true
    private var hoveredField = false
    private var focusedField = false
    private var activeField = false
    var opacityValue = 1f
    private var tooltip: String? = null
    var customCursorState: CssCursorValue? = null
    var boundsState: Rect = Rect.ZERO
    val classes = linkedSetOf<String>()
    var lastComputedStyle: ComputedStyle? = null

    override fun dispose() { isDisposed = true }
    override fun setClass(className: String) {
        this.className = className
        classes.clear()
        className.split(' ').filter { it.isNotBlank() }.forEach { classes.add(it) }
    }
    override fun getClass(): String = className
    override fun addClass(className: String) { classes.add(className) }
    override fun removeClass(className: String) { classes.remove(className) }
    override fun hasClass(className: String): Boolean = className in classes
    override fun setVisible(visible: Boolean) { this.visibleState = visible }
    override fun isVisible(): Boolean = visibleState
    override fun setEnabled(enabled: Boolean) { this.enabledState = enabled }
    override fun isEnabled(): Boolean = enabledState
    override fun setHoveredState(hovered: Boolean) { this.hoveredField = hovered }
    override fun isHoveredState(): Boolean = hoveredField
    override fun setFocusedState(focused: Boolean) { this.focusedField = focused }
    override fun isFocusedState(): Boolean = focusedField
    override fun setActivePressedState(active: Boolean) { this.activeField = active }
    override fun isActivePressedState(): Boolean = activeField
    override fun setTooltipText(tooltip: String?) { this.tooltip = tooltip }
    override fun getTooltipText(): String? = tooltip
    override fun getBounds(): Rect = boundsState
    override fun applyComputedStyle(style: ComputedStyle) {
        lastComputedStyle = style
        opacityValue = style.opacity
        customCursorState = style.cursor
    }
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
    val attachedChildren = mutableListOf<NativeImpl<*>>()
    override fun addChildNative(childImpl: NativeImpl<*>, index: Int) {
        attachedChildren.removeAll { it === childImpl }
        attachedChildren.add(index.coerceIn(0, attachedChildren.size), childImpl)
    }
    override fun removeChildNative(childImpl: NativeImpl<*>) {
        attachedChildren.removeAll { it === childImpl }
    }
    override fun clearChildrenNative() {
        attachedChildren.clear()
    }
}
private class RecordingStyledContainerImpl(
    prefix: String,
    val tagName: String
) : RecordingContainerImpl(prefix), StyledContainerNativeImpl<Any> {
    private var visualsState: StyledVisualSpec = StyledVisualSpec()
    override fun setStyledVisuals(visuals: StyledVisualSpec) { this.visualsState = visuals }
    override fun getStyledVisuals(): StyledVisualSpec = visualsState
}
private class RecordingStyledComponentImpl(
    prefix: String,
    val tagName: String
) : RecordingNativeImpl(prefix), StyledComponentNativeImpl<Any> {
    private var baseVisualsState = StyledVisualSpec()
    private var hoverVisualsState: StyledVisualSpec? = null
    private var focusVisualsState: StyledVisualSpec? = null
    private var activeVisualsState: StyledVisualSpec? = null
    private var disabledVisualsState: StyledVisualSpec? = null
    override fun setStyledVisuals(visuals: StyledVisualSpec) { baseVisualsState = visuals }
    override fun getStyledVisuals(): StyledVisualSpec = baseVisualsState
    override fun setHoverVisuals(visuals: StyledVisualSpec?) { hoverVisualsState = visuals }
    override fun getHoverVisuals(): StyledVisualSpec? = hoverVisualsState
    override fun setFocusVisuals(visuals: StyledVisualSpec?) { focusVisualsState = visuals }
    override fun getFocusVisuals(): StyledVisualSpec? = focusVisualsState
    override fun setActiveVisuals(visuals: StyledVisualSpec?) { activeVisualsState = visuals }
    override fun getActiveVisuals(): StyledVisualSpec? = activeVisualsState
    override fun setDisabledVisuals(visuals: StyledVisualSpec?) { disabledVisualsState = visuals }
    override fun getDisabledVisuals(): StyledVisualSpec? = disabledVisualsState
}
private class RecordingStyledButtonImpl(prefix: String) : RecordingNativeImpl(prefix), StyledButtonNativeImpl<Any> {
    private var baseVisualsState = StyledVisualSpec()
    private var hoverVisualsState: StyledVisualSpec? = null
    private var focusVisualsState: StyledVisualSpec? = null
    private var activeVisualsState: StyledVisualSpec? = null
    private var disabledVisualsState: StyledVisualSpec? = null
    private var textState: String = ""
    private var iconState: String? = null
    override fun setText(text: String) { textState = text }
    override fun getText(): String = textState
    override fun setIcon(icon: String?) { iconState = icon }
    override fun getIcon(): String? = iconState
    override fun setBaseVisuals(visuals: StyledVisualSpec) { baseVisualsState = visuals }
    override fun getBaseVisuals(): StyledVisualSpec = baseVisualsState
    override fun setHoverVisuals(visuals: StyledVisualSpec?) { hoverVisualsState = visuals }
    override fun getHoverVisuals(): StyledVisualSpec? = hoverVisualsState
    override fun setFocusVisuals(visuals: StyledVisualSpec?) { focusVisualsState = visuals }
    override fun getFocusVisuals(): StyledVisualSpec? = focusVisualsState
    override fun setActiveVisuals(visuals: StyledVisualSpec?) { activeVisualsState = visuals }
    override fun getActiveVisuals(): StyledVisualSpec? = activeVisualsState
    override fun setDisabledVisuals(visuals: StyledVisualSpec?) { disabledVisualsState = visuals }
    override fun getDisabledVisuals(): StyledVisualSpec? = disabledVisualsState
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
    val styledContainerImpls = mutableListOf<RecordingStyledContainerImpl>()
    val styledComponentImpls = mutableListOf<RecordingStyledComponentImpl>()
    val styledButtonImpls = mutableListOf<RecordingStyledButtonImpl>()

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
    override fun createStyledContainer(classPrefix: String, tagName: String): StyledContainerNativeImpl<*> =
        RecordingStyledContainerImpl(classPrefix, tagName).also { styledContainerImpls.add(it) }
    override fun createStyledComponent(classPrefix: String, tagName: String): StyledComponentNativeImpl<*> =
        RecordingStyledComponentImpl(classPrefix, tagName).also { styledComponentImpls.add(it) }
    override fun createBookContainer(): BookContainerNativeImpl<*> = unsupported()
    override fun createScrollView(): ScrollViewNativeImpl<*> = unsupported()
    override fun createDivider(): DividerNativeImpl<*> = unsupported()
    override fun createText(tagName: String, classPrefix: String): TextNativeImpl<*> = unsupported()
    override fun createMarkdownView(): MarkdownViewNativeImpl<*> = unsupported()
    override fun createImage(): ImageNativeImpl<*> = unsupported()
    override fun createTable(): TableNativeImpl<*> = unsupported()
    override fun createButton(classPrefix: String): ButtonNativeImpl<*> = unsupported()
    override fun createStyledButton(classPrefix: String): StyledButtonNativeImpl<*> =
        RecordingStyledButtonImpl(classPrefix).also { styledButtonImpls.add(it) }
    override fun createDropdown(): DropdownNativeImpl<*> = unsupported()
    override fun createTextInput(multiline: Boolean): TextInputNativeImpl<*> = unsupported()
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
    override fun createNetworkMonitor(): NetworkMonitorNativeImpl = unsupported()
}
private class SampleComposite : Composite(classPrefix = "sample-composite") {
    val childA = StyledComponent("child-a")
    val childB = StyledButton("B", styledClassPrefix = "child-b")

    init {
        addCompositeChild(childA)
        insertCompositeChild(0, childB)
    }

    fun exposedChildren(): List<AbstractComponent> = compositeChildren
    fun removeFirst(): Boolean = removeCompositeChild(childB)
}

@JestSuite
val compositeAndStyledSliderSuite: JestSuiteNode = jestSuite("CompositeAndStyledSliderTest") {
    afterEach {

        PointerDragManager.cancelActiveDrag()
        GenericUI.resetForTests()

    }


    it("testCompositeEncapsulationNativeBackingLifecycleAndNoAlphaDoubling") {

        val factory = RecordingFactory()
        val comp = SampleComposite()

        expect((comp as Any) is AbstractContainer).toBe(false)
        expect(comp.exposedChildren()).toEqual(listOf(comp.childB, comp.childA))
        expect(comp.htmlTag).toEqual("genericui:composite")

        val window = Window().apply {
            setContent(Container().apply { addChild(comp) })
        }
        window.show(factory)

        val compNative = comp.nativeImpl as RecordingStyledContainerImpl
        expect(compNative.tagName).toEqual("genericui:composite")
        expect(compNative.attachedChildren.size).toEqual(2)
        expect(compNative.attachedChildren[0] === comp.childB.nativeImpl).toBe(true)
        expect(compNative.attachedChildren[1] === comp.childA.nativeImpl).toBe(true)

        // Setting opacity on Composite updates its own visual spec/opacity without alpha-doubling internal children
        comp.style.opacity = 0.45f
        expect(compNative.opacityValue).toEqual(0.45f)
        expect(compNative.getStyledVisuals().opacity).toEqual(0.45f)
        expect(comp.childA.style.opacity ?: 1.0f).toEqual(1.0f)
        expect(comp.childB.style.opacity ?: 1.0f).toEqual(1.0f)

        // Propagating enablement & key dispatch across composite children
        val receivedKeys = mutableListOf<String>()
        comp.childA.onKeyDown = { ev -> receivedKeys.add(ev.key) }
        comp.triggerKeyDown(KeyEvent(key = "ArrowRight"))
        expect(receivedKeys).toEqual(listOf("ArrowRight"))

        comp.isEnabled = false
        expect(comp.childA.isEnabled).toBe(false)
        expect(comp.childB.isEnabled).toBe(false)
        comp.triggerKeyDown(KeyEvent(key = "ArrowLeft"))
        expect(receivedKeys).toEqual(listOf("ArrowRight"))
        comp.isEnabled = true

        expect(comp.removeFirst()).toBe(true)
        expect(comp.exposedChildren()).toEqual(listOf(comp.childA))
        expect(compNative.attachedChildren.size).toEqual(1)

        val childANative = comp.childA.nativeImpl as RecordingStyledComponentImpl
        comp.dispose()
        expect(compNative.isDisposed).toBe(true)
        expect(childANative.isDisposed).toBe(true)

    }


    it("testStyledComponentVisualSpecsOpacityAndCursorNone") {

        val factory = RecordingFactory()
        val leaf = StyledComponent(classPrefix = "meter-fill").apply {
            style.update {
                backgroundColor = RgbaColor(20, 140, 255, 255)
                borderRadius = com.nexustools.genericui.style.css.CssCornerRadii.px(4f)
                pointerEvents = com.nexustools.genericui.enums.css.CssPointerEvents.NONE
                cursor = CssCursor.NONE
                zIndex = 3
            }
        }
        CssStyleSheet.parse(
            """
            .meter-fill:hover { background-color: rgba(40, 170, 255, 255); }
            .meter-fill:disabled { opacity: 0.35; }
            """.trimIndent()
        ).applyToTree(leaf)
        expect((leaf as Any) is AbstractContainer).toBe(false)
        expect(leaf.htmlTag).toEqual("genericui:styled-component")
        expect(CssCustomCursor.parse("none")).toEqual(CssCursor.NONE)

        val window = Window().apply {
            setContent(Container().apply { addChild(leaf) })
        }
        window.show(factory)

        val impl = leaf.nativeImpl as RecordingStyledComponentImpl
        expect(impl.getStyledVisuals().backgroundColor).toEqual(RgbaColor(20, 140, 255, 255))
        expect(impl.getStyledVisuals().borderRadiusPx).toEqual(4f)
        expect(impl.getHoverVisuals()?.backgroundColor).toEqual(RgbaColor(40, 170, 255, 255))
        expect(impl.getDisabledVisuals()?.opacity).toEqual(0.35f)
        expect(leaf.resolveEffectiveStyle().cursor).toEqual(CssCursor.NONE)
        expect(leaf.style.zIndex).toEqual(3)
        expect(leaf.resolveEffectiveStyle().pointerEventsEnabled).toBe(false)

        leaf.style.opacity = 0.6f
        expect(leaf.resolveEffectiveStyle().opacity).toEqual(0.6f)
        expect(impl.getStyledVisuals().opacity).toEqual(0.6f)

        leaf.isHovered = true
        expect(impl.resolveCurrentVisuals().backgroundColor).toEqual(RgbaColor(40, 170, 255, 255))
        leaf.isEnabled = false
        expect(impl.resolveCurrentVisuals().opacity).toEqual(0.35f)

    }


    it("testStyledSliderCompositionInteractionKeyboardAndDisabledState") {

        val factory = RecordingFactory()
        val slider = StyledSlider(min = 0.0, max = 100.0, value = 25.0, step = 5.0)
        expect((slider as Any) is Composite).toBe(true)
        expect((slider as Any) is AbstractContainer).toBe(false)
        expect(slider.htmlTag).toEqual("genericui:styled-slider")
        expect(slider.hasClass("styled-slider")).toBe(true)

        val children = slider.internalCompositeChildren()
        expect(children.size).toEqual(3)
        val track = children[0] as StyledButton
        val progress = children[1] as StyledComponent
        val knob = children[2] as StyledButton
        expect(track.hasClass("styled-slider-track")).toBe(true)
        expect(progress.hasClass("styled-slider-progress")).toBe(true)
        expect(knob.hasClass("styled-slider-knob")).toBe(true)

        // Verify zero static theme inline styles are hardcoded on Kotlin construction; only dynamic width/left pct!
        expect(slider.style.isEmpty()).toBe(true)
        expect(track.style.isEmpty()).toBe(true)
        expect(knob.style.hasProperty(CssProperty.LEFT)).toBe(true)
        expect(knob.style.hasProperty(CssProperty.BACKGROUND_COLOR)).toBe(false)
        expect(progress.style.width).toEqual(com.nexustools.genericui.style.css.CssLength.percent(25))
        expect(knob.style.left).toEqual(com.nexustools.genericui.style.css.CssLength.percent(25))

        val window = Window().apply {
            setContent(Container().apply { addChild(slider) })
        }
        window.show(factory)

        val valueEvents = mutableListOf<Double>()
        val scrubEvents = mutableListOf<Double>()
        val changeEvents = mutableListOf<Double>()
        slider.onValueChanged { valueEvents.add(it) }
        slider.onUserScrub { scrubEvents.add(it) }
        slider.onChange { changeEvents.add(it) }

        (track.nativeImpl as RecordingNativeImpl).boundsState = Rect(0, 0, 200, 20)
        (slider.nativeImpl as RecordingNativeImpl).boundsState = Rect(0, 0, 200, 20)

        // Programmatic value set must NOT emit onUserScrub
        slider.value = 40.0
        expect(progress.style.width).toEqual(com.nexustools.genericui.style.css.CssLength.percent(40))
        expect(knob.style.left).toEqual(com.nexustools.genericui.style.css.CssLength.percent(40))
        expect(valueEvents).toEqual(listOf(40.0))
        expect(changeEvents).toEqual(listOf(40.0))
        expect(scrubEvents.isEmpty()).toBe(true)

        // Pointer click-to-seek at x = 152 on 200px wide track (76% -> snapped to step 5.0 = 75.0)
        track.onPointerDown?.invoke(PointerEvent(x = 152f, screenX = 152f))
        expect(slider.isScrubbing).toBe(true)
        expect(slider.value).toEqual(75.0)
        expect(scrubEvents).toEqual(listOf(75.0))

        PointerDragManager.notifyGlobalPointerMove(PointerEvent(x = 180f, screenX = 180f), coordinatesAreTargetLocal = true)
        expect(slider.value).toEqual(90.0)
        expect(progress.style.width).toEqual(com.nexustools.genericui.style.css.CssLength.percent(90))
        expect(knob.style.left).toEqual(com.nexustools.genericui.style.css.CssLength.percent(90))

        track.onPointerUp?.invoke(PointerEvent(x = 180f, screenX = 180f))
        expect(slider.isScrubbing).toBe(false)

        // Knob drag scrubbing from 90% backward by 80px (-40% -> 50%)
        knob.onPointerDown?.invoke(PointerEvent(x = 4f, screenX = 180f))
        expect(slider.isScrubbing).toBe(true)
        knob.onPointerMove?.invoke(PointerEvent(x = 4f, screenX = 100f))
        expect(slider.value).toEqual(50.0)
        knob.onPointerUp?.invoke(PointerEvent(x = 4f, screenX = 100f))
        expect(slider.isScrubbing).toBe(false)

        // Keyboard navigation only when focused, without 3x duplicate increments
        slider.isFocused = false
        track.isFocused = false
        knob.isFocused = false
        slider.triggerKeyDown(KeyEvent("ArrowRight"))
        expect(slider.value).toEqual(50.0)

        slider.isFocused = true
        slider.triggerKeyDown(KeyEvent("ArrowRight"))
        expect(slider.value).toEqual(55.0)
        slider.triggerKeyDown(KeyEvent("ArrowLeft"))
        expect(slider.value).toEqual(50.0)
        slider.triggerKeyDown(KeyEvent("PageUp"))
        expect(slider.value).toEqual(100.0)
        slider.triggerKeyDown(KeyEvent("Home"))
        expect(slider.value).toEqual(0.0)
        slider.triggerKeyDown(KeyEvent("End"))
        expect(slider.value).toEqual(100.0)

        // Disabled state rejects interaction
        slider.isEnabled = false
        slider.triggerKeyDown(KeyEvent("ArrowLeft"))
        track.onPointerDown?.invoke(PointerEvent(x = 20f, screenX = 20f))
        expect(slider.isScrubbing).toBe(false)
        expect(slider.value).toEqual(100.0)

        slider.isEnabled = true
        slider.addClass("disabled")
        track.onPointerDown?.invoke(PointerEvent(x = 20f, screenX = 20f))
        expect(slider.isScrubbing).toBe(false)
        expect(slider.value).toEqual(100.0)

        // Apply stylesheet matching StyledSlider sub-elements cleanly
        val css = CssStyleSheet.parse(
            """
            .styled-slider-track { z-index: 1; }
            .styled-slider-progress { z-index: 3; pointer-events: none; }
            .styled-slider-knob { z-index: 4; }
            .styled-slider:disabled { opacity: 0.45; pointer-events: none; }
            .styled-slider:disabled .styled-slider-knob { cursor: default; }
            """.trimIndent()
        )
        slider.applyStyleSheet(css)
        expect(track.computedStyle?.zIndex).toEqual(1)
        expect(progress.computedStyle?.zIndex).toEqual(3)
        expect(progress.computedStyle?.pointerEventsEnabled).toEqual(false)
        expect(knob.computedStyle?.zIndex).toEqual(4)

        slider.removeClass("disabled")
        slider.isEnabled = false
        expect(slider.computedStyle?.disabledStyle).toBeNotNull()
        expect(slider.resolveEffectiveStyle().opacity).toEqual(0.45f)
        expect(knob.computedStyle?.cursor).toEqual(CssCursor.DEFAULT)
        expect(track.style.backgroundColor).toBeNull()

        // InputFocusManager tracking resolves StyledSlider and child knobButton for navigation keys
        slider.isEnabled = true
        com.nexustools.genericui.event.InputFocusManager.reset()
        try {
            com.nexustools.genericui.event.InputFocusManager.onComponentFocusChanged(slider, true)
            expect(StyledSlider.resolveFocusedSliderForNavigationKey(KeyEvent("ArrowRight")) === slider).toBe(true)
            expect(StyledSlider.resolveFocusedSliderForNavigationKey(KeyEvent(" "))).toBeNull()
            com.nexustools.genericui.event.InputFocusManager.onComponentFocusChanged(knob, true)
            expect(StyledSlider.resolveFocusedSliderForNavigationKey(KeyEvent("ArrowLeft")) === slider).toBe(true)
        } finally {
            com.nexustools.genericui.event.InputFocusManager.reset()
        }
    }
}
