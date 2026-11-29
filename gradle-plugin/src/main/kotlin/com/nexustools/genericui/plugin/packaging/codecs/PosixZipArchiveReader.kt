package com.nexustools.genericui.plugin.packaging.codecs

import com.nexustools.genericui.plugin.packaging.model.ReleaseArchiveEntry
import java.io.ByteArrayOutputStream
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.file.Files
import java.nio.file.Paths
import java.util.Calendar
import java.util.zip.Inflater

/**
 * Pure JVM ZIP archive reader and extractor supporting STORE, DEFLATE, UTF-8 filenames,
 * UNIX permissions (`externalAttr` high 16 bits), and symbolic links (`0120000`).
 */
object PosixZipArchiveReader {

    fun readEntries(zipBytes: ByteArray): List<ReleaseArchiveEntry> {
        val buf = ByteBuffer.wrap(zipBytes).order(ByteOrder.LITTLE_ENDIAN)
        var eocdOffset = -1
        val minEocdOffset = (zipBytes.size - 65557).coerceAtLeast(0)
        for (i in (zipBytes.size - 22) downTo minEocdOffset) {
            if (buf.getInt(i) == 0x06054B50) {
                eocdOffset = i
                break
            }
        }
        require(eocdOffset >= 0) {
            "Invalid ZIP archive: End of Central Directory (EOCD) signature not found."
        }

        val totalEntries = buf.getShort(eocdOffset + 10).toInt() and 0xFFFF
        val centralDirSize = buf.getInt(eocdOffset + 12).toLong() and 0xFFFFFFFFL
        val centralDirOffset = buf.getInt(eocdOffset + 16).toLong() and 0xFFFFFFFFL
        val zipBaseOffset = (eocdOffset - centralDirSize - centralDirOffset).coerceAtLeast(0L).toInt()

        val entries = ArrayList<ReleaseArchiveEntry>(totalEntries)
        var ptr = centralDirOffset.toInt() + zipBaseOffset

        for (i in 0 until totalEntries) {
            if (ptr >= eocdOffset) break
            val sig = buf.getInt(ptr)
            require(sig == 0x02014B50) { "Invalid Central Directory header signature at offset $ptr" }

            val versionMadeBy = buf.getShort(ptr + 4).toInt() and 0xFFFF
            val method = buf.getShort(ptr + 10).toInt() and 0xFFFF
            val dosTime = buf.getShort(ptr + 12).toInt() and 0xFFFF
            val dosDate = buf.getShort(ptr + 14).toInt() and 0xFFFF
            val compressedSize = buf.getInt(ptr + 20)
            val nameLen = buf.getShort(ptr + 28).toInt() and 0xFFFF
            val extraLen = buf.getShort(ptr + 30).toInt() and 0xFFFF
            val commentLen = buf.getShort(ptr + 32).toInt() and 0xFFFF
            val externalAttr = buf.getInt(ptr + 38)
            val localHeaderOffset = buf.getInt(ptr + 42) + zipBaseOffset

            val fileName = String(zipBytes, ptr + 46, nameLen, Charsets.UTF_8)
            ptr += 46 + nameLen + extraLen + commentLen

            require(buf.getInt(localHeaderOffset) == 0x04034B50) {
                "Invalid Local File Header signature at offset $localHeaderOffset"
            }
            val localNameLen = buf.getShort(localHeaderOffset + 26).toInt() and 0xFFFF
            val localExtraLen = buf.getShort(localHeaderOffset + 28).toInt() and 0xFFFF
            val dataStart = localHeaderOffset + 30 + localNameLen + localExtraLen
            val compressedSlice = zipBytes.copyOfRange(dataStart, dataStart + compressedSize)

            val uncompressed = when (method) {
                0 -> compressedSlice
                8 -> inflateRaw(compressedSlice)
                else -> error("Unsupported ZIP compression method $method for entry $fileName")
            }

            val hostOs = (versionMadeBy ushr 8) and 0xFF
            val unixMode = if (hostOs == 3) (externalAttr ushr 16) and 0xFFFF else 0
            val isSymlink = (unixMode and 0xF000) == 0xA000 // 0120000
            val isDirectory = fileName.endsWith("/") ||
                (unixMode and 0xF000) == 0x4000 || // 0040000
                (!isSymlink && (externalAttr and 0x10) != 0)

            val mode = when {
                unixMode != 0 -> unixMode
                isDirectory -> ReleaseArchiveEntry.MODE_DIR
                else -> ReleaseArchiveEntry.MODE_FILE
            }

            entries.add(
                ReleaseArchiveEntry(
                    relativePath = fileName,
                    data = uncompressed,
                    isDirectory = isDirectory,
                    isSymlink = isSymlink,
                    symlinkTarget = if (isSymlink) uncompressed.toString(Charsets.UTF_8) else null,
                    posixMode = mode,
                    mtimeMillis = dosToMillis(dosDate, dosTime)
                )
            )
        }
        return entries
    }

    fun extractToDirectory(
        zipBytes: ByteArray,
        destDir: File,
        stripTopLevelDir: Boolean = false
    ) {
        val entries = readEntries(zipBytes)
        var commonPrefix = ""
        if (stripTopLevelDir && entries.isNotEmpty()) {
            val firstSlash = entries[0].relativePath.indexOf('/')
            if (firstSlash > 0) {
                val candidate = entries[0].relativePath.substring(0, firstSlash + 1)
                if (entries.all { it.relativePath.startsWith(candidate) }) {
                    commonPrefix = candidate
                }
            }
        }
        destDir.mkdirs()
        for (entry in entries) {
            val rel = if (commonPrefix.isNotEmpty()) entry.relativePath.removePrefix(commonPrefix) else entry.relativePath
            val cleanRel = rel.trimStart('/')
            if (cleanRel.isEmpty()) continue
            val targetFile = File(destDir, cleanRel)
            when {
                entry.isDirectory -> targetFile.mkdirs()
                entry.isSymlink && entry.symlinkTarget != null -> {
                    targetFile.parentFile?.mkdirs()
                    try {
                        Files.deleteIfExists(targetFile.toPath())
                        Files.createSymbolicLink(targetFile.toPath(), Paths.get(entry.symlinkTarget))
                    } catch (_: Throwable) {
                        targetFile.writeBytes(entry.data)
                    }
                }
                else -> {
                    targetFile.parentFile?.mkdirs()
                    targetFile.writeBytes(entry.data)
                    if ((entry.posixMode and 0b001_001_001) != 0) {
                        targetFile.setExecutable(true, false)
                    }
                }
            }
        }
    }

    private fun inflateRaw(compressed: ByteArray): ByteArray {
        val inflater = Inflater(true)
        try {
            inflater.setInput(compressed)
            val out = ByteArrayOutputStream(compressed.size * 2)
            val buf = ByteArray(8192)
            while (!inflater.finished()) {
                val n = inflater.inflate(buf)
                if (n > 0) out.write(buf, 0, n) else if (inflater.needsInput() || inflater.needsDictionary()) break
            }
            return out.toByteArray()
        } finally {
            inflater.end()
        }
    }

    private fun dosToMillis(dosDate: Int, dosTime: Int): Long {
        val year = ((dosDate ushr 9) and 0x7F) + 1980
        val month = ((dosDate ushr 5) and 0x0F).coerceAtLeast(1) - 1
        val day = (dosDate and 0x1F).coerceAtLeast(1)
        val hours = (dosTime ushr 11) and 0x1F
        val minutes = (dosTime ushr 5) and 0x3F
        val seconds = (dosTime and 0x1F) * 2
        return Calendar.getInstance().apply {
            set(year, month, day, hours, minutes, seconds)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
    }
}
