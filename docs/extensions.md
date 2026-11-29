# GenericUI First-Party Extensions Guide

> **Root Repository**: [**GenericUI (`../README.md`)**](../README.md) | **Master Docs Index**: [**`docs/README.md`**](./README.md)  
> **Related Guides**: [Gamepad & UI Navigation (`gamepad.md`)](./gamepad.md) · [2D & 3D Game Engines (`game-engines.md`)](./game-engines.md) · [Remote UI (`remote.md`)](./remote.md) · [Extensions Submodule (`../extensions/README.md`)](../extensions/README.md) · [Hybrid Layouts & Helpers (`layouts-and-helpers.md`)](./layouts-and-helpers.md) · [Gradle Plugin (`gradle-plugin.md`)](./gradle-plugin.md) · [SourceSets (`sourcesets.md`)](./sourcesets.md) · [Platform Backends (`backends.md`)](./backends.md) · [Media & Canvases (`media-and-canvases.md`)](./media-and-canvases.md) · [`lib/knode` Architecture (`../lib/knode/ARCHITECTURE.md`)](../lib/knode/ARCHITECTURE.md)

GenericUI includes **28 First-Party Extension Modules** across **7 categories**—plus **17 companion `:dsl` modules**, **4 companion `:alien` modules**, and **4 companion `:remote` modules** (`= 53 extension Gradle projects`). Every extension is a **Single Consolidated KMP Project** (no nested Project-of-Projects subtrees).

When enabled in `genericui { extensions { ... } }`, the GenericUI Gradle plugin automatically resolves transitive extension dependencies, wires `lib/knode` dependencies (`knode:extensions:ipc`, `knode:extensions:binarycodecs`, `knode:extensions:htmlparser`, `knode:extensions:websockets`), auto-adds & auto-registers the 4 `:alien` companion modules when `alien()` (or Desktop `webView()`) is active and the 4 `:remote` companion modules when `remote()` is active, executes compile-time codegen SPI contributors (`SchemaExtensionContributor`, `ServiceWorkerExtensionContributor`, `DaemonGuiExtensionContributor`, `GpuProcessExtensionContributor`, `RemoteExtensionContributor`, `PipExtensionContributor`, `WebViewExtensionContributor`, `WebViewDevToolsExtensionContributor`, `WysiwygExtensionContributor`, `Box2dExtensionContributor`, `Box3dExtensionContributor`), and installs extension providers inside the generated `GenericUiAppDescriptor`—while **failing fast** (`IllegalStateException` / `UnsupportedOperationException`) whenever a required runtime capability or platform provider is absent rather than falling back to silent stubs.

---

## 1. Categorized Extension Index & Documentation

### Category 1 — Graphics (`:extensions:graphics:*`)

| Extension Module | Companion Modules | DSL Call | Transitive Dependencies | Key Classes & Dedicated Guide |
| :--- | :--- | :--- | :--- | :--- |
| **`:extensions:graphics:gpu`** | *(Core GPU API)* | `gpu()` | `:common` | `GpuDevice`, `GpuComputeFactory`, `SoftwareVulkanComputeContext`, `GpuOffscreenContext`, `VKContext` (Vulkan 1.2+ SPIR-V & Compute primary, MoltenVK on Apple), `GLContext` (OpenGL ES 3.0+ fallback, Google ANGLE on Windows). [GPU Guide (`../extensions/docs/gpu.md`)](../extensions/docs/gpu.md) |
| **`:extensions:graphics:gpuprocess`** | *(Desktop `-gpu` Subprocess)* | `gpuProcess()` / `gpuProcess { ... }` | `:extensions:graphics:gpu` + `knode:extensions:ipc` | `GpuProcessExtension`, `GpuProcessManager`, `GpuProcessClient`, `GpuServiceEngine`, `GpuCommandEncoder`, `GpuSharedSurfaceRing`, `${baseName}-gpu` / `GeneratedSwingGpuProcessMain`, 256-bit auth, watchdog, and `VULKAN` $\to$ `ANGLE_GLES` $\to$ `SWIFTSHADER` $\to$ `CPU_FALLBACK` recovery. [GPU Process Guide (`../extensions/docs/gpuprocess.md`)](../extensions/docs/gpuprocess.md) |
| **`:extensions:graphics:imageprocessing`** | *(Fluent Pipeline)* | `imageProcessing()` | `:extensions:graphics:gpu` | `GpuImageProcessor`, `GpuImageFilterChain`, `GpuImageKernel`, `GpuHistogramAnalyzer` operating on `:common`'s `ImageBuffer`. [Image Processing Guide (`../extensions/docs/imageprocessing.md`)](../extensions/docs/imageprocessing.md) |
| **`:extensions:graphics:svg`** | `:dsl`, **`:alien`**, **`:remote`** | `svg()` | `:common` + `knode:extensions:htmlparser` | `Svg`, `SvgElement`, `SvgDefs`, `SvgPath`, `SvgDocumentParser`, `SvgXmlSerializer`, `SvgSoftwareRasterizer`, `SystemSvgProvider`, `WebSvgProvider`, `SvgAlienExtension`, `SvgRemoteExtension`. [SVG Guide (`../extensions/docs/svg.md`)](../extensions/docs/svg.md) |
| **`:extensions:graphics:canvas2d`** | `:dsl`, **`:alien`**, **`:remote`** | `canvas2d()` | `:extensions:graphics:gpu`, `imageprocessing`, `:extensions:ui:overlay` | `Canvas2D`, `ScrollCanvas2D`, `Canvas2DContext`, `CurveEditor`, `Canvas2DOverlayHost`, `ScrollCanvas2DOverlayHost`, fail-fast `Canvas2DExtension`, `Canvas2DAlienExtension`, `Canvas2DRemoteExtension`. [Canvas2D Guide (`../extensions/docs/canvas2d.md`)](../extensions/docs/canvas2d.md) |
| **`:extensions:graphics:canvas3d`** | `:dsl`, **`:alien`**, **`:remote`** | `canvas3d()` | `:extensions:graphics:gpu`, `canvas2d`, `:extensions:ui:overlay` | `Canvas3D`, `Canvas3DConfig`, fail-fast `Canvas3DRegistry`, `ScrollCanvas3D`, `Canvas3DOverlayHost`, `Canvas3DAlienExtension`, `Canvas3DRemoteExtension`. [Canvas3D Guide (`../extensions/docs/canvas3d.md`)](../extensions/docs/canvas3d.md) |
| **`:extensions:graphics:threejs`** | `:dsl` | `threeJs()` | `:extensions:graphics:gpu`, `canvas3d` | `Scene`, `PerspectiveCamera`, `WebGLRenderer`, `Mesh`, `BufferGeometry`, `MeshStandardMaterial`, `DirectionalLight`, `OrbitControls`. [Three.js Guide (`../extensions/docs/threejs.md`)](../extensions/docs/threejs.md) |

---

### Category 2 — Physics (`:extensions:physics:*`)

| Extension Module | Companion Modules | DSL Call | Transitive Dependencies | Key Classes & Dedicated Guide |
| :--- | :--- | :--- | :--- | :--- |
| **`:extensions:physics:box2d`** | `:dsl` | `box2d()` / `box2d { ... }` | `:extensions:graphics:canvas2d`, `canvas3d` | `World2D`, `Body2D`, `BodyDef2D`, `BodyType2D`, shapes, `Joint2D`, `Box2DDebugDrawer`, **`VulkanComputeBox2DBackend`** (`enableVulkan = true` default + `CpuBox2DBackend` fallback). [Box2D Guide (`../extensions/docs/box2d.md`)](../extensions/docs/box2d.md) |
| **`:extensions:physics:box3d`** | `:dsl` | `box3d()` / `box3d { ... }` | `:extensions:graphics:canvas3d`, `threejs` | `World3D`, `Body3D`, `Collider3D`, `Constraint3D`, `Box3DDebugRenderer`, **`VulkanComputeBox3DBackend`** (`enableVulkan = true` default + `CpuBox3DBackend` fallback). [Box3D Guide (`../extensions/docs/box3d.md`)](../extensions/docs/box3d.md) |

---

### Category 3 — Game & Input (`:extensions:game:*`)

| Extension Module | Companion Modules | DSL Call | Transitive Dependencies | Key Classes & Dedicated Guide |
| :--- | :--- | :--- | :--- | :--- |
| **`:extensions:game:gamepad`** | *(Core API only)* | `gamepad()` | `:common` **only** | Unified Switch Pro/Joy-Con, DualSense/DualShock 4, & Xbox controller input (`GamepadManager`, `ControllerHardwareProfile`, `GamepadLayoutMapper`), `SixAxisSensorFusion` + bias calibration, Switch HD Rumble / Home LED, DualSense adaptive triggers / touchpad / lightbar, Xbox impulse triggers, and zero-config `enableGamepadUiNavigation(...)` (`GamepadUiNavigator`). [Gamepad Guide (`gamepad.md`)](./gamepad.md) |
| **`:extensions:game:engine`** | `:dsl` | `engine()` | `:common`, `:extensions:game:gamepad` | `GameWorld`, `GameScene`, `SceneEntity`, `EntityBehavior`, dedicated `PlatformGameLogicThread`, `FixedStepAccumulator`, `VBlankAnimationDriver` + `AnimationScheduler` + 31 curves/splines/springs/waves, `Skeleton2D` + `HumanoidSkeleton2DFactory` + `TwoBoneIkSolver2D`, and pure-UI `UiStageHost`. [Game Engines Guide (`game-engines.md`)](./game-engines.md) |
| **`:extensions:game:engine2d`** | `:dsl` | `engine2d()` | `:extensions:game:engine`, `:extensions:graphics:canvas2d`, `imageprocessing`, `:extensions:physics:box2d` | `Game2DCanvasHost`, `Camera2DModule`, `Sprite2DModule`, `SpriteSheetAnimationModule`, `SvgCharacter2DModule`, `Tilemap2DModule`, `ParticleEmitter2DModule`, `PhysicsWorld2DSubsystem`. [Game Engines Guide (`game-engines.md`)](./game-engines.md) |
| **`:extensions:game:engine3d`** | `:dsl` | `engine3d()` | `:extensions:game:engine`, `:extensions:graphics:canvas3d`, `threejs`, `:extensions:physics:box3d` | `Game3DCanvasHost`, `SceneGraph3DSubsystem`, `MeshRenderer3DModule`, `OrbitCamera3DModule`, `FollowCamera3DModule`, `PhysicsWorld3DSubsystem`, `CharacterController3DModule`, `ProceduralHumanoidRig3D`, `SkeletalModel3DModule`. [Game Engines Guide (`game-engines.md`)](./game-engines.md) |

---

### Category 4 — Media & System Controls (`:extensions:media:*`)

> [!IMPORTANT]
> **Strict Isolation & Out-of-the-Box Provider Rules**:
> 1. All VLC video/audio decoding, transparent codec queries (`MediaExtension.isVideoCodecSupported(...)`, `isAudioCodecSupported(...)`), `VlcConfiguration` schema settings (`MediaExtension.getPlayerSettingsSchema()`), and FFT audio analysis live strictly inside [`:extensions:media:media`](../extensions/docs/media.md).
> 2. `:extensions:media:mediacontrols` depends **only on `:common`** and initializes real OS media transport controls across all targets out of the box via [`DefaultPlatformMediaControlsFactory`](../extensions/media/mediacontrols/src/commonMain/kotlin/com/nexustools/genericui/ext/mediacontrols/DefaultPlatformMediaControlsFactory.kt) while [`MediaControlsRegistry`](../extensions/media/mediacontrols/src/commonMain/kotlin/com/nexustools/genericui/ext/mediacontrols/MediaControlsRegistry.kt) fails fast if no factory is installed.

| Extension Module | Companion Modules | DSL Call | Transitive Dependencies | Key Classes & Dedicated Guide |
| :--- | :--- | :--- | :--- | :--- |
| **`:extensions:media:media`** | `:dsl`, **`:alien`**, **`:remote`** | `media()` | `:extensions:ui:overlay`, `:extensions:data:schema` (`libvlc` on native desktop, `libvlcj` on JVM Swing, native on Mobile/Web) | `VideoPlayer`, `VideoFragment : OverlayStageProvider`, `AudioPlayer`, `AudioAnalyzer`, **`SeekBar : StyledSlider`**, **`ExpandingVolumeSlider : Composite`**, `MediaExtension`, `VlcConfiguration` (`@SchemaData`), `WebVttSrtParser`, `VideoOverlayHost`, `MediaAlienExtension`, `MediaRemoteExtension`. [Media Guide (`../extensions/docs/media.md`)](../extensions/docs/media.md) |
| **`:extensions:media:mediacontrols`** | *(Core API only)* | `mediaControls()` | `:common` **only** | `MediaControlsSession`, `MediaControlMetadata`, `MediaControlsRegistry`, `DefaultPlatformMediaControlsFactory`. [Media Controls Guide (`../extensions/docs/mediacontrols.md`)](../extensions/docs/mediacontrols.md) |

---

### Category 5 — Data & Meta-Schema (`:extensions:data:*`)

| Extension Module | Companion Modules | DSL Call | Transitive Dependencies | Key Classes & Dedicated Guide |
| :--- | :--- | :--- | :--- | :--- |
| **`:extensions:data:schema`** | `:dsl` | `schema()` | `:common` **only** | `ObjectSchema`, 12 typed field specs + groups (`SchemaAsyncGroupSpec`), `visibleWhen`/`enabledWhen`, `SchemaPreset`, `SchemaLayoutMode` (`STACKED`, `RESPONSIVE_GRID`, `COMPACT_INLINE`, `TABBED`), `SchemaForm`, `SchemaModal`, `@SchemaData` + `@SchemaField(..., legacyKeys = ...)` + `@SchemaVisibleWhen` codegen (`SchemaExtensionContributor`), `SchemaCustomFieldRenderer` / `SchemaRegistry`, `SchemaJsonCodec`, `SchemaPreferenceCodec`. [Schema Guide (`../extensions/docs/schema.md`)](../extensions/docs/schema.md) |

---

### Category 6 — System, Daemon Supervision, & Background Services (`:extensions:system:*`)

> [!NOTE]
> **IPC Migrated to `lib/knode` (`knode:extensions:ipc`)**: GenericUI's former `:extensions:system:ipc` module has been migrated into [`lib/knode` (`knode:extensions:ipc`)](../lib/knode/ARCHITECTURE.md). Calling `ipc()` in `genericui { extensions { ... } }` now wires `knode:extensions:ipc` directly alongside `knode:extensions:binarycodecs`.

| Extension Module | Companion Modules | DSL Call | Transitive Dependencies | Key Classes & Dedicated Guide |
| :--- | :--- | :--- | :--- | :--- |
| **`:extensions:system:serviceworker`** | *(Core API only)* | `serviceWorker()` / `serviceWorker { ... }` | `:common` + `knode:extensions:ipc` (Desktop/Android) | `ServiceWorker`, `@MainServiceWorker`, `ServiceWorkerOptions`, `ServiceWorkerExtension` (**honestly `isSupported = false` on iOS & iPadOS with zero simulation**), `@ServiceWorkerMessage` codegen + `ServiceWorkerCodecRegistry`, `ServiceWorkerChannel`, `ServiceWorkerFragmentBinding.getOrCreate(...)`, desktop secondary `serviceworker` executable + tray/autostart/`openWindowOnLaunch`, Android `GeneratedAndroidServiceWorkerService`, and Web `./serviceworker.js` + `${appBaseName}.sw.js\|wasm`. [Service Worker Guide (`../extensions/docs/serviceworker.md`)](../extensions/docs/serviceworker.md) |
| **`:extensions:system:daemongui`** | *(Core API only)* | `daemonGui()` / `daemonGui { ... }` | `:extensions:system:serviceworker`, `:extensions:data:schema`, `:extensions:ui:remote` + `knode:extensions:ipc` | `DaemonGuiExtension`, `DaemonGuiServiceWorker`, `DaemonSupervisor` (11 `DaemonLifecycleState`s + backoff restart), `DaemonIpcBridge`, `DaemonTrayManager`, `DaemonDashboardFragment`, `DaemonSettingsFragment`, `DaemonLogViewerFragment`, `DaemonCursesSession`, `DaemonRemoteBridge`. [DaemonGui Guide (`../extensions/docs/daemongui.md`)](../extensions/docs/daemongui.md) |

---

### Category 7 — UI, Overlays, PiP, WebView, DevTools, WYSIWYG, Editor, AI, & Remote (`:extensions:ui:*`)

| Extension Module | Companion Modules | DSL Call | Transitive Dependencies | Key Classes & Dedicated Guide |
| :--- | :--- | :--- | :--- | :--- |
| **`:extensions:ui:dsl`** | Enables 17 companion `:dsl` modules for active extensions | `dsl()` | `:common` | Declarative Kotlin UI, hybrid layout (`HybridLayoutDsl.kt`), style/Bootstrap builders (`DslStyleAndBootstrapBuilders.kt`), hardware `backdropFilter` on `StyledButton` + `StyledContainer`, and MVC helpers (`MvcModel`, `MvcView`, `MvcController`). [DSL Guide (`../extensions/docs/dsl.md`)](../extensions/docs/dsl.md) |
| **`:extensions:ui:overlay`** | `:dsl` | `overlay()` | `:common` **only** | Pure background-free `LayeredContainer` overlay chrome + `overlay/style.scss` & raw `theme.scss` template: `OverlayHost`, `OverlayHostBox`, `AbstractOverlay`, `FadingOverlay`, `Overlay`, `OverlayIcons`, `OverlayControlButton`, `AutoHideController`, `OverlayInputRouter`. [Overlay Guide (`../extensions/docs/overlay.md`)](../extensions/docs/overlay.md) |
| **`:extensions:ui:pip`** | *(Core API only)* | `pip()` | `:extensions:ui:overlay`, `:common` | `@PiPCompatible`, `FragmentPipHelper`, `FragmentPipRegistry`, `PipRegistry`, `PipControlOverlay`, `ComponentReparentSlot`, `AndroidPipBackend`, `IosPipBackend`, `DesktopFloatingPipBackend` / `SwingFloatingPipBackend`, and `WebPipBackend`. [PiP Guide (`../extensions/docs/pip.md`)](../extensions/docs/pip.md) |
| **`:extensions:ui:alien`** | `:dsl` | `alien()` | `:extensions:graphics:canvas2d`, `imageprocessing` *(auto-adds `:alien` companions)* | Self-rendered CSS L4 (`@layer`, nesting, `color-mix()`, `@supports`), Shadow DOM (`attachShadow`, `<slot>`), SDF box-shadows, & Bootstrap 5.3 `Canvas2D` UI engine (`AlienContainer`, `AlienFragment`, `AlienScrollFragment`, `AlienFragmentHostFragment`, `UnalienContainer`, [`IAlien`](../extensions/ui/alien/src/commonMain/kotlin/com/nexustools/genericui/ext/alien/IAlien.kt)), verified by `:tools:alien-parity-harness`, with native DOM pass-through on `:web`. [Alien Guide (`../extensions/docs/alien.md`)](../extensions/docs/alien.md) |
| **`:extensions:ui:webview`** | `:dsl` | `webView()` / `webView { ... }` | `:common` (+ Desktop subprocess: `alien`, `gpuprocess`, `svg:alien`, `canvas2d:alien`, `canvas3d:alien`, `media:alien`, `knode:extensions:ipc`, `lib/NJS`) | `WebView`, `WebViewConfig`, `WebViewEngineType` (`ALIEN_NJS` isolated per-instance OS worker `${baseName}-wv(.exe)` / `GeneratedSwingWebViewWorkerMain` with RFC 6265 HTTP cookies (`WebCookieJar`) + `NJS` ES2020+ over `knode:extensions:ipc`; `android.webkit.WebView` on Android; `WKWebView` on iOS; `<iframe>` on Web). [WebView Guide (`../extensions/docs/webview.md`)](../extensions/docs/webview.md) |
| **`:extensions:ui:webviewdevtools`** | *(Core UI panels)* | `webViewDevTools()` / `devtools()` | `:extensions:ui:webview` | `WebViewDevToolsFragment`, `WebViewDevToolsController`, `WebViewDevToolsHost`, `DevToolsProtocolClient`, `DevToolsDockMode` (`RIGHT`, `BOTTOM`, `DETACHED_WINDOW`, `HIDDEN`), Elements, Console, Network, Sources, Application (cookies/storage), Performance & Memory (`DevToolsPerformanceSnapshot`). [DevTools Guide (`../extensions/docs/webviewdevtools.md`)](../extensions/docs/webviewdevtools.md) |
| **`:extensions:ui:wysiwyg`** | `:dsl` | `wysiwyg()` | `:common` **only** *(zero `canvas2d` / `gpu`)* | Pure-GenericUI `Composite` editors (`WysiwygField`, `WysiwygEditor`, `WysiwygToolbar`, `WysiwygDocument`, `WysiwygTextDecorator`, `WysiwygHtmlCodec`, `WysiwygMarkdownCodec`). [WYSIWYG Guide (`../extensions/docs/wysiwyg.md`)](../extensions/docs/wysiwyg.md) |
| **`:extensions:ui:codeeditor`** | `:dsl` | `codeEditor()` | `:extensions:ui:wysiwyg` *(zero `canvas2d` / `gpu`)* | `IdeCodeEditor` rewritten atop `WysiwygEditor` (`WysiwygEditMode.PROGRAMMATIC_STYLED`, `CodeSyntaxWysiwygDecorator`) with syntax highlighting, gutter, folding, minimap, autocomplete, and diagnostics. [CodeEditor Guide (`../extensions/docs/codeeditor.md`)](../extensions/docs/codeeditor.md) |
| **`:extensions:ui:aichat`** | `:dsl` | `aiChat()` | `:extensions:ui:codeeditor` ($\rightarrow$ `wysiwyg`) | `AiChatContainer` (with single-placement `bindHeaderActionsToTitleBar`), `AIChatSession`, `AiToolExecutor`, `AiChatMessageView`, `AiChatReasoningAccordion`, `AiChatToolCallCard`. [AI Chat Guide (`../extensions/docs/aichat.md`)](../extensions/docs/aichat.md) |
| **`:extensions:ui:remote`** | Auto-wires `:remote` companions (`svg`, `canvas2d`, `canvas3d`, `media`) | `remote()` | `:common` + `knode:modules:net` + `knode:extensions:binarycodecs` | Component-level remoting (`RemoteUiServer`, `RemoteUiClient`, `RemoteFragment`, `RemoteConnectFragment`, `RemoteClientComponentFactory`, `TitleCapabilities` relay — zero pixel transmission). [Remote UI Guide (`remote.md`)](./remote.md) · [Extension Reference (`../extensions/docs/remote.md`)](../extensions/docs/remote.md) |

---

## 2. Auto-Wired `:alien` & `:remote` Companion Modules

Whenever `alien()` (or Desktop `webView()`) or `remote()` is active alongside media/graphics extensions, `GenericUiExtensionsConfig` automatically adds the matching companion module on target source sets and registers its provider in `GenericUiAppDescriptor`:

| Extension | Companion `:alien` Module | Companion `:remote` Module |
| :--- | :--- | :--- |
| **`:extensions:graphics:svg`** | `:extensions:graphics:svg:alien` (`SvgAlienExtension`) | `:extensions:graphics:svg:remote` (`SvgRemoteExtension`) |
| **`:extensions:graphics:canvas2d`** | `:extensions:graphics:canvas2d:alien` (`Canvas2DAlienExtension`) | `:extensions:graphics:canvas2d:remote` (`Canvas2DRemoteExtension`) |
| **`:extensions:graphics:canvas3d`** | `:extensions:graphics:canvas3d:alien` (`Canvas3DAlienExtension`) | `:extensions:graphics:canvas3d:remote` (`Canvas3DRemoteExtension`) |
| **`:extensions:media:media`** | `:extensions:media:media:alien` (`MediaAlienExtension`) | `:extensions:media:media:remote` (`MediaRemoteExtension`) |

---

## 3. Enabling Extensions in `build.gradle.kts`

```kotlin
genericui {
    backends {
        all()
    }
    extensions {
        dsl()              // Enables :extensions:ui:dsl + 17 companion :dsl modules for enabled extensions
        gpu()
        gpuProcess()       // Isolated desktop -gpu subprocess
        imageProcessing()
        svg()              // Enables :extensions:graphics:svg (+ :dsl, :alien, :remote when active)
        overlay()          // Enables :extensions:ui:overlay (+ :dsl)
        pip()              // Enables :extensions:ui:pip -> overlay
        schema()           // Enables :extensions:data:schema (+ :dsl) + @SchemaData codegen
        ipc()              // Enables knode:extensions:ipc ONLY on Desktop + Android
        serviceWorker {    // Enables :extensions:system:serviceworker (+ knode:extensions:ipc)
            autostart = true
            openWindowOnLaunch = true
        }
        daemonGui {        // Enables :extensions:system:daemongui -> serviceWorker + schema + remote
            daemonId = "studio-daemon"
            enableRemoteBridge = true
        }
        media()            // Enables :extensions:media:media -> overlay + schema
        mediaControls()    // Enables :extensions:media:mediacontrols
        webView {          // Enables :extensions:ui:webview (+ Desktop -wv subprocess)
            enableCanvas2D = true
            enableWebGL = true
            enableMedia = true
            enableSvg = true
            enableWebAudio = true
        }
        webViewDevTools()  // Enables :extensions:ui:webviewdevtools -> webView
        wysiwyg()          // Enables :extensions:ui:wysiwyg (+ :dsl)
        codeEditor()       // Enables :extensions:ui:codeeditor -> wysiwyg (+ :dsl)
        aiChat()           // Enables :extensions:ui:aichat -> codeeditor -> wysiwyg (+ :dsl)
        threeJs()          // Enables :extensions:graphics:threejs -> canvas3d -> gpu
        box2d()            // Enables :extensions:physics:box2d (Vulkan compute + CPU fallback)
        box3d()            // Enables :extensions:physics:box3d (Vulkan compute + CPU fallback)
        gamepad()          // Enables :extensions:game:gamepad
        engine()           // Enables :extensions:game:engine -> gamepad (+ :dsl)
        engine2d()         // Enables :extensions:game:engine2d -> engine + canvas2d + box2d (+ :dsl)
        engine3d()         // Enables :extensions:game:engine3d -> engine + threejs + box3d (+ :dsl)
        alien()            // Enables :extensions:ui:alien -> canvas2d (+ :dsl + active :alien companions)
        remote()           // Enables :extensions:ui:remote (+ active :remote companions)
    }
}
```

On native desktop targets (`macosArm64`, `linuxX64`, `linuxArm64`, `mingwX64`), each enabled extension (`libgenericui-ext-<ext>.{dylib,so}` / `genericui-ext-<ext>.dll`), companion `:dsl`/`:alien`/`:remote` module (`libgenericui-ext-<ext>-{dsl,alien,remote}.*`), and `libnjs` / `njs.dll` (only when `webView()` or `threeJs()` is enabled) is linked as an independent shared library and staged only when enabled. On Swing, Android, iOS, iPadOS, and Web, extensions are linked into the application package automatically (and Desktop builds emit separate secondary executables for `@MainServiceWorker` `serviceworker` daemons, `gpuProcess()` `${baseName}-gpu`, and `webView()` `${baseName}-wv` worker subprocesses, while Swing launches `GeneratedSwingServiceWorkerMain`, `GeneratedSwingGpuProcessMain`, and `GeneratedSwingWebViewWorkerMain` from the main JAR).
