package com.nexustools.genericui.nativeimpl.system

import com.nexustools.genericui.threading.PlatformReentrantLock
import com.nexustools.genericui.threading.withLock

/**
 * Pure Kotlin Multiplatform implementation of [UiTimerNativeImpl] providing deterministic virtual-clock
 * timer tracking ([advanceTimeBy], [flushAll]) for headless tests and native targets.
 */
open class DefaultUiTimerNativeImpl : UiTimerNativeImpl {

    private class ScheduledTimerEntry(
        val id: Int,
        var dueAtMs: Long,
        val intervalMs: Int?,
        val callback: () -> Unit
    )

    private val lock = PlatformReentrantLock()
    private var nextTimerId: Int = 1
    private val entries = linkedMapOf<Int, ScheduledTimerEntry>()

    var currentTimeMs: Long = 0L
        private set

    override var isDisposed: Boolean = false
        protected set

    val activeTimerCount: Int
        get() = lock.withLock { entries.size }

    fun isTimerActive(timerId: Int): Boolean = lock.withLock { entries.containsKey(timerId) }

    override fun setTimeout(delayMs: Int, callback: () -> Unit): Int = lock.withLock {
        if (isDisposed) return@withLock -1
        val id = nextTimerId++
        val normalizedDelay = delayMs.coerceAtLeast(0).toLong()
        entries[id] = ScheduledTimerEntry(
            id = id,
            dueAtMs = currentTimeMs + normalizedDelay,
            intervalMs = null,
            callback = callback
        )
        id
    }

    override fun setInterval(intervalMs: Int, callback: () -> Unit): Int = lock.withLock {
        if (isDisposed) return@withLock -1
        val id = nextTimerId++
        val normalizedInterval = intervalMs.coerceAtLeast(1)
        entries[id] = ScheduledTimerEntry(
            id = id,
            dueAtMs = currentTimeMs + normalizedInterval.toLong(),
            intervalMs = normalizedInterval,
            callback = callback
        )
        id
    }

    override fun clearTimer(timerId: Int) {
        lock.withLock {
            entries.remove(timerId)
        }
    }

    override fun clearAllTimers() {
        lock.withLock {
            entries.clear()
        }
    }

    override fun advanceTimeBy(deltaMs: Int): Int {
        val targetTimeMs = lock.withLock {
            if (isDisposed) return 0
            currentTimeMs + deltaMs.coerceAtLeast(0).toLong()
        }
        var firedCount = 0
        var safetyCounter = 0
        while (safetyCounter < MAX_STEP_FIRINGS) {
            val nextEntry = lock.withLock {
                if (isDisposed) return@withLock null
                val selected = entries.values
                    .filter { it.dueAtMs <= targetTimeMs }
                    .minWithOrNull(compareBy<ScheduledTimerEntry> { it.dueAtMs }.thenBy { it.id })
                    ?: return@withLock null
                currentTimeMs = selected.dueAtMs
                val interval = selected.intervalMs
                if (interval != null) {
                    selected.dueAtMs = currentTimeMs + interval.toLong()
                } else {
                    entries.remove(selected.id)
                }
                selected
            } ?: break
            safetyCounter++
            nextEntry.callback.invoke()
            firedCount++
        }
        lock.withLock {
            if (!isDisposed && currentTimeMs < targetTimeMs) {
                currentTimeMs = targetTimeMs
            }
        }
        return firedCount
    }

    override fun flushAll(): Int {
        var totalFired = 0
        var pass = 0
        while (pass < MAX_FLUSH_PASSES) {
            val passInfo = lock.withLock {
                if (isDisposed || entries.isEmpty()) return@withLock null
                val snapshotIds = entries.keys.toList()
                val maxDue = entries.values.maxOfOrNull { it.dueAtMs } ?: currentTimeMs
                val delta = (maxDue - currentTimeMs).coerceAtLeast(0L).toInt()
                snapshotIds to delta
            } ?: break
            pass++
            val firedInPass = advanceTimeBy(passInfo.second)
            totalFired += firedInPass
            val done = lock.withLock {
                val hasRemainingOneShot = entries.values.any { it.intervalMs == null }
                !hasRemainingOneShot || firedInPass == 0 || entries.keys.toList() == passInfo.first
            }
            if (done) {
                break
            }
        }
        return totalFired
    }

    override fun dispose() {
        lock.withLock {
            isDisposed = true
            entries.clear()
        }
    }

    companion object {
        private const val MAX_STEP_FIRINGS: Int = 10_000
        private const val MAX_FLUSH_PASSES: Int = 64
    }
}
