package com.nexustools.genericui.jvm

import com.nexustools.genericui.enums.bootstrap.BootstrapType
import com.nexustools.genericui.enums.bootstrap.BorderRadiusStyle
import com.nexustools.genericui.jvm.style.JvmBackdropCapturePlanner
import com.nexustools.genericui.style.color.BootstrapColorPalette
import com.nexustools.genericui.style.color.RgbaColor
import com.nexustools.genericui.style.css.CssFilter
import com.nexustools.genericui.style.css.CssLength
import com.nexustools.genericui.style.css.CssShadow
import com.nexustools.knode.jest.dsl.JestSuite
import com.nexustools.knode.jest.dsl.JestSuiteNode
import com.nexustools.knode.jest.dsl.jestSuite
import kotlin.math.abs

@JestSuite
val jvmControlTintAndBackdropEdgeSuite: JestSuiteNode = jestSuite("JvmControlTintAndBackdropEdgeTest") {

    it("synthesizes dark rounded fallback button surface and clips opaque pixels to rounded SDF") {
        val w = 36
        val h = 24
        val darkPixels = IntArray(w * h)
        JvmControlTintPixelUtil.synthesizeFallbackNativeButtonSurface(
            pixels = darkPixels,
            width = w,
            height = h,
            isDark = true,
            borderRadiusStyle = BorderRadiusStyle.LARGE,
            density = 1.5f,
            roundedClip = true
        )
        // Outer corner clipped completely transparent
        expect((darkPixels[0] ushr 24) and 0xFF).toEqual(0)
        // Top gradient brighter than bottom gradient
        val topCenterLum = (darkPixels[4 * w + 18] ushr 16) and 0xFF
        val bottomCenterLum = (darkPixels[(h - 5) * w + 18] ushr 16) and 0xFF
        expect(topCenterLum >= bottomCenterLum).toBe(true)

        // Direct clipPixelsToRoundedRect: BorderRadiusStyle.NONE leaves opaque pixels untouched
        val square = IntArray(w * h) { 0xFF112233.toInt() }
        JvmControlTintPixelUtil.clipPixelsToRoundedRect(square, w, h, BorderRadiusStyle.NONE, density = 1f)
        expect((square[0] ushr 24) and 0xFF).toEqual(255)

        // Direct clipPixelsToRoundedRect: BorderRadiusStyle.PILL clips corners cleanly
        JvmControlTintPixelUtil.clipPixelsToRoundedRect(square, w, h, BorderRadiusStyle.PILL, density = 1f)
        expect((square[0] ushr 24) and 0xFF).toEqual(0)
        expect((square[12 * w + 18] ushr 24) and 0xFF).toEqual(255)
    }

    it("handles transparent tint, empty-silhouette fallback, filled rounded SDF, and pressed/semi-transparent outline preservation") {
        val w = 32
        val h = 24

        // Zero-alpha tint skips coloring, still clips rounded SDF if requested
        val zeroTintPixels = IntArray(w * h) { 0xFFAABBCC.toInt() }
        JvmControlTintPixelUtil.tintNativeControlPixels(
            pixels = zeroTintPixels,
            width = w,
            height = h,
            tint = RgbaColor(200, 10, 10, 0),
            borderRadiusStyle = BorderRadiusStyle.LARGE,
            clipToRoundedShape = true
        )
        expect((zeroTintPixels[0] ushr 24) and 0xFF).toEqual(0)
        expect(zeroTintPixels[12 * w + 16]).toEqual(0xFFAABBCC.toInt())

        // Invisible pixels + !clipToRoundedShape returns immediately without modifying buffer
        val transparentNoClip = IntArray(w * h) { 0x00000000 }
        JvmControlTintPixelUtil.tintNativeControlPixels(
            pixels = transparentNoClip,
            width = w,
            height = h,
            tint = RgbaColor(0, 120, 255, 255),
            clipToRoundedShape = false
        )
        expect(transparentNoClip[12 * w + 16]).toEqual(0)

        // Invisible pixels + clipToRoundedShape = true synthesizes fallback luminance (dark & light) and paints SDF
        val transparentWithClipDark = IntArray(w * h) { 0x00000000 }
        JvmControlTintPixelUtil.tintNativeControlPixels(
            pixels = transparentWithClipDark,
            width = w,
            height = h,
            tint = RgbaColor(20, 130, 240, 255),
            darkMode = true,
            borderRadiusStyle = BorderRadiusStyle.MEDIUM,
            clipToRoundedShape = true
        )
        val centerAlphaDark = (transparentWithClipDark[12 * w + 16] ushr 24) and 0xFF
        expect(centerAlphaDark > 200).toBe(true)

        // Semi-transparent outline silhouette without rounded clip applies subtle low-alpha interior tint wash and blends opaque border
        val semiOutline = IntArray(w * h)
        JvmControlTintPixelUtil.synthesizeFallbackNativeButtonSurface(semiOutline, w, h, isDark = false, roundedClip = false)
        JvmControlTintPixelUtil.tintNativeControlPixels(
            pixels = semiOutline,
            width = w,
            height = h,
            tint = RgbaColor(220, 40, 40, 0.5f),
            outline = true,
            hovered = false,
            pressed = false,
            clipToRoundedShape = false
        )
        val interiorPx = semiOutline[12 * w + 16]
        val interiorAlpha = (interiorPx ushr 24) and 0xFF
        val interiorR = (interiorPx ushr 16) and 0xFF
        val interiorB = interiorPx and 0xFF
        expect(interiorAlpha in 1..26).toBe(true)
        expect(interiorR > interiorB).toBe(true)
        val topBorderR = (semiOutline[0 * w + 16] ushr 16) and 0xFF
        val topBorderB = semiOutline[0 * w + 16] and 0xFF
        expect(topBorderR > topBorderB).toBe(true)

        // Pressed non-outline native silhouette tints interior smoothly
        val pressedFilled = IntArray(w * h)
        JvmControlTintPixelUtil.synthesizeFallbackNativeButtonSurface(pressedFilled, w, h, isDark = false, roundedClip = false)
        JvmControlTintPixelUtil.tintNativeControlPixels(
            pixels = pressedFilled,
            width = w,
            height = h,
            tint = RgbaColor(20, 180, 70, 255),
            outline = false,
            pressed = true,
            clipToRoundedShape = false
        )
        val centerG = (pressedFilled[12 * w + 16] ushr 8) and 0xFF
        val centerR = (pressedFilled[12 * w + 16] ushr 16) and 0xFF
        expect(centerG > centerR + 50).toBe(true)
    }

    it("resolves contrasting foreground colors for NONE, LINK, outline hovered/pressed, and filled dark/light variants") {
        val noneDark = JvmControlTintPixelUtil.resolveContrastingForeground(BootstrapType.NONE, darkMode = true)
        val noneLight = JvmControlTintPixelUtil.resolveContrastingForeground(BootstrapType.NONE, darkMode = false)
        expect(noneDark.r > 180).toBe(true)
        expect(noneLight.r < 90).toBe(true)

        val linkFg = JvmControlTintPixelUtil.resolveContrastingForeground(BootstrapType.LINK, darkMode = false)
        expect(linkFg).toEqual(BootstrapColorPalette.resolveColor(BootstrapType.PRIMARY, darkMode = false))

        val filledDanger = JvmControlTintPixelUtil.resolveContrastingForeground(BootstrapType.DANGER, darkMode = false, outline = false)
        expect(filledDanger).toEqual(BootstrapColorPalette.resolveForegroundOn(BootstrapType.DANGER, darkMode = false))

        val pressedOutlineDanger = JvmControlTintPixelUtil.resolveContrastingForeground(
            type = BootstrapType.DANGER,
            darkMode = false,
            outline = true,
            pressed = true
        )
        expect(pressedOutlineDanger).toEqual(BootstrapColorPalette.resolveForegroundOn(BootstrapType.DANGER, darkMode = false))
    }

    it("plans 1x/2x/4x backdrop captures, handles undersized targets, scales drop shadows, and builds normalized 4x5 color matrices") {
        // Medium blur 8px on >=48x48 picks 2x downsample
        val plan2x = JvmBackdropCapturePlanner.planCapture(
            filter = CssFilter.blur(CssLength.px(8f)),
            targetWidth = 100,
            targetHeight = 80
        )
        expect(plan2x.downsampleScale).toEqual(2)
        expect(plan2x.captureWidth).toEqual(50)
        expect(plan2x.captureHeight).toEqual(40)
        expect(plan2x.supportsHardwareFastBlurOnly).toBe(true)

        // Heavy blur >=16px WITH dropShadow on >=128x128 caps downsampleScale at 2x (instead of 4x) and scales dropShadow lengths
        val filterWithShadow = CssFilter(
            blur = CssLength.px(16f),
            dropShadow = CssShadow.px(offsetX = 4f, offsetY = 6f, blurRadius = 8f, spreadRadius = 2f, color = RgbaColor(0, 0, 0, 180))
        )
        val shadowPlan = JvmBackdropCapturePlanner.planCapture(filterWithShadow, targetWidth = 160, targetHeight = 160)
        expect(shadowPlan.downsampleScale).toEqual(2)
        expect(shadowPlan.hasDropShadow).toBe(true)
        expect(shadowPlan.supportsHardwareFastBlurOnly).toBe(false)
        expect(shadowPlan.scaledFilter.blur?.resolvePx()).toEqual(8f)
        expect(shadowPlan.scaledFilter.dropShadow?.offsetX?.resolvePx()).toEqual(2f)
        expect(shadowPlan.scaledFilter.dropShadow?.offsetY?.resolvePx()).toEqual(3f)

        // Tiny target < 8px disables supportsHardwareFastBlurOnly and stays 1x
        val tinyPlan = JvmBackdropCapturePlanner.planCapture(CssFilter.blur(CssLength.px(12f)), targetWidth = 6, targetHeight = 6)
        expect(tinyPlan.downsampleScale).toEqual(1)
        expect(tinyPlan.supportsHardwareFastBlurOnly).toBe(false)

        // Normalized [0..1] color matrix vs Android [0..255] color matrix
        expect(JvmBackdropCapturePlanner.buildNormalizedColorMatrix20(CssFilter.blur(CssLength.px(6f)))).toBeNull()
        val invertFilter = CssFilter(invert = 1f)
        val norm = JvmBackdropCapturePlanner.buildNormalizedColorMatrix20(invertFilter)
        val android = JvmBackdropCapturePlanner.buildAndroidColorMatrix20(invertFilter)
        expect(norm).toBeNotNull()
        expect(android).toBeNotNull()
        expect(abs(norm!![4] - 1f) < 0.01f).toBe(true)
        expect(abs(android!![4] - 255f) < 0.5f).toBe(true)
    }
}
