package com.nexustools.genericui.component.shell

import com.nexustools.genericui.component.composite.Composite
import com.nexustools.genericui.component.dialog.DialogWindow
import com.nexustools.genericui.component.dock.PanelWindow
import com.nexustools.genericui.component.form.styled.StyledSlider
import com.nexustools.genericui.component.fragment.FragmentBundle
import com.nexustools.genericui.component.fragment.FragmentContainer
import com.nexustools.genericui.component.fragment.FragmentRegistry
import com.nexustools.genericui.component.fragment.IFragment
import com.nexustools.genericui.component.layout.Container
import com.nexustools.genericui.component.navigation.BottomNavigationBar
import com.nexustools.genericui.component.navigation.Navbar
import com.nexustools.genericui.core.AbstractComponent
import com.nexustools.genericui.core.AbstractContainer
import com.nexustools.genericui.core.GenericUI
import com.nexustools.genericui.core.NativeFactory
import com.nexustools.genericui.core.NativeImpl
import com.nexustools.genericui.enums.window.DisplayCutoutMode
import com.nexustools.genericui.enums.window.MenuBarDisplayMode
import com.nexustools.genericui.enums.window.WindowState
import com.nexustools.genericui.event.InputFocusManager
import com.nexustools.genericui.event.KeyEvent
import com.nexustools.genericui.event.KeyShortcut
import com.nexustools.genericui.event.KeyShortcutRegistry
import com.nexustools.genericui.event.PopupMouseCaptureManager
import com.nexustools.genericui.exception.MultipleWindowsUnsupportedException
import com.nexustools.genericui.exception.NativeUninitializedException
import com.nexustools.genericui.geometry.Rect
import com.nexustools.genericui.geometry.Size
import com.nexustools.genericui.nativeimpl.shell.WindowNativeImpl
import com.nexustools.genericui.style.css.CssStyleSheet
import com.nexustools.genericui.threading.GenericUiThreading
import com.nexustools.genericui.window.IWindow
import com.nexustools.genericui.window.OverlayTitleBarChromeState
import com.nexustools.genericui.window.TitleBar
import com.nexustools.genericui.window.TitleCapabilities
import com.nexustools.genericui.window.WindowChromePreference
import com.nexustools.genericui.window.WindowAspectRatioHelper
import com.nexustools.genericui.window.WindowConfiguration
import kotlin.concurrent.atomics.AtomicInt
import kotlin.math.roundToInt
import kotlin.reflect.KClass

/**
 * Top-level host window (`Window`).
 *
 * **Deferred Upward `NativeImpl` Resolution Root**:
 * - When [show] is called (or when the window is attached to a running [Application]), [isWindowShown] becomes `true`
 *   and [resolveActiveFactory] provides the active [NativeFactory] to all visible descendant components.
 * - While a [Window] is not yet shown, its children remain in lightweight Kotlin state (`nativeImpl == null`).
 *
 * **`TitleBar` Instruction Class & `MenuBar` Handling**:
 * - [setTitleBar] accepts a [TitleBar] instruction object (not a component).
 * - When neither `supportsCustomTitleBar` nor `supportsNavbarMenuBar` is enabled on the active [WindowNativeImpl],
 *   [setTitleBar] is a 0-CPU no-op and components inside [TitleBar] remain unattached (`nativeImpl == null`).
 * - When `titleBar.embedMenuBar == true` and `supportsEmbeddedMenuBarInTitleBar == true`, the `MenuBar` is embedded
 *   into the custom window titlebar; otherwise it is installed in the system/window menu bar slot.
 */
open class Window(
    title: String = "GenericUI",
    initialSize: Size? = null
) : AbstractContainer("window"), IWindow {
    init {
        htmlTag = "genericui:window"
    }

    override val windowId: String = "window-${nextWindowId()}"
    internal var secondaryOwnerWindow: IWindow? = null
    open override val ownerWindow: IWindow?
        get() = secondaryOwnerWindow

    internal var ExplicitFactory: NativeFactory? = null
    internal var realizedFactory: NativeFactory? = null
    final override var isWindowShown: Boolean = false
        private set
    private var windowVisibleState: Boolean = true
    private var headlessState: Boolean = false
    override val isHeadless: Boolean
        get() = headlessState
    private var hideRequestedBeforeInitialShow: Boolean = false
    internal var hasShownVisiblyOnce: Boolean = false
        private set
    internal var onBeforeFirstVisibleShow: ((NativeFactory?) -> Unit)? = null
    internal var onPersistentWindowStateChanged: ((immediate: Boolean) -> Unit)? = null
    internal var onFlushPersistentWindowState: (() -> Unit)? = null

    override var isVisible: Boolean
        get() = windowVisibleState
        set(value) {
            if (value) {
                if (!windowVisibleState) {
                    val promotingFromHeadless = headlessState
                    headlessState = false
                    windowVisibleState = true
                    hideRequestedBeforeInitialShow = false
                    if (!hasShownVisiblyOnce) {
                        hasShownVisiblyOnce = true
                        onBeforeFirstVisibleShow?.invoke(ExplicitFactory ?: GenericUI.activeFactory)
                    }
                    if (isWindowShown || ExplicitFactory != null || GenericUI.activeFactory != null) {
                        val impl = ensureNativeImpl() as? WindowNativeImpl<*>
                        if (impl != null) {
                            if (promotingFromHeadless) {
                                impl.setHeadlessMode(false)
                                impl.setTitle(titleState)
                                windowIconResState?.let { impl.setWindowIconResource(it) }
                                    ?: windowIconState?.let { impl.setWindowIcon(it) }
                                syncTitleBarAndMenuBarToNative(impl)
                                syncNavBarToNative(impl)
                                syncBottomNavToNative(impl)
                            }
                            if (fullscreenState || fullscreenElement != null) {
                                val target = fullscreenElement ?: contentContainer ?: this
                                val elImpl = if (target === this) impl else target.ensureNativeImpl()
                                impl.setAspectRatio(null)
                                syncNavBarToNative(impl)
                                syncBottomNavToNative(impl)
                                impl.setFullscreenElement(elImpl, cutoutModeState)
                            }
                            impl.setVisible(true)
                            impl.showWindow()
                        }
                    }
                }
            } else {
                hide()
            }
        }

    private var titleState: String = title
    private val windowTitleChangedListeners = mutableListOf<(String) -> Unit>()
    private val windowFocusChangedListeners = mutableListOf<(Boolean) -> Unit>()
    private var windowIconState: String? = null
    private var windowIconResState: com.nexustools.genericui.resources.ResourceID? = null
    private var positionXState: Int = 0
    private var positionYState: Int = 0
    private var sizeState: Size = initialSize ?: DEFAULT_INITIAL_SIZE
    internal var lastWindowedNormalSize: Size = initialSize ?: DEFAULT_INITIAL_SIZE
        private set
    internal var lastWindowedNormalPositionX: Int = 0
        private set
    internal var lastWindowedNormalPositionY: Int = 0
        private set
    internal var hasLastWindowedNormalPosition: Boolean = false
        private set
    internal var hasExplicitPosition: Boolean = false
        private set
    internal var hasExplicitSize: Boolean = (initialSize != null)
        private set
    internal var hasExplicitFullscreen: Boolean = false
        private set
    internal var hasExplicitWindowState: Boolean = false
        private set
    internal var suppressExplicitTracking: Boolean = false
        private set
    private var minWindowSizeState: Size? = null
    private var aspectRatioState: Double? = null
    private var isApplyingAspectRatioClamp: Boolean = false
    private var lastIssuedAspectClampSize: Size? = null
    private var windowStateVal: WindowState = WindowState.NORMAL
    internal var stateBeforeFullscreen: WindowState = WindowState.NORMAL
        private set
    private var fullscreenState: Boolean = false
    private var cutoutModeState: DisplayCutoutMode = DisplayCutoutMode.DEFAULT

    var fullscreenElement: AbstractComponent? = null
        private set

    open override val isClosable: Boolean = true
    open override val isMinimizable: Boolean = true
    open override val isMaximizable: Boolean = true
    open override val isResizable: Boolean = true
    open override val isModal: Boolean = false
    open override val isToolWindow: Boolean = false
    private var alwaysOnTopState: Boolean = false
    open override val isAlwaysOnTop: Boolean
        get() = winImpl?.isAlwaysOnTop() ?: alwaysOnTopState
    private var undecoratedState: Boolean = false
    open override val isUndecorated: Boolean
        get() = winImpl?.isUndecorated() ?: undecoratedState

    private var titleBarInstructions: TitleBar? = null
    private val attachedTitleBarComponents = mutableSetOf<AbstractComponent>()
    private val onTitleBarChangedListeners = mutableListOf<(TitleBar?) -> Unit>()
    private val onMenuBarChangedListeners = mutableListOf<(MenuBar?) -> Unit>()
    private var hasSyncedTitleBarOnce: Boolean = false
    private var lastSyncedTitleBarSignature: Long? = null
    private var lastTitleBarPropagatedStyleSheet: CssStyleSheet? = null
    private var pendingForceTitleBarSync: Boolean = false
    private var menuBar: MenuBar? = null
    var suppressMobileMenuBarNavbar: Boolean = false
        set(value) {
            if (field == value) return
            field = value
            winImpl?.setSuppressMobileMenuBarNavbar(value)
        }
    private var menuBarDisplayModeState: MenuBarDisplayMode = MenuBarDisplayMode.CLASSIC
    private var menuBarExpandedState: Boolean = false
    private var titleBarCenterContentState: AbstractComponent? = null
    private var navBar: Navbar? = null
    private var bottomNavigationBar: BottomNavigationBar? = null
    private var contentContainer: Container? = null
    private var _fragmentContainer: FragmentContainer? = null

    private var onResizeListener: ((WindowConfiguration) -> Unit)? = null
    private var onWindowStateChangedListener: ((WindowState) -> Unit)? = null
    private var lastObservedWindowState: WindowState = WindowState.NORMAL
    private var onFocusListener: ((Boolean) -> Unit)? = null
    private var onCloseRequestedListener: (() -> Boolean)? = null

    var enableSystemFullscreenShortcuts: Boolean = true

    val isApplePlatform: Boolean
        get() = (ExplicitFactory ?: resolveActiveFactory() ?: GenericUI.activeFactory)?.backendTarget?.isApple
            ?: (Application.findApplicationForWindow(this) ?: Application.current)?.isApple
            ?: com.nexustools.genericui.style.css.resolveHostDefaultBackendTarget().isApple

    private val _attachedPanelWindows = mutableListOf<PanelWindow>()
    val attachedPanelWindows: List<PanelWindow>
        get() = _attachedPanelWindows

    private val _attachedDialogWindows = mutableListOf<DialogWindow>()
    val attachedDialogWindows: List<DialogWindow>
        get() = _attachedDialogWindows

    override val childWindows: List<IWindow>
        get() = _attachedPanelWindows + _attachedDialogWindows

    open override val titleCapabilities: TitleCapabilities
        get() = winImpl?.getTitleCapabilities()
            ?: (ExplicitFactory ?: GenericUI.activeFactory)?.defaultTitleCapabilities
            ?: TitleCapabilities()

    final override var isWindowFocused: Boolean = false
        private set

    internal override fun canAcceptFocusForIsFocused(): Boolean = true

    var frontOrderSequence: Long = 0L
        internal set

    private val winImpl: WindowNativeImpl<*>?
        get() = typedNative()

    internal fun registerAttachedPanelWindow(panelWindow: PanelWindow) {
        if (panelWindow !== this && panelWindow !in _attachedPanelWindows) {
            _attachedPanelWindows.add(panelWindow)
        }
    }

    internal fun unregisterAttachedPanelWindow(panelWindow: PanelWindow) {
        _attachedPanelWindows.remove(panelWindow)
    }

    internal fun registerAttachedDialogWindow(dialogWindow: DialogWindow) {
        if (dialogWindow !in _attachedDialogWindows) {
            _attachedDialogWindows.add(dialogWindow)
        }
    }

    internal fun unregisterAttachedDialogWindow(dialogWindow: DialogWindow) {
        _attachedDialogWindows.remove(dialogWindow)
    }

    open override fun bringToFront() {
        val impl = winImpl
        if (!isWindowShown || impl == null) {
            throw NativeUninitializedException("Window", "bringToFront")
        }
        frontOrderSequence = nextFrontSequence()
        impl.bringToFront()
        if (_attachedPanelWindows.isNotEmpty()) {
            bringAttachedPanelWindowsToFront()
        }
        if (_attachedDialogWindows.isNotEmpty()) {
            bringAttachedDialogWindowsToFront()
        }
    }

    fun bringAttachedPanelWindowsToFront() {
        for (panelWin in _attachedPanelWindows.toList()) {
            if (panelWin.isVisible && panelWin.isWindowShown) {
                panelWin.bringToFront()
            }
        }
    }

    fun bringAttachedDialogWindowsToFront() {
        for (dialogWin in _attachedDialogWindows.toList()) {
            if (dialogWin.isVisible && dialogWin.isWindowShown) {
                dialogWin.bringToFront()
            }
        }
    }

    open override fun focus() {
        val impl = winImpl
        if (!isWindowShown || impl == null) {
            throw NativeUninitializedException("Window", "focus")
        }
        dispatchWindowFocusChanged(true)
    }

    private var isDispatchingWindowFocus: Boolean = false

    fun dispatchWindowFocusChanged(focused: Boolean) {
        if (isDispatchingWindowFocus) return
        isDispatchingWindowFocus = true
        try {
            isFocused = focused
            isWindowFocused = focused
            if (focused) {
                frontOrderSequence = nextFrontSequence()
                winImpl?.bringToFront()
                bringAttachedPanelWindowsToFront()
                bringAttachedDialogWindowsToFront()
            }
            onFocusListener?.invoke(focused)
            for (listener in windowFocusChangedListeners.toList()) {
                listener(focused)
            }
        } finally {
            isDispatchingWindowFocus = false
        }
    }

    override fun resolveActiveFactory(): NativeFactory? {
        if (!isWindowShown && ExplicitFactory == null) return null
        return ExplicitFactory ?: GenericUI.activeFactory
    }

    private fun resolveCapabilityFactory(operationName: String): NativeFactory =
        ExplicitFactory ?: resolveActiveFactory() ?: GenericUI.activeFactory
            ?: throw NativeUninitializedException("Window", operationName)

    override val supportsMultipleWindows: Boolean
        get() = resolveCapabilityFactory("supportsMultipleWindows").supportsMultipleWindows

    override val supportsDialogWindows: Boolean
        get() = resolveCapabilityFactory("supportsDialogWindows").supportsDialogWindows

    override fun canOpenAdditionalWindow(fragmentClass: KClass<out IFragment>): Boolean {
        val factory = resolveCapabilityFactory("canOpenAdditionalWindow")
        return factory.supportsMultipleWindows &&
            !FragmentRegistry.isDialogFragment(fragmentClass) &&
            FragmentRegistry.supportsMultipleWindows(fragmentClass)
    }

    /** Reified convenience for [canOpenAdditionalWindow]. */
    inline fun <reified T : IFragment> canOpenAdditionalWindow(): Boolean =
        canOpenAdditionalWindow(T::class)

    /** Reified convenience for [startFragment]. */
    inline fun <reified T : IFragment> startFragment(
        launchArgs: FragmentBundle? = null,
        openAdditionalWindow: Boolean = false,
        addToBackStack: Boolean = true,
        clearTask: Boolean = false
    ): T = startFragment(
        fragmentClass = T::class,
        launchArgs = launchArgs,
        openAdditionalWindow = openAdditionalWindow,
        addToBackStack = addToBackStack,
        clearTask = clearTask
    )

    /** Reified convenience for [startFragment] with key-value pair arguments. */
    inline fun <reified T : IFragment> startFragment(
        firstArg: Pair<String, Any?>,
        vararg extraArgs: Pair<String, Any?>,
        openAdditionalWindow: Boolean = false,
        addToBackStack: Boolean = true,
        clearTask: Boolean = false
    ): T = startFragment(
        fragmentClass = T::class,
        launchArgs = FragmentBundle.of(firstArg, *extraArgs),
        openAdditionalWindow = openAdditionalWindow,
        addToBackStack = addToBackStack,
        clearTask = clearTask
    )

    private fun isMobileBackendActive(): Boolean =
        (ExplicitFactory ?: GenericUI.activeFactory)?.backendTarget?.isMobile == true

    private fun shouldRestoreWindowedGeometryOnFullscreenExit(): Boolean =
        !isMobileBackendActive() || hasExplicitSize || aspectRatioState != null

    internal fun currentWindowConfigurationForDispatch(
        implOverride: WindowNativeImpl<*>? = winImpl
    ): WindowConfiguration? {
        val isFs = fullscreenState || windowStateVal == WindowState.FULLSCREEN
        if (implOverride != null) {
            val nativeCfg = implOverride.getCurrentWindowConfiguration()
            if (nativeCfg != null) {
                val resolved = if (windowStateVal != nativeCfg.windowState || isFs != nativeCfg.isFullscreen) {
                    nativeCfg.copy(windowState = windowStateVal, isFullscreen = isFs)
                } else {
                    nativeCfg
                }
                if (resolved.widthPx > 0 && resolved.heightPx > 0) {
                    return resolved
                }
            }
            if (sizeState.width > 0 && sizeState.height > 0) {
                return WindowConfiguration(
                    widthPx = sizeState.width,
                    heightPx = sizeState.height,
                    windowState = windowStateVal,
                    isFullscreen = isFs
                )
            }
            return null
        }
        if (isMobileBackendActive() && !hasExplicitSize) {
            return null
        }
        if (sizeState.width > 0 && sizeState.height > 0) {
            return WindowConfiguration(
                widthPx = sizeState.width,
                heightPx = sizeState.height,
                windowState = windowStateVal,
                isFullscreen = isFs
            )
        }
        return null
    }

    protected override fun createNativeImpl(factory: NativeFactory): WindowNativeImpl<*> =
        factory.createWindow()

    protected override fun resolveInitialNativeVisibility(): Boolean = windowVisibleState

    protected override fun onAttachNative(impl: NativeImpl<*>) {
        val wImpl = impl as? WindowNativeImpl<*>
        if (wImpl != null) {
            wImpl.setTitle(titleState)
            windowIconResState?.let { wImpl.setWindowIconResource(it) }
                ?: windowIconState?.let { wImpl.setWindowIcon(it) }
            minWindowSizeState?.let { wImpl.setMinWindowSize(it) }
            wImpl.setUndecorated(undecoratedState)
            wImpl.setAlwaysOnTop(alwaysOnTopState)
        }
        super.onAttachNative(impl)
        if (wImpl == null) return
        val isWindowedNormal = !fullscreenState && fullscreenElement == null && windowStateVal == WindowState.NORMAL
        wImpl.setAspectRatio(if (isWindowedNormal) aspectRatioState else null)
        if (hasExplicitPosition || hasLastWindowedNormalPosition) {
            wImpl.setWindowPosition(positionXState, positionYState)
        }
        if (!isMobileBackendActive() || hasExplicitSize) {
            wImpl.setWindowSize(sizeState)
        } else {
            val nativeSize = wImpl.getWindowSize()
            if (nativeSize.width > 0 && nativeSize.height > 0) {
                sizeState = nativeSize
                lastWindowedNormalSize = nativeSize
            }
        }
        if (windowVisibleState && (fullscreenState || fullscreenElement != null)) {
            val target = fullscreenElement ?: contentContainer ?: this
            val elImpl = if (target === this) wImpl else target.ensureNativeImpl()
            wImpl.setFullscreenElement(elImpl, cutoutModeState)
        } else {
            val nonFullscreenState = if (windowStateVal == WindowState.FULLSCREEN) {
                stateBeforeFullscreen
            } else {
                windowStateVal
            }
            wImpl.setWindowState(nonFullscreenState)
        }
        installNativeWindowResizeForwarder(wImpl)
        if (isMobileBackendActive() && !hasExplicitSize) {
            currentWindowConfigurationForDispatch(wImpl)?.let { cfg ->
                fragmentContainer?.onResize(cfg.widthDp, cfg.heightDp)
                fragmentContainer?.onConfigurationChanged(cfg)
            }
        }
        wImpl.setOnWindowMoved { x, y ->
            if (!windowVisibleState) return@setOnWindowMoved
            positionXState = x
            positionYState = y
            if (!fullscreenState && fullscreenElement == null && windowStateVal == WindowState.NORMAL) {
                lastWindowedNormalPositionX = x
                lastWindowedNormalPositionY = y
                hasLastWindowedNormalPosition = true
                if (hasShownVisiblyOnce && !suppressExplicitTracking) {
                    onPersistentWindowStateChanged?.invoke(false)
                }
            }
        }
        syncTitleBarAndMenuBarToNative(wImpl)
        syncNavBarToNative(wImpl)
        syncBottomNavToNative(wImpl)
        wImpl.setOnWindowFocusChanged { focused ->
            dispatchWindowFocusChanged(focused)
        }
        wImpl.setOnWindowCloseRequested(onCloseRequestedListener)
        wImpl.setOnShortcutKeyDown { event ->
            dispatchShortcutKeyDown(event)
        }
        for (panelWin in _attachedPanelWindows.toList()) {
            panelWin.syncToolModalAttachmentToNative()
        }
    }

    private fun dispatchObservedWindowState(state: WindowState) {
        if (lastObservedWindowState != state) {
            lastObservedWindowState = state
            onWindowStateChangedListener?.invoke(state)
        }
    }

    private fun installNativeWindowResizeForwarder(wImpl: WindowNativeImpl<*>) {
        wImpl.setOnWindowStateChanged { state ->
            if (!fullscreenState && state != WindowState.FULLSCREEN) {
                windowStateVal = state
            }
            dispatchObservedWindowState(state)
        }
        wImpl.setOnWindowResize { config ->
            if (!windowVisibleState && !headlessState) return@setOnWindowResize
            val prevFullscreenState = fullscreenState
            val prevWindowState = windowStateVal
            val prevSizeState = sizeState
            var effectiveConfig = config
            var exitedFullscreen = false
            if (config.isFullscreen && !fullscreenState) {
                lastIssuedAspectClampSize = null
                if (windowStateVal == WindowState.NORMAL) {
                    lastWindowedNormalSize = sizeState
                    if (hasExplicitPosition || hasLastWindowedNormalPosition) {
                        lastWindowedNormalPositionX = positionXState
                        lastWindowedNormalPositionY = positionYState
                        hasLastWindowedNormalPosition = true
                    }
                }
                stateBeforeFullscreen = windowStateVal
                fullscreenState = true
                windowStateVal = WindowState.FULLSCREEN
                wImpl.setAspectRatio(null)
                if (fullscreenElement == null) {
                    val target = contentContainer ?: this
                    fullscreenElement = target
                    target.updateFullscreenElementState(true, cutoutModeState)
                    if (target !== this) {
                        updateFullscreenElementState(true, cutoutModeState)
                    }
                }
                syncNavBarToNative(wImpl)
                syncBottomNavToNative(wImpl)
            } else if (!config.isFullscreen && (fullscreenState || fullscreenElement != null)) {
                exitedFullscreen = true
                lastIssuedAspectClampSize = null
                val prev = fullscreenElement
                fullscreenElement = null
                fullscreenState = false
                if (windowStateVal == WindowState.FULLSCREEN) {
                    windowStateVal = if (stateBeforeFullscreen == WindowState.FULLSCREEN) {
                        WindowState.NORMAL
                    } else {
                        stateBeforeFullscreen
                    }
                }
                prev?.updateFullscreenElementState(false, cutoutModeState)
                updateFullscreenElementState(false, cutoutModeState)
                if (wImpl.getFullscreenElement() != null) {
                    wImpl.setFullscreenElement(null, cutoutModeState)
                }
                syncNavBarToNative(wImpl)
                syncBottomNavToNative(wImpl)
                if (windowStateVal == WindowState.NORMAL) {
                    wImpl.setAspectRatio(aspectRatioState)
                    if (hasLastWindowedNormalPosition) {
                        positionXState = lastWindowedNormalPositionX
                        positionYState = lastWindowedNormalPositionY
                        wImpl.setWindowPosition(lastWindowedNormalPositionX, lastWindowedNormalPositionY)
                    }
                }
            } else if (!config.isFullscreen && config.windowState != WindowState.MINIMIZED && config.windowState != WindowState.FULLSCREEN) {
                if (windowStateVal == WindowState.NORMAL && config.windowState == WindowState.MAXIMIZED) {
                    lastWindowedNormalSize = sizeState
                    if (hasExplicitPosition || hasLastWindowedNormalPosition) {
                        lastWindowedNormalPositionX = positionXState
                        lastWindowedNormalPositionY = positionYState
                        hasLastWindowedNormalPosition = true
                    }
                }
                windowStateVal = config.windowState
            }

            val incomingSize = Size(config.widthPx, config.heightPx)
            val currentState = wImpl.getWindowState()
            val isWindowedNormal = !config.isFullscreen && currentState == WindowState.NORMAL
            val ratio = aspectRatioState
            val targetRestoreSize = if (
                shouldRestoreWindowedGeometryOnFullscreenExit() &&
                exitedFullscreen &&
                isWindowedNormal &&
                lastWindowedNormalSize.width > 0 &&
                lastWindowedNormalSize.height > 0
            ) {
                if (ratio != null) {
                    WindowAspectRatioHelper.clampClientSize(
                        size = lastWindowedNormalSize,
                        aspectRatio = ratio,
                        minSize = minWindowSizeState
                    )
                } else {
                    lastWindowedNormalSize
                }
            } else {
                null
            }

            if (
                targetRestoreSize != null &&
                !isApplyingAspectRatioClamp &&
                incomingSize != targetRestoreSize &&
                targetRestoreSize != lastIssuedAspectClampSize
            ) {
                sizeState = targetRestoreSize
                lastWindowedNormalSize = targetRestoreSize
                lastIssuedAspectClampSize = targetRestoreSize
                isApplyingAspectRatioClamp = true
                try {
                    wImpl.setWindowSize(targetRestoreSize)
                } finally {
                    isApplyingAspectRatioClamp = false
                }
                effectiveConfig = config.copy(
                    widthPx = targetRestoreSize.width,
                    heightPx = targetRestoreSize.height,
                    widthDp = if (config.densityScale > 0f && config.densityScale != 1f) {
                        (targetRestoreSize.width / config.densityScale).roundToInt().coerceAtLeast(1)
                    } else {
                        targetRestoreSize.width
                    },
                    heightDp = if (config.densityScale > 0f && config.densityScale != 1f) {
                        (targetRestoreSize.height / config.densityScale).roundToInt().coerceAtLeast(1)
                    } else {
                        targetRestoreSize.height
                    }
                )
            } else if (
                isWindowedNormal &&
                ratio != null &&
                !isApplyingAspectRatioClamp &&
                incomingSize.width > 0 &&
                incomingSize.height > 0 &&
                !WindowAspectRatioHelper.matchesAspectRatio(incomingSize, ratio, tolerancePx = 2)
            ) {
                val clamped = WindowAspectRatioHelper.enforceResizeDelta(
                    previousSize = sizeState,
                    requestedSize = incomingSize,
                    aspectRatio = ratio,
                    minSize = minWindowSizeState
                )
                if (clamped != lastIssuedAspectClampSize && clamped != incomingSize) {
                    sizeState = clamped
                    lastWindowedNormalSize = clamped
                    lastIssuedAspectClampSize = clamped
                    isApplyingAspectRatioClamp = true
                    try {
                        wImpl.setWindowSize(clamped)
                    } finally {
                        isApplyingAspectRatioClamp = false
                    }
                    effectiveConfig = config.copy(
                        widthPx = clamped.width,
                        heightPx = clamped.height,
                        widthDp = if (config.densityScale > 0f && config.densityScale != 1f) {
                            (clamped.width / config.densityScale).roundToInt().coerceAtLeast(1)
                        } else {
                            clamped.width
                        },
                        heightDp = if (config.densityScale > 0f && config.densityScale != 1f) {
                            (clamped.height / config.densityScale).roundToInt().coerceAtLeast(1)
                        } else {
                            clamped.height
                        }
                    )
                } else {
                    lastIssuedAspectClampSize = null
                    sizeState = incomingSize
                    lastWindowedNormalSize = incomingSize
                }
            } else {
                lastIssuedAspectClampSize = null
                sizeState = incomingSize
                if (isWindowedNormal) {
                    lastWindowedNormalSize = incomingSize
                }
            }
            if (hasShownVisiblyOnce && !suppressExplicitTracking) {
                val stateChanged = prevFullscreenState != fullscreenState || prevWindowState != windowStateVal
                val sizeChanged = prevSizeState != sizeState
                if (stateChanged) {
                    onPersistentWindowStateChanged?.invoke(true)
                } else if (sizeChanged && isWindowedNormal) {
                    onPersistentWindowStateChanged?.invoke(false)
                }
            }
            fragmentContainer?.onResize(effectiveConfig.widthDp, effectiveConfig.heightDp)
            fragmentContainer?.onConfigurationChanged(effectiveConfig)
            dispatchObservedWindowState(effectiveConfig.windowState)
            onResizeListener?.invoke(effectiveConfig)
        }
    }

    private fun computeTitleBarSyncSignature(tb: TitleBar, embedsComponents: Boolean): Long {
        var h = 17L
        fun mix(v: Long) {
            h = h * 31L + v
        }
        fun mixBool(b: Boolean) = mix(if (b) 1L else 0L)
        mixBool(embedsComponents)
        mixBool(tb.embedMenuBar)
        mixBool(tb.showWindowTitle)
        mixBool(tb.showWindowIcon)
        mix((tb.heightPx ?: -1).toLong())
        mix(tb.controlsPlacement.ordinal.toLong())
        mixBool(tb.customTitleBar)
        mixBool(tb.showMinimizeButton)
        mixBool(tb.showMaximizeButton)
        mixBool(tb.showCloseButton)
        mix((tb.iconPath?.hashCode() ?: 0).toLong())
        mix(tb.htmlTag.hashCode().toLong())
        fun mixList(list: List<AbstractComponent>, slotTag: Long) {
            mix(slotTag)
            mix(list.size.toLong())
            for (c in list) {
                mix(c.hashCode().toLong())
                mixBool(c.isVisible)
                mixBool(c.mountedInTitleBar)
            }
        }
        mixList(tb.leadingComponents, 101L)
        mixList(tb.centerComponents, 202L)
        mixList(tb.trailingComponents, 303L)
        return h
    }

    private fun detachStaleTitleBarComponents(keep: Set<AbstractComponent>) {
        if (attachedTitleBarComponents.isEmpty()) return
        val iter = attachedTitleBarComponents.iterator()
        while (iter.hasNext()) {
            val prev = iter.next()
            if (prev !in keep) {
                prev.mountedInTitleBar = false
                if (prev.parent === this) {
                    prev.parent = null
                }
                iter.remove()
            }
        }
    }

    private fun resolveActiveTitleBarStyleSheet(): CssStyleSheet? {
        return lastAppliedStyleSheet
            ?: contentContainer?.lastAppliedStyleSheet
            ?: fragmentContainer?.currentFragment?.lastAppliedStyleSheet
            ?: ((Application.findApplicationForWindow(this) as? Application) ?: Application.current)?.buildCombinedActiveStyleSheet()
    }

    private fun resolveTitleBarStyleViewportWidthPx(): Int {
        val w = sizeState.width
        return if (w > 0) w else DEFAULT_INITIAL_SIZE.width
    }

    private fun propagateStyleSheetToSubtreeIfNeeded(
        comp: AbstractComponent,
        sheet: CssStyleSheet,
        viewportWidthPx: Int,
        forceRootApply: Boolean
    ) {
        if (forceRootApply || comp.lastAppliedStyleSheet == null) {
            comp.applyStyleSheet(sheet, viewportWidthPx)
            return
        }
        if (comp is AbstractContainer) {
            for (child in comp.children.toList()) {
                propagateStyleSheetToSubtreeIfNeeded(child, sheet, viewportWidthPx, forceRootApply = false)
            }
        }
    }

    private fun propagateActiveStyleSheetToTitleBar(
        tb: TitleBar,
        sheet: CssStyleSheet?,
        forceRootApply: Boolean
    ) {
        if (sheet == null) return
        val viewportWidthPx = resolveTitleBarStyleViewportWidthPx()
        val sheetChanged = lastTitleBarPropagatedStyleSheet !== sheet
        val comps = tb.leadingComponents + tb.centerComponents + tb.trailingComponents
        for (comp in comps) {
            propagateStyleSheetToSubtreeIfNeeded(
                comp = comp,
                sheet = sheet,
                viewportWidthPx = viewportWidthPx,
                forceRootApply = forceRootApply || sheetChanged
            )
        }
        lastTitleBarPropagatedStyleSheet = sheet
    }

    private fun syncTitleBarAndMenuBarToNative(impl: WindowNativeImpl<*>) {
        val tb = titleBarInstructions
        val caps = titleCapabilities
        val embedsComponents = caps.canEmbedComponentsInTitleBar
        tb?.setHostEmbedsComponents(embedsComponents)
        val supportsTitleBar = impl.supportsCustomTitleBar || impl.supportsNavbarMenuBar || impl.supportsMobileNavbarMenuBar
        if (supportsTitleBar && tb != null) {
            val allComps = tb.leadingComponents + tb.centerComponents + tb.trailingComponents
            val nextSet = allComps.toSet()
            detachStaleTitleBarComponents(nextSet)
            val activeSheet = resolveActiveTitleBarStyleSheet()
            val sheetChanged = activeSheet != null && lastTitleBarPropagatedStyleSheet !== activeSheet
            val viewportWidthPx = resolveTitleBarStyleViewportWidthPx()
            for (comp in allComps) {
                val prevParent = comp.parent
                if (prevParent is AbstractContainer && prevParent !== this) {
                    prevParent.removeChild(comp)
                }
                if (comp.parent == null || comp.parent !== this) {
                    comp.parent = this
                }
                val newlyAttached = attachedTitleBarComponents.add(comp)
                comp.mountedInTitleBar = embedsComponents
                if (activeSheet != null) {
                    propagateStyleSheetToSubtreeIfNeeded(
                        comp = comp,
                        sheet = activeSheet,
                        viewportWidthPx = viewportWidthPx,
                        forceRootApply = newlyAttached || sheetChanged
                    )
                }
                if (comp.isVisible) {
                    comp.ensureNativeImpl()
                }
            }
            if (activeSheet != null) {
                lastTitleBarPropagatedStyleSheet = activeSheet
            }
            val nextSignature = computeTitleBarSyncSignature(tb, embedsComponents)
            val forceSync = pendingForceTitleBarSync
            pendingForceTitleBarSync = false
            if (!hasSyncedTitleBarOnce || forceSync || lastSyncedTitleBarSignature != nextSignature) {
                hasSyncedTitleBarOnce = true
                lastSyncedTitleBarSignature = nextSignature
                impl.applyTitleBarInstructions(tb)
            }
        } else {
            detachStaleTitleBarComponents(emptySet())
            lastTitleBarPropagatedStyleSheet = null
            val forceSync = pendingForceTitleBarSync
            pendingForceTitleBarSync = false
            if (!hasSyncedTitleBarOnce || forceSync || lastSyncedTitleBarSignature != null) {
                hasSyncedTitleBarOnce = true
                lastSyncedTitleBarSignature = null
                impl.applyTitleBarInstructions(null)
            }
        }

        val mb = menuBar
        if (mb != null) {
            mb.parent = this
            val mbImpl = mb.ensureNativeImpl() as? com.nexustools.genericui.nativeimpl.shell.MenuBarNativeImpl<*>
            impl.setMenuBarNative(mbImpl)
        } else {
            impl.setMenuBarNative(null)
        }
        impl.setSuppressMobileMenuBarNavbar(suppressMobileMenuBarNavbar)

        val effectiveMode = effectiveMenuBarDisplayMode
        impl.setMenuBarDisplayMode(effectiveMode)
        impl.setMenuBarExpanded(
            effectiveMode == MenuBarDisplayMode.EXPANDABLE_IN_TITLEBAR && menuBarExpandedState
        )

        val centerContent = titleBarCenterContentState
        if (
            centerContent != null &&
            effectiveMode == MenuBarDisplayMode.EXPANDABLE_IN_TITLEBAR &&
            caps.canEmbedComponentsInTitleBar &&
            caps.supportsTitleBarIntegration
        ) {
            val prevParent = centerContent.parent
            if (prevParent is AbstractContainer && prevParent !== this) {
                prevParent.removeChild(centerContent)
            }
            if (centerContent.parent !== this) {
                centerContent.parent = this
            }
            centerContent.mountedInTitleBar = true
            val activeSheet = resolveActiveTitleBarStyleSheet()
            if (activeSheet != null) {
                propagateStyleSheetToSubtreeIfNeeded(
                    comp = centerContent,
                    sheet = activeSheet,
                    viewportWidthPx = resolveTitleBarStyleViewportWidthPx(),
                    forceRootApply = false
                )
            }
            impl.setTitleBarCenterContent(if (centerContent.isVisible) centerContent.ensureNativeImpl() else null)
        } else {
            if (centerContent != null) {
                centerContent.mountedInTitleBar = false
            }
            impl.setTitleBarCenterContent(null)
        }
    }

    internal override fun applyStyleSheetWalk(
        styleSheet: CssStyleSheet,
        viewportWidthPx: Int,
        walkSheet: CssStyleSheet,
        activeFactory: NativeFactory?,
        isDark: Boolean,
        mediaBucket: Int,
        refOldWidthPx: Int,
        mediaMode: Int,
        targetClasses: Set<String>,
        targetIds: Set<String>,
        targetTags: Set<String>,
        targetAncestorClasses: Set<String>,
        targetAncestorIds: Set<String>,
        targetAncestorTags: Set<String>,
        inInvalidatedAncestorSubtree: Boolean
    ) {
        super.applyStyleSheetWalk(
            styleSheet, viewportWidthPx, walkSheet, activeFactory, isDark,
            mediaBucket, refOldWidthPx, mediaMode, targetClasses, targetIds, targetTags,
            targetAncestorClasses, targetAncestorIds, targetAncestorTags, inInvalidatedAncestorSubtree
        )
        val tb = titleBarInstructions ?: return
        val tbComps = tb.leadingComponents + tb.centerComponents + tb.trailingComponents
        if (tbComps.isEmpty()) return
        for (comp in tbComps) {
            comp.applyStyleSheetWalk(
                styleSheet, viewportWidthPx, walkSheet, activeFactory, isDark,
                mediaBucket, refOldWidthPx, mediaMode, targetClasses, targetIds, targetTags,
                targetAncestorClasses, targetAncestorIds, targetAncestorTags, inInvalidatedAncestorSubtree
            )
        }
        lastTitleBarPropagatedStyleSheet = styleSheet
        val impl = winImpl ?: return
        if (impl.supportsCustomTitleBar || impl.supportsNavbarMenuBar || impl.supportsMobileNavbarMenuBar) {
            pendingForceTitleBarSync = true
            syncTitleBarAndMenuBarToNative(impl)
        }
    }

    private fun syncNavBarToNative(impl: WindowNativeImpl<*>) {
        val nb = navBar
        if (nb != null && !fullscreenState) {
            nb.parent = this
            impl.setNavBarNative(nb.ensureNativeImpl())
        } else {
            impl.setNavBarNative(null)
        }
    }

    private fun syncBottomNavToNative(impl: WindowNativeImpl<*>) {
        val bnb = bottomNavigationBar
        if (bnb != null && !fullscreenState) {
            bnb.parent = this
            impl.setBottomNavigationBarNative(bnb.ensureNativeImpl())
        } else {
            impl.setBottomNavigationBarNative(null)
        }
    }

    override fun setTitle(title: String) {
        titleState = title
        winImpl?.setTitle(title)
        for (listener in windowTitleChangedListeners.toList()) {
            listener(title)
        }
    }

    override fun addOnWindowTitleChanged(listener: (String) -> Unit) {
        if (!windowTitleChangedListeners.contains(listener)) {
            windowTitleChangedListeners.add(listener)
        }
    }

    override fun removeOnWindowTitleChanged(listener: (String) -> Unit) {
        windowTitleChangedListeners.remove(listener)
    }

    override fun getTitle(): String = winImpl?.getTitle() ?: titleState

    override fun getWindowIcon(): String? =
        windowIconState ?: windowIconResState?.let { com.nexustools.genericui.resources.ResourceResolver.getUrl(it) }

    fun getWindowIconResource(): com.nexustools.genericui.resources.ResourceID? = windowIconResState

    override fun setWindowIcon(iconPathOrSvg: String?) {
        windowIconResState = null
        windowIconState = iconPathOrSvg
        winImpl?.setWindowIcon(iconPathOrSvg)
    }

    override fun setWindowIcon(resId: com.nexustools.genericui.resources.ResourceID) {
        windowIconResState = resId
        windowIconState = null
        winImpl?.setWindowIconResource(resId)
    }

    open override fun setAlwaysOnTop(alwaysOnTop: Boolean) {
        alwaysOnTopState = alwaysOnTop
        winImpl?.setAlwaysOnTop(alwaysOnTop)
    }

    open override fun setUndecorated(undecorated: Boolean) {
        undecoratedState = undecorated
        winImpl?.setUndecorated(undecorated)
    }

    open override fun setWindowChromePreference(preference: WindowChromePreference) {
        winImpl?.setWindowChromePreference(preference)
    }

    open override fun syncOverlayTitleBarChrome(state: OverlayTitleBarChromeState?) {
        winImpl?.syncOverlayTitleBarChrome(state)
    }

    open override fun setOnNativeTitleBarHoverChanged(listener: ((Boolean) -> Unit)?) {
        winImpl?.setOnNativeTitleBarHoverChanged(listener)
    }

    open override fun performTitleBarDoubleClick(): Boolean =
        winImpl?.performTitleBarDoubleClick() ?: false

    open override fun startSystemMove() {
        val impl = winImpl
        if (!isWindowShown || impl == null) {
            throw NativeUninitializedException("Window", "startSystemMove")
        }
        impl.startSystemMove()
    }

    override fun getAspectRatio(): Double? = aspectRatioState

    override fun setAspectRatio(aspectRatio: Double?) {
        WindowAspectRatioHelper.validateAspectRatio(aspectRatio)
        aspectRatioState = aspectRatio
        val isWindowedNormal = (getWindowState() == WindowState.NORMAL) && !isFullscreen()
        if (aspectRatio != null) {
            lastWindowedNormalSize = WindowAspectRatioHelper.clampClientSize(
                size = lastWindowedNormalSize,
                aspectRatio = aspectRatio,
                minSize = minWindowSizeState
            )
        }
        if (isWindowedNormal) {
            winImpl?.setAspectRatio(aspectRatio)
            if (aspectRatio != null) {
                val clamped = WindowAspectRatioHelper.clampClientSize(
                    size = sizeState,
                    aspectRatio = aspectRatio,
                    minSize = minWindowSizeState
                )
                lastWindowedNormalSize = clamped
                if (clamped != sizeState) {
                    sizeState = clamped
                    isApplyingAspectRatioClamp = true
                    try {
                        winImpl?.setWindowSize(clamped)
                    } finally {
                        isApplyingAspectRatioClamp = false
                    }
                }
            }
        } else {
            winImpl?.setAspectRatio(null)
        }
    }

    override fun setWindowSize(size: Size) {
        if (!suppressExplicitTracking) {
            hasExplicitSize = true
        }
        val min = minWindowSizeState
        val minClamped = if (min != null) {
            Size(maxOf(size.width, min.width), maxOf(size.height, min.height))
        } else {
            size
        }
        val isWindowedNormal = (getWindowState() == WindowState.NORMAL) && !isFullscreen()
        val finalSize = if (isWindowedNormal && aspectRatioState != null) {
            WindowAspectRatioHelper.clampClientSize(minClamped, aspectRatioState, min)
        } else {
            minClamped
        }
        sizeState = finalSize
        if (isWindowedNormal) {
            lastWindowedNormalSize = finalSize
        }
        isApplyingAspectRatioClamp = true
        try {
            winImpl?.setWindowSize(finalSize)
        } finally {
            isApplyingAspectRatioClamp = false
        }
        if (hasShownVisiblyOnce && windowVisibleState && !suppressExplicitTracking && isWindowedNormal) {
            onPersistentWindowStateChanged?.invoke(false)
        }
    }

    override fun getWindowSize(): Size = winImpl?.getWindowSize() ?: sizeState

    fun setWindowPosition(x: Int, y: Int) {
        if (!suppressExplicitTracking) {
            hasExplicitPosition = true
        }
        positionXState = x
        positionYState = y
        if (getWindowState() == WindowState.NORMAL && !isFullscreen()) {
            lastWindowedNormalPositionX = x
            lastWindowedNormalPositionY = y
            hasLastWindowedNormalPosition = true
        }
        winImpl?.setWindowPosition(x, y)
        if (hasShownVisiblyOnce && windowVisibleState && !suppressExplicitTracking && getWindowState() == WindowState.NORMAL && !isFullscreen()) {
            onPersistentWindowStateChanged?.invoke(false)
        }
    }

    override fun getMinWindowSize(): Size? = winImpl?.getMinWindowSize() ?: minWindowSizeState

    override fun setMinWindowSize(minSize: Size?) {
        minWindowSizeState = minSize
        winImpl?.setMinWindowSize(minSize)
        if (minSize != null) {
            val minClamped = Size(
                maxOf(sizeState.width, minSize.width),
                maxOf(sizeState.height, minSize.height)
            )
            val isWindowedNormal = (getWindowState() == WindowState.NORMAL) && !isFullscreen()
            val clamped = if (isWindowedNormal && aspectRatioState != null) {
                WindowAspectRatioHelper.clampClientSize(minClamped, aspectRatioState, minSize)
            } else {
                minClamped
            }
            if (isWindowedNormal && aspectRatioState != null) {
                lastWindowedNormalSize = WindowAspectRatioHelper.clampClientSize(
                    size = Size(
                        maxOf(lastWindowedNormalSize.width, minSize.width),
                        maxOf(lastWindowedNormalSize.height, minSize.height)
                    ),
                    aspectRatio = aspectRatioState,
                    minSize = minSize
                )
            }
            if (clamped != sizeState) {
                sizeState = clamped
                isApplyingAspectRatioClamp = true
                try {
                    winImpl?.setWindowSize(clamped)
                } finally {
                    isApplyingAspectRatioClamp = false
                }
            }
        }
    }

    override var windowBounds: Rect
        get() {
            val sz = getWindowSize()
            val impl = winImpl
            if (impl != null && windowVisibleState && impl.hasExplicitWindowPosition() &&
                !isFullscreen() && getWindowState() == WindowState.NORMAL
            ) {
                val pt = impl.getWindowPosition()
                positionXState = pt.x.toInt()
                positionYState = pt.y.toInt()
            }
            return Rect(positionXState, positionYState, sz.width, sz.height)
        }
        set(value) {
            setWindowPosition(value.x, value.y)
            setWindowSize(Size(value.width, value.height))
        }

    override fun setWindowState(state: WindowState) {
        if (state == WindowState.FULLSCREEN) {
            setFullscreen(true)
            return
        }
        if (!suppressExplicitTracking) {
            hasExplicitWindowState = true
        }
        val prevState = windowStateVal
        if (prevState == WindowState.NORMAL && !isFullscreen() && state != WindowState.NORMAL) {
            lastWindowedNormalSize = sizeState
            if (hasExplicitPosition || hasLastWindowedNormalPosition) {
                lastWindowedNormalPositionX = positionXState
                lastWindowedNormalPositionY = positionYState
                hasLastWindowedNormalPosition = true
            }
        }
        if (isFullscreen() && state != WindowState.FULLSCREEN) {
            stateBeforeFullscreen = state
            windowStateVal = state
            exitElementFullscreen()
            return
        }
        windowStateVal = state
        dispatchObservedWindowState(state)
        val isWindowedNormal = (state == WindowState.NORMAL) && !isFullscreen()
        if (!isWindowedNormal) {
            winImpl?.setAspectRatio(null)
        }
        winImpl?.setWindowState(state)
        if (isWindowedNormal) {
            winImpl?.setAspectRatio(aspectRatioState)
            val restored = if (aspectRatioState != null) {
                WindowAspectRatioHelper.clampClientSize(lastWindowedNormalSize, aspectRatioState, minWindowSizeState)
            } else {
                lastWindowedNormalSize
            }
            if (restored != sizeState && prevState == WindowState.MAXIMIZED) {
                sizeState = restored
                isApplyingAspectRatioClamp = true
                try {
                    winImpl?.setWindowSize(restored)
                } finally {
                    isApplyingAspectRatioClamp = false
                }
            }
        }
        if (hasShownVisiblyOnce && windowVisibleState && !suppressExplicitTracking) {
            onPersistentWindowStateChanged?.invoke(true)
        }
    }

    override fun getWindowState(): WindowState = winImpl?.getWindowState() ?: windowStateVal

    fun requestElementFullscreen(
        element: AbstractComponent,
        cutoutMode: DisplayCutoutMode = DisplayCutoutMode.SHORT_EDGES
    ) {
        val wasAlreadyFullscreen = fullscreenState && fullscreenElement === element && cutoutModeState == cutoutMode
        if (!suppressExplicitTracking) {
            hasExplicitFullscreen = true
        }
        val prev = fullscreenElement
        if (prev != null && prev !== element) {
            prev.updateFullscreenElementState(false, cutoutMode)
        }
        if (!fullscreenState) {
            stateBeforeFullscreen = windowStateVal
            if (windowStateVal == WindowState.NORMAL) {
                lastWindowedNormalSize = sizeState
                if (hasExplicitPosition || hasLastWindowedNormalPosition) {
                    lastWindowedNormalPositionX = positionXState
                    lastWindowedNormalPositionY = positionYState
                    hasLastWindowedNormalPosition = true
                }
            }
        }
        fullscreenElement = element
        fullscreenState = true
        windowStateVal = WindowState.FULLSCREEN
        cutoutModeState = cutoutMode
        if (windowVisibleState) {
            winImpl?.let { impl ->
                val elImpl = if (element === this) impl else element.ensureNativeImpl()
                impl.setAspectRatio(null)
                syncNavBarToNative(impl)
                syncBottomNavToNative(impl)
                impl.setFullscreenElement(elImpl, cutoutMode)
            }
        }
        dispatchObservedWindowState(windowStateVal)
        element.updateFullscreenElementState(true, cutoutMode)
        if (element !== this) {
            updateFullscreenElementState(true, cutoutMode)
        }
        if (windowVisibleState && !wasAlreadyFullscreen && hasShownVisiblyOnce && !suppressExplicitTracking) {
            onPersistentWindowStateChanged?.invoke(true)
        }
    }

    fun exitElementFullscreen() {
        val wasFullscreen = fullscreenState || fullscreenElement != null || windowStateVal == WindowState.FULLSCREEN || (winImpl?.isFullscreen() == true)
        if (!wasFullscreen) {
            if (!suppressExplicitTracking) {
                hasExplicitFullscreen = true
            }
            return
        }
        if (!suppressExplicitTracking) {
            hasExplicitFullscreen = true
        }
        val prev = fullscreenElement
        fullscreenElement = null
        fullscreenState = false
        if (windowStateVal == WindowState.FULLSCREEN) {
            windowStateVal = if (stateBeforeFullscreen == WindowState.FULLSCREEN) {
                WindowState.NORMAL
            } else {
                stateBeforeFullscreen
            }
        }
        val impl = winImpl
        if (impl != null && windowVisibleState) {
            syncNavBarToNative(impl)
            syncBottomNavToNative(impl)
            impl.setFullscreenElement(null, cutoutModeState)
            if (windowStateVal == WindowState.NORMAL) {
                impl.setAspectRatio(aspectRatioState)
                if (shouldRestoreWindowedGeometryOnFullscreenExit()) {
                    if (hasLastWindowedNormalPosition) {
                        positionXState = lastWindowedNormalPositionX
                        positionYState = lastWindowedNormalPositionY
                        impl.setWindowPosition(lastWindowedNormalPositionX, lastWindowedNormalPositionY)
                    }
                    val restored = if (aspectRatioState != null) {
                        WindowAspectRatioHelper.clampClientSize(lastWindowedNormalSize, aspectRatioState, minWindowSizeState)
                    } else {
                        lastWindowedNormalSize
                    }
                    sizeState = restored
                    isApplyingAspectRatioClamp = true
                    try {
                        impl.setWindowSize(restored)
                    } finally {
                        isApplyingAspectRatioClamp = false
                    }
                }
            } else {
                impl.setWindowState(windowStateVal)
            }
        } else if (shouldRestoreWindowedGeometryOnFullscreenExit() && windowStateVal == WindowState.NORMAL) {
            if (hasLastWindowedNormalPosition) {
                positionXState = lastWindowedNormalPositionX
                positionYState = lastWindowedNormalPositionY
                impl?.setWindowPosition(lastWindowedNormalPositionX, lastWindowedNormalPositionY)
            }
            sizeState = if (aspectRatioState != null) {
                WindowAspectRatioHelper.clampClientSize(lastWindowedNormalSize, aspectRatioState, minWindowSizeState)
            } else {
                lastWindowedNormalSize
            }
        }
        prev?.updateFullscreenElementState(false, cutoutModeState)
        updateFullscreenElementState(false, cutoutModeState)
        dispatchObservedWindowState(windowStateVal)
        if (wasFullscreen && hasShownVisiblyOnce && windowVisibleState && !suppressExplicitTracking) {
            onPersistentWindowStateChanged?.invoke(true)
        }
    }

    override fun setFullscreen(fullscreen: Boolean, cutoutMode: DisplayCutoutMode) {
        if (fullscreen) {
            requestElementFullscreen(fullscreenElement ?: contentContainer ?: this, cutoutMode)
        } else {
            exitElementFullscreen()
        }
    }

    override fun isFullscreen(): Boolean {
        val impl = winImpl
        return if (impl != null && windowVisibleState) {
            impl.isFullscreen()
        } else {
            fullscreenState || fullscreenElement != null
        }
    }

    open override fun setTitleBar(titleBar: TitleBar?) {
        val old = titleBarInstructions
        old?.onHostInstructionsChanged = null
        old?.onInstructionsChanged = null
        if (old !== titleBar) {
            old?.setHostEmbedsComponents(false)
            pendingForceTitleBarSync = true
        }
        titleBarInstructions = titleBar
        titleBar?.setHostEmbedsComponents(titleCapabilities.canEmbedComponentsInTitleBar)
        titleBar?.onHostInstructionsChanged = {
            pendingForceTitleBarSync = true
            winImpl?.let { syncTitleBarAndMenuBarToNative(it) }
        }
        winImpl?.let { syncTitleBarAndMenuBarToNative(it) }
        if (onTitleBarChangedListeners.isNotEmpty()) {
            for (listener in onTitleBarChangedListeners.toList()) {
                listener.invoke(titleBar)
            }
        }
    }

    internal fun addOnTitleBarChangedListener(listener: (TitleBar?) -> Unit) {
        if (listener !in onTitleBarChangedListeners) {
            onTitleBarChangedListeners.add(listener)
        }
    }

    internal fun removeOnTitleBarChangedListener(listener: (TitleBar?) -> Unit) {
        onTitleBarChangedListeners.remove(listener)
    }

    /**
     * Re-applies active stylesheets and native [TitleBar] instructions for embedded components.
     */
    fun refreshTitleBar() {
        pendingForceTitleBarSync = true
        winImpl?.let { syncTitleBarAndMenuBarToNative(it) }
    }

    override fun getTitleBar(): TitleBar? = titleBarInstructions

    fun setMenuBar(menuBar: MenuBar?) {
        this.menuBar = menuBar
        winImpl?.let { syncTitleBarAndMenuBarToNative(it) }
        if (onMenuBarChangedListeners.isNotEmpty()) {
            for (listener in onMenuBarChangedListeners.toList()) {
                listener.invoke(menuBar)
            }
        }
    }

    internal fun addOnMenuBarChangedListener(listener: (MenuBar?) -> Unit) {
        if (listener !in onMenuBarChangedListeners) {
            onMenuBarChangedListeners.add(listener)
        }
    }

    internal fun removeOnMenuBarChangedListener(listener: (MenuBar?) -> Unit) {
        onMenuBarChangedListeners.remove(listener)
    }

    fun getMenuBar(): MenuBar? = menuBar

    /**
     * Requested [MenuBarDisplayMode] for this window's [MenuBar].
     * Defaults to [MenuBarDisplayMode.CLASSIC]. Use [effectiveMenuBarDisplayMode] to inspect the
     * mode actually applied after capability checks against [titleCapabilities].
     */
    var menuBarDisplayMode: MenuBarDisplayMode
        get() = menuBarDisplayModeState
        set(value) {
            if (menuBarDisplayModeState == value) return
            menuBarDisplayModeState = value
            if (effectiveMenuBarDisplayMode != MenuBarDisplayMode.EXPANDABLE_IN_TITLEBAR) {
                menuBarExpandedState = false
            }
            winImpl?.let { syncTitleBarAndMenuBarToNative(it) }
        }

    /**
     * Effective [MenuBarDisplayMode] after checking [TitleCapabilities.supportsExpandableMenuBarInTitleBar].
     * Always falls back cleanly to [MenuBarDisplayMode.CLASSIC] on backends without titlebar integration support.
     */
    val effectiveMenuBarDisplayMode: MenuBarDisplayMode
        get() = when (menuBarDisplayModeState) {
            MenuBarDisplayMode.CLASSIC -> MenuBarDisplayMode.CLASSIC
            MenuBarDisplayMode.EXPANDABLE_IN_TITLEBAR,
            MenuBarDisplayMode.AUTO ->
                if (titleCapabilities.supportsExpandableMenuBarInTitleBar) {
                    MenuBarDisplayMode.EXPANDABLE_IN_TITLEBAR
                } else {
                    MenuBarDisplayMode.CLASSIC
                }
        }

    /**
     * Whether the compact expandable menu bar inside the titlebar is currently expanded.
     * Always returns `false` when [effectiveMenuBarDisplayMode] is [MenuBarDisplayMode.CLASSIC].
     */
    val isMenuBarExpanded: Boolean
        get() = effectiveMenuBarDisplayMode == MenuBarDisplayMode.EXPANDABLE_IN_TITLEBAR && menuBarExpandedState

    /**
     * Expands or collapses the menu bar when [effectiveMenuBarDisplayMode] is
     * [MenuBarDisplayMode.EXPANDABLE_IN_TITLEBAR]. No-ops cleanly in [MenuBarDisplayMode.CLASSIC] fallback mode.
     */
    fun setMenuBarExpanded(expanded: Boolean) {
        val next = if (effectiveMenuBarDisplayMode == MenuBarDisplayMode.EXPANDABLE_IN_TITLEBAR) expanded else false
        if (menuBarExpandedState == next) return
        menuBarExpandedState = next
        winImpl?.let { syncTitleBarAndMenuBarToNative(it) }
    }

    /**
     * Toggles the expanded/collapsed state of the expandable titlebar menu bar and returns the resulting state.
     * Returns `false` when [effectiveMenuBarDisplayMode] is [MenuBarDisplayMode.CLASSIC].
     */
    fun toggleMenuBarExpanded(): Boolean {
        if (effectiveMenuBarDisplayMode != MenuBarDisplayMode.EXPANDABLE_IN_TITLEBAR) {
            menuBarExpandedState = false
            return false
        }
        val next = !menuBarExpandedState
        menuBarExpandedState = next
        winImpl?.let { syncTitleBarAndMenuBarToNative(it) }
        return next
    }

    /**
     * Optional centered toolbar content displayed in the titlebar when
     * [effectiveMenuBarDisplayMode] is [MenuBarDisplayMode.EXPANDABLE_IN_TITLEBAR] and the backend
     * supports titlebar component embedding.
     */
    val titleBarCenterContent: AbstractComponent?
        get() = titleBarCenterContentState

    /** Sets the optional centered toolbar component for expandable titlebar mode. */
    fun setTitleBarCenterContent(component: AbstractComponent?) {
        val previous = titleBarCenterContentState
        if (previous === component) return
        titleBarCenterContentState = component
        if (previous != null) {
            previous.mountedInTitleBar = false
            if (previous.parent === this) {
                previous.parent = null
            }
        }
        winImpl?.let { syncTitleBarAndMenuBarToNative(it) }
    }

    fun setNavBar(navBar: Navbar?) {
        this.navBar = navBar
        winImpl?.let { syncNavBarToNative(it) }
    }

    fun getNavBar(): Navbar? = navBar

    fun setBottomNavigationBar(bottomNav: BottomNavigationBar?) {
        this.bottomNavigationBar = bottomNav
        winImpl?.let { syncBottomNavToNative(it) }
    }

    fun getBottomNavigationBar(): BottomNavigationBar? = bottomNavigationBar

    override fun setContent(container: Container) {
        val replacingDifferent = contentContainer !== container
        if (replacingDifferent) {
            contentContainer?.let { removeChild(it) }
        }
        if (container is com.nexustools.genericui.component.fragment.Fragment) {
            container.htmlTag = "genericui:fragment"
        } else {
            container.htmlTag = "genericui:app"
        }
        contentContainer = container
        if (container is FragmentContainer) {
            container.hostWindow = this
            container.hostingIWindow = this
            _fragmentContainer = container
        }
        winImpl?.let { impl ->
            val currentSize = impl.getWindowSize()
            if (currentSize.width > 0 && currentSize.height > 0) {
                sizeState = currentSize
            }
        }
        if (container.parent !== this) {
            addChild(container)
        }
        titleBarInstructions?.let { tb ->
            val sheet = resolveActiveTitleBarStyleSheet()
            if (sheet != null) {
                propagateActiveStyleSheetToTitleBar(tb, sheet, forceRootApply = false)
            }
        }
        currentWindowConfigurationForDispatch()?.let { cfg ->
            fragmentContainer?.onResize(cfg.widthDp, cfg.heightDp)
            fragmentContainer?.onConfigurationChanged(cfg)
        }
    }

    override fun getContent(): Container? = contentContainer

    override val fragmentContainer: FragmentContainer?
        get() = (contentContainer as? FragmentContainer) ?: _fragmentContainer

    override fun getOrCreateFragmentContainer(): FragmentContainer {
        val existing = fragmentContainer
        if (existing != null) return existing
        val created = FragmentContainer(null, this).also {
            it.hostingIWindow = this
        }
        _fragmentContainer = created
        setContent(created)
        return created
    }

    fun setFragment(fragment: com.nexustools.genericui.component.fragment.Fragment) {
        getOrCreateFragmentContainer().setFragment(fragment)
    }

    fun pushFragment(fragment: com.nexustools.genericui.component.fragment.Fragment) {
        getOrCreateFragmentContainer().pushFragment(fragment)
    }

    fun popFragment(): Boolean =
        fragmentContainer?.popFragment() ?: false

    fun goForward(): Boolean =
        fragmentContainer?.goForward() ?: false

    fun replaceFragment(fragment: com.nexustools.genericui.component.fragment.Fragment) {
        getOrCreateFragmentContainer().replaceFragment(fragment)
    }

    override fun showHeadless(factory: NativeFactory?) {
        show(factory = factory, headless = true)
    }

    open override fun show(factory: NativeFactory?) {
        show(factory = factory, headless = false)
    }

    fun show(factory: NativeFactory? = null, headless: Boolean = false) {
        if (factory != null) {
            ExplicitFactory = factory
        }
        val resolvedFactory = factory ?: ExplicitFactory ?: GenericUI.activeFactory
            ?: throw NativeUninitializedException("Window", if (headless) "showHeadless" else "show")
        if (headless && !resolvedFactory.supportsHeadlessWindowMode) {
            throw com.nexustools.genericui.exception.UnsupportedBackendCapabilityException(
                capability = "supportsHeadlessWindowMode",
                backendName = resolvedFactory.backendName
            )
        }
        val promotingFromHeadless = headlessState && !headless
        if (headless) {
            headlessState = true
            windowVisibleState = false
            hideRequestedBeforeInitialShow = false
        } else {
            val startHiddenOnInitialRealize = !isWindowShown && factory != null && hideRequestedBeforeInitialShow
            hideRequestedBeforeInitialShow = false
            if (!startHiddenOnInitialRealize) {
                headlessState = false
                windowVisibleState = true
            }
        }
        if (this !is PanelWindow && windowVisibleState && !resolvedFactory.supportsMultipleWindows) {
            val activeApp = Application.findApplicationForWindow(this) ?: Application.current
            val existingShown = shownWindows.firstOrNull { other ->
                other !== this &&
                    !other.isDisposed &&
                    other.isWindowShown &&
                    other.isVisible &&
                    (
                        other.realizedFactory === resolvedFactory ||
                            (activeApp != null && Application.findApplicationForWindow(other) === activeApp)
                        )
            }
            if (existingShown != null) {
                throw MultipleWindowsUnsupportedException(resolvedFactory.backendTarget.displayName)
            }
        }
        val hasAnyContent = children.isNotEmpty() ||
            contentContainer != null ||
            _fragmentContainer != null ||
            titleBarInstructions != null ||
            menuBar != null ||
            navBar != null ||
            bottomNavigationBar != null ||
            isToolWindow ||
            Application.findApplicationForWindow(this) != null
        if (!hasAnyContent) {
            throw IllegalStateException(
                "Cannot show Window '$titleState' with no content: add a root component or Fragment before calling show()."
            )
        }
        if (windowVisibleState && !hasShownVisiblyOnce) {
            hasShownVisiblyOnce = true
            onBeforeFirstVisibleShow?.invoke(resolvedFactory)
        }
        realizedFactory = resolvedFactory
        isWindowShown = true
        registerShownWindow(this)
        val impl = ensureNativeImpl() as? WindowNativeImpl<*>
            ?: throw NativeUninitializedException("Window", if (headless) "showHeadless" else "show")
        installNativeWindowResizeForwarder(impl)
        if (headless) {
            impl.setHeadlessMode(true)
            impl.setVisible(false)
            impl.setWindowSize(sizeState)
            impl.showWindow()
            fragmentContainer?.ensureActiveFragmentStartedAndResumed()
            fragmentContainer?.onResize(sizeState.width, sizeState.height)
            currentWindowConfigurationForDispatch(impl)?.let { cfg ->
                fragmentContainer?.onConfigurationChanged(cfg)
            }
            return
        }
        if (promotingFromHeadless) {
            impl.setHeadlessMode(false)
            impl.setTitle(titleState)
            windowIconResState?.let { impl.setWindowIconResource(it) }
                ?: windowIconState?.let { impl.setWindowIcon(it) }
            syncTitleBarAndMenuBarToNative(impl)
            syncNavBarToNative(impl)
            syncBottomNavToNative(impl)
        }
        titleBarInstructions?.setHostEmbedsComponents(titleCapabilities.canEmbedComponentsInTitleBar)
        if (windowVisibleState && (fullscreenState || fullscreenElement != null)) {
            val target = fullscreenElement ?: contentContainer ?: this
            val elImpl = if (target === this) impl else target.ensureNativeImpl()
            impl.setAspectRatio(null)
            syncNavBarToNative(impl)
            syncBottomNavToNative(impl)
            impl.setFullscreenElement(elImpl, cutoutModeState)
        }
        if (windowVisibleState) {
            impl.setVisible(true)
            impl.showWindow()
            frontOrderSequence = nextFrontSequence()
            if (isMobileBackendActive()) {
                if (!hasExplicitSize) {
                    val nativeSize = impl.getWindowSize()
                    if (nativeSize.width > 0 && nativeSize.height > 0) {
                        sizeState = nativeSize
                        lastWindowedNormalSize = nativeSize
                    }
                }
                currentWindowConfigurationForDispatch(impl)?.let { cfg ->
                    fragmentContainer?.onResize(cfg.widthDp, cfg.heightDp)
                    fragmentContainer?.onConfigurationChanged(cfg)
                }
            }
            fragmentContainer?.ensureActiveFragmentStartedAndResumed()
            for (panelWin in _attachedPanelWindows.toList()) {
                panelWin.syncToolModalAttachmentToNative()
                if (panelWin.isVisible && panelWin.isWindowShown) {
                    panelWin.bringToFront()
                }
            }
            if (_attachedDialogWindows.isNotEmpty()) {
                bringAttachedDialogWindowsToFront()
            }
        } else {
            impl.setVisible(false)
            impl.showWindow()
        }
    }

    open override fun hide() {
        if (hasShownVisiblyOnce && windowVisibleState) {
            onFlushPersistentWindowState?.invoke()
        }
        if (!isWindowShown) {
            hideRequestedBeforeInitialShow = true
        }
        windowVisibleState = false
        winImpl?.setVisible(false)
    }

    override fun hideToHeadless() {
        if (hasShownVisiblyOnce && windowVisibleState) {
            onFlushPersistentWindowState?.invoke()
        }
        headlessState = true
        windowVisibleState = false
        winImpl?.let { impl ->
            impl.setHeadlessMode(true)
            impl.setVisible(false)
        }
    }

    @OptIn(kotlin.concurrent.atomics.ExperimentalAtomicApi::class)
    fun dispatchShortcutKeyDown(
        event: KeyEvent,
        isApplePlatform: Boolean = this.isApplePlatform
    ): Boolean {
        if (event.isPropagationStopped) return true
        if (isDisposed || !isEnabled) return false

        val isTextInputFocused = event.isTargetTextInput || InputFocusManager.isTypingInTextInput
        if (!isTextInputFocused && isFocusedSliderHandlingKey(event)) {
            return false
        }

        val registries = collectShortcutRegistries()
        for (registry in registries) {
            val binding = registry.findMatch(
                event = event,
                isApplePlatform = isApplePlatform,
                isTextInputFocused = isTextInputFocused
            ) ?: continue
            if (!GenericUiThreading.isSplitThreadingEnabled || GenericUiThreading.isOnLogicThread()) {
                if (binding.action(event)) {
                    event.stopPropagation()
                    event.preventDefault()
                    return true
                }
            } else {
                val outcome = AtomicInt(SHORTCUT_OUTCOME_PENDING)
                GenericUiThreading.runOnLogic {
                    val handled = binding.action(event)
                    outcome.store(if (handled) SHORTCUT_OUTCOME_HANDLED else SHORTCUT_OUTCOME_DECLINED)
                }
                if (outcome.load() != SHORTCUT_OUTCOME_DECLINED) {
                    event.stopPropagation()
                    event.preventDefault()
                    return true
                }
            }
        }

        if (!event.isRepeat) {
            val attachedMenuMatch = menuBar?.let {
                findMatchingMenuItem(it, event, isApplePlatform, isTextInputFocused)
            }
            val appMenuMatch = attachedMenuMatch ?: resolveHostApplicationMenu()?.let {
                findMatchingMenuItem(it, event, isApplePlatform, isTextInputFocused)
            }
            if (appMenuMatch != null) {
                event.stopPropagation()
                event.preventDefault()
                dispatchShortcutOnLogic {
                    PopupMouseCaptureManager.withApprovedClickDispatch {
                        appMenuMatch.triggerClick()
                    }
                }
                return true
            }
        }

        if (enableSystemFullscreenShortcuts && !event.isRepeat) {
            val toggleMatch = if (isApplePlatform) {
                FN_FULLSCREEN_SHORTCUT.matches(event, isApplePlatform) ||
                    CTRL_CMD_FULLSCREEN_SHORTCUT.matches(event, isApplePlatform)
            } else {
                F11_FULLSCREEN_SHORTCUT.matches(event, isApplePlatform) ||
                    (!isTextInputFocused && ALT_ENTER_FULLSCREEN_SHORTCUT.matches(event, isApplePlatform))
            }
            if (toggleMatch) {
                event.stopPropagation()
                event.preventDefault()
                dispatchShortcutOnLogic {
                    toggleSystemFullscreen()
                }
                return true
            }
            if (!isTextInputFocused &&
                isEffectivelyFullscreen() &&
                ESCAPE_FULLSCREEN_SHORTCUT.matches(event, isApplePlatform)
            ) {
                event.stopPropagation()
                event.preventDefault()
                dispatchShortcutOnLogic {
                    exitSystemFullscreen()
                }
                return true
            }
        }

        return false
    }

    private inline fun dispatchShortcutOnLogic(crossinline block: () -> Unit) {
        if (!GenericUiThreading.isSplitThreadingEnabled || GenericUiThreading.isOnLogicThread()) {
            block()
        } else {
            GenericUiThreading.runOnLogic { block() }
        }
    }

    private fun isFocusedSliderHandlingKey(event: KeyEvent): Boolean =
        StyledSlider.resolveFocusedSliderForNavigationKey(event)?.let { isComponentOwnedByThisWindow(it) } == true

    private fun isComponentOwnedByThisWindow(component: AbstractComponent): Boolean {
        var cur: AbstractComponent? = component
        while (cur != null) {
            if (cur === this) return true
            if (cur is com.nexustools.genericui.component.fragment.Fragment) {
                val owner = cur.attachedWindow ?: (cur.hostingWindow as? Window)
                if (owner != null) return owner === this
            }
            if (cur is FragmentContainer) {
                val owner = cur.hostWindow
                if (owner != null) return owner === this
            }
            if (cur is Window) return false
            cur = cur.parent
        }
        return false
    }

    private fun buildFocusChainToWindow(focused: AbstractComponent): List<AbstractComponent> {
        val chain = ArrayList<AbstractComponent>(8)
        var cur: AbstractComponent? = focused
        while (cur != null) {
            chain.add(cur)
            if (cur === this) break
            cur = cur.parent
        }
        return chain
    }

    private fun isListedInParentChildren(node: AbstractComponent): Boolean {
        val p = node.parent ?: return false
        return when (p) {
            is AbstractContainer -> p.children.any { it === node }
            is Composite -> p.internalCompositeChildren().any { it === node }
            else -> false
        }
    }

    private fun collectShortcutRegistries(): List<KeyShortcutRegistry> {
        val registries = ArrayList<KeyShortcutRegistry>(4)
        fun addRegistry(reg: KeyShortcutRegistry?) {
            if (reg != null && registries.none { it === reg }) {
                registries.add(reg)
            }
        }

        val focused = InputFocusManager.focusedComponent?.takeIf { isComponentOwnedByThisWindow(it) }
        val focusChain = if (focused != null) buildFocusChainToWindow(focused) else emptyList()
        val focusSet = if (focusChain.isNotEmpty()) focusChain.toHashSet() else emptySet()

        if (focusChain.isNotEmpty()) {
            var detachedIndex = -1
            for (i in focusChain.indices) {
                val node = focusChain[i]
                if (node === this) break
                if (!isListedInParentChildren(node)) {
                    detachedIndex = i
                }
            }
            if (detachedIndex >= 0 && focusChain.all { it.isVisible && it.isEnabled && !it.isDisposed }) {
                for (i in 0..detachedIndex) {
                    addRegistry(focusChain[i].peekShortcuts())
                }
            }
        }

        fun walkSubtreePostOrder(node: AbstractComponent) {
            if (!node.isVisible || !node.isEnabled || node.isDisposed) return
            val childList: List<AbstractComponent>? = when (node) {
                is AbstractContainer -> node.children
                is Composite -> node.internalCompositeChildren()
                else -> null
            }
            if (childList != null && childList.isNotEmpty()) {
                var focusedChild: AbstractComponent? = null
                if (focusSet.isNotEmpty()) {
                    for (child in childList) {
                        if (child in focusSet) {
                            focusedChild = child
                            break
                        }
                    }
                }
                if (focusedChild != null) {
                    walkSubtreePostOrder(focusedChild)
                }
                for (i in childList.lastIndex downTo 0) {
                    val child = childList[i]
                    if (child !== focusedChild) {
                        walkSubtreePostOrder(child)
                    }
                }
            }
            if (node !== this) {
                addRegistry(node.peekShortcuts())
            }
        }

        walkSubtreePostOrder(this)

        titleBarInstructions?.let { tb ->
            val tbComps = tb.leadingComponents + tb.centerComponents + tb.trailingComponents
            for (i in tbComps.lastIndex downTo 0) {
                walkSubtreePostOrder(tbComps[i])
            }
        }

        fragmentContainer?.currentFragment?.let { frag ->
            if (frag.isVisible && frag.isEnabled && !frag.isDisposed) {
                addRegistry(frag.peekShortcuts())
            }
        }

        addRegistry(peekShortcuts())
        return registries
    }

    private fun resolveHostApplicationMenu(): Menu? {
        val app = (Application.findApplicationForWindow(this) as? Application) ?: Application.current
        return app?.systemApplicationMenu?.internalMenu()
    }

    private fun findMatchingMenuItem(
        container: AbstractContainer,
        event: KeyEvent,
        isApplePlatform: Boolean,
        isTextInputFocused: Boolean
    ): MenuItem? {
        if (!container.isVisible || !container.isEnabled || container.isDisposed) return null
        for (child in container.children) {
            if (!child.isVisible || !child.isEnabled || child.isDisposed) continue
            when (child) {
                is MenuItem -> {
                    val shortcut = child.getShortcut() ?: continue
                    val hasModifier = shortcut.ctrlOrCmd || shortcut.ctrl || shortcut.meta || shortcut.alt || shortcut.fn
                    if (isTextInputFocused && !hasModifier) continue
                    if (shortcut.matches(event, isApplePlatform)) {
                        return child
                    }
                }
                is AbstractContainer -> {
                    val nested = findMatchingMenuItem(child, event, isApplePlatform, isTextInputFocused)
                    if (nested != null) return nested
                }
            }
        }
        return null
    }

    private fun isEffectivelyFullscreen(): Boolean =
        isFullscreen() || (fragmentContainer?.currentFragment?.isFullscreen() == true)

    private fun toggleSystemFullscreen() {
        setSystemFullscreen(!isEffectivelyFullscreen())
    }

    private fun exitSystemFullscreen() {
        setSystemFullscreen(false)
    }

    private fun setSystemFullscreen(fullscreen: Boolean) {
        val currentFrag = fragmentContainer?.currentFragment
        if (!fullscreen) {
            val fsElement = fullscreenElement
            if (fsElement != null && fsElement !== this && fsElement !== currentFrag && fsElement !== contentContainer) {
                fsElement.exitFullscreen()
                if (currentFrag != null && currentFrag.isFullscreen()) {
                    currentFrag.setFullscreen(false)
                }
                return
            }
        }
        if (currentFrag != null) {
            currentFrag.setFullscreen(fullscreen)
        } else {
            setFullscreen(fullscreen)
        }
    }

    override fun triggerKeyDown(ev: com.nexustools.genericui.event.KeyEvent) {
        if (ev.isPropagationStopped || !isEnabled || isDisposed) return
        val visited = HashSet<AbstractComponent>()
        val focused = InputFocusManager.focusedComponent?.takeIf { isComponentOwnedByThisWindow(it) }
        var cur: AbstractComponent? = focused
        while (cur != null && !ev.isPropagationStopped) {
            if (cur.isVisible && cur.isEnabled && !cur.isDisposed && visited.add(cur)) {
                when {
                    cur === this -> super.triggerKeyDown(ev)
                    cur is Composite -> cur.triggerSelfKeyDown(ev)
                    else -> cur.triggerKeyDown(ev)
                }
            }
            if (cur === this) break
            cur = cur.parent
        }
        if (ev.isPropagationStopped) return
        if (visited.add(this)) {
            super.triggerKeyDown(ev)
        }
        if (!ev.isPropagationStopped) {
            dispatchKeyDownToDescendants(this, ev, visited)
        }
    }

    override fun triggerKeyUp(ev: com.nexustools.genericui.event.KeyEvent) {
        if (ev.isPropagationStopped || !isEnabled || isDisposed) return
        val visited = HashSet<AbstractComponent>()
        val focused = InputFocusManager.focusedComponent?.takeIf { isComponentOwnedByThisWindow(it) }
        var cur: AbstractComponent? = focused
        while (cur != null && !ev.isPropagationStopped) {
            if (cur.isVisible && cur.isEnabled && !cur.isDisposed && visited.add(cur)) {
                when {
                    cur === this -> super.triggerKeyUp(ev)
                    cur is Composite -> cur.triggerSelfKeyUp(ev)
                    else -> cur.triggerKeyUp(ev)
                }
            }
            if (cur === this) break
            cur = cur.parent
        }
        if (ev.isPropagationStopped) return
        if (visited.add(this)) {
            super.triggerKeyUp(ev)
        }
        if (!ev.isPropagationStopped) {
            dispatchKeyUpToDescendants(this, ev, visited)
        }
    }

    private fun dispatchKeyDownToDescendants(
        parent: AbstractContainer,
        ev: com.nexustools.genericui.event.KeyEvent,
        visited: MutableSet<AbstractComponent>
    ) {
        for (child in parent.children.toList()) {
            if (ev.isPropagationStopped) return
            if (!child.isVisible || !child.isEnabled || child.isDisposed) continue
            if (visited.add(child)) {
                child.triggerKeyDown(ev)
            }
            if (ev.isPropagationStopped) return
            if (child is AbstractContainer) {
                dispatchKeyDownToDescendants(child, ev, visited)
            }
        }
    }

    private fun dispatchKeyUpToDescendants(
        parent: AbstractContainer,
        ev: com.nexustools.genericui.event.KeyEvent,
        visited: MutableSet<AbstractComponent>
    ) {
        for (child in parent.children.toList()) {
            if (ev.isPropagationStopped) return
            if (!child.isVisible || !child.isEnabled || child.isDisposed) continue
            if (visited.add(child)) {
                child.triggerKeyUp(ev)
            }
            if (ev.isPropagationStopped) return
            if (child is AbstractContainer) {
                dispatchKeyUpToDescendants(child, ev, visited)
            }
        }
    }

    open override fun minimize() {
        if (isMinimizable) {
            setWindowState(WindowState.MINIMIZED)
        }
    }

    open override fun maximize() {
        if (isMaximizable) {
            setWindowState(WindowState.MAXIMIZED)
        }
    }

    open override fun restore() {
        setWindowState(WindowState.NORMAL)
    }

    open override fun close() {
        if (isDisposed) return
        if (hasShownVisiblyOnce && windowVisibleState) {
            onFlushPersistentWindowState?.invoke()
        }
        isWindowShown = false
        realizedFactory = null
        unregisterShownWindow(this)
        titleBarInstructions?.setHostEmbedsComponents(false)
        detachStaleTitleBarComponents(emptySet())
        lastTitleBarPropagatedStyleSheet = null
        lastSyncedTitleBarSignature = null
        pendingForceTitleBarSync = false
        for (panelWin in _attachedPanelWindows.toList()) {
            panelWin.close()
        }
        _attachedPanelWindows.clear()
        for (dialogWin in _attachedDialogWindows.toList()) {
            dialogWin.close()
        }
        _attachedDialogWindows.clear()
        winImpl?.closeWindow()
        dispose()
        Application.current?.checkExitIfNoFragmentsOpen()
    }

    override fun dispose() {
        winImpl?.setOnShortcutKeyDown(null)
        isWindowShown = false
        realizedFactory = null
        unregisterShownWindow(this)
        val ownedTitleBarComponents = attachedTitleBarComponents.filter { it.parent === this }
        titleBarInstructions?.onHostInstructionsChanged = null
        titleBarInstructions?.onInstructionsChanged = null
        detachStaleTitleBarComponents(emptySet())
        for (comp in ownedTitleBarComponents) {
            comp.detachNativePeer()
        }
        val ownedNavBar = navBar?.takeIf { it.parent === this }
        val ownedBottomNavBar = bottomNavigationBar?.takeIf { it.parent === this }
        val ownedMenuBar = menuBar?.takeIf { it.parent === this }
        ownedNavBar?.let {
            it.detachNativePeer()
            it.parent = null
        }
        ownedBottomNavBar?.let {
            it.detachNativePeer()
            it.parent = null
        }
        ownedMenuBar?.let {
            it.detachNativePeer()
            it.parent = null
        }
        navBar = null
        bottomNavigationBar = null
        menuBar = null
        titleBarInstructions = null
        onTitleBarChangedListeners.clear()
        onMenuBarChangedListeners.clear()
        lastTitleBarPropagatedStyleSheet = null
        lastSyncedTitleBarSignature = null
        super.dispose()
    }

    override fun setOnWindowResize(listener: ((WindowConfiguration) -> Unit)?) {
        onResizeListener = listener
        winImpl?.let { installNativeWindowResizeForwarder(it) }
    }

    override fun setOnWindowStateChanged(listener: ((WindowState) -> Unit)?) {
        onWindowStateChangedListener = listener
        winImpl?.let { installNativeWindowResizeForwarder(it) }
    }

    override fun setOnWindowFocusChanged(listener: ((Boolean) -> Unit)?) {
        onFocusListener = listener
        winImpl?.setOnWindowFocusChanged { focused ->
            dispatchWindowFocusChanged(focused)
        }
    }

    override fun addOnWindowFocusChanged(listener: (Boolean) -> Unit) {
        if (!windowFocusChangedListeners.contains(listener)) {
            windowFocusChangedListeners.add(listener)
        }
        winImpl?.setOnWindowFocusChanged { focused ->
            dispatchWindowFocusChanged(focused)
        }
    }

    override fun removeOnWindowFocusChanged(listener: (Boolean) -> Unit) {
        windowFocusChangedListeners.remove(listener)
    }

    override fun setOnWindowCloseRequested(listener: (() -> Boolean)?) {
        onCloseRequestedListener = listener
        winImpl?.setOnWindowCloseRequested(listener)
    }

    internal inline fun <T> withSuppressedExplicitTracking(block: () -> T): T {
        val prev = suppressExplicitTracking
        suppressExplicitTracking = true
        return try {
            block()
        } finally {
            suppressExplicitTracking = prev
        }
    }

    internal fun updateLastWindowedNormalSize(size: Size) {
        lastWindowedNormalSize = size
    }

    internal fun updateLastWindowedNormalPosition(x: Int, y: Int) {
        lastWindowedNormalPositionX = x
        lastWindowedNormalPositionY = y
        hasLastWindowedNormalPosition = true
    }

    internal fun setStateBeforeFullscreenInternal(state: WindowState) {
        stateBeforeFullscreen = if (state == WindowState.FULLSCREEN || state == WindowState.MINIMIZED) {
            WindowState.NORMAL
        } else {
            state
        }
    }

    companion object {
        internal val DEFAULT_INITIAL_SIZE = Size(1280, 800)
        private const val SHORTCUT_OUTCOME_PENDING: Int = 0
        private const val SHORTCUT_OUTCOME_HANDLED: Int = 1
        private const val SHORTCUT_OUTCOME_DECLINED: Int = 2
        private val FN_FULLSCREEN_SHORTCUT = KeyShortcut.fn("f")
        private val CTRL_CMD_FULLSCREEN_SHORTCUT = KeyShortcut(key = "f", ctrlOrCmd = false, ctrl = true, meta = true)
        private val F11_FULLSCREEN_SHORTCUT = KeyShortcut.bare("F11")
        private val ALT_ENTER_FULLSCREEN_SHORTCUT = KeyShortcut.alt("Enter")
        private val ESCAPE_FULLSCREEN_SHORTCUT = KeyShortcut.bare("Escape")
        private var nextFrontOrderSeq: Long = 0L
        private var nextWinIdSeq: Long = 0L
        private val shownWindows = mutableSetOf<Window>()

        internal fun nextFrontSequence(): Long = ++nextFrontOrderSeq
        internal fun nextWindowId(): Long = ++nextWinIdSeq

        internal fun registerShownWindow(window: Window) {
            if (window !is PanelWindow) {
                shownWindows.add(window)
            }
        }

        internal fun unregisterShownWindow(window: Window) {
            shownWindows.remove(window)
        }

        internal fun clearShownWindowsForTests() {
            shownWindows.clear()
        }
    }
}
