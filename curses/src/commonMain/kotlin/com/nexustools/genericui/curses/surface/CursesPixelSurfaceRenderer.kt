package com.nexustools.genericui.curses.surface

import com.nexustools.genericui.curses.terminal.CursesScreenBuffer
import com.nexustools.genericui.enums.ui.ObjectFit
import com.nexustools.genericui.geometry.Rect
import com.nexustools.genericui.system.surface.SystemInteractiveSurfaceSpec

/**
 * Graphics-only sub-pixel terminal surface renderer.
 *
 * Computes presentation geometry via [SystemInteractiveSurfaceSpec.computePresentationRect],
 * quantizes RGBA/BGRA buffers with the selected [CursesPixelSurfaceEncoder], and invokes any
 * generic post-surface render hook ([onPostSurfaceRender]) after surface rasterization.
 */
object CursesPixelSurfaceRenderer {

    private val encoders: Map<CursesPixelSurfaceMode, CursesPixelSurfaceEncoder> = mapOf(
        CursesPixelSurfaceMode.HALF_BLOCK to HalfBlockPixelSurfaceEncoder(),
        CursesPixelSurfaceMode.QUADRANT to QuadrantPixelSurfaceEncoder(),
        CursesPixelSurfaceMode.SEXTANT to SextantPixelSurfaceEncoder(),
        CursesPixelSurfaceMode.BRAILLE to BraillePixelSurfaceEncoder(),
        CursesPixelSurfaceMode.ASCII_COLOR to AsciiColorPixelSurfaceEncoder()
    )

    fun encoderFor(mode: CursesPixelSurfaceMode): CursesPixelSurfaceEncoder =
        encoders[mode] ?: encoders.getValue(CursesPixelSurfaceMode.SEXTANT)

    fun renderRgba(
        buffer: CursesScreenBuffer,
        x: Int,
        y: Int,
        w: Int,
        h: Int,
        rgbaBytes: ByteArray,
        srcWidth: Int,
        srcHeight: Int,
        mode: CursesPixelSurfaceMode = CursesPixelSurfaceMode.SEXTANT,
        fitMode: ObjectFit = ObjectFit.CONTAIN,
        aspectRatio: Float? = null,
        paintBlackBackdrop: Boolean = true,
        onPostSurfaceRender: ((buffer: CursesScreenBuffer, bounds: Rect) -> Unit)? = null
    ): Boolean {
        if (w <= 0 || h <= 0 || srcWidth <= 0 || srcHeight <= 0 || rgbaBytes.isEmpty()) {
            return false
        }
        return renderAligned(
            buffer = buffer,
            x = x,
            y = y,
            w = w,
            h = h,
            pixels = rgbaBytes,
            srcWidth = srcWidth,
            srcHeight = srcHeight,
            isBgra = false,
            rowStrideBytes = srcWidth * 4,
            mode = mode,
            fitMode = fitMode,
            aspectRatio = aspectRatio ?: (srcWidth.toFloat() / srcHeight.toFloat()),
            paintBlackBackdrop = paintBlackBackdrop,
            onPostSurfaceRender = onPostSurfaceRender
        )
    }

    fun renderBgra(
        buffer: CursesScreenBuffer,
        x: Int,
        y: Int,
        w: Int,
        h: Int,
        bgraBytes: ByteArray,
        srcWidth: Int,
        srcHeight: Int,
        rowStrideBytes: Int = srcWidth * 4,
        mode: CursesPixelSurfaceMode = CursesPixelSurfaceMode.SEXTANT,
        fitMode: ObjectFit = ObjectFit.CONTAIN,
        aspectRatio: Float? = null,
        paintBlackBackdrop: Boolean = true,
        onPostSurfaceRender: ((buffer: CursesScreenBuffer, bounds: Rect) -> Unit)? = null
    ): Boolean {
        if (w <= 0 || h <= 0 || srcWidth <= 0 || srcHeight <= 0 || bgraBytes.isEmpty()) {
            return false
        }
        return renderAligned(
            buffer = buffer,
            x = x,
            y = y,
            w = w,
            h = h,
            pixels = bgraBytes,
            srcWidth = srcWidth,
            srcHeight = srcHeight,
            isBgra = true,
            rowStrideBytes = SystemInteractiveSurfaceSpec.resolveBgraRowStrideBytes(srcWidth, srcHeight, rowStrideBytes),
            mode = mode,
            fitMode = fitMode,
            aspectRatio = aspectRatio ?: (srcWidth.toFloat() / srcHeight.toFloat()),
            paintBlackBackdrop = paintBlackBackdrop,
            onPostSurfaceRender = onPostSurfaceRender
        )
    }

    fun renderSpec(
        buffer: CursesScreenBuffer,
        x: Int,
        y: Int,
        w: Int,
        h: Int,
        spec: SystemInteractiveSurfaceSpec,
        mode: CursesPixelSurfaceMode = CursesPixelSurfaceMode.SEXTANT,
        onPostSurfaceRender: ((buffer: CursesScreenBuffer, bounds: Rect) -> Unit)? = null
    ): Boolean {
        if (w <= 0 || h <= 0) return false
        val srcW = spec.surfaceWidth().coerceAtLeast(0)
        val srcH = spec.surfaceHeight().coerceAtLeast(0)
        if (srcW <= 0 || srcH <= 0) return false

        spec.dispatchBeforePresentFrame(spec.swapCount(), null)

        val rgba = spec.captureRgba?.invoke()
        val bgra = if (rgba == null) spec.captureBgra?.invoke() else null
        val pixels = rgba ?: bgra ?: return false
        if (pixels.isEmpty()) return false
        val isBgra = rgba == null

        val rect = SystemInteractiveSurfaceSpec.computePresentationRect(
            containerW = w.toDouble(),
            containerH = h.toDouble(),
            srcW = srcW,
            srcH = srcH,
            spec = spec
        )
        if (spec.shouldPaintBlackBackdrop()) {
            val resolvedBg = spec.resolveBackdropColor()
            val bgRgb = if (resolvedBg != null) {
                ((resolvedBg.r and 0xFF) shl 16) or ((resolvedBg.g and 0xFF) shl 8) or (resolvedBg.b and 0xFF)
            } else {
                0x000000
            }
            buffer.fillRect(x, y, w, h, " ", 0xFFFFFF, bgRgb)
        }
        if (rect.clippedDstW > 0 && rect.clippedDstH > 0) {
            val stride = if (isBgra) {
                SystemInteractiveSurfaceSpec.resolveBgraRowStrideBytes(srcW, srcH, pixels.size)
            } else {
                srcW * 4
            }
            encoderFor(mode).encode(
                buffer = buffer,
                dstX = x + rect.clippedDstX,
                dstY = y + rect.clippedDstY,
                dstW = rect.clippedDstW,
                dstH = rect.clippedDstH,
                pixels = pixels,
                srcWidth = srcW,
                srcHeight = srcH,
                srcX = rect.srcX,
                srcY = rect.srcY,
                srcW = rect.srcW,
                srcH = rect.srcH,
                isBgra = isBgra,
                rowStrideBytes = stride
            )
        }
        onPostSurfaceRender?.invoke(buffer, Rect(x, y, w, h))
        return true
    }

    private fun renderAligned(
        buffer: CursesScreenBuffer,
        x: Int,
        y: Int,
        w: Int,
        h: Int,
        pixels: ByteArray,
        srcWidth: Int,
        srcHeight: Int,
        isBgra: Boolean,
        rowStrideBytes: Int,
        mode: CursesPixelSurfaceMode,
        fitMode: ObjectFit,
        aspectRatio: Float,
        paintBlackBackdrop: Boolean,
        onPostSurfaceRender: ((buffer: CursesScreenBuffer, bounds: Rect) -> Unit)?
    ): Boolean {
        val rect = SystemInteractiveSurfaceSpec.computePresentationRect(
            containerW = w.toDouble(),
            containerH = h.toDouble(),
            srcW = srcWidth,
            srcH = srcHeight,
            aspectRatio = aspectRatio,
            fitMode = fitMode
        )
        if (paintBlackBackdrop) {
            buffer.fillRect(x, y, w, h, " ", 0xFFFFFF, 0x000000)
        }
        if (rect.clippedDstW > 0 && rect.clippedDstH > 0) {
            encoderFor(mode).encode(
                buffer = buffer,
                dstX = x + rect.clippedDstX,
                dstY = y + rect.clippedDstY,
                dstW = rect.clippedDstW,
                dstH = rect.clippedDstH,
                pixels = pixels,
                srcWidth = srcWidth,
                srcHeight = srcHeight,
                srcX = rect.srcX,
                srcY = rect.srcY,
                srcW = rect.srcW,
                srcH = rect.srcH,
                isBgra = isBgra,
                rowStrideBytes = rowStrideBytes
            )
        }
        onPostSurfaceRender?.invoke(buffer, Rect(x, y, w, h))
        return true
    }
}
