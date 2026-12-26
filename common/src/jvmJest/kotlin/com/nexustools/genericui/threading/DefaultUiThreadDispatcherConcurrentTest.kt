package com.nexustools.genericui.threading

import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import com.nexustools.knode.jest.dsl.JestSuite
import com.nexustools.knode.jest.dsl.JestSuiteNode
import com.nexustools.knode.jest.dsl.jestSuite

private class ExposedDispatcher : DefaultUiThreadDispatcherNativeImpl(isSplitThreadingEnabled = true) {
    fun enqueueUi(block: () -> Unit) = enqueueUiTask(block)
    fun pollUi(): (() -> Unit)? = pollUiTask()
    fun hasUi(): Boolean = hasPendingUiTasks()
    fun enqueueLogic(block: () -> Unit) = enqueueLogicTask(block)
    fun pollLogic(): (() -> Unit)? = pollLogicTask()
    fun hasLogic(): Boolean = hasPendingLogicTasks()
}

@JestSuite
val defaultUiThreadDispatcherConcurrentSuite: JestSuiteNode = jestSuite("DefaultUiThreadDispatcherConcurrentTest") {

    it("concurrentQueueMutationsAndReadsDoNotCorruptArrayDeque") {

        val dispatcher = ExposedDispatcher()
        val workerCount = 8
        val tasksPerWorker = 1000
        val startGate = CountDownLatch(1)
        val doneGate = CountDownLatch(workerCount)
        val failures = java.util.concurrent.ConcurrentLinkedQueue<Throwable>()
        val uiExecuted = AtomicInteger(0)
        val logicExecuted = AtomicInteger(0)

        for (w in 0 until workerCount) {
            Thread({
                try {
                    startGate.await()
                    for (i in 0 until tasksPerWorker) {
                        if (w % 2 == 0) {
                            dispatcher.enqueueUi { uiExecuted.incrementAndGet() }
                            dispatcher.hasUi()
                            if (i % 3 == 0) {
                                dispatcher.pollUi()?.invoke()
                            }
                        } else {
                            dispatcher.enqueueLogic { logicExecuted.incrementAndGet() }
                            dispatcher.hasLogic()
                            if (i % 3 == 0) {
                                dispatcher.pollLogic()?.invoke()
                            }
                        }
                    }
                } catch (t: Throwable) {
                    failures.add(t)
                } finally {
                    doneGate.countDown()
                }
            }, "DispatcherQueueStress-$w").start()
        }

        startGate.countDown()
        expect(doneGate.await(15, TimeUnit.SECONDS)).toBe(true)
        expect(failures.peek()).toBeNull()

        dispatcher.flushAllQueues()
        expect(dispatcher.hasUi()).toBe(false)
        expect(dispatcher.hasLogic()).toBe(false)
        val expectedPerQueue = (workerCount / 2) * tasksPerWorker
        expect(uiExecuted.get()).toEqual(expectedPerQueue)
        expect(logicExecuted.get()).toEqual(expectedPerQueue)

    }

    it("concurrentLogicDrainDoesNotPolluteThreadIdentityAndNestedUiDrainDoesNotDeadlock", timeoutMs = 15_000L) {
        val dispatcher = ExposedDispatcher()

        // 1. Background dispatchToLogic must not pollute caller thread's isOnUiThread/isOnLogicThread or inline dispatchToUi
        val enteredLogic = CountDownLatch(1)
        val releaseLogic = CountDownLatch(1)
        val logicFailure = java.util.concurrent.atomic.AtomicReference<Throwable?>(null)
        var workerIsLogic = false
        var workerIsUi = true
        val logicThread = Thread({
            try {
                dispatcher.dispatchToLogic {
                    workerIsLogic = dispatcher.isOnLogicThread()
                    workerIsUi = dispatcher.isOnUiThread()
                    enteredLogic.countDown()
                    releaseLogic.await(5, TimeUnit.SECONDS)
                }
            } catch (t: Throwable) {
                logicFailure.set(t)
            }
        }, "ConcurrentLogicThread").apply {
            isDaemon = true
            start()
        }

        expect(enteredLogic.await(5, TimeUnit.SECONDS)).toBe(true)
        expect(dispatcher.isOnUiThread()).toBe(true)
        expect(dispatcher.isOnLogicThread()).toBe(false)
        var inlineUiRan = false
        dispatcher.dispatchToUi { inlineUiRan = true }
        expect(inlineUiRan).toBe(true)

        releaseLogic.countDown()
        logicThread.join(5_000L)
        expect(logicFailure.get()).toBeNull()
        expect(workerIsLogic).toBe(true)
        expect(workerIsUi).toBe(false)

        // 2. Active dispatchToUi on Thread A waiting on Thread B while Thread B calls runOnUiBlocking { dispatchToUi } must NOT deadlock
        val workerStart = CountDownLatch(1)
        val workerDone = CountDownLatch(1)
        val workerFailure = java.util.concurrent.atomic.AtomicReference<Throwable?>(null)
        var nestedRan = false
        val workerThread = Thread({
            try {
                expect(workerStart.await(5, TimeUnit.SECONDS)).toBe(true)
                dispatcher.runOnUiBlocking {
                    dispatcher.dispatchToUi {
                        nestedRan = true
                    }
                }
            } catch (t: Throwable) {
                workerFailure.set(t)
            } finally {
                workerDone.countDown()
            }
        }, "ConcurrentUiBlockingWorkerThread").apply {
            isDaemon = true
            start()
        }

        dispatcher.dispatchToUi {
            workerStart.countDown()
            expect(workerDone.await(5, TimeUnit.SECONDS)).toBe(true)
        }
        workerThread.join(5_000L)
        dispatcher.flushAllQueues()
        expect(workerFailure.get()).toBeNull()
        expect(nestedRan).toBe(true)
    }

    it("unboundBackgroundThreadReportsIsOnUiThreadFalseAndDrainsFifoBeforeRunOnUiBlocking", timeoutMs = 15_000L) {
        val dispatcher = ExposedDispatcher()
        val unboundUiResult = java.util.concurrent.atomic.AtomicBoolean(true)
        val unboundLogicResult = java.util.concurrent.atomic.AtomicBoolean(true)
        val checkDone = CountDownLatch(1)
        val failure = java.util.concurrent.atomic.AtomicReference<Throwable?>(null)

        val unboundThread = Thread({
            try {
                // Non-bound thread with logicExecutionDepth == 0 must NOT claim UI thread ownership
                unboundUiResult.set(dispatcher.isOnUiThread())
                unboundLogicResult.set(dispatcher.isOnLogicThread())
            } catch (t: Throwable) {
                failure.set(t)
            } finally {
                checkDone.countDown()
            }
        }, "UnboundCheckThread").apply {
            isDaemon = true
            start()
        }

        expect(checkDone.await(5, TimeUnit.SECONDS)).toBe(true)
        unboundThread.join(5_000L)
        expect(failure.get()).toBeNull()
        expect(unboundUiResult.get()).toBe(false)
        expect(unboundLogicResult.get()).toBe(false)

        // Verify FIFO drainUiQueue() completes queued UI tasks before runOnUiBlocking runs
        val order = mutableListOf<String>()
        dispatcher.enqueueUi { order.add("first") }
        dispatcher.enqueueUi { order.add("second") }
        dispatcher.enqueueUi { order.add("third") }
        val drained = dispatcher.drainUiQueue()
        expect(drained).toEqual(3)
        dispatcher.runOnUiBlocking {
            order.add("blocking")
        }
        expect(order).toEqual(listOf("first", "second", "third", "blocking"))
    }
}
