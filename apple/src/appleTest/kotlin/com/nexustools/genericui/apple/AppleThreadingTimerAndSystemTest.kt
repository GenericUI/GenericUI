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


    it("networkMonitorAndNotificationManagerOperateSafely") {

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

        val notifications = AppleNotificationManagerNativeImpl()
        try {
            expect(notifications.isBundleNotificationCenterAvailable).toBe(false)
            notifications.registerChannel(
                com.nexustools.genericui.component.system.NotificationChannel("alerts", "Alerts", highImportance = true)
            )
            notifications.showNotification(
                com.nexustools.genericui.component.system.Notification(
                    id = "n1",
                    channelId = "alerts",
                    title = "Build Ready",
                    body = "GenericUI Apple tests running",
                    actions = listOf("open" to "Open")
                )
            )
            expect(notifications.activeNotificationCount()).toEqual(1)
            notifications.cancelNotification("n1")
            expect(notifications.activeNotificationCount()).toEqual(0)
        } finally {
            notifications.dispose()
            expect(notifications.isDisposed).toBe(true)
        }

    }
}
