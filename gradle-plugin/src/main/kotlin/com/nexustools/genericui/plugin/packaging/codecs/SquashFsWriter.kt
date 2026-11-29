package com.nexustools.genericui.plugin.packaging.codecs

import com.nexustools.genericui.plugin.packaging.model.ReleaseArchiveEntry
import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.zip.Deflater

/**
 * Pure JVM SquashFS 4.0 Little-Endian (`hsqs` magic `0x73717368`) filesystem image builder
 * with zlib-compressed 128 KiB data blocks, 8 KiB metadata blocks, inode table, directory table,
 * and ID table for building Type 2 Linux `.AppImage` bundles without external `mksquashfs`.
 */
object SquashFsWriter {

    const val SQUASHFS_MAGIC: Int = 0x73717368 // 'h','s','q','s' LE
    private const val SUPERBLOCK_SIZE = 96
    private const val METADATA_BLOCK_MAX = 8192
    private const val FLAG_NO_FRAGMENTS = 0x0010

    private class TreeNode(
        val name: String,
        val isDir: Boolean,
        val entry: ReleaseArchiveEntry? = null
    ) {
        val children = linkedMapOf<String, TreeNode>()
        var inodeNumber: Int = 0
        var inodeBlockOffset: Int = 0
        var inodeOffsetInBlock: Int = 0
        var dataBlocksStart: Long = 0L
        var dataBlockSizes: IntArray = IntArray(0)
        var dirTableStartBlock: Int = 0
        var dirTableOffset: Int = 0
        var dirTableSize: Int = 0
    }

    fun buildSquashFs(
        entries: List<ReleaseArchiveEntry>,
        blockSize: Int = 131072,
        mtimeSeconds: Int = (System.currentTimeMillis() / 1000L).toInt()
    ): ByteArray {
        val blockLog = Integer.numberOfTrailingZeros(blockSize).coerceIn(12, 20)
        val effectiveBlockSize = 1 shl blockLog

        // 1. Build in-memory directory tree rooted at ""
        val root = TreeNode("", isDir = true)
        for (entry in entries) {
            val clean = entry.normalizedPath.trim('/')
            if (clean.isEmpty()) continue
            val parts = clean.split('/').filter { it.isNotEmpty() }
            var current = root
            for (i in 0 until parts.lastIndex) {
                val part = parts[i]
                current = current.children.getOrPut(part) { TreeNode(part, isDir = true) }
            }
            val leafName = parts.last()
            if (entry.isDirectory) {
                current.children.getOrPut(leafName) { TreeNode(leafName, isDir = true, entry = entry) }
            } else {
                current.children[leafName] = TreeNode(leafName, isDir = false, entry = entry)
            }
        }

        // Collect all nodes in deterministic BFS/DFS order (children sorted lexicographically)
        val allNodes = mutableListOf<TreeNode>()
        fun collect(node: TreeNode) {
            allNodes.add(node)
            for (child in node.children.values.sortedBy { it.name }) {
                collect(child)
            }
        }
        collect(root)
        for (i in allNodes.indices) {
            allNodes[i].inodeNumber = i + 1
        }

        // 2. Write regular file data blocks starting at offset 96 (right after superblock)
        val dataOut = ByteArrayOutputStream()
        var currentFileOffset = SUPERBLOCK_SIZE.toLong()
        for (node in allNodes) {
            if (!node.isDir && node.entry != null && !node.entry.isSymlink) {
                val raw = node.entry.data
                if (raw.isEmpty()) {
                    node.dataBlocksStart = currentFileOffset
                    node.dataBlockSizes = IntArray(0)
                } else {
                    node.dataBlocksStart = currentFileOffset
                    val numChunks = (raw.size + effectiveBlockSize - 1) / effectiveBlockSize
                    val sizes = IntArray(numChunks)
                    for (c in 0 until numChunks) {
                        val start = c * effectiveBlockSize
                        val end = minOf(raw.size, start + effectiveBlockSize)
                        val chunk = raw.copyOfRange(start, end)
                        val deflated = deflateZlib(chunk)
                        if (deflated.size < chunk.size) {
                            dataOut.write(deflated)
                            sizes[c] = deflated.size
                            currentFileOffset += deflated.size.toLong()
                        } else {
                            dataOut.write(chunk)
                            sizes[c] = chunk.size or (1 shl 24) // uncompressed block bit
                            currentFileOffset += chunk.size.toLong()
                        }
                    }
                    node.dataBlockSizes = sizes
                }
            }
        }
        val dataBlocksBytes = dataOut.toByteArray()

        // 3. Two-pass serialization for Inode Table & Directory Table:
        //    Pass 1 computes inode locations, then builds Directory Table so directories know their
        //    dirTableStartBlock / dirTableOffset / dirTableSize, then Pass 2 writes final Inode Table.
        val inodeBuilderPass1 = MetadataStreamBuilder()
        writeInodes(allNodes, root, inodeBuilderPass1, mtimeSeconds)
        inodeBuilderPass1.finish()

        val dirBuilder = MetadataStreamBuilder()
        writeDirectories(allNodes, dirBuilder)
        val dirTableBytes = dirBuilder.finish()

        val inodeBuilderFinal = MetadataStreamBuilder()
        writeInodes(allNodes, root, inodeBuilderFinal, mtimeSeconds)
        val inodeTableBytes = inodeBuilderFinal.finish()

        val inodeTableStart = SUPERBLOCK_SIZE.toLong() + dataBlocksBytes.size.toLong()
        val directoryTableStart = inodeTableStart + inodeTableBytes.size.toLong()

        // 4. ID Table (single UID/GID = 0)
        val idBlockBuilder = MetadataStreamBuilder()
        idBlockBuilder.write(ByteArray(4)) // uint32 LE 0
        val idMetaBytes = idBlockBuilder.finish()
        val idTableBlockStart = directoryTableStart + dirTableBytes.size.toLong()
        val idTableLookupStart = idTableBlockStart + idMetaBytes.size.toLong()
        val idLookupPtr = ByteBuffer.allocate(8).order(ByteOrder.LITTLE_ENDIAN).putLong(idTableBlockStart).array()

        val bytesUsed = idTableLookupStart + 8L
        val paddedTotalSize = ((bytesUsed + 4095L) / 4096L) * 4096L

        val rootInodeRef = (root.inodeBlockOffset.toLong() shl 16) or (root.inodeOffsetInBlock.toLong() and 0xFFFFL)

        // 5. Superblock (96 bytes)
        val sbBytes = ByteArray(SUPERBLOCK_SIZE)
        val sb = ByteBuffer.wrap(sbBytes).order(ByteOrder.LITTLE_ENDIAN)
        sb.putInt(0, SQUASHFS_MAGIC)
        sb.putInt(4, allNodes.size)
        sb.putInt(8, mtimeSeconds)
        sb.putInt(12, effectiveBlockSize)
        sb.putInt(16, 0) // fragments = 0
        sb.putShort(20, 1) // compression = 1 (gzip/zlib)
        sb.putShort(22, blockLog.toShort())
        sb.putShort(24, FLAG_NO_FRAGMENTS.toShort())
        sb.putShort(26, 1) // no_ids = 1
        sb.putShort(28, 4) // s_major = 4
        sb.putShort(30, 0) // s_minor = 0
        sb.putLong(32, rootInodeRef)
        sb.putLong(40, bytesUsed)
        sb.putLong(48, idTableLookupStart)
        sb.putLong(56, -1L) // xattr_id_table_start
        sb.putLong(64, inodeTableStart)
        sb.putLong(72, directoryTableStart)
        sb.putLong(80, -1L) // fragment_table_start
        sb.putLong(88, -1L) // lookup_table_start

        val out = ByteArrayOutputStream(paddedTotalSize.toInt())
        out.write(sbBytes)
        out.write(dataBlocksBytes)
        out.write(inodeTableBytes)
        out.write(dirTableBytes)
        out.write(idMetaBytes)
        out.write(idLookupPtr)
        val padLen = (paddedTotalSize - bytesUsed).toInt()
        if (padLen > 0) out.write(ByteArray(padLen))
        return out.toByteArray()
    }

    private fun writeInodes(
        allNodes: List<TreeNode>,
        root: TreeNode,
        builder: MetadataStreamBuilder,
        mtimeSeconds: Int
    ) {
        val parentMap = HashMap<TreeNode, TreeNode>()
        parentMap[root] = root
        for (n in allNodes) {
            for (c in n.children.values) parentMap[c] = n
        }

        for (node in allNodes) {
            val pos = builder.currentPosition()
            node.inodeBlockOffset = pos.first
            node.inodeOffsetInBlock = pos.second

            val entry = node.entry
            val mtime = entry?.let { (it.mtimeMillis / 1000L).toInt() } ?: mtimeSeconds
            when {
                node.isDir -> {
                    val modeBits = (entry?.posixMode ?: ReleaseArchiveEntry.MODE_DIR) and 0x0FFF
                    val subDirCount = node.children.values.count { it.isDir }
                    val parentInode = parentMap[node]?.inodeNumber ?: 1
                    val buf = ByteBuffer.allocate(32).order(ByteOrder.LITTLE_ENDIAN)
                    buf.putShort(1) // basic directory
                    buf.putShort(modeBits.toShort())
                    buf.putShort(0) // uid_idx
                    buf.putShort(0) // gid_idx
                    buf.putInt(mtime)
                    buf.putInt(node.inodeNumber)
                    buf.putInt(node.dirTableStartBlock)
                    buf.putInt(2 + subDirCount)
                    buf.putShort((node.dirTableSize + 3).toShort())
                    buf.putShort(node.dirTableOffset.toShort())
                    buf.putInt(parentInode)
                    builder.write(buf.array())
                }
                entry != null && entry.isSymlink -> {
                    val targetBytes = (entry.symlinkTarget ?: entry.data.toString(Charsets.UTF_8)).toByteArray(Charsets.UTF_8)
                    val modeBits = entry.posixMode and 0x0FFF
                    val buf = ByteBuffer.allocate(24 + targetBytes.size).order(ByteOrder.LITTLE_ENDIAN)
                    buf.putShort(3) // basic symlink
                    buf.putShort(modeBits.toShort())
                    buf.putShort(0)
                    buf.putShort(0)
                    buf.putInt(mtime)
                    buf.putInt(node.inodeNumber)
                    buf.putInt(1) // nlink
                    buf.putInt(targetBytes.size)
                    buf.put(targetBytes)
                    builder.write(buf.array())
                }
                else -> {
                    val rawSize = entry?.data?.size ?: 0
                    val modeBits = (entry?.posixMode ?: ReleaseArchiveEntry.MODE_FILE) and 0x0FFF
                    val sizes = node.dataBlockSizes
                    val buf = ByteBuffer.allocate(32 + sizes.size * 4).order(ByteOrder.LITTLE_ENDIAN)
                    buf.putShort(2) // basic file
                    buf.putShort(modeBits.toShort())
                    buf.putShort(0)
                    buf.putShort(0)
                    buf.putInt(mtime)
                    buf.putInt(node.inodeNumber)
                    buf.putInt(node.dataBlocksStart.toInt())
                    buf.putInt(-1) // frag_index = 0xFFFFFFFF
                    buf.putInt(0) // block_offset
                    buf.putInt(rawSize)
                    for (sz in sizes) buf.putInt(sz)
                    builder.write(buf.array())
                }
            }
        }
    }

    private fun writeDirectories(allNodes: List<TreeNode>, builder: MetadataStreamBuilder) {
        for (node in allNodes) {
            if (!node.isDir) continue
            val pos = builder.currentPosition()
            node.dirTableStartBlock = pos.first
            node.dirTableOffset = pos.second

            val childrenSorted = node.children.values.sortedBy { it.name }
            if (childrenSorted.isEmpty()) {
                node.dirTableSize = 0
                continue
            }

            val dirBytes = ByteArrayOutputStream()
            // Group into directory headers by same inodeBlockOffset (SquashFS spec)
            var idx = 0
            while (idx < childrenSorted.size) {
                val firstChild = childrenSorted[idx]
                val startBlock = firstChild.inodeBlockOffset
                val baseInode = firstChild.inodeNumber
                val group = mutableListOf<TreeNode>()
                while (idx < childrenSorted.size &&
                    group.size < 256 &&
                    childrenSorted[idx].inodeBlockOffset == startBlock &&
                    (childrenSorted[idx].inodeNumber - baseInode) in -32768..32767
                ) {
                    group.add(childrenSorted[idx])
                    idx++
                }

                val hdr = ByteBuffer.allocate(12).order(ByteOrder.LITTLE_ENDIAN)
                hdr.putInt(group.size - 1)
                hdr.putInt(startBlock)
                hdr.putInt(baseInode)
                dirBytes.write(hdr.array())

                for (child in group) {
                    val nameBytes = child.name.toByteArray(Charsets.UTF_8)
                    val typeCode = when {
                        child.isDir -> 1
                        child.entry?.isSymlink == true -> 3
                        else -> 2
                    }
                    val rec = ByteBuffer.allocate(8 + nameBytes.size).order(ByteOrder.LITTLE_ENDIAN)
                    rec.putShort(child.inodeOffsetInBlock.toShort())
                    rec.putShort((child.inodeNumber - baseInode).toShort())
                    rec.putShort(typeCode.toShort())
                    rec.putShort((nameBytes.size - 1).toShort())
                    rec.put(nameBytes)
                    dirBytes.write(rec.array())
                }
            }

            val rawDir = dirBytes.toByteArray()
            node.dirTableSize = rawDir.size
            builder.write(rawDir)
        }
    }

    private class MetadataStreamBuilder {
        private val blocksOut = ByteArrayOutputStream()
        private var currentUncompressed = ByteArrayOutputStream()
        private var currentBlockStartOffset = 0

        fun currentPosition(): Pair<Int, Int> =
            currentBlockStartOffset to currentUncompressed.size()

        fun write(bytes: ByteArray) {
            var pos = 0
            while (pos < bytes.size) {
                val space = METADATA_BLOCK_MAX - currentUncompressed.size()
                val take = minOf(space, bytes.size - pos)
                currentUncompressed.write(bytes, pos, take)
                pos += take
                if (currentUncompressed.size() == METADATA_BLOCK_MAX) {
                    flushBlock()
                }
            }
        }

        fun finish(): ByteArray {
            if (currentUncompressed.size() > 0) {
                flushBlock()
            }
            return blocksOut.toByteArray()
        }

        private fun flushBlock() {
            val raw = currentUncompressed.toByteArray()
            val deflated = deflateZlib(raw)
            val hdr = ByteArray(2)
            val useDeflated = deflated.size < raw.size
            val lenField = if (useDeflated) deflated.size else (raw.size or 0x8000)
            hdr[0] = (lenField and 0xFF).toByte()
            hdr[1] = ((lenField ushr 8) and 0xFF).toByte()
            blocksOut.write(hdr)
            blocksOut.write(if (useDeflated) deflated else raw)
            currentBlockStartOffset = blocksOut.size()
            currentUncompressed = ByteArrayOutputStream()
        }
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
