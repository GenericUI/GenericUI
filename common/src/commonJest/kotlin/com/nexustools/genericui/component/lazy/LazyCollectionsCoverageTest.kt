package com.nexustools.genericui.component.lazy

import com.nexustools.genericui.component.layout.Container
import com.nexustools.genericui.component.typography.Label
import com.nexustools.genericui.core.AbstractComponent
import com.nexustools.genericui.core.GenericUI
import com.nexustools.genericui.core.NativeFactory
import com.nexustools.genericui.core.NativeImpl
import com.nexustools.genericui.enums.system.BackendTarget
import com.nexustools.genericui.enums.ui.Orientation
import com.nexustools.genericui.event.KeyEvent
import com.nexustools.genericui.event.PointerEvent
import com.nexustools.genericui.event.WheelEvent
import com.nexustools.genericui.geometry.Rect
import com.nexustools.genericui.nativeimpl.action.ButtonNativeImpl
import com.nexustools.genericui.nativeimpl.action.DropdownNativeImpl
import com.nexustools.genericui.nativeimpl.action.StyledButtonNativeImpl
import com.nexustools.genericui.nativeimpl.content.ImageNativeImpl
import com.nexustools.genericui.nativeimpl.content.TableNativeImpl
import com.nexustools.genericui.nativeimpl.dialog.DialogWindowNativeImpl
import com.nexustools.genericui.nativeimpl.dialog.FileBrowserDialogNativeImpl
import com.nexustools.genericui.nativeimpl.dialog.StandardDialogsNativeImpl
import com.nexustools.genericui.nativeimpl.dock.DockAreaNativeImpl
import com.nexustools.genericui.nativeimpl.dock.DockGroupNativeImpl
import com.nexustools.genericui.nativeimpl.dock.DockPanelNativeImpl
import com.nexustools.genericui.nativeimpl.dock.DockWindowNativeImpl
import com.nexustools.genericui.nativeimpl.dock.DockWorkspaceNativeImpl
import com.nexustools.genericui.nativeimpl.dock.ToolPaletteNativeImpl
import com.nexustools.genericui.nativeimpl.document.BookContainerNativeImpl
import com.nexustools.genericui.nativeimpl.feedback.ProgressBarNativeImpl
import com.nexustools.genericui.nativeimpl.feedback.SpinnerNativeImpl
import com.nexustools.genericui.nativeimpl.form.CheckboxNativeImpl
import com.nexustools.genericui.nativeimpl.form.RangeSliderNativeImpl
import com.nexustools.genericui.nativeimpl.form.SelectNativeImpl
import com.nexustools.genericui.nativeimpl.form.StyledTextInputNativeImpl
import com.nexustools.genericui.nativeimpl.form.TextInputNativeImpl
import com.nexustools.genericui.nativeimpl.layout.ContainerNativeImpl
import com.nexustools.genericui.nativeimpl.layout.DividerNativeImpl
import com.nexustools.genericui.nativeimpl.layout.ScrollViewNativeImpl
import com.nexustools.genericui.nativeimpl.layout.StyledContainerNativeImpl
import com.nexustools.genericui.nativeimpl.lazy.LazyGridNativeImpl
import com.nexustools.genericui.nativeimpl.lazy.LazyListNativeImpl
import com.nexustools.genericui.nativeimpl.lazy.TreeViewNativeImpl
import com.nexustools.genericui.nativeimpl.navigation.BottomNavigationBarNativeImpl
import com.nexustools.genericui.nativeimpl.navigation.NavbarNativeImpl
import com.nexustools.genericui.nativeimpl.overlay.PopoverNativeImpl
import com.nexustools.genericui.nativeimpl.shell.ApplicationNativeImpl
import com.nexustools.genericui.nativeimpl.shell.ContextMenuNativeImpl
import com.nexustools.genericui.nativeimpl.shell.MenuBarNativeImpl
import com.nexustools.genericui.nativeimpl.shell.MenuItemNativeImpl
import com.nexustools.genericui.nativeimpl.shell.MenuNativeImpl
import com.nexustools.genericui.nativeimpl.shell.WindowNativeImpl
import com.nexustools.genericui.nativeimpl.system.NetworkMonitorNativeImpl
import com.nexustools.genericui.nativeimpl.system.PermissionManagerNativeImpl
import com.nexustools.genericui.nativeimpl.system.SystemTrayNativeImpl
import com.nexustools.genericui.nativeimpl.tabs.TabContainerNativeImpl
import com.nexustools.genericui.nativeimpl.tabs.TabNativeImpl
import com.nexustools.genericui.nativeimpl.typography.MarkdownViewNativeImpl
import com.nexustools.genericui.nativeimpl.typography.TextNativeImpl
import com.nexustools.genericui.style.css.ComputedStyle
import com.nexustools.knode.jest.dsl.JestSuite
import com.nexustools.knode.jest.dsl.JestSuiteNode
import com.nexustools.knode.jest.dsl.jestSuite

private open class LazyCovStubNativeImpl(
    override val componentClassPrefix: String
) : NativeImpl<Any> {
    override val nativeWidget: Any = Any()
    override var isDisposed: Boolean = false
    private var className: String = ""
    private var visible: Boolean = true
    private var enabled: Boolean = true
    private var tooltip: String? = null

    override fun dispose() { isDisposed = true }
    override fun setClass(className: String) { this.className = className }
    override fun getClass(): String = className
    override fun addClass(className: String) {
        val parts = this.className.split(" ").filter { it.isNotBlank() }.toMutableSet()
        parts.add(className)
        this.className = parts.joinToString(" ")
    }
    override fun removeClass(className: String) {
        val parts = this.className.split(" ").filter { it.isNotBlank() && it != className }
        this.className = parts.joinToString(" ")
    }
    override fun hasClass(className: String): Boolean = this.className.split(" ").any { it == className }
    override fun setVisible(visible: Boolean) { this.visible = visible }
    override fun isVisible(): Boolean = visible
    override fun setEnabled(enabled: Boolean) { this.enabled = enabled }
    override fun isEnabled(): Boolean = enabled
    override fun setTooltipText(tooltip: String?) { this.tooltip = tooltip }
    override fun getTooltipText(): String? = tooltip
    override fun getBounds(): Rect = Rect.ZERO
    override fun applyComputedStyle(style: ComputedStyle) {}
    override fun setOnClick(listener: (() -> Unit)?) {}
    override fun setOnDoubleClick(listener: (() -> Unit)?) {}
    override fun setOnContextMenu(listener: ((PointerEvent) -> Unit)?) {}
    override fun setOnPointerDown(listener: ((PointerEvent) -> Unit)?) {}
    override fun setOnPointerMove(listener: ((PointerEvent) -> Unit)?) {}
    override fun setOnPointerUp(listener: ((PointerEvent) -> Unit)?) {}
    override fun setOnWheel(listener: ((WheelEvent) -> Unit)?) {}
    override fun setOnKeyDown(listener: ((KeyEvent) -> Unit)?) {}
    override fun setOnKeyUp(listener: ((KeyEvent) -> Unit)?) {}
}

private class LazyCovContainerPeer(prefix: String) : LazyCovStubNativeImpl(prefix), ContainerNativeImpl<Any> {
    override fun addChildNative(childImpl: NativeImpl<*>, index: Int) {}
    override fun removeChildNative(childImpl: NativeImpl<*>) {}
    override fun clearChildrenNative() {}
}

private class LazyCovTextPeer(prefix: String) : LazyCovStubNativeImpl(prefix), TextNativeImpl<Any> {
    private var t = ""
    private var maxL: Int? = null
    override fun setText(text: String) { t = text }
    override fun getText(): String = t
    override fun setMaxLines(maxLines: Int?) { maxL = maxLines }
    override fun getMaxLines(): Int? = maxL
}

private class LazyCovGridPeer : LazyCovStubNativeImpl("lazygrid"), LazyGridNativeImpl<Any> {
    var cols = 3
    var minColW = 0
    var count = 0
    var lastScrollIdx = -1
    var scrollListener: ((Float, Float) -> Unit)? = null
    override fun addChildNative(childImpl: NativeImpl<*>, index: Int) {}
    override fun removeChildNative(childImpl: NativeImpl<*>) {}
    override fun clearChildrenNative() {}
    override fun setColumns(columns: Int) { cols = columns }
    override fun setMinColumnWidthPx(minWidthPx: Int) { minColW = minWidthPx }
    override fun setItemCount(count: Int, itemFactory: (index: Int) -> NativeImpl<*>) {
        this.count = count
        if (count > 0) {
            itemFactory(0)
        }
    }
    override fun scrollToIndex(index: Int) { lastScrollIdx = index }
    override fun setOnViewportScrollChanged(listener: ((scrollOffsetPx: Float, viewportExtentPx: Float) -> Unit)?) {
        scrollListener = listener
    }
}

private class LazyCovListPeer : LazyCovStubNativeImpl("lazylist"), LazyListNativeImpl<Any> {
    var count = 0
    var lastScrollIdx = -1
    var scrollScopes = 0
    var scrollListener: ((Float, Float) -> Unit)? = null
    override fun addChildNative(childImpl: NativeImpl<*>, index: Int) {}
    override fun removeChildNative(childImpl: NativeImpl<*>) {}
    override fun clearChildrenNative() {}
    override fun setOrientation(orientation: Orientation) {}
    override fun setItemCount(count: Int, itemFactory: (index: Int) -> NativeImpl<*>) { this.count = count }
    override fun notifyItemRangeChanged(startIndex: Int, count: Int) {}
    override fun scrollToIndex(index: Int) { lastScrollIdx = index }
    override fun beginViewportScrollScope() { scrollScopes++ }
    override fun endViewportScrollScope() { scrollScopes-- }
    override fun setOnViewportScrollChanged(listener: ((scrollOffsetPx: Float, viewportExtentPx: Float) -> Unit)?) {
        scrollListener = listener
    }
}

private class LazyCovTreePeer : LazyCovStubNativeImpl("treeview"), TreeViewNativeImpl<Any> {
    var roots: List<TreeNode<*>> = emptyList()
    var selectedId: String? = null
    var selectListener: ((TreeNode<*>) -> Unit)? = null
    var doubleClickListener: ((TreeNode<*>) -> Unit)? = null
    var contextMenuListener: ((TreeNode<*>, Float, Float) -> Unit)? = null
    var scrollListener: ((Float, Float) -> Unit)? = null
    override fun setRootNodes(roots: List<TreeNode<*>>) { this.roots = roots }
    override fun setSelectedNodeId(nodeId: String?) { selectedId = nodeId }
    override fun setOnNodeSelected(listener: ((TreeNode<*>) -> Unit)?) { selectListener = listener }
    override fun setOnNodeDoubleClicked(listener: ((TreeNode<*>) -> Unit)?) { doubleClickListener = listener }
    override fun setOnNodeContextMenu(listener: ((TreeNode<*>, Float, Float) -> Unit)?) { contextMenuListener = listener }
    override fun setOnViewportScrollChanged(listener: ((scrollOffsetPx: Float, viewportHeightPx: Float) -> Unit)?) {
        scrollListener = listener
    }
}

private class LazyCovFactory : NativeFactory {
    override val backendTarget: BackendTarget = BackendTarget.Swing
    val grids = mutableListOf<LazyCovGridPeer>()
    val lists = mutableListOf<LazyCovListPeer>()
    val trees = mutableListOf<LazyCovTreePeer>()
    private fun unsupported(): Nothing = throw UnsupportedOperationException("Unused in LazyCollectionsCoverageTest")
    override fun createApplication(): ApplicationNativeImpl<*> = unsupported()
    override fun createWindow(): WindowNativeImpl<*> = unsupported()
    override fun createMenuBar(): MenuBarNativeImpl<*> = unsupported()
    override fun createMenu(): MenuNativeImpl<*> = unsupported()
    override fun createMenuItem(checkable: Boolean, radio: Boolean): MenuItemNativeImpl<*> = unsupported()
    override fun createContextMenu(): ContextMenuNativeImpl<*> = unsupported()
    override fun createDockWorkspace(): DockWorkspaceNativeImpl<*> = unsupported()
    override fun createDockArea(): DockAreaNativeImpl<*> = unsupported()
    override fun createDockGroup(): DockGroupNativeImpl<*> = unsupported()
    override fun createDockPanel(): DockPanelNativeImpl<*> = unsupported()
    override fun createDockWindow(): DockWindowNativeImpl<*> = unsupported()
    override fun createToolPalette(): ToolPaletteNativeImpl<*> = unsupported()
    override fun createContainer(classPrefix: String): ContainerNativeImpl<*> = LazyCovContainerPeer(classPrefix)
    override fun createStyledContainer(classPrefix: String, tagName: String): StyledContainerNativeImpl<*> = unsupported()
    override fun createBookContainer(): BookContainerNativeImpl<*> = unsupported()
    override fun createScrollView(): ScrollViewNativeImpl<*> = unsupported()
    override fun createDivider(): DividerNativeImpl<*> = unsupported()
    override fun createText(tagName: String, classPrefix: String): TextNativeImpl<*> = LazyCovTextPeer(classPrefix)
    override fun createMarkdownView(): MarkdownViewNativeImpl<*> = unsupported()
    override fun createImage(): ImageNativeImpl<*> = unsupported()
    override fun createTable(): TableNativeImpl<*> = unsupported()
    override fun createButton(classPrefix: String): ButtonNativeImpl<*> = unsupported()
    override fun createStyledButton(classPrefix: String): StyledButtonNativeImpl<*> = unsupported()
    override fun createDropdown(): DropdownNativeImpl<*> = unsupported()
    override fun createTextInput(multiline: Boolean): TextInputNativeImpl<*> = unsupported()
    override fun createStyledTextInput(multiline: Boolean, classPrefix: String): StyledTextInputNativeImpl<*> = unsupported()
    override fun createSelect(editable: Boolean): SelectNativeImpl<*> = unsupported()
    override fun createCheckbox(switchStyle: Boolean, radioStyle: Boolean): CheckboxNativeImpl<*> = unsupported()
    override fun createRangeSlider(): RangeSliderNativeImpl<*> = unsupported()
    override fun createTab(closable: Boolean): TabNativeImpl<*> = unsupported()
    override fun createTabContainer(): TabContainerNativeImpl<*> = unsupported()
    override fun createNavbar(): NavbarNativeImpl<*> = unsupported()
    override fun createBottomNavigationBar(): BottomNavigationBarNativeImpl<*> = unsupported()
    override fun createProgressBar(): ProgressBarNativeImpl<*> = unsupported()
    override fun createSpinner(): SpinnerNativeImpl<*> = unsupported()
    override fun createPopover(): PopoverNativeImpl<*> = unsupported()
    override fun createDialogWindow(): DialogWindowNativeImpl<*> = unsupported()
    override fun createFileBrowserDialog(): FileBrowserDialogNativeImpl = unsupported()
    override fun createStandardDialogs(): StandardDialogsNativeImpl = unsupported()
    override fun createLazyList(): LazyListNativeImpl<*> = LazyCovListPeer().also { lists.add(it) }
    override fun createLazyGrid(): LazyGridNativeImpl<*> = LazyCovGridPeer().also { grids.add(it) }
    override fun createTreeView(): TreeViewNativeImpl<*> = LazyCovTreePeer().also { trees.add(it) }
    override fun createPermissionManager(): PermissionManagerNativeImpl = unsupported()
    override fun createSystemTray(): SystemTrayNativeImpl = unsupported()
    override fun createNetworkMonitor(): NetworkMonitorNativeImpl = unsupported()
}

private class LazyCovMountHost(private val factory: NativeFactory) : Container() {
    override fun resolveActiveFactory(): NativeFactory? = factory
}

private class TestGridAdapter(var count: Int) : LazyAdapter<ViewHolder>() {
    var created = 0
    var bound = 0
    var unbound = 0
    override fun getItemCount(): Int = count
    override fun onCreateViewHolder(viewType: Int): ViewHolder {
        created++
        return ViewHolder(Label(""), viewType)
    }
    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        bound++
        (holder.itemView as Label).text = "Cell $position"
    }
    override fun onUnbindViewHolder(holder: ViewHolder, position: Int) {
        unbound++
    }
}

@JestSuite
val lazyCollectionsCoverageSuite: JestSuiteNode = jestSuite("LazyCollectionsCoverageTest") {
    afterEach {
        GenericUI.resetForTests()
    }

    it("coversLazyGridAdapterPoolColumnsMinWidthScrollAndNativeSync") {
        val factory = LazyCovFactory()
        val host = LazyCovMountHost(factory)
        val grid = LazyGrid(columns = 3, estimatedRowHeightPx = 100f, overscanRows = 1)
        expect(grid.resolveEffectiveColumns(500)).toEqual(3)
        grid.minColumnWidthPx = 200
        expect(grid.resolveEffectiveColumns(500)).toEqual(2)
        grid.columns = 4
        expect(grid.columns).toEqual(4)

        val adapter = TestGridAdapter(40)
        grid.adapter = adapter
        expect(grid.loadedItemCount > 0).toBe(true)

        // Mount into host with fake native peer
        host.addChild(grid)
        host.ensureNativeImpl()
        val peer = factory.grids.single()
        expect(peer.cols).toEqual(4)
        expect(peer.minColW).toEqual(200)
        expect(peer.count).toEqual(40)

        // Pending scroll + 0-scroll reconciliation + normal viewport scroll
        grid.scrollToIndex(24)
        expect(peer.lastScrollIdx).toEqual(24)
        grid.ensureNativeImpl()
        peer.scrollListener?.invoke(0f, 300f)
        peer.scrollListener?.invoke(600f, 300f)
        expect(adapter.unbound > 0).toBe(true)
        expect(grid.loadedItemIndices.isNotEmpty()).toBe(true)

        // Notify dataset changed & switch to setItems
        adapter.count = 12
        adapter.notifyDataSetChanged()
        val unloaded = mutableListOf<Int>()
        grid.adapter = null
        grid.setItems(
            count = 20,
            onLoadItem = { idx -> Label("Item $idx") },
            onUnloadItem = { idx, _ -> unloaded.add(idx) },
            initialScrollIndex = 10
        )
        expect(grid.activeViewportWindow.totalItemCount).toEqual(20)
        grid.dispose()
        expect(grid.loadedItemCount).toEqual(0)
        expect(unloaded.isNotEmpty()).toBe(true)
    }

    it("coversLazyListKeyedUpdatesMeasuredExtentsAndNativeScroll") {
        val factory = LazyCovFactory()
        val host = LazyCovMountHost(factory)
        val list = LazyList(estimatedItemExtentPx = 50f, overscanItems = 1)

        var updates = 0
        list.updateItems(
            keys = listOf("k1", "k2", "k3", "k4", "k5"),
            onLoadItem = { idx: Int -> Label("Row $idx") },
            onUpdateItem = { _: Int, _: AbstractComponent -> updates++ }
        )
        list.recordMeasuredItemExtent(0, 80f)
        list.recordMeasuredItemExtent(1, 70f)

        // Reorder and update keys in place
        list.updateItems(
            keys = listOf("k3", "k1", "k2", "k6"),
            onLoadItem = { idx: Int -> Label("New $idx") },
            onUpdateItem = { _: Int, _: AbstractComponent -> updates++ }
        )
        expect(updates >= 3).toBe(true)

        host.addChild(list)
        host.ensureNativeImpl()
        val peer = factory.lists.single()
        list.scrollToIndex(2)
        expect(peer.lastScrollIdx).toEqual(2)
        // Clamped scroll == 0 reconciles pendingScrollIndex
        list.onViewportChanged(0f, 200f)
        // Positive scroll exercises begin/endViewportScrollScope
        peer.scrollListener?.invoke(40f, 200f)
        expect(peer.scrollScopes).toEqual(0)
        list.dispose()
    }

    it("coversTreeViewLazyNodesExpansionSelectionAndNativeCallbacks") {
        val factory = LazyCovFactory()
        val host = LazyCovMountHost(factory)
        val tree = TreeView<String>(estimatedRowHeightPx = 30f, overscanRows = 2)

        val child1 = TreeNode(id = "c1", label = "Child 1", data = "payload-1")
        val lazyRoot = TreeNode(
            id = "r1",
            label = "Root",
            data = "root-data",
            isExpanded = false,
            lazyChildrenLoader = { listOf(child1) }
        )
        val leafRoot = TreeNode(id = "r2", label = "Leaf", data = "leaf-data")
        tree.setRootNodes(listOf(lazyRoot, leafRoot))
        expect(tree.rootNodes.size).toEqual(2)
        expect(tree.loadedRowIndices).toEqual(setOf(0, 1))

        tree.toggleExpanded(lazyRoot)
        expect(lazyRoot.isExpanded).toBe(true)
        expect(tree.loadedRowIndices).toEqual(setOf(0, 1, 2))

        host.addChild(tree)
        host.ensureNativeImpl()
        val peer = factory.trees.single()
        val selected = mutableListOf<String>()
        val dblClicked = mutableListOf<String>()
        val ctxEvents = mutableListOf<Triple<String, Float, Float>>()
        tree.onNodeSelected = { selected.add(it.id) }
        tree.onNodeDoubleClicked = { dblClicked.add(it.id) }
        tree.onNodeContextMenu = { n, x, y -> ctxEvents.add(Triple(n.id, x, y)) }

        tree.selectedNodeId = "r1"
        expect(peer.selectedId).toEqual("r1")

        peer.selectListener?.invoke(child1)
        expect(tree.selectedNodeId).toEqual("c1")
        expect(selected).toEqual(listOf("c1"))
        peer.doubleClickListener?.invoke(child1)
        expect(dblClicked).toEqual(listOf("c1"))
        peer.contextMenuListener?.invoke(leafRoot, 12f, 24f)
        expect(ctxEvents).toEqual(listOf(Triple("r2", 12f, 24f)))
        peer.scrollListener?.invoke(10f, 300f)
        expect(tree.scrollOffsetPx).toEqual(10f)
        expect(tree.viewportHeightPx).toEqual(300f)
    }
}
