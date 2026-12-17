package com.nexustools.genericui.component.layout

import com.nexustools.genericui.core.AbstractComponent
import com.nexustools.genericui.enums.bootstrap.AlignSelf
import com.nexustools.genericui.enums.bootstrap.DisplayMode
import com.nexustools.genericui.enums.bootstrap.FlexDirection
import com.nexustools.genericui.enums.bootstrap.SpacingScale
import com.nexustools.genericui.enums.css.CssDisplay
import com.nexustools.genericui.style.css.CssAspectRatio
import com.nexustools.genericui.style.css.CssLength
import kotlin.math.abs

/**
 * Vertical flex stack container (`flex-direction: column`) with per-child [StackConstraint] support.
 */
open class VStack(gap: SpacingScale? = null) :
    Container("genericui:vstack", "d-flex"),
    ConstraintPreservingContainer {

    constructor(gapPx: Int) : this(null) {
        this.gapPx = gapPx
    }

    private val childConstraints = LinkedHashMap<AbstractComponent, StackConstraint>()

    var gap: SpacingScale? = gap
        set(value) {
            field = value
            bootstrap.gap = value
        }

    var gapPx: Int = 8
        set(value) {
            field = value.coerceAtLeast(0)
            style.gap = CssLength.px(field)
        }

    init {
        bootstrap.display = DisplayMode.FLEX
        bootstrap.flexDirection = FlexDirection.COLUMN
        addClass("flex-column")
        style.display = CssDisplay.FLEX
        style.flexDirection = FlexDirection.COLUMN
        if (gap != null) {
            bootstrap.gap = gap
        }
    }

    override fun addChild(child: AbstractComponent, index: Int) {
        if (child is Spacer && child !in childConstraints) {
            val constraint = if (child.weight > 0f) {
                StackConstraint(
                    weight = child.weight,
                    flexShrink = 1f,
                    fillCrossAxis = false,
                    widthPx = child.spacerWidthPx.takeIf { it > 0 },
                    heightPx = child.spacerHeightPx.takeIf { it > 0 },
                    minWidthPx = child.spacerWidthPx.takeIf { it > 0 },
                    minHeightPx = child.spacerHeightPx.takeIf { it > 0 }
                )
            } else {
                StackConstraint.fixed(
                    widthPx = child.spacerWidthPx.takeIf { it > 0 },
                    heightPx = child.spacerHeightPx.takeIf { it > 0 },
                    fillCrossAxis = false
                )
            }
            childConstraints[child] = constraint
            applyConstraintToChild(child, constraint)
        }
        super.addChild(child, index)
    }

    fun addChild(child: AbstractComponent, constraint: StackConstraint, index: Int = -1) {
        childConstraints[child] = constraint
        applyConstraintToChild(child, constraint)
        super.addChild(child, index)
    }

    fun addChild(child: AbstractComponent, weight: Float, index: Int = -1) {
        addChild(child, StackConstraint.weight(weight), index)
    }

    fun setChildConstraint(child: AbstractComponent, constraint: StackConstraint) {
        childConstraints[child] = constraint
        applyConstraintToChild(child, constraint)
    }

    fun setChildWeight(child: AbstractComponent, weight: Float) {
        setChildConstraint(child, StackConstraint.weight(weight))
    }

    fun getChildConstraint(child: AbstractComponent): StackConstraint? = childConstraints[child]

    override fun captureChildConstraint(child: AbstractComponent): Any? =
        getChildConstraint(child)

    override fun insertChildWithConstraint(child: AbstractComponent, index: Int, constraint: Any?) {
        if (constraint is StackConstraint) {
            addChild(child, constraint, index)
        } else {
            addChild(child, index)
        }
    }

    fun getChildWeight(child: AbstractComponent): Float? = childConstraints[child]?.weight

    fun clearChildConstraint(child: AbstractComponent) {
        if (childConstraints.remove(child) != null) {
            resetChildConstraintStyles(child)
        }
    }

    override fun removeChild(child: AbstractComponent): Boolean {
        childConstraints.remove(child)
        return super.removeChild(child)
    }

    override fun removeChildPreservingNativePeer(child: AbstractComponent): Boolean {
        childConstraints.remove(child)
        return super.removeChildPreservingNativePeer(child)
    }

    override fun clearChildren() {
        childConstraints.clear()
        super.clearChildren()
    }

    override fun clearChildrenPreservingNativePeers() {
        childConstraints.clear()
        super.clearChildrenPreservingNativePeers()
    }

    private fun applyConstraintToChild(child: AbstractComponent, constraint: StackConstraint) {
        val weight = constraint.weight
        val shrink = constraint.flexShrink ?: if ((weight ?: 0f) > 0f) 1f else 0f
        val parsedBasis = constraint.flexBasis ?: if ((weight ?: 0f) > 0f) CssLength.percent(0) else CssLength.AUTO

        if (weight != null) {
            val coercedWeight = weight.coerceAtLeast(0f)
            child.style.setFlex(coercedWeight, shrink, parsedBasis)
            child.setAttribute("data-stack-weight", formatFloat(coercedWeight))
            if (coercedWeight > 0f) {
                child.addClass("flex-grow-1")
            } else {
                child.removeClass("flex-grow-1")
            }
        } else {
            child.style.flexGrow = null
            child.removeAttribute("data-stack-weight")
            child.removeClass("flex-grow-1")
        }

        child.style.flexShrink = shrink
        if (shrink == 0f) {
            child.addClass("flex-shrink-0")
        } else {
            child.removeClass("flex-shrink-0")
        }

        child.style.flexBasis = parsedBasis

        val ratio = constraint.aspectRatio
        if (ratio != null && ratio > 0f) {
            child.style.aspectRatio = parseAspectRatioObject(ratio)
            child.setAttribute("data-stack-aspect-ratio", formatFloat(ratio))
        } else {
            child.style.aspectRatio = null
            child.removeAttribute("data-stack-aspect-ratio")
        }

        if (constraint.shrinkCrossAxis) {
            child.setAttribute("data-stack-shrink-cross", "true")
            child.bootstrap.alignSelf = constraint.alignSelf ?: AlignSelf.STRETCH
            child.style.width = CssLength.ZERO
            child.style.minWidth = CssLength.PERCENT_100
            child.style.maxWidth = CssLength.PERCENT_100
            if (constraint.heightPx == null && (weight ?: 0f) <= 0f) {
                child.style.height = CssLength.AUTO
            }
        } else {
            child.removeAttribute("data-stack-shrink-cross")
            if (constraint.fillCrossAxis) {
                child.bootstrap.alignSelf = constraint.alignSelf ?: AlignSelf.STRETCH
                if (constraint.widthPx == null) {
                    child.style.width = CssLength.PERCENT_100
                }
            } else if (constraint.alignSelf != null) {
                child.bootstrap.alignSelf = constraint.alignSelf
            }
        }

        if (constraint.widthPx != null && !constraint.shrinkCrossAxis) {
            child.style.width = CssLength.px(constraint.widthPx)
        }
        if (constraint.heightPx != null) {
            child.style.height = CssLength.px(constraint.heightPx)
        } else if ((weight ?: 0f) > 0f) {
            child.style.height = null
        }

        if (constraint.minWidthPx != null && !constraint.shrinkCrossAxis) {
            child.style.minWidth = CssLength.px(constraint.minWidthPx)
        }
        if (constraint.minHeightPx != null) {
            child.style.minHeight = CssLength.px(constraint.minHeightPx)
        } else if ((weight ?: 0f) > 0f) {
            child.style.minHeight = CssLength.ZERO
        }
        if (constraint.maxWidthPx != null && !constraint.shrinkCrossAxis) {
            child.style.maxWidth = CssLength.px(constraint.maxWidthPx)
        }
        if (constraint.maxHeightPx != null) {
            child.style.maxHeight = CssLength.px(constraint.maxHeightPx)
        }
    }

    private fun resetChildConstraintStyles(child: AbstractComponent) {
        val hadShrinkCross = child.getAttribute("data-stack-shrink-cross") == "true"
        child.style.flexGrow = null
        child.style.flexShrink = null
        child.style.flexBasis = null
        child.style.aspectRatio = null
        if (hadShrinkCross) {
            child.style.width = null
            child.style.minWidth = null
            child.style.maxWidth = null
            child.style.height = null
        }
        child.removeAttribute("data-stack-weight")
        child.removeAttribute("data-stack-aspect-ratio")
        child.removeAttribute("data-stack-shrink-cross")
        child.removeClass("flex-grow-1")
        child.removeClass("flex-shrink-0")
    }

    private fun formatFloat(value: Float): String {
        val asInt = value.toInt()
        return if (abs(value - asInt.toFloat()) < 0.0001f) {
            asInt.toString()
        } else {
            value.toString()
        }
    }

    private fun parseAspectRatioObject(ratio: Float): CssAspectRatio = when {
        abs(ratio - (16f / 9f)) < 0.01f -> CssAspectRatio.RATIO_16_9
        abs(ratio - (4f / 3f)) < 0.01f -> CssAspectRatio.RATIO_4_3
        abs(ratio - (21f / 9f)) < 0.01f -> CssAspectRatio.RATIO_21_9
        abs(ratio - 1f) < 0.01f -> CssAspectRatio.RATIO_1_1
        else -> CssAspectRatio(ratio, 1f)
    }
}
