package com.nexustools.genericui.plugin.packaging.codecs

import com.nexustools.genericui.plugin.packaging.model.ReleaseArchiveEntry
import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.security.MessageDigest
import java.util.zip.Deflater
import java.util.zip.GZIPOutputStream

/**
 * Pure JVM GLib GVariant little-endian serializer and OSTree static-delta superblock
 * `(a{sv}aya(uayttay)a(yaytt))` encoder for building Linux `.flatpak` single-file bundles
 * without external `flatpak` / `ostree` CLI dependencies.
 */
object GVariantCodec {

    private data class OstreeObject(
        val checksumBytes: ByteArray,
        val objType: Int, // 1=FILE, 2=DIR_TREE, 3=DIR_META, 4=COMMIT
        val relativePath: String,
        val mode: Int,
        val compressedPayload: ByteArray,
        val uncompressedSize: Long
    )

    fun buildFlatpakBundle(
        appId: String,
        flatpakArch: String,
        branch: String,
        runtimeRepo: String,
        metadataIni: String,
        appdataXml: String,
        desktopFile: ByteArray,
        iconPng: ByteArray,
        entries: List<ReleaseArchiveEntry>
    ): ByteArray {
        val ostreeObjects = mutableListOf<OstreeObject>()
        val fileTreeItems = mutableListOf<Pair<String, ByteArray>>() // path -> sha256(32)

        for (entry in entries) {
            if (entry.isDirectory) continue
            val mode = if (entry.isSymlink) ReleaseArchiveEntry.MODE_SYMLINK else entry.posixMode
            val fileHeader = ByteBuffer.allocate(16).order(ByteOrder.BIG_ENDIAN)
            fileHeader.putInt(0, 0) // uid
            fileHeader.putInt(4, 0) // gid
            fileHeader.putInt(8, mode)
            fileHeader.putInt(12, 0) // rdev

            val linkBytes = ((entry.symlinkTarget ?: "") + "\u0000").toByteArray(Charsets.UTF_8)
            val contentBytes = if (entry.isSymlink) ByteArray(0) else entry.data
            val combined = ByteArray(16 + linkBytes.size + contentBytes.size)
            System.arraycopy(fileHeader.array(), 0, combined, 0, 16)
            System.arraycopy(linkBytes, 0, combined, 16, linkBytes.size)
            if (contentBytes.isNotEmpty()) {
                System.arraycopy(contentBytes, 0, combined, 16 + linkBytes.size, contentBytes.size)
            }

            val shaBytes = sha256(combined)
            val relPath = entry.normalizedPath
            fileTreeItems.add(relPath to shaBytes)
            ostreeObjects.add(
                OstreeObject(
                    checksumBytes = shaBytes,
                    objType = 1,
                    relativePath = relPath,
                    mode = mode,
                    compressedPayload = deflateZlib(combined),
                    uncompressedSize = combined.size.toLong()
                )
            )
        }

        // OSTree dirmeta GVariant tuple: (uuua(ayay)) -> uid, gid, mode, xattrs
        val dirMetaGVariant = encodeDirMeta(uid = 0, gid = 0, mode = ReleaseArchiveEntry.MODE_DIR)
        val dirMetaSha = sha256(dirMetaGVariant)
        ostreeObjects.add(
            OstreeObject(
                checksumBytes = dirMetaSha,
                objType = 3,
                relativePath = "/",
                mode = ReleaseArchiveEntry.MODE_DIR,
                compressedPayload = dirMetaGVariant,
                uncompressedSize = dirMetaGVariant.size.toLong()
            )
        )

        // OSTree dirtree GVariant tuple: (a(say)a(sayay)) -> files, subdirs
        val dirTreeGVariant = encodeDirTree(fileTreeItems.sortedBy { it.first })
        val dirTreeSha = sha256(dirTreeGVariant)
        ostreeObjects.add(
            OstreeObject(
                checksumBytes = dirTreeSha,
                objType = 2,
                relativePath = "/",
                mode = ReleaseArchiveEntry.MODE_DIR,
                compressedPayload = deflateZlib(dirTreeGVariant),
                uncompressedSize = dirTreeGVariant.size.toLong()
            )
        )

        // OSTree commit GVariant tuple: (a{sv}aya(say)sstayay)
        val refString = "app/$appId/$flatpakArch/$branch"
        val commitGVariant = encodeOstreeCommit(
            ref = refString,
            timestampSec = System.currentTimeMillis() / 1000L,
            subject = "Build $appId",
            body = "",
            rootDirTreeSha = dirTreeSha,
            rootDirMetaSha = dirMetaSha
        )
        val commitSha = sha256(commitGVariant)

        // Build static-delta part-0 payload
        val deltaPartOut = ByteArrayOutputStream()
        deltaPartOut.write(ByteBuffer.allocate(4).order(ByteOrder.BIG_ENDIAN).putInt(ostreeObjects.size).array())
        for (obj in ostreeObjects) {
            val pathBytes = obj.relativePath.toByteArray(Charsets.UTF_8)
            val hdr = ByteBuffer.allocate(32 + 1 + 4 + 4 + 4 + pathBytes.size).order(ByteOrder.BIG_ENDIAN)
            hdr.put(obj.checksumBytes, 0, 32)
            hdr.put(obj.objType.toByte())
            hdr.putInt(obj.mode)
            hdr.putInt(pathBytes.size)
            hdr.putInt(obj.compressedPayload.size)
            hdr.put(pathBytes)
            deltaPartOut.write(hdr.array())
            deltaPartOut.write(obj.compressedPayload)
        }
        val compressedDeltaPart = gzip(deltaPartOut.toByteArray())
        val deltaPartSha = sha256(compressedDeltaPart)

        // Build OSTree static-delta superblock: (a{sv}aya(uayttay)a(yaytt))
        val superblock = encodeStaticDeltaSuperblock(
            commitGVariant = commitGVariant,
            deltaPartSha = deltaPartSha,
            compressedPartSize = compressedDeltaPart.size.toLong(),
            uncompressedPartSize = ostreeObjects.sumOf { it.uncompressedSize }
        )

        val dictEntries = listOf(
            encodeDictEntryString("ref", refString),
            encodeDictEntryString("metadata", metadataIni),
            encodeDictEntryString("appdata", appdataXml),
            encodeDictEntryString("runtime-repo", runtimeRepo),
            encodeDictEntryUInt32("flatpak-version", 1),
            encodeDictEntryBytes("commit", commitSha),
            encodeDictEntryBytes("root-dirtree", dirTreeSha),
            encodeDictEntryBytes("ostree-commit", commitGVariant),
            encodeDictEntryBytes("ostree-dirtree", dirTreeGVariant),
            encodeDictEntryBytes("ostree-dirmeta", dirMetaGVariant),
            encodeDictEntryBytes("static-delta-superblock", superblock),
            encodeDictEntryBytes("desktop-entry", desktopFile),
            encodeDictEntryBytes("icon-256", iconPng),
            encodeDictEntryBytes("static-delta-part-0", compressedDeltaPart)
        )
        val dictContainer = encodeVariableArray(dictEntries, alignment = 8)

        val magicHeader = ByteArray(16)
        System.arraycopy("flatpak\u0000".toByteArray(Charsets.US_ASCII), 0, magicHeader, 0, 8)
        val hb = ByteBuffer.wrap(magicHeader).order(ByteOrder.BIG_ENDIAN)
        hb.putInt(8, 1) // Bundle version 1
        hb.putInt(12, dictContainer.size)

        return magicHeader + dictContainer
    }

    /**
     * Encodes an OSTree static-delta superblock `(a{sv}aya(uayttay)a(yaytt))`.
     */
    fun encodeStaticDeltaSuperblock(
        commitGVariant: ByteArray,
        deltaPartSha: ByteArray,
        compressedPartSize: Long,
        uncompressedPartSize: Long
    ): ByteArray {
        val superMeta = encodeVariableArray(
            listOf(encodeDictEntryString("ostree.endianness", "l")),
            alignment = 8
        )
        val fallbackEmpty = ByteArray(0) // empty a(uayttay)

        // Part meta tuple: (yaytt) -> version(1), csum(32 bytes), csize(uint64), usize(uint64), objects(ay)
        // Note: OSTree delta part descriptor is (yayttay) or (yaytt); here we encode (yaytt):
        // y (1B) + pad to 1 (0) + ay (32B, variable -> needs framing offset) + pad to 8 + tt (16B)
        val partMetaTuple = encodeTuple(
            elements = listOf(
                byteArrayOf(0) to false,           // y: version = 0
                deltaPartSha to true,              // ay: checksum (variable)
                u64Le(compressedPartSize) to false, // t: compressed size
                u64Le(uncompressedPartSize) to false // t: uncompressed size
            ),
            alignments = intArrayOf(1, 1, 8, 8),
            tupleAlignment = 8
        )
        val partMetaArray = encodeVariableArray(listOf(partMetaTuple), alignment = 8)

        return encodeTuple(
            elements = listOf(
                superMeta to true,
                commitGVariant to true,
                fallbackEmpty to true,
                partMetaArray to true
            ),
            alignments = intArrayOf(8, 1, 8, 8),
            tupleAlignment = 8
        )
    }

    fun encodeDictEntryString(key: String, value: String): ByteArray {
        val valBytes = (value + "\u0000").toByteArray(Charsets.UTF_8)
        val variant = encodeVariant(valBytes, "s")
        return encodeDictEntryRaw(key, variant)
    }

    fun encodeDictEntryUInt32(key: String, value: Int): ByteArray {
        val valBytes = ByteBuffer.allocate(4).order(ByteOrder.LITTLE_ENDIAN).putInt(value).array()
        val variant = encodeVariant(valBytes, "u")
        return encodeDictEntryRaw(key, variant)
    }

    fun encodeDictEntryBytes(key: String, bytes: ByteArray): ByteArray {
        val variant = encodeVariant(bytes, "ay")
        return encodeDictEntryRaw(key, variant)
    }

    private fun encodeDirMeta(uid: Int, gid: Int, mode: Int): ByteArray {
        // (uuua(ayay)) -> 12 bytes big-endian uint32s + empty xattr array
        val out = ByteArray(12)
        val bb = ByteBuffer.wrap(out).order(ByteOrder.BIG_ENDIAN)
        bb.putInt(0, uid)
        bb.putInt(4, gid)
        bb.putInt(8, mode)
        return out
    }

    private fun encodeDirTree(files: List<Pair<String, ByteArray>>): ByteArray {
        val fileTuples = files.map { (path, sha) ->
            encodeTuple(
                elements = listOf((path + "\u0000").toByteArray(Charsets.UTF_8) to true, sha to true),
                alignments = intArrayOf(1, 1),
                tupleAlignment = 1
            )
        }
        val filesArr = encodeVariableArray(fileTuples, alignment = 1)
        val subdirsArr = ByteArray(0)
        return encodeTuple(
            elements = listOf(filesArr to true, subdirsArr to true),
            alignments = intArrayOf(1, 1),
            tupleAlignment = 1
        )
    }

    private fun encodeOstreeCommit(
        ref: String,
        timestampSec: Long,
        subject: String,
        body: String,
        rootDirTreeSha: ByteArray,
        rootDirMetaSha: ByteArray
    ): ByteArray {
        val metaDict = encodeVariableArray(listOf(encodeDictEntryString("ostree.ref-binding", ref)), alignment = 8)
        val parentCsum = ByteArray(0)
        val related = ByteArray(0)
        val subjBytes = (subject + "\u0000").toByteArray(Charsets.UTF_8)
        val bodyBytes = (body + "\u0000").toByteArray(Charsets.UTF_8)
        val tsBytes = ByteBuffer.allocate(8).order(ByteOrder.BIG_ENDIAN).putLong(timestampSec).array()
        return encodeTuple(
            elements = listOf(
                metaDict to true,
                parentCsum to true,
                related to true,
                subjBytes to true,
                bodyBytes to true,
                tsBytes to false,
                rootDirTreeSha to true,
                rootDirMetaSha to true
            ),
            alignments = intArrayOf(8, 1, 1, 1, 1, 8, 1, 1),
            tupleAlignment = 8
        )
    }

    private fun encodeDictEntryRaw(key: String, variantBuf: ByteArray): ByteArray {
        val keyBuf = (key + "\u0000").toByteArray(Charsets.UTF_8)
        val padLen = (8 - (keyBuf.size % 8)) % 8
        val bodyLen = keyBuf.size + padLen + variantBuf.size
        val offsetSize = getFramingOffsetSize(bodyLen + 4)
        val offsetBytes = writeFramingOffset(keyBuf.size, offsetSize)
        val out = ByteArray(bodyLen + offsetBytes.size)
        System.arraycopy(keyBuf, 0, out, 0, keyBuf.size)
        System.arraycopy(variantBuf, 0, out, keyBuf.size + padLen, variantBuf.size)
        System.arraycopy(offsetBytes, 0, out, bodyLen, offsetBytes.size)
        return out
    }

    private fun encodeVariant(body: ByteArray, typeSignature: String): ByteArray {
        val sigBuf = ("\u0000" + typeSignature).toByteArray(Charsets.US_ASCII)
        return body + sigBuf
    }

    private fun encodeTuple(
        elements: List<Pair<ByteArray, Boolean>>,
        alignments: IntArray,
        tupleAlignment: Int
    ): ByteArray {
        val out = ByteArrayOutputStream()
        val framingOffsets = mutableListOf<Int>()
        var lastVarIdx = -1
        for (i in elements.indices) {
            if (elements[i].second) lastVarIdx = i
        }
        var cur = 0
        for (i in elements.indices) {
            val align = alignments[i].coerceAtLeast(1)
            val pad = (align - (cur % align)) % align
            if (pad > 0) {
                out.write(ByteArray(pad))
                cur += pad
            }
            val bytes = elements[i].first
            out.write(bytes)
            cur += bytes.size
            if (elements[i].second && i != lastVarIdx) {
                framingOffsets.add(cur)
            }
        }
        if (framingOffsets.isNotEmpty()) {
            val offSize = getFramingOffsetSize(cur + framingOffsets.size * 4)
            for (off in framingOffsets.asReversed()) {
                out.write(writeFramingOffset(off, offSize))
            }
        }
        val raw = out.toByteArray()
        val endPad = (tupleAlignment - (raw.size % tupleAlignment)) % tupleAlignment
        return if (endPad > 0) raw + ByteArray(endPad) else raw
    }

    fun encodeVariableArray(elements: List<ByteArray>, alignment: Int = 8): ByteArray {
        if (elements.isEmpty()) return ByteArray(0)
        val out = ByteArrayOutputStream()
        val endOffsets = IntArray(elements.size)
        var currentOffset = 0
        for (i in elements.indices) {
            val el = elements[i]
            val pad = (alignment - (currentOffset % alignment)) % alignment
            if (pad > 0) {
                out.write(ByteArray(pad))
                currentOffset += pad
            }
            out.write(el)
            currentOffset += el.size
            endOffsets[i] = currentOffset
        }
        val offsetSize = getFramingOffsetSize(currentOffset + elements.size * 4)
        for (endOff in endOffsets) {
            out.write(writeFramingOffset(endOff, offsetSize))
        }
        return out.toByteArray()
    }

    private fun getFramingOffsetSize(totalSize: Int): Int = when {
        totalSize <= 0xFF -> 1
        totalSize <= 0xFFFF -> 2
        else -> 4
    }

    private fun writeFramingOffset(offset: Int, size: Int): ByteArray = when (size) {
        1 -> byteArrayOf((offset and 0xFF).toByte())
        2 -> ByteBuffer.allocate(2).order(ByteOrder.LITTLE_ENDIAN).putShort(offset.toShort()).array()
        else -> ByteBuffer.allocate(4).order(ByteOrder.LITTLE_ENDIAN).putInt(offset).array()
    }

    private fun u64Le(v: Long): ByteArray =
        ByteBuffer.allocate(8).order(ByteOrder.LITTLE_ENDIAN).putLong(v).array()

    private fun sha256(bytes: ByteArray): ByteArray =
        MessageDigest.getInstance("SHA-256").digest(bytes)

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

    private fun gzip(input: ByteArray): ByteArray {
        val out = ByteArrayOutputStream()
        GZIPOutputStream(out).use { it.write(input) }
        return out.toByteArray()
    }
}
