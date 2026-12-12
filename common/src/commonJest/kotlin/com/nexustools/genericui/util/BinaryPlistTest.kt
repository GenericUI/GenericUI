package com.nexustools.genericui.util

import com.nexustools.knode.codecs.BinarySerializable
import com.nexustools.knode.codecs.BinaryCodec
import com.nexustools.knode.codecs.BinaryCodecRegistry
import com.nexustools.knode.codecs.BinaryValue
import com.nexustools.knode.codecs.BinaryValueKind
import com.nexustools.knode.codecs.BinaryObjectCodec
import com.nexustools.knode.codecs.BinarySerializableObject
import com.nexustools.knode.codecs.BinaryBufferStreamAdapter
import com.nexustools.knode.codecs.ByteBuffer
import com.nexustools.knode.codecs.ByteOrder
import com.nexustools.knode.codecs.WritableByteBuffer
import com.nexustools.knode.codecs.BinaryPlist
import com.nexustools.knode.jest.dsl.JestSuite
import com.nexustools.knode.jest.dsl.JestSuiteNode
import com.nexustools.knode.jest.dsl.jestSuite

private data class MacWindowPreference(
    val title: String,
    val width: Int,
    val height: Int,
    val retinaScale: Double,
    val maximized: Boolean,
    val recentFiles: List<String>
) : BinarySerializableObject {
    override fun toBinaryMap(): Map<String, Any?> = linkedMapOf(
        "title" to title,
        "width" to width,
        "height" to height,
        "retinaScale" to retinaScale,
        "maximized" to maximized,
        "recentFiles" to recentFiles
    )

    override fun fromBinaryFields(fields: Map<String, BinaryValue>): Any = MacWindowPreference(
        title = fields["title"]?.asString() ?: title,
        width = fields["width"]?.asInt(width) ?: width,
        height = fields["height"]?.asInt(height) ?: height,
        retinaScale = fields["retinaScale"]?.asDouble(retinaScale) ?: retinaScale,
        maximized = fields["maximized"]?.asBoolean(maximized) ?: maximized,
        recentFiles = fields["recentFiles"]?.arrayElements?.mapNotNull { it.asString() } ?: recentFiles
    )
}
private enum class PlistSyncMode {
    LOCAL,
    ICLOUD
}
@BinarySerializable
    
private data class PlistBlobEntry(
    val key: String,
    val digest: ByteArray,
    val syncMode: PlistSyncMode
) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is PlistBlobEntry) return false
        return key == other.key &&
            digest.contentEquals(other.digest) &&
            syncMode == other.syncMode
    }

    override fun hashCode(): Int {
        var result = key.hashCode()
        result = 31 * result + digest.contentHashCode()
        result = 31 * result + syncMode.hashCode()
        return result
    }
}
@BinarySerializable
    
private data class PlistWorkspaceBundle(
    val workspaceId: String,
    val activeEntry: PlistBlobEntry,
    val fallbackEntry: PlistBlobEntry?,
    val entries: List<PlistBlobEntry>,
    val flags: Set<String>,
    val byName: Map<String, PlistBlobEntry>,
    val shorts: ShortArray,
    val chars: CharArray
) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is PlistWorkspaceBundle) return false
        return workspaceId == other.workspaceId &&
            activeEntry == other.activeEntry &&
            fallbackEntry == other.fallbackEntry &&
            entries == other.entries &&
            flags == other.flags &&
            byName == other.byName &&
            shorts.contentEquals(other.shorts) &&
            chars.contentEquals(other.chars)
    }

    override fun hashCode(): Int {
        var result = workspaceId.hashCode()
        result = 31 * result + activeEntry.hashCode()
        result = 31 * result + (fallbackEntry?.hashCode() ?: 0)
        result = 31 * result + entries.hashCode()
        result = 31 * result + flags.hashCode()
        result = 31 * result + byName.hashCode()
        result = 31 * result + shorts.contentHashCode()
        result = 31 * result + chars.contentHashCode()
        return result
    }
}
private object PlistBlobEntryCodec : BinaryCodec<PlistBlobEntry> {
    override fun encode(value: PlistBlobEntry): BinaryValue = BinaryValue.ofObject(
        linkedMapOf(
            "key" to BinaryObjectCodec.toValue(value.key),
            "digest" to BinaryObjectCodec.toValue(value.digest),
            "syncMode" to BinaryObjectCodec.toValue(value.syncMode)
        )
    )

    override fun decode(value: BinaryValue): PlistBlobEntry {
        val modeStr = value["syncMode"]?.asString() ?: PlistSyncMode.LOCAL.name
        val mode = PlistSyncMode.entries.firstOrNull { it.name == modeStr } ?: PlistSyncMode.LOCAL
        return PlistBlobEntry(
            key = value["key"]?.asString() ?: "",
            digest = value["digest"]?.asBytes() ?: ByteArray(0),
            syncMode = mode
        )
    }
}
private object PlistWorkspaceBundleCodec : BinaryCodec<PlistWorkspaceBundle> {
    override fun encode(value: PlistWorkspaceBundle): BinaryValue = BinaryValue.ofObject(
        linkedMapOf(
            "workspaceId" to BinaryObjectCodec.toValue(value.workspaceId),
            "activeEntry" to BinaryObjectCodec.toValue(value.activeEntry),
            "fallbackEntry" to BinaryObjectCodec.toValue(value.fallbackEntry),
            "entries" to BinaryObjectCodec.toValue(value.entries),
            "flags" to BinaryObjectCodec.toValue(value.flags),
            "byName" to BinaryObjectCodec.toValue(value.byName),
            "shorts" to BinaryObjectCodec.toValue(value.shorts),
            "chars" to BinaryObjectCodec.toValue(value.chars)
        )
    )

    override fun decode(value: BinaryValue): PlistWorkspaceBundle = PlistWorkspaceBundle(
        workspaceId = value["workspaceId"]?.asString() ?: "",
        activeEntry = BinaryObjectCodec.fromValue(value["activeEntry"], PlistBlobEntry::class)
            ?: error("Missing activeEntry"),
        fallbackEntry = BinaryObjectCodec.fromValue(value["fallbackEntry"], PlistBlobEntry::class),
        entries = value["entries"]?.arrayElements?.map { item ->
            BinaryObjectCodec.fromValue(item, PlistBlobEntry::class)
                ?: error("Invalid entry")
        } ?: emptyList(),
        flags = value["flags"]?.arrayElements?.mapNotNull { it.asString() }?.toCollection(LinkedHashSet()) ?: emptySet(),
        byName = value["byName"]?.mapEntries?.mapValues { (_, item) ->
            BinaryObjectCodec.fromValue(item, PlistBlobEntry::class)
                ?: error("Invalid named entry")
        } ?: emptyMap(),
        shorts = BinaryObjectCodec.fromValue(value["shorts"], ShortArray::class) ?: ShortArray(0),
        chars = BinaryObjectCodec.fromValue(value["chars"], CharArray::class) ?: CharArray(0)
    )
}

@JestSuite
val binaryPlistSuite: JestSuiteNode = jestSuite("BinaryPlistTest") {

    it("encode and decode Apple bplist00 binary property list via Writable and Readable streams") {

        val pref = MacWindowPreference(
            title = "Studio Workspace — 4K",
            width = 2560,
            height = 1440,
            retinaScale = 2.0,
            maximized = true,
            recentFiles = listOf("/Users/dev/scene1.svg", "/Users/dev/scene2.svg")
        )

        val bplistBytes = BinaryPlist.encode(pref)
        expect(BinaryPlist.isBinaryPlist(bplistBytes)).toBe(true)
        expect(ByteBuffer.wrap(bplistBytes).toString("utf8", 0, 8)).toEqual("bplist00")

        val decodedElement = BinaryPlist.decodeValue(bplistBytes)
        expect(decodedElement.isObject).toBe(true)
        expect(decodedElement["title"]?.asString()).toEqual("Studio Workspace — 4K")
        expect(decodedElement["width"]?.asInt()).toEqual(2560)
        expect(decodedElement["height"]?.asInt()).toEqual(1440)
        expect(decodedElement["retinaScale"]?.asDouble()).toEqual(2.0)
        expect(decodedElement["maximized"]?.asBoolean()).toEqual(true)
        expect(decodedElement["recentFiles"]?.arrayElements?.map { it.asString() }).toEqual(listOf("/Users/dev/scene1.svg", "/Users/dev/scene2.svg"))

        val reconstructed = BinaryPlist.decodeAs(
            bplistBytes,
            MacWindowPreference("", 0, 0, 1.0, false, emptyList())
        )
        expect(reconstructed).toEqual(pref)

        // Direct WritableByteBuffer & ByteBuffer roundtrip
        val writableBuf = WritableByteBuffer(initialCapacity = 128, byteOrder = ByteOrder.BIG_ENDIAN)
        BinaryPlist.encode(pref, writableBuf)
        val bufferReconstructed = BinaryPlist.decodeAs(
            writableBuf.toByteBuffer(),
            MacWindowPreference("", 0, 0, 1.0, false, emptyList())
        )
        expect(bufferReconstructed).toEqual(pref)

        // KNodeWritable & KNodeReadable async stream roundtrip via BinaryBufferStreamAdapter
        val streamSink = WritableByteBuffer(initialCapacity = 128, byteOrder = ByteOrder.BIG_ENDIAN)
        val streamOut = BinaryBufferStreamAdapter.toWritable(streamSink)
        BinaryPlist.encodeAsync(pref, streamOut, endStream = true)
        val streamIn = BinaryBufferStreamAdapter.toReadable(streamSink.toByteBuffer())
        val streamReconstructed = BinaryPlist.decodeAs(
            streamIn,
            MacWindowPreference("", 0, 0, 1.0, false, emptyList())
        )
        expect(streamReconstructed).toEqual(pref)

    }


    it("decodeValueOrNull distinguishes valid bplist00 null from corrupt truncated out-of-bounds and cyclic bplist00") {

        // Valid bplist00 encoding 0x00 (Null) must decode to BinaryValue.Null (non-null)
        val validNullPlist = BinaryPlist.encodeValue(BinaryValue.Null)
        expect(BinaryPlist.isBinaryPlist(validNullPlist)).toBe(true)
        val decodedNull = BinaryPlist.decodeValueOrNull(validNullPlist)
        expect(decodedNull).toBeNotNull(); if (decodedNull == null) throw AssertionError("Expected decodedNull to be non-null")
        expect(decodedNull.isNull).toBe(true)

        // Empty / wrong header / too short
        expect(BinaryPlist.decodeValueOrNull(byteArrayOf())).toBeNull()
        expect(BinaryPlist.decodeValueOrNull(ByteBuffer.allocate(0))).toBeNull()
        expect(BinaryPlist.decodeValueOrNull("{CORRUPT}".encodeToByteArray())).toBeNull()
        expect(BinaryPlist.decodeValueOrNull("bplist00short".encodeToByteArray())).toBeNull()
        expect(BinaryPlist.decodeValueOrNull(ByteArray(40) { 0x41 })).toBeNull()

        val validPayload = BinaryPlist.encode(mapOf("theme" to "dark", "count" to 42))
        expect(BinaryPlist.decodeValueOrNull(validPayload)).toBeNotNull()
        expect(BinaryPlist.decodeValueOrNull(ByteBuffer.wrap(validPayload))).toBeNotNull()

        // Truncated by 1 byte
        expect(BinaryPlist.decodeValueOrNull(validPayload.copyOf(validPayload.size - 1))).toBeNull()

        // Invalid trailer offsetIntSize (3) and objectRefSize (5)
        val badOffsetSize = validPayload.copyOf()
        badOffsetSize[badOffsetSize.size - 32 + 6] = 3
        expect(BinaryPlist.decodeValueOrNull(badOffsetSize)).toBeNull()

        val badRefSize = validPayload.copyOf()
        badRefSize[badRefSize.size - 32 + 7] = 5
        expect(BinaryPlist.decodeValueOrNull(badRefSize)).toBeNull()

        // Out-of-bounds numObjects in trailer (must return null without OOM)
        val badNumObjects = validPayload.copyOf()
        val numObjPos = badNumObjects.size - 32 + 8
        badNumObjects[numObjPos + 4] = 0x7F
        badNumObjects[numObjPos + 5] = 0xFF.toByte()
        badNumObjects[numObjPos + 6] = 0xFF.toByte()
        badNumObjects[numObjPos + 7] = 0xFF.toByte()
        expect(BinaryPlist.decodeValueOrNull(badNumObjects)).toBeNull()

        // Invalid topObjectIndex >= numObjects
        val badTopIdx = validPayload.copyOf()
        badTopIdx[badTopIdx.size - 32 + 23] = 99
        expect(BinaryPlist.decodeValueOrNull(badTopIdx)).toBeNull()

        // Object offset pointing outside [8, offsetTableStart)
        val badOffsetLow = validNullPlist.copyOf()
        val trailerStart = badOffsetLow.size - 32
        val offsetTableStart = badOffsetLow[trailerStart + 31].toInt() and 0xFF
        badOffsetLow[offsetTableStart] = 4 // < 8
        expect(BinaryPlist.decodeValueOrNull(badOffsetLow)).toBeNull()

        val badOffsetHigh = validNullPlist.copyOf()
        badOffsetHigh[offsetTableStart] = offsetTableStart.toByte() // >= offsetTableStart
        expect(BinaryPlist.decodeValueOrNull(badOffsetHigh)).toBeNull()

        // Hand-crafted minimal cyclic bplist00 (object 0 is Array[ref 0])
        val cyclicBplist = byteArrayOf(
            // Header "bplist00" (8 bytes, indices 0..7)
            0x62, 0x70, 0x6C, 0x69, 0x73, 0x74, 0x30, 0x30,
            // Object 0 at offset 8: Array of 1 element -> ref 0 (2 bytes, indices 8..9)
            0xA1.toByte(), 0x00,
            // Offset table at index 10: [8] (1 byte)
            0x08,
            // 32-byte trailer at index 11..42
            0, 0, 0, 0, 0, 0,
            1, // offsetIntSize
            1, // objectRefSize
            0, 0, 0, 0, 0, 0, 0, 1, // numObjects = 1
            0, 0, 0, 0, 0, 0, 0, 0, // topObjectIndex = 0
            0, 0, 0, 0, 0, 0, 0, 10 // offsetTableStart = 10
        )
        expect(BinaryPlist.decodeValueOrNull(cyclicBplist)).toBeNull()

        // Truncated ASCII string (declares length 10 inside 2-byte object body)
        val truncatedStringBplist = byteArrayOf(
            0x62, 0x70, 0x6C, 0x69, 0x73, 0x74, 0x30, 0x30,
            0x5A, 0x41, 0x42, // ASCII string length 10, only 2 bytes present before offset table
            0x08,
            0, 0, 0, 0, 0, 0, 1, 1,
            0, 0, 0, 0, 0, 0, 0, 1,
            0, 0, 0, 0, 0, 0, 0, 0,
            0, 0, 0, 0, 0, 0, 0, 11
        )
        expect(BinaryPlist.decodeValueOrNull(truncatedStringBplist)).toBeNull()

        // Unknown marker (0x70) must return null (unlike 0x00 Null)
        val unknownMarkerBplist = validNullPlist.copyOf()
        unknownMarkerBplist[8] = 0x70
        expect(unknownMarkerBplist.contentEquals(validNullPlist)).toBe(false)
        expect(BinaryPlist.decodeValueOrNull(unknownMarkerBplist)).toBeNull()

        // Truncated NSData (0x4A declares 10 bytes, only 2 bytes present before offset table)
        val truncatedDataBplist = byteArrayOf(
            0x62, 0x70, 0x6C, 0x69, 0x73, 0x74, 0x30, 0x30,
            0x4A, 0x01, 0x02,
            0x08,
            0, 0, 0, 0, 0, 0, 1, 1,
            0, 0, 0, 0, 0, 0, 0, 1,
            0, 0, 0, 0, 0, 0, 0, 0,
            0, 0, 0, 0, 0, 0, 0, 11
        )
        expect(BinaryPlist.decodeValueOrNull(truncatedDataBplist)).toBeNull()

    }


    it("NSData 0x4n encodes and decodes BinaryValueKind BYTES and ByteArrays cleanly") {

        // Empty ByteArray -> marker 0x40
        val emptyBytes = ByteArray(0)
        val encodedEmpty = BinaryPlist.encode(emptyBytes)
        expect(BinaryPlist.isBinaryPlist(encodedEmpty)).toBe(true)
        expect(encodedEmpty[8]).toEqual(0x40.toByte())
        val emptyElem = BinaryPlist.decodeValueOrNull(encodedEmpty)
        expect(emptyElem).toBeNotNull(); if (emptyElem == null) throw AssertionError("Expected emptyElem to be non-null")
        expect(emptyElem.kind).toEqual(BinaryValueKind.BYTES)
        expect(emptyBytes.contentEquals(emptyElem.bytesOrNull())).toBe(true)
        expect(emptyBytes.contentEquals(BinaryPlist.decode(encodedEmpty) as? ByteArray)).toBe(true)
        expect(emptyBytes.contentEquals(BinaryPlist.decodeAs<ByteArray>(encodedEmpty))).toBe(true)

        // Short (< 15 bytes) -> marker 0x4A
        val tenBytes = byteArrayOf(0, 1, 2, 3, 4, 5, 6, 7, 8, 9)
        val encodedTen = BinaryPlist.encode(tenBytes)
        expect(encodedTen[8]).toEqual(0x4A.toByte())
        expect(tenBytes.contentEquals(BinaryPlist.decodeAs<ByteArray>(encodedTen))).toBe(true)

        // Extended (>= 15 bytes, all 256 byte values 0x00..0xFF) -> marker 0x4F
        val allBytes = ByteArray(256) { it.toByte() }
        val encodedAll = BinaryPlist.encode(allBytes)
        expect(encodedAll[8]).toEqual(0x4F.toByte())
        val decodedAllElem = BinaryPlist.decodeValueOrNull(encodedAll)
        expect(decodedAllElem).toBeNotNull(); if (decodedAllElem == null) throw AssertionError("Expected decodedAllElem to be non-null")
        expect(decodedAllElem.kind).toEqual(BinaryValueKind.BYTES)
        expect(allBytes.contentEquals(decodedAllElem.bytesOrNull())).toBe(true)
        expect(allBytes.contentEquals(BinaryPlist.decode(encodedAll) as? ByteArray)).toBe(true)
        expect(allBytes.contentEquals(BinaryPlist.decodeAs<ByteArray>(encodedAll))).toBe(true)

        // Stream round-trip
        val writableBuf = WritableByteBuffer(initialCapacity = 128, byteOrder = ByteOrder.BIG_ENDIAN)
        BinaryPlist.encode(allBytes, writableBuf)
        val streamReadable = BinaryBufferStreamAdapter.toReadable(writableBuf.toByteBuffer())
        val streamDecoded = BinaryPlist.decodeAs<ByteArray>(streamReadable)
        expect(streamDecoded).toBeNotNull(); if (streamDecoded == null) throw AssertionError("Expected streamDecoded to be non-null")
        expect(allBytes.contentEquals(streamDecoded)).toBe(true)

    }


    it("BinaryCodecRegistry round-trips nested data classes collections enums and binary blobs via BinaryPlist") {

        BinaryCodecRegistry.register(PlistBlobEntry::class, PlistBlobEntryCodec)
        BinaryCodecRegistry.register(PlistWorkspaceBundle::class, PlistWorkspaceBundleCodec)
        try {
            val bundle = PlistWorkspaceBundle(
                workspaceId = "ws-macos-arm64",
                activeEntry = PlistBlobEntry("main", byteArrayOf(0x00, 0x42, 0x80.toByte(), 0xFF.toByte()), PlistSyncMode.ICLOUD),
                fallbackEntry = null,
                entries = listOf(
                    PlistBlobEntry("cache", ByteArray(0), PlistSyncMode.LOCAL),
                    PlistBlobEntry("thumb", byteArrayOf(0x7E, 0x7F, 0x01), PlistSyncMode.ICLOUD)
                ),
                flags = linkedSetOf("retina", "metal", "bplist"),
                byName = linkedMapOf(
                    "backup" to PlistBlobEntry("backup", byteArrayOf(9, 8, 7), PlistSyncMode.LOCAL)
                ),
                shorts = shortArrayOf(-1234, 0, 5678),
                chars = charArrayOf('O', 'S', 'X')
            )

            val encoded = BinaryPlist.encodeDataClass(bundle)
            expect(BinaryPlist.isBinaryPlist(encoded)).toBe(true)

            val decoded = BinaryPlist.decodeDataClass<PlistWorkspaceBundle>(encoded)
            expect(decoded).toEqual(bundle)

            val decodedViaDecodeAs = BinaryPlist.decodeAs(encoded, PlistWorkspaceBundle::class)
            expect(decodedViaDecodeAs).toEqual(bundle)

            expect(BinaryPlist.decodeDataClass<PlistWorkspaceBundle>(BinaryPlist.encode(null))).toBeNull()
            expect(BinaryPlist.decodeDataClass<PlistWorkspaceBundle>("invalid".encodeToByteArray())).toBeNull()
        } finally {
            BinaryCodecRegistry.unregister<PlistWorkspaceBundle>()
            BinaryCodecRegistry.unregister<PlistBlobEntry>()
        }

    }
}
