package com.nexustools.genericui.curses

import com.nexustools.genericui.component.layout.Container
import com.nexustools.genericui.component.shell.Application
import com.nexustools.genericui.component.tabs.TabIconPlacement
import com.nexustools.genericui.core.GenericUI
import com.nexustools.genericui.core.GenericUiAppDescriptor
import com.nexustools.genericui.curses.core.CursesLauncher
import com.nexustools.genericui.curses.core.CursesPermissionManagerNativeImpl
import com.nexustools.genericui.curses.core.CursesWidgetHandle
import com.nexustools.genericui.curses.impl.CursesButtonNativeImpl
import com.nexustools.genericui.curses.impl.CursesCheckboxNativeImpl
import com.nexustools.genericui.curses.impl.CursesContainerNativeImpl
import com.nexustools.genericui.curses.impl.CursesDividerNativeImpl
import com.nexustools.genericui.curses.impl.CursesImplInstaller
import com.nexustools.genericui.curses.impl.CursesLazyGridNativeImpl
import com.nexustools.genericui.curses.impl.CursesMenuBarNativeImpl
import com.nexustools.genericui.curses.impl.CursesMenuNativeImpl
import com.nexustools.genericui.curses.impl.CursesSelectNativeImpl
import com.nexustools.genericui.curses.impl.CursesStandardDialogsNativeImpl
import com.nexustools.genericui.curses.impl.CursesStyledButtonNativeImpl
import com.nexustools.genericui.curses.impl.CursesStyledTextInputNativeImpl
import com.nexustools.genericui.curses.impl.CursesTabContainerNativeImpl
import com.nexustools.genericui.curses.impl.CursesTabNativeImpl
import com.nexustools.genericui.curses.impl.CursesTextInputNativeImpl
import com.nexustools.genericui.curses.impl.CursesTextNativeImpl
import com.nexustools.genericui.curses.terminal.CursesHeadlessTerminalDriver
import com.nexustools.genericui.curses.terminal.CursesInputEvent
import com.nexustools.genericui.curses.terminal.CursesScreenBuffer
import com.nexustools.genericui.enums.bootstrap.BootstrapType
import com.nexustools.genericui.enums.system.PermissionStatus
import com.nexustools.genericui.exception.UnsupportedBackendCapabilityException
import com.nexustools.genericui.permission.PermissionId
import com.nexustools.genericui.style.color.RgbaColor
import com.nexustools.knode.jest.dsl.JestSuite
import com.nexustools.knode.jest.dsl.JestSuiteNode
import com.nexustools.knode.jest.dsl.expect
import com.nexustools.knode.jest.dsl.jestSuite

@JestSuite
val wave9CursesWidgetsSuite: JestSuiteNode = jestSuite("Wave9CursesWidgetsTest") {

    it("covers CursesDivider, CursesButton, CursesStyledButton, CursesCheckbox, CursesTextInput, and CursesStyledTextInput edges", timeoutMs = 10_000L) {
        val buf = CursesScreenBuffer(40, 12)

        // 1. CursesDividerNativeImpl
        val divider = CursesDividerNativeImpl()
        expect(divider.component).toBeNotNull()
        expect(divider.nativeWidget.onMeasurePreferredSize?.invoke(20, 5)?.width).toEqual(20)
        divider.nativeWidget.onPaint?.invoke(buf, 0, 0, 10, 1, false)
        divider.nativeWidget.onPaint?.invoke(buf, 2, 1, 1, 4, false)
        expect(buf.getCell(0, 0).char).toEqual("\u2500")
        expect(buf.getCell(2, 1).char).toEqual("\u2502")
        divider.dispose()

        // 2. CursesButtonNativeImpl
        val btn = CursesButtonNativeImpl()
        var btnClicks = 0
        btn.setOnClick { btnClicks++ }
        btn.setText("")
        btn.setIcon("icons/save.png")
        expect(btn.getText()).toEqual("")
        expect(btn.getIcon()).toEqual("icons/save.png")
        expect(btn.nativeWidget.onKeyEvent?.invoke(CursesInputEvent.Key("Escape"))).toBe(false)
        expect(btn.nativeWidget.onMouseEvent?.invoke(CursesInputEvent.Mouse(0, 0, 0, CursesInputEvent.MouseAction.RELEASE), 0, 0)).toBe(false)
        expect(btn.nativeWidget.onMouseEvent?.invoke(CursesInputEvent.Mouse(0, 0, 0, CursesInputEvent.MouseAction.PRESS), 0, 0)).toBe(true)
        btn.setIcon(null)
        btn.nativeWidget.onPaint?.invoke(buf, 0, 2, 14, 1, true)
        expect(btnClicks).toEqual(1)
        btn.dispose()

        // 3. CursesStyledButtonNativeImpl
        val sBtn = CursesStyledButtonNativeImpl()
        expect(sBtn.component).toBeNotNull()
        expect(sBtn.nativeWidget.onMeasurePreferredSize?.invoke(20, 3)?.height).toEqual(1)
        expect(sBtn.nativeWidget.onKeyEvent?.invoke(CursesInputEvent.Key("Tab"))).toBe(false)
        expect(sBtn.nativeWidget.onMouseEvent?.invoke(CursesInputEvent.Mouse(0, 0, 0, CursesInputEvent.MouseAction.RELEASE), 0, 0)).toBe(false)
        expect(sBtn.nativeWidget.onMouseEvent?.invoke(CursesInputEvent.Mouse(0, 0, 0, CursesInputEvent.MouseAction.PRESS), 0, 0)).toBe(true)
        sBtn.nativeWidget.onPaint?.invoke(buf, 0, 3, 14, 1, true)
        sBtn.dispose()

        // 4. CursesCheckboxNativeImpl
        val cb = CursesCheckboxNativeImpl()
        var cbChanged = 0
        cb.setOnCheckedChanged { cbChanged++ }
        expect(cb.nativeWidget.onMeasurePreferredSize?.invoke(20, 1)?.height).toEqual(1)
        expect(cb.nativeWidget.onKeyEvent?.invoke(CursesInputEvent.Key("Tab"))).toBe(false)
        expect(cb.nativeWidget.onMouseEvent?.invoke(CursesInputEvent.Mouse(0, 0, 0, CursesInputEvent.MouseAction.RELEASE), 0, 0)).toBe(false)
        expect(cb.nativeWidget.onMouseEvent?.invoke(CursesInputEvent.Mouse(0, 0, 0, CursesInputEvent.MouseAction.PRESS), 0, 0)).toBe(true)
        expect(cbChanged).toEqual(1)
        cb.dispose()

        // 5. CursesTextInputNativeImpl
        val ti = CursesTextInputNativeImpl()
        ti.setPlaceholder("Enter...")
        ti.setLabel("Field")
        expect(ti.getPlaceholder()).toEqual("Enter...")
        expect(ti.getLabel()).toEqual("Field")
        expect(ti.nativeWidget.onMeasurePreferredSize?.invoke(30, 5)?.height).toEqual(1)
        expect(ti.nativeWidget.onPasteEvent?.invoke(CursesInputEvent.Paste(""))).toBe(false)
        expect(ti.nativeWidget.onMouseEvent?.invoke(CursesInputEvent.Mouse(0, 0, 0, CursesInputEvent.MouseAction.RELEASE), 0, 0)).toBe(false)
        expect(ti.nativeWidget.onKeyEvent?.invoke(CursesInputEvent.Key("Escape"))).toBe(false)
        // Focused empty placeholder cursor paint
        ti.nativeWidget.onPaint?.invoke(buf, 0, 4, 10, 1, true)
        // Long value triggering scrollOffsetX right & left clamping
        ti.setValue("0123456789ABCDEF")
        ti.nativeWidget.onPaint?.invoke(buf, 0, 4, 10, 1, true)
        ti.nativeWidget.onKeyEvent?.invoke(CursesInputEvent.Key("Home"))
        ti.nativeWidget.onPaint?.invoke(buf, 0, 4, 10, 1, true)
        ti.nativeWidget.onMouseEvent?.invoke(CursesInputEvent.Mouse(3, 4, 0, CursesInputEvent.MouseAction.PRESS), 3, 0)
        ti.dispose()

        // 6. CursesStyledTextInputNativeImpl
        val sti = CursesStyledTextInputNativeImpl()
        expect(sti.component).toBeNotNull()
        sti.setValue("abc")
        expect(sti.nativeWidget.onMeasurePreferredSize?.invoke(24, 3)?.height).toEqual(1)
        expect(sti.nativeWidget.onKeyEvent?.invoke(CursesInputEvent.Key("ArrowLeft"))).toBe(true)
        expect(sti.nativeWidget.onKeyEvent?.invoke(CursesInputEvent.Key("ArrowRight"))).toBe(true)
        sti.dispose()
    }

    it("covers CursesSelect, CursesMenuBar, CursesTabContainer, CursesTab, CursesLazyGrid, CursesStandardDialogs, CursesPermissions, and CursesLauncher", timeoutMs = 10_000L) {
        val buf = CursesScreenBuffer(60, 16)

        // 1. CursesSelectNativeImpl
        val select = CursesSelectNativeImpl()
        expect(select.nativeWidget.onMeasurePreferredSize?.invoke(20, 1)?.height).toEqual(1)
        expect(select.nativeWidget.onKeyEvent?.invoke(CursesInputEvent.Key("Enter"))).toBe(false)
        select.setOptions(listOf("a" to "Alpha", "b" to "Beta"))
        expect(select.nativeWidget.onKeyEvent?.invoke(CursesInputEvent.Key("Escape"))).toBe(false)
        expect(select.nativeWidget.onKeyEvent?.invoke(CursesInputEvent.Key("Tab"))).toBe(false)
        select.nativeWidget.onKeyEvent?.invoke(CursesInputEvent.Key("Enter")) // open
        expect(select.nativeWidget.onKeyEvent?.invoke(CursesInputEvent.Key("ArrowUp"))).toBe(true) // wrap around
        expect(select.nativeWidget.onMouseEvent?.invoke(CursesInputEvent.Mouse(0, 9, 0, CursesInputEvent.MouseAction.PRESS), 0, 9)).toBe(false)
        select.dispose()

        // 2. CursesMenuBarNativeImpl
        val menuBar = CursesMenuBarNativeImpl()
        expect(menuBar.nativeWidget.onMeasurePreferredSize?.invoke(40, 1)?.width).toEqual(1)
        expect(menuBar.nativeWidget.onKeyEvent?.invoke(CursesInputEvent.Key("ArrowRight"))).toBe(false)
        expect(menuBar.nativeWidget.onMouseEvent?.invoke(CursesInputEvent.Mouse(0, 1, 0, CursesInputEvent.MouseAction.PRESS), 0, 1)).toBe(false)
        val fileMenu = CursesMenuNativeImpl().apply { setLabel("File") }
        menuBar.addChildNative(fileMenu, -1)
        expect(menuBar.nativeWidget.onMeasurePreferredSize?.invoke(40, 1)?.width).toEqual(7)
        expect(menuBar.nativeWidget.onKeyEvent?.invoke(CursesInputEvent.Key("Escape"))).toBe(false)
        expect(menuBar.nativeWidget.onKeyEvent?.invoke(CursesInputEvent.Key("Tab"))).toBe(false)
        menuBar.nativeWidget.onKeyEvent?.invoke(CursesInputEvent.Key("Enter")) // open
        menuBar.nativeWidget.onKeyEvent?.invoke(CursesInputEvent.Key("Tab")) // forward to child menu
        expect(menuBar.nativeWidget.onMouseEvent?.invoke(CursesInputEvent.Mouse(35, 0, 0, CursesInputEvent.MouseAction.PRESS), 35, 0)).toBe(false)
        fileMenu.dispose()
        menuBar.dispose()

        // 3. CursesTabContainerNativeImpl & CursesTabNativeImpl
        val tabContainer = CursesTabContainerNativeImpl()
        tabContainer.setSelectedTabIndex(0)
        expect(tabContainer.nativeWidget.onKeyEvent?.invoke(CursesInputEvent.Key("ArrowRight"))).toBe(false)
        expect(tabContainer.nativeWidget.onMouseEvent?.invoke(CursesInputEvent.Mouse(0, 0, 0, CursesInputEvent.MouseAction.PRESS), 0, 0)).toBe(false)

        val customHeader = CursesContainerNativeImpl().apply {
            nativeWidget.addChild(CursesWidgetHandle("span").apply { titleText = "FromTitle" })
            nativeWidget.addChild(CursesWidgetHandle("span").apply { attributes["text"] = "FromAttrText" })
            nativeWidget.addChild(CursesWidgetHandle("span").apply { attributes["label"] = "FromAttrLabel" })
        }
        val tabContent = CursesTextNativeImpl().apply { setText("Body") }
        val tab1 = CursesTabNativeImpl().apply {
            setTitleNative("Tab1")
            setDirtyNative(true)
            setPinnedNative(true)
            setEditableNative(true)
            setBadgeNative("3", null)
            setTintImageToThemeNative(false)
            nativeWidget.fgColorRgb = 0xFF8800
            setCustomHeaderComponentNative(customHeader)
            expect(dirtyState).toBe(true)
            expect(pinnedState).toBe(true)
            expect(editableState).toBe(true)
            expect(badgeTextState).toEqual("3")
            expect(customHeaderTextState).toEqual("FromTitle FromAttrText FromAttrLabel")
        }
        tabContainer.addTabNative(tab1, tabContent)
        tabContainer.nativeWidget.cellW = 40
        tabContainer.nativeWidget.cellH = 8
        tabContainer.nativeWidget.onPaint?.invoke(buf, 0, 0, 40, 8, true)
        expect(tabContainer.nativeWidget.onMouseEvent?.invoke(CursesInputEvent.Mouse(0, 3, 0, CursesInputEvent.MouseAction.PRESS), 0, 3)).toBe(false)
        expect(tabContainer.nativeWidget.onMouseEvent?.invoke(CursesInputEvent.Mouse(60, 0, 0, CursesInputEvent.MouseAction.PRESS), 60, 0)).toBe(false)
        tabContent.dispose()
        customHeader.dispose()
        tab1.dispose()
        tabContainer.dispose()

        // 4. CursesLazyGridNativeImpl direct children branch + non-wheel mouse
        val grid = CursesLazyGridNativeImpl()
        grid.setColumns(2)
        grid.setItemCount(2) { CursesTextNativeImpl() }
        grid.nativeWidget.addChild(CursesWidgetHandle("span").apply { textContent = "A" })
        grid.nativeWidget.addChild(CursesWidgetHandle("span").apply { textContent = "B" })
        grid.nativeWidget.onPaint?.invoke(buf, 0, 0, 20, 4, true)
        expect(grid.nativeWidget.onMouseEvent?.invoke(CursesInputEvent.Mouse(0, 0, 0, CursesInputEvent.MouseAction.PRESS), 0, 0)).toBe(false)
        grid.dispose()

        // 5. CursesStandardDialogsNativeImpl submitAccept/submitCancel & getters
        val stdDialogs = CursesStandardDialogsNativeImpl()
        var alertDismissed = 0
        stdDialogs.showAlert(null, "A", "Msg", BootstrapType.INFO, "OK") { alertDismissed++ }
        expect(stdDialogs.activeTitle).toEqual("A")
        expect(stdDialogs.activeMessage).toEqual("Msg")
        expect(stdDialogs.activeKind).toEqual("alert")
        stdDialogs.submitCancel()
        expect(alertDismissed).toEqual(1)

        var confirmedVal: Boolean? = null
        stdDialogs.showConfirm(null, "C", "Sure?", "Yes", "No", BootstrapType.WARNING) { confirmedVal = it }
        expect(stdDialogs.activeOptions).toEqual(listOf("Yes", "No"))
        stdDialogs.submitAccept()
        expect(confirmedVal).toBe(true)

        var promptVal: String? = null
        stdDialogs.showPrompt(null, "P", "Enter", "init", "", "OK", "Cancel") { promptVal = it }
        expect(stdDialogs.promptText).toEqual("init")
        stdDialogs.submitAccept()
        expect(promptVal).toEqual("init")

        stdDialogs.showChoice(null, "Ch", "Pick", listOf("X", "Y"), 1) {}
        expect(stdDialogs.selectedChoiceIndex).toEqual(1)
        stdDialogs.submitCancel()
        stdDialogs.dispose()

        // 6. CursesPermissionManagerNativeImpl overrides & runtime handler
        val perms = CursesPermissionManagerNativeImpl()
        perms.setPermissionOverride(PermissionId.SYSTEM_TRAY, PermissionStatus.GRANTED)
        expect(perms.checkPermission(PermissionId.SYSTEM_TRAY)).toEqual(PermissionStatus.GRANTED)
        perms.setPermissionOverride(PermissionId.SYSTEM_TRAY, null)
        expect(perms.checkPermission(PermissionId.SYSTEM_TRAY)).toEqual(PermissionStatus.NOT_APPLICABLE)

        var trayRes: PermissionStatus? = null
        perms.requestPermission(PermissionId.SYSTEM_TRAY) { trayRes = it }
        expect(trayRes).toEqual(PermissionStatus.NOT_APPLICABLE)
        var readRes: PermissionStatus? = null
        perms.requestPermission(PermissionId.STORAGE_READ) { readRes = it }
        expect(readRes == PermissionStatus.GRANTED || readRes == PermissionStatus.DENIED).toBe(true)
        var threwUnsupported = false
        try { perms.requestPermission(PermissionId("camera")) {} } catch (_: UnsupportedBackendCapabilityException) { threwUnsupported = true }
        expect(threwUnsupported).toBe(true)

        perms.runtimePermissionHandler = { _, cb -> cb(PermissionStatus.DENIED) }
        var camRes: PermissionStatus? = null
        perms.requestPermission(PermissionId("camera")) { camRes = it }
        expect(camRes).toEqual(PermissionStatus.DENIED)
        perms.dispose()

        // 7. CursesLauncher prepare, runLoop(maxIterations = 1), requestExit
        CursesLauncher.resetRuntimeState()
        CursesImplInstaller.ensureInstalled()
        val driver = CursesHeadlessTerminalDriver(initialCols = 40, initialRows = 12)
        val prepApp = CursesLauncher.prepare(
            descriptor = GenericUiAppDescriptor(
                windowTitle = "Prep",
                applicationFactory = { Application(initialContent = Container(), title = "Prep") }
            ),
            headless = true,
            driver = driver
        )
        expect(CursesLauncher.headlessMode).toBe(true)
        expect(CursesLauncher.activeDriver === driver).toBe(true)
        CursesLauncher.runLoop(driver = driver, maxIterations = 1)
        CursesLauncher.requestExit(7)
        expect(CursesLauncher.exitRequested).toBe(true)
        expect(CursesLauncher.requestedExitCode).toEqual(7)
        prepApp.dispose()
        CursesLauncher.resetRuntimeState()
        GenericUI.resetForTests()
    }
}
