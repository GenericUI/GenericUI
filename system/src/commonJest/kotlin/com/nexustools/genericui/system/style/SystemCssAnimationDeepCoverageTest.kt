package com.nexustools.genericui.system.style

import com.nexustools.genericui.animation.Animator
import com.nexustools.genericui.component.layout.styled.StyledContainer
import com.nexustools.genericui.component.surface.styled.StyledComponent
import com.nexustools.genericui.enums.css.CalcFunctionKind
import com.nexustools.genericui.enums.css.CalcOperator
import com.nexustools.genericui.enums.css.CssAnimationDirection
import com.nexustools.genericui.enums.css.CssAnimationFillMode
import com.nexustools.genericui.enums.css.CssUnit
import com.nexustools.genericui.nativeimpl.system.DefaultAnimationNativeImpl
import com.nexustools.genericui.style.color.RgbaColor
import com.nexustools.genericui.style.css.CalcExpression
import com.nexustools.genericui.style.css.ComputedStyle
import com.nexustools.genericui.style.css.CssAnimationSpec
import com.nexustools.genericui.style.css.CssIterationCount
import com.nexustools.genericui.style.css.CssLength
import com.nexustools.genericui.style.css.CssProperty
import com.nexustools.genericui.style.css.CssStyleSheet
import com.nexustools.genericui.style.css.CssTransform
import com.nexustools.genericui.style.css.CssTransformOp
import com.nexustools.genericui.style.css.CssTransitionProperty
import com.nexustools.genericui.style.transition.CssTimingFunction
import com.nexustools.genericui.style.transition.CssTransitionSpec
import com.nexustools.knode.jest.dsl.JestSuite
import com.nexustools.knode.jest.dsl.JestSuiteNode
import com.nexustools.knode.jest.dsl.jestSuite
import kotlin.math.abs

private class DeepTestAnimationScheduler : DefaultAnimationNativeImpl()

@JestSuite
val systemCssAnimationDeepCoverageSuite: JestSuiteNode = jestSuite("SystemCssAnimationDeepCoverageTest") {
    lateinit var scheduler: DeepTestAnimationScheduler

    beforeEach {
        SystemCssAnimationController.clear()
        BlinkStyleEngine.clear()
        scheduler = DeepTestAnimationScheduler()
        Animator.customScheduler = scheduler
        BlinkStyleEngine.ensureInstalled()
        SystemCssAnimationController.ensureInstalled()
    }

    afterEach {
        SystemCssAnimationController.clear()
        BlinkStyleEngine.clear()
        Animator.cancelAllAnimations()
        Animator.customScheduler = null
        scheduler.dispose()
    }

    it("drivesLayoutAndOpacityCssTransitionsAcrossAllSupportedProperties") {
        val comp = StyledComponent("trans-box")
        val prev = ComputedStyle(
            opacity = 0.2f,
            width = CssLength.px(100),
            height = CssLength.px(40),
            minWidth = CssLength.px(50),
            minHeight = CssLength.px(20),
            maxWidth = CssLength.px(300),
            maxHeight = CssLength.px(200),
            left = CssLength.px(10),
            top = CssLength.px(12),
            right = CssLength.px(14),
            bottom = CssLength.px(16),
            marginLeft = CssLength.px(2),
            marginRight = CssLength.px(4),
            marginTop = CssLength.px(6),
            marginBottom = CssLength.px(8)
        )
        val next = ComputedStyle(
            opacity = 1.0f,
            width = CssLength.px(200),
            height = CssLength.px(80),
            minWidth = CssLength.px(100),
            minHeight = CssLength.px(40),
            maxWidth = CssLength.px(400),
            maxHeight = CssLength.px(300),
            left = CssLength.px(30),
            top = CssLength.px(32),
            right = CssLength.px(34),
            bottom = CssLength.px(36),
            marginLeft = CssLength.px(12),
            marginRight = CssLength.px(14),
            marginTop = CssLength.px(16),
            marginBottom = CssLength.px(18),
            transitions = listOf(
                CssTransitionSpec(CssTransitionProperty.All, CssLength.ms(200f), CssTimingFunction.LINEAR)
            )
        )
        comp.applyComputedStyle(prev)
        comp.applyComputedStyle(next)
        // Re-applying identical snapshot triggers sameTransitionBase guard
        expect(SystemCssAnimationController.onComputedStyleApplied(comp, prev, next, null)).toBeNull()

        Animator.advanceTimeBy(100.0)
        val mid = comp.computedStyle!!
        expect(abs((mid.width?.value ?: 0f) - 150f) < 2f).toBe(true)
        expect(abs((mid.height?.value ?: 0f) - 60f) < 2f).toBe(true)
        expect(abs((mid.minWidth?.value ?: 0f) - 75f) < 2f).toBe(true)
        expect(abs((mid.maxWidth?.value ?: 0f) - 350f) < 2f).toBe(true)
        expect(abs((mid.left?.value ?: 0f) - 20f) < 2f).toBe(true)
        expect(abs((mid.right?.value ?: 0f) - 24f) < 2f).toBe(true)
        expect(abs((mid.bottom?.value ?: 0f) - 26f) < 2f).toBe(true)
        expect(abs((mid.marginLeft?.value ?: 0f) - 7f) < 2f).toBe(true)
        expect(abs(mid.opacity - 0.6f) < 0.05f).toBe(true)

        Animator.flushAll()
        expect(SystemCssAnimationController.activeTrackCount()).toEqual(0)
        comp.dispose()
    }

    it("interpolatesColorsCalcExpressionsTransformsAndAllKeyframeDirectionsAndLookupPaths") {
        val calcLen = CssLength(
            value = 0f,
            unit = CssUnit.PX,
            calc = CalcExpression.BinaryOp(
                CalcOperator.ADD,
                CalcExpression.Literal(CssLength.px(10)),
                CalcExpression.Func(
                    CalcFunctionKind.CLAMP,
                    listOf(
                        CalcExpression.Literal(CssLength.px(5)),
                        CalcExpression.Literal(CssLength.px(20)),
                        CalcExpression.Literal(CssLength.px(40))
                    )
                )
            )
        )
        val minFuncLen = CssLength(
            value = 0f,
            unit = CssUnit.PX,
            calc = CalcExpression.Func(
                CalcFunctionKind.MIN,
                listOf(CalcExpression.Literal(CssLength.px(10)), CalcExpression.Literal(CssLength.px(30)))
            )
        )
        val maxFuncLen = CssLength(
            value = 0f,
            unit = CssUnit.PX,
            calc = CalcExpression.Func(
                CalcFunctionKind.MAX,
                listOf(CalcExpression.Literal(CssLength.px(10)), CalcExpression.Literal(CssLength.px(30)))
            )
        )
        val fullTransform = CssTransform(
            listOf(
                CssTransformOp.Translate(CssLength.px(10), CssLength.px(20)),
                CssTransformOp.Scale(1.2f, 0.8f),
                CssTransformOp.Rotate(CssLength.deg(45f)),
                CssTransformOp.Skew(CssLength.deg(5f), CssLength.deg(10f)),
                CssTransformOp.Matrix(1f, 0f, 0f, 1f, 2f, 4f)
            )
        )

        val childSheet = CssStyleSheet.parse(
            """
            @keyframes colorAndSize {
                from {
                    color: #000000;
                    border-color: #112233;
                    width: 10px;
                    height: 10rem;
                    min-width: 10px;
                    min-height: 10px;
                    max-width: 100px;
                    max-height: 100px;
                    left: 0px;
                    top: 0px;
                    right: 0px;
                    bottom: 0px;
                    margin-left: 0px;
                    margin-right: 0px;
                    margin-top: 0px;
                    margin-bottom: 0px;
                }
                to {
                    color: #ffffff;
                    border-color: #445566;
                    width: 2rem;
                    height: 50px;
                    min-width: 20px;
                    min-height: 20px;
                    max-width: 200px;
                    max-height: 200px;
                    left: 20px;
                    top: 20px;
                    right: 20px;
                    bottom: 20px;
                    margin-left: 10px;
                    margin-right: 10px;
                    margin-top: 10px;
                    margin-bottom: 10px;
                }
            }
            """.trimIndent()
        )
        val composedSheet = CssStyleSheet.combineCascade(listOf(CssStyleSheet.empty(), childSheet))

        val comp = StyledComponent("anim-all")
        val baseStyle = ComputedStyle(
            width = calcLen,
            minWidth = minFuncLen,
            maxWidth = maxFuncLen,
            right = CssLength.AUTO,
            bottom = CssLength.NONE,
            marginLeft = CssLength.NORMAL,
            marginRight = CssLength.MIN_CONTENT,
            marginTop = CssLength.MAX_CONTENT,
            marginBottom = CssLength.FIT_CONTENT,
            left = CssLength(2f, CssUnit.NUMBER),
            textColor = RgbaColor(10, 20, 30, 255),
            borderColor = RgbaColor(40, 50, 60, 255),
            transform = fullTransform,
            animations = listOf(
                CssAnimationSpec(
                    name = "colorAndSize",
                    duration = CssLength.ms(100f),
                    timingFunction = CssTimingFunction.LINEAR,
                    iterationCount = CssIterationCount.Finite(1.5f),
                    direction = CssAnimationDirection.REVERSE,
                    fillMode = CssAnimationFillMode.FORWARDS
                )
            )
        )
        val initial = SystemCssAnimationController.onComputedStyleApplied(comp, null, baseStyle, composedSheet)
        expect(initial).toBeNotNull()
        Animator.advanceTimeBy(50.0)
        expect(comp.computedStyle?.textColor).toBeNotNull()
        Animator.flushAll()

        // Infinite VBlank with delay, alternate-reverse, and disposal cleanup
        val infBlink = object : BlinkStyleSheet() {
            override val name: String = "InfAnimBlink"
            override val cssResourcePath: String = "inf.css"
            override val keyframes: Map<String, Map<String, Map<String, String>>> = mapOf(
                "infPulse" to mapOf(
                    "0%" to mapOf("opacity" to "0.2"),
                    "100%" to mapOf("opacity" to "0.8")
                )
            )
            override val ruleSet: BlinkRuleBucketMap = BlinkRuleBucketMap.EMPTY
        }
        BlinkStyleEngine.registerStyleSheet(infBlink)

        val infComp = StyledComponent("inf-comp")
        val infStyle = ComputedStyle(
            opacity = 0.5f,
            animations = listOf(
                CssAnimationSpec(
                    name = "infPulse",
                    duration = CssLength.ms(100f),
                    delay = CssLength.ms(30f),
                    timingFunction = CssTimingFunction.LINEAR,
                    iterationCount = CssIterationCount.Infinite,
                    direction = CssAnimationDirection.ALTERNATE_REVERSE,
                    fillMode = CssAnimationFillMode.NONE
                )
            )
        )
        // Before delay finishes, evaluateTrackEasedT returns null
        expect(SystemCssAnimationController.onComputedStyleApplied(infComp, null, infStyle, null)).toBeNull()
        // Step through 30ms delay + 50ms active
        Animator.stepFrame(20.0)
        Animator.stepFrame(60.0)
        expect((infComp.computedStyle?.opacity ?: 0f) in 0.2f..0.8f).toBe(true)

        // Disposing component stops active VBlank watcher cleanly
        infComp.dispose()
        Animator.stepFrame(16.0)
        expect(SystemCssAnimationController.activeTrackCount()).toEqual(0)
        comp.dispose()
    }
}
