package com.nexustools.genericui.jvm.style

import com.nexustools.genericui.style.color.RgbaColor
import com.nexustools.genericui.style.css.CssFilter
import com.nexustools.genericui.style.css.CssLength
import com.nexustools.genericui.style.css.CssShadow
import kotlin.math.abs
import com.nexustools.knode.jest.dsl.JestSuite
import com.nexustools.knode.jest.dsl.JestSuiteNode
import com.nexustools.knode.jest.dsl.jestSuite

@JestSuite
val jvmBackdropCapturePlannerSuite: JestSuiteNode = jestSuite("JvmBackdropCapturePlannerTest") {

    it("capturePlanChoosesAdaptiveDownsampleAndHardwareEligibility") {

        val pureHeavyBlur = JvmBackdropCapturePlanner.planCapture(
            filter = CssFilter.blur(CssLength.px(20f)),
            targetWidth = 200,
            targetHeight = 160
        )
        expect(pureHeavyBlur.downsampleScale).toEqual(4)
        expect(pureHeavyBlur.captureWidth).toEqual(50)
        expect(pureHeavyBlur.captureHeight).toEqual(40)
        expect(pureHeavyBlur.blurPaddingPx).toEqual(30)
        expect(pureHeavyBlur.supportsHardwareFastBlurOnly).toBe(true)
        expect(pureHeavyBlur.scaledFilter.blur?.resolvePx()).toEqual(5f)

        val shadowWithBlur = JvmBackdropCapturePlanner.planCapture(
            filter = CssFilter(
                blur = CssLength.px(10f),
                dropShadow = CssShadow.px(offsetX = 12f, offsetY = 4f, blurRadius = 8f, color = RgbaColor(0, 0, 0, 180))
            ),
            targetWidth = 200,
            targetHeight = 120
        )
        expect(shadowWithBlur.downsampleScale).toEqual(1)
        expect(shadowWithBlur.hasDropShadow).toBe(true)
        expect(shadowWithBlur.supportsHardwareFastBlurOnly).toBe(false)
        expect(shadowWithBlur.blurPaddingPx >= 24).toBe(true)

    }


    it("androidColorMatrixScalesTranslationColumnBy255") {

        expect(JvmBackdropCapturePlanner.buildAndroidColorMatrix20(CssFilter.blur(CssLength.px(8f)))).toBeNull()

        val invertMatrix = JvmBackdropCapturePlanner.buildAndroidColorMatrix20(CssFilter.invert(1f))
        expect(invertMatrix).toBeNotNull(); if (invertMatrix == null) throw AssertionError("Expected invertMatrix to be non-null")
        expect(invertMatrix.size).toEqual(20)
        expect(abs(invertMatrix[0] - (-1f)) < 1e-4f).toBe(true)
        expect(abs(invertMatrix[4] - 255f) < 1e-3f).toBe(true)
        expect(abs(invertMatrix[9] - 255f) < 1e-3f).toBe(true)
        expect(abs(invertMatrix[14] - 255f) < 1e-3f).toBe(true)

    }
}
