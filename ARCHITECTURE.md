# GenericUI — System Architecture Specification (`ARCHITECTURE.md`)

Architectural blueprint for **GenericUI** (`com.nexustools.genericui`). Mandatory engineering rules and isolation constraints live in [**`AGENTS.md`**](AGENTS.md); module guides live in [**`docs/README.md`**](docs/README.md).

---

## 1. Target Matrix & Architectural Goals

**GenericUI** is a **native-wrapper-first, dual-threaded Kotlin Multiplatform (KMP)** framework compiling a single `commonMain` consumer codebase across **10 platform backends**, wrapping genuine system widgets, native control tinting/theming APIs, and native system visual/compositor effects whenever supported and falling back to custom or alien rendering strictly when the backend lacks native support for a required capability or when `:extensions:ui:alien` is explicitly used:

| Platform Group | `BackendTarget` | Native Backing |
| :--- | :--- | :--- |
| **Desktop Native (`:desktop`)** | `Windows`, `MacOS`, `Gtk`, `Kde` | Win32/`ComCtl32 v6`/`Direct2D`, AppKit, GTK4/Libadwaita/GSK, KF6 + `Breeze` on Qt6 (`QWidget`) |
| **Desktop JVM (`:desktop` + `:jvm`)** | `Swing` | AWT/Swing system Look-And-Feel + optional LWJGL3 |
| **Terminal TUI (`:curses`)** | `Curses` | Pure VT100/ANSI & Win32 Console (`jvm`, `linux*`, `macosArm64`, `mingwX64`) + pixel surface (Braille/half-block/Sixel/Kitty/iTerm2) |
| **Mobile (`:mobile`)** | `Android`, `IOS`, `IPadOS` | `AppCompatActivity`/Material 3/`RecyclerView`, UIKit (iOS device family & iPadOS Stage Manager/`UIMenuSystem`) |
| **Browser (`:web`)** | `Web` (`wasmJs` + `js`) | Semantic custom-element DOM (`<genericui:app>`/`<genericui:fragment>`), Local Bootstrap CSS/JS, IndexedDB, WebGL2/WebGPU |

---

## 2. Module Topology & `AppTarget` Specificity

GenericUI consolidates into core platform projects, categorized extension modules (`:extensions:<cat>:<name>` + `:dsl`, `:alien`, `:remote` companions), `lib/knode` runtime foundations, build/packaging tooling, and cross-backend testing:

```mermaid
flowchart TD
    APP["Consumer App (commonMain)"] --> COMMON[":common (Components, Composite, CssLength, CssOverflow, Bitmasks, Resources, Image API)"]
    APP -. "Opt-in" .-> EXT["Extensions (:extensions:<cat>:<name> [+ :dsl / :alien / :remote])"]
    EXT --> COMMON & KNODE["lib/knode (Async I/O, net, binarycodecs, ipc, htmlparser, :jest)"]
    COMMON --> KNODE

    COMMON --> SYSTEM[":system (9 OS Targets: BlinkStyleEngine, BrowserLayoutEngine, SystemCssAnimationController)"]
    COMMON --> WEB[":web (WasmGC + JS DOM Backend, Local Bootstrap, ServiceWorker)"]

    SYSTEM --> JVM[":jvm (JDK 11 NIO, SQLite JDBC, Control Tinting, JNI Loader)"]
    SYSTEM --> APPLE[":apple (Darwin Foundation, Network, ImageIO, CoreGraphics, SQLite)"]
    SYSTEM --> DESKTOP[":desktop (mingw, macos, linux gtk/kde, swing)"]
    SYSTEM --> CURSES[":curses (Pure VT100/Win32 Console TUI + Pixel Surfaces)"]
    SYSTEM --> MOBILE[":mobile (android, ios, ipados)"]
    JVM --> DESKTOP & MOBILE & CURSES
    APPLE --> DESKTOP & MOBILE & CURSES

    GP[":gradle-plugin (Launchers, SCSS/Theme, Pure-JVM Packaging, -gpu/-wv, SPI)"] -.-> APP
    TESTS[":tests (JestElectricRunner + KJest Across All Targets)"] --> COMMON & KNODE
```

- **Extension Categories (`:extensions:<cat>:<ext>`)**: `graphics` (`gpu`, `gpuprocess`, `imageprocessing`, `svg`, `canvas2d`, `canvas3d`, `threejs`), `physics` (`box2d`, `box3d` with Vulkan compute + CPU fallback), `game` (`gamepad`, `engine`, `engine2d`, `engine3d`), `media` (`media`, `mediacontrols`), `data` (`schema`), `system` (`serviceworker`, `daemongui`), and `ui` (`dsl`, `overlay`, `alien`, `webview`, `webviewdevtools`, `wysiwyg`, `codeeditor` on `wysiwyg`, `aichat`, `pip`, `remote` + companion `:remote` submodules).
- **Desktop WebView, GPU Process, & `NJS` Isolation**: `:extensions:ui:webview` uses CSS L4, Shadow DOM, SDF box-shadows, HTTP cookies, and `lib/NJS` ES2020+ (JIT on native desktop, `javac` transpiler on Swing) in isolated `-wv` / `-gpu` (`gpuprocess`) subprocesses over `knode:extensions:ipc` on desktop (verified via `tools/alien-parity-harness` and `webviewdevtools`), while mobile and web use platform native webviews.
- **`AppTarget` Resolution Hierarchy**: `:gradle-plugin` resolves target-specific overrides monotonically from rank `6` (single backend incl. `CURSES`) through `5..1` shared scopes (`LINUX_COMMON`, `IOS_COMMON`, `NATIVE_DESKTOP_COMMON`, `DESKTOP_COMMON`/`MOBILE_COMMON`, `APPLE_COMMON`/`JVM_COMMON`, `SYSTEM_COMMON`) down to rank `0` (`COMMON`).

---

## 3. Execution, Threading, & Dynamic Frame Pacing

- **Split UI / Logic Threads**: On all system backends, the **UI Thread** owns OS handles, layout passes, style sync, and painting while the **Logic Thread** executes callbacks, timers, and application state—eliminating event-pump stalls; `:web` runs cooperatively in the browser main loop.
- **Native-Animator-First & Monitor-Dynamic VBlank Pacing**: Timed animations and transitions prioritize the platform's native animator, falling back to display VBlank or `requestAnimationFrame` synchronized to the active monitor's live refresh rate (`xHz`, never locked to a fixed Hz).
- **Playback-Driven Media Pacing & Idle Zero**: Video and media surface presentation paces dynamically to the video's playback-speed-adjusted frame rate, remaining idle when no animations or active streams run.

---

## 4. Component Lifecycle, Composition, Layout, & Input Capture

### Three-Phase Deferred Realization
1. **Detached Construction**: Instantiating components and setting pre-mount properties creates pure Kotlin state (`nativeImpl == null`).
2. **Upward Factory Discovery**: Attaching to a parent walks upward to resolve the active `NativeFactory`.
3. **Downward Realization Cascade**: Connecting to a live host traverses the subtree in pre-order to mount genuine retained native widget peers (`<Backend><Component>NativeImpl`) directly into nested parent containers and sync properties. Invalid states fail fast via typed `GenericUiException` subclasses.

### Component Tiers, `Composite`, & Remote UI
- **Native System Controls vs. Capability-Fallback Custom Surfaces**: GenericUI wraps native system widgets, native control tinting/theming APIs, and native system visual/compositor effects whenever supported by the target backend; custom/alien rendering is used only when native support is absent or `:extensions:ui:alien` is selected.
- **`Composite`**: Extends `AbstractComponent` (never `AbstractContainer`) and realizes via `StyledContainerNativeImpl` across all 10 backends with zero custom `*NativeImpl` (powering `StyledSlider`, `WysiwygField`/`WysiwygEditor`, `IdeCodeEditor`, etc.).
- **Self-Rendered (`:extensions:ui:alien`) & Component-Level Remote UI (`:extensions:ui:remote`)**: `IAlien` containers/fragments provide CSS L4 + Shadow DOM + SDF box-shadow rendering on `Canvas2D` (pass-through DOM on `:web`). `RemoteUiServer`/`RemoteUiClient`/`RemoteFragment` stream component trees, events, and `TitleCapabilities` chrome over `knode:modules:net` + `knode:extensions:binarycodecs` (reconstructing real native client components via `RemoteClientComponentFactory` and `:remote` companions—never pixels).

### Shared Responsive Layouts, W3C Positioned Parity, & Pointer Capture
- **Unified `Layout<I>` + `LayoutFactory`**: `LayoutContainer` and helper fragments delegate to shared layout helpers (`DesktopLayoutFactory`, `MobileLayoutFactory`, `CursesLayoutController`, `WebLayoutFactory`) plus lazy virtualized views (`ViewHolderPool`).
- **Proximal `position: relative`, `CssLength`, `CssOverflow`, & Drag Capture**: Across `:web` and all 9 `:system` backends, `position: absolute` resolves against the **proximal positioned ancestor (`position != static`)** else `Window`, honoring upgraded `CssLength` (`calc()`/`min()`/`max()`/`clamp()`), native `CssOverflow` (`overflow`) clipping, signed `CssTransform`, `z-index`, `pointer-events: none`, and window-level `PointerDragManager` drag capture.

---

## 5. Fragments, Windows, Chrome, & Icons

- **Annotation Discovery & Capabilities**: `@MainAppFragment`, `@AppFragment`, and `@AppApplication` generate `FragmentMetadata` (`multipleWindows`, `dialog`) and target entry points (`launch` CLI args in `FragmentBundle`, 1:1 Android `AppCompatActivity`, distinct iOS/iPadOS Xcode targets, `CursesLauncher`, and `<genericui:app>`/`<genericui:fragment>`).
- **`startFragment`, `FragmentHostFragment`, & `RemoteFragment`**: Fragment, window, application, and dual-process `ServiceWorker` APIs route `startFragment(..., openAdditionalWindow)` uniformly through capability validation; hosting a `RemoteFragment` inside a main-window `FragmentHostFragment` automatically grants it native main-window chrome control (`TitleBar`/`MenuBar`).
- **Single-Placement Chrome (`TitleCapabilities`) & Apple Icons**: `TitleBar`/`MenuBar` render at most once (native frame/global menu bar, mobile `Navbar`, terminal header/menu in `:curses`, or relayed remotely); generic app icons lacking Apple overrides receive squircle/tile framing while tray artwork remains unwrapped and binary-embedded.

---

## 6. Resources, Stylesheets, Consumer Themes, & Policy

### Three-Tier Scoped Resources (`ResourceID` & `ResourceTable`)
Module-scoped codegen (`R`, `RC`, `Resource`, `GeneratedResourceRegistry`) partitions numeric IDs (`0x7e` core, `0x60..0x7d` extensions, `0x7f` consumer app) across **Hierarchical Single-Blob** (`Web`, `Swing` JAR, Apple `.app`), **Flat Single-Blob** (`Android` `res/`, `Assets.xcassets`), and **Prefix-Free Binary Embedding** (`Windows` `RT_RCDATA`, `macOS` Mach-O `__TEXT,__const`, `Linux` ELF `.rodata`).

### Stylesheets, Consumer-Only `theme.scss`, & Policy
- **Dual Compilation & Raw Library `theme.scss`**: `GenericUiSassCompileTask` compiles `style.scss` into CSS (`:web`) and zero-parse `BlinkStyleSheet` objects (evaluated by `BlinkStyleEngine` on `:system` using 64-bit bitmasks, zero string maps). Libraries package only raw `theme.scss` templates; consumer builds substitute `genericui { theme { ... } }` palettes and `ThemeMode.AUTO` (`LIGHT`/`DARK`).
- **`.hidden` `@keyframes` & `AestheticStylePolicy`**: `.hidden` triggers `Animator`-driven `@keyframes` via `SystemCssAnimationController`; non-`Button` OS controls stay native and ignore `BootstrapType`, `Button` uses native tinting with fallback where absent, and styled primitives/`IAlien` follow `AestheticStylePolicy`.

---

## 7. Build Codegen, Pure-JVM Packaging, & Extension SPI (`:gradle-plugin`)

`:gradle-plugin` orchestrates source scanning/validation, 10-backend launcher synthesis, `-gpu`/`-wv`/DaemonGui/ServiceWorker secondary binaries, `@SchemaData`/`@BinarySerializable`/`@ServiceWorkerMessage` codegen, desktop shared-library linking (`WindowsCoffObjectPartitioner`), `nativebuild` (JNI/CInterop), `GenericUiExtensionContributor` SPI, and **pure-JVM release packaging (`packaging { ... }`)** emitting `.deb`, `.rpm`, `.AppImage`, `.flatpak`, `.dmg`, `.msi`, `.tar.gz`, and `.zip` with zero external CLI packagers.

---

## 8. `knode` Async I/O, Vulkan Compute, & `KJest` Verification

- **`lib/knode` Async Streams, IPC, & Persistence**: Non-blocking `Readable`/`Writable`/`Stream`, `knode:extensions:binarycodecs` (`BinaryJson`, `BinaryPlist`), `knode:extensions:ipc`, `IFileSystem`/`PreferenceStore`, zero-SQL AST `Database`, and `Network` (`TcpSocket`/`UdpSocket`, HTTP, WebSocket, offline tracking).
- **Images, GPU Compute, & Media**: `ImageLoader`/`ImageBuffer`, `GpuDevice`/`GpuComputeFactory` (Vulkan compute + `gpuprocess` + `SoftwareVulkanComputeContext` fallback powering `imageprocessing`, `box2d`, `box3d`), hardware media playback, and `MediaControlsSession`.
- **Cross-Backend Verification (`JestElectricRunner` + `KJest`)**: Zero-JUnit unified verification across JVM, Native Desktop, Curses (`CursesHeadlessTerminalDriver`), Android, Apple, and Web, plus `:tools:alien-parity-harness` Chrome pixel parity.
