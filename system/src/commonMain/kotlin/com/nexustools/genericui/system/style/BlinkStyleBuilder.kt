package com.nexustools.genericui.system.style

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
import com.nexustools.genericui.enums.css.CssBorderStyle
import com.nexustools.genericui.enums.css.CssBoxSizing
import com.nexustools.genericui.enums.css.CssClear
import com.nexustools.genericui.enums.css.CssCursor
import com.nexustools.genericui.enums.css.CssDisplay
import com.nexustools.genericui.enums.css.CssFloat
import com.nexustools.genericui.enums.css.CssFontStyle
import com.nexustools.genericui.enums.css.CssPointerEvents
import com.nexustools.genericui.enums.css.CssPosition
import com.nexustools.genericui.enums.css.CssTextDecoration
import com.nexustools.genericui.enums.css.CssUserSelect
import com.nexustools.genericui.enums.css.CssVerticalAlign
import com.nexustools.genericui.enums.css.CssVisibility
import com.nexustools.genericui.enums.css.CssWhiteSpace
import com.nexustools.genericui.enums.css.CssWordBreak
import com.nexustools.genericui.enums.ui.ObjectFit
import com.nexustools.genericui.style.css.ComponentStyle
import com.nexustools.genericui.style.css.ComputedStyle
import com.nexustools.genericui.style.css.CssAnimationSpec
import com.nexustools.genericui.style.css.CssAspectRatio
import com.nexustools.genericui.style.css.CssBackgroundImage
import com.nexustools.genericui.style.css.CssCustomPropertyValue
import com.nexustools.genericui.style.css.CssIterationCount
import com.nexustools.genericui.style.css.CssLength
import com.nexustools.genericui.style.css.CssProperty
import com.nexustools.genericui.style.css.CssRule
import com.nexustools.genericui.style.css.CssStyleSheet
import com.nexustools.genericui.style.css.CssTransitionProperty
import com.nexustools.genericui.style.transition.CssTimingFunction

/**
 * Strongly-typed Blink style builder that applies [BlinkPropertyEntry] values and
 * single-property inline mutations directly without CSS string serialization or parsing.
 */
object BlinkStyleBuilder {

    private val IMPORTANT_SUFFIX_REGEX = Regex("!\\s*important", RegexOption.IGNORE_CASE)

    private inline fun ComponentStyle.applyPropImp(
        prop: CssProperty,
        imp: Boolean,
        assign: ComponentStyle.() -> Unit
    ) {
        if (!imp && isImportant(prop)) return
        assign()
        if (imp) {
            markImportant(prop, true)
        }
    }

    fun applyPropertyEntry(style: ComponentStyle, entry: BlinkPropertyEntry) {
        val imp = entry.important
        style.update {
            when (entry.property) {
                CssProperty.BACKGROUND_COLOR -> applyPropImp(CssProperty.BACKGROUND_COLOR, imp) { backgroundColor = entry.colorVal }
                CssProperty.BACKGROUND_IMAGE -> {
                    val img = when {
                        entry.gradientVal != null -> CssBackgroundImage.fromGradient(entry.gradientVal)
                        entry.stringVal != null -> CssBackgroundImage.fromUrl(entry.stringVal)
                        else -> null
                    }
                    applyPropImp(CssProperty.BACKGROUND_IMAGE, imp) { backgroundImage = img }
                }
                CssProperty.BACKGROUND_REPEAT -> applyPropImp(CssProperty.BACKGROUND_REPEAT, imp) {
                    backgroundRepeat = CssBackgroundRepeat.entries.getOrNull(entry.enumOrdinal)
                }
                CssProperty.BACKGROUND_ATTACHMENT -> applyPropImp(CssProperty.BACKGROUND_ATTACHMENT, imp) {
                    backgroundAttachment = CssBackgroundAttachment.entries.getOrNull(entry.enumOrdinal)
                }
                CssProperty.BACKGROUND_CLIP -> applyPropImp(CssProperty.BACKGROUND_CLIP, imp) {
                    backgroundClip = CssBackgroundClip.entries.getOrNull(entry.enumOrdinal)
                }
                CssProperty.BACKGROUND_ORIGIN -> applyPropImp(CssProperty.BACKGROUND_ORIGIN, imp) {
                    backgroundOrigin = CssBackgroundOrigin.entries.getOrNull(entry.enumOrdinal)
                }
                CssProperty.COLOR -> applyPropImp(CssProperty.COLOR, imp) { color = entry.colorVal }
                CssProperty.ACCENT_COLOR -> applyPropImp(CssProperty.ACCENT_COLOR, imp) { accentColor = entry.colorVal }
                CssProperty.OPACITY -> applyPropImp(CssProperty.OPACITY, imp) { opacity = entry.floatVal }
                CssProperty.DISPLAY -> applyPropImp(CssProperty.DISPLAY, imp) {
                    display = CssDisplay.entries.getOrNull(entry.enumOrdinal)
                }
                CssProperty.VISIBILITY -> applyPropImp(CssProperty.VISIBILITY, imp) {
                    visibility = CssVisibility.entries.getOrNull(entry.enumOrdinal)
                }
                CssProperty.POSITION -> applyPropImp(CssProperty.POSITION, imp) {
                    position = CssPosition.entries.getOrNull(entry.enumOrdinal)
                }
                CssProperty.TOP -> applyPropImp(CssProperty.TOP, imp) { top = entry.lengthVal }
                CssProperty.RIGHT -> applyPropImp(CssProperty.RIGHT, imp) { right = entry.lengthVal }
                CssProperty.BOTTOM -> applyPropImp(CssProperty.BOTTOM, imp) { bottom = entry.lengthVal }
                CssProperty.LEFT -> applyPropImp(CssProperty.LEFT, imp) { left = entry.lengthVal }
                CssProperty.WIDTH -> applyPropImp(CssProperty.WIDTH, imp) { width = entry.lengthVal }
                CssProperty.HEIGHT -> applyPropImp(CssProperty.HEIGHT, imp) { height = entry.lengthVal }
                CssProperty.MIN_WIDTH -> applyPropImp(CssProperty.MIN_WIDTH, imp) { minWidth = entry.lengthVal }
                CssProperty.MIN_HEIGHT -> applyPropImp(CssProperty.MIN_HEIGHT, imp) { minHeight = entry.lengthVal }
                CssProperty.MAX_WIDTH -> applyPropImp(CssProperty.MAX_WIDTH, imp) { maxWidth = entry.lengthVal }
                CssProperty.MAX_HEIGHT -> applyPropImp(CssProperty.MAX_HEIGHT, imp) { maxHeight = entry.lengthVal }
                CssProperty.MARGIN -> applyPropImp(CssProperty.MARGIN, imp) { margin = entry.edgeLengthsVal }
                CssProperty.MARGIN_TOP -> applyPropImp(CssProperty.MARGIN_TOP, imp) { marginTop = entry.lengthVal }
                CssProperty.MARGIN_RIGHT -> applyPropImp(CssProperty.MARGIN_RIGHT, imp) { marginRight = entry.lengthVal }
                CssProperty.MARGIN_BOTTOM -> applyPropImp(CssProperty.MARGIN_BOTTOM, imp) { marginBottom = entry.lengthVal }
                CssProperty.MARGIN_LEFT -> applyPropImp(CssProperty.MARGIN_LEFT, imp) { marginLeft = entry.lengthVal }
                CssProperty.PADDING -> applyPropImp(CssProperty.PADDING, imp) { padding = entry.edgeLengthsVal }
                CssProperty.PADDING_TOP -> applyPropImp(CssProperty.PADDING_TOP, imp) { paddingTop = entry.lengthVal }
                CssProperty.PADDING_RIGHT -> applyPropImp(CssProperty.PADDING_RIGHT, imp) { paddingRight = entry.lengthVal }
                CssProperty.PADDING_BOTTOM -> applyPropImp(CssProperty.PADDING_BOTTOM, imp) { paddingBottom = entry.lengthVal }
                CssProperty.PADDING_LEFT -> applyPropImp(CssProperty.PADDING_LEFT, imp) { paddingLeft = entry.lengthVal }
                CssProperty.BOX_SIZING -> applyPropImp(CssProperty.BOX_SIZING, imp) {
                    boxSizing = CssBoxSizing.entries.getOrNull(entry.enumOrdinal)
                }
                CssProperty.FLOAT -> applyPropImp(CssProperty.FLOAT, imp) {
                    floatSide = CssFloat.entries.getOrNull(entry.enumOrdinal)
                }
                CssProperty.CLEAR -> applyPropImp(CssProperty.CLEAR, imp) {
                    clearSide = CssClear.entries.getOrNull(entry.enumOrdinal)
                }
                CssProperty.BORDER_WIDTH -> applyPropImp(CssProperty.BORDER_WIDTH, imp) { borderWidth = entry.edgeLengthsVal }
                CssProperty.BORDER_STYLE -> applyPropImp(CssProperty.BORDER_STYLE, imp) {
                    borderStyle = CssBorderStyle.entries.getOrNull(entry.enumOrdinal)
                }
                CssProperty.BORDER_COLOR -> applyPropImp(CssProperty.BORDER_COLOR, imp) { borderColor = entry.colorVal }
                CssProperty.BORDER_RADIUS -> applyPropImp(CssProperty.BORDER_RADIUS, imp) { borderRadius = entry.cornerRadiiVal }
                CssProperty.BOX_SHADOW -> applyPropImp(CssProperty.BOX_SHADOW, imp) { boxShadow = entry.shadowListVal }
                CssProperty.TEXT_SHADOW -> applyPropImp(CssProperty.TEXT_SHADOW, imp) { textShadow = entry.shadowListVal }
                CssProperty.FONT_FAMILY -> applyPropImp(CssProperty.FONT_FAMILY, imp) { fontFamily = entry.fontFamilyVal }
                CssProperty.FONT_SIZE -> applyPropImp(CssProperty.FONT_SIZE, imp) { fontSize = entry.lengthVal }
                CssProperty.FONT_WEIGHT -> applyPropImp(CssProperty.FONT_WEIGHT, imp) {
                    val weight = FontWeight.entries.getOrNull(entry.enumOrdinal)
                        ?: FontWeight.entries.firstOrNull { it.numericWeight == entry.intVal }
                    if (weight != null) {
                        fontWeight = weight
                    } else if (entry.intVal > 0) {
                        fontWeightNumeric = entry.intVal
                    }
                }
                CssProperty.FONT_STYLE -> applyPropImp(CssProperty.FONT_STYLE, imp) {
                    fontStyle = CssFontStyle.entries.getOrNull(entry.enumOrdinal)
                }
                CssProperty.LINE_HEIGHT -> applyPropImp(CssProperty.LINE_HEIGHT, imp) { lineHeight = entry.lengthVal }
                CssProperty.LETTER_SPACING -> applyPropImp(CssProperty.LETTER_SPACING, imp) { letterSpacing = entry.lengthVal }
                CssProperty.TEXT_ALIGN -> applyPropImp(CssProperty.TEXT_ALIGN, imp) {
                    textAlign = TextAlignment.entries.getOrNull(entry.enumOrdinal)
                }
                CssProperty.TEXT_DECORATION -> applyPropImp(CssProperty.TEXT_DECORATION, imp) {
                    textDecoration = CssTextDecoration.entries.getOrNull(entry.enumOrdinal)
                }
                CssProperty.TEXT_TRANSFORM -> applyPropImp(CssProperty.TEXT_TRANSFORM, imp) {
                    textTransform = TextTransform.entries.getOrNull(entry.enumOrdinal)
                }
                CssProperty.TEXT_OVERFLOW -> applyPropImp(CssProperty.TEXT_OVERFLOW, imp) {
                    textOverflow = TextOverflow.entries.getOrNull(entry.enumOrdinal)
                }
                CssProperty.WHITE_SPACE -> applyPropImp(CssProperty.WHITE_SPACE, imp) {
                    whiteSpace = CssWhiteSpace.entries.getOrNull(entry.enumOrdinal)
                }
                CssProperty.WORD_BREAK -> applyPropImp(CssProperty.WORD_BREAK, imp) {
                    wordBreak = CssWordBreak.entries.getOrNull(entry.enumOrdinal)
                }
                CssProperty.VERTICAL_ALIGN -> applyPropImp(CssProperty.VERTICAL_ALIGN, imp) {
                    verticalAlign = CssVerticalAlign.entries.getOrNull(entry.enumOrdinal)
                }
                CssProperty.FLEX_DIRECTION -> applyPropImp(CssProperty.FLEX_DIRECTION, imp) {
                    flexDirection = FlexDirection.entries.getOrNull(entry.enumOrdinal)
                }
                CssProperty.FLEX_WRAP -> applyPropImp(CssProperty.FLEX_WRAP, imp) {
                    flexWrap = FlexWrap.entries.getOrNull(entry.enumOrdinal)
                }
                CssProperty.JUSTIFY_CONTENT -> applyPropImp(CssProperty.JUSTIFY_CONTENT, imp) {
                    justifyContent = JustifyContent.entries.getOrNull(entry.enumOrdinal)
                }
                CssProperty.ALIGN_ITEMS -> applyPropImp(CssProperty.ALIGN_ITEMS, imp) {
                    alignItems = AlignItems.entries.getOrNull(entry.enumOrdinal)
                }
                CssProperty.ALIGN_SELF -> applyPropImp(CssProperty.ALIGN_SELF, imp) {
                    alignSelf = AlignSelf.entries.getOrNull(entry.enumOrdinal)
                }
                CssProperty.ALIGN_CONTENT -> applyPropImp(CssProperty.ALIGN_CONTENT, imp) {
                    alignContent = CssAlignContent.entries.getOrNull(entry.enumOrdinal)
                }
                CssProperty.FLEX_GROW -> applyPropImp(CssProperty.FLEX_GROW, imp) { flexGrow = entry.floatVal }
                CssProperty.FLEX_SHRINK -> applyPropImp(CssProperty.FLEX_SHRINK, imp) { flexShrink = entry.floatVal }
                CssProperty.FLEX_BASIS -> applyPropImp(CssProperty.FLEX_BASIS, imp) { flexBasis = entry.lengthVal }
                CssProperty.ORDER -> applyPropImp(CssProperty.ORDER, imp) { order = entry.intVal }
                CssProperty.GAP -> applyPropImp(CssProperty.GAP, imp) { gap = entry.lengthVal }
                CssProperty.ROW_GAP -> applyPropImp(CssProperty.ROW_GAP, imp) { rowGap = entry.lengthVal }
                CssProperty.COLUMN_GAP -> applyPropImp(CssProperty.COLUMN_GAP, imp) { columnGap = entry.lengthVal }
                CssProperty.OVERFLOW -> applyPropImp(CssProperty.OVERFLOW, imp) {
                    overflow = OverflowBehavior.entries.getOrNull(entry.enumOrdinal)
                }
                CssProperty.OVERFLOW_X -> applyPropImp(CssProperty.OVERFLOW_X, imp) {
                    overflowX = OverflowBehavior.entries.getOrNull(entry.enumOrdinal)
                }
                CssProperty.OVERFLOW_Y -> applyPropImp(CssProperty.OVERFLOW_Y, imp) {
                    overflowY = OverflowBehavior.entries.getOrNull(entry.enumOrdinal)
                }
                CssProperty.CURSOR -> {
                    val cursorEnum = CssCursor.entries.getOrNull(entry.enumOrdinal)
                    if (cursorEnum != null) {
                        applyPropImp(CssProperty.CURSOR, imp) { cursor = cursorEnum }
                    }
                }
                CssProperty.POINTER_EVENTS -> applyPropImp(CssProperty.POINTER_EVENTS, imp) {
                    pointerEvents = CssPointerEvents.entries.getOrNull(entry.enumOrdinal)
                }
                CssProperty.USER_SELECT -> applyPropImp(CssProperty.USER_SELECT, imp) {
                    userSelect = CssUserSelect.entries.getOrNull(entry.enumOrdinal)
                }
                CssProperty.OBJECT_FIT -> applyPropImp(CssProperty.OBJECT_FIT, imp) {
                    objectFit = ObjectFit.entries.getOrNull(entry.enumOrdinal)
                }
                CssProperty.ASPECT_RATIO -> {
                    if (entry.floatVal > 0f) {
                        applyPropImp(CssProperty.ASPECT_RATIO, imp) {
                            aspectRatio = CssAspectRatio.of(entry.floatVal, 1f)
                        }
                    }
                }
                CssProperty.Z_INDEX -> applyPropImp(CssProperty.Z_INDEX, imp) { zIndex = entry.intVal }
                CssProperty.TRANSFORM -> applyPropImp(CssProperty.TRANSFORM, imp) { transform = entry.transformVal }
                CssProperty.TRANSITION -> applyPropImp(CssProperty.TRANSITION, imp) { transitions = entry.transitionsVal }
                CssProperty.TRANSITION_PROPERTY -> applyPropImp(CssProperty.TRANSITION_PROPERTY, imp) {
                    transitionProperties = entry.stringVal?.let { raw ->
                        CssAnimationSpec.splitCommaTokens(raw).mapNotNull { CssTransitionProperty.parse(it) }.takeIf { it.isNotEmpty() }
                    }
                }
                CssProperty.TRANSITION_DURATION -> applyPropImp(CssProperty.TRANSITION_DURATION, imp) {
                    transitionDurations = entry.lengthVal?.let(::listOf)
                        ?: entry.stringVal?.split(',')?.mapNotNull { CssLength.parseTime(it.trim()) }?.takeIf { it.isNotEmpty() }
                }
                CssProperty.TRANSITION_TIMING_FUNCTION -> applyPropImp(CssProperty.TRANSITION_TIMING_FUNCTION, imp) {
                    transitionTimingFunctions = entry.stringVal?.let { raw ->
                        CssAnimationSpec.splitCommaTokens(raw).map { CssTimingFunction.parse(it) }.takeIf { it.isNotEmpty() }
                    }
                }
                CssProperty.TRANSITION_DELAY -> applyPropImp(CssProperty.TRANSITION_DELAY, imp) {
                    transitionDelays = entry.lengthVal?.let(::listOf)
                        ?: entry.stringVal?.split(',')?.mapNotNull { CssLength.parseTime(it.trim()) }?.takeIf { it.isNotEmpty() }
                }
                CssProperty.ANIMATION -> applyPropImp(CssProperty.ANIMATION, imp) {
                    animations = entry.animationsVal ?: CssAnimationSpec.parseList(entry.stringVal).takeIf { it.isNotEmpty() }
                }
                CssProperty.ANIMATION_NAME -> applyPropImp(CssProperty.ANIMATION_NAME, imp) {
                    animationNames = entry.stringVal?.split(',')?.map { it.trim() }?.filter { it.isNotEmpty() }?.takeIf { it.isNotEmpty() }
                }
                CssProperty.ANIMATION_DURATION -> applyPropImp(CssProperty.ANIMATION_DURATION, imp) {
                    animationDurations = entry.lengthVal?.let(::listOf)
                        ?: entry.stringVal?.split(',')?.mapNotNull { CssLength.parse(it.trim()) }?.takeIf { it.isNotEmpty() }
                }
                CssProperty.ANIMATION_TIMING_FUNCTION -> applyPropImp(CssProperty.ANIMATION_TIMING_FUNCTION, imp) {
                    animationTimingFunctions = entry.stringVal?.let { raw ->
                        CssAnimationSpec.splitCommaTokens(raw).map { CssTimingFunction.parse(it) }.takeIf { it.isNotEmpty() }
                    }
                }
                CssProperty.ANIMATION_DELAY -> applyPropImp(CssProperty.ANIMATION_DELAY, imp) {
                    animationDelays = entry.lengthVal?.let(::listOf)
                        ?: entry.stringVal?.split(',')?.mapNotNull { CssLength.parse(it.trim()) }?.takeIf { it.isNotEmpty() }
                }
                CssProperty.ANIMATION_ITERATION_COUNT -> applyPropImp(CssProperty.ANIMATION_ITERATION_COUNT, imp) {
                    animationIterationCounts = entry.stringVal?.split(',')?.mapNotNull { CssIterationCount.parse(it) }?.takeIf { it.isNotEmpty() }
                }
                CssProperty.ANIMATION_DIRECTION -> applyPropImp(CssProperty.ANIMATION_DIRECTION, imp) {
                    animationDirections = entry.stringVal?.split(',')?.mapNotNull { CssAnimationDirection.fromCss(it) }?.takeIf { it.isNotEmpty() }
                }
                CssProperty.ANIMATION_FILL_MODE -> applyPropImp(CssProperty.ANIMATION_FILL_MODE, imp) {
                    animationFillModes = entry.stringVal?.split(',')?.mapNotNull { CssAnimationFillMode.fromCss(it) }?.takeIf { it.isNotEmpty() }
                }
                CssProperty.ANIMATION_PLAY_STATE -> applyPropImp(CssProperty.ANIMATION_PLAY_STATE, imp) {
                    animationPlayStates = entry.stringVal?.split(',')?.mapNotNull { CssAnimationPlayState.fromCss(it) }?.takeIf { it.isNotEmpty() }
                }
                CssProperty.FILTER -> applyPropImp(CssProperty.FILTER, imp) { filter = entry.filterVal }
                CssProperty.BACKDROP_FILTER -> applyPropImp(CssProperty.BACKDROP_FILTER, imp) { backdropFilter = entry.filterVal }
                else -> Unit
            }
        }
    }

    /**
     * Converts a raw [CssRule] whose [CssRule.compiledStyle] is `null` into a typed [ComponentStyle]
     * using public [CssStyleSheet.parseInlineStyle] without accessing `:common` internals.
     */
    fun componentStyleFromRule(rule: CssRule, @Suppress("UNUSED_PARAMETER") isDarkTheme: Boolean = false): ComponentStyle {
        rule.compiledStyle?.let { return it }
        if (rule.declarations.isEmpty()) return ComponentStyle()

        val importantProps = LinkedHashSet<CssProperty>()
        val cleanCss = buildString {
            for ((rawKey, rawVal) in rule.declarations) {
                val key = rawKey.trim()
                if (key.isEmpty()) continue
                val isImp = IMPORTANT_SUFFIX_REGEX.containsMatchIn(rawVal)
                if (isImp) {
                    CssProperty.fromCssName(key)?.let { importantProps.add(it) }
                }
                val cleanVal = rawVal.replace(IMPORTANT_SUFFIX_REGEX, "").trim()
                append(key).append(':').append(cleanVal).append(';')
            }
        }
        if (cleanCss.isEmpty()) return ComponentStyle()

        val parsed = CssStyleSheet.parseInlineStyle(cleanCss)
        val hasOpacity = rule.declarations.keys.any { it.trim().equals("opacity", ignoreCase = true) }
        val style = ComponentStyle()
        style.update {
            parsed.backgroundColor?.let { backgroundColor = it }
            parsed.backgroundImage?.let { backgroundImage = it }
            parsed.backgroundSize?.let { backgroundSize = it }
            parsed.backgroundPosition?.let { backgroundPosition = it }
            parsed.backgroundRepeat?.let { backgroundRepeat = it }
            parsed.backgroundAttachment?.let { backgroundAttachment = it }
            parsed.backgroundClip?.let { backgroundClip = it }
            parsed.backgroundOrigin?.let { backgroundOrigin = it }
            parsed.textColor?.let { color = it }
            parsed.accentColor?.let { accentColor = it }
            if (hasOpacity) opacity = parsed.opacity
            parsed.display?.let { display = it }
            parsed.visibility?.let { visibility = it }
            parsed.position?.let { position = it }
            parsed.top?.let { top = it }
            parsed.right?.let { right = it }
            parsed.bottom?.let { bottom = it }
            parsed.left?.let { left = it }
            parsed.width?.let { width = it }
            parsed.height?.let { height = it }
            parsed.minWidth?.let { minWidth = it }
            parsed.minHeight?.let { minHeight = it }
            parsed.maxWidth?.let { maxWidth = it }
            parsed.maxHeight?.let { maxHeight = it }
            parsed.margin?.let { margin = it }
            parsed.marginTop?.let { marginTop = it }
            parsed.marginRight?.let { marginRight = it }
            parsed.marginBottom?.let { marginBottom = it }
            parsed.marginLeft?.let { marginLeft = it }
            parsed.padding?.let { padding = it }
            parsed.paddingTop?.let { paddingTop = it }
            parsed.paddingRight?.let { paddingRight = it }
            parsed.paddingBottom?.let { paddingBottom = it }
            parsed.paddingLeft?.let { paddingLeft = it }
            parsed.boxSizing?.let { boxSizing = it }
            parsed.floatSide?.let { floatSide = it }
            parsed.clearSide?.let { clearSide = it }
            parsed.borderWidth?.let { borderWidth = it }
            parsed.borderTopWidth?.let { borderTopWidth = it }
            parsed.borderRightWidth?.let { borderRightWidth = it }
            parsed.borderBottomWidth?.let { borderBottomWidth = it }
            parsed.borderLeftWidth?.let { borderLeftWidth = it }
            parsed.borderStyle?.let { borderStyle = it }
            parsed.borderTopStyle?.let { borderTopStyle = it }
            parsed.borderRightStyle?.let { borderRightStyle = it }
            parsed.borderBottomStyle?.let { borderBottomStyle = it }
            parsed.borderLeftStyle?.let { borderLeftStyle = it }
            parsed.borderColor?.let { borderColor = it }
            parsed.borderTopColor?.let { borderTopColor = it }
            parsed.borderRightColor?.let { borderRightColor = it }
            parsed.borderBottomColor?.let { borderBottomColor = it }
            parsed.borderLeftColor?.let { borderLeftColor = it }
            parsed.borderRadius?.let { borderRadius = it }
            parsed.outlineWidth?.let { outlineWidth = it }
            parsed.outlineStyle?.let { outlineStyle = it }
            parsed.outlineColor?.let { outlineColor = it }
            parsed.outlineOffset?.let { outlineOffset = it }
            parsed.focusRingColor?.let { focusRingColor = it }
            parsed.focusRingWidth?.let { focusRingWidth = it }
            parsed.boxShadow?.let { boxShadow = it }
            parsed.textShadow?.let { textShadow = it }
            parsed.fontFamily?.let { fontFamily = it }
            parsed.fontSize?.let { fontSize = it }
            parsed.fontWeight?.let { fontWeight = it }
            parsed.fontWeightNumeric?.let { fontWeightNumeric = it }
            parsed.fontStyle?.let { fontStyle = it }
            parsed.lineHeight?.let { lineHeight = it }
            parsed.letterSpacing?.let { letterSpacing = it }
            parsed.textAlign?.let { textAlign = it }
            parsed.textDecoration?.let { textDecoration = it }
            parsed.textTransform?.let { textTransform = it }
            parsed.textOverflow?.let { textOverflow = it }
            parsed.whiteSpace?.let { whiteSpace = it }
            parsed.wordBreak?.let { wordBreak = it }
            parsed.verticalAlign?.let { verticalAlign = it }
            parsed.textIndent?.let { textIndent = it }
            parsed.flexDirection?.let { flexDirection = it }
            parsed.flexWrap?.let { flexWrap = it }
            parsed.justifyContent?.let { justifyContent = it }
            parsed.alignItems?.let { alignItems = it }
            parsed.alignSelf?.let { alignSelf = it }
            parsed.alignContent?.let { alignContent = it }
            parsed.flexGrow?.let { flexGrow = it }
            parsed.flexShrink?.let { flexShrink = it }
            parsed.flexBasis?.let { flexBasis = it }
            parsed.order?.let { order = it }
            parsed.gap?.let { gap = it }
            parsed.rowGap?.let { rowGap = it }
            parsed.columnGap?.let { columnGap = it }
            parsed.gridTemplateColumns?.let { gridTemplateColumns = it }
            parsed.gridTemplateRows?.let { gridTemplateRows = it }
            parsed.gridTemplateAreas?.let { gridTemplateAreas = it }
            parsed.gridArea?.let { gridArea = it }
            parsed.gridColumn?.let { gridColumn = it }
            parsed.gridColumnStart?.let { gridColumnStart = it }
            parsed.gridColumnEnd?.let { gridColumnEnd = it }
            parsed.gridRow?.let { gridRow = it }
            parsed.gridRowStart?.let { gridRowStart = it }
            parsed.gridRowEnd?.let { gridRowEnd = it }
            parsed.gridAutoFlow?.let { gridAutoFlow = it }
            parsed.gridAutoRows?.let { gridAutoRows = it }
            parsed.gridAutoColumns?.let { gridAutoColumns = it }
            parsed.justifyItems?.let { justifyItems = it }
            parsed.justifySelf?.let { justifySelf = it }
            parsed.overflow?.let { overflow = it }
            parsed.overflowX?.let { overflowX = it }
            parsed.overflowY?.let { overflowY = it }
            parsed.cursor?.let { cursor = it }
            parsed.pointerEvents?.let { pointerEvents = it }
            parsed.userSelect?.let { userSelect = it }
            parsed.objectFit?.let { objectFit = it }
            parsed.aspectRatio?.let { aspectRatio = it }
            parsed.zIndex?.let { zIndex = it }
            parsed.transform?.let { transform = it }
            parsed.transformOrigin?.let { transformOrigin = it }
            parsed.transitions?.let { transitions = it }
            parsed.transitionProperties?.let { transitionProperties = it }
            parsed.transitionDurations?.let { transitionDurations = it }
            parsed.transitionTimingFunctions?.let { transitionTimingFunctions = it }
            parsed.transitionDelays?.let { transitionDelays = it }
            parsed.animations?.let { animations = it }
            parsed.animationNames?.let { animationNames = it }
            parsed.animationDurations?.let { animationDurations = it }
            parsed.animationTimingFunctions?.let { animationTimingFunctions = it }
            parsed.animationDelays?.let { animationDelays = it }
            parsed.animationIterationCounts?.let { animationIterationCounts = it }
            parsed.animationDirections?.let { animationDirections = it }
            parsed.animationFillModes?.let { animationFillModes = it }
            parsed.animationPlayStates?.let { animationPlayStates = it }
            parsed.filter?.let { filter = it }
            parsed.backdropFilter?.let { backdropFilter = it }
            parsed.listStyleType?.let { listStyleType = it }
            parsed.content?.let { content = it }
            parsed.borderCollapse?.let { borderCollapse = it }
            parsed.borderSpacing?.let { borderSpacing = it }
            for ((k, v) in parsed.customProperties) {
                setCustomProperty(k, v)
            }
            for ((rawKey, rawVal) in rule.declarations) {
                val trimmedKey = rawKey.trim()
                if (trimmedKey.startsWith("--") && !parsed.customProperties.containsKey(trimmedKey)) {
                    val cleanVal = rawVal.replace(IMPORTANT_SUFFIX_REGEX, "").trim()
                    if (cleanVal.isNotEmpty()) {
                        setCustomProperty(trimmedKey, CssCustomPropertyValue.RawTokens(cleanVal))
                    }
                }
            }
            for (impProp in importantProps) {
                markImportant(impProp, true)
            }
        }
        return style
    }

    fun applySingleProperty(
        property: CssProperty,
        current: ComputedStyle,
        sheetBase: ComputedStyle?,
        componentStyle: ComponentStyle
    ): ComputedStyle = componentStyle.applySinglePropertyToComputed(property, current, sheetBase)

    fun buildComputedStyleFromRules(rules: List<BlinkCompiledRule>): ComputedStyle {
        if (rules.isEmpty()) return ComputedStyle.EMPTY

        val baseRules = ArrayList<BlinkCompiledRule>(rules.size)
        var hoverRules: ArrayList<BlinkCompiledRule>? = null
        var focusRules: ArrayList<BlinkCompiledRule>? = null
        var activeRules: ArrayList<BlinkCompiledRule>? = null
        var disabledRules: ArrayList<BlinkCompiledRule>? = null
        var checkedRules: ArrayList<BlinkCompiledRule>? = null

        for (rule in rules) {
            val mask = rule.subjectPseudoMask
            when {
                mask == 0 || mask == BlinkSelectorAtom.PSEUDO_ENABLED -> baseRules.add(rule)
                (mask and BlinkSelectorAtom.PSEUDO_HOVER) != 0 ->
                    (hoverRules ?: ArrayList<BlinkCompiledRule>(4).also { hoverRules = it }).add(rule)
                (mask and BlinkSelectorAtom.PSEUDO_FOCUS) != 0 ->
                    (focusRules ?: ArrayList<BlinkCompiledRule>(4).also { focusRules = it }).add(rule)
                (mask and BlinkSelectorAtom.PSEUDO_ACTIVE) != 0 ->
                    (activeRules ?: ArrayList<BlinkCompiledRule>(4).also { activeRules = it }).add(rule)
                (mask and BlinkSelectorAtom.PSEUDO_DISABLED) != 0 ->
                    (disabledRules ?: ArrayList<BlinkCompiledRule>(4).also { disabledRules = it }).add(rule)
                (mask and BlinkSelectorAtom.PSEUDO_CHECKED) != 0 ->
                    (checkedRules ?: ArrayList<BlinkCompiledRule>(4).also { checkedRules = it }).add(rule)
            }
        }

        var baseComputed = ComputedStyle.EMPTY
        for (r in baseRules) {
            baseComputed = r.style.toComputedStyle(baseComputed)
        }

        fun resolvePseudoList(pseudoRules: List<BlinkCompiledRule>?): ComputedStyle? {
            if (pseudoRules.isNullOrEmpty()) return null
            var acc = ComputedStyle.EMPTY
            for (r in pseudoRules) {
                acc = r.style.toComputedStyle(acc)
            }
            return acc
        }

        val resolvedHover = resolvePseudoList(hoverRules)
        val resolvedFocus = resolvePseudoList(focusRules)
        val resolvedActive = resolvePseudoList(activeRules)
        val resolvedDisabled = resolvePseudoList(disabledRules)
        val resolvedChecked = resolvePseudoList(checkedRules)

        if (resolvedHover == null && resolvedFocus == null && resolvedActive == null &&
            resolvedDisabled == null && resolvedChecked == null
        ) {
            return baseComputed
        }

        return baseComputed.copy(
            hoverStyle = resolvedHover,
            focusStyle = resolvedFocus,
            activeStyle = resolvedActive,
            disabledStyle = resolvedDisabled,
            checkedStyle = resolvedChecked
        )
    }
}
