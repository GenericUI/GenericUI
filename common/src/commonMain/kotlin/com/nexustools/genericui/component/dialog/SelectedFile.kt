package com.nexustools.genericui.component.dialog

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

/**
 * Cross-platform representation of a file or folder returned by [FileBrowserDialog].
 *
 * - On Desktop (`:windows`, `:macos`, `:gtk`, `:kde`, `:swing`), wraps a native filesystem path.
 * - On `:android`, wraps a `content://` `Uri` (or tree `Uri` for folders) returned by the external
 *   Android system file browser (`Intent.ACTION_OPEN_DOCUMENT` / `ACTION_CREATE_DOCUMENT` / `ACTION_OPEN_DOCUMENT_TREE`).
 * - On `:web`, wraps an HTML5 `File` / `FileSystemFileHandle` / `FileSystemDirectoryHandle`.
 */
class SelectedFile(
    val name: String,
    val pathOrUri: String,
    val sizeBytes: Long = 0L,
    val mimeType: String? = null,
    val isDirectory: Boolean = false,
    private val bytesReader: (suspend () -> ByteArray)? = null,
    private val bytesWriter: (suspend (ByteArray) -> Unit)? = null,
    private val childrenLister: (suspend () -> List<SelectedFile>)? = null,
    private val readableOpener: (suspend () -> KNodeReadable?)? = null,
    private val writableOpener: (suspend (Boolean) -> KNodeWritable)? = null
) {
    val extension: String
        get() = name.substringAfterLast('.', "")

    /**
     * Asynchronously opens a [KNodeReadable] byte stream for this selected file without loading the entire file into memory.
     */
    suspend fun openReadable(): KNodeReadable? {
        readableOpener?.let { return it() }
        if (bytesReader != null) {
            return KNodeStream.readableFromBytes(bytesReader.invoke())
        }
        return try {
            KNode.fs.access(pathOrUri).await()
            KNode.fs.createReadStream(pathOrUri)
        } catch (ce: CancellationException) {
            throw ce
        } catch (err: Error) {
            throw err
        } catch (_: Exception) {
            null
        }
    }

    /**
     * Asynchronously opens a [KNodeWritable] byte stream for writing or appending to this selected file.
     */
    suspend fun openWritable(append: Boolean = false): KNodeWritable {
        writableOpener?.let { return it(append) }
        if (bytesWriter != null) {
            val loop = KNodeEventLoop.current()
            return KNodeStream.createMemoryWritable { committed ->
                KNodePromise.async(CoroutineScope(loop.callbackDispatcher), loop) {
                    val bytes = committed.toByteArray()
                    if (append && bytesReader != null) {
                        val existing = bytesReader.invoke()
                        bytesWriter.invoke(if (existing.isEmpty()) bytes else existing + bytes)
                    } else {
                        bytesWriter.invoke(bytes)
                    }
                }
            }
        }
        return KNode.fs.createWriteStream(
            pathOrUri,
            KNodeFsWriteStreamOptions(flags = if (append) "a" else "w")
        )
    }

    suspend fun readBuffer(): KNodeBuffer =
        KNodeBuffer.wrap(readBytes())

    suspend fun readBytes(): ByteArray =
        bytesReader?.invoke()
            ?: try {
                KNode.fs.readFile(pathOrUri).await().toByteArray()
            } catch (ce: CancellationException) {
                throw ce
            } catch (err: Error) {
                throw err
            } catch (_: Exception) {
                ByteArray(0)
            }

    suspend fun readText(): String =
        readBytes().decodeToString()

    suspend fun writeBuffer(buffer: KNodeBuffer) {
        writeBytes(buffer.toByteArray())
    }

    suspend fun writeBytes(bytes: ByteArray) {
        if (bytesWriter != null) {
            bytesWriter.invoke(bytes)
        } else {
            KNode.fs.writeFile(pathOrUri, KNodeBuffer.wrap(bytes)).await()
        }
    }

    suspend fun writeText(text: String) {
        writeBytes(text.encodeToByteArray())
    }

    suspend fun listChildren(): List<SelectedFile> =
        if (isDirectory) (childrenLister?.invoke() ?: emptyList()) else emptyList()
}
