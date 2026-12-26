package com.nexustools.genericui.core

import com.nexustools.genericui.component.action.Button
import com.nexustools.genericui.component.layout.Container
import com.nexustools.genericui.component.shell.Window
import com.nexustools.genericui.component.typography.Label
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
import com.nexustools.genericui.enums.system.BackendTarget
import com.nexustools.genericui.enums.ui.ThemeMode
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

private open class CnrRecordingNativeImpl(
    override val componentClassPrefix: String
) : NativeImpl<Any> {
    override val nativeWidget: Any = Any()
    override var isDisposed: Boolean = false
    val attributes = linkedMapOf<String, String?>()
    private var className: String = ""
    private var visible: Boolean = true
    private var enabled: Boolean = true
    private var tooltip: String? = null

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
        if (value == null) attributes.remove(name) else attributes[name] = value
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
private class RecordingContainerNativeImpl(prefix: String) :
    CnrRecordingNativeImpl(prefix), ContainerNativeImpl<Any> {
    val childImpls = mutableListOf<NativeImpl<*>>()
    var addChildCallCount = 0

    override fun addChildNative(childImpl: NativeImpl<*>, index: Int) {
        addChildCallCount++
        childImpls.remove(childImpl)
        val safeIndex = if (index < 0 || index > childImpls.size) childImpls.size else index
        childImpls.add(safeIndex, childImpl)
    }

    override fun removeChildNative(childImpl: NativeImpl<*>) {
        childImpls.remove(childImpl)
    }

    override fun clearChildrenNative() {
        childImpls.clear()
    }
}
private class RecordingTextNativeImpl(prefix: String) :
    CnrRecordingNativeImpl(prefix), TextNativeImpl<Any> {
    private var textValue = ""
    private var maxLinesValue: Int? = null
    var lastSetTextOnUiThread: Boolean? = null
    override fun setText(text: String) {
        textValue = text
        lastSetTextOnUiThread = GenericUiThreading.isOnUiThread()
    }
    override fun getText(): String = textValue
    override fun setMaxLines(maxLines: Int?) { maxLinesValue = maxLines }
    override fun getMaxLines(): Int? = maxLinesValue
}
private class RecordingButtonNativeImpl(prefix: String) :
    CnrRecordingNativeImpl(prefix), ButtonNativeImpl<Any> {
    private var textValue = ""
    private var iconValue: String? = null
    override fun setText(text: String) { textValue = text }
    override fun getText(): String = textValue
    override fun setIcon(icon: String?) { iconValue = icon }
    override fun getIcon(): String? = iconValue
}
private class RecordingWindowNativeImpl :
    CnrRecordingNativeImpl("window"), WindowNativeImpl<Any> {
    val childImpls = mutableListOf<NativeImpl<*>>()
    override val supportsCustomTitleBar: Boolean = true
    override val supportsEmbeddedMenuBarInTitleBar: Boolean = true
    override val supportsMultiWindow: Boolean = true
    private var title: String = "Test"
    private var size: Size = Size(1280, 720)
    private var windowState: WindowState = WindowState.NORMAL
    private var fullscreen: Boolean = false
    override fun addChildNative(childImpl: NativeImpl<*>, index: Int) {
        childImpls.remove(childImpl)
        val safeIndex = if (index < 0 || index > childImpls.size) childImpls.size else index
        childImpls.add(safeIndex, childImpl)
    }
    override fun removeChildNative(childImpl: NativeImpl<*>) { childImpls.remove(childImpl) }
    override fun clearChildrenNative() { childImpls.clear() }
    override fun setTitle(title: String) { this.title = title }
    override fun getTitle(): String = title
    override fun setWindowSize(size: Size) { this.size = size }
    override fun getWindowSize(): Size = size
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
private class RecordingNativeFactory : NativeFactory {
    private fun unsupported(): Nothing = throw UnsupportedOperationException("Unused in test")
    var textCreateCount = 0
    var buttonCreateCount = 0
    var containerCreateCount = 0

    override val backendTarget: BackendTarget = BackendTarget.Swing
    override val supportsWindowStatePersistence: Boolean = false
    override fun createApplication(): ApplicationNativeImpl<*> = unsupported()
    override fun createWindow(): WindowNativeImpl<*> = RecordingWindowNativeImpl()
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
    override fun createContainer(classPrefix: String): ContainerNativeImpl<*> {
        containerCreateCount++
        return RecordingContainerNativeImpl(classPrefix)
    }
    override fun createStyledContainer(classPrefix: String, tagName: String): StyledContainerNativeImpl<*> = unsupported()
    override fun createStyledComponent(
        classPrefix: String,
        tagName: String
    ): com.nexustools.genericui.nativeimpl.surface.StyledComponentNativeImpl<*> = unsupported()
    override fun createBookContainer(): BookContainerNativeImpl<*> = unsupported()
    override fun createScrollView(): ScrollViewNativeImpl<*> = unsupported()
    override fun createDivider(): DividerNativeImpl<*> = unsupported()
    override fun createText(tagName: String, classPrefix: String): TextNativeImpl<*> {
        textCreateCount++
        return RecordingTextNativeImpl(classPrefix)
    }
    override fun createMarkdownView(): MarkdownViewNativeImpl<*> = unsupported()
    override fun createImage(): ImageNativeImpl<*> = unsupported()
    override fun createTable(): TableNativeImpl<*> = unsupported()
    override fun createButton(classPrefix: String): ButtonNativeImpl<*> {
        buttonCreateCount++
        return RecordingButtonNativeImpl(classPrefix)
    }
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
    override fun createNetworkMonitor(): NetworkMonitorNativeImpl = object : NetworkMonitorNativeImpl {
        override var isDisposed: Boolean = false
        override fun dispose() { isDisposed = true }
        override fun isOnline(): Boolean = true
        override fun setOnConnectivityChanged(listener: ((Boolean) -> Unit)?) {}
    }
}

@JestSuite
val componentNativeRealizationAndDedupSuite: JestSuiteNode = jestSuite("ComponentNativeRealizationAndDedupTest") {
    var savedFactory: NativeFactory? = null

    beforeEach {

        savedFactory = GenericUI.activeFactory

    }

    afterEach {

        GenericUI.activeFactory = savedFactory

    }


    it("onAttachNative propagates id attribute reentrant ensureNativeImpl stays single and syncStateToNative syncs full state") {

        val factory = RecordingNativeFactory()
        GenericUI.initialize(factory)

        val window = Window("Root")
        val row = Container("row").apply {
            id = "receiver-top-actions"
        }
        var labelRef: Label? = null
        val pinButton = object : Button("Pin", type = BootstrapType.INFO) {
            override fun onAttachNative(impl: NativeImpl<*>) {
                super.onAttachNative(impl)
                // Re-entrant call while still inside ensureNativeImpl() must reuse the single in-progress impl.
                val reentrantImpl = ensureNativeImpl()
                expect(reentrantImpl === impl).toBe(true)
            }
        }.apply {
            id = "receiver-btn-pin"
        }
        val title = Label("Arrival").apply {
            id = "receiver-title-label"
            labelRef = this
        }
        row.addChild(pinButton)
        row.addChild(title)
        window.setContent(row)
        window.show(factory)

        val rowImpl = row.nativeImpl as RecordingContainerNativeImpl
        val pinImpl = pinButton.nativeImpl as RecordingButtonNativeImpl
        val titleImpl = title.nativeImpl as RecordingTextNativeImpl

        expect(rowImpl.attributes["id"]).toEqual("receiver-top-actions")
        expect(pinImpl.attributes["id"]).toEqual("receiver-btn-pin")
        expect(titleImpl.attributes["id"]).toEqual("receiver-title-label")
        expect(pinImpl.getText()).toEqual("Pin")
        expect(titleImpl.getText()).toEqual("Arrival")
        expect(factory.buttonCreateCount).toEqual(1)
        expect(factory.textCreateCount).toEqual(1)

        // Mutating properties while detached from native syncs cleanly when syncStateToNative() runs
        title.id = "receiver-title-updated"
        title.syncStateToNativeInternal()
        expect(titleImpl.attributes["id"]).toEqual("receiver-title-updated")
        expect(labelRef?.text).toEqual("Arrival")

        window.dispose()

    }


    it("AbstractContainer deduplicates repeated addChild visibility toggles and child reconciliation") {

        val factory = RecordingNativeFactory()
        GenericUI.initialize(factory)

        val window = Window("Container Dedup")
        val container = Container("actions-row").apply {
            id = "top-actions"
        }
        val firstBtn = Button("Pin").apply {
            id = "btn-pin"
            isVisible = false
        }
        val secondBtn = Button("Settings").apply {
            id = "btn-settings"
        }
        container.addChild(firstBtn)
        container.addChild(firstBtn) // duplicate add must be ignored
        container.addChild(secondBtn)
        container.addChild(secondBtn) // duplicate add must be ignored
        expect(container.children.size).toEqual(2)

        window.setContent(container)
        window.show(factory)

        val containerImpl = container.nativeImpl as RecordingContainerNativeImpl
        expect(containerImpl.childImpls).toEqual(listOf(secondBtn.nativeImpl))

        // Showing hidden leading child inserts it strictly at logical index 0 once without duplicates
        firstBtn.isVisible = true
        firstBtn.isVisible = true
        container.syncStateToNativeInternal()

        expect(containerImpl.childImpls.count { it === firstBtn.nativeImpl }).toEqual(1)
        expect(containerImpl.childImpls.count { it === secondBtn.nativeImpl }).toEqual(1)
        expect(containerImpl.childImpls).toEqual(listOf(firstBtn.nativeImpl, secondBtn.nativeImpl))
        expect(containerImpl.addChildCallCount <= 3).toBe(true)

        window.dispose()

    }

    it("runOnNativeUiRoutesNonUiNonLogicBackgroundThreadToUiThreadWhenSplitThreadingEnabled") {
        val previousDispatcher = GenericUiThreading.customDispatcherOverride
        val workerDispatcher = object : DefaultUiThreadDispatcherNativeImpl(isSplitThreadingEnabled = true) {
            var simulatingBackgroundWorker: Boolean = false
            override fun isOnUiThread(): Boolean = !simulatingBackgroundWorker && super.isOnUiThread()
            override fun isOnLogicThread(): Boolean = !simulatingBackgroundWorker && super.isOnLogicThread()
            override fun dispatchToUi(block: () -> Unit) {
                enqueueUiTask(block)
                if (!simulatingBackgroundWorker && logicExecutionDepth == 0) {
                    drainUiQueue()
                }
            }
        }
        GenericUiThreading.customDispatcherOverride = workerDispatcher
        var window: Window? = null
        try {
            val factory = RecordingNativeFactory()
            GenericUI.initialize(factory)

            val label = Label("Initial")
            val root = Container().apply { addChild(label) }
            window = Window("Worker Routing").apply {
                setContent(root)
                show(factory)
            }
            val textImpl = label.nativeImpl as RecordingTextNativeImpl
            expect(textImpl.getText()).toEqual("Initial")

            // Simulate a background worker (e.g., Dispatchers.Default / KNode worker):
            // neither on UI thread nor on Logic thread.
            workerDispatcher.simulatingBackgroundWorker = true
            expect(GenericUiThreading.isOnUiThread()).toBe(false)
            expect(GenericUiThreading.isOnLogicThread()).toBe(false)

            label.text = "WorkerUpdate"
            // Mutation must be queued to UI thread rather than executed inline on the worker thread.
            expect(textImpl.getText()).toEqual("Initial")

            workerDispatcher.simulatingBackgroundWorker = false
            GenericUiThreading.flushAllQueues()
            expect(textImpl.getText()).toEqual("WorkerUpdate")
            expect(textImpl.lastSetTextOnUiThread).toBe(true)
        } finally {
            workerDispatcher.simulatingBackgroundWorker = false
            window?.dispose()
            GenericUiThreading.customDispatcherOverride = previousDispatcher
        }
    }

    it("removeChildAndClearChildrenDisposeDetachedPeersAndAllowCleanReattach") {
        val factory = RecordingNativeFactory()
        GenericUI.initialize(factory)

        val window = Window("Detach Reattach")
        val parentA = Container("parent-a")
        val parentB = Container("parent-b")
        val wrapper = Container("wrapper")
        val leaf = Button("Move Me")
        wrapper.addChild(leaf)
        parentA.addChild(wrapper)

        val root = Container("root").apply {
            addChild(parentA)
            addChild(parentB)
        }
        window.setContent(root)
        window.show(factory)

        val wrapperImpl1 = wrapper.nativeImpl as RecordingContainerNativeImpl
        val leafImpl1 = leaf.nativeImpl as RecordingButtonNativeImpl
        expect(wrapperImpl1.isDisposed).toBe(false)
        expect(leafImpl1.isDisposed).toBe(false)

        // Removing wrapper disposes wrapper & leaf native peers and clears nativeImpl so re-attach works
        expect(parentA.removeChild(wrapper)).toBe(true)
        expect(wrapperImpl1.isDisposed).toBe(true)
        expect(leafImpl1.isDisposed).toBe(true)
        expect(wrapper.nativeImpl).toBeNull()
        expect(leaf.nativeImpl).toBeNull()
        expect(wrapper.isDisposed).toBe(false)
        expect(leaf.isDisposed).toBe(false)

        // Re-attaching wrapper to parentB cleanly creates fresh native peers
        parentB.addChild(wrapper)
        val wrapperImpl2 = wrapper.nativeImpl as? RecordingContainerNativeImpl
        val leafImpl2 = leaf.nativeImpl as? RecordingButtonNativeImpl
        expect(wrapperImpl2).toBeNotNull()
        expect(leafImpl2).toBeNotNull()
        expect(wrapperImpl2 !== wrapperImpl1).toBe(true)
        expect(leafImpl2 !== leafImpl1).toBe(true)
        expect(wrapperImpl2?.isDisposed).toBe(false)
        expect(leafImpl2?.isDisposed).toBe(false)

        // clearChildren disposes detached peers cleanly too
        parentB.clearChildren()
        expect(wrapperImpl2?.isDisposed).toBe(true)
        expect(leafImpl2?.isDisposed).toBe(true)
        expect(wrapper.nativeImpl).toBeNull()
        expect(leaf.nativeImpl).toBeNull()

        window.dispose()
    }

    it("addChildReparentingPreservesLiveNativePeersWithoutDisposalOrReallocation") {
        val factory = RecordingNativeFactory()
        GenericUI.initialize(factory)

        val window = Window("Reparent Preserve")
        val parentA = Container("parent-a")
        val parentB = Container("parent-b")
        val wrapper = Container("wrapper")
        val leaf = Button("Persistent Leaf")
        wrapper.addChild(leaf)
        parentA.addChild(wrapper)

        val root = Container("root").apply {
            addChild(parentA)
            addChild(parentB)
        }
        window.setContent(root)
        window.show(factory)

        val wrapperImpl = wrapper.nativeImpl as RecordingContainerNativeImpl
        val leafImpl = leaf.nativeImpl as RecordingButtonNativeImpl
        expect(wrapperImpl.isDisposed).toBe(false)
        expect(leafImpl.isDisposed).toBe(false)

        // Reparenting via addChild onto another container preserves realized native peers
        parentB.addChild(wrapper)
        expect(wrapper.parent === parentB).toBe(true)
        expect(parentA.children.isEmpty()).toBe(true)
        expect(wrapper.nativeImpl === wrapperImpl).toBe(true)
        expect(leaf.nativeImpl === leafImpl).toBe(true)
        expect(wrapperImpl.isDisposed).toBe(false)
        expect(leafImpl.isDisposed).toBe(false)

        window.dispose()
    }
}
