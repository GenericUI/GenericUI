package com.nexustools.genericui.component.shell

import com.nexustools.genericui.component.fragment.FragmentBundle
import com.nexustools.genericui.component.fragment.FragmentRegistry
import com.nexustools.genericui.component.fragment.IFragment
import com.nexustools.genericui.component.layout.Container
import com.nexustools.genericui.component.system.PreferenceStore
import com.nexustools.genericui.core.Disposable
import com.nexustools.genericui.core.GenericUI
import com.nexustools.genericui.core.NativeFactory
import com.nexustools.genericui.enums.bootstrap.BootstrapType
import com.nexustools.genericui.enums.system.BackendTarget
import com.nexustools.genericui.enums.ui.ThemeMode
import com.nexustools.genericui.event.KeyShortcut
import com.nexustools.genericui.exception.NativeUninitializedException
import com.nexustools.genericui.resources.ResourceID
import com.nexustools.genericui.style.color.BootstrapColorPalette
import com.nexustools.genericui.style.css.PrecompiledStyleSheet
import com.nexustools.genericui.style.theme.SystemThemeDetector
import com.nexustools.genericui.style.theme.ThemeConfig
import com.nexustools.genericui.window.IWindow
import com.nexustools.genericui.window.TitleBar
import com.nexustools.genericui.window.TitleCapabilities
import kotlin.reflect.KClass

/**
 * Contract implemented by GenericUI [Application] (and inherited by [FragmentApplication]), providing
 * system target identification ([BackendTarget]), multi-backend group checks, runtime capability
 * queries, and top-level window/theme/fragment management.
 *
 * Notes for the implementer ([Application]):
 * - Overrides must not re-declare default parameter values: remove `= GenericUI.requireFactory()` from
 *   `Application.run` and `= 0` from `Application.exit` (the identical defaults declared here are inherited).
 * - [backendName] / [backendTarget] default to the active [GenericUI.activeFactory]; override only if needed.
 */
interface IApplication : Disposable {
    /** Primary application window. */
    val mainWindow: Window

    /**
     * [mainWindow] viewed as an [IWindow].
     * (Cast kept until `Window : IWindow` lands; it can then simply return [mainWindow].)
     */
    @Suppress("USELESS_CAST")
    val mainIWindow: IWindow
        get() = mainWindow as IWindow

    /** Descriptive backend name reported by the active [NativeFactory] (empty if no factory is active). */
    val backendName: String
        get() = GenericUI.activeFactory?.backendName.orEmpty()

    /** Active platform [BackendTarget] (`Windows`, `MacOS`, `Gtk`, `Kde`, `Swing`, `Android`, `IOS`, `IPadOS`, `Web`). */
    val backendTarget: BackendTarget
        get() = GenericUI.activeFactory?.backendTarget
            ?: com.nexustools.genericui.style.css.resolveHostDefaultBackendTarget()

    /** Operating system family name (e.g., `"Windows"`, `"macOS"`, `"Linux"`, `"Android"`, `"iOS"`, `"iPadOS"`, `"Web Browser"`). */
    val systemOsName: String
        get() = backendTarget.osFamilyName

    // Multi-Backend Target Group Checks (delegated to backendTarget)
    val isSystem: Boolean
        get() = backendTarget.isSystem
    val isDesktop: Boolean
        get() = backendTarget.isDesktop
    val isTerminal: Boolean
        get() = backendTarget.isTerminal
    val isDesktopOrTerminal: Boolean
        get() = backendTarget.isDesktopOrTerminal
    val isNativeDesktop: Boolean
        get() = backendTarget.isNativeDesktop
    val isLinux: Boolean
        get() = backendTarget.isLinux
    val isMobile: Boolean
        get() = backendTarget.isMobile
    val isApple: Boolean
        get() = backendTarget.isApple
    val isUnix: Boolean
        get() = backendTarget.isUnix
    val isPosix: Boolean
        get() = backendTarget.isPosix
    val isNative: Boolean
        get() = backendTarget.isNative
    val isJvm: Boolean
        get() = backendTarget.isJvm
    val isTouchPrimary: Boolean
        get() = backendTarget.isTouchPrimary
    val isBrowser: Boolean
        get() = backendTarget.isBrowser

    // Application & System Capability Checks
    /** [TitleCapabilities] of the application's [mainWindow]. */
    val titleCapabilities: TitleCapabilities
        get() = mainIWindow.titleCapabilities

    /** `true` if the application can spawn multiple native OS top-level windows. */
    val supportsMultipleWindows: Boolean
        get() = (GenericUI.activeFactory
            ?: throw NativeUninitializedException("IApplication", "supportsMultipleWindows")).supportsMultipleWindows

    /** `true` if the active backend supports floating/modal dialog windows. */
    val supportsDialogWindows: Boolean
        get() = (GenericUI.activeFactory
            ?: throw NativeUninitializedException("IApplication", "supportsDialogWindows")).supportsDialogWindows

    /** `true` if the active backend AND [fragmentClass]'s metadata allow opening another window. */
    fun canOpenAdditionalWindow(fragmentClass: KClass<out IFragment>): Boolean {
        val factory = GenericUI.activeFactory
            ?: throw NativeUninitializedException("IApplication", "canOpenAdditionalWindow")
        return factory.supportsMultipleWindows &&
            !FragmentRegistry.isDialogFragment(fragmentClass) &&
            FragmentRegistry.supportsMultipleWindows(fragmentClass)
    }

    /** `true` if the application supports floating tool-modal utility windows (`PanelWindow`). */
    val supportsToolModalWindows: Boolean
        get() = GenericUI.activeFactory?.supportsToolModalWindows ?: true

    /** `true` if the platform supports long-running background services (Android `Service`). */
    val supportsServices: Boolean
        get() = GenericUI.activeFactory?.supportsServices ?: false

    /** `true` if custom [TitleBar] configuration is supported on [mainWindow]. */
    val supportsCustomTitleBar: Boolean
        get() = titleCapabilities.supportsCustomTitleBar

    /** `true` if a [MenuBar] can be embedded directly inside [mainWindow]'s titlebar. */
    val supportsEmbeddedMenuBarInTitleBar: Boolean
        get() = titleCapabilities.supportsEmbeddedMenuBar

    /** `true` if the platform provides a global screen-top system menu bar (macOS `NSApplication.mainMenu`). */
    val supportsSystemMenuBar: Boolean
        get() = GenericUI.activeFactory?.supportsSystemMenuBar ?: false

    /** `true` if the platform provides a customizable system-level Application Menu. */
    val supportsSystemApplicationMenu: Boolean
        get() = GenericUI.activeFactory?.supportsSystemApplicationMenu ?: false

    /** `true` if the platform renders `MenuBar` as a top `Navbar` with dropdown trigger (`Android`, `IOS`, `IPadOS`). */
    val supportsNavbarMenuBar: Boolean
        get() = titleCapabilities.supportsNavbarMenuBar

    /** `true` if persistent OS system tray / status bar icons are supported. */
    val supportsSystemTray: Boolean
        get() = GenericUI.activeFactory?.supportsSystemTray ?: true

    /** `true` if native OS file open/save dialogs are supported. */
    val supportsNativeFileDialogs: Boolean
        get() = true

    /** `true` if native directory/folder chooser dialogs are supported. */
    val supportsDirectorySelection: Boolean
        get() = GenericUI.activeFactory?.supportsDirectorySelection ?: true

    /** `true` if direct local filesystem path access is supported without browser sandbox restrictions. */
    val supportsDirectFileSystemAccess: Boolean
        get() = GenericUI.activeFactory?.supportsDirectFileSystemAccess ?: true

    /** `true` if fullscreen window/viewport mode is supported. */
    val supportsFullscreen: Boolean
        get() = true

    /** `true` if `ThemeMode.SYSTEM` automatically tracks the operating system dark/light theme. */
    val supportsSystemThemeDetection: Boolean
        get() = true

    /** `true` if custom accent/chrome color (`setThemeColor`) is supported. */
    val supportsThemeAccentColor: Boolean
        get() = true

    /** `true` if hardware-accelerated GPU rendering/compute (Vulkan / OpenGL ES / Metal / WebGPU / WebGL2) is supported. */
    val supportsHardwareGpuAcceleration: Boolean
        get() = true

    /** `true` when the application currently has no network connectivity (`!isOnline`). */
    val isOffline: Boolean
        get() = false

    /** `true` when the application currently has active network connectivity (`!isOffline`). */
    val isOnline: Boolean
        get() = !isOffline

    /** Registers a listener invoked whenever the application's offline state changes (`true` = offline, `false` = online). */
    fun addOfflineListener(listener: (isOffline: Boolean) -> Unit) {}

    /** Removes a previously registered offline state listener. */
    fun removeOfflineListener(listener: (isOffline: Boolean) -> Unit) {}

    /** Sets a primary callback invoked when the application transitions offline (`true`) or online (`false`). */
    fun setOnOfflineChanged(listener: ((isOffline: Boolean) -> Unit)?) {}

    // Content, Chrome, Fragment, StyleSheet & Theme Management
    fun setContent(container: Container)
    fun getContent(): Container?
    fun setMenuBar(menuBar: MenuBar?)
    fun getMenuBar(): MenuBar?
    fun setTitleBar(titleBar: TitleBar?)
    fun getTitleBar(): TitleBar?
    fun setThemeMode(mode: ThemeMode)
    fun getThemeMode(): ThemeMode
    fun getResolvedTheme(): ThemeMode = SystemThemeDetector.resolveTheme(getThemeMode())
    fun addThemeChangeListener(listener: (ThemeMode) -> Unit) {}
    fun removeThemeChangeListener(listener: (ThemeMode) -> Unit) {}
    fun setThemeColor(colorHex: String?)
    fun getThemeColor(): String?
    fun setThemeConfig(config: ThemeConfig) {}
    fun getThemeConfig(): ThemeConfig = GenericUI.defaultThemeConfig

    /**
     * Registers and activates a global precompiled stylesheet by its source file path
     * (e.g., `"styles/app.scss"` or `"app.css"`).
     */
    fun addStyleSheet(styleSheetPath: String) {}

    /**
     * Registers and activates a global precompiled stylesheet by its compiled [ResourceID]
     * (e.g., `R.style.app_theme`).
     */
    fun addStyleSheet(styleSheetResourceId: ResourceID) {}

    /**
     * Registers and activates a [PrecompiledStyleSheet] instance on the application.
     */
    fun addStyleSheet(styleSheet: PrecompiledStyleSheet) {}

    /**
     * Removes a previously added global stylesheet by its source file path.
     *
     * @return `true` if the stylesheet was active and removed.
     */
    fun removeStyleSheet(styleSheetPath: String): Boolean = false

    /**
     * Removes a previously added global stylesheet by its [ResourceID].
     *
     * @return `true` if the stylesheet was active and removed.
     */
    fun removeStyleSheet(styleSheetResourceId: ResourceID): Boolean = false

    /**
     * Removes a previously added [PrecompiledStyleSheet] instance.
     *
     * @return `true` if the stylesheet was active and removed.
     */
    fun removeStyleSheet(styleSheet: PrecompiledStyleSheet): Boolean = false

    /** Returns `true` if a stylesheet with [styleSheetPath] is currently active on this application. */
    fun hasStyleSheet(styleSheetPath: String): Boolean = false

    /** Returns `true` if a stylesheet with [styleSheetResourceId] is currently active on this application. */
    fun hasStyleSheet(styleSheetResourceId: ResourceID): Boolean = false

    /** Returns `true` if [styleSheet] is currently active on this application. */
    fun hasStyleSheet(styleSheet: PrecompiledStyleSheet): Boolean =
        hasStyleSheet(styleSheet.sourcePath) || getStyleSheets().any { it === styleSheet || it.sourcePath == styleSheet.sourcePath }

    /** Returns the ordered list of currently active [PrecompiledStyleSheet] instances on this application. */
    fun getStyleSheets(): List<PrecompiledStyleSheet> = emptyList()

    /** Returns the ordered list of source file paths for all active stylesheets on this application. */
    fun getStyleSheetPaths(): List<String> = emptyList()

    /** Starts [fragmentClass] via [mainIWindow] (see [IWindow.startFragment]). */
    fun <T : IFragment> startFragment(
        fragmentClass: KClass<T>,
        launchArgs: FragmentBundle? = null,
        openAdditionalWindow: Boolean = false,
        addToBackStack: Boolean = true,
        clearTask: Boolean = false
    ): T = mainIWindow.startFragment(fragmentClass, launchArgs, openAdditionalWindow, addToBackStack, clearTask)

    /** Convenience overload packing key-value pairs into a [FragmentBundle] via [FragmentBundle.of]. */
    fun <T : IFragment> startFragment(
        fragmentClass: KClass<T>,
        firstArg: Pair<String, Any?>,
        vararg extraArgs: Pair<String, Any?>,
        openAdditionalWindow: Boolean = false,
        addToBackStack: Boolean = true,
        clearTask: Boolean = false
    ): T = startFragment(
        fragmentClass = fragmentClass,
        launchArgs = FragmentBundle.of(firstArg, *extraArgs),
        openAdditionalWindow = openAdditionalWindow,
        addToBackStack = addToBackStack,
        clearTask = clearTask
    )

    /** Starts an already-constructed [fragment] via [mainIWindow] (see [IWindow.startFragment]). */
    fun <T : IFragment> startFragment(
        fragment: T,
        launchArgs: FragmentBundle? = null,
        openAdditionalWindow: Boolean = false,
        addToBackStack: Boolean = true,
        clearTask: Boolean = false
    ): T = mainIWindow.startFragment(fragment, launchArgs, openAdditionalWindow, addToBackStack, clearTask)

    /**
     * Enables or disables automatic main-window geometry and fullscreen persistence in [getPreferenceStore]
     * on backends whose [NativeFactory.supportsWindowStatePersistence] is `true`. Defaults to `true`.
     */
    var persistMainWindowState: Boolean

    /**
     * Default fullscreen state applied when starting for the first time with no saved window state
     * in [getPreferenceStore]. Defaults to `false`.
     */
    var defaultMainWindowFullscreen: Boolean

    /**
     * Sets the default windowed size (and optional desktop screen coordinates) used when no saved
     * window state exists in [getPreferenceStore].
     */
    fun setDefaultMainWindowGeometry(width: Int, height: Int, x: Int? = null, y: Int? = null)

    /**
     * Returns the application-scoped [PreferenceStore] instance, lazily creating and caching it on first access.
     */
    fun getPreferenceStore(): PreferenceStore

    // Execution & Lifecycle
    val isSplashScreenSupported: Boolean
        get() = GenericUI.activeFactory?.isSplashScreenSupported == true

    fun setSplashScreenStatus(statusText: String, type: BootstrapType = BootstrapType.NONE) {}
    fun setSplashScreenProgress(progressPercent: Int, type: BootstrapType = BootstrapType.PRIMARY) {}
    fun setSplashScreenError(message: String, stackTrace: String? = null, title: String = "Error") {}
    fun finishSplashScreen() {}
    fun run(factory: NativeFactory = GenericUI.requireFactory())
    fun exit(exitCode: Int = 0)
}

/** Reified convenience for [IApplication.canOpenAdditionalWindow]. */
inline fun <reified T : IFragment> IApplication.canOpenAdditionalWindow(): Boolean =
    canOpenAdditionalWindow(T::class)

/** Reified convenience for [IApplication.startFragment]. */
inline fun <reified T : IFragment> IApplication.startFragment(
    launchArgs: FragmentBundle? = null,
    openAdditionalWindow: Boolean = false,
    addToBackStack: Boolean = true,
    clearTask: Boolean = false
): T = startFragment(
    fragmentClass = T::class,
    launchArgs = launchArgs,
    openAdditionalWindow = openAdditionalWindow,
    addToBackStack = addToBackStack,
    clearTask = clearTask
)

/** Reified convenience for [IApplication.startFragment] with key-value pair arguments. */
inline fun <reified T : IFragment> IApplication.startFragment(
    firstArg: Pair<String, Any?>,
    vararg extraArgs: Pair<String, Any?>,
    openAdditionalWindow: Boolean = false,
    addToBackStack: Boolean = true,
    clearTask: Boolean = false
): T = startFragment(
    fragmentClass = T::class,
    launchArgs = FragmentBundle.of(firstArg, *extraArgs),
    openAdditionalWindow = openAdditionalWindow,
    addToBackStack = addToBackStack,
    clearTask = clearTask
)
