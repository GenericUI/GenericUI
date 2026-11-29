package com.nexustools.genericui.plugin.packaging.codecs

import java.nio.ByteBuffer
import java.nio.ByteOrder

/**
 * Pure JVM macOS Finder `.DS_Store` (`Bud1` Buddy Allocator + `DSDB` B-Tree) generator.
 * Configures the mounted DMG window in Icon View (`vstl=icnv`) with `<AppName>.app` positioned
 * at `(appIconX, appIconY)`, `Applications` symlink positioned at `(applicationsX, applicationsY)`,
 * and `.background` hidden below the window bounds.
 */
object FinderDsStoreBuilder {

    private data class DsRecord(
        val filename: String,
        val code: String,
        val type: String,
        val data: ByteArray
    )

    fun buildDmgDsStore(
        appBundleName: String,
        backgroundRelPath: String = ".background/background.png",
        windowWidth: Int = 600,
        windowHeight: Int = 400,
        iconSize: Int = 80,
        gridSpacing: Int = 100,
        textSize: Int = 13,
        appIconX: Int = 160,
        appIconY: Int = 200,
        applicationsX: Int = 440,
        applicationsY: Int = 200
    ): ByteArray {
        val safeBgPath = xmlEscape(backgroundRelPath)
        val icvpPlist = (
            "<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n" +
                "<!DOCTYPE plist PUBLIC \"-//Apple//DTD PLIST 1.0//EN\" \"http://www.apple.com/DTDs/PropertyList-1.0.dtd\">\n" +
                "<plist version=\"1.0\"><dict>" +
                "<key>backgroundType</key><integer>2</integer>" +
                "<key>backgroundImagePath</key><string>$safeBgPath</string>" +
                "<key>iconSize</key><real>${iconSize.toDouble()}</real>" +
                "<key>gridSpacing</key><real>${gridSpacing.toDouble()}</real>" +
                "<key>textSize</key><real>${textSize.toDouble()}</real>" +
                "<key>showIconPreview</key><true/>" +
                "</dict></plist>"
            ).toByteArray(Charsets.UTF_8)

        val bwspPlist = (
            "<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n" +
                "<!DOCTYPE plist PUBLIC \"-//Apple//DTD PLIST 1.0//EN\" \"http://www.apple.com/DTDs/PropertyList-1.0.dtd\">\n" +
                "<plist version=\"1.0\"><dict>" +
                "<key>WindowBounds</key><string>{{200, 120}, {$windowWidth, $windowHeight}}</string>" +
                "<key>ShowToolbar</key><false/>" +
                "<key>ShowSidebar</key><false/>" +
                "<key>ShowStatusBar</key><false/>" +
                "<key>ShowPathbar</key><false/>" +
                "</dict></plist>"
            ).toByteArray(Charsets.UTF_8)

        val records = listOf(
            DsRecord(".", "bwsp", "blob", bwspPlist),
            DsRecord(".", "icvp", "blob", icvpPlist),
            DsRecord(".", "vstl", "type", "icnv".toByteArray(Charsets.US_ASCII)),
            DsRecord(".background", "Iloc", "blob", encodeIloc(appIconX, windowHeight + 280)),
            DsRecord(appBundleName, "Iloc", "blob", encodeIloc(appIconX, appIconY)),
            DsRecord("Applications", "Iloc", "blob", encodeIloc(applicationsX, applicationsY))
        ).sortedWith { a, b ->
            val cmp = a.filename.lowercase().compareTo(b.filename.lowercase())
            if (cmp != 0) cmp else a.code.compareTo(b.code)
        }

        val serializedRecords = records.map { r ->
            val nameUtf16Be = r.filename.toByteArray(Charsets.UTF_16BE)
            val extraLen = if (r.type == "blob") 4 else 0
            val out = ByteArray(4 + nameUtf16Be.size + 8 + extraLen + r.data.size)
            val bb = ByteBuffer.wrap(out).order(ByteOrder.BIG_ENDIAN)
            bb.putInt(0, r.filename.length)
            System.arraycopy(nameUtf16Be, 0, out, 4, nameUtf16Be.size)
            System.arraycopy(r.code.toByteArray(Charsets.US_ASCII), 0, out, 4 + nameUtf16Be.size, 4)
            System.arraycopy(r.type.toByteArray(Charsets.US_ASCII), 0, out, 8 + nameUtf16Be.size, 4)
            if (r.type == "blob") {
                bb.putInt(12 + nameUtf16Be.size, r.data.size)
                System.arraycopy(r.data, 0, out, 16 + nameUtf16Be.size, r.data.size)
            } else {
                System.arraycopy(r.data, 0, out, 12 + nameUtf16Be.size, r.data.size)
            }
            out
        }

        // Leaf B-tree node (4096 bytes)
        val leafNode = ByteArray(4096)
        val leafBuf = ByteBuffer.wrap(leafNode).order(ByteOrder.BIG_ENDIAN)
        leafBuf.putInt(0, 0) // P = 0 (leaf node)
        leafBuf.putInt(4, serializedRecords.size)
        var recOffset = 8
        for (sr in serializedRecords) {
            System.arraycopy(sr, 0, leafNode, recOffset, sr.size)
            recOffset += sr.size
        }

        // DSDB superblock (32 bytes)
        val dsdb = ByteArray(32)
        val dsdbBuf = ByteBuffer.wrap(dsdb).order(ByteOrder.BIG_ENDIAN)
        dsdbBuf.putInt(0, 1) // Root block = 1
        dsdbBuf.putInt(4, 0) // Height = 0 (single leaf node)
        dsdbBuf.putInt(8, serializedRecords.size)
        dsdbBuf.putInt(12, 1) // Node count = 1
        dsdbBuf.putInt(16, 4096) // Page size

        // Buddy allocator TOC block (2048 bytes)
        val tocBlock = ByteArray(2048)
        val tocBuf = ByteBuffer.wrap(tocBlock).order(ByteOrder.BIG_ENDIAN)
        tocBuf.putInt(0, 3)
        tocBuf.putInt(4, 0)
        tocBuf.putInt(8, 0x00000045)
        tocBuf.putInt(12, 0x0000100C)
        tocBuf.putInt(16, 0x0000080B)

        val tocOffset = 8 + 256 * 4
        tocBuf.putInt(tocOffset, 1)
        tocBlock[tocOffset + 4] = 4
        System.arraycopy("DSDB".toByteArray(Charsets.US_ASCII), 0, tocBlock, tocOffset + 5, 4)
        tocBuf.putInt(tocOffset + 9, 0)

        // Assemble 8196-byte .DS_Store
        val fileBytes = ByteArray(4 + 0x2000)
        val fileBuf = ByteBuffer.wrap(fileBytes).order(ByteOrder.BIG_ENDIAN)
        fileBuf.putInt(0, 1)
        System.arraycopy("Bud1".toByteArray(Charsets.US_ASCII), 0, fileBytes, 4, 4)
        fileBuf.putInt(8, 0x0800)
        fileBuf.putInt(12, 0x0800)
        fileBuf.putInt(16, 0x0800)
        System.arraycopy(dsdb, 0, fileBytes, 4 + 0x0040, dsdb.size)
        System.arraycopy(tocBlock, 0, fileBytes, 4 + 0x0800, tocBlock.size)
        System.arraycopy(leafNode, 0, fileBytes, 4 + 0x1000, leafNode.size)
        return fileBytes
    }

    private fun encodeIloc(x: Int, y: Int): ByteArray {
        val out = ByteArray(16) { 0xFF.toByte() }
        val bb = ByteBuffer.wrap(out).order(ByteOrder.BIG_ENDIAN)
        bb.putInt(0, x)
        bb.putInt(4, y)
        bb.putInt(8, -1)
        bb.putInt(12, 0xFFFF0000.toInt())
        return out
    }

    private fun xmlEscape(s: String): String =
        s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")
}
