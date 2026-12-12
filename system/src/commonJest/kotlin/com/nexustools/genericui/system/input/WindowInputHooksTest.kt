package com.nexustools.genericui.system.input

import com.nexustools.genericui.core.Disposable
import com.nexustools.genericui.event.KeyEvent
import com.nexustools.knode.jest.dsl.JestSuite
import com.nexustools.knode.jest.dsl.JestSuiteNode
import com.nexustools.knode.jest.dsl.jestSuite

@JestSuite
val windowInputHooksSuite: JestSuiteNode = jestSuite("WindowInputHooksTest") {
    beforeEach {
        WindowInputHooks.clear()
    }

    afterEach {
        WindowInputHooks.clear()
    }

    it("dispatchesGlobalKeyEventsInOrderStopsOnConsumptionAndRespectsDisposeAndClear", timeoutMs = 10_000L) {
        val spaceEvent = KeyEvent(key = " ", code = "Space", keyCode = 32)
        val shortcutEvent = KeyEvent(key = "Escape", code = "Escape", keyCode = 27)

        // Empty registry never consumes events
        expect(WindowInputHooks.dispatchGlobalKeyEvent(spaceEvent)).toBe(false)

        val log = mutableListOf<String>()
        val observerHandle = WindowInputHooks.addGlobalKeyInterceptor { ev ->
            log.add("observer:${ev.code}")
            false
        }
        val consumerHandle = WindowInputHooks.addGlobalKeyInterceptor { ev ->
            log.add("consumer:${ev.code}")
            ev.code == "Escape"
        }
        val trailingHandle = WindowInputHooks.addGlobalKeyInterceptor { ev ->
            log.add("trailing:${ev.code}")
            false
        }

        expect(observerHandle.isDisposed).toBe(false)
        expect(consumerHandle.isDisposed).toBe(false)

        // Unconsumed event propagates across all interceptors in registration order
        expect(WindowInputHooks.dispatchGlobalKeyEvent(spaceEvent)).toBe(false)
        expect(log).toEqual(listOf("observer:Space", "consumer:Space", "trailing:Space"))

        // Consumed event short-circuits subsequent interceptors
        log.clear()
        expect(WindowInputHooks.dispatchGlobalKeyEvent(shortcutEvent)).toBe(true)
        expect(log).toEqual(listOf("observer:Escape", "consumer:Escape"))

        // Disposing consumer restores propagation to trailing and is idempotent
        consumerHandle.dispose()
        consumerHandle.dispose()
        expect(consumerHandle.isDisposed).toBe(true)
        log.clear()
        expect(WindowInputHooks.dispatchGlobalKeyEvent(shortcutEvent)).toBe(false)
        expect(log).toEqual(listOf("observer:Escape", "trailing:Escape"))

        observerHandle.dispose()
        trailingHandle.dispose()
    }

    it("deduplicatesSameInterceptorInstanceAndHandlesReentrantDisposeAndClear", timeoutMs = 10_000L) {
        var hits = 0
        val sharedInterceptor: (KeyEvent) -> Boolean = {
            hits++
            false
        }
        val h1 = WindowInputHooks.addGlobalKeyInterceptor(sharedInterceptor)
        val h2 = WindowInputHooks.addGlobalKeyInterceptor(sharedInterceptor)

        val ev = KeyEvent(key = "k", code = "KeyK", keyCode = 75)
        expect(WindowInputHooks.dispatchGlobalKeyEvent(ev)).toBe(false)
        expect(hits).toEqual(1)

        // Disposing h1 decrements refCount while keeping h2 active
        h1.dispose()
        expect(h1.isDisposed).toBe(true)
        expect(h2.isDisposed).toBe(false)
        expect(WindowInputHooks.dispatchGlobalKeyEvent(ev)).toBe(false)
        expect(hits).toEqual(2)

        h2.dispose()
        expect(h2.isDisposed).toBe(true)
        expect(WindowInputHooks.dispatchGlobalKeyEvent(ev)).toBe(false)
        expect(hits).toEqual(2)

        // Reentrant self-disposal during dispatch and clear() isolation
        lateinit var selfHandle: Disposable
        var selfHits = 0
        selfHandle = WindowInputHooks.addGlobalKeyInterceptor {
            selfHits++
            selfHandle.dispose()
            true
        }
        expect(WindowInputHooks.dispatchGlobalKeyEvent(ev)).toBe(true)
        expect(selfHandle.isDisposed).toBe(true)
        expect(selfHits).toEqual(1)
        expect(WindowInputHooks.dispatchGlobalKeyEvent(ev)).toBe(false)
        expect(selfHits).toEqual(1)

        val clearedOldHandle = WindowInputHooks.addGlobalKeyInterceptor(sharedInterceptor)
        WindowInputHooks.clear()
        expect(clearedOldHandle.isDisposed).toBe(true)

        val freshHandle = WindowInputHooks.addGlobalKeyInterceptor(sharedInterceptor)
        clearedOldHandle.dispose() // stale handle dispose must not remove fresh registration
        expect(freshHandle.isDisposed).toBe(false)
        expect(WindowInputHooks.dispatchGlobalKeyEvent(ev)).toBe(false)
        expect(hits).toEqual(3)
        freshHandle.dispose()
    }
}
