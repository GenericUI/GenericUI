package com.nexustools.genericui.permission

import com.nexustools.genericui.core.GenericUI
import com.nexustools.genericui.enums.system.PermissionStatus

/**
 * Cross-platform runtime permission checker and requester using extensible [PermissionId] identifiers.
 */
object PermissionManager {
    fun checkPermission(permission: PermissionId): PermissionStatus =
        GenericUI.activeFactory?.createPermissionManager()?.checkPermission(permission)
            ?: PermissionStatus.GRANTED

    fun requestPermission(permission: PermissionId, onResult: (PermissionStatus) -> Unit) {
        val mgr = GenericUI.activeFactory?.createPermissionManager()
        if (mgr != null) {
            mgr.requestPermission(permission, onResult)
        } else {
            onResult(PermissionStatus.GRANTED)
        }
    }
}
