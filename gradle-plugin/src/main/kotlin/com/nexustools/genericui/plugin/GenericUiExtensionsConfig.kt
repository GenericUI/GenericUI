package com.nexustools.genericui.plugin

import com.nexustools.knode.gradle.KNodeExtensionsConfig

/**
 * DSL configuration block for first-party GenericUI extension modules across the categorized
 * multiplatform project hierarchy:
 * - **Graphics**: `:extensions:graphics:gpu`, `:extensions:graphics:imageprocessing`,
 *   `:extensions:graphics:canvas2d`, `:extensions:graphics:canvas3d`, `:extensions:graphics:threejs`
 * - **Physics**: `:extensions:physics:box2d`, `:extensions:physics:box3d`
 * - **Game & Input**: `:extensions:game:gamepad`, `:extensions:game:engine`,
 *   `:extensions:game:engine2d`, `:extensions:game:engine3d`
 * - **Media**: `:extensions:media:media`, `:extensions:media:mediacontrols`
 * - **UI**: `:extensions:ui:dsl`, `:extensions:ui:overlay`, `:extensions:ui:alien`,
 *   `:extensions:ui:webview`, `:extensions:ui:codeeditor`, `:extensions:ui:aichat`, `:extensions:ui:pip`
 */
open class GenericUiExtensionsConfig {
    var gpuEnabled: Boolean = false
    var gpuProcessEnabled: Boolean = false
    var gpuProcessExplicitlySet: Boolean = false
    val gpuProcessConfig: GenericUiGpuProcessExtensionSpec = GenericUiGpuProcessExtensionSpec()
    var imageProcessingEnabled: Boolean = false
    var svgEnabled: Boolean = false
    var overlayEnabled: Boolean = false
    var canvas2dEnabled: Boolean = false
    var canvas3dEnabled: Boolean = false
    var mediaEnabled: Boolean = false
    var mediaControlsEnabled: Boolean = false
    var schemaEnabled: Boolean = false
    var ipcEnabled: Boolean = false
    var serviceWorkerEnabled: Boolean = false

    val serviceWorkerConfig: GenericUiServiceWorkerExtensionSpec = GenericUiServiceWorkerExtensionSpec()
    var webViewEnabled: Boolean = false

    val webViewConfig: GenericUiWebViewExtensionSpec = GenericUiWebViewExtensionSpec()
    var webViewDevToolsEnabled: Boolean = false
    val webViewDevToolsConfig: GenericUiWebViewDevToolsExtensionSpec = GenericUiWebViewDevToolsExtensionSpec()
    var wysiwygEnabled: Boolean = false
    var codeEditorEnabled: Boolean = false
    var aiChatEnabled: Boolean = false
    var threeJsEnabled: Boolean = false
    var box2dEnabled: Boolean = false
    val box2dConfig: GenericUiBox2dExtensionSpec = GenericUiBox2dExtensionSpec()
    var box3dEnabled: Boolean = false
    val box3dConfig: GenericUiBox3dExtensionSpec = GenericUiBox3dExtensionSpec()
    var gamepadEnabled: Boolean = false
    var engineEnabled: Boolean = false
    var engine2dEnabled: Boolean = false
    var engine3dEnabled: Boolean = false
    var alienEnabled: Boolean = false
    var pipEnabled: Boolean = false
    var remoteEnabled: Boolean = false
    var daemonGuiEnabled: Boolean = false
    val daemonGuiConfig: GenericUiDaemonGuiExtensionSpec = GenericUiDaemonGuiExtensionSpec()
    var dslEnabled: Boolean = false
    val customModulePaths: LinkedHashSet<String> = linkedSetOf()
    val customDslModulePaths: LinkedHashSet<String> = linkedSetOf()
    val extensionOptions: LinkedHashMap<String, String> = linkedMapOf()

    /**
     * Registers a custom or third-party extension Gradle module path (for example
     * `":extensions:system:serviceworker"`), optionally enabling its companion `:dsl` module.
     */
    @JvmOverloads
    fun custom(modulePath: String, enableDsl: Boolean = false) {
        val trimmed = modulePath.trim()
        if (trimmed.isEmpty()) return
        customModulePaths.add(trimmed)
        if (enableDsl) {
            customDslModulePaths.add(if (trimmed.endsWith(":dsl")) trimmed else "$trimmed:dsl")
        }
    }

    /** Sets a build-time key/value option forwarded to active [com.nexustools.genericui.plugin.spi.GenericUiExtensionContributor]s. */
    fun option(key: String, value: String) {
        val trimmed = key.trim()
        if (trimmed.isNotEmpty()) {
            extensionOptions[trimmed] = value
        }
    }

    /** Alias property for [codeEditorEnabled] (`:extensions:ui:codeeditor`). */
    var useCodeEditor: Boolean
        get() = codeEditorEnabled
        set(value) {
            codeEditor(value)
        }

    /**
     * Includes `:extensions:graphics:gpu` (unified Vulkan primary + OpenGL ES fallback GPU contexts,
     * `GpuDevice`, `GpuOffscreenContext`, `VKContext`, `GLContext`).
     */
    fun gpu(enabled: Boolean = true) {
        gpuEnabled = enabled
    }

    /**
     * Includes and configures `:extensions:graphics:gpuprocess` (shared desktop `-gpu` process with
     * `knode:extensions:ipc` control, DXGI/IOSurface/DMA-BUF/SHM zero-copy presentation, and crash recovery).
     */
    fun gpuProcess(enabled: Boolean = true) {
        gpuProcessEnabled = enabled
        gpuProcessExplicitlySet = true
        gpuProcessConfig.enabled = enabled
        if (enabled) {
            gpu(true)
        }
        syncGpuProcessExtensionOptions()
    }

    fun gpuProcess(configure: org.gradle.api.Action<GenericUiGpuProcessExtensionSpec>) {
        gpuProcessEnabled = true
        gpuProcessExplicitlySet = true
        gpuProcessConfig.enabled = true
        configure.execute(gpuProcessConfig)
        gpu(true)
        syncGpuProcessExtensionOptions()
    }

    fun gpuProcess(configure: GenericUiGpuProcessExtensionSpec.() -> Unit) {
        gpuProcessEnabled = true
        gpuProcessExplicitlySet = true
        gpuProcessConfig.enabled = true
        gpuProcessConfig.configure()
        gpu(true)
        syncGpuProcessExtensionOptions()
    }

    internal fun syncGpuProcessExtensionOptions() {
        val active = gpuProcessEnabled || gpuProcessConfig.enabled || (webViewEnabled && !gpuProcessExplicitlySet)
        val effConfig = if (gpuProcessExplicitlySet) gpuProcessConfig else gpuProcessConfig.apply { enabled = active }
        if (active) {
            extensionOptions.putAll(effConfig.toOptionsMap())
        } else {
            for (k in effConfig.toOptionsMap().keys) {
                extensionOptions.remove(k)
            }
        }
    }

    /**
     * Includes `:extensions:graphics:imageprocessing` (offscreen GPU-accelerated image processing
     * `GpuImageProcessor`, `GpuImageFilterChain`, `GpuImageKernel`). Automatically enables `gpu`.
     */
    fun imageProcessing(enabled: Boolean = true) {
        imageProcessingEnabled = enabled
        if (enabled) {
            gpu(true)
        }
    }

    /**
     * Includes `:extensions:ui:overlay` (`AbstractOverlay`, `OverlayHost`, `OverlayHostBox`,
     * `OverlayElementRegistry`, `AutoHideController`, and `OverlayInputRouter`).
     */
    fun overlay(enabled: Boolean = true) {
        overlayEnabled = enabled
    }

    /**
     * Includes `:extensions:graphics:canvas2d` (`Canvas2D`, `Canvas2DContext`, `CurveEditor`).
     * Automatically enables `imageProcessing` and `overlay`.
     */
    fun canvas2d(enabled: Boolean = true) {
        canvas2dEnabled = enabled
        if (enabled) {
            imageProcessing(true)
            overlay(true)
        }
    }

    /**
     * Includes `:extensions:graphics:canvas3d` (`Canvas3D`, `ScrollCanvas3D`, `Canvas3DOverlayHost`).
     * Automatically enables `gpu`, `canvas2d`, and `overlay`.
     */
    fun canvas3d(enabled: Boolean = true) {
        canvas3dEnabled = enabled
        if (enabled) {
            gpu(true)
            canvas2d(true)
            overlay(true)
        }
    }

    /**
     * Includes `:extensions:media:media` (`VideoPlayer`, `AudioPlayer`, `AudioAnalyzer`, `WebVttSrtParser`).
     * Automatically enables `overlay` and `schema`.
     */
    fun media(enabled: Boolean = true) {
        mediaEnabled = enabled
        if (enabled) {
            overlay(true)
            schema(true)
        }
    }

    /**
     * Includes `:extensions:data:schema` (meta-schema engine, `SchemaForm`, `SchemaModal`,
     * and compile-time `@SchemaData` descriptor code generation).
     * Automatically adds `:extensions:data:schema:dsl` when `dsl(true)` is enabled.
     */
    fun schema(enabled: Boolean = true) {
        schemaEnabled = enabled
    }

    /**
     * Includes `:extensions:system:serviceworker` (`@MainServiceWorker`, `@ServiceWorkerMessage`,
     * foreground/tray background service lifecycle, and typed channel IPC).
     */
    fun serviceWorker(enabled: Boolean = true) {
        serviceWorkerEnabled = enabled
        syncServiceWorkerExtensionOptions()
    }

    /**
     * Includes and configures `:extensions:system:serviceworker` via
     * [GenericUiServiceWorkerExtensionSpec].
     */
    fun serviceWorker(configure: org.gradle.api.Action<GenericUiServiceWorkerExtensionSpec>) {
        serviceWorkerEnabled = true
        configure.execute(serviceWorkerConfig)
        syncServiceWorkerExtensionOptions()
    }

    fun serviceWorker(configure: GenericUiServiceWorkerExtensionSpec.() -> Unit) {
        serviceWorkerEnabled = true
        serviceWorkerConfig.configure()
        syncServiceWorkerExtensionOptions()
    }

    internal fun syncServiceWorkerExtensionOptions() {
        extensionOptions["serviceWorker.autostart"] = serviceWorkerConfig.autostart.toString()
        extensionOptions["serviceWorker.openWindowOnLaunch"] = serviceWorkerConfig.openWindowOnLaunch.toString()
        extensionOptions["serviceWorker.androidForegroundServiceType"] =
            serviceWorkerConfig.androidForegroundServiceType.trim().ifEmpty { "specialUse" }
        extensionOptions["serviceWorker.androidSpecialUseFgsSubtype"] =
            serviceWorkerConfig.androidSpecialUseFgsSubtype.trim()
        val trayIcon = serviceWorkerConfig.trayIcon?.trim().orEmpty()
        if (trayIcon.isNotEmpty()) {
            extensionOptions["serviceWorker.trayIcon"] = trayIcon
        } else {
            extensionOptions.remove("serviceWorker.trayIcon")
        }
        val macosTrayIcon = serviceWorkerConfig.macosTrayIcon?.trim().orEmpty()
        if (macosTrayIcon.isNotEmpty()) {
            extensionOptions["serviceWorker.macosTrayIcon"] = macosTrayIcon
        } else {
            extensionOptions.remove("serviceWorker.macosTrayIcon")
        }
        val localNetDesc = serviceWorkerConfig.macLocalNetworkUsageDescription?.trim().orEmpty()
        if (localNetDesc.isNotEmpty()) {
            extensionOptions["serviceWorker.macLocalNetworkUsageDescription"] = localNetDesc
        } else {
            extensionOptions.remove("serviceWorker.macLocalNetworkUsageDescription")
        }
        val bonjourServices = serviceWorkerConfig.macBonjourServices
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .distinct()
        if (bonjourServices.isNotEmpty()) {
            extensionOptions["serviceWorker.macBonjourServices"] = bonjourServices.joinToString(",")
        } else {
            extensionOptions.remove("serviceWorker.macBonjourServices")
        }
    }

    /**
     * Includes `:extensions:media:mediacontrols` (standalone OS media session & remote command bridge
     * `MediaSessionBridge`, `MediaPlaybackState`, `MediaTrackMetadata`, `MediaRemoteCommand`).
     */
    fun mediaControls(enabled: Boolean = true) {
        mediaControlsEnabled = enabled
    }

    /**
     * Includes `:extensions:graphics:svg` (`Svg`, pure-Kotlin software SVG rasterizer on system targets
     * and native `<svg>` DOM renderer on web targets).
     */
    fun svg(enabled: Boolean = true) {
        svgEnabled = enabled
    }

    /**
     * Enables KNode's `:extensions:ipc` (target-scoped Desktop + Android cross-process IPC runtime;
     * never wired to Web or iOS targets).
     */
    fun ipc(enabled: Boolean = true) {
        ipcEnabled = enabled
    }

    /**
     * Includes `:extensions:ui:webview` (Alien/NJS WebView on desktop/Swing and native WebView on mobile/web).
     */
    fun webView(enabled: Boolean = true) {
        webViewEnabled = enabled
        syncWebViewExtensionOptions()
    }

    /**
     * Includes and configures `:extensions:ui:webview` via [GenericUiWebViewExtensionSpec].
     */
    fun webView(configure: org.gradle.api.Action<GenericUiWebViewExtensionSpec>) {
        webViewEnabled = true
        configure.execute(webViewConfig)
        syncWebViewExtensionOptions()
    }

    fun webView(configure: GenericUiWebViewExtensionSpec.() -> Unit) {
        webViewEnabled = true
        webViewConfig.configure()
        syncWebViewExtensionOptions()
    }

    internal fun syncWebViewExtensionOptions() {
        for ((k, v) in webViewConfig.toOptionsMap()) {
            extensionOptions[k] = v
        }
    }

    /** Includes `:extensions:ui:webviewdevtools` (`WebViewDevToolsFragment` & DOM/CSS/Console/Network/GPU DevTools). */
    fun webViewDevTools(enabled: Boolean = true) {
        webViewDevToolsEnabled = enabled
        webViewDevToolsConfig.enabled = enabled
        if (enabled) {
            webViewEnabled = true
            webViewConfig.enableDevTools = true
            syncWebViewExtensionOptions()
        }
        syncWebViewDevToolsExtensionOptions()
    }

    fun webViewDevTools(configure: org.gradle.api.Action<GenericUiWebViewDevToolsExtensionSpec>) {
        webViewDevToolsEnabled = true
        webViewDevToolsConfig.enabled = true
        configure.execute(webViewDevToolsConfig)
        webViewEnabled = true
        webViewConfig.enableDevTools = true
        syncWebViewExtensionOptions()
        syncWebViewDevToolsExtensionOptions()
    }

    fun webViewDevTools(configure: GenericUiWebViewDevToolsExtensionSpec.() -> Unit) {
        webViewDevToolsEnabled = true
        webViewDevToolsConfig.enabled = true
        webViewDevToolsConfig.configure()
        webViewEnabled = true
        webViewConfig.enableDevTools = true
        syncWebViewExtensionOptions()
        syncWebViewDevToolsExtensionOptions()
    }

    /** Alias for [webViewDevTools]. */
    fun devtools(enabled: Boolean = true) {
        webViewDevTools(enabled)
    }

    /** Alias for [webViewDevTools]. */
    fun devtools(configure: org.gradle.api.Action<GenericUiWebViewDevToolsExtensionSpec>) {
        webViewDevTools(configure)
    }

    /** Alias for [webViewDevTools]. */
    fun devtools(configure: GenericUiWebViewDevToolsExtensionSpec.() -> Unit) {
        webViewDevTools(configure)
    }

    internal fun syncWebViewDevToolsExtensionOptions() {
        if (webViewDevToolsEnabled) {
            extensionOptions.putAll(webViewDevToolsConfig.toOptionsMap())
        } else {
            for (k in webViewDevToolsConfig.toOptionsMap().keys) {
                extensionOptions.remove(k)
            }
        }
    }

    /**
     * Includes `:extensions:ui:wysiwyg` (`WysiwygField`, `WysiwygEditor`, `WysiwygToolbar`,
     * Markdown/HTML codecs, inline/block embedded components; pure GenericUI `:common` only).
     */
    fun wysiwyg(enabled: Boolean = true) {
        wysiwygEnabled = enabled
    }

    /**
     * Includes `:extensions:ui:codeeditor` (`IdeCodeEditor`). Automatically enables `wysiwyg`
     * (with zero `canvas2d` or `gpu` dependencies).
     */
    fun codeEditor(enabled: Boolean = true) {
        codeEditorEnabled = enabled
        if (enabled) {
            wysiwyg(true)
        }
    }

    /**
     * Includes `:extensions:ui:aichat` (`AIChatDrawer`, `AiChatContainer`, `AIChatAgentOrchestrator`).
     * Automatically enables `codeEditor` (and transitively `wysiwyg`, with zero `canvas2d` or `gpu`).
     */
    fun aiChat(enabled: Boolean = true) {
        aiChatEnabled = enabled
        if (enabled) {
            codeEditor(true)
        }
    }

    /**
     * Includes `:extensions:graphics:threejs` (Three.js-style 3D scene graph built atop `Canvas3D`).
     * Automatically enables `gpu` and `canvas3d`.
     */
    fun threeJs(enabled: Boolean = true) {
        threeJsEnabled = enabled
        if (enabled) {
            gpu(true)
            canvas3d(true)
        }
    }

    /**
     * Includes `:extensions:physics:box2d` (pure Kotlin Multiplatform 2D rigid-body physics engine).
     * Automatically enables `canvas2d` and `canvas3d` (and transitively `gpu`), with `enableVulkan = true`.
     */
    fun box2d(enabled: Boolean = true) {
        box2dEnabled = enabled
        box2dConfig.enabled = enabled
        if (enabled) {
            canvas2d(true)
            canvas3d(true)
        }
        syncBoxPhysicsExtensionOptions()
    }

    fun box2d(configure: org.gradle.api.Action<GenericUiBox2dExtensionSpec>) {
        box2dEnabled = true
        box2dConfig.enabled = true
        configure.execute(box2dConfig)
        canvas2d(true)
        canvas3d(true)
        syncBoxPhysicsExtensionOptions()
    }

    fun box2d(configure: GenericUiBox2dExtensionSpec.() -> Unit) {
        box2dEnabled = true
        box2dConfig.enabled = true
        box2dConfig.configure()
        canvas2d(true)
        canvas3d(true)
        syncBoxPhysicsExtensionOptions()
    }

    /**
     * Includes `:extensions:physics:box3d` (pure Kotlin Multiplatform 3D rigid-body physics engine).
     * Automatically enables `canvas3d` and `threeJs` (and transitively `gpu`), with `enableVulkan = true`.
     */
    fun box3d(enabled: Boolean = true) {
        box3dEnabled = enabled
        box3dConfig.enabled = enabled
        if (enabled) {
            canvas3d(true)
            threeJs(true)
        }
        syncBoxPhysicsExtensionOptions()
    }

    fun box3d(configure: org.gradle.api.Action<GenericUiBox3dExtensionSpec>) {
        box3dEnabled = true
        box3dConfig.enabled = true
        configure.execute(box3dConfig)
        canvas3d(true)
        threeJs(true)
        syncBoxPhysicsExtensionOptions()
    }

    fun box3d(configure: GenericUiBox3dExtensionSpec.() -> Unit) {
        box3dEnabled = true
        box3dConfig.enabled = true
        box3dConfig.configure()
        canvas3d(true)
        threeJs(true)
        syncBoxPhysicsExtensionOptions()
    }

    internal fun syncBoxPhysicsExtensionOptions() {
        if (box2dEnabled) {
            extensionOptions.putAll(box2dConfig.toOptionsMap())
        } else {
            for (k in box2dConfig.toOptionsMap().keys) {
                extensionOptions.remove(k)
            }
        }
        if (box3dEnabled) {
            extensionOptions.putAll(box3dConfig.toOptionsMap())
        } else {
            for (k in box3dConfig.toOptionsMap().keys) {
                extensionOptions.remove(k)
            }
        }
    }

    /**
     * Includes `:extensions:game:gamepad` (cross-platform game controller, analog axis, trigger,
     * rumble/haptic feedback API).
     */
    fun gamepad(enabled: Boolean = true) {
        gamepadEnabled = enabled
    }

    /**
     * Includes `:extensions:game:engine` (core game loop, ECS/entity lifecycle, fixed timestep,
     * input action mapping, and resource/audio hooks). Automatically enables `gamepad`.
     */
    fun engine(enabled: Boolean = true) {
        engineEnabled = enabled
        if (enabled) {
            gamepad(true)
        }
    }

    /**
     * Includes `:extensions:game:engine2d` (2D game engine host `Game2DCanvasHost`, sprites,
     * cameras, tilemaps, and physics integration). Automatically enables `engine`, `canvas2d`,
     * `imageProcessing`, and `box2d`.
     */
    fun engine2d(enabled: Boolean = true) {
        engine2dEnabled = enabled
        if (enabled) {
            engine(true)
            canvas2d(true)
            imageProcessing(true)
            box2d(true)
        }
    }

    /** Alias for [engine2d]. */
    fun engine2D(enabled: Boolean = true) {
        engine2d(enabled)
    }

    /**
     * Includes `:extensions:game:engine3d` (3D game engine host `Game3DCanvasHost`, scene/camera/lighting
     * integration, and 3D physics). Automatically enables `engine`, `canvas3d`, `threeJs`, and `box3d`.
     */
    fun engine3d(enabled: Boolean = true) {
        engine3dEnabled = enabled
        if (enabled) {
            engine(true)
            canvas3d(true)
            threeJs(true)
            box3d(true)
        }
    }

    /** Alias for [engine3d]. */
    fun engine3D(enabled: Boolean = true) {
        engine3d(enabled)
    }

    /**
     * Includes `:extensions:ui:alien` (self-rendered Bootstrap 5.3 `Canvas2D` UI engine).
     * Automatically enables `canvas2d` (and transitively `imageProcessing` and `gpu`).
     */
    fun alien(enabled: Boolean = true) {
        alienEnabled = enabled
        if (enabled) {
            canvas2d(true)
        }
    }

    /**
     * Includes `:extensions:ui:pip` (cross-platform Picture-in-Picture & overlay transport controls).
     * Automatically enables `overlay`.
     */
    fun pip(enabled: Boolean = true) {
        pipEnabled = enabled
        if (enabled) {
            overlay(true)
        }
    }

    /**
     * Includes `:extensions:ui:remote` and automatically enables companion `:remote` modules
     * (`:extensions:graphics:{svg,canvas2d,canvas3d}:remote`, `:extensions:media:media:remote`)
     * for every matching graphics/media extension enabled on the project.
     */
    fun remote(enabled: Boolean = true) {
        remoteEnabled = enabled
    }

    /**
     * Includes `:extensions:system:daemongui` (`DaemonSupervisor`, `DaemonIpcBridge`, tray,
     * `DaemonSettingsFragment`, `DaemonLogViewerFragment`, `DaemonCursesSession`, and
     * `DaemonRemoteBridge`). Automatically enables `serviceWorker`, `schema`, and `remote`.
     */
    fun daemonGui(enabled: Boolean = true) {
        daemonGuiEnabled = enabled
        daemonGuiConfig.enabled = enabled
        if (enabled) {
            serviceWorker(true)
            schema(true)
            remote(true)
        }
        syncDaemonGuiExtensionOptions()
    }

    /** Includes and configures `:extensions:system:daemongui` via [GenericUiDaemonGuiExtensionSpec]. */
    fun daemonGui(configure: org.gradle.api.Action<GenericUiDaemonGuiExtensionSpec>) {
        daemonGuiEnabled = true
        daemonGuiConfig.enabled = true
        configure.execute(daemonGuiConfig)
        serviceWorker(true)
        schema(true)
        remote(true)
        syncDaemonGuiExtensionOptions()
    }

    fun daemonGui(configure: GenericUiDaemonGuiExtensionSpec.() -> Unit) {
        daemonGuiEnabled = true
        daemonGuiConfig.enabled = true
        daemonGuiConfig.configure()
        serviceWorker(true)
        schema(true)
        remote(true)
        syncDaemonGuiExtensionOptions()
    }

    internal fun syncDaemonGuiExtensionOptions() {
        for (key in com.nexustools.genericui.plugin.spi.DaemonGuiExtensionContributor.let {
            listOf(
                it.OPTION_ENABLED,
                it.OPTION_DAEMON_BINARY_PROJECT,
                it.OPTION_DAEMON_EXECUTABLE_NAME,
                it.OPTION_DAEMON_ID,
                it.OPTION_DAEMON_DISPLAY_NAME,
                it.OPTION_CO_BUNDLE_DAEMON,
                it.OPTION_AUTO_START_ON_LOGIN,
                it.OPTION_IPC_ENDPOINT_NAME,
                it.OPTION_ENABLE_REMOTE_BRIDGE,
                it.OPTION_ENABLE_CURSES_ATTACH,
                it.OPTION_TRAY_ICON,
                it.OPTION_MACOS_TRAY_ICON,
                it.OPTION_OPEN_WINDOW_ON_LAUNCH
            )
        }) {
            extensionOptions.remove(key)
        }
        if (daemonGuiEnabled || daemonGuiConfig.enabled) {
            extensionOptions.putAll(daemonGuiConfig.toOptionsMap())
        }
    }

    /**
     * Includes `:extensions:ui:dsl` (`kotlinx.html`-style in-place component builders and MVC helpers)
     * plus `:dsl` companion modules for every enabled extension.
     */
    fun dsl(enabled: Boolean = true) {
        dslEnabled = enabled
    }

    /** Enables all first-party extension modules. */
    fun enableAll() {
        gpu(true)
        gpuProcess(true)
        imageProcessing(true)
        svg(true)
        overlay(true)
        canvas2d(true)
        canvas3d(true)
        media(true)
        mediaControls(true)
        webView(true)
        webViewDevTools(true)
        wysiwyg(true)
        codeEditor(true)
        aiChat(true)
        threeJs(true)
        box2d(true)
        box3d(true)
        gamepad(true)
        engine(true)
        engine2d(true)
        engine3d(true)
        alien(true)
        pip(true)
        schema(true)
        ipc(true)
        serviceWorker(true)
        remote(true)
        daemonGui(true)
        dsl(true)
    }

    /**
     * Evaluates transitive extension dependencies in case boolean properties were set directly,
     * and returns the ordered list of target-safe common categorized extension module paths
     * (e.g. `":extensions:graphics:gpu"`, `":extensions:game:engine2d"`).
     *
     * Target-scoped modules such as Desktop-only `webView` companion modules are excluded
     * from the common set and returned only by [enabledExtensionModulePathsForTarget].
     */
    fun enabledExtensionModulePaths(): List<String> =
        enabledExtensionModulePathsForTarget(GenericUiVariantScope.COMMON)

    /** Returns `true` when `:extensions:data:schema` is active across common targets (explicit `schema()` or `media()`). */
    fun isCommonSchemaEnabled(): Boolean =
        ":extensions:data:schema" in enabledExtensionModulePathsForTarget(GenericUiVariantScope.COMMON)

    /** Returns `true` when `:extensions:data:schema` is active on Desktop (including transitive `webView()` media/audio). */
    fun isDesktopSchemaEnabled(backends: GenericUiBackendsConfig): Boolean {
        val hasDesktop = backends.windowsEnabled ||
            backends.macosEnabled ||
            backends.gtkEnabled ||
            backends.kdeEnabled ||
            backends.swingConfig.enabled
        return hasDesktop &&
            (":extensions:data:schema" in enabledExtensionModulePathsForTarget(GenericUiVariantScope.DESKTOP_COMMON))
    }

    /** Returns `true` when `:extensions:data:schema` is active on Common or any enabled Desktop target. */
    fun isAnySchemaEnabled(backends: GenericUiBackendsConfig): Boolean =
        isCommonSchemaEnabled() || isDesktopSchemaEnabled(backends)

    /**
     * Returns the ordered list of enabled extension module paths resolved specifically for [targetScope],
     * including Desktop-only Alien + capability companion modules when `webView` is enabled.
     */
    fun enabledExtensionModulePathsForTarget(targetScope: GenericUiVariantScope): List<String> {
        val isDesktop = isDesktopTargetScope(targetScope)
        val isIpcSupported = isIpcSupportedScope(targetScope)
        val webViewDesktopActive = isDesktop && webViewEnabled
        val resolvedEngine3d = engine3dEnabled
        val resolvedEngine2d = engine2dEnabled
        val resolvedBox3d = box3dEnabled || resolvedEngine3d
        val resolvedBox2d = box2dEnabled || resolvedEngine2d
        val resolvedThreeJs = threeJsEnabled || resolvedBox3d || resolvedEngine3d
        val resolvedEngine = engineEnabled || resolvedEngine2d || resolvedEngine3d
        val resolvedGamepad = gamepadEnabled || resolvedEngine
        val resolvedAiChat = aiChatEnabled
        val resolvedCodeEditor = codeEditorEnabled || resolvedAiChat
        val resolvedWysiwyg = wysiwygEnabled || resolvedCodeEditor
        val resolvedAlien = alienEnabled || webViewDesktopActive
        val resolvedPip = pipEnabled
        val resolvedDaemonGui = daemonGuiEnabled || daemonGuiConfig.enabled
        val resolvedRemote = remoteEnabled || resolvedDaemonGui
        val resolvedWebView = webViewEnabled
        val resolvedWebViewDevTools = webViewDevToolsEnabled || webViewDevToolsConfig.enabled && webViewDevToolsEnabled
        val resolvedMedia = mediaEnabled ||
            (webViewDesktopActive && (webViewConfig.enableMedia || webViewConfig.enableWebAudio))
        val resolvedMediaControls = mediaControlsEnabled
        val resolvedSchema = schemaEnabled || resolvedMedia || resolvedDaemonGui
        val resolvedServiceWorker = serviceWorkerEnabled || resolvedDaemonGui
        syncServiceWorkerExtensionOptions()
        syncDaemonGuiExtensionOptions()
        syncWebViewExtensionOptions()
        syncWebViewDevToolsExtensionOptions()
        syncGpuProcessExtensionOptions()
        syncBoxPhysicsExtensionOptions()
        val resolvedSvg = svgEnabled || (webViewDesktopActive && webViewConfig.enableSvg)
        val resolvedGpuProcess = isDesktop &&
            (gpuProcessEnabled || gpuProcessConfig.enabled || (webViewDesktopActive && !gpuProcessExplicitlySet))
        val resolvedIpc = isIpcSupported && (ipcEnabled || resolvedServiceWorker || resolvedDaemonGui || webViewDesktopActive || resolvedGpuProcess)
        val resolvedCanvas3d = canvas3dEnabled ||
            resolvedThreeJs ||
            resolvedBox2d ||
            resolvedBox3d ||
            resolvedEngine3d ||
            (webViewDesktopActive && webViewConfig.enableWebGL)
        val resolvedCanvas2d = canvas2dEnabled ||
            resolvedCanvas3d ||
            resolvedBox2d ||
            resolvedAlien ||
            resolvedEngine2d ||
            (webViewDesktopActive && (webViewConfig.enableCanvas2D || webViewConfig.enableWebGL))
        val resolvedOverlay = overlayEnabled || resolvedMedia || resolvedCanvas2d || resolvedCanvas3d || resolvedPip
        val resolvedImageProcessing = imageProcessingEnabled || resolvedCanvas2d || resolvedEngine2d
        val resolvedGpu = gpuEnabled || resolvedImageProcessing || resolvedCanvas3d || resolvedThreeJs || resolvedBox2d || resolvedBox3d || resolvedGpuProcess
        val resolvedDsl = dslEnabled

        return buildList {
            if (resolvedGpu) add(":extensions:graphics:gpu")
            if (resolvedGpuProcess) add(":extensions:graphics:gpuprocess")
            if (resolvedImageProcessing) add(":extensions:graphics:imageprocessing")
            if (resolvedSvg) add(":extensions:graphics:svg")
            if (resolvedOverlay) add(":extensions:ui:overlay")
            if (resolvedSchema) add(":extensions:data:schema")
            if (resolvedCanvas2d) add(":extensions:graphics:canvas2d")
            if (resolvedCanvas3d) add(":extensions:graphics:canvas3d")
            if (resolvedMedia) add(":extensions:media:media")
            if (resolvedMediaControls) add(":extensions:media:mediacontrols")
            if (resolvedWebView) add(":extensions:ui:webview")
            if (resolvedWebViewDevTools) add(":extensions:ui:webviewdevtools")
            if (resolvedWysiwyg) add(":extensions:ui:wysiwyg")
            if (resolvedCodeEditor) add(":extensions:ui:codeeditor")
            if (resolvedAiChat) add(":extensions:ui:aichat")
            if (resolvedThreeJs) add(":extensions:graphics:threejs")
            if (resolvedBox2d) add(":extensions:physics:box2d")
            if (resolvedBox3d) add(":extensions:physics:box3d")
            if (resolvedGamepad) add(":extensions:game:gamepad")
            if (resolvedEngine) add(":extensions:game:engine")
            if (resolvedEngine2d) add(":extensions:game:engine2d")
            if (resolvedEngine3d) add(":extensions:game:engine3d")
            if (resolvedAlien) add(":extensions:ui:alien")
            if (resolvedAlien) {
                if (resolvedSvg) add(":extensions:graphics:svg:alien")
                if (resolvedCanvas2d) add(":extensions:graphics:canvas2d:alien")
                if (resolvedCanvas3d) add(":extensions:graphics:canvas3d:alien")
                if (resolvedMedia) add(":extensions:media:media:alien")
            }
            if (resolvedPip) add(":extensions:ui:pip")
            if (resolvedRemote) {
                add(":extensions:ui:remote")
                if (resolvedSvg) add(":extensions:graphics:svg:remote")
                if (resolvedCanvas2d) add(":extensions:graphics:canvas2d:remote")
                if (resolvedCanvas3d) add(":extensions:graphics:canvas3d:remote")
                if (resolvedMedia) add(":extensions:media:media:remote")
            }
            if (resolvedServiceWorker) add(":extensions:system:serviceworker")
            if (resolvedDaemonGui) add(":extensions:system:daemongui")
            for (customMod in customModulePaths) {
                add(customMod)
            }
            if (resolvedDsl) {
                add(":extensions:ui:dsl")
                if (resolvedOverlay) add(":extensions:ui:overlay:dsl")
                if (resolvedSchema) add(":extensions:data:schema:dsl")
                if (resolvedSvg) add(":extensions:graphics:svg:dsl")
                if (resolvedCanvas2d) add(":extensions:graphics:canvas2d:dsl")
                if (resolvedCanvas3d) add(":extensions:graphics:canvas3d:dsl")
                if (resolvedMedia) add(":extensions:media:media:dsl")
                if (resolvedWebView) add(":extensions:ui:webview:dsl")
                if (resolvedWysiwyg) add(":extensions:ui:wysiwyg:dsl")
                if (resolvedCodeEditor) add(":extensions:ui:codeeditor:dsl")
                if (resolvedAiChat) add(":extensions:ui:aichat:dsl")
                if (resolvedThreeJs) add(":extensions:graphics:threejs:dsl")
                if (resolvedBox2d) add(":extensions:physics:box2d:dsl")
                if (resolvedBox3d) add(":extensions:physics:box3d:dsl")
                if (resolvedEngine) add(":extensions:game:engine:dsl")
                if (resolvedEngine2d) add(":extensions:game:engine2d:dsl")
                if (resolvedEngine3d) add(":extensions:game:engine3d:dsl")
                if (resolvedAlien) add(":extensions:ui:alien:dsl")
                for (customMod in customModulePaths) {
                    val dslMod = if (customMod.endsWith(":dsl")) customMod else "$customMod:dsl"
                    if (dslMod !in this) add(dslMod)
                }
            }
            for (customDsl in customDslModulePaths) {
                if (customDsl !in this) add(customDsl)
            }
        }
    }

    private fun isDesktopTargetScope(scope: GenericUiVariantScope): Boolean = when (scope) {
        GenericUiVariantScope.WINDOWS,
        GenericUiVariantScope.MACOS,
        GenericUiVariantScope.GTK,
        GenericUiVariantScope.KDE,
        GenericUiVariantScope.SWING,
        GenericUiVariantScope.LINUX_COMMON,
        GenericUiVariantScope.NATIVE_DESKTOP_COMMON,
        GenericUiVariantScope.DESKTOP_COMMON -> true
        else -> false
    }

    private fun isIpcSupportedScope(scope: GenericUiVariantScope): Boolean =
        isDesktopTargetScope(scope) || scope == GenericUiVariantScope.ANDROID

    /**
     * Returns the ordered list of fully-qualified Kotlin provider registration / installation
     * expressions for all enabled extensions on [backendScope] (applying optional per-variant
     * [extensionOverrides]).
     */
    @JvmOverloads
    fun providerInstallerCallsForBackend(
        backendScope: GenericUiVariantScope,
        extensionOverrides: Map<String, Boolean> = emptyMap(),
        generatedPackageName: String = "",
        baseName: String = ""
    ): List<String> {
        fun overrideOrDefault(defaultVal: Boolean, vararg keys: String): Boolean {
            for (k in keys) {
                extensionOverrides[k]?.let { return it }
            }
            return defaultVal
        }

        val isDesktop = isDesktopTargetScope(backendScope)
        val isIpcSupported = isIpcSupportedScope(backendScope)
        val rawEngine3d = overrideOrDefault(engine3dEnabled, "engine3d", "engine3D")
        val rawEngine2d = overrideOrDefault(engine2dEnabled, "engine2d", "engine2D")
        val rawBox3d = overrideOrDefault(box3dEnabled, "box3d")
        val rawBox2d = overrideOrDefault(box2dEnabled, "box2d")
        val rawThreeJs = overrideOrDefault(threeJsEnabled, "threeJs", "threejs")
        val rawAiChat = overrideOrDefault(aiChatEnabled, "aiChat", "aichat")
        val rawCodeEditor = overrideOrDefault(codeEditorEnabled, "codeEditor", "codeeditor")
        val rawWysiwyg = overrideOrDefault(wysiwygEnabled, "wysiwyg")
        val rawAlien = overrideOrDefault(alienEnabled, "alien")
        val rawPip = overrideOrDefault(pipEnabled, "pip", "PiP")
        val rawDaemonGui = overrideOrDefault(daemonGuiEnabled || daemonGuiConfig.enabled, "daemonGui", "daemongui")
        val rawRemote = overrideOrDefault(remoteEnabled, "remote")
        val rawWebView = overrideOrDefault(webViewEnabled, "webView", "webview")
        val rawWebViewDevTools = overrideOrDefault(webViewDevToolsEnabled, "webViewDevTools", "webviewdevtools", "devtools")
        val rawGpuProcess = overrideOrDefault(
            gpuProcessEnabled || gpuProcessConfig.enabled,
            "gpuProcess",
            "gpuprocess"
        )
        val rawMedia = overrideOrDefault(mediaEnabled, "media")
        val rawMediaControls = overrideOrDefault(mediaControlsEnabled, "mediaControls", "mediacontrols")
        val rawSchema = overrideOrDefault(schemaEnabled, "schema")
        val rawSvg = overrideOrDefault(svgEnabled, "svg")
        val rawIpc = overrideOrDefault(ipcEnabled, "ipc")
        val rawServiceWorker = overrideOrDefault(serviceWorkerEnabled, "serviceWorker", "serviceworker")
        val rawCanvas3d = overrideOrDefault(canvas3dEnabled, "canvas3d")
        val rawCanvas2d = overrideOrDefault(canvas2dEnabled, "canvas2d")
        val rawImageProcessing = overrideOrDefault(imageProcessingEnabled, "imageProcessing", "imageprocessing")
        val rawGpu = overrideOrDefault(gpuEnabled, "gpu")

        syncWebViewExtensionOptions()
        syncWebViewDevToolsExtensionOptions()
        syncGpuProcessExtensionOptions()
        syncBoxPhysicsExtensionOptions()
        syncDaemonGuiExtensionOptions()
        val webViewDesktopActive = isDesktop && rawWebView
        val resolvedBox3d = rawBox3d || rawEngine3d
        val resolvedBox2d = rawBox2d || rawEngine2d
        val resolvedThreeJs = rawThreeJs || resolvedBox3d || rawEngine3d
        val resolvedCodeEditor = rawCodeEditor || rawAiChat
        val resolvedWysiwyg = rawWysiwyg || resolvedCodeEditor
        val resolvedAlien = rawAlien || webViewDesktopActive
        val resolvedPip = rawPip
        val resolvedDaemonGui = rawDaemonGui
        val resolvedRemote = rawRemote || resolvedDaemonGui
        val resolvedWebView = rawWebView
        val resolvedWebViewDevTools = rawWebViewDevTools
        val resolvedGpuProcess = isDesktop && (rawGpuProcess || (webViewDesktopActive && !gpuProcessExplicitlySet))
        val resolvedMedia = rawMedia ||
            (webViewDesktopActive && (webViewConfig.enableMedia || webViewConfig.enableWebAudio))
        val resolvedMediaControls = rawMediaControls
        val resolvedSchema = rawSchema || resolvedMedia || resolvedDaemonGui
        val resolvedSvg = rawSvg || (webViewDesktopActive && webViewConfig.enableSvg)
        val resolvedIpc = isIpcSupported && (rawIpc || rawServiceWorker || resolvedDaemonGui || webViewDesktopActive || resolvedGpuProcess)
        val resolvedCanvas3d = rawCanvas3d ||
            resolvedThreeJs ||
            resolvedBox2d ||
            resolvedBox3d ||
            rawEngine3d ||
            (webViewDesktopActive && webViewConfig.enableWebGL)
        val resolvedCanvas2d = rawCanvas2d ||
            resolvedCanvas3d ||
            resolvedBox2d ||
            resolvedAlien ||
            rawEngine2d ||
            (webViewDesktopActive && (webViewConfig.enableCanvas2D || webViewConfig.enableWebGL))
        val resolvedImageProcessing = rawImageProcessing || resolvedCanvas2d || rawEngine2d
        val resolvedGpu = rawGpu || resolvedImageProcessing || resolvedCanvas3d || resolvedThreeJs || resolvedBox2d || resolvedBox3d || resolvedGpuProcess

        return buildList {
            if (resolvedGpu) {
                when (backendScope) {
                    GenericUiVariantScope.WINDOWS,
                    GenericUiVariantScope.MACOS,
                    GenericUiVariantScope.GTK,
                    GenericUiVariantScope.KDE,
                    GenericUiVariantScope.LINUX_COMMON,
                    GenericUiVariantScope.NATIVE_DESKTOP_COMMON,
                    GenericUiVariantScope.DESKTOP_COMMON ->
                        add("com.nexustools.genericui.ext.gpu.desktop.DesktopGpuProvider.install()")
                    GenericUiVariantScope.SWING ->
                        add("com.nexustools.genericui.ext.gpu.swing.SwingGpuProvider.install()")
                    GenericUiVariantScope.ANDROID,
                    GenericUiVariantScope.IOS,
                    GenericUiVariantScope.IPADOS,
                    GenericUiVariantScope.IOS_COMMON,
                    GenericUiVariantScope.MOBILE_COMMON ->
                        add("com.nexustools.genericui.ext.gpu.mobile.MobileGpuProvider.install()")
                    GenericUiVariantScope.WEB ->
                        add("com.nexustools.genericui.ext.gpu.web.WebGpuProvider.install()")
                    else -> Unit
                }
            }

            if (resolvedImageProcessing) {
                when (backendScope) {
                    GenericUiVariantScope.WEB ->
                        add("com.nexustools.genericui.ext.imageprocessing.context2d.WebImageBuffer.installFactory()")
                    GenericUiVariantScope.WINDOWS,
                    GenericUiVariantScope.MACOS,
                    GenericUiVariantScope.GTK,
                    GenericUiVariantScope.KDE,
                    GenericUiVariantScope.SWING,
                    GenericUiVariantScope.ANDROID,
                    GenericUiVariantScope.IOS,
                    GenericUiVariantScope.IPADOS,
                    GenericUiVariantScope.IOS_COMMON,
                    GenericUiVariantScope.LINUX_COMMON,
                    GenericUiVariantScope.NATIVE_DESKTOP_COMMON,
                    GenericUiVariantScope.DESKTOP_COMMON,
                    GenericUiVariantScope.MOBILE_COMMON,
                    GenericUiVariantScope.APPLE_COMMON,
                    GenericUiVariantScope.JVM_COMMON,
                    GenericUiVariantScope.SYSTEM_COMMON ->
                        add("com.nexustools.genericui.ext.imageprocessing.context2d.SystemGpuImageBuffer.installFactory()")
                    else -> Unit
                }
            }

            if (resolvedCanvas2d) {
                when (backendScope) {
                    GenericUiVariantScope.WINDOWS,
                    GenericUiVariantScope.MACOS,
                    GenericUiVariantScope.GTK,
                    GenericUiVariantScope.KDE,
                    GenericUiVariantScope.LINUX_COMMON,
                    GenericUiVariantScope.NATIVE_DESKTOP_COMMON,
                    GenericUiVariantScope.DESKTOP_COMMON ->
                        add("com.nexustools.genericui.ext.canvas2d.desktop.DesktopCanvas2DProvider.install()")
                    GenericUiVariantScope.SWING ->
                        add("com.nexustools.genericui.ext.canvas2d.swing.SwingCanvas2DProvider.install()")
                    GenericUiVariantScope.ANDROID,
                    GenericUiVariantScope.IOS,
                    GenericUiVariantScope.IPADOS,
                    GenericUiVariantScope.IOS_COMMON,
                    GenericUiVariantScope.MOBILE_COMMON ->
                        add("com.nexustools.genericui.ext.canvas2d.mobile.MobileCanvas2DProvider.install()")
                    GenericUiVariantScope.WEB ->
                        add("com.nexustools.genericui.ext.canvas2d.web.WebCanvas2DProvider.install()")
                    else -> Unit
                }
            }

            if (resolvedCanvas3d) {
                when (backendScope) {
                    GenericUiVariantScope.WINDOWS,
                    GenericUiVariantScope.MACOS,
                    GenericUiVariantScope.GTK,
                    GenericUiVariantScope.KDE,
                    GenericUiVariantScope.LINUX_COMMON,
                    GenericUiVariantScope.NATIVE_DESKTOP_COMMON,
                    GenericUiVariantScope.DESKTOP_COMMON ->
                        add("com.nexustools.genericui.ext.canvas3d.desktop.DesktopCanvas3DProvider.install()")
                    GenericUiVariantScope.SWING ->
                        add("com.nexustools.genericui.ext.canvas3d.swing.SwingCanvas3DProvider.install()")
                    GenericUiVariantScope.ANDROID,
                    GenericUiVariantScope.IOS,
                    GenericUiVariantScope.IPADOS,
                    GenericUiVariantScope.IOS_COMMON,
                    GenericUiVariantScope.MOBILE_COMMON ->
                        add("com.nexustools.genericui.ext.canvas3d.mobile.MobileCanvas3DProvider.install()")
                    GenericUiVariantScope.WEB ->
                        add("com.nexustools.genericui.ext.canvas3d.web.WebCanvas3DProvider.install()")
                    else -> Unit
                }
            }

            if (resolvedMedia) {
                when (backendScope) {
                    GenericUiVariantScope.WINDOWS,
                    GenericUiVariantScope.MACOS,
                    GenericUiVariantScope.GTK,
                    GenericUiVariantScope.KDE,
                    GenericUiVariantScope.LINUX_COMMON,
                    GenericUiVariantScope.NATIVE_DESKTOP_COMMON,
                    GenericUiVariantScope.DESKTOP_COMMON ->
                        add("com.nexustools.genericui.ext.media.desktop.DesktopVlcMediaExtensionProvider.install()")
                    GenericUiVariantScope.SWING ->
                        add("com.nexustools.genericui.ext.media.swing.SwingMediaExtensionProvider.install()")
                    GenericUiVariantScope.ANDROID ->
                        add("com.nexustools.genericui.android.AndroidMediaProvider.install()")
                    GenericUiVariantScope.IOS,
                    GenericUiVariantScope.IPADOS,
                    GenericUiVariantScope.IOS_COMMON ->
                        add("com.nexustools.genericui.ios.IosMediaProvider.install()")
                    GenericUiVariantScope.MOBILE_COMMON ->
                        add("com.nexustools.genericui.ext.media.mobile.MobileMediaExtensionProvider.install()")
                    GenericUiVariantScope.WEB ->
                        add("com.nexustools.genericui.ext.media.web.WebMediaExtensionProvider.install()")
                    else -> Unit
                }
            }

            if (resolvedMediaControls) {
                when (backendScope) {
                    GenericUiVariantScope.WINDOWS ->
                        add("com.nexustools.genericui.ext.mediacontrols.windows.WindowsMediaControlsProvider.register()")
                    GenericUiVariantScope.MACOS ->
                        add("com.nexustools.genericui.ext.mediacontrols.macos.MacosMediaControlsProvider.register()")
                    GenericUiVariantScope.GTK ->
                        add("com.nexustools.genericui.ext.mediacontrols.gtk.GtkMediaControlsProvider.register()")
                    GenericUiVariantScope.KDE ->
                        add("com.nexustools.genericui.ext.mediacontrols.kde.KdeMediaControlsProvider.register()")
                    GenericUiVariantScope.SWING ->
                        add("com.nexustools.genericui.ext.mediacontrols.swing.SwingMediaControlsProvider.register()")
                    GenericUiVariantScope.ANDROID ->
                        add("com.nexustools.genericui.ext.mediacontrols.android.AndroidMediaControlsProvider.register()")
                    GenericUiVariantScope.IOS,
                    GenericUiVariantScope.IPADOS,
                    GenericUiVariantScope.IOS_COMMON ->
                        add("com.nexustools.genericui.ext.mediacontrols.ios.IosMediaControlsProvider.register()")
                    GenericUiVariantScope.WEB ->
                        add("com.nexustools.genericui.ext.mediacontrols.web.WebMediaControlsProvider.register()")
                    else -> Unit
                }
            }

            if (resolvedSvg) {
                when (backendScope) {
                    GenericUiVariantScope.WEB ->
                        add("com.nexustools.genericui.ext.svg.web.WebSvgProvider.install()")
                    GenericUiVariantScope.WINDOWS,
                    GenericUiVariantScope.MACOS,
                    GenericUiVariantScope.GTK,
                    GenericUiVariantScope.KDE,
                    GenericUiVariantScope.SWING,
                    GenericUiVariantScope.ANDROID,
                    GenericUiVariantScope.IOS,
                    GenericUiVariantScope.IPADOS,
                    GenericUiVariantScope.IOS_COMMON,
                    GenericUiVariantScope.LINUX_COMMON,
                    GenericUiVariantScope.NATIVE_DESKTOP_COMMON,
                    GenericUiVariantScope.DESKTOP_COMMON,
                    GenericUiVariantScope.MOBILE_COMMON,
                    GenericUiVariantScope.APPLE_COMMON,
                    GenericUiVariantScope.JVM_COMMON,
                    GenericUiVariantScope.SYSTEM_COMMON ->
                        add("com.nexustools.genericui.ext.svg.system.SystemSvgProvider.install()")
                    else -> Unit
                }
            }

            if (resolvedIpc) {
                add("com.nexustools.knode.ipc.IpcExtension.registerProviders()")
            }

            if (resolvedWebView) {
                if (isDesktop) {
                    val resolvedWebViewGenPkg = generatedPackageName.trim().ifEmpty {
                        com.nexustools.genericui.plugin.spi.WebViewExtensionContributor.DEFAULT_GENERATED_PACKAGE
                    }
                    val resolvedWebViewWorkerBase = com.nexustools.genericui.plugin.spi.WebViewExtensionContributor
                        .resolveWorkerBinaryBaseName(baseName.trim().ifEmpty { "app" })
                    for (propCall in com.nexustools.genericui.plugin.spi.WebViewExtensionContributor.buildDesktopRuntimePropertyCalls(
                        backendScope = backendScope,
                        genPkg = resolvedWebViewGenPkg,
                        workerBaseName = resolvedWebViewWorkerBase,
                        options = extensionOptions
                    )) {
                        if (propCall !in this) {
                            add(propCall)
                        }
                    }
                }
                when (backendScope) {
                    GenericUiVariantScope.WINDOWS,
                    GenericUiVariantScope.MACOS,
                    GenericUiVariantScope.GTK,
                    GenericUiVariantScope.KDE,
                    GenericUiVariantScope.LINUX_COMMON,
                    GenericUiVariantScope.NATIVE_DESKTOP_COMMON,
                    GenericUiVariantScope.DESKTOP_COMMON ->
                        add("com.nexustools.genericui.ext.webview.desktop.DesktopWebViewExtensionProvider.install()")
                    GenericUiVariantScope.SWING ->
                        add("com.nexustools.genericui.ext.webview.swing.SwingWebViewExtensionProvider.install()")
                    GenericUiVariantScope.ANDROID ->
                        add("com.nexustools.genericui.android.AndroidWebViewExtensionProvider.install()")
                    GenericUiVariantScope.IOS,
                    GenericUiVariantScope.IPADOS,
                    GenericUiVariantScope.IOS_COMMON ->
                        add("com.nexustools.genericui.ios.IosWebViewExtensionProvider.install()")
                    GenericUiVariantScope.MOBILE_COMMON ->
                        add("com.nexustools.genericui.ext.webview.mobile.MobileWebViewExtensionProvider.install(false)")
                    GenericUiVariantScope.WEB ->
                        add("com.nexustools.genericui.ext.webview.web.WebWebViewExtensionProvider.install()")
                    else -> Unit
                }
            }

            if (resolvedAlien) {
                val alienBootstrapInstalled = when (backendScope) {
                    GenericUiVariantScope.WEB -> {
                        add("com.nexustools.genericui.ext.alien.web.WebAlienBootstrap.install()")
                        true
                    }
                    GenericUiVariantScope.WINDOWS,
                    GenericUiVariantScope.MACOS,
                    GenericUiVariantScope.GTK,
                    GenericUiVariantScope.KDE,
                    GenericUiVariantScope.SWING,
                    GenericUiVariantScope.ANDROID,
                    GenericUiVariantScope.IOS,
                    GenericUiVariantScope.IPADOS,
                    GenericUiVariantScope.IOS_COMMON,
                    GenericUiVariantScope.LINUX_COMMON,
                    GenericUiVariantScope.NATIVE_DESKTOP_COMMON,
                    GenericUiVariantScope.DESKTOP_COMMON,
                    GenericUiVariantScope.MOBILE_COMMON,
                    GenericUiVariantScope.APPLE_COMMON,
                    GenericUiVariantScope.JVM_COMMON,
                    GenericUiVariantScope.SYSTEM_COMMON -> {
                        add("com.nexustools.genericui.ext.alien.system.SystemAlienBootstrap.install()")
                        true
                    }
                    else -> false
                }
                if (alienBootstrapInstalled) {
                    if (resolvedSvg) {
                        add("com.nexustools.genericui.ext.svg.alien.SvgAlienExtension.register()")
                    }
                    if (resolvedCanvas2d) {
                        add("com.nexustools.genericui.ext.canvas2d.alien.Canvas2DAlienExtension.register()")
                    }
                    if (resolvedCanvas3d) {
                        add("com.nexustools.genericui.ext.canvas3d.alien.Canvas3DAlienExtension.register()")
                    }
                    if (resolvedMedia) {
                        add("com.nexustools.genericui.ext.media.alien.MediaAlienExtension.register()")
                    }
                }
            }

            if (resolvedPip) {
                when (backendScope) {
                    GenericUiVariantScope.WINDOWS ->
                        add("com.nexustools.genericui.ext.pip.windows.WindowsPipProvider.register()")
                    GenericUiVariantScope.MACOS ->
                        add("com.nexustools.genericui.ext.pip.macos.MacosPipProvider.register()")
                    GenericUiVariantScope.GTK ->
                        add("com.nexustools.genericui.ext.pip.gtk.GtkPipProvider.register()")
                    GenericUiVariantScope.KDE ->
                        add("com.nexustools.genericui.ext.pip.kde.KdePipProvider.register()")
                    GenericUiVariantScope.LINUX_COMMON,
                    GenericUiVariantScope.NATIVE_DESKTOP_COMMON,
                    GenericUiVariantScope.DESKTOP_COMMON ->
                        add("com.nexustools.genericui.ext.pip.desktop.DesktopPipProvider.register()")
                    GenericUiVariantScope.SWING ->
                        add("com.nexustools.genericui.ext.pip.swing.SwingPipProvider.register()")
                    GenericUiVariantScope.ANDROID ->
                        add("com.nexustools.genericui.ext.pip.android.AndroidPipProvider.register()")
                    GenericUiVariantScope.IOS,
                    GenericUiVariantScope.IPADOS,
                    GenericUiVariantScope.IOS_COMMON ->
                        add("com.nexustools.genericui.ext.pip.ios.IosPipProvider.register()")
                    GenericUiVariantScope.WEB ->
                        add("com.nexustools.genericui.ext.pip.web.WebPipProvider.register()")
                    else -> Unit
                }
            }

            val spiEnabledPaths = enabledExtensionModulePathsForTarget(backendScope).toMutableSet().apply {
                if (resolvedSchema) {
                    add(":extensions:data:schema")
                } else {
                    remove(":extensions:data:schema")
                }
                if (resolvedRemote) {
                    add(":extensions:ui:remote")
                    if (resolvedSvg) add(":extensions:graphics:svg:remote")
                    if (resolvedCanvas2d) add(":extensions:graphics:canvas2d:remote")
                    if (resolvedCanvas3d) add(":extensions:graphics:canvas3d:remote")
                    if (resolvedMedia) add(":extensions:media:media:remote")
                } else {
                    remove(":extensions:ui:remote")
                    remove(":extensions:graphics:svg:remote")
                    remove(":extensions:graphics:canvas2d:remote")
                    remove(":extensions:graphics:canvas3d:remote")
                    remove(":extensions:media:media:remote")
                }
                if (resolvedDaemonGui) {
                    add(":extensions:system:daemongui")
                    add(":extensions:system:serviceworker")
                } else {
                    remove(":extensions:system:daemongui")
                }
                if (resolvedGpuProcess) {
                    add(":extensions:graphics:gpuprocess")
                } else {
                    remove(":extensions:graphics:gpuprocess")
                }
                if (resolvedWebViewDevTools) {
                    add(":extensions:ui:webviewdevtools")
                } else {
                    remove(":extensions:ui:webviewdevtools")
                }
                if (resolvedWysiwyg) {
                    add(":extensions:ui:wysiwyg")
                } else {
                    remove(":extensions:ui:wysiwyg")
                }
                if (resolvedBox2d) {
                    add(":extensions:physics:box2d")
                }
                if (resolvedBox3d) {
                    add(":extensions:physics:box3d")
                }
            }
            val spiPaths = customModulePaths + spiEnabledPaths
            if (spiPaths.isNotEmpty()) {
                val stubCtx = com.nexustools.genericui.plugin.spi.ExtensionBuildContext(
                    projectRootDir = java.io.File("."),
                    projectName = "",
                    appId = "",
                    appName = "",
                    appVersion = "",
                    baseName = baseName,
                    generatedPackageName = generatedPackageName,
                    enabledExtensionModulePaths = spiEnabledPaths,
                    customExtensionModulePaths = customModulePaths.toSet(),
                    extensionOptions = extensionOptions.toMap()
                )
                for (call in com.nexustools.genericui.plugin.spi.GenericUiExtensionContributorRegistry.collectProviderInstallerCalls(backendScope, stubCtx)) {
                    if (call !in this) {
                        add(call)
                    }
                }
            }
        }
    }
}
