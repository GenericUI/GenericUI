package com.nexustools.genericui.style

import com.nexustools.genericui.component.layout.Container
import com.nexustools.genericui.component.shell.Application
import com.nexustools.genericui.component.surface.styled.StyledComponent
import com.nexustools.genericui.core.GenericUI
import com.nexustools.genericui.core.NativeFactory
import com.nexustools.genericui.enums.system.BackendTarget
import com.nexustools.genericui.nativeimpl.action.ButtonNativeImpl
import com.nexustools.genericui.nativeimpl.action.DropdownNativeImpl
import com.nexustools.genericui.nativeimpl.action.StyledButtonNativeImpl
import com.nexustools.genericui.nativeimpl.content.ImageNativeImpl
import com.nexustools.genericui.nativeimpl.content.TableNativeImpl
import com.nexustools.genericui.nativeimpl.dialog.DialogWindowNativeImpl
import com.nexustools.genericui.nativeimpl.dialog.FileBrowserDialogNativeImpl
import com.nexustools.genericui.nativeimpl.dialog.StandardDialogsNativeImpl
import com.nexustools.genericui.nativeimpl.dock.DockAreaNativeImpl
import com.nexustools.genericui.nativeimpl.dock.DockGroupNativeImpl
import com.nexustools.genericui.nativeimpl.dock.DockPanelNativeImpl
import com.nexustools.genericui.nativeimpl.dock.DockWindowNativeImpl
import com.nexustools.genericui.nativeimpl.dock.DockWorkspaceNativeImpl
import com.nexustools.genericui.nativeimpl.dock.ToolPaletteNativeImpl
import com.nexustools.genericui.nativeimpl.document.BookContainerNativeImpl
import com.nexustools.genericui.nativeimpl.feedback.ProgressBarNativeImpl
import com.nexustools.genericui.nativeimpl.feedback.SpinnerNativeImpl
import com.nexustools.genericui.nativeimpl.form.CheckboxNativeImpl
import com.nexustools.genericui.nativeimpl.form.RangeSliderNativeImpl
import com.nexustools.genericui.nativeimpl.form.SelectNativeImpl
import com.nexustools.genericui.nativeimpl.form.StyledTextInputNativeImpl
import com.nexustools.genericui.nativeimpl.form.TextInputNativeImpl
import com.nexustools.genericui.nativeimpl.layout.ContainerNativeImpl
import com.nexustools.genericui.nativeimpl.layout.DividerNativeImpl
import com.nexustools.genericui.nativeimpl.layout.ScrollViewNativeImpl
import com.nexustools.genericui.nativeimpl.layout.StyledContainerNativeImpl
import com.nexustools.genericui.nativeimpl.lazy.LazyGridNativeImpl
import com.nexustools.genericui.nativeimpl.lazy.LazyListNativeImpl
import com.nexustools.genericui.nativeimpl.lazy.TreeViewNativeImpl
import com.nexustools.genericui.nativeimpl.navigation.BottomNavigationBarNativeImpl
import com.nexustools.genericui.nativeimpl.navigation.NavbarNativeImpl
import com.nexustools.genericui.nativeimpl.overlay.PopoverNativeImpl
import com.nexustools.genericui.nativeimpl.shell.ApplicationNativeImpl
import com.nexustools.genericui.nativeimpl.shell.ContextMenuNativeImpl
import com.nexustools.genericui.nativeimpl.shell.MenuBarNativeImpl
import com.nexustools.genericui.nativeimpl.shell.MenuItemNativeImpl
import com.nexustools.genericui.nativeimpl.shell.MenuNativeImpl
import com.nexustools.genericui.nativeimpl.shell.WindowNativeImpl
import com.nexustools.genericui.nativeimpl.system.NetworkMonitorNativeImpl
import com.nexustools.genericui.nativeimpl.system.NotificationManagerNativeImpl
import com.nexustools.genericui.nativeimpl.system.PermissionManagerNativeImpl
import com.nexustools.genericui.nativeimpl.system.SystemTrayNativeImpl
import com.nexustools.genericui.nativeimpl.tabs.TabContainerNativeImpl
import com.nexustools.genericui.nativeimpl.tabs.TabNativeImpl
import com.nexustools.genericui.nativeimpl.typography.MarkdownViewNativeImpl
import com.nexustools.genericui.nativeimpl.typography.TextNativeImpl
import com.nexustools.genericui.style.color.RgbaColor
import com.nexustools.genericui.style.css.BackendStyleMask
import com.nexustools.genericui.style.css.CssStyleSheet
import com.nexustools.genericui.style.sass.LiveScssStyleEngine
import com.nexustools.genericui.style.sass.SassCompiler
import com.nexustools.genericui.style.sass.SassKotlinPrecompiler
import com.nexustools.knode.jest.dsl.JestSuite
import com.nexustools.knode.jest.dsl.JestSuiteNode
import com.nexustools.knode.jest.dsl.jestSuite

private class FakeBackendFactory(
    override val backendTarget: BackendTarget
) : NativeFactory {
    private fun unused(): Nothing = throw UnsupportedOperationException("Unused in test")
    override fun createApplication(): ApplicationNativeImpl<*> = unused()
    override fun createWindow(): WindowNativeImpl<*> = unused()
    override fun createMenuBar(): MenuBarNativeImpl<*> = unused()
    override fun createMenu(): MenuNativeImpl<*> = unused()
    override fun createMenuItem(checkable: Boolean, radio: Boolean): MenuItemNativeImpl<*> = unused()
    override fun createContextMenu(): ContextMenuNativeImpl<*> = unused()
    override fun createDockWorkspace(): DockWorkspaceNativeImpl<*> = unused()
    override fun createDockArea(): DockAreaNativeImpl<*> = unused()
    override fun createDockGroup(): DockGroupNativeImpl<*> = unused()
    override fun createDockPanel(): DockPanelNativeImpl<*> = unused()
    override fun createDockWindow(): DockWindowNativeImpl<*> = unused()
    override fun createToolPalette(): ToolPaletteNativeImpl<*> = unused()
    override fun createContainer(classPrefix: String): ContainerNativeImpl<*> = unused()
    override fun createStyledContainer(classPrefix: String, tagName: String): StyledContainerNativeImpl<*> = unused()
    override fun createBookContainer(): BookContainerNativeImpl<*> = unused()
    override fun createScrollView(): ScrollViewNativeImpl<*> = unused()
    override fun createDivider(): DividerNativeImpl<*> = unused()
    override fun createText(tagName: String, classPrefix: String): TextNativeImpl<*> = unused()
    override fun createMarkdownView(): MarkdownViewNativeImpl<*> = unused()
    override fun createImage(): ImageNativeImpl<*> = unused()
    override fun createTable(): TableNativeImpl<*> = unused()
    override fun createButton(classPrefix: String): ButtonNativeImpl<*> = unused()
    override fun createStyledButton(classPrefix: String): StyledButtonNativeImpl<*> = unused()
    override fun createDropdown(): DropdownNativeImpl<*> = unused()
    override fun createTextInput(multiline: Boolean): TextInputNativeImpl<*> = unused()
    override fun createStyledTextInput(multiline: Boolean, classPrefix: String): StyledTextInputNativeImpl<*> = unused()
    override fun createSelect(): SelectNativeImpl<*> = unused()
    override fun createCheckbox(switchStyle: Boolean, radioStyle: Boolean): CheckboxNativeImpl<*> = unused()
    override fun createRangeSlider(): RangeSliderNativeImpl<*> = unused()
    override fun createTab(closable: Boolean): TabNativeImpl<*> = unused()
    override fun createTabContainer(): TabContainerNativeImpl<*> = unused()
    override fun createNavbar(): NavbarNativeImpl<*> = unused()
    override fun createBottomNavigationBar(): BottomNavigationBarNativeImpl<*> = unused()
    override fun createProgressBar(): ProgressBarNativeImpl<*> = unused()
    override fun createSpinner(): SpinnerNativeImpl<*> = unused()
    override fun createPopover(): PopoverNativeImpl<*> = unused()
    override fun createDialogWindow(): DialogWindowNativeImpl<*> = unused()
    override fun createFileBrowserDialog(): FileBrowserDialogNativeImpl = unused()
    override fun createStandardDialogs(): StandardDialogsNativeImpl = unused()
    override fun createLazyList(): LazyListNativeImpl<*> = unused()
    override fun createLazyGrid(): LazyGridNativeImpl<*> = unused()
    override fun createTreeView(): TreeViewNativeImpl<*> = unused()
    override fun createPermissionManager(): PermissionManagerNativeImpl = unused()
    override fun createSystemTray(): SystemTrayNativeImpl = unused()
    override fun createNotificationManager(): NotificationManagerNativeImpl = unused()
    override fun createNetworkMonitor(): NetworkMonitorNativeImpl = unused()
}

@JestSuite
val sassCompilerBackendTagsSuite: JestSuiteNode = jestSuite("SassCompilerBackendTagsTest") {
    afterEach {

        GenericUI.resetForTests()

    }


    it("testTopLevelNestedSelectorAndIntersectionCompilation") {

        val scss = """
            ${'$'}base-pad: 6px;
            .card {
              padding: ${'$'}base-pad;
              @macos {
                border-radius: 12px;
                &:hover { opacity: 0.9; }
              }
              @backend(desktop and not macos) {
                border-radius: 4px;
              }
              @desktop {
                @apple {
                  z-index: 5;
                }
                @mobile {
                  z-index: 999;
                }
              }
            }
            @web {
              .web-only { display: flex; }
            }
        """.trimIndent()

        // Unfiltered output keeps canonical directives, intersects desktop & apple -> @macos, and prunes desktop & mobile
        val genericCss = SassCompiler.compileToCss(scss)
        expect(genericCss.contains("@macos")).toBe(true)
        expect(genericCss.contains("@backend(windows, gtk, kde, swing)")).toBe(true)
        expect(genericCss.contains("@web")).toBe(true)
        expect(genericCss.contains("999")).toBe(false)

        // Target-specific output unwraps matching rules and strips directives
        val macCss = SassCompiler.compileToCss(scss, BackendTarget.MacOS)
        expect(macCss.contains("@macos")).toBe(false)
        expect(macCss.contains("@backend")).toBe(false)
        expect(macCss.contains("@web")).toBe(false)
        expect(macCss.contains("border-radius: 12px")).toBe(true)
        expect(macCss.contains(".card:hover")).toBe(true)
        expect(macCss.contains("z-index: 5")).toBe(true)
        expect(macCss.contains("border-radius: 4px")).toBe(false)

        val winCss = SassCompiler.compileToCss(scss, BackendTarget.Windows)
        expect(winCss.contains("@macos")).toBe(false)
        expect(winCss.contains("@backend")).toBe(false)
        expect(winCss.contains("border-radius: 4px")).toBe(true)
        expect(winCss.contains("border-radius: 12px")).toBe(false)
        expect(winCss.contains("z-index: 5")).toBe(false)

        val webCss = SassCompiler.compileToWebCss(scss)
        expect(BackendStyleMask.containsGenericUiBackendDirective(webCss)).toBe(false)
        expect(webCss.contains(".web-only")).toBe(true)
        expect(webCss.contains("padding: 6px")).toBe(true)
        expect(webCss.contains("border-radius: 12px")).toBe(false)

    }


    it("testMediaCompositionInBothOrdersAndMixinsAndKeyframes") {

        val scss = """
            @mixin mac-glass(${'$'}radius: 10px) {
              @macos {
                border-radius: ${'$'}radius;
              }
            }

            .panel {
              @include mac-glass(14px);
              @media (min-width: 768px) {
                @linux {
                  width: 300px;
                }
              }
            }

            @windows {
              @media (max-width: 1024px) {
                .panel { width: 240px; }
              }
              @keyframes winPulse {
                from { opacity: 0.4; }
                to { opacity: 1; }
              }
            }

            @web {
              @keyframes webSpin {
                from { opacity: 0; }
                to { opacity: 1; }
              }
            }
        """.trimIndent()

        val compiled = SassCompiler.compileToCss(scss)
        val sheet = CssStyleSheet.parse(compiled)

        val macRule = sheet.rules.single { it.declarations["border-radius"] == "14px" }
        expect(macRule.backendMask).toEqual(BackendStyleMask.MACOS)

        val linuxMediaRule = sheet.rules.single { it.declarations["width"] == "300px" }
        expect(linuxMediaRule.backendMask).toEqual(BackendStyleMask.LINUX)
        expect(linuxMediaRule.mediaMinWidthPx).toEqual(768)

        val winMediaRule = sheet.rules.single { it.declarations["width"] == "240px" }
        expect(winMediaRule.backendMask).toEqual(BackendStyleMask.WINDOWS)
        expect(winMediaRule.mediaMaxWidthPx).toEqual(1024)

        expect("winPulse" in sheet.keyframes).toBe(true)
        expect("webSpin" in sheet.keyframes).toBe(true)

        val winSheet = sheet.filterForBackend(BackendTarget.Windows)
        expect("winPulse" in winSheet.keyframes).toBe(true)
        expect("webSpin" in winSheet.keyframes).toBe(false)
        expect(winSheet.rules.size).toEqual(1)
        expect(sheet.filterForBackend(BackendTarget.Windows) === winSheet).toBe(true)

        val webCss = sheet.toWebCss()
        expect(BackendStyleMask.containsGenericUiBackendDirective(webCss)).toBe(false)
        expect(webCss.contains("webSpin")).toBe(true)
        expect(webCss.contains("winPulse")).toBe(false)
        expect(webCss.contains("300px")).toBe(false)
        expect(webCss.contains("240px")).toBe(false)

        val compiledWeb = SassCompiler.compileToWebCss(scss)
        expect(compiledWeb.contains("webSpin")).toBe(true)
        expect(compiledWeb.contains("winPulse")).toBe(false)
        expect(compiledWeb.contains("@media")).toBe(false)

    }


    it("testValidateScssReportsLineAndColumnOnInvalidBackendDirective") {

        val badScss = """
            .valid { color: #111111; }
            @backend(macos and ) {
              .broken { color: #222222; }
            }
            @platform {
              .missing-parens { color: #333333; }
            }
        """.trimIndent()

        val errors = SassCompiler.validateScss(badScss)
        expect(errors.size).toEqual(2)
        expect(errors[0].line).toEqual(2)
        expect(errors[0].column).toEqual(1)
        expect(errors[1].line).toEqual(5)
        expect(errors[1].column).toEqual(1)

        val detailed = SassCompiler.compileDetailed(badScss)
        expect(detailed.isSuccess).toBe(false)
        expect(detailed.errors.size).toEqual(2)

    }


    it("testPrecompilerAndLiveEnginePropagateBackendMasksAndWebCss") {

        val scss = """
            .chip {
              padding: 4px;
              @macos { background-color: #ff0000; }
              @web { background-color: #00ff00; }
              @backend(ios, ipados) { background-color: #0000ff; }
            }
        """.trimIndent()

        val precompiled = SassKotlinPrecompiler.precompile(scss, name = "chips", resourcePath = "styles/chips.css")
        expect(BackendStyleMask.containsGenericUiBackendDirective(precompiled.rawCss)).toBe(false)
        expect(precompiled.rawCss.contains("#00ff00")).toBe(true)
        expect(precompiled.rawCss.contains("#ff0000")).toBe(false)

        val macRules = precompiled.rulesForBackend(BackendTarget.MacOS)
        expect(macRules.size).toEqual(2)
        expect(precompiled.styleSheetForBackend(BackendTarget.MacOS).rules.size).toEqual(2)
        val macRaw = precompiled.rawCssForBackend(BackendTarget.MacOS)
        expect(macRaw.contains("rgb(255, 0, 0)") || macRaw.contains("#ff0000")).toBe(true)
        expect(macRaw.contains("#00ff00") || macRaw.contains("0, 255, 0")).toBe(false)

        val generatedKt = SassKotlinPrecompiler.generateKotlinSource(
            scssSource = scss,
            packageName = "com.example.styles",
            objectName = "ChipsStyle"
        )
        expect(generatedKt.contains("import com.nexustools.genericui.style.css.BackendStyleMask")).toBe(true)
        expect(generatedKt.contains("backendMask = BackendStyleMask.MACOS")).toBe(true)
        expect(generatedKt.contains("backendMask = BackendStyleMask.WEB")).toBe(true)
        expect(generatedKt.contains("backendMask = BackendStyleMask.IOS_FAMILY")).toBe(true)

        val engine = LiveScssStyleEngine(scss, targetBackend = BackendTarget.Gtk)
        expect(engine.lastCompileResult.isSuccess).toBe(true)
        expect(engine.compiledCss.contains("#ff0000")).toBe(false)
        expect(engine.compiledCss.contains("@")).toBe(false)
        expect(engine.compiledWebCss.contains("#00ff00")).toBe(true)
        expect(engine.compiledWebCss.contains("@")).toBe(false)

    }


    it("testRuntimeStyleResolutionAndMediaInvalidationAcrossSimulatedBackends") {

        val sheet = SassCompiler.compileToStyleSheet(
            """
            .badge {
              padding: 4px;
              @macos { background-color: #112233; }
              @windows { background-color: #445566; }
              @web { background-color: #778899; }
              @media (min-width: 900px) {
                @macos { width: 200px; }
              }
              @media (min-width: 700px) {
                @windows { width: 150px; }
              }
            }
            .root-box .item {
              @macos { opacity: 0.5; }
              @windows { opacity: 0.8; }
            }
            """.trimIndent()
        )

        // When no factory and no Application are active, resolveRuntimeBackendTarget() uses host default
        GenericUI.resetForTests()
        val hostDefault = BackendStyleMask.resolveRuntimeBackendTarget()
        val uninitialized = sheet.resolveStyleForClasses(setOf("badge"), viewportWidthPx = 800)
        expect(uninitialized.padding?.top?.resolvePx()).toEqual(4f)
        when (hostDefault) {
            BackendTarget.MacOS -> expect(uninitialized.backgroundColor).toEqual(RgbaColor.fromHex("#112233"))
            BackendTarget.Windows -> expect(uninitialized.backgroundColor).toEqual(RgbaColor.fromHex("#445566"))
            BackendTarget.Web -> expect(uninitialized.backgroundColor).toEqual(RgbaColor.fromHex("#778899"))
            else -> expect(uninitialized.backgroundColor).toBeNull()
        }

        try {
            GenericUI.initialize(FakeBackendFactory(BackendTarget.MacOS))
            val macStyle = sheet.resolveStyleForClasses(setOf("badge"), viewportWidthPx = 800)
            expect(macStyle.backgroundColor).toEqual(RgbaColor.fromHex("#112233"))
            expect(macStyle.width).toBeNull()
            val macWide = sheet.resolveStyleForClasses(setOf("badge"), viewportWidthPx = 950)
            expect(macWide.width?.resolvePx()).toEqual(200f)

            val macBucketBefore = sheet.resolveMediaQueryBucket(650)
            val macBucketAfter = sheet.resolveMediaQueryBucket(750)
            expect(macBucketAfter).toEqual(macBucketBefore)

            // Switching to Windows must NOT reuse macOS cached styleLookupCache entry
            GenericUI.initialize(FakeBackendFactory(BackendTarget.Windows))
            val winStyle = sheet.resolveStyleForClasses(setOf("badge"), viewportWidthPx = 800)
            expect(winStyle.backgroundColor).toEqual(RgbaColor.fromHex("#445566"))
            expect(winStyle.width?.resolvePx()).toEqual(150f)

            val mediaClasses = linkedSetOf<String>()
            val mediaIds = linkedSetOf<String>()
            val mediaTags = linkedSetOf<String>()
            val invMode = sheet.collectMediaInvalidation(850, 950, mediaClasses, mediaIds, mediaTags)
            expect(invMode).toEqual(CssStyleSheet.DESCENDANT_INVALIDATION_NONE)

            // Descendant invalidation respects activeTarget
            val rootBox = Container().apply { addClass("root-box") }
            val item = StyledComponent("item").apply { addClass("item") }
            rootBox.addChild(item)
            val app = Application(initialContent = rootBox)
            expect(app).toBeNotNull(); if (app == null) throw AssertionError("Expected app to be non-null")
            val resolvedWinItem = sheet.resolveStyleForComponent(item)
            expect(resolvedWinItem.opacity).toEqual(0.8f)

            GenericUI.initialize(FakeBackendFactory(BackendTarget.MacOS))
            val resolvedMacItem = sheet.resolveStyleForComponent(item)
            expect(resolvedMacItem.opacity).toEqual(0.5f)

            GenericUI.initialize(FakeBackendFactory(BackendTarget.Web))
            val webStyle = sheet.resolveStyleForClasses(setOf("badge"), viewportWidthPx = 1000)
            expect(webStyle.backgroundColor).toEqual(RgbaColor.fromHex("#778899"))
            expect(webStyle.width).toBeNull()
        } finally {
            GenericUI.resetForTests()
        }

    }
}
