package com.nexustools.genericui.plugin

import com.nexustools.knode.gradle.KNodeBackendsConfig
import com.nexustools.knode.gradle.KNodeTargetScope
import org.gradle.api.Action

/**
 * DSL configuration block for selecting and configuring GenericUI target backends across the
 * consolidated module hierarchy, genuinely extending [KNodeBackendsConfig] so all target flags
 * (`windowsEnabled`, `macosEnabled`, `linuxEnabled`, `androidEnabled`, `iosEnabled`,
 * `ipadosEnabled`, `webEnabled`, `jvmEnabled`, `desktopJvmEnabled`, `nodejsEnabled`) stay
 * synchronized between GenericUI and KNode.
 */
open class GenericUiBackendsConfig(
    var webManifest: GenericUiWebManifestConfig = GenericUiWebManifestConfig()
) : KNodeBackendsConfig() {
    var desktopEnabled: Boolean = false
    var mobileEnabled: Boolean = false
    var gtkEnabled: Boolean = false
        set(value) {
            field = value
            syncLinuxFlag()
        }
    var kdeEnabled: Boolean = false
        set(value) {
            field = value
            syncLinuxFlag()
        }
    val swingConfig: SwingBackendConfig = SwingBackendConfig()
    val cursesConfig: CursesBackendConfig = CursesBackendConfig()
    var cursesEnabled: Boolean
        get() = cursesConfig.enabled
        set(value) {
            cursesConfig.enabled = value
        }
    internal var onChanged: (() -> Unit)? = null

    override var jvmEnabled: Boolean
        get() = super.jvmEnabled || swingConfig.enabled
        set(value) {
            super.jvmEnabled = value
            super.desktopJvmEnabled = value
            swingConfig.enabled = value
        }

    override var desktopJvmEnabled: Boolean
        get() = super.desktopJvmEnabled || swingConfig.enabled
        set(value) {
            super.desktopJvmEnabled = value
            super.jvmEnabled = value
            swingConfig.enabled = value
        }

    override var linuxEnabled: Boolean
        get() = super.linuxEnabled || gtkEnabled || kdeEnabled
        set(value) {
            super.linuxEnabled = value
            if (!value) {
                gtkEnabled = false
                kdeEnabled = false
            }
        }

    private fun syncLinuxFlag() {
        super.linuxEnabled = gtkEnabled || kdeEnabled
    }

    /** Explicitly enables the shared `:desktop` module (`desktop()` overload required by [KNodeBackendsConfig]). */
    override fun desktop() {
        desktop(true)
    }

    /** Explicitly enables or disables the shared `:desktop` module (`windows`, `macos`, `gtk`, `kde`, `swing` include it automatically). */
    fun desktop(enabled: Boolean) {
        desktopEnabled = enabled
        onChanged?.invoke()
    }

    /** Explicitly enables the shared `:mobile` module (`mobile()` overload required by [KNodeBackendsConfig]). */
    override fun mobile() {
        mobile(true)
    }

    /** Explicitly enables or disables the shared `:mobile` module (`android`, `ios`, `ipados` include it automatically). */
    fun mobile(enabled: Boolean) {
        mobileEnabled = enabled
        onChanged?.invoke()
    }

    /** Enables or disables the Swing / desktop JVM backend. */
    override fun desktopJvm(enabled: Boolean) {
        swing(enabled)
    }

    /** Enables or disables the native Windows (Win32 / Direct2D / ANGLE / Vulkan + `:desktop` VLC) backend. */
    override fun windows(enabled: Boolean) {
        super.windows(enabled)
        onChanged?.invoke()
    }

    /** Enables or disables the native macOS (AppKit / CoreGraphics / MoltenVK + `:desktop` VLC) backend. */
    override fun macos(enabled: Boolean) {
        super.macos(enabled)
        onChanged?.invoke()
    }

    /** Alias for [macos]: enables or disables the native macOS backend. */
    fun mac(enabled: Boolean = true) {
        macos(enabled)
    }

    /** Enables or disables both Linux backends via KNode's `linux(...)` hook. */
    override fun linux(enabled: Boolean) {
        super.linux(enabled)
        if (enabled) {
            if (!gtkEnabled && !kdeEnabled) {
                gtkEnabled = true
                kdeEnabled = true
            }
        } else {
            gtkEnabled = false
            kdeEnabled = false
        }
        onChanged?.invoke()
    }

    /** Enables or disables the native GTK (GTK3/4 / Cairo / EGL / Vulkan + `:desktop` VLC) backend. */
    fun gtk(enabled: Boolean = true) {
        gtkEnabled = enabled
        syncLinuxFlag()
        onChanged?.invoke()
    }

    /** Enables or disables the native KDE (KF6 / Kirigami / QPainter / QVulkanWindow + `:desktop` VLC) backend. */
    fun kde(enabled: Boolean = true) {
        kdeEnabled = enabled
        syncLinuxFlag()
        onChanged?.invoke()
    }

    /** Enables the Swing (Java/JVM AWT & Swing) backend with default settings. */
    fun swing(enabled: Boolean = true) {
        swingConfig.enabled = enabled
        super.jvmEnabled = enabled
        super.desktopJvmEnabled = enabled
        onChanged?.invoke()
    }

    /** Enables and configures the Swing backend (including optional `useLwjglGL` and `useVulkan`). */
    fun swing(action: Action<in SwingBackendConfig>) {
        swingConfig.enabled = true
        super.jvmEnabled = true
        super.desktopJvmEnabled = true
        action.execute(swingConfig)
        onChanged?.invoke()
    }

    /** Enables or disables the Curses (ANSI / VT Terminal UI) backend with default targets. */
    fun curses(enabled: Boolean = true) {
        cursesConfig.enabled = enabled
        onChanged?.invoke()
    }

    /** Enables and configures the Curses (ANSI / VT Terminal UI) backend. */
    fun curses(action: Action<in CursesBackendConfig>) {
        cursesConfig.enabled = true
        action.execute(cursesConfig)
        onChanged?.invoke()
    }

    /** Enables or disables the Android backend (automatically includes `:mobile`, `:jvm`, `:system`). */
    override fun android(enabled: Boolean) {
        super.android(enabled)
        onChanged?.invoke()
    }

    /** Enables or disables the iOS iPhone backend (UIKit / CoreGraphics / EAGL / MoltenVK; `UIDeviceFamily = 1`). */
    override fun ios(enabled: Boolean) {
        super.ios(enabled)
        onChanged?.invoke()
    }

    /** Enables or disables the iPadOS iPad backend (UIKit / CoreGraphics / EAGL / MoltenVK; `UIDeviceFamily = 2`). */
    override fun ipados(enabled: Boolean) {
        super.ipados(enabled)
        onChanged?.invoke()
    }

    /** Alias for [ipados]: enables or disables the iPadOS iPad backend. */
    fun ipad(enabled: Boolean = true) {
        ipados(enabled)
    }

    /** Enables or disables the `:web` (HTML5 DOM / Canvas2D / WebGL2 / WebGPU) backend. */
    override fun web(enabled: Boolean) {
        super.web(enabled)
        onChanged?.invoke()
    }

    /**
     * Enables the `:web` backend and configures its W3C Progressive Web App (PWA) `manifest.webmanifest`
     * and standalone WebApp installation (`allowInstallAsWebApp`).
     */
    fun web(action: Action<in GenericUiWebManifestConfig>) {
        super.web(true)
        webManifest.enabled = true
        action.execute(webManifest)
        onChanged?.invoke()
    }

    /** Enables or disables KNode's `nodejs` backend target. */
    override fun nodejs(enabled: Boolean) {
        super.nodejs(enabled)
        onChanged?.invoke()
    }

    /**
     * Enables all GenericUI targets EXCEPT Swing (`windows`, `macos`, `gtk`, `kde`, `android`, `ios`, `ipados`, `web`).
     */
    fun allExceptSwing() {
        windows(true)
        macos(true)
        gtk(true)
        kde(true)
        swing(false)
        android(true)
        ios(true)
        ipados(true)
        web(true)
    }

    /**
     * Enables all native Desktop GenericUI targets EXCEPT Swing (`windows`, `macos`, `gtk`, `kde`),
     * leaving `swing`, `android`, `ios`, `ipados`, and `web` disabled.
     */
    fun allNativeDesktop() {
        windows(true)
        macos(true)
        gtk(true)
        kde(true)
        swing(false)
        android(false)
        ios(false)
        ipados(false)
        web(false)
    }

    /**
     * Alias for [allNativeDesktop]: enables all native Desktop GenericUI targets EXCEPT Swing
     * (`windows`, `macos`, `gtk`, `kde`).
     */
    fun allDesktopExceptSwing() {
        allNativeDesktop()
    }

    /**
     * Enables all Desktop GenericUI targets including Swing (`windows`, `macos`, `gtk`, `kde`, `swing`).
     */
    fun allDesktop() {
        windows(true)
        macos(true)
        gtk(true)
        kde(true)
        swing(true)
    }

    /**
     * Enables all Mobile GenericUI targets (`android`, `ios`, `ipados`).
     */
    fun allMobile() {
        android(true)
        ios(true)
        ipados(true)
    }

    /**
     * Enables all 9 GenericUI target backends (`windows`, `macos`, `gtk`, `kde`, `swing`, `android`, `ios`, `ipados`, `web`).
     */
    override fun all() {
        windows(true)
        macos(true)
        gtk(true)
        kde(true)
        swing(true)
        curses(true)
        android(true)
        ios(true)
        ipados(true)
        web(true)
    }

    override fun hasAnyEnabled(): Boolean =
        super.hasAnyEnabled() ||
            desktopEnabled ||
            mobileEnabled ||
            gtkEnabled ||
            kdeEnabled ||
            swingConfig.enabled ||
            cursesConfig.enabled

    override fun enabledTargetScopes(): List<KNodeTargetScope> = buildList {
        addAll(super.enabledTargetScopes())
        if (cursesEnabled) {
            if (cursesConfig.enableJvm && KNodeTargetScope.JVM !in this) {
                add(KNodeTargetScope.JVM)
            }
            if (cursesConfig.enableMingwX64 && KNodeTargetScope.WINDOWS !in this) {
                add(KNodeTargetScope.WINDOWS)
            }
            if (cursesConfig.enableMacosArm64 && KNodeTargetScope.MACOS !in this) {
                add(KNodeTargetScope.MACOS)
            }
            if ((cursesConfig.enableLinuxX64 || cursesConfig.enableLinuxArm64) && KNodeTargetScope.LINUX !in this) {
                add(KNodeTargetScope.LINUX)
            }
        }
    }

    /** True whenever any native desktop backend (`windows`, `macos`, `gtk`, `kde`) is enabled. */
    val requiresNativeDesktopCommonModule: Boolean
        get() = desktopEnabled || windowsEnabled || macosEnabled || gtkEnabled || kdeEnabled

    /** Alias for [requiresNativeDesktopCommonModule]. */
    val requiresSharedDesktopModule: Boolean
        get() = requiresNativeDesktopCommonModule

    /** True whenever `:desktop` is needed (native desktop or `swing`). */
    val requiresDesktopCommonModule: Boolean
        get() = requiresNativeDesktopCommonModule || swingConfig.enabled

    /** Alias for [requiresDesktopCommonModule]. */
    val requiresDesktopModule: Boolean
        get() = requiresDesktopCommonModule

    /** True whenever shared Linux code is needed (`gtk` or `kde`). */
    val requiresLinuxCommonModule: Boolean
        get() = gtkEnabled || kdeEnabled

    /** True whenever `:mobile` is needed (`android`, `ios`, or `ipados`). */
    val requiresMobileCommonModule: Boolean
        get() = mobileEnabled || androidEnabled || iosEnabled || ipadosEnabled

    /** Alias for [requiresMobileCommonModule]. */
    val requiresSharedMobileModule: Boolean
        get() = requiresMobileCommonModule

    /** Alias for [requiresMobileCommonModule]. */
    val requiresMobileModule: Boolean
        get() = requiresMobileCommonModule

    /** True whenever `:apple` is needed (`macos`, `ios`, or `ipados`). */
    val requiresAppleCommonModule: Boolean
        get() = macosEnabled || iosEnabled || ipadosEnabled

    /** Alias for [requiresAppleCommonModule]. */
    val requiresAppleModule: Boolean
        get() = requiresAppleCommonModule

    /** True whenever `:jvm` is needed (`swing` or `android`). */
    val requiresJvmCommonModule: Boolean
        get() = swingConfig.enabled || androidEnabled

    /** Alias for [requiresJvmCommonModule]. */
    val requiresJvmModule: Boolean
        get() = requiresJvmCommonModule

    /** True whenever `:system` is needed (any non-web desktop, mobile, or curses backend). */
    val requiresSystemCommonModule: Boolean
        get() = requiresDesktopCommonModule || requiresMobileCommonModule || cursesConfig.enabled

    /** Alias for [requiresSystemCommonModule]. */
    val requiresSharedSystemModule: Boolean
        get() = requiresSystemCommonModule

    /** Alias for [requiresSystemCommonModule]. */
    val requiresSystemModule: Boolean
        get() = requiresSystemCommonModule

    /** True whenever `:curses` is needed. */
    val requiresCursesModule: Boolean
        get() = cursesConfig.enabled

    /**
     * Returns the consolidated list of enabled GenericUI backend tier modules
     * (`:system`, `:jvm`, `:apple`, `:desktop`, `:curses`, `:mobile`, `:web`) derived from active targets.
     */
    fun enabledBackendModulePaths(): List<String> = buildList {
        if (requiresSystemModule) add(":system")
        if (requiresJvmModule) add(":jvm")
        if (requiresAppleModule) add(":apple")
        if (requiresDesktopModule) add(":desktop")
        if (requiresCursesModule) add(":curses")
        if (requiresMobileModule) add(":mobile")
        if (webEnabled) add(":web")
    }
}
