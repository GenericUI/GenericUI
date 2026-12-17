package com.nexustools.genericui.curses.core

import com.nexustools.genericui.geometry.EdgeInsets
import com.nexustools.genericui.geometry.Rect
import com.nexustools.genericui.geometry.Size
import com.nexustools.genericui.style.layout.BrowserLayoutEngine
import com.nexustools.genericui.style.layout.ComputedLayoutBox
import com.nexustools.genericui.style.layout.IntrinsicSizeMeasurer
import com.nexustools.genericui.style.layout.LayoutNodeAdapter
import com.nexustools.genericui.style.layout.LayoutStyleSnapshot
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * Bridges GenericUI's [BrowserLayoutEngine] pixel layout coordinates cleanly to integer terminal
 * columns and rows (`cellWidthPx x cellHeightPx` per character cell) and applies cell bounds
 * onto [CursesWidgetHandle] trees without child overlap.
 */
class CursesLayoutController(
    val cellWidthPx: Double = 8.0,
    val cellHeightPx: Double = 16.0
) {
    private val adapter = object : LayoutNodeAdapter<CursesWidgetHandle> {
        override fun childrenOf(node: CursesWidgetHandle): List<CursesWidgetHandle> = node.children

        override fun layoutStyleOf(
            node: CursesWidgetHandle,
            viewportWidthPx: Int,
            viewportHeightPx: Int
        ): LayoutStyleSnapshot {
            val normalizedTag = node.tag.lowercase().removePrefix("genericui:")
            val isWindowNode = normalizedTag == "window"
            val expW = if (isWindowNode) viewportWidthPx else (node.explicitWidthPx ?: 0)
            val expH = if (isWindowNode) viewportHeightPx else (node.explicitHeightPx ?: 0)
            val effectivePadding = if (isWindowNode) {
                val cols = pxToCols(viewportWidthPx).coerceAtLeast(1)
                val rows = pxToRows(viewportHeightPx).coerceAtLeast(1)
                val undecorated = node.runtimeAttributes["windowUndecorated"] == true
                val fullscreen = node.runtimeAttributes["windowFullscreen"] == true
                val inset = if (!undecorated && !fullscreen && cols >= 4 && rows >= 3) 1 else 0
                val headerRows = (node.runtimeAttributes["windowHeaderRows"] as? Int) ?: 0
                val footerRows = (node.runtimeAttributes["windowFooterRows"] as? Int) ?: 0
                EdgeInsets(
                    left = colsToPx(inset) + node.padding.left,
                    top = rowsToPx(inset + headerRows) + node.padding.top,
                    right = colsToPx(inset) + node.padding.right,
                    bottom = rowsToPx(inset + footerRows) + node.padding.bottom
                )
            } else {
                node.padding
            }
            return LayoutStyleSnapshot.fromTypedStyle(
                tagName = node.tag,
                classes = node.classes,
                attributes = node.attributes,
                computedStyle = node.computedStyle,
                componentStyle = node.componentStyle,
                explicitBounds = Rect(0, 0, expW, expH),
                padding = effectivePadding,
                margin = node.margin,
                visible = node.isVisible,
                viewportWidthPx = viewportWidthPx,
                viewportHeightPx = viewportHeightPx
            )
        }

        override fun tagNameOf(node: CursesWidgetHandle): String = node.tag
    }

    private val measurer = IntrinsicSizeMeasurer<CursesWidgetHandle> { node, availableWidthPx, availableHeightPx ->
        val availCols = pxToCols(availableWidthPx).coerceAtLeast(1)
        val availRows = pxToRows(availableHeightPx).coerceAtLeast(1)
        val cellPref = node.onMeasurePreferredSize?.invoke(availCols, availRows)
            ?: defaultPreferredCells(node, availCols, availRows)
        Size(
            width = colsToPx(cellPref.width.coerceAtLeast(1)),
            height = rowsToPx(cellPref.height.coerceAtLeast(1))
        )
    }

    private val engine = BrowserLayoutEngine(
        adapter = adapter,
        measurer = measurer,
        densityScale = 1f,
        fontScale = 1f
    )

    fun layout(root: CursesWidgetHandle, cols: Int, rows: Int): ComputedLayoutBox {
        val safeCols = cols.coerceAtLeast(1)
        val safeRows = rows.coerceAtLeast(1)
        val viewportPx = Rect(0, 0, colsToPx(safeCols), rowsToPx(safeRows))
        val rootBox = engine.computeLayout(root, viewportPx)
        applyComputedBox(root, rootBox, scrollOffsetCols = 0, scrollOffsetRows = 0)
        return rootBox
    }

    fun colsToPx(cols: Int): Int = (cols * cellWidthPx).roundToInt()

    fun rowsToPx(rows: Int): Int = (rows * cellHeightPx).roundToInt()

    fun pxToCols(px: Int): Int = (px / cellWidthPx).roundToInt()

    fun pxToRows(px: Int): Int = (px / cellHeightPx).roundToInt()

    private fun applyComputedBox(
        node: CursesWidgetHandle,
        box: ComputedLayoutBox,
        scrollOffsetCols: Int,
        scrollOffsetRows: Int
    ) {
        if (!box.isVisibleInLayout || !node.isVisible) {
            node.cellX = 0
            node.cellY = 0
            node.cellW = 0
            node.cellH = 0
            node.boundsPx = Rect.ZERO
            return
        }

        val cx = pxToCols(box.borderBox.x) - scrollOffsetCols
        val cy = pxToRows(box.borderBox.y) - scrollOffsetRows
        val cw = pxToCols(box.borderBox.width).coerceAtLeast(if (box.borderBox.width > 0) 1 else 0)
        val ch = pxToRows(box.borderBox.height).coerceAtLeast(if (box.borderBox.height > 0) 1 else 0)

        node.cellX = cx
        node.cellY = cy
        node.cellW = cw
        node.cellH = ch
        node.boundsPx = box.borderBox
        node.zIndex = box.effectiveZIndex
        node.scrollWidth = pxToCols(box.scrollWidth)
        node.scrollHeight = pxToRows(box.scrollHeight)

        val childCount = minOf(node.children.size, box.children.size)
        for (i in 0 until childCount) {
            applyComputedBox(
                node = node.children[i],
                box = box.children[i],
                scrollOffsetCols = scrollOffsetCols + node.scrollX,
                scrollOffsetRows = scrollOffsetRows + node.scrollY
            )
        }
    }

    private fun defaultPreferredCells(node: CursesWidgetHandle, availCols: Int, availRows: Int): Size {
        val normalizedTag = node.tag.lowercase().removePrefix("genericui:")
        return when (normalizedTag) {
            "window" -> Size(availCols, availRows)
            "button", "styled-button", "styled-btn" -> {
                val label = node.textContent.ifEmpty { node.titleText.ifEmpty { "Button" } }
                Size((label.length + 4).coerceAtMost(availCols), 1)
            }
            "span", "text", "label", "heading", "badge", "p" -> {
                val textLen = node.textContent.length.coerceAtLeast(1)
                Size(textLen.coerceAtMost(availCols), 1)
            }
            "input", "textfield", "styled-textfield", "select", "dropdown" -> {
                Size(max(16, node.textContent.length + 2).coerceAtMost(availCols), 1)
            }
            "textarea", "styled-textarea" -> {
                Size(24.coerceAtMost(availCols), 4)
            }
            "checkbox", "switch", "radio" -> {
                val label = node.textContent
                val w = if (label.isEmpty()) 3 else (label.length + 4).coerceAtMost(availCols)
                Size(w, 1)
            }
            "divider", "hr" -> Size(availCols, 1)
            "progress", "progressbar", "slider", "rangeslider" -> Size(16.coerceAtMost(availCols), 1)
            "spinner" -> Size(3, 1)
            "navbar", "menubar", "bottom-navigation-bar", "statusbar" -> Size(availCols, 1)
            else -> Size(availCols, 1)
        }
    }
}
