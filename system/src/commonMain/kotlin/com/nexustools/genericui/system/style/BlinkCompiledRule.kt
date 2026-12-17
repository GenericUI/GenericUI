package com.nexustools.genericui.system.style

import com.nexustools.genericui.enums.system.BackendTarget
import com.nexustools.genericui.style.css.BackendStyleMask
import com.nexustools.genericui.style.css.CompiledStyleRule
import com.nexustools.genericui.style.css.ComponentStyle
import com.nexustools.genericui.style.css.CssCombinator

/**
 * Precompiled Blink CSS rule containing pre-parsed [BlinkSelectorAtom]s, strongly-typed
 * [BlinkPropertyEntry] values, and a pre-built [ComponentStyle].
 */
class BlinkCompiledRule(
    val selector: String,
    val selectorAtoms: Array<BlinkSelectorAtom>,
    val properties: Array<BlinkPropertyEntry> = emptyArray(),
    val style: ComponentStyle = ComponentStyle().also { s ->
        for (entry in properties) {
            BlinkStyleBuilder.applyPropertyEntry(s, entry)
        }
    },
    val specificity: Int,
    val sourceOrder: Int = 0,
    val mediaMinWidthPx: Int = -1,
    val mediaMaxWidthPx: Int = -1,
    val themeFilter: Int = 0,
    val backendMask: Int = BackendStyleMask.ALL,
    val cascadeLayer: Int = 0
) {
    val subjectAtom: BlinkSelectorAtom?
        get() = selectorAtoms.lastOrNull()

    val subjectPseudoMask: Int
        get() = subjectAtom?.pseudoStateMask ?: 0

    val pureThemeDescendantClass: String? = if (
        selectorAtoms.size == 2 &&
        (selectorAtoms[1].combinatorToLeft == null || selectorAtoms[1].combinatorToLeft == CssCombinator.DESCENDANT)
    ) {
        val anc = selectorAtoms[0]
        if (!anc.unmatchable &&
            anc.normalizedTagName == null &&
            anc.id == null &&
            anc.classes.size == 1 &&
            (anc.classes[0] == "bs-theme-dark" || anc.classes[0] == "bs-theme-light") &&
            anc.excludedClasses.isEmpty() &&
            anc.excludedIds.isEmpty() &&
            anc.normalizedExcludedTags.isEmpty() &&
            anc.pseudoStateMask == 0 &&
            anc.excludedPseudoStateMask == 0
        ) {
            anc.classes[0]
        } else {
            null
        }
    } else {
        null
    }

    val requiresFullAncestors: Boolean = selectorAtoms.size > 1 && pureThemeDescendantClass == null

    fun matchesBackend(target: BackendTarget?): Boolean =
        BackendStyleMask.matches(backendMask, target)

    fun matchesMediaWidth(viewportWidthPx: Int): Boolean {
        if (mediaMinWidthPx >= 0 && viewportWidthPx < mediaMinWidthPx) return false
        if (mediaMaxWidthPx >= 0 && viewportWidthPx > mediaMaxWidthPx) return false
        return true
    }

    fun matchesMediaAndTheme(viewportWidthPx: Int, isDarkTheme: Boolean): Boolean {
        if (!matchesMediaWidth(viewportWidthPx)) return false
        if (themeFilter == THEME_LIGHT_ONLY && isDarkTheme) return false
        if (themeFilter == THEME_DARK_ONLY && !isDarkTheme) return false
        return true
    }

    fun toCompiledStyleRule(): CompiledStyleRule {
        val pseudoClass = when (subjectPseudoMask) {
            BlinkSelectorAtom.PSEUDO_HOVER -> "hover"
            BlinkSelectorAtom.PSEUDO_FOCUS -> "focus"
            BlinkSelectorAtom.PSEUDO_ACTIVE -> "active"
            BlinkSelectorAtom.PSEUDO_DISABLED -> "disabled"
            BlinkSelectorAtom.PSEUDO_CHECKED -> "checked"
            BlinkSelectorAtom.PSEUDO_ENABLED -> "enabled"
            else -> null
        }
        return CompiledStyleRule(
            selector = selector,
            segments = selectorAtoms.mapIndexed { idx, atom ->
                atom.toCompiledSegment(selectorAtoms.getOrNull(idx + 1)?.combinatorToLeft)
            },
            style = style,
            specificity = specificity,
            mediaMinWidthPx = if (mediaMinWidthPx >= 0) mediaMinWidthPx else null,
            mediaMaxWidthPx = if (mediaMaxWidthPx >= 0) mediaMaxWidthPx else null,
            pseudoClass = pseudoClass,
            backendMask = backendMask
        )
    }

    companion object {
        const val THEME_ANY: Int = 0
        const val THEME_LIGHT_ONLY: Int = 1
        const val THEME_DARK_ONLY: Int = 2

        fun fromCompiledStyleRule(
            rule: CompiledStyleRule,
            fallbackOrder: Int = 0,
            cascadeLayer: Int = 0
        ): BlinkCompiledRule {
            val atoms = rule.segments.mapIndexed { idx, seg ->
                BlinkSelectorAtom.fromCompiledSegment(
                    seg = seg,
                    combinatorToLeft = rule.segments.getOrNull(idx - 1)?.combinatorToNext
                )
            }.toTypedArray()
            return BlinkCompiledRule(
                selector = rule.selector,
                selectorAtoms = atoms,
                properties = emptyArray(),
                style = rule.style,
                specificity = rule.specificity,
                sourceOrder = fallbackOrder,
                mediaMinWidthPx = rule.mediaMinWidthPx ?: -1,
                mediaMaxWidthPx = rule.mediaMaxWidthPx ?: -1,
                themeFilter = inferThemeFilter(atoms, rule.selector),
                backendMask = rule.backendMask,
                cascadeLayer = cascadeLayer
            )
        }

        private fun inferThemeFilter(atoms: Array<BlinkSelectorAtom>, rawSelector: String): Int {
            for (atom in atoms) {
                if ("bs-theme-dark" in atom.classes) return THEME_DARK_ONLY
                if ("bs-theme-light" in atom.classes) return THEME_LIGHT_ONLY
            }
            val lower = rawSelector.lowercase()
            if ("[data-bs-theme=\"dark\"]" in lower || "[data-bs-theme='dark']" in lower || "[data-bs-theme=dark]" in lower) {
                return THEME_DARK_ONLY
            }
            if ("[data-bs-theme=\"light\"]" in lower || "[data-bs-theme='light']" in lower || "[data-bs-theme=light]" in lower) {
                return THEME_LIGHT_ONLY
            }
            return THEME_ANY
        }
    }
}
