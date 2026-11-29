package com.nexustools.genericui.plugin.packaging.codecs

import com.nexustools.genericui.plugin.packaging.model.ReleaseArchiveEntry
import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.ceil

/**
 * Pure JVM Apple HFS+ (Mac OS Extended) volume image builder (`H+` / `0x482B`).
 *
 * Includes two critical scaling fixes over the original JS reference:
 * 1. **Dynamic Allocation Bitmap (`allocBlocks = ceil(totalBlocks / 32768.0)`)**:
 *    Iteratively solves `allocBlocks` until convergence so HFS+ volumes larger than 128 MiB work cleanly.
 * 2. **Multi-Level Catalog B-Tree Index Nodes (`kind = 0, height >= 2`)**:
 *    When leaf nodes exceed 1 node, builds parent index node(s) (`kind = 0`) pointing to `(firstKeyOfChild, childNodeNumber)`
 *    and updates `BTHeaderRec.treeDepth` & `BTHeaderRec.rootNode` per Apple TN1150.
 */
object HfsPlusVolumeBuilder {

    const val BLOCK_SIZE: Int = 4096
    const val BTREE_NODE_SIZE: Int = 8192
    private const val HFS_EPOCH_OFFSET: Long = 2082844800L

    private data class NormalizedEntry(
        val cleanPath: String,
        val name: String,
        val parentCnid: Int,
        val cnid: Int,
        val entry: ReleaseArchiveEntry
    )

    private data class BlockPlacement(
        val blockOffset: Int,
        val blockCount: Int,
        val logicalSize: Long
    )

    private data class CatalogNodeItem(
        val parentCnid: Int,
        val nodeName: String,
        val keyBytes: ByteArray,
        val recordBuffer: ByteArray
    )

    private data class BuiltNode(
        val nodeNumber: Int,
        val firstKeyBytes: ByteArray,
        val bytes: ByteArray
    )

    fun buildVolume(volumeName: String, entries: List<ReleaseArchiveEntry>): ByteArray {
        val nowHfs = dateToHfsTimestamp(System.currentTimeMillis())

        val dirCnidMap = linkedMapOf<String, Int>()
        val dirChildrenCount = linkedMapOf<Int, Int>()
        dirCnidMap[""] = 2
        dirChildrenCount[2] = 0
        var nextCnid = 16

        fun ensureDirectoryCnid(relDirPath: String): Int {
            val clean = relDirPath.replace('\\', '/').trim('/')
            dirCnidMap[clean]?.let { return it }
            val slashIdx = clean.lastIndexOf('/')
            val parentPath = if (slashIdx >= 0) clean.substring(0, slashIdx) else ""
            val parentCnid = ensureDirectoryCnid(parentPath)
            val cnid = nextCnid++
            dirCnidMap[clean] = cnid
            dirChildrenCount[cnid] = 0
            dirChildrenCount[parentCnid] = (dirChildrenCount[parentCnid] ?: 0) + 1
            return cnid
        }

        for (e in entries) {
            val clean = e.normalizedPath.trim('/')
            if (clean.isEmpty()) continue
            if (e.isDirectory) {
                ensureDirectoryCnid(clean)
            } else {
                val slashIdx = clean.lastIndexOf('/')
                if (slashIdx >= 0) {
                    ensureDirectoryCnid(clean.substring(0, slashIdx))
                }
            }
        }

        val normalizedEntries = mutableListOf<NormalizedEntry>()
        val allDirs = dirCnidMap.entries.filter { it.key.isNotEmpty() }.sortedBy { it.key }
        val explicitDirMtimes = HashMap<String, Long>()
        for (e in entries) {
            if (e.isDirectory) {
                explicitDirMtimes[e.normalizedPath.trim('/')] = e.mtimeMillis
            }
        }
        for ((dirPath, cnid) in allDirs) {
            val slashIdx = dirPath.lastIndexOf('/')
            val parentPath = if (slashIdx >= 0) dirPath.substring(0, slashIdx) else ""
            val name = if (slashIdx >= 0) dirPath.substring(slashIdx + 1) else dirPath
            val parentCnid = dirCnidMap.getValue(parentPath)
            normalizedEntries.add(
                NormalizedEntry(
                    cleanPath = dirPath,
                    name = name,
                    parentCnid = parentCnid,
                    cnid = cnid,
                    entry = ReleaseArchiveEntry(
                        relativePath = dirPath,
                        isDirectory = true,
                        posixMode = ReleaseArchiveEntry.MODE_DIR,
                        mtimeMillis = explicitDirMtimes[dirPath] ?: System.currentTimeMillis()
                    )
                )
            )
        }

        val seenPaths = allDirs.map { it.key }.toHashSet()
        for (e in entries) {
            if (e.isDirectory) continue
            val clean = e.normalizedPath.trim('/')
            if (clean.isEmpty() || !seenPaths.add(clean)) continue
            val slashIdx = clean.lastIndexOf('/')
            val parentPath = if (slashIdx >= 0) clean.substring(0, slashIdx) else ""
            val name = if (slashIdx >= 0) clean.substring(slashIdx + 1) else clean
            val parentCnid = dirCnidMap[parentPath] ?: 2
            val cnid = nextCnid++
            dirChildrenCount[parentCnid] = (dirChildrenCount[parentCnid] ?: 0) + 1
            normalizedEntries.add(NormalizedEntry(clean, name, parentCnid, cnid, e))
        }

        val filePayloadChunks = mutableListOf<ByteArray>()
        val entryBlockPlacement = HashMap<Int, BlockPlacement>()
        var relativeDataBlocks = 0

        for (item in normalizedEntries) {
            if (item.entry.isDirectory) continue
            val rawBytes = if (item.entry.isSymlink) {
                (item.entry.symlinkTarget ?: item.entry.data.toString(Charsets.UTF_8)).toByteArray(Charsets.UTF_8)
            } else {
                item.entry.data
            }
            if (rawBytes.isEmpty()) {
                entryBlockPlacement[item.cnid] = BlockPlacement(0, 0, 0L)
                continue
            }
            val numBlocks = (rawBytes.size + BLOCK_SIZE - 1) / BLOCK_SIZE
            val padded = ByteArray(numBlocks * BLOCK_SIZE)
            System.arraycopy(rawBytes, 0, padded, 0, rawBytes.size)
            filePayloadChunks.add(padded)
            entryBlockPlacement[item.cnid] = BlockPlacement(relativeDataBlocks, numBlocks, rawBytes.size.toLong())
            relativeDataBlocks += numBlocks
        }

        // First pass to compute catalog size
        val dummyCatalog = buildCatalogBTree(
            volumeName = volumeName,
            nowHfs = nowHfs,
            dirChildrenCount = dirChildrenCount,
            normalizedEntries = normalizedEntries,
            entryBlockPlacement = entryBlockPlacement,
            dataStartBlock = 0
        )
        val catalogBlocks = (dummyCatalog.size + BLOCK_SIZE - 1) / BLOCK_SIZE
        val extentsBlocks = 2

        // Iterative convergence for allocation bitmap blocks (FIX #1: supports > 128 MiB volumes)
        var allocBlocks = 1
        while (true) {
            val totalCandidateBlocks = 1 + allocBlocks + extentsBlocks + catalogBlocks + relativeDataBlocks + 1
            val requiredAlloc = ceil(totalCandidateBlocks / (BLOCK_SIZE * 8.0)).toInt().coerceAtLeast(1)
            if (requiredAlloc == allocBlocks) break
            allocBlocks = requiredAlloc
        }

        val allocStartBlock = 1
        val extentsStartBlock = allocStartBlock + allocBlocks
        val catalogStartBlock = extentsStartBlock + extentsBlocks
        val dataStartBlock = catalogStartBlock + catalogBlocks
        val totalBlocks = dataStartBlock + relativeDataBlocks + 1

        // Second pass with exact dataStartBlock
        val catalogBTreeRaw = buildCatalogBTree(
            volumeName = volumeName,
            nowHfs = nowHfs,
            dirChildrenCount = dirChildrenCount,
            normalizedEntries = normalizedEntries,
            entryBlockPlacement = entryBlockPlacement,
            dataStartBlock = dataStartBlock
        )
        val catalogPadded = ByteArray(catalogBlocks * BLOCK_SIZE)
        System.arraycopy(catalogBTreeRaw, 0, catalogPadded, 0, catalogBTreeRaw.size)

        val extentsBTreePadded = buildEmptyExtentsBTree()

        // Allocation bitmap across `allocBlocks * BLOCK_SIZE` bytes
        val allocBitmap = ByteArray(allocBlocks * BLOCK_SIZE)
        for (b in 0 until totalBlocks) {
            val byteIdx = b ushr 3
            val bitIdx = 7 - (b and 7)
            allocBitmap[byteIdx] = (allocBitmap[byteIdx].toInt() or (1 shl bitIdx)).toByte()
        }

        val totalFiles = normalizedEntries.count { !it.entry.isDirectory }
        val totalFolders = normalizedEntries.count { it.entry.isDirectory }

        val vh = buildVolumeHeader(
            nowHfs = nowHfs,
            fileCount = totalFiles,
            folderCount = totalFolders,
            blockSize = BLOCK_SIZE,
            totalBlocks = totalBlocks,
            freeBlocks = 0,
            nextCatalogId = nextCnid,
            allocStartBlock = allocStartBlock,
            allocBlocks = allocBlocks,
            extentsStartBlock = extentsStartBlock,
            extentsBlocks = extentsBlocks,
            catalogStartBlock = catalogStartBlock,
            catalogBlocks = catalogBlocks
        )

        val block0 = ByteArray(BLOCK_SIZE)
        System.arraycopy(vh, 0, block0, 1024, vh.size)

        val lastBlock = ByteArray(BLOCK_SIZE)
        System.arraycopy(vh, 0, lastBlock, BLOCK_SIZE - 1024, vh.size)

        val out = ByteArrayOutputStream(totalBlocks * BLOCK_SIZE)
        out.write(block0)
        out.write(allocBitmap)
        out.write(extentsBTreePadded)
        out.write(catalogPadded)
        for (chunk in filePayloadChunks) {
            out.write(chunk)
        }
        out.write(lastBlock)
        return out.toByteArray()
    }

    private fun buildVolumeHeader(
        nowHfs: Int,
        fileCount: Int,
        folderCount: Int,
        blockSize: Int,
        totalBlocks: Int,
        freeBlocks: Int,
        nextCatalogId: Int,
        allocStartBlock: Int,
        allocBlocks: Int,
        extentsStartBlock: Int,
        extentsBlocks: Int,
        catalogStartBlock: Int,
        catalogBlocks: Int
    ): ByteArray {
        val vh = ByteArray(512)
        val bb = ByteBuffer.wrap(vh).order(ByteOrder.BIG_ENDIAN)
        vh[0] = 'H'.code.toByte()
        vh[1] = '+'.code.toByte()
        bb.putShort(2, 4) // HFS+ v4
        bb.putInt(4, 0x00000100) // kHFSVolumeUnmountedBit
        System.arraycopy("HFSJ".toByteArray(Charsets.US_ASCII), 0, vh, 8, 4)
        bb.putInt(12, 0)
        bb.putInt(16, nowHfs)
        bb.putInt(20, nowHfs)
        bb.putInt(24, 0)
        bb.putInt(28, nowHfs)
        bb.putInt(32, fileCount)
        bb.putInt(36, folderCount)
        bb.putInt(40, blockSize)
        bb.putInt(44, totalBlocks)
        bb.putInt(48, freeBlocks)
        bb.putInt(52, totalBlocks)
        bb.putInt(56, blockSize * 4)
        bb.putInt(60, blockSize * 4)
        bb.putInt(64, nextCatalogId)
        bb.putInt(68, 1)
        bb.putLong(72, 1L)

        writeForkData(bb, 112, allocBlocks.toLong() * blockSize, allocBlocks, allocStartBlock)
        writeForkData(bb, 192, extentsBlocks.toLong() * blockSize, extentsBlocks, extentsStartBlock)
        writeForkData(bb, 272, catalogBlocks.toLong() * blockSize, catalogBlocks, catalogStartBlock)
        return vh
    }

    private fun buildCatalogBTree(
        volumeName: String,
        nowHfs: Int,
        dirChildrenCount: Map<Int, Int>,
        normalizedEntries: List<NormalizedEntry>,
        entryBlockPlacement: Map<Int, BlockPlacement>,
        dataStartBlock: Int
    ): ByteArray {
        val items = mutableListOf<CatalogNodeItem>()

        items.add(
            buildCatalogItem(
                parentCnid = 1,
                name = volumeName,
                payload = buildFolderPayload(2, dirChildrenCount[2] ?: 0, nowHfs, ReleaseArchiveEntry.MODE_DIR)
            )
        )
        items.add(
            buildCatalogItem(
                parentCnid = 2,
                name = "",
                payload = buildThreadPayload(true, 1, volumeName)
            )
        )

        for (item in normalizedEntries) {
            val mtimeHfs = dateToHfsTimestamp(item.entry.mtimeMillis)
            if (item.entry.isDirectory) {
                items.add(
                    buildCatalogItem(
                        parentCnid = item.parentCnid,
                        name = item.name,
                        payload = buildFolderPayload(
                            item.cnid,
                            dirChildrenCount[item.cnid] ?: 0,
                            mtimeHfs,
                            ReleaseArchiveEntry.MODE_DIR
                        )
                    )
                )
                items.add(
                    buildCatalogItem(
                        parentCnid = item.cnid,
                        name = "",
                        payload = buildThreadPayload(true, item.parentCnid, item.name)
                    )
                )
            } else {
                val placement = entryBlockPlacement[item.cnid] ?: BlockPlacement(0, 0, 0L)
                val absStartBlock = if (placement.blockCount > 0) dataStartBlock + placement.blockOffset else 0
                val mode = if (item.entry.isSymlink) ReleaseArchiveEntry.MODE_SYMLINK else item.entry.posixMode
                items.add(
                    buildCatalogItem(
                        parentCnid = item.parentCnid,
                        name = item.name,
                        payload = buildFilePayload(
                            cnid = item.cnid,
                            mtimeHfs = mtimeHfs,
                            mode = mode,
                            isSymlink = item.entry.isSymlink,
                            logicalSize = placement.logicalSize,
                            startBlock = absStartBlock,
                            blockCount = placement.blockCount
                        )
                    )
                )
                items.add(
                    buildCatalogItem(
                        parentCnid = item.cnid,
                        name = "",
                        payload = buildThreadPayload(false, item.parentCnid, item.name)
                    )
                )
            }
        }

        items.sortWith { a, b ->
            if (a.parentCnid != b.parentCnid) {
                a.parentCnid.compareTo(b.parentCnid)
            } else {
                a.nodeName.lowercase().compareTo(b.nodeName.lowercase())
            }
        }

        // Pack into Leaf Nodes (node numbers 1 .. leafNodes.size)
        val leafNodes = mutableListOf<BuiltNode>()
        var currentRecords = mutableListOf<ByteArray>()
        var currentFirstKey: ByteArray? = null
        var currentBytes = 14 + 2

        for (item in items) {
            val recLen = item.recordBuffer.size
            if (currentRecords.isNotEmpty() && currentBytes + recLen + 2 > BTREE_NODE_SIZE) {
                val nodeNum = 1 + leafNodes.size
                leafNodes.add(
                    BuiltNode(
                        nodeNumber = nodeNum,
                        firstKeyBytes = currentFirstKey!!,
                        bytes = serializeBTreeNode(kind = -1, height = 1, records = currentRecords)
                    )
                )
                currentRecords = mutableListOf()
                currentFirstKey = null
                currentBytes = 14 + 2
            }
            if (currentFirstKey == null) currentFirstKey = item.keyBytes
            currentRecords.add(item.recordBuffer)
            currentBytes += recLen + 2
        }
        if (currentRecords.isNotEmpty() || leafNodes.isEmpty()) {
            val nodeNum = 1 + leafNodes.size
            leafNodes.add(
                BuiltNode(
                    nodeNumber = nodeNum,
                    firstKeyBytes = currentFirstKey ?: ByteArray(8),
                    bytes = serializeBTreeNode(kind = -1, height = 1, records = currentRecords)
                )
            )
        }

        linkLevelNodes(leafNodes)

        // FIX #2: Build parent Index Node level(s) (kind = 0, height >= 2) whenever leafNodes.size > 1
        val allNodesAfterHeader = mutableListOf<BuiltNode>()
        allNodesAfterHeader.addAll(leafNodes)

        var currentLevelNodes: List<BuiltNode> = leafNodes
        var currentHeight = 1
        var nextNodeNumber = 1 + leafNodes.size

        while (currentLevelNodes.size > 1) {
            currentHeight++
            val parentLevelNodes = mutableListOf<BuiltNode>()
            var idxRecords = mutableListOf<ByteArray>()
            var parentFirstKey: ByteArray? = null
            var idxBytes = 14 + 2

            for (child in currentLevelNodes) {
                val ptrRec = ByteArray(child.firstKeyBytes.size + 4)
                System.arraycopy(child.firstKeyBytes, 0, ptrRec, 0, child.firstKeyBytes.size)
                ByteBuffer.wrap(ptrRec).order(ByteOrder.BIG_ENDIAN).putInt(child.firstKeyBytes.size, child.nodeNumber)

                if (idxRecords.isNotEmpty() && idxBytes + ptrRec.size + 2 > BTREE_NODE_SIZE) {
                    parentLevelNodes.add(
                        BuiltNode(
                            nodeNumber = nextNodeNumber++,
                            firstKeyBytes = parentFirstKey!!,
                            bytes = serializeBTreeNode(kind = 0, height = currentHeight, records = idxRecords)
                        )
                    )
                    idxRecords = mutableListOf()
                    parentFirstKey = null
                    idxBytes = 14 + 2
                }
                if (parentFirstKey == null) parentFirstKey = child.firstKeyBytes
                idxRecords.add(ptrRec)
                idxBytes += ptrRec.size + 2
            }
            if (idxRecords.isNotEmpty()) {
                parentLevelNodes.add(
                    BuiltNode(
                        nodeNumber = nextNodeNumber++,
                        firstKeyBytes = parentFirstKey!!,
                        bytes = serializeBTreeNode(kind = 0, height = currentHeight, records = idxRecords)
                    )
                )
            }
            linkLevelNodes(parentLevelNodes)
            allNodesAfterHeader.addAll(parentLevelNodes)
            currentLevelNodes = parentLevelNodes
        }

        val rootNodeNum = currentLevelNodes.first().nodeNumber
        val totalNodes = 1 + allNodesAfterHeader.size
        val headerNode = buildBTreeHeaderNode(
            treeDepth = currentHeight,
            rootNode = rootNodeNum,
            leafRecords = items.size,
            firstLeafNode = 1,
            lastLeafNode = leafNodes.size,
            nodeSize = BTREE_NODE_SIZE,
            maxKeyLength = 516,
            totalNodes = totalNodes,
            freeNodes = 0
        )

        val out = ByteArrayOutputStream(totalNodes * BTREE_NODE_SIZE)
        out.write(headerNode)
        for (node in allNodesAfterHeader) {
            out.write(node.bytes)
        }
        return out.toByteArray()
    }

    private fun linkLevelNodes(nodes: List<BuiltNode>) {
        for (i in nodes.indices) {
            val fLink = if (i < nodes.lastIndex) nodes[i + 1].nodeNumber else 0
            val bLink = if (i > 0) nodes[i - 1].nodeNumber else 0
            val bb = ByteBuffer.wrap(nodes[i].bytes).order(ByteOrder.BIG_ENDIAN)
            bb.putInt(0, fLink)
            bb.putInt(4, bLink)
        }
    }

    private fun buildEmptyExtentsBTree(): ByteArray = buildBTreeHeaderNode(
        treeDepth = 0,
        rootNode = 0,
        leafRecords = 0,
        firstLeafNode = 0,
        lastLeafNode = 0,
        nodeSize = BTREE_NODE_SIZE,
        maxKeyLength = 10,
        totalNodes = 1,
        freeNodes = 0
    )

    private fun buildBTreeHeaderNode(
        treeDepth: Int,
        rootNode: Int,
        leafRecords: Int,
        firstLeafNode: Int,
        lastLeafNode: Int,
        nodeSize: Int,
        maxKeyLength: Int,
        totalNodes: Int,
        freeNodes: Int
    ): ByteArray {
        val headerRec = ByteArray(106)
        val hb = ByteBuffer.wrap(headerRec).order(ByteOrder.BIG_ENDIAN)
        hb.putShort(0, treeDepth.toShort())
        hb.putInt(2, rootNode)
        hb.putInt(6, leafRecords)
        hb.putInt(10, firstLeafNode)
        hb.putInt(14, lastLeafNode)
        hb.putShort(18, nodeSize.toShort())
        hb.putShort(20, maxKeyLength.toShort())
        hb.putInt(22, totalNodes)
        hb.putInt(26, freeNodes)
        hb.putShort(30, 0)
        hb.putInt(32, nodeSize)
        headerRec[36] = 0
        headerRec[37] = 0xCF.toByte() // kHFSCaseFolding
        hb.putInt(38, 0x00000006) // kBTBigKeysMask | kBTVariableIndexKeysMask

        val userDataRec = ByteArray(128)
        val mapRecBytes = maxOf(256, ((totalNodes + 31) / 32) * 4)
        val mapRec = ByteArray(mapRecBytes)
        for (i in 0 until totalNodes) {
            val byteIdx = i ushr 3
            val bitIdx = 7 - (i and 7)
            if (byteIdx < mapRec.size) {
                mapRec[byteIdx] = (mapRec[byteIdx].toInt() or (1 shl bitIdx)).toByte()
            }
        }
        return serializeBTreeNode(kind = 1, height = 0, records = listOf(headerRec, userDataRec, mapRec))
    }

    private fun serializeBTreeNode(kind: Int, height: Int, records: List<ByteArray>): ByteArray {
        val node = ByteArray(BTREE_NODE_SIZE)
        val bb = ByteBuffer.wrap(node).order(ByteOrder.BIG_ENDIAN)
        bb.putInt(0, 0) // fLink
        bb.putInt(4, 0) // bLink
        node[8] = kind.toByte()
        node[9] = height.toByte()
        bb.putShort(10, records.size.toShort())
        bb.putShort(12, 0)

        var offset = 14
        val offsets = IntArray(records.size + 1)
        for (i in records.indices) {
            offsets[i] = offset
            val rec = records[i]
            System.arraycopy(rec, 0, node, offset, rec.size)
            offset += rec.size
        }
        offsets[records.size] = offset

        for (i in offsets.indices) {
            val offPos = BTREE_NODE_SIZE - (i + 1) * 2
            bb.putShort(offPos, offsets[i].toShort())
        }
        return node
    }

    private fun buildCatalogItem(parentCnid: Int, name: String, payload: ByteArray): CatalogNodeItem {
        val nameUtf16Be = name.toByteArray(Charsets.UTF_16BE)
        val keyLength = 6 + nameUtf16Be.size
        val keyBuf = ByteArray(2 + keyLength)
        val kb = ByteBuffer.wrap(keyBuf).order(ByteOrder.BIG_ENDIAN)
        kb.putShort(0, keyLength.toShort())
        kb.putInt(2, parentCnid)
        kb.putShort(6, name.length.toShort())
        System.arraycopy(nameUtf16Be, 0, keyBuf, 8, nameUtf16Be.size)

        val keyPad = if (keyBuf.size % 2 != 0) 1 else 0
        val rawLen = keyBuf.size + keyPad + payload.size
        val totalLen = if (rawLen % 2 != 0) rawLen + 1 else rawLen
        val combined = ByteArray(totalLen)
        System.arraycopy(keyBuf, 0, combined, 0, keyBuf.size)
        System.arraycopy(payload, 0, combined, keyBuf.size + keyPad, payload.size)
        return CatalogNodeItem(parentCnid, name, keyBuf, combined)
    }

    private fun buildFolderPayload(folderId: Int, valence: Int, timestampHfs: Int, mode: Int): ByteArray {
        val buf = ByteArray(88)
        val bb = ByteBuffer.wrap(buf).order(ByteOrder.BIG_ENDIAN)
        bb.putShort(0, 0x0001)
        bb.putShort(2, 0)
        bb.putInt(4, valence)
        bb.putInt(8, folderId)
        bb.putInt(12, timestampHfs)
        bb.putInt(16, timestampHfs)
        bb.putInt(20, timestampHfs)
        bb.putInt(24, timestampHfs)
        bb.putInt(28, 0)
        bb.putInt(32, 0)
        bb.putInt(36, 0)
        buf[40] = 0
        buf[41] = 0
        bb.putShort(42, mode.toShort())
        bb.putInt(44, 0)
        return buf
    }

    private fun buildFilePayload(
        cnid: Int,
        mtimeHfs: Int,
        mode: Int,
        isSymlink: Boolean,
        logicalSize: Long,
        startBlock: Int,
        blockCount: Int
    ): ByteArray {
        val buf = ByteArray(248)
        val bb = ByteBuffer.wrap(buf).order(ByteOrder.BIG_ENDIAN)
        bb.putShort(0, 0x0002)
        bb.putShort(2, 0x0002)
        bb.putInt(4, 0)
        bb.putInt(8, cnid)
        bb.putInt(12, mtimeHfs)
        bb.putInt(16, mtimeHfs)
        bb.putInt(20, mtimeHfs)
        bb.putInt(24, mtimeHfs)
        bb.putInt(28, 0)
        bb.putInt(32, 0)
        bb.putInt(36, 0)
        buf[40] = 0
        buf[41] = 0
        bb.putShort(42, mode.toShort())
        bb.putInt(44, 1)
        if (isSymlink) {
            System.arraycopy("slnk".toByteArray(Charsets.US_ASCII), 0, buf, 48, 4)
            System.arraycopy("rhap".toByteArray(Charsets.US_ASCII), 0, buf, 52, 4)
        }
        writeForkData(bb, 88, logicalSize, blockCount, startBlock)
        return buf
    }

    private fun buildThreadPayload(isFolder: Boolean, parentCnid: Int, nodeName: String): ByteArray {
        val nameUtf16Be = nodeName.toByteArray(Charsets.UTF_16BE)
        val buf = ByteArray(10 + nameUtf16Be.size)
        val bb = ByteBuffer.wrap(buf).order(ByteOrder.BIG_ENDIAN)
        bb.putShort(0, if (isFolder) 0x0003 else 0x0004)
        bb.putShort(2, 0)
        bb.putInt(4, parentCnid)
        bb.putShort(8, nodeName.length.toShort())
        System.arraycopy(nameUtf16Be, 0, buf, 10, nameUtf16Be.size)
        return buf
    }

    private fun writeForkData(
        bb: ByteBuffer,
        offset: Int,
        logicalSize: Long,
        totalBlocks: Int,
        startBlock: Int
    ) {
        bb.putLong(offset, logicalSize)
        bb.putInt(offset + 8, 0)
        bb.putInt(offset + 12, totalBlocks)
        bb.putInt(offset + 16, if (totalBlocks > 0) startBlock else 0)
        bb.putInt(offset + 20, totalBlocks)
    }

    private fun dateToHfsTimestamp(millis: Long): Int =
        ((millis / 1000L) + HFS_EPOCH_OFFSET).toInt()
}
