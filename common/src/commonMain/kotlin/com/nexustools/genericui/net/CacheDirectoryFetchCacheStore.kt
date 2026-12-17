@file:OptIn(kotlin.concurrent.atomics.ExperimentalAtomicApi::class)

package com.nexustools.genericui.net

import com.nexustools.genericui.exception.GenericUiException
import com.nexustools.genericui.util.CacheDirectory
import com.nexustools.knode.KNode
import com.nexustools.knode.api.KNodeFsFileHandle
import com.nexustools.knode.buffer.KNodeBuffer
import com.nexustools.knode.buffer.KNodeBufferEncoding
import com.nexustools.knode.fetchcache.FetchCacheEntry
import com.nexustools.knode.fetchcache.FetchCacheWriteTransaction
import com.nexustools.knode.fetchcache.SynchronousFetchCacheStore
import com.nexustools.knode.io.KNodeReadable
import com.nexustools.knode.modules.crypto.KNodeCrypto
import com.nexustools.knode.modules.stream.KNodeStream
import com.nexustools.knode.nulllogger.NullLogger
import com.nexustools.knode.runtime.KNodeModuleId
import com.nexustools.knode.runtime.KNodeModuleRegistry
import com.nexustools.knode.runtime.KNodePlatformLock
import kotlin.concurrent.atomics.AtomicLong
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * [SynchronousFetchCacheStore] backed by a GenericUI [CacheDirectory], providing
 * cross-platform persistent storage across Android (`context.cacheDir`), Apple
 * (`Library/Caches`), Windows (`%LOCALAPPDATA%`), Linux (`XDG_CACHE_HOME`), Swing,
 * and fallback in-memory stores.
 */
class CacheDirectoryFetchCacheStore(
    val cacheDirectory: CacheDirectory,
    private val logger: NullLogger = NullLogger("genericui:httpcache")
) : SynchronousFetchCacheStore {

    private val lock = KNodePlatformLock()
    private val indexLoadMutex = Mutex()
    private val txSeq = AtomicLong(0L)
    private var indexLoaded: Boolean = false
    private var indexLoading: Boolean = false
    private val indexedEntries = LinkedHashMap<Pair<String, String>, FetchCacheEntry>()
    private val indexedByPrimary = HashMap<String, LinkedHashMap<String, FetchCacheEntry>>()
    private val deletedWhileLoading = HashSet<Pair<String, String>>()

    private fun putIndexedLocked(entry: FetchCacheEntry) {
        val key = entry.primaryKey to entry.variantKey
        indexedEntries[key] = entry
        val byVariant = indexedByPrimary.getOrPut(entry.primaryKey) { LinkedHashMap() }
        byVariant[entry.variantKey] = entry
    }

    private fun removeIndexedLocked(primaryKey: String, variantKey: String) {
        indexedEntries.remove(primaryKey to variantKey)
        val byVariant = indexedByPrimary[primaryKey]
        if (byVariant != null) {
            byVariant.remove(variantKey)
            if (byVariant.isEmpty()) {
                indexedByPrimary.remove(primaryKey)
            }
        }
    }

    private suspend fun ensureIndexLoadedAsync() {
        if (lock.withLock { indexLoaded }) return
        indexLoadMutex.withLock {
            val alreadyLoaded = lock.withLock {
                if (indexLoaded) {
                    true
                } else {
                    indexLoading = true
                    deletedWhileLoading.clear()
                    false
                }
            }
            if (alreadyLoaded) return@withLock
            try {
                val names = lock.withLock { cacheDirectory.listFiles() }
                val bodyNames = HashSet<String>(names.size)
                for (name in names) {
                    if (name.endsWith(BODY_SUFFIX)) {
                        bodyNames.add(name)
                    }
                }
                val loaded = ArrayList<FetchCacheEntry>()
                for (name in names) {
                    if (!name.startsWith(ENTRY_PREFIX) || !name.endsWith(META_SUFFIX)) continue
                    val bName = bodyFileNameFromMetaName(name)
                    if (bName !in bodyNames) {
                        logger.warn("Cache body missing for '$name'; removing orphaned metadata")
                        cacheDirectory.delete(name)
                        continue
                    }
                    val entry = readMetaByNamesAsync(name, bName, verifyExists = false)
                    if (entry != null) {
                        loaded.add(entry)
                    }
                }
                lock.withLock {
                    if (!indexLoaded) {
                        for (entry in loaded) {
                            val key = entry.primaryKey to entry.variantKey
                            if (key !in indexedEntries && key !in deletedWhileLoading) {
                                putIndexedLocked(entry)
                            }
                        }
                        deletedWhileLoading.clear()
                        indexLoaded = true
                    }
                }
            } finally {
                lock.withLock {
                    indexLoading = false
                    deletedWhileLoading.clear()
                }
            }
        }
    }

    private fun canUseKNodeFs(): Boolean =
        cacheDirectory.nativeImpl.usesFileSystemBasePath && KNodeModuleRegistry.isRegistered(KNodeModuleId.FS)

    private fun sha256Hex(value: String): String =
        KNodeCrypto.createHash("sha256")
            .update(value, KNodeBufferEncoding.UTF8)
            .digest(KNodeBufferEncoding.HEX)

    private fun primaryPrefix(primaryHash: String): String = "v1_${primaryHash}_"

    private fun metaFileName(primaryHash: String, variantHash: String): String =
        "v1_${primaryHash}_${variantHash}$META_SUFFIX"

    private fun bodyFileName(primaryHash: String, variantHash: String): String =
        "v1_${primaryHash}_${variantHash}$BODY_SUFFIX"

    private fun bodyFileNameFromMetaName(metaName: String): String =
        metaName.removeSuffix(META_SUFFIX) + BODY_SUFFIX

    override suspend fun readMeta(primaryKey: String, variantKey: String): FetchCacheEntry? {
        val (loaded, cached) = lock.withLock { indexLoaded to indexedEntries[primaryKey to variantKey] }
        if (cached != null || loaded) return cached
        val pHash = sha256Hex(primaryKey)
        val vHash = sha256Hex(variantKey)
        return readMetaByNamesAsync(metaFileName(pHash, vHash), bodyFileName(pHash, vHash))
    }

    override suspend fun openBody(primaryKey: String, variantKey: String): KNodeReadable? {
        val pHash = sha256Hex(primaryKey)
        val vHash = sha256Hex(variantKey)
        val bName = bodyFileName(pHash, vHash)
        if (!cacheDirectory.exists(bName)) {
            lock.withLock { removeIndexedLocked(primaryKey, variantKey) }
            return null
        }
        if (canUseKNodeFs() || !cacheDirectory.nativeImpl.usesFileSystemBasePath) {
            return cacheDirectory.openReadable(bName)
        }
        val bytes = lock.withLock { cacheDirectory.readBytes(bName) } ?: return null
        return KNodeStream.readableFromBytes(bytes)
    }

    override suspend fun beginWrite(primaryKey: String, variantKey: String): FetchCacheWriteTransaction {
        val pHash = sha256Hex(primaryKey)
        val vHash = sha256Hex(variantKey)
        val nonce = txSeq.fetchAndAdd(1L) + 1L
        val mName = metaFileName(pHash, vHash)
        val bName = bodyFileName(pHash, vHash)
        val bTmp = "v1_${pHash}_${vHash}.$nonce.body.tmp"
        val mTmp = "v1_${pHash}_${vHash}.$nonce.meta.tmp"
        cacheDirectory.ensureExists()

        val streamWithKNodeFs = canUseKNodeFs()
        return object : FetchCacheWriteTransaction {
            private var fsHandle: KNodeFsFileHandle? = null
            private val bufferedChunks = mutableListOf<KNodeBuffer>()
            private var writtenBytes = 0L
            private var finalized = false

            override suspend fun writeBody(chunk: KNodeBuffer) {
                if (finalized) {
                    throw GenericUiException("Cannot write to finalized CacheDirectoryFetchCacheStore transaction")
                }
                if (chunk.length == 0) return
                if (streamWithKNodeFs) {
                    try {
                        val h = fsHandle ?: KNode.fs.open(cacheDirectory.resolvePath(bTmp), "w").await().also { fsHandle = it }
                        var offset = 0
                        while (offset < chunk.length) {
                            val n = h.write(chunk, offset, chunk.length - offset, writtenBytes).await()
                            if (n <= 0) {
                                throw GenericUiException("Short write to cache body temp file '$bTmp'")
                            }
                            offset += n
                            writtenBytes += n.toLong()
                        }
                    } catch (err: Throwable) {
                        cleanupTempFiles()
                        throw err
                    }
                } else {
                    bufferedChunks.add(chunk)
                    writtenBytes += chunk.length.toLong()
                }
            }

            override suspend fun commit(entry: FetchCacheEntry) {
                if (finalized) {
                    throw GenericUiException("CacheDirectoryFetchCacheStore transaction already finalized")
                }
                finalized = true
                try {
                    val committed = entry.copy(bodySizeBytes = writtenBytes)
                    val encodedMeta = EntryMetaJsonCodec.encode(committed)
                    if (streamWithKNodeFs) {
                        val h = fsHandle
                        if (h != null) {
                            fsHandle = null
                            h.close().await()
                        } else {
                            cacheDirectory.write(bTmp, KNodeBuffer.EMPTY, append = false)
                        }
                        cacheDirectory.writeTextAsync(mTmp, encodedMeta, append = false)
                        KNode.fs.rename(cacheDirectory.resolvePath(bTmp), cacheDirectory.resolvePath(bName)).await()
                        KNode.fs.rename(cacheDirectory.resolvePath(mTmp), cacheDirectory.resolvePath(mName)).await()
                    } else {
                        val fullBuffer = if (bufferedChunks.isEmpty()) {
                            KNodeBuffer.EMPTY
                        } else {
                            KNodeBuffer.concat(bufferedChunks)
                        }
                        bufferedChunks.clear()
                        if (!cacheDirectory.nativeImpl.usesFileSystemBasePath) {
                            cacheDirectory.write(bName, fullBuffer, append = false)
                            cacheDirectory.writeTextAsync(mName, encodedMeta, append = false)
                        } else {
                            lock.withLock {
                                cacheDirectory.writeBytes(bName, fullBuffer.toByteArray())
                                cacheDirectory.writeText(mName, encodedMeta)
                            }
                        }
                    }
                    lock.withLock {
                        putIndexedLocked(committed)
                        deletedWhileLoading.remove(committed.primaryKey to committed.variantKey)
                    }
                } catch (err: Throwable) {
                    cleanupTempFiles()
                    throw err
                }
            }

            override suspend fun abort() {
                if (finalized) return
                finalized = true
                cleanupTempFiles()
            }

            private suspend fun cleanupTempFiles() {
                bufferedChunks.clear()
                val h = fsHandle
                if (h != null) {
                    fsHandle = null
                    try {
                        h.close().await()
                    } catch (closeErr: Throwable) {
                        logger.warn("Failed closing cache temp handle '$bTmp': ${closeErr.message}")
                    }
                }
                cacheDirectory.delete(bTmp)
                cacheDirectory.delete(mTmp)
            }
        }
    }

    override suspend fun updateMeta(entry: FetchCacheEntry) {
        val pHash = sha256Hex(entry.primaryKey)
        val vHash = sha256Hex(entry.variantKey)
        val mName = metaFileName(pHash, vHash)
        val bName = bodyFileName(pHash, vHash)
        if (!cacheDirectory.exists(mName) || !cacheDirectory.exists(bName)) {
            lock.withLock { removeIndexedLocked(entry.primaryKey, entry.variantKey) }
            return
        }
        val encoded = EntryMetaJsonCodec.encode(entry)
        if (canUseKNodeFs()) {
            val nonce = txSeq.fetchAndAdd(1L) + 1L
            val mTmp = "v1_${pHash}_${vHash}.$nonce.meta.tmp"
            try {
                cacheDirectory.writeTextAsync(mTmp, encoded, append = false)
                KNode.fs.rename(cacheDirectory.resolvePath(mTmp), cacheDirectory.resolvePath(mName)).await()
            } catch (err: Throwable) {
                cacheDirectory.delete(mTmp)
                throw err
            }
        } else if (!cacheDirectory.nativeImpl.usesFileSystemBasePath) {
            cacheDirectory.writeTextAsync(mName, encoded, append = false)
        } else {
            lock.withLock {
                cacheDirectory.writeText(mName, encoded)
            }
        }
        lock.withLock {
            putIndexedLocked(entry)
            deletedWhileLoading.remove(entry.primaryKey to entry.variantKey)
        }
    }

    override suspend fun delete(primaryKey: String, variantKey: String) {
        val pHash = sha256Hex(primaryKey)
        val vHash = sha256Hex(variantKey)
        lock.withLock {
            cacheDirectory.delete(metaFileName(pHash, vHash))
            cacheDirectory.delete(bodyFileName(pHash, vHash))
            removeIndexedLocked(primaryKey, variantKey)
            if (indexLoading) {
                deletedWhileLoading.add(primaryKey to variantKey)
            }
        }
    }

    override suspend fun listMeta(primaryKey: String?): List<FetchCacheEntry> {
        if (primaryKey == null) {
            ensureIndexLoadedAsync()
            return lock.withLock { indexedEntries.values.toList() }
        }
        val indexed = lock.withLock {
            if (indexLoaded) indexedByPrimary[primaryKey]?.values?.toList().orEmpty() else null
        }
        if (indexed != null) return indexed
        val prefix = primaryPrefix(sha256Hex(primaryKey))
        val names = lock.withLock { cacheDirectory.listFiles() }
        val out = ArrayList<FetchCacheEntry>()
        for (name in names) {
            if (!name.startsWith(prefix) || !name.endsWith(META_SUFFIX)) continue
            val entry = readMetaByNamesAsync(name, bodyFileNameFromMetaName(name))
            if (entry != null) {
                out.add(entry)
            }
        }
        return out
    }

    override suspend fun clear() {
        indexLoadMutex.withLock {
            lock.withLock {
                cacheDirectory.clear()
                indexedEntries.clear()
                indexedByPrimary.clear()
                deletedWhileLoading.clear()
                indexLoaded = true
            }
        }
    }

    override fun listMetaSync(primaryKey: String): List<FetchCacheEntry> = lock.withLock {
        if (indexLoaded) {
            return@withLock indexedByPrimary[primaryKey]?.values?.toList().orEmpty()
        }
        val prefix = primaryPrefix(sha256Hex(primaryKey))
        val out = ArrayList<FetchCacheEntry>()
        for (name in cacheDirectory.listFiles()) {
            if (!name.startsWith(prefix) || !name.endsWith(META_SUFFIX)) continue
            val entry = readMetaByNamesSync(name, bodyFileNameFromMetaName(name))
            if (entry != null) {
                out.add(entry)
            }
        }
        out
    }

    override fun readMetaSync(primaryKey: String, variantKey: String): FetchCacheEntry? = lock.withLock {
        val cached = indexedEntries[primaryKey to variantKey]
        if (cached != null || indexLoaded) return@withLock cached
        val pHash = sha256Hex(primaryKey)
        val vHash = sha256Hex(variantKey)
        readMetaByNamesSync(metaFileName(pHash, vHash), bodyFileName(pHash, vHash))
    }

    override fun readBodySync(primaryKey: String, variantKey: String): ByteArray? = lock.withLock {
        val pHash = sha256Hex(primaryKey)
        val vHash = sha256Hex(variantKey)
        val bName = bodyFileName(pHash, vHash)
        if (!cacheDirectory.exists(bName)) {
            removeIndexedLocked(primaryKey, variantKey)
            return@withLock null
        }
        cacheDirectory.readBytes(bName)
    }

    private suspend fun readMetaByNamesAsync(mName: String, bName: String, verifyExists: Boolean = true): FetchCacheEntry? {
        if (verifyExists && !cacheDirectory.exists(mName)) return null
        val text = if (canUseKNodeFs() || !cacheDirectory.nativeImpl.usesFileSystemBasePath) {
            cacheDirectory.readTextAsync(mName)
        } else {
            lock.withLock { cacheDirectory.readText(mName) }
        } ?: return null

        if (verifyExists && !cacheDirectory.exists(bName)) {
            logger.warn("Cache body missing for '$mName'; removing orphaned metadata")
            cacheDirectory.delete(mName)
            return null
        }
        return try {
            EntryMetaJsonCodec.decode(text)
        } catch (err: CorruptCacheMetaException) {
            logger.warn("Corrupt cache metadata at '$mName': ${err.message}; evicting entry")
            cacheDirectory.delete(mName)
            cacheDirectory.delete(bName)
            null
        }
    }

    private fun readMetaByNamesSync(mName: String, bName: String): FetchCacheEntry? {
        if (!cacheDirectory.exists(mName)) return null
        val text = cacheDirectory.readText(mName) ?: return null
        if (!cacheDirectory.exists(bName)) {
            logger.warn("Cache body missing for '$mName'; removing orphaned metadata")
            cacheDirectory.delete(mName)
            return null
        }
        return try {
            EntryMetaJsonCodec.decode(text)
        } catch (err: CorruptCacheMetaException) {
            logger.warn("Corrupt cache metadata at '$mName': ${err.message}; evicting entry")
            cacheDirectory.delete(mName)
            cacheDirectory.delete(bName)
            null
        }
    }

    private class CorruptCacheMetaException(message: String) : IllegalArgumentException(message)

    private object EntryMetaJsonCodec {
        fun encode(entry: FetchCacheEntry): String {
            val sb = StringBuilder(256)
            sb.append('{')
            appendField(sb, "primaryKey", entry.primaryKey, first = true)
            appendField(sb, "variantKey", entry.variantKey)
            appendField(sb, "method", entry.method)
            appendField(sb, "url", entry.url)
            appendField(sb, "finalUrl", entry.finalUrl)
            appendBoolField(sb, "redirected", entry.redirected)
            appendLongField(sb, "status", entry.status.toLong())
            appendField(sb, "statusText", entry.statusText)
            appendMapField(sb, "headers", entry.headers)
            appendMapField(sb, "varyHeaders", entry.varyHeaders)
            appendLongField(sb, "requestSentAtMs", entry.requestSentAtMs)
            appendLongField(sb, "responseReceivedAtMs", entry.responseReceivedAtMs)
            appendLongField(sb, "storedAtMs", entry.storedAtMs)
            appendLongField(sb, "lastAccessedAtMs", entry.lastAccessedAtMs)
            appendLongField(sb, "bodySizeBytes", entry.bodySizeBytes)
            sb.append('}')
            return sb.toString()
        }

        fun decode(json: String): FetchCacheEntry {
            val parser = JsonReader(json)
            val obj = parser.readObject()
            parser.expectEnd()

            return FetchCacheEntry(
                primaryKey = reqString(obj, "primaryKey"),
                variantKey = reqString(obj, "variantKey"),
                method = reqString(obj, "method"),
                url = reqString(obj, "url"),
                finalUrl = (obj["finalUrl"] as? String) ?: reqString(obj, "url"),
                redirected = (obj["redirected"] as? Boolean) ?: false,
                status = reqLong(obj, "status").toInt(),
                statusText = reqString(obj, "statusText"),
                headers = reqStringMap(obj, "headers"),
                varyHeaders = reqStringMap(obj, "varyHeaders"),
                requestSentAtMs = reqLong(obj, "requestSentAtMs"),
                responseReceivedAtMs = reqLong(obj, "responseReceivedAtMs"),
                storedAtMs = reqLong(obj, "storedAtMs"),
                lastAccessedAtMs = reqLong(obj, "lastAccessedAtMs"),
                bodySizeBytes = reqLong(obj, "bodySizeBytes")
            )
        }

        private fun reqString(obj: Map<String, Any?>, key: String): String {
            val v = obj[key]
            if (v !is String) {
                throw CorruptCacheMetaException("missing or invalid string field '$key'")
            }
            return v
        }

        private fun reqLong(obj: Map<String, Any?>, key: String): Long {
            val v = obj[key]
            if (v !is Long) {
                throw CorruptCacheMetaException("missing or invalid integer field '$key'")
            }
            return v
        }

        private fun reqStringMap(obj: Map<String, Any?>, key: String): Map<String, String> {
            val raw = obj[key]
            if (raw !is Map<*, *>) {
                throw CorruptCacheMetaException("missing or invalid map field '$key'")
            }
            val out = LinkedHashMap<String, String>(raw.size)
            for ((k, v) in raw) {
                if (k !is String || v !is String) {
                    throw CorruptCacheMetaException("non-string entry in '$key'")
                }
                out[k] = v
            }
            return out
        }

        private fun appendField(sb: StringBuilder, name: String, value: String, first: Boolean = false) {
            if (!first) sb.append(',')
            appendQuoted(sb, name)
            sb.append(':')
            appendQuoted(sb, value)
        }

        private fun appendLongField(sb: StringBuilder, name: String, value: Long) {
            sb.append(',')
            appendQuoted(sb, name)
            sb.append(':')
            sb.append(value)
        }

        private fun appendBoolField(sb: StringBuilder, name: String, value: Boolean) {
            sb.append(',')
            appendQuoted(sb, name)
            sb.append(':')
            sb.append(if (value) "true" else "false")
        }

        private fun appendMapField(sb: StringBuilder, name: String, map: Map<String, String>) {
            sb.append(',')
            appendQuoted(sb, name)
            sb.append(":{")
            var firstEntry = true
            for ((k, v) in map) {
                if (!firstEntry) sb.append(',')
                firstEntry = false
                appendQuoted(sb, k)
                sb.append(':')
                appendQuoted(sb, v)
            }
            sb.append('}')
        }

        private fun appendQuoted(sb: StringBuilder, text: String) {
            sb.append('"')
            for (ch in text) {
                when (ch) {
                    '"' -> sb.append("\\\"")
                    '\\' -> sb.append("\\\\")
                    '\b' -> sb.append("\\b")
                    '\u000C' -> sb.append("\\f")
                    '\n' -> sb.append("\\n")
                    '\r' -> sb.append("\\r")
                    '\t' -> sb.append("\\t")
                    else -> {
                        val code = ch.code
                        if (code < 0x20) {
                            sb.append("\\u")
                            sb.append(code.toString(16).padStart(4, '0'))
                        } else {
                            sb.append(ch)
                        }
                    }
                }
            }
            sb.append('"')
        }

        private class JsonReader(private val input: String) {
            private var pos = 0

            fun readObject(): Map<String, Any?> {
                skipWhitespace()
                expect('{')
                val map = LinkedHashMap<String, Any?>()
                skipWhitespace()
                if (peek() == '}') {
                    pos++
                    return map
                }
                while (true) {
                    skipWhitespace()
                    val key = readString()
                    skipWhitespace()
                    expect(':')
                    skipWhitespace()
                    val value = readValue()
                    map[key] = value
                    skipWhitespace()
                    when (peek()) {
                        ',' -> pos++
                        '}' -> {
                            pos++
                            return map
                        }
                        else -> fail("Expected ',' or '}' in JSON object at position $pos")
                    }
                }
            }

            fun expectEnd() {
                skipWhitespace()
                if (pos != input.length) {
                    fail("Trailing characters at position $pos")
                }
            }

            private fun readValue(): Any? {
                skipWhitespace()
                return when (val ch = peek()) {
                    '"' -> readString()
                    '{' -> readObject()
                    't' -> readLiteral("true", true)
                    'f' -> readLiteral("false", false)
                    'n' -> readLiteral("null", null)
                    '-', in '0'..'9' -> readLong()
                    else -> fail("Unexpected JSON token '$ch' at position $pos")
                }
            }

            private fun readString(): String {
                expect('"')
                val sb = StringBuilder()
                while (pos < input.length) {
                    val ch = input[pos++]
                    if (ch == '"') return sb.toString()
                    if (ch == '\\') {
                        if (pos >= input.length) fail("Unterminated escape in JSON string")
                        when (val esc = input[pos++]) {
                            '"' -> sb.append('"')
                            '\\' -> sb.append('\\')
                            '/' -> sb.append('/')
                            'b' -> sb.append('\b')
                            'f' -> sb.append('\u000C')
                            'n' -> sb.append('\n')
                            'r' -> sb.append('\r')
                            't' -> sb.append('\t')
                            'u' -> {
                                if (pos + 4 > input.length) fail("Incomplete unicode escape at position $pos")
                                val hex = input.substring(pos, pos + 4)
                                pos += 4
                                val code = hex.toIntOrNull(16)
                                    ?: fail("Invalid unicode escape '\\u$hex'")
                                sb.append(code.toChar())
                            }
                            else -> fail("Invalid JSON escape '\\$esc'")
                        }
                    } else {
                        sb.append(ch)
                    }
                }
                fail("Unterminated JSON string")
            }

            private fun readLong(): Long {
                val start = pos
                if (input[pos] == '-') pos++
                if (pos >= input.length || input[pos] !in '0'..'9') {
                    fail("Invalid number at position $start")
                }
                while (pos < input.length && input[pos] in '0'..'9') {
                    pos++
                }
                val token = input.substring(start, pos)
                return token.toLongOrNull() ?: fail("Invalid integer '$token'")
            }

            private fun <T> readLiteral(expected: String, result: T): T {
                if (!input.startsWith(expected, pos)) {
                    fail("Expected '$expected' at position $pos")
                }
                pos += expected.length
                return result
            }

            private fun skipWhitespace() {
                while (pos < input.length && input[pos].isWhitespace()) {
                    pos++
                }
            }

            private fun peek(): Char {
                if (pos >= input.length) fail("Unexpected end of JSON at position $pos")
                return input[pos]
            }

            private fun expect(expected: Char) {
                val actual = peek()
                if (actual != expected) {
                    fail("Expected '$expected' but got '$actual' at position $pos")
                }
                pos++
            }

            private fun fail(message: String): Nothing {
                throw CorruptCacheMetaException(message)
            }
        }
    }

    companion object {
        private const val ENTRY_PREFIX: String = "v1_"
        private const val META_SUFFIX: String = ".meta.json"
        private const val BODY_SUFFIX: String = ".body"
    }
}
