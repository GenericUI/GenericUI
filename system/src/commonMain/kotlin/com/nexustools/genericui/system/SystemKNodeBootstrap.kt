package com.nexustools.genericui.system

import com.nexustools.knode.modules.fs.KNodeFsModuleProvider
import com.nexustools.knode.modules.os.KNodeOsModuleProvider
import com.nexustools.knode.modules.stream.KNodeStreamModuleProvider
import com.nexustools.knode.runtime.KNodeBuiltinModule
import com.nexustools.knode.runtime.KNodeBuiltinModuleProvider
import com.nexustools.knode.runtime.KNodeModuleRegistry

/**
 * Registers GenericUI's minimal core KNode built-in module providers (`fs`, `stream`, `os`) into
 * [KNodeModuleRegistry] for non-Web system targets when not already registered by the application's
 * generated `KNodeGeneratedBootstrap.install()` (or extension/test bootstraps).
 */
object SystemKNodeBootstrap {

    private val defaultProviders: List<KNodeBuiltinModuleProvider<out KNodeBuiltinModule>> = listOf(
        KNodeFsModuleProvider,
        KNodeStreamModuleProvider,
        KNodeOsModuleProvider
    )

    fun ensureDefaultModulesRegistered() {
        for (provider in defaultProviders) {
            if (!KNodeModuleRegistry.isRegistered(provider.moduleId)) {
                KNodeModuleRegistry.registerProvider(provider)
            }
        }
    }
}
