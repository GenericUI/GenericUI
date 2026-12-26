package com.nexustools.genericui.component.feedback

import com.nexustools.genericui.core.AbstractComponent
import com.nexustools.genericui.core.NativeFactory
import com.nexustools.genericui.nativeimpl.feedback.ProgressBarNativeImpl

/**
 * Determinate or indeterminate progress bar (`<div class="progress">`).
 */
class ProgressBar(
    progress: Float = 0f,
    indeterminate: Boolean = false,
    busy: Boolean = false,
    label: String? = null
) : AbstractComponent(htmlTag = "genericui:progressbar") {

    @kotlin.concurrent.Volatile
    var progress: Float = progress.coerceIn(0f, 1f)
        set(value) {
            val clamped = value.coerceIn(0f, 1f)
            field = clamped
            writeToNativeUi<ProgressBarNativeImpl<*>> { it.setProgress(clamped) }
        }

    @kotlin.concurrent.Volatile
    var isIndeterminate: Boolean = indeterminate
        set(value) {
            field = value
            writeToNativeUi<ProgressBarNativeImpl<*>> { it.setIndeterminate(value) }
        }

    @kotlin.concurrent.Volatile
    var isBusy: Boolean = busy
        set(value) {
            field = value
            writeToNativeUi<ProgressBarNativeImpl<*>> { it.setBusy(value) }
        }

    fun setBusy(busy: Boolean): ProgressBar = apply {
        this.isBusy = busy
    }

    @kotlin.concurrent.Volatile
    var label: String? = label
        set(value) {
            field = value
            writeToNativeUi<ProgressBarNativeImpl<*>> { it.setLabel(value) }
        }

    init {
        if (busy) {
            writeToNativeUi<ProgressBarNativeImpl<*>> { it.setBusy(true) }
        }
    }

    protected override fun createNativeImpl(factory: NativeFactory): ProgressBarNativeImpl<*> =
        factory.createProgressBar()

    override fun syncStateToNative() {
        super.syncStateToNative()
        val impl = typedNative<ProgressBarNativeImpl<*>>() ?: return
        impl.setProgress(progress)
        impl.setIndeterminate(isIndeterminate)
        impl.setBusy(isBusy)
        impl.setLabel(label)
    }
}
