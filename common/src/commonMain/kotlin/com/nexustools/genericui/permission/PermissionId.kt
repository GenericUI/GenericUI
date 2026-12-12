package com.nexustools.genericui.permission

import kotlin.jvm.JvmInline

/**
 * Extensible runtime permission identifier managed by [PermissionManager].
 *
 * Core permissions are exposed on [Companion]; extension modules define their own
 * [PermissionId] constants without modifying `:common`.
 */
@JvmInline
value class PermissionId(val id: String) {
    init {
        require(id.isNotBlank()) { "PermissionId cannot be blank." }
    }

    companion object {
        val SYSTEM_TRAY: PermissionId = PermissionId("system_tray")
        val STORAGE_READ: PermissionId = PermissionId("storage_read")
        val STORAGE_WRITE: PermissionId = PermissionId("storage_write")
    }
}
