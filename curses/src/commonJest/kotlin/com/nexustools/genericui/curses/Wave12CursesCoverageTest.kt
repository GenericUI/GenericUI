package com.nexustools.genericui.curses

import com.nexustools.genericui.component.dialog.FileBrowserCallback
import com.nexustools.genericui.component.dialog.FileBrowserRequest
import com.nexustools.genericui.component.dialog.FileTypeFilter
import com.nexustools.genericui.component.dialog.SelectedFile
import com.nexustools.genericui.component.dock.ToolPaletteItem
import com.nexustools.genericui.component.layout.Container
import com.nexustools.genericui.component.lazy.TreeNode
import com.nexustools.genericui.component.shell.Application
import com.nexustools.genericui.component.surface.styled.StyledComponent
import com.nexustools.genericui.core.AbstractComponent
import com.nexustools.genericui.core.GenericUI
import com.nexustools.genericui.core.GenericUiAppDescriptor
import com.nexustools.genericui.core.NativeFactory
import com.nexustools.genericui.core.NativeImpl
import com.nexustools.genericui.curses.core.CursesFocusManager
import com.nexustools.genericui.curses.core.CursesLauncher
import com.nexustools.genericui.curses.core.CursesLayoutController
import com.nexustools.genericui.curses.core.CursesNativeFactory
import com.nexustools.genericui.curses.core.CursesNativeImplHooks
import com.nexustools.genericui.curses.core.CursesNetworkMonitorNativeImpl
import com.nexustools.genericui.curses.core.CursesPermissionManagerNativeImpl
import com.nexustools.genericui.curses.core.CursesSurfaceRenderHooks
import com.nexustools.genericui.curses.core.CursesWidgetHandle
import com.nexustools.genericui.curses.impl.CursesApplicationNativeImpl
import com.nexustools.genericui.curses.impl.CursesBookContainerNativeImpl
import com.nexustools.genericui.curses.impl.CursesBottomNavigationBarNativeImpl
import com.nexustools.genericui.curses.impl.CursesContainerNativeImpl
import com.nexustools.genericui.curses.impl.CursesContextMenuNativeImpl
import com.nexustools.genericui.curses.impl.CursesDialogWindowNativeImpl
import com.nexustools.genericui.curses.impl.CursesDockGroupNativeImpl
import com.nexustools.genericui.curses.impl.CursesDockPanelNativeImpl
import com.nexustools.genericui.curses.impl.CursesDockWindowNativeImpl
import com.nexustools.genericui.curses.impl.CursesDropdownNativeImpl
import com.nexustools.genericui.curses.impl.CursesFileBrowserDialogNativeImpl
import com.nexustools.genericui.curses.impl.CursesImageNativeImpl
import com.nexustools.genericui.curses.impl.CursesImplInstaller
import com.nexustools.genericui.curses.impl.CursesLazyListNativeImpl
import com.nexustools.genericui.curses.impl.CursesMarkdownViewNativeImpl
import com.nexustools.genericui.curses.impl.CursesMenuItemNativeImpl
import com.nexustools.genericui.curses.impl.CursesMenuNativeImpl
import com.nexustools.genericui.curses.impl.CursesPopoverNativeImpl
import com.nexustools.genericui.curses.impl.CursesProgressBarNativeImpl
import com.nexustools.genericui.curses.impl.CursesRangeSliderNativeImpl
import com.nexustools.genericui.curses.impl.CursesScrollViewNativeImpl
import com.nexustools.genericui.curses.impl.CursesSelectNativeImpl
import com.nexustools.genericui.curses.impl.CursesStyledComponentNativeImpl
import com.nexustools.genericui.curses.impl.CursesStyledContainerNativeImpl
import com.nexustools.genericui.curses.impl.CursesTableNativeImpl
import com.nexustools.genericui.curses.impl.CursesTextInputNativeImpl
import com.nexustools.genericui.curses.impl.CursesTextNativeImpl
import com.nexustools.genericui.curses.impl.CursesToolPaletteNativeImpl
import com.nexustools.genericui.curses.impl.CursesTreeViewNativeImpl
import com.nexustools.genericui.curses.surface.CursesPixelSurfaceRenderer
import com.nexustools.genericui.curses.terminal.CursesCell
import com.nexustools.genericui.curses.terminal.CursesColorDepth
import com.nexustools.genericui.curses.terminal.CursesColorQuantizer
import com.nexustools.genericui.curses.terminal.CursesDiffRenderer
import com.nexustools.genericui.curses.terminal.CursesHeadlessTerminalDriver
import com.nexustools.genericui.curses.terminal.CursesInputEvent
import com.nexustools.genericui.curses.terminal.CursesInputParser
import com.nexustools.genericui.curses.terminal.CursesScreenBuffer
import com.nexustools.genericui.curses.terminal.CursesTerminalDriver
import com.nexustools.genericui.enums.dialog.FileBrowserMode
import com.nexustools.genericui.event.KeyShortcut
import com.nexustools.genericui.image.ImageBuffer
import com.nexustools.genericui.image.PixelFormat
import com.nexustools.genericui.permission.PermissionId
import com.nexustools.genericui.style.color.RgbaColor
import com.nexustools.genericui.style.css.StyledVisualSpec
import com.nexustools.genericui.system.surface.SystemInteractiveSurfaceSpec
import com.nexustools.knode.jest.dsl.JestSuite
import com.nexustools.knode.jest.dsl.JestSuiteNode
import com.nexustools.knode.jest.dsl.expect
import com.nexustools.knode.jest.dsl.jestSuite

private class W12CursesDriverStub : CursesTerminalDriver {
    var closed = false
    override fun terminalSize(): Pair<Int, Int> = 40 to 12
    override fun enableRawMode() {}
    override fun restoreMode() {}
    override fun enterAlternateScreen() {}
    override fun exitAlternateScreen() {}
    override fun enableMouseTracking() {}
    override fun disableMouseTracking() {}
    override fun writeAnsi(ansi: String) {}
    override fun pollInput(timeoutMs: Int): List<CursesInputEvent> = emptyList()
    override fun close() {
        super.close()
        closed = true
    }
}

private class W12DummyExtensionComponent : AbstractComponent("w12ext", "w12ext") {
    override fun createNativeImpl(factory: NativeFactory): NativeImpl<*> =
        throw UnsupportedOperationException("unused")
}

@JestSuite
val wave12CursesCoverageSuite: JestSuiteNode = jestSuite("Wave12CursesCoverageTest") {

    afterEach {
        CursesLauncher.resetRuntimeState()
        CursesLauncher.activeDriver = null
        GenericUI.resetForTests()
    }

    it("covers CursesLauncher prepare, launch, launchHeadless, stepFrame, runLoop defaults, and mouse dispatch", timeoutMs = 15_000L) {
        CursesImplInstaller.ensureInstalled()
        CursesLauncher.resetRuntimeState()
        CursesLauncher.activeDriver = null
        CursesLauncher.headlessMode = true

        val desc = GenericUiAppDescriptor(
            windowTitle = "W12",
            applicationFactory = { Application(initialContent = Container(), title = "W12") }
        )
        val prepApp = CursesLauncher.prepare(descriptor = desc)
        expect(CursesLauncher.activeDriver).toBeNotNull()
        prepApp.dispose()
        CursesLauncher.activeDriver = null

        val launchedApp = CursesLauncher.launch(descriptor = desc)
        expect(CursesLauncher.activeDriver).toBeNotNull()
        launchedApp.dispose()
        CursesLauncher.activeDriver = null

        val (headlessApp, headlessDriver) = CursesLauncher.launchHeadless(descriptor = desc)
        expect(CursesLauncher.activeDriver === headlessDriver).toBe(true)

        // Dispatch mouse event handled by child widget in CursesLauncher.dispatchInputEvent
        val root = CursesWidgetHandle("window")
        root.cellX = 0
        root.cellY = 0
        root.cellW = 40
        root.cellH = 12
        var mouseHits = 0
        val btnWidget = CursesWidgetHandle("button").apply {
            cellX = 2
            cellY = 2
            cellW = 10
            cellH = 1
            onMouseEvent = { _, _, _ ->
                mouseHits++
                CursesLauncher.requestExit()
                true
            }
        }
        root.addChild(btnWidget)
        CursesLauncher.activeRootHandle = root
        headlessDriver.enqueueInput(CursesInputEvent.Mouse(3, 2, 0, CursesInputEvent.MouseAction.PRESS))
        CursesLauncher.runLoop(driver = headlessDriver)
        expect(mouseHits).toEqual(1)
        expect(CursesLauncher.exitRequested).toBe(true)

        val buf = CursesScreenBuffer(40, 12)
        val diff = CursesLauncher.stepFrame(headlessDriver, buf)
        expect(diff).toBeNotNull()
        headlessApp.dispose()

        // CursesTerminalDriver default colorDepth + close
        val stubDriver = W12CursesDriverStub()
        expect(stubDriver.colorDepth).toEqual(CursesColorDepth.TRUECOLOR)
        stubDriver.close()
        expect(stubDriver.closed).toBe(true)
    }

    it("covers CursesRangeSlider, CursesDropdown, CursesStyledContainer, CursesMenuItem, CursesProgressBar, CursesImage, CursesToolPalette, and CursesStyledComponent", timeoutMs = 15_000L) {
        CursesImplInstaller.ensureInstalled()
        val buf = CursesScreenBuffer(40, 12)

        // 1. CursesRangeSliderNativeImpl
        val slider = CursesRangeSliderNativeImpl()
        var lastSliderVal = -1.0
        slider.setOnValueChanged { lastSliderVal = it }
        expect(slider.nativeWidget.onMeasurePreferredSize?.invoke(30, 1)?.width).toEqual(20)
        slider.setRange(0.0, 100.0, 0.0) // step <= 0 branch
        slider.setValue(50.0)
        expect(slider.nativeWidget.onKeyEvent?.invoke(CursesInputEvent.Key("ArrowLeft"))).toBe(true)
        expect(slider.nativeWidget.onKeyEvent?.invoke(CursesInputEvent.Key("Unknown"))).toBe(false)
        expect(slider.nativeWidget.onMouseEvent?.invoke(CursesInputEvent.Mouse(0, 0, 0, CursesInputEvent.MouseAction.RELEASE), 0, 0)).toBe(false)
        slider.nativeWidget.isEnabled = false
        expect(slider.nativeWidget.onKeyEvent?.invoke(CursesInputEvent.Key("ArrowRight"))).toBe(false)
        expect(lastSliderVal).toBeGreaterThan(-1.0)
        slider.dispose()

        // 2. CursesDropdownNativeImpl
        val dd = CursesDropdownNativeImpl()
        dd.setLabel("Pick")
        dd.setItems(listOf("a" to "Alpha", "b" to "Beta"))
        expect(dd.nativeWidget.onMeasurePreferredSize?.invoke(30, 1)?.width).toEqual(10)
        expect(dd.nativeWidget.onKeyEvent?.invoke(CursesInputEvent.Key("ArrowDown"))).toBe(false)
        expect(dd.nativeWidget.onKeyEvent?.invoke(CursesInputEvent.Key("ArrowUp"))).toBe(false)
        expect(dd.nativeWidget.onKeyEvent?.invoke(CursesInputEvent.Key("Escape"))).toBe(false)
        expect(dd.nativeWidget.onKeyEvent?.invoke(CursesInputEvent.Key("Tab"))).toBe(false)
        expect(dd.nativeWidget.onMouseEvent?.invoke(CursesInputEvent.Mouse(0, 0, 0, CursesInputEvent.MouseAction.RELEASE), 0, 0)).toBe(false)
        expect(dd.nativeWidget.onMouseEvent?.invoke(CursesInputEvent.Mouse(0, 5, 0, CursesInputEvent.MouseAction.PRESS), 0, 5)).toBe(false)
        dd.nativeWidget.isEnabled = false
        expect(dd.nativeWidget.onKeyEvent?.invoke(CursesInputEvent.Key("Enter"))).toBe(false)
        dd.dispose()

        // 3. CursesStyledContainerNativeImpl
        val sCont = CursesStyledContainerNativeImpl()
        val vis = StyledVisualSpec(backgroundColor = RgbaColor(10, 20, 30, 255))
        sCont.setStyledVisuals(vis)
        expect(sCont.getStyledVisuals()).toEqual(vis)
        sCont.nativeWidget.onPaint?.invoke(buf, 0, 0, 10, 4, false)
        sCont.dispose()

        // 4. CursesMenuItemNativeImpl
        val mi = CursesMenuItemNativeImpl()
        mi.setLabel("Save")
        mi.setIcon("S")
        mi.setShortcut(KeyShortcut(key = "S", ctrlOrCmd = true))
        expect(mi.getLabel()).toEqual("Save")
        expect(mi.getIcon()).toEqual("S")
        expect(mi.getShortcut()).toBeNotNull()
        expect(mi.nativeWidget.onMeasurePreferredSize?.invoke(40, 1)?.height).toEqual(1)
        expect(mi.nativeWidget.onKeyEvent?.invoke(CursesInputEvent.Key("Escape"))).toBe(false)
        expect(mi.nativeWidget.onMouseEvent?.invoke(CursesInputEvent.Mouse(0, 0, 0, CursesInputEvent.MouseAction.RELEASE), 0, 0)).toBe(false)
        mi.dispose()

        // 5. CursesProgressBarNativeImpl (indeterminate/busy pulse)
        val pb = CursesProgressBarNativeImpl()
        expect(pb.nativeWidget.onMeasurePreferredSize?.invoke(30, 1)?.width).toEqual(20)
        pb.setIndeterminate(true)
        pb.nativeWidget.onPaint?.invoke(buf, 0, 0, 16, 1, false)
        pb.dispose()

        // 6. CursesImageNativeImpl & CursesStyledComponentNativeImpl + CursesPixelSurfaceRenderer
        val img = CursesImageNativeImpl()
        val sc = CursesStyledComponentNativeImpl()
        val pixels = ByteArray(4 * 4 * 4) { 255.toByte() }
        img.setImageBuffer(ImageBuffer(4, 4, PixelFormat.RGBA_8888, bytes = pixels))
        val surfaceSpec = SystemInteractiveSurfaceSpec(
            surfaceWidth = { 4 },
            surfaceHeight = { 4 },
            swapCount = { 1L },
            captureRgba = { pixels },
            paintOpaqueBackdrop = true
        )
        sc.nativeWidget.runtimeAttributes["systemInteractiveSurfaceSpec"] = surfaceSpec
        val prevHook = CursesSurfaceRenderHooks.renderInteractiveSurface
        CursesSurfaceRenderHooks.renderInteractiveSurface = { b, x, y, w, h, spec, post ->
            CursesPixelSurfaceRenderer.renderSpec(b, x, y, w, h, spec, onPostSurfaceRender = post)
        }
        try {
            img.nativeWidget.onPaint?.invoke(buf, 0, 0, 10, 4, false)
            sc.nativeWidget.onPaint?.invoke(buf, 0, 0, 10, 4, false)
        } finally {
            CursesSurfaceRenderHooks.renderInteractiveSurface = prevHook
        }
        img.setImageBuffer(null)
        img.setFallbackText(null)
        img.setSourceUrl(null)
        img.nativeWidget.onPaint?.invoke(buf, 0, 0, 10, 4, false)
        img.dispose()
        sc.dispose()

        // 7. CursesToolPaletteNativeImpl
        val tp = CursesToolPaletteNativeImpl()
        expect(tp.nativeWidget.onMeasurePreferredSize?.invoke(30, 4)?.width).toEqual(20)
        expect(tp.nativeWidget.onKeyEvent?.invoke(CursesInputEvent.Key("ArrowRight"))).toBe(false)
        expect(tp.nativeWidget.onMouseEvent?.invoke(CursesInputEvent.Mouse(0, 0, 0, CursesInputEvent.MouseAction.PRESS), 0, 0)).toBe(false)
        tp.setTools(listOf(ToolPaletteItem("pen", "Pen", "P")), activeToolId = "pen")
        tp.nativeWidget.cellW = 20
        expect(tp.nativeWidget.onKeyEvent?.invoke(CursesInputEvent.Key("Tab"))).toBe(false)
        expect(tp.nativeWidget.onMouseEvent?.invoke(CursesInputEvent.Mouse(0, 5, 0, CursesInputEvent.MouseAction.PRESS), 0, 5)).toBe(false)
        tp.dispose()
    }

    it("covers CursesCell, CursesColorQuantizer, CursesInputParser, CursesFocusManager, CursesWidgetHandle, CursesNativeFactory, CursesLayoutController, CursesNetworkMonitor, and remaining widget false-paths", timeoutMs = 15_000L) {
        CursesImplInstaller.ensureInstalled()
        val buf = CursesScreenBuffer(30, 10)

        // CursesCell reset & hasSameStyle
        val c1 = CursesCell(char = "X", fg = 1, bg = 2, bold = true)
        val c2 = CursesCell(char = "Y", fg = 1, bg = 2, bold = true)
        expect(c1.hasSameStyle(c2)).toBe(true)
        c1.reset(bgColor = 5)
        expect(c1.char).toEqual(" ")
        expect(c1.bg).toEqual(5)

        // CursesColorQuantizer negative fg/bg
        val sgr = StringBuilder()
        CursesColorQuantizer.appendForegroundSgr(sgr, -1, CursesColorDepth.TRUECOLOR)
        sgr.append(';')
        CursesColorQuantizer.appendBackgroundSgr(sgr, -1, CursesColorDepth.TRUECOLOR)
        expect(sgr.toString()).toEqual("39;49")

        // CursesInputParser edge branches (incomplete CSI, incomplete SS3, unknown CSI final, digit key)
        val inputParser = CursesInputParser()
        val parsedIncompleteCsi = inputParser.feedString("\u001B[1;2")
        expect(parsedIncompleteCsi.isEmpty()).toBe(true)
        inputParser.clear()
        val parsedIncompleteSs3 = inputParser.feedString("\u001BO")
        expect(parsedIncompleteSs3.isEmpty()).toBe(true)
        inputParser.clear()
        val parsedUnknownCsi = inputParser.feedString("\u001B[99z")
        expect(parsedUnknownCsi.isEmpty()).toBe(true)
        inputParser.clear()
        val parsedDigit = inputParser.feedString("7")
        expect((parsedDigit.first() as CursesInputEvent.Key).code).toEqual("Digit7")

        // CursesFocusManager empty root & dx=0, dy=0
        val fm = CursesFocusManager()
        val emptyRoot = CursesWidgetHandle("div")
        expect(fm.focusNext(emptyRoot)).toBeNull()
        expect(fm.focusPrevious(emptyRoot)).toBeNull()
        val focusableChild = CursesWidgetHandle("button").apply { isFocusable = true }
        val otherChild = CursesWidgetHandle("button").apply { isFocusable = true }
        emptyRoot.addChild(focusableChild)
        emptyRoot.addChild(otherChild)
        fm.focus(focusableChild)
        expect(fm.focusDirectional(emptyRoot, 0, 0)).toBeNull()

        // CursesWidgetHandle paintSelfOrDefault with bgColorRgb >= 0 & CursesDiffRenderer default arg
        val paintHandle = CursesWidgetHandle("div").apply {
            cellX = 0; cellY = 0; cellW = 4; cellH = 2; bgColorRgb = 0x112233
        }
        paintHandle.paintTree(buf)
        val diffRenderer = CursesDiffRenderer(CursesColorDepth.TRUECOLOR)
        expect(diffRenderer.renderDiff(buf).isNotEmpty()).toBe(true)

        // CursesLayoutController window + default tag preferred size
        val lc = CursesLayoutController()
        val winHandle = CursesWidgetHandle("window")
        val customHandle = CursesWidgetHandle("w12-unknown-tag")
        winHandle.addChild(customHandle)
        lc.layout(winHandle, 40, 12)
        expect(winHandle.cellW).toEqual(40)
        expect(customHandle.cellW).toEqual(38)

        // CursesNativeFactory createExtensionNativeImpl + requireHook error path
        val factory = CursesNativeFactory()
        expect(factory.createExtensionNativeImpl(W12DummyExtensionComponent())).toBeNull()
        val savedEnsure = CursesNativeImplHooks.ensureInstalled
        val savedTextHook = CursesNativeImplHooks.createText
        var threwIllegal = false
        try {
            CursesNativeImplHooks.ensureInstalled = null
            CursesNativeImplHooks.createText = null
            factory.createText("span", "")
        } catch (_: IllegalStateException) {
            threwIllegal = true
        } finally {
            CursesNativeImplHooks.ensureInstalled = savedEnsure
            CursesNativeImplHooks.createText = savedTextHook
        }
        expect(threwIllegal).toBe(true)

        // CursesNetworkMonitorNativeImpl clear listener + queryHostInterfacesOnline false probe
        val netMon = CursesNetworkMonitorNativeImpl(pollIntervalMs = 100L)
        netMon.setOnConnectivityChanged {}
        netMon.setOnConnectivityChanged(null)
        netMon.dispose()

        // Remaining widget 1-3 missed lines
        val appNative = CursesApplicationNativeImpl()
        val menuNative = CursesMenuNativeImpl()
        appNative.setSystemApplicationMenu(menuNative, "App")
        expect(appNative.isDisposed).toBe(false)
        expect(menuNative.nativeWidget.onKeyEvent?.invoke(CursesInputEvent.Key("Tab"))).toBe(false)
        menuNative.dispose()
        appNative.dispose()

        val textNative = CursesTextNativeImpl()
        textNative.setText("a\n\nb")
        textNative.nativeWidget.onPaint?.invoke(buf, 0, 0, 10, 4, false)
        expect(textNative.getText()).toEqual("a\n\nb")
        expect(textNative.getMaxLines()).toBeNull()
        textNative.dispose()

        val md = CursesMarkdownViewNativeImpl()
        md.setMarkdown("# Hi\nBody")
        expect(md.nativeWidget.onMeasurePreferredSize?.invoke(30, 5)?.height).toEqual(2)
        md.dispose()

        val containerNative = CursesContainerNativeImpl()
        containerNative.nativeWidget.bgColorRgb = 0x141E28
        containerNative.nativeWidget.onPaint?.invoke(buf, 0, 0, 6, 2, false)
        containerNative.dispose()

        val fb = CursesFileBrowserDialogNativeImpl()
        fb.showFileBrowser(
            null,
            FileBrowserRequest(mode = FileBrowserMode.OPEN_SINGLE_FILE, initialDirectory = "/tmp/w12", suggestedFileName = null),
            object : FileBrowserCallback {
                override fun onFilesSelected(files: List<SelectedFile>, selectedFilter: FileTypeFilter?) {}
                override fun onCancelled() {}
            }
        )
        expect(fb.activeRequest).toBeNotNull()
        expect(fb.currentPathInput).toEqual("/tmp/w12")
        fb.dispose()

        val scroll = CursesScrollViewNativeImpl()
        scroll.dispose()
        val book = CursesBookContainerNativeImpl()
        expect(book.lastPrintedDocumentTitle).toBeNull()
        book.dispose()

        val ti = CursesTextInputNativeImpl()
        ti.dispose()

        val pop = CursesPopoverNativeImpl()
        expect(pop.nativeWidget.onKeyEvent?.invoke(CursesInputEvent.Key("Tab"))).toBe(false)
        pop.dispose()

        val tbl = CursesTableNativeImpl()
        expect(tbl.nativeWidget.onKeyEvent?.invoke(CursesInputEvent.Key("Tab"))).toBe(false)
        tbl.dispose()

        val ll = CursesLazyListNativeImpl()
        expect(ll.nativeWidget.onKeyEvent?.invoke(CursesInputEvent.Key("Tab"))).toBe(false)
        expect(ll.nativeWidget.onMouseEvent?.invoke(CursesInputEvent.Mouse(0, 0, 0, CursesInputEvent.MouseAction.PRESS), 0, 0)).toBe(false)
        ll.dispose()

        val bnb = CursesBottomNavigationBarNativeImpl()
        expect(bnb.nativeWidget.onKeyEvent?.invoke(CursesInputEvent.Key("Tab"))).toBe(false)
        bnb.setItems(listOf(Triple("a", "A", null)))
        expect(bnb.nativeWidget.onKeyEvent?.invoke(CursesInputEvent.Key("Tab"))).toBe(false)
        expect(bnb.nativeWidget.onMouseEvent?.invoke(CursesInputEvent.Mouse(0, 0, 0, CursesInputEvent.MouseAction.RELEASE), 0, 0)).toBe(false)
        bnb.dispose()

        val sel = CursesSelectNativeImpl()
        expect(sel.nativeWidget.onMouseEvent?.invoke(CursesInputEvent.Mouse(0, 0, 0, CursesInputEvent.MouseAction.RELEASE), 0, 0)).toBe(false)
        sel.dispose()

        val dg = CursesDockGroupNativeImpl()
        expect(dg.nativeWidget.onKeyEvent?.invoke(CursesInputEvent.Key("Tab"))).toBe(false)
        dg.nativeWidget.addChild(CursesWidgetHandle("panel"))
        expect(dg.nativeWidget.onKeyEvent?.invoke(CursesInputEvent.Key("Tab"))).toBe(false)
        dg.dispose()

        val dp = CursesDockPanelNativeImpl()
        expect(dp.nativeWidget.onMouseEvent).toBeNull()
        expect(dp.nativeWidget.onKeyEvent?.invoke(CursesInputEvent.Key("Tab"))).toBe(false)
        dp.dispose()

        val dw = CursesDialogWindowNativeImpl()
        expect(dw.nativeWidget.onMouseEvent).toBeNull()
        expect(dw.nativeWidget.onKeyEvent?.invoke(CursesInputEvent.Key("Tab"))).toBe(false)
        dw.dispose()

        val dwin = CursesDockWindowNativeImpl()
        expect(dwin.nativeWidget.onMouseEvent).toBeNull()
        expect(dwin.nativeWidget.onKeyEvent?.invoke(CursesInputEvent.Key("Tab"))).toBe(false)
        dwin.dispose()

        val cm = CursesContextMenuNativeImpl()
        expect(cm.nativeWidget.onKeyEvent?.invoke(CursesInputEvent.Key("Tab"))).toBe(false)
        cm.dispose()

        val tv = CursesTreeViewNativeImpl()
        expect(tv.nativeWidget.onKeyEvent?.invoke(CursesInputEvent.Key("ArrowDown"))).toBe(false)
        tv.setRootNodes(listOf(TreeNode("r1", "Root", Unit)))
        expect(tv.nativeWidget.onKeyEvent?.invoke(CursesInputEvent.Key("Tab"))).toBe(false)
        expect(tv.nativeWidget.onMouseEvent?.invoke(CursesInputEvent.Mouse(0, 99, 0, CursesInputEvent.MouseAction.PRESS), 0, 99)).toBe(false)
        expect(tv.nativeWidget.onMouseEvent?.invoke(CursesInputEvent.Mouse(0, 0, 0, CursesInputEvent.MouseAction.RELEASE), 0, 0)).toBe(false)
        tv.dispose()
    }
}
