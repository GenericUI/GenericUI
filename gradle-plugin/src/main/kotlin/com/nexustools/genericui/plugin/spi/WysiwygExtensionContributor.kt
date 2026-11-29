package com.nexustools.genericui.plugin.spi

import com.nexustools.genericui.plugin.GenericUiVariantScope

/**
 * Built-in SPI contributor for `:extensions:ui:wysiwyg` (and `:extensions:ui:wysiwyg:dsl`)
 * registering default WYSIWYG base styles on application startup without introducing any
 * direct `:common` -> extension or Alien/Canvas2D dependency.
 */
object WysiwygExtensionContributor : GenericUiExtensionContributor {

    const val WYSIWYG_MODULE_PATH: String = ":extensions:ui:wysiwyg"
    const val WYSIWYG_DSL_MODULE_PATH: String = ":extensions:ui:wysiwyg:dsl"

    override val extensionModulePath: String = WYSIWYG_MODULE_PATH

    override val dslModulePath: String = WYSIWYG_DSL_MODULE_PATH

    override fun providerInstallerCalls(
        backendScope: GenericUiVariantScope,
        context: ExtensionBuildContext
    ): List<String> {
        val active = context.enabledExtensionModulePaths + context.customExtensionModulePaths
        if (WYSIWYG_MODULE_PATH !in active) return emptyList()
        return listOf("com.nexustools.genericui.ext.wysiwyg.WysiwygExtension.ensureStyleSheetRegistered()")
    }
}
