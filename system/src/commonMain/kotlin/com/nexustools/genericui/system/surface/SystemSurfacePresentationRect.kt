package com.nexustools.genericui.system.surface

/**
 * Resolved presentation geometry in container coordinates alongside clipped integer
 * destination bounds and matching source crop coordinates.
 */
data class SystemSurfacePresentationRect(
    val dstX: Double,
    val dstY: Double,
    val dstW: Double,
    val dstH: Double,
    val srcX: Int,
    val srcY: Int,
    val srcW: Int,
    val srcH: Int,
    val clippedDstX: Int,
    val clippedDstY: Int,
    val clippedDstW: Int,
    val clippedDstH: Int
)
