package com.nexustools.genericui.nativeimpl.shell

import com.nexustools.genericui.core.AbstractContainerNativeImpl
import com.nexustools.genericui.core.NativeImpl
import com.nexustools.genericui.enums.window.DisplayCutoutMode
import com.nexustools.genericui.enums.window.MenuBarDisplayMode
import com.nexustools.genericui.enums.window.WindowState
import com.nexustools.genericui.event.KeyEvent
import com.nexustools.genericui.geometry.Point
import com.nexustools.genericui.geometry.Size
import com.nexustools.genericui.resources.ResourceID
import com.nexustools.genericui.resources.ResourceResolver
import com.nexustools.genericui.window.OverlayTitleBarChromeState
import com.nexustools.genericui.window.TitleBar
import com.nexustools.genericui.window.TitleCapabilities
import com.nexustools.genericui.window.WindowChromePreference
import com.nexustools.genericui.window.WindowConfiguration

/**
 * Native implementation contract for a top-level [com.nexustools.genericui.component.shell.Window].
 *
 * Platform-specific [TitleBar] & `MenuBar` capability flags:
 * - [supportsCustomTitleBar]: `true` when the host window renders custom [TitleBar] components directly.
 * - [supportsEmbeddedMenuBarInTitleBar]: `true` when the `MenuBar` can be embedded directly into the window titlebar.
 * - [supportsNavbarMenuBar]: `true` when the `MenuBar` is rendered as a top navigation bar that can also host
 *   custom [TitleBar] components alongside the menu trigger.
 */
interface WindowNativeImpl<out W> : AbstractContainerNativeImpl<W> {
    val supportsCustomTitleBar: Boolean
    val supportsEmbeddedMenuBarInTitleBar: Boolean
    val supportsMultiWindow: Boolean
    val supportsNavbarMenuBar: Boolean
        get() = false
    val supportsMobileNavbarMenuBar: Boolean
        get() = supportsNavbarMenuBar

    fun setTitle(title: String)
    fun getTitle(): String
    fun setWindowIcon(iconPathOrSvg: String?) {}
    fun setWindowIconResource(resId: ResourceID?) {
        setWindowIcon(resId?.let { ResourceResolver.getUrl(it) })
    }

    fun setWindowSize(size: Size)
    fun getWindowSize(): Size
    fun setWindowPosition(x: Int, y: Int) {}
    fun getWindowPosition(): Point = Point.ZERO
    fun hasExplicitWindowPosition(): Boolean = false
    fun getMinWindowSize(): Size? = null
    fun setMinWindowSize(minSize: Size?) {}
    fun setAlwaysOnTop(alwaysOnTop: Boolean) {}
    fun isAlwaysOnTop(): Boolean = false
    fun setAspectRatio(aspectRatio: Double?) {}
    fun getAspectRatio(): Double? = null

    fun setWindowState(state: WindowState)
    fun getWindowState(): WindowState

    fun setFullscreen(fullscreen: Boolean, cutoutMode: DisplayCutoutMode = DisplayCutoutMode.SHORT_EDGES)
    fun isFullscreen(): Boolean

    fun setFullscreenElement(elementImpl: NativeImpl<*>?, cutoutMode: DisplayCutoutMode = DisplayCutoutMode.SHORT_EDGES) {
        setFullscreen(elementImpl != null, cutoutMode)
    }
    fun getFullscreenElement(): NativeImpl<*>? = null

    fun applyTitleBarInstructions(titleBar: TitleBar?)
    fun setMenuBarNative(menuBarImpl: MenuBarNativeImpl<*>?)
    fun setSuppressMobileMenuBarNavbar(suppress: Boolean) {}
    fun setMenuBarDisplayMode(mode: MenuBarDisplayMode) {}
    fun setMenuBarExpanded(expanded: Boolean) {}
    fun setTitleBarCenterContent(content: NativeImpl<*>?) {}
    fun setNavBarNative(navBarImpl: NativeImpl<*>?)
    fun setBottomNavigationBarNative(bottomNavImpl: NativeImpl<*>?)

    fun isUndecorated(): Boolean = false
    fun setUndecorated(undecorated: Boolean) {}
    fun setWindowChromePreference(preference: WindowChromePreference) {}
    fun syncOverlayTitleBarChrome(state: OverlayTitleBarChromeState?) {}
    fun setOnNativeTitleBarHoverChanged(listener: ((Boolean) -> Unit)?) {}
    fun performTitleBarDoubleClick(): Boolean = false
    fun startSystemMove() {}

    fun showWindow()
    fun closeWindow()

    val isHeadlessMode: Boolean
        get() = false

    fun setHeadlessMode(headless: Boolean) {}

    fun setOnWindowResize(listener: ((WindowConfiguration) -> Unit)?)
    fun setOnWindowStateChanged(listener: ((WindowState) -> Unit)?) {}
    fun setOnWindowMoved(listener: ((Int, Int) -> Unit)?) {}
    fun setOnWindowFocusChanged(listener: ((Boolean) -> Unit)?)
    fun setOnWindowCloseRequested(listener: (() -> Boolean)?)
    fun setOnShortcutKeyDown(listener: ((KeyEvent) -> Boolean)?) {}

    fun configureAsToolModalWindow(
        ownerWindow: WindowNativeImpl<*>?,
        showInTaskbar: Boolean = false,
        minimizable: Boolean = false,
        alwaysOnTopOfOwner: Boolean = true
    ) {}

    fun bringToFront() {}

    /**
     * Titlebar capabilities of this native window on the active backend/OS.
     * Default: [TitleCapabilities] defaults; backends override with accurate platform values.
     */
    fun getTitleCapabilities(): TitleCapabilities = TitleCapabilities()

    /**
     * Returns the current native [WindowConfiguration] snapshot (including accurate pixel/dp dimensions,
     * density scale, and smallestScreenWidthDp), or `null` if unavailable.
     */
    fun getCurrentWindowConfiguration(): WindowConfiguration? = null
}
