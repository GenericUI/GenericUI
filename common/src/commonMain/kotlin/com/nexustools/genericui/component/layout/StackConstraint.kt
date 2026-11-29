package com.nexustools.genericui.component.layout

import com.nexustools.genericui.enums.bootstrap.AlignSelf
import com.nexustools.genericui.style.css.CssLength

/**
 * Per-child layout constraint for [VStack] and [HStack].
 *
 * Supports expanding weights (`flex-grow`), shrink factors (`flex-shrink`), typed [CssLength] flex basis,
 * aspect ratio constraints, cross-axis stretch (`fillCrossAxis`), explicit sizes, and min/max bounds.
 */
data class StackConstraint(
    val weight: Float? = null,
    val flexShrink: Float? = null,
    val flexBasis: CssLength? = null,
    val aspectRatio: Float? = null,
    val fillCrossAxis: Boolean = true,
    val shrinkCrossAxis: Boolean = false,
    val alignSelf: AlignSelf? = null,
    val widthPx: Int? = null,
    val heightPx: Int? = null,
    val minWidthPx: Int? = null,
    val minHeightPx: Int? = null,
    val maxWidthPx: Int? = null,
    val maxHeightPx: Int? = null
) {
    val isExpanding: Boolean
        get() = (weight ?: 0f) > 0f

    companion object {
        val FIXED: StackConstraint = StackConstraint(
            weight = 0f,
            flexShrink = 0f,
            flexBasis = CssLength.AUTO,
            fillCrossAxis = true
        )

        val EXPAND: StackConstraint = StackConstraint(
            weight = 1f,
            flexShrink = 1f,
            flexBasis = CssLength.percent(0f),
            minWidthPx = 0,
            minHeightPx = 0,
            fillCrossAxis = true
        )

        val ASPECT_16_9: StackConstraint = StackConstraint(
            weight = 0f,
            flexShrink = 0f,
            flexBasis = CssLength.AUTO,
            aspectRatio = 16f / 9f,
            fillCrossAxis = true
        )

        fun weight(
            weight: Float,
            fillCrossAxis: Boolean = true,
            minMainAxisPx: Int = 0,
            shrinkCrossAxis: Boolean = false
        ): StackConstraint {
            val coerced = weight.coerceAtLeast(0f)
            return if (coerced > 0f) {
                StackConstraint(
                    weight = coerced,
                    flexShrink = 1f,
                    flexBasis = CssLength.percent(0f),
                    minWidthPx = minMainAxisPx,
                    minHeightPx = minMainAxisPx,
                    fillCrossAxis = fillCrossAxis,
                    shrinkCrossAxis = shrinkCrossAxis
                )
            } else {
                FIXED.copy(fillCrossAxis = fillCrossAxis, shrinkCrossAxis = shrinkCrossAxis)
            }
        }

        fun fixed(
            widthPx: Int? = null,
            heightPx: Int? = null,
            fillCrossAxis: Boolean = false,
            shrinkCrossAxis: Boolean = false
        ): StackConstraint = StackConstraint(
            weight = 0f,
            flexShrink = 0f,
            flexBasis = CssLength.AUTO,
            fillCrossAxis = fillCrossAxis,
            shrinkCrossAxis = shrinkCrossAxis,
            widthPx = widthPx,
            heightPx = heightPx,
            minWidthPx = widthPx,
            minHeightPx = heightPx
        )

        fun aspectRatio(
            ratio: Float,
            fillCrossAxis: Boolean = true,
            shrinkCrossAxis: Boolean = false
        ): StackConstraint = StackConstraint(
            weight = 0f,
            flexShrink = 0f,
            flexBasis = CssLength.AUTO,
            aspectRatio = ratio.coerceAtLeast(0.01f),
            fillCrossAxis = fillCrossAxis,
            shrinkCrossAxis = shrinkCrossAxis
        )

        fun shrinkCrossAxis(
            weight: Float? = null,
            aspectRatio: Float? = null
        ): StackConstraint = StackConstraint(
            weight = weight,
            flexShrink = if ((weight ?: 0f) > 0f) 1f else 0f,
            flexBasis = if ((weight ?: 0f) > 0f) CssLength.percent(0f) else CssLength.AUTO,
            aspectRatio = aspectRatio,
            fillCrossAxis = true,
            shrinkCrossAxis = true
        )
    }
}
