package com.nexustools.genericui.plugin

/**
 * Configuration block (`genericUi { extensions { serviceWorker { ... } } }`) for the
 * cross-platform GenericUI background Service Worker extension (`:extensions:system:serviceworker`).
 */
open class GenericUiServiceWorkerExtensionSpec {

    /**
     * When `true`, requests OS autostart / boot registration for the desktop background
     * `serviceworker` binary and emits Android `RECEIVE_BOOT_COMPLETED` permission + boot receiver.
     */
    var autostart: Boolean = false

    /**
     * Optional custom tray / status bar / foreground notification icon path or resource URI.
     * On macOS, setting [trayIcon] overrides the tray icon (`tray_icon.png` / `tray_icon.svg`)
     * rendered unwrapped (`wrapInAppleTile = false`) while keeping the main app's Dock icon intact.
     */
    var trayIcon: String? = null

    /**
     * Optional explicit macOS-only system tray / menu bar icon path or resource URI.
     * When unset (`null`), macOS renders [trayIcon] automatically as a monochrome menu bar
     * silhouette (`NSImage.isTemplate = true`).
     */
    var macosTrayIcon: String? = null

    /**
     * Optional `NSLocalNetworkUsageDescription` string emitted into both the main macOS `.app`
     * `Info.plist` and the nested `Service Worker.app` helper bundle `Info.plist`.
     */
    var macLocalNetworkUsageDescription: String? = null

    /**
     * Optional Bonjour service type strings emitted into `NSBonjourServices` on macOS
     * (for example `"_googlecast._tcp"` or `"_googlecast._tcp."`).
     */
    val macBonjourServices: MutableList<String> = mutableListOf()

    /**
     * Sets an explicit macOS-only system tray / menu bar icon path (`String`, `File`, etc.).
     */
    fun macosTrayIcon(path: Any?) {
        macosTrayIcon = GenericUiAppleIconConfig.normalizeIconValue(path)
    }

    /**
     * Registers one or more macOS `NSBonjourServices` service type identifiers.
     */
    fun bonjourServices(vararg types: String) {
        for (raw in types) {
            val cleaned = raw.trim()
            if (cleaned.isNotEmpty() && cleaned !in macBonjourServices) {
                macBonjourServices.add(cleaned)
            }
        }
    }

    /**
     * When `true` (default), launching the desktop main executable opens the main window and ensures
     * the background `serviceworker` process is active. When `false`, launching the main executable
     * without `--open-window` or `--settings-only` ensures the singleton `serviceworker` process is
     * started and immediately exits `0` without opening a window.
     */
    var openWindowOnLaunch: Boolean = true

    /**
     * Android `<service android:foregroundServiceType="...">` value emitted when a `@MainServiceWorker`
     * applies to Android (e.g. `"specialUse"`, `"mediaPlayback"`, `"dataSync"`, `"microphone"`).
     */
    var androidForegroundServiceType: String = "specialUse"

    /**
     * Value for `<property android:name="android.app.PROPERTY_SPECIAL_USE_FGS_SUBTYPE" .../>`
     * emitted on the generated Android service when [androidForegroundServiceType] includes `"specialUse"`.
     */
    var androidSpecialUseFgsSubtype: String = "GenericUI background ServiceWorker execution"

    /**
     * Exports normalized option key/value pairs for `:extensions:system:serviceworker`.
     */
    fun toOptionsMap(): Map<String, String> = linkedMapOf<String, String>().apply {
        put(OPTION_AUTOSTART, autostart.toString())
        put(OPTION_OPEN_WINDOW_ON_LAUNCH, openWindowOnLaunch.toString())
        put(
            OPTION_ANDROID_FGS_TYPE,
            androidForegroundServiceType.trim().ifEmpty { "specialUse" }
        )
        put(
            OPTION_ANDROID_SPECIAL_USE_SUBTYPE,
            androidSpecialUseFgsSubtype.trim()
        )
        trayIcon?.trim()?.takeIf { it.isNotEmpty() }?.let {
            put(OPTION_TRAY_ICON, it)
        }
        macosTrayIcon?.trim()?.takeIf { it.isNotEmpty() }?.let {
            put(OPTION_MACOS_TRAY_ICON, it)
        }
        macLocalNetworkUsageDescription?.trim()?.takeIf { it.isNotEmpty() }?.let {
            put(OPTION_MAC_LOCAL_NETWORK_DESC, it)
        }
        val cleanedBonjour = macBonjourServices
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .distinct()
        if (cleanedBonjour.isNotEmpty()) {
            put(OPTION_MAC_BONJOUR_SERVICES, cleanedBonjour.joinToString(","))
        }
    }

    companion object {
        internal const val OPTION_AUTOSTART = "serviceWorker.autostart"
        internal const val OPTION_OPEN_WINDOW_ON_LAUNCH = "serviceWorker.openWindowOnLaunch"
        internal const val OPTION_ANDROID_FGS_TYPE = "serviceWorker.androidForegroundServiceType"
        internal const val OPTION_ANDROID_SPECIAL_USE_SUBTYPE =
            "serviceWorker.androidSpecialUseFgsSubtype"
        internal const val OPTION_TRAY_ICON = "serviceWorker.trayIcon"
        internal const val OPTION_MACOS_TRAY_ICON = "serviceWorker.macosTrayIcon"
        internal const val OPTION_MAC_LOCAL_NETWORK_DESC =
            "serviceWorker.macLocalNetworkUsageDescription"
        internal const val OPTION_MAC_BONJOUR_SERVICES = "serviceWorker.macBonjourServices"

        internal val ALL_OPTION_KEYS: List<String> = listOf(
            OPTION_AUTOSTART,
            OPTION_OPEN_WINDOW_ON_LAUNCH,
            OPTION_ANDROID_FGS_TYPE,
            OPTION_ANDROID_SPECIAL_USE_SUBTYPE,
            OPTION_TRAY_ICON,
            OPTION_MACOS_TRAY_ICON,
            OPTION_MAC_LOCAL_NETWORK_DESC,
            OPTION_MAC_BONJOUR_SERVICES
        )
    }
}
