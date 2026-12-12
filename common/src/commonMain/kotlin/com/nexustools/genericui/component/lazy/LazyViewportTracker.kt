package com.nexustools.genericui.component.lazy

import kotlin.math.ceil
import kotlin.math.floor

/**
 * Computes the active [LazyViewportWindow] from scroll offset, viewport extent, item extent,
 * and overscan buffer count, and diffs previous vs current windows to emit exact `toLoad`
 * and `toUnload` item indices.
 */
class LazyViewportTracker(
    var overscanItems: Int = 3
) {
    var currentWindow: LazyViewportWindow = LazyViewportWindow.EMPTY
        private set

    /**
     * Updates the viewport state and invokes [onUnloadIndex] for every item that scrolled out of view
     * before invoking [onLoadIndex] for every item that newly entered the visible + overscan window.
     */
    fun updateViewport(
        scrollOffsetPx: Float,
        viewportExtentPx: Float,
        estimatedItemExtentPx: Float,
        totalItems: Int,
        columns: Int = 1,
        onUnloadIndex: (Int) -> Unit,
        onLoadIndex: (Int) -> Unit,
        measuredItemExtentsPx: Map<Int, Float> = emptyMap()
    ): LazyViewportWindow {
        if (totalItems <= 0 || viewportExtentPx <= 0f || estimatedItemExtentPx <= 0f) {
            val prev = currentWindow
            if (prev.activeCount > 0) {
                for (i in prev.firstActiveIndex..prev.lastActiveIndex) {
                    onUnloadIndex(i)
                }
            }
            currentWindow = LazyViewportWindow.EMPTY
            return currentWindow
        }

        val cols = columns.coerceAtLeast(1)
        val overscanRows = overscanItems.coerceAtLeast(0)
        val nextWindow = if (cols == 1 && measuredItemExtentsPx.isNotEmpty()) {
            val positions = FloatArray(totalItems + 1)
            var running = 0f
            for (i in 0 until totalItems) {
                positions[i] = running
                val ext = measuredItemExtentsPx[i]?.takeIf { it > 0.5f && it.isFinite() } ?: estimatedItemExtentPx
                running += ext
            }
            positions[totalItems] = running
            val totalExtentPx = running
            val maxScroll = (totalExtentPx - viewportExtentPx).coerceAtLeast(0f)
            val effectiveScroll = scrollOffsetPx.coerceIn(0f, maxScroll)

            var lo = 0
            var hi = totalItems - 1
            var firstVis = 0
            while (lo <= hi) {
                val mid = (lo + hi) ushr 1
                if (positions[mid] <= effectiveScroll) {
                    firstVis = mid
                    lo = mid + 1
                } else {
                    hi = mid - 1
                }
            }

            val viewportBottom = effectiveScroll + viewportExtentPx
            var lastVis = firstVis
            while (lastVis + 1 < totalItems && positions[lastVis + 1] < viewportBottom) {
                lastVis++
            }

            val firstAct = (firstVis - overscanRows).coerceAtLeast(0)
            val lastAct = (lastVis + overscanRows).coerceAtMost(totalItems - 1)
            val leadingPx = positions[firstAct]
            val trailingPx = (totalExtentPx - positions[lastAct + 1]).coerceAtLeast(0f)

            LazyViewportWindow(
                firstVisibleIndex = firstVis,
                lastVisibleIndex = lastVis,
                firstActiveIndex = firstAct,
                lastActiveIndex = lastAct,
                totalItemCount = totalItems,
                leadingSpacerPx = leadingPx,
                trailingSpacerPx = trailingPx,
                totalContentExtentPx = totalExtentPx
            )
        } else {
            val totalRows = ceil(totalItems.toFloat() / cols.toFloat()).toInt().coerceAtLeast(1)
            val visibleRows = ceil(viewportExtentPx / estimatedItemExtentPx).toInt().coerceAtLeast(1)
            val maxFirstRow = (totalRows - visibleRows).coerceAtLeast(0)
            val firstRow = floor(scrollOffsetPx.coerceAtLeast(0f) / estimatedItemExtentPx).toInt().coerceIn(0, maxFirstRow)
            val lastRow = (firstRow + visibleRows).coerceAtMost(totalRows - 1)

            val firstVis = (firstRow * cols).coerceIn(0, totalItems - 1)
            val lastVis = ((lastRow * cols) + (cols - 1)).coerceIn(firstVis, totalItems - 1)

            val overscanCount = overscanRows * cols
            val firstAct = (firstVis - overscanCount).coerceAtLeast(0)
            val lastAct = (lastVis + overscanCount).coerceAtMost(totalItems - 1)

            val firstActRow = firstAct / cols
            val lastActRow = lastAct / cols
            val leadingRows = firstActRow.coerceAtLeast(0)
            val trailingRows = (totalRows - 1 - lastActRow).coerceAtLeast(0)
            val leadingPx = leadingRows * estimatedItemExtentPx
            val trailingPx = trailingRows * estimatedItemExtentPx
            val totalExtentPx = totalRows * estimatedItemExtentPx

            LazyViewportWindow(
                firstVisibleIndex = firstVis,
                lastVisibleIndex = lastVis,
                firstActiveIndex = firstAct,
                lastActiveIndex = lastAct,
                totalItemCount = totalItems,
                leadingSpacerPx = leadingPx,
                trailingSpacerPx = trailingPx,
                totalContentExtentPx = totalExtentPx
            )
        }

        val prev = currentWindow
        currentWindow = nextWindow

        if (prev.activeCount > 0) {
            for (idx in prev.firstActiveIndex..prev.lastActiveIndex) {
                if (!nextWindow.containsActive(idx)) {
                    onUnloadIndex(idx)
                }
            }
        }

        for (idx in nextWindow.firstActiveIndex..nextWindow.lastActiveIndex) {
            if (!prev.containsActive(idx)) {
                onLoadIndex(idx)
            }
        }

        return nextWindow
    }

    fun unloadAll(onUnloadIndex: (Int) -> Unit) {
        val prev = currentWindow
        if (prev.activeCount > 0) {
            for (idx in prev.firstActiveIndex..prev.lastActiveIndex) {
                onUnloadIndex(idx)
            }
        }
        currentWindow = LazyViewportWindow.EMPTY
    }
}
