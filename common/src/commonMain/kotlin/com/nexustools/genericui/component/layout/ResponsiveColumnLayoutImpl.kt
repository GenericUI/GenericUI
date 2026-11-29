package com.nexustools.genericui.component.layout

import com.nexustools.genericui.enums.bootstrap.DisplayMode
import com.nexustools.genericui.enums.bootstrap.FlexDirection
import com.nexustools.genericui.enums.bootstrap.FlexWrap
import com.nexustools.genericui.style.css.CssLength

/**
 * Default responsive Bootstrap 5 12-column grid implementation of [ColumnLayoutImpl].
 */
open class ResponsiveColumnLayoutImpl(
    override val layout: ColumnLayout
) : ColumnLayoutImpl {

    override var isDisposed: Boolean = false
        protected set

    override fun syncLayout(viewportWidthDp: Float, viewportHeightDp: Float) {
        val tier = layout.breakpointSpec.resolveBootstrapBreakpoint(viewportWidthDp.toInt())
        layout.activeBreakpoint = tier

        layout.host.addClass("row")
        layout.host.bootstrap.apply {
            display = DisplayMode.FLEX
            flexDirection = FlexDirection.ROW
            flexWrap = FlexWrap.WRAP
        }
        layout.syncHostGridClasses()

        val rowColsForTier = layout.resolveRowColsForBreakpoint(tier)
        val defaultSpanFromRowCols = rowColsForTier?.let { cols ->
            (12 / cols.coerceIn(1, 12)).coerceIn(1, 12)
        }

        for (col in layout.columns) {
            col.syncColumnClasses()
            val isAuto = col.spec.resolveAutoWidthForBreakpoint(tier)
            val effectiveSpan = col.spec.resolveSpanForBreakpoint(tier) ?: defaultSpanFromRowCols

            when {
                isAuto -> {
                    col.style.update {
                        flexGrow = 0f
                        flexShrink = 0f
                        flexBasis = CssLength.AUTO
                        width = CssLength.AUTO
                        maxWidth = null
                    }
                }
                effectiveSpan != null -> {
                    val clamped = effectiveSpan.coerceIn(1, 12)
                    val pct = (clamped * 100.0) / 12.0
                    val roundedPct = ((pct * 10000.0).toInt() / 10000.0).toFloat()
                    val pctLen = CssLength.percent(roundedPct)
                    col.style.update {
                        flexGrow = 0f
                        flexShrink = 0f
                        flexBasis = pctLen
                        width = pctLen
                        maxWidth = pctLen
                    }
                }
                else -> {
                    col.style.update {
                        flexGrow = 1f
                        flexShrink = 0f
                        flexBasis = CssLength.percent(0)
                        width = null
                        maxWidth = null
                    }
                }
            }
        }
    }

    override fun dispose() {
        isDisposed = true
    }
}
