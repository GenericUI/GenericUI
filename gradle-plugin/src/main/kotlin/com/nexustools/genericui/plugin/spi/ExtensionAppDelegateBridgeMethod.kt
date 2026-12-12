package com.nexustools.genericui.plugin.spi

/**
 * Bridge method Pair emitted across generated Kotlin iOS/iPadOS `GenericUiIosAppDelegateBridge`
 * and Swift `GenericUiIosAppDelegateAdaptor` when contributed by an enabled extension.
 */
data class ExtensionAppDelegateBridgeMethod(
    val kotlinBridgeMethodName: String,
    val kotlinParameters: String,
    val kotlinBodyExpression: String,
    val swiftDelegateSignature: String,
    val swiftDelegateBody: String
)
