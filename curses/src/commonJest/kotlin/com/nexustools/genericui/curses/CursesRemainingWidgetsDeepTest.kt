package com.nexustools.genericui.curses

import com.nexustools.genericui.component.lazy.TreeNode
import com.nexustools.genericui.curses.core.CursesLauncher
import com.nexustools.genericui.curses.core.CursesSurfaceRenderHooks
import com.nexustools.genericui.curses.impl.CursesApplicationNativeImpl
import com.nexustools.genericui.curses.impl.CursesDockGroupNativeImpl
import com.nexustools.genericui.curses.impl.CursesDockPanelNativeImpl
import com.nexustools.genericui.curses.impl.CursesDockWindowNativeImpl
import com.nexustools.genericui.curses.impl.CursesImageNativeImpl
import com.nexustools.genericui.curses.impl.CursesMarkdownViewNativeImpl
import com.nexustools.genericui.curses.impl.CursesMenuBarNativeImpl
import com.nexustools.genericui.curses.impl.CursesMenuItemNativeImpl
import com.nexustools.genericui.curses.impl.CursesMenuNativeImpl
import com.nexustools.genericui.curses.impl.CursesNavbarNativeImpl
import com.nexustools.genericui.curses.impl.CursesPopoverNativeImpl
import com.nexustools.genericui.curses.impl.CursesScrollViewNativeImpl
import com.nexustools.genericui.curses.impl.CursesSelectNativeImpl
import com.nexustools.genericui.curses.impl.CursesStyledComponentNativeImpl
import com.nexustools.genericui.curses.impl.CursesTextInputNativeImpl
import com.nexustools.genericui.curses.impl.CursesTextNativeImpl
import com.nexustools.genericui.curses.impl.CursesTreeViewNativeImpl
import com.nexustools.genericui.curses.impl.CursesWindowNativeImpl
import com.nexustools.genericui.curses.terminal.CursesInputEvent
import com.nexustools.genericui.curses.terminal.CursesScreenBuffer
import com.nexustools.genericui.enums.dock.DockGroupMode
import com.nexustools.genericui.enums.ui.ObjectFit
import com.nexustools.genericui.enums.ui.Placement
import com.nexustools.genericui.enums.ui.ThemeMode
import com.nexustools.genericui.enums.window.DisplayCutoutMode
import com.nexustools.genericui.enums.window.WindowState
import com.nexustools.genericui.geometry.Point
import com.nexustools.genericui.geometry.Rect
import com.nexustools.genericui.geometry.Size
import com.nexustools.genericui.image.ImageBuffer
import com.nexustools.genericui.image.ImageLoader
import com.nexustools.genericui.image.PixelFormat
import com.nexustools.genericui.style.color.ImageTintMode
import com.nexustools.genericui.style.color.RgbaColor
import com.nexustools.genericui.style.css.CssFilter
import com.nexustools.genericui.style.css.CssStyleSheet
import com.nexustools.genericui.style.css.PrecompiledStyleSheet
import com.nexustools.genericui.style.css.StyledVisualSpec
import com.nexustools.genericui.style.theme.ThemeConfig
import com.nexustools.knode.jest.dsl.JestSuite
import com.nexustools.knode.jest.dsl.JestSuiteNode
import com.nexustools.knode.jest.dsl.jestSuite

@JestSuite
val cursesRemainingWidgetsDeepSuite: JestSuiteNode = jestSuite("CursesRemainingWidgetsDeepTest") {

    it("cursesImageTextInputAndTreeViewCoverBranchesAndEvents") {
        // 1. CursesImageNativeImpl
        val img = CursesImageNativeImpl()
        var loads = 0
        img.setOnLoad { loads++ }
        img.setPlaceholderUrl("res://loading.png")
        expect(img.getPlaceholderUrl()).toBe("res://loading.png")
        img.setFallbackText("Avatar")
        img.setObjectFit(ObjectFit.COVER)
        expect(img.getObjectFit()).toBe(ObjectFit.COVER)
        img.setAntialiasing(false)
        expect(img.isAntialiasing()).toBe(false)
        img.setTintColor(RgbaColor.RED)
        expect(img.getTintColor()).toBe(RgbaColor.RED)
        img.setTintMode(ImageTintMode.SRC_IN)
        expect(img.getTintMode()).toBe(ImageTintMode.SRC_IN)
        val filter = CssFilter(grayscale = 1f)
        img.setCssFilter(filter)
        expect(img.getCssFilter()).toEqual(filter)

        val buf = CursesScreenBuffer(40, 12)
        buf.clear()
        img.nativeWidget.cellX = 0; img.nativeWidget.cellY = 0; img.nativeWidget.cellW = 14; img.nativeWidget.cellH = 4
        img.nativeWidget.paintTree(buf)
        expect(buf.dumpText().contains("[Avatar]")).toBe(true)

        val pixelBuf = ImageBuffer(4, 4, PixelFormat.RGBA_8888)
        ImageLoader.registerMemoryBuffer("memory://curses-img-4x4", pixelBuf)
        val prevHook = CursesSurfaceRenderHooks.renderInteractiveSurface
        CursesSurfaceRenderHooks.renderInteractiveSurface = { b, x, y, _, _, _, _ ->
            b.drawText(x, y, "PIX", 3, fg = 0xFFFFFF, bg = 0)
            true
        }
        try {
            img.setSourceUrl("memory://curses-img-4x4")
            expect(loads >= 1).toBe(true)
            buf.clear()
            img.nativeWidget.paintTree(buf)
            expect(buf.dumpText().contains("PIX")).toBe(true)
            img.setImageBuffer(null)
            expect(img.isLoading()).toBe(false)
        } finally {
            CursesSurfaceRenderHooks.renderInteractiveSurface = prevHook
        }

        // 2. CursesTextInputNativeImpl
        val tf = CursesTextInputNativeImpl(multiline = false)
        var lastVal = ""
        var submittedVal = ""
        tf.setOnValueChanged { lastVal = it }
        tf.setOnSubmit { submittedVal = it }
        tf.setPlaceholder("Type...")
        tf.setLabel("Field")
        tf.nativeWidget.cellX = 0; tf.nativeWidget.cellY = 0; tf.nativeWidget.cellW = 10; tf.nativeWidget.cellH = 1
        tf.nativeWidget.isFocused = true
        tf.nativeWidget.onPasteEvent?.invoke(CursesInputEvent.Paste("hello\nworld"))
        expect(lastVal).toBe("hello world")
        tf.nativeWidget.onKeyEvent?.invoke(CursesInputEvent.Key("Home"))
        tf.nativeWidget.onKeyEvent?.invoke(CursesInputEvent.Key("Delete"))
        tf.nativeWidget.onKeyEvent?.invoke(CursesInputEvent.Key("ArrowRight"))
        tf.nativeWidget.onKeyEvent?.invoke(CursesInputEvent.Key("End"))
        tf.nativeWidget.onKeyEvent?.invoke(CursesInputEvent.Key("ArrowLeft"))
        tf.nativeWidget.onMouseEvent?.invoke(CursesInputEvent.Mouse(2, 0, 0, CursesInputEvent.MouseAction.PRESS), 2, 0)
        tf.nativeWidget.onKeyEvent?.invoke(CursesInputEvent.Key("Enter"))
        expect(submittedVal).toBe("ello world")

        tf.setMultiline(true)
        tf.setPasswordMode(false)
        tf.nativeWidget.cellW = 20; tf.nativeWidget.cellH = 5
        tf.nativeWidget.onKeyEvent?.invoke(CursesInputEvent.Key("Enter"))
        buf.clear()
        tf.nativeWidget.paintTree(buf)
        expect(buf.dumpText().contains("Field")).toBe(true)
        tf.setReadOnly(true)
        expect(tf.getValue().contains("\n")).toBe(true)

        // 3. CursesTreeViewNativeImpl
        val childLeaf = TreeNode("leaf", "Leaf", Unit)
        val rootTree = TreeNode(
            id = "root",
            label = "Root",
            data = Unit,
            isExpanded = false,
            children = mutableListOf(childLeaf)
        )
        val tree = CursesTreeViewNativeImpl()
        var selectedNode: TreeNode<*>? = null
        var dblNode: TreeNode<*>? = null
        var ctxNode: TreeNode<*>? = null
        tree.setOnNodeSelected { selectedNode = it }
        tree.setOnNodeDoubleClicked { dblNode = it }
        tree.setOnNodeContextMenu { n, _, _ -> ctxNode = n }
        tree.setRootNodes(listOf(rootTree))
        tree.setSelectedNodeId("root")
        tree.nativeWidget.cellX = 0; tree.nativeWidget.cellY = 0; tree.nativeWidget.cellW = 24; tree.nativeWidget.cellH = 2
        tree.nativeWidget.onKeyEvent?.invoke(CursesInputEvent.Key("ArrowRight")) // expand
        expect(rootTree.isExpanded).toBe(true)
        tree.nativeWidget.onKeyEvent?.invoke(CursesInputEvent.Key("ArrowDown")) // select leaf
        expect(selectedNode?.id).toBe("leaf")
        tree.nativeWidget.onMouseEvent?.invoke(CursesInputEvent.Mouse(1, 0, 2, CursesInputEvent.MouseAction.PRESS), 1, 0)
        expect(ctxNode?.id).toBe("root")
        tree.nativeWidget.onKeyEvent?.invoke(CursesInputEvent.Key("Enter"))
        expect(dblNode?.id).toBe("root")
        tree.nativeWidget.onKeyEvent?.invoke(CursesInputEvent.Key("ArrowLeft")) // collapse
        buf.clear()
        tree.nativeWidget.paintTree(buf)
        expect(buf.dumpText().contains("Root")).toBe(true)
    }

    it("cursesMenuScrollPopoverDockMarkdownNavbarStyledAndAppCoverBranches") {
        val buf = CursesScreenBuffer(50, 16)

        // Menu + MenuBar
        val menuBar = CursesMenuBarNativeImpl()
        val fileMenu = CursesMenuNativeImpl().apply {
            setLabel("File")
            setIcon("file.svg")
        }
        expect(fileMenu.getLabel()).toBe("File")
        expect(fileMenu.getIcon()).toBe("file.svg")
        var itemRuns = 0
        fileMenu.addChildNative(CursesMenuItemNativeImpl().apply { setLabel("New"); setOnClick { itemRuns++ } })
        fileMenu.addChildNative(CursesMenuItemNativeImpl().apply { setLabel("Quit") })
        menuBar.addChildNative(fileMenu)
        menuBar.nativeWidget.cellX = 0; menuBar.nativeWidget.cellY = 0; menuBar.nativeWidget.cellW = 40; menuBar.nativeWidget.cellH = 1
        menuBar.nativeWidget.onKeyEvent?.invoke(CursesInputEvent.Key("Enter")) // open File
        menuBar.nativeWidget.onKeyEvent?.invoke(CursesInputEvent.Key("ArrowRight"))
        menuBar.nativeWidget.onKeyEvent?.invoke(CursesInputEvent.Key("ArrowLeft"))
        fileMenu.nativeWidget.onKeyEvent?.invoke(CursesInputEvent.Key("ArrowDown"))
        fileMenu.nativeWidget.onKeyEvent?.invoke(CursesInputEvent.Key("ArrowUp"))
        fileMenu.nativeWidget.onKeyEvent?.invoke(CursesInputEvent.Key("Enter"))
        expect(itemRuns).toBe(1)
        menuBar.nativeWidget.onMouseEvent?.invoke(CursesInputEvent.Mouse(2, 0, 0, CursesInputEvent.MouseAction.PRESS), 2, 0)
        buf.clear()
        menuBar.nativeWidget.paintTree(buf)
        expect(buf.dumpText().contains("File")).toBe(true)
        menuBar.nativeWidget.onKeyEvent?.invoke(CursesInputEvent.Key("Escape"))

        // ScrollView
        val sv = CursesScrollViewNativeImpl("scroll")
        sv.nativeWidget.cellX = 0; sv.nativeWidget.cellY = 0; sv.nativeWidget.cellW = 20; sv.nativeWidget.cellH = 4
        sv.nativeWidget.scrollHeight = 12
        sv.nativeWidget.onKeyEvent?.invoke(CursesInputEvent.Key("PageDown"))
        expect(sv.getScrollY() > 0).toBe(true)
        sv.nativeWidget.onKeyEvent?.invoke(CursesInputEvent.Key("Home"))
        expect(sv.getScrollY()).toBe(0)
        sv.scrollToBottom()
        expect(sv.getScrollY()).toBe(8)
        buf.clear()
        sv.nativeWidget.paintTree(buf)
        expect(buf.dumpText().contains("\u25B2")).toBe(true)

        // Popover
        val anchor = CursesTextNativeImpl().apply {
            nativeWidget.cellX = 2; nativeWidget.cellY = 1; nativeWidget.cellW = 10; nativeWidget.cellH = 1
        }
        val pop = CursesPopoverNativeImpl()
        pop.setTitle("Help")
        pop.setPlacement(Placement.BOTTOM)
        pop.showAnchored(anchor, 1, 0)
        buf.clear()
        pop.nativeWidget.paintTree(buf)
        expect(buf.dumpText().contains("Help")).toBe(true)
        expect(pop.nativeWidget.onKeyEvent?.invoke(CursesInputEvent.Key("Escape"))).toBe(true)
        expect(pop.isVisible()).toBe(false)

        // DockGroup + DockWindow
        val group = CursesDockGroupNativeImpl()
        val p1 = CursesDockPanelNativeImpl().apply { setTitle("Code") }
        val p2 = CursesDockPanelNativeImpl().apply { setTitle("Output") }
        group.addChildNative(p1)
        group.addChildNative(p2)
        group.setGroupMode(DockGroupMode.TABS)
        expect(group.getGroupMode()).toBe(DockGroupMode.TABS)
        group.nativeWidget.onKeyEvent?.invoke(CursesInputEvent.Key("ArrowRight"))
        expect(group.getActivePanelIndex()).toBe(1)
        group.nativeWidget.onKeyEvent?.invoke(CursesInputEvent.Key("ArrowLeft"))
        expect(group.getActivePanelIndex()).toBe(0)
        group.nativeWidget.cellX = 0; group.nativeWidget.cellY = 0; group.nativeWidget.cellW = 30; group.nativeWidget.cellH = 6
        buf.clear()
        group.nativeWidget.paintTree(buf)
        expect(buf.dumpText().contains("[Code]")).toBe(true)

        val dockWin = CursesDockWindowNativeImpl()
        var dockClosed = 0
        dockWin.setTitle("Float")
        dockWin.setWindowBounds(Rect(0, 0, 24, 6))
        dockWin.attachToOwnerWindow(null)
        dockWin.setOnDockWindowCloseRequested { dockClosed++ }
        dockWin.showDockWindow()
        dockWin.bringToFront()
        dockWin.nativeWidget.cellX = 0; dockWin.nativeWidget.cellY = 0; dockWin.nativeWidget.cellW = 24; dockWin.nativeWidget.cellH = 6
        buf.clear()
        dockWin.nativeWidget.paintTree(buf)
        expect(buf.dumpText().contains("Float")).toBe(true)
        dockWin.nativeWidget.onKeyEvent?.invoke(CursesInputEvent.Key("Escape"))
        expect(dockClosed).toBe(1)
        dockWin.hideDockWindow()

        // MarkdownView + StyledComponent + Navbar + Application
        val md = CursesMarkdownViewNativeImpl()
        md.setMarkdown("# Title\n- Bullet\n> Quote\nPlain")
        expect(md.getMarkdown().contains("Bullet")).toBe(true)
        md.nativeWidget.cellX = 0; md.nativeWidget.cellY = 0; md.nativeWidget.cellW = 30; md.nativeWidget.cellH = 5
        buf.clear()
        md.nativeWidget.paintTree(buf)
        expect(buf.dumpText().contains("Title")).toBe(true)
        expect(buf.dumpText().contains("\u2022 Bullet")).toBe(true)

        val sc = CursesStyledComponentNativeImpl("card").apply {
            setStyledVisuals(StyledVisualSpec(textColor = RgbaColor.WHITE, borderWidthPx = 1f))
            setHoverVisuals(StyledVisualSpec())
            setFocusVisuals(StyledVisualSpec())
            setActiveVisuals(StyledVisualSpec())
            setDisabledVisuals(StyledVisualSpec())
        }
        expect(sc.getHoverVisuals()).toBeNotNull()
        expect(sc.getFocusVisuals()).toBeNotNull()
        expect(sc.getActiveVisuals()).toBeNotNull()
        expect(sc.getDisabledVisuals()).toBeNotNull()
        sc.nativeWidget.cellX = 0; sc.nativeWidget.cellY = 6; sc.nativeWidget.cellW = 10; sc.nativeWidget.cellH = 3
        sc.nativeWidget.paintTree(buf)

        val navbar = CursesNavbarNativeImpl().apply {
            setBrandTitle("Studio")
            setBrandIcon("studio.svg")
            setShowBrand(true)
        }
        expect(navbar.getBrandTitle()).toBe("Studio")
        expect(navbar.getBrandIcon()).toBe("studio.svg")
        expect(navbar.getShowBrand()).toBe(true)
        navbar.nativeWidget.cellX = 0; navbar.nativeWidget.cellY = 10; navbar.nativeWidget.cellW = 30; navbar.nativeWidget.cellH = 1
        navbar.nativeWidget.paintTree(buf)
        expect(buf.dumpText().contains("Studio")).toBe(true)

        val app = CursesApplicationNativeImpl()
        app.setThemeMode(ThemeMode.LIGHT)
        expect(app.getThemeMode()).toBe(ThemeMode.LIGHT)
        app.setThemeColor("#112233")
        expect(app.getThemeColor()).toBe("#112233")
        app.setThemeConfig(ThemeConfig.DEFAULT)
        expect(app.getThemeConfig()).toBe(ThemeConfig.DEFAULT)
        val sheet = object : PrecompiledStyleSheet {
            override val name: String = "Tui"
            override val styleSheet: CssStyleSheet = CssStyleSheet()
            override val rawCss: String = ""
        }
        app.addStyleSheet(sheet)
        app.removeStyleSheet(sheet)
        var offlineObserved: Boolean? = null
        app.setOnOfflineChanged { offlineObserved = it }
        app.setSimulatedOffline(true)
        expect(app.isOffline()).toBe(true)
        expect(offlineObserved).toBe(true)
        var started = false
        app.runEventLoop { started = true }
        expect(started && app.isEventLoopActive).toBe(true)
        app.exitApplication(42)
        expect(app.lastExitCode).toBe(42)
        app.dispose()
        expect(app.isDisposed).toBe(true)
    }

    it("cursesWindowAndSelectCoverChromeStatesEventsAndPopupSelection") {
        val buf = CursesScreenBuffer(50, 18)

        // CursesSelectNativeImpl
        val select = CursesSelectNativeImpl()
        var selectedOpt: String? = null
        select.setOnSelectionChanged { selectedOpt = it }
        select.setOptions(listOf("a" to "Alpha", "b" to "Beta", "c" to "Gamma"))
        select.setSelectedValue("a")
        expect(select.getSelectedValue()).toBe("a")
        select.nativeWidget.cellX = 1; select.nativeWidget.cellY = 1; select.nativeWidget.cellW = 16; select.nativeWidget.cellH = 8
        select.nativeWidget.onKeyEvent?.invoke(CursesInputEvent.Key("ArrowDown")) // closed quick step -> Beta
        expect(selectedOpt).toBe("b")
        select.nativeWidget.onKeyEvent?.invoke(CursesInputEvent.Key("Enter")) // open popup
        select.nativeWidget.onKeyEvent?.invoke(CursesInputEvent.Key("ArrowDown")) // highlight Gamma
        buf.clear()
        select.nativeWidget.paintTree(buf)
        expect(buf.dumpText().contains("Gamma")).toBe(true)
        select.nativeWidget.onKeyEvent?.invoke(CursesInputEvent.Key("Enter")) // confirm Gamma
        expect(select.getSelectedValue()).toBe("c")
        select.nativeWidget.onMouseEvent?.invoke(CursesInputEvent.Mouse(1, 1, 0, CursesInputEvent.MouseAction.PRESS), 0, 0) // open
        select.nativeWidget.onMouseEvent?.invoke(CursesInputEvent.Mouse(1, 3, 0, CursesInputEvent.MouseAction.PRESS), 1, 2) // click Alpha
        expect(select.getSelectedValue()).toBe("a")
        select.nativeWidget.onMouseEvent?.invoke(CursesInputEvent.Mouse(1, 1, 0, CursesInputEvent.MouseAction.PRESS), 0, 0) // open again
        select.nativeWidget.onKeyEvent?.invoke(CursesInputEvent.Key("Escape")) // cancel
        select.dispose()

        // CursesWindowNativeImpl
        CursesLauncher.resetRuntimeState()
        val win = CursesWindowNativeImpl()
        var resizeCount = 0
        var lastState: WindowState? = null
        var movedTo: Point? = null
        win.setOnWindowResize { resizeCount++ }
        win.setOnWindowStateChanged { lastState = it }
        win.setOnWindowMoved { x, y -> movedTo = Point(x.toFloat(), y.toFloat()) }
        win.setTitle("Terminal App")
        expect(win.getTitle()).toBe("Terminal App")
        win.setWindowIcon("app.png")
        win.setWindowSize(Size(48, 16))
        expect(win.getWindowSize()).toEqual(Size(48, 16))
        win.setWindowPosition(3, 2)
        expect(win.hasExplicitWindowPosition()).toBe(true)
        expect(movedTo).toEqual(Point(3f, 2f))
        win.setMinWindowSize(Size(20, 8))
        expect(win.getMinWindowSize()).toEqual(Size(20, 8))
        win.setAlwaysOnTop(true)
        expect(win.isAlwaysOnTop()).toBe(true)
        win.setAspectRatio(2.0)
        expect(win.getAspectRatio()).toBe(2.0)
        win.setWindowState(WindowState.MAXIMIZED)
        expect(lastState).toBe(WindowState.MAXIMIZED)
        expect(win.getWindowState()).toBe(WindowState.MAXIMIZED)

        val childText = CursesTextNativeImpl().apply { setText("Main") }
        win.addChildNative(childText)
        win.setMenuBarNative(CursesMenuBarNativeImpl())
        win.setNavBarNative(CursesNavbarNativeImpl().apply { setBrandTitle("Nav") })
        win.setUndecorated(false)
        expect(win.isUndecorated()).toBe(false)
        expect(win.getTitleCapabilities().isSupported).toBe(true)

        win.showWindow()
        win.nativeWidget.cellX = 0; win.nativeWidget.cellY = 0; win.nativeWidget.cellW = 48; win.nativeWidget.cellH = 16
        buf.clear()
        win.nativeWidget.paintTree(buf)
        expect(buf.dumpText().contains("Terminal App")).toBe(true)

        win.setFullscreenElement(childText, DisplayCutoutMode.DEFAULT)
        expect(win.isFullscreen()).toBe(true)
        expect(win.getFullscreenElement()).toBe(childText)
        buf.clear()
        win.nativeWidget.paintTree(buf)
        win.setFullscreenElement(null, DisplayCutoutMode.DEFAULT)
        expect(resizeCount >= 1).toBe(true)
        win.closeWindow()
        win.dispose()
        CursesLauncher.resetRuntimeState()
    }
}
