package com.nexustools.genericui.component.shell

import com.nexustools.genericui.core.NativeFactory
import com.nexustools.genericui.event.KeyShortcut
import com.nexustools.genericui.nativeimpl.shell.MenuItemNativeImpl

class CheckMenuItem(
    label: String = "",
    checked: Boolean = false,
    shortcut: KeyShortcut? = null,
    onToggled: ((Boolean) -> Unit)? = null
) : MenuItem(label = label, shortcut = shortcut) {

    init {
        htmlTag = "genericui:checkmenuitem"
        checkedState = checked
        setOnClick {
            setChecked(!isChecked())
            onToggled?.invoke(isChecked())
        }
    }

    protected override fun createNativeImpl(factory: NativeFactory): MenuItemNativeImpl<*> =
        factory.createMenuItem(checkable = true, radio = false)

    override fun setChecked(checked: Boolean) {
        checkedState = checked
        writeToNativeUi<MenuItemNativeImpl<*>> { it.setChecked(checked) }
    }

    override fun isChecked(): Boolean = readFromNativeUi<MenuItemNativeImpl<*>, Boolean>(checkedState) { it.isChecked() }
}
