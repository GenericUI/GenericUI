# GenericUI — System Architecture Specification

Architectural blueprint for **GenericUI** (`com.nexustools.genericui`). Mandatory engineering rules live in [**`AGENTS.md`**](AGENTS.md); developer guides live in [**`docs/README.md`**](docs/README.md).

## 1. 10-Backend Target Matrix

| Platform Group | `BackendTarget` | Native Backing |
| :--- | :--- | :--- |
| **Desktop Native (`:desktop`)** | `Windows`, `MacOS`, `Gtk`, `Kde` | Win32/`ComCtl32`/`Direct2D`, AppKit, GTK4/Libadwaita/GSK, KF6/Qt6 (`QWidget`) |
| **Desktop JVM (`:desktop` + `:jvm`)** | `Swing` | AWT/Swing system Look-And-Feel + optional LWJGL3 |
| **Terminal TUI (`:curses`)** | `Curses` | Pure VT100/ANSI & Win32 Console + terminal pixel surface (`jvm`, `linux*`, `macosArm64`, `mingwX64`) |
| **Mobile (`:mobile`)** | `Android`, `IOS`, `IPadOS` | `AppCompatActivity`/Material 3/`RecyclerView`, UIKit (iOS & iPadOS Stage Manager/`UIMenuSystem`) |
| **Browser (`:web`)** | `Web` (`wasmJs` + `js`) | Semantic custom-element DOM (`<genericui:app>`/`<genericui:fragment>`), local Bootstrap, WebGL2/WebGPU |

## 2. Module Topology & Extension Isolation

```mermaid
flowchart TD
    APP["Consumer App (commonMain)"] --> COMMON[":common (Components, Composite, CssLength/Overflow, Bitmasks, Resources, Image API)"]
    APP -. "Opt-in" .-> EXT["Extensions (:extensions:<cat>:<name> [+ :dsl / :alien / :remote / :webview])"]
    COMMON --> KNODE
    EXT --> KNODE["lib/knode (Async I/O, fetch/fetchcache, aitooling, nulllogger, ipc, binarycodecs, htmlparser, :jest)"]
    COMMON --> SYSTEM[":system (9 OS Targets: BlinkStyleEngine, BrowserLayoutEngine, SystemCssAnimationController)"]
    COMMON --> WEB[":web (WasmGC + JS DOM Backend, Local Bootstrap, ServiceWorker)"]
    SYSTEM --> JVM[":jvm"] & APPLE[":apple"] & DESKTOP[":desktop"] & CURSES[":curses"] & MOBILE[":mobile"]
    JVM & APPLE --> DESKTOP & CURSES & MOBILE
    GP[":gradle-plugin (Launchers, SCSS/Theme, Pure-JVM Packaging, -gpu/-wv, SPI)"] -.-> APP
    TESTS[":tests + :tests:web-runner (JestElectricRunner + RoboElectricBootstrapMain + SwingAlienNjsWebViewImpl)"] --> COMMON & KNODE
```

- **Categorized Extensions (`:extensions:<cat>:<ext>`)**: `graphics` (`gpu`, `gpuprocess`, `imageprocessing`, `svg`, `canvas2d`, `canvas3d`, `threejs`, `xr`), `physics` (`box2d`, `box3d`), `game` (`gamepad`, `engine`, `engine2d`, `engine3d`), `media` (`media`, `mediacontrols`, `capture`, `speech2text`, `text2speech`), `data` (`schema`), `system` (`serviceworker`, `notifications`, `servicenotifications`, `pushnotifications`, `daemongui`, `webauthn`, `payments`), and `ui` (`dsl`, `overlay`, `alien`, `webview`, `webviewdevtools`, `wysiwyg`, `codeeditor`, `aichat`, `pip`, `remote`) plus companion `:dsl`/`:alien`/`:remote`/`:webview` submodules.
- **Modular Desktop WebView & `NJS` Isolation**: Base `:extensions:ui:webview` runs CSS L4, Shadow DOM, `WebCookieJar`, `FetchCache` (`FsFetchCacheStore` persistent HTTP cache configured via `WebViewHttpCacheConfig` and cleared via `WebView.clearHttpCache()`), SVG, and `-gpu` parity inside `-wv` IPC subprocesses via `:extensions:ui:alien` + `lib/NJS` on Desktop only. Privileged capabilities attach dynamically via `WebViewFeaturePlugin` / `WebViewFeaturePluginRegistry` and `:webview` companion modules. Mobile and Web use native `WebView`/`WKWebView`/`<iframe>` and never link `lib/NJS` or `:alien`.
- **Unified HTTP Caching (`GenericUiHttpClient`)**: `:common` routes remote `http(s)://` fetches and image URL loads through `GenericUiHttpClient` (backed by `knode:extensions:fetchcache` and `CacheDirectoryFetchCacheStore`, default `<userCacheDir>/<appName>/http`, configurable via `genericui { httpCache { ... } }`). Synchronous remote image calls (`ImageLoader.load`) serve only decoded memory hits or strictly fresh disk entries and throw `RemoteImageRequiresAsyncLoadException` otherwise.
- **`AppTarget` Resolution**: `:gradle-plugin` resolves target overrides monotonically from rank `6` (single backend) through shared scopes (`5..1`) down to `COMMON` (`0`).

## 3. Execution, Realization, Layout, & Chrome

- **Dual-Thread & Dynamic Frame Pacing**: System backends isolate OS handles, layout, and rendering on the **UI Thread** and consumer callbacks/timers on the **Logic Thread** (`:web` runs cooperatively). Animations prefer native animators else live monitor-VBlank pacing; media surfaces pace dynamically to playback FPS and idle at zero when inactive.
- **Three-Phase Deferred Realization**: (1) Detached Kotlin construction (`nativeImpl == null`), (2) upward `NativeFactory` discovery on mount, (3) pre-order native peer realization (`<Backend><Component>NativeImpl`). Native controls are wrapped directly; `Composite` builds reusable multi-part widgets on `StyledContainerNativeImpl` with zero custom peers; `IAlien` renders self-hosted CSS L4/Shadow DOM on `Canvas2D`; `RemoteUiServer`/`RemoteUiClient`/`RemoteFragment` stream component trees and `TitleCapabilities` over `knode` IPC/sockets.
- **Unified Layout & Fragments**: Shared `Layout<I>`/`LayoutFactory` engines and virtualized views (`ViewHolderPool`) enforce proximal `position: relative` resolution, `CssLength`, `CssOverflow`, `z-index`, and `PointerDragManager` capture. `@MainAppFragment`/`@AppFragment`/`@AppApplication` generate single-placement chrome and target entrypoints.

## 4. Resources, Themes, & Build/Packaging (`:gradle-plugin`)

- **ID-Only Scoped Resources**: `GeneratedResourceRegistry` and `R.*`/`RC`/`Resource` emit ID-only handles (`DrawableResourceID`, `StyleResourceID`, `FontResourceID`, scalar IDs, `ReadableResourceID`) with zero compiled-in bytes or URI strings. Backends mount or stream `ResourceID`s natively (`HTMLImageElement`/`<link>` on `:web`, `QIcon`/GResource/Win32 RC/JAR/`res/`/`NSBundle`); `:web` splash preloads only images and stylesheets while `ReadableResourceID` streams non-mountable data/media via `KNodeReadable`.
- **Precompiled SCSS & Consumer Themes**: `style.scss` compiles into zero-parse `BlinkStyleSheet` bitmasks on `:system` and `<link>` stylesheets on `:web`. Libraries ship raw `theme.scss` templates; consumer builds compile `genericui { theme { ... } }` palettes.
- **Codegen, SPI, & Pure-JVM Packaging**: `:gradle-plugin` (`GenericUiGradlePlugin` extending `KNodeGradlePlugin`) handles fragment/schema/codec codegen, launcher/manifest synthesis, `-gpu`/`-wv`/Daemon/ServiceWorker binaries, `nativebuild` (JNI/CInterop), `GenericUiExtensionContributor` SPI, and pure-JVM release packaging (`.deb`, `.rpm`, `.AppImage`, `.flatpak`, `.dmg`, `.msi`, `.tar.gz`, `.zip`).

## 5. Unified `JestElectricRunner` Verification

- **Canonical `jestElectricRunner(Platform)(Arch)?` Matrix** (`GenericUiJestRunnerConfigurator`, zero JUnit/`kotlin.test`/legacy `src/*Test/` enforced by `verifyGenericUiJestOnlyTests`; tests live in `src/commonJestElectricRunner/kotlin` and `src/<target>JestElectricRunner/kotlin`):
  - **Desktop & Terminal**: `jestElectricRunnerSwing` (injects `GeneratedSwingAppDescriptor` into `SwingJestElectricRunnerNativeImpl`), `jestElectricRunnerWindowsX64`/`jestElectricRunnerWindows` (`visualOnWindows` flag), `jestElectricRunnerMacos{Arm64,X64}`/`jestElectricRunnerMacos` (accessory dock isolation), `jestElectricRunnerLinux{Gtk,Kde}{X64,Arm64}`/`jestElectricRunnerLinux{Gtk,Kde,}`, `jestElectricRunnerCurses{Jvm,WindowsX64,LinuxX64,LinuxArm64,MacosArm64}`/`jestElectricRunnerCurses`, `jestElectricRunnerCoverageReport` (`-PkjestCoverage=true` JaCoCo `0.8.16` + V8/CDP LCOV, `-PkjestNativeCoverage=true` LLVM).
  - **Mobile**: `jestElectricRunnerAndroid` runs `commonJestElectricRunner` + `androidJestElectricRunner` `@JestSuite`s inside Robolectric `4.18.1` (SDK 37) via `RoboElectricBootstrapMain` (use `roboElectricBridge` in `commonJestElectricRunner` or `AndroidJestTestScopeExtensions` in `androidJestElectricRunner`; direct `RoboElectricRunner`/`org.robolectric.*` in tests is forbidden); Apple runs `jestElectricRunner{Ios,Ipados}*` (`GENERICUI_APPLE_MOBILE_TARGET`).
  - **Web & NJS WasmGC**: `jestElectricRunnerWebJs` and `jestElectricRunnerWebWasmJs` (aggregated by `jestElectricRunnerWeb`) run separated `test-js/` and `test-wasm/` bundles through `GenericUiSwingWebViewTestTask` -> `:tests:web-runner` (`SwingWebViewTestRunnerMain` + `SwingAlienNjsWebViewImpl` + `window.genericUiTest`) with strict runtime pinning and JUnit XML output. `lib/NJS` executes `wasmJs` binaries via Tier-0 (`DynamoInterpreter`) + lazy Tier-1 (`JvmWasmExecutionBackend`) with WasmGC, Exception Handling (`try_table`/`throw`), and `wasm:js-string` builtins (zero JS fallback).
