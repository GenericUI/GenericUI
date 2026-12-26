package com.nexustools.genericui.component.form

import com.nexustools.genericui.core.AbstractComponent
import com.nexustools.genericui.core.NativeFactory
import com.nexustools.genericui.nativeimpl.form.RangeSliderNativeImpl

/**
 * Continuous or stepped numeric slider control (`<input type="range" class="form-range">`).
 */
open class Slider(
    value: Double = 0.0,
    min: Double = 0.0,
    max: Double = 100.0,
    step: Double = 1.0
) : AbstractComponent(htmlTag = "input"), ISlider {
    override val supportsFocus: Boolean
        get() = true

    override val isFocusLeaf: Boolean
        get() = true

    override fun performDefaultAction(): Boolean {
        if (!isEnabled) return false
        isFocused = true
        return true
    }

    override val labelTargetComponent: AbstractComponent
        get() = this

    @kotlin.concurrent.Volatile
    override var min: Double = min
        set(newVal) {
            field = newVal
            val currentMax = max
            val currentStep = step
            writeToNativeUi<RangeSliderNativeImpl<*>> { it.setRange(newVal, currentMax, currentStep) }
        }

    @kotlin.concurrent.Volatile
    override var max: Double = max
        set(newVal) {
            field = newVal
            val currentMin = min
            val currentStep = step
            writeToNativeUi<RangeSliderNativeImpl<*>> { it.setRange(currentMin, newVal, currentStep) }
        }

    @kotlin.concurrent.Volatile
    override var step: Double = step
        set(newVal) {
            field = newVal
            val currentMin = min
            val currentMax = max
            writeToNativeUi<RangeSliderNativeImpl<*>> { it.setRange(currentMin, currentMax, newVal) }
        }

    private var isDispatchingValueChange: Boolean = false

    @kotlin.concurrent.Volatile
    override var value: Double = value.coerceIn(min, max)
        set(newVal) {
            val clamped = newVal.coerceIn(min, max)
            if (kotlin.math.abs(field - clamped) <= 1e-4) return
            field = clamped
            if (!isDispatchingValueChange) {
                isDispatchingValueChange = true
                try {
                    writeToNativeUi<RangeSliderNativeImpl<*>> { it.setValue(clamped) }
                } finally {
                    isDispatchingValueChange = false
                }
            }
        }

    override var isEnabled: Boolean
        get() = super.isEnabled
        set(value) {
            super.isEnabled = value
        }

    override var onValueChanged: ((Double) -> Unit)? = null

    fun dispatchUserValueChange(newVal: Double) {
        val clamped = newVal.coerceIn(min, max)
        value = clamped
        onValueChanged?.invoke(clamped)
    }

    protected override fun createNativeImpl(factory: NativeFactory): RangeSliderNativeImpl<*> =
        factory.createRangeSlider()

    override fun syncStateToNative() {
        super.syncStateToNative()
        val impl = typedNative<RangeSliderNativeImpl<*>>() ?: return
        isDispatchingValueChange = true
        try {
            impl.setRange(min, max, step)
            impl.setValue(value)
        } finally {
            isDispatchingValueChange = false
        }
        impl.setOnValueChanged { updated ->
            if (!isDispatchingValueChange) {
                isDispatchingValueChange = true
                try {
                    value = updated
                } finally {
                    isDispatchingValueChange = false
                }
                onValueChanged?.invoke(updated)
            }
        }
    }
}
