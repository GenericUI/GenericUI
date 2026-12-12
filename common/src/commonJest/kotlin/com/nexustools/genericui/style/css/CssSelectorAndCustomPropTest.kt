package com.nexustools.genericui.style.css

import com.nexustools.knode.jest.dsl.JestSuite
import com.nexustools.knode.jest.dsl.JestSuiteNode
import com.nexustools.knode.jest.dsl.jestSuite

private class SelectorTestNode(
    override val selectorTagName: String = "div",
    override val selectorId: String? = null,
    override val selectorClasses: Set<String> = emptySet(),
    override val selectorAttributes: Map<String, String> = emptyMap(),
    override val selectorHasTextContent: Boolean = false,
    override val selectorIsHovered: Boolean = false,
    override val selectorIsFocused: Boolean = false,
    override val selectorIsActive: Boolean = false,
    override val selectorIsEnabled: Boolean = true,
    override val selectorIsChecked: Boolean = false,
    override val selectorIsValid: Boolean = true,
    override val selectorIsPlaceholderShown: Boolean = false
) : CssSelectorNode {
    override var selectorParent: CssSelectorNode? = null
    private val mutableChildren = mutableListOf<SelectorTestNode>()
    override val selectorChildren: List<CssSelectorNode>
        get() = mutableChildren

    fun addChild(child: SelectorTestNode): SelectorTestNode {
        child.selectorParent = this
        mutableChildren.add(child)
        return child
    }
}

@JestSuite
val cssSelectorAndCustomPropSuite: JestSuiteNode = jestSuite("CssSelectorAndCustomPropTest") {

    it("parsesSelectorChainsCombinatorsQuotesAndEscapes") {
        expect(CssSelectorCompound.parseChain("   ").isEmpty()).toBe(true)
        val star = CssSelectorCompound.parseChain("*")
        expect(star.size).toEqual(1)
        expect(star[0].tagName).toBeNull()

        val tokens = CssSelectorCompound.splitSelectorTokens("""div.a[data-x="a > b"] > :is(span.b, p + a) ~ em""")
        expect(tokens).toEqual(
            listOf(
                """div.a[data-x="a > b"]""",
                ">",
                ":is(span.b, p + a)",
                "~",
                "em"
            )
        )

        val escaped = CssSelectorCompound.parseCompound("""genericui:button#ok.btn\:primary""")
        expect(escaped.tagName).toEqual("genericui:button")
        expect(escaped.ids).toEqual(listOf("ok"))
        expect(escaped.classes).toEqual(setOf("btn:primary"))

        val list = CssSelectorCompound.splitTopLevelSelectorList("""a[title="x,y"], :is(b, c), d""")
        expect(list).toEqual(listOf("""a[title="x,y"]""", ":is(b, c)", "d"))
    }

    it("matchesCombinatorsStructuralPseudosAndInteractiveFlags") {
        val root = SelectorTestNode(selectorTagName = "html")
        val section = root.addChild(SelectorTestNode(selectorTagName = "section", selectorId = "main"))
        val p1 = section.addChild(SelectorTestNode(selectorTagName = "p", selectorClasses = setOf("lead", "special"), selectorHasTextContent = true))
        val span1 = section.addChild(SelectorTestNode(selectorTagName = "span", selectorAttributes = mapOf("data-kind" to "badge")))
        val p2 = section.addChild(
            SelectorTestNode(
                selectorTagName = "p",
                selectorClasses = setOf("special"),
                selectorIsHovered = true,
                selectorIsFocused = true,
                selectorIsActive = true,
                selectorIsEnabled = false,
                selectorIsChecked = true,
                selectorIsValid = false,
                selectorIsPlaceholderShown = true
            )
        )
        val input = p2.addChild(SelectorTestNode(selectorTagName = "input", selectorIsFocused = true))
        val onlyHost = root.addChild(SelectorTestNode(selectorTagName = "div"))
        val onlyChild = onlyHost.addChild(SelectorTestNode(selectorTagName = "article"))

        // Descendant, child, adjacent sibling, general sibling
        expect(CssSelectorCompound.matchesChain(CssSelectorCompound.parseChain("html p.special"), p2)).toBe(true)
        expect(CssSelectorCompound.matchesChain(CssSelectorCompound.parseChain("section > p + span"), span1)).toBe(true)
        expect(CssSelectorCompound.matchesChain(CssSelectorCompound.parseChain("p.lead ~ p.special"), p2)).toBe(true)
        expect(CssSelectorCompound.matchesChain(CssSelectorCompound.parseChain("span + span"), span1)).toBe(false)

        // Structural pseudo-classes
        expect(CssSelectorCompound.matchesChain(CssSelectorCompound.parseChain(":root"), root)).toBe(true)
        expect(CssSelectorCompound.matchesChain(CssSelectorCompound.parseChain(":empty"), span1)).toBe(true)
        expect(CssSelectorCompound.matchesChain(CssSelectorCompound.parseChain(":empty"), p1)).toBe(false)
        expect(CssSelectorCompound.matchesChain(CssSelectorCompound.parseChain(":first-child"), p1)).toBe(true)
        expect(CssSelectorCompound.matchesChain(CssSelectorCompound.parseChain(":last-child"), p2)).toBe(true)
        expect(CssSelectorCompound.matchesChain(CssSelectorCompound.parseChain(":only-child"), onlyChild)).toBe(true)
        expect(CssSelectorCompound.matchesChain(CssSelectorCompound.parseChain(":only-child"), p1)).toBe(false)
        expect(CssSelectorCompound.matchesChain(CssSelectorCompound.parseChain(":first-of-type"), p1)).toBe(true)
        expect(CssSelectorCompound.matchesChain(CssSelectorCompound.parseChain(":last-of-type"), p2)).toBe(true)
        expect(CssSelectorCompound.matchesChain(CssSelectorCompound.parseChain(":only-of-type"), span1)).toBe(true)
        expect(CssSelectorCompound.matchesChain(CssSelectorCompound.parseChain("p:nth-of-type(2)"), p2)).toBe(true)
        expect(CssSelectorCompound.matchesChain(CssSelectorCompound.parseChain("p:nth-last-of-type(2)"), p1)).toBe(true)
        expect(CssSelectorCompound.matchesChain(CssSelectorCompound.parseChain("p:nth-last-child(1 of .special)"), p2)).toBe(true)

        // Interactive & form state pseudos
        expect(CssSelectorCompound.matchesChain(CssSelectorCompound.parseChain("section:focus-within"), section)).toBe(true)
        expect(CssSelectorCompound.matchesChain(CssSelectorCompound.parseChain("p:disabled:checked:invalid:placeholder-shown"), p2)).toBe(true)
        expect(CssSelectorCompound.matchesChain(CssSelectorCompound.parseChain("p:enabled"), p1)).toBe(true)
        expect(CssSelectorCompound.matchesChain(CssSelectorCompound.parseChain("p:valid"), p1)).toBe(true)
        expect(CssSelectorCompound.matchesChain(CssSelectorCompound.parseChain("p:unknown-pseudo"), p1)).toBe(false)

        // ignoreInteractivePseudosOnSubject ignores :hover/:focus/:active/:disabled/:checked on subject
        // while still honoring :invalid and :placeholder-shown
        expect(
            CssSelectorCompound.matchesChain(
                CssSelectorCompound.parseChain("p:hover:focus:active:invalid:placeholder-shown"),
                p2,
                ignoreInteractivePseudosOnSubject = true
            )
        ).toBe(true)
        expect(
            CssSelectorCompound.matchesChain(
                CssSelectorCompound.parseChain("p:hover:valid"),
                p2,
                ignoreInteractivePseudosOnSubject = true
            )
        ).toBe(false)
        expect(input.selectorIsFocused).toBe(true)

        // :has with +, ~, > and descendant
        expect(CssSelectorCompound.matchesChain(CssSelectorCompound.parseChain("p:has(+ span)"), p1)).toBe(true)
        expect(CssSelectorCompound.matchesChain(CssSelectorCompound.parseChain("p:has(~ p.special)"), p1)).toBe(true)
        expect(CssSelectorCompound.matchesChain(CssSelectorCompound.parseChain("section:has(input)"), section)).toBe(true)
        expect(CssSelectorCompound.matchesChain(CssSelectorCompound.parseChain("p:not(.lead)"), p2)).toBe(true)
        expect(CssSelectorCompound.matchesChain(CssSelectorCompound.parseChain("p:not(.lead)"), p1)).toBe(false)
    }

    it("evaluatesAnPlusBAndSpecificityEdgeCases") {
        expect(CssSelectorCompound.parseAnPlusB("")).toBeNull()
        expect(CssSelectorCompound.parseAnPlusB("odd")).toEqual(2 to 1)
        expect(CssSelectorCompound.parseAnPlusB("even")).toEqual(2 to 0)
        expect(CssSelectorCompound.parseAnPlusB("3")).toEqual(0 to 3)
        expect(CssSelectorCompound.parseAnPlusB("+2n-1")).toEqual(2 to -1)
        expect(CssSelectorCompound.parseAnPlusB("-n+3")).toEqual(-1 to 3)
        expect(CssSelectorCompound.parseAnPlusB("bad")).toBeNull()

        expect(CssSelectorCompound.matchesAnPlusB(2, 1, 0)).toBe(false)
        expect(CssSelectorCompound.matchesAnPlusB(0, 3, 3)).toBe(true)
        expect(CssSelectorCompound.matchesAnPlusB(0, 3, 2)).toBe(false)
        expect(CssSelectorCompound.matchesAnPlusB(-1, 3, 1)).toBe(true)
        expect(CssSelectorCompound.matchesAnPlusB(-1, 3, 4)).toBe(false)

        expect(CssSelectorCompound.computeSpecificity("")).toEqual(0)
        expect(CssSelectorCompound.computeSpecificity("*")).toEqual(0)
        expect(CssSelectorCompound.computeSpecificity(":where(#id, .cls)")).toEqual(0)
        expect(CssSelectorCompound.computeSpecificity(":is(#a, .b)")).toEqual(10000)
        expect(CssSelectorCompound.computeSpecificity("div:not(.active)")).toEqual(101)
        expect(CssSelectorCompound.computeSpecificity("li:nth-child(2n of #item)")).toEqual(10101)
        expect(CssSelectorCompound.computeSpecificity("div:has(> #child)")).toEqual(10001)
        expect(CssSelectorCompound.computeSpecificity(".a, #b")).toEqual(10000)
    }

    it("resolvesCustomPropertiesWithFallbacksCyclesAndBootstrapDefaults") {
        // No var() fast path
        expect(CssCustomPropertyUtil.substituteVars("16px", emptyMap())).toEqual("16px")

        // Nested fallback and quoted commas
        val nested = CssCustomPropertyUtil.substituteVars(
            rawValue = """VAR(--missing, var(--also-missing, "a, b"))""",
            variables = emptyMap()
        )
        expect(nested).toEqual(""""a, b"""")

        // Unclosed var( paren leaves tail intact
        expect(CssCustomPropertyUtil.substituteVars("calc(10px + var(--x", mapOf("--x" to "5px")))
            .toEqual("calc(10px + var(--x")

        // Cyclic guard with and without fallback
        val cyclicVars = mapOf(
            "--a" to "var(--b)",
            "--b" to "var(--a, 12px)"
        )
        val cyclicResolved = CssCustomPropertyUtil.substituteVars("var(--a)", cyclicVars)
        expect(cyclicResolved).toEqual("12px")

        val pureCycle = mapOf("--x" to "var(--y)", "--y" to "var(--x)")
        expect(CssCustomPropertyUtil.substituteVars("var(--x)", pureCycle)).toEqual("var(--x)")

        // maxDepth guard
        expect(CssCustomPropertyUtil.substituteVars("var(--d1)", mapOf("--d1" to "var(--d2)", "--d2" to "8px"), maxDepth = 1))
            .toEqual("var(--d2)")

        // resolveVariableMap merges inherited + local, strips !important, resolves built-in dark/light --bs-*
        val emptyResolved = CssCustomPropertyUtil.resolveVariableMap(emptyMap(), emptyMap())
        expect(emptyResolved.isEmpty()).toBe(true)

        val resolvedDark = CssCustomPropertyUtil.resolveVariableMap(
            inherited = mapOf("--base" to "10px", "--border" to "var(--bs-border-color)"),
            localDeclarations = mapOf(
                "--panel-bg" to "var(--bs-body-bg) !important",
                "--pad" to "var(--base)",
                "color" to "#ffffff"
            ),
            isDarkTheme = true
        )
        expect(resolvedDark["--panel-bg"]).toEqual("#212529")
        expect(resolvedDark["--border"]).toEqual("#495057")
        expect(resolvedDark["--pad"]).toEqual("10px")
        expect(resolvedDark.containsKey("color")).toBe(false)

        val lightText = CssCustomPropertyUtil.substituteVars("var(--bs-secondary-color)", emptyMap(), isDarkTheme = false)
        val darkText = CssCustomPropertyUtil.substituteVars("var(--bs-tertiary-color)", emptyMap(), isDarkTheme = true)
        expect(lightText).toEqual("rgba(33, 37, 41, 0.75)")
        expect(darkText).toEqual("rgba(222, 226, 230, 0.5)")
    }
}
