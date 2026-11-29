package com.nexustools.genericui.plugin.packaging.codecs

import com.nexustools.genericui.plugin.packaging.model.MsiFileEntry
import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.Calendar
import java.util.Date
import java.util.zip.Deflater

/**
 * Pure JVM Microsoft Cabinet (`.cab`) archive writer (`MSCF` v1.3).
 * Supports both `tcompTYPE_NONE` (`0x0000`) and `tcompTYPE_MSZIP` (`0x0001`, raw DEFLATE with `'CK'`
 * per 32KB `CFDATA` block), plus automatic multi-`CFFOLDER` splitting when `cCFData` approaches `65,535`.
 */
object MsCabArchiveWriter {

    private const val MAX_CHUNK_SIZE = 32768
    private const val MAX_CFDATA_PER_FOLDER = 60000
    private const val MAX_FOLDER_UNCOMPRESSED_BYTES = 0x70000000L

    private data class FolderPlan(
        val files: MutableList<Pair<MsiFileEntry, Int>> = mutableListOf(), // file + uoffFolderStart
        var totalUncompressedBytes: Long = 0L,
        var estimatedDataBlocks: Int = 0
    )

    private data class BuiltFolder(
        val cfDataBytes: ByteArray,
        val numCfData: Int,
        val compressType: Int
    )

    fun buildCabinet(
        files: List<MsiFileEntry>,
        compress: Boolean = true,
        mtimeMillis: Long = System.currentTimeMillis()
    ): ByteArray {
        val (dosDate, dosTime) = millisToDos(mtimeMillis)

        // Partition files across one or more CFFOLDERs so cCFData never overflows uint16 (65535).
        val folderPlans = mutableListOf<FolderPlan>()
        var currentPlan = FolderPlan()
        folderPlans.add(currentPlan)

        for (file in files) {
            val fileBlocks = ((file.data.size + MAX_CHUNK_SIZE - 1) / MAX_CHUNK_SIZE).coerceAtLeast(1)
            val wouldOverflowBlocks = currentPlan.files.isNotEmpty() &&
                (currentPlan.estimatedDataBlocks + fileBlocks > MAX_CFDATA_PER_FOLDER)
            val wouldOverflowSize = currentPlan.files.isNotEmpty() &&
                (currentPlan.totalUncompressedBytes + file.data.size > MAX_FOLDER_UNCOMPRESSED_BYTES)
            if (wouldOverflowBlocks || wouldOverflowSize) {
                currentPlan = FolderPlan()
                folderPlans.add(currentPlan)
            }
            val uoff = currentPlan.totalUncompressedBytes.toInt()
            currentPlan.files.add(file to uoff)
            currentPlan.totalUncompressedBytes += file.data.size.toLong()
            currentPlan.estimatedDataBlocks = ((currentPlan.totalUncompressedBytes + MAX_CHUNK_SIZE - 1) / MAX_CHUNK_SIZE)
                .toInt()
                .coerceAtLeast(1)
        }

        val cfFilesOut = ByteArrayOutputStream()
        val builtFolders = ArrayList<BuiltFolder>(folderPlans.size)

        for ((folderIdx, plan) in folderPlans.withIndex()) {
            val folderStreamOut = ByteArrayOutputStream()
            for ((file, uoffFolderStart) in plan.files) {
                val nameBytes = (file.fileKey + "\u0000").toByteArray(Charsets.UTF_8)
                val cfFile = ByteBuffer.allocate(16 + nameBytes.size).order(ByteOrder.LITTLE_ENDIAN)
                cfFile.putInt(file.data.size) // cbFile
                cfFile.putInt(uoffFolderStart) // uoffFolderStart
                cfFile.putShort(folderIdx.toShort()) // iFolder
                cfFile.putShort(dosDate.toShort())
                cfFile.putShort(dosTime.toShort())
                cfFile.putShort(0x20) // _A_ARCH
                cfFile.put(nameBytes)
                cfFilesOut.write(cfFile.array())
                folderStreamOut.write(file.data)
            }

            val fullUncompressed = folderStreamOut.toByteArray()
            val compressType = if (compress && fullUncompressed.isNotEmpty()) 0x0001 else 0x0000
            val cfDataOut = ByteArrayOutputStream()
            var numCfData = 0
            var prevSlice: ByteArray? = null

            var offset = 0
            while (offset < fullUncompressed.size || (fullUncompressed.isEmpty() && offset == 0)) {
                val end = minOf(fullUncompressed.size, offset + MAX_CHUNK_SIZE)
                val slice = fullUncompressed.copyOfRange(offset, end)
                if (slice.isEmpty() && fullUncompressed.isNotEmpty()) break

                val payload = if (compressType == 0x0001) {
                    compressMsZipBlock(slice, prevSlice)
                } else {
                    slice
                }

                val dataHeader = ByteArray(8)
                val hdrBuf = ByteBuffer.wrap(dataHeader).order(ByteOrder.LITTLE_ENDIAN)
                hdrBuf.putShort(4, payload.size.toShort()) // cbData
                hdrBuf.putShort(6, slice.size.toShort()) // cbUncomp

                val payloadCsum = computeCabChecksum(payload, 0)
                val fullCsum = computeCabChecksum(dataHeader.copyOfRange(4, 8), payloadCsum)
                hdrBuf.putInt(0, fullCsum)

                cfDataOut.write(dataHeader)
                cfDataOut.write(payload)
                numCfData++
                prevSlice = slice

                if (fullUncompressed.isEmpty()) break
                offset += MAX_CHUNK_SIZE
            }

            builtFolders.add(BuiltFolder(cfDataOut.toByteArray(), numCfData, compressType))
        }

        val cfFilesBytes = cfFilesOut.toByteArray()
        val coffFiles = 36 + builtFolders.size * 8
        var runningDataOffset = coffFiles + cfFilesBytes.size

        val cfFoldersBuf = ByteBuffer.allocate(builtFolders.size * 8).order(ByteOrder.LITTLE_ENDIAN)
        for (bf in builtFolders) {
            cfFoldersBuf.putInt(runningDataOffset)
            cfFoldersBuf.putShort(bf.numCfData.toShort())
            cfFoldersBuf.putShort(bf.compressType.toShort())
            runningDataOffset += bf.cfDataBytes.size
        }

        val cbCabinet = runningDataOffset
        val cfHeader = ByteBuffer.allocate(36).order(ByteOrder.LITTLE_ENDIAN)
        cfHeader.put("MSCF".toByteArray(Charsets.US_ASCII))
        cfHeader.putInt(0) // reserved1
        cfHeader.putInt(cbCabinet) // cbCabinet
        cfHeader.putInt(0) // reserved2
        cfHeader.putInt(coffFiles) // coffFiles
        cfHeader.putInt(0) // reserved3
        cfHeader.put(3) // versionMinor
        cfHeader.put(1) // versionMajor
        cfHeader.putShort(builtFolders.size.toShort()) // cFolders
        cfHeader.putShort(files.size.toShort()) // cFiles
        cfHeader.putShort(0) // flags
        cfHeader.putShort(1234) // setID
        cfHeader.putShort(0) // iCabinet

        val out = ByteArrayOutputStream(cbCabinet)
        out.write(cfHeader.array())
        out.write(cfFoldersBuf.array())
        out.write(cfFilesBytes)
        for (bf in builtFolders) {
            out.write(bf.cfDataBytes)
        }
        return out.toByteArray()
    }

    fun computeCabChecksum(buf: ByteArray, seed: Int = 0): Int {
        var csum = seed
        val fullWords = buf.size / 4
        val bb = ByteBuffer.wrap(buf).order(ByteOrder.LITTLE_ENDIAN)
        for (i in 0 until fullWords) {
            csum = csum xor bb.getInt(i * 4)
        }
        val rem = buf.size % 4
        if (rem > 0) {
            var tail = 0
            val base = fullWords * 4
            for (i in 0 until rem) {
                tail = (tail shl 8) or (buf[base + i].toInt() and 0xFF)
            }
            csum = csum xor tail
        }
        return csum
    }

    private fun compressMsZipBlock(slice: ByteArray, prevSlice: ByteArray?): ByteArray {
        val deflater = Deflater(Deflater.DEFAULT_COMPRESSION, true)
        val compressedBytes = try {
            if (prevSlice != null && prevSlice.isNotEmpty()) {
                deflater.setDictionary(prevSlice)
            }
            deflater.setInput(slice)
            deflater.finish()
            val out = ByteArrayOutputStream(slice.size + 16)
            val tmp = ByteArray(8192)
            while (!deflater.finished()) {
                val n = deflater.deflate(tmp)
                if (n > 0) out.write(tmp, 0, n) else if (deflater.needsInput()) break
            }
            out.toByteArray()
        } finally {
            deflater.end()
        }

        // MSZIP limit per block is 32768 + 12 bytes; fall back to uncompressed DEFLATE stored block if larger.
        if (2 + compressedBytes.size <= MAX_CHUNK_SIZE + 12) {
            val res = ByteArray(2 + compressedBytes.size)
            res[0] = 'C'.code.toByte()
            res[1] = 'K'.code.toByte()
            System.arraycopy(compressedBytes, 0, res, 2, compressedBytes.size)
            return res
        }

        val len = slice.size
        val nlen = len.inv() and 0xFFFF
        val stored = ByteArray(2 + 5 + len)
        stored[0] = 'C'.code.toByte()
        stored[1] = 'K'.code.toByte()
        stored[2] = 0x01 // BFINAL=1, BTYPE=00 (stored)
        stored[3] = (len and 0xFF).toByte()
        stored[4] = ((len ushr 8) and 0xFF).toByte()
        stored[5] = (nlen and 0xFF).toByte()
        stored[6] = ((nlen ushr 8) and 0xFF).toByte()
        System.arraycopy(slice, 0, stored, 7, len)
        return stored
    }

    private fun millisToDos(millis: Long): Pair<Int, Int> {
        val cal = Calendar.getInstance().apply { time = Date(millis) }
        val year = cal.get(Calendar.YEAR).coerceAtLeast(1980)
        val month = cal.get(Calendar.MONTH) + 1
        val day = cal.get(Calendar.DAY_OF_MONTH)
        val hours = cal.get(Calendar.HOUR_OF_DAY)
        val minutes = cal.get(Calendar.MINUTE)
        val seconds = cal.get(Calendar.SECOND) / 2
        val dosDate = (((year - 1980) and 0x7F) shl 9) or ((month and 0x0F) shl 5) or (day and 0x1F)
        val dosTime = ((hours and 0x1F) shl 11) or ((minutes and 0x3F) shl 5) or (seconds and 0x1F)
        return dosDate to dosTime
    }
}
