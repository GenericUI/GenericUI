package com.nexustools.genericui.curses

import com.nexustools.genericui.component.dialog.FileBrowserCallback
import com.nexustools.genericui.component.dialog.FileBrowserRequest
import com.nexustools.genericui.component.dialog.FileTypeFilter
import com.nexustools.genericui.component.dialog.SelectedFile
import com.nexustools.genericui.component.dock.DockHeaderAction
import com.nexustools.genericui.component.tabs.TabIconPlacement
import com.nexustools.genericui.component.tabs.TabPosition
import com.nexustools.genericui.component.tabs.TabBarStyle
import com.nexustools.genericui.curses.impl.CursesBottomNavigationBarNativeImpl
import com.nexustools.genericui.curses.impl.CursesContextMenuNativeImpl
import com.nexustools.genericui.curses.impl.CursesDialogWindowNativeImpl
import com.nexustools.genericui.curses.impl.CursesDockPanelNativeImpl
import com.nexustools.genericui.curses.impl.CursesFileBrowserDialogNativeImpl
import com.nexustools.genericui.curses.impl.CursesMenuItemNativeImpl
import com.nexustools.genericui.curses.impl.CursesTabContainerNativeImpl
import com.nexustools.genericui.curses.impl.CursesTabNativeImpl
import com.nexustools.genericui.curses.impl.CursesTextNativeImpl
import com.nexustools.genericui.curses.impl.CursesWindowNativeImpl
import com.nexustools.genericui.curses.terminal.CursesInputEvent
import com.nexustools.genericui.curses.terminal.CursesScreenBuffer
import com.nexustools.genericui.enums.dialog.DialogPresentationStyle
import com.nexustools.genericui.event.KeyShortcut
import com.nexustools.genericui.window.TitleBar
import com.nexustools.knode.jest.dsl.JestSuite
import com.nexustools.knode.jest.dsl.JestSuiteNode
import com.nexustools.knode.jest.dsl.jestSuite

@JestSuite
val cursesNavigationDialogsAndTabsSuite: JestSuiteNode = jestSuite("CursesNavigationDialogsAndTabsTest") {

    it("dialogWindowAndFileBrowserDialogHandleLifecycleAndPainting") {
        val owner = CursesWindowNativeImpl().apply {
            nativeWidget.cellW = 60
            nativeWidget.cellH = 20
        }
        val dialog = CursesDialogWindowNativeImpl()
        dialog.setTitle("Settings")
        expect(dialog.getTitle()).toBe("Settings")
        dialog.setPresentationStyle(DialogPresentationStyle.SHEET_PULL_DOWN)
        expect(dialog.getPresentationStyle()).toBe(DialogPresentationStyle.SHEET_PULL_DOWN)
        dialog.setModal(false)
        dialog.setFullscreen(true)

        var closedCount = 0
        dialog.setOnDialogClosed { closedCount++ }
        dialog.showDialog(owner)
        expect(dialog.isVisible()).toBe(true)
        expect(dialog.nativeWidget.cellW > 0).toBe(true)

        val buf = CursesScreenBuffer(60, 20)
        buf.clear()
        dialog.nativeWidget.paintTree(buf)
        expect(buf.dumpText().contains("Settings")).toBe(true)

        dialog.setBounds(2, 2, 30, 8)
        expect(dialog.nativeWidget.cellX).toBe(2)
        expect(dialog.nativeWidget.cellW).toBe(30)

        expect(dialog.nativeWidget.onKeyEvent?.invoke(CursesInputEvent.Key("Escape"))).toBe(true)
        expect(closedCount).toBe(1)
        expect(dialog.isVisible()).toBe(false)

        val fileBrowser = CursesFileBrowserDialogNativeImpl()
        var pickedFiles: List<SelectedFile> = emptyList()
        var cancelledCount = 0
        val cb = object : FileBrowserCallback {
            override fun onFilesSelected(files: List<SelectedFile>, selectedFilter: FileTypeFilter?) {
                pickedFiles = files
            }

            override fun onCancelled() {
                cancelledCount++
            }
        }
        fileBrowser.showFileBrowser(
            owner,
            FileBrowserRequest(title = "Export File", initialDirectory = "/work/docs", suggestedFileName = "out.txt"),
            cb
        )
        expect(fileBrowser.currentPathInput).toBe("/work/docs/out.txt")
        buf.clear()
        fileBrowser.paintOverlay(buf, 2, 2, 44, 10)
        expect(buf.dumpText().contains("Export File")).toBe(true)
        expect(buf.dumpText().contains("/work/docs/out.txt")).toBe(true)

        fileBrowser.updatePathInput("/work/docs/final.md")
        fileBrowser.confirmSelection()
        expect(pickedFiles.size).toBe(1)
        expect(pickedFiles[0].name).toBe("final.md")
        expect(pickedFiles[0].pathOrUri).toBe("/work/docs/final.md")

        fileBrowser.showFileBrowser(owner, FileBrowserRequest(title = "Cancel Test"), cb)
        fileBrowser.cancelSelection()
        expect(cancelledCount).toBe(1)
        fileBrowser.dispose()
        expect(fileBrowser.isDisposed).toBe(true)
    }

    it("bottomNavContextMenuAndDockPanelHandleNavigationAndCollapsing") {
        val nav = CursesBottomNavigationBarNativeImpl()
        var navSelected: String? = null
        nav.setItems(
            listOf(
                Triple("home", "Home", null),
                Triple("search", "Search", null),
                Triple("prefs", "Prefs", null)
            )
        )
        nav.setOnItemSelected { navSelected = it }
        nav.setSelectedItemId("home")
        expect(nav.getSelectedItemId()).toBe("home")

        nav.nativeWidget.cellX = 0; nav.nativeWidget.cellY = 0; nav.nativeWidget.cellW = 36; nav.nativeWidget.cellH = 1
        val buf = CursesScreenBuffer(50, 12)
        buf.clear()
        nav.nativeWidget.paintTree(buf)
        expect(buf.dumpText().contains("[Home]")).toBe(true)

        nav.nativeWidget.onKeyEvent?.invoke(CursesInputEvent.Key("ArrowRight"))
        expect(navSelected).toBe("search")
        nav.nativeWidget.onKeyEvent?.invoke(CursesInputEvent.Key("ArrowLeft"))
        expect(navSelected).toBe("home")
        nav.nativeWidget.onMouseEvent?.invoke(CursesInputEvent.Mouse(30, 0, 0, CursesInputEvent.MouseAction.PRESS), 30, 0)
        expect(navSelected).toBe("prefs")

        val menu = CursesContextMenuNativeImpl()
        var itemClicks = 0
        val item1 = CursesMenuItemNativeImpl().apply {
            setLabel("Copy")
            setShortcut(KeyShortcut.parse("Ctrl+C"))
            setOnClick { itemClicks++ }
        }
        val item2 = CursesMenuItemNativeImpl().apply {
            setLabel("Paste")
            setOnClick { itemClicks += 10 }
        }
        menu.addChildNative(item1)
        menu.addChildNative(item2)
        menu.showAt(null, 2, 1)
        buf.clear()
        menu.nativeWidget.cellX = 2; menu.nativeWidget.cellY = 1; menu.nativeWidget.cellW = 24; menu.nativeWidget.cellH = 6
        menu.nativeWidget.paintTree(buf)
        expect(buf.dumpText().contains("Copy")).toBe(true)
        menu.nativeWidget.onKeyEvent?.invoke(CursesInputEvent.Key("ArrowDown"))
        menu.nativeWidget.onKeyEvent?.invoke(CursesInputEvent.Key("Enter"))
        expect(itemClicks).toBe(10)
        expect(menu.isVisible()).toBe(false)

        val panel = CursesDockPanelNativeImpl()
        var collapsedObserved: Boolean? = null
        panel.setTitle("Inspector")
        expect(panel.getTitle()).toBe("Inspector")
        panel.setIcon("inspect.svg")
        panel.setFloating(true)
        expect(panel.isFloating()).toBe(true)
        val actions = listOf(DockHeaderAction(id = "pin", label = "Pin", tooltip = "Pin", onClick = {}))
        panel.setHeaderActions(actions)
        expect(panel.getHeaderActions().size).toBe(1)
        val tb = TitleBar(customTitleBar = true)
        panel.applyTitleBarInstructions(tb)
        expect(panel.getTitleBarInstructions()).toBe(tb)
        panel.setOnCollapsedChanged { collapsedObserved = it }

        panel.nativeWidget.cellX = 0; panel.nativeWidget.cellY = 0; panel.nativeWidget.cellW = 30; panel.nativeWidget.cellH = 5
        buf.clear()
        panel.nativeWidget.paintTree(buf)
        expect(buf.dumpText().contains("[-] Inspector")).toBe(true)

        panel.nativeWidget.onKeyEvent?.invoke(CursesInputEvent.Key("Enter"))
        expect(panel.isCollapsed()).toBe(true)
        expect(collapsedObserved).toBe(true)
        buf.clear()
        panel.nativeWidget.paintTree(buf)
        expect(buf.dumpText().contains("[+] Inspector")).toBe(true)
    }

    it("cursesTabNativeImplIntegratesIconPropsAndCustomHeaderComponent") {
        val tab = CursesTabNativeImpl(closable = true)
        tab.setTabIdNative("tab-main")
        tab.setTitleNative("Main")
        tab.setIconNative("icons/editor.svg")
        tab.setIconSizePxNative(32)
        tab.setIconPlacementNative(TabIconPlacement.TOP)
        tab.setTintImageToThemeNative(false)
        tab.setTooltipNative("Main editor tab")
        tab.setDirtyNative(true)
        tab.setPinnedNative(true)
        tab.setEditableNative(true)
        tab.setBadgeNative("3", "danger")
        tab.setSelectedNative(true)

        var closed = 0
        var editedTitle = ""
        tab.setOnCloseClicked { closed++ }
        tab.setOnTitleEdited { editedTitle = it }
        tab.onCloseClickedListener?.invoke()
        tab.onTitleEditedListener?.invoke("Renamed")
        expect(closed).toBe(1)
        expect(editedTitle).toBe("Renamed")

        expect(tab.iconSizePxState).toBe(32)
        expect(tab.iconPlacementState).toBe(TabIconPlacement.TOP)
        expect(tab.tintImageToThemeState).toBe(false)
        expect(tab.nativeWidget.attributes["iconSizePx"]).toBe("32")
        expect(tab.nativeWidget.attributes["iconPlacement"]).toBe("TOP")
        expect(tab.nativeWidget.attributes["tintImageToTheme"]).toBe("false")
        expect(tab.getTooltipText()).toBe("Main editor tab")

        val formattedBeforeCustom = tab.formatTabHeaderLabel()
        expect(formattedBeforeCustom.contains("editor")).toBe(true)
        expect(formattedBeforeCustom.contains("Main")).toBe(true)
        expect(formattedBeforeCustom.contains("(3)")).toBe(true)
        expect(formattedBeforeCustom.contains("*")).toBe(true)

        val customHeader = CursesTextNativeImpl().apply { setText("CustomTabTitle") }
        tab.setCustomHeaderComponentNative(customHeader)
        expect(tab.customHeaderImpl).toBe(customHeader)
        expect(tab.nativeWidget.children.contains(customHeader.nativeWidget)).toBe(true)
        expect(tab.formatTabHeaderLabel().contains("CustomTabTitle")).toBe(true)

        val container = CursesTabContainerNativeImpl()
        val content1 = CursesTextNativeImpl().apply { setText("Body1") }
        val content2 = CursesTextNativeImpl().apply { setText("Body2") }
        val tab2 = CursesTabNativeImpl(closable = false).apply { setTitleNative("Logs") }
        container.addTabNative(tab, content1)
        container.addTabNative(tab2, content2)
        container.addButtonTabNative(CursesTabNativeImpl(closable = false).apply { setTitleNative("+") })
        container.setTabPositionNative(TabPosition.BOTTOM)
        container.setTabBarStyleNative(TabBarStyle.PILLS)
        container.setFullWidthTabsNative(true)
        container.setSelectedTabIndex(0)

        val buf = CursesScreenBuffer(60, 10)
        buf.clear()
        container.nativeWidget.cellX = 0; container.nativeWidget.cellY = 0; container.nativeWidget.cellW = 60; container.nativeWidget.cellH = 10
        container.nativeWidget.paintTree(buf)
        val dump = buf.dumpText()
        expect(dump.contains("CustomTabTitle")).toBe(true)
        expect(dump.contains("Logs")).toBe(true)
        expect(customHeader.nativeWidget.cellY).toBe(9) // bottom tab strip row

        // Clear custom header and revert to title
        tab.setCustomHeaderComponentNative(null)
        expect(tab.customHeaderImpl).toBeNull()
        expect(tab.formatTabHeaderLabel().contains("Main")).toBe(true)

        container.setTabTitleNative(1, "SystemLogs")
        container.removeTabNative(2)
        expect(container.getSelectedTabIndex()).toBe(0)
    }
}
