package com.nexustools.genericui.plugin.packaging.builders

import com.nexustools.genericui.plugin.packaging.codecs.CpioNewcWriter
import com.nexustools.genericui.plugin.packaging.model.ReleaseAppMetadata
import com.nexustools.genericui.plugin.packaging.model.ReleaseArchiveEntry
import com.nexustools.genericui.plugin.packaging.model.ReleaseBuildRequest
import com.nexustools.genericui.plugin.packaging.model.ReleasePackageFormat
import java.io.ByteArrayOutputStream
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.security.MessageDigest

/**
 * Pure JVM RPM v3.0 package builder (`0xEDABEEDB` lead + signature header + immutable main header +
 * gzipped SVR4 `070701` newc CPIO payload) without requiring `rpmbuild`.
 */
class LinuxRpmBuilder : ReleaseFormatBuilder {
    override val format: ReleasePackageFormat = ReleasePackageFormat.LINUX_RPM

    private class HeaderTag(
        val tag: Int,
        val type: Int,
        val count: Int,
        val data: ByteArray,
        val align: Int = 1
    )

    override fun build(
        request: ReleaseBuildRequest,
        entries: List<ReleaseArchiveEntry>,
        metadata: ReleaseAppMetadata
    ): File {
        val rpmCfg = request.packagingConfig.linux.rpm
        val pkgSlug = ReleaseBuilderSupport.resolveLinuxSlug(request, metadata)
        val rpmVersion = metadata.version.replace('-', '_')
        val release = rpmCfg.release.ifBlank { "1" }
        val rpmArch = request.arch.rpmArch
        val variantSuffix = if (request.variant.equals("development", ignoreCase = true)) "-dev" else ""
        val outFile = File(request.outputDir, "$pkgSlug-$rpmVersion$variantSuffix-$release.$rpmArch.rpm")

        val installPrefix = rpmCfg.installPrefix.trim('/').ifEmpty { "opt" }
        val installRoot = "$installPrefix/$pkgSlug"
        val pngIcon = ReleaseBuilderSupport.resolvePngIconBytes(request, metadata, 256)
        val now = System.currentTimeMillis()

        val cpioEntries = mutableListOf<ReleaseArchiveEntry>()
        for (entry in entries) {
            val rel = entry.normalizedPath
            if (rel.isEmpty()) continue
            cpioEntries.add(entry.copy(relativePath = "$installRoot/$rel"))
        }

        val extraArgs = request.packagingConfig.linux.executableArgs
            .filter { it.isNotBlank() }
            .joinToString(" ")
            .let { if (it.isNotEmpty()) " $it" else "" }
        val launcherScript = "#!/bin/sh\nexec \"/$installPrefix/$pkgSlug/${metadata.executableName}\"$extraArgs \"\$@\"\n"
        cpioEntries.add(
            ReleaseArchiveEntry(
                relativePath = "usr/bin/$pkgSlug",
                data = launcherScript.toByteArray(Charsets.UTF_8),
                posixMode = ReleaseArchiveEntry.MODE_EXEC,
                mtimeMillis = now
            )
        )

        val categories = ReleaseBuilderSupport.resolveLinuxCategories(request, metadata)
        val desktopContent = ReleaseBuilderSupport.buildDesktopEntry(
            appName = metadata.appName,
            description = metadata.description,
            execCommand = "/usr/bin/$pkgSlug %U",
            iconName = pkgSlug,
            categories = categories,
            mimeTypes = request.packagingConfig.linux.mimeTypes,
            wmClass = metadata.linuxStartupWmClass.ifBlank { metadata.executableName },
            terminal = metadata.linuxTerminal
        )
        cpioEntries.add(
            ReleaseArchiveEntry(
                relativePath = "usr/share/applications/$pkgSlug.desktop",
                data = desktopContent.toByteArray(Charsets.UTF_8),
                posixMode = ReleaseArchiveEntry.MODE_FILE,
                mtimeMillis = now
            )
        )
        cpioEntries.add(
            ReleaseArchiveEntry(
                relativePath = "usr/share/icons/hicolor/256x256/apps/$pkgSlug.png",
                data = pngIcon,
                posixMode = ReleaseArchiveEntry.MODE_FILE,
                mtimeMillis = now
            )
        )

        val uncompressedCpio = CpioNewcWriter.encodeCpio(cpioEntries)
        val payloadGz = CpioNewcWriter.encodeCpioGz(cpioEntries)
        val payloadSha256Hex = sha256Hex(payloadGz)

        // Build file list metadata for RPM main header
        val fileEntries = cpioEntries.filter { !it.isDirectory }
        val dirIndexMap = linkedMapOf<String, Int>()
        val dirNames = mutableListOf<String>()
        val baseNames = mutableListOf<String>()
        val dirIndexes = IntArray(fileEntries.size)
        val fileSizes = IntArray(fileEntries.size)
        val fileModes = ShortArray(fileEntries.size)
        val fileMtimes = IntArray(fileEntries.size)
        val fileMd5s = mutableListOf<String>()
        val fileLinkTos = mutableListOf<String>()
        val fileFlags = IntArray(fileEntries.size)
        val fileUsers = MutableList(fileEntries.size) { "root" }
        val fileGroups = MutableList(fileEntries.size) { "root" }
        val md5Digest = MessageDigest.getInstance("MD5")

        var totalPayloadFileBytes = 0
        for (i in fileEntries.indices) {
            val fe = fileEntries[i]
            val abs = "/${fe.normalizedPath}"
            val lastSlash = abs.lastIndexOf('/')
            val dir = abs.substring(0, lastSlash + 1)
            val base = abs.substring(lastSlash + 1)
            val dirIdx = dirIndexMap.getOrPut(dir) {
                dirNames.add(dir)
                dirNames.lastIndex
            }
            dirIndexes[i] = dirIdx
            baseNames.add(base)
            fileSizes[i] = if (fe.isSymlink) (fe.symlinkTarget?.length ?: 0) else fe.data.size
            if (!fe.isSymlink) totalPayloadFileBytes += fe.data.size
            fileModes[i] = fe.posixMode.toShort()
            fileMtimes[i] = (fe.mtimeMillis / 1000L).toInt()
            fileMd5s.add(
                if (fe.isSymlink) ""
                else md5Digest.digest(fe.data).joinToString("") { "%02x".format(it.toInt() and 0xFF) }
            )
            fileLinkTos.add(fe.symlinkTarget ?: "")
            fileFlags[i] = 0
        }

        val mainHeader = encodeRpmHeader(
            immutableTag = 63,
            tags = listOf(
                tagString(1000, pkgSlug),
                tagString(1001, rpmVersion),
                tagString(1002, release),
                tagI18nString(1004, metadata.description.ifBlank { metadata.appName }),
                tagI18nString(1005, metadata.description.ifBlank { metadata.appName }),
                tagInt32(1009, totalPayloadFileBytes),
                tagString(1014, metadata.license.ifBlank { "Proprietary" }),
                tagI18nString(1016, rpmCfg.group),
                tagString(1020, metadata.homepageUrl.ifBlank { "https://github.com/NexusTools" }),
                tagString(1021, "linux"),
                tagString(1022, rpmArch),
                tagInt32Array(1028, fileSizes),
                tagInt16Array(1030, fileModes),
                tagInt32Array(1034, fileMtimes),
                tagStringArray(1035, fileMd5s),
                tagStringArray(1036, fileLinkTos),
                tagInt32Array(1037, fileFlags),
                tagStringArray(1039, fileUsers),
                tagStringArray(1040, fileGroups),
                tagInt32Array(1116, dirIndexes),
                tagStringArray(1117, baseNames),
                tagStringArray(1118, dirNames),
                tagString(1124, "cpio"),
                tagString(1125, "gzip"),
                tagString(1126, "6"),
                tagString(5092, payloadSha256Hex)
            )
        )

        val headerPlusPayload = mainHeader + payloadGz
        val headerSha1Hex = sha1Hex(mainHeader)
        val headerSha256Hex = sha256Hex(mainHeader)
        val md5OfHeaderAndPayload = MessageDigest.getInstance("MD5").digest(headerPlusPayload)

        val sigHeaderRaw = encodeRpmHeader(
            immutableTag = 62,
            tags = listOf(
                tagString(269, headerSha1Hex),
                tagString(273, headerSha256Hex),
                tagInt32(1000, headerPlusPayload.size),
                tagBin(1004, md5OfHeaderAndPayload),
                tagInt32(1007, uncompressedCpio.size)
            )
        )
        val sigPad = (8 - (sigHeaderRaw.size % 8)) % 8
        val sigHeaderPadded = if (sigPad > 0) sigHeaderRaw + ByteArray(sigPad) else sigHeaderRaw

        val lead = buildLead(
            name = "$pkgSlug-$rpmVersion-$release",
            archNum = request.arch.rpmArchNum
        )

        val out = ByteArrayOutputStream(lead.size + sigHeaderPadded.size + headerPlusPayload.size)
        out.write(lead)
        out.write(sigHeaderPadded)
        out.write(headerPlusPayload)

        outFile.parentFile?.mkdirs()
        outFile.writeBytes(out.toByteArray())
        return outFile
    }

    private fun buildLead(name: String, archNum: Int): ByteArray {
        val lead = ByteArray(96)
        val bb = ByteBuffer.wrap(lead).order(ByteOrder.BIG_ENDIAN)
        bb.putInt(0, 0xEDABEEDB.toInt())
        lead[4] = 3 // major = 3
        lead[5] = 0 // minor = 0
        bb.putShort(6, 0) // binary RPM
        bb.putShort(8, archNum.toShort())
        val nameBytes = name.toByteArray(Charsets.US_ASCII)
        System.arraycopy(nameBytes, 0, lead, 10, minOf(65, nameBytes.size))
        bb.putShort(76, 1) // OS = Linux
        bb.putShort(78, 5) // signature_type = RPMSIG_HEADERSIG
        return lead
    }

    private fun encodeRpmHeader(immutableTag: Int, tags: List<HeaderTag>): ByteArray {
        val sortedTags = tags.sortedBy { it.tag }
        val dataOut = ByteArrayOutputStream()
        val indexEntries = ArrayList<ByteArray>(sortedTags.size + 1)

        for (t in sortedTags) {
            val align = t.align.coerceAtLeast(1)
            val pad = (align - (dataOut.size() % align)) % align
            if (pad > 0) dataOut.write(ByteArray(pad))
            val offset = dataOut.size()
            dataOut.write(t.data)

            val idx = ByteBuffer.allocate(16).order(ByteOrder.BIG_ENDIAN)
            idx.putInt(0, t.tag)
            idx.putInt(4, t.type)
            idx.putInt(8, offset)
            idx.putInt(12, t.count)
            indexEntries.add(idx.array())
        }

        // Immutable region trailer record (16 bytes at end of data store)
        val totalCount = sortedTags.size + 1
        val regionOffset = dataOut.size()
        val trailer = ByteBuffer.allocate(16).order(ByteOrder.BIG_ENDIAN)
        trailer.putInt(0, immutableTag)
        trailer.putInt(4, 7) // RPM_BIN_TYPE
        trailer.putInt(8, -(totalCount * 16))
        trailer.putInt(12, 16)
        dataOut.write(trailer.array())

        val immutableIdx = ByteBuffer.allocate(16).order(ByteOrder.BIG_ENDIAN)
        immutableIdx.putInt(0, immutableTag)
        immutableIdx.putInt(4, 7)
        immutableIdx.putInt(8, regionOffset)
        immutableIdx.putInt(12, 16)

        val dataBytes = dataOut.toByteArray()
        val header = ByteArrayOutputStream(16 + totalCount * 16 + dataBytes.size)
        val prelude = ByteBuffer.allocate(16).order(ByteOrder.BIG_ENDIAN)
        prelude.putInt(0, 0x8EADE801.toInt())
        prelude.putInt(4, 0) // reserved
        prelude.putInt(8, totalCount)
        prelude.putInt(12, dataBytes.size)
        header.write(prelude.array())
        header.write(immutableIdx.array())
        for (ie in indexEntries) header.write(ie)
        header.write(dataBytes)
        return header.toByteArray()
    }

    private fun tagInt32(tag: Int, value: Int): HeaderTag =
        HeaderTag(tag, 4, 1, ByteBuffer.allocate(4).order(ByteOrder.BIG_ENDIAN).putInt(value).array(), align = 4)

    private fun tagInt32Array(tag: Int, values: IntArray): HeaderTag {
        val bb = ByteBuffer.allocate(values.size * 4).order(ByteOrder.BIG_ENDIAN)
        for (v in values) bb.putInt(v)
        return HeaderTag(tag, 4, values.size, bb.array(), align = 4)
    }

    private fun tagInt16Array(tag: Int, values: ShortArray): HeaderTag {
        val bb = ByteBuffer.allocate(values.size * 2).order(ByteOrder.BIG_ENDIAN)
        for (v in values) bb.putShort(v)
        return HeaderTag(tag, 3, values.size, bb.array(), align = 2)
    }

    private fun tagString(tag: Int, value: String): HeaderTag =
        HeaderTag(tag, 6, 1, (value + "\u0000").toByteArray(Charsets.UTF_8))

    private fun tagI18nString(tag: Int, value: String): HeaderTag =
        HeaderTag(tag, 9, 1, (value + "\u0000").toByteArray(Charsets.UTF_8))

    private fun tagStringArray(tag: Int, values: List<String>): HeaderTag {
        val out = ByteArrayOutputStream()
        for (v in values) {
            out.write((v + "\u0000").toByteArray(Charsets.UTF_8))
        }
        return HeaderTag(tag, 8, values.size, out.toByteArray())
    }

    private fun tagBin(tag: Int, value: ByteArray): HeaderTag =
        HeaderTag(tag, 7, value.size, value)

    private fun sha1Hex(bytes: ByteArray): String =
        MessageDigest.getInstance("SHA-1").digest(bytes).joinToString("") { "%02x".format(it.toInt() and 0xFF) }

    private fun sha256Hex(bytes: ByteArray): String =
        MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it.toInt() and 0xFF) }
}
