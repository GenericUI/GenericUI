package com.nexustools.genericui.jvm

import com.nexustools.genericui.res.Resources
import com.nexustools.genericui.resources.ResourceID
import com.nexustools.genericui.resources.ResourceType
import com.nexustools.genericui.util.db.DatabaseColumnSpec
import com.nexustools.genericui.util.db.DatabaseColumnType
import com.nexustools.genericui.util.db.DatabaseFilter
import com.nexustools.genericui.util.db.DatabaseQuery
import com.nexustools.genericui.util.db.DatabaseRecord
import com.nexustools.genericui.util.db.DatabaseTableSchema
import com.nexustools.knode.buffer.KNodeBufferEncoding
import com.nexustools.knode.jest.dsl.JestSuite
import com.nexustools.knode.jest.dsl.JestSuiteNode
import com.nexustools.knode.jest.dsl.jestSuite

@JestSuite
val jvmUiThreadDispatcherAndDatabaseResourceSuite: JestSuiteNode = jestSuite("JvmUiThreadDispatcherAndDatabaseResourceTest") {

    it("uiThreadDispatcherSeparatesLogicAndUiThreadsAndSupportsBlockingRoundTrip") {

        var fakeMainThread: Thread? = Thread.currentThread()
        val postedToUi = ArrayList<() -> Unit>()
        val dispatcher = object : JvmUiThreadDispatcherBase("GenericUI-Test-Logic") {
            override fun isOnToolkitMainThread(): Boolean = Thread.currentThread() === fakeMainThread
            override fun postToToolkitUiThread(task: () -> Unit) {
                postedToUi.add(task)
            }
        }

        expect(dispatcher.isSplitThreadingEnabled).toBe(true)
        expect(dispatcher.isOnUiThread()).toBe(true)
        expect(dispatcher.isOnLogicThread()).toBe(false)

        val trace = ArrayList<String>()
        dispatcher.dispatchToLogic {
            expect(dispatcher.isOnLogicThread()).toBe(true)
            expect(dispatcher.isOnUiThread()).toBe(false)
            trace.add("logic-start")

            val syncValue = dispatcher.runOnUiBlocking {
                expect(dispatcher.isOnUiThread()).toBe(true)
                expect(dispatcher.isOnLogicThread()).toBe(false)
                "from-ui-sync"
            }
            trace.add("sync:$syncValue")

            dispatcher.dispatchToUi {
                expect(dispatcher.isOnUiThread()).toBe(true)
                expect(dispatcher.isOnLogicThread()).toBe(false)
                trace.add("ui-queued")
            }
            expect(dispatcher.isOnLogicThread()).toBe(true)
            trace.add("logic-end")
        }

        expect(trace).toEqual(listOf("logic-start", "sync:from-ui-sync", "logic-end", "ui-queued"))

        // When invoked asynchronously off the toolkit UI thread, posts wakeup via postToToolkitUiThread
        // instead of executing UI mutations directly on the caller's background thread.
        fakeMainThread = null
        dispatcher.dispatchToUi {
            trace.add("async-ui")
        }
        expect(trace.contains("async-ui")).toBe(false)
        expect(postedToUi.size).toEqual(1)
        fakeMainThread = Thread.currentThread()
        postedToUi.removeAt(0).invoke()
        expect(trace.contains("async-ui")).toBe(true)

    }


    it("databaseBaseAndResourceResolverBaseHandleQueriesBlobsAndLocalFiles") {

        val db = object : JvmDatabaseBase(databaseName = "JvmBaseDb", filePath = ":memory:") {}
        val schema = DatabaseTableSchema(
            tableName = "tracks",
            primaryKeyColumn = "key",
            columns = listOf(
                DatabaseColumnSpec("key", DatabaseColumnType.STRING, primaryKey = true),
                DatabaseColumnSpec("title", DatabaseColumnType.STRING, nullable = false),
                DatabaseColumnSpec("durationMs", DatabaseColumnType.INT64, nullable = false)
            )
        )
        expect(db.defineTable(schema)).toBe(true)
        expect(db.putRecord("tracks", DatabaseRecord("t1").withString("title", "Song One").withLong("durationMs", 180_000L))).toBe(true)
        expect(db.exists("tracks", "t1")).toBe(true)
        expect(db.getRecord("tracks", "t1")?.getString("title")).toEqual("Song One")
        expect(db.keys("tracks", "t")).toEqual(listOf("t1"))
        expect(db.count(DatabaseQuery.from("tracks").where(DatabaseFilter.eq("title", "Song One")))).toEqual(1L)

        val writable = db.openWritable("blobs", "cover")
        writable.write("blob-payload")
        writable.end().await()
        expect(db.totalByteSize("blobs") > 0L).toBe(true)
        val readable = db.openReadable("blobs", "cover")
        expect(readable).toBeNotNull(); if (readable == null) throw AssertionError("Expected readable to be non-null")
        expect(readable.readAll().await().toString(KNodeBufferEncoding.UTF8)).toEqual("blob-payload")
        readable.close().await()
        expect(db.delete("tracks", "t1")).toBe(true)
        expect(db.exists("tracks", "t1")).toBe(false)
        expect(JvmDatabaseBase.resolveDatabaseFilePath("Test", ":memory:")).toEqual(":memory:")
        db.dispose()

        val tempDir = java.io.File(System.getProperty("java.io.tmpdir", "."), "gui_res_base_${System.nanoTime()}").apply {
            mkdirs()
        }
        try {
            val localFile = java.io.File(tempDir, "shader.txt")
            localFile.writeText("precision highp float;")
            val resolver = object : JvmResourceResolverBase() {
                override fun findLocalResourceFile(resId: ResourceID): java.io.File? =
                    if (resId.name == "local_shader") localFile else super.findLocalResourceFile(resId)
            }
            val fileResId = ResourceID(0x7f079001, ResourceType.RAW, "local_shader", "raw/local_shader.txt")
            expect(resolver.resolveBytes(fileResId)?.decodeToString()).toEqual("precision highp float;")
            expect(resolver.resolveUrl(fileResId).startsWith("file:")).toBe(true)
            val fileStream = resolver.openResourceStream(fileResId)
            expect(fileStream).toBeNotNull(); if (fileStream == null) throw AssertionError("Expected fileStream to be non-null")
            expect(fileStream.readAll().await().toString(KNodeBufferEncoding.UTF8)).toEqual("precision highp float;")
            fileStream.close().await()

            val memResId = ResourceID(0x7f079002, ResourceType.RAW, "mem_cfg", "raw/mem_cfg.json")
            Resources.activeTable.registerRawText(memResId, "{\"ok\":1}")
            val memStream = resolver.openResourceStream(memResId)
            expect(memStream).toBeNotNull(); if (memStream == null) throw AssertionError("Expected memStream to be non-null")
            expect(memStream.readAll().await().toString(KNodeBufferEncoding.UTF8)).toEqual("{\"ok\":1}")
            memStream.close().await()
        } finally {
            tempDir.deleteRecursively()
        }

    }
}
