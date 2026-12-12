package com.nexustools.genericui.system

import com.nexustools.genericui.core.GenericUI
import com.nexustools.genericui.core.NativeFactory
import com.nexustools.genericui.nativeimpl.system.ScreenWakeLockNativeImpl
import com.nexustools.genericui.threading.PlatformReentrantLock
import com.nexustools.genericui.threading.withLock

/**
 * Reference-counted cross-platform screen/CPU wake lock coordinator delegating to the active
 * [NativeFactory.createScreenWakeLock] peer when supported.
 */
object ScreenWakeLockManager {
    private class ManagedWakeLockHandle(
        override val reason: String,
        override val kind: WakeLockKind
    ) : WakeLockHandle {
        override var isDisposed: Boolean = false
            private set

        override fun dispose() {
            if (isDisposed) return
            releaseHandle(this)
            isDisposed = true
        }
    }

    private val lock: PlatformReentrantLock = PlatformReentrantLock()
    private val activeHandles: MutableList<ManagedWakeLockHandle> = mutableListOf()
    private var cachedFactory: NativeFactory? = null
    private var cachedNativeImpl: ScreenWakeLockNativeImpl? = null
    private var activeNativeKind: WakeLockKind? = null

    val isSupported: Boolean
        get() = GenericUI.activeFactory?.supportsScreenWakeLock == true

    val activeLockCount: Int
        get() = lock.withLock { activeHandles.size }

    fun acquire(
        reason: String,
        kind: WakeLockKind = WakeLockKind.SCREEN_BRIGHT
    ): WakeLockHandle {
        val handle = ManagedWakeLockHandle(reason = reason, kind = kind)
        lock.withLock {
            activeHandles.add(handle)
            syncNativeLockLocked(preferredReason = reason)
        }
        return handle
    }

    private fun releaseHandle(handle: ManagedWakeLockHandle) {
        lock.withLock {
            if (!activeHandles.remove(handle)) {
                return
            }
            syncNativeLockLocked(preferredReason = activeHandles.lastOrNull()?.reason)
        }
    }

    private fun resolveTargetKindLocked(): WakeLockKind? {
        if (activeHandles.isEmpty()) return null
        var strongest = activeHandles[0].kind
        for (i in 1 until activeHandles.size) {
            val candidate = activeHandles[i].kind
            if (candidate.ordinal < strongest.ordinal) {
                strongest = candidate
            }
        }
        return strongest
    }

    private fun syncNativeLockLocked(preferredReason: String?) {
        val targetKind = resolveTargetKindLocked()
        val factory = GenericUI.activeFactory
        if (factory == null || !factory.supportsScreenWakeLock) {
            if (activeNativeKind != null) {
                cachedNativeImpl?.release()
                activeNativeKind = null
            }
            return
        }

        if (cachedFactory !== factory || cachedNativeImpl?.isDisposed == true) {
            cachedNativeImpl?.let { prev ->
                if (activeNativeKind != null) {
                    prev.release()
                }
                prev.dispose()
            }
            cachedFactory = factory
            cachedNativeImpl = null
            activeNativeKind = null
        }

        if (targetKind == null) {
            val existing = cachedNativeImpl
            if (existing != null && activeNativeKind != null) {
                existing.release()
            }
            activeNativeKind = null
            return
        }

        val nativeImpl = cachedNativeImpl ?: factory.createScreenWakeLock().also {
            cachedNativeImpl = it
        }
        if (activeNativeKind != targetKind || !nativeImpl.isHeld) {
            nativeImpl.acquire(preferredReason ?: "WakeLock", targetKind)
            activeNativeKind = targetKind
        }
    }

    internal fun resetForTests() {
        lock.withLock {
            activeHandles.clear()
            if (activeNativeKind != null) {
                cachedNativeImpl?.release()
            }
            cachedNativeImpl?.dispose()
            cachedNativeImpl = null
            cachedFactory = null
            activeNativeKind = null
        }
    }
}
