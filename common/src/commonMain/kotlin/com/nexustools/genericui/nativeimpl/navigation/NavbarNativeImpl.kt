package com.nexustools.genericui.nativeimpl.navigation

import com.nexustools.genericui.core.AbstractContainerNativeImpl
import com.nexustools.genericui.resources.ResourceID
import com.nexustools.genericui.resources.ResourceResolver

interface NavbarNativeImpl<out W> : AbstractContainerNativeImpl<W> {
    fun setBrandTitle(title: String)
    fun getBrandTitle(): String

    fun setBrandIcon(icon: String?) {}
    fun setBrandIconResource(resId: ResourceID?) {
        setBrandIcon(resId?.let { ResourceResolver.getUrl(it) })
    }
    fun getBrandIcon(): String? = null

    fun setShowBrand(show: Boolean?) {}
    fun getShowBrand(): Boolean? = null

    fun isBrandVisible(): Boolean = getShowBrand() ?: true
}
