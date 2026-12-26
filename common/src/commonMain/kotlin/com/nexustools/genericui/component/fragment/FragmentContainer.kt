package com.nexustools.genericui.component.fragment

import com.nexustools.genericui.component.layout.Container
import com.nexustools.genericui.component.shell.Window
import com.nexustools.genericui.enums.fragment.FragmentState
import com.nexustools.genericui.window.IWindow
import com.nexustools.genericui.window.WindowChromePreference
import com.nexustools.genericui.window.WindowConfiguration

/**
 * Container component implementing [FragmentHost] that hosts an active [Fragment],
 * drives its Activity-like lifecycle (`onCreate`, `onStart`, `onResume`, `onPause`, `onStop`, `onDestroy`),
 * and maintains optional fragment back and forward stacks with saved [FragmentBundle] state.
 */
open class FragmentContainer(
    initialFragment: Fragment? = null,
    internal var hostWindow: Window? = null
) : Container("fragment-container"), FragmentHost {

    private data class StackEntry(
        val fragment: Fragment,
        val savedState: FragmentBundle
    )

    private val backStack = mutableListOf<StackEntry>()
    private val forwardStack = mutableListOf<StackEntry>()
    private var lastFragmentAppliedCustomChrome: Boolean = false

    @Suppress("USELESS_CAST")
    var hostingIWindow: IWindow? = hostWindow as? IWindow
        set(value) {
            field = value
            attachHostingIWindowListeners(value)
        }

    override var currentFragment: Fragment? = null
        protected set

    override val backStackDepth: Int
        get() = backStack.size

    override val forwardStackDepth: Int
        get() = forwardStack.size

    override val canGoBack: Boolean
        get() = backStack.isNotEmpty()

    override val canGoForward: Boolean
        get() = forwardStack.isNotEmpty()

    init {
        htmlTag = "genericui:fragment-container"
        if (hostWindow != null) {
            hostWindow?.setOnWindowFocusChanged { focused ->
                currentFragment?.onWindowFocusChanged(focused)
            }
        } else {
            attachHostingIWindowListeners(hostingIWindow)
        }
        if (initialFragment != null) {
            setFragment(initialFragment)
        }
    }

    private fun attachHostingIWindowListeners(window: IWindow?) {
        if (window == null || hostWindow != null) return
        window.setOnWindowResize { config ->
            onResize(config.widthDp, config.heightDp)
            onConfigurationChanged(config)
        }
        window.setOnWindowFocusChanged { focused ->
            currentFragment?.onWindowFocusChanged(focused)
        }
    }

    override fun onResize(viewportWidth: Int, viewportHeight: Int) {
        currentFragment?.onResize(viewportWidth, viewportHeight)
    }

    override fun onConfigurationChanged(newConfig: WindowConfiguration) {
        currentFragment?.onConfigurationChanged(newConfig)
    }

    override fun setFragment(fragment: Fragment) {
        runNativePeerLifecycleOnUiIfRequired {
            clearAndDestroyStack(backStack)
            clearAndDestroyStack(forwardStack)
            transitionToFragment(fragment, destroyPrevious = true, restoredState = null)
        }
    }

    override fun pushFragment(fragment: Fragment) {
        runNativePeerLifecycleOnUiIfRequired {
            clearAndDestroyStack(forwardStack)
            val outgoing = currentFragment
            if (outgoing != null) {
                val bundle = FragmentBundle()
                outgoing.onSaveInstanceState(bundle)
                outgoing.performStop()
                outgoing.attachedWindow = null
                outgoing.attachedIWindow = null
                outgoing.fragmentHost = null
                removeChild(outgoing)
                backStack.add(StackEntry(outgoing, bundle))
            }
            transitionToFragment(fragment, destroyPrevious = false, restoredState = null)
        }
    }

    override fun popFragment(): Boolean {
        return runNativePeerLifecycleOnUiIfRequired {
            if (backStack.isEmpty()) return@runNativePeerLifecycleOnUiIfRequired false
            val outgoing = currentFragment
            if (outgoing != null) {
                val bundle = FragmentBundle()
                outgoing.onSaveInstanceState(bundle)
                outgoing.performStop()
                outgoing.attachedWindow = null
                outgoing.attachedIWindow = null
                outgoing.fragmentHost = null
                removeChild(outgoing)
                forwardStack.add(StackEntry(outgoing, bundle))
            }
            val entry = backStack.removeAt(backStack.lastIndex)
            transitionToFragment(entry.fragment, destroyPrevious = false, restoredState = entry.savedState)
            true
        }
    }

    override fun goForward(): Boolean {
        return runNativePeerLifecycleOnUiIfRequired {
            if (forwardStack.isEmpty()) return@runNativePeerLifecycleOnUiIfRequired false
            val outgoing = currentFragment
            if (outgoing != null) {
                val bundle = FragmentBundle()
                outgoing.onSaveInstanceState(bundle)
                outgoing.performStop()
                outgoing.attachedWindow = null
                outgoing.attachedIWindow = null
                outgoing.fragmentHost = null
                removeChild(outgoing)
                backStack.add(StackEntry(outgoing, bundle))
            }
            val entry = forwardStack.removeAt(forwardStack.lastIndex)
            transitionToFragment(entry.fragment, destroyPrevious = false, restoredState = entry.savedState)
            true
        }
    }

    override fun replaceFragment(fragment: Fragment) {
        runNativePeerLifecycleOnUiIfRequired {
            clearAndDestroyStack(forwardStack)
            transitionToFragment(fragment, destroyPrevious = true, restoredState = null)
        }
    }

    /**
     * Destroys [currentFragment] (if any), clears both back and forward navigation stacks,
     * detaches the fragment view from this container, and sets [currentFragment] to `null`
     * without closing or disposing any parent [Window].
     */
    fun clearCurrentFragment() {
        runNativePeerLifecycleOnUiIfRequired {
            val outgoing = currentFragment
            clearAndDestroyStack(backStack)
            clearAndDestroyStack(forwardStack)
            if (outgoing != null) {
                outgoing.performPause()
                outgoing.performStop()
                outgoing.performDestroy()
                outgoing.attachedWindow = null
                outgoing.attachedIWindow = null
                outgoing.fragmentHost = null
                if (children.contains(outgoing)) {
                    removeChild(outgoing)
                }
            }
            currentFragment = null
            lastFragmentAppliedCustomChrome = false
        }
    }

    /**
     * Detaches [currentFragment] from this container via [removeChildPreservingNativePeer] WITHOUT
     * calling `performDestroy()`, leaving the live fragment (and its native peer) intact for transfer
     * to another container or window.
     */
    fun detachCurrentFragment(): Fragment? {
        return runNativePeerLifecycleOnUiIfRequired {
            val outgoing = currentFragment ?: return@runNativePeerLifecycleOnUiIfRequired null
            outgoing.attachedWindow = null
            outgoing.attachedIWindow = null
            outgoing.fragmentHost = null
            if (children.contains(outgoing)) {
                removeChildPreservingNativePeer(outgoing)
            }
            currentFragment = null
            lastFragmentAppliedCustomChrome = false
            outgoing
        }
    }

    private fun clearAndDestroyStack(stack: MutableList<StackEntry>) {
        for (entry in stack) {
            if (entry.fragment !== currentFragment) {
                entry.fragment.performDestroy()
            }
        }
        stack.clear()
    }

    @Suppress("USELESS_CAST")
    private fun resolveHostingIWindow(): IWindow? =
        hostingIWindow ?: (hostWindow as? IWindow)

    private fun resolveAttachedWindow(): Window? =
        hostWindow ?: (hostingIWindow as? Window)

    private fun transitionToFragment(
        incoming: Fragment,
        destroyPrevious: Boolean,
        restoredState: FragmentBundle?
    ) {
        val outgoing = currentFragment
        if (outgoing != null && outgoing !== incoming && children.contains(outgoing)) {
            if (destroyPrevious) {
                outgoing.performDestroy()
            } else {
                outgoing.performStop()
            }
            outgoing.attachedWindow = null
            outgoing.attachedIWindow = null
            outgoing.fragmentHost = null
            removeChild(outgoing)
        }

        val resolvedIWindow = resolveHostingIWindow()
        val resolvedWindow = resolveAttachedWindow()

        currentFragment = incoming
        incoming.fragmentHost = this
        incoming.attachedWindow = resolvedWindow
        incoming.attachedIWindow = resolvedIWindow
        if (resolvedWindow != null || resolvedIWindow != null) {
            htmlTag = "genericui:app"
        }
        incoming.htmlTag = "genericui:fragment"

        if (incoming.state == FragmentState.INITIALIZED || incoming.state == FragmentState.DESTROYED) {
            incoming.performCreate(restoredState)
        } else if (restoredState != null) {
            incoming.onRestoreInstanceState(restoredState)
        }
        if (resolvedWindow != null || resolvedIWindow != null) {
            htmlTag = "genericui:app"
        }
        incoming.htmlTag = "genericui:fragment"
        if (!children.contains(incoming)) {
            addChild(incoming)
        }
        syncFragmentChrome(incoming)
        if (resolveActiveFactory() != null) {
            incoming.performStart()
            incoming.performResume()
            if (resolvedWindow != null) {
                resolvedWindow.currentWindowConfigurationForDispatch()?.let { cfg ->
                    incoming.onResize(cfg.widthDp, cfg.heightDp)
                    incoming.onConfigurationChanged(cfg)
                }
            } else if (resolvedIWindow != null) {
                val winSize = resolvedIWindow.getWindowSize()
                if (winSize.width > 0 && winSize.height > 0) {
                    incoming.onResize(winSize.width, winSize.height)
                }
            }
        }
    }

    internal fun syncFragmentChrome(fragment: Fragment) {
        val resolvedIWindow = resolveHostingIWindow()
        val resolvedWindow = resolveAttachedWindow()
        fragment.attachedWindow = resolvedWindow
        fragment.attachedIWindow = resolvedIWindow
        val effectiveWindow: IWindow? = resolvedWindow ?: resolvedIWindow
        val pref = fragment.windowChromePreference
        val shouldApplyCustomChrome = pref != WindowChromePreference.SYSTEM_DEFAULT &&
            effectiveWindow != null &&
            effectiveWindow.canApplyChromePreference(pref)
        if (!shouldApplyCustomChrome && lastFragmentAppliedCustomChrome) {
            resolvedWindow?.applyChromePreference(WindowChromePreference.SYSTEM_DEFAULT)
            if (resolvedIWindow !== resolvedWindow) {
                resolvedIWindow?.applyChromePreference(WindowChromePreference.SYSTEM_DEFAULT)
            }
        }
        fragment.syncChromeToAttachedWindow()
        lastFragmentAppliedCustomChrome = shouldApplyCustomChrome
        if (resolvedWindow == null && resolvedIWindow != null) {
            resolvedIWindow.setFullscreen(fragment.isFullscreen(), fragment.getDisplayCutoutMode())
            if (shouldApplyCustomChrome) {
                resolvedIWindow.applyChromePreference(pref)
            } else {
                fragment.getTitleBar()?.let { resolvedIWindow.setTitleBar(it) }
            }
            if (fragment.pageTitle.isNotBlank()) {
                resolvedIWindow.setTitle(fragment.pageTitle)
            }
        }
    }

    fun startActiveFragment() {
        currentFragment?.performStart()
    }

    fun pauseActiveFragment() {
        currentFragment?.performPause()
    }

    fun ensureActiveFragmentStartedAndResumed() {
        val active = currentFragment ?: return
        active.attachedWindow = resolveAttachedWindow()
        active.attachedIWindow = resolveHostingIWindow()
        if (active.state == FragmentState.INITIALIZED) {
            active.performCreate(null)
        }
        active.performStart()
        active.performResume()
        syncFragmentChrome(active)
    }

    override fun dispose() {
        clearAndDestroyStack(backStack)
        clearAndDestroyStack(forwardStack)
        currentFragment?.performDestroy()
        currentFragment = null
        super.dispose()
    }
}
