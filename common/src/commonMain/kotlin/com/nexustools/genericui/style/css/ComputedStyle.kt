package com.nexustools.genericui.style.css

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
import com.nexustools.genericui.style.transition.CssTimingFunction
import com.nexustools.genericui.style.transition.CssTransitionSpec

/**
 * Strongly-typed resolved CSS style for a component after cascading matching rules and inline styles.
 * Zero raw CSS strings or unit-lost pixel scalars are stored here.
 */
data class ComputedStyle(
    val backgroundColor: RgbaColor? = null,
    val textColor: RgbaColor? = null,
    val borderColor: RgbaColor? = null,
    val borderTopColor: RgbaColor? = null,
    val borderRightColor: RgbaColor? = null,
    val borderBottomColor: RgbaColor? = null,
    val borderLeftColor: RgbaColor? = null,
    val accentColor: RgbaColor? = null,
    val outlineColor: RgbaColor? = null,
    val focusRingColor: RgbaColor? = null,
    val focusRingWidth: CssLength? = null,
    val backgroundImage: CssBackgroundImage? = null,
    val backgroundRepeat: CssBackgroundRepeat? = null,
    val backgroundAttachment: CssBackgroundAttachment? = null,
    val backgroundPosition: CssBackgroundPosition? = null,
    val backgroundSize: CssBackgroundSize? = null,
    val backgroundClip: CssBackgroundClip? = null,
    val backgroundOrigin: CssBackgroundOrigin? = null,
    val borderRadius: CssCornerRadii? = null,
    val borderWidth: CssEdgeLengths? = null,
    val borderTopWidth: CssLength? = null,
    val borderRightWidth: CssLength? = null,
    val borderBottomWidth: CssLength? = null,
    val borderLeftWidth: CssLength? = null,
    val borderStyle: CssBorderStyle? = null,
    val borderTopStyle: CssBorderStyle? = null,
    val borderRightStyle: CssBorderStyle? = null,
    val borderBottomStyle: CssBorderStyle? = null,
    val borderLeftStyle: CssBorderStyle? = null,
    val outlineWidth: CssLength? = null,
    val outlineStyle: CssBorderStyle? = null,
    val outlineOffset: CssLength? = null,
    val padding: CssEdgeLengths? = null,
    val paddingTop: CssLength? = null,
    val paddingRight: CssLength? = null,
    val paddingBottom: CssLength? = null,
    val paddingLeft: CssLength? = null,
    val margin: CssEdgeLengths? = null,
    val marginTop: CssLength? = null,
    val marginRight: CssLength? = null,
    val marginBottom: CssLength? = null,
    val marginLeft: CssLength? = null,
    val boxSizing: CssBoxSizing? = null,
    val fontSize: CssLength? = null,
    val fontFamily: CssFontFamily? = null,
    val fontWeight: FontWeight? = null,
    val fontWeightNumeric: Int? = null,
    val fontStyle: CssFontStyle? = null,
    val lineHeight: CssLength? = null,
    val letterSpacing: CssLength? = null,
    val textAlign: TextAlignment? = null,
    val textDecoration: CssTextDecoration? = null,
    val textTransform: TextTransform? = null,
    val textOverflow: TextOverflow? = null,
    val whiteSpace: CssWhiteSpace? = null,
    val wordBreak: CssWordBreak? = null,
    val verticalAlign: CssVerticalAlign? = null,
    val textIndent: CssLength? = null,
    val opacity: Float = 1.0f,
    val cursor: CssCursorValue? = null,
    val filter: CssFilter? = null,
    val backdropFilter: CssFilter? = null,
    val boxShadow: CssShadowList? = null,
    val textShadow: CssShadowList? = null,
    val transform: CssTransform? = null,
    val transformOrigin: CssBackgroundPosition? = null,
    val transitions: List<CssTransitionSpec>? = null,
    val transitionProperties: List<CssTransitionProperty>? = null,
    val transitionDurations: List<CssLength>? = null,
    val transitionTimingFunctions: List<CssTimingFunction>? = null,
    val transitionDelays: List<CssLength>? = null,
    val animations: List<CssAnimationSpec>? = null,
    val animationNames: List<String>? = null,
    val animationDurations: List<CssLength>? = null,
    val animationTimingFunctions: List<CssTimingFunction>? = null,
    val animationDelays: List<CssLength>? = null,
    val animationIterationCounts: List<CssIterationCount>? = null,
    val animationDirections: List<CssAnimationDirection>? = null,
    val animationFillModes: List<CssAnimationFillMode>? = null,
    val animationPlayStates: List<CssAnimationPlayState>? = null,
    val zIndex: Int? = null,
    val aspectRatio: CssAspectRatio? = null,
    val width: CssLength? = null,
    val height: CssLength? = null,
    val minWidth: CssLength? = null,
    val minHeight: CssLength? = null,
    val maxWidth: CssLength? = null,
    val maxHeight: CssLength? = null,
    val top: CssLength? = null,
    val right: CssLength? = null,
    val bottom: CssLength? = null,
    val left: CssLength? = null,
    val display: CssDisplay? = null,
    val visibility: CssVisibility? = null,
    val position: CssPosition? = null,
    val overflow: OverflowBehavior? = null,
    val overflowX: OverflowBehavior? = null,
    val overflowY: OverflowBehavior? = null,
    val flexDirection: FlexDirection? = null,
    val flexWrap: FlexWrap? = null,
    val justifyContent: JustifyContent? = null,
    val alignItems: AlignItems? = null,
    val alignSelf: AlignSelf? = null,
    val alignContent: CssAlignContent? = null,
    val flexGrow: Float? = null,
    val flexShrink: Float? = null,
    val flexBasis: CssLength? = null,
    val order: Int? = null,
    val gap: CssLength? = null,
    val rowGap: CssLength? = null,
    val columnGap: CssLength? = null,
    val floatSide: CssFloat? = null,
    val clearSide: CssClear? = null,
    val userSelect: CssUserSelect? = null,
    val objectFit: ObjectFit? = null,
    val pointerEvents: CssPointerEvents? = null,
    val listStyleType: CssListStyleType? = null,
    val content: CssContentValue? = null,
    val borderCollapse: CssBorderCollapse? = null,
    val borderSpacing: CssLength? = null,
    val gridTemplateColumns: CssGridTrackList? = null,
    val gridTemplateRows: CssGridTrackList? = null,
    val gridTemplateAreas: CssGridTemplateAreas? = null,
    val gridArea: CssGridArea? = null,
    val gridColumn: CssGridPlacement? = null,
    val gridColumnStart: CssGridLine? = null,
    val gridColumnEnd: CssGridLine? = null,
    val gridRow: CssGridPlacement? = null,
    val gridRowStart: CssGridLine? = null,
    val gridRowEnd: CssGridLine? = null,
    val gridAutoFlow: CssGridAutoFlow? = null,
    val gridAutoRows: CssGridTrackList? = null,
    val gridAutoColumns: CssGridTrackList? = null,
    val justifyItems: CssJustifyItems? = null,
    val justifySelf: CssJustifySelf? = null,
    val customProperties: Map<String, CssCustomPropertyValue> = emptyMap(),
    val hoverStyle: ComputedStyle? = null,
    val focusStyle: ComputedStyle? = null,
    val activeStyle: ComputedStyle? = null,
    val disabledStyle: ComputedStyle? = null,
    val checkedStyle: ComputedStyle? = null,
    val beforeStyle: ComputedStyle? = null,
    val afterStyle: ComputedStyle? = null,
    val activeBitmaskLow: Long = 0L,
    val activeBitmaskHigh: Long = 0L,
    val activeBitmaskExt: Long = 0L,
    val importantBitmaskLow: Long = 0L,
    val importantBitmaskHigh: Long = 0L,
    val importantBitmaskExt: Long = 0L
) {
    val pointerEventsEnabled: Boolean
        get() = pointerEvents != CssPointerEvents.NONE

    fun resolveEffectiveTransitions(): List<CssTransitionSpec> =
        CssTransitionSpec.resolveEffectiveSpecs(
            transitions = transitions,
            transitionProperties = transitionProperties,
            transitionDurations = transitionDurations,
            transitionTimingFunctions = transitionTimingFunctions,
            transitionDelays = transitionDelays
        )

    fun resolveEffectiveAnimations(): List<CssAnimationSpec> =
        CssAnimationSpec.resolveEffectiveSpecs(
            animations = animations,
            animationNames = animationNames,
            animationDurations = animationDurations,
            animationTimingFunctions = animationTimingFunctions,
            animationDelays = animationDelays,
            animationIterationCounts = animationIterationCounts,
            animationDirections = animationDirections,
            animationFillModes = animationFillModes,
            animationPlayStates = animationPlayStates
        )

    /**
     * Resolves effective `(overflowX, overflowY)` applying W3C CSS Overflow Level 3 axis-pairing coercion:
     * if one axis establishes a scroll container (`SCROLL`/`AUTO`/`HIDDEN`) and the other is `VISIBLE`,
     * the `VISIBLE` axis computes to `AUTO`; if one is `CLIP` and the other is `VISIBLE`, `VISIBLE` computes to `CLIP`.
     */
    fun resolveEffectiveOverflowAxes(
        defaultOverflow: OverflowBehavior = OverflowBehavior.VISIBLE
    ): Pair<OverflowBehavior, OverflowBehavior> {
        val rawX = overflowX ?: overflow ?: defaultOverflow
        val rawY = overflowY ?: overflow ?: defaultOverflow
        return coercePairedAxis(rawX, rawY) to coercePairedAxis(rawY, rawX)
    }

    private fun coercePairedAxis(axis: OverflowBehavior, other: OverflowBehavior): OverflowBehavior {
        if (axis != OverflowBehavior.VISIBLE) return axis
        return when (other) {
            OverflowBehavior.CLIP -> OverflowBehavior.CLIP
            OverflowBehavior.AUTO, OverflowBehavior.SCROLL, OverflowBehavior.HIDDEN -> OverflowBehavior.AUTO
            OverflowBehavior.VISIBLE -> OverflowBehavior.VISIBLE
        }
    }

    fun hasProperty(property: CssProperty): Boolean {
        val ord = property.ordinal
        return when {
            ord < 64 -> (activeBitmaskLow and (1L shl ord)) != 0L
            ord < 128 -> (activeBitmaskHigh and (1L shl (ord - 64))) != 0L
            else -> (activeBitmaskExt and (1L shl (ord - 128))) != 0L
        }
    }

    fun isImportant(property: CssProperty): Boolean {
        val ord = property.ordinal
        return when {
            ord < 64 -> (importantBitmaskLow and (1L shl ord)) != 0L
            ord < 128 -> (importantBitmaskHigh and (1L shl (ord - 64))) != 0L
            else -> (importantBitmaskExt and (1L shl (ord - 128))) != 0L
        }
    }

    /**
     * Filters out aesthetic skinning (and optionally typography) properties for standard components
     * on system backends.
     */
    fun copyFilteredForSystemComponent(
        allowTypography: Boolean,
        allowAestheticSkin: Boolean,
        allowFilter: Boolean = allowAestheticSkin
    ): ComputedStyle {
        if (allowAestheticSkin || this === EMPTY) return this
        val (maskLow, maskHigh) = systemFilterBitmasks(allowTypography, allowFilter = allowFilter)
        return ComputedStyle(
            backgroundColor = null,
            textColor = if (allowTypography) textColor else null,
            borderColor = null,
            borderTopColor = null,
            borderRightColor = null,
            borderBottomColor = null,
            borderLeftColor = null,
            accentColor = null,
            outlineColor = null,
            focusRingColor = null,
            focusRingWidth = null,
            backgroundImage = null,
            backgroundRepeat = null,
            backgroundAttachment = null,
            backgroundPosition = null,
            backgroundSize = null,
            backgroundClip = null,
            backgroundOrigin = null,
            borderRadius = null,
            borderWidth = null,
            borderTopWidth = null,
            borderRightWidth = null,
            borderBottomWidth = null,
            borderLeftWidth = null,
            borderStyle = null,
            borderTopStyle = null,
            borderRightStyle = null,
            borderBottomStyle = null,
            borderLeftStyle = null,
            outlineWidth = null,
            outlineStyle = null,
            outlineOffset = null,
            padding = padding,
            paddingTop = paddingTop,
            paddingRight = paddingRight,
            paddingBottom = paddingBottom,
            paddingLeft = paddingLeft,
            margin = margin,
            marginTop = marginTop,
            marginRight = marginRight,
            marginBottom = marginBottom,
            marginLeft = marginLeft,
            boxSizing = boxSizing,
            fontSize = if (allowTypography) fontSize else null,
            fontFamily = if (allowTypography) fontFamily else null,
            fontWeight = if (allowTypography) fontWeight else null,
            fontWeightNumeric = if (allowTypography) fontWeightNumeric else null,
            fontStyle = if (allowTypography) fontStyle else null,
            lineHeight = if (allowTypography) lineHeight else null,
            letterSpacing = if (allowTypography) letterSpacing else null,
            textAlign = if (allowTypography) textAlign else null,
            textDecoration = if (allowTypography) textDecoration else null,
            textTransform = if (allowTypography) textTransform else null,
            textOverflow = if (allowTypography) textOverflow else null,
            whiteSpace = if (allowTypography) whiteSpace else null,
            wordBreak = if (allowTypography) wordBreak else null,
            verticalAlign = verticalAlign,
            textIndent = if (allowTypography) textIndent else null,
            opacity = opacity,
            cursor = cursor,
            filter = if (allowFilter) filter else null,
            backdropFilter = null,
            boxShadow = null,
            textShadow = null,
            transform = transform,
            transformOrigin = transformOrigin,
            transitions = transitions,
            transitionProperties = transitionProperties,
            transitionDurations = transitionDurations,
            transitionTimingFunctions = transitionTimingFunctions,
            transitionDelays = transitionDelays,
            animations = animations,
            animationNames = animationNames,
            animationDurations = animationDurations,
            animationTimingFunctions = animationTimingFunctions,
            animationDelays = animationDelays,
            animationIterationCounts = animationIterationCounts,
            animationDirections = animationDirections,
            animationFillModes = animationFillModes,
            animationPlayStates = animationPlayStates,
            zIndex = zIndex,
            aspectRatio = aspectRatio,
            width = width,
            height = height,
            minWidth = minWidth,
            minHeight = minHeight,
            maxWidth = maxWidth,
            maxHeight = maxHeight,
            top = top,
            right = right,
            bottom = bottom,
            left = left,
            display = display,
            visibility = visibility,
            position = position,
            overflow = overflow,
            overflowX = overflowX,
            overflowY = overflowY,
            flexDirection = flexDirection,
            flexWrap = flexWrap,
            justifyContent = justifyContent,
            alignItems = alignItems,
            alignSelf = alignSelf,
            alignContent = alignContent,
            flexGrow = flexGrow,
            flexShrink = flexShrink,
            flexBasis = flexBasis,
            order = order,
            gap = gap,
            rowGap = rowGap,
            columnGap = columnGap,
            floatSide = floatSide,
            clearSide = clearSide,
            userSelect = userSelect,
            objectFit = objectFit,
            pointerEvents = pointerEvents,
            listStyleType = if (allowTypography) listStyleType else null,
            content = content,
            borderCollapse = borderCollapse,
            borderSpacing = borderSpacing,
            gridTemplateColumns = gridTemplateColumns,
            gridTemplateRows = gridTemplateRows,
            gridTemplateAreas = gridTemplateAreas,
            gridArea = gridArea,
            gridColumn = gridColumn,
            gridColumnStart = gridColumnStart,
            gridColumnEnd = gridColumnEnd,
            gridRow = gridRow,
            gridRowStart = gridRowStart,
            gridRowEnd = gridRowEnd,
            gridAutoFlow = gridAutoFlow,
            gridAutoRows = gridAutoRows,
            gridAutoColumns = gridAutoColumns,
            justifyItems = justifyItems,
            justifySelf = justifySelf,
            customProperties = customProperties,
            hoverStyle = hoverStyle?.copyFilteredForSystemComponent(allowTypography, false, allowFilter = allowFilter),
            focusStyle = focusStyle?.copyFilteredForSystemComponent(allowTypography, false, allowFilter = allowFilter),
            activeStyle = activeStyle?.copyFilteredForSystemComponent(allowTypography, false, allowFilter = allowFilter),
            disabledStyle = disabledStyle?.copyFilteredForSystemComponent(allowTypography, false, allowFilter = allowFilter),
            checkedStyle = checkedStyle?.copyFilteredForSystemComponent(allowTypography, false, allowFilter = allowFilter),
            activeBitmaskLow = activeBitmaskLow and maskLow,
            activeBitmaskHigh = activeBitmaskHigh and maskHigh,
            activeBitmaskExt = activeBitmaskExt and systemFilterExtBitmask(allowTypography),
            importantBitmaskLow = importantBitmaskLow and maskLow,
            importantBitmaskHigh = importantBitmaskHigh and maskHigh,
            importantBitmaskExt = importantBitmaskExt and systemFilterExtBitmask(allowTypography)
        )
    }

    /**
     * Resolves the effective style for a given interactive widget state.
     */
    fun resolveForState(
        hovered: Boolean = false,
        focused: Boolean = false,
        active: Boolean = false,
        enabled: Boolean = true,
        checked: Boolean = false
    ): ComputedStyle {
        var current = this
        if (!enabled) {
            disabledStyle?.let { current = current.mergeWith(it) }
            return current
        }
        if (checked) {
            checkedStyle?.let { current = current.mergeWith(it) }
        }
        if (hovered) {
            hoverStyle?.let { current = current.mergeWith(it) }
        }
        if (focused) {
            focusStyle?.let { current = current.mergeWith(it) }
        }
        if (active) {
            activeStyle?.let { current = current.mergeWith(it) }
        }
        return current
    }

    /**
     * Merges [other] on top of `this`, with non-null properties in [other] taking precedence.
     */
    fun mergeWith(other: ComputedStyle): ComputedStyle {
        if (other === EMPTY) return this
        if (this === EMPTY) return other
        return ComputedStyle(
            backgroundColor = other.backgroundColor ?: backgroundColor,
            textColor = other.textColor ?: textColor,
            borderColor = other.borderColor ?: borderColor,
            borderTopColor = other.borderTopColor ?: borderTopColor,
            borderRightColor = other.borderRightColor ?: borderRightColor,
            borderBottomColor = other.borderBottomColor ?: borderBottomColor,
            borderLeftColor = other.borderLeftColor ?: borderLeftColor,
            accentColor = other.accentColor ?: accentColor,
            outlineColor = other.outlineColor ?: outlineColor,
            focusRingColor = other.focusRingColor ?: focusRingColor,
            focusRingWidth = other.focusRingWidth ?: focusRingWidth,
            backgroundImage = other.backgroundImage ?: backgroundImage,
            backgroundRepeat = other.backgroundRepeat ?: backgroundRepeat,
            backgroundAttachment = other.backgroundAttachment ?: backgroundAttachment,
            backgroundPosition = other.backgroundPosition ?: backgroundPosition,
            backgroundSize = other.backgroundSize ?: backgroundSize,
            backgroundClip = other.backgroundClip ?: backgroundClip,
            backgroundOrigin = other.backgroundOrigin ?: backgroundOrigin,
            borderRadius = other.borderRadius ?: borderRadius,
            borderWidth = other.borderWidth ?: borderWidth,
            borderTopWidth = other.borderTopWidth ?: borderTopWidth,
            borderRightWidth = other.borderRightWidth ?: borderRightWidth,
            borderBottomWidth = other.borderBottomWidth ?: borderBottomWidth,
            borderLeftWidth = other.borderLeftWidth ?: borderLeftWidth,
            borderStyle = other.borderStyle ?: borderStyle,
            borderTopStyle = other.borderTopStyle ?: borderTopStyle,
            borderRightStyle = other.borderRightStyle ?: borderRightStyle,
            borderBottomStyle = other.borderBottomStyle ?: borderBottomStyle,
            borderLeftStyle = other.borderLeftStyle ?: borderLeftStyle,
            outlineWidth = other.outlineWidth ?: outlineWidth,
            outlineStyle = other.outlineStyle ?: outlineStyle,
            outlineOffset = other.outlineOffset ?: outlineOffset,
            padding = other.padding ?: padding,
            paddingTop = other.paddingTop ?: paddingTop,
            paddingRight = other.paddingRight ?: paddingRight,
            paddingBottom = other.paddingBottom ?: paddingBottom,
            paddingLeft = other.paddingLeft ?: paddingLeft,
            margin = other.margin ?: margin,
            marginTop = other.marginTop ?: marginTop,
            marginRight = other.marginRight ?: marginRight,
            marginBottom = other.marginBottom ?: marginBottom,
            marginLeft = other.marginLeft ?: marginLeft,
            boxSizing = other.boxSizing ?: boxSizing,
            fontSize = other.fontSize ?: fontSize,
            fontFamily = other.fontFamily ?: fontFamily,
            fontWeight = other.fontWeight ?: fontWeight,
            fontWeightNumeric = other.fontWeightNumeric ?: fontWeightNumeric,
            fontStyle = other.fontStyle ?: fontStyle,
            lineHeight = other.lineHeight ?: lineHeight,
            letterSpacing = other.letterSpacing ?: letterSpacing,
            textAlign = other.textAlign ?: textAlign,
            textDecoration = other.textDecoration ?: textDecoration,
            textTransform = other.textTransform ?: textTransform,
            textOverflow = other.textOverflow ?: textOverflow,
            whiteSpace = other.whiteSpace ?: whiteSpace,
            wordBreak = other.wordBreak ?: wordBreak,
            verticalAlign = other.verticalAlign ?: verticalAlign,
            textIndent = other.textIndent ?: textIndent,
            opacity = if (other.hasProperty(CssProperty.OPACITY) || other.opacity != 1.0f) other.opacity else opacity,
            cursor = other.cursor ?: cursor,
            filter = other.filter ?: filter,
            backdropFilter = other.backdropFilter ?: backdropFilter,
            boxShadow = other.boxShadow ?: boxShadow,
            textShadow = other.textShadow ?: textShadow,
            transform = other.transform ?: transform,
            transformOrigin = other.transformOrigin ?: transformOrigin,
            transitions = other.transitions ?: transitions,
            transitionProperties = other.transitionProperties ?: transitionProperties,
            transitionDurations = other.transitionDurations ?: transitionDurations,
            transitionTimingFunctions = other.transitionTimingFunctions ?: transitionTimingFunctions,
            transitionDelays = other.transitionDelays ?: transitionDelays,
            animations = other.animations ?: animations,
            animationNames = other.animationNames ?: animationNames,
            animationDurations = other.animationDurations ?: animationDurations,
            animationTimingFunctions = other.animationTimingFunctions ?: animationTimingFunctions,
            animationDelays = other.animationDelays ?: animationDelays,
            animationIterationCounts = other.animationIterationCounts ?: animationIterationCounts,
            animationDirections = other.animationDirections ?: animationDirections,
            animationFillModes = other.animationFillModes ?: animationFillModes,
            animationPlayStates = other.animationPlayStates ?: animationPlayStates,
            zIndex = other.zIndex ?: zIndex,
            aspectRatio = other.aspectRatio ?: aspectRatio,
            width = other.width ?: width,
            height = other.height ?: height,
            minWidth = other.minWidth ?: minWidth,
            minHeight = other.minHeight ?: minHeight,
            maxWidth = other.maxWidth ?: maxWidth,
            maxHeight = other.maxHeight ?: maxHeight,
            top = other.top ?: top,
            right = other.right ?: right,
            bottom = other.bottom ?: bottom,
            left = other.left ?: left,
            display = other.display ?: display,
            visibility = other.visibility ?: visibility,
            position = other.position ?: position,
            overflow = other.overflow ?: overflow,
            overflowX = other.overflowX ?: other.overflow ?: overflowX,
            overflowY = other.overflowY ?: other.overflow ?: overflowY,
            flexDirection = other.flexDirection ?: flexDirection,
            flexWrap = other.flexWrap ?: flexWrap,
            justifyContent = other.justifyContent ?: justifyContent,
            alignItems = other.alignItems ?: alignItems,
            alignSelf = other.alignSelf ?: alignSelf,
            alignContent = other.alignContent ?: alignContent,
            flexGrow = other.flexGrow ?: flexGrow,
            flexShrink = other.flexShrink ?: flexShrink,
            flexBasis = other.flexBasis ?: flexBasis,
            order = other.order ?: order,
            gap = other.gap ?: gap,
            rowGap = other.rowGap ?: rowGap,
            columnGap = other.columnGap ?: columnGap,
            floatSide = other.floatSide ?: floatSide,
            clearSide = other.clearSide ?: clearSide,
            userSelect = other.userSelect ?: userSelect,
            objectFit = other.objectFit ?: objectFit,
            pointerEvents = other.pointerEvents ?: pointerEvents,
            listStyleType = other.listStyleType ?: listStyleType,
            content = other.content ?: content,
            borderCollapse = other.borderCollapse ?: borderCollapse,
            borderSpacing = other.borderSpacing ?: borderSpacing,
            gridTemplateColumns = other.gridTemplateColumns ?: gridTemplateColumns,
            gridTemplateRows = other.gridTemplateRows ?: gridTemplateRows,
            gridTemplateAreas = other.gridTemplateAreas ?: gridTemplateAreas,
            gridArea = other.gridArea ?: gridArea,
            gridColumn = other.gridColumn ?: gridColumn,
            gridColumnStart = other.gridColumnStart ?: gridColumnStart,
            gridColumnEnd = other.gridColumnEnd ?: gridColumnEnd,
            gridRow = other.gridRow ?: gridRow,
            gridRowStart = other.gridRowStart ?: gridRowStart,
            gridRowEnd = other.gridRowEnd ?: gridRowEnd,
            gridAutoFlow = other.gridAutoFlow ?: gridAutoFlow,
            gridAutoRows = other.gridAutoRows ?: gridAutoRows,
            gridAutoColumns = other.gridAutoColumns ?: gridAutoColumns,
            justifyItems = other.justifyItems ?: justifyItems,
            justifySelf = other.justifySelf ?: justifySelf,
            customProperties = when {
                other.customProperties.isEmpty() -> customProperties
                customProperties.isEmpty() -> other.customProperties
                else -> customProperties + other.customProperties
            },
            hoverStyle = when {
                hoverStyle != null && other.hoverStyle != null -> hoverStyle.mergeWith(other.hoverStyle)
                else -> other.hoverStyle ?: hoverStyle
            },
            focusStyle = when {
                focusStyle != null && other.focusStyle != null -> focusStyle.mergeWith(other.focusStyle)
                else -> other.focusStyle ?: focusStyle
            },
            activeStyle = when {
                activeStyle != null && other.activeStyle != null -> activeStyle.mergeWith(other.activeStyle)
                else -> other.activeStyle ?: activeStyle
            },
            disabledStyle = when {
                disabledStyle != null && other.disabledStyle != null -> disabledStyle.mergeWith(other.disabledStyle)
                else -> other.disabledStyle ?: disabledStyle
            },
            checkedStyle = when {
                checkedStyle != null && other.checkedStyle != null -> checkedStyle.mergeWith(other.checkedStyle)
                else -> other.checkedStyle ?: checkedStyle
            },
            beforeStyle = when {
                beforeStyle != null && other.beforeStyle != null -> beforeStyle.mergeWith(other.beforeStyle)
                else -> other.beforeStyle ?: beforeStyle
            },
            afterStyle = when {
                afterStyle != null && other.afterStyle != null -> afterStyle.mergeWith(other.afterStyle)
                else -> other.afterStyle ?: afterStyle
            },
            activeBitmaskLow = activeBitmaskLow or other.activeBitmaskLow,
            activeBitmaskHigh = activeBitmaskHigh or other.activeBitmaskHigh,
            activeBitmaskExt = activeBitmaskExt or other.activeBitmaskExt,
            importantBitmaskLow = importantBitmaskLow or other.importantBitmaskLow,
            importantBitmaskHigh = importantBitmaskHigh or other.importantBitmaskHigh,
            importantBitmaskExt = importantBitmaskExt or other.importantBitmaskExt
        )
    }

    companion object {
        val EMPTY = ComputedStyle()

        internal val LAYOUT_ONLY_PROPERTIES = setOf(
            CssProperty.DISPLAY,
            CssProperty.VISIBILITY,
            CssProperty.POSITION,
            CssProperty.TOP,
            CssProperty.RIGHT,
            CssProperty.BOTTOM,
            CssProperty.LEFT,
            CssProperty.WIDTH,
            CssProperty.HEIGHT,
            CssProperty.MIN_WIDTH,
            CssProperty.MIN_HEIGHT,
            CssProperty.MAX_WIDTH,
            CssProperty.MAX_HEIGHT,
            CssProperty.ASPECT_RATIO,
            CssProperty.BOX_SIZING,
            CssProperty.PADDING,
            CssProperty.PADDING_TOP,
            CssProperty.PADDING_RIGHT,
            CssProperty.PADDING_BOTTOM,
            CssProperty.PADDING_LEFT,
            CssProperty.MARGIN,
            CssProperty.MARGIN_TOP,
            CssProperty.MARGIN_RIGHT,
            CssProperty.MARGIN_BOTTOM,
            CssProperty.MARGIN_LEFT,
            CssProperty.FLOAT,
            CssProperty.CLEAR,
            CssProperty.VERTICAL_ALIGN,
            CssProperty.FLEX_DIRECTION,
            CssProperty.FLEX_WRAP,
            CssProperty.JUSTIFY_CONTENT,
            CssProperty.ALIGN_ITEMS,
            CssProperty.ALIGN_SELF,
            CssProperty.ALIGN_CONTENT,
            CssProperty.FLEX_GROW,
            CssProperty.FLEX_SHRINK,
            CssProperty.FLEX_BASIS,
            CssProperty.ORDER,
            CssProperty.GAP,
            CssProperty.ROW_GAP,
            CssProperty.COLUMN_GAP,
            CssProperty.OVERFLOW,
            CssProperty.OVERFLOW_X,
            CssProperty.OVERFLOW_Y,
            CssProperty.Z_INDEX,
            CssProperty.OPACITY,
            CssProperty.CURSOR,
            CssProperty.POINTER_EVENTS,
            CssProperty.USER_SELECT,
            CssProperty.OBJECT_FIT,
            CssProperty.TRANSFORM,
            CssProperty.TRANSFORM_ORIGIN,
            CssProperty.TRANSITION,
            CssProperty.ANIMATION,
            CssProperty.ANIMATION_NAME,
            CssProperty.ANIMATION_DURATION,
            CssProperty.ANIMATION_TIMING_FUNCTION,
            CssProperty.ANIMATION_DELAY,
            CssProperty.ANIMATION_ITERATION_COUNT,
            CssProperty.ANIMATION_DIRECTION,
            CssProperty.ANIMATION_FILL_MODE,
            CssProperty.ANIMATION_PLAY_STATE,
            CssProperty.BORDER_COLLAPSE,
            CssProperty.BORDER_SPACING,
            CssProperty.TRANSITION_PROPERTY,
            CssProperty.TRANSITION_DURATION,
            CssProperty.TRANSITION_TIMING_FUNCTION,
            CssProperty.TRANSITION_DELAY,
            CssProperty.GRID_TEMPLATE_COLUMNS,
            CssProperty.GRID_TEMPLATE_ROWS,
            CssProperty.GRID_TEMPLATE_AREAS,
            CssProperty.GRID_AREA,
            CssProperty.GRID_COLUMN,
            CssProperty.GRID_COLUMN_START,
            CssProperty.GRID_COLUMN_END,
            CssProperty.GRID_ROW,
            CssProperty.GRID_ROW_START,
            CssProperty.GRID_ROW_END,
            CssProperty.GRID_AUTO_FLOW,
            CssProperty.GRID_AUTO_ROWS,
            CssProperty.GRID_AUTO_COLUMNS,
            CssProperty.JUSTIFY_ITEMS,
            CssProperty.JUSTIFY_SELF,
            CssProperty.PLACE_ITEMS,
            CssProperty.PLACE_SELF,
            CssProperty.PLACE_CONTENT
        )

        internal val TYPOGRAPHY_PROPERTIES = setOf(
            CssProperty.COLOR,
            CssProperty.FONT_FAMILY,
            CssProperty.FONT_SIZE,
            CssProperty.FONT_WEIGHT,
            CssProperty.FONT_STYLE,
            CssProperty.LINE_HEIGHT,
            CssProperty.LETTER_SPACING,
            CssProperty.TEXT_ALIGN,
            CssProperty.TEXT_DECORATION,
            CssProperty.TEXT_TRANSFORM,
            CssProperty.TEXT_OVERFLOW,
            CssProperty.WHITE_SPACE,
            CssProperty.WORD_BREAK,
            CssProperty.TEXT_INDENT,
            CssProperty.LIST_STYLE_TYPE
        )

        private val LAYOUT_MASK_LOW: Long
        private val LAYOUT_MASK_HIGH: Long
        private val LAYOUT_MASK_EXT: Long
        private val LAYOUT_AND_TYPO_MASK_LOW: Long
        private val LAYOUT_AND_TYPO_MASK_HIGH: Long
        private val LAYOUT_AND_TYPO_MASK_EXT: Long
        private val FILTER_BIT_LOW: Long
        private val FILTER_BIT_HIGH: Long

        init {
            var lLow = 0L
            var lHigh = 0L
            var lExt = 0L
            for (p in LAYOUT_ONLY_PROPERTIES) {
                val ord = p.ordinal
                when {
                    ord < 64 -> lLow = lLow or (1L shl ord)
                    ord < 128 -> lHigh = lHigh or (1L shl (ord - 64))
                    else -> lExt = lExt or (1L shl (ord - 128))
                }
            }
            LAYOUT_MASK_LOW = lLow
            LAYOUT_MASK_HIGH = lHigh
            LAYOUT_MASK_EXT = lExt

            var tLow = lLow
            var tHigh = lHigh
            var tExt = lExt
            for (p in TYPOGRAPHY_PROPERTIES) {
                val ord = p.ordinal
                when {
                    ord < 64 -> tLow = tLow or (1L shl ord)
                    ord < 128 -> tHigh = tHigh or (1L shl (ord - 64))
                    else -> tExt = tExt or (1L shl (ord - 128))
                }
            }
            LAYOUT_AND_TYPO_MASK_LOW = tLow
            LAYOUT_AND_TYPO_MASK_HIGH = tHigh
            LAYOUT_AND_TYPO_MASK_EXT = tExt

            val filterOrd = CssProperty.FILTER.ordinal
            if (filterOrd < 64) {
                FILTER_BIT_LOW = 1L shl filterOrd
                FILTER_BIT_HIGH = 0L
            } else {
                FILTER_BIT_LOW = 0L
                FILTER_BIT_HIGH = 1L shl (filterOrd - 64)
            }
        }

        internal fun systemFilterExtBitmask(allowTypography: Boolean): Long =
            if (allowTypography) LAYOUT_AND_TYPO_MASK_EXT else LAYOUT_MASK_EXT

        internal fun systemFilterBitmasks(
            allowTypography: Boolean,
            allowFilter: Boolean = false
        ): Pair<Long, Long> {
            val base = if (allowTypography) {
                LAYOUT_AND_TYPO_MASK_LOW to LAYOUT_AND_TYPO_MASK_HIGH
            } else {
                LAYOUT_MASK_LOW to LAYOUT_MASK_HIGH
            }
            if (!allowFilter) return base
            return (base.first or FILTER_BIT_LOW) to (base.second or FILTER_BIT_HIGH)
        }
    }
}
