package com.nexustools.genericui.system.style

import com.nexustools.genericui.component.composite.Composite
import com.nexustools.genericui.component.layout.LayoutBackendTarget
import com.nexustools.genericui.component.layout.styled.StyledContainer
import com.nexustools.genericui.component.surface.styled.StyledComponent
import com.nexustools.genericui.core.AbstractComponent
import com.nexustools.genericui.enums.bootstrap.AlignItems
import com.nexustools.genericui.enums.bootstrap.AlignSelf
import com.nexustools.genericui.enums.bootstrap.BootstrapType
import com.nexustools.genericui.enums.bootstrap.BorderRadiusStyle
import com.nexustools.genericui.enums.bootstrap.FlexDirection
import com.nexustools.genericui.enums.bootstrap.FlexWrap
import com.nexustools.genericui.enums.bootstrap.FontWeight
import com.nexustools.genericui.enums.bootstrap.JustifyContent
import com.nexustools.genericui.enums.bootstrap.OverflowBehavior
import com.nexustools.genericui.enums.bootstrap.TextAlignment
import com.nexustools.genericui.enums.bootstrap.TextOverflow
import com.nexustools.genericui.enums.bootstrap.TextTransform
import com.nexustools.genericui.enums.css.CssAlignContent
import com.nexustools.genericui.enums.css.CssBackgroundAttachment
import com.nexustools.genericui.enums.css.CssBackgroundClip
import com.nexustools.genericui.enums.css.CssBackgroundOrigin
import com.nexustools.genericui.enums.css.CssBackgroundRepeat
import com.nexustools.genericui.enums.css.CssBorderStyle
import com.nexustools.genericui.enums.css.CssBoxSizing
import com.nexustools.genericui.enums.css.CssClear
import com.nexustools.genericui.style.css.CssCombinator
import com.nexustools.genericui.enums.css.CssCursor
import com.nexustools.genericui.enums.css.CssDisplay
import com.nexustools.genericui.enums.css.CssFloat
import com.nexustools.genericui.enums.css.CssFontStyle
import com.nexustools.genericui.enums.css.CssPointerEvents
import com.nexustools.genericui.enums.css.CssPosition
import com.nexustools.genericui.enums.css.CssTextDecoration
import com.nexustools.genericui.enums.css.CssUserSelect
import com.nexustools.genericui.enums.css.CssVerticalAlign
import com.nexustools.genericui.enums.css.CssVisibility
import com.nexustools.genericui.enums.css.CssWhiteSpace
import com.nexustools.genericui.enums.css.CssWordBreak
import com.nexustools.genericui.enums.ui.ObjectFit
import com.nexustools.genericui.geometry.EdgeInsets
import com.nexustools.genericui.style.color.BootstrapColorPalette
import com.nexustools.genericui.style.color.RgbaColor
import com.nexustools.genericui.style.css.CompiledSelectorSegment
import com.nexustools.genericui.style.css.CompiledStyleRule
import com.nexustools.genericui.style.css.ComponentStyle
import com.nexustools.genericui.style.css.ComputedStyle
import com.nexustools.genericui.style.css.CssAnimationSpec
import com.nexustools.genericui.style.css.CssCornerRadii
import com.nexustools.genericui.style.css.CssCustomPropertyValue
import com.nexustools.genericui.style.css.CssEdgeLengths
import com.nexustools.genericui.style.css.CssFilter
import com.nexustools.genericui.style.css.CssFontFamily
import com.nexustools.genericui.style.css.CssLength
import com.nexustools.genericui.style.css.CssProperty
import com.nexustools.genericui.style.css.CssRule
import com.nexustools.genericui.style.css.CssShadow
import com.nexustools.genericui.style.css.CssShadowList
import com.nexustools.genericui.style.css.CssStyleSheet
import com.nexustools.genericui.style.css.CssTransform
import com.nexustools.genericui.style.css.CssTransformOp
import com.nexustools.genericui.style.css.CssTransitionProperty
import com.nexustools.genericui.style.css.PrecompiledStyleSheet
import com.nexustools.genericui.style.css.StyledVisualSpec
import com.nexustools.genericui.style.gradient.Gradient.LinearGradient
import com.nexustools.genericui.style.mapper.BootstrapStyleSnapshot
import com.nexustools.genericui.style.transition.CssTransitionSpec
import com.nexustools.genericui.system.SystemStorageKeyHelper
import com.nexustools.genericui.system.surface.SystemInteractiveSurfaceSpec
import com.nexustools.genericui.system.surface.SystemSurfaceHandleDescriptor
import com.nexustools.genericui.system.surface.SystemSurfaceWidgetHooks
import com.nexustools.knode.jest.dsl.JestSuite
import com.nexustools.knode.jest.dsl.JestSuiteNode
import com.nexustools.knode.jest.dsl.jestSuite

private class TestCompositeForBlink(child: AbstractComponent) : Composite("test-composite") {
    init {
        addCompositeChild(child)
    }
}

@JestSuite
val blinkStyleAndSurfaceDeepCoverageSuite: JestSuiteNode = jestSuite("BlinkStyleAndSurfaceDeepCoverageTest") {

    beforeEach {
        BlinkStyleEngine.clear()
        BlinkStyleEngine.ensureInstalled()
    }

    afterEach {
        BlinkStyleEngine.clear()
        SystemSurfaceWidgetHooks.createInteractiveSurfaceHandle = null
    }

    it("blinkStyleBuilderAppliesEveryPropertyEntryImportantFlagsCustomPropsAndPseudos") {
        val style = ComponentStyle()
        val grad = LinearGradient(90f, RgbaColor(10, 20, 30, 255), RgbaColor(40, 50, 60, 255))
        val edge = CssEdgeLengths.all(CssLength.px(6))
        val radii = CssCornerRadii.px(10f)
        val shadows = CssShadowList(listOf(CssShadow(CssLength.px(1), CssLength.px(2), CssLength.px(4))))
        val filter = CssFilter.blur(CssLength.px(3f))
        val tf = CssTransform(listOf(CssTransformOp.Scale(1.25f, 1.25f)))
        val transitions = listOf(CssTransitionSpec(CssTransitionProperty.All, CssLength.ms(150f)))
        val animations = CssAnimationSpec.parseList("pulse 300ms linear infinite")

        val entries = listOf(
            BlinkPropertyEntry(CssProperty.BACKGROUND_COLOR, colorVal = RgbaColor(1, 2, 3, 255)),
            BlinkPropertyEntry(CssProperty.BACKGROUND_IMAGE, gradientVal = grad),
            BlinkPropertyEntry(CssProperty.BACKGROUND_IMAGE, stringVal = "https://example.test/bg.png"),
            BlinkPropertyEntry(CssProperty.BACKGROUND_IMAGE), // null branch
            BlinkPropertyEntry(CssProperty.BACKGROUND_REPEAT, enumOrdinal = CssBackgroundRepeat.NO_REPEAT.ordinal),
            BlinkPropertyEntry(CssProperty.BACKGROUND_ATTACHMENT, enumOrdinal = CssBackgroundAttachment.FIXED.ordinal),
            BlinkPropertyEntry(CssProperty.BACKGROUND_CLIP, enumOrdinal = CssBackgroundClip.PADDING_BOX.ordinal),
            BlinkPropertyEntry(CssProperty.BACKGROUND_ORIGIN, enumOrdinal = CssBackgroundOrigin.CONTENT_BOX.ordinal),
            BlinkPropertyEntry(CssProperty.COLOR, colorVal = RgbaColor(200, 201, 202, 255)),
            BlinkPropertyEntry(CssProperty.ACCENT_COLOR, colorVal = RgbaColor(255, 0, 128, 255)),
            BlinkPropertyEntry(CssProperty.OPACITY, floatVal = 0.85f),
            BlinkPropertyEntry(CssProperty.DISPLAY, enumOrdinal = CssDisplay.FLEX.ordinal),
            BlinkPropertyEntry(CssProperty.VISIBILITY, enumOrdinal = CssVisibility.HIDDEN.ordinal),
            BlinkPropertyEntry(CssProperty.POSITION, enumOrdinal = CssPosition.ABSOLUTE.ordinal),
            BlinkPropertyEntry(CssProperty.TOP, lengthVal = CssLength.px(1)),
            BlinkPropertyEntry(CssProperty.RIGHT, lengthVal = CssLength.px(2)),
            BlinkPropertyEntry(CssProperty.BOTTOM, lengthVal = CssLength.px(3)),
            BlinkPropertyEntry(CssProperty.LEFT, lengthVal = CssLength.px(4)),
            BlinkPropertyEntry(CssProperty.WIDTH, lengthVal = CssLength.px(100)),
            BlinkPropertyEntry(CssProperty.HEIGHT, lengthVal = CssLength.px(50)),
            BlinkPropertyEntry(CssProperty.MIN_WIDTH, lengthVal = CssLength.px(20)),
            BlinkPropertyEntry(CssProperty.MIN_HEIGHT, lengthVal = CssLength.px(10)),
            BlinkPropertyEntry(CssProperty.MAX_WIDTH, lengthVal = CssLength.px(300)),
            BlinkPropertyEntry(CssProperty.MAX_HEIGHT, lengthVal = CssLength.px(200)),
            BlinkPropertyEntry(CssProperty.MARGIN, edgeLengthsVal = edge),
            BlinkPropertyEntry(CssProperty.MARGIN_TOP, lengthVal = CssLength.px(5)),
            BlinkPropertyEntry(CssProperty.MARGIN_RIGHT, lengthVal = CssLength.px(6)),
            BlinkPropertyEntry(CssProperty.MARGIN_BOTTOM, lengthVal = CssLength.px(7)),
            BlinkPropertyEntry(CssProperty.MARGIN_LEFT, lengthVal = CssLength.px(8)),
            BlinkPropertyEntry(CssProperty.PADDING, edgeLengthsVal = edge),
            BlinkPropertyEntry(CssProperty.PADDING_TOP, lengthVal = CssLength.px(9)),
            BlinkPropertyEntry(CssProperty.PADDING_RIGHT, lengthVal = CssLength.px(10)),
            BlinkPropertyEntry(CssProperty.PADDING_BOTTOM, lengthVal = CssLength.px(11)),
            BlinkPropertyEntry(CssProperty.PADDING_LEFT, lengthVal = CssLength.px(12)),
            BlinkPropertyEntry(CssProperty.BOX_SIZING, enumOrdinal = CssBoxSizing.CONTENT_BOX.ordinal),
            BlinkPropertyEntry(CssProperty.FLOAT, enumOrdinal = CssFloat.LEFT.ordinal),
            BlinkPropertyEntry(CssProperty.CLEAR, enumOrdinal = CssClear.BOTH.ordinal),
            BlinkPropertyEntry(CssProperty.BORDER_WIDTH, edgeLengthsVal = edge),
            BlinkPropertyEntry(CssProperty.BORDER_STYLE, enumOrdinal = CssBorderStyle.DASHED.ordinal),
            BlinkPropertyEntry(CssProperty.BORDER_COLOR, colorVal = RgbaColor(50, 60, 70, 255)),
            BlinkPropertyEntry(CssProperty.BORDER_RADIUS, cornerRadiiVal = radii),
            BlinkPropertyEntry(CssProperty.BOX_SHADOW, shadowListVal = shadows),
            BlinkPropertyEntry(CssProperty.TEXT_SHADOW, shadowListVal = shadows),
            BlinkPropertyEntry(CssProperty.FONT_FAMILY, fontFamilyVal = CssFontFamily(familyName = "Roboto")),
            BlinkPropertyEntry(CssProperty.FONT_SIZE, lengthVal = CssLength.px(15)),
            BlinkPropertyEntry(CssProperty.FONT_WEIGHT, enumOrdinal = FontWeight.BOLD.ordinal),
            BlinkPropertyEntry(CssProperty.FONT_WEIGHT, enumOrdinal = -1, intVal = 650),
            BlinkPropertyEntry(CssProperty.FONT_STYLE, enumOrdinal = CssFontStyle.ITALIC.ordinal),
            BlinkPropertyEntry(CssProperty.LINE_HEIGHT, lengthVal = CssLength.px(22)),
            BlinkPropertyEntry(CssProperty.LETTER_SPACING, lengthVal = CssLength.px(1)),
            BlinkPropertyEntry(CssProperty.TEXT_ALIGN, enumOrdinal = TextAlignment.CENTER.ordinal),
            BlinkPropertyEntry(CssProperty.TEXT_DECORATION, enumOrdinal = CssTextDecoration.UNDERLINE.ordinal),
            BlinkPropertyEntry(CssProperty.TEXT_TRANSFORM, enumOrdinal = TextTransform.UPPERCASE.ordinal),
            BlinkPropertyEntry(CssProperty.TEXT_OVERFLOW, enumOrdinal = TextOverflow.ELLIPSIS.ordinal),
            BlinkPropertyEntry(CssProperty.WHITE_SPACE, enumOrdinal = CssWhiteSpace.NOWRAP.ordinal),
            BlinkPropertyEntry(CssProperty.WORD_BREAK, enumOrdinal = CssWordBreak.BREAK_ALL.ordinal),
            BlinkPropertyEntry(CssProperty.VERTICAL_ALIGN, enumOrdinal = CssVerticalAlign.MIDDLE.ordinal),
            BlinkPropertyEntry(CssProperty.FLEX_DIRECTION, enumOrdinal = FlexDirection.ROW_REVERSE.ordinal),
            BlinkPropertyEntry(CssProperty.FLEX_WRAP, enumOrdinal = FlexWrap.WRAP.ordinal),
            BlinkPropertyEntry(CssProperty.JUSTIFY_CONTENT, enumOrdinal = JustifyContent.BETWEEN.ordinal),
            BlinkPropertyEntry(CssProperty.ALIGN_ITEMS, enumOrdinal = AlignItems.CENTER.ordinal),
            BlinkPropertyEntry(CssProperty.ALIGN_SELF, enumOrdinal = AlignSelf.END.ordinal),
            BlinkPropertyEntry(CssProperty.ALIGN_CONTENT, enumOrdinal = CssAlignContent.CENTER.ordinal),
            BlinkPropertyEntry(CssProperty.FLEX_GROW, floatVal = 2f),
            BlinkPropertyEntry(CssProperty.FLEX_SHRINK, floatVal = 0f),
            BlinkPropertyEntry(CssProperty.FLEX_BASIS, lengthVal = CssLength.px(80)),
            BlinkPropertyEntry(CssProperty.ORDER, intVal = 3),
            BlinkPropertyEntry(CssProperty.GAP, lengthVal = CssLength.px(8)),
            BlinkPropertyEntry(CssProperty.ROW_GAP, lengthVal = CssLength.px(10)),
            BlinkPropertyEntry(CssProperty.COLUMN_GAP, lengthVal = CssLength.px(12)),
            BlinkPropertyEntry(CssProperty.OVERFLOW, enumOrdinal = OverflowBehavior.HIDDEN.ordinal),
            BlinkPropertyEntry(CssProperty.OVERFLOW_X, enumOrdinal = OverflowBehavior.AUTO.ordinal),
            BlinkPropertyEntry(CssProperty.OVERFLOW_Y, enumOrdinal = OverflowBehavior.SCROLL.ordinal),
            BlinkPropertyEntry(CssProperty.CURSOR, enumOrdinal = CssCursor.POINTER.ordinal),
            BlinkPropertyEntry(CssProperty.POINTER_EVENTS, enumOrdinal = CssPointerEvents.NONE.ordinal),
            BlinkPropertyEntry(CssProperty.USER_SELECT, enumOrdinal = CssUserSelect.NONE.ordinal),
            BlinkPropertyEntry(CssProperty.OBJECT_FIT, enumOrdinal = ObjectFit.COVER.ordinal),
            BlinkPropertyEntry(CssProperty.ASPECT_RATIO, floatVal = 1.5f),
            BlinkPropertyEntry(CssProperty.Z_INDEX, intVal = 42),
            BlinkPropertyEntry(CssProperty.TRANSFORM, transformVal = tf),
            BlinkPropertyEntry(CssProperty.TRANSITION, transitionsVal = transitions),
            BlinkPropertyEntry(CssProperty.ANIMATION, animationsVal = animations),
            BlinkPropertyEntry(CssProperty.ANIMATION_NAME, stringVal = "pulse, slide"),
            BlinkPropertyEntry(CssProperty.ANIMATION_DURATION, stringVal = "200ms, 400ms"),
            BlinkPropertyEntry(CssProperty.ANIMATION_TIMING_FUNCTION, stringVal = "ease-in, linear"),
            BlinkPropertyEntry(CssProperty.ANIMATION_DELAY, stringVal = "50ms"),
            BlinkPropertyEntry(CssProperty.ANIMATION_ITERATION_COUNT, stringVal = "2, infinite"),
            BlinkPropertyEntry(CssProperty.ANIMATION_DIRECTION, stringVal = "alternate"),
            BlinkPropertyEntry(CssProperty.ANIMATION_FILL_MODE, stringVal = "forwards"),
            BlinkPropertyEntry(CssProperty.ANIMATION_PLAY_STATE, stringVal = "paused"),
            BlinkPropertyEntry(CssProperty.FILTER, filterVal = filter),
            BlinkPropertyEntry(CssProperty.BACKDROP_FILTER, filterVal = filter)
        )
        for (e in entries) {
            BlinkStyleBuilder.applyPropertyEntry(style, e)
        }
        expect(style.color).toEqual(RgbaColor(200, 201, 202, 255))
        expect(style.accentColor).toEqual(RgbaColor(255, 0, 128, 255))
        expect(style.width).toEqual(CssLength.px(100))
        expect(style.fontWeightNumeric).toEqual(650)
        expect(style.zIndex).toEqual(42)
        expect(style.animationNames).toEqual(listOf("pulse", "slide"))
        expect(style.filter).toEqual(filter)

        // Important protection + applySingleProperty
        BlinkStyleBuilder.applyPropertyEntry(style, BlinkPropertyEntry(CssProperty.OPACITY, important = true, floatVal = 0.5f))
        BlinkStyleBuilder.applyPropertyEntry(style, BlinkPropertyEntry(CssProperty.OPACITY, important = false, floatVal = 0.9f))
        expect(style.opacity).toEqual(0.5f)
        val singleApplied = BlinkStyleBuilder.applySingleProperty(CssProperty.OPACITY, ComputedStyle.EMPTY, null, style)
        expect(singleApplied.opacity).toEqual(0.5f)

        // componentStyleFromRule with custom properties & !important
        val rawRule = CssRule(
            selector = ".card",
            declarations = mapOf(
                "opacity" to "0.75 !important",
                "--custom-token" to "42px !important",
                "--raw-token" to "foo bar !important"
            )
        )
        val ruleStyle = BlinkStyleBuilder.componentStyleFromRule(rawRule)
        expect(ruleStyle.opacity).toEqual(0.75f)
        expect(ruleStyle.isImportant(CssProperty.OPACITY)).toBe(true)
        expect(ruleStyle.customProperties["--custom-token"]).toEqual(CssCustomPropertyValue.Number(CssLength.px(42)))
        expect(ruleStyle.customProperties["--raw-token"]).toEqual(CssCustomPropertyValue.RawTokens("foo bar"))

        // buildComputedStyleFromRules covering :active, :disabled, :checked
        val activeRule = BlinkCompiledRule(
            selector = ".btn:active",
            selectorAtoms = arrayOf(BlinkSelectorAtom(classes = arrayOf("btn"), pseudoStateMask = BlinkSelectorAtom.PSEUDO_ACTIVE)),
            properties = arrayOf(BlinkPropertyEntry(CssProperty.OPACITY, floatVal = 0.7f)),
            specificity = 20
        )
        val disabledRule = BlinkCompiledRule(
            selector = ".btn:disabled",
            selectorAtoms = arrayOf(BlinkSelectorAtom(classes = arrayOf("btn"), pseudoStateMask = BlinkSelectorAtom.PSEUDO_DISABLED)),
            properties = arrayOf(BlinkPropertyEntry(CssProperty.OPACITY, floatVal = 0.4f)),
            specificity = 20
        )
        val checkedRule = BlinkCompiledRule(
            selector = ".btn:checked",
            selectorAtoms = arrayOf(BlinkSelectorAtom(classes = arrayOf("btn"), pseudoStateMask = BlinkSelectorAtom.PSEUDO_CHECKED)),
            properties = arrayOf(BlinkPropertyEntry(CssProperty.OPACITY, floatVal = 0.9f)),
            specificity = 20
        )
        val computedPseudos = BlinkStyleBuilder.buildComputedStyleFromRules(listOf(activeRule, disabledRule, checkedRule))
        expect(computedPseudos.activeStyle?.opacity).toEqual(0.7f)
        expect(computedPseudos.disabledStyle?.opacity).toEqual(0.4f)
        expect(computedPseudos.checkedStyle?.opacity).toEqual(0.9f)

        // BlinkCompiledRule.toCompiledStyleRule & BlinkSelectorAtom.toCompiledSegment / fromCompiledSegment
        expect(activeRule.toCompiledStyleRule().pseudoClass).toEqual("active")
        expect(disabledRule.toCompiledStyleRule().pseudoClass).toEqual("disabled")
        expect(checkedRule.toCompiledStyleRule().pseudoClass).toEqual("checked")
        val seg = CompiledSelectorSegment(
            tagName = "div",
            classes = setOf("a"),
            pseudoClasses = setOf("not(.b)", "not(#x)", "not(span)", "not(:hover)")
        )
        val atomFromNot = BlinkSelectorAtom.fromCompiledSegment(seg)
        expect("b" in atomFromNot.excludedClasses).toBe(true)
        expect("x" in atomFromNot.excludedIds).toBe(true)
        expect("span" in atomFromNot.normalizedExcludedTags).toBe(true)
        expect((atomFromNot.excludedPseudoStateMask and BlinkSelectorAtom.PSEUDO_HOVER) != 0).toBe(true)
        expect(atomFromNot.toCompiledSegment(CssCombinator.CHILD).combinatorToNext).toEqual(CssCombinator.CHILD)
    }

    it("blinkRuleBucketMapBlinkStyleSheetAndBlinkStyleEngineHooksComposedSheetsAndTree") {
        // BlinkStyleSheet.fromPrecompiled + rawCss + composedSheets + BlinkStyleEngine.resolveTree
        val precompiled = object : PrecompiledStyleSheet {
            override val name: String = "RawPre"
            override val cssResourcePath: String = "raw.css"
            override val rawCss: String = ".box { opacity: 0.8; }"
            override val compiledRules: List<CompiledStyleRule> = listOf(
                CompiledStyleRule(
                    selector = "#root-id > .child",
                    segments = listOf(
                        CompiledSelectorSegment(id = "root-id", combinatorToNext = CssCombinator.CHILD),
                        CompiledSelectorSegment(classes = setOf("child"))
                    ),
                    style = ComponentStyle().apply { opacity = 0.65f },
                    specificity = 110
                )
            )
            override val styleSheet: CssStyleSheet = CssStyleSheet(rules = compiledRules.map {
                CssRule(it.selector, mapOf("opacity" to "0.65"))
            })
        }
        val wrapped = BlinkStyleSheet.fromPrecompiled(precompiled)
        expect(wrapped.rawCss).toEqual("")
        expect(wrapped.compiledRules.size).toEqual(1)
        expect(BlinkStyleSheet.fromPrecompiled(wrapped) === wrapped).toBe(true)

        // Composed CssStyleSheet with both a BlinkStyleSheet-backed child and a raw CssRule child
        val rawChildSheet = CssStyleSheet(
            rules = listOf(
                CssRule(
                    selector = "div.raw-child:not(#blocked):not(span)",
                    declarations = mapOf("opacity" to "0.55")
                )
            )
        )
        val composedSheet = CssStyleSheet.combineCascade(listOf(wrapped.styleSheet, rawChildSheet))

        // Register a BlinkStyleSheet with focus/hover/media rules
        val complexRules = listOf(
            BlinkCompiledRule(
                selector = ".focus-anc:focus:not(.muted) .target",
                selectorAtoms = arrayOf(
                    BlinkSelectorAtom(
                        classes = arrayOf("focus-anc"),
                        excludedClasses = arrayOf("muted"),
                        pseudoStateMask = BlinkSelectorAtom.PSEUDO_FOCUS
                    ),
                    BlinkSelectorAtom(classes = arrayOf("target"), combinatorToLeft = CssCombinator.DESCENDANT)
                ),
                properties = arrayOf(BlinkPropertyEntry(CssProperty.OPACITY, floatVal = 0.77f)),
                specificity = 40
            ),
            BlinkCompiledRule(
                selector = ".bs-theme-dark *",
                selectorAtoms = arrayOf(
                    BlinkSelectorAtom(classes = arrayOf("bs-theme-dark")),
                    BlinkSelectorAtom(tagName = "*", combinatorToLeft = CssCombinator.DESCENDANT)
                ),
                properties = arrayOf(BlinkPropertyEntry(CssProperty.Z_INDEX, intVal = 7)),
                specificity = 10
            ),
            BlinkCompiledRule(
                selector = ".media-anc *",
                selectorAtoms = arrayOf(
                    BlinkSelectorAtom(classes = arrayOf("media-anc")),
                    BlinkSelectorAtom(tagName = "*", combinatorToLeft = CssCombinator.DESCENDANT)
                ),
                properties = arrayOf(BlinkPropertyEntry(CssProperty.OPACITY, floatVal = 0.9f)),
                specificity = 10,
                mediaMinWidthPx = 800
            )
        )
        val complexBlinkSheet = object : BlinkStyleSheet() {
            override val name: String = "ComplexBlink"
            override val cssResourcePath: String = "complex.css"
            override val ruleSet: BlinkRuleBucketMap = BlinkRuleBucketMap.fromRules(complexRules)
        }
        BlinkStyleEngine.registerStyleSheet(complexBlinkSheet)

        // Test collectDescendantInvalidation with focus, excluded classes, and media invalidation
        val subjClasses = linkedSetOf<String>()
        val modeFocus = complexBlinkSheet.ruleSet.collectDescendantInvalidation(
            changedClasses = listOf("pseudo:focus"),
            ancestorNormalizedTag = "div",
            ancestorId = null,
            ancestorClasses = setOf("focus-anc", "pseudo:focus"),
            outSubjectClasses = subjClasses,
            outSubjectIds = linkedSetOf(),
            outSubjectTags = linkedSetOf()
        )
        expect(modeFocus).toEqual(CssStyleSheet.DESCENDANT_INVALIDATION_TARGETED)
        expect("target" in subjClasses).toBe(true)

        val ancClassesOut = linkedSetOf<String>()
        val mediaMode = complexBlinkSheet.ruleSet.collectMediaInvalidation(
            oldViewportWidthPx = 600,
            newViewportWidthPx = 1000,
            outSubjectClasses = linkedSetOf(),
            outSubjectIds = linkedSetOf(),
            outSubjectTags = linkedSetOf(),
            outAncestorClasses = ancClassesOut
        )
        expect(mediaMode).toEqual(CssStyleSheet.DESCENDANT_INVALIDATION_TARGETED)
        expect("media-anc" in ancClassesOut).toBe(true)
        expect(
            complexBlinkSheet.ruleSet.collectMediaInvalidation(
                oldViewportWidthPx = 600,
                newViewportWidthPx = 600,
                outSubjectClasses = linkedSetOf(),
                outSubjectIds = linkedSetOf(),
                outSubjectTags = linkedSetOf()
            )
        ).toEqual(CssStyleSheet.DESCENDANT_INVALIDATION_NONE)

        // Hooks on CssStyleSheet for composedSheet & complexBlinkSheet
        val root = StyledContainer().apply {
            id = "root-id"
            addClass("focus-anc")
        }
        val child = StyledComponent("child", "div").apply {
            addClass("child")
            addClass("raw-child")
            addClass("target")
        }
        val compositeChild = StyledComponent().apply { addClass("target") }
        val comp = TestCompositeForBlink(compositeChild)
        root.addChild(child)
        root.addChild(comp)

        val composedStyle = CssStyleSheet.systemStyleResolverHook?.invoke(composedSheet, child, "div", 1024)
        expect(composedStyle?.opacity).toEqual(0.55f)

        val descOutClasses = linkedSetOf<String>()
        CssStyleSheet.systemCollectDescendantInvalidationHook?.invoke(
            complexBlinkSheet.styleSheet,
            root,
            listOf("pseudo:focus"),
            descOutClasses,
            linkedSetOf(),
            linkedSetOf()
        )
        expect("target" in descOutClasses).toBe(true)

        val mediaHookOutAnc = linkedSetOf<String>()
        CssStyleSheet.systemCollectMediaInvalidationHook?.invoke(
            complexBlinkSheet.styleSheet,
            600,
            1000,
            linkedSetOf(),
            linkedSetOf(),
            linkedSetOf(),
            mediaHookOutAnc,
            linkedSetOf(),
            linkedSetOf()
        )
        expect("media-anc" in mediaHookOutAnc).toBe(true)

        // BlinkStyleEngine.resolveTree cascades through AbstractContainer and Composite
        child.style.zIndex = 99
        BlinkStyleEngine.resolveTree(root, viewportWidthPx = 1024)
        expect(child.computedStyle?.zIndex).toEqual(99)
        expect(compositeChild.computedStyle?.opacity).toEqual(1f)
        expect(BlinkMatchedPropertiesCache.size > 0).toBe(true)
        val cacheKey = BlinkMatchedPropertiesCache.buildKey(1, "div", null, setOf("a"), 0, 0, 0, "anc>")
        expect(cacheKey.endsWith("|anc>")).toBe(true)
    }

    it("coversSemanticSurfacePaintSpecStyledWidgetVisualControllerAndSurfaceHooks") {
        val paintSpec = SemanticSurfacePaintSpec(
            backgroundColor = RgbaColor(10, 20, 30, 255),
            borderColor = RgbaColor(40, 50, 60, 255),
            borderWidthPx = 2f,
            borderStyle = CssBorderStyle.SOLID,
            borderRadiusPx = 8f,
            textColor = RgbaColor(240, 240, 240, 255),
            padding = EdgeInsets.all(12),
            shadowColor = RgbaColor(0, 0, 0, 80),
            shadowBlurPx = 6f,
            elevated = true
        )
        val withPad = paintSpec.toStyledVisualSpec(includePadding = true)
        val withoutPad = paintSpec.toStyledVisualSpec(includePadding = false)
        expect(withPad.padding).toEqual(EdgeInsets.all(12))
        expect(withoutPad.padding).toBeNull()
        expect(withoutPad.boxShadowBlurPx).toEqual(6f)

        // Toast & ListGroupItem without semantic type + Badge with borderType + uppercase/spaced tokens
        val neutralToast = SemanticSurfaceStyleResolver.resolveForTagAndClasses(
            tagName = "Toast",
            classTokens = setOf(" TOAST "),
            snapshot = BootstrapStyleSnapshot(),
            darkTheme = false
        )
        expect(neutralToast).toBeNotNull()
        val listItem = SemanticSurfaceStyleResolver.resolveForTagAndClasses(
            tagName = "div",
            classTokens = setOf("list-group-item"),
            snapshot = BootstrapStyleSnapshot(borderRadius = BorderRadiusStyle.CIRCLE),
            darkTheme = true
        )
        expect(listItem?.borderRadiusPx).toEqual(999f)

        // StyledWidgetVisualController property setters, sanitization of outline text & border clearWidth
        val ctrl = StyledWidgetVisualController(allowsBootstrapTypeTint = false)
        ctrl.componentTagName = "div"
        ctrl.componentClassPrefix = "custom"
        ctrl.isCustomStyleEngine = false
        expect(ctrl.allowsEffectiveBootstrapTypeTint(LayoutBackendTarget.WEB)).toBe(true)
        expect(ctrl.allowsEffectiveBootstrapTypeTint(LayoutBackendTarget.SWING)).toBe(false)

        val danger = BootstrapColorPalette.resolveColor(BootstrapType.DANGER, darkMode = false)
        ctrl.bootstrapSnapshot = BootstrapStyleSnapshot(type = BootstrapType.DANGER, outline = true)
        ctrl.baseVisuals = StyledVisualSpec(
            textColor = danger,
            borderColor = danger,
            borderWidthPx = 1f,
            borderStyle = CssBorderStyle.SOLID
        )
        val sanitized = ctrl.resolveCurrentVisuals(isDarkTheme = false, backendTarget = LayoutBackendTarget.SWING)
        expect(sanitized.textColor).toBeNull()
        expect(sanitized.borderColor).toBeNull()
        expect(sanitized.borderWidthPx).toBeNull()
        // Cache hit on second call with identical args
        val cached = ctrl.resolveCurrentVisuals(isDarkTheme = false, backendTarget = LayoutBackendTarget.SWING)
        expect(cached).toEqual(sanitized)

        // SystemSurfaceWidgetHooks & SystemInteractiveSurfaceSpec remaining branches
        SystemSurfaceWidgetHooks.createInteractiveSurfaceHandle = { role ->
            SystemSurfaceHandleDescriptor(handle = "h:$role", apiName = role)
        }
        val desc = SystemSurfaceWidgetHooks.createInteractiveSurfaceHandle?.invoke("video")
        expect(desc?.apiName).toEqual("video")

        val dynamicSpec = SystemInteractiveSurfaceSpec(
            surfaceWidth = { 320 },
            surfaceHeight = { 180 },
            swapCount = { 2L },
            contentAspectRatio = { 4f / 3f },
            resizeSurface = { _, _ -> }
        )
        expect(dynamicSpec.resolveContentAspectRatio(100, 100)).toEqual(4f / 3f)
        val attrs = linkedMapOf<String, Any?>()
        dynamicSpec.populateAttributes(attrs)
        expect(attrs["resizeSurface"]).toBeNotNull()
        expect(attrs["captureBgra"]).toBeNull()
        val rectScaleDown = SystemInteractiveSurfaceSpec.computePresentationRect(
            containerW = 200.0,
            containerH = 200.0,
            srcW = 100,
            srcH = 50,
            aspectRatio = 2f,
            fitMode = ObjectFit.SCALE_DOWN
        )
        expect(rectScaleDown.clippedDstW).toEqual(100)
        expect(rectScaleDown.clippedDstH).toEqual(50)
        val rectZero = SystemInteractiveSurfaceSpec.computePresentationRect(
            containerW = 0.0,
            containerH = 100.0,
            srcW = 100,
            srcH = 50,
            aspectRatio = -1f,
            fitMode = ObjectFit.CONTAIN
        )
        expect(rectZero.clippedDstW).toEqual(0)

        // SystemStorageKeyHelper
        expect(SystemStorageKeyHelper.normalizePath("  ")).toEqual("")
        expect(SystemStorageKeyHelper.validateRelativePath("a/./b/c")).toEqual("a/b/c")
    }
}
