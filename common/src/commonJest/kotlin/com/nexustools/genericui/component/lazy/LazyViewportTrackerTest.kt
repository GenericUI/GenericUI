package com.nexustools.genericui.component.lazy

import com.nexustools.knode.jest.dsl.JestSuite
import com.nexustools.knode.jest.dsl.JestSuiteNode
import com.nexustools.knode.jest.dsl.jestSuite

@JestSuite
val lazyViewportTrackerSuite: JestSuiteNode = jestSuite("LazyViewportTrackerTest") {

    it("computesWindowsSpacersOverscanAndUnloadBeforeLoadOrdering") {
        val tracker = LazyViewportTracker(overscanItems = 2)
        expect(tracker.currentWindow).toEqual(LazyViewportWindow.EMPTY)

        val events = mutableListOf<String>()
        val w1 = tracker.updateViewport(
            scrollOffsetPx = 0f,
            viewportExtentPx = 200f,
            estimatedItemExtentPx = 50f,
            totalItems = 20,
            columns = 1,
            onUnloadIndex = { events.add("unload:$it") },
            onLoadIndex = { events.add("load:$it") }
        )

        // visibleRows = ceil(200/50) = 4 -> firstVis=0, lastVis=4; overscan=2 -> active 0..6
        expect(w1.firstVisibleIndex).toEqual(0)
        expect(w1.lastVisibleIndex).toEqual(4)
        expect(w1.firstActiveIndex).toEqual(0)
        expect(w1.lastActiveIndex).toEqual(6)
        expect(w1.leadingSpacerPx).toEqual(0f)
        expect(w1.totalContentExtentPx).toEqual(1000f)
        expect(events).toEqual((0..6).map { "load:$it" })

        // Scroll forward by 500px (row 10..14 visible, overscan -> active 8..16)
        events.clear()
        val w2 = tracker.updateViewport(
            scrollOffsetPx = 500f,
            viewportExtentPx = 200f,
            estimatedItemExtentPx = 50f,
            totalItems = 20,
            columns = 1,
            onUnloadIndex = { events.add("unload:$it") },
            onLoadIndex = { events.add("load:$it") }
        )
        expect(w2.firstVisibleIndex).toEqual(10)
        expect(w2.lastVisibleIndex).toEqual(14)
        expect(w2.firstActiveIndex).toEqual(8)
        expect(w2.lastActiveIndex).toEqual(16)
        expect(w2.leadingSpacerPx).toEqual(8f * 50f)
        expect(w2.trailingSpacerPx).toEqual(3f * 50f)
        // Must unload 0..6 BEFORE loading 8..16
        expect(events.subList(0, 7)).toEqual((0..6).map { "unload:$it" })
        expect(events.subList(7, events.size)).toEqual((8..16).map { "load:$it" })

        // Scroll past bottom clamps to maxFirstRow
        events.clear()
        val wBottom = tracker.updateViewport(
            scrollOffsetPx = 99999f,
            viewportExtentPx = 200f,
            estimatedItemExtentPx = 50f,
            totalItems = 20,
            columns = 1,
            onUnloadIndex = { events.add("unload:$it") },
            onLoadIndex = { events.add("load:$it") }
        )
        expect(wBottom.firstVisibleIndex).toEqual(16)
        expect(wBottom.lastVisibleIndex).toEqual(19)
        expect(wBottom.lastActiveIndex).toEqual(19)
        expect(wBottom.trailingSpacerPx).toEqual(0f)

        // unloadAll resets window and unloads active range
        events.clear()
        tracker.unloadAll { events.add("unload:$it") }
        expect(tracker.currentWindow).toEqual(LazyViewportWindow.EMPTY)
        expect(events).toEqual((wBottom.firstActiveIndex..wBottom.lastActiveIndex).map { "unload:$it" })
    }

    it("handlesMultiColumnGridsNegativeOverscanAndInvalidZeroInputs") {
        val tracker = LazyViewportTracker(overscanItems = -5)
        val loaded = mutableListOf<Int>()
        val unloaded = mutableListOf<Int>()

        // 10 items, 3 columns -> 4 rows (row 0: 0..2, row 1: 3..5, row 2: 6..8, row 3: 9)
        val wGrid = tracker.updateViewport(
            scrollOffsetPx = 100f,
            viewportExtentPx = 100f,
            estimatedItemExtentPx = 50f,
            totalItems = 10,
            columns = 3,
            onUnloadIndex = { unloaded.add(it) },
            onLoadIndex = { loaded.add(it) }
        )
        expect(wGrid.firstVisibleIndex).toEqual(6)
        expect(wGrid.lastVisibleIndex).toEqual(9)
        expect(wGrid.firstActiveIndex).toEqual(6) // negative overscan coerced to 0
        expect(wGrid.lastActiveIndex).toEqual(9)
        expect(wGrid.totalContentExtentPx).toEqual(200f)
        expect(loaded).toEqual(listOf(6, 7, 8, 9))

        // Invalid zero totalItems unloads active indices and returns EMPTY
        val wEmpty = tracker.updateViewport(
            scrollOffsetPx = 0f,
            viewportExtentPx = 100f,
            estimatedItemExtentPx = 50f,
            totalItems = 0,
            columns = 3,
            onUnloadIndex = { unloaded.add(it) },
            onLoadIndex = { loaded.add(it) }
        )
        expect(wEmpty).toEqual(LazyViewportWindow.EMPTY)
        expect(unloaded).toEqual(listOf(6, 7, 8, 9))

        // Zero viewportExtentPx or zero itemExtentPx returns EMPTY safely
        expect(
            tracker.updateViewport(0f, 0f, 50f, 10, 1, {}, {})
        ).toEqual(LazyViewportWindow.EMPTY)
        expect(
            tracker.updateViewport(0f, 100f, 0f, 10, 1, {}, {})
        ).toEqual(LazyViewportWindow.EMPTY)
    }

    it("LazyList updateItems reconciles keyed items in place without recreating unchanged rows") {
        val list = LazyList(estimatedItemExtentPx = 48f)
        val createdKeys = mutableListOf<String>()
        val updatedKeys = mutableListOf<String>()

        fun makeRow(label: String): com.nexustools.genericui.component.typography.Text {
            createdKeys.add(label)
            return com.nexustools.genericui.component.typography.Text(label)
        }

        var keys = listOf("a", "b", "c")
        list.updateItems(
            keys = keys,
            onLoadItem = { idx -> makeRow(keys[idx]) },
            onUpdateItem = { idx, existing ->
                updatedKeys.add(keys[idx])
                (existing as com.nexustools.genericui.component.typography.Text).text = keys[idx]
            }
        )
        expect(list.totalItemCount).toEqual(3)
        expect(list.children.size).toEqual(3)
        val rowA = list.children[0]
        val rowB = list.children[1]
        val rowC = list.children[2]
        expect(createdKeys).toEqual(listOf("a", "b", "c"))

        // Add "d" and remove "b": rowA and rowC must remain the exact same component instances
        createdKeys.clear()
        updatedKeys.clear()
        keys = listOf("a", "c", "d")
        list.updateItems(
            keys = keys,
            onLoadItem = { idx -> makeRow(keys[idx]) },
            onUpdateItem = { idx, existing ->
                updatedKeys.add(keys[idx])
                (existing as com.nexustools.genericui.component.typography.Text).text = "${keys[idx]}-updated"
            }
        )
        expect(list.totalItemCount).toEqual(3)
        expect(list.children.size).toEqual(3)
        expect(list.children[0] === rowA).toBe(true)
        expect(list.children[1] === rowC).toBe(true)
        expect(list.children[2] !== rowB).toBe(true)
        expect(createdKeys).toEqual(listOf("d"))
        expect(updatedKeys).toEqual(listOf("a", "c"))
        expect((rowA as com.nexustools.genericui.component.typography.Text).text).toEqual("a-updated")
        expect((rowC as com.nexustools.genericui.component.typography.Text).text).toEqual("c-updated")
    }

    it("computesExactVariableExtentWindowsWithoutSpacerJump") {
        val tracker = LazyViewportTracker(overscanItems = 1)
        val measured = mapOf(
            0 to 44f,
            1 to 52f,
            2 to 76f,
            3 to 52f,
            4 to 68f,
            5 to 50f,
            6 to 72f,
            7 to 52f
        )
        // Total extent = 44 + 52 + 76 + 52 + 68 + 50 + 72 + 52 = 466f
        val w1 = tracker.updateViewport(
            scrollOffsetPx = 50f,
            viewportExtentPx = 120f,
            estimatedItemExtentPx = 62f,
            totalItems = 8,
            columns = 1,
            onUnloadIndex = {},
            onLoadIndex = {},
            measuredItemExtentsPx = measured
        )
        // At 50f: item 0=[0..44), item 1=[44..96) -> firstVis=1; bottom=170 -> item 2=[96..172) -> lastVis=2; overscan=1 -> active 0..3
        expect(w1.firstVisibleIndex).toEqual(1)
        expect(w1.lastVisibleIndex).toEqual(2)
        expect(w1.firstActiveIndex).toEqual(0)
        expect(w1.lastActiveIndex).toEqual(3)
        expect(w1.leadingSpacerPx).toEqual(0f)
        expect(w1.totalContentExtentPx).toEqual(466f)

        // Scroll past item 1 to 100f -> firstVis=2 -> overscan=1 -> firstAct=1; leadingSpacerPx must equal measured[0] = 44f
        val w2 = tracker.updateViewport(
            scrollOffsetPx = 100f,
            viewportExtentPx = 120f,
            estimatedItemExtentPx = 62f,
            totalItems = 8,
            columns = 1,
            onUnloadIndex = {},
            onLoadIndex = {},
            measuredItemExtentsPx = measured
        )
        expect(w2.firstVisibleIndex).toEqual(2)
        expect(w2.firstActiveIndex).toEqual(1)
        expect(w2.leadingSpacerPx).toEqual(44f)
        expect(w2.totalContentExtentPx).toEqual(466f)

        // Scroll past item 2 to 180f -> firstVis=3 -> firstAct=2; leadingSpacerPx jump == measured[1] = 52f (total 44+52 = 96f)
        val w3 = tracker.updateViewport(
            scrollOffsetPx = 180f,
            viewportExtentPx = 120f,
            estimatedItemExtentPx = 62f,
            totalItems = 8,
            columns = 1,
            onUnloadIndex = {},
            onLoadIndex = {},
            measuredItemExtentsPx = measured
        )
        expect(w3.firstVisibleIndex).toEqual(3)
        expect(w3.firstActiveIndex).toEqual(2)
        expect(w3.leadingSpacerPx).toEqual(96f)
        expect(w3.leadingSpacerPx - w2.leadingSpacerPx).toEqual(52f)
    }
}
