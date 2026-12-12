package com.nexustools.genericui.resources

import com.nexustools.genericui.core.Disposable
import com.nexustools.genericui.style.color.RgbaColor
import com.nexustools.knode.io.KNodeReadable
import com.nexustools.knode.modules.stream.KNodeStream

/**
 * Platform-native resource resolver contract implemented by GenericUI backends to resolve
 * compiled [ResourceID] handles into native URLs, async readable streams, byte arrays, strings,
 * colors, and dimensions.
 */
interface ResourceResolverNativeImpl : Disposable {
    fun resolveUrl(resId: ResourceID): String
    fun resolveBytes(resId: ResourceID): ByteArray?
    fun resolveString(resId: ResourceID): String?
    fun resolveColor(resId: ResourceID): RgbaColor?
    fun resolveDimenPx(resId: ResourceID): Float?

    /**
     * Asynchronously opens a [KNodeReadable] stream for [resId] without blocking the UI thread.
     */
    suspend fun openResourceStream(resId: ResourceID): KNodeReadable? =
        resolveBytes(resId)?.let { KNodeStream.readableFromBytes(it) }

    /**
     * Asynchronously opens a [KNodeReadable] stream for [resId] without blocking the UI thread.
     */
    suspend fun openReadable(resId: ResourceID): KNodeReadable? {
        require(resId.type.isReadable) {
            "Resource type ${resId.type} is not Readable-compatible: $resId"
        }
        return openResourceStream(resId)
    }
}
