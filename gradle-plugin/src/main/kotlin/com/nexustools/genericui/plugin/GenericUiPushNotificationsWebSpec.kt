package com.nexustools.genericui.plugin

/**
 * Web Push configuration block (`genericui { extensions { pushNotifications { web { ... } } } }`)
 * for `:extensions:system:pushnotifications`.
 */
open class GenericUiPushNotificationsWebSpec {
    var vapidPublicKey: String? = null
}
