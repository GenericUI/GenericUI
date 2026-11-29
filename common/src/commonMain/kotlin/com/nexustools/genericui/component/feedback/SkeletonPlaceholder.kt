package com.nexustools.genericui.component.feedback

import com.nexustools.genericui.core.AbstractContainer
import com.nexustools.genericui.core.NativeFactory
import com.nexustools.genericui.nativeimpl.layout.ContainerNativeImpl
import com.nexustools.genericui.style.css.CssLength

/**
 * Animated shimmer skeleton placeholder (`placeholder-glow` / `placeholder-wave`).
 */
class SkeletonPlaceholder(
    widthPx: Int = 160,
    heightPx: Int = 20
) : AbstractContainer() {
    init {
        htmlTag = "genericui:skeletonplaceholder"
        style.width = CssLength.px(widthPx)
        style.height = CssLength.px(heightPx)
    }

    protected override fun createNativeImpl(factory: NativeFactory): ContainerNativeImpl<*> =
        factory.createContainer("placeholder-glow", htmlTag)
}
