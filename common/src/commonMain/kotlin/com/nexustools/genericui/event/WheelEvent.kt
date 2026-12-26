package com.nexustools.genericui.event

import kotlin.jvm.JvmOverloads

/**
 * Scroll wheel / trackpad pinch-zoom event with normalized pixel-delta conversion helpers.
 */
data class WheelEvent @JvmOverloads constructor(
    val x: Float,
    val y: Float,
    val deltaX: Float,
    val deltaY: Float,
    val deltaZ: Float = 0f,
    val shiftKey: Boolean = false,
    val ctrlKey: Boolean = false,
    val altKey: Boolean = false,
    val metaKey: Boolean = false,
    val deltaMode: DeltaMode = DeltaMode.PIXEL,
    val isPinchGesture: Boolean = false,
    val magnification: Float = 0f
) {
    /**
     * Unit of [deltaX], [deltaY], and [deltaZ] matching DOM `WheelEvent.deltaMode` (`0` = pixel, `1` = line, `2` = page).
     */
    enum class DeltaMode(val code: Int) {
        PIXEL(0),
        LINE(1),
        PAGE(2)
    }

    private var propagationStopped: Boolean = false
    private var defaultPrevented: Boolean = false

    val isPropagationStopped: Boolean
        get() = propagationStopped

    val isDefaultPrevented: Boolean
        get() = defaultPrevented

    val pixelDeltaX: Float
        get() = normalizedDeltaX()

    val pixelDeltaY: Float
        get() = normalizedDeltaY()

    val pixelDeltaZ: Float
        get() = normalizedDeltaZ()

    fun stopPropagation() {
        propagationStopped = true
    }

    fun preventDefault() {
        defaultPrevented = true
    }

    fun normalizedDeltaX(
        lineHeightPx: Float = DEFAULT_LINE_HEIGHT_PX,
        pageHeightPx: Float = DEFAULT_PAGE_HEIGHT_PX
    ): Float = normalizeDelta(deltaX, deltaMode, lineHeightPx, pageHeightPx)

    fun normalizedDeltaY(
        lineHeightPx: Float = DEFAULT_LINE_HEIGHT_PX,
        pageHeightPx: Float = DEFAULT_PAGE_HEIGHT_PX
    ): Float = normalizeDelta(deltaY, deltaMode, lineHeightPx, pageHeightPx)

    fun normalizedDeltaZ(
        lineHeightPx: Float = DEFAULT_LINE_HEIGHT_PX,
        pageHeightPx: Float = DEFAULT_PAGE_HEIGHT_PX
    ): Float = normalizeDelta(deltaZ, deltaMode, lineHeightPx, pageHeightPx)

    companion object {
        const val DEFAULT_LINE_HEIGHT_PX: Float = 16f
        const val DEFAULT_PAGE_HEIGHT_PX: Float = 480f

        fun fromDomDeltaMode(code: Int): DeltaMode = when (code) {
            DeltaMode.LINE.code -> DeltaMode.LINE
            DeltaMode.PAGE.code -> DeltaMode.PAGE
            else -> DeltaMode.PIXEL
        }

        fun normalizeDelta(
            rawDelta: Float,
            deltaMode: DeltaMode = DeltaMode.PIXEL,
            lineHeightPx: Float = DEFAULT_LINE_HEIGHT_PX,
            pageHeightPx: Float = DEFAULT_PAGE_HEIGHT_PX
        ): Float {
            if (!rawDelta.isFinite()) return 0f
            val scale = when (deltaMode) {
                DeltaMode.PIXEL -> 1f
                DeltaMode.LINE -> if (lineHeightPx.isFinite() && lineHeightPx > 0f) lineHeightPx else DEFAULT_LINE_HEIGHT_PX
                DeltaMode.PAGE -> if (pageHeightPx.isFinite() && pageHeightPx > 0f) pageHeightPx else DEFAULT_PAGE_HEIGHT_PX
            }
            return rawDelta * scale
        }
    }
}
