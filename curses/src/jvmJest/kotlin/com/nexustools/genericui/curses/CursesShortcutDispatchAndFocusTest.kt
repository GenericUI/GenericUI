package com.nexustools.genericui.curses

import com.nexustools.genericui.component.action.Button
import com.nexustools.genericui.component.form.TextField
import com.nexustools.genericui.component.form.styled.StyledTextField
import com.nexustools.genericui.component.layout.Container
import com.nexustools.genericui.component.shell.Application
import com.nexustools.genericui.component.shell.Window
import com.nexustools.genericui.core.GenericUI
import com.nexustools.genericui.core.GenericUiAppDescriptor
import com.nexustools.genericui.curses.core.CursesLauncher
import com.nexustools.genericui.curses.core.CursesNativeFactory
import com.nexustools.genericui.curses.impl.CursesImplInstaller
import com.nexustools.genericui.curses.impl.CursesWindowNativeImpl
import com.nexustools.genericui.curses.terminal.CursesInputEvent
import com.nexustools.genericui.curses.terminal.CursesScreenBuffer
import com.nexustools.genericui.event.InputFocusManager
import com.nexustools.genericui.event.KeyEvent
import com.nexustools.genericui.event.KeyShortcut
import com.nexustools.genericui.event.KeyShortcutBinding
import com.nexustools.knode.jest.dsl.JestSuite
import com.nexustools.knode.jest.dsl.JestSuiteNode
import com.nexustools.knode.jest.dsl.expect
import com.nexustools.knode.jest.dsl.jestSuite

@JestSuite
val cursesShortcutDispatchAndFocusSuite: JestSuiteNode = jestSuite("CursesShortcutDispatchAndFocusTest") {

    beforeEach {
        InputFocusManager.reset()
        CursesLauncher.resetRuntimeState()
        CursesImplInstaller.ensureInstalled()
    }

    afterEach {
        InputFocusManager.reset()
        CursesLauncher.resetRuntimeState()
        Application.current?.dispose()
        GenericUI.activeFactory = null
    }

    describe("CursesShortcutDispatchAndFocusNav") {
        it("suppressesDefaultTabAndArrowFocusNavigationWhenShortcutConsumesKey") {
            var buttonClicks = 0
            var arrowShortcutHits = 0
            var tabShortcutHits = 0
            lateinit var window: Window
            lateinit var firstBtn: Button
            lateinit var secondBtn: Button

            val (_, driver) = CursesLauncher.launchHeadless(
                cols = 60,
                rows = 16,
                descriptor = GenericUiAppDescriptor(
                    windowTitle = "Shortcut Nav",
                    applicationFactory = {
                        firstBtn = Button("First").apply { setOnClick { buttonClicks++ } }
                        secondBtn = Button("Second")
                        val root = Container().apply {
                            addChild(firstBtn)
                            addChild(secondBtn)
                        }
                        Application(initialContent = root, title = "Shortcut Nav").also { app ->
                            window = app.mainWindow
                        }
                    }
                )
            )

            val buffer = CursesScreenBuffer(60, 16)
            CursesLauncher.stepFrame(driver, buffer, fullRedraw = true)

            // Focus first button via Tab (no shortcut registered yet)
            driver.enqueueInput(CursesInputEvent.Key(key = "Tab"))
            CursesLauncher.stepFrame(driver, buffer, fullRedraw = false)
            expect(CursesLauncher.focusManager.focusedHandle === firstBtn.nativeImpl?.nativeWidget).toBe(true)

            // Register shortcuts consuming Tab and ArrowRight
            val tabDisposable = window.shortcuts.register(
                KeyShortcutBinding(
                    id = "intercept-tab",
                    shortcuts = listOf(KeyShortcut.bare("Tab")),
                    action = {
                        tabShortcutHits++
                        true
                    }
                )
            )
            window.shortcuts.register(
                KeyShortcutBinding(
                    id = "intercept-right",
                    shortcuts = listOf(KeyShortcut.bare("ArrowRight")),
                    action = {
                        arrowShortcutHits++
                        true
                    }
                )
            )

            driver.enqueueInput(
                CursesInputEvent.Key(key = "Tab"),
                CursesInputEvent.Key(key = "ArrowRight")
            )
            CursesLauncher.stepFrame(driver, buffer, fullRedraw = false)
            expect(tabShortcutHits).toBe(1)
            expect(arrowShortcutHits).toBe(1)
            // Focus must remain on firstBtn (default Tab/Arrow navigation was suppressed)
            expect(CursesLauncher.focusManager.focusedHandle === firstBtn.nativeImpl?.nativeWidget).toBe(true)

            // Space shortcut suppresses default button click activation
            window.shortcuts.register(
                KeyShortcutBinding(
                    id = "play-pause",
                    shortcuts = listOf(KeyShortcut.bare(" ")),
                    action = { true }
                )
            )
            driver.enqueueInput(CursesInputEvent.Key(key = " ", code = "Space"))
            CursesLauncher.stepFrame(driver, buffer, fullRedraw = false)
            expect(buttonClicks).toBe(0)

            // Dispose Tab shortcut -> Tab moves focus to secondBtn again
            tabDisposable.dispose()
            driver.enqueueInput(CursesInputEvent.Key(key = "Tab"))
            CursesLauncher.stepFrame(driver, buffer, fullRedraw = false)
            expect(CursesLauncher.focusManager.focusedHandle === secondBtn.nativeImpl?.nativeWidget).toBe(true)

            // F11 toggles window fullscreen
            driver.enqueueInput(CursesInputEvent.Key(key = "F11"))
            CursesLauncher.stepFrame(driver, buffer, fullRedraw = false)
            expect(window.isFullscreen()).toBe(true)

            val winImpl = window.nativeImpl as CursesWindowNativeImpl
            expect(winImpl.dispatchShortcutKeyDown(KeyEvent("Escape"))).toBe(true)
            expect(window.isFullscreen()).toBe(false)
        }

        it("syncsInputFocusManagerWithCursesFocusManagerAndTextInputs") {
            lateinit var fieldA: TextField
            lateinit var fieldB: StyledTextField
            lateinit var btn: Button
            lateinit var window: Window

            val (_, driver) = CursesLauncher.launchHeadless(
                cols = 60,
                rows = 16,
                descriptor = GenericUiAppDescriptor(
                    windowTitle = "Text Input Sync",
                    applicationFactory = {
                        fieldA = TextField()
                        fieldB = StyledTextField()
                        btn = Button("OK")
                        val root = Container().apply {
                            addChild(fieldA)
                            addChild(fieldB)
                            addChild(btn)
                        }
                        Application(initialContent = root, title = "Text Input Sync").also { app ->
                            window = app.mainWindow
                        }
                    }
                )
            )

            val buffer = CursesScreenBuffer(60, 16)
            CursesLauncher.stepFrame(driver, buffer, fullRedraw = true)

            var spaceShortcutHits = 0
            window.shortcuts.register(
                KeyShortcutBinding(
                    id = "space",
                    shortcuts = listOf(KeyShortcut.bare(" ")),
                    allowInTextInput = false,
                    action = {
                        spaceShortcutHits++
                        true
                    }
                )
            )

            // Tab to fieldA -> InputFocusManager reports typing in text input
            driver.enqueueInput(CursesInputEvent.Key(key = "Tab"))
            CursesLauncher.stepFrame(driver, buffer, fullRedraw = false)
            expect(InputFocusManager.isTypingInTextInput).toBe(true)

            // Pressing space types into fieldA instead of firing shortcut
            driver.enqueueInput(CursesInputEvent.Key(key = " ", code = "Space", char = " "))
            CursesLauncher.stepFrame(driver, buffer, fullRedraw = false)
            expect(spaceShortcutHits).toBe(0)
            expect(fieldA.value).toBe(" ")

            // Tab to fieldB (StyledTextField) -> still typing
            driver.enqueueInput(CursesInputEvent.Key(key = "Tab"))
            CursesLauncher.stepFrame(driver, buffer, fullRedraw = false)
            expect(InputFocusManager.isTypingInTextInput).toBe(true)

            // Making fieldB read-only clears editable text-input focus
            fieldB.isReadOnly = true
            expect(InputFocusManager.isTypingInTextInput).toBe(false)

            // Tab to Button -> not typing, space shortcut fires
            driver.enqueueInput(
                CursesInputEvent.Key(key = "Tab"),
                CursesInputEvent.Key(key = " ", code = "Space")
            )
            CursesLauncher.stepFrame(driver, buffer, fullRedraw = false)
            expect(InputFocusManager.isTypingInTextInput).toBe(false)
            expect(spaceShortcutHits).toBe(1)
        }
    }
}
