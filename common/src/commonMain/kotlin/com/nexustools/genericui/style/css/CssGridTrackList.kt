package com.nexustools.genericui.style.css

/**
 * Strongly-typed CSS Grid track list (`grid-template-columns`, `grid-template-rows`,
 * `grid-auto-columns`, `grid-auto-rows`).
 */
data class CssGridTrackList(
    val tracks: List<CssGridTrackSize> = emptyList(),
    val isNone: Boolean = false
) : CssValue {

    companion object {
        val NONE = CssGridTrackList(emptyList(), isNone = true)

        fun of(vararg tracks: CssGridTrackSize): CssGridTrackList =
            if (tracks.isEmpty()) NONE else CssGridTrackList(tracks.toList(), isNone = false)

        fun parse(raw: String?): CssGridTrackList? {
            val cleaned = raw?.replace("!important", "", ignoreCase = true)?.trim()
                ?.takeIf { it.isNotEmpty() } ?: return null
            if (cleaned.equals("none", ignoreCase = true)) return NONE
            val tokens = CssGridTrackSize.tokenizeTracks(cleaned)
            val parsed = tokens.mapNotNull { CssGridTrackSize.parse(it) }
            if (parsed.isEmpty()) return null
            return CssGridTrackList(parsed, isNone = false)
        }
    }
}
