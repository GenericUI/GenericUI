package com.nexustools.genericui.component.shell

import com.nexustools.genericui.core.AbstractComponent
import com.nexustools.genericui.core.NativeFactory
import com.nexustools.genericui.core.NativeImpl
import com.nexustools.genericui.event.KeyShortcut
import com.nexustools.genericui.nativeimpl.shell.MenuItemNativeImpl
import com.nexustools.genericui.resources.ResourceID
import com.nexustools.genericui.resources.ResourceResolver

open class MenuItem(
    label: String = "",
    icon: String? = null,
    shortcut: KeyShortcut? = null,
    onClick: (() -> Unit)? = null
) : AbstractComponent("dropdown-item", htmlTag = "genericui:menuitem") {

    private var labelState: String = label
    private var iconState: String? = icon
    private var isSyncingIcon: Boolean = false
    var iconRes: ResourceID? = null
        set(value) {
            field = value
            if (isSyncingIcon) return
            if (value != null) {
                iconState = null
            }
            writeToNativeUi<MenuItemNativeImpl<*>> { it.setIcon(iconState ?: value?.let { ResourceResolver.getUrl(it) }) }
            notifyMenuMutated()
        }
    private var shortcutState: KeyShortcut? = shortcut
    protected var checkedState: Boolean = false
    internal var onMenuMutated: (() -> Unit)? = null

    var compactVisibility: MenuCompactVisibility = MenuCompactVisibility.INHERIT
        set(value) {
            if (field == value) return
            field = value
            notifyMenuMutated()
        }

    var omitOnCompactMobile: Boolean
        get() = compactVisibility == MenuCompactVisibility.OMIT
        set(value) {
            compactVisibility = if (value) MenuCompactVisibility.OMIT else MenuCompactVisibility.INHERIT
        }

    internal fun notifyMenuMutated() {
        onMenuMutated?.invoke()
        (parent as? Menu)?.notifyMenuMutated()
    }

    constructor(
        label: String,
        icon: String? = null,
        shortcutText: String?,
        checked: Boolean = false,
        disabled: Boolean = false,
        onClick: (() -> Unit)? = null
    ) : this(
        label = label,
        icon = icon,
        shortcut = KeyShortcut.parse(shortcutText),
        onClick = onClick
    ) {
        checkedState = checked
        if (disabled) {
            isEnabled = false
        }
    }

    constructor(
        label: String,
        iconRes: ResourceID,
        shortcut: KeyShortcut? = null,
        shortcutText: String? = null,
        checked: Boolean = false,
        disabled: Boolean = false,
        onClick: (() -> Unit)? = null
    ) : this(
        label = label,
        icon = null,
        shortcut = shortcut ?: KeyShortcut.parse(shortcutText),
        onClick = onClick
    ) {
        this.iconRes = iconRes
        checkedState = checked
        if (disabled) {
            isEnabled = false
        }
    }

    init {
        if (onClick != null) {
            setOnClick(onClick)
        }
    }

    protected override fun createNativeImpl(factory: NativeFactory): MenuItemNativeImpl<*> =
        factory.createMenuItem(checkable = checkedState, radio = false)

    protected override fun onAttachNative(impl: NativeImpl<*>) {
        super.onAttachNative(impl)
        val menuImpl = impl as? MenuItemNativeImpl<*> ?: return
        menuImpl.setLabel(labelState)
        menuImpl.setIcon(iconState ?: iconRes?.let { ResourceResolver.getUrl(it) })
        menuImpl.setShortcut(shortcutState)
        menuImpl.setChecked(checkedState)
    }

    fun setLabel(label: String) {
        labelState = label
        writeToNativeUi<MenuItemNativeImpl<*>> { it.setLabel(label) }
        notifyMenuMutated()
    }

    fun getLabel(): String = readFromNativeUi<MenuItemNativeImpl<*>, String>(labelState) { it.getLabel() }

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
        writeToNativeUi<MenuItemNativeImpl<*>> { it.setIcon(icon) }
        notifyMenuMutated()
    }

    fun setIconResource(resId: ResourceID) {
        iconRes = resId
    }

    fun getIcon(): String? =
        readFromNativeUi<MenuItemNativeImpl<*>, String?>(null) { it.getIcon() }
            ?: iconState
            ?: iconRes?.let { ResourceResolver.getUrl(it) }

    fun setShortcut(shortcut: KeyShortcut?) {
        shortcutState = shortcut
        writeToNativeUi<MenuItemNativeImpl<*>> { it.setShortcut(shortcut) }
        notifyMenuMutated()
    }

    fun setShortcutText(shortcutText: String?) {
        setShortcut(KeyShortcut.parse(shortcutText))
    }

    fun getShortcut(): KeyShortcut? = readFromNativeUi<MenuItemNativeImpl<*>, KeyShortcut?>(shortcutState) { it.getShortcut() }

    fun getShortcutText(): String? = getShortcut()?.toString()

    open fun setChecked(checked: Boolean) {
        checkedState = checked
        writeToNativeUi<MenuItemNativeImpl<*>> { it.setChecked(checked) }
        notifyMenuMutated()
    }

    open fun isChecked(): Boolean = readFromNativeUi<MenuItemNativeImpl<*>, Boolean>(checkedState) { it.isChecked() }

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

    override fun triggerClick() {
        if (!isEnabled) return
        var enclosingContextMenu: ContextMenu? = null
        var curr = parent
        while (curr != null) {
            if (curr is ContextMenu) {
                enclosingContextMenu = curr
                break
            }
            curr = curr.parent
        }
        val wasShowing = enclosingContextMenu?.isShowing == true
        super.triggerClick()
        if (wasShowing && enclosingContextMenu?.isShowing == true) {
            enclosingContextMenu.hide()
        }
    }
}
