package com.nexustools.genericui.component.fragment.helper

import com.nexustools.genericui.component.fragment.Fragment
import com.nexustools.genericui.component.layout.Container
import com.nexustools.genericui.component.shell.Window
import com.nexustools.genericui.component.typography.Label
import com.nexustools.genericui.core.GenericUI
import com.nexustools.genericui.core.NativeFactory
import com.nexustools.genericui.core.UiTimerScheduler
import com.nexustools.genericui.enums.bootstrap.BootstrapType
import com.nexustools.genericui.enums.css.CssPointerEvents
import com.nexustools.genericui.enums.fragment.FragmentState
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
import com.nexustools.genericui.nativeimpl.system.PermissionManagerNativeImpl
import com.nexustools.genericui.nativeimpl.system.SystemTrayNativeImpl
import com.nexustools.genericui.nativeimpl.tabs.TabContainerNativeImpl
import com.nexustools.genericui.nativeimpl.tabs.TabNativeImpl
import com.nexustools.genericui.nativeimpl.typography.MarkdownViewNativeImpl
import com.nexustools.genericui.nativeimpl.typography.TextNativeImpl
import com.nexustools.genericui.style.color.RgbaColor
import com.nexustools.genericui.style.css.CssLength
import com.nexustools.genericui.style.css.CssStyleSheet
import com.nexustools.genericui.style.css.CssTransform
import com.nexustools.genericui.style.css.CssTransformOp
import com.nexustools.genericui.style.css.px
import com.nexustools.knode.jest.dsl.JestSuite
import com.nexustools.knode.jest.dsl.JestSuiteNode
import com.nexustools.knode.jest.dsl.jestSuite

private class StepAlertCapturingFactory(
    val alertedMessages: MutableList<String> = mutableListOf()
) : NativeFactory {
    override val backendTarget: BackendTarget = BackendTarget.Swing
    private fun unsupported(): Nothing = throw UnsupportedOperationException("Not needed for headless step validation test")

    override fun createApplication(): ApplicationNativeImpl<*> = unsupported()
    override fun createWindow(): WindowNativeImpl<*> = unsupported()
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
    override fun createContainer(classPrefix: String): ContainerNativeImpl<*> = unsupported()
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
    override fun createStandardDialogs(): StandardDialogsNativeImpl = object : StandardDialogsNativeImpl {
        override var isDisposed: Boolean = false
        override fun dispose() { isDisposed = true }
        override fun showAlert(
            owner: WindowNativeImpl<*>?,
            title: String,
            message: String,
            type: BootstrapType,
            okButtonText: String,
            onDismissed: () -> Unit
        ) {
            alertedMessages.add(message)
            onDismissed()
        }
        override fun showConfirm(owner: WindowNativeImpl<*>?, title: String, message: String, confirmText: String, cancelText: String, type: BootstrapType, onResult: (Boolean) -> Unit) = onResult(false)
        override fun showPrompt(owner: WindowNativeImpl<*>?, title: String, message: String, defaultValue: String, placeholder: String, confirmText: String, cancelText: String, onResult: (String?) -> Unit) = onResult(null)
        override fun showChoice(owner: WindowNativeImpl<*>?, title: String, message: String, options: List<String>, selectedIndex: Int, onResult: (Int?) -> Unit) = onResult(null)
        override fun showColorChooser(owner: WindowNativeImpl<*>?, title: String, initialColor: RgbaColor, onResult: (RgbaColor?) -> Unit) = onResult(null)
    }
    override fun createLazyList(): LazyListNativeImpl<*> = unsupported()
    override fun createLazyGrid(): LazyGridNativeImpl<*> = unsupported()
    override fun createTreeView(): TreeViewNativeImpl<*> = unsupported()
    override fun createPermissionManager(): PermissionManagerNativeImpl = unsupported()
    override fun createSystemTray(): SystemTrayNativeImpl = unsupported()
    override fun createNetworkMonitor(): NetworkMonitorNativeImpl = unsupported()
}

private class TestPage(
    title: String = "TestPage",
    private val buildAction: (TestPage, List<Any?>) -> Unit = { page, _ -> page.addChild(Label("Content")) },
    private val controllerAction: (TestPage, List<Any?>) -> Unit = { _, _ -> }
) : PageFragment(title) {
    val resizeSizes = mutableListOf<Pair<Int, Int>>()

    override fun buildPageView(args: List<Any?>) {
        buildAction(this, args)
    }

    override fun onPageController(args: List<Any?>) {
        controllerAction(this, args)
    }

    override fun onResize(viewportWidth: Int, viewportHeight: Int) {
        resizeSizes.add(viewportWidth to viewportHeight)
    }
}

private class TestCenteredMenuPage(
    title: String = "Menu",
    maxViewportRatio: Float = 0.8f
) : CenteredMenuPageFragment(title, maxViewportRatio) {
    override fun menuClass(): String = "main-menu"
    override fun buildMenuView(menu: Container, args: List<Any?>) {
        menu.addChild(Label("Menu Item"))
    }
}

private class TestStepPage(
    stepNames: List<String>,
    ordinal: Int,
    private val validationError: String? = null
) : ValidatedStepPageFragment(stepNames, ordinal, "Setup") {
    var stepControllerCalls = 0

    override fun buildStepView(content: Container, args: List<Any?>) {
        content.addChild(Label("Step $currentStepOrdinal"))
    }

    override fun onStepController(args: List<Any?>) {
        stepControllerCalls++
    }

    override fun validateStep(stepData: Any?, args: List<Any?>, response: (String?) -> Unit) {
        response(validationError)
    }
}

@JestSuite
val fragmentTransitionAndPageHostSuite: JestSuiteNode = jestSuite("FragmentTransitionAndPageHostTest") {

    it("drivesFragmentTransitionControllerTimersReEntryAndImmediateCompletion") {
        UiTimerScheduler.clearAllTimers()
        try {
            val stage = Container()
            val controller = FragmentTransitionController(stage)
            val fragA = Fragment()
            val fragB = Fragment()
            val fragC = Fragment()
            val finalized = mutableListOf<Pair<Fragment, Boolean>>()
            val activated = mutableListOf<Fragment>()
            val styled = mutableListOf<Fragment>()

            // 1. Immediate (None) transition
            controller.runTransition(
                outgoing = null,
                incoming = fragA,
                spec = FragmentTransitionSpec.None,
                destroyOutgoing = true,
                mountIncoming = { if (!stage.children.contains(it)) stage.addChild(it) },
                finalizeOutgoing = { f, d -> finalized.add(f to d) },
                applyStylesTo = { styled.add(it) },
                onIncomingActivated = { activated.add(it) }
            )
            expect(controller.isTransitioning).toBe(false)
            expect(activated).toEqual(listOf(fragA))
            expect(fragA.style.pointerEvents).toEqual(CssPointerEvents.AUTO)

            // 2. Animated transition with delayed enter activation and delayed exit cleanup
            val animatedSpec = FragmentTransitionSpec(
                preset = FragmentTransitionPreset.CROSSFADE,
                durationMs = 200,
                activationDelayMs = 50,
                keepOutgoingMountedDuringExit = true
            )
            controller.runTransition(
                outgoing = fragA,
                incoming = fragB,
                spec = animatedSpec,
                destroyOutgoing = true,
                mountIncoming = { if (!stage.children.contains(it)) stage.addChild(it) },
                finalizeOutgoing = { f, d -> finalized.add(f to d) },
                applyStylesTo = { styled.add(it) },
                onIncomingActivated = { activated.add(it) }
            )
            expect(controller.isTransitioning).toBe(true)
            expect(controller.exitingFragments).toEqual(listOf(fragA))
            expect(fragA.hasClass("destroyed")).toBe(true)
            expect(fragB.hasClass("created")).toBe(true)

            // Advance 60ms: incoming enter activates, outgoing exit still pending (due at 200ms)
            UiTimerScheduler.advanceTimeBy(60)
            expect(activated).toEqual(listOf(fragA, fragB))
            expect(fragB.hasClass("created")).toBe(false)
            expect(controller.exitingFragments).toEqual(listOf(fragA))

            // Re-entering fragA while it is exiting cancels its exit timer and removes "destroyed"
            controller.runTransition(
                outgoing = fragB,
                incoming = fragA,
                spec = animatedSpec,
                destroyOutgoing = false,
                mountIncoming = { if (!stage.children.contains(it)) stage.addChild(it) },
                finalizeOutgoing = { f, d -> finalized.add(f to d) },
                applyStylesTo = { styled.add(it) },
                onIncomingActivated = { activated.add(it) }
            )
            expect(fragA.hasClass("destroyed")).toBe(false)
            expect(controller.exitingFragments).toEqual(listOf(fragB))

            // Superseding pending enter activation with fragC and completing immediately
            var customExitCalled = false
            val hookedSpec = FragmentTransitionSpec(
                preset = FragmentTransitionPreset.SLIDE_HORIZONTAL,
                durationMs = 150,
                activationDelayMs = 40,
                onExitBegin = { _, _ -> customExitCalled = true },
                onExitComplete = { _ -> },
                onEnterBegin = { f, _ -> f.addClass("custom-enter") },
                onEnterActivate = { f, _ -> f.removeClass("custom-enter") }
            )
            controller.runTransition(
                outgoing = fragA,
                incoming = fragC,
                spec = hookedSpec,
                destroyOutgoing = true,
                mountIncoming = { if (!stage.children.contains(it)) stage.addChild(it) },
                finalizeOutgoing = { f, d -> finalized.add(f to d) },
                applyStylesTo = { styled.add(it) },
                onIncomingActivated = { activated.add(it) }
            )
            expect(customExitCalled).toBe(true)
            controller.dispose()
            expect(controller.isTransitioning).toBe(false)
            expect(controller.exitingFragments.isEmpty()).toBe(true)
            expect(finalized.any { it.first === fragB && !it.second }).toBe(true)
            expect(finalized.any { it.first === fragA && it.second }).toBe(true)
        } finally {
            UiTimerScheduler.clearAllTimers()
        }
    }

    it("managesPageHostContainerNavigationLoaderTitleAndViewport") {
        GenericUI.resetForTests()
        val window = Window("Initial")
        val host = PageHostContainer(
            appTitle = "MyApp",
            transitionDurationMs = 300,
            themeStyleSheet = CssStyleSheet.parse(".page { opacity: 1; }")
        )
        host.ownerWindow = window

        val scheduled = mutableListOf<Pair<Int, () -> Unit>>()
        host.delayedCallbackScheduler = { delayMs, action ->
            scheduled.add(delayMs to action)
        }

        val page1 = TestPage(title = "Home")
        host.navigateToPage(page1, "arg1", 42)
        expect(host.currentPage === page1).toBe(true)
        expect(host.activePage === page1).toBe(true)
        expect(host.pageHistory.size).toEqual(1)
        expect(window.getTitle()).toEqual("MyApp - Home")
        expect(page1.pageArgs).toEqual(listOf("arg1", 42))
        expect(page1.hasClass("created")).toBe(true)

        // Fire incoming activation callback (50ms)
        expect(scheduled.size).toEqual(1)
        expect(scheduled[0].first).toEqual(50)
        scheduled.removeAt(0).second.invoke()
        expect(page1.hasClass("created")).toBe(false)
        expect(page1.resizeSizes).toEqual(listOf(1280 to 720))

        // Loading state synchronizes global loader visibility
        page1.beginLoading()
        expect(host.isAnyPageLoading).toBe(true)
        expect(host.loaderContainer.isVisible).toBe(true)
        page1.endLoading()
        expect(host.isAnyPageLoading).toBe(false)
        expect(host.loaderContainer.isVisible).toBe(false)

        // Navigating to page2 (blank title -> appTitle only) schedules outgoing destroy (300ms) + enter (50ms)
        val page2 = TestPage(title = "")
        host.navigateToPage(page2)
        expect(window.getTitle()).toEqual("MyApp")
        expect(scheduled.size).toEqual(2)
        scheduled.removeAt(0).second.invoke() // destroy page1
        expect(page1.state).toEqual(FragmentState.DESTROYED)
        scheduled.removeAt(0).second.invoke() // activate page2
        expect(host.currentPage === page2).toBe(true)

        // updateViewportSize clamps to >= 1 and resizes active page
        host.updateViewportSize(0, -10)
        expect(host.viewportWidthPx).toEqual(1)
        expect(host.viewportHeightPx).toEqual(1)
        host.updateViewportSize(1024, 600)
        expect(page2.resizeSizes.last()).toEqual(1024 to 600)

        window.close()
    }

    it("scalesCenteredMenuPageFragmentAndValidatesStepsInValidatedStepPageFragment") {
        val menuPage = TestCenteredMenuPage(maxViewportRatio = 0.8f)
        menuPage.performCreate(null)
        expect(menuPage.menuContainer.hasClass("main-menu")).toBe(true)
        menuPage.menuContainer.style.width = 400.px
        menuPage.menuContainer.style.height = 200.px

        // Viewport much larger than menu -> proportional scale
        menuPage.onResize(1600, 1000)
        // scaleW = 1600/400 = 4, scaleH = 1000/200 = 5 -> min = 4 * 0.8 = 3.2
        expect(menuPage.currentScale).toEqual(3.2f)
        expect(menuPage.menuContainer.style.transform).toEqual(
            CssTransform.of(
                CssTransformOp.Translate(CssLength.percent(-50f), CssLength.percent(-50f)),
                CssTransformOp.Scale(3.2f, 3.2f)
            )
        )

        // Small viewport resets scale to 1.0
        menuPage.onResize(320, 200)
        expect(menuPage.currentScale).toEqual(1.0f)

        // Loading collapses scale
        menuPage.beginLoading()
        expect(menuPage.menuContainer.hasClass("loading")).toBe(true)
        expect(menuPage.menuContainer.style.transform).toEqual(
            CssTransform.of(
                CssTransformOp.Translate(CssLength.percent(-50f), CssLength.percent(-50f)),
                CssTransformOp.Scale(0f, 0f)
            )
        )
        menuPage.endLoading()
        expect(menuPage.menuContainer.hasClass("loading")).toBe(false)

        // Transitions
        menuPage.onBeginEnterTransition(250)
        expect(menuPage.hasClass("created")).toBe(true)
        menuPage.onActivateEnterTransition(250)
        expect(menuPage.hasClass("created")).toBe(false)
        menuPage.onBeginExitTransition(250)
        expect(menuPage.hasClass("destroyed")).toBe(true)

        // ValidatedStepPageFragment: step validation, rewind, and base64 round-trip
        val alertFactory = StepAlertCapturingFactory()
        GenericUI.initialize(alertFactory)
        try {
            val names = listOf("Step 1", "Step 2", "Step 3")
            val host = PageHostContainer(transitionDurationMs = 0)
            val step0Pass = TestStepPage(names, 0, validationError = null)
            val step2 = TestStepPage(names, 2).apply {
                stepPageFactory = { idx ->
                    when (idx) {
                        0 -> step0Pass
                        1 -> TestStepPage(names, 1, validationError = "Missing field")
                        else -> null
                    }
                }
            }
            host.navigateToPage(step2, "v0", "v1")
            // Prior step 1 failed validation -> alerts error and automatically rewinds to step 1!
            expect(alertFactory.alertedMessages).toEqual(listOf("Missing field"))
            expect(step2.stepControllerCalls).toEqual(0)
            expect(host.currentPage === step2).toBe(false)
            expect((host.currentPage as ValidatedStepPageFragment).currentStepOrdinal).toEqual(1)

            // When all prior steps pass, onStepController runs
            val step1Valid = TestStepPage(names, 1).apply {
                stepPageFactory = { idx -> if (idx == 0) TestStepPage(names, 0, validationError = null) else null }
            }
            host.navigateToPage(step1Valid, "v0")
            expect(step1Valid.stepControllerCalls).toEqual(1)
            expect(step1Valid.stepBar.children.size).toEqual(3)

            val encoded = step1Valid.encodeStepStateBase64("hello=world&n=1")
            expect(step1Valid.decodeStepStateBase64("  $encoded \n")).toEqual("hello=world&n=1")
        } finally {
            GenericUI.resetForTests()
        }
    }
}
