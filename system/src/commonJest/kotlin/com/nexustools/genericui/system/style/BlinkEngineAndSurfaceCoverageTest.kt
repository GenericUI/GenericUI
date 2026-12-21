package com.nexustools.genericui.system.style

import com.nexustools.genericui.component.action.Button
import com.nexustools.genericui.component.layout.Container
import com.nexustools.genericui.enums.bootstrap.BootstrapType
import com.nexustools.genericui.enums.bootstrap.BorderRadiusStyle
import com.nexustools.genericui.enums.bootstrap.FontWeight
import com.nexustools.genericui.enums.css.CssDisplay
import com.nexustools.genericui.enums.system.BackendTarget
import com.nexustools.genericui.style.color.RgbaColor
import com.nexustools.genericui.style.css.BackendStyleMask
import com.nexustools.genericui.style.css.ComponentStyle
import com.nexustools.genericui.style.css.CssCombinator
import com.nexustools.genericui.style.css.CssLength
import com.nexustools.genericui.style.css.CssProperty
import com.nexustools.genericui.style.css.CssStyleSheet
import com.nexustools.genericui.style.gradient.Gradient.LinearGradient
import com.nexustools.genericui.style.mapper.BootstrapStyleSnapshot
import com.nexustools.knode.jest.dsl.JestSuite
import com.nexustools.knode.jest.dsl.JestSuiteNode
import com.nexustools.knode.jest.dsl.jestSuite

@JestSuite
val blinkEngineAndSurfaceCoverageSuite: JestSuiteNode = jestSuite("BlinkEngineAndSurfaceCoverageTest") {

    it("SemanticSurfaceStyleResolver resolves card, alert, banner, toast, list-group, jumbotron, well, badge, mdi, and contrast fallbacks") {
        // Plain container tags without semantic tokens return null
        expect(SemanticSurfaceStyleResolver.resolveForTagAndClasses("div", emptySet(), null, false)).toBeNull()
        expect(SemanticSurfaceStyleResolver.resolveForTagAndClasses("genericui:container", emptySet(), null, true)).toBeNull()

        val radiusStyles = listOf(
            BorderRadiusStyle.NONE to 0f,
            BorderRadiusStyle.SMALL to 4f,
            BorderRadiusStyle.MEDIUM to 6f,
            BorderRadiusStyle.LARGE to 8f,
            BorderRadiusStyle.EXTRA_LARGE to 12f,
            BorderRadiusStyle.XXL to 16f,
            BorderRadiusStyle.PILL to 999f
        )

        val tagsAndClasses = listOf(
            "card" to emptySet(),
            "alert" to emptySet(),
            "banner" to emptySet(),
            "toast" to emptySet(),
            "div" to setOf("list-group-item", "active"),
            "list-group-item" to emptySet(),
            "list-group" to emptySet(),
            "jumbotron" to emptySet(),
            "well" to emptySet(),
            "badge" to setOf("rounded-pill"),
            "mdi-window" to setOf("active"),
            "mdi-window" to emptySet(),
            "mdi-desktop" to emptySet(),
            "div" to setOf("mdi-desktop-surface")
        )

        for (dark in listOf(false, true)) {
            for ((tag, tokens) in tagsAndClasses) {
                val spec = SemanticSurfaceStyleResolver.resolveForTagAndClasses(
                    tagName = tag,
                    classTokens = tokens,
                    snapshot = BootstrapStyleSnapshot(
                        type = BootstrapType.INFO,
                        borderType = BootstrapType.PRIMARY,
                        textColorType = BootstrapType.SECONDARY,
                        borderRadius = BorderRadiusStyle.LARGE
                    ),
                    darkTheme = dark
                )
                expect(spec).toBeNotNull()
                expect((spec!!.borderRadiusPx ?: 0f) > 0f).toBe(true)
            }
        }

        for ((radiusStyle, expectedPx) in radiusStyles) {
            val card = SemanticSurfaceStyleResolver.resolveForTagAndClasses(
                tagName = "card",
                classTokens = emptySet(),
                snapshot = BootstrapStyleSnapshot(borderRadius = radiusStyle),
                darkTheme = false
            )
            expect(card).toBeNotNull()
            expect(card!!.borderRadiusPx).toEqual(expectedPx)
        }

        // Low-contrast preferred text switches cleanly to readable light/dark fallback
        val darkOnLightBg = SemanticSurfaceStyleResolver.ensureReadableTextOn(
            preferred = RgbaColor(235, 235, 235, 255),
            background = RgbaColor(245, 245, 245, 255)
        )
        expect(darkOnLightBg.r < 60).toBe(true)

        val lightOnDarkBg = SemanticSurfaceStyleResolver.ensureReadableTextOn(
            preferred = RgbaColor(30, 30, 30, 255),
            background = RgbaColor(20, 20, 20, 255)
        )
        expect(lightOnDarkBg.r > 200).toBe(true)
    }

    it("BlinkRuleBucketMap partitions buckets, invalidates descendants and media rules, and matches theme filters") {
        val ruleId = BlinkCompiledRule(
            selector = ".root.expanded #target-id",
            selectorAtoms = arrayOf(
                BlinkSelectorAtom(tagName = "div", classes = arrayOf("root", "expanded")),
                BlinkSelectorAtom(id = "target-id", combinatorToLeft = CssCombinator.DESCENDANT)
            ),
            properties = arrayOf(BlinkPropertyEntry(CssProperty.OPACITY, floatVal = 0.7f)),
            specificity = 120,
            mediaMinWidthPx = 768,
            themeFilter = BlinkCompiledRule.THEME_DARK_ONLY
        )
        val ruleCls = BlinkCompiledRule(
            selector = ".hover-parent:hover .child-cls",
            selectorAtoms = arrayOf(
                BlinkSelectorAtom(classes = arrayOf("hover-parent"), pseudoStateMask = BlinkSelectorAtom.PSEUDO_HOVER),
                BlinkSelectorAtom(classes = arrayOf("child-cls"), combinatorToLeft = CssCombinator.DESCENDANT)
            ),
            properties = arrayOf(BlinkPropertyEntry(CssProperty.DISPLAY, enumOrdinal = CssDisplay.FLEX.ordinal)),
            specificity = 30,
            mediaMaxWidthPx = 1024,
            themeFilter = BlinkCompiledRule.THEME_LIGHT_ONLY
        )
        val ruleUniversalDesc = BlinkCompiledRule(
            selector = ".theme-wrap *",
            selectorAtoms = arrayOf(
                BlinkSelectorAtom(classes = arrayOf("theme-wrap")),
                BlinkSelectorAtom(tagName = "*", combinatorToLeft = CssCombinator.DESCENDANT)
            ),
            properties = arrayOf(BlinkPropertyEntry(CssProperty.COLOR, colorVal = RgbaColor(255, 0, 0, 1f))),
            specificity = 10,
            mediaMinWidthPx = 900,
            backendMask = BackendStyleMask.bitFor(BackendTarget.Swing)
        )
        val ruleGlobalWildcard = BlinkCompiledRule(
            selector = "*",
            selectorAtoms = arrayOf(BlinkSelectorAtom(tagName = "*")),
            specificity = 0,
            mediaMinWidthPx = 1200
        )

        val map = BlinkRuleBucketMap.fromRules(listOf(ruleId, ruleCls, ruleUniversalDesc, ruleGlobalWildcard))
        expect(map.idBuckets.containsKey("target-id")).toBe(true)
        expect(map.classBuckets.containsKey("child-cls")).toBe(true)
        expect(map.universalAncestorClasses.contains("theme-wrap")).toBe(true)
        expect(map.hasUnconstrainedUniversalMediaRules).toBe(true)

        expect(ruleId.matchesMediaAndTheme(800, isDarkTheme = true)).toBe(true)
        expect(ruleId.matchesMediaAndTheme(800, isDarkTheme = false)).toBe(false)
        expect(ruleCls.matchesMediaAndTheme(800, isDarkTheme = false)).toBe(true)
        expect(ruleCls.matchesMediaAndTheme(800, isDarkTheme = true)).toBe(false)
        expect(ruleId.toCompiledStyleRule().selector).toEqual(".root.expanded #target-id")

        // Descendant invalidation targeted id + hover pseudo + wildcard whole subtree
        val subjIds = linkedSetOf<String>()
        val modeTargeted = map.collectDescendantInvalidation(
            changedClasses = listOf("expanded"),
            ancestorNormalizedTag = "div",
            ancestorId = null,
            ancestorClasses = setOf("root", "expanded"),
            outSubjectClasses = linkedSetOf(),
            outSubjectIds = subjIds,
            outSubjectTags = linkedSetOf()
        )
        expect(modeTargeted).toEqual(CssStyleSheet.DESCENDANT_INVALIDATION_TARGETED)
        expect("target-id" in subjIds).toBe(true)

        val hoverSubjClasses = linkedSetOf<String>()
        val modeHover = map.collectDescendantInvalidation(
            changedClasses = listOf("pseudo:hover"),
            ancestorNormalizedTag = "div",
            ancestorId = null,
            ancestorClasses = setOf("hover-parent", "pseudo:hover"),
            outSubjectClasses = hoverSubjClasses,
            outSubjectIds = linkedSetOf(),
            outSubjectTags = linkedSetOf()
        )
        expect(modeHover).toEqual(CssStyleSheet.DESCENDANT_INVALIDATION_TARGETED)
        expect("child-cls" in hoverSubjClasses).toBe(true)

        val modeWildcard = map.collectDescendantInvalidation(
            changedClasses = listOf("theme-wrap"),
            ancestorNormalizedTag = "div",
            ancestorId = null,
            ancestorClasses = setOf("theme-wrap"),
            outSubjectClasses = linkedSetOf(),
            outSubjectIds = linkedSetOf(),
            outSubjectTags = linkedSetOf()
        )
        expect(modeWildcard).toEqual(CssStyleSheet.DESCENDANT_INVALIDATION_WHOLE_SUBTREE)

        // Media invalidation across 768px / 900px / 1200px breakpoints
        val mediaIds = linkedSetOf<String>()
        val mediaAncClasses = linkedSetOf<String>()
        val mediaModeTargeted = map.collectMediaInvalidation(
            oldViewportWidthPx = 600,
            newViewportWidthPx = 950,
            outSubjectClasses = linkedSetOf(),
            outSubjectIds = mediaIds,
            outSubjectTags = linkedSetOf(),
            outAncestorClasses = mediaAncClasses
        )
        expect(mediaModeTargeted).toEqual(CssStyleSheet.DESCENDANT_INVALIDATION_TARGETED)
        expect("target-id" in mediaIds).toBe(true)
        expect("theme-wrap" in mediaAncClasses).toBe(true)

        val mediaModeWhole = map.collectMediaInvalidation(
            oldViewportWidthPx = 950,
            newViewportWidthPx = 1280,
            outSubjectClasses = linkedSetOf(),
            outSubjectIds = linkedSetOf(),
            outSubjectTags = linkedSetOf()
        )
        expect(mediaModeWhole).toEqual(CssStyleSheet.DESCENDANT_INVALIDATION_WHOLE_SUBTREE)
        expect(map.resolveMediaQueryBucket(600) != map.resolveMediaQueryBucket(950)).toBe(true)
    }

    it("BlinkStyleBuilder applies typed property entries, respects !important, builds pseudo overlays, and runs BlinkStyleEngine tree resolution") {
        val style = ComponentStyle()
        val grad = LinearGradient(45f, RgbaColor(255, 0, 0, 1f), RgbaColor(0, 0, 255, 1f))
        BlinkStyleBuilder.applyPropertyEntry(style, BlinkPropertyEntry(CssProperty.COLOR, important = true, colorVal = RgbaColor(255, 0, 0, 1f)))
        BlinkStyleBuilder.applyPropertyEntry(style, BlinkPropertyEntry(CssProperty.COLOR, important = false, colorVal = RgbaColor(0, 255, 0, 1f)))
        BlinkStyleBuilder.applyPropertyEntry(style, BlinkPropertyEntry(CssProperty.BACKGROUND_COLOR, colorVal = RgbaColor(10, 20, 30, 1f)))
        BlinkStyleBuilder.applyPropertyEntry(style, BlinkPropertyEntry(CssProperty.BACKGROUND_IMAGE, gradientVal = grad))
        BlinkStyleBuilder.applyPropertyEntry(style, BlinkPropertyEntry(CssProperty.BACKGROUND_IMAGE, stringVal = "res://drawable/bg"))
        BlinkStyleBuilder.applyPropertyEntry(style, BlinkPropertyEntry(CssProperty.DISPLAY, enumOrdinal = CssDisplay.FLEX.ordinal))
        BlinkStyleBuilder.applyPropertyEntry(style, BlinkPropertyEntry(CssProperty.FONT_WEIGHT, enumOrdinal = FontWeight.BOLD.ordinal))
        BlinkStyleBuilder.applyPropertyEntry(style, BlinkPropertyEntry(CssProperty.WIDTH, lengthVal = CssLength.px(240f)))
        BlinkStyleBuilder.applyPropertyEntry(style, BlinkPropertyEntry(CssProperty.OPACITY, floatVal = 0.65f))

        expect(style.color).toEqual(RgbaColor(255, 0, 0, 1f))
        expect(style.backgroundColor).toEqual(RgbaColor(10, 20, 30, 1f))
        expect(style.display).toEqual(CssDisplay.FLEX)
        expect(style.fontWeight).toEqual(FontWeight.BOLD)
        expect(style.width).toEqual(CssLength.px(240f))
        expect(style.opacity).toEqual(0.65f)

        val baseRule = BlinkCompiledRule(
            selector = ".pill",
            selectorAtoms = arrayOf(BlinkSelectorAtom(classes = arrayOf("pill"))),
            properties = arrayOf(
                BlinkPropertyEntry(CssProperty.OPACITY, floatVal = 0.8f),
                BlinkPropertyEntry(CssProperty.BACKGROUND_COLOR, colorVal = RgbaColor(43, 48, 53, 255))
            ),
            specificity = 10
        )
        val hoverRule = BlinkCompiledRule(
            selector = ".pill:hover",
            selectorAtoms = arrayOf(BlinkSelectorAtom(classes = arrayOf("pill"), pseudoStateMask = BlinkSelectorAtom.PSEUDO_HOVER)),
            properties = arrayOf(BlinkPropertyEntry(CssProperty.OPACITY, floatVal = 1.0f)),
            specificity = 20
        )
        val focusRule = BlinkCompiledRule(
            selector = ".pill:focus",
            selectorAtoms = arrayOf(BlinkSelectorAtom(classes = arrayOf("pill"), pseudoStateMask = BlinkSelectorAtom.PSEUDO_FOCUS)),
            properties = arrayOf(BlinkPropertyEntry(CssProperty.BORDER_COLOR, colorVal = RgbaColor(0, 120, 255, 255))),
            specificity = 20
        )
        val disabledRule = BlinkCompiledRule(
            selector = ".pill:disabled",
            selectorAtoms = arrayOf(BlinkSelectorAtom(classes = arrayOf("pill"), pseudoStateMask = BlinkSelectorAtom.PSEUDO_DISABLED)),
            properties = arrayOf(BlinkPropertyEntry(CssProperty.OPACITY, floatVal = 0.4f)),
            specificity = 20
        )

        val built = BlinkStyleBuilder.buildComputedStyleFromRules(listOf(baseRule, hoverRule, focusRule, disabledRule))
        expect(built.opacity).toEqual(0.8f)
        expect(built.backgroundColor).toEqual(RgbaColor(43, 48, 53, 255))
        expect(built.hoverStyle?.opacity).toEqual(1.0f)
        expect(built.hoverStyle?.backgroundColor).toBeNull()
        expect(built.focusStyle?.backgroundColor).toBeNull()
        expect(built.focusStyle?.borderColor).toEqual(RgbaColor(0, 120, 255, 255))
        expect(built.disabledStyle?.opacity).toEqual(0.4f)

        // Exercise BlinkStyleSheet registration & BlinkStyleEngine tree resolution
        BlinkStyleEngine.clear()
        BlinkStyleEngine.ensureInstalled()
        val sheetObj = object : BlinkStyleSheet() {
            override val name: String = "CoverageBlinkSheet"
            override val ruleSet: BlinkRuleBucketMap = BlinkRuleBucketMap.fromRules(listOf(baseRule, hoverRule, focusRule, disabledRule))
        }
        try {
            BlinkStyleEngine.registerStyleSheet(sheetObj)
            expect(BlinkStyleEngine.getActiveStyleSheets().contains(sheetObj)).toBe(true)

            val root = Container()
            val child = Button("Tap")
            child.addClass("pill")
            root.addChild(child)

            val classes = BlinkStyleEngine.collectElementClasses(child)
            expect("pill" in classes).toBe(true)
            sheetObj.styleSheet
            BlinkStyleEngine.resolveTree(root, viewportWidthPx = 1024)
            expect(child.computedStyle?.opacity).toEqual(0.8f)

            BlinkStyleEngine.unregisterStyleSheet(sheetObj)
            expect(BlinkStyleEngine.getActiveStyleSheets().contains(sheetObj)).toBe(false)
        } finally {
            BlinkStyleEngine.clear()
        }
    }
}
