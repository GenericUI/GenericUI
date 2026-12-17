package com.nexustools.genericui.event

import com.nexustools.knode.jest.dsl.JestSuite
import com.nexustools.knode.jest.dsl.JestSuiteNode
import com.nexustools.knode.jest.dsl.jestSuite

@JestSuite
val eventPropagationSuite: JestSuiteNode = jestSuite("EventPropagationTest") {
    describe("stopPropagation") {
        it("defaultsToFalseSetsFlagAndDoesNotBreakDataClassCopyOrEquality") {
            val pointerA = PointerEvent(x = 12f, y = 24f, button = 0)
            val pointerB = PointerEvent(x = 12f, y = 24f, button = 0)
            expect(pointerA.isPropagationStopped).toBe(false)
            pointerA.stopPropagation()
            expect(pointerA.isPropagationStopped).toBe(true)
            expect(pointerA == pointerB).toBe(true)

            val pointerCopy = pointerA.copy(x = 30f)
            expect(pointerCopy.x).toEqual(30f)
            expect(pointerCopy.y).toEqual(24f)
            expect(pointerCopy.isPropagationStopped).toBe(false)

            val wheelA = WheelEvent(x = 5f, y = 10f, deltaX = 0f, deltaY = -120f)
            val wheelB = wheelA.copy(deltaY = -120f)
            expect(wheelA.isPropagationStopped).toBe(false)
            expect(wheelB.isPropagationStopped).toBe(false)
            wheelA.stopPropagation()
            expect(wheelA.isPropagationStopped).toBe(true)
            expect(wheelB.isPropagationStopped).toBe(false)
            expect(wheelA == wheelB).toBe(true)

            val keyA = KeyEvent(key = "Space", code = "Space")
            val keyB = keyA.copy()
            expect(keyA.isPropagationStopped).toBe(false)
            keyA.stopPropagation()
            expect(keyA.isPropagationStopped).toBe(true)
            expect(keyB.isPropagationStopped).toBe(false)
            expect(keyA == keyB).toBe(true)
        }
    }

    describe("EventPropagation") {
        it("classifiesBubblingAndNonBubblingEventTypesWithTrimAndCaseInsensitivity") {
            for (eventType in EventPropagation.BUBBLING_EVENT_TYPES) {
                expect(EventPropagation.bubbles(eventType)).toBe(true)
            }
            expect(EventPropagation.bubbles(" PointerDown ")).toBe(true)
            expect(EventPropagation.bubbles("CLICK")).toBe(true)
            expect(EventPropagation.bubbles("Wheel")).toBe(true)
            expect(EventPropagation.bubbles("KeyUp")).toBe(true)

            for (eventType in EventPropagation.NON_BUBBLING_EVENT_TYPES) {
                expect(EventPropagation.bubbles(eventType)).toBe(false)
            }
            expect(EventPropagation.bubbles(" PointerEnter ")).toBe(false)
            expect(EventPropagation.bubbles("FOCUS")).toBe(false)
            expect(EventPropagation.bubbles("unknown_event")).toBe(false)
        }
    }
}
