package com.nexustools.genericui.plugin.packaging.codecs

import com.nexustools.genericui.plugin.packaging.model.ReleaseArchiveEntry
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.util.zip.GZIPInputStream
import java.util.zip.GZIPOutputStream

/**
 * Pure JVM SVR4 CRC/newc (`070701`) CPIO archive writer & reader used for RPM payloads and initramfs.
 */
object CpioNewcWriter {

    private const val MAGIC = "070701"
    private const val TRAILER_NAME = "TRAILER!!!"

    fun encodeCpio(entries: List<ReleaseArchiveEntry>): ByteArray {
        val out = ByteArrayOutputStream()
        var ino = 1
        for (entry in entries) {
            val cleanPath = entry.normalizedPath.trimStart('/')
            if (cleanPath.isEmpty()) continue
            val payload = when {
                entry.isDirectory -> ByteArray(0)
                entry.isSymlink -> (entry.symlinkTarget ?: entry.data.toString(Charsets.UTF_8)).toByteArray(Charsets.UTF_8)
                else -> entry.data
            }
            val mode = when {
                entry.isSymlink -> ReleaseArchiveEntry.MODE_SYMLINK
                entry.isDirectory -> ReleaseArchiveEntry.MODE_DIR
                else -> entry.posixMode
            }
            writeRecord(
                out = out,
                ino = ino++,
                mode = mode,
                nlink = if (entry.isDirectory) 2 else 1,
                mtimeSec = entry.mtimeMillis / 1000L,
                name = cleanPath,
                data = payload
            )
        }
        writeRecord(
            out = out,
            ino = 0,
            mode = 0,
            nlink = 1,
            mtimeSec = 0L,
            name = TRAILER_NAME,
            data = ByteArray(0)
        )
        return out.toByteArray()
    }

    fun encodeCpioGz(entries: List<ReleaseArchiveEntry>): ByteArray {
        val cpio = encodeCpio(entries)
        val out = ByteArrayOutputStream()
        GZIPOutputStream(out).use { it.write(cpio) }
        return out.toByteArray()
    }

    fun decodeCpio(cpioOrGzBytes: ByteArray): List<ReleaseArchiveEntry> {
        val isGzip = cpioOrGzBytes.size >= 2 &&
            cpioOrGzBytes[0] == 0x1F.toByte() &&
            cpioOrGzBytes[1] == 0x8B.toByte()
        val raw = if (isGzip) {
            GZIPInputStream(ByteArrayInputStream(cpioOrGzBytes)).use { it.readBytes() }
        } else {
            cpioOrGzBytes
        }

        val result = mutableListOf<ReleaseArchiveEntry>()
        var offset = 0
        while (offset + 110 <= raw.size) {
            val magic = String(raw, offset, 6, Charsets.US_ASCII)
            require(magic == MAGIC) { "Invalid CPIO newc magic '$magic' at offset $offset" }
            val mode = parseHex8(raw, offset + 14)
            val mtimeSec = parseHex8Long(raw, offset + 46)
            val fileSize = parseHex8(raw, offset + 54)
            val nameSize = parseHex8(raw, offset + 94)

            val nameStart = offset + 110
            val nameEnd = nameStart + nameSize
            require(nameEnd <= raw.size) { "Truncated CPIO filename at offset $offset" }
            val name = String(raw, nameStart, (nameSize - 1).coerceAtLeast(0), Charsets.UTF_8)
            var dataStart = align4(nameEnd)
            val dataEnd = dataStart + fileSize
            require(dataEnd <= raw.size) { "Truncated CPIO data for $name at offset $dataStart" }
            val data = if (fileSize > 0) raw.copyOfRange(dataStart, dataEnd) else ByteArray(0)
            offset = align4(dataEnd)

            if (name == TRAILER_NAME) break
            val isDir = (mode and 0xF000) == 0x4000
            val isSymlink = (mode and 0xF000) == 0xA000
            result.add(
                ReleaseArchiveEntry(
                    relativePath = name,
                    data = data,
                    isDirectory = isDir,
                    isSymlink = isSymlink,
                    symlinkTarget = if (isSymlink) data.toString(Charsets.UTF_8) else null,
                    posixMode = mode,
                    mtimeMillis = mtimeSec * 1000L
                )
            )
        }
        return result
    }

    private fun writeRecord(
        out: ByteArrayOutputStream,
        ino: Int,
        mode: Int,
        nlink: Int,
        mtimeSec: Long,
        name: String,
        data: ByteArray
    ) {
        val nameBytes = (name + "\u0000").toByteArray(Charsets.UTF_8)
        val header = buildString(110) {
            append(MAGIC)
            append(hex8(ino))
            append(hex8(mode))
            append(hex8(0)) // uid
            append(hex8(0)) // gid
            append(hex8(nlink))
            append(hex8(mtimeSec.coerceAtLeast(0L).toInt()))
            append(hex8(data.size))
            append(hex8(0)) // devmajor
            append(hex8(0)) // devminor
            append(hex8(0)) // rdevmajor
            append(hex8(0)) // rdevminor
            append(hex8(nameBytes.size))
            append(hex8(0)) // check
        }.toByteArray(Charsets.US_ASCII)

        out.write(header)
        out.write(nameBytes)
        val headerAndNamePad = (4 - ((110 + nameBytes.size) % 4)) % 4
        if (headerAndNamePad > 0) out.write(ByteArray(headerAndNamePad))

        if (data.isNotEmpty()) {
            out.write(data)
            val dataPad = (4 - (data.size % 4)) % 4
            if (dataPad > 0) out.write(ByteArray(dataPad))
        }
    }

    private fun hex8(value: Int): String =
        (value.toLong() and 0xFFFFFFFFL).toString(16).padStart(8, '0')

    private fun parseHex8(raw: ByteArray, offset: Int): Int =
        String(raw, offset, 8, Charsets.US_ASCII).toLong(16).toInt()

    private fun parseHex8Long(raw: ByteArray, offset: Int): Long =
        String(raw, offset, 8, Charsets.US_ASCII).toLong(16)

    private fun align4(v: Int): Int = (v + 3) and -4
}
