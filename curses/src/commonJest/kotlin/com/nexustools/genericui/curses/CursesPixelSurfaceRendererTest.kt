package com.nexustools.genericui.curses

import com.nexustools.genericui.curses.core.CursesSurfaceRenderHooks
import com.nexustools.genericui.curses.core.CursesWidgetHandle
import com.nexustools.genericui.curses.impl.CursesImageNativeImpl
import com.nexustools.genericui.curses.surface.AsciiColorPixelSurfaceEncoder
import com.nexustools.genericui.curses.surface.BraillePixelSurfaceEncoder
import com.nexustools.genericui.curses.surface.CursesPixelSurfaceInstaller
import com.nexustools.genericui.curses.surface.CursesPixelSurfaceMode
import com.nexustools.genericui.curses.surface.CursesPixelSurfaceRenderer
import com.nexustools.genericui.curses.surface.HalfBlockPixelSurfaceEncoder
import com.nexustools.genericui.curses.surface.QuadrantPixelSurfaceEncoder
import com.nexustools.genericui.curses.surface.SextantPixelSurfaceEncoder
import com.nexustools.genericui.curses.terminal.CursesScreenBuffer
import com.nexustools.genericui.enums.ui.ObjectFit
import com.nexustools.genericui.geometry.Rect
import com.nexustools.genericui.image.ImageBuffer
import com.nexustools.genericui.image.PixelFormat
import com.nexustools.genericui.style.color.RgbaColor
import com.nexustools.genericui.system.surface.SystemInteractiveSurfaceSpec
import com.nexustools.genericui.system.surface.SystemSurfaceWidgetHooks
import com.nexustools.knode.jest.dsl.JestSuite
import com.nexustools.knode.jest.dsl.JestSuiteNode
import com.nexustools.knode.jest.dsl.jestSuite

@JestSuite
val cursesPixelSurfaceRendererSuite: JestSuiteNode = jestSuite("CursesPixelSurfaceRendererTest") {

    it("allFiveEncodersProduceExpectedGlyphFamiliesAndColors") {
        val srcW = 4
        val srcH = 8
        val rgba = ByteArray(srcW * srcH * 4)
        for (py in 0 until srcH) {
            for (px in 0 until srcW) {
                val idx = (py * srcW + px) * 4
                val topHalf = py < srcH / 2
                val leftHalf = px < srcW / 2
                rgba[idx] = (if (topHalf) 240 else 20).toByte()
                rgba[idx + 1] = (if (leftHalf) 200 else 30).toByte()
                rgba[idx + 2] = (if (!topHalf && !leftHalf) 230 else 40).toByte()
                rgba[idx + 3] = 255.toByte()
            }
        }

        val halfBuf = CursesScreenBuffer(2, 2)
        HalfBlockPixelSurfaceEncoder().encode(halfBuf, 0, 0, 2, 2, rgba, srcW, srcH)
        expect(halfBuf.getCell(0, 0).char).toBe("\u2580")

        val quadBuf = CursesScreenBuffer(2, 2)
        QuadrantPixelSurfaceEncoder().encode(quadBuf, 0, 0, 2, 2, rgba, srcW, srcH)
        val quadGlyph = quadBuf.getCell(0, 1).char
        expect(quadGlyph.isNotEmpty()).toBe(true)
        val quadCp = quadGlyph[0].code
        expect(quadCp == 0x0020 || quadCp in 0x2580..0x259F).toBe(true)

        val sextantBuf = CursesScreenBuffer(2, 2)
        SextantPixelSurfaceEncoder().encode(sextantBuf, 0, 0, 2, 2, rgba, srcW, srcH)
        val sextantGlyph = sextantBuf.getCell(0, 0).char
        expect(sextantGlyph.isNotEmpty()).toBe(true)
        val isValidSextant = if (sextantGlyph.length == 2 && sextantGlyph[0].isHighSurrogate()) {
            val cp = 0x10000 + ((sextantGlyph[0].code - 0xD800) shl 10) + (sextantGlyph[1].code - 0xDC00)
            cp in 0x1FB00..0x1FB3B
        } else {
            val cp = sextantGlyph[0].code
            cp == 0x0020 || cp == 0x258C || cp == 0x2590 || cp == 0x2588
        }
        expect(isValidSextant).toBe(true)

        val brailleBuf = CursesScreenBuffer(2, 2)
        BraillePixelSurfaceEncoder().encode(brailleBuf, 0, 0, 2, 2, rgba, srcW, srcH)
        val brailleCp = brailleBuf.getCell(0, 0).char[0].code
        expect(brailleCp in 0x2800..0x28FF).toBe(true)

        val asciiBuf = CursesScreenBuffer(2, 2)
        AsciiColorPixelSurfaceEncoder().encode(asciiBuf, 0, 0, 2, 2, rgba, srcW, srcH)
        val asciiCh = asciiBuf.getCell(0, 0).char
        expect(" .:-=+*#%@".contains(asciiCh)).toBe(true)
    }

    it("onPostSurfaceRenderCallbackRendersCrispTextOverQuantizedSurface") {
        val srcW = 16
        val srcH = 12
        val bgra = ByteArray(srcW * srcH * 4)
        for (py in 0 until srcH) {
            for (px in 0 until srcW) {
                val i = (py * srcW + px) * 4
                bgra[i] = 180.toByte()     // B
                bgra[i + 1] = 100.toByte() // G
                bgra[i + 2] = 40.toByte()  // R
                bgra[i + 3] = 255.toByte() // A
            }
        }
        var swap = 1L
        val spec = SystemInteractiveSurfaceSpec(
            surfaceWidth = { srcW },
            surfaceHeight = { srcH },
            swapCount = { swap },
            captureBgra = { bgra },
            defaultAspectRatio = 16f / 9f,
            contentFitMode = { ObjectFit.FILL }
        )

        val buf = CursesScreenBuffer(30, 8)
        buf.clear()
        val rendered = CursesPixelSurfaceRenderer.renderSpec(
            buffer = buf,
            x = 0,
            y = 0,
            w = 30,
            h = 8,
            spec = spec,
            mode = CursesPixelSurfaceMode.SEXTANT,
            onPostSurfaceRender = { targetBuf, bounds ->
                val text = "Crisp Subtitles"
                val padLeft = ((bounds.width - text.length) / 2).coerceAtLeast(0)
                val rowY = bounds.y + bounds.height - 1
                targetBuf.fillRect(bounds.x, rowY, bounds.width, 1, " ", 0xFFFFFF, 0x000000)
                targetBuf.drawText(
                    x = bounds.x + padLeft,
                    y = rowY,
                    text = text,
                    maxWidth = bounds.width - padLeft,
                    fg = 0xFFFFFF,
                    bg = 0x000000,
                    bold = true
                )
            }
        )
        expect(rendered).toBe(true)

        val bottomRowText = buildString {
            for (col in 0 until 30) append(buf.getCell(col, 7).char)
        }
        expect(bottomRowText.contains("Crisp Subtitles")).toBe(true)
        expect(buf.getCell(10, 7).bold).toBe(true)
        expect(buf.getCell(10, 7).fg).toBe(0xFFFFFF)
        expect(buf.getCell(10, 7).bg).toBe(0x000000)
    }

    it("pixelSurfaceInstallerWiresImageNativeImplViaHook") {
        CursesPixelSurfaceInstaller.ensureInstalled(CursesPixelSurfaceMode.HALF_BLOCK)
        expect(CursesSurfaceRenderHooks.renderInteractiveSurface != null).toBe(true)

        val img = ImageBuffer(4, 4, PixelFormat.RGBA_8888)
        for (y in 0 until 4) {
            for (x in 0 until 4) {
                img.setPixel(x, y, com.nexustools.genericui.style.color.RgbaColor(200, 50, 50, 255))
            }
        }
        val imageImpl = CursesImageNativeImpl()
        imageImpl.setImageBuffer(img)
        imageImpl.nativeWidget.cellX = 0
        imageImpl.nativeWidget.cellY = 0
        imageImpl.nativeWidget.cellW = 8
        imageImpl.nativeWidget.cellH = 4

        val buf = CursesScreenBuffer(8, 4)
        buf.clear()
        imageImpl.nativeWidget.paintTree(buf)
        expect(buf.getCell(4, 2).char).toBe("\u2580")
    }

    it("systemSurfaceWidgetHooksAndWidgetHandlePostSurfaceRenderWork", timeoutMs = 10_000L) {
        CursesPixelSurfaceInstaller.ensureInstalled(CursesPixelSurfaceMode.HALF_BLOCK)
        val descriptor = SystemSurfaceWidgetHooks.createInteractiveSurfaceHandle?.invoke("stage")
        expect(descriptor).toBeNotNull()
        val handle = (descriptor!!.handle as? CursesWidgetHandle).also { expect(it).toBeNotNull() }!!
        expect(descriptor.apiName.contains("HALF_BLOCK")).toBe(true)

        val srcW = 4
        val srcH = 4
        val rgba = ByteArray(srcW * srcH * 4) { idx ->
            when (idx % 4) {
                0 -> 220.toByte()
                1 -> 120.toByte()
                2 -> 40.toByte()
                else -> 255.toByte()
            }
        }
        val spec = SystemInteractiveSurfaceSpec(
            surfaceWidth = { srcW },
            surfaceHeight = { srcH },
            swapCount = { 1L },
            captureRgba = { rgba },
            backdropColor = RgbaColor(10, 20, 30, 255),
            paintOpaqueBackdrop = true
        )
        handle.runtimeAttributes["systemInteractiveSurfaceSpec"] = spec
        var postBounds: Rect? = null
        handle.onPostSurfaceRender = { buffer, bounds ->
            postBounds = bounds
            buffer.drawText(bounds.x, bounds.y + bounds.height - 1, "POST-OK", bounds.width, 0xFFFFFF, 0x000000)
        }
        handle.cellX = 2
        handle.cellY = 1
        handle.cellW = 10
        handle.cellH = 4

        val buf = CursesScreenBuffer(14, 6)
        buf.clear()
        handle.paintTree(buf)

        expect(postBounds).toEqual(Rect(2, 1, 10, 4))
        expect(buf.dumpText().contains("POST-OK")).toBe(true)
    }
}
