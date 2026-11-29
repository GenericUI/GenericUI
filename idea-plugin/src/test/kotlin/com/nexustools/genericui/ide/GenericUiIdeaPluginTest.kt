package com.nexustools.genericui.ide

import com.nexustools.genericui.ide.generator.GenericUiBuildFileInspector
import com.nexustools.genericui.ide.generator.GenericUiGradleScriptGenerator
import com.nexustools.genericui.ide.generator.GenericUiStarterSourceGenerator
import com.nexustools.genericui.ide.model.GenericUiExtensionModule
import com.nexustools.genericui.ide.model.GenericUiProjectConfig
import com.nexustools.genericui.ide.model.GenericUiProjectTemplateType
import com.nexustools.genericui.ide.model.GenericUiTargetBackend
import com.nexustools.genericui.ide.service.GenericUiPluginActions
import com.nexustools.genericui.ide.service.GenericUiProjectManagerService
import com.nexustools.genericui.ide.ui.GenericUiTargetCheckboxPanel
import com.nexustools.knode.idea.model.KNodeExtensionModule
import java.nio.file.FileVisitResult
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.SimpleFileVisitor
import java.nio.file.attribute.BasicFileAttributes
import com.nexustools.knode.jest.dsl.JestSuite
import com.nexustools.knode.jest.dsl.JestSuiteNode
import com.nexustools.knode.jest.dsl.jestSuite

private fun deleteDirectorySafe(root: Path) {
    if (!Files.exists(root)) return
    Files.deleteIfExists(root.resolve("lib/GenericUI"))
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

@JestSuite
val genericUiIdeaPluginSuite: JestSuiteNode = jestSuite("GenericUiIdeaPluginTest") {

    it("testCheckboxPanelDefaultStateAndPresetButtons") {

        val panel = GenericUiTargetCheckboxPanel()

        // Default selection should be allExceptSwing()
        expect(panel.getSelectedBackends()).toEqual(GenericUiTargetBackend.allExceptSwingSet())
        expect(panel.isBackendSelected(GenericUiTargetBackend.SWING)).toBe(false)
        expect(panel.swingLwjglGlCheckbox.isEnabled).toBe(false)
        expect(panel.swingVulkanCheckbox.isEnabled).toBe(false)
        expect(panel.getDslPreviewText().contains("allExceptSwing()")).toBe(true)
        expect(panel.getDslPreviewText().contains("app {")).toBe(true)
        expect(panel.getDslPreviewText().contains("application {")).toBe(true)
        expect(panel.getDslPreviewText().contains("theme {")).toBe(true)
        expect(panel.getDslPreviewText().contains("mode = \"auto\"")).toBe(true)
        expect(panel.getDslPreviewText().contains("globalStyleSheet = \"styles/main.scss\"")).toBe(true)

        // Preset: Desktop Only (No Swing) / Native Desktop
        panel.selectNativeDesktop()
        expect(panel.getSelectedBackends()).toEqual(setOf(
                GenericUiTargetBackend.WINDOWS,
                GenericUiTargetBackend.MACOS,
                GenericUiTargetBackend.GTK,
                GenericUiTargetBackend.KDE
            ))
        expect(panel.getDslPreviewText().contains("allNativeDesktop()")).toBe(true)

        // Preset: Mobile Only (now includes Android, iOS, and iPadOS)
        panel.selectMobileOnly()
        expect(panel.getSelectedBackends()).toEqual(setOf(
                GenericUiTargetBackend.ANDROID,
                GenericUiTargetBackend.IOS,
                GenericUiTargetBackend.IPADOS
            ))
        expect(panel.isBackendSelected(GenericUiTargetBackend.IPADOS)).toBe(true)

        // Preset: Apple Only (macOS, iOS, iPadOS)
        panel.selectAppleOnly()
        expect(panel.getSelectedBackends()).toEqual(setOf(
                GenericUiTargetBackend.MACOS,
                GenericUiTargetBackend.IOS,
                GenericUiTargetBackend.IPADOS
            ))

        // Preset: Select All (enables Swing and its LWJGL GL/Vulkan sub-checkboxes, plus IPadOS)
        panel.selectAllBackends()
        expect(panel.getSelectedBackends()).toEqual(GenericUiTargetBackend.allSet())
        expect(panel.isBackendSelected(GenericUiTargetBackend.SWING)).toBe(true)
        expect(panel.isBackendSelected(GenericUiTargetBackend.IPADOS)).toBe(true)
        expect(panel.swingLwjglGlCheckbox.isEnabled).toBe(true)
        expect(panel.swingVulkanCheckbox.isEnabled).toBe(true)

        // Preset: Clear All & back to All Except Swing
        panel.clearAllBackends()
        expect(panel.getSelectedBackends().isEmpty()).toBe(true)

        panel.selectAllExceptSwing()
        expect(panel.getSelectedBackends()).toEqual(GenericUiTargetBackend.allExceptSwingSet())
        expect(panel.isBackendSelected(GenericUiTargetBackend.IPADOS)).toBe(true)
        expect(panel.knodeExtensionsPanel.checkboxFor(KNodeExtensionModule.IPC)!!.isEnabled).toBe(true)
        expect(KNodeExtensionModule.IPC.supportsAny(panel.selectedTargets())).toBe(true)

        // IPC is Desktop + Android + Apple non-Web helper (incompatible with Web-only target)
        panel.setSelectedBackends(setOf(GenericUiTargetBackend.WEB))
        expect(KNodeExtensionModule.IPC.supportsAny(panel.selectedTargets())).toBe(false)

        panel.setSelectedBackends(setOf(GenericUiTargetBackend.IOS, GenericUiTargetBackend.IPADOS))
        expect(KNodeExtensionModule.IPC.supportsAny(panel.selectedTargets())).toBe(true)

        panel.selectAllExceptSwing()
        expect(panel.knodeExtensionsPanel.checkboxFor(KNodeExtensionModule.IPC)!!.isEnabled).toBe(true)

    }


    it("testCheckboxPanelTransitiveExtensionSelection") {

        val panel = GenericUiTargetCheckboxPanel()
        expect(panel.getSelectedExtensions().isEmpty()).toBe(true)

        // Checking THREE_JS should automatically check CANVAS_3D, OVERLAY, CANVAS_2D, IMAGE_PROCESSING, and GPU
        panel.setExtensionSelected(GenericUiExtensionModule.THREE_JS, true)
        expect(panel.isExtensionSelected(GenericUiExtensionModule.THREE_JS)).toBe(true)
        expect(panel.isExtensionSelected(GenericUiExtensionModule.CANVAS_3D)).toBe(true)
        expect(panel.isExtensionSelected(GenericUiExtensionModule.OVERLAY)).toBe(true)
        expect(panel.isExtensionSelected(GenericUiExtensionModule.CANVAS_2D)).toBe(true)
        expect(panel.isExtensionSelected(GenericUiExtensionModule.IMAGE_PROCESSING)).toBe(true)
        expect(panel.isExtensionSelected(GenericUiExtensionModule.GPU)).toBe(true)

        // Checking AI_CHAT should automatically check CODE_EDITOR, OVERLAY, CANVAS_2D, IMAGE_PROCESSING, and GPU
        panel.setExtensionSelected(GenericUiExtensionModule.AI_CHAT, true)
        expect(panel.isExtensionSelected(GenericUiExtensionModule.AI_CHAT)).toBe(true)
        expect(panel.isExtensionSelected(GenericUiExtensionModule.CODE_EDITOR)).toBe(true)
        expect(panel.isExtensionSelected(GenericUiExtensionModule.OVERLAY)).toBe(true)
        expect(panel.isExtensionSelected(GenericUiExtensionModule.CANVAS_2D)).toBe(true)

        // Checking ENGINE_2D should automatically check ENGINE, GAMEPAD, BOX_2D, CANVAS_3D, CANVAS_2D, IMAGE_PROCESSING, GPU, OVERLAY
        panel.setExtensionSelected(GenericUiExtensionModule.ENGINE_2D, true)
        expect(panel.isExtensionSelected(GenericUiExtensionModule.ENGINE_2D)).toBe(true)
        expect(panel.isExtensionSelected(GenericUiExtensionModule.ENGINE)).toBe(true)
        expect(panel.isExtensionSelected(GenericUiExtensionModule.GAMEPAD)).toBe(true)
        expect(panel.isExtensionSelected(GenericUiExtensionModule.BOX_2D)).toBe(true)

        // Checking WEB_VIEW should automatically check ALIEN, SVG, CANVAS_2D, CANVAS_3D, MEDIA, SCHEMA, OVERLAY, IMAGE_PROCESSING, GPU, and lock KNode IPC
        panel.setExtensionSelected(GenericUiExtensionModule.WEB_VIEW, true)
        expect(panel.isExtensionSelected(GenericUiExtensionModule.WEB_VIEW)).toBe(true)
        expect(panel.isExtensionSelected(GenericUiExtensionModule.ALIEN)).toBe(true)
        expect(panel.isExtensionSelected(GenericUiExtensionModule.SVG)).toBe(true)
        expect(panel.isExtensionSelected(GenericUiExtensionModule.MEDIA)).toBe(true)
        expect(panel.isExtensionSelected(GenericUiExtensionModule.SCHEMA)).toBe(true)
        expect(KNodeExtensionModule.IPC in panel.getAutoRequiredKNodeExtensions()).toBe(true)

        // Checking PIP should automatically check OVERLAY
        panel.setExtensionSelected(GenericUiExtensionModule.PIP, true)
        expect(panel.isExtensionSelected(GenericUiExtensionModule.PIP)).toBe(true)
        expect(panel.isExtensionSelected(GenericUiExtensionModule.OVERLAY)).toBe(true)

        val preview = panel.getDslPreviewText()
        expect(preview.contains("gpu()")).toBe(true)
        expect(preview.contains("imageProcessing()")).toBe(true)
        expect(preview.contains("svg()")).toBe(true)
        expect(preview.contains("overlay()")).toBe(true)
        expect(preview.contains("canvas2d()")).toBe(true)
        expect(preview.contains("canvas3d()")).toBe(true)
        expect(preview.contains("media()")).toBe(true)
        expect(preview.contains("schema()")).toBe(true)
        expect(KNodeExtensionModule.IPC in panel.getAutoRequiredKNodeExtensions()).toBe(true)
        expect(preview.contains("pip()")).toBe(true)
        expect(preview.contains("alien()")).toBe(true)
        expect(preview.contains("webView()")).toBe(true)
        expect(preview.contains("box2d()")).toBe(true)
        expect(preview.contains("gamepad()")).toBe(true)
        expect(preview.contains("engine()")).toBe(true)
        expect(preview.contains("engine2d()")).toBe(true)
        expect(preview.contains("codeEditor()")).toBe(true)
        expect(preview.contains("aiChat()")).toBe(true)
        expect(preview.contains("threeJs()")).toBe(true)

    }


    it("testAllCategorizedExtensionsDslModulesAndTransitiveDependencies") {

        expect(GenericUiExtensionModule.entries.size).toEqual(23)
        expect(KNodeExtensionModule.entries.contains(KNodeExtensionModule.IPC)).toBe(true)
        expect(GenericUiExtensionModule.entries.contains(GenericUiExtensionModule.SVG)).toBe(true)
        expect(GenericUiExtensionModule.entries.contains(GenericUiExtensionModule.PIP)).toBe(true)
        expect(GenericUiExtensionModule.entries.contains(GenericUiExtensionModule.SERVICE_WORKER)).toBe(true)
        for (ext in GenericUiExtensionModule.entries) {
            expect(ext.description.isNotBlank()).toBe(true)
            expect(ext.description.lowercase().contains("chromium")).toBe(false)
            expect(GenericUiExtensionModule.fromDslMethod(ext.dslMethodName)).toEqual(ext)
            expect(GenericUiExtensionModule.fromDslMethod(ext.gradleModulePath)).toEqual(ext)
            ext.dslModulePath?.let { dslPath ->
                expect(GenericUiExtensionModule.fromDslMethod(dslPath)).toEqual(ext)
            }
            ext.alienModulePath?.let { alienPath ->
                expect(GenericUiExtensionModule.fromDslMethod(alienPath)).toEqual(ext)
            }
        }

        // Verify categorized Gradle module paths, :dsl paths, and :alien companion paths
        expect(GenericUiExtensionModule.GPU.gradleModulePath).toEqual(":extensions:graphics:gpu")
        expect(GenericUiExtensionModule.IMAGE_PROCESSING.gradleModulePath).toEqual(":extensions:graphics:imageprocessing")
        expect(GenericUiExtensionModule.SVG.gradleModulePath).toEqual(":extensions:graphics:svg")
        expect(GenericUiExtensionModule.SVG.dslModulePath).toEqual(":extensions:graphics:svg:dsl")
        expect(GenericUiExtensionModule.SVG.alienModulePath).toEqual(":extensions:graphics:svg:alien")
        expect(GenericUiExtensionModule.CANVAS_2D.gradleModulePath).toEqual(":extensions:graphics:canvas2d")
        expect(GenericUiExtensionModule.CANVAS_2D.dslModulePath).toEqual(":extensions:graphics:canvas2d:dsl")
        expect(GenericUiExtensionModule.CANVAS_2D.alienModulePath).toEqual(":extensions:graphics:canvas2d:alien")
        expect(GenericUiExtensionModule.CANVAS_3D.gradleModulePath).toEqual(":extensions:graphics:canvas3d")
        expect(GenericUiExtensionModule.CANVAS_3D.dslModulePath).toEqual(":extensions:graphics:canvas3d:dsl")
        expect(GenericUiExtensionModule.CANVAS_3D.alienModulePath).toEqual(":extensions:graphics:canvas3d:alien")
        expect(GenericUiExtensionModule.THREE_JS.gradleModulePath).toEqual(":extensions:graphics:threejs")
        expect(GenericUiExtensionModule.THREE_JS.dslModulePath).toEqual(":extensions:graphics:threejs:dsl")

        expect(GenericUiExtensionModule.BOX_2D.gradleModulePath).toEqual(":extensions:physics:box2d")
        expect(GenericUiExtensionModule.BOX_2D.dslModulePath).toEqual(":extensions:physics:box2d:dsl")
        expect(GenericUiExtensionModule.BOX_3D.gradleModulePath).toEqual(":extensions:physics:box3d")
        expect(GenericUiExtensionModule.BOX_3D.dslModulePath).toEqual(":extensions:physics:box3d:dsl")

        expect(GenericUiExtensionModule.GAMEPAD.gradleModulePath).toEqual(":extensions:game:gamepad")
        expect(GenericUiExtensionModule.GAMEPAD.dslModulePath).toEqual(null)
        expect(GenericUiExtensionModule.ENGINE.gradleModulePath).toEqual(":extensions:game:engine")
        expect(GenericUiExtensionModule.ENGINE.dslModulePath).toEqual(":extensions:game:engine:dsl")
        expect(GenericUiExtensionModule.ENGINE_2D.gradleModulePath).toEqual(":extensions:game:engine2d")
        expect(GenericUiExtensionModule.ENGINE_2D.dslModulePath).toEqual(":extensions:game:engine2d:dsl")
        expect(GenericUiExtensionModule.ENGINE_3D.gradleModulePath).toEqual(":extensions:game:engine3d")
        expect(GenericUiExtensionModule.ENGINE_3D.dslModulePath).toEqual(":extensions:game:engine3d:dsl")

        expect(GenericUiExtensionModule.MEDIA.gradleModulePath).toEqual(":extensions:media:media")
        expect(GenericUiExtensionModule.MEDIA.dslModulePath).toEqual(":extensions:media:media:dsl")
        expect(GenericUiExtensionModule.MEDIA.alienModulePath).toEqual(":extensions:media:media:alien")
        expect(GenericUiExtensionModule.MEDIA_CONTROLS.gradleModulePath).toEqual(":extensions:media:mediacontrols")
        expect(GenericUiExtensionModule.MEDIA_CONTROLS.dslModulePath).toEqual(null)
        expect(GenericUiExtensionModule.SCHEMA.gradleModulePath).toEqual(":extensions:data:schema")
        expect(GenericUiExtensionModule.SCHEMA.dslModulePath).toEqual(":extensions:data:schema:dsl")

        expect(KNodeExtensionModule.IPC.modulePath).toEqual(":extensions:ipc")
        expect(KNodeExtensionModule.IPC in GenericUiExtensionModule.SERVICE_WORKER.autoRequiredKNodeExtensions()).toBe(true)
        expect(GenericUiExtensionModule.SERVICE_WORKER.gradleModulePath).toEqual(":extensions:system:serviceworker")
        expect(GenericUiExtensionModule.SERVICE_WORKER.dslModulePath).toEqual(null)

        expect(GenericUiExtensionModule.DSL.gradleModulePath).toEqual(":extensions:ui:dsl")
        expect(GenericUiExtensionModule.OVERLAY.gradleModulePath).toEqual(":extensions:ui:overlay")
        expect(GenericUiExtensionModule.OVERLAY.dslModulePath).toEqual(":extensions:ui:overlay:dsl")
        expect(GenericUiExtensionModule.PIP.gradleModulePath).toEqual(":extensions:ui:pip")
        expect(GenericUiExtensionModule.PIP.dslModulePath).toEqual(null)
        expect(GenericUiExtensionModule.ALIEN.gradleModulePath).toEqual(":extensions:ui:alien")
        expect(GenericUiExtensionModule.ALIEN.dslModulePath).toEqual(":extensions:ui:alien:dsl")
        expect(GenericUiExtensionModule.WEB_VIEW.gradleModulePath).toEqual(":extensions:ui:webview")
        expect(GenericUiExtensionModule.WEB_VIEW.dslModulePath).toEqual(":extensions:ui:webview:dsl")
        expect(GenericUiExtensionModule.CODE_EDITOR.gradleModulePath).toEqual(":extensions:ui:codeeditor")
        expect(GenericUiExtensionModule.CODE_EDITOR.dslModulePath).toEqual(":extensions:ui:codeeditor:dsl")
        expect(GenericUiExtensionModule.AI_CHAT.gradleModulePath).toEqual(":extensions:ui:aichat")
        expect(GenericUiExtensionModule.AI_CHAT.dslModulePath).toEqual(":extensions:ui:aichat:dsl")

        // GPU, ImageProcessing, DSL, and the 4 removed non-UI :dsl extensions have dslModulePath == null
        expect(GenericUiExtensionModule.GPU.hasDslModule).toBe(false)
        expect(GenericUiExtensionModule.IMAGE_PROCESSING.hasDslModule).toBe(false)
        expect(GenericUiExtensionModule.DSL.hasDslModule).toBe(false)
        expect(GenericUiExtensionModule.SERVICE_WORKER.hasDslModule).toBe(false)
        expect(GenericUiExtensionModule.MEDIA_CONTROLS.hasDslModule).toBe(false)
        expect(GenericUiExtensionModule.PIP.hasDslModule).toBe(false)
        expect(GenericUiExtensionModule.GAMEPAD.hasDslModule).toBe(false)

        // KNode IPC is supported on non-Web targets (excluded on Web browser only)
        expect(KNodeExtensionModule.IPC.browserWebCompatible).toBe(false)
        expect(KNodeExtensionModule.IPC in GenericUiExtensionModule.WEB_VIEW.autoRequiredKNodeExtensions()).toBe(true)

        // Updated WEB_VIEW metadata & dependencies (zero Chromium)
        val webViewDesc = GenericUiExtensionModule.WEB_VIEW.description
        expect(webViewDesc.lowercase().contains("chromium")).toBe(false)
        expect(webViewDesc.contains("Alien")).toBe(true)
        expect(webViewDesc.contains("SVG")).toBe(true)
        expect(webViewDesc.contains("Canvas2D")).toBe(true)
        expect(webViewDesc.contains("Canvas3D")).toBe(true)
        expect(webViewDesc.contains("Media")).toBe(true)
        expect(webViewDesc.contains("NJS")).toBe(true)
        expect(webViewDesc.contains("IPC")).toBe(true)
        expect(webViewDesc.contains("android.webkit.WebView")).toBe(true)
        expect(webViewDesc.contains("WKWebView")).toBe(true)
        expect(webViewDesc.contains("<iframe>")).toBe(true)
        expect(GenericUiExtensionModule.resolveTransitive(setOf(GenericUiExtensionModule.WEB_VIEW))).toEqual(setOf(
                GenericUiExtensionModule.GPU,
                GenericUiExtensionModule.IMAGE_PROCESSING,
                GenericUiExtensionModule.SVG,
                GenericUiExtensionModule.CANVAS_2D,
                GenericUiExtensionModule.CANVAS_3D,
                GenericUiExtensionModule.MEDIA,
                GenericUiExtensionModule.SCHEMA,
                GenericUiExtensionModule.OVERLAY,
                GenericUiExtensionModule.ALIEN,
                GenericUiExtensionModule.WEB_VIEW
            ))
        expect(KNodeExtensionModule.IPC.supportsAny(setOf(com.nexustools.knode.idea.model.KNodeTargetBackend.WEB))).toBe(false)
        expect(KNodeExtensionModule.IPC.supportsAny(setOf(com.nexustools.knode.idea.model.KNodeTargetBackend.IOS))).toBe(true)
        expect(GenericUiExtensionModule.SERVICE_WORKER in GenericUiExtensionModule.resolveTransitive(
                setOf(GenericUiExtensionModule.SERVICE_WORKER),
                setOf(GenericUiTargetBackend.WEB)
            )).toBe(true)

        // Media depends on Overlay and Schema (not GPU)
        expect(GenericUiExtensionModule.resolveTransitive(setOf(GenericUiExtensionModule.MEDIA))).toEqual(setOf(
                GenericUiExtensionModule.MEDIA,
                GenericUiExtensionModule.OVERLAY,
                GenericUiExtensionModule.SCHEMA
            ))

        // Alien depends on Canvas2D -> ImageProcessing, GPU, Overlay
        expect(GenericUiExtensionModule.resolveTransitive(setOf(GenericUiExtensionModule.ALIEN))).toEqual(setOf(
                GenericUiExtensionModule.GPU,
                GenericUiExtensionModule.IMAGE_PROCESSING,
                GenericUiExtensionModule.CANVAS_2D,
                GenericUiExtensionModule.OVERLAY,
                GenericUiExtensionModule.ALIEN
            ))

        // Alien companion modules: excluded when ALIEN is off, auto-included when ALIEN is on
        val withoutAlienPaths = GenericUiExtensionModule.resolveModulePaths(
            setOf(
                GenericUiExtensionModule.SVG,
                GenericUiExtensionModule.CANVAS_2D,
                GenericUiExtensionModule.CANVAS_3D,
                GenericUiExtensionModule.MEDIA,
                GenericUiExtensionModule.DSL
            )
        )
        expect(":extensions:graphics:svg" in withoutAlienPaths).toBe(true)
        expect(":extensions:graphics:svg:dsl" in withoutAlienPaths).toBe(true)
        expect(":extensions:graphics:svg:alien" in withoutAlienPaths).toBe(false)
        expect(":extensions:graphics:canvas2d:alien" in withoutAlienPaths).toBe(false)
        expect(":extensions:graphics:canvas3d:alien" in withoutAlienPaths).toBe(false)
        expect(":extensions:media:media:alien" in withoutAlienPaths).toBe(false)

        val alienOnlyPaths = GenericUiExtensionModule.resolveModulePaths(setOf(GenericUiExtensionModule.ALIEN))
        expect(":extensions:graphics:canvas2d:alien" in alienOnlyPaths).toBe(true)
        expect(":extensions:graphics:svg:alien" in alienOnlyPaths).toBe(false)
        expect(":extensions:graphics:canvas3d:alien" in alienOnlyPaths).toBe(false)
        expect(":extensions:media:media:alien" in alienOnlyPaths).toBe(false)

        val webViewWithDslPaths = GenericUiExtensionModule.resolveModulePaths(
            setOf(GenericUiExtensionModule.WEB_VIEW, GenericUiExtensionModule.DSL),
            GenericUiTargetBackend.allExceptSwingSet()
        )
        expect(":extensions:system:ipc" in webViewWithDslPaths).toBe(false)
        expect(":extensions:system:ipc:dsl" in webViewWithDslPaths).toBe(false)
        expect(":extensions:graphics:svg" in webViewWithDslPaths).toBe(true)
        expect(":extensions:graphics:svg:dsl" in webViewWithDslPaths).toBe(true)
        expect(":extensions:graphics:svg:alien" in webViewWithDslPaths).toBe(true)
        expect(":extensions:graphics:canvas2d:alien" in webViewWithDslPaths).toBe(true)
        expect(":extensions:graphics:canvas3d:alien" in webViewWithDslPaths).toBe(true)
        expect(":extensions:media:media:alien" in webViewWithDslPaths).toBe(true)

        // Never emit removed :dsl modules even when DSL is enabled alongside those extensions
        val noRemovedDslPaths = GenericUiExtensionModule.resolveModulePaths(
            setOf(
                GenericUiExtensionModule.SERVICE_WORKER,
                GenericUiExtensionModule.MEDIA_CONTROLS,
                GenericUiExtensionModule.PIP,
                GenericUiExtensionModule.GAMEPAD,
                GenericUiExtensionModule.DSL
            ),
            GenericUiTargetBackend.desktopExceptSwingSet()
        )
        expect(":extensions:system:serviceworker" in noRemovedDslPaths).toBe(true)
        expect(":extensions:media:mediacontrols" in noRemovedDslPaths).toBe(true)
        expect(":extensions:ui:pip" in noRemovedDslPaths).toBe(true)
        expect(":extensions:game:gamepad" in noRemovedDslPaths).toBe(true)
        expect(":extensions:system:ipc" in noRemovedDslPaths).toBe(false)
        expect(":extensions:ui:overlay:dsl" in noRemovedDslPaths).toBe(true)
        expect(":extensions:system:serviceworker:dsl" in noRemovedDslPaths).toBe(false)
        expect(":extensions:media:mediacontrols:dsl" in noRemovedDslPaths).toBe(false)
        expect(":extensions:ui:pip:dsl" in noRemovedDslPaths).toBe(false)
        expect(":extensions:game:gamepad:dsl" in noRemovedDslPaths).toBe(false)
        expect(":extensions:system:ipc:dsl" in noRemovedDslPaths).toBe(false)

        // Gamepad + Engine + Engine3D + DSL resolve full module paths + companion :dsl submodules (no gamepad:dsl)
        val engine3dPaths = GenericUiExtensionModule.resolveModulePaths(
            setOf(GenericUiExtensionModule.ENGINE_3D, GenericUiExtensionModule.DSL)
        )
        expect(":extensions:game:gamepad" in engine3dPaths).toBe(true)
        expect(":extensions:game:gamepad:dsl" in engine3dPaths).toBe(false)
        expect(":extensions:game:engine" in engine3dPaths).toBe(true)
        expect(":extensions:game:engine:dsl" in engine3dPaths).toBe(true)
        expect(":extensions:game:engine3d" in engine3dPaths).toBe(true)
        expect(":extensions:game:engine3d:dsl" in engine3dPaths).toBe(true)
        expect(":extensions:physics:box3d" in engine3dPaths).toBe(true)
        expect(":extensions:physics:box3d:dsl" in engine3dPaths).toBe(true)
        expect(":extensions:graphics:threejs" in engine3dPaths).toBe(true)
        expect(":extensions:graphics:threejs:dsl" in engine3dPaths).toBe(true)
        expect(":extensions:ui:dsl" in engine3dPaths).toBe(true)
        expect(":extensions:graphics:gpu:dsl" in engine3dPaths).toBe(false)

    }


    it("testConsolidatedCoreModulesAndIpadosTargetSupport") {

        expect(GenericUiTargetBackend.entries.size).toEqual(9)
        expect(GenericUiTargetBackend.fromId("ipados")).toEqual(GenericUiTargetBackend.IPADOS)
        expect(GenericUiTargetBackend.fromId("IPadOS")).toEqual(GenericUiTargetBackend.IPADOS)
        expect(GenericUiTargetBackend.IPADOS.isMobile).toBe(true)
        expect(GenericUiTargetBackend.IPADOS.isApple).toBe(true)
        expect(GenericUiTargetBackend.IPADOS.isIosFamily).toBe(true)
        expect(GenericUiTargetBackend.IPADOS.isSystem).toBe(true)
        expect(GenericUiTargetBackend.IPADOS.isDesktop).toBe(false)
        expect(GenericUiTargetBackend.IPADOS.gradleModulePath).toEqual(":mobile")
        expect(GenericUiTargetBackend.IPADOS.dslMethodName).toEqual("ipados")

        // IPadOS alone requires :common, :system, :apple, :mobile, and :tests when testing is enabled
        val ipadosOnly = GenericUiProjectConfig(
            projectName = "TabletApp",
            packageName = "com.example.tablet",
            projectRootPath = "/tmp/tablet",
            selectedBackends = setOf(GenericUiTargetBackend.IPADOS),
            enableTesting = true
        )
        expect(ipadosOnly.requiredCoreModules()).toEqual(setOf(":common", ":system", ":apple", ":mobile", ":tests"))
        expect(ipadosOnly.requiresAppleModule()).toBe(true)
        expect(ipadosOnly.requiresSharedMobile()).toBe(true)
        expect(ipadosOnly.requiresJvmModule()).toBe(false)
        expect(ipadosOnly.requiresDesktopModule()).toBe(false)
        expect(ipadosOnly.requiresWebModule()).toBe(false)

        // Web only requires :common, :web (and :tests when enabled)
        val webOnly = ipadosOnly.copy(
            selectedBackends = setOf(GenericUiTargetBackend.WEB),
            enableTesting = false
        )
        expect(webOnly.requiredCoreModules()).toEqual(setOf(":common", ":web"))

        // Swing + Android requires :jvm alongside :desktop/:mobile
        val jvmConfig = ipadosOnly.copy(
            selectedBackends = setOf(GenericUiTargetBackend.SWING, GenericUiTargetBackend.ANDROID)
        )
        expect(jvmConfig.requiredCoreModules()).toEqual(setOf(":common", ":system", ":jvm", ":desktop", ":mobile", ":tests"))

    }


    it("testGradleScriptGeneratorReliesEntirelyOnGenericUiDsl") {

        val generator = GenericUiGradleScriptGenerator()

        // 1. All Except Swing
        val allExceptSwingConfig = GenericUiProjectConfig(
            projectName = "StudioApp",
            packageName = "com.nexustools.studio",
            projectRootPath = "/tmp/studio",
            selectedBackends = GenericUiTargetBackend.allExceptSwingSet(),
            selectedExtensions = setOf(GenericUiExtensionModule.AI_CHAT, GenericUiExtensionModule.MEDIA)
        )
        val buildAllExceptSwing = generator.generateBuildGradleKts(allExceptSwingConfig)
        expect(buildAllExceptSwing.contains("kotlin {")).toBe(false)
        expect(buildAllExceptSwing.contains("entryPoint")).toBe(false)
        expect(buildAllExceptSwing.contains("id = \"com.nexustools.studio\"")).toBe(true)
        expect(buildAllExceptSwing.contains("name = \"StudioApp\"")).toBe(true)
        expect(buildAllExceptSwing.contains("baseName = \"StudioApp\"")).toBe(true)
        expect(buildAllExceptSwing.contains("theme {")).toBe(true)
        expect(buildAllExceptSwing.contains("mode = \"auto\"")).toBe(true)
        expect(buildAllExceptSwing.contains("globalStyleSheet = \"styles/main.scss\"")).toBe(true)
        expect(buildAllExceptSwing.contains("allExceptSwing()")).toBe(true)
        expect(buildAllExceptSwing.contains("gpu()")).toBe(true)
        expect(buildAllExceptSwing.contains("overlay()")).toBe(true)
        expect(buildAllExceptSwing.contains("media()")).toBe(true)
        expect(buildAllExceptSwing.contains("canvas2d()")).toBe(true)
        expect(buildAllExceptSwing.contains("codeEditor()")).toBe(true)
        expect(buildAllExceptSwing.contains("aiChat()")).toBe(true)

        // 2. Desktop Only Except Swing (allNativeDesktop)
        val desktopOnlyConfig = allExceptSwingConfig.copy(
            selectedBackends = GenericUiTargetBackend.nativeDesktopSet()
        )
        val buildDesktopOnly = generator.generateBuildGradleKts(desktopOnlyConfig)
        expect(buildDesktopOnly.contains("kotlin {")).toBe(false)
        expect(buildDesktopOnly.contains("allNativeDesktop()")).toBe(true)

        // 3. Custom Subset: Windows + GTK + Web + Swing + IPadOS
        val customSubsetConfig = allExceptSwingConfig.copy(
            selectedBackends = linkedSetOf(
                GenericUiTargetBackend.WINDOWS,
                GenericUiTargetBackend.GTK,
                GenericUiTargetBackend.SWING,
                GenericUiTargetBackend.IPADOS,
                GenericUiTargetBackend.WEB
            ),
            swingUseLwjglGL = true,
            swingUseVulkan = true,
            windowAlwaysOnTop = true,
            windowAspectRatioWidth = 16,
            windowAspectRatioHeight = 9,
            appleIcon = "icons/apple-app.png",
            macIcon = "icons/mac-app.icns",
            iosIcon = "icons/ios-app.png",
            ipadosIcon = "icons/ipados-app.png",
            selectedExtensions = setOf(GenericUiExtensionModule.ENGINE_2D, GenericUiExtensionModule.ALIEN)
        )
        val buildCustom = generator.generateBuildGradleKts(customSubsetConfig)
        expect(buildCustom.contains("kotlin {")).toBe(false)
        expect(buildCustom.contains("windows()")).toBe(true)
        expect(buildCustom.contains("gtk()")).toBe(true)
        expect(buildCustom.contains("ipados()")).toBe(true)
        expect(buildCustom.contains("useLwjglGL = true")).toBe(true)
        expect(buildCustom.contains("useVulkan = true")).toBe(true)
        expect(buildCustom.contains("web()")).toBe(true)
        expect(buildCustom.contains("appleIcon = \"icons/apple-app.png\"")).toBe(true)
        expect(buildCustom.contains("window {")).toBe(true)
        expect(buildCustom.contains("alwaysOnTop = true")).toBe(true)
        expect(buildCustom.contains("aspectRatio(16, 9)")).toBe(true)
        expect(buildCustom.contains("macos {\n        icon(\"icons/mac-app.icns\")")).toBe(true)
        expect(buildCustom.contains("ios {\n        icon(\"icons/ios-app.png\")")).toBe(true)
        expect(buildCustom.contains("ipados {\n        icon(\"icons/ipados-app.png\")")).toBe(true)
        expect(buildCustom.contains("gamepad()")).toBe(true)
        expect(buildCustom.contains("engine()")).toBe(true)
        expect(buildCustom.contains("engine2d()")).toBe(true)
        expect(buildCustom.contains("alien()")).toBe(true)
        expect(buildCustom.contains("testing {")).toBe(true)
        expect(buildCustom.contains("enabled = true")).toBe(true)
        expect(buildCustom.contains("kde()")).toBe(false)

        // 4. WebView emits implied svg(), alien(), canvas2d(), canvas3d(), media(); optional KNode ipc() is emitted when explicitly selected
        val webViewDesktopConfig = allExceptSwingConfig.copy(
            selectedBackends = GenericUiTargetBackend.allExceptSwingSet(),
            selectedExtensions = setOf(GenericUiExtensionModule.WEB_VIEW, GenericUiExtensionModule.DSL)
        )
        val buildWebViewDesktop = generator.generateBuildGradleKts(webViewDesktopConfig)
        expect(buildWebViewDesktop.lowercase().contains("chromium")).toBe(false)
        expect(buildWebViewDesktop.contains("svg()")).toBe(true)
        expect(buildWebViewDesktop.contains("alien()")).toBe(true)
        expect(buildWebViewDesktop.contains("canvas2d()")).toBe(true)
        expect(buildWebViewDesktop.contains("canvas3d()")).toBe(true)
        expect(buildWebViewDesktop.contains("media()")).toBe(true)
        expect(buildWebViewDesktop.contains("webView()")).toBe(true)

        val extraIpcConfig = allExceptSwingConfig.copy(
            selectedBackends = GenericUiTargetBackend.allExceptSwingSet(),
            selectedExtensions = setOf(GenericUiExtensionModule.SVG),
            selectedExtraKNodeExtensions = setOf(KNodeExtensionModule.IPC)
        )
        val buildExtraIpc = generator.generateBuildGradleKts(extraIpcConfig)
        expect(buildExtraIpc.contains("ipc()")).toBe(true)

        val webViewWebOnlyConfig = allExceptSwingConfig.copy(
            selectedBackends = setOf(GenericUiTargetBackend.WEB),
            selectedExtensions = setOf(GenericUiExtensionModule.WEB_VIEW)
        )
        val buildWebViewWebOnly = generator.generateBuildGradleKts(webViewWebOnlyConfig)
        expect(buildWebViewWebOnly.contains("webView()")).toBe(true)
        expect(buildWebViewWebOnly.contains("ipc()")).toBe(false)

    }


    it("testBuildFileInspectorParsesAndUpdatesInPlace") {

        val generator = GenericUiGradleScriptGenerator()
        val inspector = GenericUiBuildFileInspector(generator)

        val initialConfig = GenericUiProjectConfig(
            projectName = "InspectorDemo",
            packageName = "com.example.inspector",
            projectRootPath = "/tmp/inspector",
            selectedBackends = GenericUiTargetBackend.allExceptSwingSet(),
            selectedExtensions = setOf(GenericUiExtensionModule.THREE_JS),
            windowAlwaysOnTop = true,
            windowAspectRatioWidth = 16,
            windowAspectRatioHeight = 9,
            appleIcon = "assets/apple.png",
            macIcon = "assets/mac.png",
            iosIcon = "assets/ios.png",
            ipadosIcon = "assets/ipados.png",
            enableTesting = false
        )
        val initialBuildKts = generator.generateBuildGradleKts(initialConfig)

        val parsed = inspector.inspectBuildGradleKts(initialBuildKts, "InspectorDemo", "/tmp/inspector")
        expect(parsed.projectName).toEqual("InspectorDemo")
        expect(parsed.themeMode).toEqual("auto")
        expect(parsed.globalStyleSheet).toEqual("styles/main.scss")
        expect(parsed.selectedBackends).toEqual(GenericUiTargetBackend.allExceptSwingSet())
        expect(parsed.windowAlwaysOnTop).toBe(true)
        expect(parsed.windowAspectRatioWidth).toEqual(16)
        expect(parsed.windowAspectRatioHeight).toEqual(9)
        expect(parsed.appleIcon).toEqual("assets/apple.png")
        expect(parsed.macIcon).toEqual("assets/mac.png")
        expect(parsed.iosIcon).toEqual("assets/ios.png")
        expect(parsed.ipadosIcon).toEqual("assets/ipados.png")
        expect(parsed.enableTesting).toBe(false)
        expect(parsed.selectedExtensions).toEqual(setOf(
                GenericUiExtensionModule.GPU,
                GenericUiExtensionModule.IMAGE_PROCESSING,
                GenericUiExtensionModule.CANVAS_2D,
                GenericUiExtensionModule.CANVAS_3D,
                GenericUiExtensionModule.THREE_JS,
                GenericUiExtensionModule.OVERLAY
            ))

        // Verify parsing of window { alwaysOnTop; aspectRatio(16, 9) }, allMobile() -> ipados, theme, and game extensions
        val customThemeParsed = inspector.inspectBuildGradleKts(
            """
            genericui {
                application {
                    baseName = "GameDemo"
                    appleIcon("icons/shared-apple.png")
                }
                window {
                    alwaysOnTop
                    aspectRatio(16, 9)
                }
                theme {
                    mode = "dark"
                    styleSheet = "styles/theme-override.scss"
                }
                backends {
                    allMobile()
                    swing {
                        useLwjglGL = false
                        useVulkan = false
                    }
                }
                ipados {
                    icon = "icons/ipad-pro.png"
                }
                extensions {
                    engine3d()
                    dsl()
                }
            }
            """.trimIndent()
        )
        expect(customThemeParsed.themeMode).toEqual("dark")
        expect(customThemeParsed.globalStyleSheet).toEqual("styles/theme-override.scss")
        expect(customThemeParsed.windowAlwaysOnTop).toBe(true)
        expect(customThemeParsed.windowAspectRatioWidth).toEqual(16)
        expect(customThemeParsed.windowAspectRatioHeight).toEqual(9)
        expect(customThemeParsed.appleIcon).toEqual("icons/shared-apple.png")
        expect(customThemeParsed.ipadosIcon).toEqual("icons/ipad-pro.png")
        expect(GenericUiTargetBackend.IPADOS in customThemeParsed.selectedBackends).toBe(true)
        expect(GenericUiTargetBackend.ANDROID in customThemeParsed.selectedBackends).toBe(true)
        expect(GenericUiTargetBackend.IOS in customThemeParsed.selectedBackends).toBe(true)
        expect(GenericUiTargetBackend.SWING in customThemeParsed.selectedBackends).toBe(true)
        expect(customThemeParsed.swingUseLwjglGL).toBe(false)
        expect(customThemeParsed.swingUseVulkan).toBe(false)
        expect(GenericUiExtensionModule.GAMEPAD in customThemeParsed.selectedExtensions).toBe(true)
        expect(GenericUiExtensionModule.ENGINE in customThemeParsed.selectedExtensions).toBe(true)
        expect(GenericUiExtensionModule.ENGINE_3D in customThemeParsed.selectedExtensions).toBe(true)
        expect(GenericUiExtensionModule.BOX_3D in customThemeParsed.selectedExtensions).toBe(true)
        expect(GenericUiExtensionModule.DSL in customThemeParsed.selectedExtensions).toBe(true)

        // Verify parsing of allNativeDesktop() and allDesktopExceptSwing()
        expect(inspector.parseSelectedBackends("genericui { backends { allNativeDesktop() } }")).toEqual(GenericUiTargetBackend.nativeDesktopSet())
        expect(inspector.parseSelectedBackends("genericui { backends { allDesktopExceptSwing() } }")).toEqual(GenericUiTargetBackend.nativeDesktopSet())
        expect(inspector.parseSelectedBackends("genericui { backends { mac(); ipad() } }")).toEqual(setOf(GenericUiTargetBackend.MACOS, GenericUiTargetBackend.IPADOS))
        expect(GenericUiExtensionModule.ENGINE_2D in inspector.parseSelectedExtensions(
                "genericui { extensions { engine2D() } }"
            )).toBe(true)

        // Verify parsing of ipc(), svg(), pip(), serviceWorker { ... }, and webView { ... } blocks accurately
        val webViewBlockParsed = inspector.inspectBuildGradleKts(
            """
            genericui {
                backends {
                    windows()
                    android()
                }
                extensions {
                    // svg(false) <-- ignored comment
                    /* ipc(false) <-- ignored block comment */
                    webView {
                        enableDevTools = true
                        // nested ipc = false or gpu() must not disable outer calls
                        nested {
                            media = false
                        }
                    }
                    serviceWorker {
                        autostart = true
                    }
                    pip()
                }
            }
            """.trimIndent()
        )
        expect(GenericUiExtensionModule.WEB_VIEW in webViewBlockParsed.selectedExtensions).toBe(true)
        expect(GenericUiExtensionModule.SVG in webViewBlockParsed.selectedExtensions).toBe(true)
        expect(KNodeExtensionModule.IPC in webViewBlockParsed.autoRequiredKNodeExtensions()).toBe(true)
        expect(GenericUiExtensionModule.ALIEN in webViewBlockParsed.selectedExtensions).toBe(true)
        expect(GenericUiExtensionModule.CANVAS_2D in webViewBlockParsed.selectedExtensions).toBe(true)
        expect(GenericUiExtensionModule.CANVAS_3D in webViewBlockParsed.selectedExtensions).toBe(true)
        expect(GenericUiExtensionModule.MEDIA in webViewBlockParsed.selectedExtensions).toBe(true)
        expect(GenericUiExtensionModule.SERVICE_WORKER in webViewBlockParsed.selectedExtensions).toBe(true)
        expect(GenericUiExtensionModule.PIP in webViewBlockParsed.selectedExtensions).toBe(true)

        val directIpcAndSvgConfig = inspector.inspectBuildGradleKts(
            """
            genericui {
                backends {
                    allNativeDesktop()
                }
                extensions {
                    ipc()
                    svg(true)
                    mediaControls()
                    gamepad()
                    webView(enabled = false)
                }
            }
            """.trimIndent()
        )
        expect(directIpcAndSvgConfig.selectedExtensions).toEqual(setOf(
                GenericUiExtensionModule.SVG,
                GenericUiExtensionModule.GAMEPAD,
                GenericUiExtensionModule.MEDIA_CONTROLS
            ))
        expect(KNodeExtensionModule.IPC in directIpcAndSvgConfig.selectedExtraKNodeExtensions).toBe(true)

        val disabledWebViewBlockParsed = inspector.parseSelectedExtensions(
            """
            genericui {
                backends {
                    windows()
                }
                extensions {
                    svg()
                    webView {
                        enabled = false
                    }
                }
            }
            """.trimIndent()
        )
        expect(disabledWebViewBlockParsed).toEqual(setOf(GenericUiExtensionModule.SVG))

        val webOnlyConfig = inspector.inspectBuildGradleKts(
            """
            genericui {
                backends {
                    web()
                }
                extensions {
                    ipc()
                    svg()
                    webView {
                        enableDevTools = false
                    }
                }
            }
            """.trimIndent()
        )
        expect(GenericUiExtensionModule.WEB_VIEW in webOnlyConfig.selectedExtensions).toBe(true)
        expect(GenericUiExtensionModule.SVG in webOnlyConfig.selectedExtensions).toBe(true)
        expect(KNodeExtensionModule.IPC in webOnlyConfig.selectedExtraKNodeExtensions).toBe(false)

        // Verify KDE backend properties
        expect(GenericUiTargetBackend.fromId("kde")).toEqual(GenericUiTargetBackend.KDE)
        expect(GenericUiTargetBackend.KDE.id).toEqual("kde")
        expect(GenericUiTargetBackend.KDE.dslMethodName).toEqual("kde")
        expect(GenericUiTargetBackend.KDE.displayName.contains("Linux KDE")).toBe(true)
        expect(GenericUiTargetBackend.KDE.isDesktop).toBe(true)
        expect(GenericUiTargetBackend.KDE.isNativeDesktop).toBe(true)
        expect(GenericUiTargetBackend.KDE.isSystem).toBe(true)

        // Update to custom subset (Windows + KDE + Android + IPadOS) and add BOX_3D + GAMEPAD
        val updatedConfig = parsed.copy(
            selectedBackends = linkedSetOf(
                GenericUiTargetBackend.WINDOWS,
                GenericUiTargetBackend.KDE,
                GenericUiTargetBackend.ANDROID,
                GenericUiTargetBackend.IPADOS
            ),
            selectedExtensions = setOf(GenericUiExtensionModule.BOX_3D, GenericUiExtensionModule.GAMEPAD),
            enableTesting = true
        )
        val updatedBuildKts = inspector.updateBuildGradleKts(initialBuildKts, updatedConfig)
        expect(updatedBuildKts.contains("kotlin {")).toBe(false)

        val reparsed = inspector.inspectBuildGradleKts(updatedBuildKts, "InspectorDemo", "/tmp/inspector")
        expect(reparsed.selectedBackends).toEqual(setOf(
                GenericUiTargetBackend.WINDOWS,
                GenericUiTargetBackend.KDE,
                GenericUiTargetBackend.ANDROID,
                GenericUiTargetBackend.IPADOS
            ))
        expect(GenericUiExtensionModule.BOX_3D in reparsed.selectedExtensions).toBe(true)
        expect(GenericUiExtensionModule.THREE_JS in reparsed.selectedExtensions).toBe(true)
        expect(GenericUiExtensionModule.GAMEPAD in reparsed.selectedExtensions).toBe(true)
        expect(reparsed.enableTesting).toBe(true)

    }


    it("testProjectManagerScaffoldsAndUpdatesProjectInTempDir") {

        val tempDir = Files.createTempDirectory("genericui_idea_plugin_test_")
        try {
            val actions = GenericUiPluginActions()
            val initialConfig = GenericUiProjectConfig(
                projectName = "SampleDockIde",
                packageName = "com.nexustools.sampleide",
                projectRootPath = tempDir.toString(),
                genericUiLibPath = "",
                selectedBackends = GenericUiTargetBackend.desktopExceptSwingSet(),
                selectedExtensions = setOf(GenericUiExtensionModule.CODE_EDITOR, GenericUiExtensionModule.AI_CHAT),
                templateType = GenericUiProjectTemplateType.DOCK_WORKSPACE
            )

            val wizard = actions.createNewProjectWizard(initialConfig)
            expect(wizard.validateWizardInputs().isEmpty()).toBe(true)
            val createdRoot = wizard.finishAndCreateProject()

            expect(Files.isRegularFile(createdRoot.resolve("settings.gradle.kts"))).toBe(true)
            expect(Files.isRegularFile(createdRoot.resolve("build.gradle.kts"))).toBe(true)
            expect(Files.isRegularFile(createdRoot.resolve("gradle.properties"))).toBe(true)
            expect(Files.exists(createdRoot.resolve("src/commonMain/kotlin/com/nexustools/sampleide/Main.kt"))).toBe(false)
            expect(Files.isRegularFile(createdRoot.resolve("src/commonMain/kotlin/com/nexustools/sampleide/MainFragment.kt"))).toBe(true)
            expect(Files.isRegularFile(createdRoot.resolve("src/commonTest/kotlin/com/nexustools/sampleide/MainFragmentTest.kt"))).toBe(true)
            expect(Files.isRegularFile(createdRoot.resolve("src/commonMain/resources/styles/main.scss"))).toBe(true)

            val mainFragmentText = Files.readString(createdRoot.resolve("src/commonMain/kotlin/com/nexustools/sampleide/MainFragment.kt"))
            expect(mainFragmentText.contains("@MainAppFragment")).toBe(true)
            expect(mainFragmentText.contains("class MainFragment : Fragment()")).toBe(true)
            expect(mainFragmentText.contains("bootstrap.apply {")).toBe(true)
            expect(mainFragmentText.contains("style.apply {")).toBe(true)
            expect(mainFragmentText.lowercase().contains("tint")).toBe(false)

            val mainFragmentTestText = Files.readString(createdRoot.resolve("src/commonTest/kotlin/com/nexustools/sampleide/MainFragmentTest.kt"))
            expect(mainFragmentTestText.contains("import com.nexustools.genericui.tests.JestElectricRunner")).toBe(true)
            expect(mainFragmentTestText.contains("JestElectricRunner.runSuite")).toBe(true)
            expect(mainFragmentTestText.contains("launchFragment { MainFragment() }")).toBe(true)

            val styleScssText = Files.readString(createdRoot.resolve("src/commonMain/resources/styles/main.scss"))
            expect(styleScssText.lowercase().contains("tint")).toBe(false)

            val starterGenerator = GenericUiStarterSourceGenerator()
            val dslFragmentText = starterGenerator.generateMainFragmentKt(
                initialConfig.copy(selectedExtensions = initialConfig.selectedExtensions + GenericUiExtensionModule.DSL)
            )
            expect(dslFragmentText.contains("import com.nexustools.genericui.ext.dsl.bootstrap")).toBe(true)
            expect(dslFragmentText.contains("import com.nexustools.genericui.ext.dsl.style")).toBe(true)
            expect(dslFragmentText.contains("bootstrap {")).toBe(true)
            expect(dslFragmentText.contains("style {")).toBe(true)
            expect(dslFragmentText.lowercase().contains("tint")).toBe(false)

            // Verify Game 2D & Game 3D starter generation (with & without :dsl)
            val game2dDsl = starterGenerator.generateMainFragmentKt(
                initialConfig.copy(
                    templateType = GenericUiProjectTemplateType.GAME_2D,
                    selectedExtensions = setOf(GenericUiExtensionModule.ENGINE_2D, GenericUiExtensionModule.DSL)
                )
            )
            expect(game2dDsl.contains("import com.nexustools.genericui.ext.engine2d.dsl.game2DCanvas")).toBe(true)
            expect(game2dDsl.contains("game2DCanvas(")).toBe(true)

            val game3dCore = starterGenerator.generateMainFragmentKt(
                initialConfig.copy(
                    templateType = GenericUiProjectTemplateType.GAME_3D,
                    selectedExtensions = setOf(GenericUiExtensionModule.ENGINE_3D)
                )
            )
            expect(game3dCore.contains("import com.nexustools.genericui.ext.engine3d.Game3DCanvasHost")).toBe(true)
            expect(game3dCore.contains("Game3DCanvasHost()")).toBe(true)
            expect(GenericUiProjectTemplateType.GAME_2D.displayName.contains("Gamepad DSL")).toBe(false)
            expect(GenericUiProjectTemplateType.GAME_3D.displayName.contains("Gamepad DSL")).toBe(false)

            // Verify ServiceWorker + WebView starter generation contains zero Chromium or deleted :dsl imports
            val swAndWebViewConfig = initialConfig.copy(
                templateType = GenericUiProjectTemplateType.STANDARD_FRAGMENT,
                selectedExtensions = setOf(
                    GenericUiExtensionModule.SERVICE_WORKER,
                    GenericUiExtensionModule.WEB_VIEW,
                    GenericUiExtensionModule.MEDIA_CONTROLS,
                    GenericUiExtensionModule.PIP,
                    GenericUiExtensionModule.GAMEPAD,
                    GenericUiExtensionModule.DSL
                )
            )
            val swWorkerSource = starterGenerator.generateServiceWorkerKt(swAndWebViewConfig)
            expect(swWorkerSource.contains("@MainServiceWorker")).toBe(true)
            expect(swWorkerSource.contains("class AppServiceWorker : ServiceWorker()")).toBe(true)
            expect(swWorkerSource.contains(".serviceworker.dsl")).toBe(false)
            expect(swWorkerSource.lowercase().contains("chromium")).toBe(false)

            val swFragmentSource = starterGenerator.generateMainFragmentKt(swAndWebViewConfig)
            expect(swFragmentSource.lowercase().contains("chromium")).toBe(false)
            expect(swFragmentSource.contains(".serviceworker.dsl")).toBe(false)
            expect(swFragmentSource.contains(".mediacontrols.dsl")).toBe(false)
            expect(swFragmentSource.contains(".pip.dsl")).toBe(false)
            expect(swFragmentSource.contains(".gamepad.dsl")).toBe(false)

            val swTempDir = Files.createTempDirectory("genericui_sw_starter_test_")
            try {
                val swCreatedRoot = GenericUiProjectManagerService().createProject(
                    swAndWebViewConfig.copy(projectRootPath = swTempDir.toString())
                )
                expect(Files.isRegularFile(
                        swCreatedRoot.resolve("src/commonMain/kotlin/com/nexustools/sampleide/AppServiceWorker.kt")
                    )).toBe(true)
            } finally {
                deleteDirectorySafe(swTempDir)
            }

            val settingsText = Files.readString(createdRoot.resolve("settings.gradle.kts"))
            expect(settingsText.contains("includeBuild(\"lib/GenericUI\")")).toBe(true)
            expect(settingsText.contains("id(\"com.nexustools.genericui.settings\")")).toBe(true)

            val buildText = Files.readString(createdRoot.resolve("build.gradle.kts"))
            expect(buildText.contains("kotlin {")).toBe(false)
            expect(buildText.contains("entryPoint")).toBe(false)
            expect(buildText.contains("id = \"com.nexustools.sampleide\"")).toBe(true)
            expect(buildText.contains("name = \"SampleDockIde\"")).toBe(true)
            expect(buildText.contains("baseName = \"SampleDockIde\"")).toBe(true)
            expect(buildText.contains("theme {")).toBe(true)
            expect(buildText.contains("mode = \"auto\"")).toBe(true)
            expect(buildText.contains("globalStyleSheet = \"styles/main.scss\"")).toBe(true)
            expect(buildText.contains("testing {")).toBe(true)

            // Open Manage Targets Dialog on the scaffolded project and modify checkboxes + window/Apple icon options
            val manageDialog = actions.createManageTargetsDialog(createdRoot)
            expect(manageDialog.checkboxPanel.getSelectedBackends()).toEqual(GenericUiTargetBackend.desktopExceptSwingSet())
            expect(manageDialog.checkboxPanel.isExtensionSelected(GenericUiExtensionModule.AI_CHAT)).toBe(true)

            // Check WEB, IPADOS, MEDIA, and ENGINE_2D, enable 16:9 alwaysOnTop window, and set Apple icons
            manageDialog.checkboxPanel.setBackendSelected(GenericUiTargetBackend.WEB, true)
            manageDialog.checkboxPanel.setBackendSelected(GenericUiTargetBackend.IPADOS, true)
            manageDialog.checkboxPanel.setExtensionSelected(GenericUiExtensionModule.MEDIA, true)
            manageDialog.checkboxPanel.setExtensionSelected(GenericUiExtensionModule.ENGINE_2D, true)
            manageDialog.checkboxPanel.windowAlwaysOnTopCheckbox.isSelected = true
            manageDialog.checkboxPanel.setSelectedWindowAspectRatio(16, 9)
            manageDialog.checkboxPanel.appleIconField.text = "icons/apple.png"
            manageDialog.checkboxPanel.ipadosIconField.text = "icons/ipados.png"
            manageDialog.applyChanges()

            val reloaded = GenericUiProjectManagerService().loadProjectConfig(createdRoot)
            expect(GenericUiTargetBackend.WEB in reloaded.selectedBackends).toBe(true)
            expect(GenericUiTargetBackend.IPADOS in reloaded.selectedBackends).toBe(true)
            expect(GenericUiExtensionModule.MEDIA in reloaded.selectedExtensions).toBe(true)
            expect(GenericUiExtensionModule.ENGINE_2D in reloaded.selectedExtensions).toBe(true)
            expect(GenericUiExtensionModule.ENGINE in reloaded.selectedExtensions).toBe(true)
            expect(GenericUiExtensionModule.GAMEPAD in reloaded.selectedExtensions).toBe(true)
            expect(GenericUiExtensionModule.BOX_2D in reloaded.selectedExtensions).toBe(true)
            expect(GenericUiExtensionModule.GPU in reloaded.selectedExtensions).toBe(true)
            expect(GenericUiExtensionModule.OVERLAY in reloaded.selectedExtensions).toBe(true)
            expect(reloaded.windowAlwaysOnTop).toBe(true)
            expect(reloaded.windowAspectRatioWidth).toEqual(16)
            expect(reloaded.windowAspectRatioHeight).toEqual(9)
            expect(reloaded.appleIcon).toEqual("icons/apple.png")
            expect(reloaded.ipadosIcon).toEqual("icons/ipados.png")
        } finally {
            Files.deleteIfExists(tempDir.resolve("lib/GenericUI"))
            deleteDirectorySafe(tempDir)
        }

    }


    it("testPluginXmlDescriptorIsPackaged") {

        val resourceStream = javaClass.classLoader.getResourceAsStream("META-INF/plugin.xml")
        expect(resourceStream).toBeNotNull(); if (resourceStream == null) throw AssertionError("Expected resourceStream to be non-null")
        val xmlContent = resourceStream.bufferedReader().use { it.readText() }
        expect(xmlContent.contains("<id>com.nexustools.genericui.idea</id>")).toBe(true)
        expect(xmlContent.contains("GenericUI.NewProject")).toBe(true)
        expect(xmlContent.contains("GenericUI.ManageTargets")).toBe(true)
        expect(xmlContent.contains("ipados")).toBe(true)
        expect(xmlContent.contains("svg")).toBe(true)
        expect(xmlContent.contains("knode")).toBe(true)
        expect(xmlContent.contains("pip")).toBe(true)
        expect(xmlContent.contains("schema")).toBe(true)
        expect(xmlContent.contains("serviceWorker")).toBe(true)
        expect(xmlContent.contains("alien")).toBe(true)
        expect(xmlContent.contains("webView")).toBe(true)
        expect(xmlContent.contains("gamepad")).toBe(true)
        expect(xmlContent.contains("engine2d")).toBe(true)
        expect(xmlContent.contains("engine3d")).toBe(true)
        expect(xmlContent.contains("JestElectricRunner")).toBe(true)
        expect(xmlContent.lowercase().contains("chromium")).toBe(false)

    }
}
