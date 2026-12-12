package com.nexustools.genericui.nativeimpl.system

import com.nexustools.genericui.core.Disposable

/**
 * Backend native implementation contract for [com.nexustools.genericui.util.SecureCredentialStore].
 */
interface SecureCredentialStoreNativeImpl : Disposable {
    val serviceName: String

    suspend fun get(account: String): String?

    suspend fun set(account: String, secret: String)

    suspend fun delete(account: String): Boolean
}
