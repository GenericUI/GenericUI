package com.nexustools.genericui.component.shell

import com.nexustools.genericui.core.AbstractComponent
import com.nexustools.genericui.core.AbstractContainer
import com.nexustools.genericui.core.NativeFactory
import com.nexustools.genericui.core.NativeImpl
import com.nexustools.genericui.event.KeyShortcut
import com.nexustools.genericui.event.PopupMouseCaptureManager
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
            writeToNativeUi<MenuNativeImpl<*>> { it.setIcon(iconState ?: value?.let { ResourceResolver.getUrl(it) }) }
            notifyMenuMutated()
        }
    internal var onMenuMutated: (() -> Unit)? = null

    var compactGrouping: MenuCompactGrouping = MenuCompactGrouping.AUTO
        set(value) {
            if (field == value) return
            field = value
            notifyMenuMutated()
        }

    var omitOnCompactMobile: Boolean
        get() = compactGrouping == MenuCompactGrouping.OMIT
        set(value) {
            compactGrouping = if (value) MenuCompactGrouping.OMIT else MenuCompactGrouping.AUTO
        }

    var isInlineSection: Boolean = false
        set(value) {
            if (field == value) return
            field = value
            writeToNativeUi<MenuNativeImpl<*>> { it.setInlineSection(value) }
            notifyMenuMutated()
        }

    internal fun notifyMenuMutated() {
        onMenuMutated?.invoke()
        (parent as? Menu)?.notifyMenuMutated()
        (parent as? MenuBar)?.notifyMenuMutated()
    }

    protected override fun createNativeImpl(factory: NativeFactory): MenuNativeImpl<*> =
        factory.createMenu()

    protected override fun onAttachNative(impl: NativeImpl<*>) {
        super.onAttachNative(impl)
        val menuImpl = impl as? MenuNativeImpl<*> ?: return
        menuImpl.setLabel(labelState)
        menuImpl.setIcon(iconState ?: iconRes?.let { ResourceResolver.getUrl(it) })
        menuImpl.setInlineSection(isInlineSection)
    }

    fun setLabel(label: String) {
        labelState = label
        writeToNativeUi<MenuNativeImpl<*>> { it.setLabel(label) }
        notifyMenuMutated()
    }

    fun getLabel(): String = readFromNativeUi<MenuNativeImpl<*>, String>(labelState) { it.getLabel() }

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
        writeToNativeUi<MenuNativeImpl<*>> { it.setIcon(icon) }
        notifyMenuMutated()
    }

    fun setIconResource(resId: ResourceID) {
        iconRes = resId
    }

    fun getIcon(): String? =
        readFromNativeUi<MenuNativeImpl<*>, String?>(null) { it.getIcon() }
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

    fun appendFlattenedTo(
        target: ContextMenu,
        options: MenuFlattenOptions = MenuFlattenOptions()
    ): ContextMenu {
        if (shouldOmitMenuFromCompact(this, options)) {
            return target
        }
        val pruned = pruneConsecutiveAndEdgeSeparators(collectFlattenedMenuEntries(this, options))
        if (pruned.none { it !is MenuSeparator }) {
            return target
        }
        val useInlineSection = compactGrouping != MenuCompactGrouping.SUBMENU
        val sectionTitle = if (options.includeSectionTitles) getLabel() else ""
        val sectionMenu = Menu(
            label = sectionTitle,
            icon = if (useInlineSection) null else getIcon(),
            iconRes = if (useInlineSection) null else iconRes
        ).apply {
            isEnabled = this@Menu.isEnabled
            isInlineSection = useInlineSection
        }
        for (entry in pruned) {
            sectionMenu.addChild(entry)
        }
        target.addSubmenu(sectionMenu)
        return target
    }
}

internal fun shouldOmitMenuFromCompact(menu: Menu, options: MenuFlattenOptions): Boolean {
    if (!menu.isVisible) return true
    if (menu.compactGrouping == MenuCompactGrouping.OMIT) return true
    if (menu.getLabel() in options.omittedMenuLabels) return true
    if (options.menuFilter?.invoke(menu) == false) return true
    return false
}

internal fun createFlattenedProxyMenuItemOrNull(
    item: MenuItem,
    options: MenuFlattenOptions
): MenuItem? {
    if (!item.isVisible) return null
    if (item.compactVisibility == MenuCompactVisibility.OMIT) return null
    val itemId = item.id
    if (itemId != null && itemId in options.omittedItemIds) return null
    val label = item.getLabel()
    if (label in options.omittedItemLabels) return null
    if (options.itemFilter?.invoke(item) == false) return null

    val shortcut = item.getShortcut()
    val proxy: MenuItem = when (item) {
        is CheckMenuItem -> CheckMenuItem(
            label = label,
            checked = item.isChecked(),
            shortcut = shortcut
        )
        is RadioMenuItem -> RadioMenuItem(
            label = label,
            checked = item.isChecked()
        ).also {
            if (shortcut != null) {
                it.setShortcut(shortcut)
            }
        }
        else -> MenuItem(
            label = label,
            icon = null,
            shortcut = shortcut
        ).also {
            if (item.isChecked()) {
                it.setChecked(true)
            }
        }
    }
    val res = item.iconRes
    if (res != null) {
        proxy.iconRes = res
    } else {
        proxy.setIcon(item.getIcon())
    }
    proxy.isEnabled = item.isEnabled
    proxy.tooltipText = item.tooltipText
    proxy.setOnClick {
        PopupMouseCaptureManager.withApprovedClickDispatch {
            item.triggerClick()
        }
        val nextChecked = item.isChecked()
        if (proxy.isChecked() != nextChecked) {
            proxy.setChecked(nextChecked)
        }
    }
    return proxy
}

private fun collectFlattenedMenuEntries(
    source: Menu,
    options: MenuFlattenOptions
): List<AbstractComponent> {
    val collected = ArrayList<AbstractComponent>(source.children.size)
    for (child in source.children) {
        when (child) {
            is MenuSeparator -> {
                if (child.isVisible) {
                    collected.add(MenuSeparator())
                }
            }
            is Menu -> {
                if (shouldOmitMenuFromCompact(child, options)) continue
                val flattenSubmenu = options.flattenNestedSubmenus ||
                    child.compactGrouping == MenuCompactGrouping.INLINE_SEGMENT
                if (flattenSubmenu) {
                    val nested = pruneConsecutiveAndEdgeSeparators(collectFlattenedMenuEntries(child, options))
                    if (nested.any { it !is MenuSeparator }) {
                        if (collected.isNotEmpty() && collected.last() !is MenuSeparator) {
                            collected.add(MenuSeparator())
                        }
                        collected.addAll(nested)
                        collected.add(MenuSeparator())
                    }
                } else {
                    val nested = pruneConsecutiveAndEdgeSeparators(collectFlattenedMenuEntries(child, options))
                    if (nested.any { it !is MenuSeparator }) {
                        val proxySubmenu = Menu(
                            label = child.getLabel(),
                            icon = child.getIcon(),
                            iconRes = child.iconRes
                        ).apply {
                            isEnabled = child.isEnabled
                            isInlineSection = false
                        }
                        for (entry in nested) {
                            proxySubmenu.addChild(entry)
                        }
                        collected.add(proxySubmenu)
                    }
                }
            }
            is MenuItem -> {
                createFlattenedProxyMenuItemOrNull(child, options)?.let { collected.add(it) }
            }
        }
    }
    return collected
}

private fun pruneConsecutiveAndEdgeSeparators(entries: List<AbstractComponent>): List<AbstractComponent> {
    if (entries.isEmpty()) return emptyList()
    val result = ArrayList<AbstractComponent>(entries.size)
    for (entry in entries) {
        if (entry is MenuSeparator) {
            if (result.isNotEmpty() && result.last() !is MenuSeparator) {
                result.add(entry)
            }
        } else {
            result.add(entry)
        }
    }
    while (result.lastOrNull() is MenuSeparator) {
        result.removeAt(result.lastIndex)
    }
    return result
}
