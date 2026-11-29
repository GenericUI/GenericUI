package com.nexustools.genericui.curses.terminal

/**
 * Pure in-memory [CursesTerminalDriver] capturing emitted ANSI output frames and accepting
 * programmatic input and resize events for deterministic headless verification and tests.
 */
class CursesHeadlessTerminalDriver(
    initialCols: Int = 80,
    initialRows: Int = 24,
    override val colorDepth: CursesColorDepth = CursesColorDepth.TRUECOLOR
) : CursesTerminalDriver {

    var cols: Int = initialCols.coerceAtLeast(1)
        private set
    var rows: Int = initialRows.coerceAtLeast(1)
        private set

    var inAlternateScreen: Boolean = false
        private set
    var inRawMode: Boolean = false
        private set
    var mouseTrackingEnabled: Boolean = false
        private set

    private val inputQueue = ArrayDeque<CursesInputEvent>()
    private val writes = mutableListOf<String>()

    val capturedWrites: List<String>
        get() = writes

    val lastWrite: String?
        get() = writes.lastOrNull()

    fun clearCapturedWrites() {
        writes.clear()
    }

    fun enqueueInput(vararg events: CursesInputEvent) {
        for (ev in events) {
            inputQueue.addLast(ev)
        }
    }

    fun enqueueRawAnsi(raw: String, parser: CursesInputParser = CursesInputParser()) {
        for (ev in parser.feedString(raw)) {
            inputQueue.addLast(ev)
        }
        for (ev in parser.flushPendingEscape()) {
            inputQueue.addLast(ev)
        }
    }

    fun resize(newCols: Int, newRows: Int) {
        cols = newCols.coerceAtLeast(1)
        rows = newRows.coerceAtLeast(1)
        inputQueue.addLast(CursesInputEvent.Resize(cols, rows))
    }

    override fun enterAlternateScreen() {
        inAlternateScreen = true
        writeAnsi("\u001b[?1049h\u001b[?25l")
    }

    override fun exitAlternateScreen() {
        if (!inAlternateScreen) return
        inAlternateScreen = false
        writeAnsi("\u001b[?25h\u001b[?1049l")
    }

    override fun enableRawMode() {
        inRawMode = true
    }

    override fun restoreMode() {
        inRawMode = false
    }

    override fun enableMouseTracking() {
        mouseTrackingEnabled = true
        writeAnsi("\u001b[?1000;1002;1006h")
    }

    override fun disableMouseTracking() {
        if (!mouseTrackingEnabled) return
        mouseTrackingEnabled = false
        writeAnsi("\u001b[?1006;1002;1000l")
    }

    override fun terminalSize(): Pair<Int, Int> = cols to rows

    override fun writeAnsi(ansi: String) {
        if (ansi.isNotEmpty()) {
            writes.add(ansi)
        }
    }

    override fun pollInput(timeoutMs: Int): List<CursesInputEvent> {
        if (inputQueue.isEmpty()) return emptyList()
        val drained = mutableListOf<CursesInputEvent>()
        while (inputQueue.isNotEmpty()) {
            drained.add(inputQueue.removeFirst())
        }
        return drained
    }
}
