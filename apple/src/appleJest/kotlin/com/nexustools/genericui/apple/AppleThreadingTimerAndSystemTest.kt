package com.nexustools.genericui.apple

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.launch
import com.nexustools.knode.jest.dsl.JestSuite
import com.nexustools.knode.jest.dsl.JestSuiteNode
import com.nexustools.knode.jest.dsl.jestSuite

@JestSuite
val appleThreadingTimerAndSystemSuite: JestSuiteNode = jestSuite("AppleThreadingTimerAndSystemTest") {

    it("uiThreadDispatcherSeparatesUiAndLogicQueuesSafely") {

        var drainCount = 0
        val dispatcher = AppleUiThreadDispatcherNativeImpl(
            isSplitDispatchActive = { true },
            onUiDrainComplete = { drainCount++ }
        )

        var logicWasLogicThread = false
        var logicWasNotUiThread = false
        var blockingUiRanOnUiThread = false
        var asyncDispatchedRan = false

        dispatcher.dispatchToLogic {
            logicWasLogicThread = dispatcher.isOnLogicThread()
            logicWasNotUiThread = !dispatcher.isOnUiThread()
            val value = dispatcher.runOnUiBlocking {
                blockingUiRanOnUiThread = dispatcher.isOnUiThread() && !dispatcher.isOnLogicThread()
                123
            }
            expect(value).toEqual(123)
        }

        dispatcher.dispatchToLogicAsync {
            asyncDispatchedRan = dispatcher.isOnLogicThread()
        }

        val coroutineDone = CompletableDeferred<Boolean>()
        dispatcher.logicScope.launch {
            coroutineDone.complete(dispatcher.isOnLogicThread())
        }

        dispatcher.flushAllQueues()
        expect(coroutineDone.await()).toBe(true)
        expect(logicWasLogicThread).toBe(true)
        expect(logicWasNotUiThread).toBe(true)
        expect(blockingUiRanOnUiThread).toBe(true)
        expect(asyncDispatchedRan).toBe(true)
        expect(drainCount >= 1).toBe(true)

    }


    it("gcdUiTimerFiresTimeoutsIntervalsAndCancelsCleanly") {

        val timer = AppleUiTimerNativeImpl()
        try {
            var timeoutFired = false
            var cancelledFired = false
            var intervalCount = 0

            timer.setTimeout(25) { timeoutFired = true }
            val toCancel = timer.setTimeout(25) { cancelledFired = true }
            val intervalId = timer.setInterval(20) { intervalCount++ }

            timer.clearTimer(toCancel)
            timer.advanceTimeBy(95)

            expect(timeoutFired).toBe(true)
            expect(cancelledFired).toBe(false)
            expect(intervalCount >= 2).toBe(true)

            val beforeClear = intervalCount
            timer.clearInterval(intervalId)
            timer.advanceTimeBy(50)
            expect(intervalCount).toEqual(beforeClear)

            var flushedOneShot = false
            timer.setTimeout(5000) { flushedOneShot = true }
            expect(timer.flushAll()).toEqual(1)
            expect(flushedOneShot).toBe(true)
        } finally {
            timer.dispose()
        }

    }


    it("networkMonitorOperatesSafely") {

        val monitor = AppleNetworkMonitorNativeImpl()
        try {
            monitor.setOnConnectivityChanged { _ -> }
            // Must return cleanly without crashing or blocking indefinitely in headless environments.
            monitor.isOnline()
            expect(monitor.isDisposed).toBe(false)
        } finally {
            monitor.dispose()
            expect(monitor.isDisposed).toBe(true)
        }

    }

    it("drainUiQueueIgnoresReentrantDrainAndFlushCalls") {

        var drainCompleteCount = 0
        val dispatcher = AppleUiThreadDispatcherNativeImpl(
            isSplitDispatchActive = { true },
            onUiDrainComplete = { drainCompleteCount++ }
        )

        val executionOrder = mutableListOf<String>()
        var reentrantDrainCount = -1
        dispatcher.dispatchToUi {
            executionOrder.add("task1-start")
            reentrantDrainCount = dispatcher.drainUiQueue()
            dispatcher.flushAllQueues()
            executionOrder.add("task1-end")
        }
        dispatcher.dispatchToUi {
            executionOrder.add("task2")
        }

        val drained = if (platform.Foundation.NSThread.isMainThread) {
            dispatcher.drainUiQueue()
        } else {
            var count = 0
            dispatcher.runOnUiBlocking {
                count = dispatcher.drainUiQueue()
            }
            count
        }

        expect(reentrantDrainCount).toBe(0)
        expect(drained).toBe(2)
        expect(executionOrder).toEqual(listOf("task1-start", "task1-end", "task2"))
        expect(drainCompleteCount).toBe(1)

    }

    it("drainUiQueueResetsActiveFlagAndContinuesRemainingTasksAfterException") {

        var drainCompleteCount = 0
        val dispatcher = AppleUiThreadDispatcherNativeImpl(
            isSplitDispatchActive = { true },
            onUiDrainComplete = { drainCompleteCount++ }
        )

        val executionOrder = mutableListOf<String>()
        dispatcher.dispatchToUi {
            executionOrder.add("failing-task")
            throw IllegalStateException("synthetic ui task failure")
        }
        dispatcher.dispatchToUi {
            executionOrder.add("remaining-task")
        }

        var caughtMessage: String? = null
        try {
            if (platform.Foundation.NSThread.isMainThread) {
                dispatcher.drainUiQueue()
            } else {
                dispatcher.runOnUiBlocking {
                    dispatcher.drainUiQueue()
                }
            }
        } catch (err: IllegalStateException) {
            caughtMessage = err.message
        }

        expect(caughtMessage).toBe("synthetic ui task failure")
        expect(executionOrder).toEqual(listOf("failing-task"))

        val drainedAfterError = if (platform.Foundation.NSThread.isMainThread) {
            dispatcher.drainUiQueue()
        } else {
            var count = 0
            dispatcher.runOnUiBlocking {
                count = dispatcher.drainUiQueue()
            }
            count
        }

        expect(drainedAfterError).toBe(1)
        expect(executionOrder).toEqual(listOf("failing-task", "remaining-task"))
        expect(drainCompleteCount >= 1).toBe(true)

    }
}
