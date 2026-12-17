package com.nexustools.genericui.jvm

import com.nexustools.genericui.image.AnimatedImage
import com.nexustools.genericui.image.ImageBuffer
import com.nexustools.genericui.image.ImageDecodeOptions
import com.nexustools.genericui.image.ImageEncodeOptions
import com.nexustools.genericui.image.ImageFormat
import com.nexustools.genericui.image.ImageMetadata
import com.nexustools.genericui.image.ImageSource
import com.nexustools.genericui.image.PixelFormat
import com.nexustools.genericui.image.cache.ImageCacheManager
import com.nexustools.genericui.image.codec.LibPngCodec
import com.nexustools.genericui.net.RemoteImageRequiresAsyncLoadException
import com.nexustools.genericui.resources.ResourceID
import com.nexustools.genericui.resources.ResourceType
import com.nexustools.genericui.style.color.RgbaColor
import com.nexustools.genericui.util.db.DatabaseColumnSpec
import com.nexustools.genericui.util.db.DatabaseColumnType
import com.nexustools.genericui.util.db.DatabaseFilter
import com.nexustools.genericui.util.db.DatabaseQuery
import com.nexustools.genericui.util.db.DatabaseRecord
import com.nexustools.genericui.util.db.DatabaseTableSchema
import com.nexustools.knode.buffer.KNodeBuffer
import com.nexustools.knode.buffer.KNodeBufferEncoding
import com.nexustools.knode.jest.dsl.JestSuite
import com.nexustools.knode.jest.dsl.JestSuiteNode
import com.nexustools.knode.jest.dsl.jestSuite
import java.io.ByteArrayInputStream
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.net.URL
import java.net.URLClassLoader
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.jar.JarEntry
import java.util.jar.JarOutputStream
import kotlin.coroutines.Continuation
import kotlin.coroutines.EmptyCoroutineContext
import kotlin.coroutines.startCoroutine
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private class InspectableJvmDatabase(
    databaseName: String = "InspectDb",
    filePath: String = ":memory:",
    isOnMainThread: () -> Boolean = { false }
) : JvmDatabaseBase(databaseName, filePath, 1, isOnMainThread) {
    fun exposedRegisterSchemaColumns(normTable: String, schema: DatabaseTableSchema) =
        registerSchemaColumns(normTable, schema)

    fun exposedEnrichRecordForUpsert(normTable: String, record: DatabaseRecord) =
        enrichRecordForUpsert(normTable, record)

    fun exposedBuildOrLookupSchemaForRecord(normTable: String, pkCol: String, record: DatabaseRecord) =
        buildOrLookupSchemaForRecord(normTable, pkCol, record)

    fun exposedCollectMissingColumns(
        normTable: String,
        record: DatabaseRecord,
        loader: () -> LinkedHashMap<String, DatabaseColumnType> = { LinkedHashMap() }
    ) = collectMissingColumnsForRecord(normTable, record, loader)

    fun exposedBuildSchemaColumnLookup(normTable: String, extra: Map<String, DatabaseColumnType> = emptyMap()) =
        buildSchemaColumnLookup(normTable, extra)

    fun exposedMapSqliteAffinity(typeStr: String) = mapSqliteAffinityToColumnType(typeStr)

    fun exposedQueryFallback(query: DatabaseQuery) = queryInMemoryFallback(query)

    fun exposedCountFallback(query: DatabaseQuery) = countInMemoryFallback(query)

    suspend fun <T> exposedRunOnDatabaseIo(block: () -> T): T = runOnDatabaseIo(block)
}

@JestSuite
val jvmRuntimeDispatchIoAndErrorPropagationSuite: JestSuiteNode = jestSuite("JvmRuntimeDispatchIoAndErrorPropagationTest") {

    it("exercisesJvmUiThreadDispatcherSyncFallbackRecursiveDispatchAndErrorPropagation") {
        var toolkitMainThread: Thread? = Thread.currentThread()
        var startedHooks = 0
        var allowPost = true
        var syncUiHandled = false
        val posted = mutableListOf<() -> Unit>()

        val dispatcher = object : JvmUiThreadDispatcherBase("GenericUI-Test-Dispatch") {
            override fun onLogicThreadStarted() {
                startedHooks++
            }

            override fun isOnToolkitMainThread(): Boolean = Thread.currentThread() === toolkitMainThread

            override fun postToToolkitUiThread(task: () -> Unit) {
                posted.add(task)
            }

            override fun canPostToToolkitUiThread(): Boolean = allowPost

            override fun runOnToolkitUiThreadSync(action: () -> Unit): Boolean {
                if (!syncUiHandled) return false
                action()
                return true
            }
        }

        // Recursive dispatchToLogic from inside the logic thread executes inline
        val trace = mutableListOf<String>()
        dispatcher.dispatchToLogic {
            trace.add("outer")
            dispatcher.dispatchToLogic {
                trace.add("inner")
            }
        }
        expect(startedHooks).toEqual(1)
        expect(trace).toEqual(listOf("outer", "inner"))

        // Error thrown inside dispatchToLogic propagates to caller
        var caughtLogicErr: Throwable? = null
        try {
            dispatcher.dispatchToLogic {
                throw IllegalStateException("logic-boom")
            }
        } catch (t: Throwable) {
            caughtLogicErr = t
        }
        expect(caughtLogicErr is IllegalStateException).toBe(true)
        expect(caughtLogicErr?.message).toEqual("logic-boom")

        // Error thrown inside runOnUiBlocking propagates back to logic thread and caller
        var caughtBlockingErr: Throwable? = null
        try {
            dispatcher.dispatchToLogic {
                dispatcher.runOnUiBlocking<Unit> {
                    throw IllegalArgumentException("ui-boom")
                }
            }
        } catch (t: Throwable) {
            caughtBlockingErr = t
        }
        expect(caughtBlockingErr is IllegalArgumentException).toBe(true)
        expect(caughtBlockingErr?.message).toEqual("ui-boom")

        // Background thread (not toolkit main thread) dispatches to logic, then posts UI queue to toolkit
        toolkitMainThread = null
        var asyncUiRan = false
        val bgLatch = CountDownLatch(1)
        Thread {
            try {
                dispatcher.dispatchToLogic {
                    dispatcher.dispatchToUi {
                        asyncUiRan = true
                    }
                }
            } finally {
                bgLatch.countDown()
            }
        }.start()
        expect(bgLatch.await(5, TimeUnit.SECONDS)).toBe(true)
        expect(asyncUiRan).toBe(false)
        expect(posted.isNotEmpty()).toBe(true)
        toolkitMainThread = Thread.currentThread()
        while (posted.isNotEmpty()) {
            posted.removeAt(0).invoke()
        }
        expect(asyncUiRan).toBe(true)

        // When canPostToToolkitUiThread() == false, dispatchToLogic drains UI queue inline
        allowPost = false
        toolkitMainThread = null
        var inlineDrained = false
        dispatcher.dispatchToLogic {
            dispatcher.dispatchToUi {
                inlineDrained = true
            }
        }
        expect(inlineDrained).toBe(true)

        // runOnToolkitUiThreadSync path when pumpingUiThread is null
        allowPost = true
        syncUiHandled = true
        toolkitMainThread = null
        var syncFallbackValue = ""
        dispatcher.dispatchToLogic {
            syncFallbackValue = dispatcher.runOnUiBlocking { "via-sync-hook" }
        }
        expect(syncFallbackValue).toEqual("via-sync-hook")
    }

    it("exercisesJvmIoExecutorInlineAndDispatcherOffloadingWithErrorPropagation") {
        val callerThread = Thread.currentThread()

        // Without ContinuationInterceptor & isOnMainThread = false -> runs inline on callerThread
        var inlineThreadResult: Result<Thread>? = null
        suspend {
            JvmIoExecutor.runOnIo(isOnMainThread = { false }) {
                Thread.currentThread()
            }
        }.startCoroutine(Continuation(EmptyCoroutineContext) { inlineThreadResult = it })
        expect(inlineThreadResult?.getOrThrow() === callerThread).toBe(true)

        var inlineSuspendResult: Result<String>? = null
        suspend {
            JvmIoExecutor.runOnIoSuspend(isOnMainThread = { false }) {
                "inline-ok"
            }
        }.startCoroutine(Continuation(EmptyCoroutineContext) { inlineSuspendResult = it })
        expect(inlineSuspendResult?.getOrThrow()).toEqual("inline-ok")

        // With isOnMainThread = true (and/or KJest ContinuationInterceptor) -> offloads onto Dispatchers.IO
        val offloadedThread = JvmIoExecutor.runOnIo(isOnMainThread = { true }) {
            Thread.currentThread()
        }
        expect(offloadedThread !== callerThread).toBe(true)

        val offloadedSuspend = withContext(Dispatchers.Default) {
            JvmIoExecutor.runOnIoSuspend(isOnMainThread = { false }) {
                Thread.currentThread() !== callerThread
            }
        }
        expect(offloadedSuspend).toBe(true)

        // Exception propagation through Dispatchers.IO
        var caughtIoErr: Throwable? = null
        try {
            JvmIoExecutor.runOnIo(isOnMainThread = { true }) {
                throw IllegalStateException("io-failure")
            }
        } catch (t: Throwable) {
            caughtIoErr = t
        }
        expect(caughtIoErr is IllegalStateException).toBe(true)
        expect(caughtIoErr?.message).toEqual("io-failure")
    }

    it("exercisesJvmDatabaseBaseHelpersPathsQueriesAndDisposedGuards") {
        val db = InspectableJvmDatabase(databaseName = "StudioDB", filePath = ":memory:")
        val schema = DatabaseTableSchema(
            tableName = "assets",
            primaryKeyColumn = "assetId",
            columns = listOf(
                DatabaseColumnSpec("assetId", DatabaseColumnType.STRING, primaryKey = true),
                DatabaseColumnSpec("title", DatabaseColumnType.STRING, nullable = false),
                DatabaseColumnSpec("bytes", DatabaseColumnType.INT64)
            )
        )
        expect(db.defineTable(schema)).toBe(true)
        val colMap = db.exposedRegisterSchemaColumns("assets", schema)
        expect(colMap["assetId"]).toEqual(DatabaseColumnType.STRING)
        expect(colMap["bytes"]).toEqual(DatabaseColumnType.INT64)

        val (pkCol, enriched) = db.exposedEnrichRecordForUpsert(
            "assets",
            DatabaseRecord("a1").withString("title", "Brush Pack").withLong("bytes", 2048L)
        )
        expect(pkCol).toEqual("assetId")
        expect(enriched.getString("assetId")).toEqual("a1")
        expect(enriched.getLong("updatedAt")).toBeNotNull()

        // Schema inference & missing column collection
        val inferred = db.exposedBuildOrLookupSchemaForRecord("dynamic_tbl", "key", enriched)
        expect(inferred.columns.any { it.name == "updatedAt" && it.indexed }).toBe(true)
        val missing = db.exposedCollectMissingColumns(
            "assets",
            DatabaseRecord("a2").withString("TITLE", "Ignore Case").withDouble("rating", 4.5)
        )
        expect(missing.containsKey("rating")).toBe(true)
        expect(missing.containsKey("TITLE")).toBe(false) // sanitized match already present

        val lookup = db.exposedBuildSchemaColumnLookup("assets", mapOf("extra_col" to DatabaseColumnType.BOOLEAN))
        expect(lookup["extra_col"]?.second).toEqual(DatabaseColumnType.BOOLEAN)

        expect(db.exposedMapSqliteAffinity("INTEGER")).toEqual(DatabaseColumnType.INT64)
        expect(db.exposedMapSqliteAffinity("DOUBLE PRECISION")).toEqual(DatabaseColumnType.FLOAT64)
        expect(db.exposedMapSqliteAffinity("BLOB")).toEqual(DatabaseColumnType.BLOB)
        expect(db.exposedMapSqliteAffinity("VARCHAR(64)")).toEqual(DatabaseColumnType.STRING)

        // Live queries, keys with prefix, delete with custom PK, clearTable, totalByteSize
        db.putRecord("assets", enriched)
        db.putRecord("assets", DatabaseRecord("b2").withString("title", "Font").withBuffer("value", KNodeBuffer.from("abc")))
        expect(db.keys("assets", "a")).toEqual(listOf("a1"))
        expect(db.keys("assets", "")).toEqual(listOf("a1", "b2"))
        expect(db.totalByteSize("assets")).toEqual(3L)
        expect(db.exposedQueryFallback(DatabaseQuery.from("assets").where(DatabaseFilter.eq("assetId", "a1"))).size).toEqual(1)
        expect(db.exposedCountFallback(DatabaseQuery.from("assets"))).toEqual(2L)
        expect(db.exposedRunOnDatabaseIo { 42 }).toEqual(42)

        expect(db.delete("assets", "a1")).toBe(true)
        expect(db.exists("assets", "a1")).toBe(false)
        expect(db.clearTable("assets")).toEqual(1)

        // resolveDatabaseFilePath variants
        expect(JvmDatabaseBase.resolveDatabaseFilePath("MyApp", "jdbc:sqlite:/tmp/app.db")).toEqual("/tmp/app.db")
        val uriResolved = JvmDatabaseBase.resolveDatabaseFilePath("MyApp", "app://local/store.db")
        expect(uriResolved.contains("app___local_store.db")).toBe(true)
        val relResolved = JvmDatabaseBase.resolveDatabaseFilePath("", "sub/cache.db")
        expect(relResolved.endsWith("cache.db")).toBe(true)

        db.dispose()
        expect(db.isDisposed).toBe(true)
        expect(db.getRecord("assets", "b2")).toBeNull()
        expect(db.delete("assets", "b2")).toBe(false)
        expect(db.keys("assets").isEmpty()).toBe(true)
        expect(db.totalByteSize("assets")).toEqual(0L)
    }

    it("resolvesClasspathJarResourcesAndHandlesStreamErrorsInJvmResourceResolverBase") {
        val tempDir = File(System.getProperty("java.io.tmpdir", "."), "gui_jar_res_${System.nanoTime()}").apply {
            mkdirs()
        }
        try {
            val jarFile = File(tempDir, "test-resources.jar")
            JarOutputStream(jarFile.outputStream()).use { jos ->
                jos.putNextEntry(JarEntry("gui/raw/hello.txt"))
                jos.write("from-jar-stream".encodeToByteArray())
                jos.closeEntry()
            }

            URLClassLoader(arrayOf<URL>(jarFile.toURI().toURL()), null).use { jarLoader ->
                val resolver = JvmResourceResolverBase(customClassLoader = jarLoader, isOnMainThread = { true })
                val jarRes = ResourceID(0x7F079099, ResourceType.RAW, "jar_hello_probe", "gui/raw/hello.txt")
                expect(resolver.resolveUrl(jarRes).startsWith("jar:")).toBe(true)
                expect(resolver.resolveBytes(jarRes)?.decodeToString()).toEqual("from-jar-stream")

                val stream = resolver.openResourceStream(jarRes)
                expect(stream).toBeNotNull(); if (stream == null) throw AssertionError("Expected stream")
                expect(stream.readAll().await().toString(KNodeBufferEncoding.UTF8)).toEqual("from-jar-stream")
                stream.close().await()

                // Missing resource returns null stream
                val missing = ResourceID(0x7E079999, ResourceType.RAW, "does_not_exist", "gui/raw/nope.bin")
                expect(resolver.openResourceStream(missing)).toBeNull()
            }

            // Stream read error destroys KNodeReadable cleanly
            val failingResolver = object : JvmResourceResolverBase() {
                fun wrap(stream: InputStream) = readableFromInputStream(stream)
            }
            val brokenStream = object : InputStream() {
                override fun read(): Int = throw IOException("disk-read-error")
                override fun read(b: ByteArray, off: Int, len: Int): Int = throw IOException("disk-read-error")
            }
            val readable = failingResolver.wrap(brokenStream)
            var streamErr: Throwable? = null
            try {
                readable.readAll().await()
            } catch (t: Throwable) {
                streamErr = t
            }
            expect(streamErr is IOException).toBe(true)
            expect(streamErr?.message).toEqual("disk-read-error")
        } finally {
            tempDir.deleteRecursively()
        }
    }

    it("validatesJniLibraryLoaderErrorsMappingAndImageResolverCodecFallbacks") {
        // JniLibraryLoader validation & error propagation
        var blankErr: Throwable? = null
        try {
            JniLibraryLoader.load("   ")
        } catch (t: Throwable) {
            blankErr = t
        }
        expect(blankErr is IllegalArgumentException).toBe(true)

        var missingErr: Throwable? = null
        try {
            JniLibraryLoader.load("nonexistent_genericui_native_lib_xyz")
        } catch (t: Throwable) {
            missingErr = t
        }
        expect(missingErr is UnsatisfiedLinkError).toBe(true)
        expect(missingErr?.cause is UnsatisfiedLinkError).toBe(true)
        expect(JniLibraryLoader.isLoaded("nonexistent_genericui_native_lib_xyz")).toBe(false)

        // OS/Arch normalization and library path mapping
        expect(JniLibraryLoader.normalizedOsName("Windows 11")).toEqual("windows")
        expect(JniLibraryLoader.normalizedOsName("Mac OS X")).toEqual("macos")
        expect(JniLibraryLoader.normalizedOsName("Linux")).toEqual("linux")
        expect(JniLibraryLoader.normalizedArchName("amd64")).toEqual("x86_64")
        expect(JniLibraryLoader.normalizedArchName("arm64")).toEqual("aarch64")
        expect(JniLibraryLoader.normalizedArchName("i686")).toEqual("x86")
        expect(JniLibraryLoader.normalizedArchName("armv7l")).toEqual("arm")
        expect(JniLibraryLoader.mapLibraryName("skiko", "Windows 11")).toEqual("skiko.dll")
        expect(JniLibraryLoader.mapLibraryName("skiko", "Mac OS X")).toEqual("libskiko.dylib")
        expect(JniLibraryLoader.mapLibraryName("libskiko", "Linux")).toEqual("libskiko.so")

        // Corrupt native library bytes extracted from custom ClassLoader throws UnsatisfiedLinkError with cause
        val tempDir = File(System.getProperty("java.io.tmpdir", "."), "gui_jni_bad_${System.nanoTime()}").apply {
            mkdirs()
        }
        try {
            val resPath = JniLibraryLoader.resolveNativeResourcePath("corrupt_probe")
            val jarFile = File(tempDir, "corrupt-jni.jar")
            JarOutputStream(jarFile.outputStream()).use { jos ->
                jos.putNextEntry(JarEntry(resPath))
                jos.write("not-a-valid-native-binary".encodeToByteArray())
                jos.closeEntry()
            }
            URLClassLoader(arrayOf(jarFile.toURI().toURL()), null).use { loader ->
                var loadErr: Throwable? = null
                try {
                    JniLibraryLoader.load("corrupt_probe", loader)
                } catch (t: Throwable) {
                    loadErr = t
                }
                expect(loadErr is UnsatisfiedLinkError).toBe(true)
                expect(loadErr?.cause is UnsatisfiedLinkError).toBe(true)
            }
        } finally {
            tempDir.deleteRecursively()
        }

        // JvmImageSourceResolver edge cases
        ImageCacheManager.clearCache()
        expect(JvmImageSourceResolver.resolveFileUri("https://example.com/a.png")).toBeNull()
        expect(JvmImageSourceResolver.resolveFileUri("file://")).toBeNull()
        expect(JvmImageSourceResolver.resolveFileUri("file://localhost/tmp/test.png")).toBeNotNull()
        expect(JvmImageSourceResolver.fetchUrlOrLocalBytes("   ")).toBeNull()
        expect {
            JvmImageSourceResolver.fetchUrlOrLocalBytes("http://127.0.0.1:1/unreachable.png")
        }.toThrow(RemoteImageRequiresAsyncLoadException::class)

        // JvmImageCodecBase platform failure falls back to built-in LibPngCodec & RAW_RGBA encoding
        val fallbackCodec = object : JvmImageCodecBase(installResolverHooks = false) {
            override val codecBackendName: String = "throwing-platform-codec"
            override fun probeMetadataPlatform(bytes: ByteArray, detectedFormat: ImageFormat): ImageMetadata =
                throw RuntimeException("probe failed")
            override fun decodePlatform(bytes: ByteArray, detectedFormat: ImageFormat?, options: ImageDecodeOptions): ImageBuffer =
                throw RuntimeException("decode failed")
            override fun decodeAnimatedPlatform(source: ImageSource, options: ImageDecodeOptions): AnimatedImage =
                throw RuntimeException("anim failed")
            override fun encodePlatform(buffer: ImageBuffer, options: ImageEncodeOptions): ByteArray =
                throw RuntimeException("encode failed")
        }
        val buf = ImageBuffer(2, 2, PixelFormat.RGBA_8888).apply { fill(RgbaColor(10, 20, 30, 255)) }
        val pngBytes = fallbackCodec.encode(buf, ImageEncodeOptions(format = ImageFormat.PNG))
        expect(pngBytes).toBeNotNull()
        val pngSrc = ImageSource.fromBytes(pngBytes!!)
        expect(fallbackCodec.probeMetadata(pngSrc)?.width).toEqual(2)
        expect(fallbackCodec.decode(pngSrc, ImageDecodeOptions())?.height).toEqual(2)
        expect(fallbackCodec.decodeAnimated(pngSrc, ImageDecodeOptions())?.frames?.size).toEqual(1)
        expect(fallbackCodec.encode(buf, ImageEncodeOptions(format = ImageFormat.RAW_RGBA))?.size).toEqual(16)
        expect(fallbackCodec.encode(buf, ImageEncodeOptions(format = ImageFormat.BMP))).toBeNull()
    }
}
