package com.nexustools.genericui.plugin

/**
 * Configuration block (`genericui { extensions { notifications { ... } } }`) for the
 * lightweight cross-platform OS Notifications extension (`:extensions:system:notifications`).
 */
open class GenericUiNotificationsExtensionSpec {
    var enabled: Boolean = false
    var defaultChannelId: String = "genericui.notifications.default"
    var defaultChannelName: String = "Notifications"

    fun toOptionsMap(): Map<String, String> = linkedMapOf(
        OPTION_ENABLED to enabled.toString(),
        OPTION_DEFAULT_CHANNEL_ID to defaultChannelId.trim().ifEmpty { "genericui.notifications.default" },
        OPTION_DEFAULT_CHANNEL_NAME to defaultChannelName.trim().ifEmpty { "Notifications" }
    )

    companion object {
        const val OPTION_ENABLED: String = "notifications.enabled"
        const val OPTION_DEFAULT_CHANNEL_ID: String = "notifications.defaultChannelId"
        const val OPTION_DEFAULT_CHANNEL_NAME: String = "notifications.defaultChannelName"
    }
}
