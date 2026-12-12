# GenericUI Master Documentation Index

Welcome to the **`GenericUI`** documentation hub. All documentation across the **95-project** root repository (including core modules, categorized extensions, `:tests`, `:tests:web-runner`, `:gradle-plugin`, `:idea-plugin`, and `:tools:alien-parity-harness`, plus composite builds `lib/knode` and `lib/NJS`) and its core, backend, extension, test, and IDE modules is organized by category and cross-referenced.

---

## Category 1 — Core Architecture, Foundations (`:jvm` / `:apple`), Fragments, Windows, Application, & Utilities

| Document | Summary |
| :--- | :--- |
| [**Core Architecture Guide (`architecture.md`)**](architecture.md) | Consolidated 95-project module hierarchy (`:common`, `:system`, `:jvm`, `:apple`, `:desktop`, `:curses`, `:mobile`, `:web`, `:tests`, `:tests:web-runner`, categorized `extensions/{graphics,physics,game,media,data,system,ui}/*`, `:gradle-plugin`, `:idea-plugin`, `:tools:alien-parity-harness`), `lib/knode` integration, zero-stub fail-fast registries, `GenericUiExtensionRegistry` & `GenericUiExtensionContributor` SPI, Deferred Upward `NativeImpl` Resolution, pure retained native desktop widget hierarchies, `TitleCapabilities` single-placement rules, zero-allocation strongly-typed `ComponentStyle` (`CssLength`, `CssOverflow`, `CssProperty` bitmasks + `WebCssStyleTranslator`), system backend style restraints, 10-backend 10-op `backdropFilter`, and 1-Class-Per-File standard. |
| [**Shared JVM Foundation (`jvm.md`)**](jvm.md) | The `:jvm` module (`com.nexustools.genericui:jvm`, `jvmSharedMain` / `jvmSharedTest`) consolidating Swing and Android file I/O (`JvmIoExecutor`), UI dispatchers, NIO/sockets/HTTP/WebSockets, JDBC/SQLite (`JvmDatabaseBase`), preferences, resource resolution, `JniLibraryLoader`, `JvmBackdropCapturePlanner`, and pixel tinting (`JvmControlTintPixelUtil`). |
| [**Shared Apple Foundation (`apple.md`)**](apple.md) | The `:apple` module (`com.nexustools.genericui:apple`, `appleMain` / `appleTest`) consolidating Darwin `AppleStyledSurfaceHelper`, `AppleBackdropFilterController`, `Foundation`, `CoreFoundation`, `Security` TLS SNI, `Network`, `ImageIO`, `CoreGraphics` SVG rasterization (`AppleSvgCoreGraphicsRasterizer`), `UniformTypeIdentifiers`, `UserNotifications`, and `libsqlite3` across macOS, iOS, and iPadOS. |
| [**Hybrid Responsive Layouts & Fragment Helpers (`layouts-and-helpers.md`)**](layouts-and-helpers.md) | 7 Hybrid Responsive Layout Components & Fragment Helpers (`HybridColumnLayout`/`HybridColumnFragment`, `DockWorkspace`/`DockWorkspaceFragment` with compact mobile edge drawers, `AdaptiveNavigationScaffold`, `ResponsiveMasterDetailLayout`, `HybridSplitNavigationLayout`, `CollapsibleBottomDockLayout`, `ResponsiveBentoGridLayout`), `FlexWrap.WRAP`, `MdiContainer.tileWindows`, `Table.setColumnWeights`, `LazyGrid.minColumnWidthPx`, and `:extensions:ui:dsl` builders ([`layouts-and-hybrid-ui.md`](layouts-and-hybrid-ui.md)). |
| [**Fragments, Windows (`alwaysOnTop` & `aspectRatio`), & Navigation (`fragments-and-windows.md`)**](fragments-and-windows.md) | `@MainAppFragment` & `@AppFragment`, `AppTarget` specificity resolution (`6 -> 0`), `FragmentBundle` CLI args on system targets, `IFragment`, `IWindow.isAlwaysOnTop`/`setAlwaysOnTop` & `PanelWindow` defaults, windowed client-viewport `aspectRatio` locking (`WindowAspectRatioHelper`, unconstrained when maximized/fullscreen), `TitleCapabilities`, `TabbedFragment`, `launchFragment`, 1:1 Android `AppCompatActivity` generation, `FragmentHostFragment` (incl. hosting `RemoteFragment` for automatic main-window control), and Web `#hash` + `window.history.state`. |
| [**Application, `ThemeConfig`, & `BackendTarget` Guide (`application.md`)**](application.md) | Zero-boilerplate `@MainAppFragment` bootstrapping, optional `@AppApplication`, `ThemeMode.AUTO` (default) / `DARK` / `LIGHT`, unified `ThemeConfig` & `ThemeColorSet`, `app.getPreferenceStore()`, `GenericUiExtensionRegistry` lifecycle hooks, `BackendTarget` enum & multi-target group checks across all 10 backends (`Curses`, `IPadOS`, `isTerminal`, `isApple`, `isIosFamily`, `isSystem`, etc.), `GenericUI.appleIconExplicitlyProvided`, and `IApplication` capabilities. |
| [**Resource System Guide (`resources.md`)**](resources.md) | Three-tier resource packaging & module-scoped `R`/`RC`/`Resource`/`GeneratedResourceRegistry`, partitioned IDs & `ResourceTable`, web-root `./serviceworker.js` + `loader.js` cache pre-seeding, Mach-O/ELF/`RT_RCDATA` binary resource embedding, unwrapped Mach-O tray icons, Chrome-style Apple icon auto-wrapping, `CssCustomCursor`, and 10-backend translation. |
| [**Hierarchical SourceSet Setup (`sourcesets.md`)**](sourcesets.md) | Single-`commonMain` default + optional hierarchical source sets (`common` $\to$ `web` & `systemCommon` $\to$ `appleCommon`, `jvmCommon`, `curses`, `desktopCommon` (`swing`, `nativeDesktopCommon` $\to$ `windows`, `macos`, `linuxCommon` $\to$ `gtk`, `kde`), & `mobileCommon` (`android`, `iosCommon` $\to$ `ios`, `ipados`)), plus generated schema/serviceworker source sets & `jni`/`cinterops` target wiring. |
| [**Components, Helper Fragments, Docking, & Styling (`components-and-docking.md`)**](components-and-docking.md) | 75+ components, `FragmentHostFragment`, `TabbedFragment`, `DockWorkspaceFragment`, `PanelWindow`, `FileBrowserDialog`, true lazy views, `ComponentStyle` (`getStyle()`, `CssLength`, `CssOverflow`) + `ComponentBootstrap` (`getBootstrap()`), `AestheticStylePolicy` 10-backend `backdropFilter`, and `LinearGradient` / `RadialGradient` background styling. |
| [**SCSS, `style.scss` vs. `theme.scss`, & Backend `@` Directives (`scss-and-styling.md`)**](scss-and-styling.md) | Authoritative guide to `style.scss` vs. raw library `theme.scss` templates, concrete (`@windows`, `@macos`, `@gtk`, `@kde`, `@swing`, `@curses`, `@android`, `@ios`, `@ipados`, `@web`) and group (`@system`, `@desktop`, `@native-desktop`, `@linux`, `@mobile`, `@apple`, `@ios-family`/`@uikit`, `@unix`, `@posix`, `@native`, `@jvm`, `@touch`/`@touch-primary`, `@browser`) directives, `@backend(...)`/`@platform(...)`/`@target(...)` boolean expressions, automatic Web CSS stripping/unwrapping, and O(1) `BackendStyleMask` + `BlinkRuleBucketMap.forBackend(...)` partitioning. |
| [**Utilities, `lib/knode` Async I/O, `Database`, Networking, & `PreferenceStore` (`utils.md`)**](utils.md) | Catalog of GenericUI's 100% async non-blocking `ByteOrder`, `ByteBuffer`, `ReadableByteBuffer`, `WritableByteBuffer`, `Readable`, `Writable`, `Stream`, `StreamUtil`, `IFileSystem`, zero-parsing structured `Database`, `Network` (`openTcpSocket`, `openUdpSocket`), `HttpConnection` (`HttpRequest`, `HttpResponse`), `HttpClient`, `SocketIoClient`, streaming `knode:extensions:binarycodecs` (`BinaryJson`, `BinaryPlist`), `PreferenceStore`, `ImageCacheManager`, `DataUrlCodec`, `JniLibraryLoader`, `FastBackdropBlurKernel`, and platform utilities across `:system`, `:jvm`, `:apple`, `:desktop`, `:curses`, `:mobile`, and `:web`. |
| [**Media & Hardware Canvases (`media-and-canvases.md`)**](media-and-canvases.md) | Base `:common` Image API, `AbstractCanvas` (`registerVBlankRender`), `:extensions:graphics:gpu` (Vulkan / ANGLE / MoltenVK), `gpuprocess`, `imageprocessing`, `:extensions:ui:overlay`, `canvas2d`, `canvas3d`, `:extensions:media:media`, and fail-fast `:extensions:media:mediacontrols` (`DefaultPlatformMediaControlsFactory`). |

---

## Category 2 — Build System, Gradle Plugin, Release Packaging, & IDE Tooling

| Document | Summary |
| :--- | :--- |
| [**Gradle Plugin Guide (`gradle-plugin.md`)**](gradle-plugin.md) | Full reference for `id("com.nexustools.genericui")`: `app`, `window` (`alwaysOnTop`, `aspectRatio`), Apple icon overrides + Chrome-style squircle/full-bleed auto-wrapping, `theme`, all 10 `backends` (`curses()` included), all 28 `extensions` (`gpuProcess()`, `webViewDevTools()`, `wysiwyg()`, `daemonGui()`, `remote()`, etc.), `packaging`, `jni`/`cinterops`/`nativeLibraries`, `@SchemaData`, `@BinarySerializable`, & `@MainServiceWorker`/`@ServiceWorkerMessage` codegen, `GenericUiExtensionContributor` SPI, `WindowsCoffObjectPartitioner` & `GenericUiKonanCompilerShim`, variant overrides (`6 -> 0`), `android { manifest; services }`, 3-tier `resources`, `sourceSets`, and registered tasks. |
| [**Pure-JVM Release Packaging Guide (`packaging.md`)**](packaging.md) | Zero-external-CLI cross-platform packager (`genericui { packaging { ... } }`) emitting `.msi`, `.dmg`, `.deb`, `.rpm`, `.AppImage`, `.flatpak`, `.tar.gz`, and `.zip`, plus `SHA256SUMS.txt`, `release-manifest.json`, and signing hooks. |
| [**IntelliJ IDEA Plugin Guide (`idea-plugin.md`)**](idea-plugin.md) | New Project Wizard (`GenericUI.NewProject`) across 7 project templates and `Manage GenericUI Targets & Extensions` (`GenericUI.ManageTargets`) across all backends and 7 extension categories (`Data`, `System`, `Graphics`, `Physics`, `Game & Input`, `Media`, `UI`). |
| [**Agent & Developer Rules (`../AGENTS.md`)**](../AGENTS.md) | Authoritative engineering rules and architectural invariants for contributors and AI agents. |

---

## Category 3 — Platform Backends (10 Targets Across `:desktop`, `:curses`, `:mobile`, & `:web`)

- [**Platform Backends Overview (`backends.md`)**](backends.md) · [**Curses Terminal Backend (`curses.md`)**](curses.md) · [**iPadOS Backend Guide (`ipados.md`)**](ipados.md) · [**`:apple` Shared Darwin Module (`apple.md`)**](apple.md) · [**`:jvm` Shared Java Module (`jvm.md`)**](jvm.md)
- [**Desktop Module (`../desktop/README.md`)**](../desktop/README.md) *(Contains zero VLC/media code; consolidated source sets for `Windows`, `MacOS`, `Gtk`, `Kde`, and `Swing`)*:
  - [`desktop/docs/common.md`](../desktop/docs/common.md) · [`desktop/docs/nativeCommon.md`](../desktop/docs/nativeCommon.md) · [`desktop/docs/linuxCommon.md`](../desktop/docs/linuxCommon.md)
  - [`desktop/docs/windows.md`](../desktop/docs/windows.md) · [`desktop/docs/macos.md`](../desktop/docs/macos.md) · [`desktop/docs/gtk.md`](../desktop/docs/gtk.md) · [`desktop/docs/kde.md`](../desktop/docs/kde.md) · [`desktop/docs/swing.md`](../desktop/docs/swing.md)
- [**Mobile Module (`../mobile/README.md`)**](../mobile/README.md) *(Android 1:1 `AppCompatActivity` generation, iOS `UIDeviceFamily = 1`, & iPadOS `UIDeviceFamily = 2` Stage Manager / `UIMenuSystem`)*:
  - [**iPadOS Backend Guide (`ipados.md`)**](ipados.md) · [`mobile/docs/common.md`](../mobile/docs/common.md) · [`mobile/docs/android.md`](../mobile/docs/android.md) · [`mobile/docs/ios.md`](../mobile/docs/ios.md)
- [**Web Module (`../web/README.md`)**](../web/README.md):
  - [`:web` — HTML5 DOM / Canvas2D / WebGL2 / WebGPU Backend (`../web/docs/web-backend.md`)](../web/docs/web-backend.md)
  - [`:web` — Wasm-Default + JS IR Fallback Loader, Splash Screen, & `.svg` Web Icon (`../web/docs/wasm-js-loader-and-splash.md`)](../web/docs/wasm-js-loader-and-splash.md)

---

## Category 4 — First-Party Extensions (28 Extensions + 17 `:dsl`, 4 `:alien`, & 4 `:remote` Companions)

- [**Extensions Overview (`extensions.md`)**](extensions.md) | [**Extensions Module Index (`../extensions/README.md`)**](../extensions/README.md) | [**`lib/knode` Architecture (`../lib/knode/ARCHITECTURE.md`)**](../lib/knode/ARCHITECTURE.md)
- **Graphics (`:extensions:graphics:*`)**:
  - [`:extensions:graphics:gpu` (`../extensions/docs/gpu.md`)](../extensions/docs/gpu.md)
  - [`:extensions:graphics:gpuprocess` — Isolated `-gpu` Subprocess & Recovery (`../extensions/docs/gpuprocess.md`)](../extensions/docs/gpuprocess.md)
  - [`:extensions:graphics:imageprocessing` (`../extensions/docs/imageprocessing.md`)](../extensions/docs/imageprocessing.md)
  - [`:extensions:graphics:svg`, `:dsl`, `:alien`, & `:remote` (`../extensions/docs/svg.md`)](../extensions/docs/svg.md)
  - [`:extensions:graphics:canvas2d`, `:dsl`, `:alien`, & `:remote` (`../extensions/docs/canvas2d.md`)](../extensions/docs/canvas2d.md)
  - [`:extensions:graphics:canvas3d`, `:dsl`, `:alien`, & `:remote` (`../extensions/docs/canvas3d.md`)](../extensions/docs/canvas3d.md)
  - [`:extensions:graphics:threejs` & `:dsl` (`../extensions/docs/threejs.md`)](../extensions/docs/threejs.md)
- **Physics (`:extensions:physics:*`)**:
  - [`:extensions:physics:box2d` & `:dsl` — Vulkan Compute + CPU Fallback (`../extensions/docs/box2d.md`)](../extensions/docs/box2d.md)
  - [`:extensions:physics:box3d` & `:dsl` — Vulkan Compute + CPU Fallback (`../extensions/docs/box3d.md`)](../extensions/docs/box3d.md)
- **Game & Input (`:extensions:game:*`)**:
  - [**`:extensions:game:gamepad` — Unified Switch/PlayStation/Xbox, 6-Axis IMU, & UI Navigator (`gamepad.md`)**](gamepad.md)
  - [**`:extensions:game:engine`, `engine2d`, `engine3d` & `:dsl` — Dedicated Game Thread, VBlank Curves, SVG 2-Bone IK, 2D & 3D Game Engines (`game-engines.md`)**](game-engines.md)
- **Media (`:extensions:media:*`)**:
  - [`:extensions:media:media`, `:dsl`, `:alien`, & `:remote` — VideoPlayer, AudioPlayer, AudioAnalyzer, & Desktop VLC HDR Engine (`../extensions/docs/media.md`)](../extensions/docs/media.md)
  - [`:extensions:media:mediacontrols` — Default Real Platform Transport Controls & Keyboard Keys (`../extensions/docs/mediacontrols.md`)](../extensions/docs/mediacontrols.md)
- **Data (`:extensions:data:*`)**:
  - [`:extensions:data:schema` & `:dsl` — Reflection-free `@SchemaData` codegen (`../extensions/docs/schema.md`)](../extensions/docs/schema.md)
- **System (`:extensions:system:*`)**:
  - [`knode:extensions:ipc` (`../lib/knode/ARCHITECTURE.md`)](../lib/knode/ARCHITECTURE.md) — Target-scoped Desktop + Android cross-process IPC runtime (migrated from GenericUI into `lib/knode`)
  - [`:extensions:system:serviceworker` — Background `@MainServiceWorker`, `ServiceWorkerFragmentBinding`, & `@ServiceWorkerMessage` IPC (`../extensions/docs/serviceworker.md`)](../extensions/docs/serviceworker.md)
  - [`:extensions:system:daemongui` — `DaemonSupervisor`, `DaemonIpcBridge`, Tray, Curses, & Remote Management (`../extensions/docs/daemongui.md`)](../extensions/docs/daemongui.md)
- **UI, Remote, Overlays, PiP, WebView, Editor, & AI (`:extensions:ui:*`)**:
  - [`:extensions:ui:dsl` & Companion `:dsl` Modules (`../extensions/docs/dsl.md`)](../extensions/docs/dsl.md)
  - [`:extensions:ui:overlay` & `:dsl` (`../extensions/docs/overlay.md`)](../extensions/docs/overlay.md)
  - [`:extensions:ui:alien` & `:dsl` — CSS L4, Shadow DOM, & SDF Box-Shadows (`../extensions/docs/alien.md`)](../extensions/docs/alien.md)
  - [`:extensions:ui:webview` & `:dsl` — Isolated `-wv` Alien + HTTP Cookies + `:NJS` ES2020+ Subprocess (`../extensions/docs/webview.md`)](../extensions/docs/webview.md)
  - [`:extensions:ui:webviewdevtools` — Chrome DevTools Elements/Console/Network/Sources/Application/Performance & Memory (`../extensions/docs/webviewdevtools.md`)](../extensions/docs/webviewdevtools.md)
  - [`:extensions:ui:wysiwyg` & `:dsl` — Pure-GenericUI `WysiwygField` & `WysiwygEditor` (`../extensions/docs/wysiwyg.md`)](../extensions/docs/wysiwyg.md)
  - [`:extensions:ui:codeeditor` & `:dsl` — Rewritten on `wysiwyg` (`../extensions/docs/codeeditor.md`)](../extensions/docs/codeeditor.md)
  - [`:extensions:ui:aichat` & `:dsl` (`../extensions/docs/aichat.md`)](../extensions/docs/aichat.md)
  - [`:extensions:ui:pip` — Cross-platform Picture-in-Picture (`../extensions/docs/pip.md`)](../extensions/docs/pip.md)
  - [`:extensions:ui:remote` — Component-Level TCP/TLS/IPC/WS Remoting (`remote.md` / `../extensions/docs/remote.md`)](remote.md)
  - [**`:NJS` — Nexus JavaScript & TypeScript Engine (`../lib/NJS/README.md`)**](../lib/NJS/README.md) ([Docs Index](../lib/NJS/docs/README.md))

---

## Category 5 — Automated UI Testing (`:tests` `JestElectricRunner` + Internal `RoboElectricBootstrapMain` + `:tests:web-runner`) & 20 Examples

- [**Testing Overview (`testing.md`)**](testing.md) | [**Tests Module Index (`../tests/README.md`)**](../tests/README.md)
- [`JestElectricRunner` BDD & Robolectric API Guide (`../tests/docs/jest-electric-runner.md`)](../tests/docs/jest-electric-runner.md)
- [Platform Test Runners, `RoboElectricBootstrapMain`, & `:tests:web-runner` (`../tests/docs/platform-test-runners.md`)](../tests/docs/platform-test-runners.md)
- [**Standalone Example Applications (`../examples/README.md`)**](../examples/README.md) — **20** cross-platform KMP examples with 7-pillar `JestElectricRunner` suites across `basics/`, `layouts-and-data/`, `canvas-and-gpu/` (including `genericui-paint`), `tools-and-extensions/` (including `genericui-pad`, `genericui-browser`, and `remote-ui-showcase`), and `games/` (`ui-dungeon-crawler`, `svg-skeletal-platformer-2d`, `skeletal-arena-3d`), plus `:tools:alien-parity-harness` Chrome parity.
