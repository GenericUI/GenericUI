package com.nexustools.genericui.system.style

import com.nexustools.genericui.component.dialog.DialogWindow
import com.nexustools.genericui.component.overlay.Modal
import com.nexustools.genericui.style.color.RgbaColor
import com.nexustools.genericui.style.css.CssCombinator
import com.nexustools.genericui.style.css.CssProperty
import com.nexustools.knode.jest.dsl.JestSuite
import com.nexustools.knode.jest.dsl.JestSuiteNode
import com.nexustools.knode.jest.dsl.expect
import com.nexustools.knode.jest.dsl.jestSuite

@JestSuite
val blinkModalRootThemeSuite: JestSuiteNode = jestSuite("BlinkModalRootThemeTest") {

    beforeEach {
        BlinkStyleEngine.clear()
        BlinkStyleEngine.ensureInstalled()
    }

    afterEach {
        BlinkStyleEngine.clear()
    }

    it("injects synthetic genericui:app bs-theme-dark and bs-theme-light ancestors for root Modal and DialogWindow") {
        val darkModalRule = BlinkCompiledRule(
            selector = ".bs-theme-dark genericui:modal",
            selectorAtoms = arrayOf(
                BlinkSelectorAtom(classes = arrayOf("bs-theme-dark")),
                BlinkSelectorAtom(tagName = "genericui:modal", combinatorToLeft = CssCombinator.DESCENDANT)
            ),
            properties = arrayOf(BlinkPropertyEntry(CssProperty.BACKGROUND_COLOR, colorVal = RgbaColor(35, 42, 56, 255))),
            specificity = 11
        )
        val lightModalRule = BlinkCompiledRule(
            selector = ".bs-theme-light genericui:modal",
            selectorAtoms = arrayOf(
                BlinkSelectorAtom(classes = arrayOf("bs-theme-light")),
                BlinkSelectorAtom(tagName = "genericui:modal", combinatorToLeft = CssCombinator.DESCENDANT)
            ),
            properties = arrayOf(BlinkPropertyEntry(CssProperty.BACKGROUND_COLOR, colorVal = RgbaColor(255, 255, 255, 255))),
            specificity = 11
        )
        val darkDialogRule = BlinkCompiledRule(
            selector = ".bs-theme-dark genericui:dialogwindow",
            selectorAtoms = arrayOf(
                BlinkSelectorAtom(classes = arrayOf("bs-theme-dark")),
                BlinkSelectorAtom(tagName = "genericui:dialogwindow", combinatorToLeft = CssCombinator.DESCENDANT)
            ),
            properties = arrayOf(BlinkPropertyEntry(CssProperty.BACKGROUND_COLOR, colorVal = RgbaColor(35, 42, 56, 255))),
            specificity = 11
        )
        val lightDialogRule = BlinkCompiledRule(
            selector = ".bs-theme-light genericui:dialogwindow",
            selectorAtoms = arrayOf(
                BlinkSelectorAtom(classes = arrayOf("bs-theme-light")),
                BlinkSelectorAtom(tagName = "genericui:dialogwindow", combinatorToLeft = CssCombinator.DESCENDANT)
            ),
            properties = arrayOf(BlinkPropertyEntry(CssProperty.BACKGROUND_COLOR, colorVal = RgbaColor(255, 255, 255, 255))),
            specificity = 11
        )

        val ruleSet = BlinkRuleBucketMap.fromRules(listOf(darkModalRule, lightModalRule, darkDialogRule, lightDialogRule))

        val rootModal = Modal()
        val rootDialog = DialogWindow()
        expect(rootModal.parent).toBeNull()
        expect(rootDialog.parent).toBeNull()

        val darkModalMatches = BlinkStyleEngine.matchRulesForComponent(ruleSet, rootModal, isDarkTheme = true)
        expect(darkModalMatches.map { it.selector }).toEqual(listOf(".bs-theme-dark genericui:modal"))

        val lightModalMatches = BlinkStyleEngine.matchRulesForComponent(ruleSet, rootModal, isDarkTheme = false)
        expect(lightModalMatches.map { it.selector }).toEqual(listOf(".bs-theme-light genericui:modal"))

        val darkDialogMatches = BlinkStyleEngine.matchRulesForComponent(ruleSet, rootDialog, isDarkTheme = true)
        expect(darkDialogMatches.map { it.selector }).toEqual(listOf(".bs-theme-dark genericui:dialogwindow"))

        val lightDialogMatches = BlinkStyleEngine.matchRulesForComponent(ruleSet, rootDialog, isDarkTheme = false)
        expect(lightDialogMatches.map { it.selector }).toEqual(listOf(".bs-theme-light genericui:dialogwindow"))
    }
}
