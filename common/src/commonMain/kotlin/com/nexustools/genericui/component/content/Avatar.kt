package com.nexustools.genericui.component.content

import com.nexustools.genericui.enums.ui.ObjectFit
import com.nexustools.genericui.style.css.CssLength

/**
 * Circular or rounded user/channel avatar component with initials fallback.
 */
class Avatar(
    imageUrl: String? = null,
    initialsFallback: String = "",
    sizePx: Int = 40
) : ImageView(sourceUrl = imageUrl, objectFit = ObjectFit.COVER) {
    init {
        htmlTag = "genericui:avatar"
        addClass("avatar")
        this.fallbackText = initialsFallback
        val sizeLen = CssLength.px(sizePx)
        style.width = sizeLen
        style.height = sizeLen
    }
}
