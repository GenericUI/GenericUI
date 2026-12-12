package com.nexustools.genericui.component.shell

import com.nexustools.genericui.component.fragment.Fragment
import com.nexustools.genericui.component.fragment.FragmentBundle
import com.nexustools.genericui.component.fragment.FragmentContainer
import com.nexustools.genericui.component.layout.Container
import com.nexustools.genericui.component.typography.Label
import com.nexustools.genericui.enums.fragment.FragmentState
import com.nexustools.genericui.enums.window.DisplayCutoutMode
import com.nexustools.genericui.enums.window.WindowState
import com.nexustools.genericui.event.PointerEvent
import com.nexustools.genericui.geometry.Rect
import com.nexustools.genericui.geometry.Size
import com.nexustools.genericui.window.TitleBar
import com.nexustools.genericui.window.WindowConfiguration
import com.nexustools.knode.jest.dsl.JestSuite
import com.nexustools.knode.jest.dsl.JestSuiteNode
import com.nexustools.knode.jest.dsl.jestSuite

private class MdiTestFragment(val labelText: String) : Fragment() {
    var created = 0
    var paused = 0
    var resumed = 0
    var destroyed = 0
    override fun onCreate(savedState: FragmentBundle?) {
        super.onCreate(savedState)
        created++
        addChild(Label(labelText))
    }
    override fun onPause() {
        super.onPause()
        paused++
    }
    override fun onResume() {
        super.onResume()
        resumed++
    }
    override fun onDestroy() {
        super.onDestroy()
        destroyed++
    }
}

@JestSuite
val mdiWindowAndContainerCoverageSuite: JestSuiteNode = jestSuite("MdiWindowAndContainerCoverageTest") {

    it("coversStandaloneMdiWindowTitleBarGeometryDragStateAndLifecycle") {
        val hostWindow = Window(title = "MDI Host")
        val mdiWin = MdiWindow(
            windowId = "mdi-1",
            title = "Editor",
            category = "Code",
            initialBounds = Rect(20, 30, 400, 300),
            icon = "icons/edit.svg"
        )
        hostWindow.addChild(mdiWin)
        expect(mdiWin.ownerWindow).toEqual(hostWindow)
        expect(mdiWin.childWindows.isEmpty()).toBe(true)
        expect(mdiWin.titleCapabilities.isEmulated).toBe(true)
        expect(mdiWin.contentContainer).toEqual(mdiWin.bodyContainer)

        // Title & icon
        mdiWin.setTitle("Inspector")
        expect(mdiWin.getTitle()).toEqual("Inspector")
        mdiWin.setWindowIcon("icons/inspect.svg")
        expect(mdiWin.getWindowIcon()).toEqual("icons/inspect.svg")

        // TitleBar instructions sync + update + clear
        val tbLead = Label("L")
        val tbCenter = Label("C")
        val tbTrail = Label("R")
        val tb = TitleBar(
            showWindowTitle = false,
            showMinimizeButton = false,
            showMaximizeButton = true,
            showCloseButton = true,
            heightPx = 42
        ).apply {
            addLeading(tbLead)
            addCenter(tbCenter)
            addTrailing(tbTrail)
        }
        mdiWin.setTitleBar(tb)
        expect(mdiWin.getTitleBar()).toEqual(tb)
        expect(mdiWin.leadingSlot.children.contains(tbLead)).toBe(true)
        expect(mdiWin.centerSlot.children.contains(tbCenter)).toBe(true)
        expect(mdiWin.trailingSlot.children.contains(tbTrail)).toBe(true)
        expect(mdiWin.titleLabel.isVisible).toBe(false)
        expect(mdiWin.minimizeButton.isVisible).toBe(false)
        tb.notifyComponentsUpdated()
        mdiWin.setTitleBar(null)
        expect(mdiWin.titleLabel.isVisible).toBe(true)
        expect(mdiWin.minimizeButton.isVisible).toBe(true)

        // Resize, focus, close callbacks
        val resizes = mutableListOf<WindowConfiguration>()
        val focuses = mutableListOf<Boolean>()
        var closeVeto = true
        var closedCount = 0
        mdiWin.setOnWindowResize { resizes.add(it) }
        mdiWin.setOnWindowFocusChanged { focuses.add(it) }
        mdiWin.setOnWindowCloseRequested { !closeVeto }
        mdiWin.onClosed = { closedCount++ }

        mdiWin.setWindowSize(Size(520, 380))
        expect(mdiWin.getWindowSize()).toEqual(Size(520, 380))
        expect(resizes.size).toEqual(1)

        // Header drag in NORMAL state
        mdiWin.headerBar.onPointerDown?.invoke(PointerEvent(x = 30f, y = 40f))
        mdiWin.headerBar.onPointerMove?.invoke(PointerEvent(x = 80f, y = 100f))
        mdiWin.headerBar.onPointerUp?.invoke(PointerEvent(x = 80f, y = 100f))
        expect(mdiWin.windowBounds.x).toEqual(70)
        expect(mdiWin.windowBounds.y).toEqual(90)
        expect(mdiWin.isWindowFocused).toBe(true)

        // Fragment & content helpers
        val frag = MdiTestFragment("Frag Content")
        mdiWin.setFragment(frag)
        expect(mdiWin.activeFragment).toEqual(frag)
        expect(frag.state).toEqual(FragmentState.RESUMED)

        val extraContainer = Container()
        mdiWin.setContent(extraContainer)
        expect(mdiWin.getContent()).toEqual(extraContainer)
        mdiWin.addContent(Label("Added"))
        val fc = mdiWin.getOrCreateFragmentContainer()
        expect(mdiWin.fragmentContainer).toEqual(fc)
        val frag2 = MdiTestFragment("Inside FC")
        fc.setFragment(frag2)
        expect(mdiWin.activeFragment).toEqual(frag2)

        // Window states: MINIMIZED, MAXIMIZED, FULLSCREEN, NORMAL
        mdiWin.setWindowState(WindowState.MINIMIZED)
        expect(mdiWin.getWindowState()).toEqual(WindowState.MINIMIZED)
        expect(mdiWin.isVisible).toBe(false)

        mdiWin.setWindowState(WindowState.MAXIMIZED)
        expect(mdiWin.getWindowState()).toEqual(WindowState.MAXIMIZED)
        expect(mdiWin.isVisible).toBe(true)

        mdiWin.setWindowState(WindowState.FULLSCREEN)
        expect(mdiWin.isFullscreen()).toBe(true)
        expect(mdiWin.getWindowState()).toEqual(WindowState.FULLSCREEN)

        mdiWin.setFullscreen(false, DisplayCutoutMode.DEFAULT)
        expect(mdiWin.isFullscreen()).toBe(false)
        expect(mdiWin.getWindowState()).toEqual(WindowState.NORMAL)

        // Double click header toggles maximize / restore, and buttons work
        mdiWin.headerBar.onDoubleClick?.invoke()
        expect(mdiWin.windowState).toEqual(MdiWindowState.MAXIMIZED)
        mdiWin.headerBar.onDoubleClick?.invoke()
        expect(mdiWin.windowState).toEqual(MdiWindowState.NORMAL)

        mdiWin.maximizeButton.onClick?.invoke()
        expect(mdiWin.windowState).toEqual(MdiWindowState.MAXIMIZED)
        mdiWin.maximizeButton.onClick?.invoke()
        expect(mdiWin.windowState).toEqual(MdiWindowState.NORMAL)
        mdiWin.minimizeButton.onClick?.invoke()
        expect(mdiWin.windowState).toEqual(MdiWindowState.MINIMIZED)

        // Capability toggles
        mdiWin.isMinimizable = false
        expect(mdiWin.minimizeButton.isVisible).toBe(false)
        mdiWin.isMaximizable = false
        expect(mdiWin.maximizeButton.isVisible).toBe(false)
        mdiWin.isClosable = false
        expect(mdiWin.closeButton.isVisible).toBe(false)
        mdiWin.close() // ignored because isClosable == false
        expect(closedCount).toEqual(0)

        mdiWin.isClosable = true
        mdiWin.close() // vetoed by closeVeto == true
        expect(closedCount).toEqual(0)
        closeVeto = false

        mdiWin.hide()
        expect(mdiWin.isWindowShown).toBe(false)
        mdiWin.show(null)
        expect(mdiWin.isWindowShown).toBe(true)
        mdiWin.focus()
        mdiWin.bringToFront()

        mdiWin.closeButton.onClick?.invoke()
        expect(closedCount).toEqual(1)
        expect(mdiWin.isWindowShown).toBe(false)
    }

    it("coversMdiContainerWindowCreationTilingCascadingTaskbarAndRemoval") {
        val container = MdiContainer(showWindowToolbar = true, showTaskbar = true)
        val activeChanges = mutableListOf<String?>()
        val added = mutableListOf<String>()
        val removed = mutableListOf<String>()
        container.onActiveWindowChanged = { activeChanges.add(it?.windowId) }
        container.onWindowAdded = { added.add(it.windowId) }
        container.onWindowRemoved = { removed.add(it.windowId) }

        container.autoTileInitialWindows = false
        val b1 = container.nextCascadeBounds()
        val b2 = container.nextCascadeBounds()
        expect(b2.x > b1.x).toBe(true)

        val w1 = container.createWindow("w1", "Doc 1", category = "Text") {
            addChild(Label("Body 1"))
        }
        val frag2 = MdiTestFragment("Frag 2")
        val w2 = container.createFragmentWindow("w2", "Doc 2", frag2, category = "Canvas")
        val w3 = container.createWindow("w3", "Doc 3")

        // Duplicate windowId returns existing
        expect(container.addWindow(MdiWindow("w1"))).toEqual(w1)
        expect(container.windows.size).toEqual(3)
        expect(container.activeWindow).toEqual(w3)
        expect(container.activeWindowBadge.text).toEqual("Active: Doc 3")

        // Title & icon update propagates to taskbar button
        w3.title = "Doc 3 Renamed"
        w3.icon = "icons/doc.svg"

        // Taskbar button clicks: minimize active, restore minimized, activate inactive
        val w3Task = container.taskbarStrip.children.filterIsInstance<com.nexustools.genericui.component.action.Button>()
            .first { it.id == "mdi-task-w3" }
        val w1Task = container.taskbarStrip.children.filterIsInstance<com.nexustools.genericui.component.action.Button>()
            .first { it.id == "mdi-task-w1" }

        w3Task.onClick?.invoke() // w3 was active -> minimizes w3, activates w2
        expect(w3.windowState).toEqual(MdiWindowState.MINIMIZED)
        expect(container.activeWindow).toEqual(w2)

        w3Task.onClick?.invoke() // w3 was minimized -> restores w3
        expect(w3.windowState).toEqual(MdiWindowState.NORMAL)
        expect(container.activeWindow).toEqual(w3)

        w1Task.onClick?.invoke() // w1 was inactive -> activates w1
        expect(container.activeWindow).toEqual(w1)

        // Toolbar buttons: cascade, tile, minimizeAll, restoreAll
        container.cascadeButton.onClick?.invoke()
        expect(w1.windowState).toEqual(MdiWindowState.NORMAL)
        container.tileButton.onClick?.invoke()
        expect(w2.windowBounds.width > 0).toBe(true)

        container.maximizeWindow(w2)
        expect(w2.windowState).toEqual(MdiWindowState.MAXIMIZED)
        container.restoreWindow(w2)
        expect(w2.windowState).toEqual(MdiWindowState.NORMAL)

        container.minimizeAllButton.onClick?.invoke()
        expect(container.activeWindow).toBeNull()
        expect(container.activeWindowBadge.text).toEqual("Active: None")
        expect(frag2.paused >= 1).toBe(true)

        container.restoreAllButton.onClick?.invoke()
        expect(container.activeWindow).toEqual(w3)
        expect(frag2.resumed >= 1).toBe(true)

        // Closing windows updates activeWindow until none remain
        w3.close()
        w2.close()
        w1.close()
        expect(container.windows.isEmpty()).toBe(true)
        expect(container.activeWindow).toBeNull()
        expect(frag2.destroyed).toEqual(1)
        expect(removed).toEqual(listOf("w3", "w2", "w1"))
    }
}
