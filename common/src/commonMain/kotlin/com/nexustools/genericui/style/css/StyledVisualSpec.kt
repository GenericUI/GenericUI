package com.nexustools.genericui.style.css

import com.nexustools.genericui.component.layout.LayoutBackendTarget
import com.nexustools.genericui.enums.bootstrap.BorderRadiusStyle
import com.nexustools.genericui.enums.bootstrap.BootstrapType
import com.nexustools.genericui.enums.bootstrap.ShadowElevation
import com.nexustools.genericui.enums.css.CssBorderStyle
import com.nexustools.genericui.enums.css.CssUnit
import com.nexustools.genericui.geometry.EdgeInsets
import com.nexustools.genericui.style.color.BootstrapColorPalette
import com.nexustools.genericui.style.color.RgbaColor
import com.nexustools.genericui.style.gradient.Gradient.Gradient
import com.nexustools.genericui.style.mapper.BootstrapStyleSnapshot
import kotlin.math.roundToInt

/**
 * Curated cross-platform visual style specification supported consistently across all 9 GenericUI
 * backends (`:windows`, `:macos`, `:gtk`, `:kde`, `:swing`, `:android`, `:ios`, `:ipados`, `:web`) by
 * [com.nexustools.genericui.component.layout.styled.StyledContainer],
 * [com.nexustools.genericui.component.action.styled.StyledButton],
 * [com.nexustools.genericui.component.surface.styled.StyledComponent],
 * [com.nexustools.genericui.component.form.styled.StyledTextField], and
 * [com.nexustools.genericui.component.form.styled.StyledTextArea].
 */
data class StyledVisualSpec(
    val backgroundColor: RgbaColor? = null,
    val backgroundGradient: Gradient? = null,
    val textColor: RgbaColor? = null,
    val borderColor: RgbaColor? = null,
    val borderWidthPx: Float? = null,
    val borderBottomColor: RgbaColor? = null,
    val borderBottomWidthPx: Float = 0f,
    val borderStyle: CssBorderStyle? = null,
    val borderRadiusPx: Float? = null,
    val concaveBottomFilletRadiusPx: Float = 0f,
    val opacity: Float? = null,
    val padding: EdgeInsets? = null,
    val widthPx: Int? = null,
    val heightPx: Int? = null,
    val minWidthPx: Int? = null,
    val minHeightPx: Int? = null,
    val gapPx: Int? = null,
    val boxShadowColor: RgbaColor? = null,
    val boxShadowBlurPx: Float? = null,
    val boxShadowIsSpreadOnlyRing: Boolean = false,
    val focusRingColor: RgbaColor? = null,
    val focusRingWidthPx: Float? = null,
    val backdropBlurPx: Float? = null,
    val backdropFilter: CssFilter? = null,
    val filter: CssFilter? = null,
    val placeholderColor: RgbaColor? = null,
    val fontSizePx: Float? = null,
    val fontFamily: String? = null,
    val fontWeightNumeric: Int? = null
) {
    val hasCustomBackground: Boolean
        get() = backgroundColor != null || backgroundGradient != null

    val hasBorder: Boolean
        get() = (borderWidthPx ?: 0f) > 0f && borderStyle != CssBorderStyle.NONE && borderStyle != CssBorderStyle.HIDDEN

    val hasFocusRing: Boolean
        get() = (focusRingWidthPx ?: 0f) > 0f && focusRingColor != null

    val hasBackdropBlur: Boolean
        get() = (backdropBlurPx ?: 0f) > 0f || (backdropFilter?.blur?.resolvePx() ?: 0f) > 0f

    val hasBackdropFilter: Boolean
        get() = hasBackdropBlur || (backdropFilter?.hasActiveEffects == true)

    fun withoutBackdropFilter(): StyledVisualSpec =
        if (backdropBlurPx == null && backdropFilter == null) this
        else copy(backdropBlurPx = null, backdropFilter = null)

    fun mergeWith(overrideSpec: StyledVisualSpec?): StyledVisualSpec {
        if (overrideSpec == null) return this
        val resolvedBackdropBlurPx = when {
            overrideSpec.backdropBlurPx != null -> overrideSpec.backdropBlurPx
            overrideSpec.backdropFilter != null -> overrideSpec.backdropFilter.blur?.resolvePx()
            else -> backdropBlurPx
        }
        return StyledVisualSpec(
            backgroundColor = overrideSpec.backgroundColor ?: backgroundColor,
            backgroundGradient = overrideSpec.backgroundGradient ?: backgroundGradient,
            textColor = overrideSpec.textColor ?: textColor,
            borderColor = overrideSpec.borderColor ?: borderColor,
            borderWidthPx = overrideSpec.borderWidthPx ?: borderWidthPx,
            borderBottomColor = overrideSpec.borderBottomColor ?: borderBottomColor,
            borderBottomWidthPx = if (overrideSpec.borderBottomWidthPx > 0f) overrideSpec.borderBottomWidthPx else borderBottomWidthPx,
            borderStyle = overrideSpec.borderStyle ?: borderStyle,
            borderRadiusPx = overrideSpec.borderRadiusPx ?: borderRadiusPx,
            concaveBottomFilletRadiusPx = if (overrideSpec.concaveBottomFilletRadiusPx > 0f) overrideSpec.concaveBottomFilletRadiusPx else concaveBottomFilletRadiusPx,
            opacity = overrideSpec.opacity ?: opacity,
            padding = overrideSpec.padding ?: padding,
            widthPx = overrideSpec.widthPx ?: widthPx,
            heightPx = overrideSpec.heightPx ?: heightPx,
            minWidthPx = overrideSpec.minWidthPx ?: minWidthPx,
            minHeightPx = overrideSpec.minHeightPx ?: minHeightPx,
            gapPx = overrideSpec.gapPx ?: gapPx,
            boxShadowColor = overrideSpec.boxShadowColor ?: boxShadowColor,
            boxShadowBlurPx = overrideSpec.boxShadowBlurPx ?: boxShadowBlurPx,
            boxShadowIsSpreadOnlyRing = overrideSpec.boxShadowIsSpreadOnlyRing ||
                (if (overrideSpec.boxShadowColor != null || overrideSpec.boxShadowBlurPx != null) false else boxShadowIsSpreadOnlyRing),
            focusRingColor = overrideSpec.focusRingColor ?: focusRingColor,
            focusRingWidthPx = overrideSpec.focusRingWidthPx ?: focusRingWidthPx,
            backdropBlurPx = resolvedBackdropBlurPx,
            backdropFilter = overrideSpec.backdropFilter ?: backdropFilter,
            filter = overrideSpec.filter ?: filter,
            placeholderColor = overrideSpec.placeholderColor ?: placeholderColor,
            fontSizePx = overrideSpec.fontSizePx ?: fontSizePx,
            fontFamily = overrideSpec.fontFamily ?: fontFamily,
            fontWeightNumeric = overrideSpec.fontWeightNumeric ?: fontWeightNumeric
        )
    }

    fun forBackend(backendTarget: LayoutBackendTarget): StyledVisualSpec = when (backendTarget) {
        LayoutBackendTarget.WEB,
        LayoutBackendTarget.ANDROID,
        LayoutBackendTarget.IOS,
        LayoutBackendTarget.IPADOS,
        LayoutBackendTarget.WINDOWS,
        LayoutBackendTarget.MACOS,
        LayoutBackendTarget.GTK,
        LayoutBackendTarget.KDE,
        LayoutBackendTarget.SWING,
        LayoutBackendTarget.CURSES -> this
    }

    companion object {
        val EMPTY = StyledVisualSpec()

        private fun resolveAbsolutePxInt(length: CssLength?): Int? {
            if (length == null || length.isAuto || length.isNone || length.unit == CssUnit.PERCENT) {
                return null
            }
            return length.resolvePx()?.roundToInt()
        }

        private fun resolveAbsolutePxFloat(length: CssLength?): Float? {
            if (length == null || length.isAuto || length.isNone || length.unit == CssUnit.PERCENT) {
                return null
            }
            return length.resolvePx()
        }

        private fun resolvePadding(
            base: CssEdgeLengths?,
            topLen: CssLength?,
            rightLen: CssLength?,
            bottomLen: CssLength?,
            leftLen: CssLength?
        ): EdgeInsets? {
            val baseInsets = base?.toEdgeInsets()
            val top = resolveAbsolutePxInt(topLen)
            val right = resolveAbsolutePxInt(rightLen)
            val bottom = resolveAbsolutePxInt(bottomLen)
            val left = resolveAbsolutePxInt(leftLen)
            if (baseInsets == null && top == null && right == null && bottom == null && left == null) {
                return null
            }
            return EdgeInsets(
                top = top ?: baseInsets?.top ?: 0,
                right = right ?: baseInsets?.right ?: 0,
                bottom = bottom ?: baseInsets?.bottom ?: 0,
                left = left ?: baseInsets?.left ?: 0
            )
        }

        private fun resolveSnapshotPadding(snapshot: BootstrapStyleSnapshot?): EdgeInsets? {
            if (snapshot == null) return null
            val hasAny = snapshot.paddingAll != null ||
                snapshot.paddingX != null ||
                snapshot.paddingY != null ||
                snapshot.paddingTop != null ||
                snapshot.paddingBottom != null ||
                snapshot.paddingStart != null ||
                snapshot.paddingEnd != null
            if (!hasAny) return null
            val top = (snapshot.paddingTop ?: snapshot.paddingY ?: snapshot.paddingAll)?.toPixels() ?: 0
            val bottom = (snapshot.paddingBottom ?: snapshot.paddingY ?: snapshot.paddingAll)?.toPixels() ?: 0
            val left = (snapshot.paddingStart ?: snapshot.paddingX ?: snapshot.paddingAll)?.toPixels() ?: 0
            val right = (snapshot.paddingEnd ?: snapshot.paddingX ?: snapshot.paddingAll)?.toPixels() ?: 0
            return EdgeInsets(top = top, right = right, bottom = bottom, left = left)
        }

        private fun resolveCustomColor(
            customProperties: Map<String, CssCustomPropertyValue>?,
            key: String
        ): RgbaColor? = (customProperties?.get(key) as? CssCustomPropertyValue.Color)?.color

        fun fromComputedStyle(computed: ComputedStyle?): StyledVisualSpec? {
            if (computed == null) return null
            val borderStyleEnum = computed.borderStyle ?: computed.borderTopStyle
            val borderWidthPx = resolveAbsolutePxFloat(computed.borderWidth?.top ?: computed.borderTopWidth)
            val borderRadiusPx = resolveAbsolutePxFloat(computed.borderRadius?.topLeft)
            val parsedFocusRingColor = computed.focusRingColor
                ?: computed.outlineColor
                ?: computed.boxShadow?.shadows?.firstOrNull()?.color
            val parsedFocusRingWidth = resolveAbsolutePxFloat(computed.focusRingWidth ?: computed.outlineWidth)
            val parsedPadding = resolvePadding(
                base = computed.padding,
                topLen = computed.paddingTop,
                rightLen = computed.paddingRight,
                bottomLen = computed.paddingBottom,
                leftLen = computed.paddingLeft
            )
            val parsedWidthPx = resolveAbsolutePxInt(computed.width)
            val parsedHeightPx = resolveAbsolutePxInt(computed.height)
            val parsedMinWidthPx = resolveAbsolutePxInt(computed.minWidth)
            val parsedMinHeightPx = resolveAbsolutePxInt(computed.minHeight)
            val parsedGapPx = resolveAbsolutePxInt(computed.gap ?: computed.columnGap)

            val parsedBackdropFilter = computed.backdropFilter
            val parsedBackdropBlurPx = parsedBackdropFilter?.blur?.resolvePx()?.takeIf { it > 0f }
            val parsedFilter = computed.filter

            val parsedShadow = computed.boxShadow?.shadows?.firstOrNull()
            val parsedShadowColor = parsedShadow?.color
            val parsedShadowBlurPx = parsedShadow?.blurRadius?.resolvePx()
            val parsedShadowIsSpreadOnlyRing = parsedShadow != null &&
                (parsedShadow.offsetX.resolvePx() ?: 0f) == 0f &&
                (parsedShadow.offsetY.resolvePx() ?: 0f) == 0f &&
                (parsedShadow.blurRadius.resolvePx() ?: 0f) == 0f &&
                (parsedShadow.spreadRadius.resolvePx() ?: 0f) > 0f

            val parsedPlaceholderColor = resolveCustomColor(computed.customProperties, "--placeholder-color")
            val parsedFontSizePx = resolveAbsolutePxFloat(computed.fontSize)
            val parsedFontFamily = computed.fontFamily?.resolvedPrimaryName()
            val parsedFontWeight = computed.fontWeightNumeric ?: computed.fontWeight?.numericWeight
            val bgGradient = computed.backgroundImage?.gradient

            val hasAny = computed.backgroundColor != null ||
                bgGradient != null ||
                computed.textColor != null ||
                computed.borderColor != null ||
                borderWidthPx != null ||
                borderStyleEnum != null ||
                borderRadiusPx != null ||
                computed.hasProperty(CssProperty.OPACITY) ||
                computed.opacity != 1.0f ||
                parsedPadding != null ||
                parsedWidthPx != null ||
                parsedHeightPx != null ||
                parsedMinWidthPx != null ||
                parsedMinHeightPx != null ||
                parsedGapPx != null ||
                parsedFocusRingColor != null ||
                parsedFocusRingWidth != null ||
                parsedShadowColor != null ||
                parsedShadowBlurPx != null ||
                parsedShadowIsSpreadOnlyRing ||
                parsedBackdropBlurPx != null ||
                parsedBackdropFilter != null ||
                parsedFilter != null ||
                parsedPlaceholderColor != null ||
                parsedFontSizePx != null ||
                parsedFontFamily != null ||
                parsedFontWeight != null
            if (!hasAny) return null
            return StyledVisualSpec(
                backgroundColor = computed.backgroundColor,
                backgroundGradient = bgGradient,
                textColor = computed.textColor,
                borderColor = computed.borderColor,
                borderWidthPx = borderWidthPx,
                borderStyle = borderStyleEnum,
                borderRadiusPx = borderRadiusPx,
                opacity = if (computed.hasProperty(CssProperty.OPACITY) || computed.opacity != 1.0f) computed.opacity else null,
                padding = parsedPadding,
                widthPx = parsedWidthPx,
                heightPx = parsedHeightPx,
                minWidthPx = parsedMinWidthPx,
                minHeightPx = parsedMinHeightPx,
                gapPx = parsedGapPx,
                boxShadowColor = parsedShadowColor,
                boxShadowBlurPx = parsedShadowBlurPx,
                boxShadowIsSpreadOnlyRing = parsedShadowIsSpreadOnlyRing,
                focusRingColor = parsedFocusRingColor,
                focusRingWidthPx = parsedFocusRingWidth,
                backdropBlurPx = parsedBackdropBlurPx,
                backdropFilter = parsedBackdropFilter,
                filter = parsedFilter,
                placeholderColor = parsedPlaceholderColor,
                fontSizePx = parsedFontSizePx,
                fontFamily = parsedFontFamily,
                fontWeightNumeric = parsedFontWeight
            )
        }

        fun fromComponentAndComputed(
            componentStyle: ComponentStyle?,
            computedStyle: ComputedStyle?,
            snapshot: BootstrapStyleSnapshot? = null,
            darkTheme: Boolean = true
        ): StyledVisualSpec {
            val semanticType = snapshot?.type?.takeIf { it.isSemantic }
                ?: snapshot?.backgroundType?.takeIf { it.isSemantic }
            val outline = snapshot?.outline == true
            val isLink = semanticType == BootstrapType.LINK

            val resolvedBg = componentStyle?.backgroundColor
                ?: computedStyle?.backgroundColor
                ?: when {
                    isLink -> RgbaColor.TRANSPARENT
                    outline -> RgbaColor.TRANSPARENT
                    semanticType != null -> BootstrapColorPalette.resolveColor(semanticType, darkTheme)
                    else -> null
                }

            val resolvedGrad = componentStyle?.backgroundImage?.gradient
                ?: computedStyle?.backgroundImage?.gradient

            val resolvedText = componentStyle?.color
                ?: computedStyle?.textColor
                ?: snapshot?.textColorType?.takeIf { it.isSemantic }?.let { BootstrapColorPalette.resolveColor(it, darkTheme) }
                ?: if (semanticType != null) {
                    when {
                        isLink -> BootstrapColorPalette.resolveColor(BootstrapType.PRIMARY, darkTheme)
                        outline -> BootstrapColorPalette.resolveColor(semanticType, darkTheme)
                        else -> BootstrapColorPalette.resolveForegroundOn(semanticType, darkTheme)
                    }
                } else null

            val resolvedBorderColor = componentStyle?.borderColor
                ?: computedStyle?.borderColor
                ?: snapshot?.borderType?.takeIf { it.isSemantic }?.let { BootstrapColorPalette.resolveColor(it, darkTheme) }
                ?: if (semanticType != null && outline && !isLink) BootstrapColorPalette.resolveColor(semanticType, darkTheme) else null

            val resolvedBorderWidth = resolveAbsolutePxFloat(
                componentStyle?.borderWidth?.top
                    ?: componentStyle?.borderTopWidth
                    ?: computedStyle?.borderWidth?.top
                    ?: computedStyle?.borderTopWidth
            ) ?: snapshot?.borderWidth?.widthPx?.toFloat()
                ?: if (resolvedBorderColor != null) 1f else null

            val resolvedBorderStyle = componentStyle?.borderStyle
                ?: componentStyle?.borderTopStyle
                ?: computedStyle?.borderStyle
                ?: computedStyle?.borderTopStyle
                ?: if ((resolvedBorderWidth ?: 0f) > 0f) CssBorderStyle.SOLID else null

            val snapshotRadiusPx = when (snapshot?.borderRadius) {
                BorderRadiusStyle.NONE -> 0f
                BorderRadiusStyle.SMALL -> 4f
                BorderRadiusStyle.DEFAULT, BorderRadiusStyle.MEDIUM -> 6f
                BorderRadiusStyle.LARGE -> 8f
                BorderRadiusStyle.EXTRA_LARGE -> 12f
                BorderRadiusStyle.XXL -> 16f
                BorderRadiusStyle.PILL, BorderRadiusStyle.CIRCLE -> 999f
                null -> null
            }
            val resolvedRadiusPx = resolveAbsolutePxFloat(
                componentStyle?.borderRadius?.topLeft ?: computedStyle?.borderRadius?.topLeft
            ) ?: snapshotRadiusPx

            val resolvedOpacity = componentStyle?.opacity
                ?: if (computedStyle != null && (computedStyle.hasProperty(CssProperty.OPACITY) || computedStyle.opacity != 1.0f)) {
                    computedStyle.opacity
                } else {
                    snapshot?.opacity?.alpha
                }

            val resolvedPadding = componentStyle?.let {
                resolvePadding(it.padding, it.paddingTop, it.paddingRight, it.paddingBottom, it.paddingLeft)
            } ?: computedStyle?.let {
                resolvePadding(it.padding, it.paddingTop, it.paddingRight, it.paddingBottom, it.paddingLeft)
            } ?: resolveSnapshotPadding(snapshot)

            val resolvedWidthPx = resolveAbsolutePxInt(componentStyle?.width ?: computedStyle?.width)
            val resolvedHeightPx = resolveAbsolutePxInt(componentStyle?.height ?: computedStyle?.height)
            val resolvedMinWidthPx = resolveAbsolutePxInt(componentStyle?.minWidth ?: computedStyle?.minWidth)
            val resolvedMinHeightPx = resolveAbsolutePxInt(componentStyle?.minHeight ?: computedStyle?.minHeight)
            val resolvedGapPx = resolveAbsolutePxInt(
                componentStyle?.gap
                    ?: componentStyle?.columnGap
                    ?: computedStyle?.gap
                    ?: computedStyle?.columnGap
            ) ?: (snapshot?.gap ?: snapshot?.columnGap)?.toPixels()

            val effectiveBoxShadow = componentStyle?.boxShadow ?: computedStyle?.boxShadow
            val firstShadow = effectiveBoxShadow?.takeIf { !it.isNone }?.shadows?.firstOrNull()
            val snapshotShadowBlur = when (snapshot?.shadow) {
                ShadowElevation.NONE -> 0f
                ShadowElevation.SMALL -> 4f
                ShadowElevation.DEFAULT -> 10f
                ShadowElevation.LARGE -> 20f
                null -> null
            }
            val resolvedShadowColor = firstShadow?.color
                ?: if ((snapshotShadowBlur ?: 0f) > 0f) RgbaColor(0, 0, 0, 0.35f) else null
            val resolvedShadowBlur = firstShadow?.blurRadius?.resolvePx() ?: snapshotShadowBlur
            val resolvedShadowIsSpreadOnlyRing = firstShadow != null &&
                (firstShadow.offsetX.resolvePx() ?: 0f) == 0f &&
                (firstShadow.offsetY.resolvePx() ?: 0f) == 0f &&
                (firstShadow.blurRadius.resolvePx() ?: 0f) == 0f &&
                (firstShadow.spreadRadius.resolvePx() ?: 0f) > 0f

            val resolvedFocusRingColor = componentStyle?.focusRingColor
                ?: componentStyle?.outlineColor
                ?: computedStyle?.focusRingColor
                ?: computedStyle?.outlineColor
            val resolvedFocusRingWidth = resolveAbsolutePxFloat(
                componentStyle?.focusRingWidth
                    ?: componentStyle?.outlineWidth
                    ?: computedStyle?.focusRingWidth
                    ?: computedStyle?.outlineWidth
            )

            val resolvedBackdropFilter = componentStyle?.backdropFilter ?: computedStyle?.backdropFilter
            val resolvedBackdropBlurPx = resolvedBackdropFilter?.blur?.resolvePx()?.takeIf { it > 0f }
            val resolvedFilter = componentStyle?.filter ?: computedStyle?.filter
            val resolvedPlaceholderColor = resolveCustomColor(componentStyle?.customProperties, "--placeholder-color")
                ?: resolveCustomColor(computedStyle?.customProperties, "--placeholder-color")
            val resolvedFontSizePx = resolveAbsolutePxFloat(componentStyle?.fontSize ?: computedStyle?.fontSize)
            val resolvedFontFamily = componentStyle?.fontFamily?.resolvedPrimaryName()
                ?: computedStyle?.fontFamily?.resolvedPrimaryName()
            val resolvedFontWeight = componentStyle?.fontWeightNumeric
                ?: componentStyle?.fontWeight?.numericWeight
                ?: computedStyle?.fontWeightNumeric
                ?: computedStyle?.fontWeight?.numericWeight

            val resolvedBorderBottomColor = componentStyle?.borderBottomColor
                ?: componentStyle?.borderColor
                ?: computedStyle?.borderBottomColor
                ?: computedStyle?.borderColor
                ?: resolvedBorderColor
            val resolvedBorderBottomWidth = resolveAbsolutePxFloat(
                componentStyle?.borderWidth?.bottom
                    ?: componentStyle?.borderBottomWidth
                    ?: computedStyle?.borderWidth?.bottom
                    ?: computedStyle?.borderBottomWidth
            ) ?: 0f
            val resolvedConcaveBottomFilletRadiusPx = componentStyle?.concaveBottomFilletRadiusPx ?: 0f

            return StyledVisualSpec(
                backgroundColor = resolvedBg,
                backgroundGradient = resolvedGrad,
                textColor = resolvedText,
                borderColor = resolvedBorderColor,
                borderWidthPx = resolvedBorderWidth,
                borderBottomColor = resolvedBorderBottomColor,
                borderBottomWidthPx = resolvedBorderBottomWidth,
                borderStyle = resolvedBorderStyle,
                borderRadiusPx = resolvedRadiusPx,
                concaveBottomFilletRadiusPx = resolvedConcaveBottomFilletRadiusPx,
                opacity = resolvedOpacity,
                padding = resolvedPadding,
                widthPx = resolvedWidthPx,
                heightPx = resolvedHeightPx,
                minWidthPx = resolvedMinWidthPx,
                minHeightPx = resolvedMinHeightPx,
                gapPx = resolvedGapPx,
                boxShadowColor = resolvedShadowColor,
                boxShadowBlurPx = resolvedShadowBlur,
                boxShadowIsSpreadOnlyRing = resolvedShadowIsSpreadOnlyRing,
                focusRingColor = resolvedFocusRingColor,
                focusRingWidthPx = resolvedFocusRingWidth,
                backdropBlurPx = resolvedBackdropBlurPx,
                backdropFilter = resolvedBackdropFilter,
                filter = resolvedFilter,
                placeholderColor = resolvedPlaceholderColor,
                fontSizePx = resolvedFontSizePx,
                fontFamily = resolvedFontFamily,
                fontWeightNumeric = resolvedFontWeight
            )
        }
    }
}
