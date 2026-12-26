package com.nexustools.genericui.component.shell

import com.nexustools.genericui.core.NativeFactory
import com.nexustools.genericui.nativeimpl.shell.MenuItemNativeImpl

class RadioMenuItem(
    label: String = "",
    checked: Boolean = false,
    onSelected: (() -> Unit)? = null
) : MenuItem(label = label, onClick = onSelected) {

    init {
        htmlTag = "genericui:radiomenuitem"
        checkedState = checked
    }

    protected override fun createNativeImpl(factory: NativeFactory): MenuItemNativeImpl<*> =
        factory.createMenuItem(checkable = true, radio = true)

    override fun setChecked(checked: Boolean) {
        checkedState = checked
        writeToNativeUi<MenuItemNativeImpl<*>> { it.setChecked(checked) }
    }

    override fun isChecked(): Boolean = readFromNativeUi<MenuItemNativeImpl<*>, Boolean>(checkedState) { it.isChecked() }
}
