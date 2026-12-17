package com.nexustools.genericui.plugin

import com.nexustools.genericui.plugin.nativebuild.GenericUiCInteropConfig
import com.nexustools.genericui.plugin.nativebuild.GenericUiJniConfig
import com.nexustools.genericui.plugin.nativebuild.GenericUiNativeLibraryLinkConfig
import com.nexustools.knode.gradle.KNodeModulesConfig
import org.gradle.api.Action

/**
 * Top-level `genericui { ... }` Gradle DSL extension registered by [GenericUiGradlePlugin].
 *
 * Configures Kotlin Multiplatform targets, the GenericUI sourceSet hierarchy (`common`, `commonMain`,
 * `desktopCommon`, `nativeDesktopCommon`, `windowsMain`, `macMain` / `macosMain`, `linuxCommon`,
 * `gtkMain`, `kdeMain`, `swingMain`, `mobileCommon`, `androidMain`, `iosMain`, `webMain`),
 * Development/Production build target tasks (`windowsDevelopment`, `windowsProduction`,
 * `macDevelopment`, `macProduction`, `linuxDevelopmentGtk`, `linuxProductionGtk`,
 * `linuxDevelopmentKde`, `linuxProductionKde`, `swingDevelopment`, `swingProduction`,
 * `androidDevelopment`, `androidProduction`, `iosDevelopment`, `iosProduction`,
 * `webDevelopment`, `webProduction`), executable binaries, SASS->CSS/Kotlin compilation,
 * extensions, and the embedded KNode runtime configuration (`genericui { knode { ... } }`).
 */
open class GenericUiExtension {
    /** Embedded KNode DSL configuration (`genericui { knode { modules { ... }; extensions { ... } } }`). */
    val knode: GenericUiKNodeConfig = GenericUiKNodeConfig()

    /** Whether to automatically wire `:common` (`com.nexustools.genericui:common`) and KNode core dependencies. */
    var includeCommon: Boolean = true

    /**
     * Whether to automatically configure Kotlin Multiplatform targets, sourceSets (`webMain`, `gtkMain`,
     * `kdeMain`, `windowsMain`, `macMain`, `nativeDesktopCommon`, `desktopCommon`, `swingMain`, `mobileCommon`,
     * `androidMain`, `iosMain`, `common`), and executable binaries based on [backends] and [application].
     */
    var configureMultiplatformTargets: Boolean = true

    /**
     * Whether to automatically include `org.jetbrains.kotlinx:kotlinx-coroutines-core` in `commonMain`
     * and `com.nexustools.knode.jest:core` in `commonTest`.
     */
    var includeCoroutines: Boolean = true

    /** Version of `kotlinx-coroutines-core` added when [includeCoroutines] is `true`. */
    var coroutinesVersion: String = GenericUiMultiplatformConfigurator.DEFAULT_COROUTINES_VERSION

    /** Version string used when resolving GenericUI composite build or Maven coordinates. */
    var version: String = "0.1.0-SNAPSHOT"

    /** Version string used when resolving KNode composite build or Maven coordinates. */
    var knodeVersion: String
        get() = knode.knodeVersion
        set(value) {
            knode.knodeVersion = value
        }

    /** Core application identity and metadata (`genericui { app { ... } }`), backed by [GenericUiKNodeConfig.app]. */
    val app: GenericUiAppConfig
        get() = knode.app

    /** Top-level window geometry and chrome defaults (`genericui { window { ... } }`). */
    val windowConfig: GenericUiWindowConfig = GenericUiWindowConfig()

    /** Top-level theme mode and color defaults (`genericui { theme { ... } }`). */
    val themeConfig: GenericUiThemeConfig = GenericUiThemeConfig()

    /** Variant scope configuration for [GenericUiVariantScope.COMMON]. */
    val common: GenericUiVariantConfig = GenericUiVariantConfig(GenericUiVariantScope.COMMON)

    /** Variant scope configuration for [GenericUiVariantScope.SYSTEM_COMMON]. */
    val systemCommon: GenericUiVariantConfig = GenericUiVariantConfig(GenericUiVariantScope.SYSTEM_COMMON)

    /** Variant scope configuration for [GenericUiVariantScope.APPLE_COMMON]. */
    val appleCommon: GenericUiAppleConfig = GenericUiAppleConfig(GenericUiVariantScope.APPLE_COMMON)

    /** Alias for [appleCommon]. */
    val apple: GenericUiAppleConfig
        get() = appleCommon

    /** Variant scope configuration for [GenericUiVariantScope.JVM_COMMON]. */
    val jvmCommon: GenericUiVariantConfig = GenericUiVariantConfig(GenericUiVariantScope.JVM_COMMON)

    /** Variant scope configuration for [GenericUiVariantScope.DESKTOP_COMMON]. */
    val desktopCommon: GenericUiVariantConfig = GenericUiVariantConfig(GenericUiVariantScope.DESKTOP_COMMON)

    /** Variant scope configuration for [GenericUiVariantScope.NATIVE_DESKTOP_COMMON]. */
    val nativeDesktopCommon: GenericUiVariantConfig = GenericUiVariantConfig(GenericUiVariantScope.NATIVE_DESKTOP_COMMON)

    /** Deprecated alias for [nativeDesktopCommon]. */
    @Deprecated("Use nativeDesktopCommon", ReplaceWith("nativeDesktopCommon"))
    val desktopNativeCommon: GenericUiVariantConfig
        get() = nativeDesktopCommon

    /** Variant scope configuration for [GenericUiVariantScope.LINUX_COMMON]. */
    val linuxCommon: GenericUiVariantConfig = GenericUiVariantConfig(GenericUiVariantScope.LINUX_COMMON)

    /** Variant scope configuration for [GenericUiVariantScope.MOBILE_COMMON]. */
    val mobileCommon: GenericUiVariantConfig = GenericUiVariantConfig(GenericUiVariantScope.MOBILE_COMMON)

    /** Variant scope configuration for [GenericUiVariantScope.IOS_COMMON]. */
    val iosCommon: GenericUiAppleConfig = GenericUiAppleConfig(GenericUiVariantScope.IOS_COMMON)

    /** Variant scope configuration for [GenericUiVariantScope.WINDOWS]. */
    val windows: GenericUiVariantConfig = GenericUiVariantConfig(GenericUiVariantScope.WINDOWS)

    /** Variant scope configuration for [GenericUiVariantScope.MACOS]. */
    val macos: GenericUiAppleConfig = GenericUiAppleConfig(GenericUiVariantScope.MACOS)

    /** Alias for [macos]. */
    val mac: GenericUiAppleConfig
        get() = macos

    /** Variant scope configuration for [GenericUiVariantScope.GTK]. */
    val gtk: GenericUiVariantConfig = GenericUiVariantConfig(GenericUiVariantScope.GTK)

    /** Variant scope configuration for [GenericUiVariantScope.KDE]. */
    val kde: GenericUiVariantConfig = GenericUiVariantConfig(GenericUiVariantScope.KDE)

    /** Variant scope configuration for [GenericUiVariantScope.SWING]. */
    val swing: GenericUiVariantConfig = GenericUiVariantConfig(GenericUiVariantScope.SWING)

    /** Variant scope configuration for [GenericUiVariantScope.CURSES]. */
    val curses: GenericUiVariantConfig = GenericUiVariantConfig(GenericUiVariantScope.CURSES)

    /** Android variant scope configuration (`manifest { ... }`, `services { ... }`, `window { ... }`, `theme { ... }`). */
    val android: GenericUiAndroidConfig = GenericUiAndroidConfig()

    /** Variant scope configuration for [GenericUiVariantScope.IOS]. */
    val ios: GenericUiAppleConfig = GenericUiAppleConfig(GenericUiVariantScope.IOS)

    /** Variant scope configuration for [GenericUiVariantScope.IPADOS]. */
    val ipados: GenericUiAppleConfig = GenericUiAppleConfig(GenericUiVariantScope.IPADOS)

    /** Alias for [ipados]. */
    val ipad: GenericUiAppleConfig
        get() = ipados

    /** Variant scope configuration for [GenericUiVariantScope.WEB]. */
    val web: GenericUiVariantConfig = GenericUiVariantConfig(GenericUiVariantScope.WEB)

    /** Application binary entry point, executable baseName, Windows GUI subsystem, and Android namespace config. */
    val application: GenericUiApplicationConfig = GenericUiApplicationConfig()

    /** Target platform backends configuration (`windows`, `macos`, `gtk`, `kde`, `swing`, `android`, `ios`, `web`), backed by [GenericUiKNodeConfig.backends]. */
    val backends: GenericUiBackendsConfig
        get() = knode.backends

    /** KNode builtin modules configuration (`genericui { knode { modules { ... } } }` / `genericui { modules { ... } }`). */
    val modules: KNodeModulesConfig
        get() = knode.modules

    init {
        knode.backends.webManifest = application.desktop.webManifest
    }

    /** Desktop client build configuration, Windows/macOS/Linux application icons, window settings, and app metadata. */
    val desktop: GenericUiDesktopConfig
        get() = application.desktop

    /** Shared monochrome silhouette icon path used for macOS tray template icons and Android adaptive `<monochrome>` fallback. */
    var silhouetteIcon: String
        get() = application.silhouetteIcon
        set(value) {
            application.silhouetteIcon = value
            onConfiguredCallback?.invoke()
        }

    /** W3C / MDN Progressive Web App (PWA) Web App Manifest (`manifest.webmanifest`) configuration for the Web target. */
    val webManifest: GenericUiWebManifestConfig
        get() = application.desktop.webManifest

    /** GenericUI multiplatform sourceSets (`common`, `desktopCommon`, `nativeDesktopCommon`, `windowsMain`, `macMain`, `gtkMain`, `kdeMain`, `swingMain`, `mobileCommon`, `androidMain`, `iosMain`, `webMain`). */
    val sourceSets: GenericUiSourceSetsConfig = GenericUiSourceSetsConfig()

    /** Native GPU drivers, ANGLE, MoltenVK, and Shaderc configuration. */
    val graphics: GenericUiGraphicsConfig = GenericUiGraphicsConfig()

    /** Pure-JVM cross-platform release installer/archive packager (`genericui { packaging { ... } }`). */
    val packaging: com.nexustools.genericui.plugin.packaging.config.GenericUiPackagingConfig =
        com.nexustools.genericui.plugin.packaging.config.GenericUiPackagingConfig()

    /** Default HTTP client response cache configuration (`genericui { httpCache { ... } }`). */
    val httpCache: GenericUiHttpCacheConfig = GenericUiHttpCacheConfig()

    /** Optional first-party extension modules (`dsl`, `aiChat`, `threeJs`, `box2d`, `box3d`, etc.). */
    @get:JvmName("getExtensionsConfig")
    val extensions: GenericUiExtensionsConfig = GenericUiExtensionsConfig()

    /** SASS/CSS stylesheet compilation configuration. */
    val styles: GenericUiStylesConfig = GenericUiStylesConfig()

    /** Android-like `R` / `RC` cross-platform resource compiler & multi-backend translator configuration. */
    val resources: GenericUiResourcesConfig = GenericUiResourcesConfig()

    /** Cross-platform `knode:jest` and visual UI testing configuration (`genericui { testing { ... } }`), backed by [GenericUiKNodeConfig.testing]. */
    val testing: GenericUiTestingConfig
        get() = knode.testing

    /** Top-level consumer JNI libraries, prebuilt `jniLibsDirs`, and external CMake builds (`genericui { jni { ... } }`). */
    val jni: GenericUiJniConfig = GenericUiJniConfig()

    /** Top-level Kotlin/Native `cinterop` bindings (`genericui { cinterops { create(...) { ... } } }`). */
    val cinterops: GenericUiCInteropConfig = GenericUiCInteropConfig()

    /** Top-level native library linker options (`genericui { nativeLibraries { link(...) } }`). */
    val nativeLibraries: GenericUiNativeLibraryLinkConfig = GenericUiNativeLibraryLinkConfig()

    /**
     * Tasks registered by companion plugins (e.g. `id("com.nexustools.njs")` `transpileNjsDependencies`)
     * that build or generate Kotlin dependencies prior to compiling GenericUI targets.
     */
    val dependencyBuildTasks: MutableSet<Any> = linkedSetOf()

    /**
     * Generated Kotlin source directories `(sourceSetName to srcDir)` registered by companion plugins.
     */
    val generatedKotlinDirs: MutableList<Pair<String, Any>> = mutableListOf()

    /**
     * Generated resource directories `(sourceSetName to resDir)` registered by companion plugins.
     */
    val generatedResourcesDirs: MutableList<Pair<String, Any>> = mutableListOf()

    /**
     * Callbacks registered by companion plugins to be invoked whenever GenericUI multiplatform targets are configured.
     */
    val externalTargetsConfiguredCallbacks: MutableList<Runnable> = mutableListOf()

    /** Callback invoked immediately when `backends { ... }` or `application { ... }` is configured during script evaluation. */
    internal var onConfiguredCallback: (() -> Unit)? = null
        set(value) {
            field = value
            backends.onChanged = value
        }

    /**
     * Registers a dependency-building task (by name, `Task`, or `TaskProvider`) so that all GenericUI
     * compile, resource, and platform target tasks (`windowsDevelopment`, `linuxDevelopmentGtk`, etc.)
     * automatically depend on it.
     */
    fun registerDependencyBuildTask(taskOrName: Any) {
        dependencyBuildTasks.add(taskOrName)
    }

    /**
     * Registers a generated Kotlin source directory into [sourceSetName] (e.g. `"commonMain"`, `"nativeDesktopMain"`).
     */
    fun registerGeneratedKotlinSrcDir(sourceSetName: String, srcDir: Any) {
        generatedKotlinDirs.add(sourceSetName to srcDir)
        sourceSets.maybeCreate(sourceSetName).kotlinSrcDir(srcDir)
    }

    /**
     * Registers a generated resources directory into [sourceSetName].
     */
    fun registerGeneratedResourcesSrcDir(sourceSetName: String, resDir: Any) {
        generatedResourcesDirs.add(sourceSetName to resDir)
        sourceSets.maybeCreate(sourceSetName).resourcesSrcDir(resDir)
    }

    /**
     * Registers an `implementation` dependency into [sourceSetName] from a companion plugin.
     */
    fun registerExternalDependency(sourceSetName: String, dependencyNotation: Any) {
        sourceSets.maybeCreate(sourceSetName).implementation(dependencyNotation)
    }

    /**
     * Registers a callback invoked after GenericUI configures its KMP targets and sourceSets.
     */
    fun onTargetsConfigured(callback: Runnable) {
        externalTargetsConfiguredCallbacks.add(callback)
    }

    /**
     * Deprecated legacy shorthand retained only so unmigrated build scripts compile during multi-project evaluation.
     */
    @Deprecated(
        message = "Manual entryPoint is replaced by @MainAppFragment discovery and generated entrypoints."
    )
    @Suppress("DEPRECATION")
    var entryPoint: String
        get() = application.entryPoint
        set(value) {
            application.entryPoint = value
        }

    /** Shorthand for [GenericUiApplicationConfig.baseName]. */
    var baseName: String
        get() = application.baseName
        set(value) {
            application.baseName = value
            onConfiguredCallback?.invoke()
        }

    /** Shorthand for [GenericUiApplicationConfig.mainClass]. */
    var mainClass: String
        get() = application.mainClass
        set(value) {
            application.mainClass = value
        }

    /** Shorthand for [GenericUiApplicationConfig.consoleApplication]. */
    var consoleApplication: Boolean
        get() = application.consoleApplication
        set(value) {
            application.consoleApplication = value
            onConfiguredCallback?.invoke()
        }

    /** Shorthand for [GenericUiApplicationConfig.androidNamespace]. */
    var androidNamespace: String
        get() = application.androidNamespace
        set(value) {
            application.androidNamespace = value
            onConfiguredCallback?.invoke()
        }

    /** Shorthand for [GenericUiApplicationConfig.themeColor]. */
    var themeColor: String
        get() = application.themeColor
        set(value) {
            application.themeColor = value
            onConfiguredCallback?.invoke()
        }

    /** Shorthand for [GenericUiStylesConfig.globalStyleSheet]. */
    var globalStyleSheet: String?
        get() = styles.globalStyleSheet ?: themeConfig.styleSheet ?: app.styleSheet
        set(value) {
            styles.globalStyleSheet = value
            onConfiguredCallback?.invoke()
        }

    /** Alias for [globalStyleSheet]. */
    var styleSheet: String?
        get() = globalStyleSheet
        set(value) {
            globalStyleSheet = value
        }

    /** Sets the global stylesheet path for this application. */
    fun styleSheet(path: String) {
        styles.globalStyleSheet = path
        onConfiguredCallback?.invoke()
    }

    /** Shorthand for [GenericUiApplicationConfig.allowInstallAsWebApp]. */
    var allowInstallAsWebApp: Boolean
        get() = application.allowInstallAsWebApp
        set(value) {
            application.allowInstallAsWebApp = value
            onConfiguredCallback?.invoke()
        }

    /** Configures target platform backends and registers matching KMP targets & GenericUI sourceSets atomically. */
    fun backends(action: Action<in GenericUiBackendsConfig>) {
        val prevOnChanged = backends.onChanged
        backends.onChanged = null
        try {
            action.execute(backends)
        } finally {
            backends.onChanged = prevOnChanged
        }
        onConfiguredCallback?.invoke()
    }

    /** Configures executable entry point, binary baseName, Windows GUI subsystem, and Android namespace. */
    fun application(action: Action<in GenericUiApplicationConfig>) {
        action.execute(application)
        onConfiguredCallback?.invoke()
    }

    /** Configures desktop client builds, icons (`windowsIcon`, `macIcon`, `linuxIcon`), app metadata, and window settings. */
    fun desktop(action: Action<in GenericUiDesktopConfig>) {
        action.execute(application.desktop)
        onConfiguredCallback?.invoke()
    }

    /** Sets the default fallback icon path across all desktop platforms (`icon.png` / `icon.ico` / `icon.icns`). */
    fun icon(path: Any?) {
        application.icon(path)
        onConfiguredCallback?.invoke()
    }

    /** Sets the monochrome silhouette icon path (`String`, `File`, etc.). */
    fun silhouetteIcon(path: Any?) {
        application.silhouetteIcon(path)
        onConfiguredCallback?.invoke()
    }

    /** Sets the Windows desktop executable & titlebar icon path (`.ico`). */
    fun windowsIcon(path: Any?) {
        application.windowsIcon(path)
        onConfiguredCallback?.invoke()
    }

    /** Sets the shared Apple icon path across macOS, iOS, and iPadOS. */
    fun appleIcon(path: Any?) {
        application.appleIcon(path)
        onConfiguredCallback?.invoke()
    }

    /** Sets the macOS application bundle icon path (`.icns` or `.png`). */
    fun macIcon(path: Any?) {
        application.macIcon(path)
        onConfiguredCallback?.invoke()
    }

    /** Alias for [macIcon]. */
    fun macosIcon(path: Any?) {
        application.macosIcon(path)
        onConfiguredCallback?.invoke()
    }

    /** Sets the iOS application icon path overriding [appleIcon] and [icon]. */
    fun iosIcon(path: Any?) {
        application.iosIcon(path)
        onConfiguredCallback?.invoke()
    }

    /** Sets the iPadOS application icon path overriding [appleIcon] and [icon]. */
    fun ipadosIcon(path: Any?) {
        application.ipadosIcon(path)
        onConfiguredCallback?.invoke()
    }

    /** Alias for [ipadosIcon]. */
    fun ipadIcon(path: Any?) {
        application.ipadIcon(path)
        onConfiguredCallback?.invoke()
    }

    /** Sets the Linux GTK/KDE desktop application icon path (`.png` or `.svg`). */
    fun linuxIcon(path: Any?) {
        application.linuxIcon(path)
        onConfiguredCallback?.invoke()
    }

    /** Sets the Web icon path overriding the default project icon for the Web splash screen and `index.html` favicon. */
    fun webIcon(path: Any?) {
        application.webIcon(path)
        onConfiguredCallback?.invoke()
    }

    /** Sets the application theme / accent color (e.g. `"#0d6efd"`) across all backends that support it. */
    fun themeColor(color: String) {
        application.themeColor(color)
        onConfiguredCallback?.invoke()
    }

    /** Configures the W3C / MDN Progressive Web App (PWA) `manifest.webmanifest` and standalone WebApp installation (`allowInstallAsWebApp`). */
    fun webManifest(action: Action<in GenericUiWebManifestConfig>) {
        application.webManifest(action)
        onConfiguredCallback?.invoke()
    }

    /** Configures Web-specific build settings, including Web icon, `manifest.webmanifest`, and `allowInstallAsWebApp`. */
    fun webBuild(
        icon: String = application.desktop.webIcon,
        generateManifest: Boolean = application.desktop.webManifest.enabled || application.desktop.webManifest.allowInstallAsWebApp,
        allowInstallAsWebApp: Boolean = application.desktop.webManifest.allowInstallAsWebApp,
        shortName: String = application.desktop.webManifest.shortName,
        themeColor: String = application.desktop.themeColor,
        backgroundColor: String = application.desktop.webManifest.backgroundColor,
        display: String = application.desktop.webManifest.display,
        orientation: String = application.desktop.webManifest.orientation,
        startUrl: String = application.desktop.webManifest.startUrl,
        scope: String = application.desktop.webManifest.scope,
        categories: List<String> = application.desktop.webManifest.categories
    ) {
        application.webBuild(
            icon = icon,
            generateManifest = generateManifest,
            allowInstallAsWebApp = allowInstallAsWebApp,
            shortName = shortName,
            themeColor = themeColor,
            backgroundColor = backgroundColor,
            display = display,
            orientation = orientation,
            startUrl = startUrl,
            scope = scope,
            categories = categories
        )
        onConfiguredCallback?.invoke()
    }

    /** Configures platform-specific desktop, mobile, and web icons in a single call. */
    fun icons(
        windows: String = application.desktop.windowsIcon,
        mac: String = application.desktop.macIcon,
        linux: String = application.desktop.linuxIcon,
        web: String = application.desktop.webIcon,
        common: String = application.desktop.icon,
        apple: String = application.desktop.appleIcon,
        ios: String = application.desktop.iosIcon,
        ipados: String = application.desktop.ipadosIcon,
        silhouette: String = application.desktop.silhouetteIcon
    ) {
        application.icons(
            windows = windows,
            mac = mac,
            linux = linux,
            web = web,
            common = common,
            apple = apple,
            ios = ios,
            ipados = ipados,
            silhouette = silhouette
        )
        onConfiguredCallback?.invoke()
    }

    /** Configures application metadata and OS resource fields (`VERSIONINFO`, `Info.plist`, `.desktop`). */
    fun metadata(
        appName: String = application.desktop.appName,
        appId: String = application.desktop.appId,
        appVersion: String = application.desktop.appVersion,
        vendor: String = application.desktop.vendor,
        description: String = application.desktop.description,
        copyright: String = application.desktop.copyright,
        license: String = application.desktop.license,
        homepageUrl: String = application.desktop.homepageUrl,
        issuesUrl: String = application.desktop.issuesUrl,
        themeColor: String = application.desktop.themeColor
    ) {
        application.metadata(
            appName = appName,
            appId = appId,
            appVersion = appVersion,
            vendor = vendor,
            description = description,
            copyright = copyright,
            license = license,
            homepageUrl = homepageUrl,
            issuesUrl = issuesUrl,
            themeColor = themeColor
        )
        onConfiguredCallback?.invoke()
    }

    /** Configures default desktop window title, initial size, minimum size, and dark titlebar settings. */
    fun window(
        title: String = application.desktop.windowTitle,
        width: Int = application.desktop.windowWidth,
        height: Int = application.desktop.windowHeight,
        minWidth: Int = application.desktop.minWindowWidth,
        minHeight: Int = application.desktop.minWindowHeight,
        resizable: Boolean = application.desktop.resizable
    ) {
        application.window(
            title = title,
            width = width,
            height = height,
            minWidth = minWidth,
            minHeight = minHeight,
            resizable = resizable
        )
        onConfiguredCallback?.invoke()
    }

    /** Configures Windows client build & resource settings (`.ico`, `VERSIONINFO`, DPI awareness). */
    fun windowsBuild(
        icon: String = application.desktop.windowsIcon,
        installSubdir: String = application.desktop.windowsInstallSubdir,
        msiUpgradeCode: String = application.desktop.windowsMsiUpgradeCode,
        requireAdmin: Boolean = application.desktop.requireAdminOnWindows,
        highDpiAware: Boolean = application.desktop.highDpiAware
    ) {
        application.windowsBuild(
            icon = icon,
            installSubdir = installSubdir,
            msiUpgradeCode = msiUpgradeCode,
            requireAdmin = requireAdmin,
            highDpiAware = highDpiAware
        )
        onConfiguredCallback?.invoke()
    }

    /** Configures macOS `.app` bundle & `Info.plist` settings (`.icns`/`.png` icon, bundle ID, minimum macOS version, category). */
    fun macBuild(
        icon: String = application.desktop.macIcon,
        bundleId: String = application.desktop.appId,
        category: String = application.desktop.macCategory,
        minimumSystemVersion: String = application.desktop.macMinimumSystemVersion
    ) {
        application.macBuild(
            icon = icon,
            bundleId = bundleId,
            category = category,
            minimumSystemVersion = minimumSystemVersion
        )
        onConfiguredCallback?.invoke()
    }

    /** Configures Linux GTK/KDE desktop entry & packaging settings (`.png`/`.svg` icon, `.desktop` categories). */
    fun linuxBuild(
        icon: String = application.desktop.linuxIcon,
        categories: String = application.desktop.linuxCategories
    ) {
        application.linuxBuild(
            icon = icon,
            categories = categories
        )
        onConfiguredCallback?.invoke()
    }

    /** Adds a custom key-value entry to the generated OS resource metadata (`VERSIONINFO`, `Info.plist`, `.desktop`). */
    fun resource(key: String, value: String) {
        application.resource(key, value)
    }

    /** Stages an additional asset or resource directory/file alongside the compiled desktop binaries. */
    fun bundleResource(relativePath: String) {
        application.bundleResource(relativePath)
    }

    /** Configures GenericUI multiplatform sourceSet dependencies (`common`, `desktopCommon`, `nativeDesktopCommon`, `windowsMain`, `macMain`, `gtkMain`, `kdeMain`, `swingMain`, `mobileCommon`, `androidMain`, `iosMain`, `webMain`). */
    fun sourceSets(action: Action<in GenericUiSourceSetsConfig>) {
        onConfiguredCallback?.invoke()
        action.execute(sourceSets)
    }

    /** Configures GPU acceleration, ANGLE, MoltenVK, and Shaderc bundling. */
    fun graphics(action: Action<in GenericUiGraphicsConfig>) {
        action.execute(graphics)
    }

    /** Configures application-wide default HTTP response caching (`genericui { httpCache { ... } }`). */
    fun httpCache(action: Action<in GenericUiHttpCacheConfig>) {
        action.execute(httpCache)
        onConfiguredCallback?.invoke()
    }

    /** Configures first-party extension modules (`:extensions:aichat`, `:extensions:threejs`, `:extensions:box2d`, `:extensions:box3d`, etc.). */
    fun extensions(action: Action<in GenericUiExtensionsConfig>) {
        action.execute(extensions)
    }

    /** Configures `.scss` / `.sass` compilation into `.css` bundles and precompiled Kotlin objects. */
    fun styles(action: Action<in GenericUiStylesConfig>) {
        action.execute(styles)
    }

    /** Configures Android-like `R` / `RC` cross-platform resource compilation and backend translation. */
    fun resources(action: Action<in GenericUiResourcesConfig>) {
        action.execute(resources)
    }

    /** Configures the embedded KNode runtime (`genericui { knode { modules { ... }; extensions { ... } } }`). */
    fun knode(action: Action<in GenericUiKNodeConfig>) {
        action.execute(knode)
        onConfiguredCallback?.invoke()
    }

    /** Shorthand for `knode { modules { ... } }` (`genericui { modules { ... } }`). */
    fun modules(action: Action<in KNodeModulesConfig>) {
        knode.modules(Action<KNodeModulesConfig> {
            action.execute(this)
        })
        onConfiguredCallback?.invoke()
    }

    /** Synchronizes GenericUI's mandatory KNode modules, extensions, testing flags, and `lazyLoadModules` policy. */
    internal fun syncKNodeConfiguration(isConsumerApp: Boolean) {
        knode.isLibrary = !isConsumerApp
        knode.testing.allowLegacyTestSourceSets = testing.allowLegacyTestSourceSets
        knode.testing.enforceAntiCheat = testing.enforceAntiCheat
        knode.testing.suppressRawJestTasks = !testing.enableRawJestTasks
        knode.testing.forbidLegacyJUnit = testing.forbidLegacyJUnit
        knode.syncGenericUiRequirements(
            includeCore = includeCommon,
            isConsumerApp = isConsumerApp,
            extensionsConfig = extensions
        )
    }

    /** Configures the `JestElectricRunner` / `knode:jest` UI testing suite and Windows visual test runner. */
    fun testing(action: Action<in GenericUiTestingConfig>) {
        action.execute(testing)
    }

    /** Configures consumer C/C++ JNI libraries, prebuilt `jniLibsDirs`, and external CMake targets. */
    fun jni(action: Action<in GenericUiJniConfig>) {
        action.execute(jni)
        onConfiguredCallback?.invoke()
    }

    /** Configures Kotlin/Native `cinterop` bindings wired across enabled native targets. */
    fun cinterops(action: Action<in GenericUiCInteropConfig>) {
        action.execute(cinterops)
        onConfiguredCallback?.invoke()
    }

    /** Configures native library linker options applied to enabled Kotlin/Native targets. */
    fun nativeLibraries(action: Action<in GenericUiNativeLibraryLinkConfig>) {
        action.execute(nativeLibraries)
        onConfiguredCallback?.invoke()
    }

    /** Configures core application identity and metadata (`genericui { app { ... } }`). */
    fun app(action: Action<in GenericUiAppConfig>) {
        action.execute(app)
        if (app.id.isNotBlank()) application.appId = app.id
        if (app.name.isNotBlank()) application.appName = app.name
        if (app.versionExplicitlySet && app.version.isNotBlank()) application.appVersion = app.version
        if (app.buildVersion.isNotBlank()) application.buildVersion = app.buildVersion
        if (app.description.isNotBlank()) application.description = app.description
        if (app.vendor.isNotBlank()) application.vendor = app.vendor
        if (app.copyright.isNotBlank()) application.copyright = app.copyright
        if (app.packageName.isNotBlank() && application.androidNamespace.isBlank()) {
            application.androidNamespace = app.packageName
        }
        onConfiguredCallback?.invoke()
    }

    /** Configures top-level window settings (`genericui { window { ... } }`). */
    fun window(action: Action<in GenericUiWindowConfig>) {
        action.execute(windowConfig)
        onConfiguredCallback?.invoke()
    }

    /** Configures top-level theme mode and primary accent color (`genericui { theme { ... } }`). */
    fun theme(action: Action<in GenericUiThemeConfig>) {
        action.execute(themeConfig)
        themeConfig.color?.takeIf { it.isNotBlank() }?.let { application.themeColor = it }
        onConfiguredCallback?.invoke()
    }

    /** Configures the `common` scope (`genericui { common { ... } }`). */
    fun common(action: Action<in GenericUiVariantConfig>) {
        action.execute(common)
        onConfiguredCallback?.invoke()
    }

    /** Configures the `systemCommon` scope (`genericui { systemCommon { ... } }`). */
    fun systemCommon(action: Action<in GenericUiVariantConfig>) {
        action.execute(systemCommon)
        onConfiguredCallback?.invoke()
    }

    /** Configures the `appleCommon` scope (`genericui { appleCommon { ... } }`). */
    fun appleCommon(action: Action<in GenericUiAppleConfig>) {
        action.execute(appleCommon)
        onConfiguredCallback?.invoke()
    }

    /** Alias for [appleCommon] (`genericui { apple { ... } }`). */
    fun apple(action: Action<in GenericUiAppleConfig>) {
        appleCommon(action)
    }

    /** Configures the `jvmCommon` scope (`genericui { jvmCommon { ... } }`). */
    fun jvmCommon(action: Action<in GenericUiVariantConfig>) {
        action.execute(jvmCommon)
        onConfiguredCallback?.invoke()
    }

    /** Configures the `desktopCommon` scope (`genericui { desktopCommon { ... } }`). */
    fun desktopCommon(action: Action<in GenericUiVariantConfig>) {
        action.execute(desktopCommon)
        onConfiguredCallback?.invoke()
    }

    /** Configures the `nativeDesktopCommon` scope (`genericui { nativeDesktopCommon { ... } }`). */
    fun nativeDesktopCommon(action: Action<in GenericUiVariantConfig>) {
        action.execute(nativeDesktopCommon)
        onConfiguredCallback?.invoke()
    }

    /** Deprecated alias for [nativeDesktopCommon] (`genericui { desktopNativeCommon { ... } }`). */
    @Deprecated("Use nativeDesktopCommon", ReplaceWith("nativeDesktopCommon(action)"))
    fun desktopNativeCommon(action: Action<in GenericUiVariantConfig>) {
        action.execute(nativeDesktopCommon)
        onConfiguredCallback?.invoke()
    }

    /** Configures the `linuxCommon` scope (`genericui { linuxCommon { ... } }`). */
    fun linuxCommon(action: Action<in GenericUiVariantConfig>) {
        action.execute(linuxCommon)
        onConfiguredCallback?.invoke()
    }

    /** Configures the `mobileCommon` scope (`genericui { mobileCommon { ... } }`). */
    fun mobileCommon(action: Action<in GenericUiVariantConfig>) {
        action.execute(mobileCommon)
        onConfiguredCallback?.invoke()
    }

    /** Configures the `iosCommon` scope (`genericui { iosCommon { ... } }`). */
    fun iosCommon(action: Action<in GenericUiAppleConfig>) {
        action.execute(iosCommon)
        onConfiguredCallback?.invoke()
    }

    /** Configures the `windows` scope (`genericui { windows { ... } }`). */
    fun windows(action: Action<in GenericUiVariantConfig>) {
        action.execute(windows)
        onConfiguredCallback?.invoke()
    }

    /** Configures the `macos` scope (`genericui { macos { ... } }`). */
    fun macos(action: Action<in GenericUiAppleConfig>) {
        action.execute(macos)
        onConfiguredCallback?.invoke()
    }

    /** Alias for [macos] (`genericui { mac { ... } }`). */
    fun mac(action: Action<in GenericUiAppleConfig>) {
        action.execute(macos)
        onConfiguredCallback?.invoke()
    }

    /** Configures the `gtk` scope (`genericui { gtk { ... } }`). */
    fun gtk(action: Action<in GenericUiVariantConfig>) {
        action.execute(gtk)
        onConfiguredCallback?.invoke()
    }

    /** Configures the `kde` scope (`genericui { kde { ... } }`). */
    fun kde(action: Action<in GenericUiVariantConfig>) {
        action.execute(kde)
        onConfiguredCallback?.invoke()
    }

    /** Configures the `swing` scope (`genericui { swing { ... } }`). */
    fun swing(action: Action<in GenericUiVariantConfig>) {
        action.execute(swing)
        onConfiguredCallback?.invoke()
    }

    /** Configures the `curses` scope (`genericui { curses { ... } }`). */
    fun curses(action: Action<in GenericUiVariantConfig>) {
        action.execute(curses)
        onConfiguredCallback?.invoke()
    }

    /** Configures the `android` scope (`genericui { android { manifest { ... }; services { ... }; window { ... } } }`). */
    fun android(action: Action<in GenericUiAndroidConfig>) {
        action.execute(android)
        onConfiguredCallback?.invoke()
    }

    /** Configures the `ios` scope (`genericui { ios { ... } }`). */
    fun ios(action: Action<in GenericUiAppleConfig>) {
        action.execute(ios)
        onConfiguredCallback?.invoke()
    }

    /** Configures the `ipados` scope (`genericui { ipados { ... } }`). */
    fun ipados(action: Action<in GenericUiAppleConfig>) {
        action.execute(ipados)
        onConfiguredCallback?.invoke()
    }

    /** Alias for [ipados] (`genericui { ipad { ... } }`). */
    fun ipad(action: Action<in GenericUiAppleConfig>) {
        ipados(action)
    }

    /** Resolves merged [GenericUiAppleOptimizationConfig] along the Apple specificity chain for [scope]. */
    fun resolveAppleOptimization(scope: GenericUiVariantScope): GenericUiAppleOptimizationConfig {
        var merged = appleCommon.optimizationConfig.copyConfig()
        when (scope) {
            GenericUiVariantScope.MACOS -> merged = merged.mergeWith(macos.optimizationConfig)
            GenericUiVariantScope.IOS_COMMON -> merged = merged.mergeWith(iosCommon.optimizationConfig)
            GenericUiVariantScope.IOS -> merged = merged.mergeWith(iosCommon.optimizationConfig).mergeWith(ios.optimizationConfig)
            GenericUiVariantScope.IPADOS -> merged = merged.mergeWith(iosCommon.optimizationConfig).mergeWith(ipados.optimizationConfig)
            else -> {}
        }
        return merged
    }

    /** Configures the `web` scope (`genericui { web { ... } }`). */
    fun web(action: Action<in GenericUiVariantConfig>) {
        action.execute(web)
        onConfiguredCallback?.invoke()
    }

    /** Returns the [GenericUiVariantConfig] corresponding to [scope]. */
    fun variantConfigFor(scope: GenericUiVariantScope): GenericUiVariantConfig = when (scope) {
        GenericUiVariantScope.COMMON -> common
        GenericUiVariantScope.SYSTEM_COMMON -> systemCommon
        GenericUiVariantScope.APPLE_COMMON -> appleCommon
        GenericUiVariantScope.JVM_COMMON -> jvmCommon
        GenericUiVariantScope.DESKTOP_COMMON -> desktopCommon
        GenericUiVariantScope.MOBILE_COMMON -> mobileCommon
        GenericUiVariantScope.NATIVE_DESKTOP_COMMON -> nativeDesktopCommon
        GenericUiVariantScope.LINUX_COMMON -> linuxCommon
        GenericUiVariantScope.IOS_COMMON -> iosCommon
        GenericUiVariantScope.WINDOWS -> windows
        GenericUiVariantScope.MACOS -> macos
        GenericUiVariantScope.GTK -> gtk
        GenericUiVariantScope.KDE -> kde
        GenericUiVariantScope.SWING -> swing
        GenericUiVariantScope.CURSES -> curses
        GenericUiVariantScope.ANDROID -> android
        GenericUiVariantScope.IOS -> ios
        GenericUiVariantScope.IPADOS -> ipados
        GenericUiVariantScope.WEB -> web
    }

    /** Resolves the effective [GenericUiResolvedVariantConfig] for [scope] along its specificity chain. */
    fun resolveVariantConfig(scope: GenericUiVariantScope): GenericUiResolvedVariantConfig =
        GenericUiVariantResolver.resolve(this, scope)

    /** Configures pure-JVM release installer packaging (`genericui { packaging { ... } }`). */
    fun packaging(action: Action<in com.nexustools.genericui.plugin.packaging.config.GenericUiPackagingConfig>) {
        action.execute(packaging)
        onConfiguredCallback?.invoke()
    }

    /** Configures pure-JVM release installer packaging (`genericui { packaging { ... } }`). */
    fun packaging(configure: com.nexustools.genericui.plugin.packaging.config.GenericUiPackagingConfig.() -> Unit) {
        packaging.configure()
        onConfiguredCallback?.invoke()
    }
}
