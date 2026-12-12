package com.nexustools.genericui.plugin.spi

import com.nexustools.genericui.plugin.GenericUiDiscoveredFragment
import com.nexustools.genericui.plugin.GenericUiVariantScope
import com.nexustools.knode.gradle.spi.KNodeExtensionBuildContext

/**
 * Built-in SPI contributor for `:extensions:ui:remote` and its 5 companion `:remote`
 * extension modules (`canvas2d:remote`, `canvas3d:remote`, `svg:remote`, `media:remote`, `text2speech:remote`).
 */
object RemoteExtensionContributor : GenericUiExtensionContributor {

    const val REMOTE_MODULE_PATH: String = ":extensions:ui:remote"
    const val CANVAS2D_MODULE_PATH: String = ":extensions:graphics:canvas2d"
    const val CANVAS2D_REMOTE_MODULE_PATH: String = ":extensions:graphics:canvas2d:remote"
    const val CANVAS3D_MODULE_PATH: String = ":extensions:graphics:canvas3d"
    const val CANVAS3D_REMOTE_MODULE_PATH: String = ":extensions:graphics:canvas3d:remote"
    const val SVG_MODULE_PATH: String = ":extensions:graphics:svg"
    const val SVG_REMOTE_MODULE_PATH: String = ":extensions:graphics:svg:remote"
    const val MEDIA_MODULE_PATH: String = ":extensions:media:media"
    const val MEDIA_REMOTE_MODULE_PATH: String = ":extensions:media:media:remote"
    const val TEXT2SPEECH_MODULE_PATH: String = ":extensions:media:text2speech"
    const val TEXT2SPEECH_REMOTE_MODULE_PATH: String = ":extensions:media:text2speech:remote"

    override val extensionModulePath: String = REMOTE_MODULE_PATH

    override val dslModulePath: String? = null

    override fun requiredBuiltinModules(context: KNodeExtensionBuildContext): List<String> =
        if (isEnabled(context)) {
            listOf("net", "tls", "crypto", "http", "https")
        } else {
            emptyList()
        }

    fun companionModulePathsFor(enabledModulePaths: Set<String>): List<String> {
        if (REMOTE_MODULE_PATH !in enabledModulePaths) return emptyList()
        val companions = mutableListOf<String>()
        if (CANVAS2D_MODULE_PATH in enabledModulePaths || CANVAS2D_REMOTE_MODULE_PATH in enabledModulePaths) {
            companions.add(CANVAS2D_REMOTE_MODULE_PATH)
        }
        if (CANVAS3D_MODULE_PATH in enabledModulePaths || CANVAS3D_REMOTE_MODULE_PATH in enabledModulePaths) {
            companions.add(CANVAS3D_REMOTE_MODULE_PATH)
        }
        if (SVG_MODULE_PATH in enabledModulePaths || SVG_REMOTE_MODULE_PATH in enabledModulePaths) {
            companions.add(SVG_REMOTE_MODULE_PATH)
        }
        if (MEDIA_MODULE_PATH in enabledModulePaths || MEDIA_REMOTE_MODULE_PATH in enabledModulePaths) {
            companions.add(MEDIA_REMOTE_MODULE_PATH)
        }
        if (TEXT2SPEECH_MODULE_PATH in enabledModulePaths || TEXT2SPEECH_REMOTE_MODULE_PATH in enabledModulePaths) {
            companions.add(TEXT2SPEECH_REMOTE_MODULE_PATH)
        }
        return companions
    }

    override fun providerInstallerCalls(
        backendScope: GenericUiVariantScope,
        context: ExtensionBuildContext
    ): List<String> {
        val active = context.enabledExtensionModulePaths + context.customExtensionModulePaths
        if (REMOTE_MODULE_PATH !in active) return emptyList()

        val calls = mutableListOf("com.nexustools.genericui.ext.remote.RemoteExtension.install()")
        if (CANVAS2D_MODULE_PATH in active || CANVAS2D_REMOTE_MODULE_PATH in active) {
            calls.add("com.nexustools.genericui.ext.canvas2d.remote.Canvas2DRemoteExtension.install()")
        }
        if (CANVAS3D_MODULE_PATH in active || CANVAS3D_REMOTE_MODULE_PATH in active) {
            calls.add("com.nexustools.genericui.ext.canvas3d.remote.Canvas3DRemoteExtension.install()")
        }
        if (SVG_MODULE_PATH in active || SVG_REMOTE_MODULE_PATH in active) {
            calls.add("com.nexustools.genericui.ext.svg.remote.SvgRemoteExtension.install()")
        }
        if (MEDIA_MODULE_PATH in active || MEDIA_REMOTE_MODULE_PATH in active) {
            calls.add("com.nexustools.genericui.ext.media.remote.MediaRemoteExtension.install()")
        }
        if (TEXT2SPEECH_MODULE_PATH in active || TEXT2SPEECH_REMOTE_MODULE_PATH in active) {
            calls.add("com.nexustools.genericui.ext.text2speech.remote.Text2SpeechRemoteExtension.install()")
        }
        return calls
    }

    override fun contributeAndroid(
        context: ExtensionBuildContext,
        fragment: GenericUiDiscoveredFragment?
    ): AndroidExtensionContribution? {
        val active = context.enabledExtensionModulePaths + context.customExtensionModulePaths
        if (REMOTE_MODULE_PATH !in active) return null
        return AndroidExtensionContribution(
            manifestContribution = AndroidManifestContribution(
                permissions = listOf("android.permission.INTERNET")
            )
        )
    }
}
