package com.nexustools.genericui.nativeimpl.system

import com.nexustools.genericui.core.Disposable
import com.nexustools.genericui.enums.system.PermissionStatus
import com.nexustools.genericui.permission.PermissionId

interface PermissionManagerNativeImpl : Disposable {
    fun checkPermission(permission: PermissionId): PermissionStatus
    fun requestPermission(permission: PermissionId, onResult: (PermissionStatus) -> Unit)
}
