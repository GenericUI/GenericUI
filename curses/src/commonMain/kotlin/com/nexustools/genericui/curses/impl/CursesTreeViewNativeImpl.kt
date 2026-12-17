package com.nexustools.genericui.curses.impl

import com.nexustools.genericui.component.lazy.TreeNode
import com.nexustools.genericui.component.lazy.TreeView
import com.nexustools.genericui.curses.core.CursesBaseNativeImpl
import com.nexustools.genericui.curses.core.CursesWidgetHandle
import com.nexustools.genericui.curses.terminal.CursesInputEvent
import com.nexustools.genericui.curses.terminal.CursesScreenBuffer
import com.nexustools.genericui.nativeimpl.lazy.TreeViewNativeImpl

/**
 * Pure-text virtualized [TreeViewNativeImpl] rendering flattened hierarchical tree rows with
 * `▾`/`▸`/`•` indicators, indentation, scrollbar (`▲█░▼`), and keyboard/mouse expand & selection.
 */
internal class CursesTreeViewNativeImpl(
    val component: TreeView<*> = TreeView<Any?>(),
    onTriggerRelayout: () -> Unit = {}
) : CursesBaseNativeImpl<CursesWidgetHandle>(
    nativeWidget = CursesWidgetHandle("genericui:treeview", "tree-view"),
    componentClassPrefix = "tree-view",
    onTriggerRelayout = onTriggerRelayout
), TreeViewNativeImpl<CursesWidgetHandle> {

    private var rootNodesState: List<TreeNode<*>> = emptyList()
    private val flattened = mutableListOf<Pair<Int, TreeNode<*>>>()
    private var selectedNodeIdState: String? = null
    private var scrollRowOffset: Int = 0
    private var onNodeSelectedListener: ((TreeNode<*>) -> Unit)? = null
    private var onNodeDoubleClickedListener: ((TreeNode<*>) -> Unit)? = null
    private var onNodeContextMenuListener: ((TreeNode<*>, Float, Float) -> Unit)? = null
    private var onViewportScrollChangedListener: ((Float, Float) -> Unit)? = null

    init {
        nativeWidget.isFocusable = true
        nativeWidget.onPaint = { buffer, x, y, w, h, focused ->
            paintTreeView(buffer, x, y, w, h, focused)
        }
        nativeWidget.onKeyEvent = { ev ->
            if (flattened.isEmpty()) {
                false
            } else {
                val curIdx = flattened.indexOfFirst { it.second.id == selectedNodeIdState }.coerceAtLeast(0)
                val curNode = flattened[curIdx].second
                when (ev.key) {
                    "ArrowDown", "Down" -> {
                        val next = (curIdx + 1).coerceAtMost(flattened.lastIndex)
                        selectNodeAt(next)
                        true
                    }
                    "ArrowUp", "Up" -> {
                        val prev = (curIdx - 1).coerceAtLeast(0)
                        selectNodeAt(prev)
                        true
                    }
                    "ArrowRight", "Right" -> {
                        if (!curNode.isExpanded && (curNode.children.isNotEmpty() || curNode.lazyChildrenLoader != null)) {
                            curNode.isExpanded = true
                            curNode.ensureChildrenLoaded()
                            rebuildFlattened()
                            nativeWidget.invalidate()
                        }
                        true
                    }
                    "ArrowLeft", "Left" -> {
                        if (curNode.isExpanded) {
                            curNode.isExpanded = false
                            rebuildFlattened()
                            nativeWidget.invalidate()
                        }
                        true
                    }
                    "Enter", " " -> {
                        if (curNode.children.isNotEmpty() || curNode.lazyChildrenLoader != null) {
                            curNode.isExpanded = !curNode.isExpanded
                            if (curNode.isExpanded) curNode.ensureChildrenLoaded()
                            rebuildFlattened()
                        }
                        onNodeDoubleClickedListener?.invoke(curNode)
                        nativeWidget.invalidate()
                        true
                    }
                    else -> false
                }
            }
        }
        nativeWidget.onMouseEvent = { ev, _, localY ->
            when (ev.action) {
                CursesInputEvent.MouseAction.PRESS -> {
                    val idx = scrollRowOffset + localY
                    if (idx in flattened.indices) {
                        selectNodeAt(idx)
                        if (ev.button == 2) {
                            onNodeContextMenuListener?.invoke(flattened[idx].second, ev.x.toFloat(), ev.y.toFloat())
                        }
                        true
                    } else {
                        false
                    }
                }
                CursesInputEvent.MouseAction.WHEEL_UP -> {
                    scrollRowOffset = (scrollRowOffset - 1).coerceAtLeast(0)
                    nativeWidget.invalidate()
                    true
                }
                CursesInputEvent.MouseAction.WHEEL_DOWN -> {
                    val maxScroll = (flattened.size - nativeWidget.cellH.coerceAtLeast(1)).coerceAtLeast(0)
                    scrollRowOffset = (scrollRowOffset + 1).coerceAtMost(maxScroll)
                    nativeWidget.invalidate()
                    true
                }
                else -> false
            }
        }
    }

    private fun selectNodeAt(idx: Int) {
        val node = flattened.getOrNull(idx)?.second ?: return
        selectedNodeIdState = node.id
        val visRows = nativeWidget.cellH.coerceAtLeast(1)
        if (idx < scrollRowOffset) scrollRowOffset = idx
        if (idx >= scrollRowOffset + visRows) scrollRowOffset = (idx - visRows + 1).coerceAtLeast(0)
        onNodeSelectedListener?.invoke(node)
        nativeWidget.invalidate()
    }

    private fun rebuildFlattened() {
        flattened.clear()
        fun walk(nodes: List<TreeNode<*>>, depth: Int) {
            for (n in nodes) {
                flattened.add(depth to n)
                if (n.isExpanded) {
                    n.ensureChildrenLoaded()
                    walk(n.children, depth + 1)
                }
            }
        }
        walk(rootNodesState, 0)
    }

    private fun paintTreeView(buffer: CursesScreenBuffer, x: Int, y: Int, w: Int, h: Int, focused: Boolean) {
        if (w <= 0 || h <= 0) return
        val bg = resolveWidgetBackground(nativeWidget, CURSES_DEFAULT_BG)
        buffer.fillRect(x, y, w, h, " ", CURSES_DEFAULT_FG, bg)
        if (flattened.isEmpty()) return

        val hasVBar = flattened.size > h && w > 1
        val textW = if (hasVBar) w - 1 else w
        for (row in 0 until h) {
            val idx = scrollRowOffset + row
            val pair = flattened.getOrNull(idx) ?: break
            val (depth, node) = pair
            val isSelected = node.id == selectedNodeIdState
            val hasChildren = node.children.isNotEmpty() || node.lazyChildrenLoader != null
            val glyph = when {
                !hasChildren -> "\u2022" // •
                node.isExpanded -> "\u25BE" // ▾
                else -> "\u25B8" // ▸
            }
            val line = "  ".repeat(depth) + "$glyph ${node.label}"
            buffer.drawText(
                x = x,
                y = y + row,
                text = truncateTextToWidth(line, textW).padEnd(textW, ' '),
                maxWidth = textW,
                fg = if (isSelected) CURSES_FOCUS_FG else CURSES_DEFAULT_FG,
                bg = if (isSelected && focused) CURSES_SELECTED_BG else bg,
                bold = isSelected
            )
        }
        if (hasVBar) {
            drawVerticalScrollbar(
                buffer = buffer,
                x = x + w - 1,
                y = y,
                height = h,
                scrollOffset = scrollRowOffset,
                viewportExtent = h,
                totalExtent = flattened.size,
                fg = if (focused) CURSES_FOCUS_FG else CURSES_MUTED_FG,
                bg = bg
            )
        }
    }

    override fun setRootNodes(roots: List<TreeNode<*>>) {
        rootNodesState = roots.toList()
        rebuildFlattened()
        nativeWidget.invalidate()
    }

    override fun setSelectedNodeId(nodeId: String?) {
        selectedNodeIdState = nodeId
        nativeWidget.invalidate()
    }

    override fun setOnNodeSelected(listener: ((TreeNode<*>) -> Unit)?) {
        onNodeSelectedListener = listener
    }

    override fun setOnNodeDoubleClicked(listener: ((TreeNode<*>) -> Unit)?) {
        onNodeDoubleClickedListener = listener
    }

    override fun setOnNodeContextMenu(listener: ((TreeNode<*>, Float, Float) -> Unit)?) {
        onNodeContextMenuListener = listener
    }

    override fun setOnViewportScrollChanged(listener: ((scrollOffsetPx: Float, viewportHeightPx: Float) -> Unit)?) {
        onViewportScrollChangedListener = listener
    }
}
