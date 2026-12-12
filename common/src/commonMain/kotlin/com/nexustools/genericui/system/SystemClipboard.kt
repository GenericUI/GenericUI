package com.nexustools.genericui.system

import com.nexustools.genericui.core.GenericUI
import com.nexustools.genericui.core.NativeFactory
import com.nexustools.genericui.exception.NativeUninitializedException
import com.nexustools.genericui.exception.UnsupportedBackendCapabilityException
import com.nexustools.genericui.threading.PlatformReentrantLock
import com.nexustools.genericui.threading.withLock

/**
 * Cross-platform system clipboard facade delegating text operations to [NativeFactory.createClipboardService].
 */
object SystemClipboard {
    private val lock: PlatformReentrantLock = PlatformReentrantLock()
    private var cachedFactory: NativeFactory? = null
    private var cachedService: ClipboardService? = null

    val isSupported: Boolean
        get() = GenericUI.activeFactory?.supportsClipboardService == true

    private fun requireService(operationName: String): ClipboardService {
        val factory = GenericUI.activeFactory
            ?: throw NativeUninitializedException("SystemClipboard", operationName)
        if (!factory.supportsClipboardService) {
            throw UnsupportedBackendCapabilityException(
                capability = "clipboardService",
                backendName = factory.backendName
            )
        }
        return lock.withLock {
            val existing = cachedService
            if (cachedFactory === factory && existing != null && !existing.isDisposed) {
                existing
            } else {
                existing?.dispose()
                factory.createClipboardService().also { created ->
                    cachedFactory = factory
                    cachedService = created
                }
            }
        }
    }

    fun hasText(): Boolean = requireService("hasText").hasText()

    fun getText(): String? = requireService("getText").getText()

    fun setText(text: String) {
        requireService("setText").setText(text)
    }

    fun clear() {
        requireService("clear").clear()
    }

    suspend fun getTextAsync(): String? = requireService("getTextAsync").getTextAsync()

    suspend fun setTextAsync(text: String) {
        requireService("setTextAsync").setTextAsync(text)
    }

    internal fun resetForTests() {
        lock.withLock {
            cachedService?.dispose()
            cachedService = null
            cachedFactory = null
        }
    }
}
