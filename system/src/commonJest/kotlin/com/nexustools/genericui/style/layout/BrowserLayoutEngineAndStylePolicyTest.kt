package com.nexustools.genericui.style.layout

import com.nexustools.genericui.component.action.Button
import com.nexustools.genericui.component.action.DropdownButton
import com.nexustools.genericui.component.action.FloatingActionButton
import com.nexustools.genericui.component.action.IconButton
import com.nexustools.genericui.component.action.SplitDropdownButton
import com.nexustools.genericui.component.action.styled.StyledButton
import com.nexustools.genericui.component.action.ToggleButton
import com.nexustools.genericui.component.action.Toolbar
import com.nexustools.genericui.component.composite.Composite
import com.nexustools.genericui.component.dialog.DialogWindow
import com.nexustools.genericui.component.feedback.Alert
import com.nexustools.genericui.component.feedback.Banner
import com.nexustools.genericui.component.feedback.ProgressBar
import com.nexustools.genericui.component.feedback.Spinner
import com.nexustools.genericui.component.feedback.Toast
import com.nexustools.genericui.component.form.CheckBox
import com.nexustools.genericui.component.form.ComboBox
import com.nexustools.genericui.component.form.RadioButton
import com.nexustools.genericui.component.form.RangeSlider
import com.nexustools.genericui.component.form.Select
import com.nexustools.genericui.component.form.Slider
import com.nexustools.genericui.component.form.styled.StyledSlider
import com.nexustools.genericui.component.form.Switch
import com.nexustools.genericui.component.form.TextArea
import com.nexustools.genericui.component.form.TextField
import com.nexustools.genericui.component.form.styled.StyledTextArea
import com.nexustools.genericui.component.form.styled.StyledTextField
import com.nexustools.genericui.component.layout.AspectRatioContainer
import com.nexustools.genericui.component.layout.Container
import com.nexustools.genericui.component.layout.HybridColumnLayout
import com.nexustools.genericui.component.layout.HybridSplitNavigationLayout
import com.nexustools.genericui.component.layout.LayerAlignment
import com.nexustools.genericui.component.layout.LayeredContainer
import com.nexustools.genericui.component.layout.LayoutBackendTarget
import com.nexustools.genericui.component.layout.ScrollView
import com.nexustools.genericui.component.layout.StackConstraint
import com.nexustools.genericui.component.layout.styled.StyledContainer
import com.nexustools.genericui.component.layout.VStack
import com.nexustools.genericui.component.lazy.LazyList
import com.nexustools.genericui.component.navigation.Navbar
import com.nexustools.genericui.component.surface.Accordion
import com.nexustools.genericui.component.surface.Card
import com.nexustools.genericui.component.surface.CollapsiblePanel
import com.nexustools.genericui.component.surface.Jumbotron
import com.nexustools.genericui.component.surface.ListGroup
import com.nexustools.genericui.component.surface.ListGroupItem
import com.nexustools.genericui.component.surface.styled.StyledComponent
import com.nexustools.genericui.component.surface.Well
import com.nexustools.genericui.component.tabs.Tab
import com.nexustools.genericui.component.tabs.TabContainer
import com.nexustools.genericui.component.typography.Badge
import com.nexustools.genericui.core.AbstractComponent
import com.nexustools.genericui.core.NativeImpl
import com.nexustools.genericui.enums.bootstrap.BootstrapAspectRatio
import com.nexustools.genericui.enums.bootstrap.OverflowBehavior
import com.nexustools.genericui.enums.css.CalcOperator
import com.nexustools.genericui.enums.css.CssUnit
import com.nexustools.genericui.event.InputFocusManager
import com.nexustools.genericui.event.KeyEvent
import com.nexustools.genericui.event.PointerEvent
import com.nexustools.genericui.event.PopupMouseCaptureManager
import com.nexustools.genericui.event.WheelEvent
import com.nexustools.genericui.geometry.Rect
import com.nexustools.genericui.nativeimpl.layout.StyledContainerNativeImpl
import com.nexustools.genericui.style.color.RgbaColor
import com.nexustools.genericui.style.css.CalcExpression
import com.nexustools.genericui.style.css.CompiledSelectorSegment
import com.nexustools.genericui.style.css.CompiledStyleRule
import com.nexustools.genericui.style.css.ComponentStyle
import com.nexustools.genericui.style.css.ComputedStyle
import com.nexustools.genericui.style.css.CssCombinator
import com.nexustools.genericui.style.css.CssFilter
import com.nexustools.genericui.style.css.CssLength
import com.nexustools.genericui.style.css.CssProperty
import com.nexustools.genericui.style.css.CssResolveContext
import com.nexustools.genericui.style.css.CssRule
import com.nexustools.genericui.style.css.CssStyleSheet
import com.nexustools.genericui.style.css.PrecompiledStyleSheet
import com.nexustools.genericui.style.css.StyledVisualSpec
import com.nexustools.genericui.style.policy.AestheticStylePolicy
import com.nexustools.genericui.style.policy.StyleEngineMode
import com.nexustools.genericui.system.style.BlinkStyleEngine
import com.nexustools.genericui.system.style.BlinkStyleSheet
import kotlin.math.abs
import kotlin.math.roundToInt
import com.nexustools.knode.jest.dsl.JestSuite
import com.nexustools.knode.jest.dsl.JestSuiteNode
import com.nexustools.knode.jest.dsl.jestSuite

private fun findBoxForComponent(
    rootComponent: AbstractComponent,
    rootBox: ComputedLayoutBox,
    target: AbstractComponent,
    adapter: ComponentLayoutNodeAdapter
): ComputedLayoutBox? {
    if (rootComponent === target) return rootBox
    val children = adapter.childrenOf(rootComponent)
    for (i in children.indices) {
        val childBox = rootBox.children.getOrNull(i) ?: continue
        val found = findBoxForComponent(children[i], childBox, target, adapter)
        if (found != null) return found
    }
    return null
}

private class FixedBoundsStyledContainerNativeImpl(
    private val fixedBounds: Rect
) : StyledContainerNativeImpl<Unit> {
    override val nativeWidget: Unit = Unit
    override val componentClassPrefix: String = "styled-container"
    private var disposed = false
    private var classes = ""
    private var visible = true
    private var enabled = true
    private var tooltip: String? = null
    private var visuals = StyledVisualSpec()
    override val isDisposed: Boolean get() = disposed
    override fun dispose() { disposed = true }
    override fun setClass(className: String) { classes = className }
    override fun getClass(): String = classes
    override fun addClass(className: String) {}
    override fun removeClass(className: String) {}
    override fun hasClass(className: String): Boolean = false
    override fun setVisible(visible: Boolean) { this.visible = visible }
    override fun isVisible(): Boolean = visible
    override fun setEnabled(enabled: Boolean) { this.enabled = enabled }
    override fun isEnabled(): Boolean = enabled
    override fun setTooltipText(tooltip: String?) { this.tooltip = tooltip }
    override fun getTooltipText(): String? = tooltip
    override fun getBounds(): Rect = fixedBounds
    override fun applyComputedStyle(style: ComputedStyle) {}
    override fun addChildNative(childImpl: NativeImpl<*>, index: Int) {}
    override fun removeChildNative(childImpl: NativeImpl<*>) {}
    override fun clearChildrenNative() {}
    override fun setStyledVisuals(visuals: StyledVisualSpec) { this.visuals = visuals }
    override fun getStyledVisuals(): StyledVisualSpec = visuals
    override fun setOnClick(listener: (() -> Unit)?) {}
    override fun setOnDoubleClick(listener: (() -> Unit)?) {}
    override fun setOnContextMenu(listener: ((PointerEvent) -> Unit)?) {}
    override fun setOnPointerDown(listener: ((PointerEvent) -> Unit)?) {}
    override fun setOnPointerMove(listener: ((PointerEvent) -> Unit)?) {}
    override fun setOnPointerUp(listener: ((PointerEvent) -> Unit)?) {}
    override fun setOnWheel(listener: ((WheelEvent) -> Unit)?) {}
    override fun setOnKeyDown(listener: ((KeyEvent) -> Unit)?) {}
    override fun setOnKeyUp(listener: ((KeyEvent) -> Unit)?) {}
}

@JestSuite
val browserLayoutEngineAndStylePolicySuite: JestSuiteNode = jestSuite("BrowserLayoutEngineAndStylePolicyTest") {

    it("episodeCaster1440x900LayoutMatchesBrowserGeometryWithoutAspectRatioClamping") {

        val root = VStack(gapPx = 0).apply {
            style.width = CssLength.PERCENT_100
            style.height = CssLength.PERCENT_100
        }

        val navbar = Navbar(brandTitle = "Episode Caster")
        root.addChild(navbar, StackConstraint.FIXED)

        val mainColumns = HybridColumnLayout()
        mainColumns.updateViewport(viewportWidthDp = 1440, viewportHeightDp = 900, smallestScreenWidthDp = 900, isMobileTarget = false)

        // Left Column (8/12): 16:9 Video AspectRatioContainer + MediaControlBar
        val leftCol = VStack(gapPx = 0).apply {
            style.height = CssLength.PERCENT_100
        }
        val videoAspectContainer = AspectRatioContainer(BootstrapAspectRatio.RATIO_16X9)
        val videoSurface = Container("div", "video-surface")
        val overlayLayer = LayeredContainer()
        val hudSurface = StyledContainer()
        val subtitleOverlay = StyledContainer().apply {
            style.backdropFilter = CssFilter.blur(CssLength.px(8f))
            style.width = CssLength.px(220)
            style.height = CssLength.px(36)
        }
        overlayLayer.addFillLayer(hudSurface)
        overlayLayer.addFloatingLayer(
            component = subtitleOverlay,
            alignment = LayerAlignment.BOTTOM_CENTER,
            bottomPx = 14
        )
        videoAspectContainer.addChild(videoSurface)
        videoAspectContainer.addChild(overlayLayer)

        val mediaControlBar = StyledContainer().apply {
            style.width = CssLength.PERCENT_100
            style.height = CssLength.px(84)
        }
        leftCol.addChild(videoAspectContainer, StackConstraint.FIXED)
        leftCol.addChild(mediaControlBar, StackConstraint.FIXED)

        // Right Column (4/12): HybridSplitNavigationLayout -> LayeredContainer -> LazyList + Binging button
        val splitNav = HybridSplitNavigationLayout(inColumnMode = true)
        val libraryLayered = LayeredContainer()
        val episodeLazyList = LazyList(estimatedItemExtentPx = 68f).apply {
            setItems(40, onLoadItem = { Container() })
        }
        val bingingFloatingButton = StyledButton("Binging").apply {
            style.width = CssLength.px(108)
            style.height = CssLength.px(40)
        }
        libraryLayered.addFillLayer(episodeLazyList)
        libraryLayered.addFloatingLayer(
            component = bingingFloatingButton,
            alignment = LayerAlignment.BOTTOM_END,
            rightPx = 20,
            bottomPx = 20
        )
        splitNav.addSection("episodes", "Episodes", content = libraryLayered)
        splitNav.addSection("podcasts", "Podcasts", content = Container())
        splitNav.addSection("downloads", "Downloads", content = Container())

        mainColumns.addColumn(
            id = "player",
            title = "Player",
            weight = 8f,
            colLg = 8,
            component = leftCol
        )
        mainColumns.addColumn(
            id = "library",
            title = "Library",
            weight = 4f,
            colLg = 4,
            component = splitNav.host
        )
        root.addChild(mainColumns.host, StackConstraint.EXPAND)

        val adapter = ComponentLayoutNodeAdapter()
        val engine = BrowserLayoutEngine.forComponents()
        val layoutTree = engine.computeLayout(root, Rect(0, 0, 1440, 900))

        // 1. Navbar is 1440x56 at top
        val navBox = findBoxForComponent(root, layoutTree, navbar, adapter)
        expect(navBox).toBeNotNull(); if (navBox == null) throw AssertionError("Expected navBox to be non-null")
        expect(navBox.borderBox).toEqual(Rect(0, 0, 1440, 56))

        // 2. Left column and right column have 8:4 (2:1) width ratio
        val leftColBox = findBoxForComponent(root, layoutTree, leftCol, adapter)
        val rightColBox = findBoxForComponent(root, layoutTree, splitNav.host, adapter)
        expect(leftColBox).toBeNotNull(); if (leftColBox == null) throw AssertionError("Expected leftColBox to be non-null")
        expect(rightColBox).toBeNotNull(); if (rightColBox == null) throw AssertionError("Expected rightColBox to be non-null")
        expect(leftColBox.borderBox.width).toEqual(960)
        expect(rightColBox.borderBox.width).toEqual(480)
        expect(leftColBox.borderBox.width + rightColBox.borderBox.width).toEqual(1440)

        // 3. 16:9 AspectRatioContainer height is derived from width * 9 / 16 (~537px), NEVER clamped to 430px
        val aspectBox = findBoxForComponent(root, layoutTree, videoAspectContainer, adapter)
        expect(aspectBox).toBeNotNull(); if (aspectBox == null) throw AssertionError("Expected aspectBox to be non-null")
        val expectedAspectHeight = (leftColBox.borderBox.width / (16f / 9f)).roundToInt()
        expect(aspectBox.borderBox.width).toEqual(leftColBox.borderBox.width)
        expect(aspectBox.borderBox.height).toEqual(expectedAspectHeight)
        expect(aspectBox.borderBox.height > 520).toBe(true)

        // 4. Subtitle overlay is horizontally centered and 14px above bottom of video overlay
        val overlayBox = findBoxForComponent(root, layoutTree, overlayLayer, adapter)
        val subtitleBox = findBoxForComponent(root, layoutTree, subtitleOverlay, adapter)
        expect(overlayBox).toBeNotNull(); if (overlayBox == null) throw AssertionError("Expected overlayBox to be non-null")
        expect(subtitleBox).toBeNotNull(); if (subtitleBox == null) throw AssertionError("Expected subtitleBox to be non-null")
        expect(overlayBox.borderBox).toEqual(aspectBox.borderBox)
        val expectedSubtitleX = overlayBox.paddingBox.x + ((overlayBox.paddingBox.width - 220) / 2f).roundToInt()
        val expectedSubtitleY = overlayBox.paddingBox.bottom - 14 - 36
        expect(abs(subtitleBox.borderBox.x - expectedSubtitleX) <= 1).toBe(true)
        expect(subtitleBox.borderBox.y).toEqual(expectedSubtitleY)

        // 5. LazyList fills 100% of the library LayeredContainer height below the 44px tab strip
        val libraryLayeredBox = findBoxForComponent(root, layoutTree, libraryLayered, adapter)
        val lazyListBox = findBoxForComponent(root, layoutTree, episodeLazyList, adapter)
        val bingingBox = findBoxForComponent(root, layoutTree, bingingFloatingButton, adapter)
        expect(libraryLayeredBox).toBeNotNull(); if (libraryLayeredBox == null) throw AssertionError("Expected libraryLayeredBox to be non-null")
        expect(lazyListBox).toBeNotNull(); if (lazyListBox == null) throw AssertionError("Expected lazyListBox to be non-null")
        expect(bingingBox).toBeNotNull(); if (bingingBox == null) throw AssertionError("Expected bingingBox to be non-null")
        expect(libraryLayeredBox.borderBox.height).toEqual(844 - 44)
        expect(lazyListBox.borderBox).toEqual(libraryLayeredBox.paddingBox)

        // 6. Binging floating button is anchored at bottom: 20px, right: 20px
        expect(bingingBox.borderBox.x).toEqual(libraryLayeredBox.paddingBox.right - 20 - 108)
        expect(bingingBox.borderBox.y).toEqual(libraryLayeredBox.paddingBox.bottom - 20 - 40)

        // 7. Hidden bottomNavigationBar in column mode has zero box and isVisibleInLayout == false
        val bottomNavBox = findBoxForComponent(root, layoutTree, splitNav.bottomNavigationBar, adapter)
        expect(bottomNavBox).toBeNotNull(); if (bottomNavBox == null) throw AssertionError("Expected bottomNavBox to be non-null")
        expect(bottomNavBox.isVisibleInLayout).toBe(false)
        expect(bottomNavBox.borderBox).toEqual(Rect.ZERO)

    }


    it("aestheticStylePolicyAndBackdropBlurBackendFiltering") {

        val styledContainer = StyledContainer()
        val styledButton = StyledButton("Play")
        val styledComponent = StyledComponent()
        val compositeControl = object : Composite("custom-composite") {}
        val styledSlider = StyledSlider()
        val styledTextField = StyledTextField()
        val styledTextArea = StyledTextArea()
        val glassOverlay = StyledContainer(classPrefix = "hud-overlay")
        val card = Card()
        val badge = Badge("NEW")
        val alert = Alert("Ready")
        val banner = Banner("Notice")
        val toast = Toast("Title", "Message")
        val listGroup = ListGroup()
        val listGroupItem = ListGroupItem()
        val jumbotron = Jumbotron()
        val well = Well()
        val plainButton = Button("Plain")
        val iconButton = IconButton("star")
        val toggleButton = ToggleButton("Pin")
        val fabButton = FloatingActionButton("plus")
        val plainContainer = Container()

        // Explicitly styled components (Styled* and Composite)
        for (comp in listOf(
            styledContainer,
            styledButton,
            styledComponent,
            compositeControl,
            styledSlider,
            styledTextField,
            styledTextArea,
            glassOverlay
        )) {
            expect(AestheticStylePolicy.isExplicitlyStyledComponent(comp)).toBe(true)
            expect(AestheticStylePolicy.supportsExtendedVisualStyles(comp, LayoutBackendTarget.WINDOWS)).toBe(true)
            expect(AestheticStylePolicy.supportsExtendedVisualStyles(comp, LayoutBackendTarget.ANDROID)).toBe(true)
            expect(AestheticStylePolicy.supportsExtendedVisualStyles(comp, LayoutBackendTarget.IPADOS)).toBe(true)
            expect(AestheticStylePolicy.supportsExtendedVisualStyles(comp, LayoutBackendTarget.WEB)).toBe(true)
            for (target in LayoutBackendTarget.entries) {
                expect(AestheticStylePolicy.supportsBackdropFilterBlur(comp, target)).toBe(true)
            }
            expect(AestheticStylePolicy.usesSystemThemeControlAppearance(comp, LayoutBackendTarget.WINDOWS)).toBe(false)
            expect(AestheticStylePolicy.usesSystemThemeControlAppearance(comp, LayoutBackendTarget.ANDROID)).toBe(false)
            expect(AestheticStylePolicy.usesSystemThemeControlAppearance(comp, LayoutBackendTarget.IPADOS)).toBe(false)
            expect(AestheticStylePolicy.usesSystemThemeControlAppearance(comp, LayoutBackendTarget.WEB)).toBe(false)
        }

        // Native-first Bootstrap non-controls & non-styled Button subclasses:
        // NOT explicitly styled, ignore extended aesthetic CSS on system backends, keep BootstrapType
        val nativeBootstrapNonControls = listOf(
            card,
            badge,
            alert,
            banner,
            toast,
            listGroup,
            listGroupItem,
            jumbotron,
            well
        )
        val nonStyledButtons = listOf(
            plainButton,
            iconButton,
            toggleButton,
            fabButton
        )
        for (comp in nativeBootstrapNonControls + nonStyledButtons) {
            expect(AestheticStylePolicy.isExplicitlyStyledComponent(comp)).toBe(false)
            expect(comp.acceptsAestheticSkinComponentStyles).toBe(false)
            expect(AestheticStylePolicy.supportsBootstrapColorOnSystemBackend(comp)).toBe(true)
            expect(AestheticStylePolicy.supportsExtendedVisualStyles(comp, LayoutBackendTarget.WINDOWS)).toBe(false)
            expect(AestheticStylePolicy.supportsExtendedVisualStyles(comp, LayoutBackendTarget.MACOS)).toBe(false)
            expect(AestheticStylePolicy.supportsExtendedVisualStyles(comp, LayoutBackendTarget.IOS)).toBe(false)
            expect(AestheticStylePolicy.supportsExtendedVisualStyles(comp, LayoutBackendTarget.ANDROID)).toBe(false)
            expect(AestheticStylePolicy.supportsExtendedVisualStyles(comp, LayoutBackendTarget.IPADOS)).toBe(false)
            expect(AestheticStylePolicy.supportsExtendedVisualStyles(comp, LayoutBackendTarget.WEB)).toBe(true)
            for (target in LayoutBackendTarget.entries) {
                expect(AestheticStylePolicy.supportsBackdropFilterBlur(comp, target)).toBe(target == LayoutBackendTarget.WEB)
            }
            expect(AestheticStylePolicy.usesSystemThemeControlAppearance(comp, LayoutBackendTarget.WINDOWS)).toBe(true)
            expect(AestheticStylePolicy.usesSystemThemeControlAppearance(comp, LayoutBackendTarget.ANDROID)).toBe(true)
            expect(AestheticStylePolicy.usesSystemThemeControlAppearance(comp, LayoutBackendTarget.IPADOS)).toBe(true)
            expect(AestheticStylePolicy.usesSystemThemeControlAppearance(comp, LayoutBackendTarget.WEB)).toBe(false)
        }
        for (btn in nonStyledButtons) {
            expect(AestheticStylePolicy.isStandardButtonComponent(btn)).toBe(true)
            expect(btn.acceptsTypographyComponentStyles).toBe(false)
        }

        // Standard system-themed non-Button controls & containers
        for (comp in listOf(plainContainer, TextField(), CheckBox())) {
            expect(AestheticStylePolicy.isExplicitlyStyledComponent(comp)).toBe(false)
            expect(AestheticStylePolicy.supportsExtendedVisualStyles(comp, LayoutBackendTarget.WINDOWS)).toBe(false)
            expect(AestheticStylePolicy.supportsExtendedVisualStyles(comp, LayoutBackendTarget.ANDROID)).toBe(false)
            expect(AestheticStylePolicy.supportsExtendedVisualStyles(comp, LayoutBackendTarget.IPADOS)).toBe(false)
            expect(AestheticStylePolicy.supportsExtendedVisualStyles(comp, LayoutBackendTarget.WEB)).toBe(true)
            for (target in LayoutBackendTarget.entries) {
                expect(AestheticStylePolicy.supportsBackdropFilterBlur(comp, target)).toBe(target == LayoutBackendTarget.WEB)
            }
            expect(AestheticStylePolicy.usesSystemThemeControlAppearance(comp, LayoutBackendTarget.WINDOWS)).toBe(true)
            expect(AestheticStylePolicy.usesSystemThemeControlAppearance(comp, LayoutBackendTarget.ANDROID)).toBe(true)
            expect(AestheticStylePolicy.usesSystemThemeControlAppearance(comp, LayoutBackendTarget.IOS)).toBe(true)
            expect(AestheticStylePolicy.usesSystemThemeControlAppearance(comp, LayoutBackendTarget.IPADOS)).toBe(true)
            expect(AestheticStylePolicy.usesSystemThemeControlAppearance(comp, LayoutBackendTarget.WEB)).toBe(false)
        }

        // Alien custom style engine host (StyleEngineMode.CUSTOM) enables ALL styles & BootstrapType on ALL components
        val alienHost = Container().apply {
            styleEngineMode = StyleEngineMode.CUSTOM
        }
        val alienCard = Card("Alien Card")
        val alienBtn = Button("Alien Button")
        val alienField = TextField()
        alienHost.addChild(alienCard)
        alienHost.addChild(alienBtn)
        alienHost.addChild(alienField)
        for (alienComp in listOf(alienHost, alienCard, alienBtn, alienField)) {
            expect(alienComp.isHostedInCustomStyleEngine()).toBe(true)
            for (target in LayoutBackendTarget.entries) {
                expect(AestheticStylePolicy.supportsBootstrapColor(alienComp, target)).toBe(true)
                expect(AestheticStylePolicy.supportsExtendedVisualStyles(alienComp, target)).toBe(true)
                expect(AestheticStylePolicy.supportsBackdropFilterBlur(alienComp, target)).toBe(true)
                expect(AestheticStylePolicy.usesSystemThemeControlAppearance(alienComp, target)).toBe(false)
            }
        }

        // BootstrapType policy: Button hierarchy & Bootstrap non-control components -> true
        val bootstrapEnabled = listOf(
            plainButton,
            iconButton,
            toggleButton,
            fabButton,
            styledButton,
            badge,
            alert,
            banner,
            toast,
            card,
            listGroup,
            listGroupItem,
            jumbotron,
            well
        )
        for (comp in bootstrapEnabled) {
            expect(AestheticStylePolicy.supportsBootstrapColorOnSystemBackend(comp)).toBe(true)
        }

        // Non-Button controls & generic styled containers/composites -> false on system backends
        val bootstrapDisabledOnSystem = listOf(
            styledContainer,
            styledComponent,
            glassOverlay,
            DropdownButton("Menu"),
            SplitDropdownButton("Run"),
            ProgressBar(),
            Spinner(),
            styledSlider,
            compositeControl,
            CheckBox(),
            RadioButton("a"),
            Switch(),
            Slider(),
            RangeSlider(),
            Select(),
            ComboBox(),
            TextField(),
            ScrollView(),
            TabContainer(),
            Tab(),
            Toolbar(),
            CollapsiblePanel("Section"),
            Accordion(),
            plainContainer
        )
        for (comp in bootstrapDisabledOnSystem) {
            expect(AestheticStylePolicy.supportsBootstrapColorOnSystemBackend(comp)).toBe(false)
            expect(AestheticStylePolicy.supportsBootstrapColor(comp, LayoutBackendTarget.WEB)).toBe(true)
        }

        // StyledVisualSpec backdrop-filter parsing & StyledContainer / StyledButton retention
        val sheet = CssStyleSheet.parse(
            """
            .hud-pill {
                background-color: rgba(15, 23, 42, 0.72);
                backdrop-filter: blur(14px);
                border-radius: 999px;
                box-shadow: 0px 4px 16px rgba(0, 0, 0, 0.45);
            }
            """.trimIndent()
        )
        styledContainer.addClass("hud-pill")
        styledContainer.applyStyleSheet(sheet)
        styledButton.addClass("hud-pill")
        styledButton.applyStyleSheet(sheet)
        glassOverlay.addClass("hud-pill")
        glassOverlay.applyStyleSheet(sheet)

        val containerSpec = styledContainer.resolveVisualSpec()
        expect(containerSpec.backdropBlurPx).toEqual(14f)
        expect(containerSpec.hasBackdropBlur).toBe(true)
        expect(containerSpec.hasBackdropFilter).toBe(true)
        expect(containerSpec.boxShadowBlurPx).toEqual(16f)
        expect(containerSpec.backgroundColor).toEqual(RgbaColor(15, 23, 42, 0.72f))

        val buttonSpec = styledButton.resolveBaseVisualSpec()
        expect(buttonSpec.backdropBlurPx).toEqual(14f)
        expect(buttonSpec.hasBackdropBlur).toBe(true)
        expect(buttonSpec.hasBackdropFilter).toBe(true)

        // All StyledContainer instances (even with custom classPrefix) retain backdrop-filter across all 9 backends
        val overlaySpec = glassOverlay.resolveVisualSpec()
        expect(overlaySpec.backdropBlurPx).toEqual(14f)
        expect(overlaySpec.hasBackdropBlur).toBe(true)
        expect(overlaySpec.hasBackdropFilter).toBe(true)
        expect(overlaySpec.backgroundColor).toBeNotNull()

        for (target in LayoutBackendTarget.entries) {
            val targetSpec = containerSpec.forBackend(target)
            expect(targetSpec.backdropBlurPx).toEqual(14f)
            expect(targetSpec.backdropFilter).toBeNotNull()
        }

        val strippedSpec = containerSpec.withoutBackdropFilter()
        expect(strippedSpec.backdropBlurPx).toBeNull()
        expect(strippedSpec.backdropFilter).toBeNull()
        expect(strippedSpec.backgroundColor).toEqual(RgbaColor(15, 23, 42, 0.72f))
        expect(strippedSpec.borderRadiusPx).toEqual(999f)

    }


    it("blinkStyleEngineResolvesPrecompiledRulesWithBucketedMatchingAndCache") {

        BlinkStyleEngine.clear()
        BlinkStyleEngine.ensureInstalled()

        val precompiled = object : PrecompiledStyleSheet {
            override val name: String = "test-blink"
            override val cssResourcePath: String = "test-blink.css"
            override val rawCss: String = ""
            override val compiledRules: List<CompiledStyleRule> = listOf(
                CompiledStyleRule(
                    selector = ".theme-dark",
                    specificity = CssRule.computeSpecificity(".theme-dark"),
                    style = ComponentStyle().apply {
                        color = RgbaColor(240, 244, 248, 255)
                        fontSize = CssLength.px(18f)
                    },
                    segments = listOf(
                        CompiledSelectorSegment(classes = setOf("theme-dark"))
                    )
                ),
                CompiledStyleRule(
                    selector = ".theme-dark .card-item",
                    specificity = CssRule.computeSpecificity(".theme-dark .card-item"),
                    style = ComponentStyle().apply {
                        backgroundColor = RgbaColor(30, 41, 59, 255)
                        paddingTop = CssLength.px(12f)
                        paddingBottom = CssLength.px(12f)
                    },
                    segments = listOf(
                        CompiledSelectorSegment(classes = setOf("theme-dark"), combinatorToNext = CssCombinator.DESCENDANT),
                        CompiledSelectorSegment(classes = setOf("card-item"))
                    )
                ),
                CompiledStyleRule(
                    selector = "#featured-card",
                    specificity = CssRule.computeSpecificity("#featured-card"),
                    style = ComponentStyle().apply {
                        backgroundColor = RgbaColor(59, 130, 246, 255)
                    },
                    segments = listOf(
                        CompiledSelectorSegment(id = "featured-card")
                    )
                )
            )
            override val styleSheet: CssStyleSheet by lazy {
                CssStyleSheet.precompiledFromCompiledRules(compiledRules)
            }
        }

        val blinkSheet = BlinkStyleSheet.fromPrecompiled(precompiled)
        BlinkStyleEngine.registerStyleSheet(blinkSheet)

        val root = Container("div", "theme-dark")
        val card1 = Container("div", "card-item")
        val card2 = Container("div", "card-item")
        val featured = Container("div", "card-item").apply {
            id = "featured-card"
        }
        root.addChild(card1)
        root.addChild(card2)
        root.addChild(featured)

        BlinkStyleEngine.resolveTree(root)

        // Inherited color & font-size from .theme-dark to children
        expect(card1.computedStyle?.textColor).toEqual(RgbaColor(240, 244, 248, 255))
        expect(card1.computedStyle?.fontSize?.resolvePx()).toEqual(18f)
        // Matched .theme-dark .card-item on card1 and card2 (card2 should hit MatchedPropertiesCache)
        expect(card1.computedStyle?.backgroundColor).toEqual(RgbaColor(30, 41, 59, 255))
        expect(card2.computedStyle?.backgroundColor).toEqual(RgbaColor(30, 41, 59, 255))
        expect(card1.computedStyle?.paddingTop).toEqual(CssLength.px(12))
        expect(BlinkStyleEngine.matchedPropertiesCache.hitCount >= 1L).toBe(true)

        // #featured-card overrides .theme-dark .card-item background-color due to higher ID specificity (1,0,0 > 0,2,0)
        expect(featured.computedStyle?.backgroundColor).toEqual(RgbaColor(59, 130, 246, 255))

    }


    it("popupMouseHookingDismissesPopupsOnOutsideClickAndTextInputFocusFiltersKeyEvents") {

        PopupMouseCaptureManager.clear()
        InputFocusManager.reset()

        var popupDismissedCount = 0
        val popup = StyledContainer().apply {
            nativeImpl = FixedBoundsStyledContainerNativeImpl(Rect(100, 100, 200, 150))
            nativeImplInitialized = true
            hookMouseWhenPopupVisible = true
            isVisible = false
            onPopupOutsideClickDismiss = {
                popupDismissedCount++
                isVisible = false
            }
        }

        // Becoming visible auto-registers with PopupMouseCaptureManager
        popup.isVisible = true
        expect(PopupMouseCaptureManager.hasActivePopup).toBe(true)

        // Clicking inside the popup bounds (150, 150) does NOT dismiss it
        val insideIntercepted = PopupMouseCaptureManager.interceptPointerDown(150f, 150f)
        expect(insideIntercepted).toBe(false)
        expect(popupDismissedCount).toEqual(0)
        expect(popup.isVisible).toBe(true)

        // Clicking outside the popup bounds (20, 20) dismisses it and intercepts the event
        val outsideIntercepted = PopupMouseCaptureManager.interceptPointerDown(20f, 20f)
        expect(outsideIntercepted).toBe(true)
        expect(popupDismissedCount).toEqual(1)
        expect(popup.isVisible).toBe(false)
        expect(PopupMouseCaptureManager.hasActivePopup).toBe(false)

        // DialogWindow defaults to dismissOnBackdropClick = true
        val dialog = DialogWindow(title = "Settings")
        expect(dialog.dismissOnBackdropClick).toBe(true)

        // Text-input focus filtering: non-text components ignore key events while typing in TextField/TextArea
        val textField = TextField()
        val textArea = TextArea()
        expect(textField.isTextInputComponent).toBe(true)
        expect(textArea.isTextInputComponent).toBe(true)
        expect(textField.ignoreKeyEventsWhenTypingInTextInput).toBe(false)
        expect(textArea.ignoreKeyEventsWhenTypingInTextInput).toBe(false)

        var shortcutTriggered = 0
        val shortcutListenerHost = Container().apply {
            expect(ignoreKeyEventsWhenTypingInTextInput).toBe(true)
            onKeyDown = {
                shortcutTriggered++
            }
        }

        // When no text input is focused, shortcut fires
        shortcutListenerHost.triggerKeyDown(KeyEvent(key = "Space", code = "Space", keyCode = 32))
        expect(shortcutTriggered).toEqual(1)

        // When TextField is focused, global/non-text component key listener is suppressed
        textField.isFocused = true
        expect(InputFocusManager.isTypingInTextInput).toBe(true)
        shortcutListenerHost.triggerKeyDown(KeyEvent(key = "Space", code = "Space", keyCode = 32))
        expect(shortcutTriggered).toEqual(1)

        // TextField's own key listener still fires while focused
        var textFieldKeyCount = 0
        textField.onKeyDown = { textFieldKeyCount++ }
        textField.triggerKeyDown(KeyEvent(key = "a", code = "KeyA", keyCode = 65))
        expect(textFieldKeyCount).toEqual(1)

        // Blurring TextField restores non-text component key events
        textField.isFocused = false
        expect(InputFocusManager.isTypingInTextInput).toBe(false)
        shortcutListenerHost.triggerKeyDown(KeyEvent(key = "Space", code = "Space", keyCode = 32))
        expect(shortcutTriggered).toEqual(2)

    }


    it("singlePropertyStyleUpdatesAndCalcPercentPxWorkInO1WithoutFullStyleReserialization") {

        val calcLen = CssLength.parse("calc(50% - 12px)")
        expect(calcLen).toBeNotNull(); if (calcLen == null) throw AssertionError("Expected calcLen to be non-null")
        expect(calcLen.calc).toBeNotNull()
        expect(calcLen.resolvePx(referencePx = 400f)).toEqual(188f)
        expect(calcLen.resolvePx(referencePx = 100f)).toEqual(38f)

        val mutatedProperties = mutableListOf<CssProperty>()
        val box = object : Container() {
            override fun onSingleInlineStylePropertyMutated(property: CssProperty) {
                super.onSingleInlineStylePropertyMutated(property)
                mutatedProperties.add(property)
            }
        }

        box.style.width = CssLength.PERCENT_100
        expect(mutatedProperties).toEqual(listOf(CssProperty.WIDTH))
        expect(box.style.width).toEqual(CssLength.PERCENT_100)

        box.style.minWidth = CssLength.px(240)
        expect(mutatedProperties.last()).toEqual(CssProperty.MIN_WIDTH)
        expect(box.computedStyle?.minWidth).toEqual(CssLength.px(240))
        expect(box.style.minWidth?.resolvePx()).toEqual(240f)

    }


    it("browserLayoutEngineResolvesDpSpCalcOverflowClipAndContainerScrollExtent") {

        val root = Container().apply {
            style.width = CssLength.px(400)
            style.height = CssLength.px(200)
            style.overflowX = OverflowBehavior.CLIP
            style.paddingLeft = CssLength(10f, CssUnit.DP)
        }
        val dpSpCalcChild = StyledComponent().apply {
            style.width = CssLength.calc(
                CalcExpression.BinaryOp(
                    CalcOperator.SUBTRACT,
                    CalcExpression.Literal(CssLength.percent(100f)),
                    CalcExpression.Literal(CssLength(20f, CssUnit.DP))
                )
            )
            style.height = CssLength(20f, CssUnit.SP)
        }
        val overflowChild = StyledComponent().apply {
            style.width = CssLength.px(520)
            style.height = CssLength.px(240)
        }
        root.addChild(dpSpCalcChild)
        root.addChild(overflowChild)

        val engine = BrowserLayoutEngine.forComponents(densityScale = 2f, fontScale = 1.5f)
        val layout = engine.computeLayout(root, Rect(0, 0, 800, 600))

        // paddingLeft = 10dp * 2.0 = 20px => contentBox.width = 400 - 20 = 380px
        expect(layout.padding.left).toEqual(20)
        expect(layout.contentBox.width).toEqual(380)
        // child width = 100% of 380 - 20dp*2 (40px) = 340px; height = 20sp * (2.0 * 1.5) = 60px
        expect(layout.children[0].borderBox.width).toEqual(340)
        expect(layout.children[0].borderBox.height).toEqual(60)
        // Default container overflowY (HIDDEN) + overflowX = CLIP + clipRect
        expect(layout.clipRect).toEqual(layout.paddingBox)
        expect(root.resolveEffectiveOverflowAxes()).toEqual(OverflowBehavior.CLIP to OverflowBehavior.HIDDEN)
        // Container scrollExtent covers overflowing child relative to paddingBox
        expect(layout.scrollWidth >= 540).toBe(true)
        expect(layout.scrollHeight >= 300).toBe(true)

    }
}
