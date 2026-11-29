package com.nexustools.genericui.plugin.packaging.codecs

import com.nexustools.genericui.plugin.GenericUiDefaultIconProvider
import java.awt.RenderingHints
import java.awt.image.BufferedImage
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import javax.imageio.ImageIO

/**
 * Pure JVM Windows Portable Executable (PE32 `0x10B` / PE32+ `0x20B`) resource editor.
 * Injects or replaces `RT_ICON` (3), `RT_GROUP_ICON` (14), and `RT_VERSION` (16 `VS_VERSIONINFO`)
 * inside `.rsrc` without requiring external Windows SDK tools (`rc.exe` / `windres`).
 */
object PeResourceEditor {

    private data class IcoEntry(
        val width: Int,
        val height: Int,
        val colorCount: Int,
        val planes: Int,
        val bitCount: Int,
        val imageData: ByteArray
    )

    fun applyResources(
        exeBytes: ByteArray,
        iconBytes: ByteArray?,
        productName: String,
        fileDescription: String,
        fileVersion: String,
        companyName: String,
        legalCopyright: String,
        originalFilename: String
    ): ByteArray {
        if (exeBytes.size < 0x40) return exeBytes
        val buf = ByteBuffer.wrap(exeBytes).order(ByteOrder.LITTLE_ENDIAN)
        if ((buf.getShort(0).toInt() and 0xFFFF) != 0x5A4D) return exeBytes

        val peOffset = buf.getInt(0x3C)
        if (peOffset < 0 || peOffset + 24 > exeBytes.size || buf.getInt(peOffset) != 0x00004550) {
            return exeBytes
        }

        val numSections = buf.getShort(peOffset + 6).toInt() and 0xFFFF
        val sizeOfOptionalHeader = buf.getShort(peOffset + 20).toInt() and 0xFFFF
        val optionalHeaderOffset = peOffset + 24
        if (optionalHeaderOffset + sizeOfOptionalHeader > exeBytes.size) return exeBytes

        val magic = buf.getShort(optionalHeaderOffset).toInt() and 0xFFFF
        val isPe32Plus = magic == 0x020B
        val sectionAlignment = buf.getInt(optionalHeaderOffset + 32)
        val fileAlignment = buf.getInt(optionalHeaderOffset + 36)
        val dataDirectoryOffset = optionalHeaderOffset + (if (isPe32Plus) 112 else 96)
        val resourceDirEntryOffset = dataDirectoryOffset + 2 * 8 // IMAGE_DIRECTORY_ENTRY_RESOURCE

        val sectionTableOffset = optionalHeaderOffset + sizeOfOptionalHeader
        var maxVirtualEnd = 0
        var rsrcSectionIndex = -1

        for (i in 0 until numSections) {
            val secOff = sectionTableOffset + i * 40
            if (secOff + 40 > exeBytes.size) break
            val name = String(exeBytes, secOff, 8, Charsets.US_ASCII).trimEnd('\u0000')
            val virtualSize = buf.getInt(secOff + 8)
            val virtualAddress = buf.getInt(secOff + 12)
            val sizeOfRawData = buf.getInt(secOff + 16)

            val vEnd = alignUp(virtualAddress + maxOf(virtualSize, sizeOfRawData), sectionAlignment)
            if (vEnd > maxVirtualEnd) maxVirtualEnd = vEnd
            if (name == ".rsrc" && i == numSections - 1) {
                rsrcSectionIndex = i
            }
        }

        val icoBuf = ensureMultiResIcoBytes(iconBytes)
        val (grpIconDir, icons) = parseIcoForPeResource(icoBuf)
        val versionInfoBuf = buildVsVersionInfo(
            productName = productName,
            fileDescription = fileDescription,
            fileVersion = fileVersion,
            companyName = companyName,
            legalCopyright = legalCopyright,
            originalFilename = originalFilename
        )

        var targetRva = maxVirtualEnd
        var baseExe = exeBytes

        if (rsrcSectionIndex >= 0) {
            val secOff = sectionTableOffset + rsrcSectionIndex * 40
            targetRva = buf.getInt(secOff + 12)
            val rawPtr = buf.getInt(secOff + 20)
            baseExe = exeBytes.copyOfRange(0, rawPtr.coerceIn(0, exeBytes.size))
        }

        val rsrcPayload = buildResourceSectionPayload(targetRva, icons, grpIconDir, versionInfoBuf)
        val alignedRawSize = alignUp(rsrcPayload.size, fileAlignment)
        val paddedRsrc = ByteArray(alignedRawSize)
        System.arraycopy(rsrcPayload, 0, paddedRsrc, 0, rsrcPayload.size)

        if (rsrcSectionIndex >= 0) {
            val outBytes = ByteArray(baseExe.size + paddedRsrc.size)
            System.arraycopy(baseExe, 0, outBytes, 0, baseExe.size)
            System.arraycopy(paddedRsrc, 0, outBytes, baseExe.size, paddedRsrc.size)
            val outBuf = ByteBuffer.wrap(outBytes).order(ByteOrder.LITTLE_ENDIAN)
            val secOff = sectionTableOffset + rsrcSectionIndex * 40
            outBuf.putInt(secOff + 8, rsrcPayload.size) // VirtualSize
            outBuf.putInt(secOff + 16, alignedRawSize) // SizeOfRawData
            outBuf.putInt(resourceDirEntryOffset, targetRva)
            outBuf.putInt(resourceDirEntryOffset + 4, rsrcPayload.size)
            val newSizeOfImage = alignUp(targetRva + rsrcPayload.size, sectionAlignment)
            outBuf.putInt(optionalHeaderOffset + 56, newSizeOfImage)
            outBuf.putInt(optionalHeaderOffset + 64, 0) // Clear PE CheckSum
            return outBytes
        }

        val newSecHeaderOffset = sectionTableOffset + numSections * 40
        val sizeOfHeaders = buf.getInt(optionalHeaderOffset + 60)
        if (newSecHeaderOffset + 40 > sizeOfHeaders) {
            return exeBytes
        }

        val alignedExeLen = alignUp(exeBytes.size, fileAlignment)
        val outBytes = ByteArray(alignedExeLen + paddedRsrc.size)
        System.arraycopy(exeBytes, 0, outBytes, 0, exeBytes.size)
        System.arraycopy(paddedRsrc, 0, outBytes, alignedExeLen, paddedRsrc.size)

        val outBuf = ByteBuffer.wrap(outBytes).order(ByteOrder.LITTLE_ENDIAN)
        System.arraycopy(".rsrc\u0000\u0000\u0000".toByteArray(Charsets.US_ASCII), 0, outBytes, newSecHeaderOffset, 8)
        outBuf.putInt(newSecHeaderOffset + 8, rsrcPayload.size)
        outBuf.putInt(newSecHeaderOffset + 12, targetRva)
        outBuf.putInt(newSecHeaderOffset + 16, alignedRawSize)
        outBuf.putInt(newSecHeaderOffset + 20, alignedExeLen)
        outBuf.putInt(newSecHeaderOffset + 36, 0x40000040) // CNT_INITIALIZED_DATA | MEM_READ

        outBuf.putShort(peOffset + 6, (numSections + 1).toShort())
        outBuf.putInt(resourceDirEntryOffset, targetRva)
        outBuf.putInt(resourceDirEntryOffset + 4, rsrcPayload.size)
        val newSizeOfImage = alignUp(targetRva + rsrcPayload.size, sectionAlignment)
        outBuf.putInt(optionalHeaderOffset + 56, newSizeOfImage)
        outBuf.putInt(optionalHeaderOffset + 64, 0)
        return outBytes
    }

    /**
     * Converts any `.ico`, `.png`, or `.svg` file/bytes into a valid multi-resolution Windows `.ico` buffer.
     */
    fun ensureMultiResIcoBytes(inputBytes: ByteArray?, projectRootDir: File? = null): ByteArray {
        if (inputBytes == null || inputBytes.isEmpty()) {
            return GenericUiDefaultIconProvider.loadDefaultIconIcoBytes(projectRootDir)
        }
        if (isIco(inputBytes)) {
            val entries = parseIcoEntries(inputBytes)
            val has32Dib = entries.any { it.width == 32 && it.height == 32 && !isPng(it.imageData) }
            if (has32Dib) return inputBytes
            val pngEntry = entries.firstOrNull { isPng(it.imageData) }
            if (pngEntry != null) {
                val img = try {
                    ImageIO.read(ByteArrayInputStream(pngEntry.imageData))
                } catch (_: Throwable) {
                    null
                }
                if (img != null) return buildMultiSizeIcoFromImage(img, pngEntry.imageData)
            }
            return inputBytes
        }
        if (isPng(inputBytes)) {
            val img = try {
                ImageIO.read(ByteArrayInputStream(inputBytes))
            } catch (_: Throwable) {
                null
            }
            if (img != null) return buildMultiSizeIcoFromImage(img, inputBytes)
        }
        val text = inputBytes.toString(Charsets.UTF_8)
        if (text.contains("<svg")) {
            val png = GenericUiDefaultIconProvider.renderSvgTextToPngBytes(text, 256, 256)
            val img = ImageIO.read(ByteArrayInputStream(png))
            if (img != null) return buildMultiSizeIcoFromImage(img, png)
        }
        return GenericUiDefaultIconProvider.loadDefaultIconIcoBytes(projectRootDir)
    }

    /**
     * Ensures a valid PNG byte array from `.png`, `.ico`, `.svg`, or default icon.
     */
    fun ensurePngBytes(inputBytes: ByteArray?, projectRootDir: File? = null, size: Int = 256): ByteArray {
        if (inputBytes == null || inputBytes.isEmpty()) {
            return GenericUiDefaultIconProvider.loadDefaultIconPngBytes(projectRootDir)
        }
        if (isPng(inputBytes)) return inputBytes
        if (isIco(inputBytes)) {
            val entries = parseIcoEntries(inputBytes)
            val png = entries.firstOrNull { isPng(it.imageData) }
            if (png != null) return png.imageData
        }
        val text = inputBytes.toString(Charsets.UTF_8)
        if (text.contains("<svg")) {
            return GenericUiDefaultIconProvider.renderSvgTextToPngBytes(text, size, size)
        }
        val img = try {
            ImageIO.read(ByteArrayInputStream(inputBytes))
        } catch (_: Throwable) {
            null
        }
        if (img != null) {
            val out = ByteArrayOutputStream()
            ImageIO.write(img, "PNG", out)
            return out.toByteArray()
        }
        return GenericUiDefaultIconProvider.loadDefaultIconPngBytes(projectRootDir)
    }

    fun buildVsVersionInfo(
        productName: String,
        fileDescription: String,
        fileVersion: String,
        companyName: String,
        legalCopyright: String,
        originalFilename: String
    ): ByteArray {
        val verParts = fileVersion
            .replace(Regex("[^0-9.]"), "")
            .split('.')
            .map { it.toIntOrNull() ?: 0 }
        val v1 = verParts.getOrElse(0) { 1 }
        val v2 = verParts.getOrElse(1) { 0 }
        val v3 = verParts.getOrElse(2) { 0 }
        val v4 = verParts.getOrElse(3) { 0 }
        val normalizedVerStr = "$v1.$v2.$v3.$v4"

        val fixedInfo = ByteBuffer.allocate(52).order(ByteOrder.LITTLE_ENDIAN)
        fixedInfo.putInt(0xFEEF04BD.toInt())
        fixedInfo.putInt(0x00010000)
        fixedInfo.putInt(((v1 and 0xFFFF) shl 16) or (v2 and 0xFFFF))
        fixedInfo.putInt(((v3 and 0xFFFF) shl 16) or (v4 and 0xFFFF))
        fixedInfo.putInt(((v1 and 0xFFFF) shl 16) or (v2 and 0xFFFF))
        fixedInfo.putInt(((v3 and 0xFFFF) shl 16) or (v4 and 0xFFFF))
        fixedInfo.putInt(0x3F)
        fixedInfo.putInt(0x00)
        fixedInfo.putInt(0x00040004) // VOS_NT_WINDOWS32
        fixedInfo.putInt(0x01) // VFT_APP

        val stringPairs = listOf(
            "CompanyName" to companyName,
            "FileDescription" to fileDescription,
            "FileVersion" to normalizedVerStr,
            "InternalName" to productName,
            "LegalCopyright" to legalCopyright,
            "OriginalFilename" to originalFilename,
            "ProductName" to productName,
            "ProductVersion" to normalizedVerStr
        )
        val stringChildren = stringPairs.map { (k, v) ->
            makeVersionNode(k, (v + "\u0000").toByteArray(Charsets.UTF_16LE), 1, v.length + 1)
        }
        val stringTable = makeVersionNode("040904B0", ByteArray(0), 1, 0, stringChildren)
        val stringFileInfo = makeVersionNode("StringFileInfo", ByteArray(0), 1, 0, listOf(stringTable))

        val translationVal = byteArrayOf(0x09, 0x04, 0xB0.toByte(), 0x04)
        val varNode = makeVersionNode("Translation", translationVal, 0, translationVal.size)
        val varFileInfo = makeVersionNode("VarFileInfo", ByteArray(0), 1, 0, listOf(varNode))

        return makeVersionNode(
            "VS_VERSION_INFO",
            fixedInfo.array(),
            0,
            fixedInfo.capacity(),
            listOf(stringFileInfo, varFileInfo)
        )
    }

    private fun parseIcoForPeResource(icoBytes: ByteArray): Pair<ByteArray, List<Pair<Int, ByteArray>>> {
        val entries = parseIcoEntries(icoBytes)
        val grp = ByteBuffer.allocate(6 + entries.size * 14).order(ByteOrder.LITTLE_ENDIAN)
        grp.putShort(0)
        grp.putShort(1)
        grp.putShort(entries.size.toShort())

        val icons = ArrayList<Pair<Int, ByteArray>>(entries.size)
        for (i in entries.indices) {
            val e = entries[i]
            val iconId = i + 1
            val off = 6 + i * 14
            grp.put(off, e.width.toByte())
            grp.put(off + 1, e.height.toByte())
            grp.put(off + 2, e.colorCount.toByte())
            grp.put(off + 3, 0)
            grp.putShort(off + 4, (if (e.planes == 0) 1 else e.planes).toShort())
            grp.putShort(off + 6, (if (e.bitCount == 0) 32 else e.bitCount).toShort())
            grp.putInt(off + 8, e.imageData.size)
            grp.putShort(off + 12, iconId.toShort())
            icons.add(iconId to e.imageData)
        }
        return grp.array() to icons
    }

    private fun parseIcoEntries(icoBytes: ByteArray): List<IcoEntry> {
        if (!isIco(icoBytes)) return emptyList()
        val buf = ByteBuffer.wrap(icoBytes).order(ByteOrder.LITTLE_ENDIAN)
        val count = buf.getShort(4).toInt() and 0xFFFF
        val list = ArrayList<IcoEntry>(count)
        for (i in 0 until count) {
            val base = 6 + i * 16
            if (base + 16 > icoBytes.size) break
            val w = icoBytes[base].toInt() and 0xFF
            val h = icoBytes[base + 1].toInt() and 0xFF
            val cc = icoBytes[base + 2].toInt() and 0xFF
            val planes = buf.getShort(base + 4).toInt() and 0xFFFF
            val bitCount = buf.getShort(base + 6).toInt() and 0xFFFF
            val size = buf.getInt(base + 8)
            val offset = buf.getInt(base + 12)
            if (offset >= 0 && size > 0 && offset + size <= icoBytes.size) {
                list.add(IcoEntry(w, h, cc, planes, bitCount, icoBytes.copyOfRange(offset, offset + size)))
            }
        }
        return list
    }

    private fun buildMultiSizeIcoFromImage(source: BufferedImage, origPngBytes: ByteArray): ByteArray {
        val dibSizes = intArrayOf(16, 32, 48)
        val frames = mutableListOf<Triple<Int, Int, ByteArray>>()
        for (sz in dibSizes) {
            val scaled = scaleBicubic(source, sz, sz)
            frames.add(Triple(sz, sz, encodeDibFrame(scaled)))
        }
        val origW = if (source.width >= 256) 0 else source.width
        val origH = if (source.height >= 256) 0 else source.height
        frames.add(Triple(origW, origH, origPngBytes))

        val headerSize = 6 + frames.size * 16
        val totalSize = headerSize + frames.sumOf { it.third.size }
        val out = ByteBuffer.allocate(totalSize).order(ByteOrder.LITTLE_ENDIAN)
        out.putShort(0)
        out.putShort(1)
        out.putShort(frames.size.toShort())

        var curOffset = headerSize
        for (i in frames.indices) {
            val (w, h, data) = frames[i]
            val eOff = 6 + i * 16
            out.put(eOff, w.toByte())
            out.put(eOff + 1, h.toByte())
            out.put(eOff + 2, 0)
            out.put(eOff + 3, 0)
            out.putShort(eOff + 4, 1)
            out.putShort(eOff + 6, 32)
            out.putInt(eOff + 8, data.size)
            out.putInt(eOff + 12, curOffset)
            curOffset += data.size
        }
        var writePtr = headerSize
        for ((_, _, data) in frames) {
            System.arraycopy(data, 0, out.array(), writePtr, data.size)
            writePtr += data.size
        }
        return out.array()
    }

    private fun scaleBicubic(src: BufferedImage, w: Int, h: Int): BufferedImage {
        val out = BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB)
        val g2 = out.createGraphics()
        g2.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC)
        g2.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY)
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON)
        g2.drawImage(src, 0, 0, w, h, null)
        g2.dispose()
        return out
    }

    private fun encodeDibFrame(img: BufferedImage): ByteArray {
        val w = img.width
        val h = img.height
        val xorSize = w * h * 4
        val andRowBytes = ((w + 31) / 32) * 4
        val andSize = andRowBytes * h
        val dib = ByteBuffer.allocate(40 + xorSize + andSize).order(ByteOrder.LITTLE_ENDIAN)
        dib.putInt(40)
        dib.putInt(w)
        dib.putInt(h * 2)
        dib.putShort(1)
        dib.putShort(32)
        dib.putInt(0)
        dib.putInt(xorSize + andSize)
        dib.putInt(0)
        dib.putInt(0)
        dib.putInt(0)
        dib.putInt(0)

        val arr = dib.array()
        val xorStart = 40
        val andStart = 40 + xorSize
        for (y in 0 until h) {
            val srcY = h - 1 - y
            for (x in 0 until w) {
                val argb = img.getRGB(x, srcY)
                val a = (argb ushr 24) and 0xFF
                val r = (argb ushr 16) and 0xFF
                val g = (argb ushr 8) and 0xFF
                val b = argb and 0xFF
                val dstIdx = xorStart + (y * w + x) * 4
                arr[dstIdx] = b.toByte()
                arr[dstIdx + 1] = g.toByte()
                arr[dstIdx + 2] = r.toByte()
                arr[dstIdx + 3] = a.toByte()
                if (a < 128) {
                    val byteIdx = andStart + y * andRowBytes + (x ushr 3)
                    val bitIdx = 7 - (x and 7)
                    arr[byteIdx] = (arr[byteIdx].toInt() or (1 shl bitIdx)).toByte()
                }
            }
        }
        return arr
    }

    private fun buildResourceSectionPayload(
        sectionRva: Int,
        icons: List<Pair<Int, ByteArray>>,
        grpIconDir: ByteArray,
        versionInfo: ByteArray
    ): ByteArray {
        val numIcons = icons.size
        val totalLeafEntries = numIcons + 2

        val l1Size = 16 + 3 * 8
        val l2IconOffset = l1Size
        val l2IconSize = 16 + numIcons * 8
        val l2GrpOffset = l2IconOffset + l2IconSize
        val l2GrpSize = 24
        val l2VerOffset = l2GrpOffset + l2GrpSize
        val l2VerSize = 24

        val l3StartOffset = l2VerOffset + l2VerSize
        val l3TotalSize = totalLeafEntries * 24

        val dataEntriesOffset = l3StartOffset + l3TotalSize
        val dataEntriesTotalSize = totalLeafEntries * 16
        val rawDataStartOffset = alignUp(dataEntriesOffset + dataEntriesTotalSize, 8)

        val payloads = ArrayList<ByteArray>(totalLeafEntries)
        for ((_, data) in icons) payloads.add(data)
        payloads.add(grpIconDir)
        payloads.add(versionInfo)

        var curPayloadOffset = rawDataStartOffset
        val payloadOffsets = IntArray(payloads.size)
        for (i in payloads.indices) {
            payloadOffsets[i] = curPayloadOffset
            curPayloadOffset = alignUp(curPayloadOffset + payloads[i].size, 8)
        }

        val rsrcBytes = ByteArray(curPayloadOffset)
        val rsrc = ByteBuffer.wrap(rsrcBytes).order(ByteOrder.LITTLE_ENDIAN)

        rsrc.putShort(14, 3)
        rsrc.putInt(16, 3)
        rsrc.putInt(20, (0x80000000L or l2IconOffset.toLong()).toInt())
        rsrc.putInt(24, 14)
        rsrc.putInt(28, (0x80000000L or l2GrpOffset.toLong()).toInt())
        rsrc.putInt(32, 16)
        rsrc.putInt(36, (0x80000000L or l2VerOffset.toLong()).toInt())

        rsrc.putShort(l2IconOffset + 14, numIcons.toShort())
        for (i in 0 until numIcons) {
            val l3Off = l3StartOffset + i * 24
            rsrc.putInt(l2IconOffset + 16 + i * 8, icons[i].first)
            rsrc.putInt(l2IconOffset + 16 + i * 8 + 4, (0x80000000L or l3Off.toLong()).toInt())
        }

        val l3GrpOff = l3StartOffset + numIcons * 24
        rsrc.putShort(l2GrpOffset + 14, 1)
        rsrc.putInt(l2GrpOffset + 16, 1)
        rsrc.putInt(l2GrpOffset + 20, (0x80000000L or l3GrpOff.toLong()).toInt())

        val l3VerOff = l3StartOffset + (numIcons + 1) * 24
        rsrc.putShort(l2VerOffset + 14, 1)
        rsrc.putInt(l2VerOffset + 16, 1)
        rsrc.putInt(l2VerOffset + 20, (0x80000000L or l3VerOff.toLong()).toInt())

        for (idx in 0 until totalLeafEntries) {
            val l3Off = l3StartOffset + idx * 24
            val deOff = dataEntriesOffset + idx * 16
            rsrc.putShort(l3Off + 14, 1)
            rsrc.putInt(l3Off + 16, 1033)
            rsrc.putInt(l3Off + 20, deOff)

            val pBuf = payloads[idx]
            val pOff = payloadOffsets[idx]
            rsrc.putInt(deOff, sectionRva + pOff)
            rsrc.putInt(deOff + 4, pBuf.size)
            rsrc.putInt(deOff + 8, 0)
            rsrc.putInt(deOff + 12, 0)
            System.arraycopy(pBuf, 0, rsrcBytes, pOff, pBuf.size)
        }

        return rsrcBytes
    }

    private fun makeVersionNode(
        key: String,
        value: ByteArray,
        wType: Int,
        wValueLength: Int,
        children: List<ByteArray> = emptyList()
    ): ByteArray {
        val keyBuf = (key + "\u0000").toByteArray(Charsets.UTF_16LE)
        val headerPlusKey = 6 + keyBuf.size
        val pad1 = (4 - (headerPlusKey % 4)) % 4
        val afterValue = headerPlusKey + pad1 + value.size
        val pad2 = if (children.isNotEmpty()) (4 - (afterValue % 4)) % 4 else 0

        val childrenOut = ByteArrayOutputStream()
        for (i in children.indices) {
            childrenOut.write(children[i])
            if (i < children.lastIndex) {
                val rem = children[i].size % 4
                if (rem != 0) childrenOut.write(ByteArray(4 - rem))
            }
        }
        val childrenBytes = childrenOut.toByteArray()
        val totalLen = afterValue + pad2 + childrenBytes.size

        val out = ByteArray(totalLen)
        val bb = ByteBuffer.wrap(out).order(ByteOrder.LITTLE_ENDIAN)
        bb.putShort(0, totalLen.toShort())
        bb.putShort(2, wValueLength.toShort())
        bb.putShort(4, wType.toShort())
        System.arraycopy(keyBuf, 0, out, 6, keyBuf.size)
        if (value.isNotEmpty()) {
            System.arraycopy(value, 0, out, headerPlusKey + pad1, value.size)
        }
        if (childrenBytes.isNotEmpty()) {
            System.arraycopy(childrenBytes, 0, out, afterValue + pad2, childrenBytes.size)
        }
        return out
    }

    private fun alignUp(value: Int, align: Int): Int {
        if (align <= 0) return value
        return ((value + align - 1) / align) * align
    }

    private fun isPng(bytes: ByteArray): Boolean =
        bytes.size >= 24 && bytes[0] == 0x89.toByte() && bytes[1] == 0x50.toByte() && bytes[2] == 0x4E.toByte() && bytes[3] == 0x47.toByte()

    private fun isIco(bytes: ByteArray): Boolean {
        if (bytes.size < 22) return false
        val bb = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
        return bb.getShort(0).toInt() == 0 && bb.getShort(2).toInt() == 1 && (bb.getShort(4).toInt() and 0xFFFF) >= 1
    }
}
