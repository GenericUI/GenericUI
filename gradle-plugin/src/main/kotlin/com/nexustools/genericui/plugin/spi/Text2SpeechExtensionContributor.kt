package com.nexustools.genericui.plugin.spi

import com.nexustools.genericui.plugin.GenericUiDiscoveredFragment
import com.nexustools.genericui.plugin.GenericUiVariantScope
import com.nexustools.knode.gradle.spi.KNodeExtensionBuildContext

/**
 * Built-in SPI contributor for `:extensions:media:text2speech` wiring KNode system builtins,
 * Android 11+ `android.intent.action.TTS_SERVICE` `<queries>` declaration, and per-backend
 * text-to-speech provider registrations.
 */
object Text2SpeechExtensionContributor : GenericUiExtensionContributor {

    const val TEXT2SPEECH_MODULE_PATH: String = ":extensions:media:text2speech"

    override val extensionModulePath: String = TEXT2SPEECH_MODULE_PATH

    override val dslModulePath: String? = null

    override fun requiredBuiltinModules(context: KNodeExtensionBuildContext): List<String> =
        if (isEnabled(context)) {
            listOf("child_process", "os", "path", "fs")
        } else {
            emptyList()
        }

    override fun contributeAndroid(
        context: ExtensionBuildContext,
        fragment: GenericUiDiscoveredFragment?
    ): AndroidExtensionContribution? {
        val active = context.enabledExtensionModulePaths + context.customExtensionModulePaths
        if (TEXT2SPEECH_MODULE_PATH !in active) return null
        return AndroidExtensionContribution(
            manifestContribution = AndroidManifestContribution(
                queryIntentActions = listOf("android.intent.action.TTS_SERVICE")
            )
        )
    }

    override fun providerInstallerCalls(
        backendScope: GenericUiVariantScope,
        context: ExtensionBuildContext
    ): List<String> {
        val active = context.enabledExtensionModulePaths + context.customExtensionModulePaths
        if (TEXT2SPEECH_MODULE_PATH !in active) return emptyList()
        val call = when (backendScope) {
            GenericUiVariantScope.WINDOWS ->
                "com.nexustools.genericui.ext.text2speech.windows.WindowsText2SpeechProvider.register()"
            GenericUiVariantScope.MACOS ->
                "com.nexustools.genericui.ext.text2speech.macos.MacosText2SpeechProvider.register()"
            GenericUiVariantScope.GTK,
            GenericUiVariantScope.KDE,
            GenericUiVariantScope.LINUX_COMMON ->
                "com.nexustools.genericui.ext.text2speech.linux.LinuxText2SpeechProvider.register()"
            GenericUiVariantScope.SWING ->
                "com.nexustools.genericui.ext.text2speech.swing.SwingText2SpeechProvider.register()"
            GenericUiVariantScope.CURSES ->
                """com.nexustools.genericui.ext.text2speech.UnsupportedText2SpeechProvider.register("curses", "Terminal Curses backend does not support audio text-to-speech.")"""
            GenericUiVariantScope.ANDROID ->
                "com.nexustools.genericui.ext.text2speech.android.AndroidText2SpeechProvider.register()"
            GenericUiVariantScope.IOS,
            GenericUiVariantScope.IPADOS,
            GenericUiVariantScope.IOS_COMMON ->
                "com.nexustools.genericui.ext.text2speech.ios.IosText2SpeechProvider.register()"
            GenericUiVariantScope.WEB ->
                "com.nexustools.genericui.ext.text2speech.web.WebText2SpeechProvider.register()"
            else -> return emptyList()
        }
        return listOf(call)
    }
}
