package com.nexustools.genericui.curses

import com.nexustools.genericui.component.content.ImageView
import com.nexustools.genericui.component.feedback.Spinner
import com.nexustools.genericui.component.layout.ScrollView
import com.nexustools.genericui.curses.core.CursesSurfaceRenderHooks
import com.nexustools.genericui.curses.core.CursesWidgetHandle
import com.nexustools.genericui.curses.impl.CursesDockAreaNativeImpl
import com.nexustools.genericui.curses.impl.CursesImageNativeImpl
import com.nexustools.genericui.curses.impl.CursesScrollViewNativeImpl
import com.nexustools.genericui.curses.impl.CursesSpinnerNativeImpl
import com.nexustools.genericui.curses.impl.drawHorizontalScrollbar
import com.nexustools.genericui.curses.impl.drawVerticalScrollbar
import com.nexustools.genericui.curses.impl.resolveWidgetBackground
import com.nexustools.genericui.curses.impl.resolveWidgetForeground
import com.nexustools.genericui.curses.impl.truncateTextToWidth
import com.nexustools.genericui.curses.surface.CursesPixelSurfaceMode
import com.nexustools.genericui.curses.surface.CursesPixelSurfaceRenderer
import com.nexustools.genericui.curses.terminal.CursesInputEvent
import com.nexustools.genericui.curses.terminal.CursesScreenBuffer
import com.nexustools.genericui.enums.dock.DockPosition
import com.nexustools.genericui.event.WheelEvent
import com.nexustools.genericui.image.ImageBuffer
import com.nexustools.genericui.image.PixelFormat
import com.nexustools.knode.jest.dsl.JestSuite
import com.nexustools.knode.jest.dsl.JestSuiteNode
import com.nexustools.knode.jest.dsl.expect
import com.nexustools.knode.jest.dsl.jestSuite

@JestSuite
val wave5CursesCoverageSuite: JestSuiteNode = jestSuite("Wave5CursesCoverageTest") {

    it("covers quantizeTwoColors multi-color k-means across all pixel surface encoder modes", timeoutMs = 10_000L) {
        // Multi-color 12x12 checkerboard/gradient RGBA image triggers farthest-pair seeding & k-means refinement
        val w = 12
        val h = 12
        val rgba = ByteArray(w * h * 4)
        for (y in 0 until h) {
            for (x in 0 until w) {
                val i = (y * w + x) * 4
                val isBright = ((x + y) % 2 == 0)
                rgba[i] = (if (isBright) 240 else 15).toByte()
                rgba[i + 1] = (if (x % 3 == 0) 210 else 30).toByte()
                rgba[i + 2] = (if (y % 3 == 0) 230 else 25).toByte()
                rgba[i + 3] = 255.toByte()
            }
        }
        for (mode in CursesPixelSurfaceMode.entries) {
            val buf = CursesScreenBuffer(10, 6)
            val ok = CursesPixelSurfaceRenderer.renderRgba(buf, 0, 0, 10, 6, rgba, w, h, mode = mode)
            expect(ok).toBe(true)
            expect(buf.getCell(0, 0).char.isNotEmpty()).toBe(true)
        }
    }

    it("covers scrollbars, widget color helpers, CursesScreenBuffer defaults, Spinner, DockArea, ScrollView, and ImageView", timeoutMs = 10_000L) {
        val buf = CursesScreenBuffer(30, 12)
        buf.fillRect(0, 0, 30, 12)
        buf.drawBox(0, 0, 30, 12)
        buf.setCell(1, 1)
        expect(buf.getFrontCell(-1, -1).char).toEqual(" ")
        expect(buf.getFrontCell(0, 0).char.isNotEmpty()).toBe(true)

        // Horizontal & vertical scrollbars including edge sizes (width=1, height=1, early returns)
        drawHorizontalScrollbar(buf, 2, 10, 10, scrollOffset = 3, viewportExtent = 5, totalExtent = 20)
        drawHorizontalScrollbar(buf, 2, 11, 1, scrollOffset = 0, viewportExtent = 5, totalExtent = 20)
        drawHorizontalScrollbar(buf, 2, 9, 10, scrollOffset = 0, viewportExtent = 20, totalExtent = 10)
        drawVerticalScrollbar(buf, 28, 1, 1, scrollOffset = 0, viewportExtent = 2, totalExtent = 10)
        expect(truncateTextToWidth("abcdef", 1)).toEqual("a")
        expect(truncateTextToWidth("abcdef", 0)).toEqual("")

        val h = CursesWidgetHandle("div")
        h.isEnabled = false
        resolveWidgetForeground(h)
        h.isEnabled = true
        h.isFocused = true
        h.focusRingColorRgb = 0x112233
        resolveWidgetForeground(h)
        h.isFocused = false
        h.fgColorRgb = 0x445566
        h.bgColorRgb = 0x101010
        resolveWidgetForeground(h)
        resolveWidgetBackground(h)

        // Spinner
        var relayouts = 0
        val spinner = CursesSpinnerNativeImpl(Spinner(), onTriggerRelayout = { relayouts++ })
        spinner.setGrowStyle(true)
        spinner.setLabel("Working")
        expect(spinner.component).toBeNotNull()
        expect(spinner.nativeWidget.onMeasurePreferredSize?.invoke(20, 5)?.width).toEqual(9)
        spinner.nativeWidget.onPaint?.invoke(buf, 2, 2, 15, 1, false)
        spinner.setGrowStyle(false)
        spinner.setLabel(null)
        spinner.nativeWidget.onPaint?.invoke(buf, 2, 3, 5, 1, false)
        expect(relayouts >= 1).toBe(true)

        // DockArea
        val dock = CursesDockAreaNativeImpl()
        dock.setPosition(DockPosition.BOTTOM)
        dock.setCollapsed(true)
        expect(dock.isCollapsed()).toBe(true)
        dock.nativeWidget.onPaint?.invoke(buf, 1, 1, 10, 4, true)
        dock.setCollapsed(false)
        expect(dock.isCollapsed()).toBe(false)

        // ScrollView secondary ctor, tall child paint, key & wheel events, scrollToBottom
        val sv = CursesScrollViewNativeImpl("div")
        sv.nativeWidget.cellX = 0
        sv.nativeWidget.cellY = 0
        sv.nativeWidget.cellW = 20
        sv.nativeWidget.cellH = 5
        val child = CursesWidgetHandle("p").apply {
            cellX = 0; cellY = 0; cellW = 18; cellH = 15; isVisible = true
        }
        sv.nativeWidget.addChild(child)
        sv.nativeWidget.onPaint?.invoke(buf, 0, 0, 20, 5, true)
        sv.nativeWidget.onKeyEvent?.invoke(CursesInputEvent.Key("ArrowDown"))
        sv.nativeWidget.onKeyEvent?.invoke(CursesInputEvent.Key("PageDown"))
        sv.nativeWidget.onKeyEvent?.invoke(CursesInputEvent.Key("ArrowUp"))
        sv.nativeWidget.onKeyEvent?.invoke(CursesInputEvent.Key("PageUp"))
        sv.nativeWidget.onKeyEvent?.invoke(CursesInputEvent.Key("End"))
        sv.nativeWidget.onKeyEvent?.invoke(CursesInputEvent.Key("Home"))
        sv.nativeWidget.onKeyEvent?.invoke(CursesInputEvent.Key("Enter"))
        sv.nativeWidget.onWheel?.invoke(WheelEvent(x = 0f, y = 0f, deltaX = 0f, deltaY = 2f))
        sv.nativeWidget.onWheel?.invoke(WheelEvent(x = 0f, y = 0f, deltaX = 0f, deltaY = -1f))
        sv.scrollToBottom()

        // ImageView fallback text, error callback, tiny bounds, and ImageBuffer render
        val img = CursesImageNativeImpl(ImageView())
        img.setSourceUrl("https://example.com/pic.png")
        expect(img.getSourceUrl()).toEqual("https://example.com/pic.png")
        img.setOnError {}
        img.nativeWidget.onPaint?.invoke(buf, 1, 1, 1, 1, false)
        img.nativeWidget.onPaint?.invoke(buf, 2, 4, 12, 4, false)
        val pix = ImageBuffer(4, 4, PixelFormat.RGB_888)
        img.setImageBuffer(pix)
        val prevHook = CursesSurfaceRenderHooks.renderInteractiveSurface
        try {
            CursesSurfaceRenderHooks.renderInteractiveSurface = { _, _, _, _, _, _, _ -> true }
            img.nativeWidget.onPaint?.invoke(buf, 2, 4, 8, 4, false)
        } finally {
            CursesSurfaceRenderHooks.renderInteractiveSurface = prevHook
        }
    }
}
