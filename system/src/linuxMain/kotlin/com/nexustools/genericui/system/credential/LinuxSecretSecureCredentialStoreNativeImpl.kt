@file:OptIn(kotlinx.cinterop.ExperimentalForeignApi::class)

package com.nexustools.genericui.system.credential

import com.nexustools.genericui.exception.GenericUiException
import com.nexustools.genericui.nativeimpl.system.SecureCredentialStoreNativeImpl
import com.nexustools.genericui.system.linux.secret.gui_secret_clear_sync
import com.nexustools.genericui.system.linux.secret.gui_secret_free
import com.nexustools.genericui.system.linux.secret.gui_secret_gerror_free
import com.nexustools.genericui.system.linux.secret.gui_secret_gerror_message
import com.nexustools.genericui.system.linux.secret.gui_secret_lookup_sync
import com.nexustools.genericui.system.linux.secret.gui_secret_store_sync
import com.nexustools.knode.runtime.KNodePlatformLock
import kotlinx.cinterop.COpaquePointer
import kotlinx.cinterop.COpaquePointerVar
import kotlinx.cinterop.alloc
import kotlinx.cinterop.cstr
import kotlinx.cinterop.memScoped
import kotlinx.cinterop.ptr
import kotlinx.cinterop.toKString
import kotlinx.cinterop.value
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.withContext
import platform.posix.RTLD_NOW
import platform.posix.dlerror
import platform.posix.dlopen
import platform.posix.dlsym
import kotlin.concurrent.Volatile

private object LinuxLibSecretBindings {
    const val SCHEMA_NAME: String = "com.nexustools.genericui.SecureCredential"
    const val COLLECTION_DEFAULT: String = "default"

    private val loadLock = KNodePlatformLock()
    private var initialized = false
    private var loadError: String? = null

    var fnStoreSync: COpaquePointer? = null
        private set
    var fnLookupSync: COpaquePointer? = null
        private set
    var fnClearSync: COpaquePointer? = null
        private set
    var fnPasswordFree: COpaquePointer? = null
        private set
    var fnGErrorFree: COpaquePointer? = null
        private set

    fun ensureLoaded() {
        loadLock.withLock {
            if (initialized) {
                loadError?.let { throw GenericUiException(it) }
                return@withLock
            }
            initialized = true

            val secretLib = openFirst("libsecret-1.so.0", "libsecret-1.so")
            if (secretLib == null) {
                val err = dlerror()?.toKString() ?: "library not found"
                val msg = "libsecret-1 is unavailable on this Linux system ($err)."
                loadError = msg
                throw GenericUiException(msg)
            }

            val glibLib = openFirst("libglib-2.0.so.0", "libglib-2.0.so")
            val store = dlsym(secretLib, "secret_password_store_sync")
            val lookup = dlsym(secretLib, "secret_password_lookup_sync")
            val clear = dlsym(secretLib, "secret_password_clear_sync")
            val pwdFree = dlsym(secretLib, "secret_password_free")
            val gerrFree = glibLib?.let { dlsym(it, "g_error_free") }

            if (store == null || lookup == null || clear == null || pwdFree == null) {
                val msg = "Failed resolving required libsecret symbols from libsecret-1."
                loadError = msg
                throw GenericUiException(msg)
            }

            fnStoreSync = store
            fnLookupSync = lookup
            fnClearSync = clear
            fnPasswordFree = pwdFree
            fnGErrorFree = gerrFree
        }
    }

    private fun openFirst(vararg names: String): COpaquePointer? {
        for (name in names) {
            val handle = dlopen(name, RTLD_NOW)
            if (handle != null) return handle
        }
        return null
    }
}

/**
 * Linux (`:gtk`, `:kde`, `:curses` linux*) `libsecret` (`secret_password_store_sync` /
 * `secret_password_lookup_sync` / `secret_password_clear_sync`) implementation of
 * [SecureCredentialStoreNativeImpl] communicating with D-Bus Secret Service (GNOME Keyring / KWallet).
 */
internal class LinuxSecretSecureCredentialStoreNativeImpl(
    override val serviceName: String
) : SecureCredentialStoreNativeImpl {

    private val lock = KNodePlatformLock()

    @Volatile
    private var disposedState: Boolean = false

    override val isDisposed: Boolean
        get() = disposedState

    override suspend fun get(account: String): String? = withContext(Dispatchers.IO) {
        lock.withLock {
            ensureNotDisposed()
            LinuxLibSecretBindings.ensureLoaded()
            memScoped {
                val errVar = alloc<COpaquePointerVar>()
                errVar.value = null
                val pwdPtr = gui_secret_lookup_sync(
                    fn_ptr = LinuxLibSecretBindings.fnLookupSync,
                    schema_name = LinuxLibSecretBindings.SCHEMA_NAME.cstr.ptr,
                    service = serviceName.cstr.ptr,
                    account = account.cstr.ptr,
                    err_out = errVar.ptr
                )
                val errPtr = errVar.value
                if (errPtr != null) {
                    val errMsg = readAndFreeGError(errPtr)
                    if (pwdPtr != null) {
                        gui_secret_free(LinuxLibSecretBindings.fnPasswordFree, pwdPtr)
                    }
                    throw GenericUiException("libsecret lookup failed for '$serviceName/$account': $errMsg")
                }
                if (pwdPtr == null) {
                    null
                } else {
                    try {
                        pwdPtr.toKString()
                    } finally {
                        gui_secret_free(LinuxLibSecretBindings.fnPasswordFree, pwdPtr)
                    }
                }
            }
        }
    }

    override suspend fun set(account: String, secret: String): Unit = withContext(Dispatchers.IO) {
        lock.withLock {
            ensureNotDisposed()
            LinuxLibSecretBindings.ensureLoaded()
            memScoped {
                val errVar = alloc<COpaquePointerVar>()
                errVar.value = null
                val label = "$serviceName ($account)"
                val ok = gui_secret_store_sync(
                    fn_ptr = LinuxLibSecretBindings.fnStoreSync,
                    schema_name = LinuxLibSecretBindings.SCHEMA_NAME.cstr.ptr,
                    collection = LinuxLibSecretBindings.COLLECTION_DEFAULT.cstr.ptr,
                    label = label.cstr.ptr,
                    password = secret.cstr.ptr,
                    service = serviceName.cstr.ptr,
                    account = account.cstr.ptr,
                    err_out = errVar.ptr
                )
                val errPtr = errVar.value
                if (errPtr != null) {
                    val errMsg = readAndFreeGError(errPtr)
                    throw GenericUiException("libsecret store failed for '$serviceName/$account': $errMsg")
                }
                if (ok == 0) {
                    throw GenericUiException("libsecret store failed for '$serviceName/$account' without GError details.")
                }
            }
        }
    }

    override suspend fun delete(account: String): Boolean = withContext(Dispatchers.IO) {
        lock.withLock {
            ensureNotDisposed()
            LinuxLibSecretBindings.ensureLoaded()
            memScoped {
                val errVar = alloc<COpaquePointerVar>()
                errVar.value = null
                val cleared = gui_secret_clear_sync(
                    fn_ptr = LinuxLibSecretBindings.fnClearSync,
                    schema_name = LinuxLibSecretBindings.SCHEMA_NAME.cstr.ptr,
                    service = serviceName.cstr.ptr,
                    account = account.cstr.ptr,
                    err_out = errVar.ptr
                )
                val errPtr = errVar.value
                if (errPtr != null) {
                    val errMsg = readAndFreeGError(errPtr)
                    throw GenericUiException("libsecret clear failed for '$serviceName/$account': $errMsg")
                }
                cleared != 0
            }
        }
    }

    override fun dispose() {
        disposedState = true
    }

    private fun ensureNotDisposed() {
        if (disposedState) {
            throw GenericUiException("LinuxSecretSecureCredentialStoreNativeImpl for '$serviceName' has been disposed.")
        }
    }

    private fun readAndFreeGError(errPtr: COpaquePointer): String {
        val message = gui_secret_gerror_message(errPtr)?.toKString() ?: "unknown GError"
        gui_secret_gerror_free(LinuxLibSecretBindings.fnGErrorFree, errPtr)
        return message
    }
}
