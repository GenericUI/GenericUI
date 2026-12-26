package com.nexustools.genericui.component.action

import com.nexustools.genericui.core.AbstractContainer
import com.nexustools.genericui.core.NativeFactory
import com.nexustools.genericui.nativeimpl.action.DropdownNativeImpl

/**
 * Dropdown menu button (`<div class="dropdown">`).
 */
open class DropdownButton(
    label: String = ""
) : AbstractContainer() {
    override val supportsFocus: Boolean
        get() = true

    override val isFocusLeaf: Boolean
        get() = true

    override fun performDefaultAction(): Boolean {
        if (!isEnabled) return false
        triggerClick()
        return true
    }

    var label: String = label
        set(value) {
            field = value
            writeToNativeUi<DropdownNativeImpl<*>> { it.setLabel(value) }
        }

    private val _items = mutableListOf<Pair<String, String>>()
    val items: List<Pair<String, String>> get() = _items

    var onItemSelected: ((String) -> Unit)? = null

    init {
        htmlTag = "genericui:dropdownbutton"
    }

    fun addItem(id: String, title: String): DropdownButton = apply {
        _items.add(id to title)
        val snapshot = _items.toList()
        writeToNativeUi<DropdownNativeImpl<*>> { it.setItems(snapshot) }
    }

    fun setItems(entries: List<Pair<String, String>>): DropdownButton = apply {
        _items.clear()
        _items.addAll(entries)
        val snapshot = _items.toList()
        writeToNativeUi<DropdownNativeImpl<*>> { it.setItems(snapshot) }
    }

    protected override fun createNativeImpl(factory: NativeFactory): DropdownNativeImpl<*> =
        factory.createDropdown()

    override fun syncStateToNative() {
        super.syncStateToNative()
        val impl = typedNative<DropdownNativeImpl<*>>() ?: return
        impl.setLabel(label)
        impl.setItems(_items)
        impl.setOnItemSelected(onItemSelected)
    }
}
