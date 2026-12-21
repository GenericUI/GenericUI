package com.nexustools.genericui.component.shell

import com.nexustools.genericui.core.AbstractComponent
import com.nexustools.genericui.core.AbstractContainer
import com.nexustools.genericui.core.NativeFactory
import com.nexustools.genericui.nativeimpl.shell.MenuBarNativeImpl

class MenuBar : AbstractContainer("navbar-nav") {
    init {
        htmlTag = "genericui:menubar"
    }

    internal var onMenuMutated: (() -> Unit)? = null

    internal fun notifyMenuMutated() {
        onMenuMutated?.invoke()
    }

    protected override fun createNativeImpl(factory: NativeFactory): MenuBarNativeImpl<*> =
        factory.createMenuBar()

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

    fun addMenu(menu: Menu): MenuBar {
        addChild(menu)
        return this
    }

    fun populateCompactContextMenu(
        target: ContextMenu,
        options: MenuFlattenOptions = MenuFlattenOptions()
    ): ContextMenu {
        target.clearChildren()
        for (child in children) {
            when (child) {
                is Menu -> child.appendFlattenedTo(target, options)
                is MenuItem -> {
                    createFlattenedProxyMenuItemOrNull(child, options)?.let { target.addItem(it) }
                }
                is MenuSeparator -> {
                    if (child.isVisible && target.children.isNotEmpty() && target.children.last() !is MenuSeparator) {
                        target.addSeparator()
                    }
                }
            }
        }
        while (target.children.lastOrNull() is MenuSeparator) {
            target.removeChild(target.children.last())
        }
        return target
    }

    fun toCompactContextMenu(
        options: MenuFlattenOptions = MenuFlattenOptions()
    ): ContextMenu = populateCompactContextMenu(ContextMenu(), options)
}
