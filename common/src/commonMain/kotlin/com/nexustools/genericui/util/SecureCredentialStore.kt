package com.nexustools.genericui.util

import com.nexustools.genericui.core.Disposable
import com.nexustools.genericui.core.GenericUI
import com.nexustools.genericui.core.NativeFactory
import com.nexustools.genericui.exception.GenericUiException
import com.nexustools.genericui.exception.UnsupportedBackendCapabilityException
import com.nexustools.genericui.nativeimpl.system.SecureCredentialStoreNativeImpl

/**
 * Cross-platform OS keychain / credential vault wrapper for storing sensitive secrets such as
 * API keys and OAuth tokens scoped to [serviceName].
 *
 * Delegates to the active [NativeFactory.createSecureCredentialStore] peer when supported:
 * - **Windows (`:windows`, `:curses` mingwX64)**: Win32 Credential Manager (`CRED_TYPE_GENERIC`,
 *   target `"<serviceName>/<account>"`).
 * - **Apple (`:macos`, `:ios`, `:ipados`, `:curses` macosArm64)**: Security framework Keychain
 *   (`kSecClassGenericPassword`).
 * - **Android (`:android`)**: `AndroidKeyStore` AES/GCM/NoPadding key + private `SharedPreferences`.
 * - **Linux (`:gtk`, `:kde`, `:curses` linux*)**: `libsecret` (`secret_password_*_sync`).
 * - **Swing, Curses-JVM, Web**: Unsupported (`isAvailable == false`, operations throw
 *   [UnsupportedBackendCapabilityException]).
 */
class SecureCredentialStore(
    val serviceName: String,
    private val factory: NativeFactory? = null
) : Disposable {

    init {
        require(serviceName.isNotBlank()) {
            "SecureCredentialStore serviceName must not be blank."
        }
    }

    private var disposedState: Boolean = false
    private var boundFactory: NativeFactory? = null
    private var backingNativeImpl: SecureCredentialStoreNativeImpl? = null
    private var cachedUnsupportedFactory: NativeFactory? = null

    /**
     * `true` when the active backend supports OS-backed secure credential storage.
     */
    val isAvailable: Boolean
        get() = !disposedState && resolveNativeImplOrNull() != null

    override val isDisposed: Boolean
        get() = disposedState

    /**
     * Reads the stored secret for [account] under [serviceName], or `null` if no entry exists.
     */
    suspend fun get(account: String): String? {
        ensureNotDisposed()
        validateAccount(account)
        return requireNativeImpl().get(account)
    }

    /**
     * Inserts or updates the stored [secret] for [account] under [serviceName].
     */
    suspend fun set(account: String, secret: String) {
        ensureNotDisposed()
        validateAccount(account)
        requireNativeImpl().set(account, secret)
    }

    /**
     * Deletes the stored secret for [account] under [serviceName]. Returns `true` if an entry
     * existed and was removed, or `false` if no matching entry was found.
     */
    suspend fun delete(account: String): Boolean {
        ensureNotDisposed()
        validateAccount(account)
        return requireNativeImpl().delete(account)
    }

    override fun dispose() {
        if (disposedState) return
        disposedState = true
        backingNativeImpl?.dispose()
        backingNativeImpl = null
        boundFactory = null
        cachedUnsupportedFactory = null
    }

    private fun ensureNotDisposed() {
        if (disposedState) {
            throw GenericUiException("SecureCredentialStore for '$serviceName' has been disposed.")
        }
    }

    private fun validateAccount(account: String) {
        require(account.isNotBlank()) {
            "SecureCredentialStore account must not be blank."
        }
    }

    private fun activeFactoryOrNull(): NativeFactory? = factory ?: GenericUI.activeFactory

    private fun resolveNativeImplOrNull(): SecureCredentialStoreNativeImpl? {
        if (disposedState) return null
        val active = activeFactoryOrNull() ?: return null
        if (!active.supportsSecureCredentialStore) {
            return null
        }
        val existing = backingNativeImpl
        if (boundFactory === active && existing != null && !existing.isDisposed) {
            return existing
        }
        if (cachedUnsupportedFactory === active) {
            return null
        }
        return try {
            existing?.dispose()
            active.createSecureCredentialStore(serviceName).also { created ->
                boundFactory = active
                backingNativeImpl = created
                cachedUnsupportedFactory = null
            }
        } catch (_: UnsupportedBackendCapabilityException) {
            boundFactory = null
            backingNativeImpl = null
            cachedUnsupportedFactory = active
            null
        }
    }

    private fun requireNativeImpl(): SecureCredentialStoreNativeImpl {
        resolveNativeImplOrNull()?.let { return it }
        val active = activeFactoryOrNull()
        throw UnsupportedBackendCapabilityException(
            capability = CAPABILITY_NAME,
            backendName = active?.backendName ?: "uninitialized"
        )
    }

    companion object {
        private const val CAPABILITY_NAME: String = "secureCredentialStore"
    }
}
