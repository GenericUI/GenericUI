package com.nexustools.genericui.component.dialog

import com.nexustools.genericui.component.action.Button
import com.nexustools.genericui.component.layout.Container
import com.nexustools.genericui.component.layout.Spacer
import com.nexustools.genericui.component.overlay.Modal
import com.nexustools.genericui.component.shell.Window
import com.nexustools.genericui.core.GenericUI
import com.nexustools.genericui.core.NativeFactory
import com.nexustools.genericui.core.NativeImpl
import com.nexustools.genericui.enums.bootstrap.AlignItems
import com.nexustools.genericui.enums.bootstrap.AlignSelf
import com.nexustools.genericui.enums.bootstrap.BootstrapSize
import com.nexustools.genericui.enums.bootstrap.BootstrapType
import com.nexustools.genericui.enums.bootstrap.BorderRadiusStyle
import com.nexustools.genericui.enums.bootstrap.DisplayMode
import com.nexustools.genericui.enums.bootstrap.FlexDirection
import com.nexustools.genericui.enums.bootstrap.FlexWrap
import com.nexustools.genericui.enums.bootstrap.FontWeight
import com.nexustools.genericui.enums.bootstrap.JustifyContent
import com.nexustools.genericui.enums.bootstrap.OverflowBehavior
import com.nexustools.genericui.enums.bootstrap.PositionMode
import com.nexustools.genericui.enums.bootstrap.ShadowElevation
import com.nexustools.genericui.enums.bootstrap.SpacingScale
import com.nexustools.genericui.enums.bootstrap.TextAlignment
import com.nexustools.genericui.enums.bootstrap.TextOverflow
import com.nexustools.genericui.enums.bootstrap.TextTransform
import com.nexustools.genericui.enums.dialog.DialogPresentationStyle
import com.nexustools.genericui.enums.system.BackendTarget
import com.nexustools.genericui.enums.window.DisplayCutoutMode
import com.nexustools.genericui.enums.window.WindowState
import com.nexustools.genericui.event.KeyEvent
import com.nexustools.genericui.event.PointerEvent
import com.nexustools.genericui.event.WheelEvent
import com.nexustools.genericui.geometry.EdgeInsets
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
import com.nexustools.genericui.nativeimpl.system.NetworkMonitorNativeImpl
import com.nexustools.genericui.nativeimpl.system.PermissionManagerNativeImpl
import com.nexustools.genericui.nativeimpl.system.SystemTrayNativeImpl
import com.nexustools.genericui.nativeimpl.tabs.TabContainerNativeImpl
import com.nexustools.genericui.nativeimpl.tabs.TabNativeImpl
import com.nexustools.genericui.nativeimpl.typography.MarkdownViewNativeImpl
import com.nexustools.genericui.nativeimpl.typography.TextNativeImpl
import com.nexustools.genericui.style.css.ComputedStyle
import com.nexustools.genericui.threading.DefaultUiThreadDispatcherNativeImpl
import com.nexustools.genericui.threading.GenericUiThreading
import com.nexustools.genericui.window.TitleBar
import com.nexustools.genericui.window.WindowConfiguration
import com.nexustools.knode.jest.dsl.JestSuite
import com.nexustools.knode.jest.dsl.JestSuiteNode
import com.nexustools.knode.jest.dsl.jestSuite

private open class StubNativeImpl(val tag: String) : NativeImpl<Any> {
    override val nativeWidget: Any = tag
    override val componentClassPrefix: String = tag
    override var isDisposed: Boolean = false
    private var className: String = ""
    private var type: BootstrapType? = null
    private var outline: Boolean = false
    private var size: BootstrapSize? = null
    private var bgType: BootstrapType? = null
    private var textColorType: BootstrapType? = null
    private var borderType: BootstrapType? = null
    private var textAlign: TextAlignment? = null
    private var fontWeight: FontWeight? = null
    private var textTransform: TextTransform? = null
    private var textOverflow: TextOverflow? = null
    private var borderRadius: BorderRadiusStyle? = null
    private var shadow: ShadowElevation? = null
    private var display: DisplayMode? = null
    private var flexDir: FlexDirection? = null
    private var flexWrap: FlexWrap? = null
    private var justify: JustifyContent? = null
    private var alignItems: AlignItems? = null
    private var alignSelf: AlignSelf? = null
    private var overflow: OverflowBehavior? = null
    private var position: PositionMode? = null
    private var marginAll: SpacingScale? = null
    private var paddingAll: SpacingScale? = null
    private var visible: Boolean = true
    private var enabled: Boolean = true
    private var opacity: Float = 1f
    private var tooltip: String? = null
    val attributes: MutableMap<String, String> = linkedMapOf()

    override fun dispose() { isDisposed = true }
    override fun setClass(className: String) { this.className = className }
    override fun getClass(): String = className
    override fun addClass(className: String) {}
    override fun removeClass(className: String) {}
    override fun hasClass(className: String): Boolean = false
    override fun setVisible(visible: Boolean) { this.visible = visible }
    override fun isVisible(): Boolean = visible
    override fun setEnabled(enabled: Boolean) { this.enabled = enabled }
    override fun isEnabled(): Boolean = enabled
    override fun setTooltipText(tooltip: String?) { this.tooltip = tooltip }
    override fun getTooltipText(): String? = tooltip
    override fun setAttribute(name: String, value: String?) {
        if (value == null) {
            attributes.remove(name)
        } else {
            attributes[name] = value
        }
    }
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
private class FakeContainerNativeImpl(prefix: String) : StubNativeImpl(prefix), ContainerNativeImpl<Any> {
    val addedChildren: MutableList<NativeImpl<*>> = mutableListOf()
    override fun addChildNative(childImpl: NativeImpl<*>, index: Int) {
        addedChildren.add(index.coerceIn(0, addedChildren.size), childImpl)
    }
    override fun removeChildNative(childImpl: NativeImpl<*>) {
        addedChildren.removeAll { it === childImpl }
    }
    override fun clearChildrenNative() {
        addedChildren.clear()
    }
}
private class FakeWindowNativeImpl : StubNativeImpl("window"), WindowNativeImpl<Any> {
    val addedChildren: MutableList<NativeImpl<*>> = mutableListOf()
    private var title: String = ""
    private var windowSize: Size = Size(1280, 800)
    private var windowState: WindowState = WindowState.NORMAL
    private var fullscreen: Boolean = false
    override val supportsCustomTitleBar: Boolean = false
    override val supportsEmbeddedMenuBarInTitleBar: Boolean = false
    override val supportsMultiWindow: Boolean = true
    override fun addChildNative(childImpl: NativeImpl<*>, index: Int) {
        addedChildren.add(index.coerceIn(0, addedChildren.size), childImpl)
    }
    override fun removeChildNative(childImpl: NativeImpl<*>) {
        addedChildren.removeAll { it === childImpl }
    }
    override fun clearChildrenNative() {
        addedChildren.clear()
    }
    override fun setTitle(title: String) { this.title = title }
    override fun getTitle(): String = title
    override fun setWindowSize(size: Size) { windowSize = size }
    override fun getWindowSize(): Size = windowSize
    override fun setWindowState(state: WindowState) { windowState = state }
    override fun getWindowState(): WindowState = windowState
    override fun setFullscreen(fullscreen: Boolean, cutoutMode: DisplayCutoutMode) { this.fullscreen = fullscreen }
    override fun isFullscreen(): Boolean = fullscreen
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
private class FakeButtonNativeImpl(prefix: String) : StubNativeImpl(prefix), ButtonNativeImpl<Any> {
    private var text: String = ""
    private var icon: String? = null
    override fun setText(text: String) { this.text = text }
    override fun getText(): String = text
    override fun setIcon(icon: String?) { this.icon = icon }
    override fun getIcon(): String? = icon
}
private class FakeDialogWindowNativeImpl : StubNativeImpl("dialog"), DialogWindowNativeImpl<Any> {
    val addedChildren: MutableList<NativeImpl<*>> = mutableListOf()
    var shownWithOwner: WindowNativeImpl<*>? = null
    var closableValue: Boolean? = null
    var dismissOnBackdropClickValue: Boolean? = null
    private var title: String = ""
    private var presentationStyle: DialogPresentationStyle = DialogPresentationStyle.MODAL_CENTERED
    private var onClosed: (() -> Unit)? = null
    override fun addChildNative(childImpl: NativeImpl<*>, index: Int) {
        addedChildren.add(index.coerceIn(0, addedChildren.size), childImpl)
    }
    override fun removeChildNative(childImpl: NativeImpl<*>) {
        addedChildren.removeAll { it === childImpl }
    }
    override fun clearChildrenNative() {
        addedChildren.clear()
    }
    override fun setTitle(title: String) { this.title = title }
    override fun getTitle(): String = title
    override fun setPresentationStyle(style: DialogPresentationStyle) { presentationStyle = style }
    override fun getPresentationStyle(): DialogPresentationStyle = presentationStyle
    override fun setModal(modal: Boolean) {}
    override fun setFullscreen(fullscreen: Boolean) {}
    override fun setClosable(closable: Boolean) { closableValue = closable }
    override fun setDismissOnBackdropClick(dismissOnBackdropClick: Boolean) { dismissOnBackdropClickValue = dismissOnBackdropClick }
    override fun showDialog(ownerWindow: WindowNativeImpl<*>?) { shownWithOwner = ownerWindow }
    override fun closeDialog() { onClosed?.invoke() }
    override fun setOnDialogClosed(listener: (() -> Unit)?) { onClosed = listener }
}
private class FakeDialogTestFactory : NativeFactory {
    private fun unsupported(): Nothing = throw UnsupportedOperationException("Unused in OptionsDialogAndModalFooterTest")
    override val backendTarget: BackendTarget = BackendTarget.Swing
    override fun createApplication(): ApplicationNativeImpl<*> = unsupported()
    override fun createWindow(): WindowNativeImpl<*> = FakeWindowNativeImpl()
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
    override fun createContainer(classPrefix: String): ContainerNativeImpl<*> = FakeContainerNativeImpl(classPrefix)
    override fun createStyledContainer(classPrefix: String, tagName: String): StyledContainerNativeImpl<*> = unsupported()
    override fun createStyledComponent(
        classPrefix: String,
        tagName: String
    ): com.nexustools.genericui.nativeimpl.surface.StyledComponentNativeImpl<*> = unsupported()
    override fun createBookContainer(): BookContainerNativeImpl<*> = unsupported()
    override fun createScrollView(): ScrollViewNativeImpl<*> = unsupported()
    override fun createDivider(): DividerNativeImpl<*> = unsupported()
    override fun createText(tagName: String, classPrefix: String): TextNativeImpl<*> = unsupported()
    override fun createMarkdownView(): MarkdownViewNativeImpl<*> = unsupported()
    override fun createImage(): ImageNativeImpl<*> = unsupported()
    override fun createTable(): TableNativeImpl<*> = unsupported()
    override fun createButton(classPrefix: String): ButtonNativeImpl<*> = FakeButtonNativeImpl(classPrefix)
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
    override fun createDialogWindow(): DialogWindowNativeImpl<*> = FakeDialogWindowNativeImpl()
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
val optionsDialogAndModalFooterSuite: JestSuiteNode = jestSuite("OptionsDialogAndModalFooterTest") {

    it("testDialogWindowAndModalFooterButtonBar") {

        val prevFactory = GenericUI.activeFactory
        try {
            GenericUI.initialize(FakeDialogTestFactory())
            val modal = Modal(title = "Codec Diagnostics")
            expect(modal.buttonBar.isVisible).toBe(false)
            expect(modal.buttonBar.getClasses().contains("modal-footer")).toBe(true)

            val leftBtn1 = modal.addLeftButton("Refresh", type = BootstrapType.SECONDARY) {}
            val leftBtn2 = modal.addLeftButton("Export", type = BootstrapType.INFO) {}
            expect(modal.buttonBar.isVisible).toBe(true)
            expect(modal.children.contains(modal.buttonBar)).toBe(true)

            // Verify 8px horizontal spacer is automatically inserted between multiple left buttons
            expect(modal.leftButtonBarGroup.children.size).toEqual(3)
            expect(modal.leftButtonBarGroup.children[0]).toEqual(leftBtn1)
            val leftSpacer = modal.leftButtonBarGroup.children[1] as? Spacer
            expect(leftSpacer != null && !leftSpacer.isFill && leftSpacer.spacerWidthPx == 8).toBe(true)
            expect(modal.leftButtonBarGroup.children[2]).toEqual(leftBtn2)

            var closeCallbackInvoked = false
            val cancelBtn = modal.addRightButton("Cancel", type = BootstrapType.SECONDARY) {}
            val closeBtn = modal.addCloseButton("Close") { closeCallbackInvoked = true }

            // Verify 8px horizontal spacer is automatically inserted between multiple right buttons
            expect(modal.rightButtonBarGroup.children.size).toEqual(3)
            expect(modal.rightButtonBarGroup.children[0]).toEqual(cancelBtn)
            val rightSpacer = modal.rightButtonBarGroup.children[1] as? Spacer
            expect(rightSpacer != null && !rightSpacer.isFill && rightSpacer.spacerWidthPx == 8).toBe(true)
            expect(modal.rightButtonBarGroup.children[2]).toEqual(closeBtn)

            // Verify fill spacer separates leftButtonBarGroup and rightButtonBarGroup
            expect(modal.buttonBar.children.size).toEqual(3)
            expect(modal.buttonBar.children[0]).toEqual(modal.leftButtonBarGroup)
            val middleFillSpacer = modal.buttonBar.children[1] as? Spacer
            expect(middleFillSpacer != null && middleFillSpacer.isFill).toBe(true)
            expect(modal.buttonBar.children[2]).toEqual(modal.rightButtonBarGroup)

            modal.open()
            expect(modal.isWindowShown).toBe(true)
            closeBtn.onClick?.invoke()
            expect(closeCallbackInvoked).toBe(true)
            expect(modal.isWindowShown).toBe(false)

            modal.clearButtons()
            expect(modal.buttonBar.isVisible).toBe(false)
            expect(modal.leftButtonBarGroup.children.isEmpty()).toBe(true)
            expect(modal.rightButtonBarGroup.children.isEmpty()).toBe(true)
        } finally {
            GenericUI.resetForTests()
            GenericUI.activeFactory = prevFactory
        }

    }


    it("testOptionsDialogSingleTitleSpacedButtonsAndFooterCancel") {

        val prevFactory = GenericUI.activeFactory
        try {
            GenericUI.initialize(FakeDialogTestFactory())
            var selectedOptionId: String? = null
            val dialog = OptionsDialog(
                title = "Show Options",
                options = listOf(
                    OptionDialogItem(
                        text = "Play Next Episode",
                        type = BootstrapType.SUCCESS,
                        onClick = { selectedOptionId = "play_next" }
                    ),
                    OptionDialogItem(
                        text = "Browse Seasons & Episodes",
                        type = BootstrapType.PRIMARY,
                        onClick = { selectedOptionId = "browse_seasons" }
                    ),
                    OptionDialogItem(
                        text = "Disable Show",
                        type = BootstrapType.DANGER,
                        onClick = { selectedOptionId = "disable_show" }
                    )
                ),
                defaultBottomButtonText = "Cancel"
            )

            expect(dialog.title).toEqual("Show Options")

            // Verify body contains bodyStack (no duplicate Heading) and footer buttonBar
            expect(dialog.children.size).toEqual(2)
            expect(dialog.children[0]).toEqual(dialog.bodyStack)
            expect(dialog.children[1]).toEqual(dialog.buttonBar)

            // 3 option buttons + 2 vertical 8px spacers between them = 5 children in optionsStack
            expect(dialog.optionsStack.children.size).toEqual(5)
            val firstButton = dialog.optionsStack.children[0] as Button
            val firstSpacer = dialog.optionsStack.children[1] as Spacer
            val secondButton = dialog.optionsStack.children[2] as Button
            val secondSpacer = dialog.optionsStack.children[3] as Spacer
            val thirdButton = dialog.optionsStack.children[4] as Button

            expect(firstButton.text).toEqual("Play Next Episode")
            expect(firstButton.type).toEqual(BootstrapType.SUCCESS)
            expect(firstSpacer.spacerHeightPx).toEqual(8)
            expect(secondButton.text).toEqual("Browse Seasons & Episodes")
            expect(secondButton.type).toEqual(BootstrapType.PRIMARY)
            expect(secondSpacer.spacerHeightPx).toEqual(8)
            expect(thirdButton.text).toEqual("Disable Show")
            expect(thirdButton.type).toEqual(BootstrapType.DANGER)

            // Verify Cancel button is mounted inside the modal-footer rightButtonBarGroup
            expect(dialog.buttonBar.isVisible).toBe(true)
            expect(dialog.rightButtonBarGroup.children.size).toEqual(1)
            val footerCancelBtn = dialog.rightButtonBarGroup.children[0] as Button
            expect(footerCancelBtn.text).toEqual("Cancel")

            dialog.open()
            expect(dialog.isWindowShown).toBe(true)
            secondButton.onClick?.invoke()
            expect(selectedOptionId).toEqual("browse_seasons")
            expect(dialog.isWindowShown).toBe(false)
        } finally {
            GenericUI.resetForTests()
            GenericUI.activeFactory = prevFactory
        }

    }


    it("testOwnedDialogWindowSetsParentWithoutAttachingToOwnerNativeChildren") {

        val prevFactory = GenericUI.activeFactory
        try {
            GenericUI.initialize(FakeDialogTestFactory())
            val ownerWindow = Window(title = "Owner Window")
            val ownerContent = Container()
            ownerWindow.setContent(ownerContent)
            ownerWindow.show()

            val ownerWindowImpl = ownerWindow.nativeImpl as FakeWindowNativeImpl
            val dialog = DialogWindow(title = "Owned Dialog")
            val dialogContent = Container()
            val dialogButton = Button("Confirm")
            dialogContent.addChild(dialogButton)
            dialog.setContent(dialogContent)

            dialog.open(ownerWindow)

            expect(dialog.parent === ownerWindow).toBe(true)
            expect(dialog.isWindowShown).toBe(true)
            val dialogImpl = dialog.nativeImpl as? FakeDialogWindowNativeImpl
            expect(dialogImpl).toBeNotNull(); if (dialogImpl == null) throw AssertionError("Expected dialogImpl to be non-null")
            expect(dialogContent.nativeImpl).toBeNotNull()
            expect(dialogButton.nativeImpl).toBeNotNull()
            expect(dialogImpl.shownWithOwner === ownerWindowImpl).toBe(true)
            expect(ownerWindowImpl.addedChildren.any { it === dialogImpl }).toBe(false)
            expect(dialogImpl.addedChildren.any { it === dialogContent.nativeImpl }).toBe(true)

            dialog.close()
            ownerWindow.close()
        } finally {
            GenericUI.resetForTests()
            GenericUI.activeFactory = prevFactory
        }

    }


    it("testParentOnlyChildDoesNotAttachToContainerNativeChildrenOnVisibilityChange") {

        val prevFactory = GenericUI.activeFactory
        try {
            GenericUI.initialize(FakeDialogTestFactory())
            val window = Window(title = "Host Window")
            val container = Container()
            window.setContent(container)
            window.show()

            val containerImpl = container.nativeImpl as FakeContainerNativeImpl
            val detachedChild = Button("Detached").apply {
                isVisible = false
                parent = container
            }

            detachedChild.isVisible = true

            val detachedImpl = detachedChild.nativeImpl
            expect(detachedImpl).toBeNotNull(); if (detachedImpl == null) throw AssertionError("Expected detachedImpl to be non-null")
            expect(containerImpl.addedChildren.any { it === detachedImpl }).toBe(false)

            window.close()
        } finally {
            GenericUI.resetForTests()
            GenericUI.activeFactory = prevFactory
        }

    }


    it("testDialogWindowMinSizeRoundTripsAndSyncsNativeAttributes") {

        val prevFactory = GenericUI.activeFactory
        try {
            GenericUI.initialize(FakeDialogTestFactory())
            val dialog = DialogWindow(title = "Sized Dialog")
            dialog.setWindowSize(Size(300, 260))
            dialog.setMinWindowSize(Size(480, 420))

            expect(dialog.getMinWindowSize()).toEqual(Size(480, 420))
            expect(dialog.getWindowSize()).toEqual(Size(480, 420))

            dialog.open()

            val dialogImpl = dialog.nativeImpl as FakeDialogWindowNativeImpl
            expect(dialogImpl.attributes["minWidthPx"]).toEqual("480")
            expect(dialogImpl.attributes["minHeightPx"]).toEqual("420")

            dialog.syncStateToNativeInternal()
            expect(dialogImpl.attributes["minWidthPx"]).toEqual("480")
            expect(dialogImpl.attributes["minHeightPx"]).toEqual("420")

            dialog.setMinWindowSize(null)
            expect(dialog.getMinWindowSize()).toBeNull()
            expect(dialogImpl.attributes["minWidthPx"]).toBeNull()
            expect(dialogImpl.attributes["minHeightPx"]).toBeNull()

            dialog.close()
        } finally {
            GenericUI.resetForTests()
            GenericUI.activeFactory = prevFactory
        }

    }

    it("dialogWindowForwardsIsClosableAndDismissOnBackdropClickPreAndPostOpen") {

        val prevFactory = GenericUI.activeFactory
        try {
            val factory = FakeDialogTestFactory()
            GenericUI.initialize(factory)

            val dialog = DialogWindow(title = "Closable Forwarding")
            dialog.isClosable = false
            dialog.dismissOnBackdropClick = false

            dialog.open()
            val dialogImpl = dialog.nativeImpl as FakeDialogWindowNativeImpl
            expect(dialog.isWindowShown).toBe(true)
            expect(dialogImpl.closableValue).toEqual(false)
            expect(dialogImpl.dismissOnBackdropClickValue).toEqual(false)

            dialog.isClosable = true
            dialog.dismissOnBackdropClick = true
            expect(dialogImpl.closableValue).toEqual(true)
            expect(dialogImpl.dismissOnBackdropClickValue).toEqual(true)

            dialog.close()
        } finally {
            GenericUI.resetForTests()
            GenericUI.activeFactory = prevFactory
        }

    }

    it("dialogWindowOpenMarshalsPresentationOntoUiThreadAndBatchesSyncState") {

        val prevFactory = GenericUI.activeFactory
        val prevDispatcher = GenericUiThreading.customDispatcherOverride
        var batchBeginCalls = 0
        var batchEndCalls = 0
        var showOnUiThread: Boolean? = null
        val workerDispatcher = object : DefaultUiThreadDispatcherNativeImpl(isSplitThreadingEnabled = true) {
            var simulatingLogicThread = false
            override fun isOnUiThread(): Boolean = !simulatingLogicThread && super.isOnUiThread()
            override fun isOnLogicThread(): Boolean = simulatingLogicThread || super.isOnLogicThread()
            override fun dispatchToUi(block: () -> Unit) {
                enqueueUiTask(block)
                if (!simulatingLogicThread && logicExecutionDepth == 0) {
                    drainUiQueue()
                }
            }
        }
        GenericUiThreading.customDispatcherOverride = workerDispatcher
        try {
            val baseFactory = FakeDialogTestFactory()
            val trackingFactory = object : NativeFactory by baseFactory {
                override fun createDialogWindow(): DialogWindowNativeImpl<*> {
                    val delegate = FakeDialogWindowNativeImpl()
                    return object : DialogWindowNativeImpl<Any> by delegate {
                        override fun beginBatchAttach() {
                            batchBeginCalls++
                        }

                        override fun endBatchAttach() {
                            batchEndCalls++
                        }

                        override fun showDialog(ownerWindow: WindowNativeImpl<*>?) {
                            showOnUiThread = GenericUiThreading.isOnUiThread()
                            delegate.showDialog(ownerWindow)
                        }
                    }
                }
            }
            GenericUI.initialize(trackingFactory)

            val dialog = DialogWindow(title = "Threaded Dialog")
            workerDispatcher.simulatingLogicThread = true
            dialog.open()
            // Native realization and showDialog must NOT execute on the logic thread
            expect(dialog.isWindowShown).toBe(true)
            expect(dialog.nativeImpl).toBeNull()
            expect(showOnUiThread).toBeNull()

            // Flushing UI queue realizes and presents on the UI thread with batched sync
            workerDispatcher.simulatingLogicThread = false
            GenericUiThreading.flushAllQueues()
            expect(dialog.nativeImpl).toBeNotNull()
            expect(showOnUiThread).toBe(true)
            expect(batchBeginCalls >= 1).toBe(true)
            expect(batchBeginCalls).toEqual(batchEndCalls)

            dialog.close()
        } finally {
            workerDispatcher.simulatingLogicThread = false
            GenericUI.resetForTests()
            GenericUiThreading.customDispatcherOverride = prevDispatcher
            GenericUI.activeFactory = prevFactory
        }

    }
}
