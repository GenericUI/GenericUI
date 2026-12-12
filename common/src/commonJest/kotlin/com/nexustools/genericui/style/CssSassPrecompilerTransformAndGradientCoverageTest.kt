package com.nexustools.genericui.style

import com.nexustools.genericui.enums.css.CalcFunctionKind
import com.nexustools.genericui.enums.css.CalcOperator
import com.nexustools.genericui.style.color.RgbaColor
import com.nexustools.genericui.style.css.CalcExpression
import com.nexustools.genericui.style.css.CssLength
import com.nexustools.genericui.style.css.CssMathEvaluator
import com.nexustools.genericui.style.css.CssResolveContext
import com.nexustools.genericui.style.css.CssTransform
import com.nexustools.genericui.style.css.CssTransformOp
import com.nexustools.genericui.style.gradient.Gradient.Gradient
import com.nexustools.genericui.style.gradient.Gradient.GradientStop
import com.nexustools.genericui.style.gradient.Gradient.LinearGradient
import com.nexustools.genericui.style.gradient.Gradient.RadialGradient
import com.nexustools.genericui.style.gradient.Gradient.RadialGradientShape
import com.nexustools.genericui.style.sass.SassKotlinPrecompiler
import com.nexustools.knode.jest.dsl.JestSuite
import com.nexustools.knode.jest.dsl.JestSuiteNode
import com.nexustools.knode.jest.dsl.jestSuite

@JestSuite
val cssSassPrecompilerTransformAndGradientCoverageSuite: JestSuiteNode = jestSuite("CssSassPrecompilerTransformAndGradientCoverageTest") {

    it("coversSassKotlinPrecompilerAndCssDeclarationApplyUtilExhaustively") {
        val megaScss = """
            .mega:not(.disabled)#main-card {
                --accent-var: #ff5500;
                color: var(--accent-var);
                background: url('icons/bg.png');
                background-image: linear-gradient(45deg, #112233 0%, #445566 100%);
                background-size: cover;
                background-position: center center;
                background-repeat: no-repeat;
                background-attachment: fixed;
                background-clip: padding-box;
                background-origin: border-box;
                accent-color: #00cc88;
                visibility: visible;
                position: relative;
                top: 4px;
                right: 6px;
                bottom: 8px;
                left: 10px;
                margin: 2px 4px 6px 8px;
                margin-top: 1px;
                margin-right: 2px;
                margin-bottom: 3px;
                margin-left: 4px;
                margin-inline: 5px;
                margin-block: 6px;
                padding: 4px 8px;
                padding-top: 2px;
                padding-right: 3px;
                padding-bottom: 4px;
                padding-left: 5px;
                padding-inline: 6px;
                padding-block: 7px;
                float: left;
                clear: both;
                border-top-width: 1px;
                border-right-width: 2px;
                border-bottom-width: 3px;
                border-left-width: 4px;
                border-top-style: solid;
                border-right-style: dashed;
                border-bottom-style: dotted;
                border-left-style: double;
                border-top-color: #ff0000;
                border-right-color: #00ff00;
                border-bottom-color: #0000ff;
                border-left-color: #ffff00;
                border-collapse: collapse;
                border-spacing: 4px;
                border-top: 2px solid #123456;
                border-right: none;
                border-bottom: 0;
                border-left: none;
                border-top-left-radius: 4px;
                border-top-right-radius: 6px;
                border-bottom-right-radius: 8px;
                border-bottom-left-radius: 10px;
                outline: 2px solid #abcdef;
                outline-offset: 3px;
                focus-ring-width: 3px;
                focus-ring-color: #336699;
                text-shadow: 1px 2px 3px rgba(0,0,0,0.5);
                text-decoration: underline;
                white-space: nowrap;
                word-break: break-word;
                vertical-align: middle;
                align-content: space-between;
                text-indent: 12px;
                list-style-type: disc;
                list-style: square;
                content: "★";
                grid-template-columns: repeat(auto-fit, minmax(120px, 1fr)) 200px;
                grid-template-rows: fit-content(300px) 1fr;
                grid-template-areas: "hdr hdr" "nav main";
                grid-area: main;
                grid-column: 1 / span 2;
                grid-column-start: col-start 2;
                grid-column-end: auto;
                grid-row: 1 / 3;
                grid-row-start: 1;
                grid-row-end: 2;
                grid-auto-flow: row dense;
                grid-auto-rows: 48px;
                grid-auto-columns: 1fr;
                justify-items: center;
                justify-self: end;
                place-items: center start;
                place-self: stretch center;
                place-content: space-around center;
                gap: 8px 12px;
                row-gap: 8px;
                column-gap: 12px;
                overflow: auto;
                overflow-x: hidden;
                overflow-y: scroll;
                cursor: url('icons/cursor.svg') 4 4, pointer;
                transform: translate(10px, 20%) scale(1.2, 0.8) rotate(15deg) skew(5deg, 3deg) matrix(1, 0, 0, 1, 2, 3);
                transform-origin: center top;
                transition: opacity 250ms ease-in-out 10ms;
                transition-property: opacity, transform;
                transition-duration: 200ms, 300ms;
                transition-timing-function: linear, ease-out;
                transition-delay: 0ms, 50ms;
                animation: pulse 1.2s ease-in 0.1s infinite alternate both running;
                animation-name: pulse;
                animation-duration: 1.2s;
                animation-timing-function: ease-in;
                animation-delay: 100ms;
                animation-iteration-count: 2;
                animation-direction: reverse;
                animation-fill-mode: forwards;
                animation-play-state: paused;
                filter: blur(2px) brightness(1.1);
                backdrop-filter: blur(8px) saturate(1.2);
                width: calc(100% - min(20px, 5%)) !important;
            }
            .radial-box {
                background-image: repeating-radial-gradient(circle at 25% 75%, #ff0000 0%, #0000ff 50%);
                border-top: none;
                border: none;
            }
            @keyframes pulse {
                0% { opacity: 0.5; transform: scale(1); }
                100% { opacity: 1; transform: scale(1.05); }
            }
        """.trimIndent()

        val generatedKt = SassKotlinPrecompiler.generateKotlinSource(
            scssSource = megaScss,
            packageName = "com.example.generated",
            objectName = "MegaStyleSheet",
            styleName = "MegaStyle",
            cssResourcePath = "app/styles/mega.css",
            variables = mapOf("brand" to "#336699", "\$secondary" to "#224466"),
            imports = mapOf("base" to ".imported-base { color: \$brand; background-color: \$secondary; }")
        )
        expect(generatedKt.contains("object MegaStyleSheet : PrecompiledStyleSheet")).toBe(true)
        expect(generatedKt.contains("CalcExpression.")).toBe(true)
        expect(generatedKt.contains("RadialGradient(")).toBe(true)
        expect(generatedKt.contains("CssTransformOp.Skew")).toBe(true)
        expect(generatedKt.contains("CssTransformOp.Matrix")).toBe(true)
        expect(generatedKt.contains("CssGridTrackSize.")).toBe(true)
        expect(generatedKt.contains("CssAnimationSpec(")).toBe(true)

        val precompiled = SassKotlinPrecompiler.precompile(megaScss, name = "MegaStyleRuntime")
        val convertedSheet = SassKotlinPrecompiler.toCssStyleSheet(precompiled.compiledRules, precompiled.keyframes, precompiled.rawCss)
        expect(convertedSheet.rules.size).toEqual(precompiled.compiledRules.size)
        val ruleStyle = precompiled.compiledRules.first().style
        expect(ruleStyle.isImportant(com.nexustools.genericui.style.css.CssProperty.WIDTH)).toBe(true)
        expect(ruleStyle.borderCollapse).toBeNotNull()
        expect(ruleStyle.gridTemplateColumns).toBeNotNull()
        expect(ruleStyle.animations?.size).toEqual(1)
        expect(ruleStyle.transitions?.size).toEqual(1)
    }

    it("coversCssTransformInterpolationMatricesAndParsingEdgeCases") {
        expect(CssTransform.IDENTITY.isIdentity).toBe(true)
        val tSkew = CssTransform.skew(CssLength.deg(10f), CssLength.deg(5f))
        val tMatrix = CssTransform.matrix(2f, 0f, 0f, 3f, 10f, 20f)
        val tScale = CssTransform.scale(1.5f)
        val tRotate = CssTransform.rotate(CssLength.deg(45f))

        val combined = CssTransform.of(
            CssTransformOp.Translate(CssLength.px(10f), CssLength.percent(50f)),
            CssTransformOp.Scale(2f, 3f),
            CssTransformOp.Rotate(CssLength.deg(90f)),
            CssTransformOp.Skew(CssLength.deg(10f), CssLength.deg(0f)),
            CssTransformOp.Matrix(1f, 0f, 0f, 1f, 4f, 5f)
        )
        expect(combined.isIdentity).toBe(false)
        val (tx, ty) = combined.resolveTranslationPx(200, 100)
        expect(tx.isFinite()).toBe(true)
        expect(ty.isFinite()).toBe(true)
        expect(tMatrix.resolveScale()).toEqual(2f to 3f)

        // Interpolation: boundary, matching ops (all variants), identity<->ops, mixed units, and mismatched fallback
        expect(tScale.interpolateTo(tRotate, 0f)).toEqual(tScale)
        expect(tScale.interpolateTo(tRotate, 1f)).toEqual(tRotate)
        expect(CssTransform.IDENTITY.interpolateTo(combined, 0.5f).operations.size).toEqual(5)
        expect(combined.interpolateTo(CssTransform.IDENTITY, 0.5f).operations.size).toEqual(5)
        expect(tSkew.interpolateTo(CssTransform.skew(CssLength.deg(20f), CssLength.deg(15f)), 0.5f).operations.size).toEqual(1)
        expect(tMatrix.interpolateTo(CssTransform.matrix(4f, 0f, 0f, 5f, 20f, 30f), 0.5f).operations.size).toEqual(1)
        // Mixed units in Translate
        val mixedT = CssTransform.translate(CssLength.px(0f), CssLength.percent(10f))
            .interpolateTo(CssTransform.translate(CssLength.percent(50f), CssLength.px(40f)), 0.5f, refWidthPx = 200f, refHeightPx = 100f)
        expect(mixedT.operations.size).toEqual(1)
        // Mismatched operation chains fall back to matrix interpolation
        val fallback = tScale.interpolateTo(tRotate, 0.5f)
        expect(fallback.operations.single() is CssTransformOp.Matrix).toBe(true)

        // Parsing edge cases
        expect(CssTransform.parse(null)).toBeNull()
        expect(CssTransform.parse("none")).toEqual(CssTransform.IDENTITY)
        expect(CssTransform.parse("translateX(12px) translateY(8px) scaleX(2) scaleY(3) skewX(10deg) skewY(5deg) !important")?.operations?.size).toEqual(6)
        expect(CssTransform.parse("unknownFn(1)")).toBeNull()
        expect(CssTransform.parse("scale(abc)")).toBeNull()
        expect(CssTransform.parse("translate(10px")).toBeNull()
        expect(CssTransform.parse("matrix(1,2,3)")).toBeNull()
    }

    it("coversCssMathEvaluatorAngleTimeScalarAndUnaryExpressions") {
        val degExpr = CalcExpression.BinaryOp(
            CalcOperator.ADD,
            CalcExpression.Literal(CssLength.deg(90f)),
            CalcExpression.Func(
                CalcFunctionKind.CLAMP,
                listOf(
                    CalcExpression.Literal(CssLength.deg(10f)),
                    CalcExpression.Literal(CssLength.deg(45f)),
                    CalcExpression.Literal(CssLength.deg(60f))
                )
            )
        )
        expect(CssMathEvaluator.evaluateAngleDeg(degExpr)).toEqual(135f)
        expect(
            CssMathEvaluator.evaluateAngleDeg(
                CalcExpression.BinaryOp(CalcOperator.DIVIDE, CalcExpression.Literal(CssLength.deg(10f)), CalcExpression.Literal(CssLength.number(0f)))
            )
        ).toBeNull()

        val timeExpr = CalcExpression.BinaryOp(
            CalcOperator.SUBTRACT,
            CalcExpression.Literal(CssLength.ms(500f)),
            CalcExpression.BinaryOp(
                CalcOperator.MULTIPLY,
                CalcExpression.Literal(CssLength.ms(100f)),
                CalcExpression.Literal(CssLength.number(2f))
            )
        )
        expect(CssMathEvaluator.evaluateTimeMs(timeExpr)).toEqual(300f)
        expect(
            CssMathEvaluator.evaluateTimeMs(
                CalcExpression.BinaryOp(CalcOperator.DIVIDE, CalcExpression.Literal(CssLength.ms(100f)), CalcExpression.Literal(CssLength.number(0f)))
            )
        ).toBeNull()

        expect(CssMathEvaluator.evaluateLengthPx("calc(+10px + -(4px * 2))")).toEqual(2f)
        expect(CssMathEvaluator.evaluateLengthPx("-(10px + 5px)")).toEqual(-15f)
        expect(CssMathEvaluator.evaluateScalar("min(pi, e) * 2")!! > 5.0f).toBe(true)
        expect(CssMathEvaluator.evaluateLengthPx("unknownFn(10px)")).toBeNull()
        expect(CssMathEvaluator.evaluateLengthPx("(10px")).toBeNull()
    }

    it("coversLinearAndRadialGradientsConstructorsSamplingAndCssRoundTrip") {
        val r1 = RadialGradient(RgbaColor.RED, RgbaColor.BLUE)
        val r2 = RadialGradient(GradientStop(RgbaColor.RED, 0f), GradientStop(RgbaColor.BLUE, 1f), repeating = true)
        val r3 = RadialGradient(RadialGradientShape.CIRCLE, RgbaColor.RED, RgbaColor.GREEN)
        val r4 = RadialGradient(RadialGradientShape.CIRCLE, GradientStop(RgbaColor.RED), GradientStop(RgbaColor.GREEN), repeating = true)
        val r5 = RadialGradient(0.25f, 0.75f, 0.5f, RgbaColor.RED, RgbaColor.BLUE)
        val r6 = RadialGradient(0.5f, 0.5f, 0.4f, GradientStop(RgbaColor.RED), GradientStop(RgbaColor.BLUE))
        val r7 = RadialGradient(0.5f, 0.5f, 0.6f, 0.3f, RgbaColor.RED, RgbaColor.BLUE)

        expect(r1.sampleAt(0.5f, 0.5f)).toEqual(RgbaColor.RED)
        expect(r2.sampleAt(1.2f, 0.5f).a).toEqual(255)
        expect(r3.toCssString().startsWith("radial-gradient(circle at 50% 50%")).toBe(true)
        expect(r4.toCssString().startsWith("repeating-radial-gradient(circle")).toBe(true)
        expect(r5 == r5).toBe(true)
        expect(r5.hashCode() != 0).toBe(true)
        expect(r6.toString().contains("radial-gradient")).toBe(true)
        expect(r7.shape).toEqual(RadialGradientShape.ELLIPSE)

        val parsedRadial = Gradient.fromCss("radial-gradient(circle at top left, #ff0000 0%, #0000ff 100%)") as? RadialGradient
        expect(parsedRadial).toBeNotNull()
        expect(parsedRadial!!.shape).toEqual(RadialGradientShape.CIRCLE)
        expect(parsedRadial.centerX).toEqual(0f)
        expect(parsedRadial.centerY).toEqual(0f)

        val l1 = LinearGradient(0.25f.let { "0.25turn" }, RgbaColor.RED, RgbaColor.BLUE)
        expect(l1.angleDegrees).toEqual(90f)
        val l2 = LinearGradient("1.5707964rad", GradientStop(RgbaColor.RED), GradientStop(RgbaColor.BLUE))
        expect(kotlin.math.abs(l2.angleDegrees - 90f) < 0.1f).toBe(true)
        for (dir in listOf("to top", "to top right", "to right", "to bottom right", "to bottom", "to bottom left", "to left", "to top left")) {
            val g = Gradient.fromCss("linear-gradient($dir, #ff0000, #00ff00)") as? LinearGradient
            expect(g).toBeNotNull()
        }
        expect(Gradient.fromCss("")).toBeNull()
        expect(Gradient.fromCss("not-a-gradient(#fff, #000)")).toBeNull()
    }
}
