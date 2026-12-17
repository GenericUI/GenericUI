package com.nexustools.genericui.style

import com.nexustools.genericui.component.layout.Box
import com.nexustools.genericui.component.layout.Container
import com.nexustools.genericui.component.layout.ScrollView
import com.nexustools.genericui.component.overlay.Popover
import com.nexustools.genericui.component.shell.ContextMenu
import com.nexustools.genericui.core.GenericUI
import com.nexustools.genericui.enums.bootstrap.OverflowBehavior
import com.nexustools.genericui.enums.css.CalcFunctionKind
import com.nexustools.genericui.enums.css.CalcOperator
import com.nexustools.genericui.enums.css.CssUnit
import com.nexustools.genericui.enums.css.UnitCategory
import com.nexustools.genericui.res.Resource
import com.nexustools.genericui.res.Resources
import com.nexustools.genericui.style.css.CalcExpression
import com.nexustools.genericui.style.css.ComponentStyle
import com.nexustools.genericui.style.css.ComputedStyle
import com.nexustools.genericui.style.css.CssEdgeLengths
import com.nexustools.genericui.style.css.CssLength
import com.nexustools.genericui.style.css.CssProperty
import com.nexustools.genericui.style.css.CssResolveContext
import com.nexustools.genericui.style.css.CssTransform
import com.nexustools.genericui.style.css.CssTransformOp
import com.nexustools.genericui.style.css.deg
import com.nexustools.genericui.style.css.dp
import com.nexustools.genericui.style.css.em
import com.nexustools.genericui.style.css.fr
import com.nexustools.genericui.style.css.ms
import com.nexustools.genericui.style.css.percent
import com.nexustools.genericui.style.css.px
import com.nexustools.genericui.style.css.rad
import com.nexustools.genericui.style.css.rem
import com.nexustools.genericui.style.css.s
import com.nexustools.genericui.style.css.sp
import com.nexustools.genericui.style.css.turn
import com.nexustools.genericui.style.css.vw
import com.nexustools.genericui.style.sass.SassKotlinPrecompiler
import com.nexustools.knode.jest.dsl.JestSuite
import com.nexustools.knode.jest.dsl.JestSuiteNode
import com.nexustools.knode.jest.dsl.jestSuite
import kotlin.math.PI
import kotlin.math.abs

@JestSuite
val cssLengthCalcTransformOverflowSuite: JestSuiteNode = jestSuite("CssLengthCalcTransformOverflowTest") {

    it("resolves dp sp physical viewport font units and typed CalcExpression ASTs without runtime string parsing") {
        expect(CssUnit.DP.symbol).toEqual("dp")
        expect(CssUnit.DP.category).toEqual(UnitCategory.LENGTH)
        expect(CssUnit.SP.category).toEqual(UnitCategory.LENGTH)
        expect(CssUnit.PERCENT.category).toEqual(UnitCategory.PERCENTAGE)
        expect(CssUnit.FR.category).toEqual(UnitCategory.FLEX_FRACTION)
        expect(CssUnit.DEG.category).toEqual(UnitCategory.ANGLE)
        expect(CssUnit.MS.category).toEqual(UnitCategory.TIME)

        val ctx = CssResolveContext(
            referenceBasisPx = 400f,
            rootFontSizePx = 16f,
            parentFontSizePx = 20f,
            viewportWidthPx = 1000f,
            viewportHeightPx = 800f,
            densityScale = 2f,
            fontScale = 1.5f
        )

        expect(16.dp.resolvePx(ctx)).toEqual(32f)
        expect(12.sp.resolvePx(ctx)).toEqual(36f)
        expect(2.em.resolvePx(ctx)).toEqual(40f)
        expect(1.5.rem.resolvePx(ctx)).toEqual(24f)
        expect(25.percent.resolvePx(ctx)).toEqual(100f)
        expect(10.vw.resolvePx(ctx)).toEqual(100f)
        expect(1.fr.unit).toEqual(CssUnit.FR)
        expect(180.deg.resolveDegrees()).toEqual(180f)
        expect(0.5.turn.resolveDegrees()).toEqual(180f)
        expect(abs((PI.toFloat()).rad.resolveDegrees()!! - 180f) < 0.01f).toBe(true)
        expect(1.5.s.resolveMillis()).toEqual(1500f)
        expect(250.ms.resolveMillis()).toEqual(250f)

        val exprLen = 100.percent - 24.dp
        expect(exprLen.calc is CalcExpression.BinaryOp).toBe(true)
        val bin = exprLen.calc as CalcExpression.BinaryOp
        expect(bin.op).toEqual(CalcOperator.SUBTRACT)
        expect(exprLen.resolvePx(ctx)).toEqual(352f) // 100% of 400 = 400; 24dp @ 2x = 48

        val parsedClamp = CssLength.parse("clamp(16px, 5vw + 1rem, 80px)")
        expect(parsedClamp).toBeNotNull(); if (parsedClamp == null) throw AssertionError("Expected parsedClamp")
        val fn = parsedClamp.calc as CalcExpression.Func
        expect(fn.fn).toEqual(CalcFunctionKind.CLAMP)
        expect(parsedClamp.resolvePx(CssResolveContext(viewportWidthPx = 1000f, rootFontSizePx = 16f))).toEqual(66f)
        expect(parsedClamp.resolvePx(CssResolveContext(viewportWidthPx = 100f, rootFontSizePx = 16f))).toEqual(21f)
        expect(parsedClamp.resolvePx(CssResolveContext(viewportWidthPx = 2000f, rootFontSizePx = 16f))).toEqual(80f)

        val scaled = 10.px * 3f + 4.dp
        expect(scaled.resolvePx(ctx)).toEqual(38f)
    }

    it("preserves W3C transform operation order in CssTransform and composes AffineMatrix2D accurately") {
        val translateThenRotate = CssTransform.of(
            CssTransformOp.Translate(100.px, 0.px),
            CssTransformOp.Rotate(90.deg)
        )
        val rotateThenTranslate = CssTransform.of(
            CssTransformOp.Rotate(90.deg),
            CssTransformOp.Translate(100.px, 0.px)
        )

        val m1 = translateThenRotate.toAffineMatrix2D()
        val m2 = rotateThenTranslate.toAffineMatrix2D()

        // T(100,0) * R(90deg) -> tx=100, ty=0
        expect(abs(m1.tx - 100f) < 0.01f).toBe(true)
        expect(abs(m1.ty) < 0.01f).toBe(true)

        // R(90deg) * T(100,0) -> tx=0, ty=100
        expect(abs(m2.tx) < 0.01f).toBe(true)
        expect(abs(m2.ty - 100f) < 0.01f).toBe(true)

        val mid = CssTransform.IDENTITY.interpolateTo(
            CssTransform.of(CssTransformOp.Translate(50.percent, 20.dp), CssTransformOp.Scale(2f)),
            progress = 0.5f,
            refWidthPx = 200f,
            refHeightPx = 100f
        )
        expect(mid.operations.size).toEqual(2)
        expect(mid.operations[0]).toEqual(CssTransformOp.Translate(25.percent, 10.dp))
        expect(mid.operations[1]).toEqual(CssTransformOp.Scale(1.5f, 1.5f))
    }

    it("enforces universal container overflow hidden, W3C axis pairing, and ScrollView overflow auto") {
        val container = Container()
        expect(container.resolveEffectiveOverflowAxes()).toEqual(OverflowBehavior.HIDDEN to OverflowBehavior.HIDDEN)
        expect(container.canScrollHorizontally).toBe(false)
        expect(container.canScrollVertically).toBe(false)

        // W3C axis pairing coercion: if one axis is visible while the other is hidden, visible coerces to auto
        val mixedVisibleAndHidden = ComputedStyle(
            overflowX = OverflowBehavior.HIDDEN,
            overflowY = OverflowBehavior.VISIBLE
        )
        expect(mixedVisibleAndHidden.resolveEffectiveOverflowAxes())
            .toEqual(OverflowBehavior.HIDDEN to OverflowBehavior.AUTO)

        // overflow: clip keeps both axes clipped without turning into a scroll container
        val clipStyle = ComputedStyle(
            overflowX = OverflowBehavior.CLIP,
            overflowY = OverflowBehavior.VISIBLE
        )
        expect(clipStyle.resolveEffectiveOverflowAxes())
            .toEqual(OverflowBehavior.CLIP to OverflowBehavior.CLIP)

        val scrollView = ScrollView().apply {
            horizontalScrollEnabled = false
            verticalScrollEnabled = true
        }
        expect(scrollView.resolveEffectiveOverflowAxes())
            .toEqual(OverflowBehavior.HIDDEN to OverflowBehavior.AUTO)

        scrollView.horizontalScrollEnabled = true
        expect(scrollView.resolveEffectiveOverflowAxes())
            .toEqual(OverflowBehavior.AUTO to OverflowBehavior.AUTO)

        // Universal container scroll API works on Container as well as ScrollView
        var observedScroll: Pair<Int, Int>? = null
        container.setOnScroll { sx, sy -> observedScroll = sx to sy }
        container.style.overflowY = OverflowBehavior.AUTO
        container.scrollTo(0, 42, smooth = true)
        expect(container.scrollX).toEqual(0)
        expect(container.scrollY).toEqual(0) // default native impl no-op until platform impl attaches
        expect(observedScroll).toBeNull()
    }

    it("SassKotlinPrecompiler emits direct typed Kotlin constructors without runtime parse calls and core styles match overflow contract") {
        val scss = """
            .panel {
                width: calc(100% - 24dp);
                transform: translate(10px, 20dp) rotate(45deg);
                transition: opacity 250ms ease-out;
                grid-template-columns: repeat(2, 1fr);
                overflow: clip;
            }
        """.trimIndent()
        val ktSource = SassKotlinPrecompiler.generateKotlinSource(
            scssSource = scss,
            packageName = "com.example.generated",
            objectName = "GeneratedTestStyles",
            styleName = "test"
        )
        expect(ktSource.contains(".parse(")).toBe(false)
        expect(ktSource.contains("CssLength(")).toBe(true)
        expect(ktSource.contains("CalcExpression.")).toBe(true)
        expect(ktSource.contains("CssTransform(")).toBe(true)
        expect(ktSource.contains("CssTransitionSpec(")).toBe(true)
        expect(ktSource.contains("CssGridTrackList(")).toBe(true)
        expect(ktSource.contains("OverflowBehavior.CLIP")).toBe(true)

        // Core stylesheet container clipping & scroll defaults (precompiled on :system, empty on :web)
        GenericUI.resetForTests()
        val coreSheet = Resources.coreDefaultStyleSheet()
        val sheet = if (coreSheet.rules.isNotEmpty()) {
            coreSheet
        } else {
            SassKotlinPrecompiler.precompile(
                scssSource = """
                    genericui\:container,
                    genericui\:box {
                        overflow: hidden;
                    }
                    genericui\:scrollview {
                        overflow: auto;
                    }
                    genericui\:popover,
                    genericui\:contextmenu {
                        overflow: visible;
                    }
                """.trimIndent(),
                name = "genericui_test_structural",
                resourcePath = "gui/styles/genericui.css"
            ).styleSheet
        }
        val box = Box()
        val boxComputed = sheet.resolveStyleForComponent(box)
        expect(boxComputed.overflow).toEqual(OverflowBehavior.HIDDEN)

        val sv = ScrollView()
        val svComputed = sheet.resolveStyleForComponent(sv)
        expect(svComputed.overflow).toEqual(OverflowBehavior.AUTO)

        val popover = Popover()
        val popoverComputed = sheet.resolveStyleForComponent(popover)
        expect(popoverComputed.overflow).toEqual(OverflowBehavior.VISIBLE)

        val ctxMenu = ContextMenu()
        val ctxComputed = sheet.resolveStyleForComponent(ctxMenu)
        expect(ctxComputed.overflow).toEqual(OverflowBehavior.VISIBLE)

        // ComponentStyle important flags behave cleanly
        val cs = ComponentStyle()
        cs.width = 50.percent
        cs.markImportant(CssProperty.WIDTH)
        expect(cs.isImportant(CssProperty.WIDTH)).toBe(true)
    }

    it("overflow shorthand overrides inherited overflowX and overflowY while respecting explicit axis and important overrides") {
        val baseHidden = ComponentStyle().apply {
            overflow = OverflowBehavior.HIDDEN
            overflowX = OverflowBehavior.HIDDEN
            overflowY = OverflowBehavior.HIDDEN
        }.toComputedStyle()
        expect(baseHidden.resolveEffectiveOverflowAxes()).toEqual(OverflowBehavior.HIDDEN to OverflowBehavior.HIDDEN)

        // Precompiled / inline shorthand `overflow = VISIBLE` (with null overflowX/overflowY) must override axis defaults
        val visibleShorthand = ComponentStyle().apply {
            overflow = OverflowBehavior.VISIBLE
        }
        val mergedComputed = visibleShorthand.toComputedStyle(baseHidden)
        expect(mergedComputed.overflow).toEqual(OverflowBehavior.VISIBLE)
        expect(mergedComputed.overflowX).toEqual(OverflowBehavior.VISIBLE)
        expect(mergedComputed.overflowY).toEqual(OverflowBehavior.VISIBLE)
        expect(mergedComputed.resolveEffectiveOverflowAxes()).toEqual(OverflowBehavior.VISIBLE to OverflowBehavior.VISIBLE)

        // Single-property update on ComponentStyle.overflow also updates both axes
        val singlePropUpdated = visibleShorthand.applySinglePropertyToComputed(
            property = CssProperty.OVERFLOW,
            current = baseHidden,
            sheetBase = baseHidden
        )
        expect(singlePropUpdated.resolveEffectiveOverflowAxes()).toEqual(OverflowBehavior.VISIBLE to OverflowBehavior.VISIBLE)

        // ComputedStyle.mergeWith cascades shorthand overflow onto unset axes
        val mergedStyle = baseHidden.mergeWith(ComputedStyle(overflow = OverflowBehavior.VISIBLE))
        expect(mergedStyle.resolveEffectiveOverflowAxes()).toEqual(OverflowBehavior.VISIBLE to OverflowBehavior.VISIBLE)

        // Explicit overflowX alongside overflow = VISIBLE keeps AUTO on X and VISIBLE -> AUTO on Y
        val mixedOverride = ComponentStyle().apply {
            overflow = OverflowBehavior.VISIBLE
            overflowX = OverflowBehavior.AUTO
        }.toComputedStyle(baseHidden)
        expect(mixedOverride.overflowX).toEqual(OverflowBehavior.AUTO)
        expect(mixedOverride.overflowY).toEqual(OverflowBehavior.VISIBLE)

        // !important on base overflowX is respected unless shorthand overflow is also !important
        val impBase = ComponentStyle().apply {
            overflow = OverflowBehavior.HIDDEN
            overflowX = OverflowBehavior.HIDDEN
            overflowY = OverflowBehavior.HIDDEN
            markImportant(CssProperty.OVERFLOW_X)
        }.toComputedStyle()
        val nonImpOverride = ComponentStyle().apply {
            overflow = OverflowBehavior.VISIBLE
        }.toComputedStyle(impBase)
        expect(nonImpOverride.overflowX).toEqual(OverflowBehavior.HIDDEN)
        expect(nonImpOverride.overflowY).toEqual(OverflowBehavior.VISIBLE)

        val impShorthandOverride = ComponentStyle().apply {
            overflow = OverflowBehavior.VISIBLE
            markImportant(CssProperty.OVERFLOW)
        }.toComputedStyle(impBase)
        expect(impShorthandOverride.overflowX).toEqual(OverflowBehavior.VISIBLE)
        expect(impShorthandOverride.overflowY).toEqual(OverflowBehavior.VISIBLE)
    }

    it("detects viewport-dependent lengths and resolves responsive caption clamp typography and edge insets") {
        expect(CssLength.parse("24px")!!.dependsOnViewport()).toBe(false)
        expect(CssLength.parse("50%")!!.dependsOnViewport()).toBe(false)
        expect(CssLength.parse("1.5em")!!.dependsOnViewport()).toBe(false)
        expect(CssLength.parse("5vw")!!.dependsOnViewport()).toBe(true)
        expect(CssLength.parse("3vh")!!.dependsOnViewport()).toBe(true)
        expect(CssLength.parse("2.15vmin")!!.dependsOnViewport()).toBe(true)
        expect(CssLength.parse("1vmax")!!.dependsOnViewport()).toBe(true)
        expect(CssLength.parse("calc(6px + 2.15vmin)")!!.dependsOnViewport()).toBe(true)

        val responsiveFont = CssLength.parse("clamp(12px, 6px + 2.15vmin, 44px)")!!
        expect(responsiveFont.dependsOnViewport()).toBe(true)

        expect(abs(responsiveFont.resolvePx(CssResolveContext(viewportWidthPx = 480f, viewportHeightPx = 270f))!! - 12.0f) < 0.05f).toBe(true)
        expect(abs(responsiveFont.resolvePx(CssResolveContext(viewportWidthPx = 703f, viewportHeightPx = 392f))!! - 14.428f) < 0.05f).toBe(true)
        expect(abs(responsiveFont.resolvePx(CssResolveContext(viewportWidthPx = 1280f, viewportHeightPx = 720f))!! - 21.48f) < 0.05f).toBe(true)
        expect(abs(responsiveFont.resolvePx(CssResolveContext(viewportWidthPx = 1920f, viewportHeightPx = 1055f))!! - 28.6825f) < 0.05f).toBe(true)
        expect(abs(responsiveFont.resolvePx(CssResolveContext(viewportWidthPx = 1920f, viewportHeightPx = 1080f))!! - 29.22f) < 0.05f).toBe(true)
        expect(abs(responsiveFont.resolvePx(CssResolveContext(viewportWidthPx = 3840f, viewportHeightPx = 2160f))!! - 44.0f) < 0.05f).toBe(true)

        val responsivePad = CssEdgeLengths.parse("clamp(4px, 0.65vmin, 10px) clamp(10px, 1.35vmin, 22px)")!!
        expect(responsivePad.dependsOnViewport()).toBe(true)

        val compactInsets = responsivePad.toEdgeInsets(CssResolveContext(viewportWidthPx = 703f, viewportHeightPx = 392f))
        val maximizedInsets = responsivePad.toEdgeInsets(CssResolveContext(viewportWidthPx = 1920f, viewportHeightPx = 1080f))
        expect(compactInsets.top).toEqual(4)
        expect(compactInsets.left).toEqual(10)
        expect(compactInsets.right).toEqual(10)
        expect(maximizedInsets.top).toEqual(7)
        expect(maximizedInsets.left).toEqual(15)
        expect(maximizedInsets.right).toEqual(15)
    }
}
