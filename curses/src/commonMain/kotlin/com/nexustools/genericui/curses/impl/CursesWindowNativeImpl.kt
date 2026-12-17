package com.nexustools.genericui.curses.impl

import com.nexustools.genericui.component.shell.Window
import com.nexustools.genericui.core.NativeImpl
import com.nexustools.genericui.curses.core.CursesBaseContainerNativeImpl
import com.nexustools.genericui.curses.core.CursesLauncher
import com.nexustools.genericui.curses.core.CursesWidgetHandle
import com.nexustools.genericui.curses.terminal.CursesScreenBuffer
import com.nexustools.genericui.enums.window.DisplayCutoutMode
import com.nexustools.genericui.enums.window.WindowState
import com.nexustools.genericui.event.KeyEvent
import com.nexustools.genericui.geometry.Point
import com.nexustools.genericui.geometry.Size
import com.nexustools.genericui.nativeimpl.shell.MenuBarNativeImpl
import com.nexustools.genericui.nativeimpl.shell.WindowNativeImpl
import com.nexustools.genericui.window.TitleBar
import com.nexustools.genericui.window.TitleCapabilities
import com.nexustools.genericui.window.WindowConfiguration

/**
 * Pure-text Curses terminal [WindowNativeImpl] rendering window frame, [TitleBar], embedded [MenuBar],
 * [Navbar], child tree, and [BottomNavigationBar] into a [CursesScreenBuffer].
 */
internal class CursesWindowNativeImpl(
    val component: Window = Window(),
    onTriggerRelayout: () -> Unit = {}
) : CursesBaseContainerNativeImpl<CursesWidgetHandle>(
    nativeWidget = CursesWidgetHandle("genericui:window", "window"),
    componentClassPrefix = "window",
    onTriggerRelayout = onTriggerRelayout
), WindowNativeImpl<CursesWidgetHandle> {

    override val supportsCustomTitleBar: Boolean = true
    override val supportsEmbeddedMenuBarInTitleBar: Boolean = true
    override val supportsMultiWindow: Boolean = true
    override val supportsNavbarMenuBar: Boolean = true

    private var titleState: String = component.getTitle()
    private var iconState: String? = null
    private var windowSizeState: Size = component.getWindowSize()
    private var windowPosState: Point = Point.ZERO
    private var explicitPosFlag: Boolean = false
    private var minSizeState: Size? = null
    private var alwaysOnTopState: Boolean = false
    private var aspectRatioState: Double? = null
    private var windowStateVal: WindowState = WindowState.NORMAL
    private var fullscreenState: Boolean = false
    private var fullscreenElementImpl: NativeImpl<*>? = null
    private var undecoratedState: Boolean = false
    private var titleBarInstructions: TitleBar? = null
    private var menuBarImpl: CursesWidgetHandle? = null
    private var navBarImpl: CursesWidgetHandle? = null
    private var bottomNavImpl: CursesWidgetHandle? = null

    private var onResizeListener: ((WindowConfiguration) -> Unit)? = null
    private var onStateChangedListener: ((WindowState) -> Unit)? = null
    private var onMovedListener: ((Int, Int) -> Unit)? = null
    private var onFocusChangedListener: ((Boolean) -> Unit)? = null
    private var onCloseRequestedListener: (() -> Boolean)? = null
    private var onShortcutKeyDownListener: ((KeyEvent) -> Boolean)? = null

    init {
        nativeWidget.titleText = titleState
        nativeWidget.isFocusable = false
        nativeWidget.onPaint = { buffer, x, y, w, h, focused ->
            paintWindowChrome(buffer, x, y, w, h, focused)
        }
        nativeWidget.onKeyEvent = { ev ->
            if (ev.key == "F4" && ev.alt) {
                requestClose()
                true
            } else {
                false
            }
        }
    }

    private fun paintWindowChrome(
        buffer: CursesScreenBuffer,
        x: Int,
        y: Int,
        w: Int,
        h: Int,
        focused: Boolean
    ) {
        if (w <= 0 || h <= 0) return
        val bg = resolveWidgetBackground(nativeWidget, CURSES_DEFAULT_BG)
        val fg = resolveWidgetForeground(nativeWidget, CURSES_DEFAULT_FG)
        buffer.fillRect(x, y, w, h, " ", fg, bg)

        val fsEl = fullscreenElementImpl?.nativeWidget as? CursesWidgetHandle
        if (fullscreenState && fsEl != null) {
            fsEl.cellX = x
            fsEl.cellY = y
            fsEl.cellW = w
            fsEl.cellH = h
            fsEl.paintTree(buffer)
            return
        }

        val showFrame = !undecoratedState && !fullscreenState && w >= 4 && h >= 3
        if (showFrame) {
            val tb = titleBarInstructions
            val headerTitle = if (tb?.showWindowTitle != false) titleState else ""
            buffer.drawBox(
                x = x,
                y = y,
                w = w,
                h = h,
                title = headerTitle,
                fg = if (focused) CURSES_FOCUS_FG else CURSES_ACCENT_FG,
                bg = bg,
                doubleLine = true,
                focused = focused
            )
            val controls = buildString {
                if (tb?.showMinimizeButton != false) append("[\u2500]")
                if (tb?.showMaximizeButton != false) append("[\u25A1]")
                if (tb?.showCloseButton != false) append("[\u00D7]")
            }
            if (controls.isNotEmpty() && w > controls.length + 4) {
                buffer.drawText(
                    x = x + w - controls.length - 2,
                    y = y,
                    text = controls,
                    maxWidth = controls.length,
                    fg = CURSES_DEFAULT_FG,
                    bg = bg,
                    bold = false,
                    underline = false,
                    inverse = false
                )
            }
        }

        val inset = if (showFrame) 1 else 0
        val innerX = x + inset
        var cursorY = y + inset
        val innerW = (w - inset * 2).coerceAtLeast(0)
        var remainingH = (h - inset * 2).coerceAtLeast(0)

        val mb = menuBarImpl
        if (mb != null && mb.isVisible && remainingH > 0) {
            mb.cellX = innerX
            mb.cellY = cursorY
            mb.cellW = innerW
            mb.cellH = 1
            mb.paintTree(buffer)
            cursorY += 1
            remainingH -= 1
        }

        val nb = navBarImpl
        if (nb != null && nb.isVisible && remainingH > 0) {
            nb.cellX = innerX
            nb.cellY = cursorY
            nb.cellW = innerW
            nb.cellH = 1
            nb.paintTree(buffer)
            cursorY += 1
            remainingH -= 1
        }

        val bnb = bottomNavImpl
        val bnbH = if (bnb != null && bnb.isVisible && remainingH >= 2) 1 else 0
        if (bnbH > 0 && bnb != null) {
            bnb.cellX = innerX
            bnb.cellY = cursorY + (remainingH - 1)
            bnb.cellW = innerW
            bnb.cellH = 1
            bnb.paintTree(buffer)
        }
    }

    fun requestClose(): Boolean {
        val allow = onCloseRequestedListener?.invoke() ?: true
        if (allow) closeWindow()
        return allow
    }

    override fun setTitle(title: String) {
        titleState = title
        nativeWidget.titleText = title
        nativeWidget.invalidate()
    }

    override fun getTitle(): String = titleState

    override fun setWindowIcon(iconPathOrSvg: String?) {
        iconState = iconPathOrSvg
    }

    override fun setWindowSize(size: Size) {
        windowSizeState = size
        nativeWidget.explicitWidthPx = size.width
        nativeWidget.explicitHeightPx = size.height
        onResizeListener?.invoke(
            WindowConfiguration(
                widthPx = size.width,
                heightPx = size.height,
                windowState = windowStateVal
            )
        )
        requestRelayoutIfNeeded()
    }

    override fun getWindowSize(): Size = windowSizeState

    override fun setWindowPosition(x: Int, y: Int) {
        windowPosState = Point(x.toFloat(), y.toFloat())
        explicitPosFlag = true
        onMovedListener?.invoke(x, y)
    }

    override fun getWindowPosition(): Point = windowPosState

    override fun hasExplicitWindowPosition(): Boolean = explicitPosFlag

    override fun getMinWindowSize(): Size? = minSizeState

    override fun setMinWindowSize(minSize: Size?) {
        minSizeState = minSize
    }

    override fun setAlwaysOnTop(alwaysOnTop: Boolean) {
        alwaysOnTopState = alwaysOnTop
    }

    override fun isAlwaysOnTop(): Boolean = alwaysOnTopState

    override fun setAspectRatio(aspectRatio: Double?) {
        aspectRatioState = aspectRatio
    }

    override fun getAspectRatio(): Double? = aspectRatioState

    override fun setWindowState(state: WindowState) {
        windowStateVal = state
        onStateChangedListener?.invoke(state)
        requestRelayoutIfNeeded()
    }

    override fun getWindowState(): WindowState = windowStateVal

    override fun setFullscreen(fullscreen: Boolean, cutoutMode: DisplayCutoutMode) {
        fullscreenState = fullscreen
        requestRelayoutIfNeeded()
    }

    override fun isFullscreen(): Boolean = fullscreenState

    override fun setFullscreenElement(elementImpl: NativeImpl<*>?, cutoutMode: DisplayCutoutMode) {
        fullscreenElementImpl = elementImpl
        fullscreenState = elementImpl != null
        requestRelayoutIfNeeded()
    }

    override fun getFullscreenElement(): NativeImpl<*>? = fullscreenElementImpl

    override fun applyTitleBarInstructions(titleBar: TitleBar?) {
        titleBarInstructions = titleBar
        nativeWidget.invalidate()
    }

    override fun setMenuBarNative(menuBarImpl: MenuBarNativeImpl<*>?) {
        this.menuBarImpl = menuBarImpl?.nativeWidget as? CursesWidgetHandle
        syncWindowLayoutAttributes()
        requestRelayoutIfNeeded()
    }

    override fun setNavBarNative(navBarImpl: NativeImpl<*>?) {
        this.navBarImpl = navBarImpl?.nativeWidget as? CursesWidgetHandle
        syncWindowLayoutAttributes()
        requestRelayoutIfNeeded()
    }

    override fun setBottomNavigationBarNative(bottomNavImpl: NativeImpl<*>?) {
        this.bottomNavImpl = bottomNavImpl?.nativeWidget as? CursesWidgetHandle
        syncWindowLayoutAttributes()
        requestRelayoutIfNeeded()
    }

    override fun isUndecorated(): Boolean = undecoratedState

    override fun setUndecorated(undecorated: Boolean) {
        undecoratedState = undecorated
        syncWindowLayoutAttributes()
        nativeWidget.invalidate()
    }

    private fun syncWindowLayoutAttributes() {
        nativeWidget.runtimeAttributes["windowUndecorated"] = undecoratedState
        nativeWidget.runtimeAttributes["windowFullscreen"] = fullscreenState
        nativeWidget.runtimeAttributes["windowHeaderRows"] =
            (if (menuBarImpl?.isVisible == true) 1 else 0) + (if (navBarImpl?.isVisible == true) 1 else 0)
        nativeWidget.runtimeAttributes["windowFooterRows"] =
            if (bottomNavImpl?.isVisible == true) 1 else 0
    }

    override fun showWindow() {
        nativeWidget.isVisible = true
        CursesLauncher.registerRootHandle(nativeWidget)
        requestRelayoutIfNeeded()
    }

    override fun closeWindow() {
        nativeWidget.isVisible = false
        CursesLauncher.unregisterRootHandle(nativeWidget)
        nativeWidget.invalidate()
    }

    override fun dispose() {
        onShortcutKeyDownListener = null
        nativeWidget.onShortcutKeyDown = null
        CursesLauncher.unregisterRootHandle(nativeWidget)
        super.dispose()
    }

    override fun setOnWindowResize(listener: ((WindowConfiguration) -> Unit)?) {
        onResizeListener = listener
    }

    override fun setOnWindowStateChanged(listener: ((WindowState) -> Unit)?) {
        onStateChangedListener = listener
    }

    override fun setOnWindowMoved(listener: ((Int, Int) -> Unit)?) {
        onMovedListener = listener
    }

    override fun setOnWindowFocusChanged(listener: ((Boolean) -> Unit)?) {
        onFocusChangedListener = listener
    }

    override fun setOnWindowCloseRequested(listener: (() -> Boolean)?) {
        onCloseRequestedListener = listener
    }

    override fun setOnShortcutKeyDown(listener: ((KeyEvent) -> Boolean)?) {
        onShortcutKeyDownListener = listener
        nativeWidget.onShortcutKeyDown = listener
    }

    fun dispatchShortcutKeyDown(event: KeyEvent): Boolean =
        onShortcutKeyDownListener?.invoke(event) ?: false

    override fun getTitleCapabilities(): TitleCapabilities = TitleCapabilities(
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
}
