# GenericUI First-Party Extensions Guide

> **Root Repository**: [**GenericUI (`../README.md`)**](../README.md) | **Master Docs Index**: [**`docs/README.md`**](./README.md)  
> **Related Guides**: [Gamepad & UI Navigation (`gamepad.md`)](./gamepad.md) · [2D & 3D Game Engines (`game-engines.md`)](./game-engines.md) · [Remote UI (`remote.md`)](./remote.md) · [Extensions Submodule (`../extensions/README.md`)](../extensions/README.md) · [Hybrid Layouts & Helpers (`layouts-and-helpers.md`)](./layouts-and-helpers.md) · [Gradle Plugin (`gradle-plugin.md`)](./gradle-plugin.md) · [SourceSets (`sourcesets.md`)](./sourcesets.md) · [Platform Backends (`backends.md`)](./backends.md) · [Media & Canvases (`media-and-canvases.md`)](./media-and-canvases.md) · [`lib/knode` Architecture (`../lib/knode/ARCHITECTURE.md`)](../lib/knode/ARCHITECTURE.md)

GenericUI includes **41 First-Party Primary Extension Modules** across **9 categories**—plus **17 companion `:dsl` modules**, **4 companion `:alien` modules**, **5 companion `:remote` modules**, and **18 companion `:webview` modules** (17 `*:webview` + `:extensions:ui:webview:websockets`) (`= 85` extension Gradle projects inside `KNOWN_GENERICUI_MODULES`'s **94** library/test modules and **97** total Gradle projects in `settings.gradle.kts`). Every extension is a **Single Consolidated KMP Project** (no nested Project-of-Projects subtrees).

When enabled in `genericui { extensions { ... } }`, the GenericUI Gradle plugin automatically resolves transitive extension dependencies, wires `lib/knode` dependencies (`knode:extensions:ipc`, `knode:extensions:binarycodecs`, `knode:extensions:htmlparser`, `knode:extensions:websockets:client`), auto-adds & auto-registers the 4 `:alien` companion modules when `alien()` (or Desktop `webView()`) is active, the 5 `:remote` companion modules when `remote()` is active, and the **18 `:webview` companion modules** (`WebViewExtensionContributor` + `WebViewFeaturePluginRegistry`) on Desktop with **bidirectional auto-inclusion** (enabling an underlying extension or KNode WebSockets alongside `webView()` auto-enables its `:webview` companion unless explicitly disabled with `enableX = false`; setting `enableX = true` inside `webView { ... }` auto-enables the underlying extension and its `:webview` companion). It also executes compile-time codegen SPI contributors (`PipExtensionContributor`, `SchemaExtensionContributor`, `ServiceWorkerExtensionContributor`, `WebViewExtensionContributor`, `WebViewDevToolsExtensionContributor`, `GpuProcessExtensionContributor`, `Box2dExtensionContributor`, `Box3dExtensionContributor`, `RemoteExtensionContributor`, `DaemonGuiExtensionContributor`, `WysiwygExtensionContributor`, `Text2SpeechExtensionContributor`, `PushNotificationsExtensionContributor`, `NotificationsExtensionContributor`, `ServiceNotificationsExtensionContributor`), installs extension providers inside the generated `GenericUiAppDescriptor.providerInstallers`, and passes `-Dgenericui.appDescriptorClass=<genPkg>.GeneratedSwingAppDescriptor` (and `GeneratedAndroidAppDescriptor`) to `jestElectricRunnerSwing` / `jestElectricRunnerAndroid` tasks (`KJestExecTask`) so `SwingJestElectricRunnerNativeImpl` and internal `RoboElectricBootstrapMain` install all extension providers and resource registries automatically—while **failing fast** (`IllegalStateException` / `UnsupportedOperationException` / `UnsupportedBackendCapabilityException`) whenever a required runtime capability or platform provider is absent rather than falling back to silent stubs.

---

## 1. Categorized Extension Index & Documentation

### Category 1 — Graphics (`:extensions:graphics:*`)

| Extension Module | Companion Modules | DSL Call | Transitive Dependencies | Key Classes & Dedicated Guide |
| :--- | :--- | :--- | :--- | :--- |
| **`:extensions:graphics:gpu`** | *(Core GPU API)* | `gpu()` | `:common` | `GpuDevice`, `GpuComputeFactory`, `SoftwareVulkanComputeContext`, `GpuOffscreenContext`, `VKContext` (Vulkan 1.2+ SPIR-V & Compute primary, MoltenVK on Apple), `GLContext` (OpenGL ES 3.0+ fallback, Google ANGLE on Windows). [GPU Guide (`../extensions/docs/gpu.md`)](../extensions/docs/gpu.md) |
| **`:extensions:graphics:gpuprocess`** | *(Desktop `-gpu` Subprocess)* | `gpuProcess()` / `gpuProcess { ... }` | `:extensions:graphics:gpu` + `knode:extensions:ipc` | `GpuProcessExtension`, `GpuProcessManager`, `GpuProcessClient`, `GpuServiceEngine`, `GpuCommandEncoder`, `GpuSharedSurfaceRing`, `${baseName}-gpu` / `GeneratedSwingGpuProcessMain`, 256-bit auth, watchdog, and `VULKAN` $\to$ `ANGLE_GLES` $\to$ `SWIFTSHADER` $\to$ `CPU_FALLBACK` recovery. [GPU Process Guide (`../extensions/docs/gpuprocess.md`)](../extensions/docs/gpuprocess.md) |
| **`:extensions:graphics:imageprocessing`** | *(Fluent Pipeline)* | `imageProcessing()` | `:extensions:graphics:gpu` | `GpuImageProcessor`, `GpuImageFilterChain`, `GpuImageKernel`, `GpuHistogramAnalyzer` operating on `:common`'s `ImageBuffer`. [Image Processing Guide (`../extensions/docs/imageprocessing.md`)](../extensions/docs/imageprocessing.md) |
| **`:extensions:graphics:svg`** | `:dsl`, **`:alien`**, **`:remote`**, **`:webview`** | `svg()` | `:common` + `knode:extensions:htmlparser` | `Svg`, `SvgElement`, `SvgDefs`, `SvgPath`, `SvgDocumentParser`, `SvgXmlSerializer`, `SvgSoftwareRasterizer`, `SystemSvgProvider`, `WebSvgProvider`, `SvgAlienExtension`, `SvgRemoteExtension`, `SvgWebViewExtension`. [SVG Guide (`../extensions/docs/svg.md`)](../extensions/docs/svg.md) |
| **`:extensions:graphics:canvas2d`** | `:dsl`, **`:alien`**, **`:remote`** | `canvas2d()` | `:extensions:graphics:gpu`, `imageprocessing`, `:extensions:ui:overlay` | `Canvas2D`, `ScrollCanvas2D`, `Canvas2DContext`, `CurveEditor`, `Canvas2DOverlayHost`, `ScrollCanvas2DOverlayHost`, fail-fast `Canvas2DExtension`, `Canvas2DAlienExtension`, `Canvas2DRemoteExtension`. [Canvas2D Guide (`../extensions/docs/canvas2d.md`)](../extensions/docs/canvas2d.md) |
| **`:extensions:graphics:canvas3d`** | `:dsl`, **`:alien`**, **`:remote`**, **`:webview`** | `canvas3d()` | `:extensions:graphics:gpu`, `canvas2d`, `:extensions:ui:overlay` | `Canvas3D`, `Canvas3DConfig`, fail-fast `Canvas3DRegistry`, `ScrollCanvas3D`, `Canvas3DOverlayHost`, `Canvas3DAlienExtension`, `Canvas3DRemoteExtension`, `Canvas3DWebViewExtension`. [Canvas3D Guide (`../extensions/docs/canvas3d.md`)](../extensions/docs/canvas3d.md) |
| **`:extensions:graphics:threejs`** | `:dsl` | `threeJs()` | `:extensions:graphics:gpu`, `canvas3d` | `Scene`, `PerspectiveCamera`, `WebGLRenderer`, `Mesh`, `BufferGeometry`, `MeshStandardMaterial`, `DirectionalLight`, `OrbitControls`. [Three.js Guide (`../extensions/docs/threejs.md`)](../extensions/docs/threejs.md) |
| **`:extensions:graphics:xr`** | **`:webview`** | `xr()` | `:common` | `XrSessionManager`, `XrSession`, `XrSessionMode`, `XrFrame`, `XrViewerPose`, `XrView`, `XrInputSource`, `XrExtension`, `XrUnsupportedException`, `XrWebViewExtension`. |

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
| **`:extensions:game:gamepad`** | **`:webview`** | `gamepad()` | `:common` **only** | Unified Switch Pro/Joy-Con, DualSense/DualShock 4, & Xbox controller input (`GamepadManager`, `ControllerHardwareProfile`, `GamepadLayoutMapper`), `SixAxisSensorFusion` + bias calibration, Switch HD Rumble / Home LED, DualSense adaptive triggers / touchpad / lightbar, Xbox impulse triggers, `GamepadWebViewExtension`, and zero-config `enableGamepadUiNavigation(...)` (`GamepadUiNavigator`). [Gamepad Guide (`gamepad.md`)](./gamepad.md) |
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
| **`:extensions:media:media`** | `:dsl`, **`:alien`**, **`:remote`**, **`:webview`** | `media()` | `:extensions:ui:overlay`, `:extensions:data:schema` (`libvlc` on native desktop, `libvlcj` on JVM Swing, native on Mobile/Web) | `VideoPlayer`, `VideoFragment : OverlayStageProvider`, `AudioPlayer`, `AudioAnalyzer` *(unified HTML5 media + WebAudio)*, **`SeekBar : StyledSlider`**, **`ExpandingVolumeSlider : Composite`**, `MediaExtension`, `VlcConfiguration` (`@SchemaData`), `WebVttSrtParser`, `VideoOverlayHost`, `MediaAlienExtension`, `MediaRemoteExtension`, `MediaWebViewExtension`. [Media Guide (`../extensions/docs/media.md`)](../extensions/docs/media.md) |
| **`:extensions:media:mediacontrols`** | *(Core API only)* | `mediaControls()` | `:common` **only** | `MediaControlsSession`, `MediaControlMetadata`, `MediaControlsRegistry`, `DefaultPlatformMediaControlsFactory`. [Media Controls Guide (`../extensions/docs/mediacontrols.md`)](../extensions/docs/mediacontrols.md) |
| **`:extensions:media:capture`** | **`:webview`** | `mediaCapture()` | `:common` | `MediaCaptureManager`, `MediaCaptureConstraints`, `MediaDeviceDescriptor`, `CapturedMediaTrack`, `MediaRecordingSession`, `MediaCaptureExtension`, `MediaCaptureWebViewExtension`. |
| **`:extensions:media:speech2text`** | **`:webview`** | `speech2text()` / `speech2Text()` | `:common` | `SpeechRecognizer`, `SpeechRecognitionConfig`, `SpeechRecognitionEvent`, `SpeechGrammar`, `Speech2TextExtension`, `Speech2TextWebViewExtension`. |
| **`:extensions:media:text2speech`** | **`:remote`**, **`:webview`** | `text2speech()` | `:common` (+ Linux `knode:modules:child-process`) | `Text2Speech`, `Text2SpeechEngine`, `SpeechOptions`, `Text2SpeechCapabilities`, `Text2SpeechUnsupportedException`, `Text2SpeechRemoteExtension`, `Text2SpeechWebViewExtension` (native OS TTS obeying defaults, Linux `espeak-ng`/`espeak` probe, Curses fail-fast, Android `<queries>`). [Text-to-Speech Guide (`../extensions/docs/text2speech.md`)](../extensions/docs/text2speech.md) |

---

### Category 5 — Network (`:extensions:network:*`) & Category 6 — Device (`:extensions:device:*`)

| Extension Module | Companion Modules | DSL Call | Transitive Dependencies | Key Classes & Dedicated Guide |
| :--- | :--- | :--- | :--- | :--- |
| **`:extensions:network:webrtc`** | **`:webview`** | `webRtc()` / `webrtc()` | `:common` | `WebRtcPeerManager`, `RtcPeerConnection`, `RtcConfiguration`, `RtcDataChannel`, `RtcMediaTrack`, `SdpParser`, `StunCodec`, `DtlsTransportSession`, `WebRtcExtension`, `WebRtcWebViewExtension`. |
| **`:extensions:device:location`** | **`:webview`** | `location()` | `:common` | `LocationManager`, `GeolocationPositionData`, `GeolocationCoords`, `DeviceOrientationData`, `DeviceMotionData`, `SensorSample`, `LocationExtension`, `LocationWebViewExtension`. |
| **`:extensions:device:bluetooth`** | **`:webview`** | `bluetooth()` | `:common` | `BluetoothManager`, `BluetoothDeviceInfo`, `BluetoothDeviceChooser`, `BluetoothGattServiceInfo`, `BluetoothGattCharacteristicInfo`, `BluetoothExtension`, `BluetoothWebViewExtension`. |
| **`:extensions:device:usb`** | **`:webview`** | `usb()` | `:common` | `UsbManager`, `UsbDeviceInfo`, `UsbDeviceChooser`, `UsbConfigurationInfo`, `UsbTransferResult`, `UsbExtension`, `UsbWebViewExtension`. |

---

### Category 7 — Data & Meta-Schema (`:extensions:data:*`)

| Extension Module | Companion Modules | DSL Call | Transitive Dependencies | Key Classes & Dedicated Guide |
| :--- | :--- | :--- | :--- | :--- |
| **`:extensions:data:schema`** | `:dsl` | `schema()` | `:common` **only** | `ObjectSchema`, 12 typed field specs + groups (`SchemaAsyncGroupSpec`), `visibleWhen`/`enabledWhen`, `SchemaPreset`, `SchemaLayoutMode` (`STACKED`, `RESPONSIVE_GRID`, `COMPACT_INLINE`, `TABBED`), `SchemaForm`, `SchemaModal`, `@SchemaData` + `@SchemaField(..., legacyKeys = ...)` + `@SchemaVisibleWhen` codegen (`SchemaExtensionContributor`), `SchemaCustomFieldRenderer` / `SchemaRegistry`, `SchemaJsonCodec`, `SchemaPreferenceCodec`. [Schema Guide (`../extensions/docs/schema.md`)](../extensions/docs/schema.md) |

---

### Category 8 — System, Notifications, Daemon Supervision, & Background Services (`:extensions:system:*`)

> [!NOTE]
> **IPC Migrated to `lib/knode` (`knode:extensions:ipc`)**: GenericUI's former `:extensions:system:ipc` module has been migrated into [`lib/knode` (`knode:extensions:ipc`)](../lib/knode/ARCHITECTURE.md). Calling `ipc()` in `genericui { extensions { ... } }` now wires `knode:extensions:ipc` directly alongside `knode:extensions:binarycodecs`.

| Extension Module | Companion Modules | DSL Call | Transitive Dependencies | Key Classes & Dedicated Guide |
| :--- | :--- | :--- | :--- | :--- |
| **`:extensions:system:serviceworker`** | **`:webview`** | `serviceWorker()` / `serviceWorker { ... }` | `:common` + `knode:extensions:ipc` (Desktop/Android) | `ServiceWorker`, `@MainServiceWorker`, `ServiceWorkerOptions`, `ServiceWorkerExtension` (**honestly `isSupported = false` on iOS & iPadOS with zero simulation**), `@ServiceWorkerMessage` codegen + `ServiceWorkerCodecRegistry`, `ServiceWorkerChannel`, `ServiceWorkerFragmentBinding.getOrCreate(...)`, `ServiceWorkerWebViewExtension`, desktop secondary `serviceworker` executable + tray/autostart/`openWindowOnLaunch`, Android `GeneratedAndroidServiceWorkerService`, and Web `./serviceworker.js` + `${appBaseName}.sw.js\|wasm`. [Service Worker Guide (`../extensions/docs/serviceworker.md`)](../extensions/docs/serviceworker.md) |
| **`:extensions:system:notifications`** | **`:webview`** | `notifications()` / `notifications { ... }` | `:common` **only** *(OS-independent local notifications; zero `serviceworker` or `ipc` dependency)* | `Notifications`, `NotificationsExtension`, `NotificationOptions`, `LocalNotification`, `LocalNotificationChannel`, `NotificationAction`, `NotificationInteractionKind`, `NotificationInteractionEvent`, `NotificationsUnsupportedException`, `NotificationsWebViewExtension`. [Notifications Guide (`../extensions/docs/notifications.md`)](../extensions/docs/notifications.md) |
| **`:extensions:system:servicenotifications`** | *(Core API only)* | `serviceNotifications()` / `serviceNotifications { ... }` | `:extensions:system:notifications` + `:extensions:system:serviceworker` | `ServiceNotificationsExtension` (`isSupported = ServiceWorkerExtension.isSupported && NotificationsExtension.isSupported`, honestly `false` on iOS/iPadOS), `@MainNotificationPoller`, `NotificationPoller`, `NotificationPollContext`, `NotificationPollingPolicy`, `PolledNotification`, `PollingNotificationServiceWorkerModule`, `ServiceNotificationsUnsupportedException`. [Service Notifications Guide (`../extensions/docs/servicenotifications.md`)](../extensions/docs/servicenotifications.md) |
| **`:extensions:system:pushnotifications`** | **`:webview`** | `pushNotifications()` / `pushNotifications { ... }` | `:common` | `PushNotifications`, `PushNotificationsExtension`, `@MainPushHandler`, `PushMessage`, `PushRegistration`, `PushNotificationAction`, `PushNotificationCategory`, `WebPushKeys`, `PushNotificationsWebViewExtension`. |
| **`:extensions:system:webauthn`** | **`:webview`** | `webAuthn()` / `webauthn()` | `:common` | `WebAuthnManager`, `WebAuthnCredential`, `WebAuthnCreateOptions`, `WebAuthnGetOptions`, `WebAuthnAttestationResponse`, `WebAuthnAssertionResponse`, `WebAuthnExtension`, `WebAuthnUnsupportedException`, `WebAuthnWebViewExtension`. |
| **`:extensions:system:payments`** | **`:webview`** | `payments()` | `:common` | `PaymentRequestManager`, `PaymentMethodData`, `PaymentDetailsInit`, `PaymentResponse`, `PaymentHandler`, `PaymentsExtension`, `PaymentsUnsupportedException`, `PaymentsWebViewExtension`. |
| **`:extensions:system:daemongui`** | *(Core API only)* | `daemonGui()` / `daemonGui { ... }` | `:extensions:system:serviceworker`, `:extensions:data:schema`, `:extensions:ui:remote` + `knode:extensions:ipc` | `DaemonGuiExtension`, `DaemonGuiServiceWorker`, `DaemonSupervisor` (11 `DaemonLifecycleState`s + backoff restart), `DaemonIpcBridge`, co-bundled daemon executable support (`coBundleDaemon`), `DaemonTrayManager`, `DaemonDashboardFragment`, `DaemonSettingsFragment`, `DaemonLogViewerFragment`, `DaemonCursesSession`, `DaemonRemoteBridge`. [DaemonGui Guide (`../extensions/docs/daemongui.md`)](../extensions/docs/daemongui.md) |

---

### Category 9 — UI, Overlays, PiP, WebView, DevTools, WYSIWYG, Editor, AI, & Remote (`:extensions:ui:*`)

| Extension Module | Companion Modules | DSL Call | Transitive Dependencies | Key Classes & Dedicated Guide |
| :--- | :--- | :--- | :--- | :--- |
| **`:extensions:ui:dsl`** | Enables 17 companion `:dsl` modules for active extensions | `dsl()` | `:common` | Declarative Kotlin UI, hybrid layout (`HybridLayoutDsl.kt`), style/Bootstrap builders (`DslStyleAndBootstrapBuilders.kt`), hardware `backdropFilter` on `StyledButton` + `StyledContainer`, and MVC helpers (`MvcModel`, `MvcView`, `MvcController`). [DSL Guide (`../extensions/docs/dsl.md`)](../extensions/docs/dsl.md) |
| **`:extensions:ui:overlay`** | `:dsl` | `overlay()` | `:common` **only** | Pure background-free `LayeredContainer` overlay chrome + `overlay/style.scss` & raw `theme.scss` template: `OverlayHost`, `OverlayHostBox`, `AbstractOverlay`, `FadingOverlay`, `Overlay`, `OverlayIcons`, `OverlayControlButton`, `AutoHideController`, `OverlayInputRouter`. [Overlay Guide (`../extensions/docs/overlay.md`)](../extensions/docs/overlay.md) |
| **`:extensions:ui:pip`** | *(Core API only)* | `pip()` | `:extensions:ui:overlay`, `:common` | `@PiPCompatible`, `FragmentPipHelper`, `FragmentPipRegistry`, `PipRegistry`, `PipControlOverlay`, `ComponentReparentSlot`, `AndroidPipBackend`, `IosPipBackend`, `DesktopFloatingPipBackend` / `SwingFloatingPipBackend`, and `WebPipBackend`. [PiP Guide (`../extensions/docs/pip.md`)](../extensions/docs/pip.md) |
| **`:extensions:ui:alien`** | `:dsl` | `alien()` | `:extensions:graphics:canvas2d`, `imageprocessing` *(auto-adds `:alien` companions)* | Self-rendered CSS L4 (`@layer`, nesting, `color-mix()`, `@supports`), Shadow DOM (`attachShadow`, `<slot>`), SDF box-shadows, & Bootstrap 5.3 `Canvas2D` UI engine (`AlienContainer`, `AlienFragment`, `AlienScrollFragment`, `AlienFragmentHostFragment`, `UnalienContainer`, [`IAlien`](../extensions/ui/alien/src/commonMain/kotlin/com/nexustools/genericui/ext/alien/IAlien.kt)), verified by `:tools:alien-parity-harness`, with native DOM pass-through on `:web`. [Alien Guide (`../extensions/docs/alien.md`)](../extensions/docs/alien.md) |
| **`:extensions:ui:webview`** | `:dsl`, **`:websockets`** *(plus 17 modular `*:webview` companions)* | `webView()` / `webView { ... }` | `:common` + `knode:extensions:fetchcache` (+ Desktop lightweight core: `alien`, `canvas2d`, `canvas2d:alien`, `gpuprocess` [default `true`], `svg` [default `true`] + `svg:webview`, `knode:extensions:ipc`, `lib/NJS`; optional capabilities plug in via `WebViewFeaturePluginRegistry`) | `WebView` (`clearHttpCache()`), `WebViewConfig`, `WebViewHttpCacheConfig` (`<userCacheDir>/<appName>/webview-http`), `WebResourceLoader` (`FetchCache` + `FsFetchCacheStore` + `WebCookieJar`), `WebViewThemeResolver`, `WebViewCapabilities`, `WebViewEngineType` (`ALIEN_NJS` isolated per-instance OS worker `${baseName}-wv(.exe)` / `GeneratedSwingWebViewWorkerMain` + `NJS` ES2020+ over `knode:extensions:ipc`; `android.webkit.WebView` on Android; `WKWebView` on iOS; `<iframe>` on Web), `WebViewFeaturePlugin`, `WebViewFeaturePluginRegistry`. [WebView Guide (`../extensions/docs/webview.md`)](../extensions/docs/webview.md) |
| **`:extensions:ui:webviewdevtools`** | *(Core UI panels)* | `webViewDevTools()` / `devtools()` | `:extensions:ui:webview` | `WebViewDevToolsFragment`, `WebViewDevToolsController`, `WebViewDevToolsHost`, `DevToolsProtocolClient`, `DevToolsDockMode` (`RIGHT`, `BOTTOM`, `DETACHED_WINDOW`, `HIDDEN`), Elements, Console, Network, Sources, Application (cookies/storage), Performance & Memory (`DevToolsPerformanceSnapshot`). [DevTools Guide (`../extensions/docs/webviewdevtools.md`)](../extensions/docs/webviewdevtools.md) |
| **`:extensions:ui:wysiwyg`** | `:dsl` | `wysiwyg()` | `:common` **only** *(zero `canvas2d` / `gpu`)* | Pure-GenericUI `Composite` editors (`WysiwygField`, `WysiwygEditor`, `WysiwygToolbar`, `WysiwygDocument`, `WysiwygTextDecorator`, `WysiwygHtmlCodec`, `WysiwygMarkdownCodec`). [WYSIWYG Guide (`../extensions/docs/wysiwyg.md`)](../extensions/docs/wysiwyg.md) |
| **`:extensions:ui:codeeditor`** | `:dsl` | `codeEditor()` | `:extensions:ui:wysiwyg` *(zero `canvas2d` / `gpu`)* | `IdeCodeEditor` rewritten atop `WysiwygEditor` (`WysiwygEditMode.PROGRAMMATIC_STYLED`, `CodeSyntaxWysiwygDecorator`) with syntax highlighting, gutter, folding, minimap, autocomplete, and diagnostics. [CodeEditor Guide (`../extensions/docs/codeeditor.md`)](../extensions/docs/codeeditor.md) |
| **`:extensions:ui:aichat`** | `:dsl` | `aiChat()` | `:extensions:data:schema` + `knode:extensions:aitooling` + `knode:extensions:schema` | `AiChatContainer` (with single-placement `bindHeaderActionsToTitleBar`), `AIChatSession`, `AiToolExecutor`, `@SchemaData` tool & config descriptors, `AiChatMessageView`, `AiChatReasoningAccordion`, `AiChatToolCallCard`. [AI Chat Guide (`../extensions/docs/aichat.md`)](../extensions/docs/aichat.md) |
| **`:extensions:ui:remote`** | Auto-wires `:remote` companions (`svg`, `canvas2d`, `canvas3d`, `media`) | `remote()` | `:common` + `knode:modules:net` + `knode:extensions:binarycodecs` | Component-level remoting (`RemoteUiServer`, `RemoteUiClient`, `RemoteFragment`, `RemoteConnectFragment`, `RemoteClientComponentFactory`, `TitleCapabilities` relay — zero pixel transmission). [Remote UI Guide (`remote.md`)](./remote.md) · [Extension Reference (`../extensions/docs/remote.md`)](../extensions/docs/remote.md) |

---

## 2. Auto-Wired `:alien`, `:remote`, & `:webview` Companion Modules

### `:alien` & `:remote` Companions

Whenever `alien()` (or Desktop `webView()`) or `remote()` is active alongside media/graphics extensions, `GenericUiExtensionsConfig` automatically adds the matching companion module on target source sets and registers its provider in `GenericUiAppDescriptor`:

| Extension | Companion `:alien` Module | Companion `:remote` Module |
| :--- | :--- | :--- |
| **`:extensions:graphics:svg`** | `:extensions:graphics:svg:alien` (`SvgAlienExtension`) | `:extensions:graphics:svg:remote` (`SvgRemoteExtension`) |
| **`:extensions:graphics:canvas2d`** | `:extensions:graphics:canvas2d:alien` (`Canvas2DAlienExtension`) | `:extensions:graphics:canvas2d:remote` (`Canvas2DRemoteExtension`) |
| **`:extensions:graphics:canvas3d`** | `:extensions:graphics:canvas3d:alien` (`Canvas3DAlienExtension`) | `:extensions:graphics:canvas3d:remote` (`Canvas3DRemoteExtension`) |
| **`:extensions:media:media`** | `:extensions:media:media:alien` (`MediaAlienExtension`) | `:extensions:media:media:remote` (`MediaRemoteExtension`) |
| **`:extensions:media:text2speech`** | — | `:extensions:media:text2speech:remote` (`Text2SpeechRemoteExtension`) |

### Desktop `:webview` Feature Companions (`WebViewExtensionContributor` + `WebViewFeaturePluginRegistry`)

On Desktop targets (`WINDOWS`, `MACOS`, `GTK`, `KDE`, `SWING`), `WebViewExtensionContributor` wires the **18 `:webview` companion modules** bidirectionally:
- Setting `webView { enableX = true }` auto-enables the underlying extension and its `:webview` companion.
- Enabling an underlying GenericUI extension (or `knode` WebSockets) alongside `webView()` auto-enables `webView.enableX` and wires its `:webview` companion unless explicitly suppressed (`enableX = false`).

| Underlying Extension | Companion `:webview` Module | `GenericUiWebViewExtensionSpec` Flag (Default) | Desktop Plugin Registrar (`pluginRegistrarFqn`) |
| :--- | :--- | :--- | :--- |
| **`:extensions:graphics:svg`** | `:extensions:graphics:svg:webview` | `enableSvg` (`true`) | `SvgWebViewExtension` |
| **`:extensions:graphics:canvas3d`** | `:extensions:graphics:canvas3d:webview` | `enableWebGL` (`false`) | `Canvas3DWebViewExtension` |
| **`:extensions:media:media`** | `:extensions:media:media:webview` | `enableMedia` (`false`, unified incl. WebAudio) | `MediaWebViewExtension` |
| **`knode:extensions:websockets:client`** | `:extensions:ui:webview:websockets` | `enableWebSockets` (`false`) | `WebSocketsWebViewExtension` |
| **`:extensions:system:notifications`** | `:extensions:system:notifications:webview` | `enableNotifications` (`false`) | `NotificationsWebViewExtension` |
| **`:extensions:game:gamepad`** | `:extensions:game:gamepad:webview` | `enableGamepad` (`false`) | `GamepadWebViewExtension` |
| **`:extensions:media:text2speech`** | `:extensions:media:text2speech:webview` | `enableText2Speech` (`false`) | `Text2SpeechWebViewExtension` |
| **`:extensions:system:serviceworker`** | `:extensions:system:serviceworker:webview` | `enableServiceWorker` (`false`) | `ServiceWorkerWebViewExtension` |
| **`:extensions:system:pushnotifications`** | `:extensions:system:pushnotifications:webview` | `enablePushNotifications` (`false`) | `PushNotificationsWebViewExtension` |
| **`:extensions:device:location`** | `:extensions:device:location:webview` | `enableLocation` (`false`) | `LocationWebViewExtension` |
| **`:extensions:device:bluetooth`** | `:extensions:device:bluetooth:webview` | `enableBluetooth` (`false`) | `BluetoothWebViewExtension` |
| **`:extensions:device:usb`** | `:extensions:device:usb:webview` | `enableUsb` (`false`) | `UsbWebViewExtension` |
| **`:extensions:media:capture`** | `:extensions:media:capture:webview` | `enableMediaCapture` (`false`) | `MediaCaptureWebViewExtension` |
| **`:extensions:media:speech2text`** | `:extensions:media:speech2text:webview` | `enableSpeech2Text` (`false`) | `Speech2TextWebViewExtension` |
| **`:extensions:network:webrtc`** | `:extensions:network:webrtc:webview` | `enableWebRtc` (`false`) | `WebRtcWebViewExtension` |
| **`:extensions:graphics:xr`** | `:extensions:graphics:xr:webview` | `enableXr` (`false`) | `XrWebViewExtension` |
| **`:extensions:system:webauthn`** | `:extensions:system:webauthn:webview` | `enableWebAuthn` (`false`) | `WebAuthnWebViewExtension` |
| **`:extensions:system:payments`** | `:extensions:system:payments:webview` | `enablePayments` (`false`) | `PaymentsWebViewExtension` |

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
        mediaCapture()     // Enables :extensions:media:capture (+ :webview when webView active)
        speech2text()      // Enables :extensions:media:speech2text (+ :webview when webView active)
        text2speech()      // Enables :extensions:media:text2speech (+ :remote / :webview)
        notifications()    // Enables :extensions:system:notifications (standalone, zero extra deps)
        serviceNotifications() // Enables :extensions:system:servicenotifications -> notifications + serviceWorker
        pushNotifications()    // Enables :extensions:system:pushnotifications (+ :webview)
        location()         // Enables :extensions:device:location (+ :webview)
        bluetooth()        // Enables :extensions:device:bluetooth (+ :webview)
        usb()              // Enables :extensions:device:usb (+ :webview)
        webRtc()           // Enables :extensions:network:webrtc (+ :webview)
        xr()               // Enables :extensions:graphics:xr (+ :webview)
        webAuthn()         // Enables :extensions:system:webauthn (+ :webview)
        payments()         // Enables :extensions:system:payments (+ :webview)
        webView {          // Enables :extensions:ui:webview (+ Desktop -wv subprocess & FetchCache disk cache)
            // Core & Chromium-parity flags default to true:
            enableCanvas2D = true
            enableSvg = true
            enableGpuProcess = true
            enableStorage = true
            enableShadowDom = true
            enableIframes = true
            enableWorkers = true
            httpCacheEnabled = true
            httpCacheSubdirectory = "webview-http"
            httpCacheMaxTotalBytes = 512L * 1024L * 1024L
            httpCacheMaxEntryBytes = 64L * 1024L * 1024L
            // Optional extension-backed features default to false (unified enableMedia includes WebAudio):
            enableMedia = true
            enableWebGL = true
            enableWebSockets = true
            enableNotifications = true
        }
        webViewDevTools()  // Enables :extensions:ui:webviewdevtools -> webView
        wysiwyg()          // Enables :extensions:ui:wysiwyg (+ :dsl)
        codeEditor()       // Enables :extensions:ui:codeeditor -> wysiwyg (+ :dsl)
        aiChat()           // Enables :extensions:ui:aichat -> schema + knode:aitooling + knode:schema (+ :dsl)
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
