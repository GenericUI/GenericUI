package com.nexustools.genericui.component.fragment.helper

import com.nexustools.genericui.component.action.Button
import com.nexustools.genericui.component.fragment.Fragment
import com.nexustools.genericui.component.fragment.FragmentBundle
import com.nexustools.genericui.component.layout.Container
import com.nexustools.genericui.component.layout.LayerSizingMode
import com.nexustools.genericui.component.shell.FragmentApplication
import com.nexustools.genericui.component.shell.Window
import com.nexustools.genericui.core.UiTimerScheduler
import com.nexustools.genericui.enums.window.SoftInputMode
import com.nexustools.genericui.window.WindowConfiguration
import com.nexustools.knode.jest.dsl.JestSuite
import com.nexustools.knode.jest.dsl.JestSuiteNode
import com.nexustools.knode.jest.dsl.jestSuite

/**
 * Unit tests for [FragmentHostFragment], [FragmentHostSystem], [FragmentTransitionSpec]
 * (including `FadeExpandShrink`), [FragmentHistoryBridge] `#hash` + browser history state,
 * and adaptive Back/Forward navigation chrome in [com.nexustools.genericui.window.TitleBar] vs fallback `Navbar`.
 */

private class FakeWebHistoryBridge : FragmentHistoryBridge {
    override val isSupported: Boolean = true
    var currentHash: String = ""
    var currentState: FragmentBundle? = null
    var currentIndex: Int = 0
    var popStateListener: ((String, Int?, FragmentBundle?) -> Unit)? = null

    data class Entry(val route: String, val index: Int, val title: String, val state: FragmentBundle)
    val history = mutableListOf<Entry>()

    override fun currentRouteHash(): String? = currentHash.removePrefix("#").takeIf { it.isNotEmpty() }

    override fun currentSavedState(): FragmentBundle? = currentState

    override fun currentHistoryIndex(): Int? = currentIndex

    override fun pushState(route: String, historyIndex: Int, title: String, state: FragmentBundle?) {
        val copy = FragmentBundle().apply { if (state != null) putAll(state) }
        currentHash = "#$route"
        currentIndex = historyIndex
        currentState = copy
        history.add(Entry(route, historyIndex, title, copy))
    }

    override fun replaceState(route: String, historyIndex: Int, title: String, state: FragmentBundle?) {
        val copy = FragmentBundle().apply { if (state != null) putAll(state) }
        currentHash = "#$route"
        currentIndex = historyIndex
        currentState = copy
        val existingIdx = history.indexOfFirst { it.index == historyIndex }
        val entry = Entry(route, historyIndex, title, copy)
        if (existingIdx >= 0) {
            history[existingIdx] = entry
        } else {
            history.add(entry)
        }
    }

    override fun goBack(): Boolean {
        val targetIdx = currentIndex - 1
        val entry = history.firstOrNull { it.index == targetIdx } ?: return false
        currentHash = "#${entry.route}"
        currentIndex = entry.index
        currentState = entry.state
        popStateListener?.invoke(entry.route, entry.index, entry.state)
        return true
    }

    override fun goForward(): Boolean {
        val targetIdx = currentIndex + 1
        val entry = history.firstOrNull { it.index == targetIdx } ?: return false
        currentHash = "#${entry.route}"
        currentIndex = entry.index
        currentState = entry.state
        popStateListener?.invoke(entry.route, entry.index, entry.state)
        return true
    }

    override fun setOnPopStateListener(
        listener: ((route: String, historyIndex: Int?, restoredState: FragmentBundle?) -> Unit)?
    ) {
        popStateListener = listener
    }
}
private class MenuRouteFragment : Fragment() {
    val menuBox = Container("div", "menu")
    var restoredScrollY: Int = 0

    init {
        pageTitle = "Main Menu"
        addChild(menuBox)
    }

    override fun onCreate(savedState: FragmentBundle?) {
        super.onCreate(savedState)
        restoredScrollY = savedState?.getInt("scrollY", 0) ?: 0
    }

    override fun onSaveInstanceState(outState: FragmentBundle) {
        super.onSaveInstanceState(outState)
        outState.putInt("scrollY", restoredScrollY)
    }
}
private class PlayRouteFragment : Fragment() {
    val menuBox = Container("div", "menu")
    var levelId: String = "1"

    init {
        pageTitle = "Play Game"
        addChild(menuBox)
    }

    override fun onCreate(savedState: FragmentBundle?) {
        super.onCreate(savedState)
        levelId = savedState?.getString("level", "1") ?: "1"
    }

    override fun onSaveInstanceState(outState: FragmentBundle) {
        super.onSaveInstanceState(outState)
        outState.putString("level", levelId)
    }
}
private class SoftInputConfigTrackingFragment(
    val tag: String,
    mode: SoftInputMode,
    private val observedConfigs: MutableList<Pair<String, WindowConfiguration>>,
    private val observedResizes: MutableList<Triple<String, Int, Int>>
) : Fragment() {
    init {
        softInputMode = mode
        pageTitle = tag
    }

    override fun onConfigurationChanged(config: WindowConfiguration) {
        super.onConfigurationChanged(config)
        observedConfigs.add(tag to config)
    }

    override fun onResize(viewportWidth: Int, viewportHeight: Int) {
        super.onResize(viewportWidth, viewportHeight)
        observedResizes.add(Triple(tag, viewportWidth, viewportHeight))
    }
}
private open class TitledRouteFragment(private val name: String) : Fragment() {
    init {
        pageTitle = name
    }
}
private class AssetManagerFragment : TitledRouteFragment("Asset Manager")
private class BloodlinesFragment : TitledRouteFragment("Bloodlines")
private class TaxonomiesFragment : TitledRouteFragment("Taxonomies")

@JestSuite
val fragmentHostFragmentSuite: JestSuiteNode = jestSuite("FragmentHostFragmentTest") {

    it("testFragmentHostSystemRoutesBackForwardAndWebHashHistoryState") {

        val bridge = FakeWebHistoryBridge()
        val root = Container("div")
        val host = FragmentHostSystem(
            rootContainer = root,
            appTitle = "DCApp",
            transitionSpec = FragmentTransitionSpec.None,
            historyBridge = bridge
        )

        host.registerRoute("menu", MenuRouteFragment::class, title = "Main Menu") { MenuRouteFragment() }
        host.registerRoute("play", PlayRouteFragment::class, title = "Play Game") { PlayRouteFragment() }

        val menuFrag = host.navigateToRoute("menu", addToBackStack = false) as MenuRouteFragment
        menuFrag.restoredScrollY = 240
        expect(bridge.currentHash).toEqual("#menu")
        expect(host.backStackDepth).toEqual(0)
        expect(host.canGoBack).toBe(false)

        val playArgs = FragmentBundle.of("level" to "boss-stage")
        val playFrag = host.navigateToRoute("play", args = playArgs, addToBackStack = true) as PlayRouteFragment
        expect(playFrag.levelId).toEqual("boss-stage")
        expect(bridge.currentHash).toEqual("#play")
        expect(host.backStackDepth).toEqual(1)
        expect(host.canGoBack).toBe(true)
        expect(host.canGoForward).toBe(false)

        // Simulate browser Back button via popstate
        expect(bridge.goBack()).toBe(true)
        val restoredMenu = host.currentFragment as? MenuRouteFragment
        expect(restoredMenu).toBeNotNull(); if (restoredMenu == null) throw AssertionError("Expected restoredMenu to be non-null")
        expect(restoredMenu.restoredScrollY).toEqual(240)
        expect(host.currentRoute).toEqual("menu")
        expect(host.canGoForward).toBe(true)

        // Simulate browser Forward button via popstate
        expect(bridge.goForward()).toBe(true)
        val restoredPlay = host.currentFragment as? PlayRouteFragment
        expect(restoredPlay).toBeNotNull(); if (restoredPlay == null) throw AssertionError("Expected restoredPlay to be non-null")
        expect(restoredPlay.levelId).toEqual("boss-stage")
        expect(host.currentRoute).toEqual("play")

    }


    it("testFadeExpandShrinkTransitionAndLoaderOverlay") {

        val root = Container("div")
        val host = FragmentHostSystem(
            rootContainer = root,
            appTitle = "DCGame",
            transitionSpec = FragmentTransitionSpec.FadeExpandShrink()
        )
        host.registerRoute("menu", MenuRouteFragment::class) { MenuRouteFragment() }
        host.registerRoute("play", PlayRouteFragment::class) { PlayRouteFragment() }

        val first = host.navigateToRoute("menu", addToBackStack = false)
        expect(first.hasClass("created")).toBe(true)

        // Advance past the 50ms enter activation delay
        UiTimerScheduler.advanceTimeBy(60)
        expect(first.hasClass("created")).toBe(false)

        // Test loading spinner synchronization
        expect(host.loaderContainer.isVisible).toBe(false)
        first.beginLoading()
        expect(host.loaderContainer.isVisible).toBe(true)
        first.endLoading()
        expect(host.loaderContainer.isVisible).toBe(false)

        // Navigate to second fragment with FadeExpandShrink (keepOutgoingMountedDuringExit = true)
        val second = host.navigateToRoute("play", addToBackStack = true)
        expect(first.hasClass("destroyed")).toBe(true)
        expect(second.hasClass("created")).toBe(true)
        expect(host.stageContainer.children.size).toEqual(2)
        expect(host.stageLayout.layers.size).toEqual(2)
        expect(host.stageContainer.hasClass("gui-layered-container")).toBe(true)
        expect(host.stageContainer.style.position).toEqual(com.nexustools.genericui.enums.css.CssPosition.RELATIVE)

        val outgoingConstraint = host.stageLayout.getLayerConstraint(first)
        val incomingConstraint = host.stageLayout.getLayerConstraint(second)
        expect(outgoingConstraint).toBeNotNull(); if (outgoingConstraint == null) throw AssertionError("Expected outgoingConstraint to be non-null")
        expect(incomingConstraint).toBeNotNull(); if (incomingConstraint == null) throw AssertionError("Expected incomingConstraint to be non-null")
        expect(outgoingConstraint.sizingMode).toEqual(LayerSizingMode.FILL)
        expect(incomingConstraint.sizingMode).toEqual(LayerSizingMode.FILL)
        expect(outgoingConstraint.passThroughPointerEvents).toBe(true)
        expect(first.style.position).toEqual(com.nexustools.genericui.enums.css.CssPosition.ABSOLUTE)
        expect(second.style.position).toEqual(com.nexustools.genericui.enums.css.CssPosition.ABSOLUTE)
        expect(first.style.width).toEqual(com.nexustools.genericui.style.css.CssLength.PERCENT_100)
        expect(first.style.height).toEqual(com.nexustools.genericui.style.css.CssLength.PERCENT_100)
        expect(second.style.width).toEqual(com.nexustools.genericui.style.css.CssLength.PERCENT_100)
        expect(second.style.height).toEqual(com.nexustools.genericui.style.css.CssLength.PERCENT_100)

        // Advance past the 50ms activation delay -> incoming layer moves above outgoing with zIndex = 5
        UiTimerScheduler.advanceTimeBy(60)
        val activeIncomingConstraint = host.stageLayout.getLayerConstraint(second)
        expect(activeIncomingConstraint).toBeNotNull(); if (activeIncomingConstraint == null) throw AssertionError("Expected activeIncomingConstraint to be non-null")
        expect(activeIncomingConstraint.zIndex).toEqual(5)
        expect(activeIncomingConstraint.passThroughPointerEvents).toBe(false)
        expect(host.stageLayout.getLayerConstraint(first)?.zIndex).toEqual(0)

        // Advance past remaining exit duration (500ms)
        UiTimerScheduler.advanceTimeBy(500)
        expect(host.stageContainer.children.size).toEqual(1)
        expect(host.stageLayout.layers.size).toEqual(1)
        expect(host.currentFragment === second).toBe(true)

    }


    it("testFragmentHostFragmentNavigationChromeModes") {

        // 1. DCGame mode: showBackButton = false, showForwardButton = false -> neither titlebar buttons nor fallback navbar
        val gameHost = FragmentHostFragment(
            appTitle = "DCGame",
            transitionSpec = FragmentTransitionSpec.FadeExpandShrink(),
            navigationChrome = FragmentNavigationChromeConfig(
                showBackButton = false,
                showForwardButton = false,
                showNavbarFallback = false
            )
        )
        val gameApp = FragmentApplication(initialFragment = gameHost, title = "DCGame")
        expect(gameHost.fallbackNavbar.isVisible).toBe(false)
        expect(gameHost.backButton.mountedInTitleBar).toBe(false)
        expect(gameApp.mainIWindow.getTitle()).toEqual("DCGame")

        // 2. DCApp mode on custom-titlebar window: showBackButton = true -> embeds backButton in TitleBar (mountedInTitleBar = true)
        val customBtn = Button("Sync")
        val appHost = FragmentHostFragment(
            appTitle = "DCApp",
            navigationChrome = FragmentNavigationChromeConfig(
                showBackButton = true,
                showForwardButton = true,
                preferTitleBarNavigation = true
            ).addTrailing(customBtn)
        )
        val win = Window("DCApp")
        win.getOrCreateFragmentContainer().setFragment(appHost)
        appHost.refreshNavigationChrome()

        expect(appHost.backButton.mountedInTitleBar).toBe(true)
        expect(appHost.forwardButton.mountedInTitleBar).toBe(true)
        expect(customBtn.mountedInTitleBar).toBe(true)
        expect(appHost.fallbackNavbar.isVisible).toBe(false)

        // 3. Fallback Navbar mode when preferTitleBarNavigation = false
        val navbarHost = FragmentHostFragment(
            appTitle = "Episode Caster",
            navigationChrome = FragmentNavigationChromeConfig(
                showBackButton = true,
                preferTitleBarNavigation = false,
                showNavbarFallback = true
            )
        )
        navbarHost.refreshNavigationChrome()
        expect(navbarHost.backButton.mountedInTitleBar).toBe(false)
        expect(navbarHost.fallbackNavbar.isVisible).toBe(true)

    }


    it("testWindowTitleAlwaysMatchesActiveFragmentAcrossPushBackAndForward") {

        val bridge = FakeWebHistoryBridge()
        val previousFactory = FragmentHistoryBridge.factory
        FragmentHistoryBridge.factory = { bridge }
        try {
            val host = FragmentHostFragment(appTitle = "DC App")
            val app = FragmentApplication(initialFragment = host, title = "DC App")
            host.registerRoute("asset", AssetManagerFragment::class) { AssetManagerFragment() }
            host.registerRoute("asset/bloodline", BloodlinesFragment::class) { BloodlinesFragment() }
            host.registerRoute("asset/taxonomy", TaxonomiesFragment::class) { TaxonomiesFragment() }

            fun assertTitles(expectedPage: String, step: String) {
                val expected = "DC App - $expectedPage"
                expect(app.mainIWindow.getTitle()).toEqual(expected)
                val activeEntry = bridge.history.firstOrNull { it.index == bridge.currentIndex }
                expect(activeEntry?.title).toEqual(expected)
            }

            host.navigateToRoute("asset", addToBackStack = false)
            assertTitles("Asset Manager", "initial navigation")
            host.navigateToRoute("asset/bloodline")
            assertTitles("Bloodlines", "push asset/bloodline")
            host.navigateToRoute("asset/taxonomy")
            assertTitles("Taxonomies", "push asset/taxonomy")
            expect(host.popBackStack()).toBe(true)
            assertTitles("Bloodlines", "back")
            expect(host.goForward()).toBe(true)
            assertTitles("Taxonomies", "forward")
        } finally {
            FragmentHistoryBridge.factory = previousFactory
        }

    }


    it("testDeepLinkedInitialRouteBrowserBackToBlankHashTransitionsToHomeRoute") {

        val bridge = FakeWebHistoryBridge()
        bridge.currentHash = "#asset/bloodline"
        val root = Container("div")
        val host = FragmentHostSystem(
            rootContainer = root,
            appTitle = "DC App",
            transitionSpec = FragmentTransitionSpec.None,
            historyBridge = bridge
        )
        host.registerRoute("", MenuRouteFragment::class, title = "Home") { MenuRouteFragment() }
        host.registerRoute("asset", AssetManagerFragment::class, title = "Asset Manager") { AssetManagerFragment() }
        host.registerRoute("asset/bloodline", BloodlinesFragment::class, title = "Bloodlines") { BloodlinesFragment() }

        val initialFrag = host.resolveInitialDeepLink("")
        expect(initialFrag is BloodlinesFragment).toBe(true)
        expect(host.currentRoute).toEqual("asset/bloodline")

        // Simulate Browser Back to a blank hash ("") when history index 0 was deep-linked to "asset/bloodline"
        bridge.currentHash = ""
        bridge.popStateListener?.invoke("", 0, null)

        expect(host.currentRoute).toEqual("")
        expect(host.currentFragment is MenuRouteFragment).toBe(true)

    }


    it("testFragmentHostCachesViewportConfigurationAndPropagatesSoftInputModes") {

        val observedConfigs = mutableListOf<Pair<String, WindowConfiguration>>()
        val observedResizes = mutableListOf<Triple<String, Int, Int>>()

        val hostFragment = FragmentHostFragment(
            appTitle = "SoftInputTest",
            transitionSpec = FragmentTransitionSpec.None
        )
        hostFragment.softInputMode = SoftInputMode.ADJUST_PAN

        val softInputChanges = mutableListOf<SoftInputMode>()
        hostFragment.onActiveFragmentSoftInputModeChanged = { mode ->
            softInputChanges.add(mode)
        }

        hostFragment.registerRoute("connect", SoftInputConfigTrackingFragment::class, title = "Connect") {
            SoftInputConfigTrackingFragment("connect", SoftInputMode.ADJUST_RESIZE, observedConfigs, observedResizes)
        }
        hostFragment.registerRoute("player", SoftInputConfigTrackingFragment::class, title = "Player") {
            SoftInputConfigTrackingFragment("player", SoftInputMode.ADJUST_NOTHING, observedConfigs, observedResizes)
        }
        hostFragment.registerRoute("fallback", SoftInputConfigTrackingFragment::class, title = "Fallback") {
            SoftInputConfigTrackingFragment("fallback", SoftInputMode.UNSPECIFIED, observedConfigs, observedResizes)
        }

        val phoneConfig = WindowConfiguration(
            widthPx = 1440,
            heightPx = 3120,
            densityScale = 3.75f,
            smallestScreenWidthDp = 384
        )
        hostFragment.onConfigurationChanged(phoneConfig)
        hostFragment.onResize(1440, 3120)

        val connect = hostFragment.navigateToRoute("connect", addToBackStack = false) as SoftInputConfigTrackingFragment
        expect(hostFragment.softInputMode).toEqual(SoftInputMode.ADJUST_RESIZE)
        expect(softInputChanges.lastOrNull()).toEqual(SoftInputMode.ADJUST_RESIZE)
        expect(observedConfigs.any { it.first == "connect" && it.second.densityScale == 3.75f && it.second.widthPx == 1440 }).toBe(true)
        expect(observedResizes.any { it.first == "connect" && it.second == 1440 && it.third == 3120 }).toBe(true)

        val player = hostFragment.navigateToRoute("player", addToBackStack = true) as SoftInputConfigTrackingFragment
        expect(hostFragment.softInputMode).toEqual(SoftInputMode.ADJUST_NOTHING)
        expect(softInputChanges.lastOrNull()).toEqual(SoftInputMode.ADJUST_NOTHING)
        expect(observedConfigs.any { it.first == "player" && it.second.densityScale == 3.75f && it.second.smallestScreenWidthDp == 384 }).toBe(true)

        // Dynamic softInputMode mutation on active child notifies host observer live
        player.softInputMode = SoftInputMode.ADJUST_PAN
        expect(hostFragment.softInputMode).toEqual(SoftInputMode.ADJUST_PAN)
        expect(softInputChanges.lastOrNull()).toEqual(SoftInputMode.ADJUST_PAN)

        // Navigating to a fragment with UNSPECIFIED inherits FragmentHostFragment's own softInputMode (ADJUST_PAN)
        hostFragment.navigateToRoute("fallback", addToBackStack = true)
        expect(hostFragment.softInputMode).toEqual(SoftInputMode.ADJUST_PAN)

        // Popping back twice returns to Connect (ADJUST_RESIZE)
        expect(hostFragment.popBackStack()).toBe(true)
        expect(hostFragment.popBackStack()).toBe(true)
        expect(hostFragment.currentFragment === connect).toBe(true)
        expect(hostFragment.softInputMode).toEqual(SoftInputMode.ADJUST_RESIZE)
        expect(softInputChanges.lastOrNull()).toEqual(SoftInputMode.ADJUST_RESIZE)

    }
}
