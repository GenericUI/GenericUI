package com.nexustools.genericui.component.fragment

import com.nexustools.genericui.component.fragment.helper.TabItemSpec
import com.nexustools.genericui.component.fragment.helper.TabbedChromeMode
import com.nexustools.genericui.component.fragment.helper.TabbedFragment
import com.nexustools.genericui.component.fragment.helper.TabbedFragmentConfig
import com.nexustools.genericui.component.shell.Application
import com.nexustools.genericui.component.shell.FragmentApplication
import com.nexustools.genericui.enums.fragment.FragmentState
import com.nexustools.knode.jest.dsl.JestSuite
import com.nexustools.knode.jest.dsl.JestSuiteNode
import com.nexustools.knode.jest.dsl.jestSuite

private class SampleTabFragment(val label: String) : Fragment() {
    init {
        pageTitle = label
    }
}

@JestSuite
val tabbedFragmentSuite: JestSuiteNode = jestSuite("TabbedFragmentTest") {

    it("applicationGetPreferenceStoreLazilyInitializesAndReusesInstance") {

        val app = Application(title = "PrefStoreTestApp")
        try {
            val store1 = app.getPreferenceStore()
            val store2 = app.getPreferenceStore()
            expect(store2 === store1).toBe(true)

            store1.putString("theme.accent", "#2A80FF")
            expect(store2.getString("theme.accent")).toEqual("#2A80FF")

            app.dispose()
            val storeAfterDispose = app.getPreferenceStore()
            expect(storeAfterDispose !== store1).toBe(true)
        } finally {
            app.dispose()
        }

    }


    it("fragmentGetPreferenceStoreStandaloneAndApplicationDelegation") {

        val standalone = SampleTabFragment("Standalone")
        try {
            val fallback1 = standalone.getPreferenceStore()
            val fallback2 = standalone.getPreferenceStore()
            expect(fallback2 === fallback1).toBe(true)

            fallback1.putInt("standalone.counter", 42)
            expect(fallback2.getInt("standalone.counter")).toEqual(42)
        } finally {
            standalone.dispose()
        }

        val hostedFragment = SampleTabFragment("Hosted")
        val app = FragmentApplication(hostedFragment, title = "HostedFragmentApp")
        try {
            val appStore = app.getPreferenceStore()
            val fragmentStore = hostedFragment.getPreferenceStore()
            expect(fragmentStore === appStore).toBe(true)
        } finally {
            app.dispose()
        }

    }


    it("tabbedFragmentOpenSelectReuseUpdateMoveAndCloseLifecycle") {

        val tabbed = TabbedFragment(
            config = TabbedFragmentConfig(allowCloseLastTab = false)
        )
        var homeCreateCount = 0
        var docsCreateCount = 0
        var settingsCreateCount = 0

        try {
            tabbed.openTab(
                tabId = "home",
                title = "Home",
                subtitle = "Dashboard",
                closable = true
            ) {
                homeCreateCount++
                SampleTabFragment("Home")
            }
            tabbed.openTab(
                tabId = "docs",
                title = "Docs",
                subtitle = "API Reference",
                badgeText = "3",
                closable = true
            ) {
                docsCreateCount++
                SampleTabFragment("Docs")
            }
            tabbed.openTab(
                tabId = "pinned-settings",
                title = "Settings",
                pinned = true,
                closable = true
            ) {
                settingsCreateCount++
                SampleTabFragment("Settings")
            }

            expect(tabbed.tabCount).toEqual(3)
            expect(tabbed.activeTabId).toEqual("home")
            expect(tabbed.activeTabIndex).toEqual(0)
            expect(homeCreateCount).toEqual(1)
            expect(docsCreateCount).toEqual(0)

            val homeFragment = tabbed.getTabFragment("home")
            expect(homeFragment).toBeNotNull(); if (homeFragment == null) throw AssertionError("Expected homeFragment to be non-null")
            expect(tabbed.activeFragment === homeFragment).toBe(true)

            // Switch to docs tab and verify lazy creation
            expect(tabbed.selectTab("docs")).toBe(true)
            expect(tabbed.activeTabId).toEqual("docs")
            expect(tabbed.activeTabIndex).toEqual(1)
            expect(docsCreateCount).toEqual(1)
            val docsFragment = tabbed.getTabFragment("docs")
            expect(docsFragment).toBeNotNull(); if (docsFragment == null) throw AssertionError("Expected docsFragment to be non-null")
            expect(tabbed.activeFragment === docsFragment).toBe(true)

            // Switch back to home tab and verify cached Fragment instance is reused
            expect(tabbed.selectTabAt(0)).toBe(true)
            expect(tabbed.activeTabId).toEqual("home")
            expect(homeCreateCount).toEqual(1)
            expect(tabbed.activeFragment === homeFragment).toBe(true)

            // Update title, subtitle, badge, and reorder tabs
            expect(tabbed.updateTabTitle("docs", "Documentation")).toBe(true)
            expect(tabbed.updateTabSubtitle("docs", "Updated Reference")).toBe(true)
            expect(tabbed.updateTabBadge("docs", "5")).toBe(true)
            val updatedDocsSpec = tabbed.tabs.first { it.tabId == "docs" }
            expect(updatedDocsSpec.title).toEqual("Documentation")
            expect(updatedDocsSpec.subtitle).toEqual("Updated Reference")
            expect(updatedDocsSpec.badgeText).toEqual("5")

            expect(tabbed.moveTab(0, 1)).toBe(true)
            expect(tabbed.tabs.map { it.tabId }).toEqual(listOf("docs", "home", "pinned-settings"))

            // Pinned tab cannot be closed without forceClosePinned = true
            expect(tabbed.closeTab("pinned-settings", forceClosePinned = false)).toBe(false)
            expect(tabbed.tabCount).toEqual(3)

            // Close active tab ("home") and verify neighbor selection and fragment destruction
            expect(tabbed.closeTab("home")).toBe(true)
            expect(tabbed.tabCount).toEqual(2)
            expect(homeFragment.state).toEqual(FragmentState.DESTROYED)
            expect(tabbed.activeTabId).toBeNotNull()

            // Force-close pinned tab
            expect(tabbed.closeTab("pinned-settings", forceClosePinned = true)).toBe(true)
            expect(tabbed.tabCount).toEqual(1)
            expect(tabbed.activeTabId).toEqual("docs")

            // Last remaining tab cannot be closed when allowCloseLastTab = false
            expect(tabbed.closeTab("docs")).toBe(false)
            expect(tabbed.tabCount).toEqual(1)

            // Verify requestNewTab callback
            tabbed.onNewTabRequested = {
                TabItemSpec(
                    tabId = "new-tab",
                    title = "New Tab",
                    fragmentFactory = { SampleTabFragment("New Tab") }
                )
            }
            val createdSpec = tabbed.requestNewTab()
            expect(createdSpec).toBeNotNull(); if (createdSpec == null) throw AssertionError("Expected createdSpec to be non-null")
            expect(tabbed.activeTabId).toEqual("new-tab")
            expect(tabbed.tabCount).toEqual(2)
        } finally {
            tabbed.dispose()
        }

    }


    it("tabbedFragmentAdaptiveChromeModesAndMobileOverviewSwitcher") {

        val tabbed = TabbedFragment(
            config = TabbedFragmentConfig(
                chromeMode = TabbedChromeMode.AUTO,
                mobileBreakpointWidthPx = 720
            )
        )
        try {
            tabbed.openTab("tab-1", "First Tab") { SampleTabFragment("First") }
            tabbed.openTab("tab-2", "Second Tab") { SampleTabFragment("Second") }

            // Desktop width (>= 720px)
            tabbed.updateViewportSize(1280, 800)
            expect(tabbed.resolvedChromeMode).toEqual(TabbedChromeMode.DESKTOP_BROWSER_TABS)
            expect(tabbed.desktopTabStripContainer.isVisible).toBe(true)
            expect(tabbed.mobileHeaderBarContainer.isVisible).toBe(false)

            // Mobile width (< 720px)
            tabbed.updateViewportSize(480, 800)
            expect(tabbed.resolvedChromeMode).toEqual(TabbedChromeMode.MOBILE_SWITCHER_PILL)
            expect(tabbed.desktopTabStripContainer.isVisible).toBe(false)
            expect(tabbed.mobileHeaderBarContainer.isVisible).toBe(true)
            expect(tabbed.mobileTabSwitcherPillButton.text).toEqual("2")
            expect(tabbed.mobileActiveTabTitleLabel.text).toEqual("First Tab")

            // Open mobile tab overview grid
            expect(tabbed.isMobileTabOverviewOpen).toBe(false)
            tabbed.toggleMobileTabOverview()
            expect(tabbed.isMobileTabOverviewOpen).toBe(true)
            expect(tabbed.mobileTabOverviewContainer.isVisible).toBe(true)
            expect(tabbed.stageContainer.isVisible).toBe(false)

            // Back press closes the mobile tab overview first
            expect(tabbed.onBackPressed()).toBe(true)
            expect(tabbed.isMobileTabOverviewOpen).toBe(false)
            expect(tabbed.mobileTabOverviewContainer.isVisible).toBe(false)
            expect(tabbed.stageContainer.isVisible).toBe(true)

            // Selecting a tab while mobile overview is open switches tabs and closes overview
            tabbed.openMobileTabOverview()
            expect(tabbed.isMobileTabOverviewOpen).toBe(true)
            expect(tabbed.selectTab("tab-2")).toBe(true)
            expect(tabbed.isMobileTabOverviewOpen).toBe(false)
            expect(tabbed.mobileActiveTabTitleLabel.text).toEqual("Second Tab")

            // Explicit chromeModeOverride overrides viewport width
            tabbed.chromeModeOverride = TabbedChromeMode.DESKTOP_BROWSER_TABS
            expect(tabbed.resolvedChromeMode).toEqual(TabbedChromeMode.DESKTOP_BROWSER_TABS)
            expect(tabbed.desktopTabStripContainer.isVisible).toBe(true)
        } finally {
            tabbed.dispose()
        }

    }


    it("tabbedFragmentPersistsAndRestoresActiveTabViaPreferenceStore") {

        val persistKey = "test.tabbed.last_active_tab"
        val firstHost = TabbedFragment(
            config = TabbedFragmentConfig(persistLastActiveTabKey = persistKey)
        )
        try {
            firstHost.getPreferenceStore().remove(persistKey)
            firstHost.openTab("alpha", "Alpha") { SampleTabFragment("Alpha") }
            firstHost.openTab("beta", "Beta") { SampleTabFragment("Beta") }
            firstHost.openTab("gamma", "Gamma") { SampleTabFragment("Gamma") }

            expect(firstHost.selectTab("gamma")).toBe(true)
            expect(firstHost.getPreferenceStore().getString(persistKey)).toEqual("gamma")
        } finally {
            firstHost.dispose()
        }

        val restoredHost = TabbedFragment(
            config = TabbedFragmentConfig(persistLastActiveTabKey = persistKey)
        )
        try {
            restoredHost.openTab("alpha", "Alpha") { SampleTabFragment("Alpha") }
            restoredHost.openTab("beta", "Beta") { SampleTabFragment("Beta") }
            restoredHost.openTab("gamma", "Gamma") { SampleTabFragment("Gamma") }

            expect(restoredHost.activeTabId).toEqual("gamma")
            expect(restoredHost.activeFragment?.pageTitle).toEqual("Gamma")
        } finally {
            restoredHost.getPreferenceStore().remove(persistKey)
            restoredHost.dispose()
        }

    }
}
