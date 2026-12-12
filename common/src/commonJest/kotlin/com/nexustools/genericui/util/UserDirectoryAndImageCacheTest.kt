package com.nexustools.genericui.util

import com.nexustools.genericui.component.system.PreferenceStore
import com.nexustools.genericui.core.GenericUI
import com.nexustools.genericui.image.ImageBuffer
import com.nexustools.genericui.image.ImageFormat
import com.nexustools.genericui.image.ImageLoader
import com.nexustools.genericui.image.ImageSource
import com.nexustools.genericui.image.PixelFormat
import com.nexustools.genericui.image.cache.ImageCacheManager
import com.nexustools.genericui.image.codec.LibJpegCodec
import com.nexustools.genericui.image.codec.LibPngCodec
import com.nexustools.genericui.net.GenericUiHttpClient
import com.nexustools.genericui.net.HttpCacheConfig
import com.nexustools.genericui.net.RemoteImageRequiresAsyncLoadException
import com.nexustools.genericui.style.color.RgbaColor
import com.nexustools.knode.api.KNodeFetchHeaders
import com.nexustools.knode.api.KNodeFetchModule
import com.nexustools.knode.api.KNodeFetchResponse
import com.nexustools.knode.buffer.KNodeBuffer
import com.nexustools.knode.io.KNodeReadable
import com.nexustools.knode.loop.KNodeEventLoop
import com.nexustools.knode.model.KNodeFetchRequestInit
import com.nexustools.knode.modules.fetch.FetchHeaders
import com.nexustools.knode.modules.stream.PassThrough
import com.nexustools.knode.promise.KNodePromise
import com.nexustools.knode.jest.dsl.JestSuite
import com.nexustools.knode.jest.dsl.JestSuiteNode
import com.nexustools.knode.jest.dsl.jestSuite

@JestSuite
val userDirectoryAndImageCacheSuite: JestSuiteNode = jestSuite("UserDirectoryAndImageCacheTest") {

    it("ConfigDirectory and CacheDirectory hierarchy manages per-key and cached files") {

        GenericUI.applicationName = "DirectoryTestApp"
        val configDir = ConfigDirectory(appName = "DirectoryTestApp", subdirectory = "settings")
        val cacheDir = CacheDirectory(appName = "DirectoryTestApp", subdirectory = "images")

        expect(cacheDir is ConfigDirectory).toBe(true)
        expect(configDir is UserDirectory).toBe(true)
        expect(configDir.ensureExists()).toBe(true)
        expect(cacheDir.ensureExists()).toBe(true)

        expect(configDir.writeKeyBytes("window_state", ".bson", byteArrayOf(1, 2, 3, 4))).toBe(true)
        expect(configDir.containsKey("window_state", ".bson")).toBe(true)
        expect(configDir.keysForExtension(".bson")).toEqual(setOf("window_state"))
        val readKey = configDir.readKeyBytes("window_state", ".bson")
        expect(readKey).toBeNotNull(); if (readKey == null) throw AssertionError("Expected readKey to be non-null")
        expect(readKey.size).toEqual(4)

        val url = "https://cdn.example.com/sprites/hero.png?v=2"
        val savedPath = cacheDir.putCachedBytes(url, byteArrayOf(10, 20, 30))
        expect(savedPath.isNotEmpty()).toBe(true)
        expect(cacheDir.hasCachedEntry(url)).toBe(true)
        val cachedBytes = cacheDir.getCachedBytes(url)
        expect(cachedBytes).toBeNotNull(); if (cachedBytes == null) throw AssertionError("Expected cachedBytes to be non-null")
        expect(cachedBytes.size).toEqual(3)
        expect(cacheDir.totalByteSize() >= 3L).toBe(true)

        expect(cacheDir.evictCachedEntry(url)).toBe(true)
        expect(cacheDir.hasCachedEntry(url)).toBe(false)

        val store = PreferenceStore.open("DirectoryTestApp")
        expect(store.configDirectory.appName).toEqual("DirectoryTestApp")

        configDir.clear()
        cacheDir.clear()
        configDir.dispose()
        cacheDir.dispose()
        store.dispose()

    }


    it("LibPngCodec and LibJpegCodec encode and decode RGBA pixels losslessly") {

        val src = ImageBuffer(4, 3, PixelFormat.RGBA_8888)
        for (y in 0 until 3) {
            for (x in 0 until 4) {
                src.setPixel(x, y, RgbaColor(x * 60, y * 90, (x + y) * 40, 1f))
            }
        }
        src.setPixel(2, 1, RgbaColor(240, 128, 32, 0.5f))

        val pngBytes = LibPngCodec.encode(src)
        expect(ImageFormat.detectFromHeader(pngBytes)).toEqual(ImageFormat.PNG)
        val pngMeta = LibPngCodec.probePngMetadata(pngBytes)
        expect(pngMeta.width).toEqual(4)
        expect(pngMeta.height).toEqual(3)
        expect(pngMeta.hasAlpha).toBe(true)

        val decodedPng = LibPngCodec.decode(pngBytes)
        expect(decodedPng.width).toEqual(4)
        expect(decodedPng.height).toEqual(3)
        for (y in 0 until 3) {
            for (x in 0 until 4) {
                val expected = src.getPixel(x, y)
                val actual = decodedPng.getPixel(x, y)
                expect(actual.r).toEqual(expected.r)
                expect(actual.g).toEqual(expected.g)
                expect(actual.b).toEqual(expected.b)
                expect(actual.a).toEqual(expected.a)
            }
        }

        val jpegBytes = LibJpegCodec.encode(src, quality = 95)
        expect(ImageFormat.detectFromHeader(jpegBytes)).toEqual(ImageFormat.JPEG)
        val decodedJpeg = LibJpegCodec.decode(jpegBytes)
        expect(decodedJpeg.width).toEqual(4)
        expect(decodedJpeg.height).toEqual(3)
        expect(decodedJpeg.getPixel(2, 1).r).toEqual(src.getPixel(2, 1).r)
        expect(decodedJpeg.getPixel(2, 1).g).toEqual(src.getPixel(2, 1).g)
        expect(decodedJpeg.getPixel(2, 1).b).toEqual(src.getPixel(2, 1).b)

    }


    it("ImageLoader and ImageCacheManager cache remote URLs via GenericUiHttpClient and clearCache removes all entries") {

        GenericUI.applicationName = "ImageCacheTestApp"
        GenericUiHttpClient.configure(HttpCacheConfig(enabled = true, subdirectory = "http"))
        ImageLoader.clearCache()

        val sampleImg = ImageBuffer(8, 6, PixelFormat.RGBA_8888).fill(RgbaColor(42, 160, 220, 1f))
        val samplePngBytes = LibPngCodec.encode(sampleImg)

        var networkFetchCount = 0
        try {
            GenericUiHttpClient.upstream = object : KNodeFetchModule {
                override fun fetch(url: String, init: KNodeFetchRequestInit): KNodePromise<KNodeFetchResponse> {
                    val loop = KNodeEventLoop.currentOrNull() ?: KNodeEventLoop.default
                    return if (url == "https://assets.example.org/banner.png?rev=4") {
                        networkFetchCount++
                        val headers = FetchHeaders(
                            mapOf(
                                "Cache-Control" to "max-age=3600",
                                "Content-Type" to "image/png",
                                "Content-Length" to samplePngBytes.size.toString()
                            )
                        )
                        val bodyStream = PassThrough().apply { end(KNodeBuffer.wrap(samplePngBytes)) }
                        KNodePromise.resolve(
                            object : KNodeFetchResponse {
                                override val status: Int = 200
                                override val statusText: String = "OK"
                                override val ok: Boolean = true
                                override val url: String = url
                                override val redirected: Boolean = false
                                override val headers: KNodeFetchHeaders = headers
                                override val body: KNodeReadable = bodyStream
                                override val bodyUsed: Boolean get() = false
                                override fun arrayBuffer(): KNodePromise<KNodeBuffer> = KNodePromise.resolve(KNodeBuffer.wrap(samplePngBytes), loop)
                                override fun bytes(): KNodePromise<KNodeBuffer> = KNodePromise.resolve(KNodeBuffer.wrap(samplePngBytes), loop)
                                override fun text(): KNodePromise<String> = KNodePromise.resolve("", loop)
                                override fun clone(): KNodeFetchResponse = this
                            },
                            loop
                        )
                    } else {
                        val headers = FetchHeaders()
                        KNodePromise.resolve(
                            object : KNodeFetchResponse {
                                override val status: Int = 404
                                override val statusText: String = "Not Found"
                                override val ok: Boolean = false
                                override val url: String = url
                                override val redirected: Boolean = false
                                override val headers: KNodeFetchHeaders = headers
                                override val body: KNodeReadable? = null
                                override val bodyUsed: Boolean get() = false
                                override fun arrayBuffer(): KNodePromise<KNodeBuffer> = KNodePromise.resolve(KNodeBuffer.EMPTY, loop)
                                override fun bytes(): KNodePromise<KNodeBuffer> = KNodePromise.resolve(KNodeBuffer.EMPTY, loop)
                                override fun text(): KNodePromise<String> = KNodePromise.resolve("", loop)
                                override fun clone(): KNodeFetchResponse = this
                            },
                            loop
                        )
                    }
                }

                override fun createHeaders(init: Map<String, String>): KNodeFetchHeaders = FetchHeaders(init)
            }

            val remoteUrl = "https://assets.example.org/banner.png?rev=4"
            expect(ImageLoader.isCached(remoteUrl)).toBe(false)

            // Sync load before async prefetch throws RemoteImageRequiresAsyncLoadException
            var syncFailedWithAsyncRequired = false
            try {
                ImageLoader.loadFromUrl(remoteUrl)
            } catch (_: RemoteImageRequiresAsyncLoadException) {
                syncFailedWithAsyncRequired = true
            }
            expect(syncFailedWithAsyncRequired).toBe(true)

            // Async load fetches via GenericUiHttpClient and stores in persistent HTTP cache + decoded memory cache
            val loadedFirst = ImageLoader.loadAsync(ImageSource.fromUrl(remoteUrl))
            expect(loadedFirst.width).toEqual(8)
            expect(loadedFirst.height).toEqual(6)
            expect(loadedFirst.getPixel(3, 2).r).toEqual(42)
            expect(loadedFirst.getPixel(3, 2).g).toEqual(160)
            expect(loadedFirst.getPixel(3, 2).b).toEqual(220)
            expect(networkFetchCount).toEqual(1)
            expect(ImageLoader.isCached(remoteUrl)).toBe(true)

            // Clear memory cache only: sync load succeeds from strictly fresh GenericUiHttpClient disk cache without network!
            ImageCacheManager.clearMemoryCache()
            val loadedFromDiskCache = ImageLoader.loadFromUrl(remoteUrl)
            expect(loadedFromDiskCache.width).toEqual(8)
            expect(loadedFromDiskCache.height).toEqual(6)
            expect(loadedFromDiskCache.getPixel(0, 0).r).toEqual(42)
            expect(networkFetchCount).toEqual(1)

            // Clear entire cache ("Clear Cache" user action)
            ImageCacheManager.clearCacheAsync()
            expect(ImageLoader.isCached(remoteUrl)).toBe(false)
            expect(ImageLoader.cachedDiskByteSize).toEqual(0L)
            expect(ImageCacheManager.getCacheEntry(remoteUrl)).toBeNull()
        } finally {
            GenericUiHttpClient.resetUpstream()
            ImageCacheManager.clearCacheAsync()
        }

    }


    it("preference key filename codec round-trips losslessly and avoids collisions dotfiles and DOS names") {

        val sampleKeys = listOf(
            "episodecaster.station.progress",
            "audio_routing",
            "window:pos",
            "window/pos",
            "window_pos",
            "http://10.0.0.1:8080/a?b=1*2&c=<tag>|\"q\"",
            "a%2Fb",
            "100%done",
            "",
            "~",
            "~tilde",
            ".hidden",
            ".",
            "..",
            "trailing.",
            "CON",
            "prn",
            "nul.cfg",
            "com1",
            "lpt9.bson",
            "spaces and tabs\there",
            "café🎵日本語"
        )

        val encodedSet = LinkedHashSet<String>()
        for (key in sampleKeys) {
            val encoded = UserDirectory.encodePreferenceKeyToFileName(key)
            expect(encoded.isNotEmpty()).toBe(true)
            expect(encoded.startsWith(".")).toBe(false)
            expect(encoded.endsWith(".")).toBe(false)
            expect(encoded.any { it in "\\/:*?\"<>|" }).toBe(false)
            expect(encodedSet.add(encoded)).toBe(true)
            expect(UserDirectory.decodePreferenceKeyFromFileName(encoded)).toEqual(key)
        }

        // Standard keys stay unencoded & human-readable on disk
        expect(UserDirectory.encodePreferenceKeyToFileName("episodecaster.station.progress")).toEqual("episodecaster.station.progress")
        expect(UserDirectory.encodePreferenceKeyToFileName("audio_routing")).toEqual("audio_routing")

        // ConfigDirectory stores and decodes special keys losslessly without an index file
        val configDir = ConfigDirectory(appName = "KeyCodecDirTest", subdirectory = "prefs")
        try {
            configDir.clear()
            configDir.writeKeyBytes("window:pos", ".bson", byteArrayOf(1))
            configDir.writeKeyBytes("window/pos", ".bson", byteArrayOf(2))
            configDir.writeKeyBytes("window_pos", ".bson", byteArrayOf(3))
            configDir.writeKeyBytes(".leadingDot", ".bson", byteArrayOf(4))
            configDir.writeKeyBytes("", ".bson", byteArrayOf(5))
            expect(configDir.keysForExtension(".bson")).toEqual(setOf("window:pos", "window/pos", "window_pos", ".leadingDot", ""))
            expect(configDir.readKeyBytes("window:pos", ".bson")?.firstOrNull()?.toInt()).toEqual(1)
            expect(configDir.readKeyBytes("window/pos", ".bson")?.firstOrNull()?.toInt()).toEqual(2)
            expect(configDir.readKeyBytes("window_pos", ".bson")?.firstOrNull()?.toInt()).toEqual(3)
        } finally {
            configDir.clear()
            configDir.dispose()
        }

    }
}
