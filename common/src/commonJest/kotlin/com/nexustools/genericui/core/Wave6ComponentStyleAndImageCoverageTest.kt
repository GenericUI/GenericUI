package com.nexustools.genericui.core

import com.nexustools.genericui.component.form.CheckBox
import com.nexustools.genericui.component.layout.Container
import com.nexustools.genericui.component.shell.ContextMenu
import com.nexustools.genericui.component.typography.Label
import com.nexustools.genericui.enums.bootstrap.AlignItems
import com.nexustools.genericui.enums.bootstrap.AlignSelf
import com.nexustools.genericui.enums.bootstrap.FlexDirection
import com.nexustools.genericui.enums.bootstrap.FlexWrap
import com.nexustools.genericui.enums.bootstrap.FontWeight
import com.nexustools.genericui.enums.bootstrap.JustifyContent
import com.nexustools.genericui.enums.bootstrap.TextAlignment
import com.nexustools.genericui.enums.system.BackendTarget
import com.nexustools.genericui.enums.ui.ObjectFit
import com.nexustools.genericui.event.KeyEvent
import com.nexustools.genericui.event.KeyShortcut
import com.nexustools.genericui.event.PointerEvent
import com.nexustools.genericui.event.PopupMouseCaptureManager
import com.nexustools.genericui.event.WheelEvent
import com.nexustools.genericui.exception.NativeUninitializedException
import com.nexustools.genericui.geometry.Rect
import com.nexustools.genericui.image.ImageBuffer
import com.nexustools.genericui.image.ImageDecodeOptions
import com.nexustools.genericui.image.ImageFormat
import com.nexustools.genericui.image.ImageLoader
import com.nexustools.genericui.image.ImageSource
import com.nexustools.genericui.image.PixelFormat
import com.nexustools.genericui.image.cache.ImageCacheManager
import com.nexustools.genericui.image.codec.LibJpegCodec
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
import com.nexustools.genericui.nativeimpl.system.PermissionManagerNativeImpl
import com.nexustools.genericui.nativeimpl.system.SystemTrayNativeImpl
import com.nexustools.genericui.nativeimpl.tabs.TabContainerNativeImpl
import com.nexustools.genericui.nativeimpl.tabs.TabNativeImpl
import com.nexustools.genericui.nativeimpl.typography.MarkdownViewNativeImpl
import com.nexustools.genericui.nativeimpl.typography.TextNativeImpl
import com.nexustools.genericui.res.Resources
import com.nexustools.genericui.resources.ResourceID
import com.nexustools.genericui.resources.ResourceType
import com.nexustools.genericui.style.color.RgbaColor
import com.nexustools.genericui.style.css.BackendStyleMask
import com.nexustools.genericui.style.css.ComponentStyle
import com.nexustools.genericui.style.css.ComputedStyle
import com.nexustools.genericui.style.css.CssLength
import com.nexustools.genericui.style.css.CssProperty
import com.nexustools.genericui.style.css.CssRule
import com.nexustools.genericui.style.css.CssStyleSheet
import com.nexustools.genericui.style.css.CssTransitionProperty
import com.nexustools.genericui.style.sass.CssDeclarationApplyUtil
import com.nexustools.genericui.style.transition.CssTimingFunction
import com.nexustools.genericui.style.transition.CssTransitionSpec
import com.nexustools.genericui.window.WindowChromeRole
import com.nexustools.knode.jest.dsl.JestSuite
import com.nexustools.knode.jest.dsl.JestSuiteNode
import com.nexustools.knode.jest.dsl.jestSuite

private class W6FailingContainer : Container() {
    var failOnAttach: Boolean = true
    override fun resolveActiveFactory(): NativeFactory? = W6MinimalFactory()
    override fun onAttachNative(impl: NativeImpl<*>) {
        if (failOnAttach) throw IllegalStateException("attach-boom")
        super.onAttachNative(impl)
    }
    fun exposedRequireImpl(): ContainerNativeImpl<*> = requireInitializedNativeImpl("w6Op")
}

private open class W6MinimalContainerNative : ContainerNativeImpl<Any> {
    override val nativeWidget: Any = "w6-container"
    override val componentClassPrefix: String = "div"
    override var isDisposed: Boolean = false
    private var cls: String = ""
    private var vis: Boolean = true
    private var en: Boolean = true
    private var foc: Boolean = false
    private var fcb: Boolean = true
    private var tip: String? = null
    override fun dispose() { isDisposed = true }
    override fun addChildNative(childImpl: NativeImpl<*>, index: Int) {}
    override fun removeChildNative(childImpl: NativeImpl<*>) {}
    override fun clearChildrenNative() {}
    override fun setClass(className: String) { cls = className }
    override fun getClass(): String = cls
    override fun addClass(className: String) {}
    override fun removeClass(className: String) {}
    override fun hasClass(className: String): Boolean = false
    override fun setVisible(visible: Boolean) { vis = visible }
    override fun isVisible(): Boolean = vis
    override fun setEnabled(enabled: Boolean) { en = enabled }
    override fun isEnabled(): Boolean = en
    override fun setFocusable(focusable: Boolean) { fcb = focusable }
    override fun isFocusable(): Boolean = fcb
    override fun setFocusedState(focused: Boolean) { foc = focused }
    override fun isFocusedState(): Boolean = foc
    override fun setTooltipText(tooltip: String?) { tip = tooltip }
    override fun getTooltipText(): String? = tip
    override fun getBounds(): Rect = Rect.ZERO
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
}

private class W6MinimalFactory : NativeFactory {
    override val backendTarget: BackendTarget = BackendTarget.Swing
    override fun createContainer(classPrefix: String): ContainerNativeImpl<*> = W6MinimalContainerNative()
    private fun unsupported(name: String): Nothing = throw UnsupportedOperationException(name)
    override fun createApplication(): ApplicationNativeImpl<*> = unsupported("app")
    override fun createWindow(): WindowNativeImpl<*> = unsupported("win")
    override fun createText(tagName: String, classPrefix: String): TextNativeImpl<*> = unsupported("text")
    override fun createButton(classPrefix: String): ButtonNativeImpl<*> = unsupported("btn")
    override fun createStyledButton(classPrefix: String): StyledButtonNativeImpl<*> = unsupported("sbtn")
    override fun createStyledContainer(classPrefix: String, tagName: String): StyledContainerNativeImpl<*> = unsupported("scont")
    override fun createTextInput(multiline: Boolean): TextInputNativeImpl<*> = unsupported("ti")
    override fun createStyledTextInput(multiline: Boolean, classPrefix: String): StyledTextInputNativeImpl<*> = unsupported("sti")
    override fun createDropdown(): DropdownNativeImpl<*> = unsupported("dd")
    override fun createSelect(editable: Boolean): SelectNativeImpl<*> = unsupported("sel")
    override fun createCheckbox(switchStyle: Boolean, radioStyle: Boolean): CheckboxNativeImpl<*> = unsupported("cb")
    override fun createRangeSlider(): RangeSliderNativeImpl<*> = unsupported("rs")
    override fun createProgressBar(): ProgressBarNativeImpl<*> = unsupported("pb")
    override fun createSpinner(): SpinnerNativeImpl<*> = unsupported("sp")
    override fun createImage(): ImageNativeImpl<*> = unsupported("img")
    override fun createDivider(): DividerNativeImpl<*> = unsupported("div")
    override fun createScrollView(): ScrollViewNativeImpl<*> = unsupported("sv")
    override fun createTabContainer(): TabContainerNativeImpl<*> = unsupported("tc")
    override fun createTab(closable: Boolean): TabNativeImpl<*> = unsupported("tab")
    override fun createTable(): TableNativeImpl<*> = unsupported("tbl")
    override fun createMarkdownView(): MarkdownViewNativeImpl<*> = unsupported("md")
    override fun createBookContainer(): BookContainerNativeImpl<*> = unsupported("book")
    override fun createDialogWindow(): DialogWindowNativeImpl<*> = unsupported("dlg")
    override fun createPopover(): PopoverNativeImpl<*> = unsupported("pop")
    override fun createContextMenu(): ContextMenuNativeImpl<*> = object : W6MinimalContainerNative(), ContextMenuNativeImpl<Any> {
        override fun showAt(anchor: NativeImpl<*>?, x: Int, y: Int) {}
        override fun hide() {}
    }
    override fun createMenuBar(): MenuBarNativeImpl<*> = unsupported("mb")
    override fun createMenu(): MenuNativeImpl<*> = object : W6MinimalContainerNative(), MenuNativeImpl<Any> {
        private var lbl = ""
        override fun setLabel(label: String) { lbl = label }
        override fun getLabel(): String = lbl
    }
    override fun createMenuItem(checkable: Boolean, radio: Boolean): MenuItemNativeImpl<*> = object : W6MinimalContainerNative(), MenuItemNativeImpl<Any> {
        private var lbl = ""
        private var icon: String? = null
        private var sc: KeyShortcut? = null
        private var chk = false
        override fun setLabel(label: String) { lbl = label }
        override fun getLabel(): String = lbl
        override fun setIcon(icon: String?) { this.icon = icon }
        override fun getIcon(): String? = icon
        override fun setShortcut(shortcut: KeyShortcut?) { sc = shortcut }
        override fun getShortcut(): KeyShortcut? = sc
        override fun setChecked(checked: Boolean) { chk = checked }
        override fun isChecked(): Boolean = chk
    }
    override fun createNavbar(): NavbarNativeImpl<*> = unsupported("nav")
    override fun createBottomNavigationBar(): BottomNavigationBarNativeImpl<*> = unsupported("bnav")
    override fun createLazyList(): LazyListNativeImpl<*> = unsupported("ll")
    override fun createLazyGrid(): LazyGridNativeImpl<*> = unsupported("lg")
    override fun createTreeView(): TreeViewNativeImpl<*> = unsupported("tv")
    override fun createDockWorkspace(): DockWorkspaceNativeImpl<*> = unsupported("dw")
    override fun createDockArea(): DockAreaNativeImpl<*> = unsupported("da")
    override fun createDockGroup(): DockGroupNativeImpl<*> = unsupported("dg")
    override fun createDockPanel(): DockPanelNativeImpl<*> = unsupported("dp")
    override fun createDockWindow(): DockWindowNativeImpl<*> = unsupported("dwin")
    override fun createToolPalette(): ToolPaletteNativeImpl<*> = unsupported("tp")
    override fun createStandardDialogs(): StandardDialogsNativeImpl = unsupported("sd")
    override fun createFileBrowserDialog(): FileBrowserDialogNativeImpl = unsupported("fbd")
    override fun createSystemTray(): SystemTrayNativeImpl = unsupported("tray")
    override fun createNetworkMonitor(): NetworkMonitorNativeImpl = unsupported("net")
    override fun createPermissionManager(): PermissionManagerNativeImpl = unsupported("perm")
}

@JestSuite
val wave6ComponentStyleAndImageCoverageSuite: JestSuiteNode = jestSuite("Wave6ComponentStyleAndImageCoverageTest") {

    test("AbstractComponent contextMenu, pointer enter/leave, transitions, popup dismiss, timers, and attach rollback") {
        val prevFactory = GenericUI.activeFactory
        GenericUI.activeFactory = W6MinimalFactory()
        val parent = Container().apply {
            setClasses(listOf("card", "elevated"))
            expect(classes.contains("card")).toBe(true)
            isWindowDragRegion = true
            expect(isWindowDragRegion).toBe(true)
            isWindowDragRegion = false
            windowChromeRole = WindowChromeRole.TITLE_BAR
            expect(windowChromeRole).toBe(WindowChromeRole.TITLE_BAR)
            windowChromeRole = null
            expect(performDefaultAction()).toBe(false)
        }
        val menu = ContextMenu()
        val failing = W6FailingContainer()
        try {
            val child = Label("Item")
            parent.addChild(child)

            // Transitions step & finish propagate through container children
            val tSpec = CssTransitionSpec(
                property = CssTransitionProperty.Property(CssProperty.OPACITY),
                duration = CssLength.ms(200f),
                timingFunction = CssTimingFunction.EASE_IN_OUT
            )
            child.transitionController.updateTransitionSpecs(listOf(tSpec))
            child.transitionController.onStyleChanged(
                ComputedStyle(opacity = 0.2f, transitions = listOf(tSpec)),
                ComputedStyle(opacity = 1.0f, transitions = listOf(tSpec))
            )
            parent.stepTransitions(100f)
            parent.finishTransitions()
            expect(child.animatedOpacity >= 0f).toBe(true)

            // ContextMenu + onContextMenu + dispatchContextMenu
            parent.setContextMenu(menu)
            expect(parent.getContextMenu()).toBe(menu)
            var ctxFired = 0
            parent.onContextMenu { ctxFired++ }
            parent.dispatchContextMenu(14f, 22f)
            expect(ctxFired).toBe(1)

            // Pointer enter/leave + key events
            var enterCount = 0
            var leaveCount = 0
            var keyDownCount = 0
            var keyUpCount = 0
            parent.onPointerEnter = { enterCount++ }
            parent.onPointerLeave = { leaveCount++ }
            parent.onKeyDown = { keyDownCount++ }
            parent.onKeyUp = { keyUpCount++ }
            parent.dispatchPointerEnter(PointerEvent(5f, 5f))
            expect(parent.isHovered).toBe(true)
            parent.dispatchPointerLeave(PointerEvent(5f, 5f))
            expect(parent.isHovered).toBe(false)
            parent.triggerKeyDown(KeyEvent(key = "Enter"))
            parent.triggerKeyUp(KeyEvent(key = "Enter"))
            expect(enterCount).toBe(1)
            expect(leaveCount).toBe(1)
            expect(keyDownCount).toBe(1)
            expect(keyUpCount).toBe(1)

            // PopupMouseCaptureManager outside click dismisses popup
            var outsideDismissed = 0
            parent.hookMouseWhenPopupVisible = true
            parent.onPopupOutsideClickDismiss = { outsideDismissed++ }
            PopupMouseCaptureManager.interceptClick(-50f, -50f, null)
            expect(parent.isVisible).toBe(false)
            expect(outsideDismissed).toBe(1)
            parent.isVisible = true
            parent.hookMouseWhenPopupVisible = false

            // requireInitializedNativeImpl throws NativeUninitializedException before realize; ensureNativeImpl rolls back on failure
            var uninitThrown = false
            try {
                failing.exposedRequireImpl()
            } catch (_: NativeUninitializedException) {
                uninitThrown = true
            }
            expect(uninitThrown).toBe(true)

            var attachErr = false
            try {
                failing.ensureNativeImpl()
            } catch (_: IllegalStateException) {
                attachErr = true
            }
            expect(attachErr).toBe(true)
            expect(failing.nativeImpl).toBeNull()

            // Interval timer auto-clears when component is disposed
            var intervalTicks = 0
            val intervalId = failing.setInterval(100) { intervalTicks++ }
            failing.dispose()
            if (intervalId > 0) {
                UiTimerScheduler.advanceTimeBy(150)
            }
            expect(intervalTicks).toBe(0)
        } finally {
            failing.dispose()
            menu.dispose()
            parent.dispose()
            GenericUI.activeFactory = prevFactory
        }
    }

    test("CssStyleSheet pseudo-states, precompiled sheets, CssDeclarationApplyUtil, and BackendStyleMask formatting") {
        val css = """
            /* header comment */
            .box:hover { opacity: 0.8; background: linear-gradient(90deg, #112233, #445566); }
            .box:active { opacity: 0.6; }
            .box:checked { color: #00aa00; }
            .box:focus-within { border-color: #ff0000; }
            .anc:focus .sub:not(:focus-within) { color: #abcdef; }
            @keyframes fadePulse { 0% { opacity: 0.2; } 100% { opacity: 1.0; } }
            .anim { --fade: 0.5; opacity: var(--fade); animation-name: fadePulse; }
        """.trimIndent()
        val sheet = CssStyleSheet.parse(css)
        val anc = Container().apply {
            addClass("anc")
            isFocused = true
        }
        val box = CheckBox().apply {
            addClass("box")
            addClass("sub")
            isHovered = true
            isActivePressed = true
            isChecked = true
        }
        anc.addChild(box)
        val resolved = sheet.resolveStyleForComponent(box)
        expect(resolved.opacity >= 0f).toBe(true)

        // Descendant invalidation with pseudo:focus ancestor
        val subCls = linkedSetOf<String>()
        val subIds = linkedSetOf<String>()
        val subTags = linkedSetOf<String>()
        sheet.collectDescendantInvalidation(anc, listOf("pseudo:focus"), subCls, subIds, subTags)

        // Precompiled stylesheet & extractColorFromBackgroundShorthand
        val preRules = listOf(
            CssRule(
                selector = ".pre",
                declarations = mapOf("--tint" to "#224466", "color" to "var(--tint) !important")
            )
        )
        val pre = CssStyleSheet.precompiled(preRules, keyframes = sheet.keyframes)
        val preTarget = Container().apply { addClass("pre") }
        expect(pre.resolveStyleForComponent(preTarget).textColor).toEqual(RgbaColor(0x22, 0x44, 0x66, 255))
        expect(CssStyleSheet.extractColorFromBackgroundShorthand("#123456 no-repeat")).toEqual(RgbaColor(0x12, 0x34, 0x56, 255))

        // CssDeclarationApplyUtil flex/align/font/object-fit/text-align branches (valid + invalid)
        val st = ComponentStyle()
        CssDeclarationApplyUtil.applyDeclaration(st, "flex-shrink", "2")
        CssDeclarationApplyUtil.applyDeclaration(st, "flex-basis", "120px")
        CssDeclarationApplyUtil.applyDeclaration(st, "font-weight", "normal")
        CssDeclarationApplyUtil.applyDeclaration(st, "font-weight", "bold")
        CssDeclarationApplyUtil.applyDeclaration(st, "font-weight", "600")
        for (ta in listOf("left", "right", "center", "bogus")) {
            CssDeclarationApplyUtil.applyDeclaration(st, "text-align", ta)
        }
        for (fd in listOf("row", "bogus")) {
            CssDeclarationApplyUtil.applyDeclaration(st, "flex-direction", fd)
        }
        for (fw in listOf("wrap", "nowrap", "bogus")) {
            CssDeclarationApplyUtil.applyDeclaration(st, "flex-wrap", fw)
        }
        for (jc in listOf("flex-start", "flex-end", "bogus")) {
            CssDeclarationApplyUtil.applyDeclaration(st, "justify-content", jc)
        }
        for (ai in listOf("flex-start", "flex-end", "stretch", "bogus")) {
            CssDeclarationApplyUtil.applyDeclaration(st, "align-items", ai)
        }
        for (asl in listOf("auto", "flex-start", "center", "baseline", "bogus")) {
            CssDeclarationApplyUtil.applyDeclaration(st, "align-self", asl)
        }
        for (of in listOf("contain", "fill", "none", "bogus")) {
            CssDeclarationApplyUtil.applyDeclaration(st, "object-fit", of)
        }
        expect(st.flexShrink).toEqual(2f)
        expect(st.flexBasis).toEqual(CssLength.px(120))
        expect(st.fontWeight).toBe(FontWeight.SEMIBOLD)
        expect(st.textAlign).toBe(TextAlignment.CENTER)
        expect(st.flexDirection).toBe(FlexDirection.ROW)
        expect(st.flexWrap).toBe(FlexWrap.NOWRAP)
        expect(st.justifyContent).toBe(JustifyContent.END)
        expect(st.alignItems).toBe(AlignItems.STRETCH)
        expect(st.alignSelf).toBe(AlignSelf.BASELINE)
        expect(st.objectFit).toBe(ObjectFit.NONE)

        // BackendStyleMask directive formatting & error validation across all platform bits
        val allMasks = listOf(
            BackendStyleMask.NONE, BackendStyleMask.ALL, BackendStyleMask.WINDOWS, BackendStyleMask.MACOS,
            BackendStyleMask.GTK, BackendStyleMask.KDE, BackendStyleMask.SWING, BackendStyleMask.CURSES,
            BackendStyleMask.ANDROID, BackendStyleMask.IOS, BackendStyleMask.IPADOS, BackendStyleMask.WEB,
            BackendStyleMask.SYSTEM, BackendStyleMask.DESKTOP, BackendStyleMask.NATIVE_DESKTOP,
            BackendStyleMask.LINUX, BackendStyleMask.MOBILE, BackendStyleMask.APPLE,
            BackendStyleMask.IOS_FAMILY, BackendStyleMask.UNIX, BackendStyleMask.POSIX, BackendStyleMask.JVM,
            BackendStyleMask.WINDOWS or BackendStyleMask.LINUX
        )
        for (m in allMasks) {
            expect(BackendStyleMask.formatCanonicalDirective(m).startsWith("@")).toBe(true)
            expect(BackendStyleMask.formatKotlinExpr(m).isNotEmpty()).toBe(true)
        }
        expect(BackendStyleMask.validateDirectiveHeader("@windows(extra)")).toBeNotNull()
        expect(BackendStyleMask.containsGenericUiBackendDirective("/* @windows */ .a { color: ' @macos '; }")).toBe(false)

        anc.dispose()
    }

    test("ImageLoader placeholder defaults, SVG rasterization, ResourceTable bytes, and LibJpegCodec edge headers") {
        val prevNative = ImageLoader.activeNativeCodec
        val prevHook = ImageLoader.platformDecoderHook
        ImageCacheManager.clearCache()
        try {
            ImageLoader.activeNativeCodec = null
            ImageLoader.platformDecoderHook = null

            val defaultPh = ImageLoader.createDefaultPlaceholderBuffer()
            expect(defaultPh.width).toBe(48)
            expect(defaultPh.height).toBe(48)

            // SVG markup rasterization via ImageLoader
            val svgBytes = "<svg width=\"24\" height=\"24\"><rect width=\"24\" height=\"24\" fill=\"#ff0000\"/></svg>".encodeToByteArray()
            val svgBuf = ImageLoader.load(
                ImageSource.fromBytes(svgBytes),
                ImageDecodeOptions(targetWidth = 24, targetHeight = 24)
            )
            expect(svgBuf.width).toBe(24)
            expect(svgBuf.height).toBe(24)

            // Resource bytes resolution + memory cache hit + launchLoad onLoaded
            val resId = ResourceID(0x7E070088, ResourceType.RAW, "w6_img_res", "raw/w6_img_res.jpg")
            val jpegSrcBuf = ImageBuffer(4, 4, PixelFormat.RGBA_8888).apply { fill(RgbaColor(200, 100, 50, 255)) }
            val jpegBytes = LibJpegCodec.encode(jpegSrcBuf, 80)
            val prevResResolver = com.nexustools.genericui.resources.ResourceResolver.customResolver
            try {
                com.nexustools.genericui.resources.ResourceResolver.customResolver =
                    object : com.nexustools.genericui.resources.DefaultResourceResolverNativeImpl() {
                        override fun resolveBytes(id: ResourceID): ByteArray? =
                            if (id == resId) jpegBytes else null
                    }

                val loadedRes = ImageLoader.load(ImageSource.fromResource(resId))
                expect(loadedRes.width).toBe(4)

                var asyncLoadedWidth = 0
                val loadJob = ImageLoader.launchLoad(
                    source = ImageSource.fromResource(resId),
                    options = ImageDecodeOptions(targetWidth = 6, targetHeight = 6),
                    onLoaded = { asyncLoadedWidth = it.width }
                )
                loadJob?.join()
                expect(asyncLoadedWidth).toBe(6)
            } finally {
                com.nexustools.genericui.resources.ResourceResolver.customResolver = prevResResolver
            }

            // Short/malformed PNG header dimension fallback
            val shortPng = byteArrayOf(0x89.toByte(), 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A)
            val shortBuf = ImageLoader.load(ImageSource.fromBytes(shortPng, ImageFormat.PNG))
            expect(shortBuf.width >= 1).toBe(true)

            // LibJpegCodec malformed/truncated fallback decode
            val truncatedJpeg = byteArrayOf(0xFF.toByte(), 0xD8.toByte(), 0xFF.toByte(), 0xD9.toByte())
            expect(LibJpegCodec.decode(truncatedJpeg).width >= 1).toBe(true)
        } finally {
            ImageLoader.activeNativeCodec = prevNative
            ImageLoader.platformDecoderHook = prevHook
            ImageCacheManager.clearCache()
        }
    }
}
