package com.nexustools.genericui.component.shell

import com.nexustools.genericui.core.AbstractComponent
import com.nexustools.genericui.core.AbstractContainer
import com.nexustools.genericui.core.NativeFactory
import com.nexustools.genericui.core.NativeImpl
import com.nexustools.genericui.event.KeyShortcut
import com.nexustools.genericui.nativeimpl.shell.MenuNativeImpl
import com.nexustools.genericui.resources.ResourceID
import com.nexustools.genericui.resources.ResourceResolver

class Menu(
    label: String = "",
    icon: String? = null,
    iconRes: ResourceID? = null
) : AbstractContainer("nav-item") {
    init {
        htmlTag = "genericui:menu"
    }

    private var labelState: String = label
    private var iconState: String? = icon
    private var isSyncingIcon: Boolean = false
    var iconRes: ResourceID? = iconRes
        set(value) {
            field = value
            if (isSyncingIcon) return
            if (value != null) {
                iconState = null
            }
            typedNative<MenuNativeImpl<*>>()?.setIcon(iconState ?: value?.let { ResourceResolver.getUrl(it) })
            notifyMenuMutated()
        }
    internal var onMenuMutated: (() -> Unit)? = null

    internal fun notifyMenuMutated() {
        onMenuMutated?.invoke()
        (parent as? Menu)?.notifyMenuMutated()
    }

    protected override fun createNativeImpl(factory: NativeFactory): MenuNativeImpl<*> =
        factory.createMenu()

    protected override fun onAttachNative(impl: NativeImpl<*>) {
        super.onAttachNative(impl)
        val menuImpl = impl as? MenuNativeImpl<*> ?: return
        menuImpl.setLabel(labelState)
        menuImpl.setIcon(iconState ?: iconRes?.let { ResourceResolver.getUrl(it) })
    }

    fun setLabel(label: String) {
        labelState = label
        typedNative<MenuNativeImpl<*>>()?.setLabel(label)
        notifyMenuMutated()
    }

    fun getLabel(): String = typedNative<MenuNativeImpl<*>>()?.getLabel() ?: labelState

    fun setIcon(icon: String?) {
        if (iconRes != null) {
            isSyncingIcon = true
            try {
                iconRes = null
            } finally {
                isSyncingIcon = false
            }
        }
        iconState = icon
        typedNative<MenuNativeImpl<*>>()?.setIcon(icon)
        notifyMenuMutated()
    }

    fun setIconResource(resId: ResourceID) {
        iconRes = resId
    }

    fun getIcon(): String? =
        typedNative<MenuNativeImpl<*>>()?.getIcon()
            ?: iconState
            ?: iconRes?.let { ResourceResolver.getUrl(it) }

    override var isVisible: Boolean
        get() = super.isVisible
        set(value) {
            val changed = super.isVisible != value
            super.isVisible = value
            if (changed) {
                notifyMenuMutated()
            }
        }

    override var isEnabled: Boolean
        get() = super.isEnabled
        set(value) {
            val changed = super.isEnabled != value
            super.isEnabled = value
            if (changed) {
                notifyMenuMutated()
            }
        }

    override fun addChild(child: AbstractComponent, index: Int) {
        super.addChild(child, index)
        notifyMenuMutated()
    }

    override fun removeChild(child: AbstractComponent): Boolean {
        val removed = super.removeChild(child)
        if (removed) {
            notifyMenuMutated()
        }
        return removed
    }

    override fun removeChildPreservingNativePeer(child: AbstractComponent): Boolean {
        val removed = super.removeChildPreservingNativePeer(child)
        if (removed) {
            notifyMenuMutated()
        }
        return removed
    }

    override fun clearChildren() {
        super.clearChildren()
        notifyMenuMutated()
    }

    override fun clearChildrenPreservingNativePeers() {
        super.clearChildrenPreservingNativePeers()
        notifyMenuMutated()
    }

    fun addItem(item: MenuItem): Menu {
        addChild(item)
        return this
    }

    fun addItem(item: AbstractComponent): Menu {
        addChild(item)
        return this
    }

    fun addItem(
        label: String,
        icon: String? = null,
        shortcut: KeyShortcut? = null,
        onClick: (() -> Unit)? = null
    ): MenuItem {
        val item = MenuItem(label = label, icon = icon, shortcut = shortcut, onClick = onClick)
        addChild(item)
        return item
    }

    fun addSubmenu(submenu: Menu): Menu {
        addChild(submenu)
        return this
    }

    fun addSeparator(): Menu {
        addChild(MenuSeparator())
        return this
    }
}
