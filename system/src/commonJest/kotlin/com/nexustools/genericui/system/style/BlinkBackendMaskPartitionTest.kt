package com.nexustools.genericui.system.style

import com.nexustools.genericui.component.layout.styled.StyledContainer
import com.nexustools.genericui.component.shell.Application
import com.nexustools.genericui.component.surface.styled.StyledComponent
import com.nexustools.genericui.core.GenericUI
import com.nexustools.genericui.core.NativeFactory
import com.nexustools.genericui.enums.system.BackendTarget
import com.nexustools.genericui.enums.ui.ThemeMode
import com.nexustools.genericui.nativeimpl.action.ButtonNativeImpl
import com.nexustools.genericui.nativeimpl.action.DropdownNativeImpl
import com.nexustools.genericui.nativeimpl.action.StyledButtonNativeImpl
import com.nexustools.genericui.nativeimpl.content.ImageNativeImpl
import com.nexustools.genericui.nativeimpl.content.TableNativeImpl
import com.nexustools.genericui.nativeimpl.dialog.DialogWindowNativeImpl
import com.nexustools.genericui.nativeimpl.dialog.FileBrowserDialogNativeImpl
import com.nexustools.genericui.nativeimpl.dialog.StandardDialogsNativeImpl
import com.nexustools.genericui.nativeimpl.dock.DockAreaNativeImpl
import com.nexustools.genericui.nativeimpl.dock.DockGroupNativeImpl
import com.nexustools.genericui.nativeimpl.dock.DockPanelNativeImpl
import com.nexustools.genericui.nativeimpl.dock.DockWindowNativeImpl
import com.nexustools.genericui.nativeimpl.dock.DockWorkspaceNativeImpl
import com.nexustools.genericui.nativeimpl.dock.ToolPaletteNativeImpl
import com.nexustools.genericui.nativeimpl.document.BookContainerNativeImpl
import com.nexustools.genericui.nativeimpl.feedback.ProgressBarNativeImpl
import com.nexustools.genericui.nativeimpl.feedback.SpinnerNativeImpl
import com.nexustools.genericui.nativeimpl.form.CheckboxNativeImpl
import com.nexustools.genericui.nativeimpl.form.RangeSliderNativeImpl
import com.nexustools.genericui.nativeimpl.form.SelectNativeImpl
import com.nexustools.genericui.nativeimpl.form.StyledTextInputNativeImpl
import com.nexustools.genericui.nativeimpl.form.TextInputNativeImpl
import com.nexustools.genericui.nativeimpl.layout.ContainerNativeImpl
import com.nexustools.genericui.nativeimpl.layout.DividerNativeImpl
import com.nexustools.genericui.nativeimpl.layout.ScrollViewNativeImpl
import com.nexustools.genericui.nativeimpl.layout.StyledContainerNativeImpl
import com.nexustools.genericui.nativeimpl.lazy.LazyGridNativeImpl
import com.nexustools.genericui.nativeimpl.lazy.LazyListNativeImpl
import com.nexustools.genericui.nativeimpl.lazy.TreeViewNativeImpl
import com.nexustools.genericui.nativeimpl.navigation.BottomNavigationBarNativeImpl
import com.nexustools.genericui.nativeimpl.navigation.NavbarNativeImpl
import com.nexustools.genericui.nativeimpl.overlay.PopoverNativeImpl
import com.nexustools.genericui.nativeimpl.shell.ApplicationNativeImpl
import com.nexustools.genericui.nativeimpl.shell.ContextMenuNativeImpl
import com.nexustools.genericui.nativeimpl.shell.MenuBarNativeImpl
import com.nexustools.genericui.nativeimpl.shell.MenuItemNativeImpl
import com.nexustools.genericui.nativeimpl.shell.MenuNativeImpl
import com.nexustools.genericui.nativeimpl.shell.WindowNativeImpl
import com.nexustools.genericui.nativeimpl.system.NetworkMonitorNativeImpl
import com.nexustools.genericui.nativeimpl.system.PermissionManagerNativeImpl
import com.nexustools.genericui.nativeimpl.system.SystemTrayNativeImpl
import com.nexustools.genericui.nativeimpl.tabs.TabContainerNativeImpl
import com.nexustools.genericui.nativeimpl.tabs.TabNativeImpl
import com.nexustools.genericui.nativeimpl.typography.MarkdownViewNativeImpl
import com.nexustools.genericui.nativeimpl.typography.TextNativeImpl
import com.nexustools.genericui.style.color.RgbaColor
import com.nexustools.genericui.style.css.BackendStyleMask
import com.nexustools.genericui.style.css.CompiledSelectorSegment
import com.nexustools.genericui.style.css.CompiledStyleRule
import com.nexustools.genericui.style.css.ComponentStyle
import com.nexustools.genericui.style.css.CssCombinator
import com.nexustools.genericui.style.css.CssCornerRadii
import com.nexustools.genericui.style.css.CssLength
import com.nexustools.genericui.style.css.CssStyleSheet
import com.nexustools.knode.jest.dsl.JestSuite
import com.nexustools.knode.jest.dsl.JestSuiteNode
import com.nexustools.knode.jest.dsl.jestSuite

private class FakeBackendFactory(
    override val backendTarget: BackendTarget
) : NativeFactory {
    private fun unused(): Nothing = throw UnsupportedOperationException("Unused in test")
    override fun createApplication(): ApplicationNativeImpl<*> = unused()
    override fun createWindow(): WindowNativeImpl<*> = unused()
    override fun createMenuBar(): MenuBarNativeImpl<*> = unused()
    override fun createMenu(): MenuNativeImpl<*> = unused()
    override fun createMenuItem(checkable: Boolean, radio: Boolean): MenuItemNativeImpl<*> = unused()
    override fun createContextMenu(): ContextMenuNativeImpl<*> = unused()
    override fun createDockWorkspace(): DockWorkspaceNativeImpl<*> = unused()
    override fun createDockArea(): DockAreaNativeImpl<*> = unused()
    override fun createDockGroup(): DockGroupNativeImpl<*> = unused()
    override fun createDockPanel(): DockPanelNativeImpl<*> = unused()
    override fun createDockWindow(): DockWindowNativeImpl<*> = unused()
    override fun createToolPalette(): ToolPaletteNativeImpl<*> = unused()
    override fun createContainer(classPrefix: String): ContainerNativeImpl<*> = unused()
    override fun createStyledContainer(classPrefix: String, tagName: String): StyledContainerNativeImpl<*> = unused()
    override fun createBookContainer(): BookContainerNativeImpl<*> = unused()
    override fun createScrollView(): ScrollViewNativeImpl<*> = unused()
    override fun createDivider(): DividerNativeImpl<*> = unused()
    override fun createText(tagName: String, classPrefix: String): TextNativeImpl<*> = unused()
    override fun createMarkdownView(): MarkdownViewNativeImpl<*> = unused()
    override fun createImage(): ImageNativeImpl<*> = unused()
    override fun createTable(): TableNativeImpl<*> = unused()
    override fun createButton(classPrefix: String): ButtonNativeImpl<*> = unused()
    override fun createStyledButton(classPrefix: String): StyledButtonNativeImpl<*> = unused()
    override fun createDropdown(): DropdownNativeImpl<*> = unused()
    override fun createTextInput(multiline: Boolean): TextInputNativeImpl<*> = unused()
    override fun createStyledTextInput(multiline: Boolean, classPrefix: String): StyledTextInputNativeImpl<*> = unused()
    override fun createSelect(): SelectNativeImpl<*> = unused()
    override fun createCheckbox(switchStyle: Boolean, radioStyle: Boolean): CheckboxNativeImpl<*> = unused()
    override fun createRangeSlider(): RangeSliderNativeImpl<*> = unused()
    override fun createTab(closable: Boolean): TabNativeImpl<*> = unused()
    override fun createTabContainer(): TabContainerNativeImpl<*> = unused()
    override fun createNavbar(): NavbarNativeImpl<*> = unused()
    override fun createBottomNavigationBar(): BottomNavigationBarNativeImpl<*> = unused()
    override fun createProgressBar(): ProgressBarNativeImpl<*> = unused()
    override fun createSpinner(): SpinnerNativeImpl<*> = unused()
    override fun createPopover(): PopoverNativeImpl<*> = unused()
    override fun createDialogWindow(): DialogWindowNativeImpl<*> = unused()
    override fun createFileBrowserDialog(): FileBrowserDialogNativeImpl = unused()
    override fun createStandardDialogs(): StandardDialogsNativeImpl = unused()
    override fun createLazyList(): LazyListNativeImpl<*> = unused()
    override fun createLazyGrid(): LazyGridNativeImpl<*> = unused()
    override fun createTreeView(): TreeViewNativeImpl<*> = unused()
    override fun createPermissionManager(): PermissionManagerNativeImpl = unused()
    override fun createSystemTray(): SystemTrayNativeImpl = unused()
    override fun createNetworkMonitor(): NetworkMonitorNativeImpl = unused()
}

@JestSuite
val blinkBackendMaskPartitionSuite: JestSuiteNode = jestSuite("BlinkBackendMaskPartitionTest") {
    beforeEach {

        GenericUI.resetForTests()
        BlinkStyleEngine.clear()
        BlinkStyleEngine.ensureInstalled()

    }

    afterEach {

        BlinkStyleEngine.clear()
        GenericUI.resetForTests()

    }


    it("testForBackendZeroAllocationWhenAllRulesMatchAllBackends") {

        val compiled = listOf(
            CompiledStyleRule(
                selector = "#main-id",
                segments = CompiledSelectorSegment.parseChain("#main-id"),
                style = ComponentStyle().apply { opacity = 0.9f }
            ),
            CompiledStyleRule(
                selector = ".shared-card",
                segments = CompiledSelectorSegment.parseChain(".shared-card"),
                style = ComponentStyle().apply { borderRadius = CssCornerRadii.px(8f) }
            )
        )
        val bucketMap = BlinkRuleBucketMap.fromCompiledStyleRules(compiled)
        expect(bucketMap.hasBackendSpecificRules).toBe(false)
        expect(bucketMap.forBackend(null) === bucketMap).toBe(true)
        for (target in BackendTarget.entries) {
            expect(bucketMap.forBackend(target) === bucketMap).toBe(true)
        }

    }


    it("testForBackendExcludesForeignBackendRulesAcrossBucketsInvalidationAndBreakpoints") {

        val rules = listOf(
            CompiledStyleRule(
                selector = "#mac-header",
                segments = CompiledSelectorSegment.parseChain("#mac-header"),
                style = ComponentStyle().apply { height = CssLength.px(38) },
                backendMask = BackendStyleMask.MACOS
            ),
            CompiledStyleRule(
                selector = "#win-header",
                segments = CompiledSelectorSegment.parseChain("#win-header"),
                style = ComponentStyle().apply { height = CssLength.px(32) },
                backendMask = BackendStyleMask.WINDOWS
            ),
            CompiledStyleRule(
                selector = ".mac-pill",
                segments = CompiledSelectorSegment.parseChain(".mac-pill"),
                style = ComponentStyle().apply { borderRadius = CssCornerRadii.px(12f) },
                backendMask = BackendStyleMask.MACOS
            ),
            CompiledStyleRule(
                selector = ".win-pill",
                segments = CompiledSelectorSegment.parseChain(".win-pill"),
                style = ComponentStyle().apply { borderRadius = CssCornerRadii.px(4f) },
                mediaMinWidthPx = 960,
                backendMask = BackendStyleMask.WINDOWS
            ),
            CompiledStyleRule(
                selector = "button",
                segments = CompiledSelectorSegment.parseChain("button"),
                style = ComponentStyle().apply { opacity = 0.95f },
                backendMask = BackendStyleMask.IOS
            ),
            CompiledStyleRule(
                selector = "div",
                segments = CompiledSelectorSegment.parseChain("div"),
                style = ComponentStyle().apply { opacity = 0.85f },
                backendMask = BackendStyleMask.WINDOWS
            ),
            CompiledStyleRule(
                selector = "*",
                segments = CompiledSelectorSegment.parseChain("*"),
                style = ComponentStyle().apply { opacity = 0.75f },
                backendMask = BackendStyleMask.WEB
            ),
            CompiledStyleRule(
                selector = ".win-anc .shared-leaf",
                segments = listOf(
                    CompiledSelectorSegment(classes = setOf("win-anc"), combinatorToNext = CssCombinator.DESCENDANT),
                    CompiledSelectorSegment(classes = setOf("shared-leaf"))
                ),
                style = ComponentStyle().apply { opacity = 0.5f },
                backendMask = BackendStyleMask.WINDOWS
            ),
            CompiledStyleRule(
                selector = ".mac-anc .shared-leaf",
                segments = listOf(
                    CompiledSelectorSegment(classes = setOf("mac-anc"), combinatorToNext = CssCombinator.DESCENDANT),
                    CompiledSelectorSegment(classes = setOf("shared-leaf"))
                ),
                style = ComponentStyle().apply { opacity = 0.6f },
                mediaMaxWidthPx = 720,
                backendMask = BackendStyleMask.MACOS
            )
        )

        val fullMap = BlinkRuleBucketMap.fromCompiledStyleRules(rules)
        expect(fullMap.hasBackendSpecificRules).toBe(true)
        expect(fullMap.forBackend(null) === fullMap).toBe(true)

        val macMap = fullMap.forBackend(BackendTarget.MacOS)
        expect(macMap !== fullMap).toBe(true)
        expect(fullMap.forBackend(BackendTarget.MacOS) === macMap).toBe(true)
        expect(macMap.forBackend(BackendTarget.MacOS) === macMap).toBe(true)

        // ID, class, tag, universal buckets exclude foreign-backend rules
        expect("mac-header" in macMap.idBuckets).toBe(true)
        expect("win-header" in macMap.idBuckets).toBe(false)
        expect("mac-pill" in macMap.classBuckets).toBe(true)
        expect("win-pill" in macMap.classBuckets).toBe(false)
        expect("button" in macMap.tagBuckets).toBe(false)
        expect("div" in macMap.tagBuckets).toBe(false)
        expect(macMap.universalBucket.size).toEqual(0)

        // Subject & ancestor class tracking excludes foreign-backend rules
        expect("mac-pill" in macMap.referencedSubjectClasses).toBe(true)
        expect("win-pill" in macMap.referencedSubjectClasses).toBe(false)
        expect("mac-anc" in macMap.referencedAncestorClasses).toBe(true)
        expect("win-anc" in macMap.referencedAncestorClasses).toBe(false)

        // Descendant invalidation excludes foreign-backend rules
        val macOutClasses = linkedSetOf<String>()
        val macOutIds = linkedSetOf<String>()
        val macOutTags = linkedSetOf<String>()
        val winAncInvalidationOnMac = macMap.collectDescendantInvalidation(
            changedClasses = listOf("win-anc"),
            ancestorNormalizedTag = "genericui:container",
            ancestorId = null,
            ancestorClasses = setOf("win-anc"),
            outSubjectClasses = macOutClasses,
            outSubjectIds = macOutIds,
            outSubjectTags = macOutTags
        )
        expect(winAncInvalidationOnMac).toEqual(CssStyleSheet.DESCENDANT_INVALIDATION_NONE)
        expect(macOutClasses.isEmpty()).toBe(true)

        val winMap = fullMap.forBackend(BackendTarget.Windows)
        val winOutClasses = linkedSetOf<String>()
        val winAncInvalidationOnWin = winMap.collectDescendantInvalidation(
            changedClasses = listOf("win-anc"),
            ancestorNormalizedTag = "genericui:container",
            ancestorId = null,
            ancestorClasses = setOf("win-anc"),
            outSubjectClasses = winOutClasses,
            outSubjectIds = linkedSetOf(),
            outSubjectTags = linkedSetOf()
        )
        expect(winAncInvalidationOnWin).toEqual(CssStyleSheet.DESCENDANT_INVALIDATION_TARGETED)
        expect("shared-leaf" in winOutClasses).toBe(true)

        // Media breakpoints exclude foreign-backend rules
        expect(macMap.mediaBreakpoints.toList()).toEqual(listOf(720))
        expect(winMap.mediaBreakpoints.toList()).toEqual(listOf(960))
        expect(macMap.resolveMediaQueryBucket(1100)).toEqual(macMap.resolveMediaQueryBucket(900))

        // Unmatched backend reuses BlinkRuleBucketMap.EMPTY
        expect(fullMap.forBackend(BackendTarget.Android) === BlinkRuleBucketMap.EMPTY).toBe(true)

        // Direct targetBackend prefiltering on fromCompiledStyleRules
        val iosDirect = BlinkRuleBucketMap.fromCompiledStyleRules(rules, targetBackend = BackendTarget.IOS)
        expect("button" in iosDirect.tagBuckets).toBe(true)
        expect("mac-header" in iosDirect.idBuckets).toBe(false)
        expect("win-pill" in iosDirect.classBuckets).toBe(false)

        // Round-trip backendMask via BlinkCompiledRule <-> CompiledStyleRule
        val macRule = macMap.allRules.first { it.selector == "#mac-header" }
        expect(macRule.matchesBackend(BackendTarget.MacOS)).toBe(true)
        expect(macRule.matchesBackend(BackendTarget.Windows)).toBe(false)
        expect(macRule.toCompiledStyleRule().backendMask).toEqual(BackendStyleMask.MACOS)

    }


    it("testBlinkStyleEngineResolvesDistinctStylesAcrossBackendsAndComposedSheets") {

        try {
            val baseRules = listOf(
                CompiledStyleRule(
                    selector = ".titlebar",
                    style = ComponentStyle().apply {
                        height = CssLength.px(38)
                        backgroundColor = RgbaColor.fromHex("#112233")
                    },
                    backendMask = BackendStyleMask.MACOS
                ),
                CompiledStyleRule(
                    selector = ".titlebar",
                    style = ComponentStyle().apply {
                        height = CssLength.px(32)
                        backgroundColor = RgbaColor.fromHex("#223344")
                    },
                    backendMask = BackendStyleMask.WINDOWS
                ),
                CompiledStyleRule(
                    selector = ".titlebar",
                    style = ComponentStyle().apply {
                        height = CssLength.px(44)
                        backgroundColor = RgbaColor.fromHex("#334455")
                    },
                    backendMask = BackendStyleMask.IOS
                ),
                CompiledStyleRule(
                    selector = ".titlebar",
                    style = ComponentStyle().apply {
                        height = CssLength.px(48)
                        backgroundColor = RgbaColor.fromHex("#445566")
                    },
                    backendMask = BackendStyleMask.WEB
                ),
                CompiledStyleRule(
                    selector = ".btn",
                    style = ComponentStyle().apply {
                        borderRadius = CssCornerRadii.px(6f)
                    },
                    backendMask = BackendStyleMask.ALL
                )
            )
            val overrideRules = listOf(
                CompiledStyleRule(
                    selector = ".btn",
                    style = ComponentStyle().apply { borderRadius = CssCornerRadii.px(12f) },
                    backendMask = BackendStyleMask.MACOS
                ),
                CompiledStyleRule(
                    selector = ".btn",
                    style = ComponentStyle().apply { borderRadius = CssCornerRadii.px(2f) },
                    backendMask = BackendStyleMask.WINDOWS
                ),
                CompiledStyleRule(
                    selector = ".btn",
                    style = ComponentStyle().apply { borderRadius = CssCornerRadii.px(20f) },
                    backendMask = BackendStyleMask.IOS
                ),
                CompiledStyleRule(
                    selector = ".btn",
                    style = ComponentStyle().apply { borderRadius = CssCornerRadii.px(8f) },
                    backendMask = BackendStyleMask.WEB
                )
            )

            val baseBlinkSheet = object : BlinkStyleSheet() {
                override val name: String = "BaseBackendSheet"
                override val cssResourcePath: String = "test/base.css"
                override val ruleSet: BlinkRuleBucketMap = BlinkRuleBucketMap.fromCompiledStyleRules(baseRules)
            }
            val overrideBlinkSheet = object : BlinkStyleSheet() {
                override val name: String = "OverrideBackendSheet"
                override val cssResourcePath: String = "test/override.css"
                override val ruleSet: BlinkRuleBucketMap = BlinkRuleBucketMap.fromCompiledStyleRules(overrideRules)
            }

            BlinkStyleEngine.registerStyleSheet(baseBlinkSheet)
            BlinkStyleEngine.registerStyleSheet(overrideBlinkSheet)

            val combinedSheet = CssStyleSheet.combineCascade(
                listOf(baseBlinkSheet.styleSheet, overrideBlinkSheet.styleSheet)
            )

            data class ExpectedBackendStyle(
                val target: BackendTarget,
                val heightPx: Float,
                val bg: RgbaColor,
                val btnRadius: Float
            )

            val cases = listOf(
                ExpectedBackendStyle(BackendTarget.MacOS, 38f, RgbaColor(0x11, 0x22, 0x33, 255), 12f),
                ExpectedBackendStyle(BackendTarget.Windows, 32f, RgbaColor(0x22, 0x33, 0x44, 255), 2f),
                ExpectedBackendStyle(BackendTarget.IOS, 44f, RgbaColor(0x33, 0x44, 0x55, 255), 20f),
                ExpectedBackendStyle(BackendTarget.Web, 48f, RgbaColor(0x44, 0x55, 0x66, 255), 8f)
            )

            // Verify both composedRuleSetCache path (combinedSheet.applyToTree) and resolveTree path without clearing caches between switches
            val sharedTitlebar = StyledContainer("titlebar").apply { addClass("titlebar") }
            val sharedBtn = StyledComponent("btn").apply { addClass("btn") }
            sharedTitlebar.addChild(sharedBtn)

            for (case in cases) {
                GenericUI.activeFactory = FakeBackendFactory(case.target)
                combinedSheet.applyToTree(sharedTitlebar)
                expect(sharedTitlebar.computedStyle?.height?.resolvePx()).toEqual(case.heightPx)
                expect(sharedTitlebar.computedStyle?.backgroundColor).toEqual(case.bg)
                expect(sharedBtn.computedStyle?.borderRadius?.topLeft?.resolvePx()).toEqual(case.btnRadius)

                val treeTitlebar = StyledContainer("titlebar").apply { addClass("titlebar") }
                val treeBtn = StyledComponent("btn").apply { addClass("btn") }
                treeTitlebar.addChild(treeBtn)
                BlinkStyleEngine.resolveTree(treeTitlebar)
                expect(treeTitlebar.computedStyle?.height?.resolvePx()).toEqual(case.heightPx)
                expect(treeTitlebar.computedStyle?.backgroundColor).toEqual(case.bg)
                expect(treeBtn.computedStyle?.borderRadius?.topLeft?.resolvePx()).toEqual(case.btnRadius)
            }
        } finally {
            BlinkStyleEngine.clear()
            GenericUI.resetForTests()
        }

    }

    it("testThemeModeSelectorIsolationZeroLightLeakIntoDarkAndViceVersa") {
        val prevApp = Application.current
        try {
            val trackColorDark = RgbaColor.fromHex("#2B3448")
            val progressColorDark = RgbaColor.fromHex("#FF99AC")
            val trackColorLight = RgbaColor.fromHex("#F0D4DC")
            val progressColorLight = RgbaColor.fromHex("#FF4769")

            val compiledDarkDefault = listOf(
                CompiledStyleRule(
                    selector = ".seek-bar .styled-slider-track",
                    segments = listOf(
                        CompiledSelectorSegment(classes = setOf("seek-bar"), combinatorToNext = CssCombinator.DESCENDANT),
                        CompiledSelectorSegment(classes = setOf("styled-slider-track"))
                    ),
                    style = ComponentStyle().apply { backgroundColor = trackColorDark },
                    sourceOrder = 0
                ),
                CompiledStyleRule(
                    selector = ".seek-bar .styled-slider-progress",
                    segments = listOf(
                        CompiledSelectorSegment(classes = setOf("seek-bar"), combinatorToNext = CssCombinator.DESCENDANT),
                        CompiledSelectorSegment(classes = setOf("styled-slider-progress"))
                    ),
                    style = ComponentStyle().apply { backgroundColor = progressColorDark },
                    sourceOrder = 1
                ),
                CompiledStyleRule(
                    selector = "[data-bs-theme=\"light\"] .seek-bar .styled-slider-track",
                    segments = listOf(
                        CompiledSelectorSegment(classes = setOf("bs-theme-light"), combinatorToNext = CssCombinator.DESCENDANT),
                        CompiledSelectorSegment(classes = setOf("seek-bar"), combinatorToNext = CssCombinator.DESCENDANT),
                        CompiledSelectorSegment(classes = setOf("styled-slider-track"))
                    ),
                    style = ComponentStyle().apply { backgroundColor = trackColorLight },
                    sourceOrder = 2
                ),
                CompiledStyleRule(
                    selector = "[data-bs-theme=\"light\"] .seek-bar .styled-slider-progress",
                    segments = listOf(
                        CompiledSelectorSegment(classes = setOf("bs-theme-light"), combinatorToNext = CssCombinator.DESCENDANT),
                        CompiledSelectorSegment(classes = setOf("seek-bar"), combinatorToNext = CssCombinator.DESCENDANT),
                        CompiledSelectorSegment(classes = setOf("styled-slider-progress"))
                    ),
                    style = ComponentStyle().apply { backgroundColor = progressColorLight },
                    sourceOrder = 3
                ),
                // Reversed override to ensure [data-bs-theme="dark"] never leaks into light mode
                CompiledStyleRule(
                    selector = "[data-bs-theme=\"dark\"] .light-base-probe",
                    segments = listOf(
                        CompiledSelectorSegment(classes = setOf("bs-theme-dark"), combinatorToNext = CssCombinator.DESCENDANT),
                        CompiledSelectorSegment(classes = setOf("light-base-probe"))
                    ),
                    style = ComponentStyle().apply { backgroundColor = trackColorDark },
                    sourceOrder = 4
                ),
                CompiledStyleRule(
                    selector = ".light-base-probe",
                    segments = listOf(CompiledSelectorSegment(classes = setOf("light-base-probe"))),
                    style = ComponentStyle().apply { backgroundColor = trackColorLight },
                    sourceOrder = 5
                )
            )

            val compiledRuleSet = BlinkRuleBucketMap.fromCompiledStyleRules(compiledDarkDefault)
            val themeSheet = object : BlinkStyleSheet() {
                override val name: String = "ThemeIsolationTestSheet"
                override val cssResourcePath: String = "test/theme-isolation.css"
                override val ruleSet: BlinkRuleBucketMap = compiledRuleSet
                override val styleSheet: CssStyleSheet = CssStyleSheet(
                    rules = compiledDarkDefault.map { it.toCssRule() },
                    isPrecompiled = true
                ).also { sheet ->
                    BlinkStyleEngine.registerRuleSet(sheet, compiledRuleSet)
                }
            }
            BlinkStyleEngine.registerStyleSheet(themeSheet)

            val css = themeSheet.styleSheet
            val deepChain = listOf(
                setOf("genericui-app"),
                setOf("ec-receiver-hud-scrim"),
                setOf("seek-bar", "styled-slider")
            )

            // 1. Neutral (Application.current == null, no explicit theme token) keeps dark default without light leak
            Application.current = null
            expect(css.resolveStyleForClasses(setOf("styled-slider-track"), ancestorChain = deepChain).backgroundColor).toEqual(trackColorDark)
            expect(css.resolveStyleForClasses(setOf("styled-slider-progress"), ancestorChain = deepChain).backgroundColor).toEqual(progressColorDark)
            expect(css.resolveStyleForClasses(setOf("styled-slider-track"), ancestorChain = listOf(setOf("genericui-app", "bs-theme-dark"), setOf("ec-receiver-hud-scrim"), setOf("seek-bar"))).backgroundColor).toEqual(trackColorDark)
            expect(css.resolveStyleForClasses(setOf("styled-slider-track"), ancestorChain = listOf(setOf("genericui-app", "bs-theme-light"), setOf("ec-receiver-hud-scrim"), setOf("seek-bar"))).backgroundColor).toEqual(trackColorLight)
            expect(css.resolveStyleForClasses(setOf("styled-slider-progress"), ancestorChain = listOf(setOf("genericui-app", "bs-theme-light"), setOf("ec-receiver-hud-scrim"), setOf("seek-bar"))).backgroundColor).toEqual(progressColorLight)

            // 2. BlinkStyleEngine.resolveTree on real multi-level tree under explicit Dark vs Light containers
            fun buildTree(themeToken: String?): Triple<StyledContainer, StyledComponent, StyledComponent> {
                val root = StyledContainer("app").apply {
                    addClass("genericui-app")
                    if (themeToken != null) addClass(themeToken)
                }
                val hud = StyledContainer("hud").apply { addClass("ec-receiver-hud-scrim") }
                val seek = StyledContainer("seek").apply { addClass("seek-bar", "styled-slider") }
                val track = StyledComponent("track").apply { addClass("styled-slider-track") }
                val progress = StyledComponent("progress").apply { addClass("styled-slider-progress") }
                val probe = StyledComponent("probe").apply { addClass("light-base-probe") }
                seek.addChild(track)
                seek.addChild(progress)
                seek.addChild(probe)
                hud.addChild(seek)
                root.addChild(hud)
                return Triple(root, track, progress)
            }

            val (_, darkTrack, darkProgress) = buildTree("bs-theme-dark")
            BlinkStyleEngine.resolveTree(darkTrack.parent!!.parent!!.parent!!)
            expect(darkTrack.computedStyle?.backgroundColor).toEqual(trackColorDark)
            expect(darkProgress.computedStyle?.backgroundColor).toEqual(progressColorDark)

            val (neutralRoot, neutralTrack, neutralProgress) = buildTree(null)
            BlinkStyleEngine.resolveTree(neutralRoot)
            expect(neutralTrack.computedStyle?.backgroundColor).toEqual(trackColorDark)
            expect(neutralProgress.computedStyle?.backgroundColor).toEqual(progressColorDark)

            val (lightRoot, lightTrack, lightProgress) = buildTree("bs-theme-light")
            val lightProbe = (lightProgress.parent as StyledContainer).children.last()
            BlinkStyleEngine.resolveTree(lightRoot)
            expect(lightTrack.computedStyle?.backgroundColor).toEqual(trackColorLight)
            expect(lightProgress.computedStyle?.backgroundColor).toEqual(progressColorLight)
            expect(lightProbe.computedStyle?.backgroundColor).toEqual(trackColorLight)
        } finally {
            Application.current = prevApp
            BlinkStyleEngine.clear()
            GenericUI.resetForTests()
        }
    }
}
