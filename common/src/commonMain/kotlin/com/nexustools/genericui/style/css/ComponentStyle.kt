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
 * Strongly-typed CSS style object attached to every component (`component.style`).
 *
 * Uses 192-bit bitmasks (`activeBitmaskLow`/`activeBitmaskHigh`/`activeBitmaskExt` and
 * `importantBitmaskLow`/`importantBitmaskHigh`/`importantBitmaskExt`) indexed by [CssProperty.ordinal]
 * with zero raw CSS strings, zero Java getter/setter duplicates, and zero unit-locked helpers.
 */
class ComponentStyle(
    internal var onChange: (() -> Unit)? = null,
    internal var onPropertyChange: ((CssProperty) -> Unit)? = null
) {

    private var activeBitmaskLow: Long = 0L
    private var activeBitmaskHigh: Long = 0L
    private var activeBitmaskExt: Long = 0L
    private var importantBitmaskLow: Long = 0L
    private var importantBitmaskHigh: Long = 0L
    private var importantBitmaskExt: Long = 0L
    private var defaultImportantScope: Boolean = false
    private var suppressInternalNotifications: Boolean = false
    private var lastMarkedProperty: CssProperty? = null

    val activeBitmaskLowValue: Long get() = activeBitmaskLow
    val activeBitmaskHighValue: Long get() = activeBitmaskHigh
    val activeBitmaskExtValue: Long get() = activeBitmaskExt
    val importantBitmaskLowValue: Long get() = importantBitmaskLow
    val importantBitmaskHighValue: Long get() = importantBitmaskHigh
    val importantBitmaskExtValue: Long get() = importantBitmaskExt

    // --- 1. Background & Color ---
    private var _backgroundColor: RgbaColor? = null
    private var _backgroundImage: CssBackgroundImage? = null
    private var _backgroundSize: CssBackgroundSize? = null
    private var _backgroundPosition: CssBackgroundPosition? = null
    private var _backgroundRepeat: CssBackgroundRepeat? = null
    private var _backgroundAttachment: CssBackgroundAttachment? = null
    private var _backgroundClip: CssBackgroundClip? = null
    private var _backgroundOrigin: CssBackgroundOrigin? = null
    private var _color: RgbaColor? = null
    private var _accentColor: RgbaColor? = null
    private var _opacity: Float? = null

    // --- 2. Box Model, Sizing, & Positioning ---
    private var _display: CssDisplay? = null
    private var _visibility: CssVisibility? = null
    private var _position: CssPosition? = null
    private var _top: CssLength? = null
    private var _right: CssLength? = null
    private var _bottom: CssLength? = null
    private var _left: CssLength? = null
    private var _width: CssLength? = null
    private var _height: CssLength? = null
    private var _minWidth: CssLength? = null
    private var _minHeight: CssLength? = null
    private var _maxWidth: CssLength? = null
    private var _maxHeight: CssLength? = null
    private var _margin: CssEdgeLengths? = null
    private var _marginTop: CssLength? = null
    private var _marginRight: CssLength? = null
    private var _marginBottom: CssLength? = null
    private var _marginLeft: CssLength? = null
    private var _padding: CssEdgeLengths? = null
    private var _paddingTop: CssLength? = null
    private var _paddingRight: CssLength? = null
    private var _paddingBottom: CssLength? = null
    private var _paddingLeft: CssLength? = null
    private var _boxSizing: CssBoxSizing? = null
    private var _floatSide: CssFloat? = null
    private var _clearSide: CssClear? = null

    // --- 3. Borders, Corner Radii, Outlines, & Shadows ---
    private var _borderWidth: CssEdgeLengths? = null
    private var _borderTopWidth: CssLength? = null
    private var _borderRightWidth: CssLength? = null
    private var _borderBottomWidth: CssLength? = null
    private var _borderLeftWidth: CssLength? = null
    private var _borderStyle: CssBorderStyle? = null
    private var _borderTopStyle: CssBorderStyle? = null
    private var _borderRightStyle: CssBorderStyle? = null
    private var _borderBottomStyle: CssBorderStyle? = null
    private var _borderLeftStyle: CssBorderStyle? = null
    private var _borderColor: RgbaColor? = null
    private var _borderTopColor: RgbaColor? = null
    private var _borderRightColor: RgbaColor? = null
    private var _borderBottomColor: RgbaColor? = null
    private var _borderLeftColor: RgbaColor? = null
    private var _borderRadius: CssCornerRadii? = null
    private var _outlineWidth: CssLength? = null
    private var _outlineStyle: CssBorderStyle? = null
    private var _outlineColor: RgbaColor? = null
    private var _outlineOffset: CssLength? = null
    private var _focusRingColor: RgbaColor? = null
    private var _focusRingWidth: CssLength? = null
    private var _boxShadow: CssShadowList? = null
    private var _textShadow: CssShadowList? = null

    // --- 4. Typography ---
    private var _fontFamily: CssFontFamily? = null
    private var _fontSize: CssLength? = null
    private var _fontWeight: FontWeight? = null
    private var _fontWeightNumericOverride: Int? = null
    private var _fontStyle: CssFontStyle? = null
    private var _lineHeight: CssLength? = null
    private var _letterSpacing: CssLength? = null
    private var _textAlign: TextAlignment? = null
    private var _textDecoration: CssTextDecoration? = null
    private var _textTransform: TextTransform? = null
    private var _textOverflow: TextOverflow? = null
    private var _whiteSpace: CssWhiteSpace? = null
    private var _wordBreak: CssWordBreak? = null
    private var _verticalAlign: CssVerticalAlign? = null
    private var _textIndent: CssLength? = null

    // --- 5. Flexbox & Grid Alignment ---
    private var _flexDirection: FlexDirection? = null
    private var _flexWrap: FlexWrap? = null
    private var _justifyContent: JustifyContent? = null
    private var _alignItems: AlignItems? = null
    private var _alignSelf: AlignSelf? = null
    private var _alignContent: CssAlignContent? = null
    private var _flexGrow: Float? = null
    private var _flexShrink: Float? = null
    private var _flexBasis: CssLength? = null
    private var _order: Int? = null
    private var _gap: CssLength? = null
    private var _rowGap: CssLength? = null
    private var _columnGap: CssLength? = null
    private var _gridTemplateColumns: CssGridTrackList? = null
    private var _gridTemplateRows: CssGridTrackList? = null
    private var _gridTemplateAreas: CssGridTemplateAreas? = null
    private var _gridArea: CssGridArea? = null
    private var _gridColumn: CssGridPlacement? = null
    private var _gridColumnStart: CssGridLine? = null
    private var _gridColumnEnd: CssGridLine? = null
    private var _gridRow: CssGridPlacement? = null
    private var _gridRowStart: CssGridLine? = null
    private var _gridRowEnd: CssGridLine? = null
    private var _gridAutoFlow: CssGridAutoFlow? = null
    private var _gridAutoRows: CssGridTrackList? = null
    private var _gridAutoColumns: CssGridTrackList? = null
    private var _justifyItems: CssJustifyItems? = null
    private var _justifySelf: CssJustifySelf? = null

    // --- 6. Overflow, Interaction, Cursor, Media Fit, Transform, Transition, Animation, & Filter ---
    private var _overflow: OverflowBehavior? = null
    private var _overflowX: OverflowBehavior? = null
    private var _overflowY: OverflowBehavior? = null
    private var _cursor: CssCursorValue? = null
    private var _pointerEvents: CssPointerEvents? = null
    private var _userSelect: CssUserSelect? = null
    private var _objectFit: ObjectFit? = null
    private var _aspectRatio: CssAspectRatio? = null
    private var _zIndex: Int? = null
    private var _transform: CssTransform? = null
    private var _transformOrigin: CssBackgroundPosition? = null
    private var _transitions: List<CssTransitionSpec>? = null
    private var _transitionProperties: List<CssTransitionProperty>? = null
    private var _transitionDurations: List<CssLength>? = null
    private var _transitionTimingFunctions: List<CssTimingFunction>? = null
    private var _transitionDelays: List<CssLength>? = null
    private var _animations: List<CssAnimationSpec>? = null
    private var _animationNames: List<String>? = null
    private var _animationDurations: List<CssLength>? = null
    private var _animationTimingFunctions: List<CssTimingFunction>? = null
    private var _animationDelays: List<CssLength>? = null
    private var _animationIterationCounts: List<CssIterationCount>? = null
    private var _animationDirections: List<CssAnimationDirection>? = null
    private var _animationFillModes: List<CssAnimationFillMode>? = null
    private var _animationPlayStates: List<CssAnimationPlayState>? = null
    private var _filter: CssFilter? = null
    private var _backdropFilter: CssFilter? = null
    private var _listStyleType: CssListStyleType? = null
    private var _content: CssContentValue? = null
    private var _borderCollapse: CssBorderCollapse? = null
    private var _borderSpacing: CssLength? = null
    private var _customProperties: LinkedHashMap<String, CssCustomPropertyValue>? = null

    private fun setActiveBit(property: CssProperty, present: Boolean) {
        val ord = property.ordinal
        when {
            ord < 64 -> {
                val mask = 1L shl ord
                activeBitmaskLow = if (present) activeBitmaskLow or mask else activeBitmaskLow and mask.inv()
            }
            ord < 128 -> {
                val mask = 1L shl (ord - 64)
                activeBitmaskHigh = if (present) activeBitmaskHigh or mask else activeBitmaskHigh and mask.inv()
            }
            else -> {
                val mask = 1L shl (ord - 128)
                activeBitmaskExt = if (present) activeBitmaskExt or mask else activeBitmaskExt and mask.inv()
            }
        }
    }

    private fun setImportantBit(property: CssProperty, important: Boolean) {
        val ord = property.ordinal
        when {
            ord < 64 -> {
                val mask = 1L shl ord
                importantBitmaskLow = if (important) importantBitmaskLow or mask else importantBitmaskLow and mask.inv()
            }
            ord < 128 -> {
                val mask = 1L shl (ord - 64)
                importantBitmaskHigh = if (important) importantBitmaskHigh or mask else importantBitmaskHigh and mask.inv()
            }
            else -> {
                val mask = 1L shl (ord - 128)
                importantBitmaskExt = if (important) importantBitmaskExt or mask else importantBitmaskExt and mask.inv()
            }
        }
    }

    private fun markProperty(property: CssProperty, present: Boolean, important: Boolean = false) {
        setActiveBit(property, present)
        setImportantBit(property, present && (important || defaultImportantScope))
        lastMarkedProperty = property
    }

    private fun isUnchangedProperty(
        property: CssProperty,
        present: Boolean,
        valuesEqual: Boolean
    ): Boolean = valuesEqual &&
        hasProperty(property) == present &&
        isImportant(property) == (present && defaultImportantScope)

    private inline fun <T> assignProp(
        property: CssProperty,
        current: T?,
        next: T?,
        dedup: Boolean = false,
        store: (T?) -> Unit
    ) {
        if (dedup && isUnchangedProperty(property, next != null, current == next)) return
        store(next)
        markProperty(property, next != null)
        notifyChanged()
    }

    private fun notifyChanged() {
        val changedProp = lastMarkedProperty
        lastMarkedProperty = null
        if (suppressInternalNotifications) return
        if (changedProp != null && onPropertyChange != null) {
            onPropertyChange?.invoke(changedProp)
        } else {
            onChange?.invoke()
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

    /**
     * Checks whether [property] is currently marked `!important`.
     */
    fun isImportant(property: CssProperty): Boolean {
        val ord = property.ordinal
        return when {
            ord < 64 -> (importantBitmaskLow and (1L shl ord)) != 0L
            ord < 128 -> (importantBitmaskHigh and (1L shl (ord - 64))) != 0L
            else -> (importantBitmaskExt and (1L shl (ord - 128))) != 0L
        }
    }

    /**
     * Explicitly marks or unmarks [property] as `!important`.
     */
    fun markImportant(property: CssProperty, important: Boolean = true) {
        if (isImportant(property) == important) return
        setImportantBit(property, important)
        if (!suppressInternalNotifications) {
            if (onPropertyChange != null) {
                onPropertyChange?.invoke(property)
            } else {
                onChange?.invoke()
            }
        }
    }

    /**
     * Runs [block] where every property set inside the block is automatically marked `!important`.
     */
    fun important(block: ComponentStyle.() -> Unit): ComponentStyle {
        val prev = defaultImportantScope
        val prevSuppress = suppressInternalNotifications
        defaultImportantScope = true
        suppressInternalNotifications = true
        try {
            this.block()
        } finally {
            defaultImportantScope = prev
            suppressInternalNotifications = prevSuppress
            lastMarkedProperty = null
        }
        if (!suppressInternalNotifications) {
            onChange?.invoke()
        }
        return this
    }

    /**
     * Mutates multiple properties in a single batch and notifies listeners once.
     */
    fun update(block: ComponentStyle.() -> Unit): ComponentStyle {
        val prevSuppress = suppressInternalNotifications
        suppressInternalNotifications = true
        try {
            this.block()
        } finally {
            suppressInternalNotifications = prevSuppress
            lastMarkedProperty = null
        }
        if (!suppressInternalNotifications) {
            onChange?.invoke()
        }
        return this
    }

    // -------------------------------------------------------------------------
    // 1. Background & Color
    // -------------------------------------------------------------------------

    var backgroundColor: RgbaColor?
        get() = _backgroundColor
        set(value) = assignProp(CssProperty.BACKGROUND_COLOR, _backgroundColor, value, dedup = true) { _backgroundColor = it }

    var backgroundImage: CssBackgroundImage?
        get() = _backgroundImage
        set(value) = assignProp(CssProperty.BACKGROUND_IMAGE, _backgroundImage, value) { _backgroundImage = it }

    var backgroundSize: CssBackgroundSize?
        get() = _backgroundSize
        set(value) = assignProp(CssProperty.BACKGROUND_SIZE, _backgroundSize, value) { _backgroundSize = it }

    var backgroundPosition: CssBackgroundPosition?
        get() = _backgroundPosition
        set(value) = assignProp(CssProperty.BACKGROUND_POSITION, _backgroundPosition, value) { _backgroundPosition = it }

    var backgroundRepeat: CssBackgroundRepeat?
        get() = _backgroundRepeat
        set(value) = assignProp(CssProperty.BACKGROUND_REPEAT, _backgroundRepeat, value) { _backgroundRepeat = it }

    var backgroundAttachment: CssBackgroundAttachment?
        get() = _backgroundAttachment
        set(value) = assignProp(CssProperty.BACKGROUND_ATTACHMENT, _backgroundAttachment, value) { _backgroundAttachment = it }

    var backgroundClip: CssBackgroundClip?
        get() = _backgroundClip
        set(value) = assignProp(CssProperty.BACKGROUND_CLIP, _backgroundClip, value) { _backgroundClip = it }

    var backgroundOrigin: CssBackgroundOrigin?
        get() = _backgroundOrigin
        set(value) = assignProp(CssProperty.BACKGROUND_ORIGIN, _backgroundOrigin, value) { _backgroundOrigin = it }

    var color: RgbaColor?
        get() = _color
        set(value) = assignProp(CssProperty.COLOR, _color, value, dedup = true) { _color = it }

    var accentColor: RgbaColor?
        get() = _accentColor
        set(value) = assignProp(CssProperty.ACCENT_COLOR, _accentColor, value) { _accentColor = it }

    var opacity: Float?
        get() = _opacity
        set(value) = assignProp(CssProperty.OPACITY, _opacity, value?.coerceIn(0f, 1f), dedup = true) { _opacity = it }

    // -------------------------------------------------------------------------
    // 2. Box Model, Sizing, & Positioning
    // -------------------------------------------------------------------------

    var display: CssDisplay?
        get() = _display
        set(value) = assignProp(CssProperty.DISPLAY, _display, value, dedup = true) { _display = it }

    var visibility: CssVisibility?
        get() = _visibility
        set(value) = assignProp(CssProperty.VISIBILITY, _visibility, value, dedup = true) { _visibility = it }

    var position: CssPosition?
        get() = _position
        set(value) = assignProp(CssProperty.POSITION, _position, value, dedup = true) { _position = it }

    var top: CssLength?
        get() = _top
        set(value) = assignProp(CssProperty.TOP, _top, value, dedup = true) { _top = it }

    var right: CssLength?
        get() = _right
        set(value) = assignProp(CssProperty.RIGHT, _right, value, dedup = true) { _right = it }

    var bottom: CssLength?
        get() = _bottom
        set(value) = assignProp(CssProperty.BOTTOM, _bottom, value, dedup = true) { _bottom = it }

    var left: CssLength?
        get() = _left
        set(value) = assignProp(CssProperty.LEFT, _left, value, dedup = true) { _left = it }

    var width: CssLength?
        get() = _width
        set(value) = assignProp(CssProperty.WIDTH, _width, value, dedup = true) { _width = it }

    var height: CssLength?
        get() = _height
        set(value) = assignProp(CssProperty.HEIGHT, _height, value, dedup = true) { _height = it }

    var minWidth: CssLength?
        get() = _minWidth
        set(value) = assignProp(CssProperty.MIN_WIDTH, _minWidth, value, dedup = true) { _minWidth = it }

    var minHeight: CssLength?
        get() = _minHeight
        set(value) = assignProp(CssProperty.MIN_HEIGHT, _minHeight, value, dedup = true) { _minHeight = it }

    var maxWidth: CssLength?
        get() = _maxWidth
        set(value) = assignProp(CssProperty.MAX_WIDTH, _maxWidth, value, dedup = true) { _maxWidth = it }

    var maxHeight: CssLength?
        get() = _maxHeight
        set(value) = assignProp(CssProperty.MAX_HEIGHT, _maxHeight, value, dedup = true) { _maxHeight = it }

    var margin: CssEdgeLengths?
        get() = _margin
        set(value) = assignProp(CssProperty.MARGIN, _margin, value) { _margin = it }

    var marginTop: CssLength?
        get() = _marginTop
        set(value) = assignProp(CssProperty.MARGIN_TOP, _marginTop, value) { _marginTop = it }

    var marginRight: CssLength?
        get() = _marginRight
        set(value) = assignProp(CssProperty.MARGIN_RIGHT, _marginRight, value) { _marginRight = it }

    var marginBottom: CssLength?
        get() = _marginBottom
        set(value) = assignProp(CssProperty.MARGIN_BOTTOM, _marginBottom, value) { _marginBottom = it }

    var marginLeft: CssLength?
        get() = _marginLeft
        set(value) = assignProp(CssProperty.MARGIN_LEFT, _marginLeft, value) { _marginLeft = it }

    var padding: CssEdgeLengths?
        get() = _padding
        set(value) = assignProp(CssProperty.PADDING, _padding, value) { _padding = it }

    var paddingTop: CssLength?
        get() = _paddingTop
        set(value) = assignProp(CssProperty.PADDING_TOP, _paddingTop, value) { _paddingTop = it }

    var paddingRight: CssLength?
        get() = _paddingRight
        set(value) = assignProp(CssProperty.PADDING_RIGHT, _paddingRight, value) { _paddingRight = it }

    var paddingBottom: CssLength?
        get() = _paddingBottom
        set(value) = assignProp(CssProperty.PADDING_BOTTOM, _paddingBottom, value) { _paddingBottom = it }

    var paddingLeft: CssLength?
        get() = _paddingLeft
        set(value) = assignProp(CssProperty.PADDING_LEFT, _paddingLeft, value) { _paddingLeft = it }

    var boxSizing: CssBoxSizing?
        get() = _boxSizing
        set(value) = assignProp(CssProperty.BOX_SIZING, _boxSizing, value) { _boxSizing = it }

    var floatSide: CssFloat?
        get() = _floatSide
        set(value) = assignProp(CssProperty.FLOAT, _floatSide, value) { _floatSide = it }

    var clearSide: CssClear?
        get() = _clearSide
        set(value) = assignProp(CssProperty.CLEAR, _clearSide, value) { _clearSide = it }

    // -------------------------------------------------------------------------
    // 3. Borders, Corner Radii, Outlines, & Shadows
    // -------------------------------------------------------------------------

    var borderWidth: CssEdgeLengths?
        get() = _borderWidth
        set(value) = assignProp(CssProperty.BORDER_WIDTH, _borderWidth, value) { _borderWidth = it }

    var borderTopWidth: CssLength?
        get() = _borderTopWidth
        set(value) = assignProp(CssProperty.BORDER_TOP_WIDTH, _borderTopWidth, value) { _borderTopWidth = it }

    var borderRightWidth: CssLength?
        get() = _borderRightWidth
        set(value) = assignProp(CssProperty.BORDER_RIGHT_WIDTH, _borderRightWidth, value) { _borderRightWidth = it }

    var borderBottomWidth: CssLength?
        get() = _borderBottomWidth
        set(value) = assignProp(CssProperty.BORDER_BOTTOM_WIDTH, _borderBottomWidth, value) { _borderBottomWidth = it }

    var borderLeftWidth: CssLength?
        get() = _borderLeftWidth
        set(value) = assignProp(CssProperty.BORDER_LEFT_WIDTH, _borderLeftWidth, value) { _borderLeftWidth = it }

    var borderStyle: CssBorderStyle?
        get() = _borderStyle
        set(value) = assignProp(CssProperty.BORDER_STYLE, _borderStyle, value) { _borderStyle = it }

    var borderTopStyle: CssBorderStyle?
        get() = _borderTopStyle
        set(value) = assignProp(CssProperty.BORDER_TOP_STYLE, _borderTopStyle, value) { _borderTopStyle = it }

    var borderRightStyle: CssBorderStyle?
        get() = _borderRightStyle
        set(value) = assignProp(CssProperty.BORDER_RIGHT_STYLE, _borderRightStyle, value) { _borderRightStyle = it }

    var borderBottomStyle: CssBorderStyle?
        get() = _borderBottomStyle
        set(value) = assignProp(CssProperty.BORDER_BOTTOM_STYLE, _borderBottomStyle, value) { _borderBottomStyle = it }

    var borderLeftStyle: CssBorderStyle?
        get() = _borderLeftStyle
        set(value) = assignProp(CssProperty.BORDER_LEFT_STYLE, _borderLeftStyle, value) { _borderLeftStyle = it }

    var borderColor: RgbaColor?
        get() = _borderColor
        set(value) = assignProp(CssProperty.BORDER_COLOR, _borderColor, value) { _borderColor = it }

    var borderTopColor: RgbaColor?
        get() = _borderTopColor
        set(value) {
            _borderTopColor = value
            markProperty(CssProperty.BORDER_TOP_COLOR, value != null)
            markProperty(CssProperty.BORDER_COLOR, value != null || _borderColor != null)
            notifyChanged()
        }

    var borderRightColor: RgbaColor?
        get() = _borderRightColor
        set(value) {
            _borderRightColor = value
            markProperty(CssProperty.BORDER_RIGHT_COLOR, value != null)
            markProperty(CssProperty.BORDER_COLOR, value != null || _borderColor != null)
            notifyChanged()
        }

    var borderBottomColor: RgbaColor?
        get() = _borderBottomColor
        set(value) {
            _borderBottomColor = value
            markProperty(CssProperty.BORDER_BOTTOM_COLOR, value != null)
            markProperty(CssProperty.BORDER_COLOR, value != null || _borderColor != null)
            notifyChanged()
        }

    var borderLeftColor: RgbaColor?
        get() = _borderLeftColor
        set(value) {
            _borderLeftColor = value
            markProperty(CssProperty.BORDER_LEFT_COLOR, value != null)
            markProperty(CssProperty.BORDER_COLOR, value != null || _borderColor != null)
            notifyChanged()
        }

    fun setBorder(
        width: CssLength = CssLength.px(1f),
        style: CssBorderStyle = CssBorderStyle.SOLID,
        color: RgbaColor
    ) {
        update {
            borderWidth = CssEdgeLengths.all(width)
            borderStyle = style
            borderColor = color
            markProperty(CssProperty.BORDER, true)
        }
    }

    var borderRadius: CssCornerRadii?
        get() = _borderRadius
        set(value) = assignProp(CssProperty.BORDER_RADIUS, _borderRadius, value) { _borderRadius = it }

    var concaveBottomFilletRadiusPx: Float? = null

    var outlineWidth: CssLength?
        get() = _outlineWidth
        set(value) = assignProp(CssProperty.OUTLINE_WIDTH, _outlineWidth, value) { _outlineWidth = it }

    var outlineStyle: CssBorderStyle?
        get() = _outlineStyle
        set(value) = assignProp(CssProperty.OUTLINE_STYLE, _outlineStyle, value) { _outlineStyle = it }

    var outlineColor: RgbaColor?
        get() = _outlineColor
        set(value) = assignProp(CssProperty.OUTLINE_COLOR, _outlineColor, value) { _outlineColor = it }

    var outlineOffset: CssLength?
        get() = _outlineOffset
        set(value) = assignProp(CssProperty.OUTLINE_OFFSET, _outlineOffset, value) { _outlineOffset = it }

    var focusRingColor: RgbaColor?
        get() = _focusRingColor
        set(value) {
            _focusRingColor = value
            markProperty(CssProperty.OUTLINE_COLOR, value != null || _outlineColor != null)
            notifyChanged()
        }

    var focusRingWidth: CssLength?
        get() = _focusRingWidth
        set(value) {
            _focusRingWidth = value
            markProperty(CssProperty.OUTLINE_WIDTH, value != null || _outlineWidth != null)
            notifyChanged()
        }

    var boxShadow: CssShadowList?
        get() = _boxShadow
        set(value) = assignProp(CssProperty.BOX_SHADOW, _boxShadow, value) { _boxShadow = it }

    var textShadow: CssShadowList?
        get() = _textShadow
        set(value) = assignProp(CssProperty.TEXT_SHADOW, _textShadow, value) { _textShadow = it }

    // -------------------------------------------------------------------------
    // 4. Typography
    // -------------------------------------------------------------------------

    var fontFamily: CssFontFamily?
        get() = _fontFamily
        set(value) = assignProp(CssProperty.FONT_FAMILY, _fontFamily, value) { _fontFamily = it }

    var fontSize: CssLength?
        get() = _fontSize
        set(value) = assignProp(CssProperty.FONT_SIZE, _fontSize, value) { _fontSize = it }

    var fontWeight: FontWeight?
        get() = _fontWeight
        set(value) {
            _fontWeight = value
            _fontWeightNumericOverride = value?.numericWeight
            markProperty(CssProperty.FONT_WEIGHT, value != null)
            notifyChanged()
        }

    var fontWeightNumeric: Int?
        get() = _fontWeightNumericOverride ?: _fontWeight?.numericWeight
        set(value) {
            _fontWeightNumericOverride = value
            _fontWeight = value?.let { w -> FontWeight.entries.firstOrNull { it.numericWeight == w } }
            markProperty(CssProperty.FONT_WEIGHT, value != null)
            notifyChanged()
        }

    var fontStyle: CssFontStyle?
        get() = _fontStyle
        set(value) = assignProp(CssProperty.FONT_STYLE, _fontStyle, value) { _fontStyle = it }

    var lineHeight: CssLength?
        get() = _lineHeight
        set(value) = assignProp(CssProperty.LINE_HEIGHT, _lineHeight, value) { _lineHeight = it }

    var letterSpacing: CssLength?
        get() = _letterSpacing
        set(value) = assignProp(CssProperty.LETTER_SPACING, _letterSpacing, value) { _letterSpacing = it }

    var textAlign: TextAlignment?
        get() = _textAlign
        set(value) = assignProp(CssProperty.TEXT_ALIGN, _textAlign, value) { _textAlign = it }

    var textDecoration: CssTextDecoration?
        get() = _textDecoration
        set(value) = assignProp(CssProperty.TEXT_DECORATION, _textDecoration, value) { _textDecoration = it }

    var textTransform: TextTransform?
        get() = _textTransform
        set(value) = assignProp(CssProperty.TEXT_TRANSFORM, _textTransform, value) { _textTransform = it }

    var textOverflow: TextOverflow?
        get() = _textOverflow
        set(value) = assignProp(CssProperty.TEXT_OVERFLOW, _textOverflow, value) { _textOverflow = it }

    var whiteSpace: CssWhiteSpace?
        get() = _whiteSpace
        set(value) = assignProp(CssProperty.WHITE_SPACE, _whiteSpace, value) { _whiteSpace = it }

    var wordBreak: CssWordBreak?
        get() = _wordBreak
        set(value) = assignProp(CssProperty.WORD_BREAK, _wordBreak, value) { _wordBreak = it }

    var verticalAlign: CssVerticalAlign?
        get() = _verticalAlign
        set(value) = assignProp(CssProperty.VERTICAL_ALIGN, _verticalAlign, value) { _verticalAlign = it }

    var textIndent: CssLength?
        get() = _textIndent
        set(value) = assignProp(CssProperty.TEXT_INDENT, _textIndent, value) { _textIndent = it }

    // -------------------------------------------------------------------------
    // 5. Flexbox & Grid Alignment
    // -------------------------------------------------------------------------

    var flexDirection: FlexDirection?
        get() = _flexDirection
        set(value) = assignProp(CssProperty.FLEX_DIRECTION, _flexDirection, value) { _flexDirection = it }

    var flexWrap: FlexWrap?
        get() = _flexWrap
        set(value) = assignProp(CssProperty.FLEX_WRAP, _flexWrap, value) { _flexWrap = it }

    var justifyContent: JustifyContent?
        get() = _justifyContent
        set(value) = assignProp(CssProperty.JUSTIFY_CONTENT, _justifyContent, value) { _justifyContent = it }

    var alignItems: AlignItems?
        get() = _alignItems
        set(value) = assignProp(CssProperty.ALIGN_ITEMS, _alignItems, value) { _alignItems = it }

    var alignSelf: AlignSelf?
        get() = _alignSelf
        set(value) = assignProp(CssProperty.ALIGN_SELF, _alignSelf, value) { _alignSelf = it }

    var alignContent: CssAlignContent?
        get() = _alignContent
        set(value) = assignProp(CssProperty.ALIGN_CONTENT, _alignContent, value) { _alignContent = it }

    var flexGrow: Float?
        get() = _flexGrow
        set(value) = assignProp(CssProperty.FLEX_GROW, _flexGrow, value) { _flexGrow = it }

    var flexShrink: Float?
        get() = _flexShrink
        set(value) = assignProp(CssProperty.FLEX_SHRINK, _flexShrink, value) { _flexShrink = it }

    var flexBasis: CssLength?
        get() = _flexBasis
        set(value) = assignProp(CssProperty.FLEX_BASIS, _flexBasis, value) { _flexBasis = it }

    fun setFlex(grow: Float?, shrink: Float? = null, basis: CssLength? = null) {
        update {
            flexGrow = grow
            flexShrink = shrink
            flexBasis = basis
        }
    }

    var order: Int?
        get() = _order
        set(value) = assignProp(CssProperty.ORDER, _order, value) { _order = it }

    var gap: CssLength?
        get() = _gap
        set(value) = assignProp(CssProperty.GAP, _gap, value) { _gap = it }

    var rowGap: CssLength?
        get() = _rowGap
        set(value) = assignProp(CssProperty.ROW_GAP, _rowGap, value) { _rowGap = it }

    var columnGap: CssLength?
        get() = _columnGap
        set(value) = assignProp(CssProperty.COLUMN_GAP, _columnGap, value) { _columnGap = it }

    var gridTemplateColumns: CssGridTrackList?
        get() = _gridTemplateColumns
        set(value) = assignProp(CssProperty.GRID_TEMPLATE_COLUMNS, _gridTemplateColumns, value) { _gridTemplateColumns = it }

    var gridTemplateRows: CssGridTrackList?
        get() = _gridTemplateRows
        set(value) = assignProp(CssProperty.GRID_TEMPLATE_ROWS, _gridTemplateRows, value) { _gridTemplateRows = it }

    var gridTemplateAreas: CssGridTemplateAreas?
        get() = _gridTemplateAreas
        set(value) = assignProp(CssProperty.GRID_TEMPLATE_AREAS, _gridTemplateAreas, value) { _gridTemplateAreas = it }

    var gridArea: CssGridArea?
        get() = _gridArea
        set(value) = assignProp(CssProperty.GRID_AREA, _gridArea, value) { _gridArea = it }

    var gridColumn: CssGridPlacement?
        get() = _gridColumn
        set(value) = assignProp(CssProperty.GRID_COLUMN, _gridColumn, value) { _gridColumn = it }

    var gridColumnStart: CssGridLine?
        get() = _gridColumnStart
        set(value) = assignProp(CssProperty.GRID_COLUMN_START, _gridColumnStart, value) { _gridColumnStart = it }

    var gridColumnEnd: CssGridLine?
        get() = _gridColumnEnd
        set(value) = assignProp(CssProperty.GRID_COLUMN_END, _gridColumnEnd, value) { _gridColumnEnd = it }

    var gridRow: CssGridPlacement?
        get() = _gridRow
        set(value) = assignProp(CssProperty.GRID_ROW, _gridRow, value) { _gridRow = it }

    var gridRowStart: CssGridLine?
        get() = _gridRowStart
        set(value) = assignProp(CssProperty.GRID_ROW_START, _gridRowStart, value) { _gridRowStart = it }

    var gridRowEnd: CssGridLine?
        get() = _gridRowEnd
        set(value) = assignProp(CssProperty.GRID_ROW_END, _gridRowEnd, value) { _gridRowEnd = it }

    var gridAutoFlow: CssGridAutoFlow?
        get() = _gridAutoFlow
        set(value) = assignProp(CssProperty.GRID_AUTO_FLOW, _gridAutoFlow, value) { _gridAutoFlow = it }

    var gridAutoRows: CssGridTrackList?
        get() = _gridAutoRows
        set(value) = assignProp(CssProperty.GRID_AUTO_ROWS, _gridAutoRows, value) { _gridAutoRows = it }

    var gridAutoColumns: CssGridTrackList?
        get() = _gridAutoColumns
        set(value) = assignProp(CssProperty.GRID_AUTO_COLUMNS, _gridAutoColumns, value) { _gridAutoColumns = it }

    var justifyItems: CssJustifyItems?
        get() = _justifyItems
        set(value) = assignProp(CssProperty.JUSTIFY_ITEMS, _justifyItems, value) { _justifyItems = it }

    var justifySelf: CssJustifySelf?
        get() = _justifySelf
        set(value) = assignProp(CssProperty.JUSTIFY_SELF, _justifySelf, value) { _justifySelf = it }

    // -------------------------------------------------------------------------
    // 6. Overflow, Interaction, Cursor, Media Fit, Transform, Transition, Animation, & Filter
    // -------------------------------------------------------------------------

    var overflow: OverflowBehavior?
        get() = _overflow
        set(value) = assignProp(CssProperty.OVERFLOW, _overflow, value) { _overflow = it }

    var overflowX: OverflowBehavior?
        get() = _overflowX
        set(value) = assignProp(CssProperty.OVERFLOW_X, _overflowX, value) { _overflowX = it }

    var overflowY: OverflowBehavior?
        get() = _overflowY
        set(value) = assignProp(CssProperty.OVERFLOW_Y, _overflowY, value) { _overflowY = it }

    var cursor: CssCursorValue?
        get() = _cursor
        set(value) = assignProp(CssProperty.CURSOR, _cursor, value) { _cursor = it }

    var pointerEvents: CssPointerEvents?
        get() = _pointerEvents
        set(value) = assignProp(CssProperty.POINTER_EVENTS, _pointerEvents, value, dedup = true) { _pointerEvents = it }

    var userSelect: CssUserSelect?
        get() = _userSelect
        set(value) = assignProp(CssProperty.USER_SELECT, _userSelect, value) { _userSelect = it }

    var objectFit: ObjectFit?
        get() = _objectFit
        set(value) = assignProp(CssProperty.OBJECT_FIT, _objectFit, value) { _objectFit = it }

    var aspectRatio: CssAspectRatio?
        get() = _aspectRatio
        set(value) = assignProp(CssProperty.ASPECT_RATIO, _aspectRatio, value) { _aspectRatio = it }

    var zIndex: Int?
        get() = _zIndex
        set(value) = assignProp(CssProperty.Z_INDEX, _zIndex, value, dedup = true) { _zIndex = it }

    var transform: CssTransform?
        get() = _transform
        set(value) = assignProp(CssProperty.TRANSFORM, _transform, value, dedup = true) { _transform = it }

    var transformOrigin: CssBackgroundPosition?
        get() = _transformOrigin
        set(value) = assignProp(CssProperty.TRANSFORM_ORIGIN, _transformOrigin, value) { _transformOrigin = it }

    var transitions: List<CssTransitionSpec>?
        get() = _transitions
        set(value) = assignProp(CssProperty.TRANSITION, _transitions, value?.takeIf { it.isNotEmpty() }) { _transitions = it }

    var transitionProperties: List<CssTransitionProperty>?
        get() = _transitionProperties
        set(value) = assignProp(CssProperty.TRANSITION_PROPERTY, _transitionProperties, value?.takeIf { it.isNotEmpty() }) { _transitionProperties = it }

    var transitionDurations: List<CssLength>?
        get() = _transitionDurations
        set(value) = assignProp(CssProperty.TRANSITION_DURATION, _transitionDurations, value?.takeIf { it.isNotEmpty() }) { _transitionDurations = it }

    var transitionTimingFunctions: List<CssTimingFunction>?
        get() = _transitionTimingFunctions
        set(value) = assignProp(CssProperty.TRANSITION_TIMING_FUNCTION, _transitionTimingFunctions, value?.takeIf { it.isNotEmpty() }) { _transitionTimingFunctions = it }

    var transitionDelays: List<CssLength>?
        get() = _transitionDelays
        set(value) = assignProp(CssProperty.TRANSITION_DELAY, _transitionDelays, value?.takeIf { it.isNotEmpty() }) { _transitionDelays = it }

    var animations: List<CssAnimationSpec>?
        get() = _animations
        set(value) = assignProp(CssProperty.ANIMATION, _animations, value?.takeIf { it.isNotEmpty() }) { _animations = it }

    var animationNames: List<String>?
        get() = _animationNames
        set(value) = assignProp(CssProperty.ANIMATION_NAME, _animationNames, value?.takeIf { it.isNotEmpty() }) { _animationNames = it }

    var animationDurations: List<CssLength>?
        get() = _animationDurations
        set(value) = assignProp(CssProperty.ANIMATION_DURATION, _animationDurations, value?.takeIf { it.isNotEmpty() }) { _animationDurations = it }

    var animationTimingFunctions: List<CssTimingFunction>?
        get() = _animationTimingFunctions
        set(value) = assignProp(CssProperty.ANIMATION_TIMING_FUNCTION, _animationTimingFunctions, value?.takeIf { it.isNotEmpty() }) { _animationTimingFunctions = it }

    var animationDelays: List<CssLength>?
        get() = _animationDelays
        set(value) = assignProp(CssProperty.ANIMATION_DELAY, _animationDelays, value?.takeIf { it.isNotEmpty() }) { _animationDelays = it }

    var animationIterationCounts: List<CssIterationCount>?
        get() = _animationIterationCounts
        set(value) = assignProp(CssProperty.ANIMATION_ITERATION_COUNT, _animationIterationCounts, value?.takeIf { it.isNotEmpty() }) { _animationIterationCounts = it }

    var animationDirections: List<CssAnimationDirection>?
        get() = _animationDirections
        set(value) = assignProp(CssProperty.ANIMATION_DIRECTION, _animationDirections, value?.takeIf { it.isNotEmpty() }) { _animationDirections = it }

    var animationFillModes: List<CssAnimationFillMode>?
        get() = _animationFillModes
        set(value) = assignProp(CssProperty.ANIMATION_FILL_MODE, _animationFillModes, value?.takeIf { it.isNotEmpty() }) { _animationFillModes = it }

    var animationPlayStates: List<CssAnimationPlayState>?
        get() = _animationPlayStates
        set(value) = assignProp(CssProperty.ANIMATION_PLAY_STATE, _animationPlayStates, value?.takeIf { it.isNotEmpty() }) { _animationPlayStates = it }

    var filter: CssFilter?
        get() = _filter
        set(value) = assignProp(CssProperty.FILTER, _filter, value) { _filter = it }

    var backdropFilter: CssFilter?
        get() = _backdropFilter
        set(value) = assignProp(CssProperty.BACKDROP_FILTER, _backdropFilter, value) { _backdropFilter = it }

    var listStyleType: CssListStyleType?
        get() = _listStyleType
        set(value) = assignProp(CssProperty.LIST_STYLE_TYPE, _listStyleType, value) { _listStyleType = it }

    var content: CssContentValue?
        get() = _content
        set(value) = assignProp(CssProperty.CONTENT, _content, value) { _content = it }

    var borderCollapse: CssBorderCollapse?
        get() = _borderCollapse
        set(value) = assignProp(CssProperty.BORDER_COLLAPSE, _borderCollapse, value) { _borderCollapse = it }

    var borderSpacing: CssLength?
        get() = _borderSpacing
        set(value) = assignProp(CssProperty.BORDER_SPACING, _borderSpacing, value) { _borderSpacing = it }

    val customProperties: Map<String, CssCustomPropertyValue>
        get() = _customProperties?.toMap() ?: emptyMap()

    fun setCustomProperty(name: String, value: CssCustomPropertyValue?) {
        val norm = name.trim().lowercase()
        if (!norm.startsWith("--")) return
        if (value == null) {
            _customProperties?.remove(norm)
        } else {
            val map = _customProperties ?: LinkedHashMap<String, CssCustomPropertyValue>().also { _customProperties = it }
            map[norm] = value
        }
        notifyChanged()
    }

    // -------------------------------------------------------------------------
    // Copy, Merge, Filter, & Clear Operations
    // -------------------------------------------------------------------------

    fun clear() {
        val prevSuppress = suppressInternalNotifications
        suppressInternalNotifications = true
        try {
            activeBitmaskLow = 0L
            activeBitmaskHigh = 0L
            activeBitmaskExt = 0L
            importantBitmaskLow = 0L
            importantBitmaskHigh = 0L
            importantBitmaskExt = 0L
            _backgroundColor = null
            _backgroundImage = null
            _backgroundSize = null
            _backgroundPosition = null
            _backgroundRepeat = null
            _backgroundAttachment = null
            _backgroundClip = null
            _backgroundOrigin = null
            _color = null
            _accentColor = null
            _opacity = null
            _display = null
            _visibility = null
            _position = null
            _top = null
            _right = null
            _bottom = null
            _left = null
            _width = null
            _height = null
            _minWidth = null
            _minHeight = null
            _maxWidth = null
            _maxHeight = null
            _margin = null
            _marginTop = null
            _marginRight = null
            _marginBottom = null
            _marginLeft = null
            _padding = null
            _paddingTop = null
            _paddingRight = null
            _paddingBottom = null
            _paddingLeft = null
            _boxSizing = null
            _floatSide = null
            _clearSide = null
            _borderWidth = null
            _borderTopWidth = null
            _borderRightWidth = null
            _borderBottomWidth = null
            _borderLeftWidth = null
            _borderStyle = null
            _borderTopStyle = null
            _borderRightStyle = null
            _borderBottomStyle = null
            _borderLeftStyle = null
            _borderColor = null
            _borderTopColor = null
            _borderRightColor = null
            _borderBottomColor = null
            _borderLeftColor = null
            _borderRadius = null
            _outlineWidth = null
            _outlineStyle = null
            _outlineColor = null
            _outlineOffset = null
            _focusRingColor = null
            _focusRingWidth = null
            _boxShadow = null
            _textShadow = null
            _fontFamily = null
            _fontSize = null
            _fontWeight = null
            _fontWeightNumericOverride = null
            _fontStyle = null
            _lineHeight = null
            _letterSpacing = null
            _textAlign = null
            _textDecoration = null
            _textTransform = null
            _textOverflow = null
            _whiteSpace = null
            _wordBreak = null
            _verticalAlign = null
            _textIndent = null
            _flexDirection = null
            _flexWrap = null
            _justifyContent = null
            _alignItems = null
            _alignSelf = null
            _alignContent = null
            _flexGrow = null
            _flexShrink = null
            _flexBasis = null
            _order = null
            _gap = null
            _rowGap = null
            _columnGap = null
            _gridTemplateColumns = null
            _gridTemplateRows = null
            _gridTemplateAreas = null
            _gridArea = null
            _gridColumn = null
            _gridColumnStart = null
            _gridColumnEnd = null
            _gridRow = null
            _gridRowStart = null
            _gridRowEnd = null
            _gridAutoFlow = null
            _gridAutoRows = null
            _gridAutoColumns = null
            _justifyItems = null
            _justifySelf = null
            _overflow = null
            _overflowX = null
            _overflowY = null
            _cursor = null
            _pointerEvents = null
            _userSelect = null
            _objectFit = null
            _aspectRatio = null
            _zIndex = null
            _transform = null
            _transformOrigin = null
            _transitions = null
            _transitionProperties = null
            _transitionDurations = null
            _transitionTimingFunctions = null
            _transitionDelays = null
            _animations = null
            _animationNames = null
            _animationDurations = null
            _animationTimingFunctions = null
            _animationDelays = null
            _animationIterationCounts = null
            _animationDirections = null
            _animationFillModes = null
            _animationPlayStates = null
            _filter = null
            _backdropFilter = null
            _listStyleType = null
            _content = null
            _borderCollapse = null
            _borderSpacing = null
            _customProperties = null
        } finally {
            suppressInternalNotifications = prevSuppress
            lastMarkedProperty = null
        }
        if (!suppressInternalNotifications) {
            onChange?.invoke()
        }
    }

    fun isEmpty(): Boolean =
        activeBitmaskLow == 0L &&
            activeBitmaskHigh == 0L &&
            activeBitmaskExt == 0L &&
            _customProperties.isNullOrEmpty()

    fun copyFrom(other: ComponentStyle) {
        val prevSuppress = suppressInternalNotifications
        suppressInternalNotifications = true
        try {
            activeBitmaskLow = other.activeBitmaskLow
            activeBitmaskHigh = other.activeBitmaskHigh
            activeBitmaskExt = other.activeBitmaskExt
            importantBitmaskLow = other.importantBitmaskLow
            importantBitmaskHigh = other.importantBitmaskHigh
            importantBitmaskExt = other.importantBitmaskExt
            _backgroundColor = other._backgroundColor
            _backgroundImage = other._backgroundImage
            _backgroundSize = other._backgroundSize
            _backgroundPosition = other._backgroundPosition
            _backgroundRepeat = other._backgroundRepeat
            _backgroundAttachment = other._backgroundAttachment
            _backgroundClip = other._backgroundClip
            _backgroundOrigin = other._backgroundOrigin
            _color = other._color
            _accentColor = other._accentColor
            _opacity = other._opacity
            _display = other._display
            _visibility = other._visibility
            _position = other._position
            _top = other._top
            _right = other._right
            _bottom = other._bottom
            _left = other._left
            _width = other._width
            _height = other._height
            _minWidth = other._minWidth
            _minHeight = other._minHeight
            _maxWidth = other._maxWidth
            _maxHeight = other._maxHeight
            _margin = other._margin
            _marginTop = other._marginTop
            _marginRight = other._marginRight
            _marginBottom = other._marginBottom
            _marginLeft = other._marginLeft
            _padding = other._padding
            _paddingTop = other._paddingTop
            _paddingRight = other._paddingRight
            _paddingBottom = other._paddingBottom
            _paddingLeft = other._paddingLeft
            _boxSizing = other._boxSizing
            _floatSide = other._floatSide
            _clearSide = other._clearSide
            _borderWidth = other._borderWidth
            _borderTopWidth = other._borderTopWidth
            _borderRightWidth = other._borderRightWidth
            _borderBottomWidth = other._borderBottomWidth
            _borderLeftWidth = other._borderLeftWidth
            _borderStyle = other._borderStyle
            _borderTopStyle = other._borderTopStyle
            _borderRightStyle = other._borderRightStyle
            _borderBottomStyle = other._borderBottomStyle
            _borderLeftStyle = other._borderLeftStyle
            _borderColor = other._borderColor
            _borderTopColor = other._borderTopColor
            _borderRightColor = other._borderRightColor
            _borderBottomColor = other._borderBottomColor
            _borderLeftColor = other._borderLeftColor
            _borderRadius = other._borderRadius
            _outlineWidth = other._outlineWidth
            _outlineStyle = other._outlineStyle
            _outlineColor = other._outlineColor
            _outlineOffset = other._outlineOffset
            _focusRingColor = other._focusRingColor
            _focusRingWidth = other._focusRingWidth
            _boxShadow = other._boxShadow
            _textShadow = other._textShadow
            _fontFamily = other._fontFamily
            _fontSize = other._fontSize
            _fontWeight = other._fontWeight
            _fontWeightNumericOverride = other._fontWeightNumericOverride
            _fontStyle = other._fontStyle
            _lineHeight = other._lineHeight
            _letterSpacing = other._letterSpacing
            _textAlign = other._textAlign
            _textDecoration = other._textDecoration
            _textTransform = other._textTransform
            _textOverflow = other._textOverflow
            _whiteSpace = other._whiteSpace
            _wordBreak = other._wordBreak
            _verticalAlign = other._verticalAlign
            _textIndent = other._textIndent
            _flexDirection = other._flexDirection
            _flexWrap = other._flexWrap
            _justifyContent = other._justifyContent
            _alignItems = other._alignItems
            _alignSelf = other._alignSelf
            _alignContent = other._alignContent
            _flexGrow = other._flexGrow
            _flexShrink = other._flexShrink
            _flexBasis = other._flexBasis
            _order = other._order
            _gap = other._gap
            _rowGap = other._rowGap
            _columnGap = other._columnGap
            _gridTemplateColumns = other._gridTemplateColumns
            _gridTemplateRows = other._gridTemplateRows
            _gridTemplateAreas = other._gridTemplateAreas
            _gridArea = other._gridArea
            _gridColumn = other._gridColumn
            _gridColumnStart = other._gridColumnStart
            _gridColumnEnd = other._gridColumnEnd
            _gridRow = other._gridRow
            _gridRowStart = other._gridRowStart
            _gridRowEnd = other._gridRowEnd
            _gridAutoFlow = other._gridAutoFlow
            _gridAutoRows = other._gridAutoRows
            _gridAutoColumns = other._gridAutoColumns
            _justifyItems = other._justifyItems
            _justifySelf = other._justifySelf
            _overflow = other._overflow
            _overflowX = other._overflowX
            _overflowY = other._overflowY
            _cursor = other._cursor
            _pointerEvents = other._pointerEvents
            _userSelect = other._userSelect
            _objectFit = other._objectFit
            _aspectRatio = other._aspectRatio
            _zIndex = other._zIndex
            _transform = other._transform
            _transformOrigin = other._transformOrigin
            _transitions = other._transitions
            _transitionProperties = other._transitionProperties
            _transitionDurations = other._transitionDurations
            _transitionTimingFunctions = other._transitionTimingFunctions
            _transitionDelays = other._transitionDelays
            _animations = other._animations
            _animationNames = other._animationNames
            _animationDurations = other._animationDurations
            _animationTimingFunctions = other._animationTimingFunctions
            _animationDelays = other._animationDelays
            _animationIterationCounts = other._animationIterationCounts
            _animationDirections = other._animationDirections
            _animationFillModes = other._animationFillModes
            _animationPlayStates = other._animationPlayStates
            _filter = other._filter
            _backdropFilter = other._backdropFilter
            _listStyleType = other._listStyleType
            _content = other._content
            _borderCollapse = other._borderCollapse
            _borderSpacing = other._borderSpacing
            _customProperties = other._customProperties?.let { LinkedHashMap(it) }
        } finally {
            suppressInternalNotifications = prevSuppress
            lastMarkedProperty = null
        }
        if (!suppressInternalNotifications) {
            onChange?.invoke()
        }
    }

    fun mergeFrom(other: ComponentStyle, respectImportant: Boolean = true) {
        if (other.isEmpty()) return
        val prevSuppress = suppressInternalNotifications
        suppressInternalNotifications = true
        try {
            fun canOverride(prop: CssProperty): Boolean {
                if (!other.hasProperty(prop)) return false
                if (!respectImportant) return true
                return !isImportant(prop) || other.isImportant(prop)
            }
            fun applyImp(prop: CssProperty) {
                setActiveBit(prop, true)
                if (other.isImportant(prop)) setImportantBit(prop, true)
            }

            if (canOverride(CssProperty.BACKGROUND_COLOR)) { _backgroundColor = other._backgroundColor; applyImp(CssProperty.BACKGROUND_COLOR) }
            if (canOverride(CssProperty.BACKGROUND_IMAGE)) { _backgroundImage = other._backgroundImage; applyImp(CssProperty.BACKGROUND_IMAGE) }
            if (canOverride(CssProperty.BACKGROUND_SIZE)) { _backgroundSize = other._backgroundSize; applyImp(CssProperty.BACKGROUND_SIZE) }
            if (canOverride(CssProperty.BACKGROUND_POSITION)) { _backgroundPosition = other._backgroundPosition; applyImp(CssProperty.BACKGROUND_POSITION) }
            if (canOverride(CssProperty.BACKGROUND_REPEAT)) { _backgroundRepeat = other._backgroundRepeat; applyImp(CssProperty.BACKGROUND_REPEAT) }
            if (canOverride(CssProperty.BACKGROUND_ATTACHMENT)) { _backgroundAttachment = other._backgroundAttachment; applyImp(CssProperty.BACKGROUND_ATTACHMENT) }
            if (canOverride(CssProperty.BACKGROUND_CLIP)) { _backgroundClip = other._backgroundClip; applyImp(CssProperty.BACKGROUND_CLIP) }
            if (canOverride(CssProperty.BACKGROUND_ORIGIN)) { _backgroundOrigin = other._backgroundOrigin; applyImp(CssProperty.BACKGROUND_ORIGIN) }
            if (canOverride(CssProperty.COLOR)) { _color = other._color; applyImp(CssProperty.COLOR) }
            if (canOverride(CssProperty.ACCENT_COLOR)) { _accentColor = other._accentColor; applyImp(CssProperty.ACCENT_COLOR) }
            if (canOverride(CssProperty.OPACITY)) { _opacity = other._opacity; applyImp(CssProperty.OPACITY) }
            if (canOverride(CssProperty.DISPLAY)) { _display = other._display; applyImp(CssProperty.DISPLAY) }
            if (canOverride(CssProperty.VISIBILITY)) { _visibility = other._visibility; applyImp(CssProperty.VISIBILITY) }
            if (canOverride(CssProperty.POSITION)) { _position = other._position; applyImp(CssProperty.POSITION) }
            if (canOverride(CssProperty.TOP)) { _top = other._top; applyImp(CssProperty.TOP) }
            if (canOverride(CssProperty.RIGHT)) { _right = other._right; applyImp(CssProperty.RIGHT) }
            if (canOverride(CssProperty.BOTTOM)) { _bottom = other._bottom; applyImp(CssProperty.BOTTOM) }
            if (canOverride(CssProperty.LEFT)) { _left = other._left; applyImp(CssProperty.LEFT) }
            if (canOverride(CssProperty.WIDTH)) { _width = other._width; applyImp(CssProperty.WIDTH) }
            if (canOverride(CssProperty.HEIGHT)) { _height = other._height; applyImp(CssProperty.HEIGHT) }
            if (canOverride(CssProperty.MIN_WIDTH)) { _minWidth = other._minWidth; applyImp(CssProperty.MIN_WIDTH) }
            if (canOverride(CssProperty.MIN_HEIGHT)) { _minHeight = other._minHeight; applyImp(CssProperty.MIN_HEIGHT) }
            if (canOverride(CssProperty.MAX_WIDTH)) { _maxWidth = other._maxWidth; applyImp(CssProperty.MAX_WIDTH) }
            if (canOverride(CssProperty.MAX_HEIGHT)) { _maxHeight = other._maxHeight; applyImp(CssProperty.MAX_HEIGHT) }
            if (canOverride(CssProperty.MARGIN)) { _margin = other._margin; applyImp(CssProperty.MARGIN) }
            if (canOverride(CssProperty.MARGIN_TOP)) { _marginTop = other._marginTop; applyImp(CssProperty.MARGIN_TOP) }
            if (canOverride(CssProperty.MARGIN_RIGHT)) { _marginRight = other._marginRight; applyImp(CssProperty.MARGIN_RIGHT) }
            if (canOverride(CssProperty.MARGIN_BOTTOM)) { _marginBottom = other._marginBottom; applyImp(CssProperty.MARGIN_BOTTOM) }
            if (canOverride(CssProperty.MARGIN_LEFT)) { _marginLeft = other._marginLeft; applyImp(CssProperty.MARGIN_LEFT) }
            if (canOverride(CssProperty.PADDING)) { _padding = other._padding; applyImp(CssProperty.PADDING) }
            if (canOverride(CssProperty.PADDING_TOP)) { _paddingTop = other._paddingTop; applyImp(CssProperty.PADDING_TOP) }
            if (canOverride(CssProperty.PADDING_RIGHT)) { _paddingRight = other._paddingRight; applyImp(CssProperty.PADDING_RIGHT) }
            if (canOverride(CssProperty.PADDING_BOTTOM)) { _paddingBottom = other._paddingBottom; applyImp(CssProperty.PADDING_BOTTOM) }
            if (canOverride(CssProperty.PADDING_LEFT)) { _paddingLeft = other._paddingLeft; applyImp(CssProperty.PADDING_LEFT) }
            if (canOverride(CssProperty.BOX_SIZING)) { _boxSizing = other._boxSizing; applyImp(CssProperty.BOX_SIZING) }
            if (canOverride(CssProperty.FLOAT)) { _floatSide = other._floatSide; applyImp(CssProperty.FLOAT) }
            if (canOverride(CssProperty.CLEAR)) { _clearSide = other._clearSide; applyImp(CssProperty.CLEAR) }
            if (canOverride(CssProperty.BORDER_WIDTH)) { _borderWidth = other._borderWidth; applyImp(CssProperty.BORDER_WIDTH) }
            if (canOverride(CssProperty.BORDER_TOP_WIDTH)) { _borderTopWidth = other._borderTopWidth; applyImp(CssProperty.BORDER_TOP_WIDTH) }
            if (canOverride(CssProperty.BORDER_RIGHT_WIDTH)) { _borderRightWidth = other._borderRightWidth; applyImp(CssProperty.BORDER_RIGHT_WIDTH) }
            if (canOverride(CssProperty.BORDER_BOTTOM_WIDTH)) { _borderBottomWidth = other._borderBottomWidth; applyImp(CssProperty.BORDER_BOTTOM_WIDTH) }
            if (canOverride(CssProperty.BORDER_LEFT_WIDTH)) { _borderLeftWidth = other._borderLeftWidth; applyImp(CssProperty.BORDER_LEFT_WIDTH) }
            if (canOverride(CssProperty.BORDER_STYLE)) { _borderStyle = other._borderStyle; applyImp(CssProperty.BORDER_STYLE) }
            if (canOverride(CssProperty.BORDER_TOP_STYLE)) { _borderTopStyle = other._borderTopStyle; applyImp(CssProperty.BORDER_TOP_STYLE) }
            if (canOverride(CssProperty.BORDER_RIGHT_STYLE)) { _borderRightStyle = other._borderRightStyle; applyImp(CssProperty.BORDER_RIGHT_STYLE) }
            if (canOverride(CssProperty.BORDER_BOTTOM_STYLE)) { _borderBottomStyle = other._borderBottomStyle; applyImp(CssProperty.BORDER_BOTTOM_STYLE) }
            if (canOverride(CssProperty.BORDER_LEFT_STYLE)) { _borderLeftStyle = other._borderLeftStyle; applyImp(CssProperty.BORDER_LEFT_STYLE) }
            if (canOverride(CssProperty.BORDER_COLOR)) {
                if (other._borderColor != null) _borderColor = other._borderColor
                if (other._borderTopColor != null) _borderTopColor = other._borderTopColor
                if (other._borderRightColor != null) _borderRightColor = other._borderRightColor
                if (other._borderBottomColor != null) _borderBottomColor = other._borderBottomColor
                if (other._borderLeftColor != null) _borderLeftColor = other._borderLeftColor
                applyImp(CssProperty.BORDER_COLOR)
            }
            if (canOverride(CssProperty.BORDER_TOP_COLOR)) { _borderTopColor = other._borderTopColor; applyImp(CssProperty.BORDER_TOP_COLOR) }
            if (canOverride(CssProperty.BORDER_RIGHT_COLOR)) { _borderRightColor = other._borderRightColor; applyImp(CssProperty.BORDER_RIGHT_COLOR) }
            if (canOverride(CssProperty.BORDER_BOTTOM_COLOR)) { _borderBottomColor = other._borderBottomColor; applyImp(CssProperty.BORDER_BOTTOM_COLOR) }
            if (canOverride(CssProperty.BORDER_LEFT_COLOR)) { _borderLeftColor = other._borderLeftColor; applyImp(CssProperty.BORDER_LEFT_COLOR) }
            if (canOverride(CssProperty.BORDER_RADIUS)) { _borderRadius = other._borderRadius; applyImp(CssProperty.BORDER_RADIUS) }
            if (canOverride(CssProperty.OUTLINE_WIDTH)) {
                if (other._outlineWidth != null) _outlineWidth = other._outlineWidth
                if (other._focusRingWidth != null) _focusRingWidth = other._focusRingWidth
                applyImp(CssProperty.OUTLINE_WIDTH)
            }
            if (canOverride(CssProperty.OUTLINE_STYLE)) { _outlineStyle = other._outlineStyle; applyImp(CssProperty.OUTLINE_STYLE) }
            if (canOverride(CssProperty.OUTLINE_COLOR)) {
                if (other._outlineColor != null) _outlineColor = other._outlineColor
                if (other._focusRingColor != null) _focusRingColor = other._focusRingColor
                applyImp(CssProperty.OUTLINE_COLOR)
            }
            if (canOverride(CssProperty.OUTLINE_OFFSET)) { _outlineOffset = other._outlineOffset; applyImp(CssProperty.OUTLINE_OFFSET) }
            if (canOverride(CssProperty.BOX_SHADOW)) { _boxShadow = other._boxShadow; applyImp(CssProperty.BOX_SHADOW) }
            if (canOverride(CssProperty.TEXT_SHADOW)) { _textShadow = other._textShadow; applyImp(CssProperty.TEXT_SHADOW) }
            if (canOverride(CssProperty.FONT_FAMILY)) { _fontFamily = other._fontFamily; applyImp(CssProperty.FONT_FAMILY) }
            if (canOverride(CssProperty.FONT_SIZE)) { _fontSize = other._fontSize; applyImp(CssProperty.FONT_SIZE) }
            if (canOverride(CssProperty.FONT_WEIGHT)) {
                _fontWeight = other._fontWeight
                _fontWeightNumericOverride = other._fontWeightNumericOverride
                applyImp(CssProperty.FONT_WEIGHT)
            }
            if (canOverride(CssProperty.FONT_STYLE)) { _fontStyle = other._fontStyle; applyImp(CssProperty.FONT_STYLE) }
            if (canOverride(CssProperty.LINE_HEIGHT)) { _lineHeight = other._lineHeight; applyImp(CssProperty.LINE_HEIGHT) }
            if (canOverride(CssProperty.LETTER_SPACING)) { _letterSpacing = other._letterSpacing; applyImp(CssProperty.LETTER_SPACING) }
            if (canOverride(CssProperty.TEXT_ALIGN)) { _textAlign = other._textAlign; applyImp(CssProperty.TEXT_ALIGN) }
            if (canOverride(CssProperty.TEXT_DECORATION)) { _textDecoration = other._textDecoration; applyImp(CssProperty.TEXT_DECORATION) }
            if (canOverride(CssProperty.TEXT_TRANSFORM)) { _textTransform = other._textTransform; applyImp(CssProperty.TEXT_TRANSFORM) }
            if (canOverride(CssProperty.TEXT_OVERFLOW)) { _textOverflow = other._textOverflow; applyImp(CssProperty.TEXT_OVERFLOW) }
            if (canOverride(CssProperty.WHITE_SPACE)) { _whiteSpace = other._whiteSpace; applyImp(CssProperty.WHITE_SPACE) }
            if (canOverride(CssProperty.WORD_BREAK)) { _wordBreak = other._wordBreak; applyImp(CssProperty.WORD_BREAK) }
            if (canOverride(CssProperty.VERTICAL_ALIGN)) { _verticalAlign = other._verticalAlign; applyImp(CssProperty.VERTICAL_ALIGN) }
            if (canOverride(CssProperty.TEXT_INDENT)) { _textIndent = other._textIndent; applyImp(CssProperty.TEXT_INDENT) }
            if (canOverride(CssProperty.FLEX_DIRECTION)) { _flexDirection = other._flexDirection; applyImp(CssProperty.FLEX_DIRECTION) }
            if (canOverride(CssProperty.FLEX_WRAP)) { _flexWrap = other._flexWrap; applyImp(CssProperty.FLEX_WRAP) }
            if (canOverride(CssProperty.JUSTIFY_CONTENT)) { _justifyContent = other._justifyContent; applyImp(CssProperty.JUSTIFY_CONTENT) }
            if (canOverride(CssProperty.ALIGN_ITEMS)) { _alignItems = other._alignItems; applyImp(CssProperty.ALIGN_ITEMS) }
            if (canOverride(CssProperty.ALIGN_SELF)) { _alignSelf = other._alignSelf; applyImp(CssProperty.ALIGN_SELF) }
            if (canOverride(CssProperty.ALIGN_CONTENT)) { _alignContent = other._alignContent; applyImp(CssProperty.ALIGN_CONTENT) }
            if (canOverride(CssProperty.FLEX_GROW)) { _flexGrow = other._flexGrow; applyImp(CssProperty.FLEX_GROW) }
            if (canOverride(CssProperty.FLEX_SHRINK)) { _flexShrink = other._flexShrink; applyImp(CssProperty.FLEX_SHRINK) }
            if (canOverride(CssProperty.FLEX_BASIS)) { _flexBasis = other._flexBasis; applyImp(CssProperty.FLEX_BASIS) }
            if (canOverride(CssProperty.ORDER)) { _order = other._order; applyImp(CssProperty.ORDER) }
            if (canOverride(CssProperty.GAP)) { _gap = other._gap; applyImp(CssProperty.GAP) }
            if (canOverride(CssProperty.ROW_GAP)) { _rowGap = other._rowGap; applyImp(CssProperty.ROW_GAP) }
            if (canOverride(CssProperty.COLUMN_GAP)) { _columnGap = other._columnGap; applyImp(CssProperty.COLUMN_GAP) }
            if (canOverride(CssProperty.GRID_TEMPLATE_COLUMNS)) { _gridTemplateColumns = other._gridTemplateColumns; applyImp(CssProperty.GRID_TEMPLATE_COLUMNS) }
            if (canOverride(CssProperty.GRID_TEMPLATE_ROWS)) { _gridTemplateRows = other._gridTemplateRows; applyImp(CssProperty.GRID_TEMPLATE_ROWS) }
            if (canOverride(CssProperty.GRID_TEMPLATE_AREAS)) { _gridTemplateAreas = other._gridTemplateAreas; applyImp(CssProperty.GRID_TEMPLATE_AREAS) }
            if (canOverride(CssProperty.GRID_AREA)) { _gridArea = other._gridArea; applyImp(CssProperty.GRID_AREA) }
            if (canOverride(CssProperty.GRID_COLUMN)) { _gridColumn = other._gridColumn; applyImp(CssProperty.GRID_COLUMN) }
            if (canOverride(CssProperty.GRID_COLUMN_START)) { _gridColumnStart = other._gridColumnStart; applyImp(CssProperty.GRID_COLUMN_START) }
            if (canOverride(CssProperty.GRID_COLUMN_END)) { _gridColumnEnd = other._gridColumnEnd; applyImp(CssProperty.GRID_COLUMN_END) }
            if (canOverride(CssProperty.GRID_ROW)) { _gridRow = other._gridRow; applyImp(CssProperty.GRID_ROW) }
            if (canOverride(CssProperty.GRID_ROW_START)) { _gridRowStart = other._gridRowStart; applyImp(CssProperty.GRID_ROW_START) }
            if (canOverride(CssProperty.GRID_ROW_END)) { _gridRowEnd = other._gridRowEnd; applyImp(CssProperty.GRID_ROW_END) }
            if (canOverride(CssProperty.GRID_AUTO_FLOW)) { _gridAutoFlow = other._gridAutoFlow; applyImp(CssProperty.GRID_AUTO_FLOW) }
            if (canOverride(CssProperty.GRID_AUTO_ROWS)) { _gridAutoRows = other._gridAutoRows; applyImp(CssProperty.GRID_AUTO_ROWS) }
            if (canOverride(CssProperty.GRID_AUTO_COLUMNS)) { _gridAutoColumns = other._gridAutoColumns; applyImp(CssProperty.GRID_AUTO_COLUMNS) }
            if (canOverride(CssProperty.JUSTIFY_ITEMS)) { _justifyItems = other._justifyItems; applyImp(CssProperty.JUSTIFY_ITEMS) }
            if (canOverride(CssProperty.JUSTIFY_SELF)) { _justifySelf = other._justifySelf; applyImp(CssProperty.JUSTIFY_SELF) }
            if (canOverride(CssProperty.OVERFLOW)) {
                _overflow = other._overflow
                applyImp(CssProperty.OVERFLOW)
                val overflowImp = other.isImportant(CssProperty.OVERFLOW)
                if (!other.hasProperty(CssProperty.OVERFLOW_X) &&
                    (!respectImportant || !isImportant(CssProperty.OVERFLOW_X) || overflowImp)
                ) {
                    _overflowX = other._overflow
                    setActiveBit(CssProperty.OVERFLOW_X, other._overflow != null)
                    if (overflowImp) setImportantBit(CssProperty.OVERFLOW_X, true)
                }
                if (!other.hasProperty(CssProperty.OVERFLOW_Y) &&
                    (!respectImportant || !isImportant(CssProperty.OVERFLOW_Y) || overflowImp)
                ) {
                    _overflowY = other._overflow
                    setActiveBit(CssProperty.OVERFLOW_Y, other._overflow != null)
                    if (overflowImp) setImportantBit(CssProperty.OVERFLOW_Y, true)
                }
            }
            if (canOverride(CssProperty.OVERFLOW_X)) { _overflowX = other._overflowX; applyImp(CssProperty.OVERFLOW_X) }
            if (canOverride(CssProperty.OVERFLOW_Y)) { _overflowY = other._overflowY; applyImp(CssProperty.OVERFLOW_Y) }
            if (canOverride(CssProperty.CURSOR)) { _cursor = other._cursor; applyImp(CssProperty.CURSOR) }
            if (canOverride(CssProperty.POINTER_EVENTS)) { _pointerEvents = other._pointerEvents; applyImp(CssProperty.POINTER_EVENTS) }
            if (canOverride(CssProperty.USER_SELECT)) { _userSelect = other._userSelect; applyImp(CssProperty.USER_SELECT) }
            if (canOverride(CssProperty.OBJECT_FIT)) { _objectFit = other._objectFit; applyImp(CssProperty.OBJECT_FIT) }
            if (canOverride(CssProperty.ASPECT_RATIO)) { _aspectRatio = other._aspectRatio; applyImp(CssProperty.ASPECT_RATIO) }
            if (canOverride(CssProperty.Z_INDEX)) { _zIndex = other._zIndex; applyImp(CssProperty.Z_INDEX) }
            if (canOverride(CssProperty.TRANSFORM)) { _transform = other._transform; applyImp(CssProperty.TRANSFORM) }
            if (canOverride(CssProperty.TRANSFORM_ORIGIN)) { _transformOrigin = other._transformOrigin; applyImp(CssProperty.TRANSFORM_ORIGIN) }
            if (canOverride(CssProperty.TRANSITION)) { _transitions = other._transitions; applyImp(CssProperty.TRANSITION) }
            if (canOverride(CssProperty.TRANSITION_PROPERTY)) { _transitionProperties = other._transitionProperties; applyImp(CssProperty.TRANSITION_PROPERTY) }
            if (canOverride(CssProperty.TRANSITION_DURATION)) { _transitionDurations = other._transitionDurations; applyImp(CssProperty.TRANSITION_DURATION) }
            if (canOverride(CssProperty.TRANSITION_TIMING_FUNCTION)) { _transitionTimingFunctions = other._transitionTimingFunctions; applyImp(CssProperty.TRANSITION_TIMING_FUNCTION) }
            if (canOverride(CssProperty.TRANSITION_DELAY)) { _transitionDelays = other._transitionDelays; applyImp(CssProperty.TRANSITION_DELAY) }
            if (canOverride(CssProperty.ANIMATION)) { _animations = other._animations; applyImp(CssProperty.ANIMATION) }
            if (canOverride(CssProperty.ANIMATION_NAME)) { _animationNames = other._animationNames; applyImp(CssProperty.ANIMATION_NAME) }
            if (canOverride(CssProperty.ANIMATION_DURATION)) { _animationDurations = other._animationDurations; applyImp(CssProperty.ANIMATION_DURATION) }
            if (canOverride(CssProperty.ANIMATION_TIMING_FUNCTION)) { _animationTimingFunctions = other._animationTimingFunctions; applyImp(CssProperty.ANIMATION_TIMING_FUNCTION) }
            if (canOverride(CssProperty.ANIMATION_DELAY)) { _animationDelays = other._animationDelays; applyImp(CssProperty.ANIMATION_DELAY) }
            if (canOverride(CssProperty.ANIMATION_ITERATION_COUNT)) { _animationIterationCounts = other._animationIterationCounts; applyImp(CssProperty.ANIMATION_ITERATION_COUNT) }
            if (canOverride(CssProperty.ANIMATION_DIRECTION)) { _animationDirections = other._animationDirections; applyImp(CssProperty.ANIMATION_DIRECTION) }
            if (canOverride(CssProperty.ANIMATION_FILL_MODE)) { _animationFillModes = other._animationFillModes; applyImp(CssProperty.ANIMATION_FILL_MODE) }
            if (canOverride(CssProperty.ANIMATION_PLAY_STATE)) { _animationPlayStates = other._animationPlayStates; applyImp(CssProperty.ANIMATION_PLAY_STATE) }
            if (canOverride(CssProperty.FILTER)) { _filter = other._filter; applyImp(CssProperty.FILTER) }
            if (canOverride(CssProperty.BACKDROP_FILTER)) { _backdropFilter = other._backdropFilter; applyImp(CssProperty.BACKDROP_FILTER) }
            if (canOverride(CssProperty.LIST_STYLE_TYPE)) { _listStyleType = other._listStyleType; applyImp(CssProperty.LIST_STYLE_TYPE) }
            if (canOverride(CssProperty.CONTENT)) { _content = other._content; applyImp(CssProperty.CONTENT) }
            if (canOverride(CssProperty.BORDER_COLLAPSE)) { _borderCollapse = other._borderCollapse; applyImp(CssProperty.BORDER_COLLAPSE) }
            if (canOverride(CssProperty.BORDER_SPACING)) { _borderSpacing = other._borderSpacing; applyImp(CssProperty.BORDER_SPACING) }
            other._customProperties?.let { otherCustom ->
                if (otherCustom.isNotEmpty()) {
                    val map = _customProperties ?: LinkedHashMap<String, CssCustomPropertyValue>().also { _customProperties = it }
                    map.putAll(otherCustom)
                }
            }
        } finally {
            suppressInternalNotifications = prevSuppress
            lastMarkedProperty = null
        }
        if (!suppressInternalNotifications) {
            onChange?.invoke()
        }
    }

    /**
     * Returns a copy of this [ComponentStyle] filtered for a standard component on a system backend.
     */
    fun copyFilteredForSystemComponent(
        allowTypography: Boolean,
        allowAestheticSkin: Boolean,
        allowFilter: Boolean = allowAestheticSkin
    ): ComponentStyle {
        val copy = ComponentStyle()
        if (allowAestheticSkin) {
            copy.copyFrom(this)
            return copy
        }
        val (maskLow, maskHigh) = ComputedStyle.systemFilterBitmasks(allowTypography, allowFilter = allowFilter)
        val maskExt = ComputedStyle.systemFilterExtBitmask(allowTypography)
        copy.activeBitmaskLow = activeBitmaskLow and maskLow
        copy.activeBitmaskHigh = activeBitmaskHigh and maskHigh
        copy.activeBitmaskExt = activeBitmaskExt and maskExt
        copy.importantBitmaskLow = importantBitmaskLow and maskLow
        copy.importantBitmaskHigh = importantBitmaskHigh and maskHigh
        copy.importantBitmaskExt = importantBitmaskExt and maskExt

        copy._gridTemplateColumns = _gridTemplateColumns
        copy._gridTemplateRows = _gridTemplateRows
        copy._gridTemplateAreas = _gridTemplateAreas
        copy._gridArea = _gridArea
        copy._gridColumn = _gridColumn
        copy._gridColumnStart = _gridColumnStart
        copy._gridColumnEnd = _gridColumnEnd
        copy._gridRow = _gridRow
        copy._gridRowStart = _gridRowStart
        copy._gridRowEnd = _gridRowEnd
        copy._gridAutoFlow = _gridAutoFlow
        copy._gridAutoRows = _gridAutoRows
        copy._gridAutoColumns = _gridAutoColumns
        copy._justifyItems = _justifyItems
        copy._justifySelf = _justifySelf
        copy._customProperties = _customProperties?.let { LinkedHashMap(it) }

        copy._display = _display
        copy._visibility = _visibility
        copy._position = _position
        copy._top = _top
        copy._right = _right
        copy._bottom = _bottom
        copy._left = _left
        copy._width = _width
        copy._height = _height
        copy._minWidth = _minWidth
        copy._minHeight = _minHeight
        copy._maxWidth = _maxWidth
        copy._maxHeight = _maxHeight
        copy._aspectRatio = _aspectRatio
        copy._boxSizing = _boxSizing
        copy._padding = _padding
        copy._paddingTop = _paddingTop
        copy._paddingRight = _paddingRight
        copy._paddingBottom = _paddingBottom
        copy._paddingLeft = _paddingLeft
        copy._margin = _margin
        copy._marginTop = _marginTop
        copy._marginRight = _marginRight
        copy._marginBottom = _marginBottom
        copy._marginLeft = _marginLeft
        copy._floatSide = _floatSide
        copy._clearSide = _clearSide
        copy._verticalAlign = _verticalAlign
        copy._flexDirection = _flexDirection
        copy._flexWrap = _flexWrap
        copy._justifyContent = _justifyContent
        copy._alignItems = _alignItems
        copy._alignSelf = _alignSelf
        copy._alignContent = _alignContent
        copy._flexGrow = _flexGrow
        copy._flexShrink = _flexShrink
        copy._flexBasis = _flexBasis
        copy._order = _order
        copy._gap = _gap
        copy._rowGap = _rowGap
        copy._columnGap = _columnGap
        copy._overflow = _overflow
        copy._overflowX = _overflowX
        copy._overflowY = _overflowY
        copy._zIndex = _zIndex
        copy._opacity = _opacity
        copy._cursor = _cursor
        copy._pointerEvents = _pointerEvents
        copy._userSelect = _userSelect
        copy._objectFit = _objectFit
        copy._transform = _transform
        copy._transformOrigin = _transformOrigin
        copy._transitions = _transitions
        copy._transitionProperties = _transitionProperties
        copy._transitionDurations = _transitionDurations
        copy._transitionTimingFunctions = _transitionTimingFunctions
        copy._transitionDelays = _transitionDelays
        copy._animations = _animations
        copy._animationNames = _animationNames
        copy._animationDurations = _animationDurations
        copy._animationTimingFunctions = _animationTimingFunctions
        copy._animationDelays = _animationDelays
        copy._animationIterationCounts = _animationIterationCounts
        copy._animationDirections = _animationDirections
        copy._animationFillModes = _animationFillModes
        copy._animationPlayStates = _animationPlayStates
        copy._borderCollapse = _borderCollapse
        copy._borderSpacing = _borderSpacing

        if (allowTypography) {
            copy._color = _color
            copy._fontFamily = _fontFamily
            copy._fontSize = _fontSize
            copy._fontWeight = _fontWeight
            copy._fontWeightNumericOverride = _fontWeightNumericOverride
            copy._fontStyle = _fontStyle
            copy._lineHeight = _lineHeight
            copy._letterSpacing = _letterSpacing
            copy._textAlign = _textAlign
            copy._textDecoration = _textDecoration
            copy._textTransform = _textTransform
            copy._textOverflow = _textOverflow
            copy._whiteSpace = _whiteSpace
            copy._wordBreak = _wordBreak
            copy._textIndent = _textIndent
            copy._listStyleType = _listStyleType
        }
        if (allowFilter) {
            copy._filter = _filter
        }
        return copy
    }

    private fun applyVisualAndPositionPropertyToComputed(
        property: CssProperty,
        current: ComputedStyle,
        sheetBase: ComputedStyle?
    ): ComputedStyle? = when (property) {
        CssProperty.BACKGROUND_COLOR -> current.copy(backgroundColor = _backgroundColor ?: sheetBase?.backgroundColor)
        CssProperty.BACKGROUND_IMAGE -> current.copy(backgroundImage = _backgroundImage ?: sheetBase?.backgroundImage)
        CssProperty.BACKGROUND_SIZE -> current.copy(backgroundSize = _backgroundSize ?: sheetBase?.backgroundSize)
        CssProperty.BACKGROUND_POSITION -> current.copy(backgroundPosition = _backgroundPosition ?: sheetBase?.backgroundPosition)
        CssProperty.BACKGROUND_REPEAT -> current.copy(backgroundRepeat = _backgroundRepeat ?: sheetBase?.backgroundRepeat)
        CssProperty.BACKGROUND_ATTACHMENT -> current.copy(backgroundAttachment = _backgroundAttachment ?: sheetBase?.backgroundAttachment)
        CssProperty.BACKGROUND_CLIP -> current.copy(backgroundClip = _backgroundClip ?: sheetBase?.backgroundClip)
        CssProperty.BACKGROUND_ORIGIN -> current.copy(backgroundOrigin = _backgroundOrigin ?: sheetBase?.backgroundOrigin)
        CssProperty.COLOR -> current.copy(textColor = _color ?: sheetBase?.textColor)
        CssProperty.ACCENT_COLOR -> current.copy(accentColor = _accentColor ?: sheetBase?.accentColor)
        CssProperty.OPACITY -> current.copy(opacity = _opacity ?: sheetBase?.opacity ?: 1.0f)
        CssProperty.DISPLAY -> current.copy(display = _display ?: sheetBase?.display)
        CssProperty.VISIBILITY -> current.copy(visibility = _visibility ?: sheetBase?.visibility)
        CssProperty.POSITION -> current.copy(position = _position ?: sheetBase?.position)
        CssProperty.TOP -> current.copy(top = _top ?: sheetBase?.top)
        CssProperty.RIGHT -> current.copy(right = _right ?: sheetBase?.right)
        CssProperty.BOTTOM -> current.copy(bottom = _bottom ?: sheetBase?.bottom)
        CssProperty.LEFT -> current.copy(left = _left ?: sheetBase?.left)
        CssProperty.WIDTH -> current.copy(width = _width ?: sheetBase?.width)
        CssProperty.HEIGHT -> current.copy(height = _height ?: sheetBase?.height)
        CssProperty.MIN_WIDTH -> current.copy(minWidth = _minWidth ?: sheetBase?.minWidth)
        CssProperty.MIN_HEIGHT -> current.copy(minHeight = _minHeight ?: sheetBase?.minHeight)
        CssProperty.MAX_WIDTH -> current.copy(maxWidth = _maxWidth ?: sheetBase?.maxWidth)
        CssProperty.MAX_HEIGHT -> current.copy(maxHeight = _maxHeight ?: sheetBase?.maxHeight)
        CssProperty.MARGIN -> current.copy(margin = _margin ?: sheetBase?.margin)
        CssProperty.MARGIN_TOP -> current.copy(marginTop = _marginTop ?: sheetBase?.marginTop)
        CssProperty.MARGIN_RIGHT -> current.copy(marginRight = _marginRight ?: sheetBase?.marginRight)
        CssProperty.MARGIN_BOTTOM -> current.copy(marginBottom = _marginBottom ?: sheetBase?.marginBottom)
        CssProperty.MARGIN_LEFT -> current.copy(marginLeft = _marginLeft ?: sheetBase?.marginLeft)
        CssProperty.PADDING -> current.copy(padding = _padding ?: sheetBase?.padding)
        CssProperty.PADDING_TOP -> current.copy(paddingTop = _paddingTop ?: sheetBase?.paddingTop)
        CssProperty.PADDING_RIGHT -> current.copy(paddingRight = _paddingRight ?: sheetBase?.paddingRight)
        CssProperty.PADDING_BOTTOM -> current.copy(paddingBottom = _paddingBottom ?: sheetBase?.paddingBottom)
        CssProperty.PADDING_LEFT -> current.copy(paddingLeft = _paddingLeft ?: sheetBase?.paddingLeft)
        CssProperty.BOX_SIZING -> current.copy(boxSizing = _boxSizing ?: sheetBase?.boxSizing)
        CssProperty.FLOAT -> current.copy(floatSide = _floatSide ?: sheetBase?.floatSide)
        CssProperty.CLEAR -> current.copy(clearSide = _clearSide ?: sheetBase?.clearSide)
        else -> null
    }

    private fun applyBorderAndShadowPropertyToComputed(
        property: CssProperty,
        current: ComputedStyle,
        sheetBase: ComputedStyle?
    ): ComputedStyle? = when (property) {
        CssProperty.BORDER_WIDTH -> current.copy(
            borderWidth = _borderWidth ?: sheetBase?.borderWidth,
            borderTopWidth = _borderTopWidth ?: _borderWidth?.top ?: sheetBase?.borderTopWidth,
            borderRightWidth = _borderRightWidth ?: _borderWidth?.right ?: sheetBase?.borderRightWidth,
            borderBottomWidth = _borderBottomWidth ?: _borderWidth?.bottom ?: sheetBase?.borderBottomWidth,
            borderLeftWidth = _borderLeftWidth ?: _borderWidth?.left ?: sheetBase?.borderLeftWidth
        )
        CssProperty.BORDER_TOP_WIDTH -> current.copy(borderTopWidth = _borderTopWidth ?: _borderWidth?.top ?: sheetBase?.borderTopWidth)
        CssProperty.BORDER_RIGHT_WIDTH -> current.copy(borderRightWidth = _borderRightWidth ?: _borderWidth?.right ?: sheetBase?.borderRightWidth)
        CssProperty.BORDER_BOTTOM_WIDTH -> current.copy(borderBottomWidth = _borderBottomWidth ?: _borderWidth?.bottom ?: sheetBase?.borderBottomWidth)
        CssProperty.BORDER_LEFT_WIDTH -> current.copy(borderLeftWidth = _borderLeftWidth ?: _borderWidth?.left ?: sheetBase?.borderLeftWidth)
        CssProperty.BORDER_STYLE -> current.copy(borderStyle = _borderStyle ?: sheetBase?.borderStyle)
        CssProperty.BORDER_TOP_STYLE -> current.copy(borderTopStyle = _borderTopStyle ?: sheetBase?.borderTopStyle)
        CssProperty.BORDER_RIGHT_STYLE -> current.copy(borderRightStyle = _borderRightStyle ?: sheetBase?.borderRightStyle)
        CssProperty.BORDER_BOTTOM_STYLE -> current.copy(borderBottomStyle = _borderBottomStyle ?: sheetBase?.borderBottomStyle)
        CssProperty.BORDER_LEFT_STYLE -> current.copy(borderLeftStyle = _borderLeftStyle ?: sheetBase?.borderLeftStyle)
        CssProperty.BORDER_COLOR -> current.copy(
            borderColor = _borderColor ?: sheetBase?.borderColor,
            borderTopColor = _borderTopColor ?: _borderColor ?: sheetBase?.borderTopColor,
            borderRightColor = _borderRightColor ?: _borderColor ?: sheetBase?.borderRightColor,
            borderBottomColor = _borderBottomColor ?: _borderColor ?: sheetBase?.borderBottomColor,
            borderLeftColor = _borderLeftColor ?: _borderColor ?: sheetBase?.borderLeftColor
        )
        CssProperty.BORDER_TOP_COLOR -> current.copy(borderTopColor = _borderTopColor ?: sheetBase?.borderTopColor)
        CssProperty.BORDER_RIGHT_COLOR -> current.copy(borderRightColor = _borderRightColor ?: sheetBase?.borderRightColor)
        CssProperty.BORDER_BOTTOM_COLOR -> current.copy(borderBottomColor = _borderBottomColor ?: sheetBase?.borderBottomColor)
        CssProperty.BORDER_LEFT_COLOR -> current.copy(borderLeftColor = _borderLeftColor ?: sheetBase?.borderLeftColor)
        CssProperty.BORDER_RADIUS -> current.copy(borderRadius = _borderRadius ?: sheetBase?.borderRadius)
        CssProperty.OUTLINE_WIDTH -> current.copy(
            outlineWidth = _outlineWidth ?: sheetBase?.outlineWidth,
            focusRingWidth = _focusRingWidth ?: _outlineWidth ?: sheetBase?.focusRingWidth
        )
        CssProperty.OUTLINE_STYLE -> current.copy(outlineStyle = _outlineStyle ?: sheetBase?.outlineStyle)
        CssProperty.OUTLINE_COLOR -> current.copy(
            outlineColor = _outlineColor ?: sheetBase?.outlineColor,
            focusRingColor = _focusRingColor ?: _outlineColor ?: sheetBase?.focusRingColor
        )
        CssProperty.OUTLINE_OFFSET -> current.copy(outlineOffset = _outlineOffset ?: sheetBase?.outlineOffset)
        CssProperty.BORDER_COLLAPSE -> current.copy(borderCollapse = _borderCollapse ?: sheetBase?.borderCollapse)
        CssProperty.BORDER_SPACING -> current.copy(borderSpacing = _borderSpacing ?: sheetBase?.borderSpacing)
        CssProperty.BOX_SHADOW -> current.copy(boxShadow = _boxShadow ?: sheetBase?.boxShadow)
        CssProperty.TEXT_SHADOW -> current.copy(textShadow = _textShadow ?: sheetBase?.textShadow)
        else -> null
    }

    private fun applyTypographyAndFlexPropertyToComputed(
        property: CssProperty,
        current: ComputedStyle,
        sheetBase: ComputedStyle?
    ): ComputedStyle? = when (property) {
        CssProperty.FONT_FAMILY -> current.copy(fontFamily = _fontFamily ?: sheetBase?.fontFamily)
        CssProperty.FONT_SIZE -> current.copy(fontSize = _fontSize ?: sheetBase?.fontSize)
        CssProperty.FONT_WEIGHT -> current.copy(
            fontWeight = _fontWeight ?: sheetBase?.fontWeight,
            fontWeightNumeric = fontWeightNumeric ?: sheetBase?.fontWeightNumeric
        )
        CssProperty.FONT_STYLE -> current.copy(fontStyle = _fontStyle ?: sheetBase?.fontStyle)
        CssProperty.LINE_HEIGHT -> current.copy(lineHeight = _lineHeight ?: sheetBase?.lineHeight)
        CssProperty.LETTER_SPACING -> current.copy(letterSpacing = _letterSpacing ?: sheetBase?.letterSpacing)
        CssProperty.TEXT_ALIGN -> current.copy(textAlign = _textAlign ?: sheetBase?.textAlign)
        CssProperty.TEXT_DECORATION -> current.copy(textDecoration = _textDecoration ?: sheetBase?.textDecoration)
        CssProperty.TEXT_TRANSFORM -> current.copy(textTransform = _textTransform ?: sheetBase?.textTransform)
        CssProperty.TEXT_OVERFLOW -> current.copy(textOverflow = _textOverflow ?: sheetBase?.textOverflow)
        CssProperty.WHITE_SPACE -> current.copy(whiteSpace = _whiteSpace ?: sheetBase?.whiteSpace)
        CssProperty.WORD_BREAK -> current.copy(wordBreak = _wordBreak ?: sheetBase?.wordBreak)
        CssProperty.VERTICAL_ALIGN -> current.copy(verticalAlign = _verticalAlign ?: sheetBase?.verticalAlign)
        CssProperty.TEXT_INDENT -> current.copy(textIndent = _textIndent ?: sheetBase?.textIndent)
        CssProperty.FLEX_DIRECTION -> current.copy(flexDirection = _flexDirection ?: sheetBase?.flexDirection)
        CssProperty.FLEX_WRAP -> current.copy(flexWrap = _flexWrap ?: sheetBase?.flexWrap)
        CssProperty.JUSTIFY_CONTENT -> current.copy(justifyContent = _justifyContent ?: sheetBase?.justifyContent)
        CssProperty.ALIGN_ITEMS -> current.copy(alignItems = _alignItems ?: sheetBase?.alignItems)
        CssProperty.ALIGN_SELF -> current.copy(alignSelf = _alignSelf ?: sheetBase?.alignSelf)
        CssProperty.ALIGN_CONTENT -> current.copy(alignContent = _alignContent ?: sheetBase?.alignContent)
        CssProperty.FLEX_GROW -> current.copy(flexGrow = _flexGrow ?: sheetBase?.flexGrow)
        CssProperty.FLEX_SHRINK -> current.copy(flexShrink = _flexShrink ?: sheetBase?.flexShrink)
        CssProperty.FLEX_BASIS -> current.copy(flexBasis = _flexBasis ?: sheetBase?.flexBasis)
        CssProperty.ORDER -> current.copy(order = _order ?: sheetBase?.order)
        CssProperty.GAP -> current.copy(gap = _gap ?: sheetBase?.gap)
        CssProperty.ROW_GAP -> current.copy(rowGap = _rowGap ?: sheetBase?.rowGap)
        CssProperty.COLUMN_GAP -> current.copy(columnGap = _columnGap ?: sheetBase?.columnGap)
        CssProperty.GRID_TEMPLATE_COLUMNS -> current.copy(gridTemplateColumns = _gridTemplateColumns ?: sheetBase?.gridTemplateColumns)
        CssProperty.GRID_TEMPLATE_ROWS -> current.copy(gridTemplateRows = _gridTemplateRows ?: sheetBase?.gridTemplateRows)
        CssProperty.GRID_TEMPLATE_AREAS -> current.copy(gridTemplateAreas = _gridTemplateAreas ?: sheetBase?.gridTemplateAreas)
        CssProperty.GRID_AREA -> current.copy(gridArea = _gridArea ?: sheetBase?.gridArea)
        CssProperty.GRID_COLUMN -> current.copy(gridColumn = _gridColumn ?: sheetBase?.gridColumn)
        CssProperty.GRID_COLUMN_START -> current.copy(gridColumnStart = _gridColumnStart ?: sheetBase?.gridColumnStart)
        CssProperty.GRID_COLUMN_END -> current.copy(gridColumnEnd = _gridColumnEnd ?: sheetBase?.gridColumnEnd)
        CssProperty.GRID_ROW -> current.copy(gridRow = _gridRow ?: sheetBase?.gridRow)
        CssProperty.GRID_ROW_START -> current.copy(gridRowStart = _gridRowStart ?: sheetBase?.gridRowStart)
        CssProperty.GRID_ROW_END -> current.copy(gridRowEnd = _gridRowEnd ?: sheetBase?.gridRowEnd)
        CssProperty.GRID_AUTO_FLOW -> current.copy(gridAutoFlow = _gridAutoFlow ?: sheetBase?.gridAutoFlow)
        CssProperty.GRID_AUTO_ROWS -> current.copy(gridAutoRows = _gridAutoRows ?: sheetBase?.gridAutoRows)
        CssProperty.GRID_AUTO_COLUMNS -> current.copy(gridAutoColumns = _gridAutoColumns ?: sheetBase?.gridAutoColumns)
        CssProperty.JUSTIFY_ITEMS -> current.copy(justifyItems = _justifyItems ?: sheetBase?.justifyItems)
        CssProperty.JUSTIFY_SELF -> current.copy(justifySelf = _justifySelf ?: sheetBase?.justifySelf)
        else -> null
    }

    private fun applyOverflowAndTransformPropertyToComputed(
        property: CssProperty,
        current: ComputedStyle,
        sheetBase: ComputedStyle?
    ): ComputedStyle? = when (property) {
        CssProperty.OVERFLOW -> current.copy(
            overflow = _overflow ?: sheetBase?.overflow,
            overflowX = _overflowX ?: _overflow ?: sheetBase?.overflowX,
            overflowY = _overflowY ?: _overflow ?: sheetBase?.overflowY
        )
        CssProperty.OVERFLOW_X -> current.copy(overflowX = _overflowX ?: sheetBase?.overflowX)
        CssProperty.OVERFLOW_Y -> current.copy(overflowY = _overflowY ?: sheetBase?.overflowY)
        CssProperty.CURSOR -> current.copy(cursor = _cursor ?: sheetBase?.cursor)
        CssProperty.POINTER_EVENTS -> current.copy(pointerEvents = _pointerEvents ?: sheetBase?.pointerEvents)
        CssProperty.USER_SELECT -> current.copy(userSelect = _userSelect ?: sheetBase?.userSelect)
        CssProperty.OBJECT_FIT -> current.copy(objectFit = _objectFit ?: sheetBase?.objectFit)
        CssProperty.ASPECT_RATIO -> current.copy(aspectRatio = _aspectRatio ?: sheetBase?.aspectRatio)
        CssProperty.Z_INDEX -> current.copy(zIndex = _zIndex ?: sheetBase?.zIndex)
        CssProperty.TRANSFORM -> current.copy(transform = _transform ?: sheetBase?.transform)
        CssProperty.TRANSFORM_ORIGIN -> current.copy(transformOrigin = _transformOrigin ?: sheetBase?.transformOrigin)
        CssProperty.TRANSITION -> current.copy(transitions = _transitions ?: sheetBase?.transitions)
        CssProperty.TRANSITION_PROPERTY -> current.copy(transitionProperties = _transitionProperties ?: sheetBase?.transitionProperties)
        CssProperty.TRANSITION_DURATION -> current.copy(transitionDurations = _transitionDurations ?: sheetBase?.transitionDurations)
        CssProperty.TRANSITION_TIMING_FUNCTION -> current.copy(transitionTimingFunctions = _transitionTimingFunctions ?: sheetBase?.transitionTimingFunctions)
        CssProperty.TRANSITION_DELAY -> current.copy(transitionDelays = _transitionDelays ?: sheetBase?.transitionDelays)
        CssProperty.ANIMATION -> current.copy(animations = _animations ?: sheetBase?.animations)
        CssProperty.ANIMATION_NAME -> current.copy(animationNames = _animationNames ?: sheetBase?.animationNames)
        CssProperty.ANIMATION_DURATION -> current.copy(animationDurations = _animationDurations ?: sheetBase?.animationDurations)
        CssProperty.ANIMATION_TIMING_FUNCTION -> current.copy(animationTimingFunctions = _animationTimingFunctions ?: sheetBase?.animationTimingFunctions)
        CssProperty.ANIMATION_DELAY -> current.copy(animationDelays = _animationDelays ?: sheetBase?.animationDelays)
        CssProperty.ANIMATION_ITERATION_COUNT -> current.copy(animationIterationCounts = _animationIterationCounts ?: sheetBase?.animationIterationCounts)
        CssProperty.ANIMATION_DIRECTION -> current.copy(animationDirections = _animationDirections ?: sheetBase?.animationDirections)
        CssProperty.ANIMATION_FILL_MODE -> current.copy(animationFillModes = _animationFillModes ?: sheetBase?.animationFillModes)
        CssProperty.ANIMATION_PLAY_STATE -> current.copy(animationPlayStates = _animationPlayStates ?: sheetBase?.animationPlayStates)
        CssProperty.FILTER -> current.copy(filter = _filter ?: sheetBase?.filter)
        CssProperty.BACKDROP_FILTER -> current.copy(backdropFilter = _backdropFilter ?: sheetBase?.backdropFilter)
        CssProperty.LIST_STYLE_TYPE -> current.copy(listStyleType = _listStyleType ?: sheetBase?.listStyleType)
        CssProperty.CONTENT -> current.copy(content = _content ?: sheetBase?.content)
        else -> null
    }

    /**
     * Incrementally updates a single [CssProperty] on [current] from this [ComponentStyle],
     * falling back to [sheetBase] when the property was cleared (`null`).
     */
    fun applySinglePropertyToComputed(
        property: CssProperty,
        current: ComputedStyle,
        sheetBase: ComputedStyle? = null
    ): ComputedStyle {
        val imp = isImportant(property)
        val present = hasProperty(property)
        val ord = property.ordinal
        val baseHas = sheetBase?.hasProperty(property) == true
        val baseImp = sheetBase?.isImportant(property) == true
        val nextActLow = if (ord < 64) {
            val mask = 1L shl ord
            if (present || baseHas) current.activeBitmaskLow or mask else current.activeBitmaskLow and mask.inv()
        } else current.activeBitmaskLow
        val nextActHigh = if (ord in 64 until 128) {
            val mask = 1L shl (ord - 64)
            if (present || baseHas) current.activeBitmaskHigh or mask else current.activeBitmaskHigh and mask.inv()
        } else current.activeBitmaskHigh
        val nextActExt = if (ord >= 128) {
            val mask = 1L shl (ord - 128)
            if (present || baseHas) current.activeBitmaskExt or mask else current.activeBitmaskExt and mask.inv()
        } else current.activeBitmaskExt
        val nextImpLow = if (ord < 64) {
            val mask = 1L shl ord
            if ((present && imp) || (!present && baseImp)) current.importantBitmaskLow or mask else current.importantBitmaskLow and mask.inv()
        } else current.importantBitmaskLow
        val nextImpHigh = if (ord in 64 until 128) {
            val mask = 1L shl (ord - 64)
            if ((present && imp) || (!present && baseImp)) current.importantBitmaskHigh or mask else current.importantBitmaskHigh and mask.inv()
        } else current.importantBitmaskHigh
        val nextImpExt = if (ord >= 128) {
            val mask = 1L shl (ord - 128)
            if ((present && imp) || (!present && baseImp)) current.importantBitmaskExt or mask else current.importantBitmaskExt and mask.inv()
        } else current.importantBitmaskExt

        val updated = applyVisualAndPositionPropertyToComputed(property, current, sheetBase)
            ?: applyBorderAndShadowPropertyToComputed(property, current, sheetBase)
            ?: applyTypographyAndFlexPropertyToComputed(property, current, sheetBase)
            ?: applyOverflowAndTransformPropertyToComputed(property, current, sheetBase)
            ?: current

        return updated.copy(
            activeBitmaskLow = nextActLow,
            activeBitmaskHigh = nextActHigh,
            activeBitmaskExt = nextActExt,
            importantBitmaskLow = nextImpLow,
            importantBitmaskHigh = nextImpHigh,
            importantBitmaskExt = nextImpExt
        )
    }

    /**
     * Converts this [ComponentStyle] into a strongly-typed [ComputedStyle], optionally merging on top of
     * [base] while respecting `!important` flags on [base].
     */
    fun toComputedStyle(base: ComputedStyle? = null): ComputedStyle {
        val baseStyle = base ?: ComputedStyle.EMPTY
        if (isEmpty()) return baseStyle

        fun canOverride(prop: CssProperty): Boolean {
            if (!hasProperty(prop)) return false
            return !baseStyle.isImportant(prop) || isImportant(prop)
        }
        val canCascadeOverflowX = canOverride(CssProperty.OVERFLOW) && _overflow != null &&
            (!baseStyle.isImportant(CssProperty.OVERFLOW_X) || isImportant(CssProperty.OVERFLOW))
        val canCascadeOverflowY = canOverride(CssProperty.OVERFLOW) && _overflow != null &&
            (!baseStyle.isImportant(CssProperty.OVERFLOW_Y) || isImportant(CssProperty.OVERFLOW))

        return ComputedStyle(
            backgroundColor = if (canOverride(CssProperty.BACKGROUND_COLOR)) _backgroundColor ?: baseStyle.backgroundColor else baseStyle.backgroundColor,
            textColor = if (canOverride(CssProperty.COLOR)) _color ?: baseStyle.textColor else baseStyle.textColor,
            borderColor = if (canOverride(CssProperty.BORDER_COLOR)) _borderColor ?: baseStyle.borderColor else baseStyle.borderColor,
            borderTopColor = if (canOverride(CssProperty.BORDER_TOP_COLOR) || canOverride(CssProperty.BORDER_COLOR)) _borderTopColor ?: _borderColor ?: baseStyle.borderTopColor else baseStyle.borderTopColor,
            borderRightColor = if (canOverride(CssProperty.BORDER_RIGHT_COLOR) || canOverride(CssProperty.BORDER_COLOR)) _borderRightColor ?: _borderColor ?: baseStyle.borderRightColor else baseStyle.borderRightColor,
            borderBottomColor = if (canOverride(CssProperty.BORDER_BOTTOM_COLOR) || canOverride(CssProperty.BORDER_COLOR)) _borderBottomColor ?: _borderColor ?: baseStyle.borderBottomColor else baseStyle.borderBottomColor,
            borderLeftColor = if (canOverride(CssProperty.BORDER_LEFT_COLOR) || canOverride(CssProperty.BORDER_COLOR)) _borderLeftColor ?: _borderColor ?: baseStyle.borderLeftColor else baseStyle.borderLeftColor,
            accentColor = if (canOverride(CssProperty.ACCENT_COLOR)) _accentColor ?: baseStyle.accentColor else baseStyle.accentColor,
            outlineColor = if (canOverride(CssProperty.OUTLINE_COLOR)) _outlineColor ?: baseStyle.outlineColor else baseStyle.outlineColor,
            focusRingColor = if (canOverride(CssProperty.OUTLINE_COLOR)) _focusRingColor ?: _outlineColor ?: baseStyle.focusRingColor else baseStyle.focusRingColor,
            focusRingWidth = if (canOverride(CssProperty.OUTLINE_WIDTH)) _focusRingWidth ?: _outlineWidth ?: baseStyle.focusRingWidth else baseStyle.focusRingWidth,
            backgroundImage = if (canOverride(CssProperty.BACKGROUND_IMAGE)) _backgroundImage ?: baseStyle.backgroundImage else baseStyle.backgroundImage,
            backgroundRepeat = if (canOverride(CssProperty.BACKGROUND_REPEAT)) _backgroundRepeat ?: baseStyle.backgroundRepeat else baseStyle.backgroundRepeat,
            backgroundAttachment = if (canOverride(CssProperty.BACKGROUND_ATTACHMENT)) _backgroundAttachment ?: baseStyle.backgroundAttachment else baseStyle.backgroundAttachment,
            backgroundPosition = if (canOverride(CssProperty.BACKGROUND_POSITION)) _backgroundPosition ?: baseStyle.backgroundPosition else baseStyle.backgroundPosition,
            backgroundSize = if (canOverride(CssProperty.BACKGROUND_SIZE)) _backgroundSize ?: baseStyle.backgroundSize else baseStyle.backgroundSize,
            backgroundClip = if (canOverride(CssProperty.BACKGROUND_CLIP)) _backgroundClip ?: baseStyle.backgroundClip else baseStyle.backgroundClip,
            backgroundOrigin = if (canOverride(CssProperty.BACKGROUND_ORIGIN)) _backgroundOrigin ?: baseStyle.backgroundOrigin else baseStyle.backgroundOrigin,
            borderRadius = if (canOverride(CssProperty.BORDER_RADIUS)) _borderRadius ?: baseStyle.borderRadius else baseStyle.borderRadius,
            borderWidth = if (canOverride(CssProperty.BORDER_WIDTH)) _borderWidth ?: baseStyle.borderWidth else baseStyle.borderWidth,
            borderTopWidth = if (canOverride(CssProperty.BORDER_TOP_WIDTH) || canOverride(CssProperty.BORDER_WIDTH)) _borderTopWidth ?: _borderWidth?.top ?: baseStyle.borderTopWidth else baseStyle.borderTopWidth,
            borderRightWidth = if (canOverride(CssProperty.BORDER_RIGHT_WIDTH) || canOverride(CssProperty.BORDER_WIDTH)) _borderRightWidth ?: _borderWidth?.right ?: baseStyle.borderRightWidth else baseStyle.borderRightWidth,
            borderBottomWidth = if (canOverride(CssProperty.BORDER_BOTTOM_WIDTH) || canOverride(CssProperty.BORDER_WIDTH)) _borderBottomWidth ?: _borderWidth?.bottom ?: baseStyle.borderBottomWidth else baseStyle.borderBottomWidth,
            borderLeftWidth = if (canOverride(CssProperty.BORDER_LEFT_WIDTH) || canOverride(CssProperty.BORDER_WIDTH)) _borderLeftWidth ?: _borderWidth?.left ?: baseStyle.borderLeftWidth else baseStyle.borderLeftWidth,
            borderStyle = if (canOverride(CssProperty.BORDER_STYLE)) _borderStyle ?: baseStyle.borderStyle else baseStyle.borderStyle,
            borderTopStyle = if (canOverride(CssProperty.BORDER_TOP_STYLE) || canOverride(CssProperty.BORDER_STYLE)) _borderTopStyle ?: _borderStyle ?: baseStyle.borderTopStyle else baseStyle.borderTopStyle,
            borderRightStyle = if (canOverride(CssProperty.BORDER_RIGHT_STYLE) || canOverride(CssProperty.BORDER_STYLE)) _borderRightStyle ?: _borderStyle ?: baseStyle.borderRightStyle else baseStyle.borderRightStyle,
            borderBottomStyle = if (canOverride(CssProperty.BORDER_BOTTOM_STYLE) || canOverride(CssProperty.BORDER_STYLE)) _borderBottomStyle ?: _borderStyle ?: baseStyle.borderBottomStyle else baseStyle.borderBottomStyle,
            borderLeftStyle = if (canOverride(CssProperty.BORDER_LEFT_STYLE) || canOverride(CssProperty.BORDER_STYLE)) _borderLeftStyle ?: _borderStyle ?: baseStyle.borderLeftStyle else baseStyle.borderLeftStyle,
            outlineWidth = if (canOverride(CssProperty.OUTLINE_WIDTH)) _outlineWidth ?: baseStyle.outlineWidth else baseStyle.outlineWidth,
            outlineStyle = if (canOverride(CssProperty.OUTLINE_STYLE)) _outlineStyle ?: baseStyle.outlineStyle else baseStyle.outlineStyle,
            outlineOffset = if (canOverride(CssProperty.OUTLINE_OFFSET)) _outlineOffset ?: baseStyle.outlineOffset else baseStyle.outlineOffset,
            padding = if (canOverride(CssProperty.PADDING)) _padding ?: baseStyle.padding else baseStyle.padding,
            paddingTop = if (canOverride(CssProperty.PADDING_TOP)) _paddingTop ?: baseStyle.paddingTop else baseStyle.paddingTop,
            paddingRight = if (canOverride(CssProperty.PADDING_RIGHT)) _paddingRight ?: baseStyle.paddingRight else baseStyle.paddingRight,
            paddingBottom = if (canOverride(CssProperty.PADDING_BOTTOM)) _paddingBottom ?: baseStyle.paddingBottom else baseStyle.paddingBottom,
            paddingLeft = if (canOverride(CssProperty.PADDING_LEFT)) _paddingLeft ?: baseStyle.paddingLeft else baseStyle.paddingLeft,
            margin = if (canOverride(CssProperty.MARGIN)) _margin ?: baseStyle.margin else baseStyle.margin,
            marginTop = if (canOverride(CssProperty.MARGIN_TOP)) _marginTop ?: baseStyle.marginTop else baseStyle.marginTop,
            marginRight = if (canOverride(CssProperty.MARGIN_RIGHT)) _marginRight ?: baseStyle.marginRight else baseStyle.marginRight,
            marginBottom = if (canOverride(CssProperty.MARGIN_BOTTOM)) _marginBottom ?: baseStyle.marginBottom else baseStyle.marginBottom,
            marginLeft = if (canOverride(CssProperty.MARGIN_LEFT)) _marginLeft ?: baseStyle.marginLeft else baseStyle.marginLeft,
            boxSizing = if (canOverride(CssProperty.BOX_SIZING)) _boxSizing ?: baseStyle.boxSizing else baseStyle.boxSizing,
            fontSize = if (canOverride(CssProperty.FONT_SIZE)) _fontSize ?: baseStyle.fontSize else baseStyle.fontSize,
            fontFamily = if (canOverride(CssProperty.FONT_FAMILY)) _fontFamily ?: baseStyle.fontFamily else baseStyle.fontFamily,
            fontWeight = if (canOverride(CssProperty.FONT_WEIGHT)) _fontWeight ?: baseStyle.fontWeight else baseStyle.fontWeight,
            fontWeightNumeric = if (canOverride(CssProperty.FONT_WEIGHT)) fontWeightNumeric ?: baseStyle.fontWeightNumeric else baseStyle.fontWeightNumeric,
            fontStyle = if (canOverride(CssProperty.FONT_STYLE)) _fontStyle ?: baseStyle.fontStyle else baseStyle.fontStyle,
            lineHeight = if (canOverride(CssProperty.LINE_HEIGHT)) _lineHeight ?: baseStyle.lineHeight else baseStyle.lineHeight,
            letterSpacing = if (canOverride(CssProperty.LETTER_SPACING)) _letterSpacing ?: baseStyle.letterSpacing else baseStyle.letterSpacing,
            textAlign = if (canOverride(CssProperty.TEXT_ALIGN)) _textAlign ?: baseStyle.textAlign else baseStyle.textAlign,
            textDecoration = if (canOverride(CssProperty.TEXT_DECORATION)) _textDecoration ?: baseStyle.textDecoration else baseStyle.textDecoration,
            textTransform = if (canOverride(CssProperty.TEXT_TRANSFORM)) _textTransform ?: baseStyle.textTransform else baseStyle.textTransform,
            textOverflow = if (canOverride(CssProperty.TEXT_OVERFLOW)) _textOverflow ?: baseStyle.textOverflow else baseStyle.textOverflow,
            whiteSpace = if (canOverride(CssProperty.WHITE_SPACE)) _whiteSpace ?: baseStyle.whiteSpace else baseStyle.whiteSpace,
            wordBreak = if (canOverride(CssProperty.WORD_BREAK)) _wordBreak ?: baseStyle.wordBreak else baseStyle.wordBreak,
            verticalAlign = if (canOverride(CssProperty.VERTICAL_ALIGN)) _verticalAlign ?: baseStyle.verticalAlign else baseStyle.verticalAlign,
            textIndent = if (canOverride(CssProperty.TEXT_INDENT)) _textIndent ?: baseStyle.textIndent else baseStyle.textIndent,
            opacity = if (canOverride(CssProperty.OPACITY)) _opacity ?: baseStyle.opacity else baseStyle.opacity,
            cursor = if (canOverride(CssProperty.CURSOR)) _cursor ?: baseStyle.cursor else baseStyle.cursor,
            filter = if (canOverride(CssProperty.FILTER)) _filter ?: baseStyle.filter else baseStyle.filter,
            backdropFilter = if (canOverride(CssProperty.BACKDROP_FILTER)) _backdropFilter ?: baseStyle.backdropFilter else baseStyle.backdropFilter,
            boxShadow = if (canOverride(CssProperty.BOX_SHADOW)) _boxShadow ?: baseStyle.boxShadow else baseStyle.boxShadow,
            textShadow = if (canOverride(CssProperty.TEXT_SHADOW)) _textShadow ?: baseStyle.textShadow else baseStyle.textShadow,
            transform = if (canOverride(CssProperty.TRANSFORM)) _transform ?: baseStyle.transform else baseStyle.transform,
            transformOrigin = if (canOverride(CssProperty.TRANSFORM_ORIGIN)) _transformOrigin ?: baseStyle.transformOrigin else baseStyle.transformOrigin,
            transitions = if (canOverride(CssProperty.TRANSITION)) _transitions ?: baseStyle.transitions else baseStyle.transitions,
            transitionProperties = if (canOverride(CssProperty.TRANSITION_PROPERTY)) _transitionProperties ?: baseStyle.transitionProperties else baseStyle.transitionProperties,
            transitionDurations = if (canOverride(CssProperty.TRANSITION_DURATION)) _transitionDurations ?: baseStyle.transitionDurations else baseStyle.transitionDurations,
            transitionTimingFunctions = if (canOverride(CssProperty.TRANSITION_TIMING_FUNCTION)) _transitionTimingFunctions ?: baseStyle.transitionTimingFunctions else baseStyle.transitionTimingFunctions,
            transitionDelays = if (canOverride(CssProperty.TRANSITION_DELAY)) _transitionDelays ?: baseStyle.transitionDelays else baseStyle.transitionDelays,
            animations = if (canOverride(CssProperty.ANIMATION)) _animations ?: baseStyle.animations else baseStyle.animations,
            animationNames = if (canOverride(CssProperty.ANIMATION_NAME)) _animationNames ?: baseStyle.animationNames else baseStyle.animationNames,
            animationDurations = if (canOverride(CssProperty.ANIMATION_DURATION)) _animationDurations ?: baseStyle.animationDurations else baseStyle.animationDurations,
            animationTimingFunctions = if (canOverride(CssProperty.ANIMATION_TIMING_FUNCTION)) _animationTimingFunctions ?: baseStyle.animationTimingFunctions else baseStyle.animationTimingFunctions,
            animationDelays = if (canOverride(CssProperty.ANIMATION_DELAY)) _animationDelays ?: baseStyle.animationDelays else baseStyle.animationDelays,
            animationIterationCounts = if (canOverride(CssProperty.ANIMATION_ITERATION_COUNT)) _animationIterationCounts ?: baseStyle.animationIterationCounts else baseStyle.animationIterationCounts,
            animationDirections = if (canOverride(CssProperty.ANIMATION_DIRECTION)) _animationDirections ?: baseStyle.animationDirections else baseStyle.animationDirections,
            animationFillModes = if (canOverride(CssProperty.ANIMATION_FILL_MODE)) _animationFillModes ?: baseStyle.animationFillModes else baseStyle.animationFillModes,
            animationPlayStates = if (canOverride(CssProperty.ANIMATION_PLAY_STATE)) _animationPlayStates ?: baseStyle.animationPlayStates else baseStyle.animationPlayStates,
            zIndex = if (canOverride(CssProperty.Z_INDEX)) _zIndex ?: baseStyle.zIndex else baseStyle.zIndex,
            aspectRatio = if (canOverride(CssProperty.ASPECT_RATIO)) _aspectRatio ?: baseStyle.aspectRatio else baseStyle.aspectRatio,
            width = if (canOverride(CssProperty.WIDTH)) _width ?: baseStyle.width else baseStyle.width,
            height = if (canOverride(CssProperty.HEIGHT)) _height ?: baseStyle.height else baseStyle.height,
            minWidth = if (canOverride(CssProperty.MIN_WIDTH)) _minWidth ?: baseStyle.minWidth else baseStyle.minWidth,
            minHeight = if (canOverride(CssProperty.MIN_HEIGHT)) _minHeight ?: baseStyle.minHeight else baseStyle.minHeight,
            maxWidth = if (canOverride(CssProperty.MAX_WIDTH)) _maxWidth ?: baseStyle.maxWidth else baseStyle.maxWidth,
            maxHeight = if (canOverride(CssProperty.MAX_HEIGHT)) _maxHeight ?: baseStyle.maxHeight else baseStyle.maxHeight,
            top = if (canOverride(CssProperty.TOP)) _top ?: baseStyle.top else baseStyle.top,
            right = if (canOverride(CssProperty.RIGHT)) _right ?: baseStyle.right else baseStyle.right,
            bottom = if (canOverride(CssProperty.BOTTOM)) _bottom ?: baseStyle.bottom else baseStyle.bottom,
            left = if (canOverride(CssProperty.LEFT)) _left ?: baseStyle.left else baseStyle.left,
            display = if (canOverride(CssProperty.DISPLAY)) _display ?: baseStyle.display else baseStyle.display,
            visibility = if (canOverride(CssProperty.VISIBILITY)) _visibility ?: baseStyle.visibility else baseStyle.visibility,
            position = if (canOverride(CssProperty.POSITION)) _position ?: baseStyle.position else baseStyle.position,
            overflow = if (canOverride(CssProperty.OVERFLOW)) _overflow ?: baseStyle.overflow else baseStyle.overflow,
            overflowX = when {
                canOverride(CssProperty.OVERFLOW_X) -> _overflowX ?: baseStyle.overflowX
                canCascadeOverflowX -> _overflow
                else -> baseStyle.overflowX
            },
            overflowY = when {
                canOverride(CssProperty.OVERFLOW_Y) -> _overflowY ?: baseStyle.overflowY
                canCascadeOverflowY -> _overflow
                else -> baseStyle.overflowY
            },
            flexDirection = if (canOverride(CssProperty.FLEX_DIRECTION)) _flexDirection ?: baseStyle.flexDirection else baseStyle.flexDirection,
            flexWrap = if (canOverride(CssProperty.FLEX_WRAP)) _flexWrap ?: baseStyle.flexWrap else baseStyle.flexWrap,
            justifyContent = if (canOverride(CssProperty.JUSTIFY_CONTENT)) _justifyContent ?: baseStyle.justifyContent else baseStyle.justifyContent,
            alignItems = if (canOverride(CssProperty.ALIGN_ITEMS)) _alignItems ?: baseStyle.alignItems else baseStyle.alignItems,
            alignSelf = if (canOverride(CssProperty.ALIGN_SELF)) _alignSelf ?: baseStyle.alignSelf else baseStyle.alignSelf,
            alignContent = if (canOverride(CssProperty.ALIGN_CONTENT)) _alignContent ?: baseStyle.alignContent else baseStyle.alignContent,
            flexGrow = if (canOverride(CssProperty.FLEX_GROW)) _flexGrow ?: baseStyle.flexGrow else baseStyle.flexGrow,
            flexShrink = if (canOverride(CssProperty.FLEX_SHRINK)) _flexShrink ?: baseStyle.flexShrink else baseStyle.flexShrink,
            flexBasis = if (canOverride(CssProperty.FLEX_BASIS)) _flexBasis ?: baseStyle.flexBasis else baseStyle.flexBasis,
            order = if (canOverride(CssProperty.ORDER)) _order ?: baseStyle.order else baseStyle.order,
            gap = if (canOverride(CssProperty.GAP)) _gap ?: baseStyle.gap else baseStyle.gap,
            rowGap = if (canOverride(CssProperty.ROW_GAP)) _rowGap ?: baseStyle.rowGap else baseStyle.rowGap,
            columnGap = if (canOverride(CssProperty.COLUMN_GAP)) _columnGap ?: baseStyle.columnGap else baseStyle.columnGap,
            floatSide = if (canOverride(CssProperty.FLOAT)) _floatSide ?: baseStyle.floatSide else baseStyle.floatSide,
            clearSide = if (canOverride(CssProperty.CLEAR)) _clearSide ?: baseStyle.clearSide else baseStyle.clearSide,
            userSelect = if (canOverride(CssProperty.USER_SELECT)) _userSelect ?: baseStyle.userSelect else baseStyle.userSelect,
            objectFit = if (canOverride(CssProperty.OBJECT_FIT)) _objectFit ?: baseStyle.objectFit else baseStyle.objectFit,
            pointerEvents = if (canOverride(CssProperty.POINTER_EVENTS)) _pointerEvents ?: baseStyle.pointerEvents else baseStyle.pointerEvents,
            listStyleType = if (canOverride(CssProperty.LIST_STYLE_TYPE)) _listStyleType ?: baseStyle.listStyleType else baseStyle.listStyleType,
            content = if (canOverride(CssProperty.CONTENT)) _content ?: baseStyle.content else baseStyle.content,
            borderCollapse = if (canOverride(CssProperty.BORDER_COLLAPSE)) _borderCollapse ?: baseStyle.borderCollapse else baseStyle.borderCollapse,
            borderSpacing = if (canOverride(CssProperty.BORDER_SPACING)) _borderSpacing ?: baseStyle.borderSpacing else baseStyle.borderSpacing,
            gridTemplateColumns = if (canOverride(CssProperty.GRID_TEMPLATE_COLUMNS)) _gridTemplateColumns ?: baseStyle.gridTemplateColumns else baseStyle.gridTemplateColumns,
            gridTemplateRows = if (canOverride(CssProperty.GRID_TEMPLATE_ROWS)) _gridTemplateRows ?: baseStyle.gridTemplateRows else baseStyle.gridTemplateRows,
            gridTemplateAreas = if (canOverride(CssProperty.GRID_TEMPLATE_AREAS)) _gridTemplateAreas ?: baseStyle.gridTemplateAreas else baseStyle.gridTemplateAreas,
            gridArea = if (canOverride(CssProperty.GRID_AREA)) _gridArea ?: baseStyle.gridArea else baseStyle.gridArea,
            gridColumn = if (canOverride(CssProperty.GRID_COLUMN)) _gridColumn ?: baseStyle.gridColumn else baseStyle.gridColumn,
            gridColumnStart = if (canOverride(CssProperty.GRID_COLUMN_START)) _gridColumnStart ?: baseStyle.gridColumnStart else baseStyle.gridColumnStart,
            gridColumnEnd = if (canOverride(CssProperty.GRID_COLUMN_END)) _gridColumnEnd ?: baseStyle.gridColumnEnd else baseStyle.gridColumnEnd,
            gridRow = if (canOverride(CssProperty.GRID_ROW)) _gridRow ?: baseStyle.gridRow else baseStyle.gridRow,
            gridRowStart = if (canOverride(CssProperty.GRID_ROW_START)) _gridRowStart ?: baseStyle.gridRowStart else baseStyle.gridRowStart,
            gridRowEnd = if (canOverride(CssProperty.GRID_ROW_END)) _gridRowEnd ?: baseStyle.gridRowEnd else baseStyle.gridRowEnd,
            gridAutoFlow = if (canOverride(CssProperty.GRID_AUTO_FLOW)) _gridAutoFlow ?: baseStyle.gridAutoFlow else baseStyle.gridAutoFlow,
            gridAutoRows = if (canOverride(CssProperty.GRID_AUTO_ROWS)) _gridAutoRows ?: baseStyle.gridAutoRows else baseStyle.gridAutoRows,
            gridAutoColumns = if (canOverride(CssProperty.GRID_AUTO_COLUMNS)) _gridAutoColumns ?: baseStyle.gridAutoColumns else baseStyle.gridAutoColumns,
            justifyItems = if (canOverride(CssProperty.JUSTIFY_ITEMS)) _justifyItems ?: baseStyle.justifyItems else baseStyle.justifyItems,
            justifySelf = if (canOverride(CssProperty.JUSTIFY_SELF)) _justifySelf ?: baseStyle.justifySelf else baseStyle.justifySelf,
            customProperties = when {
                _customProperties.isNullOrEmpty() -> baseStyle.customProperties
                baseStyle.customProperties.isEmpty() -> _customProperties!!.toMap()
                else -> baseStyle.customProperties + _customProperties!!
            },
            hoverStyle = baseStyle.hoverStyle,
            focusStyle = baseStyle.focusStyle,
            activeStyle = baseStyle.activeStyle,
            disabledStyle = baseStyle.disabledStyle,
            checkedStyle = baseStyle.checkedStyle,
            beforeStyle = baseStyle.beforeStyle,
            afterStyle = baseStyle.afterStyle,
            activeBitmaskLow = baseStyle.activeBitmaskLow or activeBitmaskLow,
            activeBitmaskHigh = baseStyle.activeBitmaskHigh or activeBitmaskHigh,
            activeBitmaskExt = baseStyle.activeBitmaskExt or activeBitmaskExt,
            importantBitmaskLow = baseStyle.importantBitmaskLow or importantBitmaskLow,
            importantBitmaskHigh = baseStyle.importantBitmaskHigh or importantBitmaskHigh,
            importantBitmaskExt = baseStyle.importantBitmaskExt or importantBitmaskExt
        )
    }
}
