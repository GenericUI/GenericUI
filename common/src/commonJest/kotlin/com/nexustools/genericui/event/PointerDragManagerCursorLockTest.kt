package com.nexustools.genericui.event

import com.nexustools.genericui.component.layout.Container
import com.nexustools.genericui.enums.css.CssCursor
import com.nexustools.genericui.style.css.CssCursorValue
import com.nexustools.knode.jest.dsl.JestSuite
import com.nexustools.knode.jest.dsl.JestSuiteNode
import com.nexustools.knode.jest.dsl.jestSuite

@JestSuite
val pointerDragManagerCursorLockSuite: JestSuiteNode = jestSuite("PointerDragManagerCursorLockTest") {
    afterEach {

        PointerDragManager.cancelActiveDrag()

    }


    it("testStartDragDefaultAndOptOutCursorLocking") {

        val target = Container("drag-target")
        val events = mutableListOf<Triple<Boolean, CssCursorValue?, PointerDragKind?>>()
        val listener: (Boolean, CssCursorValue?, PointerDragKind?) -> Unit = { locked, cursor, kind ->
            events.add(Triple(locked, cursor, kind))
        }
        PointerDragManager.addCursorLockListener(listener)

        try {
            val defaultSession = PointerDragManager.startDrag(
                target = target,
                initialEvent = PointerEvent(10f, 20f),
                lockedCursor = CssCursor.POINTER,
                onDragMove = {}
            )
            expect(defaultSession.lockCursor).toBe(true)
            expect(defaultSession.kind).toEqual(PointerDragKind.COMPONENT)
            expect(defaultSession.lockedCursor).toEqual(CssCursor.POINTER)
            expect(PointerDragManager.isDragging(target)).toBe(true)
            expect(PointerDragManager.isCursorLocked).toBe(true)
            expect(PointerDragManager.lockedCursor).toEqual(CssCursor.POINTER)
            expect(PointerDragManager.activeKind).toEqual(PointerDragKind.COMPONENT)
            expect(events).toEqual(listOf(Triple<Boolean, CssCursorValue?, PointerDragKind?>(true, CssCursor.POINTER, PointerDragKind.COMPONENT)))

            expect(PointerDragManager.notifyGlobalPointerUp(PointerEvent(30f, 40f))).toBe(true)
            expect(PointerDragManager.isDragging).toBe(false)
            expect(PointerDragManager.isCursorLocked).toBe(false)
            expect(PointerDragManager.lockedCursor).toBeNull()
            expect(PointerDragManager.activeKind).toBeNull()
            expect(events).toEqual(listOf(
                    Triple<Boolean, CssCursorValue?, PointerDragKind?>(true, CssCursor.POINTER, PointerDragKind.COMPONENT),
                    Triple<Boolean, CssCursorValue?, PointerDragKind?>(false, null, null)
                ))

            events.clear()
            val unlockedSession = PointerDragManager.startDrag(
                target = target,
                initialEvent = PointerEvent(5f, 5f),
                lockedCursor = CssCursor.GRABBING,
                lockCursor = false,
                onDragMove = {}
            )
            expect(unlockedSession.lockCursor).toBe(false)
            expect(PointerDragManager.isDragging(target)).toBe(true)
            expect(PointerDragManager.isCursorLocked).toBe(false)
            expect(PointerDragManager.lockedCursor).toBeNull()
            expect(PointerDragManager.activeKind).toEqual(PointerDragKind.COMPONENT)
            expect(events.isEmpty()).toBe(true)

            expect(PointerDragManager.cancelActiveDrag()).toBe(true)
            expect(PointerDragManager.isDragging).toBe(false)
            expect(events.isEmpty()).toBe(true)
        } finally {
            PointerDragManager.removeCursorLockListener(listener)
            target.dispose()
        }

    }


    it("testWindowMoveResizeSessionTransitionsAndListenerRemoval") {

        val target = Container("window-drag-target")
        val events = mutableListOf<Triple<Boolean, CssCursorValue?, PointerDragKind?>>()
        val listener: (Boolean, CssCursorValue?, PointerDragKind?) -> Unit = { locked, cursor, kind ->
            events.add(Triple(locked, cursor, kind))
        }
        PointerDragManager.addCursorLockListener(listener)

        try {
            var moveEndedCancelled: Boolean? = null
            val moveSession = PointerDragManager.startWindowMoveDrag(
                windowTarget = null,
                initialEvent = PointerEvent(100f, 12f),
                onDragEnd = { _, cancelled -> moveEndedCancelled = cancelled }
            )
            expect(moveSession.target).toBeNull()
            expect(moveSession.kind).toEqual(PointerDragKind.WINDOW_MOVE)
            expect(moveSession.lockCursor).toBe(true)
            expect(PointerDragManager.isDragging).toBe(true)
            expect(PointerDragManager.isDragging(target)).toBe(false)
            expect(PointerDragManager.isCursorLocked).toBe(true)
            expect(PointerDragManager.lockedCursor).toEqual(CssCursor.DEFAULT)
            expect(PointerDragManager.activeKind).toEqual(PointerDragKind.WINDOW_MOVE)
            expect(PointerDragManager.notifyGlobalPointerMove(PointerEvent(115f, 18f))).toBe(true)

            // Replacing active window move drag with window resize drag ends previous session cleanly
            var resizeEndedCancelled: Boolean? = null
            val resizeSession = PointerDragManager.startWindowResizeDrag(
                windowTarget = null,
                initialEvent = PointerEvent(800f, 600f),
                lockedCursor = CssCursor.NWSE_RESIZE,
                onDragEnd = { _, cancelled -> resizeEndedCancelled = cancelled }
            )
            expect(moveEndedCancelled).toEqual(true)
            expect(moveSession.isActive).toBe(false)
            expect(resizeSession.isActive).toBe(true)
            expect(PointerDragManager.activeKind).toEqual(PointerDragKind.WINDOW_RESIZE)
            expect(PointerDragManager.lockedCursor).toEqual(CssCursor.NWSE_RESIZE)
            expect(PointerDragManager.isCursorLocked).toBe(true)

            // Cancelling active resize drag notifies unlock
            expect(PointerDragManager.cancelActiveDrag()).toBe(true)
            expect(resizeEndedCancelled).toEqual(true)
            expect(PointerDragManager.isCursorLocked).toBe(false)
            expect(PointerDragManager.lockedCursor).toBeNull()
            expect(PointerDragManager.activeKind).toBeNull()

            expect(events).toEqual(listOf(
                    Triple<Boolean, CssCursorValue?, PointerDragKind?>(true, CssCursor.DEFAULT, PointerDragKind.WINDOW_MOVE),
                    Triple<Boolean, CssCursorValue?, PointerDragKind?>(false, null, null),
                    Triple<Boolean, CssCursorValue?, PointerDragKind?>(true, CssCursor.NWSE_RESIZE, PointerDragKind.WINDOW_RESIZE),
                    Triple<Boolean, CssCursorValue?, PointerDragKind?>(false, null, null)
                ))

            // Removing listener stops further notifications
            events.clear()
            PointerDragManager.removeCursorLockListener(listener)
            PointerDragManager.startDrag(
                target = target,
                lockedCursor = CssCursor.MOVE,
                onDragMove = {}
            )
            expect(PointerDragManager.isCursorLocked).toBe(true)
            PointerDragManager.cancelActiveDrag()
            expect(events.isEmpty()).toBe(true)
        } finally {
            PointerDragManager.removeCursorLockListener(listener)
            target.dispose()
        }

    }


    it("testDisposedTargetAutoCancelsAndUnlocksCursor") {

        val target = Container("disposable-target")
        val events = mutableListOf<Triple<Boolean, CssCursorValue?, PointerDragKind?>>()
        val listener: (Boolean, CssCursorValue?, PointerDragKind?) -> Unit = { locked, cursor, kind ->
            events.add(Triple(locked, cursor, kind))
        }
        PointerDragManager.addCursorLockListener(listener)

        try {
            var endedCancelled: Boolean? = null
            PointerDragManager.startDrag(
                target = target,
                lockedCursor = CssCursor.EW_RESIZE,
                onDragMove = {},
                onDragEnd = { _, cancelled -> endedCancelled = cancelled }
            )
            expect(PointerDragManager.isCursorLocked).toBe(true)
            target.dispose()
            expect(PointerDragManager.isDragging).toBe(false)
            expect(endedCancelled).toEqual(true)
            expect(PointerDragManager.isCursorLocked).toBe(false)
            expect(events).toEqual(listOf(
                    Triple<Boolean, CssCursorValue?, PointerDragKind?>(true, CssCursor.EW_RESIZE, PointerDragKind.COMPONENT),
                    Triple<Boolean, CssCursorValue?, PointerDragKind?>(false, null, null)
                ))
        } finally {
            PointerDragManager.removeCursorLockListener(listener)
            if (!target.isDisposed) target.dispose()
        }

    }
}
