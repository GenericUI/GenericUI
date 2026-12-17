package com.nexustools.genericui.system.style

import com.nexustools.genericui.style.css.ComputedStyle
import com.nexustools.genericui.threading.PlatformReentrantLock
import com.nexustools.genericui.threading.withLock
import kotlin.concurrent.Volatile

/**
 * Blink-style `MatchedPropertiesCache` caching resolved [ComputedStyle] instances across
 * identical component selector signatures (`tagName`, `id`, `classes`, `pseudoStateMask`,
 * `themeOrdinal`, `viewportWidthBucket`, and `epoch`).
 */
object BlinkMatchedPropertiesCache {
    private const val MAX_ENTRIES = 2048
    private val cacheLock: PlatformReentrantLock = PlatformReentrantLock()
    private val cache = linkedMapOf<String, ComputedStyle>()

    @Volatile
    var epoch: Long = 1L
        private set

    @Volatile
    var hitCount: Long = 0L
        private set

    @Volatile
    var missCount: Long = 0L
        private set

    val size: Int
        get() = cacheLock.withLock { cache.size }

    fun buildKey(
        sheetId: Int,
        tagName: String,
        id: String?,
        classes: Set<String>,
        pseudoStateMask: Int,
        themeOrdinal: Int,
        viewportWidthBucket: Int,
        ancestorSignature: String = ""
    ): String = buildString(96) {
        append(epoch).append('|')
        append(sheetId).append('|')
        append(tagName).append('|')
        append(id ?: "").append('|')
        append(pseudoStateMask).append('|')
        append(themeOrdinal).append('|')
        append(viewportWidthBucket).append('|')
        for (cls in classes) {
            append(cls).append(',')
        }
        if (ancestorSignature.isNotEmpty()) {
            append('|').append(ancestorSignature)
        }
    }

    fun get(key: String): ComputedStyle? = cacheLock.withLock {
        val found = cache[key]
        if (found != null) {
            hitCount++
        } else {
            missCount++
        }
        found
    }

    fun put(key: String, style: ComputedStyle) {
        cacheLock.withLock {
            if (cache.size >= MAX_ENTRIES) {
                val firstKey = cache.keys.firstOrNull()
                if (firstKey != null) {
                    cache.remove(firstKey)
                }
            }
            cache[key] = style
        }
    }

    fun invalidateAll() {
        cacheLock.withLock {
            epoch++
            hitCount = 0L
            missCount = 0L
            cache.clear()
        }
    }
}
