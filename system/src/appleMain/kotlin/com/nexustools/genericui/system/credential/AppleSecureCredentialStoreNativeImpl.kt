@file:OptIn(kotlinx.cinterop.ExperimentalForeignApi::class)

package com.nexustools.genericui.system.credential

import com.nexustools.genericui.exception.GenericUiException
import com.nexustools.genericui.nativeimpl.system.SecureCredentialStoreNativeImpl
import com.nexustools.knode.runtime.KNodePlatformLock
import kotlinx.cinterop.ByteVar
import kotlinx.cinterop.UByteVar
import kotlinx.cinterop.addressOf
import kotlinx.cinterop.alloc
import kotlinx.cinterop.memScoped
import kotlinx.cinterop.ptr
import kotlinx.cinterop.readBytes
import kotlinx.cinterop.reinterpret
import kotlinx.cinterop.usePinned
import kotlinx.cinterop.value
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.withContext
import platform.CoreFoundation.CFDataCreate
import platform.CoreFoundation.CFDataGetBytePtr
import platform.CoreFoundation.CFDataGetLength
import platform.CoreFoundation.CFDataRef
import platform.CoreFoundation.CFDictionaryCreateMutable
import platform.CoreFoundation.CFDictionarySetValue
import platform.CoreFoundation.CFMutableDictionaryRef
import platform.CoreFoundation.CFRelease
import platform.CoreFoundation.CFStringCreateWithCString
import platform.CoreFoundation.CFTypeRef
import platform.CoreFoundation.CFTypeRefVar
import platform.CoreFoundation.kCFAllocatorDefault
import platform.CoreFoundation.kCFBooleanTrue
import platform.CoreFoundation.kCFStringEncodingUTF8
import platform.CoreFoundation.kCFTypeDictionaryKeyCallBacks
import platform.CoreFoundation.kCFTypeDictionaryValueCallBacks
import platform.Security.SecItemAdd
import platform.Security.SecItemCopyMatching
import platform.Security.SecItemDelete
import platform.Security.SecItemUpdate
import platform.Security.errSecDuplicateItem
import platform.Security.errSecItemNotFound
import platform.Security.errSecSuccess
import platform.Security.kSecAttrAccount
import platform.Security.kSecAttrService
import platform.Security.kSecClass
import platform.Security.kSecClassGenericPassword
import platform.Security.kSecMatchLimit
import platform.Security.kSecMatchLimitOne
import platform.Security.kSecReturnData
import platform.Security.kSecValueData
import kotlin.concurrent.Volatile

/**
 * Apple Security framework Keychain (`SecItemAdd` / `SecItemCopyMatching` / `SecItemUpdate` /
 * `SecItemDelete`) implementation of [SecureCredentialStoreNativeImpl] using `kSecClassGenericPassword`.
 */
internal class AppleSecureCredentialStoreNativeImpl(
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
            val toRelease = ArrayList<CFTypeRef>(4)
            try {
                val query = createBaseQuery(account, toRelease)
                CFDictionarySetValue(query, kSecReturnData, kCFBooleanTrue)
                CFDictionarySetValue(query, kSecMatchLimit, kSecMatchLimitOne)
                memScoped {
                    val resultVar = alloc<CFTypeRefVar>()
                    val status = SecItemCopyMatching(query, resultVar.ptr)
                    when (status) {
                        errSecSuccess -> {
                            val cfDataRef = resultVar.value
                                ?: throw GenericUiException("Keychain SecItemCopyMatching returned null data for '$serviceName/$account'.")
                            try {
                                val dataRef: CFDataRef = cfDataRef.reinterpret()
                                val length = CFDataGetLength(dataRef).toInt()
                                if (length <= 0) {
                                    ""
                                } else {
                                    val bytesPtr = CFDataGetBytePtr(dataRef)
                                        ?: throw GenericUiException("Keychain CFDataGetBytePtr returned null for '$serviceName/$account'.")
                                    bytesPtr.reinterpret<ByteVar>().readBytes(length).decodeToString()
                                }
                            } finally {
                                CFRelease(cfDataRef)
                            }
                        }
                        errSecItemNotFound -> null
                        else -> throw GenericUiException("Keychain SecItemCopyMatching failed for '$serviceName/$account' (OSStatus $status).")
                    }
                }
            } finally {
                releaseAll(toRelease)
            }
        }
    }

    override suspend fun set(account: String, secret: String): Unit = withContext(Dispatchers.IO) {
        lock.withLock {
            ensureNotDisposed()
            val toRelease = ArrayList<CFTypeRef>(6)
            try {
                val query = createBaseQuery(account, toRelease)
                val valueData = createCfData(secret.encodeToByteArray(), toRelease)
                val updateAttrs = createMutableDict(toRelease)
                CFDictionarySetValue(updateAttrs, kSecValueData, valueData)

                val updateStatus = SecItemUpdate(query, updateAttrs)
                when (updateStatus) {
                    errSecSuccess -> Unit
                    errSecItemNotFound -> {
                        val addAttrs = createBaseQuery(account, toRelease)
                        CFDictionarySetValue(addAttrs, kSecValueData, valueData)
                        val addStatus = SecItemAdd(addAttrs, null)
                        if (addStatus == errSecDuplicateItem) {
                            val retryStatus = SecItemUpdate(query, updateAttrs)
                            if (retryStatus != errSecSuccess) {
                                throw GenericUiException("Keychain SecItemUpdate retry failed for '$serviceName/$account' (OSStatus $retryStatus).")
                            }
                        } else if (addStatus != errSecSuccess) {
                            throw GenericUiException("Keychain SecItemAdd failed for '$serviceName/$account' (OSStatus $addStatus).")
                        }
                    }
                    else -> throw GenericUiException("Keychain SecItemUpdate failed for '$serviceName/$account' (OSStatus $updateStatus).")
                }
            } finally {
                releaseAll(toRelease)
            }
        }
    }

    override suspend fun delete(account: String): Boolean = withContext(Dispatchers.IO) {
        lock.withLock {
            ensureNotDisposed()
            val toRelease = ArrayList<CFTypeRef>(4)
            try {
                val query = createBaseQuery(account, toRelease)
                val status = SecItemDelete(query)
                when (status) {
                    errSecSuccess -> true
                    errSecItemNotFound -> false
                    else -> throw GenericUiException("Keychain SecItemDelete failed for '$serviceName/$account' (OSStatus $status).")
                }
            } finally {
                releaseAll(toRelease)
            }
        }
    }

    override fun dispose() {
        disposedState = true
    }

    private fun ensureNotDisposed() {
        if (disposedState) {
            throw GenericUiException("AppleSecureCredentialStoreNativeImpl for '$serviceName' has been disposed.")
        }
    }

    private fun createMutableDict(toRelease: MutableList<CFTypeRef>): CFMutableDictionaryRef {
        val dict = CFDictionaryCreateMutable(
            kCFAllocatorDefault,
            0,
            kCFTypeDictionaryKeyCallBacks.ptr,
            kCFTypeDictionaryValueCallBacks.ptr
        ) ?: throw GenericUiException("Failed to allocate CoreFoundation CFDictionary.")
        toRelease.add(dict)
        return dict
    }

    private fun createCfString(value: String, toRelease: MutableList<CFTypeRef>): CFTypeRef {
        val cfStr = CFStringCreateWithCString(kCFAllocatorDefault, value, kCFStringEncodingUTF8)
            ?: throw GenericUiException("Failed to allocate CoreFoundation CFString.")
        toRelease.add(cfStr)
        return cfStr
    }

    private fun createCfData(bytes: ByteArray, toRelease: MutableList<CFTypeRef>): CFTypeRef {
        val cfData = if (bytes.isEmpty()) {
            CFDataCreate(kCFAllocatorDefault, null, 0)
        } else {
            bytes.usePinned { pinned ->
                CFDataCreate(
                    kCFAllocatorDefault,
                    pinned.addressOf(0).reinterpret<UByteVar>(),
                    bytes.size.toLong()
                )
            }
        } ?: throw GenericUiException("Failed to allocate CoreFoundation CFData.")
        toRelease.add(cfData)
        return cfData
    }

    private fun createBaseQuery(account: String, toRelease: MutableList<CFTypeRef>): CFMutableDictionaryRef {
        val dict = createMutableDict(toRelease)
        val serviceCf = createCfString(serviceName, toRelease)
        val accountCf = createCfString(account, toRelease)
        CFDictionarySetValue(dict, kSecClass, kSecClassGenericPassword)
        CFDictionarySetValue(dict, kSecAttrService, serviceCf)
        CFDictionarySetValue(dict, kSecAttrAccount, accountCf)
        return dict
    }

    private fun releaseAll(refs: List<CFTypeRef>) {
        for (i in refs.indices.reversed()) {
            CFRelease(refs[i])
        }
    }
}
