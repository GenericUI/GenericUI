package com.nexustools.genericui.plugin.packaging.codecs

import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.Base64
import java.util.zip.CRC32
import java.util.zip.Deflater

/**
 * Pure JVM Apple Universal Disk Image Format (UDIF `.dmg`) writer.
 * Compresses an HFS+ volume into 1 MiB (2048-sector) `BT_ZERO` (`0x00000002`) / `BT_ZLIB` (`0x80000005`)
 * chunks, generates the XML plist `mish` `blkx` descriptor table, and appends the 512-byte `koly` trailer
 * with CRC-32 data-fork & master checksums.
 */
object UdifDmgWriter {

    private const val SECTOR_SIZE = 512
    private const val CHUNK_SECTORS = 2048 // 1 MiB

    private data class BlkxEntry(
        val entryType: Int,
        val sectorNumber: Long,
        val sectorCount: Long,
        val compressedOffset: Long,
        val compressedLength: Long
    )

    fun buildDmgFromHfsVolume(hfsVolume: ByteArray, volumeName: String = "Disk Image"): ByteArray {
        val totalSectors = (hfsVolume.size + SECTOR_SIZE - 1) / SECTOR_SIZE
        val paddedVolume = if (hfsVolume.size == totalSectors * SECTOR_SIZE) {
            hfsVolume
        } else {
            ByteArray(totalSectors * SECTOR_SIZE).also {
                System.arraycopy(hfsVolume, 0, it, 0, hfsVolume.size)
            }
        }

        val dataForkOut = ByteArrayOutputStream()
        val blkxEntries = mutableListOf<BlkxEntry>()
        var currentCompressedOffset = 0L

        var sector = 0
        while (sector < totalSectors) {
            val count = minOf(CHUNK_SECTORS, totalSectors - sector)
            val byteStart = sector * SECTOR_SIZE
            val byteEnd = (sector + count) * SECTOR_SIZE
            val slice = paddedVolume.copyOfRange(byteStart, byteEnd)

            val isAllZero = slice.all { it == 0.toByte() }
            if (isAllZero) {
                blkxEntries.add(
                    BlkxEntry(
                        entryType = 0x00000002, // BT_ZERO
                        sectorNumber = sector.toLong(),
                        sectorCount = count.toLong(),
                        compressedOffset = currentCompressedOffset,
                        compressedLength = 0L
                    )
                )
            } else {
                val deflated = deflateZlib(slice)
                dataForkOut.write(deflated)
                blkxEntries.add(
                    BlkxEntry(
                        entryType = 0x80000005.toInt(), // BT_ZLIB
                        sectorNumber = sector.toLong(),
                        sectorCount = count.toLong(),
                        compressedOffset = currentCompressedOffset,
                        compressedLength = deflated.size.toLong()
                    )
                )
                currentCompressedOffset += deflated.size.toLong()
            }
            sector += CHUNK_SECTORS
        }

        blkxEntries.add(
            BlkxEntry(
                entryType = 0xFFFFFFFF.toInt(), // Terminator
                sectorNumber = totalSectors.toLong(),
                sectorCount = 0L,
                compressedOffset = currentCompressedOffset,
                compressedLength = 0L
            )
        )

        val dataFork = dataForkOut.toByteArray()
        val dataForkCrc = CRC32().apply { update(dataFork) }.value.toInt()

        val mishBytes = ByteArray(204 + blkxEntries.size * 40)
        val mish = ByteBuffer.wrap(mishBytes).order(ByteOrder.BIG_ENDIAN)
        System.arraycopy("mish".toByteArray(Charsets.US_ASCII), 0, mishBytes, 0, 4)
        mish.putInt(4, 1) // Version = 1
        mish.putLong(8, 0L)
        mish.putLong(16, totalSectors.toLong())
        mish.putLong(24, 0L)
        mish.putInt(32, CHUNK_SECTORS)
        mish.putInt(36, 0)
        mish.putInt(64, 2) // CRC32
        mish.putInt(68, 32)
        mish.putInt(72, dataForkCrc)
        mish.putInt(200, blkxEntries.size)

        for (i in blkxEntries.indices) {
            val e = blkxEntries[i]
            val off = 204 + i * 40
            mish.putInt(off, e.entryType)
            mish.putInt(off + 4, 0)
            mish.putLong(off + 8, e.sectorNumber)
            mish.putLong(off + 16, e.sectorCount)
            mish.putLong(off + 24, e.compressedOffset)
            mish.putLong(off + 32, e.compressedLength)
        }

        val mishBase64 = Base64.getEncoder().encodeToString(mishBytes)
        val safeVolName = volumeName.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")
        val xmlPlist = listOf(
            "<?xml version=\"1.0\" encoding=\"UTF-8\"?>",
            "<!DOCTYPE plist PUBLIC \"-//Apple//DTD PLIST 1.0//EN\" \"http://www.apple.com/DTDs/PropertyList-1.0.dtd\">",
            "<plist version=\"1.0\">",
            "<dict>",
            "  <key>resource-fork</key>",
            "  <dict>",
            "    <key>blkx</key>",
            "    <array>",
            "      <dict>",
            "        <key>Attributes</key>",
            "        <string>0x0050</string>",
            "        <key>CFName</key>",
            "        <string>$safeVolName (Apple_HFS : 0)</string>",
            "        <key>Data</key>",
            "        <data>$mishBase64</data>",
            "        <key>ID</key>",
            "        <string>-1</string>",
            "        <key>Name</key>",
            "        <string>$safeVolName (Apple_HFS : 0)</string>",
            "      </dict>",
            "    </array>",
            "  </dict>",
            "</dict>",
            "</plist>\n"
        ).joinToString("\n").toByteArray(Charsets.UTF_8)

        val kolyBytes = ByteArray(512)
        val koly = ByteBuffer.wrap(kolyBytes).order(ByteOrder.BIG_ENDIAN)
        System.arraycopy("koly".toByteArray(Charsets.US_ASCII), 0, kolyBytes, 0, 4)
        koly.putInt(4, 4) // Version = 4
        koly.putInt(8, 512) // HeaderSize = 512
        koly.putInt(12, 1) // Flags = 1 (flattened)
        koly.putLong(16, 0L)
        koly.putLong(24, 0L)
        koly.putLong(32, dataFork.size.toLong())
        koly.putLong(40, 0L)
        koly.putLong(48, 0L)
        koly.putInt(56, 1)
        koly.putInt(60, 1)
        koly.putInt(80, 2) // CRC32
        koly.putInt(84, 32)
        koly.putInt(88, dataForkCrc)
        koly.putLong(216, dataFork.size.toLong())
        koly.putLong(224, xmlPlist.size.toLong())

        val mishCrc = CRC32().apply { update(mishBytes, 200, mishBytes.size - 200) }.value.toInt()
        koly.putInt(352, 2)
        koly.putInt(356, 32)
        koly.putInt(360, mishCrc)
        koly.putInt(488, 1)
        koly.putLong(492, totalSectors.toLong())

        val out = ByteArrayOutputStream(dataFork.size + xmlPlist.size + 512)
        out.write(dataFork)
        out.write(xmlPlist)
        out.write(kolyBytes)
        return out.toByteArray()
    }

    private fun deflateZlib(input: ByteArray): ByteArray {
        val deflater = Deflater(6, false)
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
}
