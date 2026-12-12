package com.nexustools.genericui.plugin

/**
 * Configuration block for `:extensions:ui:webview` (`genericui { extensions { webView { ... } } }`).
 *
 * Controls capability flags exposed to the desktop Alien/NJS out-of-process runtime
 * and determines which Alien + media/graphics companion modules are auto-wired on Desktop targets.
 */
class GenericUiWebViewExtensionSpec {
    var enableCanvas2D: Boolean = true

    internal var enableWebGLExplicit: Boolean? = null
    var enableWebGL: Boolean = false
        set(value) {
            field = value
            enableWebGLExplicit = value
        }

    internal var enableMediaExplicit: Boolean? = null
    var enableMedia: Boolean = false
        set(value) {
            field = value
            enableMediaExplicit = value
        }

    internal var enableSvgExplicit: Boolean? = null
    var enableSvg: Boolean = true
        set(value) {
            field = value
            enableSvgExplicit = value
        }

    internal var enableWebSocketsExplicit: Boolean? = null
    var enableWebSockets: Boolean = false
        set(value) {
            field = value
            enableWebSocketsExplicit = value
        }

    internal var enableNotificationsExplicit: Boolean? = null
    var enableNotifications: Boolean = false
        set(value) {
            field = value
            enableNotificationsExplicit = value
        }

    internal var enableGamepadExplicit: Boolean? = null
    var enableGamepad: Boolean = false
        set(value) {
            field = value
            enableGamepadExplicit = value
        }

    internal var enableText2SpeechExplicit: Boolean? = null
    var enableText2Speech: Boolean = false
        set(value) {
            field = value
            enableText2SpeechExplicit = value
        }

    internal var enableServiceWorkerExplicit: Boolean? = null
    var enableServiceWorker: Boolean = false
        set(value) {
            field = value
            enableServiceWorkerExplicit = value
        }

    internal var enablePushNotificationsExplicit: Boolean? = null
    var enablePushNotifications: Boolean = false
        set(value) {
            field = value
            enablePushNotificationsExplicit = value
        }

    internal var enableLocationExplicit: Boolean? = null
    var enableLocation: Boolean = false
        set(value) {
            field = value
            enableLocationExplicit = value
        }

    internal var enableBluetoothExplicit: Boolean? = null
    var enableBluetooth: Boolean = false
        set(value) {
            field = value
            enableBluetoothExplicit = value
        }

    internal var enableUsbExplicit: Boolean? = null
    var enableUsb: Boolean = false
        set(value) {
            field = value
            enableUsbExplicit = value
        }

    internal var enableMediaCaptureExplicit: Boolean? = null
    var enableMediaCapture: Boolean = false
        set(value) {
            field = value
            enableMediaCaptureExplicit = value
        }

    internal var enableSpeech2TextExplicit: Boolean? = null
    var enableSpeech2Text: Boolean = false
        set(value) {
            field = value
            enableSpeech2TextExplicit = value
        }

    internal var enableWebRtcExplicit: Boolean? = null
    var enableWebRtc: Boolean = false
        set(value) {
            field = value
            enableWebRtcExplicit = value
        }

    internal var enableXrExplicit: Boolean? = null
    var enableXr: Boolean = false
        set(value) {
            field = value
            enableXrExplicit = value
        }

    internal var enableWebAuthnExplicit: Boolean? = null
    var enableWebAuthn: Boolean = false
        set(value) {
            field = value
            enableWebAuthnExplicit = value
        }

    internal var enablePaymentsExplicit: Boolean? = null
    var enablePayments: Boolean = false
        set(value) {
            field = value
            enablePaymentsExplicit = value
        }

    internal var enableGpuProcessExplicit: Boolean? = null
    var enableGpuProcess: Boolean = true
        set(value) {
            field = value
            enableGpuProcessExplicit = value
        }

    var enableStorage: Boolean = true
    var enableShadowDom: Boolean = true
    var enableIframes: Boolean = true
    var enableWorkers: Boolean = true

    internal var enableDevToolsExplicit: Boolean? = null
    var enableDevTools: Boolean = false
        set(value) {
            field = value
            enableDevToolsExplicit = value
        }

    var httpCacheEnabled: Boolean = true
    var httpCacheSubdirectory: String = "webview-http"
    var httpCacheMaxTotalBytes: Long = 512L * 1024L * 1024L
    var httpCacheMaxEntryBytes: Long = 64L * 1024L * 1024L
    var httpCacheMaxEntries: Int = 4096
    var httpCacheHeuristicFreshnessPercent: Int = 10
    var httpCacheMaxHeuristicFreshnessSeconds: Long = 604_800L
    var httpCacheStaleWhileRevalidate: Boolean = true
    var httpCacheStaleIfError: Boolean = true

    fun toOptionsMap(): Map<String, String> = linkedMapOf(
        OPTION_ENABLE_CANVAS2D to enableCanvas2D.toString(),
        OPTION_ENABLE_WEBGL to enableWebGL.toString(),
        OPTION_ENABLE_MEDIA to enableMedia.toString(),
        OPTION_ENABLE_SVG to enableSvg.toString(),
        OPTION_ENABLE_WEBSOCKETS to enableWebSockets.toString(),
        OPTION_ENABLE_NOTIFICATIONS to enableNotifications.toString(),
        OPTION_ENABLE_GAMEPAD to enableGamepad.toString(),
        OPTION_ENABLE_TEXT_TO_SPEECH to enableText2Speech.toString(),
        OPTION_ENABLE_SERVICE_WORKER to enableServiceWorker.toString(),
        OPTION_ENABLE_PUSH_NOTIFICATIONS to enablePushNotifications.toString(),
        OPTION_ENABLE_LOCATION to enableLocation.toString(),
        OPTION_ENABLE_BLUETOOTH to enableBluetooth.toString(),
        OPTION_ENABLE_USB to enableUsb.toString(),
        OPTION_ENABLE_MEDIA_CAPTURE to enableMediaCapture.toString(),
        OPTION_ENABLE_SPEECH2TEXT to enableSpeech2Text.toString(),
        OPTION_ENABLE_WEBRTC to enableWebRtc.toString(),
        OPTION_ENABLE_XR to enableXr.toString(),
        OPTION_ENABLE_WEBAUTHN to enableWebAuthn.toString(),
        OPTION_ENABLE_PAYMENTS to enablePayments.toString(),
        OPTION_ENABLE_GPUPROCESS to enableGpuProcess.toString(),
        OPTION_ENABLE_STORAGE to enableStorage.toString(),
        OPTION_ENABLE_SHADOW_DOM to enableShadowDom.toString(),
        OPTION_ENABLE_IFRAMES to enableIframes.toString(),
        OPTION_ENABLE_WORKERS to enableWorkers.toString(),
        OPTION_ENABLE_DEVTOOLS to enableDevTools.toString(),
        OPTION_HTTP_CACHE_ENABLED to httpCacheEnabled.toString(),
        OPTION_HTTP_CACHE_SUBDIRECTORY to httpCacheSubdirectory,
        OPTION_HTTP_CACHE_MAX_TOTAL_BYTES to httpCacheMaxTotalBytes.toString(),
        OPTION_HTTP_CACHE_MAX_ENTRY_BYTES to httpCacheMaxEntryBytes.toString(),
        OPTION_HTTP_CACHE_MAX_ENTRIES to httpCacheMaxEntries.toString(),
        OPTION_HTTP_CACHE_HEURISTIC_FRESHNESS_PERCENT to httpCacheHeuristicFreshnessPercent.toString(),
        OPTION_HTTP_CACHE_MAX_HEURISTIC_FRESHNESS_SECONDS to httpCacheMaxHeuristicFreshnessSeconds.toString(),
        OPTION_HTTP_CACHE_STALE_WHILE_REVALIDATE to httpCacheStaleWhileRevalidate.toString(),
        OPTION_HTTP_CACHE_STALE_IF_ERROR to httpCacheStaleIfError.toString()
    )

    internal fun capabilityState(specProperty: String): Pair<Boolean, Boolean?>? = when (specProperty) {
        "enableCanvas2D" -> enableCanvas2D to enableCanvas2D.takeIf { false }
        "enableWebGL" -> enableWebGL to enableWebGLExplicit
        "enableMedia" -> enableMedia to enableMediaExplicit
        "enableSvg" -> enableSvg to enableSvgExplicit
        "enableWebSockets" -> enableWebSockets to enableWebSocketsExplicit
        "enableNotifications" -> enableNotifications to enableNotificationsExplicit
        "enableGamepad" -> enableGamepad to enableGamepadExplicit
        "enableText2Speech" -> enableText2Speech to enableText2SpeechExplicit
        "enableServiceWorker" -> enableServiceWorker to enableServiceWorkerExplicit
        "enablePushNotifications" -> enablePushNotifications to enablePushNotificationsExplicit
        "enableLocation" -> enableLocation to enableLocationExplicit
        "enableBluetooth" -> enableBluetooth to enableBluetoothExplicit
        "enableUsb" -> enableUsb to enableUsbExplicit
        "enableMediaCapture" -> enableMediaCapture to enableMediaCaptureExplicit
        "enableSpeech2Text" -> enableSpeech2Text to enableSpeech2TextExplicit
        "enableWebRtc" -> enableWebRtc to enableWebRtcExplicit
        "enableXr" -> enableXr to enableXrExplicit
        "enableWebAuthn" -> enableWebAuthn to enableWebAuthnExplicit
        "enablePayments" -> enablePayments to enablePaymentsExplicit
        "enableGpuProcess" -> enableGpuProcess to enableGpuProcessExplicit
        "enableDevTools" -> enableDevTools to enableDevToolsExplicit
        else -> null
    }

    companion object {
        const val OPTION_ENABLE_CANVAS2D: String = "webView.enableCanvas2D"
        const val OPTION_ENABLE_WEBGL: String = "webView.enableWebGL"
        const val OPTION_ENABLE_MEDIA: String = "webView.enableMedia"
        const val OPTION_ENABLE_SVG: String = "webView.enableSvg"
        const val OPTION_ENABLE_WEBSOCKETS: String = "webView.enableWebSockets"
        const val OPTION_ENABLE_NOTIFICATIONS: String = "webView.enableNotifications"
        const val OPTION_ENABLE_GAMEPAD: String = "webView.enableGamepad"
        const val OPTION_ENABLE_TEXT_TO_SPEECH: String = "webView.enableText2Speech"
        const val OPTION_ENABLE_SERVICE_WORKER: String = "webView.enableServiceWorker"
        const val OPTION_ENABLE_PUSH_NOTIFICATIONS: String = "webView.enablePushNotifications"
        const val OPTION_ENABLE_LOCATION: String = "webView.enableLocation"
        const val OPTION_ENABLE_BLUETOOTH: String = "webView.enableBluetooth"
        const val OPTION_ENABLE_USB: String = "webView.enableUsb"
        const val OPTION_ENABLE_MEDIA_CAPTURE: String = "webView.enableMediaCapture"
        const val OPTION_ENABLE_SPEECH2TEXT: String = "webView.enableSpeech2Text"
        const val OPTION_ENABLE_WEBRTC: String = "webView.enableWebRtc"
        const val OPTION_ENABLE_XR: String = "webView.enableXr"
        const val OPTION_ENABLE_WEBAUTHN: String = "webView.enableWebAuthn"
        const val OPTION_ENABLE_PAYMENTS: String = "webView.enablePayments"
        const val OPTION_ENABLE_GPUPROCESS: String = "webView.enableGpuProcess"
        const val OPTION_ENABLE_STORAGE: String = "webView.enableStorage"
        const val OPTION_ENABLE_SHADOW_DOM: String = "webView.enableShadowDom"
        const val OPTION_ENABLE_IFRAMES: String = "webView.enableIframes"
        const val OPTION_ENABLE_WORKERS: String = "webView.enableWorkers"
        const val OPTION_ENABLE_DEVTOOLS: String = "webView.enableDevTools"
        const val OPTION_HTTP_CACHE_ENABLED: String = "webView.httpCacheEnabled"
        const val OPTION_HTTP_CACHE_SUBDIRECTORY: String = "webView.httpCacheSubdirectory"
        const val OPTION_HTTP_CACHE_MAX_TOTAL_BYTES: String = "webView.httpCacheMaxTotalBytes"
        const val OPTION_HTTP_CACHE_MAX_ENTRY_BYTES: String = "webView.httpCacheMaxEntryBytes"
        const val OPTION_HTTP_CACHE_MAX_ENTRIES: String = "webView.httpCacheMaxEntries"
        const val OPTION_HTTP_CACHE_HEURISTIC_FRESHNESS_PERCENT: String = "webView.httpCacheHeuristicFreshnessPercent"
        const val OPTION_HTTP_CACHE_MAX_HEURISTIC_FRESHNESS_SECONDS: String = "webView.httpCacheMaxHeuristicFreshnessSeconds"
        const val OPTION_HTTP_CACHE_STALE_WHILE_REVALIDATE: String = "webView.httpCacheStaleWhileRevalidate"
        const val OPTION_HTTP_CACHE_STALE_IF_ERROR: String = "webView.httpCacheStaleIfError"
    }
}
