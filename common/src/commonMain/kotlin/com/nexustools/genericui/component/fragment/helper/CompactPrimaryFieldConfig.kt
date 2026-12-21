package com.nexustools.genericui.component.fragment.helper

import com.nexustools.genericui.enums.form.TextFieldClearButtonMode
import com.nexustools.genericui.enums.form.TextInputType

/**
 * Configuration for the built-in primary capsule field in [TabbedFragment]'s compact chrome bar.
 */
data class CompactPrimaryFieldConfig(
    val mode: CompactPrimaryFieldMode = CompactPrimaryFieldMode.NONE,
    val placeholder: String = "",
    val inputType: TextInputType = TextInputType.TITLE,
    val clearButtonMode: TextFieldClearButtonMode = TextFieldClearButtonMode.WHILE_EDITING,
    val selectAllOnFocus: Boolean = true,
    val centerTextWhenUnfocused: Boolean = true,
    val expandToFullWidthOnFocus: Boolean = true,
    val textProvider: ((TabItemSpec) -> String)? = null,
    val onValueCommitted: ((TabItemSpec, String) -> Unit)? = null,
    val onEditingChanged: ((Boolean) -> Unit)? = null
)
