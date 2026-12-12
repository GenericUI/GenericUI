package com.nexustools.genericui.system

import com.nexustools.genericui.animation.Animator
import com.nexustools.genericui.component.layout.LayoutBackendTarget
import com.nexustools.genericui.component.shell.Application
import com.nexustools.genericui.component.surface.styled.StyledComponent
import com.nexustools.genericui.core.GenericUI
import com.nexustools.genericui.enums.bootstrap.AlignItems
import com.nexustools.genericui.enums.bootstrap.AlignSelf
import com.nexustools.genericui.enums.bootstrap.BootstrapType
import com.nexustools.genericui.enums.bootstrap.FlexDirection
import com.nexustools.genericui.enums.bootstrap.FlexWrap
import com.nexustools.genericui.enums.bootstrap.JustifyContent
import com.nexustools.genericui.enums.bootstrap.OverflowBehavior
import com.nexustools.genericui.enums.css.CalcFunctionKind
import com.nexustools.genericui.enums.css.CalcOperator
import com.nexustools.genericui.enums.css.CssAnimationDirection
import com.nexustools.genericui.enums.css.CssAnimationFillMode
import com.nexustools.genericui.enums.css.CssDisplay
import com.nexustools.genericui.enums.css.CssPosition
import com.nexustools.genericui.enums.css.CssUnit
import com.nexustools.genericui.enums.ui.ObjectFit
import com.nexustools.genericui.enums.ui.ThemeMode
import com.nexustools.genericui.geometry.EdgeInsets
import com.nexustools.genericui.geometry.Rect
import com.nexustools.genericui.geometry.Size
import com.nexustools.genericui.nativeimpl.system.DefaultAnimationNativeImpl
import com.nexustools.genericui.style.color.RgbaColor
import com.nexustools.genericui.style.css.CalcExpression
import com.nexustools.genericui.style.css.CompiledSelectorSegment
import com.nexustools.genericui.style.css.CompiledStyleRule
import com.nexustools.genericui.style.css.ComponentStyle
import com.nexustools.genericui.style.css.ComputedStyle
import com.nexustools.genericui.style.css.CssAnimationSpec
import com.nexustools.genericui.style.css.CssCombinator
import com.nexustools.genericui.style.css.CssCustomPropertyValue
import com.nexustools.genericui.style.css.CssIterationCount
import com.nexustools.genericui.style.css.CssLength
import com.nexustools.genericui.style.css.CssProperty
import com.nexustools.genericui.style.css.CssRule
import com.nexustools.genericui.style.css.CssStyleSheet
import com.nexustools.genericui.style.css.CssTransform
import com.nexustools.genericui.style.css.CssTransformOp
import com.nexustools.genericui.style.css.CssTransitionProperty
import com.nexustools.genericui.style.css.PrecompiledStyleSheet
import com.nexustools.genericui.style.css.StyleSheetRegistry
import com.nexustools.genericui.style.css.StyledVisualSpec
import com.nexustools.genericui.style.layout.BrowserLayoutEngine
import com.nexustools.genericui.style.layout.IntrinsicSizeMeasurer
import com.nexustools.genericui.style.layout.LayoutNodeAdapter
import com.nexustools.genericui.style.layout.LayoutStyleSnapshot
import com.nexustools.genericui.style.mapper.BootstrapStyleSnapshot
import com.nexustools.genericui.style.theme.ThemeStyleSheetRegistry
import com.nexustools.genericui.style.transition.CssTimingFunction
import com.nexustools.genericui.style.transition.CssTransitionSpec
import com.nexustools.genericui.system.style.BlinkCompiledRule
import com.nexustools.genericui.system.style.BlinkMatchedPropertiesCache
import com.nexustools.genericui.system.style.BlinkPropertyEntry
import com.nexustools.genericui.system.style.BlinkRuleBucketMap
import com.nexustools.genericui.system.style.BlinkSelectorAtom
import com.nexustools.genericui.system.style.BlinkStyleBuilder
import com.nexustools.genericui.system.style.BlinkStyleEngine
import com.nexustools.genericui.system.style.BlinkStyleSheet
import com.nexustools.genericui.system.style.SemanticSurfaceStyleResolver
import com.nexustools.genericui.system.style.StyledWidgetVisualController
import com.nexustools.genericui.system.style.SystemCssAnimationController
import com.nexustools.genericui.system.surface.SystemInteractiveSurfaceSpec
import com.nexustools.knode.jest.dsl.JestSuite
import com.nexustools.knode.jest.dsl.JestSuiteNode
import com.nexustools.knode.jest.dsl.expect
import com.nexustools.knode.jest.dsl.jestSuite

private class W12AnimScheduler : DefaultAnimationNativeImpl()

private class W12DisposableComponent(
    tagName: String = "div"
) : StyledComponent("w12", tagName) {
    private var w12Disposed = false
    override val isDisposed: Boolean
        get() = w12Disposed

    override fun dispose() {
        w12Disposed = true
        super.dispose()
    }
}

private class W12BlinkSheet(
    override val name: String,
    override val sourcePath: String,
    override val ruleSet: BlinkRuleBucketMap = BlinkRuleBucketMap.EMPTY,
    override val keyframes: Map<String, Map<String, Map<String, String>>> = emptyMap()
) : BlinkStyleSheet()

private class W12LayoutNode(
    val tag: String,
    val style: LayoutStyleSnapshot,
    val intrinsicSize: Size = Size(40, 20),
    val children: MutableList<W12LayoutNode> = mutableListOf()
)

private class W12NodeAdapter : LayoutNodeAdapter<W12LayoutNode> {
    override fun tagNameOf(node: W12LayoutNode): String = node.tag
    override fun childrenOf(node: W12LayoutNode): List<W12LayoutNode> = node.children
    override fun layoutStyleOf(
        node: W12LayoutNode,
        viewportWidthPx: Int,
        viewportHeightPx: Int
    ): LayoutStyleSnapshot = node.style
}

private class W12Measurer : IntrinsicSizeMeasurer<W12LayoutNode> {
    override fun measureIntrinsicSize(
        node: W12LayoutNode,
        availableWidthPx: Int,
        availableHeightPx: Int
    ): Size = node.intrinsicSize
}

@JestSuite
val wave12SystemCoverageSuite: JestSuiteNode = jestSuite("Wave12SystemCoverageTest") {

    lateinit var scheduler: W12AnimScheduler

    beforeEach {
        GenericUI.resetForTests()
        SystemCssAnimationController.clear()
        BlinkStyleEngine.clear()
        scheduler = W12AnimScheduler()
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
        GenericUI.resetForTests()
    }

    it("covers SystemCssAnimationController disposed component, transitions, calc/transform formatting, and keyframe sources", timeoutMs = 15_000L) {
        val disposedComp = W12DisposableComponent()
        disposedComp.dispose()
        expect(disposedComp.isDisposed).toBe(true)
        expect(SystemCssAnimationController.onComputedStyleApplied(disposedComp, null, ComputedStyle(), null)).toBeNull()

        // Transition edge cases: fit-content length, non-interpolable property, keyframe->no-anim transition reconciliation, finished transition
        val transComp = W12DisposableComponent()
        val childSheet = CssStyleSheet.parse(
            """
            @keyframes w12ChildKf {
                from { opacity: 0.2; }
                to { opacity: 0.8; }
            }
            """.trimIndent()
        )
        val composedParent = CssStyleSheet(composedSheets = listOf(childSheet))
        val kfActive = ComputedStyle(
            opacity = 0.2f,
            animations = listOf(
                CssAnimationSpec(
                    name = "w12ChildKf",
                    duration = CssLength.ms(100f),
                    fillMode = CssAnimationFillMode.FORWARDS
                )
            )
        )
        val kfApplied = SystemCssAnimationController.onComputedStyleApplied(transComp, null, kfActive, composedParent)
        expect(kfApplied).toBeNotNull()
        Animator.advanceTimeBy(150.0)
        Animator.flushAll()

        // Reconcile transition after keyframe track + finished track + fit-content + unknown prop
        val fitWidthStyle = ComputedStyle(
            width = CssLength(0f, CssUnit.FIT_CONTENT),
            opacity = 0.1f,
            transitions = listOf(
                CssTransitionSpec(CssTransitionProperty.All, CssLength.ms(100f), CssTimingFunction.LINEAR)
            )
        )
        val pxWidthStyle = ComputedStyle(
            width = CssLength.px(120),
            opacity = 0.9f,
            transitions = listOf(
                CssTransitionSpec(CssTransitionProperty.Property(CssProperty.WIDTH), CssLength.ms(100f), CssTimingFunction.LINEAR),
                CssTransitionSpec(CssTransitionProperty.Property(CssProperty.OPACITY), CssLength.ms(100f), CssTimingFunction.LINEAR),
                CssTransitionSpec(CssTransitionProperty.Property(CssProperty.PADDING_TOP), CssLength.ms(100f), CssTimingFunction.LINEAR)
            )
        )
        SystemCssAnimationController.onComputedStyleApplied(transComp, fitWidthStyle, pxWidthStyle, null)
        // Advance past completion so transition track becomes finished, then trigger reconcile again
        Animator.advanceTimeBy(150.0)
        Animator.flushAll()
        val nextOpacityStyle = pxWidthStyle.copy(opacity = 0.3f)
        SystemCssAnimationController.onComputedStyleApplied(transComp, pxWidthStyle, nextOpacityStyle, null)
        transComp.dispose()

        // Infinite animation vblank disposal & cancellation path
        val infComp = W12DisposableComponent()
        val infSheet = CssStyleSheet.parse(
            """
            @keyframes w12Inf {
                50px { opacity: 0.5; }
                0% { opacity: 0.1; }
                100% { opacity: 0.9; }
            }
            """.trimIndent()
        )
        val infStyle = ComputedStyle(
            opacity = 0.1f,
            animations = listOf(
                CssAnimationSpec(
                    name = "w12Inf",
                    duration = CssLength.ms(100f),
                    iterationCount = CssIterationCount.Infinite
                )
            )
        )
        SystemCssAnimationController.onComputedStyleApplied(infComp, null, infStyle, infSheet)
        Animator.advanceTimeBy(20.0)
        Animator.flushAll()
        infComp.dispose()
        Animator.advanceTimeBy(20.0)
        Animator.flushAll()

        // Calc operators (-, *, /) + Transform ops (empty, Translate, Scale, Rotate, Skew, Matrix) + color/unknown prop + 0-iter forwards
        val calcCombo = CssLength(
            value = 0f,
            unit = CssUnit.PX,
            calc = CalcExpression.BinaryOp(
                op = CalcOperator.SUBTRACT,
                left = CalcExpression.BinaryOp(
                    op = CalcOperator.MULTIPLY,
                    left = CalcExpression.Literal(CssLength.px(20)),
                    right = CalcExpression.Literal(CssLength.number(2f))
                ),
                right = CalcExpression.BinaryOp(
                    op = CalcOperator.DIVIDE,
                    left = CalcExpression.Literal(CssLength.px(10)),
                    right = CalcExpression.Literal(CssLength.number(2f))
                )
            )
        )
        val richTransform = CssTransform(
            listOf(
                CssTransformOp.Translate(CssLength.px(5), CssLength.px(10)),
                CssTransformOp.Scale(1.2f, 0.8f),
                CssTransformOp.Rotate(CssLength(15f, CssUnit.DEG)),
                CssTransformOp.Skew(CssLength(5f, CssUnit.DEG), CssLength(0f, CssUnit.DEG)),
                CssTransformOp.Matrix(1f, 0f, 0f, 1f, 2f, 3f)
            )
        )
        val multiPropSheet = CssStyleSheet.parse(
            """
            @keyframes w12Multi {
                to {
                    width: 200px;
                    transform: translate(20px, 30px);
                    color: #ff0000;
                    z-index: 9;
                }
            }
            """.trimIndent()
        )
        val multiBase = ComputedStyle(
            width = calcCombo,
            transform = richTransform,
            textColor = null,
            animations = listOf(
                CssAnimationSpec(
                    name = "w12Multi",
                    duration = CssLength.ms(100f),
                    iterationCount = CssIterationCount.Finite(0f),
                    fillMode = CssAnimationFillMode.FORWARDS
                )
            )
        )
        val multiComp = W12DisposableComponent()
        val multiFrame = SystemCssAnimationController.onComputedStyleApplied(multiComp, null, multiBase, multiPropSheet)
        expect(multiFrame).toBeNotNull()

        // Empty transform operations -> "none"
        val emptyTfBase = multiBase.copy(transform = CssTransform(emptyList()))
        val emptyTfFrame = SystemCssAnimationController.onComputedStyleApplied(multiComp, null, emptyTfBase, multiPropSheet)
        expect(emptyTfFrame).toBeNotNull()

        // Keyframe lookup via ThemeStyleSheetRegistry, StyleSheetRegistry, BlinkStyleSheet, and missing name
        val blinkKf = W12BlinkSheet(
            name = "w12BlinkKf",
            sourcePath = "w12-blink-kf.css",
            keyframes = CssStyleSheet.parse("@keyframes w12BlinkKfAnim { from { opacity: 0.2; } to { opacity: 0.8; } }").keyframes
        )
        BlinkStyleEngine.registerStyleSheet(blinkKf)
        val precompiledKf = object : PrecompiledStyleSheet {
            override val name: String = "w12RegKf"
            override val sourcePath: String = "w12-reg-kf.css"
            override val styleSheet: CssStyleSheet = CssStyleSheet.parse(
                "@keyframes w12RegKfAnim { from { opacity: 0.3; } to { opacity: 0.7; } }"
            )
            override val rawCss: String = ""
        }
        StyleSheetRegistry.register(precompiledKf)
        try {
            val fromBlink = SystemCssAnimationController.onComputedStyleApplied(
                multiComp,
                null,
                ComputedStyle(animations = listOf(CssAnimationSpec(name = "w12BlinkKfAnim", duration = CssLength.ms(50f)))),
                null
            )
            expect(fromBlink).toBeNotNull()

            val fromReg = SystemCssAnimationController.onComputedStyleApplied(
                multiComp,
                null,
                ComputedStyle(animations = listOf(CssAnimationSpec(name = "w12RegKfAnim", duration = CssLength.ms(50f)))),
                null
            )
            expect(fromReg).toBeNotNull()

            val missingKf = SystemCssAnimationController.onComputedStyleApplied(
                multiComp,
                null,
                ComputedStyle(animations = listOf(CssAnimationSpec(name = "does_not_exist_kf", duration = CssLength.ms(50f)))),
                null
            )
            expect(missingKf).toBeNull()
        } finally {
            BlinkStyleEngine.unregisterStyleSheet(blinkKf)
            StyleSheetRegistry.clear()
            multiComp.dispose()
        }

        // ThemeStyleSheetRegistry lookup path
        val themeKfSheet = CssStyleSheet.parse("@keyframes w12ThemeKf { from { opacity: 0.4; } to { opacity: 1.0; } }")
        ThemeStyleSheetRegistry.registerCompiledThemeStyleSheet("w12-theme-kf", themeKfSheet)
        val themeComp = W12DisposableComponent()
        try {
            val fromTheme = SystemCssAnimationController.onComputedStyleApplied(
                themeComp,
                null,
                ComputedStyle(animations = listOf(CssAnimationSpec(name = "w12ThemeKf", duration = CssLength.ms(50f)))),
                null
            )
            expect(fromTheme).toBeNotNull()
        } finally {
            ThemeStyleSheetRegistry.unregisterCompiledThemeStyleSheet("w12-theme-kf")
            themeComp.dispose()
        }
    }

    it("covers BlinkStyleEngine dark theme, BlinkStyleSheet attachTo, BlinkCompiledRule, BlinkStyleBuilder, and BlinkMatchedPropertiesCache") {
        val app = Application(title = "W12App")
        try {
            app.setThemeMode(ThemeMode.DARK)
            expect(Application.current === app).toBe(true)
            expect(app.getResolvedTheme()).toEqual(ThemeMode.DARK)

            val rules = listOf(
                BlinkCompiledRule(
                    selector = ".bs-theme-dark *",
                    selectorAtoms = arrayOf(
                        BlinkSelectorAtom(classes = arrayOf("bs-theme-dark")),
                        BlinkSelectorAtom(tagName = "*", combinatorToLeft = CssCombinator.DESCENDANT)
                    ),
                    properties = arrayOf(BlinkPropertyEntry(CssProperty.OPACITY, floatVal = 0.91f)),
                    specificity = 5
                ),
                BlinkCompiledRule(
                    selector = ".w12-cls",
                    selectorAtoms = arrayOf(BlinkSelectorAtom(classes = arrayOf("w12-cls"))),
                    properties = arrayOf(BlinkPropertyEntry(CssProperty.OPACITY, floatVal = 0.77f)),
                    specificity = 10,
                    mediaMinWidthPx = 800
                ),
                BlinkCompiledRule(
                    selector = ".w12-cls",
                    selectorAtoms = arrayOf(BlinkSelectorAtom(classes = arrayOf("w12-cls"))),
                    properties = arrayOf(BlinkPropertyEntry(CssProperty.OPACITY, floatVal = 0.88f)),
                    specificity = 10
                ),
                BlinkCompiledRule(
                    selector = "span:not(div)",
                    selectorAtoms = arrayOf(BlinkSelectorAtom(tagName = "span", excludedTags = arrayOf("div"))),
                    properties = arrayOf(BlinkPropertyEntry(CssProperty.OPACITY, floatVal = 0.55f)),
                    specificity = 1
                ),
                BlinkCompiledRule(
                    selector = ".parent-box > .child-box",
                    selectorAtoms = arrayOf(
                        BlinkSelectorAtom(classes = arrayOf("parent-box")),
                        BlinkSelectorAtom(classes = arrayOf("child-box"), combinatorToLeft = CssCombinator.CHILD)
                    ),
                    properties = arrayOf(BlinkPropertyEntry(CssProperty.OPACITY, floatVal = 0.66f)),
                    specificity = 20
                )
            )
            val blinkSheet = W12BlinkSheet(
                name = "w12Attach",
                sourcePath = "w12-attach.css",
                ruleSet = BlinkRuleBucketMap.fromRules(rules)
            )
            blinkSheet.attachTo(app)
            StyleSheetRegistry.register(blinkSheet)

            val appRoot = StyledComponent("app", "genericui:app")
            val parentBox = com.nexustools.genericui.component.layout.Container().apply {
                addClass("parent-box")
                isHovered = true
                isFocused = true
            }
            val childSpan = StyledComponent("child", "span").apply {
                addClass("w12-cls")
                addClass("child-box")
            }
            parentBox.addChild(childSpan)

            // Also compose empty sheets to cover mergedRules.isEmpty() -> BlinkRuleBucketMap.EMPTY
            val emptyComposed = CssStyleSheet(composedSheets = listOf(CssStyleSheet(), CssStyleSheet()))
            expect(CssStyleSheet.systemMediaQueryBucketHook?.invoke(emptyComposed, 1024)).toEqual(0)

            // Trigger dark theme universal descendant + class/tag buckets + pseudo invalidation
            val appResolved = BlinkStyleEngine.resolveStyleForComponent(
                ruleSet = blinkSheet.ruleSet,
                component = appRoot,
                tagName = "genericui:app"
            )
            expect(appResolved.opacity).toEqual(1f)

            val spanResolved = BlinkStyleEngine.resolveStyleForComponent(
                ruleSet = blinkSheet.ruleSet,
                component = childSpan,
                tagName = "span",
                viewportWidthPx = 1000
            )
            expect(spanResolved.opacity).toEqual(0.66f)

            val matched = BlinkStyleEngine.matchRulesForComponent(
                ruleSet = blinkSheet.ruleSet,
                component = childSpan,
                tagName = "span"
            )
            expect(matched.isNotEmpty()).toBe(true)

            // Descendant invalidation hook with hovered + focused + genericui:app dark
            val outCls = linkedSetOf<String>()
            val outIds = linkedSetOf<String>()
            val outTags = linkedSetOf<String>()
            CssStyleSheet.systemCollectDescendantInvalidationHook?.invoke(
                blinkSheet.styleSheet,
                parentBox,
                listOf("parent-box"),
                outCls,
                outIds,
                outTags
            )
            expect("child-box" in outCls).toBe(true)

            val outAppCls = linkedSetOf<String>()
            CssStyleSheet.systemCollectDescendantInvalidationHook?.invoke(
                blinkSheet.styleSheet,
                appRoot,
                listOf("bs-theme-dark"),
                outAppCls,
                linkedSetOf(),
                linkedSetOf()
            )

            // BlinkStyleBuilder custom property raw fallback (--w12-raw: foo !important)
            val customPropRule = CssRule(
                selector = ".custom-prop",
                declarations = mapOf("--w12-raw" to "hello !important", "--blank" to "   ")
            )
            val builtStyle = BlinkStyleBuilder.componentStyleFromRule(customPropRule)
            expect(builtStyle.customProperties["--w12-raw"]).toEqual(CssCustomPropertyValue.RawTokens("hello"))

            // BlinkCompiledRule toCompiledStyleRule hover/focus/enabled + default fromCompiledStyleRule
            val hoverRule = BlinkCompiledRule(
                selector = "a:hover",
                selectorAtoms = arrayOf(BlinkSelectorAtom(tagName = "a", pseudoStateMask = BlinkSelectorAtom.PSEUDO_HOVER)),
                properties = emptyArray(),
                specificity = 11
            ).toCompiledStyleRule()
            expect(hoverRule.pseudoClass).toEqual("hover")
            val focusRule = BlinkCompiledRule(
                selector = "a:focus",
                selectorAtoms = arrayOf(BlinkSelectorAtom(tagName = "a", pseudoStateMask = BlinkSelectorAtom.PSEUDO_FOCUS)),
                properties = emptyArray(),
                specificity = 11
            ).toCompiledStyleRule()
            expect(focusRule.pseudoClass).toEqual("focus")
            val enabledRule = BlinkCompiledRule(
                selector = "a:enabled",
                selectorAtoms = arrayOf(BlinkSelectorAtom(tagName = "a", pseudoStateMask = BlinkSelectorAtom.PSEUDO_ENABLED)),
                properties = emptyArray(),
                specificity = 11
            ).toCompiledStyleRule()
            expect(enabledRule.pseudoClass).toEqual("enabled")
            val fromDef = BlinkCompiledRule.fromCompiledStyleRule(hoverRule)
            expect(fromDef.sourceOrder).toEqual(0)
            expect(BlinkSelectorAtom(tagName = "a").toCompiledSegment().tagName).toEqual("a")

            // BlinkMatchedPropertiesCache default buildKey
            val cacheKey = BlinkMatchedPropertiesCache.buildKey(1, "div", null, setOf("a"), 0, 0, 1280)
            expect(cacheKey).toEqual("${BlinkMatchedPropertiesCache.epoch}|1|div||0|0|1280|a,")
        } finally {
            StyleSheetRegistry.clear()
            app.dispose()
        }
    }

    it("covers LayoutStyleSnapshot, BrowserLayoutEngine, SemanticSurfaceStyleResolver, StyledWidgetVisualController, and SystemInteractiveSurfaceSpec") {
        // LayoutStyleSnapshot remaining branches: row, hstack, whitespace in class string, signed float, 4-char non-grid/flex d-abcd, col-zz-6, 1-val margin, flex properties, explicitBounds
        val snap1 = LayoutStyleSnapshot.fromAttributesAndStyles(
            tagName = "button",
            classes = setOf("row hstack", "d-abcd", "col-zz-6"),
            attributes = mapOf("flexGrow" to "+1.5", "aspectRatio" to "1.5"),
            styleProps = mapOf(
                "flex-direction" to "row",
                "flex-wrap" to "nowrap",
                "justify-content" to "flex-start",
                "align-items" to "flex-start",
                "align-self" to "auto",
                "flex-basis" to "80px",
                "margin" to "6px",
                "overflow" to "bogus"
            ),
            explicitBounds = Rect(0, 0, 140, 44)
        )
        expect(snap1.flexGrow).toEqual(1.5f)
        expect(snap1.flexDirection).toEqual(FlexDirection.ROW)
        expect(snap1.flexWrap).toEqual(FlexWrap.NOWRAP)
        expect(snap1.justifyContent).toEqual(JustifyContent.START)
        expect(snap1.alignItems).toEqual(AlignItems.START)
        expect(snap1.alignSelf).toEqual(AlignSelf.AUTO)
        expect(snap1.flexBasis).toEqual(CssLength.px(80))
        expect(snap1.overflowX).toEqual(OverflowBehavior.VISIBLE)

        val snap2 = LayoutStyleSnapshot.fromAttributesAndStyles(
            tagName = "div",
            classes = setOf("row"),
            attributes = emptyMap(),
            styleProps = mapOf(
                "flex-direction" to "column",
                "flex-wrap" to "wrap",
                "justify-content" to "flex-end",
                "align-items" to "flex-end",
                "align-self" to "flex-start"
            )
        )
        expect(snap2.justifyContent).toEqual(JustifyContent.END)
        expect(snap2.alignItems).toEqual(AlignItems.END)
        expect(snap2.alignSelf).toEqual(AlignSelf.START)

        val snap3 = LayoutStyleSnapshot.fromAttributesAndStyles(
            tagName = "div",
            classes = setOf("hstack"),
            attributes = emptyMap(),
            styleProps = mapOf(
                "justify-content" to "center",
                "align-items" to "center",
                "align-self" to "flex-end"
            )
        )
        expect(snap3.justifyContent).toEqual(JustifyContent.CENTER)
        expect(snap3.alignItems).toEqual(AlignItems.CENTER)
        expect(snap3.alignSelf).toEqual(AlignSelf.END)

        val snap4 = LayoutStyleSnapshot.fromAttributesAndStyles(
            tagName = "div",
            classes = emptySet(),
            attributes = emptyMap(),
            styleProps = mapOf(
                "justify-content" to "space-between",
                "align-items" to "stretch",
                "align-self" to "stretch"
            )
        )
        expect(snap4.justifyContent).toEqual(JustifyContent.BETWEEN)
        expect(snap4.alignItems).toEqual(AlignItems.STRETCH)
        expect(snap4.alignSelf).toEqual(AlignSelf.STRETCH)

        val snap5 = LayoutStyleSnapshot.fromAttributesAndStyles(
            tagName = "div",
            classes = emptySet(),
            attributes = emptyMap(),
            styleProps = mapOf("justify-content" to "space-around")
        )
        expect(snap5.justifyContent).toEqual(JustifyContent.AROUND)

        // BrowserLayoutEngine missed branches:
        val engine = BrowserLayoutEngine(W12NodeAdapter(), W12Measurer())

        // 1. display = NONE
        val hiddenRoot = W12LayoutNode("div", LayoutStyleSnapshot(display = CssDisplay.NONE))
        expect(engine.computeLayout(hiddenRoot, Rect(0, 0, 200, 100)).borderBox.width).toEqual(0)

        // 2. TabContainer where tab has intrinsic width 0 -> defaultTabWidth
        val tabRoot = W12LayoutNode(
            "tabcontainer",
            LayoutStyleSnapshot(display = CssDisplay.BLOCK, width = CssLength.px(300), height = CssLength.px(200)),
            children = mutableListOf(
                W12LayoutNode("tab", LayoutStyleSnapshot(), intrinsicSize = Size(0, 0)),
                W12LayoutNode("div", LayoutStyleSnapshot())
            )
        )
        val tabBox = engine.computeLayout(tabRoot, Rect(0, 0, 300, 200))
        expect(tabBox.children[0].borderBox.width).toBeGreaterThan(0)

        // 3. Block margin: auto centering & margin-left: auto right alignment + block aspectRatio without height
        val blockAutoMargin = W12LayoutNode(
            "div",
            LayoutStyleSnapshot(display = CssDisplay.BLOCK, width = CssLength.px(200), aspectRatio = 2f),
            children = mutableListOf(
                W12LayoutNode("div", LayoutStyleSnapshot(width = CssLength.px(100), height = CssLength.px(20), marginLeft = CssLength.AUTO, marginRight = CssLength.AUTO)),
                W12LayoutNode("div", LayoutStyleSnapshot(width = CssLength.px(80), height = CssLength.px(20), marginLeft = CssLength.AUTO))
            )
        )
        val blockAutoBox = engine.computeLayout(blockAutoMargin, Rect(0, 0, 200, 300))
        expect(blockAutoBox.borderBox.height).toEqual(100)
        expect(blockAutoBox.children[0].borderBox.x).toEqual(50)
        expect(blockAutoBox.children[1].borderBox.x).toEqual(120)

        // 4. Flex column with aspectRatio + explicit height token, alignItems = START (prelimCrossSize == 0), flexBasis, non-stretch cross auto sizing, alignSelf START/BASELINE
        val flexCol = W12LayoutNode(
            "div",
            LayoutStyleSnapshot(
                display = CssDisplay.FLEX,
                flexDirection = FlexDirection.COLUMN,
                alignItems = AlignItems.START,
                width = CssLength.px(200),
                height = CssLength.px(100)
            ),
            children = mutableListOf(
                W12LayoutNode("div", LayoutStyleSnapshot(flexBasis = CssLength.px(40), alignSelf = AlignSelf.START), intrinsicSize = Size(50, 20)),
                W12LayoutNode("div", LayoutStyleSnapshot(width = CssLength.px(80), height = CssLength.px(60), aspectRatio = 2f, alignSelf = AlignSelf.BASELINE)),
                W12LayoutNode("div", LayoutStyleSnapshot(height = CssLength.px(50), aspectRatio = 2f))
            )
        )
        val flexColBox = engine.computeLayout(flexCol, Rect(0, 0, 200, 300))
        expect(flexColBox.children.size).toEqual(3)

        val flexRowAutoCross = W12LayoutNode(
            "div",
            LayoutStyleSnapshot(
                display = CssDisplay.FLEX,
                flexDirection = FlexDirection.ROW,
                alignItems = AlignItems.START,
                width = CssLength.px(200),
                height = CssLength.px(100)
            ),
            children = mutableListOf(
                W12LayoutNode("div", LayoutStyleSnapshot(alignSelf = AlignSelf.START), intrinsicSize = Size(50, 22))
            )
        )
        val flexRowAutoBox = engine.computeLayout(flexRowAutoCross, Rect(0, 0, 200, 100))
        expect(flexRowAutoBox.children[0].borderBox.height).toEqual(22)

        // 5. Absolute child with no top/left/layerAlignment -> fallback (containingBox.x + mar.left, containingBox.y + mar.top)
        //    and absolute child with aspectRatio & explicit width, no height
        val absRoot = W12LayoutNode(
            "div",
            LayoutStyleSnapshot(display = CssDisplay.BLOCK, width = CssLength.px(200), height = CssLength.px(200)),
            children = mutableListOf(
                W12LayoutNode("div", LayoutStyleSnapshot(position = CssPosition.ABSOLUTE, width = CssLength.px(60), aspectRatio = 2f, marginLeft = CssLength.px(10), marginTop = CssLength.px(12)))
            )
        )
        val absBox = engine.computeLayout(absRoot, Rect(0, 0, 200, 200))
        expect(absBox.children[0].borderBox.x).toEqual(10)
        expect(absBox.children[0].borderBox.y).toEqual(12)
        expect(absBox.children[0].borderBox.height).toEqual(30)

        // SemanticSurfaceStyleResolver: jumbotron & well without semantic type, card with non-pill radius, mixed-case trailing token
        val jumbo = SemanticSurfaceStyleResolver.resolveForTagAndClasses("div", setOf("Jumbotron"), null, darkTheme = false)
        expect(jumbo).toBeNotNull()
        val well = SemanticSurfaceStyleResolver.resolveForTagAndClasses("div", setOf("Well"), null, darkTheme = false)
        expect(well).toBeNotNull()
        val card = SemanticSurfaceStyleResolver.resolveForTagAndClasses("div", setOf("Card"), BootstrapStyleSnapshot(type = BootstrapType.PRIMARY), darkTheme = false)
        expect(card?.borderRadiusPx).toEqual(8f)
        val badge = SemanticSurfaceStyleResolver.resolveForTagAndClasses("div", setOf("Badge"), BootstrapStyleSnapshot(type = BootstrapType.PRIMARY), darkTheme = false)
        expect(badge?.borderRadiusPx).toEqual(6f)

        // StyledWidgetVisualController: sanitizeVisuals default args + active/hover/disabled setter change
        val visCtrl = StyledWidgetVisualController(allowsBootstrapTypeTint = true)
        val sanitized = visCtrl.sanitizeVisuals(StyledVisualSpec(opacity = 0.5f))
        expect(sanitized.opacity).toEqual(0.5f)
        visCtrl.hoverVisuals = StyledVisualSpec(opacity = 0.8f)
        expect(visCtrl.hoverVisuals?.opacity).toEqual(0.8f)

        // SystemInteractiveSurfaceSpec: dispatchBeforePresentFrame, contentFitMode attr, computePresentationRect(spec), zero-container rect
        var presentCalls = 0
        val surfSpec = SystemInteractiveSurfaceSpec(
            surfaceWidth = { 640 },
            surfaceHeight = { 480 },
            swapCount = { 1L },
            onBeforePresentFrame = { _, _ -> presentCalls++ },
            contentFitMode = { ObjectFit.CONTAIN }
        )
        val hookCalls = mutableListOf<Long>()
        val hook: (Long, Double?) -> Unit = { sw, _ -> hookCalls.add(sw) }
        surfSpec.registerBeforePresentHook(hook)
        surfSpec.dispatchBeforePresentFrame(-1L, null)
        surfSpec.dispatchBeforePresentFrame(1L, 16.0)
        surfSpec.dispatchBeforePresentFrame(1L, 16.0)
        expect(presentCalls).toEqual(1)
        expect(hookCalls).toEqual(listOf(1L))
        surfSpec.unregisterBeforePresentHook(hook)

        val attrs = mutableMapOf<String, Any?>()
        surfSpec.populateAttributes(attrs)
        expect(attrs["contentFitMode"]).toBeNotNull()

        val rectFromSpec = SystemInteractiveSurfaceSpec.computePresentationRect(320.0, 240.0, 640, 480, surfSpec)
        expect(rectFromSpec.dstW).toEqual(320.0)
        val emptyRect = SystemInteractiveSurfaceSpec.computePresentationRect(0.0, 0.0, 640, 480, surfSpec)
        expect(emptyRect.clippedDstW).toEqual(0)
    }
}
