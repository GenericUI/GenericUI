package com.nexustools.genericui.system.style

import com.nexustools.genericui.component.composite.Composite
import com.nexustools.genericui.component.fragment.Fragment
import com.nexustools.genericui.component.shell.Application
import com.nexustools.genericui.core.AbstractComponent
import com.nexustools.genericui.core.GenericUI
import com.nexustools.genericui.enums.system.BackendTarget
import com.nexustools.genericui.enums.ui.ThemeMode
import com.nexustools.genericui.style.css.BackendStyleMask
import com.nexustools.genericui.style.css.CompiledStyleRule
import com.nexustools.genericui.style.css.ComputedStyle
import com.nexustools.genericui.style.css.CssCombinator
import com.nexustools.genericui.style.css.CssProperty
import com.nexustools.genericui.style.css.CssRule
import com.nexustools.genericui.style.css.CssStyleSheet
import com.nexustools.genericui.style.css.PrecompiledStyleSheet
import com.nexustools.genericui.style.css.StyleSheetRegistry
import com.nexustools.genericui.threading.PlatformReentrantLock
import com.nexustools.genericui.threading.withLock

/**
 * System-only Chromium Blink-modeled CSS selector matching and style resolution engine.
 *
 * Evaluates precompiled [BlinkRuleBucketMap]s right-to-left using [BlinkSelectorAtom]s and
 * [BlinkMatchedPropertiesCache] with zero runtime CSS string parsing.
 */
object BlinkStyleEngine {
    private data class BlinkAncestorSnapshot(
        val tag: String,
        val id: String?,
        val classes: Set<String>,
        val pseudoMask: Int
    )

    private val engineLock: PlatformReentrantLock = PlatformReentrantLock()
    private val WHITESPACE_REGEX = Regex("\\s+")
    private val activeSheets = mutableListOf<BlinkStyleSheet>()
    private val ruleSetsBySheet = linkedMapOf<CssStyleSheet, BlinkRuleBucketMap>()
    private val composedRuleSetCache = linkedMapOf<Triple<CssStyleSheet, Boolean, BackendTarget?>, BlinkRuleBucketMap>()
    private var lastComposedSheet: CssStyleSheet? = null
    private var lastComposedDark: Boolean = false
    private var lastComposedBackend: BackendTarget? = null
    private var lastComposedRuleSet: BlinkRuleBucketMap? = null
    private val knownNonRegistrySheets = HashSet<CssStyleSheet>()
    private var cachedCombinedActiveCssSheet: CssStyleSheet? = null
    private var initializingPrecompiledRegistry: Boolean = false
    val matchedPropertiesCache: BlinkMatchedPropertiesCache = BlinkMatchedPropertiesCache

    init {
        ensureInstalled()
    }

    fun ensureInstalled() {
        engineLock.withLock {
            installHooks()
            if (!initializingPrecompiledRegistry) {
                initializingPrecompiledRegistry = true
                try {
                    SystemPrecompiledStyleRegistry.ensureInitialized()
                } finally {
                    initializingPrecompiledRegistry = false
                }
            }
        }
    }

    private fun installHooks() {
        SystemCssAnimationController.ensureInstalled()
        if (CssStyleSheet.systemStyleResolverHook == null) {
            CssStyleSheet.systemStyleResolverHook = { sheet, component, tagName, viewportWidthPx ->
                val isDark = Application.current?.getResolvedTheme() == ThemeMode.DARK
                val ruleSet = resolveRuleSetForSheet(sheet, isDark)
                if (ruleSet != null) {
                    resolveStyleForComponent(ruleSet, component, tagName, viewportWidthPx)
                } else {
                    null
                }
            }
        }
        if (CssStyleSheet.systemMediaQueryBucketHook == null) {
            CssStyleSheet.systemMediaQueryBucketHook = { sheet, viewportWidthPx ->
                val isDark = Application.current?.getResolvedTheme() == ThemeMode.DARK
                resolveRuleSetForSheet(sheet, isDark)?.resolveMediaQueryBucket(viewportWidthPx)
            }
        }
        if (CssStyleSheet.systemIsClassReferencedHook == null) {
            CssStyleSheet.systemIsClassReferencedHook = { sheet, cls, checkAncestor ->
                val isDark = Application.current?.getResolvedTheme() == ThemeMode.DARK
                resolveRuleSetForSheet(sheet, isDark)?.let { ruleSet ->
                    if (checkAncestor) cls in ruleSet.referencedAncestorClasses else cls in ruleSet.referencedSubjectClasses
                }
            }
        }
        if (CssStyleSheet.systemCollectDescendantInvalidationHook == null) {
            CssStyleSheet.systemCollectDescendantInvalidationHook = { sheet, component, changedClasses, outSubjectClasses, outSubjectIds, outSubjectTags ->
                val appTheme = Application.current?.getResolvedTheme()
                val isDark = appTheme == ThemeMode.DARK
                resolveRuleSetForSheet(sheet, isDark)?.let { ruleSet ->
                    val normalizedTag = CssRule.normalizeSelectorTag(component.htmlTag.ifEmpty { "genericui:component" })
                    val baseClasses = collectElementClasses(component)
                    val classes = withAppThemeClassIfNeeded(normalizedTag, baseClasses, appTheme)
                    val needHover = component.isHovered && "pseudo:hover" !in classes
                    val needFocus = component.isFocused && "pseudo:focus" !in classes
                    val effectiveClasses = if (needHover || needFocus) {
                        LinkedHashSet(classes).apply {
                            if (needHover) add("pseudo:hover")
                            if (needFocus) add("pseudo:focus")
                        }
                    } else {
                        classes
                    }
                    ruleSet.collectDescendantInvalidation(
                        changedClasses = changedClasses,
                        ancestorNormalizedTag = normalizedTag,
                        ancestorId = component.id,
                        ancestorClasses = effectiveClasses,
                        outSubjectClasses = outSubjectClasses,
                        outSubjectIds = outSubjectIds,
                        outSubjectTags = outSubjectTags
                    )
                }
            }
        }
        if (CssStyleSheet.systemCollectMediaInvalidationHook == null) {
            CssStyleSheet.systemCollectMediaInvalidationHook = { sheet, oldVw, newVw, outClasses, outIds, outTags, outAncClasses, outAncIds, outAncTags ->
                val isDark = Application.current?.getResolvedTheme() == ThemeMode.DARK
                resolveRuleSetForSheet(sheet, isDark)?.collectMediaInvalidation(
                    oldViewportWidthPx = oldVw,
                    newViewportWidthPx = newVw,
                    outSubjectClasses = outClasses,
                    outSubjectIds = outIds,
                    outSubjectTags = outTags,
                    outAncestorClasses = outAncClasses,
                    outAncestorIds = outAncIds,
                    outAncestorTags = outAncTags
                )
            }
        }
        if (StyleSheetRegistry.onStyleSheetRegistered == null) {
            StyleSheetRegistry.onStyleSheetRegistered = { precompiled ->
                onPrecompiledStyleSheetRegistered(precompiled)
            }
            for (existing in StyleSheetRegistry.all()) {
                onPrecompiledStyleSheetRegistered(existing)
            }
        }
    }

    private fun resolveActiveBackendTarget(): BackendTarget =
        BackendStyleMask.resolveRuntimeBackendTarget(
            Application.current?.backendTarget,
            GenericUI.activeFactory?.backendTarget
        )

    private fun resolveRuleSetForSheet(sheet: CssStyleSheet, isDarkTheme: Boolean): BlinkRuleBucketMap? = engineLock.withLock {
        val activeBackend = resolveActiveBackendTarget()
        ruleSetsBySheet[sheet]?.let { return@withLock it.forBackend(activeBackend) }
        if (sheet.composedSheets.isNotEmpty()) {
            if (lastComposedSheet === sheet && lastComposedDark == isDarkTheme && lastComposedBackend == activeBackend) {
                lastComposedRuleSet?.let { return@withLock it }
            }
            val cacheKey = Triple(sheet, isDarkTheme, activeBackend)
            composedRuleSetCache[cacheKey]?.let { hit ->
                lastComposedSheet = sheet
                lastComposedDark = isDarkTheme
                lastComposedBackend = activeBackend
                lastComposedRuleSet = hit
                return@withLock hit
            }
            val mergedRules = ArrayList<BlinkCompiledRule>()
            var nextSourceOrder = 0
            for (child in sheet.composedSheets) {
                val childSet = resolveRuleSetForSheet(child, isDarkTheme)
                if (childSet != null) {
                    for (r in childSet.allRules) {
                        mergedRules.add(
                            BlinkCompiledRule(
                                selector = r.selector,
                                selectorAtoms = r.selectorAtoms,
                                properties = r.properties,
                                style = r.style,
                                specificity = r.specificity,
                                sourceOrder = nextSourceOrder++,
                                mediaMinWidthPx = r.mediaMinWidthPx,
                                mediaMaxWidthPx = r.mediaMaxWidthPx,
                                themeFilter = r.themeFilter,
                                backendMask = r.backendMask,
                                cascadeLayer = r.cascadeLayer
                            )
                        )
                    }
                } else if (child.rules.isNotEmpty()) {
                    for (cssRule in child.rules) {
                        if (!cssRule.matchesBackend(activeBackend)) continue
                        mergedRules.add(compileRawCssRule(cssRule, nextSourceOrder++, isDarkTheme))
                    }
                }
            }
            val combined = if (mergedRules.isEmpty()) {
                BlinkRuleBucketMap.EMPTY
            } else {
                BlinkRuleBucketMap.fromRules(mergedRules).forBackend(activeBackend)
            }
            if (composedRuleSetCache.size < 64) {
                composedRuleSetCache[cacheKey] = combined
            }
            lastComposedSheet = sheet
            lastComposedDark = isDarkTheme
            lastComposedBackend = activeBackend
            lastComposedRuleSet = combined
            return@withLock combined
        }
        if (sheet !in knownNonRegistrySheets) {
            val registryMatch = StyleSheetRegistry.all().firstOrNull { it.styleSheet === sheet }
            if (registryMatch != null) {
                onPrecompiledStyleSheetRegistered(registryMatch)
                ruleSetsBySheet[sheet]?.let { return@withLock it.forBackend(activeBackend) }
            } else if (knownNonRegistrySheets.size < 256) {
                knownNonRegistrySheets.add(sheet)
            }
        }
        null
    }

    private fun compileRawCssRule(
        rule: CssRule,
        sourceOrder: Int,
        isDarkTheme: Boolean
    ): BlinkCompiledRule {
        val style = rule.compiledStyle ?: BlinkStyleBuilder.componentStyleFromRule(rule, isDarkTheme)
        val compiled = CompiledStyleRule(
            selector = rule.selector,
            style = style,
            specificity = rule.specificity,
            sourceOrder = sourceOrder,
            mediaMinWidthPx = rule.mediaMinWidthPx,
            mediaMaxWidthPx = rule.mediaMaxWidthPx,
            backendMask = rule.backendMask
        )
        return BlinkCompiledRule.fromCompiledStyleRule(compiled, sourceOrder, cascadeLayer = rule.cascadeLayer)
    }

    private fun invalidateSheetResolutionCaches() {
        composedRuleSetCache.clear()
        lastComposedSheet = null
        lastComposedRuleSet = null
        knownNonRegistrySheets.clear()
        cachedCombinedActiveCssSheet = null
    }

    private fun onPrecompiledStyleSheetRegistered(precompiled: PrecompiledStyleSheet) {
        engineLock.withLock {
            invalidateSheetResolutionCaches()
            if (precompiled is BlinkStyleSheet) {
                registerStyleSheet(precompiled)
            } else if (precompiled.compiledRules.isNotEmpty()) {
                val ruleSet = BlinkRuleBucketMap.fromCompiledStyleRules(precompiled.compiledRules)
                registerRuleSet(precompiled.styleSheet, ruleSet)
            }
        }
    }

    fun registerStyleSheet(sheet: BlinkStyleSheet) {
        engineLock.withLock {
            ensureInstalled()
            if (!activeSheets.contains(sheet)) {
                activeSheets.add(sheet)
            }
            registerRuleSet(sheet.styleSheet, sheet.ruleSet)
            invalidateSheetResolutionCaches()
            BlinkMatchedPropertiesCache.invalidateAll()
        }
    }

    fun registerRuleSet(cssStyleSheet: CssStyleSheet, ruleSet: BlinkRuleBucketMap) {
        engineLock.withLock {
            ensureInstalled()
            ruleSetsBySheet[cssStyleSheet] = ruleSet
            invalidateSheetResolutionCaches()
            BlinkMatchedPropertiesCache.invalidateAll()
        }
    }

    fun unregisterStyleSheet(sheet: BlinkStyleSheet) {
        engineLock.withLock {
            activeSheets.remove(sheet)
            ruleSetsBySheet.remove(sheet.styleSheet)
            invalidateSheetResolutionCaches()
            BlinkMatchedPropertiesCache.invalidateAll()
        }
    }

    fun getActiveStyleSheets(): List<BlinkStyleSheet> = engineLock.withLock { activeSheets.toList() }

    fun clear() {
        engineLock.withLock {
            activeSheets.clear()
            ruleSetsBySheet.clear()
            invalidateSheetResolutionCaches()
            BlinkMatchedPropertiesCache.invalidateAll()
        }
    }

    fun collectElementClasses(component: AbstractComponent): LinkedHashSet<String> {
        component.cachedSelectorClasses?.let { return it }
        val classes = LinkedHashSet<String>()
        classes.addAll(component.getClasses())
        classes.addAll(component.bootstrap.toEnumClassSet(component.componentClassPrefix))
        if (component.componentClassPrefix.isNotBlank()) {
            for (prefixCls in component.componentClassPrefix.split(WHITESPACE_REGEX)) {
                if (prefixCls.isNotEmpty()) classes.add(prefixCls)
            }
        }
        component.cachedSelectorClasses = classes
        return classes
    }

    private fun componentPseudoMask(component: AbstractComponent): Int {
        var mask = if (component.isEnabled) BlinkSelectorAtom.PSEUDO_ENABLED else BlinkSelectorAtom.PSEUDO_DISABLED
        if (component.isHovered) mask = mask or BlinkSelectorAtom.PSEUDO_HOVER
        if (component.isFocused) mask = mask or BlinkSelectorAtom.PSEUDO_FOCUS
        if (component.isActivePressed) mask = mask or BlinkSelectorAtom.PSEUDO_ACTIVE
        return mask
    }

    private fun withAppThemeClassIfNeeded(
        normalizedTag: String,
        baseClasses: Set<String>,
        appTheme: ThemeMode?
    ): Set<String> {
        if (appTheme == null || normalizedTag != "genericui:app") return baseClasses
        if ("bs-theme-dark" in baseClasses || "bs-theme-light" in baseClasses) return baseClasses
        val themeClass = if (appTheme == ThemeMode.DARK) "bs-theme-dark" else "bs-theme-light"
        return LinkedHashSet(baseClasses).apply { add(themeClass) }
    }

    private fun resolveEffectiveTheme(
        appTheme: ThemeMode?,
        classes: Set<String>,
        ancestors: List<BlinkAncestorSnapshot>
    ): ThemeMode? {
        if ("bs-theme-dark" in classes) return ThemeMode.DARK
        if ("bs-theme-light" in classes) return ThemeMode.LIGHT
        for (i in ancestors.indices.reversed()) {
            val ancClasses = ancestors[i].classes
            if ("bs-theme-dark" in ancClasses) return ThemeMode.DARK
            if ("bs-theme-light" in ancClasses) return ThemeMode.LIGHT
        }
        return appTheme
    }

    private const val ANCESTOR_THEME_LIGHT_BIT = 1
    private const val ANCESTOR_THEME_DARK_BIT = 2
    private val ANCESTOR_THEME_SIGS = arrayOf("@t0", "@t1", "@t2", "@t3")

    private fun resolveEffectiveThemeAndAncestorMask(
        component: AbstractComponent,
        selfTag: String,
        selfClasses: Set<String>,
        appTheme: ThemeMode?
    ): Int {
        var hasAnyParent = false
        var hasAppRoot = false
        var hasExplicitThemeOnAncestors = false
        var ancMask = 0
        var nearestAncTheme: ThemeMode? = null
        var p = component.parent
        while (p != null) {
            hasAnyParent = true
            val pTag = CssRule.normalizeSelectorTag(p.htmlTag.ifEmpty { "genericui:component" })
            if (pTag == "genericui:app") {
                hasAppRoot = true
            }
            val pBaseClasses = collectElementClasses(p)
            val pHasDark = "bs-theme-dark" in pBaseClasses
            val pHasLight = "bs-theme-light" in pBaseClasses
            if (pHasDark || pHasLight) {
                hasExplicitThemeOnAncestors = true
                if (pHasDark) {
                    ancMask = ancMask or ANCESTOR_THEME_DARK_BIT
                    if (nearestAncTheme == null) nearestAncTheme = ThemeMode.DARK
                }
                if (pHasLight) {
                    ancMask = ancMask or ANCESTOR_THEME_LIGHT_BIT
                    if (nearestAncTheme == null) nearestAncTheme = ThemeMode.LIGHT
                }
            } else if (pTag == "genericui:app" && appTheme != null) {
                if (appTheme == ThemeMode.DARK) {
                    ancMask = ancMask or ANCESTOR_THEME_DARK_BIT
                    if (nearestAncTheme == null) nearestAncTheme = ThemeMode.DARK
                } else {
                    ancMask = ancMask or ANCESTOR_THEME_LIGHT_BIT
                    if (nearestAncTheme == null) nearestAncTheme = ThemeMode.LIGHT
                }
            }
            p = p.parent
        }
        val isRootModalOrDialog = selfTag == "genericui:modal" || selfTag == "genericui:dialogwindow"
        if (selfTag != "genericui:app" && !hasAppRoot && (component is Fragment || isRootModalOrDialog || hasAnyParent)) {
            if (appTheme != null && !hasExplicitThemeOnAncestors) {
                ancMask = ancMask or if (appTheme == ThemeMode.DARK) ANCESTOR_THEME_DARK_BIT else ANCESTOR_THEME_LIGHT_BIT
                if (nearestAncTheme == null) {
                    nearestAncTheme = if (appTheme == ThemeMode.DARK) ThemeMode.DARK else ThemeMode.LIGHT
                }
            }
        }
        val effectiveTheme = when {
            "bs-theme-dark" in selfClasses -> ThemeMode.DARK
            "bs-theme-light" in selfClasses -> ThemeMode.LIGHT
            nearestAncTheme != null -> nearestAncTheme
            else -> appTheme
        }
        val themeOrdinal = when (effectiveTheme) {
            ThemeMode.DARK -> 1
            ThemeMode.LIGHT -> 0
            ThemeMode.AUTO, null -> 2
        }
        return (themeOrdinal shl 4) or (ancMask and 3)
    }

    private fun buildAncestorSnapshots(
        component: AbstractComponent,
        appTheme: ThemeMode?
    ): List<BlinkAncestorSnapshot> {
        val list = ArrayList<BlinkAncestorSnapshot>()
        var p = component.parent
        while (p != null) {
            val pTag = CssRule.normalizeSelectorTag(p.htmlTag.ifEmpty { "genericui:component" })
            val pClasses = withAppThemeClassIfNeeded(pTag, collectElementClasses(p), appTheme)
            list.add(BlinkAncestorSnapshot(pTag, p.id, pClasses, componentPseudoMask(p)))
            p = p.parent
        }
        val ordered = list.reversed().toMutableList()
        val selfTag = CssRule.normalizeSelectorTag(component.htmlTag.ifEmpty { "genericui:component" })
        val hasAppRoot = ordered.any { it.tag == "genericui:app" }
        val hasExplicitTheme = ordered.any { "bs-theme-dark" in it.classes || "bs-theme-light" in it.classes }
        val isRootModalOrDialog = selfTag == "genericui:modal" || selfTag == "genericui:dialogwindow"
        if (selfTag != "genericui:app" && !hasAppRoot && (component is Fragment || isRootModalOrDialog || ordered.isNotEmpty())) {
            val rootClasses = linkedSetOf<String>()
            if (appTheme != null && !hasExplicitTheme) {
                rootClasses.add(if (appTheme == ThemeMode.DARK) "bs-theme-dark" else "bs-theme-light")
            }
            ordered.add(0, BlinkAncestorSnapshot("genericui:app", null, rootClasses, BlinkSelectorAtom.PSEUDO_ENABLED))
        }
        return ordered
    }

    private fun matchesAtom(
        atom: BlinkSelectorAtom,
        normalizedTag: String,
        id: String?,
        classes: Set<String>,
        pseudoMask: Int,
        ignoreSubjectPseudos: Boolean,
        subjectEnabled: Boolean
    ): Boolean {
        if (atom.unmatchable) return false
        val reqId = atom.id
        if (reqId != null && !reqId.equals(id, ignoreCase = false)) {
            return false
        }
        val reqTag = atom.normalizedTagName
        if (reqTag != null && reqTag != normalizedTag) {
            return false
        }
        for (cls in atom.classes) {
            if (cls !in classes) return false
        }
        for (excluded in atom.excludedClasses) {
            if (excluded in classes) return false
        }
        if (atom.excludedIds.isNotEmpty() && id != null && id in atom.excludedIds) {
            return false
        }
        if (atom.normalizedExcludedTags.isNotEmpty() && normalizedTag in atom.normalizedExcludedTags) {
            return false
        }
        if (ignoreSubjectPseudos) {
            if ((atom.pseudoStateMask and BlinkSelectorAtom.PSEUDO_ENABLED) != 0 && !subjectEnabled) return false
            if ((atom.excludedPseudoStateMask and BlinkSelectorAtom.PSEUDO_DISABLED) != 0 && !subjectEnabled) return false
            if ((atom.excludedPseudoStateMask and BlinkSelectorAtom.PSEUDO_ENABLED) != 0 && subjectEnabled) return false
        } else {
            if ((pseudoMask and atom.pseudoStateMask) != atom.pseudoStateMask) return false
            if ((pseudoMask and atom.excludedPseudoStateMask) != 0) return false
        }
        return true
    }

    private fun matchesRuleRightToLeft(
        rule: BlinkCompiledRule,
        normalizedTag: String,
        id: String?,
        classes: Set<String>,
        subjectEnabled: Boolean,
        ancestors: List<BlinkAncestorSnapshot>
    ): Boolean {
        val atoms = rule.selectorAtoms
        if (atoms.isEmpty()) return false
        val subject = atoms[atoms.lastIndex]
        val subjectPseudoMask = if (subjectEnabled) BlinkSelectorAtom.PSEUDO_ENABLED else BlinkSelectorAtom.PSEUDO_DISABLED
        if (!matchesAtom(
                atom = subject,
                normalizedTag = normalizedTag,
                id = id,
                classes = classes,
                pseudoMask = subjectPseudoMask,
                ignoreSubjectPseudos = true,
                subjectEnabled = subjectEnabled
            )
        ) {
            return false
        }
        if (atoms.size == 1) return true

        var ancIdx = ancestors.lastIndex
        var atomIdx = atoms.lastIndex - 1
        var combinator = subject.combinatorToLeft ?: CssCombinator.DESCENDANT

        while (atomIdx >= 0) {
            if (ancIdx < 0) return false
            val atom = atoms[atomIdx]
            if (combinator == CssCombinator.CHILD) {
                val anc = ancestors[ancIdx]
                if (!matchesAtom(atom, anc.tag, anc.id, anc.classes, anc.pseudoMask, ignoreSubjectPseudos = false, subjectEnabled = true)) {
                    return false
                }
                ancIdx--
            } else {
                var matchedAt = -1
                var scan = ancIdx
                while (scan >= 0) {
                    val anc = ancestors[scan]
                    if (matchesAtom(atom, anc.tag, anc.id, anc.classes, anc.pseudoMask, ignoreSubjectPseudos = false, subjectEnabled = true)) {
                        matchedAt = scan
                        break
                    }
                    scan--
                }
                if (matchedAt < 0) return false
                ancIdx = matchedAt - 1
            }
            combinator = atom.combinatorToLeft ?: CssCombinator.DESCENDANT
            atomIdx--
        }
        return true
    }

    fun matchRulesForComponent(
        ruleSet: BlinkRuleBucketMap,
        component: AbstractComponent,
        tagName: String = component.htmlTag.ifEmpty { "genericui:component" },
        viewportWidthPx: Int = 1280,
        isDarkTheme: Boolean? = null
    ): List<BlinkCompiledRule> {
        val appTheme = when (isDarkTheme) {
            true -> ThemeMode.DARK
            false -> ThemeMode.LIGHT
            null -> Application.current?.getResolvedTheme()
        }
        val normalizedTag = CssRule.normalizeSelectorTag(tagName)
        val baseClasses = collectElementClasses(component)
        val classes = withAppThemeClassIfNeeded(normalizedTag, baseClasses, appTheme)
        val id = component.id
        val ancestors = buildAncestorSnapshots(component, appTheme)
        val effectiveTheme = resolveEffectiveTheme(appTheme, classes, ancestors)
        val effectiveDark = effectiveTheme == ThemeMode.DARK
        val subjectEnabled = component.isEnabled

        val candidates = LinkedHashSet<BlinkCompiledRule>()
        if (!id.isNullOrEmpty()) {
            ruleSet.idBuckets[id]?.let { bucket ->
                for (r in bucket) candidates.add(r)
            }
        }
        for (cls in classes) {
            ruleSet.classBuckets[cls]?.let { bucket ->
                for (r in bucket) candidates.add(r)
            }
        }
        ruleSet.tagBuckets[normalizedTag]?.let { bucket ->
            for (r in bucket) candidates.add(r)
        }
        for (r in ruleSet.directUniversalBucket) {
            candidates.add(r)
        }
        for (r in ruleSet.otherDescendantUniversalBucket) {
            candidates.add(r)
        }
        if (ruleSet.universalAncestorClasses.isNotEmpty()) {
            for (anc in ancestors) {
                for (cls in anc.classes) {
                    ruleSet.descendantUniversalByAncestorClass[cls]?.let { bucket ->
                        for (r in bucket) candidates.add(r)
                    }
                }
            }
        }

        if (candidates.isEmpty()) return emptyList()

        val matched = ArrayList<BlinkCompiledRule>(candidates.size)
        for (rule in candidates) {
            if (!rule.matchesMediaAndTheme(viewportWidthPx, effectiveDark)) continue
            if (matchesRuleRightToLeft(rule, normalizedTag, id, classes, subjectEnabled, ancestors)) {
                matched.add(rule)
            }
        }
        matched.sortWith(compareBy<BlinkCompiledRule> { it.cascadeLayer }.thenBy { it.specificity }.thenBy { it.sourceOrder })
        return matched
    }

    fun resolveStyleForComponent(
        ruleSet: BlinkRuleBucketMap,
        component: AbstractComponent,
        tagName: String = component.htmlTag.ifEmpty { "genericui:component" },
        viewportWidthPx: Int = 1280
    ): ComputedStyle {
        val appTheme = Application.current?.getResolvedTheme()
        val normalizedTag = CssRule.normalizeSelectorTag(tagName)
        val baseClasses = collectElementClasses(component)
        val classes = withAppThemeClassIfNeeded(normalizedTag, baseClasses, appTheme)
        val id = component.id

        var hasAnyCandidate = ruleSet.directUniversalBucket.isNotEmpty() || ruleSet.otherDescendantUniversalBucket.isNotEmpty()
        var hasAnyMediaRule = ruleSet.hasUnconstrainedUniversalMediaRules
        var needsFullAncestors = when (appTheme) {
            ThemeMode.DARK -> ruleSet.unconstrainedUniversalNeedsAncestorsDark
            ThemeMode.LIGHT -> ruleSet.unconstrainedUniversalNeedsAncestorsLight
            ThemeMode.AUTO, null -> ruleSet.unconstrainedUniversalNeedsAncestorsDark || ruleSet.unconstrainedUniversalNeedsAncestorsLight
        }
        if (!id.isNullOrEmpty()) {
            ruleSet.idBuckets[id]?.let { bucket ->
                if (bucket.isNotEmpty()) {
                    hasAnyCandidate = true
                    if (!hasAnyMediaRule && bucket.any { it.mediaMinWidthPx != -1 || it.mediaMaxWidthPx != -1 }) {
                        hasAnyMediaRule = true
                    }
                    if (!needsFullAncestors && bucket.any { it.requiresFullAncestors }) {
                        needsFullAncestors = true
                    }
                }
            }
        }
        for (cls in classes) {
            ruleSet.classBuckets[cls]?.let { bucket ->
                if (bucket.isNotEmpty()) {
                    hasAnyCandidate = true
                    if (!hasAnyMediaRule && bucket.any { it.mediaMinWidthPx != -1 || it.mediaMaxWidthPx != -1 }) {
                        hasAnyMediaRule = true
                    }
                    if (!needsFullAncestors && bucket.any { it.requiresFullAncestors }) {
                        needsFullAncestors = true
                    }
                }
            }
        }
        ruleSet.tagBuckets[normalizedTag]?.let { bucket ->
            if (bucket.isNotEmpty()) {
                hasAnyCandidate = true
                if (!hasAnyMediaRule && bucket.any { it.mediaMinWidthPx != -1 || it.mediaMaxWidthPx != -1 }) {
                    hasAnyMediaRule = true
                }
                if (!needsFullAncestors && bucket.any { it.requiresFullAncestors }) {
                    needsFullAncestors = true
                }
            }
        }
        var matchedUniversalAncBuckets: ArrayList<Array<BlinkCompiledRule>>? = null
        if (ruleSet.universalAncestorClasses.isNotEmpty()) {
            var p = component.parent
            while (p != null) {
                val pClasses = collectElementClasses(p)
                for (cls in pClasses) {
                    if (cls in ruleSet.universalAncestorClasses) {
                        val bucket = ruleSet.descendantUniversalByAncestorClass[cls] ?: continue
                        val list = matchedUniversalAncBuckets ?: ArrayList<Array<BlinkCompiledRule>>(2).also { matchedUniversalAncBuckets = it }
                        list.add(bucket)
                        hasAnyCandidate = true
                        if (!needsFullAncestors && bucket.any { it.requiresFullAncestors }) {
                            needsFullAncestors = true
                        }
                        if (!hasAnyMediaRule && bucket.any { it.mediaMinWidthPx != -1 || it.mediaMaxWidthPx != -1 }) {
                            hasAnyMediaRule = true
                        }
                    }
                }
                p = p.parent
            }
            val synthesizedThemeClass = when (appTheme) {
                ThemeMode.DARK -> "bs-theme-dark"
                ThemeMode.LIGHT -> "bs-theme-light"
                ThemeMode.AUTO, null -> null
            }
            if (synthesizedThemeClass != null && synthesizedThemeClass in ruleSet.universalAncestorClasses) {
                ruleSet.descendantUniversalByAncestorClass[synthesizedThemeClass]?.let { bucket ->
                    val list = matchedUniversalAncBuckets ?: ArrayList<Array<BlinkCompiledRule>>(2).also { matchedUniversalAncBuckets = it }
                    list.add(bucket)
                    hasAnyCandidate = true
                    if (!needsFullAncestors && bucket.any { it.requiresFullAncestors }) {
                        needsFullAncestors = true
                    }
                    if (!hasAnyMediaRule && bucket.any { it.mediaMinWidthPx != -1 || it.mediaMaxWidthPx != -1 }) {
                        hasAnyMediaRule = true
                    }
                }
            }
        }
        component.cachedSheetHasMediaRules = hasAnyMediaRule
        if (!hasAnyCandidate) {
            return ComputedStyle.EMPTY
        }

        val ancestors: List<BlinkAncestorSnapshot>
        val themeOrdinal: Int
        val ancMask: Int
        val ancSig: String
        if (needsFullAncestors) {
            ancestors = buildAncestorSnapshots(component, appTheme)
            val effectiveTheme = resolveEffectiveTheme(appTheme, classes, ancestors)
            themeOrdinal = when (effectiveTheme) {
                ThemeMode.DARK -> 1
                ThemeMode.LIGHT -> 0
                ThemeMode.AUTO, null -> 2
            }
            ancMask = 0
            ancSig = if (ancestors.isEmpty()) {
                ""
            } else {
                buildString {
                    for (anc in ancestors) {
                        append(anc.tag).append('#').append(anc.id ?: "").append(':').append(anc.pseudoMask).append('.')
                        for (c in anc.classes) append(c).append(',')
                        append('>')
                    }
                }
            }
        } else {
            ancestors = emptyList()
            val packed = resolveEffectiveThemeAndAncestorMask(component, normalizedTag, classes, appTheme)
            themeOrdinal = packed ushr 4
            ancMask = packed and 3
            ancSig = ANCESTOR_THEME_SIGS[ancMask]
        }
        val effectiveDark = (themeOrdinal == 1)
        val subjectEnabled = component.isEnabled
        val subjectPseudoCacheMask = if (subjectEnabled) BlinkSelectorAtom.PSEUDO_ENABLED else BlinkSelectorAtom.PSEUDO_DISABLED
        val mediaBucket = if (hasAnyMediaRule) ruleSet.resolveMediaQueryBucket(viewportWidthPx) else 0
        val cacheKey = BlinkMatchedPropertiesCache.buildKey(
            sheetId = ruleSet.hashCode(),
            tagName = normalizedTag,
            id = id,
            classes = classes,
            pseudoStateMask = subjectPseudoCacheMask,
            themeOrdinal = themeOrdinal,
            viewportWidthBucket = mediaBucket,
            ancestorSignature = ancSig
        )
        BlinkMatchedPropertiesCache.get(cacheKey)?.let { return it }

        val candidates = LinkedHashSet<BlinkCompiledRule>()
        if (!id.isNullOrEmpty()) {
            ruleSet.idBuckets[id]?.let { bucket ->
                for (r in bucket) candidates.add(r)
            }
        }
        for (cls in classes) {
            ruleSet.classBuckets[cls]?.let { bucket ->
                for (r in bucket) candidates.add(r)
            }
        }
        ruleSet.tagBuckets[normalizedTag]?.let { bucket ->
            for (r in bucket) candidates.add(r)
        }
        for (r in ruleSet.directUniversalBucket) {
            candidates.add(r)
        }
        for (r in ruleSet.otherDescendantUniversalBucket) {
            candidates.add(r)
        }
        matchedUniversalAncBuckets?.let { buckets ->
            for (bucket in buckets) {
                for (r in bucket) candidates.add(r)
            }
        }
        val matched = ArrayList<BlinkCompiledRule>(candidates.size)
        val subjectPseudoMask = if (subjectEnabled) BlinkSelectorAtom.PSEUDO_ENABLED else BlinkSelectorAtom.PSEUDO_DISABLED
        for (rule in candidates) {
            if (!rule.matchesMediaAndTheme(viewportWidthPx, effectiveDark)) continue
            val isMatch = if (needsFullAncestors) {
                matchesRuleRightToLeft(rule, normalizedTag, id, classes, subjectEnabled, ancestors)
            } else {
                val pureTheme = rule.pureThemeDescendantClass
                if (pureTheme != null) {
                    val reqBit = if (pureTheme == "bs-theme-dark") ANCESTOR_THEME_DARK_BIT else ANCESTOR_THEME_LIGHT_BIT
                    (ancMask and reqBit) != 0 &&
                        matchesAtom(
                            atom = rule.selectorAtoms[1],
                            normalizedTag = normalizedTag,
                            id = id,
                            classes = classes,
                            pseudoMask = subjectPseudoMask,
                            ignoreSubjectPseudos = true,
                            subjectEnabled = subjectEnabled
                        )
                } else {
                    matchesRuleRightToLeft(rule, normalizedTag, id, classes, subjectEnabled, ancestors)
                }
            }
            if (isMatch) {
                matched.add(rule)
            }
        }
        matched.sortWith(compareBy<BlinkCompiledRule> { it.cascadeLayer }.thenBy { it.specificity }.thenBy { it.sourceOrder })
        val computed = BlinkStyleBuilder.buildComputedStyleFromRules(matched)
        BlinkMatchedPropertiesCache.put(cacheKey, computed)
        return computed
    }

    private fun resolveCombinedActiveCssStyleSheet(): CssStyleSheet? = engineLock.withLock {
        if (activeSheets.isEmpty()) return@withLock null
        cachedCombinedActiveCssSheet?.let { return@withLock it }
        CssStyleSheet.combineCascade(activeSheets.map { it.styleSheet }).also {
            cachedCombinedActiveCssSheet = it
        }
    }

    fun resolveTree(
        root: AbstractComponent,
        viewportWidthPx: Int = 1280,
        parentStyle: ComputedStyle? = null
    ) {
        SystemCssAnimationController.ensureInstalled()
        val isInitialStyleSheet = root.lastAppliedStyleSheet == null
        val (combinedSheet, sheetsSnapshot) = engineLock.withLock {
            resolveCombinedActiveCssStyleSheet() to activeSheets.toList()
        }
        combinedSheet?.let { root.lastAppliedStyleSheet = it }
        val activeBackend = resolveActiveBackendTarget()
        var resolved = ComputedStyle.EMPTY
        for (sheet in sheetsSnapshot) {
            val fromSheet = resolveStyleForComponent(sheet.ruleSet.forBackend(activeBackend), root, viewportWidthPx = viewportWidthPx)
            resolved = resolved.mergeWith(fromSheet)
        }
        if (parentStyle != null) {
            resolved = resolved.copy(
                textColor = resolved.textColor ?: parentStyle.textColor,
                fontSize = resolved.fontSize ?: parentStyle.fontSize,
                fontFamily = resolved.fontFamily ?: parentStyle.fontFamily,
                fontWeight = resolved.fontWeight ?: parentStyle.fontWeight,
                fontWeightNumeric = resolved.fontWeightNumeric ?: parentStyle.fontWeightNumeric,
                fontStyle = resolved.fontStyle ?: parentStyle.fontStyle,
                lineHeight = resolved.lineHeight ?: parentStyle.lineHeight,
                letterSpacing = resolved.letterSpacing ?: parentStyle.letterSpacing,
                textAlign = resolved.textAlign ?: parentStyle.textAlign,
                textTransform = resolved.textTransform ?: parentStyle.textTransform,
                whiteSpace = resolved.whiteSpace ?: parentStyle.whiteSpace,
                visibility = resolved.visibility ?: parentStyle.visibility,
                cursor = resolved.cursor ?: parentStyle.cursor,
                pointerEvents = resolved.pointerEvents ?: parentStyle.pointerEvents
            )
        }
        if (!root.style.isEmpty()) {
            resolved = root.style.toComputedStyle(resolved)
        }
        root.applyResolvedSheetComputedStyle(resolved, isInitialStyleSheet = isInitialStyleSheet)
        if (root is com.nexustools.genericui.core.AbstractContainer) {
            for (child in root.children) {
                resolveTree(child, viewportWidthPx, resolved)
            }
        }
        if (root is Composite) {
            for (child in root.internalCompositeChildren()) {
                resolveTree(child, viewportWidthPx, resolved)
            }
        }
    }
}
