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
}
