package com.nexustools.genericui.plugin

import com.nexustools.genericui.plugin.spi.DaemonGuiExtensionContributor
import com.nexustools.genericui.plugin.spi.ServiceWorkerExtensionContributor

/**
 * Configuration block (`genericUi { extensions { daemonGui { ... } } }`) for the cross-platform
 * GenericUI local daemon supervision, tray integration, and management UI extension
 * (`:extensions:system:daemongui`).
 *
 * Local communication uses `knode:extensions:ipc` (named pipe on Windows / Unix domain socket on
 * POSIX), with optional `:extensions:ui:remote` projection (`enableRemoteBridge`) and direct
 * headless `:curses` attach (`enableCursesAttach`).
 */
open class GenericUiDaemonGuiExtensionSpec {

    /**
     * Enables the `:extensions:system:daemongui` extension when configured via closure.
     */
    var enabled: Boolean = false

    /**
     * Optional Gradle project path (for example `":daemon"`) producing the pure-`knode` daemon
     * binary to co-bundle alongside the desktop GUI application.
     */
    var daemonBinaryProject: String? = null

    /**
     * Base executable file name (without platform extension such as `.exe` / `.kexe`) for the
     * managed local daemon process.
     */
    var daemonExecutableName: String = "daemon"

    /**
     * Logical daemon identifier used as the default IPC channel prefix and service key.
     */
    var daemonId: String = "daemon"

    /**
     * Human-readable daemon name displayed in the tray tooltip, dashboard header, and autostart entry.
     */
    var daemonDisplayName: String = "Daemon"

    /**
     * When `true` (default), stages/co-bundles the external daemon binary into the GUI app's
     * desktop distribution directory alongside tray and autostart metadata.
     */
    var coBundleDaemon: Boolean = true

    /**
     * When `true`, delegates desktop OS autostart and Android boot receiver registration through
     * [ServiceWorkerExtensionContributor] for the daemon GUI host.
     */
    var autoStartOnLogin: Boolean = false

    /**
     * Optional explicit local IPC endpoint name (`knode:extensions:ipc`). When blank, defaults to
     * [daemonId] at runtime.
     */
    var ipcEndpointName: String = ""

    /**
     * When `true`, exposes `:extensions:ui:remote` (`RemoteUiServer` / `RemoteTransportConnector` over
     * TCP/TLS/IPC/WebSocket/InMemory) support for projecting daemon management fragments.
     */
    var enableRemoteBridge: Boolean = false

    /**
     * When `true` (default), enables direct headless terminal TUI attachment via
     * `DaemonCursesSession`.
     */
    var enableCursesAttach: Boolean = true

    /**
     * Optional custom tray / status bar icon path or resource URI delegated to `ServiceWorker`.
     */
    var trayIcon: String? = null

    /**
     * Optional explicit macOS menu bar icon path or resource URI delegated to `ServiceWorker`.
     */
    var macosTrayIcon: String? = null

    /**
     * Whether launching the desktop app opens the main management window immediately (`false` by
     * default for tray-first daemon companions, or `true` when window-first UX is preferred).
     */
    var openWindowOnLaunch: Boolean = false

    /**
     * Android `<service android:foregroundServiceType="...">` delegated to `ServiceWorker`.
     */
    var androidForegroundServiceType: String = "specialUse"

    /**
     * Value for `android.app.PROPERTY_SPECIAL_USE_FGS_SUBTYPE` delegated to `ServiceWorker`.
     */
    var androidSpecialUseFgsSubtype: String = "GenericUI DaemonGui background supervision"

    /**
     * Sets [macosTrayIcon] normalizing `String`, `File`, or URI-like values.
     */
    fun macosTrayIcon(path: Any?) {
        macosTrayIcon = GenericUiAppleIconConfig.normalizeIconValue(path)
    }

    /**
     * Exports normalized contributor option key/value pairs consumed by [DaemonGuiExtensionContributor].
     */
    fun toOptionsMap(): Map<String, String> = linkedMapOf<String, String>().apply {
        put(DaemonGuiExtensionContributor.OPTION_ENABLED, enabled.toString())
        daemonBinaryProject?.trim()?.takeIf { it.isNotEmpty() }?.let {
            put(DaemonGuiExtensionContributor.OPTION_DAEMON_BINARY_PROJECT, it)
        }
        put(DaemonGuiExtensionContributor.OPTION_DAEMON_EXECUTABLE_NAME, daemonExecutableName.trim())
        put(DaemonGuiExtensionContributor.OPTION_DAEMON_ID, daemonId.trim())
        put(DaemonGuiExtensionContributor.OPTION_DAEMON_DISPLAY_NAME, daemonDisplayName.trim())
        put(DaemonGuiExtensionContributor.OPTION_CO_BUNDLE_DAEMON, coBundleDaemon.toString())
        put(DaemonGuiExtensionContributor.OPTION_AUTO_START_ON_LOGIN, autoStartOnLogin.toString())
        ipcEndpointName.trim().takeIf { it.isNotEmpty() }?.let {
            put(DaemonGuiExtensionContributor.OPTION_IPC_ENDPOINT_NAME, it)
        }
        put(DaemonGuiExtensionContributor.OPTION_ENABLE_REMOTE_BRIDGE, enableRemoteBridge.toString())
        put(DaemonGuiExtensionContributor.OPTION_ENABLE_CURSES_ATTACH, enableCursesAttach.toString())
        trayIcon?.trim()?.takeIf { it.isNotEmpty() }?.let {
            put(DaemonGuiExtensionContributor.OPTION_TRAY_ICON, it)
            put(ServiceWorkerExtensionContributor.OPTION_TRAY_ICON, it)
        }
        macosTrayIcon?.trim()?.takeIf { it.isNotEmpty() }?.let {
            put(DaemonGuiExtensionContributor.OPTION_MACOS_TRAY_ICON, it)
            put(ServiceWorkerExtensionContributor.OPTION_MACOS_TRAY_ICON, it)
        }
        put(DaemonGuiExtensionContributor.OPTION_OPEN_WINDOW_ON_LAUNCH, openWindowOnLaunch.toString())
        put(ServiceWorkerExtensionContributor.OPTION_AUTOSTART, autoStartOnLogin.toString())
        put(ServiceWorkerExtensionContributor.OPTION_OPEN_WINDOW_ON_LAUNCH, openWindowOnLaunch.toString())
        put(ServiceWorkerExtensionContributor.OPTION_ANDROID_FGS_TYPE, androidForegroundServiceType.trim())
        put(ServiceWorkerExtensionContributor.OPTION_ANDROID_SPECIAL_USE_SUBTYPE, androidSpecialUseFgsSubtype.trim())
    }
}
