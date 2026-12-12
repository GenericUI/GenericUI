package com.nexustools.genericui.style.css

import com.nexustools.genericui.component.layout.Container
import com.nexustools.genericui.enums.css.CssCursor
import com.nexustools.genericui.enums.css.CssPositionEdge
import com.nexustools.genericui.enums.system.BackendTarget
import com.nexustools.genericui.image.ImageBuffer
import com.nexustools.genericui.image.PixelFormat
import com.nexustools.genericui.image.codec.LibPngCodec
import com.nexustools.genericui.res.DrawableResource
import com.nexustools.genericui.res.Resources
import com.nexustools.genericui.resources.DefaultResourceResolverNativeImpl
import com.nexustools.genericui.resources.ResourceID
import com.nexustools.genericui.resources.ResourceResolver
import com.nexustools.genericui.resources.ResourceType
import com.nexustools.genericui.style.color.RgbaColor
import com.nexustools.genericui.style.gradient.Gradient.GradientStop
import com.nexustools.genericui.style.gradient.Gradient.LinearGradient
import com.nexustools.genericui.style.sass.LiveScssStyleEngine
import com.nexustools.genericui.style.sass.SassCompiler
import com.nexustools.genericui.style.sass.ScssCompileResult
import com.nexustools.knode.jest.dsl.JestSuite
import com.nexustools.knode.jest.dsl.JestSuiteNode
import com.nexustools.knode.jest.dsl.jestSuite

private class W10CssNode(
    override val selectorTagName: String = "div",
    override val selectorId: String? = null,
    override val selectorClasses: Set<String> = emptySet(),
    override val selectorAttributes: Map<String, String> = emptyMap(),
    override var selectorParent: CssSelectorNode? = null,
    override val selectorChildren: MutableList<CssSelectorNode> = mutableListOf(),
    override val selectorIsHovered: Boolean = false,
    override val selectorIsFocused: Boolean = false,
    override val selectorIsActive: Boolean = false,
    override val selectorIsEnabled: Boolean = true,
    override val selectorIsChecked: Boolean = false
) : CssSelectorNode {
    fun append(child: W10CssNode): W10CssNode {
        child.selectorParent = this
        selectorChildren.add(child)
        return child
    }
}

@JestSuite
val wave10CssAndStyleCoverageSuite: JestSuiteNode = jestSuite("Wave10CssAndStyleCoverageTest") {

    test("CssStyleSheet buckets, hooks, invalidation branches, precompiled builders, and dark theme") {
        val css = """
            .panel > .card:not(.muted):not(:focus) { color: #112233 !important; opacity: calc(0.25 + 0.5); }
            div.parent .target { background-color: #223344; }
            .card.bs-theme-dark { color: rgb(33, 37, 41); }
            .a + .b { margin-top: 4px; }
            .a ~ .c { margin-bottom: 4px; }
            .box:is(.active, .open) { padding: 8px; }
            .box:where(.x) { border-width: 1px; }
            .box:has(.inner) { font-size: 14px; }
            .box::before { content: "x"; }
            .box[data-role="card"] { z-index: 2; }
            :root .nested { color: #445566; }
            .item:empty { opacity: 0.9; }
            #hero { color: #778899; }
            span { color: #123456; }
            * { box-sizing: border-box; }
            @media (min-width: 900px) { .wide { width: 800px; } }
        """.trimIndent()
        val sheet = CssStyleSheet.parse(css)

        expect(sheet.idRules.containsKey("hero")).toBe(true)
        expect(sheet.classRules.containsKey("target")).toBe(true)
        expect(sheet.tagRules.containsKey("span")).toBe(true)
        expect(sheet.universalRules.isNotEmpty()).toBe(true)

        val comp = Container("card")
        comp.id = "comp-1"
        comp.addClass("panel")
        val subjClasses = linkedSetOf<String>()
        val subjIds = linkedSetOf<String>()
        val subjTags = linkedSetOf<String>()

        val mode1 = sheet.collectDescendantInvalidation(
            component = comp,
            changedClasses = listOf("panel", "muted", "pseudo:focus"),
            outSubjectClasses = subjClasses,
            outSubjectIds = subjIds,
            outSubjectTags = subjTags
        )
        expect(mode1 >= CssStyleSheet.DESCENDANT_INVALIDATION_NONE).toBe(true)

        val prevDescHook = CssStyleSheet.systemCollectDescendantInvalidationHook
        val prevMediaHook = CssStyleSheet.systemCollectMediaInvalidationHook
        try {
            CssStyleSheet.systemCollectDescendantInvalidationHook = { _, _, _, sCls, _, _ ->
                sCls.add("hooked-sub")
                CssStyleSheet.DESCENDANT_INVALIDATION_TARGETED
            }
            val hookedDesc = sheet.collectDescendantInvalidation(comp, listOf("panel"), subjClasses, subjIds, subjTags)
            expect(hookedDesc).toBe(CssStyleSheet.DESCENDANT_INVALIDATION_TARGETED)
            expect("hooked-sub" in subjClasses).toBe(true)

            CssStyleSheet.systemCollectMediaInvalidationHook = { _, _, _, sCls, _, _, _, _, _ ->
                sCls.add("hooked-media")
                CssStyleSheet.DESCENDANT_INVALIDATION_TARGETED
            }
            val hookedMedia = sheet.collectMediaInvalidation(600, 1000, subjClasses, subjIds, subjTags)
            expect(hookedMedia).toBe(CssStyleSheet.DESCENDANT_INVALIDATION_TARGETED)
            expect("hooked-media" in subjClasses).toBe(true)
        } finally {
            CssStyleSheet.systemCollectDescendantInvalidationHook = prevDescHook
            CssStyleSheet.systemCollectMediaInvalidationHook = prevMediaHook
        }

        // resolveStyleForClasses exercising unsupported L4 predicates in legacy path + ancestor chains
        val resolved = sheet.resolveStyleForClasses(
            classes = setOf("card", "b", "c", "box", "nested", "item", "bs-theme-dark"),
            tagName = "div",
            id = "hero",
            ancestorChain = listOf(setOf("panel", "div", "tag:div"))
        )
        expect(resolved.textColor).toBeNotNull()

        // precompiled & precompiledFromCompiledRules + buildComputedStyleFromRules
        val compiledRule = CompiledStyleRule(
            selector = ".pre-card",
            declarations = mapOf("color" to "#212529", "--gap" to "8px", "opacity" to "calc(0.5)"),
            style = ComponentStyle().apply { color = RgbaColor(33, 37, 41, 255) }
        )
        val preFromCompiled = CssStyleSheet.precompiledFromCompiledRules(listOf(compiledRule), rawCss = ".pre-card { color: #212529; }")
        expect(preFromCompiled.isPrecompiled).toBe(true)
        val preRules = CssStyleSheet.precompiled(listOf(compiledRule.toCssRule()))
        expect(preRules.rules.size).toBe(1)

        val darkComputed = CssStyleSheet.buildComputedStyleFromRules(
            rules = listOf(compiledRule.toCssRule()),
            resolvedVars = mapOf("--gap" to "8px"),
            isDarkTheme = true,
            classes = emptySet()
        )
        expect(darkComputed.textColor).toEqual(RgbaColor(222, 226, 230, 255))

        val declComputed = CssStyleSheet.buildComputedStyleFromDeclarations(
            merged = mapOf("opacity" to "calc(0.25 + 0.25)", "color" to "#212529"),
            importantCssProperties = setOf(CssProperty.COLOR),
            isDarkTheme = true
        )
        expect(declComputed.opacity).toBe(0.5f)
        expect(declComputed.textColor).toEqual(RgbaColor(222, 226, 230, 255))

        // Escaped backslash inside quoted header in CSS parser
        val escapedSheet = CssStyleSheet.parse(""".btn[data-x="a\"b"] { color: #ff0000; }""")
        expect(escapedSheet.rules.size).toBe(1)
    }

    test("CssSelectorCompound handles escaped quotes, sibling failures, multi-step :has, and nth expressions") {
        val tokens = CssSelectorCompound.splitSelectorTokens(""".a[data-x="1\"2"] + .b[data-y='3\'4']""")
        expect(tokens.size).toBe(3)
        val selList = CssSelectorCompound.splitTopLevelSelectorList(""".a[data-x="a,b\"c"], .b:not(.c)""")
        expect(selList.size).toBe(2)

        val compEsc = CssSelectorCompound.parseCompound("""div[data-x="hello\"world"]:not([data-y="a\"b"])""")
        expect(compEsc.attributes.size).toBe(1)
        expect(compEsc.notSelectors.size).toBe(1)

        val root = W10CssNode(selectorTagName = "div", selectorClasses = setOf("root"))
        val child1 = root.append(W10CssNode(selectorTagName = "span", selectorClasses = setOf("first")))
        val child2 = root.append(W10CssNode(selectorTagName = "p", selectorClasses = setOf("second")))
        val grand = child2.append(W10CssNode(selectorTagName = "b", selectorClasses = setOf("deep")))

        val hasChain = CssSelectorCompound.parseChain(".root:has(> .second > .deep)")
        expect(CssSelectorCompound.matchesChain(hasChain, root)).toBe(true)
        val hasFail = CssSelectorCompound.parseChain(".root:has(> .missing > .deep)")
        expect(CssSelectorCompound.matchesChain(hasFail, root)).toBe(false)

        val sibChain = CssSelectorCompound.parseChain(".missing + .second")
        expect(CssSelectorCompound.matchesChain(sibChain, child2)).toBe(false)
        val genSibChain = CssSelectorCompound.parseChain(".missing ~ .second")
        expect(CssSelectorCompound.matchesChain(genSibChain, child2)).toBe(false)
        val descFail = CssSelectorCompound.parseChain(".missing .deep")
        expect(CssSelectorCompound.matchesChain(descFail, grand)).toBe(false)

        expect(CssSelectorCompound.parseAnPlusB("+n")).toEqual(1 to 0)
        expect(CssSelectorCompound.parseAnPlusB("-n+2")).toEqual(-1 to 2)
        expect(CssSelectorCompound.parseAnPlusB("3")).toEqual(0 to 3)

        val orphan = W10CssNode(selectorTagName = "div")
        val nthOrphan = CssSelectorCompound.parseChain("div:nth-of-type(1)")
        expect(CssSelectorCompound.matchesChain(nthOrphan, orphan)).toBe(false)
        val nthChildOfMiss = CssSelectorCompound.parseChain("p:nth-child(1 of .missing)")
        expect(CssSelectorCompound.matchesChain(nthChildOfMiss, child2)).toBe(false)
        expect(CssSelectorCompound.matchesChain(CssSelectorCompound.parseChain("span:nth-child(2n)"), child1)).toBe(false)
    }

    test("RgbaColor, CssBackgroundPosition, and LinearGradient cover remaining branches") {
        val base = RgbaColor(200, 200, 200, 255)
        val tint = RgbaColor(20, 40, 240, 0.5f)
        val blended = tint.blendOverSurface(base, strength = 0.5f)
        expect(blended.a).toBe(255)
        expect(tint.adjustBrightness(20).b).toBe(255)
        expect(tint.adjustBrightness(-300).r).toBe(0)
        expect(tint.toHex(includeAlpha = true).length).toBe(9)
        expect(RgbaColor(0x11, 0x22, 0x33, 0x44).toArgbInt()).toBe(0x44112233)

        expect(RgbaColor.fromCss("#abcd")).toEqual(RgbaColor(0xAA, 0xBB, 0xCC, 0xDD))
        expect(RgbaColor.fromCss("#11223380")).toEqual(RgbaColor(0x11, 0x22, 0x33, 0x80))
        expect(RgbaColor.fromCss("rgb(1, 2)")).toBeNull()
        expect(RgbaColor.fromCss("hsl(120, 0%, 50%)")).toEqual(RgbaColor(128, 128, 128, 255))
        expect(RgbaColor.fromHex("rgb(10, 20, 30)")).toEqual(RgbaColor(10, 20, 30, 255))
        expect(RgbaColor.fromHex("hsl(0deg, 100%, 50%)")).toEqual(RgbaColor(255, 0, 0, 255))
        expect(RgbaColor.fromHex("red")).toEqual(RgbaColor(255, 0, 0, 255))

        expect(CssBackgroundPosition.of(CssLength.px(10f))).toEqual(
            CssBackgroundPosition(CssPositionEdge.LEFT, CssPositionEdge.TOP, CssLength.px(10f), CssLength.ZERO)
        )
        expect(CssBackgroundPosition.parse("top")).toEqual(CssBackgroundPosition(CssPositionEdge.CENTER, CssPositionEdge.TOP))
        expect(CssBackgroundPosition.parse("20px")?.offsetY).toEqual(CssLength.percent(50f))
        expect(CssBackgroundPosition.parse("10% 25%")?.offsetY).toEqual(CssLength.percent(25f))
        expect(CssBackgroundPosition.parse("left 12px")?.horizontalEdge).toEqual(CssPositionEdge.LEFT)
        expect(CssBackgroundPosition.parse("12px bottom")?.verticalEdge).toEqual(CssPositionEdge.BOTTOM)
        expect(CssBackgroundPosition.parse("right 8px bottom 4px")?.offsetY).toEqual(CssLength.px(4f))
        expect(CssBackgroundPosition.parse("left 8px top")).toEqual(CssBackgroundPosition.CENTER)

        val g1 = LinearGradient(RgbaColor.RED, RgbaColor.BLUE)
        val g2 = LinearGradient(GradientStop(RgbaColor.RED), GradientStop(RgbaColor.BLUE), repeating = true)
        val g3 = LinearGradient("to right", GradientStop(RgbaColor.RED), GradientStop(RgbaColor.BLUE))
        val g4 = LinearGradient(45.5f, listOf(GradientStop(RgbaColor.RED), GradientStop(RgbaColor.BLUE)), false)
        expect(g1.angleDegrees).toBe(180f)
        expect(g2.repeating).toBe(true)
        expect(g3.angleDegrees).toBe(90f)
        expect(g4.toString()).toContain("45.5deg")
        expect(g1 == LinearGradient(RgbaColor.RED, RgbaColor.BLUE)).toBe(true)
        expect(g1.hashCode()).toBe(LinearGradient(RgbaColor.RED, RgbaColor.BLUE).hashCode())
    }

    test("SassCompiler, LiveScssStyleEngine, CssCustomCursor, and FastBackdropBlurKernel") {
        val errors = SassCompiler.validateScss(".a { color: red; }\n}\n)\n.b { width: (10px;")
        expect(errors.size >= 3).toBe(true)

        val scss = """
            /* unclosed comment? no, closed */
            // line comment
            ${'$'}primary: #112233;
            ${'$'}primary: #445566 !default;
            @mixin pad { padding: 4px; }
            @mixin border(${'$'}w, ${'$'}c: #000) { border: ${'$'}w solid ${'$'}c; }
            .card {
                @include pad;
                @include border(2px);
                background-image: url("http://example.com/a;b\"c.png");
                &::after { content: 'hi\'there'; }
                color: ${'$'}primary
            }
        """.trimIndent()
        val compiled = SassCompiler.compileDetailed(scss, BackendTarget.Web)
        expect(compiled.variables["primary"]).toEqual("#112233")
        expect(compiled.compiledCss).toContain("#112233")

        val engine = LiveScssStyleEngine(".box { color: #111111; }")
        expect(engine.revisionCount).toBe(1)
        val results = mutableListOf<ScssCompileResult>()
        engine.addLiveUpdateListener { results.add(it) }
        val root = Container("scss-root")
        engine.bindRootComponent(root)
        expect(root.getAttribute("data-style-engine")).toEqual("custom")
        val setRes = engine.setVariable("accent", "#abcdef")
        expect(setRes.isSuccess).toBe(true)
        expect(engine.variables["accent"]).toEqual("#abcdef")
        expect(engine.extractVariables().containsKey("accent")).toBe(true)
        expect(engine.validateScss(".x { color: red; }").isEmpty()).toBe(true)
        engine.reapplyToBoundComponents()
        engine.updateScss(".broken { color: (red;")
        engine.reapplyToBoundComponents()
        val prevSheet = engine.currentStyleSheet
        expect(prevSheet.rules.isNotEmpty()).toBe(true)
        root.scopedStyleSheet = CssStyleSheet.parse(".other { color: red; }")
        engine.unbindRootComponent(root)
        expect(root.scopedStyleSheet).toBeNull()
        expect(root.getAttribute("data-style-engine")).toBeNull()
        expect(results.isNotEmpty()).toBe(true)

        // CssCustomCursor companion builders & DrawableResource branches
        val resSvgId = ResourceID(0x7F050101, ResourceType.DRAWABLE, "w10_svg_cur", "gui/drawable/w10_svg_cur.svg")
        val resBufId = ResourceID(0x7F050103, ResourceType.DRAWABLE, "w10_buf_cur", "gui/drawable/w10_buf_cur.png")
        Resources.activeTable.registerDrawable(
            DrawableResource(resId = resSvgId, format = "svg", viewBoxWidth = 24f, viewBoxHeight = 24f)
        )
        val rawBuf = ImageBuffer(4, 4, PixelFormat.RGBA_8888)
        rawBuf.setPixel(1, 1, RgbaColor.RED)
        Resources.activeTable.registerDrawable(DrawableResource(resId = resBufId, format = "png"))
        val encodedBuf = LibPngCodec.encode(rawBuf)
        val prevResolver = ResourceResolver.customResolver
        try {
            ResourceResolver.customResolver = object : DefaultResourceResolverNativeImpl() {
                override fun resolveBytes(resId: ResourceID): ByteArray? = when (resId) {
                    resSvgId -> """<svg viewBox="0 0 24 24"><path d="m 2 2 l 8 8" stroke="#fff"/></svg>""".encodeToByteArray()
                    resBufId -> encodedBuf
                    else -> null
                }
            }

            expect(CssCustomCursor.fromResource(resSvgId, 1, 1, 16, 16).resolveToImageBuffer()).toBeNotNull()
            expect(CssCustomCursor.fromResource(resBufId, 1, 1, 4, 4).resolveToImageBuffer()).toBeNotNull()
        } finally {
            ResourceResolver.customResolver = prevResolver
        }
        expect(CssCustomCursor.fromImageBuffer(rawBuf, 2, 2, CssCursor.POINTER).resolveToImageBuffer()).toBeNotNull()
        expect(CssCustomCursor.fromSvg("""<svg viewBox="0 0 24 24"><path d="m 2 2 L 10 10" stroke="#fff"/></svg>""").resolveToImageBuffer()).toBeNotNull()

        // FastBackdropBlurKernel 4x drop-shadow blur + transparent premul pixel ops
        val premul = IntArray(24 * 24) { idx -> if (idx % 5 == 0) 0 else 0x80402010.toInt() }
        val shadowFilter = CssFilter.parse("drop-shadow(1.5px 2.5px 16px rgba(0, 0, 0, 0.5))")!!
        expect(FastBackdropBlurKernel.applyBackdropToPremulBgraRegion(shadowFilter, premul, 24, 24, 24, 0, 0, 24, 24)).toBe(true)
        val colorFilter = CssFilter.parse("brightness(150%)")!!
        val zeroPremul = IntArray(16 * 16) { 0 }
        expect(FastBackdropBlurKernel.applyBackdropToPremulBgraRegion(colorFilter, zeroPremul, 16, 16, 16, 0, 0, 16, 16, componentOpacity = 0.5f)).toBe(true)
    }
}
