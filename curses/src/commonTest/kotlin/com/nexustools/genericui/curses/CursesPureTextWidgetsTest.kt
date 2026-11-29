package com.nexustools.genericui.curses

import com.nexustools.genericui.component.lazy.TreeNode
import com.nexustools.genericui.curses.core.CursesSurfaceRenderHooks
import com.nexustools.genericui.curses.core.CursesWidgetHandle
import com.nexustools.genericui.curses.impl.CursesButtonNativeImpl
import com.nexustools.genericui.curses.impl.CursesCheckboxNativeImpl
import com.nexustools.genericui.curses.impl.CursesImplInstaller
import com.nexustools.genericui.curses.impl.CursesLazyListNativeImpl
import com.nexustools.genericui.curses.impl.CursesMenuBarNativeImpl
import com.nexustools.genericui.curses.impl.CursesMenuItemNativeImpl
import com.nexustools.genericui.curses.impl.CursesMenuNativeImpl
import com.nexustools.genericui.curses.impl.CursesProgressBarNativeImpl
import com.nexustools.genericui.curses.impl.CursesRangeSliderNativeImpl
import com.nexustools.genericui.curses.impl.CursesSelectNativeImpl
import com.nexustools.genericui.curses.impl.CursesTabContainerNativeImpl
import com.nexustools.genericui.curses.impl.CursesTabNativeImpl
import com.nexustools.genericui.curses.impl.CursesTableNativeImpl
import com.nexustools.genericui.curses.impl.CursesTextInputNativeImpl
import com.nexustools.genericui.curses.impl.CursesTextNativeImpl
import com.nexustools.genericui.curses.impl.CursesTreeViewNativeImpl
import com.nexustools.genericui.curses.impl.CursesWindowNativeImpl
import com.nexustools.genericui.curses.terminal.CursesInputEvent
import com.nexustools.genericui.curses.terminal.CursesScreenBuffer
import com.nexustools.genericui.event.KeyShortcut
import com.nexustools.genericui.window.TitleBar
import com.nexustools.knode.jest.dsl.JestSuite
import com.nexustools.knode.jest.dsl.JestSuiteNode
import com.nexustools.knode.jest.dsl.jestSuite

@JestSuite
val cursesPureTextWidgetsSuite: JestSuiteNode = jestSuite("CursesPureTextWidgetsTest") {

    it("buttonCheckboxAndTextFieldRenderPureTextAndHandleEvents") {
        CursesImplInstaller.ensureInstalled()
        var surfaceHookCalls = 0
        val previousHook = CursesSurfaceRenderHooks.renderInteractiveSurface
        CursesSurfaceRenderHooks.renderInteractiveSurface = { _, _, _, _, _, _, _ ->
            surfaceHookCalls++
            true
        }

        try {
            val buf = CursesScreenBuffer(60, 12)
            buf.clear()

            val btn = CursesButtonNativeImpl("btn")
            var clicks = 0
            btn.setText("Save")
            btn.setOnClick { clicks++ }
            btn.nativeWidget.cellX = 1; btn.nativeWidget.cellY = 1; btn.nativeWidget.cellW = 12; btn.nativeWidget.cellH = 1
            btn.nativeWidget.isFocused = true
            btn.nativeWidget.paintTree(buf)
            expect(btn.nativeWidget.onKeyEvent?.invoke(CursesInputEvent.Key("Enter"))).toBe(true)
            expect(clicks).toBe(1)

            val cb = CursesCheckboxNativeImpl(switchStyle = false, radioStyle = false)
            cb.setLabel("Agree")
            cb.nativeWidget.cellX = 1; cb.nativeWidget.cellY = 2; cb.nativeWidget.cellW = 16; cb.nativeWidget.cellH = 1
            expect(cb.nativeWidget.onKeyEvent?.invoke(CursesInputEvent.Key(" "))).toBe(true)
            expect(cb.isChecked()).toBe(true)
            cb.nativeWidget.paintTree(buf)

            val sw = CursesCheckboxNativeImpl(switchStyle = true, radioStyle = false)
            sw.setLabel("Dark")
            sw.setChecked(true)
            sw.nativeWidget.cellX = 1; sw.nativeWidget.cellY = 3; sw.nativeWidget.cellW = 16; sw.nativeWidget.cellH = 1
            sw.nativeWidget.paintTree(buf)

            val radio = CursesCheckboxNativeImpl(switchStyle = false, radioStyle = true)
            radio.setLabel("OptA")
            radio.setChecked(true)
            radio.nativeWidget.cellX = 1; radio.nativeWidget.cellY = 4; radio.nativeWidget.cellW = 16; radio.nativeWidget.cellH = 1
            radio.nativeWidget.paintTree(buf)

            val tf = CursesTextInputNativeImpl(multiline = false)
            tf.setPlaceholder("Type here")
            var latestValue = ""
            tf.setOnValueChanged { latestValue = it }
            tf.nativeWidget.cellX = 1; tf.nativeWidget.cellY = 5; tf.nativeWidget.cellW = 20; tf.nativeWidget.cellH = 1
            tf.nativeWidget.isFocused = true
            tf.nativeWidget.onKeyEvent?.invoke(CursesInputEvent.Key("a", char = "a"))
            tf.nativeWidget.onKeyEvent?.invoke(CursesInputEvent.Key("b", char = "b"))
            tf.nativeWidget.onKeyEvent?.invoke(CursesInputEvent.Key("Backspace"))
            expect(latestValue).toBe("a")
            expect(tf.getValue()).toBe("a")
            tf.nativeWidget.paintTree(buf)

            val textDump = buf.dumpText()
            expect(textDump.contains("[ Save ]")).toBe(true)
            expect(textDump.contains("[x] Agree")).toBe(true)
            expect(textDump.contains("[ON ] Dark")).toBe(true)
            expect(textDump.contains("(\u2022) OptA")).toBe(true)
            expect(textDump.contains("[a")).toBe(true)
            expect(surfaceHookCalls).toBe(0)
        } finally {
            CursesSurfaceRenderHooks.renderInteractiveSurface = previousHook
        }
    }

    it("tableSliderProgressSelectAndTreeViewRenderPureText") {
        val buf = CursesScreenBuffer(50, 20)
        buf.clear()

        val table = CursesTableNativeImpl()
        table.setHeaders(listOf("Name", "Role"))
        table.setRows(listOf(listOf("Alice", "Admin"), listOf("Bob", "User"), listOf("Carol", "Mod")))
        table.nativeWidget.cellX = 0; table.nativeWidget.cellY = 0; table.nativeWidget.cellW = 24; table.nativeWidget.cellH = 7
        table.nativeWidget.paintTree(buf)
        table.nativeWidget.onKeyEvent?.invoke(CursesInputEvent.Key("ArrowDown"))
        expect(table.selectedRowIndex).toBe(1)

        val slider = CursesRangeSliderNativeImpl()
        slider.setRange(0.0, 100.0, 10.0)
        slider.setValue(50.0)
        slider.nativeWidget.cellX = 0; slider.nativeWidget.cellY = 8; slider.nativeWidget.cellW = 20; slider.nativeWidget.cellH = 1
        slider.nativeWidget.paintTree(buf)
        slider.nativeWidget.onKeyEvent?.invoke(CursesInputEvent.Key("ArrowRight"))
        expect(slider.getValue()).toBe(60.0)

        val progress = CursesProgressBarNativeImpl()
        progress.setProgress(0.52f)
        progress.nativeWidget.cellX = 0; progress.nativeWidget.cellY = 9; progress.nativeWidget.cellW = 20; progress.nativeWidget.cellH = 1
        progress.nativeWidget.paintTree(buf)

        val select = CursesSelectNativeImpl()
        select.setOptions(listOf("us" to "USA", "ca" to "Canada"))
        select.setSelectedValue("us")
        select.nativeWidget.cellX = 0; select.nativeWidget.cellY = 10; select.nativeWidget.cellW = 16; select.nativeWidget.cellH = 1
        select.nativeWidget.paintTree(buf)
        select.nativeWidget.onKeyEvent?.invoke(CursesInputEvent.Key("ArrowDown"))
        expect(select.getSelectedValue()).toBe("ca")

        val rootNode = TreeNode(
            id = "root",
            label = "Project",
            data = Unit,
            isExpanded = true,
            children = mutableListOf(TreeNode("src", "src", Unit))
        )
        val tree = CursesTreeViewNativeImpl()
        tree.setRootNodes(listOf(rootNode))
        tree.nativeWidget.cellX = 26; tree.nativeWidget.cellY = 0; tree.nativeWidget.cellW = 22; tree.nativeWidget.cellH = 5
        tree.nativeWidget.paintTree(buf)

        val textDump = buf.dumpText()
        expect(textDump.contains("\u250C")).toBe(true)
        expect(textDump.contains("Alice")).toBe(true)
        expect(textDump.contains("52%")).toBe(true)
        expect(textDump.contains("\u25CF")).toBe(true)
        expect(textDump.contains("USA")).toBe(true)
        expect(textDump.contains("\u25BE Project")).toBe(true)
        expect(textDump.contains("  \u2022 src")).toBe(true)
    }

    it("lazyListMaterializesOnlyVisibleSliceAndDrawsScrollbar") {
        val buf = CursesScreenBuffer(30, 5)
        buf.clear()

        val list = CursesLazyListNativeImpl()
        val createdIndices = mutableListOf<Int>()
        list.setItemCount(100) { idx ->
            createdIndices.add(idx)
            CursesTextNativeImpl().apply { setText("Row-$idx") }
        }
        list.nativeWidget.cellX = 0; list.nativeWidget.cellY = 0; list.nativeWidget.cellW = 30; list.nativeWidget.cellH = 5
        list.nativeWidget.paintTree(buf)

        expect(createdIndices).toEqual(listOf(0, 1, 2, 3, 4))
        expect(list.materializedVisibleIndices).toEqual(setOf(0, 1, 2, 3, 4))
        val dump = buf.dumpText()
        expect(dump.contains("Row-0")).toBe(true)
        expect(dump.contains("Row-4")).toBe(true)
        expect(dump.contains("Row-50")).toBe(false)
        expect(dump.contains("\u25B2")).toBe(true)
        expect(dump.contains("\u25BC")).toBe(true)
    }

    it("windowTitleBarMenuBarAndTabsRenderPureTextChrome") {
        val buf = CursesScreenBuffer(50, 14)
        buf.clear()

        val window = CursesWindowNativeImpl()
        window.setTitle("Editor")
        window.applyTitleBarInstructions(TitleBar(showWindowTitle = true, showCloseButton = true))

        val menuBar = CursesMenuBarNativeImpl()
        val fileMenu = CursesMenuNativeImpl().apply { setLabel("File") }
        val openItem = CursesMenuItemNativeImpl().apply {
            setLabel("Open")
            setShortcut(KeyShortcut.parse("Ctrl+O"))
        }
        fileMenu.addChildNative(openItem)
        menuBar.addChildNative(fileMenu)
        window.setMenuBarNative(menuBar)

        val tabs = CursesTabContainerNativeImpl()
        val t1 = CursesTabNativeImpl(closable = true).apply { setTitleNative("Tab 1") }
        val t2 = CursesTabNativeImpl(closable = false).apply { setTitleNative("Tab 2") }
        val c1 = CursesTextNativeImpl().apply { setText("First Page") }
        val c2 = CursesTextNativeImpl().apply { setText("Second Page") }
        tabs.addTabNative(t1, c1)
        tabs.addTabNative(t2, c2)
        tabs.setSelectedTabIndex(0)
        tabs.nativeWidget.cellX = 1; tabs.nativeWidget.cellY = 2; tabs.nativeWidget.cellW = 48; tabs.nativeWidget.cellH = 10
        window.addChildNative(tabs)

        window.nativeWidget.cellX = 0; window.nativeWidget.cellY = 0; window.nativeWidget.cellW = 50; window.nativeWidget.cellH = 14
        window.nativeWidget.paintTree(buf)

        val dump = buf.dumpText()
        expect(dump.contains("\u2554")).toBe(true)
        expect(dump.contains("Editor")).toBe(true)
        expect(dump.contains("File")).toBe(true)
        expect(dump.contains("Tab 1")).toBe(true)
        expect(dump.contains("First Page")).toBe(true)

        tabs.nativeWidget.onKeyEvent?.invoke(CursesInputEvent.Key("ArrowRight"))
        expect(tabs.getSelectedTabIndex()).toBe(1)
        buf.clear()
        window.nativeWidget.paintTree(buf)
        expect(buf.dumpText().contains("Second Page")).toBe(true)
    }
}
