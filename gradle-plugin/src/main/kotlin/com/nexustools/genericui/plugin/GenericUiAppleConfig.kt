package com.nexustools.genericui.plugin

import org.gradle.api.Action

/**
 * Apple-specific variant configuration block (`appleCommon`, `iosCommon`, `macos`, `ios`, `ipados`)
 * extending [GenericUiVariantConfig] with `optimization { ... }`.
 */
open class GenericUiAppleConfig(scope: GenericUiVariantScope) : GenericUiVariantConfig(scope) {
    val optimizationConfig: GenericUiAppleOptimizationConfig = GenericUiAppleOptimizationConfig()

    /** Configures Apple size optimization, symbol stripping, linkmap resource pruning, and host mode. */
    fun optimization(action: Action<in GenericUiAppleOptimizationConfig>) {
        action.execute(optimizationConfig)
    }
}
