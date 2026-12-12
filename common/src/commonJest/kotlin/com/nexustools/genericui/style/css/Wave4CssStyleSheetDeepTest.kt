package com.nexustools.genericui.style.css

import com.nexustools.genericui.component.layout.Container
import com.nexustools.genericui.component.typography.Label
import com.nexustools.genericui.style.color.RgbaColor
import com.nexustools.knode.jest.dsl.JestSuite
import com.nexustools.knode.jest.dsl.JestSuiteNode
import com.nexustools.knode.jest.dsl.jestSuite

private class W4SelectorNode(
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
    override val selectorIsChecked: Boolean = false,
    override val selectorInheritedCustomProperties: Map<String, String> = emptyMap()
) : CssSelectorNode {
    fun addChild(child: W4SelectorNode) {
        child.selectorParent = this
        selectorChildren.add(child)
    }
}

@JestSuite
val wave4CssStyleSheetDeepSuite: JestSuiteNode = jestSuite("Wave4CssStyleSheetDeepTest") {

    test("CssStyleSheet resolveStyleForNode pseudo-elements with interactive pseudos, focus-within, dark ancestor, and vars") {
        val sheet = CssStyleSheet.parse(
            """
            .card:focus-within { opacity: 0.9; }
            .card:focus { background-color: #ff1122; }
            .card:hover::before { color: #ff0000; opacity: 0.75; }
            .card:focus::after { color: #00ff00; }
            .card:active::before { color: #0000ff; }
            .card:disabled::after { opacity: 0.4; }
            .card:checked::before { opacity: 0.6; }
            .card::before { color: var(--w4-accent, #112233); }
            .card::after { color: #445566; }
            .card { color: #101010 !important; opacity: 1.0; }
            .card { color: #202020; }
            """.trimIndent()
        )

        val darkAncestor = W4SelectorNode(
            selectorTagName = "body",
            selectorClasses = setOf("bs-theme-dark")
        )
        val card = W4SelectorNode(
            selectorTagName = "div",
            selectorClasses = setOf("card"),
            selectorIsHovered = true,
            selectorIsFocused = false,
            selectorIsActive = true,
            selectorIsEnabled = true,
            selectorIsChecked = true,
            selectorInheritedCustomProperties = mapOf("--w4-accent" to "#abcdef")
        )
        val focusedChild = W4SelectorNode(
            selectorTagName = "input",
            selectorIsFocused = true
        )
        card.addChild(focusedChild)
        darkAncestor.addChild(card)

        val resolved = sheet.resolveStyleForNode(card, viewportWidthPx = 1024, isDarkThemeOverride = null)
        // !important keeps #101010
        expect(resolved.textColor).toEqual(RgbaColor(0x10, 0x10, 0x10, 255))
        // :focus-within resolves directly onto unfocused ancestor without false-triggering plain :focus
        expect(resolved.opacity).toBe(0.9f)
        expect(resolved.backgroundColor).toBeNull()
        // ::before matched with hover/active/checked
        expect(resolved.beforeStyle != null).toBe(true)
        expect(resolved.afterStyle != null).toBe(true)

        // Direct :focus + :focus-within active on node resolves both
        val directlyFocusedCard = W4SelectorNode(
            selectorTagName = "div",
            selectorClasses = setOf("card"),
            selectorIsFocused = true
        )
        darkAncestor.addChild(directlyFocusedCard)
        val resolvedFocused = sheet.resolveStyleForNode(directlyFocusedCard, viewportWidthPx = 1024, isDarkThemeOverride = null)
        expect(resolvedFocused.opacity).toBe(0.9f)
        expect(resolvedFocused.backgroundColor).toEqual(RgbaColor(0xff, 0x11, 0x22, 255))

        // Disabled card checks :disabled::after
        val disabledCard = W4SelectorNode(
            selectorTagName = "div",
            selectorClasses = setOf("card"),
            selectorIsEnabled = false
        )
        val resolvedDis = sheet.resolveStyleForNode(disabledCard, isDarkThemeOverride = false)
        expect(resolvedDis.afterStyle?.opacity).toBe(0.4f)

        // resolveStyleForClasses with dark ancestorChain
        val byClasses = sheet.resolveStyleForClasses(
            classes = setOf("card"),
            ancestorChain = listOf(setOf("bs-theme-dark")),
            viewportWidthPx = 1280
        )
        expect(byClasses.textColor).toEqual(RgbaColor(0x10, 0x10, 0x10, 255))
    }

    test("CssStyleSheet collectDescendantInvalidation and collectMediaInvalidation targeted vs whole-subtree paths") {
        val sheet = CssStyleSheet.parse(
            """
            .anc-a.anc-b:hover .sub-target { color: #ff0000; }
            .anc-a:not(.excluded):focus #sub-id { opacity: 0.5; }
            .anc-only span { color: #00aa00; }
            .anc-wild * { opacity: 0.8; }
            @media (min-width: 900px) {
                #media-id { color: #111111; }
                .media-cls { color: #222222; }
                section { color: #333333; }
                #anc-media * { opacity: 0.7; }
                .anc-media-cls * { opacity: 0.6; }
                article * { opacity: 0.5; }
            }
            """.trimIndent()
        )

        val ancComp = Container().apply {
            addClass("anc-a")
            addClass("anc-b")
            isHovered = true
            isFocused = true
        }
        val outSubClasses = linkedSetOf<String>()
        val outSubIds = linkedSetOf<String>()
        val outSubTags = linkedSetOf<String>()

        val mode1 = sheet.collectDescendantInvalidation(
            component = ancComp,
            changedClasses = listOf("anc-a", "pseudo:hover", "pseudo:focus"),
            outSubjectClasses = outSubClasses,
            outSubjectIds = outSubIds,
            outSubjectTags = outSubTags
        )
        expect(mode1).toBe(CssStyleSheet.DESCENDANT_INVALIDATION_TARGETED)
        expect("sub-target" in outSubClasses).toBe(true)
        expect("sub-id" in outSubIds).toBe(true)

        val wildComp = Container().apply { addClass("anc-wild") }
        val mode2 = sheet.collectDescendantInvalidation(
            component = wildComp,
            changedClasses = listOf("anc-wild"),
            outSubjectClasses = linkedSetOf(),
            outSubjectIds = linkedSetOf(),
            outSubjectTags = linkedSetOf()
        )
        expect(mode2).toBe(CssStyleSheet.DESCENDANT_INVALIDATION_WHOLE_SUBTREE)

        // collectMediaInvalidation across 600 -> 1200
        val mSubCls = linkedSetOf<String>()
        val mSubIds = linkedSetOf<String>()
        val mSubTags = linkedSetOf<String>()
        val mAncCls = linkedSetOf<String>()
        val mAncIds = linkedSetOf<String>()
        val mAncTags = linkedSetOf<String>()
        val mediaMode = sheet.collectMediaInvalidation(
            oldViewportWidthPx = 600,
            newViewportWidthPx = 1200,
            outSubjectClasses = mSubCls,
            outSubjectIds = mSubIds,
            outSubjectTags = mSubTags,
            outAncestorClasses = mAncCls,
            outAncestorIds = mAncIds,
            outAncestorTags = mAncTags
        )
        expect(mediaMode).toBe(CssStyleSheet.DESCENDANT_INVALIDATION_TARGETED)
        expect("media-id" in mSubIds).toBe(true)
        expect("media-cls" in mSubCls).toBe(true)
        expect("section" in mSubTags).toBe(true)
        expect("anc-media" in mAncIds).toBe(true)
        expect("anc-media-cls" in mAncCls).toBe(true)
        expect("article" in mAncTags).toBe(true)

        // Whole-subtree @media rule with universal * and no ancestor tokens
        val universalMediaSheet = CssStyleSheet.parse(
            """
            @media (min-width: 900px) {
                * { color: #999999; }
            }
            """.trimIndent()
        )
        val wholeMediaMode = universalMediaSheet.collectMediaInvalidation(
            oldViewportWidthPx = 600,
            newViewportWidthPx = 1200,
            outSubjectClasses = linkedSetOf(),
            outSubjectIds = linkedSetOf(),
            outSubjectTags = linkedSetOf()
        )
        expect(wholeMediaMode).toBe(CssStyleSheet.DESCENDANT_INVALIDATION_WHOLE_SUBTREE)

        // Verify Label with sheet
        val lbl = Label("Styled").apply { addClass("media-cls") }
        val compResolved = sheet.resolveSheetStyleForComponent(lbl, viewportWidthPx = 1200)
        expect(compResolved.textColor).toEqual(RgbaColor(0x22, 0x22, 0x22, 255))
    }
}
