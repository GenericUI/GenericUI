package com.nexustools.genericui.system

import com.nexustools.genericui.core.Disposable

/**
 * Platform system clipboard service contract supporting both synchronous and suspending text operations.
 */
interface ClipboardService : Disposable {
    override val isDisposed: Boolean
        get() = false

    override fun dispose() {}

    fun hasText(): Boolean = !getText().isNullOrEmpty()

    fun getText(): String?

    fun setText(text: String)

    fun clear() {
        setText("")
    }

    suspend fun getTextAsync(): String? = getText()

    suspend fun setTextAsync(text: String) {
        setText(text)
    }
}
