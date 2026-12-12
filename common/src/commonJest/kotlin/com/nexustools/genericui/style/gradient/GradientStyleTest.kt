package com.nexustools.genericui.style.gradient.Gradient

import com.nexustools.genericui.component.action.Button
import com.nexustools.genericui.component.layout.Container
import com.nexustools.genericui.style.color.RgbaColor
import com.nexustools.genericui.style.css.CssBackgroundImage
import com.nexustools.genericui.style.css.CssStyleSheet
import com.nexustools.knode.jest.dsl.JestSuite
import com.nexustools.knode.jest.dsl.JestSuiteNode
import com.nexustools.knode.jest.dsl.jestSuite

@JestSuite
val gradientStyleSuite: JestSuiteNode = jestSuite("GradientStyleTest") {

    it("testLinearGradientAndRadialGradientExtendGradient") {

        val linear: Gradient = LinearGradient(
            90f,
            RgbaColor(255, 0, 0, 1.0),
            RgbaColor(0, 0, 255, 1.0)
        )
        val radial: Gradient = RadialGradient(
            RadialGradientShape.CIRCLE,
            RgbaColor(0, 255, 0, 1.0),
            RgbaColor(0, 0, 0, 1.0)
        )

        expect(linear is LinearGradient).toBe(true)
        expect(radial is RadialGradient).toBe(true)// Linear 90deg = left (u=0 -> red) to right (u=1 -> blue)
        val leftSample = linear.sampleAt(0f, 0.5f)
        val midSample = linear.sampleAt(0.5f, 0.5f)
        val rightSample = linear.sampleAt(1f, 0.5f)
        expect(leftSample.r).toEqual(255)
        expect(leftSample.b).toEqual(0)
        expect(midSample.r in 120..135).toBe(true)
        expect(midSample.b in 120..135).toBe(true)
        expect(rightSample.r).toEqual(0)
        expect(rightSample.b).toEqual(255)

        // Radial center (u=0.5, v=0.5 -> green) to edge (u=1.0, v=0.5 -> black)
        val centerSample = radial.sampleAt(0.5f, 0.5f)
        val edgeSample = radial.sampleAt(1.0f, 0.5f)
        expect(centerSample.g).toEqual(255)
        expect(edgeSample.g).toEqual(0)

    }


    it("testComponentBackgroundGradientWithinStylesAndHoverStates") {

        val defaultGrad = LinearGradient(
            135f,
            GradientStop(RgbaColor(37, 99, 235, 1.0), 0f),
            GradientStop(RgbaColor(29, 78, 216, 1.0), 1f)
        )
        val hoverGrad = RadialGradient(
            RadialGradientShape.CIRCLE,
            RgbaColor(59, 130, 246, 1.0),
            RgbaColor(30, 64, 175, 1.0)
        )

        val btn = Button("Launch")
        btn.addClass("launch-btn")
        btn.style.backgroundImage = CssBackgroundImage.fromGradient(defaultGrad)
        val hoverSheet = CssStyleSheet.parse(
            """
            .launch-btn:hover {
                background-image: radial-gradient(circle at 50% 50%, rgba(59, 130, 246, 1), rgba(30, 64, 175, 1));
            }
            """.trimIndent()
        )
        hoverSheet.applyToTree(btn)

        expect(btn.style.backgroundImage?.gradient).toEqual(defaultGrad)
        expect(btn.resolveEffectiveStyle().backgroundImage?.gradient).toEqual(defaultGrad)

        btn.isHovered = true
        expect(btn.resolveEffectiveStyle().backgroundImage?.gradient is RadialGradient).toBe(true)
        btn.isHovered = false
        expect(btn.resolveEffectiveStyle().backgroundImage?.gradient).toEqual(defaultGrad)

        val panel = Container()
        panel.style.backgroundImage = CssBackgroundImage.fromGradient(
            RadialGradient(
                RadialGradientShape.ELLIPSE,
                RgbaColor(20, 20, 30, 1.0),
                RgbaColor(10, 10, 15, 1.0)
            )
        )
        expect(panel.style.backgroundImage?.gradient is RadialGradient).toBe(true)
    }


    it("testCssGradientParsingIntoComputedStyle") {

        val css = """
            .hero-card {
                background: linear-gradient(90deg, rgba(255, 0, 0, 1) 0%, rgba(0, 0, 255, 1) 100%);
            }
            .hero-card:hover {
                background-image: radial-gradient(circle at 50% 50%, rgba(0, 255, 0, 1), rgba(0, 0, 0, 1));
            }
        """.trimIndent()

        val sheet = CssStyleSheet.parse(css)
        val computed = sheet.resolveStyleForClasses(setOf("hero-card"))
        val baseGrad = computed.backgroundImage?.gradient
        expect(baseGrad).toBeNotNull(); if (baseGrad == null) throw AssertionError("Expected baseGrad to be non-null")
        expect(baseGrad is LinearGradient).toBe(true)
        val linearGrad = baseGrad as LinearGradient
        expect(linearGrad.angleDegrees).toEqual(90f)
        expect(linearGrad.stops.size).toEqual(2)

        val hoverResolved = computed.resolveForState(hovered = true)
        val hoverGrad = hoverResolved.backgroundImage?.gradient
        expect(hoverGrad).toBeNotNull(); if (hoverGrad == null) throw AssertionError("Expected hoverGrad to be non-null")
        expect(hoverGrad is RadialGradient).toBe(true)
        val radialGrad = hoverGrad as RadialGradient
        expect(radialGrad.shape).toEqual(RadialGradientShape.CIRCLE)

    }
}
