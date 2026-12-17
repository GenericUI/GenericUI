# GenericUI Gradle Plugin Guide (`:gradle-plugin`)

> **Root Repository**: [**GenericUI (`../README.md`)**](../README.md) | **Master Docs Index**: [**`docs/README.md`**](./README.md)  
> **Related Guides**: [SCSS & Backend Directives (`scss-and-styling.md`)](./scss-and-styling.md) · [iPadOS Backend (`ipados.md`)](./ipados.md) · [Shared Apple (`apple.md`)](./apple.md) · [Shared JVM (`jvm.md`)](./jvm.md) · [Fragments & Windows (`fragments-and-windows.md`)](./fragments-and-windows.md) · [Resources (`resources.md`)](./resources.md) · [Application & Theming (`application.md`)](./application.md) · [SourceSets (`sourcesets.md`)](./sourcesets.md) · [Platform Backends (`backends.md`)](./backends.md) · [Extensions (`extensions.md`)](./extensions.md)

The `:gradle-plugin` module provides `id("com.nexustools.genericui")` (`GenericUiGradlePlugin`) and `id("com.nexustools.genericui.settings")` (`GenericUiSettingsPlugin`) to build complete **10-target** multiplatform applications from a **single `src/commonMain` source set** with zero per-backend boilerplate, extending [`lib/knode`](../lib/knode/ARCHITECTURE.md) (`KNodeGradlePlugin`).

---

## 1. What the Plugin Automates

When `id("com.nexustools.genericui")` is applied:
1. **Annotation-Driven Fragment, Application, Schema, & Worker Discovery**: Scans Kotlin sources (`GenericUiFragmentScanner`) for `@MainAppFragment`, `@AppFragment`, and `@AppApplication`, plus extension-registered annotations (`@SchemaData`, `@MainServiceWorker`, `@ServiceWorkerMessage`, `@BinarySerializable`) via `GenericUiExtensionContributor.annotationScanSpecs`.
2. **Target Specificity Resolution (`genericuiValidateApp`)**: Resolves the most specific `@MainAppFragment` for each enabled backend across all 7 [`AppTarget`](../common/src/commonMain/kotlin/com/nexustools/genericui/enums/system/AppTarget.kt) ranks (`6 → 5 → 4 → 3 → 2 → 1 → 0`, including `CURSES`), failing immediately on ties or missing targets, and invokes active `GenericUiExtensionContributor.validate(...)` checks.
3. **Extension & `knode` Codegen (`generateGenericUiSchemas`, `generateGenericUiServiceWorkerCodecs`, `generateGenericUiBinaryCodecs`)**: Emits reflection-free `<ClassName>SchemaDescriptor.kt` + `GeneratedSchemaRegistrar.kt` for `@SchemaData` classes (`extensions { schema() }`), validates `@MainServiceWorker` constraints (<= 1 per enabled backend, `ServiceWorker` inheritance, zero-arg/all-default constructor), generates `<Msg>ServiceWorkerCodec.kt` + `GeneratedServiceWorkerCodecRegistrar.kt` (`extensions { serviceWorker { ... } }`), and generates reflection-free binary codecs via `knode:extensions:binarycodecs`.
4. **Generated Per-Backend Launchers & Descriptors (`generateGenericUiLaunchers`)**: Generates `GenericUiAppDescriptor` and launcher entry points (`WindowsLauncher`, `MacosLauncher`, `GtkLauncher`, `KdeLauncher`, `SwingLauncher`, `CursesLauncher`, `AndroidLauncher`, `IosLauncher`, `IpadosLauncher`, `WebLauncher`) plus `SecondaryDesktopExecutableContribution` targets (e.g., `serviceworker`, `${baseName}-gpu`, `${baseName}-wv`, co-bundled `daemongui` workers when `coBundleDaemon = true`, and `-gtk`/`-kde` variants staged via `GenericUiMultiplatformConfigurator.registerBuildTargetTasks`), wiring core `knode` requirements (`fs`, `stream`, `os`, `fetch`, `knode:extensions:fetchcache`, `knode:extensions:nulllogger`), `GenericUiHttpClient.configure(...)` from `genericui { httpCache { ... } }`, window geometry (`alwaysOnTop`, windowed `aspectRatio`), Apple icon wrapping flags (`appleIconExplicitlyProvided`), `ThemeConfig`, `addStyleSheet(...)`, contributor `providerInstallerCalls`, and system CLI `FragmentBundle` arguments.
5. **Android 1:1 Activities, Material XML, ServiceWorker Components, & Xcode iOS/iPadOS App Generation**:
   - **Android (`generateGenericUiAndroidActivities`, `generateGenericUiAndroidManifest`)**: Synthesizes `<FragmentName>Activity : GenericUiFragmentActivity()`, `AndroidActivityRegistry`, `@style/Theme.GenericUI.App` XMLs, SPI-contributed `<service>`/`<receiver>`/`BOOT_COMPLETED` components & Activity hooks (`AndroidExtensionContribution`), and `AndroidManifest.xml`.
   - **iOS & iPadOS (`generateGenericUiIosApp`, `generateGenericUiIpadosApp`)**: Generates dedicated Swift/UIKit Xcode projects (`build/genericui/iosApp` with `UIDeviceFamily = 1`, `build/genericui/ipadosApp` with `UIDeviceFamily = 2`) and composes `AppIcon` assets. When both `ios()` and `ipados()` are enabled, compiles disambiguated frameworks (`iosDebugFramework` / `ipadosDebugFramework`).
6. **Three-Tier Resource & Stylesheet Compilation (`compileGenericUiResources`, `compileGenericUiSass`)**: Generates isolated scoped `R.kt` / `RC.kt` / `Resource.kt` / `GeneratedResourceRegistry.kt` declarations (`0x7f` consumer app IDs registered in `ResourceTable`), precompiles `.scss` stylesheets (`Resource.style.<name>`), and packages Tier 1 hierarchical blobs (`Web` + web-root `./serviceworker.js`, `Swing` JAR, Apple `.app`), Tier 2 flat blobs (`Android` `res/`, Apple `Assets.xcassets`), and Tier 3 prefix-free native binary/shared-library embeddings (`GenericUiNativeResourceEmbedder` on Windows `RT_RCDATA`, macOS Mach-O `__TEXT,__const` incl. unwrapped tray icons, and Linux GTK4/KDE ELF `.rodata`).
7. **Consumer Native / JNI / CInterop Build (`nativebuild/`) & Pure-JVM Release Packaging (`packaging/`)**: Fetches source archives (`fetchGenericUiNativeSources`), compiles C/C++/CMake JNI shared libraries (`compileGenericUiJniLibraries`) for 16KB-aligned Android ABIs and JVM host test/Swing JAR bundling, configures Kotlin/Native `cinterops` and `nativeLibraries`, and registers pure-JVM release packaging tasks (`packageWindowsX64Msi`, `packageMacArm64Dmg`, `packageLinuxGtkX64Deb`, `packageLinuxGtkX64Rpm`, `packageLinuxGtkX64AppImage`, `packageLinuxGtkX64Flatpak`, `packageAll`, etc. — see [**`docs/packaging.md`**](./packaging.md)).

---

## 2. Full `genericui { ... }` DSL Reference

```kotlin
import com.nexustools.genericui.plugin.OsArchClassifier

plugins {
    id("com.nexustools.genericui")
}

genericui {
    // 1. Application Identity & Metadata
    app {
        id = "com.example.studio"
        name = "GenericUI Studio"
        version = "1.0.0"
        vendor = "NexusTools"
        description = "Cross-platform creative studio built on a single commonMain"
        packageName = "com.example.studio"
    }

    // 2. Top-Level Window Defaults (inherited by variant scopes unless overridden)
    window {
        title = "GenericUI Studio"
        width = 1440
        height = 900
        minWidth = 960
        minHeight = 600
        resizable = true
        alwaysOnTop = false          // Pin floating utility/HUD windows above regular windows
        aspectRatio(16, 9)           // Client-viewport aspect ratio lock (WindowState.NORMAL only; unconstrained when maximized/fullscreen)
        // Or double form: aspectRatio = 16.0 / 9.0
        icon = "src/commonMain/resources/drawable/icon_app.svg"
    }

    // 3. Target-Specific & Apple Icon Overrides (auto-wrapped in white squircle/full-bleed tile when omitted)
    appleIcon("src/commonMain/resources/drawable/icon_apple.svg")
    // Or configure explicitly per Apple OS:
    // macIcon("src/commonMain/resources/drawable/icon_macos.svg")      // alias: macosIcon(...)
    // iosIcon("src/commonMain/resources/drawable/icon_iphone.svg")
    // ipadosIcon("src/commonMain/resources/drawable/icon_ipad.svg")    // alias: ipadIcon(...)

    theme {
        mode = "auto"               // "auto" (default, ThemeMode.AUTO), "dark", or "light"
        primaryColor = "#2563EB"
        secondaryColor = "#64748B"
        accentColor = "#4F46E5"
        successColor = "#16A34A"
        dangerColor = "#DC2626"
        warningColor = "#F59E0B"
        infoColor = "#0EA5E9"
        backgroundColor = "#F8FAFC"
        surfaceColor = "#FFFFFF"
        textPrimaryColor = "#0F172A"
        textSecondaryColor = "#475569"
        borderColor = "#CBD5E1"
        light { backgroundColor = "#F8FAFC" }
        dark { backgroundColor = "#0F172A"; surfaceColor = "#1E293B" }
        styleSheet = "styles/main.scss"
    }

    // 3b. Application-Wide Default HTTP Cache (`GenericUiHttpClient` backed by `knode:extensions:fetchcache`)
    httpCache {
        enabled = true
        subdirectory = "http"
        maxTotalBytes = 64L * 1024L * 1024L
        maxEntryBytes = 8L * 1024L * 1024L
        maxEntries = 2048
        heuristicFreshnessPercent = 10
        maxHeuristicFreshnessSeconds = 604_800L
        staleWhileRevalidate = true
        staleIfError = true
        header("X-Client", "GenericUI-Studio")
    }

    // 4. Target Platform Backends (10 targets)
    backends {
        all() // Enables windows, macos, gtk, kde, swing, curses, android, ios, ipados, and web (wasmJs + js)
        // Or: allExceptSwing(), allDesktop(), allDesktopExceptSwing(), allMobile()
        curses {
            enabled = true
            enableJvm = true
            enableLinuxX64 = true
            enableLinuxArm64 = true
            enableMacosArm64 = true
            enableMingwX64 = true
        }
        swing {
            enabled = true
            useLwjglGL = true
            useVulkan = true
            lwjglVersion = "3.4.3"
            targetClassifiers.add(OsArchClassifier.WINDOWS_X64)
            targetClassifiers.add(OsArchClassifier.LINUX_X64)
            targetClassifiers.add(OsArchClassifier.MACOS_ARM64)
        }
    }

    // 5. First-Party Extension Modules (28 Extensions + 17 :dsl + 4 :alien + 4 :remote Modules)
    extensions {
        gpu()              // :extensions:graphics:gpu (Vulkan primary + OpenGL ES fallback + compute)
        gpuProcess {       // :extensions:graphics:gpuprocess -> gpu + knode:extensions:ipc
            preferHardwareVulkan = true
            allowAngleFallback = true
            allowSoftwareFallback = true
            maxCrashRestarts = 3
        }
        imageProcessing()  // :extensions:graphics:imageprocessing -> gpu
        svg()              // :extensions:graphics:svg (+ :dsl, + :alien, + :remote)
        overlay()          // :extensions:ui:overlay (+ :dsl)
        canvas2d()         // :extensions:graphics:canvas2d -> gpu + imageprocessing + overlay (+ :dsl, :alien, :remote)
        canvas3d()         // :extensions:graphics:canvas3d -> gpu + canvas2d + overlay (+ :dsl, :alien, :remote)
        threeJs()          // :extensions:graphics:threejs -> gpu + canvas3d (+ :dsl)
        box2d {            // :extensions:physics:box2d -> canvas2d + canvas3d (+ :dsl)
            enableVulkan = true
            preferGpuProcess = false
        }
        box3d {            // :extensions:physics:box3d -> threejs + canvas3d (+ :dsl)
            enableVulkan = true
            preferGpuProcess = false
        }
        gamepad()          // :extensions:game:gamepad (core API only)
        engine()           // :extensions:game:engine -> gamepad (+ :dsl)
        engine2d()         // :extensions:game:engine2d -> engine + canvas2d + box2d (+ :dsl)
        engine3d()         // :extensions:game:engine3d -> engine + canvas3d + threejs + box3d (+ :dsl)
        media()            // :extensions:media:media -> overlay + schema (+ :dsl, :alien, :remote)
        mediaControls()    // :extensions:media:mediacontrols (core API only)
        schema()           // :extensions:data:schema (+ :dsl) — @SchemaData descriptor codegen
        ipc()              // knode:extensions:ipc (Desktop + Android ONLY; never web/ios/ipados)
        serviceWorker {    // :extensions:system:serviceworker (+ knode:extensions:ipc on Desktop/Android)
            autostart = false
            trayIcon = null // Optional drawable path/name (unwrapped in Mach-O on macOS)
            openWindowOnLaunch = true
            androidForegroundServiceType = "specialUse"
            androidSpecialUseFgsSubtype = "GenericUI background ServiceWorker execution"
        }
        daemonGui {        // :extensions:system:daemongui -> serviceWorker + schema + remote
            daemonId = "studio-daemon"
            daemonDisplayName = "Studio Daemon"
            coBundleDaemon = true
            enableRemoteBridge = true
            enableCursesAttach = true
        }
        webView {          // :extensions:ui:webview (+ :dsl + Desktop -wv subprocess & FetchCache disk cache)
            enableCanvas2D = true
            enableWebGL = true
            enableMedia = true
            enableSvg = true
            enableWebAudio = true
            httpCacheEnabled = true
            httpCacheSubdirectory = "webview-http"
            httpCacheMaxTotalBytes = 512L * 1024L * 1024L
            httpCacheMaxEntryBytes = 64L * 1024L * 1024L
        }
        webViewDevTools {  // :extensions:ui:webviewdevtools -> webView
            defaultDockMode = "RIGHT"
            enableInspectContextMenu = true
        }
        alien()            // :extensions:ui:alien -> canvas2d (+ :dsl + active :alien companions)
        wysiwyg()          // :extensions:ui:wysiwyg (+ :dsl) — pure GenericUI rich/styled editor
        codeEditor()       // :extensions:ui:codeeditor -> wysiwyg (+ :dsl)
        aiChat()           // :extensions:ui:aichat -> :extensions:data:schema + knode:extensions:aitooling + knode:extensions:schema (+ :dsl)
        pip()              // :extensions:ui:pip -> overlay (core API only)
        remote()           // :extensions:ui:remote (+ active :remote companions)
        dsl()              // :extensions:ui:dsl + 17 companion :dsl modules for enabled extensions
    }

    // 5b. Pure-JVM Cross-Platform Release Packaging (zero external CLI packagers; see docs/packaging.md)
    packaging {
        outputDir = "build/release"
        writeChecksums = true
        windows { formats = listOf("msi", "zip"); archs = listOf("x64", "arm64") }
        mac { formats = listOf("dmg"); archs = listOf("arm64") }
        linux { formats = listOf("deb", "rpm", "appimage", "flatpak", "tar.gz"); toolkits = listOf("gtk", "kde") }
    }

    // 6. Hierarchical Variant Overrides (rank 0 -> 6)
    desktopCommon {
        window { width = 1600; height = 960 }
    }
    appleCommon {
        // Shared across macOS, iOS, and iPadOS
        optimization {
            // Optional: override defaults (Release = true, Debug = false)
            // stripSymbols = true
            // deadStrip = true
            // stripDebugData = true
            // pruneUnreferencedResources = true
            // pureUiKitHost = false
            // keepResource("drawable/hero_*")
        }
    }
    ipados {
        window { aspectRatio(16, 9) }
    }
    web {
        window { title = "GenericUI Studio (Web)" }
    }

    // 7. Android-Only Manifest, Service, & Size Optimization Configuration (valid ONLY inside android { ... })
    android {
        manifest {
            minSdk = 24
            compileSdk = 37
            targetSdk = 37
            supportsPictureInPicture = true
            permissions("android.permission.INTERNET")
        }
        services {
            service("com.example.studio.playback.MediaPlaybackService") {
                exported = false
                foregroundServiceType = "mediaPlayback"
            }
        }
        optimization {
            // All nullable booleans default to true in production and false in development
            // minifyEnabled = true
            // shrinkResources = true
            // optimizeAapt2 = true
            // stripDebugData = true
            // pruneUnreferencedResources = true
            convertPngToWebp = true
            // locale("en", "es")
            // density("xhdpi", "xxhdpi")
            // keepResource("drawable/hero_*", "raw/config.json")
            // proguardFile("proguard-rules.pro")
        }
    }

    // 8. Progressive Web App (PWA) & Native GPU/Media Bundling
    application {
        webIcon("src/commonMain/resources/drawable/icon_app.svg")
        webManifest {
            allowInstallAsWebApp = true
            shortName = "Studio"
            display = "standalone"
            backgroundColor = "#0F172A"
        }
    }

    graphics {
        bundleAngleOnWindows = true
        bundleMoltenVkOnApple = true
        bundleShaderc = true
        bundleVlcOnDesktop = true
    }

    styles {
        compileSass = true
        generateWebCss = true
        precompileToKotlin = true
        sourceDir = "src/commonMain/resources/styles"
        globalStyleSheet = "styles/main.scss"
    }

    resources {
        enabled = true
        packageName = "com.example.studio.res"
        translateForAllBackends = true
    }

    testing {
        enabled = true
        visualOnWindows = true     // Override via -PvisualOnWindows=false
        visualWebTests = false     // Override via -PvisualWebTests=true
        enableRawJestTasks = false // D4 dual-tree opt-in: also registers raw jest* + commonJest
        allowLegacyTestSourceSets = true
        forbidLegacyJUnit = true
        enforceAntiCheat = true
        coverage = false
        testTimeoutSeconds = 120L
        perTestTimeoutMs = 15_000L
    }

    // 9. Consumer C / C++ / CMake JNI & Kotlin/Native CInterop Build Configuration
    jni {
        jniLibsDirs("src/androidMain/jniLibs")
        library("my_native") {
            sourceArchive("https://example.org/native-src.tar.gz", sha256 = "...")
            archiveSources("src/*.c")
            sources("src/native/cpp")
            archiveIncludeDirs("include")
            includeDirs("src/native/include")
            defines("FEATURE_FAST=1")
            cFlags("-O3")
            cppFlags("-O3")
            linkerFlags("-lm")
            androidLinkLibraries("log", "android")
            hostLinkLibraries()
            abis("arm64-v8a", "armeabi-v7a", "x86_64", "x86")
            minApiLevel = 24
            pageSize16Kb = true
            generateJniHeaders = true
            buildHostLibraryForTests = true
            bundleInSwingJar = true
            buildAndroidLibraries = true
        }
        cmake("external_codec") {
            listsFile("src/native/CMakeLists.txt")
            arguments("-DBUILD_SHARED_LIBS=ON")
            targets("external_codec")
            pageSize16Kb = true
            buildType = "Release"
        }
    }

    cinterops {
        create("my_c_api") {
            defFile("src/native/my_c_api.def")
            packageName("com.example.studio.native")
            headers("my_c_api.h")
            includeDirs("src/native/include")
            compilerOpts("-DFOO=1")
            linkerOpts("-lmy_c_api")
            extraOpts()
        }
    }

    nativeLibraries {
        link("my_c_api", "-lz")
        libraryDirs("src/native/prebuilt")
        linkerOpts()
    }
}
```

---

## 3. Variant Scope Resolution Chain (`GenericUiVariantScope`, `0 → 6`)

Every variant block configures a [`GenericUiVariantConfig`](../gradle-plugin/src/main/kotlin/com/nexustools/genericui/plugin/GenericUiVariantConfig.kt) (`window { ... }`, `theme { ... }`, `icon`, `title`, `themeColor`, `extensionOverrides`). [`GenericUiVariantResolver`](../gradle-plugin/src/main/kotlin/com/nexustools/genericui/plugin/GenericUiVariantResolver.kt) merges settings from least specific (`common`) to most specific (concrete target):

| Target Backend | Variant Config Resolution Order (Rightmost Wins) |
| :--- | :--- |
| **`windows`** | `common` $\rightarrow$ `systemCommon` $\rightarrow$ `desktopCommon` $\rightarrow$ `nativeDesktopCommon` $\rightarrow$ `windows` |
| **`macos`** | `common` $\rightarrow$ `systemCommon` $\rightarrow$ `appleCommon` $\rightarrow$ `desktopCommon` $\rightarrow$ `nativeDesktopCommon` $\rightarrow$ `macos` |
| **`gtk`** | `common` $\rightarrow$ `systemCommon` $\rightarrow$ `desktopCommon` $\rightarrow$ `nativeDesktopCommon` $\rightarrow$ `linuxCommon` $\rightarrow$ `gtk` |
| **`kde`** | `common` $\rightarrow$ `systemCommon` $\rightarrow$ `desktopCommon` $\rightarrow$ `nativeDesktopCommon` $\rightarrow$ `linuxCommon` $\rightarrow$ `kde` |
| **`swing`** | `common` $\rightarrow$ `systemCommon` $\rightarrow$ `jvmCommon` $\rightarrow$ `desktopCommon` $\rightarrow$ `swing` |
| **`curses`** | `common` $\rightarrow$ `systemCommon` $\rightarrow$ `curses` |
| **`android`** | `common` $\rightarrow$ `systemCommon` $\rightarrow$ `jvmCommon` $\rightarrow$ `mobileCommon` $\rightarrow$ `android` |
| **`ios`** | `common` $\rightarrow$ `systemCommon` $\rightarrow$ `appleCommon` $\rightarrow$ `mobileCommon` $\rightarrow$ `iosCommon` $\rightarrow$ `ios` |
| **`ipados`** | `common` $\rightarrow$ `systemCommon` $\rightarrow$ `appleCommon` $\rightarrow$ `mobileCommon` $\rightarrow$ `iosCommon` $\rightarrow$ `ipados` |
| **`web`** | `common` $\rightarrow$ `web` |

### 3.1 Mobile `optimization { ... }` DSL (`android` & Apple Targets)

`genericui { android { optimization { ... } } }` (`GenericUiAndroidOptimizationConfig`, with optional `variant("development" | "production") { optimization { ... } }`) and `genericui { {appleCommon,iosCommon,ios,ipados,macos} { optimization { ... } } }` (`GenericUiAppleOptimizationConfig`, resolved along `appleCommon -> iosCommon -> {ios,ipados}`) share the same dev-vs-production policy: **all nullable boolean optimization flags default to `true` in production (`release`/`Release`) builds and `false` in development (`debug`/`Debug`) builds**.

| Scope | Option | Default (`Dev` / `Prod`) | Behavior |
| :--- | :--- | :--- | :--- |
| **`android`** | `minifyEnabled: Boolean?` | `false` / `true` | Runs R8 full mode (`-allowaccessmodification`, `-repackageclasses ''`), writes `android-r8-mapping-<variant>.txt`. |
| **`android`** | `shrinkResources: Boolean?` | `false` / `true` | Enables R8/AAPT resource shrinking passes. |
| **`android`** | `optimizeAapt2: Boolean?` | `false` / `true` | Runs `aapt2 optimize` after resource pruning/re-linking. |
| **`android`** | `stripDebugData: Boolean?` | `false` / `true` | Strips JVM debug attributes (`SourceFile`/`LineNumberTable`/`LocalVariableTable`) and `.so` debug info in production; kept in dev. |
| **`android`** | `pruneUnreferencedResources: Boolean?` | `false` / `true` | Runs `GenericUiAndroidResourcePruner` (`R.` reachability + `android-resource-usage*.txt`). |
| **`android`** | `convertPngToWebp: Boolean` | `true` | Converts eligible PNG resources to WebP during APK packaging. |
| **`android`** | `locale(...)` / `density(...)` / `keepResource(...)` / `proguardFile(...)` | empty | Filters retained locales/densities (`locales`, `targetDensities`), preserves dynamically referenced assets (`keepResources`), and appends custom ProGuard/R8 rules. |
| **`apple`** | `stripSymbols: Boolean?` | `false` / `true` | Enables `STRIP_STYLE = all`, `STRIP_SWIFT_SYMBOLS = YES`, `DEPLOYMENT_POSTPROCESSING = YES`. |
| **`apple`** | `deadStrip: Boolean?` | `false` / `true` | Enables `-Wl,-dead_strip`, `-Wl,-dead_strip_dylibs`, `DEAD_CODE_STRIPPING = YES`, and `LLVM_LTO = YES_THIN`. |
| **`apple`** | `stripDebugData: Boolean?` | `false` / `true` | Sets `DEBUG_INFORMATION_FORMAT = dwarf-with-dsym` (external `.dSYM` outside `.app`) and `SWIFT_REFLECTION_METADATA_LEVEL = none` in Release (dev keeps `dwarf`). |
| **`apple`** | `pruneUnreferencedResources: Boolean?` | `false` / `true` | Runs `GenericUiIosResourcePruner` on `genericui-linkmap.txt` and emits `{ios,ipados}-resource-usage.txt`. |
| **`apple`** | `keepResource(...)` | empty | Preserves matching resource globs (`"drawable/hero_*"`, `"raw/config.json"`) during linkmap pruning. |
| **`apple`** | `pureUiKitHost: Boolean` | `false` | Emits a pure UIKit/ObjC app delegate shell instead of SwiftUI `App` scaffolding in generated Xcode wrappers. |

---

## 4. Apple Icon Pipeline & Chrome-Style Squircle Auto-Wrapping

GenericUI models native Apple icon guidelines out of the box without forcing developers to maintain separate macOS squircle or iOS full-bleed PNG artwork unless desired:

### 4.1 Explicit Override Resolution Precedence (`GenericUiVariantResolver.resolveEffectiveIconAndExplicitFlag`)
For each Apple target (`macos`, `ios`, `ipados`), the plugin resolves icons in order and tracks `appleIconExplicitlyProvided: Boolean`:
1. **Target-specific icon** (`macIcon`/`macosIcon`/`macos { icon(...) }`, `iosIcon`/`ios { icon(...) }`, `ipadosIcon`/`ipadIcon`/`ipados { icon(...) }`) $\rightarrow$ `appleIconExplicitlyProvided = true`
2. **`iosCommon` variant icon** (for `ios` / `ipados`) $\rightarrow$ `appleIconExplicitlyProvided = true`
3. **Shared Apple icon** (`appleIcon(...)`, `apple { icon = ... }`, `appleCommon { icon(...) }`, or `icons(apple = ...)`) $\rightarrow$ `appleIconExplicitlyProvided = true`
4. **Generic/default fallback** (`window { icon }`, `application { icon }`, or GenericUI default icon) $\rightarrow$ `appleIconExplicitlyProvided = false`

### 4.2 Automatic Build-Time & Runtime Chrome-Style White Tile Wrapping
When **`appleIconExplicitlyProvided == false`**, GenericUI automatically wraps the artwork inside a clean Chrome-style white Apple icon tile instead of rendering raw transparent or oddly shaped icons:
- **Build-Time ([`GenericUiAppleIconTileComposer`](../gradle-plugin/src/main/kotlin/com/nexustools/genericui/plugin/GenericUiAppleIconTileComposer.kt))**:
  - **macOS (`fullBleedSquare = false`)**: Renders the artwork (`DEFAULT_ARTWORK_SCALE = 0.74f` inside the tile) onto a centered white continuous macOS superellipse squircle (exponent `4.6`, corner ratio `0.2237`, tile fraction `0.808` canvas, vertical offset `0.492`) with soft downward drop shadow and hairline rim inside `.icns` / app resources (`GenericUiDesktopResourceTask`).
  - **iOS & iPadOS (`fullBleedSquare = true`)**: Renders the artwork centered onto an opaque solid white `1024×1024` full-bleed square canvas (`Assets.xcassets/AppIcon.appiconset` in `GenericUiGenerateIosAppTask`) ready for Apple's App Store mask.
- **Runtime macOS Dock Icon ([`AppleIconTileComposer`](../common/src/commonMain/kotlin/com/nexustools/genericui/image/AppleIconTileComposer.kt) + [`MacosNativeWindowHost`](../desktop/src/macosMain/kotlin/com/nexustools/genericui/macos/MacosNativeWindowHost.kt))**:
  - When macOS sets the `NSApplication` Dock icon at runtime via `window.setIcon(...)` or descriptor metadata and `!GenericUI.appleIconExplicitlyProvided`, `MacosNativeWindowHost.composeRuntimeDockIconBuffer` checks `!MacosNativeWindowHost.isAlreadyWrappedAppleSquircleIcon(...)` before calling `AppleIconTileComposer.composeRgba` / `composeImageBuffer` to wrap the live icon in the matching Chrome-style white squircle automatically!
  - Conversely, macOS menu-bar tray icons (`tray_icon_png` / `tray_icon_svg`, and `macos_tray_icon_png` / `macos_tray_icon_svg` from `macosTrayIcon` / `silhouetteIcon`) are staged unwrapped (`wrapInAppleTile = false`) directly inside the signed Mach-O binary (`MacosSystemTrayNativeImpl`).
  - Setting any explicit Apple icon (`appleIcon(...)`, `macIcon(...)`, `iosIcon(...)`, `ipadosIcon(...)`, `apple { icon = ... }`, `mac { icon = ... }`, etc.) marks `appleIconExplicitlyProvided = true` and bypasses auto-wrapping so custom Apple-designed icons render verbatim.

### 4.3 Shared Monochrome Silhouette (`silhouetteIcon`)
Configure `silhouetteIcon = "..."` inside `genericui { ... }`, `application { ... }`, `desktop { ... }`, `resources { ... }`, `window { ... }`, or per-variant scopes (`common`, `desktopCommon`, `macos`, `mobileCommon`, `android`)—or via `icons(..., silhouette = "...")`—to declare one monochrome template asset reused across platforms:
- **macOS System Tray & Service Worker**: Feeds `macosTrayIconPath` and auto-wires `serviceWorker.macosTrayIcon` / `daemonGui.macosTrayIcon` when not explicitly overridden (`putIfAbsent`), embedding `macos_tray_icon_svg` + `macos_tray_icon_png` into Mach-O / desktop resources so `MacosSystemTrayNativeImpl` and `SwingSystemTrayImpl` (macOS hosts) render it directly with `NSImage.isTemplate = true` (skipping luminance binarization).
- **Android 13+ Adaptive `<monochrome>` Layer**: Automatically enables `android.launcherIcon.monochrome = true` whenever `silhouetteIcon` (resolving for `android`) or `android.launcherIcon.monochromeSource` is set (even if `monochrome = false` was set). Precedence is `android.launcherIcon.monochromeSource` (`0%` inset) $\rightarrow$ `silhouetteIcon` (`foregroundInsetPercent` safe-zone scaling) $\rightarrow$ auto-derived outline from `icon`/`source`, preserved through `GenericUiAndroidResourcePruner`.

### 4.4 Android Adaptive & Legacy Launcher Icon Safe-Zone Inset Defaults
GenericUI tracks `androidIconExplicitlyProvided: Boolean` (`true` when `android.launcherIcon.source`, `android { icon(...) }`, or `android { window { icon = ... } }` is set; `false` when falling back to shared `application.icon`, `window.icon`, or the default icon) and `foregroundInsetPercentExplicitlySet` on `GenericUiAndroidLauncherIconConfig`:
- **Shared fallback icon (`isSharedFallbackIcon == true`)**: Defaults `drawable/ic_launcher_foreground.xml` and shared/auto-derived `drawable/ic_launcher_monochrome.*` to **`27%` (`DEFAULT_SHARED_FOREGROUND_INSET_PERCENT = 27`, `scale = 0.46`)** so non-adaptive artwork sits cleanly inside the `66dp` Android adaptive safe zone without clipping, and maps that `108dp` safe zone proportionally onto `48dp` legacy `mipmap-*/ic_launcher*.png` badges (`92%` visible shape $\rightarrow$ **`18%`** inset).
- **Explicit Android icon (`android.launcherIcon.source`, `android { icon(...) }`, or `android { window { icon = ... } }`)**: Defaults to **`16%` (`DEFAULT_FOREGROUND_INSET_PERCENT = 16`, `scale = 0.68`)** for both adaptive layers and legacy `mipmap` PNGs.
- **Explicit `android.launcherIcon.foregroundInsetPercent`**: Always overrides both defaults and is applied verbatim to adaptive foreground, shared/auto-derived monochrome, and legacy `mipmap` PNGs (explicit `android.launcherIcon.monochromeSource` remains at `0%` inset).

---

## 5. Registered Gradle Tasks

| Task Name | Implementation Class | Description |
| :--- | :--- | :--- |
| `genericuiValidateApp` | `GenericUiValidateAppTask` | Validates `@MainAppFragment` and `@AppFragment` classes across all enabled targets, verifies `AppTarget` specificity, and runs `GenericUiExtensionContributor.validate(...)`. |
| `generateGenericUiSchemas`<br/>`generateGenericUiServiceWorkerCodecs`<br/>`generateGenericUiBinaryCodecs` | `GenericUiGenerateSchemaSourcesTask`<br/>`GenericUiGenerateServiceWorkerCodecsTask`<br/>`GenericUiGenerateBinaryCodecsTask` | Generates `<ClassName>SchemaDescriptor.kt` + `GeneratedSchemaRegistrar.kt` (`@SchemaData`), validates `@MainServiceWorker` + emits `<Msg>ServiceWorkerCodec.kt` + `GeneratedServiceWorkerCodecRegistrar.kt` (`@ServiceWorkerMessage`), and generates reflection-free `knode:extensions:binarycodecs` serializers (`@BinarySerializable`). |
| `generateGenericUiLaunchers` | `GenericUiGenerateLaunchersTask` | Generates `GenericUiAppDescriptor`, backend launchers, SPI `generatedLauncherSources`, extension wiring, and visual test runners. |
| `compileGenericUiResources` | `GenericUiResourceCompilerTask` | Generates isolated `R.kt`/`RC.kt`/`Resource.kt`/`GeneratedResourceRegistry.kt` (supporting `treeShakableRegistry` when mobile resource pruning is enabled), embeds prefix-free `nativeResourceKey` tables (`GenericUiNativeResourceEmbedder`), translates Tier 1/2/3 assets, compiles Android theme XMLs, and synthesizes Windows `.cur` cursors. |
| `compileGenericUiSass` | `GenericUiSassCompileTask` | Compiles consumer `.scss`/`.sass` stylesheets and extracts raw upstream `theme.scss` templates from prebuilt `:common` and extension artifacts (`META-INF/genericui/themes/<scopeId>.scss` & `META-INF/genericui/module-resources/<scopeId>.json`, never pre-baked into library artifacts), substituting the consumer app's `genericui { theme { ... } }` SCSS variables (`$primary`, `$accent`, `$surface`, `rgba($accent, ...)`) to emit minified/sourcemapped `.css` / `gui/genericui-theme.css` on `:web` (development emits `.css.map`, production minifies; non-Web `@` directives stripped and `@web`/`@browser` unwrapped; zero Kotlin stylesheet code on Web) and native Kotlin [`BlinkStyleSheet`](../system/src/commonMain/kotlin/com/nexustools/genericui/system/style/BlinkStyleSheet.kt) / `GenericUiGeneratedThemeStyleSheet` objects (with build-time parsed selectors/properties, `BackendStyleMask` bitmasks, zero duplicate declaration maps, and zero raw `.scss`/`.sass` storage) across `:system`. See [**`docs/scss-and-styling.md`**](./scss-and-styling.md). |
| `prepareGenericUiDesktopResources` | `GenericUiDesktopResourceTask` | Stages desktop icons/manifests and wraps non-explicit macOS app/Dock icons using `GenericUiAppleIconTileComposer` while preserving unwrapped Mach-O tray icons. |
| `compileGenericUiWindowsResources` | `GenericUiCompileWindowsResourcesTask` | Generates Win32 `.rc`/headers, compiles `.res` via `windres`, and links into the Windows `.exe`. |
| `generateGenericUiAndroidActivities`<br/>`generateGenericUiAndroidManifest` | `GenericUiGenerateAndroidActivitiesTask`<br/>`GenericUiGenerateAndroidManifestTask` | Generates 1:1 `<FragmentName>Activity` classes and `AndroidManifest.xml` (merging SPI `<service>`/`<receiver>`/`<provider>`/`<uses-permission>`/`Activity` hooks). |
| `generateGenericUiIosApp`<br/>`generateGenericUiIpadosApp` | `GenericUiGenerateIosAppTask` | Generates iPhone (`UIDeviceFamily = 1`) and iPad (`UIDeviceFamily = 2`) Xcode wrapper projects, `Info.plist` (merging SPI entries), Swift/UIKit host (`pureUiKitHost` optional), `AppIcon.appiconset`, Release `-Wl,-dead_strip` / `STRIP_STYLE = all` / `dwarf-with-dsym` / `-Osize` / `LLVM_LTO = YES_THIN` settings, and `GenericUiIosResourcePruner` linkmap asset pruning (`{ios,ipados}-resource-usage.txt`). |
| `fetchGenericUiNativeSources`<br/>`compileGenericUiJniLibraries` | `GenericUiFetchNativeSourceArchiveTask`<br/>`GenericUiCompileJniTask` | Downloads verified native source archives and compiles consumer C/C++/CMake JNI shared libraries (`-Wl,-z,max-page-size=16384`, zero-NDK Konan LLVM + `target-sysroot-1-android_ndk` fallback, host test `.so`/`.dylib`/`.dll`, Swing JAR manifest). |
| `bundleGenericUiAngle`<br/>`bundleGenericUiVulkan`<br/>`bundleGenericUiVlc` | `AngleNativeBundleTask`<br/>`VulkanNativeBundleTask`<br/>`VlcNativeBundleTask` | Stages opt-in ANGLE, Vulkan/MoltenVK/Shaderc, and Desktop VLC native library artifacts when enabled. |
| `buildGenericUiSharedLibsFor*` | `GenericUiBuildNativeSharedLibsTask`, `GenericUiKonanCompilerShim`, & `WindowsCoffObjectPartitioner` | Compiles core (`genericui`), native desktop backends (`genericui-{macos,windows,gtk,kde}`), `njs`, enabled extensions/DSL/Alien modules (`genericui-ext-*`), and `genericui-tests` as dynamic shared libraries (`PROGRAM` links only), partitioning MinGW COFF objects when exports exceed 65,535. |
| `packageGenericUiWebDistribution`<br/>`packageGenericUiWebJsTestDistribution` / `packageGenericUiWebWasmJsTestDistribution`<br/>`packageGenericUiSwingDevelopmentJar` / `ProductionJar`<br/>`packageGenericUiAndroid*Apk` | `GenericUiWebDistributionTask`<br/>`GenericUiPackageSwingJarTask`<br/>`GenericUiPackageAndroidApkTask` | Packages separated Web Wasm (`wasm/`) / JS (`js/`) / test (`test-wasm/`, `test-js/`, `test-harness.html`) / minified or sourcemapped CSS / `loader.js` / web-root `./serviceworker.js`, Swing fat JARs, and 16KB-aligned Android APKs (`zipalign -f -P 16 4`, plus production R8 full mode, `GenericUiAndroidResourcePruner`, `aapt2 optimize`, WebP conversion, level-9 ZIP, and external `android-r8-mapping-*.txt`). |
| `jestElectricRunner(Platform)(Arch)?`<br/>`jestElectricRunner`<br/>`jestElectricRunnerCoverageReport`<br/>`jestElectricRunnerCoverageReportMerged`<br/>`verifyGenericUiJestOnlyTests` | `GenericUiJestRunnerConfigurator`<br/>`KJestExecTask`<br/>`GenericUiSwingWebViewTestTask` | Unified `knode:jest` (`JestElectricRunner`) verification tasks from `src/commonJestElectricRunner/kotlin` & `src/<target>JestElectricRunner/kotlin` (plus optional D4 dual-tree `enableRawJestTasks = true` for raw `jest*` / `commonJest`) across all 10 UI backends (`Swing`, `WindowsX64`, `Macos{Arm64,X64}`, `Linux{Gtk,Kde}{X64,Arm64}`, `Curses*`, `Android` via Robolectric `4.18.1` + SDK `37` `RoboElectricBootstrapMain`, `Ios*`, `Ipados*`, `WebJs` & `WebWasmJs` via `:tests:web-runner` `SwingWebViewTestRunnerMain`), JaCoCo `0.8.16` + V8/CDP LCOV (`-PkjestCoverage=true`) & optional LLVM LCOV (`-PkjestNativeCoverage=true`), JUnit XML output (`build/test-results/<taskName>/`), and policy verification forbidding `kotlin.test` / `org.junit` / `org.robolectric.*` / direct `RoboElectricRunner`. |
| `development*` / `production*`<br/>(`Windows`, `Mac`/`Macos`, `LinuxGtk`, `LinuxKde`, `Swing`, `CursesJvm`, `CursesLinuxX64`, `CursesMacosArm64`, `CursesMingwX64`, `Android`, `Ios`, `Ipados`, `Web`) | `GenericUiMultiplatformConfigurator` | Per-target lifecycle development & production tasks (including `SecondaryDesktopExecutableContribution` binaries and `-gtk`/`-kde` compilation variants via `registerBuildTargetTasks`). |
| `package*` (`packageWindowsX64Msi`, `packageMacArm64Dmg`, `packageLinuxGtkX64Deb`, `packageLinuxGtkX64Rpm`, `packageLinuxGtkX64AppImage`, `packageLinuxGtkX64Flatpak`, `packageAll`, `packageDevelopment*`) | `GenericUiPackageReleaseTask` | Pure-JVM release packager emitting `.msi`, `.dmg`, `.deb`, `.rpm`, `.AppImage`, `.flatpak`, `.tar.gz`, `.zip`, `SHA256SUMS.txt`, and `release-manifest.json` (see [**`docs/packaging.md`**](./packaging.md)). |
| `printGenericUiConfig` | `GenericUiGradlePlugin` | Prints resolved backends, extensions, Maven coordinates, and pipeline config. |

---

## 6. Native Desktop Shared Library Linking & Staging

On native desktop targets (`macosArm64`, `linuxX64`, `linuxArm64`, `mingwX64`), executable and test binaries link GenericUI core, the active backend, and used extensions as dynamic shared libraries cached under `~/.gradle/caches/genericui-native-shared/`, while consumer app/test code compiles directly into the executable. **JVM Swing, Mobile (`Android`, `iOS`, `iPadOS`), and Web (`wasmJs` / `js`) remain integrated into their application packages as before.**

| Target Platform | Shared Library Names | Distribution Staging Layout |
| :--- | :--- | :--- |
| **macOS (`macosArm64`)** | `libgenericui.dylib` (`stdlib` + coroutines/atomicfu + `:common` + `:system` + `:apple`), `libgenericui-macos.dylib`, `libgenericui-ext-<ext>.dylib` (+ `-dsl`), `libnjs.dylib`, `libgenericui-tests.dylib` | `<AppName>.app/Contents/Frameworks/` (`-rpath @executable_path/../Frameworks`; zero `libgenericui*.dylib` in `Contents/MacOS/` and zero loose `.dylib`/`.kexe`/`.dSYM` files in `dist/mac/<mode>/`). |
| **Linux GTK4 (`linuxX64`, `linuxArm64`)** | `libgenericui.so`, `libgenericui-gtk.so`, `libgenericui-ext-<ext>.so` (+ `-dsl`), `libnjs.so`, `libgenericui-tests.so` | Flat alongside the executable in `dist/linux-gtk/<arch>/<mode>/` (`-Wl,-rpath,$ORIGIN`); per-file object partitioning guarantees `0` KDE/Qt symbols in `libgenericui-gtk.so`. |
| **Linux KDE (`linuxX64`, `linuxArm64`)** | `libgenericui.so`, `libgenericui-kde.so`, `libgenericui-ext-<ext>.so` (+ `-dsl`), `libnjs.so`, `libgenericui-tests.so` | Flat alongside the executable in `dist/linux-kde/<arch>/<mode>/` (`-Wl,-rpath,$ORIGIN`); per-file object partitioning guarantees `0` GTK symbols in `libgenericui-kde.so`. |
| **Windows (`mingwX64`)** | `genericui.dll`, `genericui-windows.dll`, `genericui-ext-<ext>.dll` (+ `-dsl`), `njs.dll`, `genericui-tests.dll` *(no `lib` prefix)* | Flat alongside `<app>.exe` in `dist/windows/x64/<mode>/` (zero `*.dll.a` import libraries staged). |

> **Linux `TEST` binaries:** Linux application distributions always link strictly `libgenericui-gtk.so` or `libgenericui-kde.so`. When a Linux project enables both GTK and KDE backends simultaneously, its single Linux `TEST` binary (`build/bin/<target>/debugTest/`) links `libgenericui-linux.so` alongside `libgenericui-tests.so` so both generated test bootstraps (`gtkTest` and `kdeTest`) can run in the same test suite; single-backend Linux test binaries link `libgenericui-gtk.so` or `libgenericui-kde.so` with matching per-file partitioned `libgenericui-tests.so`. On Windows MinGW (`mingwX64`), `WindowsCoffObjectPartitioner` splits COFF object sets into linked partition DLLs automatically when exported symbols exceed the 65,535 PE export table limit (`GenericUiKonanCompilerShim` hooks `CachedLibraries$Companion`).

---

## 7. Extension Contributor SPI (`gradle-plugin/.../spi/`)

First-party (`PipExtensionContributor`, `SchemaExtensionContributor`, `ServiceWorkerExtensionContributor`, `DaemonGuiExtensionContributor`, `GpuProcessExtensionContributor`, `RemoteExtensionContributor`, `WebViewExtensionContributor`, `WebViewDevToolsExtensionContributor`, `WysiwygExtensionContributor`, `Box2dExtensionContributor`, `Box3dExtensionContributor`) and third-party Gradle extensions extend codegen, manifests, and packaging cleanly without modifying core `:gradle-plugin` tasks:

- **Discovery (`GenericUiExtensionContributorRegistry`)**: Loads built-in contributors, `java.util.ServiceLoader<GenericUiExtensionContributor>`, and JSON descriptors under `META-INF/genericui/extensions/*.json` (`custom(...)` / `option(...)`).
- **Lifecycle & Hooks (`GenericUiExtensionContributor`)**:
  - `annotationScanSpecs` (`ExtensionAnnotationScanSpec`) & `validate(ExtensionBuildContext, List<GenericUiDiscoveredSymbol>)`: Declares annotations to scan (`@SchemaData`, `@MainServiceWorker`, `@ServiceWorkerMessage`, `@BinarySerializable`) and validates consumer code cleanly with `GradleException`.
  - `providerInstallerCalls(...)` & `generatedLauncherSources(...)`: Registers extension hooks (`ApplicationLifecycleExtensionHook` on `GenericUiExtensionRegistry`) and extension runtime properties (such as `webview.desktop.workerBinaryBaseName`, `webview.swing.workerMainClass`, `webview.capability.*`, `gpuprocess.desktop.binaryBaseName`, `box2d.enableVulkan`, `box3d.enableVulkan`) in generated launchers (on iOS/iPadOS, `ServiceWorkerExtensionContributor` emits only codec registration and does not instantiate `@MainServiceWorker`, keeping `ServiceWorkerExtension.isSupported == false` honestly without simulation).
  - `contributeAndroid(...)` $\rightarrow$ `AndroidExtensionContribution`: Contributes Android `<service>`, `<receiver>` (`BOOT_COMPLETED`), `<provider>`, `<uses-permission>`, `<meta-data>`, and `GenericUiFragmentActivity` lifecycle hooks.
  - `contributeDesktop(...)` $\rightarrow$ `DesktopExtensionContribution`: Contributes `SecondaryDesktopExecutableContribution` executables (staged as `serviceworker.exe`, `${baseName}-gpu.exe`, `${baseName}-wv.exe`, macOS helpers, Linux binaries with `-gtk`/`-kde` compilation variants via `GenericUiMultiplatformConfigurator.registerBuildTargetTasks`, and Swing main classes `GeneratedSwingServiceWorkerMain` / `GeneratedSwingGpuProcessMain` / `GeneratedSwingWebViewWorkerMain`), `DesktopAutostartContribution`, and `macosInfoPlistEntries`.
  - `contributeAppleMobile(...)` $\rightarrow$ `AppleMobileExtensionContribution`: Contributes iOS/iPadOS `Info.plist` entries such as `UIBackgroundModes` (`audio` for `:extensions:ui:pip`).
  - `contributeWebServiceWorker(...)` $\rightarrow$ `WebServiceWorkerContribution`: Contributes `WebSwPluginScript` (`importScripts(...)` inside web-root `./serviceworker.js`), `WebWorkerBinarySpec` (`${resolvedBase}.sw.wasm` + `${resolvedBase}.sw.js`), and offline cache URLs staged by `GenericUiWebDistributionTask`.
  - `contributeThemeScss(...)`: Contributes raw uncompiled `src/commonMain/resources/styles/theme.scss` templates (alongside `META-INF/genericui/themes/<scopeId>.scss` & `META-INF/genericui/module-resources/<scopeId>.json` discovery for `:common` and extensions — never pre-compiled or baked into library `.jar`/`.klib` artifacts), extracted and compiled solely during the consumer app's `compileGenericUiSass` / `GenericUiWebDistributionTask` build against the consumer app's `genericui { theme { ... } }` light/dark SCSS palette variables into `GenericUiGeneratedThemeStyleSheet` (`:system`) and `gui/genericui-theme.css` (`:web`) integrated only into the consumer app.

---

## 8. Consumer Native / JNI / CInterop Build System (`gradle-plugin/.../nativebuild/`)

`genericui { jni { ... }; cinterops { ... }; nativeLibraries { ... } }` (available globally on `GenericUiExtension` and per variant scope on `GenericUiVariantConfig` / `GenericUiAndroidConfig`) automates cross-platform native C/C++/CMake/JNI and K/N CInterop builds:
- **`GenericUiFetchNativeSourceArchiveTask` (`fetchGenericUiNativeSources`)**: Downloads and caches remote `.tar.gz`/`.tgz`/`.zip` native sources with optional SHA-256 verification and leading path component stripping.
- **`GenericUiJniToolchainResolver` & `GenericUiCompileJniTask` (`compileGenericUiJniLibraries`)**: Compiles C/C++ `library(...)` and `cmake(...)` targets for Android ABIs (using configured NDK or zero-NDK Kotlin/Native Konan LLVM + `target-sysroot-1-android_ndk` fallback with `-Wl,-z,max-page-size=16384`) and host JVM/Swing shared libraries (`buildHostLibraryForTests` / `bundleInSwingJar`), injecting `-Djava.library.path` and `PATH`/`DYLD_LIBRARY_PATH`/`LD_LIBRARY_PATH` into `KJestExecTask` JVM runners (`jestJvm`, `jestAndroid`, `jestElectricRunnerSwing`, `jestElectricRunnerCursesJvm`, and `jestElectricRunnerAndroid`).
- **Android 16KB Alignment & Swing Bundling**: `GenericUiPackageAndroidApkTask` stages `src/androidMain/jniLibs`, `jniLibsDirs`, and compiled JNI `.so` files uncompressed on `16384`-byte (`16KB`) boundaries alongside `zipalign -f -P 16 4`; `GenericUiPackageSwingJarTask` bundles host `.dll`/`.dylib`/`.so` binaries into `META-INF/native/<os>-<arch>/` loaded via `:jvm`'s [`JniLibraryLoader`](../jvm/src/jvmSharedMain/kotlin/com/nexustools/genericui/jvm/JniLibraryLoader.kt).
- **`cinterops` & `nativeLibraries`**: Automatically attaches Kotlin/Native `cinterop` `.def` bindings (`defFile`, `packageName`, `headers`, `includeDirs`, `compilerOpts`, `linkerOpts`, `extraOpts`) and native linker flags/library directories to matching desktop and Apple targets.
