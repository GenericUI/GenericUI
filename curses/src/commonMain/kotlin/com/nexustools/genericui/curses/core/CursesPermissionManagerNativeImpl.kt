package com.nexustools.genericui.curses.core

import com.nexustools.genericui.enums.system.BackendTarget
import com.nexustools.genericui.enums.system.PermissionStatus
import com.nexustools.genericui.exception.UnsupportedBackendCapabilityException
import com.nexustools.genericui.nativeimpl.system.PermissionManagerNativeImpl
import com.nexustools.genericui.permission.PermissionId
import com.nexustools.knode.model.KNodeFsConstants
import com.nexustools.knode.modules.fs.KNodeFs
import com.nexustools.knode.modules.os.KNodeOs

/**
 * Curses (`:curses`) implementation of [PermissionManagerNativeImpl].
 *
 * Performs genuine host filesystem access checks (`R_OK` / `W_OK`) via [KNodeFs] for storage
 * permissions, returns [PermissionStatus.NOT_APPLICABLE] for [PermissionId.SYSTEM_TRAY]
 * (since `:curses` does not host a desktop tray), honors explicit overrides and runtime handlers,
 * and fails fast with [UnsupportedBackendCapabilityException] for hardware/OS prompt permissions
 * that have no terminal TUI prompt API.
 */
internal class CursesPermissionManagerNativeImpl : PermissionManagerNativeImpl {
    override var isDisposed: Boolean = false
        private set

    private val overrides = mutableMapOf<PermissionId, PermissionStatus>()
    var runtimePermissionHandler: ((PermissionId, (PermissionStatus) -> Unit) -> Unit)? = null

    fun setPermissionOverride(permission: PermissionId, status: PermissionStatus?) {
        check(!isDisposed) { "CursesPermissionManagerNativeImpl has been disposed." }
        if (status == null) {
            overrides.remove(permission)
        } else {
            overrides[permission] = status
        }
    }

    override fun checkPermission(permission: PermissionId): PermissionStatus {
        check(!isDisposed) { "CursesPermissionManagerNativeImpl has been disposed." }
        overrides[permission]?.let { return it }
        return when (permission.id) {
            PermissionId.SYSTEM_TRAY.id -> PermissionStatus.NOT_APPLICABLE
            PermissionId.STORAGE_READ.id -> checkStorageAccess(KNodeFsConstants.R_OK)
            PermissionId.STORAGE_WRITE.id -> checkStorageAccess(KNodeFsConstants.W_OK)
            else -> throw UnsupportedBackendCapabilityException(
                capability = "permission.${permission.id}",
                backendName = BackendTarget.Curses.id,
                message = "Terminal TUI backend ':curses' does not support OS permission queries for ${permission.id}."
            )
        }
    }

    override fun requestPermission(permission: PermissionId, onResult: (PermissionStatus) -> Unit) {
        check(!isDisposed) { "CursesPermissionManagerNativeImpl has been disposed." }
        overrides[permission]?.let {
            onResult(it)
            return
        }
        val handler = runtimePermissionHandler
        if (handler != null) {
            handler(permission) { resolved ->
                overrides[permission] = resolved
                onResult(resolved)
            }
            return
        }
        when (permission.id) {
            PermissionId.SYSTEM_TRAY.id -> onResult(PermissionStatus.NOT_APPLICABLE)
            PermissionId.STORAGE_READ.id,
            PermissionId.STORAGE_WRITE.id -> onResult(checkPermission(permission))
            else -> throw UnsupportedBackendCapabilityException(
                capability = "permission.${permission.id}",
                backendName = BackendTarget.Curses.id,
                message = "Terminal TUI backend ':curses' does not support OS permission prompts for ${permission.id}."
            )
        }
    }

    override fun dispose() {
        isDisposed = true
        overrides.clear()
        runtimePermissionHandler = null
    }

    private fun checkStorageAccess(mode: Int): PermissionStatus {
        val targetPath = KNodeOs.homedir().trim().ifEmpty { "." }
        return try {
            KNodeFs.accessSync(targetPath, mode)
            PermissionStatus.GRANTED
        } catch (_: Throwable) {
            PermissionStatus.DENIED
        }
    }
}
