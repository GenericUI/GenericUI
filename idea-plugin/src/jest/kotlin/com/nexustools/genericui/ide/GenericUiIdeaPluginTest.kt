package com.nexustools.genericui.ide

import com.nexustools.genericui.ide.generator.GenericUiBuildFileInspector
import com.nexustools.genericui.ide.generator.GenericUiGradleScriptGenerator
import com.nexustools.genericui.ide.generator.GenericUiStarterSourceGenerator
import com.nexustools.genericui.ide.model.ExtensionSelection
import com.nexustools.genericui.ide.model.GenericUiCompanionFileTemplate
import com.nexustools.genericui.ide.model.GenericUiDescriptorException
import com.nexustools.genericui.ide.model.GenericUiDescriptorJsonParser
import com.nexustools.genericui.ide.model.GenericUiExtensionCatalog
import com.nexustools.genericui.ide.model.GenericUiExtensionDescriptor
import com.nexustools.genericui.ide.model.GenericUiProjectConfig
import com.nexustools.genericui.ide.model.GenericUiProjectTemplateType
import com.nexustools.genericui.ide.model.GenericUiStarterSnippet
import com.nexustools.genericui.ide.model.GenericUiStarterTemplate
import com.nexustools.genericui.ide.model.GenericUiTargetBackend
import com.nexustools.genericui.ide.service.GenericUiPluginActions
import com.nexustools.genericui.ide.service.GenericUiProjectManagerService
import com.nexustools.genericui.ide.ui.GenericUiTargetCheckboxPanel
import com.nexustools.knode.idea.model.KNodeExtensionModule
import com.nexustools.knode.idea.model.KNodeTargetBackend
import com.nexustools.knode.jest.dsl.JestSuite
import com.nexustools.knode.jest.dsl.JestSuiteNode
import com.nexustools.knode.jest.dsl.jestSuite
import java.net.URLClassLoader
import java.nio.charset.StandardCharsets
import java.nio.file.FileVisitResult
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.SimpleFileVisitor
import java.nio.file.attribute.BasicFileAttributes
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

private fun deleteDirectorySafe(root: Path) {
    if (!Files.exists(root)) return
    Files.walkFileTree(root, object : SimpleFileVisitor<Path>() {
        override fun preVisitDirectory(dir: Path, attrs: BasicFileAttributes): FileVisitResult {
            if (dir != root && (Files.isSymbolicLink(dir) || attrs.isOther)) {
                Files.deleteIfExists(dir)
                return FileVisitResult.SKIP_SUBTREE
            }
            return FileVisitResult.CONTINUE
        }

        override fun visitFile(file: Path, attrs: BasicFileAttributes): FileVisitResult {
            Files.deleteIfExists(file)
            return FileVisitResult.CONTINUE
        }

        override fun postVisitDirectory(dir: Path, exc: java.io.IOException?): FileVisitResult {
            Files.deleteIfExists(dir)
            return FileVisitResult.CONTINUE
        }
    })
}

private fun writeFixtureWorkspaceDescriptors(workspaceRoot: Path) {
    fun writeExt(moduleDir: String, fileName: String, json: String) {
        val dir = workspaceRoot.resolve("extensions/$moduleDir/src/commonMain/resources/META-INF/genericui/extensions")
        Files.createDirectories(dir)
        Files.writeString(dir.resolve(fileName), json.trimIndent(), StandardCharsets.UTF_8)
    }

    writeExt(
        "graphics/gpu",
        "gpu.json",
        """
        {
          "id": "gpu",
          "dslMethodName": "gpu",
          "category": "Graphics",
          "displayName": "GPU Acceleration (:extensions:graphics:gpu)",
          "description": "Unified Vulkan primary + OpenGL ES fallback GPU contexts",
          "modulePath": ":extensions:graphics:gpu",
          "enablesGraphicsConfig": true,
          "enablesCanvas3dOptions": true,
          "sortOrder": 10
        }
        """
    )
    writeExt(
        "graphics/gpuprocess",
        "gpuprocess.json",
        """
        {
          "id": "gpuProcess",
          "dslMethodName": "gpuProcess",
          "category": "Graphics",
          "displayName": "GPU Process (:extensions:graphics:gpuprocess)",
          "description": "Shared out-of-process desktop GPU worker",
          "modulePath": ":extensions:graphics:gpuprocess",
          "requiredExtensions": ["gpu"],
          "requiredKNodeExtensions": ["ipc"],
          "sortOrder": 15
        }
        """
    )
    writeExt(
        "graphics/imageprocessing",
        "imageprocessing.json",
        """
        {
          "id": "imageprocessing",
          "dslMethodName": "imageProcessing",
          "category": "Graphics",
          "displayName": "GPU Image Processing (:extensions:graphics:imageprocessing)",
          "modulePath": ":extensions:graphics:imageprocessing",
          "requiredExtensions": ["gpu"],
          "sortOrder": 20
        }
        """
    )
    writeExt(
        "graphics/svg",
        "svg.json",
        """
        {
          "id": "svg",
          "dslMethodName": "svg",
          "category": "Graphics",
          "displayName": "SVG Vector Renderer (:extensions:graphics:svg)",
          "description": "Cross-platform W3C SVG DOM scene graph and software rasterizer",
          "modulePath": ":extensions:graphics:svg",
          "dslModulePath": ":extensions:graphics:svg:dsl",
          "alienModulePath": ":extensions:graphics:svg:alien",
          "remoteModulePath": ":extensions:graphics:svg:remote",
          "webviewModulePath": ":extensions:graphics:svg:webview",
          "requiredKNodeExtensions": ["htmlparser"],
          "sortOrder": 30
        }
        """
    )
    writeExt(
        "graphics/canvas2d",
        "canvas2d.json",
        """
        {
          "id": "canvas2d",
          "dslMethodName": "canvas2d",
          "category": "Graphics",
          "displayName": "Canvas 2D (:extensions:graphics:canvas2d)",
          "modulePath": ":extensions:graphics:canvas2d",
          "dslModulePath": ":extensions:graphics:canvas2d:dsl",
          "alienModulePath": ":extensions:graphics:canvas2d:alien",
          "remoteModulePath": ":extensions:graphics:canvas2d:remote",
          "requiredExtensions": ["gpu", "imageprocessing", "overlay"],
          "sortOrder": 40
        }
        """
    )
    writeExt(
        "graphics/canvas3d",
        "canvas3d.json",
        """
        {
          "id": "canvas3d",
          "dslMethodName": "canvas3d",
          "category": "Graphics",
          "displayName": "Canvas 3D GL & Vulkan (:extensions:graphics:canvas3d)",
          "modulePath": ":extensions:graphics:canvas3d",
          "dslModulePath": ":extensions:graphics:canvas3d:dsl",
          "alienModulePath": ":extensions:graphics:canvas3d:alien",
          "remoteModulePath": ":extensions:graphics:canvas3d:remote",
          "webviewModulePath": ":extensions:graphics:canvas3d:webview",
          "requiredExtensions": ["gpu", "imageprocessing", "canvas2d", "overlay"],
          "enablesGraphicsConfig": true,
          "enablesCanvas3dOptions": true,
          "sortOrder": 50
        }
        """
    )
    writeExt(
        "graphics/threejs",
        "threejs.json",
        """
        {
          "id": "threejs",
          "dslMethodName": "threeJs",
          "category": "Graphics",
          "displayName": "Three.js 3D Scene Graph (:extensions:graphics:threejs)",
          "modulePath": ":extensions:graphics:threejs",
          "dslModulePath": ":extensions:graphics:threejs:dsl",
          "requiredExtensions": ["gpu", "imageprocessing", "canvas2d", "canvas3d", "overlay"],
          "sortOrder": 60
        }
        """
    )
    writeExt(
        "physics/box3d",
        "box3d.json",
        """
        {
          "id": "box3d",
          "dslMethodName": "box3d",
          "category": "Physics",
          "displayName": "Box3D Physics (:extensions:physics:box3d)",
          "modulePath": ":extensions:physics:box3d",
          "dslModulePath": ":extensions:physics:box3d:dsl",
          "requiredExtensions": ["canvas3d", "threejs"],
          "sortOrder": 110
        }
        """
    )
    writeExt(
        "game/gamepad",
        "gamepad.json",
        """
        {
          "id": "gamepad",
          "dslMethodName": "gamepad",
          "category": "Game & Input",
          "displayName": "Gamepad Input (:extensions:game:gamepad)",
          "modulePath": ":extensions:game:gamepad",
          "webviewModulePath": ":extensions:game:gamepad:webview",
          "sortOrder": 200
        }
        """
    )
    writeExt(
        "game/engine",
        "engine.json",
        """
        {
          "id": "engine",
          "dslMethodName": "engine",
          "category": "Game & Input",
          "displayName": "Game Engine Core (:extensions:game:engine)",
          "modulePath": ":extensions:game:engine",
          "dslModulePath": ":extensions:game:engine:dsl",
          "requiredExtensions": ["gamepad"],
          "sortOrder": 210
        }
        """
    )
    writeExt(
        "game/engine2d",
        "engine2d.json",
        """
        {
          "id": "engine2d",
          "dslMethodName": "engine2d",
          "dslAliases": ["engine2D"],
          "category": "Game & Input",
          "displayName": "2D Game Engine (:extensions:game:engine2d)",
          "modulePath": ":extensions:game:engine2d",
          "dslModulePath": ":extensions:game:engine2d:dsl",
          "requiredExtensions": ["engine", "canvas2d", "imageprocessing"],
          "sortOrder": 220,
          "starterTemplates": [
            {
              "id": "game_2d",
              "displayName": "2D Game Stage (Descriptor Template)",
              "description": "2D game stage contributed from engine2d descriptor.",
              "defaultExtensions": ["engine2d", "dsl"],
              "fragmentTitleSuffix": " - 2D Stage",
              "imports": ["example.ext.engine2d.Game2DCanvasHost"],
              "dslImports": ["example.ext.engine2d.dsl.game2DCanvas"],
              "onCreateLines": ["val host = Game2DCanvasHost()", "addChild(host.canvas)"],
              "dslOnCreateLines": ["game2DCanvas(width = 1280, height = 720, autoStart = true)"]
            }
          ]
        }
        """
    )
    writeExt(
        "data/schema",
        "schema.json",
        """
        {
          "id": "schema",
          "dslMethodName": "schema",
          "category": "Data",
          "displayName": "Meta-Schema Forms (:extensions:data:schema)",
          "modulePath": ":extensions:data:schema",
          "dslModulePath": ":extensions:data:schema:dsl",
          "requiredKNodeExtensions": ["schema"],
          "sortOrder": 400
        }
        """
    )
    writeExt(
        "media/media",
        "media.json",
        """
        {
          "id": "media",
          "dslMethodName": "media",
          "category": "Media",
          "displayName": "Media Player (:extensions:media:media)",
          "modulePath": ":extensions:media:media",
          "dslModulePath": ":extensions:media:media:dsl",
          "alienModulePath": ":extensions:media:media:alien",
          "remoteModulePath": ":extensions:media:media:remote",
          "requiredExtensions": ["overlay", "schema"],
          "sortOrder": 300
        }
        """
    )
    writeExt(
        "system/notifications",
        "notifications.json",
        """
        {
          "id": "notifications",
          "dslMethodName": "notifications",
          "category": "System",
          "displayName": "OS Notifications (:extensions:system:notifications)",
          "modulePath": ":extensions:system:notifications",
          "webviewModulePath": ":extensions:system:notifications:webview",
          "sortOrder": 500
        }
        """
    )
    writeExt(
        "system/serviceworker",
        "serviceworker.json",
        """
        {
          "id": "serviceWorker",
          "dslMethodName": "serviceWorker",
          "category": "System",
          "displayName": "Background Service Worker (:extensions:system:serviceworker)",
          "modulePath": ":extensions:system:serviceworker",
          "requiredKNodeExtensions": ["ipc"],
          "sortOrder": 510,
          "starterSnippets": [
            {
              "id": "workerBridgeNote",
              "templateIds": ["*"],
              "onCreateLines": ["// ServiceWorker channel active for {{projectName}}"]
            }
          ],
          "companionFiles": [
            {
              "relativePathTemplate": "src/commonMain/kotlin/{{packagePath}}/GeneratedWorkerCompanion.kt",
              "description": "Descriptor-contributed worker companion",
              "contentTemplate": "package {{packageName}}\n\nclass GeneratedWorkerCompanion {\n    val app: String = \"{{projectName}}\"\n}\n"
            }
          ]
        }
        """
    )
    writeExt(
        "system/servicenotifications",
        "servicenotifications.json",
        """
        {
          "id": "serviceNotifications",
          "dslMethodName": "serviceNotifications",
          "category": "System",
          "displayName": "Service Notifications (:extensions:system:servicenotifications)",
          "modulePath": ":extensions:system:servicenotifications",
          "requiredExtensions": ["notifications", "serviceWorker"],
          "sortOrder": 520
        }
        """
    )
    writeExt(
        "system/pushnotifications",
        "pushnotifications.json",
        """
        {
          "id": "pushNotifications",
          "dslMethodName": "pushNotifications",
          "category": "System",
          "displayName": "Push Notifications (:extensions:system:pushnotifications)",
          "modulePath": ":extensions:system:pushnotifications",
          "sortOrder": 530
        }
        """
    )
    writeExt(
        "system/daemongui",
        "daemongui.json",
        """
        {
          "id": "daemonGui",
          "dslMethodName": "daemonGui",
          "category": "System",
          "displayName": "Daemon GUI (:extensions:system:daemongui)",
          "modulePath": ":extensions:system:daemongui",
          "requiredExtensions": ["serviceWorker", "schema", "remote"],
          "sortOrder": 540
        }
        """
    )
    writeExt(
        "ui/webview/webrtc",
        "extensions.ui.webview.webrtc.json",
        """
        {
          "id": "extensions.ui.webview.webrtc",
          "dslMethodName": "webViewWebRtc",
          "category": "UI",
          "displayName": "WebView WebRTC (:extensions:ui:webview:webrtc)",
          "modulePath": ":extensions:ui:webview:webrtc",
          "requiredExtensions": ["webView"],
          "requiredKNodeExtensions": ["webrtc"],
          "sortOrder": 660
        }
        """
    )
    writeExt(
        "ui/webview/location",
        "extensions.ui.webview.location.json",
        """
        {
          "id": "extensions.ui.webview.location",
          "dslMethodName": "webViewLocation",
          "category": "UI",
          "displayName": "WebView Location (:extensions:ui:webview:location)",
          "modulePath": ":extensions:ui:webview:location",
          "requiredExtensions": ["webView"],
          "requiredKNodeExtensions": ["location"],
          "sortOrder": 661
        }
        """
    )
    writeExt(
        "ui/webview/bluetooth",
        "extensions.ui.webview.bluetooth.json",
        """
        {
          "id": "extensions.ui.webview.bluetooth",
          "dslMethodName": "webViewBluetooth",
          "category": "UI",
          "displayName": "WebView Bluetooth (:extensions:ui:webview:bluetooth)",
          "modulePath": ":extensions:ui:webview:bluetooth",
          "requiredExtensions": ["webView"],
          "requiredKNodeExtensions": ["bluetooth"],
          "sortOrder": 662
        }
        """
    )
    writeExt(
        "ui/webview/usb",
        "extensions.ui.webview.usb.json",
        """
        {
          "id": "extensions.ui.webview.usb",
          "dslMethodName": "webViewUsb",
          "category": "UI",
          "displayName": "WebView USB (:extensions:ui:webview:usb)",
          "modulePath": ":extensions:ui:webview:usb",
          "requiredExtensions": ["webView"],
          "requiredKNodeExtensions": ["usb"],
          "sortOrder": 663
        }
        """
    )
    writeExt(
        "ui/webview/webauthn",
        "extensions.ui.webview.webauthn.json",
        """
        {
          "id": "extensions.ui.webview.webauthn",
          "dslMethodName": "webViewWebAuthn",
          "category": "UI",
          "displayName": "WebView WebAuthn (:extensions:ui:webview:webauthn)",
          "modulePath": ":extensions:ui:webview:webauthn",
          "requiredExtensions": ["webView"],
          "requiredKNodeExtensions": ["webauthn"],
          "sortOrder": 664
        }
        """
    )
    writeExt(
        "ui/dsl",
        "dsl.json",
        """
        {
          "id": "dsl",
          "dslMethodName": "dsl",
          "category": "UI",
          "displayName": "Component DSL (:extensions:ui:dsl)",
          "modulePath": ":extensions:ui:dsl",
          "activatesCompanionRole": "dsl",
          "sortOrder": 600,
          "starterSnippets": [
            {
              "id": "dslStyling",
              "templateIds": ["*"],
              "replacesCoreStyling": true,
              "dslImports": [
                "com.nexustools.genericui.ext.dsl.bootstrap",
                "com.nexustools.genericui.ext.dsl.style"
              ],
              "dslOnCreateLines": [
                "bootstrap {",
                "    padding = SpacingScale.S3",
                "}",
                "style {",
                "    cursor = CssCursor.DEFAULT",
                "}"
              ]
            }
          ]
        }
        """
    )
    writeExt(
        "ui/overlay",
        "overlay.json",
        """
        {
          "id": "overlay",
          "dslMethodName": "overlay",
          "category": "UI",
          "displayName": "Overlay System (:extensions:ui:overlay)",
          "modulePath": ":extensions:ui:overlay",
          "dslModulePath": ":extensions:ui:overlay:dsl",
          "sortOrder": 610
        }
        """
    )
    writeExt(
        "ui/remote",
        "remote.json",
        """
        {
          "id": "remote",
          "dslMethodName": "remote",
          "category": "UI",
          "displayName": "Remote UI (:extensions:ui:remote)",
          "modulePath": ":extensions:ui:remote",
          "activatesCompanionRole": "remote",
          "sortOrder": 620
        }
        """
    )
    writeExt(
        "ui/alien",
        "alien.json",
        """
        {
          "id": "alien",
          "dslMethodName": "alien",
          "category": "UI",
          "displayName": "Alien Canvas2D (:extensions:ui:alien)",
          "modulePath": ":extensions:ui:alien",
          "dslModulePath": ":extensions:ui:alien:dsl",
          "activatesCompanionRole": "alien",
          "requiredExtensions": ["gpu", "imageprocessing", "canvas2d", "overlay"],
          "sortOrder": 630
        }
        """
    )
    writeExt(
        "ui/webview",
        "webview.json",
        """
        {
          "id": "webView",
          "dslMethodName": "webView",
          "dslAliases": ["webview"],
          "category": "UI",
          "displayName": "Hybrid WebView (:extensions:ui:webview)",
          "modulePath": ":extensions:ui:webview",
          "dslModulePath": ":extensions:ui:webview:dsl",
          "requiredExtensions": ["gpu", "imageprocessing", "svg", "canvas2d", "canvas3d", "media", "schema", "overlay", "alien"],
          "requiredKNodeExtensions": ["ipc", "htmlparser", "websockets"],
          "sortOrder": 640
        }
        """
    )
    writeExt(
        "ui/webviewdevtools",
        "webviewdevtools.json",
        """
        {
          "id": "webViewDevTools",
          "dslMethodName": "webViewDevTools",
          "dslAliases": ["devtools"],
          "category": "UI",
          "displayName": "WebView DevTools (:extensions:ui:webviewdevtools)",
          "modulePath": ":extensions:ui:webviewdevtools",
          "requiredExtensions": ["webView"],
          "sortOrder": 650
        }
        """
    )
    writeExt(
        "ui/codeeditor",
        "codeeditor.json",
        """
        {
          "id": "codeeditor",
          "dslMethodName": "codeEditor",
          "dslAliases": ["useCodeEditor"],
          "category": "UI",
          "displayName": "IDE Code Editor (:extensions:ui:codeeditor)",
          "modulePath": ":extensions:ui:codeeditor",
          "dslModulePath": ":extensions:ui:codeeditor:dsl",
          "sortOrder": 660
        }
        """
    )
}

@JestSuite
val genericUiIdeaPluginSuite: JestSuiteNode = jestSuite("GenericUiIdeaPluginTest") {

    it("checkbox panel defaults to plain UI with gated GPU/Canvas3D checkboxes and quick target presets", timeoutMs = 15_000L) {
        val workspaceDir = Files.createTempDirectory("genericui_panel_catalog_")
        try {
            writeFixtureWorkspaceDescriptors(workspaceDir)
            val catalog = GenericUiExtensionCatalog.discover(genericUiLibPath = workspaceDir.toString())
            val panel = GenericUiTargetCheckboxPanel(initialCatalog = catalog)

            // Default selection should be allExceptSwing(), with GPU/Swing Canvas3D gated OFF
            expect(panel.getSelectedBackends()).toEqual(GenericUiTargetBackend.allExceptSwingSet())
            expect(panel.isBackendSelected(GenericUiTargetBackend.SWING)).toBe(false)
            expect(panel.swingLwjglGlCheckbox.isEnabled).toBe(false)
            expect(panel.swingLwjglGlCheckbox.isSelected).toBe(false)
            expect(panel.swingVulkanCheckbox.isEnabled).toBe(false)
            expect(panel.swingVulkanCheckbox.isSelected).toBe(false)
            expect(panel.bundleAngleCheckbox.isEnabled).toBe(false)
            expect(panel.bundleAngleCheckbox.isSelected).toBe(false)
            expect(panel.bundleMoltenVkCheckbox.isEnabled).toBe(false)
            expect(panel.bundleShadercCheckbox.isEnabled).toBe(false)

            val defaultPreview = panel.getDslPreviewText()
            expect(defaultPreview.contains("allExceptSwing()")).toBe(true)
            expect(defaultPreview.contains("graphics {")).toBe(false)
            expect(defaultPreview.contains("useLwjglGL")).toBe(false)
            expect(defaultPreview.contains("useVulkan")).toBe(false)

            // Selecting all backends (including Swing) WITHOUT gpu/canvas3d MUST keep Canvas3D GL/VK disabled!
            panel.selectAllBackends()
            expect(panel.getSelectedBackends()).toEqual(GenericUiTargetBackend.allSet())
            expect(panel.isBackendSelected(GenericUiTargetBackend.SWING)).toBe(true)
            expect(panel.swingLwjglGlCheckbox.isEnabled).toBe(false)
            expect(panel.swingVulkanCheckbox.isEnabled).toBe(false)
            expect(panel.getDslPreviewText().contains("all()")).toBe(true)
            expect(panel.getDslPreviewText().contains("graphics {")).toBe(false)
            expect(panel.getDslPreviewText().contains("useLwjglGL")).toBe(false)

            // Selecting :extensions:graphics:canvas3d unlocks graphics{} AND Swing Canvas3D GL/VK checkboxes
            panel.setExtensionSelected("canvas3d", true)
            expect(panel.isExtensionSelected("gpu")).toBe(true)
            expect(panel.isGraphicsPipelineSelected()).toBe(true)
            expect(panel.bundleAngleCheckbox.isEnabled).toBe(true)
            expect(panel.bundleAngleCheckbox.isSelected).toBe(true)
            expect(panel.swingLwjglGlCheckbox.isEnabled).toBe(true)
            expect(panel.swingLwjglGlCheckbox.isSelected).toBe(true)
            expect(panel.swingVulkanCheckbox.isEnabled).toBe(true)
            expect(panel.swingVulkanCheckbox.isSelected).toBe(true)

            val gpuPreview = panel.getDslPreviewText()
            expect(gpuPreview.contains("graphics {")).toBe(true)
            expect(gpuPreview.contains("useLwjglGL = true")).toBe(true)
            expect(gpuPreview.contains("useVulkan = true")).toBe(true)

            // Preset buttons check
            panel.selectDesktopExceptSwing()
            expect(panel.getSelectedBackends()).toEqual(GenericUiTargetBackend.desktopExceptSwingSet())
            expect(panel.getDslPreviewText().contains("allNativeDesktop()")).toBe(true)

            panel.selectMobileOnly()
            expect(panel.getSelectedBackends()).toEqual(GenericUiTargetBackend.mobileSet())

            panel.selectAppleOnly()
            expect(panel.getSelectedBackends()).toEqual(GenericUiTargetBackend.appleSet())

            panel.clearAllBackends()
            expect(panel.getSelectedBackends().isEmpty()).toBe(true)

            panel.selectAllExceptSwing()
            expect(panel.knodeExtensionsPanel.checkboxFor(KNodeExtensionModule.IPC)!!.isEnabled).toBe(true)
            expect(KNodeExtensionModule.IPC.supportsAny(panel.selectedTargets())).toBe(true)

            panel.setSelectedBackends(setOf(GenericUiTargetBackend.WEB))
            expect(KNodeExtensionModule.IPC.supportsAny(panel.selectedTargets())).toBe(false)
        } finally {
            deleteDirectorySafe(workspaceDir)
        }
    }

    it("catalog discovers metadata descriptors, resolves transitive dependencies, companions, and KNode locks", timeoutMs = 15_000L) {
        val workspaceDir = Files.createTempDirectory("genericui_catalog_discovery_")
        try {
            writeFixtureWorkspaceDescriptors(workspaceDir)
            val catalog = GenericUiExtensionCatalog.discover(genericUiLibPath = workspaceDir.toString())

            expect(catalog.find("gpuProcess")).toBeNotNull()
            expect(catalog.find("notifications")).toBeNotNull()
            expect(catalog.find("serviceNotifications")).toBeNotNull()
            expect(catalog.find("pushNotifications")).toBeNotNull()
            expect(catalog.find("daemonGui")).toBeNotNull()
            expect(catalog.find("remote")).toBeNotNull()
            expect(catalog.find("webViewDevTools")).toBeNotNull()
            expect(catalog.find(":extensions:device:location")).toBeNull()
            expect(catalog.find(":extensions:device:bluetooth")).toBeNull()
            expect(catalog.find(":extensions:device:usb")).toBeNull()
            expect(catalog.find(":extensions:system:webauthn")).toBeNull()
            expect(catalog.find(":extensions:network:webrtc")).toBeNull()
            val webViewWebRtc = catalog.find(":extensions:ui:webview:webrtc")
            expect(webViewWebRtc).toBeNotNull()
            expect(KNodeExtensionModule.WEBRTC in webViewWebRtc!!.autoRequiredKNodeExtensions()).toBe(true)
            val webViewLocation = catalog.find(":extensions:ui:webview:location")
            expect(webViewLocation).toBeNotNull()
            expect(KNodeExtensionModule.LOCATION in webViewLocation!!.autoRequiredKNodeExtensions()).toBe(true)
            val webViewBluetooth = catalog.find(":extensions:ui:webview:bluetooth")
            expect(webViewBluetooth).toBeNotNull()
            expect(KNodeExtensionModule.BLUETOOTH in webViewBluetooth!!.autoRequiredKNodeExtensions()).toBe(true)
            val webViewUsb = catalog.find(":extensions:ui:webview:usb")
            expect(webViewUsb).toBeNotNull()
            expect(KNodeExtensionModule.USB in webViewUsb!!.autoRequiredKNodeExtensions()).toBe(true)
            val webViewWebAuthn = catalog.find(":extensions:ui:webview:webauthn")
            expect(webViewWebAuthn).toBeNotNull()
            expect(KNodeExtensionModule.WEBAUTHN in webViewWebAuthn!!.autoRequiredKNodeExtensions()).toBe(true)

            val panel = GenericUiTargetCheckboxPanel(initialCatalog = catalog)
            panel.setExtensionSelected("webViewDevTools", true)
            expect(panel.isExtensionSelected("webView")).toBe(true)
            expect(panel.isExtensionSelected("alien")).toBe(true)
            expect(panel.isExtensionSelected("svg")).toBe(true)
            expect(panel.isExtensionSelected("canvas3d")).toBe(true)
            expect(panel.isExtensionSelected("gpu")).toBe(true)
            expect(KNodeExtensionModule.IPC in panel.getAutoRequiredKNodeExtensions()).toBe(true)
            expect(KNodeExtensionModule.HTMLPARSER in panel.getAutoRequiredKNodeExtensions()).toBe(true)
            expect(KNodeExtensionModule.WEBSOCKETS in panel.getAutoRequiredKNodeExtensions()).toBe(true)

            val resolvedWithRemoteAndDsl = catalog.resolveModulePaths(
                setOf(
                    ExtensionSelection.byId("svg", catalog),
                    ExtensionSelection.byId("remote", catalog),
                    ExtensionSelection.byId("dsl", catalog)
                )
            )
            expect(":extensions:graphics:svg" in resolvedWithRemoteAndDsl).toBe(true)
            expect(":extensions:graphics:svg:remote" in resolvedWithRemoteAndDsl).toBe(true)
            expect(":extensions:graphics:svg:dsl" in resolvedWithRemoteAndDsl).toBe(true)
            expect(":extensions:graphics:svg:alien" in resolvedWithRemoteAndDsl).toBe(false)

            // Verify arbitrary custom(":vendor:plugin") is supported cleanly alongside catalog modules
            panel.setCustomExtensionPaths(setOf(":vendor:plugin"))
            expect(panel.getDslPreviewText().contains("custom(\":vendor:plugin\")")).toBe(true)
            val customResolved = catalog.resolveModulePaths(panel.getSelectedExtensions(), panel.getSelectedBackends())
            expect(":vendor:plugin" in customResolved).toBe(true)
        } finally {
            deleteDirectorySafe(workspaceDir)
        }
    }

    it("catalog discovers descriptors from JAR archives and fails fast on malformed JSON", timeoutMs = 15_000L) {
        val tempDir = Files.createTempDirectory("genericui_jar_catalog_")
        try {
            val jarPath = tempDir.resolve("custom-ext-descriptors.jar")
            ZipOutputStream(Files.newOutputStream(jarPath)).use { zos ->
                zos.putNextEntry(ZipEntry("META-INF/genericui/extensions/index.txt"))
                zos.write("jar-ext.json\n".toByteArray(StandardCharsets.UTF_8))
                zos.closeEntry()

                zos.putNextEntry(ZipEntry("META-INF/genericui/extensions/jar-ext.json"))
                zos.write(
                    """
                    {
                      "id": "jarCustom",
                      "dslMethodName": "jarCustom",
                      "category": "ThirdParty",
                      "displayName": "JAR Custom Extension",
                      "modulePath": ":extensions:thirdparty:jarcustom",
                      "requiredKNodeExtensions": ["websockets"]
                    }
                    """.trimIndent().toByteArray(StandardCharsets.UTF_8)
                )
                zos.closeEntry()
            }

            URLClassLoader(arrayOf(jarPath.toUri().toURL()), null).use { cl ->
                val catalog = GenericUiExtensionCatalog.discover(
                    genericUiLibPath = "",
                    classLoader = cl
                )
                val desc = catalog.find(":extensions:thirdparty:jarcustom")
                expect(desc).toBeNotNull()
                expect(desc?.dslMethodName).toEqual("jarCustom")
                expect(desc?.category).toEqual("ThirdParty")
                expect(KNodeExtensionModule.WEBSOCKETS in desc!!.autoRequiredKNodeExtensions()).toBe(true)
            }

            // Malformed JSON must throw typed GenericUiDescriptorException rather than swallowing silently
            var caught: GenericUiDescriptorException? = null
            try {
                GenericUiDescriptorJsonParser().parseDescriptors("{ invalid json", "broken.json")
            } catch (ex: GenericUiDescriptorException) {
                caught = ex
            }
            expect(caught).toBeNotNull()
        } finally {
            deleteDirectorySafe(tempDir)
        }
    }

    it("build inspector preserves custom paths, configured blocks, and unknown statements verbatim", timeoutMs = 15_000L) {
        val workspaceDir = Files.createTempDirectory("genericui_inspector_preserve_")
        try {
            writeFixtureWorkspaceDescriptors(workspaceDir)
            val catalog = GenericUiExtensionCatalog.discover(genericUiLibPath = workspaceDir.toString())
            val generator = GenericUiGradleScriptGenerator(catalog)
            val inspector = GenericUiBuildFileInspector(generator, catalog)

            val existingBuildKts = """
                plugins {
                    kotlin("multiplatform")
                    id("com.nexustools.genericui")
                }

                group = "com.example.preserve"

                genericui {
                    app {
                        id = "com.example.preserve"
                        name = "PreserveApp"
                        version = "1.0.0"
                    }
                    application {
                        baseName = "PreserveApp"
                    }
                    backends {
                        windows()
                    }
                    extensions {
                        svg()
                        webView {
                            enableDevTools = true
                            nested {
                                media = false
                            }
                        }
                        custom(":thirdparty:awesome", true)
                        thirdPartyAnalytics {
                            endpoint = "https://metrics.example.com"
                            batchSize = 25
                        }
                        legacyFeatureCall("alpha")
                        ipc()
                    }
                }
            """.trimIndent()

            val inspected = inspector.inspectBuildGradleKts(
                buildGradleKtsContent = existingBuildKts,
                projectName = "PreserveApp",
                catalog = catalog
            )
            expect(inspected.isExtensionSelected("svg", catalog)).toBe(true)
            expect(inspected.isExtensionSelected("webView", catalog)).toBe(true)
            expect(":thirdparty:awesome" in inspected.customExtensionPaths).toBe(true)
            expect(inspected.preservedExtensionStatements.any { "thirdPartyAnalytics {" in it }).toBe(true)
            expect(inspected.preservedExtensionStatements.any { "legacyFeatureCall(\"alpha\")" in it }).toBe(true)
            expect(inspected.preservedExtensionStatements.any { "ipc()" in it }).toBe(true)

            // Update targets (add macOS) and verify NO custom or unknown statements/blocks are lost
            val updatedConfig = inspected.copy(
                selectedBackends = linkedSetOf(GenericUiTargetBackend.WINDOWS, GenericUiTargetBackend.MACOS)
            )
            val updatedBuildKts = inspector.updateBuildGradleKts(existingBuildKts, updatedConfig, catalog)
            expect(updatedBuildKts.contains("windows()")).toBe(true)
            expect(updatedBuildKts.contains("macos()")).toBe(true)
            expect(updatedBuildKts.contains("svg()")).toBe(true)
            expect(updatedBuildKts.contains("enableDevTools = true")).toBe(true)
            expect(updatedBuildKts.contains("custom(\":thirdparty:awesome\", true)")).toBe(true)
            expect(updatedBuildKts.contains("thirdPartyAnalytics {")).toBe(true)
            expect(updatedBuildKts.contains("endpoint = \"https://metrics.example.com\"")).toBe(true)
            expect(updatedBuildKts.contains("legacyFeatureCall(\"alpha\")")).toBe(true)
            expect(updatedBuildKts.contains("ipc()")).toBe(true)
        } finally {
            deleteDirectorySafe(workspaceDir)
        }
    }

    it("project manager scaffolds core apps cleanly without graphics blocks and generates descriptor companions", timeoutMs = 30_000L) {
        val tempRoot = Files.createTempDirectory("genericui_scaffold_test_")
        try {
            val workspaceDir = Files.createDirectory(tempRoot.resolve("workspace"))
            writeFixtureWorkspaceDescriptors(workspaceDir)
            val catalog = GenericUiExtensionCatalog.discover(genericUiLibPath = workspaceDir.toString())
            val service = GenericUiProjectManagerService(defaultCatalog = catalog)
            val actions = GenericUiPluginActions(service)

            // 1. Plain core UI project using STANDARD_FRAGMENT: zero graphics {}, zero Swing GL/VK, zero companion worker
            val plainProjectDir = tempRoot.resolve("plain-app")
            val plainConfig = GenericUiProjectConfig(
                projectName = "PlainCoreApp",
                packageName = "com.example.plain",
                projectRootPath = plainProjectDir.toString(),
                genericUiLibPath = "",
                knodeLibPath = "",
                selectedBackends = GenericUiTargetBackend.allSet(),
                selectedExtensions = emptySet(),
                templateId = GenericUiProjectTemplateType.STANDARD_FRAGMENT.id
            )
            val wizard = actions.createNewProjectWizard(plainConfig, catalog)
            expect(wizard.validateWizardInputs().isEmpty()).toBe(true)
            wizard.finishAndCreateProject()

            val plainBuildText = Files.readString(plainProjectDir.resolve("build.gradle.kts"))
            expect(plainBuildText.contains("graphics {")).toBe(false)
            expect(plainBuildText.contains("useLwjglGL")).toBe(false)
            expect(plainBuildText.contains("useVulkan")).toBe(false)
            expect(plainBuildText.contains("all()")).toBe(true)
            expect(Files.exists(plainProjectDir.resolve("src/commonMain/kotlin/com/example/plain/GeneratedWorkerCompanion.kt"))).toBe(false)

            val mainFragText = Files.readString(plainProjectDir.resolve("src/commonMain/kotlin/com/example/plain/MainFragment.kt"))
            expect(mainFragText.contains("@MainAppFragment")).toBe(true)
            expect(mainFragText.contains("bootstrap.apply {")).toBe(true)
            expect(mainFragText.contains("com.nexustools.genericui.ext.")).toBe(false)

            val plainSettingsText = Files.readString(plainProjectDir.resolve("settings.gradle.kts"))
            expect(plainSettingsText.contains("fun realBuildDir(path: String): String = file(path).let { if (it.exists()) it.toPath().toRealPath().toString() else path }")).toBe(true)
            expect(plainSettingsText.contains("includeBuild(realBuildDir(\"lib/GenericUI\"))")).toBe(true)
            expect(plainSettingsText.contains("includeBuild(realBuildDir(\"lib/knode\"))")).toBe(false)

            val settingsWithKnode = GenericUiGradleScriptGenerator(catalog).generateSettingsGradleKts(
                plainConfig.copy(knodeLibPath = workspaceDir.toString())
            )
            expect(settingsWithKnode.contains("includeBuild(realBuildDir(\"lib/GenericUI\"))")).toBe(true)
            expect(settingsWithKnode.contains("includeBuild(realBuildDir(\"lib/knode\"))")).toBe(true)

            val testFileText = Files.readString(plainProjectDir.resolve("src/commonJestElectricRunner/kotlin/com/example/plain/MainFragmentTest.kt"))
            expect(testFileText.contains("@JestSuite")).toBe(true)
            expect(testFileText.contains("JestElectricRunner.suite(")).toBe(true)
            expect(testFileText.contains("timeoutMs = 15_000L")).toBe(true)
            expect(testFileText.contains("launchFragment { MainFragment() }")).toBe(true)
            expect(testFileText.contains("JestElectricRunner.runSuite")).toBe(false)
            expect(testFileText.contains("org.junit")).toBe(false)
            expect(testFileText.contains("kotlin.test")).toBe(false)

            val plainAgentsPath = plainProjectDir.resolve("AGENTS.md")
            expect(Files.isRegularFile(plainAgentsPath)).toBe(true)
            val plainAgentsText = Files.readString(plainAgentsPath)
            expect(plainAgentsText).toEqual(GenericUiStarterSourceGenerator().generateAgentsMd(plainConfig))
            expect(plainAgentsText.contains("jestElectricRunner")).toBe(true)
            expect(plainAgentsText.contains("RoboElectricRunner")).toBe(true)
            expect(plainAgentsText.contains("jestElectricRunnerWebJs")).toBe(true)
            expect(plainAgentsText.contains("jestElectricRunnerWebWasmJs")).toBe(true)
            expect(plainAgentsText.contains("verifyGenericUiJestOnlyTests")).toBe(true)

            // 2. Descriptor-driven template + companion file + snippet + DSL project
            val extProjectDir = tempRoot.resolve("ext-app")
            val extConfig = GenericUiProjectConfig(
                projectName = "GameExtApp",
                packageName = "com.example.gameext",
                projectRootPath = extProjectDir.toString(),
                genericUiLibPath = workspaceDir.toString(),
                knodeLibPath = "",
                selectedBackends = linkedSetOf(GenericUiTargetBackend.WINDOWS, GenericUiTargetBackend.SWING),
                selectedExtensions = setOf(
                    ExtensionSelection.byId("engine2d", catalog),
                    ExtensionSelection.byId("serviceWorker", catalog),
                    ExtensionSelection.byId("dsl", catalog)
                ),
                templateId = "game_2d"
            )
            service.createProject(extConfig, catalog)

            val extBuildText = Files.readString(extProjectDir.resolve("build.gradle.kts"))
            expect(extBuildText.contains("graphics {")).toBe(true)
            expect(extBuildText.contains("useLwjglGL = true")).toBe(true)
            expect(extBuildText.contains("useVulkan = true")).toBe(true)
            expect(extBuildText.contains("engine2d()")).toBe(true)
            expect(extBuildText.contains("serviceWorker()")).toBe(true)

            val extFragText = Files.readString(extProjectDir.resolve("src/commonMain/kotlin/com/example/gameext/MainFragment.kt"))
            expect(extFragText.contains("import example.ext.engine2d.dsl.game2DCanvas")).toBe(true)
            expect(extFragText.contains("game2DCanvas(width = 1280, height = 720, autoStart = true)")).toBe(true)
            expect(extFragText.contains("import com.nexustools.genericui.ext.dsl.bootstrap")).toBe(true)
            expect(extFragText.contains("bootstrap {")).toBe(true)
            expect(extFragText.contains("// ServiceWorker channel active for GameExtApp")).toBe(true)

            val companionFile = extProjectDir.resolve("src/commonMain/kotlin/com/example/gameext/GeneratedWorkerCompanion.kt")
            expect(Files.isRegularFile(companionFile)).toBe(true)
            expect(Files.readString(companionFile).contains("class GeneratedWorkerCompanion")).toBe(true)
            expect(Files.isRegularFile(extProjectDir.resolve("AGENTS.md"))).toBe(true)
        } finally {
            deleteDirectorySafe(tempRoot)
        }
    }

    it("plugin.xml descriptor is packaged with dynamic metadata description and zero chromium", timeoutMs = 15_000L) {
        val resourceStream = javaClass.classLoader.getResourceAsStream("META-INF/plugin.xml")
        expect(resourceStream).toBeNotNull()
        val xmlContent = resourceStream!!.bufferedReader().use { it.readText() }
        expect(xmlContent.contains("<id>com.nexustools.genericui.idea</id>")).toBe(true)
        expect(xmlContent.contains("GenericUI.NewProject")).toBe(true)
        expect(xmlContent.contains("GenericUI.ManageTargets")).toBe(true)
        expect(xmlContent.contains("META-INF/genericui/extensions/*.json")).toBe(true)
        expect(xmlContent.contains("GENERICUI_HOME")).toBe(true)
        expect(xmlContent.contains("KNODE_HOME")).toBe(true)
        expect(xmlContent.contains("ipados")).toBe(true)
        expect(xmlContent.contains("JestElectricRunner")).toBe(true)
        expect(xmlContent.lowercase().contains("chromium")).toBe(false)
    }

    it("consolidated core modules and default environment path helpers contain zero hardcoded Windows paths", timeoutMs = 15_000L) {
        expect(GenericUiTargetBackend.entries.size).toEqual(9)
        expect(GenericUiTargetBackend.fromId("ipados")).toEqual(GenericUiTargetBackend.IPADOS)
        expect(GenericUiTargetBackend.fromId("kde")).toEqual(GenericUiTargetBackend.KDE)

        val envMap = mapOf(
            "GENERICUI_HOME" to "/opt/sdk/GenericUI",
            "KNODE_HOME" to "/opt/sdk/knode"
        )
        expect(GenericUiExtensionCatalog.defaultGenericUiLibPath { envMap[it] }).toEqual("/opt/sdk/GenericUI")
        expect(GenericUiExtensionCatalog.defaultKNodeLibPath { envMap[it] }).toEqual("/opt/sdk/knode")
        expect(GenericUiExtensionCatalog.defaultGenericUiLibPath { null }).toEqual("")
        expect(GenericUiExtensionCatalog.defaultKNodeLibPath { null }).toEqual("")

        val defaultConfig = GenericUiProjectConfig(
            projectName = "EnvTest",
            packageName = "com.example.envtest",
            projectRootPath = "/tmp/envtest"
        )
        expect(defaultConfig.genericUiLibPath.contains("D:/IdeaProjects")).toBe(false)
        expect(defaultConfig.knodeLibPath.contains("D:/IdeaProjects")).toBe(false)
        expect(defaultConfig.requiredCoreModules()).toEqual(
            setOf(":common", ":system", ":jvm", ":apple", ":desktop", ":mobile", ":web", ":tests")
        )
    }
}
