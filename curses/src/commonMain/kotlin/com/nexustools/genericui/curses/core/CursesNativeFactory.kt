package com.nexustools.genericui.curses.core

import com.nexustools.genericui.component.layout.DefaultLayoutFactory
import com.nexustools.genericui.component.layout.LayoutFactory
import com.nexustools.genericui.component.system.Notification
import com.nexustools.genericui.component.system.NotificationChannel
import com.nexustools.genericui.core.AbstractComponent
import com.nexustools.genericui.core.NativeFactory
import com.nexustools.genericui.core.NativeImpl
import com.nexustools.genericui.enums.system.BackendTarget
import com.nexustools.genericui.enums.system.PermissionStatus
import com.nexustools.genericui.enums.system.PermissionType
import com.nexustools.genericui.geometry.Rect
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
import com.nexustools.genericui.nativeimpl.surface.StyledComponentNativeImpl
import com.nexustools.genericui.nativeimpl.system.NetworkMonitorNativeImpl
import com.nexustools.genericui.nativeimpl.system.NotificationManagerNativeImpl
import com.nexustools.genericui.nativeimpl.system.PermissionManagerNativeImpl
import com.nexustools.genericui.nativeimpl.system.SystemTrayNativeImpl
import com.nexustools.genericui.nativeimpl.tabs.TabContainerNativeImpl
import com.nexustools.genericui.nativeimpl.tabs.TabNativeImpl
import com.nexustools.genericui.nativeimpl.typography.MarkdownViewNativeImpl
import com.nexustools.genericui.nativeimpl.typography.TextNativeImpl
import com.nexustools.genericui.system.SystemKNodeBootstrap
import com.nexustools.genericui.threading.DefaultUiThreadDispatcherNativeImpl
import com.nexustools.genericui.threading.UiThreadDispatcherNativeImpl
import com.nexustools.genericui.window.TitleCapabilities
import com.nexustools.knode.loop.KNodeEventLoop

/**
 * ANSI/VT terminal implementation of [NativeFactory] for `:curses`.
 *
 * Delegates widget peer creation cleanly through [CursesNativeImplHooks] (populated by the
 * `:curses` widget implementation module), exposes interactive surface rendering through
 * [CursesSurfaceRenderHooks], and wires system services + KNode runtime defaults safely.
 */
class CursesNativeFactory(
    private val layoutController: CursesLayoutController = CursesLayoutController(),
    private val onTriggerRelayout: () -> Unit = { CursesLauncher.requestRelayout() }
) : NativeFactory {

    init {
        com.nexustools.genericui.curses.impl.CursesImplInstaller.ensureInstalled()
        CursesNativeImplHooks.ensureInstalled?.invoke()
        CursesSurfaceRenderHooks.ensureInstalled?.invoke()
    }

    override val backendTarget: BackendTarget = BackendTarget.Curses

    override val backendName: String = BackendTarget.Curses.id

    override val supportsSystemTray: Boolean = false

    override val defaultTitleCapabilities: TitleCapabilities = TitleCapabilities(
        isSupported = true,
        isEmulated = true,
        supportsCustomTitleBar = true,
        supportsCustomComponents = true,
        supportsLeadingComponents = true,
        supportsCenterComponents = true,
        supportsTrailingComponents = true,
        supportsEmbeddedMenuBar = true,
        supportsNavbarMenuBar = false,
        supportsWindowIcon = false,
        supportsWindowTitle = true,
        supportsMinimizeButton = true,
        supportsMaximizeButton = true,
        supportsCloseButton = true,
        supportsCollapseToggle = false,
        supportsControlsPlacement = true,
        supportsCustomHeight = false,
        supportsSystemAeroOrBackdrop = false,
        isToolWindowTitleBar = false
    )

    override val layoutFactory: LayoutFactory = DefaultLayoutFactory

    override fun configureKNodeRuntime(eventLoop: KNodeEventLoop) {
        SystemKNodeBootstrap.ensureDefaultModulesRegistered()
    }

    override fun getPrimaryMonitorBounds(): Rect? {
        val (cols, rows) = CursesLauncher.currentTerminalSize()
        return Rect(0, 0, layoutController.colsToPx(cols), layoutController.rowsToPx(rows))
    }

    override fun createApplication(): ApplicationNativeImpl<*> =
        requireHook("createApplication") { CursesNativeImplHooks.createApplication }.invoke(onTriggerRelayout)

    override fun createWindow(): WindowNativeImpl<*> =
        requireHook("createWindow") { CursesNativeImplHooks.createWindow }.invoke(onTriggerRelayout)

    override fun createMenuBar(): MenuBarNativeImpl<*> =
        requireHook("createMenuBar") { CursesNativeImplHooks.createMenuBar }.invoke(onTriggerRelayout)

    override fun createMenu(): MenuNativeImpl<*> =
        requireHook("createMenu") { CursesNativeImplHooks.createMenu }.invoke(onTriggerRelayout)

    override fun createMenuItem(checkable: Boolean, radio: Boolean): MenuItemNativeImpl<*> =
        requireHook("createMenuItem") { CursesNativeImplHooks.createMenuItem }.invoke(checkable, radio, onTriggerRelayout)

    override fun createContextMenu(): ContextMenuNativeImpl<*> =
        requireHook("createContextMenu") { CursesNativeImplHooks.createContextMenu }.invoke(onTriggerRelayout)

    override fun createDockWorkspace(): DockWorkspaceNativeImpl<*> =
        requireHook("createDockWorkspace") { CursesNativeImplHooks.createDockWorkspace }.invoke(onTriggerRelayout)

    override fun createDockArea(): DockAreaNativeImpl<*> =
        requireHook("createDockArea") { CursesNativeImplHooks.createDockArea }.invoke(onTriggerRelayout)

    override fun createDockGroup(): DockGroupNativeImpl<*> =
        requireHook("createDockGroup") { CursesNativeImplHooks.createDockGroup }.invoke(onTriggerRelayout)

    override fun createDockPanel(): DockPanelNativeImpl<*> =
        requireHook("createDockPanel") { CursesNativeImplHooks.createDockPanel }.invoke(onTriggerRelayout)

    override fun createDockWindow(): DockWindowNativeImpl<*> =
        requireHook("createDockWindow") { CursesNativeImplHooks.createDockWindow }.invoke(onTriggerRelayout)

    override fun createToolPalette(): ToolPaletteNativeImpl<*> =
        requireHook("createToolPalette") { CursesNativeImplHooks.createToolPalette }.invoke(onTriggerRelayout)

    override fun createContainer(classPrefix: String): ContainerNativeImpl<*> =
        createContainer(classPrefix = classPrefix, tagName = "div")

    override fun createContainer(classPrefix: String, tagName: String): ContainerNativeImpl<*> =
        requireHook("createContainer") { CursesNativeImplHooks.createContainer }.invoke(classPrefix, tagName, onTriggerRelayout)

    override fun createStyledContainer(classPrefix: String, tagName: String): StyledContainerNativeImpl<*> =
        requireHook("createStyledContainer") { CursesNativeImplHooks.createStyledContainer }.invoke(classPrefix, tagName, onTriggerRelayout)

    override fun createStyledComponent(classPrefix: String, tagName: String): StyledComponentNativeImpl<*> =
        requireHook("createStyledComponent") { CursesNativeImplHooks.createStyledComponent }.invoke(classPrefix, tagName, onTriggerRelayout)

    override fun createBookContainer(): BookContainerNativeImpl<*> =
        requireHook("createBookContainer") { CursesNativeImplHooks.createBookContainer }.invoke(onTriggerRelayout)

    override fun createScrollView(): ScrollViewNativeImpl<*> =
        createScrollView(tagName = "genericui:scroll-view")

    override fun createScrollView(tagName: String): ScrollViewNativeImpl<*> =
        requireHook("createScrollView") { CursesNativeImplHooks.createScrollView }.invoke(tagName, onTriggerRelayout)

    override fun createDivider(): DividerNativeImpl<*> =
        requireHook("createDivider") { CursesNativeImplHooks.createDivider }.invoke(onTriggerRelayout)

    override fun createText(tagName: String, classPrefix: String): TextNativeImpl<*> =
        requireHook("createText") { CursesNativeImplHooks.createText }.invoke(tagName, classPrefix, onTriggerRelayout)

    override fun createMarkdownView(): MarkdownViewNativeImpl<*> =
        requireHook("createMarkdownView") { CursesNativeImplHooks.createMarkdownView }.invoke(onTriggerRelayout)

    override fun createImage(): ImageNativeImpl<*> =
        requireHook("createImage") { CursesNativeImplHooks.createImage }.invoke(onTriggerRelayout)

    override fun createTable(): TableNativeImpl<*> =
        requireHook("createTable") { CursesNativeImplHooks.createTable }.invoke(onTriggerRelayout)

    override fun createButton(classPrefix: String): ButtonNativeImpl<*> =
        requireHook("createButton") { CursesNativeImplHooks.createButton }.invoke(classPrefix, onTriggerRelayout)

    override fun createStyledButton(classPrefix: String): StyledButtonNativeImpl<*> =
        requireHook("createStyledButton") { CursesNativeImplHooks.createStyledButton }.invoke(classPrefix, onTriggerRelayout)

    override fun createDropdown(): DropdownNativeImpl<*> =
        requireHook("createDropdown") { CursesNativeImplHooks.createDropdown }.invoke(onTriggerRelayout)

    override fun createTextInput(multiline: Boolean): TextInputNativeImpl<*> =
        requireHook("createTextInput") { CursesNativeImplHooks.createTextInput }.invoke(multiline, onTriggerRelayout)

    override fun createStyledTextInput(multiline: Boolean, classPrefix: String): StyledTextInputNativeImpl<*> =
        requireHook("createStyledTextInput") { CursesNativeImplHooks.createStyledTextInput }.invoke(multiline, classPrefix, onTriggerRelayout)

    override fun createSelect(): SelectNativeImpl<*> =
        requireHook("createSelect") { CursesNativeImplHooks.createSelect }.invoke(onTriggerRelayout)

    override fun createCheckbox(switchStyle: Boolean, radioStyle: Boolean): CheckboxNativeImpl<*> =
        requireHook("createCheckbox") { CursesNativeImplHooks.createCheckbox }.invoke(switchStyle, radioStyle, onTriggerRelayout)

    override fun createRangeSlider(): RangeSliderNativeImpl<*> =
        requireHook("createRangeSlider") { CursesNativeImplHooks.createRangeSlider }.invoke(onTriggerRelayout)

    override fun createTab(closable: Boolean): TabNativeImpl<*> =
        requireHook("createTab") { CursesNativeImplHooks.createTab }.invoke(closable, onTriggerRelayout)

    override fun createTabContainer(): TabContainerNativeImpl<*> =
        requireHook("createTabContainer") { CursesNativeImplHooks.createTabContainer }.invoke(onTriggerRelayout)

    override fun createNavbar(): NavbarNativeImpl<*> =
        requireHook("createNavbar") { CursesNativeImplHooks.createNavbar }.invoke(onTriggerRelayout)

    override fun createBottomNavigationBar(): BottomNavigationBarNativeImpl<*> =
        requireHook("createBottomNavigationBar") { CursesNativeImplHooks.createBottomNavigationBar }.invoke(onTriggerRelayout)

    override fun createProgressBar(): ProgressBarNativeImpl<*> =
        requireHook("createProgressBar") { CursesNativeImplHooks.createProgressBar }.invoke(onTriggerRelayout)

    override fun createSpinner(): SpinnerNativeImpl<*> =
        requireHook("createSpinner") { CursesNativeImplHooks.createSpinner }.invoke(onTriggerRelayout)

    override fun createPopover(): PopoverNativeImpl<*> =
        requireHook("createPopover") { CursesNativeImplHooks.createPopover }.invoke(onTriggerRelayout)

    override fun createDialogWindow(): DialogWindowNativeImpl<*> =
        requireHook("createDialogWindow") { CursesNativeImplHooks.createDialogWindow }.invoke(onTriggerRelayout)

    override fun createFileBrowserDialog(): FileBrowserDialogNativeImpl =
        requireHook("createFileBrowserDialog") { CursesNativeImplHooks.createFileBrowserDialog }.invoke(onTriggerRelayout)

    override fun createStandardDialogs(): StandardDialogsNativeImpl =
        requireHook("createStandardDialogs") { CursesNativeImplHooks.createStandardDialogs }.invoke(onTriggerRelayout)

    override fun createLazyList(): LazyListNativeImpl<*> =
        requireHook("createLazyList") { CursesNativeImplHooks.createLazyList }.invoke(onTriggerRelayout)

    override fun createLazyGrid(): LazyGridNativeImpl<*> =
        requireHook("createLazyGrid") { CursesNativeImplHooks.createLazyGrid }.invoke(onTriggerRelayout)

    override fun createTreeView(): TreeViewNativeImpl<*> =
        requireHook("createTreeView") { CursesNativeImplHooks.createTreeView }.invoke(onTriggerRelayout)

    override fun createUiThreadDispatcher(): UiThreadDispatcherNativeImpl =
        DefaultUiThreadDispatcherNativeImpl(isSplitThreadingEnabled = true)

    override fun createPermissionManager(): PermissionManagerNativeImpl =
        CursesPermissionManagerNativeImpl()

    override fun createSystemTray(): SystemTrayNativeImpl =
        CursesSystemTrayNativeImpl()

    override fun createNotificationManager(): NotificationManagerNativeImpl =
        CursesNotificationManagerNativeImpl()

    override fun createNetworkMonitor(): NetworkMonitorNativeImpl =
        CursesNetworkMonitorNativeImpl()

    override fun createExtensionNativeImpl(component: AbstractComponent): NativeImpl<*>? =
        CursesNativeImplHooks.createExtensionNativeImpl?.invoke(component, onTriggerRelayout)

    private inline fun <T> requireHook(name: String, hookProvider: () -> T?): T {
        hookProvider()?.let { return it }
        CursesNativeImplHooks.ensureInstalled?.invoke()
        return hookProvider() ?: throw IllegalStateException(
            "CursesNativeImplHooks.$name is not registered yet; ensure the :curses widget implementation installer has run."
        )
    }

    private class CursesPermissionManagerNativeImpl : PermissionManagerNativeImpl {
        override var isDisposed: Boolean = false
            private set

        override fun checkPermission(permission: PermissionType): PermissionStatus =
            PermissionStatus.GRANTED

        override fun requestPermission(permission: PermissionType, onResult: (PermissionStatus) -> Unit) {
            onResult(PermissionStatus.GRANTED)
        }

        override fun dispose() {
            isDisposed = true
        }
    }

    private class CursesSystemTrayNativeImpl : SystemTrayNativeImpl {
        override var isDisposed: Boolean = false
            private set
        override val isSupported: Boolean = false
        override fun setIcon(iconPathOrUrl: String?) {}
        override fun setTooltip(tooltip: String?) {}
        override fun setBadgeText(badge: String?) {}
        override fun setContextMenu(menuImpl: ContextMenuNativeImpl<*>?) {}
        override fun setOnTrayIconClicked(listener: (() -> Unit)?) {}
        override fun dispose() {
            isDisposed = true
        }
    }

    private class CursesNotificationManagerNativeImpl : NotificationManagerNativeImpl {
        override var isDisposed: Boolean = false
            private set
        private val channels = linkedMapOf<String, NotificationChannel>()
        private val activeNotifications = linkedMapOf<String, Notification>()

        override fun registerChannel(channel: NotificationChannel) {
            channels[channel.id] = channel
        }

        override fun showNotification(notification: Notification, onActionClicked: ((String) -> Unit)?) {
            activeNotifications[notification.id] = notification
            CursesLauncher.lastNotificationText = buildString {
                append(notification.title)
                if (notification.body.isNotEmpty()) {
                    append(": ").append(notification.body)
                }
            }
            CursesLauncher.requestRepaint()
        }

        override fun cancelNotification(notificationId: String) {
            activeNotifications.remove(notificationId)
        }

        override fun dispose() {
            isDisposed = true
            channels.clear()
            activeNotifications.clear()
        }
    }

    private class CursesNetworkMonitorNativeImpl : NetworkMonitorNativeImpl {
        override var isDisposed: Boolean = false
            private set
        private var listener: ((Boolean) -> Unit)? = null

        override fun isOnline(): Boolean = true

        override fun setOnConnectivityChanged(listener: ((Boolean) -> Unit)?) {
            this.listener = listener
        }

        override fun dispose() {
            isDisposed = true
            listener = null
        }
    }
}
