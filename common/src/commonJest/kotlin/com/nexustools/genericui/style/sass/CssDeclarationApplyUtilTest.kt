package com.nexustools.genericui.style.sass

import com.nexustools.genericui.enums.bootstrap.AlignItems
import com.nexustools.genericui.enums.bootstrap.AlignSelf
import com.nexustools.genericui.enums.bootstrap.FlexDirection
import com.nexustools.genericui.enums.bootstrap.FlexWrap
import com.nexustools.genericui.enums.bootstrap.FontWeight
import com.nexustools.genericui.enums.bootstrap.JustifyContent
import com.nexustools.genericui.enums.bootstrap.OverflowBehavior
import com.nexustools.genericui.enums.bootstrap.TextAlignment
import com.nexustools.genericui.enums.bootstrap.TextOverflow
import com.nexustools.genericui.enums.bootstrap.TextTransform
import com.nexustools.genericui.enums.css.CssAlignContent
import com.nexustools.genericui.enums.css.CssAnimationDirection
import com.nexustools.genericui.enums.css.CssAnimationFillMode
import com.nexustools.genericui.enums.css.CssAnimationPlayState
import com.nexustools.genericui.enums.css.CssBackgroundAttachment
import com.nexustools.genericui.enums.css.CssBackgroundClip
import com.nexustools.genericui.enums.css.CssBackgroundOrigin
import com.nexustools.genericui.enums.css.CssBackgroundRepeat
import com.nexustools.genericui.enums.css.CssBorderCollapse
import com.nexustools.genericui.enums.css.CssBorderStyle
import com.nexustools.genericui.enums.css.CssBoxSizing
import com.nexustools.genericui.enums.css.CssClear
import com.nexustools.genericui.enums.css.CssCursor
import com.nexustools.genericui.enums.css.CssDisplay
import com.nexustools.genericui.enums.css.CssFloat
import com.nexustools.genericui.enums.css.CssFontStyle
import com.nexustools.genericui.enums.css.CssGridAutoFlow
import com.nexustools.genericui.enums.css.CssJustifyItems
import com.nexustools.genericui.enums.css.CssJustifySelf
import com.nexustools.genericui.enums.css.CssListStyleType
import com.nexustools.genericui.enums.css.CssPointerEvents
import com.nexustools.genericui.enums.css.CssPosition
import com.nexustools.genericui.enums.css.CssTextDecoration
import com.nexustools.genericui.enums.css.CssUserSelect
import com.nexustools.genericui.enums.css.CssVerticalAlign
import com.nexustools.genericui.enums.css.CssVisibility
import com.nexustools.genericui.enums.css.CssWhiteSpace
import com.nexustools.genericui.enums.css.CssWordBreak
import com.nexustools.genericui.enums.ui.ObjectFit
import com.nexustools.genericui.style.color.RgbaColor
import com.nexustools.genericui.style.css.ComponentStyle
import com.nexustools.genericui.style.css.CssAspectRatio
import com.nexustools.genericui.style.css.CssContentValue
import com.nexustools.genericui.style.css.CssCustomPropertyValue
import com.nexustools.genericui.style.css.CssLength
import com.nexustools.genericui.style.css.CssProperty
import com.nexustools.genericui.style.css.CssTransitionProperty
import com.nexustools.genericui.style.css.px
import com.nexustools.knode.jest.dsl.JestSuite
import com.nexustools.knode.jest.dsl.JestSuiteNode
import com.nexustools.knode.jest.dsl.jestSuite

@JestSuite
val cssDeclarationApplyUtilSuite: JestSuiteNode = jestSuite("CssDeclarationApplyUtilTest") {

    it("handlesBlankInputsImportantOverridesAndCustomProperties") {
        val style = ComponentStyle()
        CssDeclarationApplyUtil.applyDeclaration(style, "   ", "10px")
        CssDeclarationApplyUtil.applyDeclaration(style, "width", "   !important  ")
        expect(style.width).toBeNull()

        CssDeclarationApplyUtil.applyDeclaration(style, "color", "#ff0000 !important")
        expect(style.color).toEqual(RgbaColor(255, 0, 0, 255))
        expect(style.isImportant(CssProperty.COLOR)).toBe(true)

        // Non-important declaration must not overwrite !important property
        CssDeclarationApplyUtil.applyDeclaration(style, "color", "#00ff00", important = false)
        expect(style.color).toEqual(RgbaColor(255, 0, 0, 255))

        // Important declaration overwrites existing !important property
        CssDeclarationApplyUtil.applyDeclaration(style, "color", "#0000ff", important = true)
        expect(style.color).toEqual(RgbaColor(0, 0, 255, 255))

        // Custom properties including --bs-aspect-ratio
        CssDeclarationApplyUtil.applyDeclaration(style, "--brand", "#112233")
        expect(style.customProperties["--brand"]).toEqual(
            CssCustomPropertyValue.Color(RgbaColor(0x11, 0x22, 0x33, 255))
        )

        CssDeclarationApplyUtil.applyDeclaration(style, "--bs-aspect-ratio", "0%")
        expect(style.aspectRatio).toBeNull()
        CssDeclarationApplyUtil.applyDeclaration(style, "--bs-aspect-ratio", "56.25%")
        expect(style.aspectRatio).toEqual(CssAspectRatio.of(100f, 56.25f))
    }

    it("parsesBackgroundBorderOutlineBoxModelAndLogicalSpacingProperties") {
        val style = CssDeclarationApplyUtil.fromDeclarations(
            linkedMapOf(
                "background" to "linear-gradient(90deg, #111111, #222222)",
                "background-size" to "cover",
                "background-position" to "center",
                "background-repeat" to "no-repeat",
                "background-attachment" to "fixed",
                "-webkit-background-clip" to "text",
                "background-origin" to "content-box",
                "accent-color" to "var(--bs-body-color)",
                "opacity" to "0.75",
                "display" to "flex",
                "visibility" to "hidden",
                "position" to "sticky",
                "inset" to "4px 8px 12px 16px",
                "min-width" to "10px",
                "max-width" to "500px",
                "min-height" to "20px",
                "max-height" to "600px",
                "margin-inline" to "14px",
                "margin-block" to "6px",
                "padding-inline" to "18px",
                "padding-block" to "10px",
                "box-sizing" to "border-box",
                "float" to "left",
                "clear" to "both",
                "border-collapse" to "collapse",
                "border-spacing" to "4px",
                "border" to "2px solid rgb(10, 20, 30)",
                "border-top-left-radius" to "6px",
                "border-top-right-radius" to "8px",
                "border-bottom-right-radius" to "10px",
                "border-bottom-left-radius" to "12px",
                "outline" to "3px dashed #abcdef",
                "outline-offset" to "2px"
            ),
            isDarkTheme = true
        )

        expect(style.backgroundImage).toBeNotNull()
        expect(style.backgroundSize).toBeNotNull()
        expect(style.backgroundPosition).toBeNotNull()
        expect(style.backgroundRepeat).toEqual(CssBackgroundRepeat.NO_REPEAT)
        expect(style.backgroundAttachment).toEqual(CssBackgroundAttachment.FIXED)
        expect(style.backgroundClip).toEqual(CssBackgroundClip.TEXT)
        expect(style.backgroundOrigin).toEqual(CssBackgroundOrigin.CONTENT_BOX)
        expect(style.accentColor).toEqual(RgbaColor(0xde, 0xe2, 0xe6, 255))
        expect(style.opacity).toEqual(0.75f)
        expect(style.display).toEqual(CssDisplay.FLEX)
        expect(style.visibility).toEqual(CssVisibility.HIDDEN)
        expect(style.position).toEqual(CssPosition.STICKY)
        expect(style.top).toEqual(4.px)
        expect(style.right).toEqual(8.px)
        expect(style.bottom).toEqual(12.px)
        expect(style.left).toEqual(16.px)
        expect(style.minWidth).toEqual(10.px)
        expect(style.maxWidth).toEqual(500.px)
        expect(style.minHeight).toEqual(20.px)
        expect(style.maxHeight).toEqual(600.px)
        expect(style.marginLeft).toEqual(14.px)
        expect(style.marginRight).toEqual(14.px)
        expect(style.marginTop).toEqual(6.px)
        expect(style.marginBottom).toEqual(6.px)
        expect(style.paddingLeft).toEqual(18.px)
        expect(style.paddingRight).toEqual(18.px)
        expect(style.paddingTop).toEqual(10.px)
        expect(style.paddingBottom).toEqual(10.px)
        expect(style.boxSizing).toEqual(CssBoxSizing.BORDER_BOX)
        expect(style.floatSide).toEqual(CssFloat.LEFT)
        expect(style.clearSide).toEqual(CssClear.BOTH)
        expect(style.borderCollapse).toEqual(CssBorderCollapse.COLLAPSE)
        expect(style.borderSpacing).toEqual(4.px)
        expect(style.borderStyle).toEqual(CssBorderStyle.SOLID)
        expect(style.borderColor).toEqual(RgbaColor(10, 20, 30, 255))
        expect(style.borderTopWidth).toEqual(2.px)
        expect(style.borderRadius?.topLeft).toEqual(6.px)
        expect(style.borderRadius?.topRight).toEqual(8.px)
        expect(style.borderRadius?.bottomRight).toEqual(10.px)
        expect(style.borderRadius?.bottomLeft).toEqual(12.px)
        expect(style.outlineStyle).toEqual(CssBorderStyle.DASHED)
        expect(style.outlineWidth).toEqual(3.px)
        expect(style.focusRingWidth).toEqual(3.px)
        expect(style.outlineColor).toEqual(RgbaColor(0xab, 0xcd, 0xef, 255))
        expect(style.outlineOffset).toEqual(2.px)

        // Side-specific border shorthands and "none" resets
        CssDeclarationApplyUtil.applyDeclaration(style, "border-top", "4px dotted #ff0000")
        CssDeclarationApplyUtil.applyDeclaration(style, "border-right", "none")
        CssDeclarationApplyUtil.applyDeclaration(style, "border-bottom", "1px solid #00ff00")
        CssDeclarationApplyUtil.applyDeclaration(style, "border-left", "5px double #0000ff")
        expect(style.borderTopWidth).toEqual(4.px)
        expect(style.borderTopStyle).toEqual(CssBorderStyle.DOTTED)
        expect(style.borderRightWidth).toEqual(CssLength.ZERO)
        expect(style.borderBottomColor).toEqual(RgbaColor(0, 255, 0, 255))
        expect(style.borderLeftStyle).toEqual(CssBorderStyle.DOUBLE)

        CssDeclarationApplyUtil.applyDeclaration(style, "border", "0")
        expect(style.borderStyle).toEqual(CssBorderStyle.NONE)
        expect(style.borderTopWidth).toEqual(CssLength.ZERO)
        CssDeclarationApplyUtil.applyDeclaration(style, "outline", "none")
        expect(style.outlineStyle).toEqual(CssBorderStyle.NONE)
        expect(style.outlineWidth).toEqual(CssLength.ZERO)
        CssDeclarationApplyUtil.applyDeclaration(style, "focus-ring-width", "4px")
        CssDeclarationApplyUtil.applyDeclaration(style, "focus-ring-color", "#123456")
        expect(style.focusRingWidth).toEqual(4.px)
        expect(style.focusRingColor).toEqual(RgbaColor(0x12, 0x34, 0x56, 255))
    }

    it("parsesTypographyFlexGridTransitionAnimationAndFilterProperties") {
        val style = CssDeclarationApplyUtil.fromDeclarations(
            linkedMapOf(
                "box-shadow" to "0px 2px 6px rgba(0, 0, 0, 0.5)",
                "text-shadow" to "1px 1px 2px #000000",
                "font-family" to "\"Inter\", sans-serif",
                "font-size" to "15px",
                "font-weight" to "550",
                "font-style" to "italic",
                "line-height" to "1.5",
                "letter-spacing" to "0.5px",
                "text-align" to "justify",
                "text-decoration" to "underline",
                "text-transform" to "uppercase",
                "text-overflow" to "ellipsis",
                "white-space" to "nowrap",
                "word-break" to "break-all",
                "vertical-align" to "middle",
                "text-indent" to "12px",
                "list-style" to "inside square",
                "content" to "\"Hello\"",
                "flex-direction" to "column-reverse",
                "flex-wrap" to "wrap-reverse",
                "justify-content" to "space-evenly",
                "align-items" to "baseline",
                "align-self" to "stretch",
                "align-content" to "space-between",
                "flex" to "2 3 120px",
                "order" to "5",
                "gap" to "10px 20px",
                "grid-template-columns" to "100px 1fr",
                "grid-template-rows" to "auto 50px",
                "grid-template-areas" to "\"head head\" \"nav main\"",
                "grid-area" to "main",
                "grid-column-start" to "1",
                "grid-column-end" to "span 2",
                "grid-row" to "2 / 4",
                "grid-auto-flow" to "column dense",
                "grid-auto-rows" to "40px",
                "grid-auto-columns" to "80px",
                "place-items" to "center start",
                "place-self" to "end stretch",
                "place-content" to "center space-around",
                "transition-property" to "opacity, width",
                "transition-duration" to "150ms, 300ms",
                "transition-timing-function" to "linear, ease-out",
                "transition-delay" to "10ms, 20ms",
                "overflow" to "hidden",
                "cursor" to "pointer",
                "pointer-events" to "none",
                "-webkit-user-select" to "none",
                "object-fit" to "scale-down",
                "z-index" to "99",
                "transform" to "translateX(10px)",
                "transform-origin" to "top left",
                "animation" to "fadeIn 300ms ease-in 50ms infinite alternate forwards paused",
                "filter" to "blur(4px)",
                "-webkit-backdrop-filter" to "blur(8px)"
            )
        )

        expect(style.boxShadow).toBeNotNull()
        expect(style.textShadow).toBeNotNull()
        expect(style.fontFamily).toBeNotNull()
        expect(style.fontSize).toEqual(15.px)
        expect(style.fontWeightNumeric).toEqual(550)
        expect(style.fontStyle).toEqual(CssFontStyle.ITALIC)
        expect(style.lineHeight?.value).toEqual(1.5f)
        expect(style.letterSpacing).toEqual(0.5.px)
        expect(style.textAlign).toEqual(TextAlignment.JUSTIFY)
        expect(style.textDecoration).toEqual(CssTextDecoration.UNDERLINE)
        expect(style.textTransform).toEqual(TextTransform.UPPERCASE)
        expect(style.textOverflow).toEqual(TextOverflow.ELLIPSIS)
        expect(style.whiteSpace).toEqual(CssWhiteSpace.NOWRAP)
        expect(style.wordBreak).toEqual(CssWordBreak.BREAK_ALL)
        expect(style.verticalAlign).toEqual(CssVerticalAlign.MIDDLE)
        expect(style.textIndent).toEqual(12.px)
        expect(style.listStyleType).toEqual(CssListStyleType.SQUARE)
        expect(style.content).toEqual(CssContentValue.Text("Hello"))
        expect(style.flexDirection).toEqual(FlexDirection.COLUMN_REVERSE)
        expect(style.flexWrap).toEqual(FlexWrap.WRAP_REVERSE)
        expect(style.justifyContent).toEqual(JustifyContent.AROUND) // overwritten by place-content
        expect(style.alignItems).toEqual(AlignItems.CENTER) // overwritten by place-items
        expect(style.alignSelf).toEqual(AlignSelf.END) // overwritten by place-self
        expect(style.alignContent).toEqual(CssAlignContent.CENTER) // overwritten by place-content
        expect(style.flexGrow).toEqual(2f)
        expect(style.flexShrink).toEqual(3f)
        expect(style.flexBasis).toEqual(120.px)
        expect(style.order).toEqual(5)
        expect(style.gap).toEqual(10.px)
        expect(style.rowGap).toEqual(10.px)
        expect(style.columnGap).toEqual(20.px)
        expect(style.gridTemplateColumns).toBeNotNull()
        expect(style.gridTemplateRows).toBeNotNull()
        expect(style.gridTemplateAreas).toBeNotNull()
        expect(style.gridArea).toBeNotNull()
        expect(style.gridColumnStart).toBeNotNull()
        expect(style.gridColumnEnd).toBeNotNull()
        expect(style.gridRow).toBeNotNull()
        expect(style.gridAutoFlow).toEqual(CssGridAutoFlow.COLUMN_DENSE)
        expect(style.gridAutoRows).toBeNotNull()
        expect(style.gridAutoColumns).toBeNotNull()
        expect(style.justifyItems).toEqual(CssJustifyItems.START)
        expect(style.justifySelf).toEqual(CssJustifySelf.STRETCH)
        expect(style.transitionProperties?.size).toEqual(2)
        expect(style.transitionProperties?.get(0)).toEqual(CssTransitionProperty.Property(CssProperty.OPACITY))
        expect(style.transitionDurations?.size).toEqual(2)
        expect(style.transitionTimingFunctions?.size).toEqual(2)
        expect(style.transitionDelays?.size).toEqual(2)
        expect(style.overflow).toEqual(OverflowBehavior.HIDDEN)
        expect(style.overflowX).toEqual(OverflowBehavior.HIDDEN)
        expect(style.overflowY).toEqual(OverflowBehavior.HIDDEN)
        expect(style.cursor).toEqual(CssCursor.POINTER)
        expect(style.pointerEvents).toEqual(CssPointerEvents.NONE)
        expect(style.userSelect).toEqual(CssUserSelect.NONE)
        expect(style.objectFit).toEqual(ObjectFit.SCALE_DOWN)
        expect(style.zIndex).toEqual(99)
        expect(style.transform).toBeNotNull()
        expect(style.transformOrigin).toBeNotNull()
        expect(style.animations?.size).toEqual(1)
        expect(style.animations?.first()?.isInfinite).toBe(true)
        expect(style.animations?.first()?.isPaused).toBe(true)
        expect(style.filter).toBeNotNull()
        expect(style.backdropFilter).toBeNotNull()

        // Test flex shorthand 1-arg, 2-arg, none, auto, initial
        val flexStyle = ComponentStyle()
        CssDeclarationApplyUtil.applyDeclaration(flexStyle, "flex", "none")
        expect(flexStyle.flexGrow).toEqual(0f)
        expect(flexStyle.flexShrink).toEqual(0f)
        expect(flexStyle.flexBasis).toEqual(CssLength.AUTO)

        CssDeclarationApplyUtil.applyDeclaration(flexStyle, "flex", "auto")
        expect(flexStyle.flexGrow).toEqual(1f)
        expect(flexStyle.flexShrink).toEqual(1f)

        CssDeclarationApplyUtil.applyDeclaration(flexStyle, "flex", "initial")
        expect(flexStyle.flexGrow).toEqual(0f)
        expect(flexStyle.flexShrink).toEqual(1f)

        CssDeclarationApplyUtil.applyDeclaration(flexStyle, "flex", "2")
        expect(flexStyle.flexGrow).toEqual(2f)
        expect(flexStyle.flexBasis).toEqual(CssLength.percent(0f))

        CssDeclarationApplyUtil.applyDeclaration(flexStyle, "flex", "200px")
        expect(flexStyle.flexGrow).toEqual(1f)
        expect(flexStyle.flexBasis).toEqual(200.px)

        CssDeclarationApplyUtil.applyDeclaration(flexStyle, "flex", "2 150px")
        expect(flexStyle.flexGrow).toEqual(2f)
        expect(flexStyle.flexShrink).toEqual(1f)
        expect(flexStyle.flexBasis).toEqual(150.px)

        CssDeclarationApplyUtil.applyDeclaration(flexStyle, "flex", "3 4")
        expect(flexStyle.flexGrow).toEqual(3f)
        expect(flexStyle.flexShrink).toEqual(4f)
        expect(flexStyle.flexBasis).toEqual(CssLength.percent(0f))

        // Longhand animation properties
        CssDeclarationApplyUtil.applyDeclaration(flexStyle, "animation-name", "slide, fade")
        CssDeclarationApplyUtil.applyDeclaration(flexStyle, "animation-duration", "200ms, 400ms")
        CssDeclarationApplyUtil.applyDeclaration(flexStyle, "animation-timing-function", "linear, ease-out")
        CssDeclarationApplyUtil.applyDeclaration(flexStyle, "animation-delay", "50ms")
        CssDeclarationApplyUtil.applyDeclaration(flexStyle, "animation-iteration-count", "2, infinite")
        CssDeclarationApplyUtil.applyDeclaration(flexStyle, "animation-direction", "reverse")
        CssDeclarationApplyUtil.applyDeclaration(flexStyle, "animation-fill-mode", "both")
        CssDeclarationApplyUtil.applyDeclaration(flexStyle, "animation-play-state", "paused")
        expect(flexStyle.animationNames).toEqual(listOf("slide", "fade"))
        expect(flexStyle.animationDurations?.size).toEqual(2)
        expect(flexStyle.animationIterationCounts?.size).toEqual(2)
        expect(flexStyle.animationDirections).toEqual(listOf(CssAnimationDirection.REVERSE))
        expect(flexStyle.animationFillModes).toEqual(listOf(CssAnimationFillMode.BOTH))
        expect(flexStyle.animationPlayStates).toEqual(listOf(CssAnimationPlayState.PAUSED))
    }
}
