package com.nexustools.genericui.style.css

/**
 * Strongly-typed CSS `grid-template-areas` matrix (`null` entries represent empty `.` cells).
 */
data class CssGridTemplateAreas(
    val rows: List<List<String?>> = emptyList(),
    val isNone: Boolean = false
) : CssValue {

    companion object {
        val NONE = CssGridTemplateAreas(emptyList(), isNone = true)

        private val ROW_QUOTE_REGEX = Regex("""["']([^"']+)["']""")
        private val DOTS_ONLY_REGEX = Regex("""^\.+$""")

        fun parse(raw: String?): CssGridTemplateAreas? {
            val cleaned = raw?.replace("!important", "", ignoreCase = true)?.trim()
                ?.takeIf { it.isNotEmpty() } ?: return null
            if (cleaned.equals("none", ignoreCase = true)) return NONE
            val rows = mutableListOf<List<String?>>()
            for (match in ROW_QUOTE_REGEX.findAll(cleaned)) {
                val rowStr = match.groupValues[1].trim()
                if (rowStr.isEmpty()) continue
                val cells = rowStr.split(Regex("\\s+")).filter { it.isNotEmpty() }.map { cell ->
                    if (DOTS_ONLY_REGEX.matches(cell)) null else cell
                }
                if (cells.isNotEmpty()) rows.add(cells)
            }
            if (rows.isEmpty()) return null
            return CssGridTemplateAreas(rows, isNone = false)
        }
    }
}
