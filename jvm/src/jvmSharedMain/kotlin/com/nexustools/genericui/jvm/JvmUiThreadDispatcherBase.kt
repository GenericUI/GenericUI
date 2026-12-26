package com.nexustools.genericui.jvm

import com.nexustools.genericui.threading.DefaultUiThreadDispatcherNativeImpl
import kotlinx.coroutines.CancellationException
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.RejectedExecutionException
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Shared JVM and Android (`minSdk >= 24`) implementation of
 * [com.nexustools.genericui.threading.UiThreadDispatcherNativeImpl].
 *
 * Separates UI rendering/widget mutation onto the platform UI thread ([isOnToolkitMainThread] /
 * [postToToolkitUiThread]) and executes event handlers and application logic on a dedicated
 * single-thread daemon [java.util.concurrent.ExecutorService], supporting synchronous UI round-trips
 * from logic callbacks via [runOnUiBlocking] and [CountDownLatch].
 */
abstract class JvmUiThreadDispatcherBase(
    logicThreadName: String = "GenericUI-JVM-Logic"
) : DefaultUiThreadDispatcherNativeImpl(
    isSplitThreadingEnabled = true
) {

    private val creatorThread: Thread = Thread.currentThread()

    @Volatile
    private var logicWorkerThread: Thread? = null

    @Volatile
    private var pumpingUiThread: Thread? = null

    private val blockingUiRequests = LinkedBlockingQueue<() -> Unit>()
    private val logicDoneWakeup: () -> Unit = {}

    private val logicExecutor = Executors.newSingleThreadExecutor { runnable ->
        Thread({
            try {
                onLogicThreadStarted()
            } catch (err: Error) {
                throw err
            } catch (ce: CancellationException) {
                throw ce
            } catch (ex: Exception) {
                System.err.println("[GenericUI] onLogicThreadStarted hook failed: ${ex.message}")
            }
            runnable.run()
        }, logicThreadName).apply {
            isDaemon = true
            logicWorkerThread = this
        }
    }

    /**
     * Shuts down the dedicated logic worker executor.
     */
    fun shutdown() {
        logicExecutor.shutdownNow()
    }

    /**
     * Hook invoked once at startup on the dedicated logic worker thread.
     */
    protected open fun onLogicThreadStarted() {}

    /**
     * Returns `true` if the current thread is the underlying UI toolkit's main thread
     * (e.g. Swing EDT or Android Main `Looper` thread).
     */
    abstract fun isOnToolkitMainThread(): Boolean

    /**
     * Posts [task] asynchronously onto the underlying UI toolkit's main thread.
     */
    abstract fun postToToolkitUiThread(task: () -> Unit)

    protected open fun canPostToToolkitUiThread(): Boolean = true

    protected open fun runOnToolkitUiThreadSync(action: () -> Unit): Boolean = false

    protected val logicThread: Thread?
        get() = logicWorkerThread

    override fun isOnLogicThread(): Boolean {
        if (uiBlockingOverrideDepth > 0) return false
        val worker = logicWorkerThread
        return if (worker != null) Thread.currentThread() === worker else super.isOnLogicThread()
    }

    override fun isOnUiThread(): Boolean {
        if (uiBlockingOverrideDepth > 0) return true
        if (isOnLogicThread()) return false
        if (canPostToToolkitUiThread()) return isOnToolkitMainThread()
        if (logicWorkerThread != null) return Thread.currentThread() === creatorThread
        return isOnToolkitMainThread() || super.isOnUiThread()
    }

    override fun onUiTaskQueuedFromLogic() {
        if (canPostToToolkitUiThread() && pumpingUiThread == null && !isOnToolkitMainThread()) {
            postToToolkitUiThread {
                drainUiQueue()
            }
        }
    }

    override fun <T> runOnUiBlocking(block: () -> T): T {
        if (Thread.currentThread() === logicWorkerThread) {
            val activePumper = pumpingUiThread
            if (activePumper != null && activePumper !== Thread.currentThread()) {
                var result: Any? = null
                var failure: Throwable? = null
                val latch = CountDownLatch(1)
                blockingUiRequests.add {
                    try {
                        result = super.runOnUiBlocking(block)
                    } catch (t: Throwable) {
                        failure = t
                    } finally {
                        latch.countDown()
                    }
                }
                latch.await()
                failure?.let { throw it }
                @Suppress("UNCHECKED_CAST")
                return result as T
            }
        }
        if (canPostToToolkitUiThread() && !isOnToolkitMainThread()) {
            var result: Any? = null
            var failure: Throwable? = null
            val handled = runOnToolkitUiThreadSync {
                try {
                    result = super.runOnUiBlocking(block)
                } catch (t: Throwable) {
                    failure = t
                }
            }
            if (handled) {
                failure?.let { throw it }
                @Suppress("UNCHECKED_CAST")
                return result as T
            }
        }
        return super.runOnUiBlocking(block)
    }

    override fun postToLogic(block: () -> Unit) {
        if (Thread.currentThread() === logicWorkerThread) {
            super.dispatchToLogic(block)
            return
        }
        enqueueLogicTask(block)
        logicExecutor.execute {
            try {
                drainLogicQueue()
            } catch (err: Error) {
                throw err
            } catch (ce: CancellationException) {
                throw ce
            } catch (ex: Exception) {
                System.err.println("[GenericUI] Uncaught exception in postToLogic: ${ex.message}")
            }
            if (uiBlockingOverrideDepth == 0 && hasPendingUiTasks()) {
                if (canPostToToolkitUiThread()) {
                    postToToolkitUiThread {
                        drainUiQueue()
                    }
                }
            }
        }
    }

    override fun dispatchToLogic(block: () -> Unit) {
        if (Thread.currentThread() === logicWorkerThread) {
            super.dispatchToLogic(block)
            return
        }
        enqueueLogicTask(block)
        val isToolkitMain = isOnToolkitMainThread()
        val done = AtomicBoolean(false)
        val latch = if (isToolkitMain) null else CountDownLatch(1)
        var logicFailure: Throwable? = null
        val previousPumper = pumpingUiThread
        if (isToolkitMain) {
            pumpingUiThread = Thread.currentThread()
        }
        try {
            logicExecutor.execute {
                try {
                    drainLogicQueue()
                } catch (t: Throwable) {
                    logicFailure = t
                } finally {
                    done.set(true)
                    latch?.countDown()
                    if (isToolkitMain) {
                        blockingUiRequests.put(logicDoneWakeup)
                    }
                }
            }
            if (isToolkitMain) {
                while (!done.get()) {
                    val req = blockingUiRequests.take()
                    req()
                }
                while (true) {
                    val req = blockingUiRequests.poll() ?: break
                    req()
                }
            } else {
                latch!!.await()
            }
        } finally {
            if (isToolkitMain) {
                pumpingUiThread = previousPumper
            }
        }
        if (uiBlockingOverrideDepth == 0) {
            if (isToolkitMain || !canPostToToolkitUiThread()) {
                if (isToolkitMain || logicExecutionDepth == 0) {
                    drainUiQueue()
                }
            } else if (hasPendingUiTasks()) {
                postToToolkitUiThread {
                    drainUiQueue()
                }
            }
        }
        logicFailure?.let { throw it }
    }

    private fun awaitLogicExecutorQuiescence() {
        val worker = logicWorkerThread
        if (Thread.currentThread() === worker || isOnToolkitMainThread() || logicExecutor.isShutdown) {
            return
        }
        try {
            logicExecutor.submit {}.get()
        } catch (_: RejectedExecutionException) {
            // Executor already shut down.
        }
    }

    override fun flushAllQueues() {
        awaitLogicExecutorQuiescence()
        var pass = 0
        while (pass < 64 && (hasPendingLogicTasks() || hasPendingUiTasks())) {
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
                    if (canPostToToolkitUiThread() && !isOnToolkitMainThread()) {
                        runOnUiBlocking { drainUiQueue() }
                    } else {
                        drainUiQueue()
                    }
                } finally {
                    logicExecutionDepth = savedLogicDepth
                }
            }
            if (!hasPendingLogicTasks() && !hasPendingUiTasks()) {
                awaitLogicExecutorQuiescence()
            }
        }
    }
}
