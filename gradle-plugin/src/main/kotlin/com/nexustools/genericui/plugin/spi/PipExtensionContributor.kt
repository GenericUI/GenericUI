package com.nexustools.genericui.plugin.spi

import com.nexustools.genericui.plugin.GenericUiDiscoveredFragment
import com.nexustools.genericui.plugin.GenericUiVariantScope

/**
 * Built-in SPI contributor for `:extensions:ui:pip` bridging Activity PiP lifecycle hooks,
 * manifest attributes/configChanges, Apple UIBackgroundModes, and per-backend providers
 * without introducing any direct core-to-extension code dependency.
 */
object PipExtensionContributor : GenericUiExtensionContributor {

    const val PIP_MODULE_PATH: String = ":extensions:ui:pip"

    override val extensionModulePath: String = PIP_MODULE_PATH

    override val dslAlias: String = "pip"

    override val dslModulePath: String? = null

    override val requiredExtensionModulePaths: List<String> = emptyList()

    override fun providerInstallerCalls(
        backendScope: GenericUiVariantScope,
        context: ExtensionBuildContext
    ): List<String> {
        val descriptor = GenericUiExtensionContributorRegistry.descriptorFor(PIP_MODULE_PATH, context.projectRootDir)
        if (descriptor != null && descriptor.providerInstallersByScope.isNotEmpty()) {
            return GenericUiExtensionContributor.resolveMostSpecificList(descriptor.providerInstallersByScope, backendScope)
        }
        val active = context.enabledExtensionModulePaths + context.customExtensionModulePaths
        if (PIP_MODULE_PATH !in active) return emptyList()
        val call = when (backendScope) {
            GenericUiVariantScope.WINDOWS -> "com.nexustools.genericui.ext.pip.windows.WindowsPipProvider.register()"
            GenericUiVariantScope.MACOS -> "com.nexustools.genericui.ext.pip.macos.MacosPipProvider.register()"
            GenericUiVariantScope.GTK -> "com.nexustools.genericui.ext.pip.gtk.GtkPipProvider.register()"
            GenericUiVariantScope.KDE -> "com.nexustools.genericui.ext.pip.kde.KdePipProvider.register()"
            GenericUiVariantScope.LINUX_COMMON,
            GenericUiVariantScope.NATIVE_DESKTOP_COMMON,
            GenericUiVariantScope.DESKTOP_COMMON -> "com.nexustools.genericui.ext.pip.desktop.DesktopPipProvider.register()"
            GenericUiVariantScope.SWING -> "com.nexustools.genericui.ext.pip.swing.SwingPipProvider.register()"
            GenericUiVariantScope.ANDROID -> "com.nexustools.genericui.ext.pip.android.AndroidPipProvider.register()"
            GenericUiVariantScope.IOS,
            GenericUiVariantScope.IPADOS,
            GenericUiVariantScope.IOS_COMMON -> "com.nexustools.genericui.ext.pip.ios.IosPipProvider.register()"
            GenericUiVariantScope.WEB -> "com.nexustools.genericui.ext.pip.web.WebPipProvider.register()"
            else -> return emptyList()
        }
        return listOf(call)
    }

    override fun contributeAndroid(
        context: ExtensionBuildContext,
        fragment: GenericUiDiscoveredFragment?
    ): AndroidExtensionContribution? {
        if (fragment == null || fragment.isApplicationClass) return null
        val active = context.enabledExtensionModulePaths + context.customExtensionModulePaths
        if (PIP_MODULE_PATH !in active || !fragment.hasAnnotation("PiPCompatible")) {
            return null
        }
        return AndroidExtensionContribution(
            manifestContribution = AndroidManifestContribution(
                activityConfigChanges = listOf("orientation", "screenSize", "smallestScreenSize", "screenLayout"),
                activityAttributes = mapOf("android:supportsPictureInPicture" to "true")
            ),
            activityProperties = listOf(
                "val pipActivityDelegate: AndroidPipActivityDelegate = AndroidPipActivityDelegate(this)",
                "val isPipSupportedOnDevice: Boolean get() = pipActivityDelegate.isPipSupportedOnDevice",
                "val isCurrentlyInPipMode: Boolean get() = pipActivityDelegate.isCurrentlyInPipMode"
            ),
            activityOnCreateAfterSuperStatements = listOf(
                "pipActivityDelegate.onActivityCreated(savedInstanceState)"
            ),
            activityOnDestroyBeforeSuperStatements = listOf(
                "pipActivityDelegate.onActivityDestroyed()"
            ),
            activityMethods = listOf(
                "open fun enterFragmentPictureInPicture(): Boolean = pipActivityDelegate.enterFragmentPictureInPicture()",
                """
                open fun updatePictureInPictureParams(autoEnterEligible: Boolean = false, width: Int = 16, height: Int = 9) {
                    pipActivityDelegate.updatePictureInPictureParams(autoEnterEligible = autoEnterEligible, aspectWidth = width, aspectHeight = height)
                }
                """.trimIndent(),
                """
                override fun onPause() {
                    pipActivityDelegate.onActivityPaused()
                    super.onPause()
                }
                """.trimIndent(),
                """
                override fun onStop() {
                    pipActivityDelegate.onActivityStopped()
                    super.onStop()
                }
                """.trimIndent(),
                """
                override fun onUserLeaveHint() {
                    super.onUserLeaveHint()
                    pipActivityDelegate.onUserLeaveHint()
                }
                """.trimIndent(),
                """
                override fun onPictureInPictureModeChanged(isInPictureInPictureMode: Boolean, newConfig: Configuration) {
                    super.onPictureInPictureModeChanged(isInPictureInPictureMode, newConfig)
                    pipActivityDelegate.onPictureInPictureModeChanged(isInPictureInPictureMode, newConfig)
                }
                """.trimIndent()
            ),
            activityImports = listOf(
                "android.content.res.Configuration",
                "android.os.Bundle",
                "com.nexustools.genericui.ext.pip.android.AndroidPipActivityDelegate"
            )
        )
    }

    override fun contributeAppleMobile(context: ExtensionBuildContext): AppleMobileExtensionContribution? {
        val active = context.enabledExtensionModulePaths + context.customExtensionModulePaths
        if (PIP_MODULE_PATH !in active) return null
        return AppleMobileExtensionContribution(
            backgroundModes = listOf("audio")
        )
    }
}
