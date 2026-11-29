package com.nexustools.genericui.plugin.packaging.codecs

import com.nexustools.genericui.plugin.packaging.model.ReleaseArchiveEntry
import java.io.ByteArrayOutputStream
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.file.Files
import java.nio.file.LinkOption
import java.util.Calendar
import java.util.Date
import java.util.zip.CRC32
import java.util.zip.Deflater

/**
 * Pure JVM ZIP archive writer supporting DEFLATE and STORE compression,
 * UTF-8 filenames (`0x0800`), UNIX `versionMadeBy = (3 << 8) | 20`, and POSIX
 * file modes / symlinks (`0100755`, `0100644`, `0040755`, `0120777`) in `externalAttr`.
 */
class PosixZipArchiveWriter {
    private val entries = mutableListOf<ReleaseArchiveEntry>()

    fun addEntry(entry: ReleaseArchiveEntry) {
        val normalized = entry.normalizedPath
        if (normalized.isEmpty()) return
        val finalPath = if (entry.isDirectory && !normalized.endsWith("/")) {
            "$normalized/"
        } else {
            normalized
        }
        entries.add(entry.copy(relativePath = finalPath))
    }

    fun addEntries(items: Iterable<ReleaseArchiveEntry>) {
        for (item in items) {
            addEntry(item)
        }
    }

    fun addDirectory(rootDir: File, archivePrefix: String = "") {
        if (!rootDir.exists()) return
        val cleanPrefix = archivePrefix.replace('\\', '/').trim('/')
        val rootPath = rootDir.toPath()
        Files.walk(rootPath).use { stream ->
            stream.forEach { current ->
                if (current == rootPath) return@forEach
                val rel = rootPath.relativize(current).toString().replace('\\', '/')
                val archivePath = if (cleanPrefix.isEmpty()) rel else "$cleanPrefix/$rel"
                val mtime = try {
                    Files.getLastModifiedTime(current, LinkOption.NOFOLLOW_LINKS).toMillis()
                } catch (_: Throwable) {
                    System.currentTimeMillis()
                }
                when {
                    Files.isSymbolicLink(current) -> {
                        val target = Files.readSymbolicLink(current).toString().replace('\\', '/')
                        addEntry(
                            ReleaseArchiveEntry(
                                relativePath = archivePath,
                                data = target.toByteArray(Charsets.UTF_8),
                                isDirectory = false,
                                isSymlink = true,
                                symlinkTarget = target,
                                posixMode = ReleaseArchiveEntry.MODE_SYMLINK,
                                mtimeMillis = mtime
                            )
                        )
                    }
                    Files.isDirectory(current, LinkOption.NOFOLLOW_LINKS) -> {
                        addEntry(
                            ReleaseArchiveEntry(
                                relativePath = "$archivePath/",
                                data = ByteArray(0),
                                isDirectory = true,
                                isSymlink = false,
                                posixMode = ReleaseArchiveEntry.MODE_DIR,
                                mtimeMillis = mtime
                            )
                        )
                    }
                    Files.isRegularFile(current, LinkOption.NOFOLLOW_LINKS) -> {
                        val file = current.toFile()
                        val data = file.readBytes()
                        val isExec = file.canExecute() ||
                            file.name.endsWith(".exe", ignoreCase = true) ||
                            file.name.endsWith(".sh", ignoreCase = true) ||
                            file.name.endsWith(".so", ignoreCase = true) ||
                            file.name.contains(".so.") ||
                            file.name.endsWith(".dylib", ignoreCase = true) ||
                            isExecutableHeader(data)
                        addEntry(
                            ReleaseArchiveEntry(
                                relativePath = archivePath,
                                data = data,
                                isDirectory = false,
                                isSymlink = false,
                                posixMode = if (isExec) ReleaseArchiveEntry.MODE_EXEC else ReleaseArchiveEntry.MODE_FILE,
                                mtimeMillis = mtime
                            )
                        )
                    }
                }
            }
        }
    }

    fun toByteArray(compressionLevel: Int = Deflater.DEFAULT_COMPRESSION): ByteArray {
        val localOut = ByteArrayOutputStream()
        val centralOut = ByteArrayOutputStream()
        var currentOffset = 0L

        for (entry in entries) {
            val nameBytes = entry.relativePath.toByteArray(Charsets.UTF_8)
            val rawData = if (entry.isSymlink) {
                (entry.symlinkTarget ?: entry.data.toString(Charsets.UTF_8)).toByteArray(Charsets.UTF_8)
            } else {
                entry.data
            }

            val crc = CRC32().apply { update(rawData) }.value
            var method = 0
            var compressedData = rawData

            if (!entry.isDirectory && !entry.isSymlink && rawData.isNotEmpty() && compressionLevel != 0) {
                val deflated = deflateRaw(rawData, compressionLevel)
                if (deflated.size < rawData.size) {
                    method = 8
                    compressedData = deflated
                }
            }

            val (dosTime, dosDate) = millisToDos(entry.mtimeMillis)
            val gpFlags = 0x0800 // UTF-8 filename flag
            val versionMadeBy = (3 shl 8) or 20 // UNIX (3), ZIP 2.0 (20)
            val versionNeeded = 20

            val localHeader = ByteBuffer.allocate(30 + nameBytes.size).order(ByteOrder.LITTLE_ENDIAN)
            localHeader.putInt(0x04034B50)
            localHeader.putShort(versionNeeded.toShort())
            localHeader.putShort(gpFlags.toShort())
            localHeader.putShort(method.toShort())
            localHeader.putShort(dosTime.toShort())
            localHeader.putShort(dosDate.toShort())
            localHeader.putInt(crc.toInt())
            localHeader.putInt(compressedData.size)
            localHeader.putInt(rawData.size)
            localHeader.putShort(nameBytes.size.toShort())
            localHeader.putShort(0)
            localHeader.put(nameBytes)

            var unixMode = entry.posixMode
            if (entry.isSymlink) {
                unixMode = ReleaseArchiveEntry.MODE_SYMLINK
            } else if (entry.isDirectory) {
                unixMode = ReleaseArchiveEntry.MODE_DIR
            } else if ((unixMode and 0xF000) == 0) {
                unixMode = 0x8000 or (unixMode and 0x0FFF)
            }
            val dosAttr = if (entry.isDirectory) 0x10 else 0x00
            val externalAttr = ((unixMode and 0xFFFF) shl 16) or dosAttr

            val centralHeader = ByteBuffer.allocate(46 + nameBytes.size).order(ByteOrder.LITTLE_ENDIAN)
            centralHeader.putInt(0x02014B50)
            centralHeader.putShort(versionMadeBy.toShort())
            centralHeader.putShort(versionNeeded.toShort())
            centralHeader.putShort(gpFlags.toShort())
            centralHeader.putShort(method.toShort())
            centralHeader.putShort(dosTime.toShort())
            centralHeader.putShort(dosDate.toShort())
            centralHeader.putInt(crc.toInt())
            centralHeader.putInt(compressedData.size)
            centralHeader.putInt(rawData.size)
            centralHeader.putShort(nameBytes.size.toShort())
            centralHeader.putShort(0)
            centralHeader.putShort(0)
            centralHeader.putShort(0)
            centralHeader.putShort(0)
            centralHeader.putInt(externalAttr)
            centralHeader.putInt(currentOffset.toInt())
            centralHeader.put(nameBytes)

            localOut.write(localHeader.array())
            localOut.write(compressedData)
            centralOut.write(centralHeader.array())
            currentOffset += localHeader.capacity() + compressedData.size
        }

        val centralBytes = centralOut.toByteArray()
        val eocd = ByteBuffer.allocate(22).order(ByteOrder.LITTLE_ENDIAN)
        eocd.putInt(0x06054B50)
        eocd.putShort(0)
        eocd.putShort(0)
        eocd.putShort(entries.size.toShort())
        eocd.putShort(entries.size.toShort())
        eocd.putInt(centralBytes.size)
        eocd.putInt(currentOffset.toInt())
        eocd.putShort(0)

        val result = ByteArrayOutputStream(localOut.size() + centralBytes.size + 22)
        localOut.writeTo(result)
        result.write(centralBytes)
        result.write(eocd.array())
        return result.toByteArray()
    }

    fun writeToFile(file: File, compressionLevel: Int = Deflater.DEFAULT_COMPRESSION) {
        file.parentFile?.mkdirs()
        file.writeBytes(toByteArray(compressionLevel))
    }

    companion object {
        private fun deflateRaw(input: ByteArray, level: Int): ByteArray {
            val deflater = Deflater(level.coerceIn(-1, 9), true)
            try {
                deflater.setInput(input)
                deflater.finish()
                val out = ByteArrayOutputStream(input.size)
                val buf = ByteArray(8192)
                while (!deflater.finished()) {
                    val n = deflater.deflate(buf)
                    if (n > 0) out.write(buf, 0, n) else if (deflater.needsInput()) break
                }
                return out.toByteArray()
            } finally {
                deflater.end()
            }
        }

        private fun millisToDos(millis: Long): Pair<Int, Int> {
            val cal = Calendar.getInstance().apply { time = Date(millis) }
            val year = cal.get(Calendar.YEAR).coerceAtLeast(1980)
            val month = cal.get(Calendar.MONTH) + 1
            val day = cal.get(Calendar.DAY_OF_MONTH)
            val hours = cal.get(Calendar.HOUR_OF_DAY)
            val minutes = cal.get(Calendar.MINUTE)
            val seconds = cal.get(Calendar.SECOND) / 2
            val dosTime = ((hours and 0x1F) shl 11) or ((minutes and 0x3F) shl 5) or (seconds and 0x1F)
            val dosDate = (((year - 1980) and 0x7F) shl 9) or ((month and 0x0F) shl 5) or (day and 0x1F)
            return dosTime to dosDate
        }

        private fun isExecutableHeader(data: ByteArray): Boolean {
            if (data.size < 4) return false
            if (data[0] == 0x7F.toByte() && data[1] == 'E'.code.toByte() && data[2] == 'L'.code.toByte() && data[3] == 'F'.code.toByte()) {
                return true
            }
            if (data[0] == 'M'.code.toByte() && data[1] == 'Z'.code.toByte()) return true
            if (data[0] == '#'.code.toByte() && data[1] == '!'.code.toByte()) return true
            val le = ByteBuffer.wrap(data, 0, 4).order(ByteOrder.LITTLE_ENDIAN).int.toLong() and 0xFFFFFFFFL
            return le == 0xFEEDFACFL || le == 0xFEEDFACEL || le == 0xCFFAEDFEL ||
                le == 0xCEFAEDFEL || le == 0xBEBAFECAL || le == 0xCAFEBABEL
        }
    }
}
