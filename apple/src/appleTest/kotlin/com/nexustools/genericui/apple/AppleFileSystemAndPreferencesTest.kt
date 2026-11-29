@file:OptIn(kotlinx.cinterop.ExperimentalForeignApi::class)

package com.nexustools.genericui.apple

import com.nexustools.genericui.component.system.PreferenceChangeListener
import com.nexustools.knode.buffer.KNodeBufferEncoding
import com.nexustools.knode.codecs.BinaryValue
import com.nexustools.genericui.res.Resources
import com.nexustools.genericui.resources.ResourceID
import com.nexustools.genericui.resources.ResourceType
import com.nexustools.knode.codecs.BinaryPlist
import com.nexustools.genericui.util.UserDirectory
import platform.Foundation.NSFileManager
import platform.Foundation.NSTemporaryDirectory
import platform.Foundation.NSUUID
import com.nexustools.knode.jest.dsl.JestSuite
import com.nexustools.knode.jest.dsl.JestSuiteNode
import com.nexustools.knode.jest.dsl.jestSuite

private fun newTempDir(prefix: String): String {
    return "${NSTemporaryDirectory().trimEnd('/')}/${prefix}_${NSUUID().UUIDString}"
}

@JestSuite
val appleFileSystemAndPreferencesSuite: JestSuiteNode = jestSuite("AppleFileSystemAndPreferencesTest") {

    it("userDirectoryAndBinaryPlistPreferencesPersistence") {

        val baseDir = newTempDir("apple_prefs")
        val suite = "com.nexustools.genericui.test.${NSUUID().UUIDString}"

        // Verify system directory lookup paths resolve cleanly without mutating user config.
        val appSupportDir = AppleUserDirectoryNativeImpl("UnitTestApp", "data", useCachesDirectory = false)
        expect(appSupportDir.directoryPath.contains("UnitTestApp/data")).toBe(true)
        val cachesDir = AppleUserDirectoryNativeImpl("UnitTestApp", "caches", useCachesDirectory = true)
        expect(cachesDir.directoryPath.contains("Caches")).toBe(true)
        val xdgDir = AppleUserDirectoryNativeImpl("UnitTestApp", "cfg", useXdgStyleConfigDirectory = true)
        expect(xdgDir.directoryPath.contains(".config/UnitTestApp/cfg")).toBe(true)
        appSupportDir.dispose()
        cachesDir.dispose()
        xdgDir.dispose()

        val userDir1 = AppleUserDirectoryNativeImpl(
            appName = "TestApp",
            subdirectory = "prefs",
            customBaseDirectoryPath = baseDir
        )
        expect(userDir1.ensureDirectoryExists()).toBe(true)
        expect(userDir1.writeBytes("sample.dat", byteArrayOf(1, 2, 3, 4))).toBe(true)
        expect(userDir1.readBytes("sample.dat")).toEqual(byteArrayOf(1, 2, 3, 4))
        expect(userDir1.fileSize("sample.dat")).toEqual(4L)
        expect(userDir1.listFiles().contains("sample.dat")).toBe(true)

        val specialEntries = linkedMapOf(
            "window:pos" to BinaryValue.ofString("100,200"),
            "window/pos" to BinaryValue.ofString("300,400"),
            "window_pos" to BinaryValue.ofString("500,600"),
            ".hidden" to BinaryValue.ofString("secret-dot"),
            "100%done" to BinaryValue.ofInt(100),
            "CON" to BinaryValue.ofString("reserved-win-name"),
            "~" to BinaryValue.ofString("tilde-value"),
            "" to BinaryValue.ofString("empty-key-value"),
            "café🎵" to BinaryValue.ofString("unicode-value")
        )

        val store1 = ApplePreferenceStoreNativeImpl(
            appName = "TestApp",
            userDirectory = userDir1,
            suiteName = suite
        )
        val changes = ArrayList<String?>()
        val listener = PreferenceChangeListener { _, key, _ -> changes.add(key) }
        store1.addChangeListener(listener)
        store1.writeValue("theme", BinaryValue.ofString("dark"))
        store1.writeValue("count", BinaryValue.ofInt(42))
        store1.writeValue("enabled", BinaryValue.ofBoolean(true))
        for ((key, value) in specialEntries) {
            store1.writeValue(key, value)
        }
        expect(store1.flush()).toBe(true)
        expect(changes.toList()).toEqual(listOf<String?>("theme", "count", "enabled") + specialEntries.keys)

        val themeBytes = userDir1.readBytes("theme.plist")
        val countBytes = userDir1.readBytes("count.plist")
        val enabledBytes = userDir1.readBytes("enabled.plist")
        expect(themeBytes).toBeNotNull(); if (themeBytes == null) throw AssertionError("Expected themeBytes to be non-null")
        expect(countBytes).toBeNotNull(); if (countBytes == null) throw AssertionError("Expected countBytes to be non-null")
        expect(enabledBytes).toBeNotNull(); if (enabledBytes == null) throw AssertionError("Expected enabledBytes to be non-null")
        expect(BinaryPlist.isBinaryPlist(themeBytes)).toBe(true)
        expect(BinaryPlist.isBinaryPlist(countBytes)).toBe(true)
        expect(BinaryPlist.isBinaryPlist(enabledBytes)).toBe(true)
        expect(BinaryPlist.decodeValueOrNull(themeBytes)).toBeNotNull()
        expect(BinaryPlist.decodeValueOrNull(countBytes)).toBeNotNull()
        expect(BinaryPlist.decodeValueOrNull(enabledBytes)).toBeNotNull()

        // Verify bijective special-key filenames on disk and absence of legacy key/manifest index files.
        expect(store1.fileNameForKey("window:pos")).toEqual("window%3Apos.plist")
        expect(store1.fileNameForKey("window/pos")).toEqual("window%2Fpos.plist")
        expect(store1.fileNameForKey("window_pos")).toEqual("window_pos.plist")
        expect(store1.fileNameForKey(".hidden")).toEqual("%2Ehidden.plist")
        expect(store1.fileNameForKey("100%done")).toEqual("100%25done.plist")
        expect(store1.fileNameForKey("CON")).toEqual("%43ON.plist")
        expect(store1.fileNameForKey("~")).toEqual("%7E.plist")
        expect(store1.fileNameForKey("")).toEqual("~.plist")
        expect(store1.fileNameForKey("café🎵")).toEqual("caf%C3%A9%F0%9F%8E%B5.plist")

        for (key in specialEntries.keys) {
            val encodedFileName = "${UserDirectory.encodePreferenceKeyToFileName(key)}.plist"
            expect(encodedFileName.startsWith(".")).toBe(false)
            expect(store1.fileNameForKey(key)).toEqual(encodedFileName)
            val specialBytes = userDir1.readBytes(encodedFileName)
            expect(specialBytes).toBeNotNull(); if (specialBytes == null) throw AssertionError("Expected specialBytes to be non-null")
            expect(BinaryPlist.isBinaryPlist(specialBytes)).toBe(true)
            expect(BinaryPlist.decodeValueOrNull(specialBytes)).toBeNotNull()
        }
        val filesAfterFlush = userDir1.listFiles()
        expect(filesAfterFlush.any { it.endsWith(".old") }).toBe(false)
        expect(filesAfterFlush.contains(".preference_keys")).toBe(false)
        expect(filesAfterFlush.contains(".user_dir_manifest")).toBe(false)
        expect(userDir1.exists(".preference_keys")).toBe(false)
        expect(userDir1.exists(".user_dir_manifest")).toBe(false)
        store1.dispose()
        userDir1.dispose()

        // Reopen with fresh UserDirectory & PreferenceStore backed by the per-key bplist00 files.
        val userDir2 = AppleUserDirectoryNativeImpl(
            appName = "TestApp",
            subdirectory = "prefs",
            customBaseDirectoryPath = baseDir
        )
        val store2 = ApplePreferenceStoreNativeImpl(
            appName = "TestApp",
            userDirectory = userDir2,
            suiteName = null
        )
        val expectedKeys = setOf("theme", "count", "enabled") + specialEntries.keys
        expect(store2.contains("theme")).toBe(true)
        expect(store2.keys()).toEqual(expectedKeys)
        expect(store2.readValue("theme")?.asString()).toEqual("dark")
        expect(store2.readValue("count")?.asInt()).toEqual(42)
        expect(store2.readValue("enabled")?.asBoolean()).toEqual(true)
        for ((key, expectedElem) in specialEntries) {
            expect(store2.contains(key)).toBe(true)
            expect(store2.readValue(key)).toEqual(expectedElem)
        }
        expect(userDir2.listFiles().contains(".preference_keys")).toBe(false)
        expect(userDir2.listFiles().contains(".user_dir_manifest")).toBe(false)
        expect(userDir2.exists(".preference_keys")).toBe(false)
        expect(userDir2.exists(".user_dir_manifest")).toBe(false)

        // Verify .plist.old corruption recovery (standard & encoded special-character keys)
        val validThemeBytes = userDir2.readBytes("theme.plist")!!
        expect(userDir2.writeBytes("theme.plist.old", validThemeBytes)).toBe(true)
        expect(userDir2.writeBytes("theme.plist", "{CORRUPT}".encodeToByteArray())).toBe(true)
        expect(store2.contains("theme")).toBe(true)
        expect(store2.readValue("theme")?.asString()).toEqual("dark")
        expect(userDir2.exists("theme.plist.old")).toBe(false)
        expect(BinaryPlist.decodeValueOrNull(userDir2.readBytes("theme.plist")!!)).toBeNotNull()

        for (corruptKey in listOf("window:pos", ".hidden", "", "café🎵")) {
            val fileName = "${UserDirectory.encodePreferenceKeyToFileName(corruptKey)}.plist"
            val backupName = "$fileName.old"
            val validBytes = userDir2.readBytes(fileName)!!
            expect(userDir2.writeBytes(backupName, validBytes)).toBe(true)
            expect(userDir2.writeBytes(fileName, "{CORRUPT}".encodeToByteArray())).toBe(true)
            expect(store2.contains(corruptKey)).toBe(true)
            expect(store2.readValue(corruptKey)).toEqual(specialEntries[corruptKey])
            expect(userDir2.exists(backupName)).toBe(false)
            expect(BinaryPlist.decodeValueOrNull(userDir2.readBytes(fileName)!!)).toBeNotNull()
        }

        // Verify orphaned .plist.old discovery without primary .plist (standard & encoded special key)
        expect(userDir2.writeBytes("orphan.plist.old", BinaryPlist.encodeValue(BinaryValue.ofString("recovered")))).toBe(true)
        expect(store2.keys().contains("orphan")).toBe(true)
        expect(store2.keys().any { it.endsWith(".old") }).toBe(false)
        expect(store2.contains("orphan")).toBe(true)
        expect(store2.readValue("orphan")?.asString()).toEqual("recovered")
        expect(userDir2.exists("orphan.plist.old")).toBe(false)
        expect(userDir2.exists("orphan.plist")).toBe(true)

        val specialOrphanKey = "orphan:special/key"
        val specialOrphanFile = "${UserDirectory.encodePreferenceKeyToFileName(specialOrphanKey)}.plist"
        val specialOrphanBackup = "$specialOrphanFile.old"
        expect(userDir2.writeBytes(specialOrphanBackup, BinaryPlist.encodeValue(BinaryValue.ofString("recovered-special")))).toBe(true)
        expect(store2.keys().contains(specialOrphanKey)).toBe(true)
        expect(store2.contains(specialOrphanKey)).toBe(true)
        expect(store2.readValue(specialOrphanKey)?.asString()).toEqual("recovered-special")
        expect(userDir2.exists(specialOrphanBackup)).toBe(false)
        expect(userDir2.exists(specialOrphanFile)).toBe(true)

        // Removing a special key must not clobber colliding sanitized neighbors ("window:pos" vs "window_pos", "~" vs "").
        store2.remove("window:pos")
        expect(store2.contains("window:pos")).toBe(false)
        expect(store2.readValue("window:pos")).toBeNull()
        expect(store2.readValue("window/pos")?.asString()).toEqual("300,400")
        expect(store2.readValue("window_pos")?.asString()).toEqual("500,600")

        store2.remove("~")
        expect(store2.contains("~")).toBe(false)
        expect(store2.readValue("~")).toBeNull()
        expect(store2.readValue("")?.asString()).toEqual("empty-key-value")

        store2.remove("count")
        expect(store2.readValue("count")).toBeNull()
        store2.clear()
        expect(store2.keys().isEmpty()).toBe(true)
        expect(userDir2.listFiles().any { it.endsWith(".plist") || it.endsWith(".plist.old") }).toBe(false)
        expect(userDir2.exists(".preference_keys")).toBe(false)
        expect(userDir2.exists(".user_dir_manifest")).toBe(false)
        store2.dispose()
        userDir2.dispose()
        NSFileManager.defaultManager.removeItemAtPath(baseDir, error = null)

    }


    it("legacyBundleMigrationHandlesHiddenDotfilesAndSpecialKeys") {

        val baseDir = newTempDir("apple_legacy_bundle")
        val userDir = AppleUserDirectoryNativeImpl(
            appName = "LegacyApp",
            subdirectory = "prefs",
            customBaseDirectoryPath = baseDir
        )
        try {
            expect(userDir.ensureDirectoryExists()).toBe(true)
            // Presence of a hidden dotfile (e.g., .DS_Store or .hidden.plist) must not block legacy bundle migration.
            expect(userDir.writeBytes(".hidden.plist", byteArrayOf(1, 2, 3))).toBe(true)
            val legacyBundle = BinaryValue.ofMap(
                mapOf(
                    "window:pos" to BinaryValue.ofString("10,20"),
                    ".hidden" to BinaryValue.ofString("migrated-dot"),
                    "café🎵" to BinaryValue.ofString("migrated-unicode")
                )
            )
            expect(userDir.writeBytes("preferences.plist", BinaryPlist.encodeValue(legacyBundle))).toBe(true)

            val store = ApplePreferenceStoreNativeImpl(
                appName = "LegacyApp",
                userDirectory = userDir,
                suiteName = null
            )
            expect(userDir.exists("preferences.plist")).toBe(false)
            expect(store.keys()).toEqual(setOf(".hidden", "café🎵", "window:pos"))
            expect(store.readValue("window:pos")?.asString()).toEqual("10,20")
            expect(store.readValue(".hidden")?.asString()).toEqual("migrated-dot")
            expect(store.readValue("café🎵")?.asString()).toEqual("migrated-unicode")
            expect(userDir.exists("window%3Apos.plist")).toBe(true)
            expect(userDir.exists("%2Ehidden.plist")).toBe(true)
            expect(userDir.exists("caf%C3%A9%F0%9F%8E%B5.plist")).toBe(true)
            expect(userDir.exists(".hidden.plist")).toBe(true)
            expect(userDir.exists(".preference_keys")).toBe(false)
            expect(userDir.exists(".user_dir_manifest")).toBe(false)
            store.remove(".hidden")
            expect(userDir.exists("%2Ehidden.plist")).toBe(false)
            expect(userDir.exists(".hidden.plist")).toBe(false)
            expect(store.keys()).toEqual(setOf("café🎵", "window:pos"))
            store.dispose()
        } finally {
            userDir.dispose()
            NSFileManager.defaultManager.removeItemAtPath(baseDir, error = null)
        }

    }


    it("resourceResolverResolvesActiveTableAndStreams") {

        val resolver = AppleResourceResolverNativeImpl()
        try {
            val strRes = ResourceID(9001, ResourceType.STRING, "apple_greeting")
            val rawRes = ResourceID(9002, ResourceType.RAW, "apple_raw_blob")
            Resources.activeTable.registerString(strRes, "Hello Apple")
            Resources.activeTable.registerRawBytes(rawRes, "BLOB-DATA".encodeToByteArray())

            expect(resolver.resolveString(strRes)).toEqual("Hello Apple")
            expect(resolver.resolveBytes(rawRes)?.decodeToString()).toEqual("BLOB-DATA")

            val readable = resolver.openReadable(rawRes)
            expect(readable).toBeNotNull(); if (readable == null) throw AssertionError("Expected readable to be non-null")
            expect(readable.readAll().await().toString(KNodeBufferEncoding.UTF8)).toEqual("BLOB-DATA")
            readable.close().await()
        } finally {
            resolver.dispose()
        }

    }
}
