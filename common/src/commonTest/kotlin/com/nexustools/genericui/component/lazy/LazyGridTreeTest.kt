package com.nexustools.genericui.component.lazy

import com.nexustools.genericui.component.action.Button
import com.nexustools.genericui.component.form.TextField
import com.nexustools.knode.jest.dsl.JestSuite
import com.nexustools.knode.jest.dsl.JestSuiteNode
import com.nexustools.knode.jest.dsl.jestSuite

@JestSuite
val lazyGridTreeSuite: JestSuiteNode = jestSuite("LazyGridTreeTest") {

    it("testLazyGridTreeHtmlTagAndColumns") {

        val tree = LazyGridTree<String>()
        expect(tree.htmlTag).toEqual("genericui:lazygridtree")
        expect(tree.treeColumns.size).toEqual(4)
        expect(tree.treeColumns[0].isTreeColumn).toBe(true)

    }


    it("testMultiColumnCollapsibleHierarchyWithTextAndComponentCells") {

        var lazyFactoryInvocations = 0
        val columns = listOf(
            LazyGridTreeColumn(id = "key", headerText = "Property", isTreeColumn = true),
            LazyGridTreeColumn(id = "val", headerText = "Value"),
            LazyGridTreeColumn(id = "action", headerText = "Action")
        )
        val tree = LazyGridTree<String>(treeColumns = columns)

        val rootBranch = LazyGridTreeNode<String>(
            id = "root.window",
            keyText = "window",
            isBranch = true,
            isExpanded = true
        ).apply {
            setTextCell(0, "window", badgeText = "Object")
            setTextCell(1, "{2 keys}")
            setComponentCell(2, Button("Reset"))
        }

        val childTitle = LazyGridTreeNode<String>(
            id = "root.window.title",
            keyText = "title",
            isBranch = false
        ).apply {
            setTextCell(0, "title")
            setComponentCell(1, TextField(value = "GenericUI Studio"))
            setComponentCellFactory(2, tooltipText = "Lazy Action") {
                lazyFactoryInvocations += 1
                Button(" Clear ")
            }
        }

        var lazyBranchLoadedCount = 0
        val lazySubBranch = LazyGridTreeNode<String>(
            id = "root.window.bounds",
            keyText = "bounds",
            isBranch = true,
            isExpanded = false,
            lazyChildrenLoader = {
                lazyBranchLoadedCount += 1
                listOf(
                    LazyGridTreeNode<String>(id = "root.window.bounds.width", keyText = "width").apply {
                        setTextCell(0, "width")
                        setTextCell(1, "1280")
                    },
                    LazyGridTreeNode<String>(id = "root.window.bounds.height", keyText = "height").apply {
                        setTextCell(0, "height")
                        setTextCell(1, "800")
                    }
                )
            }
        )

        rootBranch.addChild(childTitle)
        rootBranch.addChild(lazySubBranch)
        tree.setRootNodes(listOf(rootBranch))

        // Initially rootBranch is expanded and lazySubBranch is collapsed -> 3 visible rows (rootBranch, childTitle, lazySubBranch)
        expect(tree.visibleRowCount).toEqual(3)
        expect(lazyBranchLoadedCount).toEqual(0)

        // Verify cell types on childTitle
        expect(childTitle.cells[0].isComponentCell).toBe(false)
        expect(childTitle.cells[1].isComponentCell).toBe(true)
        expect(childTitle.cells[2].isComponentCell).toBe(true)

        // Verify visible viewport rows are materialized and component factory is invoked lazily
        tree.onViewportChanged(scrollOffsetPx = 0f, viewportHeightPx = 300f)
        expect(tree.loadedItemCount > 0).toBe(true)
        expect(lazyFactoryInvocations >= 1).toBe(true)

        // Expand lazySubBranch via toggleExpanded -> loads 2 lazy children -> 5 visible rows
        expect(tree.toggleExpanded("root.window.bounds")).toBe(true)
        expect(lazyBranchLoadedCount).toEqual(1)
        expect(tree.visibleRowCount).toEqual(5)

        // Collapse via setExpanded
        expect(tree.setExpanded("root.window.bounds", false)).toBe(true)
        expect(tree.visibleRowCount).toEqual(3)

        // Expand all -> 5 visible rows
        tree.expandAll()
        expect(tree.visibleRowCount).toEqual(5)

        // Collapse all including roots -> 1 visible row (rootBranch)
        tree.collapseAll(keepRootsExpanded = false)
        expect(tree.visibleRowCount).toEqual(1)

        // Filter query automatically traverses matching descendants even when collapsed
        tree.filterQuery = "1280"
        expect(tree.visibleRowCount).toEqual(3) // root.window -> root.window.bounds -> root.window.bounds.width
        expect(tree.flattenedRows.last().node.id).toEqual("root.window.bounds.width")

        // Clear filter query and expand all
        tree.filterQuery = ""
        tree.expandAll()
        expect(tree.visibleRowCount).toEqual(5)

        // Select node
        var selectedNode: LazyGridTreeNode<String>? = null
        tree.onNodeSelected = { selectedNode = it }
        expect(tree.selectNode("root.window.title")).toBe(true)
        expect(selectedNode).toBeNotNull(); if (selectedNode == null) throw AssertionError("Expected selectedNode to be non-null")
        expect(tree.selectedNodeId).toEqual("root.window.title")

    }


    it("testLazyListAndLazyGridDeferredScrollToIndexBeforeViewportReady") {

        val items = (1..20).map { "Episode $it" }
        val list = LazyList(estimatedItemExtentPx = 56f)
        // Populate items and request initial scroll to index 12 BEFORE the host renderer's first layout pass
        list.setItems(
            count = items.size,
            onLoadItem = { idx -> Button(items[idx]) },
            initialScrollIndex = 12
        )
        // Context index is (12 - 1) = 11 -> 11 * 56f = 616f
        expect(list.scrollOffsetPx).toEqual(616f)
        expect(list.pendingScrollIndex).toEqual(12)
        expect(12 in list.loadedItemIndices).toBe(true)

        // Simulate the backend renderer's initial un-scrolled layout pass (scrollOffsetPx = 0f)
        list.onViewportChanged(scrollOffsetPx = 0f, viewportExtentPx = 360f)
        // Deferred pendingScrollIndex must be consumed and preserve the target scroll offset (616f)
        expect(list.pendingScrollIndex).toEqual(null)
        expect(list.scrollOffsetPx).toEqual(616f)
        expect(12 in list.loadedItemIndices).toBe(true)

        // Subsequent user scroll to top (scrollOffsetPx = 0f) now updates scrollOffsetPx to 0f normally
        list.onViewportChanged(scrollOffsetPx = 0f, viewportExtentPx = 360f)
        expect(list.scrollOffsetPx).toEqual(0f)

        // Verify LazyGrid deferred scrollToIndex before initial viewport pass as well
        val gridItems = (1..30).map { "Card $it" }
        val grid = LazyGrid(columns = 3, estimatedRowHeightPx = 100f)
        grid.setItems(
            count = gridItems.size,
            onLoadItem = { idx -> Button(gridItems[idx]) },
            initialScrollIndex = 15
        ) // index 15 -> row 5 -> contextRow 4 -> 400f
        expect(grid.scrollOffsetPx).toEqual(400f)
        expect(grid.pendingScrollIndex).toEqual(15)
        expect(15 in grid.loadedItemIndices).toBe(true)

        grid.onViewportChanged(scrollOffsetPx = 0f, viewportHeightPx = 300f)
        expect(grid.pendingScrollIndex).toEqual(null)
        expect(grid.scrollOffsetPx).toEqual(400f)
        expect(15 in grid.loadedItemIndices).toBe(true)

    }
}
