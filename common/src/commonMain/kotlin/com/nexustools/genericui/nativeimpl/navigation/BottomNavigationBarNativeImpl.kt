package com.nexustools.genericui.nativeimpl.navigation

import com.nexustools.genericui.core.NativeImpl
import com.nexustools.genericui.resources.ResourceID
import com.nexustools.genericui.resources.ResourceResolver

data class BottomNavItem(
    val id: String,
    val label: String,
    val icon: String? = null,
    val iconRes: ResourceID? = null
)

interface BottomNavigationBarNativeImpl<out W> : NativeImpl<W> {
    fun setItems(items: List<Triple<String, String, String?>>)
    fun setItemIconResource(itemId: String, resId: ResourceID?) {}
    fun setItemsWithResources(items: List<BottomNavItem>) {
        setItems(items.map { Triple(it.id, it.label, it.icon ?: it.iconRes?.let { resId -> ResourceResolver.getUrl(resId) }) })
        for (item in items) {
            if (item.iconRes != null) {
                setItemIconResource(item.id, item.iconRes)
            }
        }
    }
    fun setSelectedItemId(itemId: String)
    fun getSelectedItemId(): String?
    fun setOnItemSelected(listener: ((String) -> Unit)?)
}
