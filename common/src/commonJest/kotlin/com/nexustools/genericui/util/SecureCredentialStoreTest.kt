package com.nexustools.genericui.util

import com.nexustools.genericui.component.layout.LayoutFactory
import com.nexustools.genericui.core.GenericUI
import com.nexustools.genericui.core.NativeFactory
import com.nexustools.genericui.enums.system.BackendTarget
import com.nexustools.genericui.exception.GenericUiException
import com.nexustools.genericui.exception.UnsupportedBackendCapabilityException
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
import com.nexustools.genericui.nativeimpl.system.PermissionManagerNativeImpl
import com.nexustools.genericui.nativeimpl.system.SecureCredentialStoreNativeImpl
import com.nexustools.genericui.nativeimpl.system.SystemTrayNativeImpl
import com.nexustools.genericui.nativeimpl.tabs.TabContainerNativeImpl
import com.nexustools.genericui.nativeimpl.tabs.TabNativeImpl
import com.nexustools.genericui.nativeimpl.typography.MarkdownViewNativeImpl
import com.nexustools.genericui.nativeimpl.typography.TextNativeImpl
import com.nexustools.knode.jest.dsl.JestSuite
import com.nexustools.knode.jest.dsl.JestSuiteNode
import com.nexustools.knode.jest.dsl.jestSuite

private class UnsupportedCredFactory(
    override val backendTarget: BackendTarget = BackendTarget.Swing,
    override val supportsSecureCredentialStore: Boolean = false
) : NativeFactory {
    private fun unsupported(op: String): Nothing =
        throw UnsupportedBackendCapabilityException(op, backendName)

    override fun createApplication(): ApplicationNativeImpl<*> = unsupported("createApplication")
    override fun createWindow(): WindowNativeImpl<*> = unsupported("createWindow")
    override fun createMenuBar(): MenuBarNativeImpl<*> = unsupported("createMenuBar")
    override fun createMenu(): MenuNativeImpl<*> = unsupported("createMenu")
    override fun createMenuItem(checkable: Boolean, radio: Boolean): MenuItemNativeImpl<*> = unsupported("createMenuItem")
    override fun createContextMenu(): ContextMenuNativeImpl<*> = unsupported("createContextMenu")
    override fun createDockWorkspace(): DockWorkspaceNativeImpl<*> = unsupported("createDockWorkspace")
    override fun createDockArea(): DockAreaNativeImpl<*> = unsupported("createDockArea")
    override fun createDockGroup(): DockGroupNativeImpl<*> = unsupported("createDockGroup")
    override fun createDockPanel(): DockPanelNativeImpl<*> = unsupported("createDockPanel")
    override fun createDockWindow(): DockWindowNativeImpl<*> = unsupported("createDockWindow")
    override fun createToolPalette(): ToolPaletteNativeImpl<*> = unsupported("createToolPalette")
    override fun createContainer(classPrefix: String): ContainerNativeImpl<*> = unsupported("createContainer")
    override fun createStyledContainer(classPrefix: String, tagName: String): StyledContainerNativeImpl<*> = unsupported("createStyledContainer")
    override fun createBookContainer(): BookContainerNativeImpl<*> = unsupported("createBookContainer")
    override fun createScrollView(): ScrollViewNativeImpl<*> = unsupported("createScrollView")
    override fun createDivider(): DividerNativeImpl<*> = unsupported("createDivider")
    override fun createText(tagName: String, classPrefix: String): TextNativeImpl<*> = unsupported("createText")
    override fun createMarkdownView(): MarkdownViewNativeImpl<*> = unsupported("createMarkdownView")
    override fun createImage(): ImageNativeImpl<*> = unsupported("createImage")
    override fun createTable(): TableNativeImpl<*> = unsupported("createTable")
    override fun createButton(classPrefix: String): ButtonNativeImpl<*> = unsupported("createButton")
    override fun createStyledButton(classPrefix: String): StyledButtonNativeImpl<*> = unsupported("createStyledButton")
    override fun createDropdown(): DropdownNativeImpl<*> = unsupported("createDropdown")
    override fun createTextInput(multiline: Boolean): TextInputNativeImpl<*> = unsupported("createTextInput")
    override fun createStyledTextInput(multiline: Boolean, classPrefix: String): StyledTextInputNativeImpl<*> = unsupported("createStyledTextInput")
    override fun createSelect(editable: Boolean): SelectNativeImpl<*> = unsupported("createSelect")
    override fun createCheckbox(switchStyle: Boolean, radioStyle: Boolean): CheckboxNativeImpl<*> = unsupported("createCheckbox")
    override fun createRangeSlider(): RangeSliderNativeImpl<*> = unsupported("createRangeSlider")
    override fun createTab(closable: Boolean): TabNativeImpl<*> = unsupported("createTab")
    override fun createTabContainer(): TabContainerNativeImpl<*> = unsupported("createTabContainer")
    override fun createNavbar(): NavbarNativeImpl<*> = unsupported("createNavbar")
    override fun createBottomNavigationBar(): BottomNavigationBarNativeImpl<*> = unsupported("createBottomNavigationBar")
    override fun createProgressBar(): ProgressBarNativeImpl<*> = unsupported("createProgressBar")
    override fun createSpinner(): SpinnerNativeImpl<*> = unsupported("createSpinner")
    override fun createPopover(): PopoverNativeImpl<*> = unsupported("createPopover")
    override fun createDialogWindow(): DialogWindowNativeImpl<*> = unsupported("createDialogWindow")
    override fun createFileBrowserDialog(): FileBrowserDialogNativeImpl = unsupported("createFileBrowserDialog")
    override fun createStandardDialogs(): StandardDialogsNativeImpl = unsupported("createStandardDialogs")
    override fun createLazyList(): LazyListNativeImpl<*> = unsupported("createLazyList")
    override fun createLazyGrid(): LazyGridNativeImpl<*> = unsupported("createLazyGrid")
    override fun createTreeView(): TreeViewNativeImpl<*> = unsupported("createTreeView")
    override fun createPermissionManager(): PermissionManagerNativeImpl = unsupported("createPermissionManager")
    override fun createSystemTray(): SystemTrayNativeImpl = unsupported("createSystemTray")
    override fun createNetworkMonitor(): NetworkMonitorNativeImpl = unsupported("createNetworkMonitor")
}

private class InMemoryCredNativeImpl(
    override val serviceName: String,
    private val backing: MutableMap<String, String>
) : SecureCredentialStoreNativeImpl {
    override var isDisposed: Boolean = false
        private set

    override suspend fun get(account: String): String? = backing[account]

    override suspend fun set(account: String, secret: String) {
        backing[account] = secret
    }

    override suspend fun delete(account: String): Boolean = backing.remove(account) != null

    override fun dispose() {
        isDisposed = true
    }
}

private class SupportedCredFactory : NativeFactory by UnsupportedCredFactory(
    backendTarget = BackendTarget.Windows,
    supportsSecureCredentialStore = true
) {
    private val stores = LinkedHashMap<String, MutableMap<String, String>>()
    var lastCreatedImpl: InMemoryCredNativeImpl? = null

    override val supportsSecureCredentialStore: Boolean = true

    override fun createSecureCredentialStore(serviceName: String): SecureCredentialStoreNativeImpl {
        val map = stores.getOrPut(serviceName) { LinkedHashMap() }
        return InMemoryCredNativeImpl(serviceName, map).also { lastCreatedImpl = it }
    }
}

@JestSuite
val secureCredentialStoreSuite: JestSuiteNode = jestSuite("SecureCredentialStoreTest") {
    var savedFactory: NativeFactory? = null

    beforeEach {
        savedFactory = GenericUI.activeFactory
        GenericUI.activeFactory = null
    }

    afterEach {
        GenericUI.activeFactory = savedFactory
    }

    it("rejects blank serviceName and blank account") {
        var serviceFailed = false
        try {
            SecureCredentialStore("   ")
        } catch (_: IllegalArgumentException) {
            serviceFailed = true
        }
        expect(serviceFailed).toBe(true)

        val store = SecureCredentialStore("valid-service", factory = SupportedCredFactory())
        var accountFailed = false
        try {
            store.get("  ")
        } catch (_: IllegalArgumentException) {
            accountFailed = true
        }
        expect(accountFailed).toBe(true)
        store.dispose()
    }

    it("reports unavailable and throws UnsupportedBackendCapabilityException when uninitialized or unsupported") {
        val uninitStore = SecureCredentialStore("ai-keys")
        expect(uninitStore.isAvailable).toBe(false)

        var uninitGetThrew = false
        try {
            uninitStore.get("openai")
        } catch (_: UnsupportedBackendCapabilityException) {
            uninitGetThrew = true
        }
        expect(uninitGetThrew).toBe(true)

        val unsupportedDefault = SecureCredentialStore("ai-keys", factory = UnsupportedCredFactory())
        expect(unsupportedDefault.isAvailable).toBe(false)

        var setThrew = false
        try {
            unsupportedDefault.set("openai", "sk-test")
        } catch (_: UnsupportedBackendCapabilityException) {
            setThrew = true
        }
        expect(setThrew).toBe(true)

        val flagOnlyFactory = UnsupportedCredFactory(supportsSecureCredentialStore = true)
        val flagOnlyStore = SecureCredentialStore("ai-keys", factory = flagOnlyFactory)
        expect(flagOnlyStore.isAvailable).toBe(false)

        var deleteThrew = false
        try {
            flagOnlyStore.delete("openai")
        } catch (_: UnsupportedBackendCapabilityException) {
            deleteThrew = true
        }
        expect(deleteThrew).toBe(true)
    }

    it("supports dynamic factory upgrade, full CRUD round-trip, and disposal") {
        val store = SecureCredentialStore("com.example.aichat")
        expect(store.isAvailable).toBe(false)

        val factory = SupportedCredFactory()
        GenericUI.activeFactory = factory
        expect(store.isAvailable).toBe(true)

        expect(store.get("anthropic")).toBeNull()
        expect(store.delete("anthropic")).toBe(false)

        store.set("anthropic", "sk-ant-first")
        expect(store.get("anthropic")).toBe("sk-ant-first")

        store.set("anthropic", "sk-ant-rotated")
        expect(store.get("anthropic")).toBe("sk-ant-rotated")

        expect(store.delete("anthropic")).toBe(true)
        expect(store.get("anthropic")).toBeNull()
        expect(store.delete("anthropic")).toBe(false)

        store.dispose()
        expect(store.isDisposed).toBe(true)
        expect(store.isAvailable).toBe(false)
        expect(factory.lastCreatedImpl?.isDisposed).toBe(true)

        var postDisposeThrew = false
        try {
            store.get("anthropic")
        } catch (_: GenericUiException) {
            postDisposeThrew = true
        }
        expect(postDisposeThrew).toBe(true)
    }
}
