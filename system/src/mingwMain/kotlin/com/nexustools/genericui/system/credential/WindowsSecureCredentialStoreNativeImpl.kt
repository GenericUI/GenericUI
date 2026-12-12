@file:OptIn(kotlinx.cinterop.ExperimentalForeignApi::class)

package com.nexustools.genericui.system.credential

import com.nexustools.genericui.exception.GenericUiException
import com.nexustools.genericui.nativeimpl.system.SecureCredentialStoreNativeImpl
import com.nexustools.knode.runtime.KNodePlatformLock
import kotlinx.cinterop.ByteVar
import kotlinx.cinterop.CFunction
import kotlinx.cinterop.COpaquePointer
import kotlinx.cinterop.COpaquePointerVar
import kotlinx.cinterop.CPointer
import kotlinx.cinterop.UIntVar
import kotlinx.cinterop.UShortVar
import kotlinx.cinterop.addressOf
import kotlinx.cinterop.alloc
import kotlinx.cinterop.allocArray
import kotlinx.cinterop.cstr
import kotlinx.cinterop.invoke
import kotlinx.cinterop.memScoped
import kotlinx.cinterop.plus
import kotlinx.cinterop.pointed
import kotlinx.cinterop.ptr
import kotlinx.cinterop.readBytes
import kotlinx.cinterop.reinterpret
import kotlinx.cinterop.set
import kotlinx.cinterop.usePinned
import kotlinx.cinterop.value
import kotlinx.cinterop.wcstr
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.withContext
import platform.windows.ERROR_NOT_FOUND
import platform.windows.GetLastError
import platform.windows.GetProcAddress
import platform.windows.LoadLibraryW
import kotlin.concurrent.Volatile

private object Win32CredBindings {
    const val CRED_TYPE_GENERIC: UInt = 1u
    const val CRED_PERSIST_LOCAL_MACHINE: UInt = 2u

    // x86_64 _CREDENTIALW layout (80 bytes)
    const val STRUCT_SIZE: Int = 80
    const val OFF_FLAGS: Int = 0
    const val OFF_TYPE: Int = 4
    const val OFF_TARGET_NAME: Int = 8
    const val OFF_BLOB_SIZE: Int = 32
    const val OFF_BLOB_PTR: Int = 40
    const val OFF_PERSIST: Int = 48
    const val OFF_USER_NAME: Int = 72

    private val loadLock = KNodePlatformLock()
    private var loaded = false
    private var loadError: String? = null

    private var fnCredWriteW: CPointer<CFunction<(COpaquePointer?, UInt) -> Int>>? = null
    private var fnCredReadW: CPointer<CFunction<(CPointer<UShortVar>?, UInt, UInt, CPointer<COpaquePointerVar>?) -> Int>>? = null
    private var fnCredDeleteW: CPointer<CFunction<(CPointer<UShortVar>?, UInt, UInt) -> Int>>? = null
    private var fnCredFree: CPointer<CFunction<(COpaquePointer?) -> Unit>>? = null

    fun ensureLoaded() {
        loadLock.withLock {
            if (loaded) {
                loadError?.let { throw GenericUiException(it) }
                return@withLock
            }
            loaded = true
            val module = LoadLibraryW("advapi32.dll")
            if (module == null) {
                val msg = "Failed loading advapi32.dll for Windows Credential Manager (Win32 error ${GetLastError()})."
                loadError = msg
                throw GenericUiException(msg)
            }
            val writeSym = GetProcAddress(module, "CredWriteW")
            val readSym = GetProcAddress(module, "CredReadW")
            val deleteSym = GetProcAddress(module, "CredDeleteW")
            val freeSym = GetProcAddress(module, "CredFree")
            if (writeSym == null || readSym == null || deleteSym == null || freeSym == null) {
                val msg = "Failed resolving CredWriteW/CredReadW/CredDeleteW/CredFree from advapi32.dll."
                loadError = msg
                throw GenericUiException(msg)
            }
            fnCredWriteW = writeSym.reinterpret()
            fnCredReadW = readSym.reinterpret()
            fnCredDeleteW = deleteSym.reinterpret()
            fnCredFree = freeSym.reinterpret()
        }
    }

    fun credWriteW(credential: COpaquePointer, flags: UInt): Int =
        fnCredWriteW!!.invoke(credential, flags)

    fun credReadW(targetName: CPointer<UShortVar>, type: UInt, flags: UInt, outPtr: CPointer<COpaquePointerVar>): Int =
        fnCredReadW!!.invoke(targetName, type, flags, outPtr)

    fun credDeleteW(targetName: CPointer<UShortVar>, type: UInt, flags: UInt): Int =
        fnCredDeleteW!!.invoke(targetName, type, flags)

    fun credFree(buffer: COpaquePointer) {
        fnCredFree!!.invoke(buffer)
    }
}

/**
 * Windows Win32 Credential Manager (`CredWriteW` / `CredReadW` / `CredDeleteW`) implementation
 * of [SecureCredentialStoreNativeImpl] using `CRED_TYPE_GENERIC` targets formatted as
 * `"<serviceName>/<account>"` and UTF-16LE secret blobs.
 */
internal class WindowsSecureCredentialStoreNativeImpl(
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
            Win32CredBindings.ensureLoaded()
            val target = targetName(account)
            memScoped {
                val credPtrVar = alloc<COpaquePointerVar>()
                credPtrVar.value = null
                val ok = Win32CredBindings.credReadW(
                    targetName = target.wcstr.ptr,
                    type = Win32CredBindings.CRED_TYPE_GENERIC,
                    flags = 0u,
                    outPtr = credPtrVar.ptr
                )
                if (ok == 0) {
                    val err = GetLastError()
                    if (err == ERROR_NOT_FOUND.toUInt()) {
                        return@withLock null
                    }
                    throw GenericUiException("Windows CredReadW failed for '$target' (Win32 error $err).")
                }
                val credPtr = credPtrVar.value
                    ?: throw GenericUiException("Windows CredReadW returned null pointer for '$target'.")
                try {
                    val base = credPtr.reinterpret<ByteVar>()
                    val blobSize = base.plus(Win32CredBindings.OFF_BLOB_SIZE)!!.reinterpret<UIntVar>().pointed.value.toInt()
                    if (blobSize <= 0) {
                        return@withLock ""
                    }
                    val blobPtr = base.plus(Win32CredBindings.OFF_BLOB_PTR)!!.reinterpret<COpaquePointerVar>().pointed.value
                        ?: throw GenericUiException("Windows CredReadW returned null CredentialBlob for '$target'.")
                    val rawBytes = blobPtr.reinterpret<ByteVar>().readBytes(blobSize)
                    decodeUtf16Le(rawBytes, target)
                } finally {
                    Win32CredBindings.credFree(credPtr)
                }
            }
        }
    }

    override suspend fun set(account: String, secret: String): Unit = withContext(Dispatchers.IO) {
        lock.withLock {
            ensureNotDisposed()
            Win32CredBindings.ensureLoaded()
            val target = targetName(account)
            val utf16Bytes = encodeUtf16Le(secret)
            memScoped {
                val credBuf = allocArray<ByteVar>(Win32CredBindings.STRUCT_SIZE)
                for (i in 0 until Win32CredBindings.STRUCT_SIZE) {
                    credBuf[i] = 0
                }
                val targetPtr = target.wcstr.ptr
                val userPtr = account.wcstr.ptr
                credBuf.plus(Win32CredBindings.OFF_FLAGS)!!.reinterpret<UIntVar>().pointed.value = 0u
                credBuf.plus(Win32CredBindings.OFF_TYPE)!!.reinterpret<UIntVar>().pointed.value = Win32CredBindings.CRED_TYPE_GENERIC
                credBuf.plus(Win32CredBindings.OFF_TARGET_NAME)!!.reinterpret<COpaquePointerVar>().pointed.value = targetPtr
                credBuf.plus(Win32CredBindings.OFF_PERSIST)!!.reinterpret<UIntVar>().pointed.value = Win32CredBindings.CRED_PERSIST_LOCAL_MACHINE
                credBuf.plus(Win32CredBindings.OFF_USER_NAME)!!.reinterpret<COpaquePointerVar>().pointed.value = userPtr

                if (utf16Bytes.isEmpty()) {
                    credBuf.plus(Win32CredBindings.OFF_BLOB_SIZE)!!.reinterpret<UIntVar>().pointed.value = 0u
                    credBuf.plus(Win32CredBindings.OFF_BLOB_PTR)!!.reinterpret<COpaquePointerVar>().pointed.value = null
                    if (Win32CredBindings.credWriteW(credBuf, 0u) == 0) {
                        val err = GetLastError()
                        throw GenericUiException("Windows CredWriteW failed for '$target' (Win32 error $err).")
                    }
                } else {
                    utf16Bytes.usePinned { pinned ->
                        credBuf.plus(Win32CredBindings.OFF_BLOB_SIZE)!!.reinterpret<UIntVar>().pointed.value = utf16Bytes.size.toUInt()
                        credBuf.plus(Win32CredBindings.OFF_BLOB_PTR)!!.reinterpret<COpaquePointerVar>().pointed.value = pinned.addressOf(0)
                        if (Win32CredBindings.credWriteW(credBuf, 0u) == 0) {
                            val err = GetLastError()
                            throw GenericUiException("Windows CredWriteW failed for '$target' (Win32 error $err).")
                        }
                    }
                }
            }
        }
    }

    override suspend fun delete(account: String): Boolean = withContext(Dispatchers.IO) {
        lock.withLock {
            ensureNotDisposed()
            Win32CredBindings.ensureLoaded()
            val target = targetName(account)
            memScoped {
                val ok = Win32CredBindings.credDeleteW(
                    targetName = target.wcstr.ptr,
                    type = Win32CredBindings.CRED_TYPE_GENERIC,
                    flags = 0u
                )
                if (ok == 0) {
                    val err = GetLastError()
                    if (err == ERROR_NOT_FOUND.toUInt()) {
                        return@withLock false
                    }
                    throw GenericUiException("Windows CredDeleteW failed for '$target' (Win32 error $err).")
                }
                true
            }
        }
    }

    override fun dispose() {
        disposedState = true
    }

    private fun ensureNotDisposed() {
        if (disposedState) {
            throw GenericUiException("WindowsSecureCredentialStoreNativeImpl for '$serviceName' has been disposed.")
        }
    }

    private fun targetName(account: String): String = "$serviceName/$account"

    private fun encodeUtf16Le(text: String): ByteArray {
        val out = ByteArray(text.length * 2)
        for (i in text.indices) {
            val code = text[i].code
            out[i * 2] = (code and 0xFF).toByte()
            out[i * 2 + 1] = ((code ushr 8) and 0xFF).toByte()
        }
        return out
    }

    private fun decodeUtf16Le(bytes: ByteArray, target: String): String {
        if (bytes.size % 2 != 0) {
            throw GenericUiException("Corrupted UTF-16LE credential blob size (${bytes.size}) for '$target'.")
        }
        val charCount = bytes.size / 2
        val chars = CharArray(charCount)
        for (i in 0 until charCount) {
            val lo = bytes[i * 2].toInt() and 0xFF
            val hi = bytes[i * 2 + 1].toInt() and 0xFF
            chars[i] = Char((hi shl 8) or lo)
        }
        return chars.concatToString()
    }
}
