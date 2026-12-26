package com.nexustools.genericui.threading

import com.nexustools.genericui.component.action.Button
import com.nexustools.genericui.core.UiTimerScheduler
import com.nexustools.knode.jest.dsl.JestSuite
import com.nexustools.knode.jest.dsl.JestSuiteNode
import com.nexustools.knode.jest.dsl.jestSuite

@JestSuite
val dualThreadUiLogicSeparationSuite: JestSuiteNode = jestSuite("DualThreadUiLogicSeparationTest") {
    beforeEach {

        GenericUiThreading.customDispatcherOverride = DefaultUiThreadDispatcherNativeImpl(isSplitThreadingEnabled = true)

    }

    afterEach {

        GenericUiThreading.customDispatcherOverride = null

    }


    it("logicCallbackRunsOnLogicThreadAndQueuesUiUpdatesToUiThread") {

        expect(GenericUiThreading.isSplitThreadingEnabled).toBe(true)
        expect(GenericUiThreading.isOnUiThread()).toBe(true)
        expect(GenericUiThreading.isOnLogicThread()).toBe(false)

        val executionOrder = mutableListOf<String>()

        GenericUiThreading.runOnLogic {
            expect(GenericUiThreading.isOnLogicThread()).toBe(true)
            expect(GenericUiThreading.isOnUiThread()).toBe(false)
            executionOrder.add("logic-start:ui=${GenericUiThreading.isOnUiThread()},logic=${GenericUiThreading.isOnLogicThread()}")

            GenericUiThreading.runOnUi {
                expect(GenericUiThreading.isOnUiThread()).toBe(true)
                expect(GenericUiThreading.isOnLogicThread()).toBe(false)
                executionOrder.add("ui-callback:ui=${GenericUiThreading.isOnUiThread()},logic=${GenericUiThreading.isOnLogicThread()}")
            }

            // Still on the Logic Thread; the UI callback must be queued until the logic frame finishes.
            expect(GenericUiThreading.isOnLogicThread()).toBe(true)
            expect(GenericUiThreading.isOnUiThread()).toBe(false)
            executionOrder.add("logic-end:ui=${GenericUiThreading.isOnUiThread()},logic=${GenericUiThreading.isOnLogicThread()}")
        }

        expect(executionOrder).toEqual(listOf(
                "logic-start:ui=false,logic=true",
                "logic-end:ui=false,logic=true",
                "ui-callback:ui=true,logic=false"
            ))

    }


    it("runOnUiSyncExecutesWithUiThreadContextAndRestoresLogicThreadContext") {

        var syncResult = ""
        GenericUiThreading.runOnLogic {
            expect(GenericUiThreading.isOnLogicThread()).toBe(true)
            expect(GenericUiThreading.isOnUiThread()).toBe(false)

            syncResult = GenericUiThreading.runOnUiSync {
                expect(GenericUiThreading.isOnUiThread()).toBe(true)
                expect(GenericUiThreading.isOnLogicThread()).toBe(false)
                "measured-on-ui"
            }

            expect(GenericUiThreading.isOnLogicThread()).toBe(true)
            expect(GenericUiThreading.isOnUiThread()).toBe(false)
        }

        expect(syncResult).toEqual("measured-on-ui")

    }


    it("componentEventsAndTimersRunOnLogicThreadAndFlushUiMutations") {

        val events = mutableListOf<String>()
        val button = Button("Run Action")
        button.onClick = {
            events.add("click-logic:ui=${GenericUiThreading.isOnUiThread()},logic=${GenericUiThreading.isOnLogicThread()}")
            GenericUiThreading.runOnUi {
                events.add("click-ui:ui=${GenericUiThreading.isOnUiThread()},logic=${GenericUiThreading.isOnLogicThread()}")
            }
        }

        button.triggerClick()

        button.setTimeout(50) {
            events.add("timer-logic:ui=${GenericUiThreading.isOnUiThread()},logic=${GenericUiThreading.isOnLogicThread()}")
            GenericUiThreading.runOnUi {
                events.add("timer-ui:ui=${GenericUiThreading.isOnUiThread()},logic=${GenericUiThreading.isOnLogicThread()}")
            }
        }
        UiTimerScheduler.advanceTimeBy(50)

        expect(events).toEqual(listOf(
                "click-logic:ui=false,logic=true",
                "click-ui:ui=true,logic=false",
                "timer-logic:ui=false,logic=true",
                "timer-ui:ui=true,logic=false"
            ))

    }


    it("webSingleLoopModeExecutesDirectlyWhenSplitThreadingDisabled") {

        GenericUiThreading.customDispatcherOverride = DefaultUiThreadDispatcherNativeImpl(isSplitThreadingEnabled = false)
        expect(GenericUiThreading.isSplitThreadingEnabled).toBe(false)

        val order = mutableListOf<String>()
        GenericUiThreading.runOnLogic {
            expect(GenericUiThreading.isOnUiThread()).toBe(true)
            expect(GenericUiThreading.isOnLogicThread()).toBe(true)
            order.add("logic-before")
            GenericUiThreading.runOnUi {
                order.add("ui-inline")
            }
            order.add("logic-after")
        }

        expect(order).toEqual(listOf("logic-before", "ui-inline", "logic-after"))

    }


    it("drainUiQueueNeverDrainsLogicTaskQueue") {

        val dispatcher = object : DefaultUiThreadDispatcherNativeImpl(isSplitThreadingEnabled = true) {
            fun queueLogic(block: () -> Unit) = enqueueLogicTask(block)
            fun queueUi(block: () -> Unit) = enqueueUiTask(block)
            fun pendingLogic() = hasPendingLogicTasks()
            fun pendingUi() = hasPendingUiTasks()
        }
        val order = mutableListOf<String>()
        dispatcher.queueUi { order.add("ui-task") }
        dispatcher.queueLogic { order.add("logic-task") }

        val uiCount = dispatcher.drainUiQueue()
        expect(uiCount).toEqual(1)
        expect(order).toEqual(listOf("ui-task"))
        expect(dispatcher.pendingUi()).toBe(false)
        expect(dispatcher.pendingLogic()).toBe(true)

        dispatcher.flushAllQueues()
        expect(order).toEqual(listOf("ui-task", "logic-task"))
        expect(dispatcher.pendingLogic()).toBe(false)

    }


    it("strictUnboundThreadReportsNotOnUiThreadWhenLogicDepthZero") {
        val dispatcher = DefaultUiThreadDispatcherNativeImpl(isSplitThreadingEnabled = true)
        expect(dispatcher.isOnUiThread()).toBe(true)
        expect(dispatcher.isOnLogicThread()).toBe(false)

        var insideLogicUi = true
        var insideLogicFlag = false
        dispatcher.dispatchToLogic {
            insideLogicUi = dispatcher.isOnUiThread()
            insideLogicFlag = dispatcher.isOnLogicThread()
        }
        expect(insideLogicUi).toBe(false)
        expect(insideLogicFlag).toBe(true)
        expect(dispatcher.isOnUiThread()).toBe(true)
        expect(dispatcher.isOnLogicThread()).toBe(false)
    }


    it("drainUiQueueExecutesPendingUiTasksInFifoOrderBeforeBlockingAction") {
        val dispatcher = object : DefaultUiThreadDispatcherNativeImpl(isSplitThreadingEnabled = true) {
            fun queueUi(block: () -> Unit) = enqueueUiTask(block)
        }
        val order = mutableListOf<String>()
        dispatcher.queueUi { order.add("ui-1") }
        dispatcher.queueUi { order.add("ui-2") }
        dispatcher.queueUi { order.add("ui-3") }

        val drained = dispatcher.drainUiQueue()
        expect(drained).toEqual(3)
        expect(order).toEqual(listOf("ui-1", "ui-2", "ui-3"))

        dispatcher.runOnUiBlocking {
            order.add("blocking-after-drain")
        }
        expect(order).toEqual(listOf("ui-1", "ui-2", "ui-3", "blocking-after-drain"))
    }
}
