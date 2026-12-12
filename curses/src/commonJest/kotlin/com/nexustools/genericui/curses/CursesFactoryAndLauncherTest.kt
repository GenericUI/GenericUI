package com.nexustools.genericui.curses

import com.nexustools.genericui.component.action.Button
import com.nexustools.genericui.component.layout.Container
import com.nexustools.genericui.component.shell.Application
import com.nexustools.genericui.component.typography.Text
import com.nexustools.genericui.core.GenericUiAppDescriptor
import com.nexustools.genericui.curses.core.CursesLauncher
import com.nexustools.genericui.curses.core.CursesNativeFactory
import com.nexustools.genericui.curses.impl.CursesImplInstaller
import com.nexustools.genericui.curses.terminal.CursesInputEvent
import com.nexustools.genericui.curses.terminal.CursesScreenBuffer
import com.nexustools.genericui.enums.system.BackendTarget
import com.nexustools.knode.jest.dsl.JestSuite
import com.nexustools.knode.jest.dsl.JestSuiteNode
import com.nexustools.knode.jest.dsl.jestSuite

@JestSuite
val cursesFactoryAndLauncherSuite: JestSuiteNode = jestSuite("CursesFactoryAndLauncherTest") {

    it("cursesNativeFactoryCreatesAll43WidgetAndDialogPeers") {
        CursesImplInstaller.ensureInstalled()
        val factory = CursesNativeFactory()
        expect(factory.backendTarget).toBe(BackendTarget.Curses)

        expect(factory.createApplication().isDisposed).toBe(false)
        expect(factory.createWindow().getTitle().isNotEmpty()).toBe(true)
        expect(factory.createMenuBar().isVisible()).toBe(true)
        expect(factory.createMenu().isVisible()).toBe(true)
        expect(factory.createMenuItem(checkable = true, radio = false).isVisible()).toBe(true)
        expect(factory.createContextMenu().isDisposed).toBe(false)

        expect(factory.createDockWorkspace().isVisible()).toBe(true)
        expect(factory.createDockArea().isVisible()).toBe(true)
        expect(factory.createDockGroup().isVisible()).toBe(true)
        expect(factory.createDockPanel().isVisible()).toBe(true)
        expect(factory.createDockWindow().isVisible()).toBe(true)
        expect(factory.createToolPalette().isVisible()).toBe(true)

        expect(factory.createContainer().isVisible()).toBe(true)
        expect(factory.createStyledContainer().isVisible()).toBe(true)
        expect(factory.createStyledComponent().isVisible()).toBe(true)
        expect(factory.createBookContainer().isVisible()).toBe(true)
        expect(factory.createScrollView().isVisible()).toBe(true)
        expect(factory.createDivider().isVisible()).toBe(true)

        expect(factory.createText().isVisible()).toBe(true)
        expect(factory.createMarkdownView().isVisible()).toBe(true)
        expect(factory.createImage().isVisible()).toBe(true)
        expect(factory.createTable().isVisible()).toBe(true)

        expect(factory.createButton().isVisible()).toBe(true)
        expect(factory.createStyledButton().isVisible()).toBe(true)
        expect(factory.createDropdown().isVisible()).toBe(true)
        expect(factory.createTextInput(multiline = false).isVisible()).toBe(true)
        expect(factory.createStyledTextInput(multiline = true).isVisible()).toBe(true)
        expect(factory.createSelect().isVisible()).toBe(true)
        expect(factory.createCheckbox(switchStyle = false, radioStyle = false).isVisible()).toBe(true)
        expect(factory.createRangeSlider().isVisible()).toBe(true)

        expect(factory.createTab(closable = true).isVisible()).toBe(true)
        expect(factory.createTabContainer().isVisible()).toBe(true)
        expect(factory.createNavbar().isVisible()).toBe(true)
        expect(factory.createBottomNavigationBar().isVisible()).toBe(true)
        expect(factory.createProgressBar().isVisible()).toBe(true)
        expect(factory.createSpinner().isVisible()).toBe(true)
        expect(factory.createPopover().isDisposed).toBe(false)

        expect(factory.createDialogWindow().isDisposed).toBe(false)
        expect(factory.createFileBrowserDialog().isDisposed).toBe(false)
        expect(factory.createStandardDialogs().isDisposed).toBe(false)

        expect(factory.createLazyList().isVisible()).toBe(true)
        expect(factory.createLazyGrid().isVisible()).toBe(true)
        expect(factory.createTreeView().isVisible()).toBe(true)
    }

    it("cursesLauncherHeadlessSmokeRendersAndDispatchesInput") {
        CursesLauncher.resetRuntimeState()
        CursesImplInstaller.ensureInstalled()

        var clickedCount = 0
        val (_, driver) = CursesLauncher.launchHeadless(
            cols = 60,
            rows = 16,
            descriptor = GenericUiAppDescriptor(
                windowTitle = "Headless App",
                applicationFactory = {
                    Application(
                        initialContent = Container().apply {
                            addChild(Text("Hello Curses"))
                            addChild(Button("Run").apply {
                                setOnClick { clickedCount++ }
                            })
                        },
                        title = "Headless App"
                    )
                }
            )
        )

        val buffer = CursesScreenBuffer(60, 16)
        val firstAnsi = CursesLauncher.stepFrame(driver, buffer, fullRedraw = true)
        expect(firstAnsi.isNotEmpty()).toBe(true)
        val screenText = buffer.dumpText()
        expect(screenText.contains("Headless App")).toBe(true)
        expect(screenText.contains("Hello Curses")).toBe(true)
        expect(screenText.contains("Run")).toBe(true)

        driver.enqueueInput(
            CursesInputEvent.Key(key = "Tab"),
            CursesInputEvent.Key(key = "Enter")
        )
        CursesLauncher.stepFrame(driver, buffer, fullRedraw = false)
        expect(clickedCount).toBe(1)

        CursesLauncher.resetRuntimeState()
    }
}
