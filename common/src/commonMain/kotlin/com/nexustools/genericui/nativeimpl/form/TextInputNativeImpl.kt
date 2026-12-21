package com.nexustools.genericui.nativeimpl.form

import com.nexustools.genericui.core.NativeImpl
import com.nexustools.genericui.enums.form.TextFieldClearButtonMode
import com.nexustools.genericui.enums.form.TextInputType

interface TextInputNativeImpl<out W> : NativeImpl<W> {
    fun setValue(value: String)
    fun getValue(): String
    fun setPlaceholder(placeholder: String)
    fun getPlaceholder(): String
    fun setLabel(label: String?)
    fun getLabel(): String?
    fun setReadOnly(readOnly: Boolean)
    fun setPasswordMode(password: Boolean)
    fun setMultiline(multiline: Boolean)
    fun setOnValueChanged(listener: ((String) -> Unit)?)
    fun setOnSubmit(listener: ((String) -> Unit)?)
    fun setInputType(type: TextInputType) {}
    fun setClearButtonMode(mode: TextFieldClearButtonMode) {}
    fun setSelectAllOnFocus(selectAll: Boolean) {}
    fun setOnFocusChanged(listener: ((Boolean) -> Unit)?) {}
}
