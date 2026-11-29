package com.nexustools.genericui.jvm

import com.nexustools.genericui.enums.bootstrap.BorderRadiusStyle
import com.nexustools.genericui.enums.bootstrap.BootstrapType
import com.nexustools.genericui.style.color.RgbaColor
import com.nexustools.genericui.style.theme.ThemeColorSet
import com.nexustools.genericui.style.theme.ThemeConfig
import com.nexustools.knode.jest.dsl.JestSuite
import com.nexustools.knode.jest.dsl.JestSuiteNode
import com.nexustools.knode.jest.dsl.jestSuite

@JestSuite
val jvmControlTintPixelUtilSuite: JestSuiteNode = jestSuite("JvmControlTintPixelUtilTest") {

    it("synthesizesAndTintsFilledButtonPixelsPreservingBevel") {

        val width = 80
        val height = 32
        val pixels = IntArray(width * height)
        JvmControlTintPixelUtil.synthesizeFallbackNativeButtonSurface(
            pixels = pixels,
            width = width,
            height = height,
            isDark = false,
            borderRadiusStyle = null
        )

        val primary = RgbaColor(210, 45, 95, 255)
        JvmControlTintPixelUtil.tintNativeControlPixels(
            pixels = pixels,
            width = width,
            height = height,
            tint = primary,
            outline = false,
            hovered = false,
            pressed = false,
            disabled = false,
            isLink = false,
            darkMode = false,
            clipToRoundedShape = false
        )

        val centerArgb = pixels[16 * width + 40]
        val r = (centerArgb ushr 16) and 0xFF
        val g = (centerArgb ushr 8) and 0xFF
        val b = centerArgb and 0xFF
        expect(r > 160 && g < 70 && b in 60..130).toBe(true)

        val borderArgb = pixels[0]
        val borderR = (borderArgb ushr 16) and 0xFF
        expect(borderR < r).toBe(true)

    }


    it("pillOutlineTintKeepsCornersTransparentAndInteriorLowAlpha") {

        val width = 80
        val height = 32
        val pixels = IntArray(width * height)
        JvmControlTintPixelUtil.synthesizeFallbackNativeButtonSurface(
            pixels = pixels,
            width = width,
            height = height,
            isDark = false,
            borderRadiusStyle = BorderRadiusStyle.PILL,
            density = 1f,
            roundedClip = true
        )

        val primary = RgbaColor(200, 40, 90, 255)
        JvmControlTintPixelUtil.tintNativeControlPixels(
            pixels = pixels,
            width = width,
            height = height,
            tint = primary,
            outline = true,
            hovered = false,
            pressed = false,
            disabled = false,
            isLink = false,
            darkMode = false,
            borderRadiusStyle = BorderRadiusStyle.PILL,
            density = 1f,
            clipToRoundedShape = true
        )

        val cornerAlpha = (pixels[0] ushr 24) and 0xFF
        expect(cornerAlpha).toEqual(0)

        val topEdgeArgb = pixels[40]
        val topAlpha = (topEdgeArgb ushr 24) and 0xFF
        val topR = (topEdgeArgb ushr 16) and 0xFF
        val topB = topEdgeArgb and 0xFF
        expect(topAlpha >= 220).toBe(true)
        expect(topR > 130 && topB > 35).toBe(true)

        val centerAlpha = (pixels[16 * width + 40] ushr 24) and 0xFF
        expect(centerAlpha in 1..30).toBe(true)

    }


    it("linkModeClearsPixelsAndStateAdjustmentModulatesColor") {

        val pixels = IntArray(16) { 0xFFFFFFFF.toInt() }
        JvmControlTintPixelUtil.tintNativeControlPixels(
            pixels = pixels,
            width = 4,
            height = 4,
            tint = RgbaColor.PRIMARY_BLUE,
            isLink = true
        )
        expect(pixels.all { it == 0 }).toBe(true)

        val base = RgbaColor(100, 120, 140, 255)
        val hovered = JvmControlTintPixelUtil.adjustTintForState(base, hovered = true)
        val pressed = JvmControlTintPixelUtil.adjustTintForState(base, pressed = true)
        val disabled = JvmControlTintPixelUtil.adjustTintForState(base, disabled = true)
        expect(hovered.r > base.r && hovered.g > base.g).toBe(true)
        expect(pressed.r < base.r && pressed.g < base.g).toBe(true)
        expect(disabled.a < base.a).toBe(true)

        val customPrimary = RgbaColor(10, 20, 200, 255)
        val cfg = ThemeConfig(lightColors = ThemeColorSet(primary = customPrimary))
        expect(JvmControlTintPixelUtil.resolveContrastingForeground(
                type = BootstrapType.PRIMARY,
                darkMode = false,
                outline = true,
                hovered = false,
                pressed = false,
                themeConfig = cfg
            )).toEqual(customPrimary)
        expect(JvmControlTintPixelUtil.resolveContrastingForeground(
                type = BootstrapType.PRIMARY,
                darkMode = false,
                outline = true,
                hovered = true,
                pressed = false,
                themeConfig = cfg
            )).toEqual(RgbaColor(255, 255, 255))

    }
}
