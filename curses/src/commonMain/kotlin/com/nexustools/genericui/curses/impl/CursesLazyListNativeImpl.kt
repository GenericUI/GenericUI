package com.nexustools.genericui.curses.impl

import com.nexustools.genericui.component.lazy.LazyList
import com.nexustools.genericui.core.NativeImpl
import com.nexustools.genericui.curses.core.CursesBaseContainerNativeImpl
import com.nexustools.genericui.curses.core.CursesWidgetHandle
import com.nexustools.genericui.curses.terminal.CursesInputEvent
import com.nexustools.genericui.curses.terminal.CursesScreenBuffer
import com.nexustools.genericui.enums.ui.Orientation
import com.nexustools.genericui.nativeimpl.lazy.LazyListNativeImpl

/**
 * Pure-text virtualized [LazyListNativeImpl] that materializes and paints ONLY the visible
 * viewport item slice (`[firstVisible..lastVisible]`), with `▲█░▼` scrollbar and keyboard/wheel scrolling.
 */
internal class CursesLazyListNativeImpl(
    val component: LazyList = LazyList(),
    onTriggerRelayout: () -> Unit = {}
) : CursesBaseContainerNativeImpl<CursesWidgetHandle>(
    nativeWidget = CursesWidgetHandle("genericui:lazylist", "lazy-list"),
    componentClassPrefix = "lazy-list",
    onTriggerRelayout = onTriggerRelayout
), LazyListNativeImpl<CursesWidgetHandle> {

    private var orientationState: Orientation = component.orientation
    private var totalItemCountState: Int = 0
    private var itemFactoryState: ((Int) -> NativeImpl<*>)? = null
    private var scrollOffsetItems: Int = 0
    private var firstActiveIndexState: Int = 0
    private var lastActiveIndexState: Int = -1
    private var estimatedItemExtentPxState: Float = component.estimatedItemExtentPx
    private var onViewportScrollChangedListener: ((Float, Float) -> Unit)? = null
    private val materializedVisible = linkedMapOf<Int, CursesWidgetHandle>()

    val materializedVisibleIndices: Set<Int>
        get() = materializedVisible.keys.toSet()

    init {
        nativeWidget.isFocusable = true
        nativeWidget.onPaint = { buffer, x, y, w, h, focused ->
            paintLazyList(buffer, x, y, w, h, focused)
        }
        nativeWidget.onKeyEvent = { ev ->
            if (totalItemCountState <= 0) {
                false
            } else {
                val pageRows = nativeWidget.cellH.coerceAtLeast(1)
                val maxScroll = (totalItemCountState - pageRows).coerceAtLeast(0)
                val next = when (ev.key) {
                    "ArrowDown", "Down" -> (scrollOffsetItems + 1).coerceAtMost(maxScroll)
                    "ArrowUp", "Up" -> (scrollOffsetItems - 1).coerceAtLeast(0)
                    "PageDown" -> (scrollOffsetItems + pageRows).coerceAtMost(maxScroll)
                    "PageUp" -> (scrollOffsetItems - pageRows).coerceAtLeast(0)
                    "Home" -> 0
                    "End" -> maxScroll
                    else -> null
                }
                if (next != null) {
                    scrollToIndex(next)
                    true
                } else {
                    false
                }
            }
        }
        nativeWidget.onMouseEvent = { ev, _, _ ->
            when (ev.action) {
                CursesInputEvent.MouseAction.WHEEL_UP -> {
                    scrollToIndex((scrollOffsetItems - 1).coerceAtLeast(0))
                    true
                }
                CursesInputEvent.MouseAction.WHEEL_DOWN -> {
                    val maxScroll = (totalItemCountState - nativeWidget.cellH.coerceAtLeast(1)).coerceAtLeast(0)
                    scrollToIndex((scrollOffsetItems + 1).coerceAtMost(maxScroll))
                    true
                }
                else -> false
            }
        }
    }

    private fun paintLazyList(buffer: CursesScreenBuffer, x: Int, y: Int, w: Int, h: Int, focused: Boolean) {
        if (w <= 0 || h <= 0) return
        val bg = resolveWidgetBackground(nativeWidget, CURSES_DEFAULT_BG)
        buffer.fillRect(x, y, w, h, " ", CURSES_DEFAULT_FG, bg)
        if (totalItemCountState <= 0) return

        val hasVBar = orientationState == Orientation.VERTICAL && totalItemCountState > h && w > 1
        val contentW = if (hasVBar) w - 1 else w

        if (nativeWidget.children.isNotEmpty()) {
            // Children already bound by LazyList component: position visible children in viewport rows.
            val visCount = minOf(h, nativeWidget.children.size)
            for (row in 0 until visCount) {
                val child = nativeWidget.children[row]
                child.cellX = x
                child.cellY = y + row
                child.cellW = contentW
                child.cellH = 1
                child.paintTree(buffer)
            }
        } else {
            val factory = itemFactoryState ?: return
            val firstIdx = scrollOffsetItems.coerceIn(0, (totalItemCountState - 1).coerceAtLeast(0))
            val lastIdx = (firstIdx + h - 1).coerceAtMost(totalItemCountState - 1)
            val toKeep = firstIdx..lastIdx
            materializedVisible.keys.toList().forEach { idx ->
                if (idx !in toKeep) materializedVisible.remove(idx)
            }
            for (idx in firstIdx..lastIdx) {
                val handle = materializedVisible.getOrPut(idx) {
                    (factory(idx).nativeWidget as? CursesWidgetHandle) ?: CursesWidgetHandle("lazy-item")
                }
                val row = idx - firstIdx
                handle.cellX = x
                handle.cellY = y + row
                handle.cellW = contentW
                handle.cellH = 1
                handle.paintTree(buffer)
            }
        }

        if (hasVBar) {
            drawVerticalScrollbar(
                buffer = buffer,
                x = x + w - 1,
                y = y,
                height = h,
                scrollOffset = scrollOffsetItems,
                viewportExtent = h,
                totalExtent = totalItemCountState,
                fg = if (focused) CURSES_FOCUS_FG else CURSES_MUTED_FG,
                bg = bg
            )
        }
    }

    override fun setOrientation(orientation: Orientation) {
        orientationState = orientation
        requestRelayoutIfNeeded()
    }

    override fun setItemCount(count: Int, itemFactory: (index: Int) -> NativeImpl<*>) {
        totalItemCountState = count.coerceAtLeast(0)
        itemFactoryState = itemFactory
        materializedVisible.clear()
        nativeWidget.invalidate()
    }

    override fun notifyItemRangeChanged(startIndex: Int, count: Int) {
        for (i in startIndex until (startIndex + count)) {
            materializedVisible.remove(i)
        }
        nativeWidget.invalidate()
    }

    override fun scrollToIndex(index: Int) {
        val clamped = index.coerceIn(0, (totalItemCountState - 1).coerceAtLeast(0))
        if (clamped != scrollOffsetItems) {
            scrollOffsetItems = clamped
            onViewportScrollChangedListener?.invoke(clamped * estimatedItemExtentPxState, nativeWidget.cellH * estimatedItemExtentPxState)
            nativeWidget.invalidate()
        }
    }

    override fun setEstimatedItemExtent(extentPx: Float, overscanItems: Int) {
        estimatedItemExtentPxState = extentPx.coerceAtLeast(1f)
    }

    override fun updateViewportMetrics(
        scrollOffsetPx: Float,
        viewportExtentPx: Float,
        firstActiveIndex: Int,
        lastActiveIndex: Int,
        leadingSpacerPx: Float,
        trailingSpacerPx: Float,
        totalContentExtentPx: Float
    ) {
        firstActiveIndexState = firstActiveIndex
        lastActiveIndexState = lastActiveIndex
        scrollOffsetItems = firstActiveIndex.coerceAtLeast(0)
        nativeWidget.invalidate()
    }

    override fun setOnViewportScrollChanged(listener: ((scrollOffsetPx: Float, viewportExtentPx: Float) -> Unit)?) {
        onViewportScrollChangedListener = listener
    }
}
