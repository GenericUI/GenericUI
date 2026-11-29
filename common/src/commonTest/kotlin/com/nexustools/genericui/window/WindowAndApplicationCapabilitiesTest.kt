package com.nexustools.genericui.window

import com.nexustools.genericui.component.action.Button
import com.nexustools.genericui.component.dialog.DialogWindow
import com.nexustools.genericui.component.dock.DockPanel
import com.nexustools.genericui.component.dock.PanelWindow
import com.nexustools.genericui.component.fragment.AppFragment
import com.nexustools.genericui.component.fragment.Fragment
import com.nexustools.genericui.component.fragment.FragmentBundle
import com.nexustools.genericui.component.fragment.FragmentRegistry
import com.nexustools.genericui.component.fragment.IFragment
import com.nexustools.genericui.component.fragment.MainAppFragment
import com.nexustools.genericui.component.layout.LayoutBackendTarget
import com.nexustools.genericui.component.layout.styled.StyledContainer
import com.nexustools.genericui.component.shell.FragmentApplication
import com.nexustools.genericui.component.shell.IApplication
import com.nexustools.genericui.component.shell.MdiContainer
import com.nexustools.genericui.component.shell.MdiWindow
import com.nexustools.genericui.component.shell.Window
import com.nexustools.genericui.core.GenericUI
import com.nexustools.genericui.core.NativeFactory
import com.nexustools.genericui.enums.dock.DockPosition
import com.nexustools.genericui.enums.system.AppTarget
import com.nexustools.genericui.enums.system.BackendTarget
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
import com.nexustools.genericui.style.color.RgbaColor
import com.nexustools.genericui.style.css.CssFilter
import com.nexustools.genericui.style.css.CssLength
import com.nexustools.genericui.style.css.StyledVisualSpec
import com.nexustools.genericui.style.policy.AestheticStylePolicy
import com.nexustools.knode.jest.dsl.JestSuite
import com.nexustools.knode.jest.dsl.JestSuiteNode
import com.nexustools.knode.jest.dsl.jestSuite

/**
 * Unit tests for [TitleCapabilities], [IWindow], [IApplication], [IFragment],
 * [BackendTarget], [AppTarget], [LayoutBackendTarget], [AestheticStylePolicy],
 * [StyledVisualSpec], [AppFragment], [MainAppFragment], [FragmentBundle]
 * CLI argument helpers, and single-placement [TitleBar] `mountedInTitleBar` marking.
 */

@MainAppFragment(targets = [AppTarget.COMMON], label = "Home", route = "home")
    
private class SampleMainFragment : Fragment() {
    var createdBundle: FragmentBundle? = null
    override fun onCreate(savedState: FragmentBundle?) {
        super.onCreate(savedState)
        createdBundle = savedState
    }
}
@AppFragment(targets = [AppTarget.DESKTOP_COMMON, AppTarget.WEB], label = "Inspector", route = "inspector")
    
private class SampleDetailFragment : Fragment()
private class MinimalCapabilitiesNativeFactory : NativeFactory {
    private fun unsupported(): Nothing = throw UnsupportedOperationException("Unused in test")
    override val backendTarget: BackendTarget = BackendTarget.Swing
    override fun createApplication(): ApplicationNativeImpl<*> = unsupported()
    override fun createWindow(): WindowNativeImpl<*> = unsupported()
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
    override fun createContainer(classPrefix: String): ContainerNativeImpl<*> = unsupported()
    override fun createStyledContainer(classPrefix: String, tagName: String): StyledContainerNativeImpl<*> = unsupported()
    override fun createStyledComponent(
        classPrefix: String,
        tagName: String
    ): com.nexustools.genericui.nativeimpl.surface.StyledComponentNativeImpl<*> = unsupported()
    override fun createBookContainer(): BookContainerNativeImpl<*> = unsupported()
    override fun createScrollView(): ScrollViewNativeImpl<*> = unsupported()
    override fun createDivider(): DividerNativeImpl<*> = unsupported()
    override fun createText(tagName: String, classPrefix: String): TextNativeImpl<*> = unsupported()
    override fun createMarkdownView(): MarkdownViewNativeImpl<*> = unsupported()
    override fun createImage(): ImageNativeImpl<*> = unsupported()
    override fun createTable(): TableNativeImpl<*> = unsupported()
    override fun createButton(classPrefix: String): ButtonNativeImpl<*> = unsupported()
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
val windowAndApplicationCapabilitiesSuite: JestSuiteNode = jestSuite("WindowAndApplicationCapabilitiesTest") {

    it("testBackendTargetGroupPredicatesAndLookup") {

        expect(BackendTarget.entries.size).toEqual(10)

        expect(BackendTarget.Windows.isSystem).toBe(true)
        expect(BackendTarget.Windows.isDesktop).toBe(true)
        expect(BackendTarget.Windows.isNativeDesktop).toBe(true)
        expect(BackendTarget.Windows.isLinux).toBe(false)
        expect(BackendTarget.Windows.isMobile).toBe(false)
        expect(BackendTarget.Windows.isIosFamily).toBe(false)
        expect(BackendTarget.Windows.isBrowser).toBe(false)

        expect(BackendTarget.Gtk.isLinux).toBe(true)
        expect(BackendTarget.Kde.isLinux).toBe(true)
        expect(BackendTarget.Swing.isDesktop).toBe(true)
        expect(BackendTarget.Swing.isNativeDesktop).toBe(false)
        expect(BackendTarget.Swing.isJvm).toBe(true)

        expect(BackendTarget.Android.isMobile).toBe(true)
        expect(BackendTarget.Android.isTouchPrimary).toBe(true)
        expect(BackendTarget.Android.isJvm).toBe(true)
        expect(BackendTarget.Android.isIosFamily).toBe(false)

        expect(BackendTarget.IOS.isMobile).toBe(true)
        expect(BackendTarget.IOS.isApple).toBe(true)
        expect(BackendTarget.IOS.isIosFamily).toBe(true)
        expect(BackendTarget.MacOS.isApple).toBe(true)
        expect(BackendTarget.MacOS.isIosFamily).toBe(false)

        expect(BackendTarget.IPadOS.isSystem).toBe(true)
        expect(BackendTarget.IPadOS.isMobile).toBe(true)
        expect(BackendTarget.IPadOS.isApple).toBe(true)
        expect(BackendTarget.IPadOS.isIosFamily).toBe(true)
        expect(BackendTarget.IPadOS.isUnix).toBe(true)
        expect(BackendTarget.IPadOS.isPosix).toBe(true)
        expect(BackendTarget.IPadOS.isNative).toBe(true)
        expect(BackendTarget.IPadOS.isTouchPrimary).toBe(true)
        expect(BackendTarget.IPadOS.isDesktop).toBe(false)
        expect(BackendTarget.IPadOS.isNativeDesktop).toBe(false)
        expect(BackendTarget.IPadOS.isLinux).toBe(false)
        expect(BackendTarget.IPadOS.isJvm).toBe(false)
        expect(BackendTarget.IPadOS.isBrowser).toBe(false)

        expect(BackendTarget.Web.isSystem).toBe(false)
        expect(BackendTarget.Web.isBrowser).toBe(true)

        expect(BackendTarget.Windows.id).toEqual("windows")
        expect(BackendTarget.MacOS.id).toEqual("macos")
        expect(BackendTarget.Gtk.id).toEqual("gtk")
        expect(BackendTarget.Kde.id).toEqual("kde")
        expect(BackendTarget.Swing.id).toEqual("swing")
        expect(BackendTarget.Android.id).toEqual("android")
        expect(BackendTarget.IOS.id).toEqual("ios")
        expect(BackendTarget.IPadOS.id).toEqual("ipados")
        expect(BackendTarget.Web.id).toEqual("web")

        expect(BackendTarget.fromId("kde")).toEqual(BackendTarget.Kde)
        expect(BackendTarget.fromId("ipados")).toEqual(BackendTarget.IPadOS)
        expect(BackendTarget.fromId("  IPadOS ")).toEqual(BackendTarget.IPadOS)
        expect(BackendTarget.fromId("ios")).toEqual(BackendTarget.IOS)
        expect(BackendTarget.fromId("macos")).toEqual(BackendTarget.MacOS)
        expect(BackendTarget.fromId("qt")).toBeNull()
        expect(BackendTarget.fromId("unknown-target")).toBeNull()
        expect(BackendTarget.fromId(null)).toBeNull()

    }


    it("testAppTargetSpecificityChainAndMatching") {

        expect(AppTarget.COMMON.specificityRank).toEqual(0)
        expect(AppTarget.SYSTEM_COMMON.specificityRank).toEqual(1)
        expect(AppTarget.APPLE_COMMON.specificityRank).toEqual(2)
        expect(AppTarget.JVM_COMMON.specificityRank).toEqual(2)
        expect(AppTarget.DESKTOP_COMMON.specificityRank).toEqual(3)
        expect(AppTarget.MOBILE_COMMON.specificityRank).toEqual(3)
        expect(AppTarget.NATIVE_DESKTOP_COMMON.specificityRank).toEqual(4)
        expect(AppTarget.LINUX_COMMON.specificityRank).toEqual(5)
        expect(AppTarget.IOS_COMMON.specificityRank).toEqual(5)
        expect(AppTarget.IPADOS.specificityRank).toEqual(6)

        expect(AppTarget.fromBackendTarget(BackendTarget.Kde)).toEqual(AppTarget.KDE)
        expect(AppTarget.fromBackendTarget(BackendTarget.IPadOS)).toEqual(AppTarget.IPADOS)

        expect(AppTarget.specificityChainFor(BackendTarget.Kde)).toEqual(listOf(
                AppTarget.KDE,
                AppTarget.LINUX_COMMON,
                AppTarget.NATIVE_DESKTOP_COMMON,
                AppTarget.DESKTOP_COMMON,
                AppTarget.SYSTEM_COMMON,
                AppTarget.COMMON
            ))
        expect(AppTarget.specificityChainFor(BackendTarget.Gtk)).toEqual(listOf(
                AppTarget.GTK,
                AppTarget.LINUX_COMMON,
                AppTarget.NATIVE_DESKTOP_COMMON,
                AppTarget.DESKTOP_COMMON,
                AppTarget.SYSTEM_COMMON,
                AppTarget.COMMON
            ))
        expect(AppTarget.specificityChainFor(BackendTarget.MacOS)).toEqual(listOf(
                AppTarget.MACOS,
                AppTarget.NATIVE_DESKTOP_COMMON,
                AppTarget.DESKTOP_COMMON,
                AppTarget.APPLE_COMMON,
                AppTarget.SYSTEM_COMMON,
                AppTarget.COMMON
            ))
        expect(AppTarget.specificityChainFor(BackendTarget.Swing)).toEqual(listOf(
                AppTarget.SWING,
                AppTarget.DESKTOP_COMMON,
                AppTarget.JVM_COMMON,
                AppTarget.SYSTEM_COMMON,
                AppTarget.COMMON
            ))
        expect(AppTarget.specificityChainFor(BackendTarget.Curses)).toEqual(listOf(
                AppTarget.CURSES,
                AppTarget.SYSTEM_COMMON,
                AppTarget.COMMON
            ))
        expect(AppTarget.specificityChainFor(BackendTarget.Android)).toEqual(listOf(
                AppTarget.ANDROID,
                AppTarget.MOBILE_COMMON,
                AppTarget.JVM_COMMON,
                AppTarget.SYSTEM_COMMON,
                AppTarget.COMMON
            ))
        expect(AppTarget.specificityChainFor(BackendTarget.IOS)).toEqual(listOf(
                AppTarget.IOS,
                AppTarget.IOS_COMMON,
                AppTarget.MOBILE_COMMON,
                AppTarget.APPLE_COMMON,
                AppTarget.SYSTEM_COMMON,
                AppTarget.COMMON
            ))
        expect(AppTarget.specificityChainFor(BackendTarget.IPadOS)).toEqual(listOf(
                AppTarget.IPADOS,
                AppTarget.IOS_COMMON,
                AppTarget.MOBILE_COMMON,
                AppTarget.APPLE_COMMON,
                AppTarget.SYSTEM_COMMON,
                AppTarget.COMMON
            ))
        expect(AppTarget.specificityChainFor(BackendTarget.Web)).toEqual(listOf(AppTarget.WEB, AppTarget.COMMON))

        for (backend in BackendTarget.entries) {
            val chain = AppTarget.specificityChainFor(backend)
            val ranks = chain.map { it.specificityRank }
            expect(ranks).toEqual(ranks.distinct())
            for (i in 0 until ranks.lastIndex) {
                expect(ranks[i] > ranks[i + 1]).toBe(true)
            }
            val matching = AppTarget.entries.filter { it.matches(backend) }.toSet()
            expect(matching).toEqual(chain.toSet())
        }

        val desktopAndCommon = arrayOf(AppTarget.COMMON, AppTarget.DESKTOP_COMMON)
        expect(AppTarget.resolveHighestSpecificityRank(desktopAndCommon, BackendTarget.Windows)).toEqual(3)
        expect(AppTarget.resolveHighestSpecificityRank(desktopAndCommon, BackendTarget.Android)).toEqual(0)
        expect(AppTarget.resolveHighestSpecificityRank(arrayOf(AppTarget.WINDOWS), BackendTarget.Windows)).toEqual(6)
        expect(AppTarget.resolveHighestSpecificityRank(arrayOf(AppTarget.IPADOS, AppTarget.IOS_COMMON), BackendTarget.IPadOS)).toEqual(6)
        expect(AppTarget.resolveHighestSpecificityRank(arrayOf(AppTarget.IPADOS, AppTarget.IOS_COMMON), BackendTarget.IOS)).toEqual(5)
        expect(AppTarget.resolveHighestSpecificityRank(arrayOf(AppTarget.APPLE_COMMON, AppTarget.COMMON), BackendTarget.IPadOS)).toEqual(2)
        expect(AppTarget.resolveHighestSpecificityRank(arrayOf(AppTarget.JVM_COMMON, AppTarget.COMMON), BackendTarget.Swing)).toEqual(2)
        expect(AppTarget.resolveHighestSpecificityRank(arrayOf(AppTarget.WINDOWS), BackendTarget.Web)).toBeNull()

    }


    it("testLayoutBackendTargetAndPolicyAndStyledVisualSpecForIPadOS") {

        expect(LayoutBackendTarget.entries.size).toEqual(10)
        expect(LayoutBackendTarget.CURSES.toBackendTarget()).toEqual(BackendTarget.Curses)
        expect(LayoutBackendTarget.fromBackendTarget(BackendTarget.Curses)).toEqual(LayoutBackendTarget.CURSES)
        expect(LayoutBackendTarget.fromId("curses")).toEqual(LayoutBackendTarget.CURSES)
        expect(LayoutBackendTarget.IPADOS.isMobile).toBe(true)
        expect(LayoutBackendTarget.IPADOS.isDesktop).toBe(false)
        expect(LayoutBackendTarget.IPADOS.isWeb).toBe(false)
        expect(LayoutBackendTarget.IPADOS.toBackendTarget()).toEqual(BackendTarget.IPadOS)
        expect(LayoutBackendTarget.fromBackendTarget(BackendTarget.IPadOS)).toEqual(LayoutBackendTarget.IPADOS)
        expect(LayoutBackendTarget.fromId("ipados")).toEqual(LayoutBackendTarget.IPADOS)
        expect(LayoutBackendTarget.KDE.toBackendTarget()).toEqual(BackendTarget.Kde)
        expect(LayoutBackendTarget.fromBackendTarget(BackendTarget.Kde)).toEqual(LayoutBackendTarget.KDE)
        expect(LayoutBackendTarget.fromId("kde")).toEqual(LayoutBackendTarget.KDE)
        expect(LayoutBackendTarget.fromId("qt")).toBeNull()

        val styled = StyledContainer()
        val styledButton = com.nexustools.genericui.component.action.styled.StyledButton("Go")
        val regularButton = Button("Ok")
        for (target in LayoutBackendTarget.entries) {
            expect(AestheticStylePolicy.supportsBackdropFilterBlur(styled, target)).toBe(true)
            expect(AestheticStylePolicy.supportsBackdropFilterBlur(styledButton, target)).toBe(true)
            expect(AestheticStylePolicy.supportsBackdropFilterBlur(regularButton, target)).toBe(false)
        }
        styled.style.backdropFilter = com.nexustools.genericui.style.css.CssFilter.blur(com.nexustools.genericui.style.css.CssLength.px(12f))
        expect(styled.style.backdropFilter?.blur?.resolvePx()).toEqual(12f)
        expect(styled.resolveVisualSpec().backdropBlurPx).toEqual(12f)
        expect(AestheticStylePolicy.supportsBackdropFilterBlur(styled, BackendTarget.IPadOS)).toBe(true)
        expect(AestheticStylePolicy.supportsBackdropFilterBlur(styled, BackendTarget.Windows)).toBe(true)
        expect(AestheticStylePolicy.supportsBackdropFilterBlur(styledButton, BackendTarget.IPadOS)).toBe(true)
        expect(AestheticStylePolicy.supportsBackdropFilterBlur(styledButton, BackendTarget.Windows)).toBe(true)

        styledButton.style.backdropFilter = CssFilter(blur = CssLength.px(10f))
        expect(styledButton.style.backdropFilter?.blur?.resolvePx()).toEqual(10f)
        expect(styledButton.resolveCurrentVisualSpec().backdropBlurPx).toEqual(10f)
        styledButton.style.backdropFilter = null
        expect(styledButton.style.backdropFilter).toBeNull()

        val spec = StyledVisualSpec(
            backgroundColor = RgbaColor(20, 30, 40, 0.8f),
            backdropBlurPx = 12f,
            backdropFilter = CssFilter(blur = CssLength.px(12f))
        )
        val ipadSpec = spec.forBackend(LayoutBackendTarget.IPADOS)
        expect(ipadSpec.backdropBlurPx).toEqual(12f)
        expect(ipadSpec.backdropFilter).toBeNotNull()

        val macSpec = spec.forBackend(LayoutBackendTarget.MACOS)
        expect(macSpec.backdropBlurPx).toEqual(12f)
        expect(macSpec.backdropFilter).toBeNotNull()

        val winSpec = spec.forBackend(LayoutBackendTarget.WINDOWS)
        expect(winSpec.backdropBlurPx).toEqual(12f)
        expect(winSpec.backdropFilter).toBeNotNull()

        val stripped = spec.withoutBackdropFilter()
        expect(stripped.backdropBlurPx).toBeNull()
        expect(stripped.backdropFilter).toBeNull()

    }


    it("testFragmentBundleCommandLineArgsHelpers") {

        val rawArgs = arrayOf("--project", "demo.hacanvas", "--headless")
        val bundle = FragmentBundle.fromCommandLineArgs(rawArgs)

        expect(bundle.hasCommandLineArgs()).toBe(true)
        expect(bundle.getCommandLineArgs()).toEqual(listOf("--project", "demo.hacanvas", "--headless"))
        expect(bundle.getCommandLineArgsArray()).toEqual(rawArgs)

        val emptyBundle = FragmentBundle()
        expect(emptyBundle.hasCommandLineArgs()).toBe(false)
        expect(emptyBundle.getCommandLineArgs().isEmpty()).toBe(true)

    }


    it("testIWindowImplementationsAndSinglePlacementTitleBarMounting") {

        val mainWindow: IWindow = Window("Main App")
        expect(mainWindow.getTitle()).toEqual("Main App")
        expect(mainWindow.titleCapabilities.canEmbedComponentsInTitleBar).toBe(true)

        val actionBtn = Button("Settings")
        expect(actionBtn.mountedInTitleBar).toBe(false)

        val tb = TitleBar()
        tb.addTrailing(actionBtn)
        mainWindow.setTitleBar(tb)
        expect(actionBtn.mountedInTitleBar).toBe(true)

        tb.clearComponents()
        expect(actionBtn.mountedInTitleBar).toBe(false)

        val panelWindow: IWindow = PanelWindow("Floating Tool", ownerWindow = mainWindow as Window)
        expect(panelWindow.titleCapabilities.isToolWindowTitleBar).toBe(true)
        expect(panelWindow.titleCapabilities.supportsMinimizeButton).toBe(false)
        expect(panelWindow.titleCapabilities.supportsMaximizeButton).toBe(false)

        val dialogWindow: IWindow = DialogWindow("Preferences")
        expect(dialogWindow.getTitle()).toEqual("Preferences")
        expect(dialogWindow.titleCapabilities.isEmulated).toBe(true)

        val mdiContainer = MdiContainer()
        val mdiWindow: IWindow = MdiWindow(windowId = "doc-1", title = "Document 1")
        mdiContainer.addWindow(mdiWindow as MdiWindow)
        val mdiBtn = Button("Pin")
        val mdiTb = TitleBar().addTrailing(mdiBtn)
        mdiWindow.setTitleBar(mdiTb)
        expect(mdiBtn.mountedInTitleBar).toBe(true)

        val dockPanel = DockPanel(panelId = "inspector", title = "Inspector", preferredPosition = DockPosition.RIGHT)
        val dockBtn = Button("Gear")
        val dockTb = TitleBar().addTrailing(dockBtn)
        dockPanel.setTitleBar(dockTb)
        expect(dockBtn.mountedInTitleBar).toBe(true)

    }


    it("testIApplicationAndIFragmentLifecycleWithLaunchCoordinator") {

        val prevFactory = GenericUI.activeFactory
        try {
            GenericUI.initialize(MinimalCapabilitiesNativeFactory())
            FragmentRegistry.register(SampleMainFragment::class) { SampleMainFragment() }
            FragmentRegistry.register(SampleDetailFragment::class) { SampleDetailFragment() }

            val cliBundle = FragmentBundle.fromCommandLineArgs(listOf("--mode=test"))
            val mainFrag = SampleMainFragment().apply {
                arguments = cliBundle
            }
            val app = FragmentApplication(initialFragment = mainFrag, title = "TestApp")
            val iApp: IApplication = app
            expect(iApp.mainIWindow.getTitle()).toEqual("TestApp")
            expect(app.currentFragment === mainFrag).toBe(true)
            expect(mainFrag.createdBundle).toBeNotNull()
            expect(mainFrag.createdBundle!!.hasCommandLineArgs()).toBe(true)
            expect(mainFrag.createdBundle!!.getCommandLineArgs()).toEqual(listOf("--mode=test"))

            val detail: SampleDetailFragment = mainFrag.startFragment<SampleDetailFragment>(
                launchArgs = FragmentBundle.of("tab" to "layers"),
                addToBackStack = true
            )
            expect(app.currentFragment === detail).toBe(true)
            expect(detail.arguments?.getString("tab")).toEqual("layers")
            expect(app.canGoBack).toBe(true)

            expect(detail.finishFragment()).toBe(true)
            expect(app.currentFragment === mainFrag).toBe(true)
            app.dispose()
        } finally {
            GenericUI.resetForTests()
            GenericUI.activeFactory = prevFactory
        }

    }
}
