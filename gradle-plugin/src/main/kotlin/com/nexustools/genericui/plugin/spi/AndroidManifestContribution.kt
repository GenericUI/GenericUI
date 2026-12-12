package com.nexustools.genericui.plugin.spi

import com.nexustools.genericui.plugin.GenericUiAndroidMetaDataSpec

/**
 * Android manifest additions (permissions, services, receivers, providers, application meta-data,
 * activity configChanges / attributes, Android 11+ `<queries>` intent actions, and companion
 * generated resource XML files) contributed by a [GenericUiExtensionContributor].
 */
data class AndroidManifestContribution(
    val permissions: List<String> = emptyList(),
    val services: List<AndroidServiceContribution> = emptyList(),
    val receivers: List<AndroidReceiverContribution> = emptyList(),
    val providers: List<AndroidProviderContribution> = emptyList(),
    val applicationMetaData: List<GenericUiAndroidMetaDataSpec> = emptyList(),
    val activityConfigChanges: List<String> = emptyList(),
    val activityAttributes: Map<String, String> = emptyMap(),
    val queryIntentActions: List<String> = emptyList(),
    val generatedResFiles: Map<String, String> = emptyMap()
)
