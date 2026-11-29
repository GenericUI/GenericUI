package com.nexustools.genericui.window

import com.nexustools.genericui.enums.window.WindowState
import com.nexustools.genericui.geometry.Rect
import com.nexustools.knode.codecs.BinaryValue
import kotlin.math.max
import kotlin.math.min

/**
 * Serializable snapshot of main-window geometry and presentation state persisted in `PreferenceStore`.
 */
data class MainWindowSavedState(
    val x: Int? = null,
    val y: Int? = null,
    val width: Int = 0,
    val height: Int = 0,
    val fullscreen: Boolean = false,
    val windowState: WindowState = WindowState.NORMAL
) {
    val hasValidSize: Boolean
        get() = width > 0 && height > 0

    val hasPosition: Boolean
        get() = x != null && y != null

    fun toBounds(): Rect? {
        if (!hasValidSize) return null
        val posX = x ?: return null
        val posY = y ?: return null
        return Rect(posX, posY, width, height)
    }

    fun toBinaryValue(): BinaryValue {
        val entries = linkedMapOf<String, BinaryValue>(
            FIELD_WIDTH to BinaryValue.ofInt(width),
            FIELD_HEIGHT to BinaryValue.ofInt(height),
            FIELD_FULLSCREEN to BinaryValue.ofBoolean(fullscreen),
            FIELD_WINDOW_STATE to BinaryValue.ofString(windowState.name)
        )
        if (x != null && y != null) {
            entries[FIELD_X] = BinaryValue.ofInt(x)
            entries[FIELD_Y] = BinaryValue.ofInt(y)
        }
        return BinaryValue.ofMap(entries)
    }

    companion object {
        const val PREF_KEY: String = "genericui.main_window_state"

        private const val FIELD_X = "x"
        private const val FIELD_Y = "y"
        private const val FIELD_WIDTH = "width"
        private const val FIELD_HEIGHT = "height"
        private const val FIELD_FULLSCREEN = "fullscreen"
        private const val FIELD_WINDOW_STATE = "windowState"
        private const val MIN_VISIBLE_OVERLAP_PX = 48

        fun fromBinaryValue(value: BinaryValue?): MainWindowSavedState? {
            if (value == null || (!value.isMap && !value.isObject)) {
                return null
            }
            val hasKnownField = value[FIELD_WIDTH] != null ||
                value[FIELD_HEIGHT] != null ||
                value[FIELD_FULLSCREEN] != null ||
                value[FIELD_WINDOW_STATE] != null ||
                value[FIELD_X] != null ||
                value[FIELD_Y] != null
            if (!hasKnownField) {
                return null
            }
            val width = (value[FIELD_WIDTH]?.asInt(0) ?: 0).coerceAtLeast(0)
            val height = (value[FIELD_HEIGHT]?.asInt(0) ?: 0).coerceAtLeast(0)
            val validSize = width > 0 && height > 0
            val xElem = value[FIELD_X]
            val yElem = value[FIELD_Y]
            val x = if (validSize && xElem != null && !xElem.isNull) xElem.asInt() else null
            val y = if (validSize && yElem != null && !yElem.isNull) yElem.asInt() else null
            val fullscreen = value[FIELD_FULLSCREEN]?.asBoolean(false) ?: false
            val stateName = value[FIELD_WINDOW_STATE]?.asString()
            val parsedState = WindowState.entries.firstOrNull { it.name == stateName } ?: WindowState.NORMAL
            val normalizedState = when (parsedState) {
                WindowState.FULLSCREEN,
                WindowState.MINIMIZED -> WindowState.NORMAL
                WindowState.NORMAL,
                WindowState.MAXIMIZED -> parsedState
            }
            return MainWindowSavedState(
                x = if (x != null && y != null) x else null,
                y = if (x != null && y != null) y else null,
                width = if (validSize) width else 0,
                height = if (validSize) height else 0,
                fullscreen = fullscreen,
                windowState = normalizedState
            )
        }

        /**
         * Returns `true` when [windowRect] overlaps [monitorBounds] by at least `48px` on each axis
         * (or the full smaller dimension when smaller than `48px`).
         */
        fun intersectsVisibleArea(windowRect: Rect, monitorBounds: Rect): Boolean {
            if (windowRect.width <= 0 || windowRect.height <= 0 ||
                monitorBounds.width <= 0 || monitorBounds.height <= 0
            ) {
                return false
            }
            val overlapW = min(windowRect.right, monitorBounds.right) - max(windowRect.x, monitorBounds.x)
            val overlapH = min(windowRect.bottom, monitorBounds.bottom) - max(windowRect.y, monitorBounds.y)
            if (overlapW <= 0 || overlapH <= 0) {
                return false
            }
            val minReqW = min(MIN_VISIBLE_OVERLAP_PX, min(windowRect.width, monitorBounds.width))
            val minReqH = min(MIN_VISIBLE_OVERLAP_PX, min(windowRect.height, monitorBounds.height))
            return overlapW >= minReqW && overlapH >= minReqH
        }
    }
}
