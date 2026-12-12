package com.nexustools.genericui.curses

import com.nexustools.genericui.curses.surface.AsciiColorPixelSurfaceEncoder
import com.nexustools.genericui.curses.surface.BraillePixelSurfaceEncoder
import com.nexustools.genericui.curses.surface.CursesPixelSurfaceMode
import com.nexustools.genericui.curses.surface.CursesPixelSurfaceRenderer
import com.nexustools.genericui.curses.surface.HalfBlockPixelSurfaceEncoder
import com.nexustools.genericui.curses.surface.QuadrantPixelSurfaceEncoder
import com.nexustools.genericui.curses.surface.SextantPixelSurfaceEncoder
import com.nexustools.genericui.curses.terminal.CursesColorQuantizer
import com.nexustools.genericui.curses.terminal.CursesScreenBuffer
import com.nexustools.genericui.enums.ui.ObjectFit
import com.nexustools.genericui.system.surface.SystemInteractiveSurfaceSpec
import com.nexustools.knode.jest.dsl.JestSuite
import com.nexustools.knode.jest.dsl.JestSuiteNode
import com.nexustools.knode.jest.dsl.jestSuite

@JestSuite
val cursesPixelEncodersEdgeSuite: JestSuiteNode = jestSuite("CursesPixelEncodersEdgeTest") {

    it("pixelEncodersHandleBgraStridesSubRegionsAlphaAndUniformFrames") {
        val encoders = listOf(
            HalfBlockPixelSurfaceEncoder(),
            QuadrantPixelSurfaceEncoder(),
            SextantPixelSurfaceEncoder(),
            BraillePixelSurfaceEncoder(),
            AsciiColorPixelSurfaceEncoder()
        )

        // Uniform solid BGRA buffer with alpha=255 and padding bytes per row
        val srcW = 6
        val srcH = 6
        val stride = srcW * 4 + 4
        val bgraUniform = ByteArray(stride * srcH)
        for (y in 0 until srcH) {
            for (x in 0 until srcW) {
                val i = y * stride + x * 4
                bgraUniform[i] = 200.toByte()     // B
                bgraUniform[i + 1] = 100.toByte() // G
                bgraUniform[i + 2] = 50.toByte()  // R
                bgraUniform[i + 3] = 255.toByte() // A
            }
        }

        val expectedRgb = CursesColorQuantizer.rgb(50, 100, 200)
        for (encoder in encoders) {
            val buf = CursesScreenBuffer(6, 4)
            encoder.encode(
                buffer = buf,
                dstX = 1,
                dstY = 1,
                dstW = 4,
                dstH = 2,
                pixels = bgraUniform,
                srcWidth = srcW,
                srcHeight = srcH,
                srcX = 1,
                srcY = 1,
                srcW = 4,
                srcH = 4,
                isBgra = true,
                rowStrideBytes = stride
            )
            val cell = buf.getCell(1, 1)
            expect(cell.char.isNotEmpty()).toBe(true)
            expect(cell.fg == expectedRgb || cell.bg == expectedRgb).toBe(true)

            // Empty / zero-size guards must not throw
            encoder.encode(buf, 0, 0, 0, 2, ByteArray(0), 0, 0)
            encoder.encode(buf, 0, 0, 2, 0, bgraUniform, srcW, srcH)
        }

        // Semi-transparent & fully transparent RGBA pixels
        val alphaRgba = ByteArray(4 * 4 * 4)
        for (i in alphaRgba.indices step 4) {
            val pixelIdx = i / 4
            alphaRgba[i] = 240.toByte()
            alphaRgba[i + 1] = 120.toByte()
            alphaRgba[i + 2] = 60.toByte()
            alphaRgba[i + 3] = if (pixelIdx % 2 == 0) 0.toByte() else 128.toByte()
        }
        val alphaBuf = CursesScreenBuffer(4, 2)
        HalfBlockPixelSurfaceEncoder().encode(alphaBuf, 0, 0, 4, 2, alphaRgba, 4, 4, isBgra = false)
        expect(alphaBuf.getCell(0, 0).char.isNotEmpty()).toBe(true)
    }

    it("pixelSurfaceRendererCoversAllModesFitPoliciesAndEmptyGuard") {
        val rgba = ByteArray(8 * 8 * 4) { idx ->
            when (idx % 4) {
                0 -> 220.toByte()
                1 -> 180.toByte()
                2 -> 40.toByte()
                else -> 255.toByte()
            }
        }
        val emptyBuf = CursesScreenBuffer(10, 5)
        expect(CursesPixelSurfaceRenderer.renderRgba(emptyBuf, 0, 0, 10, 5, ByteArray(0), 8, 8)).toBe(false)
        expect(CursesPixelSurfaceRenderer.renderBgra(emptyBuf, 0, 0, 0, 5, rgba, 8, 8)).toBe(false)

        for (mode in CursesPixelSurfaceMode.entries) {
            expect(CursesPixelSurfaceRenderer.encoderFor(mode).mode).toBe(mode)
            val buf = CursesScreenBuffer(20, 6)
            val ok = CursesPixelSurfaceRenderer.renderBgra(
                buffer = buf,
                x = 0,
                y = 0,
                w = 20,
                h = 6,
                bgraBytes = rgba,
                srcWidth = 8,
                srcHeight = 8,
                mode = mode,
                fitMode = ObjectFit.CONTAIN,
                onPostSurfaceRender = { targetBuf, bounds ->
                    targetBuf.drawText(
                        x = bounds.x,
                        y = bounds.y + bounds.height - 1,
                        text = "Line2",
                        maxWidth = bounds.width,
                        fg = 0xFFFFFF,
                        bg = 0x000000
                    )
                }
            )
            expect(ok).toBe(true)
            expect(buf.dumpText().contains("Line2")).toBe(true)
        }

        val emptyCaptureSpec = SystemInteractiveSurfaceSpec(
            surfaceWidth = { 8 },
            surfaceHeight = { 8 },
            swapCount = { 0L },
            captureBgra = { ByteArray(0) },
            defaultAspectRatio = 1f,
            contentFitMode = { ObjectFit.COVER }
        )
        expect(
            CursesPixelSurfaceRenderer.renderSpec(emptyBuf, 0, 0, 10, 5, emptyCaptureSpec)
        ).toBe(false)
        val nullProviderSpec = SystemInteractiveSurfaceSpec(
            surfaceWidth = { 8 },
            surfaceHeight = { 8 },
            swapCount = { 0L },
            captureBgra = null,
            defaultAspectRatio = 1f,
            contentFitMode = { ObjectFit.COVER }
        )
        expect(
            CursesPixelSurfaceRenderer.renderSpec(emptyBuf, 0, 0, 10, 5, nullProviderSpec)
        ).toBe(false)
    }
}
