package com.nexustools.genericui.plugin

/**
 * Configuration block (`genericui { extensions { serviceNotifications { ... } } }`) for the
 * ServiceWorker-hosted polling notifications extension (`:extensions:system:servicenotifications`).
 */
open class GenericUiServiceNotificationsExtensionSpec {
    var enabled: Boolean = false
    var pollIntervalMs: Long = 300_000L
    var autoStart: Boolean = true
    var defaultChannelId: String = "genericui.notifications.default"
    var defaultChannelName: String = "Notifications"

    fun toOptionsMap(): Map<String, String> = linkedMapOf(
        OPTION_ENABLED to enabled.toString(),
        OPTION_POLL_INTERVAL_MS to pollIntervalMs.coerceAtLeast(1_000L).toString(),
        OPTION_AUTO_START to autoStart.toString(),
        OPTION_DEFAULT_CHANNEL_ID to defaultChannelId.trim().ifEmpty { "genericui.notifications.default" },
        OPTION_DEFAULT_CHANNEL_NAME to defaultChannelName.trim().ifEmpty { "Notifications" }
    )

    companion object {
        const val OPTION_ENABLED: String = "serviceNotifications.enabled"
        const val OPTION_POLL_INTERVAL_MS: String = "serviceNotifications.pollIntervalMs"
        const val OPTION_AUTO_START: String = "serviceNotifications.autoStart"
        const val OPTION_DEFAULT_CHANNEL_ID: String = "serviceNotifications.defaultChannelId"
        const val OPTION_DEFAULT_CHANNEL_NAME: String = "serviceNotifications.defaultChannelName"
    }
}
