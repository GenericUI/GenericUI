package com.nexustools.genericui.event

import com.nexustools.genericui.component.dialog.AlertDialog
import com.nexustools.genericui.component.dialog.ChoiceDialog
import com.nexustools.genericui.component.dialog.ColorChooserDialog
import com.nexustools.genericui.component.dialog.ConfirmDialog
import com.nexustools.genericui.component.dialog.DialogWindow
import com.nexustools.genericui.component.dialog.PromptDialog
import com.nexustools.genericui.component.dock.CategorizedTreeView
import com.nexustools.genericui.component.dock.DockLayoutState
import com.nexustools.genericui.component.dock.StudioDocument
import com.nexustools.genericui.component.dock.ToolPalette
import com.nexustools.genericui.component.dock.ToolPaletteItem
import com.nexustools.genericui.component.form.ColorPicker
import com.nexustools.genericui.component.form.CompoundUnitInput
import com.nexustools.genericui.component.form.DatePicker
import com.nexustools.genericui.component.form.FileDropZone
import com.nexustools.genericui.component.form.RadioButton
import com.nexustools.genericui.component.form.RadioGroup
import com.nexustools.genericui.component.form.RangeSlider
import com.nexustools.genericui.component.form.Select
import com.nexustools.genericui.component.form.SelectOption
import com.nexustools.genericui.component.layout.Container
import com.nexustools.genericui.component.typography.Label
import com.nexustools.genericui.core.GenericUI
import com.nexustools.genericui.core.NativeImpl
import com.nexustools.genericui.enums.dock.DockPosition
import com.nexustools.genericui.enums.dock.StudioWindowMode
import com.nexustools.genericui.event.KeyEvent
import com.nexustools.genericui.event.PointerEvent
import com.nexustools.genericui.event.WheelEvent
import com.nexustools.genericui.exception.NativeUninitializedException
import com.nexustools.genericui.geometry.Rect
import com.nexustools.genericui.style.color.RgbaColor
import com.nexustools.genericui.style.css.ComputedStyle
import com.nexustools.genericui.window.TitleBar
import com.nexustools.knode.jest.dsl.JestSuite
import com.nexustools.knode.jest.dsl.JestSuiteNode
import com.nexustools.knode.jest.dsl.jestSuite
import kotlin.math.abs

private class DummyPopupNative(
    override val nativeWidget: Any,
    private val rect: Rect = Rect.ZERO
) : NativeImpl<Any> {
    override var isDisposed: Boolean = false
    override val componentClassPrefix: String = "popup"
    private var classStr: String = ""
    private var visible: Boolean = true
    private var enabled: Boolean = true
    private var tooltip: String? = null

    override fun setClass(className: String) { classStr = className }
    override fun getClass(): String = classStr
    override fun addClass(className: String) {
        classStr = (classStr.split(' ').filter { it.isNotEmpty() } + className).distinct().joinToString(" ")
    }
    override fun removeClass(className: String) {
        classStr = classStr.split(' ').filter { it.isNotEmpty() && it != className }.joinToString(" ")
    }
    override fun hasClass(className: String): Boolean = className in classStr.split(' ')
    override fun setVisible(visible: Boolean) { this.visible = visible }
    override fun isVisible(): Boolean = visible
    override fun setEnabled(enabled: Boolean) { this.enabled = enabled }
    override fun isEnabled(): Boolean = enabled
    override fun setTooltipText(tooltip: String?) { this.tooltip = tooltip }
    override fun getTooltipText(): String? = tooltip
    override fun getBounds(): Rect = rect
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
    override fun dispose() {
        isDisposed = true
    }
}

@JestSuite
val popupCaptureAndComponentsSuite: JestSuiteNode = jestSuite("PopupCaptureAndComponentsTest") {

    it("managesPopupMouseCaptureDismissalSwallowingAndApprovedDispatch") {
        PopupMouseCaptureManager.clear()
        val countLog = mutableListOf<Int>()
        PopupMouseCaptureManager.onActivePopupCountChanged = { countLog.add(it) }
        try {
            val popup = Container().apply {
                nativeImpl = DummyPopupNative(Any(), Rect(100, 100, 120, 80))
            }
            val child = Label("Menu Item")
            popup.addChild(child)
            val outsideTarget = Label("Background Button")

            var dismissedCount = 0
            val id1 = PopupMouseCaptureManager.registerPopup(popup) { dismissedCount++ }
            expect(PopupMouseCaptureManager.hasActivePopup).toBe(true)
            expect(PopupMouseCaptureManager.activePopupCount).toEqual(1)
            expect(PopupMouseCaptureManager.isPopupRoot(popup)).toBe(true)
            expect(PopupMouseCaptureManager.isPopupRoot(outsideTarget)).toBe(false)

            // Press inside bounds or on child does NOT dismiss
            expect(PopupMouseCaptureManager.interceptPointerDown(150f, 120f, null)).toBe(false)
            expect(PopupMouseCaptureManager.interceptPointerDown(Float.NaN, Float.NaN, child)).toBe(false)
            expect(PopupMouseCaptureManager.interceptPointerUp()).toBe(false)
            expect(PopupMouseCaptureManager.interceptClick(150f, 120f, child)).toBe(false)
            expect(dismissedCount).toEqual(0)

            // Press outside bounds dismisses popup and swallows subsequent pointerUp + click
            expect(PopupMouseCaptureManager.interceptPointerDown(10f, 10f, outsideTarget)).toBe(true)
            expect(dismissedCount).toEqual(1)
            expect(PopupMouseCaptureManager.hasActivePopup).toBe(false)
            expect(PopupMouseCaptureManager.interceptPointerUp(10f, 10f, outsideTarget)).toBe(true)
            expect(PopupMouseCaptureManager.interceptClick(10f, 10f, outsideTarget)).toBe(true)
            // Next click is not swallowed
            expect(PopupMouseCaptureManager.interceptClick(10f, 10f, outsideTarget)).toBe(false)

            // Popup opened during active pointer gesture ignores the opening click
            val popup2 = Container()
            var dismissed2 = 0
            PopupMouseCaptureManager.interceptPointerDown(5f, 5f, outsideTarget) // pointerDownActive = true
            PopupMouseCaptureManager.registerPopup(popup2) { dismissed2++ }
            expect(PopupMouseCaptureManager.interceptClick(5f, 5f, outsideTarget)).toBe(false)
            expect(dismissed2).toEqual(0)

            // withApprovedClickDispatch bypasses click interception
            PopupMouseCaptureManager.withApprovedClickDispatch {
                expect(PopupMouseCaptureManager.interceptClick(5f, 5f, outsideTarget)).toBe(false)
            }
            expect(dismissed2).toEqual(0)

            // Invisible popup is automatically pruned before interception
            popup2.isVisible = false
            expect(PopupMouseCaptureManager.interceptPointerDown(5f, 5f, outsideTarget)).toBe(false)
            expect(PopupMouseCaptureManager.hasActivePopup).toBe(false)

            // Native popup registration & hitTester & unregister paths
            val nativeWidget = Any()
            val nativeImpl = DummyPopupNative(nativeWidget)
            var nativeDismissed = 0
            val nativeId = PopupMouseCaptureManager.registerNativePopup(
                nativePopup = nativeImpl,
                hitTester = { x, y, _ -> x in 0f..50f && y in 0f..50f },
                onDismiss = { nativeDismissed++ }
            )
            expect(PopupMouseCaptureManager.isPopupRoot(nativeWidget)).toBe(true)
            expect(PopupMouseCaptureManager.interceptPointerDown(25f, 25f, null)).toBe(false)
            PopupMouseCaptureManager.unregisterById(nativeId)
            expect(PopupMouseCaptureManager.hasActivePopup).toBe(false)
            PopupMouseCaptureManager.unregisterById(id1) // no-op
            expect(countLog.isNotEmpty()).toBe(true)
        } finally {
            PopupMouseCaptureManager.onActivePopupCountChanged = null
            PopupMouseCaptureManager.clear()
        }
    }

    it("exercisesDockDialogAndFormComponentsPreMountAndErrorPaths") {
        GenericUI.resetForTests()

        // component/dock/*
        val tree = CategorizedTreeView()
        val selectedTreeItems = mutableListOf<String>()
        tree.onItemSelected = { selectedTreeItems.add(it) }
        tree.addCategoryItem("Brushes", "b1", "Soft Round")
            .addCategoryItem("Brushes", "b2", "Hard Ink")
        expect(tree.categories["Brushes"]?.size).toEqual(2)
        tree.selectItem("b2")
        expect(tree.selectedItemId).toEqual("b2")
        expect(selectedTreeItems).toEqual(listOf("b2"))
        tree.clearCategories()
        expect(tree.categories.isEmpty()).toBe(true)

        expect(ToolPalette().columns).toEqual(2)
        val palette = ToolPalette(columns = 0)
        expect(palette.columns).toEqual(1)
        palette.columns = -3
        expect(palette.columns).toEqual(1)
        val toolEvents = mutableListOf<String>()
        palette.onToolSelected = { toolEvents.add(it) }
        palette.addTool(ToolPaletteItem("move", "Move", "svg:move"))
            .addTool(ToolPaletteItem("brush", "Brush", "svg:brush"))
        expect(palette.activeToolId).toEqual("move")
        palette.activeToolId = "brush"
        expect(toolEvents).toEqual(listOf("move", "brush"))

        val doc = StudioDocument(id = "doc-1", title = "Canvas", content = Label("Scene"), isDirty = true)
        expect(doc.documentId).toEqual("doc-1")
        expect(doc.displayTitle).toEqual("*Canvas")
        val dockState = DockLayoutState(
            windowMode = StudioWindowMode.MULTI_WINDOW,
            panelPositions = mapOf("tools" to DockPosition.LEFT)
        )
        expect(dockState.windowMode).toEqual(StudioWindowMode.MULTI_WINDOW)

        // component/dialog/* wrappers fail fast with NativeUninitializedException when uninitialized
        val dialogCalls = listOf<() -> Unit>(
            { AlertDialog("Title", "Msg").show() },
            { ConfirmDialog("Title", "Msg").show {} },
            { PromptDialog("Title", "Msg").show {} },
            { ChoiceDialog("Title", "Msg", listOf("A", "B")).show {} },
            { ColorChooserDialog("Color").show {} }
        )
        for (call in dialogCalls) {
            var caught: Throwable? = null
            try {
                call()
            } catch (t: Throwable) {
                caught = t
            }
            expect(caught is NativeUninitializedException).toBe(true)
        }

        val dw = DialogWindow(title = "Settings", modal = true)
        expect(dw.getTitle()).toEqual("Settings")
        dw.setWindowIcon("app/icon.png")
        expect(dw.getWindowIcon()).toEqual("app/icon.png")
        val tb = TitleBar(showWindowTitle = true, customTitleBar = true)
        dw.setTitleBar(tb)
        expect(dw.getTitleBar() === tb).toBe(true)
        expect(dw.titleCapabilities.isEmulated).toBe(true)

        // component/form/*
        val compound = CompoundUnitInput(subdivisionsPerPrimary = 12.0, minTotal = 1.0, maxTotal = 10.0)
        val totalChanges = mutableListOf<Double>()
        compound.onTotalValueChanged = { totalChanges.add(it) }
        compound.totalValue = 5.5
        expect(compound.primaryField.numericValue).toEqual(5.0)
        expect(compound.secondaryField.numericValue).toEqual(6.0)
        expect(abs(compound.totalValue - 5.5) < 0.01).toBe(true)
        // Clamping beyond max
        compound.totalValue = 25.0
        expect(compound.totalValue).toEqual(10.0)
        expect(compound.labelTargetComponent === compound.primaryField).toBe(true)

        val radioGroup = RadioGroup()
        val rA = RadioButton("a", "Option A")
        val rB = RadioButton("b", "Option B", checked = true)
        val radioEvents = mutableListOf<String>()
        radioGroup.onSelectionChanged = { radioEvents.add(it) }
        radioGroup.addRadioButton(rA).addRadioButton(rB)
        expect(radioGroup.selectedValue).toEqual("b")
        radioGroup.selectedValue = "a"
        expect(radioGroup.selectedValue).toEqual("a")
        expect(rA.isChecked).toBe(true)
        expect(rB.isChecked).toBe(false)
        rB.onCheckedChanged?.invoke(true)
        expect(radioGroup.selectedValue).toEqual("b")
        expect(radioEvents).toEqual(listOf("b", "a", "b"))

        val select = Select(options = listOf(SelectOption("one", "One")))
        select.addOption("two", "Two")
        expect(select.selectedValue).toEqual("one")
        select.setOptions(listOf(SelectOption("three", "Three")))
        expect(select.selectedValue).toEqual("three")

        val range = RangeSlider(minValue = 10.0, maxValue = 150.0, min = 0.0, max = 100.0)
        expect(range.upperValue).toEqual(100.0)

        val datePicker = DatePicker("2026-11-30")
        expect(datePicker.getAttribute("data-control-variant")).toEqual("date")

        val colorPicker = ColorPicker(RgbaColor(0x11, 0x22, 0x33, 255))
        expect(colorPicker.getAttribute("data-control-variant")).toEqual("color")
        var pickedColor: RgbaColor? = null
        colorPicker.onColorChanged = { pickedColor = it }
        colorPicker.selectedColor = RgbaColor(0xaa, 0xbb, 0xcc, 255)
        expect(pickedColor).toEqual(RgbaColor(0xaa, 0xbb, 0xcc, 255))
        expect(colorPicker.value.lowercase().contains("aabbcc")).toBe(true)

        val dropZone = FileDropZone(promptText = "Drop images")
        expect(dropZone.supportsFocus).toBe(true)
        expect(dropZone.promptText).toEqual("Drop images")
    }
}
