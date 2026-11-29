package com.nexustools.genericui.plugin.packaging.codecs

import java.io.ByteArrayOutputStream

/**
 * Pure JVM UNIX `ar` archive writer (`!<arch>\n`) with 60-byte ASCII headers and even-byte
 * `\n` padding, used for building Debian `.deb` packages.
 */
class UnixArArchiveWriter {
    private data class ArMember(
        val name: String,
        val data: ByteArray,
        val mode: Int,
        val mtimeSec: Long
    )

    private val members = mutableListOf<ArMember>()

    fun addMember(
        name: String,
        data: ByteArray,
        mode: Int = 0x81A4, // 0100644
        mtimeMillis: Long = System.currentTimeMillis()
    ) {
        members.add(ArMember(name, data, mode, mtimeMillis / 1000L))
    }

    fun toByteArray(): ByteArray {
        val out = ByteArrayOutputStream()
        out.write("!<arch>\n".toByteArray(Charsets.US_ASCII))
        for (member in members) {
            val header = ByteArray(60) { 0x20 } // ASCII spaces
            val cleanName = member.name.take(16).padEnd(16, ' ')
            System.arraycopy(cleanName.toByteArray(Charsets.US_ASCII), 0, header, 0, 16)
            System.arraycopy(member.mtimeSec.toString().take(12).padEnd(12, ' ').toByteArray(Charsets.US_ASCII), 0, header, 16, 12)
            System.arraycopy("0".padEnd(6, ' ').toByteArray(Charsets.US_ASCII), 0, header, 28, 6)
            System.arraycopy("0".padEnd(6, ' ').toByteArray(Charsets.US_ASCII), 0, header, 34, 6)
            System.arraycopy(member.mode.toString(8).take(8).padEnd(8, ' ').toByteArray(Charsets.US_ASCII), 0, header, 40, 8)
            System.arraycopy(member.data.size.toString().take(10).padEnd(10, ' ').toByteArray(Charsets.US_ASCII), 0, header, 48, 10)
            header[58] = 0x60 // '`'
            header[59] = 0x0A // '\n'

            out.write(header)
            out.write(member.data)
            if (member.data.size % 2 != 0) {
                out.write('\n'.code)
            }
        }
        return out.toByteArray()
    }
}
