package com.nexustools.genericui.plugin

/**
 * Application-wide default HTTP cache configuration (`genericui { httpCache { ... } }`).
 *
 * When enabled (default `true`), generated application entrypoints invoke
 * `GenericUiHttpClient.configure(HttpCacheConfig(...))` prior to launching the first fragment.
 */
open class GenericUiHttpCacheConfig {
    var enabled: Boolean = true
    var subdirectory: String = DEFAULT_SUBDIRECTORY
    var maxTotalBytes: Long = DEFAULT_MAX_TOTAL_BYTES
    var maxEntryBytes: Long = DEFAULT_MAX_ENTRY_BYTES
    var maxEntries: Int = DEFAULT_MAX_ENTRIES
    var heuristicFreshnessPercent: Int = DEFAULT_HEURISTIC_FRESHNESS_PERCENT
    var maxHeuristicFreshnessSeconds: Long = DEFAULT_MAX_HEURISTIC_FRESHNESS_SECONDS
    var staleWhileRevalidate: Boolean = true
    var staleIfError: Boolean = true
    val defaultHeaders: MutableMap<String, String> = LinkedHashMap()

    fun header(name: String, value: String) {
        val trimmed = name.trim()
        if (trimmed.isNotEmpty()) {
            defaultHeaders[trimmed] = value
        }
    }

    fun renderConfigureStatement(): String {
        val headersExpr = if (defaultHeaders.isEmpty()) {
            "emptyMap()"
        } else {
            defaultHeaders.entries.joinToString(
                separator = ", ",
                prefix = "mapOf(",
                postfix = ")"
            ) { (k, v) ->
                "${quoteKotlin(k)} to ${quoteKotlin(v)}"
            }
        }
        return "com.nexustools.genericui.net.GenericUiHttpClient.configure(" +
            "com.nexustools.genericui.net.HttpCacheConfig(" +
            "enabled = $enabled, " +
            "subdirectory = ${quoteKotlin(subdirectory)}, " +
            "maxTotalBytes = ${maxTotalBytes}L, " +
            "maxEntryBytes = ${maxEntryBytes}L, " +
            "maxEntries = $maxEntries, " +
            "heuristicFreshnessPercent = $heuristicFreshnessPercent, " +
            "maxHeuristicFreshnessSeconds = ${maxHeuristicFreshnessSeconds}L, " +
            "staleWhileRevalidate = $staleWhileRevalidate, " +
            "staleIfError = $staleIfError, " +
            "defaultHeaders = $headersExpr" +
            "))"
    }

    fun toOptionsMap(): Map<String, String> = linkedMapOf(
        OPTION_ENABLED to enabled.toString(),
        OPTION_SUBDIRECTORY to subdirectory,
        OPTION_MAX_TOTAL_BYTES to maxTotalBytes.toString(),
        OPTION_MAX_ENTRY_BYTES to maxEntryBytes.toString(),
        OPTION_MAX_ENTRIES to maxEntries.toString(),
        OPTION_HEURISTIC_FRESHNESS_PERCENT to heuristicFreshnessPercent.toString(),
        OPTION_MAX_HEURISTIC_FRESHNESS_SECONDS to maxHeuristicFreshnessSeconds.toString(),
        OPTION_STALE_WHILE_REVALIDATE to staleWhileRevalidate.toString(),
        OPTION_STALE_IF_ERROR to staleIfError.toString(),
        OPTION_CONFIGURE_STATEMENT to renderConfigureStatement()
    )

    private fun quoteKotlin(value: String): String {
        val escaped = value
            .replace("\\", "\\\\")
            .replace("\"", "\\\"")
            .replace("\n", "\\n")
            .replace("\r", "\\r")
            .replace("$", "\\$")
        return "\"$escaped\""
    }

    companion object {
        const val DEFAULT_SUBDIRECTORY: String = "http"
        const val DEFAULT_MAX_TOTAL_BYTES: Long = 64L * 1024L * 1024L
        const val DEFAULT_MAX_ENTRY_BYTES: Long = 8L * 1024L * 1024L
        const val DEFAULT_MAX_ENTRIES: Int = 2048
        const val DEFAULT_HEURISTIC_FRESHNESS_PERCENT: Int = 10
        const val DEFAULT_MAX_HEURISTIC_FRESHNESS_SECONDS: Long = 604_800L

        const val OPTION_ENABLED: String = "httpCache.enabled"
        const val OPTION_SUBDIRECTORY: String = "httpCache.subdirectory"
        const val OPTION_MAX_TOTAL_BYTES: String = "httpCache.maxTotalBytes"
        const val OPTION_MAX_ENTRY_BYTES: String = "httpCache.maxEntryBytes"
        const val OPTION_MAX_ENTRIES: String = "httpCache.maxEntries"
        const val OPTION_HEURISTIC_FRESHNESS_PERCENT: String = "httpCache.heuristicFreshnessPercent"
        const val OPTION_MAX_HEURISTIC_FRESHNESS_SECONDS: String = "httpCache.maxHeuristicFreshnessSeconds"
        const val OPTION_STALE_WHILE_REVALIDATE: String = "httpCache.staleWhileRevalidate"
        const val OPTION_STALE_IF_ERROR: String = "httpCache.staleIfError"
        const val OPTION_CONFIGURE_STATEMENT: String = "genericui.httpCacheConfigureStatement"
    }
}
