@file:OptIn(
    kotlinx.cinterop.ExperimentalForeignApi::class,
    kotlin.concurrent.atomics.ExperimentalAtomicApi::class,
    kotlin.experimental.ExperimentalNativeApi::class
)

package com.nexustools.genericui.apple

import com.nexustools.genericui.threading.UiThreadDispatcherNativeImpl
import kotlinx.cinterop.COpaquePointer
import kotlinx.cinterop.IntVar
import kotlinx.cinterop.alloc
import kotlinx.cinterop.free
import kotlinx.cinterop.nativeHeap
import kotlinx.cinterop.ptr
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Runnable
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import platform.CoreFoundation.CFRunLoopGetMain
import platform.CoreFoundation.CFRunLoopRunInMode
import platform.CoreFoundation.CFRunLoopWakeUp
import platform.CoreFoundation.kCFRunLoopDefaultMode
import platform.Foundation.NSCondition
import platform.Foundation.NSDate
import platform.Foundation.NSThread
import platform.Foundation.dateWithTimeIntervalSinceNow
import platform.darwin.DISPATCH_TIME_FOREVER
import platform.darwin.dispatch_async
import platform.darwin.dispatch_get_main_queue
import platform.darwin.dispatch_get_specific
import platform.darwin.dispatch_queue_create
import platform.darwin.dispatch_queue_set_specific
import platform.darwin.dispatch_semaphore_create
import platform.darwin.dispatch_semaphore_signal
import platform.darwin.dispatch_semaphore_wait
import kotlin.concurrent.atomics.AtomicBoolean
import kotlin.coroutines.CoroutineContext
import kotlin.native.ref.createCleaner
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.TimeSource

class AppleUiThreadDispatcherNativeImpl(
    private val isSplitDispatchActive: () -> Boolean = { true },
    private val onUiDrainComplete: (() -> Unit)? = null
) : UiThreadDispatcherNativeImpl {
    private val stateCondition = NSCondition()
    private val uiPendingTasks = ArrayDeque<() -> Unit>()
    private val uiDrainScheduled = AtomicBoolean(false)
    private val uiDrainActive = AtomicBoolean(false)
    private var inFlightLogicCount = 0
    private var drainedLogicCounter = 0
    private var mainThreadWaiters = 0

    // Unique pointer key attached to the serial logic GCD queue for O(1) thread identity checks.
    private val logicSpecificStorage: IntVar = nativeHeap.alloc()
    @Suppress("unused")
    private val logicSpecificCleaner = createCleaner(logicSpecificStorage) { ptr ->
        nativeHeap.free(ptr)
    }
    private val logicSpecificKey: COpaquePointer = logicSpecificStorage.rawPtr.let {
        @Suppress("CAST_NEVER_SUCCEEDS")
        logicSpecificStorage.ptr
    }

    private val logicQueue = dispatch_queue_create("com.nexustools.genericui.apple.logic", null).also { queue ->
        dispatch_queue_set_specific(queue, logicSpecificKey, logicSpecificKey, null)
    }

    override val isSplitThreadingEnabled: Boolean
        get() = isSplitDispatchActive()

    override val uiDispatcher: CoroutineDispatcher = object : CoroutineDispatcher() {
        override fun isDispatchNeeded(context: CoroutineContext): Boolean {
            return !isOnUiThread()
        }

        override fun dispatch(context: CoroutineContext, block: Runnable) {
            dispatchToUi { block.run() }
        }
    }

    override val logicDispatcher: CoroutineDispatcher = object : CoroutineDispatcher() {
        override fun isDispatchNeeded(context: CoroutineContext): Boolean {
            return !isOnLogicThread()
        }

        override fun dispatch(context: CoroutineContext, block: Runnable) {
            dispatchToLogic { block.run() }
        }
    }

    override val logicScope: CoroutineScope = CoroutineScope(SupervisorJob() + logicDispatcher)

    override fun isOnUiThread(): Boolean {
        if (!isSplitThreadingEnabled) return true
        return NSThread.isMainThread
    }

    override fun isOnLogicThread(): Boolean {
        if (!isSplitThreadingEnabled) return true
        return dispatch_get_specific(logicSpecificKey) == logicSpecificKey
    }

    override fun dispatchToUi(block: () -> Unit) {
        if (!isSplitThreadingEnabled && NSThread.isMainThread) {
            block()
            onUiDrainComplete?.invoke()
            return
        }
        val (shouldSchedule, wakeMain) = withStateLock {
            uiPendingTasks.addLast(block)
            val schedule = uiDrainScheduled.compareAndSet(expectedValue = false, newValue = true)
            stateCondition.broadcast()
            schedule to (mainThreadWaiters > 0)
        }
        if (shouldSchedule) {
            dispatch_async(dispatch_get_main_queue()) {
                drainUiQueueOnMain()
            }
        }
        if (wakeMain) {
            CFRunLoopGetMain()?.let { CFRunLoopWakeUp(it) }
        }
    }

    override fun <T> runOnUiBlocking(block: () -> T): T {
        if (NSThread.isMainThread || !isSplitThreadingEnabled) {
            drainUiQueueOnMain()
            return block()
        }

        val sem = dispatch_semaphore_create(0)
        var resultBox: Result<T>? = null
        dispatchToUi {
            try {
                resultBox = Result.success(block())
            } catch (t: Throwable) {
                resultBox = Result.failure(t)
            } finally {
                sem?.let { dispatch_semaphore_signal(it) }
            }
        }
        if (sem != null) {
            dispatch_semaphore_wait(sem, DISPATCH_TIME_FOREVER)
        }
        return resultBox!!.getOrThrow()
    }

    override fun dispatchToLogic(block: () -> Unit) {
        if (!isSplitThreadingEnabled || isOnLogicThread()) {
            block()
            return
        }
        withStateLock {
            inFlightLogicCount++
        }
        dispatch_async(logicQueue) {
            try {
                block()
            } finally {
                finishLogicTask()
            }
        }
    }

    override fun dispatchToLogicAsync(block: suspend CoroutineScope.() -> Unit) {
        if (!isSplitThreadingEnabled) {
            logicScope.launch {
                block()
            }
            return
        }
        withStateLock {
            inFlightLogicCount++
        }
        logicScope.launch {
            try {
                block()
            } finally {
                finishLogicTask()
            }
        }
    }

    override fun drainUiQueue(): Int {
        if (!NSThread.isMainThread && isSplitThreadingEnabled) {
            // Drain on main thread synchronously only when safe; otherwise leave for main queue.
            return runOnUiBlocking { drainUiQueueOnMain() }
        }
        return drainUiQueueOnMain()
    }

    private fun drainUiQueueOnMain(): Int {
        if (!uiDrainActive.compareAndSet(expectedValue = false, newValue = true)) {
            return 0
        }
        var executed = 0
        var completedNormally = false
        try {
            while (true) {
                val next = withStateLock {
                    if (uiPendingTasks.isEmpty()) {
                        uiDrainActive.store(false)
                        uiDrainScheduled.store(false)
                        stateCondition.broadcast()
                        null
                    } else {
                        uiPendingTasks.removeFirst()
                    }
                } ?: break
                try {
                    next.invoke()
                } finally {
                    executed++
                }
            }
            completedNormally = true
        } finally {
            val reschedule = if (!completedNormally) {
                withStateLock {
                    uiDrainActive.store(false)
                    if (uiPendingTasks.isEmpty()) {
                        uiDrainScheduled.store(false)
                        stateCondition.broadcast()
                        false
                    } else {
                        uiDrainScheduled.store(true)
                        true
                    }
                }
            } else {
                false
            }
            if (reschedule) {
                dispatch_async(dispatch_get_main_queue()) {
                    drainUiQueueOnMain()
                }
            }
            if (executed > 0) {
                onUiDrainComplete?.invoke()
                withStateLock {
                    if (uiPendingTasks.isEmpty()) {
                        stateCondition.broadcast()
                    }
                }
            }
        }
        return executed
    }

    override fun drainLogicQueue(): Int {
        if (isOnLogicThread()) {
            return 0
        }
        val startCount = withStateLock { drainedLogicCounter }
        awaitCondition { inFlightLogicCount <= 0 }
        val endCount = withStateLock { drainedLogicCounter }
        return (endCount - startCount).coerceAtLeast(0)
    }

    override fun flushAllQueues() {
        if (NSThread.isMainThread && uiDrainActive.load()) {
            return
        }
        val onLogic = isOnLogicThread()
        awaitCondition {
            uiPendingTasks.isEmpty() && (onLogic || inFlightLogicCount <= 0)
        }
    }

    private inline fun <T> withStateLock(block: () -> T): T {
        stateCondition.lock()
        try {
            return block()
        } finally {
            stateCondition.unlock()
        }
    }

    private fun finishLogicTask() {
        val wakeMain = withStateLock {
            if (inFlightLogicCount > 0) inFlightLogicCount--
            drainedLogicCounter++
            stateCondition.broadcast()
            inFlightLogicCount == 0 && mainThreadWaiters > 0
        }
        if (wakeMain) {
            dispatch_async(dispatch_get_main_queue()) {}
            CFRunLoopGetMain()?.let { CFRunLoopWakeUp(it) }
        }
    }

    private fun awaitCondition(timeoutMs: Long = 10_000L, predicate: () -> Boolean) {
        if (NSThread.isMainThread) {
            val deadline = TimeSource.Monotonic.markNow() + timeoutMs.milliseconds
            while (TimeSource.Monotonic.markNow() < deadline) {
                drainUiQueueOnMain()
                val waitOutcome = withStateLock {
                    when {
                        predicate() -> 0
                        uiPendingTasks.isNotEmpty() -> 1
                        else -> {
                            val waitMs = (deadline - TimeSource.Monotonic.markNow())
                                .inWholeMilliseconds
                                .coerceIn(1L, 10L)
                            val sliceDate = NSDate.dateWithTimeIntervalSinceNow(waitMs.toDouble() / 1000.0)
                            stateCondition.waitUntilDate(sliceDate)
                            when {
                                predicate() -> 0
                                uiPendingTasks.isNotEmpty() -> 1
                                else -> {
                                    mainThreadWaiters++
                                    2
                                }
                            }
                        }
                    }
                }
                if (waitOutcome == 0) break
                if (waitOutcome == 1) continue
                try {
                    val remainingSec = (deadline - TimeSource.Monotonic.markNow())
                        .inWholeMilliseconds
                        .coerceIn(1L, 2L)
                        .toDouble() / 1000.0
                    CFRunLoopRunInMode(kCFRunLoopDefaultMode, remainingSec, true)
                } finally {
                    withStateLock {
                        if (mainThreadWaiters > 0) mainThreadWaiters--
                    }
                }
            }
            drainUiQueueOnMain()
        } else {
            val deadlineDate = NSDate.dateWithTimeIntervalSinceNow(timeoutMs.toDouble() / 1000.0)
            withStateLock {
                while (!predicate()) {
                    if (!stateCondition.waitUntilDate(deadlineDate)) {
                        break
                    }
                }
            }
        }
    }
}
