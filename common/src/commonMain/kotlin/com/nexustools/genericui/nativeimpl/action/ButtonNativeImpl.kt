package com.nexustools.genericui.nativeimpl.action

import com.nexustools.genericui.core.NativeImpl
import com.nexustools.genericui.nativeimpl.shell.ContextMenuNativeImpl
import com.nexustools.genericui.resources.ResourceID
import com.nexustools.genericui.resources.ResourceResolver

interface ButtonNativeImpl<out W> : NativeImpl<W> {
    fun setText(text: String)
    fun getText(): String
    fun setIcon(icon: String?)
    fun setIconResource(resId: ResourceID?) {
        setIcon(resId?.let { ResourceResolver.getUrl(it) })
    }
    fun setTintImageToTheme(tintToTheme: Boolean) {}
    fun getIcon(): String?
    fun isIconOnly(): Boolean = !getIcon().isNullOrBlank() && getText().isBlank()
    fun setPrimaryContextMenu(menuImpl: ContextMenuNativeImpl<*>?) {}
}
