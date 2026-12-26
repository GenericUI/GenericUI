package com.nexustools.genericui.component.shell

import com.nexustools.genericui.component.action.Button
import com.nexustools.genericui.component.layout.Container
import com.nexustools.genericui.core.NativeFactory
import com.nexustools.genericui.core.NativeImpl
import com.nexustools.genericui.enums.system.BackendTarget
import com.nexustools.genericui.enums.window.DisplayCutoutMode
import com.nexustools.genericui.enums.window.WindowState
import com.nexustools.genericui.event.KeyEvent
import com.nexustools.genericui.event.KeyShortcut
import com.nexustools.genericui.event.PointerEvent
import com.nexustools.genericui.event.WheelEvent
import com.nexustools.genericui.geometry.Rect
import com.nexustools.genericui.geometry.Size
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
import com.nexustools.genericui.nativeimpl.system.PermissionManagerNativeImpl
import com.nexustools.genericui.nativeimpl.system.SystemTrayNativeImpl
import com.nexustools.genericui.nativeimpl.tabs.TabContainerNativeImpl
import com.nexustools.genericui.nativeimpl.tabs.TabNativeImpl
import com.nexustools.genericui.nativeimpl.typography.MarkdownViewNativeImpl
import com.nexustools.genericui.nativeimpl.typography.TextNativeImpl
import com.nexustools.genericui.style.css.ComputedStyle
import com.nexustools.genericui.window.TitleBar
import com.nexustools.genericui.window.WindowConfiguration
import com.nexustools.knode.jest.dsl.JestSuite
import com.nexustools.knode.jest.dsl.JestSuiteNode
import com.nexustools.knode.jest.dsl.jestSuite

private open class MenuStubNativeImpl(
    override val componentClassPrefix: String = "stub"
) : NativeImpl<Any> {
    override val nativeWidget: Any = Any()
    override var isDisposed: Boolean = false
    private var cls: String = ""
    private var visible: Boolean = true
    private var enabled: Boolean = true
    private var tooltip: String? = null
    override fun dispose() { isDisposed = true }
    override fun setClass(className: String) { cls = className }
    override fun getClass(): String = cls
    override fun addClass(className: String) {}
    override fun removeClass(className: String) {}
    override fun hasClass(className: String): Boolean = false
    override fun setVisible(visible: Boolean) { this.visible = visible }
    override fun isVisible(): Boolean = visible
    override fun setEnabled(enabled: Boolean) { this.enabled = enabled }
    override fun isEnabled(): Boolean = enabled
    override fun setTooltipText(tooltip: String?) { this.tooltip = tooltip }
    override fun getTooltipText(): String? = tooltip
    override fun getBounds(): Rect = Rect(0, 0, 100, 44)
    override fun applyComputedStyle(style: ComputedStyle) {}
    override fun setOnClick(listener: (() -> Unit)?) {}
    override fun setOnDoubleClick(listener: (() -> Unit)?) {}
    override fun setOnContextMenu(listener: ((PointerEvent) -> Unit)?) {}
    override fun setOnPointerDown(listener: ((PointerEvent) -> Unit)?) {}
    override fun setOnPointerMove(listener: ((PointerEvent) -> Unit)?) {}
    override fun setOnPointerUp(listener: ((PointerEvent) -> Unit)?) {}
    override fun setOnWheel(listener: ((WheelEvent) -> Unit)?) {}
    override fun setOnKeyDown(listener: ((KeyEvent) -> Unit)?) {}
    override fun setOnKeyUp(listener: ((KeyEvent) -> Unit)?) {}
}

private open class MenuFakeContainerNativeImpl(prefix: String) : MenuStubNativeImpl(prefix), ContainerNativeImpl<Any> {
    val children = mutableListOf<NativeImpl<*>>()
    override fun addChildNative(childImpl: NativeImpl<*>, index: Int) {
        children.removeAll { it === childImpl }
        if (index in 0..children.size) children.add(index, childImpl) else children.add(childImpl)
    }
    override fun removeChildNative(childImpl: NativeImpl<*>) { children.removeAll { it === childImpl } }
    override fun clearChildrenNative() { children.clear() }
}

private class FakeMenuNativeImpl : MenuFakeContainerNativeImpl("menu"), MenuNativeImpl<Any> {
    private var label: String = ""
    private var icon: String? = null
    private var inlineSection: Boolean = false
    override fun setLabel(label: String) { this.label = label }
    override fun getLabel(): String = label
    override fun setIcon(icon: String?) { this.icon = icon }
    override fun getIcon(): String? = icon
    override fun setInlineSection(inline: Boolean) { this.inlineSection = inline }
    override fun isInlineSection(): Boolean = inlineSection
}

private class FakeMenuItemNativeImpl : MenuStubNativeImpl("menuitem"), MenuItemNativeImpl<Any> {
    private var label: String = ""
    private var icon: String? = null
    private var shortcut: KeyShortcut? = null
    private var checked: Boolean = false
    override fun setLabel(label: String) { this.label = label }
    override fun getLabel(): String = label
    override fun setIcon(icon: String?) { this.icon = icon }
    override fun getIcon(): String? = icon
    override fun setShortcut(shortcut: KeyShortcut?) { this.shortcut = shortcut }
    override fun getShortcut(): KeyShortcut? = shortcut
    override fun setChecked(checked: Boolean) { this.checked = checked }
    override fun isChecked(): Boolean = checked
}

private class FakeContextMenuNativeImpl : MenuFakeContainerNativeImpl("ctx"), ContextMenuNativeImpl<Any> {
    var showCalls: Int = 0
    var lastX: Int = -1
    var lastY: Int = -1
    var onBeforeShowListener: (() -> Unit)? = null
    override fun showAt(anchor: NativeImpl<*>?, x: Int, y: Int) {
        showCalls++
        lastX = x
        lastY = y
    }
    override fun hide() {}
    override fun setOnBeforeShow(listener: (() -> Unit)?) { onBeforeShowListener = listener }
}

private class FakeMenuButtonNativeImpl : MenuStubNativeImpl("btn"), ButtonNativeImpl<Any> {
    private var text: String = ""
    private var icon: String? = null
    var boundPrimaryContextMenu: ContextMenuNativeImpl<*>? = null
    override fun setText(text: String) { this.text = text }
    override fun getText(): String = text
    override fun setIcon(icon: String?) { this.icon = icon }
    override fun getIcon(): String? = icon
    override fun setPrimaryContextMenu(menuImpl: ContextMenuNativeImpl<*>?) {
        boundPrimaryContextMenu = menuImpl
    }
}

private class FakeMenuWindowNativeImpl : MenuFakeContainerNativeImpl("window"), WindowNativeImpl<Any> {
    override val supportsCustomTitleBar: Boolean = false
    override val supportsEmbeddedMenuBarInTitleBar: Boolean = false
    override val supportsMultiWindow: Boolean = true
    var suppressedMobileMenuBarNavbar: Boolean = false
    private var title: String = "Test"
    private var size: Size = Size(800, 600)
    private var state: WindowState = WindowState.NORMAL
    private var fullscreen: Boolean = false
    override fun setTitle(title: String) { this.title = title }
    override fun getTitle(): String = title
    override fun setWindowSize(size: Size) { this.size = size }
    override fun getWindowSize(): Size = size
    override fun setWindowState(state: WindowState) { this.state = state }
    override fun getWindowState(): WindowState = state
    override fun setFullscreen(fullscreen: Boolean, cutoutMode: DisplayCutoutMode) { this.fullscreen = fullscreen }
    override fun isFullscreen(): Boolean = fullscreen
    override fun applyTitleBarInstructions(titleBar: TitleBar?) {}
    override fun setMenuBarNative(menuBarImpl: MenuBarNativeImpl<*>?) {}
    override fun setSuppressMobileMenuBarNavbar(suppress: Boolean) { suppressedMobileMenuBarNavbar = suppress }
    override fun setNavBarNative(navBarImpl: NativeImpl<*>?) {}
    override fun setBottomNavigationBarNative(bottomNavImpl: NativeImpl<*>?) {}
    override fun showWindow() {}
    override fun closeWindow() {}
    override fun setOnWindowResize(listener: ((WindowConfiguration) -> Unit)?) {}
    override fun setOnWindowFocusChanged(listener: ((Boolean) -> Unit)?) {}
    override fun setOnWindowCloseRequested(listener: (() -> Boolean)?) {}
}

private class FakeMenuShellNativeFactory : NativeFactory {
    val createdWindows = mutableListOf<FakeMenuWindowNativeImpl>()
    val createdButtons = mutableListOf<FakeMenuButtonNativeImpl>()
    val createdContextMenus = mutableListOf<FakeContextMenuNativeImpl>()
    private fun unsupported(): Nothing = throw UnsupportedOperationException("Unused in CompactMenuFlatteningTest")
    override val backendTarget: BackendTarget = BackendTarget.IOS
    override fun createApplication(): ApplicationNativeImpl<*> = unsupported()
    override fun createWindow(): WindowNativeImpl<*> = FakeMenuWindowNativeImpl().also { createdWindows.add(it) }
    override fun createMenuBar(): MenuBarNativeImpl<*> = object : MenuFakeContainerNativeImpl("menubar"), MenuBarNativeImpl<Any> {}
    override fun createMenu(): MenuNativeImpl<*> = FakeMenuNativeImpl()
    override fun createMenuItem(checkable: Boolean, radio: Boolean): MenuItemNativeImpl<*> = FakeMenuItemNativeImpl()
    override fun createContextMenu(): ContextMenuNativeImpl<*> = FakeContextMenuNativeImpl().also { createdContextMenus.add(it) }
    override fun createDockWorkspace(): DockWorkspaceNativeImpl<*> = unsupported()
    override fun createDockArea(): DockAreaNativeImpl<*> = unsupported()
    override fun createDockGroup(): DockGroupNativeImpl<*> = unsupported()
    override fun createDockPanel(): DockPanelNativeImpl<*> = unsupported()
    override fun createDockWindow(): DockWindowNativeImpl<*> = unsupported()
    override fun createToolPalette(): ToolPaletteNativeImpl<*> = unsupported()
    override fun createContainer(classPrefix: String): ContainerNativeImpl<*> = MenuFakeContainerNativeImpl(classPrefix)
    override fun createStyledContainer(classPrefix: String, tagName: String): StyledContainerNativeImpl<*> = unsupported()
    override fun createStyledComponent(classPrefix: String, tagName: String): StyledComponentNativeImpl<*> = unsupported()
    override fun createBookContainer(): BookContainerNativeImpl<*> = unsupported()
    override fun createScrollView(): ScrollViewNativeImpl<*> = unsupported()
    override fun createDivider(): DividerNativeImpl<*> = object : MenuStubNativeImpl("divider"), DividerNativeImpl<Any> {}
    override fun createText(tagName: String, classPrefix: String): TextNativeImpl<*> = unsupported()
    override fun createMarkdownView(): MarkdownViewNativeImpl<*> = unsupported()
    override fun createImage(): ImageNativeImpl<*> = unsupported()
    override fun createTable(): TableNativeImpl<*> = unsupported()
    override fun createButton(classPrefix: String): ButtonNativeImpl<*> = FakeMenuButtonNativeImpl().also { createdButtons.add(it) }
    override fun createStyledButton(classPrefix: String): StyledButtonNativeImpl<*> = unsupported()
    override fun createTextInput(multiline: Boolean): TextInputNativeImpl<*> = unsupported()
    override fun createStyledTextInput(multiline: Boolean, classPrefix: String): StyledTextInputNativeImpl<*> = unsupported()
    override fun createDropdown(): DropdownNativeImpl<*> = unsupported()
    override fun createSelect(editable: Boolean): SelectNativeImpl<*> = unsupported()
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
    override fun createNetworkMonitor(): NetworkMonitorNativeImpl = unsupported()
}

@JestSuite
val compactMenuFlatteningSuite: JestSuiteNode = jestSuite("CompactMenuFlatteningTest") {

    it("MenuBar.toCompactContextMenu omits filtered menus/items, prunes redundant separators, and creates inline sections") {
        val menuBar = MenuBar()

        var newClicks = 0
        var wordWrapState = false
        val fileMenu = Menu("File").apply {
            addSeparator()
            addItem(MenuItem("New").apply {
                id = "menu-new"
                setShortcut(KeyShortcut.ctrlCmd("n"))
                setOnClick { newClicks++ }
            })
            addSeparator()
            addSeparator()
            addItem(MenuItem("Quit").apply {
                omitOnCompactMobile = true
            })
            addSeparator()
        }

        val editMenu = Menu("Edit").apply {
            omitOnCompactMobile = true
            addItem("Undo")
        }

        val hiddenMenu = Menu("Hidden").apply {
            isVisible = false
            addItem("Secret")
        }

        val viewMenu = Menu("View").apply {
            compactGrouping = MenuCompactGrouping.SUBMENU
            addItem(CheckMenuItem("Word Wrap", checked = false) { checked ->
                wordWrapState = checked
            })
            addItem(MenuItem("Invisible").apply { isVisible = false })
            addSubmenu(Menu("Zoom").apply {
                addItem(MenuItem("Zoom In").apply { id = "zoom-in" })
                addItem(MenuItem("Zoom Out").apply { id = "zoom-out" })
            })
        }

        val emptyAfterOmit = Menu("EmptyAfterFilter").apply {
            addItem(MenuItem("OnlyOmitted").apply { compactVisibility = MenuCompactVisibility.OMIT })
        }

        menuBar.addMenu(fileMenu)
        menuBar.addMenu(editMenu)
        menuBar.addMenu(hiddenMenu)
        menuBar.addMenu(viewMenu)
        menuBar.addMenu(emptyAfterOmit)

        val ctx = menuBar.toCompactContextMenu(
            MenuFlattenOptions(
                includeSectionTitles = true,
                flattenNestedSubmenus = true,
                omittedItemLabels = setOf("Zoom Out")
            )
        )

        expect(ctx.children.size).toEqual(2)

        val fileSection = ctx.children[0] as Menu
        expect(fileSection.isInlineSection).toBe(true)
        expect(fileSection.getLabel()).toEqual("File")
        expect(fileSection.children.size).toEqual(1)
        val newProxy = fileSection.children[0] as MenuItem
        expect(newProxy.getLabel()).toEqual("New")
        expect(newProxy.getShortcut()?.key).toEqual("n")
        newProxy.triggerClick()
        expect(newClicks).toEqual(1)

        val viewSection = ctx.children[1] as Menu
        expect(viewSection.isInlineSection).toBe(false)
        expect(viewSection.getLabel()).toEqual("View")
        // Word Wrap + Separator + Zoom In (Zoom Out omitted, trailing separator pruned)
        expect(viewSection.children.size).toEqual(3)
        val wrapProxy = viewSection.children[0] as CheckMenuItem
        expect(wrapProxy.isChecked()).toBe(false)
        wrapProxy.triggerClick()
        expect(wordWrapState).toBe(true)
        expect(wrapProxy.isChecked()).toBe(true)
        expect(viewSection.children[1] is MenuSeparator).toBe(true)
        expect((viewSection.children[2] as MenuItem).getLabel()).toEqual("Zoom In")
    }

    it("Menu.appendFlattenedTo preserves nested submenus when flattenNestedSubmenus is false and prunes empty submenus") {
        val toolsMenu = Menu("Tools").apply {
            addItem("Format")
            addSubmenu(Menu("EmptySub").apply {
                addItem(MenuItem("Hidden").apply { omitOnCompactMobile = true })
            })
            addSubmenu(Menu("Inspect").apply {
                addItem("DOM Tree")
            })
        }

        val target = ContextMenu()
        toolsMenu.appendFlattenedTo(
            target = target,
            options = MenuFlattenOptions(includeSectionTitles = false, flattenNestedSubmenus = false)
        )

        expect(target.children.size).toEqual(1)
        val section = target.children[0] as Menu
        expect(section.isInlineSection).toBe(true)
        expect(section.getLabel()).toEqual("")
        expect(section.children.size).toEqual(2)
        expect((section.children[0] as MenuItem).getLabel()).toEqual("Format")
        val inspectSub = section.children[1] as Menu
        expect(inspectSub.isInlineSection).toBe(false)
        expect(inspectSub.getLabel()).toEqual("Inspect")
        expect(inspectSub.children.size).toEqual(1)
    }

    it("Button.primaryContextMenu, ContextMenu.onBeforeShow, and Window.suppressMobileMenuBarNavbar sync to native") {
        val factory = FakeMenuShellNativeFactory()
        val window = Window("Primary Menu Test")
        window.suppressMobileMenuBarNavbar = true

        var beforeShowCalls = 0
        val contextMenu = ContextMenu().apply {
            onBeforeShow = {
                beforeShowCalls++
                clearChildren()
                addItem("Dynamic Item $beforeShowCalls")
            }
        }
        val button = Button("Options").apply {
            primaryContextMenu = contextMenu
        }
        val container = Container().apply {
            addChild(button)
        }
        window.setContent(container)
        window.show(factory)

        val winImpl = factory.createdWindows.single()
        expect(winImpl.suppressedMobileMenuBarNavbar).toBe(true)
        window.suppressMobileMenuBarNavbar = false
        expect(winImpl.suppressedMobileMenuBarNavbar).toBe(false)

        val btnImpl = factory.createdButtons.single()
        expect(btnImpl.boundPrimaryContextMenu).toBeNotNull()
        val ctxImpl = factory.createdContextMenus.single()
        expect(ctxImpl.onBeforeShowListener).toBeNotNull()

        button.triggerClick()
        expect(beforeShowCalls).toEqual(1)
        expect(ctxImpl.showCalls).toEqual(1)
        expect(ctxImpl.lastY).toEqual(44)
        expect((contextMenu.children.single() as MenuItem).getLabel()).toEqual("Dynamic Item 1")

        window.dispose()
    }
}
