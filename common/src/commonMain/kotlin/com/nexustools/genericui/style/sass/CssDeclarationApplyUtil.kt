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
import com.nexustools.genericui.style.css.CssAnimationSpec
import com.nexustools.genericui.style.css.CssAspectRatio
import com.nexustools.genericui.style.css.CssBackgroundImage
import com.nexustools.genericui.style.css.CssBackgroundPosition
import com.nexustools.genericui.style.css.CssBackgroundSize
import com.nexustools.genericui.style.css.CssContentValue
import com.nexustools.genericui.style.css.CssCornerRadii
import com.nexustools.genericui.style.css.CssCustomCursor
import com.nexustools.genericui.style.css.CssCustomPropertyValue
import com.nexustools.genericui.style.css.CssEdgeLengths
import com.nexustools.genericui.style.css.CssFilter
import com.nexustools.genericui.style.css.CssFontFamily
import com.nexustools.genericui.style.css.CssGridArea
import com.nexustools.genericui.style.css.CssGridLine
import com.nexustools.genericui.style.css.CssGridPlacement
import com.nexustools.genericui.style.css.CssGridTemplateAreas
import com.nexustools.genericui.style.css.CssGridTrackList
import com.nexustools.genericui.style.css.CssIterationCount
import com.nexustools.genericui.style.css.CssLength
import com.nexustools.genericui.style.css.CssMathEvaluator
import com.nexustools.genericui.style.css.CssProperty
import com.nexustools.genericui.style.css.CssShadowList
import com.nexustools.genericui.style.css.CssStyleSheet
import com.nexustools.genericui.style.css.CssTransform
import com.nexustools.genericui.style.css.CssTransitionProperty
import com.nexustools.genericui.style.gradient.Gradient.Gradient
import com.nexustools.genericui.style.transition.CssTimingFunction
import com.nexustools.genericui.style.transition.CssTransitionSpec

/**
 * Internal helper that parses CSS declarations into strongly-typed [ComponentStyle] properties
 * during SCSS/CSS compilation without exposing any string-keyed declaration API on [ComponentStyle].
 */
internal object CssDeclarationApplyUtil {

    private val IMPORTANT_REGEX = Regex("!\\s*important", RegexOption.IGNORE_CASE)
    private val WHITESPACE_REGEX = Regex("\\s+")

    fun fromDeclarations(
        declarations: Map<String, String>,
        isDarkTheme: Boolean = false
    ): ComponentStyle {
        val style = ComponentStyle()
        style.update {
            for ((k, v) in declarations) {
                applyDeclaration(this, k, v, isDarkTheme = isDarkTheme)
            }
        }
        return style
    }

    private inline fun ComponentStyle.setProp(
        cssProp: CssProperty,
        important: Boolean,
        setter: () -> Unit
    ) {
        if (!important && isImportant(cssProp)) return
        setter()
        if (important) markImportant(cssProp, true)
    }

    fun applyDeclaration(
        style: ComponentStyle,
        propertyName: String,
        rawValue: String,
        important: Boolean = false,
        isDarkTheme: Boolean = false
    ) {
        val propName = propertyName.trim().lowercase()
        if (propName.isEmpty()) return

        val hasBangImportant = rawValue.contains("!important", ignoreCase = true)
        val cleanVal = rawValue.replace(IMPORTANT_REGEX, "").trim()
        if (cleanVal.isEmpty()) return
        val isImp = important || hasBangImportant

        if (propName.startsWith("--")) {
            style.setCustomProperty(propName, CssCustomPropertyValue.parse(cleanVal, isDarkTheme))
            if (propName == "--bs-aspect-ratio") {
                val pct = cleanVal.removeSuffix("%").trim().toFloatOrNull()
                if (pct != null && pct > 0f) {
                    style.setProp(CssProperty.ASPECT_RATIO, isImp) {
                        style.aspectRatio = CssAspectRatio.of(100f, pct)
                    }
                }
            }
            return
        }

        when (propName) {
            "background-color" -> resolveColor(cleanVal, isDarkTheme)?.let {
                style.setProp(CssProperty.BACKGROUND_COLOR, isImp) { style.backgroundColor = it }
            }
            "background" -> {
                val grad = Gradient.fromCss(cleanVal)
                if (grad != null) {
                    style.setProp(CssProperty.BACKGROUND_IMAGE, isImp) {
                        style.backgroundImage = CssBackgroundImage.fromGradient(grad)
                    }
                }
                val color = CssStyleSheet.extractColorFromBackgroundShorthand(cleanVal, isDarkTheme)
                    ?: resolveColor(cleanVal, isDarkTheme)
                if (color != null) {
                    style.setProp(CssProperty.BACKGROUND_COLOR, isImp) { style.backgroundColor = color }
                } else if (grad == null) {
                    CssBackgroundImage.parse(cleanVal)?.let {
                        style.setProp(CssProperty.BACKGROUND_IMAGE, isImp) { style.backgroundImage = it }
                    }
                }
            }
            "background-image" -> CssBackgroundImage.parse(cleanVal)?.let {
                style.setProp(CssProperty.BACKGROUND_IMAGE, isImp) { style.backgroundImage = it }
            }
            "background-size" -> CssBackgroundSize.parse(cleanVal)?.let {
                style.setProp(CssProperty.BACKGROUND_SIZE, isImp) { style.backgroundSize = it }
            }
            "background-position" -> CssBackgroundPosition.parse(cleanVal)?.let {
                style.setProp(CssProperty.BACKGROUND_POSITION, isImp) { style.backgroundPosition = it }
            }
            "background-repeat" -> CssBackgroundRepeat.fromCss(cleanVal)?.let {
                style.setProp(CssProperty.BACKGROUND_REPEAT, isImp) { style.backgroundRepeat = it }
            }
            "background-attachment" -> CssBackgroundAttachment.fromCss(cleanVal)?.let {
                style.setProp(CssProperty.BACKGROUND_ATTACHMENT, isImp) { style.backgroundAttachment = it }
            }
            "background-clip", "-webkit-background-clip" -> CssBackgroundClip.fromCss(cleanVal)?.let {
                style.setProp(CssProperty.BACKGROUND_CLIP, isImp) { style.backgroundClip = it }
            }
            "background-origin" -> CssBackgroundOrigin.fromCss(cleanVal)?.let {
                style.setProp(CssProperty.BACKGROUND_ORIGIN, isImp) { style.backgroundOrigin = it }
            }
            "color" -> resolveColor(cleanVal, isDarkTheme)?.let {
                style.setProp(CssProperty.COLOR, isImp) { style.color = it }
            }
            "accent-color" -> resolveColor(cleanVal, isDarkTheme)?.let {
                style.setProp(CssProperty.ACCENT_COLOR, isImp) { style.accentColor = it }
            }
            "opacity" -> (cleanVal.toFloatOrNull()
                ?: if (CssMathEvaluator.isMathFunction(cleanVal)) CssMathEvaluator.evaluateScalar(cleanVal) else null)?.let {
                style.setProp(CssProperty.OPACITY, isImp) { style.opacity = it }
            }
            "display" -> CssDisplay.fromCss(cleanVal)?.let {
                style.setProp(CssProperty.DISPLAY, isImp) { style.display = it }
            }
            "visibility" -> CssVisibility.fromCss(cleanVal)?.let {
                style.setProp(CssProperty.VISIBILITY, isImp) { style.visibility = it }
            }
            "position" -> CssPosition.fromCss(cleanVal)?.let {
                style.setProp(CssProperty.POSITION, isImp) { style.position = it }
            }
            "inset" -> CssEdgeLengths.parse(cleanVal)?.let {
                style.setProp(CssProperty.TOP, isImp) { style.top = it.top }
                style.setProp(CssProperty.RIGHT, isImp) { style.right = it.right }
                style.setProp(CssProperty.BOTTOM, isImp) { style.bottom = it.bottom }
                style.setProp(CssProperty.LEFT, isImp) { style.left = it.left }
            }
            "top" -> CssLength.parse(cleanVal)?.let { style.setProp(CssProperty.TOP, isImp) { style.top = it } }
            "right" -> CssLength.parse(cleanVal)?.let { style.setProp(CssProperty.RIGHT, isImp) { style.right = it } }
            "bottom" -> CssLength.parse(cleanVal)?.let { style.setProp(CssProperty.BOTTOM, isImp) { style.bottom = it } }
            "left" -> CssLength.parse(cleanVal)?.let { style.setProp(CssProperty.LEFT, isImp) { style.left = it } }
            "width" -> CssLength.parse(cleanVal)?.let { style.setProp(CssProperty.WIDTH, isImp) { style.width = it } }
            "height" -> CssLength.parse(cleanVal)?.let { style.setProp(CssProperty.HEIGHT, isImp) { style.height = it } }
            "min-width" -> CssLength.parse(cleanVal)?.let { style.setProp(CssProperty.MIN_WIDTH, isImp) { style.minWidth = it } }
            "min-height" -> CssLength.parse(cleanVal)?.let { style.setProp(CssProperty.MIN_HEIGHT, isImp) { style.minHeight = it } }
            "max-width" -> CssLength.parse(cleanVal)?.let { style.setProp(CssProperty.MAX_WIDTH, isImp) { style.maxWidth = it } }
            "max-height" -> CssLength.parse(cleanVal)?.let { style.setProp(CssProperty.MAX_HEIGHT, isImp) { style.maxHeight = it } }
            "margin" -> CssEdgeLengths.parse(cleanVal)?.let {
                style.setProp(CssProperty.MARGIN, isImp) { style.margin = it }
                style.setProp(CssProperty.MARGIN_TOP, isImp) { style.marginTop = it.top }
                style.setProp(CssProperty.MARGIN_RIGHT, isImp) { style.marginRight = it.right }
                style.setProp(CssProperty.MARGIN_BOTTOM, isImp) { style.marginBottom = it.bottom }
                style.setProp(CssProperty.MARGIN_LEFT, isImp) { style.marginLeft = it.left }
            }
            "margin-top", "margin-block-start" -> CssLength.parse(cleanVal)?.let {
                style.setProp(CssProperty.MARGIN_TOP, isImp) { style.marginTop = it }
            }
            "margin-right", "margin-inline-end" -> CssLength.parse(cleanVal)?.let {
                style.setProp(CssProperty.MARGIN_RIGHT, isImp) { style.marginRight = it }
            }
            "margin-bottom", "margin-block-end" -> CssLength.parse(cleanVal)?.let {
                style.setProp(CssProperty.MARGIN_BOTTOM, isImp) { style.marginBottom = it }
            }
            "margin-left", "margin-inline-start" -> CssLength.parse(cleanVal)?.let {
                style.setProp(CssProperty.MARGIN_LEFT, isImp) { style.marginLeft = it }
            }
            "margin-inline" -> CssLength.parse(cleanVal)?.let {
                style.setProp(CssProperty.MARGIN_LEFT, isImp) { style.marginLeft = it }
                style.setProp(CssProperty.MARGIN_RIGHT, isImp) { style.marginRight = it }
            }
            "margin-block" -> CssLength.parse(cleanVal)?.let {
                style.setProp(CssProperty.MARGIN_TOP, isImp) { style.marginTop = it }
                style.setProp(CssProperty.MARGIN_BOTTOM, isImp) { style.marginBottom = it }
            }
            "padding" -> CssEdgeLengths.parse(cleanVal)?.let {
                style.setProp(CssProperty.PADDING, isImp) { style.padding = it }
                style.setProp(CssProperty.PADDING_TOP, isImp) { style.paddingTop = it.top }
                style.setProp(CssProperty.PADDING_RIGHT, isImp) { style.paddingRight = it.right }
                style.setProp(CssProperty.PADDING_BOTTOM, isImp) { style.paddingBottom = it.bottom }
                style.setProp(CssProperty.PADDING_LEFT, isImp) { style.paddingLeft = it.left }
            }
            "padding-top", "padding-block-start" -> CssLength.parse(cleanVal)?.let {
                style.setProp(CssProperty.PADDING_TOP, isImp) { style.paddingTop = it }
            }
            "padding-right", "padding-inline-end" -> CssLength.parse(cleanVal)?.let {
                style.setProp(CssProperty.PADDING_RIGHT, isImp) { style.paddingRight = it }
            }
            "padding-bottom", "padding-block-end" -> CssLength.parse(cleanVal)?.let {
                style.setProp(CssProperty.PADDING_BOTTOM, isImp) { style.paddingBottom = it }
            }
            "padding-left", "padding-inline-start" -> CssLength.parse(cleanVal)?.let {
                style.setProp(CssProperty.PADDING_LEFT, isImp) { style.paddingLeft = it }
            }
            "padding-inline" -> CssLength.parse(cleanVal)?.let {
                style.setProp(CssProperty.PADDING_LEFT, isImp) { style.paddingLeft = it }
                style.setProp(CssProperty.PADDING_RIGHT, isImp) { style.paddingRight = it }
            }
            "padding-block" -> CssLength.parse(cleanVal)?.let {
                style.setProp(CssProperty.PADDING_TOP, isImp) { style.paddingTop = it }
                style.setProp(CssProperty.PADDING_BOTTOM, isImp) { style.paddingBottom = it }
            }
            "box-sizing" -> CssBoxSizing.fromCss(cleanVal)?.let {
                style.setProp(CssProperty.BOX_SIZING, isImp) { style.boxSizing = it }
            }
            "float" -> CssFloat.fromCss(cleanVal)?.let {
                style.setProp(CssProperty.FLOAT, isImp) { style.floatSide = it }
            }
            "clear" -> CssClear.fromCss(cleanVal)?.let {
                style.setProp(CssProperty.CLEAR, isImp) { style.clearSide = it }
            }
            "border-width" -> CssEdgeLengths.parse(cleanVal)?.let {
                style.setProp(CssProperty.BORDER_WIDTH, isImp) { style.borderWidth = it }
                style.setProp(CssProperty.BORDER_TOP_WIDTH, isImp) { style.borderTopWidth = it.top }
                style.setProp(CssProperty.BORDER_RIGHT_WIDTH, isImp) { style.borderRightWidth = it.right }
                style.setProp(CssProperty.BORDER_BOTTOM_WIDTH, isImp) { style.borderBottomWidth = it.bottom }
                style.setProp(CssProperty.BORDER_LEFT_WIDTH, isImp) { style.borderLeftWidth = it.left }
            }
            "border-top-width" -> CssLength.parse(cleanVal)?.let { w ->
                val cur = style.borderWidth ?: CssEdgeLengths.ZERO
                style.setProp(CssProperty.BORDER_WIDTH, isImp) { style.borderWidth = cur.copy(top = w) }
                style.setProp(CssProperty.BORDER_TOP_WIDTH, isImp) { style.borderTopWidth = w }
            }
            "border-right-width" -> CssLength.parse(cleanVal)?.let { w ->
                val cur = style.borderWidth ?: CssEdgeLengths.ZERO
                style.setProp(CssProperty.BORDER_WIDTH, isImp) { style.borderWidth = cur.copy(right = w) }
                style.setProp(CssProperty.BORDER_RIGHT_WIDTH, isImp) { style.borderRightWidth = w }
            }
            "border-bottom-width" -> CssLength.parse(cleanVal)?.let { w ->
                val cur = style.borderWidth ?: CssEdgeLengths.ZERO
                style.setProp(CssProperty.BORDER_WIDTH, isImp) { style.borderWidth = cur.copy(bottom = w) }
                style.setProp(CssProperty.BORDER_BOTTOM_WIDTH, isImp) { style.borderBottomWidth = w }
            }
            "border-left-width" -> CssLength.parse(cleanVal)?.let { w ->
                val cur = style.borderWidth ?: CssEdgeLengths.ZERO
                style.setProp(CssProperty.BORDER_WIDTH, isImp) { style.borderWidth = cur.copy(left = w) }
                style.setProp(CssProperty.BORDER_LEFT_WIDTH, isImp) { style.borderLeftWidth = w }
            }
            "border-style" -> CssBorderStyle.fromCss(cleanVal)?.let {
                style.setProp(CssProperty.BORDER_STYLE, isImp) { style.borderStyle = it }
            }
            "border-top-style" -> CssBorderStyle.fromCss(cleanVal)?.let {
                style.setProp(CssProperty.BORDER_TOP_STYLE, isImp) { style.borderTopStyle = it }
            }
            "border-right-style" -> CssBorderStyle.fromCss(cleanVal)?.let {
                style.setProp(CssProperty.BORDER_RIGHT_STYLE, isImp) { style.borderRightStyle = it }
            }
            "border-bottom-style" -> CssBorderStyle.fromCss(cleanVal)?.let {
                style.setProp(CssProperty.BORDER_BOTTOM_STYLE, isImp) { style.borderBottomStyle = it }
            }
            "border-left-style" -> CssBorderStyle.fromCss(cleanVal)?.let {
                style.setProp(CssProperty.BORDER_LEFT_STYLE, isImp) { style.borderLeftStyle = it }
            }
            "border-color" -> resolveColor(cleanVal, isDarkTheme)?.let {
                style.setProp(CssProperty.BORDER_COLOR, isImp) { style.borderColor = it }
            }
            "border-top-color" -> resolveColor(cleanVal, isDarkTheme)?.let {
                style.setProp(CssProperty.BORDER_TOP_COLOR, isImp) { style.borderTopColor = it }
            }
            "border-right-color" -> resolveColor(cleanVal, isDarkTheme)?.let {
                style.setProp(CssProperty.BORDER_RIGHT_COLOR, isImp) { style.borderRightColor = it }
            }
            "border-bottom-color" -> resolveColor(cleanVal, isDarkTheme)?.let {
                style.setProp(CssProperty.BORDER_BOTTOM_COLOR, isImp) { style.borderBottomColor = it }
            }
            "border-left-color" -> resolveColor(cleanVal, isDarkTheme)?.let {
                style.setProp(CssProperty.BORDER_LEFT_COLOR, isImp) { style.borderLeftColor = it }
            }
            "border-collapse" -> CssBorderCollapse.fromCss(cleanVal)?.let {
                style.setProp(CssProperty.BORDER_COLLAPSE, isImp) { style.borderCollapse = it }
            }
            "border-spacing" -> CssLength.parse(cleanVal)?.let {
                style.setProp(CssProperty.BORDER_SPACING, isImp) { style.borderSpacing = it }
            }
            "border" -> parseBorderShorthand(style, cleanVal, isImp, isDarkTheme, side = null)
            "border-top" -> parseBorderShorthand(style, cleanVal, isImp, isDarkTheme, side = "top")
            "border-right" -> parseBorderShorthand(style, cleanVal, isImp, isDarkTheme, side = "right")
            "border-bottom" -> parseBorderShorthand(style, cleanVal, isImp, isDarkTheme, side = "bottom")
            "border-left" -> parseBorderShorthand(style, cleanVal, isImp, isDarkTheme, side = "left")
            "border-radius" -> CssCornerRadii.parse(cleanVal)?.let {
                style.setProp(CssProperty.BORDER_RADIUS, isImp) { style.borderRadius = it }
            }
            "border-top-left-radius" -> CssLength.parse(cleanVal)?.let { r ->
                val cur = style.borderRadius ?: CssCornerRadii.ZERO
                style.setProp(CssProperty.BORDER_RADIUS, isImp) { style.borderRadius = cur.copy(topLeft = r) }
            }
            "border-top-right-radius" -> CssLength.parse(cleanVal)?.let { r ->
                val cur = style.borderRadius ?: CssCornerRadii.ZERO
                style.setProp(CssProperty.BORDER_RADIUS, isImp) { style.borderRadius = cur.copy(topRight = r) }
            }
            "border-bottom-right-radius" -> CssLength.parse(cleanVal)?.let { r ->
                val cur = style.borderRadius ?: CssCornerRadii.ZERO
                style.setProp(CssProperty.BORDER_RADIUS, isImp) { style.borderRadius = cur.copy(bottomRight = r) }
            }
            "border-bottom-left-radius" -> CssLength.parse(cleanVal)?.let { r ->
                val cur = style.borderRadius ?: CssCornerRadii.ZERO
                style.setProp(CssProperty.BORDER_RADIUS, isImp) { style.borderRadius = cur.copy(bottomLeft = r) }
            }
            "outline" -> parseOutlineShorthand(style, cleanVal, isImp, isDarkTheme)
            "outline-width" -> CssLength.parse(cleanVal)?.let {
                style.setProp(CssProperty.OUTLINE_WIDTH, isImp) {
                    style.outlineWidth = it
                    style.focusRingWidth = it
                }
            }
            "outline-style" -> CssBorderStyle.fromCss(cleanVal)?.let {
                style.setProp(CssProperty.OUTLINE_STYLE, isImp) { style.outlineStyle = it }
            }
            "outline-color" -> resolveColor(cleanVal, isDarkTheme)?.let {
                style.setProp(CssProperty.OUTLINE_COLOR, isImp) {
                    style.outlineColor = it
                    style.focusRingColor = it
                }
            }
            "outline-offset" -> CssLength.parse(cleanVal)?.let {
                style.setProp(CssProperty.OUTLINE_OFFSET, isImp) { style.outlineOffset = it }
            }
            "focus-ring-width" -> CssLength.parse(cleanVal)?.let {
                style.setProp(CssProperty.OUTLINE_WIDTH, isImp) { style.focusRingWidth = it }
            }
            "focus-ring-color" -> resolveColor(cleanVal, isDarkTheme)?.let {
                style.setProp(CssProperty.OUTLINE_COLOR, isImp) { style.focusRingColor = it }
            }
            "box-shadow", "-webkit-box-shadow" -> CssShadowList.parse(cleanVal)?.let {
                style.setProp(CssProperty.BOX_SHADOW, isImp) { style.boxShadow = it }
            }
            "text-shadow" -> CssShadowList.parse(cleanVal)?.let {
                style.setProp(CssProperty.TEXT_SHADOW, isImp) { style.textShadow = it }
            }
            "font-family" -> CssFontFamily.parse(cleanVal)?.let {
                style.setProp(CssProperty.FONT_FAMILY, isImp) { style.fontFamily = it }
            }
            "font-size" -> CssLength.parse(cleanVal)?.let {
                style.setProp(CssProperty.FONT_SIZE, isImp) { style.fontSize = it }
            }
            "font-weight" -> parseFontWeight(style, cleanVal, isImp)
            "font-style" -> CssFontStyle.fromCss(cleanVal)?.let {
                style.setProp(CssProperty.FONT_STYLE, isImp) { style.fontStyle = it }
            }
            "line-height" -> CssLength.parseLineHeight(cleanVal)?.let {
                style.setProp(CssProperty.LINE_HEIGHT, isImp) { style.lineHeight = it }
            }
            "letter-spacing" -> CssLength.parse(cleanVal)?.let {
                style.setProp(CssProperty.LETTER_SPACING, isImp) { style.letterSpacing = it }
            }
            "text-align" -> parseTextAlign(style, cleanVal, isImp)
            "text-decoration" -> CssTextDecoration.fromCss(cleanVal)?.let {
                style.setProp(CssProperty.TEXT_DECORATION, isImp) { style.textDecoration = it }
            }
            "text-transform" -> parseTextTransform(style, cleanVal, isImp)
            "text-overflow" -> parseTextOverflow(style, cleanVal, isImp)
            "white-space" -> CssWhiteSpace.fromCss(cleanVal)?.let {
                style.setProp(CssProperty.WHITE_SPACE, isImp) { style.whiteSpace = it }
            }
            "word-break" -> CssWordBreak.fromCss(cleanVal)?.let {
                style.setProp(CssProperty.WORD_BREAK, isImp) { style.wordBreak = it }
            }
            "vertical-align" -> CssVerticalAlign.fromCss(cleanVal)?.let {
                style.setProp(CssProperty.VERTICAL_ALIGN, isImp) { style.verticalAlign = it }
            }
            "flex-direction" -> parseFlexDirection(style, cleanVal, isImp)
            "flex-wrap" -> parseFlexWrap(style, cleanVal, isImp)
            "justify-content" -> parseJustifyContent(style, cleanVal, isImp)
            "align-items" -> parseAlignItems(style, cleanVal, isImp)
            "align-self" -> parseAlignSelf(style, cleanVal, isImp)
            "align-content" -> CssAlignContent.fromCss(cleanVal)?.let {
                style.setProp(CssProperty.ALIGN_CONTENT, isImp) { style.alignContent = it }
            }
            "flex" -> parseFlexShorthand(style, cleanVal, isImp)
            "flex-grow" -> cleanVal.toFloatOrNull()?.let {
                style.setProp(CssProperty.FLEX_GROW, isImp) { style.flexGrow = it }
            }
            "flex-shrink" -> cleanVal.toFloatOrNull()?.let {
                style.setProp(CssProperty.FLEX_SHRINK, isImp) { style.flexShrink = it }
            }
            "flex-basis" -> CssLength.parse(cleanVal)?.let {
                style.setProp(CssProperty.FLEX_BASIS, isImp) { style.flexBasis = it }
            }
            "order" -> cleanVal.toIntOrNull()?.let {
                style.setProp(CssProperty.ORDER, isImp) { style.order = it }
            }
            "gap", "grid-gap" -> {
                val parts = splitTokensPreservingFunctions(cleanVal)
                val first = CssLength.parse(parts.getOrNull(0))
                val second = CssLength.parse(parts.getOrNull(1)) ?: first
                if (first != null) {
                    style.setProp(CssProperty.GAP, isImp) { style.gap = first }
                    style.setProp(CssProperty.ROW_GAP, isImp) { style.rowGap = first }
                }
                if (second != null) {
                    style.setProp(CssProperty.COLUMN_GAP, isImp) { style.columnGap = second }
                }
            }
            "row-gap", "grid-row-gap" -> CssLength.parse(cleanVal)?.let {
                style.setProp(CssProperty.ROW_GAP, isImp) { style.rowGap = it }
            }
            "column-gap", "grid-column-gap" -> CssLength.parse(cleanVal)?.let {
                style.setProp(CssProperty.COLUMN_GAP, isImp) { style.columnGap = it }
            }
            "text-indent" -> CssLength.parse(cleanVal)?.let {
                style.setProp(CssProperty.TEXT_INDENT, isImp) { style.textIndent = it }
            }
            "list-style-type" -> CssListStyleType.fromCss(cleanVal)?.let {
                style.setProp(CssProperty.LIST_STYLE_TYPE, isImp) { style.listStyleType = it }
            }
            "list-style" -> {
                val tokens = splitTokensPreservingFunctions(cleanVal)
                val firstType = tokens.firstNotNullOfOrNull { CssListStyleType.fromCss(it) }
                if (firstType != null) {
                    style.setProp(CssProperty.LIST_STYLE_TYPE, isImp) { style.listStyleType = firstType }
                }
            }
            "content" -> CssContentValue.parse(cleanVal)?.let {
                style.setProp(CssProperty.CONTENT, isImp) { style.content = it }
            }
            "grid-template-columns" -> CssGridTrackList.parse(cleanVal)?.let {
                style.setProp(CssProperty.GRID_TEMPLATE_COLUMNS, isImp) { style.gridTemplateColumns = it }
            }
            "grid-template-rows" -> CssGridTrackList.parse(cleanVal)?.let {
                style.setProp(CssProperty.GRID_TEMPLATE_ROWS, isImp) { style.gridTemplateRows = it }
            }
            "grid-template-areas" -> CssGridTemplateAreas.parse(cleanVal)?.let {
                style.setProp(CssProperty.GRID_TEMPLATE_AREAS, isImp) { style.gridTemplateAreas = it }
            }
            "grid-area" -> CssGridArea.parse(cleanVal)?.let {
                style.setProp(CssProperty.GRID_AREA, isImp) { style.gridArea = it }
            }
            "grid-column" -> CssGridPlacement.parse(cleanVal)?.let {
                style.setProp(CssProperty.GRID_COLUMN, isImp) { style.gridColumn = it }
            }
            "grid-column-start" -> CssGridLine.parse(cleanVal)?.let {
                style.setProp(CssProperty.GRID_COLUMN_START, isImp) { style.gridColumnStart = it }
            }
            "grid-column-end" -> CssGridLine.parse(cleanVal)?.let {
                style.setProp(CssProperty.GRID_COLUMN_END, isImp) { style.gridColumnEnd = it }
            }
            "grid-row" -> CssGridPlacement.parse(cleanVal)?.let {
                style.setProp(CssProperty.GRID_ROW, isImp) { style.gridRow = it }
            }
            "grid-row-start" -> CssGridLine.parse(cleanVal)?.let {
                style.setProp(CssProperty.GRID_ROW_START, isImp) { style.gridRowStart = it }
            }
            "grid-row-end" -> CssGridLine.parse(cleanVal)?.let {
                style.setProp(CssProperty.GRID_ROW_END, isImp) { style.gridRowEnd = it }
            }
            "grid-auto-flow" -> CssGridAutoFlow.fromCss(cleanVal)?.let {
                style.setProp(CssProperty.GRID_AUTO_FLOW, isImp) { style.gridAutoFlow = it }
            }
            "grid-auto-rows" -> CssGridTrackList.parse(cleanVal)?.let {
                style.setProp(CssProperty.GRID_AUTO_ROWS, isImp) { style.gridAutoRows = it }
            }
            "grid-auto-columns" -> CssGridTrackList.parse(cleanVal)?.let {
                style.setProp(CssProperty.GRID_AUTO_COLUMNS, isImp) { style.gridAutoColumns = it }
            }
            "justify-items" -> CssJustifyItems.fromCss(cleanVal)?.let {
                style.setProp(CssProperty.JUSTIFY_ITEMS, isImp) { style.justifyItems = it }
            }
            "justify-self" -> CssJustifySelf.fromCss(cleanVal)?.let {
                style.setProp(CssProperty.JUSTIFY_SELF, isImp) { style.justifySelf = it }
            }
            "place-items" -> {
                val parts = splitTokensPreservingFunctions(cleanVal)
                if (parts.isNotEmpty()) {
                    parseAlignItems(style, parts[0], isImp)
                    CssJustifyItems.fromCss(parts.getOrElse(1) { parts[0] })?.let {
                        style.setProp(CssProperty.JUSTIFY_ITEMS, isImp) { style.justifyItems = it }
                    }
                }
            }
            "place-self" -> {
                val parts = splitTokensPreservingFunctions(cleanVal)
                if (parts.isNotEmpty()) {
                    parseAlignSelf(style, parts[0], isImp)
                    CssJustifySelf.fromCss(parts.getOrElse(1) { parts[0] })?.let {
                        style.setProp(CssProperty.JUSTIFY_SELF, isImp) { style.justifySelf = it }
                    }
                }
            }
            "place-content" -> {
                val parts = splitTokensPreservingFunctions(cleanVal)
                if (parts.isNotEmpty()) {
                    CssAlignContent.fromCss(parts[0])?.let {
                        style.setProp(CssProperty.ALIGN_CONTENT, isImp) { style.alignContent = it }
                    }
                    parseJustifyContent(style, parts.getOrElse(1) { parts[0] }, isImp)
                }
            }
            "transition-property" -> {
                val parsed = CssTransitionSpec.splitTopLevelCommas(cleanVal)
                    .mapNotNull { CssTransitionProperty.parse(it) }
                if (parsed.isNotEmpty()) {
                    style.setProp(CssProperty.TRANSITION_PROPERTY, isImp) { style.transitionProperties = parsed }
                }
            }
            "transition-duration" -> {
                val parsed = CssTransitionSpec.splitTopLevelCommas(cleanVal)
                    .mapNotNull { CssLength.parseTime(it) }
                if (parsed.isNotEmpty()) {
                    style.setProp(CssProperty.TRANSITION_DURATION, isImp) { style.transitionDurations = parsed }
                }
            }
            "transition-timing-function" -> {
                val parsed = CssTransitionSpec.splitTopLevelCommas(cleanVal)
                    .map { CssTimingFunction.parse(it) }
                if (parsed.isNotEmpty()) {
                    style.setProp(CssProperty.TRANSITION_TIMING_FUNCTION, isImp) { style.transitionTimingFunctions = parsed }
                }
            }
            "transition-delay" -> {
                val parsed = CssTransitionSpec.splitTopLevelCommas(cleanVal)
                    .mapNotNull { CssLength.parseTime(it) }
                if (parsed.isNotEmpty()) {
                    style.setProp(CssProperty.TRANSITION_DELAY, isImp) { style.transitionDelays = parsed }
                }
            }
            "overflow" -> OverflowBehavior.fromCss(cleanVal)?.let {
                style.setProp(CssProperty.OVERFLOW, isImp) { style.overflow = it }
                style.setProp(CssProperty.OVERFLOW_X, isImp) { style.overflowX = it }
                style.setProp(CssProperty.OVERFLOW_Y, isImp) { style.overflowY = it }
            }
            "overflow-x" -> OverflowBehavior.fromCss(cleanVal)?.let {
                style.setProp(CssProperty.OVERFLOW_X, isImp) { style.overflowX = it }
            }
            "overflow-y" -> OverflowBehavior.fromCss(cleanVal)?.let {
                style.setProp(CssProperty.OVERFLOW_Y, isImp) { style.overflowY = it }
            }
            "cursor" -> (CssCustomCursor.parse(cleanVal) ?: CssCursor.fromCss(cleanVal))?.let {
                style.setProp(CssProperty.CURSOR, isImp) { style.cursor = it }
            }
            "pointer-events" -> CssPointerEvents.fromCss(cleanVal)?.let {
                style.setProp(CssProperty.POINTER_EVENTS, isImp) { style.pointerEvents = it }
            }
            "user-select", "-webkit-user-select" -> CssUserSelect.fromCss(cleanVal)?.let {
                style.setProp(CssProperty.USER_SELECT, isImp) { style.userSelect = it }
            }
            "object-fit" -> parseObjectFit(style, cleanVal, isImp)
            "aspect-ratio" -> CssAspectRatio.parse(cleanVal)?.let {
                style.setProp(CssProperty.ASPECT_RATIO, isImp) { style.aspectRatio = it }
            }
            "z-index" -> cleanVal.toIntOrNull()?.let {
                style.setProp(CssProperty.Z_INDEX, isImp) { style.zIndex = it }
            }
            "transform" -> CssTransform.parse(cleanVal)?.let {
                style.setProp(CssProperty.TRANSFORM, isImp) { style.transform = it }
            }
            "transform-origin" -> CssBackgroundPosition.parse(cleanVal)?.let {
                style.setProp(CssProperty.TRANSFORM_ORIGIN, isImp) { style.transformOrigin = it }
            }
            "transition" -> {
                val specs = CssTransitionSpec.parseList(cleanVal)
                if (specs.isNotEmpty()) {
                    style.setProp(CssProperty.TRANSITION, isImp) { style.transitions = specs }
                } else if (cleanVal.equals("none", ignoreCase = true)) {
                    style.setProp(CssProperty.TRANSITION_PROPERTY, isImp) {
                        style.transitionProperties = listOf(CssTransitionProperty.None)
                    }
                }
            }
            "animation" -> {
                val specs = CssAnimationSpec.parseList(cleanVal)
                if (specs.isNotEmpty() || cleanVal.equals("none", ignoreCase = true)) {
                    style.setProp(CssProperty.ANIMATION, isImp) { style.animations = specs }
                }
            }
            "animation-name" -> {
                val names = CssAnimationSpec.splitCommaTokens(cleanVal)
                if (names.isNotEmpty()) {
                    style.setProp(CssProperty.ANIMATION_NAME, isImp) { style.animationNames = names }
                }
            }
            "animation-duration" -> {
                val durations = CssAnimationSpec.splitCommaTokens(cleanVal)
                    .mapNotNull { CssLength.parseTime(it) }
                if (durations.isNotEmpty()) {
                    style.setProp(CssProperty.ANIMATION_DURATION, isImp) { style.animationDurations = durations }
                }
            }
            "animation-timing-function" -> {
                val timings = CssAnimationSpec.splitCommaTokens(cleanVal)
                    .map { CssTimingFunction.parse(it) }
                if (timings.isNotEmpty()) {
                    style.setProp(CssProperty.ANIMATION_TIMING_FUNCTION, isImp) { style.animationTimingFunctions = timings }
                }
            }
            "animation-delay" -> {
                val delays = CssAnimationSpec.splitCommaTokens(cleanVal)
                    .mapNotNull { CssLength.parseTime(it) }
                if (delays.isNotEmpty()) {
                    style.setProp(CssProperty.ANIMATION_DELAY, isImp) { style.animationDelays = delays }
                }
            }
            "animation-iteration-count" -> {
                val counts = CssAnimationSpec.splitCommaTokens(cleanVal)
                    .mapNotNull { CssIterationCount.parse(it) }
                if (counts.isNotEmpty()) {
                    style.setProp(CssProperty.ANIMATION_ITERATION_COUNT, isImp) { style.animationIterationCounts = counts }
                }
            }
            "animation-direction" -> {
                val dirs = CssAnimationSpec.splitCommaTokens(cleanVal)
                    .mapNotNull { CssAnimationDirection.fromCss(it) }
                if (dirs.isNotEmpty()) {
                    style.setProp(CssProperty.ANIMATION_DIRECTION, isImp) { style.animationDirections = dirs }
                }
            }
            "animation-fill-mode" -> {
                val fills = CssAnimationSpec.splitCommaTokens(cleanVal)
                    .mapNotNull { CssAnimationFillMode.fromCss(it) }
                if (fills.isNotEmpty()) {
                    style.setProp(CssProperty.ANIMATION_FILL_MODE, isImp) { style.animationFillModes = fills }
                }
            }
            "animation-play-state" -> {
                val states = CssAnimationSpec.splitCommaTokens(cleanVal)
                    .mapNotNull { CssAnimationPlayState.fromCss(it) }
                if (states.isNotEmpty()) {
                    style.setProp(CssProperty.ANIMATION_PLAY_STATE, isImp) { style.animationPlayStates = states }
                }
            }
            "filter" -> CssFilter.parse(cleanVal)?.let {
                style.setProp(CssProperty.FILTER, isImp) { style.filter = it }
            }
            "backdrop-filter", "-webkit-backdrop-filter" -> CssFilter.parse(cleanVal)?.let {
                style.setProp(CssProperty.BACKDROP_FILTER, isImp) { style.backdropFilter = it }
            }
        }
    }

    private fun resolveColor(rawValue: String, isDarkTheme: Boolean): RgbaColor? =
        CssStyleSheet.resolveCssColorValue(rawValue, isDarkTheme) ?: RgbaColor.fromCss(rawValue)

    private fun parseBorderShorthand(
        style: ComponentStyle,
        raw: String,
        important: Boolean,
        isDarkTheme: Boolean,
        side: String?
    ) {
        val trimmed = raw.trim()
        if (trimmed.equals("none", ignoreCase = true) || trimmed == "0") {
            when (side) {
                "top" -> {
                    val cur = style.borderWidth ?: CssEdgeLengths.ZERO
                    style.setProp(CssProperty.BORDER_WIDTH, important) { style.borderWidth = cur.copy(top = CssLength.ZERO) }
                    style.setProp(CssProperty.BORDER_TOP_WIDTH, important) { style.borderTopWidth = CssLength.ZERO }
                }
                "right" -> {
                    val cur = style.borderWidth ?: CssEdgeLengths.ZERO
                    style.setProp(CssProperty.BORDER_WIDTH, important) { style.borderWidth = cur.copy(right = CssLength.ZERO) }
                    style.setProp(CssProperty.BORDER_RIGHT_WIDTH, important) { style.borderRightWidth = CssLength.ZERO }
                }
                "bottom" -> {
                    val cur = style.borderWidth ?: CssEdgeLengths.ZERO
                    style.setProp(CssProperty.BORDER_WIDTH, important) { style.borderWidth = cur.copy(bottom = CssLength.ZERO) }
                    style.setProp(CssProperty.BORDER_BOTTOM_WIDTH, important) { style.borderBottomWidth = CssLength.ZERO }
                }
                "left" -> {
                    val cur = style.borderWidth ?: CssEdgeLengths.ZERO
                    style.setProp(CssProperty.BORDER_WIDTH, important) { style.borderWidth = cur.copy(left = CssLength.ZERO) }
                    style.setProp(CssProperty.BORDER_LEFT_WIDTH, important) { style.borderLeftWidth = CssLength.ZERO }
                }
                else -> {
                    style.setProp(CssProperty.BORDER_STYLE, important) { style.borderStyle = CssBorderStyle.NONE }
                    style.setProp(CssProperty.BORDER_WIDTH, important) { style.borderWidth = CssEdgeLengths.ZERO }
                    style.setProp(CssProperty.BORDER_TOP_WIDTH, important) { style.borderTopWidth = CssLength.ZERO }
                    style.setProp(CssProperty.BORDER_RIGHT_WIDTH, important) { style.borderRightWidth = CssLength.ZERO }
                    style.setProp(CssProperty.BORDER_BOTTOM_WIDTH, important) { style.borderBottomWidth = CssLength.ZERO }
                    style.setProp(CssProperty.BORDER_LEFT_WIDTH, important) { style.borderLeftWidth = CssLength.ZERO }
                }
            }
            return
        }

        val tokens = splitTokensPreservingFunctions(trimmed)
        var parsedWidth: CssLength? = null
        var parsedStyle: CssBorderStyle? = null
        var parsedColor: RgbaColor? = null

        for (tok in tokens) {
            val st = CssBorderStyle.fromCss(tok)
            if (st != null) {
                parsedStyle = st
                continue
            }
            val len = CssLength.parse(tok)
            if (len != null && (tok.any { it.isDigit() })) {
                parsedWidth = len
                continue
            }
            val col = resolveColor(tok, isDarkTheme)
            if (col != null) {
                parsedColor = col
            }
        }

        when (side) {
            "top" -> {
                if (parsedWidth != null) {
                    val cur = style.borderWidth ?: CssEdgeLengths.ZERO
                    style.setProp(CssProperty.BORDER_WIDTH, important) { style.borderWidth = cur.copy(top = parsedWidth) }
                    style.setProp(CssProperty.BORDER_TOP_WIDTH, important) { style.borderTopWidth = parsedWidth }
                }
                if (parsedStyle != null) {
                    style.setProp(CssProperty.BORDER_TOP_STYLE, important) { style.borderTopStyle = parsedStyle }
                    if (style.borderStyle == null) style.setProp(CssProperty.BORDER_STYLE, important) { style.borderStyle = parsedStyle }
                }
                if (parsedColor != null) style.setProp(CssProperty.BORDER_TOP_COLOR, important) { style.borderTopColor = parsedColor }
            }
            "right" -> {
                if (parsedWidth != null) {
                    val cur = style.borderWidth ?: CssEdgeLengths.ZERO
                    style.setProp(CssProperty.BORDER_WIDTH, important) { style.borderWidth = cur.copy(right = parsedWidth) }
                    style.setProp(CssProperty.BORDER_RIGHT_WIDTH, important) { style.borderRightWidth = parsedWidth }
                }
                if (parsedStyle != null) {
                    style.setProp(CssProperty.BORDER_RIGHT_STYLE, important) { style.borderRightStyle = parsedStyle }
                    if (style.borderStyle == null) style.setProp(CssProperty.BORDER_STYLE, important) { style.borderStyle = parsedStyle }
                }
                if (parsedColor != null) style.setProp(CssProperty.BORDER_RIGHT_COLOR, important) { style.borderRightColor = parsedColor }
            }
            "bottom" -> {
                if (parsedWidth != null) {
                    val cur = style.borderWidth ?: CssEdgeLengths.ZERO
                    style.setProp(CssProperty.BORDER_WIDTH, important) { style.borderWidth = cur.copy(bottom = parsedWidth) }
                    style.setProp(CssProperty.BORDER_BOTTOM_WIDTH, important) { style.borderBottomWidth = parsedWidth }
                }
                if (parsedStyle != null) {
                    style.setProp(CssProperty.BORDER_BOTTOM_STYLE, important) { style.borderBottomStyle = parsedStyle }
                    if (style.borderStyle == null) style.setProp(CssProperty.BORDER_STYLE, important) { style.borderStyle = parsedStyle }
                }
                if (parsedColor != null) style.setProp(CssProperty.BORDER_BOTTOM_COLOR, important) { style.borderBottomColor = parsedColor }
            }
            "left" -> {
                if (parsedWidth != null) {
                    val cur = style.borderWidth ?: CssEdgeLengths.ZERO
                    style.setProp(CssProperty.BORDER_WIDTH, important) { style.borderWidth = cur.copy(left = parsedWidth) }
                    style.setProp(CssProperty.BORDER_LEFT_WIDTH, important) { style.borderLeftWidth = parsedWidth }
                }
                if (parsedStyle != null) {
                    style.setProp(CssProperty.BORDER_LEFT_STYLE, important) { style.borderLeftStyle = parsedStyle }
                    if (style.borderStyle == null) style.setProp(CssProperty.BORDER_STYLE, important) { style.borderStyle = parsedStyle }
                }
                if (parsedColor != null) style.setProp(CssProperty.BORDER_LEFT_COLOR, important) { style.borderLeftColor = parsedColor }
            }
            else -> {
                if (parsedWidth != null) {
                    val allW = CssEdgeLengths.all(parsedWidth)
                    style.setProp(CssProperty.BORDER_WIDTH, important) { style.borderWidth = allW }
                    style.setProp(CssProperty.BORDER_TOP_WIDTH, important) { style.borderTopWidth = parsedWidth }
                    style.setProp(CssProperty.BORDER_RIGHT_WIDTH, important) { style.borderRightWidth = parsedWidth }
                    style.setProp(CssProperty.BORDER_BOTTOM_WIDTH, important) { style.borderBottomWidth = parsedWidth }
                    style.setProp(CssProperty.BORDER_LEFT_WIDTH, important) { style.borderLeftWidth = parsedWidth }
                }
                if (parsedStyle != null) style.setProp(CssProperty.BORDER_STYLE, important) { style.borderStyle = parsedStyle }
                if (parsedColor != null) style.setProp(CssProperty.BORDER_COLOR, important) { style.borderColor = parsedColor }
            }
        }
    }

    private fun parseOutlineShorthand(
        style: ComponentStyle,
        raw: String,
        important: Boolean,
        isDarkTheme: Boolean
    ) {
        val trimmed = raw.trim()
        if (trimmed.equals("none", ignoreCase = true) || trimmed == "0") {
            style.setProp(CssProperty.OUTLINE_STYLE, important) { style.outlineStyle = CssBorderStyle.NONE }
            style.setProp(CssProperty.OUTLINE_WIDTH, important) {
                style.outlineWidth = CssLength.ZERO
                style.focusRingWidth = CssLength.ZERO
            }
            return
        }
        val tokens = splitTokensPreservingFunctions(trimmed)
        for (tok in tokens) {
            val st = CssBorderStyle.fromCss(tok)
            if (st != null) {
                style.setProp(CssProperty.OUTLINE_STYLE, important) { style.outlineStyle = st }
                continue
            }
            val len = CssLength.parse(tok)
            if (len != null && tok.any { it.isDigit() }) {
                style.setProp(CssProperty.OUTLINE_WIDTH, important) {
                    style.outlineWidth = len
                    style.focusRingWidth = len
                }
                continue
            }
            val col = resolveColor(tok, isDarkTheme)
            if (col != null) {
                style.setProp(CssProperty.OUTLINE_COLOR, important) {
                    style.outlineColor = col
                    style.focusRingColor = col
                }
            }
        }
    }

    private fun parseFontWeight(style: ComponentStyle, raw: String, important: Boolean) {
        when (val lower = raw.trim().lowercase()) {
            "normal" -> style.setProp(CssProperty.FONT_WEIGHT, important) { style.fontWeight = FontWeight.NORMAL }
            "bold" -> style.setProp(CssProperty.FONT_WEIGHT, important) { style.fontWeight = FontWeight.BOLD }
            "lighter" -> style.setProp(CssProperty.FONT_WEIGHT, important) { style.fontWeight = FontWeight.LIGHT }
            "bolder" -> style.setProp(CssProperty.FONT_WEIGHT, important) { style.fontWeight = FontWeight.BOLDER }
            else -> {
                val num = lower.toIntOrNull()
                if (num != null) {
                    val matched = FontWeight.entries.firstOrNull { it.numericWeight == num }
                    if (matched != null) {
                        style.setProp(CssProperty.FONT_WEIGHT, important) { style.fontWeight = matched }
                    } else {
                        style.setProp(CssProperty.FONT_WEIGHT, important) { style.fontWeightNumeric = num }
                    }
                }
            }
        }
    }

    private fun parseTextAlign(style: ComponentStyle, raw: String, important: Boolean) {
        val align = when (raw.trim().lowercase()) {
            "left", "start" -> TextAlignment.START
            "right", "end" -> TextAlignment.END
            "center" -> TextAlignment.CENTER
            "justify" -> TextAlignment.JUSTIFY
            else -> null
        }
        if (align != null) style.setProp(CssProperty.TEXT_ALIGN, important) { style.textAlign = align }
    }

    private fun parseTextTransform(style: ComponentStyle, raw: String, important: Boolean) {
        val tf = when (raw.trim().lowercase()) {
            "lowercase" -> TextTransform.LOWERCASE
            "uppercase" -> TextTransform.UPPERCASE
            "capitalize" -> TextTransform.CAPITALIZE
            else -> null
        }
        if (tf != null) style.setProp(CssProperty.TEXT_TRANSFORM, important) { style.textTransform = tf }
    }

    private fun parseTextOverflow(style: ComponentStyle, raw: String, important: Boolean) {
        val to = when (raw.trim().lowercase()) {
            "ellipsis" -> TextOverflow.ELLIPSIS
            "clip" -> TextOverflow.WRAP
            else -> null
        }
        if (to != null) style.setProp(CssProperty.TEXT_OVERFLOW, important) { style.textOverflow = to }
    }

    private fun parseFlexDirection(style: ComponentStyle, raw: String, important: Boolean) {
        val dir = when (raw.trim().lowercase()) {
            "row" -> FlexDirection.ROW
            "row-reverse" -> FlexDirection.ROW_REVERSE
            "column" -> FlexDirection.COLUMN
            "column-reverse" -> FlexDirection.COLUMN_REVERSE
            else -> null
        }
        if (dir != null) style.setProp(CssProperty.FLEX_DIRECTION, important) { style.flexDirection = dir }
    }

    private fun parseFlexWrap(style: ComponentStyle, raw: String, important: Boolean) {
        val wrap = when (raw.trim().lowercase()) {
            "wrap" -> FlexWrap.WRAP
            "nowrap" -> FlexWrap.NOWRAP
            "wrap-reverse" -> FlexWrap.WRAP_REVERSE
            else -> null
        }
        if (wrap != null) style.setProp(CssProperty.FLEX_WRAP, important) { style.flexWrap = wrap }
    }

    private fun parseJustifyContent(style: ComponentStyle, raw: String, important: Boolean) {
        val jc = when (raw.trim().lowercase()) {
            "flex-start", "start", "left" -> JustifyContent.START
            "flex-end", "end", "right" -> JustifyContent.END
            "center" -> JustifyContent.CENTER
            "space-between", "between" -> JustifyContent.BETWEEN
            "space-around", "around" -> JustifyContent.AROUND
            "space-evenly", "evenly" -> JustifyContent.EVENLY
            else -> null
        }
        if (jc != null) style.setProp(CssProperty.JUSTIFY_CONTENT, important) { style.justifyContent = jc }
    }

    private fun parseAlignItems(style: ComponentStyle, raw: String, important: Boolean) {
        val ai = when (raw.trim().lowercase()) {
            "flex-start", "start", "self-start" -> AlignItems.START
            "flex-end", "end", "self-end" -> AlignItems.END
            "center" -> AlignItems.CENTER
            "baseline" -> AlignItems.BASELINE
            "stretch" -> AlignItems.STRETCH
            else -> null
        }
        if (ai != null) style.setProp(CssProperty.ALIGN_ITEMS, important) { style.alignItems = ai }
    }

    private fun parseAlignSelf(style: ComponentStyle, raw: String, important: Boolean) {
        val asf = when (raw.trim().lowercase()) {
            "auto" -> AlignSelf.AUTO
            "flex-start", "start", "self-start" -> AlignSelf.START
            "flex-end", "end", "self-end" -> AlignSelf.END
            "center" -> AlignSelf.CENTER
            "baseline" -> AlignSelf.BASELINE
            "stretch" -> AlignSelf.STRETCH
            else -> null
        }
        if (asf != null) style.setProp(CssProperty.ALIGN_SELF, important) { style.alignSelf = asf }
    }

    private fun parseFlexShorthand(style: ComponentStyle, raw: String, important: Boolean) {
        val cleaned = raw.trim()
        when (cleaned.lowercase()) {
            "none" -> {
                style.setProp(CssProperty.FLEX_GROW, important) { style.flexGrow = 0f }
                style.setProp(CssProperty.FLEX_SHRINK, important) { style.flexShrink = 0f }
                style.setProp(CssProperty.FLEX_BASIS, important) { style.flexBasis = CssLength.AUTO }
                return
            }
            "auto" -> {
                style.setProp(CssProperty.FLEX_GROW, important) { style.flexGrow = 1f }
                style.setProp(CssProperty.FLEX_SHRINK, important) { style.flexShrink = 1f }
                style.setProp(CssProperty.FLEX_BASIS, important) { style.flexBasis = CssLength.AUTO }
                return
            }
            "initial" -> {
                style.setProp(CssProperty.FLEX_GROW, important) { style.flexGrow = 0f }
                style.setProp(CssProperty.FLEX_SHRINK, important) { style.flexShrink = 1f }
                style.setProp(CssProperty.FLEX_BASIS, important) { style.flexBasis = CssLength.AUTO }
                return
            }
        }
        val tokens = cleaned.split(WHITESPACE_REGEX).filter { it.isNotEmpty() }
        when (tokens.size) {
            1 -> {
                val g = tokens[0].toFloatOrNull()
                if (g != null) {
                    style.setProp(CssProperty.FLEX_GROW, important) { style.flexGrow = g }
                    style.setProp(CssProperty.FLEX_SHRINK, important) { style.flexShrink = 1f }
                    style.setProp(CssProperty.FLEX_BASIS, important) { style.flexBasis = CssLength.percent(0f) }
                } else {
                    CssLength.parse(tokens[0])?.let {
                        style.setProp(CssProperty.FLEX_GROW, important) { style.flexGrow = 1f }
                        style.setProp(CssProperty.FLEX_SHRINK, important) { style.flexShrink = 1f }
                        style.setProp(CssProperty.FLEX_BASIS, important) { style.flexBasis = it }
                    }
                }
            }
            2 -> {
                tokens[0].toFloatOrNull()?.let { style.setProp(CssProperty.FLEX_GROW, important) { style.flexGrow = it } }
                val secondNum = tokens[1].toFloatOrNull()
                if (secondNum != null && !tokens[1].endsWith("px") && !tokens[1].endsWith("%")) {
                    style.setProp(CssProperty.FLEX_SHRINK, important) { style.flexShrink = secondNum }
                    style.setProp(CssProperty.FLEX_BASIS, important) { style.flexBasis = CssLength.percent(0f) }
                } else {
                    style.setProp(CssProperty.FLEX_SHRINK, important) { style.flexShrink = 1f }
                    CssLength.parse(tokens[1])?.let { style.setProp(CssProperty.FLEX_BASIS, important) { style.flexBasis = it } }
                }
            }
            3 -> {
                tokens[0].toFloatOrNull()?.let { style.setProp(CssProperty.FLEX_GROW, important) { style.flexGrow = it } }
                tokens[1].toFloatOrNull()?.let { style.setProp(CssProperty.FLEX_SHRINK, important) { style.flexShrink = it } }
                CssLength.parse(tokens[2])?.let { style.setProp(CssProperty.FLEX_BASIS, important) { style.flexBasis = it } }
            }
        }
    }

    private fun parseObjectFit(style: ComponentStyle, raw: String, important: Boolean) {
        val fit = when (raw.trim().lowercase()) {
            "contain" -> ObjectFit.CONTAIN
            "cover" -> ObjectFit.COVER
            "fill" -> ObjectFit.FILL
            "none" -> ObjectFit.NONE
            "scale-down" -> ObjectFit.SCALE_DOWN
            else -> null
        }
        if (fit != null) style.setProp(CssProperty.OBJECT_FIT, important) { style.objectFit = fit }
    }

    private fun splitTokensPreservingFunctions(input: String): List<String> {
        val result = mutableListOf<String>()
        val sb = StringBuilder()
        var depth = 0
        for (ch in input) {
            when {
                ch == '(' -> {
                    depth++
                    sb.append(ch)
                }
                ch == ')' -> {
                    depth = (depth - 1).coerceAtLeast(0)
                    sb.append(ch)
                }
                ch.isWhitespace() && depth == 0 -> {
                    if (sb.isNotEmpty()) {
                        result.add(sb.toString())
                        sb.clear()
                    }
                }
                else -> sb.append(ch)
            }
        }
        if (sb.isNotEmpty()) result.add(sb.toString())
        return result
    }
}
