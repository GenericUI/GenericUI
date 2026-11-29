package com.nexustools.genericui.plugin.packaging.codecs

import com.nexustools.genericui.plugin.packaging.model.ReleaseArchiveEntry
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.util.zip.GZIPInputStream
import java.util.zip.GZIPOutputStream

/**
 * Pure JVM POSIX USTAR + GNU `././@LongLink` (`L`/`K`) + PAX (`x`/`g`) + GZIP TAR codec.
 */
object PosixTarArchiveCodec {

    fun encodeTar(entries: List<ReleaseArchiveEntry>): ByteArray {
        val out = ByteArrayOutputStream()
        for (entry in entries) {
            var relPath = entry.normalizedPath
            if (relPath.isEmpty()) continue
            if (entry.isDirectory && !relPath.endsWith("/")) {
                relPath += "/"
            }

            val pathBytes = relPath.toByteArray(Charsets.UTF_8)
            if (pathBytes.size > 100) {
                val longLinkData = pathBytes + byteArrayOf(0)
                out.write(
                    createHeaderBlock(
                        name = "././@LongLink",
                        mode = 0b110_100_100, // 0644
                        uid = 0,
                        gid = 0,
                        size = longLinkData.size.toLong(),
                        mtimeSec = entry.mtimeMillis / 1000L,
                        typeFlag = 'L',
                        linkName = ""
                    )
                )
                out.write(padTo512(longLinkData))
            }

            val linkTarget = entry.symlinkTarget ?: ""
            val linkBytes = linkTarget.toByteArray(Charsets.UTF_8)
            if (entry.isSymlink && linkBytes.size > 100) {
                val longTargetData = linkBytes + byteArrayOf(0)
                out.write(
                    createHeaderBlock(
                        name = "././@LongLink",
                        mode = 0b110_100_100,
                        uid = 0,
                        gid = 0,
                        size = longTargetData.size.toLong(),
                        mtimeSec = entry.mtimeMillis / 1000L,
                        typeFlag = 'K',
                        linkName = ""
                    )
                )
                out.write(padTo512(longTargetData))
            }

            val payload = if (entry.isDirectory || entry.isSymlink) ByteArray(0) else entry.data
            val typeFlag = when {
                entry.isSymlink -> '2'
                entry.isDirectory -> '5'
                else -> '0'
            }
            val header = createHeaderBlock(
                name = truncateUtf8(relPath, 100),
                mode = entry.posixMode and 0x0FFF, // 07777 octal
                uid = 0,
                gid = 0,
                size = payload.size.toLong(),
                mtimeSec = entry.mtimeMillis / 1000L,
                typeFlag = typeFlag,
                linkName = truncateUtf8(linkTarget, 100)
            )
            out.write(header)
            if (payload.isNotEmpty()) {
                out.write(padTo512(payload))
            }
        }
        out.write(ByteArray(1024)) // Two 512-byte EOF zero blocks
        return out.toByteArray()
    }

    fun encodeTarGz(entries: List<ReleaseArchiveEntry>): ByteArray {
        val tar = encodeTar(entries)
        val out = ByteArrayOutputStream()
        GZIPOutputStream(out).use { gz ->
            gz.write(tar)
        }
        return out.toByteArray()
    }

    fun decodeTar(tarOrGzBytes: ByteArray): List<ReleaseArchiveEntry> {
        val isGzip = tarOrGzBytes.size >= 2 &&
            tarOrGzBytes[0] == 0x1F.toByte() &&
            tarOrGzBytes[1] == 0x8B.toByte()
        val tar = if (isGzip) {
            GZIPInputStream(ByteArrayInputStream(tarOrGzBytes)).use { it.readBytes() }
        } else {
            tarOrGzBytes
        }

        val entries = mutableListOf<ReleaseArchiveEntry>()
        var offset = 0
        var nextLongName: String? = null
        var nextLongLink: String? = null

        while (offset + 512 <= tar.size) {
            val header = tar.copyOfRange(offset, offset + 512)
            offset += 512
            if (header.all { it == 0.toByte() }) break

            val rawName = readNullTerminated(header, 0, 100)
            val modeStr = readNullTerminated(header, 100, 8).trim()
            val sizeStr = readNullTerminated(header, 124, 12).trim()
            val mtimeStr = readNullTerminated(header, 136, 12).trim()
            val mode = modeStr.toIntOrNull(8) ?: 0
            val size = sizeStr.toLongOrNull(8)?.toInt() ?: 0
            val mtimeSec = mtimeStr.toLongOrNull(8) ?: 0L
            val typeByte = header[156].toInt() and 0xFF
            val typeFlag = if (typeByte == 0) '0' else typeByte.toChar()
            val rawLinkName = readNullTerminated(header, 157, 100)
            val prefix = readNullTerminated(header, 345, 155)

            val dataSlice = if (size > 0 && offset + size <= tar.size) {
                tar.copyOfRange(offset, offset + size)
            } else {
                ByteArray(0)
            }
            offset += ((size + 511) / 512) * 512

            when (typeFlag) {
                'L' -> {
                    nextLongName = readNullTerminated(dataSlice, 0, dataSlice.size)
                    continue
                }
                'K' -> {
                    nextLongLink = readNullTerminated(dataSlice, 0, dataSlice.size)
                    continue
                }
                'x', 'g' -> {
                    val paxText = dataSlice.toString(Charsets.UTF_8)
                    for (line in paxText.split('\n')) {
                        val sp = line.indexOf(' ')
                        if (sp > 0) {
                            val kv = line.substring(sp + 1)
                            when {
                                kv.startsWith("path=") -> nextLongName = kv.removePrefix("path=")
                                kv.startsWith("linkpath=") -> nextLongLink = kv.removePrefix("linkpath=")
                            }
                        }
                    }
                    continue
                }
            }

            val fullName = nextLongName ?: if (prefix.isNotEmpty()) "$prefix/$rawName" else rawName
            val linkTarget = nextLongLink ?: rawLinkName
            nextLongName = null
            nextLongLink = null

            val isDirectory = typeFlag == '5' || fullName.endsWith("/")
            val isSymlink = typeFlag == '2'
            val normalizedMode = when {
                isSymlink -> ReleaseArchiveEntry.MODE_SYMLINK
                isDirectory -> 0x4000 or (if (mode != 0) mode and 0x0FFF else 0b111_101_101)
                else -> 0x8000 or (if (mode != 0) mode and 0x0FFF else 0b110_100_100)
            }

            entries.add(
                ReleaseArchiveEntry(
                    relativePath = fullName,
                    data = dataSlice,
                    isDirectory = isDirectory,
                    isSymlink = isSymlink,
                    symlinkTarget = if (isSymlink) linkTarget else null,
                    posixMode = normalizedMode,
                    mtimeMillis = mtimeSec * 1000L
                )
            )
        }
        return entries
    }

    private fun createHeaderBlock(
        name: String,
        mode: Int,
        uid: Int,
        gid: Int,
        size: Long,
        mtimeSec: Long,
        typeFlag: Char,
        linkName: String
    ): ByteArray {
        val header = ByteArray(512)
        writeAsciiOrUtf8(header, 0, 100, name)
        writeAscii(header, 100, 8, mode.toString(8).padStart(7, '0') + "\u0000")
        writeAscii(header, 108, 8, uid.toString(8).padStart(7, '0') + "\u0000")
        writeAscii(header, 116, 8, gid.toString(8).padStart(7, '0') + "\u0000")
        writeAscii(header, 124, 12, size.toString(8).padStart(11, '0') + "\u0000")
        writeAscii(header, 136, 12, mtimeSec.coerceAtLeast(0L).toString(8).padStart(11, '0') + "\u0000")
        writeAscii(header, 148, 8, "        ")
        header[156] = typeFlag.code.toByte()
        writeAsciiOrUtf8(header, 157, 100, linkName)
        writeAscii(header, 257, 6, "ustar\u0000")
        writeAscii(header, 263, 2, "00")
        writeAscii(header, 265, 32, "root")
        writeAscii(header, 297, 32, "root")

        var chksum = 0
        for (b in header) {
            chksum += (b.toInt() and 0xFF)
        }
        writeAscii(header, 148, 8, chksum.toString(8).padStart(6, '0') + "\u0000 ")
        return header
    }

    private fun padTo512(data: ByteArray): ByteArray {
        val rem = data.size % 512
        if (rem == 0) return data
        return data + ByteArray(512 - rem)
    }

    private fun writeAscii(dst: ByteArray, offset: Int, maxLen: Int, value: String) {
        val bytes = value.toByteArray(Charsets.US_ASCII)
        val count = minOf(bytes.size, maxLen)
        System.arraycopy(bytes, 0, dst, offset, count)
    }

    private fun writeAsciiOrUtf8(dst: ByteArray, offset: Int, maxLen: Int, value: String) {
        val bytes = value.toByteArray(Charsets.UTF_8)
        val count = minOf(bytes.size, maxLen)
        System.arraycopy(bytes, 0, dst, offset, count)
    }

    private fun truncateUtf8(str: String, maxBytes: Int): String {
        val bytes = str.toByteArray(Charsets.UTF_8)
        if (bytes.size <= maxBytes) return str
        return String(bytes, 0, maxBytes, Charsets.UTF_8)
    }

    private fun readNullTerminated(buf: ByteArray, offset: Int, maxLen: Int): String {
        val end = minOf(buf.size, offset + maxLen)
        var len = 0
        while (offset + len < end && buf[offset + len] != 0.toByte()) {
            len++
        }
        return String(buf, offset, len, Charsets.UTF_8)
    }
}
