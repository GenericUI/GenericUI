package com.nexustools.genericui.nativeimpl.system

import com.nexustools.genericui.core.Disposable
import com.nexustools.genericui.system.WakeLockKind

/**
 * Backend native implementation contract for keeping the display or CPU awake while active.
 */
interface ScreenWakeLockNativeImpl : Disposable {
    val isHeld: Boolean
        get() = false

    fun acquire(reason: String, kind: WakeLockKind = WakeLockKind.SCREEN_BRIGHT)
    fun release()
}
