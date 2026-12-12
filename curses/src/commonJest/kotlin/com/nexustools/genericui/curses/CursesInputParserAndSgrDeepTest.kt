package com.nexustools.genericui.curses

import com.nexustools.genericui.curses.core.CursesLauncher
import com.nexustools.genericui.curses.core.CursesWidgetHandle
import com.nexustools.genericui.curses.terminal.CursesColorDepth
import com.nexustools.genericui.curses.terminal.CursesColorQuantizer
import com.nexustools.genericui.curses.terminal.CursesDiffRenderer
import com.nexustools.genericui.curses.terminal.CursesHeadlessTerminalDriver
import com.nexustools.genericui.curses.terminal.CursesInputEvent
import com.nexustools.genericui.curses.terminal.CursesInputParser
import com.nexustools.genericui.curses.terminal.CursesScreenBuffer
import com.nexustools.knode.jest.dsl.JestSuite
import com.nexustools.knode.jest.dsl.JestSuiteNode
import com.nexustools.knode.jest.dsl.jestSuite

@JestSuite
val cursesInputParserAndSgrDeepSuite: JestSuiteNode = jestSuite("CursesInputParserAndSgrDeepTest") {

    it("inputParserDecodesCsiSs3ModifiersPasteMouseAndGraphemes") {
        val parser = CursesInputParser()
        expect(parser.feed(ByteArray(0), 0).isEmpty()).toBe(true)

        val csiSeq = "\u001b[1;5A\u001b[1;3B\u001b[1;2C\u001b[1;9D\u001b[H\u001b[F\u001b[Z" +
            "\u001b[2~\u001b[3~\u001b[5~\u001b[6~\u001b[15~\u001b[24~"
        val csiEvents = parser.feed(csiSeq.encodeToByteArray())
        val keys = csiEvents.filterIsInstance<CursesInputEvent.Key>()
        expect(keys.any { it.key == "ArrowUp" && it.ctrl }).toBe(true)
        expect(keys.any { it.key == "ArrowDown" && it.alt }).toBe(true)
        expect(keys.any { it.key == "ArrowRight" && it.shift }).toBe(true)
        expect(keys.any { it.key == "ArrowLeft" && it.meta }).toBe(true)
        expect(keys.any { it.key == "Home" }).toBe(true)
        expect(keys.any { it.key == "End" }).toBe(true)
        expect(keys.any { it.key == "Tab" && it.shift }).toBe(true)
        expect(keys.any { it.key == "Insert" }).toBe(true)
        expect(keys.any { it.key == "Delete" }).toBe(true)
        expect(keys.any { it.key == "PageUp" }).toBe(true)
        expect(keys.any { it.key == "PageDown" }).toBe(true)
        expect(keys.any { it.key == "F5" }).toBe(true)
        expect(keys.any { it.key == "F12" }).toBe(true)

        val ss3Events = parser.feedString("\u001bOP\u001bOQ\u001bOR\u001bOS\u001bOH\u001bOF")
            .filterIsInstance<CursesInputEvent.Key>()
        expect(ss3Events.map { it.key }).toEqual(listOf("F1", "F2", "F3", "F4", "Home", "End"))

        val altAndCtrl = parser.feedString("\u001b\r\u001b\t\u001b\u007f\u001bX\u0001\r\n\t\u007f")
            .filterIsInstance<CursesInputEvent.Key>()
        expect(altAndCtrl.any { it.key == "Enter" && it.alt }).toBe(true)
        expect(altAndCtrl.any { it.key == "Tab" && it.alt }).toBe(true)
        expect(altAndCtrl.any { it.key == "Backspace" && it.alt }).toBe(true)
        expect(altAndCtrl.any { it.key == "X" && it.alt && it.shift }).toBe(true)
        expect(altAndCtrl.any { it.key == "a" && it.ctrl }).toBe(true)
        expect(altAndCtrl.any { it.key == "Enter" && !it.alt }).toBe(true)

        // Bracketed paste across chunks
        expect(parser.feedString("\u001b[200~hello ").isEmpty()).toBe(true)
        val pasteEvents = parser.feedString("world\u001b[201~")
        expect(pasteEvents.size).toBe(1)
        expect((pasteEvents[0] as CursesInputEvent.Paste).text).toBe("hello world")

        // SGR mouse press, release, drag, move, wheel up/down with modifiers
        val mouseEvents = parser.feedString(
            "\u001b[<0;12;6M\u001b[<0;12;6m\u001b[<32;13;6M\u001b[<35;14;6M\u001b[<68;14;6M\u001b[<65;14;6M"
        ).filterIsInstance<CursesInputEvent.Mouse>()
        expect(mouseEvents.map { it.action }).toEqual(
            listOf(
                CursesInputEvent.MouseAction.PRESS,
                CursesInputEvent.MouseAction.RELEASE,
                CursesInputEvent.MouseAction.DRAG,
                CursesInputEvent.MouseAction.MOVE,
                CursesInputEvent.MouseAction.WHEEL_UP,
                CursesInputEvent.MouseAction.WHEEL_DOWN
            )
        )
        expect(mouseEvents[4].shift).toBe(true)

        // Trailing escape flushed cleanly
        expect(parser.feedString("\u001b").isEmpty()).toBe(true)
        val flushed = parser.flushPendingEscape().filterIsInstance<CursesInputEvent.Key>()
        expect(flushed.single().key).toBe("Escape")
        parser.clear()
    }

    it("colorQuantizerAndDiffRendererEmitValidSgrAcrossAllColorDepths") {
        expect(CursesColorQuantizer.blendOver(0xFFFFFF, 0, 0x102030)).toBe(0x102030)
        expect(CursesColorQuantizer.blendOver(0xFFFFFF, 255, 0x102030)).toBe(0xFFFFFF)
        val mid = CursesColorQuantizer.blendOver(0xFF0000, 128, 0x0000FF)
        expect(CursesColorQuantizer.red(mid) > 100 && CursesColorQuantizer.blue(mid) > 100).toBe(true)

        val grayIdx = CursesColorQuantizer.nearestXterm256Index(0x6C6C6C)
        expect(grayIdx in 232..255).toBe(true)
        val cubeIdx = CursesColorQuantizer.nearestXterm256Index(0xFF5500)
        expect(cubeIdx in 16..231).toBe(true)
        expect(CursesColorQuantizer.ansi16ForegroundSgrCode(9)).toBe(91)
        expect(CursesColorQuantizer.ansi16BackgroundSgrCode(9)).toBe(101)

        val buf = CursesScreenBuffer(12, 4)
        for (depth in CursesColorDepth.entries) {
            buf.invalidateFront()
            buf.clear()
            buf.setCell(0, 0, "A", fg = 0xFF8800, bg = 0x102040, bold = true, underline = true, inverse = true, italic = true, dim = true)
            buf.setCell(5, 2, "B", fg = -1, bg = -1)
            val renderer = CursesDiffRenderer(depth)
            val ansi = renderer.renderDiff(buf, fullRedraw = false)
            expect(ansi.contains("A")).toBe(true)
            expect(ansi.contains("B")).toBe(true)
            expect(ansi.endsWith("\u001b[0m")).toBe(true)
            // Identical second pass emits empty diff
            expect(renderer.renderDiff(buf, fullRedraw = false)).toBe("")
        }
    }

    it("cursesLauncherDispatchesMousePasteResizeFocusAndRunLoop") {
        CursesLauncher.resetRuntimeState()
        val root = CursesWidgetHandle("genericui:window", "window").apply {
            cellX = 0; cellY = 0; cellW = 40; cellH = 12
        }
        var btnClicks = 0
        var contextMenus = 0
        var wheelCount = 0
        var pasteText = ""
        val btn1 = CursesWidgetHandle("button", "btn").apply {
            isFocusable = true; cellX = 2; cellY = 2; cellW = 10; cellH = 2
            onClick = { btnClicks++ }
            onContextMenu = { contextMenus++ }
            onWheel = { wheelCount++ }
        }
        val input = CursesWidgetHandle("input", "input").apply {
            isFocusable = true; cellX = 2; cellY = 5; cellW = 16; cellH = 1
            onPasteEvent = { p -> pasteText = p.text; true }
        }
        root.addChild(btn1)
        root.addChild(input)
        CursesLauncher.registerRootHandle(root)

        val buf = CursesScreenBuffer(40, 12)
        CursesLauncher.dispatchInputEvent(CursesInputEvent.Key("Tab"), buf)
        expect(CursesLauncher.focusManager.focusedHandle).toBe(btn1)
        CursesLauncher.dispatchInputEvent(CursesInputEvent.Key("Enter"), buf)
        expect(btnClicks).toBe(1)

        // ArrowDown moves focus to input; paste dispatches to input
        CursesLauncher.dispatchInputEvent(CursesInputEvent.Key("ArrowDown"), buf)
        expect(CursesLauncher.focusManager.focusedHandle).toBe(input)
        CursesLauncher.dispatchInputEvent(CursesInputEvent.Paste("pasted"), buf)
        expect(pasteText).toBe("pasted")

        // Shift+Tab returns to btn1
        CursesLauncher.dispatchInputEvent(CursesInputEvent.Key("Tab", shift = true), buf)
        expect(CursesLauncher.focusManager.focusedHandle).toBe(btn1)

        // Mouse press + release triggers click; button=2 triggers context menu; wheel triggers onWheel
        CursesLauncher.dispatchInputEvent(CursesInputEvent.Mouse(3, 2, 0, CursesInputEvent.MouseAction.PRESS), buf)
        CursesLauncher.dispatchInputEvent(CursesInputEvent.Mouse(3, 2, 0, CursesInputEvent.MouseAction.RELEASE), buf)
        CursesLauncher.dispatchInputEvent(CursesInputEvent.Mouse(3, 2, 2, CursesInputEvent.MouseAction.PRESS), buf)
        CursesLauncher.dispatchInputEvent(CursesInputEvent.Mouse(3, 2, 0, CursesInputEvent.MouseAction.WHEEL_DOWN), buf)
        expect(btnClicks).toBe(2)
        expect(contextMenus).toBe(1)
        expect(wheelCount).toBe(1)

        val driver = CursesHeadlessTerminalDriver(initialCols = 32, initialRows = 10)
        CursesLauncher.runLoop(driver = driver, buffer = buf, pollTimeoutMs = 0, maxIterations = 2)
        expect(driver.capturedWrites.isNotEmpty()).toBe(true)

        // Ctrl+Q sets exitRequested
        CursesLauncher.dispatchInputEvent(CursesInputEvent.Key("q", ctrl = true), buf)
        expect(CursesLauncher.exitRequested).toBe(true)

        CursesLauncher.unregisterRootHandle(root)
        CursesLauncher.resetRuntimeState()
    }
}
