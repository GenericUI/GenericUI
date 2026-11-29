package com.nexustools.genericui.curses.core

import com.nexustools.genericui.core.AbstractComponent
import com.nexustools.genericui.core.NativeImpl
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
import com.nexustools.genericui.nativeimpl.tabs.TabContainerNativeImpl
import com.nexustools.genericui.nativeimpl.tabs.TabNativeImpl
import com.nexustools.genericui.nativeimpl.typography.MarkdownViewNativeImpl
import com.nexustools.genericui.nativeimpl.typography.TextNativeImpl

/**
 * Central widget implementation registration hooks allowing `:curses` `impl` widgets and extensions
 * to bind cleanly into [CursesNativeFactory] without circular compile coupling between `core` and `impl`.
 */
object CursesNativeImplHooks {

    var ensureInstalled: (() -> Unit)? = null

    var createApplication: ((onTriggerRelayout: () -> Unit) -> ApplicationNativeImpl<*>)? = null
    var createWindow: ((onTriggerRelayout: () -> Unit) -> WindowNativeImpl<*>)? = null
    var createMenuBar: ((onTriggerRelayout: () -> Unit) -> MenuBarNativeImpl<*>)? = null
    var createMenu: ((onTriggerRelayout: () -> Unit) -> MenuNativeImpl<*>)? = null
    var createMenuItem: ((checkable: Boolean, radio: Boolean, onTriggerRelayout: () -> Unit) -> MenuItemNativeImpl<*>)? = null
    var createContextMenu: ((onTriggerRelayout: () -> Unit) -> ContextMenuNativeImpl<*>)? = null

    var createDockWorkspace: ((onTriggerRelayout: () -> Unit) -> DockWorkspaceNativeImpl<*>)? = null
    var createDockArea: ((onTriggerRelayout: () -> Unit) -> DockAreaNativeImpl<*>)? = null
    var createDockGroup: ((onTriggerRelayout: () -> Unit) -> DockGroupNativeImpl<*>)? = null
    var createDockPanel: ((onTriggerRelayout: () -> Unit) -> DockPanelNativeImpl<*>)? = null
    var createDockWindow: ((onTriggerRelayout: () -> Unit) -> DockWindowNativeImpl<*>)? = null
    var createToolPalette: ((onTriggerRelayout: () -> Unit) -> ToolPaletteNativeImpl<*>)? = null

    var createContainer: ((classPrefix: String, tagName: String, onTriggerRelayout: () -> Unit) -> ContainerNativeImpl<*>)? = null
    var createStyledContainer: ((classPrefix: String, tagName: String, onTriggerRelayout: () -> Unit) -> StyledContainerNativeImpl<*>)? = null
    var createStyledComponent: ((classPrefix: String, tagName: String, onTriggerRelayout: () -> Unit) -> StyledComponentNativeImpl<*>)? = null
    var createBookContainer: ((onTriggerRelayout: () -> Unit) -> BookContainerNativeImpl<*>)? = null
    var createScrollView: ((tagName: String, onTriggerRelayout: () -> Unit) -> ScrollViewNativeImpl<*>)? = null
    var createDivider: ((onTriggerRelayout: () -> Unit) -> DividerNativeImpl<*>)? = null

    var createText: ((tagName: String, classPrefix: String, onTriggerRelayout: () -> Unit) -> TextNativeImpl<*>)? = null
    var createMarkdownView: ((onTriggerRelayout: () -> Unit) -> MarkdownViewNativeImpl<*>)? = null
    var createImage: ((onTriggerRelayout: () -> Unit) -> ImageNativeImpl<*>)? = null
    var createTable: ((onTriggerRelayout: () -> Unit) -> TableNativeImpl<*>)? = null

    var createButton: ((classPrefix: String, onTriggerRelayout: () -> Unit) -> ButtonNativeImpl<*>)? = null
    var createStyledButton: ((classPrefix: String, onTriggerRelayout: () -> Unit) -> StyledButtonNativeImpl<*>)? = null
    var createDropdown: ((onTriggerRelayout: () -> Unit) -> DropdownNativeImpl<*>)? = null
    var createTextInput: ((multiline: Boolean, onTriggerRelayout: () -> Unit) -> TextInputNativeImpl<*>)? = null
    var createStyledTextInput: ((multiline: Boolean, classPrefix: String, onTriggerRelayout: () -> Unit) -> StyledTextInputNativeImpl<*>)? = null
    var createSelect: ((onTriggerRelayout: () -> Unit) -> SelectNativeImpl<*>)? = null
    var createCheckbox: ((switchStyle: Boolean, radioStyle: Boolean, onTriggerRelayout: () -> Unit) -> CheckboxNativeImpl<*>)? = null
    var createRangeSlider: ((onTriggerRelayout: () -> Unit) -> RangeSliderNativeImpl<*>)? = null

    var createTab: ((closable: Boolean, onTriggerRelayout: () -> Unit) -> TabNativeImpl<*>)? = null
    var createTabContainer: ((onTriggerRelayout: () -> Unit) -> TabContainerNativeImpl<*>)? = null
    var createNavbar: ((onTriggerRelayout: () -> Unit) -> NavbarNativeImpl<*>)? = null
    var createBottomNavigationBar: ((onTriggerRelayout: () -> Unit) -> BottomNavigationBarNativeImpl<*>)? = null
    var createProgressBar: ((onTriggerRelayout: () -> Unit) -> ProgressBarNativeImpl<*>)? = null
    var createSpinner: ((onTriggerRelayout: () -> Unit) -> SpinnerNativeImpl<*>)? = null
    var createPopover: ((onTriggerRelayout: () -> Unit) -> PopoverNativeImpl<*>)? = null

    var createDialogWindow: ((onTriggerRelayout: () -> Unit) -> DialogWindowNativeImpl<*>)? = null
    var createFileBrowserDialog: ((onTriggerRelayout: () -> Unit) -> FileBrowserDialogNativeImpl)? = null
    var createStandardDialogs: ((onTriggerRelayout: () -> Unit) -> StandardDialogsNativeImpl)? = null

    var createLazyList: ((onTriggerRelayout: () -> Unit) -> LazyListNativeImpl<*>)? = null
    var createLazyGrid: ((onTriggerRelayout: () -> Unit) -> LazyGridNativeImpl<*>)? = null
    var createTreeView: ((onTriggerRelayout: () -> Unit) -> TreeViewNativeImpl<*>)? = null

    var createExtensionNativeImpl: ((component: AbstractComponent, onTriggerRelayout: () -> Unit) -> NativeImpl<*>?)? = null
}
