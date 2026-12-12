package com.nexustools.genericui.plugin.spi

import com.nexustools.genericui.plugin.GenericUiVariantScope

/**
 * Entrypoint hook emitted inside generated backend `main(...)` launcher functions by
 * [com.nexustools.genericui.plugin.GenericUiGenerateLaunchersTask].
 */
data class ExtensionMainLaunchHook(
    val scope: GenericUiVariantScope,
    val preLaunchStatements: List<String> = emptyList(),
    val requiresDescriptorInPreLaunch: Boolean = false,
    val workerBranchCondition: String? = null,
    val includeDescriptorAndFragmentSetupInWorkerBranch: Boolean = false,
    val workerBranchStatements: List<String> = emptyList()
)
