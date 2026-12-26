package com.nexustools.genericui.component.fragment

import com.nexustools.genericui.component.dialog.Dialogs
import com.nexustools.genericui.component.layout.Container
import com.nexustools.genericui.component.navigation.BottomNavigationBar
import com.nexustools.genericui.component.navigation.Navbar
import com.nexustools.genericui.component.shell.Application
import com.nexustools.genericui.component.shell.IApplication
import com.nexustools.genericui.component.shell.MenuBar
import com.nexustools.genericui.component.shell.Window
import com.nexustools.genericui.component.system.PreferenceStore
import com.nexustools.genericui.core.UiTimerScheduler
import com.nexustools.genericui.enums.fragment.FragmentState
import com.nexustools.genericui.enums.window.DisplayCutoutMode
import com.nexustools.genericui.enums.window.SoftInputMode
import com.nexustools.genericui.window.IWindow
import com.nexustools.genericui.window.TitleBar
import com.nexustools.genericui.window.WindowChromePreference
import com.nexustools.genericui.window.WindowConfiguration
import com.nexustools.genericui.window.WindowPresentationMode
import kotlin.reflect.KClass

/**
 * Activity-like lifecycle component extending [Container] and implementing [IFragment].
 *
 * - **1:1 Android `Activity` Compatibility**: Mirrors the full Android `Activity` lifecycle (`onCreate`,
 *   `onStart`, `onResume`, `onPause`, `onStop`, `onDestroy`, `onSaveInstanceState`, `onRestoreInstanceState`,
 *   `onConfigurationChanged`, `onBackPressed`, `onPresentationModeChanged`, `onWindowFocusChanged`).
 *   On `:android`, any [Fragment] can be hosted 1:1 as an Android `Activity` via `GenericUiFragmentActivity`.
 * - **Optional Fragment Chrome (`setNavBar`, `setBottomNavigationBar`, `setMenuBar`, `setTitleBar`, `setFullscreen`)**:
 *   Top navigation bars (`Navbar`) and other window chrome are completely optional (`null` by default) and
 *   only attach when explicitly configured on the fragment.
 */
open class Fragment : Container("fragment"), IFragment {

    init {
        htmlTag = "genericui:fragment"
    }

    override var state: FragmentState = FragmentState.INITIALIZED
        internal set

    override var fragmentHost: FragmentHost? = null
        internal set

    override var attachedWindow: Window? = null
        internal set

    internal var attachedIWindow: IWindow? = null

    @Suppress("USELESS_CAST")
    override val hostingWindow: IWindow?
        get() = attachedIWindow ?: (attachedWindow as? IWindow)

    private var explicitApplication: IApplication? = null
    private var fallbackPreferenceStore: PreferenceStore? = null
    private var lifecycleListeners: MutableList<(FragmentState) -> Unit>? = null

    override var application: IApplication?
        get() = explicitApplication ?: resolveAttachedApplication()
        set(value) {
            explicitApplication = value
        }

    override var arguments: FragmentBundle? = null

    /** Optional route identifier when hosted inside `FragmentHostSystem` / `FragmentHostFragment`. */
    open var routeKey: String = ""

    /** Optional display title for window titlebars and navigation bars. */
    open var pageTitle: String = ""

    /**
     * Window chrome policy requested by this fragment ([WindowChromePreference.SYSTEM_DEFAULT] by default).
     */
    override val windowChromePreference: WindowChromePreference
        get() = WindowChromePreference.SYSTEM_DEFAULT

    /**
     * `true` when the currently attached hosting window requires a titlebar (`isTitleBarRequired`),
     * supports custom titlebars (`supportsCustomTitleBar`), and can embed components inside the
     * titlebar (`canEmbedComponentsInTitleBar`), allowing a client-embedded window titlebar to
     * replace native OS window chrome.
     */
    override val supportsEmbeddedClientTitleBar: Boolean
        get() = (attachedWindow ?: attachedIWindow)?.titleCapabilities?.let {
            it.isTitleBarRequired && it.supportsCustomTitleBar && it.canEmbedComponentsInTitleBar
        } == true

    internal fun canUseCustomChromeFor(window: IWindow?): Boolean =
        window?.canApplyChromePreference(windowChromePreference) == true

    private var navBar: Navbar? = null
    private var bottomNavigationBar: BottomNavigationBar? = null
    private var menuBar: MenuBar? = null
    private var titleBar: TitleBar? = null
    private var fullscreenMode: Boolean = false
    private var fullscreenExplicitlySetOnFragment: Boolean = false
    private var displayCutoutMode: DisplayCutoutMode = DisplayCutoutMode.DEFAULT
    private var currentPresentationMode: WindowPresentationMode = WindowPresentationMode.NORMAL

    override var presentationMode: WindowPresentationMode
        get() = currentPresentationMode
        set(value) {
            if (currentPresentationMode == value) return
            currentPresentationMode = value
            onPresentationModeChanged(value)
        }

    internal var onSoftInputModeChanged: ((SoftInputMode) -> Unit)? = null

    internal fun dispatchSoftInputModeChanged(effectiveMode: SoftInputMode) {
        onSoftInputModeChanged?.invoke(effectiveMode)
    }

    override var softInputMode: SoftInputMode = SoftInputMode.UNSPECIFIED
        set(value) {
            if (field == value) return
            field = value
            val hostSys = (fragmentHost as? com.nexustools.genericui.component.fragment.helper.FragmentHostSystem)
                ?: (fragmentHost as? com.nexustools.genericui.component.fragment.helper.FragmentHostFragment)?.hostSystem
            if (hostSys != null) {
                hostSys.notifySoftInputModeChanged()
            } else {
                dispatchSoftInputModeChanged(this.softInputMode)
            }
        }

    override fun setNavBar(navBar: Navbar?) {
        this.navBar = navBar
        syncChromeToAttachedWindow()
    }

    override fun getNavBar(): Navbar? = navBar

    override fun setBottomNavigationBar(bottomNav: BottomNavigationBar?) {
        this.bottomNavigationBar = bottomNav
        syncChromeToAttachedWindow()
    }

    override fun getBottomNavigationBar(): BottomNavigationBar? = bottomNavigationBar

    override fun setMenuBar(menuBar: MenuBar?) {
        this.menuBar = menuBar
        syncChromeToAttachedWindow()
    }

    override fun getMenuBar(): MenuBar? = menuBar

    override fun setTitleBar(titleBar: TitleBar?) {
        this.titleBar = titleBar
        syncChromeToAttachedWindow()
    }

    override fun getTitleBar(): TitleBar? = titleBar

    override fun setFullscreen(fullscreen: Boolean, cutoutMode: DisplayCutoutMode) {
        this.fullscreenMode = fullscreen
        this.fullscreenExplicitlySetOnFragment = true
        this.displayCutoutMode = cutoutMode
        updateFullscreenElementState(fullscreen, cutoutMode)
        syncChromeToAttachedWindow()
        if (attachedWindow == null && attachedIWindow == null) {
            (application ?: Application.current)?.mainWindow?.setFullscreen(fullscreen, cutoutMode)
        }
    }

    override fun isFullscreen(): Boolean {
        if (fullscreenExplicitlySetOnFragment) {
            return fullscreenMode || super.isFullscreen()
        }
        val windowFullscreen = (attachedWindow ?: attachedIWindow ?: (application ?: Application.current)?.mainWindow)?.isFullscreen()
        return (windowFullscreen ?: fullscreenMode) || super.isFullscreen()
    }

    override fun getDisplayCutoutMode(): DisplayCutoutMode = displayCutoutMode

    override val isWindowVisible: Boolean
        get() = (attachedWindow ?: attachedIWindow ?: (application ?: Application.current)?.mainWindow)?.isVisible ?: false

    override val isHeadless: Boolean
        get() = (attachedWindow ?: attachedIWindow ?: (application ?: Application.current)?.mainWindow)?.isHeadless == true

    override fun hideWindow() {
        (attachedWindow ?: attachedIWindow ?: (application ?: Application.current)?.mainWindow)?.hide()
    }

    override fun showWindow() {
        (attachedWindow ?: attachedIWindow ?: (application ?: Application.current)?.mainWindow)?.show()
    }

    override fun getPreferenceStore(): PreferenceStore {
        val ownerApp = application
        if (ownerApp != null) {
            return ownerApp.getPreferenceStore()
        }
        val existing = fallbackPreferenceStore
        if (existing != null) {
            return existing
        }
        val created = PreferenceStore()
        fallbackPreferenceStore = created
        return created
    }

    private fun resolveAttachedApplication(): IApplication? {
        Application.findApplicationForWindow(hostingWindow)?.let { return it }
        Application.findApplicationForWindow(attachedWindow)?.let { return it }
        (fragmentHost as? IApplication)?.let { return it }
        (fragmentHost as? Fragment)?.application?.let { return it }
        var current = parent
        while (current != null) {
            if (current is Fragment && current !== this) {
                current.application?.let { return it }
            }
            current = current.parent
        }
        return null
    }

    internal fun syncChromeToAttachedWindow() {
        val win = attachedWindow ?: (attachedIWindow as? Window)
        if (win != null) {
            if (fullscreenExplicitlySetOnFragment) {
                if (fullscreenMode) {
                    win.setFullscreen(true, displayCutoutMode)
                } else if (win.fullscreenElement == null || win.fullscreenElement === this || win.fullscreenElement === win.getContent() || win.fullscreenElement === win) {
                    win.setFullscreen(false, displayCutoutMode)
                }
            } else {
                fullscreenMode = win.isFullscreen()
            }
            val effectiveFullscreen = isFullscreen()
            win.setNavBar(if (effectiveFullscreen) null else getNavBar())
            win.setBottomNavigationBar(if (effectiveFullscreen) null else getBottomNavigationBar())
            val resolvedTitleBar = getTitleBar()
            val pref = windowChromePreference
            if (pref != WindowChromePreference.SYSTEM_DEFAULT && win.applyChromePreference(pref)) {
                // Custom chrome preference applied
            } else if (resolvedTitleBar != null) {
                win.setTitleBar(resolvedTitleBar)
            }
            getMenuBar()?.let { win.setMenuBar(it) }
            return
        }
        val iWin = attachedIWindow ?: return
        if (fullscreenExplicitlySetOnFragment) {
            iWin.setFullscreen(fullscreenMode, displayCutoutMode)
        } else {
            fullscreenMode = iWin.isFullscreen()
        }
        val resolvedTitleBar = getTitleBar()
        val pref = windowChromePreference
        if (pref != WindowChromePreference.SYSTEM_DEFAULT && iWin.applyChromePreference(pref)) {
            // Custom chrome preference applied
        } else if (resolvedTitleBar != null) {
            iWin.setTitleBar(resolvedTitleBar)
        }
    }

    override fun requestChromeSync() {
        val host = fragmentHost
        if (host is FragmentContainer) {
            host.syncFragmentChrome(this)
        } else if (host is Fragment) {
            host.requestChromeSync()
        } else {
            syncChromeToAttachedWindow()
        }
    }

    // 1:1 Android Activity & Cross-Platform Lifecycle Callbacks
    override fun onCreate(savedState: FragmentBundle?) {}
    override fun onStart() {}
    override fun onResume() {}
    override fun onPause() {}
    override fun onStop() {}
    override fun onDestroy() {
        clearAllTimers()
    }
    override fun onSaveInstanceState(outState: FragmentBundle) {}
    override fun onRestoreInstanceState(savedState: FragmentBundle) {}
    override fun onConfigurationChanged(newConfig: WindowConfiguration) {}
    override fun onBackPressed(): Boolean = false
    override fun onPresentationModeChanged(mode: WindowPresentationMode) {
        currentPresentationMode = mode
    }
    override fun onWindowFocusChanged(hasFocus: Boolean) {}

    // Customizable Transition & Viewport Lifecycle Hooks
    override fun onBeginEnterTransition(durationMs: Int) {}
    override fun onActivateEnterTransition(durationMs: Int) {}
    override fun onBeginExitTransition(durationMs: Int) {}
    override fun onFinishExitTransition() {}
    override fun onResize(viewportWidth: Int, viewportHeight: Int) {}

    // Reference-counted asynchronous loading state (`loading++` / `loading--`)
    private var loadingCounter: Int = 0

    override var loading: Int
        get() = loadingCounter
        set(value) {
            val next = value.coerceAtLeast(0)
            val wasLoading = loadingCounter > 0
            loadingCounter = next
            val nowLoading = loadingCounter > 0
            if (!wasLoading && nowLoading) {
                addClass("loading")
                onLoadingStart()
                onLoadingStateChanged?.invoke(true, loadingCounter)
            } else if (wasLoading && !nowLoading) {
                removeClass("loading")
                onLoadingFinished()
                onLoadingStateChanged?.invoke(false, 0)
            } else {
                onLoadingStateChanged?.invoke(nowLoading, loadingCounter)
            }
        }

    override val isLoading: Boolean
        get() = loadingCounter > 0

    override var onLoadingStateChanged: ((isLoading: Boolean, count: Int) -> Unit)? = null

    override fun beginLoading() {
        loading += 1
    }

    override fun endLoading() {
        loading = (loading - 1).coerceAtLeast(0)
    }

    override fun onLoadingStart() {}
    override fun onLoadingFinished() {}

    // Lifecycle-scoped timers (automatically cancelled on performDestroy / dispose)
    private class ScopedTimerEntry(
        val id: Int,
        val delayMs: Int,
        val repeating: Boolean,
        val callback: () -> Unit,
        var schedulerTimerId: Int = -1,
        var active: Boolean = true
    )

    private var nextTimerId: Int = 1
    private val activeTimers = linkedMapOf<Int, ScopedTimerEntry>()

    override val activeTimerCount: Int
        get() = activeTimers.size

    override fun setImmediate(block: () -> Unit): Int {
        if (state == FragmentState.DESTROYED) return -1
        val id = nextTimerId++
        val entry = ScopedTimerEntry(id = id, delayMs = 0, repeating = false, callback = block)
        activeTimers[id] = entry
        if (entry.active && state != FragmentState.DESTROYED) {
            activeTimers.remove(id)
            entry.active = false
            block()
        }
        return id
    }

    @Suppress("PARAMETER_NAME_CHANGED_ON_OVERRIDE")
    override fun setTimeout(delayMs: Int, callback: () -> Unit): Int {
        if (state == FragmentState.DESTROYED) return -1
        val id = nextTimerId++
        val clampedDelay = delayMs.coerceAtLeast(0)
        val entry = ScopedTimerEntry(id = id, delayMs = clampedDelay, repeating = false, callback = callback)
        activeTimers[id] = entry
        if (clampedDelay <= 0 && entry.active && state != FragmentState.DESTROYED) {
            activeTimers.remove(id)
            entry.active = false
            callback()
        } else if (clampedDelay > 0) {
            entry.schedulerTimerId = UiTimerScheduler.setTimeout(clampedDelay) {
                triggerTimer(id)
            }
        }
        return id
    }

    @Suppress("PARAMETER_NAME_CHANGED_ON_OVERRIDE")
    override fun setInterval(intervalMs: Int, callback: () -> Unit): Int {
        if (state == FragmentState.DESTROYED) return -1
        val id = nextTimerId++
        val clampedInterval = intervalMs.coerceAtLeast(1)
        val entry = ScopedTimerEntry(id = id, delayMs = clampedInterval, repeating = true, callback = callback)
        activeTimers[id] = entry
        entry.schedulerTimerId = UiTimerScheduler.setInterval(clampedInterval) {
            triggerTimer(id)
        }
        return id
    }

    @Suppress("PARAMETER_NAME_CHANGED_ON_OVERRIDE")
    override fun clearTimeout(timerId: Int) {
        val removed = activeTimers.remove(timerId)
        if (removed != null) {
            removed.active = false
            if (removed.schedulerTimerId > 0) {
                UiTimerScheduler.clearTimer(removed.schedulerTimerId)
            }
        }
        super.clearTimeout(timerId)
    }

    @Suppress("PARAMETER_NAME_CHANGED_ON_OVERRIDE")
    override fun clearInterval(timerId: Int) {
        val removed = activeTimers.remove(timerId)
        if (removed != null) {
            removed.active = false
            if (removed.schedulerTimerId > 0) {
                UiTimerScheduler.clearTimer(removed.schedulerTimerId)
            }
        }
        super.clearInterval(timerId)
    }

    override fun clearAllTimers() {
        for (entry in activeTimers.values) {
            entry.active = false
            if (entry.schedulerTimerId > 0) {
                UiTimerScheduler.clearTimer(entry.schedulerTimerId)
            }
        }
        activeTimers.clear()
        super.clearAllTimers()
    }

    /**
     * Executes a pending timer by [id] if it is still active and this fragment has not been destroyed.
     * Repeating intervals remain registered; one-shot timeouts are removed upon firing.
     */
    override fun triggerTimer(id: Int): Boolean {
        if (state == FragmentState.DESTROYED) return false
        val entry = activeTimers[id] ?: return false
        if (!entry.active) return false
        if (!entry.repeating) {
            activeTimers.remove(id)
            entry.active = false
            if (entry.schedulerTimerId > 0) {
                UiTimerScheduler.clearTimer(entry.schedulerTimerId)
            }
        }
        entry.callback()
        return true
    }

    /**
     * Advances and executes all currently active one-shot timeouts whose `delayMs <= maxDelayMs`.
     */
    override fun flushTimeouts(maxDelayMs: Int): Int {
        if (state == FragmentState.DESTROYED) return 0
        val dueIds = activeTimers.values
            .filter { it.active && !it.repeating && it.delayMs <= maxDelayMs }
            .map { it.id }
        var executed = 0
        for (id in dueIds) {
            if (triggerTimer(id)) executed++
        }
        return executed
    }

    // Convenience Dialog Helpers
    override fun alert(message: String, title: String, onDismiss: () -> Unit) {
        Dialogs.alert(title = title, message = message, ownerWindow = attachedWindow, onDismiss = onDismiss)
    }

    override fun confirm(message: String, title: String, onResult: (Boolean) -> Unit) {
        Dialogs.confirm(title = title, message = message, ownerWindow = attachedWindow, onResult = onResult)
    }

    override fun prompt(
        message: String,
        defaultValue: String,
        title: String,
        onResult: (String?) -> Unit
    ) {
        Dialogs.prompt(
            title = title,
            message = message,
            defaultValue = defaultValue,
            ownerWindow = attachedWindow,
            onResult = onResult
        )
    }

    override fun promptInt(
        message: String,
        defaultValue: Int,
        min: Int,
        max: Int,
        title: String,
        onResult: (Int?) -> Unit
    ) {
        prompt(message = message, defaultValue = defaultValue.toString(), title = title) { raw ->
            val parsed = raw?.trim()?.toIntOrNull()
            if (parsed != null && parsed in min..max) {
                onResult(parsed)
            } else {
                onResult(null)
            }
        }
    }

    override fun addLifecycleListener(listener: (FragmentState) -> Unit): com.nexustools.genericui.core.Disposable {
        lifecycleListenerLock.withLock {
            val list = lifecycleListeners ?: mutableListOf<(FragmentState) -> Unit>().also { lifecycleListeners = it }
            list.add(listener)
        }
        return object : com.nexustools.genericui.core.Disposable {
            override var isDisposed: Boolean = false
                private set
            override fun dispose() {
                if (isDisposed) return
                isDisposed = true
                lifecycleListenerLock.withLock {
                    val list = lifecycleListeners ?: return@withLock
                    list.remove(listener)
                    if (list.isEmpty()) {
                        lifecycleListeners = null
                    }
                }
            }
        }
    }

    private fun notifyLifecycleListeners(newState: FragmentState, clearAfter: Boolean = false) {
        val snapshot = lifecycleListenerLock.withLock {
            val list = lifecycleListeners ?: return@withLock null
            val copy = list.toList()
            if (clearAfter) {
                list.clear()
                lifecycleListeners = null
            }
            copy
        } ?: return
        for (listener in snapshot) {
            listener(newState)
        }
    }

    internal fun performCreate(savedState: FragmentBundle? = null) {
        if (state == FragmentState.INITIALIZED || state == FragmentState.DESTROYED) {
            state = FragmentState.CREATED
            val launchArgs = arguments
            val effectiveBundle = if (launchArgs != null) {
                FragmentBundle().apply {
                    putAll(launchArgs)
                    savedState?.let { putAll(it) }
                }
            } else {
                savedState
            }
            onCreate(effectiveBundle)
            if (savedState != null) {
                onRestoreInstanceState(savedState)
            }
            notifyLifecycleListeners(state)
        }
    }

    internal fun performStart() {
        if (state == FragmentState.INITIALIZED) {
            performCreate(null)
        }
        if (state == FragmentState.CREATED || state == FragmentState.STOPPED) {
            state = FragmentState.STARTED
            onStart()
            notifyLifecycleListeners(state)
        }
    }

    internal fun performResume() {
        if (state != FragmentState.STARTED && state != FragmentState.PAUSED) {
            performStart()
        }
        if (state == FragmentState.STARTED || state == FragmentState.PAUSED) {
            state = FragmentState.RESUMED
            syncChromeToAttachedWindow()
            onResume()
            notifyLifecycleListeners(state)
        }
    }

    internal fun performPause() {
        if (state == FragmentState.RESUMED) {
            state = FragmentState.PAUSED
            onPause()
            notifyLifecycleListeners(state)
        }
    }

    internal fun performStop() {
        if (state == FragmentState.RESUMED) {
            performPause()
        }
        if (state == FragmentState.PAUSED || state == FragmentState.STARTED) {
            state = FragmentState.STOPPED
            onStop()
            notifyLifecycleListeners(state)
        }
    }

    internal fun performDestroy() {
        clearAllTimers()
        fallbackPreferenceStore?.dispose()
        fallbackPreferenceStore = null
        if (state == FragmentState.RESUMED || state == FragmentState.PAUSED || state == FragmentState.STARTED) {
            performStop()
        }
        if (state != FragmentState.DESTROYED && state != FragmentState.INITIALIZED) {
            state = FragmentState.DESTROYED
            onDestroy()
            notifyLifecycleListeners(state, clearAfter = true)
        }
        dispose()
    }

    override fun dispose() {
        clearAllTimers()
        fallbackPreferenceStore?.dispose()
        fallbackPreferenceStore = null
        notifyLifecycleListeners(FragmentState.DESTROYED, clearAfter = true)
        super.dispose()
    }

    private companion object {
        val lifecycleListenerLock = com.nexustools.knode.runtime.KNodePlatformLock()
    }

    /** Reified convenience for [canOpenAdditionalWindow]. */
    inline fun <reified T : IFragment> canOpenAdditionalWindow(): Boolean =
        canOpenAdditionalWindow(T::class)

    /** Reified convenience for [startFragment]. */
    inline fun <reified T : IFragment> startFragment(
        launchArgs: FragmentBundle? = null,
        openAdditionalWindow: Boolean = false,
        addToBackStack: Boolean = true,
        clearTask: Boolean = false,
        targetWindow: IWindow? = null
    ): T = startFragment(
        fragmentClass = T::class,
        launchArgs = launchArgs,
        openAdditionalWindow = openAdditionalWindow,
        addToBackStack = addToBackStack,
        clearTask = clearTask,
        targetWindow = targetWindow
    )

    /** Reified convenience for [startFragment] with key-value pair arguments. */
    inline fun <reified T : IFragment> startFragment(
        firstArg: Pair<String, Any?>,
        vararg extraArgs: Pair<String, Any?>,
        openAdditionalWindow: Boolean = false,
        addToBackStack: Boolean = true,
        clearTask: Boolean = false,
        targetWindow: IWindow? = null
    ): T = startFragment(
        fragmentClass = T::class,
        launchArgs = FragmentBundle.of(firstArg, *extraArgs),
        openAdditionalWindow = openAdditionalWindow,
        addToBackStack = addToBackStack,
        clearTask = clearTask,
        targetWindow = targetWindow
    )
}
