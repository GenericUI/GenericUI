package com.nexustools.genericui.system.style

import com.nexustools.genericui.animation.Animator
import com.nexustools.genericui.component.composite.Composite
import com.nexustools.genericui.component.form.styled.StyledSlider
import com.nexustools.genericui.component.layout.Container
import com.nexustools.genericui.component.layout.styled.StyledContainer
import com.nexustools.genericui.component.surface.styled.StyledComponent
import com.nexustools.genericui.core.NativeImpl
import com.nexustools.genericui.enums.bootstrap.*
import com.nexustools.genericui.enums.css.CssCursor
import com.nexustools.genericui.enums.css.CssPosition
import com.nexustools.genericui.enums.css.CssPointerEvents
import com.nexustools.genericui.event.KeyEvent
import com.nexustools.genericui.event.PointerEvent
import com.nexustools.genericui.event.WheelEvent
import com.nexustools.genericui.geometry.Rect
import com.nexustools.genericui.nativeimpl.system.DefaultAnimationNativeImpl
import com.nexustools.genericui.style.color.RgbaColor
import com.nexustools.genericui.style.css.CompiledSelectorSegment
import com.nexustools.genericui.style.css.CompiledStyleRule
import com.nexustools.genericui.style.css.ComponentStyle
import com.nexustools.genericui.style.css.ComputedStyle
import com.nexustools.genericui.style.css.CssCombinator
import com.nexustools.genericui.style.css.CssLength
import com.nexustools.genericui.style.css.CssStyleSheet
import com.nexustools.genericui.style.css.CssTransform
import com.nexustools.genericui.style.css.CssTransformOp
import com.nexustools.genericui.style.layout.BrowserLayoutEngine
import com.nexustools.genericui.style.layout.ComponentLayoutNodeAdapter
import kotlin.math.abs
import com.nexustools.knode.jest.dsl.JestSuite
import com.nexustools.knode.jest.dsl.JestSuiteNode
import com.nexustools.knode.jest.dsl.jestSuite

private class TestAnimationScheduler : DefaultAnimationNativeImpl()
private class RecordingOpacityNativeImpl : NativeImpl<Unit> {
    val recordedNativeOpacities = mutableListOf<Float>()
    val recordedNativeStyles = mutableListOf<ComputedStyle>()
    override val nativeWidget: Unit = Unit
    override val componentClassPrefix: String = "spy"
    private var disposed = false
    private var classes = ""
    private var visible = true
    private var enabled = true
    private var tooltip: String? = null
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
    override fun getBounds(): Rect = Rect.ZERO
    override fun applyComputedStyle(style: ComputedStyle) {
        recordedNativeOpacities.add(style.opacity)
        recordedNativeStyles.add(style)
    }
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

private data class RecordedNativeOpacityStart(
    val fromValue: String?,
    val toValue: String,
    val durationMs: Float,
    val onComplete: () -> Unit
)

private class NativeOpacityTransitionRecordingImpl : NativeImpl<Unit> {
    val configuredSpecsHistory = mutableListOf<List<com.nexustools.genericui.style.transition.CssTransitionSpec>>()
    var clearedSpecsCount = 0
    val nativeOpacityStarts = mutableListOf<RecordedNativeOpacityStart>()
    val appliedOpacities = mutableListOf<Float>()
    override val nativeWidget: Unit = Unit
    override val componentClassPrefix: String = "native-spy"
    private var disposed = false
    private var classes = ""
    private var visible = true
    private var enabled = true
    private var tooltip: String? = null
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
    override fun getBounds(): Rect = Rect.ZERO
    override fun supportsNativeTransitions(): Boolean = true
    override fun configureNativeTransitions(specs: List<com.nexustools.genericui.style.transition.CssTransitionSpec>) {
        configuredSpecsHistory.add(specs)
        if (specs.isEmpty()) clearedSpecsCount++
    }
    override fun runNativeTransition(
        property: String,
        fromValue: String?,
        toValue: String,
        spec: com.nexustools.genericui.style.transition.CssTransitionSpec,
        onComplete: () -> Unit
    ): Boolean {
        if (property != "opacity") return false
        nativeOpacityStarts.add(RecordedNativeOpacityStart(fromValue, toValue, spec.durationMs, onComplete))
        return true
    }
    override fun applyComputedStyle(style: ComputedStyle) {
        appliedOpacities.add(style.opacity)
    }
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
val systemCssAnimationAndLayoutParitySuite: JestSuiteNode = jestSuite("SystemCssAnimationAndLayoutParityTest") {
    lateinit var scheduler: TestAnimationScheduler

    beforeEach {

        SystemCssAnimationController.clear()
        BlinkStyleEngine.clear()
        scheduler = TestAnimationScheduler()
        Animator.customScheduler = scheduler
        BlinkStyleEngine.ensureInstalled()
        SystemCssAnimationController.ensureInstalled()

    }

    afterEach {

        SystemCssAnimationController.clear()
        BlinkStyleEngine.clear()
        Animator.cancelAllAnimations()
        Animator.customScheduler = null
        scheduler.dispose()

    }


    it("testCssKeyframeAnimationsInterpolateRetriggerPauseAndCommitForwardsViaAnimator") {

        val sheet = CssStyleSheet.parse(
            """
            @keyframes fadeSlideOut {
                0% { opacity: 1; transform: translate(0, 0); background-color: #000000; width: 100px; }
                100% { opacity: 0; transform: translate(0, 50%); background-color: #ffffff; width: 200px; }
            }
            @keyframes fadeSlideIn {
                from { opacity: 0; transform: translate(0, 50%); }
                to { opacity: 1; transform: translate(0, 0); }
            }
            .controls { animation: fadeSlideIn 200ms linear forwards; }
            .controls.hidden { animation: fadeSlideOut 200ms linear forwards; }
            .controls.paused-state { animation-play-state: paused; }
            """.trimIndent()
        )

        val panel = StyledContainer("controls").apply { addClass("controls") }
        sheet.applyToTree(panel)

        // Immediately at t=0 of fadeSlideIn
        expect(panel.computedStyle?.opacity).toEqual(0f)
        Animator.advanceTimeBy(100.0)
        expect((panel.computedStyle?.opacity ?: 0f) in 0.45f..0.55f).toBe(true)
        expect((panel.computedStyle?.transform?.operations?.firstOrNull() as? CssTransformOp.Translate)?.y?.value).toEqual(25f)

        Animator.advanceTimeBy(150.0)
        expect(panel.computedStyle?.opacity).toEqual(1f)
        expect((panel.computedStyle?.transform?.operations?.firstOrNull() as? CssTransformOp.Translate)?.y?.value).toEqual(0f)

        // Toggle .hidden -> switches active animation to fadeSlideOut cleanly
        panel.addClass("hidden")
        expect(panel.computedStyle?.opacity).toEqual(1f)
        Animator.advanceTimeBy(100.0)
        expect((panel.computedStyle?.opacity ?: 0f) in 0.45f..0.55f).toBe(true)
        expect((panel.computedStyle?.transform?.operations?.firstOrNull() as? CssTransformOp.Translate)?.y?.value).toEqual(25f)
        val midBg = panel.computedStyle?.backgroundColor
        expect(midBg).toBeNotNull(); if (midBg == null) throw AssertionError("Expected midBg to be non-null")
        expect(midBg.r in 120..136).toBe(true)
        expect(panel.computedStyle?.width).toEqual(CssLength.px(150))

        // Pause halfway -> advancing time must NOT progress animation further
        panel.addClass("paused-state")
        val pausedOpacity = panel.computedStyle?.opacity ?: 0f
        Animator.advanceTimeBy(150.0)
        expect(abs((panel.computedStyle?.opacity ?: 0f) - pausedOpacity) < 1e-4f).toBe(true)

        // Resume -> finishes to 0 opacity with forwards fill committed
        panel.removeClass("paused-state")
        Animator.flushAll()
        expect(panel.computedStyle?.opacity).toEqual(0f)
        expect((panel.computedStyle?.transform?.operations?.firstOrNull() as? CssTransformOp.Translate)?.y?.value).toEqual(50f)
        expect(panel.computedStyle?.backgroundColor).toEqual(RgbaColor(255, 255, 255, 255))
        expect(panel.computedStyle?.width).toEqual(CssLength.px(200))

        panel.dispose()
        expect(SystemCssAnimationController.activeTrackCount()).toEqual(0)

    }


    it("testCssAnimationDelayBackwardsFillAlternateAndInfiniteVBlank") {

        val sheet = CssStyleSheet.parse(
            """
            @keyframes pulse {
                from { opacity: 0.2; }
                to { opacity: 0.8; }
            }
            @keyframes spinPulse {
                0% { opacity: 0.1; }
                50% { opacity: 0.9; }
                100% { opacity: 0.1; }
            }
            .delayed-alt {
                opacity: 1;
                animation: pulse 100ms linear 50ms 2 alternate backwards;
            }
            .infinite-loader {
                animation: spinPulse 100ms linear infinite;
            }
            """.trimIndent()
        )

        val delayedBox = StyledComponent("delayed-alt").apply { addClass("delayed-alt") }
        val spinner = StyledComponent("infinite-loader").apply { addClass("infinite-loader") }
        val root = Container().apply {
            addChild(delayedBox)
            addChild(spinner)
        }
        sheet.applyToTree(root)

        // During delay, backwards fill applies 0% stop (0.2)
        expect(delayedBox.computedStyle?.opacity).toEqual(0.2f)

        Animator.advanceTimeBy(25.0)
        expect(delayedBox.computedStyle?.opacity).toEqual(0.2f)

        // Past 50ms delay + 50ms into first cycle (0.5 between 0.2 and 0.8 -> 0.5)
        Animator.advanceTimeBy(75.0)
        expect((delayedBox.computedStyle?.opacity ?: 0f) in 0.45f..0.55f).toBe(true)

        // At 150ms (cycle 2 start in alternate = 0.8 reversing toward 0.2)
        // Finish all finite animations: without forwards fill, restores base style opacity = 1.0f
        Animator.flushAll()
        expect(delayedBox.computedStyle?.opacity).toEqual(1.0f)

        // Infinite animation tracks VBlank frames smoothly via stepFrame
        spinner.applyStyleSheet(sheet)
        Animator.stepFrame(25.0)
        expect((spinner.computedStyle?.opacity ?: 0f) in 0.45f..0.55f).toBe(true)
        Animator.stepFrame(25.0)
        expect((spinner.computedStyle?.opacity ?: 0f) > 0.85f).toBe(true)

        root.dispose()
        expect(SystemCssAnimationController.activeTrackCount()).toEqual(0)

    }


    it("testBlinkStyleEngineNotAndDisabledAndCompositeTraversal") {

        val compiledRules = listOf(
            CompiledStyleRule(
                selector = ".card:not(.hidden)",
                segments = CompiledSelectorSegment.parseChain(".card:not(.hidden)"),
                style = ComponentStyle().apply { opacity = 1f }
            ),
            CompiledStyleRule(
                selector = ".card.hidden",
                segments = CompiledSelectorSegment.parseChain(".card.hidden"),
                style = ComponentStyle().apply { opacity = 0f }
            ),
            CompiledStyleRule(
                selector = ".slider-host:disabled .slider-knob",
                segments = listOf(
                    CompiledSelectorSegment(classes = setOf("slider-host"), pseudoClass = "disabled", combinatorToNext = CssCombinator.DESCENDANT),
                    CompiledSelectorSegment(classes = setOf("slider-knob"))
                ),
                style = ComponentStyle().apply { opacity = 0.3f }
            )
        )
        val blinkSheet = object : BlinkStyleSheet() {
            override val name: String = "TestBlink"
            override val cssResourcePath: String = "test/blink.css"
            override val ruleSet: BlinkRuleBucketMap = BlinkRuleBucketMap.fromCompiledStyleRules(compiledRules)
        }
        BlinkStyleEngine.registerStyleSheet(blinkSheet)

        val knob = StyledComponent("slider-knob").apply { addClass("slider-knob") }
        val host = object : Composite("slider-host") {
            init {
                addClass("slider-host")
                addCompositeChild(knob)
            }
        }
        val card = StyledContainer("card").apply {
            addClass("card")
            addChild(host)
        }

        BlinkStyleEngine.resolveTree(card)
        expect(card.computedStyle?.opacity).toEqual(1.0f)
        expect(knob.computedStyle?.opacity).toEqual(1.0f)

        card.addClass("hidden")
        expect(card.computedStyle?.opacity).toEqual(0.0f)
        card.removeClass("hidden")
        expect(card.computedStyle?.opacity).toEqual(1.0f)

        host.isEnabled = false
        BlinkStyleEngine.resolveTree(card)
        expect(knob.computedStyle?.opacity).toEqual(0.3f)

    }


    it("testBrowserLayoutEngineProximalRelativeContainingBlockViewportFallbackTransformAndComposite") {

        // 1. Proximal position: relative ancestor containing block (skipping static intermediate parent)
        val outer = Container("div", "outer").apply {
            style.position = CssPosition.RELATIVE
            style.width = CssLength.px(400)
            style.height = CssLength.px(300)
        }
        val staticWrapper = Container("div", "static-wrapper").apply {
            style.position = CssPosition.STATIC
            style.width = CssLength.px(400)
            style.height = CssLength.px(80)
        }
        val badge = StyledComponent("abs-badge").apply {
            style.position = CssPosition.ABSOLUTE
            style.bottom = CssLength.px(10)
            style.right = CssLength.px(10)
            style.width = CssLength.px(40)
            style.height = CssLength.px(20)
        }
        staticWrapper.addChild(badge)
        outer.addChild(staticWrapper)

        val adapter = ComponentLayoutNodeAdapter()
        val engine = BrowserLayoutEngine.forComponents()
        val relLayout = engine.computeLayout(outer, Rect(0, 0, 800, 600))
        val wrapperBox = relLayout.children[0]
        val badgeBox = wrapperBox.children[0]
        // Positioned against outer (400x300), NOT staticWrapper (400x80)!
        expect(badgeBox.borderBox).toEqual(Rect(350, 270, 40, 20))

        // 2. Fallback to root/Window viewportRect when NO ancestor has position != STATIC
        val staticRoot = Container("div", "static-root").apply {
            style.position = CssPosition.STATIC
            style.width = CssLength.px(300)
            style.height = CssLength.px(100)
        }
        val windowOverlay = StyledComponent("window-overlay").apply {
            style.position = CssPosition.ABSOLUTE
            style.right = CssLength.px(20)
            style.bottom = CssLength.px(20)
            style.width = CssLength.px(50)
            style.height = CssLength.px(30)
        }
        staticRoot.addChild(windowOverlay)
        val vpLayout = engine.computeLayout(staticRoot, Rect(0, 0, 1000, 600))
        expect(vpLayout.children[0].borderBox).toEqual(Rect(930, 550, 50, 30))

        // 3. StyledSlider Composite layout, signed CssTransform (-50%, -50%), and z-index paint sorting
        val slider = StyledSlider(min = 0.0, max = 100.0, value = 50.0).apply {
            style.width = CssLength.px(200)
            style.height = CssLength.px(24)
        }
        val sliderCss = CssStyleSheet.parse(
            """
            .styled-slider { position: relative; }
            .styled-slider-track { position: absolute; top: 50%; left: 0; width: 100%; height: 6px; transform: translate(0, -50%); z-index: 1; }
            .styled-slider-progress { position: absolute; top: 50%; left: 0; height: 6px; transform: translate(0, -50%); z-index: 3; }
            .styled-slider-knob { position: absolute; top: 50%; width: 16px; height: 16px; transform: translate(-50%, -50%); z-index: 4; }
            """.trimIndent()
        )
        slider.applyStyleSheet(sliderCss)

        val sliderBox = engine.computeLayout(slider, Rect(0, 0, 200, 24))
        expect(sliderBox.children.size).toEqual(3)
        val trackBox = sliderBox.children[0]
        val progressBox = sliderBox.children[1]
        val knobBox = sliderBox.children[2]
        expect(trackBox.borderBox).toEqual(Rect(0, 9, 200, 6))
        expect(progressBox.borderBox).toEqual(Rect(0, 9, 100, 6))
        expect(knobBox.borderBox).toEqual(Rect(92, 4, 16, 16))
        expect(sliderBox.childrenSortedByZIndex().map { it.effectiveZIndex }).toEqual(listOf(1, 3, 4))

        // 4. Normal-flow element with CssTransform translate(0, 50%) shifts box cleanly without moving sibling
        val flowContainer = Container().apply {
            style.width = CssLength.px(200)
            style.height = CssLength.px(200)
        }
        val flowShifted = StyledComponent().apply {
            style.width = CssLength.px(100)
            style.height = CssLength.px(40)
            style.transform = CssTransform.parse("translate(10px, 50%)")!!
        }
        val flowSibling = StyledComponent().apply {
            style.width = CssLength.px(100)
            style.height = CssLength.px(40)
        }
        flowContainer.addChild(flowShifted)
        flowContainer.addChild(flowSibling)
        val flowLayout = engine.computeLayout(flowContainer, Rect(0, 0, 200, 200))
        expect(flowLayout.children[0].borderBox).toEqual(Rect(10, 20, 100, 40))
        expect(flowLayout.children[1].borderBox).toEqual(Rect(0, 40, 100, 40))

    }


    it("testBlinkCompoundAncestorInvalidationPrunesNonMatchingSubtreesAndUpdatesMatchingTargets") {

        val compiledRules = listOf(
            CompiledStyleRule(
                selector = ".pip-host.hidden .pip-bar",
                segments = listOf(
                    CompiledSelectorSegment(classes = setOf("pip-host", "hidden"), combinatorToNext = CssCombinator.DESCENDANT),
                    CompiledSelectorSegment(classes = setOf("pip-bar"))
                ),
                style = ComponentStyle().apply {
                    pointerEvents = CssPointerEvents.NONE
                }
            ),
            CompiledStyleRule(
                selector = ".video-host:not(.hidden)",
                segments = CompiledSelectorSegment.parseChain(".video-host:not(.hidden)"),
                style = ComponentStyle().apply { opacity = 1f }
            ),
            CompiledStyleRule(
                selector = ".video-host.hidden",
                segments = CompiledSelectorSegment.parseChain(".video-host.hidden"),
                style = ComponentStyle().apply { opacity = 0f }
            )
        )
        val blinkSheet = object : BlinkStyleSheet() {
            override val name: String = "TestAncestorInvalidation"
            override val cssResourcePath: String = "test/ancestor-invalidation.css"
            override val ruleSet: BlinkRuleBucketMap = BlinkRuleBucketMap.fromCompiledStyleRules(compiledRules)
        }
        BlinkStyleEngine.registerStyleSheet(blinkSheet)

        // 1. Matching ancestor (.pip-host) toggling .hidden updates targeted .pip-bar descendant immediately
        val pipBar = StyledComponent("pip-bar").apply { addClass("pip-bar") }
        val pipHost = StyledContainer("pip-host").apply {
            addClass("pip-host")
            addChild(pipBar)
        }
        BlinkStyleEngine.resolveTree(pipHost)
        pipHost.applyStyleSheet(blinkSheet.styleSheet)
        expect(pipBar.computedStyle?.pointerEventsEnabled).toEqual(true)

        pipHost.addClass("hidden")
        expect(pipBar.computedStyle?.pointerEventsEnabled).toEqual(false)
        pipHost.removeClass("hidden")
        expect(pipBar.computedStyle?.pointerEventsEnabled).toEqual(true)

        // 2. Non-matching ancestor (.video-host lacks .pip-host) returns NONE and leaves descendant cache untouched
        val childControl = StyledComponent("hud-btn").apply { addClass("hud-btn") }
        val videoHost = StyledContainer("video-host").apply {
            addClass("video-host")
            addChild(childControl)
        }
        BlinkStyleEngine.resolveTree(videoHost)
        videoHost.applyStyleSheet(blinkSheet.styleSheet)
        val cachedBefore = childControl.computedStyle
        expect(childControl.hasCachedSheetBaseStyle()).toBe(true)

        val outClasses = linkedSetOf<String>()
        val outIds = linkedSetOf<String>()
        val outTags = linkedSetOf<String>()
        val mode = blinkSheet.styleSheet.collectDescendantInvalidation(
            component = videoHost,
            changedClasses = listOf("hidden"),
            outSubjectClasses = outClasses,
            outSubjectIds = outIds,
            outSubjectTags = outTags
        )
        expect(mode).toEqual(0)

        videoHost.addClass("hidden")
        expect(videoHost.computedStyle?.opacity).toEqual(0.0f)
        expect(childControl.hasCachedSheetBaseStyle()).toBe(true)
        expect(childControl.computedStyle === cachedBefore).toBe(true)

        videoHost.removeClass("hidden")
        expect(videoHost.computedStyle?.opacity).toEqual(1.0f)
        expect(childControl.computedStyle === cachedBefore).toBe(true)

    }


    it("mediaQueryViewportResizeSelectivelyInvalidatesOnlyMatchingBreakpoints") {

        val compiledRules = listOf(
            CompiledStyleRule(
                selector = ".card-row",
                segments = CompiledSelectorSegment.parseChain(".card-row"),
                style = ComponentStyle().apply { opacity = 0.9f }
            ),
            CompiledStyleRule(
                selector = ".card-row",
                segments = CompiledSelectorSegment.parseChain(".card-row"),
                style = ComponentStyle().apply { opacity = 0.5f },
                mediaMaxWidthPx = 767
            ),
            CompiledStyleRule(
                selector = ".col-xxl-wide",
                segments = CompiledSelectorSegment.parseChain(".col-xxl-wide"),
                style = ComponentStyle().apply {
                    width = CssLength.px(320)
                }
            ),
            CompiledStyleRule(
                selector = ".col-xxl-wide",
                segments = CompiledSelectorSegment.parseChain(".col-xxl-wide"),
                style = ComponentStyle().apply {
                    width = CssLength.px(420)
                },
                mediaMinWidthPx = 1400
            )
        )
        val blinkSheet = object : BlinkStyleSheet() {
            override val name: String = "TestMediaInvalidation"
            override val cssResourcePath: String = "test/media-invalidation.css"
            override val ruleSet: BlinkRuleBucketMap = BlinkRuleBucketMap.fromCompiledStyleRules(compiledRules)
        }
        BlinkStyleEngine.registerStyleSheet(blinkSheet)

        val colWide = StyledContainer("col-xxl-wide").apply { addClass("col-xxl-wide") }
        val cardRow = StyledContainer("card-row").apply { addClass("card-row") }
        val root = StyledContainer("page-root").apply {
            addChild(colWide)
            addChild(cardRow)
        }

        root.applyStyleSheet(blinkSheet.styleSheet, viewportWidthPx = 1440)
        expect(colWide.computedStyle?.width).toEqual(CssLength.px(420))
        expect(cardRow.computedStyle?.opacity).toEqual(0.9f)
        val cardComputedBefore = cardRow.computedStyle
        expect(cardComputedBefore).toBeNotNull(); if (cardComputedBefore == null) throw AssertionError("Expected cardComputedBefore to be non-null")

        root.applyStyleSheet(blinkSheet.styleSheet, viewportWidthPx = 1280)
        expect(colWide.computedStyle?.width).toEqual(CssLength.px(320))
        expect(cardRow.computedStyle === cardComputedBefore).toBe(true)

        root.applyStyleSheet(blinkSheet.styleSheet, viewportWidthPx = 640)
        expect(cardRow.computedStyle?.opacity).toEqual(0.5f)

    }


    it("bootstrapUniversalDescendantMediaQueryDoesNotInvalidateWholeSubtreeOn1440To1280") {

        val compiledRules = listOf(
            CompiledStyleRule(
                selector = ".row-cols-xxl-auto > *",
                segments = listOf(
                    CompiledSelectorSegment(classes = setOf("row-cols-xxl-auto"), combinatorToNext = CssCombinator.CHILD),
                    CompiledSelectorSegment(tagName = "*")
                ),
                style = ComponentStyle().apply {
                    flexGrow = 0f
                    flexShrink = 0f
                },
                mediaMinWidthPx = 1400
            ),
            CompiledStyleRule(
                selector = ".unrelated-card",
                segments = CompiledSelectorSegment.parseChain(".unrelated-card"),
                style = ComponentStyle().apply { opacity = 0.85f }
            )
        )
        val blinkSheet = object : BlinkStyleSheet() {
            override val name: String = "TestBootstrapUniversalMedia"
            override val cssResourcePath: String = "test/bootstrap-universal-media.css"
            override val ruleSet: BlinkRuleBucketMap = BlinkRuleBucketMap.fromCompiledStyleRules(compiledRules)
        }
        BlinkStyleEngine.registerStyleSheet(blinkSheet)

        val outSubjClasses = linkedSetOf<String>()
        val outSubjIds = linkedSetOf<String>()
        val outSubjTags = linkedSetOf<String>()
        val outAncClasses = linkedSetOf<String>()
        val outAncIds = linkedSetOf<String>()
        val outAncTags = linkedSetOf<String>()
        val mode = blinkSheet.styleSheet.collectMediaInvalidation(
            oldViewportWidthPx = 1440,
            newViewportWidthPx = 1280,
            outSubjectClasses = outSubjClasses,
            outSubjectIds = outSubjIds,
            outSubjectTags = outSubjTags,
            outAncestorClasses = outAncClasses,
            outAncestorIds = outAncIds,
            outAncestorTags = outAncTags
        )
        expect(// CssStyleSheet.DESCENDANT_INVALIDATION_TARGETED
            mode).toEqual(1)
        expect("row-cols-xxl-auto" in outAncClasses).toBe(true)

        val gridItem = StyledComponent("col").apply { addClass("col") }
        val autoRow = StyledContainer("row-cols-xxl-auto").apply {
            addClass("row-cols-xxl-auto")
            addChild(gridItem)
        }
        val unrelatedCard = StyledComponent("unrelated-card").apply { addClass("unrelated-card") }
        val root = StyledContainer("page-root").apply {
            addChild(autoRow)
            addChild(unrelatedCard)
        }

        root.applyStyleSheet(blinkSheet.styleSheet, viewportWidthPx = 1440)
        expect(gridItem.computedStyle?.flexGrow).toEqual(0f)
        expect(unrelatedCard.cachedSheetHasMediaRules).toEqual(false)
        val unrelatedBefore = unrelatedCard.computedStyle
        expect(unrelatedBefore).toBeNotNull(); if (unrelatedBefore == null) throw AssertionError("Expected unrelatedBefore to be non-null")

        root.applyStyleSheet(blinkSheet.styleSheet, viewportWidthPx = 1280)
        expect(gridItem.computedStyle?.flexGrow).toEqual(null)
        expect(unrelatedCard.computedStyle === unrelatedBefore).toBe(true)

    }


    it("ariaDisabledAndUnsupportedAttributeSelectorsNeverMatchEnabledElements") {

        val rawSheet = CssStyleSheet.parse(
            """
            [aria-disabled="true"] {
                opacity: 0.55;
                pointer-events: none;
            }
            .styled-slider[aria-disabled="true"] {
                opacity: 0.5;
            }
            [data-custom-flag="yes"] {
                opacity: 0.2;
            }
            """.trimIndent()
        )
        val compiledRules = rawSheet.rules.mapIndexed { idx, r ->
            CompiledStyleRule(
                selector = r.selector,
                declarations = r.declarations,
                style = BlinkStyleBuilder.componentStyleFromRule(r, false),
                specificity = r.specificity,
                sourceOrder = idx
            )
        }
        val blinkSheet = object : BlinkStyleSheet() {
            override val name: String = "TestAriaDisabledAndAttrs"
            override val cssResourcePath: String = "test/aria-disabled.css"
            override val ruleSet: BlinkRuleBucketMap = BlinkRuleBucketMap.fromCompiledStyleRules(compiledRules)
        }
        BlinkStyleEngine.registerStyleSheet(blinkSheet)

        val enabledBox = StyledContainer("styled-container").apply { addClass("styled-container") }
        val enabledSlider = StyledSlider(min = 0.0, max = 100.0, value = 25.0)
        val root = Container().apply {
            addChild(enabledBox)
            addChild(enabledSlider)
        }

        // Test BlinkStyleEngine path (system hook active)
        root.applyStyleSheet(blinkSheet.styleSheet, viewportWidthPx = 1280)
        expect(kotlin.math.abs((enabledBox.computedStyle?.opacity ?: 1f) - (1.0f)) <= (0.001f)).toBe(true)
        expect(enabledBox.resolveEffectiveStyle().pointerEventsEnabled).toBe(true)
        expect(enabledBox.computedStyle?.disabledStyle?.opacity).toEqual(0.55f)
        expect(kotlin.math.abs((enabledSlider.computedStyle?.opacity ?: 1f) - (1.0f)) <= (0.001f)).toBe(true)
        expect(enabledSlider.resolveEffectiveStyle().pointerEventsEnabled).toBe(true)
        expect(enabledSlider.computedStyle?.disabledStyle?.opacity).toEqual(0.5f)

        // Test CssStyleSheet fallback path (system hook cleared)
        val savedResolverHook = CssStyleSheet.systemStyleResolverHook
        CssStyleSheet.systemStyleResolverHook = null
        try {
            val resolvedBox = rawSheet.resolveStyleForComponent(enabledBox, viewportWidthPx = 1280)
            val resolvedSlider = rawSheet.resolveStyleForComponent(enabledSlider, viewportWidthPx = 1280)
            expect(resolvedBox.opacity).toEqual(1.0f)
            expect(resolvedBox.disabledStyle?.opacity).toEqual(0.55f)
            expect(resolvedSlider.opacity).toEqual(1.0f)
            expect(resolvedSlider.disabledStyle?.opacity).toEqual(0.5f)
        } finally {
            CssStyleSheet.systemStyleResolverHook = savedResolverHook
        }

    }


    it("bingingOverlayVisibleOverridesLaterNotVisibleWithImportantPointerEvents") {

        val visibleSegmentRules = listOf(
            CompiledStyleRule(
                selector = ".binging-mode-queue-overlay",
                segments = listOf(
                    CompiledSelectorSegment(classes = setOf("binging-mode-queue-overlay"))
                ),
                style = ComponentStyle().apply {
                    opacity = 0f
                    pointerEvents = CssPointerEvents.NONE
                    markImportant(com.nexustools.genericui.style.css.CssProperty.POINTER_EVENTS, true)
                },
                specificity = 100,
                sourceOrder = 0
            ),
            CompiledStyleRule(
                selector = ".binging-mode-queue-overlay.visible",
                segments = listOf(
                    CompiledSelectorSegment(classes = setOf("binging-mode-queue-overlay", "visible"))
                ),
                style = ComponentStyle().apply {
                    opacity = 1f
                    pointerEvents = CssPointerEvents.AUTO
                    markImportant(com.nexustools.genericui.style.css.CssProperty.POINTER_EVENTS, true)
                },
                specificity = 200,
                sourceOrder = 1
            ),
            CompiledStyleRule(
                selector = ".binging-mode-queue-overlay:not(.visible)",
                segments = listOf(
                    CompiledSelectorSegment(
                        classes = setOf("binging-mode-queue-overlay"),
                        excludedClasses = setOf("visible")
                    )
                ),
                style = ComponentStyle().apply {
                    opacity = 0f
                    pointerEvents = CssPointerEvents.NONE
                    markImportant(com.nexustools.genericui.style.css.CssProperty.POINTER_EVENTS, true)
                },
                specificity = 200,
                sourceOrder = 2
            ),
            CompiledStyleRule(
                selector = ".binging-mode-queue-overlay:not(.visible)",
                segments = listOf(
                    CompiledSelectorSegment(
                        classes = setOf("binging-mode-queue-overlay"),
                        pseudoClasses = setOf("not(.visible)")
                    )
                ),
                style = ComponentStyle().apply {
                    opacity = 0f
                    pointerEvents = CssPointerEvents.NONE
                    markImportant(com.nexustools.genericui.style.css.CssProperty.POINTER_EVENTS, true)
                },
                specificity = 300,
                sourceOrder = 3
            )
        )
        val blinkSheet = object : BlinkStyleSheet() {
            override val name: String = "TestBingingOverlayVisibleNotVisible"
            override val cssResourcePath: String = "test/binging-overlay.css"
            override val ruleSet: BlinkRuleBucketMap = BlinkRuleBucketMap.fromCompiledStyleRules(visibleSegmentRules)
        }
        BlinkStyleEngine.registerStyleSheet(blinkSheet)

        val overlay = StyledContainer("binging-overlay").apply {
            addClass("binging-mode-queue-overlay")
        }
        overlay.applyStyleSheet(blinkSheet.styleSheet, viewportWidthPx = 1440)
        expect(kotlin.math.abs((overlay.computedStyle?.opacity ?: 1f) - (0f)) <= (0.001f)).toBe(true)
        expect(overlay.resolveEffectiveStyle().pointerEventsEnabled).toBe(false)

        overlay.addClass("visible")
        val resolvedVisible = overlay.resolveEffectiveStyle()
        expect(kotlin.math.abs((overlay.computedStyle?.opacity ?: 1f) - (1.0f)) <= (0.001f)).toBe(true)
        expect(resolvedVisible.pointerEventsEnabled).toBe(true)

        overlay.removeClass("visible")
        expect(kotlin.math.abs((overlay.computedStyle?.opacity ?: 1f) - (0f)) <= (0.001f)).toBe(true)
        expect(overlay.resolveEffectiveStyle().pointerEventsEnabled).toBe(false)

    }


    it("testOverlayFadeOutNeverFlashesZeroOpacityOnStartOrFollowUpClassMutations") {

        val sheet = CssStyleSheet.parse(
            """
            @keyframes overlayFadeOut {
                0% { opacity: 1; }
                100% { opacity: 0; }
            }
            @keyframes overlayFadeIn {
                0% { opacity: 0; }
                100% { opacity: 1; }
            }
            .overlay-fading-root {
                opacity: 1;
                animation: overlayFadeIn 200ms ease-out forwards;
            }
            .overlay-fading-root.hidden {
                opacity: 0;
                pointer-events: none;
                animation: overlayFadeOut 200ms ease-in forwards;
            }
            .overlay-fading-root.hidden.hud-cursor-hidden {
                cursor: none;
            }
            .overlay-fading-root.hidden.overlay-keep-cursor {
                cursor: default;
            }
            .overlay-fading-root.overlay-instant-fade {
                animation-duration: 0ms;
            }
            """.trimIndent()
        )

        val spy = RecordingOpacityNativeImpl()
        val root = StyledContainer("overlay-fading-root").apply {
            addClass("overlay-fading-root")
            nativeImpl = spy
            nativeImplInitialized = true
        }

        sheet.applyToTree(root)
        Animator.advanceTimeBy(250.0)
        expect(kotlin.math.abs((root.computedStyle?.opacity ?: 1f) - (1f)) <= (0.001f)).toBe(true)

        // 1. Start fade-out (.hidden): must start at 1.0f without ever flushing 0.0f before animation starts.
        spy.recordedNativeOpacities.clear()
        spy.recordedNativeStyles.clear()
        root.addClass("hidden")
        expect(kotlin.math.abs((root.computedStyle?.opacity ?: 1f) - (1f)) <= (0.001f)).toBe(true)
        expect(spy.recordedNativeOpacities.isNotEmpty()).toBe(true)
        expect(spy.recordedNativeOpacities.all { it >= 0.99f } && spy.recordedNativeStyles.all { it.opacity >= 0.99f }).toBe(true)

        // 2. Same-tick follow-up cursor class mutation (.hud-cursor-hidden) must preserve t=0 opacity and pick up cursor: none.
        spy.recordedNativeOpacities.clear()
        spy.recordedNativeStyles.clear()
        root.addClass("hud-cursor-hidden")
        expect(kotlin.math.abs((root.computedStyle?.opacity ?: 1f) - (1f)) <= (0.001f)).toBe(true)
        expect(root.computedStyle?.cursor).toEqual(CssCursor.NONE)
        expect(SystemCssAnimationController.activeTrackCount()).toEqual(1)
        expect(spy.recordedNativeOpacities.isNotEmpty()).toBe(true)
        expect(spy.recordedNativeOpacities.all { it >= 0.99f } && spy.recordedNativeStyles.all { it.opacity >= 0.99f }).toBe(true)

        // 3. Advance mid-fade and toggle cursor class: active opacity must remain monotonic (no 0f flash, no reset to 1f).
        Animator.advanceTimeBy(100.0)
        val midOpacityBeforeToggle = root.computedStyle?.opacity ?: 1f
        expect(midOpacityBeforeToggle in 0.1f..0.9f).toBe(true)

        spy.recordedNativeOpacities.clear()
        spy.recordedNativeStyles.clear()
        root.removeClass("hud-cursor-hidden")
        root.addClass("overlay-keep-cursor")
        expect(root.computedStyle?.cursor).toEqual(CssCursor.DEFAULT)
        expect(kotlin.math.abs((root.computedStyle?.opacity ?: 1f) - (midOpacityBeforeToggle)) <= (0.01f)).toBe(true)
        expect(spy.recordedNativeOpacities.isNotEmpty()).toBe(true)
        expect(spy.recordedNativeOpacities.all { abs(it - midOpacityBeforeToggle) < 0.02f } &&
                spy.recordedNativeStyles.all { abs(it.opacity - midOpacityBeforeToggle) < 0.02f }).toBe(true)

        // 4. Complete fade-out with fill-mode: forwards and verify post-completion cursor toggle stays at 0f.
        Animator.advanceTimeBy(150.0)
        expect(kotlin.math.abs((root.computedStyle?.opacity ?: 1f) - (0f)) <= (0.001f)).toBe(true)
        root.addClass("hud-cursor-hidden")
        expect(kotlin.math.abs((root.computedStyle?.opacity ?: 1f) - (0f)) <= (0.001f)).toBe(true)

        // 5. Return visible and verify .overlay-instant-fade (0ms duration) is NOT mistakenly reused as a 200ms track.
        root.removeClass("hidden")
        root.removeClass("hud-cursor-hidden")
        root.removeClass("overlay-keep-cursor")
        Animator.advanceTimeBy(250.0)
        expect(kotlin.math.abs((root.computedStyle?.opacity ?: 1f) - (1f)) <= (0.001f)).toBe(true)

        root.addClass("hidden")
        root.addClass("overlay-instant-fade")
        expect(kotlin.math.abs((root.computedStyle?.opacity ?: 1f) - (0f)) <= (0.001f)).toBe(true)

    }

    it("testStyledSliderProgressPreservesHeightAcrossColdMountImmediateWidthTicksAndScrubbing") {
        val sheet = CssStyleSheet.parse(
            """
            .styled-slider { position: relative; height: 16px; }
            .styled-slider-track { position: absolute; top: 67%; left: 0; width: 100%; height: 3px; }
            .styled-slider-progress {
                position: absolute;
                top: 67%;
                left: 0;
                height: 3px;
                transition: height 150ms linear, background-color 150ms linear;
            }
            .styled-slider.scrubbing .styled-slider-progress {
                height: 5px;
            }
            .styled-slider-knob { position: absolute; top: 67%; width: 11px; height: 11px; }
            """.trimIndent()
        )

        // 1. Pre-mount StyledSlider sets inline progressSegment.style.width = 0% while height is still null.
        //    Initial applyStyleSheet MUST NOT run a bogus 0px -> 3px height transition.
        val slider = StyledSlider(min = 0.0, max = 100.0, value = 0.0).apply {
            style.width = CssLength.px(360)
        }
        val progress = slider.internalCompositeChildren()[1]
        expect(progress.hasClass(StyledSlider.PROGRESS_CLASS)).toBe(true)

        sheet.applyToTree(slider)
        expect(SystemCssAnimationController.activeTrackCount()).toEqual(0)
        expect(progress.computedStyle?.height).toEqual(CssLength.px(3))

        // 2. Immediate value update right after mount updates width without collapsing height.
        slider.value = 37.8
        expect(progress.computedStyle?.height).toEqual(CssLength.px(3))
        expect(kotlin.math.abs((progress.computedStyle?.width?.value ?: 0f) - 37.8f) < 0.1f).toBe(true)

        // 3. Begin scrubbing (height: 3px -> 5px over 150ms) and mutate slider.value mid-transition:
        //    width updates must NOT cancel the active height transition or freeze intermediate height.
        slider.addClass("scrubbing")
        expect(SystemCssAnimationController.activeTrackCount() >= 1).toBe(true)
        Animator.advanceTimeBy(50.0)
        val hAt50 = progress.computedStyle?.height?.value ?: 0f
        expect(hAt50 in 3.3f..4.2f).toBe(true)

        slider.value = 55.0
        expect(kotlin.math.abs((progress.computedStyle?.width?.value ?: 0f) - 55.0f) < 0.1f).toBe(true)
        expect(SystemCssAnimationController.activeTrackCount() >= 1).toBe(true)

        Animator.advanceTimeBy(50.0)
        val hAt100 = progress.computedStyle?.height?.value ?: 0f
        expect(hAt100 > hAt50 && hAt100 < 5.0f).toBe(true)

        slider.value = 72.0
        expect(kotlin.math.abs((progress.computedStyle?.width?.value ?: 0f) - 72.0f) < 0.1f).toBe(true)

        Animator.advanceTimeBy(75.0)
        expect(SystemCssAnimationController.activeTrackCount()).toEqual(0)
        expect(progress.computedStyle?.height).toEqual(CssLength.px(5))
        expect(kotlin.math.abs((progress.computedStyle?.width?.value ?: 0f) - 72.0f) < 0.1f).toBe(true)

        // 4. Reverse scrubbing cleanly back toward 3px even with concurrent value ticks.
        slider.removeClass("scrubbing")
        Animator.advanceTimeBy(75.0)
        val midRev = progress.computedStyle?.height?.value ?: 0f
        expect(midRev in 3.4f..4.6f).toBe(true)
        slider.value = 80.0
        Animator.advanceTimeBy(100.0)
        expect(progress.computedStyle?.height).toEqual(CssLength.px(3))
        expect(kotlin.math.abs((progress.computedStyle?.width?.value ?: 0f) - 80.0f) < 0.1f).toBe(true)

        // 5. Direct applyComputedStyle from height == null to height == 3px must NOT fabricate 0px -> 3px.
        val unstyledComp = StyledComponent("direct-box")
        unstyledComp.applyComputedStyle(ComputedStyle(width = CssLength.percent(0f), height = null))
        unstyledComp.applyComputedStyle(
            ComputedStyle(
                width = CssLength.percent(0f),
                height = CssLength.px(3),
                transitions = listOf(
                    com.nexustools.genericui.style.transition.CssTransitionSpec(
                        property = com.nexustools.genericui.style.css.CssTransitionProperty.Property(com.nexustools.genericui.style.css.CssProperty.HEIGHT),
                        duration = CssLength.ms(150f)
                    )
                )
            )
        )
        expect(SystemCssAnimationController.activeTrackCount()).toEqual(0)
        expect(unstyledComp.computedStyle?.height).toEqual(CssLength.px(3))

        slider.dispose()
        unstyledComp.dispose()
    }

    it("nativeOpacityTransitionIsNotClobberedBySystemCssAnimationControllerAndSupportsReversalAndInstantCancel") {
        val sheet = CssStyleSheet.parse(
            """
            .overlay-fading-root {
                opacity: 1;
                transition: opacity 220ms ease-out;
            }
            .overlay-fading-root.hidden {
                opacity: 0;
                transition: opacity 320ms ease-in;
            }
            .overlay-fading-root.overlay-instant-fade {
                transition-duration: 0ms;
            }
            """.trimIndent()
        )

        val nativeImplSpy = NativeOpacityTransitionRecordingImpl()
        val comp = StyledComponent("fading-overlay").apply {
            addClass("overlay-fading-root")
            nativeImpl = nativeImplSpy
            nativeImplInitialized = true
        }
        sheet.applyToTree(comp)
        expect(comp.computedStyle?.opacity).toEqual(1f)
        expect(SystemCssAnimationController.activeTrackCount()).toEqual(0)

        // 1. Fade out: native opacity transition must start without SystemCssAnimationController creating a competing track
        nativeImplSpy.appliedOpacities.clear()
        comp.addClass("hidden")
        expect(comp.transitionController.hasActiveNativeTransition("opacity")).toBe(true)
        expect(SystemCssAnimationController.activeTrackCount()).toEqual(0)
        expect(nativeImplSpy.nativeOpacityStarts.size).toEqual(1)
        expect(nativeImplSpy.nativeOpacityStarts[0].toValue).toEqual("0.0")
        expect(nativeImplSpy.nativeOpacityStarts[0].durationMs).toEqual(320f)
        // Must not emit stale t=0 software opacity=1.0f after starting native transition
        expect(nativeImplSpy.appliedOpacities.all { it != 1f }).toBe(true)

        // 2. Mid-fade reversal before fade-out finishes
        comp.removeClass("hidden")
        expect(nativeImplSpy.nativeOpacityStarts.size).toEqual(2)
        expect(nativeImplSpy.nativeOpacityStarts[1].fromValue).toBeNull()
        expect(nativeImplSpy.nativeOpacityStarts[1].toValue).toEqual("1.0")
        expect(nativeImplSpy.nativeOpacityStarts[1].durationMs).toEqual(220f)
        expect(SystemCssAnimationController.activeTrackCount()).toEqual(0)

        // Stale completion from superseded fade-out must NOT clear the active fade-in transition
        nativeImplSpy.nativeOpacityStarts[0].onComplete()
        expect(comp.transitionController.hasActiveNativeTransition("opacity")).toBe(true)

        // Second completion clears the active native transition
        nativeImplSpy.nativeOpacityStarts[1].onComplete()
        expect(comp.transitionController.hasActiveNativeTransition("opacity")).toBe(false)

        // 3. Instant cancel via transition-duration: 0ms clears active native transition and configures empty specs
        comp.addClass("hidden")
        expect(comp.transitionController.hasActiveNativeTransition("opacity")).toBe(true)
        val clearsBeforeInstant = nativeImplSpy.clearedSpecsCount
        comp.addClass("overlay-instant-fade")
        expect(comp.transitionController.hasActiveNativeTransition("opacity")).toBe(false)
        expect(nativeImplSpy.clearedSpecsCount > clearsBeforeInstant).toBe(true)

        comp.dispose()
    }

    it("testCssLayoutTransitionDoesNotFabricateZeroPxFromUnsetHeightAndTransitionsConcreteLengths") {
        val sheet = CssStyleSheet.parse(
            """
            .seek-bar-preload {
                height: 4px;
                transition: height 150ms ease;
            }
            .seek-bar-preload.expanded {
                height: 5px;
            }
            """.trimIndent()
        )

        val preload = StyledComponent("seek-bar-preload").apply {
            addClass("seek-bar-preload")
            applyComputedStyle(ComputedStyle())
        }

        sheet.applyToTree(preload)
        expect(preload.computedStyle?.height?.resolvePx()).toEqual(4.0f)
        expect(SystemCssAnimationController.activeTrackCount()).toEqual(0)

        preload.addClass("expanded")
        expect(SystemCssAnimationController.activeTrackCount()).toEqual(1)
        val heightAtStart = preload.computedStyle?.height?.resolvePx()
        expect(heightAtStart).toBeNotNull()
        expect(heightAtStart == 4.0f || heightAtStart == 5.0f).toBe(true)

        Animator.advanceTimeBy(75.0)
        val midPx = preload.computedStyle?.height?.resolvePx()
        expect(midPx).toBeNotNull()
        expect(midPx != null && midPx in 4.0f..5.0f).toBe(true)

        Animator.advanceTimeBy(125.0)
        expect(preload.computedStyle?.height?.resolvePx()).toEqual(5.0f)
        expect(SystemCssAnimationController.activeTrackCount()).toEqual(0)

        preload.dispose()
    }

    it("testExternalCancellationSettlesFadeInAndStaleAnimationGenerationIsRejected") {
        var capturedOnFinished: ((Boolean) -> Unit)? = null
        val interceptingScheduler = object : DefaultAnimationNativeImpl() {
            override fun startNativeTimedAnimation(
                id: Int,
                spec: com.nexustools.genericui.animation.AnimationSpec,
                target: NativeImpl<*>?,
                onProgress: (Float) -> Unit,
                onFinished: (Boolean) -> Unit
            ): (() -> Unit) {
                capturedOnFinished = onFinished
                return {}
            }
        }
        val prevScheduler = Animator.customScheduler
        Animator.customScheduler = interceptingScheduler

        val sheet = CssStyleSheet.parse(
            """
            @keyframes overlayFadeOut {
                0% { opacity: 1; }
                100% { opacity: 0; }
            }
            @keyframes overlayFadeIn {
                0% { opacity: 0; }
                100% { opacity: 1; }
            }
            .overlay-fading-root {
                opacity: 1;
                pointer-events: auto;
                cursor: default;
                animation: overlayFadeIn 200ms ease-out forwards;
            }
            .overlay-fading-root.hidden {
                opacity: 0;
                pointer-events: none;
                cursor: none;
                animation: overlayFadeOut 200ms ease-in forwards;
            }
            """.trimIndent()
        )
        val spy = RecordingOpacityNativeImpl()
        val root = StyledContainer("overlay-fading-root").apply {
            addClass("overlay-fading-root")
            addClass("hidden")
            nativeImpl = spy
            nativeImplInitialized = true
        }
        try {
            sheet.applyToTree(root)
            // Removing .hidden starts overlayFadeIn (starts at opacity 0).
            root.removeClass("hidden")
            expect(kotlin.math.abs((root.computedStyle?.opacity ?: -1f) - (0f)) <= (0.01f)).toBe(true)
            val finishFadeIn = capturedOnFinished.also { expect(it).toBeNotNull() }!!

            // Simulate AppKit external animationDidStop:(cancelled = true) while still active/unpaused.
            finishFadeIn(true)
            expect(kotlin.math.abs((root.computedStyle?.opacity ?: -1f) - (1f)) <= (0.01f)).toBe(true)
            expect(root.computedStyle?.pointerEventsEnabled).toBe(true)
            expect(root.computedStyle?.cursor).toEqual(CssCursor.DEFAULT)

            // Simulate a delayed/stale animation frame arriving from an earlier generation.
            val staleGeneration = (root.computedStyleGeneration - 1L).coerceAtLeast(0L)
            val staleFrame = ComputedStyle().copy(
                opacity = 0f,
                pointerEvents = CssPointerEvents.NONE,
                cursor = CssCursor.NONE
            )
            root.applyCssAnimationFrameInternal(staleFrame, expectedGeneration = staleGeneration)
            expect(kotlin.math.abs((root.computedStyle?.opacity ?: -1f) - (1f)) <= (0.01f)).toBe(true)
            expect(root.computedStyle?.pointerEventsEnabled).toBe(true)
            expect(root.computedStyle?.cursor).toEqual(CssCursor.DEFAULT)
        } finally {
            root.dispose()
            Animator.customScheduler = prevScheduler
        }
    }
}
