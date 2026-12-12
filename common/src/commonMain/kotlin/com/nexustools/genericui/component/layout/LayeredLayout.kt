package com.nexustools.genericui.component.layout

import com.nexustools.genericui.core.AbstractComponent
import com.nexustools.genericui.core.AbstractContainer
import com.nexustools.genericui.enums.bootstrap.PositionMode
import com.nexustools.genericui.enums.css.CssPointerEvents
import com.nexustools.genericui.enums.css.CssPosition
import com.nexustools.genericui.style.css.CssLength
import com.nexustools.genericui.style.css.CssTransform

/**
 * Composite layout helper (`LayeredLayout`) that stacks child components in layers inside [host]
 * with per-child [LayerConstraint] rules ([LayerSizingMode.FILL] vs [LayerSizingMode.FLOAT]).
 */
open class LayeredLayout(
    host: AbstractContainer = Container("genericui:layered-container", "gui-layered-container"),
    breakpointSpec: HybridBreakpointSpec = HybridBreakpointSpec.DEFAULT
) : Layout<LayeredLayoutImpl>(host, breakpointSpec) {

    private val constraintsByChild = linkedMapOf<AbstractComponent, LayerConstraint>()

    val layers: List<AbstractComponent>
        get() = host.children.toList()

    val layerEntries: List<Pair<AbstractComponent, LayerConstraint>>
        get() = host.children.map { it to (constraintsByChild[it] ?: LayerConstraint.fill()) }

    init {
        ensureMounted()
    }

    override fun createImpl(factory: LayoutFactory): LayeredLayoutImpl =
        factory.createLayeredLayout(this)

    override fun onMount() {
        syncHostStyle()
        impl.syncLayers()
    }

    internal fun syncHostStyle() {
        host.addClass("gui-layered-container")
        host.setAttribute("isLayeredHost", "true")
        val parent = host.parent
        val isAspectRatioChild = parent is AspectRatioContainer || parent?.hasClass("ratio") == true
        val isLayeredChild = parent is LayeredContainer || host.hasClass("gui-layer-item")
        val currentPos = host.style.position
        val bsPos = host.bootstrap.position
        if (isAspectRatioChild) {
            if (bsPos == PositionMode.RELATIVE) {
                host.bootstrap.position = null
            }
            host.style.update {
                position = CssPosition.ABSOLUTE
                top = CssLength.ZERO
                left = CssLength.ZERO
                width = CssLength.PERCENT_100
                height = CssLength.PERCENT_100
            }
        } else if (
            isLayeredChild ||
            currentPos == CssPosition.ABSOLUTE ||
            currentPos == CssPosition.FIXED ||
            bsPos == PositionMode.ABSOLUTE ||
            bsPos == PositionMode.FIXED
        ) {
            if (bsPos == PositionMode.RELATIVE) {
                host.bootstrap.position = null
            }
            host.style.update {
                if (position == null || position == CssPosition.STATIC) {
                    position = CssPosition.ABSOLUTE
                }
                if (width == null) width = CssLength.PERCENT_100
                if (height == null) height = CssLength.PERCENT_100
            }
        } else {
            host.style.update {
                if (width == null) width = CssLength.PERCENT_100
                if (height == null) height = CssLength.PERCENT_100
            }
        }
    }

    fun addLayer(
        component: AbstractComponent,
        constraint: LayerConstraint = LayerConstraint.fill()
    ): AbstractComponent {
        constraintsByChild[component] = constraint
        applyConstraintToComponent(component, constraint)
        if (!host.children.contains(component)) {
            host.addChild(component)
        }
        impl.syncLayers()
        return component
    }

    internal fun insertLayerAt(
        component: AbstractComponent,
        index: Int,
        constraint: LayerConstraint
    ): AbstractComponent {
        constraintsByChild[component] = constraint
        applyConstraintToComponent(component, constraint)
        if (!host.children.contains(component)) {
            host.addChild(component, index)
        } else {
            impl.syncLayers()
        }
        return component
    }

    fun addFillLayer(
        component: AbstractComponent,
        zIndex: Int = 0,
        passThroughPointerEvents: Boolean = false
    ): AbstractComponent = addLayer(
        component = component,
        constraint = LayerConstraint.fill(
            zIndex = zIndex,
            passThroughPointerEvents = passThroughPointerEvents
        )
    )

    fun addFloatingLayer(
        component: AbstractComponent,
        alignment: LayerAlignment = LayerAlignment.TOP_START,
        offsetXPx: Int = 0,
        offsetYPx: Int = 0,
        leftPercent: Float? = null,
        topPercent: Float? = null,
        rightPx: Int? = null,
        bottomPx: Int? = null,
        zIndex: Int = 10,
        passThroughPointerEvents: Boolean = false
    ): AbstractComponent = addLayer(
        component = component,
        constraint = LayerConstraint.float(
            alignment = alignment,
            offsetXPx = offsetXPx,
            offsetYPx = offsetYPx,
            leftPercent = leftPercent,
            topPercent = topPercent,
            rightPx = rightPx,
            bottomPx = bottomPx,
            zIndex = zIndex,
            passThroughPointerEvents = passThroughPointerEvents
        )
    )

    fun setLayerConstraint(component: AbstractComponent, constraint: LayerConstraint) {
        constraintsByChild[component] = constraint
        applyConstraintToComponent(component, constraint)
        if (isMounted) {
            impl.syncLayers()
        }
    }

    fun getLayerConstraint(component: AbstractComponent): LayerConstraint? =
        constraintsByChild[component]

    fun removeLayer(component: AbstractComponent) {
        constraintsByChild.remove(component)
        host.removeChild(component)
        if (isMounted) {
            impl.syncLayers()
        }
    }

    fun clearLayers() {
        constraintsByChild.clear()
        host.clearChildren()
        if (isMounted) {
            impl.syncLayers()
        }
    }

    internal fun registerDefaultConstraintIfAbsent(child: AbstractComponent) {
        if (!constraintsByChild.containsKey(child)) {
            val defaultConstraint = LayerConstraint.fill()
            constraintsByChild[child] = defaultConstraint
            applyConstraintToComponent(child, defaultConstraint)
        }
    }

    internal fun applyConstraintToComponent(child: AbstractComponent, constraint: LayerConstraint) {
        child.setAttribute("layerSizingMode", constraint.sizingMode.name)
        child.setAttribute("layerAlignment", constraint.alignment.name)
        child.setAttribute("layerOffsetXPx", constraint.offsetXPx.toString())
        child.setAttribute("layerOffsetYPx", constraint.offsetYPx.toString())
        child.setAttribute("layerLeftPercent", constraint.leftPercent?.toString() ?: "")
        child.setAttribute("layerTopPercent", constraint.topPercent?.toString() ?: "")
        child.setAttribute("layerRightPx", constraint.rightPx?.toString() ?: "")
        child.setAttribute("layerBottomPx", constraint.bottomPx?.toString() ?: "")
        child.setAttribute("layerZIndex", constraint.zIndex.toString())
        child.setAttribute("layerPassThrough", constraint.passThroughPointerEvents.toString())

        child.addClass("gui-layer-item")
        if (constraint.passThroughPointerEvents) {
            child.addClass("gui-layer-pass-through")
        } else {
            child.removeClass("gui-layer-pass-through")
        }

        val wasFloat = child.hasClass("gui-layer-fill").not() && child.hasClass("gui-layer-float")
        if (constraint.sizingMode == LayerSizingMode.FILL) {
            child.addClass("gui-layer-fill")
            child.removeClass("gui-layer-float")
        } else {
            child.addClass("gui-layer-float")
            child.removeClass("gui-layer-fill")
        }

        child.style.update {
            position = CssPosition.ABSOLUTE
            zIndex = constraint.zIndex
            pointerEvents = if (constraint.passThroughPointerEvents) CssPointerEvents.NONE else null

            if (constraint.sizingMode == LayerSizingMode.FILL) {
                top = CssLength.px(constraint.offsetYPx)
                left = CssLength.px(constraint.offsetXPx)
                width = CssLength.PERCENT_100
                height = CssLength.PERCENT_100
                right = null
                bottom = null
                if (wasFloat) {
                    transform = null
                }
            } else {
                if (constraint.leftPercent != null) {
                    val pct = constraint.leftPercent.coerceIn(0f, 100f)
                    left = if (constraint.offsetXPx != 0) {
                        CssLength.percent(pct) + CssLength.px(constraint.offsetXPx)
                    } else {
                        CssLength.percent(pct)
                    }
                    right = null
                } else if (constraint.rightPx != null) {
                    right = CssLength.px(constraint.rightPx - constraint.offsetXPx)
                    left = null
                } else {
                    when (constraint.alignment) {
                        LayerAlignment.TOP_START,
                        LayerAlignment.CENTER_START,
                        LayerAlignment.BOTTOM_START -> {
                            left = CssLength.px(constraint.offsetXPx)
                            right = null
                        }
                        LayerAlignment.TOP_CENTER,
                        LayerAlignment.CENTER,
                        LayerAlignment.BOTTOM_CENTER -> {
                            left = if (constraint.offsetXPx != 0) {
                                CssLength.PERCENT_50 + CssLength.px(constraint.offsetXPx)
                            } else {
                                CssLength.PERCENT_50
                            }
                            right = null
                        }
                        LayerAlignment.TOP_END,
                        LayerAlignment.CENTER_END,
                        LayerAlignment.BOTTOM_END -> {
                            right = CssLength.px(-constraint.offsetXPx)
                            left = null
                        }
                    }
                }

                if (constraint.topPercent != null) {
                    val pct = constraint.topPercent.coerceIn(0f, 100f)
                    top = if (constraint.offsetYPx != 0) {
                        CssLength.percent(pct) + CssLength.px(constraint.offsetYPx)
                    } else {
                        CssLength.percent(pct)
                    }
                    bottom = null
                } else if (constraint.bottomPx != null) {
                    bottom = CssLength.px(constraint.bottomPx - constraint.offsetYPx)
                    top = null
                } else {
                    when (constraint.alignment) {
                        LayerAlignment.TOP_START,
                        LayerAlignment.TOP_CENTER,
                        LayerAlignment.TOP_END -> {
                            top = CssLength.px(constraint.offsetYPx)
                            bottom = null
                        }
                        LayerAlignment.CENTER_START,
                        LayerAlignment.CENTER,
                        LayerAlignment.CENTER_END -> {
                            top = if (constraint.offsetYPx != 0) {
                                CssLength.PERCENT_50 + CssLength.px(constraint.offsetYPx)
                            } else {
                                CssLength.PERCENT_50
                            }
                            bottom = null
                        }
                        LayerAlignment.BOTTOM_START,
                        LayerAlignment.BOTTOM_CENTER,
                        LayerAlignment.BOTTOM_END -> {
                            bottom = CssLength.px(-constraint.offsetYPx)
                            top = null
                        }
                    }
                }

                val txPct = when (constraint.alignment) {
                    LayerAlignment.TOP_CENTER,
                    LayerAlignment.CENTER,
                    LayerAlignment.BOTTOM_CENTER -> -50f
                    LayerAlignment.TOP_END,
                    LayerAlignment.CENTER_END,
                    LayerAlignment.BOTTOM_END -> if (constraint.leftPercent != null) -100f else 0f
                    else -> 0f
                }
                val tyPct = when (constraint.alignment) {
                    LayerAlignment.CENTER_START,
                    LayerAlignment.CENTER,
                    LayerAlignment.CENTER_END -> -50f
                    LayerAlignment.BOTTOM_START,
                    LayerAlignment.BOTTOM_CENTER,
                    LayerAlignment.BOTTOM_END -> if (constraint.topPercent != null) -100f else 0f
                    else -> 0f
                }
                transform = if (txPct != 0f || tyPct != 0f) {
                    CssTransform.translate(CssLength.percent(txPct), CssLength.percent(tyPct))
                } else {
                    null
                }
            }
        }
    }
}
