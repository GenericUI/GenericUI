package com.nexustools.genericui.curses.core

import com.nexustools.genericui.event.InputFocusManager

/**
 * Manages keyboard and pointer focus traversal (`Tab`, `Shift+Tab`, directional arrow keys,
 * and click hit-testing) across a [CursesWidgetHandle] hierarchy.
 */
class CursesFocusManager {

    var focusedHandle: CursesWidgetHandle? = null
        private set

    internal fun isEditableTextInputHandle(handle: CursesWidgetHandle?): Boolean {
        if (handle == null || !handle.isEnabled) return false
        if (handle.isEditableTextInput) return true
        if (handle.onFocusChanged != null) return false
        val tag = handle.tag.lowercase()
        return tag.contains("input") || tag.contains("textarea") || tag.contains("textfield")
    }

    fun collectFocusable(root: CursesWidgetHandle): List<CursesWidgetHandle> {
        val raw = mutableListOf<CursesWidgetHandle>()
        fun walk(node: CursesWidgetHandle) {
            if (!node.isVisible || !node.isEnabled) return
            if (node.isFocusable && node.tabIndex >= 0) {
                raw.add(node)
            }
            for (child in node.children) {
                walk(child)
            }
        }
        walk(root)
        val positive = raw.filter { it.tabIndex > 0 }.sortedBy { it.tabIndex }
        val natural = raw.filter { it.tabIndex == 0 }
        return positive + natural
    }

    fun focus(handle: CursesWidgetHandle?): Boolean {
        val target = handle?.takeIf { it.isVisible && it.isEnabled && it.isFocusable }
        val prev = focusedHandle
        if (prev === target) {
            val trackFallbackToken = target != null && target.onFocusChanged == null && isEditableTextInputHandle(target)
            InputFocusManager.setEditableInputFocused(trackFallbackToken, this)
            return target != null
        }
        prev?.let {
            it.isFocused = false
            it.onFocusChanged?.invoke(false)
            it.invalidate()
        }
        focusedHandle = target
        target?.let {
            it.isFocused = true
            it.onFocusChanged?.invoke(true)
            it.invalidate()
        }
        val trackFallbackToken = target != null && target.onFocusChanged == null && isEditableTextInputHandle(target)
        InputFocusManager.setEditableInputFocused(trackFallbackToken, this)
        return target != null
    }

    fun clearFocus() {
        focusedHandle?.let {
            it.isFocused = false
            it.onFocusChanged?.invoke(false)
            it.invalidate()
        }
        focusedHandle = null
        InputFocusManager.setEditableInputFocused(false, this)
    }

    fun focusNext(root: CursesWidgetHandle): CursesWidgetHandle? {
        val list = collectFocusable(root)
        if (list.isEmpty()) {
            clearFocus()
            return null
        }
        val currentIdx = list.indexOfFirst { it === focusedHandle }
        val next = list[(currentIdx + 1) % list.size]
        focus(next)
        return next
    }

    fun focusPrevious(root: CursesWidgetHandle): CursesWidgetHandle? {
        val list = collectFocusable(root)
        if (list.isEmpty()) {
            clearFocus()
            return null
        }
        val currentIdx = list.indexOfFirst { it === focusedHandle }
        val prevIdx = if (currentIdx <= 0) list.lastIndex else currentIdx - 1
        val prev = list[prevIdx]
        focus(prev)
        return prev
    }

    fun focusDirectional(root: CursesWidgetHandle, dx: Int, dy: Int): CursesWidgetHandle? {
        val list = collectFocusable(root)
        if (list.isEmpty()) return null
        val cur = focusedHandle ?: return focusNext(root)
        val curCx = cur.cellX + cur.cellW / 2.0
        val curCy = cur.cellY + cur.cellH / 2.0

        var bestCandidate: CursesWidgetHandle? = null
        var bestScore = Double.MAX_VALUE
        for (candidate in list) {
            if (candidate === cur) continue
            val candCx = candidate.cellX + candidate.cellW / 2.0
            val candCy = candidate.cellY + candidate.cellH / 2.0
            val vx = candCx - curCx
            val vy = candCy - curCy
            val matchesDirection = when {
                dy < 0 -> vy < -0.5
                dy > 0 -> vy > 0.5
                dx < 0 -> vx < -0.5
                dx > 0 -> vx > 0.5
                else -> false
            }
            if (!matchesDirection) continue
            val distSq = vx * vx + vy * vy
            if (distSq < bestScore) {
                bestScore = distSq
                bestCandidate = candidate
            }
        }

        if (bestCandidate != null) {
            focus(bestCandidate)
        }
        return bestCandidate
    }

    fun handleMouseFocus(root: CursesWidgetHandle, cellX: Int, cellY: Int): CursesWidgetHandle? {
        var hit = root.hitTest(cellX, cellY)
        while (hit != null && (!hit.isFocusable || !hit.isEnabled || !hit.isVisible)) {
            hit = hit.parent
        }
        if (hit != null) {
            focus(hit)
        }
        return hit
    }
}
