package com.nexustools.genericui.util.db

import com.nexustools.genericui.nativeimpl.system.DefaultDatabaseNativeImpl
import com.nexustools.genericui.nativeimpl.system.DefaultUiTimerNativeImpl
import com.nexustools.genericui.nativeimpl.system.DefaultUserDirectoryNativeImpl
import com.nexustools.knode.buffer.KNodeBuffer
import com.nexustools.knode.buffer.KNodeBufferEncoding
import com.nexustools.knode.jest.dsl.JestSuite
import com.nexustools.knode.jest.dsl.JestSuiteNode
import com.nexustools.knode.jest.dsl.jestSuite

@JestSuite
val databaseSqlAndDefaultsSuite: JestSuiteNode = jestSuite("DatabaseSqlAndDefaultsTest") {

    it("translatesSchemasUpsertsSelectsCountsDeletesAndAllFilterOperatorsToSql") {
        expect(DatabaseQuerySqlTranslator.sanitizeIdentifier("123-bad col!")).toEqual("t_123_bad_col_")
        expect(DatabaseQuerySqlTranslator.sanitizeIdentifier("   ")).toEqual("t_")
        expect(DatabaseQuerySqlTranslator.quoteIdentifier("my col")).toEqual("\"my_col\"")

        // Default key-value schema emits table + updatedAt index
        val defaultDdl = DatabaseQuerySqlTranslator.buildCreateTableSql(DatabaseTableSchema(tableName = "kv"))
        expect(defaultDdl.size).toEqual(2)
        expect(defaultDdl[0].sql.contains("CREATE TABLE IF NOT EXISTS \"kv\"")).toBe(true)
        expect(defaultDdl[0].sql.contains("PRIMARY KEY")).toBe(true)
        expect(defaultDdl[1].sql).toEqual("CREATE INDEX IF NOT EXISTS \"idx_kv_updatedAt\" ON \"kv\" (\"updatedAt\")")

        val customSchema = DatabaseTableSchema(
            tableName = "users",
            primaryKeyColumn = "id",
            columns = listOf(
                DatabaseColumnSpec("id", DatabaseColumnType.STRING, primaryKey = true, indexed = true),
                DatabaseColumnSpec("email", DatabaseColumnType.STRING, nullable = false, unique = true, indexed = true),
                DatabaseColumnSpec("age", DatabaseColumnType.INT64, nullable = true, indexed = false)
            )
        )
        val userDdl = DatabaseQuerySqlTranslator.buildCreateTableSql(customSchema)
        expect(userDdl.size).toEqual(2) // table + index on email (primaryKey index skipped)
        expect(userDdl[0].sql.contains("\"email\" TEXT NOT NULL UNIQUE")).toBe(true)
        expect(userDdl[1].sql).toEqual("CREATE INDEX IF NOT EXISTS \"idx_users_email\" ON \"users\" (\"email\")")

        val upsert = DatabaseQuerySqlTranslator.buildUpsertRecordSql(
            "users",
            DatabaseRecord("u1").withString("email", "a@b.com").withInt("age", 30),
            primaryKeyColumn = "id"
        )
        expect(upsert.sql).toEqual("INSERT OR REPLACE INTO \"users\" (\"id\", \"email\", \"age\") VALUES (?, ?, ?)")
        expect(upsert.bindValues.size).toEqual(3)

        // Filter SQL translation across all operators + LIKE wildcard escaping + empty/single/multi groups
        val complexFilter = DatabaseFilter.and(
            DatabaseFilter.eq("email", DatabaseValue.Null),
            DatabaseFilter.neq("age", DatabaseValue.Null),
            DatabaseFilter.lt("age", 50),
            DatabaseFilter.lte("age", 40L),
            DatabaseFilter.gt("score", 1.5),
            DatabaseFilter.gte("score", 0.5),
            DatabaseFilter.startsWith("name", "100%_\\"),
            DatabaseFilter.contains("bio", "a_b%c"),
            DatabaseFilter.inStrings("role", emptyList()),
            DatabaseFilter.inInts("tier", listOf(1, 2)),
            DatabaseFilter.between("age", 18, 65),
            DatabaseFilter.isNull("deletedAt"),
            DatabaseFilter.isNotNull("createdAt")
        ) or DatabaseFilter.and(DatabaseFilter.neq("status", "banned"))

        val selectQuery = DatabaseQuery.from("users")
            .select("id", "email")
            .where(complexFilter)
            .orderBy("age", DatabaseSortDirection.DESCENDING)
            .offset(5)
        val selectSql = DatabaseQuerySqlTranslator.buildSelectSql(selectQuery)
        expect(selectSql.sql.contains("SELECT \"id\", \"email\" FROM \"users\" WHERE ")).toBe(true)
        expect(selectSql.sql.contains("\"email\" IS NULL")).toBe(true)
        expect(selectSql.sql.contains("\"age\" IS NOT NULL")).toBe(true)
        expect(selectSql.sql.contains("LIKE ? ESCAPE '\\'")).toBe(true)
        expect(selectSql.sql.contains("1 = 0")).toBe(true)
        expect(selectSql.sql.contains("\"tier\" IN (?, ?)")).toBe(true)
        expect(selectSql.sql.contains("\"age\" BETWEEN ? AND ?")).toBe(true)
        expect(selectSql.sql.contains("ORDER BY \"age\" DESC")).toBe(true)
        expect(selectSql.sql.contains("LIMIT -1 OFFSET 5")).toBe(true)
        expect(selectSql.bindValues.any { it.asString() == "100\\%\\_\\\\%" }).toBe(true)
        expect(selectSql.bindValues.any { it.asString() == "%a\\_b\\%c%" }).toBe(true)

        val limited = DatabaseQuerySqlTranslator.buildSelectSql(selectQuery.limit(10))
        expect(limited.sql.endsWith("LIMIT 10 OFFSET 5")).toBe(true)

        val countSql = DatabaseQuerySqlTranslator.buildCountSql(DatabaseQuery.from("users").where(DatabaseFilter.eq("active", true)))
        expect(countSql.sql).toEqual("SELECT COUNT(*) FROM \"users\" WHERE \"active\" = ?")
        expect(countSql.bindValues).toEqual(listOf(DatabaseValue.of(true)))

        val deleteSql = DatabaseQuerySqlTranslator.buildDeleteSql(DatabaseQuery.from("users").where(DatabaseFilter.eq("id", "u1")))
        expect(deleteSql.sql).toEqual("DELETE FROM \"users\" WHERE \"id\" = ?")
    }

    it("evaluatesDatabaseValuesRecordsFiltersAndDefaultDatabaseNativeImplAsyncAndDisposed") {
        // DatabaseValue conversions & cross-type numeric comparisons
        val intVal = DatabaseValue.of(42L)
        val dblVal = DatabaseValue.of(42.0)
        expect(intVal == dblVal).toBe(true)
        expect(intVal.compareTo(dblVal)).toEqual(0)
        expect(DatabaseValue.Null.compareTo(intVal) < 0).toBe(true)
        expect(DatabaseValue.of("yes").asBoolean()).toBe(true)
        expect(DatabaseValue.of("0").asBoolean()).toBe(false)
        expect(DatabaseValue.of("maybe").asBoolean()).toBeNull()
        expect(DatabaseValue.of(byteArrayOf(1, 2)).compareTo(DatabaseValue.of(byteArrayOf(1, 3))) < 0).toBe(true)
        expect(DatabaseValue.Null.toString()).toEqual("NULL")

        val db = DefaultDatabaseNativeImpl(databaseName = "TestDb", filePath = ":memory:")
        expect(db.defineTable(DatabaseTableSchema("items"))).toBe(true)
        expect(db.putRecord("   ", DatabaseRecord("k0").withString("name", "Zero").withDouble("price", 5.0))).toBe(true)
        expect(db.tables().contains("default")).toBe(true)

        val r1 = DatabaseRecord("r1").withString("name", "Alpha").withInt("rank", 2).withBoolean("active", true)
        val r2 = DatabaseRecord("r2").withString("name", "Beta").withInt("rank", 1).withBoolean("active", false)
        val r3 = DatabaseRecord("r3").withString("name", "AlphaPlus").withInt("rank", 3).withBoolean("active", true)
        db.putRecord("items", r1)
        db.putRecord("items", r2)
        db.putRecord("items", r3)

        val queried = db.query(
            DatabaseQuery.from("items")
                .where(DatabaseFilter.startsWith("name", "Alpha"))
                .andWhere(DatabaseFilter.eq("active", true))
                .orderBy("rank", DatabaseSortDirection.DESCENDING)
                .offset(0)
                .limit(1)
                .select("name", "rank")
        )
        expect(queried.size).toEqual(1)
        expect(queried[0].getString("name")).toEqual("AlphaPlus")
        expect(queried[0].getInt("rank")).toEqual(3)
        expect(queried[0].getBoolean("active")).toBeNull() // projected out

        expect(db.count(DatabaseQuery.from("items"))).toEqual(3L)
        expect(db.count(DatabaseQuery.from("items").where(DatabaseFilter.between("rank", 1, 2)))).toEqual(2L)
        expect(db.keys("items", "r")).toEqual(listOf("r1", "r2", "r3"))

        // Binary write / append / read / openReadable / openWritable / byteSize / totalByteSize
        expect(db.write("blobs", "doc", KNodeBuffer.from("hello"), append = false)).toBe(true)
        expect(db.write("blobs", "doc", KNodeBuffer.from(" world"), append = true)).toBe(true)
        expect(db.byteSize("blobs", "doc")).toEqual(11L)
        expect(db.totalByteSize("blobs")).toEqual(11L)
        expect(db.read("blobs", "doc")?.toString(KNodeBufferEncoding.UTF8)).toEqual("hello world")

        val writable = db.openWritable("blobs", "streamed")
        writable.write("stream-data")
        writable.end().await()
        val readable = db.openReadable("blobs", "streamed")
        expect(readable).toBeNotNull(); if (readable == null) throw AssertionError("Expected readable")
        expect(readable.readAll().await().toString(KNodeBufferEncoding.UTF8)).toEqual("stream-data")
        readable.close().await()
        expect(db.openReadable("blobs", "missing")).toBeNull()

        expect(db.deleteWhere(DatabaseQuery.from("items").where(DatabaseFilter.eq("rank", 2)))).toEqual(1)
        expect(db.delete("items", "r2")).toBe(true)
        expect(db.exists("items", "r2")).toBe(false)
        expect(db.clearTable("items")).toEqual(1)
        expect(db.dropTable("items")).toBe(true)

        // Disposed DB refuses all mutations and queries cleanly
        db.dispose()
        expect(db.isDisposed).toBe(true)
        expect(db.defineTable(DatabaseTableSchema("after"))).toBe(false)
        expect(db.putRecord("after", r1)).toBe(false)
        expect(db.getRecord("after", "r1")).toBeNull()
        expect(db.query(DatabaseQuery.from("after")).isEmpty()).toBe(true)
        expect(db.count(DatabaseQuery.from("after"))).toEqual(0L)
        expect(db.deleteWhere(DatabaseQuery.from("after"))).toEqual(0)
        expect(db.write("after", "k", KNodeBuffer.from("x"))).toBe(false)
        expect(db.exists("after", "k")).toBe(false)
        expect(db.delete("after", "k")).toBe(false)
        expect(db.keys("after").isEmpty()).toBe(true)
        expect(db.clearTable("after")).toEqual(0)
        expect(db.dropTable("after")).toBe(false)
        expect(db.tables().isEmpty()).toBe(true)
        expect(db.totalByteSize("after")).toEqual(0L)
    }

    it("exercisesDefaultUiTimerNativeImplAndDefaultUserDirectoryNativeImpl") {
        val timer = DefaultUiTimerNativeImpl()
        val log = mutableListOf<String>()
        val t1 = timer.setTimeout(100) { log.add("t1") }
        val t2 = timer.setTimeout(50) { log.add("t2") }
        val tCanceled = timer.setTimeout(25) { log.add("canceled") }
        val intervalId = timer.setInterval(40) { log.add("tick") }

        expect(timer.activeTimerCount).toEqual(4)
        expect(timer.isTimerActive(tCanceled)).toBe(true)
        timer.clearTimer(tCanceled)
        expect(timer.isTimerActive(tCanceled)).toBe(false)

        // Advance 90ms: t2 @50ms, tick @40ms, tick @80ms should fire in exact chronological order
        val fired = timer.advanceTimeBy(90)
        expect(fired).toEqual(3)
        expect(log).toEqual(listOf("tick", "t2", "tick"))
        expect(timer.currentTimeMs).toEqual(90L)

        // flushAll fires remaining one-shot t1 @100ms and stops despite interval remaining
        timer.flushAll()
        expect(log.contains("t1")).toBe(true)
        expect(timer.isTimerActive(t1)).toBe(false)

        timer.clearTimer(intervalId)
        timer.clearAllTimers()
        expect(timer.activeTimerCount).toEqual(0)
        timer.dispose()
        expect(timer.isDisposed).toBe(true)
        expect(timer.setTimeout(10) {}).toEqual(-1)
        expect(timer.setInterval(10) {}).toEqual(-1)
        expect(timer.advanceTimeBy(10)).toEqual(0)
        expect(timer.flushAll()).toEqual(0)

        // DefaultUserDirectoryNativeImpl
        val userDir = DefaultUserDirectoryNativeImpl(appName = "MyApp", subdirectory = "\\sub\\nested\\", scheme = "cache")
        expect(userDir.directoryPath).toEqual("cache://MyApp/sub/nested")
        expect(userDir.ensureDirectoryExists()).toBe(true)
        expect(userDir.resolveFilePath("bad:name*?txt")).toEqual("cache://MyApp/sub/nested/bad_name__txt")
        expect(userDir.resolveFilePath("cache://MyApp/sub/nested/inside.bin")).toEqual("cache://MyApp/sub/nested/inside.bin")

        val payload = byteArrayOf(10, 20, 30)
        expect(userDir.writeBytes("data.bin", payload)).toBe(true)
        payload[0] = 99 // defensive copy check
        expect(userDir.readBytes("data.bin")?.toList()).toEqual(listOf<Byte>(10, 20, 30))
        expect(userDir.exists("data.bin")).toBe(true)
        expect(userDir.fileSize("data.bin")).toEqual(3L)
        expect(userDir.totalByteSize()).toEqual(3L)
        expect(userDir.listFiles()).toEqual(listOf("data.bin"))
        expect(userDir.delete("data.bin")).toBe(true)
        expect(userDir.exists("data.bin")).toBe(false)
        expect(userDir.clearAll()).toEqual(0)

        userDir.dispose()
        expect(userDir.isDisposed).toBe(true)
        expect(userDir.ensureDirectoryExists()).toBe(false)
        expect(userDir.writeBytes("x.bin", byteArrayOf(1))).toBe(false)
        expect(userDir.readBytes("x.bin")).toBeNull()
        expect(userDir.exists("x.bin")).toBe(false)
        expect(userDir.fileSize("x.bin")).toEqual(0L)
        expect(userDir.delete("x.bin")).toBe(false)
    }
}
