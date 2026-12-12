package com.nexustools.genericui.curses.core

import com.nexustools.genericui.nativeimpl.system.NetworkMonitorNativeImpl
import com.nexustools.knode.loop.KNodeEventLoop
import com.nexustools.knode.loop.KNodeTimerHandle
import com.nexustools.knode.modules.os.KNodeOs

/**
 * Curses (`:curses`) implementation of [NetworkMonitorNativeImpl] backed by non-blocking host
 * interface inspection via [KNodeOs.networkInterfaces] and unref'd [KNodeEventLoop] polling when
 * a connectivity listener is attached.
 */
internal class CursesNetworkMonitorNativeImpl(
    private val pollIntervalMs: Long = DEFAULT_POLL_INTERVAL_MS,
    private val interfaceReachabilityProbe: () -> Boolean = ::queryHostInterfacesOnline
) : NetworkMonitorNativeImpl {

    override var isDisposed: Boolean = false
        private set

    private var listener: ((Boolean) -> Unit)? = null
    private var simulatedOnlineOverride: Boolean? = null
    private var lastObservedOnline: Boolean? = null
    private var pollTimer: KNodeTimerHandle? = null

    override fun isOnline(): Boolean {
        check(!isDisposed) { "CursesNetworkMonitorNativeImpl has been disposed." }
        return simulatedOnlineOverride ?: interfaceReachabilityProbe()
    }

    override fun setOnConnectivityChanged(listener: ((Boolean) -> Unit)?) {
        check(!isDisposed) { "CursesNetworkMonitorNativeImpl has been disposed." }
        cancelPollTimer()
        this.listener = listener
        if (listener != null) {
            lastObservedOnline = isOnline()
            pollTimer = KNodeEventLoop.current().setInterval(pollIntervalMs.coerceAtLeast(50L)) {
                if (!isDisposed) {
                    refreshConnectivity()
                }
            }.unref()
        } else {
            lastObservedOnline = null
        }
    }

    fun refreshConnectivity(): Boolean {
        check(!isDisposed) { "CursesNetworkMonitorNativeImpl has been disposed." }
        val current = isOnline()
        val previous = lastObservedOnline
        lastObservedOnline = current
        if (previous != null && previous != current) {
            listener?.invoke(current)
        }
        return current
    }

    fun setSimulatedOnlineState(online: Boolean?) {
        check(!isDisposed) { "CursesNetworkMonitorNativeImpl has been disposed." }
        val previous = lastObservedOnline ?: isOnline()
        simulatedOnlineOverride = online
        val current = isOnline()
        lastObservedOnline = current
        if (previous != current) {
            listener?.invoke(current)
        }
    }

    override fun dispose() {
        if (isDisposed) return
        isDisposed = true
        cancelPollTimer()
        listener = null
        simulatedOnlineOverride = null
        lastObservedOnline = null
    }

    private fun cancelPollTimer() {
        pollTimer?.cancel()
        pollTimer = null
    }

    companion object {
        private const val DEFAULT_POLL_INTERVAL_MS = 2000L

        internal fun queryHostInterfacesOnline(): Boolean {
            val interfaces = KNodeOs.networkInterfaces()
            for (entries in interfaces.values) {
                for (info in entries) {
                    if (!info.internal && !isLoopbackOrUnspecifiedAddress(info.address)) {
                        return true
                    }
                }
            }
            return false
        }

        private fun isLoopbackOrUnspecifiedAddress(rawAddress: String): Boolean {
            val addr = rawAddress.trim().lowercase().substringBefore('%')
            if (addr.isEmpty()) return true
            return addr == "127.0.0.1" ||
                addr.startsWith("127.") ||
                addr == "::1" ||
                addr == "0.0.0.0" ||
                addr == "::" ||
                addr.startsWith("fe80:")
        }
    }
}
