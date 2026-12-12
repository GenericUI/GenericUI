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
     * Asset directory mapping relative to the daemon project and target desktop distribution.
     */
    data class DaemonAssetSpec(
        val sourceRelativePath: String,
        val distRelativePath: String
    )

    /**
     * Enables the `:extensions:system:daemongui` extension when configured via closure.
     */
    var enabled: Boolean = false

    /**
     * Optional Gradle project path (for example `":daemon"` or `":server:daemon"`) producing the
     * pure-`knode` daemon binary or JVM main class to co-bundle alongside the desktop GUI application.
     */
    var daemonBinaryProject: String? = null

    /**
     * Alias for [daemonBinaryProject].
     */
    var daemonProjectPath: String?
        get() = daemonBinaryProject
        set(value) {
            daemonBinaryProject = value
        }

    /**
     * Base executable file name (without platform extension such as `.exe` / `.kexe`) for the
     * managed local daemon process.
     */
    var daemonExecutableName: String = "daemon"

    /**
     * Alias for [daemonExecutableName].
     */
    var executableName: String
        get() = daemonExecutableName
        set(value) {
            daemonExecutableName = value
        }

    /**
     * Optional explicit JVM main class FQN for co-bundled Swing/curses-JVM distributions.
     * When null/blank, defaults to the main class derived from the daemon project's
     * `knode { app { entryPoint } }`.
     */
    var daemonJvmMainClass: String? = null

    /**
     * Alias for [daemonJvmMainClass].
     */
    var daemonMainClass: String?
        get() = daemonJvmMainClass
        set(value) {
            daemonJvmMainClass = value
        }

    /**
     * Logical daemon identifier used as the default IPC channel prefix and service key.
     */
    var daemonId: String = "daemon"

    /**
     * Human-readable daemon name displayed in the tray tooltip, dashboard header, and autostart entry.
     */
    var daemonDisplayName: String = "Daemon"

    /**
     * When `true` (default), stages/co-bundles the external daemon binary (or JVM classes) into
     * the GUI app's distribution alongside bundle metadata.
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

    private val _daemonAssets: MutableList<DaemonAssetSpec> = mutableListOf()

    /**
     * Configured daemon asset directory mappings copied into desktop dists (or `Contents/Resources` on macOS).
     */
    val daemonAssets: List<DaemonAssetSpec>
        get() = _daemonAssets.toList()

    /**
     * Registers a daemon asset directory ([sourcePathRelativeToDaemonProject]) to be copied into
     * [distRelativePath] inside desktop distributions (or `Contents/Resources/<distRelativePath>` on macOS).
     */
    fun daemonAssets(sourcePathRelativeToDaemonProject: String, distRelativePath: String = "") {
        val cleanSource = sourcePathRelativeToDaemonProject.trim()
        if (cleanSource.isEmpty()) return
        val cleanTarget = distRelativePath.trim().trimStart('/', '\\')
        _daemonAssets += DaemonAssetSpec(
            sourceRelativePath = cleanSource,
            distRelativePath = cleanTarget
        )
    }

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
        daemonJvmMainClass?.trim()?.takeIf { it.isNotEmpty() }?.let {
            put(DaemonGuiExtensionContributor.OPTION_DAEMON_JVM_MAIN_CLASS, it)
        }
        if (_daemonAssets.isNotEmpty()) {
            put(DaemonGuiExtensionContributor.OPTION_DAEMON_ASSETS, serializeDaemonAssets(_daemonAssets))
        }
        put(ServiceWorkerExtensionContributor.OPTION_AUTOSTART, autoStartOnLogin.toString())
        put(ServiceWorkerExtensionContributor.OPTION_OPEN_WINDOW_ON_LAUNCH, openWindowOnLaunch.toString())
        put(ServiceWorkerExtensionContributor.OPTION_ANDROID_FGS_TYPE, androidForegroundServiceType.trim())
        put(ServiceWorkerExtensionContributor.OPTION_ANDROID_SPECIAL_USE_SUBTYPE, androidSpecialUseFgsSubtype.trim())
    }

    companion object {
        internal val ALL_OPTION_KEYS: List<String> = listOf(
            DaemonGuiExtensionContributor.OPTION_ENABLED,
            DaemonGuiExtensionContributor.OPTION_DAEMON_BINARY_PROJECT,
            DaemonGuiExtensionContributor.OPTION_DAEMON_EXECUTABLE_NAME,
            DaemonGuiExtensionContributor.OPTION_DAEMON_ID,
            DaemonGuiExtensionContributor.OPTION_DAEMON_DISPLAY_NAME,
            DaemonGuiExtensionContributor.OPTION_CO_BUNDLE_DAEMON,
            DaemonGuiExtensionContributor.OPTION_AUTO_START_ON_LOGIN,
            DaemonGuiExtensionContributor.OPTION_IPC_ENDPOINT_NAME,
            DaemonGuiExtensionContributor.OPTION_ENABLE_REMOTE_BRIDGE,
            DaemonGuiExtensionContributor.OPTION_ENABLE_CURSES_ATTACH,
            DaemonGuiExtensionContributor.OPTION_TRAY_ICON,
            DaemonGuiExtensionContributor.OPTION_MACOS_TRAY_ICON,
            DaemonGuiExtensionContributor.OPTION_OPEN_WINDOW_ON_LAUNCH,
            DaemonGuiExtensionContributor.OPTION_DAEMON_JVM_MAIN_CLASS,
            DaemonGuiExtensionContributor.OPTION_DAEMON_ASSETS
        )

        internal fun serializeDaemonAssets(assets: List<DaemonAssetSpec>): String =
            assets.joinToString("\n") { "${it.sourceRelativePath}=>${it.distRelativePath}" }

        internal fun parseDaemonAssets(raw: String?): List<DaemonAssetSpec> {
            if (raw.isNullOrBlank()) return emptyList()
            return raw.lineSequence()
                .map { it.trim() }
                .filter { it.isNotEmpty() }
                .mapNotNull { line ->
                    val sep = line.indexOf("=>")
                    if (sep <= 0) null
                    else DaemonAssetSpec(
                        sourceRelativePath = line.substring(0, sep).trim(),
                        distRelativePath = line.substring(sep + 2).trim()
                    )
                }
                .toList()
        }
    }
}
