package com.nexustools.genericui.curses

import com.nexustools.genericui.component.dock.ToolPaletteItem
import com.nexustools.genericui.curses.impl.CursesDropdownNativeImpl
import com.nexustools.genericui.curses.impl.CursesLazyGridNativeImpl
import com.nexustools.genericui.curses.impl.CursesStandardDialogsNativeImpl
import com.nexustools.genericui.curses.impl.CursesStyledButtonNativeImpl
import com.nexustools.genericui.curses.impl.CursesStyledTextInputNativeImpl
import com.nexustools.genericui.curses.impl.CursesTextNativeImpl
import com.nexustools.genericui.curses.impl.CursesToolPaletteNativeImpl
import com.nexustools.genericui.curses.terminal.CursesInputEvent
import com.nexustools.genericui.curses.terminal.CursesScreenBuffer
import com.nexustools.genericui.enums.bootstrap.BootstrapType
import com.nexustools.genericui.style.color.RgbaColor
import com.nexustools.genericui.style.css.StyledVisualSpec
import com.nexustools.knode.jest.dsl.JestSuite
import com.nexustools.knode.jest.dsl.JestSuiteNode
import com.nexustools.knode.jest.dsl.jestSuite

@JestSuite
val cursesUntestedWidgetsSuite: JestSuiteNode = jestSuite("CursesUntestedWidgetsTest") {

    it("styledButtonAndStyledTextInputHandleVisualStatesAndEditing") {
        val btn = CursesStyledButtonNativeImpl("styled-btn").apply {
            setText("Go")
            setIcon("icons/play.svg")
            setBaseVisuals(StyledVisualSpec(textColor = RgbaColor.WHITE, backgroundColor = RgbaColor(20, 40, 80, 255)))
            setHoverVisuals(StyledVisualSpec(textColor = RgbaColor.GOLD, backgroundColor = RgbaColor(40, 60, 100, 255)))
            setFocusVisuals(StyledVisualSpec(textColor = RgbaColor.GREEN, backgroundColor = RgbaColor(30, 70, 30, 255)))
            setActiveVisuals(StyledVisualSpec(textColor = RgbaColor.RED, backgroundColor = RgbaColor(80, 20, 20, 255)))
            setDisabledVisuals(StyledVisualSpec(textColor = RgbaColor.SILVER, backgroundColor = RgbaColor(30, 30, 30, 255)))
        }
        expect(btn.getText()).toBe("Go")
        expect(btn.getIcon()).toBe("icons/play.svg")
        expect(btn.getBaseVisuals().textColor).toBe(RgbaColor.WHITE)
        expect(btn.getHoverVisuals()).toBeNotNull()
        expect(btn.getFocusVisuals()).toBeNotNull()
        expect(btn.getActiveVisuals()).toBeNotNull()
        expect(btn.getDisabledVisuals()).toBeNotNull()

        var btnClicks = 0
        btn.setOnClick { btnClicks++ }
        btn.nativeWidget.cellX = 0; btn.nativeWidget.cellY = 0; btn.nativeWidget.cellW = 14; btn.nativeWidget.cellH = 3
        val buf = CursesScreenBuffer(50, 12)
        buf.clear()
        btn.nativeWidget.paintTree(buf)
        expect(buf.dumpText().contains("Go")).toBe(true)

        btn.nativeWidget.onKeyEvent?.invoke(CursesInputEvent.Key("Enter"))
        btn.nativeWidget.onMouseEvent?.invoke(CursesInputEvent.Mouse(1, 1, 0, CursesInputEvent.MouseAction.PRESS), 1, 1)
        expect(btnClicks).toBe(2)

        btn.setEnabled(false)
        expect(btn.nativeWidget.onKeyEvent?.invoke(CursesInputEvent.Key(" "))).toBe(false)
        btn.nativeWidget.cellH = 1
        btn.nativeWidget.paintTree(buf)

        val input = CursesStyledTextInputNativeImpl(multiline = false, classPrefix = "styled-tf").apply {
            setPlaceholder("Name...")
            setLabel("User")
            setBaseVisuals(StyledVisualSpec(textColor = RgbaColor.WHITE, borderWidthPx = 1f))
            setHoverVisuals(StyledVisualSpec())
            setFocusVisuals(StyledVisualSpec())
            setActiveVisuals(StyledVisualSpec())
            setDisabledVisuals(StyledVisualSpec())
        }
        expect(input.getPlaceholder()).toBe("Name...")
        expect(input.getLabel()).toBe("User")
        expect(input.getBaseVisuals().borderWidthPx).toBe(1f)
        expect(input.getHoverVisuals()).toBeNotNull()
        expect(input.getFocusVisuals()).toBeNotNull()
        expect(input.getActiveVisuals()).toBeNotNull()
        expect(input.getDisabledVisuals()).toBeNotNull()

        var changedVal = ""
        var submittedVal = ""
        input.setOnValueChanged { changedVal = it }
        input.setOnSubmit { submittedVal = it }
        input.nativeWidget.onKeyEvent?.invoke(CursesInputEvent.Key(key = "a", char = "a"))
        input.nativeWidget.onKeyEvent?.invoke(CursesInputEvent.Key(key = "b", char = "b"))
        input.nativeWidget.onKeyEvent?.invoke(CursesInputEvent.Key(key = "ArrowLeft"))
        input.nativeWidget.onKeyEvent?.invoke(CursesInputEvent.Key(key = "x", char = "x"))
        input.nativeWidget.onKeyEvent?.invoke(CursesInputEvent.Key(key = "Home"))
        input.nativeWidget.onKeyEvent?.invoke(CursesInputEvent.Key(key = "Delete"))
        input.nativeWidget.onKeyEvent?.invoke(CursesInputEvent.Key(key = "End"))
        input.nativeWidget.onKeyEvent?.invoke(CursesInputEvent.Key(key = "Backspace"))
        input.nativeWidget.onKeyEvent?.invoke(CursesInputEvent.Key(key = "Enter"))
        expect(changedVal).toBe("x")
        expect(submittedVal).toBe("x")

        input.setMultiline(true)
        input.nativeWidget.onKeyEvent?.invoke(CursesInputEvent.Key(key = "Enter"))
        expect(input.getValue()).toBe("x\n")

        input.setPasswordMode(true)
        input.setValue("secret")
        input.nativeWidget.cellX = 0; input.nativeWidget.cellY = 4; input.nativeWidget.cellW = 24; input.nativeWidget.cellH = 3
        buf.clear()
        input.nativeWidget.paintTree(buf)
        expect(buf.dumpText().contains("******")).toBe(true)

        input.setReadOnly(true)
        input.nativeWidget.onKeyEvent?.invoke(CursesInputEvent.Key(key = "z", char = "z"))
        expect(input.getValue()).toBe("secret")
        input.setEnabled(false)
        expect(input.nativeWidget.onKeyEvent?.invoke(CursesInputEvent.Key(key = "ArrowLeft"))).toBe(false)
    }

    it("standardDialogsAndLazyGridCoverCallbacksAndVirtualScrolling") {
        var relayouts = 0
        val dialogs = CursesStandardDialogsNativeImpl(onTriggerRelayout = { relayouts++ })
        val buf = CursesScreenBuffer(50, 12)
        buf.clear()

        var alertDone = false
        dialogs.showAlert(null, "Notice", "Saved", BootstrapType.INFO, "OK") { alertDone = true }
        dialogs.paintOverlay(buf, 2, 1, 30, 8)
        expect(buf.dumpText().contains("Notice")).toBe(true)
        expect(buf.dumpText().contains("Saved")).toBe(true)
        dialogs.submitAccept()
        expect(alertDone).toBe(true)

        var confirmRes: Boolean? = null
        dialogs.showConfirm(null, "Delete", "Sure?", "Yes", "No", BootstrapType.DANGER) { confirmRes = it }
        dialogs.submitCancel()
        expect(confirmRes).toBe(false)

        var promptRes: String? = null
        dialogs.showPrompt(null, "Rename", "Name", "old", "hint", "OK", "Cancel") { promptRes = it }
        dialogs.promptText = "new_name"
        dialogs.submitAccept()
        expect(promptRes).toBe("new_name")

        var choiceRes: Int? = null
        dialogs.showChoice(null, "Pick", "One", listOf("A", "B", "C"), 1) { choiceRes = it }
        dialogs.submitAccept()
        expect(choiceRes).toBe(1)

        var colorRes: RgbaColor? = null
        dialogs.showColorChooser(null, "Color", RgbaColor(10, 20, 30, 255)) { colorRes = it }
        dialogs.submitAccept()
        expect(colorRes).toBeNotNull()
        dialogs.showColorChooser(null, "Color", RgbaColor(10, 20, 30, 255)) { colorRes = it }
        dialogs.submitCancel()
        expect(colorRes).toBeNull()

        dialogs.dispose()
        expect(dialogs.isDisposed).toBe(true)

        val grid = CursesLazyGridNativeImpl()
        grid.setColumns(2)
        grid.setMinColumnWidthPx(120)
        grid.setEstimatedRowExtent(24f, 1)
        var lastScrollOffset = -1f
        grid.setOnViewportScrollChanged { off, _ -> lastScrollOffset = off }
        grid.setItemCount(12) { idx ->
            CursesTextNativeImpl().apply { setText("Cell-$idx") }
        }
        grid.nativeWidget.cellX = 0; grid.nativeWidget.cellY = 0; grid.nativeWidget.cellW = 30; grid.nativeWidget.cellH = 3
        buf.clear()
        grid.nativeWidget.paintTree(buf)
        expect(buf.dumpText().contains("Cell-0")).toBe(true)
        expect(buf.dumpText().contains("\u25B2")).toBe(true)

        grid.nativeWidget.onKeyEvent?.invoke(CursesInputEvent.Key("ArrowDown"))
        expect(lastScrollOffset > 0f).toBe(true)
        grid.nativeWidget.onKeyEvent?.invoke(CursesInputEvent.Key("PageDown"))
        grid.nativeWidget.onKeyEvent?.invoke(CursesInputEvent.Key("PageUp"))
        grid.nativeWidget.onKeyEvent?.invoke(CursesInputEvent.Key("ArrowUp"))
        grid.nativeWidget.onMouseEvent?.invoke(CursesInputEvent.Mouse(0, 0, 0, CursesInputEvent.MouseAction.WHEEL_DOWN), 0, 0)
        grid.nativeWidget.onMouseEvent?.invoke(CursesInputEvent.Mouse(0, 0, 0, CursesInputEvent.MouseAction.WHEEL_UP), 0, 0)
        grid.scrollToIndex(4)
        grid.updateViewportMetrics(24f, 72f, 2, 7, 0f, 0f, 144f)
        buf.clear()
        grid.nativeWidget.paintTree(buf)
        expect(buf.dumpText().contains("Cell-2")).toBe(true)
    }

    it("dropdownAndToolPaletteHandleKeyboardMouseAndRendering") {
        val dropdown = CursesDropdownNativeImpl()
        var primaryCalls = 0
        var selectedItemId: String? = null
        dropdown.setLabel("Actions")
        dropdown.setOnPrimaryAction { primaryCalls++ }
        dropdown.setOnItemSelected { selectedItemId = it }

        dropdown.setItems(emptyList())
        dropdown.nativeWidget.onKeyEvent?.invoke(CursesInputEvent.Key("Enter"))
        expect(primaryCalls).toBe(1)

        dropdown.setItems(listOf("new" to "New File", "open" to "Open File", "save" to "Save"))
        dropdown.nativeWidget.cellX = 0; dropdown.nativeWidget.cellY = 0; dropdown.nativeWidget.cellW = 24; dropdown.nativeWidget.cellH = 1
        dropdown.nativeWidget.onKeyEvent?.invoke(CursesInputEvent.Key("Enter")) // open
        dropdown.nativeWidget.onKeyEvent?.invoke(CursesInputEvent.Key("ArrowDown")) // highlight index 1

        val buf = CursesScreenBuffer(40, 10)
        buf.clear()
        dropdown.nativeWidget.paintTree(buf)
        expect(buf.dumpText().contains("Open File")).toBe(true)

        dropdown.nativeWidget.onKeyEvent?.invoke(CursesInputEvent.Key("Enter"))
        expect(selectedItemId).toBe("open")

        // Mouse open + select item 2
        dropdown.nativeWidget.onMouseEvent?.invoke(CursesInputEvent.Mouse(1, 0, 0, CursesInputEvent.MouseAction.PRESS), 1, 0)
        dropdown.nativeWidget.onMouseEvent?.invoke(CursesInputEvent.Mouse(1, 4, 0, CursesInputEvent.MouseAction.PRESS), 1, 4)
        expect(selectedItemId).toBe("save")

        // Escape closes open popup
        dropdown.nativeWidget.onKeyEvent?.invoke(CursesInputEvent.Key("Enter"))
        expect(dropdown.nativeWidget.onKeyEvent?.invoke(CursesInputEvent.Key("Escape"))).toBe(true)

        val palette = CursesToolPaletteNativeImpl()
        var selectedTool: String? = null
        var swappedPair: Pair<RgbaColor, RgbaColor>? = null
        palette.setColumns(2)
        palette.setTools(
            listOf(
                ToolPaletteItem("pen", "Pen", "pen.svg"),
                ToolPaletteItem("brush", "Brush", "brush.svg"),
                ToolPaletteItem("erase", "Erase", "erase.svg")
            ),
            activeToolId = "pen"
        )
        palette.setForegroundColor(RgbaColor.RED)
        palette.setBackgroundColor(RgbaColor.BLUE)
        palette.setOnToolSelected { selectedTool = it }
        palette.setOnColorsSwapped { fg, bg -> swappedPair = fg to bg }

        palette.nativeWidget.cellX = 0; palette.nativeWidget.cellY = 0; palette.nativeWidget.cellW = 24; palette.nativeWidget.cellH = 4
        buf.clear()
        palette.nativeWidget.paintTree(buf)
        expect(buf.dumpText().contains("[Pen]")).toBe(true)
        expect(buf.dumpText().contains("FG:")).toBe(true)

        palette.nativeWidget.onKeyEvent?.invoke(CursesInputEvent.Key("ArrowRight"))
        expect(selectedTool).toBe("brush")
        palette.nativeWidget.onKeyEvent?.invoke(CursesInputEvent.Key("ArrowDown"))
        expect(selectedTool).toBe("erase")
        palette.nativeWidget.onKeyEvent?.invoke(CursesInputEvent.Key("ArrowLeft"))
        expect(selectedTool).toBe("brush")
        palette.nativeWidget.onKeyEvent?.invoke(CursesInputEvent.Key("x"))
        expect(swappedPair).toEqual(RgbaColor.BLUE to RgbaColor.RED)
        palette.setActiveToolId("pen")
        palette.nativeWidget.onMouseEvent?.invoke(CursesInputEvent.Mouse(14, 0, 0, CursesInputEvent.MouseAction.PRESS), 14, 0)
        expect(selectedTool).toBe("brush")
    }
}
