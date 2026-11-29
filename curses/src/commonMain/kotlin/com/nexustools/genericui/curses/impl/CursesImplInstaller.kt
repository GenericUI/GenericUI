package com.nexustools.genericui.curses.impl

import com.nexustools.genericui.curses.core.CursesNativeImplHooks
import com.nexustools.genericui.curses.surface.CursesPixelSurfaceInstaller
import com.nexustools.genericui.curses.surface.CursesPixelSurfaceMode

/**
 * Registers all 43 pure-text `:curses` widget [NativeImpl] factories into [CursesNativeImplHooks]
 * and installs [CursesPixelSurfaceInstaller] for graphics-only pixel surfaces.
 */
object CursesImplInstaller {
    private var installed: Boolean = false

    fun ensureInstalled(surfaceMode: CursesPixelSurfaceMode = CursesPixelSurfaceMode.SEXTANT) {
        CursesPixelSurfaceInstaller.ensureInstalled(surfaceMode)
        if (installed) return
        installed = true

        CursesNativeImplHooks.ensureInstalled = { ensureInstalled(CursesPixelSurfaceInstaller.activeMode) }
        CursesNativeImplHooks.createApplication = { relayout -> CursesApplicationNativeImpl(onTriggerRelayout = relayout) }
        CursesNativeImplHooks.createWindow = { relayout -> CursesWindowNativeImpl(onTriggerRelayout = relayout) }
        CursesNativeImplHooks.createMenuBar = { relayout -> CursesMenuBarNativeImpl(onTriggerRelayout = relayout) }
        CursesNativeImplHooks.createMenu = { relayout -> CursesMenuNativeImpl(onTriggerRelayout = relayout) }
        CursesNativeImplHooks.createMenuItem = { checkable, radio, relayout ->
            CursesMenuItemNativeImpl(checkable = checkable, radio = radio, onTriggerRelayout = relayout)
        }
        CursesNativeImplHooks.createContextMenu = { relayout -> CursesContextMenuNativeImpl(onTriggerRelayout = relayout) }

        CursesNativeImplHooks.createDockWorkspace = { relayout -> CursesDockWorkspaceNativeImpl(onTriggerRelayout = relayout) }
        CursesNativeImplHooks.createDockArea = { relayout -> CursesDockAreaNativeImpl(onTriggerRelayout = relayout) }
        CursesNativeImplHooks.createDockGroup = { relayout -> CursesDockGroupNativeImpl(onTriggerRelayout = relayout) }
        CursesNativeImplHooks.createDockPanel = { relayout -> CursesDockPanelNativeImpl(onTriggerRelayout = relayout) }
        CursesNativeImplHooks.createDockWindow = { relayout -> CursesDockWindowNativeImpl(onTriggerRelayout = relayout) }
        CursesNativeImplHooks.createToolPalette = { relayout -> CursesToolPaletteNativeImpl(onTriggerRelayout = relayout) }

        CursesNativeImplHooks.createContainer = { classPrefix, tagName, relayout ->
            CursesContainerNativeImpl(classPrefix = classPrefix, tagName = tagName, onTriggerRelayout = relayout)
        }
        CursesNativeImplHooks.createStyledContainer = { classPrefix, tagName, relayout ->
            CursesStyledContainerNativeImpl(classPrefix = classPrefix, tagName = tagName, onTriggerRelayout = relayout)
        }
        CursesNativeImplHooks.createStyledComponent = { classPrefix, tagName, relayout ->
            CursesStyledComponentNativeImpl(classPrefix = classPrefix, tagName = tagName, onTriggerRelayout = relayout)
        }
        CursesNativeImplHooks.createBookContainer = { relayout -> CursesBookContainerNativeImpl(onTriggerRelayout = relayout) }
        CursesNativeImplHooks.createScrollView = { tagName, relayout ->
            CursesScrollViewNativeImpl(tagName = tagName, onTriggerRelayout = relayout)
        }
        CursesNativeImplHooks.createDivider = { relayout -> CursesDividerNativeImpl(onTriggerRelayout = relayout) }

        CursesNativeImplHooks.createText = { tagName, classPrefix, relayout ->
            CursesTextNativeImpl(tagName = tagName, classPrefix = classPrefix, onTriggerRelayout = relayout)
        }
        CursesNativeImplHooks.createMarkdownView = { relayout -> CursesMarkdownViewNativeImpl(onTriggerRelayout = relayout) }
        CursesNativeImplHooks.createImage = { relayout -> CursesImageNativeImpl(onTriggerRelayout = relayout) }
        CursesNativeImplHooks.createTable = { relayout -> CursesTableNativeImpl(onTriggerRelayout = relayout) }

        CursesNativeImplHooks.createButton = { classPrefix, relayout ->
            CursesButtonNativeImpl(classPrefix = classPrefix, onTriggerRelayout = relayout)
        }
        CursesNativeImplHooks.createStyledButton = { classPrefix, relayout ->
            CursesStyledButtonNativeImpl(classPrefix = classPrefix, onTriggerRelayout = relayout)
        }
        CursesNativeImplHooks.createDropdown = { relayout -> CursesDropdownNativeImpl(onTriggerRelayout = relayout) }
        CursesNativeImplHooks.createTextInput = { multiline, relayout ->
            CursesTextInputNativeImpl(multiline = multiline, onTriggerRelayout = relayout)
        }
        CursesNativeImplHooks.createStyledTextInput = { multiline, classPrefix, relayout ->
            CursesStyledTextInputNativeImpl(multiline = multiline, classPrefix = classPrefix, onTriggerRelayout = relayout)
        }
        CursesNativeImplHooks.createSelect = { relayout -> CursesSelectNativeImpl(onTriggerRelayout = relayout) }
        CursesNativeImplHooks.createCheckbox = { switchStyle, radioStyle, relayout ->
            CursesCheckboxNativeImpl(switchStyle = switchStyle, radioStyle = radioStyle, onTriggerRelayout = relayout)
        }
        CursesNativeImplHooks.createRangeSlider = { relayout -> CursesRangeSliderNativeImpl(onTriggerRelayout = relayout) }

        CursesNativeImplHooks.createTab = { closable, relayout ->
            CursesTabNativeImpl(closable = closable, onTriggerRelayout = relayout)
        }
        CursesNativeImplHooks.createTabContainer = { relayout -> CursesTabContainerNativeImpl(onTriggerRelayout = relayout) }
        CursesNativeImplHooks.createNavbar = { relayout -> CursesNavbarNativeImpl(onTriggerRelayout = relayout) }
        CursesNativeImplHooks.createBottomNavigationBar = { relayout ->
            CursesBottomNavigationBarNativeImpl(onTriggerRelayout = relayout)
        }
        CursesNativeImplHooks.createProgressBar = { relayout -> CursesProgressBarNativeImpl(onTriggerRelayout = relayout) }
        CursesNativeImplHooks.createSpinner = { relayout -> CursesSpinnerNativeImpl(onTriggerRelayout = relayout) }
        CursesNativeImplHooks.createPopover = { relayout -> CursesPopoverNativeImpl(onTriggerRelayout = relayout) }

        CursesNativeImplHooks.createDialogWindow = { relayout -> CursesDialogWindowNativeImpl(onTriggerRelayout = relayout) }
        CursesNativeImplHooks.createFileBrowserDialog = { relayout ->
            CursesFileBrowserDialogNativeImpl(onTriggerRelayout = relayout)
        }
        CursesNativeImplHooks.createStandardDialogs = { relayout ->
            CursesStandardDialogsNativeImpl(onTriggerRelayout = relayout)
        }

        CursesNativeImplHooks.createLazyList = { relayout -> CursesLazyListNativeImpl(onTriggerRelayout = relayout) }
        CursesNativeImplHooks.createLazyGrid = { relayout -> CursesLazyGridNativeImpl(onTriggerRelayout = relayout) }
        CursesNativeImplHooks.createTreeView = { relayout -> CursesTreeViewNativeImpl(onTriggerRelayout = relayout) }
    }
}
