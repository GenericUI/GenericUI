package com.nexustools.genericui.system

import com.nexustools.knode.jest.dsl.JestSuite
import com.nexustools.knode.jest.dsl.JestSuiteNode
import com.nexustools.knode.jest.dsl.jestSuite
import com.nexustools.knode.runtime.KNodeModuleId
import com.nexustools.knode.runtime.KNodeModuleRegistry

@JestSuite
val systemKNodeBootstrapSuite: JestSuiteNode = jestSuite("SystemKNodeBootstrapTest") {

    it("ensureDefaultModulesRegisteredRegistersCoreBuiltinsIdempotently") {
        KNodeModuleRegistry.clear()
        SystemKNodeBootstrap.ensureDefaultModulesRegistered()
        SystemKNodeBootstrap.ensureDefaultModulesRegistered()

        expect(KNodeModuleRegistry.isRegistered(KNodeModuleId.FS)).toBe(true)
        expect(KNodeModuleRegistry.isRegistered(KNodeModuleId.STREAM)).toBe(true)
        expect(KNodeModuleRegistry.isRegistered(KNodeModuleId.OS)).toBe(true)

        expect(KNodeModuleRegistry.isRegistered(KNodeModuleId.HTTP2)).toBe(false)
        expect(KNodeModuleRegistry.isRegistered(KNodeModuleId.READLINE)).toBe(false)
        expect(KNodeModuleRegistry.isRegistered(KNodeModuleId.CLUSTER)).toBe(false)
        expect(KNodeModuleRegistry.isRegistered(KNodeModuleId.VM)).toBe(false)
        expect(KNodeModuleRegistry.isRegistered(KNodeModuleId.V8)).toBe(false)
        expect(KNodeModuleRegistry.isRegistered(KNodeModuleId.INSPECTOR)).toBe(false)
    }
}
