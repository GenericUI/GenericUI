package com.nexustools.genericui.jvm

import com.nexustools.genericui.enums.bootstrap.BorderRadiusStyle
import com.nexustools.genericui.image.ImageBuffer
import com.nexustools.genericui.image.ImageDecodeOptions
import com.nexustools.genericui.image.ImageEncodeOptions
import com.nexustools.genericui.image.ImageFormat
import com.nexustools.genericui.image.ImageSource
import com.nexustools.genericui.image.PixelFormat
import com.nexustools.genericui.image.cache.ImageCacheManager
import com.nexustools.genericui.image.codec.LibJpegCodec
import com.nexustools.genericui.image.codec.LibPngCodec
import com.nexustools.genericui.jvm.style.JvmBackdropCapturePlanner
import com.nexustools.genericui.res.Resources
import com.nexustools.genericui.resources.ResourceID
import com.nexustools.genericui.resources.ResourceType
import com.nexustools.genericui.style.color.RgbaColor
import com.nexustools.genericui.style.css.CssFilter
import com.nexustools.genericui.util.db.DatabaseColumnType
import com.nexustools.genericui.util.db.DatabaseFilter
import com.nexustools.genericui.util.db.DatabaseQuery
import com.nexustools.genericui.util.db.DatabaseRecord
import com.nexustools.genericui.util.db.DatabaseTableSchema
import com.nexustools.genericui.util.db.DatabaseValue
import com.nexustools.knode.buffer.KNodeBufferEncoding
import com.nexustools.knode.jest.dsl.JestSuite
import com.nexustools.knode.jest.dsl.JestSuiteNode
import com.nexustools.knode.jest.dsl.jestSuite
import com.sun.net.httpserver.HttpServer
import java.io.ByteArrayInputStream
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.net.InetSocketAddress
import java.net.URL
import java.net.URLClassLoader
import java.security.MessageDigest
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.jar.JarEntry
import java.util.jar.JarOutputStream
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private class MinimalJvmCodec : JvmImageCodecBase() {
    override val codecBackendName: String = "minimal-w6-codec"
}

private class W6DefaultDb : JvmDatabaseBase() {
    fun exposedRegisterEmptyCols(normTable: String) =
        registerSchemaColumns(normTable, DatabaseTableSchema(normTable, "pk", emptyList()))

    fun exposedCollectMissing(
        normTable: String,
        record: DatabaseRecord,
        loader: () -> LinkedHashMap<String, DatabaseColumnType>
    ) = collectMissingColumnsForRecord(normTable, record, loader)

    fun exposedBuildLookup(normTable: String) = buildSchemaColumnLookup(normTable)

    fun exposedCountFiltered(query: DatabaseQuery) = countInMemoryFallback(query)

    suspend fun <T> exposedRunOnIo(block: () -> T): T = runOnDatabaseIo(block)
}

private fun w6Le32(v: Int): ByteArray = byteArrayOf(
    (v and 0xFF).toByte(),
    ((v ushr 8) and 0xFF).toByte(),
    ((v ushr 16) and 0xFF).toByte(),
    ((v ushr 24) and 0xFF).toByte()
)

private fun w6BuildMinimalWebpVp8(width: Int, height: Int): ByteArray {
    // Minimal RIFF WEBP VP8 chunk header valid for LibWebpCodec.probeWebpMetadata/decode
    val vp8Payload = ByteArray(10)
    vp8Payload[0] = 0x10
    vp8Payload[1] = 0x00
    vp8Payload[2] = 0x00
    vp8Payload[3] = 0x9D.toByte()
    vp8Payload[4] = 0x01
    vp8Payload[5] = 0x2A
    vp8Payload[6] = (width and 0xFF).toByte()
    vp8Payload[7] = ((width ushr 8) and 0x3F).toByte()
    vp8Payload[8] = (height and 0xFF).toByte()
    vp8Payload[9] = ((height ushr 8) and 0x3F).toByte()

    val bodySize = 4 + 8 + vp8Payload.size
    val out = ArrayList<Byte>(8 + bodySize)
    for (b in "RIFF".encodeToByteArray()) out.add(b)
    for (b in w6Le32(bodySize)) out.add(b)
    for (b in "WEBP".encodeToByteArray()) out.add(b)
    for (b in "VP8 ".encodeToByteArray()) out.add(b)
    for (b in w6Le32(vp8Payload.size)) out.add(b)
    for (b in vp8Payload) out.add(b)
    return out.toByteArray()
}

private fun w6Sha256Hex16(bytes: ByteArray): String {
    val digest = MessageDigest.getInstance("SHA-256").digest(bytes)
    val hex = "0123456789abcdef"
    val sb = StringBuilder(32)
    for (b in digest) {
        val v = b.toInt() and 0xFF
        sb.append(hex[v ushr 4])
        sb.append(hex[v and 0x0F])
    }
    return sb.toString().take(16)
}

@JestSuite
val wave6JvmCoverageSuite: JestSuiteNode = jestSuite("Wave6JvmCoverageTest") {

    it("covers JvmImageSourceResolver hooks, HTTP fetch, file URI variants, and classpath res:// resolution") {
        val prevLocalHook = ImageCacheManager.localResourceReaderHook
        val prevPlatformHook = JvmImageSourceResolver.platformResourceReaderHook
        val prevLoader = JvmImageSourceResolver.defaultClassLoader
        val tempDir = File(System.getProperty("java.io.tmpdir", "."), "gui_w6_res_${System.nanoTime()}").apply {
            mkdirs()
        }
        val httpPayload = "http-w6-bytes".encodeToByteArray()
        val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        server.createContext("/img.bin") { exchange ->
            exchange.responseHeaders.add("Cache-Control", "max-age=60")
            exchange.sendResponseHeaders(200, httpPayload.size.toLong())
            exchange.responseBody.use { it.write(httpPayload) }
        }
        server.start()

        try {
            ImageCacheManager.clearCache()
            val jarPayload = "jar-asset-payload".encodeToByteArray()
            val rawItemPayload = byteArrayOf(44, 55, 66)
            val jarFile = File(tempDir, "w6-assets.jar")
            JarOutputStream(jarFile.outputStream()).use { jos ->
                jos.putNextEntry(JarEntry("assets/icons/badge.png"))
                jos.write(jarPayload)
                jos.closeEntry()
                jos.putNextEntry(JarEntry("gui/raw/w6_raw_item.bin"))
                jos.write(rawItemPayload)
                jos.closeEntry()
            }

            URLClassLoader(arrayOf<URL>(jarFile.toURI().toURL()), null).use { jarLoader ->
                val customExtraBytes = "extra-hook-data".encodeToByteArray()
                JvmImageSourceResolver.installHooks(
                    classLoader = jarLoader,
                    extraReader = { uri -> if (uri == "custom://badge") customExtraBytes else null },
                    overwriteExisting = true
                )
                expect(JvmImageSourceResolver.defaultClassLoader).toBe(jarLoader)
                expect(ImageCacheManager.localResourceReaderHook?.invoke("custom://badge")).toEqual(customExtraBytes)

                // Async prefetch via GenericUiHttpClient populates fresh disk cache for sync JvmImageSourceResolver calls
                val httpUrl = "http://127.0.0.1:${server.address.port}/img.bin"
                com.nexustools.knode.runtime.KNodeModuleRegistry.registerProvider(
                    com.nexustools.knode.modules.fetch.KNodeFetchModuleProvider
                )
                val fetchedAsync = kotlinx.coroutines.runBlocking {
                    com.nexustools.genericui.net.GenericUiHttpClient.fetchBytes(httpUrl)
                }
                expect(fetchedAsync).toEqual(httpPayload)
                val fetched = JvmImageSourceResolver.fetchUrlOrLocalBytes(httpUrl)
                expect(fetched).toEqual(httpPayload)
                // readLocalOrResourceBytes returns null for http/https URLs
                expect(JvmImageSourceResolver.readLocalOrResourceBytes(httpUrl)).toBeNull()

                // resolveSourceBytes via encodedBytes, Resources raw bytes, null uri, and cache/local lookup
                val rawBytes = byteArrayOf(11, 22, 33)
                expect(JvmImageSourceResolver.resolveSourceBytes(ImageSource.fromBytes(rawBytes))).toEqual(rawBytes)

                val resId = ResourceID(0x7E070011, ResourceType.RAW, "w6_raw_item", "raw/w6_raw_item.bin")
                Resources.activeTable.registerResourceId(resId)
                expect(JvmImageSourceResolver.resolveSourceBytes(ImageSource.fromResource(resId))).toEqual(rawItemPayload)

                expect(JvmImageSourceResolver.resolveSourceBytes(ImageSource.fromBuffer(ImageBuffer(2, 2)))).toBeNull()
                // Clear localResourceReaderHook temporarily so resolveSourceBytes falls through to readLocalOrResourceBytes
                ImageCacheManager.localResourceReaderHook = null
                expect(JvmImageSourceResolver.resolveSourceBytes(ImageSource.fromUrl("res://icons/badge.png"))).toEqual(jarPayload)
                expect(JvmImageSourceResolver.resolveSourceBytes(ImageSource.fromUrl("http://127.0.0.1:${server.address.port}/img.bin"))).toEqual(httpPayload)

                // resolveFileUri edge forms: uppercase FILE:, file://rel, directory read error
                val upperUri = "FILE:" + tempDir.toURI().rawPath + "sample.bin"
                val upperFile = JvmImageSourceResolver.resolveFileUri(upperUri)
                expect(upperFile).toBeNotNull()
                expect(JvmImageSourceResolver.resolveFileUri("file://sub/rel.png")).toBeNotNull()
                expect(JvmImageSourceResolver.resolveFileUri("FILE:///C:/test/item.png")).toBeNotNull()

                // Reading a directory as file: URI hits readBytes exception fallback and returns null
                val dirAsFileUri = tempDir.toURI().toString()
                expect(JvmImageSourceResolver.readLocalOrResourceBytes(dirAsFileUri)).toBeNull()

                // ClassLoader returning empty & throwing streams before falling back to null
                val flakyLoader = object : ClassLoader(null) {
                    override fun getResourceAsStream(name: String): InputStream? = when (name) {
                        "flaky/empty.bin" -> ByteArrayInputStream(ByteArray(0))
                        "flaky/broken.bin" -> object : InputStream() {
                            override fun read(): Int = throw IOException("stream-boom")
                            override fun read(b: ByteArray, off: Int, len: Int): Int = throw IOException("stream-boom")
                        }
                        else -> null
                    }
                }
                expect(JvmImageSourceResolver.readLocalOrResourceBytes("flaky/empty.bin", classLoader = flakyLoader)).toBeNull()
                expect(JvmImageSourceResolver.readLocalOrResourceBytes("flaky/broken.bin", classLoader = flakyLoader)).toBeNull()
                expect(JvmImageSourceResolver.readLocalOrResourceBytes("does/not/exist.bin", classLoader = flakyLoader)).toBeNull()
            }
        } finally {
            server.stop(0)
            ImageCacheManager.localResourceReaderHook = prevLocalHook
            JvmImageSourceResolver.platformResourceReaderHook = prevPlatformHook
            JvmImageSourceResolver.defaultClassLoader = prevLoader
            ImageCacheManager.clearCache()
            tempDir.deleteRecursively()
        }
    }

    it("covers JniLibraryLoader fallback normalization and temp-file overwrite path") {
        expect(JniLibraryLoader.normalizedOsName("SunOS")).toEqual("sunos")
        expect(JniLibraryLoader.normalizedOsName("")).toEqual("unknown")
        expect(JniLibraryLoader.normalizedArchName("riscv64")).toEqual("riscv64")
        expect(JniLibraryLoader.normalizedArchName("")).toEqual("unknown")

        val libName = "w6_overwrite_probe_${System.nanoTime()}"
        val resPath = JniLibraryLoader.resolveNativeResourcePath(libName)
        val payload = "w6-corrupt-native-binary-payload".encodeToByteArray()
        val hash16 = w6Sha256Hex16(payload)
        val tmpRoot = System.getProperty("java.io.tmpdir")?.takeIf { it.isNotBlank() } ?: "."
        val targetDir = File(File(File(tmpRoot, "genericui-jni"), JniLibraryLoader.osArchTag()), hash16)
        val targetFile = File(targetDir, resPath.substringAfterLast('/'))
        val jarDir = File(tmpRoot, "gui_w6_jni_${System.nanoTime()}").apply { mkdirs() }

        try {
            // Pre-create targetFile with mismatched length so renameTo fails and fallback overwrite runs
            targetDir.mkdirs()
            targetFile.writeBytes("old".encodeToByteArray())

            val jarFile = File(jarDir, "w6-jni.jar")
            JarOutputStream(jarFile.outputStream()).use { jos ->
                jos.putNextEntry(JarEntry(resPath))
                jos.write(payload)
                jos.closeEntry()
            }

            URLClassLoader(arrayOf<URL>(jarFile.toURI().toURL()), null).use { loader ->
                var caught: Throwable? = null
                try {
                    JniLibraryLoader.load(libName, loader)
                } catch (t: Throwable) {
                    caught = t
                }
                expect(caught is UnsatisfiedLinkError).toBe(true)
                expect(targetFile.length()).toEqual(payload.size.toLong())
            }
        } finally {
            targetDir.deleteRecursively()
            jarDir.deleteRecursively()
        }
    }

    it("covers JvmImageCodecBase defaults, JPEG/WEBP/unknown decode & encode, and dispose") {
        val prevLocalHook = ImageCacheManager.localResourceReaderHook
        val prevPlatformHook = JvmImageSourceResolver.platformResourceReaderHook
        val prevLoader = JvmImageSourceResolver.defaultClassLoader
        try {
            val codec = MinimalJvmCodec()
            val img = ImageBuffer(4, 4, PixelFormat.RGBA_8888).apply {
                fill(RgbaColor(120, 60, 200, 255))
            }

            val jpgBytes = codec.encode(img, ImageEncodeOptions(format = ImageFormat.JPEG, quality = 85))
            expect(jpgBytes).toBeNotNull()
            val jpgMeta = codec.probeMetadata(ImageSource.fromBytes(jpgBytes!!))
            expect(jpgMeta?.width).toEqual(4)
            expect(codec.decode(ImageSource.fromBytes(jpgBytes), ImageDecodeOptions())?.width).toEqual(4)

            val webpBytes = w6BuildMinimalWebpVp8(6, 4)
            val webpMeta = codec.probeMetadata(ImageSource.fromBytes(webpBytes))
            expect(webpMeta?.format).toEqual(ImageFormat.WEBP)
            var vp8Threw = false
            try {
                codec.decode(ImageSource.fromBytes(webpBytes), ImageDecodeOptions())
            } catch (_: UnsupportedOperationException) {
                vp8Threw = true
            }
            expect(vp8Threw).toBe(true)

            // Lossless VP8L WebP decodes cleanly through JvmImageCodecBase -> LibWebpCodec
            val vp8l1x1 = byteArrayOf(
                0x52, 0x49, 0x46, 0x46, 0x18, 0x00, 0x00, 0x00,
                0x57, 0x45, 0x42, 0x50, 0x56, 0x50, 0x38, 0x4C,
                0x0C, 0x00, 0x00, 0x00, 0x2F, 0x00, 0x00, 0x00,
                0x10, 0xA8.toByte(), 0x48, 0x19, 0x8A.toByte(), 0x53, 0xE4.toByte(), 0x00
            )
            val decodedWebp = codec.decode(ImageSource.fromBytes(vp8l1x1), ImageDecodeOptions())
            expect(decodedWebp?.width).toEqual(1)
            expect(decodedWebp?.height).toEqual(1)

            val unknownBytes = byteArrayOf(0x12, 0x34, 0x56, 0x78)
            expect(codec.probeMetadata(ImageSource.fromBytes(unknownBytes))).toBeNull()
            expect(codec.decode(ImageSource.fromBytes(unknownBytes), ImageDecodeOptions())).toBeNull()
            expect(codec.encode(img, ImageEncodeOptions(format = ImageFormat.WEBP))).toBeNull()

            codec.dispose()
        } finally {
            ImageCacheManager.localResourceReaderHook = prevLocalHook
            JvmImageSourceResolver.platformResourceReaderHook = prevPlatformHook
            JvmImageSourceResolver.defaultClassLoader = prevLoader
        }
    }

    it("covers JvmUiThreadDispatcherBase default thread name, sync-handler error, and toolkit main thread dispatch") {
        var fakeMainThread: Thread? = null
        var syncShouldHandle = false
        val defaultDispatcher = object : JvmUiThreadDispatcherBase() {
            override fun onLogicThreadStarted() {
                throw IllegalStateException("startup-hook-ignored")
            }

            override fun isOnToolkitMainThread(): Boolean = Thread.currentThread() === fakeMainThread

            override fun postToToolkitUiThread(task: () -> Unit) {
                task()
            }

            fun exposedLogicThread(): Thread? = logicThread
            fun exposedDefaultSync(action: () -> Unit): Boolean = super.runOnToolkitUiThreadSync(action)

            override fun runOnToolkitUiThreadSync(action: () -> Unit): Boolean {
                if (!syncShouldHandle) return exposedDefaultSync(action)
                action()
                return true
            }
        }

        // Calling runOnUiBlocking outside logic thread falls back to super
        expect(defaultDispatcher.runOnUiBlocking { 77 }).toEqual(77)

        // Dispatch with isOnToolkitMainThread() == true (exercises pumper branch)
        fakeMainThread = Thread.currentThread()
        var ranOnLogic = false
        defaultDispatcher.dispatchToLogic {
            ranOnLogic = true
        }
        expect(ranOnLogic).toBe(true)
        expect(defaultDispatcher.exposedLogicThread()).toBeNotNull()

        // Dispatch with isOnToolkitMainThread() == false and runOnToolkitUiThreadSync throwing inside runOnUiBlocking
        fakeMainThread = null
        syncShouldHandle = true
        var caughtFromSync: Throwable? = null
        defaultDispatcher.dispatchToLogic {
            try {
                defaultDispatcher.runOnUiBlocking {
                    throw IllegalArgumentException("ui-sync-boom")
                }
            } catch (t: Throwable) {
                caughtFromSync = t
            }
        }
        expect(caughtFromSync is IllegalArgumentException).toBe(true)

        // Default runOnToolkitUiThreadSync returns false when syncShouldHandle is false
        syncShouldHandle = false
        val fallbackVal = defaultDispatcher.run {
            var out = 0
            dispatchToLogic {
                out = runOnUiBlocking { 91 }
            }
            out
        }
        expect(fallbackVal).toEqual(91)
    }

    it("covers JvmDatabaseBase default ctor, empty schema columns, missing columns, filtered count, and JvmIoExecutor") {
        val db = W6DefaultDb()
        try {
            val cols = db.exposedRegisterEmptyCols("empty_tbl")
            expect(cols.containsKey("pk")).toBe(true)

            val rec = DatabaseRecord("r1").withValue("colA", DatabaseValue.Null).withString("colB", "ok")
            val missing = db.exposedCollectMissing("custom_tbl", rec) {
                linkedMapOf("colB" to DatabaseColumnType.STRING)
            }
            expect(missing["colA"]).toEqual(DatabaseColumnType.BLOB)
            expect(missing.containsKey("colB")).toBe(false)

            val lookup = db.exposedBuildLookup("empty_tbl")
            expect(lookup["pk"]?.first).toEqual("pk")

            db.putRecord("empty_tbl", DatabaseRecord("k1").withString("value", "alpha"))
            db.putRecord("empty_tbl", DatabaseRecord("k2").withString("value", "beta"))
            expect(db.exposedCountFiltered(DatabaseQuery.from("empty_tbl").where(DatabaseFilter.eq("key", "k1")))).toEqual(1L)

            expect(db.exposedRunOnIo { 123 }).toEqual(123)
            val resolvedUnix = JvmDatabaseBase.resolveDatabaseFilePath("MyApp", "/var/tmp/w6_app.db")
            expect(resolvedUnix.endsWith("w6_app.db")).toBe(true)
        } finally {
            db.dispose()
        }

        // JvmIoExecutor direct (no interceptor) and dispatched (Dispatchers.Default)
        expect(JvmIoExecutor.runOnIo { 10 }).toEqual(10)
        expect(JvmIoExecutor.runOnIoSuspend { 20 }).toEqual(20)
        val fromBg = withContext(Dispatchers.Default) {
            val a = JvmIoExecutor.runOnIo(isOnMainThread = { false }) { 30 }
            val b = JvmIoExecutor.runOnIoSuspend(isOnMainThread = { false }) { 40 }
            a + b
        }
        expect(fromBg).toEqual(70)
    }

    it("covers JvmResourceResolverBase fallback URL, throwing stream, activeTable rawText, and close errors") {
        val strRes = ResourceID(0x7E070022, ResourceType.STRING, "w6_str", "strings/w6_str.txt")
        val brokenRes = ResourceID(0x7E070023, ResourceType.STRING, "w6_broken", "strings/w6_broken.txt")
        Resources.activeTable.registerString(strRes, "hello-raw-text")

        val throwingLoader = object : ClassLoader(null) {
            override fun getResourceAsStream(name: String): InputStream? {
                if (!name.contains("w6_broken")) return null
                return object : InputStream() {
                    override fun read(): Int = throw IOException("loader-read-err")
                    override fun read(b: ByteArray, off: Int, len: Int): Int = throw IOException("loader-read-err")
                }
            }
        }
        val resolver = object : JvmResourceResolverBase(customClassLoader = throwingLoader) {
            fun wrap(stream: InputStream) = readableFromInputStream(stream)
        }

        // resolveUrl falls through to super.resolveUrl when not found
        expect(resolver.resolveUrl(strRes).isNotEmpty()).toBe(true)
        // resolveBytes catches IOException from getResourceAsStream on brokenRes and falls back
        resolver.resolveBytes(brokenRes)

        // openResourceStream hits rawText branch on Resources.activeTable
        val rawTextStream = resolver.openResourceStream(strRes)
        expect(rawTextStream).toBeNotNull()
        expect(rawTextStream!!.readAll().await().toString(KNodeBufferEncoding.UTF8)).toEqual("hello-raw-text")
        rawTextStream.close().await()

        // JvmInputStreamReadable where inputStream.close() throws during EOF & close()
        val closeFailStream = object : InputStream() {
            private var sent = false
            override fun read(): Int = if (!sent) { sent = true; 'A'.code } else -1
            override fun read(b: ByteArray, off: Int, len: Int): Int {
                if (sent) return -1
                sent = true
                b[off] = 'A'.code.toByte()
                return 1
            }
            override fun close() {
                throw IOException("close-ignored")
            }
        }
        val readable = resolver.wrap(closeFailStream)
        expect(readable.readAll().await().toString(KNodeBufferEncoding.UTF8)).toEqual("A")
        readable.close().await()
    }

    it("covers JvmControlTintPixelUtil default density/outline edge luminance & JvmBackdropCapturePlanner default blur scaling") {
        expect(JvmControlTintPixelUtil.resolveCornerRadiusPx(40, 20, BorderRadiusStyle.MEDIUM) > 0f).toBe(true)

        val w = 20
        val h = 20
        val clipPixels = IntArray(w * h) { 0xFFFFFFFF.toInt() }
        JvmControlTintPixelUtil.clipPixelsToRoundedRect(clipPixels, w, h, BorderRadiusStyle.MEDIUM)
        expect((clipPixels[0] ushr 24) and 0xFF).toEqual(0)

        // preserveInteriorForOutline = true with clipToRoundedShape = false hits tintPreservingNativeSilhouette
        // borderBandPx = 1 (since min(20, 20) < 28). At (x=2, y=10), edgeDist = 2 == borderBandPx + 1.
        // Pixel alpha = 200 (< 245) makes isOuterFrame = true and falls into `isHighContrastEdge` (line 412) and `else` (line 413).
        val outlinePixels = IntArray(w * h) { 0xFFC8C8C8.toInt() }
        // High contrast edge pixel at (2, 10): luminance far from baseLuminance (200)
        outlinePixels[10 * w + 2] = (200 shl 24) or (20 shl 16) or (20 shl 8) or 20
        // Low contrast edge pixel at (2, 11): luminance close to baseLuminance (200)
        outlinePixels[11 * w + 2] = (200 shl 24) or (200 shl 16) or (200 shl 8) or 200
        JvmControlTintPixelUtil.tintNativeControlPixels(
            pixels = outlinePixels,
            width = w,
            height = h,
            tint = RgbaColor(40, 120, 240, 255),
            outline = true,
            clipToRoundedShape = false
        )
        expect((outlinePixels[10 * w + 10] ushr 24) and 0xFF <= 26).toBe(true)

        // JvmBackdropCapturePlanner.scaleFilterForDownsample with default resolvedBlurPx and blur == null
        val noBlur = CssFilter(brightness = 1.15f)
        val scaled = JvmBackdropCapturePlanner.scaleFilterForDownsample(noBlur, downsampleScale = 2)
        expect(scaled.blur).toBeNull()
        expect(scaled.brightness).toEqual(1.15f)
    }
}
