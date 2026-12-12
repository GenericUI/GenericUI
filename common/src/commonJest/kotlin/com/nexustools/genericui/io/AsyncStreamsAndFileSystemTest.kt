package com.nexustools.genericui.io

import com.nexustools.genericui.core.GenericUI
import com.nexustools.genericui.res.Resources
import com.nexustools.genericui.resources.DefaultResourceResolverNativeImpl
import com.nexustools.genericui.resources.RawResourceID
import com.nexustools.genericui.resources.ResourceID
import com.nexustools.genericui.resources.ResourceResolver
import com.nexustools.genericui.resources.ResourceType
import com.nexustools.genericui.util.CacheDirectory
import com.nexustools.genericui.util.ConfigDirectory
import com.nexustools.genericui.util.Database
import com.nexustools.genericui.util.UserDirectory
import com.nexustools.genericui.util.db.DatabaseColumnSpec
import com.nexustools.genericui.util.db.DatabaseColumnType
import com.nexustools.genericui.util.db.DatabaseFilter
import com.nexustools.genericui.util.db.DatabaseQuery
import com.nexustools.genericui.util.db.DatabaseQuerySqlTranslator
import com.nexustools.genericui.util.db.DatabaseRecord
import com.nexustools.genericui.util.db.DatabaseSortDirection
import com.nexustools.genericui.util.db.DatabaseTableSchema
import com.nexustools.genericui.util.db.DatabaseValue
import com.nexustools.knode.buffer.KNodeBuffer
import com.nexustools.knode.buffer.KNodeBufferEncoding
import com.nexustools.knode.codecs.BinaryBufferStreamAdapter
import com.nexustools.knode.codecs.ByteBuffer
import com.nexustools.knode.codecs.ByteOrder
import com.nexustools.knode.codecs.ReadableByteBuffer
import com.nexustools.knode.codecs.WritableByteBuffer
import com.nexustools.knode.io.KNodeReadable
import com.nexustools.knode.io.KNodeWritable
import com.nexustools.knode.jest.dsl.JestSuite
import com.nexustools.knode.jest.dsl.JestSuiteNode
import com.nexustools.knode.jest.dsl.jestSuite
import com.nexustools.knode.modules.stream.KNodeStream
import com.nexustools.knode.modules.stream.PassThrough
import com.nexustools.knode.promise.KNodePromise

@JestSuite
val asyncStreamsAndFileSystemSuite: JestSuiteNode = jestSuite("AsyncStreamsAndFileSystemTest") {

    it("ByteBuffer WritableByteBuffer and ReadableByteBuffer read and write primitives and strings") {

        val buf = ByteBuffer.allocate(32)
        expect(buf.byteOrder).toEqual(ByteOrder.LITTLE_ENDIAN)
        buf.writeInt(0x12345678, ByteOrder.BIG_ENDIAN)
        buf.writeInt(0x78563412, ByteOrder.LITTLE_ENDIAN)
        buf.writeLong(9876543210123L, ByteOrder.BIG_ENDIAN)
        buf.writeDouble(3.1415926535, ByteOrder.BIG_ENDIAN)
        buf.flip()

        expect(buf.readInt(ByteOrder.BIG_ENDIAN)).toEqual(0x12345678)
        expect(buf.readInt(ByteOrder.LITTLE_ENDIAN)).toEqual(0x78563412)
        expect(buf.readLong(ByteOrder.BIG_ENDIAN)).toEqual(9876543210123L)
        expect(kotlin.math.abs(buf.readDouble(ByteOrder.BIG_ENDIAN) - 3.1415926535) <= 1e-9).toBe(true)
        expect(buf.hasRemaining).toBe(false)

        val textBuf = ByteBuffer.fromString("GenericUI Async IO")
        expect(textBuf.toString("utf8")).toEqual("GenericUI Async IO")
        expect(textBuf.slice(0, 9).toString()).toEqual("GenericUI")

        val writer = WritableByteBuffer(initialCapacity = 16, byteOrder = ByteOrder.LITTLE_ENDIAN)
        writer.writeByte(0x2A)
        writer.writeBoolean(true)
        writer.writeShort(1024, ByteOrder.BIG_ENDIAN)
        writer.writeInt(987654321)
        writer.writeLong(1122334455667788L, ByteOrder.BIG_ENDIAN)
        writer.writeFloat(2.5f)
        writer.writeDouble(6.283185307)
        writer.writeString("StreamTail")

        val reader = ReadableByteBuffer(writer.toByteBuffer())
        expect(reader.nextByte()).toEqual(0x2A.toByte())
        expect(reader.nextBoolean()).toBe(true)
        expect(reader.nextShort(ByteOrder.BIG_ENDIAN)).toEqual(1024.toShort())
        expect(reader.nextInt()).toEqual(987654321)
        expect(reader.nextLong(ByteOrder.BIG_ENDIAN)).toEqual(1122334455667788L)
        expect(reader.nextFloat()).toEqual(2.5f)
        expect(kotlin.math.abs(reader.nextDouble() - 6.283185307) <= 1e-9).toBe(true)
        expect(reader.nextString(10)).toEqual("StreamTail")

    }


    it("KNodeReadable KNodeWritable and BinaryBufferStreamAdapter pipeline transfer chunks asynchronously") {

        val bufferSource = BinaryBufferStreamAdapter.toReadable(
            ByteBuffer.fromString("alpha\nbeta\ngamma\ndelta")
        )
        val collected = bufferSource.readAll().await().toString(KNodeBufferEncoding.UTF8)
        expect(collected.split("\n")).toEqual(listOf("alpha", "beta", "gamma", "delta"))

        var committedBytes: ByteArray? = null
        val source = KNodeStream.readableFromBuffer(KNodeBuffer.from("Hello, non-blocking world!"))
        val sink = KNodeStream.createMemoryWritable { buf ->
            committedBytes = buf.toByteArray()
            KNodePromise.resolve(Unit)
        }
        KNodeStream.pipeline(source, destination = sink).await()

        expect(sink.isFinished).toBe(true)
        val captured = committedBytes
        expect(captured).toBeNotNull(); if (captured == null) throw AssertionError("Expected captured bytes to be non-null")
        expect(ByteBuffer.wrap(captured).toString()).toEqual("Hello, non-blocking world!")

        val pass = PassThrough()
        val memoryOut = WritableByteBuffer()
        val writableSink = BinaryBufferStreamAdapter.toWritable(memoryOut)
        val transformSource = KNodeStream.readableFromBuffer(KNodeBuffer.from("GENERICUI"))
        KNodeStream.pipeline(transformSource, pass, destination = writableSink).await()
        expect(memoryOut.toString()).toEqual("GENERICUI")

    }


    it("ConfigDirectory and CacheDirectory implement UserDirectory contract with KNode streams and openDatabase") {

        GenericUI.applicationName = "AsyncFsTestApp"

        val configDir = ConfigDirectory(appName = "AsyncFsTestApp", subdirectory = "prefs")
        val cacheDir = CacheDirectory(appName = "AsyncFsTestApp", subdirectory = "http")
        val dirs: List<UserDirectory> = listOf(configDir, cacheDir)
        for (dir in dirs) {
            expect(dir.ensureExists()).toBe(true)
        }

        val resolved = configDir.resolve("assets", "../config/app.json")
        expect(resolved.endsWith("app.json")).toBe(true)

        expect(configDir.write("window.json", KNodeBuffer.from("{\"maximized\":true}"))).toBe(true)
        expect(configDir.read("window.json")?.toString(KNodeBufferEncoding.UTF8)).toEqual("{\"maximized\":true}")

        val cfgStream: KNodeWritable = configDir.openWritable("recent.txt", append = false)
        cfgStream.write("project-1.gui")
        cfgStream.end().await()
        val cfgReadable: KNodeReadable? = configDir.openReadable("recent.txt")
        expect(cfgReadable).toBeNotNull(); if (cfgReadable == null) throw AssertionError("Expected cfgReadable to be non-null")
        expect(cfgReadable.readAll().await().toString(KNodeBufferEncoding.UTF8)).toEqual("project-1.gui")
        cfgReadable.close().await()

        val cfgDb = configDir.openDatabase("preferences", version = 3)
        expect(cfgDb.resolvedFilePath.endsWith("preferences.db")).toBe(true)
        expect(cfgDb.writeText("theme", "dark")).toBe(true)
        expect(cfgDb.readText("theme")).toEqual("dark")
        cfgDb.dispose()
        configDir.clear()
        cacheDir.clear()
        configDir.dispose()
        cacheDir.dispose()

    }


    it("Database executes structured enum and class queries and translates parameterized SQL without string parsing") {

        val db = Database(databaseName = "CatalogTestDb", version = 1)
        val schema = DatabaseTableSchema(
            tableName = "items",
            primaryKeyColumn = "key",
            columns = listOf(
                DatabaseColumnSpec("key", DatabaseColumnType.STRING, primaryKey = true),
                DatabaseColumnSpec("title", DatabaseColumnType.STRING, nullable = false, indexed = true),
                DatabaseColumnSpec("category", DatabaseColumnType.STRING, nullable = false, indexed = true),
                DatabaseColumnSpec("priceCents", DatabaseColumnType.INT64, nullable = false, indexed = true),
                DatabaseColumnSpec("inStock", DatabaseColumnType.BOOLEAN, nullable = false)
            )
        )
        expect(db.defineTable(schema)).toBe(true)

        val ddlStatements = DatabaseQuerySqlTranslator.buildCreateTableSql(schema)
        expect(ddlStatements.first().sql.startsWith("CREATE TABLE IF NOT EXISTS \"items\"")).toBe(true)
        expect(ddlStatements.any { it.sql.contains("CREATE INDEX IF NOT EXISTS") }).toBe(true)

        val sampleItems = listOf(
            DatabaseRecord("item_1")
                .withString("title", "Pro Canvas Brush Pack")
                .withString("category", "brushes")
                .withLong("priceCents", 1500L)
                .withBoolean("inStock", true),
            DatabaseRecord("item_2")
                .withString("title", "Pro Vector Icons")
                .withString("category", "icons")
                .withLong("priceCents", 2500L)
                .withBoolean("inStock", true),
            DatabaseRecord("item_3")
                .withString("title", "Starter Palette")
                .withString("category", "palettes")
                .withLong("priceCents", 500L)
                .withBoolean("inStock", false),
            DatabaseRecord("item_4")
                .withString("title", "Pro Shader Filters")
                .withString("category", "filters")
                .withLong("priceCents", 3500L)
                .withBoolean("inStock", true)
        )
        for (rec in sampleItems) {
            expect(db.putRecord("items", rec)).toBe(true)
        }
        expect(db.count("items")).toEqual(4L)

        val filter = DatabaseFilter.and(
            DatabaseFilter.startsWith("title", "Pro "),
            DatabaseFilter.eq("inStock", true),
            DatabaseFilter.between("priceCents", 1000L, 3000L),
            DatabaseFilter.inStrings("category", listOf("brushes", "icons", "filters"))
        )
        val query = DatabaseQuery.from("items")
            .where(filter)
            .orderBy("priceCents", DatabaseSortDirection.DESCENDING)
            .limit(10)

        val prepared = DatabaseQuerySqlTranslator.buildSelectSql(query)
        expect(prepared.sql.contains("SELECT * FROM \"items\" WHERE")).toBe(true)
        expect(prepared.sql.contains("ORDER BY \"priceCents\" DESC LIMIT 10")).toBe(true)
        expect(prepared.bindValues.contains(DatabaseValue.of("Pro %"))).toBe(true)

        val matches = db.query(query)
        expect(matches.size).toEqual(2)
        expect(matches[0].key).toEqual("item_2")
        expect(matches[1].key).toEqual("item_1")

        val blobWriter = db.openWritable("blobs", "thumbnail_1")
        blobWriter.write(byteArrayOf(1, 2, 3, 4, 5))
        blobWriter.end().await()
        val blobReader = db.openReadable("blobs", "thumbnail_1")
        expect(blobReader).toBeNotNull(); if (blobReader == null) throw AssertionError("Expected blobReader to be non-null")
        expect(blobReader.readAll().await().toByteArray().toList()).toEqual(listOf<Byte>(1, 2, 3, 4, 5))

        val deleted = db.deleteWhere(
            DatabaseQuery.from("items").where(DatabaseFilter.eq("inStock", false))
        )
        expect(deleted).toEqual(1)
        expect(db.getRecord("items", "item_3")).toBeNull()
        expect(db.count("items")).toEqual(3L)

        db.dispose()

    }


    it("ResourceID openReadable reads compiled resource payload as KNodeReadable") {

        val rawResId = RawResourceID(0x7f070099, "sample_shader", "raw/sample_shader.glsl")
        val prevResolver = ResourceResolver.customResolver
        try {
            ResourceResolver.customResolver = object : DefaultResourceResolverNativeImpl() {
                override fun resolveBytes(resId: ResourceID): ByteArray? =
                    if (resId == rawResId) "void main() { gl_Position = vec4(0.0); }".encodeToByteArray() else null
            }

            val stream = rawResId.openReadable()
            expect(stream).toBeNotNull(); if (stream == null) throw AssertionError("Expected stream to be non-null")
            val content = stream.readAll().await().toString(KNodeBufferEncoding.UTF8)
            expect(content).toEqual("void main() { gl_Position = vec4(0.0); }")
        } finally {
            ResourceResolver.customResolver = prevResolver
        }

    }
}
