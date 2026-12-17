package com.nexustools.genericui.curses.terminal

import com.nexustools.knode.exception.KNodeUnsupportedCapabilityException
import com.nexustools.knode.io.KNodeDisposable
import com.nexustools.knode.jvm.KNodeJvmFfmLookup
import com.nexustools.knode.runtime.KNodeProcess
import java.io.BufferedOutputStream
import java.io.IOException
import java.io.InputStream
import java.lang.invoke.MethodHandle
import java.nio.charset.StandardCharsets
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.locks.Condition
import java.util.concurrent.locks.ReentrantLock
import kotlin.concurrent.withLock

internal interface JvmNativeTerminalBridge {
    fun queryTerminalSize(): Pair<Int, Int>?
    fun enterRawMode(): Boolean
    fun restoreRawMode(): Boolean
}

/**
 * Pure JVM ANSI VT [CursesTerminalDriver] using JDK Foreign Function & Memory (FFM)
 * `termios`/`ioctl` (Unix) and Win32 Console APIs (Windows) when available, `SIGWINCH`
 * notifications, interruptible `InputStream` waiting, and zero external CLI shell-outs.
 */
class JvmCursesTerminalDriver internal constructor(
    private val input: InputStream,
    outputStream: java.io.OutputStream,
    private val osNameProvider: () -> String = { System.getProperty("os.name").orEmpty() },
    private val envProvider: (String) -> String? = { name -> System.getenv(name) },
    private val hasConsoleProvider: () -> Boolean = { System.console() != null },
    nativeTerminalBridge: JvmNativeTerminalBridge? = null
) : CursesTerminalDriver {

    @JvmOverloads
    constructor(
        input: InputStream = System.`in`,
        outputStream: java.io.OutputStream = System.out
    ) : this(
        input = input,
        outputStream = outputStream,
        osNameProvider = { System.getProperty("os.name").orEmpty() }
    )

    private val bridge: JvmNativeTerminalBridge =
        nativeTerminalBridge ?: FfmNativeTerminalBridge(osNameProvider)

    private val out = BufferedOutputStream(outputStream, 8192)
    private val parser = CursesInputParser()
    private val inputLock = ReentrantLock()
    private val inputReady: Condition = inputLock.newCondition()
    private val pendingChunks = ArrayDeque<ByteArray>()
    private val resizeSignaled = AtomicBoolean(false)
    private var sigwinchSubscription: KNodeDisposable? = KNodeProcess.subscribe("SIGWINCH") {
        resizeSignaled.set(true)
        inputLock.withLock {
            inputReady.signalAll()
        }
    }
    private var readerThread: Thread? = null
    private var readerStarted = false
    private var inputEof = false
    private var closed = false
    private var rawModeEntered = false
    private var inRawMode = false
    private var inAltScreen = false
    private var mouseEnabled = false
    private var startupSizeQueried = false
    private var lastSizeQueryNs = 0L
    private var cachedConsoleSize: Pair<Int, Int>? = null
    private var lastCols = 80
    private var lastRows = 24

    override val colorDepth: CursesColorDepth by lazy { detectColorDepth() }

    private fun detectColorDepth(): CursesColorDepth {
        val colorTerm = envProvider("COLORTERM").orEmpty().lowercase()
        if (colorTerm.contains("truecolor") || colorTerm.contains("24bit") || envProvider("WT_SESSION") != null) {
            return CursesColorDepth.TRUECOLOR
        }
        val term = envProvider("TERM").orEmpty().lowercase()
        return when {
            term == "dumb" -> CursesColorDepth.MONOCHROME
            term.contains("256color") -> CursesColorDepth.ANSI_256
            term.contains("16color") -> CursesColorDepth.ANSI_16
            else -> CursesColorDepth.TRUECOLOR
        }
    }

    override fun enterAlternateScreen() {
        if (inAltScreen) return
        inAltScreen = true
        writeAnsi("\u001b[?1049h\u001b[?25l\u001b[?2004h")
    }

    override fun exitAlternateScreen() {
        if (!inAltScreen) return
        inAltScreen = false
        writeAnsi("\u001b[?2004l\u001b[?25h\u001b[?1049l")
    }

    override fun enableRawMode() {
        if (inRawMode) return
        if (hasConsoleProvider()) {
            rawModeEntered = bridge.enterRawMode()
        }
        inRawMode = true
    }

    override fun restoreMode() {
        if (rawModeEntered) {
            bridge.restoreRawMode()
            rawModeEntered = false
        }
        inRawMode = false
    }

    override fun enableMouseTracking() {
        if (mouseEnabled) return
        mouseEnabled = true
        writeAnsi("\u001b[?1000;1002;1006h")
    }

    override fun disableMouseTracking() {
        if (!mouseEnabled) return
        mouseEnabled = false
        writeAnsi("\u001b[?1006;1002;1000l")
    }

    private fun envTerminalSize(): Pair<Int, Int> {
        val cols = envProvider("COLUMNS")?.toIntOrNull()?.takeIf { it > 0 } ?: 80
        val rows = envProvider("LINES")?.toIntOrNull()?.takeIf { it > 0 } ?: 24
        return cols to rows
    }

    override fun terminalSize(): Pair<Int, Int> {
        lastSizeQueryNs = System.nanoTime()
        if (hasConsoleProvider()) {
            val nativeSize = bridge.queryTerminalSize()
            if (nativeSize != null && nativeSize.first > 0 && nativeSize.second > 0) {
                cachedConsoleSize = nativeSize
                startupSizeQueried = true
                return nativeSize
            }
            cachedConsoleSize = null
            startupSizeQueried = true
        }
        return envTerminalSize()
    }

    private fun pollTerminalSize(): Pair<Int, Int> {
        if (hasConsoleProvider()) {
            val elapsedNs = System.nanoTime() - lastSizeQueryNs
            if (!startupSizeQueried || resizeSignaled.compareAndSet(true, false) || elapsedNs >= SIZE_REFRESH_INTERVAL_NS) {
                return terminalSize()
            }
            return cachedConsoleSize ?: envTerminalSize()
        }
        return envTerminalSize()
    }

    override fun writeAnsi(ansi: String) {
        if (ansi.isEmpty()) return
        val bytes = ansi.toByteArray(StandardCharsets.UTF_8)
        out.write(bytes)
        out.flush()
    }

    override fun pollInput(timeoutMs: Int): List<CursesInputEvent> {
        val events = mutableListOf<CursesInputEvent>()
        val (curCols, curRows) = pollTerminalSize()
        if (curCols != lastCols || curRows != lastRows) {
            lastCols = curCols
            lastRows = curRows
            events.add(CursesInputEvent.Resize(curCols, curRows))
        }

        val drained = mutableListOf<ByteArray>()
        inputLock.withLock {
            while (pendingChunks.isNotEmpty()) {
                drained.add(pendingChunks.removeFirst())
            }
            if (drained.isEmpty() && !readerStarted && !closed && !inputEof) {
                val avail = input.available()
                if (avail > 0) {
                    val buf = ByteArray(avail.coerceIn(1, 4096))
                    val readCount = input.read(buf, 0, buf.size)
                    if (readCount > 0) {
                        drained.add(if (readCount == buf.size) buf else buf.copyOf(readCount))
                    } else if (readCount < 0) {
                        inputEof = true
                    }
                }
            }
            if (drained.isEmpty() && timeoutMs > 0 && !closed && !inputEof && !Thread.currentThread().isInterrupted) {
                ensureInputReaderStarted()
                val deadlineNs = System.nanoTime() + timeoutMs.toLong() * 1_000_000L
                while (pendingChunks.isEmpty() && !inputEof && !closed && !resizeSignaled.get()) {
                    val remainingNs = deadlineNs - System.nanoTime()
                    if (remainingNs <= 0L) break
                    try {
                        inputReady.awaitNanos(remainingNs)
                    } catch (_: InterruptedException) {
                        break
                    }
                }
                while (pendingChunks.isNotEmpty()) {
                    drained.add(pendingChunks.removeFirst())
                }
            }
        }

        if (drained.isNotEmpty()) {
            for (chunk in drained) {
                events.addAll(parser.feed(chunk, chunk.size))
            }
        } else {
            events.addAll(parser.flushPendingEscape())
        }
        return events
    }

    override fun close() {
        inputLock.withLock {
            closed = true
            inputReady.signalAll()
        }
        sigwinchSubscription?.dispose()
        sigwinchSubscription = null
        readerThread?.interrupt()
        super.close()
    }

    private fun ensureInputReaderStarted() {
        if (readerStarted || closed || inputEof) return
        readerStarted = true
        val thread = Thread({
            val buf = ByteArray(4096)
            try {
                while (!closed) {
                    val readCount = input.read(buf, 0, buf.size)
                    if (readCount < 0) {
                        inputLock.withLock {
                            inputEof = true
                            inputReady.signalAll()
                        }
                        break
                    }
                    if (readCount > 0) {
                        val copy = buf.copyOf(readCount)
                        inputLock.withLock {
                            pendingChunks.addLast(copy)
                            inputReady.signalAll()
                        }
                    }
                }
            } catch (_: IOException) {
                inputLock.withLock {
                    inputEof = true
                    inputReady.signalAll()
                }
            }
        }, "GenericUI-Curses-Input").apply {
            isDaemon = true
        }
        readerThread = thread
        thread.start()
    }

    private companion object {
        const val SIZE_REFRESH_INTERVAL_NS: Long = 100_000_000L
    }
}

private class FfmNativeTerminalBridge(
    private val osNameProvider: () -> String
) : JvmNativeTerminalBridge {
    private var savedTermiosBytes: ByteArray? = null
    private var savedWinConsoleMode: Int? = null

    private fun osNameLower(): String = osNameProvider().lowercase()
    private fun isWindows(): Boolean = osNameLower().contains("win")
    private fun isMacos(): Boolean {
        val os = osNameLower()
        return os.contains("mac") || os.contains("darwin")
    }
    private fun isLinux(): Boolean = osNameLower().contains("linux")

    override fun queryTerminalSize(): Pair<Int, Int>? = withFfm { ffm ->
        if (isWindows()) {
            queryWindowsTerminalSize(ffm)
        } else {
            queryPosixTerminalSize(ffm)
        }
    }

    override fun enterRawMode(): Boolean = withFfm { ffm ->
        if (isWindows()) {
            enterWindowsRawMode(ffm)
        } else {
            enterPosixRawMode(ffm)
        }
    } ?: false

    override fun restoreRawMode(): Boolean = withFfm { ffm ->
        if (isWindows()) {
            restoreWindowsRawMode(ffm)
        } else {
            restorePosixRawMode(ffm)
        }
    } ?: false

    private inline fun <T> withFfm(block: (FfmBindings) -> T?): T? {
        if (!KNodeJvmFfmLookup.isSupported()) return null
        return try {
            val bindings = FfmBindings.open() ?: return null
            block(bindings)
        } catch (_: KNodeUnsupportedCapabilityException) {
            null
        } catch (_: IllegalCallerException) {
            null
        } catch (_: UnsupportedOperationException) {
            null
        } catch (_: ReflectiveOperationException) {
            null
        } catch (_: LinkageError) {
            null
        } catch (_: SecurityException) {
            null
        }
    }

    private fun queryPosixTerminalSize(ffm: FfmBindings): Pair<Int, Int>? {
        val tiocgwinsz = when {
            isMacos() -> 0x40087468L
            isLinux() -> 0x5413L
            else -> return null
        }
        val ioctlSym = ffm.lookup.findSymbolInDefaultLookup("ioctl") ?: return null
        val variadicOpt = ffm.firstVariadicArg(2)
        val ioctlMh = ffm.lookup.downcallHandle(
            ioctlSym,
            ffm.descriptorOf(ffm.jInt, ffm.jInt, ffm.jLong, ffm.jAddr),
            variadicOpt
        ) as MethodHandle
        ffm.lookup.newConfinedArena().use { arena ->
            val seg = ffm.allocate(arena, 8L, 2L)
            for (fd in intArrayOf(1, 0, 2)) {
                val rc = ioctlMh.invoke(fd, tiocgwinsz, seg) as Int
                if (rc == 0) {
                    val rows = ffm.getShort(seg, 0L).toInt() and 0xFFFF
                    val cols = ffm.getShort(seg, 2L).toInt() and 0xFFFF
                    if (cols > 0 && rows > 0) {
                        return cols to rows
                    }
                }
            }
        }
        return null
    }

    private fun enterPosixRawMode(ffm: FfmBindings): Boolean {
        val isattySym = ffm.lookup.findSymbolInDefaultLookup("isatty") ?: return false
        val tcgetattrSym = ffm.lookup.findSymbolInDefaultLookup("tcgetattr") ?: return false
        val cfmakerawSym = ffm.lookup.findSymbolInDefaultLookup("cfmakeraw") ?: return false
        val tcsetattrSym = ffm.lookup.findSymbolInDefaultLookup("tcsetattr") ?: return false

        val isattyMh = ffm.lookup.downcallHandle(isattySym, ffm.descriptorOf(ffm.jInt, ffm.jInt)) as MethodHandle
        if ((isattyMh.invoke(0) as Int) == 0) return false

        val tcgetattrMh = ffm.lookup.downcallHandle(tcgetattrSym, ffm.descriptorOf(ffm.jInt, ffm.jInt, ffm.jAddr)) as MethodHandle
        val cfmakerawMh = ffm.lookup.downcallHandle(cfmakerawSym, ffm.descriptorOfVoid(ffm.jAddr)) as MethodHandle
        val tcsetattrMh = ffm.lookup.downcallHandle(tcsetattrSym, ffm.descriptorOf(ffm.jInt, ffm.jInt, ffm.jInt, ffm.jAddr)) as MethodHandle

        return ffm.lookup.newConfinedArena().use { arena ->
            val origSeg = ffm.allocate(arena, TERMIOS_BUFFER_BYTES, 8L)
            if ((tcgetattrMh.invoke(0, origSeg) as Int) != 0) return@use false
            val saved = ByteArray(TERMIOS_BUFFER_BYTES.toInt()) { idx ->
                ffm.getByte(origSeg, idx.toLong())
            }
            val rawSeg = ffm.allocate(arena, TERMIOS_BUFFER_BYTES, 8L)
            for (idx in saved.indices) {
                ffm.setByte(rawSeg, idx.toLong(), saved[idx])
            }
            cfmakerawMh.invoke(rawSeg)
            if ((tcsetattrMh.invoke(0, POSIX_TCSANOW, rawSeg) as Int) == 0) {
                savedTermiosBytes = saved
                true
            } else {
                false
            }
        }
    }

    private fun restorePosixRawMode(ffm: FfmBindings): Boolean {
        val saved = savedTermiosBytes ?: return false
        val tcsetattrSym = ffm.lookup.findSymbolInDefaultLookup("tcsetattr") ?: return false
        val tcsetattrMh = ffm.lookup.downcallHandle(tcsetattrSym, ffm.descriptorOf(ffm.jInt, ffm.jInt, ffm.jInt, ffm.jAddr)) as MethodHandle
        return ffm.lookup.newConfinedArena().use { arena ->
            val origSeg = ffm.allocate(arena, TERMIOS_BUFFER_BYTES, 8L)
            for (idx in saved.indices) {
                ffm.setByte(origSeg, idx.toLong(), saved[idx])
            }
            val ok = (tcsetattrMh.invoke(0, POSIX_TCSANOW, origSeg) as Int) == 0
            savedTermiosBytes = null
            ok
        }
    }

    private fun queryWindowsTerminalSize(ffm: FfmBindings): Pair<Int, Int>? {
        return ffm.lookup.newConfinedArena().use { arena ->
            val k32 = ffm.lookup.loadLibraryLookup("kernel32.dll", arena)
            val getStdSym = ffm.lookup.findSymbol(k32, "GetStdHandle") ?: return@use null
            val getInfoSym = ffm.lookup.findSymbol(k32, "GetConsoleScreenBufferInfo") ?: return@use null
            val getStdMh = ffm.lookup.downcallHandle(getStdSym, ffm.descriptorOf(ffm.jAddr, ffm.jInt)) as MethodHandle
            val getInfoMh = ffm.lookup.downcallHandle(getInfoSym, ffm.descriptorOf(ffm.jInt, ffm.jAddr, ffm.jAddr)) as MethodHandle

            val seg = ffm.allocate(arena, 32L, 4L)
            for (stdId in intArrayOf(-11, -10, -12)) {
                val handle = getStdMh.invoke(stdId)
                if ((getInfoMh.invoke(handle, seg) as Int) != 0) {
                    val left = ffm.getShort(seg, 10L).toInt()
                    val top = ffm.getShort(seg, 12L).toInt()
                    val right = ffm.getShort(seg, 14L).toInt()
                    val bottom = ffm.getShort(seg, 16L).toInt()
                    val cols = (right - left + 1).coerceAtLeast(1)
                    val rows = (bottom - top + 1).coerceAtLeast(1)
                    return@use cols to rows
                }
            }
            null
        }
    }

    private fun enterWindowsRawMode(ffm: FfmBindings): Boolean {
        return ffm.lookup.newConfinedArena().use { arena ->
            val k32 = ffm.lookup.loadLibraryLookup("kernel32.dll", arena)
            val getStdSym = ffm.lookup.findSymbol(k32, "GetStdHandle") ?: return@use false
            val getFileTypeSym = ffm.lookup.findSymbol(k32, "GetFileType") ?: return@use false
            val getModeSym = ffm.lookup.findSymbol(k32, "GetConsoleMode") ?: return@use false
            val setModeSym = ffm.lookup.findSymbol(k32, "SetConsoleMode") ?: return@use false

            val getStdMh = ffm.lookup.downcallHandle(getStdSym, ffm.descriptorOf(ffm.jAddr, ffm.jInt)) as MethodHandle
            val getFileTypeMh = ffm.lookup.downcallHandle(getFileTypeSym, ffm.descriptorOf(ffm.jInt, ffm.jAddr)) as MethodHandle
            val getModeMh = ffm.lookup.downcallHandle(getModeSym, ffm.descriptorOf(ffm.jInt, ffm.jAddr, ffm.jAddr)) as MethodHandle
            val setModeMh = ffm.lookup.downcallHandle(setModeSym, ffm.descriptorOf(ffm.jInt, ffm.jAddr, ffm.jInt)) as MethodHandle

            val handle = getStdMh.invoke(-10) // STD_INPUT_HANDLE
            if ((getFileTypeMh.invoke(handle) as Int) != WIN_FILE_TYPE_CHAR) return@use false
            val modeSeg = ffm.allocate(arena, 4L, 4L)
            if ((getModeMh.invoke(handle, modeSeg) as Int) == 0) return@use false
            val origMode = ffm.getInt(modeSeg, 0L)
            val baseRaw = origMode and (WIN_ENABLE_PROCESSED_INPUT or WIN_ENABLE_LINE_INPUT or WIN_ENABLE_ECHO_INPUT).inv()
            val vtRaw = baseRaw or WIN_ENABLE_VIRTUAL_TERMINAL_INPUT
            val ok = (setModeMh.invoke(handle, vtRaw) as Int) != 0 ||
                (setModeMh.invoke(handle, baseRaw) as Int) != 0
            if (ok) {
                savedWinConsoleMode = origMode
            }
            ok
        }
    }

    private fun restoreWindowsRawMode(ffm: FfmBindings): Boolean {
        val origMode = savedWinConsoleMode ?: return false
        return ffm.lookup.newConfinedArena().use { arena ->
            val k32 = ffm.lookup.loadLibraryLookup("kernel32.dll", arena)
            val getStdSym = ffm.lookup.findSymbol(k32, "GetStdHandle") ?: return@use false
            val setModeSym = ffm.lookup.findSymbol(k32, "SetConsoleMode") ?: return@use false
            val getStdMh = ffm.lookup.downcallHandle(getStdSym, ffm.descriptorOf(ffm.jAddr, ffm.jInt)) as MethodHandle
            val setModeMh = ffm.lookup.downcallHandle(setModeSym, ffm.descriptorOf(ffm.jInt, ffm.jAddr, ffm.jInt)) as MethodHandle
            val handle = getStdMh.invoke(-10)
            val ok = (setModeMh.invoke(handle, origMode) as Int) != 0
            savedWinConsoleMode = null
            ok
        }
    }

    private class FfmBindings(
        val lookup: KNodeJvmFfmLookup,
        val jInt: Any,
        val jLong: Any,
        val jAddr: Any,
        private val ofShortLayout: Any,
        private val ofIntLayout: Any,
        private val ofByteLayout: Any,
        private val mlClass: Class<*>,
        private val fdOfMethod: java.lang.reflect.Method,
        private val fdOfVoidMethod: java.lang.reflect.Method,
        private val allocateMethod: java.lang.reflect.Method,
        private val segGetShort: java.lang.reflect.Method,
        private val segGetInt: java.lang.reflect.Method,
        private val segGetByte: java.lang.reflect.Method,
        private val segSetByte: java.lang.reflect.Method,
        private val firstVariadicArgMethod: java.lang.reflect.Method
    ) {
        fun descriptorOf(resLayout: Any, vararg argLayouts: Any): Any {
            val arr = java.lang.reflect.Array.newInstance(mlClass, argLayouts.size)
            for (i in argLayouts.indices) {
                java.lang.reflect.Array.set(arr, i, argLayouts[i])
            }
            return fdOfMethod.invoke(null, resLayout, arr)!!
        }

        fun descriptorOfVoid(vararg argLayouts: Any): Any {
            val arr = java.lang.reflect.Array.newInstance(mlClass, argLayouts.size)
            for (i in argLayouts.indices) {
                java.lang.reflect.Array.set(arr, i, argLayouts[i])
            }
            return fdOfVoidMethod.invoke(null, arr)!!
        }

        fun firstVariadicArg(index: Int): Any =
            firstVariadicArgMethod.invoke(null, index)!!

        fun allocate(arena: Any, byteSize: Long, alignment: Long): Any =
            allocateMethod.invoke(arena, byteSize, alignment)!!

        fun getShort(seg: Any, offset: Long): Short =
            segGetShort.invoke(seg, ofShortLayout, offset) as Short

        fun getInt(seg: Any, offset: Long): Int =
            segGetInt.invoke(seg, ofIntLayout, offset) as Int

        fun getByte(seg: Any, offset: Long): Byte =
            segGetByte.invoke(seg, ofByteLayout, offset) as Byte

        fun setByte(seg: Any, offset: Long, value: Byte) {
            segSetByte.invoke(seg, ofByteLayout, offset, value)
        }

        companion object {
            fun open(): FfmBindings? {
                val lookup = KNodeJvmFfmLookup.open()
                val vlClass = Class.forName("java.lang.foreign.ValueLayout")
                val mlClass = Class.forName("java.lang.foreign.MemoryLayout")
                val mlArrayClass = java.lang.reflect.Array.newInstance(mlClass, 0).javaClass
                val fdClass = Class.forName("java.lang.foreign.FunctionDescriptor")
                val allocClass = Class.forName("java.lang.foreign.SegmentAllocator")
                val segClass = Class.forName("java.lang.foreign.MemorySegment")
                val ofShortClass = Class.forName("java.lang.foreign.ValueLayout\$OfShort")
                val ofIntClass = Class.forName("java.lang.foreign.ValueLayout\$OfInt")
                val ofByteClass = Class.forName("java.lang.foreign.ValueLayout\$OfByte")
                val optionClass = Class.forName("java.lang.foreign.Linker\$Option")

                val jInt = vlClass.getField("JAVA_INT").get(null) ?: return null
                val jLong = vlClass.getField("JAVA_LONG").get(null) ?: return null
                val jShort = vlClass.getField("JAVA_SHORT").get(null) ?: return null
                val jByte = vlClass.getField("JAVA_BYTE").get(null) ?: return null
                val jAddr = vlClass.getField("ADDRESS").get(null) ?: return null

                return FfmBindings(
                    lookup = lookup,
                    jInt = jInt,
                    jLong = jLong,
                    jAddr = jAddr,
                    ofShortLayout = jShort,
                    ofIntLayout = jInt,
                    ofByteLayout = jByte,
                    mlClass = mlClass,
                    fdOfMethod = fdClass.getMethod("of", mlClass, mlArrayClass),
                    fdOfVoidMethod = fdClass.getMethod("ofVoid", mlArrayClass),
                    allocateMethod = allocClass.getMethod("allocate", Long::class.javaPrimitiveType, Long::class.javaPrimitiveType),
                    segGetShort = segClass.getMethod("get", ofShortClass, Long::class.javaPrimitiveType),
                    segGetInt = segClass.getMethod("get", ofIntClass, Long::class.javaPrimitiveType),
                    segGetByte = segClass.getMethod("get", ofByteClass, Long::class.javaPrimitiveType),
                    segSetByte = segClass.getMethod("set", ofByteClass, Long::class.javaPrimitiveType, Byte::class.javaPrimitiveType),
                    firstVariadicArgMethod = optionClass.getMethod("firstVariadicArg", Int::class.javaPrimitiveType)
                )
            }
        }
    }

    private companion object {
        const val TERMIOS_BUFFER_BYTES = 128L
        const val POSIX_TCSANOW = 0
        const val WIN_FILE_TYPE_CHAR = 2
        const val WIN_ENABLE_PROCESSED_INPUT = 0x0001
        const val WIN_ENABLE_LINE_INPUT = 0x0002
        const val WIN_ENABLE_ECHO_INPUT = 0x0004
        const val WIN_ENABLE_VIRTUAL_TERMINAL_INPUT = 0x0200
    }
}
