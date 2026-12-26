package com.nexustools.genericui.style.css

import com.nexustools.genericui.animation.AnimationHandle
import com.nexustools.genericui.animation.AnimationSpec
import com.nexustools.genericui.animation.Animator
import com.nexustools.genericui.component.action.Button
import com.nexustools.genericui.component.layout.Container
import com.nexustools.genericui.component.shell.Application
import com.nexustools.genericui.component.shell.Window
import com.nexustools.genericui.core.AbstractComponent
import com.nexustools.genericui.core.GenericUI
import com.nexustools.genericui.core.NativeFactory
import com.nexustools.genericui.core.NativeImpl
import com.nexustools.genericui.enums.system.BackendTarget
import com.nexustools.genericui.enums.ui.ThemeMode
import com.nexustools.genericui.enums.window.DisplayCutoutMode
import com.nexustools.genericui.enums.window.WindowState
import com.nexustools.genericui.event.KeyEvent
import com.nexustools.genericui.event.KeyShortcut
import com.nexustools.genericui.event.PointerEvent
import com.nexustools.genericui.event.WheelEvent
import com.nexustools.genericui.geometry.Rect
import com.nexustools.genericui.geometry.Size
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
import com.nexustools.genericui.nativeimpl.system.AnimationNativeImpl
import com.nexustools.genericui.nativeimpl.system.DefaultAnimationNativeImpl
import com.nexustools.genericui.nativeimpl.system.NetworkMonitorNativeImpl
import com.nexustools.genericui.nativeimpl.system.PermissionManagerNativeImpl
import com.nexustools.genericui.nativeimpl.system.SystemTrayNativeImpl
import com.nexustools.genericui.nativeimpl.tabs.TabContainerNativeImpl
import com.nexustools.genericui.nativeimpl.tabs.TabNativeImpl
import com.nexustools.genericui.nativeimpl.typography.MarkdownViewNativeImpl
import com.nexustools.genericui.nativeimpl.typography.TextNativeImpl
import com.nexustools.genericui.style.color.RgbaColor
import com.nexustools.genericui.style.sass.CssDeclarationApplyUtil
import com.nexustools.genericui.style.transition.CssTimingFunction
import com.nexustools.genericui.style.transition.CssTransitionController
import com.nexustools.genericui.style.transition.CssTransitionSpec
import com.nexustools.genericui.window.TitleBar
import com.nexustools.genericui.window.WindowConfiguration
import com.nexustools.knode.jest.dsl.JestSuite
import com.nexustools.knode.jest.dsl.JestSuiteNode
import com.nexustools.knode.jest.dsl.jestSuite

private class StyleCovNativeContainerImpl(
    prefix: String,
    private val enableNativeTransitions: Boolean = false,
    private val cancelPreviousSynchronously: Boolean = false
) : ContainerNativeImpl<Any> {
    override val nativeWidget: Any = prefix
    override val componentClassPrefix: String = prefix
    override var isDisposed: Boolean = false
    var configuredSpecs: List<CssTransitionSpec> = emptyList()
    val nativeTransitionCalls = mutableListOf<String>()
    var hardwareLayerEnabled = false
    var presentedFrameCount = 0
    var releasedBufferCount = 0
    private val pendingComplete = mutableListOf<() -> Unit>()

    override fun dispose() { isDisposed = true }
    override fun setClass(className: String) {}
    override fun getClass(): String = ""
    override fun addClass(className: String) {}
    override fun removeClass(className: String) {}
    override fun hasClass(className: String): Boolean = false
    override fun setVisible(visible: Boolean) {}
    override fun isVisible(): Boolean = true
    override fun setEnabled(enabled: Boolean) {}
    override fun isEnabled(): Boolean = true
    override fun setTooltipText(tooltip: String?) {}
    override fun getTooltipText(): String? = null
    override fun getBounds(): Rect = Rect(0, 0, 120, 80)
    override fun applyComputedStyle(style: ComputedStyle) {}
    override fun supportsNativeTransitions(): Boolean = enableNativeTransitions
    override fun configureNativeTransitions(specs: List<CssTransitionSpec>) { configuredSpecs = specs }
    override fun runNativeTransition(
        property: String,
        fromValue: String?,
        toValue: String,
        spec: CssTransitionSpec,
        onComplete: () -> Unit
    ): Boolean {
        nativeTransitionCalls.add(property)
        if (cancelPreviousSynchronously && pendingComplete.isNotEmpty()) {
            val previous = pendingComplete.toList()
            pendingComplete.clear()
            previous.forEach { it() }
        }
        pendingComplete.add(onComplete)
        return enableNativeTransitions
    }
    fun fireAllNativeCompletions() {
        val list = pendingComplete.toList()
        pendingComplete.clear()
        list.forEach { it() }
    }
    override fun enableHardwareLayerCache(enabled: Boolean) { hardwareLayerEnabled = enabled }
    override fun presentAnimatedBuffer(buffer: com.nexustools.genericui.image.ImageBuffer, frameState: com.nexustools.genericui.style.transition.ContainerAnimationFrameState) {
        presentedFrameCount++
    }
    override fun releaseAnimatedBuffer() { releasedBufferCount++ }
    override fun setOnClick(listener: (() -> Unit)?) {}
    override fun setOnDoubleClick(listener: (() -> Unit)?) {}
    override fun setOnContextMenu(listener: ((PointerEvent) -> Unit)?) {}
    override fun setOnPointerDown(listener: ((PointerEvent) -> Unit)?) {}
    override fun setOnPointerMove(listener: ((PointerEvent) -> Unit)?) {}
    override fun setOnPointerUp(listener: ((PointerEvent) -> Unit)?) {}
    override fun setOnWheel(listener: ((WheelEvent) -> Unit)?) {}
    override fun setOnKeyDown(listener: ((KeyEvent) -> Unit)?) {}
    override fun setOnKeyUp(listener: ((KeyEvent) -> Unit)?) {}
    override fun addChildNative(childImpl: NativeImpl<*>, index: Int) {}
    override fun removeChildNative(childImpl: NativeImpl<*>) {}
    override fun clearChildrenNative() {}
}

private class StyleCovWindowNativeImpl : WindowNativeImpl<Any> {
    override val nativeWidget: Any = "win"
    override val componentClassPrefix: String = "window"
    override var isDisposed: Boolean = false
    override val supportsCustomTitleBar: Boolean = false
    override val supportsEmbeddedMenuBarInTitleBar: Boolean = false
    override val supportsMultiWindow: Boolean = true
    private var title = ""
    private var size = Size(800, 600)
    private var state = WindowState.NORMAL
    private var fs = false
    override fun dispose() { isDisposed = true }
    override fun setClass(className: String) {}
    override fun getClass(): String = ""
    override fun addClass(className: String) {}
    override fun removeClass(className: String) {}
    override fun hasClass(className: String): Boolean = false
    override fun setVisible(visible: Boolean) {}
    override fun isVisible(): Boolean = true
    override fun setEnabled(enabled: Boolean) {}
    override fun isEnabled(): Boolean = true
    override fun setTooltipText(tooltip: String?) {}
    override fun getTooltipText(): String? = null
    override fun getBounds(): Rect = Rect(0, 0, 800, 600)
    override fun applyComputedStyle(style: ComputedStyle) {}
    override fun setOnClick(listener: (() -> Unit)?) {}
    override fun setOnDoubleClick(listener: (() -> Unit)?) {}
    override fun setOnContextMenu(listener: ((PointerEvent) -> Unit)?) {}
    override fun setOnPointerDown(listener: ((PointerEvent) -> Unit)?) {}
    override fun setOnPointerMove(listener: ((PointerEvent) -> Unit)?) {}
    override fun setOnPointerUp(listener: ((PointerEvent) -> Unit)?) {}
    override fun setOnWheel(listener: ((WheelEvent) -> Unit)?) {}
    override fun setOnKeyDown(listener: ((KeyEvent) -> Unit)?) {}
    override fun setOnKeyUp(listener: ((KeyEvent) -> Unit)?) {}
    override fun addChildNative(childImpl: NativeImpl<*>, index: Int) {}
    override fun removeChildNative(childImpl: NativeImpl<*>) {}
    override fun clearChildrenNative() {}
    override fun setTitle(title: String) { this.title = title }
    override fun getTitle(): String = title
    override fun setWindowSize(size: Size) { this.size = size }
    override fun getWindowSize(): Size = size
    override fun setWindowState(state: WindowState) { this.state = state }
    override fun getWindowState(): WindowState = state
    override fun setFullscreen(fullscreen: Boolean, cutoutMode: DisplayCutoutMode) { fs = fullscreen }
    override fun isFullscreen(): Boolean = fs
    override fun applyTitleBarInstructions(titleBar: TitleBar?) {}
    override fun setMenuBarNative(menuBarImpl: MenuBarNativeImpl<*>?) {}
    override fun setNavBarNative(navBarImpl: NativeImpl<*>?) {}
    override fun setBottomNavigationBarNative(bottomNavImpl: NativeImpl<*>?) {}
    override fun showWindow() {}
    override fun closeWindow() {}
    override fun setOnWindowResize(listener: ((WindowConfiguration) -> Unit)?) {}
    override fun setOnWindowFocusChanged(listener: ((Boolean) -> Unit)?) {}
    override fun setOnWindowCloseRequested(listener: (() -> Boolean)?) {}
}

private class StyleCovFactory(
    private val enableNativeTransitions: Boolean = false,
    private val cancelPreviousSynchronously: Boolean = false
) : NativeFactory {
    val createdContainers = mutableListOf<StyleCovNativeContainerImpl>()
    private fun unsupported(): Nothing = throw UnsupportedOperationException("Unused")
    override val backendTarget: BackendTarget = BackendTarget.Web
    override val ignoresAestheticStylesOnStandardComponents: Boolean = false
    override fun createApplication(): ApplicationNativeImpl<*> = unsupported()
    override fun createWindow(): WindowNativeImpl<*> = StyleCovWindowNativeImpl()
    override fun createMenuBar(): MenuBarNativeImpl<*> = unsupported()
    override fun createMenu(): MenuNativeImpl<*> = unsupported()
    override fun createMenuItem(checkable: Boolean, radio: Boolean): MenuItemNativeImpl<*> = unsupported()
    override fun createContextMenu(): ContextMenuNativeImpl<*> = unsupported()
    override fun createDockWorkspace(): DockWorkspaceNativeImpl<*> = unsupported()
    override fun createDockArea(): DockAreaNativeImpl<*> = unsupported()
    override fun createDockGroup(): DockGroupNativeImpl<*> = unsupported()
    override fun createDockPanel(): DockPanelNativeImpl<*> = unsupported()
    override fun createDockWindow(): DockWindowNativeImpl<*> = unsupported()
    override fun createToolPalette(): ToolPaletteNativeImpl<*> = unsupported()
    override fun createContainer(classPrefix: String): ContainerNativeImpl<*> =
        StyleCovNativeContainerImpl(
            prefix = classPrefix,
            enableNativeTransitions = enableNativeTransitions,
            cancelPreviousSynchronously = cancelPreviousSynchronously
        ).also { createdContainers.add(it) }
    override fun createStyledContainer(classPrefix: String, tagName: String): StyledContainerNativeImpl<*> = unsupported()
    override fun createBookContainer(): BookContainerNativeImpl<*> = unsupported()
    override fun createScrollView(): ScrollViewNativeImpl<*> = unsupported()
    override fun createDivider(): DividerNativeImpl<*> = unsupported()
    override fun createText(tagName: String, classPrefix: String): TextNativeImpl<*> = unsupported()
    override fun createMarkdownView(): MarkdownViewNativeImpl<*> = unsupported()
    override fun createImage(): ImageNativeImpl<*> = unsupported()
    override fun createTable(): TableNativeImpl<*> = unsupported()
    override fun createButton(classPrefix: String): ButtonNativeImpl<*> = unsupported()
    override fun createStyledButton(classPrefix: String): StyledButtonNativeImpl<*> = unsupported()
    override fun createDropdown(): DropdownNativeImpl<*> = unsupported()
    override fun createTextInput(multiline: Boolean): TextInputNativeImpl<*> = unsupported()
    override fun createStyledTextInput(multiline: Boolean, classPrefix: String): StyledTextInputNativeImpl<*> = unsupported()
    override fun createSelect(editable: Boolean): SelectNativeImpl<*> = unsupported()
    override fun createCheckbox(switchStyle: Boolean, radioStyle: Boolean): CheckboxNativeImpl<*> = unsupported()
    override fun createRangeSlider(): RangeSliderNativeImpl<*> = unsupported()
    override fun createTab(closable: Boolean): TabNativeImpl<*> = unsupported()
    override fun createTabContainer(): TabContainerNativeImpl<*> = unsupported()
    override fun createNavbar(): NavbarNativeImpl<*> = unsupported()
    override fun createBottomNavigationBar(): BottomNavigationBarNativeImpl<*> = unsupported()
    override fun createProgressBar(): ProgressBarNativeImpl<*> = unsupported()
    override fun createSpinner(): SpinnerNativeImpl<*> = unsupported()
    override fun createPopover(): PopoverNativeImpl<*> = unsupported()
    override fun createDialogWindow(): DialogWindowNativeImpl<*> = unsupported()
    override fun createFileBrowserDialog(): FileBrowserDialogNativeImpl = unsupported()
    override fun createStandardDialogs(): StandardDialogsNativeImpl = unsupported()
    override fun createLazyList(): LazyListNativeImpl<*> = unsupported()
    override fun createLazyGrid(): LazyGridNativeImpl<*> = unsupported()
    override fun createTreeView(): TreeViewNativeImpl<*> = unsupported()
    override fun createPermissionManager(): PermissionManagerNativeImpl = unsupported()
    override fun createSystemTray(): SystemTrayNativeImpl = unsupported()
    override fun createNetworkMonitor(): NetworkMonitorNativeImpl = unsupported()
}

@JestSuite
val cssStyleSheetComponentStyleBlurTransitionCoverageSuite: JestSuiteNode = jestSuite("CssStyleSheetComponentStyleBlurTransitionCoverageTest") {

    var savedFactory: NativeFactory? = null
    var savedScheduler: AnimationNativeImpl? = null

    beforeEach {
        savedFactory = GenericUI.activeFactory
        savedScheduler = Animator.customScheduler
        Application.current?.dispose()
        Window.clearShownWindowsForTests()
        GenericUI.activeFactory = null
    }

    afterEach {
        Animator.cancelAllAnimations()
        Animator.customScheduler = savedScheduler
        CssStyleSheet.systemStyleResolverHook = null
        CssStyleSheet.systemMediaQueryBucketHook = null
        CssStyleSheet.systemIsClassReferencedHook = null
        CssStyleSheet.systemCollectDescendantInvalidationHook = null
        CssStyleSheet.systemCollectMediaInvalidationHook = null
        Application.current?.dispose()
        Window.clearShownWindowsForTests()
        GenericUI.activeFactory = savedFactory
    }

    it("exercises CssDeclarationApplyUtil across all layout, border, grid, flex, typography, animation, and transition declarations") {
        val fullDecls = linkedMapOf(
            "--bs-aspect-ratio" to "56.25%",
            "--custom-accent" to "#336699",
            "background" to "url('bg.png') no-repeat center / cover #112233",
            "background-image" to "linear-gradient(90deg, #ff0000, #0000ff)",
            "background-size" to "contain",
            "background-position" to "top left",
            "background-repeat" to "repeat-x",
            "background-attachment" to "fixed",
            "background-clip" to "padding-box",
            "background-origin" to "content-box",
            "color" to "#fefefe !important",
            "accent-color" to "#00cc88",
            "opacity" to "0.85",
            "display" to "grid",
            "visibility" to "visible",
            "position" to "absolute",
            "inset" to "4px 8px 12px 16px",
            "width" to "200px",
            "height" to "100px",
            "min-width" to "50px",
            "min-height" to "25px",
            "max-width" to "400px",
            "max-height" to "300px",
            "margin" to "1px 2px 3px 4px",
            "margin-top" to "5px",
            "margin-right" to "6px",
            "margin-bottom" to "7px",
            "margin-left" to "8px",
            "margin-inline" to "9px",
            "margin-block" to "10px",
            "padding" to "2px 4px 6px 8px",
            "padding-top" to "3px",
            "padding-right" to "4px",
            "padding-bottom" to "5px",
            "padding-left" to "6px",
            "padding-inline" to "7px",
            "padding-block" to "8px",
            "box-sizing" to "border-box",
            "float" to "left",
            "clear" to "both",
            "border" to "2px solid #223344",
            "border-top" to "1px dashed #111111",
            "border-right" to "2px dotted #222222",
            "border-bottom" to "3px double #333333",
            "border-left" to "4px solid #444444",
            "border-width" to "1px 2px 3px 4px",
            "border-top-width" to "2px",
            "border-right-width" to "3px",
            "border-bottom-width" to "4px",
            "border-left-width" to "5px",
            "border-style" to "solid",
            "border-top-style" to "dashed",
            "border-right-style" to "dotted",
            "border-bottom-style" to "double",
            "border-left-style" to "groove",
            "border-color" to "#abcdef",
            "border-top-color" to "#110000",
            "border-right-color" to "#001100",
            "border-bottom-color" to "#000011",
            "border-left-color" to "#111111",
            "border-collapse" to "collapse",
            "border-spacing" to "4px",
            "border-radius" to "6px",
            "border-top-left-radius" to "8px",
            "border-top-right-radius" to "9px",
            "border-bottom-right-radius" to "10px",
            "border-bottom-left-radius" to "11px",
            "outline" to "2px solid #ffaa00",
            "outline-width" to "3px",
            "outline-style" to "dashed",
            "outline-color" to "#00aaff",
            "outline-offset" to "2px",
            "focus-ring-width" to "4px",
            "focus-ring-color" to "#ff00aa",
            "box-shadow" to "0 2px 4px rgba(0,0,0,0.3)",
            "text-shadow" to "1px 1px 2px #000000",
            "font-family" to "'Inter', sans-serif",
            "font-size" to "16px",
            "font-weight" to "650",
            "font-style" to "italic",
            "line-height" to "1.5",
            "letter-spacing" to "0.5px",
            "text-align" to "justify",
            "text-decoration" to "underline",
            "text-transform" to "uppercase",
            "text-overflow" to "ellipsis",
            "white-space" to "nowrap",
            "word-break" to "break-all",
            "vertical-align" to "middle",
            "text-indent" to "12px",
            "flex-direction" to "row-reverse",
            "flex-wrap" to "wrap-reverse",
            "justify-content" to "space-evenly",
            "align-items" to "baseline",
            "align-self" to "stretch",
            "align-content" to "space-between",
            "flex" to "2 1 120px",
            "order" to "3",
            "gap" to "8px 12px",
            "row-gap" to "6px",
            "column-gap" to "10px",
            "list-style" to "disc inside",
            "content" to "'*'",
            "grid-template-columns" to "1fr 2fr",
            "grid-template-rows" to "auto 100px",
            "grid-template-areas" to "\"a b\"",
            "grid-area" to "a",
            "grid-column" to "1 / 3",
            "grid-column-start" to "1",
            "grid-column-end" to "3",
            "grid-row" to "1 / 2",
            "grid-row-start" to "1",
            "grid-row-end" to "2",
            "grid-auto-flow" to "column",
            "grid-auto-rows" to "50px",
            "grid-auto-columns" to "60px",
            "justify-items" to "center",
            "justify-self" to "end",
            "place-items" to "center start",
            "place-self" to "end center",
            "place-content" to "center space-between",
            "transition-property" to "opacity, transform",
            "transition-duration" to "200ms, 300ms",
            "transition-timing-function" to "ease-in, linear",
            "transition-delay" to "10ms, 20ms",
            "transition" to "opacity 250ms ease 0ms",
            "overflow" to "auto",
            "overflow-x" to "hidden",
            "overflow-y" to "scroll",
            "cursor" to "pointer",
            "pointer-events" to "none",
            "user-select" to "none",
            "object-fit" to "scale-down",
            "aspect-ratio" to "16 / 9",
            "z-index" to "42",
            "transform" to "translateX(10px) scale(1.2)",
            "transform-origin" to "center center",
            "animation" to "pulse 1s ease-in-out 0s infinite alternate both running",
            "animation-name" to "pulse",
            "animation-duration" to "500ms",
            "animation-timing-function" to "ease-out",
            "animation-delay" to "50ms",
            "animation-iteration-count" to "infinite",
            "animation-direction" to "reverse",
            "animation-fill-mode" to "forwards",
            "animation-play-state" to "paused",
            "filter" to "blur(2px) brightness(1.1)",
            "backdrop-filter" to "blur(8px) saturate(1.2)"
        )

        val style = CssDeclarationApplyUtil.fromDeclarations(fullDecls, isDarkTheme = false)
        expect(style.isEmpty()).toBe(false)
        expect(style.customProperties["--custom-accent"]).toEqual(
            com.nexustools.genericui.style.css.CssCustomPropertyValue.Color(RgbaColor(0x33, 0x66, 0x99, 255))
        )
        expect(style.zIndex).toEqual(42)
        expect(style.order).toEqual(3)

        // Exercise remaining branches in CssDeclarationApplyUtil: font-weight keywords, flex keywords, border none, outline none
        val edgeStyle = CssDeclarationApplyUtil.fromDeclarations(
            mapOf(
                "font-weight" to "lighter",
                "flex" to "none",
                "border" to "none",
                "border-top" to "0",
                "border-right" to "none",
                "border-bottom" to "0",
                "border-left" to "none",
                "outline" to "none",
                "text-transform" to "lowercase",
                "text-overflow" to "clip",
                "object-fit" to "cover"
            )
        )
        expect(edgeStyle.flexGrow).toEqual(0f)

        val autoFlex = CssDeclarationApplyUtil.fromDeclarations(
            mapOf(
                "font-weight" to "bolder",
                "flex" to "auto",
                "text-transform" to "capitalize"
            )
        )
        expect(autoFlex.flexGrow).toEqual(1f)
        val initFlex = CssDeclarationApplyUtil.fromDeclarations(mapOf("flex" to "initial"))
        expect(initFlex.flexShrink).toEqual(1f)

        // ComponentStyle: mergeFrom, copyFilteredForSystemComponent, applySinglePropertyToComputed, toComputedStyle
        val target = ComponentStyle()
        target.mergeFrom(style, respectImportant = true)
        expect(target.zIndex).toEqual(42)

        val filtered = target.copyFilteredForSystemComponent(allowTypography = true, allowAestheticSkin = false, allowFilter = true)
        expect(filtered.zIndex).toEqual(42)
        expect(filtered.backgroundColor).toBeNull()

        var computed = target.toComputedStyle(ComputedStyle.EMPTY)
        for (prop in CssProperty.entries) {
            computed = target.applySinglePropertyToComputed(prop, computed, ComputedStyle.EMPTY)
        }
        expect(computed.zIndex).toEqual(42)
        expect(computed.order).toEqual(3)
    }

    it("exercises CssStyleSheet parsing, @media combination, @keyframes, backend directives, invalidation, and selector matching") {
        val css = """
            /* Header comment */
            :root { --theme-bg: #123456; }
            html { --html-fg: #abcdef; }
            @media (min-width: 600px) {
              @media (max-width: 1100px) {
                #card-main { width: 500px; }
                .anc > * { opacity: 0.9; }
              }
            }
            @windows {
              .win-only { opacity: 0.7; }
            }
            @unknown-backend {
              .ignored { opacity: 0.1; }
            }
            @-webkit-keyframes spin {
              0% { opacity: 0; }
              100% { opacity: 1; }
            }
            .root-box:focus .child-item { color: #ff0000 !important; }
            .root-box:not(.muted) #leaf-id::before { content: "x"; color: #00ff00; }
            .root-box:not(.muted) #leaf-id::after { content: "y"; color: #0000ff; }
            button:enabled { opacity: 1; }
            button:disabled { opacity: 0.4; }
            /* Unterminated comment at EOF
        """.trimIndent()

        val sheet = CssStyleSheet.parse(css)
        expect(sheet.keyframes.containsKey("spin")).toBe(true)
        expect(sheet.isClassReferencedInSubject("child-item")).toBe(true)
        expect(sheet.isClassReferencedInAncestor("root-box")).toBe(true)
        expect(sheet.isClassReferencedInAncestor("pseudo:focus")).toBe(true)

        // Scss companion helpers & utilities
        val scssSheet = CssStyleSheet.fromScss(".btn-x { color: #333333; .inner { opacity: 0.8; } }")
        expect(scssSheet.rules.isNotEmpty()).toBe(true)
        expect(CssStyleSheet.parseScss(".a { opacity: 0.5; }").rules.size).toEqual(1)
        expect(CssStyleSheet.empty().rules.isEmpty()).toBe(true)
        expect(CssStyleSheet.extractUrlFromCssValue("url('assets/pic.png')")).toEqual("assets/pic.png")
        expect(CssStyleSheet.parseAspectRatio("16 / 9") != null).toBe(true)
        expect(CssStyleSheet.parseAspectRatio("1.5")).toEqual(1.5f)
        expect(CssStyleSheet.parseAspectRatio("10 / 0")).toBeNull()
        expect(CssStyleSheet.extractColorFromBackgroundShorthand("linear-gradient(#000, #fff) #334455", false)).toBeDefined()

        val parsedDecls = CssStyleSheet.parseDeclarations("content: \"a;b\"; font-family: 'A\\'B', sans-serif; width: calc(100% - [10px]);")
        expect(parsedDecls["content"]).toEqual("\"a;b\"")

        // Media invalidation with ancestor-targeted rule
        val ancClasses = linkedSetOf<String>()
        val mediaMode = sheet.collectMediaInvalidation(
            oldViewportWidthPx = 400,
            newViewportWidthPx = 800,
            outSubjectClasses = linkedSetOf(),
            outSubjectIds = linkedSetOf(),
            outSubjectTags = linkedSetOf(),
            outAncestorClasses = ancClasses,
            outAncestorIds = linkedSetOf(),
            outAncestorTags = linkedSetOf()
        )
        expect(mediaMode).toEqual(CssStyleSheet.DESCENDANT_INVALIDATION_TARGETED)
        expect("anc" in ancClasses).toBe(true)

        // Descendant invalidation with :focus ancestor
        val rootBox = Container().apply {
            addClass("root-box")
            focusableOverride = true
            isFocused = true
        }
        val subjClasses = linkedSetOf<String>()
        val descMode = sheet.collectDescendantInvalidation(
            component = rootBox,
            changedClasses = listOf("pseudo:focus"),
            outSubjectClasses = subjClasses,
            outSubjectIds = linkedSetOf(),
            outSubjectTags = linkedSetOf()
        )
        expect(descMode).toEqual(CssStyleSheet.DESCENDANT_INVALIDATION_TARGETED)
        expect("child-item" in subjClasses).toBe(true)

        // Selector matching via resolveStyleForClasses and applyToTree
        val resolvedLeaf = sheet.resolveStyleForClasses(
            classes = setOf("child-item"),
            tagName = "span",
            id = "leaf-id",
            ancestorChain = listOf(setOf("root-box", "pseudo:focus")),
            viewportWidthPx = 800
        )
        expect(resolvedLeaf.textColor).toEqual(RgbaColor(255, 0, 0, 255))

        val leafBtn = Button("Ok").apply {
            id = "leaf-id"
            addClass("child-item")
        }
        rootBox.addChild(leafBtn)
        sheet.applyToTree(rootBox, viewportWidthPx = 800)

        val rootNode = object : com.nexustools.genericui.style.css.CssSelectorNode {
            override val selectorTagName: String = "div"
            override val selectorId: String? = null
            override val selectorClasses: Set<String> = setOf("root-box")
            override val selectorAttributes: Map<String, String> = emptyMap()
            override val selectorParent: com.nexustools.genericui.style.css.CssSelectorNode? = null
            override val selectorChildren: List<com.nexustools.genericui.style.css.CssSelectorNode> = emptyList()
            override val selectorIsFocused: Boolean = true
        }
        val leafNode = object : com.nexustools.genericui.style.css.CssSelectorNode {
            override val selectorTagName: String = "button"
            override val selectorId: String? = "leaf-id"
            override val selectorClasses: Set<String> = setOf("child-item")
            override val selectorAttributes: Map<String, String> = emptyMap()
            override val selectorParent: com.nexustools.genericui.style.css.CssSelectorNode? = rootNode
            override val selectorChildren: List<com.nexustools.genericui.style.css.CssSelectorNode> = emptyList()
        }
        val nodeResolved = sheet.resolveStyleForNode(leafNode, viewportWidthPx = 800)
        expect(nodeResolved.beforeStyle?.content).toBeDefined()
        expect(nodeResolved.afterStyle?.content).toBeDefined()
    }

    it("exercises FastBackdropBlurKernel 4x/2x/1x blur, rounded corners, non-opaque blend, drop-shadow, and RGBA byte helpers") {
        val w = 32
        val h = 32
        val pixels = IntArray(w * h) { idx ->
            val x = idx % w
            val y = idx / w
            val r = (x * 8) and 0xFF
            val g = (y * 8) and 0xFF
            (0xFF shl 24) or (r shl 16) or (g shl 8) or 0x80
        }

        // 1. Quarter-res 4x fast premultiplied BGRA path with rounded corners and componentOpacity < 1
        val blur14 = CssFilter(blur = CssLength.px(14f))
        val ran4x = FastBackdropBlurKernel.applyBackdropToPremulBgraRegion(
            filter = blur14,
            pixels = pixels,
            strideWords = w,
            bufferWidth = w,
            bufferHeight = h,
            regionX = 2,
            regionY = 2,
            regionWidth = 28,
            regionHeight = 28,
            cornerRadiusPx = 6f,
            componentOpacity = 0.6f
        )
        expect(ran4x).toBe(true)

        // 2. Backdrop with blur + drop-shadow + color ops (hueRotate, opacity) on ARGB & RGBA bytes
        val richFilter = CssFilter.parse("blur(6px) hue-rotate(45deg) opacity(0.8) drop-shadow(2px 3px 4px #112233)")!!
        val rgba = ByteArray(w * h * 4) { idx ->
            when (idx and 3) {
                0 -> 200.toByte()
                1 -> 100.toByte()
                2 -> 50.toByte()
                else -> if (idx < 16) 0 else 220.toByte()
            }
        }
        val outBackdrop = FastBackdropBlurKernel.applyBackdropToRgbaBytes(richFilter, rgba, w, h)
        expect(outBackdrop.size).toEqual(rgba.size)

        val outBlurOnly = FastBackdropBlurKernel.applyBlurToRgbaBytes(CssFilter(blur = CssLength.px(3f)), rgba, w, h)
        expect(outBlurOnly.size).toEqual(rgba.size)
        expect(FastBackdropBlurKernel.applyBlurToRgbaBytes(CssFilter.NONE, rgba, w, h) === rgba).toBe(true)

        val colorOpsOnly = CssFilter.parse("hue-rotate(90deg) opacity(0.5)")!!
        val outColorOps = FastBackdropBlurKernel.applyColorOpsToRgbaBytes(colorOpsOnly, rgba, w, h)
        expect(outColorOps.size).toEqual(rgba.size)

        val ranWithShadow = FastBackdropBlurKernel.applyBackdropToPremulBgraRegion(
            filter = richFilter,
            pixels = pixels,
            strideWords = w,
            bufferWidth = w,
            bufferHeight = h,
            regionX = 0,
            regionY = 0,
            regionWidth = w,
            regionHeight = h,
            cornerRadiusPx = 4f,
            componentOpacity = 1f
        )
        expect(ranWithShadow).toBe(true)
    }

    it("exercises CssTransitionController software and native transitions plus Animator interpolation helpers") {
        val defaultAnim = DefaultAnimationNativeImpl()
        Animator.customScheduler = defaultAnim

        var lastFloat = 0f
        var floatDone = false
        val hFloat = Animator.animateFloat(10f, 50f, durationMs = 100, delayMs = 0, onUpdate = { lastFloat = it }) {
            floatDone = !it
        }
        var lastColor = RgbaColor.BLACK
        val hColor = Animator.animateColor(RgbaColor.BLACK, RgbaColor.WHITE, durationMs = 100, onUpdate = { lastColor = it })
        var lastRect = Rect.ZERO
        val hRect = Animator.animateRect(Rect(0, 0, 10, 10), Rect(100, 200, 50, 60), durationMs = 100, onUpdate = { lastRect = it })

        var rafFired = false
        val rafId = Animator.requestAnimationFrame { rafFired = true }
        val rafId2 = Animator.requestAnimationFrame { }
        Animator.cancelAnimationFrame(rafId2)

        expect(Animator.getRefreshRateHz() >= 0.0).toBe(true)
        Animator.stepFrame(50.0)
        expect(rafFired).toBe(true)
        expect(lastFloat > 10f).toBe(true)
        expect(lastColor.r > 0).toBe(true)
        expect(lastRect.x > 0).toBe(true)

        Animator.advanceTimeBy(100.0)
        Animator.flushAll()
        expect(floatDone).toBe(true)
        hFloat.dispose()
        hColor.dispose()
        hRect.dispose()

        // Software transitions on Container via CssTransitionController
        val softFactory = StyleCovFactory(enableNativeTransitions = false)
        GenericUI.initialize(softFactory)
        val container = Container()
        val win = Window("TransWin").apply { setContent(container) }
        win.show(softFactory)

        val specs = listOf(
            CssTransitionSpec(CssTransitionProperty.All, CssLength.ms(100f), CssTimingFunction.EASE)
        )
        val prevStyle = ComputedStyle(
            opacity = 1f,
            left = CssLength.px(0f),
            top = CssLength.px(0f),
            width = CssLength.px(100f),
            height = CssLength.px(80f),
            backgroundColor = RgbaColor(0, 0, 0, 255),
            transform = CssTransform.IDENTITY,
            transitions = specs
        )
        val nextStyle = ComputedStyle(
            opacity = 0.2f,
            left = CssLength.px(40f),
            top = CssLength.px(20f),
            width = CssLength.px(200f),
            height = CssLength.px(160f),
            backgroundColor = RgbaColor(200, 100, 50, 255),
            transform = CssTransform.translate(CssLength.px(30f)),
            transitions = specs
        )

        val ctrl = container.transitionController
        var frameSeen = 0
        var finishedSeen = 0
        ctrl.onTransitionFrame = { frameSeen++ }
        ctrl.onTransitionFinished = { finishedSeen++ }
        ctrl.updateTransitionCss("opacity 100ms ease, transform 100ms linear")
        ctrl.onStyleChanged(prevStyle, nextStyle)
        expect(ctrl.isTransitioning).toBe(true)
        expect(ctrl.hasActiveSoftwareTransition("opacity")).toBe(true)
        expect(ctrl.activeTransitionProperties.isNotEmpty()).toBe(true)

        ctrl.step(50f)
        expect(frameSeen).toEqual(1)
        expect(ctrl.currentFrameState.opacity < 1f).toBe(true)
        expect(ctrl.currentFrameState.backgroundColor?.r ?: 0 > 0).toBe(true)

        ctrl.finishAllTransitions()
        expect(ctrl.isTransitioning).toBe(false)
        expect(finishedSeen).toEqual(1)

        // Native transition backend path
        val nativeFactory = StyleCovFactory(enableNativeTransitions = true)
        GenericUI.initialize(nativeFactory)
        val nativeContainer = Container()
        val win2 = Window("NativeTransWin").apply { setContent(nativeContainer) }
        win2.show(nativeFactory)
        val nCtrl = nativeContainer.transitionController
        var nativeFinished = 0
        nCtrl.onTransitionFinished = { nativeFinished++ }
        nCtrl.onStyleChanged(prevStyle, nextStyle)
        expect(nCtrl.usingNativeTransitionBackend).toBe(true)
        nativeFactory.createdContainers.last().fireAllNativeCompletions()
        expect(nativeFinished).toEqual(1)
        nCtrl.cancelAllTransitions(disposing = true)

        win.close()
        win2.close()
    }

    it("nativeTransitionReversalWithSynchronousCancelCallbackKeepsReplacementActive") {
        val syncReversalFactory = StyleCovFactory(
            enableNativeTransitions = true,
            cancelPreviousSynchronously = true
        )
        GenericUI.initialize(syncReversalFactory)
        val box = Container()
        val win = Window("SyncReversalWin").apply { setContent(box) }
        win.show(syncReversalFactory)

        val opacitySpecs = listOf(
            CssTransitionSpec(CssTransitionProperty.Property(CssProperty.OPACITY), CssLength.ms(200f), CssTimingFunction.EASE)
        )
        val visibleStyle = ComputedStyle(opacity = 1f, transitions = opacitySpecs)
        val hiddenStyle = ComputedStyle(opacity = 0f, transitions = opacitySpecs)

        var finishedCount = 0
        box.transitionController.onTransitionFinished = { finishedCount++ }
        box.transitionController.onStyleChanged(visibleStyle, hiddenStyle)
        expect(box.transitionController.hasActiveNativeTransition("opacity")).toBe(true)
        expect(finishedCount).toEqual(0)

        // Immediate reversal triggers previous onComplete synchronously while starting new transition
        box.transitionController.onStyleChanged(hiddenStyle, visibleStyle)
        expect(finishedCount).toEqual(0)
        expect(box.transitionController.hasActiveNativeTransition("opacity")).toBe(true)
        expect(box.transitionController.isTransitioning).toBe(true)

        // Completing replacement transition invokes onTransitionFinished cleanly once
        syncReversalFactory.createdContainers.last().fireAllNativeCompletions()
        expect(finishedCount).toEqual(1)
        expect(box.transitionController.isTransitioning).toBe(false)

        win.close()
    }
}
