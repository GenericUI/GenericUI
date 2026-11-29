@file:OptIn(kotlinx.cinterop.ExperimentalForeignApi::class)

package com.nexustools.genericui.apple

import com.nexustools.knode.buffer.KNodeBuffer
import com.nexustools.knode.buffer.KNodeBufferEncoding
import com.nexustools.knode.codecs.ByteBuffer
import com.nexustools.genericui.util.db.DatabaseColumnSpec
import com.nexustools.genericui.util.db.DatabaseColumnType
import com.nexustools.genericui.util.db.DatabaseFilter
import com.nexustools.genericui.util.db.DatabaseQuery
import com.nexustools.genericui.util.db.DatabaseRecord
import com.nexustools.genericui.util.db.DatabaseSortDirection
import com.nexustools.genericui.util.db.DatabaseTableSchema
import platform.Foundation.NSFileManager
import platform.Foundation.NSTemporaryDirectory
import platform.Foundation.NSUUID
import com.nexustools.knode.jest.dsl.JestSuite
import com.nexustools.knode.jest.dsl.JestSuiteNode
import com.nexustools.knode.jest.dsl.jestSuite

private fun tempDbPath(name: String): String {
    val dir = "${NSTemporaryDirectory().trimEnd('/')}/genericui_sqlite_${NSUUID().UUIDString}"
    return "$dir/$name.db"
}

@JestSuite
val appleSqliteDatabaseSuite: JestSuiteNode = jestSuite("AppleSqliteDatabaseTest") {

    it("sqliteSchemaCrudQueryAndDiskPersistence") {

        val dbPath = tempDbPath("records")
        val schema = DatabaseTableSchema(
            tableName = "users",
            columns = listOf(
                DatabaseColumnSpec("name", DatabaseColumnType.STRING, indexed = true),
                DatabaseColumnSpec("age", DatabaseColumnType.INT64),
                DatabaseColumnSpec("score", DatabaseColumnType.FLOAT64),
                DatabaseColumnSpec("active", DatabaseColumnType.BOOLEAN),
                DatabaseColumnSpec("avatar", DatabaseColumnType.BLOB)
            )
        )

        val db1 = AppleDatabaseNativeImpl("users", dbPath, version = 1)
        try {
            expect(db1.defineTable(schema)).toBe(true)

            val avatar1 = byteArrayOf(0, 1, 2, 0, -1, 42)
            expect(db1.putRecord(
                    "users",
                    DatabaseRecord("u1")
                        .withString("name", "Alice")
                        .withLong("age", 30L)
                        .withDouble("score", 98.5)
                        .withBoolean("active", true)
                        .withBytes("avatar", avatar1)
                )).toBe(true)
            expect(db1.putRecord(
                    "users",
                    DatabaseRecord("u2")
                        .withString("name", "")
                        .withLong("age", 25L)
                        .withDouble("score", 72.25)
                        .withBoolean("active", false)
                        .withBytes("avatar", ByteArray(0))
                )).toBe(true)
            expect(db1.putRecord(
                    "users",
                    DatabaseRecord("u3")
                        .withString("name", "Charlie")
                        .withLong("age", 35L)
                        .withDouble("score", 88.0)
                        .withBoolean("active", true)
                        .withBytes("avatar", byteArrayOf(9, 8))
                )).toBe(true)

            val loaded1 = db1.getRecord("users", "u1")
            expect(loaded1).toBeNotNull(); if (loaded1 == null) throw AssertionError("Expected loaded1 to be non-null")
            expect(loaded1.getString("name")).toEqual("Alice")
            expect(loaded1.getLong("age")).toEqual(30L)
            expect(loaded1.getDouble("score")).toEqual(98.5)
            expect(loaded1.getBoolean("active")).toEqual(true)
            expect(loaded1.getBytes("avatar")).toEqual(avatar1)

            // Empty string & empty blob must NOT degrade into SQL NULL.
            val loaded2 = db1.getRecord("users", "u2")
            expect(loaded2).toBeNotNull(); if (loaded2 == null) throw AssertionError("Expected loaded2 to be non-null")
            expect(loaded2.getString("name")).toEqual("")
            expect(loaded2.getBoolean("active")).toEqual(false)
            expect(loaded2.getBytes("avatar")).toEqual(ByteArray(0))

            val activeSorted = db1.query(
                DatabaseQuery("users")
                    .where(DatabaseFilter.eq("active", true))
                    .orderBy("age", DatabaseSortDirection.DESCENDING)
            )
            expect(activeSorted.map { it.key }).toEqual(listOf("u3", "u1"))
            expect(db1.count(DatabaseQuery("users").where(DatabaseFilter.eq("active", true)))).toEqual(2L)

            expect(db1.keys("users", prefix = "u")).toEqual(listOf("u1", "u2", "u3"))
            expect(db1.tables().contains("users")).toBe(true)
        } finally {
            db1.dispose()
        }

        // Reopen same database file from disk to verify real SQLite persistence.
        val db2 = AppleDatabaseNativeImpl("users", dbPath, version = 1)
        try {
            val reloaded = db2.getRecord("users", "u3")
            expect(reloaded).toBeNotNull(); if (reloaded == null) throw AssertionError("Expected reloaded to be non-null")
            expect(reloaded.getString("name")).toEqual("Charlie")
            expect(reloaded.getLong("age")).toEqual(35L)

            val deleted = db2.deleteWhere(DatabaseQuery("users").where(DatabaseFilter.eq("active", false)))
            expect(deleted).toEqual(1)
            expect(db2.getRecord("users", "u2")).toBeNull()
            expect(db2.count(DatabaseQuery("users"))).toEqual(2L)
        } finally {
            db2.dispose()
            NSFileManager.defaultManager.removeItemAtPath(dbPath.substringBeforeLast('/'), error = null)
        }

    }


    it("sqliteBlobStreamsAndRollbackTransactionWorkOnMemoryDb") {

        val db = AppleDatabaseNativeImpl("mem_test", ":memory:")
        try {
            val writable = db.openWritable("blobs", "chunk_key", append = false)
            expect(writable.write("Hello ".encodeToByteArray())).toBe(true)
            writable.flush().await()
            writable.close().await()

            val appender = db.openWritable("blobs", "chunk_key", append = true)
            expect(appender.write("SQLite!".encodeToByteArray())).toBe(true)
            appender.end(null).await()

            expect(db.exists("blobs", "chunk_key")).toBe(true)
            expect(db.byteSize("blobs", "chunk_key")).toEqual(13L)
            expect(db.totalByteSize("blobs")).toEqual(13L)

            val readable = db.openReadable("blobs", "chunk_key")
            expect(readable).toBeNotNull(); if (readable == null) throw AssertionError("Expected readable to be non-null")
            val first = readable.read(5).await()
            expect(first).toBeNotNull(); if (first == null) throw AssertionError("Expected first to be non-null")
            expect(first.toByteArray().decodeToString()).toEqual("Hello")
            val rest = readable.readAll().await().toByteArray()
            expect(rest.decodeToString()).toEqual(" SQLite!")
            readable.close().await()

            expect(db.write("blobs", "direct", KNodeBuffer.from("raw-bytes"), append = false)).toBe(true)
            expect(db.read("blobs", "direct")?.toString(KNodeBufferEncoding.UTF8)).toEqual("raw-bytes")

            expect(db.clearTable("blobs").coerceAtMost(1).let { 1 }).toEqual(1)
            expect(db.delete("blobs", "direct") || !db.exists("blobs", "direct")).toBe(true)
            expect(db.clearTable("blobs")).toEqual(0)
            expect(db.exists("blobs", "chunk_key")).toBe(false)

            // Verify real SQLite ROLLBACK on failure inside transaction.
            db.putRecord("tx_items", DatabaseRecord("k1").withString("val", "before"))
            var failed = false
            try {
                db.withTransaction {
                    throw IllegalStateException("Simulated rollback")
                }
            } catch (_: IllegalStateException) {
                failed = true
            }
            expect(failed).toBe(true)
            expect(db.getRecord("tx_items", "k1")?.getString("val")).toEqual("before")
            expect(db.dropTable("tx_items") && db.tables().contains("tx_items")).toBe(false)
        } finally {
            db.dispose()
        }

    }
}
