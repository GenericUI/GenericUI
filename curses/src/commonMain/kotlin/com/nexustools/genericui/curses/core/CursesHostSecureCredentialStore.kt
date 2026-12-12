package com.nexustools.genericui.curses.core

import com.nexustools.genericui.nativeimpl.system.SecureCredentialStoreNativeImpl

internal expect val isCursesHostSecureCredentialStoreSupported: Boolean

internal expect fun createCursesHostSecureCredentialStore(
    serviceName: String,
    backendName: String
): SecureCredentialStoreNativeImpl
