package com.nexustools.genericui.core

/**
 * Contract for components or surfaces that expose intrinsic content pixel dimensions.
 */
interface IntrinsicSizeProvider {
    val intrinsicWidth: Int
    val intrinsicHeight: Int
}
