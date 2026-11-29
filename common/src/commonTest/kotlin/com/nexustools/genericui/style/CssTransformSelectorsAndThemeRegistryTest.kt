package com.nexustools.genericui.style

import com.nexustools.genericui.component.composite.Composite
import com.nexustools.genericui.component.layout.Container
import com.nexustools.genericui.component.layout.styled.StyledContainer
import com.nexustools.genericui.component.shell.Application
import com.nexustools.genericui.component.surface.styled.StyledComponent
import com.nexustools.genericui.enums.css.CssAnimationDirection
import com.nexustools.genericui.enums.css.CssAnimationFillMode
import com.nexustools.genericui.enums.css.CssCursor
import com.nexustools.genericui.enums.css.CssUnit
import com.nexustools.genericui.style.color.RgbaColor
import com.nexustools.genericui.style.css.CompiledStyleRule
import com.nexustools.genericui.style.css.ComponentStyle
import com.nexustools.genericui.style.css.CssLength
import com.nexustools.genericui.style.css.CssProperty
import com.nexustools.genericui.style.css.CssRule
import com.nexustools.genericui.style.css.CssStyleSheet
import com.nexustools.genericui.style.css.CssTransform
import com.nexustools.genericui.style.css.CssTransformOp
import com.nexustools.genericui.style.css.PrecompiledStyleSheet
import com.nexustools.genericui.style.theme.ThemeStyleSheetRegistry
import com.nexustools.knode.jest.dsl.JestSuite
import com.nexustools.knode.jest.dsl.JestSuiteNode
import com.nexustools.knode.jest.dsl.jestSuite

@JestSuite
val cssTransformSelectorsAndThemeRegistrySuite: JestSuiteNode = jestSuite("CssTransformSelectorsAndThemeRegistryTest") {
    afterEach {

        ThemeStyleSheetRegistry.clear()
        Application.current = null

    }


    it("testCssTransformParsingPercentAndPxAndComponentStyleSetter") {

        val tCenter = CssTransform.parse("translate(-50%, -50%)")
        expect(tCenter).toBeNotNull(); if (tCenter == null) throw AssertionError("Expected tCenter to be non-null")
        val centerOp = tCenter.operations.single() as CssTransformOp.Translate
        expect(centerOp.x).toEqual(CssLength(-50f, CssUnit.PERCENT))
        expect(centerOp.y).toEqual(CssLength(-50f, CssUnit.PERCENT))
        expect(tCenter.resolveTranslationPx(120, 40)).toEqual(-60f to -20f)

        val tVerticalHalf = CssTransform.parse("translate(0, 50%) scale(1.2)")
        expect(tVerticalHalf).toBeNotNull(); if (tVerticalHalf == null) throw AssertionError("Expected tVerticalHalf to be non-null")
        val translateOp = tVerticalHalf.operations[0] as CssTransformOp.Translate
        expect(translateOp.x.value).toEqual(0f)
        expect(translateOp.y).toEqual(CssLength(50f, CssUnit.PERCENT))
        expect(tVerticalHalf.resolveScale()).toEqual(1.2f to 1.2f)
        expect(tVerticalHalf.resolveTranslationPx(200, 30)).toEqual(0f to 15f)

        val tPx = CssTransform.parse("translateX(14px) translateY(-6px)")
        expect(tPx).toBeNotNull(); if (tPx == null) throw AssertionError("Expected tPx to be non-null")
        expect(tPx.resolveTranslationPx(100, 100)).toEqual(14f to -6f)

        expect(CssTransform.parse("none")).toEqual(CssTransform.IDENTITY)
        expect(CssTransform.parse("   ")).toBeNull()
        expect(CssTransform.parse("not-a-transform")).toBeNull()

        val style = ComponentStyle()
        style.transform = tCenter
        style.markImportant(CssProperty.TRANSFORM)
        expect(style.isImportant(CssProperty.TRANSFORM)).toBe(true)
        val computed = style.toComputedStyle()
        expect(computed.transform).toEqual(tCenter)

    }


    it("testNotPseudoChainingAndDisabledLiveIncrementalRestyle") {

        val sheet = CssStyleSheet.parse(
            """
            .overlay-bar:not(.hidden) { opacity: 1; pointer-events: auto; cursor: pointer; }
            .overlay-bar.hidden { opacity: 0; pointer-events: none; cursor: none; }
            .badge:not(.muted):not(.hidden) { background-color: #ff6600; }
            .badge.muted { background-color: #666666; }
            .control-btn:not(:disabled) { opacity: 0.95; }
            .control-btn:disabled { opacity: 0.4; pointer-events: none; }
            .panel:disabled .panel-item { opacity: 0.35; }
            """.trimIndent()
        )

        val ruleNotHidden = sheet.rules.first { it.selector == ".overlay-bar:not(.hidden)" }
        expect(ruleNotHidden.specificity).toEqual(CssRule.computeSpecificity(".overlay-bar.active"))

        val bar = StyledContainer("overlay-bar").apply { addClass("overlay-bar") }
        val badge = StyledComponent("badge").apply { addClass("badge") }
        val btn = StyledComponent("control-btn").apply { addClass("control-btn") }
        val panelItem = StyledComponent("panel-item").apply { addClass("panel-item") }
        val panel = StyledContainer("panel").apply {
            addClass("panel")
            addChild(panelItem)
        }
        val root = Container().apply {
            addChild(bar)
            addChild(badge)
            addChild(btn)
            addChild(panel)
        }

        sheet.applyToTree(root)

        expect(bar.computedStyle?.opacity).toEqual(1.0f)
        expect(bar.computedStyle?.pointerEventsEnabled == true).toBe(true)
        expect(bar.computedStyle?.cursor).toEqual(CssCursor.POINTER)
        expect(badge.computedStyle?.backgroundColor).toEqual(RgbaColor(255, 102, 0, 255))
        expect(btn.computedStyle?.opacity).toEqual(0.95f)
        expect(panelItem.computedStyle?.opacity).toEqual(1.0f)

        // Toggle .hidden at runtime -> immediate incremental restyle without manual tree restyle
        bar.addClass("hidden")
        expect(bar.computedStyle?.opacity).toEqual(0.0f)
        expect(bar.computedStyle?.pointerEventsEnabled).toEqual(false)
        expect(bar.computedStyle?.cursor).toEqual(CssCursor.NONE)

        bar.removeClass("hidden")
        expect(bar.computedStyle?.opacity).toEqual(1.0f)
        expect(bar.computedStyle?.pointerEventsEnabled).toEqual(true)
        expect(bar.computedStyle?.cursor).toEqual(CssCursor.POINTER)

        expect(bar.toggleClass("hidden")).toBe(true)
        expect(bar.computedStyle?.opacity).toEqual(0.0f)
        expect(bar.toggleClass("hidden")).toBe(false)
        expect(bar.computedStyle?.opacity).toEqual(1.0f)

        // Chained :not(.muted):not(.hidden)
        badge.addClass("hidden")
        expect(badge.computedStyle?.backgroundColor).toBeNull()
        badge.removeClass("hidden")
        expect(badge.computedStyle?.backgroundColor).toEqual(RgbaColor(255, 102, 0, 255))
        badge.addClass("muted")
        expect(badge.computedStyle?.backgroundColor).toEqual(RgbaColor(102, 102, 102, 255))

        // :disabled & :not(:disabled) & ancestor:disabled
        btn.isEnabled = false
        expect(btn.computedStyle?.opacity).toEqual(0.4f)
        expect(btn.resolveEffectiveStyle().pointerEventsEnabled).toEqual(false)
        btn.isEnabled = true
        expect(btn.computedStyle?.opacity).toEqual(0.95f)
        expect(btn.resolveEffectiveStyle().pointerEventsEnabled).toEqual(true)

        panel.isEnabled = false
        expect(panelItem.computedStyle?.opacity).toEqual(0.35f)
        panel.isEnabled = true
        expect(panelItem.computedStyle?.opacity).toEqual(1.0f)

    }


    it("testThemeStyleSheetRegistryIsEmptyByDefaultAndCascadesDeterministically") {

        // GenericUI :common contains ZERO bundled theme.scss sheets by default
        expect(ThemeStyleSheetRegistry.getCompiledThemeStyleSheets().isEmpty()).toBe(true)

        val coreStyle = CssStyleSheet.parse(".token-box { opacity: 0.2; z-index: 1; }")
        val coreTheme = CssStyleSheet.parse(".token-box { opacity: 0.3; z-index: 2; }")
        val extStyle = CssStyleSheet.parse(".token-box { opacity: 0.4; z-index: 3; }")
        val extTheme = CssStyleSheet.parse(".token-box { opacity: 0.5; z-index: 4; }")
        val appStyle = CssStyleSheet.parse(".token-box { opacity: 0.6; z-index: 5; }")
        val appTheme = CssStyleSheet.parse(".token-box { opacity: 0.7; z-index: 6; }")
        val runtimeSheet = object : PrecompiledStyleSheet {
            override val name: String = "runtime"
            override val sourcePath: String = "runtime/override.css"
            override val rawCss: String = ""
            override val compiledRules: List<CompiledStyleRule> = emptyList()
            override val styleSheet: CssStyleSheet = CssStyleSheet.parse(".token-box { opacity: 0.85; z-index: 7; }")
        }
        val appStylePrecompiled = object : PrecompiledStyleSheet {
            override val name: String = "StylePrecompiled"
            override val sourcePath: String = "styles/style.scss"
            override val cssResourcePath: String = "app/style.css"
            override val rawCss: String = ""
            override val compiledRules: List<CompiledStyleRule> = emptyList()
            override val styleSheet: CssStyleSheet = appStyle
        }

        // Register out of order to verify deterministic sorting by cascade layer
        ThemeStyleSheetRegistry.registerCompiledThemeStyleSheet("app:theme", appTheme)
        ThemeStyleSheetRegistry.registerCompiledThemeStyleSheet("ext:media:theme", extTheme)
        ThemeStyleSheetRegistry.registerCompiledThemeStyleSheet("common:theme", coreTheme)
        ThemeStyleSheetRegistry.registerCompiledThemeStyleSheet("ext:media:style", extStyle)
        ThemeStyleSheetRegistry.registerCompiledThemeStyleSheet("common:style", coreStyle)

        expect(ThemeStyleSheetRegistry.getCompiledThemeStyleSheets()).toEqual(listOf(coreStyle, coreTheme, extStyle, extTheme, appTheme))

        val leaf = StyledComponent("token-box").apply { addClass("token-box") }
        val app = object : Application(initialContent = Container().apply { addChild(leaf) }) {}
        app.addStyleSheet(appStylePrecompiled)
        app.applyActiveStyleSheetsToRootContent()
        expect(leaf.computedStyle?.zIndex).toEqual(6)
        expect(leaf.computedStyle?.opacity).toEqual(0.7f)

        // Runtime sheet overrides app:theme
        app.addStyleSheet(runtimeSheet)
        expect(leaf.computedStyle?.zIndex).toEqual(7)
        expect(leaf.computedStyle?.opacity).toEqual(0.85f)

    }


    it("testCssKeyframesAndAnimationSpecsParseCleanly") {

        val css = CssStyleSheet.parse(
            """
            @keyframes fadeSlide {
                from { opacity: 0; transform: translate(0, 50%); }
                50% { opacity: 0.5; }
                to { opacity: 1; transform: translate(0, 0); }
            }
            .anim-target {
                animation: fadeSlide 300ms ease-out 50ms 2 alternate forwards;
            }
            .anim-longhand {
                animation-name: fadeSlide;
                animation-duration: 0.4s;
                animation-timing-function: cubic-bezier(0.2, 0.8, 0.2, 1);
                animation-iteration-count: infinite;
                animation-fill-mode: both;
                animation-play-state: paused;
            }
            """.trimIndent()
        )

        val frames = css.keyframes["fadeSlide"]
        expect(frames).toBeNotNull(); if (frames == null) throw AssertionError("Expected frames to be non-null")
        expect(frames["from"]?.get("opacity")).toEqual("0")
        expect(frames["from"]?.get("transform")).toEqual("translate(0, 50%)")
        expect(frames["50%"]?.get("opacity")).toEqual("0.5")
        expect(frames["to"]?.get("opacity")).toEqual("1")

        val targetStyle = css.resolveStyleForClasses(setOf("anim-target"))
        val specs = targetStyle.resolveEffectiveAnimations()
        expect(specs.size).toEqual(1)
        expect(specs[0].name).toEqual("fadeSlide")
        expect(specs[0].durationMs).toEqual(300f)
        expect(specs[0].delayMs).toEqual(50f)
        expect(specs[0].iterationCount).toEqual(com.nexustools.genericui.style.css.CssIterationCount.Finite(2f))
        expect(specs[0].direction).toEqual(CssAnimationDirection.ALTERNATE)
        expect(specs[0].fillMode).toEqual(CssAnimationFillMode.FORWARDS)

        val longhandStyle = css.resolveStyleForClasses(setOf("anim-longhand"))
        val lhSpecs = longhandStyle.resolveEffectiveAnimations()
        expect(lhSpecs.size).toEqual(1)
        expect(lhSpecs[0].name).toEqual("fadeSlide")
        expect(lhSpecs[0].durationMs).toEqual(400f)
        expect(lhSpecs[0].isInfinite).toBe(true)
        expect(lhSpecs[0].isPaused).toBe(true)
        expect(lhSpecs[0].fillMode).toEqual(CssAnimationFillMode.BOTH)

    }
}
