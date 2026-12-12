package com.nexustools.genericui.curses

import com.nexustools.genericui.curses.core.CursesNativeFactory
import com.nexustools.genericui.util.SecureCredentialStore
import com.nexustools.knode.jest.dsl.JestSuite
import com.nexustools.knode.jest.dsl.JestSuiteNode
import com.nexustools.knode.jest.dsl.jestSuite
import platform.posix.getpid

@JestSuite
val cursesWindowsSecureCredentialStoreSuite: JestSuiteNode = jestSuite("CursesWindowsSecureCredentialStoreTest") {
    it("shares Windows Win32 credential store on Curses mingwX64") {
        val factory = CursesNativeFactory()
        expect(factory.supportsSecureCredentialStore).toBe(true)

        val service = "GenericUI.CursesWinCredTest.${getpid()}"
        val account = "api-key"
        val store = SecureCredentialStore(serviceName = service, factory = factory)
        expect(store.isAvailable).toBe(true)

        try {
            store.set(account, "sk-curses-win")
            expect(store.get(account)).toBe("sk-curses-win")
            expect(store.delete(account)).toBe(true)
            expect(store.get(account)).toBeNull()
        } finally {
            store.delete(account)
            store.dispose()
        }
    }
}
