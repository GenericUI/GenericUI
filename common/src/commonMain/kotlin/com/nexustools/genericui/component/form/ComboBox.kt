package com.nexustools.genericui.component.form

import com.nexustools.genericui.core.NativeFactory
import com.nexustools.genericui.nativeimpl.form.SelectNativeImpl

/**
 * Editable/searchable dropdown combo box control.
 */
class ComboBox(
    options: List<SelectOption> = emptyList(),
    selectedValue: String? = options.firstOrNull()?.value,
    allowCustomInput: Boolean = true
) : Select(options = options, selectedValue = selectedValue) {
    var allowCustomInput: Boolean = allowCustomInput
        set(value) {
            field = value
            setAttribute("data-allow-custom-input", value.toString())
        }

    var value: String
        get() = selectedValue.orEmpty()
        set(v) {
            selectedValue = v
        }

    var placeholder: String = ""
        set(value) {
            field = value
            setAttribute("placeholder", value)
        }

    override val isTextInputComponent: Boolean
        get() = allowCustomInput

    override val preserveCustomSelectionOnOptionsChange: Boolean
        get() = allowCustomInput

    init {
        setAttribute("data-control-variant", "combobox")
        setAttribute("data-allow-custom-input", allowCustomInput.toString())
    }

    override fun createNativeImpl(factory: NativeFactory): SelectNativeImpl<*> =
        factory.createSelect(editable = allowCustomInput)

    override fun syncStateToNative() {
        setAttribute("data-control-variant", "combobox")
        setAttribute("data-allow-custom-input", allowCustomInput.toString())
        if (placeholder.isNotEmpty()) {
            setAttribute("placeholder", placeholder)
        }
        super.syncStateToNative()
    }
}
