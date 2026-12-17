package com.nexustools.genericui.style.css

import com.nexustools.genericui.geometry.EdgeInsets
import kotlin.math.roundToInt

/**
 * Strongly-typed 4-edge CSS box length value (`margin`, `padding`, `border-width`).
 */
data class CssEdgeLengths(
    val top: CssLength,
    val right: CssLength = top,
    val bottom: CssLength = top,
    val left: CssLength = right
) : CssValue {

    /**
     * Returns `true` if any edge length depends on viewport dimensions.
     */
    fun dependsOnViewport(): Boolean =
        top.dependsOnViewport() || right.dependsOnViewport() || bottom.dependsOnViewport() || left.dependsOnViewport()

    /**
     * Resolves all 4 edges to integer [EdgeInsets] using [ctx], overriding vertical/horizontal
     * percentage bases with [referenceHeightPx] and [referenceWidthPx].
     */
    fun toEdgeInsets(
        ctx: CssResolveContext,
        referenceWidthPx: Float = ctx.referenceBasisPx ?: 0f,
        referenceHeightPx: Float = ctx.referenceBasisPx ?: 0f
    ): EdgeInsets {
        val vertCtx = ctx.copy(referenceBasisPx = referenceHeightPx)
        val horizCtx = ctx.copy(referenceBasisPx = referenceWidthPx)
        return EdgeInsets(
            top = (top.resolvePx(vertCtx) ?: 0f).roundToInt(),
            right = (right.resolvePx(horizCtx) ?: 0f).roundToInt(),
            bottom = (bottom.resolvePx(vertCtx) ?: 0f).roundToInt(),
            left = (left.resolvePx(horizCtx) ?: 0f).roundToInt()
        )
    }

    fun toEdgeInsets(
        referenceWidthPx: Float = 0f,
        referenceHeightPx: Float = 0f,
        rootFontSizePx: Float = 16f
    ): EdgeInsets = toEdgeInsets(
        ctx = CssResolveContext(rootFontSizePx = rootFontSizePx),
        referenceWidthPx = referenceWidthPx,
        referenceHeightPx = referenceHeightPx
    )

    companion object {
        private val IMPORTANT_REGEX = Regex("!\\s*important", RegexOption.IGNORE_CASE)
        private val WHITESPACE_REGEX = Regex("\\s+")
        val ZERO = all(CssLength.ZERO)

        fun all(length: CssLength): CssEdgeLengths =
            CssEdgeLengths(length, length, length, length)

        fun px(allPx: Number): CssEdgeLengths =
            all(CssLength.px(allPx))

        fun px(verticalPx: Number, horizontalPx: Number): CssEdgeLengths =
            symmetric(CssLength.px(verticalPx), CssLength.px(horizontalPx))

        fun px(topPx: Number, rightPx: Number, bottomPx: Number, leftPx: Number): CssEdgeLengths =
            CssEdgeLengths(
                top = CssLength.px(topPx),
                right = CssLength.px(rightPx),
                bottom = CssLength.px(bottomPx),
                left = CssLength.px(leftPx)
            )

        fun symmetric(vertical: CssLength, horizontal: CssLength): CssEdgeLengths =
            CssEdgeLengths(top = vertical, right = horizontal, bottom = vertical, left = horizontal)

        fun fromEdgeInsets(insets: EdgeInsets): CssEdgeLengths =
            px(insets.top, insets.right, insets.bottom, insets.left)

        fun parse(raw: String?): CssEdgeLengths? {
            val cleaned = raw
                ?.replace(IMPORTANT_REGEX, "")
                ?.trim()
                ?.takeIf { it.isNotEmpty() }
                ?: return null
            val parts = CssShadow.tokenizePreservingParens(cleaned).mapNotNull { CssLength.parse(it) }
            return when (parts.size) {
                1 -> all(parts[0])
                2 -> symmetric(parts[0], parts[1])
                3 -> CssEdgeLengths(top = parts[0], right = parts[1], bottom = parts[2], left = parts[1])
                4 -> CssEdgeLengths(top = parts[0], right = parts[1], bottom = parts[2], left = parts[3])
                else -> null
            }
        }
    }
}
