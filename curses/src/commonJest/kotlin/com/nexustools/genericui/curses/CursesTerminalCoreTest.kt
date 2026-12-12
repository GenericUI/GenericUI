package com.nexustools.genericui.curses

import com.nexustools.genericui.curses.core.CursesFocusManager
import com.nexustools.genericui.curses.core.CursesWidgetHandle
import com.nexustools.genericui.curses.terminal.CursesColorDepth
import com.nexustools.genericui.curses.terminal.CursesColorQuantizer
import com.nexustools.genericui.curses.terminal.CursesDiffRenderer
import com.nexustools.genericui.curses.terminal.CursesInputEvent
import com.nexustools.genericui.curses.terminal.CursesInputParser
import com.nexustools.genericui.curses.terminal.CursesScreenBuffer
import com.nexustools.knode.jest.dsl.JestSuite
import com.nexustools.knode.jest.dsl.JestSuiteNode
import com.nexustools.knode.jest.dsl.jestSuite

@JestSuite
val cursesTerminalCoreSuite: JestSuiteNode = jestSuite("CursesTerminalCoreTest") {

    it("screenBufferClipsDrawsBoxesAndClearsCorrectly") {
        val buf = CursesScreenBuffer(20, 6)
        buf.clear()
        buf.drawBox(0, 0, 20, 6, title = "Demo", fg = 0xFFFFFF, bg = 0x101010, doubleLine = false, focused = false)
        expect(buf.getCell(0, 0).char).toBe("\u250C")
        expect(buf.getCell(19, 0).char).toBe("\u2510")
        expect(buf.getCell(0, 5).char).toBe("\u2514")
        expect(buf.getCell(19, 5).char).toBe("\u2518")

        buf.pushClip(2, 2, 5, 1)
        buf.drawText(1, 2, "ABCDEFGH", maxWidth = 10, fg = 0x00FF00, bg = 0x000000, bold = true)
        buf.popClip()

        expect(buf.getCell(1, 2).char).toBe(" ")
        expect(buf.getCell(2, 2).char).toBe("B")
        expect(buf.getCell(6, 2).char).toBe("F")
        expect(buf.getCell(7, 2).char).toBe(" ")
        expect(buf.getCell(2, 2).bold).toBe(true)

        val dump = buf.dumpText()
        expect(dump.contains("Demo")).toBe(true)
        expect(dump.contains("BCDEF")).toBe(true)
    }

    it("diffRendererEmitsMinimalAnsiAndDeduplicatesFrames") {
        val buf = CursesScreenBuffer(10, 3)
        val renderer = CursesDiffRenderer(CursesColorDepth.TRUECOLOR)
        buf.clear()
        buf.drawText(0, 0, "Hi", fg = 0xFF8000, bg = 0x001020, bold = true)
        val firstFrame = renderer.renderDiff(buf, fullRedraw = false)
        expect(firstFrame.contains("\u001b[1;1H")).toBe(true)
        expect(firstFrame.contains("38;2;255;128;0")).toBe(true)
        expect(firstFrame.contains("48;2;0;16;32")).toBe(true)
        expect(firstFrame.contains("Hi")).toBe(true)

        // Identical back buffer produces zero diff output
        val noChange = renderer.renderDiff(buf, fullRedraw = false)
        expect(noChange).toBe("")

        // Mutating one cell only emits cursor move for that single cell
        buf.setCell(4, 2, "X", fg = 0xFFFFFF, bg = 0x000000)
        val delta = renderer.renderDiff(buf, fullRedraw = false)
        expect(delta.contains("\u001b[3;5H")).toBe(true)
        expect(delta.contains("X")).toBe(true)
        expect(delta.contains("Hi")).toBe(false)
    }

    it("colorQuantizerPacksBlendsAndQuantizesAllColorDepths") {
        val packed = CursesColorQuantizer.rgb(255, 128, 64)
        expect(CursesColorQuantizer.red(packed)).toBe(255)
        expect(CursesColorQuantizer.green(packed)).toBe(128)
        expect(CursesColorQuantizer.blue(packed)).toBe(64)

        val blended = CursesColorQuantizer.blendOver(0xFF0000, alpha = 128, bgRgb = 0x0000FE)
        expect(CursesColorQuantizer.red(blended) in 126..130).toBe(true)
        expect(CursesColorQuantizer.blue(blended) in 125..129).toBe(true)

        expect(CursesColorQuantizer.nearestXterm256Index(0xFF0000)).toBe(196)
        expect(CursesColorQuantizer.nearestAnsi16Index(0x00FF00)).toBe(10)

        val sb256 = StringBuilder()
        CursesColorQuantizer.appendForegroundSgr(sb256, 0xFF0000, CursesColorDepth.ANSI_256)
        expect(sb256.toString()).toBe("38;5;196")

        val sb16 = StringBuilder()
        CursesColorQuantizer.appendBackgroundSgr(sb16, 0xFFFFFF, CursesColorDepth.ANSI_16)
        expect(sb16.toString()).toBe("107")
    }

    it("inputParserDecodesKeysSgrMouseAndBracketedPaste") {
        val parser = CursesInputParser()
        val keyEvents = parser.feedString("\u001b[A\u001b[B\u001b[5~\u001b[Z\r\u0003")
        expect(keyEvents.size).toBe(6)
        expect((keyEvents[0] as CursesInputEvent.Key).key).toBe("ArrowUp")
        expect((keyEvents[1] as CursesInputEvent.Key).key).toBe("ArrowDown")
        expect((keyEvents[2] as CursesInputEvent.Key).key).toBe("PageUp")
        val shiftTab = keyEvents[3] as CursesInputEvent.Key
        expect(shiftTab.key).toBe("Tab")
        expect(shiftTab.shift).toBe(true)
        expect((keyEvents[4] as CursesInputEvent.Key).key).toBe("Enter")
        val ctrlC = keyEvents[5] as CursesInputEvent.Key
        expect(ctrlC.key).toBe("c")
        expect(ctrlC.ctrl).toBe(true)

        val mouseEvents = parser.feedString("\u001b[<0;12;5M\u001b[<0;12;5m\u001b[<64;3;4M")
        expect(mouseEvents.size).toBe(3)
        val press = mouseEvents[0] as CursesInputEvent.Mouse
        expect(press.x).toBe(11)
        expect(press.y).toBe(4)
        expect(press.action).toBe(CursesInputEvent.MouseAction.PRESS)
        expect((mouseEvents[1] as CursesInputEvent.Mouse).action).toBe(CursesInputEvent.MouseAction.RELEASE)
        expect((mouseEvents[2] as CursesInputEvent.Mouse).action).toBe(CursesInputEvent.MouseAction.WHEEL_UP)

        val pasteEvents = parser.feedString("\u001b[200~hello\nworld\u001b[201~")
        expect(pasteEvents.size).toBe(1)
        expect((pasteEvents[0] as CursesInputEvent.Paste).text).toBe("hello\nworld")

        val splitEsc = parser.feedString("\u001b")
        expect(splitEsc.isEmpty()).toBe(true)
        val flushed = parser.flushPendingEscape()
        expect(flushed.size).toBe(1)
        expect((flushed[0] as CursesInputEvent.Key).key).toBe("Escape")
    }

    it("focusManagerTraversesTabOrderDirectionalAndMouseHits") {
        val root = CursesWidgetHandle("root").apply {
            cellX = 0; cellY = 0; cellW = 80; cellH = 24
        }
        val a = CursesWidgetHandle("a").apply {
            isFocusable = true; tabIndex = 2; cellX = 2; cellY = 2; cellW = 10; cellH = 1
        }
        val b = CursesWidgetHandle("b").apply {
            isFocusable = true; tabIndex = 1; cellX = 20; cellY = 2; cellW = 10; cellH = 1
        }
        val c = CursesWidgetHandle("c").apply {
            isFocusable = true; tabIndex = 0; cellX = 2; cellY = 6; cellW = 10; cellH = 1
        }
        val disabled = CursesWidgetHandle("disabled").apply {
            isFocusable = true; isEnabled = false; cellX = 30; cellY = 6; cellW = 10; cellH = 1
        }
        root.addChild(a)
        root.addChild(b)
        root.addChild(c)
        root.addChild(disabled)

        val fm = CursesFocusManager()
        val ordered = fm.collectFocusable(root)
        expect(ordered.map { it.tag }).toEqual(listOf("b", "a", "c"))

        expect(fm.focusNext(root)?.tag).toBe("b")
        expect(b.isFocused).toBe(true)
        expect(fm.focusNext(root)?.tag).toBe("a")
        expect(b.isFocused).toBe(false)
        expect(a.isFocused).toBe(true)
        expect(fm.focusDirectional(root, 0, 1)?.tag).toBe("c")
        expect(fm.focusPrevious(root)?.tag).toBe("a")

        expect(fm.handleMouseFocus(root, 22, 2)?.tag).toBe("b")
        expect(fm.handleMouseFocus(root, 32, 6)).toBe(null)
        fm.clearFocus()
        expect(fm.focusedHandle).toBe(null)
    }
}
