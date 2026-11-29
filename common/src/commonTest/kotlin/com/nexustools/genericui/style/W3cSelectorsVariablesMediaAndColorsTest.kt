package com.nexustools.genericui.style

import com.nexustools.genericui.enums.bootstrap.AlignItems
import com.nexustools.genericui.style.color.RgbaColor
import com.nexustools.genericui.style.css.CssAttributeMatcher
import com.nexustools.genericui.style.css.CssLength
import com.nexustools.genericui.style.css.CssMathEvaluator
import com.nexustools.genericui.style.css.CssMediaQuery
import com.nexustools.genericui.style.css.CssRule
import com.nexustools.genericui.style.css.CssSelectorNode
import com.nexustools.genericui.style.css.CssStyleSheet
import com.nexustools.genericui.style.css.CssTransform
import com.nexustools.genericui.style.sass.SassCompiler
import kotlin.math.abs
import com.nexustools.knode.jest.dsl.JestSuite
import com.nexustools.knode.jest.dsl.JestSuiteNode
import com.nexustools.knode.jest.dsl.jestSuite

private class TestDomNode(
    override val selectorTagName: String = "div",
    override val selectorId: String? = null,
    override val selectorClasses: Set<String> = emptySet(),
    override val selectorAttributes: Map<String, String> = emptyMap(),
    override val selectorHasTextContent: Boolean = false,
    override val selectorIsHovered: Boolean = false,
    override val selectorIsFocused: Boolean = false,
    override val selectorIsActive: Boolean = false,
    override val selectorIsEnabled: Boolean = true,
    override val selectorIsChecked: Boolean = false
) : CssSelectorNode {
    override var selectorParent: CssSelectorNode? = null
    private val mutableChildren = mutableListOf<TestDomNode>()
    override val selectorChildren: List<CssSelectorNode>
        get() = mutableChildren
    var inheritedVars: Map<String, String> = emptyMap()
    override val selectorInheritedCustomProperties: Map<String, String>
        get() = inheritedVars

    fun addChild(child: TestDomNode): TestDomNode {
        child.selectorParent = this
        mutableChildren.add(child)
        return child
    }
}

@JestSuite
val w3cSelectorsVariablesMediaAndColorsSuite: JestSuiteNode = jestSuite("W3cSelectorsVariablesMediaAndColorsTest") {

    it("testCssColorsHslColor4SpaceAndExtendedNamed") {

        val lime = RgbaColor.fromCss("hsl(120, 100%, 50%)")
        expect(lime).toBeNotNull(); if (lime == null) throw AssertionError("Expected lime to be non-null")
        expect(lime.r).toEqual(0)
        expect(lime.g).toEqual(255)
        expect(lime.b).toEqual(0)

        val hsla = RgbaColor.fromCss("hsla(240, 100%, 50%, 0.5)")
        expect(hsla).toBeNotNull(); if (hsla == null) throw AssertionError("Expected hsla to be non-null")
        expect(hsla.r).toEqual(0)
        expect(hsla.g).toEqual(0)
        expect(hsla.b).toEqual(255)
        expect(abs(hsla.alphaFloat - 0.5f) < 0.02f).toBe(true)

        val spaceRgb = RgbaColor.fromCss("rgb(100% 0% 50% / 50%)")
        expect(spaceRgb).toBeNotNull(); if (spaceRgb == null) throw AssertionError("Expected spaceRgb to be non-null")
        expect(spaceRgb.r).toEqual(255)
        expect(spaceRgb.g).toEqual(0)
        expect(abs(spaceRgb.b - 128) <= 1).toBe(true)
        expect(abs(spaceRgb.alphaFloat - 0.5f) < 0.02f).toBe(true)

        val rebecca = RgbaColor.fromCss("rebeccapurple")
        expect(rebecca).toBeNotNull(); if (rebecca == null) throw AssertionError("Expected rebecca to be non-null")
        expect(rebecca.r).toEqual(102)
        expect(rebecca.g).toEqual(51)
        expect(rebecca.b).toEqual(153)

        val curr = RgbaColor.fromCss("currentColor", RgbaColor(12, 34, 56, 255))
        expect(curr).toEqual(RgbaColor(12, 34, 56, 255))

    }


    it("testCssMathFunctionsCalcMinMaxClamp") {

        val calcMixed = CssLength.parse("calc(50% - 20px)")
        expect(calcMixed).toBeNotNull(); if (calcMixed == null) throw AssertionError("Expected calcMixed to be non-null")
        expect(calcMixed.resolvePx(referencePx = 400f)).toEqual(180f)

        val calcNested = CssLength.parse("calc(2 * (10px + 5px) + 1rem)")
        expect(calcNested).toBeNotNull(); if (calcNested == null) throw AssertionError("Expected calcNested to be non-null")
        expect(calcNested.resolvePx(referencePx = 100f, rootFontSizePx = 16f)).toEqual(46f)

        val minLen = CssLength.parse("min(50%, 150px)")
        expect(minLen).toBeNotNull(); if (minLen == null) throw AssertionError("Expected minLen to be non-null")
        expect(minLen.resolvePx(referencePx = 200f)).toEqual(100f)
        expect(minLen.resolvePx(referencePx = 500f)).toEqual(150f)

        val maxLen = CssLength.parse("max(20vw, 180px)")
        expect(maxLen).toBeNotNull(); if (maxLen == null) throw AssertionError("Expected maxLen to be non-null")
        expect(maxLen.resolvePx(com.nexustools.genericui.style.css.CssResolveContext(viewportWidthPx = 800f))).toEqual(180f)
        expect(maxLen.resolvePx(com.nexustools.genericui.style.css.CssResolveContext(viewportWidthPx = 1500f))).toEqual(300f)

        val clampLen = CssLength.parse("clamp(12px, 2vw + 4px, 32px)")
        expect(clampLen).toBeNotNull(); if (clampLen == null) throw AssertionError("Expected clampLen to be non-null")
        expect(clampLen.resolvePx(com.nexustools.genericui.style.css.CssResolveContext(viewportWidthPx = 300f))).toEqual(12f)
        expect(clampLen.resolvePx(com.nexustools.genericui.style.css.CssResolveContext(viewportWidthPx = 1000f))).toEqual(24f)
        expect(clampLen.resolvePx(com.nexustools.genericui.style.css.CssResolveContext(viewportWidthPx = 2000f))).toEqual(32f)
        expect(abs((CssMathEvaluator.evaluateScalar("calc(0.25 + 0.5)") ?: 0f) - 0.75f) < 1e-4f).toBe(true)

    }


    it("testCssTransformsSkewAndMatrix") {

        val t = CssTransform.parse("translateX(10px) rotate(90deg) skew(15deg, 5deg) scale(2)")
        expect(t).toBeNotNull(); if (t == null) throw AssertionError("Expected t to be non-null")
        expect(t.operations.size).toEqual(4)
        expect(t.operations[0] is com.nexustools.genericui.style.css.CssTransformOp.Translate).toBe(true)
        expect(t.operations[1] is com.nexustools.genericui.style.css.CssTransformOp.Rotate).toBe(true)
        expect(t.operations[2] is com.nexustools.genericui.style.css.CssTransformOp.Skew).toBe(true)
        expect(t.operations[3] is com.nexustools.genericui.style.css.CssTransformOp.Scale).toBe(true)

        val mat = CssTransform.parse("matrix(1, 0, 0.5, 1, 25, 40)")
        expect(mat).toBeNotNull(); if (mat == null) throw AssertionError("Expected mat to be non-null")
        val affine = mat.toAffineMatrix2D(100f, 100f)
        expect(affine.c).toEqual(0.5f)
        expect(affine.tx).toEqual(25f)
        expect(affine.ty).toEqual(40f)
        expect(CssTransform.parse("not-valid-fn")).toBeNull()

    }


    it("testAttributeSelectorsAndSelectorsLevel4") {

        expect(CssAttributeMatcher.parse("[data-role~=\"pill\"]")!!.matches("badge pill primary")).toBe(true)
        expect(CssAttributeMatcher.parse("[data-role~=\"pil\"]")!!.matches("badge pill")).toBe(false)
        expect(CssAttributeMatcher.parse("[lang|=\"en\"]")!!.matches("en-US")).toBe(true)
        expect(CssAttributeMatcher.parse("[href^=\"HTTPS\" i]")!!.matches("https://example.com")).toBe(true)
        expect(CssAttributeMatcher.parse("[src$=\".png\"]")!!.matches("logo.png")).toBe(true)
        expect(CssAttributeMatcher.parse("[title*=\"mid\"]")!!.matches("hello-mid-world")).toBe(true)

        val sheet = CssStyleSheet.parse(
            """
            :root { --accent: #ff5500; --gap: 8px; }
            ul > li:first-child { color: #111111; }
            li + li { margin-top: var(--gap); }
            li:nth-child(even of .item) { background-color: #eeeeee; }
            .card:has(> span.badge) { border-color: var(--accent); }
            :where(div, section).muted { opacity: 0.5; }
            div.muted { opacity: 0.9; }
            .badge::after { content: "!"; color: #ff0000; }
            .card:empty { opacity: 0.25; }
            """.trimIndent()
        )

        val root = TestDomNode(selectorTagName = "html")
        val rootStyle = sheet.resolveStyleForNode(root)
        expect(rootStyle.customProperties["--accent"]).toEqual(
            com.nexustools.genericui.style.css.CssCustomPropertyValue.Color(RgbaColor(0xff, 0x55, 0x00, 255))
        )

        val ul = root.addChild(TestDomNode(selectorTagName = "ul"))
        ul.inheritedVars = mapOf("--accent" to "#ff5500", "--gap" to "8px")
        val li1 = ul.addChild(TestDomNode(selectorTagName = "li", selectorClasses = setOf("item"), selectorHasTextContent = true))
        li1.inheritedVars = ul.inheritedVars
        val liSpacer = ul.addChild(TestDomNode(selectorTagName = "li", selectorHasTextContent = true))
        liSpacer.inheritedVars = ul.inheritedVars
        val li2 = ul.addChild(TestDomNode(selectorTagName = "li", selectorClasses = setOf("item"), selectorHasTextContent = true))
        li2.inheritedVars = ul.inheritedVars

        val li1Style = sheet.resolveStyleForNode(li1)
        expect(li1Style.textColor).toEqual(RgbaColor(0x11, 0x11, 0x11, 255))
        expect(li1Style.marginTop).toBeNull()

        val li2Style = sheet.resolveStyleForNode(li2)
        expect(li2Style.marginTop?.resolvePx()).toEqual(8f)
        expect(li2Style.backgroundColor).toEqual(RgbaColor(0xee, 0xee, 0xee, 255))

        val cardWithBadge = root.addChild(TestDomNode(selectorTagName = "div", selectorClasses = setOf("card", "muted")))
        cardWithBadge.inheritedVars = ul.inheritedVars
        cardWithBadge.addChild(TestDomNode(selectorTagName = "span", selectorClasses = setOf("badge")))

        val cardStyle = sheet.resolveStyleForNode(cardWithBadge)
        expect(cardStyle.borderColor).toEqual(RgbaColor(0xff, 0x55, 0x00, 255))
        // `:where(div, section).muted` has specificity 100; `div.muted` has specificity 101 so `0.9` wins
        expect(cardStyle.opacity).toEqual(0.9f)

        val emptyCard = root.addChild(TestDomNode(selectorTagName = "div", selectorClasses = setOf("card")))
        expect(sheet.resolveStyleForNode(emptyCard).opacity).toEqual(0.25f)

        val badgeNode = cardWithBadge.selectorChildren[0]
        val badgeStyle = sheet.resolveStyleForNode(badgeNode)
        expect(badgeStyle.afterStyle).toBeNotNull()
        expect(badgeStyle.afterStyle?.content).toEqual(com.nexustools.genericui.style.css.CssContentValue.Text("!"))
        expect(CssRule.computeSpecificity(":where(#a, .b)")).toEqual(0)
        expect(CssRule.computeSpecificity("div::after")).toEqual(2)

    }


    it("testMediaQueriesHeightOrientationThemeAndPrintExclusion") {

        val css = """
            .panel { width: 100px; }
            @media (min-width: 600px) and (orientation: landscape) {
                .panel { width: 500px; }
            }
            @media (prefers-color-scheme: dark) {
                .panel { background-color: #101010; }
            }
            @media print {
                .panel { display: none; }
            }
        """.trimIndent()
        val sheet = CssStyleSheet.parse(css)
        val node = TestDomNode(selectorTagName = "div", selectorClasses = setOf("panel"))

        val narrow = sheet.resolveStyleForNode(node, viewportWidthPx = 400, viewportHeightPx = 800, isDarkThemeOverride = false)
        expect(narrow.width).toEqual(CssLength.px(100))
        expect(narrow.display ?: com.nexustools.genericui.enums.css.CssDisplay.BLOCK)
            .toEqual(com.nexustools.genericui.enums.css.CssDisplay.BLOCK)
        expect(narrow.backgroundColor).toBeNull()

        val wideDark = sheet.resolveStyleForNode(node, viewportWidthPx = 1024, viewportHeightPx = 700, isDarkThemeOverride = true)
        expect(wideDark.width).toEqual(CssLength.px(500))
        expect(wideDark.backgroundColor).toEqual(RgbaColor(0x10, 0x10, 0x10, 255))
        expect(wideDark.display != com.nexustools.genericui.enums.css.CssDisplay.NONE).toBe(true)
        expect(CssMediaQuery.parse("@media not all and (min-width: 900px)").clauses.single().negated).toBe(true)

    }


    it("testGridPropertiesAndTransitionLonghandsAndScssSelectorsL4") {

        val scss = """
            .grid {
                display: grid;
                grid-template-columns: repeat(3, 1fr);
                place-items: center end;
                transition-property: opacity, transform;
                transition-duration: 200ms, 400ms;
                :is(.cell, .tile) {
                    grid-column: 1 / span 2;
                }
            }
        """.trimIndent()
        val sheet = SassCompiler.compileToStyleSheet(scss)
        val gridNode = TestDomNode(selectorClasses = setOf("grid"))
        val gridStyle = sheet.resolveStyleForNode(gridNode)
        expect(gridStyle.display).toEqual(com.nexustools.genericui.enums.css.CssDisplay.GRID)
        val repeatCol = gridStyle.gridTemplateColumns?.tracks?.singleOrNull() as? com.nexustools.genericui.style.css.CssGridTrackSize.Repeat
        expect(repeatCol?.count).toEqual(com.nexustools.genericui.style.css.CssGridRepeatCount.Fixed(3))
        expect(repeatCol?.tracks).toEqual(listOf(com.nexustools.genericui.style.css.CssGridTrackSize.Fixed(CssLength.fr(1f))))
        expect(gridStyle.alignItems).toEqual(AlignItems.CENTER)
        expect(gridStyle.justifyItems).toEqual(com.nexustools.genericui.enums.css.CssJustifyItems.END)

        val transitions = gridStyle.resolveEffectiveTransitions()
        expect(transitions.size).toEqual(2)
        expect(transitions[0].property).toEqual(
            com.nexustools.genericui.style.css.CssTransitionProperty.Property(com.nexustools.genericui.style.css.CssProperty.OPACITY)
        )
        expect(transitions[0].durationMs).toEqual(200f)
        expect(transitions[1].property).toEqual(
            com.nexustools.genericui.style.css.CssTransitionProperty.Property(com.nexustools.genericui.style.css.CssProperty.TRANSFORM)
        )
        expect(transitions[1].durationMs).toEqual(400f)

        val cell = gridNode.addChild(TestDomNode(selectorClasses = setOf("cell")))
        expect(sheet.resolveStyleForNode(cell).gridColumn).toEqual(
            com.nexustools.genericui.style.css.CssGridPlacement(
                com.nexustools.genericui.style.css.CssGridLine.Index(1),
                com.nexustools.genericui.style.css.CssGridLine.Span(2)
            )
        )

    }
}
