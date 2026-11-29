package com.nexustools.genericui.component.surface

import com.nexustools.genericui.core.AbstractContainer
import com.nexustools.genericui.core.NativeFactory
import com.nexustools.genericui.enums.bootstrap.BootstrapType
import com.nexustools.genericui.nativeimpl.layout.ContainerNativeImpl

/**
 * Item inside a [ListGroup] (`<li class="list-group-item">`).
 */
open class ListGroupItem(
    override var id: String? = null,
    var isActive: Boolean = false,
    tagName: String = "genericui:listgroupitem",
    type: BootstrapType = BootstrapType.NONE
) : AbstractContainer() {
    init {
        htmlTag = tagName
        if (type != BootstrapType.NONE) {
            bootstrap.type = type
        }
    }

    protected override fun createNativeImpl(factory: NativeFactory): ContainerNativeImpl<*> =
        factory.createContainer(if (isActive) "list-group-item active" else "list-group-item", htmlTag)
}
