@file:OptIn(kotlin.concurrent.atomics.ExperimentalAtomicApi::class)

package com.nexustools.genericui.threading

import kotlin.concurrent.atomics.AtomicBoolean
import kotlin.concurrent.atomics.AtomicLong
import kotlin.coroutines.CoroutineContext
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Runnable
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * Default multiplatform implementation of [UiThreadDispatcherNativeImpl] providing strict dual-queue
 * separation between Logic/event-handler execution and UI widget mutation/rendering when
 * [isSplitThreadingEnabled] is `true`.
 *
 * While a callback is executing inside [dispatchToLogic] / [drainLogicQueue]:
 * - [isOnLogicThread] returns `true` and [isOnUiThread] returns `false`.
 * - Any UI updates scheduled via [dispatchToUi] (`GenericUiThreading.runOnUi`) are enqueued onto the
 *   UI task queue instead of running inline on the Logic context, and are subsequently drained on the
 *   UI context where [isOnUiThread] is `true` and [isOnLogicThread] is `false`.
 */
open class DefaultUiThreadDispatcherNativeImpl(
    override val isSplitThreadingEnabled: Boolean = true
) : UiThreadDispatcherNativeImpl {

    private val uiTaskQueue: ArrayDeque<() -> Unit> = ArrayDeque()
    private val logicTaskQueue: ArrayDeque<() -> Unit> = ArrayDeque()
    private val uiQueueLock: PlatformReentrantLock = PlatformReentrantLock()
    private val logicQueueLock: PlatformReentrantLock = PlatformReentrantLock()
    private val uiDrainActive: AtomicBoolean = AtomicBoolean(false)
    private val logicDrainActive: AtomicBoolean = AtomicBoolean(false)
    private val boundUiThreadId: AtomicLong = AtomicLong(platformCurrentThreadId())
    private val logicExecutionDepthLocal: PlatformThreadLocalInt = PlatformThreadLocalInt()
    private val uiExecutionDepthLocal: PlatformThreadLocalInt = PlatformThreadLocalInt()
    private val uiBlockingOverrideDepthLocal: PlatformThreadLocalInt = PlatformThreadLocalInt()

    protected var logicExecutionDepth: Int
        get() = logicExecutionDepthLocal.get()
        set(value) {
            logicExecutionDepthLocal.set(value)
        }

    protected var uiExecutionDepth: Int
        get() = uiExecutionDepthLocal.get()
        set(value) {
            uiExecutionDepthLocal.set(value)
        }

    protected var uiBlockingOverrideDepth: Int
        get() = uiBlockingOverrideDepthLocal.get()
        set(value) {
            uiBlockingOverrideDepthLocal.set(value)
        }

    private inline fun <T> withUiQueueLock(block: () -> T): T =
        uiQueueLock.withLock(block)

    private inline fun <T> withLogicQueueLock(block: () -> T): T =
        logicQueueLock.withLock(block)

    override val uiDispatcher: CoroutineDispatcher = object : CoroutineDispatcher() {
        override fun dispatch(context: CoroutineContext, block: Runnable) {
            dispatchToUi { block.run() }
        }
    }

    override val logicDispatcher: CoroutineDispatcher = object : CoroutineDispatcher() {
        override fun dispatch(context: CoroutineContext, block: Runnable) {
            dispatchToLogic { block.run() }
        }
    }

    override val logicScope: CoroutineScope = CoroutineScope(SupervisorJob() + logicDispatcher)

    protected fun bindCurrentThreadAsUiThread() {
        boundUiThreadId.store(platformCurrentThreadId())
    }

    protected fun bindCurrentThreadAsUiThreadIfUnset() {
        boundUiThreadId.compareAndSet(expectedValue = 0L, newValue = platformCurrentThreadId())
    }

    protected fun clearBoundUiThread() {
        boundUiThreadId.store(0L)
    }

    override fun isOnUiThread(): Boolean {
        if (!isSplitThreadingEnabled) return true
        if (uiBlockingOverrideDepth > 0) return true
        if (logicExecutionDepth > 0) return false
        val uiTid = boundUiThreadId.load()
        return uiTid != 0L && platformCurrentThreadId() == uiTid
    }

    override fun isOnLogicThread(): Boolean {
        if (!isSplitThreadingEnabled) return true
        if (uiBlockingOverrideDepth > 0) return false
        return logicExecutionDepth > 0
    }

    protected fun enqueueUiTask(block: () -> Unit) {
        withUiQueueLock {
            uiTaskQueue.addLast(block)
        }
    }

    protected fun pollUiTask(): (() -> Unit)? =
        withUiQueueLock {
            if (uiTaskQueue.isEmpty()) null else uiTaskQueue.removeFirst()
        }

    protected fun hasPendingUiTasks(): Boolean =
        withUiQueueLock {
            uiTaskQueue.isNotEmpty()
        }

    protected fun enqueueLogicTask(block: () -> Unit) {
        withLogicQueueLock {
            logicTaskQueue.addLast(block)
        }
    }

    protected fun pollLogicTask(): (() -> Unit)? =
        withLogicQueueLock {
            if (logicTaskQueue.isEmpty()) null else logicTaskQueue.removeFirst()
        }

    protected fun hasPendingLogicTasks(): Boolean =
        withLogicQueueLock {
            logicTaskQueue.isNotEmpty()
        }

    override fun dispatchToUi(block: () -> Unit) {
        if (!isSplitThreadingEnabled) {
            block()
            return
        }
        if (!isOnUiThread() || uiDrainActive.load()) {
            enqueueUiTask(block)
            onUiTaskQueuedFromLogic()
            return
        }
        enqueueUiTask(block)
        drainUiQueue()
    }

    protected open fun onUiTaskQueuedFromLogic() {
        // Subclasses with asynchronous OS message loops can post a wakeup message here.
    }

    override fun <T> runOnUiBlocking(block: () -> T): T {
        if (!isSplitThreadingEnabled) {
            return block()
        }
        uiBlockingOverrideDepthLocal.addAndGet(1)
        uiExecutionDepthLocal.addAndGet(1)
        return try {
            drainUiQueue()
            block()
        } finally {
            uiExecutionDepthLocal.addAndGet(-1)
            uiBlockingOverrideDepthLocal.addAndGet(-1)
        }
    }

    override fun dispatchToLogic(block: () -> Unit) {
        if (!isSplitThreadingEnabled || isOnLogicThread()) {
            block()
            return
        }
        enqueueLogicTask(block)
        if (!logicDrainActive.load()) {
            val savedUiBlockingDepth = uiBlockingOverrideDepth
            uiBlockingOverrideDepth = 0
            try {
                drainLogicQueue()
            } finally {
                uiBlockingOverrideDepth = savedUiBlockingDepth
            }
            if (logicExecutionDepth == 0 && !uiDrainActive.load() && uiBlockingOverrideDepth == 0) {
                drainUiQueue()
            }
        }
    }

    override fun dispatchToLogicAsync(block: suspend CoroutineScope.() -> Unit) {
        logicScope.launch {
            block()
        }
    }

    override fun drainLogicQueue(): Int {
        if (!isSplitThreadingEnabled) {
            var executed = 0
            while (true) {
                val next = pollLogicTask() ?: break
                next()
                executed++
            }
            return executed
        }
        var executed = 0
        while (executed < MAX_QUEUE_DRAIN_STEPS) {
            if (!logicDrainActive.compareAndSet(expectedValue = false, newValue = true)) break
            logicExecutionDepthLocal.addAndGet(1)
            try {
                while (executed < MAX_QUEUE_DRAIN_STEPS) {
                    val next = pollLogicTask() ?: break
                    next()
                    executed++
                }
            } finally {
                logicExecutionDepthLocal.addAndGet(-1)
                logicDrainActive.store(false)
            }
            if (!hasPendingLogicTasks()) break
        }
        return executed
    }

    override fun drainUiQueue(): Int {
        if (!isSplitThreadingEnabled) {
            var executed = 0
            while (true) {
                val next = pollUiTask() ?: break
                next()
                executed++
            }
            return executed
        }
        var executed = 0
        while (executed < MAX_QUEUE_DRAIN_STEPS) {
            if (!isOnUiThread()) break
            if (!uiDrainActive.compareAndSet(expectedValue = false, newValue = true)) break
            uiExecutionDepthLocal.addAndGet(1)
            try {
                while (executed < MAX_QUEUE_DRAIN_STEPS) {
                    val next = pollUiTask() ?: break
                    next()
                    executed++
                }
            } finally {
                uiExecutionDepthLocal.addAndGet(-1)
                uiDrainActive.store(false)
            }
            if (!hasPendingUiTasks()) break
        }
        return executed
    }

    internal fun resetQueuesForTests() {
        withUiQueueLock {
            uiTaskQueue.clear()
        }
        withLogicQueueLock {
            logicTaskQueue.clear()
        }
    }

    override fun flushAllQueues() {
        var pass = 0
        while (pass < MAX_FLUSH_PASSES && (hasPendingLogicTasks() || hasPendingUiTasks())) {
            pass++
            if (hasPendingLogicTasks()) {
                val savedUiBlockingDepth = uiBlockingOverrideDepth
                uiBlockingOverrideDepth = 0
                try {
                    drainLogicQueue()
                } finally {
                    uiBlockingOverrideDepth = savedUiBlockingDepth
                }
            }
            if (hasPendingUiTasks()) {
                val savedLogicDepth = logicExecutionDepth
                logicExecutionDepth = 0
                try {
                    drainUiQueue()
                } finally {
                    logicExecutionDepth = savedLogicDepth
                }
            }
        }
    }

    companion object {
        private const val MAX_QUEUE_DRAIN_STEPS: Int = 100_000
        private const val MAX_FLUSH_PASSES: Int = 64
    }
}
