package com.nexustools.genericui.style

import com.nexustools.genericui.image.ImageBuffer
import com.nexustools.genericui.image.PixelFormat
import com.nexustools.genericui.style.color.RgbaColor
import com.nexustools.genericui.style.css.CssFilter
import com.nexustools.genericui.style.css.CssLength
import com.nexustools.genericui.style.css.CssShadow
import com.nexustools.genericui.style.css.FastBackdropBlurKernel
import kotlin.math.abs
import com.nexustools.knode.jest.dsl.JestSuite
import com.nexustools.knode.jest.dsl.JestSuiteNode
import com.nexustools.knode.jest.dsl.jestSuite

@JestSuite
val cssFilterBackdropBlurSuite: JestSuiteNode = jestSuite("CssFilterBackdropBlurTest") {

    it("testBlurAndBackdropRegionBlursSeamWhilePreservingOutsideCorners") {

        val w = 40
        val h = 40
        val argb = IntArray(w * h) { idx ->
            val x = idx % w
            if (x < w / 2) 0xFFFF0000.toInt() else 0xFF0000FF.toInt()
        }

        val filter = CssFilter.blur(CssLength.px(5f))
        expect(filter.hasActiveEffects).toBe(true)
        val applied = filter.applyBackdropToArgbRegion(
            argbPixels = argb,
            bufferWidth = w,
            bufferHeight = h,
            regionX = 4,
            regionY = 4,
            regionWidth = 32,
            regionHeight = 32,
            cornerRadiusPx = 10f
        )
        expect(applied).toBe(true)

        // Pixel right at the left-of-seam inside the blurred region should gain blue channel and lose pure red
        val seamLeft = argb[20 * w + 19]
        val seamLeftR = (seamLeft ushr 16) and 0xFF
        val seamLeftB = seamLeft and 0xFF
        expect(seamLeftR < 245).toBe(true)
        expect(seamLeftB > 15).toBe(true)

        // Pixel just outside rounded corner arc (top-left of region at (4,4)) must remain pure red
        val outsideCorner = argb[4 * w + 4]
        expect(outsideCorner).toEqual(0xFFFF0000.toInt())

    }


    it("testBackdropBlurOrFilterCombinesLegacyBlurAndCssFilterColorOps") {

        val combined = CssFilter.backdropBlurOrFilter(
            backdropBlurPx = 4f,
            backdropFilter = CssFilter.brightness(1.2f)
        )
        expect(combined).toBeNotNull(); if (combined == null) throw AssertionError("Expected combined to be non-null")
        expect(combined.blur?.resolvePx()).toEqual(4f)
        expect(combined.brightness).toEqual(1.2f)

        expect(CssFilter.backdropBlurOrFilter(4f, CssFilter.NONE)).toBeNull()
        expect(CssFilter.NONE.hasActiveEffects).toBe(false)

        val buf = ImageBuffer(
            width = 12,
            height = 12,
            pixelFormat = PixelFormat.RGBA_8888,
            bytes = ByteArray(12 * 12 * 4) { i ->
                when (i % 4) {
                    0 -> 200.toByte()
                    1 -> 100.toByte()
                    2 -> 50.toByte()
                    else -> 255.toByte()
                }
            }
        )
        val sepiaFilter = CssFilter(blur = CssLength.px(2f), sepia = 1f)
        val result = sepiaFilter.applyBackdropToImageBufferRegion(buf, 0, 0, 12, 12)
        expect(result.width).toEqual(12)
        val g = result.bytes[(6 * 12 + 6) * 4 + 1].toInt() and 0xFF
        expect(g != 100).toBe(true)

    }


    it("testFastBackdropBlurKernelDownsampledRadiiAndRepeatStability") {

        val w = 160
        val h = 100
        for (blurPx in listOf(6f, 16f)) {
            val argb = IntArray(w * h) { idx ->
                val x = idx % w
                if (x < w / 2) 0xFFFF1010.toInt() else 0xFF1010FF.toInt()
            }
            val filter = CssFilter(blur = CssLength.px(blurPx), saturate = 1.15f)
            // Warm up scratch pool + run repeated frames verifying consistent output
            repeat(5) { pass ->
                val work = argb.copyOf()
                expect(FastBackdropBlurKernel.applyBackdropToArgbRegion(
                        filter = filter,
                        argbPixels = work,
                        bufferWidth = w,
                        bufferHeight = h,
                        regionX = 10,
                        regionY = 10,
                        regionWidth = w - 20,
                        regionHeight = h - 20,
                        cornerRadiusPx = 12f
                    )).toBe(true)
                val seamPx = work[50 * w + (w / 2 - 1)]
                val r = (seamPx ushr 16) and 0xFF
                val b = seamPx and 0xFF
                expect(b > 25).toBe(true)
                expect(r < 245).toBe(true)
                // Outside rounded corner arc at (10,10) stays untouched pure red
                expect(work[10 * w + 10]).toEqual(0xFFFF1010.toInt())
            }
        }

    }


    it("testParseNestedDropShadowGradHueRotateAndCombinedTenOpChain") {

        val nestedShadow = CssFilter.parse("drop-shadow(0 2px 4px rgba(0, 0, 0, 0.5))")
        expect(nestedShadow).toBeNotNull(); if (nestedShadow == null) throw AssertionError("Expected nestedShadow to be non-null")
        val ds = (nestedShadow.dropShadow).also { expect(it).toBeNotNull() }!!
        expect(ds.offsetX.resolvePx()).toEqual(0f)
        expect(ds.offsetY.resolvePx()).toEqual(2f)
        expect(ds.blurRadius.resolvePx()).toEqual(4f)
        expect(ds.color.r).toEqual(0)
        expect(ds.color.g).toEqual(0)
        expect(ds.color.b).toEqual(0)
        expect(ds.color.a in 127..128).toBe(true)

        val gradHue = CssFilter.parse("hue-rotate(100grad)")
        expect(gradHue).toBeNotNull(); if (gradHue == null) throw AssertionError("Expected gradHue to be non-null")
        expect(gradHue.hueRotateDeg).toEqual(90f)

        val turnHue = CssFilter.parse("hue-rotate(0.5turn)")
        expect(turnHue).toBeNotNull(); if (turnHue == null) throw AssertionError("Expected turnHue to be non-null")
        expect(turnHue.hueRotateDeg).toEqual(180f)

        val radHue = CssFilter.parse("hue-rotate(3.1415927rad)")
        expect(radHue).toBeNotNull(); if (radHue == null) throw AssertionError("Expected radHue to be non-null")
        expect(abs((radHue.hueRotateDeg ?: 0f) - 180f) < 0.01f).toBe(true)

        val chained = CssFilter.parse(
            "blur(64px) brightness(1.1) contrast(1.2) grayscale(0.2) hue-rotate(100grad) " +
                "invert(0.1) opacity(0.8) saturate(1.5) sepia(0.3) drop-shadow(0 2px 4px rgba(0, 0, 0, 0.5))"
        )
        expect(chained).toBeNotNull(); if (chained == null) throw AssertionError("Expected chained to be non-null")
        expect(chained.blur?.resolvePx()).toEqual(64f)
        expect(chained.brightness).toEqual(1.1f)
        expect(chained.contrast).toEqual(1.2f)
        expect(chained.grayscale).toEqual(0.2f)
        expect(chained.hueRotateDeg).toEqual(90f)
        expect(chained.invert).toEqual(0.1f)
        expect(chained.opacity).toEqual(0.8f)
        expect(chained.saturate).toEqual(1.5f)
        expect(chained.sepia).toEqual(0.3f)
        expect(chained.dropShadow).toBeNotNull()

    }


    it("testBlurAbove48pxAllTenOpsAndOpacityBlendingBehavior") {

        expect(CssFilter.boxBlurRadiiForGaussianSigma(96f).sum() >
                CssFilter.boxBlurRadiiForGaussianSigma(48f).sum()).toBe(true)

        val w = 240
        val h = 160
        val argbSplit = IntArray(w * h) { idx ->
            val x = idx % w
            if (x < w / 2) 0xFFFF0000.toInt() else 0xFF0000FF.toInt()
        }
        val largeBlur = CssFilter.blur(CssLength.px(96f))
        expect(largeBlur.applyBackdropToArgbRegion(
                argbPixels = argbSplit,
                bufferWidth = w,
                bufferHeight = h,
                regionX = 20,
                regionY = 20,
                regionWidth = 200,
                regionHeight = 120
            )).toBe(true)
        val farFromSeam = argbSplit[80 * w + (w / 2 - 40)]
        val farBlue = farFromSeam and 0xFF
        expect(farBlue > 25).toBe(true)

        // Verify opacity(...) blends proportionally over backing pixels in applyBackdropToArgbRegion
        // without creating low-alpha holes, while premul/rgba offscreen outputs keep exact filtered alpha.
        val opacityFilter = CssFilter(brightness = 0.5f, opacity = 0.5f)
        val argbOpaqueWhite = IntArray(16 * 16) { 0xFFFFFFFF.toInt() }
        expect(opacityFilter.applyBackdropToArgbRegion(argbOpaqueWhite, 16, 16, 2, 2, 12, 12)).toBe(true)
        val blendedPx = argbOpaqueWhite[8 * 16 + 8]
        expect((blendedPx ushr 24) and 0xFF).toEqual(255)
        expect(((blendedPx ushr 16) and 0xFF) in 188..194).toBe(true)

        val premulOpaqueWhite = IntArray(16 * 16) { 0xFFFFFFFF.toInt() }
        expect(opacityFilter.applyBackdropToPremulBgraRegion(premulOpaqueWhite, 16, 16, 16, 2, 2, 12, 12)).toBe(true)
        val premulPx = premulOpaqueWhite[8 * 16 + 8]
        expect(((premulPx ushr 24) and 0xFF) in 126..130).toBe(true)
        expect(((premulPx ushr 16) and 0xFF) in 62..66).toBe(true)

        val rgbaOpaqueWhite = ByteArray(16 * 16 * 4) { 0xFF.toByte() }
        val rgbaFiltered = opacityFilter.applyBackdropToRgbaBytes(rgbaOpaqueWhite, 16, 16)
        val rgbaIdx = (8 * 16 + 8) * 4
        expect((rgbaFiltered[rgbaIdx].toInt() and 0xFF) in 126..130).toBe(true)
        expect((rgbaFiltered[rgbaIdx + 3].toInt() and 0xFF) in 126..130).toBe(true)

        // All 10 ops combined
        val allTen = CssFilter(
            blur = CssLength.px(12f),
            brightness = 1.1f,
            contrast = 1.15f,
            grayscale = 0.25f,
            hueRotate = CssLength.deg(90f),
            invert = 0.1f,
            opacity = 0.75f,
            saturate = 1.3f,
            sepia = 0.2f,
            dropShadow = CssShadow.px(2f, 3f, 4f, color = RgbaColor(0, 0, 0, 128))
        )
        val argbTen = IntArray(32 * 32) { 0xFF336699.toInt() }
        expect(allTen.applyBackdropToArgbRegion(argbTen, 32, 32, 4, 4, 24, 24)).toBe(true)
        expect((argbTen[16 * 32 + 16] ushr 24) and 0xFF).toEqual(255)

        val premulTen = IntArray(32 * 32) { 0xFF336699.toInt() }
        expect(allTen.applyBackdropToPremulBgraRegion(premulTen, 32, 32, 32, 4, 4, 24, 24)).toBe(true)
        expect(((premulTen[16 * 32 + 16] ushr 24) and 0xFF) in 180..220).toBe(true)

        val rgbaTenInput = ByteArray(32 * 32 * 4) { idx ->
            when (idx % 4) {
                0 -> 0x33
                1 -> 0x66
                2 -> 0x99.toByte()
                else -> 0xFF.toByte()
            }
        }
        val rgbaTenOut = allTen.applyBackdropToRgbaBytes(rgbaTenInput, 32, 32)
        expect((rgbaTenOut[(16 * 32 + 16) * 4 + 3].toInt() and 0xFF) in 180..220).toBe(true)

    }
}
