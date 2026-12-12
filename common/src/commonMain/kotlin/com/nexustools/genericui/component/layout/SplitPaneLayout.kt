package com.nexustools.genericui.component.layout

import com.nexustools.genericui.core.AbstractComponent
import com.nexustools.genericui.core.AbstractContainer
import com.nexustools.genericui.enums.bootstrap.DisplayMode
import com.nexustools.genericui.enums.bootstrap.FlexDirection
import com.nexustools.genericui.enums.ui.Orientation
import kotlin.math.roundToInt

/**
 * Resizable 2-pane split layout helper (`SplitPaneLayout`) managing a primary pane, a divider bar,
 * and a secondary pane in either [Orientation.HORIZONTAL] or [Orientation.VERTICAL] orientation.
 */
open class SplitPaneLayout(
    host: AbstractContainer = Container("genericui:splitpane", "split-pane"),
    orientation: Orientation = Orientation.HORIZONTAL,
    dividerPosition: Float = 0.5f,
    breakpointSpec: HybridBreakpointSpec = HybridBreakpointSpec.DEFAULT
) : Layout<SplitPaneLayoutImpl>(host, breakpointSpec) {

    constructor(
        orientation: Orientation,
        dividerPosition: Float = 0.5f,
        breakpointSpec: HybridBreakpointSpec = HybridBreakpointSpec.DEFAULT
    ) : this(
        host = Container("genericui:splitpane", "split-pane"),
        orientation = orientation,
        dividerPosition = dividerPosition,
        breakpointSpec = breakpointSpec
    )

    val firstPaneHost: Container = Container("div", "gui-split-pane-first")
    val dividerBar: Container = Container("div", "gui-split-pane-divider")
    val secondPaneHost: Container = Container("div", "gui-split-pane-second")

    var orientation: Orientation = orientation
        set(value) {
            if (field != value) {
                field = value
                if (isMounted) impl.syncSplitPane()
            }
        }

    var dividerPosition: Float = dividerPosition.coerceIn(0.05f, 0.95f)
        set(value) {
            val clamped = value.coerceIn(0.05f, 0.95f)
            val changed = (field != clamped)
            field = clamped
            if (isMounted) impl.syncSplitPane()
            if (changed) {
                onDividerPositionChanged?.invoke(clamped)
            }
        }

    var onDividerPositionChanged: ((Float) -> Unit)? = null

    val firstPane: AbstractComponent?
        get() = firstPaneHost.children.firstOrNull()

    val secondPane: AbstractComponent?
        get() = secondPaneHost.children.firstOrNull()

    init {
        ensureMounted()
    }

    override fun createImpl(factory: LayoutFactory): SplitPaneLayoutImpl =
        factory.createSplitPaneLayout(this)

    override fun onMount() {
        host.addClass("split-pane")
        host.bootstrap.display = DisplayMode.FLEX
        if (!host.children.contains(firstPaneHost)) {
            host.addChild(firstPaneHost)
        }
        if (!host.children.contains(dividerBar)) {
            host.addChild(dividerBar)
        }
        if (!host.children.contains(secondPaneHost)) {
            host.addChild(secondPaneHost)
        }
        impl.syncSplitPane()
    }

    fun setFirstPane(component: AbstractComponent?): SplitPaneLayout = apply {
        firstPaneHost.clearChildren()
        if (component != null) {
            firstPaneHost.addChild(component)
        }
        impl.syncSplitPane()
    }

    fun setSecondPane(component: AbstractComponent?): SplitPaneLayout = apply {
        secondPaneHost.clearChildren()
        if (component != null) {
            secondPaneHost.addChild(component)
        }
        impl.syncSplitPane()
    }

    fun setPanes(first: AbstractComponent, second: AbstractComponent): SplitPaneLayout = apply {
        firstPaneHost.clearChildren()
        secondPaneHost.clearChildren()
        firstPaneHost.addChild(first)
        secondPaneHost.addChild(second)
        impl.syncSplitPane()
    }

    fun clearPanes() {
        firstPaneHost.clearChildren()
        secondPaneHost.clearChildren()
        impl.syncSplitPane()
    }

    internal fun isStructuralChild(child: AbstractComponent): Boolean =
        child === firstPaneHost || child === dividerBar || child === secondPaneHost

    /**
     * Synchronizes flex direction, classes, and percentage sizing for [firstPaneHost], [dividerBar], and [secondPaneHost].
     */
    fun applySplitPaneState() {
        val hasFirst = firstPane != null
        val hasSecond = secondPane != null
        val zeroLen = com.nexustools.genericui.style.css.CssLength.ZERO
        val fullLen = com.nexustools.genericui.style.css.CssLength.PERCENT_100

        if (hasFirst && !hasSecond) {
            firstPaneHost.isVisible = true
            dividerBar.isVisible = false
            secondPaneHost.isVisible = false
            firstPaneHost.style.update {
                width = fullLen
                height = fullLen
                flexGrow = 1f
            }
            secondPaneHost.style.update {
                width = zeroLen
                height = zeroLen
                flexGrow = 0f
            }
            if (orientation == Orientation.HORIZONTAL) {
                host.bootstrap.flexDirection = FlexDirection.ROW
                host.addClass("gui-split-pane-horizontal")
                host.removeClass("gui-split-pane-vertical")
            } else {
                host.bootstrap.flexDirection = FlexDirection.COLUMN
                host.addClass("gui-split-pane-vertical")
                host.removeClass("gui-split-pane-horizontal")
            }
            return
        }

        if (!hasFirst && hasSecond) {
            firstPaneHost.isVisible = false
            dividerBar.isVisible = false
            secondPaneHost.isVisible = true
            firstPaneHost.style.update {
                width = zeroLen
                height = zeroLen
                flexGrow = 0f
            }
            secondPaneHost.style.update {
                width = fullLen
                height = fullLen
                flexGrow = 1f
            }
            if (orientation == Orientation.HORIZONTAL) {
                host.bootstrap.flexDirection = FlexDirection.ROW
                host.addClass("gui-split-pane-horizontal")
                host.removeClass("gui-split-pane-vertical")
            } else {
                host.bootstrap.flexDirection = FlexDirection.COLUMN
                host.addClass("gui-split-pane-vertical")
                host.removeClass("gui-split-pane-horizontal")
            }
            return
        }

        firstPaneHost.isVisible = true
        dividerBar.isVisible = hasFirst && hasSecond
        secondPaneHost.isVisible = hasSecond

        val firstPct = (dividerPosition * 100f).roundToInt().coerceIn(5, 95)
        val secondPct = (100 - firstPct).coerceIn(5, 95)

        if (orientation == Orientation.HORIZONTAL) {
            host.bootstrap.flexDirection = FlexDirection.ROW
            host.addClass("gui-split-pane-horizontal")
            host.removeClass("gui-split-pane-vertical")
            firstPaneHost.style.update {
                width = com.nexustools.genericui.style.css.CssLength.percent(firstPct)
                height = fullLen
                flexGrow = dividerPosition
            }
            secondPaneHost.style.update {
                width = com.nexustools.genericui.style.css.CssLength.percent(secondPct)
                height = fullLen
                flexGrow = 1f - dividerPosition
            }
        } else {
            host.bootstrap.flexDirection = FlexDirection.COLUMN
            host.addClass("gui-split-pane-vertical")
            host.removeClass("gui-split-pane-horizontal")
            firstPaneHost.style.update {
                width = fullLen
                height = com.nexustools.genericui.style.css.CssLength.percent(firstPct)
                flexGrow = dividerPosition
            }
            secondPaneHost.style.update {
                width = fullLen
                height = com.nexustools.genericui.style.css.CssLength.percent(secondPct)
                flexGrow = 1f - dividerPosition
            }
        }
    }
}
