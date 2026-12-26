package com.nexustools.genericui.component.form

import com.nexustools.genericui.component.typography.ILabelTarget
import com.nexustools.genericui.core.AbstractComponent
import com.nexustools.genericui.core.NativeFactory
import com.nexustools.genericui.nativeimpl.form.SelectNativeImpl

/**
 * Dropdown select control (`<select class="form-select">`).
 */
open class Select(
    options: List<SelectOption> = emptyList(),
    selectedValue: String? = options.firstOrNull()?.value
) : AbstractComponent(htmlTag = "select"), ILabelTarget {
    override val supportsFocus: Boolean
        get() = true

    override val isFocusLeaf: Boolean
        get() = true

    override fun performDefaultAction(): Boolean {
        if (!isEnabled) return false
        triggerClick()
        return true
    }

    override val labelTargetComponent: AbstractComponent
        get() = this

    private val _options = options.toMutableList()
    val options: List<SelectOption> get() = _options

    private var selectedValueState: String? = selectedValue

    var selectedValue: String?
        get() = selectedValueState
        set(value) {
            if (selectedValueState == value) return
            selectedValueState = value
            runOnNativeUi { (it as? SelectNativeImpl<*>)?.setSelectedValue(value) }
        }

    var onSelectionChanged: ((String) -> Unit)? = null

    protected open val preserveCustomSelectionOnOptionsChange: Boolean
        get() = false

    fun setOptions(newOptions: List<SelectOption>): Select = apply {
        _options.clear()
        _options.addAll(newOptions)
        if (!preserveCustomSelectionOnOptionsChange && (selectedValueState == null || _options.none { it.value == selectedValueState })) {
            selectedValueState = _options.firstOrNull()?.value
        }
        val optionsSnapshot = _options.map { it.value to it.label }
        val selectedSnapshot = selectedValueState
        runOnNativeUi { native ->
            (native as? SelectNativeImpl<*>)?.let {
                it.setOptions(optionsSnapshot)
                it.setSelectedValue(selectedSnapshot)
            }
        }
    }

    fun addOption(value: String, label: String = value): Select = apply {
        _options.add(SelectOption(value, label))
        if (selectedValueState == null && !preserveCustomSelectionOnOptionsChange) {
            selectedValueState = value
        }
        val optionsSnapshot = _options.map { it.value to it.label }
        val selectedSnapshot = selectedValueState
        runOnNativeUi { native ->
            (native as? SelectNativeImpl<*>)?.let {
                it.setOptions(optionsSnapshot)
                it.setSelectedValue(selectedSnapshot)
            }
        }
    }

    protected override fun createNativeImpl(factory: NativeFactory): SelectNativeImpl<*> =
        factory.createSelect(editable = false)

    override fun syncStateToNative() {
        super.syncStateToNative()
        val impl = typedNative<SelectNativeImpl<*>>() ?: return
        impl.setOptions(_options.map { it.value to it.label })
        impl.setSelectedValue(selectedValueState)
        impl.setOnSelectionChanged { updated ->
            selectedValueState = updated
            onSelectionChanged?.invoke(updated)
        }
    }
}
