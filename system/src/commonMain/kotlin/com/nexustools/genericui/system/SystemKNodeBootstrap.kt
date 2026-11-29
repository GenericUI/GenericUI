package com.nexustools.genericui.system

import com.nexustools.knode.modules.crypto.KNodeCryptoModuleProvider
import com.nexustools.knode.modules.dgram.KNodeDgramModuleProvider
import com.nexustools.knode.modules.dns.KNodeDnsModuleProvider
import com.nexustools.knode.modules.fetch.KNodeFetchModuleProvider
import com.nexustools.knode.modules.fs.KNodeFsModuleProvider
import com.nexustools.knode.modules.http.KNodeHttpModuleProvider
import com.nexustools.knode.modules.https.KNodeHttpsModuleProvider
import com.nexustools.knode.modules.net.KNodeNetModuleProvider
import com.nexustools.knode.modules.os.KNodeOsModuleProvider
import com.nexustools.knode.modules.path.KNodePathModuleProvider
import com.nexustools.knode.modules.stream.KNodeStreamModuleProvider
import com.nexustools.knode.modules.tls.KNodeTlsModuleProvider
import com.nexustools.knode.modules.url.KNodeUrlModuleProvider
import com.nexustools.knode.modules.zlib.KNodeZlibModuleProvider
import com.nexustools.knode.runtime.KNodeBuiltinModule
import com.nexustools.knode.runtime.KNodeBuiltinModuleProvider
import com.nexustools.knode.runtime.KNodeModuleRegistry

/**
 * Registers KNode's built-in module providers into [KNodeModuleRegistry] for all non-Web
 * GenericUI system targets when not already registered by an application bootstrap.
 */
object SystemKNodeBootstrap {

    private val defaultProviders: List<KNodeBuiltinModuleProvider<out KNodeBuiltinModule>> = listOf(
        KNodeFsModuleProvider,
        KNodeStreamModuleProvider,
        KNodePathModuleProvider,
        KNodeOsModuleProvider,
        KNodeNetModuleProvider,
        KNodeTlsModuleProvider,
        KNodeDgramModuleProvider,
        KNodeDnsModuleProvider,
        KNodeHttpModuleProvider,
        KNodeHttpsModuleProvider,
        KNodeFetchModuleProvider,
        KNodeUrlModuleProvider,
        KNodeCryptoModuleProvider,
        KNodeZlibModuleProvider
    )

    fun ensureDefaultModulesRegistered() {
        for (provider in defaultProviders) {
            if (!KNodeModuleRegistry.isRegistered(provider.moduleId)) {
                KNodeModuleRegistry.registerProvider(provider)
            }
        }
    }
}
