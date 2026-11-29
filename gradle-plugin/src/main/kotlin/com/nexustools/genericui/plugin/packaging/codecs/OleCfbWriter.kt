package com.nexustools.genericui.plugin.packaging.codecs

import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder

/**
 * Pure JVM Microsoft Compound File Binary Format (MS-CFB / OLE2 v3) writer:
 * 512-byte sectors, 64-byte mini-sectors (4096-byte cutoff), FAT, MiniFAT, DIFAT (>109 FAT sectors),
 * balanced Red-Black BST directory sorted by `(name.length, name.uppercase())`,
 * and Root Entry MSI CLSID `{000C1084-0000-0000-C000-000000000046}`.
 */
class OleCfbWriter {

    private data class CfbStream(val name: String, val data: ByteArray)

    private val streams = mutableListOf<CfbStream>()

    fun addStream(name: String, data: ByteArray) {
        streams.add(CfbStream(name, data))
    }

    fun toByteArray(): ByteArray {
        val sortedStreams = streams.sortedWith { a, b -> compareStreamNames(a.name, b.name) }
        val miniStreams = sortedStreams.filter { it.data.isNotEmpty() && it.data.size < MINI_STREAM_CUTOFF }

        val miniStreamOut = ByteArrayOutputStream()
        val miniFatEntries = mutableListOf<Int>()
        val streamStartMiniSector = HashMap<String, Int>()

        for (ms in miniStreams) {
            val startMiniSec = miniFatEntries.size
            streamStartMiniSector[ms.name] = startMiniSec
            val numMiniSectors = (ms.data.size + MINI_SECTOR_SIZE - 1) / MINI_SECTOR_SIZE
            miniStreamOut.write(padBytes(ms.data, numMiniSectors * MINI_SECTOR_SIZE))
            for (i in 0 until numMiniSectors) {
                miniFatEntries.add(if (i == numMiniSectors - 1) ENDOFCHAIN else startMiniSec + i + 1)
            }
        }

        val miniStreamRaw = miniStreamOut.toByteArray()
        val miniStreamPadded = padBytes(
            miniStreamRaw,
            ((miniStreamRaw.size + SECTOR_SIZE - 1) / SECTOR_SIZE) * SECTOR_SIZE
        )

        val miniFatRaw = ByteBuffer.allocate(miniFatEntries.size * 4).order(ByteOrder.LITTLE_ENDIAN)
        for (entry in miniFatEntries) {
            miniFatRaw.putInt(entry)
        }
        val numMiniFatSectors = (miniFatRaw.capacity() + SECTOR_SIZE - 1) / SECTOR_SIZE
        val miniFatPadded = padBytes(miniFatRaw.array(), numMiniFatSectors * SECTOR_SIZE)

        val sectorBlocks = mutableListOf<ByteArray>()
        val fat = mutableListOf<Int>()

        fun allocateChain(padded: ByteArray): Int {
            if (padded.isEmpty()) return ENDOFCHAIN
            val count = padded.size / SECTOR_SIZE
            val firstSec = sectorBlocks.size
            for (i in 0 until count) {
                sectorBlocks.add(padded.copyOfRange(i * SECTOR_SIZE, (i + 1) * SECTOR_SIZE))
                fat.add(if (i == count - 1) ENDOFCHAIN else firstSec + i + 1)
            }
            return firstSec
        }

        val miniStreamFirstSector = allocateChain(miniStreamPadded)
        val miniFatFirstSector = allocateChain(miniFatPadded)

        val streamFirstSector = HashMap<String, Int>()
        for (s in sortedStreams) {
            when {
                s.data.isEmpty() -> streamFirstSector[s.name] = ENDOFCHAIN
                s.data.size < MINI_STREAM_CUTOFF -> streamFirstSector[s.name] = streamStartMiniSector[s.name] ?: ENDOFCHAIN
                else -> {
                    val numSec = (s.data.size + SECTOR_SIZE - 1) / SECTOR_SIZE
                    streamFirstSector[s.name] = allocateChain(padBytes(s.data, numSec * SECTOR_SIZE))
                }
            }
        }

        val totalDirEntries = 1 + sortedStreams.size
        val numDirSectors = (totalDirEntries * 128 + SECTOR_SIZE - 1) / SECTOR_SIZE
        val totalDirSlots = numDirSectors * 4
        val dirBytes = ByteArray(totalDirSlots * 128)
        val dirBuf = ByteBuffer.wrap(dirBytes).order(ByteOrder.LITTLE_ENDIAN)

        fun buildTree(low: Int, high: Int, depth: Int): Int {
            if (low > high) return -1
            val mid = (low + high) ushr 1
            val dirIdx = mid + 1
            val leftChild = buildTree(low, mid - 1, depth + 1)
            val rightChild = buildTree(mid + 1, high, depth + 1)

            val s = sortedStreams[mid]
            writeDirectoryEntry(
                buf = dirBuf,
                offset = dirIdx * 128,
                name = s.name,
                objectType = 2,
                colorFlag = if (depth % 2 == 1) 0 else 1,
                leftSiblingId = leftChild,
                rightSiblingId = rightChild,
                childId = -1,
                clsid = ByteArray(16),
                startingSectorLocation = streamFirstSector[s.name] ?: ENDOFCHAIN,
                streamSize = s.data.size.toLong()
            )
            return dirIdx
        }

        val rootChildId = buildTree(0, sortedStreams.size - 1, 0)
        writeDirectoryEntry(
            buf = dirBuf,
            offset = 0,
            name = "Root Entry",
            objectType = 5,
            colorFlag = 1,
            leftSiblingId = -1,
            rightSiblingId = -1,
            childId = rootChildId,
            clsid = MSI_STORAGE_CLSID,
            startingSectorLocation = miniStreamFirstSector,
            streamSize = miniStreamRaw.size.toLong()
        )

        for (slot in totalDirEntries until totalDirSlots) {
            val off = slot * 128
            dirBuf.putInt(off + 68, -1)
            dirBuf.putInt(off + 72, -1)
            dirBuf.putInt(off + 76, -1)
        }

        val dirFirstSector = allocateChain(dirBytes)

        val entriesPerFatSector = SECTOR_SIZE / 4 // 128
        val difatEntriesPerSector = SECTOR_SIZE / 4 - 1 // 127
        var numFatSectors = 1
        var numDifatSectors = 0
        while (true) {
            val totalSectors = sectorBlocks.size + numFatSectors + numDifatSectors
            val requiredFatSectors = ((totalSectors + entriesPerFatSector - 1) / entriesPerFatSector).coerceAtLeast(1)
            val requiredDifatSectors = if (requiredFatSectors > 109) {
                (requiredFatSectors - 109 + difatEntriesPerSector - 1) / difatEntriesPerSector
            } else {
                0
            }
            if (requiredFatSectors == numFatSectors && requiredDifatSectors == numDifatSectors) break
            numFatSectors = requiredFatSectors
            numDifatSectors = requiredDifatSectors
        }

        val fatSectorNumbers = ArrayList<Int>(numFatSectors)
        for (i in 0 until numFatSectors) {
            val secNum = sectorBlocks.size + i
            fatSectorNumbers.add(secNum)
            fat.add(FATSECT)
        }

        val difatSectorNumbers = ArrayList<Int>(numDifatSectors)
        for (i in 0 until numDifatSectors) {
            val secNum = sectorBlocks.size + numFatSectors + i
            difatSectorNumbers.add(secNum)
            fat.add(DIFSECT)
        }

        val totalFatSlots = numFatSectors * entriesPerFatSector
        val fatBytes = ByteArray(totalFatSlots * 4) { 0xFF.toByte() }
        val fatBuf = ByteBuffer.wrap(fatBytes).order(ByteOrder.LITTLE_ENDIAN)
        for (i in fat.indices) {
            fatBuf.putInt(i * 4, fat[i])
        }
        for (i in 0 until numFatSectors) {
            sectorBlocks.add(fatBytes.copyOfRange(i * SECTOR_SIZE, (i + 1) * SECTOR_SIZE))
        }

        for (i in 0 until numDifatSectors) {
            val difatBytes = ByteArray(SECTOR_SIZE) { 0xFF.toByte() }
            val difatBuf = ByteBuffer.wrap(difatBytes).order(ByteOrder.LITTLE_ENDIAN)
            val startIdx = 109 + i * difatEntriesPerSector
            for (j in 0 until difatEntriesPerSector) {
                val fatIdx = startIdx + j
                if (fatIdx < fatSectorNumbers.size) {
                    difatBuf.putInt(j * 4, fatSectorNumbers[fatIdx])
                }
            }
            val nextDifat = if (i == numDifatSectors - 1) ENDOFCHAIN else difatSectorNumbers[i + 1]
            difatBuf.putInt(508, nextDifat)
            sectorBlocks.add(difatBytes)
        }

        val headerBytes = ByteArray(SECTOR_SIZE)
        val hdr = ByteBuffer.wrap(headerBytes).order(ByteOrder.LITTLE_ENDIAN)
        System.arraycopy(CFB_SIGNATURE, 0, headerBytes, 0, 8)
        hdr.putShort(24, 0x003E)
        hdr.putShort(26, 0x0003)
        hdr.putShort(28, 0xFFFE.toShort())
        hdr.putShort(30, 9)
        hdr.putShort(32, 6)
        hdr.putInt(40, 0)
        hdr.putInt(44, numFatSectors)
        hdr.putInt(48, dirFirstSector)
        hdr.putInt(52, 0)
        hdr.putInt(56, MINI_STREAM_CUTOFF)
        hdr.putInt(60, miniFatFirstSector)
        hdr.putInt(64, numMiniFatSectors)
        hdr.putInt(68, if (difatSectorNumbers.isNotEmpty()) difatSectorNumbers[0] else ENDOFCHAIN)
        hdr.putInt(72, numDifatSectors)

        for (i in 0 until 109) {
            val sec = if (i < fatSectorNumbers.size) fatSectorNumbers[i] else FREESECT
            hdr.putInt(76 + i * 4, sec)
        }

        val result = ByteArrayOutputStream(SECTOR_SIZE * (1 + sectorBlocks.size))
        result.write(headerBytes)
        for (sec in sectorBlocks) {
            result.write(sec)
        }
        return result.toByteArray()
    }

    private fun writeDirectoryEntry(
        buf: ByteBuffer,
        offset: Int,
        name: String,
        objectType: Int,
        colorFlag: Int,
        leftSiblingId: Int,
        rightSiblingId: Int,
        childId: Int,
        clsid: ByteArray,
        startingSectorLocation: Int,
        streamSize: Long
    ) {
        val nameUtf16 = (name + "\u0000").toByteArray(Charsets.UTF_16LE)
        val nameLen = minOf(64, nameUtf16.size)
        System.arraycopy(nameUtf16, 0, buf.array(), offset, nameLen)
        buf.putShort(offset + 64, nameLen.toShort())
        buf.put(offset + 66, objectType.toByte())
        buf.put(offset + 67, colorFlag.toByte())
        buf.putInt(offset + 68, leftSiblingId)
        buf.putInt(offset + 72, rightSiblingId)
        buf.putInt(offset + 76, childId)
        System.arraycopy(clsid, 0, buf.array(), offset + 80, 16)
        buf.putInt(offset + 116, startingSectorLocation)
        buf.putLong(offset + 120, streamSize)
    }

    companion object {
        private const val SECTOR_SIZE = 512
        private const val MINI_SECTOR_SIZE = 64
        private const val MINI_STREAM_CUTOFF = 4096
        private const val ENDOFCHAIN = 0xFFFFFFFE.toInt()
        private const val FREESECT = 0xFFFFFFFF.toInt()
        private const val FATSECT = 0xFFFFFFFD.toInt()
        private const val DIFSECT = 0xFFFFFFFC.toInt()

        private val CFB_SIGNATURE = byteArrayOf(
            0xD0.toByte(), 0xCF.toByte(), 0x11, 0xE0.toByte(),
            0xA1.toByte(), 0xB1.toByte(), 0x1A, 0xE1.toByte()
        )

        // {000C1084-0000-0000-C000-000000000046}
        private val MSI_STORAGE_CLSID = byteArrayOf(
            0x84.toByte(), 0x10, 0x0C, 0x00, 0x00, 0x00, 0x00, 0x00,
            0xC0.toByte(), 0x00, 0x00, 0x00, 0x00, 0x00, 0x00, 0x46
        )

        private fun compareStreamNames(a: String, b: String): Int {
            if (a.length != b.length) return a.length - b.length
            val upperA = a.uppercase()
            val upperB = b.uppercase()
            for (i in upperA.indices) {
                val diff = upperA[i].code - upperB[i].code
                if (diff != 0) return diff
            }
            return 0
        }

        private fun padBytes(buf: ByteArray, targetLen: Int): ByteArray {
            if (buf.size == targetLen) return buf
            val out = ByteArray(targetLen)
            System.arraycopy(buf, 0, out, 0, minOf(buf.size, targetLen))
            return out
        }
    }
}
