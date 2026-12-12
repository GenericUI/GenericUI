package com.nexustools.genericui.curses.core

import com.nexustools.genericui.component.shell.IApplication
import com.nexustools.genericui.core.GenericUiAppDescriptor
import com.nexustools.genericui.core.GenericUiLaunchSequence
import com.nexustools.genericui.curses.terminal.CursesDiffRenderer
import com.nexustools.genericui.curses.terminal.CursesHeadlessTerminalDriver
import com.nexustools.genericui.curses.terminal.CursesInputEvent
import com.nexustools.genericui.curses.terminal.CursesScreenBuffer
import com.nexustools.genericui.curses.terminal.CursesTerminalDriver
import com.nexustools.genericui.curses.terminal.PlatformCursesDriverFactory
import com.nexustools.genericui.event.KeyEvent
import com.nexustools.genericui.event.PointerEvent
import com.nexustools.genericui.event.WheelEvent
import com.nexustools.genericui.threading.GenericUiThreading
import com.nexustools.knode.loop.KNodeEventLoop

/**
 * Runtime launcher, event-loop coordinator, focus/input router, and terminal frame presenter
 * for the `:curses` backend (`CursesLauncher.launch`).
 */
object CursesLauncher {

    var headlessMode: Boolean = false
    var activeDriver: CursesTerminalDriver? = null
    var activeRootHandle: CursesWidgetHandle? = null
    var exitRequested: Boolean = false
    var requestedExitCode: Int = 0
        private set

    private val rootHandles = mutableListOf<CursesWidgetHandle>()
    private var relayoutRequested: Boolean = true
    private var repaintRequested: Boolean = true

    val layoutController: CursesLayoutController = CursesLayoutController()
    val focusManager: CursesFocusManager = CursesFocusManager()

    fun currentTerminalSize(): Pair<Int, Int> =
        activeDriver?.terminalSize() ?: (80 to 24)

    fun registerRootHandle(handle: CursesWidgetHandle) {
        if (handle !in rootHandles) {
            rootHandles.add(handle)
        }
        activeRootHandle = handle
        requestRelayout()
    }

    fun unregisterRootHandle(handle: CursesWidgetHandle) {
        rootHandles.remove(handle)
        if (activeRootHandle === handle) {
            activeRootHandle = rootHandles.lastOrNull()
        }
        requestRelayout()
    }

    fun requestRelayout() {
        relayoutRequested = true
        repaintRequested = true
    }

    fun requestRepaint() {
        repaintRequested = true
    }

    fun requestExit(exitCode: Int = 0) {
        requestedExitCode = exitCode
        exitRequested = true
    }

    fun resetRuntimeState() {
        exitRequested = false
        requestedExitCode = 0
        relayoutRequested = true
        repaintRequested = true
        focusManager.clearFocus()
        rootHandles.clear()
        activeRootHandle = null
    }

    fun prepare(
        args: Array<String> = emptyArray(),
        descriptor: GenericUiAppDescriptor,
        headless: Boolean = headlessMode,
        driver: CursesTerminalDriver? = null
    ): IApplication {
        headlessMode = headless
        if (driver != null) {
            activeDriver = driver
        } else if (activeDriver == null) {
            activeDriver = PlatformCursesDriverFactory.createDriver(headless = headless)
        }
        return GenericUiLaunchSequence.prepareApplication(
            factory = CursesNativeFactory(layoutController = layoutController),
            args = args,
            descriptor = descriptor,
            isSystemTarget = true
        )
    }

    fun launch(
        args: Array<String> = emptyArray(),
        descriptor: GenericUiAppDescriptor,
        headless: Boolean = headlessMode,
        driver: CursesTerminalDriver? = null
    ): IApplication {
        headlessMode = headless
        if (driver != null) {
            activeDriver = driver
        } else if (activeDriver == null) {
            activeDriver = PlatformCursesDriverFactory.createDriver(headless = headless)
        }
        return GenericUiLaunchSequence.launch(
            factory = CursesNativeFactory(layoutController = layoutController),
            args = args,
            descriptor = descriptor,
            isSystemTarget = true
        )
    }

    fun launchHeadless(
        cols: Int = 80,
        rows: Int = 24,
        args: Array<String> = emptyArray(),
        descriptor: GenericUiAppDescriptor
    ): Pair<IApplication, CursesHeadlessTerminalDriver> {
        val driver = CursesHeadlessTerminalDriver(initialCols = cols, initialRows = rows)
        val app = launch(args = args, descriptor = descriptor, headless = true, driver = driver)
        return app to driver
    }

    fun runLoop(
        driver: CursesTerminalDriver = activeDriver ?: PlatformCursesDriverFactory.createDriver(headlessMode),
        buffer: CursesScreenBuffer? = null,
        renderer: CursesDiffRenderer = CursesDiffRenderer(driver.colorDepth),
        pollTimeoutMs: Int = 16,
        maxIterations: Int = -1
    ) {
        activeDriver = driver
        exitRequested = false
        val (initCols, initRows) = driver.terminalSize()
        val screen = buffer ?: CursesScreenBuffer(initCols, initRows)

        driver.enableRawMode()
        driver.enterAlternateScreen()
        driver.enableMouseTracking()

        try {
            var iteration = 0
            var forceFull = true
            while (!exitRequested && (maxIterations < 0 || iteration < maxIterations)) {
                stepFrame(
                    driver = driver,
                    buffer = screen,
                    renderer = renderer,
                    pollTimeoutMs = pollTimeoutMs,
                    fullRedraw = forceFull
                )
                forceFull = false
                iteration += 1
            }
        } finally {
            driver.close()
        }
    }

    fun stepFrame(
        driver: CursesTerminalDriver,
        buffer: CursesScreenBuffer,
        renderer: CursesDiffRenderer = CursesDiffRenderer(driver.colorDepth),
        pollTimeoutMs: Int = 0,
        fullRedraw: Boolean = false
    ): String {
        val events = driver.pollInput(pollTimeoutMs)
        for (event in events) {
            dispatchInputEvent(event, buffer)
        }

        val (cols, rows) = driver.terminalSize()
        if (cols != buffer.width || rows != buffer.height) {
            buffer.resize(cols, rows)
            relayoutRequested = true
            repaintRequested = true
        }

        KNodeEventLoop.default.runOnce()
        GenericUiThreading.flushAllQueues()

        val root = activeRootHandle
        if (root != null && relayoutRequested) {
            layoutController.layout(root, buffer.width, buffer.height)
            relayoutRequested = false
            repaintRequested = true
        }

        if (!fullRedraw && !repaintRequested) {
            return ""
        }

        buffer.clear()
        root?.paintTree(buffer)
        repaintRequested = false
        val ansi = renderer.renderDiff(buffer, fullRedraw = fullRedraw)
        if (ansi.isNotEmpty()) {
            driver.writeAnsi(ansi)
        }
        return ansi
    }

    fun dispatchInputEvent(event: CursesInputEvent, buffer: CursesScreenBuffer? = null) {
        val root = activeRootHandle
        when (event) {
            is CursesInputEvent.Resize -> {
                buffer?.resize(event.cols, event.rows)
                requestRelayout()
            }
            is CursesInputEvent.Paste -> {
                val target = focusManager.focusedHandle ?: root
                if (target != null && target.onPasteEvent?.invoke(event) == true) {
                    requestRepaint()
                }
            }
            is CursesInputEvent.Key -> {
                if (event.ctrl && (event.key.equals("c", ignoreCase = true) || event.key.equals("q", ignoreCase = true))) {
                    requestExit(0)
                    return
                }
                val focused = focusManager.focusedHandle
                val keyEvent = KeyEvent(
                    key = event.key,
                    code = event.code,
                    shiftKey = event.shift,
                    ctrlKey = event.ctrl,
                    altKey = event.alt,
                    metaKey = event.meta,
                    isTargetTextInput = focused?.tag?.lowercase()?.let {
                        it.contains("input") || it.contains("textarea") || it.contains("textfield")
                    } == true
                )

                var cur = focused ?: root
                var handled = false
                while (cur != null && !handled) {
                    if (cur.isEnabled && cur.isVisible) {
                        cur.onKeyDown?.invoke(keyEvent)
                        if (cur.onKeyEvent?.invoke(event) == true) {
                            handled = true
                        }
                        cur.onKeyUp?.invoke(keyEvent)
                    }
                    cur = cur.parent
                }

                if (!handled && root != null) {
                    when (event.key) {
                        "Tab" -> {
                            if (event.shift) focusManager.focusPrevious(root) else focusManager.focusNext(root)
                            requestRepaint()
                        }
                        "ArrowUp" -> {
                            focusManager.focusDirectional(root, 0, -1)
                            requestRepaint()
                        }
                        "ArrowDown" -> {
                            focusManager.focusDirectional(root, 0, 1)
                            requestRepaint()
                        }
                        "ArrowLeft" -> {
                            focusManager.focusDirectional(root, -1, 0)
                            requestRepaint()
                        }
                        "ArrowRight" -> {
                            focusManager.focusDirectional(root, 1, 0)
                            requestRepaint()
                        }
                        "Enter", " " -> {
                            if (focused != null && !keyEvent.isTargetTextInput) {
                                focused.onClick?.invoke()
                                requestRepaint()
                            }
                        }
                    }
                } else if (handled) {
                    requestRepaint()
                }
            }
            is CursesInputEvent.Mouse -> {
                if (root == null) return
                val hit = root.hitTest(event.x, event.y) ?: root
                val px = layoutController.colsToPx(event.x).toFloat()
                val py = layoutController.rowsToPx(event.y).toFloat()
                val pointerEvent = PointerEvent(
                    x = px,
                    y = py,
                    screenX = px,
                    screenY = py,
                    button = event.button,
                    buttonsMask = if (event.action == CursesInputEvent.MouseAction.PRESS ||
                        event.action == CursesInputEvent.MouseAction.DRAG
                    ) (1 shl event.button.coerceIn(0, 4)) else 0,
                    shiftKey = event.shift,
                    ctrlKey = event.ctrl,
                    altKey = event.alt
                )
                val localX = event.x - hit.cellX
                val localY = event.y - hit.cellY

                var cur: CursesWidgetHandle? = hit
                var handled = false
                while (cur != null && !handled) {
                    if (cur.onMouseEvent?.invoke(event, event.x - cur.cellX, event.y - cur.cellY) == true) {
                        handled = true
                    } else {
                        cur = cur.parent
                    }
                }

                when (event.action) {
                    CursesInputEvent.MouseAction.PRESS -> {
                        focusManager.handleMouseFocus(root, event.x, event.y)
                        hit.isActivePressed = true
                        hit.onPointerDown?.invoke(pointerEvent)
                        if (event.button == 2) {
                            hit.onContextMenu?.invoke(pointerEvent)
                        }
                        requestRepaint()
                    }
                    CursesInputEvent.MouseAction.RELEASE -> {
                        val wasPressed = hit.isActivePressed
                        hit.isActivePressed = false
                        hit.onPointerUp?.invoke(pointerEvent)
                        if (wasPressed && event.button == 0) {
                            hit.onClick?.invoke()
                        }
                        requestRepaint()
                    }
                    CursesInputEvent.MouseAction.MOVE, CursesInputEvent.MouseAction.DRAG -> {
                        hit.onPointerMove?.invoke(pointerEvent)
                    }
                    CursesInputEvent.MouseAction.WHEEL_UP, CursesInputEvent.MouseAction.WHEEL_DOWN -> {
                        val deltaY = if (event.action == CursesInputEvent.MouseAction.WHEEL_UP) -1f else 1f
                        hit.onWheel?.invoke(
                            WheelEvent(
                                x = px,
                                y = py,
                                deltaX = 0f,
                                deltaY = deltaY,
                                shiftKey = event.shift,
                                ctrlKey = event.ctrl,
                                altKey = event.alt
                            )
                        )
                        requestRepaint()
                    }
                }
            }
        }
    }
}
