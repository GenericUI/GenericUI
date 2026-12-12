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
 * - **Media**: `:extensions:media:media`, `:extensions:media:mediacontrols`, `:extensions:media:text2speech`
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
    var mediaCaptureEnabled: Boolean = false
    var speech2textEnabled: Boolean = false
    var text2speechEnabled: Boolean = false
    var xrEnabled: Boolean = false
    var paymentsEnabled: Boolean = false
    var schemaEnabled: Boolean = false
    var serviceWorkerEnabled: Boolean = false

    val serviceWorkerConfig: GenericUiServiceWorkerExtensionSpec = GenericUiServiceWorkerExtensionSpec()
    var notificationsEnabled: Boolean = false
    val notificationsConfig: GenericUiNotificationsExtensionSpec = GenericUiNotificationsExtensionSpec()
    var serviceNotificationsEnabled: Boolean = false
    val serviceNotificationsConfig: GenericUiServiceNotificationsExtensionSpec = GenericUiServiceNotificationsExtensionSpec()
    var pushNotificationsEnabled: Boolean = false

    val pushNotificationsConfig: GenericUiPushNotificationsExtensionSpec = GenericUiPushNotificationsExtensionSpec()
    var webViewEnabled: Boolean = false

    val webViewConfig: GenericUiWebViewExtensionSpec = GenericUiWebViewExtensionSpec()
    internal val activeKNodeExtensionPaths: LinkedHashSet<String> = linkedSetOf()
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

    internal fun isDesktopGpuProcessActive(
        rawGpuProcess: Boolean = gpuProcessEnabled || gpuProcessConfig.enabled,
        gpuProcessOverridePresent: Boolean = false
    ): Boolean {
        val effectiveExplicit = gpuProcessExplicitlySet || gpuProcessOverridePresent
        return rawGpuProcess ||
            (webViewEnabled &&
                (webViewConfig.enableGpuProcessExplicit ?: !effectiveExplicit) &&
                (!effectiveExplicit || rawGpuProcess))
    }

    internal fun syncGpuProcessExtensionOptions() {
        val active = isDesktopGpuProcessActive()
        val opts = gpuProcessConfig.toOptionsMap()
        if (active) {
            extensionOptions.putAll(opts)
            extensionOptions[GenericUiGpuProcessExtensionSpec.OPTION_ENABLED] = "true"
        } else {
            for (k in opts.keys) {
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
     * Automatically enables `imageProcessing`.
     */
    fun canvas2d(enabled: Boolean = true) {
        canvas2dEnabled = enabled
        if (enabled) {
            imageProcessing(true)
        }
    }

    /**
     * Includes `:extensions:graphics:canvas3d` (`Canvas3D`, `ScrollCanvas3D`).
     * Automatically enables `gpu`.
     */
    fun canvas3d(enabled: Boolean = true) {
        canvas3dEnabled = enabled
        if (enabled) {
            gpu(true)
        }
        if (webViewEnabled) {
            syncWebViewExtensionOptions()
        }
    }

    /**
     * Includes `:extensions:media:media` (`VideoPlayer`, `AudioPlayer`, `AudioAnalyzer`, `WebVttSrtParser`).
     * Automatically enables `schema`.
     */
    fun media(enabled: Boolean = true) {
        mediaEnabled = enabled
        if (enabled) {
            schema(true)
        }
        if (webViewEnabled) {
            syncWebViewExtensionOptions()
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
        if (webViewEnabled) {
            syncWebViewExtensionOptions()
        }
    }

    /**
     * Includes and configures `:extensions:system:serviceworker` via
     * [GenericUiServiceWorkerExtensionSpec].
     */
    fun serviceWorker(configure: org.gradle.api.Action<GenericUiServiceWorkerExtensionSpec>) {
        serviceWorkerEnabled = true
        configure.execute(serviceWorkerConfig)
        syncServiceWorkerExtensionOptions()
        if (webViewEnabled) {
            syncWebViewExtensionOptions()
        }
    }

    fun serviceWorker(configure: GenericUiServiceWorkerExtensionSpec.() -> Unit) {
        serviceWorkerEnabled = true
        serviceWorkerConfig.configure()
        syncServiceWorkerExtensionOptions()
        if (webViewEnabled) {
            syncWebViewExtensionOptions()
        }
    }

    internal fun syncServiceWorkerExtensionOptions() {
        for (key in GenericUiServiceWorkerExtensionSpec.ALL_OPTION_KEYS) {
            extensionOptions.remove(key)
        }
        extensionOptions.putAll(serviceWorkerConfig.toOptionsMap())
    }

    /**
     * Includes `:extensions:system:pushnotifications` (cross-platform remote push notifications
     * across FCM on Android, APNs on iOS/macOS, and Web Push + `@MainPushHandler`).
     */
    fun pushNotifications(enabled: Boolean = true) {
        pushNotificationsEnabled = enabled
        pushNotificationsConfig.enabled = enabled
        syncPushNotificationsExtensionOptions()
        if (webViewEnabled) {
            syncWebViewExtensionOptions()
        }
    }

    fun pushNotifications(configure: org.gradle.api.Action<GenericUiPushNotificationsExtensionSpec>) {
        pushNotificationsEnabled = true
        pushNotificationsConfig.enabled = true
        configure.execute(pushNotificationsConfig)
        syncPushNotificationsExtensionOptions()
        if (webViewEnabled) {
            syncWebViewExtensionOptions()
        }
    }

    fun pushNotifications(configure: GenericUiPushNotificationsExtensionSpec.() -> Unit) {
        pushNotificationsEnabled = true
        pushNotificationsConfig.enabled = true
        pushNotificationsConfig.configure()
        syncPushNotificationsExtensionOptions()
        if (webViewEnabled) {
            syncWebViewExtensionOptions()
        }
    }

    internal fun syncPushNotificationsExtensionOptions() {
        extensionOptions.remove(GenericUiPushNotificationsExtensionSpec.OPTION_ENABLED)
        extensionOptions.remove(GenericUiPushNotificationsExtensionSpec.OPTION_ANDROID_GOOGLE_SERVICES_FILE)
        extensionOptions.remove(GenericUiPushNotificationsExtensionSpec.OPTION_IOS_APS_ENVIRONMENT)
        extensionOptions.remove(GenericUiPushNotificationsExtensionSpec.OPTION_WEB_VAPID_PUBLIC_KEY)
        if (pushNotificationsEnabled || pushNotificationsConfig.enabled) {
            pushNotificationsConfig.enabled = true
            extensionOptions.putAll(pushNotificationsConfig.toOptionsMap())
        }
    }

    /**
     * Includes `:extensions:system:notifications` (lightweight cross-platform OS local notification
     * posting, channels, actions, permissions, and click dispatch; zero `serviceworker` or `ipc` dependency).
     */
    fun notifications(enabled: Boolean = true) {
        notificationsEnabled = enabled
        notificationsConfig.enabled = enabled
        syncNotificationsExtensionOptions()
        if (webViewEnabled) {
            syncWebViewExtensionOptions()
        }
    }

    fun notifications(configure: org.gradle.api.Action<GenericUiNotificationsExtensionSpec>) {
        notificationsEnabled = true
        notificationsConfig.enabled = true
        configure.execute(notificationsConfig)
        syncNotificationsExtensionOptions()
        if (webViewEnabled) {
            syncWebViewExtensionOptions()
        }
    }

    fun notifications(configure: GenericUiNotificationsExtensionSpec.() -> Unit) {
        notificationsEnabled = true
        notificationsConfig.enabled = true
        notificationsConfig.configure()
        syncNotificationsExtensionOptions()
        if (webViewEnabled) {
            syncWebViewExtensionOptions()
        }
    }

    internal fun syncNotificationsExtensionOptions() {
        extensionOptions.remove(GenericUiNotificationsExtensionSpec.OPTION_ENABLED)
        extensionOptions.remove(GenericUiNotificationsExtensionSpec.OPTION_DEFAULT_CHANNEL_ID)
        extensionOptions.remove(GenericUiNotificationsExtensionSpec.OPTION_DEFAULT_CHANNEL_NAME)
        if (notificationsEnabled || notificationsConfig.enabled) {
            notificationsConfig.enabled = true
            extensionOptions.putAll(notificationsConfig.toOptionsMap())
        }
    }

    /**
     * Includes `:extensions:system:servicenotifications` (background polling notifications hosted by
     * `:extensions:system:serviceworker` via `@MainNotificationPoller` and `PollingNotificationServiceWorkerModule`).
     * Automatically enables `notifications` and `serviceWorker`.
     */
    fun serviceNotifications(enabled: Boolean = true) {
        serviceNotificationsEnabled = enabled
        serviceNotificationsConfig.enabled = enabled
        if (enabled) {
            notifications(true)
            serviceWorker(true)
        }
        syncServiceNotificationsExtensionOptions()
        if (webViewEnabled) {
            syncWebViewExtensionOptions()
        }
    }

    fun serviceNotifications(configure: org.gradle.api.Action<GenericUiServiceNotificationsExtensionSpec>) {
        serviceNotificationsEnabled = true
        serviceNotificationsConfig.enabled = true
        notifications(true)
        serviceWorker(true)
        configure.execute(serviceNotificationsConfig)
        syncServiceNotificationsExtensionOptions()
        if (webViewEnabled) {
            syncWebViewExtensionOptions()
        }
    }

    fun serviceNotifications(configure: GenericUiServiceNotificationsExtensionSpec.() -> Unit) {
        serviceNotificationsEnabled = true
        serviceNotificationsConfig.enabled = true
        notifications(true)
        serviceWorker(true)
        serviceNotificationsConfig.configure()
        syncServiceNotificationsExtensionOptions()
        if (webViewEnabled) {
            syncWebViewExtensionOptions()
        }
    }

    internal fun syncServiceNotificationsExtensionOptions() {
        extensionOptions.remove(GenericUiServiceNotificationsExtensionSpec.OPTION_ENABLED)
        extensionOptions.remove(GenericUiServiceNotificationsExtensionSpec.OPTION_POLL_INTERVAL_MS)
        extensionOptions.remove(GenericUiServiceNotificationsExtensionSpec.OPTION_AUTO_START)
        extensionOptions.remove(GenericUiServiceNotificationsExtensionSpec.OPTION_DEFAULT_CHANNEL_ID)
        extensionOptions.remove(GenericUiServiceNotificationsExtensionSpec.OPTION_DEFAULT_CHANNEL_NAME)
        if (serviceNotificationsEnabled || serviceNotificationsConfig.enabled) {
            serviceNotificationsConfig.enabled = true
            extensionOptions.putAll(serviceNotificationsConfig.toOptionsMap())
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
     * Includes `:extensions:media:text2speech` (cross-platform text-to-speech synthesis,
     * voice discovery, utterance queue, and speech playback controls).
     */
    fun text2speech(enabled: Boolean = true) {
        text2speechEnabled = enabled
        if (webViewEnabled) {
            syncWebViewExtensionOptions()
        }
    }

    /**
     * Includes `:extensions:graphics:svg` (`Svg`, pure-Kotlin software SVG rasterizer on system targets
     * and native `<svg>` DOM renderer on web targets).
     */
    fun svg(enabled: Boolean = true) {
        svgEnabled = enabled
        if (webViewEnabled) {
            syncWebViewExtensionOptions()
        }
    }

    /**
     * Includes `:extensions:ui:webview` (Alien/NJS WebView on desktop/Swing and native WebView on mobile/web).
     */
    fun webView(enabled: Boolean = true) {
        webViewEnabled = enabled
        syncWebViewExtensionOptions()
        syncGpuProcessExtensionOptions()
    }

    /**
     * Includes and configures `:extensions:ui:webview` via [GenericUiWebViewExtensionSpec].
     */
    fun webView(configure: org.gradle.api.Action<GenericUiWebViewExtensionSpec>) {
        webViewEnabled = true
        configure.execute(webViewConfig)
        syncWebViewExtensionOptions()
        syncGpuProcessExtensionOptions()
    }

    fun webView(configure: GenericUiWebViewExtensionSpec.() -> Unit) {
        webViewEnabled = true
        webViewConfig.configure()
        syncWebViewExtensionOptions()
        syncGpuProcessExtensionOptions()
    }

    internal fun syncWebViewExtensionOptions() {
        val opts = webViewConfig.toOptionsMap().toMutableMap()
        val preWebViewSeeds = directEnabledModuleSeeds(includeWebViewCapabilities = false)
        val preWebViewClosure = expandRequiredModules(preWebViewSeeds, GenericUiVariantScope.DESKTOP_COMMON, emptyMap())
        val descriptors = com.nexustools.genericui.plugin.spi.GenericUiExtensionContributorRegistry.allDescriptors()

        // Evaluate non-transitive capabilities first, then propagate `alsoRequiresExtensionPaths`
        // (for example pushNotifications -> serviceWorker) declaratively across passes.
        val resolvedCapabilities = linkedMapOf<String, Boolean>()
        repeat(2) {
            for (desc in descriptors) {
                val cap = desc.webViewCapability ?: continue
                val (currentSpecVal, explicitSpecVal) = webViewConfig.capabilityState(cap.specProperty) ?: continue
                val triggerPath = (cap.triggerModulePath ?: desc.modulePath).trim()
                val triggerActive = if (isKNodeTriggerPath(triggerPath)) {
                    resolveKNodeTriggerModulePath(triggerPath) in activeKNodeExtensionPaths
                } else {
                    triggerPath in activeKNodeExtensionPaths ||
                        triggerPath in preWebViewClosure ||
                        descriptors.any { other ->
                            val otherCap = other.webViewCapability ?: return@any false
                            triggerPath in otherCap.alsoRequiresExtensionPaths &&
                                resolvedCapabilities[otherCap.optionKey] == true
                        }
                }
                val effective = explicitSpecVal ?: (currentSpecVal || triggerActive)
                resolvedCapabilities[cap.optionKey] = effective
                opts[cap.optionKey] = effective.toString()
            }
        }
        extensionOptions.putAll(opts)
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
        if (webViewEnabled) {
            syncWebViewExtensionOptions()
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
        if (webViewEnabled) {
            syncWebViewExtensionOptions()
        }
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
        if (webViewEnabled) {
            syncWebViewExtensionOptions()
        }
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
        if (webViewEnabled) {
            syncWebViewExtensionOptions()
        }
    }

    /** Includes `:extensions:media:capture` (camera, microphone, screen capture, and WAV/WebM recording). */
    fun mediaCapture(enabled: Boolean = true) {
        mediaCaptureEnabled = enabled
        if (webViewEnabled) {
            syncWebViewExtensionOptions()
        }
    }

    /** Includes `:extensions:media:speech2text` (cross-platform speech recognition). */
    fun speech2text(enabled: Boolean = true) {
        speech2textEnabled = enabled
        if (webViewEnabled) {
            syncWebViewExtensionOptions()
        }
    }

    /** Alias for [speech2text]. */
    fun speech2Text(enabled: Boolean = true) {
        speech2text(enabled)
    }

    /** Includes `:extensions:graphics:xr` (OpenXR / WebXR spatial session API). */
    fun xr(enabled: Boolean = true) {
        xrEnabled = enabled
        if (webViewEnabled) {
            syncWebViewExtensionOptions()
        }
    }

    /** Includes `:extensions:system:payments` (PaymentRequest & native payment handler API). */
    fun payments(enabled: Boolean = true) {
        paymentsEnabled = enabled
        if (webViewEnabled) {
            syncWebViewExtensionOptions()
        }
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
        if (webViewEnabled) {
            syncWebViewExtensionOptions()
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
        if (webViewEnabled) {
            syncWebViewExtensionOptions()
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
        if (webViewEnabled) {
            syncWebViewExtensionOptions()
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
     * Includes `:extensions:ui:pip` (cross-platform Picture-in-Picture & compact floating transport).
     */
    fun pip(enabled: Boolean = true) {
        pipEnabled = enabled
    }

    /**
     * Includes `:extensions:ui:remote` and automatically enables companion `:remote` modules
     * (`:extensions:graphics:{svg,canvas2d,canvas3d}:remote`, `:extensions:media:{media,text2speech}:remote`,
     * `:extensions:system:daemongui:remote`) for every matching extension enabled on the project.
     */
    fun remote(enabled: Boolean = true) {
        remoteEnabled = enabled
    }

    /**
     * Includes `:extensions:system:daemongui` (`DaemonSupervisor`, `DaemonIpcBridge`, tray,
     * `DaemonSettingsFragment`, `DaemonLogViewerFragment`, `DaemonCursesSession`).
     * Automatically enables `serviceWorker` and `schema`; when `remote()` is also enabled,
     * includes `:extensions:system:daemongui:remote` (`DaemonRemoteBridge`).
     */
    fun daemonGui(enabled: Boolean = true) {
        daemonGuiEnabled = enabled
        daemonGuiConfig.enabled = enabled
        if (enabled) {
            serviceWorker(true)
            schema(true)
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
        syncDaemonGuiExtensionOptions()
    }

    fun daemonGui(configure: GenericUiDaemonGuiExtensionSpec.() -> Unit) {
        daemonGuiEnabled = true
        daemonGuiConfig.enabled = true
        daemonGuiConfig.configure()
        serviceWorker(true)
        schema(true)
        syncDaemonGuiExtensionOptions()
    }

    internal fun syncDaemonGuiExtensionOptions() {
        for (key in GenericUiDaemonGuiExtensionSpec.ALL_OPTION_KEYS) {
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
        mediaCapture(true)
        speech2text(true)
        text2speech(true)
        xr(true)
        payments(true)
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
        serviceWorker(true)
        pushNotifications(true)
        notifications(true)
        serviceNotifications(true)
        remote(true)
        daemonGui(true)
        dsl(true)
    }

    internal fun isCommonServiceWorkerEnabled(): Boolean =
        serviceWorkerEnabled ||
            daemonGuiEnabled ||
            daemonGuiConfig.enabled ||
            serviceNotificationsEnabled ||
            serviceNotificationsConfig.enabled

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

    /** Returns `true` when `:extensions:data:schema` is active across common targets (explicit `schema()`, `media()`, or transitive `requiredExtensionModulePaths` such as `aiChat()`). */
    fun isCommonSchemaEnabled(): Boolean =
        ":extensions:data:schema" in enabledExtensionModulePathsForTarget(GenericUiVariantScope.COMMON) ||
            ":extensions:data:schema" in resolveTransitivelyRequiredModulePaths(GenericUiVariantScope.COMMON)

    /** Returns `true` when `:extensions:data:schema` is active on Desktop (including transitive `webView()` media/audio or contributor `requiredExtensionModulePaths`). */
    fun isDesktopSchemaEnabled(backends: GenericUiBackendsConfig): Boolean {
        val hasDesktop = backends.windowsEnabled ||
            backends.macosEnabled ||
            backends.gtkEnabled ||
            backends.kdeEnabled ||
            backends.swingConfig.enabled
        return hasDesktop && (
            ":extensions:data:schema" in enabledExtensionModulePathsForTarget(GenericUiVariantScope.DESKTOP_COMMON) ||
                ":extensions:data:schema" in resolveTransitivelyRequiredModulePaths(GenericUiVariantScope.DESKTOP_COMMON)
            )
    }

    /** Returns `true` when `:extensions:data:schema` is active on Common or any enabled Desktop target (including virtual/transitive `requiredExtensionModulePaths`). */
    fun isAnySchemaEnabled(backends: GenericUiBackendsConfig): Boolean =
        isCommonSchemaEnabled() || isDesktopSchemaEnabled(backends)

    private fun resolveTransitivelyRequiredModulePaths(targetScope: GenericUiVariantScope): Set<String> {
        val graph = resolveModuleGraph(targetScope, emptyMap())
        val descriptors = com.nexustools.genericui.plugin.spi.GenericUiExtensionContributorRegistry
            .allDescriptors(projectRootDirHint)
        val byPath = descriptors.associateBy { it.modulePath.trim() }
        val collected = LinkedHashSet<String>(graph.allActiveIncludingVirtual)
        val queue = ArrayDeque<String>(collected)
        while (queue.isNotEmpty()) {
            val current = queue.removeFirst()
            val desc = byPath[current] ?: continue
            val required = desc.requiredExtensionModulePaths +
                com.nexustools.genericui.plugin.spi.GenericUiExtensionContributor
                    .resolveMostSpecificList(desc.scopedRequiredExtensionModulePaths, targetScope)
            for (req in required) {
                if (collected.add(req)) {
                    queue.addLast(req)
                }
            }
        }
        return collected
    }

    @Transient
    internal var projectRootDirHint: java.io.File? = null

    /**
     * Returns virtual active extension module paths (where `emitModuleDependency == false`)
     * resolved for [targetScope] so SPI validation, KNode requirement syncing, and runtime
     * provider registration see them without emitting Gradle `project(...)` dependency lines.
     */
    internal fun activeVirtualModulePathsForTarget(
        targetScope: GenericUiVariantScope,
        extensionOverrides: Map<String, Boolean> = emptyMap()
    ): Set<String> {
        val graph = resolveModuleGraph(targetScope, extensionOverrides)
        val emitted = graph.emittedModules.toSet()
        return graph.allActiveIncludingVirtual.filterTo(linkedSetOf()) { it !in emitted }
    }

    /**
     * Returns the ordered list of enabled extension module paths resolved specifically for [targetScope],
     * including Desktop-only Alien + capability companion modules when `webView` is enabled.
     */
    fun enabledExtensionModulePathsForTarget(targetScope: GenericUiVariantScope): List<String> =
        resolveModuleGraph(targetScope, emptyMap()).emittedModules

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
        syncAllExtensionOptions()
        val graph = resolveModuleGraph(backendScope, extensionOverrides)
        val spiEnabledPaths = graph.allActiveIncludingVirtual.filterTo(linkedSetOf()) {
            it !in customModulePaths
        }
        val customPaths = customModulePaths.toSet()
        if (spiEnabledPaths.isEmpty() && customPaths.isEmpty()) {
            return emptyList()
        }
        val buildCtx = com.nexustools.genericui.plugin.spi.ExtensionBuildContext(
            projectRootDir = projectRootDirHint ?: java.io.File("."),
            projectName = "",
            appId = "",
            appName = "",
            appVersion = "",
            baseName = baseName,
            generatedPackageName = generatedPackageName,
            enabledExtensionModulePaths = spiEnabledPaths,
            customExtensionModulePaths = customPaths,
            extensionOptions = graph.effectiveOptions
        )
        return com.nexustools.genericui.plugin.spi.GenericUiExtensionContributorRegistry
            .collectProviderInstallerCalls(backendScope, buildCtx)
    }

    private data class ResolvedModuleGraph(
        val emittedModules: List<String>,
        val allActiveIncludingVirtual: Set<String>,
        val effectiveOptions: Map<String, String>
    )

    internal fun syncAllExtensionOptions() {
        syncServiceWorkerExtensionOptions()
        syncNotificationsExtensionOptions()
        syncServiceNotificationsExtensionOptions()
        syncPushNotificationsExtensionOptions()
        syncDaemonGuiExtensionOptions()
        syncWebViewExtensionOptions()
        syncWebViewDevToolsExtensionOptions()
        syncGpuProcessExtensionOptions()
        syncBoxPhysicsExtensionOptions()
    }

    private fun resolveModuleGraph(
        targetScope: GenericUiVariantScope,
        extensionOverrides: Map<String, Boolean>
    ): ResolvedModuleGraph {
        if (extensionOverrides.isEmpty()) {
            syncAllExtensionOptions()
        }
        val descriptors = com.nexustools.genericui.plugin.spi.GenericUiExtensionContributorRegistry
            .allDescriptors(projectRootDirHint)
        val descriptorsByPath = descriptors.associateBy { it.modulePath.trim() }
        val isDesktop = isDesktopTargetScope(targetScope)

        val seeds = directEnabledModuleSeeds(includeWebViewCapabilities = true, extensionOverrides = extensionOverrides)
        val rawWebView = ":extensions:ui:webview" in seeds
        val webViewDesktopActive = isDesktop && rawWebView

        if (webViewDesktopActive) {
            applyWebViewSeedCapabilities(
                seeds = seeds,
                descriptors = descriptors,
                extensionOverrides = extensionOverrides
            )
        } else if (isDesktop && isDesktopGpuProcessActive(
                rawGpuProcess = ":extensions:graphics:gpuprocess" in seeds,
                gpuProcessOverridePresent = hasExplicitOverride(
                    descriptorsByPath[":extensions:graphics:gpuprocess"],
                    ":extensions:graphics:gpuprocess",
                    extensionOverrides
                )
            )
        ) {
            seeds.add(":extensions:graphics:gpuprocess")
        }

        val expanded = expandRequiredModules(seeds, targetScope, extensionOverrides)
        val activeAll = linkedSetOf<String>()
        for (mod in expanded) {
            val desc = descriptorsByPath[mod]
            if (desc == null || desc.matchesTargetScope(targetScope)) {
                activeAll.add(mod)
            }
        }

        val effectiveOptions = computeEffectiveOptions(
            activeModules = activeAll,
            descriptors = descriptors,
            extensionOverrides = extensionOverrides
        )

        if (webViewDesktopActive) {
            addWebViewCapabilityCompanions(
                activeAll = activeAll,
                descriptors = descriptors,
                descriptorsByPath = descriptorsByPath,
                effectiveOptions = effectiveOptions,
                targetScope = targetScope,
                extensionOverrides = extensionOverrides
            )
            val reExpanded = expandRequiredModules(activeAll, targetScope, extensionOverrides)
            for (mod in reExpanded) {
                val desc = descriptorsByPath[mod]
                if (desc == null || desc.matchesTargetScope(targetScope)) {
                    activeAll.add(mod)
                }
            }
        }

        val emitted = buildList {
            for (mod in activeAll) {
                val desc = descriptorsByPath[mod]
                if (desc != null && (!desc.emitModuleDependency || !desc.matchesTargetScope(targetScope))) {
                    continue
                }
                if (mod !in this) add(mod)
            }
            val dslActive = overrideValue(dslEnabled, listOf("dsl", ":extensions:ui:dsl"), extensionOverrides)
            if (dslActive) {
                if (":extensions:ui:dsl" !in this) add(":extensions:ui:dsl")
                for (mod in activeAll) {
                    val desc = descriptorsByPath[mod]
                    if (desc != null && !desc.emitModuleDependency) continue
                    val dslMod = desc?.dslModulePath?.trim()?.takeIf { it.isNotEmpty() }
                        ?: if (desc == null && mod in customModulePaths) {
                            if (mod.endsWith(":dsl")) mod else "$mod:dsl"
                        } else {
                            null
                        }
                    if (dslMod != null && dslMod !in this) {
                        val dslDesc = descriptorsByPath[dslMod]
                        if (dslDesc == null || dslDesc.matchesTargetScope(targetScope)) {
                            add(dslMod)
                        }
                    }
                }
            }
            for (customDsl in customDslModulePaths) {
                if (customDsl !in this) add(customDsl)
            }
        }

        return ResolvedModuleGraph(
            emittedModules = emitted,
            allActiveIncludingVirtual = activeAll,
            effectiveOptions = effectiveOptions
        )
    }

    private fun directEnabledModuleSeeds(
        includeWebViewCapabilities: Boolean,
        extensionOverrides: Map<String, Boolean> = emptyMap()
    ): LinkedHashSet<String> {
        val result = linkedSetOf<String>()
        val bindings = listOf(
            Triple(":extensions:graphics:gpu", gpuEnabled, listOf("gpu")),
            Triple(
                ":extensions:graphics:gpuprocess",
                gpuProcessEnabled || gpuProcessConfig.enabled,
                listOf("gpuProcess", "gpuprocess")
            ),
            Triple(":extensions:graphics:imageprocessing", imageProcessingEnabled, listOf("imageProcessing", "imageprocessing")),
            Triple(":extensions:graphics:svg", svgEnabled, listOf("svg")),
            Triple(":extensions:ui:overlay", overlayEnabled, listOf("overlay")),
            Triple(":extensions:data:schema", schemaEnabled, listOf("schema")),
            Triple(":extensions:graphics:canvas2d", canvas2dEnabled, listOf("canvas2d")),
            Triple(":extensions:graphics:canvas3d", canvas3dEnabled, listOf("canvas3d")),
            Triple(":extensions:media:media", mediaEnabled, listOf("media")),
            Triple(":extensions:media:mediacontrols", mediaControlsEnabled, listOf("mediaControls", "mediacontrols")),
            Triple(":extensions:media:capture", mediaCaptureEnabled, listOf("mediaCapture", "capture")),
            Triple(":extensions:media:speech2text", speech2textEnabled, listOf("speech2text", "speech2Text")),
            Triple(":extensions:media:text2speech", text2speechEnabled, listOf("text2speech", "textToSpeech")),
            Triple(":extensions:graphics:xr", xrEnabled, listOf("xr")),
            Triple(":extensions:system:payments", paymentsEnabled, listOf("payments")),
            Triple(":extensions:ui:webview", webViewEnabled, listOf("webView", "webview")),
            Triple(
                ":extensions:ui:webviewdevtools",
                webViewDevToolsEnabled,
                listOf("webViewDevTools", "webviewdevtools", "devtools")
            ),
            Triple(":extensions:ui:wysiwyg", wysiwygEnabled, listOf("wysiwyg")),
            Triple(":extensions:ui:codeeditor", codeEditorEnabled, listOf("codeEditor", "codeeditor")),
            Triple(":extensions:ui:aichat", aiChatEnabled, listOf("aiChat", "aichat")),
            Triple(":extensions:graphics:threejs", threeJsEnabled, listOf("threeJs", "threejs")),
            Triple(":extensions:physics:box2d", box2dEnabled, listOf("box2d")),
            Triple(":extensions:physics:box3d", box3dEnabled, listOf("box3d")),
            Triple(":extensions:game:gamepad", gamepadEnabled, listOf("gamepad")),
            Triple(":extensions:game:engine", engineEnabled, listOf("engine")),
            Triple(":extensions:game:engine2d", engine2dEnabled, listOf("engine2d", "engine2D")),
            Triple(":extensions:game:engine3d", engine3dEnabled, listOf("engine3d", "engine3D")),
            Triple(":extensions:ui:alien", alienEnabled, listOf("alien")),
            Triple(":extensions:ui:pip", pipEnabled, listOf("pip", "PiP")),
            Triple(":extensions:ui:remote", remoteEnabled, listOf("remote")),
            Triple(":extensions:system:serviceworker", serviceWorkerEnabled, listOf("serviceWorker", "serviceworker")),
            Triple(
                ":extensions:system:notifications",
                notificationsEnabled || notificationsConfig.enabled,
                listOf("notifications")
            ),
            Triple(
                ":extensions:system:servicenotifications",
                serviceNotificationsEnabled || serviceNotificationsConfig.enabled,
                listOf("serviceNotifications", "servicenotifications")
            ),
            Triple(
                ":extensions:system:pushnotifications",
                pushNotificationsEnabled || pushNotificationsConfig.enabled,
                listOf("pushNotifications", "pushnotifications")
            ),
            Triple(
                ":extensions:system:daemongui",
                daemonGuiEnabled || daemonGuiConfig.enabled,
                listOf("daemonGui", "daemongui")
            )
        )
        for ((modPath, defaultVal, keys) in bindings) {
            if (overrideValue(defaultVal, keys + modPath, extensionOverrides)) {
                result.add(modPath)
            }
        }
        for (customMod in customModulePaths) {
            val trimmed = customMod.trim()
            if (trimmed.isNotEmpty() && overrideValue(true, listOf(trimmed), extensionOverrides)) {
                result.add(trimmed)
            }
        }
        if (extensionOverrides.isNotEmpty()) {
            val descriptors = com.nexustools.genericui.plugin.spi.GenericUiExtensionContributorRegistry
                .allDescriptors(projectRootDirHint)
            for (desc in descriptors) {
                val explicit = explicitOverride(desc, desc.modulePath, extensionOverrides)
                if (explicit == true) {
                    result.add(desc.modulePath)
                } else if (explicit == false) {
                    result.remove(desc.modulePath)
                }
            }
        }
        if (!includeWebViewCapabilities && !webViewEnabled) {
            result.remove(":extensions:ui:webview")
        }
        return result
    }

    private fun applyWebViewSeedCapabilities(
        seeds: LinkedHashSet<String>,
        descriptors: List<com.nexustools.genericui.plugin.spi.GenericUiExtensionDescriptor>,
        extensionOverrides: Map<String, Boolean>
    ) {
        val byPath = descriptors.associateBy { it.modulePath.trim() }
        for (desc in descriptors) {
            val cap = desc.webViewCapability ?: continue
            val ov = explicitOverride(desc, desc.modulePath, extensionOverrides)
            if (ov == false) continue

            if (desc.modulePath == ":extensions:graphics:gpuprocess") {
                val rawGpuProcess = desc.modulePath in seeds
                val ovPresent = ov != null
                if (isDesktopGpuProcessActive(rawGpuProcess = rawGpuProcess, gpuProcessOverridePresent = ovPresent)) {
                    seeds.add(desc.modulePath)
                } else {
                    seeds.remove(desc.modulePath)
                }
                continue
            }

            val triggerPath = (cap.triggerModulePath ?: desc.modulePath).trim()
            if (isKNodeTriggerPath(triggerPath) || triggerPath in activeKNodeExtensionPaths) {
                val (specVal, explicitSpecVal) = webViewConfig.capabilityState(cap.specProperty) ?: continue
                val resolvedKNodePath = if (isKNodeTriggerPath(triggerPath)) {
                    resolveKNodeTriggerModulePath(triggerPath)
                } else {
                    triggerPath
                }
                val active = explicitSpecVal ?: (specVal || (resolvedKNodePath in activeKNodeExtensionPaths))
                if (active) {
                    seeds.add(desc.modulePath)
                }
                continue
            }

            if (!cap.enableTriggerOnWebViewOptIn && desc.modulePath == cap.companionModulePath) {
                continue
            }
            val (specVal, _) = webViewConfig.capabilityState(cap.specProperty) ?: continue
            if (specVal) {
                seeds.add(desc.modulePath)
                for (alsoReq in cap.alsoRequiresExtensionPaths) {
                    val alsoDesc = byPath[alsoReq]
                    val alsoOv = explicitOverride(alsoDesc, alsoReq, extensionOverrides)
                    if (alsoOv == false) continue
                    val alsoCap = alsoDesc?.webViewCapability
                    val alsoCapExplicit = alsoCap?.let { webViewConfig.capabilityState(it.specProperty)?.second }
                    if (alsoCapExplicit != false) {
                        seeds.add(alsoReq)
                    }
                }
            }
        }
    }

    private fun expandRequiredModules(
        initialSeeds: Set<String>,
        targetScope: GenericUiVariantScope,
        extensionOverrides: Map<String, Boolean>
    ): LinkedHashSet<String> {
        val descriptors = com.nexustools.genericui.plugin.spi.GenericUiExtensionContributorRegistry
            .allDescriptors(projectRootDirHint)
        val byPath = descriptors.associateBy { it.modulePath.trim() }
        val active = linkedSetOf<String>().apply { addAll(initialSeeds) }
        var changed: Boolean
        do {
            changed = false
            val snapshot = active.toList()
            for (mod in snapshot) {
                val desc = byPath[mod] ?: continue
                if (!desc.matchesTargetScope(targetScope)) continue

                val required = desc.requiredExtensionModulePaths +
                    com.nexustools.genericui.plugin.spi.GenericUiExtensionContributor
                        .resolveMostSpecificList(desc.scopedRequiredExtensionModulePaths, targetScope)
                for (req in required) {
                    val reqDesc = byPath[req]
                    if (reqDesc != null && !reqDesc.matchesTargetScope(targetScope)) continue
                    if (explicitOverride(reqDesc, req, extensionOverrides) == false) continue
                    if (active.add(req)) changed = true
                }

                for ((triggerPath, companionPath) in desc.companionModules) {
                    if (triggerPath !in active) continue
                    // WebView companions are gated via effective WebView capability flags below.
                    if (triggerPath == ":extensions:ui:webview" && desc.webViewCapability != null) continue
                    val compDesc = byPath[companionPath]
                    if (compDesc != null && !compDesc.matchesTargetScope(targetScope)) continue
                    if (explicitOverride(compDesc, companionPath, extensionOverrides) == false) continue
                    if (active.add(companionPath)) changed = true
                }
            }
        } while (changed)
        return active
    }

    private fun computeEffectiveOptions(
        activeModules: Set<String>,
        descriptors: List<com.nexustools.genericui.plugin.spi.GenericUiExtensionDescriptor>,
        extensionOverrides: Map<String, Boolean>
    ): Map<String, String> {
        val opts = LinkedHashMap(extensionOptions)
        for (desc in descriptors) {
            val cap = desc.webViewCapability ?: continue
            val (_, explicitVal) = webViewConfig.capabilityState(cap.specProperty) ?: continue
            val ov = explicitOverride(desc, desc.modulePath, extensionOverrides)
            if (ov == false) {
                opts[cap.optionKey] = "false"
                continue
            }
            if (explicitVal == false) {
                opts[cap.optionKey] = "false"
                continue
            }
            val triggerPath = (cap.triggerModulePath ?: desc.modulePath).trim()
            val resolvedTrigger = if (isKNodeTriggerPath(triggerPath)) {
                resolveKNodeTriggerModulePath(triggerPath)
            } else {
                triggerPath
            }
            val isTriggered = triggerPath in activeModules ||
                resolvedTrigger in activeModules ||
                (isKNodeTriggerPath(triggerPath) && desc.modulePath in activeModules) ||
                (resolvedTrigger in activeKNodeExtensionPaths && desc.modulePath in activeModules) ||
                ov == true
            if (isTriggered) {
                opts[cap.optionKey] = "true"
            }
        }
        return opts
    }

    private fun addWebViewCapabilityCompanions(
        activeAll: MutableSet<String>,
        descriptors: List<com.nexustools.genericui.plugin.spi.GenericUiExtensionDescriptor>,
        descriptorsByPath: Map<String, com.nexustools.genericui.plugin.spi.GenericUiExtensionDescriptor>,
        effectiveOptions: Map<String, String>,
        targetScope: GenericUiVariantScope,
        extensionOverrides: Map<String, Boolean>
    ) {
        for (desc in descriptors) {
            val cap = desc.webViewCapability ?: continue
            val companionPath = cap.companionModulePath.trim()
            if (companionPath.isEmpty()) continue
            val companionDesc = descriptorsByPath[companionPath]
            if (companionDesc != null && !companionDesc.matchesTargetScope(targetScope)) continue
            if (explicitOverride(companionDesc, companionPath, extensionOverrides) == false) continue

            val optEnabled = effectiveOptions[cap.optionKey]?.toBooleanStrictOrNull() ?: cap.defaultEnabled
            if (!optEnabled) continue

            val triggerPath = (cap.triggerModulePath ?: desc.modulePath).trim()
            val resolvedTrigger = if (isKNodeTriggerPath(triggerPath)) {
                resolveKNodeTriggerModulePath(triggerPath)
            } else {
                triggerPath
            }
            val sourceActive = if (isKNodeTriggerPath(triggerPath)) {
                desc.modulePath in activeAll ||
                    resolvedTrigger in activeAll ||
                    resolvedTrigger in activeKNodeExtensionPaths ||
                    optEnabled
            } else {
                desc.modulePath in activeAll ||
                    triggerPath in activeAll ||
                    triggerPath in activeKNodeExtensionPaths
            }
            if (sourceActive) {
                activeAll.add(companionPath)
            }
        }
        for (companionPath in com.nexustools.genericui.plugin.spi.WebViewExtensionContributor
            .companionModulePathsFor(activeAll + activeKNodeExtensionPaths, effectiveOptions)
        ) {
            val compDesc = descriptorsByPath[companionPath]
            if (compDesc != null && !compDesc.matchesTargetScope(targetScope)) continue
            if (explicitOverride(compDesc, companionPath, extensionOverrides) == false) continue
            activeAll.add(companionPath)
        }
    }

    private fun overrideValue(
        defaultValue: Boolean,
        keys: Collection<String>,
        extensionOverrides: Map<String, Boolean>
    ): Boolean {
        for (k in keys) {
            extensionOverrides[k]?.let { return it }
        }
        return defaultValue
    }

    private fun explicitOverride(
        descriptor: com.nexustools.genericui.plugin.spi.GenericUiExtensionDescriptor?,
        modulePath: String,
        extensionOverrides: Map<String, Boolean>
    ): Boolean? {
        if (extensionOverrides.isEmpty()) return null
        extensionOverrides[modulePath]?.let { return it }
        if (descriptor != null) {
            descriptor.dslAlias?.let { alias ->
                extensionOverrides[alias]?.let { return it }
            }
            for (alias in descriptor.dslAliases) {
                extensionOverrides[alias]?.let { return it }
            }
        }
        return null
    }

    private fun hasExplicitOverride(
        descriptor: com.nexustools.genericui.plugin.spi.GenericUiExtensionDescriptor?,
        modulePath: String,
        extensionOverrides: Map<String, Boolean>
    ): Boolean = explicitOverride(descriptor, modulePath, extensionOverrides) != null

    private fun isKNodeTriggerPath(rawPath: String): Boolean =
        rawPath.trim().startsWith("knode:", ignoreCase = true)

    private fun resolveKNodeTriggerModulePath(rawPath: String): String {
        val token = rawPath.trim().substringAfter(':').trim()
        return KNodeExtensionsConfig.normalizeExtensionPath(
            when (token.lowercase()) {
                "websockets-client", "websockets:client" -> KNodeExtensionsConfig.MODULE_WEBSOCKETS_CLIENT
                "binary-codecs" -> KNodeExtensionsConfig.MODULE_BINARY_CODECS
                "fetchcache" -> KNodeExtensionsConfig.MODULE_FETCHCACHE
                "nulllogger" -> KNodeExtensionsConfig.MODULE_NULLLOGGER
                "aitooling" -> KNodeExtensionsConfig.MODULE_AITOOLING
                "webrtc" -> KNodeExtensionsConfig.MODULE_WEBRTC
                "location" -> KNodeExtensionsConfig.MODULE_LOCATION
                "bluetooth" -> KNodeExtensionsConfig.MODULE_BLUETOOTH
                "usb" -> KNodeExtensionsConfig.MODULE_USB
                "webauthn" -> KNodeExtensionsConfig.MODULE_WEBAUTHN
                "schema" -> KNodeExtensionsConfig.MODULE_SCHEMA
                else -> token
            }
        )
    }

    private fun isDesktopTargetScope(scope: GenericUiVariantScope): Boolean =
        GenericUiVariantScope.DESKTOP_COMMON.matchesBackend(scope)
}
