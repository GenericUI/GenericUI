package com.nexustools.genericui.jvm

import com.nexustools.genericui.image.ImageDecodeOptions
import com.nexustools.genericui.image.ImageSource
import com.nexustools.genericui.image.cache.ImageCacheManager
import com.nexustools.genericui.resources.ResourceID
import com.nexustools.genericui.resources.ResourceType
import com.nexustools.genericui.util.db.DatabaseRecord
import com.nexustools.knode.jest.dsl.JestSuite
import com.nexustools.knode.jest.dsl.JestSuiteNode
import com.nexustools.knode.jest.dsl.expect
import com.nexustools.knode.jest.dsl.jestSuite
import java.io.File
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

private class W12MinimalJvmCodec : JvmImageCodecBase() {
    override val codecBackendName: String = "w12-jvm-codec"
}

private class W12JvmDb : JvmDatabaseBase() {
    fun exposedCollectMissingDefault(normTable: String, record: DatabaseRecord) =
        collectMissingColumnsForRecord(normTable, record)
}

@JestSuite
val wave12JvmCoverageSuite: JestSuiteNode = jestSuite("Wave12JvmCoverageTest") {

    it("covers JvmUiThreadDispatcherBase postToLogic, nested logic thread post, toolkit UI post, and blockingUiRequests drain", timeoutMs = 15_000L) {
        val toolkitExecutor = Executors.newSingleThreadExecutor { r ->
            Thread(r, "W12-Toolkit-UI").apply { isDaemon = true }
        }
        try {
            var fakeMainThread: Thread? = null
            val uiLatch = CountDownLatch(1)
            val nestedLatch = CountDownLatch(1)
            var uiRan = false
            var nestedRan = false

            val dispatcher = object : JvmUiThreadDispatcherBase("W12-Logic") {
                override fun isOnToolkitMainThread(): Boolean = Thread.currentThread() === fakeMainThread

                override fun postToToolkitUiThread(task: () -> Unit) {
                    toolkitExecutor.execute {
                        val prev = fakeMainThread
                        fakeMainThread = Thread.currentThread()
                        try {
                            task()
                        } finally {
                            fakeMainThread = prev
                        }
                    }
                }

                override fun runOnToolkitUiThreadSync(action: () -> Unit): Boolean {
                    val future = toolkitExecutor.submit {
                        val prev = fakeMainThread
                        fakeMainThread = Thread.currentThread()
                        try {
                            action()
                        } finally {
                            fakeMainThread = prev
                        }
                    }
                    future.get(5, TimeUnit.SECONDS)
                    return true
                }
            }

            // postToLogic from outside -> spawns logic thread, runs nested postToLogic + dispatchToUi -> toolkit UI drain
            dispatcher.postToLogic {
                dispatcher.postToLogic {
                    nestedRan = true
                    nestedLatch.countDown()
                }
                dispatcher.dispatchToUi {
                    uiRan = true
                    uiLatch.countDown()
                }
            }
            expect(nestedLatch.await(5, TimeUnit.SECONDS)).toBe(true)
            expect(uiLatch.await(5, TimeUnit.SECONDS)).toBe(true)
            expect(nestedRan).toBe(true)
            expect(uiRan).toBe(true)

            // dispatchToLogic from toolkit main thread with runOnUiBlocking -> blockingUiRequests drain
            var blockingRan = 0
            toolkitExecutor.submit {
                val prev = fakeMainThread
                fakeMainThread = Thread.currentThread()
                try {
                    dispatcher.dispatchToLogic {
                        dispatcher.runOnUiBlocking {
                            blockingRan++
                        }
                    }
                } finally {
                    fakeMainThread = prev
                }
            }.get(5, TimeUnit.SECONDS)
            expect(blockingRan).toEqual(1)
        } finally {
            toolkitExecutor.shutdownNow()
        }

        // Headless dispatcher (canPostToToolkitUiThread == false): active logicWorkerThread must not taint caller isOnUiThread()
        val headlessDispatcher = object : JvmUiThreadDispatcherBase("W12-Headless-Logic") {
            override fun isOnToolkitMainThread(): Boolean = false
            override fun canPostToToolkitUiThread(): Boolean = false
            override fun postToToolkitUiThread(task: () -> Unit) {}
        }
        try {
            val enteredLogic = CountDownLatch(1)
            val releaseLogic = CountDownLatch(1)
            var logicOnLogicThread = false
            var logicOnUiThread = true
            headlessDispatcher.postToLogic {
                logicOnLogicThread = headlessDispatcher.isOnLogicThread()
                logicOnUiThread = headlessDispatcher.isOnUiThread()
                enteredLogic.countDown()
                releaseLogic.await(5, TimeUnit.SECONDS)
            }
            expect(enteredLogic.await(5, TimeUnit.SECONDS)).toBe(true)
            expect(headlessDispatcher.isOnUiThread()).toBe(true)
            expect(headlessDispatcher.isOnLogicThread()).toBe(false)
            releaseLogic.countDown()
            headlessDispatcher.flushAllQueues()
            expect(logicOnLogicThread).toBe(true)
            expect(logicOnUiThread).toBe(false)
        } finally {
            headlessDispatcher.shutdown()
        }
    }

    it("covers JvmDatabaseBase default collectMissing, JvmImageCodecBase, JvmImageSourceResolver, JvmResourceResolverBase, and JniLibraryLoader", timeoutMs = 15_000L) {
        // 1. JvmDatabaseBase collectMissingColumnsForRecord 2-arg default
        val db = W12JvmDb()
        try {
            val missing = db.exposedCollectMissingDefault("w12_tbl", DatabaseRecord("id1").withString("s", "v"))
            expect(missing.containsKey("s")).toBe(true)
        } finally {
            db.dispose()
        }

        // 2. JvmImageCodecBase decodeAnimatedPlatform & readPlatformResourceBytes + JvmImageSourceResolver hooks & file URIs
        val prevLocalHook = ImageCacheManager.localResourceReaderHook
        val prevPlatformHook = JvmImageSourceResolver.platformResourceReaderHook
        val prevLoader = JvmImageSourceResolver.defaultClassLoader
        val tempDir = File(System.getProperty("java.io.tmpdir", "."), "w12_jvm_cov_${System.nanoTime()}").apply { mkdirs() }
        try {
            val tempImg = File(tempDir, "sample.bin").apply { writeBytes(byteArrayOf(1, 2, 3, 4)) }
            val codec = W12MinimalJvmCodec()
            expect(codec.decodeAnimated(ImageSource.fromBytes(byteArrayOf(1, 2, 3)), ImageDecodeOptions())).toBeNull()
            expect(codec.decode(ImageSource.fromFile("w12_nonexistent_path.png"), ImageDecodeOptions())).toBeNull()

            // Trigger localResourceReaderHook lambda in JvmImageCodecBase (line 32)
            expect(ImageCacheManager.localResourceReaderHook?.invoke("w12_nonexistent_path.png")).toBeNull()

            // JvmImageSourceResolver.installHooks() with defaults + resolveSourceBytes + file:/ and file:///C:/
            JvmImageSourceResolver.installHooks()
            val resolvedBytes = JvmImageSourceResolver.resolveSourceBytes(ImageSource.fromFile(tempImg.absolutePath))
            expect(resolvedBytes?.size).toEqual(4)

            val uriSingleSlash = "file:${tempImg.absolutePath.replace('\\', '/')}"
            expect(JvmImageSourceResolver.readLocalOrResourceBytes(uriSingleSlash)?.size).toEqual(4)
            val uriTripleSlash = "file:///${tempImg.absolutePath.replace('\\', '/').trimStart('/')}"
            expect(JvmImageSourceResolver.readLocalOrResourceBytes(uriTripleSlash)?.size).toEqual(4)
            codec.dispose()

            // 3. JvmResourceResolverBase findLocalResourceFile hit via absolute relativePath
            val resId = ResourceID(0x7E070099, ResourceType.STRING, "w12_res", tempImg.absolutePath)
            val resolver = object : JvmResourceResolverBase() {}
            expect(resolver.resolveUrl(resId).contains("sample.bin")).toBe(true)
            expect(resolver.resolveBytes(resId)?.size).toEqual(4)
        } finally {
            tempDir.deleteRecursively()
            ImageCacheManager.localResourceReaderHook = prevLocalHook
            JvmImageSourceResolver.platformResourceReaderHook = prevPlatformHook
            JvmImageSourceResolver.defaultClassLoader = prevLoader
        }

        // 4. JniLibraryLoader OS/arch normalization, resource path resolution, and missing library guard
        expect(JniLibraryLoader.normalizedOsName("FreeBSD")).toEqual("freebsd")
        expect(JniLibraryLoader.normalizedArchName("sparcv9")).toEqual("sparcv9")
        val missingName = "w12_nonexistent_${System.nanoTime()}"
        expect(JniLibraryLoader.isLoaded(missingName)).toBe(false)
        var threwLinkError = false
        try {
            JniLibraryLoader.load(missingName)
        } catch (_: UnsatisfiedLinkError) {
            threwLinkError = true
        }
        expect(threwLinkError).toBe(true)
        expect(JniLibraryLoader.isLoaded(missingName)).toBe(false)
    }
}
