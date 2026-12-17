package com.nexustools.genericui.plugin

import com.nexustools.genericui.plugin.nativebuild.GenericUiCInteropConfig
import com.nexustools.genericui.plugin.nativebuild.GenericUiJniConfig
import com.nexustools.genericui.plugin.nativebuild.GenericUiNativeLibraryLinkConfig
import org.gradle.api.Action
import org.gradle.api.GradleException

/**
 * Per-scope configuration block (`common`, `systemCommon`, `desktopCommon`, `nativeDesktopCommon`,
 * `linuxCommon`, `mobileCommon`, `windows`, `macos`, `gtk`, `kde`, `swing`, `android`, `ios`, `web`).
 *
 * Values configured in more specific [GenericUiVariantScope] blocks override values from less
 * specific blocks along the specificity chain (`COMMON` -> ... -> concrete backend target).
 */
open class GenericUiVariantConfig(val scope: GenericUiVariantScope) {
    val window: GenericUiWindowConfig = GenericUiWindowConfig()
    val theme: GenericUiThemeConfig = GenericUiThemeConfig()
    val jni: GenericUiJniConfig = GenericUiJniConfig()
    val cinterops: GenericUiCInteropConfig = GenericUiCInteropConfig()
    val nativeLibraries: GenericUiNativeLibraryLinkConfig = GenericUiNativeLibraryLinkConfig()
    var icon: String? = null
    var silhouetteIcon: String? = null
    var title: String? = null
    var themeColor: String? = null
    var styleSheet: String? = null
    var globalStyleSheet: String?
        get() = styleSheet
        set(value) {
            styleSheet = value
        }
    val extensionOverrides: MutableMap<String, Boolean> = linkedMapOf()

    /** Configures consumer JNI libraries, prebuilt `jniLibsDirs`, and CMake targets for this scope. */
    fun jni(action: Action<in GenericUiJniConfig>) {
        action.execute(jni)
    }

    /** Configures Kotlin/Native `cinterop` bindings for targets matching this scope. */
    fun cinterops(action: Action<in GenericUiCInteropConfig>) {
        action.execute(cinterops)
    }

    /** Configures native library linker options (`nativeLibraries { link(...) }`) for targets matching this scope. */
    fun nativeLibraries(action: Action<in GenericUiNativeLibraryLinkConfig>) {
        action.execute(nativeLibraries)
    }

    /** Configures window geometry, title, resizability, fullscreen, and icon for this scope. */
    fun window(action: Action<in GenericUiWindowConfig>) {
        action.execute(window)
    }

    /** Configures theme mode and primary accent color for this scope. */
    fun theme(action: Action<in GenericUiThemeConfig>) {
        action.execute(theme)
    }

    /** Sets the icon path for this scope (`String`, `File`, etc.). */
    fun icon(path: Any?) {
        this.icon = GenericUiAppleIconConfig.normalizeIconValue(path).takeIf { it.isNotEmpty() }
    }

    /** Sets the monochrome silhouette icon path for this scope (`String`, `File`, etc.). */
    fun silhouetteIcon(path: Any?) {
        this.silhouetteIcon = GenericUiAppleIconConfig.normalizeIconValue(path).takeIf { it.isNotEmpty() }
    }

    /** Sets the primary theme color for this scope. */
    fun themeColor(color: String) {
        this.themeColor = color
    }

    /** Sets the global stylesheet path for this scope. */
    fun styleSheet(path: String) {
        this.styleSheet = path
    }

    /**
     * Android-only `services { ... }` block. Throws [GradleException] when invoked on any scope
     * other than [GenericUiVariantScope.ANDROID] (`genericui { android { services { ... } } }`).
     */
    open fun services(action: Action<in GenericUiAndroidServicesConfig>) {
        throw GradleException(
            "services { ... } is Android-only and can only be configured inside the " +
                "genericui { android { services { ... } } } block (attempted in scope '${scope.id}')."
        )
    }

    /**
     * Android-only `manifest { ... }` block. Throws [GradleException] when invoked on any scope
     * other than [GenericUiVariantScope.ANDROID] (`genericui { android { manifest { ... } } }`).
     */
    open fun manifest(action: Action<in GenericUiAndroidManifestConfig>) {
        throw GradleException(
            "manifest { ... } is Android-only and can only be configured inside the " +
                "genericui { android { manifest { ... } } } block (attempted in scope '${scope.id}')."
        )
    }

    /**
     * Android-only `launcherIcon { ... }` block. Throws [GradleException] when invoked on any scope
     * other than [GenericUiVariantScope.ANDROID] (`genericui { android { launcherIcon { ... } } }`).
     */
    open fun launcherIcon(action: Action<in GenericUiAndroidLauncherIconConfig>) {
        throw GradleException(
            "launcherIcon { ... } is Android-only and can only be configured inside the " +
                "genericui { android { launcherIcon { ... } } } block (attempted in scope '${scope.id}')."
        )
    }

    /**
     * Android-only `variant(name) { ... }` block. Throws [GradleException] when invoked on any scope
     * other than [GenericUiVariantScope.ANDROID] (`genericui { android { variant("...") { ... } } }`).
     */
    open fun variant(name: String, action: Action<in GenericUiAndroidVariantOverrideConfig>) {
        throw GradleException(
            "variant(...) { ... } is Android-only and can only be configured inside the " +
                "genericui { android { variant(\"...\") { ... } } } block (attempted in scope '${scope.id}')."
        )
    }
}
