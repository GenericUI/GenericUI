package com.nexustools.genericui.core

import com.nexustools.genericui.component.action.Button
import com.nexustools.genericui.component.layout.Container
import com.nexustools.genericui.component.shell.Window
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
import com.nexustools.genericui.nativeimpl.system.NotificationManagerNativeImpl
import com.nexustools.genericui.nativeimpl.system.PermissionManagerNativeImpl
import com.nexustools.genericui.nativeimpl.system.SystemTrayNativeImpl
import com.nexustools.genericui.nativeimpl.tabs.TabContainerNativeImpl
import com.nexustools.genericui.nativeimpl.tabs.TabNativeImpl
import com.nexustools.genericui.nativeimpl.typography.MarkdownViewNativeImpl
import com.nexustools.genericui.nativeimpl.typography.TextNativeImpl
import com.nexustools.genericui.style.css.ComputedStyle
import com.nexustools.genericui.window.TitleBar
import com.nexustools.genericui.window.WindowConfiguration
import java.util.Collections
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.ConcurrentLinkedQueue
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import com.nexustools.knode.jest.dsl.JestSuite
import com.nexustools.knode.jest.dsl.JestSuiteNode
import com.nexustools.knode.jest.dsl.jestSuite

private open class ThreadSafeNativeImpl(
    override val componentClassPrefix: String
) : NativeImpl<Any> {
    override val nativeWidget: Any = Any()
    override var isDisposed: Boolean = false
    val attributes = ConcurrentHashMap<String, String>()
    @Volatile private var className: String = ""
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
private class ThreadSafeContainerNativeImpl(prefix: String) :
    ThreadSafeNativeImpl(prefix), ContainerNativeImpl<Any> {
    val childImpls: MutableList<NativeImpl<*>> = Collections.synchronizedList(mutableListOf())

    override fun addChildNative(childImpl: NativeImpl<*>, index: Int) {
        synchronized(childImpls) {
            childImpls.remove(childImpl)
            val safeIndex = if (index < 0 || index > childImpls.size) childImpls.size else index
            childImpls.add(safeIndex, childImpl)
        }
    }

    override fun removeChildNative(childImpl: NativeImpl<*>) {
        synchronized(childImpls) { childImpls.remove(childImpl) }
    }

    override fun clearChildrenNative() {
        synchronized(childImpls) { childImpls.clear() }
    }
}
private class ThreadSafeButtonNativeImpl(prefix: String) :
    ThreadSafeNativeImpl(prefix), ButtonNativeImpl<Any> {
    @Volatile private var textValue: String = ""
    @Volatile private var iconValue: String? = null
    override fun setText(text: String) { textValue = text }
    override fun getText(): String = textValue
    override fun setIcon(icon: String?) { iconValue = icon }
    override fun getIcon(): String? = iconValue
}
private class ThreadSafeWindowNativeImpl :
    ThreadSafeNativeImpl("window"), WindowNativeImpl<Any> {
    val childImpls: MutableList<NativeImpl<*>> = Collections.synchronizedList(mutableListOf())
    override val supportsCustomTitleBar: Boolean = true
    override val supportsEmbeddedMenuBarInTitleBar: Boolean = true
    override val supportsMultiWindow: Boolean = true
    private var title: String = "StressWindow"
    private var size: Size = Size(1280, 720)
    private var windowState: WindowState = WindowState.NORMAL
    private var fullscreen: Boolean = false
    override fun addChildNative(childImpl: NativeImpl<*>, index: Int) {
        synchronized(childImpls) {
            childImpls.remove(childImpl)
            val safeIndex = if (index < 0 || index > childImpls.size) childImpls.size else index
            childImpls.add(safeIndex, childImpl)
        }
    }
    override fun removeChildNative(childImpl: NativeImpl<*>) {
        synchronized(childImpls) { childImpls.remove(childImpl) }
    }
    override fun clearChildrenNative() {
        synchronized(childImpls) { childImpls.clear() }
    }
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
private class ConcurrentCountingNativeFactory : NativeFactory {
    private fun unsupported(): Nothing = throw UnsupportedOperationException("Unused in test")
    val buttonCreateCount = AtomicInteger(0)
    val containerCreateCount = AtomicInteger(0)

    override val backendTarget: BackendTarget = BackendTarget.Swing
    override val supportsWindowStatePersistence: Boolean = false
    override fun createApplication(): ApplicationNativeImpl<*> = unsupported()
    override fun createWindow(): WindowNativeImpl<*> = ThreadSafeWindowNativeImpl()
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
        containerCreateCount.incrementAndGet()
        Thread.sleep(2)
        return ThreadSafeContainerNativeImpl(classPrefix)
    }
    override fun createStyledContainer(classPrefix: String, tagName: String): StyledContainerNativeImpl<*> = unsupported()
    override fun createBookContainer(): BookContainerNativeImpl<*> = unsupported()
    override fun createScrollView(): ScrollViewNativeImpl<*> = unsupported()
    override fun createDivider(): DividerNativeImpl<*> = unsupported()
    override fun createText(tagName: String, classPrefix: String): TextNativeImpl<*> = unsupported()
    override fun createMarkdownView(): MarkdownViewNativeImpl<*> = unsupported()
    override fun createImage(): ImageNativeImpl<*> = unsupported()
    override fun createTable(): TableNativeImpl<*> = unsupported()
    override fun createButton(classPrefix: String): ButtonNativeImpl<*> {
        buttonCreateCount.incrementAndGet()
        Thread.sleep(2)
        return ThreadSafeButtonNativeImpl(classPrefix)
    }
    override fun createStyledButton(classPrefix: String): StyledButtonNativeImpl<*> = unsupported()
    override fun createDropdown(): DropdownNativeImpl<*> = unsupported()
    override fun createTextInput(multiline: Boolean): TextInputNativeImpl<*> = unsupported()
    override fun createStyledTextInput(multiline: Boolean, classPrefix: String): StyledTextInputNativeImpl<*> = unsupported()
    override fun createSelect(): SelectNativeImpl<*> = unsupported()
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
    override fun createNotificationManager(): NotificationManagerNativeImpl = unsupported()
    override fun createNetworkMonitor(): NetworkMonitorNativeImpl = object : NetworkMonitorNativeImpl {
        override var isDisposed: Boolean = false
        override fun dispose() { isDisposed = true }
        override fun isOnline(): Boolean = true
        override fun setOnConnectivityChanged(listener: ((Boolean) -> Unit)?) {}
    }
}

@JestSuite
val concurrentNativeRealizationStressSuite: JestSuiteNode = jestSuite("ConcurrentNativeRealizationStressTest") {
    var savedFactory: NativeFactory? = null

    beforeEach {

        savedFactory = GenericUI.activeFactory

    }

    afterEach {

        GenericUI.activeFactory = savedFactory

    }


    it("concurrentEnsureNativeImplAndContainerAttachmentNeverCreateBlankDuplicates") {

        val factory = ConcurrentCountingNativeFactory()
        GenericUI.initialize(factory)

        repeat(20) { iteration ->
            factory.buttonCreateCount.set(0)
            factory.containerCreateCount.set(0)

            val window = Window("Concurrent-$iteration")
            val row = Container("row").apply {
                id = "row-$iteration"
            }
            val pinBtn = Button("Pin", type = BootstrapType.INFO).apply {
                id = "btn-pin-$iteration"
                isVisible = true
            }
            val gearBtn = Button("Gear", type = BootstrapType.SECONDARY).apply {
                id = "btn-gear-$iteration"
                isVisible = true
            }
            row.addChild(pinBtn)
            row.addChild(gearBtn)
            window.setContent(row)
            window.ExplicitFactory = factory

            val threads = 8
            val startGate = CountDownLatch(1)
            val doneGate = CountDownLatch(threads)
            val failures = ConcurrentLinkedQueue<Throwable>()
            val pinImpls = ConcurrentHashMap.newKeySet<NativeImpl<*>>()

            for (t in 0 until threads) {
                Thread({
                    try {
                        startGate.await()
                        if (t % 2 == 0) {
                            val realizedRow = row.ensureNativeImpl()
                            row.syncStateToNativeInternal()
                            expect(realizedRow != null).toBe(true)
                        } else {
                            val realizedPin = pinBtn.ensureNativeImpl() as ThreadSafeButtonNativeImpl
                            // Must never observe an un-synced blank native impl while another thread is initializing it.
                            expect(realizedPin.getText()).toEqual("Pin")
                            expect(realizedPin.attributes["id"]).toEqual("btn-pin-$iteration")
                            pinImpls.add(realizedPin)
                            gearBtn.ensureNativeImpl()
                        }
                    } catch (err: Throwable) {
                        failures.add(err)
                    } finally {
                        doneGate.countDown()
                    }
                }, "realize-stress-$t").start()
            }

            startGate.countDown()
            expect(doneGate.await(10, TimeUnit.SECONDS)).toBe(true)
            expect(failures.isEmpty()).toBe(true)

            expect(factory.containerCreateCount.get()).toEqual(1)
            expect(factory.buttonCreateCount.get()).toEqual(2)
            expect(pinImpls.size).toEqual(1)
            expect(pinImpls.single() === pinBtn.nativeImpl).toBe(true)

            val rowNative = row.nativeImpl as ThreadSafeContainerNativeImpl
            expect(synchronized(rowNative.childImpls) { rowNative.childImpls.toList() }).toEqual(listOf(pinBtn.nativeImpl, gearBtn.nativeImpl))

            window.dispose()
        }

    }
}
