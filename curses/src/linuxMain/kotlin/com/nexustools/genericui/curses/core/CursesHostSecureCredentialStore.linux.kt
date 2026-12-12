package com.nexustools.genericui.curses.core

import com.nexustools.genericui.nativeimpl.system.SecureCredentialStoreNativeImpl
import com.nexustools.genericui.system.credential.LinuxSecretSecureCredentialStoreNativeImpl

internal actual val isCursesHostSecureCredentialStoreSupported: Boolean = true

internal actual fun createCursesHostSecureCredentialStore(
    serviceName: String,
    backendName: String
): SecureCredentialStoreNativeImpl = LinuxSecretSecureCredentialStoreNativeImpl(serviceName)
