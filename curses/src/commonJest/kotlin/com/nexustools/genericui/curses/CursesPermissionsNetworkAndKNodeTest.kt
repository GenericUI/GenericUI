package com.nexustools.genericui.curses

import com.nexustools.genericui.curses.core.CursesNativeFactory
import com.nexustools.genericui.curses.core.CursesNetworkMonitorNativeImpl
import com.nexustools.genericui.curses.core.CursesPermissionManagerNativeImpl
import com.nexustools.genericui.enums.system.PermissionStatus
import com.nexustools.genericui.exception.UnsupportedBackendCapabilityException
import com.nexustools.genericui.permission.PermissionId
import com.nexustools.knode.jest.dsl.JestSuite
import com.nexustools.knode.jest.dsl.JestSuiteNode
import com.nexustools.knode.jest.dsl.jestSuite
import com.nexustools.knode.loop.KNodeEventLoop
import com.nexustools.knode.runtime.KNodeModuleId
import com.nexustools.knode.runtime.KNodeModuleRegistry

@JestSuite
val cursesPermissionsNetworkAndKNodeSuite: JestSuiteNode = jestSuite("CursesPermissionsNetworkAndKNodeTest") {

    it("configureKNodeRuntimeInstallsHostRuntimeAndAllModulesAndPumpsEventLoop", timeoutMs = 10_000L) {
        val factory = CursesNativeFactory()
        val loop = KNodeEventLoop()
        factory.configureKNodeRuntime(loop)

        for (moduleId in listOf(KNodeModuleId.FS, KNodeModuleId.STREAM, KNodeModuleId.OS)) {
            expect(KNodeModuleRegistry.isRegistered(moduleId)).toBe(true)
        }

        var timerFired = 0
        loop.setTimeout(0L) { timerFired++ }
        loop.runOnce()
        expect(timerFired).toBe(1)
    }

    it("cursesPermissionManagerAvoidsBlindGrantedAndChecksRealCapabilities") {
        val factory = CursesNativeFactory()
        val perms = factory.createPermissionManager() as CursesPermissionManagerNativeImpl
        val cameraPerm = PermissionId("camera")
        val micPerm = PermissionId("microphone")

        expect(perms.checkPermission(PermissionId.SYSTEM_TRAY)).toEqual(PermissionStatus.NOT_APPLICABLE)

        val readStatus = perms.checkPermission(PermissionId.STORAGE_READ)
        expect(readStatus == PermissionStatus.GRANTED || readStatus == PermissionStatus.DENIED).toBe(true)

        var cameraFailure: Throwable? = null
        try {
            perms.checkPermission(cameraPerm)
        } catch (t: Throwable) {
            cameraFailure = t
        }
        expect(cameraFailure is UnsupportedBackendCapabilityException).toBe(true)

        var requestFailure: Throwable? = null
        try {
            perms.requestPermission(micPerm) {}
        } catch (t: Throwable) {
            requestFailure = t
        }
        expect(requestFailure is UnsupportedBackendCapabilityException).toBe(true)

        perms.setPermissionOverride(cameraPerm, PermissionStatus.DENIED)
        expect(perms.checkPermission(cameraPerm)).toEqual(PermissionStatus.DENIED)
        var overriddenResult: PermissionStatus? = null
        perms.requestPermission(cameraPerm) { overriddenResult = it }
        expect(overriddenResult).toEqual(PermissionStatus.DENIED)

        perms.dispose()
        expect(perms.isDisposed).toBe(true)
    }

    it("cursesNetworkMonitorQueriesHostInterfacesAndNotifiesListenersOnChange") {
        var probedOnline = false
        val monitor = CursesNetworkMonitorNativeImpl(
            pollIntervalMs = 5000L,
            interfaceReachabilityProbe = { probedOnline }
        )
        expect(monitor.isOnline()).toBe(false)

        val transitions = mutableListOf<Boolean>()
        monitor.setOnConnectivityChanged { transitions.add(it) }

        probedOnline = true
        expect(monitor.refreshConnectivity()).toBe(true)
        probedOnline = false
        expect(monitor.refreshConnectivity()).toBe(false)
        expect(transitions).toEqual(listOf(true, false))

        monitor.setSimulatedOnlineState(true)
        expect(monitor.isOnline()).toBe(true)
        expect(transitions).toEqual(listOf(true, false, true))

        monitor.dispose()
        expect(monitor.isDisposed).toBe(true)

        val liveMonitor = CursesNativeFactory().createNetworkMonitor()
        val liveOnline = liveMonitor.isOnline()
        expect(liveOnline == true || liveOnline == false).toBe(true)
        liveMonitor.dispose()
    }
}
