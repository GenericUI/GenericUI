package com.nexustools.genericui.component.dialog

import com.nexustools.genericui.component.fragment.Fragment
import com.nexustools.genericui.component.fragment.FragmentBundle
import com.nexustools.genericui.component.fragment.FragmentRegistry
import com.nexustools.genericui.component.layout.Container
import com.nexustools.genericui.component.shell.Window
import com.nexustools.genericui.component.typography.Label
import com.nexustools.genericui.core.GenericUI
import com.nexustools.genericui.core.NativeFactory
import com.nexustools.genericui.core.NativeImpl
import com.nexustools.genericui.enums.bootstrap.BootstrapType
import com.nexustools.genericui.enums.dialog.DialogPresentationStyle
import com.nexustools.genericui.enums.dialog.FileBrowserMode
import com.nexustools.genericui.enums.system.BackendTarget
import com.nexustools.genericui.enums.window.DisplayCutoutMode
import com.nexustools.genericui.enums.window.WindowState
import com.nexustools.genericui.event.KeyEvent
import com.nexustools.genericui.event.PointerEvent
import com.nexustools.genericui.event.WheelEvent
import com.nexustools.genericui.exception.DirectorySelectionUnsupportedException
import com.nexustools.genericui.exception.NativeUninitializedException
import com.nexustools.genericui.exception.UnsupportedBackendCapabilityException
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
import com.nexustools.genericui.style.color.RgbaColor
import com.nexustools.genericui.style.css.ComputedStyle
import com.nexustools.genericui.window.TitleBar
import com.nexustools.genericui.window.WindowConfiguration
import com.nexustools.knode.buffer.KNodeBuffer
import com.nexustools.knode.buffer.KNodeBufferEncoding
import com.nexustools.knode.jest.dsl.JestSuite
import com.nexustools.knode.jest.dsl.JestSuiteNode
import com.nexustools.knode.jest.dsl.jestSuite
import com.nexustools.knode.modules.stream.KNodeStream

private open class DialogCovStubNativeImpl(
    override val componentClassPrefix: String
) : NativeImpl<Any> {
    override val nativeWidget: Any = Any()
    override var isDisposed: Boolean = false
    private var className: String = ""
    private var visible: Boolean = true
    private var enabled: Boolean = true
    private var tooltip: String? = null

    override fun dispose() { isDisposed = true }
    override fun setClass(className: String) { this.className = className }
    override fun getClass(): String = className
    override fun addClass(className: String) {
        val parts = this.className.split(" ").filter { it.isNotBlank() }.toMutableSet()
        parts.add(className)
        this.className = parts.joinToString(" ")
    }
    override fun removeClass(className: String) {
        val parts = this.className.split(" ").filter { it.isNotBlank() && it != className }
        this.className = parts.joinToString(" ")
    }
    override fun hasClass(className: String): Boolean = this.className.split(" ").any { it == className }
    override fun setVisible(visible: Boolean) { this.visible = visible }
    override fun isVisible(): Boolean = visible
    override fun setEnabled(enabled: Boolean) { this.enabled = enabled }
    override fun isEnabled(): Boolean = enabled
    override fun setTooltipText(tooltip: String?) { this.tooltip = tooltip }
    override fun getTooltipText(): String? = tooltip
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

private class DialogCovContainerPeer(prefix: String) : DialogCovStubNativeImpl(prefix), ContainerNativeImpl<Any> {
    override fun addChildNative(childImpl: NativeImpl<*>, index: Int) {}
    override fun removeChildNative(childImpl: NativeImpl<*>) {}
    override fun clearChildrenNative() {}
}

private class DialogCovTextPeer(prefix: String) : DialogCovStubNativeImpl(prefix), TextNativeImpl<Any> {
    private var t = ""
    private var maxL: Int? = null
    override fun setText(text: String) { t = text }
    override fun getText(): String = t
    override fun setMaxLines(maxLines: Int?) { maxL = maxLines }
    override fun getMaxLines(): Int? = maxL
}

private class DialogCovButtonPeer(prefix: String) : DialogCovStubNativeImpl(prefix), ButtonNativeImpl<Any> {
    private var t = ""
    private var ic: String? = null
    override fun setText(text: String) { t = text }
    override fun getText(): String = t
    override fun setIcon(icon: String?) { ic = icon }
    override fun getIcon(): String? = ic
}

private class DialogCovWindowPeer : DialogCovStubNativeImpl("window"), WindowNativeImpl<Any> {
    override val supportsCustomTitleBar: Boolean = true
    override val supportsEmbeddedMenuBarInTitleBar: Boolean = true
    override val supportsMultiWindow: Boolean = true
    private var t = ""
    private var s = Size(800, 600)
    private var ws = WindowState.NORMAL
    private var fs = false
    override fun addChildNative(childImpl: NativeImpl<*>, index: Int) {}
    override fun removeChildNative(childImpl: NativeImpl<*>) {}
    override fun clearChildrenNative() {}
    override fun setTitle(title: String) { t = title }
    override fun getTitle(): String = t
    override fun setWindowSize(size: Size) { s = size }
    override fun getWindowSize(): Size = s
    override fun setWindowState(state: WindowState) { ws = state }
    override fun getWindowState(): WindowState = ws
    override fun setFullscreen(fullscreen: Boolean, cutoutMode: DisplayCutoutMode) { fs = fullscreen }
    override fun isFullscreen(): Boolean = fs
    override fun setFullscreenElement(elementImpl: NativeImpl<*>?, cutoutMode: DisplayCutoutMode) {}
    override fun applyTitleBarInstructions(titleBar: TitleBar?) {}
    override fun setMenuBarNative(menuBarImpl: MenuBarNativeImpl<*>?) {}
    override fun setNavBarNative(navBarImpl: NativeImpl<*>?) {}
    override fun setBottomNavigationBarNative(bottomNavImpl: NativeImpl<*>?) {}
    override fun showWindow() {}
    override fun closeWindow() {}
    override fun setOnWindowResize(listener: ((WindowConfiguration) -> Unit)?) {}
    override fun setOnWindowStateChanged(listener: ((WindowState) -> Unit)?) {}
    override fun setOnWindowFocusChanged(listener: ((Boolean) -> Unit)?) {}
    override fun setOnWindowCloseRequested(listener: (() -> Boolean)?) {}
}

private class DialogCovDialogPeer : DialogCovStubNativeImpl("dialogwindow"), DialogWindowNativeImpl<Any> {
    private var title = ""
    private var style = DialogPresentationStyle.MODAL_CENTERED
    var modalState = true
    var fullscreenState = false
    var closableState = true
    var backdropDismiss = true
    var lastBounds: Rect? = null
    var showCalls = 0
    var closeCalls = 0
    var closedListener: (() -> Unit)? = null

    override fun addChildNative(childImpl: NativeImpl<*>, index: Int) {}
    override fun removeChildNative(childImpl: NativeImpl<*>) {}
    override fun clearChildrenNative() {}
    override fun setTitle(title: String) { this.title = title }
    override fun getTitle(): String = title
    override fun setPresentationStyle(style: DialogPresentationStyle) { this.style = style }
    override fun getPresentationStyle(): DialogPresentationStyle = style
    override fun setModal(modal: Boolean) { this.modalState = modal }
    override fun setFullscreen(fullscreen: Boolean) { this.fullscreenState = fullscreen }
    override fun setClosable(closable: Boolean) { this.closableState = closable }
    override fun setDismissOnBackdropClick(dismissOnBackdropClick: Boolean) { backdropDismiss = dismissOnBackdropClick }
    override fun setBounds(x: Int, y: Int, width: Int, height: Int) { lastBounds = Rect(x, y, width, height) }
    override fun showDialog(ownerWindow: WindowNativeImpl<*>?) { showCalls++ }
    override fun closeDialog() { closeCalls++ }
    override fun setOnDialogClosed(listener: (() -> Unit)?) { closedListener = listener }
}

private class DialogCovStandardDialogsPeer(
    var confirmResult: Boolean = true,
    var promptResult: String? = "entered",
    var choiceResult: Int? = 1,
    var colorResult: RgbaColor? = RgbaColor.fromHex("#112233")
) : StandardDialogsNativeImpl {
    override var isDisposed: Boolean = false
    override fun dispose() { isDisposed = true }
    var lastAlertTitle: String? = null
    override fun showAlert(owner: WindowNativeImpl<*>?, title: String, message: String, type: BootstrapType, okButtonText: String, onDismissed: () -> Unit) {
        lastAlertTitle = title
        onDismissed()
    }
    override fun showConfirm(owner: WindowNativeImpl<*>?, title: String, message: String, confirmText: String, cancelText: String, type: BootstrapType, onResult: (Boolean) -> Unit) {
        onResult(confirmResult)
    }
    override fun showPrompt(owner: WindowNativeImpl<*>?, title: String, message: String, defaultValue: String, placeholder: String, confirmText: String, cancelText: String, onResult: (String?) -> Unit) {
        onResult(promptResult)
    }
    override fun showChoice(owner: WindowNativeImpl<*>?, title: String, message: String, options: List<String>, selectedIndex: Int, onResult: (Int?) -> Unit) {
        onResult(choiceResult)
    }
    override fun showColorChooser(owner: WindowNativeImpl<*>?, title: String, initialColor: RgbaColor, onResult: (RgbaColor?) -> Unit) {
        onResult(colorResult)
    }
}

private class DialogCovFileBrowserPeer(
    var filesToReturn: List<SelectedFile> = emptyList(),
    var shouldCancel: Boolean = false
) : FileBrowserDialogNativeImpl {
    override var isDisposed: Boolean = false
    override fun dispose() { isDisposed = true }
    val recordedRequests = mutableListOf<FileBrowserRequest>()
    override fun showFileBrowser(parentWindow: WindowNativeImpl<*>?, request: FileBrowserRequest, callback: FileBrowserCallback) {
        recordedRequests.add(request)
        if (shouldCancel) {
            callback.onCancelled()
        } else {
            callback.onFilesSelected(filesToReturn, request.filters.getOrNull(request.activeFilterIndex))
        }
    }
}

private class DialogCovFactory(
    override val supportsDialogWindows: Boolean = true,
    override val supportsMultipleWindows: Boolean = true,
    override val supportsDirectorySelection: Boolean = true
) : NativeFactory {
    override val backendTarget: BackendTarget = BackendTarget.Swing
    val createdDialogs = mutableListOf<DialogCovDialogPeer>()
    val standardPeer = DialogCovStandardDialogsPeer()
    val fileBrowserPeer = DialogCovFileBrowserPeer()
    private fun unsupported(): Nothing = throw UnsupportedOperationException("Unused in DialogSystemAndFileBrowserCoverageTest")

    override fun createApplication(): ApplicationNativeImpl<*> = unsupported()
    override fun createWindow(): WindowNativeImpl<*> = DialogCovWindowPeer()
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
    override fun createContainer(classPrefix: String): ContainerNativeImpl<*> = DialogCovContainerPeer(classPrefix)
    override fun createStyledContainer(classPrefix: String, tagName: String): StyledContainerNativeImpl<*> = unsupported()
    override fun createBookContainer(): BookContainerNativeImpl<*> = unsupported()
    override fun createScrollView(): ScrollViewNativeImpl<*> = unsupported()
    override fun createDivider(): DividerNativeImpl<*> = unsupported()
    override fun createText(tagName: String, classPrefix: String): TextNativeImpl<*> = DialogCovTextPeer(classPrefix)
    override fun createMarkdownView(): MarkdownViewNativeImpl<*> = unsupported()
    override fun createImage(): ImageNativeImpl<*> = unsupported()
    override fun createTable(): TableNativeImpl<*> = unsupported()
    override fun createButton(classPrefix: String): ButtonNativeImpl<*> = DialogCovButtonPeer(classPrefix)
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
    override fun createDialogWindow(): DialogWindowNativeImpl<*> =
        DialogCovDialogPeer().also { createdDialogs.add(it) }
    override fun createFileBrowserDialog(): FileBrowserDialogNativeImpl = fileBrowserPeer
    override fun createStandardDialogs(): StandardDialogsNativeImpl = standardPeer
    override fun createLazyList(): LazyListNativeImpl<*> = unsupported()
    override fun createLazyGrid(): LazyGridNativeImpl<*> = unsupported()
    override fun createTreeView(): TreeViewNativeImpl<*> = unsupported()
    override fun createPermissionManager(): PermissionManagerNativeImpl = unsupported()
    override fun createSystemTray(): SystemTrayNativeImpl = unsupported()
    override fun createNetworkMonitor(): NetworkMonitorNativeImpl = unsupported()
}

private class DialogCovFragment : Fragment() {
    var receivedArg: String? = null
    override fun onCreate(savedState: FragmentBundle?) {
        super.onCreate(savedState)
        receivedArg = arguments?.getString("mode")
    }
}

@JestSuite
val dialogSystemAndFileBrowserCoverageSuite: JestSuiteNode = jestSuite("DialogSystemAndFileBrowserCoverageTest") {
    afterEach {
        GenericUI.resetForTests()
    }

    it("coversDialogWindowTitleBarSizingStateFragmentsButtonsAndLifecycle") {
        val factory = DialogCovFactory()
        GenericUI.activeFactory = factory

        val dlg = DialogWindow(title = "Prefs", modal = true, presentationStyle = DialogPresentationStyle.MODAL_CENTERED)
        expect(dlg.childWindows.isEmpty()).toBe(true)
        dlg.setTitle("Settings")
        expect(dlg.getTitle()).toEqual("Settings")
        dlg.setWindowIcon("icons/gear.svg")
        expect(dlg.getWindowIcon()).toEqual("icons/gear.svg")

        val tbComp = Label("Toolbar")
        val tb = TitleBar(customTitleBar = true).apply { addLeading(tbComp) }
        dlg.setTitleBar(tb)
        expect(dlg.getTitleBar()).toEqual(tb)
        tb.heightPx = 44
        tb.notifyComponentsUpdated()

        // Preferred size & min window size clamping
        dlg.setPreferredSize(Size(300, 200))
        expect(dlg.fitToContent).toBe(false)
        dlg.setMinWindowSize(Size(420, 320))
        expect(dlg.getMinWindowSize()).toEqual(Size(420, 320))
        expect(dlg.getWindowSize()).toEqual(Size(420, 320))
        dlg.setMinWindowSize(null)
        expect(dlg.getMinWindowSize()).toBeNull()
        dlg.setPreferredSize(null)
        expect(dlg.fitToContent).toBe(true)

        val resizes = mutableListOf<WindowConfiguration>()
        val focuses = mutableListOf<Boolean>()
        dlg.setOnWindowResize { resizes.add(it) }
        dlg.setOnWindowFocusChanged { focuses.add(it) }
        dlg.windowBounds = Rect(50, 60, 500, 350)
        expect(resizes.size).toEqual(1)

        // Window states
        dlg.maximize()
        expect(dlg.getWindowState()).toEqual(WindowState.MAXIMIZED)
        dlg.setWindowState(WindowState.FULLSCREEN)
        expect(dlg.isFullscreen()).toBe(true)
        dlg.setFullscreen(false, DisplayCutoutMode.DEFAULT)
        expect(dlg.isFullscreen()).toBe(false)
        dlg.restore()
        expect(dlg.getWindowState()).toEqual(WindowState.NORMAL)
        dlg.minimize() // no-op

        // Unshown focus/bringToFront throw NativeUninitializedException
        var threwFocus = false
        try { dlg.focus() } catch (_: NativeUninitializedException) { threwFocus = true }
        expect(threwFocus).toBe(true)
        var threwFront = false
        try { dlg.bringToFront() } catch (_: NativeUninitializedException) { threwFront = true }
        expect(threwFront).toBe(true)

        // Buttons
        var closeBtnHook = 0
        val closeBtn = dlg.addCloseButton("Dismiss") { closeBtnHook++ }
        expect(dlg.buttonBar.isVisible).toBe(true)
        dlg.clearButtons()
        expect(dlg.buttonBar.isVisible).toBe(false)
        dlg.addRightButton(closeBtn)

        // Capabilities & fragment hosting
        expect(dlg.supportsMultipleWindows).toBe(true)
        expect(dlg.supportsDialogWindows).toBe(true)
        expect(dlg.canOpenAdditionalWindow<DialogCovFragment>()).toBe(false)
        FragmentRegistry.register(DialogCovFragment::class) { DialogCovFragment() }
        FragmentRegistry.registerMetadata(
            fragmentClass = DialogCovFragment::class,
            fragmentId = "dialog_cov_fragment",
            multipleWindows = true
        )
        expect(dlg.canOpenAdditionalWindow<DialogCovFragment>()).toBe(true)
        val started = dlg.startFragment<DialogCovFragment>("mode" to "edit")
        expect(started.receivedArg).toEqual("edit")
        expect(dlg.fragmentContainer).toBeNotNull()
        expect(dlg.getContent()).toEqual(dlg.fragmentContainer)

        // Open with owner window, focus, bringToFront, hide, reopen, veto close, native close
        val owner = Window(title = "Owner").apply {
            setContent(Container())
            show(factory)
        }
        dlg.isClosable = false
        dlg.dismissOnBackdropClick = false
        dlg.isModal = false
        dlg.presentationStyle = DialogPresentationStyle.BOTTOM_SHEET
        dlg.open(owner)
        val peer = factory.createdDialogs.single()
        expect(peer.showCalls).toEqual(1)
        expect(peer.closableState).toBe(false)
        expect(peer.backdropDismiss).toBe(false)
        expect(peer.modalState).toBe(false)

        dlg.focus()
        dlg.bringToFront()
        expect(peer.showCalls).toEqual(3)

        dlg.hide()
        expect(dlg.isWindowShown).toBe(false)

        dlg.show(factory)
        expect(dlg.isWindowShown).toBe(true)

        var veto = true
        var closedEvents = 0
        dlg.setOnWindowCloseRequested { !veto }
        dlg.onCloseHandler = { closedEvents++ }
        dlg.close() // vetoed
        expect(dlg.isWindowShown).toBe(true)
        veto = false
        closeBtn.onClick?.invoke()
        expect(closeBtnHook).toEqual(1)
        expect(closedEvents).toEqual(1)
        expect(dlg.isWindowShown).toBe(false)

        // Native-initiated close callback
        dlg.open(owner)
        peer.closedListener?.invoke()
        expect(dlg.isWindowShown).toBe(false)

        // Unsupported dialog capability throws UnsupportedBackendCapabilityException
        val noDialogFactory = DialogCovFactory(supportsDialogWindows = false)
        GenericUI.activeFactory = noDialogFactory
        var threwUnsupported = false
        try {
            DialogWindow("Blocked").open()
        } catch (_: UnsupportedBackendCapabilityException) {
            threwUnsupported = true
        }
        expect(threwUnsupported).toBe(true)
    }

    it("coversDialogsFacadeAllMethodsAndUninitializedErrors") {
        // Missing factory throws NativeUninitializedException
        GenericUI.activeFactory = null
        var threwAlert = false
        try { Dialogs.alert("T", "M") } catch (_: NativeUninitializedException) { threwAlert = true }
        expect(threwAlert).toBe(true)

        val factory = DialogCovFactory()
        GenericUI.activeFactory = factory

        var dismissed = 0
        Dialogs.alert("Heads up", "Saved", ownerWindow = null) { dismissed++ }
        expect(dismissed).toEqual(1)
        expect(factory.standardPeer.lastAlertTitle).toEqual("Heads up")

        var confirmed: Boolean? = null
        Dialogs.confirm("Delete?", "Are you sure?") { confirmed = it }
        expect(confirmed).toBe(true)

        var prompted: String? = null
        Dialogs.prompt("Name", "Enter name", defaultValue = "Ada") { prompted = it }
        expect(prompted).toEqual("entered")

        var chosen: Int? = null
        Dialogs.choice("Pick", "Choose one", listOf("A", "B")) { chosen = it }
        expect(chosen).toEqual(1)

        var pickedColor: RgbaColor? = null
        Dialogs.chooseColor("Color") { pickedColor = it }
        expect(pickedColor).toEqual(RgbaColor.fromHex("#112233"))

        val f1 = SelectedFile("a.txt", "/tmp/a.txt", sizeBytes = 4L)
        val f2 = SelectedFile("b.txt", "/tmp/b.txt", sizeBytes = 5L)
        factory.fileBrowserPeer.filesToReturn = listOf(f1, f2)

        var openedOne: SelectedFile? = null
        Dialogs.openFile(onSelected = { openedOne = it })
        expect(openedOne?.name).toEqual("a.txt")

        var openedMany = emptyList<SelectedFile>()
        Dialogs.openMultipleFiles(onSelected = { openedMany = it })
        expect(openedMany.size).toEqual(2)

        var savedOne: SelectedFile? = null
        Dialogs.saveFile(onSelected = { savedOne = it })
        expect(savedOne?.name).toEqual("a.txt")

        var folderOne: SelectedFile? = null
        Dialogs.selectFolder(onSelected = { folderOne = it })
        expect(folderOne?.name).toEqual("a.txt")

        // Empty selection triggers onCancelled
        factory.fileBrowserPeer.filesToReturn = emptyList()
        var cancelledCount = 0
        Dialogs.openFile(onSelected = {}, onCancelled = { cancelledCount++ })
        Dialogs.saveFile(onSelected = {}, onCancelled = { cancelledCount++ })
        Dialogs.selectFolder(onSelected = {}, onCancelled = { cancelledCount++ })
        expect(cancelledCount).toEqual(3)
    }

    it("coversFileTypeFilterMatchingWebAcceptAndroidMimesAndInference") {
        val pngFilter = FileTypeFilter(
            description = "Images",
            extensions = listOf("*.PNG", ".jpg", "webp"),
            mimeTypes = listOf("image/png", "image/jpeg"),
            macOsUniformTypeIdentifiers = listOf("public.png")
        )
        expect(pngFilter.normalizedExtensions).toEqual(listOf("png", "jpg", "webp"))
        expect(pngFilter.matchesFileName("photo.PNG")).toBe(true)
        expect(pngFilter.matchesFileName("doc.pdf")).toBe(false)
        expect(pngFilter.toDesktopPatternString()).toEqual("*.png;*.jpg;*.webp")
        expect(FileTypeFilter.ALL_FILES.matchesFileName("anything.bin")).toBe(true)
        expect(FileTypeFilter("Empty").toDesktopPatternString()).toEqual("*.*")

        expect(FileTypeFilter.toWebAcceptAttribute(emptyList())).toEqual("")
        expect(FileTypeFilter.toWebAcceptAttribute(listOf(FileTypeFilter.ALL_FILES))).toEqual("")
        val accept = FileTypeFilter.toWebAcceptAttribute(listOf(pngFilter))
        expect(accept.contains(".png")).toBe(true)
        expect(accept.contains("image/png")).toBe(true)

        expect(FileTypeFilter.toAndroidMimeTypes(emptyList())).toEqual(listOf("*/*"))
        val knownExts = listOf(
            "png", "jpg", "webp", "gif", "svg", "bmp", "ico", "tiff",
            "pdf", "json", "txt", "mp4", "mkv", "webm", "mov", "avi",
            "mp3", "flac", "ogg", "wav", "ttf", "otf", "woff", "woff2"
        )
        for (ext in knownExts) {
            expect(FileTypeFilter.inferMimeTypeFromExtension(ext)).toBeNotNull()
        }
        expect(FileTypeFilter.inferMimeTypeFromExtension("unknownext")).toBeNull()
        val mimes = FileTypeFilter.toAndroidMimeTypes(listOf(FileTypeFilter("Fonts", listOf("ttf", "woff2"))))
        expect(mimes).toEqual(listOf("font/ttf", "font/woff2"))
        expect(FileTypeFilter.toAndroidMimeTypes(listOf(FileTypeFilter("Custom", listOf("xyz"))))).toEqual(listOf("*/*"))
    }

    it("coversFileBrowserDialogAndSelectedFileAsyncStreams") {
        val factory = DialogCovFactory()
        GenericUI.activeFactory = factory

        var writtenData = ByteArray(0)
        val childFile = SelectedFile("child.txt", "/dir/child.txt")
        val memFile = SelectedFile(
            name = "notes.txt",
            pathOrUri = "/tmp/notes.txt",
            sizeBytes = 5L,
            mimeType = "text/plain",
            isDirectory = false,
            bytesReader = { if (writtenData.isEmpty()) "hello".encodeToByteArray() else writtenData },
            bytesWriter = { bytes -> writtenData = bytes }
        )
        expect(memFile.extension).toEqual("txt")
        expect(memFile.readText()).toEqual("hello")
        expect(memFile.readBuffer().toString(KNodeBufferEncoding.UTF8)).toEqual("hello")
        memFile.writeText("world")
        expect(writtenData.decodeToString()).toEqual("world")
        memFile.writeBuffer(KNodeBuffer.from("abc", KNodeBufferEncoding.UTF8))
        expect(writtenData.decodeToString()).toEqual("abc")

        val writable = memFile.openWritable(append = true)
        writable.write("def".encodeToByteArray())
        writable.end().await()
        expect(writtenData.decodeToString()).toEqual("abcdef")

        val readable = memFile.openReadable()
        expect(readable).toBeNotNull()
        expect(readable!!.readAll().await().toString(KNodeBufferEncoding.UTF8)).toEqual("abcdef")
        expect(memFile.listChildren().isEmpty()).toBe(true)

        val dirFile = SelectedFile(
            name = "folder",
            pathOrUri = "/dir",
            isDirectory = true,
            childrenLister = { listOf(childFile) }
        )
        expect(dirFile.listChildren().size).toEqual(1)

        // Custom stream openers + missing file fallback
        val customReadableFile = SelectedFile(
            name = "stream.bin",
            pathOrUri = "/nonexistent/stream.bin",
            readableOpener = { KNodeStream.readableFromBytes(byteArrayOf(7, 8)) }
        )
        expect(customReadableFile.openReadable()!!.readAll().await().toByteArray().toList()).toEqual(listOf<Byte>(7, 8))
        val missingFile = SelectedFile("missing.bin", "/definitely/missing/path_12345.bin")
        expect(missingFile.openReadable()).toBeNull()
        expect(missingFile.readBytes().isEmpty()).toBe(true)

        // FileBrowserDialog builder, filters, and suspend pickers
        val dialog = FileBrowserDialog()
            .addFilter(FileTypeFilter("Text", listOf("txt")))
            .clearFilters()
            .addFilter(FileTypeFilter("Markdown", listOf("md")))
        expect(dialog.filters.size).toEqual(1)

        factory.fileBrowserPeer.filesToReturn = listOf(memFile)
        val pickedReadable = FileBrowserDialog.openReadableFromFileDialog(title = "Open Text")
        expect(pickedReadable).toBeNotNull()
        expect(pickedReadable!!.first.name).toEqual("notes.txt")

        val pickedReadables = FileBrowserDialog.openReadablesFromFileDialog(title = "Open Multi")
        expect(pickedReadables.size).toEqual(1)

        val pickedWritable = FileBrowserDialog.openWritableFromFileDialog(suggestedFileName = "out.txt")
        expect(pickedWritable).toBeNotNull()
        pickedWritable!!.second.write("saved".encodeToByteArray())
        pickedWritable.second.end().await()
        expect(writtenData.decodeToString()).toEqual("saved")

        factory.fileBrowserPeer.filesToReturn = listOf(dirFile)
        val pickedDir = FileBrowserDialog.requestDirectoryAccess(title = "Pick Folder")
        expect(pickedDir?.name).toEqual("folder")

        // Cancellation returns emptyList / null
        factory.fileBrowserPeer.shouldCancel = true
        expect(FileBrowserDialog.openReadableFromFileDialog()).toBeNull()
        expect(FileBrowserDialog.openWritableFromFileDialog()).toBeNull()
        expect(FileBrowserDialog.requestDirectoryAccess()).toBeNull()

        // DirectorySelectionUnsupportedException when backend disables directory selection
        GenericUI.activeFactory = DialogCovFactory(supportsDirectorySelection = false)
        var threwDirUnsupported = false
        try {
            FileBrowserDialog(mode = FileBrowserMode.SELECT_FOLDER).show(onSelected = {})
        } catch (_: DirectorySelectionUnsupportedException) {
            threwDirUnsupported = true
        }
        expect(threwDirUnsupported).toBe(true)
    }
}
