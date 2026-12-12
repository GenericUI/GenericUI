package com.nexustools.genericui.ide.generator

import com.nexustools.genericui.ide.model.ExtensionSelection

/**
 * Structured inspection result of the `extensions { ... }` section inside `genericui { ... }`,
 * capturing catalog-recognized selections, `custom(":...")` module paths, verbatim extension
 * configuration blocks, and unknown or third-party statements/blocks so edits preserve
 * everything non-destructively.
 */
data class ParsedExtensionsBlock(
    val selectedExtensions: Set<ExtensionSelection> = emptySet(),
    val customPaths: Set<String> = emptySet(),
    val configuredBlocks: Map<String, String> = emptyMap(),
    val preservedStatements: List<String> = emptyList()
)
