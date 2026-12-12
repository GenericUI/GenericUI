package com.nexustools.genericui.system

import com.nexustools.genericui.core.Disposable

/**
 * Disposable handle representing an acquired wake lock from [ScreenWakeLockManager].
 */
interface WakeLockHandle : Disposable {
    val reason: String
    val kind: WakeLockKind
}
