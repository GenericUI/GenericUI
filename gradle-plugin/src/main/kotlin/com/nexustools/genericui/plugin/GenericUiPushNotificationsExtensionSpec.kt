package com.nexustools.genericui.plugin

import org.gradle.api.Action

/**
 * Configuration block (`genericui { extensions { pushNotifications { ... } } }`) for the
 * cross-platform GenericUI Push Notifications extension (`:extensions:system:pushnotifications`).
 */
open class GenericUiPushNotificationsExtensionSpec {
    var enabled: Boolean = false
    val androidConfig: GenericUiPushNotificationsAndroidSpec = GenericUiPushNotificationsAndroidSpec()
    val iosConfig: GenericUiPushNotificationsIosSpec = GenericUiPushNotificationsIosSpec()
    val webConfig: GenericUiPushNotificationsWebSpec = GenericUiPushNotificationsWebSpec()

    fun android(configure: Action<GenericUiPushNotificationsAndroidSpec>) {
        configure.execute(androidConfig)
    }

    fun android(configure: GenericUiPushNotificationsAndroidSpec.() -> Unit) {
        androidConfig.configure()
    }

    fun ios(configure: Action<GenericUiPushNotificationsIosSpec>) {
        configure.execute(iosConfig)
    }

    fun ios(configure: GenericUiPushNotificationsIosSpec.() -> Unit) {
        iosConfig.configure()
    }

    fun web(configure: Action<GenericUiPushNotificationsWebSpec>) {
        configure.execute(webConfig)
    }

    fun web(configure: GenericUiPushNotificationsWebSpec.() -> Unit) {
        webConfig.configure()
    }

    fun toOptionsMap(): Map<String, String> = linkedMapOf<String, String>().apply {
        put(OPTION_ENABLED, enabled.toString())
        androidConfig.googleServicesFile?.trim()?.takeIf { it.isNotEmpty() }?.let {
            put(OPTION_ANDROID_GOOGLE_SERVICES_FILE, it)
        }
        val apsEnv = iosConfig.apsEnvironment.trim().ifEmpty { "development" }
        put(OPTION_IOS_APS_ENVIRONMENT, apsEnv)
        webConfig.vapidPublicKey?.trim()?.takeIf { it.isNotEmpty() }?.let {
            put(OPTION_WEB_VAPID_PUBLIC_KEY, it)
        }
    }

    companion object {
        const val OPTION_ENABLED: String = "pushNotifications.enabled"
        const val OPTION_ANDROID_GOOGLE_SERVICES_FILE: String = "pushNotifications.android.googleServicesFile"
        const val OPTION_IOS_APS_ENVIRONMENT: String = "pushNotifications.ios.apsEnvironment"
        const val OPTION_WEB_VAPID_PUBLIC_KEY: String = "pushNotifications.web.vapidPublicKey"
    }
}
