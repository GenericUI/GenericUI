package com.nexustools.genericui.curses

import com.nexustools.genericui.curses.core.CursesLauncher
import com.nexustools.genericui.curses.core.CursesWidgetHandle
import com.nexustools.genericui.curses.terminal.CursesInputEvent
import com.nexustools.genericui.event.KeyEvent
import com.nexustools.genericui.event.PointerEvent
import com.nexustools.genericui.event.WheelEvent
import com.nexustools.knode.jest.dsl.JestSuite
import com.nexustools.knode.jest.dsl.JestSuiteNode
import com.nexustools.knode.jest.dsl.jestSuite

@JestSuite
val cursesEventBubblingSuite: JestSuiteNode = jestSuite("CursesEventBubblingTest") {

    beforeEach {
        CursesLauncher.resetRuntimeState()
    }

    afterEach {
        CursesLauncher.resetRuntimeState()
    }

    describe("CursesEventBubbling") {
        it("bubblesAllNineInputEventTypesFromChildToParentToRoot") {
            val root = CursesWidgetHandle("root").apply {
                cellX = 0; cellY = 0; cellW = 80; cellH = 24
            }
            val parent = CursesWidgetHandle("parent").apply {
                cellX = 2; cellY = 2; cellW = 40; cellH = 12
            }
            val child = CursesWidgetHandle("child").apply {
                cellX = 4; cellY = 4; cellW = 10; cellH = 2
                isFocusable = true
            }
            root.addChild(parent)
            parent.addChild(child)
            CursesLauncher.registerRootHandle(root)
            CursesLauncher.focusManager.focus(child)

            val log = mutableListOf<String>()

            fun attachAll(node: CursesWidgetHandle, label: String) {
                node.onPointerDown = { log += "$label:pointerdown" }
                node.onPointerMove = { log += "$label:pointermove" }
                node.onPointerUp = { log += "$label:pointerup" }
                node.onClick = { log += "$label:click" }
                node.onDoubleClick = { log += "$label:dblclick" }
                node.onContextMenu = { log += "$label:contextmenu" }
                node.onWheel = { log += "$label:wheel" }
                node.onKeyDown = { log += "$label:keydown" }
                node.onKeyUp = { log += "$label:keyup" }
            }

            attachAll(child, "child")
            attachAll(parent, "parent")
            attachAll(root, "root")

            CursesLauncher.dispatchInputEvent(
                CursesInputEvent.Mouse(x = 5, y = 4, button = 0, action = CursesInputEvent.MouseAction.PRESS)
            )
            expect(log).toEqual(listOf("child:pointerdown", "parent:pointerdown", "root:pointerdown"))
            expect(CursesLauncher.focusManager.focusedHandle).toBe(child)
            log.clear()

            CursesLauncher.dispatchInputEvent(
                CursesInputEvent.Mouse(x = 5, y = 4, button = 0, action = CursesInputEvent.MouseAction.MOVE)
            )
            expect(log).toEqual(listOf("child:pointermove", "parent:pointermove", "root:pointermove"))
            log.clear()

            CursesLauncher.dispatchInputEvent(
                CursesInputEvent.Mouse(x = 5, y = 4, button = 0, action = CursesInputEvent.MouseAction.RELEASE)
            )
            expect(log).toEqual(
                listOf(
                    "child:pointerup", "parent:pointerup", "root:pointerup",
                    "child:click", "parent:click", "root:click"
                )
            )
            log.clear()

            CursesLauncher.dispatchDoubleClick(child)
            expect(log).toEqual(listOf("child:dblclick", "parent:dblclick", "root:dblclick"))
            log.clear()

            CursesLauncher.dispatchInputEvent(
                CursesInputEvent.Mouse(x = 5, y = 4, button = 2, action = CursesInputEvent.MouseAction.PRESS)
            )
            expect(log).toEqual(
                listOf(
                    "child:pointerdown", "parent:pointerdown", "root:pointerdown",
                    "child:contextmenu", "parent:contextmenu", "root:contextmenu"
                )
            )
            log.clear()

            CursesLauncher.dispatchInputEvent(
                CursesInputEvent.Mouse(x = 5, y = 4, button = 0, action = CursesInputEvent.MouseAction.WHEEL_DOWN)
            )
            expect(log).toEqual(listOf("child:wheel", "parent:wheel", "root:wheel"))
            log.clear()

            CursesLauncher.dispatchInputEvent(CursesInputEvent.Key(key = "a", char = "a"))
            expect(log).toEqual(
                listOf(
                    "child:keydown", "parent:keydown", "root:keydown",
                    "child:keyup", "parent:keyup", "root:keyup"
                )
            )
        }

        it("haltsBubblingOnStopPropagationForPointerWheelAndKeyEvents") {
            val root = CursesWidgetHandle("root").apply { cellW = 80; cellH = 24 }
            val parent = CursesWidgetHandle("parent").apply { cellW = 40; cellH = 12 }
            val child = CursesWidgetHandle("child").apply { cellW = 10; cellH = 2 }
            root.addChild(parent)
            parent.addChild(child)

            val log = mutableListOf<String>()
            child.onPointerDown = { log += "child:down" }
            parent.onPointerDown = { ev ->
                log += "parent:down"
                ev.stopPropagation()
            }
            root.onPointerDown = { log += "root:down" }

            val pe = PointerEvent(x = 8f, y = 16f, button = 0)
            val stoppedPointer = CursesLauncher.dispatchPointerDown(child, pe)
            expect(stoppedPointer).toBe(true)
            expect(pe.isPropagationStopped).toBe(true)
            expect(log).toEqual(listOf("child:down", "parent:down"))
            log.clear()

            child.onWheel = { ev ->
                log += "child:wheel"
                ev.stopPropagation()
            }
            parent.onWheel = { log += "parent:wheel" }
            root.onWheel = { log += "root:wheel" }

            val we = WheelEvent(x = 8f, y = 16f, deltaX = 0f, deltaY = -1f)
            expect(CursesLauncher.dispatchWheel(child, we)).toBe(true)
            expect(we.isPropagationStopped).toBe(true)
            expect(log).toEqual(listOf("child:wheel"))
            log.clear()

            child.onKeyDown = { log += "child:keydown" }
            parent.onKeyDown = { ev ->
                log += "parent:keydown"
                ev.stopPropagation()
            }
            root.onKeyDown = { log += "root:keydown" }

            val ke = KeyEvent(key = "Enter", code = "Enter")
            expect(CursesLauncher.dispatchKeyDown(child, ke)).toBe(true)
            expect(ke.isPropagationStopped).toBe(true)
            expect(log).toEqual(listOf("child:keydown", "parent:keydown"))
        }

        it("keepsPointerEnterAndPointerLeaveStrictlyNonBubbling") {
            val root = CursesWidgetHandle("root").apply { cellX = 0; cellY = 0; cellW = 80; cellH = 24 }
            val parent = CursesWidgetHandle("parent").apply { cellX = 2; cellY = 2; cellW = 40; cellH = 12 }
            val child = CursesWidgetHandle("child").apply { cellX = 4; cellY = 4; cellW = 10; cellH = 2 }
            root.addChild(parent)
            parent.addChild(child)
            CursesLauncher.registerRootHandle(root)

            val log = mutableListOf<String>()
            child.onPointerEnter = { log += "child:enter" }
            parent.onPointerEnter = { log += "parent:enter" }
            root.onPointerEnter = { log += "root:enter" }
            child.onPointerLeave = { log += "child:leave" }
            parent.onPointerLeave = { log += "parent:leave" }
            root.onPointerLeave = { log += "root:leave" }

            CursesLauncher.dispatchInputEvent(
                CursesInputEvent.Mouse(x = 5, y = 4, button = 0, action = CursesInputEvent.MouseAction.MOVE)
            )
            expect(log).toEqual(listOf("child:enter"))
            log.clear()

            CursesLauncher.dispatchInputEvent(
                CursesInputEvent.Mouse(x = 3, y = 3, button = 0, action = CursesInputEvent.MouseAction.MOVE)
            )
            expect(log).toEqual(listOf("child:leave", "parent:enter"))
        }
    }
}
