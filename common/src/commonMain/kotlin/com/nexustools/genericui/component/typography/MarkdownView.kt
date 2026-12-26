package com.nexustools.genericui.component.typography

import com.nexustools.genericui.core.AbstractComponent
import com.nexustools.genericui.core.NativeFactory
import com.nexustools.genericui.nativeimpl.typography.MarkdownViewNativeImpl

/**
 * Rich Markdown rendering component.
 */
class MarkdownView(
    markdown: String = ""
) : AbstractComponent(htmlTag = "genericui:markdownview") {
    override val acceptsTypographyComponentStyles: Boolean
        get() = true

    var markdown: String = markdown
        set(value) {
            field = value
            writeToNativeUi<MarkdownViewNativeImpl<*>> { it.setMarkdown(value) }
        }

    protected override fun createNativeImpl(factory: NativeFactory): MarkdownViewNativeImpl<*> =
        factory.createMarkdownView()

    override fun syncStateToNative() {
        super.syncStateToNative()
        val text = markdown
        writeToNativeUi<MarkdownViewNativeImpl<*>> { it.setMarkdown(text) }
    }
}
