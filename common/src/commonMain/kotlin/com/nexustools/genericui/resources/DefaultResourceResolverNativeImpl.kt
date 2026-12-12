package com.nexustools.genericui.resources

import com.nexustools.genericui.res.Resources
import com.nexustools.genericui.style.color.RgbaColor
import com.nexustools.knode.io.KNodeReadable
import com.nexustools.knode.modules.stream.KNodeStream

/**
 * Default cross-platform [ResourceResolverNativeImpl] resolving metadata, URLs, scalar values,
 * and asynchronous [KNodeReadable] streams from [Resources.activeTable] and subclasses.
 */
open class DefaultResourceResolverNativeImpl : ResourceResolverNativeImpl {

    override var isDisposed: Boolean = false
        protected set

    override fun resolveUrl(resId: ResourceID): String =
        Resources.activeTable.getUrl(resId)

    override fun resolveBytes(resId: ResourceID): ByteArray? = null

    override fun resolveString(resId: ResourceID): String? =
        Resources.activeTable.getStringOrNull(resId)

    override fun resolveColor(resId: ResourceID): RgbaColor? =
        Resources.activeTable.getColorOrNull(resId)

    override fun resolveDimenPx(resId: ResourceID): Float? =
        Resources.activeTable.getDimenOrNull(resId)

    override suspend fun openResourceStream(resId: ResourceID): KNodeReadable? {
        require(resId.type.isReadable) {
            "Resource type ${resId.type} is not Readable-compatible: $resId"
        }
        val rawBytes = resolveBytes(resId)
        if (rawBytes != null) {
            return KNodeStream.readableFromBytes(rawBytes)
        }
        return null
    }

    override fun dispose() {
        isDisposed = true
    }
}
