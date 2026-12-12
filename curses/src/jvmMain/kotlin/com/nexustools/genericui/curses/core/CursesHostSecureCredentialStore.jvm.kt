package com.nexustools.genericui.curses.core

import com.nexustools.genericui.exception.UnsupportedBackendCapabilityException
import com.nexustools.genericui.nativeimpl.system.SecureCredentialStoreNativeImpl

internal actual val isCursesHostSecureCredentialStoreSupported: Boolean = false

internal actual fun createCursesHostSecureCredentialStore(
    serviceName: String,
    backendName: String
): SecureCredentialStoreNativeImpl =
    throw UnsupportedBackendCapabilityException(
        capability = "secureCredentialStore",
        backendName = backendName
    )
