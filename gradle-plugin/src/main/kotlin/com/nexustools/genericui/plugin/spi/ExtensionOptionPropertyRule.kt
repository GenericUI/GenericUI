package com.nexustools.genericui.plugin.spi

/**
 * Declarative rule mapping an optional build option key to a runtime
 * `GenericUiExtensionRegistry.setExtensionProperty(propertyName, literal)` call.
 */
data class ExtensionOptionPropertyRule(
    val propertyName: String,
    val optionKey: String,
    val valueType: String = "boolean",
    val defaultValue: String = "false",
    val requiredActiveModulePath: String? = null
)
