package com.nexustools.genericui.plugin.spi

import com.nexustools.genericui.plugin.GenericUiAndroidIntentFilterSpec
import com.nexustools.genericui.plugin.GenericUiDiscoveredFragment
import com.nexustools.genericui.plugin.GenericUiNotificationsExtensionSpec
import com.nexustools.genericui.plugin.GenericUiVariantScope
import com.nexustools.knode.gradle.spi.KNodeExtensionBuildContext

/**
 * First-party SPI contributor for `:extensions:system:notifications` (lightweight cross-platform
 * OS local notifications: channels, actions, permissions, and click dispatch with zero
 * `serviceworker` or `ipc` dependency).
 */
object NotificationsExtensionContributor : GenericUiExtensionContributor {

    const val NOTIFICATIONS_MODULE_PATH: String = ":extensions:system:notifications"
    const val ANDROID_ACTION_RECEIVER_FQN: String =
        "com.nexustools.genericui.ext.notifications.AndroidNotificationActionReceiver"
    const val ACTION_CLICK: String = "com.nexustools.genericui.ext.notifications.ACTION_CLICK"
    const val ACTION_BUTTON: String = "com.nexustools.genericui.ext.notifications.ACTION_BUTTON"
    const val ACTION_DISMISS: String = "com.nexustools.genericui.ext.notifications.ACTION_DISMISS"

    override val extensionModulePath: String = NOTIFICATIONS_MODULE_PATH

    override val dslModulePath: String? = null

    override fun requiredBuiltinModules(context: KNodeExtensionBuildContext): List<String> = emptyList()

    override val annotationScanSpecs: List<ExtensionAnnotationScanSpec> = emptyList()

    override fun providerInstallerCalls(
        backendScope: GenericUiVariantScope,
        context: ExtensionBuildContext
    ): List<String> {
        if (!isExtensionActive(context)) return emptyList()
        return listOf(buildInstallStatement(context))
    }

    override fun contributeAndroid(
        context: ExtensionBuildContext,
        fragment: GenericUiDiscoveredFragment?
    ): AndroidExtensionContribution? {
        if (fragment != null || !isExtensionActive(context)) return null
        return AndroidExtensionContribution(
            manifestContribution = AndroidManifestContribution(
                permissions = listOf("android.permission.POST_NOTIFICATIONS"),
                receivers = listOf(
                    AndroidReceiverContribution(
                        className = ANDROID_ACTION_RECEIVER_FQN,
                        exported = false,
                        enabled = true,
                        intentFilters = listOf(
                            GenericUiAndroidIntentFilterSpec().apply {
                                action(ACTION_CLICK)
                                action(ACTION_BUTTON)
                                action(ACTION_DISMISS)
                            }
                        )
                    )
                )
            )
        )
    }

    internal fun buildInstallStatement(context: ExtensionBuildContext): String {
        val channelId = context.extensionOptions[GenericUiNotificationsExtensionSpec.OPTION_DEFAULT_CHANNEL_ID]
            ?.trim()
            ?.takeIf { it.isNotEmpty() }
            ?: "genericui.notifications.default"
        val channelName = context.extensionOptions[GenericUiNotificationsExtensionSpec.OPTION_DEFAULT_CHANNEL_NAME]
            ?.trim()
            ?.takeIf { it.isNotEmpty() }
            ?: "Notifications"
        val optionsExpr = "com.nexustools.genericui.ext.notifications.NotificationOptions(" +
            "defaultChannelId = ${quoteKotlin(channelId)}, " +
            "defaultChannelName = ${quoteKotlin(channelName)})"
        return "com.nexustools.genericui.ext.notifications.NotificationsExtension.install($optionsExpr)"
    }

    private fun isExtensionActive(context: ExtensionBuildContext): Boolean {
        val active = context.enabledExtensionModulePaths + context.customExtensionModulePaths
        return NOTIFICATIONS_MODULE_PATH in active
    }

    private fun quoteKotlin(value: String): String = buildString(value.length + 2) {
        append('"')
        for (ch in value) {
            when (ch) {
                '\\' -> append("\\\\")
                '"' -> append("\\\"")
                '\n' -> append("\\n")
                '\r' -> append("\\r")
                '\t' -> append("\\t")
                '$' -> append("\\$")
                else -> append(ch)
            }
        }
        append('"')
    }
}
