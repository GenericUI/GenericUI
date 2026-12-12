package com.nexustools.genericui.component.htmlcompat

import com.nexustools.genericui.component.typography.Label

open class Summary(
    text: String = "",
    classPrefix: String = ""
) : Label(text = text, tagName = "summary", classPrefix = classPrefix) {
    override val supportsFocus: Boolean
        get() = true

    override val isFocusLeaf: Boolean
        get() = true

    override fun performDefaultAction(): Boolean {
        if (!isEnabled) return false
        triggerClick()
        return true
    }

    init {
        htmlTag = "summary"
    }
}
