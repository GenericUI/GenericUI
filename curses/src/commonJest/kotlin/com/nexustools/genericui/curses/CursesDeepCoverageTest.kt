package com.nexustools.genericui.curses

import com.nexustools.genericui.component.content.Table
import com.nexustools.genericui.enums.dock.DockPosition
import com.nexustools.genericui.component.dock.ToolPaletteItem
import com.nexustools.genericui.component.lazy.TreeNode
import com.nexustools.genericui.component.shell.Application
import com.nexustools.genericui.component.shell.CheckMenuItem
import com.nexustools.genericui.component.shell.RadioMenuItem
import com.nexustools.genericui.component.tabs.TabBarStyle
import com.nexustools.genericui.component.tabs.TabIconPlacement
import com.nexustools.genericui.component.tabs.TabPosition
import com.nexustools.genericui.core.GenericUI
import com.nexustools.genericui.core.GenericUiAppDescriptor
import com.nexustools.genericui.core.NativeFactory
import com.nexustools.genericui.curses.core.CursesBaseNativeImpl
import com.nexustools.genericui.curses.core.CursesLauncher
import com.nexustools.genericui.curses.core.CursesNativeFactory
import com.nexustools.genericui.curses.core.CursesSurfaceRenderHooks
import com.nexustools.genericui.curses.core.CursesWidgetHandle
import com.nexustools.genericui.curses.impl.CursesBookContainerNativeImpl
import com.nexustools.genericui.curses.impl.CursesButtonNativeImpl
import com.nexustools.genericui.curses.impl.CursesCheckboxNativeImpl
import com.nexustools.genericui.curses.impl.CursesContainerNativeImpl
import com.nexustools.genericui.curses.impl.CursesContextMenuNativeImpl
import com.nexustools.genericui.curses.impl.CursesDockAreaNativeImpl
import com.nexustools.genericui.curses.impl.CursesDockWorkspaceNativeImpl
import com.nexustools.genericui.curses.impl.CursesDropdownNativeImpl
import com.nexustools.genericui.curses.impl.CursesImageNativeImpl
import com.nexustools.genericui.curses.impl.CursesImplInstaller
import com.nexustools.genericui.curses.impl.CursesLazyGridNativeImpl
import com.nexustools.genericui.curses.impl.CursesLazyListNativeImpl
import com.nexustools.genericui.curses.impl.CursesMenuBarNativeImpl
import com.nexustools.genericui.curses.impl.CursesMenuItemNativeImpl
import com.nexustools.genericui.curses.impl.CursesMenuNativeImpl
import com.nexustools.genericui.curses.impl.CursesNavbarNativeImpl
import com.nexustools.genericui.curses.impl.CursesBottomNavigationBarNativeImpl
import com.nexustools.genericui.curses.impl.CursesProgressBarNativeImpl
import com.nexustools.genericui.curses.impl.CursesRangeSliderNativeImpl
import com.nexustools.genericui.curses.impl.CursesScrollViewNativeImpl
import com.nexustools.genericui.curses.impl.CursesSelectNativeImpl
import com.nexustools.genericui.curses.impl.CursesSpinnerNativeImpl
import com.nexustools.genericui.curses.impl.CursesStandardDialogsNativeImpl
import com.nexustools.genericui.curses.impl.CursesStyledTextInputNativeImpl
import com.nexustools.genericui.curses.impl.CursesTabContainerNativeImpl
import com.nexustools.genericui.curses.impl.CursesTabNativeImpl
import com.nexustools.genericui.curses.impl.CursesTableNativeImpl
import com.nexustools.genericui.curses.impl.CursesTextInputNativeImpl
import com.nexustools.genericui.curses.impl.CursesTextNativeImpl
import com.nexustools.genericui.curses.impl.CursesToolPaletteNativeImpl
import com.nexustools.genericui.curses.impl.CursesTreeViewNativeImpl
import com.nexustools.genericui.curses.impl.CursesWindowNativeImpl
import com.nexustools.genericui.curses.surface.CursesPixelSurfaceMode
import com.nexustools.genericui.curses.surface.CursesPixelSurfaceRenderer
import com.nexustools.genericui.curses.terminal.CursesHeadlessTerminalDriver
import com.nexustools.genericui.curses.terminal.CursesInputEvent
import com.nexustools.genericui.curses.terminal.CursesInputParser
import com.nexustools.genericui.curses.terminal.CursesScreenBuffer
import com.nexustools.genericui.enums.bootstrap.BootstrapType
import com.nexustools.genericui.enums.bootstrap.FontWeight
import com.nexustools.genericui.enums.css.CssFontStyle
import com.nexustools.genericui.enums.css.CssTextDecoration
import com.nexustools.genericui.enums.document.PrintPageOrientation
import com.nexustools.genericui.enums.document.PrintPageSize
import com.nexustools.genericui.enums.ui.ObjectFit
import com.nexustools.genericui.enums.ui.Orientation
import com.nexustools.genericui.enums.window.DisplayCutoutMode
import com.nexustools.genericui.enums.window.WindowState
import com.nexustools.genericui.event.KeyShortcut
import com.nexustools.genericui.exception.SystemTrayUnsupportedException
import com.nexustools.genericui.geometry.Point
import com.nexustools.genericui.geometry.Size
import com.nexustools.genericui.image.ImageBuffer
import com.nexustools.genericui.image.PixelFormat
import com.nexustools.genericui.style.color.RgbaColor
import com.nexustools.genericui.style.css.ComputedStyle
import com.nexustools.genericui.style.css.CssStyleSheet
import com.nexustools.genericui.style.css.PrecompiledStyleSheet
import com.nexustools.genericui.style.css.StyledVisualSpec
import com.nexustools.genericui.system.surface.SystemInteractiveSurfaceSpec
import com.nexustools.genericui.window.TitleBar
import com.nexustools.knode.jest.dsl.JestSuite
import com.nexustools.knode.jest.dsl.JestSuiteNode
import com.nexustools.knode.jest.dsl.jestSuite
import com.nexustools.knode.loop.KNodeEventLoop

@JestSuite
val cursesDeepCoverageSuite: JestSuiteNode = jestSuite("CursesDeepCoverageTest") {
    var savedFactory: NativeFactory? = null

    beforeEach {
        savedFactory = GenericUI.activeFactory
        CursesImplInstaller.ensureInstalled()
        CursesLauncher.resetRuntimeState()
    }

    afterEach {
        CursesLauncher.resetRuntimeState()
        val prev = savedFactory
        if (prev != null) {
            GenericUI.initialize(prev)
        } else {
            GenericUI.activeFactory = null
        }
    }

    it("covers CursesTableNativeImpl, CursesLazyListNativeImpl, CursesLazyGridNativeImpl, and CursesTreeViewNativeImpl") {
        val buf = CursesScreenBuffer(50, 14)

        // 1. CursesTableNativeImpl
        val table = CursesTableNativeImpl(Table())
        table.setHeaders(listOf("Name", "Role", "Score"))
        table.setColumnWeights(floatArrayOf(2f, 1f, 1f))
        table.setStriped(true)
        table.setHoverable(true)
        val rows = (0 until 12).map { listOf("User$it", "Dev", "${it * 10}") }
        table.setRows(rows)
        val prefTable = table.nativeWidget.onMeasurePreferredSize?.invoke(80, 24)
        expect(prefTable != null && prefTable.width >= 4 && prefTable.height >= 4).toBe(true)
        table.nativeWidget.cellX = 0; table.nativeWidget.cellY = 0; table.nativeWidget.cellW = 40; table.nativeWidget.cellH = 8
        buf.clear()
        table.nativeWidget.paintTree(buf)
        expect(buf.dumpText().contains("Name")).toBe(true)

        table.nativeWidget.onKeyEvent?.invoke(CursesInputEvent.Key("ArrowDown"))
        table.nativeWidget.onKeyEvent?.invoke(CursesInputEvent.Key("PageDown"))
        table.nativeWidget.onKeyEvent?.invoke(CursesInputEvent.Key("PageUp"))
        table.nativeWidget.onKeyEvent?.invoke(CursesInputEvent.Key("ArrowUp"))
        expect(table.nativeWidget.onKeyEvent?.invoke(CursesInputEvent.Key("Unknown"))).toBe(false)
        table.nativeWidget.onMouseEvent?.invoke(CursesInputEvent.Mouse(1, 4, 0, CursesInputEvent.MouseAction.PRESS), 1, 4)
        table.nativeWidget.onMouseEvent?.invoke(CursesInputEvent.Mouse(1, 0, 0, CursesInputEvent.MouseAction.PRESS), 1, 0)
        table.nativeWidget.onMouseEvent?.invoke(CursesInputEvent.Mouse(1, 1, 0, CursesInputEvent.MouseAction.WHEEL_DOWN), 1, 1)
        table.nativeWidget.onMouseEvent?.invoke(CursesInputEvent.Mouse(1, 1, 0, CursesInputEvent.MouseAction.WHEEL_UP), 1, 1)
        table.nativeWidget.onMouseEvent?.invoke(CursesInputEvent.Mouse(1, 1, 0, CursesInputEvent.MouseAction.MOVE), 1, 1)
        table.nativeWidget.isFocused = true
        table.nativeWidget.paintTree(buf)

        // 2. CursesLazyListNativeImpl (factory virtualization + direct children + scrolling)
        val lazyList = CursesLazyListNativeImpl()
        var listScrollEvents = 0
        lazyList.setOnViewportScrollChanged { _, _ -> listScrollEvents++ }
        lazyList.setEstimatedItemExtent(24f, 2)
        lazyList.setOrientation(Orientation.VERTICAL)
        lazyList.setItemCount(20) { idx ->
            CursesTextNativeImpl("span", "text").apply { setText("Row#$idx") }
        }
        lazyList.nativeWidget.cellX = 0; lazyList.nativeWidget.cellY = 0; lazyList.nativeWidget.cellW = 30; lazyList.nativeWidget.cellH = 5
        buf.clear()
        lazyList.nativeWidget.paintTree(buf)
        expect(lazyList.materializedVisibleIndices).toEqual(setOf(0, 1, 2, 3, 4))
        expect(buf.dumpText().contains("Row#0")).toBe(true)

        lazyList.nativeWidget.onKeyEvent?.invoke(CursesInputEvent.Key("ArrowDown"))
        lazyList.nativeWidget.onKeyEvent?.invoke(CursesInputEvent.Key("PageDown"))
        lazyList.nativeWidget.onKeyEvent?.invoke(CursesInputEvent.Key("End"))
        lazyList.nativeWidget.onKeyEvent?.invoke(CursesInputEvent.Key("PageUp"))
        lazyList.nativeWidget.onKeyEvent?.invoke(CursesInputEvent.Key("ArrowUp"))
        lazyList.nativeWidget.onKeyEvent?.invoke(CursesInputEvent.Key("Home"))
        expect(lazyList.nativeWidget.onKeyEvent?.invoke(CursesInputEvent.Key("X"))).toBe(false)
        lazyList.nativeWidget.onMouseEvent?.invoke(CursesInputEvent.Mouse(0, 0, 0, CursesInputEvent.MouseAction.WHEEL_DOWN), 0, 0)
        lazyList.nativeWidget.onMouseEvent?.invoke(CursesInputEvent.Mouse(0, 0, 0, CursesInputEvent.MouseAction.WHEEL_UP), 0, 0)
        lazyList.notifyItemRangeChanged(0, 2)
        lazyList.updateViewportMetrics(0f, 100f, 3, 7, 0f, 0f, 400f)
        buf.clear()
        lazyList.nativeWidget.paintTree(buf)
        expect(listScrollEvents >= 1).toBe(true)

        // Direct children path in LazyList
        val directChild = CursesTextNativeImpl("span", "text").apply { setText("DirectItem") }
        lazyList.addChildNative(directChild)
        buf.clear()
        lazyList.nativeWidget.paintTree(buf)
        expect(buf.dumpText().contains("DirectItem")).toBe(true)

        // 3. CursesLazyGridNativeImpl
        val lazyGrid = CursesLazyGridNativeImpl()
        var gridScrollEvents = 0
        lazyGrid.setOnViewportScrollChanged { _, _ -> gridScrollEvents++ }
        lazyGrid.setColumns(2)
        lazyGrid.setMinColumnWidthPx(60)
        lazyGrid.setItemCount(12) { idx ->
            CursesTextNativeImpl("span", "text").apply { setText("G$idx") }
        }
        lazyGrid.nativeWidget.cellX = 0; lazyGrid.nativeWidget.cellY = 0; lazyGrid.nativeWidget.cellW = 30; lazyGrid.nativeWidget.cellH = 3
        buf.clear()
        lazyGrid.nativeWidget.paintTree(buf)
        expect(buf.dumpText().contains("G0")).toBe(true)
        lazyGrid.nativeWidget.onKeyEvent?.invoke(CursesInputEvent.Key("ArrowDown"))
        lazyGrid.nativeWidget.onKeyEvent?.invoke(CursesInputEvent.Key("PageDown"))
        lazyGrid.nativeWidget.onKeyEvent?.invoke(CursesInputEvent.Key("PageUp"))
        lazyGrid.nativeWidget.onKeyEvent?.invoke(CursesInputEvent.Key("ArrowUp"))
        expect(lazyGrid.nativeWidget.onKeyEvent?.invoke(CursesInputEvent.Key("Q"))).toBe(false)
        lazyGrid.nativeWidget.onMouseEvent?.invoke(CursesInputEvent.Mouse(0, 0, 0, CursesInputEvent.MouseAction.WHEEL_DOWN), 0, 0)
        lazyGrid.nativeWidget.onMouseEvent?.invoke(CursesInputEvent.Mouse(0, 0, 0, CursesInputEvent.MouseAction.WHEEL_UP), 0, 0)
        expect(gridScrollEvents >= 1).toBe(true)

        // 4. CursesTreeViewNativeImpl
        val tree = CursesTreeViewNativeImpl()
        var selectedNode: TreeNode<*>? = null
        var dblNode: TreeNode<*>? = null
        var ctxNode: TreeNode<*>? = null
        tree.setOnNodeSelected { selectedNode = it }
        tree.setOnNodeDoubleClicked { dblNode = it }
        tree.setOnNodeContextMenu { n, _, _ -> ctxNode = n }
        tree.setOnViewportScrollChanged { _, _ -> }

        val childA = TreeNode(id = "a1", label = "Leaf A", data = Unit)
        val root1 = TreeNode(id = "r1", label = "Root 1", data = Unit, children = mutableListOf(childA), isExpanded = false)
        val root2 = TreeNode(id = "r2", label = "Root 2", data = Unit)
        val root3 = TreeNode(id = "r3", label = "Root 3", data = Unit)
        val root4 = TreeNode(id = "r4", label = "Root 4", data = Unit)
        tree.setRootNodes(listOf(root1, root2, root3, root4))
        tree.setSelectedNodeId("r1")
        tree.nativeWidget.cellX = 0; tree.nativeWidget.cellY = 0; tree.nativeWidget.cellW = 30; tree.nativeWidget.cellH = 3
        buf.clear()
        tree.nativeWidget.paintTree(buf)
        expect(buf.dumpText().contains("Root 1")).toBe(true)

        tree.nativeWidget.onKeyEvent?.invoke(CursesInputEvent.Key("ArrowRight"))
        expect(root1.isExpanded).toBe(true)
        tree.nativeWidget.onKeyEvent?.invoke(CursesInputEvent.Key("ArrowDown"))
        expect(selectedNode?.id).toBe("a1")
        tree.nativeWidget.onKeyEvent?.invoke(CursesInputEvent.Key("ArrowUp"))
        tree.nativeWidget.onKeyEvent?.invoke(CursesInputEvent.Key("ArrowLeft"))
        expect(root1.isExpanded).toBe(false)
        tree.nativeWidget.onKeyEvent?.invoke(CursesInputEvent.Key("Enter"))
        expect(dblNode?.id).toBe("r1")
        expect(tree.nativeWidget.onKeyEvent?.invoke(CursesInputEvent.Key("Escape"))).toBe(false)

        tree.nativeWidget.onMouseEvent?.invoke(CursesInputEvent.Mouse(1, 1, 2, CursesInputEvent.MouseAction.PRESS), 1, 1)
        expect(ctxNode).toBeNotNull()
        tree.nativeWidget.onMouseEvent?.invoke(CursesInputEvent.Mouse(0, 0, 0, CursesInputEvent.MouseAction.WHEEL_DOWN), 0, 0)
        tree.nativeWidget.onMouseEvent?.invoke(CursesInputEvent.Mouse(0, 0, 0, CursesInputEvent.MouseAction.WHEEL_UP), 0, 0)
        buf.clear()
        tree.nativeWidget.paintTree(buf)
    }

    it("covers CursesTabNativeImpl, CursesTabContainerNativeImpl, CursesMenuBar, CursesMenu, CursesMenuItem, and CursesContextMenu") {
        val buf = CursesScreenBuffer(60, 16)

        // Tabs
        val tab1 = CursesTabNativeImpl(closable = true).apply {
            setTabIdNative("t1")
            setTitleNative("Main")
            setIconNative("icons/home.svg")
            setIconSizePxNative(32)
            setIconPlacementNative(TabIconPlacement.TOP)
            setTintImageToThemeNative(false)
            setTooltipNative("Main tab")
            setClosableNative(true)
            setDirtyNative(true)
            setPinnedNative(true)
            setEditableNative(true)
            setBadgeNative("3", "bg-primary")
            setOnCloseClicked {}
            setOnTitleEdited {}
        }
        val hdrText = CursesTextNativeImpl("span", "text").apply { setText("CustomHdr") }
        tab1.setCustomHeaderComponentNative(hdrText)
        tab1.setCustomHeaderComponentNative(hdrText)
        expect(tab1.formatTabHeaderLabel().contains("CustomHdr")).toBe(true)
        tab1.setCustomHeaderComponentNative(null)

        val tab2 = CursesTabNativeImpl(closable = false).apply {
            setTitleNative("Logs")
            setIconNative("★")
            setIconPlacementNative(TabIconPlacement.START)
        }
        val tabContent1 = CursesTextNativeImpl("span", "text").apply { setText("Page1") }
        val tabContent2 = CursesTextNativeImpl("span", "text").apply { setText("Page2") }

        val tabs = CursesTabContainerNativeImpl()
        var lastTabSel = -1
        tabs.setOnTabSelected { lastTabSel = it }
        tabs.setOnTabCloseRequested { true }
        tabs.addTabNative(tab1, tabContent1, 0)
        tabs.addTabNative(tab2, tabContent2, 1)
        tabs.addButtonTabNative(CursesTabNativeImpl().apply { setTitleNative("+") }, 2)
        tabs.addTabNative("Extra", CursesTextNativeImpl("span", "text").apply { setText("Ex") }, 3)
        tabs.updateTabNative(0, tab1)
        tabs.setTabTitleNative(3, "Renamed")
        tabs.setTabBarStyleNative(TabBarStyle.PILLS)
        tabs.setFullWidthTabsNative(true)
        tabs.setTabPositionNative(TabPosition.TOP)
        tabs.nativeWidget.cellX = 0; tabs.nativeWidget.cellY = 0; tabs.nativeWidget.cellW = 50; tabs.nativeWidget.cellH = 8
        buf.clear()
        tabs.nativeWidget.paintTree(buf)
        expect(buf.dumpText().contains("Page1")).toBe(true)

        tabs.nativeWidget.onKeyEvent?.invoke(CursesInputEvent.Key("ArrowRight"))
        expect(lastTabSel).toBe(1)
        tabs.nativeWidget.onKeyEvent?.invoke(CursesInputEvent.Key("ArrowLeft"))
        expect(lastTabSel).toBe(0)
        expect(tabs.nativeWidget.onKeyEvent?.invoke(CursesInputEvent.Key("Escape"))).toBe(false)

        tabs.setTabPositionNative(TabPosition.BOTTOM)
        buf.clear()
        tabs.nativeWidget.paintTree(buf)
        tabs.nativeWidget.onMouseEvent?.invoke(CursesInputEvent.Mouse(2, 7, 0, CursesInputEvent.MouseAction.PRESS), 2, 7)
        tabs.removeTabNative(3)
        expect(tabs.getSelectedTabIndex() >= 0).toBe(true)

        // MenuBar + Menu + MenuItem + ContextMenu
        val menuBar = CursesMenuBarNativeImpl()
        val fileMenu = CursesMenuNativeImpl().apply {
            setLabel("File")
            setIcon("file.svg")
        }
        expect(fileMenu.getLabel()).toBe("File")
        expect(fileMenu.getIcon()).toBe("file.svg")
        val checkItem = CursesMenuItemNativeImpl(checkable = true, radio = false).apply {
            setLabel("Word Wrap")
            setIcon("wrap.svg")
            setShortcut(KeyShortcut(key = "Z", ctrlOrCmd = true))
        }
        var checkClicks = 0
        checkItem.setOnClick { checkClicks++ }
        val radioItem = CursesMenuItemNativeImpl(checkable = false, radio = true).apply {
            setLabel("UTF-8")
        }
        fileMenu.addChildNative(checkItem)
        fileMenu.addChildNative(radioItem)
        menuBar.addChildNative(fileMenu)

        menuBar.nativeWidget.cellX = 0; menuBar.nativeWidget.cellY = 0; menuBar.nativeWidget.cellW = 40; menuBar.nativeWidget.cellH = 1
        buf.clear()
        menuBar.nativeWidget.paintTree(buf)
        menuBar.nativeWidget.onKeyEvent?.invoke(CursesInputEvent.Key("Enter"))
        menuBar.nativeWidget.onKeyEvent?.invoke(CursesInputEvent.Key("ArrowDown"))
        menuBar.nativeWidget.onKeyEvent?.invoke(CursesInputEvent.Key("ArrowUp"))
        menuBar.nativeWidget.onKeyEvent?.invoke(CursesInputEvent.Key("ArrowRight"))
        menuBar.nativeWidget.onKeyEvent?.invoke(CursesInputEvent.Key("ArrowLeft"))
        menuBar.nativeWidget.onKeyEvent?.invoke(CursesInputEvent.Key("Escape"))
        menuBar.nativeWidget.onMouseEvent?.invoke(CursesInputEvent.Mouse(2, 0, 0, CursesInputEvent.MouseAction.PRESS), 2, 0)

        fileMenu.nativeWidget.cellX = 0; fileMenu.nativeWidget.cellY = 1; fileMenu.nativeWidget.cellW = 24; fileMenu.nativeWidget.cellH = 6
        buf.clear()
        fileMenu.nativeWidget.paintTree(buf)
        expect(buf.dumpText().contains("Word Wrap")).toBe(true)
        fileMenu.nativeWidget.onKeyEvent?.invoke(CursesInputEvent.Key("ArrowDown"))
        fileMenu.nativeWidget.onKeyEvent?.invoke(CursesInputEvent.Key("ArrowUp"))
        fileMenu.nativeWidget.onKeyEvent?.invoke(CursesInputEvent.Key("Enter"))
        expect(checkItem.isChecked()).toBe(true)
        expect(checkClicks).toBe(1)
        radioItem.nativeWidget.onMouseEvent?.invoke(CursesInputEvent.Mouse(1, 0, 0, CursesInputEvent.MouseAction.PRESS), 1, 0)
        expect(radioItem.isChecked()).toBe(true)

        val ctxMenu = CursesContextMenuNativeImpl()
        val ctxItem = CursesMenuItemNativeImpl(checkable = false, radio = false).apply { setLabel("Copy") }
        ctxMenu.addChildNative(ctxItem)
        ctxMenu.showAt(menuBar, 2, 2)
        ctxMenu.nativeWidget.cellW = 24
        ctxMenu.nativeWidget.cellH = 5
        buf.clear()
        ctxMenu.nativeWidget.paintTree(buf)
        expect(buf.dumpText().contains("Copy")).toBe(true)
        ctxMenu.nativeWidget.onKeyEvent?.invoke(CursesInputEvent.Key("ArrowDown"))
        ctxMenu.nativeWidget.onKeyEvent?.invoke(CursesInputEvent.Key("ArrowUp"))
        ctxMenu.nativeWidget.onKeyEvent?.invoke(CursesInputEvent.Key("Enter"))
        ctxMenu.showAt(null, 1, 1)
        ctxMenu.nativeWidget.onKeyEvent?.invoke(CursesInputEvent.Key("Escape"))
        expect(ctxMenu.isVisible()).toBe(false)
    }

    it("covers CursesInputParser, CursesScreenBuffer, CursesPixelSurfaceRenderer, CursesLauncher, and CursesNativeFactory") {
        // 1. CursesInputParser edge cases
        val parser = CursesInputParser()
        expect(parser.feed(byteArrayOf(), 0).isEmpty()).toBe(true)
        val parsed = parser.feedString(
            "\u001b\r\u001b\t\u001b\u007f\u001ba\u001bA\r\n\t\b\u0001\uD83D\uDE00" +
                "\u001b[200~pasted\u001b[201~" +
                "\u001b[Z\u001b[P\u001b[Q\u001b[R\u001b[S" +
                "\u001b[1~\u001b[2~\u001b[3~\u001b[4~\u001b[5~\u001b[6~" +
                "\u001b[11~\u001b[12~\u001b[13~\u001b[14~\u001b[15~\u001b[17~\u001b[18~\u001b[19~\u001b[20~\u001b[21~\u001b[23~\u001b[24~\u001b[99~" +
                "\u001b[1;15A\u001bOA\u001bOB\u001bOC\u001bOD\u001bOH\u001bOF\u001bOP\u001bOQ\u001bOR\u001bOS\u001bOZ" +
                "\u001b[<64;4;3M\u001b[<65;4;3M\u001b[<35;4;3M\u001b[<32;4;3M\u001b[<0;4;3m\u001b[<badX"
        )
        expect(parsed.any { it is CursesInputEvent.Paste && it.text == "pasted" }).toBe(true)
        expect(parsed.any { it is CursesInputEvent.Key && it.key == "F12" }).toBe(true)
        expect(parsed.any { it is CursesInputEvent.Mouse && it.action == CursesInputEvent.MouseAction.WHEEL_UP }).toBe(true)
        expect(parsed.any { it is CursesInputEvent.Mouse && it.action == CursesInputEvent.MouseAction.WHEEL_DOWN }).toBe(true)
        expect(parsed.any { it is CursesInputEvent.Mouse && it.action == CursesInputEvent.MouseAction.MOVE }).toBe(true)
        expect(parsed.any { it is CursesInputEvent.Mouse && it.action == CursesInputEvent.MouseAction.DRAG }).toBe(true)
        expect(parsed.any { it is CursesInputEvent.Mouse && it.action == CursesInputEvent.MouseAction.RELEASE }).toBe(true)

        parser.feedString("\u001b")
        expect(parser.flushPendingEscape().any { it is CursesInputEvent.Key && it.key == "Escape" }).toBe(true)
        parser.feedString("\u001b[200~unclosed")
        parser.clear()
        expect(parser.flushPendingEscape().isEmpty()).toBe(true)

        // 2. CursesScreenBuffer & CursesPixelSurfaceRenderer
        val buf = CursesScreenBuffer(20, 8)
        buf.resize(20, 8) // same size no-op
        buf.pushClip(1, 1, 10, 4)
        buf.pushClip(2, 2, 8, 3)
        buf.setCell(2, 2, "\u0001")
        buf.setCell(-1, 0, "X")
        expect(buf.getFrontCell(-1, 0).char).toBe(" ")
        expect(buf.getCell(-1, 0).char).toBe(" ")
        buf.drawText(2, 2, "\uD83D\uDE00hi\nignored", maxWidth = 10)
        buf.popClip()
        buf.popClip()
        buf.invalidateFront()

        expect(CursesPixelSurfaceRenderer.renderRgba(buf, 0, 0, 0, 4, ByteArray(16), 2, 2)).toBe(false)
        expect(CursesPixelSurfaceRenderer.renderBgra(buf, 0, 0, 4, 4, ByteArray(0), 2, 2)).toBe(false)
        val uniformRgba = ByteArray(4 * 4 * 4) { idx -> if (idx % 4 == 3) 255.toByte() else 80.toByte() }
        val twoToneBgra = ByteArray(4 * 4 * 4) { idx ->
            when {
                idx % 4 == 3 -> 255.toByte()
                idx < 32 -> 20.toByte()
                else -> 220.toByte()
            }
        }
        var postSurfaceCalled = 0
        for (mode in CursesPixelSurfaceMode.entries) {
            expect(CursesPixelSurfaceRenderer.renderRgba(buf, 0, 0, 8, 4, uniformRgba, 4, 4, mode = mode, paintBlackBackdrop = false) { _, _ ->
                postSurfaceCalled++
            }).toBe(true)
            expect(CursesPixelSurfaceRenderer.renderBgra(buf, 0, 0, 8, 4, twoToneBgra, 4, 4, mode = mode, fitMode = ObjectFit.COVER)).toBe(true)
        }
        expect(postSurfaceCalled).toBe(CursesPixelSurfaceMode.entries.size)

        // 3. CursesNativeFactory remaining services & SystemTrayUnsupportedException
        val factory = CursesNativeFactory()
        factory.configureKNodeRuntime(KNodeEventLoop.default)
        expect(factory.getPrimaryMonitorBounds()).toBeNotNull()
        val tray = factory.createSystemTray()
        expect(tray.isSupported).toBe(false)
        listOf<() -> Unit>(
            { tray.setIcon("a.png") },
            { tray.setMacosIcon("a.png") },
            { tray.setTooltip("t") },
            { tray.setBadgeText("1") },
            { tray.setContextMenu(null) },
            { tray.setOnTrayIconClicked(null) }
        ).forEach { call ->
            var threw = false
            try { call() } catch (_: SystemTrayUnsupportedException) { threw = true }
            expect(threw).toBe(true)
        }
        tray.dispose()

        // 4. CursesLauncher prepare, runLoop(maxIterations), dispatchInputEvent branches
        val driver = CursesHeadlessTerminalDriver(initialCols = 40, initialRows = 12)
        val app = CursesLauncher.prepare(
            descriptor = GenericUiAppDescriptor(
                windowTitle = "Prepared",
                applicationFactory = { Application(title = "Prepared") }
            ),
            headless = true,
            driver = driver
        )
        expect(app.mainWindow.getTitle()).toBe("Prepared")
        val rootH = CursesWidgetHandle("root").apply {
            cellX = 0; cellY = 0; cellW = 40; cellH = 12
            isFocusable = true
        }
        val childInput = CursesWidgetHandle("input").apply {
            cellX = 2; cellY = 2; cellW = 10; cellH = 1
            isFocusable = true
            onPasteEvent = { true }
        }
        rootH.addChild(childInput)
        CursesLauncher.registerRootHandle(rootH)
        CursesLauncher.focusManager.focus(childInput)

        driver.enqueueInput(
            CursesInputEvent.Resize(42, 13),
            CursesInputEvent.Paste("hello"),
            CursesInputEvent.Key(key = "Tab", shift = true),
            CursesInputEvent.Key(key = "ArrowUp"),
            CursesInputEvent.Key(key = "ArrowDown"),
            CursesInputEvent.Key(key = "ArrowLeft"),
            CursesInputEvent.Key(key = "ArrowRight"),
            CursesInputEvent.Mouse(3, 2, 0, CursesInputEvent.MouseAction.PRESS),
            CursesInputEvent.Mouse(3, 2, 0, CursesInputEvent.MouseAction.DRAG),
            CursesInputEvent.Mouse(3, 2, 0, CursesInputEvent.MouseAction.RELEASE),
            CursesInputEvent.Mouse(3, 2, 2, CursesInputEvent.MouseAction.PRESS),
            CursesInputEvent.Mouse(3, 2, 0, CursesInputEvent.MouseAction.WHEEL_UP),
            CursesInputEvent.Mouse(3, 2, 0, CursesInputEvent.MouseAction.WHEEL_DOWN)
        )
        CursesLauncher.runLoop(driver = driver, pollTimeoutMs = 0, maxIterations = 2)
        CursesLauncher.dispatchInputEvent(CursesInputEvent.Key(key = "q", ctrl = true))
        expect(CursesLauncher.exitRequested).toBe(true)
        CursesLauncher.unregisterRootHandle(rootH)
    }

    it("covers remaining Curses widgets, Window, Image, StandardDialogs, DockWorkspace, ToolPalette, BookContainer, and BaseNativeImpl") {
        val buf = CursesScreenBuffer(50, 14)

        // BaseNativeImpl branches
        val base = CursesBaseNativeImpl(CursesWidgetHandle("div", "box"))
        base.setClass("one two")
        base.addClass("three")
        base.removeClass("two")
        expect(base.hasClass("one")).toBe(true)
        expect(base.getClasses()).toEqual(setOf("one", "three"))
        base.setTooltipText("tip")
        expect(base.getTooltipText()).toBe("tip")
        base.setAttribute("id", "my-id")
        base.setAttribute("tabindex", "3")
        base.setAttribute("focusable", "true")
        base.setAttribute("custom", null)
        base.applyComputedStyle(
            ComputedStyle(
                textColor = RgbaColor.WHITE,
                backgroundColor = RgbaColor.BLACK,
                borderColor = RgbaColor.BLUE,
                accentColor = RgbaColor.GREEN,
                focusRingColor = RgbaColor.GOLD,
                fontWeight = FontWeight.BOLD,
                fontStyle = CssFontStyle.ITALIC,
                textDecoration = CssTextDecoration.UNDERLINE,
                zIndex = 5
            )
        )
        expect(base.getBounds().width >= 0).toBe(true)

        // Window
        val win = CursesWindowNativeImpl()
        var closeRequested = false
        win.setOnWindowCloseRequested { closeRequested = true; true }
        win.setTitle("WinTitle")
        expect(win.getTitle()).toBe("WinTitle")
        win.setWindowIcon("app.png")
        win.setWindowSize(Size(640, 480))
        expect(win.getWindowSize()).toEqual(Size(640, 480))
        win.setWindowPosition(10, 20)
        expect(win.getWindowPosition()).toEqual(Point(10f, 20f))
        expect(win.hasExplicitWindowPosition()).toBe(true)
        win.setMinWindowSize(Size(200, 100))
        expect(win.getMinWindowSize()).toEqual(Size(200, 100))
        win.setAlwaysOnTop(true)
        expect(win.isAlwaysOnTop()).toBe(true)
        win.setAspectRatio(16.0 / 9.0)
        expect(win.getAspectRatio()).toBe(16.0 / 9.0)
        win.setWindowState(WindowState.MAXIMIZED)
        expect(win.getWindowState()).toBe(WindowState.MAXIMIZED)
        win.applyTitleBarInstructions(TitleBar(showWindowTitle = true))
        val mb = CursesMenuBarNativeImpl()
        val nb = CursesNavbarNativeImpl()
        val bnb = CursesBottomNavigationBarNativeImpl()
        win.setMenuBarNative(mb)
        win.setNavBarNative(nb)
        win.setBottomNavigationBarNative(bnb)
        win.setUndecorated(false)
        expect(win.isUndecorated()).toBe(false)
        win.nativeWidget.cellX = 0; win.nativeWidget.cellY = 0; win.nativeWidget.cellW = 40; win.nativeWidget.cellH = 10
        buf.clear()
        win.nativeWidget.paintTree(buf)

        val fsEl = CursesTextNativeImpl("span", "text").apply { setText("FS") }
        win.setFullscreenElement(fsEl, DisplayCutoutMode.SHORT_EDGES)
        expect(win.isFullscreen()).toBe(true)
        expect(win.getFullscreenElement() === fsEl).toBe(true)
        buf.clear()
        win.nativeWidget.paintTree(buf)
        expect(buf.dumpText().contains("FS")).toBe(true)
        win.setFullscreen(false, DisplayCutoutMode.DEFAULT)
        win.nativeWidget.onKeyEvent?.invoke(CursesInputEvent.Key(key = "F4", alt = true))
        expect(closeRequested).toBe(true)

        // Image non-RGBA pixel conversion + fallback label
        val img = CursesImageNativeImpl()
        val argb = ImageBuffer(2, 2, PixelFormat.BGRA_8888)
        argb.setPixel(0, 0, RgbaColor.RED)
        img.setImageBuffer(argb)
        val prevHook = CursesSurfaceRenderHooks.renderInteractiveSurface
        CursesSurfaceRenderHooks.renderInteractiveSurface = { b, x, y, _, _, spec, _ ->
            val captured = spec.captureRgba?.invoke()
            b.drawText(x, y, "LEN:${captured?.size ?: 0}", 12)
            true
        }
        try {
            img.nativeWidget.cellX = 0; img.nativeWidget.cellY = 0; img.nativeWidget.cellW = 16; img.nativeWidget.cellH = 4
            buf.clear()
            img.nativeWidget.paintTree(buf)
            expect(buf.dumpText().contains("LEN:16")).toBe(true)
        } finally {
            CursesSurfaceRenderHooks.renderInteractiveSurface = prevHook
        }
        img.setImageBuffer(null)
        img.setFallbackText(null)
        img.setSourceUrl("https://example.com/photo.png")
        img.nativeWidget.cellW = 10; img.nativeWidget.cellH = 1
        buf.clear()
        img.nativeWidget.paintTree(buf)

        // Button, TextInput, StyledTextInput, Checkbox, RangeSlider, Select, Dropdown, ProgressBar, Spinner, BookContainer, ScrollView, DockWorkspace, ToolPalette, StandardDialogs
        val btn = CursesButtonNativeImpl("btn")
        btn.setIcon("icons/save.svg")
        btn.setText("")
        btn.nativeWidget.cellX = 0; btn.nativeWidget.cellY = 0; btn.nativeWidget.cellW = 14; btn.nativeWidget.cellH = 3
        buf.clear(); btn.nativeWidget.paintTree(buf)
        expect(buf.dumpText().contains("save.svg")).toBe(true)

        val tf = CursesTextInputNativeImpl(multiline = true)
        tf.setPasswordMode(true)
        tf.setValue("abc")
        tf.nativeWidget.cellX = 0; tf.nativeWidget.cellY = 0; tf.nativeWidget.cellW = 20; tf.nativeWidget.cellH = 4
        buf.clear(); tf.nativeWidget.paintTree(buf)
        expect(buf.dumpText().contains("***")).toBe(true)

        val stf = CursesStyledTextInputNativeImpl(multiline = false, classPrefix = "stf")
        stf.setValue("hi")
        stf.nativeWidget.cellX = 0; stf.nativeWidget.cellY = 0; stf.nativeWidget.cellW = 14; stf.nativeWidget.cellH = 1
        buf.clear(); stf.nativeWidget.paintTree(buf)

        val sw = CursesCheckboxNativeImpl(switchStyle = true, radioStyle = false)
        sw.setLabel("Dark")
        expect(sw.getLabel()).toBe("Dark")
        sw.nativeWidget.onKeyEvent?.invoke(CursesInputEvent.Key(" "))
        expect(sw.isChecked()).toBe(true)
        buf.clear(); sw.nativeWidget.paintTree(buf)

        val slider = CursesRangeSliderNativeImpl()
        slider.setRange(0.0, 100.0, 5.0)
        slider.setValue(25.0)
        slider.nativeWidget.cellW = 20
        slider.nativeWidget.onKeyEvent?.invoke(CursesInputEvent.Key("PageUp"))
        slider.nativeWidget.onKeyEvent?.invoke(CursesInputEvent.Key("PageDown"))
        slider.nativeWidget.onKeyEvent?.invoke(CursesInputEvent.Key("Home"))
        slider.nativeWidget.onKeyEvent?.invoke(CursesInputEvent.Key("End"))
        slider.nativeWidget.onMouseEvent?.invoke(CursesInputEvent.Mouse(6, 0, 0, CursesInputEvent.MouseAction.PRESS), 6, 0)
        buf.clear(); slider.nativeWidget.paintTree(buf)

        val select = CursesSelectNativeImpl()
        select.setOptions(listOf("a" to "Alpha", "b" to "Beta"))
        select.setSelectedValue("a")
        select.nativeWidget.onKeyEvent?.invoke(CursesInputEvent.Key("ArrowDown"))
        select.nativeWidget.onKeyEvent?.invoke(CursesInputEvent.Key("ArrowUp"))
        select.nativeWidget.onKeyEvent?.invoke(CursesInputEvent.Key("Enter"))
        select.nativeWidget.onKeyEvent?.invoke(CursesInputEvent.Key("ArrowDown"))
        buf.clear(); select.nativeWidget.paintTree(buf)
        select.nativeWidget.onKeyEvent?.invoke(CursesInputEvent.Key("Escape"))
        select.nativeWidget.onMouseEvent?.invoke(CursesInputEvent.Mouse(0, 0, 0, CursesInputEvent.MouseAction.PRESS), 0, 0)
        select.nativeWidget.onMouseEvent?.invoke(CursesInputEvent.Mouse(1, 3, 0, CursesInputEvent.MouseAction.PRESS), 1, 3)

        val dropdown = CursesDropdownNativeImpl()
        dropdown.setLabel("Actions")
        dropdown.setItems(listOf("cut" to "Cut", "paste" to "Paste"))
        dropdown.nativeWidget.onKeyEvent?.invoke(CursesInputEvent.Key("Enter"))
        dropdown.nativeWidget.onKeyEvent?.invoke(CursesInputEvent.Key("ArrowDown"))
        dropdown.nativeWidget.onKeyEvent?.invoke(CursesInputEvent.Key("ArrowUp"))
        buf.clear(); dropdown.nativeWidget.paintTree(buf)
        dropdown.nativeWidget.onKeyEvent?.invoke(CursesInputEvent.Key("Escape"))

        val pb = CursesProgressBarNativeImpl()
        pb.setProgress(0.6f)
        expect(pb.getProgress()).toBe(0.6f)
        pb.setIndeterminate(true)
        expect(pb.isIndeterminate()).toBe(true)
        pb.setBusy(true)
        expect(pb.isBusy()).toBe(true)
        pb.setLabel("Sync")
        pb.nativeWidget.cellW = 24
        buf.clear(); pb.nativeWidget.paintTree(buf)

        val sp = CursesSpinnerNativeImpl()
        sp.setGrowStyle(true)
        sp.setLabel("Wait")
        sp.nativeWidget.cellW = 16
        buf.clear(); sp.nativeWidget.paintTree(buf)

        val book = CursesBookContainerNativeImpl()
        val sheet = object : PrecompiledStyleSheet {
            override val name: String = "s1"
            override val styleSheet: CssStyleSheet = CssStyleSheet()
            override val rawCss: String = ""
        }
        book.addStyleSheet(sheet)
        book.setDocumentTitle("Doc")
        book.setPageSize(PrintPageSize.A4, PrintPageOrientation.LANDSCAPE, 12f)
        expect(book.printBook("Doc", PrintPageSize.A4, PrintPageOrientation.LANDSCAPE, 12f)).toBe(true)
        book.nativeWidget.cellW = 30; book.nativeWidget.cellH = 6
        buf.clear(); book.nativeWidget.paintTree(buf)
        book.removeStyleSheet(sheet)
        book.clearStyleSheets()

        val scroll = CursesScrollViewNativeImpl("custom-scroll")
        scroll.nativeWidget.cellW = 20; scroll.nativeWidget.cellH = 4
        scroll.nativeWidget.scrollHeight = 12
        scroll.nativeWidget.onKeyEvent?.invoke(CursesInputEvent.Key("PageDown"))
        scroll.nativeWidget.onKeyEvent?.invoke(CursesInputEvent.Key("End"))
        scroll.nativeWidget.onKeyEvent?.invoke(CursesInputEvent.Key("Home"))
        scroll.scrollToBottom()
        buf.clear(); scroll.nativeWidget.paintTree(buf)

        val dockWs = CursesDockWorkspaceNativeImpl()
        dockWs.setCentralDocumentNative(CursesContainerNativeImpl("doc"))
        dockWs.attachDockAreaNative(DockPosition.LEFT, CursesDockAreaNativeImpl())
        dockWs.setWindowModeNative("TABBED")
        dockWs.nativeWidget.cellW = 20; dockWs.nativeWidget.cellH = 5
        buf.clear(); dockWs.nativeWidget.paintTree(buf)

        val palette = CursesToolPaletteNativeImpl()
        palette.setColumns(2)
        palette.setTools(
            listOf(
                ToolPaletteItem("pen", "Pen", "pen.svg"),
                ToolPaletteItem("brush", "Brush", "brush.svg"),
                ToolPaletteItem("eraser", "Eraser", "eraser.svg")
            ),
            activeToolId = "pen"
        )
        palette.setForegroundColor(RgbaColor.RED)
        palette.setBackgroundColor(RgbaColor.BLUE)
        palette.nativeWidget.cellW = 24; palette.nativeWidget.cellH = 4
        palette.nativeWidget.onKeyEvent?.invoke(CursesInputEvent.Key("ArrowRight"))
        palette.nativeWidget.onKeyEvent?.invoke(CursesInputEvent.Key("ArrowDown"))
        palette.nativeWidget.onKeyEvent?.invoke(CursesInputEvent.Key("ArrowUp"))
        palette.nativeWidget.onKeyEvent?.invoke(CursesInputEvent.Key("ArrowLeft"))
        palette.nativeWidget.onKeyEvent?.invoke(CursesInputEvent.Key("x"))
        palette.nativeWidget.onMouseEvent?.invoke(CursesInputEvent.Mouse(1, 0, 0, CursesInputEvent.MouseAction.PRESS), 1, 0)
        buf.clear(); palette.nativeWidget.paintTree(buf)

        val dlg = CursesStandardDialogsNativeImpl()
        var cancelledConfirm: Boolean? = null
        dlg.showConfirm(null, "Quit?", "Exit", "Yes", "No", BootstrapType.WARNING) { cancelledConfirm = it }
        dlg.submitCancel()
        expect(cancelledConfirm).toBe(false)
        var cancelledPrompt: String? = "init"
        dlg.showPrompt(null, "Name", "Enter", "abc", "", "OK", "Cancel") { cancelledPrompt = it }
        dlg.submitCancel()
        expect(cancelledPrompt).toBeNull()
        var cancelledChoice: Int? = 0
        dlg.showChoice(null, "Pick", "One", listOf("A", "B"), 0) { cancelledChoice = it }
        dlg.submitCancel()
        expect(cancelledChoice).toBeNull()
        var cancelledColor: RgbaColor? = RgbaColor.RED
        dlg.showColorChooser(null, "Color", RgbaColor.RED) { cancelledColor = it }
        dlg.submitCancel()
        expect(cancelledColor).toBeNull()
    }
}
