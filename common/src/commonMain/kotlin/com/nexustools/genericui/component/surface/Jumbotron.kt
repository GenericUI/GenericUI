package com.nexustools.genericui.component.surface

import com.nexustools.genericui.core.AbstractContainer
import com.nexustools.genericui.core.NativeFactory
import com.nexustools.genericui.enums.bootstrap.BootstrapType
import com.nexustools.genericui.nativeimpl.layout.ContainerNativeImpl

/**
 * Hero callout container (`jumbotron` / `p-5 mb-4 bg-body-tertiary rounded-3`).
 */
class Jumbotron(
    type: BootstrapType = BootstrapType.NONE
) : AbstractContainer() {
    init {
        htmlTag = "genericui:jumbotron"
        if (type != BootstrapType.NONE) {
            bootstrap.type = type
        }
    }

    protected override fun createNativeImpl(factory: NativeFactory): ContainerNativeImpl<*> =
        factory.createContainer("jumbotron p-5 mb-4 rounded-3", htmlTag)
}
