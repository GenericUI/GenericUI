package com.nexustools.genericui.style.css

import com.nexustools.genericui.component.action.Button
import com.nexustools.genericui.component.layout.Container
import com.nexustools.genericui.component.shell.Window
import com.nexustools.genericui.enums.bootstrap.FontWeight
import com.nexustools.genericui.enums.bootstrap.OverflowBehavior
import com.nexustools.genericui.enums.css.CssBorderStyle
import com.nexustools.genericui.enums.css.CssDisplay
import com.nexustools.genericui.enums.system.BackendTarget
import com.nexustools.genericui.event.KeyEvent
import com.nexustools.genericui.event.PointerEvent
import com.nexustools.genericui.geometry.Size
import com.nexustools.genericui.style.color.RgbaColor
import com.nexustools.genericui.style.transition.CssTimingFunction
import com.nexustools.knode.jest.dsl.JestSuite
import com.nexustools.knode.jest.dsl.JestSuiteNode
import com.nexustools.knode.jest.dsl.jestSuite

@JestSuite
val cssStyleSheetInvalidationAndCascadeSuite: JestSuiteNode = jestSuite("CssStyleSheetInvalidationAndCascadeTest") {

    it("collects targeted and whole-subtree descendant invalidation across class, id, tag, and pseudo ancestors") {
        val css = """
            .panel.expanded .item-label { color: #ff0000; }
            .panel.expanded > #special-btn { background-color: #00ff00; }
            .panel.expanded button { opacity: 0.9; }
            .hover-root:hover .hover-badge { opacity: 1; }
            .focus-root:focus .focus-ring { border-color: #0000ff; }
            .broad-ancestor * { color: #ffffff; }
        """.trimIndent()
        val sheet = CssStyleSheet.parse(css)

        val panel = Container()
        panel.addClass("panel", "expanded")

        // No matching ancestor class -> NONE
        val outNoneCls = linkedSetOf<String>()
        val noneMode = sheet.collectDescendantInvalidation(panel, listOf("unrelated"), outNoneCls, linkedSetOf(), linkedSetOf())
        expect(noneMode).toEqual(CssStyleSheet.DESCENDANT_INVALIDATION_NONE)

        // Matching ancestor change -> TARGETED with id, class, normalized tag
        val subjClasses = linkedSetOf<String>()
        val subjIds = linkedSetOf<String>()
        val subjTags = linkedSetOf<String>()
        val targetedMode = sheet.collectDescendantInvalidation(panel, listOf("expanded"), subjClasses, subjIds, subjTags)
        expect(targetedMode).toEqual(CssStyleSheet.DESCENDANT_INVALIDATION_TARGETED)
        expect("item-label" in subjClasses).toBe(true)
        expect("special-btn" in subjIds).toBe(true)
        expect("button" in subjTags).toBe(true)

        // Pseudo-hover invalidation on hovered ancestor
        val hoverRoot = Container()
        hoverRoot.addClass("hover-root")
        hoverRoot.dispatchPointerEnter(PointerEvent(4f, 4f))
        val hoverTargets = linkedSetOf<String>()
        val hoverMode = sheet.collectDescendantInvalidation(hoverRoot, listOf("pseudo:hover"), hoverTargets, linkedSetOf(), linkedSetOf())
        expect(hoverMode).toEqual(CssStyleSheet.DESCENDANT_INVALIDATION_TARGETED)
        expect("hover-badge" in hoverTargets).toBe(true)

        // Whole-subtree wildcard descendant rule
        val broad = Container()
        broad.addClass("broad-ancestor")
        val wholeMode = sheet.collectDescendantInvalidation(broad, listOf("broad-ancestor"), linkedSetOf(), linkedSetOf(), linkedSetOf())
        expect(wholeMode).toEqual(CssStyleSheet.DESCENDANT_INVALIDATION_WHOLE_SUBTREE)
    }

    it("collects targeted and whole-subtree media query invalidation when crossing breakpoints") {
        val css = """
            @media (min-width: 768px) {
              #main-nav { display: flex; }
              .desktop-card { padding: 16px; }
              button { font-size: 15px; }
              .tablet-shell > * { opacity: 0.95; }
              #shell-id > * { color: #222222; }
            }
            @media (min-width: 1200px) {
              * { box-sizing: border-box; }
            }
        """.trimIndent()
        val sheet = CssStyleSheet.parse(css)

        // Unchanged width is a no-op
        val unchangedMode = sheet.collectMediaInvalidation(800, 800, linkedSetOf(), linkedSetOf(), linkedSetOf())
        expect(unchangedMode).toEqual(CssStyleSheet.DESCENDANT_INVALIDATION_NONE)

        // Crossing 768px collects subject & ancestor targets
        val subjClasses = linkedSetOf<String>()
        val subjIds = linkedSetOf<String>()
        val subjTags = linkedSetOf<String>()
        val ancClasses = linkedSetOf<String>()
        val ancIds = linkedSetOf<String>()
        val ancTags = linkedSetOf<String>()
        val mode768 = sheet.collectMediaInvalidation(
            oldViewportWidthPx = 640,
            newViewportWidthPx = 900,
            outSubjectClasses = subjClasses,
            outSubjectIds = subjIds,
            outSubjectTags = subjTags,
            outAncestorClasses = ancClasses,
            outAncestorIds = ancIds,
            outAncestorTags = ancTags
        )
        expect(mode768).toEqual(CssStyleSheet.DESCENDANT_INVALIDATION_TARGETED)
        expect("main-nav" in subjIds).toBe(true)
        expect("desktop-card" in subjClasses).toBe(true)
        expect("button" in subjTags).toBe(true)
        expect("tablet-shell" in ancClasses && "shell-id" in ancIds).toBe(true)

        // Crossing 1200px triggers universal wildcard rule -> WHOLE_SUBTREE
        val mode1200 = sheet.collectMediaInvalidation(900, 1280, linkedSetOf(), linkedSetOf(), linkedSetOf())
        expect(mode1200).toEqual(CssStyleSheet.DESCENDANT_INVALIDATION_WHOLE_SUBTREE)

        expect(sheet.resolveMediaQueryBucket(640) != sheet.resolveMediaQueryBucket(900)).toBe(true)
    }

    it("combines nested composedSheets, filters per backend target, serializes backend CSS, and parses inline styles") {
        val emptyCombined = CssStyleSheet.combineCascade(emptyList())
        expect(emptyCombined.rules.isEmpty()).toBe(true)

        val swingSheet = CssStyleSheet.parse(
            """
            @backend(swing) {
              .badge { background-color: #102030; }
              @keyframes pulse {
                0% { opacity: 0.4; }
                100% { opacity: 1; }
              }
            }
            """.trimIndent()
        )
        val webSheet = CssStyleSheet.parse(
            """
            @web {
              .badge { background-color: #405060; }
              @media (min-width: 900px) { .badge { opacity: 0.9; } }
              @keyframes pulse {
                0% { opacity: 0.2; }
                100% { opacity: 0.8; }
              }
            }
            """.trimIndent()
        )

        expect(CssStyleSheet.combineCascade(listOf(swingSheet)) === swingSheet).toBe(true)

        val nestedCombined = CssStyleSheet.combineCascade(listOf(swingSheet, webSheet))
        val flattenedAgain = CssStyleSheet.combineCascade(listOf(nestedCombined))
        expect(flattenedAgain.composedSheets.size).toEqual(2)

        val forSwing = flattenedAgain.filterForBackend(BackendTarget.Swing)
        expect(flattenedAgain.filterForBackend(BackendTarget.Swing) === forSwing).toBe(true)
        val swingCssText = forSwing.toBackendCss(BackendTarget.Swing)
        expect(swingCssText.contains("#102030")).toBe(true)
        expect(swingCssText.contains("#405060")).toBe(false)
        expect(swingCssText.contains("@keyframes pulse")).toBe(true)

        val webCssText = flattenedAgain.toWebCss()
        expect(webCssText.contains("#405060")).toBe(true)
        expect(webCssText.contains("@media (min-width: 900px)")).toBe(true)
        expect(webCssText.contains("#102030")).toBe(false)

        val inlineComputed = CssStyleSheet.parseInlineStyle("color: #ff1122; padding: 8px 12px; opacity: 0.75; border-radius: 6px;")
        expect(inlineComputed.textColor).toEqual(RgbaColor(255, 17, 34, 1f))
        expect(inlineComputed.opacity).toEqual(0.75f)
        expect(inlineComputed.borderRadius).toEqual(CssCornerRadii.px(6f))
    }

    it("exercises ComponentStyle merge, system filtering, single-property incremental compute, custom properties, and clear") {
        val baseStyle = ComponentStyle()
        baseStyle.important {
            color = RgbaColor(255, 0, 0, 1f)
        }
        baseStyle.opacity = 0.5f

        val overlayStyle = ComponentStyle()
        overlayStyle.color = RgbaColor(0, 255, 0, 1f) // ignored when respectImportant=true
        overlayStyle.opacity = 0.8f
        overlayStyle.setBorder(width = CssLength.px(2f), style = CssBorderStyle.DASHED, color = RgbaColor(10, 20, 30, 1f))
        overlayStyle.setFlex(grow = 2f, shrink = 0f, basis = CssLength.px(120f))
        overlayStyle.fontWeight = FontWeight.BOLD
        overlayStyle.overflowX = OverflowBehavior.HIDDEN
        overlayStyle.filter = CssFilter.blur(CssLength.px(4f))
        overlayStyle.setCustomProperty("invalid-no-prefix", CssCustomPropertyValue.RawTokens("bad"))
        overlayStyle.setCustomProperty("--Brand-Tint", CssCustomPropertyValue.Color(RgbaColor(33, 66, 99, 1f)))
        expect(overlayStyle.customProperties.containsKey("--brand-tint")).toBe(true)
        expect(overlayStyle.customProperties.containsKey("invalid-no-prefix")).toBe(false)

        // respectImportant = true preserves base !important color
        val mergedRespect = ComponentStyle()
        mergedRespect.copyFrom(baseStyle)
        mergedRespect.mergeFrom(overlayStyle, respectImportant = true)
        expect(mergedRespect.color).toEqual(RgbaColor(255, 0, 0, 1f))
        expect(mergedRespect.opacity).toEqual(0.8f)
        expect(mergedRespect.flexGrow).toEqual(2f)

        // respectImportant = false overrides even !important
        val mergedForce = ComponentStyle()
        mergedForce.copyFrom(baseStyle)
        mergedForce.mergeFrom(overlayStyle, respectImportant = false)
        expect(mergedForce.color).toEqual(RgbaColor(0, 255, 0, 1f))

        // copyFilteredForSystemComponent strips typography & aesthetic skin when disallowed, keeps filter if allowFilter=true
        val stripped = overlayStyle.copyFilteredForSystemComponent(allowTypography = false, allowAestheticSkin = false, allowFilter = true)
        expect(stripped.flexGrow).toEqual(2f)
        expect(stripped.fontWeight).toBeNull()
        expect(stripped.filter).toBeNotNull()

        val fullSys = overlayStyle.copyFilteredForSystemComponent(allowTypography = true, allowAestheticSkin = true)
        expect(fullSys.fontWeight).toEqual(FontWeight.BOLD)
        expect(fullSys.borderWidth).toBeNotNull()

        // Incremental single-property patch onto ComputedStyle + sheetBase reset
        val sheetBase = baseStyle.toComputedStyle()
        var current = sheetBase
        overlayStyle.borderRadius = CssCornerRadii.px(10f)
        current = overlayStyle.applySinglePropertyToComputed(CssProperty.BORDER_RADIUS, current, sheetBase)
        expect(current.borderRadius).toEqual(CssCornerRadii.px(10f))
        current = overlayStyle.applySinglePropertyToComputed(CssProperty.FONT_WEIGHT, current, sheetBase)
        expect(current.fontWeight).toEqual(FontWeight.BOLD)
        current = overlayStyle.applySinglePropertyToComputed(CssProperty.OVERFLOW_X, current, sheetBase)
        expect(current.overflowX).toEqual(OverflowBehavior.HIDDEN)

        overlayStyle.clear()
        expect(overlayStyle.isEmpty()).toBe(true)
        val afterClearReset = overlayStyle.applySinglePropertyToComputed(CssProperty.COLOR, current, sheetBase)
        expect(afterClearReset.textColor).toEqual(RgbaColor(255, 0, 0, 1f))
    }

    it("invalidates descendant styles, steps/finishes transitions, dispatches events, manages timers, and updates headless Window state") {
        val sheet = CssStyleSheet.parse(
            """
            .card.highlighted .card-btn { color: #ff8800; }
            @media (min-width: 900px) { .card-btn { opacity: 0.85; } }
            """.trimIndent()
        )
        val root = Container()
        root.addClass("card")
        val btn = Button("Save")
        btn.addClass("card-btn")
        root.addChild(btn)

        root.applyStyleSheet(sheet, viewportWidthPx = 600)
        expect(btn.resolveEffectiveAncestorStyleSheet() === sheet).toBe(true)
        expect(btn.hasCachedSheetBaseStyle()).toBe(true)
        expect(btn.resolveActiveMediaQueryBucket(600) != btn.resolveActiveMediaQueryBucket(1100)).toBe(true)
        expect(btn.isStyledForCurrentTheme()).toBe(true)
        expect(btn.isStyledAtViewportAndTheme(600)).toBe(true)

        // Adding/removing matching ancestor class invalidates descendant cache and synchronously restyles descendants
        root.addClass("highlighted")
        expect(btn.hasCachedSheetBaseStyle()).toBe(true)
        expect(btn.computedStyle?.textColor).toEqual(RgbaColor(255, 136, 0, 1f))
        root.removeClass("highlighted")
        expect(btn.computedStyle?.textColor).toBeNull()
        root.addClass("highlighted")
        expect(btn.computedStyle?.textColor).toEqual(RgbaColor(255, 136, 0, 1f))

        // Pointer/key/context-menu event dispatching without native impl
        var entered = 0
        var left = 0
        var ctxClicks = 0
        var keysDown = 0
        var keysUp = 0
        btn.onPointerEnter = { entered++ }
        btn.onPointerLeave = { left++ }
        btn.onContextMenu { ctxClicks++ }
        btn.onKeyDown = { keysDown++ }
        btn.onKeyUp = { keysUp++ }
        btn.dispatchPointerEnter(PointerEvent(10f, 10f))
        expect(btn.isHovered).toBe(true)
        btn.dispatchPointerLeave(PointerEvent(10f, 10f))
        expect(btn.isHovered).toBe(false)
        btn.dispatchContextMenu(5f, 6f)
        btn.triggerKeyDown(KeyEvent(key = "Enter"))
        btn.triggerKeyUp(KeyEvent(key = "Enter"))
        expect(entered).toEqual(1)
        expect(left).toEqual(1)
        expect(ctxClicks).toEqual(1)
        expect(keysDown).toEqual(1)
        expect(keysUp).toEqual(1)

        // Transitions, animations, and lifecycle timers clean up cleanly
        root.stepTransitions(16f)
        root.finishTransitions()
        val animHandle = btn.animate(durationMs = 200, timingFunction = CssTimingFunction.LINEAR, onUpdate = {})
        expect(animHandle.isRunning).toBe(true)
        btn.cancelAnimations()
        expect(!animHandle.isRunning).toBe(true)

        val t1 = btn.setTimeout(1000) {}
        val t2 = btn.setInterval(1000) {}
        expect(t1 > 0).toBe(true)
        expect(t2 > 0).toBe(true)
        btn.clearTimeout(t1)
        btn.clearInterval(t2)
        btn.clearAllTimers()

        // Headless Window title, listeners, icon, alwaysOnTop, undecorated
        val win = Window("Initial Title", Size(800, 600))
        val observedTitles = mutableListOf<String>()
        val listener: (String) -> Unit = { observedTitles.add(it) }
        win.addOnWindowTitleChanged(listener)
        win.setTitle("Updated Title")
        expect(win.getTitle()).toEqual("Updated Title")
        win.removeOnWindowTitleChanged(listener)
        win.setTitle("Final Title")
        expect(observedTitles).toEqual(listOf("Updated Title"))

        win.setWindowIcon("res://drawable/app_icon")
        expect(win.getWindowIcon()).toEqual("res://drawable/app_icon")
        win.setAlwaysOnTop(true)
        win.setUndecorated(true)
        win.setAspectRatio(16.0 / 9.0)
        expect(win.getAspectRatio()).toEqual(16.0 / 9.0)
    }
}
