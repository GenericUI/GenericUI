@file:OptIn(kotlinx.cinterop.ExperimentalForeignApi::class, kotlinx.cinterop.BetaInteropApi::class)

package com.nexustools.genericui.apple

import com.nexustools.knode.KNode
import com.nexustools.knode.buffer.KNodeBuffer
import com.nexustools.knode.io.KNodeReadable
import com.nexustools.knode.io.KNodeWritable
import com.nexustools.knode.model.KNodeFsWriteStreamOptions
import com.nexustools.knode.modules.stream.KNodeStream
import com.nexustools.knode.promise.KNodePromise
import platform.Foundation.NSData
import platform.Foundation.NSURL
import platform.Foundation.dataWithContentsOfURL
import platform.Foundation.writeToURL

/**
 * Wraps Apple security-scoped [NSURL] file handles returned by `NSOpenPanel`, `NSSavePanel`, and
 * `UIDocumentPickerViewController` in [KNodeReadable] and [KNodeWritable] streams so sandboxed
 * access stays active for the lifetime of the stream.
 */
object AppleSecurityScopedStreams {

    fun openReadable(url: NSURL): KNodeReadable? {
        val started = url.startAccessingSecurityScopedResource()
        val path = url.path
        if (!path.isNullOrBlank()) {
            val stream = try {
                KNode.fs.createReadStream(path)
            } catch (t: Throwable) {
                if (started) {
                    url.stopAccessingSecurityScopedResource()
                }
                throw t
            }
            releaseScopeOnClose(stream, started, url)
            return stream
        }
        return try {
            val data = NSData.dataWithContentsOfURL(url) ?: return null
            KNodeStream.readableFromBytes(AppleDataBridge.nsDataToByteArray(data))
        } finally {
            if (started) {
                url.stopAccessingSecurityScopedResource()
            }
        }
    }

    fun openWritable(url: NSURL, append: Boolean = false): KNodeWritable {
        val started = url.startAccessingSecurityScopedResource()
        val path = url.path
        if (!path.isNullOrBlank()) {
            val stream = try {
                KNode.fs.createWriteStream(
                    path,
                    KNodeFsWriteStreamOptions(flags = if (append) "a" else "w")
                )
            } catch (t: Throwable) {
                if (started) {
                    url.stopAccessingSecurityScopedResource()
                }
                throw t
            }
            releaseScopeOnClose(stream, started, url)
            return stream
        }
        return KNodeStream.createMemoryWritable { committed ->
            try {
                val payload = if (append) {
                    val existing = NSData.dataWithContentsOfURL(url)?.let { AppleDataBridge.nsDataToByteArray(it) }
                        ?: ByteArray(0)
                    val incoming = committed.toByteArray()
                    if (existing.isEmpty()) incoming else existing + incoming
                } else {
                    committed.toByteArray()
                }
                AppleDataBridge.byteArrayToNSData(payload).writeToURL(url, atomically = true)
                KNodePromise.resolve(Unit)
            } catch (t: Throwable) {
                KNodePromise.reject(t)
            } finally {
                if (started) {
                    url.stopAccessingSecurityScopedResource()
                }
            }
        }
    }

    private fun releaseScopeOnClose(stream: KNodeReadable, started: Boolean, url: NSURL) {
        if (!started) return
        val lock = AppleReentrantLock()
        var released = false
        val release = {
            val shouldStop = lock.withLock {
                if (released) false else {
                    released = true
                    true
                }
            }
            if (shouldStop) {
                url.stopAccessingSecurityScopedResource()
            }
        }
        stream.onEnd { release() }
        stream.onClose { release() }
        stream.onError { release() }
    }

    private fun releaseScopeOnClose(stream: KNodeWritable, started: Boolean, url: NSURL) {
        if (!started) return
        val lock = AppleReentrantLock()
        var released = false
        val release = {
            val shouldStop = lock.withLock {
                if (released) false else {
                    released = true
                    true
                }
            }
            if (shouldStop) {
                url.stopAccessingSecurityScopedResource()
            }
        }
        stream.onFinish { release() }
        stream.onClose { release() }
        stream.onError { release() }
    }
}
