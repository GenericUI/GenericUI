package com.nexustools.genericui.nativeimpl.system

import com.nexustools.genericui.core.Disposable
import com.nexustools.knode.KNode
import com.nexustools.knode.buffer.KNodeBuffer
import com.nexustools.knode.io.KNodeReadable
import com.nexustools.knode.io.KNodeWritable
import com.nexustools.knode.loop.KNodeEventLoop
import com.nexustools.knode.model.KNodeFsWriteStreamOptions
import com.nexustools.knode.modules.stream.KNodeStream
import com.nexustools.knode.promise.KNodePromise
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/**
 * Per-backend native contract for managing files inside an OS user directory
 * ([com.nexustools.genericui.util.UserDirectory], [com.nexustools.genericui.util.ConfigDirectory],
 * and [com.nexustools.genericui.util.CacheDirectory]).
 *
 * System backends where [directoryPath] is a real OS directory path can set [usesFileSystemBasePath]
 * to `true` to delegate async stream and buffer operations directly to [KNode.fs], while `:web`
 * (`WebUserDirectoryNativeImpl`) overrides these async methods to use browser `window.indexedDB` directly.
 */
interface UserDirectoryNativeImpl : Disposable {
    val appName: String
    val subdirectory: String
    val directoryPath: String
    val fileSeparator: Char

    /**
     * When `true`, [readAsync], [writeAsync], [openReadableAsync], and [openWritableAsync] delegate
     * directly to [KNode.fs] using [resolveFilePath].
     */
    val usesFileSystemBasePath: Boolean
        get() = false

    fun ensureDirectoryExists(): Boolean
    fun resolveFilePath(fileName: String): String
    fun writeBytes(fileName: String, bytes: ByteArray): Boolean
    fun readBytes(fileName: String): ByteArray?
    fun writeText(fileName: String, text: String): Boolean = writeBytes(fileName, text.encodeToByteArray())
    fun readText(fileName: String): String? = readBytes(fileName)?.decodeToString()
    fun exists(fileName: String): Boolean
    fun fileSize(fileName: String): Long
    fun delete(fileName: String): Boolean
    fun listFiles(): List<String>
    fun clearAll(): Int
    fun totalByteSize(): Long

    suspend fun readAsync(fileName: String): KNodeBuffer? {
        if (usesFileSystemBasePath) {
            return try {
                KNode.fs.readFile(resolveFilePath(fileName)).await()
            } catch (ce: CancellationException) {
                throw ce
            } catch (err: Error) {
                throw err
            } catch (_: Exception) {
                null
            }
        }
        return readBytes(fileName)?.let { KNodeBuffer.wrap(it) }
    }

    suspend fun writeAsync(fileName: String, buffer: KNodeBuffer, append: Boolean = false): Boolean {
        if (usesFileSystemBasePath) {
            ensureDirectoryExists()
            val path = resolveFilePath(fileName)
            return try {
                if (append) {
                    KNode.fs.appendFile(path, buffer).await()
                } else {
                    KNode.fs.writeFile(path, buffer).await()
                }
                true
            } catch (ce: CancellationException) {
                throw ce
            } catch (err: Error) {
                throw err
            } catch (_: Exception) {
                false
            }
        }
        ensureDirectoryExists()
        val incoming = buffer.toByteArray()
        return if (append) {
            val existing = readBytes(fileName)
            val merged = if (existing == null || existing.isEmpty()) incoming else existing + incoming
            writeBytes(fileName, merged)
        } else {
            writeBytes(fileName, incoming)
        }
    }

    suspend fun openReadableAsync(fileName: String): KNodeReadable? {
        if (usesFileSystemBasePath) {
            val path = resolveFilePath(fileName)
            return try {
                KNode.fs.access(path).await()
                KNode.fs.createReadStream(path)
            } catch (ce: CancellationException) {
                throw ce
            } catch (err: Error) {
                throw err
            } catch (_: Exception) {
                null
            }
        }
        val buf = readAsync(fileName) ?: return null
        return KNodeStream.readableFromBuffer(buf)
    }

    suspend fun openWritableAsync(fileName: String, append: Boolean = false): KNodeWritable {
        if (usesFileSystemBasePath) {
            ensureDirectoryExists()
            return KNode.fs.createWriteStream(
                resolveFilePath(fileName),
                KNodeFsWriteStreamOptions(flags = if (append) "a" else "w")
            )
        }
        val loop = KNodeEventLoop.current()
        return KNodeStream.createMemoryWritable { committed ->
            val resolvers = KNodePromise.withResolvers<Unit>(loop)
            CoroutineScope(loop.callbackDispatcher).launch {
                try {
                    val ok = writeAsync(fileName, committed, append)
                    if (ok) {
                        resolvers.resolve(Unit)
                    } else {
                        resolvers.reject(IllegalStateException("Failed to write $fileName in $directoryPath"))
                    }
                } catch (t: Throwable) {
                    resolvers.reject(t)
                }
            }
            resolvers.promise
        }
    }
}
