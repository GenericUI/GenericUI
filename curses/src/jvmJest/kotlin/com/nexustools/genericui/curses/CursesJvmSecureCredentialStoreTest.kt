package com.nexustools.genericui.curses

import com.nexustools.genericui.curses.core.CursesNativeFactory
import com.nexustools.genericui.exception.UnsupportedBackendCapabilityException
import com.nexustools.genericui.util.SecureCredentialStore
import com.nexustools.knode.jest.dsl.JestSuite
import com.nexustools.knode.jest.dsl.JestSuiteNode
import com.nexustools.knode.jest.dsl.jestSuite

@JestSuite
val cursesJvmSecureCredentialStoreSuite: JestSuiteNode = jestSuite("CursesJvmSecureCredentialStoreTest") {
    it("reports unavailable on Curses JVM") {
        val factory = CursesNativeFactory()
        expect(factory.supportsSecureCredentialStore).toBe(false)

        val store = SecureCredentialStore("GenericUI.CursesJvmTest", factory = factory)
        expect(store.isAvailable).toBe(false)

        var threw = false
        try {
            store.set("api-key", "secret")
        } catch (_: UnsupportedBackendCapabilityException) {
            threw = true
        }
        expect(threw).toBe(true)
        store.dispose()
    }
}
