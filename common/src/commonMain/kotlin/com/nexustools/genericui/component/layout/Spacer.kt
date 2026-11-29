package com.nexustools.genericui.component.layout

import com.nexustools.genericui.core.NativeImpl
import com.nexustools.genericui.enums.css.CssDisplay
import com.nexustools.genericui.enums.css.CssPointerEvents
import com.nexustools.genericui.style.css.CssLength

/**
 * Flexible or fixed-size layout spacing component (`<genericui:spacer>`).
 */
open class Spacer(
    widthPx: Int = 0,
    heightPx: Int = 0,
    weight: Float = if (widthPx <= 0 && heightPx <= 0) 1f else 0f
) : Container("genericui:spacer", "spacer") {

    var spacerWidthPx: Int = widthPx.coerceAtLeast(0)
        set(value) {
            field = value.coerceAtLeast(0)
            syncSpacerMetrics()
        }

    var spacerHeightPx: Int = heightPx.coerceAtLeast(0)
        set(value) {
            field = value.coerceAtLeast(0)
            syncSpacerMetrics()
        }

    var weight: Float = weight.coerceAtLeast(0f)
        set(value) {
            field = value.coerceAtLeast(0f)
            syncSpacerMetrics()
        }

    val isFill: Boolean
        get() = weight > 0f

    init {
        htmlTag = "genericui:spacer"
        syncSpacerMetrics()
    }

    private fun syncSpacerMetrics() {
        val w = spacerWidthPx
        val h = spacerHeightPx
        val wt = weight
        setAttribute("spacerWidthPx", w.toString())
        setAttribute("spacerHeightPx", h.toString())
        setAttribute("spacerWeight", wt.toString())
        setAttribute("spacerFill", (wt > 0f).toString())
        style.update {
            display = CssDisplay.INLINE_BLOCK
            pointerEvents = CssPointerEvents.NONE
            if (w > 0) {
                val wl = CssLength.px(w)
                width = wl
                minWidth = wl
            } else {
                width = null
                minWidth = null
            }
            if (h > 0) {
                val hl = CssLength.px(h)
                height = hl
                minHeight = hl
            } else {
                height = null
                minHeight = null
            }
            if (wt > 0f) {
                val basis = when {
                    w > 0 -> CssLength.px(w)
                    h > 0 -> CssLength.px(h)
                    else -> CssLength.percent(0)
                }
                setFlex(wt, 1f, basis)
            } else {
                setFlex(0f, 0f, CssLength.AUTO)
            }
        }
        if (wt > 0f) {
            addClass("flex-grow-1")
            removeClass("flex-shrink-0")
        } else {
            removeClass("flex-grow-1")
            addClass("flex-shrink-0")
        }
    }

    override fun onAttachNative(impl: NativeImpl<*>) {
        super.onAttachNative(impl)
        impl.setAttribute("spacerWidthPx", spacerWidthPx.toString())
        impl.setAttribute("spacerHeightPx", spacerHeightPx.toString())
        impl.setAttribute("spacerWeight", weight.toString())
        impl.setAttribute("spacerFill", (weight > 0f).toString())
    }

    companion object {
        fun horizontal(widthPx: Int): Spacer = Spacer(widthPx = widthPx, heightPx = 0, weight = 0f)
        fun vertical(heightPx: Int): Spacer = Spacer(widthPx = 0, heightPx = heightPx, weight = 0f)
        fun fixed(widthPx: Int, heightPx: Int = widthPx): Spacer = Spacer(widthPx = widthPx, heightPx = heightPx, weight = 0f)
        fun fill(weight: Float = 1f): Spacer = Spacer(widthPx = 0, heightPx = 0, weight = weight)
        fun expanding(weight: Float = 1f): Spacer = Spacer(widthPx = 0, heightPx = 0, weight = weight)
    }
}
