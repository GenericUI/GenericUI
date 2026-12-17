package com.nexustools.genericui.curses.impl

import com.nexustools.genericui.component.layout.ScrollView
import com.nexustools.genericui.curses.core.CursesBaseContainerNativeImpl
import com.nexustools.genericui.curses.core.CursesWidgetHandle
import com.nexustools.genericui.nativeimpl.layout.ScrollViewNativeImpl

/**
 * Pure-text Curses [ScrollViewNativeImpl] with vertical scrollbar (`▲█░▼`),
 * mouse wheel scrolling, and `Up`/`Down`/`PageUp`/`PageDown`/`Home`/`End` key support.
 */
internal class CursesScrollViewNativeImpl(
    val component: ScrollView = ScrollView(),
    onTriggerRelayout: () -> Unit = {}
) : CursesBaseContainerNativeImpl<CursesWidgetHandle>(
    nativeWidget = CursesWidgetHandle("genericui:scrollview", "overflow-auto"),
    componentClassPrefix = "overflow-auto",
    onTriggerRelayout = onTriggerRelayout
), ScrollViewNativeImpl<CursesWidgetHandle> {

    constructor(tagName: String, onTriggerRelayout: () -> Unit = {}) : this(ScrollView(), onTriggerRelayout) {
        nativeWidget.attributes["tagName"] = tagName
    }

    init {
        nativeWidget.isFocusable = true
        nativeWidget.onPaint = { buffer, x, y, w, h, focused ->
            val contentH = computeContentHeight()
            if (contentH > h && w > 1 && h > 0) {
                drawVerticalScrollbar(
                    buffer = buffer,
                    x = x + w - 1,
                    y = y,
                    height = h,
                    scrollOffset = nativeWidget.scrollY,
                    viewportExtent = h,
                    totalExtent = contentH,
                    fg = if (focused) CURSES_FOCUS_FG else CURSES_MUTED_FG,
                    bg = resolveWidgetBackground(nativeWidget, CURSES_DEFAULT_BG)
                )
            }
        }
        nativeWidget.onKeyEvent = { ev ->
            val pageStep = (nativeWidget.cellH - 1).coerceAtLeast(1)
            val maxY = computeMaxScrollY()
            val nextY = when (ev.key) {
                "ArrowDown", "Down" -> (nativeWidget.scrollY + 1).coerceAtMost(maxY)
                "ArrowUp", "Up" -> (nativeWidget.scrollY - 1).coerceAtLeast(0)
                "PageDown" -> (nativeWidget.scrollY + pageStep).coerceAtMost(maxY)
                "PageUp" -> (nativeWidget.scrollY - pageStep).coerceAtLeast(0)
                "Home" -> 0
                "End" -> maxY
                else -> null
            }
            if (nextY != null) {
                setScrollPosition(nativeWidget.scrollX, nextY, false)
                true
            } else {
                false
            }
        }
        setOnWheel { we ->
            val delta = if (we.deltaY > 0f) 1 else if (we.deltaY < 0f) -1 else 0
            if (delta != 0) {
                setScrollPosition(nativeWidget.scrollX, (nativeWidget.scrollY + delta).coerceIn(0, computeMaxScrollY()), false)
            }
        }
    }

    private fun computeContentHeight(): Int {
        var maxBottom = nativeWidget.scrollHeight
        for (child in nativeWidget.children) {
            if (!child.isVisible) continue
            val b = (child.cellY - nativeWidget.cellY) + nativeWidget.scrollY + child.cellH
            if (b > maxBottom) maxBottom = b
        }
        return maxBottom.coerceAtLeast(nativeWidget.cellH)
    }

    private fun computeMaxScrollY(): Int =
        (computeContentHeight() - nativeWidget.cellH).coerceAtLeast(0)

    override fun scrollToBottom() {
        setScrollPosition(nativeWidget.scrollX, computeMaxScrollY(), false)
    }
}
