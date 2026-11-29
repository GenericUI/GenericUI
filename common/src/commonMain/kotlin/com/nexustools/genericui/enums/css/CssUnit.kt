package com.nexustools.genericui.enums.css

/**
 * Standard CSS measurement units and sizing keywords (`px`, `dp`, `sp`, `%`, `fr`, `deg`, `ms`, etc.).
 */
enum class CssUnit(
    val symbol: String,
    val category: UnitCategory
) {
    // Lengths
    PX("px", UnitCategory.LENGTH),
    DP("dp", UnitCategory.LENGTH),
    SP("sp", UnitCategory.LENGTH),
    PT("pt", UnitCategory.LENGTH),
    EM("em", UnitCategory.LENGTH),
    REM("rem", UnitCategory.LENGTH),
    VW("vw", UnitCategory.LENGTH),
    VH("vh", UnitCategory.LENGTH),
    VMIN("vmin", UnitCategory.LENGTH),
    VMAX("vmax", UnitCategory.LENGTH),
    SVW("svw", UnitCategory.LENGTH),
    SVH("svh", UnitCategory.LENGTH),
    DVW("dvw", UnitCategory.LENGTH),
    DVH("dvh", UnitCategory.LENGTH),
    LVW("lvw", UnitCategory.LENGTH),
    LVH("lvh", UnitCategory.LENGTH),
    CH("ch", UnitCategory.LENGTH),
    EX("ex", UnitCategory.LENGTH),
    CM("cm", UnitCategory.LENGTH),
    MM("mm", UnitCategory.LENGTH),
    IN("in", UnitCategory.LENGTH),
    PC("pc", UnitCategory.LENGTH),
    Q("q", UnitCategory.LENGTH),

    // Percentage
    PERCENT("%", UnitCategory.PERCENTAGE),

    // Grid flex fraction
    FR("fr", UnitCategory.FLEX_FRACTION),

    // Angles
    DEG("deg", UnitCategory.ANGLE),
    RAD("rad", UnitCategory.ANGLE),
    TURN("turn", UnitCategory.ANGLE),
    GRAD("grad", UnitCategory.ANGLE),

    // Time
    MS("ms", UnitCategory.TIME),
    S("s", UnitCategory.TIME),

    // Unitless
    NUMBER("", UnitCategory.UNITLESS),

    // Keywords
    AUTO("auto", UnitCategory.KEYWORD),
    NONE("none", UnitCategory.KEYWORD),
    NORMAL("normal", UnitCategory.KEYWORD),
    MIN_CONTENT("min-content", UnitCategory.KEYWORD),
    MAX_CONTENT("max-content", UnitCategory.KEYWORD),
    FIT_CONTENT("fit-content", UnitCategory.KEYWORD);

    companion object {
        private val BY_SYMBOL: Map<String, CssUnit> =
            entries.filter { it.symbol.isNotEmpty() }.associateBy { it.symbol }

        /**
         * Resolves a CSS unit suffix or keyword token (case-insensitive) to a [CssUnit].
         */
        fun fromCss(raw: String?): CssUnit? {
            val cleaned = raw?.trim()?.lowercase()?.takeIf { it.isNotEmpty() } ?: return null
            return BY_SYMBOL[cleaned]
        }
    }
}
