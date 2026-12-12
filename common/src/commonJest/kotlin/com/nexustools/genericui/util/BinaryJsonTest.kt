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
import com.nexustools.knode.codecs.BinaryJson
import com.nexustools.knode.codecs.BinaryPlist
import com.nexustools.knode.jest.dsl.JestSuite
import com.nexustools.knode.jest.dsl.JestSuiteNode
import com.nexustools.knode.jest.dsl.jestSuite

private data class SampleProfile(
    val username: String,
    val level: Int,
    val premium: Boolean,
    val rating: Double,
    val tags: List<String>
) : BinarySerializableObject {
    override fun toBinaryMap(): Map<String, Any?> = linkedMapOf(
        "username" to username,
        "level" to level,
        "premium" to premium,
        "rating" to rating,
        "tags" to tags
    )

    override fun fromBinaryFields(fields: Map<String, BinaryValue>): Any = SampleProfile(
        username = fields["username"]?.asString() ?: username,
        level = fields["level"]?.asInt(level) ?: level,
        premium = fields["premium"]?.asBoolean(premium) ?: premium,
        rating = fields["rating"]?.asDouble(rating) ?: rating,
        tags = fields["tags"]?.arrayElements?.mapNotNull { it.asString() } ?: tags
    )
}
private enum class CodecPriority {
    LOW,
    MEDIUM,
    HIGH
}
@BinarySerializable
    
private data class NestedAttachment(
    val name: String,
    val payload: ByteArray,
    val priority: CodecPriority
) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is NestedAttachment) return false
        return name == other.name &&
            payload.contentEquals(other.payload) &&
            priority == other.priority
    }

    override fun hashCode(): Int {
        var result = name.hashCode()
        result = 31 * result + payload.contentHashCode()
        result = 31 * result + priority.hashCode()
        return result
    }
}
@BinarySerializable
    
private data class CodecEnvelope(
    val id: String,
    val primary: NestedAttachment,
    val secondary: NestedAttachment?,
    val attachments: List<NestedAttachment>,
    val tags: Set<String>,
    val metadata: Map<String, NestedAttachment>,
    val shorts: ShortArray,
    val chars: CharArray
) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is CodecEnvelope) return false
        return id == other.id &&
            primary == other.primary &&
            secondary == other.secondary &&
            attachments == other.attachments &&
            tags == other.tags &&
            metadata == other.metadata &&
            shorts.contentEquals(other.shorts) &&
            chars.contentEquals(other.chars)
    }

    override fun hashCode(): Int {
        var result = id.hashCode()
        result = 31 * result + primary.hashCode()
        result = 31 * result + (secondary?.hashCode() ?: 0)
        result = 31 * result + attachments.hashCode()
        result = 31 * result + tags.hashCode()
        result = 31 * result + metadata.hashCode()
        result = 31 * result + shorts.contentHashCode()
        result = 31 * result + chars.contentHashCode()
        return result
    }
}
private object NestedAttachmentCodec : BinaryCodec<NestedAttachment> {
    override fun encode(value: NestedAttachment): BinaryValue = BinaryValue.ofObject(
        linkedMapOf(
            "name" to BinaryObjectCodec.toValue(value.name),
            "payload" to BinaryObjectCodec.toValue(value.payload),
            "priority" to BinaryObjectCodec.toValue(value.priority)
        )
    )

    override fun decode(value: BinaryValue): NestedAttachment {
        val priorityStr = value["priority"]?.asString() ?: CodecPriority.LOW.name
        val priority = CodecPriority.entries.firstOrNull { it.name == priorityStr } ?: CodecPriority.LOW
        return NestedAttachment(
            name = value["name"]?.asString() ?: "",
            payload = value["payload"]?.asBytes() ?: ByteArray(0),
            priority = priority
        )
    }
}
private object CodecEnvelopeCodec : BinaryCodec<CodecEnvelope> {
    override fun encode(value: CodecEnvelope): BinaryValue = BinaryValue.ofObject(
        linkedMapOf(
            "id" to BinaryObjectCodec.toValue(value.id),
            "primary" to BinaryObjectCodec.toValue(value.primary),
            "secondary" to BinaryObjectCodec.toValue(value.secondary),
            "attachments" to BinaryObjectCodec.toValue(value.attachments),
            "tags" to BinaryObjectCodec.toValue(value.tags),
            "metadata" to BinaryObjectCodec.toValue(value.metadata),
            "shorts" to BinaryObjectCodec.toValue(value.shorts),
            "chars" to BinaryObjectCodec.toValue(value.chars)
        )
    )

    override fun decode(value: BinaryValue): CodecEnvelope = CodecEnvelope(
        id = value["id"]?.asString() ?: "",
        primary = BinaryObjectCodec.fromValue(value["primary"], NestedAttachment::class)
            ?: error("Missing primary attachment"),
        secondary = BinaryObjectCodec.fromValue(value["secondary"], NestedAttachment::class),
        attachments = value["attachments"]?.arrayElements?.map { item ->
            BinaryObjectCodec.fromValue(item, NestedAttachment::class)
                ?: error("Invalid attachment item")
        } ?: emptyList(),
        tags = value["tags"]?.arrayElements?.mapNotNull { it.asString() }?.toCollection(LinkedHashSet()) ?: emptySet(),
        metadata = value["metadata"]?.mapEntries?.mapValues { (_, item) ->
            BinaryObjectCodec.fromValue(item, NestedAttachment::class)
                ?: error("Invalid metadata attachment")
        } ?: emptyMap(),
        shorts = BinaryObjectCodec.fromValue(value["shorts"], ShortArray::class) ?: ShortArray(0),
        chars = BinaryObjectCodec.fromValue(value["chars"], CharArray::class) ?: CharArray(0)
    )
}

@JestSuite
val binaryJsonSuite: JestSuiteNode = jestSuite("BinaryJsonTest") {

    it("encode and decode primitives with 1-byte type tags") {

        val nullBytes = BinaryJson.encode(null)
        expect(nullBytes.size).toEqual(1)
        expect(nullBytes[0]).toEqual(BinaryJson.TYPE_NULL)
        expect(BinaryJson.decode(nullBytes)).toBeNull()

        val boolTrue = BinaryJson.encode(true)
        expect(boolTrue.size).toEqual(2)
        expect(boolTrue[0]).toEqual(BinaryJson.TYPE_BOOLEAN)
        expect(BinaryJson.decode(boolTrue)).toEqual(true)

        val byteVal = BinaryJson.encode(42.toByte())
        expect(byteVal.size).toEqual(2)
        expect(byteVal[0]).toEqual(BinaryJson.TYPE_BYTE)
        expect(BinaryJson.decode(byteVal)).toEqual(42.toByte())

        val shortVal = BinaryJson.encode(1024.toShort())
        expect(shortVal.size).toEqual(3)
        expect(shortVal[0]).toEqual(BinaryJson.TYPE_SHORT)
        expect(BinaryJson.decode(shortVal)).toEqual(1024.toShort())

        val intVal = BinaryJson.encode(123456789)
        expect(intVal.size).toEqual(5)
        expect(intVal[0]).toEqual(BinaryJson.TYPE_INT)
        expect(BinaryJson.decode(intVal)).toEqual(123456789)

        val longVal = BinaryJson.encode(9876543210123L)
        expect(longVal.size).toEqual(9)
        expect(longVal[0]).toEqual(BinaryJson.TYPE_LONG)
        expect(BinaryJson.decode(longVal)).toEqual(9876543210123L)

        val floatVal = BinaryJson.encode(3.25f)
        expect(floatVal.size).toEqual(5)
        expect(floatVal[0]).toEqual(BinaryJson.TYPE_FLOAT)
        expect(BinaryJson.decode(floatVal)).toEqual(3.25f)

        val doubleVal = BinaryJson.encode(2.718281828)
        expect(doubleVal.size).toEqual(9)
        expect(doubleVal[0]).toEqual(BinaryJson.TYPE_DOUBLE)
        expect(BinaryJson.decode(doubleVal)).toEqual(2.718281828)

        val strVal = BinaryJson.encode("GenericUI Binary JSON")
        expect(strVal[0]).toEqual(BinaryJson.TYPE_STRING)
        expect(BinaryJson.decode(strVal)).toEqual("GenericUI Binary JSON")

    }


    it("encode and decode nested maps arrays and objects via Writable and Readable streams") {

        val profile = SampleProfile(
            username = "alex",
            level = 99,
            premium = true,
            rating = 4.95,
            tags = listOf("kotlin", "vulkan", "opengl")
        )
        val encoded = BinaryJson.encode(profile)
        expect(encoded[0]).toEqual(BinaryJson.TYPE_OBJECT)

        val elem = BinaryJson.decodeValue(encoded)
        expect(elem.isObject).toBe(true)
        expect(elem["username"]?.asString()).toEqual("alex")
        expect(elem["level"]?.asInt()).toEqual(99)
        expect(elem["premium"]?.asBoolean()).toEqual(true)
        expect(elem["rating"]?.asDouble()).toEqual(4.95)
        expect(elem["tags"]?.arrayElements?.map { it.asString() }).toEqual(listOf("kotlin", "vulkan", "opengl"))

        val decoded = BinaryJson.decodeAs(
            encoded,
            SampleProfile(username = "", level = 0, premium = false, rating = 0.0, tags = emptyList())
        )
        expect(decoded).toEqual(profile)

        // Direct WritableByteBuffer & ByteBuffer roundtrip
        val writableBuf = WritableByteBuffer(initialCapacity = 64, byteOrder = ByteOrder.LITTLE_ENDIAN)
        BinaryJson.encode(profile, writableBuf)
        val bufferDecoded = BinaryJson.decodeAs(
            writableBuf.toByteBuffer(),
            SampleProfile(username = "", level = 0, premium = false, rating = 0.0, tags = emptyList())
        )
        expect(bufferDecoded).toEqual(profile)

        // KNodeWritable & KNodeReadable async stream roundtrip via BinaryBufferStreamAdapter
        val streamSink = WritableByteBuffer(initialCapacity = 64, byteOrder = ByteOrder.BIG_ENDIAN)
        val streamOut = BinaryBufferStreamAdapter.toWritable(streamSink)
        BinaryJson.encodeAsync(profile, streamOut, endStream = true)
        val streamIn = BinaryBufferStreamAdapter.toReadable(streamSink.toByteBuffer())
        val streamDecoded = BinaryJson.decodeAs(
            streamIn,
            SampleProfile(username = "", level = 0, premium = false, rating = 0.0, tags = emptyList())
        )
        expect(streamDecoded).toEqual(profile)

    }


    it("isBinaryJson and decodeValueOrNull strictly reject empty unknown truncated out-of-bounds and trailing bytes") {

        // Valid Null (0x00) vs empty/corrupt (Kotlin null)
        val validNullBytes = BinaryJson.encodeValue(BinaryValue.Null)
        expect(BinaryJson.isBinaryJson(validNullBytes)).toBe(true)
        val decodedNull = BinaryJson.decodeValueOrNull(validNullBytes)
        expect(decodedNull).toBeNotNull(); if (decodedNull == null) throw AssertionError("Expected decodedNull to be non-null")
        expect(decodedNull.isNull).toBe(true)

        expect(BinaryJson.isBinaryJson(byteArrayOf())).toBe(false)
        expect(BinaryJson.decodeValueOrNull(byteArrayOf())).toBeNull()
        expect(BinaryJson.decodeValueOrNull(ByteBuffer.allocate(0))).toBeNull()

        val exhaustedBuf = ByteBuffer.wrap(validNullBytes).apply { position = limit }
        expect(BinaryJson.decodeValueOrNull(exhaustedBuf)).toBeNull()
        expect(BinaryJson.isBinaryJson(exhaustedBuf)).toBe(false)

        // Unknown tags outside 0x00..0x0C (e.g. ASCII JSON '{' = 0x7B, bplist00 'b' = 0x62, 0x0D, 0xFF)
        val asciiJson = """{"theme":"dark"}""".encodeToByteArray()
        expect(BinaryJson.isBinaryJson(asciiJson)).toBe(false)
        expect(BinaryJson.decodeValueOrNull(asciiJson)).toBeNull()
        expect(BinaryJson.decodeValueOrNull(byteArrayOf(0x0D))).toBeNull()
        expect(BinaryJson.decodeValueOrNull(byteArrayOf(0xFF.toByte()))).toBeNull()
        expect(BinaryJson.isBinaryJson(BinaryPlist.encode(mapOf("a" to 1)))).toBe(false)

        // Truncated TYPE_BYTES payloads
        expect(BinaryJson.decodeValueOrNull(byteArrayOf(BinaryJson.TYPE_BYTES))).toBeNull()
        expect(BinaryJson.decodeValueOrNull(byteArrayOf(BinaryJson.TYPE_BYTES, 0x00, 0x00, 0x00, 0x04, 0x01, 0x02))).toBeNull()
        expect(BinaryJson.decodeValueOrNull(byteArrayOf(BinaryJson.TYPE_BYTES, 0xFF.toByte(), 0xFF.toByte(), 0xFF.toByte(), 0xFF.toByte()))).toBeNull()
        expect(BinaryJson.decodeValueOrNull(byteArrayOf(BinaryJson.TYPE_BYTES, 0x7F, 0xFF.toByte(), 0xFF.toByte(), 0xFF.toByte(), 0x01))).toBeNull()

        // Truncated primitive payloads
        expect(BinaryJson.decodeValueOrNull(byteArrayOf(BinaryJson.TYPE_BOOLEAN))).toBeNull()
        expect(BinaryJson.decodeValueOrNull(byteArrayOf(BinaryJson.TYPE_BYTE))).toBeNull()
        expect(BinaryJson.decodeValueOrNull(byteArrayOf(BinaryJson.TYPE_SHORT, 0x01))).toBeNull()
        expect(BinaryJson.decodeValueOrNull(byteArrayOf(BinaryJson.TYPE_INT, 0x00, 0x01))).toBeNull()
        expect(BinaryJson.decodeValueOrNull(byteArrayOf(BinaryJson.TYPE_LONG, 0x00, 0x01, 0x02, 0x03))).toBeNull()
        expect(BinaryJson.decodeValueOrNull(byteArrayOf(BinaryJson.TYPE_FLOAT, 0x3F, 0x80.toByte()))).toBeNull()
        expect(BinaryJson.decodeValueOrNull(byteArrayOf(BinaryJson.TYPE_DOUBLE, 0x40, 0x00, 0x00))).toBeNull()

        // Truncated / negative / out-of-bounds string, array, map, and object lengths (must not OOM)
        expect(BinaryJson.decodeValueOrNull(byteArrayOf(BinaryJson.TYPE_STRING, 0x00, 0x00))).toBeNull()
        expect(BinaryJson.decodeValueOrNull(byteArrayOf(BinaryJson.TYPE_STRING, 0xFF.toByte(), 0xFF.toByte(), 0xFF.toByte(), 0xFF.toByte()))).toBeNull()
        expect(BinaryJson.decodeValueOrNull(byteArrayOf(BinaryJson.TYPE_STRING, 0x7F, 0xFF.toByte(), 0xFF.toByte(), 0xFF.toByte(), 0x41))).toBeNull()
        expect(BinaryJson.decodeValueOrNull(byteArrayOf(BinaryJson.TYPE_STRING, 0x00, 0x00, 0x00, 0x05, 0x41, 0x42))).toBeNull()

        expect(BinaryJson.decodeValueOrNull(byteArrayOf(BinaryJson.TYPE_ARRAY, 0xFF.toByte(), 0xFF.toByte(), 0xFF.toByte(), 0xFF.toByte()))).toBeNull()
        expect(BinaryJson.decodeValueOrNull(byteArrayOf(BinaryJson.TYPE_ARRAY, 0x7F, 0xFF.toByte(), 0xFF.toByte(), 0xFF.toByte()))).toBeNull()
        expect(BinaryJson.decodeValueOrNull(byteArrayOf(BinaryJson.TYPE_ARRAY, 0x00, 0x00, 0x00, 0x02, BinaryJson.TYPE_NULL))).toBeNull()

        expect(BinaryJson.decodeValueOrNull(byteArrayOf(BinaryJson.TYPE_MAP, 0x7F, 0xFF.toByte(), 0xFF.toByte(), 0xFF.toByte()))).toBeNull()
        expect(BinaryJson.decodeValueOrNull(byteArrayOf(BinaryJson.TYPE_OBJECT, 0x7F, 0xFF.toByte(), 0xFF.toByte(), 0xFF.toByte()))).toBeNull()
        expect(BinaryJson.decodeValueOrNull(byteArrayOf(BinaryJson.TYPE_OBJECT, 0x00, 0x00, 0x00, 0x01, 0x00, 0x00, 0x00, 0x01, 0x61))).toBeNull()

        // Verify non-strict decodeValue also handles malicious huge counts without OOM
        val maliciousHugeArray = byteArrayOf(BinaryJson.TYPE_ARRAY, 0x7F, 0xFF.toByte(), 0xFF.toByte(), 0xFF.toByte())
        expect(BinaryJson.decodeValue(maliciousHugeArray).isArray).toBe(true)
        val maliciousHugeString = byteArrayOf(BinaryJson.TYPE_STRING, 0x7F, 0xFF.toByte(), 0xFF.toByte(), 0xFF.toByte(), 0x41)
        expect(BinaryJson.decodeValue(maliciousHugeString).asString()).toEqual("")

        // Trailing unconsumed bytes must fail strict decoding
        val validIntBytes = BinaryJson.encode(12345)
        val withTrailing = validIntBytes + byteArrayOf(BinaryJson.TYPE_NULL)
        expect(BinaryJson.isBinaryJson(withTrailing)).toBe(false)
        expect(BinaryJson.decodeValueOrNull(withTrailing)).toBeNull()

        val bufWithTrailing = ByteBuffer.wrap(withTrailing)
        expect(BinaryJson.decodeValueOrNull(bufWithTrailing)).toBeNull()
        expect(bufWithTrailing.position).toEqual(0)

        // Sliced ByteBuffer starting at offset > 0 succeeds and advances position to limit
        val framedBytes = byteArrayOf(0x7F, 0x7F) + validIntBytes
        val framedBuf = ByteBuffer.wrap(framedBytes).apply { position = 2 }
        expect(BinaryJson.isBinaryJson(framedBuf)).toBe(true)
        expect(framedBuf.position).toEqual(2)
        val slicedDecoded = BinaryJson.decodeValueOrNull(framedBuf)
        expect(slicedDecoded).toBeNotNull(); if (slicedDecoded == null) throw AssertionError("Expected slicedDecoded to be non-null")
        expect(slicedDecoded.asInt()).toEqual(12345)
        expect(framedBuf.position).toEqual(framedBuf.limit)

    }


    it("TYPE_BYTES encodes and decodes empty arbitrary and large ByteArrays cleanly") {

        val emptyBytes = ByteArray(0)
        val encodedEmpty = BinaryJson.encode(emptyBytes)
        expect(encodedEmpty.size).toEqual(5)
        expect(encodedEmpty[0]).toEqual(BinaryJson.TYPE_BYTES)
        expect(BinaryJson.isBinaryJson(encodedEmpty)).toBe(true)
        val decodedEmptyElem = BinaryJson.decodeValueOrNull(encodedEmpty)
        expect(decodedEmptyElem).toBeNotNull(); if (decodedEmptyElem == null) throw AssertionError("Expected decodedEmptyElem to be non-null")
        expect(decodedEmptyElem.kind).toEqual(BinaryValueKind.BYTES)
        expect(decodedEmptyElem.isBytes).toBe(true)
        expect(emptyBytes.contentEquals(decodedEmptyElem.bytesOrNull())).toBe(true)
        expect(emptyBytes.contentEquals(BinaryJson.decode(encodedEmpty) as? ByteArray)).toBe(true)
        expect(emptyBytes.contentEquals(BinaryJson.decodeAs<ByteArray>(encodedEmpty))).toBe(true)

        val allByteValues = ByteArray(256) { it.toByte() }
        val elemA = BinaryValue.fromAny(allByteValues)
        val elemB = BinaryValue.ofBytes(allByteValues.copyOf())
        expect(elemA.kind).toEqual(BinaryValueKind.BYTES)
        expect(elemB).toEqual(elemA)
        expect(elemB.hashCode()).toEqual(elemA.hashCode())
        expect(allByteValues.contentEquals(elemA.toPlainValue() as? ByteArray)).toBe(true)

        // Mutating original input array must not mutate element
        val mutableInput = byteArrayOf(10, 20, 30)
        val immutableElem = BinaryValue.ofBytes(mutableInput)
        mutableInput[0] = 99
        expect(immutableElem.bytesOrNull()?.get(0)).toEqual(10.toByte())

        val encodedAll = BinaryJson.encode(allByteValues)
        expect(encodedAll[0]).toEqual(BinaryJson.TYPE_BYTES)
        expect(encodedAll.size).toEqual(1 + 4 + 256)
        val decodedAll = BinaryJson.decodeAs<ByteArray>(encodedAll)
        expect(decodedAll).toBeNotNull(); if (decodedAll == null) throw AssertionError("Expected decodedAll to be non-null")
        expect(allByteValues.contentEquals(decodedAll)).toBe(true)
        expect(allByteValues.contentEquals(BinaryJson.decode(encodedAll) as? ByteArray)).toBe(true)

        // Multi-chunk > 64KB stream test
        val largeBytes = ByteArray(70_000) { ((it * 31) and 0xFF).toByte() }
        val writableBuf = WritableByteBuffer(initialCapacity = 1024, byteOrder = ByteOrder.BIG_ENDIAN)
        BinaryJson.encode(largeBytes, writableBuf)
        val streamReadable = BinaryBufferStreamAdapter.toReadable(writableBuf.toByteBuffer())
        val streamDecoded = BinaryJson.decodeAs<ByteArray>(streamReadable)
        expect(streamDecoded).toBeNotNull(); if (streamDecoded == null) throw AssertionError("Expected streamDecoded to be non-null")
        expect(largeBytes.contentEquals(streamDecoded)).toBe(true)

    }


    it("BinaryCodecRegistry round-trips nested data classes collections enums and primitive arrays via BinaryJson") {

        BinaryCodecRegistry.register(NestedAttachment::class, NestedAttachmentCodec)
        BinaryCodecRegistry.register(CodecEnvelope::class, CodecEnvelopeCodec)
        try {
            expect(BinaryCodecRegistry.hasCodec(NestedAttachment::class)).toBe(true)
            expect(BinaryCodecRegistry.hasCodec<CodecEnvelope>()).toBe(true)

            val envelope = CodecEnvelope(
                id = "env-42",
                primary = NestedAttachment("icon.png", byteArrayOf(0x00, 0x7F, 0x80.toByte(), 0xFF.toByte()), CodecPriority.HIGH),
                secondary = null,
                attachments = listOf(
                    NestedAttachment("thumb.jpg", ByteArray(0), CodecPriority.LOW),
                    NestedAttachment("shader.spv", byteArrayOf(0x03, 0x02, 0x23, 0x07), CodecPriority.MEDIUM)
                ),
                tags = linkedSetOf("ui", "binary", "kmp"),
                metadata = linkedMapOf(
                    "cover" to NestedAttachment("cover.webp", byteArrayOf(1, 2, 3, 4), CodecPriority.HIGH)
                ),
                shorts = shortArrayOf(-32768, 0, 1024, 32767),
                chars = charArrayOf('G', 'U', 'I')
            )

            val encoded = BinaryJson.encodeDataClass(envelope)
            expect(encoded[0]).toEqual(BinaryJson.TYPE_OBJECT)
            expect(BinaryJson.isBinaryJson(encoded)).toBe(true)

            val decoded = BinaryJson.decodeDataClass<CodecEnvelope>(encoded)
            expect(decoded).toEqual(envelope)

            val decodedViaDecodeAs = BinaryJson.decodeAs(encoded, CodecEnvelope::class)
            expect(decodedViaDecodeAs).toEqual(envelope)

            // Null payload decodes to null for decodeDataClass
            expect(BinaryJson.decodeDataClass<CodecEnvelope>(BinaryJson.encode(null))).toBeNull()
            expect(BinaryJson.decodeDataClass<CodecEnvelope>(byteArrayOf(0x7F))).toBeNull()
        } finally {
            BinaryCodecRegistry.unregister<CodecEnvelope>()
            BinaryCodecRegistry.unregister<NestedAttachment>()
        }
        expect(BinaryCodecRegistry.hasCodec<CodecEnvelope>()).toBe(false)

    }
}
