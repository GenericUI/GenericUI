package com.nexustools.genericui.style.css

/**
 * Repetition count for CSS Grid `repeat(<count>, <tracks>)` (`Fixed`, `AutoFill`, or `AutoFit`).
 */
sealed interface CssGridRepeatCount {
    data class Fixed(val count: Int) : CssGridRepeatCount
    data object AutoFill : CssGridRepeatCount
    data object AutoFit : CssGridRepeatCount
}
