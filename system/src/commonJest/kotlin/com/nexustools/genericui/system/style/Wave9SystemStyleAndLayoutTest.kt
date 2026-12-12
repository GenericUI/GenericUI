package com.nexustools.genericui.system.style

import com.nexustools.genericui.animation.Animator
import com.nexustools.genericui.component.layout.Container
import com.nexustools.genericui.component.layout.LayerAlignment
import com.nexustools.genericui.component.layout.LayoutBackendTarget
import com.nexustools.genericui.component.layout.styled.StyledContainer
import com.nexustools.genericui.component.surface.styled.StyledComponent
import com.nexustools.genericui.core.GenericUI
import com.nexustools.genericui.enums.bootstrap.AlignItems
import com.nexustools.genericui.enums.bootstrap.AlignSelf
import com.nexustools.genericui.enums.bootstrap.BootstrapType
import com.nexustools.genericui.enums.bootstrap.FlexDirection
import com.nexustools.genericui.enums.bootstrap.FlexWrap
import com.nexustools.genericui.enums.bootstrap.JustifyContent
import com.nexustools.genericui.enums.bootstrap.OverflowBehavior
import com.nexustools.genericui.enums.css.CalcOperator
import com.nexustools.genericui.enums.css.CssAnimationPlayState
import com.nexustools.genericui.enums.css.CssDisplay
import com.nexustools.genericui.enums.css.CssPosition
import com.nexustools.genericui.enums.css.CssUnit
import com.nexustools.genericui.geometry.EdgeInsets
import com.nexustools.genericui.geometry.Rect
import com.nexustools.genericui.geometry.Size
import com.nexustools.genericui.nativeimpl.system.DefaultAnimationNativeImpl
import com.nexustools.genericui.style.color.BootstrapColorPalette
import com.nexustools.genericui.style.color.RgbaColor
import com.nexustools.genericui.style.css.CalcExpression
import com.nexustools.genericui.style.css.CompiledSelectorSegment
import com.nexustools.genericui.style.css.CompiledStyleRule
import com.nexustools.genericui.style.css.ComponentStyle
import com.nexustools.genericui.style.css.ComputedStyle
import com.nexustools.genericui.style.css.CssAnimationSpec
import com.nexustools.genericui.style.css.CssCombinator
import com.nexustools.genericui.style.css.CssCustomPropertyValue
import com.nexustools.genericui.style.css.CssLength
import com.nexustools.genericui.style.css.CssProperty
import com.nexustools.genericui.style.css.CssStyleSheet
import com.nexustools.genericui.style.css.CssTransitionProperty
import com.nexustools.genericui.style.css.PrecompiledStyleSheet
import com.nexustools.genericui.style.css.StyleSheetRegistry
import com.nexustools.genericui.style.css.StyledVisualSpec
import com.nexustools.genericui.style.layout.BrowserLayoutEngine
import com.nexustools.genericui.style.layout.IntrinsicSizeMeasurer
import com.nexustools.genericui.style.layout.LayoutNodeAdapter
import com.nexustools.genericui.style.layout.LayoutStyleSnapshot
import com.nexustools.genericui.style.mapper.BootstrapStyleSnapshot
import com.nexustools.genericui.style.transition.CssTimingFunction
import com.nexustools.genericui.style.transition.CssTransitionSpec
import com.nexustools.knode.jest.dsl.JestSuite
import com.nexustools.knode.jest.dsl.JestSuiteNode
import com.nexustools.knode.jest.dsl.expect
import com.nexustools.knode.jest.dsl.jestSuite

private class Wave9AnimScheduler : DefaultAnimationNativeImpl()

private class Wave9LayoutNode(
    val tag: String,
    val style: LayoutStyleSnapshot,
    val intrinsicSize: Size = Size(40, 20),
    val children: MutableList<Wave9LayoutNode> = mutableListOf(),
    val autoHeightForWidth: ((Int) -> Int)? = null
)

private class Wave9NodeAdapter : LayoutNodeAdapter<Wave9LayoutNode> {
    override fun tagNameOf(node: Wave9LayoutNode): String = node.tag
    override fun childrenOf(node: Wave9LayoutNode): List<Wave9LayoutNode> = node.children
    override fun layoutStyleOf(
        node: Wave9LayoutNode,
        viewportWidthPx: Int,
        viewportHeightPx: Int
    ): LayoutStyleSnapshot = node.style
}

private class Wave9Measurer : IntrinsicSizeMeasurer<Wave9LayoutNode> {
    override fun measureIntrinsicSize(
        node: Wave9LayoutNode,
        availableWidthPx: Int,
        availableHeightPx: Int
    ): Size {
        val h = node.autoHeightForWidth?.invoke(availableWidthPx) ?: node.intrinsicSize.height
        return Size(node.intrinsicSize.width, h)
    }
}

@JestSuite
val wave9SystemStyleAndLayoutSuite: JestSuiteNode = jestSuite("Wave9SystemStyleAndLayoutTest") {
    lateinit var scheduler: Wave9AnimScheduler

    beforeEach {
        GenericUI.resetForTests()
        SystemCssAnimationController.clear()
        BlinkStyleEngine.clear()
        scheduler = Wave9AnimScheduler()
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

    it("covers BlinkStyleEngine matchRulesForComponent, dark/hover/focus invalidation hooks, and BlinkRuleBucketMap edges") {
        val rules = listOf(
            // ID bucket with media + multi-atom + themeFilter
            BlinkCompiledRule(
                selector = ".bs-theme-dark #target-box",
                selectorAtoms = arrayOf(
                    BlinkSelectorAtom(classes = arrayOf("bs-theme-dark")),
                    BlinkSelectorAtom(id = "target-box", combinatorToLeft = CssCombinator.DESCENDANT)
                ),
                properties = arrayOf(BlinkPropertyEntry(CssProperty.OPACITY, floatVal = 0.85f)),
                specificity = 110,
                mediaMinWidthPx = 600,
                themeFilter = BlinkCompiledRule.THEME_DARK_ONLY
            ),
            // Tag bucket with excludedIds and excludedTags and media
            BlinkCompiledRule(
                selector = "span:not(#skip-id):not(label)",
                selectorAtoms = arrayOf(
                    BlinkSelectorAtom(
                        tagName = "span",
                        excludedIds = arrayOf("skip-id"),
                        excludedTags = arrayOf("label")
                    )
                ),
                properties = arrayOf(BlinkPropertyEntry(CssProperty.OPACITY, floatVal = 0.7f)),
                specificity = 11,
                mediaMaxWidthPx = 1200
            ),
            // Universal descendant by ancestor class (.bs-theme-dark *)
            BlinkCompiledRule(
                selector = ".bs-theme-dark *",
                selectorAtoms = arrayOf(
                    BlinkSelectorAtom(classes = arrayOf("bs-theme-dark")),
                    BlinkSelectorAtom(tagName = "*", combinatorToLeft = CssCombinator.DESCENDANT)
                ),
                properties = arrayOf(BlinkPropertyEntry(CssProperty.OPACITY, floatVal = 0.92f)),
                specificity = 5,
                mediaMinWidthPx = 500
            ),
            // Direct universal
            BlinkCompiledRule(
                selector = "*",
                selectorAtoms = arrayOf(BlinkSelectorAtom(tagName = "*")),
                properties = arrayOf(BlinkPropertyEntry(CssProperty.OPACITY, floatVal = 0.99f)),
                specificity = 1
            ),
            // Descendant universal without ancestor class (otherDescendantUniversalBucket)
            BlinkCompiledRule(
                selector = "section *",
                selectorAtoms = arrayOf(
                    BlinkSelectorAtom(tagName = "section"),
                    BlinkSelectorAtom(tagName = "*", combinatorToLeft = CssCombinator.DESCENDANT)
                ),
                properties = arrayOf(BlinkPropertyEntry(CssProperty.OPACITY, floatVal = 0.6f)),
                specificity = 2,
                mediaMinWidthPx = 700
            ),
            // Descendant invalidation targeting tag + excluded classes + hover/focus
            BlinkCompiledRule(
                selector = ".anc:not(.off):hover:focus em",
                selectorAtoms = arrayOf(
                    BlinkSelectorAtom(
                        classes = arrayOf("anc"),
                        excludedClasses = arrayOf("off"),
                        pseudoStateMask = BlinkSelectorAtom.PSEUDO_HOVER or BlinkSelectorAtom.PSEUDO_FOCUS
                    ),
                    BlinkSelectorAtom(tagName = "em", combinatorToLeft = CssCombinator.DESCENDANT)
                ),
                properties = arrayOf(BlinkPropertyEntry(CssProperty.OPACITY, floatVal = 0.5f)),
                specificity = 31
            ),
            // Excluded hover + excluded focus ancestor
            BlinkCompiledRule(
                selector = ".anc2:not(:hover):not(:focus) strong",
                selectorAtoms = arrayOf(
                    BlinkSelectorAtom(
                        classes = arrayOf("anc2"),
                        excludedPseudoStateMask = BlinkSelectorAtom.PSEUDO_HOVER or BlinkSelectorAtom.PSEUDO_FOCUS
                    ),
                    BlinkSelectorAtom(tagName = "strong", combinatorToLeft = CssCombinator.DESCENDANT)
                ),
                properties = arrayOf(BlinkPropertyEntry(CssProperty.OPACITY, floatVal = 0.4f)),
                specificity = 31
            ),
            // Media query by ID subject, Tag subject, and ancestor ID universal
            BlinkCompiledRule(
                selector = "#media-id",
                selectorAtoms = arrayOf(BlinkSelectorAtom(id = "media-id")),
                properties = arrayOf(BlinkPropertyEntry(CssProperty.OPACITY, floatVal = 0.3f)),
                specificity = 100,
                mediaMinWidthPx = 900
            ),
            BlinkCompiledRule(
                selector = "article",
                selectorAtoms = arrayOf(BlinkSelectorAtom(tagName = "article")),
                properties = arrayOf(BlinkPropertyEntry(CssProperty.OPACITY, floatVal = 0.35f)),
                specificity = 1,
                mediaMinWidthPx = 900
            ),
            BlinkCompiledRule(
                selector = "#media-anc *",
                selectorAtoms = arrayOf(
                    BlinkSelectorAtom(id = "media-anc"),
                    BlinkSelectorAtom(tagName = "*", combinatorToLeft = CssCombinator.DESCENDANT)
                ),
                properties = arrayOf(BlinkPropertyEntry(CssProperty.OPACITY, floatVal = 0.38f)),
                specificity = 100,
                mediaMinWidthPx = 900
            )
        )
        val ruleSet = BlinkRuleBucketMap.fromRules(rules)
        val blinkSheet = object : BlinkStyleSheet() {
            override val name: String = "W9Blink"
            override val cssResourcePath: String = "w9/blink.css"
            override val ruleSet: BlinkRuleBucketMap = ruleSet
        }
        BlinkStyleEngine.registerStyleSheet(blinkSheet)

        val appRoot = Container("genericui:app", "app-root").apply {
            addClass("bs-theme-dark")
            addClass("anc")
            isFocused = true
        }
        val sectionWrap = Container("section", "sec")
        val targetBox = StyledComponent("target-box", "span").apply {
            id = "target-box"
        }
        val skippedBox = StyledComponent("skip", "span").apply {
            id = "skip-id"
        }
        sectionWrap.addChild(targetBox)
        sectionWrap.addChild(skippedBox)
        appRoot.addChild(sectionWrap)

        // matchRulesForComponent directly
        val matched = BlinkStyleEngine.matchRulesForComponent(
            ruleSet = ruleSet,
            component = targetBox,
            tagName = "span",
            viewportWidthPx = 1000,
            isDarkTheme = true
        )
        expect(matched.isNotEmpty()).toBe(true)
        expect(BlinkStyleEngine.matchRulesForComponent(BlinkRuleBucketMap.EMPTY, targetBox).isEmpty()).toBe(true)

        // resolveStyleForComponent with id, tag, universal, and bs-theme-dark ancestor
        val resolvedTarget = BlinkStyleEngine.resolveStyleForComponent(ruleSet, targetBox, "span", 1000)
        expect(resolvedTarget.opacity).toEqual(0.85f)
        val resolvedSkipped = BlinkStyleEngine.resolveStyleForComponent(ruleSet, skippedBox, "span", 1000)
        expect(resolvedSkipped.opacity).toEqual(0.92f)
        val resolvedApp = BlinkStyleEngine.resolveStyleForComponent(ruleSet, appRoot, "genericui:app", 1000)
        expect(resolvedApp.opacity).toEqual(0.99f)

        // systemCollectDescendantInvalidationHook with hover & focus & dark app root
        val outSubjTags = linkedSetOf<String>()
        CssStyleSheet.systemCollectDescendantInvalidationHook?.invoke(
            blinkSheet.styleSheet,
            appRoot,
            listOf("anc"),
            linkedSetOf(),
            linkedSetOf(),
            outSubjTags
        )

        // BlinkRuleBucketMap collectDescendantInvalidation branches (excludedClasses, hover/focus required & excluded, subj tag)
        val subjTags2 = linkedSetOf<String>()
        ruleSet.collectDescendantInvalidation(
            changedClasses = listOf("anc"),
            ancestorNormalizedTag = "div",
            ancestorId = null,
            ancestorClasses = setOf("anc", "off", "pseudo:hover", "pseudo:focus"),
            outSubjectClasses = linkedSetOf(),
            outSubjectIds = linkedSetOf(),
            outSubjectTags = subjTags2
        )
        expect("em" in subjTags2).toBe(false)

        ruleSet.collectDescendantInvalidation(
            changedClasses = listOf("anc"),
            ancestorNormalizedTag = "div",
            ancestorId = null,
            ancestorClasses = setOf("anc", "pseudo:hover", "pseudo:focus"),
            outSubjectClasses = linkedSetOf(),
            outSubjectIds = linkedSetOf(),
            outSubjectTags = subjTags2
        )
        expect("em" in subjTags2).toBe(true)

        // Missing hover or focus fails required pseudo check
        val subjTagsMissingPseudo = linkedSetOf<String>()
        ruleSet.collectDescendantInvalidation(
            changedClasses = listOf("anc"),
            ancestorNormalizedTag = "div",
            ancestorId = null,
            ancestorClasses = setOf("anc"),
            outSubjectClasses = linkedSetOf(),
            outSubjectIds = linkedSetOf(),
            outSubjectTags = subjTagsMissingPseudo
        )
        expect("em" in subjTagsMissingPseudo).toBe(false)

        // Excluded hover / focus
        val subjStrong = linkedSetOf<String>()
        ruleSet.collectDescendantInvalidation(
            changedClasses = listOf("anc2"),
            ancestorNormalizedTag = "div",
            ancestorId = null,
            ancestorClasses = setOf("anc2", "pseudo:hover"),
            outSubjectClasses = linkedSetOf(),
            outSubjectIds = linkedSetOf(),
            outSubjectTags = subjStrong
        )
        expect("strong" in subjStrong).toBe(false)
        ruleSet.collectDescendantInvalidation(
            changedClasses = listOf("anc2"),
            ancestorNormalizedTag = "div",
            ancestorId = null,
            ancestorClasses = setOf("anc2", "pseudo:focus"),
            outSubjectClasses = linkedSetOf(),
            outSubjectIds = linkedSetOf(),
            outSubjectTags = subjStrong
        )
        expect("strong" in subjStrong).toBe(false)
        ruleSet.collectDescendantInvalidation(
            changedClasses = listOf("anc2"),
            ancestorNormalizedTag = "div",
            ancestorId = null,
            ancestorClasses = setOf("anc2"),
            outSubjectClasses = linkedSetOf(),
            outSubjectIds = linkedSetOf(),
            outSubjectTags = subjStrong
        )
        expect("strong" in subjStrong).toBe(true)

        // collectMediaInvalidation across subject ID, subject tag, ancestor ID, and ancestor tag
        val mIds = linkedSetOf<String>()
        val mTags = linkedSetOf<String>()
        val mAncIds = linkedSetOf<String>()
        val mAncTags = linkedSetOf<String>()
        val mMode = ruleSet.collectMediaInvalidation(
            oldViewportWidthPx = 600,
            newViewportWidthPx = 1000,
            outSubjectClasses = linkedSetOf(),
            outSubjectIds = mIds,
            outSubjectTags = mTags,
            outAncestorClasses = linkedSetOf(),
            outAncestorIds = mAncIds,
            outAncestorTags = mAncTags
        )
        expect(mMode).toEqual(CssStyleSheet.DESCENDANT_INVALIDATION_TARGETED)
        expect("media-id" in mIds).toBe(true)
        expect("article" in mTags).toBe(true)
        expect("media-anc" in mAncIds).toBe(true)
        expect("section" in mAncTags).toBe(true)

        // onStyleSheetRegistered callback with BlinkStyleSheet & plain PrecompiledStyleSheet
        val plainPrecompiled = object : PrecompiledStyleSheet {
            override val name: String = "PlainPrecompiled"
            override val sourcePath: String = "plain.css"
            override val styleSheet: CssStyleSheet = CssStyleSheet()
            override val rawCss: String = ""
            override val compiledRules: List<CompiledStyleRule> = listOf(
                CompiledStyleRule(
                    selector = ".plain-item",
                    segments = CompiledSelectorSegment.parseChain(".plain-item"),
                    style = ComponentStyle().apply { opacity = 0.65f }
                )
            )
        }
        StyleSheetRegistry.onStyleSheetRegistered?.invoke(plainPrecompiled)
        val plainComp = StyledComponent("p").apply { addClass("plain-item") }
        expect(CssStyleSheet.systemStyleResolverHook?.invoke(plainPrecompiled.styleSheet, plainComp, "div", 1000)?.opacity).toEqual(0.65f)
    }

    it("covers StyledWidgetVisualController getters, setters, cache hit, and tint policy branches") {
        val ctrl = StyledWidgetVisualController(allowsBootstrapTypeTint = false)
        expect(ctrl.isCustomStyleEngine).toBe(false)
        ctrl.isCustomStyleEngine = true
        expect(ctrl.isCustomStyleEngine).toBe(true)
        expect(ctrl.allowsEffectiveBootstrapTypeTint()).toBe(true)
        ctrl.isCustomStyleEngine = false

        ctrl.componentTagName = "button"
        ctrl.componentClassPrefix = "btn"
        expect(ctrl.componentTagName).toEqual("button")
        expect(ctrl.componentClassPrefix).toEqual("btn")

        val btnCtrl = StyledWidgetVisualController(allowsBootstrapTypeTint = true)
        btnCtrl.componentTagName = "button"
        expect(btnCtrl.allowsEffectiveBootstrapTypeTint()).toBe(true)
        btnCtrl.componentTagName = "custom-widget"
        btnCtrl.componentClassPrefix = "custom-widget"
        expect(btnCtrl.allowsEffectiveBootstrapTypeTint()).toBe(false)
        expect(btnCtrl.allowsEffectiveBootstrapTypeTint(LayoutBackendTarget.WEB)).toBe(true)
        expect(btnCtrl.sanitizeBootstrapSnapshot(null)).toBeNull()
        val snap = BootstrapStyleSnapshot(
            type = BootstrapType.NONE,
            backgroundType = BootstrapType.PRIMARY,
            textColorType = BootstrapType.INFO,
            borderType = BootstrapType.WARNING
        )
        btnCtrl.bootstrapSnapshot = snap
        expect(btnCtrl.bootstrapSnapshot).toEqual(snap)
        expect(btnCtrl.sanitizeBootstrapSnapshot(snap, LayoutBackendTarget.WEB)).toEqual(snap)

        val bgPrimary = BootstrapColorPalette.resolveColor(BootstrapType.PRIMARY, darkMode = false)
        val fgInfo = BootstrapColorPalette.resolveColor(BootstrapType.INFO, darkMode = false)
        val borderWarn = BootstrapColorPalette.resolveColor(BootstrapType.WARNING, darkMode = false)
        btnCtrl.baseVisuals = StyledVisualSpec(backgroundColor = bgPrimary, textColor = fgInfo, borderColor = borderWarn)
        btnCtrl.hoverVisuals = StyledVisualSpec(opacity = 0.9f)
        btnCtrl.focusVisuals = StyledVisualSpec(borderWidthPx = 2f)
        btnCtrl.activeVisuals = StyledVisualSpec(opacity = 0.8f)
        btnCtrl.disabledVisuals = StyledVisualSpec(opacity = 0.4f)
        expect(btnCtrl.baseVisuals.backgroundColor).toBeNull()
        expect(btnCtrl.hoverVisuals?.opacity).toEqual(0.9f)
        expect(btnCtrl.focusVisuals?.borderWidthPx).toEqual(2f)
        expect(btnCtrl.activeVisuals?.opacity).toEqual(0.8f)
        expect(btnCtrl.disabledVisuals?.opacity).toEqual(0.4f)

        btnCtrl.hovered = true
        btnCtrl.focused = true
        btnCtrl.activePressed = true
        expect(btnCtrl.hovered).toBe(true)
        expect(btnCtrl.focused).toBe(true)
        expect(btnCtrl.activePressed).toBe(true)
        btnCtrl.lastComponentStyle = ComponentStyle()
        btnCtrl.lastComputedStyle = ComputedStyle()
        expect(btnCtrl.lastComponentStyle).toBeNotNull()
        expect(btnCtrl.lastComputedStyle).toBeNotNull()

        val first = btnCtrl.resolveCurrentVisuals(isDarkTheme = false, backendTarget = LayoutBackendTarget.SWING, animatedOpacity = 0.7f)
        val second = btnCtrl.resolveCurrentVisuals(isDarkTheme = false, backendTarget = LayoutBackendTarget.SWING, animatedOpacity = 0.7f)
        expect(first).toEqual(second)
    }

    it("covers LayoutStyleSnapshot.Companion responsive classes, margins, aspect ratios, transforms, and invalid float tokens") {
        val snap = LayoutStyleSnapshot.fromAttributesAndStyles(
            tagName = "div",
            classes = setOf(
                "d-inline", "d-inline-flex", "d-inline-block", "d-none",
                "col-sm", "col-md", "col-lg", "col-xl", "col-xxl", "col-unknown",
                "d-unknown-display"
            ),
            attributes = mapOf("gapPx" to "10", "aspectRatio" to "1.5"),
            styleProps = mapOf(
                "display" to "flex",
                "flex-direction" to "row-reverse",
                "flex-wrap" to "wrap-reverse",
                "justify-content" to "space-evenly",
                "align-items" to "baseline",
                "align-self" to "baseline",
                "padding" to "4px 8px",
                "margin" to "1px 2px 3px 4px",
                "overflow" to "scroll",
                "overflow-x" to "visible",
                "overflow-y" to "clip",
                "border" to "1px solid #000",
                "aspect-ratio" to "16 / 9",
                "transform" to "translate(10%, 20px) matrix(1, 0, 0, 1, 5, 6)",
                "flex-grow" to "+",
                "flex-shrink" to "1e+",
                "z-index" to "-"
            ),
            viewportWidthPx = 1500
        )
        expect(snap.display).toEqual(CssDisplay.NONE)
        expect(snap.overflowX).toEqual(OverflowBehavior.VISIBLE)
        expect(snap.overflowY).toEqual(OverflowBehavior.CLIP)
        expect(snap.flexDirection).toEqual(FlexDirection.ROW_REVERSE)
        expect(snap.flexWrap).toEqual(FlexWrap.WRAP_REVERSE)
        expect(snap.justifyContent).toEqual(JustifyContent.EVENLY)
        expect(snap.alignItems).toEqual(AlignItems.BASELINE)
        expect(snap.alignSelf).toEqual(AlignSelf.BASELINE)

        // Margin 1, 2, 3 value forms & aspect-ratio: auto & fromStyle d-none
        val snapM2 = LayoutStyleSnapshot.fromAttributesAndStyles(
            tagName = "div",
            classes = setOf("d-inline-block"),
            attributes = emptyMap(),
            styleProps = mapOf("margin" to "5px 10px", "aspect-ratio" to "auto")
        )
        expect(snapM2.display).toEqual(CssDisplay.INLINE_BLOCK)
        val snapM3 = LayoutStyleSnapshot.fromAttributesAndStyles(
            tagName = "div",
            classes = setOf("d-inline-flex"),
            attributes = emptyMap(),
            styleProps = mapOf("margin" to "5px 10px 15px", "flex-grow" to "12x", "flex-shrink" to "-")
        )
        expect(snapM3.display).toEqual(CssDisplay.INLINE_FLEX)

        val compDNone = StyledComponent("dnone").apply {
            addClass("d-none")
            setAttribute("gapPx", "6")
            style.setCustomProperty("--bs-aspect-ratio", CssCustomPropertyValue.Number(CssLength(50f, CssUnit.PERCENT)))
        }
        val fromComp = LayoutStyleSnapshot.fromComponent(compDNone)
        expect(fromComp.display).toEqual(CssDisplay.NONE)
        expect(fromComp.rowGapPx).toEqual(6)
    }

    it("covers SystemCssAnimationController transitions, playState toggle, composed keyframes, and BrowserLayoutEngine edges") {
        // 1. Disposed component cancels cleanly
        val disposedComp = StyledComponent("disp")
        disposedComp.dispose()
        expect(SystemCssAnimationController.onComputedStyleApplied(disposedComp, null, ComputedStyle(), null)).toBeNull()

        // 2. Transition target replacement + backgroundColor + CalcExpression.Literal + opacity transition
        val transComp = StyledComponent("trans")
        val calcLit = CssLength(value = 0f, unit = CssUnit.PX, calc = CalcExpression.Literal(CssLength.px(10)))
        val s1 = ComputedStyle(
            width = CssLength.px(50),
            opacity = 0.2f,
            backgroundColor = RgbaColor(10, 20, 30, 255),
            left = calcLit
        )
        val s2 = ComputedStyle(
            width = CssLength.px(150),
            opacity = 0.9f,
            backgroundColor = RgbaColor(110, 120, 130, 255),
            left = CssLength.px(40),
            transitions = listOf(
                CssTransitionSpec(CssTransitionProperty.All, CssLength.ms(200f), CssTimingFunction.LINEAR)
            )
        )
        val s3 = ComputedStyle(
            width = CssLength.px(250),
            opacity = 0.5f,
            backgroundColor = RgbaColor(210, 220, 230, 255),
            left = CssLength.px(60),
            transitions = listOf(
                CssTransitionSpec(CssTransitionProperty.All, CssLength.ms(200f), CssTimingFunction.LINEAR)
            )
        )
        transComp.applyComputedStyle(s1)
        transComp.applyComputedStyle(s2)
        Animator.advanceTimeBy(50.0)
        // Changing targets cancels prior transition tracks and starts new ones
        transComp.applyComputedStyle(s3)
        Animator.advanceTimeBy(100.0)
        Animator.flushAll()
        transComp.dispose()

        // 3. PlayState PAUSED -> RUNNING + composed sheet keyframes lookup
        val childKfSheet = CssStyleSheet.parse(
            """
            @keyframes fadeSlide {
                from { opacity: 0.1; }
                to { opacity: 0.9; }
            }
            """.trimIndent()
        )
        val parentComposed = CssStyleSheet.combineCascade(listOf(childKfSheet))
        val animComp = StyledComponent("anim-pause")
        val pausedStyle = ComputedStyle(
            opacity = 0.1f,
            animations = listOf(
                CssAnimationSpec(
                    name = "fadeSlide",
                    duration = CssLength.ms(100f),
                    playState = CssAnimationPlayState.PAUSED
                )
            )
        )
        val runningStyle = ComputedStyle(
            opacity = 0.1f,
            animations = listOf(
                CssAnimationSpec(
                    name = "fadeSlide",
                    duration = CssLength.ms(100f),
                    playState = CssAnimationPlayState.RUNNING
                )
            )
        )
        SystemCssAnimationController.onComputedStyleApplied(animComp, null, pausedStyle, parentComposed)
        SystemCssAnimationController.onComputedStyleApplied(animComp, pausedStyle, runningStyle, parentComposed)
        Animator.flushAll()
        animComp.dispose()

        // 4. BrowserLayoutEngine: FlexWrap.WRAP, row aspectRatio, autoRowChild shrink, tabcontainer/navbar, layerAlignment
        val engine = BrowserLayoutEngine(Wave9NodeAdapter(), Wave9Measurer())
        val wrapRow = Wave9LayoutNode(
            tag = "div",
            style = LayoutStyleSnapshot(
                display = CssDisplay.FLEX,
                flexDirection = FlexDirection.ROW,
                flexWrap = FlexWrap.WRAP,
                width = CssLength.px(120),
                height = CssLength.px(200),
                columnGapPx = 10,
                rowGapPx = 8
            ),
            children = mutableListOf(
                Wave9LayoutNode("div", LayoutStyleSnapshot(width = CssLength.px(80), height = CssLength.px(30))),
                Wave9LayoutNode("div", LayoutStyleSnapshot(width = CssLength.px(80), aspectRatio = 2f)),
                Wave9LayoutNode("div", LayoutStyleSnapshot(aspectRatio = 2f), intrinsicSize = Size(30, 20))
            )
        )
        val wrapBox = engine.computeLayout(wrapRow, Rect(0, 0, 400, 300))
        expect(wrapBox.children.size).toEqual(3)

        // Auto-sized row container shrinking row children + nested tabcontainer/navbar + intrinsic absolute child
        val autoRowOuter = Wave9LayoutNode(
            tag = "div",
            style = LayoutStyleSnapshot(display = CssDisplay.FLEX, flexDirection = FlexDirection.COLUMN),
            children = mutableListOf(
                Wave9LayoutNode(
                    tag = "div",
                    style = LayoutStyleSnapshot(
                        display = CssDisplay.FLEX,
                        flexDirection = FlexDirection.ROW,
                        flexWrap = FlexWrap.NOWRAP
                    ),
                    children = mutableListOf(
                        Wave9LayoutNode("tabcontainer", LayoutStyleSnapshot(flexShrink = 1f), intrinsicSize = Size(180, 40)),
                        Wave9LayoutNode("navbar", LayoutStyleSnapshot(flexShrink = 1f, aspectRatio = 3f), intrinsicSize = Size(200, 50))
                    )
                ),
                Wave9LayoutNode(
                    tag = "div",
                    style = LayoutStyleSnapshot(display = CssDisplay.BLOCK),
                    children = mutableListOf(
                        Wave9LayoutNode(
                            "div",
                            LayoutStyleSnapshot(position = CssPosition.ABSOLUTE, layerAlignment = LayerAlignment.TOP_START),
                            intrinsicSize = Size(24, 16)
                        )
                    )
                )
            )
        )
        val autoOutBox = engine.computeLayout(autoRowOuter, Rect(0, 0, 220, 300))
        expect(autoOutBox.children.size).toEqual(2)
    }
}
