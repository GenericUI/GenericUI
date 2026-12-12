package com.nexustools.genericui.net

import com.nexustools.genericui.exception.GenericUiException

/**
 * Configuration for [GenericUiHttpClient]'s persistent RFC 9111 HTTP response cache
 * backed by `knode:extensions:fetchcache` and [com.nexustools.genericui.util.CacheDirectory].
 */
data class HttpCacheConfig(
    val enabled: Boolean = true,
    val subdirectory: String = DEFAULT_SUBDIRECTORY,
    val maxTotalBytes: Long = DEFAULT_MAX_TOTAL_BYTES,
    val maxEntryBytes: Long = DEFAULT_MAX_ENTRY_BYTES,
    val maxEntries: Int = DEFAULT_MAX_ENTRIES,
    val heuristicFreshnessPercent: Int = DEFAULT_HEURISTIC_FRESHNESS_PERCENT,
    val maxHeuristicFreshnessSeconds: Long = DEFAULT_MAX_HEURISTIC_FRESHNESS_SECONDS,
    val staleWhileRevalidate: Boolean = true,
    val staleIfError: Boolean = true,
    val defaultHeaders: Map<String, String> = emptyMap()
) {
    init {
        if (maxTotalBytes < 0L) {
            throw GenericUiException("HttpCacheConfig.maxTotalBytes must be >= 0, got $maxTotalBytes")
        }
        if (maxEntryBytes < 0L) {
            throw GenericUiException("HttpCacheConfig.maxEntryBytes must be >= 0, got $maxEntryBytes")
        }
        if (maxEntries < 0) {
            throw GenericUiException("HttpCacheConfig.maxEntries must be >= 0, got $maxEntries")
        }
        if (heuristicFreshnessPercent !in 0..100) {
            throw GenericUiException(
                "HttpCacheConfig.heuristicFreshnessPercent must be in 0..100, got $heuristicFreshnessPercent"
            )
        }
        if (maxHeuristicFreshnessSeconds < 0L) {
            throw GenericUiException(
                "HttpCacheConfig.maxHeuristicFreshnessSeconds must be >= 0, got $maxHeuristicFreshnessSeconds"
            )
        }
    }

    companion object {
        const val DEFAULT_SUBDIRECTORY: String = "http"
        const val DEFAULT_MAX_TOTAL_BYTES: Long = 256L * 1024L * 1024L
        const val DEFAULT_MAX_ENTRY_BYTES: Long = 32L * 1024L * 1024L
        const val DEFAULT_MAX_ENTRIES: Int = 10_000
        const val DEFAULT_HEURISTIC_FRESHNESS_PERCENT: Int = 10
        const val DEFAULT_MAX_HEURISTIC_FRESHNESS_SECONDS: Long = 604_800L
    }
}
